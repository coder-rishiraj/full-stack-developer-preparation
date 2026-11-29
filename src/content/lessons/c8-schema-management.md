---
summary: A JPA application has two descriptions of its data, the entity classes and the real database schema, and production bugs appear when they drift apart. You will learn who should own the schema (migrations, not Hibernate), what mapping annotations really do, how validation, unique constraints, auditing and soft delete fit together, and where each one silently stops protecting you.
difficulty: intermediate
minutes: 55
objectives:
  - Choose a ddl-auto setting for each environment and explain why update is unsafe in production
  - Manage schema changes with versioned Flyway or Liquibase migrations and pair them with ddl-auto=validate
  - Explain which mapping annotations change DDL only and which enforce rules at runtime
  - Design unique constraints and indexes so the database, not a check-then-insert, enforces uniqueness
  - Implement auditing timestamps and a soft-delete pattern, and name the operations that bypass them
---

## Introduction

When you write a JPA entity you describe a table: its columns, their types, which ones may be null, which ones must be unique. The database also has a description of that table, the one created by real `CREATE TABLE` and `ALTER TABLE` statements. Hibernate trusts the entity; PostgreSQL trusts the schema. If the two disagree, nothing warns you at compile time. You find out when an insert fails with `column "email" does not exist`, when a value is truncated, or when duplicate rows appear that the code assumed were impossible.

**Schema management** is the discipline of keeping those two descriptions in agreement, deliberately and repeatably, across every environment: your laptop, CI, staging and production. It answers questions that every JPA project hits in its first month. Should Hibernate create the tables? How do we add a column to a table that already holds ten million rows? Where do validation rules live? Who sets `created_at`? What does "delete" mean when the business must keep the row?

This lesson builds the answer in layers. First, who is allowed to change the schema (`ddl-auto` versus migration tools). Then, what the mapping annotations actually do, which is less than most people think. Then the rules that protect data: Bean Validation in the application and constraints in the database. Finally, two patterns almost every real system needs: auditing columns and soft delete.

## Before you start

- **Entities and column mapping** — `@Entity`, `@Table`, `@Column`. See [[c8-entities]] and [[c8-table-column-mapping]].
- **The persistence context and flush** — when Hibernate actually sends SQL. See [[c8-persistence-context]] and [[c8-flush-modes]].
- **SQL DDL and constraints** — `CREATE TABLE`, `NOT NULL`, `UNIQUE`. See [[c7-ddl]] and [[c7-constraints]].
- **Schema migrations in general** — the idea of versioned change scripts. See [[c7-schema-migrations]].
- **Validation in Spring** — `@Valid` on controller input. See [[c6-jakarta-validation]].

## The intuition

Think of the schema as a building and the entity classes as the architect's drawings. Early in a project, you can let a machine build straight from the drawings, knock it down and build again every morning. That is `ddl-auto=create-drop`, and it is fine while nobody lives inside.

Once people move in (production data exists), you can no longer rebuild. Every change becomes a renovation with a written work order: "add a door here", "widen this corridor", applied in order and recorded so nobody does the same job twice. Those work orders are **migrations**. The drawings are still useful, but now their job is to be *checked* against the building (`ddl-auto=validate`), not to *produce* it.

The analogy stops working in one place: a building inspector notices a missing wall immediately, while Hibernate only notices drift if you ask it to validate at startup. Left alone, it will happily generate SQL against columns that are not there.

## Who owns the schema

There are two ways the real schema can come into existence in a JPA application:

1. **Generated from the entities.** Hibernate reads the mapping metadata and emits DDL. Fast to start, no SQL to write, but Hibernate only knows what the annotations say, and it cannot reason about existing data.
2. **Written as migrations.** You write the DDL (or a database-neutral description of it) as an ordered series of changes, and a tool applies the ones not yet applied. More work, but every change is reviewed, versioned with the code and repeatable.

Real teams almost always end up with the second for anything that holds data, and keep the first for tests and throwaway prototypes. The next two sections explain each mechanism properly.

## hibernate.hbm2ddl.auto / ddl-auto {#c8-ddl-auto}

`hibernate.hbm2ddl.auto` is Hibernate's setting that decides what it does to the database schema when the `SessionFactory` starts. In Spring Boot you set it through `spring.jpa.hibernate.ddl-auto`, which Boot passes through to Hibernate. It is the "generate from the entities" approach, and choosing the right value per environment is one of the first configuration decisions in a JPA project.

### The values

| Value | At startup | At shutdown | Safe for real data? |
|---|---|---|---|
| `none` | Nothing | Nothing | Yes |
| `validate` | Compares mapping with schema; fails startup on mismatch | Nothing | Yes |
| `update` | Adds missing tables, columns and some constraints | Nothing | No |
| `create` | Drops the mapped tables, then creates them | Nothing | No (data lost on every start) |
| `create-drop` | Like `create` | Drops the tables | No |

