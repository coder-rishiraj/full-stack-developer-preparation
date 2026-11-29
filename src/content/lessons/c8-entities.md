---
summary: Learn what makes a Java class a JPA entity — the specification's requirements, table and column mapping, access types, constructors and domain methods — and how to write equals, hashCode and toString so entities behave correctly in collections, across sessions and with lazy loading.
difficulty: intermediate
minutes: 80
objectives:
  - Write an entity class that meets the Jakarta Persistence requirements and explain why each requirement exists
  - Map an entity to an existing table with @Table, @Column and Spring Boot's naming strategy, and predict the column names Hibernate will use
  - Choose between field and property access and explain how the placement of @Id decides it
  - Implement equals and hashCode for an entity that stay correct before and after persist and across sessions
  - Debug toString and Lombok problems that cause LazyInitializationException or StackOverflowError
  - Design entities with protected constructors and intention-revealing domain methods instead of public setters
---

## Introduction

An **entity** is a Java class whose instances represent rows in a database table and whose lifecycle is managed by a JPA provider such as Hibernate. An instance of `Customer` corresponds to one row in the `customer` table; each persistent field corresponds to a column; the field marked `@Id` holds the primary key. You create, load, change and delete rows by creating, loading, changing and removing objects, and the provider writes the SQL.

That sounds like an ordinary class with a few annotations, and the first entity most people write looks exactly like that. The surprises come later. An entity is created by Hibernate through reflection, not by your code. It may be replaced by a generated subclass (a proxy) that loads its data only when touched. It acquires its identity — the primary key — partway through its life. Two different Java objects can represent the same row. And a getter that looks harmless can run a query, or fail because there is no longer a database connection to run it on.

Every rule in this lesson exists because of one of those facts. This lesson covers what the specification requires of an entity class and why, how classes and fields map to tables and columns, how Hibernate reads and writes your fields, how to design constructors and methods so an entity protects its own invariants, and how to write `equals`, `hashCode` and `toString` without the bugs that plague most codebases.

## Before you start

- [[c8-orm-foundations]] — the roles of JPA, Hibernate and Spring Data JPA, and what a persistence context is.
- [[c1-equals]] and [[c1-hashcode]] — the `equals`/`hashCode` contract and how `HashSet` and `HashMap` use them; the entity section builds directly on it.
- [[c1-annotations]] — annotations and how frameworks read them by reflection.
- [[c7-constraints]] — `NOT NULL`, `UNIQUE` and primary keys, which `@Column` attributes describe.
- [[c1-records]] and [[c1-immutability]] — for the discussion of immutable models.

## The intuition

Imagine Hibernate as a clerk who keeps a filing cabinet (the database) in sync with a desk (the persistence context). When you ask for customer 42, the clerk pulls the row, builds a `Customer` object on the desk, and photocopies its state. When the transaction ends, the clerk compares each object on the desk with its photocopy and files any differences back into the cabinet.

To do this job, the clerk needs things your own code would never need. They must be able to build an empty `Customer` without knowing its constructor arguments — hence the **no-arg constructor**. They must know which piece of the object is the drawer label — hence `@Id`. They must be able to reach into fields directly — hence the rules about **access type**. Sometimes they hand you a placeholder card instead of the real file and fetch the real one only when you read it — hence **proxies** and the rule that entity classes must not be `final`. Keep the clerk in mind and the requirements stop looking arbitrary.

Here is a complete, typical entity for Spring Boot 3 with Hibernate 6. The rest of the lesson explains every line.

```java title="Customer.java"
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "customers",
       uniqueConstraints = @UniqueConstraint(name = "uk_customers_email",
                                             columnNames = "email"))
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected Customer() { }                 // for Hibernate only

    public Customer(String email, String displayName) {
        this.email = requireText(email, "email");
        this.displayName = requireText(displayName, "displayName");
        this.status = CustomerStatus.ACTIVE;
        this.createdAt = Instant.now();
    }

    public void rename(String newName) {
        this.displayName = requireText(newName, "displayName");
    }

    public void deactivate() {
        if (status == CustomerStatus.CLOSED) {
            throw new IllegalStateException("Closed customers cannot be deactivated");
        }
        this.status = CustomerStatus.INACTIVE;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public CustomerStatus getStatus() { return status; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Customer other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override public int hashCode() { return Customer.class.hashCode(); }

    @Override public String toString() {
        return "Customer{id=" + id + ", status=" + status + "}";
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.strip();
    }
}

enum CustomerStatus { ACTIVE, INACTIVE, CLOSED }
```

## Entity Requirements & No-arg Constructor {#c8-entity-requirements}

The Jakarta Persistence specification lists the rules a class must follow to be an entity. Each rule exists because of how a provider creates, tracks and proxies entity instances, so it is worth learning the reason along with the rule.

### The rules

1. **Annotated with `@Entity`** (or declared as an entity in an `orm.xml` mapping file). This is how the provider finds the class while scanning at startup. In Spring Boot, entities must live in or below the package of the `@SpringBootApplication` class unless you configure `@EntityScan`.
2. **A no-argument constructor that is `public` or `protected`.** The class may have other constructors too.
3. **An identifier**: exactly one field or property annotated `@Id` (or `@EmbeddedId` / `@IdClass` for composite keys), mapping to the primary key.
4. **Not `final`, and no `final` persistent fields or methods.**
5. **A class, not an enum, interface or record.** Abstract classes can be entities (useful in inheritance hierarchies); concrete subclasses are instantiated.
6. **Persistent instance fields should be `private`, `protected` or package-private**, and accessed by other classes only through methods. Clients must not read entity fields directly.
7. **Implement `Serializable` only if instances are passed by value** — for example, sent to a remote client or stored in an HTTP session. The specification does not require it otherwise.

### Why a no-arg constructor

