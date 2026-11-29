---
summary: Before you can write useful queries you need the grammar of SQL itself — how names, keywords and literals are spelled, which data types PostgreSQL offers for numbers, text, booleans and time, how NULL changes the meaning of every comparison, and how operators, casts and precedence combine into expressions. This lesson builds that grammar so later lessons on filtering, joins and aggregation rest on solid ground.
difficulty: beginner
minutes: 75
objectives:
  - Explain how PostgreSQL folds and quotes identifiers, and write string literals with correct quoting
  - Choose between integer, numeric, floating-point, boolean and character types for a column and justify the choice
  - Compare timestamp and timestamptz and predict what each stores and displays across time zones
  - Evaluate expressions involving NULL using three-valued logic, including AND, OR, NOT and NOT IN
  - Predict the result of arithmetic, concatenation and cast expressions, including integer division and failed casts
  - Apply operator precedence rules and add parentheses where the default grouping would be wrong
---

## Introduction

SQL looks friendly: `SELECT name FROM users WHERE age > 30` reads almost like English. That friendliness hides a precise grammar, and most beginner bugs in SQL come from not knowing it. A column created as `"UserName"` cannot be found as `username`. `7 / 2` returns `3`, not `3.5`. A `WHERE` clause written as `status <> 'done'` silently skips every row whose status is `NULL`. A timestamp stored without a time zone shifts by hours when a server moves region. None of these produce an error; they produce wrong answers.

This lesson teaches the building blocks every query is made of, using **PostgreSQL 16** as the concrete dialect. The SQL standard defines most of what follows, and other databases behave similarly, but they differ in details (MySQL, for instance, folds identifiers differently and treats `||` as logical OR by default), so where PostgreSQL goes its own way the lesson says so.

The order follows how you read a statement. First the **lexical** layer: how a statement is split into identifiers, keywords, literals and comments. Then **data types**: what kinds of values a column or expression can hold. Then **NULL**, which needs its own section because it changes the logic of everything after it. Finally **expressions**: operators, concatenation, casts and the precedence rules that decide how they group.

The SQL in this lesson was written against the PostgreSQL 16 documentation. The outputs are shown in the format `psql` prints them, but no database was available while writing, so treat them as what the documented behaviour produces and run them yourself in [[c7-psql]].

## Before you start

- [[c7-relational-foundations]] — what tables, rows and columns are, and what PostgreSQL is. This lesson assumes you know a query reads rows from a table.
- [[c7-psql]] — the command-line client used for the examples; any SQL client works.
- [[c1-primitives]] — helpful but optional: Java's `int`, `long`, `double` and `boolean` map closely to the SQL types here, and the comparisons point out where they differ.

## The intuition

Think of a SQL statement as a sentence in a strict language. The **tokens** are its words: keywords such as `SELECT` are the grammar words, identifiers such as `users` are the nouns you made up, and literals such as `30` or `'Alice'` are values written out directly. **Types** are like units: you can add metres to metres, but adding a date to a person's name makes no sense, so the database checks types before running anything. **Operators** combine values into larger values, and **precedence** is the punctuation you did not write, deciding which pieces bind together first.

Then there is **NULL**, which has no good analogy in everyday arithmetic. It means "unknown". If you do not know someone's age, you also do not know whether it is greater than 30. SQL takes that idea seriously, which is why its logic has three outcomes — true, false and unknown — rather than two.

## Identifiers, Keywords & Quoting {#c7-identifiers-keywords}

Every SQL statement is made of tokens. Two kinds look alike but behave differently. **Keywords** are words with a fixed meaning in the language: `SELECT`, `FROM`, `WHERE`, `CREATE`, `TABLE`. **Identifiers** are names you choose for tables, columns, schemas, indexes and other objects: `users`, `created_at`, `order_items`. In `SELECT email FROM users`, `SELECT` and `FROM` are keywords, and `email` and `users` are identifiers.

### Case folding

Keywords are case-insensitive: `select`, `SELECT` and `SeLeCt` are identical. Most teams write keywords in upper case and identifiers in lower case purely for readability.

Unquoted identifiers are case-insensitive too, but in a specific way: PostgreSQL **folds unquoted identifiers to lower case** before looking them up. Writing `CREATE TABLE Users (...)` creates a table literally named `users`, and `SELECT * FROM USERS` then finds it, because `USERS` is also folded to `users`. (The SQL standard says to fold to upper case; PostgreSQL deliberately folds to lower case. Oracle follows the standard, which is one reason SQL ported between them can break.)

### Quoted identifiers

Wrapping a name in **double quotes** makes it a **quoted identifier**. Quoting does two things: it preserves case exactly, and it allows characters and words that would otherwise be illegal, such as spaces or reserved keywords.

```sql
CREATE TABLE "UserAccounts" ("First Name" text, "order" int);

SELECT "First Name", "order" FROM "UserAccounts";   -- works
SELECT first_name FROM UserAccounts;                -- fails
```

```output
ERROR:  relation "useraccounts" does not exist
```

The second query fails because the unquoted `UserAccounts` folds to `useraccounts`, but the table's name is `UserAccounts` with capitals. Once you create an object with a quoted mixed-case name, **every** reference to it must be quoted forever. This trap often arrives through tools: an ORM or a migration generator that quotes names such as `"createdAt"` forces anyone writing SQL by hand to quote them too. The usual convention avoids the problem entirely: use lower-case `snake_case` names and never quote them.

A literal double quote inside a quoted identifier is written by doubling it: `"say ""hi"""` is the name `say "hi"`.

### Reserved and non-reserved keywords

Some keywords are **reserved**: they cannot be used as an unquoted identifier because the parser would be unable to tell what you meant. `SELECT`, `FROM`, `WHERE`, `ORDER`, `GROUP`, `USER`, `TABLE` and `CHECK` are reserved in PostgreSQL. Many others, such as `name`, `text`, `data` and `value`, are **non-reserved**: PostgreSQL treats them as keywords only where the grammar needs to, so `CREATE TABLE t (name text, value int)` works. The full list, with the status in PostgreSQL and in each SQL standard, is the "SQL Key Words" appendix of the PostgreSQL manual.

The practical rule is to avoid naming a column `order`, `user` or `group`. A table called `user` is a classic mistake: `SELECT * FROM user` is a syntax error, and the related `SELECT user` is valid but returns the current database role name, not your table.

### Length limit

Identifiers are limited to **63 bytes** (the compile-time constant `NAMEDATALEN` is 64, including a terminator). A longer name is not rejected; it is silently truncated with a `NOTICE`. This matters for generated names such as long constraint or index names, where two names that differ only after byte 63 collide.

### String literals are not identifiers

Single quotes and double quotes are not interchangeable in SQL. **Single quotes make a string constant**; double quotes make an identifier.

```sql
SELECT 'Alice' AS name;     -- a string value
SELECT "Alice" AS name;     -- looks for a column called Alice
```

```output
 name
-------
 Alice
(1 row)

ERROR:  column "Alice" does not exist
```

Developers coming from JavaScript or Java, where double quotes mean a string, hit this error constantly. A single quote inside a string literal is written by doubling it: `'it''s'` is the text `it's`. PostgreSQL offers two other forms. An **escape string** starts with `E` and allows C-style backslash escapes: `E'line1\nline2'` contains a newline. In a plain `'...'` string, a backslash is an ordinary character (true since PostgreSQL 9.1, when `standard_conforming_strings` became on by default). A **dollar-quoted string** wraps text between `$$` markers (or `$tag$ ... $tag$`) and needs no escaping at all, which is why function bodies are usually written that way:

```sql
SELECT $$it's "quoted" and \ fine$$ AS s;
```

```output
              s
-----------------------------
 it's "quoted" and \ fine
(1 row)
```

None of these replace **bind parameters** when values come from users. Building SQL by gluing user input into a string literal is how SQL injection happens; [[c7-bind-parameters]] covers the safe way.

## Statements, Semicolons & Comments {#c7-comments-semicolons}

A **statement** is one complete command: a `SELECT`, an `INSERT`, a `CREATE TABLE`. A **semicolon** ends a statement. SQL does not care about line breaks or indentation, so a statement can span many lines and two statements can share a line:

```sql
SELECT 1; SELECT
  2
;
```

That is two statements. Whitespace exists only to separate tokens and make queries readable.

Whether you strictly need the semicolon depends on who is sending the SQL. In `psql`, the semicolon is how the client knows you have finished typing: press Enter without one and `psql` shows a continuation prompt (`postgres-#` instead of `postgres=#`) and waits. In a script run with `psql -f`, it separates the statements. When an application sends a single statement through a driver such as JDBC, a trailing semicolon is optional and is usually left off. Sending several semicolon-separated statements in one call works through PostgreSQL's simple query protocol but not when the statement is prepared with parameters, which is one more reason applications send one statement at a time.

A semicolon inside a string literal or a comment does not end anything, because the lexer has already classified those characters as part of the literal or comment. `psql` understands this too: `SELECT 'a;b';` is one statement.

### Comments

SQL has two comment styles. A **line comment** starts with `--` and runs to the end of the line. A **block comment** sits between `/*` and `*/` and can span lines.

```sql
-- Active customers who ordered this year
SELECT id, email
FROM customers
WHERE active   /* soft-deleted rows have active = false */
  AND last_order_at >= DATE '2024-01-01';
```

Unlike C and Java, PostgreSQL follows the SQL standard in allowing **nested block comments**: `/* outer /* inner */ still a comment */` is a single comment. That makes it safe to comment out a block of SQL that already contains a block comment. Comments are stripped before parsing, so they cost nothing at execution time.

Comments describe *why*, as in code: why a filter exists, why a join is a `LEFT JOIN`. For describing what a table or column means, PostgreSQL also has the `COMMENT ON` statement (`COMMENT ON COLUMN customers.active IS 'false = soft-deleted'`), which stores the text in the catalog where tools such as `psql`'s `\d+` display it. That is part of schema design, covered in [[c7-ddl]].

## Numeric, Boolean & Character Types {#c7-scalar-types}

Every column, and every expression, has a **data type**. The type decides which values are allowed, how much space they take, and which operators apply. PostgreSQL checks types when it parses and plans a query, so `'abc' + 1` fails before any row is read. A **scalar type** holds a single value — one number, one string, one boolean — as opposed to composite types such as arrays or JSON documents, which [[c7-postgresql-types]] covers.

### Integers

| Type | Alias | Size | Range |
|---|---|---|---|
| `smallint` | `int2` | 2 bytes | −32,768 to 32,767 |
| `integer` | `int`, `int4` | 4 bytes | about ±2.1 billion |
| `bigint` | `int8` | 8 bytes | about ±9.2 × 10¹⁸ |

These match Java's `short`, `int` and `long`, with one important difference: **SQL integers do not wrap around on overflow**. Java's `Integer.MAX_VALUE + 1` silently becomes a large negative number; PostgreSQL raises an error.

```sql
SELECT 2147483647 + 1;          -- both operands are integer
SELECT 2147483647::bigint + 1;  -- bigint arithmetic
```

```output
ERROR:  integer out of range

  ?column?
------------
 2147483648
(1 row)
```

Choose `integer` for counts and quantities that will comfortably fit, and `bigint` for primary keys of tables that may grow large and for anything counting events. Running out of `integer` ids on a busy table is a real production incident, and changing a key column's type later rewrites the whole table. The two-byte saving of `smallint` is rarely worth the risk.

### Exact decimals: numeric

`numeric(p, s)` (also spelled `decimal`) stores an **exact** decimal number with up to `p` significant digits, `s` of them after the decimal point. `numeric(10, 2)` holds values up to 99,999,999.99. Values with more fractional digits are rounded to `s` places on insert; values with too many integer digits are rejected with `numeric field overflow`. Plain `numeric` with no precision stores any value exactly up to a very large implementation limit.

Exactness is the point. Use `numeric` for **money** and anything else where `0.10 + 0.20` must equal `0.30`. It is slower than integer or floating-point arithmetic because it is done in software, digit group by digit group, but for business data that cost almost never matters. It is the SQL counterpart of Java's `BigDecimal`, and JDBC maps the two to each other. (PostgreSQL also has a `money` type; its formatting depends on the `lc_monetary` locale setting, and the documentation and community generally recommend `numeric` instead.)

### Floating point

`real` (4 bytes, about 6 decimal digits of precision) and `double precision` (8 bytes, about 15 digits) are IEEE 754 binary floating-point numbers, exactly like Java's `float` and `double`. They are fast and cover a huge range, but they cannot represent most decimal fractions exactly:

```sql
SELECT 0.1::double precision + 0.2::double precision AS float_sum,
       0.1 + 0.2                                     AS numeric_sum;
```

```output
      float_sum      | numeric_sum
---------------------+-------------
 0.30000000000000004 |         0.3
(1 row)
```

The second column is exact because a literal such as `0.1` is typed `numeric` by default. (Since PostgreSQL 12, floating-point values are printed with the shortest digits that round-trip exactly, which is why the error is visible; older versions rounded the output and hid it.) Floating point also has the special values `'Infinity'`, `'-Infinity'` and `'NaN'`, and PostgreSQL treats `NaN` as equal to itself and greater than every other value so that sorting and indexing work. Use floating point for measurements and scientific data where tiny relative errors are acceptable; never for money.

### Boolean

`boolean` holds `true`, `false` or `NULL`. On input PostgreSQL accepts several spellings — `'t'`, `'yes'`, `'on'`, `'1'` for true and their opposites for false — but write `true` and `false` in your own SQL. `psql` displays booleans as `t` and `f`.

A boolean column can be used directly as a condition: `WHERE active` means `WHERE active = true`, and `WHERE NOT active` means `WHERE active = false`. Neither form matches rows where `active` is `NULL`, for reasons the NULL section explains. If a boolean must always be known, declare it `NOT NULL` with a default.

### Character types

| Type | Meaning |
|---|---|
| `text` | Any length |
| `varchar(n)` | Up to `n` characters; longer values are an error |
| `varchar` | Without `n`, the same as `text` |
| `char(n)` | Exactly `n` characters, padded with spaces |

Lengths count **characters**, not bytes, so `varchar(5)` holds `'héllo'` even though `é` takes two bytes in UTF-8.

A frequent surprise for people coming from other databases: in PostgreSQL there is **no performance difference** between `text`, `varchar` and `varchar(n)`. They share the same storage format; the only extra work for `varchar(n)` is checking the length. The manual's own advice is to use `text` or `varchar` and add a length limit only when the limit is a real business rule, such as a two-letter country code. A `CHECK` constraint expresses such a rule just as well and is easier to change later.

`char(n)` is the odd one out. It pads values with spaces to length `n`, and those padding spaces are treated as insignificant when comparing two `char` values, which leads to confusing results when they are mixed with `text`. There is almost never a reason to use it.

Exceeding a `varchar(n)` limit raises `value too long for type character varying(n)`. There is one standard-mandated exception: if the extra characters are all spaces, they are trimmed silently instead of raising the error.

