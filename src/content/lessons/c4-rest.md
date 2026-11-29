---
summary: REST is the architectural style behind most public HTTP APIs, built on resources with URLs, standard HTTP methods and self-describing representations. You will learn the constraints that make it work, how to design resources, pagination, errors and versioning, how JSON, OpenAPI and Problem Details fit in, and when RPC or GraphQL over HTTP is the better tool.
difficulty: intermediate
minutes: 80
objectives:
  - Explain the REST constraints and what each one buys a client, a cache or a server fleet
  - Design resource URLs, choose HTTP methods and status codes, and use ETags for safe concurrent updates
  - Implement cursor pagination and a consistent error and versioning policy for a public API
  - Identify JSON interoperability pitfalls such as large integers, dates and duplicate keys
  - Compare REST with RPC styles and GraphQL over HTTP and choose between them for a given client
  - Describe an API with OpenAPI and return errors as RFC 9457 Problem Details
---

## Introduction

Almost every backend you build will expose an API over HTTP, and almost every API you call will be described as "RESTful". A mobile app loads `GET /v1/orders?status=open`, a partner system creates a shipment with `POST /v1/shipments`, a browser deletes a draft with `DELETE /v1/drafts/17`. Behind these calls is a set of design decisions: what the URLs name, what each method means, what the response looks like, how errors and pages are reported, and how the API changes without breaking the clients already using it.

**REST** (Representational State Transfer) is the name Roy Fielding gave in his 2000 doctoral dissertation to the architectural style of the Web itself. He was describing why the Web scaled to millions of independently written clients and servers: everything is a **resource** with an identifier (a URL), every resource is manipulated through the same small set of operations (HTTP methods), and what travels is a **representation** of the resource (an HTML page, a JSON document) along with metadata saying how it may be cached. An API that follows those rules gets the Web's infrastructure — caches, proxies, CDNs, browsers, generic tooling — for free.

In practice, "REST API" usually means something looser: JSON over HTTP, with nouns in URLs and HTTP methods used for their intended meaning. That pragmatic version is what this lesson teaches you to design well, while being honest about where it departs from Fielding's definition. You will also meet the neighbours of REST: **JSON** as the dominant format, **RPC** as the main alternative style, **OpenAPI** for writing the contract down, **Problem Details** for errors, and **GraphQL over HTTP** for clients that need flexible queries. gRPC, the binary RPC framework used between services, has its own lesson in [[c4-grpc]].

## Before you start

- [[c4-http]] — requests, responses, headers and the request/response cycle; REST is a way of using them.
- [[c4-http-methods]] and [[c4-method-properties]] — what `GET`, `PUT`, `POST`, `PATCH` and `DELETE` mean, and which are safe and idempotent.
- [[c4-status-codes]] — the status code classes; this lesson chooses among them.
- [[c4-http-caching]] and [[c4-etag-last-modified]] — `Cache-Control` and validators, which REST relies on.
- [[c4-content-negotiation]] — how `Accept` and `Content-Type` choose a representation.

## The intuition

Think of a library catalogue. Every book has a call number that never changes (`/books/823.8-DIC`). You do not ask the librarian to "runBookFetchingProcedure"; you go to the call number and *read* it, *add* a new book to a shelf, *replace* a catalogue card, or *remove* a book. Those four or five operations work on any book, any shelf, any card, and anyone who knows how a library works can use any library. Cards also carry a "last revised" stamp, so you can tell whether the photocopy you made yesterday is still current.

REST maps onto this directly. The call number is the URL. The small set of operations is the HTTP method set. The photocopy is a representation, and the "last revised" stamp is an `ETag` or `Last-Modified` header. Because the operations are uniform, a stranger — a cache, a proxy, a code generator, a new developer — can reason about any REST API without reading its source.

The analogy stops working at actions that are not about reading or replacing a thing. "Renew my loan" or "transfer this book to another branch" are processes, not documents. REST handles them by modelling the process itself as a resource (a *loan renewal*, a *transfer*), and where that feels forced, pragmatic APIs fall back on an RPC-style action endpoint. Both choices appear later in this lesson.

## The REST constraints

Fielding defined REST as a set of constraints. Each one removes a freedom from the designer and buys a property in return. Knowing the trade behind each makes design decisions much easier to justify.

| Constraint | What it requires | What it buys |
|---|---|---|
| Client–server | UI concerns stay in the client, data and rules in the server | Each side evolves and scales independently |
| Stateless | Each request carries everything needed to process it | Any server instance can handle any request; easy horizontal scaling and retries |
| Cacheable | Responses say whether and for how long they may be reused | Caches and CDNs absorb reads; lower latency |
| Uniform interface | Resources, identifiers, standard methods, self-describing messages, hypermedia | Generic intermediaries and tools work with every API |
| Layered system | A client cannot tell whether it talks to the origin or an intermediary | Load balancers, gateways and CDNs can be inserted freely |
| Code on demand (optional) | Servers may send executable code | Rare in APIs; it is how browsers run JavaScript |

**Statelessness** is the constraint most often misunderstood. It does not mean the server stores nothing — the server stores *resource state* (orders, users, balances) in its database. It means the server keeps no *conversation state* about a particular client between requests. Request 2 must not depend on the server remembering request 1. That is why REST APIs send a bearer token on every call instead of relying on a server-side session ([[c4-sessions]] explains the session model this replaces). The pay-off is concrete: a load balancer can send each request to any of fifty instances, and a failed request can be retried on a different one.

**Cacheability** means every response is explicitly labelled. A `GET /v1/products/42` might return `Cache-Control: public, max-age=60` so a CDN serves it for a minute; a `GET /v1/me` returns `Cache-Control: private, no-store` so shared caches never keep it. An API that sends no cache headers is not uncacheable — some caches apply heuristics — so be explicit.

## Resources, Representations & Uniform Interface {#c4-rest-resources}

A **resource** is anything important enough to be named: an order, a customer, the collection of a customer's orders, today's exchange rates, a search result. A **representation** is a snapshot of a resource's state in a particular format, sent in a request or response body together with metadata such as `Content-Type` and `ETag`. The **uniform interface** is the rule that every resource is reached and manipulated in the same way: by its URL, with the standard HTTP methods, using self-describing messages. Those three ideas are the core of REST design.

### Naming resources

URLs name things, not actions. The HTTP method supplies the verb.

