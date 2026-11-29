---
summary: Any endpoint that returns a collection must decide how much to return at once, in what order, and how the client asks for more. You will learn Spring Data's Pageable, Page, Slice and Sort, what SQL they produce, why offset pagination slows down and shifts under concurrent writes, how keyset (cursor) pagination fixes both, and how to validate, describe and filter collection requests safely.
difficulty: intermediate
minutes: 80
objectives:
  - Implement a paginated, sorted Spring Boot endpoint with Pageable and explain the SQL it runs
  - Choose between Page and Slice based on whether the client needs a total count
  - Explain why OFFSET gets slower on deep pages and can skip or repeat rows, and design keyset pagination that avoids both
  - Validate page size, page number and sort fields, and guarantee a stable total ordering
  - Design pagination metadata, links and filter parameters for a collection API
---

## Introduction

An endpoint like `GET /orders` looks harmless while the table has fifty rows. A year later it has fifty million. Without a limit, one request loads every row into the database's memory, sends them across the network, materialises fifty million Java objects, and serialises a JSON array the browser cannot render. The request times out, the heap fills, and other requests suffer with it. **Pagination** is the practice of returning a collection in bounded pieces — **pages** — and letting the client ask for the next piece.

Pagination is never only about the limit. To return "the next 20 orders" you need an **order** (next according to what?), a way for the client to say **where it is** (a page number, or a pointer to the last item seen), and **metadata** that tells the client whether more exists. Collection APIs also nearly always accept **filters** (`status=PAID`) and **sorting** (`sort=createdAt,desc`), and those interact with pagination: the filter determines which rows exist, the sort determines their order, and the page selects a window.

Spring Data gives you most of this out of the box: a `Pageable` parameter bound from `?page=&size=&sort=`, repository methods that turn it into `LIMIT`/`OFFSET` SQL, and `Page`/`Slice` results. This lesson teaches those tools and, just as importantly, their limits — when offset pagination becomes slow or incorrect, and how keyset pagination fixes it.

## Before you start

- **REST controllers and request binding** — `@RestController`, `@RequestParam`. See [[c6-rest-controllers]] and [[c6-path-query-header-binding]].
- **Spring Data JPA repositories and derived queries** — `JpaRepository`, `findByStatus`. See [[c8-jparepository-crudrepository]] and [[c8-derived-query-methods]].
- **SQL `ORDER BY`, `LIMIT` and `OFFSET`**. See [[c7-limit-offset-fetch]].
- **Indexes**, especially composite indexes, for the performance sections. See [[c7-indexes]] and [[c7-composite-indexes]].
- **DTOs**, because page responses should be DTOs, not entities. See [[c6-dtos]].

## The intuition

Imagine reading search results in a printed directory. **Offset pagination** is "go to page 500": to find page 500, someone must count through the first 499 pages, and if new entries were inserted at the front while you were reading, page 500 now starts with entries you already saw on page 499. **Keyset pagination** is a bookmark: "continue after the entry *Lovelace, Ada*". Finding the bookmark is instant if the directory is alphabetised (indexed), and insertions earlier in the alphabet do not move it.

Both models are useful. Page numbers let a user jump to page 7 and see "page 7 of 40", which admin tables and search results want. Bookmarks cannot jump, but stay fast and correct however deep you go, which infinite-scroll feeds and data exports want. Most of this lesson is about knowing which one a given endpoint needs.

## Pageable, Page and Sort {#c6-pageable-sort}

Spring Data models a page request with three types. **`Sort`** describes an ordering: a list of properties, each ascending or descending. **`Pageable`** describes which page you want: a zero-based page number, a page size, and a `Sort`. **`Page<T>`** is the result: the rows of that page plus the information needed to navigate — total number of elements, total number of pages, and whether there is a next or previous page.

You create them directly in code like this:

```java title="PageableBasics.java (fragment)"
Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
Pageable pageable = PageRequest.of(2, 20, sort);   // third page: rows 40..59

Page<Order> page = orderRepository.findByStatus(OrderStatus.PAID, pageable);
page.getContent();        // List<Order> with up to 20 rows
page.getNumber();         // 2
page.getTotalElements();  // e.g. 1234
page.getTotalPages();     // 62  (ceil(1234 / 20))
page.hasNext();           // true
```

**Page numbers are zero-based**: `PageRequest.of(0, 20)` is the first page. This is the most common source of off-by-one bugs between a Spring backend and a frontend that counts from 1. Spring Boot can accept one-based numbers from clients with `spring.data.web.pageable.one-indexed-parameters=true`, but the internal `Pageable` stays zero-based; pick one convention for the whole API and document it.

The repository side needs no SQL. Any repository method that takes a `Pageable` as its last parameter is paginated:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);
}
```

For that call with page 2, size 20 and the sort above, Hibernate 6 on PostgreSQL runs two statements (shown simplified):

```sql title="Generated SQL (simplified)"
-- 1. the page itself
SELECT o.* FROM orders o
WHERE o.status = 'PAID'
ORDER BY o.created_at DESC, o.id ASC
OFFSET 40 ROWS FETCH FIRST 20 ROWS ONLY;   -- dialect may print LIMIT 20 OFFSET 40

