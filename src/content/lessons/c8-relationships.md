---
summary: JPA relationship mappings turn foreign keys and join tables into object references and collections. You will learn the four association types, which side of an association owns the foreign key, how cascades and orphanRemoval tie child lifecycles to a parent, and how to keep bidirectional associations consistent in memory.
difficulty: intermediate
minutes: 65
objectives:
  - Map @ManyToOne, @OneToMany, @OneToOne and @ManyToMany associations and predict the tables and columns they need
  - Identify the owning side of an association and explain why only it controls the foreign key
  - Choose cascade types and orphanRemoval within an aggregate and explain the danger of cascading to shared entities
  - Implement helper methods that keep both sides of a bidirectional association in sync
  - Debug common relationship bugs such as null foreign keys, unexpected deletes and eager loading
---

## Introduction

In a relational database, rows refer to each other through **foreign keys**: an `order_item` row stores `order_id`, the primary key of the order it belongs to. In Java, objects refer to each other through references and collections: an `OrderItem` holds an `Order`, and an `Order` holds a `List<OrderItem>`. JPA relationship mappings connect the two worlds. You annotate a field with `@ManyToOne`, `@OneToMany`, `@OneToOne` or `@ManyToMany`, and Hibernate reads and writes the foreign-key columns and join tables for you.

That convenience comes with rules that are not obvious from the Java code. A reference in Java can be set on either object, but a foreign key lives in exactly one table, so JPA needs to know which field is the source of truth. A collection in Java can be cleared in one line, but deciding whether that should delete rows is a business decision. And loading one entity can pull in a whole graph of related rows unless you control fetching. Most JPA bugs in real projects — null foreign keys, deleted customers, endless `SELECT` storms — come from relationships.

This lesson teaches the four association types, then the three ideas that govern all of them: **ownership** (`mappedBy`), **cascading** (and `orphanRemoval`), and **in-memory synchronization** of bidirectional associations. Examples use Jakarta Persistence 3.1 with Hibernate 6.x in Spring Boot 3, on PostgreSQL 16. JPA snippets are fragments of entity classes; the plain-Java program near the end is complete and runnable.

## Before you start

- **Entities and ids** — how a class becomes a table and how primary keys are generated. See [[c8-entities]] and [[c8-identifiers]].
- **Foreign keys and joins in SQL** — what `order_id REFERENCES orders(id)` means and how a join reads related rows.
- **Persistence context** — Hibernate tracks managed entities and writes changes at flush. See [[c8-persistence-context]] and [[c8-entity-lifecycle]].
- **Lazy loading** — associations can be loaded on first access instead of up front. It is covered fully in [[c8-lazy-loading]]; here you need only the idea.

## The intuition

Picture a filing cabinet of orders and a separate box of order-item cards. Each item card has a line "belongs to order #1042". The order folder may also have a cover list of its items, but that list is a convenience copy: if you want to know where an item belongs, the card's own line is what counts. If the cover list says an item is there but the card says "order: blank", the cabinet clerk (the database) believes the card.

That is the whole idea of the **owning side**. In a JPA association the side that maps the foreign-key column is the card; the other side's collection is the cover list. Hibernate writes the foreign key only from the owning side. The rest of this lesson builds on that picture.

## @ManyToOne {#c8-many-to-one}

`@ManyToOne` maps a reference from a "child" entity to one "parent" entity, where many children can point to the same parent. Many order items belong to one order; many comments belong to one post; many employees work in one department. In the database it is the simplest association there is: a foreign-key column in the child's table.

```java title="OrderItem.java (fragment)"
@Entity
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private PurchaseOrder order;

    private String sku;
    private int quantity;
}
```

```sql title="Table it maps to"
CREATE TABLE order_item (
    id       bigint PRIMARY KEY,
    order_id bigint NOT NULL REFERENCES purchase_order(id),
    sku      text   NOT NULL,
    quantity int    NOT NULL
);
```

(The parent is called `PurchaseOrder` because `ORDER` is a reserved word in SQL.)

Each part of the annotation has a reason:

