---
summary: Any API that returns a list must decide how to hand it out in pieces, how clients narrow and order it, and what happens when the list changes while someone is reading it. This lesson teaches offset and cursor (keyset) pagination with their costs, safe filtering and sorting, why every sort needs a unique tie-breaker, what each method guarantees under concurrent writes, and how to serve result sets too large to page through with asynchronous exports.
difficulty: intermediate
minutes: 95
objectives:
  - Implement offset and keyset pagination and explain, with numbers, why offset slows down on deep pages while keyset stays constant
  - Design an opaque, tamper-resistant cursor that encodes the sort keys and is bound to its query
  - Design filter and sort parameters that are whitelisted, typed, injection-safe and backed by matching indexes
  - Explain why a sort order must be total, and predict the duplicates and skips each method produces under concurrent inserts, deletes and replica lag
  - Design an asynchronous export job that walks a huge result set in checkpointed chunks and delivers it through object storage
---

## Introduction

Almost every API has list endpoints: a customer's orders, a feed's posts, the products in a category, the events in an audit log. Some of those lists are short. Many are not: a busy merchant has millions of orders, a social feed is effectively endless, an audit log grows forever. Returning a whole list in one response would mean multi-gigabyte JSON, minutes of database work, servers running out of memory, and clients that cannot render what they receive.

**Pagination** is returning a list in bounded pieces, called **pages**, across several requests, with a way for the client to ask for the next piece. It sounds like a detail, but the method you choose decides how expensive page 1,000 is, whether a user scrolling a feed sees the same post twice, whether an integration that syncs all orders every night silently misses some, and whether a scraper can bring your database to its knees. Pagination is also where three other concerns meet: **filtering** (which items are in the list), **sorting** (in what order), and **consistency** (what happens when items are added, removed or changed while someone is paging).

This lesson covers each of those, then the escape hatch for when a client genuinely needs everything: an **asynchronous export** that produces a file instead of ten thousand page requests.

## Before you start

- **API foundations and resource modelling**: list endpoints are collection resources, and errors and compatibility rules apply to their parameters. See [[d6-api-foundations]] and [[d6-resource-modelling]].
- **B-tree indexes**: an index keeps keys in sorted order, so the database can jump to a key and read forward. See [[c7-btrees]] and [[c7-composite-indexes]]; keyset pagination is built on this.
- **`LIMIT` and `OFFSET` in SQL**: see [[c7-limit-offset-fetch]].
- **MVCC and snapshots**: how a database lets a transaction see a consistent snapshot while others write. See [[c7-mvcc]]; it matters for consistency under writes and for exports.
- **Asynchronous request-reply**: the 202 Accepted and job resource pattern. See [[d6-sync-vs-async-api]].

## The intuition: a bookmark versus counting pages

You are reading a 900-page book over several evenings. One way to remember your place is to write down "I've read 412 pages", and next evening open the book at the front and count 412 pages before reading on. That works, but it gets slower every evening, and if someone glues ten new pages into the front of the book overnight, counting 412 lands you ten pages back, so you reread pages you have seen. If someone tears out ten early pages, you skip ten you have not read. That is **offset pagination**.

The other way is a **bookmark**: you slip a card between pages 412 and 413. Next evening you open the book at the bookmark, no counting needed, however far in you are. Pages glued in or torn out elsewhere do not move your bookmark relative to the text around it. That is **cursor** or **keyset pagination**. The cost is that you cannot say "jump to page 600" without walking there, because the bookmark knows where you are, not how far that is from the start.

The analogy stops in one place: a book's pages have a fixed order, while an API list's order is defined by a sort key that you choose. If you sort by something that changes, like "most liked", the "text around the bookmark" itself moves, and no bookmark can stay perfectly placed. Choosing sort keys well is half of pagination.

## Pagination

**Pagination** is splitting a collection into pages returned by successive requests, where each response includes the items for one page and enough information for the client to request the next. Every paginated endpoint has to define the same few things: how big a page is, how the client asks for the next one, how it knows it has reached the end, and what order items come in.

### The request and response contract

A typical cursor-paginated list looks like this:

```http title="A paginated list request and response"
GET /v1/orders?status=paid&sort=-created_at&limit=20 HTTP/1.1
Authorization: Bearer <token>

HTTP/1.1 200 OK
Content-Type: application/json
Link: </v1/orders?status=paid&sort=-created_at&limit=20&cursor=eyJ2IjoxLCJr>; rel="next"

{
  "data": [ { "id": "ord_9Z", "createdAt": "2026-12-17T21:04:11Z", "total": 4200 }, ... ],
  "pagination": { "nextCursor": "eyJ2IjoxLCJr...", "hasMore": true }
}
```

The parts every list endpoint should specify:

- **`limit` (or `page_size`)**: how many items per page, with a **default** (often 20 or 50) and a **maximum** the server enforces (often 100 or 1,000). Without a maximum, `limit=1000000` turns a list endpoint into a denial-of-service tool. Clamp or reject values above it, and document which.
- **The continuation token**: an offset, a page number, or an opaque cursor. The client passes back what the previous response gave it.
- **End detection**: a `hasMore` flag or the absence of `nextCursor`. The reliable way to compute it is to fetch **`limit + 1` rows**: if the extra row exists, there is another page; return only `limit` rows. Inferring "last page" from a short page is fragile, because filters applied after the query can shorten a page that is not the last.
- **Order**: a documented default sort, and which sorts clients may request (see [[d6-sorting]]).
- **Navigation links**: some APIs return a `Link` header (RFC 8288) with `rel="next"` and `rel="prev"`, so generic clients can follow pages without parsing the body.