-- 2. the total, needed for totalElements / totalPages
SELECT count(o.id) FROM orders o WHERE o.status = 'PAID';
```

The **count query** is how `Page` knows the total. Spring Data derives it from the main query by replacing the select list with `count(...)` and dropping the `ORDER BY`. For `@Query` methods with joins or native SQL the derivation can be wrong or slow, so you can supply it yourself with `@Query(value = "...", countQuery = "...")`. Spring Data also skips the count when it can infer the total without it — for example, on the first page when fewer rows than the page size came back.

In a controller, Spring MVC binds a `Pageable` parameter from query parameters through `PageableHandlerMethodArgumentResolver`, which Spring Boot registers automatically:

```java title="OrderController.java"
@RestController
@RequestMapping("/api/orders")
class OrderController {
    private final OrderService orders;
    OrderController(OrderService orders) { this.orders = orders; }

    @GetMapping
    Page<OrderResponse> list(
            @RequestParam(required = false) OrderStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        // map() converts content while keeping the page metadata
        return orders.find(status, pageable).map(OrderResponse::from);
    }
}
```

A request `GET /api/orders?page=1&size=50&sort=createdAt,desc&sort=id,asc` produces page 1, size 50, ordered by `createdAt` descending then `id` ascending. The `sort` parameter has the form `property,direction`; the direction defaults to ascending; repeat the parameter for multiple orders. `@PageableDefault` supplies values when the client sends none (without it, the default is page 0, size 20, unsorted).

`Page.map` is the right place to convert entities to DTOs: it keeps the metadata and replaces only the content. Do the mapping inside the transaction (in the service) if `OrderResponse.from` touches lazy associations, or you will meet `LazyInitializationException` or N+1 queries — one extra query per row (see [[c8-lazy-initialization-exception]]).

Returning `Page<OrderResponse>` directly from a controller serialises Spring Data's `PageImpl`, whose JSON layout is an implementation detail rather than a stable contract. Since Spring Data 3.3, doing so logs a warning, and you can switch to a stable DTO-based layout with `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` or, in Spring Boot 3.3+, `spring.data.web.pageable.serialization-mode=via-dto`. The resulting JSON nests metadata under a `page` object:

```json title="Response with VIA_DTO serialization"
{
  "content": [ { "id": 812, "status": "PAID", "total": 42.50 } ],
  "page": { "size": 50, "number": 1, "totalElements": 1234, "totalPages": 25 }
}
```

Many teams go further and return their own `PagedResponse` record; that is covered with metadata later in this lesson.

## Page vs Slice {#c6-page-vs-slice}

A **`Slice<T>`** is a page without a total. It holds the content, the page number and size, and `hasNext()`, but no `getTotalElements()` or `getTotalPages()`. `Page<T>` extends `Slice<T>` and adds the totals. The difference in what they return is small; the difference in what they *cost* can be large, because `Page` needs the count query and `Slice` does not.

How does a slice know whether there is a next page without counting? It asks for one row more than the page size. For size 20 it runs `LIMIT 21`; if 21 rows come back, there is a next page, and it returns the first 20. One query, and the extra row is nearly free.

```java title="FeedRepository.java"
public interface PostRepository extends JpaRepository<Post, Long> {
    Slice<Post> findByAuthorId(long authorId, Pageable pageable);   // no count query
    Page<Post>  findByTopic(String topic, Pageable pageable);       // runs a count query
}
```

Why can the count be expensive? `SELECT count(*) ... WHERE topic = ?` has to find every matching row. With an index it scans the index entries; without a suitable one it scans the table. PostgreSQL's MVCC (multi-version concurrency control, see [[c7-mvcc]]) means it cannot read a stored row count for a filtered query — each row's visibility must be checked, though an index-only scan can skip most heap visits when the visibility map is up to date. On a filtered set of millions of rows, the count can take longer than fetching the page itself, and it runs on *every* page request.

So the choice comes down to what the client shows:

| Client needs | Use | Cost |
|---|---|---|
| "Page 3 of 62", numbered page links, "1,234 results" | `Page` | Data query plus count query per request |
| "Load more" button or infinite scroll | `Slice` | Data query fetching `size + 1` rows |
| Approximate total ("about 1.2 million") | `Slice` plus a cached or estimated count | One data query; total refreshed separately |

Totals are also less trustworthy than they look. The count and the data query are separate statements; under the default `READ COMMITTED` isolation, rows inserted between them can make `totalElements` and the content disagree slightly. That is usually acceptable, but it is one more reason not to promise exact totals on fast-changing data.

A useful middle ground for very large tables is an estimated count — in PostgreSQL, `reltuples` from `pg_class` for whole-table counts, or the planner's estimate from `EXPLAIN` for filtered ones — shown as "about". Search engines take this approach: "about 1,200,000 results" is an estimate.

> [!TIP] Default to Slice for feeds
> If the user interface never displays a total, `Slice` removes an entire query from every request. Switch to `Page` only when the total is actually rendered.

## Offset pagination {#c6-offset-pagination}

**Offset pagination** selects a page by skipping a number of rows: page `p` of size `n` is `ORDER BY ... OFFSET p*n LIMIT n`. It is what `Pageable` produces, it is easy to understand, and it supports jumping to any page. It has two weaknesses, and both grow with the data.

The first is **cost on deep pages**. A database cannot jump to the 100,000th row of an ordering; it has to produce rows in order and throw away the first 100,000. Even with an index on the sort column, it walks 100,000 index entries (and often fetches the rows they point to) before returning the 20 you asked for. Page 1 is fast, page 5,000 is slow, and the cost grows linearly with the offset. `EXPLAIN ANALYZE` on PostgreSQL shows this directly: a `Limit` node over an `Index Scan` whose actual row count is offset plus limit (see [[c7-query-plans]]).

The second is **instability under writes**. The offset counts positions in the ordering *at the time of each request*. If rows are inserted before the current position between two requests, everything shifts down and the next page repeats items; if rows are deleted, everything shifts up and items are skipped. The program below simulates a newest-first feed. A post arrives while the user is reading page 1.

```java title="OffsetVsKeyset.java"
import java.util.*;
import java.util.stream.*;