Hibernate 6 also accepts `create-only` (create without dropping first) and `drop`. The JPA standard has its own portable property, `jakarta.persistence.schema-generation.database.action`, with values `none`, `create`, `drop-and-create` and `drop`; Hibernate honours both.

### What Spring Boot defaults to

If you do not set `ddl-auto`, Spring Boot 3 chooses for you: **`create-drop` when it detects an embedded database** (H2, HSQLDB, Derby) and no schema-management tool such as Flyway or Liquibase is on the classpath, and **`none` otherwise**. This is why a fresh project with H2 "just works" and the same project pointed at PostgreSQL suddenly reports `relation "users" does not exist`. Nothing broke; the default changed because the database type changed.

### Why `update` is not a migration tool

`update` looks attractive: add a field, restart, the column appears. The trouble is what it does not do. Hibernate's schema updater compares the mapping with the database metadata and only **adds** things. It never drops a column you removed from the entity, never renames (a renamed field becomes a new empty column while the old one keeps the data), generally does not change a column's type or length, and cannot backfill data. If you add a `nullable = false` field to a table that already has rows, it cannot make the column `NOT NULL` without a default, so the column ends up nullable or the statement fails, depending on the database.

The deeper problem is that nobody reviewed the change. The DDL that ran in production is whatever Hibernate's version and dialect happened to generate on that start, and there is no record of it. Two instances starting at once can both try to alter the table. Rolling back the application does not roll back the schema.

### `validate`: the setting to keep

`validate` asks Hibernate to read the database metadata at startup and check that every mapped table and column exists with a compatible type. If the `email` column is missing or is `integer` instead of `varchar`, the application refuses to start with a `SchemaManagementException` that names the problem.

```properties title="application-prod.properties"
# Migrations create the schema; Hibernate only checks it
spring.jpa.hibernate.ddl-auto=validate
```

Failing at startup is the point. A deployment that cannot start is caught by health checks before it takes traffic; a deployment that starts and fails on the first insert of a new column is an incident. Be clear about its limits, though: `validate` checks tables, columns and types. It does not check that your `NOT NULL`, unique constraints or indexes exist, so it is a drift alarm, not a full audit.

> [!TIP] A sensible default per environment
> Unit and slice tests on an embedded or containerised database: `create-drop` or migrations. Local development, CI integration tests, staging and production: migrations plus `validate`. Running the real migrations in tests (for example against PostgreSQL in [[c8-testcontainers-postgres|Testcontainers]]) is better still, because it tests the scripts production will run.

### Generating a starting script

Hibernate's generator is still useful as a *drafting* tool. With the JPA scripting properties you can write the DDL to a file instead of executing it, then copy it into your first migration and edit it by hand:

```properties title="application-draft.properties"
spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create
spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=build/schema.sql
```

Review the output: generated names such as `UK6dotkott2kjsp8vw4d0m25fb7` are unreadable in error messages, which is one reason to name constraints yourself (see [[c8-unique-constraints]]).

## Flyway / Liquibase with JPA {#c8-flyway-liquibase}

Flyway and Liquibase are **schema migration tools**: they apply an ordered list of database changes, record which ones have run in a table inside the database itself, and on every start apply only the new ones. With JPA they take over the job of creating and changing tables, and Hibernate is reduced to checking the result with `ddl-auto=validate`.

### How Flyway works

A Flyway migration is a SQL file whose name carries its version:

```text
src/main/resources/db/migration/
  V1__create_users.sql
  V2__add_users_email.sql
  V3__create_orders.sql
```

The prefix `V`, a version, two underscores and a description. On startup Flyway reads the table `flyway_schema_history` (creating it on first run), compares the recorded versions with the files and runs each pending file in version order, each in its own transaction where the database supports transactional DDL (PostgreSQL does; MySQL commits DDL implicitly). After each script succeeds it inserts a row with the version, description, a **checksum** of the file and the time taken.

The checksum is what makes migrations trustworthy. If someone edits `V2` after it has run anywhere, the next start computes a different checksum and Flyway's validation fails instead of silently diverging. The program below reproduces that bookkeeping in plain Java so you can see the three outcomes: apply, skip and fail. (Flyway's real checksum is also a CRC32 of the script content, computed with some normalisation of line endings; this model omits that detail.)

