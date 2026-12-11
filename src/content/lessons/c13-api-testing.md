---
summary: API tests check an HTTP endpoint the way a client sees it — status code, headers, body and error format — including who is allowed to call it. You will learn what an API test should assert, how to write them with MockMvc, WebTestClient and REST Assured in Spring Boot 3, and how to test authentication and authorization without switching security off.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what makes an HTTP endpoint's contract and which parts an API test must assert
  - Write MockMvc slice tests for success, validation and not-found paths
  - Choose between MockMvc, WebTestClient and REST Assured for a given test
  - Design error-response assertions that are precise without being brittle
  - Test authentication and authorization rules, including 401, 403 and CSRF behaviour
---

## Introduction

A mobile app calls `POST /api/v1/orders`. It expects `201 Created`, a `Location` header pointing at the new order, and a JSON body with an `id` and a `status`. If the request is invalid it expects `400` with a list of field errors it can show next to each input. If the token is missing it expects `401`, and if the user lacks permission, `403`. Every one of those details is code the app's developers wrote against. Change any of them — rename `status` to `state`, return `200` instead of `201`, return an HTML error page instead of JSON — and the app breaks, even though your Java code "works".

That set of expectations is the endpoint's **contract**: the status codes, headers, body shapes and error formats a client may rely on. **API testing** checks the contract from the outside, by sending HTTP requests and asserting on HTTP responses, without a browser and without a human clicking through Postman. It sits between unit tests of the service logic ([[c13-unit-testing]]) and full end-to-end tests: it covers routing, request parsing, JSON (de)serialization, validation, exception mapping, content negotiation and security — the layer where most client-visible bugs live.

In Spring Boot 3 there are three main tools, which this lesson teaches in turn:

- **MockMvc** sends requests into the Spring MVC machinery in-process, without a network socket — usually inside a fast `@WebMvcTest` slice.
- **WebTestClient** is a fluent client for WebFlux and for running servers.
- **REST Assured** is a library-agnostic HTTP client with a given/when/then style, used against a running server.

The lesson then covers what to assert — status, payload, headers and errors — and how to test authentication and authorization.

## Before you start

- **REST controllers** — `@RestController`, `@RequestBody`, `ResponseEntity`. See [[c6-rest-controllers]].
- **Validation and error handling** — `@Valid`, `@ControllerAdvice`, error bodies. See [[c6-validation]] and [[c6-controlleradvice]].
- **Integration testing** — narrow vs broad tests and why some collaborators stay real. See [[c13-integration-testing]].
- **Spring Security basics** — the filter chain and how a request becomes authenticated. See [[c9-security-filter-chain]].

## The intuition

Think of an API test as a customer phoning a shop's order line, not as an inspector walking around the kitchen. The customer does not care which chef cooked the meal or how the fridge is organised. They care what they are told on the phone: "your order is accepted, here is the reference", or "we don't deliver to that postcode", or "you need an account first". An API test plays the customer. It checks every answer the customer can receive is the right answer in the agreed format, and it deliberately does not look inside the kitchen.

That stance gives API tests their value and their limit. Because they only observe the HTTP surface, they survive internal refactors: you can rewrite the service and the tests stay green as long as the answers are the same. But they cannot tell you *why* an answer is wrong, and a slice test that replaces the kitchen with a mock cannot tell you the real kitchen works. You still need service unit tests and a few broad integration tests.

## A plain HTTP API test, with no framework

Before the Spring tools, it helps to see that an API test is just an HTTP conversation with assertions. The program below starts a tiny server with the JDK's built-in `HttpServer`, calls it with `java.net.http.HttpClient`, and checks status, header and body for a found and a missing order.