| Intent | RPC-style URL | Resource-style request |
|---|---|---|
| List a customer's orders | `POST /getOrdersForCustomer` | `GET /v1/customers/7/orders` |
| Create an order | `POST /createOrder` | `POST /v1/orders` |
| Read one order | `GET /fetchOrder?id=991` | `GET /v1/orders/991` |
| Change the delivery address | `POST /updateOrderAddress` | `PATCH /v1/orders/991` |
| Cancel an order | `POST /cancelOrder` | `POST /v1/orders/991/cancellation` or `PATCH` with `{"status":"cancelled"}` |

A few conventions keep URL design consistent. Use plural nouns for collections (`/orders`) and an identifier for a member (`/orders/991`). Nest only to express real ownership, and rarely more than one level (`/customers/7/orders` is clear; `/customers/7/orders/991/items/3/discounts` is hard to evolve). Use query parameters for filtering, sorting and paging a collection (`?status=open&sort=-createdAt`), not for identifying a resource. Prefer opaque, stable identifiers: a URL should keep working after a product is renamed, so `/products/8f3a…` ages better than `/products/blue-kettle`.

### Methods and their contracts

The uniform interface works because each method has a fixed meaning, defined in RFC 9110, that every client and intermediary relies on ([[c4-method-properties]] covers this in depth).

| Method | Typical use | Safe | Idempotent | Typical success |
|---|---|---|---|---|
| `GET` | Read a resource or collection | yes | yes | `200 OK` |
| `HEAD` | Read headers only | yes | yes | `200 OK` |
| `POST` | Create a member in a collection; trigger a process | no | no | `201 Created` + `Location`, or `202 Accepted` |
| `PUT` | Replace the whole resource at a known URL (or create it there) | no | yes | `200 OK`, `204 No Content`, or `201 Created` |
| `PATCH` | Change part of a resource | no | not guaranteed | `200 OK` or `204 No Content` |
| `DELETE` | Remove a resource | no | yes | `204 No Content` |

**Safe** means the client does not request any change, so crawlers, prefetchers and caches may issue the request freely. **Idempotent** means sending the request twice has the same effect on the server as sending it once. Idempotency is what makes retries safe: if a `PUT` times out, the client can resend it. A `POST` that creates an order cannot be blindly resent, because the second one may create a second order. The standard fix is an **idempotency key** — a client-generated unique value in an `Idempotency-Key` header (an IETF draft, widely used by payment APIs) that the server remembers so a retried request returns the original result instead of repeating the effect ([[c12-idempotency-keys]] covers the server-side store).

`PUT` versus `PATCH` is a favourite interview question. `PUT` sends the complete new representation: fields you omit are reset or removed. `PATCH` sends a description of changes. Two standard patch formats exist. **JSON Merge Patch** (RFC 7396, media type `application/merge-patch+json`) sends a partial document where present keys are set and `null` removes a key — simple, but it cannot set a value to `null` or edit one element of an array. **JSON Patch** (RFC 6902, `application/json-patch+json`) sends a list of operations such as `{"op":"replace","path":"/address/city","value":"Leeds"}`, which is more precise and can include a `test` operation that makes the patch conditional.

### Representations and content negotiation

The same order can be represented as JSON for an app, CSV for an export, or PDF for an invoice. The client states what it accepts; the server states what it sent:

```http title="Content negotiation"
GET /v1/orders/991 HTTP/1.1
Host: api.example.com
Accept: application/json

HTTP/1.1 200 OK
Content-Type: application/json
ETag: "v3"
Cache-Control: private, max-age=0

{"id":"991","status":"paid","total":{"amount":"42.00","currency":"GBP"}}
```

**Self-describing messages** means the response carries enough metadata for any recipient to process it: `Content-Type` says how to parse the body, `Cache-Control` says how long it may be reused, and `ETag` identifies the version. Nothing depends on an out-of-band agreement such as "responses from this endpoint are always JSON even though the header says text/plain".

### Optimistic concurrency with ETags

Two support agents open order 991 at the same time. Both edit it, and both save. Without protection, the second save silently overwrites the first — the **lost update** problem. REST solves it with conditional requests ([[c4-etag-last-modified]]):

```mermaid title="ETag-based optimistic concurrency"
sequenceDiagram
  participant A as Agent A
  participant B as Agent B
  participant API as Orders API
  A->>API: GET /v1/orders/991
  API-->>A: 200 ETag "v3"
  B->>API: GET /v1/orders/991
  API-->>B: 200 ETag "v3"
  A->>API: PATCH /v1/orders/991 If-Match "v3"
  API-->>A: 200 ETag "v4"
  B->>API: PATCH /v1/orders/991 If-Match "v3"
  API-->>B: 412 Precondition Failed
```

The server compares `If-Match` with the current version and refuses the stale write with `412 Precondition Failed`. Agent B re-reads, sees A's change, and decides what to do. A server that wants to force clients to use this can reply `428 Precondition Required` to unconditional updates. In the database, the ETag is typically a version column, and the update becomes `UPDATE orders SET ..., version = version + 1 WHERE id = ? AND version = ?`; zero rows updated means 412.

### Hypermedia and the maturity model

Fielding's uniform interface includes one more element: **Hypermedia as the Engine of Application State (HATEOAS)**. The server includes links in each representation telling the client what it can do next, so clients follow links instead of building URLs:

```json title="A representation with links"
{
  "id": "991",
  "status": "paid",
  "_links": {
    "self": { "href": "/v1/orders/991" },
    "refund": { "href": "/v1/orders/991/refunds", "method": "POST" },
    "customer": { "href": "/v1/customers/7" }
  }
}
```

If the order is not refundable, the `refund` link is absent, so the client's UI can hide the button without duplicating business rules. Leonard Richardson's **maturity model** grades how far an API goes: Level 0 sends everything to one URL (classic SOAP or JSON-RPC), Level 1 introduces separate resources, Level 2 uses HTTP methods and status codes properly, and Level 3 adds hypermedia. Most production "REST" APIs sit at Level 2. That is a reasonable engineering choice — hypermedia mostly pays off when clients are long-lived and written by people you cannot coordinate with — but be accurate in interviews: by Fielding's definition, a Level 2 API is HTTP-based, not fully RESTful.

## JSON {#c4-json}

