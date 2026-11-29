---
summary: The API layer is the boundary between your UI components and the network. You will learn how to design it so screens call typed domain operations, errors arrive in one predictable shape, retries cannot duplicate side effects, and list endpoints page correctly, and how BFFs and the REST/GraphQL/RPC choice fit in.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what responsibilities belong in a frontend API layer and why components should not own them
  - Design a typed client that normalises transport, HTTP and validation failures into one error shape
  - Use idempotency keys so a retried command cannot create a duplicate side effect
  - Compare offset, cursor and Relay-style list contracts and choose one for a given screen
  - Decide when a Backend-for-Frontend (BFF) or GraphQL earns its cost over plain REST
---

## Introduction

Picture a product page in a single-page application (SPA). The first version calls `fetch('/api/products/' + id)` inside a component, reads `res.json()`, and renders `data.price`. Then the checkout page needs the same product, so someone copies the call. Then a third page needs an auth header, a fourth needs to retry on timeouts, a fifth parses prices differently, and a sixth shows "Something went wrong" for a 404 that should say "This product was removed". A year later, changing the URL of one endpoint means editing thirty components, and nobody can say how the app behaves when the network drops halfway through a payment.

The **API layer** is the fix: a deliberate boundary in the frontend code that turns network protocol (URLs, headers, status codes, JSON) into **domain operations** that screens call, such as `catalog.getProduct(id)` or `orders.create(cart)`. Components describe *what* they need; the API layer owns *how* it is fetched, validated, retried, cached and reported when it fails.

This matters in frontend system design interviews and in real codebases for the same reason: most user-visible unreliability (stale screens, duplicate orders, unhelpful errors, broken pagination) comes from the seam between UI and network. This lesson covers the core design, then four decisions every API layer must make: whether to put a **BFF** in front of your services, whether to speak **REST, GraphQL or RPC**, how **list endpoints page**, and how **errors and retries** are shaped.

## Before you start

- **Fetch and HTTP** — requests, responses, status codes, `res.ok`. See [[b3-fetch]] and [[b3-http-status-codes]].
- **Cancellation** — `AbortController` and why a stale request must not win. See [[b3-abort-controller]] and [[b3-race-conditions-fetch]].
- **Server-state caching** — what a query cache such as TanStack Query does. See [[b4-tanstack-query]] and [[b6-state-architecture]].
- **Promises and async/await** — see [[b1-promises]].

## The intuition

Think of the API layer as an **anti-corruption layer**, a term from domain-driven design for a translator that keeps a foreign model from leaking into yours. The backend speaks its own language: snake_case fields, prices in cents, status codes, pagination tokens. Your screens should speak the product's language: a `Product` with a `price` in a `Money` type, a `NotFound` error, a `nextPage()` function. The translator sits in one place, so when the backend changes its dialect you edit one adapter instead of every screen.

The analogy stops working in one respect: a translator only converts words, while the API layer also makes *policy* decisions — how long to wait, when to retry, which cache entry to invalidate. Those are decisions about behaviour under failure, and they are the reason the layer deserves design rather than being a thin wrapper.

## What the API layer owns

A useful way to define the boundary is to list what components should never do themselves:

| Responsibility | Why it belongs in the layer |
|---|---|
| URL and query construction | One place to change when endpoints move or version |
| Credentials (cookies, `Authorization` header) | Auth must be consistent and never logged; see [[b6-authentication]] |
| Response validation and mapping | A malformed payload should fail at the boundary, not three components deep |
| Error normalisation | Screens branch on one error type, not on raw status codes |
| Retries, timeouts, cancellation | Retry rules depend on whether an operation is safe to repeat |
| Cache keys and invalidation | Two screens must agree on what "the product" key is |
| Tracing (request IDs) | Lets support correlate a user report with a server log |