- `@JoinColumn(name = "order_id")` names the foreign-key column. Without it, Hibernate derives the name from the field and the target's id (`order_id` here, so it happens to match). Naming it explicitly keeps the mapping readable and stable.
- `optional = false` and `nullable = false` say an item must have an order. `optional` tells Hibernate it can rely on that (for example, using an inner join); `nullable` affects generated schema. The database constraint should still be in your migration.
- `fetch = FetchType.LAZY` is the important one. **The JPA default for `@ManyToOne` and `@OneToOne` is `EAGER`.** With the default, loading 100 items also loads their orders — via a join, or worse, via 100 extra queries when items come from a JPQL query ([[c8-nplus1]]). With `LAZY`, Hibernate puts a **proxy** in the field: an object of a generated subclass that holds only the id and loads the row on first method call ([[c8-lazy-proxies]]). Make every `@ManyToOne` lazy and fetch the parent explicitly in queries that need it ([[c8-fetch-joins]]).

A lazy proxy has a useful side effect. `item.getOrder().getId()` usually returns the id without a query, because the proxy already knows it. And `em.getReference(PurchaseOrder.class, 42L)` returns a proxy without touching the database, which lets you set a foreign key when you only have the parent's id:

```java title="Fragment inside a transaction"
OrderItem item = new OrderItem();
item.setOrder(em.getReference(PurchaseOrder.class, orderId)); // no SELECT
item.setSku("PEN-01");
em.persist(item);   // INSERT ... order_id = orderId at flush
```

A **unidirectional** `@ManyToOne` (only the child knows its parent) is often all you need. The order does not need a collection of items to find them: a repository query `findByOrderId(id)` does that. Add the reverse side only when the domain really navigates from parent to children.

## @OneToMany {#c8-one-to-many}

`@OneToMany` maps a collection on the parent side: one order has many items. It describes the same foreign key as `@ManyToOne`, seen from the other end. How it is mapped decides how efficient it is.

### Bidirectional: the recommended form

```java title="PurchaseOrder.java (fragment)"
@Entity
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();
}
```

`mappedBy = "order"` says: "this collection is the inverse of the `order` field in `OrderItem`; that field owns the foreign key." No new column is created and Hibernate never writes `order_id` because of this collection. The collection is **lazy by default** (`@OneToMany` and `@ManyToMany` default to `LAZY`), so loading an order does not load its items until the collection is touched. Initialize the field to an empty collection, so new objects never have a `null` list.

### Unidirectional: two traps

If you write `@OneToMany` with no `mappedBy` and no `@JoinColumn`, JPA maps it with a **join table** (`purchase_order_items(purchase_order_id, items_id)`), even though a plain foreign key would do. That is an extra table and an extra insert per item.

Adding `@JoinColumn(name = "order_id")` to a unidirectional `@OneToMany` puts the foreign key in the child table, but the child entity does not know about it. Hibernate typically inserts the child first, then issues a separate `UPDATE order_item SET order_id = ?` per child, and the column must be nullable for the first insert unless you add `nullable = false` to the join column. The bidirectional form with `mappedBy` writes the foreign key in the child's own `INSERT`.

### List, Set and ordering

- `List` without an index column is a **bag** in Hibernate terms (unordered, duplicates allowed). It is efficient for adding, but you cannot fetch-join two bags in one query ([[c8-multiple-bag-fetch]]).
- `Set` avoids that limit but requires stable `equals`/`hashCode` on the child entity ([[c8-equals-hashcode]]).
- `@OrderBy("position ASC")` sorts on load with an `ORDER BY`. `@OrderColumn` stores the list index in a column and keeps it up to date, which costs extra updates when items move; prefer an explicit ordering field you control.

> [!WARNING] Large collections
> A `@OneToMany` loads *all* children when initialized. Mapping `Customer.orders` where a customer can have 50,000 orders makes every access to that collection expensive. For unbounded children, keep only the `@ManyToOne` side and page with a repository query ([[c8-pagination-sorting]]).

## @OneToOne {#c8-one-to-one}

`@OneToOne` links one entity to at most one other: a user and their profile, an order and its shipment. In the database there are two ways to represent it, and the choice affects loading.

### Foreign key with a unique constraint