**Total counts** deserve a warning. "Showing 1 to 20 of 4,812,334" requires counting every matching row, and in PostgreSQL an exact `COUNT(*)` must visit every matching row (or index entry) because MVCC means different transactions can see different rows. On a large table that count can cost more than the page itself. Options, in order of preference: omit the total; return an estimate (PostgreSQL's planner statistics in `pg_class.reltuples` or the row estimate from `EXPLAIN`) and label it "about"; cap the count (count up to 10,001 and say "more than 10,000"); or cache exact counts per filter and refresh them periodically.

```mermaid title="A client walking a cursor-paginated list"
sequenceDiagram
    participant C as Client
    participant A as Orders API
    participant D as Database
    C->>A: GET /v1/orders?limit=20
    A->>D: ORDER BY created_at DESC, id DESC LIMIT 21
    D-->>A: 21 rows
    A-->>C: 20 orders, nextCursor encodes the 20th row's keys
    C->>A: GET /v1/orders?limit=20&cursor=...
    A->>D: seek past the cursor keys, LIMIT 21
    D-->>A: 14 rows
    A-->>C: 14 orders, hasMore false
```

Notice that the server always asks the database for one row more than the page size, and that the second request does not count past the first page: it seeks directly to where the first page ended.

GraphQL APIs usually follow the **Relay connection** convention: a list field takes `first` and `after` (or `last` and `before`), returns `edges`, each with a `node` and a `cursor`, and a `pageInfo` object with `hasNextPage` and `endCursor`. It is the same cursor model with standard names.

## Offset vs cursor (keyset) pagination {#d6-offset-vs-cursor}

**Offset pagination** identifies a page by how many items to skip: `?offset=40&limit=20` (or `?page=3&size=20`, which is the same thing). **Cursor pagination** identifies a page by a token that marks where the previous page ended; when that token holds the last row's sort-key values and the query seeks past them, it is called **keyset pagination** (or the seek method). They return the same first page. They differ in cost on deep pages, in behaviour when data changes, and in which navigation they allow.

### How each one queries the database

Offset translates directly to SQL:

```sql title="Offset pagination: page 501 of 20 rows"
SELECT id, created_at, total_cents
FROM orders
WHERE merchant_id = $1
ORDER BY created_at DESC, id DESC
LIMIT 20 OFFSET 10000;
```

Even with a perfect index on `(merchant_id, created_at DESC, id DESC)`, the database cannot jump to "the 10,001st row", because a B-tree knows keys, not positions. It descends to the first matching entry, then **reads and discards 10,000 rows** before returning 20. The cost of a page grows linearly with its depth: O(offset + limit).

Keyset pagination asks for "the rows after the last one I saw", in terms of the sort keys:

```sql title="Keyset pagination: the page after (2026-12-17 21:04:11, ord_9Z)"
SELECT id, created_at, total_cents
FROM orders
WHERE merchant_id = $1
  AND (created_at, id) < ($2, $3)        -- strictly after the last row, in DESC order
ORDER BY created_at DESC, id DESC
LIMIT 21;                                 -- one extra row to compute hasMore
```

The row-value comparison `(created_at, id) < ($2, $3)` means "earlier `created_at`, or the same `created_at` and a smaller `id`", exactly the order of the sort. PostgreSQL can use the composite index to **seek** straight to that position and read 21 entries, so every page costs the same: O(log n + limit). Some databases do not use an index for row-value comparisons; there you write the expanded form `created_at < $2 OR (created_at = $2 AND id < $3)` and check the plan with `EXPLAIN` ([[c7-explain]]).

```mermaid title="Offset walks past rows; keyset seeks to them"
flowchart LR
    Q1["OFFSET 10000 LIMIT 20"] --> W["Read index entries 1 to 10,020"]
    W --> X["Discard 10,000, return 20"]
    Q2["WHERE (created_at, id) < last LIMIT 21"] --> S["Descend B-tree to 'last'"]
    S --> R["Read 21 entries, return 20"]
```

Notice that the offset path's work depends on the page number, while the keyset path's work depends only on the page size and the tree's height, which is three or four levels even for hundreds of millions of rows.

### Hands-on: rows touched per page

The simulation keeps a million rows in sorted order, like an index, and counts how many entries each method touches to produce the same page of 20. A binary search stands in for the B-tree descent; a real B-tree descends in three or four page reads rather than twenty comparisons, so the keyset numbers here are, if anything, pessimistic.

```js title="offset-vs-keyset-cost.js"
// 1,000,000 orders sorted by id descending (newest first), as an index would keep them.
// Count how many index entries each method touches to return the same page of 20.
const N = 1_000_000, LIMIT = 20;
const ids = Array.from({ length: N }, (_, i) => N - i);         // [1000000, 999999, ..., 1]

function offsetPage(offset) {               // the database walks past `offset` entries first
  let touched = 0;
  const page = [];
  for (let i = 0; i < N && page.length < LIMIT; i++) {
    touched++;
    if (i >= offset) page.push(ids[i]);
  }
  return { page, touched };
}
function keysetPage(afterId) {              // WHERE id < :afterId ORDER BY id DESC LIMIT 20
  let lo = 0, hi = N, touched = 0;          // binary search stands in for the B-tree descent
  while (lo < hi) {
    const mid = (lo + hi) >>> 1;
    touched++;
    if (ids[mid] < afterId) hi = mid; else lo = mid + 1;
  }
  const page = ids.slice(lo, lo + LIMIT);
  return { page, touched: touched + page.length };
}
console.log('page   | offset touched | keyset touched | same rows?');
for (const pageNo of [1, 10, 1000, 25000, 50000]) {
  const offset = (pageNo - 1) * LIMIT;
  const o = offsetPage(offset);
  const lastIdOfPreviousPage = offset === 0 ? Infinity : ids[offset - 1];
  const k = keysetPage(lastIdOfPreviousPage);
  console.log(`${String(pageNo).padStart(6)} | ${String(o.touched).padStart(14)} | ` +
    `${String(k.touched).padStart(14)} | ${o.page.join() === k.page.join()}`);
}
```

```output
page   | offset touched | keyset touched | same rows?
     1 |             20 |             40 | true
    10 |            200 |             40 | true
  1000 |          20000 |             40 | true
 25000 |         500000 |             40 | true
 50000 |        1000000 |             40 | true
```

Both methods return identical rows, as the last column confirms. Offset's work grows linearly with depth: page 50,000 touches every row in the table. Keyset's work is flat at 40 entries (20 comparisons to find the position, 20 rows read) whether it is page 1 or page 50,000.

### Worked estimate: what a deep offset costs in production

Assumptions: an `orders` table with 50 million rows for a large merchant; an index-only scan over the matching index reads very roughly 5 million entries per second per query (this varies widely with hardware, caching and row width; treat it as an order of magnitude); a page of 50.

- Page 1 (offset 0): about 50 entries, well under a millisecond.
- Page 2,000 (offset 100,000): about 100,000 entries, about 20 ms.
- Page 100,000 (offset 5,000,000): about 5 million entries, about **1 second**, and if the query needs columns not in the index, each skipped row may also cost a heap fetch, making it several times slower.
- A nightly sync that walks all 1 million pages with offset reads about 50 + 100 + ... + 50,000,000 entries, the sum of an arithmetic series ≈ 1,000,000 × 25,000,000 = 2.5 × 10¹³ entries, which at 5 million per second is 5 × 10⁶ seconds, about **58 days**. The same walk with keyset reads about 50 million entries in total, about 10 seconds of index work plus network time.

That quadratic total is why scrapers and naive sync jobs that page through offsets are a classic cause of database overload, and why many APIs cap offsets. Elasticsearch, for example, refuses `from + size` beyond 10,000 by default (`index.max_result_window`) and offers `search_after` with a point-in-time instead.

### Designing the cursor token

A keyset cursor must carry the last row's sort-key values. Sending them as plain parameters (`?after_created=...&after_id=...`) works but makes them part of the contract: clients start constructing them, and you can never change the sort implementation. The usual design is an **opaque cursor**: the server encodes what it needs, the client treats the string as meaningless and passes it back unchanged. A good cursor:

- **Encodes all sort keys** of the last row, including the tie-breaker, plus a **format version** so you can change the encoding later.
- **Is bound to its query**: it records (or fingerprints) the filters and sort it was issued for, so a client cannot reuse a cursor from `status=paid` with `status=cancelled` and get nonsense.
- **Is signed or encrypted** so clients cannot edit it to seek to arbitrary positions or smuggle values into the query. A cursor is not an authorisation mechanism, though: the query must still filter by the caller's tenant from their credentials.
- **May expire**, if it references server-side state such as a snapshot.

The simulation builds such a cursor: base64url-encoded JSON with a version, the keys and a query fingerprint, followed by a signature. The hash function is FNV-1a so the example runs anywhere; a real service would use an HMAC such as HMAC-SHA-256 with a secret key.

```js title="opaque-cursor.js"
// An opaque cursor: the last row's sort keys plus a fingerprint of the query it belongs to,
// encoded as base64url and signed so clients cannot edit it.
// fnv1a stands in for an HMAC (for example HMAC-SHA-256) so this runs without a crypto library.
const SECRET = 'server-side-secret';
function fnv1a(s) {
  let h = 0x811c9dc5;
  for (const ch of s) { h ^= ch.codePointAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h.toString(16).padStart(8, '0');
}
const b64url = s => btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64url = s => atob(s.replace(/-/g, '+').replace(/_/g, '/'));
const queryFingerprint = q => fnv1a(JSON.stringify([q.tenant, q.status, q.sort]));

function encodeCursor(lastRow, query) {
  const payload = JSON.stringify({ v: 1, k: [lastRow.createdAt, lastRow.id],
    q: queryFingerprint(query) });
  return `${b64url(payload)}.${fnv1a(SECRET + payload)}`;
}
function decodeCursor(cursor, query) {
  const [body, sig] = cursor.split('.');
  let payload;
  try { payload = unb64url(body); } catch { return { error: 'INVALID_CURSOR (not base64)' }; }
  if (fnv1a(SECRET + payload) !== sig) return { error: 'INVALID_CURSOR (signature)' };
  const c = JSON.parse(payload);
  if (c.v !== 1) return { error: 'INVALID_CURSOR (unknown version)' };
  if (c.q !== queryFingerprint(query)) return { error: 'CURSOR_QUERY_MISMATCH' };
  return { createdAt: c.k[0], id: c.k[1] };
}

const query = { tenant: 't_9', status: 'shipped', sort: '-created_at' };
const cursor = encodeCursor({ createdAt: '2026-12-01T10:00:04Z', id: 8812 }, query);
console.log('cursor   :', cursor);
console.log('decode   :', decodeCursor(cursor, query));
const forged = b64url(unb64url(cursor.split('.')[0]).replace('8812', '1')) + '.' + cursor.split('.')[1];
console.log('edited   :', decodeCursor(forged, query));
console.log('new filter:', decodeCursor(cursor, { ...query, status: 'cancelled' }));
```

```output
cursor   : eyJ2IjoxLCJrIjpbIjIwMjYtMTItMDFUMTA6MDA6MDRaIiw4ODEyXSwicSI6IjE2ODNhNzIxIn0.6b4d781d
decode   : { createdAt: '2026-12-01T10:00:04Z', id: 8812 }
edited   : { error: 'INVALID_CURSOR (signature)' }
new filter: { error: 'CURSOR_QUERY_MISMATCH' }
```

Editing the ID inside the cursor breaks the signature, and reusing the cursor with a different filter is caught by the fingerprint, which the API should report as `400` with a stable code such as `INVALID_CURSOR`. Note that base64 is an encoding, not encryption: anyone can decode the payload, so if the sort keys themselves are sensitive (say, a private score), encrypt the cursor instead of only signing it.

### Navigating backwards and jumping

Keyset pagination can go backwards: to get the page *before* a cursor, reverse the comparison and the sort (`(created_at, id) > (...) ORDER BY created_at ASC, id ASC LIMIT 21`), then reverse the returned rows before sending them. Responses then carry both `nextCursor` and `prevCursor`.

What keyset cannot do cheaply is **jump to page N**, because a position is defined by keys, not by a count. For most products that is fine: feeds, timelines, infinite scroll and sync jobs never jump. Where users genuinely jump, there are workable compromises: offset pagination with a capped depth (pages 1 to 50 only), jumping by **value** instead of by page ("orders from November", "names starting with M"), or a search engine that provides its own paging.

### Choosing

| Aspect | Offset / page number | Cursor / keyset |
|---|---|---|
| Latency on deep pages | Grows with depth: O(offset + limit) | Constant: O(log n + limit) |
| Consistency under inserts and deletes | Duplicates and skips | No duplicates or skips for rows that stay put (see [[d6-pagination-consistency]]) |
| Jump to page N / show page numbers | Yes | No; only next, previous, or seek by value |
| Total pages | Needs a count | Not needed |
| Implementation complexity | Lowest | Needs a total order, index alignment and cursor encoding |
| Behaviour when sort keys change while paging | Shifts like any other change | Rows whose key changed may be seen twice or missed |
| Failure mode under abuse | Deep offsets overload the database | Bounded cost per request |

**Choose offset** for small collections (a few thousand rows), admin screens where users jump to page numbers, and data that rarely changes while it is being browsed, and cap the maximum offset. **Choose keyset cursors** for anything large, live or public: feeds, timelines, infinite scroll, sync and export walks, and any public API where you cannot control how deep clients go. Many APIs use cursors everywhere for consistency, which is also what most large public APIs do.

```quiz
Q: An admin dashboard pages through 80 million audit-log rows with `?page=N&size=50`. Page 1 loads in 5 ms; page 200,000 takes 9 seconds. Which change fixes the latency without changing the index?
- [ ] Increase the page size to 500 so there are fewer pages
- [ ] Cache the total row count
- [x] Switch to keyset pagination: pass the last row's (timestamp, id) and query `WHERE (ts, id) < (...) ORDER BY ts DESC, id DESC LIMIT 51`
- [ ] Add `OFFSET` hints so the database jumps directly to the right row
> Offset makes the database read and discard every row before the page, so the cost grows with depth; page 200,000 skips 10 million rows. A keyset query seeks through the existing index to the last seen position and reads only one page. Bigger pages only reduce the page count by a constant factor; a cached count helps the "of N" label, not the query; and B-tree indexes have no way to jump to a row number.
```

## Filtering and sorting {#d6-filtering}

**Filtering** lets clients narrow a collection to the items they need (`?status=paid&created_after=2026-11-01T00:00:00Z`); **sorting** lets them choose the order (`?sort=-created_at`). Together with pagination, they turn a collection endpoint into a small query language. The design challenge is to give clients enough power to avoid fetching and discarding data, while keeping every query that can be expressed **safe, indexed and documented**.

### Parameter conventions

| Need | Common convention | Notes |
|---|---|---|
| Equality | `?status=paid` | Validate against the enum |
| Several values (OR within one field) | `?status=paid,shipped` or `?status=paid&status=shipped` | Becomes `IN (...)` or `= ANY(...)`; cap how many values |
| Ranges | `?created_after=...&created_before=...`, `?min_total=1000` | Half-open ranges (`>=` start, `<` end) avoid double-counting boundaries |
| Timestamps | ISO 8601 with an offset: `2026-11-01T00:00:00Z` | Reject ambiguous local times; store and compare in UTC |
| Text search | `?q=blue+lamp` | Route to a search engine, not `LIKE '%...%'` |
| Sort | `?sort=-created_at` (minus for descending), several fields comma-separated | Whitelist fields; always append a unique tie-breaker |
| Field selection | `?fields=id,status,total` | Reduces payload; see sparse fieldsets in [[d6-resource-modelling]] |

Different filters combine with **AND** by default, and values within one filter combine with **OR**. If clients need richer logic (`(status=paid AND total>100) OR priority=high`), you have two choices: a documented mini-language such as a structured `filter` parameter in the style of RSQL or JSON:API, or a `POST /v1/orders:search` endpoint that takes a JSON filter body. `POST` for a read is acceptable here because the body can be large and structured; document that the operation is safe even though the method is not. Either way, keep the grammar small: arbitrary nested boolean expressions make it impossible to guarantee that every accepted query is indexed.

### Safety: whitelist, type and parameterise

Every filter and sort the API accepts must be **declared**: its public name, the column or field it maps to, its type, the operators allowed and any value constraints. Unknown parameters get `400`, not silent ignoring, because a client that misspells `staus=paid` and receives *all* orders will believe the result. Values are bound as **query parameters**, never concatenated into SQL; sort fields are mapped from public names to fixed column names, because `ORDER BY` cannot take a bind parameter and is therefore a classic injection point. And the **tenant or owner filter comes from the caller's credentials**, never from a query parameter, so that no filter combination can reach another tenant's rows ([[c7-sql-injection-defense]]).

The simulation translates query strings into a parameterised SQL statement for an orders list, using a declared set of filters and sorts.

```js title="filters-to-sql.js"
// Turn a list endpoint's query string into a parameterised SQL query, accepting only
// documented filters and sort fields. The tenant always comes from the caller's token.
const FILTERS = {
  status: { column: 'status', op: 'in', values: ['pending', 'paid', 'shipped', 'cancelled'] },
  created_after: { column: 'created_at', op: '>=', type: 'timestamp' },
  created_before: { column: 'created_at', op: '<', type: 'timestamp' },
  min_total: { column: 'total_cents', op: '>=', type: 'int' },
};
const SORTS = { created_at: 'created_at', total: 'total_cents' };   // public name -> column
const ISO_UTC = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$/;

function buildQuery(qs, tenantId) {
  const params = new URLSearchParams(qs);
  const where = ['tenant_id = $1'], args = [tenantId], errors = [];
  const arg = v => { args.push(v); return `$${args.length}`; };
  for (const [name, raw] of params) {
    if (['sort', 'limit', 'cursor'].includes(name)) continue;
    const f = FILTERS[name];
    if (!f) { errors.push(`unknown filter '${name}'`); continue; }
    if (f.op === 'in') {
      const vals = raw.split(',');
      const bad = vals.filter(v => !f.values.includes(v));
      if (bad.length) { errors.push(`${name}: '${bad}' not allowed`); continue; }
      where.push(`${f.column} = ANY(${arg(vals)})`);
    } else if (f.type === 'int') {
      if (!/^\d+$/.test(raw)) { errors.push(`${name}: must be a whole number`); continue; }
      where.push(`${f.column} ${f.op} ${arg(Number(raw))}`);
    } else {
      if (!ISO_UTC.test(raw)) { errors.push(`${name}: must be UTC like 2026-12-01T00:00:00Z`); continue; }
      where.push(`${f.column} ${f.op} ${arg(raw)}`);
    }
  }
  const sort = params.get('sort') ?? '-created_at';
  const desc = sort.startsWith('-');
  const column = SORTS[sort.replace(/^-/, '')];
  if (!column) errors.push(`cannot sort by '${sort}'`);
  const limit = Math.min(Math.max(parseInt(params.get('limit') ?? '20', 10) || 20, 1), 100);
  if (errors.length) return { status: 400, errors };
  const dir = desc ? 'DESC' : 'ASC';
  return { sql: `SELECT * FROM orders WHERE ${where.join(' AND ')} ` +
    `ORDER BY ${column} ${dir}, id ${dir} LIMIT ${limit + 1}`, args };   // +1 detects "has more"
}
const show = r => console.log(JSON.stringify(r));
show(buildQuery('status=paid,shipped&created_after=2026-11-01T00:00:00Z&sort=-total&limit=500', 't_9'));
show(buildQuery("status=paid&sort=name;DROP TABLE orders&tenant_id=t_1", 't_9'));
show(buildQuery('min_total=5e3&created_before=yesterday', 't_9'));
```

```output
{"sql":"SELECT * FROM orders WHERE tenant_id = $1 AND status = ANY($2) AND created_at >= $3 ORDER BY total_cents DESC, id DESC LIMIT 101","args":["t_9",["paid","shipped"],"2026-11-01T00:00:00Z"]}
{"status":400,"errors":["unknown filter 'tenant_id'","cannot sort by 'name;DROP TABLE orders'"]}
{"status":400,"errors":["min_total: must be a whole number","created_before: must be UTC like 2026-12-01T00:00:00Z"]}
```

- The first request is valid. The statuses become one array parameter, the timestamp another, and the tenant `$1` comes from the token. The public sort name `total` maps to the column `total_cents`, the tie-breaker `id` is appended in the same direction, and the requested `limit=500` is clamped to 100, plus one row to compute `hasMore`.
- The second request tries to filter by `tenant_id` and to inject SQL through `sort`. Neither is a declared name, so both are rejected; nothing from them reaches the SQL text.
- The third shows type validation: `5e3` is not accepted as a whole number, and `yesterday` is not an unambiguous UTC timestamp. The error messages tell the client exactly what the contract expects.

### Indexes must match the queries you allow

A filter that the database must answer by scanning the whole table is a latent outage: it works in development and takes seconds in production. Decide which filter and sort combinations the endpoint supports, and make sure each has an index whose **leading columns match**. For composite B-tree indexes, a useful rule of thumb is **equality columns first, then the sort columns, then range columns**: an index on `(tenant_id, status, created_at, id)` serves `WHERE tenant_id = ? AND status = ? ORDER BY created_at DESC, id DESC` with a single seek and an ordered read, and also serves `created_at` ranges within that status. It does not serve `ORDER BY total_cents` efficiently; that sort needs its own index or must be refused for large tenants.

Each index costs write throughput and storage ([[c7-index-write-cost]]), so you cannot index every combination. That is a reason to keep the filter set deliberate and to measure which combinations are used. Free-text search (`q=`), fuzzy matching and faceted counts belong in a search engine ([[d5-search]]) that is kept in sync with the database; `LIKE '%lamp%'` cannot use a B-tree index and scans every row.

### Filters and pagination together

A cursor is only meaningful for the exact filter and sort it was produced with, which is why the cursor in the previous section fingerprints its query. If a client changes a filter, it must start again from the first page. Two further interactions matter:

- **Filters applied after the query** (for example, authorisation checks or post-processing in application code) can make pages shorter than `limit`, or even empty while more results exist. Push filters into the query wherever possible, and use `hasMore` from the `limit + 1` row, never "the page was short", to detect the end.
- **Highly selective filters on unindexed columns** make keyset pagination slow too: the database may scan millions of rows to find the next 20 that match. The cost guarantee of keyset assumes an index that serves both the filter and the sort.

```quiz
Q: A list endpoint supports `GET /v1/tickets?assignee=me&sort=-priority`. The query is `WHERE tenant_id = ? AND assignee_id = ? ORDER BY priority DESC, id DESC LIMIT 21`. Which index serves it best?
- [ ] `(priority, id)`
- [ ] `(id, tenant_id, assignee_id)`
- [x] `(tenant_id, assignee_id, priority DESC, id DESC)`
- [ ] Separate single-column indexes on `tenant_id`, `assignee_id` and `priority`
> Equality columns first let the database seek to exactly this tenant's and assignee's tickets; the sort columns next let it read them already in order and stop after 21 rows. An index led by `priority` must scan across all tenants and assignees; one led by `id` serves neither the filter nor the sort; separate single-column indexes can be combined for filtering but still require sorting the matches before returning the first 21.
```

## Stable sort keys {#d6-sorting}

A **stable sort key** is an ordering that puts every row in exactly one, repeatable position: the same query over the same data returns the rows in the same order every time. Pagination depends on it, because a page boundary is a position in that order. If two rows can swap places between requests, one may appear on both pages and the other on neither. A sort is stable for pagination when it is **total** (no two rows compare equal), **deterministic**, and based on values that **do not change while clients are paging**.

### Ties break pagination

Most natural sort fields are not unique: many orders share a `created_at` second, many products share a price, many tickets share a priority. SQL gives no guarantee about the order of rows that tie on every `ORDER BY` column; the database may return them in different orders for different `LIMIT` and `OFFSET` values, or after a vacuum or a plan change. Offset pagination over a non-unique sort can therefore duplicate and skip rows even when nothing is written. Keyset pagination fares worse: a cursor that holds only the non-unique value cannot say *which* of the tied rows it stopped at.

The fix is always the same: **append a unique column** as the last sort key, usually the primary key, and include it in the cursor. `sort=-created_at` is implemented as `ORDER BY created_at DESC, id DESC`, and the cursor carries both values.

### Hands-on: three cursor rules over tied timestamps

Twelve events, sorted by `created_at` descending, where several share the same second. The walk uses pages of 4 and three different rules for "rows after the cursor".

```js title="tie-breaker-cursors.js"
// Twelve events sorted by created_at descending; several share the same second.
// Page through with limit 4 using three different cursor rules.
const events = [
  [1, '10:00:05'], [2, '10:00:05'], [3, '10:00:05'], [4, '10:00:04'], [5, '10:00:04'],
  [6, '10:00:04'], [7, '10:00:04'], [8, '10:00:04'], [9, '10:00:03'], [10, '10:00:02'],
  [11, '10:00:02'], [12, '10:00:01'],
].map(([id, t]) => ({ id, t }));
const desc = (a, b) => b.t.localeCompare(a.t) || b.id - a.id;      // created_at DESC, id DESC

function walk(label, after) {
  const seen = [];
  let cursor = null;
  for (let page = 0; page < 8; page++) {                            // safety cap on pages
    const rows = [...events].sort(desc).filter(e => !cursor || after(e, cursor)).slice(0, 4);
    if (!rows.length) break;
    seen.push(...rows.map(r => r.id));
    cursor = rows[rows.length - 1];
  }
  const missing = events.map(e => e.id).filter(id => !seen.includes(id));
  console.log(`${label.padEnd(28)} got ${String(seen.length).padStart(2)} rows, ` +
    `missing [${missing}], ${seen.length > new Set(seen).size ? 'has duplicates' : 'no duplicates'}`);
}
walk('created_at < last', (e, c) => e.t < c.t);
walk('created_at <= last', (e, c) => e.t <= c.t);
walk('(created_at, id) < last', (e, c) => e.t < c.t || (e.t === c.t && e.id < c.id));
```

```output
created_at < last            got  8 rows, missing [4,5,6,7], no duplicates
created_at <= last           got 32 rows, missing [4,9,10,11,12], has duplicates
(created_at, id) < last      got 12 rows, missing [], no duplicates
```

- **`created_at < last`** stops the first page at event 8 (time 10:00:04), then asks for rows strictly before 10:00:04, silently skipping events 7, 6, 5 and 4, which share that second. No error, just missing data, which in a sync job means records never reach the other system.
- **`created_at <= last`** re-reads the same tied rows forever: the walk returns 8, 7, 6, 5 on every page and only stops because the simulation caps it at eight pages. A real client loops until its own timeout.
- **`(created_at, id) < last`** returns all twelve exactly once, because the pair is unique and its order is total.

### Other sources of instability

- **Mutable sort keys.** Sorting by `updated_at`, `likes` or a relevance score means rows move while a client pages. A row updated after it was read jumps ahead of the cursor and is read again; a row that moves behind the cursor is missed. For sync jobs that *must* sort by `updated_at` (to fetch changes), accept and handle duplicates by making consumers idempotent, and overlap windows slightly rather than risk skips. For user-facing rankings, either accept some movement or page over a snapshot of the ranking (see the next section).
- **NULLs.** Where NULLs sort is database-specific. PostgreSQL places NULLs last in ascending order and first in descending order by default; MySQL does the opposite. A cursor comparison with a NULL value is never true in SQL, so a keyset walk over a nullable column silently stops at the NULLs. Either make sort columns `NOT NULL`, or sort with explicit `NULLS LAST` and handle the NULL segment in the cursor logic.
- **Collation.** String ordering depends on the collation (`'a' < 'B'`?). The API, the database and the index must agree, and a database upgrade that changes collation rules can reorder rows and corrupt indexes.
- **Index direction.** A B-tree can be scanned in either direction, so an index on `(created_at, id)` serves both `ASC, ASC` and `DESC, DESC`. Mixed directions, such as `ORDER BY priority DESC, id ASC`, need an index declared with those directions.
- **Expressions.** Sorting by a computed value (`lower(name)`) needs an expression index on the same expression ([[c7-expression-indexes]]).

### The sort parameter

The common public convention is `sort=field` for ascending and `sort=-field` for descending, with several fields comma-separated: `sort=-priority,created_at`. The server validates each field against a whitelist that maps public names to columns, rejects unknown fields with `400`, applies a documented default when the parameter is omitted (usually newest first), and always appends the unique tie-breaker itself, so clients cannot produce an unstable order by accident. Some APIs restrict sorting to fields with suitable indexes for large collections and say so in the documentation.

```quiz
Q: A sync job pages through `GET /v1/customers?sort=updated_at` with a cursor that holds only the last `updated_at` value and a `>` comparison. Thousands of customers are updated by a nightly batch within the same second. What happens?
- [ ] Nothing; `updated_at` values are unique in practice
- [x] When a page boundary falls inside a group of customers sharing one `updated_at` second, the rest of that group is skipped and never synced
- [ ] The job reads the same page forever
- [ ] The database returns an error because the sort is not unique
> With a strict `>` and only the timestamp in the cursor, the next page starts after the last timestamp, so tied rows after the boundary are lost; the `>=` variant would instead re-read the same rows endlessly when the tie group is larger than a page. Batch updates make large tie groups common. The fix is a unique tie-breaker in both the ORDER BY and the cursor: `ORDER BY updated_at, id` with `(updated_at, id) > (last_ts, last_id)`. Databases never reject non-unique sorts; they just make no promise about the order of ties.
```

## Pagination under concurrent writes {#d6-pagination-consistency}

**Pagination under concurrent writes** is the question of what a client sees when items are inserted, deleted or changed between its page requests. A paginated read is not one query but many, spread over seconds or hours, and the data moves in between. Each method gives a different, specific guarantee, and an API should know and document which one it offers.

### What each method guarantees

- **Offset**: positions shift whenever rows are inserted or deleted *before* the current offset. An insert ahead of the reader pushes everything down one place, so the first row of the next page is a row already seen (**duplicate**). A delete ahead of the reader pulls everything up, so a row never seen slides into the previous page's range (**skip**).
- **Keyset**: the cursor is a position in key space, not a count, so inserts and deletes elsewhere do not move it. A walk returns **every row that existed for the whole walk and whose sort key did not change, exactly once**. Rows inserted behind the cursor (in the part already read) are not returned; rows inserted ahead of it are. Rows deleted before being reached are not returned, which is correct. Rows whose sort key changes can be missed or repeated.
- **Snapshot**: the walk reads a frozen view, so it is exactly consistent as of one moment, at the cost of keeping that view alive.

### Hands-on: paging a live feed

A feed of 20 posts, newest first, read in pages of 5. Between the reader's requests, other users publish two new posts, then delete two posts the reader has already seen, then publish one more.

```js title="paging-a-live-feed.js"
// A feed sorted newest first (by id). A client reads it in pages of 5 while other users
// post new items and delete old ones between the client's requests.
function run(method) {
  let rows = Array.from({ length: 20 }, (_, i) => 20 - i);       // ids 20..1
  let nextId = 21;
  const between = [
    () => { rows.unshift(nextId++, nextId++); },                   // two new posts on top
    () => { rows = rows.filter(id => id !== 19 && id !== 18); },   // two already-read posts deleted
    () => { rows.unshift(nextId++); },                             // another new post
  ];
  const seen = [];
  let offset = 0, lastId = Infinity;
  for (let page = 0; ; page++) {
    const sorted = [...rows].sort((a, b) => b - a);
    const result = method === 'offset'
      ? sorted.slice(offset, offset + 5)
      : sorted.filter(id => id < lastId).slice(0, 5);
    if (result.length === 0) break;              // an empty page ends the walk
    seen.push(...result);
    offset += 5;
    lastId = result[result.length - 1];
    if (between[page]) between[page]();
  }
  const dupes = seen.filter((id, i) => seen.indexOf(id) !== i);
  const presentAllAlong = Array.from({ length: 20 }, (_, i) => 20 - i)
    .filter(id => rows.includes(id));                              // never deleted
  const skipped = presentAllAlong.filter(id => !seen.includes(id));
  console.log(`${method.padEnd(6)} returned ${seen.join(' ')}`);
  console.log(`       duplicates [${dupes}]  skipped [${skipped}]`);
}
run('offset');
run('keyset');
```

```output
offset returned 20 19 18 17 16 17 16 15 14 13 10 9 8 7 6 6 5 4 3 2 1
       duplicates [17,16,6]  skipped [12,11]
keyset returned 20 19 18 17 16 15 14 13 12 11 10 9 8 7 6 5 4 3 2 1
       duplicates []  skipped []
```

Offset shows both failure modes. After the two new posts, offset 5 starts two places earlier in the old ordering, so 17 and 16 are shown again. After two already-read posts are deleted, offset 10 starts two places later, so 12 and 11 are never shown. The final new post duplicates 6. The reader saw 21 items, three of them twice, and missed two that existed the whole time. Keyset returned each of the original 20 exactly once. It did not return the three new posts either, because they are newer than where the reader started; a feed shows those with a "3 new posts" banner at the top, which is fetched with a separate query for rows *newer* than the first item the client has.

### Stronger guarantees and what they cost

When "every row that existed throughout, exactly once" is not enough, for example a financial report that must add up or an export that must match a point in time, there are three ways to get a consistent view across pages:

| Approach | How it works | Consistency | Cost and limits |
|---|---|---|---|
| **Keyset with an upper bound** | First request records `as_of = now()`; every page adds `created_at <= as_of` (works for append-mostly data) | Excludes rows created during the walk; updates and deletes still visible | Cheap; only helps when rows have an immutable creation time |
| **Database snapshot** | Hold one transaction at `REPEATABLE READ` for the whole walk, or use an exported snapshot or point-in-time read | Exact view as of one moment | Long-running transactions in PostgreSQL hold back cleanup of dead rows and cause bloat ([[c7-long-transactions]]); impractical for walks driven by slow clients |
| **Materialised result set** | Run the query once, store the ordered list of matching IDs (or the rows) with a time-to-live, and page over that copy | Exact as of query time | Storage per active walk, expiry handling; Elasticsearch's point-in-time and DynamoDB-style exports are versions of this |

For user-facing lists, keyset's guarantee is almost always the right level. For exports and reconciliation, use a snapshot or an upper bound, as in [[d6-export-jobs]].

### Replicas: the hidden concurrency

There is another source of inconsistency that has nothing to do with writes during the walk: **replication lag**. If page 1 is served by the primary and page 2 by a read replica that is two seconds behind, rows written in those two seconds appear on page 1 and are absent from the replica when page 2's query runs, and rows near the boundary can be skipped or repeated even with keyset pagination. Lists that clients page through should either read consistently from one place (pin a pagination session to one replica, or to the primary) or carry a **freshness token** in the cursor, such as the replication position the first page was read at, so later pages wait for or choose a replica that has caught up. [[d4-replication-lag]] and [[d4-session-guarantees]] explain the underlying guarantees.

```mermaid title="A cursor that remembers how fresh the first page was"
sequenceDiagram
    participant C as Client
    participant A as API
    participant P as Primary
    participant R as Replica
    C->>A: GET /v1/events?limit=50
    A->>P: query page 1, note WAL position 0/5A1
    A-->>C: page 1, cursor includes position 0/5A1
    C->>A: GET /v1/events?cursor=...
    A->>R: replica at 0/59F is behind 0/5A1
    A->>P: fall back to the primary for page 2
    A-->>C: page 2, consistent with page 1
```

Notice that the cursor carries a database position, not just sort keys, and the API uses it to refuse a replica that would show an older world than page 1 did.

```quiz
Q: An activity feed uses keyset pagination on `(created_at, id)`. While a user scrolls, 40 new activities are created and 10 activities the user has not reached yet are deleted. Which statement is true?
- [ ] The user sees duplicates, because 40 inserts shift later pages by 40 positions
- [ ] The user misses 10 older activities that still exist, because the deletes shift positions
- [x] The user sees each surviving older activity exactly once, none of the deleted ones, and none of the 40 new ones until the feed checks for newer items
- [ ] Keyset pagination fails with an error when rows are deleted
> Keyset cursors mark a position in key space, so inserts and deletes do not move it. The deleted activities are simply not found when the walk reaches their position, which is correct, and new activities sort before the starting point, so a separate "newer than the first item" query is needed to show them. Duplicates and skips caused by shifting positions are the behaviour of offset pagination.
```

## Async exports for huge result sets {#d6-export-jobs}

An **asynchronous export** is an operation that produces a complete result set as a file, in the background, instead of having the client page through it: the client requests the export, receives a job resource, and later downloads the finished file. It is the right design when a client needs *all* of a large result (a year of transactions, every customer for a migration, an audit log for compliance) and paging through it would take hours, exhaust rate limits, or need a consistency guarantee that pages cannot give.

### Why paging is the wrong tool for "everything"

Worked estimate. A merchant asks for all 50 million orders. Each order serialises to about 300 bytes of CSV.

- **Size**: 50,000,000 × 300 B = 15 GB uncompressed. CSV of this kind typically compresses 4 to 10 times with gzip, so roughly 2 to 4 GB to download.
- **Via the paginated API**: at the maximum page size of 100 and a rate limit of 10 requests per second, 50,000,000 / (100 × 10) = 50,000 seconds, about **14 hours**, and 500,000 requests, each with authentication, logging and per-request overhead, plus a client that must survive network failures halfway through.
- **Via an export job**: a server-side worker reading in chunks of 10,000 rows from a replica at, say, 50,000 rows per second takes 50,000,000 / 50,000 = 1,000 seconds, about **17 minutes**, writes compressed parts directly to object storage, and the client downloads a few files over a fast, resumable connection.

The export is faster, cheaper for the database (sequential keyset reads of large chunks rather than half a million small queries), and easier for the client.

### The design

```mermaid title="An export job from request to download"
sequenceDiagram
    participant C as Client
    participant A as Exports API
    participant J as Job store
    participant W as Export worker
    participant S as Object storage
    C->>A: POST /v1/exports (filter, format, Idempotency-Key)
    A->>J: create job QUEUED, capture tenant, filter, as_of
    A-->>C: 202 Accepted, Location: /v1/exports/exp_77
    W->>J: claim job, status RUNNING
    W->>S: write part files chunk by chunk, checkpoint each
    W->>J: status SUCCEEDED, file list, expires_at
    C->>A: GET /v1/exports/exp_77
    A-->>C: SUCCEEDED, short-lived download URLs
    C->>S: download parts
```

Notice that the API itself never streams the data: it records the request, and a worker writes to object storage, from which the client downloads through short-lived **pre-signed URLs**. The API servers stay free to answer ordinary requests.

The decisions that make an export robust:

- **Freeze the query at request time.** Store the filter, the caller's tenant and permissions as they were, and an `as_of` timestamp. The export then means "orders matching this filter, created up to 10:00:00", which is reproducible and does not grow while it runs. For exact consistency across updates, read from a snapshot, but prefer an `as_of` bound plus chunked reads over one transaction held open for an hour.
- **Walk in keyset chunks**, never offsets, for the reasons in [[d6-offset-vs-cursor]].
- **Checkpoint** after each chunk is durably written: store the last key written in the job record. A worker that crashes is replaced by another that resumes from the checkpoint instead of starting over.
- **Make each chunk's write idempotent**, for example by naming each part file after its first key, so a chunk that was written but not checkpointed before a crash is simply overwritten when it is redone.
- **Write in a streaming format** (CSV, newline-delimited JSON, or a columnar format such as Parquet for analytics), compressed, split into parts of bounded size.
- **Deliver securely**: download URLs that expire in minutes, files that are deleted after a retention period (often 7 to 30 days), access checked when the download link is requested, and sensitive columns excluded unless the caller's role allows them.
- **Protect the system**: run exports on read replicas or dedicated capacity, limit concurrent exports per tenant, and deduplicate identical requests (the same filter and `as_of` from the same tenant returns the existing job).
- **Notify** when done: the job resource for polling, plus a webhook or email for long exports.

### Hands-on: a crash between write and checkpoint

The simulation exports 1,050 rows in keyset chunks of 200. The first worker dies after writing its fourth part but before saving the checkpoint for it, which is the most awkward moment for a crash. A second worker then picks up the job.

```js title="checkpointed-export.js"
// An export job walks 1,050 matching rows in keyset chunks of 200, writing each chunk as a part
// file and then saving a checkpoint (the last key written). The worker crashes once, between
// writing part 4 and saving its checkpoint.
const rows = Array.from({ length: 1050 }, (_, i) => ({ id: i + 1, total: (i * 37) % 500 }));
const job = { id: 'exp_77', status: 'QUEUED', checkpoint: 0, parts: [], attempts: 0 };
const CHUNK = 200;

function runWorker(crashAfterChunks) {
  job.attempts++;
  job.status = 'RUNNING';
  let chunks = 0;
  for (;;) {
    const chunk = rows.filter(r => r.id > job.checkpoint).slice(0, CHUNK);  // keyset, not OFFSET
    if (!chunk.length) { job.status = 'SUCCEEDED'; return; }
    // Write the part under a name derived from its first key, so a rewrite replaces it.
    const name = `part-${String(chunk[0].id).padStart(6, '0')}.csv`;
    job.parts = job.parts.filter(p => p.name !== name).concat({ name, rows: chunk });
    chunks++;
    if (chunks === crashAfterChunks) {                 // dies after writing, before checkpointing
      job.status = 'RUNNING (worker died)'; return;
    }
    job.checkpoint = chunk[chunk.length - 1].id;      // saved only after the part is durable
  }
}
runWorker(4);
console.log(`attempt 1: ${job.status}, checkpoint ${job.checkpoint}, parts ${job.parts.length}`);
runWorker(Infinity);                                   // the job is picked up again
const ids = job.parts.flatMap(p => p.rows.map(r => r.id));
console.log(`attempt 2: ${job.status}, checkpoint ${job.checkpoint}, parts ${job.parts.length}`);
console.log(`rows exported ${ids.length}, unique ${new Set(ids).size}, ` +
  `parts ${job.parts.map(p => p.name).join(' ')}`);
```

```output
attempt 1: RUNNING (worker died), checkpoint 600, parts 4
attempt 2: SUCCEEDED, checkpoint 1050, parts 6
rows exported 1050, unique 1050, parts part-000001.csv part-000201.csv part-000401.csv part-000601.csv part-000801.csv part-001001.csv
```

The first worker wrote four parts, but the checkpoint still says 600, because it died before recording the fourth. The second worker resumes from 600, re-reads rows 601 to 800, and writes `part-000601.csv` again, which *replaces* the copy the first worker wrote instead of adding a second one. The final result has exactly 1,050 unique rows in six parts. Had parts been appended to one file, or named by a counter that restarts, the crash would have produced 200 duplicate rows. The ordering of "write the part, then save the checkpoint", together with deterministic part names, is what makes the export **exactly once in its output** despite **at-least-once processing**.

### When an export is not enough

Exports give a snapshot. Clients that need to stay in sync continuously are better served by an export for the initial load plus an **incremental feed** afterwards: a change stream, webhooks, or a list endpoint filtered by `updated_after` with a stable `(updated_at, id)` cursor and idempotent consumers. Change data capture from the database's log ([[d4-outbox-cdc]]) is the most reliable source for such a feed.

```quiz
Q: An export worker writes chunks of 10,000 rows to object storage and stores a checkpoint (the last key) in the job record. Which ordering and naming guarantees no duplicate rows in the output after a crash at any point?
- [ ] Save the checkpoint first, then write the chunk, appending to a single output file
- [x] Write the chunk to a part file named after its first key, then save the checkpoint
- [ ] Write the chunk to a part file named by an incrementing counter kept in worker memory, then save the checkpoint
- [ ] Write the chunk and save the checkpoint in either order, as long as both happen within one second
> Checkpoint-first loses data: a crash after the checkpoint but before the write skips that chunk. Write-then-checkpoint can redo a chunk after a crash, so the redo must overwrite the earlier copy rather than add to it; naming the part by its first key makes the redo write to the same name. A counter held in memory restarts or diverges after a crash, producing a differently named duplicate. Timing does not make two separate operations atomic.
```

## Failure walkthroughs

### A scraper walks deep offsets

1. A public product API offers `?page=N&size=100` over 20 million products. A competitor's scraper requests pages 1 to 200,000 with 20 parallel workers.
2. Early pages are fast. By page 50,000, each request skips 5 million index entries and takes about a second; 20 workers keep 20 such queries running permanently, and the database's CPU and buffer cache are dominated by them.
3. Ordinary users' queries slow down; the p99 latency of the product page climbs from 40 ms to 900 ms, and the on-call engineer sees "database CPU 95%".
4. Short-term fix: cap `page` at, say, 100, returning `400` with a code such as `PAGE_TOO_DEEP` beyond it, and rate-limit per client ([[d6-rate-limiting]]). Lasting fix: switch the public API to cursor pagination, so every request costs the same, and provide an export or a data feed for legitimate bulk consumers.

### A sync job loses records at a page boundary

1. A CRM integration syncs contacts nightly with `GET /contacts?updated_after=<last run>&sort=updated_at`, following a cursor that holds only `updated_at`.
2. A bulk import updates 3,000 contacts within the same second. The page boundary falls inside that group; the next page starts strictly after that second.
3. 2,700 contacts are never synced. Nobody notices until a salesperson finds stale data weeks later.
4. Fix: make the order total with `(updated_at, id)` in both the sort and the cursor, and overlap each run's start a little before the last run's end, relying on idempotent upserts on the consumer side to absorb duplicates.

### A deploy changes the default sort

1. A release changes the default sort of `/v1/orders` from `-created_at` to `-updated_at` "to show recent activity". The cursor format is unchanged.
2. Clients that are halfway through a walk send cursors containing `created_at` values; the new code interprets them as `updated_at` positions. Pages come back with arbitrary rows.
3. Fix: cursors carry a version and the sort they were issued for; the server rejects mismatched cursors with `400 INVALID_CURSOR` so clients restart cleanly. And changing a default sort is a behavioural breaking change ([[d6-backward-compatibility]]), so it belongs behind a new explicit sort option, not a silent default change.

### An export runs during a primary failover

1. A 40-minute export reads from a replica. Twenty minutes in, the primary fails and the replica it reads from is promoted, or briefly unavailable.
2. The worker's query fails; the job is retried by another worker, which resumes from the last checkpoint.
3. Because the export is bounded by `as_of` and reads in keyset chunks, resuming on a different node yields the same rows, provided that node has replayed past `as_of`. The worker checks the node's replication position before resuming; if it is behind `as_of`, it waits. The output has no gap and no duplicates.

## In real systems

- **Stripe** lists use cursor-style pagination by object ID with `starting_after` and `ending_before` parameters and a `has_more` flag.
- **Slack's Web API** uses opaque cursors returned in `response_metadata.next_cursor`.
- **GitHub's REST API** returns `Link` headers with `rel="next"` and related links for paginated endpoints; its GraphQL API uses Relay-style connections with `first`, `after` and `pageInfo`.
- **Google's API guidelines (AIP-158)** standardise `page_size`, `page_token` and `next_page_token`, with tokens that are opaque and tied to the original request.
- **Elasticsearch** caps `from + size` at 10,000 by default and recommends `search_after` with a point-in-time for deep or consistent paging.
- **Spring Data** offers both offset-based `Pageable` and, since Spring Data 3.1, keyset-based scrolling with `ScrollPosition` ([[c6-pagination]]).
- **Cloud data platforms and SaaS products** offer bulk export endpoints that produce files in object storage rather than expecting clients to page through everything.

## Trade-offs and alternatives

The core trade-off is **navigation flexibility against cost and consistency**. Offset gives page numbers and jumps at a cost that grows with depth and with duplicates and skips under writes. Keyset gives constant cost and clean behaviour under inserts and deletes, at the price of a total order, matching indexes and no random access. Snapshots give exact consistency at the cost of server-side state. Exports give efficient bulk transfer at the cost of latency and job infrastructure.

Alternatives worth knowing:

- **Time-window pagination** for append-only data such as logs and metrics: clients request fixed time ranges (`from`, `to`) instead of pages, which naturally bounds work and caches well.
- **Search engines** for text queries, relevance ranking and faceted filters, with their own paging (`search_after`).
- **Streaming responses** (newline-delimited JSON over a chunked response, or gRPC server streaming) for medium-sized results that a client consumes in one go; simpler than an export when the result takes seconds rather than minutes.
- **Change feeds** for clients that need to stay in sync rather than read everything once.

## Common mistakes

- **No maximum page size.** `limit=1000000` becomes a denial-of-service vector. Default, cap and document.
- **Offset pagination on large or public collections.** Deep pages overload the database and live data produces duplicates and skips. Use keyset cursors.
- **Sorting without a unique tie-breaker.** Rows with equal sort values are skipped or repeated. Always append the primary key, in the sort and in the cursor.
- **Cursors that clients can read and edit.** Clients start building them, and you can never change the format. Make them opaque, versioned and signed.
- **Cursors not bound to their query.** Reusing a cursor with different filters returns nonsense. Fingerprint the filter and sort into the cursor.
- **Exact total counts on huge tables.** The count costs more than the page. Omit, estimate or cap it.
- **Accepting arbitrary filter or sort fields.** Unindexed queries, `ORDER BY` injection and silent typos. Whitelist, type-check and reject unknown parameters.
- **Tenant from a query parameter.** One missing check exposes other tenants. Take it from the credentials.
- **Detecting the last page from a short page.** Post-query filtering makes short pages that are not last. Fetch `limit + 1`.
- **Mixing primary and lagging replicas within one walk.** Rows appear and vanish between pages. Pin the walk or carry a freshness position.
- **Making clients page through millions of rows.** Provide an export job.

## Interview perspective

Pagination comes up in nearly every API design discussion, usually as "how does the client get the list of X?" or as a follow-up: "what if there are a hundred million of them?". Interviewers want to hear cursor pagination with a clear reason, a page-size cap, a tie-breaker, the index that serves the query, and awareness of what happens when data changes.

> [!INTERVIEW] What a strong answer sounds like
> "`GET /v1/users/{id}/orders?limit=20&cursor=...`, newest first. Under the hood it's keyset pagination on `(created_at, id)` with an index on `(user_id, created_at DESC, id DESC)`, so every page is one index seek regardless of depth. The cursor is opaque, signed and bound to the filters. I fetch 21 rows to set `hasMore`, cap `limit` at 100 and don't return a total count, since counting millions of rows costs more than the page. Keyset also means no duplicates or skips when new orders arrive while the user scrolls. If someone needs all their orders, that's an export job that writes a file to object storage."

Questions you should expect, and what a strong answer covers:

- **"Offset or cursor?"** Cost per page (linear versus constant), behaviour under concurrent writes, and navigation needs; offset only for small or admin data.
- **"How do you implement a cursor for `ORDER BY created_at DESC`?"** Tie-breaker, row-value comparison or its expanded form, matching composite index, `limit + 1`, opaque encoding with the keys.
- **"Should you return the total count?"** Cost of exact counts, estimates or caps, and whether the UI really needs it.
- **"How would filtering work with pagination?"** Whitelisted typed parameters, AND semantics, indexes for common combinations, cursor bound to the filter, search engine for text.
- **"What if items are inserted while the user pages?"** Offset duplicates and skips; keyset guarantees; new-items banner; snapshots or `as_of` bounds when exact consistency is needed.
- **"A customer wants to download all their data."** Asynchronous export job with chunked keyset reads, checkpoints, object storage and expiring links.

Follow-ups interviewers push on: "How do you paginate backwards?", "How do you let users jump to page 50?", "What if the sort field can change?", "How do you stop a scraper from walking your whole catalogue?" and "Your replica lags; what does the user see on page 2?".

Mistakes that cost candidates: returning unbounded lists; proposing `OFFSET` for a feed of billions of items without noticing the cost; forgetting the tie-breaker; claiming cursor pagination needs `OFFSET` internally; and adding a total count to every list by reflex.

## Practice

### Easy: write the keyset query

A `messages` table has columns `(id, channel_id, sent_at, body)`. The endpoint `GET /v1/channels/{id}/messages?limit=50` returns messages newest first. (1) Write the SQL for the first page and for the page after a cursor holding `(sent_at = '2026-12-18T08:00:00Z', id = 9120)`. (2) Which index serves both? (3) How do you know whether to return a next cursor?

> [!HINT] Hint
> Equality on the channel, then the two sort columns in the sort's direction; and one extra row.

> [!HINT] Solution
> (1) First page: `SELECT id, sent_at, body FROM messages WHERE channel_id = $1 ORDER BY sent_at DESC, id DESC LIMIT 51`. Next page: the same with `AND (sent_at, id) < ('2026-12-18T08:00:00Z', 9120)` added to the `WHERE` clause (or the expanded form `sent_at < $2 OR (sent_at = $2 AND id < $3)`). (2) A composite index on `(channel_id, sent_at DESC, id DESC)`; an index on `(channel_id, sent_at, id)` also works because B-trees can be scanned backwards. (3) If 51 rows come back, there is another page: return the first 50 and a cursor built from the 50th row's `(sent_at, id)`. If 50 or fewer come back, omit the cursor and set `hasMore` to false.

### Medium: fix a product listing

An e-commerce site's category page uses `GET /v1/products?category=lamps&sort=price&page=N&size=24`. Problems reported: (a) shoppers sometimes see the same lamp on two consecutive pages; (b) page 400 of the "all products" category takes 3 seconds; (c) a typo `?sort=prcie` returns products in an arbitrary order with no error; (d) merchandisers want "jump to page 10". Diagnose each and propose a redesign, including the index.

> [!HINT] Hint
> Two of the symptoms share one root cause. Think about what happens when many lamps cost the same, and when prices change.

> [!HINT] Solution
> (a) Ties: many lamps share a price, and the sort has no tie-breaker, so tied lamps can come back in different orders on different page queries; prices also change during browsing. Fix: `ORDER BY price ASC, id ASC`. (b) Deep offset: page 400 skips 9,576 rows per request in "all products", and the index may not serve the sort. Fix: keyset pagination on `(price, id)` for the "next" path, with an index on `(category_id, price, id)`. (c) Unvalidated sort: whitelist `price`, `-price`, `newest`, `rating`; reject unknown values with `400 INVALID_SORT`; append `id` automatically. (d) Page numbers: keep keyset for infinite scroll and the "next" button, and allow a capped offset (pages 1 to 20 only) for the jump control, where the cost is bounded; beyond that, offer price-range filters as a way to jump by value. Price changes while browsing can still move a lamp across a boundary; for a shop this is acceptable and much rarer once ties are fixed.

### Hard: design the audit-log API for a compliance team

A SaaS product stores an audit log: 2 billion events across 30,000 tenants, growing by 20 million a day, each event about 500 bytes. Requirements: (1) admins browse their tenant's recent events in the UI with filters by actor, action type and time range; (2) a tenant's SIEM (security monitoring system) must receive every event exactly once, continuously, with at most a few minutes' delay; (3) auditors can request "all events for tenant T between two dates" for a regulator, which may be 100 million events, and the result must be complete and reproducible. Design the endpoints, pagination method, cursor contents, indexes, consistency guarantees and the export, with estimates.

> [!HINT] Hint
> Three consumers, three access patterns: interactive browsing, incremental sync and bulk extraction. Audit events are append-only, which makes some consistency problems disappear.

> [!HINT] Solution
> **Model.** Events are immutable and append-only, each with a unique, time-ordered `id` (for example a UUIDv7 or a Snowflake-style ID) and an `occurred_at`. Partition storage by time (monthly) and index per tenant.
>
> **(1) Browsing.** `GET /v1/audit-events?actor=...&action=...&from=...&to=...&limit=50`, newest first, keyset on `(occurred_at, id)`, `limit` capped at 200, no total count. Indexes: `(tenant_id, occurred_at DESC, id DESC)` as the base, plus `(tenant_id, actor_id, occurred_at DESC, id DESC)` and `(tenant_id, action, occurred_at DESC, id DESC)` for the two common filters. Time ranges are half-open and required to be at most 90 days for interactive queries, so every query is bounded. Cursor: version, `(occurred_at, id)`, filter fingerprint, signature. Because events are append-only, keyset browsing never duplicates or skips.
>
> **(2) Continuous sync.** A separate feed ordered by ingestion, not by `occurred_at`, because events can arrive late (a mobile client's event from an hour ago): `GET /v1/audit-events/feed?cursor=...` ordered by a monotonically increasing per-tenant sequence number assigned at insert time. The cursor holds the last sequence number delivered. The SIEM polls every 30 to 60 seconds, or the product pushes via webhooks with the same sequence numbers so the receiver can detect gaps and deduplicate. Exactly-once *processing* is the consumer's job: deliveries are at-least-once, and the sequence number makes duplicates detectable. Volume: 20 million events a day across 30,000 tenants averages under 700 per tenant per day, but large tenants may have 2 million a day, about 23 per second, which pages of 1,000 every 30 seconds absorb easily.
>
> **(3) Regulator export.** `POST /v1/audit-exports` with tenant (from credentials), `from`, `to` and an idempotency key → `202` and `/v1/audit-exports/{id}`. Because events are immutable and the range ends in the past, the result is reproducible; if `to` is in the future or very recent, clamp it to `now() - late-arrival window` and record that `as_of`. The worker walks `(occurred_at, id)` in chunks of 50,000 from a replica, checkpointing the last key, writing compressed NDJSON parts named by first key, plus a manifest with counts and a checksum per part so the auditor can verify completeness. Size: 100 million × 500 B = 50 GB raw, roughly 5 to 10 GB gzipped. At 100,000 rows per second the walk takes about 1,000 seconds, around 17 minutes, plus upload time. Files are kept for 30 days behind expiring download URLs, access is logged (an audit log of the audit export), and exports are limited to two concurrent per tenant.

## Quick revision {#quick-revision}

- Paginate every list: default `limit`, enforced maximum, continuation token, `hasMore` from fetching `limit + 1`, documented default sort. `Link` header with `rel="next"` optional; Relay connections in GraphQL.
- Total counts are expensive (PostgreSQL `COUNT(*)` visits every matching row): omit, estimate, cap or cache.
- Offset: `LIMIT n OFFSET k`, cost O(k + n), reads and discards k rows; allows page numbers; duplicates and skips under inserts and deletes. Deep offsets overload databases (summed walk is quadratic).
- Keyset: `WHERE (sort_key, id) < (last_key, last_id) ORDER BY sort_key DESC, id DESC LIMIT n + 1`, cost O(log n + limit) with a matching composite index; constant per page; no page jumps; backwards by reversing comparison and sort.
- Cursor: opaque, versioned, contains all sort keys including the tie-breaker, bound to the query by a fingerprint, signed (HMAC) or encrypted; not a substitute for tenant filtering.
- Filters: whitelisted names, typed values, AND across fields and OR within one, half-open UTC ranges, bind parameters, sort names mapped to fixed columns, tenant from credentials, unknown parameters rejected with `400`. Index rule of thumb: equality columns, then sort columns, then range columns. Text search goes to a search engine.
- Stable sort: total order (append the unique id), deterministic, immutable keys preferred; watch NULL ordering (PostgreSQL: NULLs last for ASC, first for DESC), collation, index direction.
- Under writes: offset duplicates/skips; keyset returns every row that existed throughout with an unchanged key exactly once, and misses rows inserted behind the cursor; stronger guarantees need an `as_of` bound, a database snapshot (beware long transactions) or a materialised result set. Replica lag can break consistency between pages: pin the walk or carry a replication position in the cursor.
- Exports: `202` + job; freeze filter, tenant and `as_of` at request time; keyset chunks; checkpoint after each durable write; deterministic part names so redone chunks overwrite; compressed parts in object storage; expiring URLs; retention, quotas and deduplication. Pair with a change feed for continuous sync.

## Key takeaways {#key-takeaways}

- Every list endpoint needs a capped page size and a way to continue; unbounded lists are outages waiting for data to grow.
- Offset pagination's cost grows with depth and it shifts under writes; keyset pagination costs the same on every page and stays stable.
- A sort is only safe for pagination if it is total: always add a unique tie-breaker to the sort and the cursor.
- Cursors should be opaque, versioned, signed and tied to their query, so you can change the implementation and clients cannot misuse them.
- Filters and sorts are a query language you are publishing: whitelist them, type them, parameterise them and back them with indexes.
- Know the consistency guarantee you offer, including the effect of replicas, and use snapshots or `as_of` bounds when results must add up.
- When a client needs everything, give it an asynchronous, checkpointed export to object storage instead of a million page requests.
