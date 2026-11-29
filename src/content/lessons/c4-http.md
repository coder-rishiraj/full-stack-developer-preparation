---
summary: HTTP is the request/response protocol behind browsers, REST APIs, proxies and CDNs. You will learn what an HTTP message looks like on the wire, what methods, headers, status codes, URLs and media types mean, how clients and servers agree on a format, and how to retry requests without creating duplicate side effects.
difficulty: intermediate
minutes: 70
objectives:
  - Read and write a raw HTTP/1.1 request and response, naming every part of the message
  - Choose the right method and status code for an API operation and justify the choice with safe, idempotent and cacheable semantics
  - Explain the difference between a URI, a URL, an authority and an origin, and why the origin matters to browsers
  - Use Content-Type, Accept and related headers to negotiate a representation
  - Design a retry policy that cannot charge a customer twice, using idempotency keys
---

## Introduction

Every time a browser loads a page, a mobile app fetches a feed, or one microservice calls another, the two sides need to agree on a few basic things: what is being asked for, what action is wanted, what format the data is in, and whether the request worked. They could invent a private wire format for each pair of programs, but then no proxy, cache, load balancer, debugger or library could understand the traffic in between.

The **Hypertext Transfer Protocol (HTTP)** is that shared agreement. It is an application-layer, **request/response** protocol: a client sends a request naming a **resource** (by URL) and a **method** (what to do with it), plus metadata in **headers** and an optional **body**. The server replies with a **status code** saying how it went, its own headers, and usually a body.

HTTP was designed for documents, but its real strength is that it is *generic*. Because the method, the status code and headers such as `Cache-Control` have standard meanings, software that knows nothing about your application can still do useful work with your traffic: a CDN can cache a `GET` response for 60 seconds, a load balancer can retry a failed `GET` on another server, and a browser can refuse to let a script read a response from another site. All of that comes from the semantics this lesson teaches.

The current specifications separate HTTP's *meaning* from its *wire format*. RFC 9110 defines **HTTP semantics** — methods, status codes, headers, content negotiation — and those are the same in every version. RFC 9112 defines the HTTP/1.1 text format, RFC 9113 the binary HTTP/2 framing ([[c4-http2]]) and RFC 9114 HTTP/3 over QUIC ([[c4-http3]]). Almost everything in this lesson is semantics, so it applies to all three; where something is specific to the HTTP/1.1 text format, the lesson says so.

## Before you start

- **TCP** — HTTP/1.1 and HTTP/2 run over a reliable byte stream. You need to know that TCP delivers bytes in order but has no idea where one message ends and the next begins. See [[c4-tcp]].
- **Ports and sockets** — a server listens on a port (80 for `http`, 443 for `https`). See [[c4-ports-sockets]].
- **DNS** — how a host name such as `api.example.com` becomes an IP address. See [[c4-dns]].
- **TLS** — `https` is HTTP carried inside an encrypted TLS connection. The details are in [[c4-tls]]; here it is enough to know that TLS is a layer underneath HTTP that does not change HTTP's messages.

## The intuition

Think of HTTP as a very strict form you post to a government office. The envelope has a fixed first line ("I want to **GET** document **/users/42**"), then a set of labelled fields ("Accept: JSON", "Authorization: …"), then an empty line, then any attachment. The office replies on an equally strict form: a first line with a numbered verdict ("**200 OK**", "**404 Not Found**"), labelled fields, an empty line, and the document.

Because the form is standardised, a clerk who does not understand your attachment can still act on the labelled fields: file a copy (a cache), forward it to the right desk (a reverse proxy), or reject it at the door (a firewall). That is the analogy's useful part. Where it stops working: the office is **stateless** — it does not remember you between forms. If it should know who you are, every form must carry proof, such as a cookie ([[c4-cookies]]) or a token in the `Authorization` header. The server may keep state in a database, but the protocol itself does not tie one request to the next.

## A request's journey

Before looking inside a message, here is what happens around one when you run `curl https://api.example.com/users/42`:

1. **DNS** resolves `api.example.com` to an IP address.
2. The client opens a **TCP** connection to that address on port 443 (or reuses an open one — see [[c4-keep-alive]]).
3. For `https`, a **TLS handshake** runs over that connection.
4. The client writes the request message; the server reads it, runs application code, and writes the response.
5. The connection stays open for the next request or is closed.

```mermaid title="One HTTPS request, first time on a fresh connection"
sequenceDiagram
    participant C as Client
    participant D as DNS resolver
    participant S as Server
    C->>D: api.example.com?
    D-->>C: 203.0.113.10
    C->>S: TCP SYN / SYN-ACK / ACK
    C->>S: TLS handshake
    C->>S: GET /users/42 + headers
    S-->>C: 200 OK + headers + body
    Note over C,S: connection kept open for reuse
```

Only step 4 is HTTP. Everything before it is setup cost, which is why connection reuse matters so much for performance.

## Request & Response Message Structure {#c4-http-message}

An **HTTP message** is the unit of communication: one request from client to server, or one response back. Every HTTP/1.1 message has the same four-part shape: a **start line**, zero or more **header fields**, an **empty line**, and an optional **body** (the spec calls it *content*). Lines end with carriage return + line feed (`\r\n`, written CRLF).

Here is a complete request as it travels over the socket:

```http title="Request"
POST /orders HTTP/1.1
Host: shop.example.com
Content-Type: application/json
Content-Length: 27
Accept: application/json

{"sku":"A1","quantity":2}
```

And a response:

```http title="Response"
HTTP/1.1 201 Created
Content-Type: application/json
Content-Length: 31
Location: /orders/9001

{"id":9001,"status":"pending"}
```

### The start line

In a request, the start line is the **request line**: `method SP request-target SP version`. `POST` is the method, `/orders` is the **request target** (usually the path plus any query string, such as `/orders?status=open`), and `HTTP/1.1` is the protocol version. Note that the host name is *not* in the request line in the common form. It goes in the `Host` header.

