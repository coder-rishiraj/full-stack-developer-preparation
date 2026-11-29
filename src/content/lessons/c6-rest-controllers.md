---
summary: A REST controller is the thin layer that turns HTTP requests into calls on your services and turns the results back into HTTP responses. You will learn how Spring MVC maps URLs and methods to Java code, binds paths, query strings, headers and JSON bodies, chooses status codes and headers with ResponseEntity, and how to handle CORS, file uploads and downloads, and OpenAPI documentation correctly.
difficulty: intermediate
minutes: 65
objectives:
  - Explain the difference between @Controller and @RestController and predict what each does with a returned String
  - Design request mappings with correct HTTP methods, path patterns, consumes and produces conditions
  - Bind path variables, query parameters, headers and JSON bodies, and predict the status code when binding fails
  - Choose status codes and headers that follow HTTP semantics, using ResponseEntity and @ResponseStatus
  - Configure CORS, multipart uploads and file downloads safely
  - Document an API with springdoc OpenAPI and decide what to expose in production
---

## Introduction

A web service has to speak HTTP: it receives a method, a path, headers and maybe a body, and it answers with a status code, headers and maybe a body. Your business logic, on the other hand, speaks Java: "find user 42", "create this order". Something has to translate between the two, and that translation should be thin, predictable and boring, so the interesting code stays testable without HTTP.

In Spring MVC that translator is a **REST controller**: a class annotated `@RestController` whose methods are mapped to HTTP requests.

```java title="UserController.java"
@RestController
@RequestMapping("/api/v1/users")
class UserController {
    private final UserService users;

    UserController(UserService users) { this.users = users; }

    @GetMapping("/{id}")
    UserResponse get(@PathVariable long id) {
        return users.findById(id);
    }

    @PostMapping
    ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
        UserResponse created = users.create(req);
        URI location = URI.create("/api/v1/users/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        users.delete(id);
    }
}
```

Each annotation in that class has a precise job: `@RequestMapping` and `@GetMapping` decide *which requests* reach a method, `@PathVariable` and `@RequestBody` decide *how the request becomes arguments*, and `ResponseEntity` and `@ResponseStatus` decide *what the response looks like*. This lesson goes through each of those jobs, then covers the topics every real API needs: HTTP status semantics, CORS for browser clients, file upload and download, and OpenAPI documentation.

The machinery that runs underneath - `DispatcherServlet`, handler mappings, argument resolvers, message converters - is explained in [[c6-request-lifecycle]]. You can read this lesson first, but that one explains *why* the behaviour below happens.

Versions: Spring Boot 3.x (Spring Framework 6.x). Differences in Boot 4 / Framework 7 are noted where they matter.

## Before you start

- **HTTP methods and status codes** - what GET, POST, PUT, PATCH and DELETE are. See [[c4-http]] and [[c4-http-methods]].
- **JSON** - the format most APIs exchange. See [[c4-json]].
- **Spring beans and constructor injection** - controllers are beans that receive services through their constructor. See [[c5-di]].
- **A Boot web application** - how one starts; see [[c6-spring-application]].

## The intuition

A controller is like a hotel's front desk for one department. The desk does not cook meals or clean rooms; it takes a request in the hotel's language ("room 412 would like breakfast at 8"), passes it to the right team in the team's language, and reports back in the guest's language ("confirmed", "the kitchen is closed", "no such room"). A good desk is fast, polite and adds no surprises. A bad desk starts cooking meals itself - which in code means business logic, database calls and transaction management creeping into controllers, where they are hard to test and get duplicated across endpoints.

Keep that division in mind: **controllers translate, services decide.** Everything in this lesson is about doing the translation correctly.

## @Controller vs @RestController {#c6-controller-vs-restcontroller}

`@Controller` and `@RestController` both mark a class as a Spring MVC handler: Spring detects it during component scanning and registers its mapped methods. The difference is what happens to the value a method returns. With `@Controller`, a returned value is by default interpreted for **server-side rendering**: a `String` is a *view name* that a template engine turns into HTML. With `@RestController`, every returned value is the **response body** itself, serialised by a message converter (usually to JSON).

### One annotation's difference

`@RestController` is literally a composed annotation:

```java title="RestController.java (from Spring, abridged)"
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Controller
@ResponseBody
public @interface RestController { /* value() alias */ }
```

`@ResponseBody` tells Spring "write the return value to the body". Put on a class, it applies to every method. So these two classes behave identically:

```java title="Equivalent declarations"
@RestController
class PingController {
    @GetMapping("/ping")
    String ping() { return "pong"; }
}

@Controller
@ResponseBody
class PingController2 {
    @GetMapping("/ping2")
    String ping() { return "pong"; }
}
```

Both respond with the text `pong` and `Content-Type: text/plain;charset=UTF-8`. Note it is plain text, not the JSON string `"pong"`: for a `String`, the `StringHttpMessageConverter` is chosen before Jackson.

### What `@Controller` does with a String

Now remove `@ResponseBody`:

```java title="ViewController.java"
@Controller
class ViewController {
    @GetMapping("/home")
    String home(Model model) {
        model.addAttribute("user", "Ada");
        return "home"; // the name of a template, e.g. templates/home.html
    }
}
```

Spring treats `"home"` as a view name. With Thymeleaf on the classpath, it renders `src/main/resources/templates/home.html` with the model and returns HTML. Without any template engine, there is nothing to resolve the view and the request fails with an error page rather than returning the text `home` - a frequent first-day surprise when someone writes `@Controller` for an API. Accidentally returning the same name as the request path (`/home` returning `"home"`) without a view engine can also produce a "Circular view path" error, because Spring falls back to forwarding to the path itself.

### When to use which

| | `@RestController` | `@Controller` |
|---|---|---|
| Return value | Response body (JSON, text, bytes) | View name or `ModelAndView`, unless the method has `@ResponseBody` |
| Typical client | Other programs, single-page apps, mobile apps | Browsers rendering server-generated HTML |
| Error responses | JSON / `ProblemDetail` | Error pages |

You can mix: a `@Controller` can have individual `@ResponseBody` methods, which is handy for an occasional AJAX endpoint in a server-rendered app. And any controller can return `ResponseEntity<T>`, which is always written as a body, whether or not `@ResponseBody` is present. For an API, use `@RestController` throughout - it makes the intent obvious and removes a whole class of bugs.

## @RequestMapping & HTTP Method Mappings {#c6-request-mappings}

