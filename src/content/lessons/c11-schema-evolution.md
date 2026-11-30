---
summary: Events in Kafka outlive the code that wrote them, so their structure has to change without breaking readers. You will learn how Avro, JSON Schema and Protobuf encode data, how a schema registry stores versions and stamps every record with a schema id, what backward, forward and full compatibility really guarantee, and how to ship changes that would otherwise break consumers.
difficulty: intermediate
minutes: 60
objectives:
  - Compare Avro, JSON (with JSON Schema) and Protobuf for Kafka payloads and choose one for a given team
  - Explain how a schema registry assigns schema ids and how serializers use the wire format to find a record's schema
  - Predict whether a schema change is backward, forward or fully compatible, and which side must deploy first
  - Choose a compatibility mode, including the transitive variants, for a topic
  - Design a rollout for a breaking change using a new field, a new topic or dual publishing
---

## Introduction

A Kafka topic is not a queue that empties every few seconds. It is a log that keeps records for days, weeks or forever ([[c11-retention]]), and it is read by consumers owned by other teams who deploy on their own schedules. The record a producer writes on Monday may be read on Friday by a consumer that was compiled last month, and replayed next year by a service that does not exist yet.

That makes the shape of the data a **contract**. When the producing team adds a field, renames one or changes a type, every reader that has not been updated still has to cope with the new records, and every reader that has been updated still has to cope with the old records sitting in the log. If either side cannot, deserialization throws, the consumer stops at that offset, and the partition stops moving until someone intervenes.

**Schema evolution** is the discipline of changing that contract safely. It has three parts, and this lesson teaches them in order:

1. A **serialization format with a schema** (Avro, Protobuf or JSON Schema), so the contract is written down and machine-checkable.
2. A **schema registry**, a service that stores every version of each schema and gives each one an id that travels with the data.
3. **Compatibility rules**, checked by the registry before a new version is accepted, so a producer cannot publish data its readers cannot decode.

The final section covers what to do when a change cannot be made compatible. The lesson describes Confluent Schema Registry (version 7.x) because it is the most widely used; Apicurio Registry and AWS Glue Schema Registry follow the same ideas with different APIs.

## Before you start

- [[c11-serialization]] — what serializers and deserializers do in the producer and consumer, and why Kafka itself only sees bytes.
- [[c11-topics]] — topics, partitions, offsets and retention: why old records remain readable.
- [[c11-producer-api]] and [[c11-consumer-api]] — where serializer and deserializer classes are configured.
- [[a6-serialization]] — general serialization concepts (text versus binary encodings) if they are new to you.

## The intuition

Think of a paper form used by a government office for years. Old completed forms sit in the archive; new forms are printed with an extra box. A clerk reading an old form with the new instructions must know what to assume for the missing box ("if blank, the answer is No"). A clerk still using the old instructions must be able to ignore a box they do not understand. What the office must never do is reuse box 7, which used to mean "date of birth", to mean "phone number": every archived form would then be misread silently.

Those three rules map directly onto schema evolution. A missing new field needs a **default**. An unknown field must be **ignorable**. And a field's identity (its name in Avro, its number in Protobuf) must **never be reused** with a different meaning. The analogy stops at one point: a clerk can spot nonsense, but a deserializer reading a reused binary field gets plausible-looking wrong values with no error at all.

## Why Kafka needs explicit schemas

Kafka brokers store byte arrays. They never parse a record's key or value. The producer's serializer turns an object into bytes and the consumer's deserializer turns bytes back into an object, so the two must agree on the format, and the broker cannot enforce that agreement.

The simplest choice is plain JSON with no schema: `{"orderId":"o-1","amount":19.99}`. It works until the first change. If the producer renames `amount` to `total`, a consumer using Jackson with `FAIL_ON_UNKNOWN_PROPERTIES` enabled throws, and one with it disabled silently gets `amount = 0.0`. Nothing stops the producer from deploying, and nothing tells it which consumers exist. Schemas plus a registry move the failure from "consumer crashes in production" to "producer's schema registration is rejected in CI".

