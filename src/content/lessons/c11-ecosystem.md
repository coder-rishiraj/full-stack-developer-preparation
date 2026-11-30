---
summary: Kafka is a log, but most real systems need more than producers and consumers. You will learn how Kafka Connect moves data between Kafka and other systems without custom code, how Kafka Streams processes and aggregates topics inside a Java application, where ksqlDB and Flink SQL fit, how Kafka compares with Flink and Pulsar, and which Java client library to choose.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the parts of Kafka Connect (workers, connectors, tasks, converters, transforms) and configure a source and a sink
  - Build a simple Kafka Streams topology and explain streams, tables, state stores and repartitioning
  - Compare ksqlDB and Flink SQL and decide when a SQL layer is appropriate
  - Distinguish the roles of Kafka, Apache Flink and Apache Pulsar in an architecture
  - Choose between the plain Java clients, Spring for Apache Kafka and other client libraries for a service
---

## Introduction

The producer and consumer APIs are enough to move records in and out of Kafka. Real systems quickly need more. The orders database must feed a topic whenever a row changes. Events must land in a data warehouse and a search index. Someone wants a live count of orders per minute, or to join payments with orders as they arrive. Writing a bespoke consumer for each of these, with offset handling, retries, scaling and state, is slow and error-prone.

The **Kafka ecosystem** is the set of tools that cover these jobs:

- **Kafka Connect**, for moving data between Kafka and external systems by configuration.
- **Kafka Streams**, a Java library for transforming, joining and aggregating topics.
- **SQL engines** such as ksqlDB and Flink SQL, for the same processing expressed as queries.
- **Neighbouring systems**, Apache Flink and Apache Pulsar, which overlap with parts of Kafka and are often compared with it.
- **Client libraries** in Java, from the plain clients to Spring for Apache Kafka.

This lesson explains what each is for, how it works and where its boundaries are, so you can pick the right tool rather than writing everything by hand. Versions are Apache Kafka 3.x and 4.x and Spring Boot 3.

## Before you start

- [[c11-producer-api]] and [[c11-consumer-api]] — the plain clients everything here builds on.
- [[c11-consumer-groups]] — Connect and Streams scale through consumer groups.
- [[c11-partitions]] — partitioning and keys, which Streams relies on for joins and aggregations.
- [[c11-schema-evolution]] — converters and serdes use the same serialization formats and registry.
- [[c11-exactly-once]] — helpful for the processing-guarantee settings.

## The intuition

Think of Kafka as a railway's central station. Trains (records) arrive and depart on tracks (topics). Connect is the set of standard freight terminals that load and unload goods from factories and warehouses (databases, S3, search clusters); you rent a terminal rather than building one. Streams and the SQL engines are the sorting yards beside the station: they take trains in, split, merge and recount the cargo, and send new trains out. Flink is a separate, larger sorting company that can work with this station and others. Pulsar is a different station design altogether.

The analogy stops at one point: a sorting yard sounds like a separate place, but Kafka Streams is not a separate cluster. It is a library running inside your application, with Kafka itself holding its state.

## Kafka Connect source and sink {#c11-kafka-connect}

**Kafka Connect** is a framework, shipped with Apache Kafka, for streaming data between Kafka and other systems. A **source connector** reads from an external system (a database, a message queue, files) and writes records to Kafka topics. A **sink connector** reads from Kafka topics and writes to an external system (a warehouse, object storage, a search index). You configure connectors with JSON; the framework handles offsets, scaling, fault tolerance and serialization.

### The parts

