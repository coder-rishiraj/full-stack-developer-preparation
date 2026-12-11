---
summary: Spring Boot's test support lets you start the whole application or only the slice you are testing — the web layer, the JSON mapping — inside a JUnit test. You will learn what @SpringBootTest, @WebMvcTest and @JsonTest each load, how to replace beans with Mockito mocks safely, and how the test ApplicationContext cache decides whether your suite takes seconds or minutes.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what @SpringBootTest loads and choose the right web environment for a test
  - Write @WebMvcTest controller tests with MockMvc and mocked collaborators
  - Test JSON serialisation and deserialisation with @JsonTest and JacksonTester
  - Use @MockitoBean / @MockBean and their spy variants while avoiding their pitfalls
  - Explain how ApplicationContext caching works and debug a suite that starts too many contexts
---

## Introduction

A Spring Boot application is a graph of hundreds of beans: controllers, services, repositories, a `DataSource`, Jackson's `ObjectMapper`, security filters, auto-configured infrastructure. Plain unit tests ignore that graph — you call `new OrderService(fakeRepo)` and test logic. That is fast and should be most of your tests, but it cannot tell you whether the request mapping on a controller is right, whether the JSON your API returns has the field names clients expect, whether validation annotations fire, or whether the beans wire together at all.

**Spring Boot's test support** (`spring-boot-starter-test`) answers those questions by starting a real Spring `ApplicationContext` inside a JUnit 5 test. It offers two styles. **`@SpringBootTest`** starts (almost) the whole application. **Test slices** such as `@WebMvcTest`, `@DataJpaTest` and `@JsonTest` start only the beans relevant to one layer, which is faster and more focused. Around both sits a set of tools — mock beans, `MockMvc`, `JacksonTester` — and one piece of machinery that determines the speed of your entire suite: the **context cache**.

This lesson teaches each of these. Examples use Spring Boot 3.x (Spring Framework 6.x) with JUnit 5; where Spring Boot 3.4 and 4.0 changed things, the lesson says so.

## Before you start

- **Spring's ApplicationContext and beans** — what a bean and a context are. See [[c5-applicationcontext]] and [[c5-beans]].
- **Spring Boot auto-configuration** — `@SpringBootApplication` and how Boot configures beans for you. See [[c6-springbootapplication]].
- **JUnit 5 and Mockito** — test lifecycle, mocks and stubbing. See [[c13-junit]] and [[c13-mockito]].
- **REST controllers** — `@RestController`, request mapping and JSON binding. See [[c6-rest-controllers]].

## The intuition

Testing a Spring application is like testing a restaurant. You can taste a single sauce in a cup (a unit test). You can run the full kitchen with every station staffed and serve a real customer (`@SpringBootTest`). Or you can staff *only* the pass — the station where dishes are checked and handed out — with stand-ins for the cooks behind it, and check that orders are taken and plated correctly (`@WebMvcTest`). Each costs a different amount of setup, and each catches different mistakes.

The context cache is the restaurant staying open between customers. Opening the kitchen takes a while; if the next test needs the same kitchen, Spring reuses it. If a test asks for one change — a different cook at one station — Spring must open a whole second kitchen.

## How Spring test support works internally

JUnit 5 runs Spring tests through the **`SpringExtension`**, which every Spring Boot test annotation registers for you via `@ExtendWith`. For each test class the extension asks the **TestContext framework** to:

1. **Build the merged configuration** for the class: which configuration classes, active profiles, properties and *context customizers* (mock beans, dynamic properties, slice filters) apply. This value is the `MergedContextConfiguration`.
2. **Look it up in the context cache.** If an identical configuration has been loaded before in this JVM, reuse that context. Otherwise create and refresh a new one — the expensive step — and store it.
3. **Prepare the test instance**: inject `@Autowired` fields from the context, and run test execution listeners (mock reset, transactions, `@Sql` scripts, `@DirtiesContext` handling).

```mermaid title="From test class to running test"
flowchart TD
  A["Test class annotations"] --> B["MergedContextConfiguration"]
  B --> C{"In context cache?"}
  C -->|"yes"| D["Reuse context"]
  C -->|"no"| E["Create and refresh context (seconds)"]
  E --> F["Store in cache"]
  F --> D
  D --> G["Inject fields, run listeners, run test"]
```

