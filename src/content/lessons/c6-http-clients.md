---
summary: Almost every Spring Boot service calls other services over HTTP. You will learn the clients Spring offers (RestClient, WebClient, declarative @HttpExchange interfaces and the legacy RestTemplate), how to configure base URLs, headers, JSON conversion and timeouts, how to turn error statuses into meaningful exceptions, and how those calls show up in metrics and traces.
difficulty: intermediate
minutes: 75
objectives:
  - Choose between RestClient, WebClient, an @HttpExchange interface and RestTemplate for a given service
  - Configure a client with a base URL, default headers, message conversion and an explicit request factory
  - Explain the difference between connect, read and overall request timeouts, and set each one
  - Map upstream status codes to domain exceptions with onStatus instead of leaking HTTP details
  - Explain how Spring Boot records http.client.requests metrics and propagates trace context on outgoing calls
---

## Introduction

A modern backend rarely works alone. An order service asks a user service who the customer is, a payment provider whether the card was charged, and a shipping partner what the delivery estimate is. Each of those conversations is an **outbound HTTP call**: your application is now the *client*, and the other service is the server.

Writing such a call by hand means building a URL, setting headers, serialising a Java object to JSON, sending bytes over a socket, waiting, checking the status code, parsing JSON back into an object, and deciding what to do when something goes wrong. Every one of those steps has a way to fail, and the failure modes are the interesting part: the server is down, the server is up but very slow, the server answers `404` because the user really does not exist, or `503` because it is overloaded.

Spring gives you **HTTP clients** that handle the plumbing so your code can say what it means: "GET `/users/{id}` and give me a `User`". This lesson covers the four you will meet:

| Client | Since | Style | Use it for |
|---|---|---|---|
| `RestClient` | Spring Framework 6.1 (Boot 3.2) | Synchronous, fluent | The default for new Spring MVC code |
| `WebClient` | Spring Framework 5.0 | Reactive, fluent | WebFlux applications and streaming |
| `@HttpExchange` interfaces | Spring Framework 6.0 | Declarative (an annotated interface) | Typed clients for a service you call often |
| `RestTemplate` | Spring Framework 3.0 | Synchronous, template methods | Existing code only |

After the clients themselves, the lesson covers the production concerns that decide whether an integration is robust: configuration, timeouts, error mapping and observability.

## Before you start

- [[c4-http]] — methods, status codes and headers; a client is only a convenient way to produce and read HTTP messages.
- [[c4-java-httpclient]] — the JDK's own `java.net.http.HttpClient`, which Spring can use underneath.
- [[c4-spring-http-clients]] — the networking-track overview of the same clients, if you want a shorter first pass.
- [[c6-auto-configuration]] — Spring Boot provides pre-configured client *builders*; knowing how auto-configuration backs off explains why.
- [[c6-exception-handling]] — the server side of error responses, including Problem Details, which you will now be parsing.

## The intuition

Think of an HTTP client as a **courier desk** in your office. You hand over a parcel (the request body), an address (the URL) and instructions (headers). The desk knows how to wrap the parcel (serialisation), which delivery company to use (the underlying HTTP library), and how long to wait at the door before giving up (timeouts). When the courier returns, the desk unwraps the reply for you (deserialisation) and, if the reply is "nobody by that name lives here", tells you so in your own words instead of handing you a crumpled delivery slip.

The analogy has one limit worth stating: a courier desk handles one parcel at a time per clerk, which matches the *blocking* clients (`RestClient`, `RestTemplate`), where the calling thread waits for the answer. A reactive client (`WebClient`) works more like a dispatch board: you post the job and get notified later, and no clerk stands idle in the meantime.

## The layers of a Spring HTTP client

Every Spring client is built from the same layers, and most configuration questions are really "which layer does this belong to?".

```mermaid title="What happens when RestClient sends a request"
flowchart TD
    A["Your code: restClient.get().uri(...).retrieve().body(User.class)"] --> B["Interceptors (auth headers, logging)"]
    B --> C["HttpMessageConverters: Java object to bytes"]
    C --> D["ClientHttpRequestFactory: JDK, Apache, Jetty or Reactor Netty"]
    D --> E["Network: connect, send, wait"]
    E --> F["Status handlers: onStatus or default error handler"]
    F --> G["HttpMessageConverters: bytes to User"]
    G --> H["Observation: metric and trace span recorded"]
```

The **fluent API** is what you call. **Interceptors** see every request and can add headers or log. **Message converters** (`HttpMessageConverter` implementations, usually Jackson for JSON) turn objects into bytes and back. The **request factory** (`ClientHttpRequestFactory`) is the actual transport: Spring does not open sockets itself but delegates to an HTTP library, and that library is where connection pools and timeouts live. **Status handlers** decide whether a response is an error. An **observation** wraps the whole exchange for metrics and tracing.

## RestClient {#c6-restclient}

`RestClient` is Spring's **synchronous, fluent HTTP client**, introduced in Spring Framework 6.1 (Spring Boot 3.2). "Synchronous" means the thread that calls it waits until the response has arrived; "fluent" means you build each request by chaining method calls that read like a sentence. It is the recommended client for new code in Spring MVC applications, and it replaces `RestTemplate` for that role.

### Creating one

You can create a client directly, but in a Boot application you normally inject the auto-configured **`RestClient.Builder`** and build a client per remote service:

```java title="UserClient.java"
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("https://users.internal.example.com")
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public User findUser(long id) {
        return restClient.get()
                .uri("/users/{id}", id)          // template + variable, encoded for you
                .retrieve()
                .body(User.class);               // JSON -> User via Jackson
    }

    public record User(long id, String name) {}
}
```

This is a fragment of a Spring Boot application with `spring-boot-starter-web` on the classpath; it needs a running server to call, so no output is shown. Read it from the bottom up. `body(User.class)` asks the message converters to turn the JSON response into a `User` record. `retrieve()` says "I want the default response handling", which includes throwing an exception for `4xx` and `5xx` statuses. `uri("/users/{id}", id)` expands a **URI template**: Spring substitutes and percent-encodes the variable, so an id containing unusual characters cannot break the URL. Keeping the template (rather than concatenating `"/users/" + id`) also matters for metrics, as the [[c6-client-observation|observation section]] explains.

Why inject the builder instead of calling `RestClient.create()`? The Boot-provided builder is pre-configured with the application's message converters (the same Jackson `ObjectMapper` settings your controllers use), the observation registry, and any `RestClientCustomizer` beans. `RestClient.create()` gives you a bare client with none of that. Boot defines the builder as a **prototype-scoped** bean, so each injection point gets its own copy, and setting a base URL for the user client cannot leak into the payment client.

### Request bodies and other methods

```java title="Creating an order (fragment)"
Order created = restClient.post()
        .uri("/orders")
        .contentType(MediaType.APPLICATION_JSON)
        .body(new CreateOrder(customerId, items))   // serialised to JSON
        .retrieve()
        .body(Order.class);
```

`body(...)` on the request side picks a converter based on the object type and the content type. For responses you have several choices after `retrieve()`:

| Method | Returns | When to use it |
|---|---|---|
| `body(User.class)` | The body only | Most calls |
| `body(new ParameterizedTypeReference<List<User>>() {})` | A generic type | Lists and other generics, because `List<User>.class` does not exist in Java |
| `toEntity(User.class)` | `ResponseEntity<User>`: status, headers and body | You need a header such as `Location` or `ETag` |
| `toBodilessEntity()` | `ResponseEntity<Void>` | `DELETE` or `204 No Content` responses |

The generic-type row trips up many beginners. Because of type erasure, `body(List.class)` would give you a list of `LinkedHashMap` objects, not users; the anonymous `ParameterizedTypeReference` subclass captures the full generic type so Jackson knows what to build.

### exchange: full control

`retrieve()` is opinionated. When you need to inspect the raw response yourself, use `exchange`:

```java title="exchange (fragment)"
User user = restClient.get()
        .uri("/users/{id}", id)
        .exchange((request, response) -> {
            if (response.getStatusCode().value() == 404) {
                return null;                              // absence is a normal answer here
            }
            return response.bodyTo(User.class);
        });
```

With `exchange`, **no default status handling runs**: a `500` will not throw unless you make it. That is the point, and also the danger; use it only when the response handling really is custom.

### Migrating from RestTemplate

`RestClient.create(restTemplate)` and `RestClient.builder(restTemplate)` build a `RestClient` that reuses an existing `RestTemplate`'s request factory, interceptors and converters. That lets a team move call sites one at a time. See [[c6-resttemplate-legacy|RestTemplate (Legacy)]] for the old API.

> [!TIP] One client per remote service
> Build a separate `RestClient` (or a separate `@HttpExchange` interface) for each remote service, each with its own base URL, timeouts and error mapping. A single shared client "for everything" forces one set of timeouts on a fast internal service and a slow third-party API alike.

## WebClient {#c6-webclient}

`WebClient` is Spring's **reactive, non-blocking HTTP client**, part of the `spring-webflux` module since Spring Framework 5.0. Instead of returning a `User`, it returns a `Mono<User>`: a description of a value that will arrive later. Nothing is sent until something **subscribes** to that `Mono`, and while the request is in flight no thread is blocked waiting for it.

```java title="Reactive user client (fragment)"
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

public class ReactiveUserClient {
    private final WebClient webClient;

    public ReactiveUserClient(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("https://users.internal.example.com").build();
    }

    public Mono<User> findUser(long id) {
        return webClient.get()
                .uri("/users/{id}", id)
                .retrieve()
                .bodyToMono(User.class);
    }
}
```

The shape is deliberately close to `RestClient` (`RestClient` was designed later and borrowed this fluent style), but the result type changes everything. `bodyToMono` returns immediately; the call happens when a WebFlux controller returns that `Mono` and the framework subscribes, or when you combine it with other reactive operations. `bodyToFlux` returns a `Flux`, a stream of many values, which is how `WebClient` handles streaming responses such as Server-Sent Events.

### Why it exists

A blocking client holds one thread per in-flight request. If a service makes 2,000 concurrent calls to a slow upstream that takes 2 seconds, a blocking design needs about 2,000 threads. A reactive client running on Reactor Netty handles them on a handful of **event-loop threads**, because a thread is only busy while there is work to do, not while waiting. That is the core reason `WebClient` exists, and it pays off when the rest of the application is reactive too ([[c6-webmvc-vs-webflux]]).

It also makes **fan-out** natural:

```java title="Two calls in parallel (fragment)"
Mono<User> user = userClient.findUser(id);
Mono<List<Order>> orders = orderClient.recentOrders(id);
Mono<Profile> profile = Mono.zip(user, orders)
        .map(t -> new Profile(t.getT1(), t.getT2()));
```

