---
summary: HTTP caching lets browsers, CDNs and proxies reuse responses instead of fetching them again, cutting latency and server load. You will learn how freshness and Cache-Control directives work, how ETags and conditional requests revalidate stale copies, how to keep private data out of shared caches, how Vary shapes the cache key, and how compression fits in.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how a cache decides whether a stored response is fresh, stale or must be revalidated
  - Choose Cache-Control directives for static assets, API responses and personalised pages
  - Trace a conditional request with ETag and If-None-Match through to a 304 response
  - Prevent personalised or sensitive responses from being stored in shared caches
  - Explain how Vary changes the cache key and how compression interacts with caching
---

## Introduction

The fastest request is the one you never send. A logo that has not changed in a year, a JavaScript bundle with a content hash in its name, a product listing that is updated every few minutes — fetching any of these from the origin server on every page view wastes bandwidth, adds latency and burns server capacity on work that has already been done.

**HTTP caching** is the standard mechanism for storing responses and reusing them. A **cache** is any component that keeps copies of responses: the browser's own cache, a CDN edge server, a reverse proxy such as nginx or Varnish, or a corporate forward proxy. Because the rules are part of HTTP itself (RFC 9111), the origin server controls all of these caches with response headers, chiefly `Cache-Control` and `ETag`, without writing code for any of them.

Getting caching right gives some of the largest performance wins available in web systems: a CDN can absorb most of a site's traffic, and a revalidation that returns `304 Not Modified` sends a few hundred bytes instead of megabytes. Getting it wrong produces two classic failures: users seeing stale content long after a deploy, and — far worse — one user's private page being served to another from a shared cache. This lesson teaches the model behind both.

## Before you start

- **HTTP messages, methods and status codes** — especially that `GET` and `HEAD` are the cacheable methods. See [[c4-http]] and [[c4-method-properties]].
- **Headers** — what request and response headers are. See [[c4-headers]].
- **Content negotiation** — that one URL can have several representations chosen by `Accept*` headers. See [[c4-content-negotiation]].

## The intuition

Think of a cache as a notebook where you copy answers you have looked up, each with a note saying "good until 3 pm". Before 3 pm, you trust the notebook. After 3 pm, the answer is **stale** — not necessarily wrong, just unverified — so you phone the source and ask "is the answer I wrote down, version 7, still current?" If it is, the source says "yes, still version 7" in two words, and you extend the note. If not, it reads you the new answer.

That is the whole model: **freshness** (how long a stored response can be used without asking), **validation** (a cheap check whether a stale copy is still good), and **validators** (the "version 7" label, an ETag). The analogy has one gap you must keep in mind: your notebook is private, but many HTTP caches are **shared** between users. A shared notebook must never contain an answer that was only meant for one person.

## How a cache handles a request

When a request arrives, a cache looks up a stored response using the **cache key** — by default the method and the full URL (including the query string), refined by any headers listed in `Vary`. Then it decides:

```mermaid title="Cache decision for an incoming GET"
flowchart TD
    A["GET request arrives"] --> B{"Stored response for this key?"}
    B -- no --> F["Forward to origin, store if allowed"]
    B -- yes --> C{"Fresh? age < freshness lifetime"}
    C -- yes --> D["Serve from cache: hit"]
    C -- no --> E{"Has validator? ETag or Last-Modified"}
    E -- no --> F
    E -- yes --> G["Conditional request to origin"]
    G --> H{"Origin response"}
    H -- "304 Not Modified" --> I["Refresh stored headers, serve stored body"]
    H -- "200 OK" --> J["Replace stored response, serve new one"]
```

A response's **freshness lifetime** comes from `Cache-Control: max-age=N` (seconds), or `s-maxage` for shared caches, or the older `Expires` date header. Its **age** is how long ago the origin generated it, including time spent in other caches; caches report it in an `Age` header. A response is **fresh** while age is less than freshness lifetime.

If the origin gives no explicit lifetime, caches may apply **heuristic freshness** to responses with a `Last-Modified` header — RFC 9111 suggests about 10% of the time since last modification. A file last changed 10 days ago might be cached for a day without anyone saying so. This surprises teams who never set caching headers and still see stale content; the fix is to always send explicit `Cache-Control`.