```java title="UserProfile.java (fragment)"
@Entity
public class UserProfile {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private AppUser user;

    private String bio;
}
```

`user_profile.user_id` is a foreign key with a unique constraint; the `unique` is what makes the relationship one-to-one rather than many-to-one. The side with `@JoinColumn` owns it. If `AppUser` also has `@OneToOne(mappedBy = "user") private UserProfile profile;`, that inverse field has a loading problem: when Hibernate loads a user, it cannot know whether a profile exists without querying `user_profile`, because nothing in the `app_user` row says so. It must decide between putting a proxy or `null` in the field, so it queries eagerly even when the field says `LAZY`. Bytecode enhancement can change that, but the simpler fix is to avoid the inverse side and look up the profile by user id when needed.

### Shared primary key with @MapsId

```java title="UserProfile.java with a shared key (fragment)"
@Entity
public class UserProfile {
    @Id
    private Long id;                 // same value as the user's id

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId                          // id is copied from user.id
    @JoinColumn(name = "id")
    private AppUser user;
}
```

Here `user_profile.id` is both the primary key and the foreign key to `app_user.id`. There is no extra column or index, and given a user id you already know the profile id, so `em.find(UserProfile.class, userId)` works directly. This is the usual recommendation for true one-to-one data that is split into a second table.

Before mapping a one-to-one, ask whether it should be a separate table at all. If the data is always read with the parent and has no independent lifecycle, an `@Embeddable` ([[c8-embeddables]]) or extra columns are simpler. Separate tables earn their place when the second part is large, optional, rarely read, or owned by a different module ([[c8-secondary-table]] covers one more option).

## @ManyToMany and Join Tables {#c8-many-to-many}

A many-to-many association lets each side relate to many of the other: students take many courses, and each course has many students. Relational databases cannot store that in one foreign key, so it needs a **join table** (also called a link or association table) with one row per pair.

```java title="Student.java (fragment)"
@Entity
public class Student {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @ManyToMany
    @JoinTable(name = "student_course",
        joinColumns = @JoinColumn(name = "student_id"),
        inverseJoinColumns = @JoinColumn(name = "course_id"))
    private Set<Course> courses = new HashSet<>();
}

@Entity
public class Course {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @ManyToMany(mappedBy = "courses")
    private Set<Student> students = new HashSet<>();
}
```

```sql title="Join table"
CREATE TABLE student_course (
    student_id bigint NOT NULL REFERENCES student(id),
    course_id  bigint NOT NULL REFERENCES course(id),
    PRIMARY KEY (student_id, course_id)
);
```

`Student.courses` owns the association (it has `@JoinTable`); `Course.students` is the inverse (`mappedBy`). Adding a course to `student.getCourses()` inserts a row into `student_course` at flush; adding a student only to `course.getStudents()` writes nothing.

**Use `Set`, not `List`.** With a `List` (a bag), Hibernate cannot identify which join-table row corresponds to a removed element, so removing one course typically deletes *all* of the student's join rows and reinserts the remaining ones. With a `Set`, it deletes the single row.

**Do not cascade `REMOVE` on many-to-many.** Removing a student with `cascade = CascadeType.ALL` on `courses` would delete the courses themselves, which other students still take. The join rows are removed automatically when you delete the owning entity; that is all you want.

### When the link has data, make it an entity

The moment the relationship needs its own attributes — enrollment date, grade, role in a project — a pure `@ManyToMany` cannot hold them. Replace it with a link entity and two `@ManyToOne` associations:

```java title="Enrollment.java (fragment)"
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "course_id"}))
public class Enrollment {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id")
    private Course course;

    private Instant enrolledAt;
    private String grade;
}
```

This shape also gives you queries on the link (`all enrollments this term`), explicit control of its lifecycle, and the freedom to add columns later without remapping. Many teams start with it even when there are no extra columns yet. A composite-key version with `@EmbeddedId` and `@MapsId` is shown in [[c8-composite-ids]].

## Owning Side, mappedBy & Foreign Keys {#c8-owning-side-mappedby}

