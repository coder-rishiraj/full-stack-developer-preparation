---
summary: Spring Boot gives you a ladder of test styles, from a plain JUnit test with no Spring at all, through "slices" that start only one layer of the application, to a full application on a real port talking to a real database in a container. You will learn what each rung starts, what it costs, and how to keep a large test suite fast by letting Spring reuse contexts.
difficulty: intermediate
minutes: 70
objectives:
  - Choose between a plain unit test, a test slice and @SpringBootTest for a given behaviour, and justify the choice by what each one starts
  - Write controller tests with @WebMvcTest and MockMvc, and reactive endpoint tests with @WebFluxTest and WebTestClient
  - Replace or wrap context beans with @MockitoBean and @MockitoSpyBean, and explain how that affects context caching
  - Run integration tests against a real PostgreSQL using Testcontainers with @ServiceConnection or @DynamicPropertySource
  - Debug slow or flaky suites caused by context cache misses, @DirtiesContext and transactions that do not roll back
---

## Introduction

A Spring Boot application is a graph of beans wired together at start-up: controllers call
services, services call repositories and HTTP clients, and auto-configuration fills in the web
server, the JSON mapper, the `DataSource` and dozens of other pieces. Testing such an
application raises a question that plain Java testing does not: **how much of that graph should
a test start?**

Start none of it, and you test a class in isolation. That is fast, but it cannot tell you
whether `@GetMapping("/orders/{id}")` really maps the URL, whether validation annotations fire,
or whether your JPA query is valid SQL. Start all of it, and the test is realistic but takes
seconds to boot, needs a database, and fails for reasons unrelated to the code under test.

Spring Boot's testing support is a set of tools for choosing the right amount. It offers:

- `@SpringBootTest`, which starts the whole application context;
- **test slices** such as `@WebMvcTest`, `@WebFluxTest`, `@DataJpaTest` and `@JsonTest`, which
  start only the beans for one layer;
- `@MockitoBean` and `@MockitoSpyBean`, which swap a real bean in the context for a Mockito
  mock or wrap it in a spy;
- a **context cache**, which lets many test classes share one started context;
- integration with **Testcontainers**, which runs real PostgreSQL, Kafka or Redis in Docker for
  the duration of the tests.

This lesson teaches each of these, the mechanism behind it, and the judgement of when to use
which. The code targets Spring Boot 3.4/3.5 (Spring Framework 6.2) with JUnit 5; changes in
Spring Boot 4.0 are called out where they matter.

## Before you start

- **Spring Boot start-up and auto-configuration** — what `SpringApplication` does and how
  auto-configuration decides which beans to create. See [[c6-spring-application]] and
  [[c6-auto-configuration]].
- **REST controllers and validation** — the controller code being tested. See
  [[c6-rest-controllers]], [[c6-validation]] and [[c6-exception-handling]].
- **JUnit 5 and Mockito** — `@Test`, assertions, `when(...).thenReturn(...)` and `verify`. See
  [[c13-junit]] and [[c13-mockito]].
- **The application context** — beans, singletons and how the context is refreshed. See
  [[c5-applicationcontext]].

The broader strategy questions — the test pyramid, what deserves a test, flaky tests — live in
[[c13-testing-strategy]] and [[c13-test-pyramid]]. This lesson is about Spring Boot's machinery.

## The intuition

Think of the application as a building and each test as an inspection. To check that a door
lock works you do not need the electricity on; you take the lock to a bench. That is a unit
test. To check that the reception desk routes visitors correctly you need the lobby lit and
staffed, but the upper floors can be cardboard cut-outs. That is a slice test: the web layer is
real, the services behind it are stand-ins. To check that a visitor can walk in, take the lift,
and get a document from the archive, you need the whole building running. That is
`@SpringBootTest` with a real database.

Each inspection gets more realistic and more expensive. A good suite has many cheap bench checks,
a fair number of lobby checks, and a small number of whole-building walkthroughs — and, because
opening the building is the expensive part, it avoids reopening it for every inspector. That last
point is what context caching does.

```mermaid title="What each style of test starts"
flowchart LR
  U["Unit test: no Spring"] --> S["Slice: one layer + mocks"]
  S --> F["@SpringBootTest MOCK: full context, no server"]
  F --> R["@SpringBootTest RANDOM_PORT: full context + real server"]
  R --> T["+ Testcontainers: real database"]
```

The arrow points toward more realism and more cost. Moving one step right typically multiplies
start-up time; the context cache is what keeps the right-hand side affordable.

## How a Spring test gets its context

Every Spring test, whatever annotation it uses, goes through the same machinery in the Spring
TestContext Framework (in `spring-test`). Understanding it once explains most surprising
behaviour later.

1. JUnit 5 sees `@ExtendWith(SpringExtension.class)`. You rarely write this yourself:
   `@SpringBootTest` and every slice annotation are meta-annotated with it.
2. The `SpringExtension` asks a `TestContextBootstrapper` to build a
   **`MergedContextConfiguration`** — a value object holding everything that shapes the context:
   configuration classes, active profiles, inline properties, context customizers (which is how
   `@MockitoBean` and `@DynamicPropertySource` take part), and the web environment.
3. That merged configuration is the **key** into a static, JVM-wide context cache. If a context
   for an equal key exists, it is reused; otherwise a new one is built and stored.
4. Before each test method, dependency injection runs on the test instance itself, so
   `@Autowired` fields on the test class are filled from the context.
5. Test execution listeners run around each method: one starts and rolls back transactions for
   `@Transactional` tests, one resets Mockito mocks, one closes the context if
   `@DirtiesContext` asks for it.

So a test class is not a Spring bean, but Spring treats it a bit like one: it injects into it and
wraps its methods with behaviour. The cache in step 3 explains why the first Spring test in a
suite is slow and later ones are fast, and why some innocent-looking changes make every test slow
again. It is covered in detail in [[c6-context-caching|its own section]].

## @SpringBootTest {#c6-springboottest}

`@SpringBootTest` is the annotation that starts **the whole application context** in a test, the
same way `SpringApplication.run` would in production: component scanning, every
auto-configuration whose conditions match, your `application.properties`, profiles and all.
Use it when the behaviour you want to check depends on many beans working together — a request
that passes through security, a controller, a service, a transaction and a repository.

### Finding the configuration

You usually do not tell `@SpringBootTest` which configuration to load. It searches upward from
the test class's package for a class annotated with `@SpringBootConfiguration` — which
`@SpringBootApplication` is — and uses that. This is why tests should live in the same package
tree as the main application class: a test in `com.shop.orders` finds `com.shop.ShopApplication`
by walking up through `com.shop`.

```java title="OrderServiceIT.java"
package com.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OrderServiceIT {

    @Autowired OrderService orderService;   // the real bean, fully wired

    @Test
    void placesOrderAndAssignsId() {
        Order order = orderService.place(new PlaceOrder("SKU-1", 2));
        assertThat(order.id()).isNotNull();
        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
    }
}
```

This needs the rest of the application (the service, its repository and a reachable database),
so it is not runnable on its own. What it shows is the shape: no configuration listed, a real
bean injected, and the assertion made against real behaviour rather than mocks.

You can narrow or adjust what is loaded with the annotation's attributes:

| Attribute | What it does | Typical use |
|---|---|---|
| `classes` | Load these configuration classes instead of searching | Loading a small hand-picked configuration |
| `properties` | Inline properties, highest precedence over `application.properties` | `properties = "app.feature.x=true"` |
| `args` | Command-line arguments passed to the application | Testing `ApplicationRunner` behaviour |
| `webEnvironment` | Whether and how a web environment starts | See below |
| `useMainMethod` | Run your real `main` method to build the context (Boot 3.0+) | When `main` customises `SpringApplication` |

### The four web environments

`webEnvironment` is the most important attribute because it decides whether a real server
starts.

- **`MOCK`** (the default). If servlet APIs are on the classpath, a web application context is
  created with a **mock servlet environment**: no Tomcat, no port, no network. Requests are sent
  through MockMvc, which calls the `DispatcherServlet` directly in the test thread. Add
  `@AutoConfigureMockMvc` to get a `MockMvc` bean.