public class OffsetVsKeyset {
    record Post(int id, int createdAt) {}

    // Newest first; id breaks ties so the order is total.
    static final Comparator<Post> NEWEST_FIRST =
        Comparator.comparingInt(Post::createdAt).reversed()
                  .thenComparing(Comparator.comparingInt(Post::id).reversed());

    static List<Post> offsetPage(List<Post> table, int page, int size) {
        return table.stream().sorted(NEWEST_FIRST)
                    .skip((long) page * size).limit(size).toList();
    }

    // Keyset: "rows strictly after the last row I saw", in the same order.
    static List<Post> keysetPage(List<Post> table, Post after, int size) {
        return table.stream().sorted(NEWEST_FIRST)
                    .filter(p -> after == null || NEWEST_FIRST.compare(p, after) > 0)
                    .limit(size).toList();
    }

    static String ids(List<Post> posts) {
        return posts.stream().map(p -> "#" + p.id()).collect(Collectors.joining(" "));
    }

    public static void main(String[] args) {
        List<Post> table = new ArrayList<>();
        for (int i = 1; i <= 6; i++) table.add(new Post(i, 100 + i));

        List<Post> o1 = offsetPage(table, 0, 3);
        List<Post> k1 = keysetPage(table, null, 3);
        System.out.println("page 1 offset: " + ids(o1));
        System.out.println("page 1 keyset: " + ids(k1));

        table.add(new Post(7, 107));   // a new post arrives while the user reads
        System.out.println("-- post #7 inserted --");

        System.out.println("page 2 offset: " + ids(offsetPage(table, 1, 3)));
        System.out.println("page 2 keyset: " + ids(keysetPage(table, k1.get(k1.size() - 1), 3)));
    }
}
```

```output
page 1 offset: #6 #5 #4
page 1 keyset: #6 #5 #4
-- post #7 inserted --
page 2 offset: #4 #3 #2
page 2 keyset: #3 #2 #1
```

Before the insert, both methods show posts 6, 5, 4. After post 7 arrives at the top, offset page 2 skips the first three rows of the *new* ordering (7, 6, 5) and returns 4, 3, 2 — post 4 appears twice on the user's screen. The keyset version asks for rows after post 4 and returns 3, 2, 1, which is what the user expects. With deletions instead of insertions, offset pagination silently skips a row, which is worse because nobody notices.

Offset pagination is still the right choice in many places: admin tables where users sort by arbitrary columns and jump to page 12, search results where people rarely go past page 5, and small or slowly changing datasets. You can reduce its costs by capping how deep clients can go (many search engines stop at a few hundred results), by indexing the filter and sort columns together, and by using `Slice` to drop the count.

## Keyset (cursor) pagination {#c6-keyset-pagination}

**Keyset pagination** (also called seek pagination) selects the next page by a condition on the sort key: "give me the rows that come after the last row I saw". Instead of `OFFSET 100000`, the query says `WHERE created_at < :lastCreatedAt`. With an index on `created_at`, the database seeks directly to that position in the index and reads the next 20 entries. The cost is the same on page 1 and page 100,000, and insertions or deletions elsewhere do not shift the window, as the simulation above showed.

Keyset pagination has one strict requirement: **the sort order must be total**, meaning no two rows can tie. If you order only by `created_at` and two posts share a timestamp, a condition `created_at < :last` can skip the second one if the page boundary falls between them. The fix is a **tiebreaker** — a unique column, usually the primary key — appended to the ordering, and a condition that compares the pair:

```sql title="Keyset query, newest first"
SELECT id, title, created_at
FROM posts
WHERE (created_at, id) < (:lastCreatedAt, :lastId)   -- row-value comparison
ORDER BY created_at DESC, id DESC
LIMIT 21;                                            -- size + 1 to detect hasNext
```

The row-value comparison `(a, b) < (x, y)` means `a < x OR (a = x AND b < y)`. PostgreSQL supports it and can use a composite index on `(created_at, id)` to seek straight to the position. Databases or Java Persistence Query Language (JPQL) code without row values write the expanded form: `created_at < :x OR (created_at = :x AND id < :y)`. All sort directions must agree with the comparison — mixing `created_at DESC, id ASC` needs a correspondingly mixed condition and a matching index, so most designs keep directions the same.

The client needs to send back the last row's key values. Rather than exposing `lastCreatedAt` and `lastId` as separate parameters, APIs usually wrap them in an opaque **cursor**: an encoded token the client returns unchanged. Opaque cursors let you change the sort columns later without changing the API, and discourage clients from building cursors by hand.

```java title="CursorCodec.java"
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