Every bidirectional association has two Java fields describing one database link. The **owning side** is the field whose mapping contains the physical link (`@JoinColumn` or `@JoinTable`). The **inverse side** is marked with `mappedBy`, naming the owning field on the other entity. **Hibernate synchronizes the database from the owning side only.** Changes to the inverse side alone are ignored at flush.

Which side owns is not a free choice for every type:

| Association | Owning side | Inverse side |
|---|---|---|
| `@ManyToOne` / `@OneToMany` | Always the `@ManyToOne` (the "many" side, whose table holds the FK) | `@OneToMany(mappedBy = ...)` |
| `@OneToOne` | The side with `@JoinColumn` (whose table holds the FK) | `@OneToOne(mappedBy = ...)` |
| `@ManyToMany` | The side with `@JoinTable` (your choice) | `@ManyToMany(mappedBy = ...)` |

`@ManyToOne` has no `mappedBy` attribute at all; it is always the owner. That follows from the database: the foreign key lives in the child table, and the child row is the one being written.

### Why there must be exactly one owner

If both sides of an order–items association mapped `order_id` (for instance, `@OneToMany` with `@JoinColumn` *and* `@ManyToOne` with `@JoinColumn` on the same column), Hibernate would have two sources for the same column. If they disagreed in memory, which should win? It would also issue redundant updates. `mappedBy` removes the ambiguity: one field writes, the other reflects.

### Seeing it in SQL

Given a managed `order` and a new item:

```java title="Fragment inside a transaction"
OrderItem item = new OrderItem("PEN-01", 2);
order.getItems().add(item);     // inverse side only
em.persist(item);
// flush: INSERT INTO order_item (id, order_id, sku, quantity) VALUES (?, NULL, ...)
```

The item's `order` field is `null`, so `order_id` is written as `NULL` — or the insert fails with a not-null violation if the column is constrained. The collection add made no difference. Setting `item.setOrder(order)` alone *would* write the correct foreign key, even without touching the collection; the collection would just be stale in memory until reloaded. That asymmetry is why the [[c8-bidirectional-sync|synchronization helpers]] below exist.

### mappedBy is a field name

`mappedBy` names the Java attribute on the other entity (`"order"`), not the column (`"order_id"`). A typo fails at startup with an error that the mapped-by property cannot be found, which is the good kind of failure.

> [!INTERVIEW] What does mappedBy mean?
> It marks the inverse side and names the owning attribute on the other entity. The owner controls the foreign key or join table; the inverse side is for navigation only. For one-to-many/many-to-one, the many side always owns.

## Cascade Types {#c8-cascade-types}

A **cascade** propagates an entity-manager operation from one entity to the entities it references. Without cascades, every entity must be persisted, merged and removed by its own call. With `cascade = CascadeType.PERSIST` on `PurchaseOrder.items`, persisting the order also persists every item in the collection.

| Type | Propagates | Typical use |
|---|---|---|
| `PERSIST` | `persist` | Save a new parent with new children in one call |
| `MERGE` | `merge` | Reattach a detached graph, such as a parent with edited children |
| `REMOVE` | `remove` | Delete children when the parent is deleted |
| `REFRESH` | `refresh` | Reload children from the database with the parent |
| `DETACH` | `detach` | Evict children from the persistence context with the parent |
| `ALL` | All of the above | Children fully owned by the parent |

Cascades follow the Java association, not the foreign key. They can be declared on either side, including the inverse side, which is where they usually go: `PurchaseOrder.items` cascades to items even though `OrderItem.order` owns the foreign key. Cascade and ownership are independent ideas.

```java title="Fragment inside a transaction"
PurchaseOrder order = new PurchaseOrder();
order.addItem(new OrderItem("PEN-01", 2));
order.addItem(new OrderItem("BOOK-7", 1));
em.persist(order);      // cascades: 3 entities persisted, 3 INSERTs at flush
```

### The aggregate rule

Cascades belong inside an **aggregate**: a parent and the children that exist only as part of it ([[c8-aggregate-boundaries]]). Order and order items form an aggregate: an item without its order is meaningless. A customer and their orders do not: orders have their own lifecycle, invoices and audit requirements.