## Avro, JSON and Protobuf {#c11-avro-json-protobuf}

Three serialization formats dominate Kafka payloads: **Apache Avro**, **JSON** (optionally described by JSON Schema) and **Protocol Buffers (Protobuf)**. All three can describe a record's fields and types; they differ in how compact the bytes are, how a reader matches fields, and how evolution works.

### Avro

Avro schemas are written in JSON. A record schema lists fields in order, each with a name and a type:

```json title="Order.avsc (v1)"
{
  "type": "record",
  "name": "Order",
  "namespace": "com.shop.events",
  "fields": [
    {"name": "orderId", "type": "string"},
    {"name": "amount",  "type": "double"}
  ]
}
```

The binary encoding contains **no field names and no field tags**. It writes the values one after another in schema order: a string is a length followed by UTF-8 bytes, a `double` is 8 bytes, an `int` or `long` is a variable-length zig-zag integer. That makes Avro very compact, but it has a consequence that shapes everything else: **you cannot read Avro bytes without the exact schema that wrote them**. The bytes do not say where one field ends and the next begins.

Avro solves evolution with **schema resolution**. A reader supplies two schemas: the **writer's schema** (the one used to produce the bytes) and its own **reader's schema** (the one its code expects). The Avro library decodes with the writer's schema and then maps fields to the reader's schema **by name**:

- A field in both schemas is copied across (with allowed type promotions: `int` to `long`, `float` or `double`; `long` to `float` or `double`; `float` to `double`; `string` to and from `bytes`).
- A field only in the writer's schema is skipped.
- A field only in the reader's schema is filled from its **default**. If it has no default, resolution fails.

Optional values are expressed as a **union** with `null`, and the default must match the first branch of the union, which is why the idiom is `{"name": "coupon", "type": ["null", "string"], "default": null}`. Avro also supports **aliases** on the reader side, so a reader can say "my field `total` was once called `amount`".

In Java you can work with Avro as `GenericRecord` (a map-like object driven by the schema at runtime) or as **specific records**, classes generated from `.avsc` files by the Avro Maven or Gradle plugin. Generated classes give compile-time safety; generic records suit tools that handle arbitrary topics.

### JSON and JSON Schema

JSON is text, self-describing and readable in any tool, which is why many teams start with it. Field names are repeated in every record, so it is several times larger than Avro and slower to parse. On its own it has no schema; **JSON Schema** adds one:

```json title="order.schema.json"
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "type": "object",
  "properties": {
    "orderId": {"type": "string"},
    "amount":  {"type": "number"}
  },
  "required": ["orderId", "amount"],
  "additionalProperties": false
}
```

JSON Schema was designed for *validation*, not for reading old data with new code, so evolution is less natural. Readers match fields by name, there is no reader/writer resolution step, and compatibility depends heavily on the **content model**: with `"additionalProperties": false` (a closed model) a reader rejects any field it does not know, so adding a field breaks old readers; with an open model, unknown fields are allowed but nothing is checked about them. Confluent Schema Registry supports JSON Schema and applies its own compatibility rules to these models, and the rules are subtle enough that most teams with heavy evolution needs prefer Avro or Protobuf.

### Protobuf

Protobuf schemas are `.proto` files, and every field has a **field number**:

```protobuf title="order.proto"
syntax = "proto3";
package shop.events;

message Order {
  string order_id = 1;
  double amount = 2;
  reserved 3;            // a removed field's number, never to be reused
  reserved "coupon";
  string currency = 4;
}
```

The binary encoding writes each present field as a **tag** (the field number plus a wire type) followed by its value. A reader matches fields **by number**, not by name, and skips any tag it does not recognise. That has three practical effects. Protobuf bytes can be partially decoded without the writer's schema. Renaming a field is safe on the wire (but not for the JSON mapping of Protobuf, which uses names). And reusing a field number for a different meaning is catastrophic, which is why removed numbers and names should be listed under `reserved`; the compiler then refuses to reuse them.

