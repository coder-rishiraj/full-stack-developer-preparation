---
summary: A reverse proxy is the server that answers on behalf of your real servers. You will learn what it does with each request, how the backend still learns who the client was, how buffering and timeouts turn into 413, 502 and 504 errors, and how an API gateway builds authentication, rate limits and routing on top of the same idea.
difficulty: intermediate
minutes: 55
objectives:
  - Compare forward and reverse proxies by who deploys them, who they hide and which direction traffic flows
  - Explain how X-Forwarded-For and Forwarded carry client information, and decide which hops to trust
  - Debug 413, 502 and 504 errors by relating them to proxy buffering, body limits and timeouts
  - Describe what an API gateway adds beyond a plain reverse proxy and where its policies belong
  - Design a gateway policy chain for authentication, rate limiting and routing
---

## Introduction

When you open `https://shop.example.com/api/orders`, your browser makes a TCP connection, performs a TLS handshake and sends an HTTP request. It feels as if it is talking to "the shop's server". In almost every production system that is not true. The machine that accepts your connection is a **reverse proxy**: a server that receives requests from clients and forwards them to one of several backend servers (also called **upstreams** or **origins**), then relays the backend's response back to the client.

The client cannot tell. From its side, the proxy *is* the website: the proxy's IP address is what DNS returns, the proxy presents the TLS certificate, and the proxy sends the response. The application servers sit on a private network and never accept a connection from the internet directly.

Why add an extra hop? Because there are jobs that every backend needs done and that are better done once, in one place, in front of all of them:

- **TLS termination** — decrypt HTTPS once at the edge, so certificates live in one place (see [[c4-tls-termination]]).
- **Load balancing** — spread requests over many app instances and stop sending to broken ones (see [[c4-load-balancers]]).
- **Routing** — send `/api/*` to the API service and `/images/*` to a static file server, by path or by host name.
- **Protection** — limit request sizes, rate-limit abusive clients, filter known attack patterns, and hide internal addresses.
- **Efficiency** — compress responses, cache cacheable ones, and keep a pool of reused connections to the backends.

Common reverse proxies include nginx, HAProxy, Envoy, Traefik, Apache httpd's `mod_proxy`, and managed ones such as an AWS Application Load Balancer. An **API gateway** (Kong, Spring Cloud Gateway, AWS API Gateway) is a reverse proxy specialised for APIs, and a CDN (see [[c4-cdn]]) is a reverse proxy spread across the world.

This lesson teaches the general idea first, then five things engineers deal with daily: forward versus reverse proxies, forwarded headers, buffering and timeouts, API gateways, and gateway policies.

## Before you start

- [[c4-http]] — requests, responses, headers and status codes; the proxy reads and rewrites all of them.
- [[c4-tcp]] — a proxy holds *two* TCP connections per request path, one to the client and one to the backend.
- [[c4-tls]] — what a certificate and a handshake are, so "terminating TLS" makes sense.
- [[c4-private-public-ip]] — why backends on `10.x.x.x` addresses cannot be reached from the internet.

## The intuition

Think of a hotel front desk. Guests never wander into the kitchen or the laundry; they talk to the desk. The desk knows which department handles room service and which handles towels, passes the request on, and hands the result back. If a department is closed, the desk sends the request elsewhere. The desk can also refuse requests (no outside guests after midnight) and keep a log of everyone who asked.

The analogy has one important limit. A front desk relays a message; a reverse proxy usually opens a **separate connection** to the backend. The backend therefore sees the *proxy* as its client, not the guest. Most of the subtle problems in this lesson — wrong client IPs, `http` links on an `https` site, mismatched timeouts — come from that one fact.

```mermaid title="One request through a reverse proxy"
sequenceDiagram
    participant C as Client 203.0.113.7
    participant P as Reverse proxy 10.0.0.5
    participant A as App 10.0.1.10
    C->>P: TLS + GET /api/orders
    Note over P: decrypt, check limits, pick upstream
    P->>A: GET /api/orders (plain HTTP, X-Forwarded-For 203.0.113.7)
    A-->>P: 200 OK + JSON
    Note over P: compress, add headers
    P-->>C: 200 OK over TLS
```

## What a reverse proxy does to a request

Follow one request through nginx with this configuration:

```nginx title="nginx.conf (excerpt)"
upstream api_backend {
    server 10.0.1.10:8080;
    server 10.0.1.11:8080;
    keepalive 32;                       # reuse idle upstream connections
}

server {
    listen 443 ssl;
    server_name shop.example.com;
    ssl_certificate     /etc/nginx/tls/shop.crt;
    ssl_certificate_key /etc/nginx/tls/shop.key;

    client_max_body_size 10m;           # larger uploads get 413

    location /api/ {
        proxy_pass http://api_backend;
        proxy_http_version 1.1;         # needed for upstream keep-alive
        proxy_set_header Connection "";
        proxy_set_header Host              $host;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

1. **Accept and decrypt.** The client connects to port 443. nginx completes the TLS handshake with the certificate for `shop.example.com` and reads the HTTP request.
2. **Match.** `server_name` chooses the virtual host, `location /api/` chooses the rule. A request for `/` that matches no other location would get nginx's default handling instead.
3. **Check limits.** The request body is compared with `client_max_body_size`. Too big: nginx answers `413` itself and the backend never sees it.
4. **Choose an upstream.** `upstream api_backend` lists two servers; nginx picks one (round robin by default) and either reuses an idle connection from its `keepalive` pool or opens a new one.
5. **Rewrite and forward.** nginx builds a *new* request. It sets `Host` to the original host name (by default `proxy_pass` would send the upstream group's name), appends the client's address to `X-Forwarded-For`, and records that the original scheme was `https`.
6. **Relay the response.** The backend answers; nginx may buffer it, compress it, add or remove headers, and sends it to the client over the TLS connection.

Two consequences matter for application developers. First, the backend's socket peer is `10.0.0.5`, so `request.getRemoteAddr()` in a servlet returns the proxy's address unless the application is told to read forwarded headers. Second, the backend receives plain HTTP, so code that builds absolute URLs from "the scheme of this request" will produce `http://` links unless it reads `X-Forwarded-Proto`. Both problems are solved in [[c4-proxy-forwarded-headers|the forwarded-headers section]].

### Layer 4 and layer 7 proxying

Everything above is **layer 7** (application-layer) proxying: the proxy understands HTTP, so it can route by path, set headers and return its own error pages. A proxy can also work at **layer 4** (transport layer): it accepts a TCP connection and pipes the bytes to a backend without parsing them. A layer-4 proxy cannot route by URL or add headers, but it works for any TCP protocol (PostgreSQL, Redis, raw TLS passed through to the app) and adds less overhead. The same distinction for load balancers is taught in [[c4-l4-vs-l7-lb]].

## Forward vs reverse proxy {#c4-forward-vs-reverse-proxy}

A **proxy** is any intermediary that receives a request and makes another request on the requester's behalf. Whether it is a *forward* or a *reverse* proxy depends on **whose side it is on**.

A **forward proxy** works for clients. A company configures every laptop to send outgoing web traffic through `proxy.corp.example:3128`. When an employee visits `https://news.example`, the browser connects to the corporate proxy and asks it to reach the site. The proxy can block categories of sites, log usage, cache popular downloads, and make all employees appear to come from one public IP address. The destination websites see the proxy, not the individual laptops. Squid is the classic forward proxy; VPN-like "privacy proxies" and the egress proxies that let servers in a private network reach selected external APIs are also forward proxies.

A **reverse proxy** works for servers. The website's operator deploys it, and clients reach it without any configuration because DNS points at it. It hides the servers from the clients, which is the mirror image of a forward proxy hiding clients from servers.

