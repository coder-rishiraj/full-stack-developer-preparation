---
summary: An API is a contract between teams and programs, and the protocol you pick shapes what that contract can promise. This lesson teaches what goes into an API contract, how REST, gRPC and GraphQL each model operations, data and errors, how to choose between them with numbers, and when an operation should answer immediately or accept the work and finish it later.
difficulty: intermediate
minutes: 95
objectives:
  - Explain what an API contract specifies beyond URLs and payloads, including semantics, errors, limits and compatibility promises
  - Design REST endpoints that use HTTP methods, status codes and caching correctly, and explain which methods are safe and idempotent
  - Describe how gRPC and Protocol Buffers encode calls and data, and how GraphQL resolves a query, including the N+1 problem and its fix
  - Choose between REST, gRPC and GraphQL for a given client, network and team, and justify the choice with latency and bandwidth estimates
  - Decide when an operation should be synchronous or asynchronous, and design the 202 Accepted, polling and callback flows that asynchronous APIs need
---

## Introduction

Every system you design talks to something else: a phone app talks to a backend, a checkout service talks to a payment provider, an order service asks an inventory service how many items are left. The part of a system that other programs are allowed to call is its **Application Programming Interface (API)**. Inside one program, a function call is cheap, instant and cannot be half-delivered. Across a network, a call is slow, can fail in the middle, can arrive twice, and is made by code written by other people who upgrade on their own schedule.

That last point is why API design is a system design topic rather than a matter of taste. Once a mobile app version is installed on ten million phones, the server cannot change what that app sends or expects; some of those phones will run the old version for years. Once a partner's billing system integrates with your API, changing a field name can stop their invoices. An API is a **contract**: a promise about what callers may send, what they will get back, what errors mean, and how all of that will change over time.

This lesson covers the foundations of that contract. It starts with what a contract contains, then teaches the three styles you will meet in nearly every design discussion: **REST**, which models the system as resources manipulated with HTTP's own methods; **gRPC**, which models it as typed remote procedure calls over HTTP/2 with a compact binary encoding; and **GraphQL**, which lets the client describe the exact shape of the data it wants. It then compares them with numbers, and finishes with a decision that cuts across all three: whether an operation should answer now (**synchronous**) or accept the work and report back later (**asynchronous**).

## Before you start

- **HTTP basics**: requests and responses, methods, headers and status codes. See [[c4-http]], [[c4-http-methods]] and [[c4-status-codes]]; this lesson uses them as building blocks for API design rather than re-teaching the protocol.
- **Latency numbers**: an in-region round trip is around a millisecond, a mobile network round trip often 50 to 300 ms. See [[d4-performance-fundamentals]].
- **Idempotency**: an operation is idempotent if doing it twice has the same effect as doing it once. See [[d4-idempotency]]; it matters here because networks make clients retry.
- **Queues** (for the asynchronous section): a durable buffer between a producer and a worker. See [[d5-queues]].

## The intuition: three ways to order dinner

Picture three restaurants.

The first has a **printed menu of dishes** and a waiter who understands a small set of standard requests: "bring me item 12", "add item 7 to my table's order", "take item 7 off". Every restaurant in the city uses the same request words, so a new customer knows how to order without training, and a food critic standing at the door can tell which requests only look at the menu (safe to repeat) and which change the order. That is **REST**: a fixed set of verbs applied to named things, understood by everyone along the way, including caches and proxies that sit between client and server.

The second is a **kitchen intercom used by staff**. A line cook presses a button labelled `FirePizza` and speaks a short, coded message in a format both sides agreed on in advance; the kitchen replies in the same code. It is fast and precise, but a customer walking in from the street could not use it, and nobody outside the kitchen can make sense of what goes over the wire. That is **gRPC**: named procedures with typed, compact messages, ideal between teams that share the code book.

The third lets you **write your own plate**: "a little of the soup, the chicken without sauce, and the dessert of whoever cooked the chicken". The kitchen works out how to assemble it from its stations and sends back exactly that plate. That is **GraphQL**: the client specifies the shape of the answer, and the server resolves it field by field.

And independent of the restaurant, some orders are served while you wait at the counter (**synchronous**), while a wedding cake is ordered today, confirmed with a receipt number, and collected next week (**asynchronous**).

The analogy hides one thing: in a restaurant, the customer can see whether the order arrived. Over a network a client often cannot tell whether a request was lost on the way, processed and then its answer lost, or is still running. Much of good API design is about giving clients a safe way to act when they do not know.

## What an API contract contains

Beginners often think an API is a list of URLs and JSON shapes. A contract that someone can build against with confidence says much more. The table lists what it should pin down; the rest of this lesson and the next ([[d6-resource-modelling]]) teach each part.

| Part of the contract | What it answers | Example |
|---|---|---|
| **Operations** | What can a caller do? | Create an order, list orders, cancel an order |
| **Data shapes** | What does each request and response look like, with types and which fields are required? | `amountCents` is an integer between 1 and 10⁹ |
| **Semantics** | What does an operation *mean*, including side effects and ordering? | Cancelling an already-cancelled order succeeds and changes nothing |
| **Errors** | How is each failure reported, and which ones may be retried? | `409 SKU_EXISTS` is permanent; `503` with `Retry-After: 2` is temporary |
| **Retry and idempotency rules** | What happens if the same request arrives twice? | `POST /payments` with the same `Idempotency-Key` returns the first result |
| **Limits** | How big, how fast, how long? | At most 100 items per page, 50 requests per second per key, 30-second timeout |
| **Security** | Who may call it and see what? | Bearer token with the `orders:write` scope; callers see only their own tenant |
| **Compatibility promises** | How will it change, and how much notice will callers get? | Fields are only added within v1; removals happen in v2 with 12 months' notice |

The parts written down in machine-readable form, such as an **OpenAPI** document for HTTP APIs ([[c4-openapi]]), a `.proto` file for gRPC, or a GraphQL schema, are the start of a contract. Semantics, retry rules and compatibility promises usually live in prose and tests, and they are the parts that break integrations when nobody writes them down.

A useful habit in design interviews is to write each operation as a signature before choosing a protocol: `createOrder(customerId, items[], idempotencyKey) -> Order`, `listOrders(customerId, status?, cursor?, limit<=100) -> Page<Order>`. The protocol is a way to carry those signatures over a network; the signatures and their rules are the design.

```mermaid title="The same operation through three protocol styles"
flowchart LR
    Op["createOrder(customer, items, key)"] --> R["REST: POST /v1/orders"]
    Op --> G["gRPC: OrderService.CreateOrder"]
    Op --> Q["GraphQL: mutation createOrder"]
    R --> S["Order service logic"]
    G --> S
    Q --> S
```

Notice that the business operation and the service logic are the same in all three paths; only the transport and encoding in the middle differ. That is why mature systems can expose more than one style over the same core.

## REST {#d6-rest}

**REST** (Representational State Transfer) is an architectural style for networked systems, described by Roy Fielding in his 2000 doctoral dissertation, that models a system as a set of **resources**, each identified by a URL, and manipulates them by transferring **representations** of their state (usually JSON) using a small, uniform set of operations, which on the web are HTTP's methods. In practice, "a REST API" means an HTTP API where URLs name things (`/orders/42`), methods say what to do with them (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`), and status codes say how it went.

The point of REST is not tidy URLs. It is that by using HTTP's own vocabulary *with its defined meaning*, everything between client and server understands the traffic: browsers, caches, content delivery networks, proxies, API gateways, monitoring tools and retry libraries all know that a `GET` does not change anything, that a `304 Not Modified` means "use your cached copy", and that a `503` is temporary.

### The constraints, and what each buys

Fielding defined REST by constraints. Each one has a practical payoff you can name in a design discussion:

- **Client-server**: the user interface and the data storage evolve separately. A new mobile app does not require a new database.
- **Stateless requests**: each request carries everything needed to process it, including credentials (for example a bearer token). The server keeps no per-client conversation in memory between requests, so *any* server instance can handle *any* request, which is what lets you put ten identical instances behind a load balancer and add an eleventh during a spike. Application data still lives in databases; "stateless" is about conversation state, not about having no data.
- **Cacheable**: responses say whether and for how long they may be reused (`Cache-Control`, `ETag`). A cache that answers 90% of reads removes 90% of the load from the origin ([[c4-http-caching]]).
- **Uniform interface**: the same methods and status codes everywhere, and resources identified by URLs. Clients and middleboxes can be generic.
- **Layered system**: a client cannot tell whether it is talking to the origin, a cache, or a gateway, so you can insert those layers without changing clients.
- **Code on demand** (optional): servers may send executable code, such as JavaScript to a browser.

### Methods and their promises