The dangerous mistake is cascading toward a shared entity. `@ManyToOne(cascade = CascadeType.ALL) private Customer customer;` on `PurchaseOrder` means removing one order removes the customer — and the database will either refuse (other orders still reference it) or, with database-level `ON DELETE CASCADE`, delete every other order too. Never cascade `REMOVE` (or `ALL`) on `@ManyToOne` or `@ManyToMany`.

`PERSIST` toward a shared entity is less destructive but still surprising: persisting an order with a *new* `Customer` object would insert a customer. Usually you want to fail instead (Hibernate throws a `TransientObjectException`-style error when a reference points to an unsaved entity without cascade, see [[c8-transient-object-exception]]), because it means some code built a customer it should have looked up.

### Cascade REMOVE and performance

JPA's `REMOVE` cascade loads each child and deletes it one by one, so removing an order with 5,000 items issues 5,000 `DELETE`s (batched if batching is on) after loading them all. For large child sets, a bulk JPQL `delete` or a database `ON DELETE CASCADE` foreign key is far cheaper, at the cost of bypassing the persistence context ([[c8-bulk-update-bypass]]).

## orphanRemoval {#c8-orphan-removal}

An **orphan** is a child that has been removed from its parent's collection (or whose one-to-one reference has been cleared). `orphanRemoval = true` tells Hibernate to delete such children from the database at flush. It is available only on `@OneToMany` and `@OneToOne`.

```java title="Fragment inside a transaction"
PurchaseOrder order = em.find(PurchaseOrder.class, id);
OrderItem first = order.getItems().get(0);
order.removeItem(first);   // removes from list and clears first.order
// flush with orphanRemoval = true:  DELETE FROM order_item WHERE id = ?
// flush without it:                 UPDATE order_item SET order_id = NULL (if allowed)
```

Without `orphanRemoval`, removing the child from the collection does nothing on the inverse side; clearing `first.order` (the owning side) writes `order_id = NULL`, which fails if the column is `NOT NULL`. With `orphanRemoval`, Hibernate treats "no longer in the collection" as "should no longer exist".

### orphanRemoval vs cascade REMOVE

They overlap but answer different questions:

| Event | `CascadeType.REMOVE` | `orphanRemoval = true` |
|---|---|---|
| Parent is removed | Children deleted | Children deleted (orphan removal implies it) |
| Child removed from collection | Nothing | Child deleted |
| Collection replaced or cleared | Nothing | All former children deleted |

`orphanRemoval` therefore implies the removal cascade for the parent-deleted case. The common aggregate mapping is `cascade = CascadeType.ALL, orphanRemoval = true`.

### Traps

- **Replacing the collection.** `order.setItems(new ArrayList<>(newItems))` swaps Hibernate's tracked collection for a plain list. Hibernate 6 throws an error like "A collection with cascade=all-delete-orphan was no longer referenced by the owning entity instance". Mutate the existing collection (`items.clear(); items.addAll(...)`) instead.
- **Moving a child.** Removing an item from order A and adding it to order B in one transaction: orphan removal schedules a delete, and the result depends on provider details. Treat children under `orphanRemoval` as never moving; create a new child in the new parent.
- **Shared children.** If something else can still reference the child, `orphanRemoval` is wrong by definition: it deletes rows other parts of the system rely on.

## Bidirectional Association Synchronization {#c8-bidirectional-sync}

A bidirectional association is stored twice in memory — the child's reference and the parent's collection — but once in the database. Hibernate writes from the owning side and does **not** update the other side for you. If your code updates only one side, the in-memory object graph disagrees with what will be written, and the rest of the transaction sees wrong data. The fix is to update both sides in one place, conventionally helper methods on the parent.

The following program shows the effect with plain Java classes standing in for the entities (the owning field is the one that would become `order_id`):

