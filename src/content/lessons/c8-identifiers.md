---
summary: Every JPA entity needs a primary key, and how that key is produced decides insert performance, batching, and how safely rows can be created across services. You will learn how @Id and @GeneratedValue work, why SEQUENCE usually beats IDENTITY, how allocationSize trades round trips for gaps, when UUIDs fit, and how to map composite keys, value objects, enums and custom column types.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what @Id and @GeneratedValue do and when Hibernate assigns the identifier
  - Compare IDENTITY and SEQUENCE generation and predict their effect on JDBC batching
  - Choose an allocationSize and explain the gaps and mismatches it can cause
  - Decide between numeric and UUID keys, and map composite keys with @EmbeddedId or @IdClass
  - Map value objects with @Embeddable, enums with EnumType.STRING, and custom types with AttributeConverter
---

## Introduction

A relational table identifies each row by its **primary key**: a column (or set of columns) whose value is unique and never null. JPA, the Jakarta Persistence API, carries the same idea into Java. Every entity class must say which field holds the key, and the persistence provider (Hibernate, in almost every Spring Boot application) uses that key for everything: to find the row again with `em.find`, to decide whether two Java objects stand for the same row inside a persistence context, and to write foreign keys that point at the row.

That raises a practical question the moment you save a new object: **who produces the key, and when?** You could type it yourself, let the database produce it during the `INSERT`, ask a database sequence for it before the insert, or generate a random UUID in Java. These choices look like a detail, but they decide whether Hibernate can batch inserts, how many network round trips a bulk import needs, whether ids leak information, and whether two services can create rows without talking to each other.

This lesson covers identifiers first and then the other "value-shaped" mappings that sit beside them: composite keys, embeddable value objects, enum columns and custom converters. They belong together because each one answers the same question — how does one Java field (or small group of fields) become one or more columns?

Examples use Jakarta Persistence 3.1, Hibernate 6.x (the provider in Spring Boot 3) and PostgreSQL 16. Where behaviour differs between versions, the lesson says so.

## Before you start

- **Entities** — what `@Entity` means and how a class maps to a table. See [[c8-entities]] and [[c8-table-column-mapping]].
- **Indexes and B-trees** — why insert order into a primary-key index matters for the UUID section. See [[c7-indexes]].
- **Transactions** — sequences and identity columns behave in a specific way when a transaction rolls back. See [[c7-transactions]].
- **`equals` and `hashCode`** — composite keys rely on them. See [[c8-equals-hashcode]].

## The intuition

Think of a cloakroom. When you hand over a coat, you get a numbered ticket, and later the number is the only thing the attendant needs to find the coat. The number has to be unique and must not change while the coat is there.

There are a few ways to run the ticket desk. The attendant can hang the coat first and then read the number off the hook (that is an **identity column**: the number exists only after the row is inserted). The attendant can tear tickets off a numbered roll before hanging the coat (a **sequence**: you know the number before the insert). The attendant can grab a whole strip of 50 tickets at once so they do not walk to the roll for every coat (**allocationSize**). Or every guest can bring a ticket with a random, practically unique code printed on it (a **UUID**). Each scheme works; they differ in when the number is known and how much walking is involved — and in a database, walking means a network round trip.

## @Id and @GeneratedValue {#c8-id-generatedvalue}

`@Id` marks the field that holds an entity's primary key. `@GeneratedValue` tells the persistence provider that it, not your code, is responsible for producing the value for a new entity. Without `@GeneratedValue`, the identifier is **assigned**: you must set it yourself before calling `persist`, and Hibernate throws an exception if it is null.

```java title="Product.java (fragment: needs jakarta.persistence on the classpath)"
import jakarta.persistence.*;

@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;            // null until Hibernate assigns it

    private String name;

    protected Product() {}      // JPA needs a no-arg constructor
    public Product(String name) { this.name = name; }

    public Long getId() { return id; }
}
```

The field type matters. Use a wrapper type such as `Long`, not the primitive `long`. A `Long` can be `null`, and `null` is the natural signal that an object has never been saved. A primitive starts at `0`, which is a legal key value, so tools that ask "is this entity new?" — Spring Data's `save`, for one — cannot tell a fresh object from row zero.

### The strategies

`GenerationType` has five values in Jakarta Persistence 3.1:

| Strategy | Who produces the value | When it is known |
|---|---|---|
| `IDENTITY` | The database, from an auto-increment / identity column | Only after the `INSERT` runs |
| `SEQUENCE` | A database sequence object, called with `nextval` | Before the `INSERT` |
| `TABLE` | A row in a dedicated table, incremented under a lock | Before the `INSERT` |
| `UUID` (added in 3.1) | The provider, in Java | Before the `INSERT` |
| `AUTO` (the default) | The provider picks one | Depends on the pick |

`TABLE` exists for databases that have neither sequences nor identity columns. It needs a row lock on a shared table for every allocation, so it scales badly and you will rarely choose it. The real decision is between `IDENTITY`, `SEQUENCE` and `UUID`, covered in the next sections.

