---
summary: Java gives you several layers for talking over a network — addresses and URIs, the built-in HttpClient, Spring's RestClient and WebClient, and below them blocking sockets, non-blocking NIO channels and Netty. You will learn what each layer does, how to configure timeouts, async calls and connection reuse correctly, and how to pick the right layer for a backend service.
difficulty: intermediate
minutes: 75
objectives:
  - Parse, build and resolve URIs correctly, and explain when URL and InetAddress are the right types
  - Send synchronous and asynchronous requests with java.net.http.HttpClient and handle their failures
  - Configure connect and request timeouts and explain what each one does and does not cover
  - Explain how HttpClient reuses connections over HTTP/1.1 and HTTP/2, and why one client should be shared
  - Choose between RestClient, WebClient and HTTP interfaces in a Spring Boot 3 service
  - Trace how a Selector-based server or a Netty event loop serves many connections with few threads
---

## Introduction

Almost every backend service is also a network client. An order service calls a payment provider, a search service calls an embedding API, a gateway forwards requests to a dozen upstreams. Each of those calls crosses a network that can be slow, can drop packets, and can refuse connections — and the code making the call decides whether such a failure costs one request or takes the whole service down.

Java has grown its networking support in layers over almost thirty years, and they are all still in use:

| Layer | Package / library | Since | You use it to |
|---|---|---|---|
| Addresses and identifiers | `java.net.URI`, `URL`, `InetAddress` | Java 1.0 / 1.4 | Name a resource or a host |
| Blocking sockets | `java.net.Socket`, `ServerSocket` | Java 1.0 | Read and write a TCP byte stream, one thread per connection |
| Non-blocking I/O (NIO) | `java.nio.channels` | Java 1.4 | Serve many connections from a few threads |
| HTTP client | `java.net.http.HttpClient` | Java 11 | Make HTTP/1.1 and HTTP/2 calls, sync or async |
| Spring HTTP clients | `RestClient`, `WebClient`, HTTP interfaces | Spring Framework 6.x | Call REST APIs with JSON mapping and Spring configuration |
| Network framework | Netty | third-party | Build high-performance servers and clients on an event loop |

The older layers are not obsolete; they are the foundation the newer ones are built on. `HttpClient` runs on NIO channels internally. Spring's `WebClient` usually runs on Reactor Netty, which runs on Netty, which runs on NIO. When a production call hangs, the explanation is usually in a lower layer than the code you wrote — so this lesson walks through all of them, top to bottom in importance and bottom to top in mechanism.

## Before you start

- **TCP and ports** — what a connection, a port and a socket are. See [[c4-tcp]] and [[c4-ports-sockets]].
- **HTTP basics** — requests, responses, status codes and headers. See [[c4-http]] and [[c4-http-message]].
- **Keep-alive and HTTP/2** — why reusing a connection matters and what multiplexing is. See [[c4-keep-alive]] and [[c4-http2]].
- **CompletableFuture** — chaining asynchronous stages with `thenApply` and `thenCompose`. See [[c3-completablefuture]].
- **DNS** — how a host name becomes an IP address. See [[c4-dns]].

## The intuition

Think of a phone call. You need to know *who* to call (an identifier such as a URI and a host name), you need a *number* the phone system understands (an IP address and a port), and you need a *line* that stays open while you talk (a TCP connection). A blocking socket is like a receptionist who handles exactly one call at a time and stares at the phone while the caller thinks. A Selector is a switchboard operator who watches a wall of lights and only picks up a line when it blinks. An HTTP client is a personal assistant who dials for you, keeps lines open for the next call to the same office, and hangs up if nobody answers in time.

The analogy stops working in one important place: a phone call is a conversation of whole sentences, while TCP delivers a stream of bytes with no message boundaries. Code reading from a socket can receive half a message or two messages in one read. Every layer above sockets — HTTP parsing, Netty decoders — exists partly to turn that byte stream back into messages.

## URI, URL & InetAddress {#c4-java-uri-url}

These three classes answer different questions. A **URI** (Uniform Resource Identifier) is a structured string that *names* a resource: `https://api.example.com:8443/v1/orders?status=open#top`. A **URL** (Uniform Resource Locator) is a URI that Java also knows how to *open* — the `java.net.URL` class carries a protocol handler that can create a connection. An **`InetAddress`** is an IP address, optionally paired with the host name it came from. Modern code uses `URI` for anything it builds, parses or compares, converts to `URL` only when an old API demands one, and meets `InetAddress` when it needs the actual network address.

### The parts of a URI

A URI has a fixed grammar defined by RFC 3986: `scheme://authority/path?query#fragment`, where the authority is `[user-info@]host[:port]`. `java.net.URI` parses a string into those parts and validates it:

```java title="UriDemo.java"
import java.net.*;
import java.nio.charset.StandardCharsets;

public class UriDemo {
    public static void main(String[] args) throws Exception {
        URI uri = URI.create("https://api.example.com:8443/v1/orders?status=open#top");
        System.out.println("scheme=" + uri.getScheme() + " host=" + uri.getHost()
                + " port=" + uri.getPort());
        System.out.println("path=" + uri.getPath() + " query=" + uri.getQuery()
                + " fragment=" + uri.getFragment());

        URI base = URI.create("https://api.example.com/v1/orders/");
        System.out.println(base.resolve("42/items"));
        System.out.println(base.resolve("../users"));
        System.out.println(URI.create("/a/./b/../c").normalize());

        // The multi-argument constructor quotes illegal characters for you.
        URI encoded = new URI("https", "example.com", "/search results", "q=café & tea", null);
        System.out.println(encoded.toASCIIString());
        System.out.println(URLEncoder.encode("café & tea", StandardCharsets.UTF_8));

        try {
            URI.create("https://example.com/a b");
        } catch (IllegalArgumentException e) {
            System.out.println("rejected: " + e.getMessage());
        }

        URL url = uri.toURL();            // URL is only for opening connections
        System.out.println("url.getDefaultPort()=" + url.getDefaultPort());

        InetAddress loop = InetAddress.getLoopbackAddress();
        System.out.println(loop + " loopback=" + loop.isLoopbackAddress());
        InetAddress literal = InetAddress.getByName("192.168.1.10"); // no DNS lookup
        System.out.println(literal.getHostAddress() + " siteLocal=" + literal.isSiteLocalAddress());
        InetAddress v6 = InetAddress.getByName("::1");
        System.out.println(v6.getClass().getSimpleName() + " " + v6.getHostAddress());
    }
}
```