`Mono.zip` subscribes to both and combines them when both have arrived, so the total time is roughly the slower call, not the sum.

### Using WebClient in a blocking application

Before `RestClient` existed, many Spring MVC applications added WebFlux only to use `WebClient`, and ended every call with `.block()`. That works, but it brings Reactor and Netty into a servlet app to get behaviour `RestClient` now offers directly. Calling `block()` on a Reactor Netty event-loop thread (inside a reactive pipeline) is worse: Reactor throws `IllegalStateException` saying blocking is not supported in that thread, because blocking an event loop would stall every connection it serves.

Since Java 21, **virtual threads** ([[c6-virtual-threads-boot]]) weaken the scalability argument further: a blocking `RestClient` call on a virtual thread does not pin an operating-system thread while waiting. `WebClient` remains the right tool when the application is reactive end to end or needs streaming and backpressure.

## HTTP Service Clients & @HttpExchange {#c6-http-service-clients}

An **HTTP service client** (also called an HTTP interface client) lets you describe a remote API as a Java interface with annotations, and have Spring generate the implementation. Introduced in Spring Framework 6.0, it is the Spring equivalent of OpenFeign: you write *what* the API looks like, and Spring writes the code that calls it.

```java title="UserApi.java"
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange("/users")
public interface UserApi {

    @GetExchange("/{id}")
    User getUser(@PathVariable long id);

    @PostExchange
    User create(@RequestBody NewUser user);
}
```

`@HttpExchange("/users")` on the interface sets a path prefix; `@GetExchange`, `@PostExchange`, `@PutExchange`, `@PatchExchange` and `@DeleteExchange` are shortcuts for each method. Parameters reuse the annotations you already know from controllers: `@PathVariable`, `@RequestParam`, `@RequestHeader`, `@RequestBody`. Return types can be a plain body (`User`), `ResponseEntity<User>`, `void`, or, when backed by `WebClient`, `Mono<User>` and `Flux<User>`.

### Wiring it up

The interface is just a description. A **`HttpServiceProxyFactory`** creates a proxy implementing it, and an **adapter** tells the factory which real client to send requests through:

```java title="ClientConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class ClientConfig {

    @Bean
    UserApi userApi(RestClient.Builder builder) {
        RestClient restClient = builder
                .baseUrl("https://users.internal.example.com")
                .build();
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(restClient))
                .build();
        return factory.createClient(UserApi.class);
    }
}
```

When code calls `userApi.getUser(42)`, the proxy (a JDK dynamic proxy, the same mechanism as in [[c5-proxies]]) reads the annotations, builds the equivalent of `restClient.get().uri("/users/{id}", 42).retrieve().body(User.class)`, and runs it. Because the real work goes through the `RestClient` you built, **every setting on that client still applies**: base URL, headers, timeouts, status handlers and observations. The interface adds no networking of its own. `WebClientAdapter` and `RestTemplateAdapter` exist for the other two clients.

In Spring Framework 7 (Spring Boot 4), this wiring gets shorter: HTTP service *groups* can be registered with `@ImportHttpServices` and configured through properties, so the factory code above becomes boilerplate you no longer write. On Boot 3.x, write the `@Bean` method as shown.

### When to prefer an interface

An interface is worth it when you call the same API from many places: callers depend on `UserApi`, which is easy to stub in unit tests, and the API's shape is documented in one file. For a single one-off call, a direct `RestClient` call is simpler. The interface approach does not remove the need for error mapping; you still configure `defaultStatusHandler` on the underlying client (see [[c6-client-errors]]).

## RestTemplate (Legacy) {#c6-resttemplate-legacy}

`RestTemplate` is Spring's original **synchronous HTTP client**, available since Spring Framework 3.0. It uses the *template method* style common in older Spring APIs: one overloaded method per combination of HTTP verb and result type, such as `getForObject`, `postForEntity` and the general-purpose `exchange`.

```java title="RestTemplate (fragment)"
RestTemplate restTemplate = restTemplateBuilder
        .rootUri("https://users.internal.example.com")
        .build();

User user = restTemplate.getForObject("/users/{id}", User.class, 42);

ResponseEntity<List<User>> all = restTemplate.exchange(
        "/users", HttpMethod.GET, null,
        new ParameterizedTypeReference<List<User>>() {});
```

It works and it is still everywhere in existing code bases, so you need to read it fluently. But it has been in **maintenance mode** since Spring Framework 5.0: it receives fixes, not new features. The reasons are visible in the snippet. The API has dozens of overloads, which makes options such as per-request headers awkward (you must build an `HttpEntity` and fall back to `exchange`). Its async sibling, `AsyncRestTemplate`, was removed in Spring Framework 6.0. The Spring team has announced plans to formally deprecate `RestTemplate` in a later Spring Framework 7.x release, so treat it as legacy.

Spring Boot auto-configures a **`RestTemplateBuilder`** (not a `RestTemplate`), for the same reason it provides `RestClient.Builder`: so each client gets the application's converters and observation support while keeping its own settings.

