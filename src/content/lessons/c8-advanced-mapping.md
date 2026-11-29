---
summary: Real domain models use inheritance, spread one entity across several tables, and hide rows that should not be visible to the current tenant or user. This lesson shows how JPA and Hibernate map each of those to relational tables, what SQL every choice produces, and how to pick the right one.
difficulty: advanced
minutes: 60
objectives:
  - Compare SINGLE_TABLE, JOINED and TABLE_PER_CLASS by the tables they create and the SQL they run for polymorphic and concrete queries
  - Choose between @MappedSuperclass and entity inheritance for shared fields
  - Map one entity onto two tables with @SecondaryTable and predict its joins and inserts
  - Apply static row restrictions with @SQLRestriction (formerly @Where) and dynamic ones with @Filter
  - Explain where filters do not apply and how Hibernate's @TenantId supports discriminator-based multitenancy
---

## Introduction

Java classes and relational tables do not have the same shape. Java has inheritance: a `CardPayment` *is a* `Payment`, and a method that takes a `Payment` accepts it. SQL has no inheritance at all — a table is a flat set of columns. Java objects are one unit; in a database, one logical record is sometimes split across two tables for historical or performance reasons. And in Java, whether you can see an object depends on whether you hold a reference to it, while in a multi-tenant database, every query must quietly exclude other customers' rows.

This lesson covers the mapping tools Hibernate gives you for those three mismatches. **Inheritance mapping** decides how a class hierarchy becomes one or more tables. **`@SecondaryTable`** maps one entity onto several tables. **Row restrictions and filters** add `WHERE` conditions to every query for an entity, either always or only when switched on.

Each tool is easy to declare and has a cost you only see in the generated SQL, so this lesson shows the SQL for every option. Versions: Jakarta Persistence 3.1, Hibernate 6.4+ (the default in Spring Boot 3.2 and later), PostgreSQL 16.

## Before you start

- **Entities and column mapping** — `@Entity`, `@Table`, `@Column`. See [[c8-entities]] and [[c8-table-column-mapping]].
- **Identifiers** — `@Id`, `@GeneratedValue`, and the difference between `IDENTITY` and `SEQUENCE`. See [[c8-identifiers]] and [[c8-identity-vs-sequence]].
- **Relationships** — `@ManyToOne` and `@OneToMany`. See [[c8-relationships]].
- **SQL joins and unions** — what `INNER JOIN`, `LEFT JOIN` and `UNION ALL` return. See [[c7-joins]] and [[c7-left-join]].
- **JPQL** — writing queries against entities. See [[c8-jpql-vs-hql]].

## The intuition

Imagine you must store a company's payment records on paper. There are card payments (with a card's last four digits) and bank transfers (with an IBAN). You have three options for filing them.

You could use **one big form** with a box for every possible field and a tick box saying which kind it is. Every record is in one drawer and easy to find, but every card payment has an empty IBAN box. That is `SINGLE_TABLE`.

You could use **a common front sheet plus a kind-specific back sheet**, stapled together by a shared reference number. Nothing is blank, but reading a full record means finding both sheets. That is `JOINED`.

You could use **a completely separate form per kind**, each repeating the common fields, filed in separate drawers. Reading one kind is fast; finding "all payments over 100" means searching every drawer. That is `TABLE_PER_CLASS`.

The paper analogy breaks at one point: a database can enforce that every back sheet has a matching front sheet (a foreign key), and it can search several drawers in one statement. The trade-offs are about query cost and constraints, not about losing records.

## Inheritance Mapping Strategies {#c8-inheritance-mapping}

**Inheritance mapping** is how an ORM stores a hierarchy of entity classes in relational tables, so that you can persist subclasses and query either a specific subclass or the base class **polymorphically** — getting back a mix of subclass instances.

Here is the hierarchy used through this lesson:

```java title="Payment.java"
@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)  // or JOINED, TABLE_PER_CLASS
public abstract class Payment {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    private BigDecimal amount;
    private Instant createdAt;
}

@Entity
public class CardPayment extends Payment {
    private String cardLast4;
}

@Entity
public class BankTransfer extends Payment {
    private String iban;
}
```

`Payment` is an entity in its own right — you can write `select p from Payment p` or have an `Order` with `@ManyToOne Payment payment` — even though it is `abstract`. That is the key difference from `@MappedSuperclass`, covered next. The `@Inheritance` annotation goes on the root of the hierarchy and applies to every subclass; if you leave it out, the strategy is `SINGLE_TABLE`.