public class CursorCodec {
    record Cursor(Instant createdAt, long id) {}

    static String encode(Cursor c) {
        String raw = c.createdAt() + "|" + c.id();
        return Base64.getUrlEncoder().withoutPadding()
                     .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    static Cursor decode(String token) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            return new Cursor(Instant.parse(parts[0]), Long.parseLong(parts[1]));
        } catch (RuntimeException e) {
            // Any malformed token is the client's fault: map this to 400, not 500.
            throw new IllegalArgumentException("invalid cursor");
        }
    }

    public static void main(String[] args) {
        Cursor last = new Cursor(Instant.parse("2025-03-01T10:15:30Z"), 4182);
        String token = encode(last);
        System.out.println("token:   " + token);
        System.out.println("decoded: " + decode(token));
        try {
            decode("not-a-cursor");
        } catch (IllegalArgumentException e) {
            System.out.println("bad token -> " + e.getMessage());
        }
    }
}
```

```output
token:   MjAyNS0wMy0wMVQxMDoxNTozMFp8NDE4Mg
decoded: Cursor[createdAt=2025-03-01T10:15:30Z, id=4182]
bad token -> invalid cursor
```

URL-safe Base64 without padding keeps the token usable in a query string. Base64 is encoding, not protection: a client can decode and alter it. That is harmless if the cursor only holds sort-key values and the query still applies the caller's own filters and authorization. If a cursor carries anything that must not be tampered with (a tenant id, filter values), sign it with an HMAC or store cursor state server-side. Also bind the cursor to the sort and filters it was created with; a cursor from `sort=createdAt` used with `sort=price` produces nonsense.

Spring Data 3.1 added first-class support for this through the **Scroll API**. A repository method takes a `ScrollPosition` and returns a `Window<T>`:

```java title="PostRepository.java (Spring Data 3.1+)"
public interface PostRepository extends JpaRepository<Post, Long> {
    Window<Post> findFirst20ByAuthorIdOrderByCreatedAtDescIdDesc(long authorId,
                                                                ScrollPosition position);
}
```

```java title="Scrolling (fragment)"
Window<Post> first = repo.findFirst20ByAuthorIdOrderByCreatedAtDescIdDesc(
        42, ScrollPosition.keyset());                         // start at the beginning
if (first.hasNext()) {
    ScrollPosition next = first.positionAt(first.size() - 1); // keyset of the last row
    Window<Post> second = repo.findFirst20ByAuthorIdOrderByCreatedAtDescIdDesc(42, next);
}
```

`ScrollPosition.keyset()` starts a keyset scroll, and `positionAt` captures the sort-key values of a row as a `KeysetScrollPosition`, which you can serialise into your own cursor token. Spring Data generates the keyset `WHERE` clause from the method's ordering. Including the unique `id` in the ordering remains your responsibility.

Keyset pagination gives up two things. Clients cannot jump to an arbitrary page, only move forward (and backward, with a reversed comparison and ordering, then reversing the result). And the sort options are limited to orderings you have indexed with a tiebreaker; arbitrary user-chosen sort columns do not fit. For feeds, activity logs, exports and synchronisation endpoints those limits rarely matter.

## Bounds, maximum page size and stable ordering {#c6-pagination-validation}

Pagination parameters come from clients, so they are untrusted input. Three problems need deliberate handling: sizes that are too large, numbers that are invalid, and orderings that are not stable or not allowed.

**Maximum page size.** Without a cap, `?size=10000000` turns pagination off and brings back the original problem. Spring Data's argument resolver already caps size at 2,000 by default; most APIs want a much smaller limit, such as 100. Configure it with `spring.data.web.pageable.max-page-size=100` and the default with `spring.data.web.pageable.default-page-size=20`. Note the behaviour: an oversize request is *silently clamped* to the maximum, not rejected, and a size of zero or less falls back to the default. Clamping is friendly, but the client may not notice that it received fewer rows than requested, so return the effective `size` in the response metadata. If you prefer explicit errors, bind `page` and `size` as validated `@RequestParam`s (`@Min(0)`, `@Max(100)`) and build the `PageRequest` yourself (see [[c6-method-validation]]).

**Page bounds.** A negative page number becomes page 0 in Spring Data's resolver. A page beyond the end is not an error: it returns empty content with correct totals, which is usually the right answer ("there is nothing on page 90"). Very deep offsets are a performance concern, so public APIs often reject `page * size` above some limit with `400` and suggest a filter or the cursor endpoint.

**Allowed sort fields.** Spring Data turns `sort=createdAt` into an `ORDER BY` on the entity property. An unknown property makes Spring Data throw `PropertyReferenceException`; unhandled, that becomes a `500 Internal Server Error` for what is really bad input, so translate it to `400` in a `@RestControllerAdvice` (see [[c6-controlleradvice]]). Beyond correctness, an open `sort` parameter lets clients sort by any property, including unindexed columns (forcing a full sort of millions of rows) and, through nested paths such as `customer.email`, fields you never meant to expose for ordering. Spring Data passes property names through its metamodel and does not concatenate raw text into SQL for derived queries, but a hand-written native query that builds `ORDER BY` from a string is a SQL injection hole (see [[c7-sql-injection-defense]]). The robust approach is an **allowlist**: map public sort names to internal properties and reject the rest.

```java title="SortAllowlist.java (fragment)"
private static final Map<String, String> SORTABLE = Map.of(
        "createdAt", "createdAt",
        "total", "totalAmount");          // public name -> entity property