```java title="MigrationChecksums.java"
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;

public class MigrationChecksums {
    record Migration(String version, String script) {}
    record Applied(String version, long checksum) {}

    static long checksum(String sql) {
        CRC32 crc = new CRC32();
        crc.update(sql.getBytes(StandardCharsets.UTF_8));
        return crc.getValue();
    }

    static void migrate(List<Migration> files, List<Applied> history) {
        Map<String, Long> done = new HashMap<>();
        for (Applied a : history) done.put(a.version(), a.checksum());
        for (Migration m : files) {
            long sum = checksum(m.script());
            Long recorded = done.get(m.version());
            if (recorded == null) {
                history.add(new Applied(m.version(), sum));
                System.out.println("apply   V" + m.version());
            } else if (recorded != sum) {
                System.out.println("FAIL    V" + m.version() + " was edited after it ran");
                return;
            } else {
                System.out.println("skip    V" + m.version() + " (already applied)");
            }
        }
    }

    public static void main(String[] args) {
        List<Applied> history = new ArrayList<>();
        List<Migration> files = new ArrayList<>(List.of(
            new Migration("1", "create table users (id bigint primary key);"),
            new Migration("2", "alter table users add column email varchar(255);")));
        System.out.println("-- first deploy");
        migrate(files, history);

        files.add(new Migration("3", "create index idx_users_email on users(email);"));
        System.out.println("-- second deploy");
        migrate(files, history);

        files.set(1, new Migration("2", "alter table users add column email varchar(320);"));
        System.out.println("-- someone edits V2");
        migrate(files, history);
    }
}
```

```output
-- first deploy
apply   V1
apply   V2
-- second deploy
skip    V1 (already applied)
skip    V2 (already applied)
apply   V3
-- someone edits V2
skip    V1 (already applied)
FAIL    V2 was edited after it ran
```

The lesson of the third deploy: **an applied migration is immutable**. To widen the column, write `V4__widen_users_email.sql`. Flyway also supports **repeatable migrations** (`R__refresh_views.sql`), which have no version and re-run whenever their checksum changes, which suits views and stored functions that you redefine wholesale.

### How Liquibase differs

Liquibase applies **changesets** listed in a changelog, usually YAML, XML or SQL, starting from `db/changelog/db.changelog-master.yaml` in Spring Boot. Each changeset is identified by an `id` plus `author` plus file path, and its checksum is stored in the `DATABASECHANGELOG` table. A second table, `DATABASECHANGELOGLOCK`, stops two instances migrating at once.

```yaml title="db.changelog-master.yaml"
databaseChangeLog:
  - changeSet:
      id: 2-add-users-email
      author: dana
      changes:
        - addColumn:
            tableName: users
            columns:
              - column: { name: email, type: varchar(320) }
```

Liquibase's typed changes (`addColumn`, `createIndex`) are translated into each database's dialect and can generate automatic rollbacks for simple changes. Flyway's plain SQL is easier to read and review, and you use the database's full feature set directly. Both work well with Spring Boot; teams tend to pick Flyway for single-database applications and Liquibase when they need database neutrality or rollback scripts.

### How Spring Boot wires them

Add `org.flywaydb:flyway-core` (plus `flyway-database-postgresql` for PostgreSQL on Flyway 10 and later) or `org.liquibase:liquibase-core`, and Spring Boot runs the migrations at startup. Crucially, Boot makes the JPA `EntityManagerFactory` **depend on** the migration bean, so the order is always: connect, migrate, then build Hibernate's metamodel and run `validate`.

```mermaid title="Startup order with Flyway and validate"
sequenceDiagram
    participant Boot as Spring Boot
    participant FW as Flyway
    participant DB as PostgreSQL
    participant H as Hibernate
    Boot->>FW: run migrations
    FW->>DB: read flyway_schema_history
    FW->>DB: apply V4, V5
    FW->>DB: insert history rows
    Boot->>H: build EntityManagerFactory
    H->>DB: read table and column metadata
    H-->>Boot: validate OK, start app
```

### Changing a schema that has data

Migrations make changes reviewable, but the change itself still has to be safe for a running system. Adding a `NOT NULL` column to a large table is the classic case. A safe sequence is three deploys, sometimes called **expand and contract**: add the column as nullable and deploy code that writes it; backfill existing rows in batches; then add the `NOT NULL` constraint. Renames follow the same pattern (add new column, write both, migrate reads, drop old). On PostgreSQL, create indexes on live tables with `CREATE INDEX CONCURRENTLY`, which cannot run inside a transaction; Flyway lets you mark such a script as non-transactional. See [[c7-concurrent-index-build]].

> [!WARNING] Old code runs against the new schema
> During a rolling deploy, instances of version N and N+1 run at the same time against a schema migrated for N+1. A migration that drops or renames a column used by version N breaks the old instances still serving traffic. Make each migration compatible with the previous release.

## @Column nullable, unique and length {#c8-column-nullable-length}

