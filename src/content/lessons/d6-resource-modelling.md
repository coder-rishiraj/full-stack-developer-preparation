---
summary: The shape of an API's resources, its errors and its rules for change decide whether clients can rely on it for years. This lesson teaches how to model resources, identifiers, relationships and state changes; how to version and deprecate; how to design machine-readable errors; which changes are backward and forward compatible; how schemas and validation enforce the contract; and how bulk operations report partial success.
difficulty: intermediate
minutes: 100
objectives:
  - Model a domain as resources with stable identifiers, sensible nesting, explicit state transitions and conditional updates that prevent lost writes
  - Classify API changes as compatible or breaking for old and new clients, and plan an expand-and-contract migration for a breaking change
  - Choose a versioning and deprecation strategy, and estimate how long an old version must be supported
  - Design an error format with correct status codes, stable machine-readable codes and field-level details, following RFC 9457 problem details
  - Design a bulk endpoint that reports per-item results and stays safe under retries
---

## Introduction

The previous lesson, [[d6-api-foundations]], chose *how* clients talk to a system: REST, gRPC or GraphQL, synchronously or asynchronously. This lesson is about *what* they talk about, and how that conversation survives years of change.

Three questions decide whether an API is pleasant or painful to depend on. First, **does its model make sense?** If the same order can be reached at two URLs, if cancelling is a `DELETE` on one resource and a `POST` on another, if IDs are guessable integers that leak your order volume, every client pays for it. Second, **what happens when something goes wrong?** A client that receives `500 Internal Server Error` for a typo in a field name cannot tell whether to fix its request, retry, or page someone. Third, **what happens when the API changes?** It will change: products add features, fields get renamed, rules tighten. Clients you do not control, such as mobile apps installed months ago and partner systems with quarterly release cycles, keep sending yesterday's requests and expecting yesterday's responses.

This lesson teaches resource modelling first, then the five supporting concerns, each in its own section: versioning and evolution, error modelling, backward and forward compatibility, schema contracts and validation, and partial success in bulk operations. The examples use HTTP and JSON because they are the most common, but the compatibility and error principles apply equally to gRPC, GraphQL and event schemas.

## Before you start

- **API styles and HTTP semantics**: methods, status codes, idempotency and the 202 pattern. See [[d6-api-foundations]] and [[d6-rest]].
- **JSON and content types**: how JSON represents numbers, strings and nulls. See [[c4-json]] and [[c4-content-types-mime]].
- **Idempotency**: why retried requests must not repeat effects. See [[d4-idempotency]].
- **Relational modelling basics** help when mapping resources to tables, though resources are not tables. See [[c7-er-modeling]].

## The intuition: a city's street addresses

Think of resources as buildings and URLs as their addresses. A good addressing scheme has a few properties you can feel immediately. Each building has **one canonical address**, so mail and visitors arrive at the same door. Addresses are **stable**: renovating the kitchen does not change the street number. The scheme is **hierarchical only where ownership is real**: "Flat 4, 12 King Street" makes sense because the flat cannot exist without the building, but "Dentist, Flat 4, 12 King Street" breaks when the dentist moves. And there is a **post office counter for actions** that are not about one building, such as redirecting mail.

Now imagine the city renames streets. If it simply changes the signs overnight, every letter addressed the old way is lost. A sensible city keeps both names on the signs for a year, forwards mail from the old name, announces a date after which the old name stops working, and watches how much mail still uses it before removing it. That is **versioning, compatibility and deprecation**.

And when a letter cannot be delivered, the post office returns it with a **standard stamp**, "addressee unknown" or "insufficient postage", not a handwritten note in a different language each time. That is **error modelling**.

The analogy stops at one point: buildings do not change shape when someone reads their address, but API resources are representations computed on every request. Two clients reading the same order at the same moment may receive different fields because they asked for different versions or expansions. The resource is the concept; each response is one representation of it.

## Resource modelling

**Resource modelling** is deciding which things in your domain become API resources, how they are identified, how they relate, what their representations contain, and how clients change them. It is the API equivalent of data modelling, but its audience is different: a database schema serves your code, while a resource model serves clients who know nothing about your tables.

### Start from the domain, not the tables

List the nouns clients care about and the operations they need, then group data that changes together. In an online shop, clients think about **customers**, **products**, **carts**, **orders**, **payments** and **shipments**. An order and its line items are one unit of consistency: you never want half an order's items saved. Domain-driven design calls such a unit an **aggregate**, and aggregates are usually the right resources. The database may hold the order across `orders`, `order_items`, `order_discounts` and `order_status_history` tables; the API should still expose one `Order` with `items` inside it.

Mirroring tables exposes your internal design, multiplies round trips, and means every refactor of the schema is a breaking API change. The reverse mistake also happens: one giant `Account` resource with 200 fields, half of which are computed by slow joins and none of which a given screen needs. A resource should be the size of a coherent thing a client acts on.

### Collections, items and naming

The conventional shape is a **collection** resource and **item** resources within it:

| Pattern | Example | Typical operations |
|---|---|---|
| Collection | `/v1/orders` | `GET` to list (paginated, see [[d6-pagination]]), `POST` to create |
| Item | `/v1/orders/ord_7Hk2` | `GET`, `PATCH`, `PUT`, `DELETE` |
| Sub-collection | `/v1/orders/ord_7Hk2/items` | List or add items that belong to that order |
| Singleton sub-resource | `/v1/users/me/settings` | One per parent; `GET` and `PATCH`, no create |
| Action (custom method) | `POST /v1/orders/ord_7Hk2/cancel` | A state transition that is not plain CRUD |

Naming conventions matter less than consistency, but the widely used ones are: plural nouns for collections (`/orders`, not `/order`); lowercase paths with hyphens (`/report-jobs`); one casing for JSON fields across the whole API (`camelCase` or `snake_case`, never both); timestamps in ISO 8601 with an explicit offset, ideally UTC (`2026-12-18T09:30:00Z`); money as an integer amount in minor units plus a currency code (`{"amount": 1299, "currency": "EUR"}`), because binary floating point cannot represent most decimal fractions exactly.

### Identifiers

Every resource needs an identifier that is **unique, stable and safe to expose**. Three choices are common.

- **Sequential integers** (`/orders/1043`) are compact and readable, but they reveal volume (a competitor who orders twice a week apart learns your weekly order count), invite enumeration attacks if authorisation has a gap, and require one central counter, which is awkward across shards ([[d5-sharding]]).
- **Random UUIDs** (`/orders/3f6c1a2e-...`) can be generated anywhere without coordination and reveal nothing, but random values scatter inserts across a B-tree index, which slows writes on large tables.
- **Time-ordered IDs** such as **UUIDv7** (standardised in RFC 9562, 2024), ULIDs or Snowflake-style IDs put a timestamp in the high bits, so inserts stay index-friendly and IDs sort roughly by creation time, while the random low bits keep them unguessable enough for most uses.

Many APIs add a **type prefix**, such as `ord_7Hk2pQ` or `cus_19Ab`, which makes logs and support tickets readable and catches the bug of passing a customer ID where an order ID was expected. Whatever you choose, treat IDs as **opaque strings** in the contract. Do not promise they are numeric or sortable unless you intend to keep that promise forever, and send large numeric IDs as JSON strings: JavaScript numbers are 64-bit floating point and lose precision above 2⁵³, so a 64-bit integer ID can silently change in a browser.

> [!WARNING] Unguessable is not authorised
> Random IDs make enumeration harder, but they are not access control. Every request that names a resource must check that the caller may access *that* resource. Missing this check is the most common serious API vulnerability; the OWASP API Security Top 10 (2023) lists it first as Broken Object Level Authorization.

### Nesting and relationships

Nest a resource under another only when it **cannot exist without its parent** and is **always accessed through it**: `/orders/{id}/items` is natural because an item belongs to exactly one order. When a resource has its own lifecycle or is accessed in several ways, give it a top-level collection and express the relationship with a field and a filter. Comments are a classic case: `/posts/{id}/comments` is fine for "comments on this post", but a moderation screen needs "all comments flagged in the last hour", which is `/comments?flagged=true&since=...`. Many APIs offer both: the nested collection for creation and listing within a parent, and a top-level collection for cross-cutting queries, with each comment having one canonical URL (`/comments/{id}`).

Keep nesting to about two levels. `/users/7/orders/42/items/3/shipments/9` forces clients to know four IDs to reach a shipment and breaks if an item can ship in two shipments. Many-to-many relationships become a resource of their own: adding a user to a group is `PUT /groups/{gid}/members/{uid}` (idempotent: the membership either exists or not), and the membership can carry data like a role and when it was granted.

```mermaid title="A shop's resource model: canonical homes and relationships"
flowchart LR
    Cust["/customers/{id}"] -->|places| Ord["/orders/{id}"]
    Ord --> Items["/orders/{id}/items"]
    Items -->|references| Prod["/products/{id}"]
    Ord -->|paid by| Pay["/payments/{id}"]
    Ord -->|fulfilled by| Ship["/shipments/{id}"]
    Cust --> Settings["/customers/{id}/settings"]
```

