---
summary: SQL injection happens when user input is spliced into the text of a SQL statement, so the database runs part of the input as code. You will learn why parameterized queries remove the problem at its root, how injection sneaks back in through stored data, native queries and ORM string building, and what to do about the parts of SQL that cannot be parameterized.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why concatenating input into SQL lets the input change the query's structure
  - Use JDBC PreparedStatement, JdbcTemplate and JPA parameters correctly, and explain why they are safe
  - Recognise and prevent second-order SQL injection
  - Write Spring Data JPA native queries and JPQL without injection, including dynamic sorting
  - Design allowlists for identifiers and keywords that cannot be bound as parameters
---

## Introduction

A login form sends a username and password, and the server runs this:

```java
String sql = "SELECT id FROM users WHERE username = '" + user
        + "' AND password_hash = '" + hash + "'";
```

The developer thinks of `user` as a piece of data that fills a slot. The database does not see a slot. It receives one string of characters and parses all of it as SQL. If `user` contains a quote, that quote ends the string literal early, and whatever follows becomes SQL keywords and operators. The input has stopped being data and become part of the program.

That is **SQL injection (SQLi)**: untrusted input is placed into the text of a SQL statement in a way that lets it change the statement's structure. Depending on what the attacker writes, they can log in as anyone, read every row of every table they can reach, change or delete data, and on some databases and configurations run operating-system commands. It has been understood for over twenty-five years and still appears in breach reports, mostly through legacy code, reporting features, and hand-written queries inside otherwise modern ORM applications.

The fix is not clever escaping. It is to never let input become SQL text in the first place: send the statement's structure and the values separately, so the database parses the structure before it ever sees the values. This lesson explains why that works, where Java and Spring developers lose it without noticing, and what to do for the few parts of a query that cannot be sent as values.

## Before you start

- **JDBC prepared statements and bind parameters** — the API this lesson builds on. See [[c7-prepared-statements]] and [[c7-bind-parameters]].
- **JPA, JPQL and native queries** — what `@Query` and `EntityManager` do. See [[c8-jpql-vs-hql]] and [[c8-when-to-use-native-sql]].
- **Basic SQL** — `SELECT`, `WHERE`, `ORDER BY`, string literals in single quotes, and `--` comments.

## The intuition

Imagine a form letter template: "Pay ___ the sum of ___." A clerk fills in the blanks from a request slip. If the clerk copies the slip's text into the blanks verbatim, a slip reading "Bob the sum of 1 dollar. Also pay Mallory" produces a letter with two instructions. The clerk did not mean to write a second instruction, but the template had no way to mark where a blank ends.

Parameterized queries are a template with sealed blanks. Whatever goes in the blank is printed in a box, and the reader of the letter knows that anything inside the box is a name or an amount, never an instruction. The analogy stops in one place: databases do not merely "mark" the box. With true server-side prepared statements, the statement is parsed and planned *before* any value arrives, so there is no moment at which value characters are read as grammar.

## How concatenation turns data into code

The program below builds the login query exactly as above and prints what the database would receive for three inputs. It does not need a database, because the vulnerability is entirely in the string.

```java title="Inject.java"
public class Inject {
    static String unsafeLogin(String user, String pass) {
        return "SELECT id FROM users WHERE username = '" + user
                + "' AND password_hash = '" + pass + "'";
    }

    public static void main(String[] args) {
        System.out.println(unsafeLogin("alice", "x1y2"));
        System.out.println(unsafeLogin("admin' --", "anything"));
        System.out.println(unsafeLogin("x' OR '1'='1", "x' OR '1'='1"));
    }
}
```

```output
SELECT id FROM users WHERE username = 'alice' AND password_hash = 'x1y2'
SELECT id FROM users WHERE username = 'admin' --' AND password_hash = 'anything'
SELECT id FROM users WHERE username = 'x' OR '1'='1' AND password_hash = 'x' OR '1'='1'
```

The first line is the intended query. In the second, the quote after `admin` closes the literal and `--` starts a comment, so the password check is no longer part of the statement: the query returns admin's id whatever password was typed. In the third, because `AND` binds more tightly than `OR`, the condition is `username = 'x' OR ('1'='1' AND password_hash = 'x') OR '1'='1'`, and the final `'1'='1'` is true for every row, so the query returns all users and the application typically logs in as the first one.