| Question | Forward proxy | Reverse proxy |
|---|---|---|
| Who deploys and controls it? | The client side (a company, a user, a private network's egress) | The server side (the site operator) |
| Who does it hide? | The clients, from the servers | The servers, from the clients |
| Does the client know it exists? | Usually yes; it is configured in the browser, OS or via `HTTPS_PROXY` | Usually no; DNS simply resolves to it |
| Typical jobs | Content filtering, egress control, auditing, shared cache | TLS termination, load balancing, routing, rate limiting |
| Examples | Squid, a corporate web gateway, an egress proxy | nginx, HAProxy, Envoy, an ALB, a CDN |

### How the request looks on the wire

The direction shows up in the HTTP itself. A client talking to a forward proxy for a plain-HTTP site sends the **absolute URL** in the request line, so the proxy knows where to go:

```http
GET http://news.example/today HTTP/1.1
Host: news.example
```

For an HTTPS site the client cannot let the proxy read the request, so it asks the proxy to open a raw tunnel with the `CONNECT` method, and then runs TLS through that tunnel directly with the destination:

```http
CONNECT news.example:443 HTTP/1.1
Host: news.example:443
```

The proxy replies `200 Connection Established` and from then on copies encrypted bytes it cannot read (unless the company installs its own root certificate on laptops to intercept TLS, which is a separate, deliberate choice).

A client talking to a reverse proxy sends an ordinary request with a path, exactly as it would to any web server, because as far as it knows the proxy *is* the server:

```http
GET /today HTTP/1.1
Host: news.example
```

### Why the distinction matters

Mixing the two up causes real configuration bugs. Setting `HTTPS_PROXY` on an application server affects its *outgoing* calls (it is a forward-proxy setting) and has no effect on how incoming traffic reaches it. An "open proxy" — a forward proxy that accepts requests from anyone on the internet — is a security incident, because attackers will use it to hide their origin; a reverse proxy, by contrast, is supposed to accept requests from anyone, but only forward them to its own configured backends. When someone says "the proxy is blocking it", the first question is which way the traffic was going.

The same software can play either role. nginx is usually a reverse proxy, but Envoy is commonly used both as an ingress (reverse) proxy and as an egress (forward) proxy in the same company. The role comes from deployment, not from the product.

> [!INTERVIEW] A one-sentence answer
> "A forward proxy acts for clients and hides them from servers; a reverse proxy acts for servers and hides them from clients." Then give one job of each: egress filtering for forward, TLS termination and load balancing for reverse.

## Forwarded and X-Forwarded-* headers {#c4-proxy-forwarded-headers}

Because a reverse proxy opens a new connection to the backend, the backend loses three facts about the original request: the **client's IP address**, the **scheme** (was it `https`?), and the **host and port** the client used. **Forwarded headers** are request headers the proxy adds to carry those facts to the backend.

### The de facto headers

| Header | Meaning | Example |
|---|---|---|
| `X-Forwarded-For` | Comma-separated list of client and proxy addresses, oldest first | `203.0.113.7, 198.51.100.2` |
| `X-Forwarded-Proto` | Scheme the client used to reach the first proxy | `https` |
| `X-Forwarded-Host` | `Host` header the client sent | `shop.example.com` |
| `X-Forwarded-Port` | Port the client connected to | `443` |

These started as conventions, not standards, so each product spells details slightly differently. Each proxy in a chain *appends* the address of whoever connected to it. nginx's `$proxy_add_x_forwarded_for` variable is exactly that: the incoming `X-Forwarded-For` value, plus `, `, plus `$remote_addr` (the peer of this connection). If there was no incoming header it is `$remote_addr` alone.

Trace a request that passes through a CDN and then nginx:

| Hop | Peer address seen by this hop | `X-Forwarded-For` it sends onward |
|---|---|---|
| Client → CDN | 203.0.113.7 | `203.0.113.7` |
| CDN → nginx | 198.51.100.2 (CDN node) | `203.0.113.7, 198.51.100.2` |
| nginx → app | 10.0.0.5 (nginx) | the app sees the header above, and peer 10.0.0.5 |

### The standard header

RFC 7239 (2014) defined a single standard header, `Forwarded`, with named parameters:

```http
Forwarded: for=203.0.113.7;proto=https;host=shop.example.com, for=198.51.100.2
```

Each comma-separated element is one hop; `for` is the client of that hop, `proto` and `host` describe the original request, and `by` can name the proxy's interface. IPv6 addresses must be quoted and bracketed, as in `for="[2001:db8::17]"`. It is cleaner, but the `X-Forwarded-*` family is still far more widely emitted, so frameworks accept both.

### The trust problem

Any client can send any header. If an attacker sends `X-Forwarded-For: 127.0.0.1` and your proxy appends to it, the backend receives `127.0.0.1, 203.0.113.66`. Code that takes the **leftmost** value as "the client" now believes the request came from localhost — which can bypass an admin-only IP check, poison audit logs, or evade a per-IP rate limit by rotating fake values.

The safe rule: **only the entries added by proxies you operate are trustworthy**. Read the list from the right, skip addresses that belong to your own proxies, and the first address that is not yours is the real client (it was written by your outermost proxy, from a real TCP peer). And only believe the header at all if the request arrived from one of your proxies; a request that reached the app directly may carry anything.

```java title="Main.java"
import java.util.List;

public class Main {
    // Proxies we operate; only hops added by these may be believed.
    static final List<String> TRUSTED = List.of("10.0.0.5", "10.0.0.6");

    // Walk X-Forwarded-For from the right, skipping our own proxies.
    static String clientIp(String xff, String peer) {
        if (!TRUSTED.contains(peer)) return peer; // not via our proxy: ignore header
        if (xff == null || xff.isBlank()) return peer;
        String[] hops = xff.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (!TRUSTED.contains(hop)) return hop;
        }
        return hops[0].trim();
    }

    public static void main(String[] args) {
        System.out.println(clientIp("203.0.113.7", "10.0.0.5"));
        System.out.println(clientIp("1.2.3.4, 203.0.113.7", "10.0.0.5"));
        System.out.println(clientIp("203.0.113.7, 10.0.0.6", "10.0.0.5"));
        System.out.println(clientIp("1.2.3.4", "198.51.100.9"));
    }
}
```

```output
203.0.113.7
203.0.113.7
203.0.113.7
198.51.100.9
```

The second call is the attack: the client forged `1.2.3.4`, but our proxy appended the real peer `203.0.113.7`, and reading from the right finds it. The third call has two of our proxies in the chain; `10.0.0.6` is skipped. The fourth call did not come through a trusted proxy at all, so the header is ignored and the socket peer is used. In the CDN example above you would add the CDN's published address ranges to the trusted set, or the answer would be the CDN node.

You rarely write this yourself. In Spring Boot 3, `server.forward-headers-strategy=native` lets the embedded server handle the headers (for Tomcat this enables its `RemoteIpValve`, which by default trusts only private-network and loopback proxy addresses), and `framework` installs Spring's `ForwardedHeaderFilter`, which also understands `Forwarded`. After that, `getRemoteAddr()`, `getScheme()` and URL builders reflect the original request. nginx's `real_ip` module (`set_real_ip_from` plus `real_ip_recursive on`) applies the same right-to-left rule inside nginx.

> [!WARNING] Strip or overwrite at the edge
> The outermost proxy should not pass client-supplied forwarded headers through as if they were its own. Either overwrite them (`proxy_set_header X-Forwarded-For $remote_addr;` at the very edge) or make sure every consumer uses the right-to-left trusted-hop rule. `X-Forwarded-Proto` and `X-Forwarded-Host` from the client should always be overwritten, since nothing good comes from letting a client claim it used `https`.

### Symptoms of getting it wrong

- Every request in the logs comes from `10.0.0.5`, and per-IP rate limiting throttles everyone at once: forwarded headers are not being read.
- Login redirects go to `http://shop.example.com/...` and browsers warn or loop: the app does not see `X-Forwarded-Proto: https`.
- Password-reset emails link to `http://10.0.1.10:8080/...`: the app builds URLs from its own address because `Host` or `X-Forwarded-Host` was not forwarded.
- An attacker passes an "internal only" check by sending `X-Forwarded-For: 10.0.0.1`: the leftmost value was trusted.

## Buffering, timeouts and request limits {#c4-proxy-buffering-timeouts}

A reverse proxy sits between two connections that run at different speeds. A phone on a weak mobile network may take ten seconds to upload a 5 MB photo or download a 2 MB response; the backend, on a fast data-centre link, could handle either in milliseconds. **Buffering** is how the proxy absorbs that difference, **timeouts** decide how long it waits at each step, and **request limits** decide what it refuses outright. Most mysterious `413`, `502` and `504` errors come from these three settings.

### Why buffering exists

Without buffering, a slow client ties up a backend worker for the whole transfer. A thread-per-request Java server with 200 worker threads can be exhausted by 200 slow clients trickling bytes — which is exactly what the Slowloris-style attacks do on purpose.

With **request buffering**, the proxy reads the whole request body from the client first (in memory, spilling to a temporary file when large) and only then sends it to the backend at full speed. With **response buffering**, the proxy reads the backend's response as fast as the backend produces it, freeing the backend, and then feeds it to the slow client itself. Event-driven proxies like nginx hold thousands of slow connections cheaply, so moving the waiting there is a good trade. In nginx both are on by default (`proxy_request_buffering on`, `proxy_buffering on`).

### When buffering is wrong

Buffering is wrong whenever the client must receive data *while it is still being produced*:

- **Server-Sent Events and streaming responses** (an LLM streaming tokens, a progress feed). With response buffering on, the client may see nothing until a buffer fills or the stream ends. Turn it off for those routes (`proxy_buffering off;`), or have the backend send `X-Accel-Buffering: no`, which nginx honours per response. See [[c4-sse]].
- **WebSockets**, which need the proxy to switch to a byte tunnel after the HTTP `Upgrade` (in nginx: `proxy_http_version 1.1` and forwarding `Upgrade` and `Connection` headers). See [[c4-websocket]].
- **Very large uploads** that the backend wants to stream straight to storage. Request buffering writes them to the proxy's disk first, doubling the I/O; `proxy_request_buffering off;` streams them through.

### Timeouts at each step

Each leg of the trip has its own timer. The names below are nginx's; every proxy has equivalents.

| Setting (nginx) | Default | Measures | Typical result when exceeded |
|---|---|---|---|
| `client_header_timeout` | 60s | Time to receive the request headers | `408` |
| `client_body_timeout` | 60s | Gap between two reads of the request body (not the whole body) | `408` |
| `proxy_connect_timeout` | 60s | Establishing the TCP connection to the upstream | `504` (or try the next upstream) |
| `proxy_send_timeout` | 60s | Gap between two writes to the upstream | `504` |
| `proxy_read_timeout` | 60s | Gap between two reads from the upstream, including the wait for the first byte | `504` |
| `keepalive_timeout` | 75s | How long an idle client connection stays open | connection closed |

Note that the body, send and read timeouts measure the time **between successive operations**, not the total. A response that sends one byte every 50 seconds never trips a 60-second `proxy_read_timeout`.

The difference between the two gateway errors is worth memorising:

- **`502 Bad Gateway`** — the proxy got an *invalid or no* response: the upstream refused the connection (nothing listening on the port, often during a deploy), reset it, or sent malformed HTTP.
- **`504 Gateway Timeout`** — the proxy waited for the upstream and **gave up**: the app is alive but too slow.

### Timeouts must nest

In a chain of client → CDN → load balancer → nginx → app → database, each layer's timeout should be **slightly longer than the one behind it** plus a margin, and the innermost work should have the shortest. If nginx gives up after 60 seconds but the app keeps working for 90 seconds on a report, the user sees `504`, may click retry, and the app now runs the report twice — the first run's result is thrown away. Better: give the app its own deadline shorter than the proxy's, so it fails cleanly with a meaningful error, or move long work to an asynchronous job that returns `202 Accepted`. The idle timeouts also interact: if a load balancer's idle timeout (60 seconds by default on an AWS ALB) is *shorter* than the backend's keep-alive timeout, the backend may close a connection the balancer is about to reuse, producing occasional `502`s. Set the backend's keep-alive longer than the balancer's idle timeout. See [[c4-timeouts-retries-jitter]] for deadlines and retries.

### Request limits

Proxies also refuse requests that are too large before they cost the backend anything:

- **Body size** — nginx's `client_max_body_size` defaults to **1 MB**; a larger body gets `413 Content Too Large` (called "Request Entity Too Large" in older specs). This is the most common reason "uploads work locally but fail in production". Raise it on the upload route only, and keep the application's own limit (Spring Boot's `spring.servlet.multipart.max-file-size`, also 1 MB by default) consistent with it.
- **Header size** — very large cookies or tokens exceed the header buffers (`large_client_header_buffers`, default four 8 KB buffers in nginx), giving `400` or `431 Request Header Fields Too Large`, and `414 URI Too Long` for long URLs.
- **Connections and request rates per client** — `limit_conn` and `limit_req` in nginx; these lead into the rate limiting covered under [[c4-gateway-policies|gateway policies]].

> [!MISTAKE] Raising every timeout to "fix" 504s
> Setting `proxy_read_timeout 600s` makes the error disappear but leaves users staring at a spinner for ten minutes and lets slow requests pile up and hold connections. A `504` says the request is too slow for a synchronous call. Find out why, make the app answer within its budget, or switch to an asynchronous design.

## API gateway {#c4-api-gateway}

An **API gateway** is a reverse proxy that sits in front of a set of APIs — usually many microservices — and gives clients one entry point while applying API-specific rules: who is calling, how often they may call, which version of which service handles the request, and what the request and response should look like.

A plain reverse proxy knows about hosts, paths and bytes. An API gateway knows about **API consumers and API products**: it can say "this API key belongs to the mobile app, which may call `/v2/orders` 100 times a minute", or "requests with a valid token whose scope includes `orders:write` may `POST` here".

### The problem it solves

Imagine a shop split into `user-service`, `catalog-service`, `order-service` and `payment-service`. Without a gateway, every client must know four host names, and every service must separately implement token validation, rate limiting, CORS headers, request logging and metrics. Each team does it slightly differently; one forgets rate limiting; one logs tokens by accident. Changing the token format means changing four services.

With a gateway, clients call `https://api.shop.example/...`. The gateway authenticates the caller once, applies the shared policies, and routes `/users/**` to `user-service`, `/orders/**` to `order-service`, and so on. Services can be split, merged or moved without clients noticing, because the public URL space belongs to the gateway.

```mermaid title="An API gateway in front of microservices"
flowchart LR
    Web[Web app] --> GW[API gateway]
    Mobile[Mobile app] --> GW
    Partner[Partner system] --> GW
    GW -->|"/users/**"| U[user-service]
    GW -->|"/orders/**"| O[order-service]
    GW -->|"/catalog/**"| C[catalog-service]
    GW -.-> IdP[Identity provider keys]
    GW -.-> R[(Rate-limit counters)]
```

### What gateways typically do

- **Authentication** — validate API keys, JSON Web Tokens (JWTs) or OAuth 2.0 access tokens, and pass a verified identity to the service.
- **Rate limiting and quotas** — per key, per user, per route.
- **Routing and versioning** — by path, host, header or method; canary releases that send a small percentage to a new version.
- **Request and response transformation** — add or remove headers, rewrite paths (`/api/v2/orders` → `/orders`), translate between protocols such as JSON over HTTP to gRPC.
- **Aggregation** — one client call fans out to several services and combines the results. This is the **Backend for Frontend (BFF)** pattern when a separate gateway is built per client type (web, mobile).
- **Cross-cutting concerns** — CORS, request IDs, access logs, metrics and tracing headers.

Products include Kong and Tyk (built on nginx/OpenResty and Go respectively), Spring Cloud Gateway (Java, built on Spring WebFlux and Netty), Envoy-based gateways, and managed services such as AWS API Gateway, Azure API Management and Google Apigee. See [[c15-api-gateway-basics]] for the AWS service.

### Gateway versus reverse proxy versus service mesh

The boundaries are blurry because the same software is configured in different ways, but the emphasis differs:

| | Reverse proxy | API gateway | Service mesh |
|---|---|---|---|
| Traffic it handles | Inbound, from outside | Inbound API calls, from outside (north-south) | Service-to-service, inside (east-west) |
| Knows about | Hosts, paths, upstream servers | API consumers, keys, tokens, quotas, versions | Service identities, mTLS, retries per call |
| Typical owner | Platform or ops team | API platform team | Platform team, via sidecars or node proxies |

See [[c4-service-mesh]] for the third column.

### Costs and limits

A gateway is on the path of every request, so it must be highly available and fast; it adds a network hop (usually a millisecond or two inside one data centre) and it becomes an organisational bottleneck if every route change needs a ticket to one team. The most damaging mistake is putting **business logic** in it — order validation, pricing rules — because then a piece of the domain lives in a config file nobody tests. Keep the gateway to policies that apply across services, and keep domain decisions in the services.

> [!IMPORTANT] Services must not trust the network blindly
> If a service trusts an `X-User-Id` header "because the gateway set it", anything that can reach the service directly — a misconfigured security group, a compromised neighbour — can impersonate any user. Either make the services unreachable except through the gateway (network policy) and have the gateway strip incoming copies of that header, or pass the signed token itself and let each service verify it cheaply.

## Gateway authentication, rate limits and routing {#c4-gateway-policies}

A **gateway policy** is a rule the gateway applies to each request before (or after) forwarding it. The three policies almost every API gateway runs are **authentication** (who is calling?), **rate limiting** (are they calling too often?) and **routing** (where should this go?). Their order matters, and each has details that are easy to get wrong.

### A typical policy chain

```mermaid title="Order of policies for one request"
flowchart TD
    A[Request arrives] --> B{"Size, method, CORS preflight OK?"}
    B -- no --> X1["400 / 405 / 413"]
    B -- yes --> C{"Credential valid?"}
    C -- no --> X2["401 Unauthorized"]
    C -- yes --> D{"Allowed for this route?"}
    D -- no --> X3["403 Forbidden"]
    D -- yes --> E{"Within rate limit?"}
    E -- no --> X4["429 Too Many Requests"]
    E -- yes --> F["Route: pick service and version"]
    F --> G["Transform headers, forward"]
```

Cheap checks run first so that bad traffic is rejected before expensive work. Authentication normally runs before rate limiting so that the limit can be **per caller** rather than per IP; a coarse per-IP limit is often placed even earlier to protect the authentication step itself from floods.

### Authentication at the gateway

The gateway answers "who is this?" and turns the answer into something services can use.

- **API keys** identify an *application*, not a user. They are long random strings sent in a header (for example `X-API-Key`), looked up in the gateway's store. Good for partner integrations and quotas; weak as user authentication, since keys are long-lived and easily leaked.
- **JWT access tokens** are validated locally: the gateway checks the signature using the identity provider's public keys (fetched from its JWKS endpoint and cached), then checks expiry (`exp`), issuer (`iss`) and audience (`aud`). No call to the identity provider is needed per request, which is why JWTs suit gateways. See [[c9-jwt]] and [[c9-jwt-jwks]].
- **Opaque tokens** must be checked by asking the authorisation server (token introspection), usually with a short cache to avoid a network call on every request.
- **Mutual TLS (mTLS)** authenticates the client by its certificate, common for business-to-business APIs. See [[c4-mtls]].

The status codes carry meaning: **`401 Unauthorized`** means "no valid credential — authenticate", and should include a `WWW-Authenticate` header; **`403 Forbidden`** means "we know who you are and you may not do this". A common split of responsibilities is that the gateway does *authentication* and coarse authorisation (does the token have scope `orders:read` for `GET /orders/**`?), while the service does fine-grained authorisation (does *this* user own order 42?), because only the service has that data.

### Rate limiting

**Rate limiting** caps how many requests a caller may make in a period, to protect backends from overload, share capacity fairly, and enforce paid plans. Over the limit, the gateway answers **`429 Too Many Requests`**, ideally with `Retry-After` saying how many seconds to wait.

The most common algorithm in gateways is the **token bucket**: each caller has a bucket holding up to *capacity* tokens, refilled at *rate* tokens per second; each request takes one token, and a request that finds the bucket empty is rejected. With capacity 20 and rate 10 per second, a caller can burst 20 requests at once, then sustain 10 per second. Fixed-window counters ("at most 600 per calendar minute") are simpler but allow up to twice the limit across a window boundary; sliding-window variants fix that. The algorithms are compared in detail in [[d3-rate-limiter-lld]].

Two practical details decide whether rate limiting works:

1. **The key.** Limit per API key or per authenticated user where possible. Per-IP limits punish everyone behind one corporate NAT and need the correct client IP — which brings back the trusted forwarded-header rule from earlier.
2. **Where the counter lives.** With five gateway instances behind a load balancer, five in-memory counters each allow the full limit, so a caller gets up to five times the intended rate. Either share counters in a fast store such as Redis (Spring Cloud Gateway's `RequestRateLimiter` uses a Redis token bucket, for example), or deliberately divide the limit by the number of instances and accept imprecision.

### Routing

**Routing** chooses the destination. Gateways match on path prefixes or patterns, host names, HTTP methods, headers and query parameters, then may rewrite the path before forwarding. In Spring Cloud Gateway, configured in YAML (shown as a configuration excerpt, not a complete application):

```yaml title="application.yml (Spring Cloud Gateway excerpt)"
spring:
  cloud:
    gateway:
      routes:
        - id: orders-v2
          uri: http://order-service:8080
          predicates:
            - Path=/api/v2/orders/**
          filters:
            - StripPrefix=2            # /api/v2/orders/42 -> /orders/42
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 10
                redis-rate-limiter.burstCapacity: 20
        - id: catalog
          uri: http://catalog-service:8080
          predicates:
            - Path=/api/v2/catalog/**
          filters:
            - StripPrefix=2
```

Here `Path` is the matching predicate, `StripPrefix=2` removes the first two path segments, and the rate-limit filter is a token bucket refilling at 10 per second with a burst of 20 (it also needs a `KeyResolver` bean to decide *whose* bucket a request uses; property names follow the 4.x line of Spring Cloud Gateway and may differ in other versions).

Routing also enables release strategies. A **weighted route** sends, say, 5% of traffic to `order-service-v3` and 95% to v2 — a **canary release** — and the weight rises as error rates stay healthy. **Header-based routing** sends requests with `X-Beta: true` to the new version for internal testers. Routing to a *service name* rather than a fixed address requires service discovery, covered in [[c4-service-discovery]].

### Policies on the response path

Policies also apply on the way back: adding security headers, removing headers that leak internals (`Server: Apache/2.4.41`, `X-Powered-By`), mapping upstream errors to a consistent error format such as [[c4-problem-details]], and recording latency and status per route for dashboards.

## In real systems

A typical web company stacks several reverse proxies: a CDN at the edge, a cloud load balancer per region, an ingress controller (often nginx or Envoy) in each Kubernetes cluster, and sometimes a sidecar proxy beside every service. Each one terminates a connection, so each one needs forwarded headers handled, timeouts nested, and body limits consistent. When a request fails, engineers read each layer's access log in turn, because the status code alone does not say *which* proxy produced it — an nginx `502` page and an ALB `502` look different and mean different things.

In Spring Boot services behind such a stack, the standard checklist is: set `server.forward-headers-strategy`, make the app's timeouts shorter than the proxy's, expose a health endpoint the proxy can probe (see [[c6-actuator]]), and make sure the app's request-size limits match the proxy's.

## Trade-offs and alternatives

A reverse proxy centralises TLS, routing and protection, lets backends stay private and scale without DNS changes, and moves slow-client handling to software built for it. Its costs are an extra hop, one more thing that must be highly available (two or more instances, behind DNS or a cloud load balancer), and a new class of misconfiguration — headers, buffering and timeouts — that only shows up in production.

Alternatives exist for narrower needs. A single small service can terminate TLS itself. Inside a cluster, **client-side load balancing** (the caller picks an instance from a discovery registry) removes a hop. **TLS passthrough** at a layer-4 proxy keeps end-to-end encryption to the app at the cost of losing HTTP-level features at the proxy. An API gateway is worth adding when several services share authentication and rate-limiting needs; for one monolith, plain reverse-proxy rules are enough.

## Common mistakes

- **Trusting the leftmost `X-Forwarded-For`.** Clients can forge it. Read from the right and skip only proxies you operate.
- **Forgetting `X-Forwarded-Proto`.** The app builds `http://` redirects on an HTTPS site. Forward it and enable forwarded-header handling in the framework.
- **Leaving response buffering on for streams.** SSE or streamed responses arrive all at once at the end. Disable buffering for those routes.
- **Mismatched timeouts.** The proxy gives up before the app, the user retries, and the work runs twice. Nest timeouts from inside out.
- **Forgetting the 1 MB body default.** Uploads fail with `413` in production only. Set `client_max_body_size` per route and match the app's limit.
- **In-memory rate limits on many gateway instances.** The effective limit is multiplied by the instance count. Share counters or divide the limit.
- **Business logic in the gateway.** Domain rules end up untested in configuration. Keep the gateway to cross-cutting policy.

## Interview perspective

**"What is a reverse proxy and why would you use one?"** Define it from the client's view (the proxy is the server it talks to), then list concrete jobs: TLS termination, load balancing, routing, rate limiting, caching, hiding backends. Strong answers mention that the backend loses client context and needs forwarded headers.

**"How does an application behind a proxy know the client's IP?"** `X-Forwarded-For` or `Forwarded`, appended per hop. The follow-up is spoofing: explain the right-to-left trusted-hop rule.

**"Users get intermittent 502s during deploys. Why?"** The proxy is still sending to instances that are shutting down (connection refused or reset). Fixes: health checks, connection draining, graceful shutdown, and keep-alive timeouts that are longer on the backend than on the proxy. See [[c4-health-readiness-draining]].

**"502 versus 504?"** Bad or no response versus waiting too long.

**"Where would you put rate limiting in a microservice system, and how do you make it correct across instances?"** At the gateway, keyed by caller, with shared counters (Redis token bucket) or per-instance division; return `429` with `Retry-After`.

**"Gateway or service — who authorises?"** Gateway authenticates and checks coarse scopes; the service checks ownership of the specific resource.

## Practice

1. Draw the path for a request through a CDN, an ALB and nginx to a Spring app. For each hop, write the socket peer address and the `X-Forwarded-For` value it sends onward. Which addresses must the app trust?
2. A user reports that uploading a 3 MB profile picture fails with `413`, but a 900 KB picture works. List the two settings you would check and in which components.
3. An endpoint streams progress with Server-Sent Events. Locally the browser shows updates every second; behind nginx, nothing appears for a minute and then everything arrives at once. Explain why and give two fixes.
4. Design the policy chain for a public API with a free tier (60 requests per minute per key) and a paid tier (600 per minute), JWT authentication for user-specific routes, and a canary release of a new orders service. State the order of checks and the status code for each rejection.

```quiz
Q: An employee's laptop sends `CONNECT bank.example:443` to `proxy.corp.example`. What kind of proxy is this?
- [ ] A reverse proxy, because it handles HTTPS
- [x] A forward proxy, because it acts for the client and tunnels to a destination the client chose
- [ ] An API gateway, because it inspects the method
- [ ] A load balancer, because it forwards to port 443
> The client knows about the proxy and asks it to reach an arbitrary destination: that is a forward proxy. A reverse proxy is deployed by the site operator and receives ordinary requests for its own site; it is never asked to tunnel to someone else's host.
```

```quiz
Q: Your proxy at `10.0.0.5` sends the app `X-Forwarded-For: 127.0.0.1, 198.51.100.23`. Which value is the client's address?
- [ ] `127.0.0.1`, because the leftmost entry is the original client
- [x] `198.51.100.23`, because it was appended by your proxy from the real TCP peer
- [ ] `10.0.0.5`, because that is the socket peer
- [ ] It cannot be determined
> Entries left of the ones your proxies added were supplied by the client and may be forged; here the client claimed to be localhost. Reading from the right and skipping your own proxies gives the address your outermost proxy actually saw.
```

```quiz
Q: The app takes 75 seconds to build a report. nginx uses default timeouts. What does the user get?
- [ ] `502 Bad Gateway`, because the upstream is slow
- [x] `504 Gateway Timeout`, because `proxy_read_timeout` (60s) expires before the first byte arrives
- [ ] The report, because nginx waits as long as the connection is open
- [ ] `408 Request Timeout`, because the request took too long
> `proxy_read_timeout` also covers the wait for the first response byte. The app is alive but slow, which is the definition of a gateway timeout. `502` would mean refused, reset or malformed responses; `408` is about the client being slow to send its request.
```

```quiz
Q: Four gateway instances each enforce "100 requests per minute per key" with an in-memory counter, behind a round-robin load balancer. Roughly how many requests per minute can one key make?
- [ ] 25
- [ ] 100
- [x] About 400
- [ ] Unlimited
> Each instance counts only the requests it sees, and round robin spreads one key's requests over all four, so each allows its own 100. Shared counters (for example in Redis) or a per-instance limit of 25 restore the intended total.
```

## Quick revision {#quick-revision}

- Reverse proxy: deployed by the server side, receives client requests, forwards to private upstreams, relays responses. Client cannot tell it apart from the origin.
- Forward proxy: acts for clients (egress filtering, auditing); clients configure it; HTTPS goes through `CONNECT` tunnels. Reverse proxy hides servers; forward proxy hides clients.
- Jobs: TLS termination, load balancing, routing, size limits, rate limiting, compression, caching, hiding topology.
- The proxy opens a new connection, so the backend sees the proxy's IP and plain HTTP. `X-Forwarded-For` (appended per hop), `X-Forwarded-Proto`, `X-Forwarded-Host`, or standard `Forwarded` (RFC 7239) restore that context.
- Trust only hops your proxies added: read `X-Forwarded-For` right to left, skip trusted proxies. Overwrite client-supplied `Proto`/`Host` at the edge. Spring: `server.forward-headers-strategy=native|framework`.
- nginx buffers requests and responses by default to shield backends from slow clients; disable for SSE, streaming and large streamed uploads. WebSockets need `Upgrade` handling.
- nginx defaults: timeouts 60s (measured between operations), `client_max_body_size` 1 MB → `413`.
- `502` = refused, reset or invalid upstream response; `504` = upstream too slow. Nest timeouts inside-out; backend keep-alive longer than the balancer's idle timeout.
- API gateway: reverse proxy for APIs with consumer-aware policies — auth, rate limits, routing, transformation, aggregation (BFF). No business logic.
- Policy order: cheap checks → authenticate (`401`) → authorise (`403`) → rate limit (`429` + `Retry-After`) → route → transform.
- Token bucket: capacity = burst, refill rate = sustained rate. Share counters across gateway instances.
- Gateway authenticates and checks scopes; services check resource ownership. Services must not blindly trust gateway-set identity headers.

## Key takeaways {#key-takeaways}

- A reverse proxy is the public face of your servers; because it opens a second connection, the backend must be told the client's IP, scheme and host through forwarded headers.
- Forwarded headers are only as trustworthy as the proxies that wrote them, so read them right to left and trust only your own hops.
- Buffering, timeouts and size limits explain most proxy errors: `413` is a size limit, `502` is a broken or absent upstream, `504` is a slow one.
- Forward and reverse proxies differ in whose side they are on, not in the software used.
- An API gateway adds consumer-aware policy — authentication, rate limiting, routing — in one place, and should stay free of domain logic.
- Rate limits need the right key and shared state to mean what they say.