Every concept below — what a slice loads, what a mock bean does, why one test makes the suite slow — follows from these three steps.

## @SpringBootTest {#c13-springboottest}

**`@SpringBootTest`** is the annotation that starts your **full application context** in a test: it finds your `@SpringBootApplication` class and creates the same beans, auto-configuration and property sources the application would use at runtime, with test-specific additions. It is the broadest Spring test, used to check that the application wires together and that whole request flows work.

### How it finds your configuration

If you do not name configuration classes, `@SpringBootTest` searches upward from the test's package for a class annotated `@SpringBootConfiguration` (which `@SpringBootApplication` includes). A test in `com.example.orders.api` finds `com.example.OrderApplication`. This is one reason to keep the application class in the root package: a test in a package that is not under it finds nothing and fails with `Unable to find a @SpringBootConfiguration`.

### Web environments

The `webEnvironment` attribute decides whether a real server starts:

| Value | What starts | How to call it |
|---|---|---|
| `MOCK` (default) | Web context with a mock servlet environment; no server, no port | `MockMvc` (add `@AutoConfigureMockMvc`) |
| `RANDOM_PORT` | Embedded server (Tomcat by default) on a random free port | `TestRestTemplate`, `WebTestClient` or any HTTP client; `@LocalServerPort` gives the port |
| `DEFINED_PORT` | Embedded server on `server.port` (8080 by default) | As above; risks port clashes |
| `NONE` | Non-web context | Call beans directly |

`RANDOM_PORT` gives the most realistic test: a real HTTP request goes through the real servlet container, filters, message converters and error handling.

```java title="OrderApiIT.java"
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderApiIT {

    @Autowired TestRestTemplate rest;   // pre-configured with the random port

    @Test
    void createsAndFetchesOrder() {
        ResponseEntity<OrderDto> created =
            rest.postForEntity("/orders", new CreateOrder("book-1", 2), OrderDto.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        OrderDto fetched = rest.getForObject("/orders/" + created.getBody().id(), OrderDto.class);
        assertThat(fetched.quantity()).isEqualTo(2);
    }
}
```

Behind this test, Spring Boot starts the full context including Tomcat, the `TestRestTemplate` sends real HTTP to `localhost:<random port>`, and the response is deserialised by Jackson. If the application uses a database, it must be reachable — typically a PostgreSQL container (see [[c13-testcontainers]]).

> [!WARNING] @Transactional rollback does not cover a real server
> With `MOCK`, `@Transactional` on a test method rolls back database changes because the request runs on the test's thread. With `RANDOM_PORT` or `DEFINED_PORT` the request runs on a server thread in its own transaction, which commits. Data persists between tests unless you clean it up.

### Customising the context

- `properties = "feature.x=true"` or `@TestPropertySource` adds properties with high precedence. `@ActiveProfiles("test")` activates `application-test.yml`.
- A nested static class annotated **`@TestConfiguration`** adds beans *in addition to* the application's (a plain nested `@Configuration` would replace the search for the main configuration). Top-level `@TestConfiguration` classes are imported explicitly with `@Import`.
- `@DynamicPropertySource` registers properties whose values are only known at runtime, such as a container's port.
- `classes = {...}` limits the context to specific configuration classes when the full application is not needed.

### When to use it

Use `@SpringBootTest` for a small number of end-to-end-within-one-service tests: happy paths through the real stack, startup smoke tests, security configuration checks. Do not use it for every controller or repository test. Each one costs a full context (seconds), and if their configurations differ, a separate context each.

## @WebMvcTest {#c13-webmvc-test}

**`@WebMvcTest`** is a **test slice** for the Spring MVC web layer: it starts a context containing only the beans needed to handle HTTP requests — controllers, controller advice, filters, converters, Jackson — and none of your services or repositories. You test request mapping, validation, status codes, headers and JSON responses through **`MockMvc`**, with collaborators replaced by mocks.

### What the slice loads

`@WebMvcTest` turns off full auto-configuration and component scanning and enables only:

- `@Controller` and `@RestController` beans (all of them, or only those you list: `@WebMvcTest(OrderController.class)`),
- `@ControllerAdvice`, `@JsonComponent`, `Converter`/`GenericConverter`, `Filter`, `HandlerInterceptor`, `WebMvcConfigurer`, `HandlerMethodArgumentResolver` beans,
- auto-configuration for MVC, Jackson, validation, Spring Security (if on the classpath) and `MockMvc`.

It does **not** load `@Service`, `@Repository` or plain `@Component` beans, nor a `DataSource`. A controller that depends on `OrderService` will fail to start unless you supply one, usually as a mock.

### A controller test

```java title="OrderControllerTest.java"
@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;     // Spring Boot 3.4+; @MockBean before that

    @Test
    void returnsOrderAsJson() throws Exception {
        given(orders.find(42L)).willReturn(Optional.of(new OrderDto(42L, "book-1", 2)));

        mvc.perform(get("/orders/42").accept(MediaType.APPLICATION_JSON))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.id").value(42))
           .andExpect(jsonPath("$.sku").value("book-1"));
    }

    @Test
    void rejectsInvalidQuantity() throws Exception {
        mvc.perform(post("/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"book-1\",\"quantity\":0}"))
           .andExpect(status().isBadRequest());

        then(orders).shouldHaveNoInteractions();   // validation stopped it first
    }
}
```

`mvc.perform(...)` does not open a socket. It builds a mock HTTP request and passes it through Spring's `DispatcherServlet` in the same thread: filters, handler mapping, argument resolution, `@Valid` validation, the controller method, exception handlers, Jackson. So the second test genuinely proves that `@Min(1)` on `quantity` is enforced and that the `@ControllerAdvice` turns the failure into a 400 — without starting Tomcat or touching a database. A slice context starts much faster than the full application because it contains a fraction of the beans.

### Security in slices

If Spring Security is on the classpath, `@WebMvcTest` includes your `SecurityFilterChain` beans, so unauthenticated requests get 401 or 403. Use `@WithMockUser` (from `spring-security-test`) or MockMvc's `with(user(...))`/`with(jwt())` request post-processors to authenticate, and `.with(csrf())` for state-changing requests when CSRF is enabled. Tests that fail with an unexpected 401 or 403 are almost always this. See [[c13-auth-in-api-tests]].

### Limits

`MockMvc` runs the servlet layer, not a server: no real network, no servlet container error pages, and behaviour specific to Tomcat (connectors, HTTP/2) is not exercised. For reactive applications the equivalent slice is `@WebFluxTest` with `WebTestClient`. The full `MockMvc` API is covered in [[c13-mockmvc]].

> [!NOTE] Spring Boot 4 modules
> Spring Boot 4.0 (2025) split auto-configuration into technology-specific modules, and the test slices moved with them; for example `@WebMvcTest` now lives in the `spring-boot-webmvc-test` module. The annotation works the same way; imports and dependencies differ.

## @JsonTest {#c13-json-test}

**`@JsonTest`** is a test slice that starts only the JSON infrastructure — Jackson's `ObjectMapper` with all your customisations, `@JsonComponent` serialisers and any Jackson `Module` beans — so you can test exactly how your objects turn into JSON and back. It is the fastest way to pin down your API's wire format.

### Why test JSON separately

The JSON your API produces is a contract with clients (see [[c13-contract-testing]]), and it is shaped by many things far from the class itself: `spring.jackson.*` properties, naming strategies, `@JsonProperty`, `@JsonInclude`, date and time modules, custom serialisers. Renaming a Java field silently renames the JSON property. A `@JsonTest` fails at that moment, with a precise message, rather than when a client breaks.

### JacksonTester

`@JsonTest` auto-configures **`JacksonTester<T>`** fields, which wrap the application's `ObjectMapper` and produce AssertJ-friendly results:

```java title="OrderDtoJsonTest.java"
@JsonTest
class OrderDtoJsonTest {

    @Autowired JacksonTester<OrderDto> json;

    @Test
    void serialisesWithExpectedFieldNames() throws Exception {
        var dto = new OrderDto(42L, "book-1", 2, Instant.parse("2025-03-01T10:15:30Z"));

        JsonContent<OrderDto> written = json.write(dto);

        assertThat(written).extractingJsonPathNumberValue("$.id").isEqualTo(42);
        assertThat(written).extractingJsonPathStringValue("$.placedAt")
                           .isEqualTo("2025-03-01T10:15:30Z");
        assertThat(written).doesNotHaveJsonPath("$.internalNotes");
    }

    @Test
    void deserialisesFromClientPayload() throws Exception {
        String body = """
            {"id": 42, "sku": "book-1", "quantity": 2, "placedAt": "2025-03-01T10:15:30Z"}
            """;

        assertThat(json.parseObject(body).quantity()).isEqualTo(2);
    }
}
```