**JSON** (JavaScript Object Notation) is a text format for structured data, standardised in RFC 8259 and ECMA-404. It is the default representation format for REST APIs because every language can parse it, people can read it, and it maps naturally onto objects, lists and primitive values. This section covers the syntax rules precisely, then the interoperability traps that cause real production bugs.

### The data model

A JSON text is one value, and there are exactly six kinds of value:

| JSON type | Example | Typical Java mapping (Jackson) | JavaScript |
|---|---|---|---|
| object | `{"city":"Leeds"}` | record, POJO or `Map<String,Object>` | object |
| array | `[1, 2, 3]` | `List<T>` or array | array |
| string | `"héllo"` | `String` | string |
| number | `42`, `-3.5e2` | `int`, `long`, `double`, `BigDecimal` | number (IEEE 754 double) |
| boolean | `true` | `boolean` | boolean |
| null | `null` | `null` | `null` |

The syntax is deliberately strict. Object keys must be strings in **double quotes**. Strings use double quotes only. There are no comments, no trailing commas, no `NaN` or `Infinity`, no hexadecimal numbers and no leading zeros. Text exchanged between systems must be encoded in **UTF-8** (RFC 8259 §8.1). The correct media type is `application/json`; it has no `charset` parameter, so `application/json; charset=utf-8` is harmless but redundant.

### Traps that break real systems

The JSON grammar allows numbers of any size, but it does not say how a parser must store them. JavaScript parses every number into an IEEE 754 double, which represents integers exactly only up to 2^53 − 1 (9,007,199,254,740,991). Database identifiers generated by snowflake-style schemes are 64-bit and routinely exceed that.

```js title="json-traps.js"
const body = '{"id": 9007199254740993, "idStr": "9007199254740993"}';
const parsed = JSON.parse(body);
console.log(parsed.id);
console.log(parsed.idStr);
console.log(Number.MAX_SAFE_INTEGER);
console.log(JSON.stringify({ when: new Date(Date.UTC(2026, 0, 15, 9, 30)) }));
for (const text of ['{"a": 1,}', "{'a': 1}", '{"a": NaN}']) {
  try {
    JSON.parse(text);
  } catch (e) {
    console.log(text, '->', e.name);
  }
}
console.log(JSON.stringify({ a: undefined, b: NaN, c: () => 1 }));
```

```output
9007199254740992
9007199254740993
9007199254740991
{"when":"2026-01-15T09:30:00.000Z"}
{"a": 1,} -> SyntaxError
{'a': 1} -> SyntaxError
{"a": NaN} -> SyntaxError
{"b":null}
```

The first line is the bug: the id `…993` silently became `…992`, with no error. A frontend that uses this id to fetch or delete a record will act on the *wrong* record. The fix is to send large identifiers as strings, as the `idStr` field shows. The same reasoning applies to money: a binary double cannot hold 0.1 exactly, so send amounts as a decimal string (`"42.10"`) or an integer number of minor units (`4210` pence), never a float.

The middle lines show that standard JSON rejects trailing commas, single quotes and `NaN`, even though JavaScript object literals allow the first two. The last line shows the reverse surprise on the way out: `JSON.stringify` drops `undefined` and functions and turns `NaN` into `null`, so data can disappear without an error.

JSON has no date type. The convention is an ISO 8601 / RFC 3339 string with an explicit offset, such as `"2026-01-15T09:30:00Z"`. A string without an offset (`"2026-01-15T09:30:00"`) is a local time whose zone every reader will guess differently. Duplicate keys are another gap: RFC 8259 says names *should* be unique, and parsers disagree on duplicates — most keep the last value, some keep the first, some reject. Attackers have used that disagreement to make a gateway validate one value while the backend uses another. RFC 7493, the **I-JSON** profile, collects these rules (UTF-8, unique keys, numbers within double precision) for protocols that want predictable behaviour.

### JSON in Java and Spring

In Spring Boot 3, the Jackson library converts between JSON and Java objects through an `HttpMessageConverter` ([[c6-message-converters]]). A `@RequestBody` parameter is deserialised from the request; the return value of a `@RestController` method is serialised into the response:

```java title="OrderController.java (Spring Boot 3 fragment)"
record CreateOrder(@NotBlank String customerId, @NotEmpty List<String> skus) {}
record OrderView(String id, String status, String total, Instant createdAt) {}

@RestController
@RequestMapping("/v1/orders")
class OrderController {
    @PostMapping
    ResponseEntity<OrderView> create(@Valid @RequestBody CreateOrder req) {
        OrderView created = service.create(req);
        return ResponseEntity.created(URI.create("/v1/orders/" + created.id())).body(created);
    }
}
```

This fragment assumes a Spring Boot web application with a `service` field; it is not runnable on its own. Three Jackson decisions matter for an API. First, unknown properties: Spring Boot configures Jackson to *ignore* unknown fields (`FAIL_ON_UNKNOWN_PROPERTIES` disabled), which lets clients send newer fields without breaking older servers. Second, dates: Boot registers the Java time module and writes `Instant` as an ISO string rather than a numeric timestamp. Third, safety: never enable Jackson's polymorphic "default typing" on untrusted input. It lets the JSON choose which Java class to instantiate, which has led to remote code execution through so-called gadget classes. Bind to concrete DTO types and validate them with `@Valid` ([[c6-jackson-binding]] and [[c6-jakarta-validation]] go further). For very large payloads, Jackson's streaming `JsonParser` reads tokens one at a time instead of building the whole tree in memory.

JSON is not the only option. Protocol Buffers and Avro are binary, smaller and schema-driven; they dominate internal service traffic ([[c4-protobuf]]). XML survives in older enterprise and government integrations. For public APIs consumed by browsers and many languages, JSON remains the default.

## Pagination, Errors & Versioning {#c4-rest-pagination-errors}

Three policies decide whether an API is pleasant to use for years: how it returns large collections in pages, how it reports failures, and how it changes without breaking clients. Each should be decided once for the whole API and applied everywhere, because clients build shared code around them.

### Offset versus cursor pagination

A collection can hold millions of rows, so a list endpoint returns one page at a time. The simplest scheme is **offset pagination**: `GET /v1/orders?limit=20&offset=40` maps to `ORDER BY created_at LIMIT 20 OFFSET 40`. It is easy to understand and lets a UI jump to page 37. It has two problems. The database must still read and discard all the skipped rows, so deep pages get slower in proportion to the offset. And if rows are inserted or deleted while a client is paging, items shift between pages, so the client sees duplicates or misses rows.