In a response, the start line is the **status line**: `version SP status-code SP reason-phrase`. The three-digit code (`201`) is what software acts on. The **reason phrase** (`Created`) is a human-readable hint that clients must ignore; HTTP/2 and HTTP/3 drop it entirely.

### Header fields

Each header is `Name: value`. Names are case-insensitive (`content-type` and `Content-Type` are the same header); the JDK's built-in server, for example, writes `Content-length`, and clients must accept it. A header may appear several times when its value is a list, and those repetitions mean the same as one comma-separated line — `Accept: text/html` plus `Accept: application/json` equals `Accept: text/html, application/json`. `Set-Cookie` is the well-known exception: its values can contain commas, so each cookie stays on its own line.

`Host` is **mandatory in HTTP/1.1**. Many websites share one IP address (**virtual hosting**), and `Host` is how the server knows which site the request is for. A request without it gets `400 Bad Request` from a conforming server.

### The empty line and the body

The empty line (a bare CRLF) marks the end of the headers. Everything after it is the body. Here is the subtle problem: TCP is a byte stream, so the receiver cannot tell where the body ends just by reading — more bytes might be the next message. HTTP/1.1 solves this with **framing headers**: either `Content-Length` gives the body's exact byte count, or `Transfer-Encoding: chunked` sends the body in length-prefixed pieces. Responses to `HEAD`, and `204` and `304` responses, have no body at all. These mechanics are covered fully in [[c4-content-length-chunked]]; the key point is that a wrong `Content-Length` corrupts every later message on the connection.

Requests usually have a body only when they carry data: `POST`, `PUT` and `PATCH`. A body on `GET` has no defined meaning, and many servers and proxies drop or reject it, so do not send one.

### Same meaning, different wire format

HTTP/2 and HTTP/3 carry exactly the same parts but encode them as binary frames. The request line becomes **pseudo-headers** — `:method`, `:scheme`, `:authority` (which replaces `Host`) and `:path` — and header names must be lowercase. Your application code sees the same method, path, headers and body either way, which is why switching a server to HTTP/2 does not change a REST API's behaviour.

> [!NOTE] Statelessness
> Each request must carry everything the server needs to understand it. Logins survive across requests because the client resends a session cookie or a token every time, and the server looks it up. See [[c4-sessions]].

## HTTP Methods {#c4-http-methods}

The **method** (sometimes called the verb) is the first word of the request line. It tells the server, and every intermediary, what the client *intends* to do with the resource named by the URL. A good mental split is: the **URL is the noun**, the **method is the verb**. `/orders/42` names an order; `GET`, `PUT` and `DELETE` say what to do with it.

RFC 9110 defines eight methods, and RFC 5789 adds `PATCH`:

| Method | Intent | Request body | Typical success status |
|---|---|---|---|
| `GET` | Fetch a representation of the resource | No | `200 OK` |
| `HEAD` | Same as `GET` but return only headers | No | `200 OK` |
| `POST` | Have the resource process the enclosed data (create, run an action, submit a form) | Yes | `201 Created`, `200 OK`, `202 Accepted` |
| `PUT` | Replace the resource's state with the enclosed representation, creating it if absent | Yes | `200 OK`, `204 No Content`, `201 Created` |
| `PATCH` | Apply a partial modification | Yes | `200 OK`, `204 No Content` |
| `DELETE` | Remove the association between the URL and the resource | Rarely | `204 No Content`, `200 OK`, `202 Accepted` |
| `OPTIONS` | Ask which communication options the resource supports | Rarely | `204 No Content`, `200 OK` |
| `CONNECT` | Open a tunnel through a proxy (used for `https` via a forward proxy) | No | `200` |
| `TRACE` | Echo the request back for debugging; usually disabled for security | No | `200` |

### Choosing between POST, PUT and PATCH

These three cause most of the confusion, so it is worth working through one resource.

**POST to a collection** creates a member whose identifier the *server* chooses: `POST /orders` with an order body returns `201 Created` and a `Location: /orders/9001` header pointing at the new resource. Sending the same `POST` twice creates two orders. `POST` is also the general-purpose method for operations that do not fit the others, such as `POST /payments/77/capture` — pragmatic action endpoints are common in real APIs.

**PUT to a specific URL** says "make the resource at this URL look exactly like this". It replaces the whole representation, so a `PUT /users/42` that omits the `phone` field should clear the phone, not leave it alone. That is the common bug: clients send partial data with `PUT` and wipe fields. `PUT` can create a resource when the *client* chooses the identifier (`PUT /files/report.pdf`), and whether an API allows that is a design choice, not a rule.

**PATCH** sends only the changes. Its body needs a format that says *how* to change: **JSON Merge Patch** (RFC 7396, `application/merge-patch+json`) sends a partial object where `null` means "delete this field", while **JSON Patch** (RFC 6902, `application/json-patch+json`) sends a list of operations such as `{"op":"add","path":"/tags/-","value":"x"}`. Because two clients patching the same resource can overwrite each other, careful APIs combine `PATCH` with `If-Match` and an ETag ([[c4-etag-last-modified]]).

### HEAD and OPTIONS

`HEAD` returns exactly the headers a `GET` would, without the body. Clients use it to check whether a resource exists, how large it is (`Content-Length`), or whether it changed (`ETag`), without downloading it.

`OPTIONS` asks what the server supports; a response often includes `Allow: GET, PUT, DELETE`. Its most common use today is the **CORS preflight**: before a browser sends a cross-origin `PUT` or a request with custom headers, it sends `OPTIONS` with `Access-Control-Request-Method` and waits for permission ([[c4-cors-simple-preflight]]).

### Browser constraints

An HTML `<form>` can only send `GET` or `POST`. Other methods require JavaScript (`fetch` or `XMLHttpRequest`). Some frameworks work around this with a hidden `_method` field that the server reads — a convention, not part of HTTP.

When a server understands a method but the resource does not allow it, the correct reply is `405 Method Not Allowed` with an `Allow` header listing what *is* allowed. The worked example later in this lesson shows exactly that.

## Safe, Idempotent & Cacheable Methods {#c4-method-properties}