```output
scheme=https host=api.example.com port=8443
path=/v1/orders query=status=open fragment=top
https://api.example.com/v1/orders/42/items
https://api.example.com/v1/users
/a/c
https://example.com/search%20results?q=caf%C3%A9%20&%20tea
caf%C3%A9+%26+tea
rejected: Illegal character in path at index 21: https://example.com/a b
url.getDefaultPort()=443
localhost/127.0.0.1 loopback=true
192.168.1.10 siteLocal=true
Inet6Address 0:0:0:0:0:0:0:1
```

Walk through it in order. `getPort()` returns `8443` because the string names a port; for `https://api.example.com/...` it would return `-1`, meaning "not specified", and the client applies the scheme's default (443). `resolve` follows the same rules a browser uses for relative links. The trailing slash on the base matters: `/v1/orders/` resolved with `42/items` gives `/v1/orders/42/items`, but without the slash, `/v1/orders` resolved with `42/items` would replace `orders` and give `/v1/42/items`. `normalize` removes `.` and `..` segments.

### Encoding: the part everyone gets wrong

A URI may only contain a limited set of ASCII characters; anything else must be **percent-encoded** as `%` followed by the hex value of each UTF-8 byte, so `é` becomes `%C3%A9`. `URI.create` refuses unencoded spaces, as the `rejected:` line shows. The multi-argument `URI` constructor encodes illegal characters in each component, but notice what it did with the query: the space became `%20`, while `&` was left alone, because `&` is legal in a query — it is the separator between parameters. If `café & tea` was meant to be a single value, the server now sees two parameters.

That is why **query parameter values should be encoded one by one** with `URLEncoder.encode(value, UTF_8)` before you join them with `&` and `=`. `URLEncoder` implements HTML form encoding, so it turns `&` into `%26` and a space into `+`. Servers treat `+` in a query as a space, but `+` in a *path* is a literal plus, so do not use `URLEncoder` for path segments. Spring's `UriComponentsBuilder` and the URI templates in `RestClient` (`.uri("/users/{id}", id)`) handle these rules per component, which is one reason to prefer them over string concatenation.

### Why `URL` is the wrong type for most work

`java.net.URL` predates `URI` and has two notorious problems. Its `equals` and `hashCode` resolve the host name through DNS, so putting URLs in a `HashSet` performs network lookups and two URLs for hosts that share an IP address compare equal. It also does little validation. Since Java 20 the `URL` constructors are deprecated; the recommended way to get one is `URI.create(...).toURL()`. Keep identifiers as `URI` and convert at the last moment.

### InetAddress and name resolution

`InetAddress.getByName(host)` turns a host name into an address. If you pass an IP literal such as `"192.168.1.10"` or `"::1"`, it only parses the string; if you pass a name, it performs a **blocking DNS lookup** using the operating system's resolver (since Java 18 the resolver is pluggable through `InetAddressResolverProvider`). `getAllByName` returns every address — a name often has several IPv4 and IPv6 addresses, and robust clients try them in turn. The result is subclassed as `Inet4Address` or `Inet6Address`.

The JVM caches lookups. Successful results are cached for 30 seconds by default when no security manager is installed, controlled by the `networkaddress.cache.ttl` security property; failed lookups are cached briefly too (`networkaddress.cache.negative.ttl`, 10 seconds by default). Long-running services that connect to hosts whose IPs change — cloud load balancers, blue-green deployments — need this cache to be short. Old guidance that "Java caches DNS forever" applies only when a security manager is installed. [[c4-dns-cache-ttl]] covers the wider caching picture.

> [!MISTAKE] Validating a URL by opening it
> Calling `new URL(s).openConnection()` or `InetAddress.getByName(host)` to "check" user input performs network I/O on untrusted data and can be abused to make your server probe internal hosts (server-side request forgery). Parse with `URI`, check the scheme and host against an allow-list, and only then connect.

## Java 11+ HttpClient {#c4-java-httpclient}

`java.net.http.HttpClient` is the HTTP client built into the JDK since Java 11 (JEP 321). Before it, Java offered only `HttpURLConnection`, a blocking, HTTP/1.1-only API with awkward error handling, which is why most projects pulled in Apache HttpClient or OkHttp. The new client supports HTTP/1.1 and HTTP/2, synchronous and asynchronous calls, WebSocket, and pluggable body handling — with no extra dependency.

The API has three immutable pieces, each made with a builder:

- **`HttpClient`** — holds configuration (version preference, connect timeout, redirect policy, proxy, TLS settings, executor) and the **connection pool**. It is thread-safe and meant to be created once and shared.
- **`HttpRequest`** — a URI, a method, headers, an optional body publisher and an optional per-request timeout.
- **`HttpResponse<T>`** — status code, headers, the HTTP version used, and a body of type `T` produced by a **`BodyHandler<T>`**.

### A complete, runnable example

The program below starts a tiny HTTP server inside the same JVM using the JDK's built-in `com.sun.net.httpserver` package, so you can run it with no network access. It then makes two synchronous calls, a call that times out, and three asynchronous calls.

```java title="ClientDemo.java"
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class ClientDemo {
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hello", ex -> {
            byte[] body = ("client port " + ex.getRemoteAddress().getPort())
                    .getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.createContext("/slow", ex -> {
            try { Thread.sleep(2000); } catch (InterruptedException ignored) { }
            ex.sendResponseHeaders(204, -1);
            ex.close();
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        // 1. Synchronous send: blocks the calling thread until headers + body arrive.
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/hello"))
                .header("Accept", "text/plain")
                .GET()
                .build();
        for (int i = 0; i < 2; i++) {
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            System.out.println(res.statusCode() + " " + res.version() + " " + res.body());
        }

        // 2. Request timeout: covers waiting for the response headers.
        HttpRequest slow = HttpRequest.newBuilder(URI.create(base + "/slow"))
                .timeout(Duration.ofMillis(500))
                .build();
        try {
            client.send(slow, HttpResponse.BodyHandlers.discarding());
        } catch (HttpTimeoutException e) {
            System.out.println("timed out: " + e.getMessage());
        }

        // 3. sendAsync: returns immediately with a CompletableFuture.
        List<CompletableFuture<Integer>> futures = List.of(1, 2, 3).stream()
                .map(n -> client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                        .thenApply(HttpResponse::statusCode))
                .toList();
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        System.out.println("async statuses: " + futures.stream().map(CompletableFuture::join).toList());

        server.stop(0);
        System.exit(0);
    }
}
```