The most important REST knowledge is the meaning HTTP (RFC 9110) gives each method, because those meanings are what retries and caches rely on. A method is **safe** if the client does not request any change on the server by sending it (reads). It is **idempotent** if sending the same request several times has the same intended effect on the server as sending it once.

| Method | Typical use | Safe | Idempotent | Cacheable by default |
|---|---|---|---|---|
| `GET` | Read a resource or a collection | Yes | Yes | Yes |
| `HEAD` | Like `GET` but headers only | Yes | Yes | Yes |
| `POST` | Create a resource in a collection, or run an action | No | No | Rarely, only with explicit freshness information |
| `PUT` | Create or fully replace the resource at a known URL | No | Yes | No |
| `PATCH` | Change part of a resource | No | Not guaranteed | No |
| `DELETE` | Remove a resource | No | Yes | No |

Two consequences follow. First, never put side effects behind `GET`: crawlers, link previewers and prefetching browsers follow `GET` links freely, and a "delete" link that is a `GET` will eventually be followed by a robot. Second, idempotency is a property of the *effect*, not of the response. A second `DELETE /orders/42` may return `404` instead of `204`, but the order is still deleted exactly once, so the method is idempotent.

`PUT` versus `PATCH` is a frequent interview question. `PUT /users/7` with a full body means "make the resource exactly this"; fields you leave out are cleared or reset. `PATCH /users/7` with `{"email": "new@example.com"}` changes only the email. `PATCH` is not idempotent in general because some patch formats describe operations: a JSON Patch (RFC 6902) operation that appends to an array adds a second element when repeated. A patch that only sets fields to values ("JSON Merge Patch", RFC 7396) is idempotent in practice.

### A request lifecycle, end to end

```mermaid title="Creating and then reading an order in a REST API"
sequenceDiagram
    participant C as Client
    participant A as Orders API
    participant D as Database
    C->>A: POST /v1/orders (Idempotency-Key: k-81)
    A->>D: insert order, remember key k-81
    D-->>A: order 991
    A-->>C: 201 Created, Location: /v1/orders/991
    C->>A: GET /v1/orders/991
    A-->>C: 200 OK, ETag: v1
    C->>A: GET /v1/orders/991 (If-None-Match: v1)
    A-->>C: 304 Not Modified, no body
```

Notice three details that separate a well-designed REST API from "JSON over HTTP". The creation answers `201 Created` with a `Location` header pointing at the new resource, so the client never has to guess its URL. The read returns an `ETag`, a version tag for this representation. The repeat read sends `If-None-Match` with that tag, and the server answers `304` with no body, saving the bandwidth of the whole representation. ETags also let a client say "update only if nobody changed it since I read version v1" (`If-Match`), which is how REST prevents lost updates; [[d6-resource-modelling]] works through that case.

### Status codes that matter

You do not need every code, but you need the families and a dozen specific ones. `2xx` means success: `200 OK`, `201 Created`, `202 Accepted` (taken for processing, not done yet), `204 No Content`. `3xx` means "look elsewhere": `301`/`308` moved permanently, `304 Not Modified`. `4xx` means the *client* must change something before retrying: `400` malformed, `401` not authenticated, `403` authenticated but not allowed, `404` not found, `409` conflicts with current state, `412` a precondition such as `If-Match` failed, `422` well-formed but semantically invalid, `429` too many requests. `5xx` means the *server* failed and the same request may work later: `500` unexpected error, `502` bad answer from an upstream, `503` temporarily unavailable, `504` upstream timed out. The 4xx versus 5xx split is what retry libraries key on, so a validation error returned as `500` makes every client retry a request that can never succeed. Error bodies and their codes are designed in [[d6-error-modelling]].

### Hypermedia and the Richardson maturity model

A common way to describe how "RESTful" an API is, is Leonard Richardson's **maturity model**. Level 0 sends everything to one URL with `POST` (old SOAP-style APIs). Level 1 introduces separate resources (`/orders/42`). Level 2 uses HTTP methods and status codes with their proper meaning. Level 3 adds **hypermedia**: responses contain links to related resources and available actions, for example `"links": {"cancel": "/v1/orders/991/cancel"}`, so clients follow links instead of building URLs. The idea is called **HATEOAS** (Hypermedia as the Engine of Application State).

Most public APIs sit at level 2 and add a few links, such as `next` for pagination. That is a reasonable engineering choice: full hypermedia helps generic clients, but most API clients are written against documentation anyway. In an interview, "level 2 with links for pagination and related resources" is a defensible answer; claiming that an API without hypermedia "is not REST" is accurate by Fielding's definition but rarely useful.

### Hands-on: why retries need idempotent operations

Mobile and server networks lose responses. A request can reach the server, be processed, and then the response can vanish. The client cannot distinguish that from a lost request, so robust clients retry. The simulation sends 1,000 payment creations over a network that loses 10% of responses and compares plain `POST`, `PUT` to a client-chosen URL, and `POST` with an `Idempotency-Key` header that the server uses to recognise repeats. The random generator is seeded, so every run prints the same numbers.

```js title="retry-duplicates.js"
// A client creates 1,000 payments over a network that loses 10% of responses (the request
// arrived and was processed; only the reply vanished). The client retries until it gets a reply.
function mulberry32(seed) {                       // small seeded PRNG: same numbers every run
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function simulate(style) {
  const rand = mulberry32(7);
  const store = new Map();                        // server-side rows
  const seenKeys = new Map();                     // idempotency key -> stored response
  let nextId = 1, sends = 0;
  const server = (req) => {
    if (style === 'POST') { store.set(nextId, req.body); return { status: 201, id: nextId++ }; }
    if (style === 'PUT') { const had = store.has(req.id); store.set(req.id, req.body);
      return { status: had ? 200 : 201, id: req.id }; }
    // POST + Idempotency-Key: replay the first response for a repeated key
    if (seenKeys.has(req.key)) return seenKeys.get(req.key);
    store.set(nextId, req.body);
    const res = { status: 201, id: nextId++ };
    seenKeys.set(req.key, res);
    return res;
  };
  for (let i = 0; i < 1000; i++) {
    const req = { id: `pay-${i}`, key: `key-${i}`, body: { amount: 100 + i } };
    for (;;) {
      sends++;
      server(req);
      if (rand() >= 0.10) break;                  // 90%: reply arrives, client stops
    }                                             // 10%: reply lost, client retries
  }
  return `${style.padEnd(16)} sent ${sends} requests, stored ${store.size} payments ` +
    `(${store.size - 1000} duplicates)`;
}
['POST', 'PUT', 'POST+key'].forEach(s => console.log(simulate(s)));
```

```output
POST             sent 1101 requests, stored 1101 payments (101 duplicates)
PUT              sent 1101 requests, stored 1000 payments (0 duplicates)
POST+key         sent 1101 requests, stored 1000 payments (0 duplicates)
```

Every style sent the same 1,101 requests, because the network behaved identically. Plain `POST` turned each lost response into an extra payment: 101 duplicate charges. `PUT /payments/pay-17` is idempotent by definition, so repeats overwrite the same resource. `POST` with an idempotency key gets the same safety while letting the server choose IDs and keeping `POST`'s "create in this collection" meaning. That is why payment APIs such as Stripe's accept an `Idempotency-Key` header, and why the key pattern has its own lesson, [[d6-idempotency]].

### Where REST is strong and where it strains

REST's strengths are reach and the web's infrastructure: every language has an HTTP client, every developer can try an endpoint with `curl`, and caching, compression, authentication and observability tools all work without special support. For public APIs and anything a browser calls directly, it is the default.

It strains in three places. **Chatty clients**: a screen that needs a user, their last five orders and each order's shipment status may need 1 + 1 + 5 requests, and on a 150 ms mobile round trip the dependent ones add up. **Over-fetching**: `GET /users/7` returns forty fields when the screen shows two. **Operations that are not CRUD**: "cancel", "refund", "approve" do not map to create, read, update or delete. The usual answer for the last one is a sub-resource action such as `POST /orders/42/cancel` or a state change through `PATCH`; [[d6-resource-modelling]] discusses when each fits.

```quiz
Q: A client sends `DELETE /v1/carts/9/items/3`, gets no response because of a timeout, retries, and receives `404 Not Found`. What should the client conclude?
- [ ] The first delete failed, because a successful delete would have returned 204 again
- [x] The item is gone; DELETE is idempotent in effect, and the 404 most likely means the first request already removed it
- [ ] The server is broken, because idempotent methods must return identical responses
- [ ] The client must send a GET first, because DELETE cannot be retried safely
> Idempotency in HTTP is about the effect on the server, not the response. The first request probably succeeded before its response was lost, so the retry finds nothing to delete. Retrying DELETE is safe precisely because repeating it cannot remove two things. Requiring identical responses is a stricter property that HTTP does not promise.
```