```java title="ApiTest.java"
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;

public class ApiTest {
    // A tiny API: GET /orders/42 exists, anything else is 404 with a problem body.
    static HttpServer startServer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/orders/", exchange -> {
            String id = exchange.getRequestURI().getPath().substring("/orders/".length());
            boolean found = id.equals("42");
            String body = found
                ? "{\"id\":42,\"status\":\"PAID\"}"
                : "{\"title\":\"Not Found\",\"status\":404,\"detail\":\"order " + id + "\"}";
            exchange.getResponseHeaders().set("Content-Type",
                found ? "application/json" : "application/problem+json");
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(found ? 200 : 404, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }

    static void expect(String what, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + what);
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = startServer();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        HttpClient client = HttpClient.newHttpClient();
        try {
            var ok = client.send(HttpRequest.newBuilder(URI.create(base + "/orders/42")).build(),
                HttpResponse.BodyHandlers.ofString());
            expect("200 for existing order", ok.statusCode() == 200);
            expect("JSON content type", ok.headers().firstValue("Content-Type")
                .orElse("").startsWith("application/json"));
            expect("body has status PAID", ok.body().contains("\"status\":\"PAID\""));

            var missing = client.send(HttpRequest.newBuilder(URI.create(base + "/orders/7")).build(),
                HttpResponse.BodyHandlers.ofString());
            expect("404 for missing order", missing.statusCode() == 404);
            expect("problem+json content type", missing.headers().firstValue("Content-Type")
                .orElse("").equals("application/problem+json"));
            System.out.println("error body: " + missing.body());
        } finally {
            server.stop(0);
        }
    }
}
```

```output
PASS 200 for existing order
PASS JSON content type
PASS body has status PAID
PASS 404 for missing order
PASS problem+json content type
error body: {"title":"Not Found","status":404,"detail":"order 7"}
```

This program opens a real socket on `127.0.0.1`, so run it on a local JVM; the in-browser runner may not support server sockets. Three details carry over to every API test. Binding to port `0` asks the operating system for a free port, which is the same trick as Spring's `RANDOM_PORT`. The test checks the *missing* case as carefully as the found one, because clients handle errors too. And string matching on the body (`contains("\"status\":\"PAID\"")`) is fragile — it breaks if Jackson adds a space or reorders fields — which is why the real tools parse JSON and assert on paths instead.

## MockMvc {#c13-mockmvc}

**MockMvc** is Spring's tool for testing Spring MVC controllers by sending simulated HTTP requests straight into the `DispatcherServlet`, without starting a server or opening a socket. The request still goes through the real MVC pipeline — servlet filters (including Spring Security's), handler mapping, argument resolution, `@Valid` validation, the controller method, `@ControllerAdvice` exception handlers and Jackson serialization — so the response you assert on is the one a client would get. What is missing is only the network and the servlet container (Tomcat), which is why it is fast.

MockMvc is most often used with the **`@WebMvcTest` slice**. `@WebMvcTest(OrderController.class)` starts a small application context with only the web layer: the named controller, `@ControllerAdvice` classes, Jackson, converters, filters, `WebMvcConfigurer` beans and Spring Security's auto-configuration. Services and repositories are *not* created, so the controller's dependencies must be provided as mocks. That makes the test fast (about a second) and focused on the HTTP contract. See [[c13-webmvc-test]] for exactly what the slice includes.

```java title="OrderControllerTest.java"
// Spring Boot 3.4+ (for @MockitoBean), JUnit 5, Spring Security test.
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@WithMockUser(roles = "CUSTOMER")
class OrderControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        given(orders.place(any())).willReturn(new OrderView(42L, "PENDING", 4999));

        mvc.perform(post("/api/v1/orders").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"productId": 1, "quantity": 2}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "http://localhost/api/v1/orders/42"))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void zeroQuantityIs400WithFieldError() throws Exception {
        mvc.perform(post("/api/v1/orders").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"productId": 1, "quantity": 0}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("quantity"));

        then(orders).shouldHaveNoInteractions();
    }

    @Test
    void unknownOrderIs404() throws Exception {
        given(orders.find(7L)).willThrow(new OrderNotFoundException(7L));

        mvc.perform(get("/api/v1/orders/7"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
```

The fragment assumes the project's own `OrderController`, `OrderService`, `OrderView`, a `@ControllerAdvice` that maps validation failures to an `errors` array and `OrderNotFoundException` to a `ProblemDetail`, and the `spring-boot-starter-test` and `spring-security-test` dependencies. (The `then(...)` static import from `BDDMockito` is also needed.) Walk through it:

- `perform(...)` builds a `MockHttpServletRequest` and pushes it through the dispatcher. `andExpect` matchers then check the `MockHttpServletResponse`.
- `jsonPath("$.status")` parses the body and checks one field. It is the fix for the brittle string matching in the plain example: field order and whitespace no longer matter.
- The `Location` header begins with `http://localhost` because MockMvc's default request has host `localhost` and port 80; `ServletUriComponentsBuilder` builds the URI from that request.
- `.with(csrf())` adds a valid CSRF token. Spring Security enables CSRF protection by default, so without it a `POST` is rejected with `403` before reaching the controller — a classic "why is my test 403?" moment. A stateless token-based API usually disables CSRF in its security configuration; then the token is unnecessary.
- The validation test asserts that the service was never called. That proves validation happens *before* business logic, which is part of the contract: invalid input must not create half an order.

The mock `OrderService` is what makes this a slice: the test proves the controller translates HTTP to service calls and service results (or exceptions) to HTTP, and nothing more. Whether `place` really works is the job of the service's unit tests and a broad integration test.

MockMvc is also available against the full context: `@SpringBootTest` plus `@AutoConfigureMockMvc` gives a `MockMvc` wired to every real bean, still without a socket. That is a useful middle ground for testing controller, service and repository together with a Testcontainers database, while keeping MockMvc's assertion style. Spring Framework 6.2 (Boot 3.4) also adds **`MockMvcTester`**, an AssertJ-flavoured API (`assertThat(mvc.get().uri("/api/v1/orders/7")).hasStatus(HttpStatus.NOT_FOUND)`) that some teams prefer for readability; it drives the same machinery.

> [!WARNING] What MockMvc cannot see
> Because there is no servlet container, behaviour that Tomcat provides — the real error page for uncaught exceptions handled by `ErrorController`, HTTP compression, connector limits such as maximum header size, and true network timeouts — is not exercised. If a test depends on those, use a running server.

## WebTestClient {#c13-webtestclient}

**WebTestClient** is Spring's fluent test client, originally built for **Spring WebFlux** (the reactive web stack). It sends a request and offers a chained assertion API on the response. It can work in two modes: **bound to the application without a server** (`@WebFluxTest` slices, the reactive analogue of `@WebMvcTest`), or as a **real HTTP client** against a running server started with `@SpringBootTest(webEnvironment = RANDOM_PORT)`. In the second mode it works for Spring MVC applications too, provided `spring-webflux` is on the test classpath, because it just speaks HTTP.

```java title="OrderApiIT.java"
// Spring Boot 3.x with spring-webflux on the test classpath.
@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureWebTestClient
class OrderApiIT {

    @Autowired WebTestClient client;

    @Test
    void getUnknownOrderReturnsProblemDetail() {
        client.get().uri("/api/v1/orders/{id}", 999_999)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestTokens.customer())
            .exchange()
            .expectStatus().isNotFound()
            .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.detail").exists();
    }

    @Test
    void createdOrderCanBeReadBack() {
        OrderView created = client.post().uri("/api/v1/orders")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestTokens.customer())
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("productId", 1, "quantity", 2))
            .exchange()
            .expectStatus().isCreated()
            .expectBody(OrderView.class)
            .returnResult().getResponseBody();

        client.get().uri("/api/v1/orders/{id}", created.id())
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestTokens.customer())
            .exchange()
            .expectStatus().isOk()
            .expectBody().jsonPath("$.quantity").isEqualTo(2);
    }
}
```

`TestTokens` here stands for a project helper that issues tokens the test server accepts (see the auth section below). The structure is always the same: build the request (`get().uri(...)`, headers, body), call `exchange()` to send it, then assert. `expectBody(OrderView.class)` deserializes the JSON into a Java type, which is convenient when a later step needs a value such as the new id. The second test is a small journey — create, then read back — that proves the write was committed and the read endpoint can see it, which a slice with a mocked service could never prove.