```java title="SyncDemo.java"
import java.util.ArrayList;
import java.util.List;

public class SyncDemo {
    static class Order {
        final String name;
        final List<Item> items = new ArrayList<>();
        Order(String name) { this.name = name; }

        void addItem(Item item) {      // keeps both sides consistent in one place
            items.add(item);
            item.order = this;
        }
        void removeItem(Item item) {
            items.remove(item);
            item.order = null;
        }
    }

    static class Item {
        final String sku;
        Order order;                   // owning side: this field becomes order_id
        Item(String sku) { this.sku = sku; }
        String fk() { return order == null ? "NULL" : order.name; }
    }

    public static void main(String[] args) {
        Order o = new Order("order-1");

        Item careless = new Item("BOOK");
        o.items.add(careless);         // only the inverse side updated
        System.out.println("careless: items=" + o.items.size()
                + ", order_id would be " + careless.fk());

        Item synced = new Item("PEN");
        o.addItem(synced);
        System.out.println("helper:   items=" + o.items.size()
                + ", order_id would be " + synced.fk());

        o.removeItem(synced);
        System.out.println("removed:  items=" + o.items.size()
                + ", order_id would be " + synced.fk());
    }
}
```

```output
careless: items=1, order_id would be NULL
helper:   items=2, order_id would be order-1
removed:  items=1, order_id would be NULL
```

The careless add leaves the item in the collection while its foreign key would be written as `NULL`: the exact bug from the owning-side section. The helper sets both fields, so memory and database agree. `removeItem` clears both too, which is what lets `orphanRemoval` see the orphan and keeps the item from pointing at an order that no longer lists it.

### The entity version

```java title="PurchaseOrder.java helpers (fragment)"
@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
private List<OrderItem> items = new ArrayList<>();

public void addItem(OrderItem item) {
    items.add(item);
    item.setOrder(this);
}

public void removeItem(OrderItem item) {
    items.remove(item);
    item.setOrder(null);
}

public List<OrderItem> getItems() {
    return Collections.unmodifiableList(items);   // force callers through helpers
}
```

Returning an unmodifiable view stops other code from calling `getItems().add(...)` and bypassing the helper. Keep `setOrder` package-private or document it as internal, for the same reason. For `@ManyToMany`, the helpers update both sets: `student.addCourse(c)` adds `c` to `courses` and `this` to `c.getStudents()`.

### Why it matters even though the database is right

If only the owning side is set, the database will be correct after flush, so it is tempting to skip the other side. But within the same transaction, code that reads `order.getItems()` (to compute a total, validate a maximum, or serialize a response) sees a stale list. Cascades are driven by the collection, so an item added only via `item.setOrder(order)` is not persisted by `cascade = PERSIST` on the order. And tests that build object graphs in memory without a database pass or fail based on what was set. Synchronizing both sides removes all of these differences.

### equals and hashCode

`items.remove(item)` uses `equals`. For entities in `Set`s, or when removing an object loaded in a different persistence context, `equals`/`hashCode` must be stable across the entity's lifecycle — not based on a generated id that changes from `null` to a value at persist. See [[c8-equals-hashcode]].

## How it works internally

At startup Hibernate builds a **collection persister** for each collection and an association type for each reference. Inverse collections (`mappedBy`) are flagged so their persister never writes the foreign key.

When an entity is loaded, its collections are replaced with Hibernate wrappers (`PersistentBag` for `List`, `PersistentSet` for `Set`). A lazy wrapper holds only the owner's id until first access, then runs `select * from order_item where order_id = ?`. The wrapper records the collection's state at load time so dirty checking at flush can find added and removed elements ([[c8-dirty-checking]]).

At flush Hibernate walks managed entities. Cascades are applied first: `PERSIST` on a parent visits each element of its collection. Then it computes actions: entity inserts and updates (which write owning-side foreign keys), collection actions for owning collections (join-table rows for `@ManyToMany`), and orphan deletes. Actions run in an order that respects foreign keys — inserts of parents before children, deletes of children before parents — so constraints are not violated mid-flush.

```mermaid title="Flush of a new order with two items"
flowchart LR
    A["persist(order)"] --> B["cascade PERSIST to items"]
    B --> C["assign ids from sequence"]
    C --> D["flush at commit"]
    D --> E["INSERT purchase_order"]
    E --> F["INSERT order_item x2 with order_id from item.order"]
```

## In real systems