- **`RANDOM_PORT`**. The embedded server really starts on a free port. Tests send real HTTP
  requests. Covered in [[c6-random-port-tests]].
- **`DEFINED_PORT`**. Like `RANDOM_PORT` but on `server.port` (8080 by default). Rarely a good
  idea: two builds on one CI agent collide on the port.
- **`NONE`**. A plain, non-web context. Use it for batch jobs, message consumers or services
  with no web layer.

```java title="CheckoutFlowIT.java"
@SpringBootTest
@AutoConfigureMockMvc
class CheckoutFlowIT {

    @Autowired MockMvc mockMvc;

    @Test
    void rejectsEmptyCart() throws Exception {
        mockMvc.perform(post("/api/checkout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[]}"))
            .andExpect(status().isBadRequest());
    }
}
```

Here the full context is running — real services, real repositories — but the HTTP layer is
simulated. This is a common middle ground: everything below the controller is real, and there is
no port to manage.

### Adding or replacing configuration for one test

A **static nested `@TestConfiguration`** class adds beans *on top of* the application's
configuration. A static nested plain `@Configuration` class does something very different: it
*replaces* the search for `@SpringBootApplication`, so only the nested configuration loads. Mixing
these up is a classic surprise — a test that suddenly has no beans at all.

```java title="ClockOverrideIT.java"
@SpringBootTest
class ClockOverrideIT {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary   // wins over the application's own Clock bean
        Clock testClock() {
            return Clock.fixed(Instant.parse("2025-01-01T00:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired InvoiceService invoices;

    @Test
    void stampsInvoiceWithFixedDate() {
        assertThat(invoices.create("C-1").issuedOn()).isEqualTo(LocalDate.of(2025, 1, 1));
    }
}
```

A top-level `@TestConfiguration` class (not nested) is not picked up automatically; bring it in
with `@Import(FixedClock.class)`. Component scanning excludes `@TestConfiguration` classes, so they
never leak into other tests by accident.

### Transactions in @SpringBootTest

Annotating a test class or method with `@Transactional` makes the TestContext Framework start a
transaction before each test method and **roll it back** afterwards, so database changes vanish.
This only works when the code under test runs on the test's thread and uses the same transaction.
With `MOCK` it does. With `RANDOM_PORT` it does not: the request is handled by a server thread with
its own transaction, which commits normally. That difference is a frequent source of
"leftover data" bugs, discussed in [[c6-random-port-tests]].

### When @SpringBootTest is the wrong tool

`@SpringBootTest` starts everything, so it is slow (often 3–15 seconds per new context in a
real application) and broad: a broken unrelated bean fails your test. Use it for a small number of
end-to-end paths and for checking wiring. For one controller, one repository or one JSON format,
a slice is faster and gives clearer failures.

## Test slices and restricted contexts {#c6-test-slices}

A **test slice** is an annotation that starts an application context containing only the beans
needed for one layer of the application. `@WebMvcTest` gives you controllers and the Spring MVC
infrastructure but no services or repositories; `@DataJpaTest` gives you JPA, repositories and a
`DataSource` but no controllers. The purpose is speed and focus: fewer beans start, and a failure
points at the layer you are testing.

### How a slice restricts the context

A slice does two things, and both are visible if you open its source.

First, it **turns off full auto-configuration** and imports only a chosen list. Every slice is
meta-annotated with `@OverrideAutoConfiguration(enabled = false)` and an
`@ImportAutoConfiguration`-style annotation (for example `@AutoConfigureWebMvc`,
`@AutoConfigureMockMvc`). The list of auto-configurations each one imports is stored in files
under `META-INF/spring/` named after the annotation, such as
`org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureWebMvc.imports` in
Boot 3.x.

Second, it **filters component scanning** with a `TypeExcludeFilter`. Your
`@SpringBootApplication` still triggers scanning, but the slice's filter rejects any component that
is not relevant. `@WebMvcTest`'s filter keeps `@Controller`, `@ControllerAdvice`, `Filter`,
`WebMvcConfigurer`, `HandlerInterceptor`, `Converter` and similar web types, and drops
`@Service`, `@Repository` and plain `@Component` beans.

The Spring Boot slices you will meet most often:

| Slice | Starts | Does not start | Main test tool |
|---|---|---|---|
| `@WebMvcTest` | Controllers, advice, filters, MVC config, Jackson, security if present | Services, repositories, `DataSource` | `MockMvc`, `MockMvcTester` |
| `@WebFluxTest` | Annotated WebFlux controllers, `WebFilter`, codecs | Services, repositories, router functions | `WebTestClient` |
| `@DataJpaTest` | JPA, Spring Data repositories, `DataSource`, Flyway/Liquibase | Web layer, services | `TestEntityManager` |
| `@JdbcTest` | `DataSource`, `JdbcTemplate`, `JdbcClient` | JPA, web | `JdbcTemplate` |
| `@JsonTest` | Jackson/Gson/JSON-B and `@JsonComponent` beans | Everything else | `JacksonTester` |
| `@RestClientTest` | `RestTemplateBuilder`, `RestClient.Builder`, Jackson | Web server, data | `MockRestServiceServer` |
| `@DataRedisTest`, `@DataMongoTest` | That store's repositories and templates | Web, JPA | Store templates |

`@DataJpaTest` deserves two notes, because it is the slice people most often misjudge. It is
`@Transactional`, so each test rolls back. And by default it replaces your configured
`DataSource` with an embedded one (H2, HSQLDB or Derby) if one is on the classpath; to test against
real PostgreSQL you add `@AutoConfigureTestDatabase(replace = Replace.NONE)` and provide the
database, usually with Testcontainers ([[c6-testcontainers-serviceconnection]]). Repository
testing in depth is covered in [[c13-datajpatest]] and [[c8-repository-query-tests]].

### Adding what the slice left out

A slice that excluded something you need is fixed in one of three ways:

- `@Import(PriceFormatter.class)` to bring in one specific bean;
- `@MockitoBean` to put a mock in its place ([[c6-mockito-bean]]);
- `@ImportAutoConfiguration(SomeAutoConfiguration.class)` to add an auto-configuration.

### The scanning trap

Slices filter **scanned components**, but they cannot filter `@Bean` methods declared on your main
`@SpringBootApplication` class, because that class is always loaded as the configuration. If your
main class declares `@Bean ExternalPaymentClient paymentClient()`, every `@WebMvcTest` will try to
create it — and fail if it needs a property or a network connection. The same applies to
`@EnableJpaRepositories`, `@EnableScheduling` or `@ComponentScan` customisations placed on the
main class: they apply to every slice. The fix is to move them into separate `@Configuration`
classes, which the slice's filter then excludes.

### Writing your own restricted context

You can also build a tiny context yourself with `@SpringJUnitConfig(classes = {...})` or
`@SpringBootTest(classes = {...})` naming only the configuration classes you want. That is useful
for testing a custom auto-configuration or one `@Configuration` class. For auto-configuration
specifically, `ApplicationContextRunner` is lighter still: it builds a context inside a single test
method with no caching and no JUnit extension, which suits checking that a condition
switches a bean on or off. See [[c6-custom-auto-config]].

## @WebMvcTest and MockMvc {#c6-webmvctest}

`@WebMvcTest` is the slice for Spring MVC controllers. It starts the MVC infrastructure — the
`DispatcherServlet`, handler mappings, message converters, validation, `@ControllerAdvice`
exception handlers, filters — plus the controllers you name, and gives you a **`MockMvc`** to send
requests. **MockMvc** is a test client that builds a mock HTTP request, passes it through the real
`DispatcherServlet` in the same thread, and lets you assert on the response. No server starts and
no socket opens, yet everything the framework does with a request — URL matching, path-variable
and body binding, `@Valid`, content negotiation, exception translation, JSON serialisation — runs
for real.

That is the point of the slice. A unit test that calls `controller.getOrder(42L)` directly skips
all of that framework behaviour, which is exactly where controller bugs tend to be: a wrong
`@PathVariable` name, a missing `@RequestBody`, a validation rule that never fires, a 500 where a
404 was intended. The request lifecycle being exercised is described in [[c6-request-lifecycle]].