In proto3, scalar fields have no "missing" state by default: an absent `double` reads as `0.0` and an absent `string` as `""`. A reader cannot tell "zero" from "not sent" unless the field is declared `optional` (supported again since protoc 3.15) or wrapped in a message type.

### Choosing

| | Avro | JSON + JSON Schema | Protobuf |
|---|---|---|---|
| Encoding | Binary, no names or tags | Text, names in every record | Binary, numeric tags |
| Size and speed | Smallest, fast | Largest, slowest | Small, fast |
| Read without writer's schema | No | Yes | Partly (unknown fields skipped) |
| Field matched by | Name (plus aliases) | Name | Number |
| Defaults | Explicit per field | Not part of reading | Implicit zero values |
| Code generation | Optional | Optional | Normal workflow |
| Typical home | Kafka and Hadoop ecosystems | Web APIs, low-volume topics | gRPC shops, polyglot services |

A sensible default: **Avro** if the organisation is centred on Kafka and data platforms (Kafka Connect, ksqlDB and most connectors handle it natively); **Protobuf** if services already share `.proto` contracts through gRPC; **JSON Schema** when human readability or browser-facing tooling matters more than size, and changes are infrequent. Whichever you pick, use it with a registry.

## Schema Registry {#c11-schema-registry}

A **schema registry** is a separate service that stores schemas, assigns each one a numeric id, keeps the version history of each **subject** (a named stream of schema versions), and checks every new version against a compatibility rule before accepting it. Producers and consumers talk to it over HTTP. It is the piece that lets an Avro consumer find the writer's schema for any record, and the piece that stops an incompatible schema from reaching the topic.

### Subjects, versions and ids

Three identifiers are easy to confuse:

- A **subject** is a name, such as `orders-value`. It has an ordered list of versions and a compatibility setting.
- A **version** is the position of a schema within a subject: version 1, 2, 3.
- A **schema id** is a registry-wide unique integer for a distinct schema. If two subjects register the identical schema, they share one id.

By default the subject name comes from the **TopicNameStrategy**: `<topic>-value` for the record value and `<topic>-key` for the key. That ties one schema lineage to one topic, which suits a topic carrying one event type. Two alternatives exist for topics carrying several event types (for example `OrderPlaced` and `OrderCancelled` on one topic, to keep per-order ordering): **RecordNameStrategy** uses the record's fully qualified name as the subject, and **TopicRecordNameStrategy** uses `<topic>-<fully qualified name>`. You select one with the serializer setting `value.subject.name.strategy`.

### The wire format

When a producer configured with `KafkaAvroSerializer` sends an object, the serializer:

1. derives the subject (say `orders-value`) and looks up the schema's id, first in its local cache and otherwise by calling the registry (registering the schema if `auto.register.schemas` is true, the default);
2. encodes the object with Avro;
3. writes a 5-byte header in front of the payload: a **magic byte** `0`, then the schema id as a 4-byte big-endian integer.

The consumer's `KafkaAvroDeserializer` reverses this: read the magic byte, read the id, fetch the writer's schema by id (cached after the first time), and decode using resolution against the reader's schema. For Protobuf the header is followed by a short list of varint message indexes saying which message in the `.proto` file was used; JSON Schema uses the same 5-byte header.

This framing is plain bytes, so it can be demonstrated without any Kafka library:

```java title="WireFormat.java"
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

public class WireFormat {
    // Builds the Confluent framing: magic byte 0, 4-byte schema id, then the payload.
    static byte[] frame(int schemaId, byte[] payload) {
        ByteBuffer buf = ByteBuffer.allocate(1 + 4 + payload.length); // big-endian by default
        buf.put((byte) 0);
        buf.putInt(schemaId);
        buf.put(payload);
        return buf.array();
    }

    public static void main(String[] args) {
        byte[] payload = "<avro bytes>".getBytes(StandardCharsets.US_ASCII);
        byte[] record = frame(42, payload);
        System.out.println("hex: " + HexFormat.of().formatHex(record, 0, 8) + "...");

        ByteBuffer in = ByteBuffer.wrap(record);
        byte magic = in.get();
        if (magic != 0) throw new IllegalStateException("Unknown magic byte " + magic);
        int id = in.getInt();
        byte[] body = new byte[in.remaining()];
        in.get(body);
        System.out.println("magic=" + magic + " schemaId=" + id
            + " payloadBytes=" + body.length);
        System.out.println("overhead per record: " + (record.length - payload.length) + " bytes");
    }
}
```