`@Column` attributes such as `nullable`, `unique` and `length` describe the column to Hibernate's schema generator. Their main effect is on the DDL Hibernate would generate; they do not, on their own, validate values in Java. Understanding that split prevents a common false sense of safety.

```java title="User.java"
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue
    private Long id;

    @Column(nullable = false, unique = true, length = 320)
    private String email;

    @Column(name = "display_name", length = 80)
    private String displayName;

    @Column(precision = 12, scale = 2)
    private BigDecimal creditLimit;
}
```

With `ddl-auto=create`, Hibernate generates roughly:

```sql title="generated DDL (PostgreSQL dialect)"
create table users (
    id bigint not null,
    email varchar(320) not null,
    display_name varchar(80),
    credit_limit numeric(12,2),
    primary key (id)
);
alter table if exists users add constraint UK... unique (email);
```

The defaults are worth memorising: `nullable = true`, `unique = false`, `length = 255` (only meaningful for string columns), and `precision`/`scale` of `0`, which lets the dialect choose. That default `255` is why so many schemas have `varchar(255)` everywhere: nobody chose it.

### What happens at runtime

If the schema comes from migrations, these attributes **do nothing to the database**. Writing `length = 80` while the migration created `varchar(50)` means an 81-character name passes Java and PostgreSQL rejects it with `value too long for type character varying(50)` (MySQL in non-strict mode would silently truncate). `validate` will not catch the length mismatch either; it checks types, not lengths.

There is one runtime check. Hibernate has a setting, `hibernate.check_nullability`, that makes it throw `PropertyValueException: not-null property references a null or transient value` at flush when a `nullable = false` property is null, before any SQL is sent. It is on by default **only when Bean Validation is not on the classpath**; with Hibernate Validator present (the normal Spring Boot case) Hibernate turns it off and expects Bean Validation to do that job.

`unique = true` is never checked in Java at all. Checking would require a query, and even then another transaction could insert the same value a millisecond later. Uniqueness is enforced only by the database constraint.

### So why write them?

Because they document intent, they drive `ddl-auto` in tests, and some tools read them. The healthy habit is to keep them consistent with the migrations, so that a test schema generated from the entities matches production. Treat them as metadata, and put the real enforcement in two places: Bean Validation for friendly early errors, and database constraints for the guarantee.

| Annotation | Affects generated DDL | Checked in Java at runtime | Enforced by database |
|---|---|---|---|
| `@Column(nullable = false)` | `NOT NULL` | Only if `check_nullability` is on | If the migration declares it |
| `@Column(length = 80)` | `varchar(80)` | No | If the migration declares it |
| `@Column(unique = true)` | Unique constraint | No | If the migration declares it |
| `@NotNull`, `@Size(max = 80)` | Yes, by default (see below) | Yes, before insert and update | No |

## Bean Validation on Entities {#c8-bean-validation}

**Bean Validation** (the Jakarta Validation specification, implemented by Hibernate Validator) lets you put constraints such as `@NotBlank`, `@Email` and `@Size` on fields. When those annotations are on a JPA entity, Hibernate validates the entity automatically during the persistence lifecycle, so an invalid object fails before its `INSERT` or `UPDATE` reaches the database.

```java title="User.java"
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue
    private Long id;

    @NotBlank
    @Email
    @Size(max = 320)
    private String email;

    @Size(max = 80)
    private String displayName;
}
```

### When validation runs

JPA defines three lifecycle points for validation: **pre-persist**, **pre-update** and **pre-remove**. By default the `Default` group is validated on persist and update, and nothing is validated on remove. These events fire during **flush**, not when you call the setter or even `persist` necessarily, so an invalid change surfaces at commit time or at the next query that triggers an auto-flush.

```java title="UserService.java"
@Transactional
public void rename(long id, String name) {
    User u = users.findById(id).orElseThrow();
    u.setDisplayName(name);  // no error here, even if name is 500 characters
}   // commit -> flush -> pre-update validation -> ConstraintViolationException
```

The exception is `jakarta.validation.ConstraintViolationException`, carrying one `ConstraintViolation` per failed rule. In Spring it usually arrives wrapped, for example inside a `TransactionSystemException` when it happens at commit, which surprises people who expected to catch it directly.

The behaviour is controlled by `jakarta.persistence.validation.mode`: `auto` (the default: validate if a provider is present), `callback` (fail startup if none is present) or `none`. You can also point each lifecycle event at different groups with `jakarta.persistence.validation.group.pre-persist` and its siblings.

### Constraints also shape the DDL