A typical layered structure is: **transport** (a small wrapper around `fetch` that adds credentials, timeouts, trace headers and turns failures into one error type) → **resource adapters** (`catalog`, `orders`, each exposing typed functions and validating responses) → **query hooks** (a cache library binding adapters to components with keys and invalidation rules) → **components**. Components import hooks or adapters, never the transport.

Validation deserves a word. TypeScript types vanish at runtime, so `const p = (await res.json()) as Product` is a promise you make to the compiler, not a check. If a deploy renames `price` to `amount`, the cast still compiles and the UI renders `undefined`. Parsing the response with a schema (for example with `zod`) at the adapter turns that silent corruption into a clear, reportable error at the exact boundary where client and server disagree. This is called handling **deploy skew**: during a rollout, old clients talk to new servers and vice versa, so the client must tolerate added fields and fail loudly on missing required ones.

The layer also enforces **request identity**: when route inputs change (the user clicks from product 1 to product 2), the old request is cancelled with `AbortController` or its response is ignored because it no longer matches the current key. Query caches do this for you by keying each request; hand-written code must do it deliberately, or a slow response for product 1 can overwrite product 2 on screen.

## Worked example: a typed client with normalised errors and safe retries

The program below builds a tiny API layer over a fake server so it runs anywhere. The fake server simulates the nastiest real case: the first `POST /orders` *succeeds on the server* but the connection drops before the response reaches the browser.

```js title="api-layer.js"
// A fake server so the example runs without a network.
const orders = new Map();
let calls = 0;
async function fakeFetch(url, init = {}) {
  calls++;
  const key = init.headers?.['Idempotency-Key'];
  if (url === '/orders' && init.method === 'POST') {
    if (orders.has(key)) return { ok: true, status: 201, json: async () => orders.get(key) };
    const order = { id: `ord_${orders.size + 1}`, total: JSON.parse(init.body).total };
    orders.set(key, order);
    // The first attempt "succeeds" on the server but the response is lost.
    if (calls === 1) throw new TypeError('network connection lost');
    return { ok: true, status: 201, json: async () => order };
  }
  return {
    ok: false, status: 404,
    json: async () => ({ type: 'not-found', title: 'Order not found', requestId: 'req_9' }),
  };
}

class ApiError extends Error {
  constructor(kind, message, { status, requestId, retryable }) {
    super(message);
    Object.assign(this, { kind, status, requestId, retryable });
  }
}

async function request(url, init, { retries = 0 } = {}) {
  for (let attempt = 0; ; attempt++) {
    try {
      const res = await fakeFetch(url, init);
      if (res.ok) return await res.json();
      const body = await res.json();
      throw new ApiError(body.type, body.title, {
        status: res.status, requestId: body.requestId, retryable: res.status >= 500,
      });
    } catch (err) {
      const e = err instanceof ApiError ? err
        : new ApiError('network', err.message, { retryable: true });
      if (!e.retryable || attempt >= retries) throw e;
      console.log(`attempt ${attempt + 1} failed (${e.kind}), retrying`);
    }
  }
}

const api = {
  createOrder: (total, key = crypto.randomUUID()) =>
    request('/orders', {
      method: 'POST', body: JSON.stringify({ total }),
      headers: { 'Idempotency-Key': key },
    }, { retries: 2 }),
  getOrder: (id) => request(`/orders/${id}`, { method: 'GET' }),
};

const order = await api.createOrder(42);
console.log('created', order, 'orders stored:', orders.size);
try { await api.getOrder('ord_7'); }
catch (e) { console.log(e.kind, e.status, e.requestId, e.retryable); }
```

```output
attempt 1 failed (network), retrying
created { id: 'ord_1', total: 42 } orders stored: 1
not-found 404 req_9 false
```

Walk through it. `request` is the transport. Whatever goes wrong — `fetch` rejecting with a `TypeError` (how real `fetch` reports network failures) or the server answering with a non-2xx status — the caller receives one `ApiError` with a `kind`, `status`, `requestId` and `retryable` flag. Screens can now write `if (e.kind === 'not-found')` instead of parsing status codes.