**Request mapping** is the declaration of which HTTP requests a method handles. `@RequestMapping` is the general annotation; `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping` and `@DeleteMapping` are shortcuts that fix the HTTP method. At startup, Spring reads these annotations and builds a registry; at request time, it uses the registry to pick exactly one method or answer with an error status.

### Class-level and method-level mappings

A mapping on the class is a prefix for all methods; method-level mappings add to it:

```java title="OrderController.java"
@RestController
@RequestMapping("/api/v1/orders")
class OrderController {
    @GetMapping                       // GET /api/v1/orders
    List<OrderSummary> list() { ... }

    @GetMapping("/{id}")              // GET /api/v1/orders/42
    OrderDetail get(@PathVariable long id) { ... }

    @PostMapping                      // POST /api/v1/orders
    ResponseEntity<OrderDetail> create(@RequestBody NewOrder body) { ... }

    @PostMapping("/{id}/cancel")      // POST /api/v1/orders/42/cancel
    OrderDetail cancel(@PathVariable long id) { ... }
}
```

The `...` bodies are elided; each would call a service. `@GetMapping("/{id}")` is shorthand for `@RequestMapping(path = "/{id}", method = RequestMethod.GET)`. Avoid `@RequestMapping` on methods without a `method` attribute: it then matches *every* HTTP method, so `DELETE /api/v1/orders/42` would run your read method.

Spring also answers two methods for you. **HEAD** requests are handled by `GET` mappings (the body is computed but not sent), and **OPTIONS** requests get an automatic response with an `Allow` header listing the mapped methods. You rarely need to map either explicitly.

### Path patterns

Spring MVC in Framework 6 parses patterns with `PathPatternParser`. The syntax you need:

| Pattern | Matches | Notes |
|---|---|---|
| `/users/{id}` | `/users/42` | One segment captured as `id` |
| `/files/{name:[a-z]+}.txt` | `/files/report.txt` | A regex constraint on the variable |
| `/static/*` | `/static/app.js` | `*` matches within one segment |
| `/static/**` | `/static/js/app.js` | Zero or more segments; only allowed at the end |
| `/docs/{*path}` | `/docs/a/b/c` | Captures the remaining path, including slashes, as `path` |

When several patterns match, the **most specific wins**: `/users/me` beats `/users/{id}`, which beats `/users/**`. Two methods with exactly the same conditions cause an "Ambiguous mapping" failure at startup, which is helpful - you find the conflict before production.

**Trailing slashes** are not matched by default since Spring Framework 6.0: `/users/` and `/users` are different paths, and the first returns 404 for a mapping declared as `/users`. Earlier versions matched both, so this is a common upgrade surprise. Spring's advice is to handle it at the edge (a proxy redirect, or a filter such as `UrlHandlerFilter` added in 6.2) rather than re-enabling the old behaviour.

### Narrowing conditions: params, headers, consumes, produces

A mapping can require more than a path and method:

```java title="Narrowed mappings"
@PostMapping(path = "/import", consumes = "text/csv")
ImportResult importCsv(@RequestBody String csv) { ... }

@PostMapping(path = "/import", consumes = MediaType.APPLICATION_JSON_VALUE)
ImportResult importJson(@RequestBody List<NewOrder> orders) { ... }

@GetMapping(path = "/{id}", produces = "application/pdf")
ResponseEntity<byte[]> invoicePdf(@PathVariable long id) { ... }
```

`consumes` matches the request's `Content-Type`; a request whose content type no method consumes receives **415 Unsupported Media Type**. `produces` matches the `Accept` header; if no matching method can produce an acceptable type, the answer is **406 Not Acceptable**. Here, one URL serves CSV and JSON imports from different methods, chosen by `Content-Type`. `params = "version=2"` and `headers = "X-Api-Version=2"` add parameter and header conditions, though for versioning see [[c6-api-versioning]] - Spring Framework 7 adds first-class API versioning support ([[c6-framework7-api-versioning]]).

### Errors produced by mapping

These statuses come from the mapping stage, so your method is never called:

- **404** - no pattern matches the path.
- **405 Method Not Allowed** - a pattern matches, but not for this HTTP method. The response carries an `Allow` header.
- **415** and **406** - `consumes` and `produces` mismatches, as above.

When you see one of them, debug the request (method, path, headers) before you debug the controller.

## Path, Query & Header Binding {#c6-path-query-header-binding}

**Binding** is how parts of an HTTP request become typed Java method parameters. The three most common sources are the **path** (`/users/42`), the **query string** (`?page=2&size=20`) and **headers** (`X-Request-Id: abc`). Spring reads each as text and converts it to the declared type, so your method receives a `long`, an `int`, an enum or a `LocalDate` rather than strings it must parse.

### `@PathVariable`

```java title="Path variables"
@GetMapping("/users/{userId}/orders/{orderId}")
OrderDetail order(@PathVariable long userId, @PathVariable("orderId") long id) { ... }
```

The variable name matches the parameter name, or is given explicitly as with `orderId` here. Implicit names need the class compiled with `-parameters`, which Boot's build plugins enable; since Spring Framework 6.1 there is no fallback without it. Path variables are required: a URL without the segment does not match this mapping at all. If `"abc"` arrives where a `long` is expected, conversion fails with `MethodArgumentTypeMismatchException` and Spring answers **400** without calling the method.

Use the path for **identity** - which resource is meant. `/users/42` names user 42.

### `@RequestParam`

```java title="Query parameters"
@GetMapping("/products")
Page<ProductSummary> search(
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "NAME") SortField sort,
        @RequestParam(required = false) List<String> tag) {
    ...
}
```

`@RequestParam` reads the query string (and, for form submissions, form fields). It is **required by default**: a missing `q` without `required = false` produces `MissingServletRequestParameterException`, a 400. Setting `defaultValue` makes it optional automatically. Declaring `Optional<String>` is another way to express "may be absent". Enums convert from their constant name (`?sort=PRICE`), and an invalid name is a 400. Repeated parameters (`?tag=red&tag=sale`) or comma-separated values (`?tag=red,sale`) bind to a `List`. A `Map<String, String>` parameter collects all query parameters, which is useful for open-ended filters.

Use query parameters for **filtering, sorting, pagination and options** - things that modify how a collection is viewed, not which resource it is. Pagination with Spring Data's `Pageable` is covered in [[c6-pagination]].

### `@RequestHeader` and `@CookieValue`