## gRPC {#d6-grpc}

**gRPC** is an open-source **Remote Procedure Call (RPC)** framework, originally from Google, in which a client calls a named method on a remote service as if it were a local function, with requests and responses defined as typed messages in **Protocol Buffers** (protobuf) and carried over **HTTP/2**. Where REST is organised around resources and a fixed set of verbs, gRPC is organised around services and methods you define: `InventoryService.ReserveStock`, `PricingService.Quote`.

You write the contract first, in a `.proto` file:

```protobuf title="inventory.proto"
syntax = "proto3";
package shop.inventory.v1;

service InventoryService {
  rpc GetStock (GetStockRequest) returns (Stock);                     // unary
  rpc WatchStock (WatchStockRequest) returns (stream Stock);         // server streaming
  rpc ImportCounts (stream StockCount) returns (ImportSummary);      // client streaming
  rpc Sync (stream StockCount) returns (stream Stock);               // bidirectional
}

message GetStockRequest { string sku = 1; string warehouse_id = 2; }
message WatchStockRequest { repeated string skus = 1; }
message Stock { string sku = 1; int32 available = 2; int64 updated_at_ms = 3; }
message StockCount { string sku = 1; int32 counted = 2; }
message ImportSummary { int32 accepted = 1; int32 rejected = 2; }
```

The protobuf compiler (`protoc`, with a plugin per language) generates client **stubs** and server base classes in Java, Go, Python, C#, TypeScript and others. A Java client then writes something like `stub.withDeadlineAfter(200, MILLISECONDS).getStock(request)` and receives a typed `Stock` object; the generated code handles encoding, the HTTP/2 framing and the status.

### The four call types

The `stream` keyword gives four shapes of call, all on one HTTP/2 stream per call:

- **Unary**: one request, one response. Most calls.
- **Server streaming**: one request, many responses. Watching stock levels or tailing a log.
- **Client streaming**: many requests, one response. Uploading a large batch of readings, then getting a summary.
- **Bidirectional streaming**: both sides send independently. Interactive sync, chat-like protocols, or a long-lived connection that carries many small messages each way.

Streaming in REST needs separate techniques (chunked responses, server-sent events, WebSockets, covered in [[d6-websockets]]); in gRPC it is part of the contract and of the generated code ([[c4-grpc-streaming]]).

### How it works on the wire

Each call is an HTTP/2 request: the method is always `POST`, the path is `/<package>.<Service>/<Method>` (for example `/shop.inventory.v1.InventoryService/GetStock`), the content type is `application/grpc`, and each message in the body is prefixed with a 1-byte compression flag and a 4-byte length. The result travels in **trailers**, headers sent after the body: `grpc-status` with one of seventeen status codes (`OK`, `INVALID_ARGUMENT`, `NOT_FOUND`, `ALREADY_EXISTS`, `PERMISSION_DENIED`, `RESOURCE_EXHAUSTED`, `FAILED_PRECONDITION`, `UNAVAILABLE`, `DEADLINE_EXCEEDED` and others) and an optional message. Because status arrives in trailers, an HTTP-level `200` does not mean the call succeeded; tools must read `grpc-status`.

HTTP/2 ([[c4-http2]]) matters for two reasons. It **multiplexes** many concurrent calls over one TCP connection, so a service making thousands of calls per second to another does not need thousands of connections. And it compresses headers (HPACK), which helps when calls are small and frequent.

Protocol Buffers matter because of size and speed. Each field is written as a **tag** (the field number and a wire type packed into a variable-length integer) followed by the value. Integers use **varints**, 7 bits per byte, so small numbers take one byte. Field *names* never appear on the wire, only numbers. The simulation below encodes the same order as JSON and as protobuf, following the real encoding rules, and prints the sizes.

```js title="json-vs-protobuf.js"
// Encode the same order as JSON and as Protocol Buffers wire format, then compare sizes.
// Field numbers and wire types follow the protobuf encoding rules (varint = 0, length = 2).
function varint(n) {                       // unsigned base-128, 7 bits per byte, low first
  const out = [];
  let v = BigInt(n);
  do {
    let b = Number(v & 0x7fn);
    v >>= 7n;
    if (v > 0n) b |= 0x80;                 // high bit set = "more bytes follow"
    out.push(b);
  } while (v > 0n);
  return out;
}
const tag = (field, wire) => varint((field << 3) | wire);
const utf8 = s => [...new TextEncoder().encode(s)];
const intField = (f, n) => [...tag(f, 0), ...varint(n)];
const bytesField = (f, bytes) => [...tag(f, 2), ...varint(bytes.length), ...bytes];

// message Item  { string sku = 1; int32 qty = 2; int64 price_cents = 3; }
// message Order { int64 id = 1; int64 customer_id = 2; Status status = 3; repeated Item items = 4; }
const encItem = it =>
  [...bytesField(1, utf8(it.sku)), ...intField(2, it.qty), ...intField(3, it.priceCents)];
const encOrder = o => [
  ...intField(1, o.id), ...intField(2, o.customerId), ...intField(3, o.status),
  ...o.items.flatMap(it => bytesField(4, encItem(it))),
];

const order = {
  id: 9000000123, customerId: 4417, status: 2,
  items: [
    { sku: 'BOOK-1984', qty: 1, priceCents: 1299 },
    { sku: 'PEN-BLUE', qty: 3, priceCents: 250 },
    { sku: 'MUG-XL', qty: 2, priceCents: 899 },
  ],
};
const json = JSON.stringify({
  id: order.id, customerId: order.customerId, status: 'SHIPPED',
  items: order.items.map(i => ({ sku: i.sku, qty: i.qty, priceCents: i.priceCents })),
});
const pb = encOrder(order);
console.log('JSON bytes    :', utf8(json).length);
console.log('protobuf bytes:', pb.length);
console.log('first 12 protobuf bytes:',
  pb.slice(0, 12).map(b => b.toString(16).padStart(2, '0')).join(' '));
console.log('varint(1) =', varint(1).length, 'byte; varint(9000000123) =',
  varint(9000000123).length, 'bytes');
```

```output
JSON bytes    : 196
protobuf bytes: 61
first 12 protobuf bytes: 08 fb b4 c4 c3 21 10 c1 22 18 02 22
varint(1) = 1 byte; varint(9000000123) = 5 bytes
```

The protobuf encoding is about a third of the JSON for this message. Look at the first bytes: `08` is field 1 with wire type 0 (varint), followed by five bytes for the 64-bit ID; `10 c1 22` is field 2 (`customer_id`) with the value 4417 in two bytes; `18 02` is field 3 (`status`) with enum value 2; `22` starts field 4, a length-delimited nested `Item`. The ratio varies with the data: messages full of long strings shrink much less, because strings are copied as UTF-8 bytes either way, and general-purpose compression such as gzip narrows the gap for large JSON payloads at a CPU cost. The parsing cost difference is often larger than the size difference, because a JSON parser must read field names and convert numbers from text.

Because only field numbers are on the wire, they are the contract. Renaming a field in the `.proto` file is invisible on the wire; changing a field's *number*, or reusing a deleted field's number for a different meaning, silently corrupts data between old and new code. Protobuf parsers skip fields with numbers they do not know, which is what makes adding fields safe. The full rules are in [[d6-backward-compatibility]].

### Deadlines, retries and load balancing

Three operational features distinguish production gRPC from a demo.

**Deadlines.** A gRPC client sets an absolute deadline for the call, and the framework propagates the remaining time to the server, which can pass it to its own downstream calls ([[c4-grpc-deadlines]]). If the checkout service gives the pricing service 200 ms and pricing has already used 150 ms, pricing's call to the tax service gets the remaining 50 ms, not a fresh timeout. Without deadlines, a slow dependency holds threads and connections across the whole call chain until something runs out; with them, work for a user who has already given up is cancelled.

**Retries.** gRPC clients can be configured with retry policies per method (which status codes, how many attempts, backoff). As with REST, only retry calls that are idempotent or protected by an idempotency key; `UNAVAILABLE` is usually safe to retry, `DEADLINE_EXCEEDED` on a non-idempotent call is not, because the server may have done the work.

**Load balancing.** Because a client keeps one long-lived HTTP/2 connection and sends every call over it, a load balancer that works at the connection level (layer 4, [[c4-l4-vs-l7-lb]]) assigns *all* of that client's calls to one backend. With ten clients and twenty backends, ten backends get nothing. gRPC deployments therefore balance per call: either with a layer-7 proxy that understands HTTP/2 (Envoy, NGINX, cloud load balancers with HTTP/2 support), with client-side load balancing where the client resolves all backend addresses and spreads calls itself, or through a service mesh. [[d6-service-communication]] covers the discovery side.

### Limits of gRPC