**Cursor pagination** (also called keyset pagination) fixes both. The server sorts by a unique, stable key — commonly `(created_at, id)`, with `id` breaking ties — and returns an opaque **cursor** that encodes the last row of the page. The next request asks for rows *after* that position, which the database answers with an index seek: `WHERE (created_at, id) > (?, ?) ORDER BY created_at, id LIMIT 21`. The cost of page 1,000 is the same as page 1, and concurrent inserts do not shift positions. The price is that you can no longer jump to an arbitrary page number.

```java title="Cursor.java"
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public class Cursor {
    record Order(long id, String createdAt) {}
    record Page(List<Order> items, String nextCursor) {}

    static String encode(Order last) {
        String raw = last.createdAt() + "|" + last.id();
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    // Rows are sorted by (createdAt, id); the cursor remembers the last row the client saw.
    static Page page(List<Order> sorted, String cursor, int limit) {
        String afterTime = "";
        long afterId = -1;
        if (cursor != null) {
            String[] parts = new String(Base64.getUrlDecoder().decode(cursor),
                StandardCharsets.UTF_8).split("\\|");
            afterTime = parts[0];
            afterId = Long.parseLong(parts[1]);
        }
        List<Order> items = new ArrayList<>();
        for (Order o : sorted) {
            int cmp = o.createdAt().compareTo(afterTime);
            boolean after = cmp > 0 || (cmp == 0 && o.id() > afterId);
            if (after && items.size() < limit + 1) items.add(o);
        }
        // Fetching limit + 1 rows tells us whether another page exists without a COUNT.
        boolean more = items.size() > limit;
        if (more) items.remove(items.size() - 1);
        return new Page(items, more ? encode(items.get(items.size() - 1)) : null);
    }

    public static void main(String[] args) {
        List<Order> rows = List.of(
            new Order(1, "2026-01-01T10:00"), new Order(2, "2026-01-01T10:00"),
            new Order(3, "2026-01-01T10:05"), new Order(4, "2026-01-01T10:07"),
            new Order(5, "2026-01-01T10:09"));
        String cursor = null;
        do {
            Page p = page(rows, cursor, 2);
            System.out.println(p.items().stream().map(Order::id).toList()
                + " next=" + p.nextCursor());
            cursor = p.nextCursor();
        } while (cursor != null);
    }
}
```

```output
[1, 2] next=MjAyNi0wMS0wMVQxMDowMHwy
[3, 4] next=MjAyNi0wMS0wMVQxMDowN3w0
[5] next=null
```

The list scan stands in for the indexed SQL query. Notice three details. Orders 1 and 2 share a timestamp, which is why the cursor must include the `id`; with the timestamp alone, the boundary between pages would be ambiguous and a row could be skipped. The cursor is Base64url-encoded so clients treat it as an opaque token rather than parsing it — that leaves the server free to change its contents later (and in production you would sign or encrypt it so clients cannot forge positions). Finally, asking for `limit + 1` rows tells the server whether a next page exists without running an expensive `COUNT(*)`.

The response usually carries the cursor in the body, a `Link` header (RFC 8288), or both:

```http title="A paged response"
HTTP/1.1 200 OK
Content-Type: application/json
Link: </v1/orders?limit=2&cursor=MjAyNi0wMS0wMVQxMDowMHwy>; rel="next"

{"items":[{"id":"1"},{"id":"2"}],"nextCursor":"MjAyNi0wMS0wMVQxMDowMHwy"}
```

Always enforce a maximum `limit` (for example 100) so one request cannot ask for a million rows, and always sort by a unique key so pages are deterministic ([[c6-pagination-validation]] shows this in Spring).

### Status codes and error bodies

A client decides what to do from the status code first, so choose codes for what the *client* should do next:

| Situation | Status | Client's next move |
|---|---|---|
| Malformed JSON, wrong type | `400 Bad Request` | Fix the request; do not retry |
| Missing or invalid credentials | `401 Unauthorized` (with `WWW-Authenticate`) | Authenticate, then retry |
| Authenticated but not allowed | `403 Forbidden` | Stop; ask for permission |
| Resource does not exist | `404 Not Found` | Stop, or create it |
| State conflict (duplicate, wrong state) | `409 Conflict` | Re-read state, resolve, retry |
| Stale `If-Match` | `412 Precondition Failed` | Re-read, merge, retry |
| Well-formed but fails validation | `422 Unprocessable Content` (or `400`) | Fix the listed fields |
| Rate limited | `429 Too Many Requests` + `Retry-After` | Wait, then retry |
| Server bug | `500 Internal Server Error` | Retry later if idempotent; report |
| Dependency down, overloaded | `503 Service Unavailable` + `Retry-After` | Back off and retry |

The worst mistakes are returning `200 OK` with `{"error": "..."}` in the body, which breaks every generic client, monitor and cache, and returning `500` for a validation failure, which invites clients to retry a request that can never succeed. Whatever status you choose, the *body* of every error should have one consistent shape so client code can handle all errors with one function. The standard shape is Problem Details, covered in its own section below.

### Versioning and evolution

APIs change. The goal of a versioning policy is that existing clients keep working while new clients get new behaviour. Start with the most important rule: **most changes should not need a new version**. Adding an optional request field, adding a response field, adding a new endpoint or adding a new optional query parameter are all **additive, backward-compatible** changes — provided clients ignore unknown fields, which you should require in your API guidelines. Breaking changes are those that make an existing correct client fail: removing or renaming a field, changing a field's type or meaning, making an optional field required, changing a URL, or adding a new enum value that a strict client cannot handle.

When a breaking change is unavoidable, there are three common ways to expose the new version:

| Strategy | Example | Strengths | Weaknesses |
|---|---|---|---|
| URL path | `/v2/orders` | Visible, trivially routable and cacheable, easy to test in a browser | Version applies to the whole API; URLs of the "same" resource differ |
| Header / media type | `Accept: application/vnd.example.v2+json` | URLs stay stable; versions per representation | Harder to test and debug; caches need `Vary: Accept` |
| Date-based header | `Api-Version: 2026-01-15` | Fine-grained, each client pinned to the version it was built against | Server must maintain transformations between dated versions |

