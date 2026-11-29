---
summary: When a Spring MVC controller throws, something has to turn that exception into an HTTP status and a body the client can rely on. You will learn how @ExceptionHandler and @ControllerAdvice do that, the resolver chain DispatcherServlet walks behind them, how to return RFC 9457 Problem Details, and how to design error responses that are stable, traceable and safe to expose.
difficulty: intermediate
minutes: 60
objectives:
  - Trace what DispatcherServlet does with an exception thrown by a controller, naming each HandlerExceptionResolver it tries
  - Implement a global @RestControllerAdvice that maps domain exceptions to correct status codes
  - Predict which @ExceptionHandler method Spring picks when several could match
  - Design a stable validation error contract on top of ProblemDetail
  - Explain how a correlation ID links a client's error response to the server's logs
  - Debug and prevent error responses that leak stack traces, SQL or internal class names
---

## Introduction

Every API fails sometimes. A client asks for an order that does not exist, sends a form with an empty email, tries to create a username that is already taken, or hits a bug in your code. In each case a Java exception is thrown somewhere below the controller. The question this lesson answers is: **what HTTP response does the client receive?**

Without a plan, the answer is "whatever happens to happen". One controller catches `OrderNotFoundException` and returns `404` with a plain string; another forgets, so the client gets a `500` with Spring Boot's default JSON; a third returns `200` with `{"error": true}`. A frontend developer consuming this API now has to write three kinds of error parsing, and the one `500` that leaked a SQL statement is a security finding waiting to be filed.

**Global exception handling** is the Spring MVC answer: controllers and services throw meaningful exceptions and do not catch them; one central component — a `@ControllerAdvice` class with `@ExceptionHandler` methods — maps each exception type to a status code and a consistent body. Since Spring Framework 6 (Spring Boot 3), that body has a standard shape too: **Problem Details**, defined by RFC 9457.

This lesson builds that system from the bottom up: how a single handler method works, how to make it global, what machinery inside `DispatcherServlet` calls it, which response format to use, and three production concerns — stable validation errors, correlation IDs and information leaks.

## Before you start

- [[c6-dispatcherservlet]] — the front controller every Spring MVC request passes through; exception resolution is one of its steps.
- [[c6-request-lifecycle]] — the order of filters, handler mapping, handler invocation and response writing.
- [[c6-rest-controllers]] — `@RestController`, `ResponseEntity` and how return values become JSON.
- [[c6-validation]] — `@Valid` and Bean Validation; the validation sections here assume you know what a constraint violation is.
- [[c6-http-status-semantics]] — what 400, 404, 409, 422 and 500 mean, so the mapping choices make sense.

## The intuition

Think of a hospital's triage desk. Doctors on the wards (controllers and services) do not each decide how to file a complaint with the patient's insurer when something goes wrong; they write down *what happened* ("medication unavailable", "patient not found in records") and pass it to one desk that knows the insurer's forms. The desk turns every incident into the same form, with the right code, a reference number and only the information the insurer is allowed to see.

In Spring MVC, the exception object is the incident note, the `@ControllerAdvice` is the desk, the HTTP status plus body is the form, and the correlation ID is the reference number. The analogy stops where the desk can decline: if no handler recognises an exception, Spring passes it on to the next resolver and, eventually, to the servlet container's error page mechanism.

```mermaid title="Where an exception goes in Spring MVC"
flowchart TB
  C["Controller or service throws"] --> DS["DispatcherServlet catches"]
  DS --> R1["ExceptionHandlerExceptionResolver: @ExceptionHandler methods"]
  R1 -->|"no match"| R2["ResponseStatusExceptionResolver: @ResponseStatus, ResponseStatusException"]
  R2 -->|"no match"| R3["DefaultHandlerExceptionResolver: Spring MVC's own exceptions"]
  R3 -->|"no match"| E["Rethrown to the container: error dispatch to /error"]
  R1 -->|"handled"| OK["Response written"]
  R2 -->|"handled"| OK
  R3 -->|"handled"| OK
```

## @ExceptionHandler {#c6-exceptionhandler}

`@ExceptionHandler` marks a method that Spring calls **instead of** letting an exception escape. You declare which exception types the method handles, and whatever the method returns becomes the response, exactly as if a controller method had returned it.

The simplest place to put one is inside a controller. It then handles exceptions thrown by *that controller's* handler methods only:

```java title="OrderController.java"
@RestController
@RequestMapping("/orders")
class OrderController {

    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/{id}")
    OrderDto get(@PathVariable long id) {
        return orders.find(id); // throws OrderNotFoundException when absent
    }

    @ExceptionHandler(OrderNotFoundException.class)
    ResponseEntity<String> notFound(OrderNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }
}
```

A request for `GET /orders/42` where order 42 does not exist goes like this: `get` calls the service, the service throws `OrderNotFoundException("Order 42 not found")`, the exception propagates out of `get`, `DispatcherServlet` catches it, finds `notFound` as a matching handler, invokes it, and writes `404` with body `Order 42 not found`. The controller method itself contains no `try`/`catch`, which is the whole point: the happy path reads as the happy path.

### What a handler method may accept and return

Handler methods are invoked with the same flexible argument resolution as controller methods, though with a smaller menu. Useful parameters include:

| Parameter | What you get |
|---|---|
| The exception (any matching type) | The thrown exception, or the cause that matched |
| `HttpServletRequest`, `WebRequest`, `HttpServletResponse` | The current request and response |
| `HandlerMethod` | The controller method that threw |
| `Locale`, `Principal`, `HttpSession` | Request context |

For the return value, you can use `ResponseEntity<T>`, a plain object (written as JSON if the method or class carries `@ResponseBody`), `ProblemDetail`, `ErrorResponse`, a `ModelAndView` for HTML pages, or `void` if you wrote to the response yourself. You can also put `@ResponseStatus(HttpStatus.NOT_FOUND)` on the method to set the status while returning a plain body.

If the annotation lists no types — `@ExceptionHandler` alone — Spring takes the types from the method's exception parameters. Listing them explicitly is clearer and lets one method handle several unrelated types:

```java
@ExceptionHandler({OrderNotFoundException.class, CustomerNotFoundException.class})
ResponseEntity<String> notFound(RuntimeException ex) { ... }
```

### How Spring picks among several matching handlers

Exceptions form a class hierarchy, so one thrown exception often matches several handlers. Suppose these three exist:

```java
@ExceptionHandler(Exception.class)          ProblemDetail any(Exception ex)
@ExceptionHandler(RuntimeException.class)   ProblemDetail runtime(RuntimeException ex)
@ExceptionHandler(NotFoundException.class)  ProblemDetail notFound(NotFoundException ex)
```

Spring's `ExceptionHandlerMethodResolver` ranks the candidates by **depth**: how many steps up the class hierarchy it takes from the thrown type to the declared type. The closest wins. The program below reproduces that rule with plain Java so you can run it and change the types:

```java title="HandlerMatch.java"
import java.util.*;

public class HandlerMatch {
    static class NotFoundException extends RuntimeException {}
    static class OrderNotFoundException extends NotFoundException {}

    // Distance from the thrown type up to a declared handler type.
    static int depth(Class<?> declared, Class<?> thrown) {
        int d = 0;
        for (Class<?> c = thrown; c != null; c = c.getSuperclass(), d++) {
            if (c == declared) return d;
        }
        return Integer.MAX_VALUE;
    }

    static Optional<Class<?>> pick(List<Class<?>> handlers, Throwable ex) {
        return handlers.stream()
                .filter(h -> h.isInstance(ex))
                .min(Comparator.comparingInt(h -> depth(h, ex.getClass())));
    }

    public static void main(String[] args) {
        List<Class<?>> advice = List.of(Exception.class, RuntimeException.class,
                NotFoundException.class);
        for (Throwable ex : List.of(new OrderNotFoundException(),
                new IllegalArgumentException(), new java.io.IOException())) {
            System.out.printf("%-24s -> %s%n", ex.getClass().getSimpleName(),
                    pick(advice, ex).map(Class::getSimpleName).orElse("none"));
        }
    }
}
```

```output
OrderNotFoundException   -> NotFoundException
IllegalArgumentException -> RuntimeException
IOException              -> Exception
```

`OrderNotFoundException` is one step from `NotFoundException`, two from `RuntimeException` and three from `Exception`, so `NotFoundException`'s handler wins. A checked `IOException` is not a `RuntimeException` at all, so only the `Exception` handler matches.

Two further rules complete the picture. First, if the thrown exception itself matches nothing, Spring tries its **cause** — since Spring 5.3 at any nesting level — so a handler for `OrderNotFoundException` still fires when some layer wrapped it in another exception. A direct match on the outer exception always beats a match on a cause. Second, handlers **inside the controller** are consulted before any global advice, regardless of how specific the advice's handlers are. The next section adds the ordering rules between advice classes.

### When a handler cannot help

An `@ExceptionHandler` only sees exceptions raised while `DispatcherServlet` is invoking a handler, including the argument resolution and validation just before the call. It never sees exceptions thrown in a servlet filter, because filters run before `DispatcherServlet` exists in the call stack; see [[c6-filters]]. It also cannot change a response that has already been **committed** — once headers have been flushed to the client, for example halfway through streaming a large body, the status line is gone and Spring can only log the failure. And if the handler method itself throws, that new exception is not fed back into the handlers; it propagates to the container.

```quiz
Q: A controller has `@ExceptionHandler(RuntimeException.class)` and a global advice has `@ExceptionHandler(OrderNotFoundException.class)`. The controller throws `OrderNotFoundException`. Which runs?
- [ ] The advice's handler, because `OrderNotFoundException` is the closer type
- [x] The controller's own handler, because local handlers are tried before any advice
- [ ] Both, in order of specificity
> Spring first looks for a matching handler in the controller that threw. Depth ranking only applies among the methods of one class. The local `RuntimeException` handler matches, so the advice is never consulted. Only one handler ever runs for an exception.
```

## @ControllerAdvice & @RestControllerAdvice {#c6-controlleradvice}

Local handlers do not scale. Every controller that loads orders would need its own `OrderNotFoundException` handler, and the `500` fallback would be copied everywhere. **`@ControllerAdvice`** solves this: it marks a class whose `@ExceptionHandler` (and `@InitBinder` and `@ModelAttribute`) methods apply to **many controllers at once** — by default, all of them.

`@ControllerAdvice` is itself annotated with `@Component`, so component scanning picks the class up as a bean. **`@RestControllerAdvice`** is `@ControllerAdvice` plus `@ResponseBody`, the same relationship as `@RestController` to `@Controller`: return values are written to the response body by message converters (usually as JSON) rather than interpreted as view names.

```java title="GlobalExceptionHandler.java"
@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateUsernameException.class)
    ProblemDetail conflict(DuplicateUsernameException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Username is already taken");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Unhandled exception", ex);   // full detail goes to the log only
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred");
    }
}
```

Now every controller in the application gets the same behaviour. A service deep in the order module throws `OrderNotFoundException extends NotFoundException`, and the client receives a `404` Problem Details body without the controller knowing that error handling exists.

A detail that confuses people: `ProblemDetail` and `ResponseEntity` return values are written as the body **even in a plain `@ControllerAdvice`** without `@ResponseBody`, because Spring's `HttpEntityMethodProcessor` handles those types directly. The distinction only matters when you return an ordinary object such as an `ApiError` record; then you need `@RestControllerAdvice` (or `@ResponseBody` on the method), or Spring will try to resolve the return value as a view.

### Designing the exception types

Global handling works best when exceptions carry **meaning, not HTTP**. A service throws `OrderNotFoundException`, not `HttpNotFoundException`; the advice decides that "not found" means `404`. That keeps the service usable from a message consumer or a batch job, where there is no HTTP at all.

A small hierarchy is usually enough:

```java title="Domain exceptions"
public abstract class DomainException extends RuntimeException {
    protected DomainException(String message) { super(message); }
}

public class NotFoundException extends DomainException {
    public NotFoundException(String resource, Object id) {
        super("%s %s not found".formatted(resource, id));
    }
}

public class OrderNotFoundException extends NotFoundException {
    public OrderNotFoundException(long id) { super("Order", id); }
}

public class BusinessRuleViolation extends DomainException {
    private final String code;
    public BusinessRuleViolation(String code, String message) {
        super(message);
        this.code = code;
    }
    public String code() { return code; }
}
```

One handler for `NotFoundException` now covers every resource type, and new `XxxNotFoundException` classes need no new handler. Unchecked exceptions (subclasses of `RuntimeException`) are the norm here because they pass through service and repository signatures without `throws` clauses and because Spring's transaction management rolls back on unchecked exceptions by default.

### Scoping advice and ordering several advice classes

By default an advice applies to every controller. You can narrow it with attributes on the annotation:

```java
@RestControllerAdvice(basePackages = "com.acme.billing")           // by package
@RestControllerAdvice(assignableTypes = {InvoiceController.class})  // by class
@RestControllerAdvice(annotations = RestController.class)           // by annotation
```

Scoping is useful in a modular monolith where the billing module has its own error codes, or when an application serves both HTML pages and a JSON API and wants different error formats for each.

When several advice beans exist, Spring sorts them by `@Order` (or the `Ordered` interface); lower values come first, and advice without an order goes last. Then comes the rule that trips people up: Spring walks the advice beans **in that order and uses the first bean that has any matching handler**. Depth ranking only happens *inside* that one bean. If a broad advice with `@ExceptionHandler(Exception.class)` sorts before a specific one, it swallows everything:

```java
@Order(1)  @RestControllerAdvice class Fallbacks   { @ExceptionHandler(Exception.class) ... }
@Order(2)  @RestControllerAdvice class OrderErrors { @ExceptionHandler(OrderNotFoundException.class) ... }
// OrderNotFoundException -> Fallbacks wins: it is first and it matches
```

The fix is to give the catch-all advice the lowest precedence (`@Order(Ordered.LOWEST_PRECEDENCE)`) or, simpler, to keep all handlers for one API in a single advice class so depth ranking does the work.

### Extending ResponseEntityExceptionHandler

Spring MVC throws its own exceptions for protocol-level problems: `HttpRequestMethodNotSupportedException` (405), `HttpMediaTypeNotSupportedException` (415), `MissingServletRequestParameterException` (400), `MethodArgumentNotValidException` (400), `NoResourceFoundException` (404, Spring 6.1+), and others. **`ResponseEntityExceptionHandler`** is a base class with an `@ExceptionHandler` covering all of them, each delegating to an overridable `protected` method and producing a `ProblemDetail` body. Extending it gives your advice correct statuses for those cases, and you override only what you want to customise:

```java title="ApiExceptionHandler.java"
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ex.getBody();
        body.setDetail("Use one of: " + ex.getSupportedHttpMethods());
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
```

Do not also declare your own `@ExceptionHandler(MethodArgumentNotValidException.class)` in a class that extends `ResponseEntityExceptionHandler`: the base class already maps that type, and two methods for the same type in one advice is an ambiguity error at startup. Override `handleMethodArgumentNotValid` instead.

Spring Boot can register such an advice for you: setting `spring.mvc.problemdetails.enabled=true` adds a `ProblemDetailsExceptionHandler` (a `ResponseEntityExceptionHandler` subclass) unless you define your own. It is off by default in Boot 3.

