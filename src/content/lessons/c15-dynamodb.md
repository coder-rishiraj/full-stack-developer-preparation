---
summary: DynamoDB is AWS's serverless key-value and document database that keeps single-digit-millisecond latency at any scale, as long as you design keys around your access patterns. You will learn how partition and sort keys work, how capacity is billed, how Streams feed Lambda, and when to reach instead for ElastiCache or Redshift.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how partition and sort keys determine where items live and which queries are possible
  - Design a table and secondary indexes from a list of access patterns
  - Calculate read and write capacity units and choose between on-demand and provisioned mode
  - Build a change-processing pipeline with DynamoDB Streams and Lambda, including failure handling
  - Choose between DynamoDB, ElastiCache and Redshift for a given data problem
---

## Introduction

A relational database answers almost any question you ask it, because the query planner can join, filter and sort tables at query time. That flexibility has a price at very large scale: a single primary handles all writes, and a badly planned query can scan millions of rows. Some workloads need something different: a shopping cart, a session store, a game leaderboard or an IoT device registry that must answer simple lookups in a few milliseconds whether it holds a thousand items or a hundred billion, and whose traffic can jump tenfold during a sale.

**Amazon DynamoDB** is AWS's fully managed **NoSQL** database for exactly that. It stores **items** (records made of attributes, like JSON documents) in **tables**, spreads them across many storage partitions by hashing a key, and serves each read or write from the one partition that owns it. Because no request touches more than a known slice of data, latency stays in single-digit milliseconds at any size. There are no servers to choose, no versions to patch and no connection pools; you call an HTTPS API.

The trade is that DynamoDB only answers the questions you designed the keys for. There are no joins, and a query must name a partition key. Designing a DynamoDB table therefore starts with the list of **access patterns**, not with entities, which is the opposite of relational modelling.

This lesson covers keys and tables, capacity and billing, Streams with Lambda, and two neighbouring managed data stores you will meet in the same architectures: **ElastiCache** for in-memory caching and **Redshift** for analytics.

## Before you start

- **SQL vs NoSQL** — the general trade-off between relational and key-value or document stores. See [[d5-sql-vs-nosql]] and [[d5-key-value]].
- **Partitioning** — splitting data by key across machines, and why hot keys hurt. See [[d5-data-partitioning]] and [[d5-hot-partitions]].
- **IAM** — every DynamoDB call is an IAM-authorised API request. See [[c15-iam-policies-least-privilege]].
- **Lambda** — for the Streams section. See [[c15-lambda]].
- **Caching** — for the ElastiCache section. See [[d5-caching]].

## The intuition

Picture a huge post office with thousands of sorting rooms. Every parcel carries an address made of two parts: a **building** (the partition key) and a **flat number** (the sort key). The post office runs the building name through a fixed formula to decide which room handles it, so any clerk can find the right room instantly without a central index. Inside the room, parcels for one building are kept on a shelf in flat-number order, so "everything for Building 7, flats 100 to 199" is one quick walk along one shelf.

What the post office cannot do quickly is "every parcel addressed to someone named Rao", because names are not part of the address. It would have to open every room and check every parcel; that is a **Scan**. If you need that lookup often, you set up a second, differently addressed copy of the parcels, which is a **secondary index**.

The analogy also explains hot partitions: if every parcel is addressed to the same building, one room does all the work while the others sit idle, however many rooms the post office has.

## Tables, Partition & Sort Keys {#c15-dynamodb-tables-keys}

A DynamoDB **table** is a collection of **items**. Each item is a set of named **attributes** with types: strings, numbers, binary, Booleans, null, lists, maps, and string/number/binary sets. Apart from the key attributes, items in one table do not need the same attributes; the table is schemaless. An item can be at most **400 KB**, including attribute names, which is why large blobs belong in S3 with only a pointer in DynamoDB (see [[c15-s3]]).

### The primary key

Every table has a **primary key**, chosen at creation and never changeable, in one of two shapes:

- **Simple primary key**: a **partition key** only. Each partition-key value identifies exactly one item. Example: `userId` for a sessions table.
- **Composite primary key**: a **partition key** plus a **sort key**. Many items can share a partition key, and each is unique by the pair. Example: partition key `customerId`, sort key `orderDate#orderId`.

DynamoDB hashes the partition key value to choose which internal **partition** stores the item. A partition is a slice of storage on SSDs, replicated across three Availability Zones in the Region, holding up to about 10 GB and serving up to 3,000 read capacity units and 1,000 write capacity units per second. When a table grows or traffic rises, DynamoDB splits partitions and moves data automatically; you never see or manage them, but their limits are why key design matters.