### A complete controller test

```java title="OrderControllerTest.java"
package com.shop.orders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)       // only this controller, not every controller
class OrderControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean OrderService orderService;  // the slice has no services: supply a mock

    @Test
    void returnsOrderAsJson() throws Exception {
        given(orderService.find(42L)).willReturn(new OrderResponse(42L, "PENDING", 2));

        mockMvc.perform(get("/api/orders/42").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void returns404WhenMissing() throws Exception {
        given(orderService.find(7L)).willThrow(new OrderNotFoundException(7L));

        mockMvc.perform(get("/api/orders/7"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.title").value("Order not found"));
    }

    @Test
    void rejectsInvalidBodyBeforeReachingService() throws Exception {
        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"\",\"quantity\":0}"))
            .andExpect(status().isBadRequest());
        // no stubbing needed: validation fails before the controller method runs
    }

    @Test
    void createsOrderAndReturnsLocation() throws Exception {
        given(orderService.place(any())).willReturn(new OrderResponse(99L, "PENDING", 1));

        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"SKU-1\",\"quantity\":1}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "http://localhost/api/orders/99"));
    }
}
```

This test assumes a controller that returns `OrderResponse` records, a `@ControllerAdvice` that
turns `OrderNotFoundException` into a `ProblemDetail` with title "Order not found", and
`@Valid` constraints on the request DTO (`@NotBlank sku`, `@Positive quantity`). Walk through
what each test proves:

- **`returnsOrderAsJson`** proves the URL template, the path-variable binding, the call into the
  service and the JSON field names. Renaming a record component would break it, which is what you
  want: the JSON is your API contract.
- **`returns404WhenMissing`** proves the exception handler is wired. `@WebMvcTest` includes
  `@ControllerAdvice` beans precisely so this can be tested.
- **`rejectsInvalidBodyBeforeReachingService`** proves that validation runs. The mock was never
  stubbed; if validation were missing, the controller would call `orderService.place(null-ish)`
  and Mockito would return `null`, giving a different status.
- **`createsOrderAndReturnsLocation`** shows MockMvc's default host: requests go to
  `http://localhost` with no port, so a `Location` built with `ServletUriComponentsBuilder`
  begins `http://localhost/`.

`@WebMvcTest(OrderController.class)` restricts the slice to one controller. Without the argument
it loads every controller in the application, and then you need mocks for every service those
controllers depend on.

### The AssertJ flavour: MockMvcTester

Spring Framework 6.2 (Boot 3.4) added **`MockMvcTester`**, an AssertJ-based front end to MockMvc.
`@WebMvcTest` auto-configures it alongside `MockMvc` when AssertJ is on the classpath:

```java title="OrderControllerTesterTest.java"
@WebMvcTest(OrderController.class)
class OrderControllerTesterTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean OrderService orderService;

    @Test
    void returnsOrder() {
        given(orderService.find(42L)).willReturn(new OrderResponse(42L, "PENDING", 2));

        assertThat(mvc.get().uri("/api/orders/{id}", 42))
            .hasStatusOk()
            .bodyJson().extractingPath("$.status").isEqualTo("PENDING");
    }
}
```

It does the same work; the difference is fluent assertions with better failure messages and no
checked `Exception` on every test method.

### Security in @WebMvcTest

If Spring Security is on the classpath, `@WebMvcTest` auto-configures it, and your
`SecurityFilterChain` beans are included. A request with no credentials then gets a 401 (or a
redirect to a login page with form login). Beginners often "fix" this by disabling filters with
`@AutoConfigureMockMvc(addFilters = false)`, which also disables every other servlet filter and
removes your security rules from the test. Better options, from `spring-security-test`:

```java title="AdminEndpointTest.java"
@Test
@WithMockUser(roles = "ADMIN")          // a fake authenticated user in the SecurityContext
void adminCanDelete() throws Exception {
    mockMvc.perform(delete("/api/orders/42").with(csrf()))   // CSRF token for unsafe methods
        .andExpect(status().isNoContent());
}

@Test
void anonymousIsRejected() throws Exception {
    mockMvc.perform(delete("/api/orders/42").with(csrf()))
        .andExpect(status().isUnauthorized());
}
```

Testing both the allowed and the rejected case is what makes this valuable: your authorisation
rules are code, and they regress like code. See [[c9-spring-security]].

### What @WebMvcTest cannot tell you

Because the service is a mock, a passing controller test says nothing about whether the service
works or whether the real service throws the exception your mock threw. Because there is no
server, it does not exercise Tomcat-specific behaviour — connector limits, real error-page
handling for exceptions that escape the `DispatcherServlet`, HTTP/2. These are what the
[[c6-random-port-tests|RANDOM_PORT tests]] are for.

Spring Boot 4.0 moved the web test slices into their own modules: `@WebMvcTest` now lives in
`spring-boot-webmvc-test` under the package `org.springframework.boot.webmvc.test.autoconfigure`.
The behaviour described here is unchanged; only the dependency and import differ.

## @WebFluxTest and WebTestClient {#c6-webfluxtest}

`@WebFluxTest` is the reactive counterpart of `@WebMvcTest`: a slice for Spring WebFlux
controllers. It starts the WebFlux infrastructure (the `DispatcherHandler`, codecs, `WebFilter`
beans, `WebFluxConfigurer`, `@ControllerAdvice`) and the annotated controllers you name, and
auto-configures a **`WebTestClient`** bound to them. **WebTestClient** is a non-blocking test
client with a fluent API for sending a request and asserting on status, headers and body. When
bound to a context, as here, it calls the WebFlux handler chain directly with no server; it can
also be pointed at a running server for real HTTP, which [[c6-random-port-tests]] uses.

If WebFlux is new to you, [[c6-webmvc-vs-webflux]] explains how its request model differs.

```java title="PriceControllerTest.java"
package com.shop.prices;

import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@WebFluxTest(PriceController.class)
class PriceControllerTest {

    @Autowired WebTestClient client;
    @MockitoBean PriceService prices;

    @Test
    void returnsSinglePrice() {
        given(prices.find("SKU-1")).willReturn(Mono.just(new Price("SKU-1", 1999)));

        client.get().uri("/api/prices/{sku}", "SKU-1")
            .exchange()
            .expectStatus().isOk()
            .expectBody()
            .jsonPath("$.sku").isEqualTo("SKU-1")
            .jsonPath("$.cents").isEqualTo(1999);
    }

    @Test
    void returnsEmptyMonoAs404() {
        given(prices.find("NOPE")).willReturn(Mono.empty());

        client.get().uri("/api/prices/NOPE").exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void streamsAllPrices() {
        given(prices.all()).willReturn(Flux.just(
            new Price("A", 100), new Price("B", 200)));

        client.get().uri("/api/prices").accept(MediaType.APPLICATION_JSON)
            .exchange()
            .expectStatus().isOk()
            .expectBodyList(Price.class).hasSize(2);
    }
}
```

The mocks return `Mono` and `Flux` because reactive services do. `exchange()` performs the request
and the `expect…` chain asserts on the result; WebTestClient waits for the response internally, so
the test method itself stays ordinary blocking JUnit code. The second test assumes the controller
maps an empty `Mono` to 404 (for example with
`.switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)))`); WebFlux does not
do that by itself — an empty `Mono` from a controller method gives a 200 with an empty body.

For streamed responses such as Server-Sent Events, use `returnResult(Price.class).getResponseBody()`
to get the `Flux` and verify it with Reactor's `StepVerifier`, so the test checks elements as they
arrive rather than collecting an infinite stream.

Two limits are worth knowing. `@WebFluxTest` **does not detect functional endpoints**
(`RouterFunction` beans); import the router configuration with `@Import` or use `@SpringBootTest`.
And with Spring Security on the classpath, the reactive security filter chain applies; use
`@WithMockUser` together with `.mutateWith(csrf())` from `SecurityMockServerConfigurers`.