JPA defines three strategies. They differ in how many tables exist and what the database has to do to answer two kinds of query: a **polymorphic query** (`select p from Payment p where p.amount > 100`) and a **concrete query** (`select c from CardPayment c`).

| | `SINGLE_TABLE` | `JOINED` | `TABLE_PER_CLASS` |
|---|---|---|---|
| Tables | One for the whole hierarchy | One per class, including the root | One per concrete class |
| Polymorphic query | One table, no joins | Outer join of all subclass tables | `UNION ALL` of all concrete tables |
| Concrete query | One table, filtered by discriminator | Join subclass table with root | One table |
| Insert | One row | One row per level | One row |
| `NOT NULL` on subclass columns | Not with plain column constraints | Yes | Yes |
| Polymorphic `@ManyToOne` target | Simple foreign key | Simple foreign key to root | No real foreign key possible |
| Typical use | Default; small, stable hierarchies | Many subclass fields, strict constraints | Rarely; queries almost always concrete |

The next three sections take each strategy in turn. Whichever you pick, a **polymorphic association** — a field typed as the base class, such as `Order.payment` — means Hibernate may need to work out the subclass when it loads the row, and a lazy `@ManyToOne Payment` proxy is a subclass of `Payment`, not of `CardPayment`. Testing `order.getPayment() instanceof CardPayment` on an uninitialised proxy returns `false` even when the row is a card payment. Use `Hibernate.unproxy(...)` or, better, a polymorphic method on `Payment` instead of `instanceof` checks (see [[c8-lazy-proxies]]).

> [!TIP] Ask whether you need inheritance at all
> If no query or association ever targets the base class, you do not need entity inheritance. Shared fields can come from a `@MappedSuperclass`, and a variable part can often be an embeddable or a JSON column. Entity inheritance is worth its cost when you really query or reference the abstraction.

## @MappedSuperclass {#c8-mapped-superclass}

A **`@MappedSuperclass`** is a class whose fields and mappings are inherited by entity subclasses, but which is not itself an entity. It has no table, it cannot be queried in JPQL, and no association can point to it. It is a way to share columns, not to model an "is-a" relationship the database knows about.

The classic use is common bookkeeping fields:

```java title="BaseEntity.java"
@MappedSuperclass
public abstract class BaseEntity {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() { createdAt = Instant.now(); }

    public Long getId() { return id; }
}

@Entity
@Table(name = "customers")
public class Customer extends BaseEntity {
    private String name;
}

@Entity
@Table(name = "invoices")
public class Invoice extends BaseEntity {
    private BigDecimal total;
}
```

Hibernate creates two unrelated tables, each with its own copy of the inherited columns:

```sql
create table customers (id bigint not null, version bigint not null,
                        created_at timestamp(6) with time zone not null,
                        name varchar(255), primary key (id));
create table invoices  (id bigint not null, version bigint not null,
                        created_at timestamp(6) with time zone not null,
                        total numeric(38,2), primary key (id));
```

Everything declared on the superclass is inherited: the id and its generator, `@Version`, column definitions, and lifecycle callbacks such as `@PrePersist` (see [[c8-entity-callbacks]]). A subclass can rename an inherited column with `@AttributeOverride(name = "createdAt", column = @Column(name = "inserted_at"))`, or override an inherited association's join column with `@AssociationOverride`.

### When to use it, and when not

Use `@MappedSuperclass` when classes share **implementation**: ids, versions, audit timestamps. It is what Spring Data's `AbstractPersistable` and `AbstractAuditable` do.

Do not use it when you need the abstraction in queries or relationships. Because `BaseEntity` is not an entity, `select b from BaseEntity b` is not valid JPQL, and `@ManyToOne BaseEntity owner` will not map. If you find yourself wanting "all invoices and credit notes" in one query, or a reference that can point to either, you need entity inheritance with one of the three strategies.

A mapped superclass can sit inside an entity hierarchy too — for example, `BaseEntity` above `Payment`, with `Payment` using `SINGLE_TABLE`. The mapped superclass contributes columns; the entity root defines the strategy.

| | `@MappedSuperclass` | Entity inheritance |
|---|---|---|
| Superclass has a table | No | Depends on strategy |
| Query the superclass in JPQL | No | Yes, polymorphically |
| Associations to the superclass | No | Yes |
| Typical use | Shared id/version/audit fields | Real domain "is-a" hierarchies |

## SINGLE_TABLE Strategy {#c8-single-table-inheritance}

**`SINGLE_TABLE`** stores every class in a hierarchy in one table. The table has the union of all columns from all classes, plus a **discriminator column** that says which class each row belongs to. It is JPA's default strategy.