```output
200 HTTP_1_1 client port 64383
200 HTTP_1_1 client port 64383
timed out: request timed out
async statuses: [200, 200, 200]
```

The port number is chosen by the operating system and will differ on your machine; what matters is that **both calls report the same client port**. The server saw the same TCP connection twice, which means the client kept the connection open after the first response and reused it. That is the connection pool at work, covered in its own section below.

A few details are worth slowing down for. Binding the server to port `0` asks the operating system for any free port, which keeps examples and tests from colliding. `res.version()` prints `HTTP_1_1` even though the client prefers HTTP/2 by default: over plain `http://` the client can only get HTTP/2 if the server accepts an upgrade, and this small server does not, so the client falls back. Over `https://` the version is negotiated during the TLS handshake through ALPN (Application-Layer Protocol Negotiation). The final `System.exit(0)` is there because the client's internal threads would otherwise keep the demo alive briefly; a server application never needs it.

### Body handlers and body publishers

A `BodyHandler` decides what to do with the response bytes. The common ones are `ofString()` (decode using the charset in `Content-Type`, UTF-8 if none), `ofByteArray()`, `ofFile(path)` (stream straight to disk), `ofInputStream()` (you read it yourself and must close it), `ofLines()` (a `Stream<String>`), and `discarding()`. The handler is given the status and headers *before* the body arrives, so you can write one that refuses to buffer a 500 MB error page. On the request side, `BodyPublishers.ofString`, `ofByteArray` and `ofFile` supply a body; for JSON you serialise first and add a `Content-Type: application/json` header yourself — the client has no built-in JSON mapping.

### Status codes are not exceptions

`send` throws only when no HTTP response arrives: `IOException` (connection refused, reset, TLS failure), `HttpTimeoutException` (a subclass of `IOException`), and `InterruptedException` if the waiting thread is interrupted. A `404` or `503` is a successful exchange from the client's point of view — you get an `HttpResponse` with that status. **Always check `statusCode()`** before trusting the body. This differs from Spring's `RestClient`, which throws for 4xx and 5xx by default.

### Defaults that surprise people

The default **redirect policy is `NEVER`**: a `301` comes back to you as a `301`. Set `.followRedirects(HttpClient.Redirect.NORMAL)` to follow redirects except from HTTPS to HTTP. There is **no default timeout** of any kind — a request to a server that accepts the connection and then never answers waits forever. And do not rely on the client to retry failed requests for you. Since **Java 21**, `HttpClient` implements `AutoCloseable` and has `shutdown()`, `shutdownNow()` and `awaitTermination()`, so a client you create for a bounded job can be closed with try-with-resources; a client shared by a whole application lives as long as the application.

## Connect, Request & Read Timeouts {#c4-httpclient-timeouts}

A **timeout** is the longest your code will wait for some step of a network call before giving up. Without timeouts, one slow dependency turns into threads that never come back, a full thread pool, and a service that stops answering everything — a slow upstream causes a total outage. Timeouts turn "hang forever" into "fail fast with an error you can handle".

An HTTP call has distinct phases, and each one can stall for a different reason:

| Phase | What can stall it | Who bounds it in `HttpClient` |
|---|---|---|
| DNS lookup | A slow or unreachable resolver | Nothing specific; it counts toward the connect phase |
| TCP connect | Host down, firewall dropping packets, full accept queue | `HttpClient.Builder.connectTimeout` |
| TLS handshake | Overloaded server, network loss | Treated as part of connecting |
| Waiting for response headers | Slow server, slow database behind it | `HttpRequest.Builder.timeout` |
| Reading the body | Server streaming slowly, huge payload | No dedicated setting |
| Waiting for a free connection | Pool saturated (other clients) | Not applicable — this client does not cap connections |

**Connect timeout** (`connectTimeout(Duration)` on the client builder) bounds establishing the connection. If it expires you get `HttpConnectTimeoutException`, a subclass of `HttpTimeoutException`. A sensible value is short — often 1–3 seconds inside a data center — because a healthy host accepts connections in milliseconds; a long connect usually means the host is gone.

**Request timeout** (`timeout(Duration)` on the request builder) is described in the Javadoc as the time to wait for the response. In the JDK implementation the timer stops once the **response headers** have arrived, so it bounds "time to first byte", not the full download. If it fires you get `HttpTimeoutException` with the message `request timed out`, as the example above showed after 500 ms against a server that slept for 2 seconds.

**Read timeout** is the setting people look for and do not find. Older clients — `HttpURLConnection.setReadTimeout`, Apache HttpClient's socket timeout, `SocketOptions.SO_TIMEOUT` on a raw `Socket` — bound the gap *between* two reads on the socket. `HttpClient` has no such setting. When you need a hard deadline on the whole exchange, including a slow body, use `sendAsync` and put a deadline on the future:

```java title="Deadline.java (fragment)"
HttpResponse<String> res = client
        .sendAsync(request, HttpResponse.BodyHandlers.ofString())
        .orTimeout(3, TimeUnit.SECONDS)   // whole exchange, including the body
        .join();                          // throws CompletionException wrapping TimeoutException
```

`orTimeout` (Java 9) completes the future exceptionally with `TimeoutException` when the deadline passes. Recent JDKs cancel the underlying exchange when the returned future is cancelled, but completing it with a timeout does not by itself guarantee the connection stops reading immediately, so treat the deadline as protecting *your caller*, not as freeing the socket instantly.

### Choosing values

Timeouts should come from the caller's budget, not from guesses. If your endpoint promises a response within 2 seconds and makes two sequential downstream calls, each call cannot have a 5-second timeout. A good starting point is to measure the upstream's p99 latency and set the request timeout a little above it, then make sure the sum along any call chain fits within the outermost deadline. When you retry, each attempt needs its own timeout and the total must still fit; [[c4-http-retries]] covers which requests are safe to retry at all.

> [!IMPORTANT] A timeout does not mean the server did nothing
> When a `POST /payments` times out, you do not know whether the payment happened — the server may have committed it and been slow only in replying. Retrying blindly can charge twice. Use idempotency keys or check status before retrying non-idempotent calls.

## sendAsync & CompletableFuture {#c4-httpclient-async}