`WebTestClient` is not WebFlux-only. With `spring-webflux` on the test classpath, Spring Boot 3.x
can auto-configure it in a servlet application under `@SpringBootTest(webEnvironment = RANDOM_PORT)`
or `@AutoConfigureWebTestClient`, which is why many MVC projects use it as their HTTP test client.
More usage detail is in [[c13-webtestclient]].

## @JsonTest and REST client tests {#c6-json-rest-client-tests}

Two narrow slices test the edges where your application turns objects into bytes and back:
**`@JsonTest`** for your own JSON format, and **`@RestClientTest`** for the HTTP clients you use to
call other services. Both start almost nothing, so they run in a fraction of a second, and both
catch bugs that otherwise surface only when a partner system complains.

### @JsonTest

`@JsonTest` starts Jackson (or Gson or JSON-B, whichever is present) with Spring Boot's
customisations applied — your `spring.jackson.*` properties, `@JsonComponent` serialisers,
registered modules such as the Java time module — and injects helpers like **`JacksonTester<T>`**.
The value is that the test uses *the same* `ObjectMapper` configuration as production. A test
that does `new ObjectMapper()` checks a different mapper from the one your app uses.

```java title="OrderResponseJsonTest.java"
package com.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;

@JsonTest
class OrderResponseJsonTest {

    @Autowired JacksonTester<OrderSummary> json;

    @Test
    void serialisesDatesAsIsoStrings() throws Exception {
        var summary = new OrderSummary(42L, Instant.parse("2025-03-01T10:15:30Z"), null);

        assertThat(json.write(summary))
            .extractingJsonPathStringValue("$.placedAt").isEqualTo("2025-03-01T10:15:30Z");
        assertThat(json.write(summary))
            .doesNotHaveJsonPath("$.couponCode");   // null fields omitted by our config
    }

    @Test
    void readsUnknownFieldsWithoutFailing() throws Exception {
        String body = "{\"id\":42,\"placedAt\":\"2025-03-01T10:15:30Z\",\"extra\":true}";
        assertThat(json.parseObject(body).id()).isEqualTo(42L);
    }
}
```

The assertions assume `spring.jackson.default-property-inclusion=non_null` in
`application.properties`. Spring Boot already disables writing dates as timestamps and disables
failing on unknown properties by default, which is what the first and last checks rely on. Each
assertion pins a decision that clients depend on: date format, null handling, tolerance of new
fields. See [[c6-jackson-binding]] and [[c6-json-naming-inclusion]].

### @RestClientTest

`@RestClientTest` is for classes that *call* other HTTP services using `RestClient` or
`RestTemplate` built from Spring Boot's auto-configured builders. It starts Jackson and the
builders, and installs a **`MockRestServiceServer`**, which intercepts requests made through those
builders and answers them with responses you script. Nothing goes over the network.

```java title="ShippingClientTest.java"
package com.shop.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

@RestClientTest(ShippingClient.class)    // the class under test is created as a bean
class ShippingClientTest {

    @Autowired ShippingClient client;
    @Autowired MockRestServiceServer server;

    @Test
    void parsesQuote() {
        server.expect(requestTo("https://shipping.example/quotes?zip=10115"))
              .andExpect(header("Accept", "application/json"))
              .andRespond(withSuccess("{\"cents\":499,\"days\":2}",
                                      MediaType.APPLICATION_JSON));

        Quote quote = client.quote("10115");

        assertThat(quote.cents()).isEqualTo(499);
        server.verify();   // fails if an expected request was never made
    }

    @Test
    void translatesServerErrorIntoDomainException() {
        server.expect(requestTo("https://shipping.example/quotes?zip=10115"))
              .andRespond(withServerError());

        assertThatThrownBy(() -> client.quote("10115"))
            .isInstanceOf(ShippingUnavailableException.class);
    }
}
```

`ShippingClient` here is assumed to take a `RestClient.Builder` in its constructor and set the
base URL `https://shipping.example`. The important rule: the client **must build its
`RestClient` from the injected builder**. If it calls `RestClient.create()` itself, the mock
server never sees the request and the test makes a real network call. The second test is often
the more valuable one, because error handling in clients is the code that is rarely exercised
until production.

`MockRestServiceServer` cannot intercept `WebClient`. For `WebClient`, or when you want real HTTP
semantics (timeouts, connection resets), run a stub server such as WireMock or OkHttp's
`MockWebServer` and point the client at its URL. Clients themselves are taught in
[[c6-http-clients]], and contract testing against the real provider in [[c13-contract-testing]].

## @MockitoBean and @MockitoSpyBean {#c6-mockito-bean}

**`@MockitoBean`** puts a Mockito mock *into the Spring application context*, replacing the bean
of that type (or adding one if none exists). **`@MockitoSpyBean`** wraps an existing bean in a
Mockito spy, so real methods run but you can verify calls and stub selected methods. Both are
fields on the test class, and the context the test receives has the mock or spy wired into every
bean that depends on it.

That last point is the whole difference from Mockito's own `@Mock`. A `@Mock` field is a plain
object known only to the test; nothing in Spring sees it. A `@MockitoBean` field is a bean: when
`OrderController` is created, Spring injects the mock into its constructor.

| | `@Mock` (Mockito) | `@MockitoBean` (Spring) |
|---|---|---|
| Who creates it | `MockitoExtension` | Spring TestContext Framework |
| Lives in the context | No | Yes, replaces the bean |
| Needs a Spring context | No | Yes |
| Speed | Microseconds | Part of context start-up |
| Typical test | Unit test with `new Service(mock)` | Slice or `@SpringBootTest` |

The rule that follows: **if you are not starting a Spring context, do not use `@MockitoBean`.** A
service that takes its dependencies through its constructor can be unit-tested with
`new OrderService(mock(OrderRepository.class))` far faster. See [[c5-plain-unit-constructor]].

### History: @MockBean to @MockitoBean

Spring Boot 1.4 introduced `@MockBean` and `@SpyBean` in `spring-boot-test`. Spring Framework 6.2
added a general **bean override** mechanism to `spring-test`, with `@MockitoBean`,
`@MockitoSpyBean` and `@TestBean`, in the package
`org.springframework.test.context.bean.override.mockito`. Spring Boot 3.4 deprecated
`@MockBean`/`@SpyBean` in favour of them, and Spring Boot 4.0 removed the old annotations. Older
tutorials and code bases still show `@MockBean`; the migration is usually a rename and an import
change. One difference to know when migrating: the new annotations are only supported on fields of
test classes (and, since 6.2.2, on the test class itself with a `types` attribute), not inside
`@Configuration` classes as `@MockBean` allowed.

### Using @MockitoBean

```java title="PaymentFailureIT.java"
@SpringBootTest
@AutoConfigureMockMvc
class PaymentFailureIT {

    @Autowired MockMvc mockMvc;
    @MockitoBean PaymentGateway gateway;   // external system: replace it

    @Test
    void marksOrderFailedWhenCardDeclined() throws Exception {
        given(gateway.charge(any())).willThrow(new CardDeclinedException("insufficient funds"));

        mockMvc.perform(post("/api/orders/42/pay"))
            .andExpect(status().isPaymentRequired());

        then(gateway).should().charge(argThat(c -> c.orderId() == 42L));
    }
}
```

The rest of the application is real; only the boundary to the external payment provider is
replaced. That is the healthiest use of `@MockitoBean` in an integration test: mock what you do not
own and cannot run locally, keep what you own real. Mocking your own repositories in a
`@SpringBootTest` gives you the cost of a full context with the confidence of a unit test.

By default mocks are **reset after each test method** (`MockReset.AFTER`), so stubbing from one
test does not leak into the next even though the context, and therefore the mock instance, is
shared. When there are several beans of the mocked type, select one by name
(`@MockitoBean(name = "primaryGateway")`) or by qualifier.

### Using @MockitoSpyBean

```java title="AuditSpyIT.java"
@SpringBootTest
class AuditSpyIT {

    @Autowired OrderService orders;
    @MockitoSpyBean AuditLog audit;   // the real AuditLog, wrapped

    @Test
    void writesAuditEntryOnCancel() {
        orders.cancel(42L);
        then(audit).should().record(eq("ORDER_CANCELLED"), eq(42L));
    }
}
```