Most well-structured Spring Boot codebases follow a few habits. Every `@ManyToOne` and `@OneToOne` is explicitly `LAZY`. Bidirectional `@OneToMany` is used only inside aggregates (order–items, invoice–lines), with `cascade = ALL`, `orphanRemoval = true` and helper methods; across aggregates, references are unidirectional `@ManyToOne` or even plain id fields (`Long customerId`), which keeps aggregates small and avoids accidental cascades. `@ManyToMany` is rare; link entities are preferred because requirements eventually add columns. Use-case queries decide what to load with fetch joins or entity graphs ([[c8-entity-graph]]), and tests assert the query count to catch N+1 regressions ([[c8-nplus1-tests]]).

Foreign keys and their indexes come from migrations, not from Hibernate's schema generation. PostgreSQL does not index foreign-key columns automatically, so `order_item.order_id` needs an explicit index, or every collection load and every parent delete scans the child table.

## Trade-offs and alternatives

**Benefits.** Associations let domain code navigate (`order.getItems()`), let JPQL join by attribute name instead of column, and let cascades save a whole aggregate in one call.

**Costs.** Each association is a potential lazy-loading exception outside a transaction ([[c8-lazy-initialization-exception]]), a potential N+1, and something to keep synchronized. Bidirectional mappings double that surface.

**Alternatives.** Keep only the `@ManyToOne` side and query children by repository; reference other aggregates by id instead of entity; load read models with DTO projections ([[c8-projections]]) that do not involve associations at all.

| Use | Avoid |
|---|---|
| Lazy `@ManyToOne` from child to parent | `EAGER` defaults on `@ManyToOne`/`@OneToOne` |
| Bidirectional `@OneToMany` + cascade + orphanRemoval inside an aggregate | `cascade = ALL` toward shared entities |
| Link entity for many-to-many with data | `@ManyToMany` with `List` |
| `@MapsId` for one-to-one | Inverse `@OneToOne` expected to be lazy |

## Common mistakes

- **Adding only to the collection.** The foreign key is written as `NULL`. Set the owning side, ideally through a helper that sets both.
- **Leaving `@ManyToOne` eager.** Every load of the child pulls the parent, often as N extra queries. Add `fetch = FetchType.LAZY`.
- **`cascade = ALL` on `@ManyToOne`.** Deleting a child tries to delete the shared parent. Cascade only from parent to owned children.
- **`orphanRemoval` with shared children.** Removing from one collection deletes a row others need. Use it only for children owned by exactly one parent.
- **Replacing a cascaded collection with a new list.** Hibernate loses track and throws. Mutate the existing collection.
- **`@ManyToMany` with `List`.** Removing one link deletes and reinserts all of them. Use `Set`.
- **Unidirectional `@OneToMany` without `mappedBy`.** Creates an unexpected join table or extra `UPDATE`s. Add the `@ManyToOne` side and use `mappedBy`.
- **`toString`/JSON that follows both sides.** `order.toString()` prints items, whose `toString` prints the order, until stack overflow — or it triggers lazy loading. Exclude associations ([[c8-to-string-lazy-trap]], [[c8-entity-serialization]]).

## Interview perspective

**"What is the difference between @OneToMany and @ManyToOne?"** They describe the same foreign key from opposite ends. `@ManyToOne` is on the child, maps the column and owns the relationship; `@OneToMany(mappedBy)` is the parent's collection view.

**"Explain mappedBy and the owning side."** Show that only the owner is written, give the null-foreign-key example, and state that the many side always owns.

**"When would you use orphanRemoval rather than cascade REMOVE?"** When removing a child from the parent's collection should delete it; cascade REMOVE only acts when the parent itself is removed.

**"Why might you avoid @ManyToMany?"** Bag rewrite behaviour with lists, no place for link attributes, and cascade dangers; a link entity is more flexible.

Follow-ups usually go to fetching: why `@ManyToOne` should be lazy, how you would load an order with items in one query (fetch join), and why `EAGER` does not fix N+1 ([[c8-eager-loading]]). Strong candidates mention helper methods and aggregate boundaries without being asked.