`sendAsync` is the non-blocking form of `send`. Instead of waiting, it returns immediately with a `CompletableFuture<HttpResponse<T>>` that completes when the response (and body, for buffering handlers) has arrived, or completes exceptionally on failure. The calling thread is free to do other work — such as starting more requests.

The benefit is concurrency without one thread per in-flight call. Fetching ten independent resources with `send` in a loop takes the *sum* of their latencies; firing ten `sendAsync` calls and joining them takes roughly the *maximum*. The example earlier started three calls in one stream pipeline, waited for all of them with `CompletableFuture.allOf(...).join()`, and then read each result with `join()`, which no longer blocks because every future is complete.

### Composing calls

Because the result is a `CompletableFuture`, the full composition API from [[c3-completablefuture]] applies:

```java title="AsyncComposition.java (fragment)"
CompletableFuture<String> userName = client
        .sendAsync(userRequest, BodyHandlers.ofString())
        .thenApply(res -> {
            if (res.statusCode() != 200) {
                throw new IllegalStateException("user lookup failed: " + res.statusCode());
            }
            return res.body();                       // parse JSON here in real code
        })
        .thenCompose(user -> client.sendAsync(ordersRequestFor(user), BodyHandlers.ofString()))
        .thenApply(HttpResponse::body)
        .exceptionally(ex -> "fallback");           // ex is usually a CompletionException
```

`thenApply` transforms a result; `thenCompose` chains a call that itself returns a future (a dependent second request), avoiding a nested `CompletableFuture<CompletableFuture<...>>`. `exceptionally` or `handle` turns failure into a fallback. Exceptions arrive wrapped in `CompletionException`, so inspect `ex.getCause()` to tell a timeout from a connection refusal.

### Which thread runs your callbacks

By default the client uses an internal executor (a cached thread pool) for its own work and for completing futures. Dependent stages added with `thenApply` run on whatever thread completes the previous stage — possibly a client thread — or on the calling thread if the future was already complete when you attached the stage. Two consequences follow. First, never block inside a callback (no `join()`, no JDBC call), because you may be blocking one of the client's threads. Second, if callbacks do real work, use the `...Async` variants with your own executor, or give the client an executor with `HttpClient.newBuilder().executor(...)` so you control thread counts and naming.

### Async or virtual threads?

Since **Java 21**, virtual threads ([[c3-virtual-threads]]) make blocking calls cheap: a virtual thread blocked in `send` releases its carrier thread. Code like `executor.submit(() -> client.send(...))` with a virtual-thread-per-task executor gets the same concurrency as `sendAsync` while reading as plain sequential code with ordinary try/catch. Many teams now prefer that style for new code; `sendAsync` remains useful when you are already in a future-based or reactive pipeline, or when you need `orTimeout`-style deadlines on the whole exchange.

> [!MISTAKE] Fire and forget
> Calling `sendAsync(...)` and ignoring the returned future means exceptions vanish silently — nothing logs them. Always attach a handler (`whenComplete`, `exceptionally`) or join the future somewhere.

## Connection Reuse, HTTP/2 & Pooling {#c4-httpclient-pooling}

Opening a connection is expensive. A TCP handshake costs one round trip, and TLS 1.3 adds another (TLS 1.2 adds two) before the first byte of HTTP is sent. Across regions, a round trip can be 50–150 ms, so a fresh HTTPS connection per request can add a few hundred milliseconds of pure setup. **Connection reuse** — keeping a connection open and sending the next request on it — removes that cost. A **connection pool** is the bookkeeping that holds idle connections, keyed by destination, so later requests can borrow them.

### How HttpClient pools connections

Each `HttpClient` instance owns its own pool. For **HTTP/1.1**, a connection carries one request at a time. When a response has been fully read, the connection goes back into the pool for that origin (scheme, host and port); the next request to the same origin takes it instead of dialling. If several requests to the same origin are in flight at once, the client opens additional connections. The demo's two synchronous calls reported the same client port because the second one borrowed the connection the first had returned.

For **HTTP/2**, one connection per origin is normally enough: requests become independent **streams** multiplexed over that single connection ([[c4-http2-multiplexing]]). Ten concurrent `sendAsync` calls to an HTTP/2 server share one TCP connection, limited by the maximum number of concurrent streams the server advertises.

Idle connections do not live forever. The client closes HTTP/1.1 connections that have been idle longer than the keep-alive timeout, set by the system property `jdk.httpclient.keepalive.timeout` (seconds; the default differs between JDK versions). The pool size is controlled by `jdk.httpclient.connectionPoolSize`, which is unbounded by default. These are JVM-wide system properties, not per-client settings, and the client exposes **no "max connections per host" option** — if you must limit concurrency toward a fragile upstream, wrap calls with a `Semaphore` or use a client library that has a bounded pool (Apache HttpClient 5, Reactor Netty).

### The most common mistake: one client per request

```java title="Wrong.java (fragment)"
// Anti-pattern: every call builds a new client, and therefore a new empty pool.
HttpResponse<String> fetch(URI uri) throws Exception {
    HttpClient client = HttpClient.newHttpClient();
    return client.send(HttpRequest.newBuilder(uri).build(), BodyHandlers.ofString());
}
```

Every call pays the full TCP and TLS handshake, the old connections linger until garbage collection or keep-alive expiry, and each client spins up its own internal threads. Under load this shows up as high latency, many sockets in `TIME_WAIT`, and climbing thread counts. The fix is to **create one `HttpClient` per configuration and share it** — store it in a field, or register it as a Spring bean. It is thread-safe by design.

### When reuse goes wrong

A pooled connection can be closed by the other side while it sits idle — the server, a load balancer, or a NAT gateway may drop idle connections after 60 or 350 seconds. The next request on that connection then fails with a reset or "connection closed". Clients handle this by keeping their idle timeout *shorter* than every middlebox's, and by retrying idempotent requests that fail on a reused connection; check your JDK version before relying on any built-in retry. The second problem is **sticky load balancing**: with HTTP/2, one long-lived connection pins all of a client's traffic to one backend, so after scaling up, new instances get no load until connections are recycled. Servers commonly cap connection age or send `GOAWAY` to force rebalancing.

## RestClient, WebClient & HTTP Interfaces {#c4-spring-http-clients}

In a Spring application you rarely use `HttpClient` directly. Spring Framework provides higher-level clients that add URI templates, JSON (de)serialisation through the same Jackson `HttpMessageConverter`s used by your controllers, status-code error handling, and integration with Spring Boot's configuration, metrics and tracing. There are four you will meet, and choosing among them is a common design question.