```output
hex: 000000002a3c6176...
magic=0 schemaId=42 payloadBytes=12
overhead per record: 5 bytes
```

The first byte `00` is the magic byte, the next four `0000002a` are the id 42, and `3c6176` is the start of the payload (`<av`). Five bytes per record is why the registry approach beats embedding the full schema (often hundreds of bytes) in each record. It also explains a common failure: if a consumer configured with `KafkaAvroDeserializer` reads a record written as plain JSON, the first byte is `{` (0x7B), not `0`, and the deserializer fails with "Unknown magic byte".

### Producer and consumer configuration

The serializers are configured like any others. This fragment needs the `kafka-clients`, `kafka-avro-serializer` (Confluent repository) and Avro dependencies, plus a generated `Order` class, so it is not runnable on the page:

```java title="AvroProducerConfig.java (fragment)"
Properties props = new Properties();
props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
props.put("schema.registry.url", "http://localhost:8081");
// In production, register schemas from CI, not from whichever app starts first
props.put("auto.register.schemas", false);
props.put("use.latest.version", true);

try (KafkaProducer<String, Order> producer = new KafkaProducer<>(props)) {
    Order order = Order.newBuilder().setOrderId("o-1").setAmount(19.99).build();
    producer.send(new ProducerRecord<>("orders", order.getOrderId(), order));
}
```

On the consumer side, set `KafkaAvroDeserializer` and `specific.avro.reader=true` to receive generated `Order` objects instead of `GenericRecord`.

### How the registry works internally

Confluent Schema Registry keeps no database of its own. It stores every schema and configuration change as a record in a compacted Kafka topic, `_schemas` by default ([[c11-compaction]]). Each registry instance reads that topic into memory at start-up. Several instances run for availability; one is elected **leader** and handles all writes (registrations, config changes), and the others forward write requests to it while serving reads themselves.

Clients cache aggressively: once a serializer knows the id for a schema, and once a deserializer knows the schema for an id, they never ask again for the life of the process. So a registry outage does not stop applications already running with warm caches. It does stop a new consumer instance from decoding a record whose id it has not seen, and a producer from registering a new schema. Treat the registry as tier-one infrastructure: at least two instances, monitored, behind a load balancer.

### The REST API

The registry's HTTP API is what CI pipelines use. The most useful calls:

```bash title="Registry API (registry on localhost:8081)"
# Is this candidate schema compatible with the latest version of the subject?
curl -s -X POST -H "Content-Type: application/vnd.schemaregistry.v1+json" \
  --data @candidate.json \
  http://localhost:8081/compatibility/subjects/orders-value/versions/latest

# Register it (returns the id)
curl -s -X POST -H "Content-Type: application/vnd.schemaregistry.v1+json" \
  --data @candidate.json http://localhost:8081/subjects/orders-value/versions

# Read and change the subject's compatibility mode
curl -s http://localhost:8081/config/orders-value
curl -s -X PUT -H "Content-Type: application/vnd.schemaregistry.v1+json" \
  --data '{"compatibility": "FULL"}' http://localhost:8081/config/orders-value
```

The body of `candidate.json` is `{"schema": "<the schema as an escaped JSON string>"}`, with `"schemaType": "PROTOBUF"` or `"JSON"` added for non-Avro schemas. The compatibility endpoint returns `{"is_compatible": true}` or `false`. Running that check on every pull request that touches a schema file, with the Confluent Maven plugin or a plain script, is the single most effective protection against breaking consumers.

## Backward and forward compatibility {#c11-compatibility-modes}

A **compatibility mode** is the rule a registry applies when a new schema version is registered for a subject. It answers one question: *which combinations of old and new code and old and new data must keep working?* Confluent Schema Registry offers seven modes, and the default is `BACKWARD`.