Browsers cannot make native gRPC calls, because browser JavaScript cannot read HTTP/2 trailers or control framing. Web clients use **gRPC-Web** through a translating proxy, or a compatible protocol such as Connect, or the team exposes REST or GraphQL at the edge and uses gRPC behind it. Binary messages are harder to inspect by eye; tools such as `grpcurl` and server reflection help, but the debugging experience is not `curl` plus a JSON viewer. Implementations commonly cap received messages at 4 MB by default, which is a reminder that large files belong in object storage ([[d5-object-storage]]) with a link in the message. And because the contract lives in `.proto` files, clients need those files or generated libraries; that is a strength between teams in one organisation and a burden for anonymous public consumers.

```quiz
Q: Twelve order-service pods call an inventory service over gRPC through a layer-4 (TCP) load balancer in front of 24 inventory pods. Inventory dashboards show 12 pods at high CPU and 12 almost idle. What is the most likely cause?
- [ ] Protocol Buffers decoding is CPU-heavy on some pods
- [x] Each client holds one long-lived HTTP/2 connection, so a connection-level balancer pins all of a client's calls to one backend
- [ ] gRPC does not support more than one backend per service
- [ ] The inventory pods have different deadlines configured
> HTTP/2 multiplexes every call from a client over a single connection, and a layer-4 balancer only chooses a backend when a connection opens. Twelve clients produce twelve connections, so at most twelve backends receive traffic. The fixes are per-request balancing: an HTTP/2-aware layer-7 proxy, client-side load balancing over all backend addresses, or a service mesh sidecar.
```

## GraphQL concepts {#d6-graphql}

**GraphQL** is a query language for APIs and a runtime for executing those queries, published by Facebook in 2015 and now maintained by the GraphQL Foundation. The server publishes a typed **schema** describing the objects it can return and how they connect; the client sends a **query** describing exactly which fields it wants, nested as deeply as the schema allows; the server returns JSON in that same shape. One request can fetch a user, their recent orders and each order's items, and nothing the screen does not show.

```graphql title="schema.graphql"
type Query {
  order(id: ID!): Order
  orders(customerId: ID!, first: Int = 20, after: String): OrderConnection!
}
type Mutation {
  cancelOrder(id: ID!, reason: String): CancelOrderPayload!
}
type Order {
  id: ID!
  status: OrderStatus!
  total: Money!
  customer: Customer!
  items: [OrderItem!]!
}
type Customer { id: ID! name: String! email: String }
type OrderItem { sku: String! quantity: Int! }
type Money { amountCents: Int! currency: String! }
enum OrderStatus { PENDING PAID SHIPPED CANCELLED }
```

A client screen that shows an order summary asks for only what it renders:

```graphql title="order-summary.graphql"
query OrderSummary($id: ID!) {
  order(id: $id) {
    status
    total { amountCents currency }
    customer { name }
    items { sku quantity }
  }
}
```

### The pieces

- **Operations**: `query` reads, `mutation` writes (and returns the changed data so the client can update its view), `subscription` streams events, typically over WebSockets.
- **Types**: objects, scalars (`Int`, `String`, `ID`, custom ones like `DateTime`), enums, lists and non-null markers (`!`). The schema is the contract, and tools generate typed client code from it.
- **Resolvers**: on the server, each field has a function that produces its value given its parent object. `Order.customer` is resolved by looking up the customer for that order; `Query.order` by loading the order. Execution walks the query tree, calling resolvers level by level.
- **Introspection**: clients can query the schema itself, which powers editors and code generators. Many teams disable it in production for public APIs so the full schema is not handed to anyone who asks, while keeping it in development.
- **Transport**: usually one endpoint, `POST /graphql`, with a JSON body containing `query`, `variables` and `operationName` ([[c4-graphql-over-http]]).

### Resolvers and the N+1 problem

The resolver model is simple and has a well-known trap. A query for ten posts with each post's author calls `Post.author` ten times. If that resolver queries the database directly, you get one query for the posts plus one per post: the **N+1 problem**. The standard fix is a per-request batching loader, popularised by Facebook's **DataLoader** library: resolvers ask the loader for an ID, the loader waits until every resolver in the current tick of execution has asked, then runs one batched query and hands each resolver its row. It also caches by key for the rest of the request, so the same author is loaded once.

The simulation resolves `{ posts(first: 10) { title author { name } } }` both ways against a fake database that logs every query. It uses `queueMicrotask` to wait for the end of the current tick, which is how DataLoader-style batching works in JavaScript.

```js title="graphql-n-plus-1.js"
// Resolve { posts(first: 10) { title author { name } } } two ways and count database queries.
const authors = { 1: 'Ada', 2: 'Linus', 3: 'Grace', 4: 'Barbara' };
const posts = Array.from({ length: 10 }, (_, i) => ({ id: i + 1, title: `Post ${i + 1}`,
  authorId: (i % 4) + 1 }));
let queries = [];
const db = {
  async postsFirst(n) { queries.push(`SELECT * FROM posts LIMIT ${n}`); return posts.slice(0, n); },
  async authorsByIds(ids) {
    queries.push(`SELECT * FROM authors WHERE id IN (${ids.join(',')})`);
    return ids.map(id => ({ id, name: authors[id] }));
  },
};

// A minimal DataLoader: collect every key requested in the same tick, then load them in one call.
function makeLoader(batchFn) {
  let pending = null;
  const cache = new Map();
  return key => {
    if (cache.has(key)) return cache.get(key);
    if (!pending) {
      pending = { keys: [], resolvers: [] };
      const batch = pending;
      queueMicrotask(async () => {                 // runs after all resolvers in this tick asked
        pending = null;
        const rows = await batchFn([...new Set(batch.keys)]);
        const byId = new Map(rows.map(r => [r.id, r]));
        batch.resolvers.forEach(({ key, resolve }) => resolve(byId.get(key)));
      });
    }
    const p = new Promise(resolve => pending.resolvers.push({ key, resolve }));
    pending.keys.push(key);
    cache.set(key, p);
    return p;
  };
}

async function run(label, authorResolver) {
  queries = [];
  const list = await db.postsFirst(10);
  const result = await Promise.all(list.map(async p =>
    ({ title: p.title, author: { name: (await authorResolver(p.authorId)).name } })));
  console.log(`${label}: ${queries.length} queries, first result ${JSON.stringify(result[0])}`);
  queries.forEach(q => console.log('   ', q));
}

(async () => {
  await run('naive  ', async id => (await db.authorsByIds([id]))[0]);
  await run('batched', makeLoader(ids => db.authorsByIds(ids)));
})();
```

```output
naive  : 11 queries, first result {"title":"Post 1","author":{"name":"Ada"}}
    SELECT * FROM posts LIMIT 10
    SELECT * FROM authors WHERE id IN (1)
    SELECT * FROM authors WHERE id IN (2)
    SELECT * FROM authors WHERE id IN (3)
    SELECT * FROM authors WHERE id IN (4)
    SELECT * FROM authors WHERE id IN (1)
    SELECT * FROM authors WHERE id IN (2)
    SELECT * FROM authors WHERE id IN (3)
    SELECT * FROM authors WHERE id IN (4)
    SELECT * FROM authors WHERE id IN (1)
    SELECT * FROM authors WHERE id IN (2)
batched: 2 queries, first result {"title":"Post 1","author":{"name":"Ada"}}
    SELECT * FROM posts LIMIT 10
    SELECT * FROM authors WHERE id IN (1,2,3,4)
```

Eleven queries become two. On a page with 50 posts and comments with their authors, the naive version can issue hundreds of queries per request, each adding a network round trip to the database; batching keeps it to one query per level of the tree. This is the first thing interviewers probe when a candidate proposes GraphQL, and "DataLoader per request, batched by key" is the expected answer. Note the *per request* part: a loader shared across requests would leak one user's cached data to another.

### What GraphQL makes harder

**HTTP caching.** Every query is a `POST` to one URL, so CDNs and browser caches, which key on method and URL, cannot cache responses by default. Teams use **persisted queries**: the client registers each query ahead of time and sends a short hash, often via `GET /graphql?id=<hash>&variables=...`, which caches like any URL. Client-side normalised caches (Apollo Client, Relay) cache objects by ID instead.

**Cost control.** A client can write a query whose cost explodes: `orders { items { product { reviews { author { orders { ... } } } } } }`. Servers need limits on query **depth**, on estimated **complexity** (for example, each list field multiplies by its `first` argument), and on execution time, and they need rate limits that count cost rather than requests. Public GraphQL APIs such as GitHub's assign each query a point cost and give each client a points budget per hour.