`AUTO` is worth understanding because it is what you get if you write only `@GeneratedValue`. In Hibernate 6, `AUTO` on a numeric field picks `SEQUENCE` when the dialect supports sequences (PostgreSQL, Oracle, SQL Server 2012+, H2) and falls back to `TABLE` otherwise — notably on MySQL, where it does *not* pick `IDENTITY`. On a `java.util.UUID` field, `AUTO` generates UUIDs. Hibernate 5 behaved differently in places (it used one shared `hibernate_sequence` for every entity), so code written against old tutorials can surprise you after an upgrade. Naming the strategy explicitly removes the guesswork.

### When the id is assigned

For `SEQUENCE`, `TABLE` and `UUID`, Hibernate assigns the id during `persist` — before any `INSERT` is sent. For `IDENTITY` the database is the only source, so Hibernate must execute the `INSERT` immediately inside `persist` to read the generated key back. That single difference has large consequences, which the next section explains.

```java title="Fragment inside a transaction"
Product p = new Product("Desk lamp");
System.out.println(p.getId());   // null: nothing assigned yet
em.persist(p);
System.out.println(p.getId());   // SEQUENCE: e.g. 1, no INSERT sent yet
                                 // IDENTITY: e.g. 1, INSERT already executed
```

The printed values depend on the database state, so no exact output is shown; what matters is that both print a value after `persist`, but only `IDENTITY` has touched the table by then.

### Assigned identifiers

Natural keys — an ISBN, a country code, an IATA airport code — are sometimes used as assigned ids. They work when the value is truly immutable and always known at creation. In practice, "immutable" natural keys change (people change email addresses, companies renumber products), and changing a primary key means rewriting every foreign key that points to it. The common pattern is a **surrogate key** (a meaningless generated number or UUID) as `@Id`, plus a unique constraint on the natural key. See [[c8-unique-constraints]].

> [!WARNING] Assigned ids and Spring Data `save`
> `SimpleJpaRepository.save` calls `persist` when it thinks the entity is new and `merge` otherwise. By default "new" means "the id is null". With an assigned id the id is never null, so `save` calls `merge`, which first runs a `SELECT` to look for the row. Implement `Persistable<ID>` (with your own `isNew`) or add a `@Version` field to avoid the extra query. See [[c8-save-vs-managed-change]].

## IDENTITY vs SEQUENCE Strategies {#c8-identity-vs-sequence}

Both strategies produce increasing numeric keys, and on a single insert they look the same. They differ in *where* the number comes from, and that changes how Hibernate can write data.

### IDENTITY: the database numbers the row

An **identity column** is a column the database fills in during the insert. In PostgreSQL 10+ it is declared as `GENERATED BY DEFAULT AS IDENTITY` (the older `serial` type is a shorthand that creates a sequence and a default). MySQL calls it `AUTO_INCREMENT`; SQL Server calls it `IDENTITY`.

```sql title="schema.sql"
CREATE TABLE product (
    id   bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name text NOT NULL
);
```

```java title="Mapping (fragment)"
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
```