Methods are not only labels. RFC 9110 gives each one three properties that let software decide, without understanding your application, whether a request can be prefetched, retried or cached. These properties are promises about what the client *intends*; the server is responsible for keeping them.

**Safe** means the client is not requesting any change to server state — it is essentially read-only. `GET`, `HEAD`, `OPTIONS` and `TRACE` are safe. "Safe" does not mean the server does nothing: it can still write access logs, increment a view counter or warm a cache. What it means is that the client did not ask for those effects and cannot be blamed for them. This is why a browser may prefetch links and a crawler may follow every `GET` link on your site. If `GET /users/42/delete` deletes a user, a crawler or link-preview bot will delete users.

**Idempotent** means sending the same request once or N times has the same *intended effect on the server* as sending it once. All safe methods are idempotent, and so are `PUT` and `DELETE`:

- `PUT /users/42` with the same body twice leaves user 42 in the same state as doing it once.
- `DELETE /orders/42` twice: the first call deletes the order, the second finds nothing to delete. The *state* is the same — the order is gone. The *response* may differ (`204` then `404`), and that is fine: idempotency is about effect, not identical responses.
- `POST /orders` twice creates two orders, so `POST` is not idempotent.
- `PATCH` is not idempotent in general. A merge patch that sets `"status":"shipped"` happens to be idempotent, but a JSON Patch that appends to an array adds a second element on repeat.

Idempotency matters because networks fail in an ambiguous way. If a client sends a request and the connection drops before the response arrives, the client cannot know whether the server processed it. For an idempotent request, the answer does not matter — resend it. HTTP clients, proxies and load balancers therefore retry idempotent requests automatically, and they must not do so for `POST`. Section [[c4-http-retries]] covers how to make `POST` safe to retry anyway.

**Cacheable** means a response to this method may be stored and reused for later requests. `GET` and `HEAD` responses are cacheable, and that is what nearly every cache actually stores. `POST` responses are cacheable only with explicit freshness information and a matching `Content-Location`, which almost no cache implements, so treat `POST` as uncacheable in practice. Whether a particular response is cached also depends on its status code and its `Cache-Control` header ([[c4-cache-control]]).

| Method | Safe | Idempotent | Cacheable |
|---|---|---|---|
| `GET` | Yes | Yes | Yes |
| `HEAD` | Yes | Yes | Yes |
| `OPTIONS` | Yes | Yes | No |
| `TRACE` | Yes | Yes | No |
| `PUT` | No | Yes | No |
| `DELETE` | No | Yes | No |
| `POST` | No | No | Only with explicit freshness (rarely used) |
| `PATCH` | No | No | No (same rare exception as `POST`) |
| `CONNECT` | No | No | No |

The properties are a *contract you implement*. If your `PUT` handler appends to a list, or your `DELETE` handler sends an email every time it runs, a retrying client will cause repeated effects even though the method promised otherwise. The method only tells the world what to expect; your code has to make it true.

## HTTP Headers {#c4-headers}

**Headers** are the named metadata fields that sit between the start line and the body. They describe the body (`Content-Type`, `Content-Length`), the client's preferences (`Accept`, `Accept-Language`), credentials (`Authorization`, `Cookie`), caching rules (`Cache-Control`, `ETag`), and anything else that is about the message rather than in it. They are the reason intermediaries can do useful work without parsing your JSON.

### The headers you will meet constantly

| Header | Direction | Purpose |
|---|---|---|
| `Host` | Request | Target host (and port); required in HTTP/1.1 |
| `Content-Type` | Both | Media type of the body, e.g. `application/json` |
| `Content-Length` | Both | Body length in bytes |
| `Accept` | Request | Media types the client can handle |
| `Authorization` | Request | Credentials, e.g. `Bearer eyJ…` |
| `Cookie` / `Set-Cookie` | Request / response | Client-held state ([[c4-cookies]]) |
| `Cache-Control` | Both | Caching rules such as `max-age=60`, `no-store` |
| `ETag` / `If-None-Match` | Response / request | Version tag and conditional revalidation |
| `Location` | Response | URL of a created resource (`201`) or redirect target (`3xx`) |
| `User-Agent` | Request | Client software identification |
| `Retry-After` | Response | How long to wait before retrying (`429`, `503`) |
| `traceparent` | Request | W3C Trace Context id for distributed tracing |

### End-to-end versus hop-by-hop

A request often passes through several connections: browser to CDN, CDN to load balancer, load balancer to application. Most headers are **end-to-end**: they are meant for the final recipient and every proxy must forward them (`Authorization`, `Cache-Control`, `Content-Type`). A few are **hop-by-hop**: they describe only the current connection and a proxy must remove them before forwarding. `Connection`, `Keep-Alive`, `Transfer-Encoding`, `TE`, `Upgrade` and `Proxy-Authorization` are hop-by-hop, and so is any header named inside `Connection`. This is why the `Connection: keep-alive` your browser sends to a CDN tells you nothing about the connection between the CDN and your server ([[c4-keep-alive]]).

### Security headers

Several response headers instruct the browser to enforce protections: `Strict-Transport-Security` (only use HTTPS for this site from now on), `Content-Security-Policy` (which scripts, styles and frames may load), `X-Content-Type-Options: nosniff` (do not guess a different type than `Content-Type` says), and `X-Frame-Options` or CSP's `frame-ancestors` (who may embed the page in a frame). They do not replace server-side security; they are defence in depth.

### Custom headers and size limits

You may define your own headers, such as `Idempotency-Key` or `X-Request-Id`. The `X-` prefix is a historical convention that RFC 6648 (2012) discourages for new headers, but many established ones keep it. Headers are not free: in HTTP/1.1 they are sent as text on every request, and servers cap their total size — commonly 8 KB to 16 KB, depending on the server and its configuration. A bloated `Cookie` header is the usual cause of `431 Request Header Fields Too Large` (or a plain `400` from some servers). HTTP/2's HPACK and HTTP/3's QPACK compress repeated headers ([[c4-hpack]]), but they do not lift server limits.