What gets stored at all depends on the method (in practice only `GET` and `HEAD`), the status code (`200`, `203`, `204`, `206`, `300`, `301`, `308`, `404`, `405`, `410`, `414` and `501` are **heuristically cacheable**; other codes need explicit directives), and the directives below.

## Cache-Control Directives {#c4-cache-control}

`Cache-Control` is the header that tells caches what they may store and for how long. It carries a comma-separated list of **directives**, such as `Cache-Control: public, max-age=31536000, immutable`. It appears on responses (the origin's instructions to caches) and, with a smaller set of directives, on requests (the client's own requirements). It replaced the HTTP/1.0 headers `Expires` and `Pragma: no-cache`; when both `Cache-Control: max-age` and `Expires` are present, `max-age` wins.

### Response directives

| Directive | Meaning |
|---|---|
| `max-age=N` | Fresh for N seconds after generation |
| `s-maxage=N` | Overrides `max-age` for **shared** caches only (CDNs, proxies) |
| `no-cache` | May be stored, but must be revalidated with the origin before **every** use |
| `no-store` | Must not be stored anywhere |
| `private` | Only a private cache (the user's browser) may store it |
| `public` | Any cache may store it, even if it would otherwise not be cacheable (e.g. a response to a request with `Authorization`) |
| `must-revalidate` | Once stale, must not be served without successful revalidation, even if the origin is unreachable |
| `proxy-revalidate` | Same as `must-revalidate`, for shared caches only |
| `immutable` | The response will never change while fresh; do not revalidate even on reload |
| `stale-while-revalidate=N` | After going stale, may be served for N more seconds while a background revalidation runs (RFC 5861) |
| `stale-if-error=N` | May be served stale for N seconds if the origin returns an error or is down (RFC 5861) |
| `no-transform` | Intermediaries must not modify the body (recompress images, etc.) |

Privacy-related directives (`public`, `private`, `no-cache`, `no-store`) are compared in detail in [[c4-cache-privacy]].

### Request directives

A client can send `Cache-Control` too. `Cache-Control: no-cache` on a request asks caches along the way to revalidate with the origin before answering; browsers send it (and `Pragma: no-cache` for old caches) on a hard reload. `max-age=0` asks for a response no older than zero seconds, which forces validation. `max-stale` and `min-fresh` let a client accept slightly stale responses or demand extra freshness, and `only-if-cached` asks for a cached response or a `504`. Shared caches commonly ignore client-sent `no-cache` for protection against floods of uncached requests, so do not rely on it for correctness.

### Recipes

The right directives depend on how the content changes. Three patterns cover most cases:

**Fingerprinted static assets** — files whose name contains a hash of their content, such as `app.3f9a1c.js`. The URL changes whenever the content does, so the old URL's content never changes:

```http
Cache-Control: public, max-age=31536000, immutable
```

One year is the conventional maximum. A deploy publishes new file names, and the HTML that references them is what must be fresh.

**HTML pages and frequently changing API data** — reuse is welcome, but users must see changes promptly:

```http
Cache-Control: no-cache
ETag: "a1b2c3"
```

Every use triggers a cheap conditional request, which returns `304` when nothing changed. A variant for shared caches is `max-age=0, s-maxage=60, stale-while-revalidate=30`: browsers always check, the CDN serves for a minute and then refreshes in the background.

**Personal or sensitive data** — account pages, tokens, bank details:

```http
Cache-Control: private, no-store
```

`no-store` alone suffices; `private` is often added for caches that mishandle `no-store`.

> [!TIP] Cache busting
> Versioned URLs (`/app.3f9a1c.js`, `/v42/logo.png`) are the reliable way to invalidate long-cached content. Purging a CDN works for shared caches but cannot reach the copies already sitting in users' browsers. See [[c4-cache-invalidation]].

## ETag, Last-Modified & Conditional Requests {#c4-etag-last-modified}

When a cached response becomes stale, throwing it away and downloading the whole thing again is wasteful if the resource has not actually changed. **Conditional requests** let a cache ask the origin "send the body only if it differs from what I have". To ask that, the cache needs a **validator**: a value that identifies the version of the response it holds. HTTP has two.

### Validators

**`ETag`** (entity tag) is an opaque string the server assigns to a specific version of a representation, such as `ETag: "33a64df5"`. The server decides how to compute it — a hash of the body, a database row version, a revision number — and the only rule is that it must change when the representation changes. Note the double quotes: they are part of the value.

A **strong** ETag (`"33a64df5"`) promises the bytes are identical. A **weak** ETag, prefixed with `W/` (`W/"33a64df5"`), only promises the representations are semantically equivalent — for example, the same page with a different timestamp in its footer. Strong validators are required for range requests and for `If-Match`; weak ones are fine for cache revalidation. Some servers turn a strong ETag into a weak one when they compress the response, because the bytes are no longer the same.

**`Last-Modified`** is a date: `Last-Modified: Tue, 03 Nov 2026 10:15:00 GMT`. It is easy to produce from a file system or an `updated_at` column, but its one-second resolution cannot distinguish two changes within the same second, and it can mislead when clocks or restored backups move timestamps around. When both are present, `ETag` takes precedence.

### Conditional GET

When a cache revalidates, it sends the validator back in a request header:

- `If-None-Match: "33a64df5"` — "send the body only if your current ETag is not this one".
- `If-Modified-Since: Tue, 03 Nov 2026 10:15:00 GMT` — "send it only if it changed after this time".

If the resource is unchanged, the origin replies **`304 Not Modified`** with no body, plus headers such as the `ETag` and updated `Cache-Control`. The cache refreshes its stored metadata and serves its stored body. If the resource changed, the origin replies `200 OK` with the new body and new validator.

```mermaid title="Revalidation with ETag"
sequenceDiagram
    participant B as Browser cache
    participant O as Origin
    B->>O: GET /products/A1
    O-->>B: 200, ETag "0caf...", max-age=60, body 25 bytes
    Note over B: 60 s later the copy is stale
    B->>O: GET /products/A1, If-None-Match "0caf..."
    O-->>B: 304 Not Modified, no body
    Note over B: price changes on the server
    B->>O: GET /products/A1, If-None-Match "0caf..."
    O-->>B: 200, new ETag, new body
```

A `304` saves bandwidth and client parsing, but not necessarily server work: the origin still has to determine the current ETag. If computing it requires generating the whole response and hashing it, CPU is still spent; using a stored version number avoids that.

### Conditional writes: optimistic concurrency

Validators also prevent **lost updates**. Two editors load the same document (ETag `"v7"`). Each sends a `PUT` with `If-Match: "v7"`. The first succeeds and the document becomes `"v8"`. The second's precondition now fails, and the server answers **`412 Precondition Failed`** instead of silently overwriting the first edit. The client then reloads and merges. `If-Unmodified-Since` is the date-based equivalent, and `If-None-Match: *` on a `PUT` means "create only if nothing exists yet". This pattern is common with `PATCH` APIs ([[c4-http-methods]]), and it is the HTTP form of the optimistic locking that JPA does with `@Version`.

A third conditional header, `If-Range`, makes range requests safe when resuming downloads ([[c4-streaming-range]]).

## Public, Private, no-cache & no-store {#c4-cache-privacy}

Some caches serve one user; others serve everyone. A **private cache** belongs to a single user — the browser's HTTP cache. A **shared cache** stores responses for reuse by many users — a CDN edge, a reverse proxy, a corporate proxy. The danger is obvious once stated: a response containing Alice's account page, if stored in a shared cache under the URL `/account`, could be served to Bob. Four directives control where a response may live and when it may be reused, and two of them have names that mislead almost everyone.

**`public`** permits any cache, including shared ones, to store the response. Most responses to `GET` are already storable without it; its real effect is to override default restrictions, most importantly that shared caches must not store responses to requests carrying an `Authorization` header. Mark a response `public` only when it is genuinely the same for everyone.

**`private`** allows only private caches (the browser) to store the response. Shared caches must not. Use it for personalised but non-sensitive content where browser caching is welcome, such as a user's dashboard layout.

**`no-cache`** does **not** mean "do not cache". It means the response may be stored, but must be **revalidated with the origin before every reuse**. Combined with an ETag, it gives you always-up-to-date content with `304` savings. It is the right default for HTML documents.

**`no-store`** is the one that actually means "do not cache": no cache, private or shared, may store any part of the request or response. Use it for sensitive data — banking pages, one-time tokens, health records. Browsers may still keep a page in their back/forward cache (bfcache) for instant back-button navigation; historically `no-store` excluded pages from it, and Chrome has been experimenting with relaxing that, so treat bfcache behaviour as browser-specific (this lesson's examples were not run in a browser).

| Directive | Browser may store | Shared cache may store | Reuse without asking origin |
|---|---|---|---|
| `public, max-age=600` | Yes | Yes | Yes, for 10 minutes |
| `private, max-age=600` | Yes | No | Yes (browser), for 10 minutes |
| `no-cache` | Yes | Yes | No, always revalidate |
| `no-store` | No | No | Not applicable |

The directives combine. `private, no-cache` means "browser only, and check every time". `max-age=0, must-revalidate` behaves very much like `no-cache`.

### Where leaks come from

Real incidents rarely come from someone writing `public` on a profile page deliberately. They come from defaults and indirection:

- A CDN is configured to "cache everything" for a path prefix and overrides the origin's headers.
- A framework or reverse proxy adds `Cache-Control: public, max-age=…` globally, and a personalised endpoint inherits it.
- Personalisation depends on a cookie, but the response does not say so, so a shared cache stores the first user's version. Responses that set cookies (`Set-Cookie`) should never be stored in a shared cache; many CDNs refuse to cache them by default, but not all.
- **Web cache deception**: an attacker lures a victim to `/account/profile.css`; the application ignores the suffix and returns the account page, and a CDN configured to cache by file extension stores it publicly.

Spring Security, by default, adds `Cache-Control: no-cache, no-store, max-age=0, must-revalidate` (plus `Pragma` and `Expires`) to responses it protects, which is a safe baseline; endpoints that should be cached must opt out explicitly with their own headers.

> [!WARNING] Authorization does not make a response private
> Shared caches must not store a response to a request with `Authorization` unless the response explicitly allows it with `public`, `s-maxage` or `must-revalidate`. Adding any of those to an authenticated endpoint can expose it. Cookies have no such built-in protection at all.

## Vary & Cache-Key Correctness {#c4-vary}

A cache looks up stored responses by a **cache key**, by default the method plus the full URL. But one URL can produce different responses depending on request headers: JSON or XML depending on `Accept`, English or German depending on `Accept-Language`, gzip or Brotli depending on `Accept-Encoding`. If the key ignored those headers, a cache would serve a German page to an English speaker. The **`Vary`** response header fixes that by naming the request headers that the response depends on, so the cache adds their values to the key.

```http
HTTP/1.1 200 OK
Content-Type: text/html; charset=utf-8
Content-Language: de
Content-Encoding: br
Vary: Accept-Language, Accept-Encoding
```

A cache storing this response will reuse it only for later requests whose `Accept-Language` and `Accept-Encoding` values **match** those of the original request. A request with `Accept-Language: en` is a miss and goes to the origin, which produces and stores a separate entry.

### Getting it right

The rule is simple to state: **every request header that influences the response must be listed in `Vary`.** If a server negotiates on `Accept` but omits `Vary: Accept`, the representations collide under one key. If it decides based on a cookie but says nothing, personalised content can be shared — that is a privacy bug as much as a cache bug ([[c4-cache-privacy]]).

The opposite failure is fragmentation. Caches compare header values *as sent*, after only minor normalisation, and browsers send many variants: `Accept-Language: en-US,en;q=0.9` versus `en-GB,en;q=0.8,de;q=0.5`. `Vary: User-Agent` is the extreme case — there are thousands of distinct user-agent strings, so nearly every request is a miss and the cache is effectively disabled. `Vary: Cookie` does the same when cookies carry per-user ids or analytics values. `Vary: *` means "the response depends on things beyond the headers" and makes it effectively uncacheable for reuse.

Practical approaches:

- **Normalise at the edge.** CDNs often normalise `Accept-Encoding` to a few values (`br`, `gzip`, none) and can map `Accept-Language` or devices to a small set before using them in the key.
- **Move the variant into the URL.** `/de/products` and `/en/products` are separate URLs and need no `Vary`. This is why many sites put language in the path.
- **Custom cache keys.** CDNs let you define the key explicitly — include a particular cookie, ignore marketing query parameters such as `utm_source` — which is more precise than `Vary`, but it lives in CDN configuration rather than in HTTP, so the origin's headers no longer tell the whole story ([[c4-cdn]], [[c4-edge-cache]]).

`Vary` also affects private caches and conditional requests: a browser revalidating a stored variant sends its validator for that variant only. And CORS adds a common case: a server that echoes the request's `Origin` in `Access-Control-Allow-Origin` must send `Vary: Origin`, or a cache may serve a response authorised for one site to another ([[c4-cors]]).

## gzip, Brotli & Compression Trade-Offs {#c4-compression}

Text formats such as HTML, CSS, JavaScript and JSON are highly repetitive, and compressing them before sending typically shrinks them by 60–90%. HTTP handles this with **content codings**: the client lists the compression formats it can decode in `Accept-Encoding`, the server picks one, compresses the body, and labels the result with `Content-Encoding`.

```http
GET /app.js HTTP/1.1
Accept-Encoding: gzip, deflate, br, zstd

HTTP/1.1 200 OK
Content-Type: text/javascript
Content-Encoding: br
Vary: Accept-Encoding
```

`Content-Type` still describes the original data (JavaScript); `Content-Encoding` describes a transformation on top of it, which the client reverses before use. Because the choice depends on `Accept-Encoding`, the response must carry `Vary: Accept-Encoding` ([[c4-vary]]).

### The codings

| Coding | Notes |
|---|---|
| `gzip` | DEFLATE with a gzip wrapper (RFC 1952). Universally supported, fast, the safe default |
| `deflate` | Historically ambiguous between zlib-wrapped and raw DEFLATE; avoid |
| `br` (Brotli) | RFC 7932. Typically 15–25% smaller than gzip on text at comparable decode speed; browsers advertise it only over HTTPS |
| `zstd` (Zstandard) | RFC 8878, registered for HTTP in RFC 9659. Fast compression with Brotli-like ratios; supported in recent Chrome and Firefox versions |

The trade-off is CPU against bytes. Higher compression levels shrink output further but take longer: Brotli at its maximum level 11 is far too slow to run per request, but excellent for **pre-compressing** static files at build time (`app.js.br`, `app.js.gz`) that the server sends as-is. For dynamic responses, servers use moderate levels — gzip level around 5–6, Brotli around 4–6 — where the CPU cost is small.

### What to compress

Compress text: HTML, CSS, JavaScript, JSON, XML, SVG, and plain-text formats. Do **not** compress already-compressed formats — JPEG, PNG, WebP, MP4, ZIP, PDF in most cases — because the result barely shrinks and the CPU is wasted. Tiny responses (under about 1 KB) also gain little, since the format overhead and the TCP packet size dominate; nginx's `gzip_min_length` exists for this. Spring Boot's embedded server compression is off by default and is enabled with `server.compression.enabled=true`, with `mime-types` and `min-response-size` (2 KB by default) controlling what it applies to.

### Interactions to know

- **Caching.** A cache stores each encoding as a separate variant under `Vary: Accept-Encoding`. CDNs normalise the header so they keep only a few variants.
- **Content-Length and ranges.** After compression, the length is that of the compressed bytes, and range offsets would refer to compressed output. On-the-fly compressed responses are therefore usually sent chunked or with HTTP/2 framing, and range support is typically disabled for them.
- **ETags.** Compressed and uncompressed bytes differ, so a strong ETag cannot be shared; servers either use distinct ETags per encoding or weaken them (`W/`).
- **Security.** Compressing secrets together with attacker-controlled input, over TLS, can leak the secret through response sizes — the **BREACH** attack. Mitigations include not reflecting user input next to secrets such as CSRF tokens, masking tokens per response, or disabling compression for those responses ([[c4-encryption-transit]]).
- **Transfer-Encoding is different.** `Transfer-Encoding: gzip` is a hop-by-hop transfer coding that clients almost never support; content compression on the web is `Content-Encoding`.

Request bodies can be compressed too (`Content-Encoding: gzip` on a `POST`), but only when you know the server accepts it — there is no negotiation for requests, and an unsupported coding should be answered with `415`.

## Worked example: revalidation and compression in Java

The program starts a local server whose `/products/A1` endpoint computes an ETag from a hash of the body and answers `304` when the client's `If-None-Match` matches. The client fetches, revalidates, then revalidates again after the price changes. Finally it measures how much gzip shrinks a repetitive JSON payload.

```java title="ConditionalGetDemo.java"
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.GZIPOutputStream;

public class ConditionalGetDemo {
    static volatile String price = "{\"sku\":\"A1\",\"price\":1999}";

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/products/A1", ex -> {
            byte[] body = price.getBytes(StandardCharsets.UTF_8);
            String etag = "\"" + hash(body) + "\"";
            ex.getResponseHeaders().set("ETag", etag);
            ex.getResponseHeaders().set("Cache-Control", "max-age=60");
            String inm = ex.getRequestHeaders().getFirst("If-None-Match");
            if (etag.equals(inm)) {
                ex.sendResponseHeaders(304, -1);   // -1 = no body at all
            } else {
                ex.getResponseHeaders().set("Content-Type", "application/json");
                ex.sendResponseHeaders(200, body.length);
                ex.getResponseBody().write(body);
            }
            ex.close();
        });
        server.start();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort()
                + "/products/A1");
        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> first = client.send(HttpRequest.newBuilder(uri).build(),
                HttpResponse.BodyHandlers.ofString());
        String etag = first.headers().firstValue("ETag").orElseThrow();
        System.out.println("1st: " + first.statusCode() + " ETag " + etag
                + " body " + first.body().length() + " bytes");

        HttpRequest revalidate = HttpRequest.newBuilder(uri)
                .header("If-None-Match", etag).build();
        HttpResponse<String> second = client.send(revalidate,
                HttpResponse.BodyHandlers.ofString());
        System.out.println("2nd: " + second.statusCode()
                + " body " + second.body().length() + " bytes");

        price = "{\"sku\":\"A1\",\"price\":1799}";   // the resource changes
        HttpResponse<String> third = client.send(revalidate,
                HttpResponse.BodyHandlers.ofString());
        System.out.println("3rd: " + third.statusCode() + " new ETag "
                + third.headers().firstValue("ETag").orElseThrow());
        server.stop(0);

        String json = "{\"name\":\"widget\",\"tags\":[\"a\",\"b\"]},".repeat(200);
        byte[] raw = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream gz = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(gz)) {
            out.write(raw);
        }
        System.out.println("repetitive JSON: " + raw.length + " bytes, gzip: "
                + gz.size() + " bytes");
    }

    static String hash(byte[] body) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(body);
            return HexFormat.of().formatHex(d, 0, 8);   // first 8 bytes is plenty here
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
```

```output
1st: 200 ETag "0cafb1c6b08887aa" body 25 bytes
2nd: 304 body 0 bytes
3rd: 200 new ETag "f915eb01b5d3095b"
repetitive JSON: 7000 bytes, gzip: 92 bytes
```

The first request has no validator, so the server sends the full body with an ETag derived from its content — the same content always yields the same ETag, which is what makes it a valid validator across server restarts or several instances. The second request echoes the ETag in `If-None-Match`; it matches, so the server sends `304` with `-1` as the length, which in this API means "no body at all". The JDK `HttpClient` has no cache of its own, so it hands the `304` to the program as-is; a browser would instead serve its stored copy. After the price changes, the same conditional request no longer matches, so the server returns `200` with a new ETag.

The compression line shows an extreme case: 200 copies of the same object shrink from 7,000 to 92 bytes. Real JSON is less repetitive and typically compresses by 70–90%, not 98%. The program was compiled with `--release 21` and run on a desktop JDK; it opens a local socket, which an in-browser Java runner may not allow. The ETag values depend only on the body text, so they are reproducible.

## In real systems

**CDNs.** Edge caches honour `s-maxage` and `max-age`, often ignore or override directives according to configuration, and offer purge APIs, cache-key customisation and `stale-while-revalidate`/`stale-if-error` to absorb origin failures ([[c4-cdn]], [[d5-cdn-ttl-invalidation]]).

**Front-end builds.** Bundlers emit fingerprinted asset names; servers send them with one-year `immutable` caching and send `index.html` with `no-cache`. Deploys are then instant and safe: the new HTML references new asset URLs.

**Spring.** `ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5))).eTag(version)` sets headers explicitly, and `WebRequest.checkNotModified(etag)` returns `304` for you. `ShallowEtagHeaderFilter` computes ETags by hashing the response body — convenient, but it still runs the controller on every request, so it saves bandwidth, not server work.

**APIs.** Read-heavy public APIs (catalogues, configuration, exchange rates) benefit from `max-age` plus ETags. Write APIs use `If-Match` for optimistic concurrency and answer `412` on conflicts.

## Trade-offs and alternatives

Longer freshness means fewer requests and faster pages but slower propagation of changes; revalidation keeps content current at the cost of a round trip. Immutable versioned URLs give both, but only for content you can rename on change.

| Content | Directives | Why |
|---|---|---|
| Fingerprinted JS/CSS/images | `public, max-age=31536000, immutable` | URL changes with content |
| HTML entry pages | `no-cache` + ETag | Always current, `304` savings |
| Public API reads | `max-age=30, stale-while-revalidate=60` + ETag | Short freshness, smooth refresh |
| Personalised, non-sensitive | `private, max-age=60` or `private, no-cache` | Browser only |
| Sensitive | `no-store` | Never stored |

HTTP caching is not the only cache layer. Application caches (Redis, Caffeine) store computed data rather than responses and can be invalidated precisely by code; HTTP caches are free, standard and close to the user but are controlled only through headers and TTLs.

## Common mistakes

- **Reading `no-cache` as "do not store".** It means "revalidate every time". Use `no-store` for sensitive data.
- **Caching personalised responses publicly.** A global `public, max-age` rule or a CDN "cache everything" setting leaks user data. Mark personalised responses `private` or `no-store`.
- **Long `max-age` on unversioned URLs.** Users keep stale `/app.js` for days and nothing can reach their browsers. Version URLs, or use short lifetimes with ETags.
- **Missing `Vary` for negotiated content.** One representation is served to everyone. Conversely, `Vary: User-Agent` or `Vary: Cookie` destroys the hit rate.
- **ETags that differ per server instance.** ETags based on file inode or instance-specific timestamps make every request through a load balancer a miss. Derive them from content or a stored version.
- **Compressing images and archives.** Wasted CPU for no gain. Restrict compression to text media types.
- **Relying on heuristic freshness.** Without `Cache-Control`, caches guess from `Last-Modified`. Always send explicit directives.

## Interview perspective

**"How does HTTP caching work with ETags?"** The server sends `ETag` with the response; when stale, the cache sends `If-None-Match`; the server returns `304` with no body if unchanged, `200` with new content otherwise. Strong answers mention freshness first (no request at all while fresh) and that `304` saves bandwidth, not necessarily server CPU.

**"What is the difference between `no-cache` and `no-store`?"** `no-cache` may store but must revalidate before each reuse; `no-store` must never store. A follow-up is when to use `private` versus `no-store`.

**"How would you cache a single-page application?"** Fingerprinted assets with one-year `immutable`, `index.html` with `no-cache` and an ETag, API responses per endpoint.

**"A CDN served one user's account page to another. What went wrong?"** A shared cache stored a personalised response: missing `private`/`no-store`, a CDN override, personalisation by cookie without `Vary` or key configuration, or web cache deception. Fix headers at the origin and tighten CDN rules.

**"What does `Vary` do and what are its pitfalls?"** Adds request header values to the cache key; omitting it causes wrong representations, over-broad values fragment the cache.

## Practice

1. For each, write `Cache-Control` and say whether an ETag helps: a fingerprinted font file; `/api/exchange-rates` updated every minute; `/account/settings`; a password-reset page.
2. A response has `Cache-Control: max-age=300` and `Age: 240`. How long may a cache still serve it without revalidation? What if the response were `no-cache`?
3. Trace two editors updating `/docs/9` with `If-Match`. Write each request and response, including status codes and ETags.
4. A server returns French or English based on `Accept-Language` and gzip or Brotli based on `Accept-Encoding`. List the `Vary` header and estimate how many variants a CDN stores if it normalises encodings to three values and languages to two.
5. Modify `ConditionalGetDemo` to support `If-Modified-Since` using a stored `Last-Modified` time, and make `If-None-Match` take precedence.

```quiz
Q: A response carries `Cache-Control: no-cache` and an `ETag`. What does a browser do the next time the page is requested?
- [ ] Downloads the full page again without sending the ETag
- [ ] Uses its stored copy without contacting the server
- [x] Sends a conditional request with `If-None-Match` and uses its stored copy if the server answers `304`
- [ ] Nothing was stored, so it makes a normal request
> `no-cache` allows storing but requires revalidation before every reuse. With an ETag, that revalidation is a conditional request, and a `304` lets the browser reuse the stored body. `no-store` is the directive that forbids storing.
```

```quiz
Q: Which directive set keeps a personalised dashboard out of CDNs but allows the user's own browser to cache it for one minute?
- [ ] `public, max-age=60`
- [x] `private, max-age=60`
- [ ] `no-store`
- [ ] `s-maxage=60`
> `private` restricts storage to private caches such as the browser, and `max-age=60` sets freshness. `public` would allow shared caches, `no-store` forbids all storage, and `s-maxage` applies specifically to shared caches.
```

```quiz
Q: Two clients load a document with ETag `"v7"`. Client A saves with `PUT` and `If-Match: "v7"`, making it `"v8"`. Client B then saves with `If-Match: "v7"`. What should the server return to B?
- [ ] `200 OK`, overwriting A's change
- [ ] `304 Not Modified`
- [x] `412 Precondition Failed`
- [ ] `409 Conflict` is the only correct code
> The `If-Match` precondition is false because the current ETag is `"v8"`, and HTTP defines `412` for failed preconditions. Some APIs use `409` for application-level conflicts, but for a failed `If-Match` the standard answer is `412`. `304` applies to `GET`/`HEAD` with `If-None-Match`.
```

```quiz
Q: Why is `Vary: User-Agent` usually a bad idea on a CDN-cached page?
- [ ] Browsers do not send `User-Agent`
- [ ] It makes the response uncacheable by specification
- [x] User-agent strings vary so widely that almost every request gets its own cache entry, destroying the hit rate
- [ ] It leaks the user's identity
> The cache must match the exact header value, and there are thousands of distinct user-agent strings, so the cache fragments into tiny entries. Normalising devices into a few classes at the edge, or separate URLs, avoids it.
```

## Quick revision {#quick-revision}

- Caches: private (browser) vs shared (CDN, reverse proxy). Rules in RFC 9111, driven by response headers.
- Cache key = method + URL (with query) + headers named in `Vary`.
- Fresh while age < freshness lifetime (`s-maxage` for shared, then `max-age`, then `Expires`, then heuristic ~10% of time since `Last-Modified`).
- `no-cache` = store but revalidate every use; `no-store` = never store; `private` = browser only; `public` = any cache, overrides `Authorization` restriction.
- `immutable` for fingerprinted assets; `stale-while-revalidate` and `stale-if-error` smooth refreshes and outages; `must-revalidate` forbids serving stale.
- Validators: `ETag` (strong or `W/` weak, takes precedence) and `Last-Modified` (1-second resolution).
- Conditional GET: `If-None-Match` / `If-Modified-Since` → `304` (no body) or `200`. Conditional write: `If-Match` → `412` on mismatch (optimistic concurrency).
- Recipes: assets `public, max-age=31536000, immutable`; HTML `no-cache` + ETag; sensitive `no-store`.
- `Vary` must list every header that changes the response; avoid `User-Agent`/`Cookie`; send `Vary: Origin` when echoing CORS origins.
- Compression: `Accept-Encoding` → `Content-Encoding` (`gzip`, `br`, `zstd`) + `Vary: Accept-Encoding`; compress text only; pre-compress static files at high levels; beware BREACH.

## Key takeaways {#key-takeaways}

- Caching has two halves: freshness avoids requests entirely, and validation turns unavoidable requests into cheap `304` responses.
- `Cache-Control` directives are precise instructions; `no-cache` means "revalidate", and only `no-store` means "do not store".
- Shared caches are where privacy bugs happen, so personalised responses must be `private` or `no-store`, regardless of what defaults or CDNs do.
- ETags power both cache revalidation and safe concurrent updates with `If-Match`.
- `Vary` must describe every input to the response without fragmenting the cache, and compression adds one more such input.