Notice that payments and shipments have their own top-level homes even though they relate to orders: a payment may be refunded independently, and an order may ship in several parcels. Only order items and the singleton settings are nested, because they cannot exist on their own.

### Representations: embed or link?

A representation can **link** to related resources (`"customerId": "cus_19Ab"`) or **embed** them (`"customer": {"id": "cus_19Ab", "name": "Ada"}`). Linking keeps responses small and avoids stale embedded copies; embedding saves round trips. A common compromise is an **expansion** parameter: `GET /orders/ord_7Hk2?expand=customer,items.product` embeds what the client asks for, up to a documented depth. This gives REST some of GraphQL's flexibility; **sparse fieldsets** (`?fields=id,status,total`) give the rest.

### State changes and actions

Many domain operations are **state transitions**, not field edits. An order moves through states, and only some moves are allowed:

```mermaid title="Order lifecycle: which transitions the API allows"
stateDiagram-v2
    [*] --> PENDING
    PENDING --> PAID: payment succeeds
    PENDING --> CANCELLED: cancel
    PAID --> SHIPPED: ship
    PAID --> CANCELLED: cancel, triggers refund
    SHIPPED --> DELIVERED: delivered
    DELIVERED --> [*]
    CANCELLED --> [*]
```

Notice that `SHIPPED` cannot go to `CANCELLED`: once goods leave, the business process is a return, not a cancellation. If the API let clients `PATCH {"status": "CANCELLED"}`, it would need to reject that patch from `SHIPPED`, trigger a refund from `PAID`, and record a reason, all hidden behind a field write. Three designs are common:

1. **Action endpoint**: `POST /orders/{id}/cancel` with `{"reason": "customer_request"}`. Explicit, easy to authorise separately ("support agents may cancel"), easy to document side effects. Google's API guidelines call these custom methods and write them `POST /v1/orders/{id}:cancel`.
2. **Status field with validation**: `PATCH /orders/{id}` with `{"status": "CANCELLED"}`. Feels more "RESTful" but hides side effects and makes field-level permissions complex.
3. **Create a resource that represents the action**: `POST /orders/{id}/cancellations` or `POST /refunds` with `{"orderId": ...}`. Best when the action has its own lifecycle or data you want to list later (refunds can be partial, can fail, and need an audit trail).

Prefer (1) or (3) for transitions with side effects, and (2) for simple, side-effect-free fields. Whatever you choose, make actions idempotent: cancelling an already-cancelled order should return the order in `CANCELLED` state, not an error, so a retried cancel is harmless. An action that is not allowed from the current state returns `409 Conflict` with a code such as `ORDER_ALREADY_SHIPPED`.

### Preventing lost updates with conditional requests

Two clients read the same resource, both change it, and both save. Without protection, the second save silently erases the first: a **lost update**. HTTP solves this with **conditional requests**. Each representation carries an **ETag** (entity tag), a version identifier the server changes whenever the resource changes. A client that wants to update sends `If-Match: <etag it read>`; the server applies the change only if the resource's current ETag matches, and otherwise answers **`412 Precondition Failed`**. This is **optimistic concurrency control**: no locks are held between read and write, and conflicts are detected at write time. Some APIs require a precondition on updates and answer `428 Precondition Required` when it is missing.

The Java program below models two support agents editing the same customer. Bob's form sends every field, including an email he did not touch, which is common with forms that `PATCH` or `PUT` their whole state.

```java title="Main.java"
import java.util.HashMap;
import java.util.Map;

// Two support agents edit the same customer record. Without a precondition the second save
// silently overwrites the first; with If-Match the server detects the stale write.
public class Main {
    record Customer(String email, String tier, int version) {
        String etag() { return "\"v" + version + "\""; }
    }

    record Response(int status, String etag, String note) {}

    static final Map<String, Customer> store = new HashMap<>();

    // PATCH /v1/customers/{id} with an optional If-Match header
    static Response patch(String id, String ifMatch, String email, String tier) {
        Customer current = store.get(id);
        if (ifMatch != null && !ifMatch.equals(current.etag())) {
            return new Response(412, current.etag(), "Precondition Failed: reload and retry");
        }
        Customer next = new Customer(
                email != null ? email : current.email(),
                tier != null ? tier : current.tier(),
                current.version() + 1);
        store.put(id, next);
        return new Response(200, next.etag(), next.toString());
    }

    static void run(boolean useIfMatch) {
        store.put("c42", new Customer("old@example.com", "SILVER", 1));
        String etagSeenByAlice = store.get("c42").etag();   // both GET the record first
        String etagSeenByBob = store.get("c42").etag();

        // Alice fixes the email. Bob, working from the same old copy, sends his whole form,
        // including the email field he did not touch.
        Response a = patch("c42", useIfMatch ? etagSeenByAlice : null, "new@example.com", null);
        Response b = patch("c42", useIfMatch ? etagSeenByBob : null, "old@example.com", "GOLD");
        System.out.println((useIfMatch ? "with If-Match   " : "without If-Match") + " | Alice "
                + a.status() + " | Bob " + b.status() + " " + b.note());
        if (b.status() == 412) {                             // Bob reloads, reapplies his change
            Customer fresh = store.get("c42");
            Response retry = patch("c42", fresh.etag(), null, "GOLD");
            System.out.println("                 | Bob retries " + retry.status() + " " + retry.note());
        }
    }

    public static void main(String[] args) {
        run(false);
        run(true);
    }
}
```

```output
without If-Match | Alice 200 | Bob 200 Customer[email=old@example.com, tier=GOLD, version=3]
with If-Match    | Alice 200 | Bob 412 Precondition Failed: reload and retry
                 | Bob retries 200 Customer[email=new@example.com, tier=GOLD, version=3]
```

Without `If-Match`, both saves return `200` and Alice's corrected email is overwritten by the old value Bob's form still held: version 3 has `old@example.com`. Nobody gets an error; the data is simply wrong. With `If-Match`, Bob's request carries the ETag `"v1"` he read, the server's current ETag is `"v2"`, and the server refuses with `412`. Bob reloads, sees the new email, reapplies only his change, and version 3 has both edits. The ETag here is a version counter; real servers often use a hash of the representation or a database row version, and in Spring Data JPA the `@Version` column plays the same role ([[c8-optimistic-locking]]).

### Files and long-running work

Two kinds of resource deserve a pattern of their own. **Large files** should not be pushed through JSON APIs as base64: the API creates an upload resource and returns a short-lived **pre-signed URL** to object storage ([[d5-object-storage]]), the client uploads directly, and then confirms. **Long-running work** becomes a job or operation resource with a status, as shown in [[d6-sync-vs-async-api]].

```quiz
Q: A forum API exposes comments only as `/posts/{postId}/comments/{commentId}`. A new moderation tool must list every comment reported in the last hour across all posts. What is the best change?
- [ ] Add `/posts/{postId}/comments/reported` and have the tool call it for every post
- [x] Give comments a canonical top-level collection, `/comments/{id}`, and support `GET /comments?reported=true&since=...`, keeping the nested collection for per-post listing
- [ ] Return all comments of all posts from `/posts?include=comments` and filter on the client
- [ ] Create `/moderation/getReportedComments` as an RPC endpoint
> Comments have their own lifecycle and are accessed in more than one way, so a top-level collection with filters is the natural home, and each comment keeps one canonical URL. Calling a per-post endpoint for every post is an N+1 pattern at API level; returning everything to filter client-side transfers enormous payloads; a one-off RPC endpoint works but does not compose with pagination and other filters the way a filtered collection does.
```

## API versioning and evolution {#d6-versioning}

**API versioning** is how an API makes incompatible changes without breaking clients built against the old behaviour: the provider keeps serving the old contract under one version identifier while offering the new contract under another, and retires the old one on a published schedule. **Evolution** is the broader discipline of changing an API over time, mostly *without* new versions, by making only compatible changes. The goal is to need versions rarely.

### Why versions exist at all

You control your servers, so you can deploy a new server in minutes. You do not control clients. A mobile app version stays installed until users update it, and a measurable fraction never do. A partner's integration was written by a contractor who left. An internal team will upgrade "next quarter". When a change would make any of those clients fail, you either avoid the change, make it compatible (see [[d6-backward-compatibility]]), or put it in a new version that clients opt into.

### Strategies

| Strategy | Example | Strengths | Weaknesses |
|---|---|---|---|
| URL path | `GET /v2/orders/42` | Visible in logs, links and docs; easy to route at the gateway; trivial to test with `curl` | A new major version changes every URL; the same resource has two URLs |
| Custom request header | `X-Api-Version: 2` or `Api-Version: 2026-11-01` | Stable URLs; can version finely | Invisible in links; caches must `Vary` on the header; easy to forget |
| Media type | `Accept: application/vnd.shop.order.v2+json` | Versions the representation, which is what changed | Unfamiliar to many clients; awkward tooling |
| Query parameter | `/orders/42?api-version=2` | Easy to override in a browser | Clutters URLs; easy to omit |
| Date-pinned versions | Each account or client pinned to the version current when it started; header overrides | Clients upgrade one dated change set at a time; provider ships breaking changes continuously | Requires a translation layer for every past change |