The order is created **once** even though the request was sent twice. That is the job of the `Idempotency-Key` header: the key is generated *once per user intent* (when `createOrder` is called), reused on every retry, and the server returns the stored result when it sees a key again. Remove the header logic from the fake server and the output would show two stored orders — the classic double charge. The 404 is not retried because `retryable` is false for 4xx: repeating a request the server has already rejected cannot help. Error envelopes and idempotency are developed fully in [[b6-error-envelopes]].

## BFF & Aggregation {#b6-bff}

A **Backend-for-Frontend (BFF)** is a small server-side service owned by a frontend team and shaped for one client (the web app, or the iOS app). The browser talks only to its BFF; the BFF talks to the underlying microservices. The pattern was named by engineers at SoundCloud and popularised by Sam Newman around 2015, when one general-purpose API was being stretched to serve very different clients.

The problem it solves is easiest to see on a product page that needs data from four services: catalog, pricing, inventory and reviews. Called from the browser, that is four requests over a mobile network with perhaps 150 ms of round-trip latency each. If they can run in parallel the page waits for the slowest; if one depends on another (pricing needs the catalog's SKU), you get a **waterfall** where latencies add up. Each response also carries fields the page never uses, and the browser needs credentials and CORS permission for four origins.

A BFF moves that work to the server side of the network, where services are a few milliseconds apart:

```mermaid title="Browser calls one BFF endpoint; the BFF fans out"
sequenceDiagram
  participant B as Browser
  participant F as Web BFF
  participant C as Catalog
  participant P as Pricing
  participant R as Reviews
  B->>F: GET /bff/product-page/42
  par fan out
    F->>C: GET /products/42
    F->>R: GET /reviews?product=42
  end
  F->>P: GET /prices?sku=SKU-42
  F-->>B: one response shaped for the page
```

**Aggregation** is the core job: one browser request, one response containing exactly the fields the screen needs, assembled from several services. Around it a BFF typically takes on three more jobs. It **holds credentials** server-side: the browser keeps an `HttpOnly` session cookie, and the BFF swaps it for service tokens, so access tokens never reach JavaScript (see [[c9-bff-cookie-session]]). It **translates** backend shapes into client shapes, so a backend rename is absorbed in one place. And it handles **partial failure** deliberately: if reviews time out, the BFF can return the product with `reviews: null` and a flag, so the page renders with a "Reviews unavailable" panel instead of failing completely.

The costs are real. A BFF is another deployable service, with on-call, scaling and latency of its own. It adds one network hop for requests that did not need aggregation. And it tempts teams to put business logic in it — discount rules, permission checks — which then diverges between the web BFF and the mobile BFF. The rule that keeps BFFs healthy is: **BFFs compose and shape; domain services decide.** Authorization in particular must stay in the domain services, because the BFF is one of several callers.

When is a BFF worth it? It pays off when pages routinely need data from several services, when clients differ substantially (a smartwatch and a desktop dashboard want very different payloads), or when you want cookie sessions without exposing tokens to the browser. It is overkill for a single backend that already returns page-shaped data. Modern frameworks blur the line: Next.js route handlers and React Server Components (see [[b4-rsc-data-fetching]]) let the same team write server-side aggregation inside the frontend repository, which is a BFF in everything but name. GraphQL, covered next, is another way to get aggregation without a hand-written endpoint per page.

## REST vs GraphQL vs RPC at the Client {#b6-rest-gql-choice}

The protocol between the browser and its API decides how the API layer is built: how requests are shaped, how caching works and how errors arrive. Three styles dominate.

**REST** models the API as resources addressed by URLs and manipulated with HTTP methods: `GET /products/42`, `PATCH /products/42`. Its great strength at the client is that it *is* HTTP, so everything HTTP offers works without effort. `GET` responses can be cached by the browser and CDNs with `Cache-Control` and `ETag` (see [[b3-http-caching]]); status codes carry meaning that proxies, monitoring and retry logic understand; and `GET`, `PUT` and `DELETE` are defined as idempotent by the HTTP specification, which tells clients what is safe to retry. Its weakness is fit: a resource's fixed shape is too much for a list view (**over-fetching**) and too little for a detail page that also needs the author and comments (**under-fetching**, leading to several requests).

**GraphQL** exposes one endpoint and a typed schema; the client sends a query naming exactly the fields it needs, nested across relationships:

```graphql title="ProductPage.graphql"
query ProductPage($id: ID!) {
  product(id: $id) {
    name
    price { amount currency }
    reviews(first: 3) { edges { node { rating text } } }
  }
}
```

One round trip returns exactly this shape, which removes over- and under-fetching and gives aggregation for free. The schema enables code generation, so the API layer gets accurate TypeScript types per query. The costs are mostly at the HTTP level. Queries are usually `POST`ed to `/graphql`, so HTTP caches cannot help without extra work (persisted queries sent by `GET` restore it). Caching moves into the client: libraries such as Apollo and Relay keep a **normalised cache** keyed by type and id, which is powerful but complex. Errors are unusual: a GraphQL server commonly returns HTTP `200` with an `errors` array alongside partial `data`, so a client that only checks `res.ok` will treat failures as success. And the server must defend against expensive nested queries with depth and cost limits. See [[d6-graphql]] and [[c4-graphql-over-http]].

**RPC** (Remote Procedure Call) models the API as functions: `getProduct({ id })`, `createOrder({ cart })`. gRPC uses Protocol Buffers over HTTP/2; browsers cannot speak native gRPC framing, so web clients use gRPC-Web or Connect through a proxy (see [[c4-grpc]]). In TypeScript monorepos, tRPC shares the server's function types directly with the client, giving end-to-end type safety without a schema file. RPC maps neatly onto commands that are not resource-shaped ("archive all read messages"), but it gives up HTTP semantics: most calls are `POST`, so caching and retry-safety must be declared per procedure rather than inferred from the method.

| Concern | REST | GraphQL | RPC (gRPC-Web, tRPC) |
|---|---|---|---|
| Payload fit per screen | Fixed per resource | Exact, client-chosen | Fixed per procedure |
| Requests per screen | Often several | Usually one | Often several |
| HTTP/CDN caching | Native | Needs persisted `GET` queries | Rarely |
| Client cache | Per URL/key | Normalised by type and id | Per procedure key |
| Error signal | Status codes | `errors` array, often with `200` | Status codes or RPC codes |
| Types for the client | OpenAPI codegen | Schema codegen | Shared types or `.proto` |
| Best fit | Public APIs, cacheable reads | Many screens over a rich graph | Internal APIs, one team owning both ends |

The choice is less about fashion than about who owns both ends and how varied the screens are. A public or CDN-heavy API favours REST. A product with many screens over richly connected data and several client teams favours GraphQL. A full-stack TypeScript team owning server and client favours tRPC. Whatever you pick, the API layer should hide it: if components call `catalog.getProduct(id)`, switching transport later is an adapter change, not a rewrite.

## List Contracts: Offset, Cursor, Relay {#b6-pagination-contracts}

A **list contract** is the agreement between client and server about how a long, ordered collection is delivered in pieces: which parameters the client sends, what the server returns alongside the items, and what guarantees hold when the data changes between requests. Getting it wrong produces duplicate rows, missing rows and pages that time out. This section is about the API contract; the UI side (page numbers, infinite scroll, virtualization) is covered in [[b6-pagination]].

**Offset pagination** sends a position: `GET /users?offset=40&limit=20` (or `page=3&pageSize=20`). The server runs something like `ORDER BY created_at DESC LIMIT 20 OFFSET 40`. It is simple, it lets users jump to page 37, and it pairs naturally with a total count for "Page 3 of 12". Two problems appear at scale. The database still walks and discards the skipped rows, so deep pages get slower roughly in proportion to the offset. And positions shift under concurrent writes: if a new user is inserted at the top while you read page 1, the last row of page 1 slides to the top of page 2 and you see it twice; a deletion makes you skip a row instead.

**Cursor pagination** sends a bookmark instead of a position: `GET /users?after=eyJpZCI6OH0&limit=20`. The **cursor** is an opaque string the server produced, encoding the sort key of the last item returned. The server translates it into a seek condition — "rows that sort after this one" — which an index can jump to directly, so every page costs the same. Inserts above the bookmark do not shift it, so there are no duplicates. The price is that you cannot jump to an arbitrary page and totals are usually omitted or approximate.

Two details make cursors correct. First, the sort must be **total**: if two rows share the same `createdAt`, "after 200" is ambiguous and rows can be skipped. Add a unique tie-breaker, typically the id, and compare the pair. Second, the cursor must be **opaque**: encode it (base64url of JSON is common) and tell clients not to parse it, so the server can change its contents later.

```js title="cursor-contract.js"
const encode = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
const decode = (s) => JSON.parse(Buffer.from(s, 'base64url').toString());

// Rows sorted by createdAt DESC, id DESC: the id breaks ties between equal timestamps.
const rows = [
  { id: 9, createdAt: 300 }, { id: 8, createdAt: 200 }, { id: 7, createdAt: 200 },
  { id: 5, createdAt: 200 }, { id: 4, createdAt: 100 }, { id: 2, createdAt: 50 },
];
function page(after, limit) {
  const start = after
    ? rows.filter((r) => r.createdAt < after.createdAt
        || (r.createdAt === after.createdAt && r.id < after.id))
    : rows;
  const items = start.slice(0, limit);
  const last = items.at(-1);
  const hasNextPage = start.length > limit;
  return { items: items.map((r) => r.id),
    pageInfo: { hasNextPage, endCursor: last ? encode(last) : null } };
}
let p = page(null, 2);
console.log(p);
p = page(decode(p.pageInfo.endCursor), 2);
console.log(p.items, decode(p.pageInfo.endCursor));
```

```output
{
  items: [ 9, 8 ],
  pageInfo: { hasNextPage: true, endCursor: 'eyJpZCI6OCwiY3JlYXRlZEF0IjoyMDB9' }
}
[ 7, 5 ] { id: 5, createdAt: 200 }
```

Rows 8, 7 and 5 share `createdAt: 200`, and the page boundary falls between them. Comparing only timestamps (`createdAt < 200`) would skip rows 7 and 5 entirely; comparing the `(createdAt, id)` pair continues exactly where the previous page stopped. In SQL this is `WHERE (created_at, id) < ($1, $2) ORDER BY created_at DESC, id DESC LIMIT 20`, served by an index on `(created_at, id)`. (Here the decode happens client-side only to show what is inside; a real client never decodes.)

The **Relay connection** specification is a standardised cursor contract that came from Facebook's Relay GraphQL client and is widely used even outside Relay. A list field takes `first`/`after` (forward) or `last`/`before` (backward) and returns a connection: `edges`, each with a `node` (the item) and its own `cursor`, plus `pageInfo { hasNextPage, hasPreviousPage, startCursor, endCursor }`. Per-edge cursors let a client resume from any item, not only the last. Its value is that every list in the schema behaves the same way, so generic client code — "load more", cache merging — works everywhere.

Whatever style you choose, a complete list contract also states: the **sort order** and its tie-breaker; how **filters** interact with cursors (a cursor is valid only for the filter set that produced it — changing filters must restart from the first page); what `total` means if present (exact, estimated, or capped such as "10,000+"); the maximum `limit`; and what happens when a cursor expires or points at a deleted row. Cursor style suits feeds and large or fast-changing tables; offset suits small, stable, admin-style tables where page jumping matters. See [[d6-offset-vs-cursor]] for the backend view.

## Error Envelopes & Idempotency {#b6-error-envelopes}

An **error envelope** is the consistent shape every failed response takes, so the client can parse any error the same way. **Idempotency** is the property that performing an operation twice has the same effect as performing it once. They belong together because the client's main decision after a failure — show a message, fix input, or retry — depends on both: the envelope says what went wrong, and idempotency says whether trying again is safe.

### The envelope

Without a standard, every endpoint invents its own: `{ error: "bad" }`, `{ message, code }`, a plain-text 500 from a proxy. The API layer then needs special cases everywhere. The standard to reach for is **Problem Details for HTTP APIs**, RFC 9457 (which replaced RFC 7807 in 2023). It defines a JSON body with media type `application/problem+json`:

```json title="422 response body"
{
  "type": "https://api.example.com/problems/validation",
  "title": "Your request has invalid fields",
  "status": 422,
  "detail": "2 fields failed validation",
  "instance": "/orders",
  "requestId": "req_7f3a",
  "errors": [
    { "field": "email", "code": "invalid_format", "message": "Enter a valid email" },
    { "field": "quantity", "code": "too_large", "message": "Maximum is 10" }
  ]
}
```

`type` is a stable identifier the client branches on; `title` is human-readable; `status` repeats the HTTP status. RFC 9457 explicitly allows extension members, so `requestId` and a field-level `errors` array are legitimate additions. Codes must be machine-readable and stable — never make the UI parse `message` text, which changes with copy edits and localisation.

The API layer maps every failure into one client error type with a small set of **kinds** that screens can act on:

| Kind | Typical source | What the UI does |
|---|---|---|
| `validation` | 400/422 with field errors | Show errors next to fields; no retry |
| `unauthenticated` | 401 | Refresh session or send to sign-in ([[b6-auth-refresh]]) |
| `forbidden` | 403 | Explain lack of access; no retry |
| `not-found` | 404 | "This item was removed" state |
| `conflict` | 409, 412 | Reload and show the newer version |
| `rate-limited` | 429 | Wait for `Retry-After`, then retry |
| `server` | 5xx | Retry if safe; otherwise "try again" with request ID |
| `network` | `fetch` rejected, timeout | Retry if safe; offline banner |

Two non-HTTP sources need mapping too: a `fetch` rejection (network failure, CORS block, abort — distinguish aborts, which are not errors to show), and a response that parsed but failed schema validation (a contract mismatch, to be reported with the release version). Keep the `requestId` on every error and show it in the UI's "contact support" path; it is what connects a user's screenshot to a server log.

### Idempotency and safe retries

Networks fail in an ambiguous way. If a request times out, the client cannot know whether the server never received it, processed it and crashed, or processed it and the response was lost. For a read this does not matter — repeat it. For a command like "charge card" it decides whether the customer pays once or twice.

HTTP defines `GET`, `HEAD`, `PUT`, `DELETE` and `OPTIONS` as idempotent: `PUT /cart/items/7 {qty: 2}` sets quantity to 2 however often it runs. `POST` and `PATCH` are not guaranteed to be idempotent: `POST /orders` creates a new order each time. A client retry policy therefore starts with: retry idempotent methods on network errors, 5xx, 408 and 429 (respecting `Retry-After`); never auto-retry 4xx validation or permission errors; and never auto-retry a non-idempotent command unless it carries an idempotency key.

An **idempotency key** makes a non-idempotent command safe to repeat. The client generates a unique value — `crypto.randomUUID()` — **once per user intent**, sends it in an `Idempotency-Key` header, and reuses the same value on every retry of that intent. The server stores the key with the result of the first execution; a repeat with the same key returns the stored result instead of acting again. Stripe popularised this, and an IETF draft standardises the header. The worked example earlier shows it working: two sends, one order.

The details that trip people up all concern the key's lifetime. Generate it when the user *starts* the action (opening the payment step or first clicking Pay), not inside the retry loop, or every retry gets a fresh key and protection is lost. Keep it across a page reload if the action may still be in flight — store it with the draft order in `sessionStorage`. A genuinely new intent (the user changes the cart and pays again) needs a new key. On the server, keys expire after a window (often 24 hours), and reusing a key with a *different* body should be rejected (typically 422 or 409), since it signals a client bug.

Retries themselves need discipline: cap attempts (two or three), back off exponentially with **jitter** (random spread so thousands of clients do not retry at the same instant after an outage), and stop when the user navigates away. Disable the submit button while a command is pending; this prevents the most common duplicate — the double click — before idempotency is even needed. Finally, after an ambiguous outcome that exhausted retries, do not guess: re-fetch the authoritative state ("Did order X get created?") before showing success or failure. See [[c12-idempotency-keys]] for the server side.

## In real systems

Large SPAs usually generate their API layer. An OpenAPI or GraphQL schema produces typed request functions, so the hand-written part is the transport (credentials, tracing, error mapping) and the query hooks. TanStack Query, SWR, Apollo and RTK Query provide caching, deduplication of identical in-flight requests, cancellation on unmount and retry policies; teams configure them centrally, for example `retry: (count, err) => err.retryable && count < 2`. Requests carry a W3C `traceparent` header so a browser action can be followed through the BFF into services, and errors are reported to an error-tracking tool with route, release and request ID but never tokens or form values. Many companies run a web BFF in Node or as framework server code, holding the session cookie and fanning out to internal gRPC services.

## Trade-offs and alternatives

An API layer adds files and vocabulary. For a one-screen prototype, a component calling `fetch` is clearer and that is fine. The layer earns its cost once several routes share data, several people contribute, or failure behaviour matters (payments, forms users cannot afford to lose). A shared platform layer can also become a bottleneck if every feature change needs the platform team; keep feature-specific adapters in feature folders and only the transport central. Frameworks increasingly supply parts of the layer (Next.js server functions, Remix loaders); use their conventions when they already provide the boundary rather than wrapping them in another one.

## Common mistakes

- **Trusting the cast.** `as Product` validates nothing. Parse responses at the adapter so contract drift fails loudly in one place.
- **Checking only `res.ok`.** `fetch` resolves for 4xx/5xx, rejects for network failure, and GraphQL failures often arrive as `200`. The transport must handle all three.
- **Retrying everything.** A blanket retry on `POST` creates duplicates. Retry by method and error kind, and use idempotency keys for commands.
- **Generating the idempotency key per attempt.** It must be per intent, created before the first send.
- **Parsing error messages.** Branch on stable `type` or `code` values, not on English text.
- **Changing filters but keeping the cursor.** Cursors belong to one query; reset to the first page when filters or sort change.
- **Business rules in the BFF.** They fork between clients; keep decisions in domain services.

## Interview perspective

A common prompt is "Design the data layer for a large SPA" or "How would you avoid duplicate orders when the network is flaky?". Strong answers start at the browser boundary: name what the client owns (request identity, cache keys, error mapping, retry policy) and what the server guarantees (idempotency, stable error types, a total sort order). Then describe a degraded mode: slow network keeps the previous data and shows progress; an ambiguous payment outcome re-fetches before claiming anything.

Typical follow-ups: *How does a partial deploy fail safely?* — tolerate unknown fields, validate required ones, report schema mismatches with release IDs. *REST or GraphQL here?* — reason from screens, caching needs and team ownership, not preference. *Offset or cursor for this table?* — ask whether users jump to pages and whether rows are inserted while they browse. A trap is claiming retries are always safe; another is putting authorization only in the UI or the BFF.

## Practice

1. Extend the worked example so `request` honours a `Retry-After` header on 429 and adds jittered exponential backoff (base 200 ms, factor 2, maximum 3 attempts).
2. Write a `zod` schema for the `Product` response and make the adapter throw an `ApiError` of kind `contract` when parsing fails. What should the UI show?
3. Design a BFF endpoint for an order-history page that needs orders, shipment status and product thumbnails from three services. What does it return when the shipment service is down?
4. Change the cursor example to sort by `price ASC, id ASC`. Which comparison changes?

```quiz
Q: A checkout page retries `POST /payments` after a timeout. Which design prevents a double charge?
- [ ] Retry only once instead of three times
- [x] Generate one idempotency key when the user clicks Pay and send it on every retry
- [ ] Generate a fresh idempotency key for each retry so the server can tell attempts apart
- [ ] Switch the request to `PUT` without changing the server
> The server deduplicates by key, so every attempt of one intent must carry the same key. Fresh
> keys per retry look like new payments. Fewer retries reduce but do not remove the risk, and
> changing the method name does not change what the server does.
```

```quiz
Q: Why do cursor pages need a unique tie-breaker such as `id` in the sort?
- [ ] Cursors cannot encode timestamps
- [ ] It makes the cursor string shorter
- [x] Without it, rows sharing the sort value can be skipped or repeated at a page boundary
- [ ] Databases cannot index a single timestamp column
> "After createdAt 200" is ambiguous when several rows have createdAt 200. Comparing the pair
> `(createdAt, id)` gives every row a unique position, so the next page starts exactly after the
> last row returned.
```

```quiz
Q: What is the main reason a team adds a web BFF?
- [ ] To move authorization checks out of the domain services
- [x] To aggregate several service calls into one page-shaped response and keep tokens server-side
- [ ] To replace the browser's HTTP cache
- [ ] To avoid writing any API layer in the frontend
> A BFF fans out over a fast internal network and returns what the screen needs, and it can hold
> service tokens behind an HttpOnly session cookie. Authorization must stay in domain services,
> and the frontend still needs its own typed client to talk to the BFF.
```

## Quick revision {#quick-revision}

- API layer = boundary turning protocol into typed domain operations; owns URLs, credentials, validation, error mapping, retries, cancellation, cache keys, tracing.
- Validate responses at runtime (schema); TypeScript casts check nothing. Tolerate unknown fields during deploy skew.
- BFF: per-client server that aggregates services, shapes payloads, holds tokens behind HttpOnly cookies, degrades partial failures. Compose, don't decide.
- REST: HTTP caching and semantics, over/under-fetching. GraphQL: exact shapes, one request, normalised client cache, `200` with `errors`. RPC: function-shaped, type-sharing, few HTTP semantics.
- Offset: simple, page jumps, slow deep pages, drifts on inserts. Cursor: opaque bookmark, seek query, stable, no jumps. Relay: `edges`/`node`/`cursor` + `pageInfo`.
- Cursor sort must be total (tie-breaker id); cursor valid only for its filter set.
- Errors: RFC 9457 Problem Details (`type`, `title`, `status`, `detail`, extensions like `requestId`, field errors); map to a small set of kinds.
- Retry idempotent methods on network/5xx/429 with capped, jittered backoff; never 4xx; `POST` only with an idempotency key generated once per intent.

## Key takeaways {#key-takeaways}

- Components should ask for domain operations; the API layer owns everything about the network.
- One normalised error type, keyed by stable kinds, is what lets every screen recover sensibly.
- Retrying is safe only when the operation is idempotent or carries an idempotency key reused across attempts.
- Cursor pagination with a total sort order is the correct default for feeds and changing data; offset fits small, stable tables.
- BFFs and GraphQL both solve aggregation; choose based on how many services and how varied the screens are.
- Hide the protocol choice behind adapters so it can change without touching components.