All items with the same partition key form an **item collection**, stored together and **sorted by sort key**. That ordering is what makes range queries cheap.

### Query, GetItem and Scan

The API gives you three ways to read, and they cost very differently:

- `GetItem` fetches one item by its full primary key. One partition, one item, the cheapest read.
- `Query` takes **one exact partition key** and an optional condition on the sort key: `=`, `<`, `<=`, `>`, `>=`, `BETWEEN` or `begins_with`. It reads a contiguous range of one item collection, optionally in reverse order, in pages of up to 1 MB. A `FilterExpression` can drop items afterwards, but you still pay for every item read before filtering.
- `Scan` reads every item in the table (or index), page by page. On a large table it is slow and expensive and should be reserved for exports and maintenance jobs.

Writes are `PutItem` (create or replace), `UpdateItem` (change attributes in place, including atomic counters such as `ADD views :one`), `DeleteItem`, plus `BatchWriteItem`/`BatchGetItem` for up to 25 writes or 100 reads per call, and `TransactWriteItems`/`TransactGetItems` for all-or-nothing operations across up to 100 items. **Condition expressions** such as `attribute_not_exists(pk)` make a write succeed only if the current item matches, which is how you implement "create only if new" and optimistic locking with a version number.

### Single-table design in miniature

Because there are no joins, related data that is read together is often stored in the **same item collection**, using prefixed keys. The program below models one table where a customer's profile and orders share the partition key `CUSTOMER#7`, and the sort key encodes the type and date. A `TreeMap` per partition key mirrors how DynamoDB keeps an item collection sorted.

```java title="SingleTable.java"
import java.util.*;

public class SingleTable {
    // Partition key -> items sorted by sort key, like one DynamoDB item collection.
    static final Map<String, TreeMap<String, String>> table = new HashMap<>();

    static void put(String pk, String sk, String attrs) {
        table.computeIfAbsent(pk, k -> new TreeMap<>()).put(sk, attrs);
    }

    // Query: exact partition key, then begins_with on the sort key.
    static SortedMap<String, String> queryBeginsWith(String pk, String prefix) {
        TreeMap<String, String> items = table.getOrDefault(pk, new TreeMap<>());
        return items.subMap(prefix, prefix + Character.MAX_VALUE);
    }

    public static void main(String[] args) {
        put("CUSTOMER#7", "PROFILE", "name=Asha");
        put("CUSTOMER#7", "ORDER#2024-11-02#A91", "total=40");
        put("CUSTOMER#7", "ORDER#2024-12-15#B17", "total=125");
        put("CUSTOMER#7", "ORDER#2025-01-03#C08", "total=19");
        put("CUSTOMER#9", "ORDER#2024-12-20#D44", "total=60");

        System.out.println("All orders for customer 7:");
        queryBeginsWith("CUSTOMER#7", "ORDER#").forEach((k, v) -> System.out.println("  " + k + " " + v));
        System.out.println("Customer 7 orders in Dec 2024:");
        queryBeginsWith("CUSTOMER#7", "ORDER#2024-12").forEach((k, v) -> System.out.println("  " + k + " " + v));
    }
}
```

```output
All orders for customer 7:
  ORDER#2024-11-02#A91 total=40
  ORDER#2024-12-15#B17 total=125
  ORDER#2025-01-03#C08 total=19
Customer 7 orders in Dec 2024:
  ORDER#2024-12-15#B17 total=125
```

Both questions touch only customer 7's collection, and both return results already sorted by date because ISO dates sort correctly as strings. The `PROFILE` item is skipped because it does not start with `ORDER#`; a query with no sort-key condition would return the profile and all orders in one request, which is the "join" DynamoDB gives you. Customer 9's order is never read. The real call looks like this with the AWS SDK for Java v2:

```java title="QueryOrders.java (fragment)"
QueryRequest request = QueryRequest.builder()
    .tableName("app")
    .keyConditionExpression("pk = :pk AND begins_with(sk, :prefix)")
    .expressionAttributeValues(Map.of(
        ":pk", AttributeValue.fromS("CUSTOMER#7"),
        ":prefix", AttributeValue.fromS("ORDER#2024-12")))
    .build();
QueryResponse response = dynamoDbClient.query(request);
```

### Secondary indexes

When you need to query by a different attribute, you add an index, which DynamoDB maintains for you:

- A **Global Secondary Index (GSI)** has its own partition key and optional sort key, chosen from any attributes, and is stored as a separate, automatically updated copy of the projected attributes. You can add one at any time (default quota 20 per table). GSIs are updated **asynchronously**, so reads from a GSI are eventually consistent only. Example: a GSI on `status` + `createdAt` to list "all PENDING orders, oldest first".
- A **Local Secondary Index (LSI)** keeps the table's partition key but uses a different sort key, and must be created **with the table** (up to 5). It supports strongly consistent reads, but limits each item collection to 10 GB.

Indexes cost storage and write capacity: every table write that changes an indexed attribute also writes to the index. Project only the attributes the index's queries need.

### Choosing a good partition key

A good partition key has **many distinct values** that receive **roughly even traffic**: user ids, order ids, device ids. A bad one concentrates load: a `status` attribute with three values, a date such as `2025-03-14` when all of today's writes land on it, or a celebrity account in a social app. DynamoDB's **adaptive capacity** shifts throughput towards busy partitions and can isolate a very hot item onto its own partition, but a single partition-key value can still not exceed the per-partition limits. For known hot keys, **write sharding** adds a suffix (`2025-03-14#0` to `#9`) to spread writes, at the cost of querying all suffixes to read.

### Consistency, TTL and other table features

Reads are **eventually consistent** by default: they might miss a write from the last moment. Pass `ConsistentRead=true` on `GetItem` or `Query` against the table or an LSI for a **strongly consistent** read that reflects all acknowledged writes, at twice the read cost. **Time to Live (TTL)** deletes items whose chosen timestamp attribute (epoch seconds) has passed, typically within a few days of expiry and at no write cost, which suits sessions and temporary tokens. **Point-in-time recovery** keeps continuous backups for up to 35 days. **Global tables** replicate a table across Regions with multi-active writes.

> [!MISTAKE] Modelling DynamoDB like a relational schema
> One table per entity, normalised, followed by "joins" in application code leads to many round trips and Scans. List the access patterns first ("get cart by user", "list orders by customer, newest first", "find pending orders") and design keys and GSIs so each pattern is a `GetItem` or a single `Query`.

## On-Demand vs Provisioned Capacity {#c15-dynamodb-capacity}

DynamoDB charges for throughput in **capacity units** and offers two ways to pay for them. **On-demand** mode bills each request and scales automatically. **Provisioned** mode reserves a fixed number of units per second, which is cheaper when traffic is steady and predictable. To choose, you first need to know how many units a request consumes.

### Capacity units

- One **write capacity unit (WCU)** is one write per second of an item up to **1 KB**. Larger items round up: a 3.5 KB item costs 4 WCU per write.
- One **read capacity unit (RCU)** is one **strongly consistent** read per second of an item up to **4 KB**, or two **eventually consistent** reads of that size. A 3.5 KB item costs 1 RCU strongly consistent or 0.5 RCU eventually consistent.
- **Transactional** reads and writes (`TransactGetItems`, `TransactWriteItems`) cost twice as much.
- A `Query` adds up the size of all items it reads (before any filter) and then rounds up to the next 4 KB, so reading many small items in one query is cheaper than reading them one by one.

In on-demand mode the same arithmetic counts **read request units** and **write request units**, billed per million. The program below sizes a table for an order service.

```java title="Capacity.java"
public class Capacity {
    // WCU: 1 per 1 KB (rounded up) per write. RCU: 1 per 4 KB strongly consistent read.
    static long wcuPerWrite(int itemBytes) {
        return (itemBytes + 1023) / 1024;
    }

    static double rcuPerRead(int itemBytes, boolean strong) {
        long units = (itemBytes + 4095) / 4096;
        return strong ? units : units / 2.0; // eventually consistent costs half
    }

    public static void main(String[] args) {
        int item = 3_500;              // a 3.5 KB order item
        int writesPerSec = 200;
        int readsPerSec = 1_000;

        long wcu = wcuPerWrite(item) * writesPerSec;
        double strongRcu = rcuPerRead(item, true) * readsPerSec;
        double eventualRcu = rcuPerRead(item, false) * readsPerSec;

        System.out.println("WCU per write: " + wcuPerWrite(item));
        System.out.println("Table WCU needed: " + wcu);
        System.out.println("RCU (strong): " + strongRcu);
        System.out.println("RCU (eventual): " + eventualRcu);
        System.out.println("Transactional writes double it: " + 2 * wcu);
    }
}
```

```output
WCU per write: 4
Table WCU needed: 800
RCU (strong): 1000.0
RCU (eventual): 500.0
Transactional writes double it: 1600
```