| Client | Since | Style | Underlying HTTP library | Status |
|---|---|---|---|---|
| `RestTemplate` | Spring 3.0 | Blocking, template methods | Pluggable (`ClientHttpRequestFactory`) | Maintenance mode; prefer `RestClient` |
| `WebClient` | Spring 5.0 | Non-blocking, reactive (`Mono`/`Flux`) | Reactor Netty by default | Active; needs `spring-webflux` |
| `RestClient` | Spring 6.1 (Boot 3.2) | Blocking, fluent | Pluggable: JDK `HttpClient`, Apache, Jetty, Reactor Netty | Active; default choice for blocking code |
| HTTP interfaces (`@HttpExchange`) | Spring 6.0 | Declarative interface | Backed by `RestClient`, `WebClient` or `RestTemplate` | Active |

### RestClient

`RestClient` is the fluent, synchronous client introduced in Spring Framework 6.1. Spring Boot auto-configures a `RestClient.Builder` bean with the application's message converters, so you build a client from it:

```java title="WeatherClient.java (Spring Boot 3.2+, fragment)"
@Component
class WeatherClient {
    private final RestClient rest;

    WeatherClient(RestClient.Builder builder) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));   // becomes the request timeout
        this.rest = builder
                .baseUrl("https://weather.example.com")
                .requestFactory(factory)
                .build();
    }

    Forecast forecast(String city) {
        return rest.get()
                .uri("/v1/forecast/{city}", city)        // template variable is encoded
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        (req, res) -> { throw new CityNotFoundException(city); })
                .body(Forecast.class);                   // JSON -> record via Jackson
    }
}

record Forecast(String city, double tempC) { }
```

`retrieve()` throws a `RestClientResponseException` subclass for any 4xx or 5xx unless an `onStatus` handler deals with it first; `toEntity(...)` returns status and headers too. Notice that the JDK `HttpClient` from the earlier sections is still underneath — `JdkClientHttpRequestFactory` adapts it — so everything said about pooling and timeouts still applies: build the `RestClient` once and inject it. Spring Boot 3.4 and later can also configure the request factory and timeouts through `spring.http.client.*` properties; [[c6-http-clients]] covers Boot's configuration.

### WebClient

`WebClient` returns `Mono<T>` (zero or one value) and `Flux<T>` (a stream of values) from Project Reactor. Nothing happens until something subscribes. In a reactive application (Spring WebFlux) that subscription comes from the framework, and the request runs on a small number of Netty event-loop threads without ever blocking one:

```java title="WebClient usage (fragment)"
Mono<Forecast> forecast = webClient.get()
        .uri("/v1/forecast/{city}", city)
        .retrieve()
        .bodyToMono(Forecast.class)
        .timeout(Duration.ofSeconds(3));   // deadline on the whole reactive pipeline
```

Using `WebClient` inside a blocking Spring MVC application and calling `.block()` on every result works, but it pulls in the whole reactive stack to get behaviour `RestClient` gives directly. Choose `WebClient` when the application is already reactive, when you need streaming bodies (server-sent events), or when you fan out many concurrent calls and compose them with Reactor operators. [[c6-webmvc-vs-webflux]] discusses the wider choice.

### HTTP interfaces

An **HTTP interface** describes a remote API as a Java interface; Spring generates the implementation at runtime as a proxy:

```java title="HTTP interface (fragment)"
@HttpExchange("/v1")
interface WeatherApi {
    @GetExchange("/forecast/{city}")
    Forecast forecast(@PathVariable String city);
}

@Bean
WeatherApi weatherApi(RestClient.Builder builder) {
    RestClient rest = builder.baseUrl("https://weather.example.com").build();
    return HttpServiceProxyFactory
            .builderFor(RestClientAdapter.create(rest))
            .build()
            .createClient(WeatherApi.class);
}
```

Calling `weatherApi.forecast("oslo")` builds a `GET /v1/forecast/oslo`, sends it through the `RestClient`, and decodes the JSON. Methods may return `Mono`/`Flux` when backed by `WebClient`. The style is similar to Spring Cloud OpenFeign, without an extra dependency. Timeouts, error handling and pooling all come from the client you adapted, so the earlier sections still decide production behaviour. [[c6-http-service-clients]] shows how newer Spring Boot versions register these interfaces with less boilerplate.

## ServerSocket, Channels & Selectors {#c4-server-socket-nio}

Below HTTP, the JDK exposes TCP itself. There are two models: **blocking** sockets in `java.net`, where a read waits until bytes arrive, and **non-blocking** channels in `java.nio.channels`, where a read returns immediately with whatever is available — possibly nothing — and a **Selector** tells one thread which of many connections are ready.

### Blocking: one thread per connection

A `ServerSocket` listens on a port; `accept()` blocks until a client connects and returns a `Socket` for that connection, whose input and output streams block on read and write. The natural server shape is a loop that accepts and hands each socket to its own thread:

```java title="Blocking server shape (fragment)"
try (ServerSocket server = new ServerSocket(8080);
     ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
    while (true) {
        Socket socket = server.accept();          // blocks until a client connects
        pool.submit(() -> handle(socket));        // handle() reads/writes with blocking I/O
    }
}
```

The code is easy to read because each connection's logic is straight-line. Its historical cost was threads: a platform thread reserves a stack (often 1 MB of virtual memory) and is scheduled by the operating system, so 10,000 mostly idle connections meant 10,000 expensive threads. That cost is why NIO and Netty exist. **Since Java 21**, the executor above uses virtual threads, which park cheaply when blocked on socket I/O; thread-per-connection is viable again for many workloads, and the JDK's own socket classes were reimplemented (JEP 353, Java 13) to cooperate with them.

### Non-blocking: channels, buffers and a Selector

NIO replaces streams with three ideas. A **channel** (`ServerSocketChannel`, `SocketChannel`) is a connection that can be put in non-blocking mode. A **buffer** (`ByteBuffer`) is a fixed-size array with a position and limit; you read from a channel *into* a buffer and write *from* one. A **Selector** watches many registered channels and, when you call `select()`, blocks until at least one is ready for an operation you asked about — `OP_ACCEPT`, `OP_READ`, `OP_WRITE` or `OP_CONNECT`. Each registration is a `SelectionKey`, which can carry an **attachment** for per-connection state.