**Major versions in the URL** (`/v1/`, `/v2/`) are the most common choice for public REST APIs because they are explicit and easy to operate; changing them is rare and treated as a big event. **Date-based versioning** is used by some large API providers: Stripe pins each account to a dated API version and accepts a `Stripe-Version` header to override it, and GitHub's REST API takes a dated `X-GitHub-Api-Version` header. Behind date-based versioning there is usually a chain of small **version change modules**: the server speaks only the newest version internally, and for an older client it transforms each response backwards through every change made since that client's version (and requests forwards). This keeps one code path for business logic while supporting many contract versions.

For gRPC, the version lives in the protobuf package name (`shop.orders.v1`, `shop.orders.v2`), so both services can be registered side by side. GraphQL APIs usually avoid versions entirely: they add new fields and mark old ones with the `@deprecated` directive, and because clients select fields explicitly, the server can measure exactly who still uses a deprecated field.

### Where the versions are implemented

```mermaid title="One core, two contract versions"
flowchart LR
    C1["Old clients"] -->|"/v1/..."| GW["API gateway"]
    C2["New clients"] -->|"/v2/..."| GW
    GW --> A1["v1 adapter: maps v1 DTOs"]
    GW --> A2["v2 handlers"]
    A1 --> Core["Domain logic and storage"]
    A2 --> Core
```

Notice that the version boundary sits at the edge, in thin adapters that translate requests and responses, while there is one domain model and one database. Copying the whole service per version doubles every bug fix and splits the data; translating at the edge keeps the cost of an old version to a mapping layer and its tests.

### Deprecation and sunset

Retiring a version is a process with four parts.

1. **Announce** with a date, a migration guide and the reason. Twelve months is common for public APIs; internal APIs can move faster.
2. **Signal in every response.** The `Deprecation` header (RFC 9745, 2025) says the resource is or will be deprecated, as a date: `Deprecation: @1767225600` (a Unix timestamp). The `Sunset` header (RFC 8594) gives the date it will stop responding: `Sunset: Wed, 30 Jun 2027 23:59:59 GMT`. A `Link` header can point to the replacement (`rel="successor-version"`) and to documentation (`rel="deprecation"`). Clients and SDKs can log warnings when they see these headers.
3. **Measure** traffic per version, per client ID or API key, and contact the heavy users directly. You cannot retire what you cannot measure.
4. **Brown out, then turn off.** Before the final date, some providers run short scheduled periods where the old version returns errors, so forgotten integrations fail visibly while there is still time to fix them. On the sunset date, old requests get `410 Gone` (or a redirect where meaningful) with a body pointing to the migration guide.

### Worked estimate: how long does an old mobile version linger?

Assumptions: 4 million monthly active users of an app; a release that drops support for `/v1/feed` ships today; each week, 15% of the users still on old app versions update (some have automatic updates, some never open the app store). How long until fewer than 1% of users, 40,000 people, still call `/v1/feed`?

The fraction still on old versions after *n* weeks is 0.85ⁿ. Solve 0.85ⁿ < 0.01: n > ln(0.01) / ln(0.85) = −4.605 / −0.1625 ≈ 28.3. So about **29 weeks, roughly seven months**, before old-version traffic falls below 1%, and the curve has a long tail after that: at 52 weeks, 0.85⁵² ≈ 0.0002, still about 860 users. That is why mobile-facing APIs keep old versions for many months, why apps ship a **minimum supported version** check that can tell very old apps to update, and why it is far cheaper to make the change compatible than to version it.

| Choice | Latency | Consistency for clients | Cost to operate | Complexity | When it fails |
|---|---|---|---|---|---|
| No versions, compatible changes only | None added | Clients see new fields appear | Lowest | Discipline in review and CI | When a change truly must break |
| URL major versions | None | Explicit, per request | Two code paths at the edge for the overlap | Low | Overlap periods drag on |
| Date-pinned versions with transforms | Small transform cost per request | Each client frozen at its date | One core, many transforms to test | High | Transform chain grows long |

**Choose** compatible evolution by default; add a URL major version when a breaking change is unavoidable and clients are many and unknown; consider date-pinned versions when you make frequent small breaking changes to a large external developer base and can invest in the transformation machinery.

## Error modelling {#d6-error-modelling}

**Error modelling** is designing how an API reports failure: which status code each failure gets, what the error body contains, which errors may be retried, and how a client and a support engineer can tell one failure from another. Errors are part of the contract as much as successful responses are, and clients write more code to handle them than to handle success.

### Status code first

The status code is read by everything between the client and your code: retry libraries, load balancers, monitoring, caches. Get the class right before anything else.

| Situation | Status | Retry? |
|---|---|---|
| Body is not valid JSON, a parameter has the wrong type | `400 Bad Request` | No; fix the request |
| No credentials, or expired token | `401 Unauthorized` (with `WWW-Authenticate`) | After re-authenticating |
| Authenticated but not permitted | `403 Forbidden` | No |
| Resource does not exist, *or* exists but the caller may not know it does | `404 Not Found` | No |
| Request conflicts with current state (already shipped, duplicate unique key) | `409 Conflict` | Only after changing something |
| `If-Match` precondition failed | `412 Precondition Failed` | After re-reading |
| Well-formed but semantically invalid (end date before start date) | `422 Unprocessable Content` | No; fix the data |
| Rate limit exceeded | `429 Too Many Requests` (with `Retry-After`) | Yes, after the delay |
| Unexpected server bug | `500 Internal Server Error` | Maybe, with backoff; it may be a permanent bug |
| Upstream returned garbage, or timed out | `502 Bad Gateway`, `504 Gateway Timeout` | Yes, with backoff, if the operation is idempotent |
| Overloaded or in maintenance | `503 Service Unavailable` (with `Retry-After`) | Yes, after the delay |