A spy needs a real bean to wrap; if no `AuditLog` bean exists the context fails. To stub a spy,
use `willReturn(x).given(spy).method()` (the `doReturn` form): `given(spy.method())` calls the
real method during stubbing, which may have side effects. Spying on a bean that Spring has already
proxied — `@Transactional` or `@Async` services — works, but stubbing and verification apply to the
spy layer, so be cautious when the proxy's behaviour is what you are testing. See
[[c5-proxies]].

### The hidden cost: context cache keys

Every distinct set of `@MockitoBean` and `@MockitoSpyBean` declarations becomes part of the context
cache key. Test class A that mocks `PaymentGateway` and test class B that mocks `EmailSender`
cannot share a context, so each starts its own. Twenty classes with twenty different mock
combinations means twenty contexts. The fix is to standardise: put commonly mocked beans on a
shared abstract base class or a composed annotation so that many test classes produce the same key.
This is the bridge to the next section.

## Context caching and @DirtiesContext {#c6-context-caching}

**Context caching** is the Spring TestContext Framework's practice of keeping started application
contexts in a static, JVM-wide cache and reusing them for any later test class whose context
configuration is identical. It is the single biggest reason a Spring test suite is fast or slow.
Starting a context for a real application takes seconds; looking one up in a map takes
microseconds. A suite of 300 integration test classes that shares 4 contexts runs in a minute; the
same suite producing 120 distinct contexts may take twenty.

### What the key contains

The key is the `MergedContextConfiguration` built for each test class. Two test classes share a
context only if all of these are equal:

- the configuration classes (or locations) and context initializers;
- active profiles (`@ActiveProfiles`);
- inline properties (`@SpringBootTest(properties = ...)`, `@TestPropertySource`);
- context customizers — which is where **`@MockitoBean`/`@MockitoSpyBean` sets**, `@Import`
  added by slices, `@DynamicPropertySource` methods and `@AutoConfigureMockMvc` show up;
- the web environment and the slice annotation itself;
- the parent context, for hierarchies.

Notice what is *not* in it: the test methods, the order of tests, field names. Notice also how
easily the key changes. Adding `properties = "logging.level.x=DEBUG"` to one class, or a single
extra `@MockitoBean`, gives that class its own context.

### Seeing the cache work

The program below is not Spring; it models the cache with the same rules — an equality-based key,
least-recently-used eviction — to show how ordinary test classes turn into misses. Spring's real
default maximum size is 32; the model uses 3 so that eviction appears quickly.

```java title="ContextCacheDemo.java"
import java.util.*;

public class ContextCacheDemo {
    // The key mimics Spring's MergedContextConfiguration: everything that shapes the context.
    record Key(String classes, String profiles, String properties, String mocks) {}

    static final int MAX_SIZE = 3; // Spring's default is 32; 3 keeps the demo short
    static int created = 0;

    static final Map<Key, String> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, String> eldest) {
            boolean evict = size() > MAX_SIZE;
            if (evict) System.out.println("  evicted " + eldest.getValue());
            return evict;
        }
    };

    static void runTestClass(String name, Key key) {
        String ctx = cache.get(key);
        if (ctx == null) {
            ctx = "context#" + (++created);
            cache.put(key, ctx);
            System.out.println(name + ": MISS -> started " + ctx);
        } else {
            System.out.println(name + ": hit  -> reused " + ctx);
        }
    }

    public static void main(String[] args) {
        Key plain = new Key("App", "", "", "");
        Key mocked = new Key("App", "", "", "PaymentClient");
        Key test = new Key("App", "test", "", "");
        Key prop = new Key("App", "", "feature.x=true", "");

        runTestClass("OrderIT", plain);
        runTestClass("InvoiceIT", plain);
        runTestClass("CheckoutIT", mocked);
        runTestClass("ReportIT", test);
        runTestClass("FlagIT", prop);
        runTestClass("ShippingIT", plain);
        System.out.println("contexts started: " + created);
    }
}
```

```output
OrderIT: MISS -> started context#1
InvoiceIT: hit  -> reused context#1
CheckoutIT: MISS -> started context#2
ReportIT: MISS -> started context#3
  evicted context#1
FlagIT: MISS -> started context#4
  evicted context#2
ShippingIT: MISS -> started context#5
contexts started: 5
```

`InvoiceIT` reuses `OrderIT`'s context because their keys are equal. `CheckoutIT`, `ReportIT` and
`FlagIT` each differ in one small way — a mock, a profile, a property — and each starts its own.
Then the cache is full, so the least recently used context is evicted (and in real Spring,
*closed*). When `ShippingIT` arrives with the original key, its context is gone and has to be
started again. Six test classes, two distinct keys that matter, five start-ups. The lesson carries
over directly: **variety in test configuration costs start-ups**, and an overflowing cache turns
would-be hits into misses.

In real Spring the cache size is set with the `spring.test.context.cache.maxSize` property (a JVM
system property or in `spring.properties`). Setting the logging category
`org.springframework.test.context.cache` to `DEBUG` prints hit/miss statistics, which is the first
thing to do when a suite is slow. Note that the cache lives in one JVM: Gradle's `forkEvery` or
Maven Surefire's `reuseForks=false` start new JVMs and throw it away.

### @DirtiesContext

Sometimes a test genuinely damages the context — it changes a singleton's state, shuts down a
scheduler, or rebinds a property — and later tests would see the damage. **`@DirtiesContext`**
tells Spring to close and remove that test's context from the cache, so the next test that needs it
starts a fresh one.

```java title="FeatureToggleIT.java"
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)  // the default class mode
class FeatureToggleIT {

    @Autowired FeatureToggles toggles;   // a mutable singleton

    @Test
    void enablingBetaChangesRouting() {
        toggles.enable("beta");
        // ... assertions ...
    }
}
```

`classMode` can be `BEFORE_CLASS`, `BEFORE_EACH_TEST_METHOD`, `AFTER_EACH_TEST_METHOD` or
`AFTER_CLASS`; on a method, `methodMode` is `BEFORE_METHOD` or `AFTER_METHOD`. Every option has the
same cost: one more context start-up. `AFTER_EACH_TEST_METHOD` on a class with twenty methods means
twenty start-ups.

So treat `@DirtiesContext` as a last resort, and prefer fixing the cause:

- reset state in `@AfterEach` (clear the toggle, delete the rows);
- use `@Transactional` tests so database changes roll back;
- avoid mutable singletons, or give tests an explicit reset method;
- for ports, queues and containers, rely on unique names per test rather than shared fixed ones.

A related tool is the *context hierarchy* (`@ContextHierarchy`), which lets many test classes share
an expensive parent context while varying a small child. It is rarely needed in Boot applications;
standardising configuration is usually enough.

## Testcontainers and @ServiceConnection {#c6-testcontainers-serviceconnection}

**Testcontainers** is a Java library that starts real services — PostgreSQL, MySQL, Kafka, Redis,
LocalStack and anything else with a Docker image — in Docker containers for the duration of a test,
then removes them. Spring Boot integrates with it so that your application connects to those
containers automatically. **`@ServiceConnection`**, added in Spring Boot 3.1, is the annotation that
makes that connection: placed on a container, it tells Boot to derive the connection details (JDBC
URL, username, password, Kafka bootstrap servers, Redis host and port) from the running container
instead of from `application.properties`.

### Why a real database

The alternative is an in-memory database such as H2 standing in for PostgreSQL. It starts in
milliseconds, but it is a different database. PostgreSQL-specific SQL (`ON CONFLICT`, `jsonb`
operators, `RETURNING`, window functions with particular syntax), different type behaviour, a
different locking and isolation model, and Flyway migrations written for PostgreSQL either fail on
H2 or — worse — pass on H2 and fail in production. A test that runs your queries against PostgreSQL
16 in a container tests what you ship. The full comparison is in [[c13-h2-vs-postgres]], and
container-based testing in general in [[c13-testcontainers]].

### The shape of a Testcontainers test