### The two directions

Fix two schema versions, old (v1) and new (v2):

- **Backward compatible**: code using v2 can read data written with v1. New readers understand old data.
- **Forward compatible**: code using v1 can read data written with v2. Old readers understand new data.
- **Full**: both.

The names are from the point of view of the *new schema*: backward means it looks backward to old data; forward means old schemas can look forward to new data.

### What each direction allows (Avro)

Using Avro's resolution rules from the previous section:

| Change from v1 to v2 | Backward (v2 reads v1) | Forward (v1 reads v2) | Why |
|---|---|---|---|
| Add field with default | Yes | Yes | v2 fills it from the default; v1 skips it |
| Add field without default | **No** | Yes | v2 has no value to use for old records |
| Remove field that had a default | Yes | Yes | v2 skips it; v1 fills it from its default |
| Remove field without default | Yes | **No** | v1 expects it and has no default |
| Promote `int` to `long` | Yes | **No** | v2 can widen; v1 cannot narrow |
| Rename field | **No** | **No** | Matched by name, so it is a remove plus an add |
| Rename with alias in reader | Yes | No | Aliases only help the schema that declares them |
| Change `string` to `int` | **No** | **No** | No promotion exists |

So in short: **backward allows deleting fields and adding fields with defaults; forward allows adding fields and deleting fields with defaults; full allows only adding or deleting fields that have defaults.**

### Which side deploys first

The direction tells you the safe deployment order, and this is the practical reason to care.

Under `BACKWARD`, new code reads old data. So **upgrade consumers first**. Once every consumer has the v2 schema, they can read both the v1 records still in the log and the v2 records producers will start writing. Then upgrade producers. If a producer upgraded first, an old consumer would receive v2 data, which backward compatibility does not promise it can read.

Under `FORWARD`, old code reads new data, so **upgrade producers first**. Old consumers keep working on the new records, and consumers upgrade at their own pace.

Under `FULL`, order does not matter, which is valuable when many independent teams consume a topic and nobody can coordinate them.

```mermaid title="BACKWARD rollout: consumers before producers"
sequenceDiagram
    participant CI
    participant Reg as Schema Registry
    participant C as Consumers
    participant P as Producer
    CI->>Reg: check v2 against latest (BACKWARD)
    Reg-->>CI: is_compatible true
    CI->>Reg: register v2
    C->>C: deploy with v2 reader schema
    Note over C: reads old v1 records via defaults
    P->>P: deploy, writes v2 records
    Note over C,P: all readers already understand v2
```

### Transitive modes and NONE

Plain `BACKWARD`, `FORWARD` and `FULL` check the new schema only against the **latest** version. That leaves a gap. Suppose v1 has a field `a` of type `int`, v2 removes it (backward compatible: v2 skips it in old data), and v3 re-adds `a` as a `string` with default `""` (backward compatible with v2: v2 data has no `a`, so v3 uses the default). Each step passes, but v3 cannot read v1 data, because v1 records contain an `int` for `a` and Avro has no `int`-to-`string` promotion. The **transitive** modes, `BACKWARD_TRANSITIVE`, `FORWARD_TRANSITIVE` and `FULL_TRANSITIVE`, check against **every** previous version. Use them for topics with long or infinite retention, or ones you replay from the beginning ([[c11-from-beginning]]), because a consumer may meet a record written with any version ever registered.

`NONE` disables checks. It is occasionally right during early development of a topic nobody else reads, and almost never in production.

| Mode | Checked against | Guarantee | Deploy first |
|---|---|---|---|
| `BACKWARD` (default) | Latest version | New reads previous | Consumers |
| `BACKWARD_TRANSITIVE` | All versions | New reads all older | Consumers |
| `FORWARD` | Latest version | Previous reads new | Producers |
| `FORWARD_TRANSITIVE` | All versions | All older read new | Producers |
| `FULL` | Latest version | Both directions | Either |
| `FULL_TRANSITIVE` | All versions | Both, all versions | Either |
| `NONE` | Nothing | None | Coordinated |