static Sort safeSort(Sort requested) {
    List<Sort.Order> orders = new ArrayList<>();
    for (Sort.Order o : requested) {
        String property = SORTABLE.get(o.getProperty());
        if (property == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot sort by '" + o.getProperty() + "'");
        }
        orders.add(new Sort.Order(o.getDirection(), property));
    }
    orders.add(Sort.Order.asc("id"));     // unique tiebreaker: makes the order total
    return Sort.by(orders);
}
```

**Stable ordering.** The last line of that snippet matters as much as the allowlist. SQL does not guarantee any order without `ORDER BY`, and with `ORDER BY status` many rows tie, so the database may return ties in a different order on each execution — legally, because the query said nothing about them. With offset pagination, a row can then appear on two pages or on none, even with no concurrent writes. Appending a unique column as a final tiebreaker makes the ordering **total**, so every row has exactly one position. It is required for keyset pagination and cheap insurance for offset pagination. Do the same when the client sends no sort at all: an unsorted `Pageable` should get a default ordering, not "whatever the planner chooses".

Finally, back the common orderings with indexes. `WHERE status = ? ORDER BY created_at DESC, id DESC` is served best by a composite index on `(status, created_at DESC, id DESC)` (PostgreSQL can also scan an ascending index backwards for an all-descending order): the database seeks to the status, then reads rows already in order and stops after `LIMIT` rows, with no sort step at all.

## Metadata, links and HATEOAS {#c6-pagination-metadata-links}

A page of rows is only useful if the client knows how to get the next one and when to stop. **Pagination metadata** is that information. Its content depends on the strategy: offset pagination typically reports `page`, `size`, `totalElements` and `totalPages`; slice-style pagination reports `hasNext`; cursor pagination reports a `nextCursor` (absent or `null` at the end). Each field the client cannot compute itself should be present, and nothing should require the client to know your database.

A custom response record gives you a stable contract independent of Spring Data's classes:

```java title="PagedResponse.java"
public record PagedResponse<T>(List<T> items, int page, int size,
                               long totalItems, int totalPages, boolean hasNext) {
    public static <T> PagedResponse<T> from(Page<T> p) {
        return new PagedResponse<>(p.getContent(), p.getNumber(), p.getSize(),
                p.getTotalElements(), p.getTotalPages(), p.hasNext());
    }
}

public record CursorPage<T>(List<T> items, String nextCursor) {}
```

Reporting the effective `size` tells a client that asked for 500 that it was clamped to 100. `totalPages` is `ceil(totalItems / size)`; for 1,234 items at size 20 that is 62 pages, numbered 0 to 61.

**Links** go one step further: instead of making the client build the next URL, the server provides it. There are two common places. In the body, under a `links` or `_links` object. Or in the HTTP **`Link` header** (RFC 8288), which some large public APIs use for pagination:

```http title="Link header for page 2 of 62"
Link: </api/orders?page=3&size=20&sort=createdAt,desc>; rel="next",
      </api/orders?page=1&size=20&sort=createdAt,desc>; rel="prev",
      </api/orders?page=0&size=20&sort=createdAt,desc>; rel="first",
      </api/orders?page=61&size=20&sort=createdAt,desc>; rel="last"