```java title="Payment.java"
@Entity
@Table(name = "payments")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "kind", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class Payment { /* id, amount, createdAt */ }

@Entity
@DiscriminatorValue("CARD")
public class CardPayment extends Payment { private String cardLast4; }

@Entity
@DiscriminatorValue("BANK")
public class BankTransfer extends Payment { private String iban; }
```

Without `@DiscriminatorColumn`, the column is named `DTYPE`; without `@DiscriminatorValue`, each value is the entity name (`CardPayment`). Naming them explicitly is better: renaming a Java class should not silently change data in the database.

The schema Hibernate generates:

```sql
create table payments (
    id bigint not null,
    kind varchar(20) not null,
    amount numeric(38,2),
    created_at timestamp(6) with time zone,
    card_last4 varchar(255),   -- null for every BANK row
    iban varchar(255),         -- null for every CARD row
    primary key (id)
);
```

### The SQL it runs

Persisting a `CardPayment` is one insert, with the discriminator filled in:

```sql
insert into payments (amount, card_last4, created_at, kind, id) values (?, ?, ?, 'CARD', ?)
```

A polymorphic query reads one table, and Hibernate uses `kind` to decide which class to instantiate for each row:

```sql
-- select p from Payment p where p.amount > 100
select p.id, p.kind, p.amount, p.created_at, p.card_last4, p.iban
from payments p where p.amount > 100
```

A concrete query adds a discriminator predicate:

```sql
-- select c from CardPayment c
select c.id, c.amount, c.created_at, c.card_last4 from payments c where c.kind = 'CARD'
```

There are no joins anywhere, which is why `SINGLE_TABLE` is usually the fastest strategy for both reads and writes. Queries by type benefit from an index on `kind` when the table is large and one type is rare; otherwise a composite index starting with the column you filter on most is more useful.

### The cost: nullable subclass columns

Because a `BANK` row has no card number, `card_last4` must allow `NULL`. You cannot declare `@Column(nullable = false)` on a subclass field and get a plain `NOT NULL` constraint — inserts of other subclasses would fail. The integrity rule "every card payment has `card_last4`" moves into Java validation, or into a database `CHECK` constraint that you write in your migration:

```sql
alter table payments add constraint card_has_last4
    check (kind <> 'CARD' or card_last4 is not null);
```

The other cost is width. A hierarchy with ten subclasses of fifteen fields each produces a table of 150-plus mostly-empty columns. PostgreSQL stores nulls cheaply (a bitmap per row), so storage is rarely the problem; readability, migrations and constraint management are.

> [!NOTE] Discriminator formulas
> When an existing table has no discriminator column but the type can be inferred, Hibernate's `@DiscriminatorFormula("case when iban is not null then 'BANK' else 'CARD' end")` computes it with SQL instead. It is useful for legacy schemas; for new ones, a real column is clearer.

## JOINED Strategy {#c8-joined-inheritance}

**`JOINED`** gives every class in the hierarchy its own table. The root table holds the root's fields; each subclass table holds only that subclass's fields, and its primary key is also a foreign key to the root table's primary key. A full object is assembled by joining the tables.

```java title="Payment.java"
@Entity
@Table(name = "payments")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Payment { /* id, amount, createdAt */ }

@Entity
@Table(name = "card_payments")
@PrimaryKeyJoinColumn(name = "payment_id")   // optional; default reuses "id"
public class CardPayment extends Payment {
    @Column(nullable = false)
    private String cardLast4;
}

@Entity
@Table(name = "bank_transfers")
public class BankTransfer extends Payment {
    @Column(nullable = false)
    private String iban;
}
```

```sql
create table payments (id bigint not null, amount numeric(38,2),
                       created_at timestamp(6) with time zone, primary key (id));
create table card_payments (payment_id bigint not null, card_last4 varchar(255) not null,
                            primary key (payment_id));
create table bank_transfers (id bigint not null, iban varchar(255) not null,
                             primary key (id));
alter table card_payments add constraint fk_card_payment
    foreign key (payment_id) references payments;
alter table bank_transfers add constraint fk_bank_transfer
    foreign key (id) references payments;
```

The schema is normalised: no nullable subclass columns, `NOT NULL` works, and each table is narrow.

### The SQL it runs

Persisting a `CardPayment` writes two rows, root first so the foreign key is satisfied:

```sql
insert into payments (amount, created_at, id) values (?, ?, ?)
insert into card_payments (card_last4, payment_id) values (?, ?)
```

A concrete query joins the subclass table to its parents — an inner join, because every card payment has a root row:

```sql
-- select c from CardPayment c
select c.payment_id, c1.amount, c1.created_at, c.card_last4
from card_payments c join payments c1 on c1.id = c.payment_id
```

A polymorphic query has to look at **every** subclass table, because any row might be any subclass. Hibernate outer-joins them all and uses a `CASE` on which joined key is not null to decide the class:

```sql
-- select p from Payment p where p.amount > 100
select p.id,
       case when c.payment_id is not null then 1
            when b.id is not null then 2 end as clazz_,
       p.amount, p.created_at, c.card_last4, b.iban
from payments p
left join card_payments c on p.id = c.payment_id
left join bank_transfers b on p.id = b.id
where p.amount > 100
```

With two subclasses this is cheap. With a deep or wide hierarchy — say twelve subclasses — every polymorphic query and every load of a polymorphic `@ManyToOne` becomes a twelve-way outer join. Primary-key joins are fast, but the plan grows, and fetching many rows multiplies the work. That is the strategy's real cost.

`JOINED` does not need a discriminator column: the `CASE` expression replaces it. You may still add `@DiscriminatorColumn` on the root; Hibernate will then write it on insert and other tools reading the schema can tell rows apart without joining.

```mermaid title="JOINED tables share one key"
erDiagram
    payments ||--o| card_payments : "id = payment_id"
    payments ||--o| bank_transfers : "id = id"
    payments {
        bigint id PK
        numeric amount
    }
    card_payments {
        bigint payment_id PK
        varchar card_last4
    }
    bank_transfers {
        bigint id PK
        varchar iban
    }
```

Pick `JOINED` when subclasses have many fields of their own, when database-level `NOT NULL` and foreign keys on subclass columns matter (for example, if other systems write to these tables), and when most queries are concrete or the hierarchy is small.

## TABLE_PER_CLASS Strategy {#c8-table-per-class}

**`TABLE_PER_CLASS`** gives every **concrete** class its own complete table, containing both inherited and own columns. An abstract root has no table. There is no join between tables; instead, polymorphic queries combine all the tables with `UNION ALL`. The JPA specification marks this strategy as optional, but Hibernate supports it.

```java title="Payment.java"
@Entity
@Inheritance(strategy = InheritanceType.TABLE_PER_CLASS)
public abstract class Payment {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)   // not IDENTITY
    private Long id;
    private BigDecimal amount;
}

@Entity @Table(name = "card_payments")
public class CardPayment extends Payment { private String cardLast4; }

@Entity @Table(name = "bank_transfers")
public class BankTransfer extends Payment { private String iban; }
```

```sql
create table card_payments  (id bigint not null, amount numeric(38,2),
                             card_last4 varchar(255), primary key (id));
create table bank_transfers (id bigint not null, amount numeric(38,2),
                             iban varchar(255), primary key (id));
```

### The SQL it runs

Concrete operations touch one table and are as fast as for a standalone entity:

```sql
-- select c from CardPayment c
select c.id, c.amount, c.card_last4 from card_payments c
```

A polymorphic query unions every concrete table, padding missing columns with nulls:

```sql
-- select p from Payment p where p.amount > 100
select p.id, p.clazz_, p.amount, p.card_last4, p.iban
from (
    select id, amount, card_last4, null as iban, 1 as clazz_ from card_payments
    union all
    select id, amount, null as card_last4, iban, 2 as clazz_ from bank_transfers
) p
where p.amount > 100
```

PostgreSQL can usually push the `where` down into each branch, so each table can use its own index; the cost is still one scan per table, and sorting or paginating the combined result happens after the union.

### Two hard limits

**Identifiers must be unique across all tables.** Hibernate identifies a `Payment` by its id alone, so card payment 7 and bank transfer 7 cannot both exist. An `IDENTITY` column per table would hand out 7 twice, so Hibernate rejects `GenerationType.IDENTITY` for this strategy at startup. Use a shared sequence (`SEQUENCE`, which Hibernate shares across the hierarchy) or UUIDs (see [[c8-uuid-identifiers]]).

**Polymorphic associations have no foreign key.** If `Order` has `@ManyToOne Payment payment`, the `payment_id` column may refer to a row in either table, and no SQL foreign key can reference two tables. Referential integrity is lost, and loading the association requires the union query.

Because of those limits, `TABLE_PER_CLASS` fits only hierarchies that are almost always queried by concrete type, where you still occasionally want a polymorphic query — for instance, reporting over archived and live tables. If you never need the polymorphic query, a `@MappedSuperclass` gives the same tables without the restrictions.