## DATE, TIME, TIMESTAMP & INTERVAL {#c7-date-time-types}

Times and dates are where application bugs hide, so it pays to know exactly what each type stores. PostgreSQL has four main kinds:

| Type | Stores | Example literal |
|---|---|---|
| `date` | A calendar day | `DATE '2024-03-10'` |
| `time` | A time of day, no date | `TIME '14:30:00'` |
| `timestamp` | A date and a time, no time zone | `TIMESTAMP '2024-03-10 14:30:00'` |
| `timestamptz` | An absolute instant | `TIMESTAMPTZ '2024-03-10 14:30:00+00'` |
| `interval` | A span of time | `INTERVAL '2 hours 30 minutes'` |

`timestamp` is short for `timestamp without time zone`, and `timestamptz` is PostgreSQL's abbreviation for `timestamp with time zone`. The difference between those two is large enough to have its own section below.

### Writing date and time values

Use the **ISO 8601** format, `YYYY-MM-DD` for dates and `YYYY-MM-DD HH:MM:SS` for timestamps. It is unambiguous whatever the server's `DateStyle` setting, whereas `03/04/2024` could be March 4 or April 3 depending on that setting. The syntax `DATE '2024-03-10'` is a **typed literal**: a string constant with its type written in front of it. Timestamps have microsecond resolution, and `timestamp(0)` or `timestamp(3)` rounds to whole seconds or milliseconds.

A few special input strings are useful: `'today'`, `'tomorrow'`, `'epoch'` (1970-01-01 00:00:00 UTC) and `'infinity'`. For the current moment, use the functions `now()` (a `timestamptz`), `current_date` and `current_timestamp`. `now()` returns the start time of the current **transaction**, so it gives the same value for every row in one statement and every statement in one transaction; `clock_timestamp()` gives the actual wall-clock time and changes even within a statement.

### Date and interval arithmetic

Subtracting two dates gives an integer number of days. Adding an integer to a date adds days. Subtracting two timestamps gives an `interval`. Adding an interval to a timestamp moves it.

```sql
SELECT DATE '2024-03-10' - DATE '2024-01-01'          AS days_between,
       DATE '2024-03-10' + 7                          AS week_later,
       TIMESTAMP '2024-03-10 18:00' - TIMESTAMP '2024-03-10 09:30' AS worked,
       TIMESTAMP '2024-01-31' + INTERVAL '1 month'    AS month_later;
```

```output
 days_between | week_later |  worked  |     month_later
--------------+------------+----------+---------------------
           69 | 2024-03-17 | 08:30:00 | 2024-02-29 00:00:00
(1 row)
```

The last column shows how intervals really work. An `interval` keeps **months, days and microseconds as three separate fields**, because a month is not a fixed number of days and (across a daylight-saving change) a day is not always 24 hours. Adding one month to January 31 moves the month field forward and, since February 2024 has no 31st, clamps to the last day of February. That also means `+ INTERVAL '1 month'` then `- INTERVAL '1 month'` does not always return to the start: February 29 minus one month is January 29.

`time` on its own is rarely what you want for events, because it has no date; it suits recurring things such as a shop's opening hour. There is also `time with time zone`, which the PostgreSQL manual itself discourages, since a time zone offset is meaningless without a date to say whether daylight saving applies.

Functions for extracting and truncating parts of dates (`extract`, `date_trunc`, `age`) are covered in [[c7-date-functions]].

## timestamp vs timestamptz {#c7-timestamp-time-zone}

PostgreSQL has two types for "a date and a time", and choosing the wrong one is one of the most common schema mistakes. The names suggest that `timestamptz` stores a time zone. It does not. The real difference is what the value *means*.

A **`timestamp`** (without time zone) is a wall-clock reading: "10 March 2024, 09:00". It does not say where. 09:00 in Tokyo and 09:00 in London are different moments, and the type cannot tell them apart. PostgreSQL stores exactly the digits you gave it and returns them unchanged, whatever the session's time zone.