| Concept | `RestTemplate` | `RestClient` |
|---|---|---|
| Simple GET | `getForObject(url, User.class, id)` | `get().uri(url, id).retrieve().body(User.class)` |
| Response with headers | `getForEntity(...)` | `retrieve().toEntity(User.class)` |
| Error handling | One `ResponseErrorHandler` per template | `onStatus` per request, or `defaultStatusHandler` per client |
| Base URL | `RestTemplateBuilder.rootUri(...)` | `RestClient.Builder.baseUrl(...)` |
| Reuse existing setup | — | `RestClient.create(restTemplate)` |

**Migration is incremental.** Because `RestClient` can wrap an existing `RestTemplate`'s infrastructure, you can switch call sites one by one without changing timeouts or interceptors. New code should not introduce `RestTemplate`.

## Base URL, Headers & Message Conversion {#c6-client-configuration}

Client configuration is the set of decisions made **once per remote service** rather than on each call: where the service lives, which headers every request carries, how bodies are converted, and which HTTP library does the sending. Getting this into one place keeps call sites short and makes the integration's assumptions reviewable.

### Base URL from properties

Hard-coding `https://users.internal.example.com` breaks as soon as staging and production differ. Bind it from configuration ([[c6-configuration-properties]]):

```java title="UserServiceProperties.java"
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("clients.users")
public record UserServiceProperties(String baseUrl, Duration connectTimeout,
                                    Duration readTimeout) {}
```

```yaml title="application.yml"
clients:
  users:
    base-url: https://users.internal.example.com
    connect-timeout: 2s
    read-timeout: 3s
```

The record must be registered, for example with `@ConfigurationPropertiesScan` or `@EnableConfigurationProperties(UserServiceProperties.class)`. Then the client bean reads `props.baseUrl()`. A **base URL** is combined with each relative URI template: `baseUrl("https://host/api")` plus `uri("/users/{id}", 7)` gives `https://host/api/users/7`.

### Default headers and interceptors

`defaultHeader("Accept", "application/json")` adds a fixed header to every request. For values that change per request, such as an OAuth access token that expires, a **`ClientHttpRequestInterceptor`** is the right tool because it runs on every call:

```java title="Bearer token interceptor (fragment)"
RestClient client = builder
        .baseUrl(props.baseUrl())
        .requestInterceptor((request, body, execution) -> {
            request.getHeaders().setBearerAuth(tokenProvider.currentToken());
            return execution.execute(request, body);   // continue the chain
        })
        .build();
```