Path versioning is the most common in public APIs because it is obvious. Date-based versioning, popularised by payment providers, pins each client account to the API as it was on a date and transforms responses for older pins. Pick one approach and use it everywhere.

Retiring an old version is a process, not a deploy. Announce it, measure who still calls it, and signal it in responses: the `Sunset` header (RFC 8594) gives the date the endpoint will stop working and the `Deprecation` header (RFC 9745) marks it as deprecated. Keep the old version running until traffic has drained ([[c6-versioned-dtos]] shows how to keep two versions side by side in Spring, and [[d6-versioning]] covers evolution at system-design level).

## RPC vs REST {#c4-rpc}

**Remote Procedure Call (RPC)** is the older and simpler idea: make calling a function on another machine look like calling a local function. The client invokes `getOrder(991)` or `cancelOrder(991, reason)`; a library serialises the arguments, sends them, and returns the result. The API is a list of *operations*. REST, by contrast, is a list of *resources* with a fixed set of operations on each. Both run over HTTP today, so the difference is in how the API is modelled, not in the transport.

### What RPC looks like over HTTP

RPC styles vary from loosely to strictly specified. Some APIs expose action endpoints such as `POST /orders.cancel` with a JSON body. **JSON-RPC 2.0** is a small standard where every call is a `POST` to one URL with a body like `{"jsonrpc":"2.0","method":"cancelOrder","params":{"id":"991"},"id":1}`. **SOAP** wraps calls in XML envelopes described by WSDL. **gRPC** defines operations in a `.proto` file and sends binary Protocol Buffers over HTTP/2 ([[c4-grpc]]). In all of them, the method name carries the meaning, and HTTP is a pipe: almost everything is a `POST`, and errors often come back with status `200` and an error object.

### The real trade-off

| Aspect | REST | RPC |
|---|---|---|
| Model | Nouns (resources) + uniform verbs | Verbs (operations) with arbitrary names |
| HTTP caching | `GET` responses cached by browsers, CDNs, proxies | Usually none, because calls are `POST` |
| Retry safety | Method semantics say which calls are idempotent | Must be documented per operation |
| Discoverability | Predictable URL and method patterns | Read the operation list |
| Expressing workflows | Awkward for actions like "approve", "recalculate" | Natural |
| Typical use | Public APIs, CRUD-heavy domains, browser clients | Internal services, command-style domains, high performance (gRPC) |

The decisive question is usually *who are the clients and what does the domain look like*. A public API used by thousands of third parties benefits from REST's predictability and from HTTP caching of reads. A domain dominated by commands — "recalculate tax", "rebalance portfolio", "retry payment" — maps more naturally to operations. Internal service-to-service calls care more about typed contracts, latency and streaming than about CDN caching, which is why gRPC dominates there.

Most real APIs mix the two. A REST API often includes a few action endpoints where modelling the action as a resource would be contrived: `POST /v1/orders/991/cancel` is clearer to many teams than `POST /v1/orders/991/cancellations`. That is fine as long as the action uses `POST` (it changes state and is not idempotent by default), returns proper status codes, and stays the exception. What is not fine is a "REST" API that is really RPC wearing URLs — `GET /deleteUser?id=7` is dangerous because `GET` is supposed to be safe, so a crawler or link prefetcher can delete users.

## OpenAPI & Swagger Contracts {#c4-openapi}

**OpenAPI** is a standard, language-neutral format for describing an HTTP API in a YAML or JSON document: its paths, operations, parameters, request and response bodies, status codes, schemas and security requirements. The document is a **contract** that humans read as documentation and machines use to generate clients, servers, tests and mocks. **Swagger** was the original name of the specification; when it was donated to the OpenAPI Initiative in 2015, version 2.0 became the last "Swagger specification" and later versions are OpenAPI 3.x. Today "Swagger" refers to the tooling family (Swagger UI, Swagger Editor, Swagger Codegen) that works with OpenAPI documents.

### What a contract contains

```yaml title="openapi.yaml (excerpt)"
openapi: 3.1.0
info:
  title: Orders API
  version: 1.4.0
paths:
  /v1/orders/{orderId}:
    get:
      operationId: getOrder
      parameters:
        - name: orderId
          in: path
          required: true
          schema: { type: string }
      responses:
        '200':
          description: The order
          headers:
            ETag: { schema: { type: string } }
          content:
            application/json:
              schema: { $ref: '#/components/schemas/Order' }
        '404':
          description: No such order
          content:
            application/problem+json:
              schema: { $ref: '#/components/schemas/Problem' }
components:
  schemas:
    Order:
      type: object
      required: [id, status, total]
      properties:
        id: { type: string, examples: ['991'] }
        status: { type: string, enum: [pending, paid, shipped, cancelled] }
        total: { type: string, pattern: '^[0-9]+\.[0-9]{2}$' }
    Problem:
      type: object
      properties:
        type: { type: string, format: uri-reference }
        title: { type: string }
        status: { type: integer }
        detail: { type: string }
```

The `paths` section lists each URL template and the operations on it; `operationId` becomes the method name in generated clients. `components/schemas` holds reusable data shapes, referenced with `$ref`. OpenAPI 3.1 (2021) made its schema dialect a superset of **JSON Schema** draft 2020-12, so the same schemas can validate payloads with ordinary JSON Schema tools — one reason 3.1 replaced 3.0's slightly different schema dialect. Notice the `id` declared as a string, following the JSON precision advice above, and the error response declared with the Problem Details media type.

### Design-first versus code-first

There are two ways to keep the contract and the implementation in step. In **code-first**, you write the controllers and generate the document from them; in Spring, springdoc-openapi inspects your `@RestController` classes and serves the document at `/v3/api-docs` with Swagger UI alongside ([[c6-openapi-springdoc]]). It is quick and the document can never claim an endpoint that does not exist, but the API's shape tends to follow implementation accidents. In **design-first**, the team writes and reviews the OpenAPI document before any code, then generates server interfaces and client SDKs from it. It costs more up front but lets frontend, mobile and partner teams build against a mock server in parallel, and it makes API review a document review.

Either way, the contract is most valuable when it is enforced. Teams lint documents for style rules (consistent naming, every operation has an error response), run **breaking-change detection** in CI by diffing the new document against the published one, and run contract tests that send requests to the real service and validate responses against the schemas. A document nobody checks drifts from reality within months.

## Problem Details Error Responses {#c4-problem-details}