When Hibernate loads a row, it does not know how to call *your* constructor: it would have to guess which column goes to which parameter, and your constructor may validate, compute or reject values. So it does the simplest possible thing: it calls the no-arg constructor through reflection to get an "empty" instance, then writes each column's value into the corresponding field (or calls the setter, under property access). The same constructor is used to build proxy subclasses.

The constructor does not need to be public. Making it **`protected`** satisfies the specification and the proxy mechanism (a subclass can call it) while signalling to other developers that it is not for application code. Package-private or `private` no-arg constructors work with Hibernate in many cases, but they are outside the specification and can break proxy generation, so `protected` is the safe choice.

```java title="Constructors on an entity"
protected Customer() { }   // Hibernate: reflection + proxy subclasses

public Customer(String email, String displayName) { ... }   // application code
```

### Why not `final`

To support lazy loading of `@ManyToOne` associations and `getReference()`, Hibernate generates a **proxy**: a runtime subclass of your entity that holds only the identifier and loads the real state the first time a method is called. A `final` class cannot be subclassed, and a `final` method cannot be overridden to trigger loading. Hibernate does not refuse to start when it sees a `final` entity — it logs a warning and gives up proxying that class, so associations to it are loaded eagerly. That is a silent performance cost, which is why the specification forbids it. `final` persistent *fields* are a separate problem: Hibernate must write into them after construction, which is exactly what `final` is meant to prevent.

### Why records cannot be entities

A Java record is final, its fields are final, and it has no no-arg constructor — it breaks three rules at once. More fundamentally, an entity is *mutable by design*: the provider changes its state when it loads it and detects changes you make. Records fit JPA in two other places: as **embeddables** (supported from Jakarta Persistence 3.2, and by Hibernate since 6.2) and as **DTO projections** returned by queries, covered in [[c8-projections]].

### What happens if you break them

Most violations fail at startup, which is the best possible outcome. A class without `@Id` produces an error like "No identifier specified for entity". A class Spring Boot never scanned gives "Not a managed type" when a repository is created for it. A missing no-arg constructor fails later, when Hibernate first tries to instantiate the class, with an `InstantiationException` mentioning "No default constructor for entity". Learn to read these: each one names the rule.

> [!NOTE] Entity requirements are about the class, not the table
> An entity does not need a surrogate key, a `@GeneratedValue`, a `@Version` field or an auditing timestamp. Those are good practices covered in [[c8-identifiers]] and [[c8-optimistic-locking]], not requirements.

## @Table, @Column & Naming Strategies {#c8-table-column-mapping}

Mapping annotations tell the provider which table and columns an entity uses. Without any, a provider applies defaults derived from Java names. In real projects the database schema usually exists already (created by Flyway or Liquibase migrations), so mapping is mostly about making the defaults line up with reality and overriding them where they do not.

### @Table

`@Table` sets the table for an entity. Without it, the table name defaults to the **entity name**, which is the unqualified class name unless you set `@Entity(name = "...")`.

```java title="@Table attributes"
@Entity
@Table(name = "customers",
       schema = "sales",
       uniqueConstraints = @UniqueConstraint(name = "uk_customers_email",
                                             columnNames = "email"),
       indexes = @Index(name = "ix_customers_created_at", columnList = "created_at"))
public class Customer { ... }
```

`name` and `schema` are used for every SQL statement. `uniqueConstraints` and `indexes` are used **only when Hibernate generates the schema** (`spring.jpa.hibernate.ddl-auto=create` and friends, or schema export). They do not create anything in a database managed by migrations, and Hibernate does not check them at runtime. They are still worth writing when they document constraints that exist, but the migration is the source of truth.

Note the difference between the *entity name* and the *table name*. JPQL uses the entity name (`select c from Customer c`); SQL uses the table name (`select * from sales.customers`). Renaming the table in `@Table` does not change any JPQL query.

### @Column

`@Column` customises the mapping of one basic field:

| Attribute | Default | Used for |
|---|---|---|
| `name` | Derived from the field name by the naming strategy | Every SQL statement |
| `nullable` | `true` | DDL generation (`NOT NULL`); Hibernate may also check nulls before insert |
| `length` | `255` | DDL for string columns (`varchar(255)`) |
| `precision`, `scale` | Provider-dependent | DDL for decimal columns (`numeric(12,2)`) |
| `unique` | `false` | DDL for a single-column unique constraint |
| `insertable`, `updatable` | `true` | Whether the column appears in `INSERT` / `UPDATE` statements |
| `columnDefinition` | none | Raw SQL type fragment for DDL — not portable |