Two lessons fall out of the numbers. Item size matters for writes: trimming this item below 3 KB would save a quarter of the write capacity. And eventual consistency halves the read bill, so use strong reads only where a stale read would be a bug. Remember that each GSI the item is written to consumes its own write capacity on top.

### On-demand mode

With **on-demand** capacity you set no throughput. DynamoDB accepts whatever arrives and bills per request. A new on-demand table instantly handles bursts up to double its previous peak, and keeps adapting as traffic grows; a sudden jump far beyond that, from a cold table, can still be throttled briefly while partitions split. You can set an optional maximum throughput per table to cap runaway cost. On-demand is the default recommendation for new applications, spiky or unknown traffic, and dev tables that are idle most of the day, because you pay nothing for idle capacity.

### Provisioned mode

With **provisioned** capacity you declare RCUs and WCUs for the table and each GSI. Requests above that rate are **throttled**: the API returns `ProvisionedThroughputExceededException` (the SDKs retry with backoff automatically, so you see higher latency first and errors later). DynamoDB keeps up to 300 seconds of unused capacity as **burst capacity** to absorb short spikes, but you should not plan on it.

**Auto scaling** adjusts provisioned capacity between a minimum and maximum to keep utilisation near a target (for example 70%), using CloudWatch alarms. It reacts within minutes, so it handles daily curves well and sudden spikes badly. Provisioned mode with auto scaling is usually cheaper than on-demand for steady, predictable traffic, and **reserved capacity** (a one- or three-year commitment) lowers the price further.

### Choosing

| | On-demand | Provisioned (+ auto scaling) |
|---|---|---|
| You manage | Nothing (optional max) | Min, max, target utilisation |
| Spiky or unknown traffic | Handles well | Throttles until scaling catches up |
| Steady high traffic | More expensive | Cheaper, more so with reserved capacity |
| Idle cost | Zero for throughput | Pay for provisioned minimum |
| Throttling risk | Rare (extreme sudden jumps, hot keys) | When traffic exceeds provisioned |

You can switch a table between modes, but AWS limits how often, so check the current quota before planning frequent switches. Independently of capacity mode, the **table class** (Standard or Standard-Infrequent Access) trades lower storage price for higher request price, which suits large tables that are rarely read.

> [!NOTE] Throttling is often a key-design problem
> If a table with plenty of total capacity still throttles, look at CloudWatch Contributor Insights for hot keys. Capacity spreads across partitions, and one overloaded partition key throttles whatever the table total says.

## Streams & Lambda Integration {#c15-dynamodb-streams-lambda}

Many systems need to react when data changes: send a confirmation email when an order is created, update a search index, keep a materialised count, or copy changes to an analytics store. Polling the table for changes is wasteful and misses deletes. **DynamoDB Streams** is a built-in, time-ordered log of every item-level change to a table, and **AWS Lambda** can read that log and run your code for each batch of changes. This is the **change data capture (CDC)** pattern (see [[d5-cdc-materialized-views]]) with no infrastructure to run.

### What a stream contains

When you enable a stream on a table, every `PutItem`, `UpdateItem` and `DeleteItem` that actually changes an item (including TTL expiries) produces a **stream record**. You choose the **stream view type**, which sets what each record carries:

| View type | Record contains |
|---|---|
| `KEYS_ONLY` | Only the key attributes of the changed item |
| `NEW_IMAGE` | The whole item after the change |
| `OLD_IMAGE` | The whole item before the change |
| `NEW_AND_OLD_IMAGES` | Both, so you can compute what changed |

Records are kept for **24 hours**. Each record appears in the stream exactly once, and records for the **same item** appear in the order the changes happened. Internally a stream is split into **shards** that follow the table's partitions, so ordering is guaranteed per item, not across the whole table.

DynamoDB can alternatively send changes to **Kinesis Data Streams**, which offers longer retention (up to a year) and more consumers, but does not guarantee per-item order or exactly-once appearance, so consumers must handle duplicates and reorder by timestamp.

### How Lambda reads a stream

You connect them with an **event source mapping**: a Lambda-managed poller that reads each shard, collects records into batches (configurable batch size and batching window) and invokes your function synchronously with a batch. One shard is processed by one invocation at a time by default to preserve order; the **parallelization factor** (up to 10) processes several batches per shard concurrently while still keeping order per partition key.

```mermaid title="Orders table change pipeline"
flowchart LR
    A["App writes order"] --> T["DynamoDB table"]
    T --> S["Stream: NEW_AND_OLD_IMAGES"]
    S --> M["Event source mapping (poller)"]
    M -->|"batch of records"| L["Lambda function"]
    L --> E["Send email / update index"]
    M -->|"after retries fail"| D["On-failure destination (SQS)"]
```