> [!WARNING] Secrets belong in headers, not URLs
> URLs end up in server access logs, browser history, proxy logs and `Referer` headers. Put tokens in `Authorization` or a cookie, never in a query string.

## HTTP Status Codes {#c4-status-codes}

The **status code** is a three-digit number in the response's start line that tells the client how the request went. Clients, caches, load balancers and monitoring all act on it, so it should be precise. The first digit is the **class**, and a client that does not recognise a specific code must treat it as the class's `x00` code — an unknown `418` is handled like `400`.

| Class | Meaning | Who should act |
|---|---|---|
| `1xx` Informational | Interim response; the real one follows | Client library, usually invisible |
| `2xx` Success | The request was received, understood and accepted | — |
| `3xx` Redirection | Further action needed, usually another request | Client follows `Location` |
| `4xx` Client error | The request is wrong; repeating it unchanged will fail again | Client must change something |
| `5xx` Server error | The server failed on a possibly valid request | Server operators; client may retry later |

### The codes you must know

**Success.** `200 OK` is the general success. `201 Created` means a new resource exists, with its URL in `Location`. `202 Accepted` means "queued, not done yet" — common for long-running jobs, often with a status URL to poll. `204 No Content` is success with no body, typical for `DELETE` or a `PUT` that returns nothing.

**Redirection.** `301 Moved Permanently` and `302 Found` are the old pair, and historically clients changed a redirected `POST` into a `GET`. RFC 9110 still permits that rewrite for `301` and `302`. `307 Temporary Redirect` and `308 Permanent Redirect` were added to forbid it: they guarantee the method and body are preserved. Use `308`/`307` when redirecting anything but `GET`. `304 Not Modified` is different: it is the answer to a conditional request, meaning "your cached copy is still valid" ([[c4-etag-last-modified]]).

**Client errors.**

- `400 Bad Request` — malformed syntax, invalid JSON, a missing required field.
- `401 Unauthorized` — despite its name, this means **unauthenticated**: no valid credentials were supplied. It must include a `WWW-Authenticate` header naming the scheme.
- `403 Forbidden` — the server knows who you are, and you are not allowed. Retrying with the same credentials is pointless.
- `404 Not Found` — no current representation at this URL. It can mean a wrong path *or* a missing id (`/users/999`). Servers also use `404` deliberately to hide that a resource exists from someone not allowed to see it.
- `405 Method Not Allowed` — the method is not supported for this resource; include `Allow`.
- `406 Not Acceptable` — no representation matches the request's `Accept` headers ([[c4-content-negotiation]]).
- `409 Conflict` — the request conflicts with current state: a duplicate unique key, or an edit based on an old version.
- `412 Precondition Failed` — an `If-Match` or similar condition was false; the classic optimistic-locking failure.
- `415 Unsupported Media Type` — the server does not accept the request body's `Content-Type`.
- `422 Unprocessable Content` — the body is well-formed but semantically invalid ("end date is before start date"). Teams differ on `400` versus `422` for validation; pick one and be consistent.
- `429 Too Many Requests` — rate limited, ideally with `Retry-After`.

**Server errors.**

- `500 Internal Server Error` — an unhandled failure in the application.
- `502 Bad Gateway` — a proxy or load balancer got an invalid response (or a refused connection) from the server behind it.
- `503 Service Unavailable` — temporarily overloaded or in maintenance; `Retry-After` helps clients back off.
- `504 Gateway Timeout` — a proxy gave up waiting for the server behind it.

The distinction between `500` and `502`/`504` saves hours of debugging. A `502` or `504` is usually generated by nginx, an Application Load Balancer or a CDN, not by your code: your application crashed, was not listening, or was too slow. Look at the proxy logs and upstream health before the application's exception logs.

### Error bodies

The status code says what kind of failure happened; the body should say which one. RFC 9457 (which replaced RFC 7807 in 2023) defines **Problem Details**, a JSON format with media type `application/problem+json` and fields `type`, `title`, `status`, `detail` and `instance` ([[c4-problem-details]]). Spring Boot 3 supports it through `ProblemDetail`.

> [!MISTAKE] 200 with an error inside
> Returning `200 OK` with `{"error":"not found"}` breaks every generic tool: caches store the error, monitoring counts it as a success, and retry logic never triggers. Similarly, returning `500` for invalid input hides client bugs inside your server-error metrics. Use the status code that matches the outcome.

## URI, URL, Authority & Origin {#c4-uri-url-origin}

HTTP identifies resources by strings such as `https://shop.example.com:8443/orders?status=open#top`. Several overlapping terms describe these strings and their parts, and the differences matter when you build links, configure proxies or reason about browser security.

A **Uniform Resource Identifier (URI)** is any string that identifies a resource, using the generic syntax of RFC 3986. A **Uniform Resource Locator (URL)** is a URI that also tells you *how to reach* the resource — the `https://…` strings HTTP uses. A **Uniform Resource Name (URN)** identifies without locating, such as `urn:isbn:9780134685991`. In everyday HTTP work every identifier is a URL, and the terms are used interchangeably; the WHATWG URL Standard that browsers follow simply says "URL".

Here are the parts of one URL:

```text
https://alice@shop.example.com:8443/orders/search?status=open&page=2#results
└─┬─┘   └─┬─┘ └──────┬───────┘ └┬─┘└─────┬──────┘└────────┬──────┘ └──┬──┘
scheme  userinfo    host      port     path            query       fragment
        └──────────── authority ─────┘
```

- The **scheme** (`https`) selects the protocol and default port: 80 for `http`, 443 for `https`.
- The **authority** is `[userinfo@]host[:port]`. In HTTP it is sent as the `Host` header (HTTP/1.1) or the `:authority` pseudo-header (HTTP/2 and 3). Userinfo in `http(s)` URLs is deprecated because it leaks credentials; browsers strip or warn about it.
- The **path** (`/orders/search`) identifies the resource within the authority.
- The **query** (`status=open&page=2`) adds parameters. HTTP treats the path and query together as part of the resource identity, so `/orders?page=1` and `/orders?page=2` are different cache entries.
- The **fragment** (`#results`) is only for the client — it is **never sent** to the server. A browser uses it to scroll or for client-side routing.