### Protobuf and JSON Schema under these modes

The modes mean the same thing for every format, but what passes differs. In Protobuf, adding a field is fine in both directions (old readers skip the unknown tag, new readers see the zero value), and removing a field is fine as long as its number is never reused. Changing a field's number or its type to an incompatible wire type is breaking. Confluent's documentation recommends `BACKWARD_TRANSITIVE` for Protobuf, because adding a new message type to a `.proto` file is not forward compatible. For JSON Schema, the open or closed content model decides which additions and removals pass, as described earlier.

> [!IMPORTANT] Compatibility is about decoding, not meaning
> The registry checks that bytes can be decoded. It cannot know that `amount` changed from euros to cents, or that a field which used to be always present is now usually empty. Semantic changes need the same care as breaking ones: a new field name, or a new topic.

## Avoiding breaking schema changes {#c11-breaking-changes}

A **breaking schema change** is one that the topic's compatibility mode rejects, or one that passes the check but changes what the data means. Examples: renaming a field, changing its type, making an optional field required, splitting one field into two, or changing units. Avoiding breakage is mostly about turning a breaking change into a sequence of compatible ones; when that is impossible, the fallback is a new topic.

### Rules that keep changes compatible

These habits make most evolution routine:

1. **Give every new field a default** (Avro) or rely on proto3's optional semantics (Protobuf). A nullable union with `"default": null` is the usual Avro choice when no sensible business default exists.
2. **Never remove a required field in one step.** First give it a default (compatible in both directions), let every producer and consumer deploy, then remove it.
3. **Never reuse a name or number.** In Protobuf, add removed numbers and names to `reserved`. In Avro, a removed name brought back later with a different type breaks transitive compatibility.
4. **Do not change a type in place.** Add a new field of the new type, write both for a while, migrate readers, then deprecate the old one.
5. **Rename by addition**, not by renaming: add `totalAmount`, populate it alongside `amount`, move consumers, then remove `amount` once nothing reads it.
6. **Prefer enums with care.** Adding a symbol to an Avro enum is not forward compatible unless the enum declares a `default` symbol (Avro 1.9+), because old readers fail on an unknown symbol. Protobuf enums keep unknown values as numbers in proto3.
7. **Register schemas from CI**, with `auto.register.schemas=false` in applications, so an accidental change to a generated class cannot register a new version at runtime.

### The expand and contract pattern

Rule 4 and 5 are instances of a general technique called **expand and contract** (also called parallel change). Changing `amount` (a `double` in euros) to `amountCents` (a `long`) goes like this:

| Step | Schema | Producers write | Consumers read |
|---|---|---|---|
| 1. Expand | v2 adds `amountCents` with default `null` | Both fields | `amount` |
| 2. Migrate | v2 | Both fields | `amountCents`, falling back to `amount` when null |
| 3. Contract | v3 gives `amount` a default, later v4 removes it | `amountCents` only | `amountCents` |

Every step is compatible, and at no point must two teams deploy at the same moment. Step 2's fallback matters: records written before step 1 are still in the log, so consumers must cope with `amountCents` being absent for as long as those records can be read.

### When you need a new topic

Some changes cannot be staged: the key changes (which changes partitioning and ordering, [[c11-partition-keys]]), the event is redesigned completely, or the meaning changes so much that a consumer silently misreading old records would cause harm. Then the standard approach is a **versioned topic**:

1. Create `orders.v2` with its own subject and schema ([[c11-topic-naming]]).
2. **Dual publish**: the producer writes each event to both `orders.v1` and `orders.v2`. Writing to two topics is not atomic; if both must agree, use the outbox pattern ([[c11-outbox]]) and have a relay publish to both, or have a small stream processor translate v1 into v2.
3. Migrate consumers one at a time to `orders.v2`. Each consumer must decide where to start reading in the new topic so it neither skips nor reprocesses events; idempotent consumers ([[c11-idempotent-consumers]]) make an overlap harmless.
4. When the old topic's consumer groups show no members and zero lag, stop publishing to v1, and delete it after its retention period.