A handler in Java receives a `DynamodbEvent` (from the `aws-lambda-java-events` library) and loops over the records:

```java title="OrderStreamHandler.java (fragment)"
public class OrderStreamHandler implements RequestHandler<DynamodbEvent, StreamsEventResponse> {
    @Override
    public StreamsEventResponse handleRequest(DynamodbEvent event, Context context) {
        List<StreamsEventResponse.BatchItemFailure> failures = new ArrayList<>();
        for (DynamodbEvent.DynamodbStreamRecord record : event.getRecords()) {
            try {
                if ("INSERT".equals(record.getEventName())) {
                    var newImage = record.getDynamodb().getNewImage();
                    sendConfirmation(newImage.get("orderId").getS());
                }
            } catch (Exception e) {
                // Report the first failed record; Lambda retries from there.
                failures.add(new StreamsEventResponse.BatchItemFailure(
                    record.getDynamodb().getSequenceNumber()));
                break;
            }
        }
        return new StreamsEventResponse(failures);
    }
}
```

`getEventName()` is `INSERT`, `MODIFY` or `REMOVE`. The function needs IAM permissions to read the stream (`dynamodb:GetRecords`, `GetShardIterator`, `DescribeStream`, `ListStreams`), usually through the `AWSLambdaDynamoDBExecutionRole` managed policy (see [[c15-lambda-iam-permissions]]).

### Failure handling

The default behaviour surprises people: if the function throws, Lambda **retries the whole batch until it succeeds or the records expire** after 24 hours. Because the shard is processed in order, one bad record (a "poison pill") blocks every later change on that shard for up to a day. Configure the mapping deliberately:

- **Report batch item failures** (as in the handler above) so Lambda retries from the failed record rather than reprocessing records that succeeded.
- **Maximum retry attempts** and **maximum record age** bound how long Lambda keeps trying.
- **Bisect batch on function error** splits a failing batch in two to isolate the bad record.
- An **on-failure destination** (an SQS queue or SNS topic) receives metadata about records that were given up on, so you can inspect and replay them.
- **Event filtering** (for example only `INSERT` events where `status` is `PAID`) drops records before invoking the function, which cuts cost.

Because retries reprocess records, the function must be **idempotent**: sending the same confirmation twice should be prevented, for example with a conditional write to a "processed" table keyed by event id. Lambda's processing is at-least-once even though the stream holds each record once. See [[c15-lambda-event-sources]] for event source mappings in general.

## ElastiCache Overview {#c15-elasticache-overview}

**Amazon ElastiCache** is AWS's managed in-memory data store, offering **Valkey**, **Redis OSS** and **Memcached** engines. It keeps data in RAM, so reads and writes take well under a millisecond, and it is used mainly as a **cache** in front of a slower database, and as a store for short-lived data such as sessions, rate-limit counters and leaderboards. It belongs in this module because "DynamoDB or ElastiCache?" and "RDS plus ElastiCache" are everyday design choices.

### Why a cache

Even a fast database query costs a network round trip, disk or buffer reads, and CPU on a shared server. If the same product page is read 10,000 times a minute and changes once an hour, computing it 10,000 times is waste. The **cache-aside** pattern keeps a copy in memory: the application first asks the cache; on a **miss** it reads the database, stores the result in the cache with a TTL, and returns it; on a **hit** it skips the database entirely. Writes update the database and delete (invalidate) the cached key. Caching patterns, invalidation and stampedes are covered in [[d5-cache-aside-read-through]], [[d5-cache-invalidation]] and [[d5-cache-stampede]].

### Engines and deployment options

**Valkey** is the open-source fork of Redis that AWS now recommends and prices lower; it is compatible with Redis OSS 7.2 commands and clients. Valkey and Redis OSS offer rich data structures (strings, hashes, lists, sets, sorted sets, streams), atomic operations, Lua scripting, pub/sub, optional persistence and **replication**: a primary node with up to five replicas, with **Multi-AZ automatic failover** promoting a replica if the primary fails. **Cluster mode** shards keys across multiple primaries for more memory and write throughput. **Memcached** is simpler: a multi-threaded, non-persistent key-value cache with no replication, suitable when you only need a plain cache and accept losing it on node failure.

You can run node-based clusters (choose node types such as `cache.r7g.large`, number of shards and replicas) or **ElastiCache Serverless**, which scales memory and compute automatically and bills by data stored and requests. Like RDS, ElastiCache lives in private subnets of your VPC, protected by security groups, with in-transit and at-rest encryption and authentication options.