Real attacks go further. A `UNION SELECT` appended to a search query returns rows from another table in the same result set, such as `' UNION SELECT card_number, NULL FROM cards --`. When results are not shown, **blind injection** asks yes-or-no questions instead, for example by appending `AND substring(password_hash,1,1)='a'` and watching whether the page changes, or by forcing a delay with a database sleep function and timing the response. Automated tools run thousands of such probes, so "the attacker would have to guess our schema" is no protection.

### Why escaping is the wrong fix

The tempting fix is to escape quotes, for example by doubling every `'`. It is fragile for three reasons. Escaping rules differ between databases and between settings of the same database (backslash handling in MySQL is the classic example). It must be applied at every single concatenation, forever, by every developer. And it does nothing for input placed where no quotes exist, such as `WHERE id = ` + `userId` or `ORDER BY ` + `sort`, where `1 OR 1=1` contains no quote at all. Escaping is how the problem was handled before parameters were widely available; it is not a modern defence.

## Parameterized Queries {#c9-parameterized-queries}

A **parameterized query** is a SQL statement written with placeholders (`?` in JDBC, `:name` in JPA and Spring's named-parameter template) instead of values, with the values supplied separately through an API call. The database driver sends the statement text and the values as different pieces, so the values can never change the statement's structure. It is the primary defence against SQL injection and, used consistently, it removes the classic form of the vulnerability completely.

### JDBC: PreparedStatement

```java title="UserDao.java (fragment)"
public Optional<Long> findUserId(Connection conn, String username, String hash)
        throws SQLException {
    String sql = "SELECT id FROM users WHERE username = ? AND password_hash = ?";
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, username); // value, never parsed as SQL
        ps.setString(2, hash);
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(rs.getLong("id")) : Optional.empty();
        }
    }
}
```

This needs a `Connection` from a real database, so it is shown as a fragment. Run it with the inputs from `Inject.java` and the database looks for a user literally named `admin' --`, finds none, and returns `Optional.empty()`. Nothing about the quote or the comment marker is special any more.

### What happens inside the database

With PostgreSQL's extended query protocol (which the PostgreSQL JDBC driver uses), the steps are separate messages:

```mermaid title="Parse first, bind values later"
sequenceDiagram
  participant App as JDBC driver
  participant DB as PostgreSQL
  App->>DB: Parse "SELECT id FROM users WHERE username = $1 AND password_hash = $2"
  Note over DB: Grammar fixed: two value slots, nothing else
  App->>DB: Bind $1 = "admin' --", $2 = "anything"
  App->>DB: Execute
  DB-->>App: 0 rows
```

The statement is parsed into a tree before the values arrive. When the values are bound, they fill typed slots in an already-built tree; there is no second parse in which `'` or `--` could mean anything. That is why parameterization is a structural guarantee rather than a filter.

Not every driver works this way by default. MySQL Connector/J, for example, emulates prepared statements on the client unless `useServerPrepStmts=true` is set: it substitutes the values into the text itself, but with correct escaping for that server, so the result is still safe. The point for application code is the same either way: the driver, not you, is responsible for keeping values separate, and it knows the exact rules.

### Spring JdbcTemplate and JPA

Spring's helpers use the same mechanism:

```java title="Parameter styles in Spring (fragments)"
// JdbcTemplate: positional ? placeholders
jdbc.queryForList("SELECT * FROM orders WHERE customer_id = ? AND status = ?",
        customerId, status);

// NamedParameterJdbcTemplate: :name placeholders
named.queryForList("SELECT * FROM orders WHERE customer_id = :cid",
        Map.of("cid", customerId));

// Spring Data JPA, JPQL with a named parameter
@Query("SELECT u FROM User u WHERE u.email = :email")
Optional<User> findByEmail(@Param("email") String email);

// Derived query: Spring Data generates a parameterized query from the method name
Optional<User> findByUsername(String username);
```

Derived query methods and `@Query` with `:name` or `?1` parameters are always bound. Hibernate turns JPQL parameters into JDBC `?` placeholders in the SQL it generates.

### What parameters cannot do

Placeholders stand for **values**: things that could otherwise be a literal such as `'alice'` or `42`. They cannot stand for **identifiers** (table and column names), **keywords** (`ASC`, `DESC`), or SQL fragments. `ORDER BY ?` binds a constant string, so every row sorts by the same value and the order is unchanged; `SELECT * FROM ?` is a syntax error. For these, the safe pattern is an **allowlist**: map user input to a fixed set of strings written in your code.

```java title="Sorting with an allowlist (fragment)"
private static final Map<String, String> SORT_COLUMNS = Map.of(
        "price", "p.price",
        "name", "p.name",
        "newest", "p.created_at");

String column = SORT_COLUMNS.get(sortParam);         // user picks a key...
if (column == null) throw new IllegalArgumentException("bad sort");
String direction = "desc".equalsIgnoreCase(dirParam) ? "DESC" : "ASC";
String sql = "SELECT * FROM products p ORDER BY " + column + " " + direction;
// ...but only strings from SORT_COLUMNS ever reach the SQL text
```

The concatenation here is safe because the concatenated pieces are constants from the program, selected by user input but never copied from it. Two more value-related caveats: an `IN (...)` list needs one placeholder per element (or a driver-supported array parameter, such as PostgreSQL's `= ANY(?)`), and `LIKE ?` is safe from injection but still treats `%` and `_` in the bound value as wildcards, so a search for `100%` should escape them if wildcards are not intended.

> [!NOTE] Defence in depth
> Parameterization is the fix. Around it, run the application with a database user that has only the privileges it needs (no `DROP`, no superuser, no file access), so a missed bug has a smaller blast radius. Input validation (an id must be a number) and Web Application Firewalls (WAFs) help detect and reduce attacks, but neither replaces binding.

## Second-Order SQL Injection {#c9-second-order-sqli}

**Second-order SQL injection** is an attack in which the malicious input is stored safely first and only causes injection later, when another part of the system reads it back and concatenates it into a new query. It is called second-order because the payload's entry point and its execution point are different requests, often different components written by different people.

### How it unfolds

1. A user registers with the username `bob' --`. The registration code uses a `PreparedStatement`, so the row is inserted correctly, and the stored username is exactly those characters.
2. Weeks later, a nightly job or an admin feature reads usernames from the database and builds SQL from them, for example: `"UPDATE users SET password_hash = '" + newHash + "' WHERE username = '" + storedName + "'"`.
3. With `storedName` equal to `bob' --`, the statement becomes `... WHERE username = 'bob' --'`, which updates *bob's* password, not the attacker's. Variations read data into a report, or alter rows in bulk.

The attack works because of a false belief: "this value came from our own database, so it is trusted". Data in your database came from somewhere, and much of it came from users. Being stored does not make it safe.

```mermaid title="Safe write, unsafe read"
flowchart LR
  A["Registration form"] -->|"bound insert"| B[("users table")]
  B -->|"read username"| C["Batch job"]
  C -->|"concatenated SQL"| D{"Database parses payload"}
```

### Why it is easy to miss

First-order testing does not find it. Scanners that submit payloads and watch the immediate response see nothing wrong, because the request that stores the payload is handled correctly. The query that breaks may run hours later, in a different service, with the error landing in a batch log. Code reviews also miss it because the dangerous line uses a variable that "comes from the database", which looks harmless.

### The rule that prevents it

The defence is the same as for first-order injection, applied without exceptions: **bind every value, whatever its source**. Values from the database, from configuration, from message queues, from other internal services and from files are all values, and all go through parameters. Treating "is this input trusted?" as the question is what produces second-order bugs; the right question is "is this a value or a piece of SQL?", and the answer for a username is always "a value".

The same thinking applies to stored procedures and database-side code. A procedure that builds a dynamic SQL string from its arguments (`EXECUTE 'SELECT ... ' || p_name` in PL/pgSQL, or `EXEC(@sql)` in SQL Server) is injectable even if the Java code called it with bound parameters, because the injection happens inside the database. Inside the procedure, use the database's own parameter mechanism, such as `EXECUTE ... USING` in PL/pgSQL or `sp_executesql` with parameters in SQL Server, and quote identifiers with functions like PostgreSQL's `format('%I', name)` or `quote_ident`.

> [!MISTAKE] "Sanitize on input and you're done"
> Cleaning input when it arrives does not help a query that is built unsafely later, and removing quotes from names breaks legitimate users such as O'Brien. Store data as it was given, bind it wherever it is used in SQL, and encode it for its output context (HTML, CSV, logs) when displaying it.

## Unsafe Native Queries in Spring Data JPA {#c9-jpa-native-query-binding}

A **native query** in Spring Data JPA is raw SQL for your database, written in `@Query(value = "...", nativeQuery = true)` or passed to `EntityManager.createNativeQuery`. Spring Data and Hibernate generate safe, parameterized SQL for derived queries and JPQL, but with native SQL the text is yours. Native queries are injection-safe only when every value goes through a bind parameter; they are the most common place SQL injection reappears in modern Spring code.

### Safe: parameters in the annotation

```java title="ProductRepository.java"
public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query(value = """
            SELECT * FROM products
            WHERE category = :category AND price <= :maxPrice
            """, nativeQuery = true)
    List<Product> findCheap(@Param("category") String category,
                            @Param("maxPrice") BigDecimal maxPrice);

    @Query(value = "SELECT * FROM products WHERE name ILIKE :pattern",
           nativeQuery = true)
    List<Product> search(@Param("pattern") String pattern); // pass "%" + term + "%"
}
```

This is safe. The SQL text in an annotation is a compile-time constant, so there is nowhere for input to be concatenated, and `:category`, `:maxPrice` and `:pattern` become JDBC parameters. Spring Data's SpEL expressions such as `:#{#filter.category}` are also bound as parameters. Annotation-based native queries are therefore hard to get wrong; the danger is the code people write when an annotation is not flexible enough.

### Unsafe: building native SQL in code

The vulnerable pattern appears when someone needs a dynamic filter or sort, and reaches for string building in a custom repository implementation:

```java title="ProductRepositoryCustomImpl.java (vulnerable fragment)"
public List<Product> filter(String category, String sort) {
    String sql = "SELECT * FROM products WHERE category = '" + category + "'"
            + " ORDER BY " + sort;                       // both injectable
    return em.createNativeQuery(sql, Product.class).getResultList();
}
```

`category` allows the classic quote-breaking attack, and `sort` allows injection without any quote: a `sort` value of `(CASE WHEN (SELECT substring(password_hash,1,1) FROM users WHERE username='admin')='a' THEN price ELSE name END)` makes the result order reveal one character of a password hash per request. `String.format("... WHERE category = '%s'", category)` and text blocks with `.formatted(...)` are the same bug in different syntax.

The fixed version binds the value and allowlists the identifier:

```java title="ProductRepositoryCustomImpl.java (fixed fragment)"
private static final Map<String, String> SORTS =
        Map.of("price", "price", "name", "name", "newest", "created_at");

public List<Product> filter(String category, String sort) {
    String orderBy = SORTS.getOrDefault(sort, "name");  // never user text
    String sql = "SELECT * FROM products WHERE category = :category ORDER BY " + orderBy;
    return em.createNativeQuery(sql, Product.class)
            .setParameter("category", category)
            .getResultList();
}
```

### Where to look in a code review

Search a codebase for `createNativeQuery(`, `nativeQuery = true`, `JdbcTemplate` calls whose first argument is not a literal, `String.format` or `+` near `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `WHERE` or `ORDER BY`, and `.formatted(` on SQL text blocks. Static analysis tools (SpotBugs with Find Security Bugs, Semgrep, SonarQube and CodeQL all have rules for this) flag the same patterns automatically and are worth running in CI. For genuinely dynamic queries, prefer a type-safe builder (JPA Criteria API, Spring Data `Specification`, or jOOQ), which creates parameters for values automatically.

## String Concatenation in ORM Queries {#c9-orm-string-concat}

**String concatenation in ORM queries** means building the text of a JPQL or HQL query (the ORM's own query language, not SQL) by joining strings that include user input. Developers often assume an Object-Relational Mapper (ORM) makes injection impossible. It does for the queries it generates, but a query string you assemble yourself is parsed by Hibernate exactly as concatenated SQL is parsed by the database. This is often called **JPQL** or **HQL injection**.

### What it looks like

```java title="UserSearch.java (vulnerable fragment)"
String jpql = "SELECT u FROM User u WHERE u.username = '" + name + "'";
List<User> users = em.createQuery(jpql, User.class).getResultList();
```

With `name` set to `x' OR '1'='1`, the JPQL becomes `... WHERE u.username = 'x' OR '1'='1'`, and Hibernate translates that into SQL returning every user. JPQL is a smaller language than SQL, so some payloads (stacked statements, database-specific functions) are harder to express. That limits what an attacker can do; it does not make the bug safe. The attacker still controls the logic of the query, can usually traverse entity relationships to reach other data, and Hibernate passes many SQL functions through to the database.

The fix is the same as everywhere else in this lesson:

```java title="UserSearch.java (fixed fragment)"
List<User> users = em.createQuery(
        "SELECT u FROM User u WHERE u.username = :name", User.class)
    .setParameter("name", name)
    .getResultList();
```

### Dynamic queries without concatenation

Concatenation usually enters through dynamic search screens with optional filters. The JPA Criteria API, and Spring Data's `Specification` built on it, express those queries as objects, so values are always parameters:

```java title="ProductSpecs.java"
import org.springframework.data.jpa.domain.Specification;

public final class ProductSpecs {
    private ProductSpecs() {}

    public static Specification<Product> nameContains(String term) {
        return (root, query, cb) -> term == null ? null
                : cb.like(cb.lower(root.get("name")), "%" + term.toLowerCase() + "%");
    }

    public static Specification<Product> categoryIs(String category) {
        return (root, query, cb) -> category == null ? null
                : cb.equal(root.get("category"), category);
    }
}

// repository extends JpaSpecificationExecutor<Product>:
// repo.findAll(Specification.where(nameContains(q)).and(categoryIs(c)), pageable);
```

This requires a Spring Data JPA project with a `Product` entity, so it is not runnable on its own. Returning `null` from a specification means "no condition", which is how optional filters combine without string assembly. The `"%" + term + "%"` concatenation builds a *value*, which is then bound; it never becomes query text.

### Sorting in Spring Data

Spring Data's `Sort` and `Pageable` let callers sort by property names. For derived queries and the Criteria-based APIs, Spring Data resolves those names against the entity's properties and fails for unknown ones. For `@Query` methods, Spring Data JPA rejects sort expressions that look like function calls unless you deliberately use `JpaSort.unsafe(...)`. These checks have improved over Spring Data versions, and binding a raw request parameter straight to a sort property still lets users sort by any mapped field, including ones you might not want exposed (sorting by a password hash leaks information about it). Mapping allowed sort keys explicitly, as in the native-query section, is clearer and version-independent.

## In real systems

Most injection bugs in Spring applications today are found in a few places: reporting and export features built with hand-written SQL, admin tools with "advanced filter" boxes, custom repository implementations that add dynamic sorting, data-migration and batch scripts, and legacy JDBC Data Access Objects (DAOs). Teams prevent them with a combination of habits: all database access goes through a repository layer rather than ad-hoc JDBC in controllers; static analysis in CI fails builds on concatenated SQL; code review checklists single out `createNativeQuery`, `nativeQuery = true` and `ORDER BY`; and the application connects with a least-privilege database role. Operationally, a sudden rise in SQL syntax errors in logs is a classic sign of someone probing for injection and is worth alerting on. Logging full SQL with bound values should be avoided in production, since it can write passwords and personal data into logs.

## Trade-offs and alternatives

| Approach | Safe for values? | Safe for identifiers? | Notes |
|---|---|---|---|
| String concatenation | No | No | Never with any input |
| Manual escaping | Fragile | No | Database-specific; easy to forget once |
| `PreparedStatement` / named parameters | Yes | No | The default for every value |
| Allowlist of constants | n/a | Yes | Required for columns, tables, `ASC`/`DESC` |
| Criteria API / `Specification` / jOOQ | Yes | Yes, via typed paths | Verbose, but best for dynamic filters |
| Stored procedures | Only if they bind internally | Only if they quote identifiers | Dynamic SQL inside them is still injectable |
| WAF, input validation | Partial | Partial | Detection and noise reduction, not a fix |

## Common mistakes

- **Trusting values from your own database.** Leads to second-order injection. Fix: bind every value regardless of source.
- **Thinking the ORM makes you safe.** Concatenated JPQL and native SQL are still injectable. Fix: parameters everywhere, builders for dynamic queries.
- **Trying to bind a column name.** `ORDER BY ?` silently does nothing useful. Fix: allowlist identifiers.
- **Relying on escaping.** Misses numeric contexts and differs per database. Fix: use parameters.
- **Running the app as a database superuser.** Turns a small bug into full compromise. Fix: least privilege.
- **Using `String.format` because "it's not `+`".** Same string building. Fix: parameters.

## Interview perspective

**"What is SQL injection and how do you prevent it in Java?"** Explain that concatenation lets input change the statement's grammar, then say parameterized queries (`PreparedStatement`, JPA `:name` parameters, derived queries) keep structure and values separate. Strong candidates explain *why*: the statement is parsed before the values are bound.

**"Does using Hibernate make SQL injection impossible?"** No: native queries and concatenated JPQL are injectable. Mention `Specification` or Criteria for dynamic queries.

**"How do you handle a user-selected sort column?"** Placeholders cannot bind identifiers; map allowed keys to constant column names.

**Follow-ups:** second-order injection and why scanners miss it; whether stored procedures are automatically safe (no, not if they build dynamic SQL); what least privilege buys you; NoSQL injection as the same idea in another query language (for example MongoDB operators such as `$ne` smuggled through JSON input).

## Practice

1. Rewrite `Inject.java` so `unsafeLogin` is replaced by a method that returns a SQL string with `?` placeholders plus a list of values, and print both for the three inputs.
2. Find every `createNativeQuery` and `nativeQuery = true` in a project you work on and classify each as safe or unsafe.
3. Design an allowlisted sort for a `/products?sort=price,desc` endpoint that supports up to two sort keys.

```quiz
Q: Why does a PreparedStatement prevent the input `admin' --` from changing the query?
- [ ] The driver deletes quotes and comment markers from the input
- [x] The statement's structure is fixed before the value is bound, so the value can only fill a value slot
- [ ] The database rejects inputs that contain SQL keywords
- [ ] Prepared statements run with fewer privileges than normal statements
> With server-side preparation the SQL is parsed into a tree with typed slots before any value arrives; the value is never parsed as grammar. Nothing is deleted, so the database looks for a user literally named admin' --. Filtering keywords would break legitimate data and is not how binding works.
```

```quiz
Q: A registration endpoint inserts usernames with a PreparedStatement. A nightly job concatenates stored usernames into an UPDATE. What is the vulnerability?
- [ ] None, because the data was inserted safely
- [ ] Reflected XSS
- [x] Second-order SQL injection
- [ ] CSRF against the batch job
> The payload is stored intact by the safe insert and executed when the job concatenates it into new SQL. Safe storage does not make data safe to splice into queries; every query must bind its values.
```

```quiz
Q: A Spring Data repository needs a user-chosen sort column in a native query. What is the safe approach?
- [ ] Bind the column with ORDER BY :sort
- [ ] Escape quotes in the sort parameter before concatenating it
- [x] Map the user's choice to a fixed set of column names defined in code and concatenate only those
- [ ] Wrap the query in a stored procedure
> Parameters can only stand for values, so ORDER BY :sort sorts by a constant. Escaping does not help because an ORDER BY payload needs no quotes. An allowlist ensures only program constants reach the SQL text.
```

## Quick revision {#quick-revision}

- SQLi: input spliced into SQL text changes the statement's structure; data becomes code.
- Classic payloads: `' --` comments out checks; `' OR '1'='1` makes a condition always true; `UNION SELECT` reads other tables; blind and time-based probes infer data.
- Escaping is fragile and fails in numeric and `ORDER BY` contexts.
- Fix: parameterized queries (`?`, `:name`), `JdbcTemplate`, JPA `setParameter`, derived queries; statement parsed before values bound.
- Parameters bind values only; identifiers and `ASC`/`DESC` need allowlists of constants.
- `IN` lists need one placeholder per element or array parameters; `LIKE` wildcards in bound values still apply.
- Second-order: payload stored safely, executed later by concatenation; bind every value whatever its source; dynamic SQL inside stored procedures is injectable too.
- Native queries: `@Query(nativeQuery = true)` with `:params` is safe; `createNativeQuery` with `+` or `String.format` is not.
- JPQL/HQL concatenation is injectable; use parameters, Criteria API or `Specification`.
- Defence in depth: least-privilege DB role, static analysis in CI, alert on syntax-error spikes; WAF is not a fix.

## Key takeaways {#key-takeaways}

- SQL injection is a structural problem: the database cannot tell which characters were meant as data once they are in the SQL text.
- Parameterized queries solve it by keeping structure and values in separate channels; use them for every value.
- "Trusted" data from your own database, queue or config is still a value and still needs binding.
- ORMs protect the queries they generate, not native SQL or JPQL you assemble yourself.
- What cannot be a parameter (columns, tables, sort direction) must come from an allowlist in code.
- Least privilege and static analysis limit and catch the bugs that slip through.