**Errors and status codes.** A GraphQL response can contain both `data` and an `errors` array, because some fields may resolve and others fail. Traditionally servers return HTTP `200` even when the body holds errors, which surprises HTTP-level monitoring and retry logic. The GraphQL-over-HTTP specification, still a draft at the time of writing, defines a newer media type, `application/graphql-response+json`, with which a request that fails outright uses a non-2xx status. Either way, clients must inspect `errors`, and the field-level partial results need the same care as any partial success ([[d6-partial-failures-api]]).

**Authorisation per field.** Because any client can reach any field the schema exposes, authorisation must be enforced in resolvers or a layer they share, not only at the endpoint. A check on `Query.order` does not protect `Customer.email` reached through some other path.

GraphQL shines when many different clients (web, iOS, Android, partner apps) need different slices of the same connected data, and when frontend teams iterate faster than backend teams can add endpoints. It is often deployed as a gateway or **Backend for Frontend** layer ([[b6-bff]]) that calls REST or gRPC services behind it, and large organisations compose several teams' schemas into one graph with **federation**.

```quiz
Q: A GraphQL query lists 30 orders and each order's customer name. Server logs show 31 database queries per request, and the 30 extra queries each fetch one customer by ID. What is the standard fix?
- [ ] Return HTTP 207 so the client can fetch customers separately
- [ ] Add an index on the customers table's primary key
- [x] Use a per-request batching loader so all `Order.customer` resolvers in one execution tick are served by one `WHERE id IN (...)` query
- [ ] Cache every customer in a process-wide map shared by all requests
> This is the N+1 pattern: one query for the list, one per item for the nested field. A DataLoader-style loader collects the keys requested during one tick and issues one batched query. The primary key is already indexed, so an index changes little. A process-wide cache shared across requests risks serving one user's data, or stale data, to another; DataLoader's cache is deliberately scoped to a single request.
```

## REST vs gRPC vs GraphQL {#d6-rest-vs-grpc-vs-graphql}

Choosing between REST, gRPC and GraphQL is a decision about **who the clients are, what network they use, and how their data needs vary**. None is faster or better in general; each optimises for a different situation, and most large systems use two or all three: GraphQL or REST at the edge for apps and partners, gRPC between internal services, and REST for webhooks and public integrations.

### The comparison

| Dimension | REST (JSON over HTTP) | gRPC (protobuf over HTTP/2) | GraphQL (JSON, usually over HTTP) |
|---|---|---|---|
| Model | Resources and HTTP methods | Services and typed methods | Typed graph; client selects fields |
| Contract | OpenAPI (optional but common) | `.proto` files (required) | Schema (required) |
| Payload size | Larger, text, field names repeated | Small, binary, field numbers only | Text, but only requested fields |
| Round trips for nested data | Often several | One per method you designed | One |
| HTTP caching | Native (`GET`, `ETag`, CDN) | None at the HTTP layer | Hard; persisted queries or client caches |
| Streaming | Separate techniques (SSE, WebSockets) | Built in, four call types | Subscriptions, usually over WebSockets |
| Browser support | Native | Needs gRPC-Web or a proxy | Native |
| Error model | HTTP status plus body | 17 status codes plus details | `errors` array, often with HTTP 200 |
| Tooling and debugging | `curl`, browsers, everything | Code generation, `grpcurl`, reflection | Strong IDE tooling, introspection |
| Server complexity | Low | Medium (codegen, HTTP/2 balancing) | Higher (resolvers, batching, cost limits) |
| Typical home | Public APIs, partners, simple CRUD | Internal service-to-service, streaming | Apps with varied screens, aggregation layers |

### Choose this when...

- **Choose REST** when the API is public or partner-facing, when clients are diverse and unknown, when responses benefit from HTTP and CDN caching, or when the operations are mostly create, read, update and delete on clear resources. It is also the right default when you have no strong reason for the others; in an interview, starting with REST and naming what would make you switch is better than reaching for GraphQL without a reason.
- **Choose gRPC** for internal calls between services you control, especially at high call rates, where payload size and parsing cost matter, where you want strict generated types across several languages, or where you need streaming in both directions. It is the common choice inside a microservice architecture.
- **Choose GraphQL** when many client applications need different subsets of richly connected data, when mobile round trips dominate latency, and when the organisation can invest in the server-side discipline it needs (batching, cost limits, field-level authorisation). It is often an aggregation layer in front of REST or gRPC services rather than a replacement for them.

### Worked estimate: a mobile home screen

Assumptions: 10 million daily active users; each opens the app 5 times a day; the home screen needs the profile, a feed of 20 items, an unread-notifications count and 10 recommendations; the mobile round trip time (RTT) is 150 ms; peak traffic is 3 times the daily average.

**REST, one call per resource.** 4 calls per screen × 5 × 10 million = 200 million requests a day, about 200,000,000 / 86,400 ≈ 2,300 requests per second on average and about 7,000 at peak. The calls are independent, so the app can send them in parallel over one HTTP/2 connection: screen latency ≈ 1 RTT + the slowest server time ≈ 150 + 80 = 230 ms. If the feed call must finish before the app knows which authors to fetch, that is a second dependent round trip: ≈ 460 ms.

**GraphQL, one query.** 50 million requests a day, about 580 per second on average and 1,700 at peak, but each request does the work of four, so backend load is similar; the gain is in round trips. Screen latency ≈ 150 + 100 (server resolves everything, in parallel where possible) = 250 ms, and no dependent second round trip because the nested author data is in the same query.

**Payload.** Suppose the REST feed returns 20 items at 1.5 KB each because each item has 40 fields, and the screen uses 8 of them, about 0.4 KB. Per screen: 30 KB versus 8 KB. At 50 million screens a day that is 1.5 TB versus 0.4 TB of mobile egress a day, which matters on metered mobile data and in cloud egress bills. A REST API can close much of this gap with sparse fieldsets (`?fields=id,title,author`) or a dedicated mobile endpoint, which is what a Backend for Frontend does.

**Internal hop with gRPC.** Behind the edge, the feed service calls a ranking service 40,000 times a second with a 2 KB JSON body. Using the roughly 3× ratio from the simulation above, protobuf brings that to about 0.65 KB: 80 MB/s versus 26 MB/s per direction, and less CPU spent parsing text. At that rate the difference is a measurable number of servers, which is the usual justification for gRPC internally.

The conclusion is not "GraphQL is faster". It is that round trips dominate on mobile and payload size dominates at high internal call rates, and each style attacks one of them.

### Hybrid architectures

```mermaid title="A common layering: different styles for different callers"
flowchart LR
    Web["Web app"] --> GW["API gateway"]
    Mobile["Mobile app"] --> GQL["GraphQL / BFF layer"]
    Partner["Partner systems"] --> GW
    GW --> REST["Public REST API"]
    GQL --> OrderSvc["Order service"]
    REST --> OrderSvc
    OrderSvc -->|gRPC| Inventory["Inventory service"]
    OrderSvc -->|gRPC| Pricing["Pricing service"]
    OrderSvc -->|"event"| Bus["Message broker"]
```

Notice that each arrow uses the style that suits that caller: partners get stable, cacheable REST with documentation; apps get a query layer tuned to their screens; internal services talk typed gRPC; and work that need not happen inside the request goes onto a message broker, which is the subject of the next section. The gateway in front handles authentication and rate limiting for every external style ([[d6-api-edge]]).

## Synchronous vs asynchronous APIs {#d6-sync-vs-async-api}

A **synchronous API** call keeps the caller waiting until the operation is finished and returns its result in the response: `GET /orders/42` returns the order; `POST /payments` returns the completed payment. An **asynchronous API** accepts a request, records it, and answers immediately with an acknowledgement that the work *will* happen, then finishes the work later and makes the result available by another route: a status resource to poll, a callback (webhook) to the caller, or an event. Both REST and gRPC calls can be either; the distinction is about when the work happens relative to the response, not about the protocol.

### Why not do everything synchronously?

Synchronous calls are simpler to write, reason about and debug, and they are the right choice whenever the work is short and the caller needs the answer to continue. They become a problem in four situations.

- **The work is slow.** Generating a 200-page PDF, transcoding a video, or running a report over a year of data takes seconds to hours. HTTP clients, proxies and load balancers have timeouts (often 30 to 60 seconds), and a user staring at a spinner is not served by a connection held open for a minute.
- **A dependency is unreliable.** If the PDF renderer or a payment provider is down for four minutes, a synchronous API is down for four minutes too, and every caller must implement its own retries.
- **Load is bursty.** A synchronous design must have enough capacity for the peak *right now*. An asynchronous design can absorb a burst into a queue and work through it at a steady rate, trading delay for not failing ([[d5-queues]]).
- **Coupling.** In a chain of synchronous calls, availability multiplies: five services that are each 99.9% available give a chain that is about 99.5% available. Asynchronous hand-offs break the chain so one slow service does not stall the caller.

### The asynchronous request-reply pattern