This program runs an echo server with one thread and a Selector, and two blocking clients on other threads:

```java title="SelectorEcho.java"
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

public class SelectorEcho {
    public static void main(String[] args) throws Exception {
        Selector selector = Selector.open();
        ServerSocketChannel server = ServerSocketChannel.open();
        server.bind(new InetSocketAddress("127.0.0.1", 0));
        server.configureBlocking(false);              // required before register()
        server.register(selector, SelectionKey.OP_ACCEPT);
        int port = ((InetSocketAddress) server.getLocalAddress()).getPort();

        // Two blocking clients on their own threads, so one server thread serves both.
        for (String name : new String[] {"alice", "bob"}) {
            Thread.ofPlatform().start(() -> {
                try (Socket s = new Socket("127.0.0.1", port);
                     var out = new PrintWriter(s.getOutputStream(), true);
                     var in = new BufferedReader(new InputStreamReader(s.getInputStream()))) {
                    out.println("hi from " + name);
                    System.out.println(name + " got: " + in.readLine());
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        }

        int echoed = 0;
        while (echoed < 2) {
            selector.select();                         // blocks until a channel is ready
            Iterator<SelectionKey> it = selector.selectedKeys().iterator();
            while (it.hasNext()) {
                SelectionKey key = it.next();
                it.remove();                           // the selector never removes keys itself
                if (key.isAcceptable()) {
                    SocketChannel ch = server.accept();
                    ch.configureBlocking(false);
                    ch.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(256));
                } else if (key.isReadable()) {
                    SocketChannel ch = (SocketChannel) key.channel();
                    ByteBuffer buf = (ByteBuffer) key.attachment();
                    if (ch.read(buf) == -1) { ch.close(); continue; }
                    if (buf.get(buf.position() - 1) == '\n') {   // a whole line has arrived
                        buf.flip();
                        String line = StandardCharsets.UTF_8.decode(buf).toString().trim();
                        ch.write(ByteBuffer.wrap(("echo: " + line + "\n").getBytes()));
                        buf.clear();
                        echoed++;
                    }
                }
            }
        }
        Thread.sleep(200);                              // let the clients print
        selector.close();
        server.close();
    }
}
```

```output
bob got: echo: hi from bob
alice got: echo: hi from alice
```

The order of the two lines depends on thread scheduling and can be either way round. Trace one connection. The server channel is registered for `OP_ACCEPT`. When alice connects, `select()` returns, the server's key is acceptable, and `accept()` returns a `SocketChannel` immediately (it would return `null` if no connection were pending). That channel is made non-blocking and registered for `OP_READ` with its own `ByteBuffer` attached. When her line arrives, `select()` returns again with her key readable; `read` copies the available bytes into her buffer. Because TCP has no message boundaries, the code checks whether the last byte is a newline before treating the line as complete — if only `hi fr` had arrived, it would wait for the next readiness event with the partial line kept in the attachment. `flip()` switches the buffer from writing mode to reading mode so the bytes can be decoded, and `clear()` resets it.

Two simplifications keep this short and must not be copied into production. `ch.write` on a non-blocking channel may write only part of the buffer when the socket's send buffer is full; real servers keep the unwritten remainder, register `OP_WRITE`, and finish when the channel becomes writable. And a 256-byte buffer would overflow on a long line. Handling partial reads, partial writes, buffer growth and back-pressure correctly is exactly the work Netty does for you.

```mermaid title="One thread, many connections"
sequenceDiagram
    participant A as alice
    participant B as bob
    participant S as Selector thread
    A->>S: connect
    B->>S: connect
    S->>S: select() returns OP_ACCEPT, accept both
    B->>S: "hi from bob\n"
    S->>S: select() returns bob readable, read, echo
    S-->>B: "echo: hi from bob"
    A->>S: "hi from alice\n"
    S->>S: select() returns alice readable, read, echo
    S-->>A: "echo: hi from alice"
```

Under the hood, `Selector` uses the operating system's readiness API: `epoll` on Linux, `kqueue` on macOS. Those APIs scale to tens of thousands of descriptors because the kernel reports only the ready ones instead of making the program poll every socket.

## Netty Event Loop & Channels {#c4-netty}

**Netty** is an open-source asynchronous networking framework for the JVM, built on NIO (and optionally on native `epoll`/`io_uring` transports). It powers the networking inside gRPC-Java, Reactor Netty and therefore Spring WebFlux and `WebClient`, Elasticsearch, Cassandra drivers, Vert.x and many proxies. You seldom write Netty code in a typical business service, but you will debug systems built on it, and its model explains why "do not block the event loop" is a rule in every reactive stack.

### The pieces

An **`EventLoop`** is a single thread running a loop like the Selector loop above: wait for readiness, run the I/O, run queued tasks, repeat. An **`EventLoopGroup`** is a pool of event loops. A server usually has two groups: a small **boss** group that accepts connections and a **worker** group that handles their I/O. Each accepted connection becomes a **`Channel`** and is assigned to exactly one event loop for its whole life, so all of that channel's events run on one thread in order — handlers need no locking for per-connection state.

Each channel has a **`ChannelPipeline`**, an ordered chain of **`ChannelHandler`**s. Inbound events (bytes read, connection active) flow from the head of the pipeline to the tail; outbound operations (write, close) flow back the other way. Typical handlers decode bytes into messages (`LineBasedFrameDecoder`, `HttpServerCodec`), apply timeouts (`IdleStateHandler`, `ReadTimeoutHandler`), and run business logic. Bytes are held in **`ByteBuf`**, Netty's buffer, which has separate read and write indices (no `flip()`) and is **reference counted**, so pooled direct memory can be reused; a handler that consumes a message without passing it on must `release()` it or memory leaks.

```java title="Netty echo server (Netty 4.1 API, fragment)"
EventLoopGroup boss = new NioEventLoopGroup(1);
EventLoopGroup workers = new NioEventLoopGroup();      // default: 2 x CPU cores
try {
    new ServerBootstrap()
        .group(boss, workers)
        .channel(NioServerSocketChannel.class)
        .childHandler(new ChannelInitializer<SocketChannel>() {
            @Override
            protected void initChannel(SocketChannel ch) {
                ch.pipeline().addLast(
                    new LineBasedFrameDecoder(1024),           // bytes -> one line per message
                    new StringDecoder(StandardCharsets.UTF_8),
                    new StringEncoder(StandardCharsets.UTF_8),
                    new SimpleChannelInboundHandler<String>() {
                        @Override
                        protected void channelRead0(ChannelHandlerContext ctx, String line) {
                            ctx.writeAndFlush("echo: " + line + "\n");
                        }
                    });
            }
        })
        .bind(8080).sync()
        .channel().closeFuture().sync();
} finally {
    boss.shutdownGracefully();
    workers.shutdownGracefully();
}
```