### Encoding

Only a limited set of ASCII characters can appear literally. Others are **percent-encoded**: a space becomes `%20`, `é` (UTF-8 bytes `C3 A9`) becomes `%C3%A9`, and a literal `&` inside a query value must be `%26` so it is not read as a separator. HTML form submissions additionally encode spaces in the query as `+` (`application/x-www-form-urlencoded`), which is a form convention, not a URL rule. Build URLs with a library rather than string concatenation; in Java, `URI` handles the structure and `URLEncoder.encode(value, UTF_8)` encodes form-style query values ([[c4-java-uri-url]]).

Relative references such as `../images/logo.png` or `/login` are resolved against a **base URL** (the current page, or the request URL for a `Location` header), following RFC 3986's resolution rules.

### Origin

An **origin** is the triple **(scheme, host, port)** — nothing else. `https://shop.example.com` and `https://shop.example.com:443/cart?x=1` have the same origin (443 is the default port, and path and query are ignored). `http://shop.example.com` is a different origin (scheme), as are `https://api.shop.example.com` (host) and `https://shop.example.com:8443` (port).

Origin is the security boundary browsers enforce. Under the **same-origin policy**, a script from one origin cannot read responses from another unless that server opts in with CORS headers ([[c4-same-origin-policy]], [[c4-cors]]). Browsers send an `Origin` request header on cross-origin and most non-`GET` requests so servers can make that decision. Do not confuse origin with **site**: a site is the scheme plus the registrable domain (`https://example.com`), so `api.example.com` and `www.example.com` are same-site but cross-origin. Cookie rules such as `SameSite` use the site, not the origin ([[c4-secure-httponly-samesite]]).

## Media Types, MIME & Content-Type {#c4-content-types-mime}

A body is only bytes. The receiver needs to know whether those bytes are JSON, HTML, a PNG image or a ZIP file, and HTTP labels them with a **media type**. Media types come from **MIME** (Multipurpose Internet Mail Extensions), originally designed for email attachments, which is why people still say "MIME type". The official registry is maintained by IANA.

A media type has the form `type/subtype` with optional parameters:

```http
Content-Type: text/html; charset=utf-8
Content-Type: application/json
Content-Type: application/problem+json
Content-Type: multipart/form-data; boundary=----7MA4YWxk
```

The **top-level type** is a broad category: `text`, `image`, `audio`, `video`, `font`, `application` (binary or structured data), `multipart` (several parts in one body) and `model`. The **subtype** names the exact format. A **structured syntax suffix** such as `+json` or `+xml` says that a specific format is built on a generic one: `application/problem+json` is JSON with a defined schema, so a JSON parser can still read it. **Parameters** follow semicolons; `charset` names the character encoding for text, and `boundary` marks the separator between multipart parts.

### Which header carries it

**`Content-Type`** describes the body of the message it is on. On a request, it tells the server how to parse the body: a `POST` with JSON should say `Content-Type: application/json`, and a server that cannot parse that type answers `415 Unsupported Media Type`. On a response, it tells the client how to interpret what came back. `Accept` is the other direction — what the client *wants* — and belongs to content negotiation (next section).

Common types in backend work:

| Media type | Used for |
|---|---|
| `application/json` | JSON APIs ([[c4-json]]). JSON is defined as UTF-8, and `application/json` has no `charset` parameter, though many servers add one harmlessly |
| `application/x-www-form-urlencoded` | Default HTML form body: `name=Ann&age=31` |
| `multipart/form-data` | Forms with file uploads |
| `text/html; charset=utf-8` | Web pages |
| `text/plain; charset=utf-8` | Plain text |
| `application/octet-stream` | Arbitrary binary data; "unknown", usually downloaded |
| `text/event-stream` | Server-Sent Events streams |
| `application/x-protobuf` and similar | Protocol Buffers payloads (no single registered name; gRPC uses `application/grpc`) |

### Charsets and sniffing

For `text/*` types, always send `charset=utf-8`. Without it, a client may fall back to another default encoding and turn `é` into garbage. Browsers also perform **MIME sniffing**: when the declared type looks wrong, they may guess from the bytes. That once allowed attacks where an uploaded "image" was executed as a script. Sending `X-Content-Type-Options: nosniff` tells browsers to trust `Content-Type` exactly — another reason to set it correctly.

`Content-Type` describes the *representation*; it is separate from `Content-Encoding: gzip`, which describes a compression applied on top ([[c4-compression]]). A gzip-compressed JSON response has `Content-Type: application/json` and `Content-Encoding: gzip`, not a gzip media type.

## Content Negotiation {#c4-content-negotiation}

One resource can have several **representations**: the same book record as JSON or as plain text, the same page in English or German, the same file compressed with gzip or Brotli. **Content negotiation** is how the client and server choose which representation to send for a given request, without needing a different URL for each.

The common form is **proactive (server-driven) negotiation**: the client lists its preferences in request headers, and the server picks the best match.

| Request header | Negotiates | Example |
|---|---|---|
| `Accept` | Media type | `Accept: application/json, text/plain;q=0.5` |
| `Accept-Language` | Natural language | `Accept-Language: de-CH, de;q=0.9, en;q=0.7` |
| `Accept-Encoding` | Content coding (compression) | `Accept-Encoding: br, gzip` |

`Accept-Charset` also exists but modern browsers no longer send it, since UTF-8 is effectively universal.

### Quality values

The `q` parameter is a **quality value** from 0 to 1 (default 1) expressing relative preference. `Accept: application/json, text/plain;q=0.5, */*;q=0.1` means "JSON is best, plain text is acceptable, anything else is a last resort". `q=0` means "not acceptable". Wildcards are allowed: `text/*` matches any text type, and `*/*` matches anything. If more specific and less specific ranges both match, the more specific one's `q` applies.

### What the server does