### ElastiCache, DynamoDB and DAX

DynamoDB is already fast, so why add a cache? Because microseconds versus milliseconds matters for very hot reads, because cached reads cost no RCUs, and because ElastiCache offers structures DynamoDB lacks (sorted-set leaderboards, atomic counters with expiry). For DynamoDB specifically, AWS also offers **DynamoDB Accelerator (DAX)**, a write-through cache that speaks the DynamoDB API, so application code barely changes. ElastiCache is the general-purpose choice that works in front of anything: RDS, DynamoDB or an external API.

The limit to remember: a cache is a copy. Data in it can be stale, and with Memcached or without persistence it can disappear on restart. Keep the source of truth in a durable database.

## Redshift Overview {#c15-redshift-overview}

**Amazon Redshift** is AWS's managed **data warehouse**: a SQL database designed for **analytics** over very large datasets, such as "revenue by country by week for the last three years" across billions of rows. It is the opposite end of the spectrum from DynamoDB. DynamoDB and RDS are built for **Online Transaction Processing (OLTP)**: many small reads and writes of individual records. Redshift is built for **Online Analytical Processing (OLAP)**: fewer, much larger queries that aggregate columns across most of the data.

### Why a separate system

Running a three-year aggregation on the production PostgreSQL database would scan huge tables, fill the buffer cache with cold data and slow down customer requests. DynamoDB cannot run such queries at all without a full Scan. Redshift makes them fast with three design choices:

- **Columnar storage**: values of each column are stored together, so a query that uses 3 of 80 columns reads only those 3, and similar values compress very well.
- **Massively parallel processing (MPP)**: a **leader node** parses the SQL and plans the query, then **compute nodes** (split into slices) each process their share of the data in parallel, and the leader combines the results.
- **Zone maps and sort keys**: Redshift records the minimum and maximum of each block, so a filter on a sorted column such as `event_date` skips blocks that cannot match.

### Using it

Redshift speaks SQL derived from PostgreSQL, so BI tools and JDBC drivers connect normally, though many PostgreSQL features (indexes, most constraints enforcement, many types) differ or are absent. Data is loaded in bulk, typically with `COPY` from files in S3, or continuously through **zero-ETL integrations** from Aurora, RDS and DynamoDB, or streaming ingestion from Kinesis. **Redshift Spectrum** queries data in S3 directly without loading it. Table design choices include the **distribution style** (`AUTO`, `EVEN`, `KEY` to co-locate rows that join, or `ALL` to copy small dimension tables to every node) and the **sort key**.

Deployment comes as **provisioned clusters** (RA3 node types with managed storage that separates compute from S3-backed storage) or **Redshift Serverless**, which scales compute automatically and bills for capacity used while queries run.

### When to use it, and when not

Use Redshift for dashboards, reporting and ad hoc analysis over large historical data, fed from your operational databases. Do not use it as an application database: single-row inserts and updates are slow and costly, and concurrency is designed for analysts and reports, not thousands of user requests. For occasional queries over files in S3, **Athena** (serverless SQL over S3) can be cheaper than running a warehouse.

| Store | Shape | Best at | Not for |
|---|---|---|---|
| RDS / Aurora | Relational, row store | Transactions, joins, flexible queries | Unlimited write scale, huge analytics |
| DynamoDB | Key-value / document | Known access patterns at any scale | Ad hoc queries, joins |
| ElastiCache | In-memory key-value | Sub-millisecond hot reads, counters | Source of truth |
| Redshift | Columnar warehouse | Aggregations over billions of rows | Per-request application traffic |

## How it works internally

A DynamoDB request goes to a fleet of **request routers**. The router authenticates the call with IAM, hashes the partition key, and looks up which **storage node group** holds that key range. Each partition is replicated to three storage nodes in different AZs using a Paxos-based protocol with one **leader**. A write goes to the leader, which persists it and replicates to the followers; it is acknowledged once two of the three replicas have durably logged it. A strongly consistent read goes to the leader; an eventually consistent read can go to any replica, which is why it is cheaper and might be slightly behind.

When a partition grows past its size or throughput limits, DynamoDB splits it, and the router's metadata updates. Adaptive capacity monitors per-partition traffic and rebalances. GSIs are separate tables maintained by an asynchronous propagation process, and streams are fed from the same replication log, which is why stream records for one item preserve order.

## In real systems