Teams differ on `400` versus `422` for validation failures. A common convention is `400` for requests that do not match the schema (wrong types, missing required fields) and `422` for requests that match it but break a rule (the transfer's source and destination are the same account). Pick one convention, document it, and use it everywhere.

**401 versus 403 versus 404** has a security dimension. If a user asks for `/invoices/inv_9` belonging to another company, answering `403` confirms that the invoice exists. For resources whose existence is itself private, answer `404` to callers who cannot read them. Use `403` when the caller can see the resource but may not perform this action on it (they can view an order but not refund it).

### The body: RFC 9457 problem details

A status code alone is too coarse: `409` could mean "already shipped" or "SKU already exists", and the client needs to react differently. The standard envelope is **problem details**, defined in RFC 9457 (2023), which replaced RFC 7807 with the same core design. It uses the media type `application/problem+json` and these members:

- `type`: a URI identifying the problem type, ideally pointing at documentation. Defaults to `about:blank` when the status code says everything.
- `title`: a short human-readable summary of the type, the same for every occurrence.
- `status`: the HTTP status code, repeated for convenience.
- `detail`: a human-readable explanation of *this* occurrence.
- `instance`: a URI identifying this occurrence, useful for support.
- **extension members**: anything else the API defines, such as a stable `code`, a `traceId`, or an `errors` array of field-level problems.

Three design rules make error bodies useful. **Stable machine codes**: clients branch on `type` or `code` (`INSUFFICIENT_FUNDS`, `SKU_EXISTS`), never on `title` or `detail`, which you must be free to reword and translate. Treat the set of codes as part of the contract: adding a code is like adding an enum value (old clients must have a default branch), and renaming one is breaking. **Correlation**: include a trace or request ID that also appears in your logs, so a support ticket that quotes it leads straight to the failing request. **No leaks**: never return stack traces, SQL, internal hostnames or other users' data; log those server-side, keyed by the trace ID.

Messages for end users are better produced by the client from the code, in the user's language and voice, than by the server. If the server must return localised text, use `Accept-Language`.

### Hands-on: validate once, report everything

A client that submits a form with five mistakes should learn about all five at once, not one per round trip. The validator below checks a "create transfer" request against its contract, collects every violation with a JSON Pointer to the field (RFC 6901, the same path syntax RFC 9457's examples use), and returns a problem details body. A request that passes the schema but breaks a business rule gets a separate problem type with `422`.

```js title="validate-transfer.js"
// Validate a "create transfer" request against its contract and report every problem at once,
// as an RFC 9457 problem details body with one entry per field (JSON Pointer paths).
const contract = {
  fromAccount: { type: 'string', required: true, pattern: /^ACC-\d{6}$/ },
  toAccount: { type: 'string', required: true, pattern: /^ACC-\d{6}$/ },
  amountCents: { type: 'integer', required: true, min: 1, max: 1_000_000_00 },
  currency: { type: 'string', required: true, enum: ['EUR', 'GBP', 'USD'] },
  reference: { type: 'string', required: false, maxLength: 140 },
};
function validate(body) {
  const errors = [];
  const add = (field, code, detail) => errors.push({ pointer: `/${field}`, code, detail });
  for (const k of Object.keys(body)) if (!contract[k]) add(k, 'UNKNOWN_FIELD', 'not part of the contract');
  for (const [k, r] of Object.entries(contract)) {
    const v = body[k];
    if (v === undefined) { if (r.required) add(k, 'REQUIRED', 'is required'); continue; }
    const ok = r.type === 'integer' ? Number.isInteger(v) : typeof v === r.type;
    if (!ok) { add(k, 'WRONG_TYPE', `must be ${r.type}`); continue; }
    if (r.pattern && !r.pattern.test(v)) add(k, 'BAD_FORMAT', `must match ${r.pattern.source}`);
    if (r.enum && !r.enum.includes(v)) add(k, 'NOT_ALLOWED', `must be one of ${r.enum.join(', ')}`);
    if (r.min !== undefined && v < r.min) add(k, 'TOO_SMALL', `must be at least ${r.min}`);
    if (r.max !== undefined && v > r.max) add(k, 'TOO_LARGE', `must be at most ${r.max}`);
    if (r.maxLength !== undefined && v.length > r.maxLength) add(k, 'TOO_LONG', `max ${r.maxLength} chars`);
  }
  return errors;
}
function handle(body, traceId) {
  const errors = validate(body);
  if (errors.length === 0) {
    if (body.fromAccount === body.toAccount)   // valid shape, but a business rule says no
      return { status: 422, body: { type: 'https://api.example.com/problems/same-account',
        title: 'Cannot transfer to the same account', status: 422, code: 'SAME_ACCOUNT',
        traceId } };
    return { status: 201, body: { id: 'tr_1001', status: 'PENDING' } };
  }
  return { status: 400, body: { type: 'https://api.example.com/problems/validation',
    title: 'Request does not match the contract', status: 400, code: 'VALIDATION_FAILED',
    traceId, errors } };
}
const show = r => {
  const { errors, ...rest } = r.body;
  console.log(r.status, JSON.stringify(rest));
  (errors ?? []).forEach(e => console.log('   ', JSON.stringify(e)));
};
show(handle({ fromAccount: 'ACC-000123', toAccount: 'ACC-000456', amountCents: 2500,
  currency: 'EUR' }, 't-1'));
show(handle({ fromAccount: 'ACC-12', amountCents: -5, currency: 'eur', memo: 'rent' }, 't-2'));
show(handle({ fromAccount: 'ACC-000123', toAccount: 'ACC-000123', amountCents: 2500,
  currency: 'USD' }, 't-3'));
```

```output
201 {"id":"tr_1001","status":"PENDING"}
400 {"type":"https://api.example.com/problems/validation","title":"Request does not match the contract","status":400,"code":"VALIDATION_FAILED","traceId":"t-2"}
    {"pointer":"/memo","code":"UNKNOWN_FIELD","detail":"not part of the contract"}
    {"pointer":"/fromAccount","code":"BAD_FORMAT","detail":"must match ^ACC-\\d{6}$"}
    {"pointer":"/toAccount","code":"REQUIRED","detail":"is required"}
    {"pointer":"/amountCents","code":"TOO_SMALL","detail":"must be at least 1"}
    {"pointer":"/currency","code":"NOT_ALLOWED","detail":"must be one of EUR, GBP, USD"}
422 {"type":"https://api.example.com/problems/same-account","title":"Cannot transfer to the same account","status":422,"code":"SAME_ACCOUNT","traceId":"t-3"}
```

The second request had five problems and the client learns all five in one response, each with a pointer a form can attach to the right input, and a code it can translate. The unknown field `memo` is reported rather than silently ignored, which catches client typos such as `ammount` (whether servers should reject unknown request fields is discussed in [[d6-schema-contracts]]). The third request is valid by the schema and fails a business rule, so it gets its own problem type with a different code: the client shows "you cannot transfer to the same account" instead of highlighting a field.

### Errors across services and protocols

When the API calls other services, it must **translate** their errors, not forward them. A downstream `404 PRODUCT_NOT_FOUND` during checkout may mean the client sent a bad SKU (`422` for the client) or that your catalogue is inconsistent (`500`); a downstream timeout becomes `503` or `504` for your client, with `Retry-After` if you know when to retry. gRPC has its own codes, and gateways map them: `INVALID_ARGUMENT` to `400`, `NOT_FOUND` to `404`, `ALREADY_EXISTS` and `ABORTED` to `409`, `PERMISSION_DENIED` to `403`, `UNAUTHENTICATED` to `401`, `RESOURCE_EXHAUSTED` to `429`, `UNAVAILABLE` to `503`, `DEADLINE_EXCEEDED` to `504`. Rich details travel in gRPC's `google.rpc.Status` message, which carries typed detail objects such as field violations, retry information and help links, the same ideas as problem details. GraphQL reports errors in an `errors` array with an `extensions` object where you put the stable code.

### Worked estimate: the cost of a wrong status class

An API serves 5,000 requests per second; 2% are invalid because of a buggy client release. If validation errors are returned as `500`, the client's HTTP library treats them as retryable and makes up to 3 retries. The invalid traffic grows from 100 to 400 requests per second, an extra 300 requests per second of load that can never succeed; the error-rate dashboard shows 8% server errors (400 of 5,000), paging the on-call engineer for a client bug. Returned as `400`, the same requests cost 100 requests per second, are not retried, and show up on the client team's dashboard instead.

```quiz
Q: A user requests `GET /v1/medical-records/rec_88`, which exists but belongs to another patient. The API knows the caller is authenticated. Which response is most appropriate?
- [ ] 401 Unauthorized, because the user is not authorised for this record
- [ ] 403 Forbidden with detail "record belongs to another patient"
- [x] 404 Not Found, so the response does not reveal that the record exists
- [ ] 200 OK with an empty body
> For resources whose existence is sensitive, answering 404 to callers who may not read them avoids confirming that the ID is real, which also blunts enumeration. 401 means the request lacks valid authentication, which is not the case here. 403 is correct HTTP but leaks existence, and the detail text leaks even more. 200 with an empty body hides the failure from the client and from monitoring.
```

## Backward and forward compatibility {#d6-backward-compatibility}

**Compatibility** describes whether two versions of software can exchange data. **Backward compatibility** means new code can correctly handle data or requests produced by old code. **Forward compatibility** means old code can correctly handle data produced by new code, typically by ignoring what it does not understand. An API change is safe only if every pairing that will exist in production works, and during any rollout, several pairings exist at once.

### Which direction matters where

For an HTTP API the pairings are:

- **Old clients send requests to the new server.** The server must be backward compatible with old requests: it must not start requiring a field old clients never send.
- **Old clients receive responses from the new server.** The *client* must be forward compatible: it must tolerate fields and enum values that did not exist when it was written.
- **New clients talk to an old server.** This happens during a rolling deploy, when some server instances run the old code, and when a mobile app is released before the backend (or a feature flag is off). New clients must cope with fields being absent.
- **Stored data and events**: data written by old code is read by new code for years (backward), and during rollouts messages written by new producers are read by old consumers (forward).

Because servers are deployed instance by instance ([[d4-availability]]), even an API with a single client experiences a period where version N and N+1 run side by side. That is why compatibility is a property you must design for, not just a concern for public APIs.

### Safe and breaking changes

| Change | Old client reading new responses | Old client sending to new server | Verdict |
|---|---|---|---|
| Add an optional response field | Fine if the client ignores unknown fields | n/a | Safe for tolerant clients |
| Add an optional request field with a default | n/a | Old requests use the default | Safe |
| Add a required request field | n/a | Old requests rejected | Breaking |
| Remove or rename a response field | Client misses data it relies on | n/a | Breaking |
| Change a field's type (`"42"` to `42`, object to list) | Parsing fails | Validation fails | Breaking |
| Add an enum value in a response | Client may crash on an unknown value | n/a | Breaking for strict clients; safe if clients have a default branch |
| Tighten validation (max length 200 to 100) | n/a | Previously valid requests rejected | Breaking |
| Loosen validation | n/a | Fine | Safe for requests; new values may surprise readers |
| Change default sort order or page size | Silently different results | Silently different results | Behaviourally breaking |
| Change semantics (amount now includes tax) | Silently wrong | Silently wrong | The most dangerous breaking change |

The last two rows matter because no schema check catches them. A field keeping its name and type while changing its meaning breaks clients without a single parse error.

### Hands-on: which changes break which readers?

The simulation applies seven changes to a small user schema and checks three pairings: a new reader on old data, an old **strict** reader on new data (rejects unknown fields and unknown enum values, as some generated clients and validators do), and an old **tolerant reader** on new data (ignores unknown fields, accepts unknown enum values for the code to handle).

```js title="compatibility-matrix.js"
// Which schema changes break which readers? A writer emits a sample using its schema;
// a reader parses it with its own schema, either strictly or as a "tolerant reader".
const v1 = {
  id: { type: 'string', required: true },
  name: { type: 'string', required: true },
  email: { type: 'string', required: false },
  status: { type: 'enum', values: ['ACTIVE', 'SUSPENDED'], required: true },
};
const sample = { string: 'x', number: 7 };
const write = schema => Object.fromEntries(Object.entries(schema).map(([k, f]) =>
  [k, f.type === 'enum' ? f.values[f.values.length - 1] : sample[f.type]]));

function read(schema, data, tolerant) {
  for (const k of Object.keys(data))
    if (!schema[k] && !tolerant) return `unknown field ${k}`;
  for (const [k, f] of Object.entries(schema)) {
    if (!(k in data)) { if (f.required) return `missing ${k}`; continue; }
    const v = data[k];
    if (f.type === 'enum') {
      if (!f.values.includes(v) && !tolerant) return `bad enum ${v}`;
    } else if (typeof v !== f.type) return `${k} is ${typeof v}`;
  }
  return 'ok';
}
const change = (fn) => { const s = structuredClone(v1); fn(s); return s; };
const changes = {
  'add optional field': change(s => { s.phone = { type: 'string', required: false }; }),
  'add required field': change(s => { s.country = { type: 'string', required: true }; }),
  'remove optional field': change(s => { delete s.email; }),
  'remove required field': change(s => { delete s.name; }),
  'rename field': change(s => { s.fullName = s.name; delete s.name; }),
  'change field type': change(s => { s.id = { type: 'number', required: true }; }),
  'add enum value': change(s => { s.status.values.push('DELETED'); }),
};
console.log('change                | new reads old    | old strict reads new   | old tolerant reads new');
for (const [label, v2] of Object.entries(changes)) {
  const cells = [read(v2, write(v1), true), read(v1, write(v2), false), read(v1, write(v2), true)];
  console.log(`${label.padEnd(21)} | ${cells[0].padEnd(16)} | ${cells[1].padEnd(22)} | ${cells[2]}`);
}
```

```output
change                | new reads old    | old strict reads new   | old tolerant reads new
add optional field    | ok               | unknown field phone    | ok
add required field    | missing country  | unknown field country  | ok
remove optional field | ok               | ok                     | ok
remove required field | ok               | missing name           | missing name
rename field          | missing fullName | unknown field fullName | missing name
change field type     | id is string     | id is number           | id is number
add enum value        | ok               | bad enum DELETED       | ok
```

Read the table column by column.

- **Strict old readers break on every addition**, including the harmless optional field. A client that fails on unknown fields turns every future feature into a breaking change, which is why clients should be **tolerant readers**: read the fields you need, ignore the rest. Generated JSON clients often have a setting for this (in Jackson, `FAIL_ON_UNKNOWN_PROPERTIES`; Spring Boot's default object mapper already disables it).
- **Tolerant readers survive additions**, but no reader survives removal of a field it requires, a rename (which is a removal plus an addition), or a type change.
- **Adding a required field** breaks backward compatibility: the new reader rejects old data that lacks it. Add new fields as optional with a default, and make them required only in a new version, if ever.
- **Enum additions** pass the tolerant reader here only because it accepts unknown values; the client's code must still do something sensible with `DELETED`, such as showing a generic state, which means it needed a default branch from day one. Document enums in responses as **open** ("new values may be added").

### Expand and contract: making a breaking change safely

Suppose `name` must become `firstName` and `lastName`. Doing it in one step breaks every old client. The **expand and contract** pattern (also called **parallel change**) splits it into compatible steps:

```mermaid title="Expand and contract for renaming a field"
flowchart LR
    E["1. Expand: write and return both name and firstName/lastName"] --> M["2. Migrate: clients switch, backfill old rows, measure usage"]
    M --> D["3. Deprecate: mark name deprecated, announce sunset"]
    D --> C["4. Contract: stop returning name once usage is near zero, or only in v2"]
```

Notice that every step on its own is a compatible change: adding fields, then removing a field nobody reads. The same pattern applies to database columns ([[c7-schema-migrations]]) and event schemas; the server keeps both representations consistent during the overlap, and the contraction waits for evidence from usage metrics, not for a date alone.

### Compatibility in Protocol Buffers

Protobuf's binary format makes compatibility rules mechanical, which is why gRPC interviews ask about them:

- **Field numbers are the identity.** Renaming a field is safe on the wire (but breaks JSON mappings and generated code that uses the name); changing a field's number is a removal plus an addition.
- **Never reuse a number.** When you delete a field, add `reserved 4;` and `reserved "old_name";` so nobody reuses them later. A reused number makes old data decode as the wrong field.
- **Adding fields is safe.** Old readers skip unknown numbers, and since protobuf 3.5, proto3 parsers keep unknown fields and write them back out, so a message passing through an old service is not stripped.
- **Missing fields read as defaults** (0, empty string, false) in proto3. That makes "not set" and "set to zero" indistinguishable unless the field is declared `optional` (supported again in proto3 since 3.15) or wrapped in a message.
- **Some type changes are wire-compatible** (`int32`, `int64`, `uint32` and `bool` share the varint encoding) but can truncate values, so treat them as breaking unless you have checked the ranges.
- **Enums in proto3 are open**: an unknown value is kept as its number, and Java generated code reports it as `UNRECOGNIZED`, so switch statements need a default case.

Tools such as `buf breaking` check a `.proto` change against the previous version in CI and fail the build on incompatible edits.

```quiz
Q: A team adds `"status": "ON_HOLD"` as a new possible value in their public order API. A week later, an old Android app version crashes on some orders. What design choice would have prevented this?
- [ ] Sending the status as an integer instead of a string
- [ ] Making the status field optional in the response
- [x] Documenting the enum as open and requiring clients to handle unknown values with a default, ideally from the API's first version
- [ ] Returning 409 for orders that are on hold
> An enum value added to a response is invisible to schema checks but breaks any client that switches exhaustively over known values. The fix is part of the original contract: declare that new values may appear and that clients must map unknown ones to a safe default. An integer encoding has the same problem, making the field optional does not stop the new value from being sent, and returning an error for on-hold orders breaks the read itself.
```

## Schema contracts and validation {#d6-schema-contracts}

A **schema contract** is a machine-readable description of an API's requests, responses and errors, such as an OpenAPI document, a `.proto` file, a GraphQL schema or an Avro or JSON Schema for events, that both sides treat as the source of truth. **Validation** is checking real traffic against that contract and against the rules the schema cannot express. Together they turn the prose promises of an API into something tools can enforce, generate code from and test against.

### Contract-first or code-first

In **contract-first** development, the team writes the OpenAPI or `.proto` file, reviews it like code, and generates server interfaces, client SDKs, documentation and mock servers from it. In **code-first**, the server code is annotated and the schema is generated from it (springdoc-openapi for Spring Boot, [[c6-openapi-springdoc]]). Contract-first catches design problems before anything is built and lets client and server teams work in parallel against a mock; code-first keeps the schema in sync with the implementation automatically but tends to leak implementation details into the contract. Large organisations with many consumers usually prefer contract-first; small teams owning both ends often start code-first. Either way, the schema must be **published and versioned** alongside the API.

OpenAPI 3.1 and later use JSON Schema (draft 2020-12) for data shapes, so the same tooling can validate requests, responses and stored JSON. A fragment for the transfer request from the error section looks like this:

```yaml title="openapi-fragment.yaml"
components:
  schemas:
    CreateTransfer:
      type: object
      additionalProperties: false
      required: [fromAccount, toAccount, amountCents, currency]
      properties:
        fromAccount: { type: string, pattern: "^ACC-[0-9]{6}$" }
        toAccount: { type: string, pattern: "^ACC-[0-9]{6}$" }
        amountCents: { type: integer, minimum: 1, maximum: 100000000 }
        currency: { type: string, enum: [EUR, GBP, USD] }
        reference: { type: string, maxLength: 140 }
```

### Layers of validation

Validation happens in layers, each catching a different class of error and mapping to a different response:

1. **Syntax**: is the body valid JSON, is the content type right, is it under the size limit? Failures: `400`, `415 Unsupported Media Type`, `413 Content Too Large`.
2. **Schema**: types, required fields, formats, ranges, enums, unknown fields. Failures: `400` (or `422` by your convention), with field pointers. This layer can run at the gateway or in a shared middleware, generated from the contract.
3. **Semantic and business rules**: end date after start date, the account exists, the balance suffices, the order is still `PENDING`. Failures: `422` or `409`. This needs the domain and the database, so it lives in the service.
4. **Authorisation**: may *this* caller do *this* to *this* resource? Failures: `403` or `404`. Must run on every request, in the service, with the resource loaded.

Validate on the server even if the client validates too: client checks are for user experience, server checks are for correctness and security. Never build SQL or queries from unvalidated input.

### Strict requests, tolerant responses

Should a server reject unknown fields in requests (`additionalProperties: false`), when the previous section told clients to ignore unknown fields in responses? The two rules fit together. Rejecting unknown request fields catches client bugs such as typos, which would otherwise be silently ignored, leaving a user wondering why their `refrence` was not saved. Since the server defines the contract, a client cannot legitimately send fields the server does not know. The exception is when a client may be newer than the server, for example during a rollout where a new app version ships before the backend feature is enabled; there, either the server accepts and ignores, or the client checks a capability flag before sending. Whichever you choose, document it, and keep responses open to addition.

### Contracts in the delivery pipeline

A contract is only useful if changes to it are checked:

- **Breaking-change detection in CI**: compare the proposed OpenAPI document or `.proto` files with the published ones and fail the build on removals, type changes and new required fields (OpenAPI diff tools, `buf breaking`).
- **Response validation in tests**: run the server's integration tests with a validator that checks every response against the schema, so the code cannot drift from the contract.
- **Consumer-driven contract tests**: each consumer publishes the interactions it relies on, and the provider's build verifies them, so a provider learns before deploying that a change would break a specific consumer ([[d6-contract-testing]]).
- **Schema registries for events**: Kafka and similar systems commonly use a registry that stores each topic's schema versions and rejects new versions that violate the topic's compatibility mode. Confluent Schema Registry's modes include `BACKWARD` (the default: consumers on the new schema can read data written with the previous one), `FORWARD`, `FULL`, their `_TRANSITIVE` variants that check against all earlier versions, and `NONE`.

```quiz
Q: A team's CI compares each pull request's OpenAPI document with the published one. Which change should the check reject as breaking for existing clients?
- [ ] Adding an optional `giftMessage` field to the create-order request
- [ ] Adding a new `GET /v1/orders/{id}/invoice` endpoint
- [x] Changing `quantity` in the create-order request from `maximum: 100` to `maximum: 20`
- [ ] Adding a new field `estimatedDelivery` to the order response
> Tightening a request constraint means requests that were valid yesterday are rejected today, so old clients that order 50 items start failing. Adding optional request fields, new endpoints and new response fields are all compatible, provided clients ignore unknown response fields. Tightening validation feels like a fix, which is why it slips through review without an automated check.
```

## Partial success and bulk APIs {#d6-partial-failures-api}

A **bulk API** lets a client create, update or delete many items in one request. **Partial success** is what happens when some items in that request succeed and others fail. A bulk API must decide whether the request is **atomic** (all items succeed or none do) or **per-item** (each item succeeds or fails on its own), and per-item designs must report each item's outcome precisely enough that the client can retry only the failures, safely.

### Why bulk endpoints exist

Importing 10,000 products one request at a time is slow and expensive. With a 100 ms round trip and requests sent one after another, it takes 10,000 × 0.1 s = 1,000 s, about 17 minutes. Eight parallel connections cut it to about 2 minutes but multiply load spikes, and a rate limit of 10 requests per second brings it back to 1,000 s regardless. Batches of 500 make 20 requests; if the server spends 2 ms per item, each takes about 0.1 + 500 × 0.002 = 1.1 s, so the import finishes in about 22 seconds sequentially, with 20 requests counted against the rate limit instead of 10,000. Bulk endpoints also let the server use batch inserts and one transaction per batch, which databases handle far more efficiently than thousands of separate commits.

### Atomic or per-item

| Design | Behaviour | Response | Choose when |
|---|---|---|---|
| **Atomic** | One transaction; any failure rolls back everything | `201`/`200` on success; on failure one error naming the failing item | Items only make sense together (an order's lines, a ledger's debit and credit), batches are small |
| **Per-item (best effort)** | Each item processed independently | `200` (or `207 Multi-Status`) with an array of per-item results in request order | Items are independent (importing products, sending notifications), batches are large |
| **Asynchronous bulk job** | Request accepted as a job; items processed in the background | `202 Accepted` + job resource; results available as a paginated list or a file | Very large batches, or processing longer than a request timeout |

For per-item responses, `207 Multi-Status` comes from WebDAV (RFC 4918); some APIs use it to make partial results explicit, while many return `200` and put per-item statuses in the body. Either works if documented. What matters is that the top-level status does not lie: a `201` for a batch where half the items failed will be treated as complete success by careless clients. Many APIs return `200` with results when the request itself was processed, and `400` when the batch as a whole is malformed (too many items, invalid envelope).

### Hands-on: per-item results and safe retries

The simulation sends six products to a batch-create endpoint. Item 2 has an invalid price, and item 3's SKU already exists. It runs the atomic design, the per-item design, a resend of the identical batch after a lost response (with per-item idempotency keys), and the same resend without keys.

```js title="bulk-partial-success.js"
// POST /v1/products:batchCreate with six items. One is invalid, one clashes with an existing SKU.
function makeServer() {
  const skus = new Set(['MUG-XL']);              // already in the catalogue
  const results = new Map();                     // item idempotency key -> first result
  let nextId = 100;
  function check(item) {
    if (!(item.priceCents > 0)) return { status: 400, code: 'INVALID_PRICE' };
    if (skus.has(item.sku)) return { status: 409, code: 'SKU_EXISTS' };
    return null;
  }
  return {
    count: () => skus.size - 1,
    atomic(items) {                              // all or nothing, like one transaction
      const firstBad = items.map(check).findIndex(Boolean);
      if (firstBad >= 0) return { failedIndex: firstBad, ...check(items[firstBad]) };
      items.forEach(i => skus.add(i.sku));
      return { status: 201, created: items.length };
    },
    perItem(items, useKeys) {                    // each item succeeds or fails on its own
      const out = items.map((item, index) => {
        if (useKeys && results.has(item.key)) return { index, ...results.get(item.key) };
        const err = check(item);
        const r = err ?? (skus.add(item.sku), { status: 201, id: `p_${nextId++}` });
        if (useKeys) results.set(item.key, r);
        return { index, ...r };
      });
      return { status: 200, results: out };
    },
  };
}
const items = [
  { key: 'k1', sku: 'BOOK-1984', priceCents: 1299 }, { key: 'k2', sku: 'PEN-BLUE', priceCents: 250 },
  { key: 'k3', sku: 'LAMP-01', priceCents: 0 },      { key: 'k4', sku: 'MUG-XL', priceCents: 899 },
  { key: 'k5', sku: 'CUP-S', priceCents: 450 },      { key: 'k6', sku: 'NOTE-A5', priceCents: 199 },
];
const summary = r => r.results.map(x => `${x.index}:${x.status}${x.code ? ' ' + x.code : ''}`).join(', ');

let s = makeServer();
console.log('atomic   :', JSON.stringify(s.atomic(items)), '| products created:', s.count());
s = makeServer();
console.log('per-item :', summary(s.perItem(items, true)), '| created:', s.count());
// The response was lost; the client resends the identical batch.
console.log('resend   :', summary(s.perItem(items, true)), '| created:', s.count());
s = makeServer();
s.perItem(items, false);
console.log('no keys, resend:', summary(s.perItem(items, false)), '| created:', s.count());
```

```output
atomic   : {"failedIndex":2,"status":400,"code":"INVALID_PRICE"} | products created: 0
per-item : 0:201, 1:201, 2:400 INVALID_PRICE, 3:409 SKU_EXISTS, 4:201, 5:201 | created: 4
resend   : 0:201, 1:201, 2:400 INVALID_PRICE, 3:409 SKU_EXISTS, 4:201, 5:201 | created: 4
no keys, resend: 0:409 SKU_EXISTS, 1:409 SKU_EXISTS, 2:400 INVALID_PRICE, 3:409 SKU_EXISTS, 4:409 SKU_EXISTS, 5:409 SKU_EXISTS | created: 4
```

- **Atomic**: one bad item rejects the whole batch, and nothing is created. Correct when items depend on each other; frustrating for an import, where the user must fix item 2 and 3 and resend everything.
- **Per-item**: four products are created and the response says exactly which two failed and why, by index, so the client can fix and resend only those two.
- **Resend with keys**: the client never saw the first response and sends the same batch again. Each item carries an idempotency key, so the server replays each item's first outcome. No duplicates, and the client gets the same results it missed.
- **Resend without keys**: here the SKU's uniqueness constraint prevents duplicates, but the client now sees `409 SKU_EXISTS` for four items that its *own* first request created, and must guess whether they are its own. For resources without a natural unique key, such as orders or messages, the resend would simply create duplicates. Per-item idempotency keys (or client-generated IDs) make bulk retries safe and unambiguous.

### Design rules for bulk endpoints

- **Cap the batch size** (by item count and bytes) and say so in the contract; return `400` or `413` above it. Unbounded batches are a denial-of-service vector and blow through request timeouts.
- **Return results in request order**, each with its index (and the client's own reference if it sent one), the item status and either the created resource's ID or a problem object.
- **Make each item idempotent**, with a key per item or client-supplied IDs, as above.
- **Define ordering and dependencies**: can item 5 refer to item 2 created in the same batch? If yes, the batch is effectively atomic or needs ordered processing; say which.
- **Decide what partial means for side effects**: if a batch sends notifications, does a failed item still notify?
- **Move large or slow batches to a job** ([[d6-sync-vs-async-api]]): accept with `202`, process in the background, expose results as a paginated list ([[d6-pagination]]).
- **Use the same pattern for partial results in reads**: an aggregated response that could not reach one backend (a dashboard missing its recommendations panel) should say which part is missing, for example with a `warnings` array, rather than failing entirely or pretending to be complete. GraphQL's `data` plus `errors` response is the same idea.

```quiz
Q: A client sends a batch of 200 notification requests to `POST /v1/notifications:batchSend`, the connection drops after 30 seconds, and the client does not know which notifications were sent. What contract feature lets it recover without sending duplicates?
- [ ] An atomic batch, so the client knows either all or none were sent
- [ ] Returning 207 Multi-Status instead of 200
- [x] A client-supplied idempotency key or ID per item, so resending the whole batch makes the server replay outcomes for items it already processed
- [ ] A smaller maximum batch size
> When a response is lost, the client must be able to resend safely, and per-item keys let the server recognise items it already processed and return their original results. Atomicity would not help here: sending notifications is a side effect that cannot be rolled back, and the client still would not know whether the batch committed. The choice of 207 versus 200 changes how results are labelled, not whether duplicates happen; a smaller batch reduces how much is at stake but does not remove the ambiguity.
```

## Failure walkthroughs

### A field rename ships without expand and contract

1. A backend engineer renames `deliveryDate` to `estimatedDeliveryAt` in the order response because the new name is clearer. Tests pass because the web app, in the same repository, was updated in the same pull request.
2. The deploy rolls out. Within minutes, crash reports spike in the Android app: three older app versions parse `deliveryDate` as required and throw when it is missing. iOS shows an empty delivery date instead of crashing, so nobody notices there.
3. The team rolls back. Because the deploy was a rolling one, both versions ran for a few minutes, and some orders cached at the CDN still carry the new shape for the cache's lifetime, so a few crashes continue after the rollback.
4. The fix: return both fields (expand), ship app updates that read the new one, watch the share of requests from app versions that read only the old field fall towards zero, and remove the old field later. A breaking-change check in CI would have stopped the original pull request.

### A partner's integration is silently wrong after a semantics change

1. The `amount` field in the invoices API used to exclude tax. A product change makes it include tax; the name and type are unchanged, so no schema check fires.
2. A partner's accounting system adds tax on top of `amount`, as it always did. Its invoices now overcharge customers by the tax rate.
3. The partner notices only when customers complain, weeks later. Refunds and reissued invoices follow.
4. The fix is procedural and contractual: a semantic change is a breaking change. Add a new field (`amountIncludingTax`) and keep `amount` meaning what it meant, or introduce the change only in a new version, with notice.

### A version is switched off on the announced date

1. `/v1` was announced for sunset twelve months ahead, with `Deprecation` and `Sunset` headers on every response. Traffic fell from 100% to 3%.
2. Two weeks before the date, a one-hour brownout returns `410 Gone` from `/v1`. Two partners open urgent tickets; their integrations were running unattended. They migrate within the two weeks.
3. On the sunset date, `/v1` returns `410` with a problem body linking to the migration guide. Remaining traffic, mostly old test scripts and abandoned keys, fails visibly.
4. What made it work: per-client usage data, direct contact with the largest users, a brownout to surface forgotten integrations, and an error body that tells the caller exactly what to do.

## In real systems

- **Payment APIs** are the reference for careful evolution: prefixed opaque IDs, idempotency keys on every create, expandable objects, dated versions with transformation layers, and detailed machine-readable error codes with documentation links.
- **Google's API Improvement Proposals (AIPs)** document resource-oriented design at scale: standard methods (`Get`, `List`, `Create`, `Update`, `Delete`), custom methods with the `:verb` syntax, long-running operations, field masks for partial updates, and the rule that compatible changes are the default.
- **Spring Boot 3** returns RFC 9457 problem details through `ProblemDetail` and `ErrorResponse` when enabled ([[c6-problemdetail]]), and Spring Framework 7 adds first-class API versioning support ([[c6-framework7-api-versioning]]).
- **GraphQL APIs** evolve with `@deprecated` field annotations and usage analytics instead of versions.
- **Event-driven systems** put schemas in a registry with an enforced compatibility mode, so a producer cannot publish an incompatible schema at all.

## Trade-offs and alternatives

The central trade-off in this lesson is **stability for clients against freedom for the provider**. Every guarantee you give (fields never removed, enums never extended without notice, versions supported for a year) costs engineering time and slows change; every guarantee you withhold pushes cost onto clients. Public APIs with thousands of integrators lean strongly towards stability. Internal APIs between teams in one company can move faster, especially when consumer-driven contract tests tell the provider exactly which consumers a change would break. And an API with a single client deployed together with the server, such as a web app's own backend, can change freely as long as rolling deploys are handled.

Alternatives to versioning include **feature flags per client** (new behaviour enabled per API key), **capability negotiation** (clients state which features they understand), and **GraphQL-style field deprecation**. Alternatives to bulk endpoints include **batching at the transport level** (HTTP/2 multiplexing makes many small requests cheaper, though it does not reduce rate-limit counts or database commits) and **file-based imports** (upload a CSV to object storage and process it as a job).

## Common mistakes

- **Exposing database tables as resources.** Every schema refactor becomes an API break, and clients make many calls to assemble one concept. Model aggregates.
- **Sequential IDs without authorisation checks.** Changing `/invoices/1043` to `/invoices/1044` must never show another customer's invoice. Check object-level access on every request.
- **Returning 64-bit integers as JSON numbers.** Browsers silently round them. Send IDs as strings.
- **Status via `PATCH` for transitions with side effects.** Hidden refunds and emails behind a field write are hard to authorise and audit. Use actions or action resources for transitions.
- **No concurrency control on updates.** Last write wins silently. Use ETags with `If-Match`, or version fields.
- **Clients that fail on unknown fields or enum values.** Every addition becomes a breaking change. Be a tolerant reader; give every enum switch a default.
- **Tightening validation as a "fix".** Requests that worked yesterday fail today. Treat it as a breaking change.
- **Error codes in prose.** Clients that parse `detail` text break when you fix a typo. Provide stable codes.
- **`500` for client mistakes.** Triggers retries and pages the wrong team.
- **Versioning every change.** Additive changes need no new version; reserve versions for unavoidable breaks.
- **Bulk endpoints that return one status for mixed results.** Clients assume all succeeded. Return per-item outcomes and make items idempotent.

## Interview perspective

Interviewers probe these topics through design questions ("design the API for X") and follow-ups ("what happens when you need to change it?"). A strong candidate models a few clean resources, handles state transitions deliberately, mentions idempotency, errors and pagination in passing, and has a plan for evolution.

> [!INTERVIEW] What a strong answer sounds like
> "Bookings are a top-level resource, `/v1/bookings/{id}` with opaque prefixed IDs, created with `POST /v1/bookings` and an idempotency key. Cancelling is `POST /v1/bookings/{id}/cancel`, idempotent, returning 409 `ALREADY_CHECKED_IN` when it is too late. Updates use ETags so two agents cannot overwrite each other. Errors are RFC 9457 problem details with a stable code and a trace ID. We evolve additively: new optional fields, open enums, clients ignore unknown fields, and a CI check blocks breaking changes; if we must break something we use expand and contract, or a `/v2` with a 12-month sunset and Deprecation and Sunset headers."

Questions you should expect, and what a strong answer covers:

- **"Model comments on posts" or "model a shared cart".** Canonical homes, nesting only for true ownership, filters for cross-cutting queries, IDs, and who may do what.
- **"How would you cancel a booking?"** Action endpoint versus status patch versus cancellation resource; idempotency; conflict codes for invalid transitions; side effects.
- **"How do you version this API?"** URL major versions or headers, compatible changes by default, deprecation process, measuring usage, and the mobile long tail.
- **"Which changes are breaking?"** Removals, renames, type changes, new required inputs, tightened validation, semantic changes; enum additions for strict clients.
- **"Design the error response."** Status code classes, problem details, stable codes, field errors, retryability, trace IDs, no internal leaks; 401 versus 403 versus 404.
- **"How would you let clients create 10,000 records?"** Batch endpoint with a size cap, per-item results and idempotency, or an asynchronous import job.

Follow-ups interviewers push on: "Two users edit the same record; what happens?", "A field must change type; walk me through it.", "How do you know nobody uses v1 any more?", "Half the batch failed; what does the client do?" and "How does a gRPC service evolve its messages?".

Mistakes that cost candidates: verbs in every URL without a reason; deep nesting; ignoring concurrency on updates; claiming "we'll just version it" for every change; returning one success status for partial failures; and forgetting that rolling deploys mean old and new code run together.

## Practice

### Easy: classify the changes

For a public JSON API whose clients are tolerant readers, classify each change as safe or breaking: (a) add an optional `notes` field to the order response; (b) make the optional `phone` field in the create-customer request required; (c) change `createdAt` from a Unix timestamp number to an ISO 8601 string; (d) add a new `GET /v1/orders/{id}/timeline` endpoint; (e) add the value `REFUNDED` to the response field `paymentStatus`; (f) raise the maximum page size from 100 to 200.

> [!HINT] Hint
> Ask, for each change: could a request that worked yesterday fail today, or could a client's correct code produce a wrong result today?

> [!HINT] Solution
> (a) Safe: tolerant readers ignore it. (b) Breaking: old clients that omit `phone` start getting validation errors. (c) Breaking: a type change fails parsing, or worse, is misread. Add `createdAtIso` alongside instead. (d) Safe: new endpoints affect no existing call. (e) Safe only if clients were told the enum is open and handle unknown values; otherwise breaking for clients that switch exhaustively. Announce it either way. (f) Safe for requests (anything valid before is still valid), though clients relying on the old maximum for memory sizing may receive larger pages only if they ask for them, so it is compatible.

### Medium: design errors and concurrency for a seat-booking API

A theatre API lets box-office staff hold seats (`POST /v1/performances/{id}/holds` with a list of seats) and later convert a hold into a booking. Design (1) the problem types and status codes for: a seat already held by someone else, a performance that has started, a malformed seat label, a hold that expired, and a missing authentication token; (2) how two staff members editing the same booking's customer details avoid overwriting each other; (3) what a client does on each error.

> [!HINT] Hint
> Separate "fix the request" from "the world changed" from "try again later", and remember that the seat conflict needs to say which seats.

> [!HINT] Solution
> (1) Seat already held: `409 Conflict`, `code: SEATS_UNAVAILABLE`, with an extension listing the unavailable seats so the client can offer alternatives. Performance started: `409` or `422` with `code: PERFORMANCE_STARTED` (the request is well-formed but the state forbids it; pick one convention). Malformed seat label: `400`, `code: VALIDATION_FAILED`, `errors: [{pointer: "/seats/2", code: "BAD_FORMAT"}]`. Expired hold, when converting: `409`, `code: HOLD_EXPIRED`, or `410 Gone` for the hold resource itself; either way a stable code. Missing token: `401` with `WWW-Authenticate: Bearer`. All bodies are `application/problem+json` with `type`, `title`, `status`, `code` and `traceId`.
>
> (2) `GET /v1/bookings/{id}` returns an `ETag`. `PATCH` requires `If-Match`; a stale ETag returns `412` with `code: STALE_VERSION`, and a missing one returns `428 Precondition Required`. The client reloads, shows the other person's change, and reapplies its edit.
>
> (3) `SEATS_UNAVAILABLE`: show which seats are gone and offer the next best; do not retry automatically. `PERFORMANCE_STARTED`, `HOLD_EXPIRED`: tell the user, start over. `VALIDATION_FAILED`: highlight fields by pointer. `401`: refresh the token, retry once. `412`: reload and merge. Any `503` with `Retry-After`: retry after the delay with the same idempotency key.

### Hard: rename and retype a field across web, mobile and partners

An e-commerce API's order response has `"price": 12.99` (a JSON number in the order's currency, which is in a separate `currency` field). The team must move to `"price": {"amount": 1299, "currency": "EUR"}` because floating-point prices caused rounding errors in partner accounting. Clients: the company's web app (deployed daily), iOS and Android apps (4 million users, 15% of users on old versions upgrade each week), and 300 partner integrations. Plan the change end to end: the sequence of API changes, how you measure progress, the deprecation signals, how long each phase lasts, and what you do about partners who never migrate.

> [!HINT] Hint
> Changing a field's type in place is breaking for everyone. Use expand and contract, and use the decay estimate from the versioning section for the mobile tail.

> [!HINT] Solution
> **Expand (week 0).** Add a new field, `priceMoney: {amount, currency}`, to every order representation, computed from the same stored integer minor units (fix the storage first if prices are stored as floats). Keep `price` exactly as it is. This is compatible for every tolerant client. Add it to the OpenAPI document, mark `price` as deprecated in the schema, and update SDKs to read `priceMoney`.
>
> **Migrate.** The web app switches in days. The mobile apps switch in their next release; the "old version" share decays as 0.85ⁿ, so about 29 weeks until under 1% of users still read `price`, roughly seven months. Partners get an announcement with a migration guide, a 12-month timeline and a changelog entry; responses start carrying `Deprecation` and `Sunset` headers and a `Link` to the guide.
>
> **Measure.** You cannot see which fields a JSON client reads, so measure by client: app version from the `User-Agent` or a version header, and API key for partners. Track, per week, the share of order reads from app versions that predate `priceMoney` and the list of partners that have not confirmed migration or that never send a header or SDK version known to use the new field. Contact the top partners by traffic directly.
>
> **Contract.** For the first-party apps, ship a minimum-supported-version check once the old share is under about 1%, prompting the remaining users to update. For partners, after 12 months, run two brownouts (an hour, then a day) where `price` is omitted, to surface forgotten integrations, then remove `price` from `/v1` responses. Alternatively, if a few large partners cannot migrate, keep `price` only for their API keys via a version pin (the date-pinned approach) and remove it for everyone else; that bounds the cost to a small transformation.
>
> **Avoid the trap.** Do not reuse the name `price` for the new object in `/v1`: that is a type change in place, and partner parsers would break or, worse, read garbage. If you want the clean name back, it belongs in `/v2`, where `price` is the object from day one.

## Quick revision {#quick-revision}

- Model aggregates the client acts on, not tables. Collections (`/orders`), items (`/orders/{id}`), sub-resources only for true ownership, about two levels of nesting at most, top-level collections plus filters for cross-cutting queries.
- IDs: unique, stable, opaque strings; time-ordered (UUIDv7, ULID, Snowflake) for index-friendly inserts; type prefixes help; never rely on unguessability for authorisation (BOLA is the top API vulnerability); send 64-bit IDs as strings.
- Transitions with side effects: action endpoints (`POST /orders/{id}/cancel`) or action resources (`/refunds`); idempotent; invalid transition = `409` with a stable code.
- Lost updates: ETag + `If-Match` → `412 Precondition Failed`; `428` when a precondition is required but missing.
- Versioning: compatible evolution by default; URL major versions for unavoidable breaks; header/media-type and date-pinned alternatives; adapters at the edge over one core. Deprecate with notice, `Deprecation` (RFC 9745) and `Sunset` (RFC 8594) headers, usage measurement, brownouts, then `410 Gone`. Mobile tails decay slowly (15%/week → about 29 weeks to 1%).
- Errors: status class first (4xx fix the request, 5xx may succeed later); RFC 9457 problem details (`type`, `title`, `status`, `detail`, `instance` + extensions); stable codes, field pointers, trace IDs, no internal leaks; 404 to hide existence; translate downstream errors.
- Compatibility: backward = new code handles old data/requests; forward = old code handles new data. Safe: optional additions, new endpoints, loosened request validation. Breaking: removals, renames, type changes, new required inputs, tightened validation, semantic changes; enum additions for strict clients. Tolerant readers; open enums; expand and contract for breaking changes.
- Protobuf: field numbers are identity; never reuse (use `reserved`); unknown fields skipped and preserved; missing = default unless `optional`; `buf breaking` in CI.
- Schema contracts: contract-first or code-first; OpenAPI 3.1+ uses JSON Schema 2020-12; validation layers syntax → schema → business → authorisation; strict on requests, tolerant on responses; breaking-change checks, response validation, consumer-driven contract tests, schema registries with compatibility modes.
- Bulk: atomic for dependent items, per-item for independent items, async job for large batches; cap size; per-item results in order; per-item idempotency keys; top-level status must not claim full success.

## Key takeaways {#key-takeaways}

- Resources should model what clients act on, with one canonical home, opaque stable IDs and explicit state transitions.
- Conditional requests with ETags turn silent lost updates into visible, recoverable conflicts.
- Most changes should be compatible: add optional things, never remove or retype in place, and write clients as tolerant readers.
- A breaking change is a project, not a commit: expand, migrate with measurement, deprecate with headers and notice, then contract.
- Errors are contract: correct status classes, stable machine codes, field-level details and trace IDs make failures actionable.
- Schemas only protect you if tooling enforces them in CI and validation layers enforce them at runtime.
- Bulk operations must say exactly which items failed and be safe to resend, which means per-item results and per-item idempotency.