A **`timestamptz`** is an absolute **instant** on the global timeline. On input, PostgreSQL converts the value to UTC (using the offset you supplied, or the session's `TimeZone` setting if you supplied none) and stores that UTC instant — 8 bytes, the same size as `timestamp`. The original offset is thrown away. On output, it converts the instant to the **session's** `TimeZone` for display.

```sql
SET TimeZone = 'UTC';
CREATE TEMP TABLE events (naive timestamp, aware timestamptz);
INSERT INTO events VALUES ('2024-03-10 12:00:00', '2024-03-10 12:00:00');

SET TimeZone = 'America/New_York';
SELECT naive, aware FROM events;

SET TimeZone = 'Asia/Kolkata';
SELECT naive, aware FROM events;
```

```output
        naive        |         aware
---------------------+------------------------
 2024-03-10 12:00:00 | 2024-03-10 08:00:00-04
(1 row)

        naive        |         aware
---------------------+------------------------
 2024-03-10 12:00:00 | 2024-03-10 17:30:00+05:30
(1 row)
```

Walk through it. Both values were inserted while the session was in UTC, so the `timestamptz` was stored as the instant 12:00 UTC. The `timestamp` was stored as the digits `12:00` with no meaning attached. Viewed from New York, the `timestamptz` is shown as 08:00 with offset `-04` (daylight saving began in the US at 02:00 that same morning, so the offset is −4 rather than −5); viewed from Kolkata it is 17:30 at `+05:30`. All three displays name the **same moment**. The `timestamp` column shows `12:00` every time, because it never was a moment — just digits.

### Converting with AT TIME ZONE

The `AT TIME ZONE` operator converts between the two, and it goes in opposite directions depending on its input:

- `timestamptz AT TIME ZONE 'Asia/Tokyo'` answers "what did the wall clock in Tokyo show at this instant?" and returns a `timestamp`.
- `timestamp AT TIME ZONE 'Asia/Tokyo'` answers "if this wall-clock reading was taken in Tokyo, which instant was it?" and returns a `timestamptz`.

```sql
SET TimeZone = 'UTC';
SELECT TIMESTAMPTZ '2024-03-10 12:00:00+00' AT TIME ZONE 'Asia/Tokyo' AS tokyo_clock,
       TIMESTAMP   '2024-03-10 12:00:00'    AT TIME ZONE 'Asia/Tokyo' AS instant;
```

```output
     tokyo_clock     |        instant
---------------------+------------------------
 2024-03-10 21:00:00 | 2024-03-10 03:00:00+00
(1 row)
```

Use full IANA zone names such as `Europe/Berlin` rather than abbreviations or fixed offsets: a name knows the daylight-saving rules for every date, while `+01` does not. One more trap: in POSIX-style strings such as `'UTC+5'`, the sign is inverted relative to ISO 8601, meaning five hours *west* of Greenwich. Named zones avoid that confusion.

### Which one to use

For recording **when something happened** — created, paid, shipped, logged in — use `timestamptz`. It means the same thing whatever the server, the client or the session time zone, and comparisons and sorting across users in different countries are correct. Most guidance, including the PostgreSQL community wiki's "Don't Do This" page, says to default to `timestamptz`.

`timestamp` without time zone fits values that genuinely are wall-clock readings independent of place: "the store opens at 09:00 local time on 1 April", or a future appointment whose instant should follow the local clock even if the region's daylight-saving rules change before then. In that case you usually store the zone name in a separate column too.

In Java, `timestamptz` maps naturally to `java.time.OffsetDateTime` or `Instant`, and `timestamp` to `LocalDateTime`; the PostgreSQL JDBC driver supports `OffsetDateTime` and `LocalDateTime` directly through `getObject(column, Class)`. Keeping the JVM, the database session and the column type in agreement is the subject of later lessons on JDBC.

## NULL & Three-Valued Logic {#c7-null-three-valued-logic}

**NULL** is SQL's marker for a missing or unknown value. It is not zero, not an empty string and not `false`. A customer whose phone number is `NULL` is a customer whose phone number we do not know; a customer whose phone number is `''` is one we know has no phone number, or at least one whose record says so.

Because NULL means "unknown", any comparison involving it is also unknown. Is an unknown age greater than 30? Unknown. Is an unknown value equal to another unknown value? Also unknown — they might be the same, they might not. SQL represents this third outcome with the truth value **UNKNOWN**, which for a boolean expression is the same thing as a boolean `NULL`. Logic with true, false and unknown is called **three-valued logic**.

```sql
SELECT NULL = NULL      AS eq,
       NULL <> 1        AS ne,
       NULL + 5         AS plus,
       NULL IS NULL     AS is_null;
```

```output
 eq | ne | plus | is_null
----+----+------+---------
    |    |      | t
(1 row)
```

The empty cells are NULLs: `psql` displays NULL as nothing by default (`\pset null '∅'` makes it visible). Comparing with NULL gives NULL, arithmetic with NULL gives NULL, and only the special predicate `IS NULL` gives a definite answer.

### WHERE keeps only true

The rule that turns three-valued logic into real bugs is this: **`WHERE` (and `JOIN ... ON` and `HAVING`) keep a row only if the condition is true**. Rows where it is false *or unknown* are dropped. Consider a `tasks` table:

| id | status |
|---|---|
| 1 | `'done'` |
| 2 | `'open'` |
| 3 | `NULL` |

```sql
SELECT id FROM tasks WHERE status = 'done';   -- 1
SELECT id FROM tasks WHERE status <> 'done';  -- 2
```

Two queries that look like complements together return only two of the three rows. For row 3, `NULL <> 'done'` is unknown, so it is dropped from the second query too. If you mean "everything not done, including unknown", say so: `WHERE status <> 'done' OR status IS NULL`, or use the null-safe comparison below. (A `CHECK` constraint behaves the other way round: it rejects a row only if the condition is *false*, so unknown passes. That asymmetry is why `CHECK (price > 0)` still allows a NULL price unless the column is also `NOT NULL`.)

### Testing for NULL

Never write `= NULL`; it is always unknown and matches nothing. Use **`IS NULL`** and **`IS NOT NULL`**. For comparing two values where either might be NULL, PostgreSQL supports the standard **`IS DISTINCT FROM`** and **`IS NOT DISTINCT FROM`**, which treat NULL as an ordinary comparable value:

| a | b | `a = b` | `a IS NOT DISTINCT FROM b` |
|---|---|---|---|
| 1 | 1 | true | true |
| 1 | 2 | false | false |
| 1 | NULL | NULL | false |
| NULL | NULL | NULL | true |

`IS DISTINCT FROM` is the tool for "has this value changed?" checks, such as in a trigger comparing an old and new row. These predicates get fuller treatment in [[c7-is-null]], and replacing NULL with a default value using `COALESCE` is covered in [[c7-coalesce-nullif]].

### Where NULLs come from

NULLs are not only in stored data. An outer join produces NULLs for the missing side; aggregates such as `SUM` and `MAX` over zero rows return NULL; a scalar subquery that finds no row returns NULL. Aggregates also *ignore* NULL inputs, so `AVG(rating)` averages only the known ratings — see [[c7-aggregate-null]]. The defensive habit is to declare columns `NOT NULL` unless a missing value is genuinely meaningful, so that three-valued logic only appears where you planned for it.

The truth tables for combining unknown with `AND`, `OR` and `NOT` are in the logical-operator sections below, and they explain the most famous NULL trap of all, `NOT IN`.

## SQL Operators {#c7-sql-operators}

An **operator** is a symbol or keyword that combines one or two values into a new value: `+`, `=`, `AND`, `||`. An **expression** is anything that produces a value — a literal, a column reference, a function call, or operators applied to other expressions. Expressions appear in the `SELECT` list (to compute output columns), in `WHERE` (to filter), in `ORDER BY`, in `CHECK` constraints, and in `DEFAULT` clauses.

SQL operators fall into a few families, each covered in its own section:

| Family | Examples | Result type |
|---|---|---|
| Arithmetic | `+ - * / % ^` | Number (or date/interval) |
| Comparison | `= <> < > <= >=` | Boolean |
| Logical | `AND OR NOT` | Boolean |
| String | `\|\|`, `LIKE`, `ILIKE` | Text or boolean |
| Type | `::`, `CAST` | The target type |
| Special predicates | `IS NULL`, `BETWEEN`, `IN`, `IS DISTINCT FROM` | Boolean |

In PostgreSQL, operators are not fixed syntax built into the parser for each type. Each operator is a catalog entry linking a symbol and operand types to a function. `+` for `integer` and `+` for `numeric` are different entries, which is how the same symbol can work on numbers, dates and intervals, and how extensions add new operators (such as `@>` for JSON containment). When you write `a + b`, the parser looks at the types of `a` and `b` and picks the matching operator, applying implicit casts if no exact match exists. If none fits, you get an error such as `operator does not exist: text + integer`. That type-driven resolution is why the cast section matters.

Some operator-like constructs are written with keywords: `BETWEEN`, `IN`, `LIKE`, `IS NULL`. They are taught where they are used, in [[c7-filtering]], [[c7-between]], [[c7-in-not-in]] and [[c7-like-ilike]]. Here we cover the core families and how they combine.

## Arithmetic & Comparison Operators {#c7-arithmetic-comparison}

**Arithmetic operators** compute numbers; **comparison operators** compare two values and produce a boolean. Both behave like their counterparts in Java, with a few differences that matter.

### Arithmetic

| Operator | Meaning | Example | Result |
|---|---|---|---|
| `+` `-` `*` | Add, subtract, multiply | `2 * 3 + 1` | `7` |
| `/` | Divide | `7 / 2` | `3` |
| `%` | Remainder (modulo) | `7 % 3` | `1` |
| `^` | Exponent | `2 ^ 10` | `1024` |
| `@` | Absolute value | `@ -5` | `5` |

The result type follows the operand types. **Integer divided by integer is integer division**, truncating toward zero: `7 / 2` is `3`, and `-7 / 2` is `-3`. This trips up anyone computing a ratio:

```sql
SELECT 1 / 3              AS int_div,
       1.0 / 3            AS numeric_div,
       1 / 3::numeric     AS cast_div,
       round(100.0 * 7 / 9, 1) AS percent;
```

```output
 int_div |      numeric_div       |        cast_div        | percent
---------+------------------------+------------------------+---------
       0 | 0.33333333333333333333 | 0.33333333333333333333 |    77.8
(1 row)
```

If either operand is `numeric`, the division is done in `numeric`, so writing `1.0` or casting one side fixes it. A typical real case is `count(*) FILTER (...) / count(*)`, which is always 0 or 1 until one side is cast. In `percent`, multiplying by `100.0` first makes the whole expression `numeric`.

Dividing by zero raises `division by zero` for integers and `numeric`; for floating point it does too (unlike Java, which returns `Infinity`). Integer overflow raises an error, as shown in the types section. Note that `^` is exponentiation, not bitwise XOR as in Java or C (PostgreSQL's bitwise XOR is `#`), and that it evaluates left to right: `2 ^ 3 ^ 2` is `(2 ^ 3) ^ 2 = 64`, unlike mathematics, where exponents group from the right.

Arithmetic also works on dates and times, as the date section showed: `date + integer`, `timestamp - timestamp`, `timestamptz + interval`, `interval * 2`.

### Comparison

| Operator | Meaning |
|---|---|
| `=` | Equal (a single `=`, not `==`) |
| `<>` or `!=` | Not equal (`<>` is the standard spelling; PostgreSQL treats `!=` as an alias) |
| `<` `>` `<=` `>=` | Ordering |

Comparisons work on any type with an ordering: numbers compare numerically, text by the column's **collation** (the language-specific sort rules, so `'a' < 'B'` may be true or false depending on it), dates and timestamps chronologically, booleans with `false < true`. Comparing values of incompatible types is an error, not a silent conversion: `WHERE id = 'abc'` on an integer column fails with `invalid input syntax for type integer`.

Comparisons return a boolean, which is itself a value you can select: `SELECT price > 100 AS expensive FROM products` produces a column of `t` and `f`. And they all return NULL when either side is NULL, as the previous section explained.

There are no chained comparisons: `1 < x < 10` does not mean what it means in mathematics or Python. It parses as `(1 < x) < 10`, comparing a boolean with an integer, and fails. Write `x > 1 AND x < 10`, or `x BETWEEN 2 AND 9` for an inclusive range — see [[c7-between]].

## AND, OR & NOT {#c7-logical-operators}

The **logical operators** `AND`, `OR` and `NOT` combine boolean values. They are how a `WHERE` clause expresses several conditions at once: "active customers in Germany who have not ordered this year". In two-valued logic they behave as in any programming language; in SQL they must also handle UNKNOWN, the truth value that NULL comparisons produce.

The rule that defines all three tables below is consistent: **treat UNKNOWN as "could be either true or false", and if the answer is the same in both cases, return it; otherwise return UNKNOWN**. Each operator is taught in its own section with its truth table.

Two further facts apply to all three. First, PostgreSQL does **not promise left-to-right short-circuit evaluation**. In Java, `x != null && x.isValid()` relies on `&&` stopping early. In SQL, the planner may evaluate the parts of a `WHERE` clause in any order it estimates is cheapest, so `WHERE y <> 0 AND x / y > 1` can still raise `division by zero`. When order matters for safety, use a `CASE` expression, whose branches are evaluated in order (with some documented exceptions for constant subexpressions) — see [[c7-case]] — or rewrite the expression, for example `x / NULLIF(y, 0) > 1`.

Second, `NOT` binds more tightly than `AND`, and `AND` more tightly than `OR`. That precedence produces one of the most common logic bugs in SQL, covered in [[c7-operator-precedence]].

### AND {#c7-and}

**`AND`** returns true when both of its operands are true. It is the operator for narrowing a result: each added `AND` condition can only remove rows.

| `AND` | true | false | unknown |
|---|---|---|---|
| **true** | true | false | unknown |
| **false** | false | false | false |
| **unknown** | unknown | false | unknown |

The interesting row is the last one. `unknown AND false` is false because, whatever the unknown value is, a false operand makes the whole thing false. `unknown AND true` is unknown because the answer depends on the unknown value.

```sql
SELECT (NULL > 1) AND false AS a,
       (NULL > 1) AND true  AS b;
```

```output
 a | b
---+---
 f |
(1 row)
```

In a `WHERE` clause, unknown and false behave the same (the row is dropped), so for filtering `AND` works as you would expect. The difference shows up when the result is negated or stored. For example, given `WHERE NOT (discount > 0 AND active)`, a row with a NULL `discount` and `active = true` gives `NOT (unknown AND true)` = `NOT unknown` = unknown, so the row is excluded, though a reader might expect it to appear.

A practical habit: when a query has several `AND`ed conditions, put each on its own line. It keeps the logic readable and makes it easy to comment one out while debugging.

### OR {#c7-or}

**`OR`** returns true when at least one of its operands is true. It widens a result: each `OR` branch can only add rows.

| `OR` | true | false | unknown |
|---|---|---|---|
| **true** | true | true | true |
| **false** | true | false | unknown |
| **unknown** | true | unknown | unknown |

Here a true operand decides the result: `unknown OR true` is true because the result is true whatever the unknown value is. `unknown OR false` stays unknown. This is what makes the earlier fix for missing statuses work:

```sql
-- Rows with status 'open' or NULL; row 1 ('done') is the only one excluded
SELECT id FROM tasks WHERE status <> 'done' OR status IS NULL;
```

For row 3, `status <> 'done'` is unknown but `status IS NULL` is true, so the whole condition is true.

Several `OR`s comparing one column to constants, as in `WHERE country = 'DE' OR country = 'FR' OR country = 'IT'`, are clearer written as `WHERE country IN ('DE', 'FR', 'IT')`, which means the same thing. That equivalence is exactly what makes `NOT IN` dangerous, as the next section shows.

`OR` can also affect performance: an index on each column can serve `a = 1 AND b = 2` in several ways, but `a = 1 OR b = 2` needs the planner to combine two index scans (a bitmap OR) or scan the table. That is a planning concern for [[c7-indexes]], not a reason to avoid `OR` when it is the correct logic.

### NOT {#c7-not}

**`NOT`** is the only unary logical operator: it flips true to false and false to true. Unknown stays unknown, because the negation of "could be either" is still "could be either".

| `x` | `NOT x` |
|---|---|
| true | false |
| false | true |
| unknown | unknown |

That last row is why `NOT` does not produce a complement of a result set when NULLs are present. If `WHERE cond` returns some rows, `WHERE NOT cond` does not return "all the others"; it returns the others **minus** the rows where `cond` was unknown.

The famous consequence is **`NOT IN` with a NULL**. `x NOT IN (1, 2, NULL)` expands to `NOT (x = 1 OR x = 2 OR x = NULL)`. For `x = 5`, that is `NOT (false OR false OR unknown)` = `NOT unknown` = unknown. So the condition is never true for any `x`, and the query returns no rows at all.

```sql
SELECT 5 NOT IN (1, 2)        AS without_null,
       5 NOT IN (1, 2, NULL)  AS with_null;
```

```output
 without_null | with_null
--------------+-----------
 t            |
(1 row)
```

This bites hardest with a subquery: `WHERE id NOT IN (SELECT customer_id FROM orders)` silently returns nothing if any order has a NULL `customer_id`. The robust alternative is `NOT EXISTS`, which does not have this behaviour; [[c7-in-not-in]] and [[c7-exists]] cover both.

A few more points about `NOT`. It applies to predicates in keyword form too: `NOT LIKE`, `NOT BETWEEN`, `IS NOT NULL`, `NOT EXISTS`. De Morgan's laws hold in three-valued logic as they do in two-valued logic: `NOT (a AND b)` equals `NOT a OR NOT b`, and `NOT (a OR b)` equals `NOT a AND NOT b`, which helps when rewriting a condition into a clearer form. And `NOT` binds more tightly than `AND`, so `NOT a AND b` means `(NOT a) AND b`.

## String Concatenation {#c7-concatenation}

**Concatenation** joins strings end to end. The SQL standard operator is `||` (two vertical bars), and PostgreSQL implements it:

```sql
SELECT 'Hello' || ', ' || 'world' AS greeting,
       'Order #' || 42            AS label;
```

```output
   greeting   |  label
--------------+----------
 Hello, world | Order #42
(1 row)
```

The second column works because PostgreSQL has a `||` variant taking `text` and any non-array value: the number is converted to text automatically, as long as **one side is already text**. Concatenating two non-text values, as in `1 || 2`, has no matching operator and fails; cast one side, as in `1::text || 2`.

The behaviour that surprises people is NULL. Like every other operator, **`||` returns NULL if either operand is NULL**:

```sql
SELECT 'Dr. ' || first_name || ' ' || middle_name || ' ' || last_name
FROM people;
```

For anyone without a middle name, the whole result is NULL, not "Dr. Ada Lovelace". There are two functions designed for this. `concat(a, b, ...)` treats NULL arguments as empty strings. `concat_ws(separator, a, b, ...)` ("with separator") also skips NULL arguments entirely, so no doubled separator appears:

```sql
SELECT 'a' || NULL                      AS op,
       concat('a', NULL, 'b')           AS concat,
       concat_ws(' ', 'Ada', NULL, 'Lovelace') AS concat_ws;
```

```output
 op | concat |  concat_ws
----+--------+--------------
    | ab     | Ada Lovelace
(1 row)
```

Use `||` when a NULL result is the right answer (if any part is unknown, the whole is unknown), and `concat_ws` for display strings assembled from optional parts. `COALESCE(middle_name, '')` is the other common fix.

Two portability notes. MySQL by default treats `||` as logical OR and uses `CONCAT()` for joining strings, so `||` concatenation is not portable to it. Oracle treats an empty string as NULL, so `'a' || NULL` gives `'a'` there; in PostgreSQL, `''` and NULL are distinct values.

`||` is not only for text: it also concatenates arrays and merges `jsonb` objects, chosen by the operand types like any other operator. For other string work — `length`, `upper`, `substring`, `trim`, `replace`, `format` — see [[c7-string-functions]].

## CAST, :: & Type Conversion {#c7-casts-conversion}

A **cast** converts a value from one type to another: the text `'42'` into the integer `42`, a timestamp into a date, an integer into numeric for exact division. PostgreSQL is strictly typed, so casts are how you tell it what you mean when the types do not line up.

### Three ways to write a cast

```sql
SELECT CAST('42' AS integer)  AS standard,
       '42'::integer          AS postgres,
       integer '42'           AS typed_literal;
```

All three produce `42`. `CAST(expr AS type)` is the SQL standard and works in every database. `expr::type` is PostgreSQL's shorthand; it is shorter and very common in PostgreSQL code but not portable. `type 'string'` (a typed literal, as in `DATE '2024-03-10'`) works only on string constants, not on columns or expressions.

### What casts do with real values

Casting from text parses the string with the target type's input rules. If the text is not a valid value, the cast **fails with an error** rather than returning NULL or a default:

```sql
SELECT '12abc'::integer;
```

```output
ERROR:  invalid input syntax for type integer: "12abc"
```

That strictness is deliberate: silently turning bad data into `0` or `12` would hide problems. (Since PostgreSQL 16, the function `pg_input_is_valid('12abc', 'integer')` tests a value without raising an error, which is useful when cleaning imported data.) Note also that `'3.7'::integer` fails, because `3.7` is not valid integer syntax, while `3.7::integer` succeeds, because there the input is already a `numeric` and numeric-to-integer conversion **rounds**:

```sql
SELECT 3.7::integer               AS rounded,
       2.5::integer               AS numeric_half,
       2.5::double precision::integer AS float_half,
       '2024-03-10 18:45'::timestamp::date AS day;
```

```output
 rounded | numeric_half | float_half |    day
---------+--------------+------------+------------
       4 |            3 |          2 | 2024-03-10
(1 row)
```

The middle two columns show a subtle difference: casting `numeric` to integer rounds halves away from zero, while casting `double precision` rounds halves to the nearest even number, following IEEE 754. If you want truncation, use `trunc()`; for explicit rounding, `round()` (see [[c7-numeric-functions]]). Casting a timestamp to `date` drops the time; casting a `timestamptz` to `date` uses the session time zone to decide which day it is.

### Implicit conversion and unknown literals

You do not cast everything by hand because PostgreSQL applies some casts **implicitly**, where they are safe. `integer` to `bigint`, `integer` to `numeric` and `numeric` to `double precision` happen automatically when an operator needs them, which is why `1 + 2.5` works. Narrowing conversions, such as `bigint` to `integer`, or anything to `text`, are generally not implicit. (Before PostgreSQL 8.3, many types converted to text implicitly; the removal of those casts is why some old SQL fails on modern servers.)

A quoted literal such as `'42'` is not text when written. It starts with the type **unknown** and takes whatever type its context needs. In `WHERE id = '42'`, where `id` is an integer, the literal is read as an integer, and the comparison works. That is not text-to-integer conversion — it is the literal being interpreted as an integer in the first place. Compare a `text` *column* with an integer and you get `operator does not exist: text = integer`, because now the value really is text.

### Casts and indexes

A cast on a **column** in a `WHERE` clause can stop an index on that column being used, because the index stores the column's values, not the cast results. `WHERE created_at::date = '2024-03-10'` cannot use a plain index on `created_at`; `WHERE created_at >= '2024-03-10' AND created_at < '2024-03-11'` can. Casting the *constant* side is harmless. When a cast on a column is unavoidable, an expression index on exactly that expression helps; see [[c7-expression-indexes]].

## Operator Precedence {#c7-operator-precedence}

**Operator precedence** decides how an expression without parentheses is grouped. `2 + 3 * 4` is 14, not 20, because `*` binds more tightly than `+`. SQL has the same idea, but with more operators, and a few of its rules are not what intuition suggests.

PostgreSQL 16's documented precedence, from tightest binding to loosest:

| Level | Operators | Associativity |
|---|---|---|
| 1 | `.` (table/column separator) | left |
| 2 | `::` (cast) | left |
| 3 | `[ ]` (array element) | left |
| 4 | unary `+` `-` | right |
| 5 | `COLLATE` | left |
| 6 | `AT` (as in `AT TIME ZONE`) | left |
| 7 | `^` | left |
| 8 | `*` `/` `%` | left |
| 9 | binary `+` `-` | left |
| 10 | all other operators, including `\|\|` | left |
| 11 | `BETWEEN` `IN` `LIKE` `ILIKE` `SIMILAR` | — |
| 12 | `<` `>` `=` `<=` `>=` `<>` | — |
| 13 | `IS`, `ISNULL`, `NOTNULL` | — |
| 14 | `NOT` | right |
| 15 | `AND` | left |
| 16 | `OR` | left |

You do not need to memorise the table. You need its consequences.

### AND before OR

The bug this table causes most often:

```sql
-- Intended: German or French customers who are active
SELECT * FROM customers
WHERE country = 'DE' OR country = 'FR' AND active;
```

Because `AND` binds more tightly than `OR`, this means `country = 'DE' OR (country = 'FR' AND active)`. It returns **every** German customer, active or not, and only active French ones. The fix is parentheses, or `IN`:

```sql
WHERE (country = 'DE' OR country = 'FR') AND active
-- or
WHERE country IN ('DE', 'FR') AND active
```

The rule worth adopting: **whenever `AND` and `OR` appear in the same condition, add parentheses**, even where the default happens to be what you want. The next person to read the query should not have to recall the table.

### Comparison below arithmetic and concatenation

Arithmetic and `||` bind more tightly than comparisons, so `price * qty > 100` means `(price * qty) > 100` and `first || last = 'AdaLovelace'` means `(first || last) = 'AdaLovelace'`. This is the grouping you want almost every time, and it is why such expressions rarely need parentheses.

### Cast binds very tightly

`::` binds more tightly than almost anything, including arithmetic and unary minus. So `a + b::numeric` casts only `b`, and `price * 1.1::integer` casts the `1.1` (giving `1`), not the product. To cast an entire expression, wrap it: `(price * 1.1)::integer`.

### Surprises from the table

Unary minus binds more tightly than `^`, so `-2 ^ 2` is `(-2) ^ 2 = 4`, whereas in mathematics −2² is −4. And `^` is left-associative, so `2 ^ 3 ^ 2` is 64, not 512. Both are reasons to parenthesise exponents.

Precedence decides *grouping*, not *evaluation order*. Even when `a AND b` groups as you intend, PostgreSQL may evaluate `b` before `a`, as the logical-operators section explained.

PostgreSQL 9.5 changed some of these rules to match the SQL standard — in particular the comparison operators and `IS` moved relative to each other — so very old queries that relied on the previous behaviour could change meaning when upgraded. In current versions the table above holds.

## Worked example: an order report

Here is a single query that uses most of the lesson. The table:

```sql
CREATE TEMP TABLE orders (
    id          bigint PRIMARY KEY,
    customer    text NOT NULL,
    coupon      text,                -- NULL means no coupon
    quantity    integer NOT NULL,
    unit_price  numeric(10, 2) NOT NULL,
    placed_at   timestamptz NOT NULL
);

INSERT INTO orders VALUES
  (1, 'ada',   NULL,     3, 19.99, '2024-03-09 23:30:00+00'),
  (2, 'grace', 'SPRING', 1, 250.00, '2024-03-10 08:15:00+00'),
  (3, 'alan',  'VIP',    7,  4.50, '2024-03-10 22:45:00+00');
```

The report should show each order's total, a label, its date in New York, and whether it qualifies for free shipping: a total of at least 50, or any coupon other than `VIP`.

```sql
SET TimeZone = 'America/New_York';

SELECT id,
       quantity * unit_price                          AS total,
       concat_ws(' / ', customer, coupon)             AS label,
       placed_at::date                                AS ny_day,
       (quantity * unit_price >= 50
          OR coupon IS DISTINCT FROM 'VIP' AND coupon IS NOT NULL) AS free_ship
FROM orders
ORDER BY placed_at;
```

```output
 id | total  |     label      |   ny_day   | free_ship
----+--------+----------------+------------+-----------
  1 |  59.97 | ada            | 2024-03-09 | t
  2 | 250.00 | grace / SPRING | 2024-03-10 | t
  3 |  31.50 | alan / VIP     | 2024-03-10 | f
(3 rows)
```

Walk through each column. `total` multiplies an `integer` by a `numeric(10,2)`; the integer is implicitly cast to `numeric`, so the result is exact (`3 × 19.99 = 59.97`, with no floating-point noise). `label` uses `concat_ws`, so Ada's NULL coupon produces neither NULL nor a dangling separator; with `customer || ' / ' || coupon` her label would have been NULL. `ny_day` casts a `timestamptz` to `date` in the session's zone: order 1 was placed at 23:30 UTC on 9 March, which is 18:30 in New York, still 9 March. Order 3, at 22:45 UTC on 10 March, is 18:45 in New York (EDT, UTC−4), also 10 March. With `TimeZone` set to `Asia/Kolkata`, order 1 would fall on 10 March instead — the stored value is the same; the question "which day?" depends on where you ask it.

The `free_ship` condition relies on precedence: `AND` binds before `OR`, so it reads `total >= 50 OR (coupon IS DISTINCT FROM 'VIP' AND coupon IS NOT NULL)`. Order 3 has a total of 31.50 and the coupon `VIP`, so both sides are false. Even though the grouping is correct, the query would be clearer with explicit parentheses around the `AND` — exactly the habit recommended above. Using `coupon <> 'VIP'` alone would also have worked for order 2 but would have produced unknown for order 1; here that is harmless only because the first branch is already true.

## How it works internally

When PostgreSQL receives a statement, it passes through stages that map neatly onto this lesson's sections:

```mermaid title="From SQL text to a typed expression"
flowchart LR
    A["SQL text"] --> B["Lexer: tokens, case folding, literals, comments removed"]
    B --> C["Parser: grammar and precedence build a parse tree"]
    C --> D["Analyzer: resolve names and types, choose operators, insert casts"]
    D --> E["Planner and executor: evaluate expressions per row"]
```

The **lexer** splits the text into tokens. This is where unquoted identifiers are folded to lower case, quoted ones are kept exactly, string literals are decoded (doubled quotes, `E''` escapes, dollar quotes) and comments disappear. The **parser** applies the grammar; precedence and associativity are rules in this grammar, which is why they decide grouping and never evaluation order. The **analyzer** looks up each identifier in the catalog (failing with "relation does not exist" if the folded name is not found), determines the type of every subexpression, resolves each operator to a specific catalog function by its operand types, and inserts implicit casts. Unknown-typed literals get their types here. Only then do the **planner** and **executor** run. The planner may reorder `AND`ed conditions or turn them into index conditions, and the executor evaluates expressions row by row, where NULL inputs propagate through operators and `WHERE` keeps only rows whose condition is true.

## In real systems

Most of what this lesson covers surfaces in application work as conventions and incidents. Teams standardise on lower-case `snake_case` names so nobody needs to quote identifiers, and configure ORMs not to quote. Primary keys are `bigint` (often `GENERATED ALWAYS AS IDENTITY`), money is `numeric`, and event times are `timestamptz` with the application and database sessions both set to UTC so that logs and queries line up. Strings are `text` with `CHECK` constraints where a rule exists.

The incidents are equally predictable: an `integer` id column that hits 2.1 billion; a report where a ratio is always zero because of integer division; a data export where everyone without a middle name disappears from the "full name" column; a `NOT IN` subquery that returns nothing after one NULL slips into a foreign-key column; a dashboard showing yesterday's orders under today's date because a `timestamp` was compared with the server's local time. Each one is a rule from this lesson that someone did not know.

## Trade-offs and alternatives

| Choice | Prefer | Over | Because |
|---|---|---|---|
| Names | lower-case unquoted | quoted mixed-case | no quoting needed anywhere |
| Integer keys | `bigint` | `integer` | 4 extra bytes vs a painful migration |
| Money | `numeric` | `double precision`, `money` | exact decimal arithmetic |
| Strings | `text` (+ `CHECK`) | `varchar(n)`, `char(n)` | same speed, easier to change |
| Instants | `timestamptz` | `timestamp` | unambiguous across zones |
| Missing data | `NOT NULL` + default | nullable | avoids three-valued surprises |
| Casts | `CAST` in portable SQL, `::` in PostgreSQL-only code | — | portability vs brevity |

None of these are absolute. `double precision` is right for sensor readings; `timestamp` is right for local schedule times; nullable is right when unknown truly differs from any default.

## Common mistakes

- **Using double quotes for strings.** `WHERE name = "Ada"` looks for a column named `Ada`. Use single quotes for values.
- **Creating mixed-case quoted names.** Afterwards every query must quote them. Use `snake_case` and never quote.
- **Writing `= NULL`.** It is always unknown. Use `IS NULL` or `IS NOT DISTINCT FROM`.
- **Expecting `<>` to include NULL rows.** Add `OR col IS NULL` or use `IS DISTINCT FROM`.
- **`NOT IN` against a list or subquery that may contain NULL.** Use `NOT EXISTS`.
- **Integer division in ratios.** `a / b` with integers truncates. Make one side `numeric`.
- **Mixing `AND` and `OR` without parentheses.** `AND` binds first; parenthesise explicitly.
- **`||` with nullable parts.** The whole string becomes NULL. Use `concat_ws` or `COALESCE`.
- **Storing event times as `timestamp`.** The value loses its meaning when zones differ. Use `timestamptz`.
- **Relying on short-circuit evaluation.** `WHERE y <> 0 AND x / y > 1` may still divide by zero. Use `NULLIF` or `CASE`.
- **Casting the column instead of the constant in `WHERE`.** It can prevent index use. Rewrite as a range or add an expression index.

## Interview perspective

**"What is the difference between `timestamp` and `timestamptz` in PostgreSQL?"** A strong answer corrects the name first: `timestamptz` does not store a time zone. It stores a UTC instant, converting on input and output using the session's `TimeZone`. `timestamp` stores wall-clock digits with no zone. Then say when each is right: instants for events, wall-clock for local schedules.

**"Why does `WHERE x NOT IN (SELECT ...)` sometimes return no rows?"** Explain the expansion into `AND`ed `<>` comparisons, that one NULL makes every comparison unknown, and that `WHERE` drops unknown rows. Offer `NOT EXISTS` as the fix and mention adding `NOT NULL` to the column.

**"What does `SELECT NULL = NULL` return?"** NULL, not true. Follow up by explaining three-valued logic and `IS NOT DISTINCT FROM`.

**"How would you store money?"** `numeric` with a fixed scale, or integer minor units (cents) in `bigint`; never floating point. Show `0.1 + 0.2` as evidence.

Follow-ups often probe precedence (`a OR b AND c`), integer division, and whether `varchar(255)` is faster than `text` in PostgreSQL (it is not).

## Practice

1. Predict the result of each, then check in `psql`: `SELECT 10 / 4, 10 / 4.0, 10 % 4, -2 ^ 2, 2 ^ 3 ^ 2;`
2. A table `users` has a nullable `email`. Write a query that returns users whose email is not `'a@b.com'`, **including** those with no email, in two different ways.
3. Explain why `SELECT * FROM "Users"` and `SELECT * FROM Users` can refer to different tables. Create both to prove it.
4. Insert `now()` into a `timestamp` column and a `timestamptz` column, change `TimeZone`, and select both. Explain the difference you see.
5. Rewrite `WHERE status = 'open' OR status = 'pending' AND priority > 3` so that it returns open or pending tasks with priority above 3.
6. Given `first_name`, nullable `middle_name` and `last_name`, produce a full name with single spaces and no NULL results.

```quiz
Q: A table has rows with `status` values `'done'`, `'open'` and NULL. How many rows does `WHERE status <> 'done'` return?
- [ ] Two, because NULL is not equal to `'done'`
- [x] One, because `NULL <> 'done'` is unknown and `WHERE` drops unknown rows
- [ ] Zero, because NULL makes the whole query return nothing
> Comparing NULL with anything gives unknown, not true. `WHERE` keeps only rows where the condition is true, so the NULL row is excluded along with the `'done'` row. Only `'open'` remains. Saying "NULL is not equal" applies two-valued logic; SQL says the answer is unknown. To include it, add `OR status IS NULL`.
```

```quiz
Q: What does `SELECT 5 NOT IN (1, 2, NULL)` return?
- [ ] `true`, because 5 is not 1, 2 or NULL
- [ ] `false`
- [x] NULL (unknown)
> `NOT IN` expands to `5 <> 1 AND 5 <> 2 AND 5 <> NULL`, which is `true AND true AND unknown` = unknown. One NULL in the list means `NOT IN` can never be true, which is why `NOT EXISTS` is preferred for subqueries.
```

```quiz
Q: In PostgreSQL, what does a `timestamptz` column store?
- [ ] The timestamp plus the original time zone offset
- [x] A UTC instant; the input offset is used for conversion and then discarded
- [ ] The local time of the server
> PostgreSQL converts the input to UTC using the supplied offset (or the session's `TimeZone`) and stores only the instant. On output it converts to the session's zone. To keep the original zone, store it in a separate column.
```

```quiz
Q: What is `SELECT 7 / 2, 7 / 2.0`?
- [ ] `3.5` and `3.5`
- [x] `3` and `3.5000000000000000`
- [ ] `4` and `3.5`
> Integer divided by integer is integer division, truncating toward zero, so `7 / 2` is `3`. Once one operand is `numeric` (`2.0`), the division is done in `numeric`, giving `3.5` with trailing zeros from numeric's display scale. It does not round to 4.
```

```quiz
Q: How does PostgreSQL group `WHERE a = 1 OR b = 2 AND c = 3`?
- [ ] `(a = 1 OR b = 2) AND c = 3`
- [x] `a = 1 OR (b = 2 AND c = 3)`
- [ ] It raises an error asking for parentheses
> `AND` has higher precedence than `OR`, just as multiplication binds before addition. Rows with `a = 1` are returned whatever `c` is. Add parentheses whenever `AND` and `OR` are mixed.
```

## Quick revision {#quick-revision}

- Unquoted identifiers fold to lower case; `"Quoted"` names keep case and must always be quoted. Limit 63 bytes, truncated with a NOTICE.
- Single quotes = string literal (`'it''s'`); double quotes = identifier. `E'\n'` for escapes, `$$...$$` for no escaping.
- Statements end with `;`. Comments: `--` line, `/* */` block (nestable in PostgreSQL).
- Integers: `smallint` 2B, `integer` 4B, `bigint` 8B; overflow is an error, not wraparound.
- `numeric(p,s)` exact (money); `real`/`double precision` IEEE 754 (`0.1+0.2` ≠ `0.3`).
- `text` = `varchar` in speed; `varchar(n)` only checks length; avoid `char(n)`.
- `date`, `time`, `timestamp`, `timestamptz`, `interval` (months, days, microseconds stored separately). `now()` is transaction start time.
- `timestamptz` stores a UTC instant and displays in session `TimeZone`; `timestamp` stores digits only. `AT TIME ZONE` converts between them.
- NULL = unknown. Comparisons with NULL give NULL. `WHERE`/`ON`/`HAVING` keep only true; `CHECK` rejects only false.
- `IS NULL`, `IS DISTINCT FROM` for null-safe tests.
- AND: false wins. OR: true wins. NOT unknown = unknown. `NOT IN` with a NULL is never true.
- No guaranteed short-circuit; use `CASE` or `NULLIF` to guard.
- `int / int` truncates; `^` is exponent (left-assoc); `%` modulo; division by zero errors.
- `||` concatenates; NULL in → NULL out; `concat`/`concat_ws` ignore NULLs.
- `CAST(x AS t)`, `x::t`, `t 'lit'`. Bad text input errors. numeric→int rounds half away from zero; float→int rounds half to even.
- Precedence: `::` > unary minus > `^` > `* / %` > `+ -` > other ops (`||`) > `LIKE/IN/BETWEEN` > comparisons > `IS` > `NOT` > `AND` > `OR`.

## Key takeaways {#key-takeaways}

- Write identifiers in lower-case `snake_case` and never quote them; use single quotes for values.
- Pick types for meaning: `bigint` keys, `numeric` money, `text` strings, `timestamptz` for anything that happened at a moment.
- NULL means unknown, and SQL's three-valued logic makes `<>`, `NOT` and `NOT IN` skip NULL rows unless you handle them explicitly.
- Expressions are typed: integer division truncates, `||` propagates NULL, and casts fail loudly on bad input.
- `AND` binds before `OR`; parenthesise whenever you mix them, and do not rely on evaluation order.
- These rules produce wrong answers rather than errors when ignored, so knowing them is the main defence.