`json.write(dto)` serialises using *the application's* mapper — not a fresh `new ObjectMapper()`, which would miss your configuration and is the most common mistake in hand-rolled JSON tests. `JsonContent` supports JSON path assertions, `isEqualToJson(...)` with a string or a classpath file (lenient comparison: field order and extra whitespace ignored), and `isStrictlyEqualToJson(...)` when you want exact structure. `parse` and `parseObject` go the other way.

The `placedAt` assertion is a typical win: with Spring Boot's default `WRITE_DATES_AS_TIMESTAMPS=false`, an `Instant` is written as an ISO-8601 string; if someone changes that setting, the test fails rather than every client.

`@JsonTest` also provides `GsonTester` and `JsonbTester` for those libraries, and `BasicJsonTester` for raw JSON strings.

## @MockBean / @SpyBean pitfalls {#c13-mockbean-spybean}

**`@MockBean`** and **`@SpyBean`** are Spring Boot annotations that put a Mockito **mock** (a fake whose methods return defaults until stubbed) or **spy** (a wrapper around the real bean that records calls and can override some methods) *into the application context*, replacing or wrapping the bean of that type. Any bean that depends on it — a controller, a service — receives the mock instead of the real thing.

> [!IMPORTANT] Version note
> Spring Framework 6.2 introduced **`@MockitoBean`** and **`@MockitoSpyBean`** as the core replacements. Spring Boot 3.4 deprecated `@MockBean` and `@SpyBean`, and Spring Boot 4.0 removed them. The behaviour and pitfalls below apply to both pairs; new code should use `@MockitoBean`.

### How they differ from Mockito's @Mock

Mockito's `@Mock` creates a mock in the test only; nothing in Spring knows about it. `@MockitoBean` changes the *context*: it registers a bean definition override before the context is refreshed. That difference is the source of every pitfall.

### Pitfall 1: every new combination is a new context

Mock beans are part of the cache key. Class A mocks `PaymentClient`; class B mocks `PaymentClient` and `EmailSender`; class C mocks nothing. That is three different contexts, each started from scratch. In a large suite where each test class mocks whatever it happens to need, the cache hit rate collapses and the suite spends most of its time starting Spring. The fix is to standardise: a shared base class or a meta-annotation declaring the same set of mock beans for all tests of a kind, so they share one context.

### Pitfall 2: shared state and resets

A mock bean lives in a cached context shared by later tests. Spring resets mock beans after each test method by default (`MockReset.AFTER`), clearing stubbing and recorded interactions. Beans that are *not* mocks but hold state — an in-memory cache, a counter, a fake clock — are not reset and leak between tests. And a mock you create yourself with `Mockito.mock()` and register via `@TestConfiguration` is not reset automatically unless you configure `MockReset`.

### Pitfall 3: spies on proxied beans

A spy wraps the real bean. If the bean is proxied by Spring — `@Transactional`, `@Cacheable`, `@Async` or any aspect — the spy must work with the proxy, not the raw object. `@MockitoSpyBean` handles this, but hand-rolled `Mockito.spy(bean)` on a proxy, or on a final class, does not behave as expected. Also remember that a spy *calls the real method* unless stubbed with `doReturn(...).when(spy).method()`; the `when(spy.method())` form calls the real method once during stubbing, which can have side effects.

### Pitfall 4: mocking too much

A `@SpringBootTest` with six mock beans is not an integration test any more; it is a slow unit test that also starts Spring. Every mocked collaborator is a place where the test agrees with your assumptions instead of reality. Use mock beans mostly in slices (mocking the service behind a controller) and for true external boundaries (a third-party HTTP client); prefer real collaborators inside the service (see [[c13-when-not-to-mock]]).

### Pitfall 5: the wrong target