> [!WARNING] Polymorphic pagination
> `select p from Payment p order by p.createdAt` with `setMaxResults(20)` must union every table, sort the combined rows, then take 20. On large tables, this is the query that turns `TABLE_PER_CLASS` from "fine" to "slow". Test it with production-sized data before committing to the strategy.

## @SecondaryTable {#c8-secondary-table}

**`@SecondaryTable`** maps a single entity onto more than one table. The entity's primary table holds some columns; one or more secondary tables, each sharing the same primary key, hold the rest. Unlike inheritance, there is only one class — the split is purely a storage detail.

It exists mostly for schemas you do not control: a legacy database where customer data was split into `customers` and `customer_details`, or a table that a large, rarely used column was moved out of. It can also be a deliberate choice to keep a hot table narrow.

```java title="Customer.java"
@Entity
@Table(name = "customers")
@SecondaryTable(
    name = "customer_profiles",
    pkJoinColumns = @PrimaryKeyJoinColumn(name = "customer_id"))
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    private String email;                    // customers.email

    @Column(table = "customer_profiles")
    private String bio;                      // customer_profiles.bio

    @Column(table = "customer_profiles", name = "avatar_url")
    private String avatarUrl;                // customer_profiles.avatar_url
}
```

Each field goes to the primary table unless its `@Column` (or `@JoinColumn`, for an association) names another table. `pkJoinColumns` names the secondary table's key column; without it, the key column has the same name as the primary key (`id`). Use `@SecondaryTables({...})` for more than one.

### The SQL it runs