Hibernate reads some Bean Validation annotations when it generates DDL: `@NotNull` (and `@NotBlank`, `@NotEmpty`) produce `NOT NULL`, `@Size(max = n)` and `@Length` set the column length, `@Min`/`@Max` can produce check constraints. This is on by default and controlled by `hibernate.validator.apply_to_ddl`. As with `@Column`, it only matters if Hibernate generates the schema.

### Entity validation versus input validation

Validating entities is a **last line of defence** inside the application, not the main place to validate user input. Request data should be validated on the request DTO at the controller with `@Valid` (see [[c6-validation]]), where you can return a clear `400` with field errors. Entity validation catches the cases that slipped past: a batch job, a message consumer, a bug in mapping code. Keep entity constraints to **invariants that are always true** for the entity, such as "email is never blank". Rules that depend on the use case ("password required at sign-up but not on profile edit") belong on DTOs or in validation groups.

> [!MISTAKE] Validation is not a constraint
> Bean Validation runs inside one application process. A SQL script, another service sharing the database, or a bulk JPQL `UPDATE` (which skips the entity lifecycle) writes straight past it. If a rule must always hold, declare it in the schema too: `NOT NULL`, `CHECK`, `UNIQUE`.

## Unique Constraints and Index Metadata {#c8-unique-constraints}

JPA lets you declare multi-column **unique constraints** and **indexes** on the entity through `@Table`. Like `@Column`, this metadata feeds schema generation; in a migration-managed project the real constraint lives in a migration, and the annotation documents it. What matters most is understanding why uniqueness must be enforced by the database at all.

```java title="Membership.java"
@Entity
@Table(
    name = "memberships",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_membership_team_user", columnNames = {"team_id", "user_id"}),
    indexes = {
        @Index(name = "idx_membership_user", columnList = "user_id"),
        @Index(name = "idx_membership_team_joined", columnList = "team_id, joined_at desc")
    })
public class Membership { /* ... */ }
```

`@UniqueConstraint` lists **column names** (not field names). `@Index` takes a `columnList` string that may include `asc`/`desc`, and has a `unique` flag. Always give both a `name`: when the constraint fires, the database error contains that name, and `uk_membership_team_user` tells an on-call engineer exactly what happened.

### Why "check, then insert" is broken

The tempting approach is to check in code:

```java title="TeamService.java"
@Transactional
public void join(long teamId, long userId) {
    if (memberships.existsByTeamIdAndUserId(teamId, userId)) {
        throw new AlreadyMemberException();
    }
    memberships.save(new Membership(teamId, userId));
}
```

Without a unique constraint, two requests that arrive together interleave like this:

| Time | Request A | Request B |
|---|---|---|
| t1 | `exists...` returns false | |
| t2 | | `exists...` returns false |
| t3 | `insert` membership | |
| t4 | | `insert` membership |
| t5 | commit | commit: duplicate row |

Under PostgreSQL's default Read Committed isolation, neither transaction can see the other's uncommitted insert, so both checks pass. Raising isolation, or locking, can fix it, but the simplest and cheapest fix is a unique index: at t4, B's insert waits for A, and when A commits, B fails with a unique violation. The check in code is still worth keeping, because it gives a friendly error in the common, non-racing case.

### Handling the violation

The database reports SQLState `23505` (PostgreSQL unique violation). Hibernate translates it into `org.hibernate.exception.ConstraintViolationException`, which carries the constraint name, and Spring translates that into `DataIntegrityViolationException`. Two details trip people up. First, the exception appears **at flush**, which may be at commit, after your `save` returned. Call `saveAndFlush` if you need to catch it in the method. Second, after a failed statement the transaction and persistence context are unusable (PostgreSQL aborts the whole transaction), so you translate the error and let the transaction roll back rather than continue.

```java title="TeamService.java"
try {
    memberships.saveAndFlush(new Membership(teamId, userId));
} catch (DataIntegrityViolationException e) {
    throw new AlreadyMemberException();  // the transaction is now rollback-only
}
```

### Indexes are metadata too

A unique constraint creates an index as a side effect, but most indexes exist for speed, not rules. Index foreign key columns you filter or join on (PostgreSQL does not index them automatically), and put composite indexes in the order your queries filter (see [[c7-composite-indexes]]). Features JPA cannot express, such as partial indexes, expression indexes like `lower(email)`, or `INCLUDE` columns, can only live in migrations, which is one more reason the migration, not the annotation, is the source of truth.

## CreatedDate, LastModifiedDate and Auditing {#c8-auditing}

**Auditing** here means recording, on each row, when it was created and last changed, and often by whom. Spring Data JPA can fill these fields automatically through `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy` and `@LastModifiedBy`, so no service method has to remember to set them.

### Setting it up

Three pieces are needed: enable auditing, register the listener on the entity, and annotate the fields. Putting the fields on a `@MappedSuperclass` (see [[c8-mapped-superclass]]) shares them across entities.