The standard HTTP shape for an asynchronous operation uses **202 Accepted** and a status resource:

```mermaid title="Asynchronous request-reply with a status resource"
sequenceDiagram
    participant C as Client
    participant A as Reports API
    participant Q as Job queue
    participant W as Worker
    C->>A: POST /v1/reports (Idempotency-Key: r-5)
    A->>Q: enqueue job 7731
    A-->>C: 202 Accepted, Location: /v1/report-jobs/7731
    W->>Q: take job 7731
    C->>A: GET /v1/report-jobs/7731
    A-->>C: 200 OK, status RUNNING, progress 40%
    W->>A: job 7731 done, file stored
    C->>A: GET /v1/report-jobs/7731
    A-->>C: 200 OK, status SUCCEEDED, result: /v1/reports/88
```

Notice that the `POST` returns before any work is done: the server only had to store the job durably, which takes milliseconds. The client learns where to look (`Location`) and polls the **job resource**, whose representation carries `status` (`QUEUED`, `RUNNING`, `SUCCEEDED`, `FAILED`, possibly `CANCELLED`), progress, timestamps, and when finished, a link to the result or an error object. Some APIs also send a `Retry-After` header as a polling hint. Google's API design guidance calls this a **long-running operation** and gives it a standard shape; whichever you use, keep it the same across the API so clients write the polling code once.

Polling is simple and works through any firewall, but it costs requests and adds up to one polling interval of delay. Two alternatives notify the client instead:

- **Callbacks (webhooks)**: the client registers a URL, and the server sends an HTTP request to it when the job finishes ([[c4-webhooks]]). Efficient and immediate, but the client must run a publicly reachable endpoint, verify that callbacks are genuine (usually with an HMAC signature header), and handle duplicates and out-of-order delivery, because webhook senders retry.
- **Push channels**: for apps, a WebSocket or server-sent events stream ([[d6-websockets]]), or a mobile push notification that tells the app to fetch the result.

Inside a system, the asynchronous step is often a **message** or **event** rather than an HTTP call: the order service publishes `OrderPlaced`, and the email, analytics and fulfilment services each react to it. That is asynchronous *communication between services*, and it changes ownership: the publisher no longer knows or waits for its consumers ([[d5-streams]]).

### Hands-on: the same jobs, synchronous and asynchronous

The simulation sends 60 "generate invoice PDF" requests to a service that takes 1.5 seconds per job and runs four jobs at a time. Requests arrive steadily, then 20 arrive within two seconds, then steadily again. The PDF service is down from t = 7 s to t = 11 s. Synchronous clients give up after 3 seconds. The asynchronous version stores each job, answers `202` in 5 ms, and retries failed jobs with exponential backoff, dead-lettering after six attempts. Time is virtual, so the output is identical on every run.

```js title="sync-vs-async-jobs.js"
// The same 60 "generate invoice PDF" requests, handled synchronously and asynchronously.
// Virtual time in ms. The PDF service takes 1,500 ms per job, runs 4 jobs at once,
// and is down from t = 7,000 to t = 11,000 (calls fail after 200 ms).
const arrivals = [];
for (let i = 0; i < 60; i++) arrivals.push(i < 20 ? i * 500 : i < 40 ? 12000 + (i - 20) * 100
  : 15000 + (i - 40) * 500);           // steady, then a burst of 20 in 2 s, then steady again
const WORKERS = 4, JOB = 1500, DOWN = [7000, 11000], FAIL_FAST = 200, CLIENT_TIMEOUT = 3000;
const isDown = t => t >= DOWN[0] && t < DOWN[1];
const pct = (xs, p) => [...xs].sort((a, b) => a - b)[Math.ceil(p / 100 * xs.length) - 1];

// Synchronous: the client's HTTP request stays open until the PDF is ready.
{
  const free = Array(WORKERS).fill(0);
  let ok = [], failed = 0, timedOut = 0, wasted = 0;
  for (const a of arrivals) {
    free.sort((x, y) => x - y);
    const start = Math.max(a, free[0]);
    const dur = isDown(start) ? FAIL_FAST : JOB;
    free[0] = start + dur;
    const latency = start + dur - a;
    if (latency > CLIENT_TIMEOUT) { timedOut++; if (!isDown(start)) wasted++; }
    else if (isDown(start)) failed++;
    else ok.push(latency);
  }
  console.log(`sync : ${ok.length} ok, ${failed} got 502, ${timedOut} timed out ` +
    `(${wasted} of those were done anyway) | p50 ${pct(ok, 50)} ms, p99 ${pct(ok, 99)} ms`);
}

// Asynchronous: the API stores a job, answers 202 Accepted in 5 ms, and workers retry with backoff.
{
  let queue = arrivals.map((a, id) => ({ id, a, readyAt: a, attempts: 0 }));
  const free = Array(WORKERS).fill(0);
  const done = [], dead = [];
  let retries = 0;
  while (queue.length) {
    queue.sort((x, y) => x.readyAt - y.readyAt || x.id - y.id);
    const job = queue.shift();
    free.sort((x, y) => x - y);
    const start = Math.max(job.readyAt, free[0]);
    if (isDown(start)) {
      free[0] = start + FAIL_FAST;
      job.attempts++;
      if (job.attempts >= 6) { dead.push(job.id); continue; }     // give up: dead-letter it
      retries++;
      job.readyAt = start + FAIL_FAST + 500 * 2 ** (job.attempts - 1); // 0.5 s, 1 s, 2 s, ...
      queue.push(job);
    } else {
      free[0] = start + JOB;
      done.push(start + JOB - job.a);
    }
  }
  console.log(`async: 60 got 202 in 5 ms | ${done.length} finished, ${dead.length} dead-lettered, ` +
    `${retries} retries | time to result p50 ${pct(done, 50)} ms, p99 ${pct(done, 99)} ms`);
}
```

```output
sync : 23 ok, 6 got 502, 31 timed out (31 of those were done anyway) | p50 1500 ms, p99 2800 ms
async: 60 got 202 in 5 ms | 60 finished, 0 dead-lettered, 17 retries | time to result p50 5100 ms, p99 9600 ms
```

The service capacity is identical in both runs; what differs is how failures and bursts reach the client.

- **Synchronous**: 23 requests succeed in 1.5 to 2.8 seconds. Six arrive during the outage and get `502`. Thirty-one wait in line behind the burst long enough to exceed the 3-second client timeout, yet the server finishes every one of those PDFs anyway. Each of those clients saw a failure for work that was done, and if they retry, the work is done twice. This is the hidden cost of timeouts in synchronous designs.
- **Asynchronous**: all 60 clients get an answer in 5 ms and all 60 PDFs are produced. Jobs that hit the outage are retried 17 times in total and succeed after it ends. The price is delay: the median job finishes 5.1 seconds after it was requested and the slowest 9.6 seconds, and clients must poll or be notified to learn the result.

That is the trade in one picture: asynchronous designs convert failures and overload into **latency**, and they need extra machinery (a durable job store or queue, workers, retry policy, a dead-letter queue, a status API) to do it.

### Choosing

| Question | Synchronous | Asynchronous |
|---|---|---|
| Latency the caller sees | The whole operation | Milliseconds to accept; result later |
| Consistency of the answer | Caller knows the outcome immediately | Caller knows only "accepted"; outcome is eventual |
| Behaviour when a dependency is down | Caller gets an error now | Work waits and is retried; caller sees delay |
| Behaviour under bursts | Needs peak capacity, or rejects with 429/503 | Queue absorbs the burst; backlog grows |
| Cost and complexity | Lowest | Queue, workers, job store, status API, notifications |
| Failure handling for the caller | Retry with idempotency | Poll or receive callback; handle `FAILED` jobs |

**Choose synchronous when** the operation finishes in well under a second at the 99th percentile, the caller needs the result to continue (a price quote, a login, an availability check), and dependencies are reliable enough that failing fast is acceptable. **Choose asynchronous when** the work takes seconds or longer, its result is not needed in the same interaction, it calls slow or flaky third parties, or bursts would otherwise need large spare capacity. Many operations are **split**: placing an order synchronously validates the cart, reserves stock and takes payment authorisation, returning `201` within a second, while invoice generation, warehouse notification and emails happen asynchronously afterwards.

```quiz
Q: A video platform's `POST /v1/videos/{id}/transcode` takes 2 to 20 minutes. Which response design is most appropriate?
- [ ] Hold the connection open and return 200 with the video URLs when transcoding finishes
- [ ] Return 201 Created immediately with the final video URLs, which will start working later
- [x] Return 202 Accepted with a `Location` header for a job resource that reports status and, when done, links to the outputs; optionally also call a registered webhook
- [ ] Return 204 No Content and let the client poll the video until URLs appear
> Minutes-long work cannot sit inside an HTTP request: proxies and clients will time out, and any retry would start a second transcode. 202 with a job resource is the standard pattern because it gives the client a place to check status, errors and results. Returning URLs that do not work yet misleads clients, and 204 gives them nothing to track, including failures.
```