`@MockitoBean` replaces a bean *by type* (optionally by name). If two beans of the type exist, you must say which, or the test fails at startup. If no bean exists, one is added — so a typo in the type silently adds an unused mock while the real bean keeps running. Verify interactions to make sure the mock is the one being called. Also, `@MockitoBean` fields belong in test classes (or their superclasses and `@Nested` enclosing classes), not inside `@Configuration` classes; the old `@MockBean` allowed configuration classes, which is one migration difference to watch.

## ApplicationContext caching and @DirtiesContext {#c13-context-caching}

**ApplicationContext caching** is the Spring TestContext framework's habit of keeping each test context it creates in a static, JVM-wide cache and reusing it for any later test class with an identical configuration. **`@DirtiesContext`** is the annotation that tells Spring a test has corrupted its context, so the context must be closed and removed from the cache. Together they decide how many times your suite pays the cost of starting Spring.

### What makes up the cache key

The key is the `MergedContextConfiguration`, which includes:

- the configuration classes or XML locations, and the context loader,
- context initializers,
- active profiles,
- property sources and inlined properties (`@TestPropertySource`, `@SpringBootTest(properties=...)`),
- **context customizers**: mock and spy bean definitions, `@DynamicPropertySource` methods, `@Import`ed test configuration, slice include/exclude filters,
- the parent context, if any.

Two test classes share a context only when *all* of these are equal. The following model shows the effect:

```java title="ContextCacheDemo.java"
import java.util.*;

public class ContextCacheDemo {
    // A simplified model of Spring's cache key (MergedContextConfiguration):
    // the parts of a test class's setup that change what the context contains.
    record Key(String config, Set<String> profiles, Set<String> mockedBeans,
               Map<String, String> properties) {}

    static final Map<Key, String> cache = new HashMap<>();
    static int loads = 0;

    static void runTestClass(String testClass, Key key) {
        String ctx = cache.computeIfAbsent(key, k -> "context#" + (++loads));
        System.out.printf("%-22s -> %s%n", testClass, ctx);
    }

    public static void main(String[] args) {
        Key base = new Key("App", Set.of("test"), Set.of(), Map.of());
        Key mockPayments = new Key("App", Set.of("test"), Set.of("PaymentClient"), Map.of());
        Key otherProp = new Key("App", Set.of("test"), Set.of(),
                                Map.of("feature.x", "true"));

        runTestClass("OrderApiIT", base);
        runTestClass("InventoryApiIT", base);
        runTestClass("CheckoutIT", mockPayments);
        runTestClass("RefundIT", mockPayments);
        runTestClass("FeatureXIT", otherProp);
        System.out.println("contexts started: " + loads);
    }
}
```

```output
OrderApiIT             -> context#1
InventoryApiIT         -> context#1
CheckoutIT             -> context#2
RefundIT               -> context#2
FeatureXIT             -> context#3
contexts started: 3
```

This is a model, not Spring's code, but it behaves the same way: `computeIfAbsent` loads a context only when the key is new. Five test classes cost three context starts. Adding one mock bean (`CheckoutIT`) or one property (`FeatureXIT`) is enough to require a new context, while classes with identical setup (`OrderApiIT`, `InventoryApiIT`) share one. In a real suite, where a context may take five to fifteen seconds, the difference between 3 and 30 distinct configurations is minutes of build time.

### Size and eviction

The cache holds at most **32 contexts** by default; set `spring.test.context.cache.maxSize` (as a JVM system property or in a `spring.properties` file) to change it. When full, the least recently used context is closed and evicted. Each cached context keeps its beans, thread pools, connection pools and possibly an embedded server alive, so dozens of contexts can exhaust memory or database connections — another reason to keep configurations few. The cache is per JVM: build tools that fork a new JVM per test class (`forkCount` with `reuseForks=false`) get no caching at all.

To see what happens, set the log level of `org.springframework.test.context.cache` to `DEBUG`; Spring then logs cache statistics (size, hit and miss counts) as contexts are retrieved and stored.

### @DirtiesContext

Some tests change the context in ways that would break later tests: they modify a singleton bean's state, change a property on a live bean, or shut down a component. `@DirtiesContext` marks that the context must be thrown away:

| Usage | Context closed |
|---|---|
| `@DirtiesContext` on a class (default `classMode = AFTER_CLASS`) | After the class finishes |
| `classMode = AFTER_EACH_TEST_METHOD` | After every test method in the class |
| `classMode = BEFORE_CLASS` / `BEFORE_EACH_TEST_METHOD` | Before, to get a fresh context |
| On a method (default `methodMode = AFTER_METHOD`) | After that method |

It is correct and sometimes necessary, but it is the most expensive annotation in Spring testing: the next test class with that configuration must start a new context. `AFTER_EACH_TEST_METHOD` on a class with 20 tests means 20 context starts. Treat `@DirtiesContext` as a sign that the test or the bean has a state problem worth fixing: reset the state in `@AfterEach`, use unique data, or redesign the bean to avoid mutable global state. See also [[c5-dirties-context]].

### A checklist for a slow suite

1. Turn on cache debug logging and count distinct contexts.
2. Group mock beans and properties into a few shared base classes or meta-annotations.
3. Replace per-class `@DynamicPropertySource` values with shared singleton containers so they are identical.
4. Remove `@DirtiesContext` where state can be reset another way.
5. Move tests that do not need Spring to plain unit tests, and tests that need one layer to slices.

## In real systems

A typical Spring Boot service's test suite looks like this: hundreds of plain unit tests for domain logic; `@WebMvcTest` classes per controller with the service mocked; `@DataJpaTest` repository tests against a PostgreSQL container ([[c13-datajpatest]]); a handful of `@JsonTest` classes for public DTOs; and a few `@SpringBootTest(RANDOM_PORT)` tests that drive key flows end to end within the service, all extending one base class so they share one context. Teams watch the number of contexts started as closely as test count, because it dominates CI time.

## Trade-offs and alternatives

| Test style | Starts | Catches | Typical cost |
|---|---|---|---|
| Plain unit test | Nothing | Logic errors | Milliseconds |
| `@JsonTest` | Jackson only | Wire format drift | Fast slice |
| `@WebMvcTest` | MVC layer | Mapping, validation, status codes, error handling, security rules | Slice: well under the full app |
| `@SpringBootTest` (`MOCK`) | Whole app, mock servlet | Wiring, configuration, cross-layer flows | Full context |
| `@SpringBootTest` (`RANDOM_PORT`) | Whole app + server | Real HTTP, filters, container behaviour | Full context + server |

Slices trade realism for speed: a `@WebMvcTest` cannot notice that the real `OrderService` throws an exception the controller does not handle. That is why you keep a few full tests on top.

## Common mistakes

> [!MISTAKE] Using @SpringBootTest for everything
> A suite of 200 `@SpringBootTest` classes, each with slightly different mocks, can start dozens of contexts and take tens of minutes. Use slices for layer tests and keep full-context tests few and identically configured.

- **Expecting `@WebMvcTest` to load services.** The context fails with "No qualifying bean of type OrderService". Mock it or `@Import` it deliberately.
- **Creating `new ObjectMapper()` in JSON tests**, which ignores the application's Jackson configuration. Use `@JsonTest` and `JacksonTester`.
- **Relying on `@Transactional` rollback with `RANDOM_PORT`.** The server's transaction commits; clean up explicitly.
- **`@DirtiesContext` as a fix for flaky tests.** It hides shared-state bugs and multiplies context starts.
- **Assuming a `@MockitoBean` replaced the right bean** when there are several of that type or none at all.

## Interview perspective

**"What is the difference between @SpringBootTest and @WebMvcTest?"** Full context versus web-layer slice; what each loads; when to use each; MockMvc runs the dispatcher in-thread without a server.

**"Why is our Spring test suite slow?"** Context cache misses caused by varied mock beans, properties and `@DirtiesContext`; how to diagnose with cache logging; how to fix with shared configurations. This answer distinguishes candidates who have maintained a real suite.

**"@MockBean versus @Mock?"** Context-level replacement versus a local object; the cache-key consequence; the Spring Boot 3.4 deprecation in favour of `@MockitoBean`.

**Follow-up: "Does @Transactional roll back in a RANDOM_PORT test?"** No — explain threads and transactions.