You need `org.springframework.boot:spring-boot-testcontainers` and the Testcontainers module for
your service (`org.testcontainers:postgresql`, plus `org.testcontainers:junit-jupiter`), all
version-managed by Spring Boot.

```java title="OrderRepositoryIT.java"
package com.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)  // keep our DataSource, do not swap in H2
@Testcontainers
class OrderRepositoryIT {

    @Container            // JUnit extension starts it before the tests, stops it after
    @ServiceConnection    // Boot reads URL/user/password from the container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired OrderRepository repo;

    @Test
    void findsOpenOrdersForCustomer() {
        repo.save(new OrderEntity("C-1", OrderStatus.PENDING));
        repo.save(new OrderEntity("C-1", OrderStatus.SHIPPED));
        repo.save(new OrderEntity("C-2", OrderStatus.PENDING));

        assertThat(repo.findByCustomerIdAndStatus("C-1", OrderStatus.PENDING)).hasSize(1);
    }
}
```

What happens at run time, in order:

1. The `@Testcontainers` JUnit extension finds the `static @Container` field and starts the
   container before any test in the class. Docker pulls `postgres:16-alpine` if needed, starts it,
   maps port 5432 to a random free host port, and waits until PostgreSQL accepts connections.
2. Spring builds the test context. Boot's service-connection support sees a
   `PostgreSQLContainer` annotated with `@ServiceConnection` and registers a
   `JdbcConnectionDetails` bean pointing at the container's mapped host and port.
3. `DataSource` auto-configuration prefers `JdbcConnectionDetails` over `spring.datasource.*`
   properties, so the Hikari pool connects to the container. Flyway or Liquibase migrations then run
   against it, exactly as in production.
4. Each test runs in a rolled-back transaction (because `@DataJpaTest` is `@Transactional`).
5. After the class, the extension stops the container. Testcontainers' helper container, **Ryuk**,
   removes anything left over even if the JVM is killed.

The field must be `static`. A non-static `@Container` field is started and stopped for *every test
method*, which is slow and, worse, means the cached Spring context points at a container that no
longer exists.

`@ServiceConnection` recognises containers by type (or by image name for `GenericContainer`):
PostgreSQL, MySQL, MariaDB, Oracle, SQL Server, MongoDB, Redis, Kafka, RabbitMQ, Cassandra,
Elasticsearch, Neo4j, Zipkin and others. For a container it does not know, fall back to
[[c6-dynamic-property-source|@DynamicPropertySource]].

### Sharing containers across test classes

Starting PostgreSQL takes a few seconds. If every test class declares its own container, every
class pays that cost and gets a distinct context key. Two common ways to share one container:

```java title="TestcontainersConfig.java"
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }
}
```

Declaring the container as a **bean** lets Spring manage its lifecycle: it starts when the context
starts and stops when the context closes. Every test class that does
`@SpringBootTest @Import(TestcontainersConfig.class)` produces the same context key, so they share
one context and one container. The other pattern is a static container in an abstract base class
that every integration test extends.

The same configuration doubles as a local development setup. A `TestShopApplication` in
`src/test/java` with
`SpringApplication.from(ShopApplication::main).with(TestcontainersConfig.class).run(args)` starts
your real application wired to a throwaway PostgreSQL, with no local database installed.

### Practical notes

- Docker must be available where tests run. On CI that means a Docker-capable runner; locally,
  Docker Desktop or a compatible engine.
- Pin the image tag (`postgres:16-alpine`), not `latest`, so a new major version does not
  change your tests overnight.
- Testcontainers 2.0 (used by Spring Boot 4.0) moved container classes into module packages, for
  example `org.testcontainers.postgresql.PostgreSQLContainer`, and dropped the generic type
  parameter. The concepts above are unchanged.
- Reuse of containers across separate test runs (`testcontainers.reuse.enable`) speeds up local
  development but should not be relied on in CI. See [[c13-reuse-ryuk]].

## @DynamicPropertySource {#c6-dynamic-property-source}

**`@DynamicPropertySource`** is an annotation on a static method in a test class that adds
properties to the test's `Environment` whose values are **only known at run time** — a random port
chosen by a container, a URL from a stub server started in the test. The method receives a
`DynamicPropertyRegistry` and registers name/value pairs, where each value is a `Supplier`
evaluated lazily when the property is first read.

It exists because `application.properties` and `@TestPropertySource` hold fixed text, and a
container's mapped port is not fixed: Docker picks a free one each run. Before Spring Framework 5.2.5
introduced this annotation, people wrote `ApplicationContextInitializer` classes to inject such
values, which was verbose.

```java title="LegacyBrokerIT.java"
@SpringBootTest
@Testcontainers
class LegacyBrokerIT {

    // An image Spring Boot has no @ServiceConnection support for
    @Container
    static GenericContainer<?> broker = new GenericContainer<>("acme/legacy-broker:3.2")
        .withExposedPorts(7000);

    @DynamicPropertySource
    static void brokerProperties(DynamicPropertyRegistry registry) {
        registry.add("legacy.broker.host", broker::getHost);
        registry.add("legacy.broker.port", () -> broker.getMappedPort(7000));
    }

    @Autowired LegacyBrokerClient client;   // bound to legacy.broker.* via @ConfigurationProperties

    @Test
    void sendsMessage() {
        assertThat(client.send("hello")).isTrue();
    }
}
```

`broker::getHost` is a method reference, so it is called when Spring resolves the property —
after the container has started — not when the registry method runs. That laziness is the reason
the API takes suppliers. Properties registered this way have the **highest precedence** of all
property sources in the test, above `@TestPropertySource` and `application.properties`.

Three rules keep it working:

- The method must be `static`, because it runs while the context is being built, before any test
  instance exists.
- Each `@DynamicPropertySource` method contributes to the context cache key. Classes with different
  methods, or the same method in different classes, get different contexts. Put shared ones in a
  base class.
- The values must be valid for the whole life of the cached context. If the container is stopped
  while the context stays in the cache, a later test class reusing that context connects to a dead
  port. Static containers that live as long as the JVM avoid this.

### @DynamicPropertySource versus @ServiceConnection

For a supported service, `@ServiceConnection` is shorter and less error-prone: no property names
to remember, and it sets every relevant connection detail at once. `@DynamicPropertySource`
remains the general tool for anything else — custom containers, WireMock base URLs, a property in
your own namespace, or settings that are not connection details (a bucket name created in
LocalStack, a generated topic name). The notes' original example, registering
`spring.datasource.url`, `username` and `password` from a `PostgreSQLContainer`, still works and is
how most projects did it before Boot 3.1.

Spring Framework 6.2 added a bean-based alternative, `DynamicPropertyRegistrar`: a bean that
registers properties, useful when the value comes from another bean (such as a container bean in a
`@TestConfiguration`) rather than a static field.

## RANDOM_PORT and real HTTP tests {#c6-random-port-tests}

`@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)` starts the application with its
**real embedded server** — Tomcat, Jetty, Undertow or Netty — listening on a free port chosen at
start-up, and lets tests send real HTTP requests to it. This is the most production-like test Spring
Boot offers short of deploying: requests travel over a socket, through the servlet container's
connector, every servlet filter, the `DispatcherServlet` and back, on server threads. The random
port means several test runs on one machine never collide.

### Getting the port and a client

The port is published as the property `local.server.port`. Inject it with `@LocalServerPort`. For a
client, Spring Boot 3.x auto-configures a **`TestRestTemplate`** whose relative URLs resolve to
`http://localhost:<port>`, and a `WebTestClient` when `spring-webflux` is on the classpath.

```java title="OrderApiIT.java"
package com.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)        // real PostgreSQL, shared across IT classes
class OrderApiIT {

    @LocalServerPort int port;
    @Autowired TestRestTemplate rest;

    @Test
    void createThenFetch() {
        ResponseEntity<OrderResponse> created = rest.postForEntity(
            "/api/orders", new PlaceOrder("SKU-1", 2), OrderResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getHeaders().getLocation().toString())
            .startsWith("http://localhost:" + port + "/api/orders/");

        ResponseEntity<OrderResponse> fetched =
            rest.getForEntity(created.getHeaders().getLocation(), OrderResponse.class);
        assertThat(fetched.getBody().quantity()).isEqualTo(2);
    }

    @Test
    void unknownOrderGives404NotException() {
        ResponseEntity<String> response = rest.getForEntity("/api/orders/999999", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
```