```quiz
Q: In a bidirectional order–items mapping, code calls `order.getItems().add(item)` and persists the item, but never calls `item.setOrder(order)`. What is written for `order_item.order_id`?
- [ ] The order's id, because Hibernate syncs both sides automatically
- [x] NULL (or a not-null violation), because only the owning `@ManyToOne` side is written
- [ ] The order's id, but only if cascade PERSIST is set on the collection
> The `@OneToMany(mappedBy = "order")` collection is the inverse side, so Hibernate ignores it when writing the foreign key. The value comes from `item.order`, which is null. Cascade decides which entities get persisted, not which side controls the column.
```

```quiz
Q: Which mapping is most likely to delete data you did not intend to delete?
- [ ] `@OneToMany(mappedBy = "order", cascade = CascadeType.ALL)` on `PurchaseOrder.items`
- [x] `@ManyToOne(cascade = CascadeType.ALL)` on `PurchaseOrder.customer`
- [ ] `@ManyToOne(fetch = FetchType.LAZY)` on `OrderItem.order`
> Cascading from an order to its items stays inside the aggregate. Cascading ALL from an order to a shared customer means removing one order removes the customer, which other orders still reference. Fetch type controls loading, not deletion.
```

```quiz
Q: With `orphanRemoval = true` on `PurchaseOrder.items`, what happens when an item is removed from the collection (and its `order` cleared) in a transaction?
- [ ] Nothing until the order itself is deleted
- [ ] The item's `order_id` is set to NULL
- [x] The item row is deleted at flush
> orphanRemoval treats a child that is no longer in its parent's collection as no longer existing and schedules a DELETE. CascadeType.REMOVE alone would only act when the parent is removed; without either, clearing the owning side would try to set the foreign key to NULL.
```

## Practice

1. Map `Post` and `Comment` with a lazy `@ManyToOne` and a bidirectional `@OneToMany` with helpers. Log SQL and confirm that adding a comment through the helper produces one `INSERT` with the right `post_id`.
2. Remove the `mappedBy` from your `@OneToMany` and add `@JoinColumn`. Compare the SQL for adding three comments.
3. Map `Student`–`Course` as `@ManyToMany` with a `List`, remove one course, and inspect the SQL. Switch to `Set` and repeat.
4. Refactor the many-to-many into an `Enrollment` entity with `enrolledAt`, and write a query that lists this month's enrollments with student names in one statement.
5. Review an entity model and list every cascade. For each, say whether it stays inside an aggregate, and fix any that point at a shared entity.

## Quick revision {#quick-revision}

- `@ManyToOne`: FK in the child table; always the owning side; default `EAGER` — set `LAZY`.
- `@OneToMany(mappedBy = "field")`: parent's collection, inverse side, default `LAZY`; without `mappedBy` → join table or extra `UPDATE`s.
- `@OneToOne`: owner has `@JoinColumn` (unique FK) or shares the PK via `@MapsId`; inverse side cannot be truly lazy without enhancement.
- `@ManyToMany`: join table owned by the `@JoinTable` side; use `Set`; no cascade REMOVE; use a link entity when the link has data.
- Owning side = side with `@JoinColumn`/`@JoinTable`; only it is written; `mappedBy` names a Java field.
- Cascades propagate `persist`/`merge`/`remove`/`refresh`/`detach` along Java references; keep them inside aggregates; never `ALL`/`REMOVE` toward shared parents.
- `orphanRemoval` (OneToMany/OneToOne only): child removed from collection → `DELETE`; implies removal with the parent; do not replace the collection object.
- Synchronize both sides with `addX`/`removeX` helpers; expose collections read-only.
- Index foreign-key columns in PostgreSQL; fetch associations explicitly per use case.

## Key takeaways {#key-takeaways}

- A relationship is one foreign key or join table in the database but up to two fields in Java; only the owning side writes it.
- For parent–child associations the `@ManyToOne` side owns; make it lazy and use `mappedBy` on the collection.
- Cascades and `orphanRemoval` express ownership of lifecycle; use them only for children that belong to exactly one parent.
- Prefer link entities over `@ManyToMany`, and `@MapsId` for one-to-one.
- Keep bidirectional associations consistent with helper methods, so in-memory state matches what Hibernate will write.