When to pick WebTestClient: it is the natural choice for WebFlux applications, where it also handles streaming responses (`text/event-stream`) through `returnResult(...).getResponseBody()` as a `Flux`. For Spring MVC applications it is a good choice for running-server tests if you like its fluent style. Spring Framework 6.1 adds `MockMvcWebTestClient`, which binds WebTestClient's API to MockMvc so the same assertion style works without a server.

> [!NOTE] Over a real socket, the server is on another thread
> In `RANDOM_PORT` tests the request is handled by Tomcat (or Netty) on a server thread, in its own transaction. A `@Transactional` on the test class does not roll back what the server did, and Spring Security's `@WithMockUser` does not apply either, because the security context lives on the test thread. Send real credentials instead. See [[c13-transactional-rollback]].

## REST Assured and plain HTTP client tests {#c13-rest-assured}

**REST Assured** is an open-source Java library for testing HTTP APIs with a readable **given / when / then** syntax. Unlike MockMvc and WebTestClient, it is not part of Spring and knows nothing about the application's internals: it sends real HTTP to a host and port. That makes it suitable for testing a Spring Boot app started on a random port, and equally for testing a service written in another language, or a deployed environment in a smoke-test job.

```java title="OrderRestAssuredIT.java"
// REST Assured 5.x, Spring Boot 3.x, Hamcrest matchers.
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@SpringBootTest(webEnvironment = RANDOM_PORT)
class OrderRestAssuredIT {

    @LocalServerPort int port;

    @Test
    void placesOrder() {
        given()
            .port(port)
            .auth().oauth2(TestTokens.customer())
            .contentType("application/json")
            .body("""
                {"productId": 1, "quantity": 2}
                """)
        .when()
            .post("/api/v1/orders")
        .then()
            .statusCode(201)
            .header("Location", matchesPattern(".*/api/v1/orders/\\d+"))
            .contentType("application/json")
            .body("status", equalTo("PENDING"))
            .body("quantity", equalTo(2));
    }
}
```

`given()` holds the request setup, `when()` the call, `then()` the assertions. `@LocalServerPort` injects the random port Spring chose. Body paths such as `"status"` use REST Assured's GPath syntax, which is close to JSONPath without the `$.` prefix. The `Location` assertion uses a pattern rather than an exact id, because the id depends on the database sequence and on what other tests already inserted.

REST Assured also has a `spring-mock-mvc` module (`RestAssuredMockMvc`) that runs its syntax on top of MockMvc, for teams that want one style across slice and running-server tests.

You do not need a library at all for this layer. Spring's `TestRestTemplate` (pre-configured with the random port) or the JDK's `HttpClient`, as in the plain example earlier, send real requests just as well; you then assert with AssertJ and parse JSON with Jackson. The choice is about readability and team convention:

| Tool | Runs | Best for | Watch out for |
|---|---|---|---|
| MockMvc / `MockMvcTester` | In-process, no socket | Fast `@WebMvcTest` contract tests of each controller | No servlet container behaviour |
| WebTestClient | Bound in-process, or real HTTP | WebFlux apps; fluent running-server tests | Needs `spring-webflux` on the test classpath for MVC apps |
| REST Assured | Real HTTP | Readable black-box tests; non-Spring or deployed services | Separate DSL; another dependency |
| `TestRestTemplate` / `HttpClient` | Real HTTP | Simple running-server tests with plain AssertJ | More boilerplate for JSON assertions |

A practical split many Spring teams use: MockMvc slices for every controller's full set of cases (fast, run on every build), and a few running-server tests with WebTestClient, REST Assured or `TestRestTemplate` for critical journeys through the real stack.

## Status, payload, headers and errors {#c13-status-payload-headers}

Whatever the tool, an API test is only as good as its assertions. A response has three parts a client depends on — the **status code**, the **headers** and the **body** — and error responses are part of the contract just as much as successful ones. This section is about what to assert on each and how to keep the assertions precise without making them brittle.

### Status codes