```java title="Auditable.java"
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class Auditable {
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private String updatedBy;
}
```

```java title="AuditConfig.java"
@Configuration
@EnableJpaAuditing
class AuditConfig {
    @Bean
    AuditorAware<String> auditorAware() {
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
            .filter(Authentication::isAuthenticated)
            .map(Authentication::getName);
    }
}
```

`AuditingEntityListener` hooks the JPA `@PrePersist` and `@PreUpdate` callbacks (see [[c8-entity-callbacks]]). On persist it sets the created and modified fields; on update it sets only the modified ones. The `AuditorAware` bean supplies the current user for `@CreatedBy`/`@LastModifiedBy`; without it those fields stay null. `updatable = false` on `created_at` stops Hibernate including it in `UPDATE` statements, so a detached entity merged with a null `createdAt` cannot wipe the original.

### When the listener does not fire

Because the timestamps come from lifecycle callbacks, they are set only when an entity goes through the persistence context. A bulk JPQL or native `UPDATE ... SET status = 'X'` bypasses entities entirely (see [[c8-bulk-update-bypass]]), so `updated_at` stays stale unless the statement sets it explicitly. `@PreUpdate` also fires only if dirty checking found a change; a transaction that loads and saves an unchanged entity does not bump `updated_at`, which is usually what you want.

### Alternatives

Hibernate offers its own `@CreationTimestamp` and `@UpdateTimestamp`, which need no Spring configuration but cannot record the user. A database `DEFAULT now()` on `created_at` covers rows inserted outside the application, but Hibernate does not know the value unless you mark the column as generated. These columns record only the latest state; if you need the full history of who changed what, use a history table or Hibernate Envers, which writes a revision row for every change.

> [!NOTE] Time zones
> Prefer `Instant` mapped to PostgreSQL `timestamptz` (`timestamp with time zone`). `LocalDateTime` has no zone, so two servers in different zones, or a daylight-saving change, produce timestamps that cannot be compared.

## Soft Delete Patterns {#c8-soft-delete}

A **soft delete** marks a row as deleted, usually with a `deleted` flag or a `deleted_at` timestamp, instead of removing it. The row stays for audit, legal retention, undo or referential reasons, while normal queries behave as if it is gone. JPA has no standard soft delete, but Hibernate provides annotations that make the pattern mostly transparent.

### Hibernate 6.4+: `@SoftDelete`

Since Hibernate 6.4 an entity can be annotated with `@SoftDelete`. Hibernate then turns `remove()` into an `UPDATE` that sets a boolean column (named `deleted` by default) and adds the "not deleted" condition to every entity query and association load it generates.

```java title="Document.java"
@Entity
@SoftDelete  // Hibernate 6.4+; column "deleted", true means removed
public class Document {
    @Id @GeneratedValue
    private Long id;
    private String title;
}
```

The `strategy` attribute can flip the meaning to an `active` column, and Hibernate 6.5 added `SoftDeleteType.TIMESTAMP`, which records a deletion time instead of a flag. Hibernate 6.4 and later is what Spring Boot 3.2+ ships.

### The older, explicit pattern

Before 6.4, and still common, you combine two annotations: `@SQLDelete` replaces the `DELETE` statement, and `@SQLRestriction` (Hibernate 6.3+, replacing the deprecated `@Where`) appends a filter to queries.

```java title="Document.java"
@Entity
@SQLDelete(sql = "update document set deleted_at = now() where id = ?")
@SQLRestriction("deleted_at is null")
public class Document {
    @Id @GeneratedValue
    private Long id;
    private String title;
    private Instant deletedAt;
}
```

Here `documents.deleteById(7)` runs the update, and `documents.findAll()` returns only rows with `deleted_at is null`. The restriction is static SQL; if admins sometimes need to see deleted rows, a Hibernate `@Filter` that you enable per session is more flexible (see [[c8-filters-where]]).

### Where soft delete leaks

Soft delete is a convention the database does not know about, so every path that skips Hibernate's generated SQL sees the deleted rows: native queries, reporting tools, other services, and database foreign keys (a soft-deleted parent still satisfies the foreign key of its children). Unique constraints are the sharpest edge: if a user deletes `alice@example.com` and signs up again, a plain unique constraint on `email` rejects the new row because the old one still exists. In PostgreSQL the fix is a **partial unique index** that ignores deleted rows:

```sql title="V7__unique_active_email.sql"
create unique index uk_users_email_active on users (email) where deleted_at is null;
```

See [[c7-partial-indexes]]. Queries also need the filter column in their indexes, and tables grow forever unless a scheduled job purges or archives old rows. Finally, soft delete conflicts with privacy laws that require real erasure; for personal data you may need to hard-delete or anonymise after a retention period.