```java title="Headers"
@GetMapping("/me")
Profile me(@RequestHeader("X-Request-Id") String requestId,
           @RequestHeader(value = "Accept-Language", defaultValue = "en") Locale locale,
           @RequestHeader HttpHeaders all) { ... }
```

Headers carry **metadata about the request**: correlation ids, client versions, conditional-request headers (`If-None-Match`), language preferences. Like parameters, `@RequestHeader` is required by default and converts to the declared type. Binding to `HttpHeaders` or `Map<String, String>` gives you all of them. Authentication headers are usually better left to Spring Security, which processes them before the controller; then you inject the authenticated principal (`@AuthenticationPrincipal`) instead of parsing tokens yourself. `@CookieValue("session")` reads cookies the same way.

### Binding several parameters into an object

When an endpoint has many filters, bind them into a record. A parameter without an annotation that is not a simple type is treated as `@ModelAttribute`, and Spring populates it from request parameters by name:

```java title="Binding query parameters into a record"
record ProductFilter(String q, BigDecimal minPrice, BigDecimal maxPrice, List<String> tag) {}

@GetMapping("/products")
List<ProductSummary> search(ProductFilter filter) {   // ?q=lamp&minPrice=10&tag=sale
    return products.search(filter);
}
```

Spring Framework 6.1 supports binding records and other constructor-based objects this way. Adding `@Valid` to the parameter validates it with Bean Validation; failures produce a 400 ([[c6-validation]]).

### What each binding failure returns

| Failure | Exception | Status |
|---|---|---|
| Required query parameter missing | `MissingServletRequestParameterException` | 400 |
| Required header missing | `MissingRequestHeaderException` | 400 |
| Value cannot convert (`?page=abc`) | `MethodArgumentTypeMismatchException` | 400 |
| `@Valid` object fails validation | `MethodArgumentNotValidException` (body or model attribute) | 400 |

All of these are handled by Spring's default resolvers; to return a consistent error body for them, handle them in a `@ControllerAdvice` that extends `ResponseEntityExceptionHandler` ([[c6-controlleradvice]]).

## @RequestBody, @ResponseStatus & ResponseEntity {#c6-requestbody-responseentity}

These three tools control the payloads and the status line. **`@RequestBody`** turns the request body (usually JSON) into a Java object. **`@ResponseStatus`** fixes the status code a method returns on success. **`ResponseEntity<T>`** is a return type that lets the method choose the status, headers and body at run time.

### Reading a JSON body

```java title="CreateUserRequest.java and the controller method"
record CreateUserRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(max = 100) String name) {}

@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) { ... }
```

Spring picks a message converter by the request's `Content-Type` (Jackson for `application/json`) and deserialises the body into the record. Then `@Valid` runs the Bean Validation constraints. The failure modes are distinct and worth knowing:

- Body missing → `HttpMessageNotReadableException` ("Required request body is missing"), **400**. `@RequestBody(required = false)` allows an absent body (the parameter is then `null`).
- Malformed JSON, or `"age": "ten"` for an `int` field → `HttpMessageNotReadableException`, **400**.
- Wrong `Content-Type` (or none) → `HttpMediaTypeNotSupportedException`, **415**.
- Constraint violation → `MethodArgumentNotValidException`, **400**, with per-field errors.

In all four cases the method body never runs. Use dedicated request records (DTOs) rather than JPA entities as body types, so that a client cannot set fields such as `id` or `role` that it should not control ([[c6-dtos]]).

> [!MISTAKE] Forgetting `@RequestBody`
> Without the annotation, a record parameter is bound from *query parameters* as a `@ModelAttribute`. A JSON body is ignored, no error is raised, and the method receives an object full of nulls. If a DTO is unexpectedly empty, check for the missing annotation first.

### `@ResponseStatus` for a fixed status

When an endpoint always returns the same success status, annotate the method:

```java title="Fixed statuses"
@DeleteMapping("/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)   // 204, no body
void delete(@PathVariable long id) { users.delete(id); }

@PostMapping("/{id}/reindex")
@ResponseStatus(HttpStatus.ACCEPTED)     // 202: work queued, not finished
void reindex(@PathVariable long id) { search.queueReindex(id); }
```

Without it, a method that returns normally answers **200**. `@ResponseStatus` can also be placed on an exception class (`@ResponseStatus(HttpStatus.NOT_FOUND) class UserNotFoundException`), and Spring uses it when that exception escapes the controller. For new code, throwing `ResponseStatusException` or handling exceptions in `@ControllerAdvice` is clearer.

### `ResponseEntity` for decisions at run time

`ResponseEntity<T>` represents the whole response. Its static builders read like the HTTP they produce:

```java title="ResponseEntity builders"
@PostMapping
ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
    UserResponse created = users.create(req);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}").buildAndExpand(created.id()).toUri();
    return ResponseEntity.created(location).body(created);       // 201 + Location
}

@GetMapping("/{id}")
ResponseEntity<UserResponse> get(@PathVariable long id) {
    return users.find(id)                                          // Optional<UserResponse>
            .map(user -> ResponseEntity.ok()
                    .eTag("\"" + user.version() + "\"")
                    .body(user))
            .orElse(ResponseEntity.notFound().build());            // 404, empty body
}

@PutMapping("/{id}/avatar")
ResponseEntity<Void> replaceAvatar(@PathVariable long id, @RequestBody byte[] png) {
    avatars.save(id, png);
    return ResponseEntity.noContent().build();                     // 204
}
```

`ServletUriComponentsBuilder.fromCurrentRequest()` builds the `Location` URL from the incoming request, so it stays correct behind different hosts and context paths (it honours `X-Forwarded-*` headers when `server.forward-headers-strategy` is configured). The `ETag` header enables conditional requests ([[c4-etag-last-modified]]).

Choose between the styles by need. Return the plain object when the status is always 200. Add `@ResponseStatus` when it is always something else. Use `ResponseEntity` when the status or headers depend on the outcome, or when you must set headers such as `Location`, `ETag`, `Cache-Control` or `Content-Disposition`. For errors, prefer throwing exceptions handled centrally - returning `ResponseEntity.notFound()` from every method duplicates logic that a `@ControllerAdvice` can own, and Spring 6's **`ProblemDetail`** gives you a standard RFC 9457 error body ([[c6-problemdetail]]).

## HTTP Status & Method Semantics {#c6-http-status-semantics}