Assert the **exact** status, not a range. `isOk()` on a create endpoint hides the difference between `200` and `201`, which matters to clients and caches; `is4xxClientError()` hides the difference between `400` (fix your input), `401` (log in), `403` (you may not), `404` (it does not exist) and `409` (conflict, retry after reloading). Each tells the client to do something different. A good controller test class covers, for each endpoint, the success code plus every error code the endpoint can produce:

| Situation | Usual status | Test it by |
|---|---|---|
| Created a resource | `201` with `Location` | A valid `POST` |
| Invalid input | `400` | Each important validation rule at least once |
| Malformed JSON | `400` | A body with a syntax error, which Jackson rejects before validation |
| No credentials | `401` | Omitting the token |
| Authenticated but not allowed | `403` | A user with the wrong role or scope |
| Missing resource | `404` | An id that does not exist |
| State conflict | `409` | Cancelling an order that has shipped, or a stale version |
| Wrong media type | `415` | `Content-Type: text/plain` on a JSON endpoint |

### Payload

Assert on the fields the client uses, with JSON paths, rather than comparing the whole body as a string. A full-body comparison fails whenever anyone adds an optional field, even though adding a field is a backward-compatible change for well-behaved clients. Selective assertions fail only when something a client relies on changes.

There are cases where you do want stricter checks. **Removing or renaming** a field is breaking, so assert that important fields exist. Types matter: `"total": "49.99"` and `"total": 49.99` are different to a JavaScript client, so assert the type of money and date fields. Date formats are a common trap: Jackson writes `Instant` as an ISO-8601 string only when `WRITE_DATES_AS_TIMESTAMPS` is disabled (Spring Boot does this by default), so a test that checks `"$.createdAt"` matches an ISO pattern protects against someone changing the `ObjectMapper`. For whole-response snapshots, `JSONAssert` in lenient mode (extra fields allowed) or `@JsonTest` slices ([[c13-json-test]]) give a middle ground.

### Headers

Some headers are contract: `Content-Type` (clients pick a parser from it), `Location` on `201`, `ETag` and `Cache-Control` on cacheable reads, `Retry-After` on `429` and `503`, and CORS headers for browser clients. Assert those explicitly. Media types deserve care: `application/json` and `application/problem+json` are different, and `contentType(MediaType.APPLICATION_JSON)` in MockMvc is compatible-match by default, so it accepts `application/json;charset=UTF-8` too.

### Errors

Error responses are where APIs are least consistent and clients suffer most. Spring Framework 6 supports **RFC 9457 Problem Details** (`ProblemDetail`, media type `application/problem+json`), with fields `type`, `title`, `status`, `detail` and `instance`, plus any custom properties such as a list of field errors. Spring Boot 3 emits it for Spring MVC's own exceptions when `spring.mvc.problemdetails.enabled=true`, or when your `@ControllerAdvice` extends `ResponseEntityExceptionHandler` or returns `ProblemDetail`. See [[c6-validation-error-contract]].

Whatever format you choose, test that **every error path uses it**: validation errors, not-found, conflicts, malformed JSON, and — the one usually forgotten — an unexpected exception. An uncaught `NullPointerException` must become a `500` with the standard error body and no stack trace, not an HTML page leaking class names. A test that makes the mocked service throw `RuntimeException` and asserts `500`, `application/problem+json` and the absence of `"trace"` in the body guards that.

> [!MISTAKE] Only testing the happy path
> A controller test class with one `200` test per endpoint covers the least risky part of the contract. Most client-visible bugs are in error mapping: a `500` where a `404` belongs, validation errors in two different formats, a stack trace in the body. Aim for more error-path tests than success tests.

## Authentication and authorization in API tests {#c13-auth-in-api-tests}

**Authentication** (AuthN) answers "who is calling?"; **authorization** (AuthZ) answers "may this caller do this?". In an API they show up as two distinct status codes: `401 Unauthorized` when there are no valid credentials, and `403 Forbidden` when the caller is known but not permitted. API tests must check both, for every protected endpoint, because security rules are configuration — an ordering mistake in a `SecurityFilterChain` or a missing `@PreAuthorize` silently makes an endpoint public, and nothing in the business logic tests will notice.