## Worked example: adding a field end to end

A product team wants users to have a unique, case-insensitive `handle`. Here is the full change, in the order it reaches production.

```sql title="V8__add_users_handle.sql"
alter table users add column handle varchar(30);
create unique index uk_users_handle on users (lower(handle));
```

The column starts nullable because existing rows have no handle. The index is on `lower(handle)`, an expression index JPA cannot describe, so `Alice` and `alice` collide. Then the entity:

```java title="User.java"
@Size(min = 3, max = 30)
@Pattern(regexp = "[A-Za-z0-9_]+")
@Column(length = 30)
private String handle;
```

`@Size` and `@Pattern` give friendly failures before SQL; `@Column(length = 30)` keeps a test schema generated from entities consistent with the migration. On startup, Flyway applies `V8`, then Hibernate's `validate` confirms a `handle` column of a character type exists. A later `V9` backfills handles and a `V10` adds `NOT NULL`, after the code guarantees every new user gets one. If two people claim `alice` at the same moment, Bean Validation passes for both, and the unique index rejects the second commit, which the service turns into `HandleTakenException`.

## In real systems

Production Spring services almost universally run Flyway or Liquibase at startup with `ddl-auto=validate` or `none`. Some teams with strict separation of duties run migrations as a separate pipeline step (the Flyway CLI or a Kubernetes job) before the new version rolls out, so application credentials need no DDL rights. Migration scripts are reviewed like code, with attention to locks: an `ALTER TABLE` that rewrites a large table can block writes for minutes. Auditing columns appear on nearly every table, typically through a shared base class, and soft delete is common for user-facing content such as documents and comments, usually with a purge job behind it.

## Trade-offs and alternatives

| Approach | Strength | Cost |
|---|---|---|
| `ddl-auto=create-drop` | Zero setup, fast tests | Destroys data; tests a schema production never sees |
| `ddl-auto=update` | Convenient while prototyping | Never drops or renames, unreviewed, no history |
| Flyway (SQL) | Readable, full database features, simple | Database-specific scripts; rollbacks are new forward migrations |
| Liquibase | Database-neutral changes, generated rollbacks | More abstraction and tooling to learn |
| Soft delete | Undo, audit, retention | Every query and unique index must account for it; table growth |
| Hard delete plus history table | Simple live tables | History needs its own design and queries |

## Common mistakes

- **Running `update` in production.** It works until a rename or type change, then leaves orphan columns and divergent environments. Use migrations and `validate`.
- **Editing an applied migration.** The checksum mismatch fails every environment where it ran. Write a new migration instead; use `flyway repair` only to fix history after a genuinely failed script.
- **Believing `@Column(length = 50)` validates input.** It only shapes generated DDL. Add `@Size` and make sure the migration matches.
- **Relying on `existsBy...` for uniqueness.** Concurrent requests both pass the check. Add a unique constraint and handle `DataIntegrityViolationException`.
- **Catching the constraint exception right after `save`.** It is thrown at flush. Use `saveAndFlush`, or handle it where the transaction ends.
- **Expecting `@LastModifiedDate` to change after a bulk update.** Bulk statements bypass entity callbacks; set the column in the statement.
- **Soft delete with a plain unique constraint.** Re-creating a deleted record fails. Use a partial unique index.

## Interview perspective

**"What `ddl-auto` do you use in production, and why?"** `validate` (or `none`) with Flyway or Liquibase owning the schema. Explain that `update` only adds, never removes or renames, produces unreviewed DDL, and has no history; and that `validate` turns schema drift into a startup failure instead of a runtime one.

**"How do you enforce that emails are unique?"** A unique constraint in the database, because a check-then-insert races under concurrency. Mention keeping a check for a friendly message, catching `DataIntegrityViolationException` at flush, and, for case-insensitivity or soft delete, an expression or partial unique index. A strong answer draws the two-transaction timeline.

**"Is Bean Validation on entities enough?"** No: it runs only for writes that pass through the persistence context. Follow-ups usually probe when it fires (pre-persist and pre-update at flush) and why request validation belongs on DTOs.

**"Design soft delete for comments."** Cover `@SoftDelete` or `@SQLDelete` plus `@SQLRestriction`, the leaks (native queries, foreign keys, unique indexes), indexing, purge jobs and privacy-driven erasure.

## Practice

1. A colleague renamed the field `fullName` to `displayName` in an entity, and staging runs `ddl-auto=update`. Describe the columns that exist after restart and what happens to existing data. Then write the Flyway migration that should have been used.
2. Write migrations for a `team_invites` table with a unique pair `(team_id, email)` that must ignore case and ignore revoked invites (`revoked_at is not null`).
3. Add `@CreatedBy` and `@LastModifiedBy` to an entity and write a test showing that a bulk `@Modifying` update does not change `updated_by`.
4. Explain to a beginner, using a timeline table, why `existsByEmail` followed by `save` can create duplicates under Read Committed.