**Problem Details** is a standard JSON (or XML) format for describing an error in an HTTP API response. It was defined in RFC 7807 in 2016 and revised by **RFC 9457** in 2023, which is the current version. Its purpose is to stop every API inventing its own error body, so that clients, gateways and libraries can handle errors from any API in one way. The media type is `application/problem+json`.

### The standard members

```http title="A validation failure as Problem Details"
HTTP/1.1 422 Unprocessable Content
Content-Type: application/problem+json

{
  "type": "https://api.example.com/problems/validation-error",
  "title": "Your request is not valid.",
  "status": 422,
  "detail": "2 fields failed validation.",
  "instance": "/v1/orders",
  "errors": [
    { "pointer": "/skus", "detail": "must not be empty" },
    { "pointer": "/customerId", "detail": "must not be blank" }
  ],
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736"
}
```

| Member | Meaning |
|---|---|
| `type` | A URI that identifies the *kind* of problem. Clients branch on it. Defaults to `about:blank`, meaning "nothing beyond the status code". Ideally it resolves to human documentation. |
| `title` | A short human summary of the problem type. It should not change from occurrence to occurrence. |
| `status` | The HTTP status code, copied for convenience (for example, when the body is logged without headers). |
| `detail` | A human explanation of *this* occurrence. |
| `instance` | A URI identifying this specific occurrence or the request target. |

Anything else is an **extension member**, like `errors` and `traceId` above. RFC 9457 added guidance for reporting several problems at once (as in the `errors` array, using JSON Pointers into the request body) and a registry of common problem types. The most important rule for client code is that **`type` is the machine-readable identifier**: write `if (problem.type === ".../insufficient-funds")`, never parse `detail`, which is prose and may be translated or reworded.

### Problem Details in Spring Boot 3

Spring Framework 6 includes a `ProblemDetail` class and an `ErrorResponse` interface, and its built-in exceptions (for example, a failed `@Valid`) can render as Problem Details. Setting `spring.mvc.problemdetails.enabled=true` turns this on for Spring MVC's default handling in Spring Boot 3. For your own exceptions you return a `ProblemDetail` from an `@ExceptionHandler`:

```java title="ApiErrors.java (Spring Boot 3 fragment)"
@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail insufficientFunds(InsufficientFundsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "Balance is " + ex.balance() + ", payment needs " + ex.amount() + ".");
        pd.setType(URI.create("https://api.example.com/problems/insufficient-funds"));
        pd.setTitle("Insufficient funds");
        pd.setProperty("balance", ex.balance()); // extension member
        return pd;
    }
}
```

The fragment assumes a custom `InsufficientFundsException` with `balance()` and `amount()` accessors. Spring writes it with `Content-Type: application/problem+json` and fills in `instance` from the request path. [[c6-problemdetail]] covers the full handler chain.

Two security notes. `detail` is shown to callers, so never put stack traces, SQL, internal host names or the reason an authentication check failed in it ([[c6-error-information-leaks]]). And give every error a correlation or trace identifier so a support engineer can find the matching server log from a customer's screenshot ([[c6-error-correlation]]).

## GraphQL over HTTP {#c4-graphql-over-http}