The attributes fall into two very different groups. **`name`, `insertable` and `updatable` change runtime behaviour**: `updatable = false` on `createdAt` means Hibernate leaves that column out of every `UPDATE`, so changing the field in Java has no effect on the row. Everything else mainly **describes the schema** for DDL generation. Writing `nullable = false` on a field does not stop your code from setting it to `null`; the database constraint (or Bean Validation's `@NotNull`, see [[c8-bean-validation]]) is what rejects it. Hibernate does check `nullable = false` properties before an insert when `hibernate.check_nullability` is enabled, which it is by default only when Bean Validation is *not* on the classpath.

The `length = 255` default deserves a warning. If Hibernate generates the schema, every unannotated `String` becomes `varchar(255)`. In PostgreSQL, inserting a 300-character value into such a column fails with `ERROR: value too long for type character varying(255)` — it is not silently truncated. Set lengths deliberately, or map long text with a `text` column created by your migration. [[c8-column-nullable-length]] goes deeper.

Fields you do not want persisted at all are marked **`@Transient`** (from `jakarta.persistence`, not the `transient` keyword, though the keyword also excludes a field). Every other non-static field of a supported type is persistent by default, even without `@Column`.

### Naming strategies

A **naming strategy** turns Java names into database identifiers. Hibernate applies two in sequence:

1. The **implicit naming strategy** chooses a *logical* name when you have not given one — for example, the field name `displayName` for a column, or `customer_id` for a foreign key from a field called `customer`.
2. The **physical naming strategy** transforms *every* logical name, explicit or implicit, into the identifier actually used in SQL.

Plain Hibernate's default physical strategy leaves names unchanged, so `displayName` becomes a column called `displayName`. **Spring Boot changes this**: it configures `CamelCaseToUnderscoresNamingStrategy` (Spring Boot 2.6 and later; older versions used the equivalent `SpringPhysicalNamingStrategy`), which converts camel case to snake case and lower-cases the result. That is why Spring Boot projects usually need no `@Column(name = ...)` at all.

| Java name | Plain Hibernate | Spring Boot default |
|---|---|---|
| Class `CustomerOrder` | `CustomerOrder` | `customer_order` |
| Field `displayName` | `displayName` | `display_name` |
| Field `createdAt` | `createdAt` | `created_at` |
| `@Column(name = "DisplayName")` | `DisplayName` | `display_name` |

The last row surprises people: the physical strategy also rewrites names you wrote explicitly. If a legacy schema really uses quoted mixed-case names, configure `spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl` to stop the conversion, and quote identifiers where needed. Changing the strategy on an existing project changes every column name Hibernate uses, so decide once, early.

> [!TIP] Validate the mapping against the real schema
> Setting `spring.jpa.hibernate.ddl-auto=validate` makes Hibernate check at startup that every mapped table and column exists with a compatible type, without changing anything. It catches naming-strategy surprises before the first query fails. [[c8-ddl-auto]] explains the other values and why `update` does not belong in production.

## Field Access vs Property Access {#c8-field-vs-property-access}

The **access type** decides how the provider reads and writes an entity's persistent state: directly through **fields** (field access) or through **getter and setter methods** (property access). It affects where mapping annotations must go, whether your getters and setters run when Hibernate loads or flushes, and which logic can sneak into persistence.

### How the access type is chosen

There is no setting for the default. The provider looks at **where you put `@Id`** (or `@EmbeddedId`):

- `@Id` on a field → **field access** for the whole entity. Hibernate reads and writes fields by reflection, ignores getters and setters, and only looks for mapping annotations on fields.
- `@Id` on a getter → **property access**. Hibernate calls `getX()` to read state for dirty checking and inserts, and `setX(...)` to populate the object when loading. Mapping annotations must be on getters.

The access type is inherited down an entity hierarchy and into embeddables used by the entity, unless overridden.

### What the difference looks like

```java title="Property access: setters run during loading"
@Entity
public class Product {
    private Long id;
    private String sku;

    @Id @GeneratedValue
    public Long getId() { return id; }
    protected void setId(Long id) { this.id = id; }

    public String getSku() { return sku; }
    public void setSku(String sku) {
        // Runs for application code AND every time Hibernate loads a row.
        this.sku = sku.toUpperCase();
    }
}
```

Under property access, `setSku` runs whenever a `Product` is loaded. If old rows contain lower-case SKUs, loading normalises them in memory, dirty checking then sees a difference from the snapshot, and Hibernate issues an `UPDATE` for rows you only read. If `setSku` threw on invalid values, loading historical data would fail. Getters run during every flush, so an expensive or side-effecting getter runs far more often than you expect.

With field access, Hibernate bypasses these methods entirely. Your setters, if you have any, are purely for application code, so they can validate freely, and getters can return defensive copies or computed values without affecting what is stored.

### Which to choose

**Use field access by default** — put `@Id` and all mapping annotations on fields. It is the overwhelming convention in Spring Boot code, keeps annotations next to the state they describe, lets you omit setters (which the next section argues for), and keeps persistence from calling business logic. Property access is occasionally useful when you must persist a value derived from other state, or when a framework requires it.

You can mix the two deliberately with **`@Access`**: annotate the class `@Access(AccessType.FIELD)` and a single getter `@Access(AccessType.PROPERTY)` to persist that one property through its getter. Mixing *accidentally* is a classic bug: if `@Id` is on a field and you put `@Column(name = "sku_code")` on a getter, the annotation is silently ignored and Hibernate maps the field with default naming.

> [!MISTAKE] Annotations split between fields and getters
> If some annotations are on fields and some on getters, only the ones matching the access type (decided by `@Id`) count. The others are ignored without an error, so a column name or `@Transient` you thought you set has no effect. Keep every mapping annotation on the same side as `@Id`.

### Proxies and field access

One interaction to know: with a lazy proxy, the proxy's own fields are empty — the real data lives in a separate target instance. Calling `getSku()` on a proxy triggers initialisation and delegates to the target. Reading `other.sku` *directly* on a proxy (for example inside `equals`) reads the proxy's empty field and returns `null`. This is why entity `equals` methods should call getters on the *other* object, as the example in the [equals/hashCode section](#c8-equals-hashcode) does.

## Constructors, Setters & Domain Methods {#c8-entity-constructors}

The way you expose an entity's state decides whether it can protect its own rules. The common pattern — a public no-arg constructor plus a public getter and setter for every field — lets any code put an entity into any state, including states that make no business sense. A better design treats the entity as an object with behaviour: constructors that create only valid instances, and **domain methods** that express allowed changes.

### Constructors for valid creation

A JPA entity needs a no-arg constructor for Hibernate, but nothing forces application code to use it. Keep it `protected` and provide a public constructor (or a static factory method) that takes everything required:

```java title="Order construction"
protected Order() { }

public Order(Customer customer, Currency currency) {
    this.customer = Objects.requireNonNull(customer);
    this.currency = Objects.requireNonNull(currency);
    this.status = OrderStatus.DRAFT;
    this.createdAt = Instant.now();
}
```

Now `new Order()` does not compile outside the class's package and subclasses, and every `Order` application code creates has a customer, a currency and a starting status. Note what the constructor does *not* take: the `id` (assigned by the database or a sequence) and the `version` (managed by Hibernate). Those are the provider's business.

### Domain methods instead of setters

Replace setters with methods named after what the business does:

```java title="Domain methods on Order"
public void addLine(Product product, int quantity) {
    requireStatus(OrderStatus.DRAFT);
    if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
    lines.add(new OrderLine(this, product, quantity, product.getPrice()));
}

public void submit() {
    requireStatus(OrderStatus.DRAFT);
    if (lines.isEmpty()) throw new IllegalStateException("cannot submit an empty order");
    this.status = OrderStatus.SUBMITTED;
    this.submittedAt = Instant.now();
}

private void requireStatus(OrderStatus expected) {
    if (status != expected) {
        throw new IllegalStateException("order is " + status + ", expected " + expected);
    }
}
```

Compare `order.setStatus(SUBMITTED)` with `order.submit()`. The setter allows submitting an empty order, skipping the timestamp, or moving a cancelled order back to draft; every caller must remember the rules. The domain method enforces them in one place, and it reads like the business language. Because Hibernate uses field access, it never calls these methods, so loading historical data is never blocked by today's rules.

Collections deserve the same care. Expose them read-only — `return Collections.unmodifiableList(lines);` — and change them only through methods such as `addLine` and `removeLine`. That keeps both sides of a bidirectional relationship in sync, which [[c8-bidirectional-sync]] covers.

### Where setters are still fine

Not every field has rules. A free-text `notes` field can have a plain setter. Some frameworks (form binding, older mappers) want setters; it is better to bind to a DTO and call domain methods from the service than to give the entity setters for their sake. The aim is not "no setters ever" but "no setter that lets callers break an invariant".

### Domain methods and dirty checking

Domain methods combine naturally with JPA's change tracking. Inside a transaction, the service loads the entity, calls a method, and returns; dirty checking writes the change:

```java title="Service using a domain method"
@Transactional
public void submitOrder(long orderId) {
    Order order = orderRepository.findById(orderId).orElseThrow();
    order.submit();   // no save() needed — the managed entity is flushed at commit
}
```

This style — behaviour in entities, coordination in services — is the "rich domain model" side of a long debate covered in [[c8-transaction-script-vs-rich-domain]].

## equals/hashCode for Entities {#c8-equals-hashcode}

`equals` and `hashCode` decide when two objects count as "the same". For ordinary value classes the answer is easy: compare all fields. For entities it is hard, because an entity's identity is the database row it represents, and that identity changes during the object's life — a new entity has no id until it is persisted. Getting this wrong produces bugs that appear only when entities are stored in a `HashSet` or used as `HashMap` keys, which happens constantly with `@OneToMany Set<...>` associations.

### What the provider guarantees

Within **one persistence context**, Hibernate guarantees that a given row is represented by at most one Java instance: loading customer 42 twice returns the same object, so the default `Object.equals` (reference equality) works. The problem appears **across** persistence contexts — a detached entity from an earlier request compared with a freshly loaded one, or two entities loaded in different transactions. They represent the same row but are different objects. If your code compares or collects entities across those boundaries, you need a custom `equals`.

### Option 1: do not override

If entities never cross persistence-context boundaries in sets or maps, keep `Object`'s identity-based methods. They are always consistent and never change. Many teams start here and override only when needed.

### Option 2: all fields — always wrong

Comparing every field (what IDEs and Lombok's `@EqualsAndHashCode` generate by default) means the hash changes whenever any field changes. Put an entity in a `HashSet`, rename it, and the set can no longer find it. Including associations is worse: comparing a lazy collection triggers loading or a `LazyInitializationException`, and bidirectional associations recurse forever.

### Option 3: id-based — the naive version breaks

Comparing by primary key is the natural idea, but the obvious implementation fails for new entities. The program below simulates what happens when an entity is added to a set before it is persisted, then receives its generated id:

```java title="HashTrap.java"
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class HashTrap {
    // Mimics a JPA entity whose id is assigned by the database on persist.
    static class Book {
        Long id;
        String title;
        Book(String title) { this.title = title; }

        @Override public boolean equals(Object o) {
            return o instanceof Book b && Objects.equals(id, b.id);
        }
        @Override public int hashCode() { return Objects.hashCode(id); }
    }

    public static void main(String[] args) {
        Set<Book> cart = new HashSet<>();
        Book book = new Book("Dune");
        cart.add(book);                      // stored in the bucket for hash 0
        System.out.println("before persist: " + cart.contains(book));

        book.id = 42L;                       // what persist() + flush does
        System.out.println("after persist:  " + cart.contains(book));
        System.out.println("size:           " + cart.size());

        cart.add(book);                      // "the same" book, added again
        System.out.println("size after re-add: " + cart.size());
    }
}
```

```output
before persist: true
after persist:  false
size:           1
size after re-add: 2
```

`HashSet` placed the book in a bucket chosen from its hash at insertion time, `Objects.hashCode(null)`, which is 0. After the id is assigned, `hashCode()` returns a different value, so `contains` looks in a different bucket and fails, and adding the same object again creates a duplicate. This exact sequence happens in real code: `author.getBooks().add(new Book(...))` followed by `persist` at flush. There is a second bug too: with `Objects.equals(id, b.id)`, *any two* unsaved books are equal (both ids are `null`), so a set refuses to hold two new books at all.

### The fix: id-based equals, constant hashCode

The widely recommended pattern compares ids only when the id is not `null`, and returns a **hash code that never changes**:

```java title="FixedEquals.java"
import java.util.HashSet;
import java.util.Set;

public class FixedEquals {
    static class Book {
        Long id;
        String title;
        Book(String title) { this.title = title; }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Book other)) return false;
            // Two transient (unsaved) books are never equal unless they are the same object.
            return id != null && id.equals(other.id);
        }
        // Constant per class: does not change when the id is assigned.
        @Override public int hashCode() { return Book.class.hashCode(); }
    }

    public static void main(String[] args) {
        Set<Book> cart = new HashSet<>();
        Book book = new Book("Dune");
        cart.add(book);
        book.id = 42L;
        System.out.println("after persist: " + cart.contains(book));

        Book loadedAgain = new Book("Dune");  // a second copy, e.g. from another session
        loadedAgain.id = 42L;
        System.out.println("copy equal:    " + book.equals(loadedAgain));
        System.out.println("copy found:    " + cart.contains(loadedAgain));

        Book a = new Book("Emma"), b = new Book("Emma");
        System.out.println("two new books equal: " + a.equals(b));
    }
}
```

```output
after persist: true
copy equal:    true
copy found:    true
two new books equal: false
```

Why this works:

- **Reflexive and stable**: an object always equals itself (`this == o`), before and after it gets an id, and its hash never moves, so sets keep finding it.
- **Same row means equal**: once persisted, two instances with the same id — from different sessions — are equal.
- **New objects are distinct**: two unsaved entities are unequal, so a set can hold several new ones.
- **The contract holds**: equal objects must have equal hash codes, and a constant trivially satisfies that.

The cost is that every `Book` lands in the same hash bucket, turning `HashSet` lookups into a linear scan of that bucket. In practice, entity collections loaded from a single association are small (dozens or hundreds of items), so this is rarely measurable — but do not put a hundred thousand entities in one `HashSet`.

In a real entity, two details change. Use `instanceof` rather than `getClass() != o.getClass()`, because a Hibernate proxy is a *subclass* of `Book`, so `getClass()` comparison would make a proxy unequal to the real object. And call `other.getId()` rather than reading `other.id`, because on an uninitialised proxy the field is `null` while the getter returns the id (Hibernate answers `getId()` on a proxy without loading it). The `Customer` example at the top of the lesson follows both rules.

### Option 4: natural (business) key

If an entity has a **natural key** — an immutable, unique business identifier such as an ISBN, an email address that never changes, or an order number assigned at creation — base both `equals` and `hashCode` on it. Because it is set in the constructor and never changes, the hash is stable and well distributed, and equality works before persist. The catch is the word *immutable*: many "natural keys" (emails, usernames, phone numbers) do change. Hibernate's `@NaturalId` annotation marks such a field and enables cached lookups by it.

| Approach | Works before persist | Works across sessions | Hash distribution | Main risk |
|---|---|---|---|---|
| Default `Object` methods | Yes | No | Good | Detached copies are never equal |
| All fields | No | Partly | Good | Hash changes on every edit; lazy loading |
| Naive id-based | No | Yes | Good | Lost from sets after persist; all new objects equal |
| Id-based + constant hash | Yes | Yes | One bucket | Slow for very large sets |
| Natural key | Yes | Yes | Good | Key must truly never change |

A third option, assigning a UUID in the constructor so the id exists before persist, removes the problem entirely and is discussed in [[c8-uuid-identifiers]].

> [!INTERVIEW] Why not `Objects.hash(id)` for an entity?
> Because the id is `null` until the entity is persisted, the hash changes at flush. An entity added to a `HashSet` before saving can then no longer be found in it. Use a constant hash with a null-safe id comparison, a truly immutable natural key, or an id assigned at construction.

## toString(), Lombok & Lazy Loading Traps {#c8-to-string-lazy-trap}

`toString()` is called far more often than you think: by loggers, debuggers, string concatenation, exception messages and IDE variable views. On an entity, a `toString()` that touches associations can run extra queries, throw exceptions, or crash with a `StackOverflowError`. Lombok makes these mistakes easy because its annotations generate methods that include every field.

### Trap 1: lazy associations

Associations such as `@OneToMany` are lazy by default, and `@ManyToOne` is often made lazy deliberately. A lazy collection is a placeholder that loads from the database when first accessed. If `toString()` includes the collection:

- **Inside an open persistence context**, logging the entity silently runs an extra `SELECT` — and logging a list of 100 orders can run 100 extra queries (an N+1 problem caused by a log statement).
- **Outside it** (after the transaction has ended, for example in a controller with Open Session in View disabled), accessing the collection throws `LazyInitializationException: could not initialize proxy - no Session` — from inside a log statement, so the real error is hidden behind a logging failure. [[c8-lazy-initialization-exception]] covers this exception in depth.

### Trap 2: bidirectional cycles

A bidirectional association has each side point at the other: an `Author` has a list of `Book`s, and each `Book` has its `Author`. If both `toString()` methods print the other side, they call each other forever. The program below shows it with plain Java objects; no database is needed for this bug:

```java title="ToStringLoop.java"
import java.util.ArrayList;
import java.util.List;

public class ToStringLoop {
    static class Author {
        String name;
        List<Book> books = new ArrayList<>();
        Author(String name) { this.name = name; }
        @Override public String toString() {
            return "Author{name=" + name + ", books=" + books + "}";
        }
    }
    static class Book {
        String title;
        Author author;
        Book(String title, Author author) { this.title = title; this.author = author; }
        @Override public String toString() {
            return "Book{title=" + title + ", author=" + author + "}";
        }
    }

    public static void main(String[] args) {
        Author a = new Author("Herbert");
        a.books.add(new Book("Dune", a));
        try {
            System.out.println(a);
        } catch (StackOverflowError e) {
            System.out.println("StackOverflowError while printing the author");
        }
    }
}
```

```output
StackOverflowError while printing the author
```

`Author.toString` prints `books`, which calls `Book.toString`, which prints `author`, which calls `Author.toString` again, until the thread's stack is exhausted. The same cycle breaks all-field `equals`/`hashCode` and naive JSON serialization of entities ([[c8-entity-serialization]]).

### The safe toString

Print only the identifier and a few **basic** fields that are always loaded — never associations:

```java title="A safe entity toString"
@Override
public String toString() {
    return getClass().getSimpleName() + "{id=" + id + ", status=" + status + "}";
}
```

Avoid sensitive data too: an entity's `toString` ends up in logs, so do not print passwords, tokens or personal data you would not want in a log file.

### Lombok on entities

Lombok's annotations are convenient on DTOs and dangerous on entities:

| Lombok annotation | What it generates | Problem on an entity | Safer alternative |
|---|---|---|---|
| `@Data` | Getters, setters, all-field `equals`/`hashCode`, all-field `toString`, required-args constructor | Every trap in this lesson at once | Do not use on entities |
| `@EqualsAndHashCode` | All non-static, non-transient fields | Hash changes on edit; touches lazy associations; cycles | Hand-written id-based version |
| `@ToString` | All fields | Lazy loading, `LazyInitializationException`, cycles | `@ToString(onlyExplicitlyIncluded = true)` with `@ToString.Include` on safe fields, or `@ToString.Exclude` on associations |
| `@Setter` (class level) | Setter for every field | Allows invalid states; exposes `id` and `version` | Domain methods |
| `@Getter`, `@NoArgsConstructor(access = AccessLevel.PROTECTED)` | Getters; protected no-arg constructor | Generally safe | — |
| `@Builder` | Builder plus an all-args constructor | Bypasses invariants; can remove the no-arg constructor unless you add one | Explicit constructor or factory method |

A reasonable Lombok setup for entities is `@Getter` plus `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, with hand-written `equals`, `hashCode` and `toString`. Many IDEs and static analysis tools (for example the JPA Buddy plugin and IntelliJ IDEA inspections) flag `@Data` on `@Entity` classes for exactly these reasons.

> [!WARNING] Debuggers call toString too
> An IDE's variable view calls `toString()` on objects to display them. With a lazy-loading `toString`, pausing at a breakpoint can run queries, change what happens next, or throw exceptions that never occur without the debugger. If behaviour changes when you debug, suspect `toString`.

## Mutable Entities vs Immutable Domain Models {#c8-entity-immutability}

Modern Java favours immutable objects — records, final fields, no setters — because they are easy to reason about and safe to share between threads ([[c1-immutability]]). JPA entities go the other way: they are **mutable by design**. The provider writes into their fields when loading, dirty checking works by detecting *changes to the same object*, and lazy proxies fill themselves in later. Understanding this tension helps you decide where immutability fits around a JPA model.

### Why entities are mutable

Dirty checking assumes you change the managed instance in place. If you replaced it with a new immutable copy, Hibernate would not know: the persistence context still holds the old instance and its snapshot. Proxies and lazy collections likewise need to change state after construction. So an entity cannot be a record, and making its persistent fields `final` breaks the provider.

What you *can* do is make an entity **behave** immutably from the outside, or make it truly read-only in the database.

### Degrees of immutability for entities

**Controlled mutability.** The previous section's design — protected constructor, no public setters, domain methods only — is the everyday answer. The entity is mutable, but only in ways the business allows, and fields like `createdAt` never change after construction.

**Fields that never change after insert.** `@Column(updatable = false)` leaves a column out of `UPDATE` statements, so `createdAt` or an external reference cannot be overwritten even if the field changes in memory.

**Read-only entities.** Hibernate's `@org.hibernate.annotations.Immutable` marks an entity whose rows the application never updates — a reference table of countries, an append-only audit log, an entity mapped to a database view. Hibernate skips dirty checking for it (saving memory and flush time) and does not issue `UPDATE` statements for changes to its instances. You can still insert new rows, and deleting via `remove` remains possible; bulk JPQL `update` statements on an immutable entity are rejected or produce a warning depending on configuration. For read-only access to mutable entities, Hibernate also supports read-only queries and transactions, covered in [[c8-read-only-queries]].

**Immutable value objects inside entities.** An `Address` or `Money` value has no identity of its own, so it can be immutable: map it as an `@Embeddable` and replace it as a whole (`customer.moveTo(new Address(...))`) rather than mutating it. With Jakarta Persistence 3.2 (Hibernate 6.2+ supports it already) an embeddable can be a record. [[c8-embeddables]] covers the mapping.

```java title="Immutable value inside a mutable entity"
@Embeddable
public record Address(String line1, String city, String postalCode) { }

// in Customer:
@Embedded
private Address address;

public void moveTo(Address newAddress) {
    this.address = Objects.requireNonNull(newAddress);   // replace, never mutate
}
```

### Separate domain model and persistence model

Some teams go further and keep an **immutable domain model** (records or final classes with business logic) separate from **JPA entities** used only for storage, mapping between them in a repository adapter. This is common in hexagonal or "clean" architectures.

The benefits: business logic is pure, immutable and testable without JPA; persistence concerns (no-arg constructors, proxies, lazy loading) never leak into the domain. The costs are real: two classes per concept, mapping code to maintain, and loss of the JPA features that depend on tracking mutable instances. You can no longer load an entity, call a method and let dirty checking write it — you map to an entity, which must be loaded or merged to update the right row, and you take on change detection, lazy loading and optimistic locking yourself.

For most CRUD-heavy Spring services, **a rich, carefully encapsulated entity is the pragmatic choice**: it is the model JPA was designed for. A separate immutable domain model earns its cost when business rules are complex, change often, and must stay independent of the storage technology. Immutable records shine at the *edges* in either design: as DTOs for API requests and responses ([[c6-record-dtos]], [[c8-dto-boundaries]]) and as query projections.

| Design | Mutability | Uses dirty checking | Extra code | Good fit |
|---|---|---|---|---|
| Public setters everywhere | Unrestricted | Yes | None | Prototypes |
| Encapsulated entity with domain methods | Controlled | Yes | Little | Most Spring services |
| `@Immutable` entity | None (no updates) | No | None | Reference data, views, append-only logs |
| Immutable domain model + separate entities | Domain immutable | Not directly | Mapping layer | Complex domains, hexagonal architecture |

## How it works internally

When Spring Boot starts, Hibernate scans the configured packages for `@Entity` classes and builds a metamodel for each: the table name after both naming strategies, each persistent attribute (fields or properties, depending on where `@Id` was found), its column, its Java type and the JDBC type that maps to it, and the identifier and version attributes. Errors such as a missing `@Id` surface here.

When an entity is **loaded**, Hibernate runs the `SELECT`, calls the no-arg constructor (or reuses a proxy's target), writes each column value into its field by reflection or by a generated accessor (Hibernate 6 can also use bytecode enhancement), registers the instance in the persistence context under its id, and stores a copy of the loaded values as the **snapshot**. When the persistence context **flushes**, it reads each managed entity's current values, compares them with the snapshot, and builds an `UPDATE` for any that differ, leaving out `updatable = false` columns and skipping `@Immutable` entities. None of this calls `equals` on your entity: the persistence context identifies instances by entity type and id, which is why a poor `equals` breaks *your* collections rather than Hibernate's bookkeeping.

```mermaid title="Loading and flushing an entity"
sequenceDiagram
  participant App as Service code
  participant H as Hibernate
  participant DB as Database
  App->>H: find(Customer.class, 42)
  H->>DB: SELECT ... FROM customers WHERE id = 42
  DB-->>H: row
  H->>H: new Customer() via no-arg constructor, set fields, store snapshot
  H-->>App: managed Customer
  App->>App: customer.rename("Ada L.")
  App->>H: commit
  H->>H: compare fields with snapshot: display_name changed
  H->>DB: UPDATE customers SET display_name = ?, version = ? WHERE id = ? AND version = ?
```

The `version` column appears in the `UPDATE` because of `@Version`, which turns this into an optimistic-locking check ([[c8-optimistic-locking]]).

## In real systems

Production entity code in a Spring Boot service usually looks like the `Customer` at the top of this lesson: field access, a `protected` no-arg constructor, a public constructor that takes required data, domain methods instead of a setter per field, `@Enumerated(EnumType.STRING)` (never the default `ORDINAL`, which breaks when an enum constant is inserted in the middle; see [[c8-enum-mapping]]), `@Version` for optimistic locking, and a short `equals`/`hashCode`/`toString` written by hand. The schema is owned by Flyway or Liquibase migrations, Hibernate runs with `ddl-auto=validate`, and Spring Boot's snake-case naming strategy removes most `@Column(name = ...)` annotations.

Entities stay inside the transactional service layer. Controllers receive and return DTOs, which avoids lazy-loading surprises during JSON serialization and stops API clients from depending on the table structure ([[c8-dto-boundaries]]). Reporting screens use projections rather than loading full entities. Teams also add an architecture test or code review rule against `@Data` on entities, because the bugs it causes show up only under specific data and load conditions.

## Common mistakes

**`@Data` on an entity.** Generates all-field `equals`, `hashCode` and `toString` plus public setters. Replace with `@Getter`, a protected no-arg constructor and hand-written methods.

**Hash code based on a generated id.** The hash changes at flush and entities vanish from `HashSet`s. Use a constant hash code with a null-safe id comparison, or a truly immutable natural key.

**`getClass()` comparison in `equals`.** A Hibernate proxy is a subclass, so a proxy never equals the real instance. Use `instanceof` and getters on the other object.

**Associations in `toString`.** Causes hidden queries, `LazyInitializationException` in logs, and `StackOverflowError` with bidirectional links. Print the id and basic fields only.

**Trusting `@Column(nullable = false, length = 50)` to validate.** These mostly describe DDL. Enforce rules in the database schema and with Bean Validation or domain methods.

**Annotations on getters with `@Id` on a field.** The getter annotations are silently ignored. Keep every mapping annotation on the same side as `@Id`.

**Making entities `final` or using records as entities.** Proxies cannot be created for final classes, so lazy associations become eager; records cannot be entities at all. Use records for embeddables (Jakarta Persistence 3.2 / Hibernate 6.2+) and DTOs.

**Business validation in setters under property access.** Hibernate calls the setters when loading, so old data can fail to load or be "corrected" and written back. Use field access.

## Interview perspective

Entity design comes up in almost every backend interview that mentions Spring or Hibernate.

- *"What does a class need to be a JPA entity?"* `@Entity`, an `@Id`, a public or protected no-arg constructor, not final. Then explain *why*: reflection-based instantiation and proxy subclasses.
- *"How would you implement `equals` and `hashCode` for an entity?"* Explain why all-field and naive id-based versions fail, then give the null-safe id comparison with a constant hash code, or a natural key, and mention proxies (`instanceof`, getters).
- *"Why is `@Data` a bad idea on entities?"* All-field equals/hashCode and toString: changing hash codes, lazy loading, `LazyInitializationException`, infinite recursion with bidirectional links.
- *"Field or property access?"* Decided by where `@Id` is; field access is preferred because persistence does not run business logic in getters and setters.
- *"Can a record be an entity?"* No — it is final with final fields and no no-arg constructor — but it can be an embeddable (Jakarta Persistence 3.2) or a projection DTO.
- Follow-ups: what `updatable = false` does, how Spring Boot maps `createdAt` to `created_at`, when `@Immutable` helps, and how you would keep business rules out of setters.

## Practice

1. Write a `Product` entity with field access, a protected no-arg constructor, a public constructor requiring `sku` and `price`, a `changePrice` domain method that rejects negative prices, and a safe `toString`. List every column name Spring Boot's naming strategy will produce.
2. Modify `HashTrap.java` to use Lombok-style all-field `equals`/`hashCode` (compare `id` and `title`), add a book to a set, change its title, and predict then check the output of `contains`.
3. Extend `FixedEquals.java` with a `BookProxy extends Book` class whose `id` field stays `null` but whose `getId()` returns 42. Show that an `equals` reading `other.id` fails and one calling `other.getId()` works.
4. An entity has `@Id` on a field and `@Column(name = "full_name")` on `getName()`. What column does Hibernate use for `name` under Spring Boot defaults, and why?
5. Decide whether each should be a regular entity, an `@Immutable` entity, an embeddable record or a DTO record: a country reference table, a shipping address, an API response for an order, a bank account.

```quiz
Q: Why does the JPA specification require entities to have a public or protected no-arg constructor?
- [ ] So Spring can inject dependencies into entities
- [x] The provider creates instances by reflection when loading rows and when generating proxy subclasses, without knowing your constructor's parameters
- [ ] So that entities can be serialized to JSON
- [ ] Because JPQL queries call the constructor for every result row
> Hibernate instantiates an empty object with the no-arg constructor and then fills its fields from the row. Proxy subclasses also call it. It can be `protected`, which keeps application code from using it. JSON libraries may need constructors too, but that is not why JPA requires one.
```

```quiz
Q: An entity uses `return Objects.hash(id);` in `hashCode()` with a database-generated id. It is added to a `HashSet` before persist. What happens after the transaction flushes?
- [ ] Nothing changes, because the set rehashes automatically
- [x] `contains(entity)` returns false, because the entity sits in the bucket for its old hash code
- [ ] Hibernate throws an exception at flush
- [ ] The set automatically removes the entity
> `HashSet` chooses a bucket when an element is added and never moves it when the element's hash changes. After the id is assigned, lookups search a different bucket. A constant hash code, an immutable natural key, or an id assigned in the constructor avoids this.
```

```quiz
Q: In an entity, `@Id` is placed on the `id` field, and `@Column(name = "sku_code")` is placed on `getSku()`. What does Hibernate do?
- [ ] Uses property access for `sku` and field access for the rest
- [ ] Fails at startup with an error about mixed access
- [x] Uses field access everywhere and ignores the annotation on the getter, so `sku` maps to the default column name
- [ ] Uses property access for the whole entity
> The placement of `@Id` decides the access type for the whole entity. Under field access, Hibernate reads annotations from fields only, so the getter's annotation is silently ignored. Use `@Access(AccessType.PROPERTY)` on the getter to opt in deliberately.
```

```quiz
Q: Which `toString()` is safest for an entity with a lazy `@OneToMany` collection and a bidirectional link?
- [ ] Lombok's default `@ToString`
- [ ] One that prints all fields, including the collection
- [x] One that prints the class name, id and a few basic always-loaded fields
- [ ] One that prints the collection's size instead of its contents
> Printing the collection or its size initialises it, which runs a query or throws `LazyInitializationException` outside a transaction, and printing both sides of a bidirectional link recurses until `StackOverflowError`. The id and basic columns are loaded with the entity and cannot trigger either problem.
```

## Quick revision {#quick-revision}

- **Entity**: class mapped to a table, managed by the provider; instance ↔ row, field ↔ column, `@Id` ↔ primary key.
- **Requirements**: `@Entity`; `@Id`; public/protected no-arg constructor (prefer `protected`); not final, no final persistent fields/methods; not an enum, interface or record; non-public fields; `Serializable` only if passed by value.
- **Why**: reflection instantiation + proxy subclasses. Final class → Hibernate cannot proxy → lazy associations become eager.
- **`@Table`**: `name`, `schema` used at runtime; `indexes`, `uniqueConstraints` only for DDL generation. JPQL uses entity name, SQL uses table name.
- **`@Column`**: `name`, `insertable`, `updatable` affect runtime SQL; `nullable`, `length` (default 255), `precision`, `scale`, `unique` mainly DDL. PostgreSQL rejects too-long values, it does not truncate.
- **Naming**: Spring Boot uses `CamelCaseToUnderscoresNamingStrategy` → `createdAt` → `created_at`, also applied to explicit names. Plain Hibernate keeps names as-is. Use `ddl-auto=validate`.
- **Access type**: decided by `@Id` placement. Field access preferred; property access calls getters/setters during load and flush. Mismatched annotations are silently ignored; `@Access` to mix deliberately.
- **Design**: protected no-arg constructor + public constructor with required data; domain methods (`submit()`) instead of setters; read-only collection views.
- **equals/hashCode**: not all fields; not naive `Objects.hash(id)`. Use `instanceof`, `id != null && id.equals(other.getId())`, constant `hashCode`; or an immutable natural key; or a constructor-assigned UUID.
- **toString**: id and basic fields only; never associations. Avoid `@Data`, `@EqualsAndHashCode`, default `@ToString`, class-level `@Setter` on entities.
- **Immutability**: entities are mutable by design (dirty checking, proxies). Use controlled mutability, `updatable = false`, Hibernate `@Immutable` for read-only data, record embeddables for values, records for DTOs.

## Key takeaways {#key-takeaways}

- An entity is created, filled and proxied by the provider, and every specification requirement — no-arg constructor, non-final class, `@Id` — follows from that.
- Mapping annotations split into those that change runtime SQL (`name`, `updatable`) and those that only describe the schema for DDL generation; the database and validation enforce constraints.
- Spring Boot's naming strategy converts camel case to snake case, including explicit names; validate mappings against the real schema at startup.
- Use field access and keep all mapping annotations on fields, so persistence never runs business logic in getters and setters.
- Give entities constructors that create only valid objects and domain methods that enforce the rules, instead of a public setter per field.
- Entity `equals`/`hashCode` must survive the id being assigned and Hibernate proxies: null-safe id comparison with a constant hash, or an immutable natural key.
- Keep `toString` to the id and basic fields, and keep Lombok's `@Data` away from entities.
- Entities are mutable by design; put immutability where it fits — value objects, read-only entities, DTOs and projections.