```quiz
Q: A service runs with `spring.jpa.hibernate.ddl-auto=update`. A developer removes the field `legacyCode` from an entity and restarts. What happens to the `legacy_code` column?
- [ ] Hibernate drops the column
- [x] The column stays in the table with its data
- [ ] Startup fails because the mapping and schema differ
- [ ] Hibernate renames it to mark it unused
> The update mode only adds missing tables and columns; it never drops anything. The column stays and new inserts leave it null, or fail if it is `NOT NULL` without a default. Startup failure on mismatch is what `validate` does, and it only checks that mapped columns exist, not that extra ones are absent.
```

```quiz
Q: An entity has `@Column(length = 50) private String name;` and the schema was created by a Flyway migration as `name varchar(30)`. With Hibernate Validator on the classpath but no `@Size`, what happens when you save a 40-character name to PostgreSQL?
- [ ] Hibernate rejects it before sending SQL because of `length = 50`
- [ ] Hibernate truncates it to 30 characters
- [x] PostgreSQL rejects the insert with a value-too-long error
- [ ] It is saved, because `length = 50` allows it
> `@Column(length)` only affects generated DDL; Hibernate does not check lengths at runtime. The database column is `varchar(30)`, so PostgreSQL refuses the 40-character value. Silent truncation is a MySQL non-strict-mode behaviour, not PostgreSQL's. `@Size(max = 30)` would catch it earlier in Java.
```

```quiz
Q: Why does a unique constraint prevent duplicates that `existsByEmail` followed by `save` cannot?
- [ ] The constraint is checked before the transaction starts
- [x] Concurrent transactions cannot see each other's uncommitted inserts, but the unique index is checked against all of them
- [ ] `existsByEmail` uses a cache that can be stale
- [ ] Spring retries the second save automatically
> Under Read Committed, both transactions' existence checks see no row and both pass. The unique index, however, makes the second insert wait for the first transaction and fail once it commits. The existence query does hit the database (no cache is involved), and Spring does not retry on constraint violations.
```

## Quick revision {#quick-revision}

- Two descriptions of the schema exist: entity mappings and the real database. Schema management keeps them aligned.
- `ddl-auto` values: `none`, `validate`, `update`, `create`, `create-drop`. Spring Boot defaults to `create-drop` for embedded databases without Flyway/Liquibase, otherwise `none`.
- `update` only adds; never drops, renames or changes types; unreviewed and unrecorded. Not for production.
- Production pattern: Flyway or Liquibase owns DDL; `ddl-auto=validate` fails startup when tables, columns or types drift.
- Flyway: `V<version>__<desc>.sql` in `db/migration`, history in `flyway_schema_history`, checksums make applied scripts immutable; `R__` scripts re-run on change. Liquibase: changesets, `DATABASECHANGELOG` and a lock table.
- Boot runs migrations before building the `EntityManagerFactory`.
- Live-data changes use expand and contract; migrations must work with the previous release.
- `@Column` `nullable`/`unique`/`length` (defaults `true`/`false`/`255`) shape generated DDL; they do not validate. `check_nullability` is off when Bean Validation is present.
- Bean Validation on entities runs at flush on pre-persist and pre-update; throws `ConstraintViolationException`; bypassed by bulk and native SQL. Validate input on DTOs.
- Uniqueness needs a database constraint; violations surface at flush as `DataIntegrityViolationException`. Name constraints and indexes.
- Auditing: `@EnableJpaAuditing`, `AuditingEntityListener`, `@CreatedDate`/`@LastModifiedDate`, `AuditorAware` for users; `updatable = false` on created columns; bulk updates bypass.
- Soft delete: `@SoftDelete` (Hibernate 6.4+) or `@SQLDelete` + `@SQLRestriction`; leaks into native SQL, FKs and unique indexes (use partial unique index); plan purging.

## Key takeaways {#key-takeaways}

- Let versioned migrations own the schema and let Hibernate only validate it; generated DDL is for tests and first drafts.
- An applied migration is immutable; every change, including a fix, is a new migration that must also be safe for the previous release.
- Mapping annotations describe columns, they do not enforce rules; enforcement lives in Bean Validation for early errors and in database constraints for guarantees.
- Uniqueness can only be guaranteed by the database, and its violation appears at flush, not at `save`.
- Auditing and soft delete are built on entity lifecycle hooks and generated SQL, so anything that bypasses Hibernate bypasses them too.