The most damaging habit in API testing is turning security off to make tests easier, with `@AutoConfigureMockMvc(addFilters = false)` or a test profile that permits everything. The tests then pass against an application that does not exist in production. Instead, keep the real security configuration active and give each test the identity it needs.

### In MockMvc slice tests

With `@WebMvcTest`, Spring Security's auto-configuration is active, but your own `SecurityFilterChain` bean lives in a `@Configuration` class that the slice does not scan. Import it, so the slice enforces your real rules rather than Boot's default "everything requires authentication":

```java title="OrderSecurityTest.java"
// Spring Boot 3.4+, spring-security-test. SecurityConfig is the app's own configuration.
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@WebMvcTest(AdminOrderController.class)
@Import(SecurityConfig.class)
class OrderSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;
    @MockitoBean JwtDecoder jwtDecoder; // the resource server needs one; never called here

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(delete("/api/v1/admin/orders/42"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void customerScopeIs403() throws Exception {
        mvc.perform(delete("/api/v1/admin/orders/42")
                .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_orders:read"))))
            .andExpect(status().isForbidden());
        then(orders).shouldHaveNoInteractions();
    }

    @Test
    void adminScopeIs204() throws Exception {
        mvc.perform(delete("/api/v1/admin/orders/42")
                .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_orders:admin"))))
            .andExpect(status().isNoContent());
    }
}
```

This assumes the application is an OAuth2 resource server ([[c9-resource-server-jwt]]) whose `SecurityConfig` requires `SCOPE_orders:admin` on `/api/v1/admin/**` and disables CSRF for its stateless API. The `jwt()` request post-processor from `spring-security-test` puts an already-authenticated `JwtAuthenticationToken` into the security context for that request, with the authorities you list. No token is signed or decoded, which is why the `JwtDecoder` can be a mock: the test is about the *authorization rules*, not about cryptography. Note the forbidden test also checks the service was not called — the rule must stop the request, not just change the status afterwards.

For applications using session or form-login security, `@WithMockUser(username = "ana", roles = "ADMIN")` does the same job: it creates an authenticated user with authority `ROLE_ADMIN` for the test method. `user("ana").roles("ADMIN")` is the per-request equivalent. For method security (`@PreAuthorize`), these work too, because method security reads the same security context.

The pattern to aim for is a small **authorization matrix** per protected endpoint: anonymous → `401`, authenticated without the permission → `403`, authenticated with it → success. For endpoints that check ownership ("a customer may read only their own orders"), add the case "authenticated with the right role but someone else's resource" → `403` or `404` (many APIs return `404` to avoid revealing that the resource exists). Ownership bugs — Insecure Direct Object References — are among the most common real API vulnerabilities, and only a test with two different users catches them.

### In running-server tests

Over a real socket, `@WithMockUser` and `jwt()` do not apply, because they set the security context on the test thread while the server handles the request on another. The request must carry real credentials that the server validates. Common approaches:

- **Issue real tokens from a test key.** In the test profile, configure the resource server to trust a public key whose private key lives in test resources, and have a `TestTokens` helper sign JWTs with the claims each test needs. The server's real decoding and validation code runs.
- **Run a real identity provider in a container**, such as Keycloak via Testcontainers, and obtain tokens through its token endpoint. Slower, but it also tests issuer, audience and key-rotation configuration.
- **Basic auth with test users** for applications that use it, created in the test's arrange step.

At least one running-server test should send a request with **no** token and one with an **expired or wrongly signed** token and assert `401`. That proves the real filter chain rejects bad credentials, which slice tests with `jwt()` skip by design.