The alternative, a **coordinated cut-over** (stop producers, drain consumers, deploy everything, restart), is simpler but needs downtime and coordination across teams, so it is only realistic when one team owns both sides.

> [!WARNING] Poison records from a bad schema
> If an incompatible change does reach a topic (for example because compatibility was `NONE`), old consumers will fail on the same record forever. Configure a dead-letter path for deserialization errors ([[c11-dlq]]); in Spring for Apache Kafka, wrap the value deserializer in `ErrorHandlingDeserializer` so the failure reaches the error handler instead of looping inside `poll()`.

## In real systems

A typical setup in a company with many teams looks like this. Schemas live in a shared repository or next to the producing service, as `.avsc` or `.proto` files. A CI job runs the registry compatibility check for every changed schema and registers it on merge. Applications ship with generated classes and `auto.register.schemas=false`. Most subjects use `BACKWARD` or `BACKWARD_TRANSITIVE`; topics consumed by many external teams use `FULL_TRANSITIVE`. Dashboards track deserialization errors per consumer group, because that metric is the first sign that a contract was broken.

Kafka Connect uses the same machinery: converters such as `AvroConverter` read and write registry-framed records, so a Debezium change-data-capture connector can register a schema for each table and evolve it as columns are added ([[c11-kafka-connect]]). Stream processors such as Kafka Streams and Flink use registry-aware serdes in the same way.

## Trade-offs and alternatives

A registry brings a central catalogue of every event type, enforcement before data is written, and 5-byte overhead instead of a full schema per record. Its costs are another highly available service to run, a dependency at producer start-up, and a learning curve for Avro or Protobuf tooling. Formats with schemas also make records unreadable in a plain console consumer; you need `kafka-avro-console-consumer` or a UI that understands the registry.

Alternatives exist. Teams with few topics sometimes keep `.proto` files in a shared library and rely on Protobuf's tag rules plus code review, with no registry. Some embed a version number in each JSON payload and branch on it in consumers; it works, but every consumer must carry code for every version and nothing prevents a bad change. For an internal topic where one team owns the only producer and consumer and deploys them together, plain JSON is a reasonable choice.

## Common mistakes

- **Adding a required field.** An Avro field without a default fails `BACKWARD` because new readers have no value for old records. Add a default.
- **Upgrading producers first under `BACKWARD`.** The mode only promises that new readers handle old data. Under `BACKWARD`, deploy consumers first; if producers must lead, use `FORWARD` or `FULL`.
- **Assuming non-transitive modes protect replays.** They only compare with the latest version. Use a transitive mode when consumers may read the whole history.
- **Reusing a Protobuf field number.** Old records are decoded into the new field with no error. Mark removed numbers `reserved`.
- **Letting every application auto-register.** A local build with an edited class registers a new version at runtime. Register from CI.
- **Mixing serializers on one topic.** A JSON record on an Avro topic produces "Unknown magic byte" in every consumer. Enforce serializers through shared configuration or broker-side schema validation (a Confluent Server feature).
- **Treating "compatible" as "safe".** A change in units or meaning passes every check. Use a new field name.

## Interview perspective

**"How do you add a field to an event without breaking consumers?"** Add it with a default (or as a nullable union with `null` default in Avro), check compatibility in CI, and deploy in the order the mode implies. A strong answer mentions that old records already in the log will lack the field, so consumers rely on the default.

**"What does the schema registry actually do at runtime?"** It assigns ids, stores versions and enforces compatibility on registration. Serializers prefix each record with a magic byte and the 4-byte id; deserializers fetch the writer's schema by id and cache it. Follow-up: what happens if the registry is down? Running clients with warm caches keep working; new schemas cannot be registered and new consumer instances cannot resolve unseen ids.

**"BACKWARD versus FORWARD versus FULL?"** Explain the reader/writer direction and the deployment order each implies. Mention the transitive variants and when replay makes them necessary.

**"You must change a field's type. How?"** Expand and contract with a new field, or a new topic with dual publishing for redesigns. Avoid stop-the-world deploys unless one team owns everything.