Hibernate cannot know the id until the database returns it, so `persist` executes `INSERT ... RETURNING id` (or uses JDBC's `getGeneratedKeys`) right away. That breaks two optimisations:

1. **Write-behind.** Normally Hibernate queues inserts and sends them at flush time, typically at commit (see [[c8-write-behind]]). With `IDENTITY`, each `persist` is an immediate statement.
2. **JDBC batching.** With `hibernate.jdbc.batch_size` set, Hibernate groups many inserts into one batch sent in a single round trip ([[c8-jdbc-batching]]). Hibernate disables insert batching for entities with `IDENTITY` ids, because each statement must return its own key before the next entity can be registered in the persistence context.

So 10,000 `persist` calls produce 10,000 separate round trips, whatever the batch size setting says.

### SEQUENCE: ask for numbers first

A **sequence** is a database object that hands out increasing numbers, independent of any table. `nextval('product_seq')` returns the next value and advances the sequence atomically.

```sql title="schema.sql"
CREATE SEQUENCE product_seq START WITH 1 INCREMENT BY 50;
CREATE TABLE product (
    id   bigint PRIMARY KEY,
    name text NOT NULL
);
```

```java title="Mapping (fragment)"
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_gen")
@SequenceGenerator(name = "product_gen", sequenceName = "product_seq",
                   allocationSize = 50)
private Long id;
```

Because the id is obtained *before* the insert, Hibernate can assign it in `persist`, keep the entity in the persistence context, and delay the `INSERT` until flush. At flush it can send all pending inserts for the table as one JDBC batch. With `allocationSize = 50`, it also needs only one `nextval` call per 50 entities (the next section explains how).

If you write `@GeneratedValue(strategy = GenerationType.SEQUENCE)` with no generator, Hibernate 6 uses a sequence named after the entity with `_seq` appended (for example `product_seq`), with an increment of 50. Hibernate 5 used a single `hibernate_sequence` with an increment of 1.

### Side by side

For a loop that persists three products and then commits, with batching enabled, the statements look like this:

| Step | IDENTITY | SEQUENCE (allocationSize 50) |
|---|---|---|
| `persist(p1)` | `INSERT ... RETURNING id` | `SELECT nextval('product_seq')` |
| `persist(p2)` | `INSERT ... RETURNING id` | nothing (id from the block) |
| `persist(p3)` | `INSERT ... RETURNING id` | nothing |
| commit | `COMMIT` | one batched `INSERT` x3, then `COMMIT` |
| round trips | 3 inserts + commit | 1 + 1 batch + commit |

```mermaid title="When the id becomes known"
sequenceDiagram
    participant App as Hibernate
    participant DB as PostgreSQL
    Note over App,DB: IDENTITY
    App->>DB: INSERT product ... RETURNING id
    DB-->>App: id = 1
    Note over App,DB: SEQUENCE
    App->>DB: SELECT nextval('product_seq')
    DB-->>App: 1 (block 1..50 reserved)
    App->>App: persist p1, p2, p3 with ids 1, 2, 3
    App->>DB: batched INSERT x3 at flush
```

### Neither guarantees gap-free ids

Sequences and identity columns are **not transactional**. When a transaction calls `nextval` and then rolls back, the number is not returned; the next caller gets the following one. This is deliberate: making sequences transactional would force every inserting transaction to wait for the previous one to finish. So ids are unique and increasing within one sequence, but they will have gaps, and under concurrency they are not even ordered by commit time. Never use them as invoice numbers that the law requires to be consecutive; build those separately.

### Choosing

Use `SEQUENCE` on databases that support it (PostgreSQL, Oracle, SQL Server, H2, MariaDB 10.3+). Use `IDENTITY` when the database has no sequences (MySQL), when the table is shared with other systems that already rely on an identity column, or when insert volume is so low that batching is irrelevant. `IDENTITY` is not wrong; it is a performance limit you should choose knowingly.

## Sequence allocationSize & Insert Throughput {#c8-sequence-allocation-size}

`allocationSize` is the number of ids Hibernate takes from a sequence per database call. With `allocationSize = 1`, each new entity costs one `nextval` round trip. With `allocationSize = 50` (the JPA default), one `nextval` reserves 50 ids, which Hibernate hands out from memory.

### How the block is reserved

The trick only works if the database sequence itself moves in steps of the same size. Hibernate's default strategy for this, the **pooled optimizer**, treats each value returned by `nextval` as a marker for a block of `allocationSize` ids. Because the sequence was created with `INCREMENT BY 50`, no other application instance can receive a value inside the same block: the next call anywhere returns a number 50 higher.

The program below simulates the closely related **pooled-lo** variant, in which the sequence value is the *lowest* id of the block. (Hibernate's default `pooled` reads the value as the *upper* end of the block instead; the round-trip saving is identical.) It is plain Java, so you can run it.

```java title="PooledLoDemo.java"
public class PooledLoDemo {
    static long sequence = 1;          // database sequence: START 1 INCREMENT BY 50
    static final int INCREMENT = 50;
    static int roundTrips = 0;

    static long nextval() {            // one network round trip to the database
        roundTrips++;
        long v = sequence;
        sequence += INCREMENT;
        return v;
    }

    static long lo = 0, next = 0, limit = 0;

    static long nextId() {             // pooled-lo: sequence value is the low end
        if (next == limit) {
            lo = nextval();
            next = lo;
            limit = lo + INCREMENT;
        }
        return next++;
    }

    public static void main(String[] args) {
        for (int i = 1; i <= 120; i++) {
            long id = nextId();
            if (i == 1 || i == 50 || i == 51 || i == 100 || i == 101 || i == 120) {
                System.out.println("entity " + i + " -> id " + id);
            }
        }
        System.out.println("ids handed out: 120, sequence calls: " + roundTrips);
    }
}
```

```output
entity 1 -> id 1
entity 50 -> id 50
entity 51 -> id 51
entity 100 -> id 100
entity 101 -> id 101
entity 120 -> id 120
ids handed out: 120, sequence calls: 3
```

Walk through it: the first call finds the block empty (`next == limit`, both zero), calls `nextval` and gets `1`, so ids `1` to `50` are reserved. Entities 2 to 50 come from memory. Entity 51 exhausts the block, triggering the second call, which returns `51` because the sequence moved by 50. After 120 entities only three round trips happened instead of 120.

### What allocationSize costs

The saving is real, but there are three costs:

- **Gaps on restart.** Each application instance holds its own block in memory. If an instance stops after using 10 ids of a 50-id block, the other 40 are never used. With four instances, ids interleave: instance A writes 1, 2, 3 while instance B writes 51, 52. Ids are unique, not chronological.
- **Mismatch with the database.** The `allocationSize` in Java and the `INCREMENT BY` in the database must agree. If the database sequence increments by 1 but Hibernate thinks it reserved 50, two instances can compute overlapping blocks and the second insert fails with a duplicate-key error. Hibernate 5.4+ checks this at startup against the database metadata; the setting `hibernate.id.sequence.increment_size_mismatch_strategy` defaults to `EXCEPTION`, so startup fails rather than corrupting data. Schema migrations ([[c8-flyway-liquibase]]) must create the sequence with the same increment.
- **Other writers.** A script that inserts rows using `nextval` directly is safe with the `pooled` and `pooled-lo` optimizers: it consumes one sequence value, and Hibernate never receives that value. Writers that invent ids another way (`max(id) + 1`, hard-coded values) can collide with a block an instance already holds. The legacy `hilo` optimizer was also unsafe with external writers, because its ids were computed from, not equal to, sequence values.

### Picking a size

Fifty is a sensible default. Larger values (100–1,000) help bulk imports that persist hundreds of thousands of rows, and pair well with a matching `hibernate.jdbc.batch_size`. A size of 1 is appropriate only when another system requires every id to come straight from `nextval`. The gain flattens quickly: going from 1 to 50 removes 98% of sequence calls; going from 50 to 500 removes a further 1.8% of the original count.

> [!TIP] Batching needs more than allocationSize
> A large block only removes `nextval` calls. To send inserts in batches you also need `spring.jpa.properties.hibernate.jdbc.batch_size` (for example `50`) and usually `hibernate.order_inserts=true`. See [[c8-batch-inserts-updates]].

## UUID Identifiers {#c8-uuid-identifiers}

A **UUID** (Universally Unique Identifier) is a 128-bit value, usually written as 36 characters such as `123e4567-e89b-42d3-a456-426614174000`. Version 4 UUIDs contain 122 random bits, so two independently generated values colliding is so unlikely that systems treat them as unique without coordination. That is their appeal: any process — a mobile client, a second service, an offline batch job — can create a key without asking the database.

```java title="UuidDemo.java"
import java.util.UUID;

public class UuidDemo {
    public static void main(String[] args) {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        System.out.println("version " + a.version() + ", variant " + a.variant());
        System.out.println("string length " + a.toString().length() + " chars, binary 16 bytes");
        System.out.println("two random UUIDs equal? " + a.equals(b));
        UUID parsed = UUID.fromString("123e4567-e89b-42d3-a456-426614174000");
        System.out.println("parsed version " + parsed.version());
    }
}
```

```output
version 4, variant 2
string length 36 chars, binary 16 bytes
two random UUIDs equal? false
parsed version 4
```

`UUID.randomUUID()` in Java 21 produces version 4 (random). The variant `2` is the standard IETF layout. Java 21 has no built-in factory for the newer time-ordered version 7 described below.

### Mapping a UUID key

```java title="Mapping (fragment)"
@Id
@GeneratedValue(strategy = GenerationType.UUID)   // Jakarta Persistence 3.1+
private UUID id;
```

On PostgreSQL, Hibernate 6 maps `java.util.UUID` to the native `uuid` type, which stores 16 bytes. On databases without a UUID type, check the column type: storing UUIDs as `varchar(36)` more than doubles the size of the key and of every index and foreign key that contains it. Hibernate 6.2+ also offers `@UuidGenerator`, whose `style` can select a time-based variant.

You can equally generate the id yourself in a field initializer (`private UUID id = UUID.randomUUID();`). That gives the object a stable identity before it is saved, which makes `equals`/`hashCode` simple ([[c8-equals-hashcode]]), but it makes the id non-null on new objects — so the Spring Data `save` caveat from the first section applies.

### The index cost of random keys

Primary keys are stored in a B-tree index ([[c7-indexes]]). Increasing numeric ids always land at the right-most leaf page, so that page stays in memory and is filled completely before a new one starts. Random v4 UUIDs land on a random leaf each time. Once the index is larger than memory, inserts read pages from disk, split pages that are half full, and write far more to the write-ahead log. Large insert-heavy tables keyed on v4 UUIDs measurably slow down for this reason; the exact effect depends on table size, memory and the database.

**UUID version 7** (standardised in RFC 9562, 2024) fixes most of this: its first 48 bits are a Unix millisecond timestamp, so values generated later sort later and inserts again go to the right side of the index, while keeping random bits for uniqueness. Generate v7 with a library or a provider generator that supports it, and check your Hibernate version's `@UuidGenerator` styles.

### Numbers or UUIDs?

| Concern | `bigint` from a sequence | UUID |
|---|---|---|
| Size | 8 bytes | 16 bytes (native type) |
| Generated without the database | No | Yes |
| Guessable / leaks volume | Yes — `/orders/1042` hints at order count | No |
| Index locality | Excellent | Poor for v4, good for v7 |
| Human-friendly in logs and support | Yes | No |

A common compromise: a `bigint` primary key for joins and a separate unique UUID column exposed in public URLs and APIs.

## Composite IDs with @EmbeddedId / @IdClass {#c8-composite-ids}

A **composite key** is a primary key made of more than one column. They appear in link tables (`enrollment(student_id, course_id)`), in legacy schemas, and in tables where a natural combination is unique (`exchange_rate(currency, day)`). JPA offers two ways to map them. Both need a separate key class that is `Serializable`, has a public no-arg constructor (or is a record, which Hibernate 6.2+ accepts), and implements `equals` and `hashCode` based on all key fields.

The `equals`/`hashCode` requirement is not ceremony. Hibernate stores managed entities in a map keyed by id. If the key class compares by object identity, a freshly built key with the same values never matches, as this runnable program shows:

```java title="KeyDemo.java"
import java.util.HashMap;
import java.util.Map;

public class KeyDemo {
    // A record gets equals/hashCode from its components, which is what an id class needs
    record EnrollmentId(long studentId, long courseId) {}

    static final class BadId {          // no equals/hashCode: identity comparison only
        final long studentId, courseId;
        BadId(long s, long c) { studentId = s; courseId = c; }
    }

    public static void main(String[] args) {
        Map<Object, String> cache = new HashMap<>();
        cache.put(new EnrollmentId(7, 42), "grade A");
        cache.put(new BadId(7, 42), "grade A");
        System.out.println("record key found: " + cache.containsKey(new EnrollmentId(7, 42)));
        System.out.println("plain key found:  " + cache.containsKey(new BadId(7, 42)));
    }
}
```

```output
record key found: true
plain key found:  false
```

### @EmbeddedId: the key is one object

The key class is an `@Embeddable` (see the next section), and the entity holds one field of that type.

```java title="Mapping (fragment)"
@Embeddable
public class EnrollmentId implements Serializable {
    private Long studentId;
    private Long courseId;

    protected EnrollmentId() {}
    public EnrollmentId(Long studentId, Long courseId) {
        this.studentId = studentId;
        this.courseId = courseId;
    }
    @Override public boolean equals(Object o) {
        return o instanceof EnrollmentId e
            && Objects.equals(studentId, e.studentId)
            && Objects.equals(courseId, e.courseId);
    }
    @Override public int hashCode() { return Objects.hash(studentId, courseId); }
}

@Entity
public class Enrollment {
    @EmbeddedId
    private EnrollmentId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("studentId")              // student_id is both FK and part of the PK
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("courseId")
    private Course course;

    private Instant enrolledAt;
}
```

`@MapsId("studentId")` tells Hibernate that the `student_id` column of the key is the same column as the foreign key of the `student` association, so it is mapped once and filled from the associated entity's id. In JPQL you reach key parts through the id: `where e.id.studentId = :sid`.

### @IdClass: the key fields live on the entity

```java title="Mapping (fragment)"
public record ExchangeRateId(String currency, LocalDate day) implements Serializable {}

@Entity
@IdClass(ExchangeRateId.class)
public class ExchangeRate {
    @Id private String currency;
    @Id private LocalDate day;
    private BigDecimal rate;
}
```

The entity declares each key column with `@Id`; the id class must have fields with the same names and types. Queries read naturally (`where r.currency = 'EUR'`), and `em.find(ExchangeRate.class, new ExchangeRateId("EUR", day))` uses the id class.

### Which one?

`@EmbeddedId` treats the key as a single value, which suits code that passes keys around and fits `@MapsId` cleanly. `@IdClass` keeps queries flatter and is common when mapping legacy tables. Neither supports `@GeneratedValue` on key parts in standard JPA. For a link table that grows extra columns, many teams prefer a surrogate `id` plus a unique constraint on the pair, which keeps foreign keys to the link table single-column. The relationship side of this pattern is covered in [[c8-many-to-many]].

## @Embeddable Value Objects {#c8-embeddables}

Not every group of fields deserves its own table. An address, a money amount with its currency, or a date range has no identity of its own: two addresses with the same street, city and postcode are the same address. Domain-driven design calls such things **value objects**. JPA maps them with `@Embeddable`: the class's fields become columns in the *owning entity's* table, and there is no separate id.

```java title="Mapping (fragment)"
@Embeddable
public record Money(BigDecimal amount, String currency) {
    public Money {
        if (amount == null || currency == null) {
            throw new IllegalArgumentException("amount and currency required");
        }
    }
}

@Entity
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Embedded
    private Money total;                       // columns: amount, currency

    @Embedded
    @AttributeOverride(name = "amount",   column = @Column(name = "tax_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "tax_currency"))
    private Money tax;                         // same type, different columns
}
```

The resulting table is `invoice(id, amount, currency, tax_amount, tax_currency)`. `@Embedded` on the field is optional when the type is annotated `@Embeddable`, but it documents intent. When an entity embeds the same type twice, the column names would clash, so `@AttributeOverride` renames them. Records as embeddables are supported from Hibernate 6.2; on older versions use a class with a protected no-arg constructor.

### Why bother

Embeddables put behaviour where the data is. `Money` can refuse a null currency, add two amounts only if the currencies match, and round correctly — rules that otherwise get repeated across services. Queries can still reach the parts: `select i from Invoice i where i.total.currency = 'EUR'`.

### Behaviour worth knowing

- **All-null means null.** When every column of an embedded value is `NULL`, Hibernate loads the field as `null`, not as an object with null fields. Code that reads `invoice.getTax().amount()` must handle that.
- **Replace, don't mutate.** Hibernate dirty-checks embeddables by comparing their state, so mutating a field works for mutable classes, but immutable value objects (records) avoid accidental sharing: if two entities pointed to the same mutable `Address` instance, changing one would silently change the other.
- **Collections of values.** `@ElementCollection` maps a `List<Address>` to a separate collection table keyed by the owner id. It is convenient for small sets, but Hibernate often rewrites the whole collection on change; if the items need their own lifecycle or queries, make them entities.

## Enum Mapping: ORDINAL vs STRING {#c8-enum-mapping}

A Java `enum` field must be stored as something the database understands. `@Enumerated` chooses how: `EnumType.ORDINAL` stores the constant's position (`0`, `1`, `2`, ...) and `EnumType.STRING` stores its name (`'PENDING'`). **The JPA default, when you write no annotation, is `ORDINAL`.** That default is the source of one of the classic silent data-corruption bugs.

The problem is that ordinals depend on declaration order. Insert a new constant in the middle, and every existing row now means something else. This program reproduces it without a database:

```java title="EnumOrdinalDemo.java"
import java.util.List;

public class EnumOrdinalDemo {
    // Version 1 of the enum: what the database rows were written with
    enum StatusV1 { PENDING, PAID, SHIPPED }
    // Version 2: someone inserted CANCELLED in the middle
    enum StatusV2 { PENDING, CANCELLED, PAID, SHIPPED }

    public static void main(String[] args) {
        List<StatusV1> written = List.of(StatusV1.PENDING, StatusV1.PAID, StatusV1.SHIPPED);
        for (StatusV1 s : written) {
            int stored = s.ordinal();                  // what ORDINAL puts in the column
            StatusV2 readBack = StatusV2.values()[stored];
            String byName = StatusV2.valueOf(s.name()).name(); // what STRING would read back
            System.out.printf("%-8s stored %d -> ORDINAL reads %-9s STRING reads %s%n",
                    s, stored, readBack, byName);
        }
    }
}
```

```output
PENDING  stored 0 -> ORDINAL reads PENDING   STRING reads PENDING
PAID     stored 1 -> ORDINAL reads CANCELLED STRING reads PAID
SHIPPED  stored 2 -> ORDINAL reads PAID      STRING reads SHIPPED
```

Every paid order now reads as cancelled, and nothing throws an exception. With `STRING`, adding, removing order, or reordering constants is safe; only *renaming* a constant breaks existing rows (Hibernate then fails to load them with an error, which is at least loud), and renames can be handled with a data migration.

```java title="Mapping (fragment)"
@Enumerated(EnumType.STRING)
@Column(length = 20, nullable = false)
private OrderStatus status;
```

The cost of `STRING` is a few bytes per row and a slightly larger index, which is almost never significant. Pair it with a check constraint (`CHECK (status IN ('PENDING','PAID','SHIPPED'))`) if you want the database to reject typos from other writers.

### Other options

- **Database enum types.** PostgreSQL has `CREATE TYPE order_status AS ENUM (...)`. Hibernate 6.2+ can map to it with `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` alongside `@Enumerated(EnumType.STRING)`. Adding values requires `ALTER TYPE`, so weigh that against a plain text column.
- **Stable codes.** If the stored value must differ from the constant name (a legacy `'P'`/`'S'` column, or names you want free to rename), give the enum a `code` field and use an `AttributeConverter`, covered next. Jakarta Persistence 3.2 adds `@EnumeratedValue` for this case, but check that your provider version supports it.

## AttributeConverter {#c8-converters}

An **`AttributeConverter<X, Y>`** translates one entity attribute of Java type `X` to one column of a basic database type `Y` and back. It is the standard JPA hook for types the provider does not know — a value object stored in a single column, an encrypted string, an enum stored by code, a list flattened to a delimited string.

```java title="Mapping (fragment)"
public enum Priority {
    LOW("L"), MEDIUM("M"), HIGH("H");
    final String code;
    Priority(String code) { this.code = code; }

    static Priority fromCode(String code) {
        for (Priority p : values()) if (p.code.equals(code)) return p;
        throw new IllegalArgumentException("Unknown priority code: " + code);
    }
}

@Converter(autoApply = true)              // applies to every Priority attribute
public class PriorityConverter implements AttributeConverter<Priority, String> {
    @Override public String convertToDatabaseColumn(Priority p) {
        return p == null ? null : p.code;
    }
    @Override public Priority convertToEntityAttribute(String code) {
        return code == null ? null : Priority.fromCode(code);
    }
}

@Entity
public class Ticket {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE) private Long id;
    private Priority priority;            // stored as 'L', 'M' or 'H'
}
```

The two methods are called by the provider: `convertToDatabaseColumn` when binding a parameter for an insert, update or query, and `convertToEntityAttribute` when reading a row. Write both to accept `null`, since nullable columns pass it through. Unknown database values should fail loudly, as `fromCode` does, rather than silently map to a default.

With `autoApply = true`, the converter is used for every attribute of that Java type in the persistence unit. Without it, annotate each field with `@Convert(converter = PriorityConverter.class)`. Spring Boot discovers `@Converter` classes during entity scanning.

### Rules and limits

- The spec says converters are **not applied** to `@Id` attributes, `@Version` attributes, relationship attributes, or attributes annotated `@Enumerated` or `@Temporal`. A converter on an enum field you also marked `@Enumerated` is ignored or rejected, depending on the provider.
- Queries compare **converted** values. `where t.priority = :p` binds `'H'` for `Priority.HIGH`, which is correct. But a `like` on a converted column, or a native query, works on the stored form.
- **Dirty checking** compares Java values with `equals`. A converter for a mutable type (for example a `List` stored as JSON) needs a type with sensible `equals`, or Hibernate may miss or invent changes. For JSON columns, Hibernate 6's `@JdbcTypeCode(SqlTypes.JSON)` is usually a better fit than a hand-written converter.
- A converter maps to **one column**. A value spanning several columns is an `@Embeddable`.

> [!NOTE] Converter or embeddable?
> If the value is naturally one column (`'EUR'`, `'L'`, an encrypted blob), use a converter. If it is several columns that belong together (amount and currency), use an embeddable.

## How it works internally

At startup Hibernate builds a metamodel of every entity. For the id it records an **identifier generator** object; for `SEQUENCE` that generator wraps an **optimizer** (`pooled` by default when `allocationSize > 1`, or `none` when it is 1). For each basic attribute it records a Java type, a JDBC type and any converter. Embeddables become component types whose columns are flattened into the owning table.

At `persist`, Hibernate asks the generator for a value. Sequence and UUID generators return one without touching the table, so the entity enters the persistence context with its id and an `EntityInsertAction` is queued. The identity generator cannot, so Hibernate executes the insert action immediately. At flush, queued insert actions are ordered and grouped; consecutive inserts into the same table with the same SQL string are added to one JDBC batch. While binding parameters, converters and enum mappings run per attribute. On reads, the reverse happens: the result set columns are read with the JDBC type and passed through converters before the entity is hydrated.

## In real systems

Most Spring Boot services on PostgreSQL use `bigint` keys from a per-entity sequence with an allocation size of 50, created by Flyway with matching `INCREMENT BY 50`. Services that create records in many places (mobile offline sync, event-sourced systems, multi-region writes) use UUIDs, increasingly v7, generated in application code so the id exists before the record reaches the database. Public APIs often expose a UUID or an opaque token even when the internal key is numeric, so URLs do not reveal how many customers or orders exist.

Embeddables appear for `Money`, `Address`, `Period` and audit fields; converters for legacy codes, encrypted personal data and small typed wrappers like `EmailAddress`. Enum columns are almost always `STRING`; teams that find an `ORDINAL` column in an old schema usually migrate it with a one-off `UPDATE ... CASE` before touching the enum.

## Trade-offs and alternatives

| Choice | Strength | Cost |
|---|---|---|
| `IDENTITY` | Simple, works everywhere | No insert batching, insert at `persist` |
| `SEQUENCE` + pooled | Batching, few round trips | Gaps, must match `INCREMENT BY` |
| UUID v4 | No coordination, unguessable | 16 bytes, poor index locality |
| UUID v7 | No coordination, ordered | 16 bytes, needs library/provider support |
| `@EmbeddedId` | Key is one value object | Path syntax in queries |
| `@IdClass` | Flat queries | Key fields duplicated in two classes |
| `EnumType.STRING` | Safe across reordering | Slightly larger column |
| `AttributeConverter` | Any one-column type | Not for ids, versions, relations |

## Common mistakes

- **Primitive `long` ids.** The value `0` looks like a saved row; Spring Data's new-entity detection treats the object as existing and calls `merge`. Use `Long`.
- **Relying on `@GeneratedValue` defaults after an upgrade.** Hibernate 5 → 6 changed the default sequence naming and `AUTO` behaviour. Name the strategy and generator explicitly, and let schema validation (`ddl-auto=validate`, see [[c8-ddl-auto]]) catch mismatches.
- **`allocationSize` not matching `INCREMENT BY`.** Leads to a startup failure (Hibernate 5.4+ default) or, if the check is disabled, duplicate keys. Change both together in a migration.
- **Expecting `IDENTITY` to batch.** Setting `batch_size` does nothing for those inserts. Switch to `SEQUENCE` for bulk-insert tables.
- **Leaving enums as `ORDINAL`.** No annotation means `ORDINAL`. Always write `@Enumerated(EnumType.STRING)`.
- **Composite key class without `equals`/`hashCode`.** `find` and the persistence context fail to match keys. Use a record or implement both over all key fields.
- **Converter that is not null-safe.** A `NullPointerException` on reading the first row with a null column. Handle `null` in both directions.
- **Treating ids as business sequence numbers.** They have gaps and are not ordered by commit. Use a separate counter for numbering that must be consecutive.

## Interview perspective

**"Why is IDENTITY slower than SEQUENCE in Hibernate?"** A strong answer explains the mechanism: the id is only known after the insert, so Hibernate must insert during `persist` and cannot group inserts into a JDBC batch. Sequences let Hibernate allocate ids early and, with an allocation size, avoid one round trip per entity.

**"What does allocationSize = 50 mean, and what can go wrong?"** One `nextval` reserves 50 ids. Problems: gaps when instances restart, non-chronological ids across instances, and duplicate keys if the database sequence's increment differs — which Hibernate guards against at startup.

**"UUID or bigint for primary keys?"** Discuss size, index locality, coordination-free generation and information leakage, then mention v7 as the middle ground and the "bigint internally, UUID externally" pattern.

**"How do you map a table with a two-column primary key?"** `@EmbeddedId` or `@IdClass`, with a serializable key class implementing `equals`/`hashCode`, plus `@MapsId` when key parts are also foreign keys.

Follow-ups often probe the enum default (`ORDINAL`) and when a converter is not applied (ids, versions, associations, `@Enumerated`).

```quiz
Q: A batch job persists 10,000 entities whose id uses `GenerationType.IDENTITY`, with `hibernate.jdbc.batch_size=50`. Roughly how many INSERT round trips happen?
- [ ] About 200, because inserts are batched in groups of 50
- [x] About 10,000, because each insert must run immediately to return its id
- [ ] One, because everything is flushed at commit
> With IDENTITY the key is produced by the database during the INSERT, so Hibernate executes each insert inside `persist` and disables insert batching for that entity. The batch size setting only helps entities whose ids are known before the insert, such as SEQUENCE or UUID.
```

```quiz
Q: An entity uses `allocationSize = 50`, but the database sequence was created with `INCREMENT BY 1`. What is the risk?
- [ ] Ids will be generated 50 times more slowly
- [ ] Nothing; Hibernate adapts to the sequence automatically
- [x] Two application instances can compute overlapping id blocks and insert duplicate keys
> Hibernate assumes each `nextval` value marks a block of 50 ids that nobody else can receive. If the sequence only advances by 1, the next caller gets a value inside that block. Hibernate 5.4+ detects the mismatch at startup and, by default, refuses to start.
```

```quiz
Q: An enum field has no `@Enumerated` annotation, and a developer adds a new constant at the top of the enum. What happens to existing rows?
- [ ] Hibernate throws an exception when loading them
- [x] They silently load as different constants, because the default stores ordinals
- [ ] Nothing, because the default stores constant names
> The JPA default is `EnumType.ORDINAL`. Shifting declaration order changes which constant each stored number refers to, with no error. `EnumType.STRING` stores names, so reordering is safe; renaming is the only breaking change, and it fails loudly.
```

## Practice

1. Take an entity with `IDENTITY`, enable SQL logging ([[c8-debug-generated-sql]]) and `hibernate.jdbc.batch_size=20`, persist 100 rows and count statements. Switch to `SEQUENCE` with a matching migration and count again.
2. Run `PooledLoDemo` with `INCREMENT` set to `1`, `10` and `500`, and tabulate sequence calls for 1,000 ids.
3. Model `Enrollment(student_id, course_id, enrolled_at)` once with `@EmbeddedId` + `@MapsId` and once with a surrogate key plus a unique constraint. List which queries and foreign keys get simpler in each.
4. Write an `AttributeConverter<EmailAddress, String>` that lower-cases on write and rejects malformed values on read. Decide what should happen with `null`.
5. Find an `ORDINAL` enum column in a sample schema and write the SQL migration to convert it to `STRING` safely.

## Quick revision {#quick-revision}

- `@Id` marks the primary key; use `Long`/`UUID`, not primitives, so `null` means "new".
- `@GeneratedValue` strategies: `IDENTITY`, `SEQUENCE`, `TABLE`, `UUID` (JPA 3.1), `AUTO` (default; Hibernate 6 picks `SEQUENCE` or `TABLE` for numbers, UUID for `UUID`).
- `IDENTITY`: id known only after insert → insert at `persist`, no JDBC insert batching.
- `SEQUENCE`: id fetched before insert → write-behind and batching work; Hibernate 6 default sequence `<entity>_seq`, increment 50.
- `allocationSize` = ids per `nextval`; must equal the sequence's `INCREMENT BY`; mismatch → startup failure (default) or duplicates.
- Sequences and identities are non-transactional: gaps are normal, ids are not commit-ordered.
- UUID v4: random, 16 bytes, poor B-tree locality; v7: time-ordered, good locality.
- Composite keys: `@EmbeddedId` (one embeddable field) or `@IdClass` (several `@Id` fields); key class `Serializable` with `equals`/`hashCode`; `@MapsId` shares PK and FK columns.
- `@Embeddable`: value object flattened into owner's table; `@AttributeOverride` to rename columns; all-null columns load as `null`.
- Enums: default `ORDINAL` is fragile; use `@Enumerated(EnumType.STRING)`.
- `AttributeConverter<X, Y>`: one attribute ↔ one column; `autoApply` or `@Convert`; not for ids, versions, relations or `@Enumerated` fields; handle `null`.

## Key takeaways {#key-takeaways}

- How an id is generated decides when Hibernate can insert: only ids known before the insert allow write-behind and batching.
- Prefer `SEQUENCE` with a pooled allocation size on databases that support it, and keep `allocationSize` and `INCREMENT BY` in sync through migrations.
- UUIDs trade size and index locality for coordination-free generation; v7 recovers most of the locality.
- Composite keys need a proper key class with value-based `equals`/`hashCode`; consider a surrogate key when a link table grows.
- Store enums by name, and use embeddables for multi-column value objects and converters for single-column custom types.