HTTP methods and status codes have meanings defined by the HTTP specification (RFC 9110). Following them is not pedantry: clients, proxies, caches, retry libraries and API gateways *act* on those meanings. A cache may store a GET response; a client library may automatically retry an idempotent request after a timeout; a browser treats 301 differently from 307. If your API uses the wrong method or status, these components make the wrong decisions on your behalf.

### Safe and idempotent methods

Two properties classify methods. A **safe** method is read-only from the client's point of view: GET, HEAD and OPTIONS. An **idempotent** method has the same effect on server state whether it is executed once or several times: the safe methods plus PUT and DELETE. POST is neither, and PATCH is not guaranteed to be idempotent.

| Method | Meaning | Safe | Idempotent | Typical success status |
|---|---|---|---|---|
| GET | Read a representation | Yes | Yes | 200 |
| POST | Create a subordinate resource, or run a process | No | No | 201 with `Location`, or 200/202 |
| PUT | Replace the resource at this URL entirely (or create it) | No | Yes | 200, 204, or 201 if created |
| PATCH | Apply a partial modification | No | Not guaranteed | 200 or 204 |
| DELETE | Remove the resource | No | Yes | 204 (or 200 with a body) |

Idempotency matters because networks fail. If a client sends a request and the connection drops before the response arrives, it cannot know whether the server acted. For an idempotent request, retrying is safe. The following program simulates exactly that: each request is sent twice, as a client would after a timeout.

```java title="Idempotency.java"
import java.util.*;

public class Idempotency {
    record User(long id, String name) {}

    static final Map<Long, User> store = new TreeMap<>();
    static long nextId = 1;

    // POST /users: the server picks the id, so each call creates a new resource
    static int post(String name) {
        long id = nextId++;
        store.put(id, new User(id, name));
        return 201;
    }

    // PUT /users/{id}: the client names the resource; repeating it changes nothing more
    static int put(long id, String name) {
        boolean existed = store.containsKey(id);
        store.put(id, new User(id, name));
        return existed ? 200 : 201;
    }

    // DELETE /users/{id}: the state after one or many calls is the same
    static int delete(long id) {
        return store.remove(id) != null ? 204 : 404;
    }

    public static void main(String[] args) {
        // a client retries each request once, as it might after a network timeout
        System.out.println("POST " + post("Ada") + ", retry " + post("Ada") + " -> " + store.values());
        store.clear(); nextId = 1;
        System.out.println("PUT  " + put(1, "Ada") + ", retry " + put(1, "Ada") + " -> " + store.values());
        System.out.println("DEL  " + delete(1) + ", retry " + delete(1) + " -> " + store.values());
    }
}
```

```output
POST 201, retry 201 -> [User[id=1, name=Ada], User[id=2, name=Ada]]
PUT  201, retry 200 -> [User[id=1, name=Ada]]
DEL  204, retry 404 -> []
```

The retried POST created a **duplicate** user. The retried PUT left one user, as did the retried DELETE. Notice that the DELETE retry returned a *different status* (404) but left the *same state* - idempotency is about the effect on the server, not about identical responses. This is why payment and order APIs that must use POST accept an **idempotency key** header: the server records the key with the result and returns the stored result for a repeated key instead of acting twice.

### Status codes that APIs actually need

| Status | Use it when | Spring source |
|---|---|---|
| 200 OK | Success with a body | Default for a normal return |
| 201 Created | A resource was created; include `Location` | `ResponseEntity.created(uri)` |
| 202 Accepted | Work was queued, not completed | `@ResponseStatus(ACCEPTED)` |
| 204 No Content | Success, nothing to return | `ResponseEntity.noContent()` |
| 304 Not Modified | Conditional GET, client copy is current | ETag support, `ShallowEtagHeaderFilter` |
| 400 Bad Request | Malformed or invalid input | Binding and validation failures |
| 401 Unauthorized | No valid credentials (despite the name, it means *unauthenticated*) | Spring Security |
| 403 Forbidden | Authenticated, but not allowed | Spring Security, `AccessDeniedException` |
| 404 Not Found | No such resource (or hiding one the caller may not know about) | Your exception handler; no mapping |
| 405 Method Not Allowed | Path exists, method does not | Mapping stage |
| 409 Conflict | State conflict: duplicate email, version clash | Your exception handler |
| 412 Precondition Failed | `If-Match` ETag no longer matches | Your code / conditional checks |
| 415 / 406 | Content type not supported / not acceptable | Mapping and conversion |
| 422 Unprocessable Content | Well-formed but semantically invalid (some APIs use this for validation) | Your choice; Spring's default is 400 |
| 429 Too Many Requests | Rate limit hit; add `Retry-After` | Gateway or rate limiter |
| 500 Internal Server Error | Unexpected server failure | Unhandled exception |
| 503 Service Unavailable | Temporarily overloaded or down; add `Retry-After` | Async timeout, health-based routing |

Two distinctions trip people up. **400 versus 404 for a missing resource**: `GET /users/42` for a user who does not exist is 404; `POST /orders` with `"userId": 42` referring to a missing user is a problem with the *request body*, so 400 or 422 (or 409, depending on your convention) - the URL `/orders` does exist. **401 versus 403**: 401 means "I do not know who you are" and should invite authentication; 403 means "I know who you are and the answer is no".

### Design consequences

Use nouns for resources and let the method carry the verb: `DELETE /orders/42`, not `POST /deleteOrder?id=42`. Never let GET change state - crawlers, prefetchers and caches will call it. Make PUT a full replacement and PATCH a partial one, and document which fields PATCH accepts. When an operation does not fit CRUD (cancel, approve, refund), a POST to a sub-resource such as `POST /orders/42/cancel` is the usual pragmatic answer. Pick one convention for validation failures (400 or 422) and use it everywhere, with a consistent error body.

## MVC CORS Configuration {#c6-cors-mvc}

**Cross-Origin Resource Sharing (CORS)** is the browser mechanism that decides whether JavaScript running on one **origin** (scheme + host + port, e.g. `https://app.example.com`) may read responses from another origin (e.g. `https://api.example.com`). By default, browsers enforce the **same-origin policy**: a script can *send* many cross-origin requests, but it cannot read the response unless the server explicitly allows it with CORS headers. Server-side configuration in Spring decides which origins get those headers.

### What the browser does

For a "simple" request (GET or POST with only basic headers and form-style content types), the browser sends the request with an `Origin` header and checks the response for `Access-Control-Allow-Origin`. For anything else - a `PUT` or `DELETE`, a JSON `Content-Type`, an `Authorization` header - the browser first sends a **preflight** request:

```text
OPTIONS /api/v1/orders/42 HTTP/1.1
Origin: https://app.example.com
Access-Control-Request-Method: DELETE
Access-Control-Request-Headers: authorization
```

and expects an answer such as:

```text
HTTP/1.1 200 OK
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Methods: GET,POST,PUT,DELETE
Access-Control-Allow-Headers: authorization
Access-Control-Max-Age: 3600
```

Only then does it send the real `DELETE`. If the preflight fails, the actual request is never sent, and the browser console shows a CORS error while the server logs show only an `OPTIONS` request (or nothing). This behaviour is defined by the Fetch standard and was not run in a browser for this lesson.

### Configuring it in Spring MVC

Per controller or method, use `@CrossOrigin`:

```java title="Per-controller CORS"
@RestController
@RequestMapping("/api/v1/orders")
@CrossOrigin(origins = "https://app.example.com", maxAge = 3600)
class OrderController { ... }
```

For a whole API, configure it once in a `WebMvcConfigurer`, which is easier to review and keep consistent:

```java title="WebConfig.java"
@Configuration
class WebConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("https://app.example.com", "https://admin.example.com")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .allowedHeaders("Authorization", "Content-Type")
                .exposedHeaders("Location")   // let scripts read this response header
                .allowCredentials(true)
                .maxAge(3600);
    }
}
```

Spring MVC handles preflight requests itself: it matches the `OPTIONS` request against the CORS configuration of the handler that *would* serve the actual request, and answers without invoking your method. A request from an origin that is not allowed is rejected with **403** and the body "Invalid CORS request".

### Rules that cause most CORS bugs

**Credentials and wildcards do not mix.** With `allowCredentials(true)` (needed for cookies or HTTP auth), the browser rejects `Access-Control-Allow-Origin: *`, and Spring refuses the configuration with an error at request time. List the origins, or use `allowedOriginPatterns("https://*.example.com")`, which echoes back the specific matched origin.