> [!INTERVIEW] Strong signal
> Interviewers listen for the connection between compatibility mode and deployment order. "BACKWARD means consumers upgrade first, because new readers must handle old data" shows you understand why the modes exist, not only their names.

## Practice

1. For each change from an Avro v1 with fields `id: string`, `qty: int`, `note: ["null","string"] = null`, decide whether it is backward, forward, both or neither: (a) remove `note`; (b) add `price: double` with no default; (c) change `qty` to `long`; (d) rename `note` to `comment`.
2. A topic has infinite retention and a replay job reads it from offset 0 nightly. Which compatibility mode would you set, and why is plain `BACKWARD` not enough?
3. Write the step-by-step plan, with schema versions and deploy order, for replacing `customerName: string` by `firstName` and `lastName` under `FULL_TRANSITIVE`.
4. A consumer logs "Unknown magic byte" for some records on one topic. List two causes and how you would confirm each.

```quiz
Q: Under BACKWARD compatibility, which deployment order is safe for a new schema version?
- [x] Deploy consumers with the new schema first, then producers
- [ ] Deploy producers first, then consumers
- [ ] Deploy both at exactly the same time
- [ ] Order does not matter
> BACKWARD guarantees that the new schema can read data written with the previous one. Upgraded consumers can therefore read old and new records, so they go first. If producers went first, old consumers would see new data, which only FORWARD compatibility promises they can read. "Order does not matter" is the FULL guarantee.
```

```quiz
Q: In Avro, why does adding a field with no default fail the BACKWARD check?
- [ ] Old readers cannot skip unknown fields
- [x] A new reader has no value to put in that field when decoding old records
- [ ] Avro forbids adding fields after version 1
- [ ] The schema id would change
> Avro resolution fills reader-only fields from their defaults. Old records were written without the field, so a reader using the new schema needs a default. Skipping unknown fields is the forward direction, and Avro handles it fine.
```

```quiz
Q: What do the first five bytes of a value written by KafkaAvroSerializer contain?
- [ ] The full Avro schema compressed
- [ ] The subject name and version number
- [x] A magic byte 0 followed by the 4-byte schema id
- [ ] A CRC checksum of the payload
> The Confluent wire format is a magic byte and a big-endian 32-bit schema id. The subject and version are registry concepts and are not stored in the record; the id is enough to fetch the exact writer's schema.
```

## Quick revision {#quick-revision}

- Kafka stores bytes; records outlive code, so payload structure is a contract between teams.
- Avro: JSON-defined schema, compact binary with no field names, needs writer's schema; resolution by name with defaults, aliases, type promotions.
- Protobuf: fields matched by number; unknown tags skipped; never reuse numbers (`reserved`); proto3 absent scalars read as zero.
- JSON Schema: readable, large; evolution depends on open versus closed content model.
- Registry: subjects (default `<topic>-value`/`<topic>-key`), versions, global schema ids; stored in compacted `_schemas` topic; one leader for writes.
- Wire format: magic byte `0` + 4-byte schema id + payload (Protobuf adds message indexes).
- BACKWARD (default): new reads old, consumers deploy first. FORWARD: old reads new, producers first. FULL: both, any order.
- Transitive modes check every version; needed for long retention and replays.
- Safe: add or remove fields with defaults. Breaking: renames, type changes, required fields, reused tags, meaning changes.
- Breaking change: expand and contract, or new versioned topic with dual publishing.
- Register schemas from CI with `auto.register.schemas=false`; monitor deserialization errors.

## Key takeaways {#key-takeaways}

- Old records stay in the log, so every schema change must work for old data with new code, new data with old code, or both, depending on the mode you choose.
- A schema registry turns breakage into a rejected registration: it versions schemas, enforces compatibility, and puts a 5-byte id in each record so readers can find the writer's schema.
- The compatibility mode decides deployment order: BACKWARD means consumers first, FORWARD means producers first, FULL means either.
- Defaults are the key tool for compatible change; never reuse a field name or number with a new meaning.
- When a change cannot be made compatible, split it into compatible steps or move to a new topic, never edit a type in place.