- A **worker** is a JVM process running the Connect runtime. In **distributed mode**, several workers form a group (using Kafka's group protocol) and share work; if one dies, its work moves to the others. **Standalone mode** runs one worker with local offset storage, suitable only for development.
- A **connector** is a configured instance of a plugin, for example "the JDBC sink writing `orders` to Postgres". It does not move data itself; it splits the job into tasks.
- A **task** does the copying. A sink connector's tasks form a consumer group over the input topics, so `tasks.max` up to the partition count gives parallelism. A source connector decides how to split its work, for example one task per table.
- A **converter** turns Connect's internal data representation into bytes and back: `JsonConverter`, `StringConverter`, `ByteArrayConverter`, or registry-aware `AvroConverter` and `ProtobufConverter`. Converters are separate from connectors, so any connector can work with any format.
- A **single message transform (SMT)** is a lightweight per-record change applied between connector and converter: rename a field, mask a value, route to a different topic, extract a key. SMTs are for small, stateless tweaks, not joins or aggregation.

Distributed workers keep their state in three compacted Kafka topics: configurations (`config.storage.topic`), source offsets (`offset.storage.topic`) and statuses (`status.storage.topic`). Sink connectors store progress as ordinary consumer group offsets. Because all state is in Kafka, workers are stateless and can be replaced freely.

```mermaid title="Change data capture into a search index and a warehouse"
flowchart LR
    DB[(Postgres orders table)] --> SRC["Debezium source connector"]
    SRC --> T[Topic: shop.public.orders]
    T --> ES["Elasticsearch sink connector"]
    T --> S3["S3 sink connector"]
    ES --> IDX[(Search index)]
    S3 --> LAKE[(Data lake)]
```

### A source and a sink

The most important source connectors in practice are **change data capture (CDC)** connectors such as Debezium, which read a database's transaction log (the Postgres write-ahead log through a logical replication slot, the MySQL binlog) and emit one record per inserted, updated or deleted row, without polling or touching application code. Connectors are submitted to a worker's REST API (port 8083 by default):

```bash title="Register a Debezium Postgres source (Debezium 2.x settings)"
curl -s -X POST -H "Content-Type: application/json" http://localhost:8083/connectors -d '{
  "name": "orders-cdc",
  "config": {
    "connector.class": "io.debezium.connector.postgresql.PostgresConnector",
    "database.hostname": "orders-db",
    "database.port": "5432",
    "database.user": "debezium",
    "database.password": "${file:/secrets/db.properties:password}",
    "database.dbname": "shop",
    "topic.prefix": "shop",
    "table.include.list": "public.orders",
    "plugin.name": "pgoutput"
  }
}'
```

The password is not written inline: `${file:...}` uses a config provider to read it from a file on the worker, so it never appears in the REST API or the config topic. Changes to `public.orders` appear on the topic `shop.public.orders`. A sink is configured the same way:

```json title="JDBC sink with a dead-letter topic"
{
  "name": "orders-to-warehouse",
  "config": {
    "connector.class": "io.confluent.connect.jdbc.JdbcSinkConnector",
    "topics": "shop.public.orders",
    "connection.url": "jdbc:postgresql://warehouse:5432/analytics",
    "insert.mode": "upsert",
    "pk.mode": "record_key",
    "tasks.max": "4",
    "transforms": "unwrap",
    "transforms.unwrap.type": "io.debezium.transforms.ExtractNewRecordState",
    "errors.tolerance": "all",
    "errors.deadletterqueue.topic.name": "dlq.orders-to-warehouse",
    "errors.deadletterqueue.context.headers.enable": "true"
  }
}
```

The `unwrap` SMT flattens Debezium's change envelope (which carries `before`, `after` and metadata) into just the new row. `upsert` with the record key as primary key makes the sink idempotent, so redelivered records do not create duplicates. The error settings send records that fail conversion or transformation to a dead-letter topic with the failure reason in headers, instead of stopping the task ([[c11-dlq]]). Dead-letter routing is available for sink connectors only.

### Delivery guarantees

Sink connectors commit consumer offsets after writing, so they deliver **at least once**; idempotent writes (upserts by key) make that effectively once. Source connectors were at least once until Kafka 3.3 added **exactly-once support for source connectors** (KIP-618, enabled with `exactly.once.source.support` on distributed workers), which writes records and source offsets in one Kafka transaction.

Connect is the right tool when a maintained connector exists for your system. When none does, or the logic is business logic rather than copying, write a service with the clients or Streams instead.

## Kafka Streams basics {#c11-kafka-streams}

**Kafka Streams** is a Java library for building applications that read from Kafka topics, process records (filter, transform, join, aggregate, window) and write results to Kafka topics. It runs inside your own application, with no separate processing cluster. Scaling means running more instances of the application; fault tolerance and state are handled using Kafka itself.

### Streams and tables

Kafka Streams is built on two views of a topic:

- A **KStream** is an unbounded sequence of independent events: every record is a new fact ("Alice paid 30").
- A **KTable** is a changelog view: each record is an update to the latest value for its key ("Alice's total is now 50"). A newer record for the same key replaces the older one.

The two are connected by the **stream-table duality**: aggregating a stream by key produces a table, and the sequence of a table's updates is itself a stream. The program below shows the idea in plain Java, with no Kafka involved:

```java title="TableFromStream.java"
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TableFromStream {
    record Event(String key, int amount) {}

    public static void main(String[] args) {
        List<Event> stream = List.of(
            new Event("alice", 30), new Event("bob", 10),
            new Event("alice", 20), new Event("carol", 5), new Event("bob", 15));

        // A table is the latest aggregate per key; every update is emitted downstream
        Map<String, Integer> table = new LinkedHashMap<>();
        for (Event e : stream) {
            int total = table.merge(e.key(), e.amount(), Integer::sum);
            System.out.println("changelog: " + e.key() + " -> " + total);
        }
        System.out.println("table now: " + table);
    }
}
```

```output
changelog: alice -> 30
changelog: bob -> 10
changelog: alice -> 50
changelog: carol -> 5
changelog: bob -> 25
table now: {alice=50, bob=25, carol=5}
```

Five events become a table with three rows, and each change to the table is emitted as an update. Kafka Streams does this at scale: the map lives in a **state store**, and the update stream is written to a topic. A **GlobalKTable** is a table fully replicated to every instance, useful for joining against small reference data without repartitioning.

### A real topology

The same aggregation with Kafka Streams needs the `kafka-streams` dependency and a running broker, so the output below is what the topology produces given the five records above, not output captured on this page:

```java title="PaymentTotals.java (needs kafka-streams 3.x or 4.x)"
import java.util.Properties;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.Produced;

public class PaymentTotals {
    public static void main(String[] args) {
        Properties props = new Properties();
        // application.id names the consumer group and prefixes internal topics
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "payment-totals");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(StreamsConfig.PROCESSING_GUARANTEE_CONFIG, StreamsConfig.EXACTLY_ONCE_V2);

        StreamsBuilder builder = new StreamsBuilder();
        builder.stream("payments", Consumed.with(Serdes.String(), Serdes.Integer()))
            .filter((customer, amount) -> amount > 0)
            .groupByKey(Grouped.with(Serdes.String(), Serdes.Integer()))
            .reduce(Integer::sum, Materialized.with(Serdes.String(), Serdes.Integer()))
            .toStream()
            .to("payment-totals", Produced.with(Serdes.String(), Serdes.Integer()));

        KafkaStreams streams = new KafkaStreams(builder.build(), props);
        Runtime.getRuntime().addShutdownHook(new Thread(streams::close));
        streams.start();
    }
}
```

```output
payment-totals topic (with record caching disabled):
alice -> 30
bob -> 10
alice -> 50
carol -> 5
bob -> 25
```

By default Streams caches updates in memory and flushes them on commit (every 100 ms under exactly-once), so consecutive updates to the same key may be collapsed and you might see only `alice -> 50`. Setting `statestore.cache.max.bytes` to 0 emits every update.

### How it works internally

The builder produces a **topology**, a graph of processors from source topics to sink topics. At run time, Streams splits the work into **tasks**, one per input partition (more precisely, per partition of co-partitioned inputs). Tasks are distributed across all running instances and their threads via the consumer group protocol. With 6 input partitions you can run up to 6 tasks in parallel, for example 3 instances with 2 threads each. Adding a seventh thread gives nothing to do, as with any consumer group ([[c11-one-partition-one-consumer]]).

**State stores** hold tables and aggregates. They are local, by default RocksDB on disk, and each one is backed by a compacted **changelog topic** (named `<application.id>-<store>-changelog`). Every update to the store is also written to the changelog. If an instance dies, the task moves to another instance, which rebuilds the store by replaying the changelog. Rebuilding a large store can take minutes; **standby replicas** (`num.standby.replicas`) keep warm copies on other instances to shorten failover.

**Repartitioning** happens when you change the key before a grouping or join (for example `selectKey` or `groupBy` on a new field). Records with the same new key may be in different partitions, so Streams writes them to an internal **repartition topic** keyed correctly and reads them back. This costs an extra write and read per record, so it is worth noticing in a topology. Joins also require **co-partitioning**: both inputs must have the same number of partitions and the same keying, so that matching keys meet in the same task.

**Windowing** groups events by time: tumbling windows (fixed, non-overlapping, such as each minute), hopping windows (fixed size, overlapping), sliding windows and session windows (gaps of inactivity close a session). Windows are based on **event time**, the record's timestamp, and a grace period decides how long late records are still accepted.

With `processing.guarantee=exactly_once_v2` (Kafka 3.0+ brokers), Streams commits input offsets, state changelog writes and output records in one transaction, so each input affects outputs and state exactly once ([[c11-eos-transactions]]).

## kSQL and Flink SQL overview {#c11-ksql}

**ksqlDB** (originally KSQL) and **Flink SQL** let you write stream processing as SQL queries over Kafka topics instead of Java code. A query such as "count orders per customer per minute" becomes a continuously running job whose results are written to a topic or kept as a queryable table. They suit teams that know SQL, prototyping, and straightforward filtering, enrichment and aggregation.

### ksqlDB

ksqlDB is developed by Confluent and runs as its own server cluster; internally each persistent query is executed as a Kafka Streams application. You declare **streams** and **tables** over topics and derive new ones:

```sql title="ksqlDB"
CREATE STREAM payments (customer VARCHAR KEY, amount INT)
  WITH (KAFKA_TOPIC = 'payments', VALUE_FORMAT = 'JSON');

-- Persistent query: runs continuously and writes to a backing topic
CREATE TABLE payment_totals AS
  SELECT customer, SUM(amount) AS total
  FROM payments
  GROUP BY customer
  EMIT CHANGES;

-- Pull query: look up the current value, like a normal SELECT
SELECT total FROM payment_totals WHERE customer = 'alice';
```

ksqlDB distinguishes **push queries** (`EMIT CHANGES`, which stream every new result to the client) from **pull queries** (which return the current state and finish). It is licensed under the Confluent Community License, which allows use but forbids offering it as a competing managed service; it is not an Apache project. Confluent's own cloud now emphasises Flink SQL for new stream processing, so check its current status before building on it.

### Flink SQL

Flink SQL is the SQL layer of Apache Flink (next section). Kafka topics become tables through the Kafka connector:

```sql title="Flink SQL"
CREATE TABLE payments (
  customer STRING,
  amount INT,
  ts TIMESTAMP(3),
  WATERMARK FOR ts AS ts - INTERVAL '5' SECOND
) WITH (
  'connector' = 'kafka',
  'topic' = 'payments',
  'properties.bootstrap.servers' = 'localhost:9092',
  'format' = 'json',
  'scan.startup.mode' = 'earliest-offset'
);

SELECT customer, window_start, SUM(amount) AS total
FROM TABLE(TUMBLE(TABLE payments, DESCRIPTOR(ts), INTERVAL '1' MINUTE))
GROUP BY customer, window_start, window_end;
```

The `WATERMARK` line tells Flink how out-of-order events can be: here, up to 5 seconds late. The query computes per-minute totals in event time. Flink SQL is Apache-licensed, reads from many systems besides Kafka, and runs on a Flink cluster.

### When SQL is enough

| Need | SQL layer | Code (Streams or Flink API) |
|---|---|---|
| Filter, project, route | Good fit | Works, more ceremony |
| Windowed aggregates and joins | Good fit | Good fit |
| Complex business logic, external calls | Awkward or impossible | Good fit |
| Unit testing | Limited | Full (`TopologyTestDriver` for Streams) |
| Version control and code review | Possible, less natural | Natural |

The main operational caution: a SQL query that holds state (aggregations, joins) has the same state and repartitioning costs as hand-written code. Changing such a query usually means creating a new one and reprocessing, since the old state does not fit the new shape.

## Kafka vs Flink and Pulsar boundaries {#c11-vs-flink-pulsar}

Kafka, Apache Flink and Apache Pulsar are often mentioned together, but they solve different problems. **Kafka** is a durable, partitioned event log: storage and transport. **Flink** is a distributed stream processing engine: computation over streams, often reading from and writing to Kafka. **Pulsar** is an alternative messaging and streaming platform that competes with Kafka itself. Knowing these boundaries prevents the common confusion of "should we use Kafka or Flink?", which usually has the answer "both".

### Kafka Streams versus Flink

Both process streams; the difference is the deployment model and scope.

| | Kafka Streams | Apache Flink |
|---|---|---|
| What it is | A library inside your app | A cluster: JobManager plus TaskManagers |
| Sources and sinks | Kafka only | Kafka, files, databases, Kinesis, Pulsar and more |
| State | RocksDB plus Kafka changelog topics | RocksDB or heap, with checkpoints to object storage |
| Fault tolerance | Replay changelogs, Kafka transactions | Distributed snapshots (checkpoints) of all operator state |
| Deployment | Any JVM app, container or Spring service | Flink cluster, often on Kubernetes or a managed service |
| Strengths | Simple operations, microservice-sized jobs | Very large state, complex event time, batch and stream in one engine |

Flink's checkpoints work by injecting **barriers** into the streams; when an operator has seen a barrier on all inputs, it snapshots its state. On failure, every operator restores the last completed checkpoint and sources rewind to the matching offsets. For exactly-once output to Kafka, Flink's Kafka sink uses Kafka transactions committed when a checkpoint completes.

A reasonable rule: choose Kafka Streams for processing owned by one service team, with Kafka as both input and output and moderate state. Choose Flink when jobs need large state, many source types, sophisticated event-time handling, or a central stream-processing platform shared by many teams.

### Kafka versus Pulsar

Pulsar separates serving from storage. Its **brokers** are stateless and handle clients, while data lives in **Apache BookKeeper** nodes (bookies), which store segments of each topic. Kafka brokers traditionally own their partitions' data on local disk. The architectural consequences:

- **Scaling and rebalancing**: adding a Pulsar broker takes over topics without copying data; adding a Kafka broker requires reassigning partitions, which copies data (tiered storage, production-ready in Kafka 3.9, reduces this by keeping old segments in object storage).
- **Messaging models**: Pulsar offers queue-style **shared** subscriptions with per-message acknowledgement alongside streaming; Kafka's consumer groups are partition-based. Kafka's share groups (KIP-932, Kafka 4.x, early access in 4.0) add queue-like consumption.
- **Multi-tenancy and geo-replication** are built into Pulsar's model (tenants, namespaces, built-in replication between clusters).
- **Operations**: Pulsar has more moving parts (brokers, bookies and a metadata store). Kafka has a much larger ecosystem of connectors, tools, managed offerings and engineers who know it.

Most organisations choose Kafka for its ecosystem and maturity; Pulsar is attractive when native multi-tenancy, very many topics, or queue semantics are central requirements. Neither replaces Flink; Flink can read from either.

```mermaid title="Typical roles in one architecture"
flowchart LR
    SVC[Services] -->|produce| K[(Kafka: durable log)]
    DB[(Databases)] -->|Connect CDC| K
    K --> KS["Kafka Streams in services"]
    KS --> K
    K --> FL["Flink jobs: large-scale processing"]
    FL --> K
    K -->|Connect sinks| WH[(Warehouse and search)]
```

## Java client libraries {#c11-java-clients}

A **Kafka client library** is the code your application uses to produce and consume. In Java, everything ultimately sits on Apache Kafka's own `kafka-clients` artifact; the other libraries add structure on top of it. Choosing well mostly means deciding how much framework you want between your code and the poll loop.

### The plain clients

`kafka-clients` provides `KafkaProducer`, `KafkaConsumer` and `Admin` (the administrative client for creating topics, describing groups and changing configs). Two facts shape how you use them:

- `KafkaProducer` is **thread-safe**; share one instance per application (per configuration) rather than creating one per request, because each owns buffers, a network thread and connections.
- `KafkaConsumer` is **not thread-safe**; one consumer belongs to one thread, which must call `poll()` often enough to stay within `max.poll.interval.ms` ([[c11-max-poll]]). Parallelism comes from more consumers in the group, or from handing records to a worker pool while carefully managing commits.

The plain clients give full control and no hidden behaviour, at the cost of writing your own poll loop, error handling, retries and graceful shutdown ([[c11-consumer-api]]).

### Spring for Apache Kafka

In a Spring Boot 3 service, **Spring for Apache Kafka** (`spring-kafka`) is the usual choice. Boot auto-configures producer and consumer factories from `spring.kafka.*` properties. You send with `KafkaTemplate` and consume with `@KafkaListener`; a **listener container** runs the poll loop, invokes your method, commits offsets and handles errors.

```java title="OrderEvents.java (Spring Boot 3, spring-kafka)"
@Component
class OrderEvents {
    private final KafkaTemplate<String, OrderPlaced> template;

    OrderEvents(KafkaTemplate<String, OrderPlaced> template) {
        this.template = template;
    }

    void publish(OrderPlaced event) {
        // Key by order id so all events for one order stay in order
        template.send("orders", event.orderId(), event);
    }

    @KafkaListener(topics = "orders", groupId = "billing", concurrency = "3")
    void onOrder(OrderPlaced event) {
        // Throwing here hands the record to the container's error handler
        billing.charge(event);
    }
}
```

`concurrency = "3"` starts three consumers (three threads) in the group. Failures go to the container's `DefaultErrorHandler`, which retries with back-off and can then publish the record to a dead-letter topic with `DeadLetterPublishingRecoverer`; `@RetryableTopic` sets up non-blocking retry topics ([[c11-retry-topics]]). `KafkaTemplate.send` returns a `CompletableFuture` (Spring Kafka 3.0+) that completes when the broker acknowledges. The fragment omits `OrderPlaced` and the `billing` service.

### Other options

- **Spring Cloud Stream** abstracts the broker behind "bindings" and functional beans, so the same code can target Kafka or RabbitMQ. It is convenient for simple pipelines but hides Kafka-specific controls.
- **Kafka Streams**, covered above, for stateful processing.
- **Confluent Parallel Consumer**, an open-source library that processes records from one partition concurrently (by key or unordered) while tracking offsets safely, for slow per-record work where partition count limits throughput.
- **Reactive integrations**: SmallRye Reactive Messaging (used by Quarkus) and others. Check a reactive library's maintenance status before adopting it; Reactor Kafka, for example, has been in limited maintenance.

| Library | Choose when |
|---|---|
| `kafka-clients` | Full control, non-Spring apps, libraries, unusual commit strategies |
| Spring for Apache Kafka | Spring Boot services; want listener containers, retries and DLT built in |
| Kafka Streams | Stateful transforms, joins and aggregates over topics |
| Parallel Consumer | Slow per-record processing and more concurrency than partitions |
| Spring Cloud Stream | Broker-agnostic, simple functional pipelines |

Whatever the library, keep the client version current: newer clients get protocol features such as the new consumer rebalance protocol (KIP-848, generally available in Kafka 4.0), and Kafka 4.x brokers dropped support for very old client protocol versions.

## In real systems

A common pattern combines all of these. Debezium source connectors stream changes from service databases into Kafka, often as the relay for the transactional outbox ([[c11-transactional-outbox]]). Domain services built with Spring for Apache Kafka consume and produce events. Some services embed Kafka Streams for local aggregates, such as a running balance per account, and serve them over HTTP using **interactive queries** against the state store. A central data team runs Flink for heavy cross-domain processing, and sink connectors load everything into a warehouse and a search cluster. All of it shares one schema registry so formats stay consistent.

## Trade-offs and alternatives

Each tool removes code but adds something to run or learn. Connect removes integration code but brings a worker cluster and third-party plugins of varying quality. Kafka Streams needs no new cluster but puts state, RocksDB tuning and rebalancing inside your service. SQL engines are quick to start but hard to test and evolve once queries hold state. Flink is powerful but is a platform in its own right. For a single small consumer with simple logic, the plain client or Spring Kafka is often the right amount of machinery.

## Common mistakes

- **Writing a custom consumer for a solved integration.** Check for a maintained connector first; it already handles offsets and restarts.
- **Using SMTs for business logic.** They are stateless per-record tweaks; joins and aggregation belong in Streams or Flink.
- **Joining topics with different partition counts in Streams.** Joins require co-partitioning; Streams rejects or repartitions, so plan keys and counts.
- **Forgetting state restore time.** A large state store rebuilds from its changelog after failover; configure standby replicas.
- **Sharing a `KafkaConsumer` across threads.** It throws `ConcurrentModificationException`; one consumer per thread.
- **Creating a `KafkaProducer` per message.** Expensive and slow; reuse one thread-safe instance.
- **Treating Kafka and Flink as alternatives.** One stores streams, the other computes over them.

## Interview perspective

**"How would you get database changes into Kafka?"** CDC with a Debezium source connector reading the transaction log, rather than dual writes from the application; mention the outbox pattern when events must match business transactions.

**"Kafka Streams or Flink?"** Library inside a service versus a separate cluster; Kafka-only versus many sources; changelog-based versus checkpoint-based recovery. Pick by team ownership, state size and source variety.

**"How does Kafka Streams survive an instance crash?"** Tasks move through the consumer group protocol; state is rebuilt from changelog topics, or taken over from a standby replica; exactly-once v2 keeps outputs and state consistent.

**"Is `KafkaConsumer` thread-safe?"** No, and explain the consequences for concurrency design; the producer is thread-safe.

> [!INTERVIEW] Know the boundaries
> A strong candidate places each tool precisely: Kafka stores and transports, Connect integrates, Streams and Flink compute, Pulsar is an alternative log and queue. Confusing these is a common weak signal in system design rounds.

## Practice

1. Design the Connect pipeline that copies a MySQL `customers` table into Elasticsearch. Name the connectors, the converter, any SMT, and how failed records are handled.
2. A Kafka Streams app groups `clicks` by `userId`, but the topic is keyed by `sessionId`. What does Streams do, what internal topic appears, and what does it cost?
3. Write a ksqlDB or Flink SQL query that counts orders per product in five-minute tumbling windows.
4. A Spring Kafka listener with `concurrency = "8"` reads a topic with 4 partitions. How many threads do useful work, and why?

```quiz
Q: Where does a Kafka Streams application keep the state for an aggregation, and how is it recovered after a crash?
- [ ] In a separate Streams cluster that replicates it automatically
- [x] In a local state store (RocksDB by default) backed by a compacted changelog topic that is replayed on recovery
- [ ] Only in memory; state is lost on crash
- [ ] In ZooKeeper
> Kafka Streams is a library with no cluster of its own. Each store writes its updates to a changelog topic in Kafka; a task that moves to another instance rebuilds the store by replaying that topic, or takes over a warm standby replica.
```

```quiz
Q: Which statement best describes the relationship between Kafka and Apache Flink?
- [ ] Flink is a replacement for Kafka brokers
- [ ] Kafka Streams and Flink are the same engine with different names
- [x] Kafka stores and transports event streams; Flink is a processing engine that commonly reads from and writes to Kafka
- [ ] Flink can only process data stored in Pulsar
> Kafka is the durable log; Flink is a separate distributed engine for computing over streams from many sources, Kafka included. They are usually used together rather than as alternatives.
```

```quiz
Q: In Kafka Connect, what component turns records into bytes in a specific format such as Avro or JSON?
- [ ] The task
- [ ] The single message transform
- [x] The converter
- [ ] The worker's REST API
> Converters handle serialization, independently of connectors, so any connector can use any format. Tasks move data and SMTs make small per-record changes before conversion.
```

## Quick revision {#quick-revision}

- Connect: workers (distributed or standalone), connectors, tasks, converters, SMTs; state in config, offset and status topics; REST API on 8083.
- Source connectors bring data in (Debezium CDC reads transaction logs); sinks write out (JDBC, S3, Elasticsearch).
- Sink delivery at least once, made effectively once by upserts; exactly-once source support since Kafka 3.3; DLQ for sinks via `errors.deadletterqueue.topic.name`.
- Streams: library in your app; KStream (events), KTable (latest per key), GlobalKTable (replicated).
- Tasks per input partition; state in RocksDB plus changelog topics; standby replicas speed failover.
- Rekeying creates repartition topics; joins need co-partitioning; windows: tumbling, hopping, sliding, session.
- `exactly_once_v2` commits offsets, state and outputs atomically.
- ksqlDB: Confluent, runs Streams internally, push and pull queries, Confluent Community License. Flink SQL: Apache, watermarks, many connectors.
- Kafka = log; Flink = processing cluster with checkpoints; Pulsar = alternative log with stateless brokers on BookKeeper.
- `KafkaProducer` thread-safe and shared; `KafkaConsumer` one per thread.
- Spring for Apache Kafka: `KafkaTemplate`, `@KafkaListener`, `DefaultErrorHandler`, `DeadLetterPublishingRecoverer`, `@RetryableTopic`.

## Key takeaways {#key-takeaways}

- Use Kafka Connect for integration with external systems whenever a maintained connector exists; it handles offsets, scaling and failures by configuration.
- Kafka Streams turns topics into streams and tables inside your own application, using Kafka for both scaling (partitions as tasks) and state durability (changelog topics).
- SQL engines speed up common processing, but stateful queries carry the same costs as code and are harder to test and evolve.
- Kafka stores and moves events, Flink computes over them at large scale, and Pulsar is an alternative platform with a different storage architecture.
- In Java, start with Spring for Apache Kafka in Spring services and the plain clients elsewhere, remembering that consumers are single-threaded and producers are shared.