```

Server-built links have a practical advantage: they carry *all* the current parameters — filters, sort, size — so the client cannot accidentally drop a filter when moving to the next page. For cursor pagination, a `next` link containing the cursor is often the only navigation the client needs.

**HATEOAS** (Hypermedia as the Engine of Application State) is the REST principle that clients should navigate by following links the server provides, rather than by constructing URLs. Spring HATEOAS implements it, and for pagination it offers `PagedResourcesAssembler`, which converts a `Page` into a `PagedModel` with `self`, `first`, `prev`, `next` and `last` links and a `page` metadata block, rendered by default in the HAL format (`_embedded`, `_links`):

```java title="HATEOAS controller (fragment, spring-boot-starter-hateoas)"
@GetMapping
PagedModel<EntityModel<OrderResponse>> list(Pageable pageable,
        PagedResourcesAssembler<OrderResponse> assembler) {
    return assembler.toModel(orders.find(null, pageable).map(OrderResponse::from));
}
```

Full HATEOAS is less common in practice than plain JSON with metadata, because many clients are written against fixed URL templates anyway. Even then, adding `next` links is low cost and removes a class of client bugs. Whatever you choose, keep the shape identical across all collection endpoints, so client code can handle pagination once.

## Filtering and search parameters {#c6-filtering-search}

Filtering decides *which* rows are in the collection before pagination slices it. Collection APIs usually express filters as query parameters: `GET /api/orders?status=PAID&customerId=42&createdAfter=2025-01-01&q=refund`. Designing them well means choosing a consistent naming scheme, binding them to typed values, translating them to queries safely, and making sure each filter has index support.

Use plain, typed parameters for the common cases: equality (`status=PAID`), ranges with explicit names (`minTotal=10&maxTotal=100`, `createdAfter`/`createdBefore`), multi-value as repeated parameters (`status=PAID&status=SHIPPED`), and a free-text `q` for search. Bind them to a record so the controller stays readable — Spring MVC binds query parameters to a record's constructor parameters when the record is a method parameter without an annotation:

```java title="OrderFilter.java and controller (fragment)"
public record OrderFilter(
        List<OrderStatus> status,                                // ?status=PAID&status=SHIPPED
        Long customerId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdAfter,
        String q) {}

@GetMapping
PagedResponse<OrderResponse> list(OrderFilter filter, Pageable pageable) {
    return PagedResponse.from(orders.search(filter, pageable).map(OrderResponse::from));
}
```

Typed binding gives you validation for free: `status=PAYED` fails to convert to the enum and the request gets `400`, rather than silently matching nothing.

On the data side, derived query methods do not scale to optional combinations — `findByStatusAndCustomerIdAndCreatedAtAfter` handles one combination, and every filter being optional would need a method per subset. **JPA Specifications** solve this by building the `WHERE` clause from parts, adding a predicate only for filters the client sent (see [[c8-jpa-specification]]):

```java title="OrderSpecs.java (fragment; repository extends JpaSpecificationExecutor<Order>)"
static Specification<Order> matching(OrderFilter f) {
    return (root, query, cb) -> {
        List<Predicate> where = new ArrayList<>();
        if (f.status() != null && !f.status().isEmpty()) where.add(root.get("status").in(f.status()));
        if (f.customerId() != null) where.add(cb.equal(root.get("customer").get("id"), f.customerId()));
        if (f.createdAfter() != null) {
            where.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                    f.createdAfter().atStartOfDay(ZoneOffset.UTC).toInstant()));
        }
        return cb.and(where.toArray(Predicate[]::new));
    };
}

// orderRepository.findAll(OrderSpecs.matching(filter), pageable) -> Page<Order>
```

Each predicate is a bound parameter, so values never become SQL text. `findAll(Specification, Pageable)` combines the filter with pagination and sorting and runs the matching count query. Querydsl and Query by Example are alternatives with the same goal (see [[c8-query-by-example]]).

Free-text search needs more care. `LIKE '%refund%'` cannot use a normal B-tree index, because the leading wildcard prevents a seek, so it scans every candidate row. For small tables that is fine. For larger ones use PostgreSQL full-text search (`tsvector` with a GIN index) or a trigram index (`pg_trgm`), and at real scale a search engine such as Elasticsearch or OpenSearch (see [[c7-gin-indexes]]). Escape `%` and `_` in user input when building `LIKE` patterns so they are treated literally.

Some APIs expose a generic filter language (`filter=total gt 100 and status eq 'PAID'`, or RSQL). That is flexible but makes every column filterable and sortable, which complicates indexing and authorisation. Prefer explicit, documented filters until a real need appears. Whatever the design, two rules hold. Apply authorisation filters on the server unconditionally — a client must not see other tenants' orders by omitting `customerId`. And make filters part of the pagination state: the same filters must apply on every page, and cursors and links must carry or be bound to them.

## How it works internally

When `GET /api/orders?status=PAID&page=1&size=50&sort=total,desc` arrives, `DispatcherServlet` finds the handler and asks argument resolvers to produce each parameter (the full request flow is in [[c6-request-lifecycle]]). `PageableHandlerMethodArgumentResolver` reads `page`, `size` and `sort`, applies `@PageableDefault` and the configured defaults and maximum, and delegates `sort` to `SortHandlerMethodArgumentResolver`. The result is a `PageRequest`.

The repository proxy (see [[c8-spring-data-internals]]) recognises the `Pageable` parameter. For a derived query or Specification it builds a JPA criteria query with the filter and `ORDER BY`, calls `setFirstResult(page * size)` and `setMaxResults(size)`, and Hibernate renders those as the dialect's `OFFSET`/`FETCH` or `LIMIT`/`OFFSET`. For a `Page` return type, Spring Data's `PageableExecutionUtils` then decides whether the count query is needed and runs it lazily only if the total cannot be inferred. For a `Slice` it requests `size + 1` rows instead and uses the extra row only to set `hasNext`. For a `Window` (Scroll API with keyset), it adds the generated keyset predicate and limits instead of offsetting.

```mermaid title="Path of a paginated request"
sequenceDiagram
  participant C as Client
  participant R as Pageable resolver
  participant S as OrderService
  participant P as Repository proxy
  participant DB as PostgreSQL
  C->>R: page=1&size=50&sort=total,desc
  R->>S: PageRequest(1, 50, total DESC)
  S->>P: findAll(spec, pageable)
  P->>DB: SELECT ... WHERE ... ORDER BY ... OFFSET 50 FETCH FIRST 50
  DB-->>P: 50 rows
  P->>DB: SELECT count(...) WHERE ...
  DB-->>P: 1234
  P-->>S: Page (content + total)
  S-->>C: PagedResponse JSON