Hibernate treats a secondary table as **optional** by default (configurable per table with Hibernate's `@SecondaryRow(optional = false)`, available since 6.2). Loading uses a left outer join so customers without a profile row still load:

```sql
select c.id, c.email, cp.avatar_url, cp.bio
from customers c left join customer_profiles cp on c.id = cp.customer_id
where c.id = ?
```

On insert, Hibernate writes the primary row and then a secondary row — but for an optional table it skips the secondary insert when all its mapped columns are `null`:

```sql
insert into customers (email, id) values (?, ?)
insert into customer_profiles (avatar_url, bio, customer_id) values (?, ?, ?)  -- only if any non-null
```

On update, setting the last non-null secondary field back to `null` deletes the secondary row, and setting a field on a customer that had no secondary row inserts one. With `optional = false`, the join becomes an inner join and the secondary row is always written.

### Secondary table or one-to-one?

The same split can be mapped as two entities with a `@OneToOne` (see [[c8-one-to-one]]). The differences:

| | `@SecondaryTable` | `@OneToOne` with `@MapsId` |
|---|---|---|
| Java model | One class | Two classes |
| Loading | Always joined with the entity | Can be lazy, loaded separately |
| Profile has its own lifecycle | No | Yes |

The weak point of `@SecondaryTable` is that it **cannot be lazy**: every load of `Customer`, including a `findAll` of thousands of customers, joins `customer_profiles`. If the point of splitting was to avoid reading a large column on every query, a `@OneToOne` lazy association or a projection (see [[c8-projections]]) is the better tool.

## @Filter, @Where and Tenant Filters {#c8-filters-where}

Many applications need a condition on every query for an entity: hide soft-deleted rows, show only the current tenant's data, show only published articles. Writing `and deleted = false` in every JPQL query is error-prone; one forgotten query leaks data. Hibernate can add the condition for you, either **always** (a static restriction) or **when enabled on the session** (a filter).

### Static restrictions: `@SQLRestriction` (formerly `@Where`)

**`@SQLRestriction`** adds a fixed SQL fragment to every query that loads the entity or a collection of it. It replaced `@Where`, which Hibernate 6.3 deprecated; the behaviour is the same.

```java title="Article.java"
@Entity
@SQLRestriction("deleted = false")
@SQLDelete(sql = "update article set deleted = true where id = ?")
public class Article {
    @Id @GeneratedValue
    private Long id;
    private String title;
    private boolean deleted;
}
```

```sql
-- articleRepository.findAll()
select a.id, a.deleted, a.title from article a where (a.deleted = false)
-- em.remove(article), because of @SQLDelete
update article set deleted = true where id = ?
```

The fragment is **SQL, not JPQL**: it names columns (`deleted`), not fields, and is copied into the generated SQL. Placed on a collection field (`@OneToMany @SQLRestriction("active = true") List<Member> members`), it restricts only that collection. Together with `@SQLDelete`, it is the classic soft-delete pattern; Hibernate 6.4 added a dedicated `@SoftDelete` annotation that does both, covered in [[c8-soft-delete]].

A static restriction cannot be turned off for one query. An admin screen that must show deleted articles needs a native query, which bypasses the restriction. That rigidity is the reason to reach for a filter instead.

### Dynamic filters: `@FilterDef` and `@Filter`

A **filter** is a named, parameterised condition that is off by default and is switched on per `Session`. You define it with `@FilterDef` and attach it with `@Filter`:

```java title="Invoice.java"
@Entity
@FilterDef(name = "tenantFilter",
           parameters = @ParamDef(name = "tenantId", type = String.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class Invoice {
    @Id @GeneratedValue
    private Long id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    private BigDecimal total;
}
```

Nothing happens until code enables it on the current session:

```java title="TenantFilterAspect.java"
// Runs inside the request's transaction, before repository calls.
Session session = entityManager.unwrap(Session.class);
session.enableFilter("tenantFilter").setParameter("tenantId", currentTenant());

List<Invoice> mine = invoiceRepository.findAll();
```

```sql
select i.id, i.tenant_id, i.total from invoice i where i.tenant_id = ?
```

The filter stays enabled until the session closes or `session.disableFilter("tenantFilter")` is called. In Spring, the session is bound to the transaction (or to the request under Open Session in View), so applications enable the filter at the start of each transaction — commonly in an aspect, an interceptor, or a `@Transactional` service method's first line. The parameter type in `@ParamDef` is a Java class since Hibernate 6.

### Where filters and restrictions do not apply

Filters apply to HQL/JPQL and Criteria queries, to loading collections, and to entity queries generated by Spring Data. They do **not** apply to:

- **Loading by id** — `em.find(Invoice.class, 5L)`, `getReference`, and so `repository.findById(5L)` too. Another tenant's invoice can be loaded by guessing its id. Hibernate documents this explicitly: filters affect queries, not direct fetches.
- **Native SQL queries**, which Hibernate does not rewrite.

`@SQLRestriction` does apply to loading by id — a soft-deleted article is not found by `find` — but it also does not apply to native queries. For tenant isolation, the gap around `findById` is serious enough that a filter alone is not a sufficient security boundary.

### Tenant filters with `@TenantId`

Hibernate 6.0 added **`@TenantId`**, which handles discriminator-based multitenancy (all tenants in one schema, separated by a column) more completely than a hand-written filter:

```java title="Invoice.java"
@Entity
public class Invoice {
    @Id @GeneratedValue
    private Long id;

    @TenantId
    private String tenantId;   // set automatically on persist

    private BigDecimal total;
}
```

```java title="TenantResolver.java"
@Component
class TenantResolver implements CurrentTenantIdentifierResolver<String> {
    @Override public String resolveCurrentTenantIdentifier() {
        return TenantContext.current();     // e.g. from a request-scoped holder
    }
    @Override public boolean validateExistingCurrentSessions() { return true; }
}
```

With a `CurrentTenantIdentifierResolver` registered (Spring Boot picks one up through the `hibernate.tenant_identifier_resolver` property or a `HibernatePropertiesCustomizer`), Hibernate opens each session for the resolved tenant, fills the `@TenantId` field on insert, adds the tenant condition to queries, and checks it when loading by id: an entity belonging to another tenant is not returned. The generic type parameter on the resolver was added in Hibernate 6.

Other multitenancy designs — a schema or database per tenant, chosen through a `MultiTenantConnectionProvider` — isolate data at the connection level and do not need row filters at all. PostgreSQL row-level security is a database-side alternative that also protects native queries. The trade-offs between them belong to system design; at the mapping level, the rule is: a filter is convenience, not security.

| Tool | Toggle per session | Parameters | Applies to `find` by id |
|---|---|---|---|
| `@SQLRestriction` / `@Where` | No | No | Yes |
| `@Filter` | Yes | Yes | No |
| `@TenantId` | Driven by tenant resolver | Tenant id | Yes |

## Worked example: the same query under three strategies

Suppose `payments` holds 1,000,000 rows: 700,000 card payments and 300,000 bank transfers. You run `select p from Payment p where p.createdAt >= :since` for the last day, which matches about 3,000 rows, with an index on `created_at`.

- **`SINGLE_TABLE`**: one index range scan on `payments(created_at)`, 3,000 rows read, each row already has every column. One statement, one index.
- **`JOINED`**: index range scan on `payments(created_at)` for 3,000 rows, then for each, a primary-key probe into `card_payments` and one into `bank_transfers` (a nested loop or hash join). About 6,000 extra index lookups. Still fast at this size; ten subclasses would mean ten probes per row.
- **`TABLE_PER_CLASS`**: `created_at` lives in both concrete tables, so each needs its own index. PostgreSQL runs a range scan on each and appends the results. Fine for this filter; an `order by created_at limit 20` across both would need a merge of the two sorted streams.

Now run the concrete query `select c from CardPayment c where c.cardLast4 = '4242'`:

- `SINGLE_TABLE`: scan `payments` with `kind = 'CARD' and card_last4 = '4242'` — index `(card_last4)` works, but the table is shared with bank rows.
- `JOINED`: index on `card_payments(card_last4)`, then a join to `payments` for the inherited fields.
- `TABLE_PER_CLASS`: index on `card_payments(card_last4)`, done.

The pattern: `SINGLE_TABLE` is best when queries mix types; `TABLE_PER_CLASS` is best when they never do; `JOINED` trades some query cost for a clean, constrained schema.

## In real systems

Most production hierarchies are `SINGLE_TABLE` with an explicit discriminator column, a handful of subclasses, and `CHECK` constraints in Flyway migrations (see [[c8-flyway-liquibase]]). `JOINED` appears where subclass data is large or shared with other systems that rely on foreign keys. `TABLE_PER_CLASS` is rare.

`@MappedSuperclass` is nearly universal for ids, versions and audit columns. `@SecondaryTable` is mostly found when mapping legacy schemas. Soft deletes use `@SQLRestriction` plus `@SQLDelete`, or `@SoftDelete` on Hibernate 6.4+. Multi-tenant SaaS applications on a shared schema use `@TenantId` or a filter enabled per transaction, backed by an index whose first column is `tenant_id`, and often by PostgreSQL row-level security as a second line of defence.

## Trade-offs and alternatives

Entity inheritance couples the schema to the class hierarchy. Adding a subclass is easy; moving a field between levels or changing strategy later requires a data migration. Many teams prefer **composition**: a single `Payment` entity with an enum `method` and an embeddable or JSON column (`jsonb` in PostgreSQL) for method-specific details. That keeps one table and no polymorphic joins, at the cost of weaker typing in Java and in the database.

Static restrictions and filters keep queries short, but they hide conditions from anyone reading a repository method. A developer debugging "why is this row missing" may not think to look at the entity's annotations. Document them, and log SQL when investigating.

## Common mistakes

- **Using `@MappedSuperclass` and then trying to query the superclass.** It is not an entity. Switch to `@Entity` with an `@Inheritance` strategy if you need polymorphic queries or associations.
- **Declaring `nullable = false` on a `SINGLE_TABLE` subclass field.** Inserting another subclass fails, or the constraint is silently not generated. Enforce it with validation or a `CHECK` constraint.
- **Relying on default discriminator values.** They are entity names; renaming a class changes what Hibernate expects to find in existing rows. Set `@DiscriminatorValue` explicitly.
- **`IDENTITY` ids with `TABLE_PER_CLASS`.** Hibernate refuses to start. Use a sequence or UUIDs.
- **`instanceof` on a lazy polymorphic association.** The proxy is a `Payment` subclass, not a `CardPayment`. Unproxy it or use polymorphic methods.
- **Treating a `@Filter` as a security boundary.** `findById` and native queries ignore it. Use `@TenantId`, connection-level isolation or row-level security.
- **Writing JPQL in `@SQLRestriction`.** The fragment is SQL and must use column names.

## Interview perspective

**"Compare the three JPA inheritance strategies."** A good answer names the tables each creates, then the SQL for a polymorphic query: none, outer joins, `UNION ALL`. Then the costs: nullable columns for `SINGLE_TABLE`, join fan-out for `JOINED`, no shared identity sequence with `IDENTITY` and no foreign keys for polymorphic associations with `TABLE_PER_CLASS`.

**"`@MappedSuperclass` versus `@Inheritance`?"** Shared mapping versus a queryable abstraction. Follow-up: can an association target a mapped superclass? No.

**"How would you implement soft delete and multitenancy with Hibernate?"** Soft delete: `@SQLRestriction` plus `@SQLDelete`, or `@SoftDelete`. Multitenancy: `@TenantId` with a tenant resolver, or a filter; mention that filters do not apply to `find` by id and native SQL, so they are not enough for isolation on their own.

## Practice

1. Map the `Payment` hierarchy with each strategy in turn, run `select p from Payment p` with SQL logging on, and compare the statements with those in this lesson.
2. Add a `WalletPayment` subclass under `JOINED` and count how the polymorphic query changes.
3. Write the `CHECK` constraints needed to make `SINGLE_TABLE` enforce "card payments have `card_last4`; bank transfers have `iban`".
4. Map `customers`/`customer_profiles` with `@SecondaryTable`, then with a lazy `@OneToOne`, and compare the SQL for `findAll`.
5. Enable a tenant filter and show that `findById` still returns another tenant's row; then switch to `@TenantId` and repeat.

```quiz
Q: Which strategy makes `select p from Payment p` produce a `UNION ALL` of several tables?
- [ ] `SINGLE_TABLE`
- [ ] `JOINED`
- [x] `TABLE_PER_CLASS`
> Each concrete class has a complete table of its own, so a polymorphic query must combine them. `JOINED` uses outer joins on a shared primary key instead, and `SINGLE_TABLE` reads one table with no joins.
```

```quiz
Q: Why does Hibernate reject `GenerationType.IDENTITY` for a `TABLE_PER_CLASS` hierarchy?
- [ ] Identity columns are not supported on PostgreSQL
- [x] Each table would generate its own ids, so two subclasses could share an id that must be unique across the hierarchy
- [ ] `TABLE_PER_CLASS` requires composite keys
> A `Payment` is identified by its id alone, so ids must be unique across all concrete tables. Independent identity columns would both hand out 1, 2, 3... A shared sequence or UUIDs avoid the clash.
```

```quiz
Q: A `@Filter` restricting `tenant_id` is enabled. What does `invoiceRepository.findById(5L)` do for an invoice of another tenant?
- [x] Returns it, because filters do not apply to loading by id
- [ ] Returns empty, because the filter adds a condition to the select
- [ ] Throws an exception
> Hibernate filters apply to queries and collection loads, not to direct fetches by id such as `find`, which `findById` uses. That gap is why a filter alone is not a security boundary; `@TenantId` checks the tenant on id loads too.
```

```quiz
Q: What is the main limitation of `@SecondaryTable` compared with a lazy `@OneToOne`?
- [ ] It cannot share the primary key
- [ ] It requires two entity classes
- [x] The secondary table is always joined when the entity is loaded
> The secondary table's columns are fields of the same entity, so Hibernate joins it on every load, including large `findAll` queries. A lazy `@OneToOne` can defer loading the second table until it is used.
```

## Quick revision {#quick-revision}

- `@MappedSuperclass`: shares fields/mappings/callbacks; no table; not queryable; no associations to it. Use for id, version, audit columns. Override with `@AttributeOverride`/`@AssociationOverride`.
- `@Inheritance` on the root; default `SINGLE_TABLE`.
- `SINGLE_TABLE`: one table + discriminator (default column `DTYPE`, default value = entity name). No joins; subclass columns nullable; enforce with `CHECK`. Usually fastest.
- `JOINED`: table per class; subclass PK = FK to root. Insert one row per level; concrete query inner-joins parents; polymorphic query left-joins all subclasses with a `CASE`. Normalised, `NOT NULL` works; cost grows with hierarchy size.
- `TABLE_PER_CLASS`: table per concrete class with all columns; polymorphic query = `UNION ALL`. No `IDENTITY`; no foreign key for polymorphic associations. Optional in JPA spec.
- Lazy polymorphic proxies fail `instanceof` on subclasses.
- `@SecondaryTable`: one entity, several tables sharing PK; fields routed with `@Column(table = ...)`. Hibernate default optional: left join, skips insert when all null; never lazy.
- `@SQLRestriction` (replaces `@Where`, deprecated in 6.3): fixed SQL fragment on every load, including by id; pair with `@SQLDelete` for soft delete, or use `@SoftDelete` (6.4+).
- `@FilterDef` + `@Filter`: named, parameterised, off by default; `session.enableFilter(name).setParameter(...)` per session. Not applied to `find` by id or native SQL.
- `@TenantId` (6.0+) + `CurrentTenantIdentifierResolver`: sets tenant on insert, filters queries, checks id loads.

## Key takeaways {#key-takeaways}

- Use entity inheritance only when you query or reference the base class; otherwise a `@MappedSuperclass` shares fields with no runtime cost.
- `SINGLE_TABLE` avoids joins at the price of nullable columns, `JOINED` keeps a clean schema at the price of joins, and `TABLE_PER_CLASS` is fast only for concrete queries.
- Always look at the SQL a mapping generates, especially for polymorphic queries and associations.
- `@SecondaryTable` splits storage, not the model, and is always joined.
- Static restrictions and session filters remove repeated `WHERE` clauses, but they do not cover every access path, so do not rely on them alone for tenant isolation.
