---
summary: An API is a promise to clients you do not control. You will learn how to change a Spring Boot REST API without breaking that promise — which changes are safe, how to run several versions side by side with URI, header or media-type versioning (including Spring Framework 7's built-in support), how to retire old versions with Deprecation and Sunset headers, and how to prove compatibility with tests.
difficulty: intermediate
minutes: 65
objectives:
  - Classify a proposed API change as additive or breaking and justify the classification
  - Compare URI, header, query-parameter and media-type versioning and choose one for a given API
  - Configure Spring Framework 7 / Spring Boot 4 API versioning and map handlers to versions and baselines
  - Design versioned controllers and DTOs that share one service layer
  - Plan a deprecation and sunset timeline using the Deprecation and Sunset headers and usage metrics
  - Write compatibility and contract tests that catch breaking changes before release
---

## Introduction

When you change a method signature inside one Java program, the compiler finds every caller and refuses to build until each one is fixed. An HTTP API has no such safety net. Its callers are mobile apps installed on phones you cannot update, partner systems deployed on someone else's schedule, and scripts written by people you have never met. If you rename a JSON field from `name` to `fullName` and deploy, nothing fails on your side. The failures happen later, in other people's code, often as a quiet `null` rather than an error.

**API evolution** is the discipline of changing an API while keeping existing clients working. It has two halves. The first is preferring changes that old clients cannot notice — adding an optional field, adding an endpoint. The second, for changes that cannot be made safe, is **API versioning**: serving the old contract and the new contract at the same time, letting each client say which one it wants, and eventually retiring the old one on a published timeline.

This lesson covers both halves for Spring Boot. You will learn the rules for what breaks a client, the four common ways to carry a version in a request, the first-class versioning support added in Spring Framework 7 (Spring Boot 4), how to structure controllers and Data Transfer Objects (DTOs) so versions do not duplicate business logic, how to announce and enforce retirement, and how to test that you kept your promises.

## Before you start

- **REST controllers** — `@RestController`, `@GetMapping`, path variables. See [[c6-rest-controllers]].
- **DTOs** — why the API speaks in records rather than entities, and how Jackson maps them. See [[c6-dtos]].
- **HTTP basics** — headers, status codes, content negotiation with `Accept`. See [[c4-http-message]] and [[c4-status-codes]].
- **HTTP caching** helps for one section, since some versioning schemes affect caches. See [[c4-http-caching]].

## The intuition

Think of an electrical socket standard. Manufacturers can add features to a socket — a USB port beside it, a child-safety shutter — and every existing plug still fits. What they cannot do is move the pins. When a country does change its standard, it does not swap every socket overnight: new buildings get the new socket, old ones keep working, adapters exist for years, and only after a long announced period does the old standard stop being installed.

An API works the same way. Additive changes are the USB port: existing clients never touch the new part. Breaking changes are moving the pins: they require a new version running alongside the old one, an adapter layer (your versioned controllers and DTOs), and a migration window with a public end date. The analogy stops at one point: a socket cannot tell you who is still using it, while an API can and should — usage metrics per version are what make retirement decisions safe.

## Breaking vs additive changes {#c6-breaking-vs-additive}

A **breaking change** is any change after which a correctly written existing client can behave incorrectly. An **additive change** (also called backward compatible) is one an existing client cannot observe, as long as that client follows reasonable rules. The definition depends on the phrase "correctly written", so the first job is to agree what clients may assume.

The rule most APIs adopt is the **tolerant reader**: clients ignore response fields they do not recognise, do not depend on field order, and do not fail on enum values or links they do not know — provided the API documents that such additions may happen. Under that rule, adding a field to a response is safe. Without it, even adding a field can break a client: a Jackson `ObjectMapper` configured with `FAIL_ON_UNKNOWN_PROPERTIES` enabled throws on any unknown property. (Spring Boot's auto-configured mapper disables that feature, but a client written outside Spring may not.) So the first step in API evolution is writing the tolerance rule into your API documentation.

The following program shows the difference from a client's point of view. The client reads `id` and `name` and ignores everything else.

```java title="CompatDemo.java"
import java.util.*;

public class CompatDemo {
    // What a v1 client reads from the response; it ignores anything else.
    static String renderV1Client(Map<String, Object> json) {
        return json.get("id") + " " + json.get("name");
    }

    public static void main(String[] args) {
        Map<String, Object> original = Map.of("id", 7, "name", "Ada");

        Map<String, Object> additive = new LinkedHashMap<>(original);
        additive.put("email", "ada@example.com");      // new optional field

        Map<String, Object> rename = new LinkedHashMap<>();
        rename.put("id", 7);
        rename.put("fullName", "Ada");                 // "name" renamed

        System.out.println("original: " + renderV1Client(original));
        System.out.println("additive: " + renderV1Client(additive));
        System.out.println("rename:   " + renderV1Client(rename));
    }
}
```

```output
original: 7 Ada
additive: 7 Ada
rename:   7 null
```

The additive response renders identically. The rename produces `7 null` — no exception, no log line on the server, a corrupted screen on the client. This is why breaking changes are dangerous: they rarely fail loudly.

Direction matters. For **responses**, the server writes and the client reads, so the server may add fields but must not remove, rename or retype them. For **requests**, the client writes and the server reads, so the rules invert: the server may start *accepting* a new optional field, but must not start *requiring* one, because old clients will not send it.

| Change | Classification | Why |
|---|---|---|
| Add an optional response field | Additive | Tolerant readers ignore it |
| Add a new endpoint or HTTP method | Additive | No existing call changes |
| Accept a new optional request field with a default | Additive | Old requests still valid |
| Remove or rename a response field | Breaking | Old readers get `null` or fail |
| Change a field's type (`"42"` to `42`, number to object) | Breaking | Deserialization fails or misreads |
| Make an optional request field required | Breaking | Old requests now get `400` |
| Tighten validation (max length 100 to 50) | Breaking | Previously valid input is rejected |
| Change a status code (`200` to `201`, `404` to `204`) | Breaking | Clients branch on status |
| Change error body shape | Breaking | Clients parse errors too |
| Change meaning while keeping shape (amount in cents instead of units) | Breaking, and the worst kind | Nothing fails; data is silently wrong |
| Add an enum value to a response | Depends | Safe only if clients were told to tolerate unknown values |
| Change default sort order or page size | Usually breaking | Clients relied on observed behaviour |

The last row points at a hard truth sometimes called Hyrum's law: with enough users, every observable behaviour of your API — ordering, timing, the exact text of error messages — will be depended on by somebody. You cannot avoid that entirely, but you can reduce it by documenting what is guaranteed and what is not.

Many apparently breaking changes can be made additive with the **expand and contract** pattern. To rename `name` to `fullName`: first *expand* by returning both fields with the same value; announce that `name` is deprecated; watch metrics or logs until no client reads it (or until the announced date); then *contract* by removing `name` — and that final step is a breaking change that belongs in the next major version. Expand-and-contract turns one big break into a long period of compatibility, which is usually what clients want.

> [!TIP] Prefer evolution over versions
> A new version doubles the surface you test, document and secure. Most changes can be made additive with optional fields, new endpoints, or expand-and-contract. Reserve a version bump for changes that truly cannot be made compatible.

## Ways to carry a version {#c6-uri-header-media-versioning}

When a breaking change is unavoidable, the server must run two contracts at once and every request must say which one it wants. There are four common places to put that version, and each one is a design decision with consequences for routing, caching and tooling.

**URI path versioning** puts the version in the path: `GET /api/v1/users/7` and `GET /api/v2/users/7`. It is the most common choice for public APIs because it is visible everywhere — in logs, in browser address bars, in `curl` commands, in API gateway routing rules. Caches work without any extra configuration, because the two versions are literally different URLs. The cost is philosophical and practical: REST treats a URL as the identity of a resource, and user 7 is the same user in both versions, so two URLs for one resource is impure. Practically, links stored by clients embed the version, so a client moving to v2 must rewrite every stored URL.

**Request header versioning** uses a custom header, such as `API-Version: 2` (older APIs often use `X-API-Version`; the `X-` prefix is discouraged by RFC 6648 but still widespread). URLs stay clean and stable. The costs are discoverability — you cannot test it by pasting a URL into a browser — and caching. A shared cache keys responses by URL by default; if v1 and v2 share a URL, the server must send `Vary: API-Version` so the cache stores them separately. Forget it, and a Content Delivery Network (CDN) can serve a cached v2 body to a v1 client.

**Query parameter versioning** uses `?version=2`. It is easy to try in a browser and caches handle it automatically because the query string is part of the cache key. It is also easy to omit by accident, and it mixes a protocol concern with the resource's own filter parameters.

**Media-type versioning** (content negotiation) puts the version in the `Accept` header, either as a vendor type — `Accept: application/vnd.example.v2+json` — or as a parameter — `Accept: application/json;version=2`. This is the most "RESTful" option: the resource has one URL and the client asks for a representation of it. The response's `Content-Type` echoes the version, which makes it self-describing. Its costs are the same as header versioning plus discipline: every client must set `Accept` precisely, and the server needs `Vary: Accept`.

| Strategy | Example | Strengths | Costs |
|---|---|---|---|
| URI path | `/api/v2/users/7` | Visible, trivial routing and caching, works in a browser | Several URLs per resource; stored links embed the version |
| Request header | `API-Version: 2` | Clean, stable URLs | Needs `Vary`; not browser-testable; easy to forget a default |
| Query parameter | `/users/7?version=2` | Simple, cache-friendly | Easy to omit; mixed with filters |
| Media type | `Accept: application/vnd.example.v2+json` | One URL, self-describing responses | Strict client discipline; needs `Vary: Accept` |

Whatever you choose, decide two rules up front. First, **what happens when no version is sent** — reject with `400`, or apply a default. Defaulting to the *latest* version is dangerous: the day you release v3, every client that never sent a version is silently upgraded and possibly broken. Defaulting to a fixed version, or requiring one, is safer. Second, **what version numbers mean**. Most APIs version only on breaking changes, so `v1` and `v2` are major versions; some use `major.minor` so additive releases are also visible. A version in the request body is not a real option: the server would have to parse the body before it knows how to parse the body, and `GET` requests have no body.

Before Spring Framework 7, Spring MVC offered building blocks for each strategy rather than a versioning feature. URI versioning is a class-level `@RequestMapping("/api/v2/users")`. Header versioning used the `headers` condition, and media-type versioning used `produces`:

```java title="LegacyVersionMappings.java (fragment inside a @RestController)"
// Header condition: matched only when the request has exactly this header value.
@GetMapping(path = "/users/{id}", headers = "X-API-Version=2")
public UserResponseV2 getV2(@PathVariable long id) { /* ... */ }

// Media type: chosen through content negotiation on the Accept header.
@GetMapping(path = "/users/{id}", produces = "application/vnd.example.v2+json")
public UserResponseV2 getV2Media(@PathVariable long id) { /* ... */ }
```

These still work in every Spring version and are worth recognising in existing code. Their weaknesses are that each mapping repeats the version, nothing validates that a requested version exists (an unknown version simply finds no handler and gets `404` or `406`), and there is no notion of "this handler serves v2 and everything after it". Spring Framework 7 addresses exactly those gaps.

## Spring Framework 7 API versioning {#c6-framework7-api-versioning}

Spring Framework 7.0 (released November 2025, the base of Spring Boot 4.0) added **first-class API versioning** to Spring MVC and WebFlux. Instead of encoding the version into each mapping's path or headers, you configure once *where* the version comes from, and then declare on each handler *which* version it serves using a new `version` attribute on `@RequestMapping` and its shortcuts. This section describes the 7.0 API; it is not available in Spring Boot 3.x (Framework 6.x), where the techniques from the previous section remain the way to go.

The feature has four parts. An **`ApiVersionResolver`** extracts the raw version string from the request — from a header, a query parameter, a path segment or a media-type parameter. An **`ApiVersionParser`** turns that string into a comparable value; the default semantic parser accepts forms such as `1`, `1.2` and `1.2.3`, so versions compare numerically (`1.10` is newer than `1.9`). The **supported versions** list says which versions the server accepts; a request for any other version is rejected with `400 Bad Request` before handler mapping. Finally, **handler mapping** picks the handler whose `version` best matches the request.

### Configuring it

In plain Spring MVC you configure it through `WebMvcConfigurer`:

```java title="WebConfig.java (Spring Framework 7)"
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void configureApiVersioning(ApiVersionConfigurer configurer) {
        configurer
            .useRequestHeader("API-Version")   // where the version is read from
            .addSupportedVersions("1.0", "1.1", "1.2")
            .setDefaultVersion("1.0");          // used when the header is absent
    }
}
```

The configurer also offers `useQueryParam("version")`, `usePathSegment(index)` (the index of the path segment holding the version, counting from zero, as in `/api/{version}/users`), and `useMediaTypeParameter(mediaType, "version")`. You can register more than one resolver; they are tried in order. `setVersionRequired(true)` makes a missing version a `400` instead of falling back to a default. By default, versions that appear in `version` attributes on handlers are also treated as supported, so you only list extra ones; that detection can be switched off if you want the explicit list to be the only source of truth.

Spring Boot 4 exposes the same settings as properties, so many applications need no configuration class at all:

```properties title="application.properties (Spring Boot 4)"
spring.mvc.apiversion.use.header=API-Version
spring.mvc.apiversion.supported=1.0,1.1,1.2
spring.mvc.apiversion.default=1.0
```

Check the property names against the reference documentation of your exact Boot version; this area is new and its configuration surface may still grow in minor releases.

### Declaring versions on handlers

Handlers state which version they serve:

```java title="AccountController.java (Spring Framework 7)"
@RestController
@RequestMapping("/accounts")
public class AccountController {

    @GetMapping(path = "/{id}", version = "1.0")
    public AccountV1 getV1(@PathVariable long id) { /* ... */ }

    @GetMapping(path = "/{id}", version = "1.1")
    public AccountV1_1 getV1_1(@PathVariable long id) { /* ... */ }

    // "1.2+" is a baseline: this handler serves 1.2 and every later version
    // until a more specific handler is added.
    @GetMapping(path = "/{id}", version = "1.2+")
    public AccountV2 getLatest(@PathVariable long id) { /* ... */ }
}
```

A plain value such as `"1.1"` is an exact match. A value with a trailing `+` is a **baseline version**: the handler serves that version and all higher supported versions. Baselines solve a practical problem. Most endpoints do not change in most releases; when you add version 1.3 because one endpoint changed, you do not want to copy every other handler. With baselines, the unchanged endpoints declared `"1.0+"` keep serving 1.3 automatically, and only the changed endpoint gets a new handler. When several handlers match, the one with the highest version that does not exceed the request wins.

The following plain-Java model reproduces that selection rule so you can see the outcomes. It is a teaching model, not Spring's code.

```java title="VersionResolver.java"
import java.util.*;

public class VersionResolver {
    record Version(int major, int minor) implements Comparable<Version> {
        static Version parse(String s) {
            String[] p = s.startsWith("v") ? s.substring(1).split("\\.") : s.split("\\.");
            return new Version(Integer.parseInt(p[0]), p.length > 1 ? Integer.parseInt(p[1]) : 0);
        }
        public int compareTo(Version o) {
            return major != o.major ? Integer.compare(major, o.major)
                                    : Integer.compare(minor, o.minor);
        }
        public String toString() { return major + "." + minor; }
    }

    // A handler is declared either for one exact version ("1.1")
    // or as a baseline that also serves every later version ("1.2+").
    record Handler(String name, Version version, boolean baseline) {}

    static final List<Handler> HANDLERS = List.of(
        new Handler("getV1", Version.parse("1.0"), false),
        new Handler("getV1_1", Version.parse("1.1"), false),
        new Handler("getV1_2plus", Version.parse("1.2"), true));
    static final Set<Version> SUPPORTED = new TreeSet<>(List.of(
        Version.parse("1.0"), Version.parse("1.1"), Version.parse("1.2"), Version.parse("1.3")));

    static String resolve(String raw) {
        Version requested = Version.parse(raw);
        if (!SUPPORTED.contains(requested)) return "400 Bad Request (unsupported " + raw + ")";
        Handler best = null;
        for (Handler h : HANDLERS) {
            boolean matches = h.baseline() ? requested.compareTo(h.version()) >= 0
                                           : requested.equals(h.version());
            // Among matching handlers, prefer the highest declared version.
            if (matches && (best == null || h.version().compareTo(best.version()) > 0)) best = h;
        }
        return best == null ? "404 (no handler)" : best.name();
    }

    public static void main(String[] args) {
        for (String v : List.of("1", "1.1", "v1.2", "1.3", "2.0")) {
            System.out.println(v + " -> " + resolve(v));
        }
    }
}
```

```output
1 -> getV1
1.1 -> getV1_1
v1.2 -> getV1_2plus
1.3 -> getV1_2plus
2.0 -> 400 Bad Request (unsupported 2.0)
```

Trace the five requests. `1` parses to 1.0 and only the exact `1.0` handler matches. `1.1` matches its exact handler; the baseline does not match because 1.1 is below 1.2. `v1.2` (the model, like Spring's parser, tolerates a leading `v`) matches the baseline. `1.3` has no handler of its own, so the baseline serves it — this is the case that saves you from copying handlers. `2.0` is not in the supported list and is rejected before any handler is considered, which is better than the old behaviour of an ambiguous `404`.

### Client and test support

The same release added the client side. `RestClient`, `WebClient` and HTTP interface clients can be built with an `ApiVersionInserter` that writes the version to a header, query parameter or path, and each request can set `.apiVersion("1.1")`. The test clients (`WebTestClient` and the new `RestTestClient`) accept a version too, which keeps version handling consistent between production calls and tests. Deprecation support, described next, plugs into the same configuration.

## Deprecation, sunset and migration windows {#c6-deprecation-sunset}

Running two versions forever is not a plan; it is a slow accumulation of cost. Every old version needs security patches, tests, documentation and on-call knowledge. Retiring a version safely is a process with three stages, and each stage has a precise meaning.

**Deprecation** means "this still works, but stop starting to use it, and plan to move off it." Nothing changes in behaviour. **Sunset** means "on this date it stops working." The period between announcing deprecation and the sunset date is the **migration window**. Its length depends on your clients: internal services deployed by the same team might need days; public mobile apps, where users skip updates for months, often need six to twelve months or more; partner integrations with contractual terms may need whatever the contract says. Pick the window by looking at your slowest important client, not your fastest.

HTTP has standard headers for both signals, so clients and tools can detect them automatically:

- **`Deprecation`** (RFC 9745, 2025) says the resource is or will be deprecated. Its value is a structured-field date: an `@` followed by a Unix timestamp in seconds, for example `Deprecation: @1767225600` (1 January 2026, 00:00 UTC). A date in the past means "already deprecated".
- **`Sunset`** (RFC 8594) gives the date after which the resource is expected to stop responding, as an HTTP date: `Sunset: Wed, 30 Sep 2026 23:59:59 GMT`.
- A **`Link`** header with `rel="deprecation"` points to human documentation, and `rel="sunset"` may point to a sunset policy: `Link: <https://api.example.com/docs/migrate-v2>; rel="deprecation"`.

You will also see the older `Warning: 299` header in tutorials; it was obsoleted by RFC 9111 (2022) and should not be used for new APIs.

In Spring Framework 7 you can attach these headers declaratively through the versioning configuration. The `StandardApiVersionDeprecationHandler` lets you describe, per version, a deprecation date, a sunset date and links, and the framework adds the headers to every response for that version:

```java title="WebConfig.java (Spring Framework 7, deprecation)"
@Override
public void configureApiVersioning(ApiVersionConfigurer configurer) {
    StandardApiVersionDeprecationHandler handler = new StandardApiVersionDeprecationHandler();
    handler.configureVersion("1.0")
           .setDeprecationDate(ZonedDateTime.parse("2026-01-01T00:00:00Z"))
           .setDeprecationLink(URI.create("https://api.example.com/docs/migrate-v2"))
           .setSunsetDate(ZonedDateTime.parse("2026-09-30T23:59:59Z"));

    configurer.useRequestHeader("API-Version")
              .addSupportedVersions("1.0", "1.1", "1.2")
              .setDeprecationHandler(handler);
}
```

On older Spring versions the same effect needs a few lines: a `HandlerInterceptor` or a filter that adds the headers for requests matching `/api/v1/**` (see [[c6-filters]]), or `ResponseEntity.ok().header("Sunset", ...)` in the handful of handlers involved.

Headers are necessary but not sufficient — most client developers never look at them. A real deprecation process looks like this:

1. **Measure first.** Tag request metrics with the API version and, if clients authenticate, with a client identifier. You cannot retire what you cannot see.
2. **Announce** through every channel clients read: changelog, documentation banner, email to registered developers, the `Deprecation` and `Sunset` headers.
3. **Provide the path.** A migration guide that maps every v1 field and endpoint to its v2 equivalent, ideally with the expand-and-contract period already giving both.
4. **Follow up** with the clients that still show up in the metrics as the date approaches.
5. **Brownouts** (optional but effective): shortly before sunset, make the old version fail for short scheduled periods. Clients that ignored emails notice failures.
6. **Sunset.** Return `410 Gone` with a body pointing to the migration guide, rather than a confusing `404`. Keep that for a while before deleting the routes.

> [!WARNING] Do not move the date silently
> If a large client cannot migrate in time, extending the sunset date is often the right call, but announce the new date explicitly. A sunset date that keeps sliding teaches every client to ignore the next one.

## Versioned controllers and DTOs {#c6-versioned-dtos}

Once two versions exist, the central design question is where in the code the difference lives. The answer that works is: **only at the edge**. The domain model, services, repositories and database stay single and current. The web layer — controllers and DTOs — is where versions differ, and each version translates between its own JSON contract and the shared domain.

```mermaid title="Versions differ only at the web edge"
flowchart LR
  C1["v1 client"] --> V1["UserControllerV1"]
  C2["v2 client"] --> V2["UserControllerV2"]
  V1 --> D1["UserResponseV1"]
  V2 --> D2["UserResponseV2"]
  V1 --> S["UserService (one version)"]
  V2 --> S
  S --> R["UserRepository"]
```

The anti-pattern is copying the whole stack per version — a `UserServiceV1` and `UserServiceV2`, or worse, a separate deployment. Business logic then diverges: a bug fixed in v2's service stays in v1's, a pricing rule is updated in one place only, and the two versions slowly become different products. Keeping one service forces every behavioural change to be applied once and then *presented* differently per version.

Suppose v1 returned a user's `name` as one string, and v2 splits it into `givenName` and `familyName` and adds `email`. The domain holds the new, richer model; each DTO knows how to build itself from it:

```java title="UserDtos.java"
// Domain type used by the service layer; it knows nothing about versions.
record User(long id, String givenName, String familyName, String email) {}

// v1 contract: frozen. It is derived from the current domain on every request.
record UserResponseV1(long id, String name) {
    static UserResponseV1 from(User u) {
        return new UserResponseV1(u.id(), u.givenName() + " " + u.familyName());
    }
}

// v2 contract: the current shape.
record UserResponseV2(long id, String givenName, String familyName, String email) {
    static UserResponseV2 from(User u) {
        return new UserResponseV2(u.id(), u.givenName(), u.familyName(), u.email());
    }
}
```

The controllers are thin; they differ only in mapping and DTO:

```java title="UserControllers.java (URI versioning; works on Spring Boot 3 and 4)"
@RestController
@RequestMapping("/api/v1/users")
class UserControllerV1 {
    private final UserService users;
    UserControllerV1(UserService users) { this.users = users; }

    @GetMapping("/{id}")
    UserResponseV1 get(@PathVariable long id) {
        return UserResponseV1.from(users.findById(id));
    }
}

@RestController
@RequestMapping("/api/v2/users")
class UserControllerV2 {
    private final UserService users;
    UserControllerV2(UserService users) { this.users = users; }

    @GetMapping("/{id}")
    UserResponseV2 get(@PathVariable long id) {
        return UserResponseV2.from(users.findById(id));
    }
}
```

Organise the DTOs by version, typically in packages such as `com.example.api.v1` and `com.example.api.v2`, so it is obvious which types are frozen contracts. A v1 DTO should be treated as immutable once released: if you "tidy" a field name in `UserResponseV1`, you have shipped a breaking change into v1 without bumping anything.

**Requests** need translation too, and that is where versioning is hardest. A v1 `POST` that sends `name` must become a domain `User` with given and family names. Splitting `"Ada Lovelace"` on the first space is a lossy guess, so the translation needs a documented rule (and for names in particular, a v1 client may simply not be able to express everything v2 can). When the new version adds a required concept, the old version's adapter must supply a sensible default — and if no sensible default exists, the change may have to be scoped so v1 clients cannot use the new feature at all.

Separate controller classes are the clearest form for URI versioning. With Spring Framework 7 versioning, or header and media-type mappings, you may instead keep one controller with one method per version, as in the earlier `AccountController`; that keeps related versions next to each other. Either is fine as long as the version-specific code is limited to mapping. Documentation should follow the same split: springdoc-openapi can publish one OpenAPI group per version (by path prefix or package), so each client sees exactly the contract it uses (see [[c6-openapi-springdoc]]).

## Compatibility and contract tests {#c6-api-contract-tests}

A versioning policy is only as good as the mechanism that enforces it. People do not break APIs deliberately; they rename a record component in an IDE refactor, tighten a validation annotation, or upgrade Jackson, and the JSON changes as a side effect. Tests are what turn "we promise not to break v1" from an intention into a guarantee. Three kinds of test do most of the work.

**Golden response tests** pin the exact JSON a version produces. With `@WebMvcTest` and MockMvc (see [[c13-mockmvc]]) you call the v1 endpoint and compare the body with a stored expected document. Use strict comparison for v1 tests if you want to detect *any* change, or lenient comparison (extra fields allowed) if additive changes are acceptable:

```java title="UserV1ContractTest.java (fragment, Spring Boot test slice)"
@WebMvcTest(UserControllerV1.class)
class UserV1ContractTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserService users;   // Spring Boot 3.4+; older code used @MockBean

    @Test
    void v1ShapeIsUnchanged() throws Exception {
        given(users.findById(7)).willReturn(new User(7, "Ada", "Lovelace", "ada@example.com"));

        mvc.perform(get("/api/v1/users/7"))
           .andExpect(status().isOk())
           // strict = false: new fields are allowed, existing ones must match exactly
           .andExpect(content().json("""
               {"id": 7, "name": "Ada Lovelace"}
               """, false));
    }
}
```

This test fails if `name` disappears, is renamed, or changes type. The lenient mode encodes the tolerant-reader rule: adding `email` to v1 would pass. Write one such test per endpoint per supported version; when v1 is sunset, delete its tests along with its code.

**Schema diff checks** compare the OpenAPI document of a candidate build against the last released one. Tools such as openapi-diff or oasdiff classify differences as breaking or not (a removed property, a newly required parameter, a narrowed enum) and can fail the Continuous Integration (CI) build. This catches changes that no one thought to write a golden test for. See [[c13-breaking-contract-detection]] and [[c13-schema-contracts]].

**Consumer-driven contract tests** turn the question around: instead of the provider guessing what clients use, each consumer publishes the interactions it depends on, and the provider's build verifies it still satisfies all of them. With Pact, a consumer test records "when I `GET /api/v1/users/7` I expect `id` as a number and `name` as a string"; the provider replays that against its real controller. Spring Cloud Contract offers the same idea with provider-written contracts that generate both tests and stubs. The great advantage is precision: if no consumer reads a field, the provider learns it can remove it safely, and if one does, the build names which consumer would break. See [[c13-consumer-driven-contracts]] and [[c13-contract-testing]].

Two smaller tests are also worth having. A **version routing test** sends each supported version and an unsupported one and asserts the right handler and `400`; it protects the configuration itself. A **deprecation header test** asserts that responses for deprecated versions carry `Deprecation` and `Sunset`, because a missing header is invisible in manual testing.

| Test | Catches | Cost |
|---|---|---|
| Golden JSON per version | Shape changes in endpoints you test | Low; one test per endpoint and version |
| OpenAPI diff in CI | Any documented breaking change | Low once the spec is generated |
| Consumer-driven contracts | Breaks that matter to real consumers | Higher; needs consumer participation and a broker |
| Routing and header tests | Misconfigured versioning or deprecation | Very low |

## How it works internally

In Spring MVC, every request goes through `DispatcherServlet`, which asks its `HandlerMapping`s for a handler (the full path is in [[c6-request-lifecycle]]). For annotated controllers that is `RequestMappingHandlerMapping`. At startup it scans controllers and builds a `RequestMappingInfo` for each method: a bundle of conditions — path patterns, HTTP methods, `params`, `headers`, `consumes`, `produces`, and in Framework 7 a version condition. At request time it collects every mapping whose conditions all match, then sorts the matches so the most specific wins; a tie raises an "ambiguous handler methods" error.

That explains the behaviour of each strategy. URI versioning is purely the path condition. Legacy header versioning is the `headers` condition, which is either matched or not — there is no notion of "newer", so a request for an unknown version matches nothing and ends in `404`. Media-type versioning goes through the `produces` condition and content negotiation, so a mismatch gives `406 Not Acceptable`.

With Framework 7 versioning, the version is resolved and parsed once per request, before mapping, and stored as a request attribute. If it is missing and required, or present but not supported, the request is rejected with `400` at that point. The version condition on each mapping then compares the parsed version: equality for a fixed version, "greater than or equal" for a baseline, and when several mappings match, the higher declared version ranks as more specific. After the handler runs, the configured deprecation handler adds headers for deprecated versions.

```mermaid title="Request flow with Framework 7 versioning"
sequenceDiagram
  participant C as Client
  participant D as DispatcherServlet
  participant M as RequestMappingHandlerMapping
  participant H as Handler (version 1.2+)
  C->>D: GET /accounts/7, API-Version: 1.3
  D->>M: getHandler(request)
  M->>M: resolve "1.3", parse, check supported
  M->>M: match path + version conditions
  M-->>D: getLatest (baseline 1.2+)
  D->>H: invoke
  H-->>D: AccountV2
  D-->>C: 200 JSON (plus Deprecation/Sunset if configured)
```

## In real systems

Large public APIs illustrate the range of choices. Many use major versions in the path (`/v1/`, `/v2/`) and change them rarely. Some use date-based versions: the client pins a date such as `2024-06-20` in a header or account setting, and the server keeps a chain of small transformations that convert the current response back into each older shape. That design is the extreme version of "versions only at the edge": there is one current implementation and a stack of adapters.

Internally, teams often put an API gateway in front of services and handle version routing there: `/v1/**` and `/v2/**` can go to the same service with the version moved into a header, or to different deployments during a large rewrite. Observability dashboards break traffic down by version and client, and the retirement decision is driven by that graph reaching zero (or near it) rather than by the calendar alone. For services deployed only together with their sole client — a backend for a single web frontend shipped in the same release — teams frequently skip versioning entirely, because both sides change in one deployment.

## Trade-offs and alternatives

Versioning buys safe migration at the price of maintenance: every live version multiplies the testing, documentation and security surface. The usual alternatives reduce how often you need a version. **Additive-only evolution** with tolerant readers handles most changes. **Expand and contract** handles renames and restructurings at the cost of a temporary redundant field. **Field selection** in GraphQL lets clients ask for exactly the fields they read, so removing an unused field is safe and deprecation can be tracked per field (see [[c4-graphql-over-http]]). **Feature flags** fit behaviour that should differ per client without a contract change.

Among versioning strategies, URI versioning is the pragmatic default for public HTTP APIs because tooling, caching and humans all understand it. Header or media-type versioning suits APIs where stable resource URLs matter, such as hypermedia APIs, provided caches are configured with `Vary`. Framework 7's support narrows the implementation gap between the strategies, so the choice can be driven by the API's audience rather than by what is easy in Spring.

## Common mistakes

**Bumping the version for every change.** Adding an optional field does not need v3. Version sprawl leaves you maintaining contracts nobody needed. Fix: version only for breaking changes; publish additive changes in a changelog.

**Duplicating the service layer per version.** Logic diverges and fixes land in one version only. Fix: one domain and service; versioned controllers and DTOs only.

**Defaulting a missing version to the latest.** Releasing a new version silently upgrades unversioned clients. Fix: require a version, or default to a fixed one.

**Forgetting `Vary` with header or media-type versioning.** A shared cache serves one version's body to another version's client. Fix: send `Vary: API-Version` (or `Vary: Accept`) and test it through the real cache.

**Treating a semantic change as safe because the shape did not change.** Switching `amount` from units to cents passes every schema check. Fix: semantic changes are breaking; give the new meaning a new field name.

**Editing released DTOs.** Renaming a component of `UserResponseV1` during a refactor is a v1 break. Fix: freeze released DTOs and protect them with golden tests.

**No sunset plan.** v1 lives forever because nobody owns its retirement. Fix: when v2 ships, publish v1's deprecation and sunset dates and track usage.

## Interview perspective

"How would you version a REST API in Spring?" A strong answer starts by asking whether a version is needed at all, explains breaking versus additive, names the four strategies with one trade-off each, and states that versions live only in controllers and DTOs over a shared service. Mentioning that Spring Framework 7 / Boot 4 adds a `version` attribute and baseline versions such as `"1.2+"` shows current knowledge.

"Give examples of breaking changes." Removing or renaming a response field, changing a type, making a request field required, tightening validation, changing status codes or error format, and changing meaning without changing shape. A good follow-up point: adding an enum value is breaking unless clients were told to tolerate unknown values.

"How do you retire v1?" Metrics per version and client, announcement, `Deprecation` and `Sunset` headers, migration guide, follow-up with remaining clients, possibly brownouts, then `410 Gone`. Interviewers like hearing that the window length depends on the slowest important client, such as mobile apps.

"How do you stop someone accidentally breaking the API?" Golden response tests per version, OpenAPI diff in CI, and consumer-driven contracts where consumers are known.

## Practice

1. Classify each change and justify it: adding `phone` to a response; changing `createdAt` from epoch milliseconds to an ISO string; making `quantity` default to `1` when omitted in a request; returning `204` instead of `200` with an empty list.
2. Plan an expand-and-contract migration that renames `zip` to `postalCode`, with the release that does each step.
3. Write a Framework 7 controller with handlers for `1.0` and `1.1+`. Which handler serves `1.4` if it is supported? What happens for `0.9`?
4. Add a filter (for Spring Boot 3) that sets `Deprecation` and `Sunset` on every `/api/v1/**` response, and a MockMvc test that asserts both headers.
5. Extend `VersionResolver` so a missing version uses a default of `1.0`, and a `required` flag turns a missing version into `400`.

```quiz
Q: A response currently includes `"status": "ACTIVE"`. You add a new possible value `"SUSPENDED"`. When is this safe for existing clients?
- [ ] Always, because adding things is additive
- [ ] Never, because enums cannot change without a new version
- [x] Only if the API documented that clients must tolerate unknown enum values
- [ ] Only if you also send a `Vary` header
> An existing client with a `switch` over known values, or an enum deserializer that fails on unknown values, breaks when it sees `SUSPENDED`. Adding a field is safe under the tolerant-reader rule, but a new enum value changes the meaning of an existing field, so it is safe only if tolerance was promised in advance. `Vary` concerns caches, not compatibility.
```

```quiz
Q: In Spring Framework 7, handlers exist for `version = "1.0"` and `version = "1.1+"`, and supported versions are 1.0 to 1.3. Which handler serves a request for 1.3?
- [ ] None; the request gets 404 because there is no exact 1.3 handler
- [x] The `1.1+` handler, because a baseline serves its version and all higher versions
- [ ] The `1.0` handler, because it is the default
- [ ] Spring fails with an ambiguous mapping error
> A trailing `+` declares a baseline. Version 1.3 is supported and is at least 1.1, so the baseline handler matches; the `1.0` handler is an exact match for 1.0 only. This is what lets unchanged endpoints keep serving new versions without new handlers.
```

```quiz
Q: You version with an `API-Version` header and both versions share one URL behind a CDN. v1 clients sometimes receive v2 bodies. What is the most likely cause?
- [ ] The client sent the version in the query string
- [ ] Spring's handler mapping chose the wrong method
- [x] Responses lack `Vary: API-Version`, so the cache keys them by URL only
- [ ] The `Sunset` header confused the CDN
> Shared caches key by URL unless `Vary` lists the request headers that change the response. With one URL and no `Vary`, the first version cached is served to everyone. URI versioning avoids this because each version has its own URL.
```

## Quick revision {#quick-revision}

- Breaking = a correct old client can misbehave: remove/rename/retype fields, new required input, tighter validation, new status codes or error shape, changed meaning.
- Additive = invisible to tolerant readers: new optional response fields, new endpoints, new optional request fields. Document the tolerant-reader rule.
- Expand and contract: add new field alongside old, deprecate, remove in the next major version.
- Strategies: URI `/v1/` (visible, cache-friendly), header `API-Version` (clean URLs, needs `Vary`), query `?version=` (easy, easy to omit), media type `application/vnd.x.v2+json` (one URL, needs `Vary: Accept`).
- Never default a missing version to "latest".
- Spring Framework 7 / Boot 4: `configureApiVersioning` or `spring.mvc.apiversion.*`; `@GetMapping(version = "1.1")`; `"1.2+"` baseline; unsupported version gives `400`.
- `Deprecation: @<unix-seconds>` (RFC 9745), `Sunset: <HTTP-date>` (RFC 8594), `Link rel="deprecation"`; after sunset return `410 Gone`.
- Version only at the edge: versioned controllers and DTOs, one service and domain.
- Tests: golden JSON per version (lenient for additive), OpenAPI diff in CI, consumer-driven contracts (Pact, Spring Cloud Contract).

## Key takeaways {#key-takeaways}

- An API change is breaking if any correctly written existing client can behave wrongly; silent semantic changes are the most dangerous.
- Prefer additive evolution and expand-and-contract; a new version is the last resort, not the first.
- Choose a version carrier deliberately: URI versioning is the pragmatic default, header and media-type versioning need `Vary` and client discipline.
- Spring Framework 7 makes versioning a framework feature with parsing, supported-version checks, baselines and deprecation headers.
- Keep versions in the web layer only, over one shared service and domain model.
- Retire versions with metrics, announced dates, standard headers and a migration guide, and enforce compatibility with tests in CI.