Typical uses of DynamoDB: user sessions and shopping carts (simple key, TTL for expiry), user profiles and settings, idempotency keys for payment APIs (conditional writes), device state for IoT, order history (customer as partition key, date as sort key), and as the backing store for serverless applications built on API Gateway and Lambda, where its HTTP API avoids the connection-pool problems a relational database has under Lambda.

A common architecture combines the stores in this lesson: the write path stores orders in DynamoDB; a stream triggers Lambda to send emails and update an OpenSearch index; a zero-ETL integration feeds Redshift for business reporting; and ElastiCache holds the product catalogue and rate limits in front of an Aurora database that owns inventory and payments.

## Trade-offs and alternatives

DynamoDB gives predictable low latency at any scale, no servers or patches, Multi-AZ durability by default, fine-grained IAM, and pay-per-request pricing that drops to almost nothing when idle. It costs flexibility: no joins, limited query shapes, 400 KB items, GSIs that are eventually consistent, and a design that must be revisited when new access patterns appear. Scans and badly chosen keys get expensive fast. Transactions exist but cost double and cover at most 100 items.

Choose **RDS or Aurora** when relationships and ad hoc queries matter more than unlimited scale, or the team needs SQL reporting on the same data (see [[c15-rds]]). Choose **ElastiCache** as a layer for speed, never as the only copy. Choose **Redshift** or Athena for analytics. Other NoSQL options include **DocumentDB** (MongoDB-compatible) for document workloads and **Keyspaces** (Cassandra-compatible) for wide-column workloads.

## Common mistakes

- **Designing tables before access patterns.** Leads to Scans and client-side joins. Write the access patterns first and derive keys and GSIs.
- **Low-cardinality or time-based partition keys.** `status` or today's date creates hot partitions and throttling. Use high-cardinality keys, or shard hot keys with a suffix.
- **Using Scan or FilterExpression as a query.** Filters run after items are read and billed. Model a key or GSI for the pattern instead.
- **Expecting strong consistency from a GSI.** GSIs are always eventually consistent; read the base table when you need the latest value.
- **Storing large blobs in items.** The 400 KB limit and per-KB write cost make it expensive. Store the file in S3 and a key in DynamoDB.
- **Leaving stream-triggered Lambdas with default retries.** One poison record blocks a shard for 24 hours. Set max retries, bisect, partial batch responses and an on-failure destination, and make handlers idempotent.
- **Treating a cache as the database.** ElastiCache data can be stale or lost; keep the source of truth durable.
- **Running analytics on the OLTP store.** Heavy reports belong in Redshift or Athena, fed by streams or zero-ETL.

## Interview perspective

**"Design the DynamoDB table for an order system."** Start with access patterns: get order by id, list a customer's orders newest first, list pending orders for the warehouse. Then: partition key `CUSTOMER#id`, sort key `ORDER#date#id` (query with `ScanIndexForward=false`), a GSI on `status` and `createdAt` for the warehouse view (sharded if PENDING is hot), and a GSI or separate item for lookup by order id. Mention conditional writes for idempotency and Streams for downstream side effects.

**"On-demand or provisioned?"** On-demand for new, spiky or idle-heavy workloads; provisioned with auto scaling and reserved capacity for steady, high traffic. Show the WCU/RCU arithmetic.

**"How do you react to changes in DynamoDB?"** Streams with a Lambda event source mapping; ordering per item; 24-hour retention; at-least-once processing so idempotent handlers; failure controls. Contrast with Kinesis Data Streams for longer retention.

**Follow-ups:** what causes throttling with spare table capacity (hot partitions); GSI vs LSI; when you would add DAX or ElastiCache; why Redshift instead of querying DynamoDB. A weak answer treats DynamoDB as "a faster MySQL" or proposes Scans for regular queries.

## Practice

1. List five access patterns for a URL-shortener service and design the DynamoDB keys and any GSIs so that each is a `GetItem` or `Query`.
2. An item is 6 KB. Compute the cost of 100 strongly consistent reads, 100 eventually consistent reads and 100 transactional writes per second. Check your answer by adapting `Capacity.java`.
3. Extend `SingleTable.java` with a `between(pk, from, to)` query that returns customer 7's orders between two dates, and explain why it never reads customer 9's items.
4. A stream-triggered Lambda has been failing on one malformed record for six hours and newer orders on that shard are not processed. Describe what is happening and the four mapping settings you would change.
5. For a news site, decide which data lives in Aurora, DynamoDB, ElastiCache and Redshift, and justify each choice in one sentence.