Two things differ from `MockMvc` here. The `Location` header now contains the real port, because a
real request arrived on it. And `TestRestTemplate`, unlike a plain `RestTemplate`, **does not throw
on 4xx or 5xx responses**; it returns them so you can assert on the status, which is what the
second test relies on.

### The transaction trap

A `@Transactional` annotation on a `RANDOM_PORT` test does **not** roll back what the server did.
The test method runs on the JUnit thread; the request is handled on a Tomcat worker thread, in its
own transaction, which commits. The test's transaction wraps nothing the server touched.

```mermaid title="Why @Transactional does not roll back server-side writes"
sequenceDiagram
  participant T as Test thread
  participant S as Server thread
  participant DB as PostgreSQL
  T->>T: begin test transaction (unused)
  T->>S: POST /api/orders over HTTP
  S->>DB: begin, INSERT order, commit
  S-->>T: 201 Created
  T->>T: rollback test transaction
  Note over DB: The order row is still there
```

So `RANDOM_PORT` tests must clean up explicitly: delete rows in `@AfterEach`, truncate tables, or
write assertions that tolerate other tests' data (unique IDs per test). The same applies to
`MockMvc` in a `@SpringBootTest` if the code under test starts its own transaction in a new thread,
for example with `@Async`.

### When the extra realism pays

A `RANDOM_PORT` test catches things no MockMvc test can: servlet container configuration
(compression, max header size, HTTP/2), Spring Security behaviour that depends on real filters and
sessions, CORS preflight handling by the server, error pages for exceptions thrown outside the
`DispatcherServlet`, the exact bytes clients receive, and behaviour that crosses threads. It costs a
full context plus a server, so keep these tests to critical end-to-end flows.

`DEFINED_PORT` behaves the same but listens on `server.port`. Avoid it unless an external tool
requires a fixed port. And with `@SpringBootTest(webEnvironment = RANDOM_PORT)`, a management port
configured separately (`management.server.port`) can also be randomised; inject it with
`@LocalManagementPort`.

### Spring Boot 4.0 changes

Spring Boot 4.0 no longer auto-configures `TestRestTemplate` just because a test is `RANDOM_PORT`:
add `@AutoConfigureTestRestTemplate` (and the `spring-boot-resttestclient` module). It also adds
`RestTestClient`, a `RestClient`-based test client from Spring Framework 7 with a fluent assertion
API like `WebTestClient`'s, enabled with `@AutoConfigureRestTestClient`. If you are on Boot 3.x,
the code above works as shown.

## Worked example: a test suite for one feature

Pulling the pieces together, here is how a team might test an "order placement" feature in a
Spring Boot 3.5 service using PostgreSQL and an external payment provider. Each row is a test class,
with the reasoning for its style.

| Test class | Style | What it proves | Why this style |
|---|---|---|---|
| `PricingCalculatorTest` | Plain JUnit, no Spring | Discount and tax arithmetic | Pure logic; microseconds per test |
| `OrderServiceTest` | JUnit + `@Mock`, constructor injection | Service rules: stock check, state changes | No framework behaviour involved |
| `OrderControllerTest` | `@WebMvcTest` + `@MockitoBean OrderService` | URLs, JSON shape, validation, 404 mapping, security | Framework behaviour; no DB needed |
| `OrderSummaryJsonTest` | `@JsonTest` | Date format and null handling | Pins the API's JSON contract |
| `PaymentClientTest` | `@RestClientTest` | Request format, error translation | External boundary, no network |
| `OrderRepositoryIT` | `@DataJpaTest` + Testcontainers | Custom queries and migrations on PostgreSQL | Real SQL behaviour |
| `PlaceOrderApiIT` | `RANDOM_PORT` + Testcontainers + `@MockitoBean PaymentGateway` | Whole flow over HTTP, committed data | One end-to-end check of wiring |

Count the contexts this suite creates: one for the controller slice, one for the JSON slice, one
for the client slice, one for the JPA slice, one for the full application. If ten more controller
tests are added using the same mocks, they share the first context. If the next five
`@SpringBootTest` classes use `@Import(TestcontainersConfig.class)` and mock the same
`PaymentGateway`, they all share the fifth. A suite organised this way stays fast as it grows.

## In real systems

- **Base classes and composed annotations.** Teams define an `@IntegrationTest` annotation
  (meta-annotated with `@SpringBootTest`, `@Import(TestcontainersConfig.class)`, `@ActiveProfiles("test")`)
  so every integration test produces the same context key. This is the most effective single change
  for suite speed.
- **Mocks only at boundaries.** In `@SpringBootTest`, mock systems you do not own (payment
  providers, email, third-party APIs) or replace them with WireMock; keep your own services and
  repositories real.
- **Separate fast and slow tests.** Unit and slice tests run on every commit (Surefire, `*Test`);
  Testcontainers and `RANDOM_PORT` tests run in a separate phase (Failsafe, `*IT`) or a separate
  CI job. See [[c13-ci-testing-strategy]].
- **Watching the cache.** When a suite slows down, teams turn on DEBUG logging for
  `org.springframework.test.context.cache` and look for unexpected misses — usually a new
  `@MockitoBean` or inline property.
- **Contract tests at the edges.** `@WebMvcTest` proves your controller matches your idea of the
  API; consumer-driven contract tests prove it matches what clients expect. See
  [[c13-consumer-driven-contracts]].

## Trade-offs and alternatives

| Approach | Strength | Cost or limit |
|---|---|---|
| Plain unit test | Fastest, precise failures | Misses all framework behaviour |
| Slice test | Real framework behaviour for one layer, fast | Mocks can drift from reality |
| `@SpringBootTest` MOCK | Real wiring, no port | Seconds per new context; no real server |
| `@SpringBootTest` RANDOM_PORT | Real HTTP, real threads | Slowest; no automatic rollback |
| Testcontainers | Real database semantics | Needs Docker; seconds to start |
| H2 in-memory | Very fast, no Docker | Different SQL dialect and locking; false confidence |
| WireMock / MockWebServer | Real HTTP to a stub | More setup than `MockRestServiceServer` |

The guiding principle: test each behaviour at the cheapest level that can actually observe it.
JSON field names need `@JsonTest` or `@WebMvcTest`, not a full context. A PostgreSQL-specific query
needs PostgreSQL, not a mock. The wiring of the whole application needs one or two
`@SpringBootTest` tests, not two hundred.

## Common mistakes

> [!MISTAKE] Using @SpringBootTest for everything
> A suite where every test is `@SpringBootTest` with a different mock set starts dozens of
> contexts and takes many minutes. Move single-layer tests to slices or plain unit tests, and
> standardise the configuration of the remaining integration tests so they share contexts.

- **`@MockitoBean` in a test that has no Spring context.** It does nothing without the Spring
  extension, or it forces a context you did not need. Use `@Mock` with `MockitoExtension` and
  constructor injection.
- **Disabling security filters to make 401s go away.** `addFilters = false` removes every filter
  and your authorisation rules from the test. Use `@WithMockUser` and `csrf()`.
- **Beans on the main application class.** `@Bean` methods and `@Enable…` annotations on
  `@SpringBootApplication` load in every slice and break them. Move them to separate configuration
  classes.
- **Expecting rollback in `RANDOM_PORT` tests.** The server's transaction commits. Clean up
  explicitly.
- **Non-static `@Container` fields** with a cached Spring context: the container restarts per
  method while the context keeps its old port.
- **`@DirtiesContext` as a habit.** Each use costs a context start. Reset the state you changed
  instead.
- **Building HTTP clients without the injected builder.** `@RestClientTest`'s mock server only sees
  requests made through Boot's `RestClient.Builder`/`RestTemplateBuilder`.