```

A common pitfall lives in this path: pagination combined with `JOIN FETCH` of a collection. A fetch join of a one-to-many duplicates the parent row for each child, so `LIMIT 20` would cut a parent's children in half. Hibernate therefore applies the limit *in memory* after loading all rows and logs a warning (in Hibernate 6, `HHH90003004`, "firstResult/maxResults specified with collection fetch; applying in memory"). On a big table that loads everything. The usual fixes are to paginate the parent ids first and then fetch associations for just those ids, or to use batch fetching.

## In real systems

Admin dashboards and back-office tables use `Page` with offset pagination, numbered page links, sortable columns from an allowlist, and a capped page size. Mobile feeds, notification lists and activity timelines use cursor pagination, usually returning `items` and `nextCursor`, because users scroll deep and new items arrive constantly. Public APIs often offer cursors for list endpoints and put navigation in a `Link` header or a `next` URL in the body. Synchronisation and export endpoints ("give me everything changed since X") use keyset pagination on `(updated_at, id)` because they must visit every row exactly once despite concurrent writes.

Large datasets that must be downloaded in full are often not paginated at all: a background job writes a file and the API returns a link to it, or a streaming endpoint sends rows as they are read. Pagination is for interactive browsing; bulk transfer has better tools.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses | Typical use |
|---|---|---|---|
| Offset + `Page` | Jump to any page, totals, any allowed sort | Count query; slow deep pages; skips/repeats under writes | Admin tables, search results |
| Offset + `Slice` | One query, simple | Still slow deep and unstable under writes | "Load more" on modest data |
| Keyset / cursor (`Window`) | Constant cost at any depth; stable under writes | No page jumps or totals; fixed indexed orderings | Feeds, timelines, sync, exports |
| Export job or streaming | Handles full datasets | Not interactive | Reports, bulk downloads |

The general principle: choose the cheapest strategy that gives the client what its user interface needs. Totals and page jumps are features with a cost, not defaults.

## Common mistakes

**No maximum page size.** A client requests `size=1000000`. Fix: set `max-page-size` and report the effective size.

**Assuming page 1 is the first page.** Spring's pages are zero-based; the frontend shows the second page first. Fix: one documented convention, optionally `one-indexed-parameters=true`.

**Sorting by a non-unique column only.** Rows with equal values move between pages. Fix: always append the primary key as a tiebreaker.

**Passing raw sort input through.** Unknown fields cause `500`s, unindexed sorts cause full sorts, native queries risk injection. Fix: allowlist sort names and handle `PropertyReferenceException`.

**Using `Page` where nothing shows the total.** Every request pays for a count. Fix: `Slice` or a cursor.

**Deep offset pagination on large tables.** Page 10,000 takes seconds. Fix: keyset pagination, or a depth limit with filters.

**Returning `Page` entities from controllers.** Exposes entities, triggers lazy loading during serialisation, and ties the JSON to `PageImpl`. Fix: map to DTOs in the service, return a stable DTO page.

**Paginating with a collection fetch join.** Hibernate paginates in memory. Fix: page ids first, then fetch.

## Interview perspective

"How do you implement pagination in Spring Boot?" Describe `Pageable` from `page`, `size`, `sort`, a repository method returning `Page` or `Slice`, the generated `LIMIT`/`OFFSET` and count queries, `@PageableDefault`, `max-page-size`, and mapping to a DTO response.

"Why is page 10,000 slow?" The database must produce and discard every skipped row; cost is proportional to the offset. Then propose keyset pagination with a composite index on the sort key plus id.

"Page vs Slice?" `Page` runs a count query for totals; `Slice` fetches `size + 1` to compute `hasNext`. Choose by whether the UI shows totals.

"Design a cursor." Total ordering with a unique tiebreaker, row-value comparison, opaque URL-safe token encoding the last row's keys, bound to sort and filters, signed if tampering matters, `400` on malformed cursors. Mentioning Spring Data's `Window` and `ScrollPosition` is a strong signal.

"How do you secure sort and filter parameters?" Allowlists, typed binding, bound parameters in Specifications, and server-side authorisation filters that clients cannot remove.

## Practice

1. Build `GET /api/products` returning a `PagedResponse` with `page`, `size`, `sort` (allowlisted to `name`, `price`, `createdAt`), a default sort of `createdAt,desc`, an `id` tiebreaker and a maximum size of 50.
2. Change the `OffsetVsKeyset` program to *delete* post 5 after page 1 is read. Predict both page-2 outputs before running it.
3. Write the keyset SQL for "oldest first by `(updated_at, id)`" and the index that supports it.
4. Implement backward navigation for cursor pagination: what comparison, ordering and post-processing does a `prev` page need?
5. Add `minPrice`, `maxPrice` and repeated `category` filters with a `Specification`, and write a test that the same filters apply on page 0 and page 1.

```quiz
Q: An endpoint orders posts with `ORDER BY created_at DESC` and uses keyset pagination with `WHERE created_at < :last`. Users report occasionally missing posts. What is the most likely cause?
- [ ] Keyset pagination cannot handle descending order
- [x] Several posts share the same `created_at`, and the page boundary falls between them
- [ ] The page size is larger than the number of rows
- [ ] The count query is inconsistent with the data query
> Without a unique tiebreaker the ordering is not total. If the last row on a page has timestamp T and another row also has T, `created_at < T` excludes that second row forever. Order by `(created_at, id)` and compare the pair. Keyset queries have no count query, and descending order works fine.
```

```quiz
Q: A mobile feed shows "Load more" and never displays a total. Which return type fits best for an offset-based Spring Data repository method?
- [ ] `Page<Post>`, because it has the most information
- [x] `Slice<Post>`, because it determines `hasNext` by fetching one extra row and skips the count query
- [ ] `List<Post>`, because metadata is unnecessary
- [ ] `Page<Post>` with `size` set to 1
> `Slice` runs a single query with `LIMIT size + 1`, which is all "Load more" needs. `Page` adds a count query on every request for a number nobody sees. A bare `List` gives the client no way to know whether to show the button.
```

```quiz
Q: A client sends `?size=5000`. Spring Boot is configured with `spring.data.web.pageable.max-page-size=100`. What happens by default?
- [ ] The request is rejected with `400 Bad Request`
- [ ] 5,000 rows are returned because the client asked explicitly
- [x] The size is clamped to 100 and the request succeeds
- [ ] Spring falls back to the default size of 20
> The pageable resolver silently caps the size at the configured maximum. That protects the server but can surprise the client, which is why responses should report the effective size. To reject instead, validate `size` yourself and build the `PageRequest` manually.
```

## Quick revision {#quick-revision}

- `Pageable` = zero-based page + size + `Sort`; bound from `?page=&size=&sort=prop,dir` (repeat `sort`); `@PageableDefault` for defaults.
- `Page<T>` = content + `totalElements` + `totalPages`; costs an extra count query (custom `countQuery` for complex `@Query`).
- `Slice<T>` = content + `hasNext`; fetches `size + 1`, no count. Use when the UI shows no total.
- Return DTOs: `page.map(Dto::from)`; stable JSON via `VIA_DTO` (Spring Data 3.3+) or a custom `PagedResponse`.
- Offset: `OFFSET p*n LIMIT n`; cost grows with offset; inserts repeat rows, deletes skip rows.
- Keyset: `WHERE (sort_key, id) < (:k, :id) ORDER BY sort_key DESC, id DESC LIMIT n+1`; composite index; opaque Base64 cursor bound to sort and filters; Spring Data `Window` + `ScrollPosition` (3.1+).
- Validation: `max-page-size` (default 2000, clamps silently), allowlist sort fields, map `PropertyReferenceException` to `400`, always append a unique tiebreaker.
- Metadata: page/size/totals or `hasNext` or `nextCursor`; links in body or `Link` header (RFC 8288); `PagedResourcesAssembler` for HATEOAS.
- Filters: typed query parameters bound to a record, Specifications for optional combinations, index filter + sort columns, server-side authorisation filters.
- Avoid pagination with collection `JOIN FETCH` (in-memory paging).

## Key takeaways {#key-takeaways}

- Every collection endpoint needs a bound, a total ordering and a way to continue; Spring Data's `Pageable` provides the first two only if you configure a maximum and a tiebreaker.
- `Page` buys totals with a count query; `Slice` and cursors avoid it, so choose by what the user interface shows.
- Offset pagination is simple and supports page jumps, but it slows down with depth and repeats or skips rows when data changes.
- Keyset pagination seeks by the last row's sort key, stays fast at any depth and stable under writes, and requires a unique tiebreaker and a matching index.
- Treat `page`, `size`, `sort` and filters as untrusted input: cap, allowlist, bind typed values and return `400` for bad requests.
- Give clients consistent metadata and, ideally, ready-made `next` links that carry every filter.