**GraphQL** is a query language for APIs: the server publishes a typed schema of everything that can be read or changed, and each client sends a query describing exactly the fields it wants, receiving a JSON response of the same shape. **GraphQL over HTTP** is the set of conventions — being standardised by the GraphQL Foundation in the "GraphQL over HTTP" specification, still a draft at the time of writing — for carrying those queries in HTTP requests. Where a REST API has many URLs, a GraphQL API usually has one endpoint, conventionally `/graphql`. ([[d6-graphql]] covers GraphQL's design at system level; this section focuses on how it uses HTTP and how that differs from REST.)

### The request and response

A client sends a `POST` with a JSON body holding the query document, optional variables and an optional operation name:

```http title="A GraphQL request over HTTP"
POST /graphql HTTP/1.1
Host: api.example.com
Content-Type: application/json
Accept: application/graphql-response+json, application/json

{
  "query": "query Order($id: ID!) { order(id: $id) { status total customer { name } } }",
  "variables": { "id": "991" },
  "operationName": "Order"
}
```

```http title="The response"
HTTP/1.1 200 OK
Content-Type: application/graphql-response+json

{"data":{"order":{"status":"PAID","total":"42.00","customer":{"name":"Ada"}}}}
```

One round trip returned the order *and* its customer, with only the three fields requested. In REST that might be `GET /v1/orders/991` (returning twenty fields the screen does not show — **over-fetching**) followed by `GET /v1/customers/7` (a second round trip — **under-fetching**). Avoiding both is GraphQL's main selling point, especially for mobile clients on slow networks and for teams whose screens change faster than the backend can add endpoints.

Queries may also be sent with `GET`, the query in a URL parameter, which allows HTTP caching; mutations must not use `GET`, because `GET` must be safe. Variables should always be used for user input rather than string concatenation into the query, for the same reason SQL uses bind parameters.

### Errors and status codes

GraphQL responses can be *partially* successful. If the `customer` field fails because the customer service is down, the server can return the order data with `"customer": null` and an `errors` array describing what failed, and the HTTP status is still `200`. Traditionally, GraphQL servers returned `200` for almost everything, even unparseable queries, which confuses HTTP monitoring and caches. The draft specification introduces the media type `application/graphql-response+json`; when a client accepts it, the server should use non-`2xx` status codes for requests that could not be executed at all (for example, `400` for a query that fails to parse or validate), while partial field errors still return `200`. Client code must therefore always check the `errors` array, not only the status.

### What you give up compared with REST

GraphQL moves complexity from the client to the server. Because every request is a `POST` to one URL with a different body, URL-keyed HTTP caching and CDNs no longer work out of the box; teams use **persisted queries** (the client sends a hash of a query the server already knows, often via `GET`) to regain cacheability and to refuse arbitrary queries from unknown clients. Because clients choose the query, a single request can ask for deeply nested data and overwhelm the server, so production servers enforce depth and complexity limits and per-client cost budgets. Naive resolvers suffer the N+1 problem — one database query per order to fetch its customer — which is solved by batching loaders. And per-endpoint observability ("p99 latency of `GET /orders/{id}`") must be rebuilt per operation name.

| Need | Prefer |
|---|---|
| Public API, cacheable reads, many unknown consumers | REST |
| Many client screens with different data needs, aggregating several services | GraphQL |
| Internal, low-latency, typed service-to-service calls, streaming | gRPC |

## How it works internally: one REST request through a Spring service

Following one request end to end ties the sections together. A mobile app sends `PATCH /v1/orders/991` with `If-Match: "v3"`, a bearer token and a JSON Merge Patch body.

```mermaid title="Lifecycle of a REST write"
sequenceDiagram
  participant App
  participant GW as API gateway
  participant S as Spring service
  participant DB as Database
  App->>GW: PATCH /v1/orders/991, If-Match "v3", Bearer token
  GW->>GW: TLS termination, auth, rate limit
  GW->>S: forward with X-Request-Id
  S->>S: DispatcherServlet routes, Jackson parses, @Valid checks
  S->>DB: UPDATE ... WHERE id=991 AND version=3
  DB-->>S: 1 row updated
  S-->>GW: 200 ETag "v4"
  GW-->>App: 200 ETag "v4"
```

The gateway terminates TLS and checks the token ([[c4-api-gateway]]). Because the request is stateless, it can go to any instance. Inside Spring, the `DispatcherServlet` matches the URL template and method to a controller method ([[c6-dispatcherservlet]]); Jackson converts the body into a DTO; validation runs; the service issues a conditional update. If zero rows had matched, the service would throw an exception that the advice turns into `412` Problem Details. The new version goes back as an `ETag`, ready for the client's next conditional request.

## In real systems

Large public APIs — payments, cloud providers, source hosting — follow broadly the patterns in this lesson: resource URLs, path or date-based versions, idempotency keys on creating `POST`s, cursor pagination, a single error schema and an OpenAPI or similar published contract. Many companies publish internal API guidelines (Google's resource-oriented design guide and Microsoft's REST API guidelines are well-known public examples) because consistency across hundreds of teams matters more than any single choice.

Inside a company, a common architecture is REST (or GraphQL) at the edge for browsers, mobile apps and partners, and gRPC between internal services. An API gateway handles cross-cutting concerns — authentication, rate limiting ([[c12-rate-limiting]]), request size limits — so each service implements only business logic. A **Backend for Frontend** layer sometimes sits between: a small service per client type that aggregates internal calls into the exact shape a screen needs, solving under-fetching without GraphQL.

Observability is organised around the uniform interface: dashboards break latency and error rate down by method, route template and status class, which is only meaningful if status codes are used honestly.

## Trade-offs and alternatives

REST's strengths come from aligning with HTTP. Reads are cacheable at every layer, retries follow method semantics, every language and tool speaks it, and newcomers can guess how an unfamiliar API works. Statelessness makes horizontal scaling simple.

Its costs show up with complex data and complex actions. Screens that combine many resources cause chatty clients or over-fetching. Domains full of commands strain the noun-only model. JSON over HTTP/1.1 is relatively verbose and slow to parse compared with binary protocols, which matters for high-volume internal traffic. And REST has no built-in streaming or server push; [[c4-realtime-protocols]] covers WebSocket, Server-Sent Events and webhooks for that.

Choose REST for public and partner APIs, resource-centric domains and read-heavy workloads that benefit from caching. Choose GraphQL when many clients need different shapes of the same graph of data. Choose gRPC for internal, latency-sensitive, strongly typed or streaming calls. Choose asynchronous messaging ([[d6-sync-vs-async-api]]) when the caller does not need an answer immediately.

## Common mistakes

- **Verbs in URLs as the main design** (`/createUser`, `/getOrders`). The HTTP method already is the verb; use `POST /users` and `GET /orders`, and keep action endpoints as rare, documented exceptions.
- **`GET` requests that change state.** Crawlers, prefetchers and caches assume `GET` is safe and will trigger the change. Use `POST`, `PATCH` or `DELETE`.
- **`200 OK` with an error body.** Monitors, caches and generic clients treat it as success. Return a 4xx or 5xx with Problem Details.
- **`500` for bad input.** It hides a client bug as a server outage and invites pointless retries. Validation failures are `400` or `422`.
- **Retrying `POST` without an idempotency key.** A timeout does not mean the request failed; the retry may create a duplicate payment. Send `Idempotency-Key`.
- **64-bit ids and money as JSON numbers.** JavaScript clients silently round ids above 2^53 − 1 and floats cannot hold decimal currency. Send them as strings or integer minor units.
- **Offset pagination on large, changing tables.** Deep pages are slow and concurrent writes cause duplicates or gaps. Use a cursor over a unique sort key.
- **Breaking changes without a new version**, such as renaming a field. Make changes additive, require clients to ignore unknown fields, and version only when you must.
- **Leaking internals in errors.** Stack traces and SQL in `detail` help attackers. Log them server-side with a trace id; return a safe message.

## Interview perspective

**"What makes an API RESTful?"** Name the constraints — client–server, stateless, cacheable, uniform interface, layered system — and explain one benefit of each. A strong answer adds that most production APIs reach Richardson Level 2 and that true REST also requires hypermedia.

**"PUT versus PATCH versus POST?"** `PUT` replaces the full resource at a known URL and is idempotent; `PATCH` applies a partial change and is not guaranteed idempotent; `POST` creates a subordinate resource or runs a process and is not idempotent. Mention JSON Merge Patch versus JSON Patch for extra credit.

**"How do you make retries safe for creating a payment?"** Idempotency keys stored server-side with the original response, plus a unique constraint as a backstop. Follow-up: how long do you keep keys, and what happens if a retry arrives while the first request is still running (return `409` or wait).

**"How would you paginate a feed of 100 million rows?"** Cursor pagination over `(created_at, id)` with an index, opaque cursors, `limit + 1` to detect more pages, and a maximum page size. Explain why offset fails.

**"How do you version an API?"** Prefer additive evolution; when breaking, use one strategy consistently (path, media type or date); announce, measure, and retire with `Deprecation` and `Sunset`.

**"REST versus GraphQL versus gRPC?"** Frame it by client and workload, as in the table above, and mention what each costs: GraphQL loses easy HTTP caching and needs query cost limits; gRPC needs HTTP/2 end to end and is not directly callable from browsers.

## Practice

1. Design the URLs, methods and status codes for a library API that supports listing books, borrowing a book, returning it, and reserving a book that is out on loan. Justify where you used an action endpoint.
2. Two clients update the same customer profile concurrently. Write the HTTP exchange that prevents a lost update, and the SQL that implements the check.
3. Modify `Cursor.java` to page in descending order of `createdAt`. Which comparison changes, and why must the tie-breaker direction change too?
4. A partner reports that order ids in your API "change" when their web dashboard displays them. Explain the cause and the backward-compatible fix.
5. Write a Problem Details response for a rate-limited request, including the headers.
6. Take one endpoint from an API you use and write its OpenAPI path item, including one error response.

## Quick revision {#quick-revision}

- REST = Fielding's architectural style of the Web: client–server, stateless, cacheable, uniform interface, layered, optional code on demand.
- Stateless = no per-client conversation state on the server; resource state lives in the database; credentials on every request.
- Resources are nouns with stable URLs; methods are verbs. Plural collections, shallow nesting, query parameters for filter/sort/page.
- Safe: `GET`, `HEAD`. Idempotent: those plus `PUT`, `DELETE`. `POST` and `PATCH` are not guaranteed idempotent; use `Idempotency-Key` for retried creates.
- `PUT` replaces, `PATCH` modifies: JSON Merge Patch (RFC 7396) or JSON Patch (RFC 6902).
- `ETag` + `If-Match` → `412` on conflict; `428` to require conditional writes.
- Richardson levels 0–3; Level 3 adds hypermedia (HATEOAS); most APIs are Level 2.
- JSON (RFC 8259): six types, double-quoted keys, no comments/trailing commas/NaN, UTF-8. Ids above 2^53 − 1 and money as strings; dates as RFC 3339 with offset; avoid duplicate keys; never enable Jackson default typing on untrusted input.
- Cursor pagination over a unique sort key: constant cost, stable under writes; opaque cursor; `limit + 1`; maximum limit; `Link` header.
- Status codes say what the client should do next; never `200` with an error, never `500` for validation.
- Version only for breaking changes; path, media type or date header; retire with `Deprecation` (RFC 9745) and `Sunset` (RFC 8594).
- RPC models operations, REST models resources; RPC loses HTTP caching and method-level retry semantics; mix sparingly with action endpoints.
- OpenAPI 3.1 describes paths, operations and JSON Schema 2020-12 schemas; Swagger = 2.0 name and tool family; enforce with lint, breaking-change diff, contract tests.
- Problem Details (RFC 9457, obsoletes 7807): `application/problem+json`, members `type`, `title`, `status`, `detail`, `instance` plus extensions; branch on `type`.
- GraphQL over HTTP: one endpoint, `POST` JSON `{query, variables, operationName}`; solves over/under-fetching; costs HTTP caching (persisted queries help), query cost limits, N+1; `application/graphql-response+json` allows proper status codes; always check `errors`.

## Key takeaways {#key-takeaways}

- REST works because every resource is handled through the same small interface, which lets caches, gateways and tools understand any API without custom knowledge.
- Statelessness and correct method semantics are what make horizontal scaling and safe retries possible; idempotency keys cover the operations that are not naturally idempotent.
- Decide pagination, error format and versioning once for the whole API: cursors for large collections, Problem Details for every error, additive change by default.
- JSON is universal but loose; large integers, money, dates and duplicate keys need explicit rules.
- OpenAPI turns the API into a checked contract that drives documentation, generated clients and breaking-change detection.
- REST, RPC and GraphQL are tools for different clients and workloads; strong engineers explain the cost of each choice, not only its benefits.

```quiz
Q: A client's `PUT /v1/profiles/7` times out, and it is unclear whether the server applied it. What should the client do?
- [ ] Never retry, because the update may be applied twice
- [x] Resend the same `PUT`, because applying the same full replacement twice leaves the same state as applying it once
- [ ] Send a `POST` instead, because `POST` is safer for retries
- [ ] Send a `GET` first, because `PUT` cannot be retried without reading
> `PUT` is idempotent: it sets the resource to the representation in the body, so a duplicate leaves the same result. `POST` is the method that is not safe to resend without an idempotency key. Reading first is allowed but not required.
```

```quiz
Q: A web app shows order id `9007199254740993` from your JSON API as `9007199254740992`. What is the best fix?
- [ ] Switch the API from JSON to XML
- [ ] Ask clients to use `parseFloat` instead of `JSON.parse`
- [x] Serialise the id as a JSON string, adding a new string field first if the numeric one is already public
- [ ] Return the id as a negative number
> JavaScript parses JSON numbers as doubles, which are exact only up to 2^53 − 1, so the id is rounded silently. A string preserves every digit. Adding a new field keeps the change backward compatible for existing clients. `parseFloat` has the same precision limit.
```

```quiz
Q: Why does cursor pagination stay fast on page 10,000 while `LIMIT 20 OFFSET 200000` gets slow?
- [ ] Cursors are cached by the CDN
- [x] The cursor turns the query into an index seek to a position, while OFFSET must read and discard every skipped row
- [ ] Cursor queries do not need an `ORDER BY`
- [ ] OFFSET locks the table while it scans
> With `WHERE (created_at, id) > (?, ?)` the database jumps straight to the position in the index and reads 21 rows. OFFSET still has to walk past 200,000 rows to find where the page starts. Cursor queries do need a deterministic `ORDER BY` on a unique key.
```

```quiz
Q: In a Problem Details response, which member should client code use to decide how to handle the error?
- [ ] `detail`, because it describes the specific failure
- [ ] `title`, because it is short and stable
- [x] `type`, because it is the URI that identifies the kind of problem
- [ ] `instance`, because it is unique per error
> `type` is the machine-readable identifier of the problem kind. `detail` is human prose that may change or be translated, `title` is for people, and `instance` identifies one occurrence, so it cannot drive general handling.
```

```quiz
Q: A team moves its public product catalogue from REST to GraphQL, and CDN hit rates drop to almost zero. Why?
- [ ] GraphQL responses cannot be compressed
- [x] Queries are `POST` requests to a single URL with the query in the body, so URL-keyed caches cannot tell requests apart or cache them
- [ ] GraphQL forbids `Cache-Control` headers
- [ ] CDNs do not support JSON responses
> HTTP caches key on method and URL. With every query sent as a `POST` to `/graphql`, nothing is cacheable by default. Persisted queries sent with `GET` restore cacheable URLs. Compression and headers are not the issue.
```