The server compares the client's preferences against what it can produce and either sends the best match or, if nothing matches, chooses between two options. It can return **`406 Not Acceptable`**, or it can ignore the preference and send a default — RFC 9110 allows both, and for `Accept-Language` sending a default language is usually friendlier than an error. The chosen type goes in `Content-Type`, the chosen language in `Content-Language`, and the chosen coding in `Content-Encoding`. A missing `Accept` header means the client accepts anything.

Crucially, the response must also carry a **`Vary`** header naming the request headers that influenced the choice, such as `Vary: Accept`. Without it, a shared cache could store the JSON version and later hand it to a client that asked for plain text. Cache-key correctness is covered in [[c4-vary]].

Spring MVC performs this negotiation for you: a controller returning an object is serialised by whichever `HttpMessageConverter` supports the best `Accept` match, and an unmatched `Accept` produces `406`. The `produces` attribute on `@GetMapping` restricts which types an endpoint offers.

### Reactive negotiation and the URL alternative

In **reactive (agent-driven) negotiation**, the server responds with a list of alternatives (for example `300 Multiple Choices` with links) and the client picks one. It costs an extra round trip and is rarely used. Many APIs instead put the format or version in the URL (`/v2/books/42.json`). That is simpler to cache and to test in a browser, at the cost of several URLs for one resource. Version negotiation through custom media types (`Accept: application/vnd.example.v2+json`) is the header-based alternative; see [[c6-api-versioning]].

## Retries, Idempotency Keys & Duplicate Effects {#c4-http-retries}

Networks fail, and they fail in an inconveniently ambiguous way. When a request times out or the connection resets, the client faces three possibilities: the request never reached the server; the server processed it but the response was lost; or the server is still processing it. From the client's side they look identical. **Retrying** is the obvious fix, and it is safe only if doing the operation twice is harmless.

### Which requests are safe to retry

For **idempotent** methods (`GET`, `HEAD`, `PUT`, `DELETE`, `OPTIONS`), a retry produces the same server state as one successful attempt, so clients and proxies may retry them automatically — RFC 9110 permits this. A `POST /payments` is different: if the first attempt charged the card and only the response was lost, a retry charges it again. That is a **duplicate effect**, and it is how customers get double-billed and orders get placed twice.

Status codes help decide what is worth retrying:

| Outcome | Retry? | Why |
|---|---|---|
| Connection refused before sending | Yes, even for `POST` | The server cannot have seen the request |
| Timeout or reset after sending | Only if idempotent (or keyed, see below) | The server may have processed it |
| `408`, `429`, `502`, `503`, `504` | Usually, with backoff; honour `Retry-After` | Transient condition |
| `500` | Cautiously, if idempotent | May be a transient fault or a permanent bug |
| Other `4xx` | No | The request itself is wrong; it will fail again |

### Idempotency keys

To make a non-idempotent operation retryable, the client generates a unique **idempotency key** — typically a random UUID — once per *logical* operation, and sends it with every attempt of that operation:

```http
POST /payments HTTP/1.1
Host: api.example.com
Content-Type: application/json
Idempotency-Key: 8e03978e-40d5-43e8-bc93-6894a57f9324

{"amount":1999,"currency":"EUR","source":"card_123"}
```

The server records each key with the outcome of its first execution. On a repeat with the same key, it does not run the operation again; it returns the stored response. Stripe popularised this design, and the IETF HTTPAPI working group has an Internet-Draft standardising the `Idempotency-Key` header (still a draft at the time of writing, so details may change).

A correct server implementation has to handle a few subtle cases:

1. **Atomic claim.** Insert the key with a unique constraint *before* doing the work, in the same transaction as the business write where possible. Two concurrent attempts must not both pass a "have I seen this key?" check.
2. **In-progress requests.** If a second attempt arrives while the first is still running, return `409 Conflict` (or make the caller wait) rather than running it again.
3. **Key reuse with a different body.** Store a hash of the request; if the same key arrives with a different payload, reject it (the draft suggests `422`), because the client has a bug.
4. **Expiry.** Keep keys long enough to cover the client's retry window — often 24 hours — then delete them.

```mermaid title="Retry with an idempotency key after a lost response"
sequenceDiagram
    participant C as Client
    participant S as Payment API
    participant DB as Database
    C->>S: POST /payments, Key K1
    S->>DB: insert key K1, charge card, store response
    S--xC: 201 lost (timeout)
    C->>S: POST /payments, Key K1 (retry)
    S->>DB: key K1 already completed
    S-->>C: 201 (stored response, no second charge)
```

### Retrying politely

Even safe retries can hurt. If a service is overloaded and every client retries immediately, the extra traffic keeps it down — a **retry storm**. Good clients use **exponential backoff with jitter** (wait about 100 ms, 200 ms, 400 ms… each randomised), cap the number of attempts, respect `Retry-After`, and stop within an overall deadline. In a chain of services, retry at one layer only; three layers each retrying three times turn one failure into 27 requests. These patterns are covered in [[d7-retry-strategies]] and [[d4-retries-side-effects]].

> [!IMPORTANT] Idempotency is end-to-end
> A key protects only the step that checks it. If the payment API calls a bank and then publishes an event, each of those steps needs its own deduplication — a bank-side key, an event id consumers deduplicate on. See [[d4-idempotency]].

## Worked example: negotiation and method checks in Java

The program below starts a tiny HTTP server on the loopback interface using the JDK's built-in `com.sun.net.httpserver`, then calls it with `java.net.http.HttpClient` (Java 11+). The server's one resource, `/books/42`, offers JSON and plain text, answers `406` when neither is acceptable, and `405` for anything but `GET`.