## Failure walkthroughs

### The inventory service slows down under a synchronous gRPC chain

Setup: checkout calls pricing (gRPC), pricing calls tax and inventory, each normally 20 ms. Checkout handles 2,000 requests per second with 200 worker threads.

1. A slow database query makes inventory take 2 seconds instead of 20 ms.
2. **Without deadlines**, pricing's threads wait 2 seconds on each call. Pricing's in-flight calls rise from about 2,000 × 0.06 s ≈ 120 to about 2,000 × 2 s ≈ 4,000, exhausting its threads. Checkout's calls to pricing now stall too, and checkout's 200 threads fill in a tenth of a second. Users see timeouts for every checkout, including those whose items are in stock.
3. **With deadlines**, checkout gives each request 300 ms. Pricing's call to inventory carries the remaining ~260 ms and fails with `DEADLINE_EXCEEDED`; pricing returns a degraded answer (for example, skip the stock badge) or fails fast. Threads are released within 300 ms; the failure stays contained.
4. **Retries make it worse if unbounded.** If every layer retries three times, one user request becomes up to 4 × 4 = 16 inventory calls against a service that is already struggling. Retry budgets, backoff with jitter, and circuit breakers stop the amplification.

### A webhook receiver is down for an hour

1. A payment provider finishes asynchronous payments and calls the merchant's webhook URL. The merchant deploys a bad release and the endpoint returns `500` for an hour.
2. A well-behaved sender retries with exponential backoff for a stated period (often a day or more), so events are delayed, not lost.
3. When the receiver recovers, retries arrive in a burst, out of order, and some events arrive twice because earlier attempts actually succeeded before timing out. The receiver must deduplicate by event ID and must not assume `payment.succeeded` comes after `payment.created`.
4. Because webhooks can be missed beyond the retry window, robust integrations also **reconcile**: periodically list recent payments through the provider's REST API and compare. Asynchronous designs need this backstop.

### A GraphQL query brings down the database

1. A new screen ships a query that lists 100 orders, each with 50 items, each item's product with its 20 latest reviews, each with the review author.
2. Without cost limits, one request asks for up to 100 × 50 × 20 = 100,000 review objects. Even with batching, that is huge result sets; a client loop that refreshes it every few seconds overloads the database.
3. With complexity analysis, the server computes the cost before executing (lists multiply by their `first` arguments) and rejects anything above a budget with a clear error, and the rate limiter charges points by cost. The team is forced to paginate the nested lists, which is what the screen needed anyway.

## In real systems

- **Public APIs are overwhelmingly REST** with JSON, documented in OpenAPI, versioned, and paginated: payment providers, cloud provider management APIs, messaging platforms. Several also offer GraphQL for flexible reads (GitHub provides both REST and GraphQL APIs).
- **Internal microservice traffic frequently uses gRPC**, especially in polyglot organisations; Google designed it from its internal RPC system, and it is a standard part of the Cloud Native Computing Foundation ecosystem. Kubernetes' own components use protobuf and gRPC internally (for example, the container runtime interface).
- **GraphQL often sits at the edge as an aggregation layer** over existing services, letting app teams move faster without each screen needing a new endpoint; large adopters use federation to compose many teams' subgraphs.
- **Asynchronous patterns are everywhere a human does not need the result immediately**: report and export generation, media processing, bulk imports, sending email, provisioning cloud resources (cloud APIs typically return an operation ID to poll).
- **Spring Boot** supports all three: Spring MVC or WebFlux for REST, Spring for GraphQL, and gRPC through the Spring gRPC project or community starters, so a Java team can expose one service in more than one style.

## Trade-offs and alternatives

Beyond the three main styles, you will meet a few others:

- **JSON-RPC and other RPC-over-HTTP styles**: method name and parameters in a JSON body, usually all `POST` to one URL. Simple and fine for internal tooling, but loses HTTP caching and method semantics, much like REST level 0.
- **SOAP**: an older XML-based RPC protocol with a formal contract language (WSDL), still found in banking, insurance and government integrations.
- **Message-based APIs**: Kafka topics or queues with a published event schema are an API too, with the same contract concerns (schema, compatibility, semantics); they are asynchronous by nature.
- **Apache Thrift and Avro RPC**: binary RPC frameworks with their own schema languages, similar in spirit to gRPC.
- **tRPC and similar** TypeScript-end-to-end approaches: type safety between a TypeScript client and server without a separate schema language, suited to one team owning both ends.

The general trade-off across all of them: the more a protocol is specialised for a known client (typed stubs, binary encoding, client-shaped queries), the more efficient and pleasant it is for that client, and the harder it is for unknown clients and generic infrastructure to use.

## Common mistakes

- **Side effects behind `GET`.** `GET /orders/42/cancel` will be triggered by link prefetchers and crawlers. Use `POST` (or `PATCH`/`DELETE`) for anything that changes state.
- **Returning `200` with `{"success": false}`.** Monitoring, caches, retry logic and client libraries all read the status line. Use the right 4xx or 5xx code and a structured body ([[d6-error-modelling]]).
- **Retrying non-idempotent calls blindly.** A client library that retries every failed `POST` creates duplicates whenever a response is lost. Retry only idempotent operations, or add idempotency keys.
- **Choosing GraphQL or gRPC without a reason.** "GraphQL because it's modern" invites the interviewer to ask about caching, N+1 and cost limits. Tie the choice to the clients and the network.
- **gRPC without deadlines.** A missing deadline turns one slow dependency into a cascade. Set a deadline on every call and propagate it.
- **Per-connection load balancing for gRPC.** Leads to hot backends; balance per request.
- **A synchronous API for minutes-long work.** Timeouts produce retries, retries produce duplicate work, and users get errors for jobs that completed. Accept, return 202, and expose a job resource.
- **Asynchronous without a way to learn the outcome.** Accepting work and offering no status resource, callback or event leaves clients guessing whether it failed. Design the result channel, including `FAILED`, together with the request.
- **Treating stateless as "no database".** REST statelessness means no per-client session held in server memory between requests; your data still lives in a database or cache.

## Interview perspective

API design usually takes five to ten minutes of a system design interview, right after requirements. Interviewers want a small set of clear operations, the right protocol for each kind of caller, and evidence that you think about retries, errors and pagination. They do not want every status code or a perfect URL scheme.

> [!INTERVIEW] What a strong answer sounds like
> "For the ticket-booking app I'll expose a REST API at the edge: `GET /v1/events/{id}`, `GET /v1/events/{id}/seats`, and `POST /v1/bookings` with an `Idempotency-Key`, returning 201 with the booking. Seat maps are cacheable for a few seconds at the CDN. Payment confirmation can take a while because it calls a third party, so the booking is created as `PENDING` and the client gets status via `GET /v1/bookings/{id}` plus a push notification. Internally, booking calls inventory and pricing over gRPC with a 300 ms deadline. I'd only add GraphQL if we end up with several client apps needing different views of events and venues."

Questions you should expect, and what a strong answer covers:

- **"REST, gRPC or GraphQL for this system?"** Identify the callers (public, partner, mobile, internal), the network (mobile round trips versus data-centre bandwidth), and the data shape (flat resources versus connected graph). Pick per boundary, not one for everything.
- **"PUT vs PATCH? POST vs PUT?"** Replacement versus partial update; server-chosen versus client-chosen identifier; which are idempotent and why that matters for retries.
- **"How does gRPC achieve its performance?"** Binary protobuf with field numbers and varints, HTTP/2 multiplexing and header compression, generated code; then the costs: browser support, debugging, load balancing.
- **"What is the N+1 problem in GraphQL and how do you fix it?"** Per-field resolvers issuing one query per item; per-request batching loader; plus cost and depth limits.
- **"This operation takes 30 seconds. How does the API look?"** 202 Accepted, job resource, polling interval or webhook, idempotency key on the create, terminal states including failure, and a retention period for results.

Follow-ups interviewers push on: "How do you stop a client from retrying a payment twice?", "How would a browser call your gRPC service?", "How do you cache GraphQL responses?", "What happens to your synchronous chain when one service is slow?" and "How does the client know an asynchronous job failed?".

Mistakes that cost candidates: designing endpoints with verbs everywhere (`/getOrders`, `/createOrder`) without explaining why; returning entire unbounded collections; ignoring idempotency on create and payment operations; spending fifteen minutes on URL aesthetics while the core design waits; and proposing gRPC for a public browser API without mentioning gRPC-Web or a gateway.

## Practice

### Easy: method semantics