Compare it with `SelectorEcho`: `LineBasedFrameDecoder` does the "wait until a full line has arrived" logic and also rejects lines over 1024 bytes; `writeAndFlush` handles partial writes; `SimpleChannelInboundHandler` releases the message after `channelRead0`. Netty 4.2 introduced a new way to create groups (`new MultiThreadIoEventLoopGroup(NioIoHandler.newFactory())`) and deprecates `NioEventLoopGroup`, but the pipeline model is the same.

### Never block an event loop

One event loop serves hundreds or thousands of channels. If a handler calls a JDBC query, `Thread.sleep`, or `.block()` on a `Mono`, every other channel on that loop stops making progress until it returns — latency spikes for unrelated users and, in Spring WebFlux, `block()` on an event-loop thread throws an `IllegalStateException` precisely to stop this. Blocking work must be handed to a separate executor (Netty's `addLast(executorGroup, handler)` or Reactor's `publishOn(Schedulers.boundedElastic())`), and the result written back to the channel, which Netty dispatches onto the channel's own event loop.

## How it works internally

Putting the layers together, here is what happens when a Spring MVC service calls `restClient.get().uri("/v1/forecast/{city}", "oslo").retrieve().body(Forecast.class)` backed by the JDK client:

1. `RestClient` expands the template with encoding, producing `https://weather.example.com/v1/forecast/oslo`, and asks the request factory for a request.
2. The JDK `HttpClient` looks in its pool for an idle connection to `https://weather.example.com:443`. On a miss it resolves the host through `InetAddress` (and the JVM DNS cache), opens a non-blocking `SocketChannel`, and runs the TCP and TLS handshakes under the connect timeout, negotiating HTTP/2 or HTTP/1.1 through ALPN.
3. The request is written; the client's internal selector thread waits for readiness on the channel while the request timeout runs.
4. Response headers arrive and the timer stops. The body handler reads the body; the connection returns to the pool (HTTP/1.1) or the stream closes on the shared connection (HTTP/2).
5. `RestClient` checks the status, then a Jackson message converter turns the JSON into a `Forecast`.

The calling thread blocked during steps 2–4. With platform threads under Tomcat, that thread is one of a fixed pool (200 by default in Spring Boot); with virtual threads enabled in Spring Boot 3.2+ (`spring.threads.virtual.enabled=true`), the block is cheap. With `WebClient` on WebFlux, no thread blocks at all — Reactor Netty's event loop handles readiness and the pipeline resumes when bytes arrive.

## In real systems

- **One configured client per upstream.** Services typically define a bean per dependency (payments, search, identity) with its own base URL, timeouts and authentication interceptor, built once at startup.
- **Timeouts plus resilience.** Timeouts are combined with retries with backoff for idempotent calls, circuit breakers to stop calling a failing upstream, and bulkheads (bounded concurrency) so one slow dependency cannot use every thread. Libraries such as Resilience4j wrap the client call.
- **Observability.** Spring Boot instruments `RestClient` and `WebClient` built from the auto-configured builders with Micrometer, recording latency per URI template and propagating trace headers. Hand-built `HttpClient` calls get none of this unless you add it.
- **Gateways and proxies on Netty.** Spring Cloud Gateway runs on WebFlux and Reactor Netty; many high-traffic proxies and RPC frameworks use Netty directly, because event loops hold tens of thousands of idle keep-alive connections cheaply.

## Trade-offs and alternatives

| Need | Good choice | Why |
|---|---|---|
| Spring MVC service calling REST APIs | `RestClient` (or an HTTP interface over it) | Blocking, simple, Spring-integrated; pair with virtual threads for concurrency |
| Reactive (WebFlux) service, streaming, large fan-out | `WebClient` | Never blocks event loops; Reactor operators for composition |
| Library or tool without Spring | JDK `HttpClient` | No dependency, HTTP/2, async |
| Hard limit on connections per host, rich pool tuning | Apache HttpClient 5 (via `HttpComponentsClientHttpRequestFactory`) | Explicit max-per-route and total limits |
| Custom TCP protocol, very many connections | Netty | Mature pipeline, buffer pooling, native transports |
| Simple TCP server on Java 21+ | `ServerSocket` + virtual threads | Straight-line code, now cheap per connection |

The JDK client's main gaps are the missing read timeout and connection limits; Apache HttpClient and OkHttp have both, at the cost of a dependency. Raw NIO is rarely the right choice for application code: it is the mechanism to understand, while Netty is the tool to use.

## Common mistakes

**Creating a client per request.** Every new `HttpClient`, `RestClient` built on a new factory, or `WebClient` with a new connector starts with an empty pool. Build once, inject everywhere.

**No timeouts.** The JDK client, `RestTemplate` with default factories, and raw sockets all wait indefinitely by default. Set a connect timeout and a request timeout on every outbound call, and an overall deadline when bodies can be slow.

**Treating 4xx/5xx as success.** With the JDK client, an error status is an ordinary response. Check `statusCode()`; with Spring clients, decide deliberately what `onStatus` should do.

**String-concatenated URLs.** `"https://api/search?q=" + userInput` breaks on spaces, `&` and non-ASCII text and can inject extra parameters. Use URI templates or encode each value.

**Blocking an event loop.** Calling `.block()`, JDBC or `Thread.sleep` inside a Netty handler or a WebFlux pipeline stalls every connection on that thread. Offload blocking work.

**Assuming one `read` returns one message.** TCP is a byte stream. Frame messages with a delimiter or length prefix and accumulate partial reads.

**Forgetting to remove selected keys.** In a hand-written Selector loop, skipping `it.remove()` means the same key is processed again on the next iteration, typically causing a `null` from `accept()` or a spin.

## Interview perspective

**"What timeouts would you configure on an HTTP client, and why?"** Name the phases: connect (short, host reachability), time to response headers, and between-reads or overall deadline for the body; mention that the JDK client lacks a read timeout and that `orTimeout` bounds the whole exchange. Strong answers derive values from latency percentiles and the caller's own deadline, and mention that a timed-out non-idempotent request may still have succeeded.