**Spring Security runs first.** The security filter chain sees the preflight `OPTIONS` before Spring MVC does. It carries no credentials, so a chain that requires authentication rejects it with 401 and the browser reports a CORS failure. Enable CORS in Security with `http.cors(Customizer.withDefaults())`, which uses a `CorsConfigurationSource` bean (or, when Spring MVC is present, MVC's configuration) to answer preflights before authentication.

**Only list headers the client will read in `exposedHeaders`.** By default scripts can read only a few "safelisted" response headers; `Location` or a custom `X-Total-Count` must be exposed explicitly or JavaScript sees `null`.

> [!IMPORTANT] CORS is not access control
> CORS relaxes a browser restriction; it does not protect your API. `curl`, server-side code and malicious tools ignore it entirely. Authentication and authorisation must still be enforced on every request.

## Multipart Uploads & Downloads {#c6-file-upload-download}

File transfer uses two different mechanisms. **Uploads** from browsers and most clients use `multipart/form-data`, a request body format that carries several parts - files and ordinary fields - separated by a boundary string. **Downloads** are ordinary responses whose body is the file's bytes, with headers that tell the client the type, size and suggested file name.

### Receiving an upload

Spring Boot auto-configures multipart support through the Servlet API (`StandardServletMultipartResolver`). A part arrives as a `MultipartFile`:

```java title="DocumentController.java (upload)"
@PostMapping(path = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
ResponseEntity<DocumentResponse> upload(
        @RequestParam("file") MultipartFile file,
        @RequestPart("meta") @Valid DocumentMeta meta) throws IOException {
    if (file.isEmpty()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "empty file");
    }
    if (!Set.of("application/pdf", "image/png").contains(file.getContentType())) {
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }
    try (InputStream in = file.getInputStream()) {     // stream, do not load into memory
        DocumentResponse saved = documents.store(in, file.getSize(), meta);
        return ResponseEntity.created(URI.create("/documents/" + saved.id())).body(saved);
    }
}
```

`@RequestParam` or `@RequestPart` binds the file part by name. `@RequestPart` can also bind a JSON part (here `meta`) through a message converter, using that part's own `Content-Type`. `getInputStream()` streams the content; `getBytes()` loads it all into memory, which is fine for small avatars and dangerous for large files.

**Limits.** Boot sets `spring.servlet.multipart.max-file-size` to 1MB and `max-request-size` to 10MB by default. Larger uploads fail with `MaxUploadSizeExceededException` before your method runs; handle it in a `@ControllerAdvice` to return 413 Payload Too Large with a clear message rather than a generic error. Raise the limits deliberately for endpoints that need it, and remember the embedded Tomcat has its own limits (`server.tomcat.max-swallow-size`) for oversized requests. The container stores large parts in temporary files (above `spring.servlet.multipart.file-size-threshold`) and deletes them after the request.

**Treat everything about the upload as untrusted.** `getContentType()` is what the client claimed, not what the bytes are; check magic bytes or use a detection library for anything security-relevant. And `getOriginalFilename()` can contain path segments. Never use it to build a storage path, as this program shows:

```java title="SafeName.java"
import java.nio.file.*;
import java.util.UUID;

public class SafeName {
    static final Path ROOT = Path.of("/srv/uploads");

    static Path naive(String original) { return ROOT.resolve(original).normalize(); }

    static Path safe(String original) {
        String name = Path.of(original.replace('\\', '/')).getFileName().toString();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.')) : "";
        if (!ext.matches("\\.[A-Za-z0-9]{1,8}")) ext = "";
        // never trust the client's name for storage; keep it only as metadata.
        // Real code uses UUID.randomUUID(); a name-based UUID keeps this output repeatable.
        Path target = ROOT.resolve(UUID.nameUUIDFromBytes(original.getBytes()) + ext).normalize();
        if (!target.startsWith(ROOT)) throw new IllegalArgumentException("outside upload root");
        return target;
    }

    public static void main(String[] args) {
        for (String n : new String[] {"report.pdf", "../../etc/cron.d/job", "..\\..\\app.jar"}) {
            System.out.println(n + "\n  naive: " + naive(n) + "\n  safe:  " + safe(n));
        }
    }
}
```

```output
report.pdf
  naive: /srv/uploads/report.pdf
  safe:  /srv/uploads/5c6813f4-9dfb-3292-8c10-08edce1c90e2.pdf
../../etc/cron.d/job
  naive: /etc/cron.d/job
  safe:  /srv/uploads/8b942f9a-19fb-3eb1-a934-52ee7bba88e6
..\..\app.jar
  naive: /srv/uploads/..\..\app.jar
  safe:  /srv/uploads/224cce17-5e01-3485-91f4-50654bfff68a.jar
```

The naive version lets `../../etc/cron.d/job` escape the upload directory - a **path traversal** attack that could plant a scheduled job on the server. (The backslash name stays inside the root on Linux, where `\` is an ordinary character, but would escape on Windows.) The safe version generates its own storage name, keeps only a validated extension, and checks that the final path is still under the root. Store the original name in a database column if you need to show it later.

### Serving a download

```java title="DocumentController.java (download)"
@GetMapping("/documents/{id}/content")
ResponseEntity<Resource> download(@PathVariable long id) {
    StoredDocument doc = documents.find(id);                  // throws -> 404 via advice
    Resource body = new FileSystemResource(doc.path());
    ContentDisposition disposition = ContentDisposition.attachment()
            .filename(doc.originalName(), StandardCharsets.UTF_8)
            .build();
    return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(doc.contentType()))
            .contentLength(doc.size())
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(body);
}
```

Returning a `Resource` lets `ResourceHttpMessageConverter` stream the file in chunks rather than loading it into memory, and it also supports **HTTP range requests** (`Range: bytes=0-1023`), so clients can resume interrupted downloads or seek in videos. `Content-Disposition: attachment` asks the browser to save rather than display the file; `inline` asks it to display. Building the header with `ContentDisposition` encodes non-ASCII names correctly (RFC 6266 `filename*=UTF-8''...`) and prevents header injection from names containing quotes or newlines. For generated content - a CSV export assembled row by row - return `StreamingResponseBody` and write to the output stream as you go ([[c6-mvc-async]]).

For very large files in cloud deployments, a common alternative is to not stream through the application at all: store files in object storage and return a short-lived **pre-signed URL**, so clients upload and download directly.

## OpenAPI with springdoc {#c6-openapi-springdoc}

**OpenAPI** is a standard, machine-readable format (JSON or YAML) for describing an HTTP API: its paths, methods, parameters, request and response bodies, status codes and security schemes. **springdoc-openapi** is a library that generates that description automatically from a Spring Boot application's controllers at run time, and serves Swagger UI, an interactive web page for exploring and calling the API.

### Why bother

An API is a contract with other teams. A generated OpenAPI document gives them an always-current description, lets them generate typed clients in TypeScript, Java or Python, lets QA explore endpoints in a browser, and lets you diff the contract in CI to catch breaking changes ([[c6-api-contract-tests]]). Because springdoc reads your actual mappings, the description cannot drift from the code the way a hand-written wiki page does.

### Setup

Add the starter that matches your stack and Boot version. For Spring Boot 3 with Spring MVC that is the springdoc 2.x line:

```xml title="pom.xml (fragment)"
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>2.8.9</version>
</dependency>
```

Check the springdoc compatibility table for the exact release that matches your Boot version; the 2.x line targets Boot 3, and springdoc 3.x targets Boot 4. With no further configuration, the JSON description is served at `/v3/api-docs` and Swagger UI at `/swagger-ui.html` (which redirects to `/swagger-ui/index.html`). WebFlux applications use `springdoc-openapi-starter-webflux-ui` instead.

### What springdoc infers, and what you add

From the code alone springdoc already knows paths, HTTP methods, path, query and header parameters with their types and whether they are required, request and response body schemas (from your DTO classes via Jackson), and Bean Validation constraints (`@NotBlank`, `@Size`, `@Min` appear in the schema). What it cannot infer is *intent*: descriptions, examples, which error statuses an endpoint can return. Add those with annotations from `io.swagger.v3.oas.annotations`:

```java title="Documented endpoint"
@Tag(name = "Users", description = "User accounts")
@RestController
@RequestMapping("/api/v1/users")
class UserController {

    @Operation(summary = "Get a user by id")
    @ApiResponse(responseCode = "200", description = "User found")
    @ApiResponse(responseCode = "404", description = "No user with this id",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    UserResponse get(@Parameter(description = "User id", example = "42")
                     @PathVariable long id) { ... }
}

record UserResponse(
        @Schema(example = "42") long id,
        @Schema(example = "ada@example.com") String email) {}
```

Global information - title, version, servers, security schemes such as a bearer token - goes in an `OpenAPI` bean or `@OpenAPIDefinition`. Group large APIs with `GroupedOpenApi` beans (for example, public versus admin endpoints), each served as its own document.

### Code-first or contract-first

springdoc is **code-first**: you write controllers and the contract is derived. The alternative is **contract-first**: write the OpenAPI YAML, review it with consumers, and generate server interfaces (with OpenAPI Generator) that controllers implement. Code-first is faster for teams that own both sides; contract-first gives stronger guarantees when the contract is negotiated between organisations. Many teams use code-first and protect consumers by committing the generated document and failing CI when it changes in a breaking way.

### In production

The documentation endpoints reveal your full API surface. Common practice is to disable them in production (`springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false` in the production profile), or to keep them behind authentication. If Spring Security is enabled, remember to permit `/v3/api-docs/**` and `/swagger-ui/**` in non-production environments, or the UI will fail to load.

## Worked example: a small, complete resource

Putting the pieces together, here is a controller for a `Book` resource that follows the conventions above. It compiles against `spring-boot-starter-web` and `spring-boot-starter-validation`; the service is an interface you would implement elsewhere.

```java title="BookController.java"
package com.example.books;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

record BookRequest(@NotBlank String title, @NotBlank String author,
                   @Min(1450) @Max(2100) int year) {}
record BookResponse(long id, String title, String author, int year) {}

interface BookService {
    List<BookResponse> search(String author, int page, int size);
    BookResponse get(long id);                 // throws BookNotFoundException
    BookResponse create(BookRequest req);
    BookResponse replace(long id, BookRequest req);
    void delete(long id);
}

class BookNotFoundException extends RuntimeException {
    BookNotFoundException(long id) { super("No book with id " + id); }
}

@RestController
@RequestMapping("/api/v1/books")
class BookController {
    private final BookService books;

    BookController(BookService books) { this.books = books; }

    @GetMapping
    List<BookResponse> search(@RequestParam(required = false) String author,
                              @RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Max(100) int size) {
        return books.search(author, page, size);
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return books.get(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<BookResponse> create(@Valid @RequestBody BookRequest req) {
        BookResponse created = books.create(req);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    BookResponse replace(@PathVariable long id, @Valid @RequestBody BookRequest req) {
        return books.replace(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        books.delete(id);
    }

    @ExceptionHandler(BookNotFoundException.class)
    ProblemDetail notFound(BookNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
```

This code was not compiled for this lesson (no Spring libraries were available), so treat it as a reference shape. Constraint annotations on `@RequestParam` parameters (`@Min(0)`, `@Max(100)`) are applied by Spring Framework 6.1's built-in method validation, which reports failures as `HandlerMethodValidationException` (400) - see [[c6-method-validation]]. In a real service the `@ExceptionHandler` would live in a shared `@ControllerAdvice`.

The expected exchanges, per the behaviour described above:

| Request | Response |
|---|---|
| `GET /api/v1/books?author=Austen` | 200, JSON array |
| `GET /api/v1/books/999` (missing) | 404, `application/problem+json` with `"detail": "No book with id 999"` |
| `GET /api/v1/books/abc` | 400, type mismatch; controller not called |
| `POST` with valid JSON | 201, `Location: http://host/api/v1/books/7`, body with the new book |
| `POST` with `"year": 1200` | 400, validation failure |
| `POST` with `Content-Type: text/plain` | 415 |
| `PATCH /api/v1/books/7` | 405, `Allow` header lists the mapped methods |
| `DELETE /api/v1/books/7` twice | 204, then 404 (state unchanged: idempotent) |

## In real systems

Production APIs add a few habits on top of the mechanics. Controllers stay **thin**: they validate shape, call one service method, and map the result to a DTO; transactions, authorisation rules and business decisions live in services, which keeps them testable without HTTP and reusable from message consumers. URLs carry a **version** (`/api/v1`) or a version header so contracts can evolve. **Error bodies** are consistent across every endpoint, usually `ProblemDetail` from a shared `@ControllerAdvice`, including Spring's own binding exceptions. **Collections are paginated** and filtered by query parameters with enforced maximum page sizes. **Controller tests** use `@WebMvcTest` with `MockMvc`, mocking the service, to check mappings, status codes, validation and JSON shape in milliseconds ([[c6-webmvctest]]). And the **OpenAPI document** is published and diffed in CI.

## Trade-offs and alternatives

Annotated controllers are declarative and concise: one annotation replaces pages of servlet parsing code, and the same conventions are understood by every Spring developer. The costs are that behaviour is spread across annotations and global configuration (a status code may come from the method, an exception class, an advice, or Spring's defaults), and that controllers attract logic they should not hold.

Alternatives exist. **Functional endpoints** (`RouterFunction` and `HandlerFunction`, available in both MVC and WebFlux) define routes in code rather than annotations, which some teams find easier to compose and test. **JAX-RS** implementations such as Jersey can run in Boot but are less integrated. **GraphQL** (Spring for GraphQL) replaces many endpoints with one query endpoint when clients need flexible data shapes, and **gRPC** suits internal service-to-service calls with strict contracts. For typical resource-oriented HTTP APIs in Spring, annotated `@RestController`s remain the default choice.

## Common mistakes

**Using `@Controller` for an API.** Returned strings become view names and fail without a template engine. Use `@RestController`.

**Exposing JPA entities directly.** Serialising entities leaks internal fields, triggers lazy-loading exceptions or N+1 queries, and lets clients bind fields they should not set. Map to request and response DTOs ([[c6-entity-exposure]]).

**`@RequestMapping` without a method on a handler method.** It answers every HTTP method, including DELETE on a read endpoint. Use `@GetMapping` and friends.

**Returning 200 for everything.** Errors with 200 and an `"error"` field in the body break clients, caches and monitoring, which all key off the status. Use the status code; put details in a `ProblemDetail` body.

**Business logic and repositories in controllers.** It couples HTTP to persistence, prevents reuse, and makes tests slow. Delegate to a service.

**Building storage paths from `getOriginalFilename()`.** It allows path traversal. Generate your own names.

**Fixing CORS in MVC while Spring Security rejects the preflight.** Enable `http.cors(...)` so the preflight is answered before authentication.

**Accepting unbounded page sizes.** `?size=1000000` can take down the database. Validate or clamp parameters.

## Interview perspective

**"What is the difference between @Controller and @RestController?"** `@RestController` is `@Controller` plus `@ResponseBody`: return values are written as response bodies through message converters instead of being resolved as view names. Mention that `ResponseEntity` is always a body, and that a `String` from a `@RestController` is plain text.

**"How do you return 201 with a Location header?"** `ResponseEntity.created(uri).body(dto)`, building the URI with `ServletUriComponentsBuilder.fromCurrentRequest()`. A follow-up may ask why `Location` matters: clients find the new resource without guessing its URL.

**"PUT versus PATCH versus POST?"** PUT replaces the resource at a client-known URL and is idempotent; PATCH partially modifies and is not guaranteed idempotent; POST creates under a collection or runs a process and is not idempotent. Strong candidates explain why idempotency matters for retries and mention idempotency keys.

**"What happens if a required query parameter is missing, or the JSON is malformed?"** Both are 400s produced before the controller runs: `MissingServletRequestParameterException` and `HttpMessageNotReadableException`. A wrong content type is 415.

**"How do you configure CORS for a SPA calling your API with cookies?"** Global `addCorsMappings` with explicit origins (not `*`), `allowCredentials(true)`, the needed methods and headers, and `http.cors()` in Spring Security so preflights pass. Add that CORS does not replace authentication.

**"How do you handle file uploads safely?"** `MultipartFile`, size limits, streaming instead of `getBytes()` for large files, content verification, and generated storage names to prevent path traversal.

## Practice

1. Write a `@RestController` for a `Note` resource with list (paginated, max size 50), get, create (201 + `Location`), replace and delete. Write the table of expected statuses for at least eight requests, including binding failures.
2. Change the controller to `@Controller` without a template engine and call `GET /notes/1`. Explain the error you see and which component produced it.
3. In `Idempotency.java`, add an idempotency key to `post` so that a retried request with the same key returns the stored result instead of creating a duplicate. What must the server store, and for how long?
4. Configure CORS for `https://app.example.com` with credentials. Use `curl -i -X OPTIONS` with `Origin` and `Access-Control-Request-Method` headers to see the preflight response, then repeat with a disallowed origin.
5. Add an upload endpoint with a 5MB limit and a handler for `MaxUploadSizeExceededException` that returns 413 as `ProblemDetail`.
6. Add springdoc to a project, document one endpoint's 404 response, and disable the docs in a `prod` profile.

## Quick revision {#quick-revision}

- `@RestController` = `@Controller` + `@ResponseBody`: return values are bodies. In `@Controller`, a `String` is a view name; `ResponseEntity` is always a body.
- `@RequestMapping` on the class is a prefix; use `@GetMapping`/`@PostMapping`/`@PutMapping`/`@PatchMapping`/`@DeleteMapping` on methods. HEAD and OPTIONS are automatic.
- `PathPatternParser`: `{var}`, `{var:regex}`, `*`, `**` (end only), `{*rest}`; most specific match wins; duplicates fail at startup; trailing slash not matched since Framework 6.0.
- `consumes` vs `Content-Type` → 415; `produces` vs `Accept` → 406; path but wrong method → 405 with `Allow`; no path → 404.
- `@PathVariable` for identity, `@RequestParam` for filters/paging (required by default; `defaultValue` makes optional), `@RequestHeader` for metadata. Conversion failure → 400. `-parameters` needed for implicit names.
- `@RequestBody`: converter by `Content-Type`; missing or malformed → 400; wrong type → 415; `@Valid` failure → 400. Missing annotation → silent nulls.
- 200 default; `@ResponseStatus` for fixed statuses; `ResponseEntity.created/ok/noContent/notFound` for dynamic status and headers; `ProblemDetail` for errors.
- Safe: GET, HEAD, OPTIONS. Idempotent: those plus PUT, DELETE. POST neither; PATCH not guaranteed. Idempotency is about server state, not identical responses.
- 401 unauthenticated, 403 forbidden, 404 missing resource, 409 conflict, 422 or 400 for validation, 429 rate limit, 503 overloaded.
- CORS: browser-enforced; preflight `OPTIONS`; `@CrossOrigin` or `addCorsMappings`; credentials forbid `*` (use explicit origins or `allowedOriginPatterns`); enable `http.cors()` in Security; expose custom headers.
- Uploads: `MultipartFile`, defaults 1MB per file / 10MB per request, stream large files, never trust client name or content type. Downloads: `ResponseEntity<Resource>`, `ContentDisposition` builder, range support.
- springdoc: `springdoc-openapi-starter-webmvc-ui` (2.x for Boot 3, 3.x for Boot 4); `/v3/api-docs`, `/swagger-ui.html`; `@Operation`, `@ApiResponse`, `@Schema`; disable or secure in production.

## Key takeaways {#key-takeaways}

- A REST controller translates between HTTP and Java; keep it thin and put decisions in services.
- `@RestController` writes return values as bodies; `@Controller` resolves view names - one annotation decides which.
- Mappings combine path, method, `consumes` and `produces`; many 4xx statuses (404, 405, 406, 415, binding 400s) are produced before your method runs.
- Use the path for identity, query parameters for filtering and paging, headers for metadata, and a validated DTO for the body.
- Status codes and method semantics are read by clients, caches and retry logic; idempotent methods make retries safe, and POST needs idempotency keys when duplicates matter.
- CORS is a browser rule configured on the server, must be enabled in Spring Security too, and is never a substitute for authentication.
- Treat uploaded files as hostile input, stream large files, and generate the OpenAPI contract from code while controlling who can see it.

```quiz
Q: A class annotated `@Controller` (no `@ResponseBody`) has `@GetMapping("/status") String status() { return "ok"; }` and no template engine on the classpath. What does a client get?
- [ ] The text `ok` with status 200
- [ ] The JSON string `"ok"`
- [x] An error, because `"ok"` is treated as a view name that cannot be resolved
- [ ] 404, because the method is not registered
> Without `@ResponseBody`, a `String` return is handled by `ViewNameMethodReturnValueHandler` as a view name, and with no template engine there is no view to render, so the request fails. The method is registered (it is mapped), so it is not a 404. `@RestController` or `@ResponseBody` would produce the text `ok` - as plain text, not a JSON string.
```

```quiz
Q: A client sends `POST /api/v1/books` with a valid JSON body but `Content-Type: text/plain`. The method is `@PostMapping(consumes = "application/json")`. What happens?
- [ ] 400, because the JSON cannot be parsed
- [x] 415 Unsupported Media Type, and the method is never invoked
- [ ] 406 Not Acceptable
- [ ] 201, because Spring sniffs the body and sees JSON
> `consumes` is matched against `Content-Type` during mapping. No method consumes `text/plain` on that path, so Spring raises `HttpMediaTypeNotSupportedException` → 415. 406 is the `Accept`/`produces` mismatch; Spring does not inspect the body to guess its type.
```

```quiz
Q: A mobile client's network drops after it sends a request, so it retries automatically. For which request is a blind retry safe without extra server-side support?
- [ ] `POST /orders` creating an order
- [x] `PUT /users/42` with the full user representation
- [ ] `PATCH /accounts/7` with `{"balanceDelta": -50}`
- [ ] Any of them, because HTTP guarantees exactly-once delivery
> PUT is idempotent: applying the same full replacement twice leaves the same state. POST creates a new order each time, and this PATCH applies a relative change, so repeating either changes state again. HTTP gives no exactly-once guarantee, which is why POST endpoints that must avoid duplicates use idempotency keys.
```

```quiz
Q: A single-page app on `https://app.example.com` calls your API with cookies. CORS is configured with `allowedOrigins("*")` and `allowCredentials(true)`, and every request fails. Why?
- [ ] Spring does not support credentials in CORS
- [x] Credentialed requests cannot use a wildcard origin; you must list origins or use `allowedOriginPatterns`
- [ ] The browser requires `allowedMethods("*")` as well
- [ ] CORS must be configured in the controller, not globally
> The CORS rules forbid `Access-Control-Allow-Origin: *` together with credentials, and Spring rejects that combination. Listing specific origins, or using `allowedOriginPatterns`, makes Spring echo the matched origin. Global configuration through `addCorsMappings` is fully supported; also remember to enable CORS in Spring Security.
```

```quiz
Q: Why should an upload handler not save files to `uploadDir.resolve(file.getOriginalFilename())`?
- [ ] Original file names are always null in Spring
- [ ] It is slower than generating a name
- [x] The client controls the name, so values like `../../etc/x` can write outside the upload directory
- [ ] Spring deletes files saved under their original names after the request
> `getOriginalFilename()` is whatever the client sent, and path segments in it can escape the target directory after resolution (path traversal). Generate a storage name, validate the extension, check the normalised path stays under the root, and keep the original name only as metadata.
```