> [!INTERVIEW] "How do you test a secured endpoint?"
> Strong answers keep security on, name the matrix (anonymous 401, wrong permission 403, right permission 2xx, someone else's resource 403/404), use `jwt()` or `@WithMockUser` in slices for speed, and add a running-server test with real tokens to prove token validation itself works.

## In real systems

A typical Spring Boot service has one `@WebMvcTest` class per controller covering every status code the controller can return, plus a security test class per area that runs the authorization matrix. A handful of `@SpringBootTest(RANDOM_PORT)` tests with real tokens and a Testcontainers database cover critical journeys end to end. These run on every pull request; the slices take seconds.

Teams that publish APIs to other teams add a layer on top: **contract tests**. An OpenAPI specification can be checked against real responses (for example with a schema validator in the API tests), and consumer-driven contracts with Pact or Spring Cloud Contract let each consumer state what it relies on, which the provider verifies in its build. See [[c13-contract-testing]] and [[c13-breaking-contract-detection]]. Manual tools such as Postman remain useful for exploration, and collections run with Newman can serve as smoke tests after deployment, but they do not replace tests that run in the build.

## Trade-offs and alternatives

MockMvc slices are fast and precise, and they cover routing, binding, validation, serialization, error mapping and security rules. Their cost is that the service is mocked, so they cannot detect a mismatch between what the controller expects from the service and what the service really does. Running-server tests close that gap and exercise the real container, real tokens and real database, at the price of seconds per test, more setup and harder diagnosis.

Assertion style is a trade-off too. Asserting on every field catches more but breaks on harmless additions; asserting on too few lets real regressions through. Assert the fields clients use, their types and formats, and the error schema, and leave the rest to a contract or schema check.

API tests do not replace unit tests of business rules (an endpoint test is a slow, indirect way to cover twenty pricing edge cases) or browser tests of a front end (they never render a page).

## Common mistakes

- **Disabling security in tests.** `addFilters = false` or a permit-all test profile means nothing verifies access control. Keep the real configuration and supply identities.
- **Forgetting CSRF and blaming the controller.** A `403` on every `POST` in a slice test usually means the CSRF token is missing; add `.with(csrf())` or confirm the API disables CSRF on purpose.
- **Using `@WithMockUser` in a `RANDOM_PORT` test.** It sets the context on the test thread; the server never sees it. Send a real token.
- **Asserting ranges.** `is2xxSuccessful()` lets `200` vs `201` drift. Assert exact codes.
- **Comparing whole JSON strings.** Any new field breaks the test. Use JSON paths or lenient comparison.
- **Hard-coded ids in running-server tests.** The id depends on sequences and other tests' data. Read the id from the create response.
- **Testing only the success path.** Most real bugs are in `4xx`/`5xx` mapping and error body format.

## Interview perspective

**"How do you test a REST controller in Spring?"** Describe `@WebMvcTest` with MockMvc and mocked services for the HTTP contract — status, headers, JSON paths, validation, error mapping, security — and explain why the service is mocked there: the test targets the web layer. Then add that a few `@SpringBootTest` running-server tests verify the full stack.

**"MockMvc or TestRestTemplate?"** MockMvc runs in-process without a server and suits slice tests; `TestRestTemplate` (or WebTestClient, REST Assured) sends real HTTP to a running server and suits full-stack tests. Mention the consequences: transactions and `@WithMockUser` do not cross the socket.

**"How would you test that a user cannot read another user's order?"** Two users, one order owned by the first, request as the second, expect `403` or `404` per the API's convention, and assert no data leaked in the body.

**Follow-ups**: how to test file uploads (`multipart()` in MockMvc), pagination parameters (`page`, `size`, `sort` and the bounds the API enforces), and content negotiation (`Accept: application/xml` should give `406` if unsupported).

## Practice

1. Extend the `ApiTest.java` example with a `POST /orders` handler that returns `201` and a `Location` header, and a test for `415` when the `Content-Type` is not JSON.
2. For one of your controllers, write a table listing every status code it can return and the request that triggers each. Write a MockMvc test per row.
3. Write the authorization matrix for an endpoint that lets customers read their own orders and admins read any order.
4. Make a mocked service throw `IllegalStateException` and assert the response is `500` with your standard error format and no stack trace.
5. Explain why `@Transactional` on a `RANDOM_PORT` test class does not roll back data created by `POST` requests.

```quiz
Q: A `@WebMvcTest` sends a `POST` with a valid body and `@WithMockUser`, but gets `403`. What is the most likely cause?
- [ ] The controller is not annotated with `@RestController`
- [x] CSRF protection is enabled and the request has no CSRF token
- [ ] `@WithMockUser` does not work in `@WebMvcTest`
- [ ] MockMvc cannot send `POST` requests
> Spring Security enables CSRF protection by default and rejects state-changing requests without a token with `403`, before the controller runs. Adding `.with(csrf())` fixes the test; if the API is stateless and disables CSRF in its real configuration, importing that configuration also fixes it. `@WithMockUser` does work in slices.
```

```quiz
Q: Why should an API test check `jsonPath("$.status")` rather than compare the entire response body to a string?
- [ ] JSON paths are faster to evaluate
- [x] Adding a new optional field is backward-compatible, and a full-string comparison would fail on it
- [ ] Spring does not allow reading the body as a string
- [ ] Full comparison cannot detect a renamed field
> Clients that ignore unknown fields are unaffected by additions, so the test should not fail on them. A full comparison does detect renames, but at the cost of failing on every harmless change and on whitespace or field order. Selective path assertions target what clients actually depend on.
```

```quiz
Q: In a `@SpringBootTest(webEnvironment = RANDOM_PORT)` test, a method annotated `@WithMockUser(roles = "ADMIN")` calls an admin endpoint with `TestRestTemplate` and gets `401`. Why?
- [ ] The `ADMIN` role needs the `ROLE_` prefix in the annotation
- [ ] `TestRestTemplate` does not follow redirects
- [x] The mock user exists only in the test thread's security context; the server handles the request on its own thread and sees no credentials
- [ ] Random ports disable Spring Security
> `@WithMockUser` populates the `SecurityContext` of the thread running the test. A real HTTP request is processed by a server thread that builds its own context from the request headers, which carry no credentials. Running-server tests must send real credentials such as a signed test JWT. The annotation adds the `ROLE_` prefix itself.
```

## Quick revision {#quick-revision}

- Contract = status, headers, body shape, error format, access rules. API tests check it from outside.
- MockMvc: in-process through `DispatcherServlet`; filters, validation, advice, Jackson run; no Tomcat. Usually with `@WebMvcTest` + `@MockitoBean` services. `MockMvcTester` (6.2) is the AssertJ variant.
- `@SpringBootTest` + `@AutoConfigureMockMvc` = MockMvc against the full context.
- WebTestClient: WebFlux slices or real HTTP to `RANDOM_PORT`; needs `spring-webflux` for MVC apps.
- REST Assured: given/when/then over real HTTP; `@LocalServerPort`; also `RestAssuredMockMvc`.
- Assert exact statuses; cover 400, 401, 403, 404, 409, 415 and 500 paths.
- Payload: JSON paths on fields clients use; check types and date formats; avoid whole-string equality.
- Headers: `Content-Type`, `Location`, `ETag`/`Cache-Control`, `Retry-After`. `problem+json` differs from `json`.
- Errors: one format (RFC 9457 `ProblemDetail`) on every path, including unexpected exceptions; no stack traces.
- Security: never disable; `@Import` your `SecurityFilterChain` into slices; `jwt()`, `@WithMockUser`, `csrf()`; matrix anonymous 401 / wrong permission 403 / right permission 2xx / other user's resource 403 or 404.
- Running server: mock users and test transactions do not cross the socket — send real tokens, clean data explicitly.

## Key takeaways {#key-takeaways}

- An endpoint's status codes, headers, body shapes and error formats are a contract clients code against; API tests protect it.
- Use MockMvc slices for fast, thorough coverage of each controller, and a few running-server tests for real journeys.
- Assert exact status codes and the fields clients rely on, not entire bodies.
- Error responses deserve more tests than success responses, and every error path should use the same format.
- Keep security on in tests and check the full authorization matrix, including access to other users' resources.
- Anything set on the test thread — mock users, test transactions — does not reach a real server; send real credentials and clean up committed data.