**"Why should an HttpClient be shared?"** Because it owns the connection pool and threads; sharing reuses TCP and TLS connections. Follow-up: how does reuse differ between HTTP/1.1 and HTTP/2 (several pooled connections vs one multiplexed connection), and what goes wrong with long-lived connections (idle closes by load balancers, uneven load).

**"RestTemplate, RestClient or WebClient?"** `RestClient` for blocking code in Spring 6.1+, `WebClient` for reactive stacks and streaming; `RestTemplate` is in maintenance mode. A good follow-up answer notes that virtual threads narrow the gap for blocking clients.

**"How does a Selector let one thread handle thousands of connections?"** Non-blocking channels plus kernel readiness notification (`epoll`/`kqueue`); the thread only touches channels that are ready, keeping per-connection state in attachments. Follow-up: Netty's event-loop-per-channel model and why handlers must not block.

```quiz
Q: Two consecutive `client.send` calls to the same server report the same client port. What does that tell you?
- [ ] The server is using HTTP/2 multiplexing
- [x] The client reused the same pooled TCP connection for the second request
- [ ] The operating system always reuses the last port
- [ ] The request timeout was not set
> A client port identifies one TCP connection from the server's point of view, so the same port means the second request travelled on the connection the first one returned to the pool. The demo's response version was `HTTP_1_1`, so this is keep-alive reuse, not HTTP/2; the OS assigns a new ephemeral port for each new connection.
```

```quiz
Q: A request has `timeout(Duration.ofSeconds(2))`. The server sends headers after 100 ms and then streams the body for 30 seconds. What happens with the JDK HttpClient?
- [ ] An `HttpTimeoutException` is thrown after 2 seconds
- [ ] An `HttpConnectTimeoutException` is thrown
- [x] The call completes after about 30 seconds, because the request timeout stops once headers arrive
- [ ] The client retries the request on a new connection
> In the JDK implementation the request timeout bounds the wait for the response headers. A slow body is not covered; for a hard deadline on the whole exchange use `sendAsync(...).orTimeout(...)`. The connect timeout only applies while establishing the connection.
```

```quiz
Q: In a Netty server, a handler runs a 200 ms JDBC query inside `channelRead`. What is the main consequence?
- [ ] Netty automatically moves the handler to a worker pool
- [ ] Only that one connection is delayed
- [x] Every channel assigned to that event loop is stalled for 200 ms
- [ ] The JDBC driver fails because it is not allowed on Netty threads
> Each event loop is one thread serving many channels. Blocking it delays reads and writes for all of them. Netty does not move work automatically; you must register the handler with a separate `EventExecutorGroup` or hand the work to another executor.
```

## Practice

1. Modify `ClientDemo` so the client is created inside the loop. Run it and observe that the reported client ports now differ. Explain the cost difference in round trips for an HTTPS server 80 ms away.
2. Add a `/redirect` context to the demo server that returns `302` with a `Location: /hello` header. Show the response status with the default client, then with `Redirect.NORMAL`.
3. Write a method `URI search(String base, Map<String, String> params)` that encodes each value with `URLEncoder` and joins them. Test it with a value containing `&`, `=`, a space and `ü`.
4. Use `sendAsync` to call `/hello` 20 times with `orTimeout(1, SECONDS)` and collect how many succeeded. Then make the `/slow` handler part of the mix and count timeouts.
5. Extend `SelectorEcho` so it handles partial writes: keep unsent bytes in the attachment and register `OP_WRITE` until they are flushed.

## Quick revision {#quick-revision}

- `URI` names and parses (`resolve`, `normalize`, components); `URL` opens connections — its `equals`/`hashCode` do DNS, constructors deprecated since Java 20; use `URI.create(s).toURL()`.
- Encode query values individually with `URLEncoder.encode(v, UTF_8)` (space to `+`, `&` to `%26`); not for path segments. `URI.create` rejects spaces.
- `InetAddress.getByName` parses literals but does a blocking DNS lookup for names; JVM caches successes 30 s by default (no security manager), failures 10 s.
- JDK `HttpClient` (Java 11): immutable, thread-safe, owns pool and threads — create once and share. Prefers HTTP/2 (ALPN over TLS), falls back to 1.1. Redirects `NEVER` by default. `AutoCloseable` since Java 21.
- `send` throws only for I/O failures and timeouts; 4xx/5xx are normal responses — check `statusCode()`.
- Timeouts: `connectTimeout` on the client (`HttpConnectTimeoutException`); `timeout` on the request bounds waiting for headers (`HttpTimeoutException`); no read timeout — use `sendAsync(...).orTimeout(...)` for a whole-exchange deadline. No defaults: unset means wait forever.
- `sendAsync` returns `CompletableFuture`; compose with `thenApply`/`thenCompose`, handle `CompletionException`; do not block in callbacks. Virtual threads + `send` is an equivalent sequential style.
- Pooling: HTTP/1.1 keeps several connections per origin, one request each; HTTP/2 multiplexes streams over one connection. Pool tuned only by JVM properties; no per-host connection cap.
- Spring: `RestClient` (6.1, blocking, default choice), `WebClient` (reactive, Reactor Netty), HTTP interfaces (`@HttpExchange` + `HttpServiceProxyFactory`), `RestTemplate` maintenance mode.
- Blocking `ServerSocket`: thread per connection, viable again with virtual threads (Java 21). NIO: non-blocking channels + `ByteBuffer` + `Selector` (epoll/kqueue); remove selected keys; handle partial reads and writes.
- Netty: boss/worker `EventLoopGroup`s, one event loop per channel, `ChannelPipeline` of handlers, reference-counted `ByteBuf`; never block the event loop.

## Key takeaways {#key-takeaways}

- Keep identifiers as `URI`, encode each component properly, and treat `InetAddress` lookups as blocking network calls with a cache.
- An HTTP client is a long-lived object that owns connections; sharing it is what makes connection reuse, and therefore low latency, possible.
- Every outbound call needs explicit timeouts sized from the caller's deadline, and you must know which phase each timeout covers.
- Asynchronous calls and virtual threads both give concurrency without a platform thread per request; pick the style that matches the rest of your stack.
- In Spring, use `RestClient` for blocking code and `WebClient` for reactive code; both inherit pooling and timeout behaviour from the HTTP library underneath.
- Selectors and Netty event loops serve many connections with few threads, which only works if nothing running on those threads ever blocks.