For each operation, choose an HTTP method and URL, and say whether a blind retry is safe: (a) read a product; (b) replace a user's shipping address entirely; (c) add a comment to a post; (d) mark a notification as read; (e) remove an item from a cart.

> [!HINT] Hint
> Ask whether the client knows the resource's URL in advance, and whether repeating the request could change the outcome.

> [!HINT] Solution
> (a) `GET /v1/products/{id}`; safe and idempotent, retry freely. (b) `PUT /v1/users/{id}/shipping-address` with the full address; idempotent, so retrying is safe. (c) `POST /v1/posts/{id}/comments`; not idempotent, so a blind retry can create a duplicate comment; add an `Idempotency-Key` or have the client generate the comment ID and use `PUT /v1/posts/{id}/comments/{commentId}`. (d) `PATCH /v1/notifications/{id}` with `{"read": true}`; setting a field to a value is idempotent in practice, so retrying is safe. (e) `DELETE /v1/carts/{cartId}/items/{itemId}`; idempotent; a retry may return 404, which the client should treat as "already removed".

### Medium: choose protocols for a ride-hailing platform

A ride-hailing company has a rider app, a driver app, a web dashboard for business accounts, a public API for travel-booking partners, and about 40 internal services. Driver apps send location every 4 seconds; 500,000 drivers are online at peak. Choose an API style for each boundary and estimate the location update traffic with JSON versus a binary encoding, assuming a JSON update of 180 bytes and a protobuf update of 40 bytes, plus about 60 bytes of protocol overhead per message on a long-lived connection.

> [!HINT] Hint
> Separate request-response operations (book a ride, see a receipt) from the high-rate stream of location updates. Messages per second = drivers / interval.

> [!HINT] Solution
> **Boundaries.** Public partner API: REST with OpenAPI, versioned, idempotency keys on bookings, webhooks for ride status. Business dashboard: REST, or GraphQL if it has many varied reports over connected data. Rider app: REST or GraphQL for screens, plus a push channel for driver position and ride status. Driver app location: a long-lived streaming connection (gRPC bidirectional streaming through a gateway that supports it, or WebSockets) rather than a new HTTP request every 4 seconds, which would cost a request's headers and connection handling each time. Internal services: gRPC with deadlines, plus events on a message broker for things like `TripCompleted`.
>
> **Traffic.** 500,000 / 4 s = 125,000 location messages per second. JSON: 125,000 × (180 + 60) bytes ≈ 30 MB/s ≈ 240 Mbit/s inbound. Protobuf: 125,000 × (40 + 60) ≈ 12.5 MB/s ≈ 100 Mbit/s. Per driver per hour on mobile data: 900 messages × 240 B ≈ 216 KB versus 90 KB. The binary encoding cuts inbound bandwidth by more than half and, more importantly at this rate, cuts parsing CPU. Using separate HTTP requests instead of a stream would add hundreds of bytes of headers per update and a request-handling cost on the server each time.

### Hard: design the API for bulk invoice generation

A business accounting product lets a customer generate invoices for all of their clients at month end: between 10 and 50,000 invoices per customer, each a PDF taking about 300 ms of CPU to render. Requirements: the user should be able to start the run and close the browser; partial failures (a client with a missing tax ID) must not stop the run; the customer's own ERP system wants to know when it finishes; re-submitting the same request must not create a second run; results must be downloadable for 30 days. Design the operations, their protocol and status codes, the job resource's representation, the notification mechanism, and estimate the run time for the largest customer with 50 render workers.

> [!HINT] Hint
> This is the asynchronous request-reply pattern plus per-item results. Think about what the job's representation must contain to be useful on its own, and what the webhook must and must not promise.

> [!HINT] Solution
> **Start the run.** `POST /v1/invoice-runs` with `{"period": "2026-11", "clientFilter": "all"}` and an `Idempotency-Key`. The server validates the request synchronously (period closed, customer allowed, not already running for that period), stores a run in `QUEUED` state, enqueues one task per client, and returns `202 Accepted` with `Location: /v1/invoice-runs/ir_552` and the run's initial representation. A second identical request with the same key returns the same `202` and run ID; a different key for the same period returns `409 Conflict` with a link to the existing run, because two runs for one period would double-invoice.
>
> **Job resource.** `GET /v1/invoice-runs/ir_552` returns `status` (`QUEUED`, `RUNNING`, `SUCCEEDED`, `PARTIALLY_SUCCEEDED`, `FAILED`, `CANCELLED`), `counts` (`total`, `succeeded`, `failed`, `pending`), `createdAt`, `startedAt`, `finishedAt`, `expiresAt` (30 days after finishing), and links: `invoices` to a paginated list of the generated invoices, `failures` to a paginated list of per-client failures each with a stable error code such as `MISSING_TAX_ID` and the client ID, and `archive` to a downloadable ZIP once finished. `POST /v1/invoice-runs/ir_552/cancel` stops pending tasks.
>
> **Notification.** The customer registers a webhook; when the run reaches a terminal state the server sends `invoice_run.completed` with the run ID and final counts, signed with an HMAC header, retried with backoff for 24 hours. The event is a notification, not the data: the receiver fetches the run resource for details, so a lost or duplicated webhook cannot leave it with wrong data. The UI polls the run every few seconds while open, or listens on its existing push channel.
>
> **Partial failure.** Per-client tasks succeed or fail independently; a missing tax ID fails that client's invoice with a recorded reason and the run ends `PARTIALLY_SUCCEEDED`. The customer fixes the data and calls `POST /v1/invoice-runs/ir_552/retry-failed`, which re-enqueues only failed tasks; each task is idempotent on (run, client) so no client is invoiced twice.
>
> **Estimate.** 50,000 invoices × 0.3 s of CPU = 15,000 CPU-seconds. With 50 workers: 15,000 / 50 = 300 s, about 5 minutes, plus storage writes; call it 6 to 8 minutes. If several large customers run at month end simultaneously, they share the 50 workers, so the queue should be fair across customers (for example, round-robin by customer) so that one 50,000-invoice run does not delay a 10-invoice run by minutes. The `202` design makes this invisible to clients: they see status and an expected completion time rather than a timeout.

## Quick revision {#quick-revision}

- An API contract = operations, data shapes, semantics, errors, retry/idempotency rules, limits, security and compatibility promises. Machine-readable parts: OpenAPI, `.proto`, GraphQL schema.
- REST: resources named by URLs, HTTP methods with their defined meanings, stateless requests, cacheable responses, uniform interface, layered system. Payoff: every client and middlebox understands the traffic.
- Safe: `GET`, `HEAD`. Idempotent: `GET`, `HEAD`, `PUT`, `DELETE`. Not idempotent: `POST`; `PATCH` not guaranteed. Idempotency is about effect, not identical responses.
- Key codes: 200, 201 + `Location`, 202, 204, 304, 400, 401, 403, 404, 409, 412, 422, 429, 500, 502, 503, 504. 4xx = client must change the request; 5xx = may work later.
- gRPC: services and methods in `.proto`; protobuf binary (field numbers + varints, no names on the wire); HTTP/2 multiplexing; unary, server, client and bidirectional streaming; status in trailers; deadlines propagate; per-request load balancing; browsers need gRPC-Web or a proxy.
- GraphQL: typed schema, client selects fields, resolvers per field; N+1 fixed with per-request batching loaders; costs: HTTP caching (use persisted queries), cost/depth limits, field-level authorisation, `errors` array often with HTTP 200.
- Choose REST for public/partner/cacheable CRUD; gRPC for internal high-rate typed calls and streaming; GraphQL for many clients needing different slices of connected data, often as a BFF layer.
- Asynchronous request-reply: `202 Accepted` + `Location` of a job resource with status, progress, result link or error; notify by polling, webhook or push. Converts failures and bursts into delay; needs a queue, workers, retries, dead-letter handling and a status API.
- Synchronous when short and the caller needs the answer now; asynchronous when slow, flaky, bursty or not needed immediately; often split.

## Key takeaways {#key-takeaways}

- An API is a long-lived contract with clients you do not control; semantics, errors, retry rules and compatibility matter as much as URLs and fields.
- REST's value comes from using HTTP's methods and status codes with their real meanings, which lets caches, proxies and retry logic work for you.
- Networks lose responses, so every create or payment operation needs an idempotent design or an idempotency key.
- gRPC is efficient and strongly typed for internal calls, but needs deadlines, per-request load balancing and a bridge for browsers.
- GraphQL removes round trips and over-fetching for varied clients, at the cost of harder caching, the N+1 problem and the need for cost limits.
- Pick a style per boundary: different callers have different needs, and large systems combine all three.
- Make long or unreliable work asynchronous with 202 Accepted and a job resource; it trades latency for resilience and needs a clear way to report the outcome.