- **Verifying everything on mocks.** Tests that `verify` every internal call break on harmless
  refactors. Assert on outcomes; verify interactions only at real boundaries. See
  [[c13-behavior-vs-implementation]].

## Interview perspective

**"How would you test a REST controller in Spring Boot?"** A strong answer names `@WebMvcTest`
restricted to that controller, `MockMvc` (or `MockMvcTester`) to send requests, and `@MockitoBean`
for the service. Then it says *why*: the slice exercises URL mapping, binding, validation, exception
handlers and JSON without starting services or a database. Bonus points for mentioning security
with `@WithMockUser`, and that a separate test is needed to prove the real service behaves as the
mock pretended.

**"What is the difference between `@Mock` and `@MockitoBean`?"** `@Mock` is a plain Mockito object
for unit tests; `@MockitoBean` replaces a bean inside the Spring context so other beans receive it.
Follow-up: "What does `@MockitoBean` cost?" — a Spring context, and a distinct context-cache key for
each distinct set of mocks. Mention that it replaced the deprecated `@MockBean` in Boot 3.4.

**"Why Testcontainers rather than H2?"** Because H2 is not PostgreSQL: dialect, types, constraints,
locking and migrations differ, so tests can pass on H2 and fail in production. Follow-up: "How does
the app find the container?" — `@ServiceConnection` (Boot 3.1+) or `@DynamicPropertySource` with
the mapped port.

**"Your integration suite takes 20 minutes. What do you look at?"** Context caching: count the
distinct contexts (DEBUG logging on the cache category), find what makes keys differ (mock sets,
properties, profiles, `@DirtiesContext`), and standardise with a shared base class or annotation.
Then move single-layer tests down to slices.

**"Does `@Transactional` on a test roll back data?"** Yes when the code runs on the test thread
(unit-style service calls, MockMvc); no with `RANDOM_PORT` or work handed to other threads.

## Practice

1. Take a controller with one `GET` and one `POST` endpoint. Write a `@WebMvcTest` that covers: a
   successful `GET`, a 404, a validation failure on `POST` and a successful `POST` with a
   `Location` header. Then remove `@Valid` from the controller and confirm which test fails.
2. Write a `@DataJpaTest` with a PostgreSQL Testcontainer and `@ServiceConnection` for a query
   that uses a PostgreSQL-only feature (for example `ON CONFLICT DO NOTHING` in a native query).
   Run it once against H2 instead and note the failure.
3. Create three `@SpringBootTest` classes: two with the same `@MockitoBean`, one with a different
   one. Enable DEBUG logging for `org.springframework.test.context.cache` and confirm the number of
   contexts created matches your prediction.
4. Write a `RANDOM_PORT` test that creates a record over HTTP and annotate it `@Transactional`.
   Query the table afterwards and explain why the row is still there. Add the cleanup that fixes it.
5. Modify `ContextCacheDemo` above so `ShippingIT` runs second instead of last. How many contexts
   start now, and why?

```quiz
Q: A team's `@WebMvcTest(OrderController.class)` fails to start with "No qualifying bean of type ExternalPaymentClient". OrderController does not use that client. What is the most likely cause?
- [ ] @WebMvcTest loads every @Service in the application
- [x] The client is declared as a @Bean method on the @SpringBootApplication class, which every slice loads
- [ ] MockMvc requires all beans in the application to be mocked
- [ ] The slice needs @AutoConfigureMockMvc to filter beans
> Slices filter scanned components, but the main application class is always loaded as configuration, so its @Bean methods run in every slice. @WebMvcTest does not load services, and MockMvc needs no extra mocks. The fix is to move that @Bean into its own @Configuration class, which the slice's filter excludes.
```

```quiz
Q: Two @SpringBootTest classes are identical except that one declares `@MockitoBean EmailSender sender`. What happens when both run in the same JVM?
- [ ] They share one context; the mock is added and removed per class
- [ ] The second class fails because a context already exists
- [x] Each class gets its own context, because the mock set is part of the cache key
- [ ] Both classes get the mock, because mocks are global
> Bean overrides such as @MockitoBean are context customizers and part of the MergedContextConfiguration, so different mock sets give different keys and separate contexts. Contexts are never mutated per class, and nothing fails; the cost is an extra start-up.
```

```quiz
Q: A `@SpringBootTest(webEnvironment = RANDOM_PORT)` test is annotated `@Transactional` and posts a new order with TestRestTemplate. After the test, the order row is still in the database. Why?
- [ ] TestRestTemplate disables transactions
- [ ] RANDOM_PORT tests commit the test transaction instead of rolling it back
- [x] The request is handled on a server thread with its own transaction, which commits independently of the test's transaction
- [ ] @Transactional only rolls back JPA writes, not JDBC writes
> Test-managed transactions are bound to the test thread. The embedded server handles the request on a worker thread that starts and commits its own transaction, so the test's rollback covers nothing the server did. The test transaction is still rolled back; it simply contains no work.
```

## Quick revision {#quick-revision}

- Spring tests get their context from the TestContext Framework: `SpringExtension` builds a
  `MergedContextConfiguration`, which is the key into a JVM-wide context cache.
- `@SpringBootTest` starts the full application; it finds `@SpringBootConfiguration` by searching
  up packages. Web environments: `MOCK` (default, no server, use `@AutoConfigureMockMvc`),
  `RANDOM_PORT`, `DEFINED_PORT`, `NONE`.
- Nested `@TestConfiguration` adds beans; nested `@Configuration` replaces the application config.
- Slices (`@WebMvcTest`, `@WebFluxTest`, `@DataJpaTest`, `@JdbcTest`, `@JsonTest`,
  `@RestClientTest`) disable full auto-configuration, import a fixed list, and filter scanning.
  `@Bean` methods on the main class still load in every slice.
- `@WebMvcTest` + `MockMvc`/`MockMvcTester`: real MVC pipeline (mapping, binding, validation,
  advice, JSON) without a server. Security is included: use `@WithMockUser` and `csrf()`.
- `@WebFluxTest` + `WebTestClient`: reactive controllers; no `RouterFunction` detection.
- `@JsonTest` + `JacksonTester`: uses the app's real `ObjectMapper` config. `@RestClientTest` +
  `MockRestServiceServer`: intercepts clients built from Boot's builders; not `WebClient`.
- `@MockitoBean`/`@MockitoSpyBean` (Spring Framework 6.2, Boot 3.4) replace/wrap context beans;
  `@MockBean`/`@SpyBean` deprecated in 3.4, removed in 4.0. Mocks reset after each test.
- Each distinct mock set, property, profile or `@DynamicPropertySource` makes a new cache key.
  Default cache size 32 (LRU, `spring.test.context.cache.maxSize`). `@DirtiesContext` closes the
  context: one more start-up each time.
- Testcontainers runs real services in Docker; `@ServiceConnection` (Boot 3.1+) creates connection
  details from the container. Use `static` containers or container beans in a shared
  `@TestConfiguration`. `@DataJpaTest` needs `@AutoConfigureTestDatabase(replace = NONE)`.
- `@DynamicPropertySource`: static method, lazy suppliers, highest precedence; for values known only
  at run time.
- `RANDOM_PORT`: real server, `@LocalServerPort`, `TestRestTemplate` (returns 4xx/5xx rather than
  throwing); `@Transactional` does not roll back server-side work. Boot 4.0: add
  `@AutoConfigureTestRestTemplate` or use `RestTestClient`.

## Key takeaways {#key-takeaways}

- Choose a test style by asking what has to be real for the behaviour to be observable, then start
  no more than that.
- Slices give you real framework behaviour for one layer in a fraction of the start-up time of a
  full context; `@WebMvcTest` with MockMvc should cover every controller.
- `@MockitoBean` replaces beans inside a Spring context; use it at boundaries you do not own, and
  never in tests that do not need a context.
- Test against the database you run in production, using Testcontainers with `@ServiceConnection`
  or `@DynamicPropertySource`.
- Suite speed is mostly context-cache hit rate: standardise test configuration and treat
  `@DirtiesContext` as a last resort.
- `RANDOM_PORT` tests are the most realistic and the most expensive, and they need explicit data
  cleanup because the server's transactions commit.