```java title="NegotiationDemo.java"
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class NegotiationDemo {
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/books/42", exchange -> {
            String accept = exchange.getRequestHeaders().getFirst("Accept");
            if (accept == null) accept = "*/*";
            String type;
            String body;
            int status = 200;
            if (!exchange.getRequestMethod().equals("GET")) {
                status = 405;
                type = "text/plain; charset=utf-8";
                body = "use GET";
                exchange.getResponseHeaders().set("Allow", "GET");
            } else if (accept.contains("application/json") || accept.contains("*/*")) {
                type = "application/json";
                body = "{\"id\":42,\"title\":\"HTTP in Practice\"}";
            } else if (accept.contains("text/plain")) {
                type = "text/plain; charset=utf-8";
                body = "Book 42: HTTP in Practice";
            } else {
                status = 406;
                type = "text/plain; charset=utf-8";
                body = "supported: application/json, text/plain";
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.getResponseHeaders().set("Vary", "Accept");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        HttpClient client = HttpClient.newHttpClient();
        String[][] cases = {
            {"GET", "application/json"},
            {"GET", "text/plain"},
            {"GET", "image/png"},
            {"DELETE", "*/*"},
        };
        for (String[] c : cases) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/books/42"))
                    .method(c[0], HttpRequest.BodyPublishers.noBody())
                    .header("Accept", c[1])
                    .build();
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.printf("%s Accept: %s -> %d %s%n  %s%n", c[0], c[1],
                    response.statusCode(),
                    response.headers().firstValue("Content-Type").orElse("-"),
                    response.body());
        }
        server.stop(0);
    }
}
```

```output
GET Accept: application/json -> 200 application/json
  {"id":42,"title":"HTTP in Practice"}
GET Accept: text/plain -> 200 text/plain; charset=utf-8
  Book 42: HTTP in Practice
GET Accept: image/png -> 406 text/plain; charset=utf-8
  supported: application/json, text/plain
DELETE Accept: */* -> 405 text/plain; charset=utf-8
  use GET
```

Walking through it: binding to port `0` asks the operating system for any free port, so the example never clashes with something already running. The handler checks the method first, because a `405` applies regardless of format, and it sets `Allow` as the spec requires. It then picks a representation from `Accept` and sets `Content-Type` to describe what it actually sends — note that the `406` body is plain text, which is allowed: the error message does not have to be in a format the client asked for. Every response carries `Vary: Accept`, so a cache in between would key on the header. `sendResponseHeaders(status, bytes.length)` writes the status line and headers with an exact `Content-Length`, which is what lets the client reuse the connection for the next request.