The interceptor receives the request, may change it, and must call `execution.execute` to pass it on; it can also inspect the response that comes back. Interceptors are where cross-cutting concerns go: authentication, adding an API key, logging. (Spring Security's OAuth2 client support provides a ready-made interceptor for client-credentials tokens.)

### Message conversion

**`HttpMessageConverter`** implementations translate between Java objects and HTTP bodies. The converter is chosen from the Java type and the `Content-Type` / `Accept` headers: with Jackson on the classpath, a `record` and `application/json` select `MappingJackson2HttpMessageConverter`. The Boot-provided builder uses the same converters, and therefore the same `ObjectMapper` configuration (`spring.jackson.*` properties, registered modules), as your controllers. That consistency is a common reason to inject the builder.

To customise conversion for one client only, use `messageConverters(converters -> ...)` on the builder. A typical case is an upstream that sends dates in an unusual format; changing the global `ObjectMapper` for one partner would silently change your own API.

> [!WARNING] Unknown JSON fields
> Spring Boot's auto-configured `ObjectMapper` disables `FAIL_ON_UNKNOWN_PROPERTIES`, so new fields added by the upstream are ignored rather than breaking deserialisation. A hand-built `new ObjectMapper()` keeps Jackson's default, which *fails* on unknown fields. Clients built from `RestClient.create()` with a custom mapper can therefore break when the other team adds a harmless field.

### Choosing the request factory

The **`ClientHttpRequestFactory`** is the transport underneath `RestClient` and `RestTemplate`. Spring ships factories for the JDK `HttpClient` (`JdkClientHttpRequestFactory`), Apache HttpClient 5, Jetty, Reactor Netty, and the old `HttpURLConnection` (`SimpleClientHttpRequestFactory`). Spring Boot picks one from what is on the classpath; from Boot 3.4 the detection order is Apache HttpClient 5, Jetty, Reactor Netty, the JDK client, then `HttpURLConnection`. The choice matters because connection pooling, HTTP/2 support and timeout semantics come from the library, not from Spring. You can set one explicitly with `builder.requestFactory(...)`, which the next section uses for timeouts.

## Connect, Read & Request Timeouts {#c6-client-timeouts}

A **timeout** is the longest a client will wait for some stage of an HTTP call before giving up with an exception. Without one, a call to a server that has stopped responding can wait for minutes or forever, and every thread that makes such a call is stuck with it. Under load, stuck threads exhaust the server's thread pool, and a slow dependency turns into a full outage of your service. Timeouts are therefore not tuning; they are a correctness requirement for any outbound call ([[c4-timeouts-retries-jitter]]).

There are three distinct timeouts, and confusing them is the usual bug.

| Timeout | What it bounds | Typical failure it catches |
|---|---|---|
| **Connect timeout** | Establishing the TCP connection (and, in most libraries, the TLS handshake) | Host down, wrong address, firewall dropping packets |
| **Read timeout** (socket timeout) | The gap *between* bytes while waiting for the response | Server accepted the request but stopped sending |
| **Request timeout** (overall) | The whole exchange, from start to last byte | Slow responses that trickle data and never trip a read timeout |

The subtle one is the read timeout. It usually limits **inactivity**, not total time. A server that sends one byte every 4 seconds will never trip a 5-second read timeout, even if the response takes ten minutes. If the caller has a deadline ("this page must render in 2 seconds"), only an overall request timeout enforces it.

### Seeing the difference in plain Java

The JDK `HttpClient` exposes both a connect timeout and a per-request overall timeout, which makes the distinction easy to demonstrate without Spring. This program starts a tiny local server with one slow endpoint:

```java title="ClientDemo.java"
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

public class ClientDemo {
    // A domain exception: callers should not have to know about HTTP status codes
    static class UserNotFoundException extends RuntimeException {
        UserNotFoundException(String id) { super("user " + id + " not found"); }
    }
    static class UpstreamException extends RuntimeException {
        UpstreamException(String msg) { super(msg); }
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/users/", ex -> {
            String id = ex.getRequestURI().getPath().substring("/users/".length());
            int status;
            String body;
            if (id.equals("42")) { status = 200; body = "{\"id\":42,\"name\":\"Ada\"}"; }
            else if (id.equals("slow")) {
                try { Thread.sleep(2000); } catch (InterruptedException e) { }
                status = 200; body = "{}";
            } else if (id.equals("boom")) { status = 503; body = "{\"title\":\"down\"}"; }
            else { status = 404; body = "{\"title\":\"Not Found\"}"; }
            byte[] bytes = body.getBytes();
            try {
                ex.sendResponseHeaders(status, bytes.length);
                ex.getResponseBody().write(bytes);
            } catch (java.io.IOException ignored) { } // client may have given up
            ex.close();
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))   // TCP connect only
                .build();

        for (String id : new String[] {"42", "7", "boom", "slow"}) {
            try {
                System.out.println(id + " -> " + fetchUser(client, base, id));
            } catch (UserNotFoundException | UpstreamException e) {
                System.out.println(id + " -> " + e.getClass().getSimpleName()
                        + ": " + e.getMessage());
            } catch (HttpTimeoutException e) {
                System.out.println(id + " -> timed out: " + e.getMessage());
            }
        }
        server.stop(0);
        System.exit(0);
    }

    static String fetchUser(HttpClient client, String base, String id) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/users/" + id))
                .header("Accept", "application/json")
                .timeout(Duration.ofMillis(500))          // whole response must arrive in time
                .build();
        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status == 404) throw new UserNotFoundException(id);
        if (status >= 500) throw new UpstreamException("user-service returned " + status);
        return response.body();
    }
}
```

```output
42 -> {"id":42,"name":"Ada"}
7 -> UserNotFoundException: user 7 not found
boom -> UpstreamException: user-service returned 503
slow -> timed out: request timed out
```

The connection to `slow` succeeds instantly (the server is local and listening), so the 1-second connect timeout is never involved. What fails is the 500 ms request timeout: the server sleeps 2 seconds before answering, and the client throws `HttpTimeoutException` after half a second. The `404` and `503` lines preview the next section: the client turns status codes into domain exceptions. (The browser runner may not allow opening a local server socket; the output above is from running it on a normal JDK 21.)

### Setting timeouts in Spring

Spring's request factories expose a connect timeout and a read timeout. With the JDK client:

```java title="Timeouts on a RestClient (fragment)"
import java.net.http.HttpClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

HttpClient jdk = HttpClient.newBuilder()
        .connectTimeout(props.connectTimeout())
        .build();
JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
factory.setReadTimeout(props.readTimeout());   // applied as the JDK per-request timeout

RestClient client = builder
        .baseUrl(props.baseUrl())
        .requestFactory(factory)
        .build();
```

For the JDK factory, Spring's "read timeout" is passed to the JDK as the per-request timeout, so it limits the time until the response arrives. For Apache HttpClient and `HttpURLConnection` it is a classic socket inactivity timeout. That is a concrete example of why the factory choice matters: the same setter means slightly different things depending on the library.

Spring Boot 3.4 added global defaults for blocking clients: `spring.http.client.connect-timeout` and `spring.http.client.read-timeout` apply to the request factory Boot builds for `RestClient.Builder` and `RestTemplateBuilder`. Per-service clients that need different values should still set their own factory, as above. Property names in this area changed again in Boot 4, so check the reference for your version.

For `WebClient`, timeouts are configured on Reactor Netty and on the reactive pipeline:

```java title="WebClient timeouts (fragment)"
HttpClient netty = reactor.netty.http.client.HttpClient.create()
        .option(io.netty.channel.ChannelOption.CONNECT_TIMEOUT_MILLIS, 2000)
        .responseTimeout(Duration.ofSeconds(3));   // time to receive the response
WebClient client = builder
        .clientConnector(new ReactorClientHttpConnector(netty))
        .build();

Mono<User> user = client.get().uri("/users/{id}", id)
        .retrieve().bodyToMono(User.class)
        .timeout(Duration.ofSeconds(2));           // overall deadline for this call
```

`Mono.timeout` is the reactive way to impose an overall deadline: it cancels the subscription, which closes the request, if no value arrives in time. For blocking clients, an overall deadline that spans retries is usually enforced one level up, for example with a Resilience4j `TimeLimiter` ([[c12-resilience4j]]).

### Choosing values

Start from the caller's budget, not from the upstream's typical latency. If your endpoint promises a response in 1 second and makes two sequential downstream calls, each call cannot have a 3-second timeout. A common approach: connect timeout of 1–2 seconds (connections either succeed quickly or not at all), read or response timeout a little above the upstream's p99 latency, and an overall deadline derived from your own Service Level Objective (SLO). Timeouts interact with retries: three retries with 3-second timeouts can take 9 seconds or more, so retry only idempotent calls, with backoff, inside an overall budget ([[c4-http-retries]]).

> [!MISTAKE] Assuming the defaults are safe
> The JDK `HttpClient` has no connect or request timeout unless you set one, and `HttpURLConnection` waits indefinitely by default. Spring does not add timeouts for you. An integration without explicit timeouts is a latent outage.

## Status Handling & Error Mapping {#c6-client-errors}

**Status handling** is how a client decides that a response is a failure and what exception to raise. **Error mapping** is the deliberate translation of those failures into exceptions that mean something in your domain. Together they decide whether the rest of your code deals with `UserNotFoundException` or with `HttpClientErrorException$NotFound: 404 Not Found: "{\"title\":...}"`.

### The defaults

With `retrieve()`, `RestClient` and `RestTemplate` treat any `4xx` or `5xx` status as an error. A `4xx` raises a subclass of `HttpClientErrorException` (`HttpClientErrorException.NotFound`, `.BadRequest`, `.Conflict` and so on), a `5xx` raises a subclass of `HttpServerErrorException`. Both extend `RestClientResponseException`, which gives you the status, headers and body (`getResponseBodyAsString()`). Failures where no response arrived at all, such as a refused connection or a timeout, raise `ResourceAccessException`, which wraps the underlying `IOException`. `WebClient` signals errors as `WebClientResponseException` (with the same per-status subclasses) and `WebClientRequestException`.

The distinction between "got an error response" and "got no response" matters for retries: a `ResourceAccessException` from a connect timeout is often safe to retry, a `400 Bad Request` never is.

### Mapping to domain exceptions

Letting `HttpClientErrorException.NotFound` escape from `UserClient` couples every caller to HTTP. Map it at the edge:

```java title="onStatus (fragment)"
public User findUser(long id) {
    return restClient.get()
            .uri("/users/{id}", id)
            .retrieve()
            .onStatus(status -> status.value() == 404, (request, response) -> {
                throw new UserNotFoundException(id);
            })
            .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                throw new UserServiceUnavailableException(response.getStatusCode());
            })
            .body(User.class);
}
```

Each `onStatus` takes a predicate and a handler. Handlers are checked in order before the default handler, and the first matching one wins; any status not matched (here, `400` or `409`) falls through to the default behaviour. In `RestClient` the handler throws directly. In `WebClient` the handler returns a `Mono<? extends Throwable>`, for example `response -> Mono.error(new UserNotFoundException(id))`, because nothing may block inside a reactive pipeline.

When every call to a service should map errors the same way, put the handler on the builder with **`defaultStatusHandler`**. This is also how you add error mapping to an `@HttpExchange` interface, since its methods have no `onStatus` of their own.

### Reading the upstream's error body

Many services return RFC 9457 Problem Details ([[c4-problem-details]]) on errors. Inside a handler you can parse it to keep useful detail:

```java title="Parsing Problem Details (fragment)"
.defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
    ProblemDetail problem = objectMapper.readValue(response.getBody(), ProblemDetail.class);
    throw new UpstreamException(response.getStatusCode(), problem.getDetail());
})
```

Be defensive here: an error body may be HTML from a proxy, empty, or truncated, so a parse failure in the handler should not hide the original status.

### What to do with each class of error

Map errors by **what the caller can do about them**:

| Upstream result | Usually means | Sensible mapping |
|---|---|---|
| `404` on a lookup | The thing does not exist | Domain "not found", or an empty `Optional` |
| `400` / `422` | Your request was wrong: a bug on your side | Log loudly; do not retry |
| `401` / `403` | Credentials or permissions are wrong | Configuration error; alert, do not retry |
| `409` | Conflict with current state | Domain conflict exception |
| `429` / `503` with `Retry-After` | Upstream is overloaded | Retry later with backoff, honouring the header |
| `500`, timeouts, connection refused | Upstream failure | "Dependency unavailable"; maybe retry idempotent calls; circuit breaker |

Finally, decide what *your* API returns. An upstream `404` for a referenced user may be a `404` for your client too, but an upstream `500` should not become your `500` with the upstream's body attached; it usually becomes a `502 Bad Gateway` or `503` with your own Problem Details, handled by your `@RestControllerAdvice` ([[c6-exception-handling]]). Never forward an upstream's error body verbatim to your caller: it can leak internal hostnames and stack traces.

## Client Observations & Context Propagation {#c6-client-observation}

A **client observation** is the record Spring keeps of each outgoing HTTP call: a timing metric, and, when tracing is enabled, a span in a distributed trace. **Context propagation** is the companion mechanism that carries the current trace identity onto the outgoing request (as a header) and across threads, so the downstream service's work joins the same trace. Together they answer the production question "which dependency made this request slow, and what happened inside it?".

### What Spring Boot records

Spring Framework instruments its clients with Micrometer's Observation API ([[c16-micrometer]]). Spring Boot connects that instrumentation to your registry automatically for clients **built from the auto-configured builders** (`RestClient.Builder`, `WebClient.Builder`, `RestTemplateBuilder`). Each call produces a timer named **`http.client.requests`** with tags (low-cardinality key values) such as:

| Tag | Example | Notes |
|---|---|---|
| `method` | `GET` | |
| `uri` | `/users/{id}` | The URI *template*, not the expanded URL |
| `status` | `200`, `404`, `CLIENT_ERROR` | `CLIENT_ERROR` when no response arrived |
| `outcome` | `SUCCESS`, `CLIENT_ERROR`, `SERVER_ERROR` | |
| `client.name` | `users.internal.example.com` | The target host |

With Actuator ([[c6-actuator]]) you can query it at `/actuator/metrics/http.client.requests`, or scrape it with Prometheus, and get latency percentiles and error rates per dependency and per endpoint.

The `uri` tag explains a rule from the [[c6-restclient|RestClient section]]: always pass a template with variables. `uri("/users/{id}", id)` records `/users/{id}` for every user. `uri("/users/" + id)` records `/users/1`, `/users/2`, ... as separate tag values, a **cardinality explosion** that inflates memory in your metrics registry and your monitoring bill. A client created with `RestClient.create()` or `new RestTemplate()` gets no observation at all unless you register an `ObservationRegistry` yourself, which is the quiet cost of bypassing the builder.

### Trace propagation

When Micrometer Tracing is on the classpath (with a bridge such as OpenTelemetry, see [[c6-micrometer-bridge]]), the same observation also creates a **client span** and injects the trace context into the outgoing request headers, by default the W3C `traceparent` header ([[c16-traceparent-baggage]]). The downstream service, if also instrumented, continues the trace, so a tracing backend shows one tree: your inbound request, the client span for the user-service call, and the user service's own server span beneath it.

```mermaid title="One trace across two services"
sequenceDiagram
    participant B as Browser
    participant O as order-service
    participant U as user-service
    B->>O: GET /orders/9
    Note over O: server span starts, trace id abc
    O->>U: GET /users/42 with traceparent abc
    Note over U: server span continues trace abc
    U-->>O: 200 user JSON
    O-->>B: 200 order JSON
```

### Context across threads

Tracing context is stored per thread, typically in `ThreadLocal`s. That works for a blocking `RestClient` call made on the request thread. It breaks when work moves to another thread: an `@Async` method or a pool thread does not inherit the context unless something copies it (covered in [[c6-task-context-propagation]]), and a reactive pipeline may hop between threads at every operator. For Reactor, Micrometer's context-propagation library bridges `ThreadLocal` values and the Reactor `Context`; in Spring Boot 3.2+ setting `spring.reactor.context-propagation=auto` enables automatic propagation, so trace ids and MDC values ([[c6-mdc-correlation]]) remain correct inside `WebClient` pipelines.

> [!NOTE] Custom tags
> To add a business-level tag, such as the remote partner name, provide a custom `ClientRequestObservationConvention`. Only add tags with a small, bounded set of values, for the cardinality reason above.

## In real systems

A typical Spring Boot service has one small package per dependency: a properties record, a configuration class that builds a `RestClient` with its base URL, timeouts and `defaultStatusHandler`, and either a thin client class or an `@HttpExchange` interface. Callers see only domain methods and domain exceptions. Around those calls sit resilience patterns, applied per dependency: a circuit breaker so a dead upstream fails fast ([[c12-circuit-breakers]]), retries with backoff only for idempotent requests, and bulkheads so one slow partner cannot consume every thread ([[c12-thread-pool-isolation]]).

Integration tests use `MockRestServiceServer` (for `RestClient` and `RestTemplate`) or a stub HTTP server such as WireMock to check that the client sends the right request and maps each status correctly. Dashboards are built from `http.client.requests`, alerting on rising error rates or p99 latency per `client.name`.

## Trade-offs and alternatives

`RestClient` is the simplest choice for servlet applications and, combined with virtual threads, scales well for most services. `WebClient` earns its complexity in reactive applications, for streaming, and for large fan-outs, but every line of code that touches it must stay non-blocking. `@HttpExchange` interfaces add a small layer of indirection that pays off for frequently used APIs and test isolation. OpenFeign (Spring Cloud OpenFeign) offers a similar declarative model; Spring Cloud now positions it as feature-complete and points to HTTP interfaces for new work. The JDK `HttpClient` alone is fine in libraries that should not depend on Spring, at the cost of writing your own conversion, error mapping and observation.

## Common mistakes

**No timeouts.** The default for most libraries is to wait indefinitely. Set connect and read timeouts on every client, and an overall deadline where the caller has one.

**String-concatenated URIs.** `uri("/users/" + id)` skips encoding (an id with `/` or spaces breaks the path) and explodes metric cardinality. Use templates.

**Bypassing the builder.** `RestClient.create()` or `new RestTemplate()` loses the app's Jackson configuration and observations. Inject the builder.

**Leaking HTTP exceptions.** Services catching `HttpClientErrorException.NotFound` in five places means HTTP details have spread through the codebase. Map once at the client.

**Retrying everything.** Retrying a non-idempotent `POST` after a read timeout can create two orders, because the first request may have succeeded. Retry only idempotent operations or use idempotency keys.

**Calling `block()` inside reactive code.** It throws on Netty event-loop threads and defeats the purpose elsewhere. In a servlet app, prefer `RestClient`.

**Forwarding upstream error bodies.** Passing the upstream's error JSON straight to your caller leaks internals and makes your API's contract depend on someone else's.

## Interview perspective

**"RestTemplate, RestClient or WebClient?"** A strong answer names the model first: `RestClient` for blocking MVC code (it is the modern replacement for `RestTemplate`, which is in maintenance mode), `WebClient` when the application is reactive or needs streaming. Mention that virtual threads make blocking clients scale far better than before.

**"What timeouts would you set and why?"** Distinguish connect, read and overall. Point out that a read timeout bounds inactivity, so only an overall deadline protects a latency budget, and that timeouts must be consistent with retries.

**"A downstream returns 404. What does your API return?"** It depends on meaning: if the missing resource is what the client asked for, `404`; if it is an internal dependency failing, `502` or `503`. The interviewer is checking that you map errors deliberately rather than passing them through.

**Follow-up: "How would you find which dependency is slow?"** Use the `http.client.requests` metric per `client.name` and `uri`, and distributed traces where the client span shows the time spent waiting on the upstream.

## Practice

1. Write a `PaymentClient` with `RestClient` that posts a `ChargeRequest`, maps `402` to `PaymentDeclinedException`, `409` to `DuplicateChargeException`, and any `5xx` to `PaymentProviderUnavailableException`.
2. Rewrite the same client as an `@HttpExchange` interface. Where does the error mapping go now?
3. Modify `ClientDemo` so the slow endpoint sends one byte every 300 ms for 3 seconds. Which timeout catches it, and which would not?
4. Given a service with a 1.5-second SLO that calls two upstreams sequentially, choose connect, read and overall timeouts and justify the numbers, including whether you can afford one retry.

```quiz
Q: A client has a 5-second read timeout. The upstream starts responding immediately, then sends one small chunk every 3 seconds for 2 minutes. What happens?
- [ ] The call fails after 5 seconds with a timeout
- [x] The call completes after about 2 minutes, because no gap between bytes exceeded 5 seconds
- [ ] The connect timeout fires, because the connection is held too long
- [ ] The call fails after 5 seconds because the total response time is checked
> A read (socket) timeout usually limits inactivity between bytes, not total duration, so a trickling response never trips it. Only an overall request timeout would stop it. The connect timeout applies only to establishing the connection, which succeeded at once.
```

```quiz
Q: Why does Spring recommend `uri("/users/{id}", id)` over `uri("/users/" + id)`?
- [ ] Concatenation is slower to execute
- [ ] Templates enable HTTP/2
- [x] The template is encoded safely and keeps the metric's `uri` tag low-cardinality
- [ ] Concatenated URIs are rejected by RestClient
> Spring percent-encodes template variables and records the template, `/users/{id}`, as the `uri` tag of `http.client.requests`. Concatenation works functionally, but it skips encoding and creates one tag value per id, which bloats the metrics registry.
```

```quiz
Q: You define an `@HttpExchange` interface backed by a RestClient. Where should you configure mapping of upstream 404s to a domain exception?
- [ ] On each interface method with an `@OnStatus` annotation
- [x] With `defaultStatusHandler` on the RestClient the adapter wraps
- [ ] In the `HttpServiceProxyFactory`, which has its own error handler
- [ ] It cannot be configured; interfaces always throw `HttpClientErrorException`
> The proxy sends every call through the underlying RestClient, so that client's default status handlers apply. There is no `@OnStatus` annotation, and the factory delegates rather than handling errors itself.
```

## Quick revision {#quick-revision}

- `RestClient` (Spring 6.1 / Boot 3.2): synchronous, fluent; default for new MVC code. `get().uri(tpl, vars).retrieve().body(T.class)`.
- Inject the auto-configured, prototype-scoped `RestClient.Builder`: app converters, observations, customizers.
- Generics: `body(new ParameterizedTypeReference<List<User>>() {})`. Headers/status: `toEntity`. `exchange` skips default status handling.
- `WebClient`: reactive, `Mono`/`Flux`, nothing happens until subscribe; never `block()` on an event loop.
- `@HttpExchange` + `HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client))`; all client settings still apply. Boot 4 adds `@ImportHttpServices` groups.
- `RestTemplate`: maintenance mode since 5.0; migrate with `RestClient.create(restTemplate)`.
- Request factory = transport (JDK, Apache, Jetty, Reactor Netty); pooling and timeout semantics come from it.
- Timeouts: connect (TCP/TLS), read (gap between bytes), overall (whole call). Defaults are often infinite. Boot 3.4: `spring.http.client.connect-timeout` / `read-timeout`. `Mono.timeout` for reactive deadlines.
- Errors: 4xx → `HttpClientErrorException.*`, 5xx → `HttpServerErrorException.*`, no response → `ResourceAccessException`. Map with `onStatus` / `defaultStatusHandler`.
- Metrics: `http.client.requests` with `method`, `uri` template, `status`, `outcome`, `client.name`; traces propagate via `traceparent`.

## Key takeaways {#key-takeaways}

- Pick the client by programming model: `RestClient` for blocking code, `WebClient` for reactive code, an `@HttpExchange` interface on top of either for frequently used APIs, `RestTemplate` only in existing code.
- Configure each remote service once — base URL, headers, converters, request factory — by building from the Boot-provided builder.
- Every outbound call needs explicit timeouts, and only an overall deadline enforces a latency budget.
- Translate upstream statuses into domain exceptions at the client boundary, according to what the caller can do about them.
- URI templates keep both URLs and metrics correct; observations and trace propagation come free only when you use the auto-configured builders.