> [!TIP] Logging belongs in the advice
> Log each exception once, at the boundary. If a service logs and rethrows, and the advice logs again, every failure shows up twice with two stack traces, and alert counts double. Log `4xx` client errors at `DEBUG` or `INFO` (they are the client's mistake) and `5xx` at `ERROR` with the stack trace.

## HandlerExceptionResolver Chain {#c6-handler-exception-resolvers}

`@ExceptionHandler` methods do not run by magic. They are called by one implementation of a lower-level strategy interface, **`HandlerExceptionResolver`**, and knowing the chain explains several behaviours that otherwise look random: why `@ResponseStatus` on an exception class works, why a `405` appears without any handler, and where Spring Boot's `/error` JSON comes from.

```java
public interface HandlerExceptionResolver {
    @Nullable
    ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
                                  @Nullable Object handler, Exception ex);
}
```

A resolver returns a `ModelAndView` to say "handled" (an *empty* `ModelAndView` means "handled, and I already wrote the response"), or `null` to say "not mine, ask the next one".

### What DispatcherServlet does

Inside `DispatcherServlet.doDispatch`, handler invocation is wrapped in a `try`/`catch`. When an exception escapes, `processHandlerException` iterates over the registered resolvers in order and stops at the first non-null result. The default chain, assembled by `WebMvcConfigurationSupport` into a `HandlerExceptionResolverComposite`, is:

| Order | Resolver | Handles |
|---|---|---|
| 1 | `ExceptionHandlerExceptionResolver` | `@ExceptionHandler` methods, local first, then `@ControllerAdvice` beans |
| 2 | `ResponseStatusExceptionResolver` | Exceptions annotated with `@ResponseStatus`, and `ResponseStatusException` |
| 3 | `DefaultHandlerExceptionResolver` | Spring MVC's standard exceptions: 405, 406, 415, missing parameters, type mismatches |

Spring Boot adds `DefaultErrorAttributes` in front of these. It is also a `HandlerExceptionResolver`, but it always returns `null`: its only job is to stash the exception in a request attribute so that the error page built later can describe it.

```mermaid title="A request that throws OrderNotFoundException"
sequenceDiagram
  participant T as Tomcat
  participant D as DispatcherServlet
  participant C as OrderController
  participant R as Resolver chain
  participant A as GlobalExceptionHandler
  T->>D: GET /orders/42
  D->>C: get(42)
  C-->>D: throws OrderNotFoundException
  D->>R: processHandlerException
  R->>A: ExceptionHandlerExceptionResolver invokes notFound(ex)
  A-->>R: ProblemDetail status 404
  R-->>D: empty ModelAndView, response written
  D-->>T: 404 application/problem+json
```

### The second and third resolvers

`ResponseStatusExceptionResolver` lets you attach a status without writing a handler:

```java
@ResponseStatus(HttpStatus.NOT_FOUND)
class InvoiceNotFoundException extends RuntimeException { }

// or, ad hoc in a controller:
throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice 7 not found");
```

These are convenient for small services, but they put HTTP knowledge into the exception or controller and, by themselves, produce a response through `response.sendError(...)`, which triggers the container's error page mechanism described below rather than writing your chosen body. With an `@ExceptionHandler` you control the body directly.

`DefaultHandlerExceptionResolver` is why a `POST` to a `GET`-only endpoint yields `405` with an `Allow` header even if you wrote no code for it. It also uses `sendError`.

Since Spring 6.0, many of these framework exceptions implement **`ErrorResponse`**, an interface exposing a status, headers and a `ProblemDetail` body. `ResponseStatusException` implements it too, as does `ErrorResponseException`, a base class you can extend for your own exceptions to carry a ready-made Problem Details body.

### When nothing resolves: the /error fallback

If every resolver returns `null`, `DispatcherServlet` rethrows. The exception reaches the servlet container (embedded Tomcat in a default Boot app), which performs an **error dispatch**: it forwards the request internally to the configured error page, which Spring Boot registers as `/error`. The same happens when a resolver calls `response.sendError(404)`. Boot's **`BasicErrorController`** serves `/error`, building a JSON body from `DefaultErrorAttributes` for API clients or the "Whitelabel Error Page" for browsers:

```json
{
  "timestamp": "2026-11-29T10:15:30.120+00:00",
  "status": 500,
  "error": "Internal Server Error",
  "path": "/orders/42"
}
```

The error dispatch is a second trip through the servlet machinery: filters registered for the `ERROR` dispatcher type run again, and `DispatcherServlet` handles `/error` as a normal request. That is why a request ID filter that only runs on `REQUEST` dispatches can be missing from the logs of the error request, a point [[c6-once-per-request-filter]] returns to.

### Writing your own resolver

You rarely need one, but implementing `HandlerExceptionResolver` (often by extending `AbstractHandlerExceptionResolver` for ordering and handler filtering) and registering it as a bean, or adding it through `WebMvcConfigurer.extendHandlerExceptionResolvers`, lets you handle exceptions in a way the annotation model cannot express — for example, choosing a response format from a legacy header across all controllers. Use `extendHandlerExceptionResolvers`; overriding `configureHandlerExceptionResolvers` *replaces* the defaults, so `@ExceptionHandler` stops working.

```quiz
Q: An exception class is annotated `@ResponseStatus(HttpStatus.CONFLICT)`, and a `@RestControllerAdvice` has `@ExceptionHandler(RuntimeException.class)` returning 500. The exception extends `RuntimeException`. What status does the client see?
- [ ] 409, because the annotation on the exception is more specific
- [x] 500, because ExceptionHandlerExceptionResolver runs first and finds a matching handler
- [ ] 409 and 500 are both sent, last one wins
> Resolvers are tried in order and the first to handle the exception ends the search. `@ExceptionHandler` methods are resolver number one; `@ResponseStatus` is only consulted by resolver number two, which never runs here. Catch-all handlers therefore override `@ResponseStatus` annotations.
```

## ProblemDetail & RFC 9457 {#c6-problemdetail}

Every team that builds an API eventually invents an error body: `{"error": "...", "code": 123}`, `{"message": "..."}`, `{"errors": [...]}`. **RFC 9457, "Problem Details for HTTP APIs"** (July 2023, which obsoletes RFC 7807 from 2016) standardises that shape so clients and tools can parse errors from any API the same way. Spring Framework 6.0 added **`ProblemDetail`**, a class that models it.

A Problem Details response uses the media type `application/problem+json` and a JSON object with these standard members, all optional:

| Member | Meaning |
|---|---|
| `type` | A URI identifying the *kind* of problem. Defaults to `about:blank`, meaning "nothing beyond the status code". |
| `title` | A short human-readable summary of the problem type; should be the same for every occurrence of that type. |
| `status` | The HTTP status code, repeated for convenience. |
| `detail` | A human-readable explanation of *this* occurrence. |
| `instance` | A URI identifying this occurrence, often the request path. |

Problem types may add **extension members** — any extra fields, such as `errors` or `traceId`. RFC 9457 adds guidance over 7807, including a registry of common problem types and advice on reporting multiple problems.

```http
HTTP/1.1 404 Not Found
Content-Type: application/problem+json

{
  "type": "https://api.acme.com/problems/not-found",
  "title": "Resource not found",
  "status": 404,
  "detail": "Order 42 not found",
  "instance": "/orders/42"
}
```

### Building ProblemDetail in Spring

`ProblemDetail` has static factories and setters:

```java
ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Order 42 not found");
pd.setType(URI.create("https://api.acme.com/problems/not-found"));
pd.setTitle("Resource not found");
pd.setProperty("resource", "Order");   // extension member
```

When a handler returns `ProblemDetail`, Spring sets the response status from `pd.getStatus()`, fills `instance` with the request path if you left it empty, and writes the body with `Content-Type: application/problem+json` (Jackson serialises the properties map as top-level fields). If you need headers as well, wrap it: `ResponseEntity.status(404).header(...).body(pd)`.

For your own exceptions, extending **`ErrorResponseException`** keeps the status and body together with the exception:

```java title="OrderNotFoundException.java"
public class OrderNotFoundException extends ErrorResponseException {
    public OrderNotFoundException(long id) {
        super(HttpStatus.NOT_FOUND, asProblem(id), null);
    }

    private static ProblemDetail asProblem(long id) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "Order " + id + " not found");
        pd.setType(URI.create("https://api.acme.com/problems/not-found"));
        return pd;
    }
}
```

With `ResponseEntityExceptionHandler` in place (or `spring.mvc.problemdetails.enabled=true`), such an exception needs no handler at all. The trade-off is that the domain exception now depends on Spring Web; many teams prefer plain domain exceptions plus an advice that builds the `ProblemDetail`.

### Choosing `type` URIs and titles

The `type` is the field clients should branch on — it is the stable identifier, while `detail` is free text that may change or be translated. Pick a small, documented set (`.../problems/validation`, `.../problems/not-found`, `.../problems/insufficient-funds`), make the URIs resolve to a documentation page if you can, and never change them once published. `about:blank` is fine for problems where the status code says everything. Spring can also localise `title` and `detail` from a `MessageSource` using codes derived from the exception class, which is useful for user-facing messages.

> [!NOTE] Not every client asks for JSON
> If a client sends `Accept: application/xml` and Jackson XML is on the classpath, Spring can render `application/problem+xml`. If the client's `Accept` header rules out every format Spring can produce, the handler's own response fails with `HttpMediaTypeNotAcceptableException`; keep error responses tolerant by not restricting `produces` on your handlers.

## Stable Validation Error Responses {#c6-validation-error-contract}

A **validation error contract** is the agreed, documented shape of the response a client receives when its input is invalid. Validation errors deserve their own design because they are the errors a client is *expected* to handle programmatically: a sign-up form needs to highlight the email field and show "must be a valid email" beneath it. If the response shape varies between endpoints or changes between releases, every client breaks.

### Where validation exceptions come from

Spring MVC raises different exceptions depending on what was validated (see [[c6-validation]] and [[c6-method-validation]]):

| Situation | Exception (Spring 6.1+) |
|---|---|
| `@Valid @RequestBody CreateUser body` fails | `MethodArgumentNotValidException` |
| `@Valid` on a `@ModelAttribute` (form / query object) fails | `MethodArgumentNotValidException` (a `BindException`) |
| Constraints directly on parameters, e.g. `@RequestParam @Min(1) int page`, with built-in method validation | `HandlerMethodValidationException` |
| `@Validated` service bean method fails | `ConstraintViolationException` (Jakarta) |
| Body is not parseable JSON, or a field has the wrong type | `HttpMessageNotReadableException` |
| Path or query value cannot convert, e.g. `/orders/abc` for a `long` | `MethodArgumentTypeMismatchException` |

Out of the box, the first one produces a `400` with a fairly bare body. A stable contract maps *all* of them to one shape.

### Designing the shape

A good shape is boring and explicit: one `type` for all validation failures, a stable `errors` array, and per-error fields that do not depend on the Java class names or the default message bundle:

```json
{
  "type": "https://api.acme.com/problems/validation",
  "title": "Request validation failed",
  "status": 400,
  "detail": "2 fields are invalid",
  "instance": "/users",
  "errors": [
    { "field": "email", "code": "Email", "message": "must be a well-formed email address" },
    { "field": "age",   "code": "Min",   "message": "must be greater than or equal to 18" }
  ]
}
```

The `code` is the constraint annotation's simple name, which Spring exposes as the last entry of `FieldError.getCodes()` and as `getCode()`. Clients branch on `field` and `code`; `message` is for humans and may be localised. Global (class-level) errors, such as "password and confirmation must match", have no field; give them `"field": null` or a separate `globalErrors` list, and document which.

```java title="Validation mapping inside ApiExceptionHandler"
@Override
protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex, HttpHeaders headers,
        HttpStatusCode status, WebRequest request) {
    List<Map<String, Object>> errors = new ArrayList<>();
    for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
        errors.add(fieldError(fe.getField(), fe.getCode(), fe.getDefaultMessage()));
    }
    for (ObjectError ge : ex.getBindingResult().getGlobalErrors()) {
        errors.add(fieldError(null, ge.getCode(), ge.getDefaultMessage()));
    }
    return ResponseEntity.badRequest()
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(validationProblem(errors));
}

@ExceptionHandler(ConstraintViolationException.class)
ResponseEntity<ProblemDetail> constraintViolation(ConstraintViolationException ex) {
    List<Map<String, Object>> errors = ex.getConstraintViolations().stream()
            .map(v -> fieldError(lastNode(v.getPropertyPath()),
                    v.getConstraintDescriptor().getAnnotation()
                            .annotationType().getSimpleName(),
                    v.getMessage()))
            .toList();
    return ResponseEntity.badRequest().body(validationProblem(errors));
}

private static ProblemDetail validationProblem(List<Map<String, Object>> errors) {
    ProblemDetail pd = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
    pd.setType(URI.create("https://api.acme.com/problems/validation"));
    pd.setTitle("Request validation failed");
    pd.setDetail(errors.size() + (errors.size() == 1 ? " field is" : " fields are")
            + " invalid");
    pd.setProperty("errors", errors);
    return pd;
}

private static Map<String, Object> fieldError(String field, String code, String msg) {
    Map<String, Object> m = new LinkedHashMap<>();   // keeps JSON key order stable
    m.put("field", field);                           // null allowed, unlike Map.of
    m.put("code", code);
    m.put("message", msg);
    return m;
}

private static String lastNode(Path path) {
    String last = null;
    for (Path.Node node : path) last = node.getName();
    return last;
}
```

Note the `LinkedHashMap` in `fieldError`. `Map.of` would throw `NullPointerException` on a null field name — so a class-level error would turn a `400` into a `500` — and it iterates in no particular order, so the JSON key order would shift between runs.

### Rules that keep the contract stable

- **Field names are API names.** Report the JSON property name the client sent. If you rename the Java field but keep `@JsonProperty("email_address")`, the error must still say `email_address`; Spring reports the Java property path, so with a naming strategy (such as snake case) translate it, or keep Java and JSON names aligned.
- **Nested paths are documented.** Errors in collections appear as `items[2].quantity`; tell clients that is the format.
- **Never echo the rejected value blindly.** `FieldError.getRejectedValue()` might be a password or a card number. Leave it out, or include it only for fields known to be safe.
- **Status code is a decision, once.** `400 Bad Request` is the common choice for all input errors; some APIs use `422 Unprocessable Content` for well-formed JSON that breaks rules. Either is defensible; mixing them per endpoint is not.
- **Parse errors map too.** `HttpMessageNotReadableException` should become the same `type` with a single generic error ("Malformed JSON body"), not Jackson's message, which includes Java class names (see the leaks section).

Test the contract like any other API: a `@WebMvcTest` that posts an invalid body and asserts on `$.type`, `$.errors[0].field` and `$.errors[0].code` catches accidental changes. See [[c6-webmvctest]] and [[c6-api-contract-tests]].

## Correlation IDs in Error Responses {#c6-error-correlation}

A **correlation ID** is an identifier attached to one request (or one chain of requests across services) that appears both in the logs and in the response, so that a specific failure seen by a client can be found in the server's logs. It is the reference number on the triage form.

The problem it solves: your advice returns `"An unexpected error occurred"` for a `500`, which is correct for security, and logs the full stack trace. A customer emails support with a screenshot. Without a shared identifier, someone now searches gigabytes of logs by timestamp and path, hoping only one request failed at that second. With a correlation ID in the response body, they paste one string into the log search.

### Where the ID comes from

There are two common sources:

1. **A request ID filter.** A servlet filter reads an incoming `X-Request-Id` header (set by a gateway or load balancer) or generates a UUID, puts it in SLF4J's **MDC** (Mapped Diagnostic Context, a per-thread map that log patterns can print), echoes it in a response header, and clears it in `finally`. This filter is built in [[c6-filters]], and MDC itself is covered in [[c6-mdc-correlation]].
2. **Distributed tracing.** With Spring Boot 3 and Micrometer Tracing (a tracing bridge plus an exporter on the classpath), every request gets a **trace ID** that is propagated to downstream services through the W3C `traceparent` header, and Boot puts `traceId` and `spanId` into the MDC automatically. In Boot 3.2+, the default log pattern prints them when present.

Either way, the advice adds the ID to the Problem Details body:

```java title="Adding the correlation ID"
@ExceptionHandler(Exception.class)
ProblemDetail unexpected(Exception ex) {
    String correlationId = Optional.ofNullable(MDC.get("traceId"))
            .or(() -> Optional.ofNullable(MDC.get("requestId")))
            .orElse("unavailable");
    log.error("Unhandled exception, correlationId={}", correlationId, ex);

    ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    pd.setProperty("correlationId", correlationId);
    return pd;
}
```

```json
{
  "type": "about:blank",
  "title": "Internal Server Error",
  "status": 500,
  "detail": "An unexpected error occurred",
  "instance": "/orders/42",
  "correlationId": "4bf92f3577b34da6a3ce929d0e0e4736"
}
```

### Why the MDC still holds the ID inside the advice

The MDC is thread-local. In the classic thread-per-request servlet model, the filter that put the ID there, the controller that threw, and the advice that handles the exception all run on the same thread, inside the filter's `try` block, so the value is still present. The filter's `finally` removes it only after the response has been produced. Two situations break that assumption: asynchronous processing (`CompletableFuture`, `@Async`, `DeferredResult`), where the work continues on another thread and the MDC must be propagated explicitly (see [[c6-task-context-propagation]]); and the `/error` dispatch, which runs after the original filter invocation has returned unless the filter is also registered for `ERROR` dispatches.

### Practical rules

Put the ID in a response header (`X-Request-Id` or `traceparent`) on **every** response, not only errors, so successful-but-wrong responses can be traced too. Add it to the body of error responses because that is what users copy into tickets. Validate an incoming ID before trusting it — accept only a bounded length and a safe character set — because it is written into your logs and an attacker could inject fake log lines or huge strings. And treat it as an opaque value: it must not encode user IDs or anything else sensitive.

## Preventing Error Information Leaks {#c6-error-information-leaks}

An **error information leak** is any detail in an error response that helps an attacker or exposes data the client should not see: stack traces, exception class names, SQL statements, table and constraint names, file paths, framework versions, internal hostnames, or another user's data. The OWASP Top 10 groups this under security misconfiguration and improper error handling. Leaks matter because errors are the easiest thing for an attacker to trigger: send a malformed body, an unexpected type, a huge number, and read what comes back.

### Where leaks come from in a Spring application

**Echoing `ex.getMessage()` from unexpected exceptions.** Messages of your own domain exceptions are written by you and safe to show. Messages of library exceptions are not. A `DataIntegrityViolationException` message contains the SQL and the constraint name; a Jackson `HttpMessageNotReadableException` names your DTO classes and their packages; a `NullPointerException` message (with Java 14+ helpful NPE messages) describes your local variables. The rule: return `ex.getMessage()` only for exception types you defined for that purpose, and a fixed generic message for everything else.

```java
// Leaks: "could not execute statement [ERROR: duplicate key value violates
// unique constraint "users_email_key" ...] [insert into users ...]"
@ExceptionHandler(DataIntegrityViolationException.class)
ProblemDetail bad(DataIntegrityViolationException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
}

// Safe: translate known causes to a meaning, log the rest
@ExceptionHandler(DataIntegrityViolationException.class)
ProblemDetail good(DataIntegrityViolationException ex) {
    log.warn("Integrity violation", ex);
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "The request conflicts with existing data");
}
```

Better still, check uniqueness in the service (or catch the violation there) and throw a domain exception such as `DuplicateUsernameException` whose message you control.

**Spring Boot's `/error` attributes.** `BasicErrorController` can include the message, the exception class, binding errors and the stack trace. Boot's defaults are safe — these properties default to `never` / `false` — but a developer who turned them on while debugging may commit the change:

```properties
server.error.include-stacktrace=never        # default; "always" leaks the full trace
server.error.include-message=never           # default
server.error.include-binding-errors=never    # default
server.error.include-exception=false         # default; true adds the class name
```

The `on_param` value includes the detail when the request carries a `trace=true` (or `message=true`, `errors=true`) parameter, which any client can add — never use it in production. Spring Boot DevTools switches these on for local development, which is why errors look more detailed on a laptop; DevTools is disabled when the application runs from a packaged jar.

**Verbose framework responses.** Overriding `ResponseEntityExceptionHandler` methods and passing through `ex.getMessage()` reintroduces detail Spring had already hidden. Leave the default `detail` values, which are written to be safe, unless you replace them with your own fixed text.

**Different errors that reveal state.** `404` for "no such user" but `401` for "wrong password" tells an attacker which emails are registered. A login endpoint should give the same response for both. Similarly, returning `403` for a resource that exists but belongs to someone else reveals that it exists; many APIs return `404` instead.

**Headers.** The `Server` header and default error pages reveal the server and sometimes its version. Behind a reverse proxy this is usually stripped; Boot lets you set `server.server-header` to a neutral value.

### A defensive checklist

1. Have a catch-all `@ExceptionHandler(Exception.class)` with a fixed message, so nothing falls through to unpredictable formats.
2. Return `ex.getMessage()` only from your own domain exceptions.
3. Log the full exception with a correlation ID; return only the ID.
4. Keep `server.error.include-*` at their defaults in every deployed profile.
5. Exclude rejected values from validation errors unless known safe.
6. Write a test that triggers an unexpected exception and asserts the body contains no `"trace"`, no `"exception"` field and no package names.

> [!WARNING] Security exceptions do not go through your advice
> With Spring Security, authentication and authorization failures in the filter chain are handled by `ExceptionTranslationFilter`, which calls an `AuthenticationEntryPoint` (401) or `AccessDeniedHandler` (403) before `DispatcherServlet` runs. To give those responses the same Problem Details shape, configure those two components; see [[c9-security-filter-chain]]. An `AccessDeniedException` thrown by method security inside a controller call does reach `DispatcherServlet`, and a catch-all `Exception` handler would turn it into a 500 unless you handle or rethrow it.

## Worked example: one error contract for an orders API

Putting the pieces together, here is a complete advice for a JSON API. It assumes a request ID filter that puts `requestId` into the MDC.

```java title="ApiExceptionHandler.java"
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String BASE = "https://api.acme.com/problems/";

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        log.debug("Not found: {}", ex.getMessage());
        return problem(HttpStatus.NOT_FOUND, "not-found", "Resource not found",
                ex.getMessage());                       // our own message: safe
    }

    @ExceptionHandler(BusinessRuleViolation.class)
    ProblemDetail rule(BusinessRuleViolation ex) {
        ProblemDetail pd = problem(HttpStatus.CONFLICT, "business-rule",
                "Business rule violated", ex.getMessage());
        pd.setProperty("code", ex.code());              // e.g. "ORDER_ALREADY_SHIPPED"
        return pd;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Unhandled exception", ex);           // requestId comes from the MDC
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal",
                "Internal error", "An unexpected error occurred");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Every framework-produced ProblemDetail also gets the correlation ID.
        if (body instanceof ProblemDetail pd) {
            pd.setProperty("correlationId", MDC.get("requestId"));
        }
        return super.handleExceptionInternal(ex, body, headers, status, request);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title,
                                         String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create(BASE + type));
        pd.setTitle(title);
        pd.setProperty("correlationId", MDC.get("requestId"));
        return pd;
    }
}
```

Tracing a few requests through it (bodies abbreviated; this example was not run here, the statuses follow from the mappings above and Spring's defaults):

| Request | What is thrown | Handler | Response |
|---|---|---|---|
| `GET /orders/42`, no such order | `OrderNotFoundException` | `notFound` (depth 1) | `404`, type `.../not-found`, detail `Order 42 not found` |
| `POST /orders/7/cancel`, already shipped | `BusinessRuleViolation` | `rule` | `409`, `code: ORDER_ALREADY_SHIPPED` |
| `DELETE /orders` | `HttpRequestMethodNotSupportedException` | base class | `405` with `Allow` header |
| `POST /orders` with `{"qty": "x"}` | `HttpMessageNotReadableException` | base class | `400`, generic "Failed to read request" |
| `GET /orders/1` hits a bug | `NullPointerException` | `unexpected` | `500`, generic detail, stack trace only in log |

The `405` and `400` rows show why extending `ResponseEntityExceptionHandler` matters: without it, the `Exception` catch-all would match those framework exceptions first (it is resolver number one) and turn client mistakes into `500`s.

## In real systems

Production APIs at most companies converge on the same structure: a single advice per API surface, a small hierarchy of domain exceptions, Problem Details with a documented list of `type` URIs, and a correlation or trace ID in every error. Some details worth knowing:

- **Metrics.** Spring Boot's HTTP server metrics (`http.server.requests`) are tagged with `status`, `outcome` and an `exception` tag. When an `@ExceptionHandler` handles an exception, Spring MVC records it as a request attribute so the observation can still tag the exception class, which lets you alert on a rising rate of a specific failure.
- **API gateways and multiple services.** When an upstream service returns Problem Details, a gateway or BFF (Backend For Frontend) should not forward the raw body if it may contain upstream internals; map it to its own contract and keep the trace ID.
- **Clients.** Spring's `RestClient` and `WebClient` throw `HttpClientErrorException` / `WebClientResponseException`, and since Spring 6 both can decode the body as `ProblemDetail`, making error handling across services symmetric; see [[c6-client-errors]].
- **WebFlux.** Reactive applications use the same `@ControllerAdvice` / `@ExceptionHandler` model, with `ResponseEntityExceptionHandler` in the `org.springframework.web.reactive.result.method.annotation` package and a `WebExceptionHandler` chain instead of servlet error pages.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| Global `@ControllerAdvice` with domain exceptions | One place, consistent, controllers stay clean, easy to test | Exceptions as control flow; harder to see from a controller which errors it can produce |
| `ResponseStatusException` in controllers | Quick, local, no extra classes | HTTP leaks into code; inconsistent bodies; status decided in many places |
| `@ResponseStatus` on exception classes | No handler code | Exception tied to HTTP; goes through `sendError` and `/error`, body controlled by Boot |
| Result types (`Either`, sealed `Result`) returned from services | Errors visible in signatures, no throwing | Not idiomatic in Spring MVC; every controller must convert results; more code |

Exceptions are best for *exceptional* outcomes from the caller's point of view. If a client routinely asks "does this username exist?", a `GET /usernames/{name}` that returns `200`/`404` is cleaner than a create that fails with `409` in the normal flow. Inside a service, `Optional` is often a better return type than throwing for "maybe absent" lookups; convert to an exception at the point where absence becomes an error.

## Common mistakes

**Catch-all handler swallowing framework exceptions.** An `@ExceptionHandler(Exception.class)` without `ResponseEntityExceptionHandler` turns `405`, `415` and malformed-JSON `400`s into `500`s, because it matches first. Extend the base class or map those exceptions explicitly.

**Catching in the controller.** `try { ... } catch (Exception e) { return ResponseEntity.status(500).build(); }` in each controller defeats the advice, hides the stack trace, and usually forgets to log. Let exceptions propagate.

**Two advice classes without order.** A broad advice sorting before a specific one wins every time. Use one advice per API, or set `@Order` explicitly.

**Expecting the advice to see filter exceptions.** An exception thrown in a servlet filter (including Spring Security's) never reaches `@ExceptionHandler`. Handle it in the filter or configure security's entry point and access-denied handler.

**Returning `ex.getMessage()` everywhere.** It is safe only for your own exception types.

**`Map.of` with a null value in an error body.** A class-level validation error has no field name; `Map.of("field", null, ...)` throws a `NullPointerException` inside the handler, and the client gets a `500` for invalid input. Use a record or a `LinkedHashMap`.

**Overriding `configureHandlerExceptionResolvers`.** It replaces the defaults; use `extendHandlerExceptionResolvers`.

## Interview perspective

**"How do you handle exceptions globally in Spring Boot?"** Describe `@RestControllerAdvice` with `@ExceptionHandler` methods, domain exceptions mapped to statuses, `ResponseEntityExceptionHandler` for framework exceptions, `ProblemDetail` bodies, and a catch-all with a generic message. Strong answers mention logging once at the boundary and a correlation ID.

**"What happens internally when a controller throws?"** `DispatcherServlet` catches it and asks the `HandlerExceptionResolver` chain: `ExceptionHandlerExceptionResolver`, then `ResponseStatusExceptionResolver`, then `DefaultHandlerExceptionResolver`. If none handles it, the exception goes to the container, which forwards to `/error`, served by Boot's `BasicErrorController`.

**"Two handlers match; which runs?"** Local controller handlers before advice; among advice beans, the first in `@Order` with any match; within one class, the closest type in the hierarchy; a direct match before a cause match.

**Follow-ups:** "Why doesn't my advice catch a 401 from Spring Security?" (filter chain, `ExceptionTranslationFilter`). "What is RFC 9457 and how does it differ from 7807?" (same model, 9457 obsoletes 7807 with clarifications, a problem type registry and multiple-problem guidance). "How do you avoid leaking internals?" (generic 500 detail, `server.error.include-*` defaults, never echo library exception messages).

## Practice

1. Create a Spring Boot 3 project with one `OrderController`. Throw `OrderNotFoundException` from a service and return a `404` Problem Details body from a `@RestControllerAdvice`. Check the `Content-Type` with `curl -i`.
2. Add `@ExceptionHandler(Exception.class)` without extending `ResponseEntityExceptionHandler`, then send `DELETE` to a `GET`-only endpoint. Observe the `500`; extend the base class and observe `405`.
3. Implement the validation contract above and write a `@WebMvcTest` asserting `$.errors[0].field` and `$.errors[0].code` for an invalid email.
4. Add a request ID filter, include `correlationId` in error bodies, and confirm the same ID appears in the log line for a forced `500`.
5. Temporarily set `server.error.include-stacktrace=always`, trigger an exception in a filter, and read the `/error` response. Reset the property and write a test that fails if a stack trace appears.

```quiz
Q: Your advice returns `ex.getMessage()` for `DataIntegrityViolationException`. Why is that a problem?
- [ ] The message is always empty, so clients get no detail
- [x] The message can contain SQL, table and constraint names from the database driver
- [ ] It causes Spring to return 500 instead of 409
> Library exception messages are written for developers reading logs, not for clients. Data access exceptions typically embed the failing statement and constraint names, which reveal your schema. Log the exception and return a fixed, meaningful message instead.
```

## Quick revision {#quick-revision}

- Controllers and services throw meaningful (usually unchecked) domain exceptions; a `@RestControllerAdvice` maps them to HTTP.
- `@ExceptionHandler` method: receives the exception, returns `ResponseEntity`, `ProblemDetail`, or a body; local controller handlers beat advice.
- Matching: closest type by hierarchy depth within one class; cause chain tried if the exception itself does not match; across advice beans, first bean by `@Order` with any match wins.
- `@RestControllerAdvice` = `@ControllerAdvice` + `@ResponseBody`; scope with `basePackages`, `assignableTypes`, `annotations`.
- Resolver chain: `ExceptionHandlerExceptionResolver` → `ResponseStatusExceptionResolver` → `DefaultHandlerExceptionResolver`; unresolved → container error dispatch → `/error` → `BasicErrorController`.
- Extend `ResponseEntityExceptionHandler` so 405/415/400 framework errors keep correct statuses; override its `handleXxx` methods, do not redeclare their handlers.
- `ProblemDetail` (Spring 6+) models RFC 9457 (obsoletes 7807): `type`, `title`, `status`, `detail`, `instance` + extension properties; `application/problem+json`.
- Validation contract: one `type`, `errors[]` of `{field, code, message}`, JSON field names, no rejected values, cover body, parameter and service validation.
- Correlation ID: from a request ID filter or Micrometer trace ID in MDC; log with the exception, return in header and body.
- Leaks: never echo library exception messages; keep `server.error.include-*` defaults; security exceptions are handled in the filter chain, not by the advice.

## Key takeaways {#key-takeaways}

- Global exception handling separates *what went wrong* (a domain exception) from *how to tell the client* (one advice), giving consistent, testable error responses.
- `DispatcherServlet` resolves exceptions through an ordered `HandlerExceptionResolver` chain, and `@ExceptionHandler` methods are simply the first resolver; anything unresolved ends up at Boot's `/error`.
- Problem Details (RFC 9457) via `ProblemDetail` is the standard error body; clients branch on `type`, humans read `detail`.
- Validation errors are a public contract: stable field names and codes, documented shape, tested like any endpoint.
- Every error response should carry an ID that finds the matching log entry, and none should carry stack traces, SQL or internal names.