The matching uses `contains`, which is deliberately simplistic: it ignores `q` values, so `Accept: text/plain, application/json;q=0` would wrongly get JSON. A real server (Spring's `MediaType.sortBySpecificityAndQuality`, for example) parses each range and its quality. This program was compiled with `--release 21` and run on a desktop JDK; it opens a local socket, which an in-browser Java runner may not allow.

## In real systems

**Spring MVC.** A request reaches Tomcat, which parses the HTTP message and hands it to the `DispatcherServlet`. That picks a controller method by path and method (`@GetMapping("/books/{id}")`), deserialises the body according to `Content-Type` (`415` if unsupported), negotiates the response type from `Accept` (`406` if impossible), and maps exceptions to status codes — `MethodArgumentNotValidException` becomes `400`, and with `spring.mvc.problemdetails.enabled=true` the body is Problem Details. See [[c6-rest-controllers]].

**Proxies and CDNs.** Reverse proxies route on `Host` and path, add `X-Forwarded-For` or `Forwarded` headers ([[c4-proxy-forwarded-headers]]), strip hop-by-hop headers, and generate their own `502`/`504`. CDNs cache by method, URL and `Vary` headers and only for responses whose `Cache-Control` allows it ([[c4-http-caching]]).

**Client libraries.** Java's `HttpClient`, OkHttp and browsers follow redirects (each with its own rules for `301`/`302` on `POST`), pool connections, and may retry idempotent requests transparently. Payment providers such as Stripe accept idempotency keys on every `POST`.

**Observability.** Dashboards split traffic by status class: a spike in `5xx` pages someone; a spike in `4xx` often means a client deployment broke; `499` (an nginx-specific code, client closed the connection) shows impatient clients. Accurate codes make these signals trustworthy.

## Trade-offs and alternatives

HTTP's generic semantics buy enormous ecosystem support — every language, proxy, cache and debugger understands it — and its statelessness lets you add servers behind a load balancer freely. The costs are verbose text headers on every HTTP/1.1 request, a request/response shape that does not suit server push, and setup latency (TCP plus TLS) on cold connections.

| Need | Common choice instead of plain REST-over-HTTP |
|---|---|
| Typed internal RPC with streaming | gRPC, which itself runs over HTTP/2 ([[c4-grpc]]) |
| Flexible client-chosen queries | GraphQL, usually a single `POST` endpoint ([[c4-graphql-over-http]]) |
| Bidirectional, low-latency push | WebSockets, which start as an HTTP `Upgrade` ([[c4-websocket]]) |
| Server-to-client event stream | Server-Sent Events (`text/event-stream`) over ordinary HTTP |

Note that most of these still use HTTP for connection setup or as their transport — they replace REST conventions, not HTTP itself.

## Common mistakes

- **Side effects on `GET`.** `GET /cart/clear` will be triggered by prefetchers, crawlers and link previews. Use `POST` or `DELETE` for anything that changes state.
- **Using `PUT` for partial updates.** Fields missing from a `PUT` body should be cleared; clients that send only changed fields wipe the rest. Use `PATCH` for partial changes.
- **Retrying `POST` blindly on timeout.** It duplicates orders and payments. Add an idempotency key, or do not retry.
- **Wrong or missing `Content-Type`.** A JSON body sent without `Content-Type: application/json` is rejected with `415` by Spring, or parsed as a form by other frameworks.
- **Confusing `401` and `403`.** `401` means "who are you?" and should prompt a login; `403` means "I know who you are, and no". A client that re-prompts for credentials on `403` loops forever.
- **Redirecting `POST` with `302`.** Clients may turn it into a `GET` and drop the body. Use `307` or `308`.
- **Treating `502` as an application bug.** It comes from the proxy; check whether the upstream is running and reachable first.
- **Forgetting `Vary` when negotiating.** A shared cache will serve one client's representation to another.

## Interview perspective

**"What are the parts of an HTTP request?"** The request line (method, target, version), headers including the mandatory `Host`, an empty line, and an optional body whose length is framed by `Content-Length` or chunked encoding. Mentioning framing shows you understand that TCP is a stream.

**"What is the difference between safe and idempotent?"** Safe means no state change is requested (`GET`); idempotent means repeating has the same effect as once (`PUT`, `DELETE`). Every safe method is idempotent, not vice versa. A strong answer adds that `DELETE` returning `404` the second time is still idempotent, and that `PATCH` is not idempotent in general.

**"How do you make a payment endpoint safe to retry?"** Client-generated idempotency key per logical operation; server stores key, request hash and response atomically; returns the stored response on repeat; handles concurrent in-flight duplicates; expires keys. Follow-up: what about the downstream bank call? It needs its own key.

**"What happens when you type a URL into a browser?"** URL parsing, DNS, TCP, TLS, HTTP request with `Host`, server routing, response, rendering with further requests for subresources, and connection reuse. Skipping DNS or the handshakes is a common weak answer.

**"Is HTTP stateless? How do logins work then?"** The protocol is stateless; clients resend a cookie or bearer token on every request and the server validates it, possibly against a session store.

## Practice

1. Using `curl -v https://example.com`, identify the request line, the `Host` header, the status line and the `Content-Type`. Which lines were sent by `curl` and which received?
2. Design the endpoints for a "bookmarks" API: create, read, replace, partially update and delete a bookmark. Give the method, path, success status and key response headers for each.
3. Classify each as safe, idempotent, both or neither: `PUT /users/7` setting `"name":"Ann"`; `POST /users/7/login-attempts`; a JSON Patch that removes `/tags/0`; `GET /reports/daily` that writes an audit log row.
4. Which of these URLs share an origin with `https://app.example.com`: `https://app.example.com:443/a`, `http://app.example.com`, `https://api.example.com`, `https://app.example.com/b#c`?
5. Extend `NegotiationDemo` to parse `q` values so that `Accept: application/json;q=0.2, text/plain` returns plain text.
6. Write the database schema and pseudocode for an idempotency-key table that handles two concurrent requests with the same key.

```quiz
Q: A client sends `DELETE /orders/42`, the order is deleted, and the response is lost. The client retries and gets `404 Not Found`. Is `DELETE` still idempotent here?
- [ ] No, because the two responses differ
- [x] Yes, because the server's state after two calls is the same as after one
- [ ] No, because `404` is an error
- [ ] Only if the server returns `204` both times
> Idempotency is defined by the intended effect on server state, not by identical responses. After one or two deletes, order 42 is gone. Returning `404` on the second call is normal and harmless.
```

```quiz
Q: Which status code should a server return when the user is logged in but lacks permission to view a resource?
- [ ] `401 Unauthorized`
- [x] `403 Forbidden`
- [ ] `400 Bad Request`
- [ ] `407 Proxy Authentication Required`
> `403` means the server knows who the client is and refuses. `401`, despite the name, means no valid credentials were provided and must come with `WWW-Authenticate` to prompt for them. Some servers return `404` instead of `403` to hide the resource's existence.
```

```quiz
Q: Why must a server that varies its response by `Accept` send `Vary: Accept`?
- [ ] Browsers refuse to parse the response otherwise
- [ ] It enables gzip compression
- [x] So shared caches key stored responses by the `Accept` header and do not serve one representation to a client that asked for another
- [ ] It is required for HTTPS
> A cache normally keys on method and URL. Without `Vary`, a cached JSON response could be returned to a client asking for plain text. `Vary` tells the cache which request headers are part of the key.
```

```quiz
Q: Which part of `https://shop.example.com/cart?id=3#summary` is never sent to the server?
- [ ] The query `id=3`
- [ ] The host
- [x] The fragment `summary`
- [ ] The path `/cart`
> The fragment is processed only by the client, for scrolling or client-side routing. The host travels in `Host` or `:authority`, and the path with query forms the request target.
```

## Quick revision {#quick-revision}

- HTTP = stateless request/response protocol; semantics (RFC 9110) are shared by HTTP/1.1, /2 and /3.
- Message: start line, headers, empty line, optional body. Request line `METHOD target HTTP/1.1`; status line `HTTP/1.1 code reason`.
- `Host` is mandatory in HTTP/1.1; body length framed by `Content-Length` or chunked.
- Methods: `GET` read, `POST` process/create, `PUT` full replace, `PATCH` partial, `DELETE` remove, `HEAD` headers only, `OPTIONS` capabilities/CORS preflight.
- Safe: `GET`, `HEAD`, `OPTIONS`, `TRACE`. Idempotent: safe ones + `PUT`, `DELETE`. Cacheable in practice: `GET`, `HEAD`.
- Headers: case-insensitive names; end-to-end vs hop-by-hop (`Connection`, `Transfer-Encoding`, `Upgrade`).
- Status classes 1xx–5xx. Know 200, 201, 202, 204, 301, 302, 304, 307, 308, 400, 401, 403, 404, 405, 406, 409, 412, 415, 422, 429, 500, 502, 503, 504.
- 401 = unauthenticated, 403 = forbidden. 307/308 preserve method. 502/504 usually from the proxy.
- URL parts: scheme, authority (userinfo, host, port), path, query, fragment (never sent). Origin = scheme + host + port.
- `Content-Type` describes the body; `Accept*` headers negotiate; respond with `Vary`; `406` or a default when nothing matches.
- Retry idempotent requests with backoff and jitter; make `POST` retryable with an `Idempotency-Key` stored atomically with the result.

## Key takeaways {#key-takeaways}

- HTTP's value is its shared semantics: methods, status codes and headers let caches, proxies and clients act correctly without understanding your application.
- A message is a start line, headers, an empty line and a body, and on a TCP stream its length must be framed explicitly.
- Safe, idempotent and cacheable are promises your handlers must keep; they decide what can be prefetched, retried and cached.
- Precise status codes and `Content-Type` headers make failures debuggable and monitoring meaningful.
- The origin (scheme, host, port) is the browser's security boundary, and the fragment never reaches the server.
- Any non-idempotent operation that a client may retry needs an idempotency key, enforced atomically on the server.