```quiz
Q: A @WebMvcTest(OrderController.class) fails with "No qualifying bean of type OrderService". Why?
- [ ] OrderController is not annotated @RestController
- [x] The web slice does not load @Service beans, so the controller's dependency must be provided, usually as a mock bean
- [ ] MockMvc was not autowired
- [ ] @WebMvcTest needs webEnvironment = RANDOM_PORT
> Slices load only the beans of one layer. Services and repositories are excluded on purpose so the test focuses on web behaviour; supply collaborators with @MockitoBean (or @MockBean before Boot 3.4) or import them explicitly.
```

```quiz
Q: Ten test classes share identical configuration except that one adds a @MockitoBean for EmailSender. How many contexts does the cache need?
- [ ] One — mock beans are added after the context starts
- [x] Two — mock bean definitions are part of the cache key
- [ ] Ten — each class always gets its own context
- [ ] Eleven — one per class plus a base context
> Mock beans change the bean definitions, so they are context customizers in the MergedContextConfiguration. Nine classes share one context; the class with the extra mock needs a second.
```

```quiz
Q: Why does @Transactional on a @SpringBootTest(webEnvironment = RANDOM_PORT) test method not roll back data saved by the endpoint it calls?
- [ ] RANDOM_PORT disables transactions
- [ ] The rollback happens but the cache hides it
- [x] The request runs on a server thread in its own transaction, separate from the test's transaction
- [ ] TestRestTemplate commits every transaction explicitly
> Spring transactions are bound to a thread. The test-managed transaction lives on the test thread, while Tomcat handles the HTTP request on another thread whose transaction commits normally.
```

## Practice

1. Write a `@WebMvcTest` for a `POST /orders` endpoint covering 201 with a `Location` header, 400 for invalid input, and 404 when the service throws `NotFoundException` handled by `@ControllerAdvice`.
2. Write a `@JsonTest` that pins the exact JSON of a DTO using a classpath file and `isEqualToJson`, then rename a field and read the failure message.
3. Take a suite with several `@SpringBootTest` classes, enable `org.springframework.test.context.cache` debug logging, count the contexts, and reduce the count by consolidating mock beans.
4. Extend `ContextCacheDemo` with a `@DirtiesContext` operation that removes a key, and show how it increases the number of loads.

## Quick revision {#quick-revision}

- `SpringExtension` builds `MergedContextConfiguration`, checks the context cache, then injects and runs listeners.
- `@SpringBootTest`: full app; finds `@SpringBootConfiguration` upwards; `webEnvironment` `MOCK` (default), `RANDOM_PORT`, `DEFINED_PORT`, `NONE`.
- `RANDOM_PORT` + `TestRestTemplate`/`WebTestClient` = real HTTP; test `@Transactional` does not roll back server work.
- `@TestConfiguration` adds beans; `@TestPropertySource`, `properties`, `@ActiveProfiles`, `@DynamicPropertySource` customise.
- `@WebMvcTest`: controllers, advice, filters, converters, Jackson, validation, security, `MockMvc`; no services or repositories.
- `@JsonTest`: application `ObjectMapper`, `@JsonComponent`; `JacksonTester.write/parse`, JSON path and `isEqualToJson`.
- `@MockitoBean`/`@MockitoSpyBean` (Framework 6.2) replace `@MockBean`/`@SpyBean` (deprecated Boot 3.4, removed Boot 4.0).
- Mock beans are in the cache key; reset after each test by default; spies call real methods.
- Cache key: config classes, initializers, profiles, properties, customizers (mocks, dynamic properties), parent.
- Cache: per JVM, default max 32, LRU; debug log `org.springframework.test.context.cache`.
- `@DirtiesContext` closes the context (default after class); expensive, usually a smell.

## Key takeaways {#key-takeaways}

- Choose the narrowest test that can catch the bug: unit test, then slice, then full context.
- `@WebMvcTest` and `@JsonTest` test the web layer and wire format quickly by loading only those beans.
- `@SpringBootTest` proves the application wires and works end to end; keep these tests few and identically configured.
- Mock beans replace beans in the context, so every new combination costs a new context; standardise them.
- The context cache, not the number of tests, usually decides how long a Spring suite takes; measure it and remove what defeats it, including unnecessary `@DirtiesContext`.