```quiz
Q: A table uses `status` (values PENDING, SHIPPED, DELIVERED) as its partition key and throttles even though total provisioned capacity is far above traffic. Why?
- [ ] DynamoDB charges extra for string partition keys
- [x] With only three key values, nearly all traffic lands on a few partitions, which hit per-partition limits
- [ ] Provisioned tables cannot exceed 1,000 WCU in total
- [ ] Eventually consistent reads are throttled before strong reads
> Capacity is consumed per partition, and a single partition-key value cannot exceed per-partition throughput (about 1,000 WCU and 3,000 RCU). Three distinct values concentrate traffic, so the table total is irrelevant. Use a high-cardinality key, or shard the hot values with suffixes.
```

```quiz
Q: An item is 2.5 KB. How many WCUs does one standard write consume, and how many RCUs does one eventually consistent read consume?
- [ ] 2.5 WCU and 0.625 RCU
- [x] 3 WCU and 0.5 RCU
- [ ] 1 WCU and 1 RCU
- [ ] 3 WCU and 1 RCU
> Writes round up to whole 1 KB units, so 2.5 KB costs 3 WCU. Reads round up to 4 KB units, so the item is one unit; strongly consistent costs 1 RCU and eventually consistent costs half, 0.5 RCU. Capacity is never charged in fractional KB.
```

```quiz
Q: A Lambda function processes a DynamoDB stream with default settings and throws on one malformed record. What happens?
- [ ] The record is skipped and the next batch is processed
- [ ] The record is sent to a dead-letter queue automatically
- [x] Lambda retries the batch until it succeeds or the records expire, blocking later records on that shard
- [ ] The stream is disabled until you fix the function
> Stream event source mappings preserve order per shard, so by default they retry the failing batch until success or the 24-hour expiry. Nothing goes to a queue unless you configure an on-failure destination. Use partial batch responses, bisect on error, retry limits and a destination.
```

## Quick revision {#quick-revision}

- DynamoDB: serverless key-value/document store; items up to 400 KB; schemaless apart from keys; HTTPS API, IAM-authorised.
- Primary key: partition key only, or partition + sort key; fixed at creation. Partition key is hashed to a partition (~10 GB, ~3,000 RCU / 1,000 WCU each), replicated across 3 AZs.
- Item collection = items sharing a partition key, sorted by sort key.
- `GetItem` (full key) < `Query` (one partition key + sort-key condition: =, <, <=, >, >=, BETWEEN, begins_with) << `Scan` (whole table). Filters are applied after reading and still billed.
- GSI: any keys, add anytime, async, eventually consistent only, own capacity. LSI: same partition key, new sort key, at creation, strong reads allowed, 10 GB per collection.
- Design from access patterns; single-table design with prefixed keys; high-cardinality partition keys; shard hot keys.
- Consistency: eventual by default; strong = 2x cost, not on GSIs. TTL deletes expired items for free. PITR 35 days. Global tables multi-Region.
- WCU = 1 KB write/s; RCU = 4 KB strong read/s or 2 eventual; transactions 2x; Query sums sizes then rounds to 4 KB.
- On-demand: pay per request, no planning, good for spiky/new/idle. Provisioned: set RCU/WCU, auto scaling, reserved capacity, throttles above limit.
- Streams: item-level change log, 24 h, per-item ordering, view types KEYS_ONLY / NEW_IMAGE / OLD_IMAGE / NEW_AND_OLD_IMAGES.
- Lambda event source mapping polls shards; default retries until expiry; use partial batch response, bisect, max retries/age, on-failure destination, filters; idempotent handlers.
- ElastiCache: Valkey / Redis OSS / Memcached in memory; cache-aside; replicas + Multi-AZ failover, cluster mode sharding, Serverless option; never the source of truth. DAX = DynamoDB-specific cache.
- Redshift: columnar MPP warehouse for OLAP; leader + compute nodes; COPY from S3, zero-ETL, Spectrum; distribution and sort keys; not for OLTP.

## Key takeaways {#key-takeaways}

- DynamoDB is fast at any scale because every request is routed to one partition by its key; that only works if your keys match your access patterns.
- Design from access patterns: partition key for distribution, sort key for ranges, GSIs for alternative lookups, and never rely on Scans.
- Capacity is arithmetic on item size and consistency; on-demand suits unknown traffic, provisioned with auto scaling suits steady traffic.
- Streams plus Lambda give change data capture with per-item ordering, but default retries can block a shard, so configure failure handling and keep handlers idempotent.
- ElastiCache speeds up reads in front of any database but is a copy, not the source of truth.
- Redshift is for analytics over huge datasets; keep it separate from the OLTP databases that serve users.
