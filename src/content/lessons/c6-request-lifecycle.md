---
summary: Every HTTP request to a Spring MVC application travels the same path - servlet container, filter chain, DispatcherServlet, handler mapping, interceptors, argument resolution, your controller method, return value handling and message conversion. You will learn each stage, what can go wrong there, and how to tell from a symptom (404, 405, 406, 415, an empty body) which stage produced it.
difficulty: intermediate
minutes: 70
objectives:
  - Trace a request from the servlet container through filters, DispatcherServlet and interceptors to a controller method and back
  - Explain the separate jobs of HandlerMapping, HandlerAdapter, argument resolvers, return value handlers and message converters
  - Predict which stage produces a 404, 405, 406 or 415 response and debug each one
  - Choose between Callable, DeferredResult, ResponseBodyEmitter, SseEmitter and StreamingResponseBody for async or streaming responses
  - Compare Spring MVC with WebFlux and decide which fits a service
---

## Introduction

You write a method like this and, somehow, a JSON document comes back when a client calls `GET /api/users/42`:

```java title="UserController.java"
@RestController
@RequestMapping("/api/users")
class UserController {
    private final UserService users;

    UserController(UserService users) { this.users = users; }

    @GetMapping("/{id}")
    UserResponse get(@PathVariable long id) {
        return users.findById(id);
    }
}
```

Between the bytes arriving on a socket and the call to `get(42)`, a dozen components do work: a web server parses the HTTP message, filters inspect it, a central servlet looks up which method should handle it, something converts the text `"42"` to a `long`, something else turns the returned record into JSON and picks the `Content-Type`. None of that is visible in the controller, which is the point - but it means that when something goes wrong ("why is my body empty?", "why 415?", "why does my security check run after the 404?") you need a map of the journey.

That journey is the **request/response lifecycle** of Spring MVC. This lesson walks it stage by stage. It is the backbone for everything else in the web part of the curriculum: [[c6-rest-controllers]] builds on the mapping and binding stages, [[c6-filters]] and [[c6-interceptors]] plug into the edges of the flow, and [[c6-exception-handling]] lives in the error branch.

Versions: the lesson describes **Spring Boot 3.x** (Spring Framework 6.x, Jakarta Servlet 6.0, Tomcat 10.1). The structure is unchanged in Spring Boot 4 / Framework 7; where class names differ (mainly Jackson 3 converters) it is called out.

## Before you start

- **HTTP messages** - request line, headers, body, status codes. See [[c4-http]] and [[c4-http-message]].
- **Spring beans and the container** - the components below are beans that Spring creates and wires. See [[c5-ioc]] and [[c5-beans]].
- **How Boot starts a web server** - covered in [[c6-embedded-server]]; here we start once the server is accepting connections.
- **Threads** - a basic idea of what a thread pool is helps with the async section. See [[c3-thread-pools]].

## The intuition

Think of a large office building with one reception desk. Every visitor (request) first passes building security at the door (filters). Then they reach the receptionist (`DispatcherServlet`). The receptionist does not do anyone's job; they look up which department handles this visitor's request (handler mapping), find someone who knows how to talk to that department (handler adapter), prepare the paperwork the department needs (argument resolution), send the visitor in, and when the department hands back an answer, put it in the envelope the visitor asked for - English or French, paper or email (return value handling and content negotiation).

The analogy holds in one important way: the receptionist is a single, central point that every request passes through. That pattern is called a **front controller**. It breaks down in another: a receptionist handles visitors one at a time, while `DispatcherServlet` is one object used by hundreds of threads at once. It holds no per-request state; everything request-specific lives in the request object and local variables.

## The whole journey at a glance

```mermaid title="One synchronous request through Spring MVC"
sequenceDiagram
  participant C as Client
  participant T as Tomcat
  participant F as Filter chain
  participant D as DispatcherServlet
  participant I as Interceptors
  participant A as HandlerAdapter
  participant Ctrl as Controller
  C->>T: HTTP request bytes
  T->>F: HttpServletRequest, HttpServletResponse
  F->>D: chain.doFilter()
  D->>D: HandlerMapping picks handler
  D->>I: preHandle()
  I->>A: handle()
  A->>Ctrl: resolved arguments
  Ctrl-->>A: return value
  A-->>D: body written by message converter
  D->>I: postHandle(), afterCompletion()
  D-->>F: return
  F-->>T: return
  T-->>C: HTTP response
```

In words, for one ordinary JSON request:

1. **Tomcat** accepts the connection, parses the HTTP message and builds `HttpServletRequest` and `HttpServletResponse` objects. A worker thread from Tomcat's pool runs the rest.
2. The **filter chain** runs - character encoding, Spring Security, request-id or logging filters. Each filter calls `chain.doFilter()` to pass the request on, or writes a response and stops.
3. **`DispatcherServlet`** receives the request. It asks its **HandlerMappings** which handler matches (`GET /api/users/{id}` → `UserController.get`).
4. Registered **interceptors** run `preHandle`.
5. A **HandlerAdapter** invokes the method. Before the call, **argument resolvers** build each parameter; after it, a **return value handler** deals with the result, usually by asking an **HttpMessageConverter** to write JSON.
6. Interceptors run `postHandle` and `afterCompletion`; if the method threw, **HandlerExceptionResolvers** (including your `@ControllerAdvice`) turn the exception into a response first.
7. The call stack unwinds back through the filters, and Tomcat sends the response.

The order matters most when you are debugging: Spring Security is a filter, so it runs **before** Spring MVC even knows whether a handler exists. That is why an unauthenticated request to a path that does not exist can get 401 rather than 404.

## Servlet API & Container Bridge {#c6-servlet-foundations}

The **Servlet API** (today Jakarta Servlet, package `jakarta.servlet`) is the Java standard that sits between a web server and application code. A **servlet container** - Tomcat, Jetty or Undertow - handles networking and HTTP parsing; application code implements the interfaces the specification defines. Spring MVC is built entirely on top of that contract, so knowing what the container does tells you what Spring does not have to.

### What the container owns

The container owns sockets, threads and HTTP parsing. When bytes arrive, it reads the request line and headers, creates an `HttpServletRequest` that exposes them (`getMethod()`, `getRequestURI()`, `getHeader("Accept")`, `getParameter("page")`, `getInputStream()`), and creates an `HttpServletResponse` that collects the status, headers and body the application produces. It then picks a thread from its pool - Tomcat's default maximum is 200, set in Boot with `server.tomcat.threads.max` - and runs the application's code on it. In the classic model that thread stays with the request until the response is complete; this is the **thread-per-request** model discussed in [[c6-thread-per-request]].

### Servlets and filters

A **servlet** is an object with a `service(request, response)` method, usually extending `HttpServlet`, which splits it into `doGet`, `doPost` and so on. The container maps URL patterns to servlets: a request for `/api/*` might go to one servlet and `/static/*` to another. A **filter** wraps servlets. Its single method receives the request, the response and a `FilterChain`:

```java title="TimingFilter.java"
import jakarta.servlet.*;
import java.io.IOException;

public class TimingFilter implements Filter {
    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        long start = System.nanoTime();
        try {
            chain.doFilter(req, res); // everything downstream runs inside this call
        } finally {
            long micros = (System.nanoTime() - start) / 1_000;
            req.getServletContext().log("took " + micros + " µs");
        }
    }
}
```

Because the downstream work happens *inside* `chain.doFilter`, a filter sees the request before the servlet and the response after it. Not calling `chain.doFilter` at all short-circuits the request - which is exactly how a security filter rejects an unauthenticated call. This nesting is why filters are the right place for cross-cutting concerns that must apply to every request, including ones that never reach Spring MVC (static files, error pages, requests to unmapped paths). Filters are covered in depth in [[c6-filters]].

### How Spring plugs in

In a traditional deployment you declared servlets and filters in `web.xml`. Spring Boot registers them programmatically on the embedded container at startup: `DispatcherServletAutoConfiguration` creates a `DispatcherServlet` bean and a `DispatcherServletRegistrationBean` that maps it to `/` (change it with `spring.mvc.servlet.path`). Any `Filter` bean in the context is registered too, ordered by `@Order` or a `FilterRegistrationBean`. The servlet is mapped to `/` - the container's "default servlet" mapping - so it receives every request that no more specific servlet claims, which in a Boot application means all of them.

### Facts that cause real bugs

The request body is an `InputStream` and **can be read only once**. If a logging filter calls `request.getInputStream().readAllBytes()` to log the payload, the controller's `@RequestBody` later finds an empty stream and fails with "Required request body is missing". The fix is to wrap the request in Spring's `ContentCachingRequestWrapper` (which caches what downstream code reads) or a custom wrapper that buffers the body; see [[c6-request-wrappers]].

Similarly, once the response is **committed** - the status line and headers have been flushed to the client, which happens when the buffer fills or someone calls `flushBuffer()` - you cannot change the status or add headers. An exception thrown after a large body has started streaming cannot be turned into a clean 500 error response.

The container also has an **error dispatch**: when a servlet sets an error status with `response.sendError(404)` or an exception escapes everything, the container forwards the request internally to an error page. Boot registers `/error`, served by `BasicErrorController`, which produces the familiar JSON error body. That forward is a second pass through the servlet (with dispatcher type `ERROR`), which is why you sometimes see a filter run twice for one failed request - and why `OncePerRequestFilter` exists.

## DispatcherServlet Front Controller {#c6-dispatcherservlet}

`DispatcherServlet` is the single servlet at the centre of Spring MVC. It receives every request, works out which piece of application code should handle it, delegates the work, and turns the result or the error into a response. It is an implementation of the **front controller** pattern: one entry point that routes to many handlers, instead of one servlet per URL.

### Why a front controller

Without it, each endpoint would be its own servlet, each repeating the same chores: parse parameters, convert types, validate, choose a response format, handle errors. A front controller does those once, in one place, using pluggable strategies. Your controllers shrink to the part that is actually yours - calling a service and returning a result - and cross-cutting behaviour (a new message format, a global exception handler) is added by registering one more strategy rather than editing every endpoint.

### The strategies it coordinates

`DispatcherServlet` itself contains little logic. On startup it looks up beans of a few strategy types in its `WebApplicationContext`, and on each request it walks through them:

| Strategy | Job | Main Boot default |
|---|---|---|
| `HandlerMapping` | Find the handler for this request | `RequestMappingHandlerMapping` (for `@RequestMapping`) |
| `HandlerAdapter` | Invoke that handler, whatever its type | `RequestMappingHandlerAdapter` |
| `HandlerExceptionResolver` | Turn exceptions into responses | `ExceptionHandlerExceptionResolver` (for `@ExceptionHandler`) |
| `ViewResolver` | Turn a view name into a template | Thymeleaf's resolver, if Thymeleaf is on the classpath |
| `LocaleResolver`, `MultipartResolver` | Locale per request; parse multipart bodies | `AcceptHeaderLocaleResolver`, `StandardServletMultipartResolver` |

### Inside `doDispatch`

The heart of the class is a method called `doDispatch`. Simplified, its structure is:

```java title="DispatcherServlet.doDispatch (simplified sketch)"
HandlerExecutionChain chain = null;
Exception failure = null;
try {
    request = checkMultipart(request);          // wrap multipart requests
    chain = getHandler(request);                // ask each HandlerMapping
    if (chain == null) { noHandlerFound(request, response); return; }
    HandlerAdapter adapter = getHandlerAdapter(chain.getHandler());
    if (!chain.applyPreHandle(request, response)) return; // an interceptor said stop
    ModelAndView mv = adapter.handle(request, response, chain.getHandler());
    chain.applyPostHandle(request, response, mv);
} catch (Exception ex) {
    failure = ex;
}
processDispatchResult(request, response, chain, mv, failure); // resolve errors, render view
// afterCompletion runs for every interceptor whose preHandle returned true
```

Three details from this sketch are worth remembering because they explain common surprises.

First, **interceptors live inside the dispatcher**. A `HandlerExecutionChain` is the chosen handler plus the interceptors that apply to it. That is the key difference from filters: an interceptor knows *which controller method* was chosen (it receives the handler object), but it only runs for requests Spring MVC dispatches. The trade-off is explored in [[c6-filter-vs-interceptor]].

Second, **`postHandle` is skipped when the handler throws**, but `afterCompletion` still runs, receiving the exception. If a timing interceptor records its metric in `postHandle`, failed requests vanish from its metrics.

Third, **exceptions are resolved before the response leaves the dispatcher**. `processDispatchResult` hands any exception to the `HandlerExceptionResolver` chain: `ExceptionHandlerExceptionResolver` looks for a matching `@ExceptionHandler` (in the controller or a `@ControllerAdvice`), `ResponseStatusExceptionResolver` handles `@ResponseStatus` and `ResponseStatusException`, and `DefaultHandlerExceptionResolver` maps Spring's own exceptions to statuses (missing parameter → 400, unsupported media type → 415, and so on). Only if none of them handles it does the exception escape to the container, which triggers the `/error` dispatch. Details are in [[c6-exception-handling]].

### No handler found

If no mapping matches, `DispatcherServlet` signals "not found". Since Spring Framework 6.1 (Boot 3.2), `throwExceptionIfNoHandlerFound` defaults to `true`, and because Boot also registers a static-resource mapping for `/**`, a request to an unknown path usually ends up as a `NoResourceFoundException` from the resource handler. Either way, the exception goes through the resolver chain - so your `@ControllerAdvice` can customise the 404 body - and becomes a 404.

### One per application

A Boot application has one `DispatcherServlet` serving all controllers. Some people imagine one servlet per controller; that is the model the front controller replaced. You *can* register extra `DispatcherServlet`s with their own child contexts (for example to isolate a legacy API under `/v1/*`), but it is rare, and Boot's auto-configuration backs off for the second one.

## HandlerMapping & HandlerAdapter {#c6-handler-mapping-adapter}

These are the two questions `DispatcherServlet` asks for every request. A **HandlerMapping** answers "which handler should process this request?" A **HandlerAdapter** answers "how do I call that handler?" They are separate because Spring supports several kinds of handler, and the routing decision has nothing to do with the calling convention.

### HandlerMapping: from request to handler

`DispatcherServlet` asks each `HandlerMapping` bean in order, and the first non-null answer wins. A Boot application typically has several:

- **`RequestMappingHandlerMapping`** - handles your `@RequestMapping`, `@GetMapping` and similar methods. It is first in practice for controller traffic.
- **`RouterFunctionMapping`** - handles functional endpoints defined with `RouterFunction`.
- **`BeanNameUrlHandlerMapping`** - maps bean names starting with `/` to handlers (legacy).
- **`SimpleUrlHandlerMapping`** for static resources and view controllers, consulted last, which is why a controller mapping takes priority over a static file with the same path.

`RequestMappingHandlerMapping` does its expensive work **at startup**. It scans every bean annotated `@Controller`, reads each mapping annotation, and builds a `RequestMappingInfo` - a bundle of conditions: path patterns, HTTP methods, required parameters and headers, `consumes` media types and `produces` media types. That registry is what powers the startup log line listing mappings at `TRACE` level, and it is why two methods with an identical mapping fail the application at startup ("Ambiguous mapping") rather than at request time.

At request time, the mapping finds all `RequestMappingInfo`s whose conditions match. If several match, it picks the **most specific** one: `/users/me` beats `/users/{id}`, which beats `/users/**`. Patterns are parsed by `PathPatternParser`, the default since Spring Framework 6.0 for MVC; it matches against pre-parsed segments rather than running string regexes, which is faster.

The conditions also explain three status codes that never reach your controller:

| Situation | Exception | Status |
|---|---|---|
| Path matches, but no method allows `DELETE` | `HttpRequestMethodNotSupportedException` | 405, with an `Allow` header |
| Path and method match, but `Content-Type` is not in any `consumes` | `HttpMediaTypeNotSupportedException` | 415 |
| Matches, but nothing the handler `produces` satisfies `Accept` | `HttpMediaTypeNotAcceptableException` | 406 |

So a 405 is a routing result: Spring found the URL but not the method. That is diagnostic information - check the HTTP verb before you check the path.

The mapping returns a `HandlerExecutionChain`. For annotated controllers, the handler inside it is a **`HandlerMethod`**: a reference to the bean plus the `java.lang.reflect.Method` to call, along with metadata about its parameters.

### HandlerAdapter: from handler to invocation

Handlers come in several shapes. A `HandlerMethod` needs arguments built from the request. An `HttpRequestHandler` has a single `handleRequest(request, response)` method. A functional endpoint is a `HandlerFunction`. Rather than teaching `DispatcherServlet` about each one, Spring puts each calling convention behind a `HandlerAdapter` with two methods: `supports(handler)` and `handle(request, response, handler)`. The dispatcher picks the first adapter that supports the handler and calls it. This is the classic **adapter pattern**, and it is what lets you add a new handler type without touching the dispatcher.

For `@RequestMapping` methods the adapter is **`RequestMappingHandlerAdapter`**, and it is where most of the interesting work happens. For each invocation it:

1. Asks its **argument resolvers** to produce a value for each method parameter ([[c6-argument-resolvers]]).
2. Runs data binding and validation where requested (`@Valid`).
3. Invokes the method by reflection.
4. Passes the return value to its **return value handlers** ([[c6-return-value-handlers]]).

### Seeing the whole idea in plain Java

The following program is not Spring, but it implements the same division of labour in about a hundred lines: a mapping registry built once by scanning annotations, argument resolution with type conversion, reflective invocation, and a "converter" that writes the result. Running it makes each role concrete.

```java title="MiniDispatcher.java"
import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

public class MiniDispatcher {
    @Retention(RetentionPolicy.RUNTIME) @interface Get { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @interface PathVar { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @interface Query { String value(); }

    record User(long id, String name) {}

    static class UserController {
        @Get("/users/{id}")
        public User get(@PathVar("id") long id) { return new User(id, "user" + id); }

        @Get("/greet")
        public String greet(@Query("name") String name) { return "hello " + name; }
    }

    record Request(String method, String path, Map<String, String> query) {}
    record Handler(Object bean, Method method, String pattern) {}

    // "HandlerMapping": built once at startup by scanning annotations
    static final List<Handler> mappings = new ArrayList<>();

    static void register(Object bean) {
        for (Method m : bean.getClass().getDeclaredMethods()) {
            Get g = m.getAnnotation(Get.class);
            if (g != null) mappings.add(new Handler(bean, m, g.value()));
        }
        mappings.sort(Comparator.comparing(Handler::pattern)); // stable order for the demo
    }

    static Map<String, String> match(String pattern, String path) {
        String[] p = pattern.split("/"), s = path.split("/");
        if (p.length != s.length) return null;
        Map<String, String> vars = new HashMap<>();
        for (int i = 0; i < p.length; i++) {
            if (p[i].startsWith("{")) vars.put(p[i].substring(1, p[i].length() - 1), s[i]);
            else if (!p[i].equals(s[i])) return null;
        }
        return vars;
    }

    // "Argument resolvers": one strategy per annotation, plus type conversion
    static Object resolve(Parameter param, Map<String, String> vars, Request req) {
        String raw;
        if (param.isAnnotationPresent(PathVar.class)) raw = vars.get(param.getAnnotation(PathVar.class).value());
        else if (param.isAnnotationPresent(Query.class)) raw = req.query().get(param.getAnnotation(Query.class).value());
        else throw new IllegalStateException("no resolver for " + param);
        if (raw == null) throw new IllegalArgumentException("missing value for " + param.getName());
        return param.getType() == long.class ? Long.parseLong(raw) : raw;
    }

    // "Return value handler" + "message converter"
    static String write(Object value) {
        if (value instanceof String s) return "200 text/plain " + s;
        if (value instanceof User u) return "200 application/json {\"id\":" + u.id() + ",\"name\":\"" + u.name() + "\"}";
        throw new IllegalStateException("no converter for " + value.getClass());
    }

    static String dispatch(Request req) {
        for (Handler h : mappings) {
            Map<String, String> vars = match(h.pattern(), req.path());
            if (vars == null || !req.method().equals("GET")) continue;
            try {
                Object[] args = Arrays.stream(h.method().getParameters())
                        .map(p -> resolve(p, vars, req)).toArray();
                return write(h.method().invoke(h.bean(), args)); // "HandlerAdapter"
            } catch (IllegalArgumentException e) {
                return "400 " + e.getMessage();
            } catch (ReflectiveOperationException e) {
                return "500 " + e.getCause();
            }
        }
        return "404 no handler for " + req.path();
    }

    public static void main(String[] args) {
        register(new UserController());
        System.out.println(dispatch(new Request("GET", "/users/42", Map.of())));
        System.out.println(dispatch(new Request("GET", "/greet", Map.of("name", "Ada"))));
        System.out.println(dispatch(new Request("GET", "/users/abc", Map.of())));
        System.out.println(dispatch(new Request("GET", "/orders/1", Map.of())));
    }
}
```

```output
200 application/json {"id":42,"name":"user42"}
200 text/plain hello Ada
400 For input string: "abc"
404 no handler for /orders/1
```

Read the four lines against the real framework. The first request matched `/users/{id}`, the path variable `"42"` was converted to `long`, and a record came back as JSON. The second shows a `String` return written as plain text - in real Spring, too, a `String` from a `@RestController` goes through `StringHttpMessageConverter`, not Jackson. The third failed during argument resolution, *before* the controller ran - just as Spring answers `/users/abc` with 400 (`MethodArgumentTypeMismatchException`) without calling your method. The fourth found no mapping at all: 404. What the toy leaves out - specificity ranking, method and media-type conditions, interceptors, exception resolvers - is precisely what the rest of this lesson describes.

## HandlerMethodArgumentResolver {#c6-argument-resolvers}

A **`HandlerMethodArgumentResolver`** is a strategy that produces the value for one parameter of a controller method from the current request. Every parameter you declare - `@PathVariable long id`, `@RequestBody CreateUserRequest body`, `Principal user`, `Pageable page` - is filled in by some resolver. This is how Spring lets a controller method have almost any signature.

### The interface

```java title="HandlerMethodArgumentResolver.java (Spring's interface)"
public interface HandlerMethodArgumentResolver {
    boolean supportsParameter(MethodParameter parameter);

    Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                           NativeWebRequest webRequest, WebDataBinderFactory binderFactory)
            throws Exception;
}
```

`RequestMappingHandlerAdapter` holds an ordered list of resolvers. For each parameter it asks them in turn whether they `supportsParameter`; the first that says yes is used, and the answer is cached per parameter so the search happens once, not on every request. `MethodParameter` exposes the parameter's type, generic type, annotations and name.

### The built-in resolvers you use daily

| Parameter | Resolver | Reads from |
|---|---|---|
| `@PathVariable` | `PathVariableMethodArgumentResolver` | URI template variables found during mapping |
| `@RequestParam` | `RequestParamMethodArgumentResolver` | Query string and form fields; multipart files |
| `@RequestHeader`, `@CookieValue` | `RequestHeaderMethodArgumentResolver`, `ServletCookieValueMethodArgumentResolver` | Headers, cookies |
| `@RequestBody` | `RequestResponseBodyMethodProcessor` | The body, via an `HttpMessageConverter` |
| `HttpEntity<T>` / `RequestEntity<T>` | `HttpEntityMethodProcessor` | Headers and body together |
| `@ModelAttribute` or an unannotated object | `ServletModelAttributeMethodProcessor` | Request parameters bound onto an object's properties |
| `HttpServletRequest`, `Principal`, `Locale` | `ServletRequestMethodArgumentResolver` | The servlet request itself |

Two behaviours in this table are worth spelling out. Resolvers that read **strings** (path variables, parameters, headers) then **convert** them to the declared type through a `WebDataBinder` and Spring's `ConversionService` - which is how `"42"` becomes a `long` or `"2025-03-01"` a `LocalDate` (with `@DateTimeFormat`). A failed conversion produces `MethodArgumentTypeMismatchException` and a 400; see [[c6-type-conversion]]. The body resolver instead uses a **message converter**, so JSON parsing errors appear as `HttpMessageNotReadableException`, also 400.

The second is the fallback for parameters with no annotation. A simple type (`String`, `int`, an enum) is treated as `@RequestParam` with `required = false`; anything else is treated as `@ModelAttribute`. This is why forgetting `@RequestBody` on a JSON payload does not fail loudly: Spring binds an empty object from query parameters, and your method receives a DTO full of nulls.

### Parameter names

`@PathVariable long id` has no explicit name, so Spring needs the parameter's name from the compiled class. That requires the `-parameters` compiler flag. Spring Boot's Maven and Gradle plugins set it for you. Spring Framework 6.1 removed the old fallback that read debug information, so a project compiled without `-parameters` (for example a custom build, or running from an IDE configured differently) fails with an error saying the name for the argument "is not specified, and parameter name information not available via reflection". Either restore the flag or name the value: `@PathVariable("id")`.

### Writing your own

A custom resolver is the clean way to inject something request-derived into many controllers - the current tenant, the authenticated user's domain object, a parsed client version - without every method repeating the lookup:

```java title="CurrentTenantResolver.java"
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@interface CurrentTenant {}

record Tenant(String id) {}

class CurrentTenantResolver implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter p) {
        return p.hasParameterAnnotation(CurrentTenant.class)
                && p.getParameterType() == Tenant.class;
    }

    @Override
    public Object resolveArgument(MethodParameter p, ModelAndViewContainer mav,
                                  NativeWebRequest req, WebDataBinderFactory binders) {
        String id = req.getHeader("X-Tenant-Id");
        if (id == null || id.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "X-Tenant-Id required");
        }
        return new Tenant(id);
    }
}

@Configuration
class WebConfig implements WebMvcConfigurer {
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentTenantResolver());
    }
}
```

A controller can now declare `@CurrentTenant Tenant tenant` and receive it. Note the ordering rule: resolvers added through `addArgumentResolvers` are consulted **after** the built-in ones. You can add support for new parameter kinds, but you cannot override how Spring resolves `@RequestBody` or `@PathVariable` this way. Use a dedicated annotation, as above, so no built-in resolver claims the parameter first. Spring Data's `Pageable` support (`PageableHandlerMethodArgumentResolver`) is a well-known resolver of exactly this kind.

## Return Value Handlers {#c6-return-value-handlers}

After the controller method returns, something must decide what that value *means*. A `String` might be a view name or a response body. A `ResponseEntity` carries a status and headers. A `Callable` means "the real answer comes later". A **`HandlerMethodReturnValueHandler`** is the strategy that interprets one kind of return value and turns it into a response (or a view to render). It is the mirror image of argument resolution.

```java title="HandlerMethodReturnValueHandler.java (Spring's interface)"
public interface HandlerMethodReturnValueHandler {
    boolean supportsReturnType(MethodParameter returnType);

    void handleReturnValue(Object returnValue, MethodParameter returnType,
                           ModelAndViewContainer mavContainer, NativeWebRequest webRequest)
            throws Exception;
}
```

`RequestMappingHandlerAdapter` keeps an ordered list and uses the first handler that supports the return type. Some handlers check the declared return type; others, like the `@ResponseBody` one, check annotations on the method or class.

### The important built-ins

| Return value | Handler | Effect |
|---|---|---|
| `ResponseEntity<T>`, `HttpEntity<T>` | `HttpEntityMethodProcessor` | Sets status and headers, writes body via a converter |
| Anything, method or class has `@ResponseBody` | `RequestResponseBodyMethodProcessor` | Writes the value via a converter, status 200 (or `@ResponseStatus`) |
| `ProblemDetail`, `ErrorResponse` | Handled as an `HttpEntity` | RFC 9457 problem JSON |
| `String` (no `@ResponseBody`) | `ViewNameMethodReturnValueHandler` | Treats it as a view name to render |
| `ModelAndView`, `View` | `ModelAndViewMethodReturnValueHandler` and friends | Renders a template |
| `Callable`, `DeferredResult`, `CompletableFuture` | Async handlers | Starts async processing ([[c6-mvc-async]]) |
| `ResponseBodyEmitter`, `SseEmitter`, `StreamingResponseBody` | Streaming handlers | Writes the body incrementally |
| `void` | (several) | Assumes the method wrote the response or uses the default view name |

`@RestController` is `@Controller` plus `@ResponseBody` at class level, so every method's return value is claimed by `RequestResponseBodyMethodProcessor` (or `HttpEntityMethodProcessor` for `ResponseEntity`). In a plain `@Controller`, the same `String` would be claimed by `ViewNameMethodReturnValueHandler` and Spring would look for a template with that name. That one-annotation difference is the classic bug described in [[c6-controller-vs-restcontroller]].

### What "handled" means

A body-writing handler finishes the response: it negotiates the media type ([[c6-content-negotiation]]), picks a converter ([[c6-message-converters]]), writes, and marks the request as handled so that no view rendering follows. A view-related handler instead stores the view name and model in the `ModelAndViewContainer`; `DispatcherServlet` renders it later, after `postHandle`. This is also why `postHandle` cannot modify a `@ResponseBody` response: by the time it runs, the body has already been written and usually committed. Code that must alter bodies or headers centrally uses a `ResponseBodyAdvice` (called just before the converter writes) or a filter.

### Custom handlers

You can add one through `WebMvcConfigurer.addReturnValueHandlers`. As with argument resolvers, custom handlers run **after** the built-ins, so a custom handler for a type annotated `@ResponseBody` will never see it - the built-in body processor claims it first. For wrapping all JSON responses in an envelope, `ResponseBodyAdvice` is the practical tool, and for most needs, returning `ResponseEntity` is clearer than either.

## HttpMessageConverters {#c6-message-converters}

An **`HttpMessageConverter`** translates between an HTTP body and a Java object, in either direction. Reading turns the bytes of a `@RequestBody` into an object; writing turns a returned object into bytes and sets the `Content-Type`. Each converter declares which Java types and which media types it supports, and Spring picks one that fits both.

```java title="HttpMessageConverter.java (Spring's interface, abridged)"
public interface HttpMessageConverter<T> {
    boolean canRead(Class<?> clazz, MediaType mediaType);
    boolean canWrite(Class<?> clazz, MediaType mediaType);
    List<MediaType> getSupportedMediaTypes();
    T read(Class<? extends T> clazz, HttpInputMessage input) throws IOException;
    void write(T t, MediaType contentType, HttpOutputMessage output) throws IOException;
}
```

### The default list

Spring MVC registers converters in a fixed order, adding some only if their library is on the classpath. In a Boot 3 web application the list includes, in order:

1. `ByteArrayHttpMessageConverter` - `byte[]`, any media type.
2. `StringHttpMessageConverter` - `String`, `text/plain` and any other type.
3. `ResourceHttpMessageConverter` and `ResourceRegionHttpMessageConverter` - files and byte ranges.
4. `AllEncompassingFormHttpMessageConverter` - form data and multipart.
5. `MappingJackson2HttpMessageConverter` - any object, `application/json` and `application/*+json`, if Jackson is present (always, with `spring-boot-starter-web`).
6. `MappingJackson2XmlHttpMessageConverter` - only if `jackson-dataformat-xml` is present.

In Spring Framework 7 / Boot 4, the Jackson 3 converter is `JacksonJsonHttpMessageConverter`; the Jackson 2 classes are deprecated. See [[c6-jackson3-migration]].

### Reading: the request side

For a `@RequestBody UserRequest body`, `RequestResponseBodyMethodProcessor` takes the request's `Content-Type`, walks the list, and uses the first converter where `canRead(UserRequest.class, contentType)` is true. For `application/json` that is Jackson, which deserialises using the application's `ObjectMapper`. If **no** converter can read that content type - the client sent `text/plain`, or forgot the header - the result is `HttpMediaTypeNotSupportedException`, a 415. If the converter is found but the JSON is malformed or a field has the wrong type, Jackson throws and Spring raises `HttpMessageNotReadableException`, a 400.

### Writing: the response side

Writing is a two-step decision. Content negotiation first produces the **media type** to write, from the client's `Accept` header and the types the converters can produce for this return type. Then the first converter that `canWrite(returnType, thatMediaType)` writes the body and sets `Content-Type`. This ordering explains a surprising result: a method that returns `String` from a `@RestController` with `Accept: */*` is written by `StringHttpMessageConverter` (it comes before Jackson), so the response is the raw text `hello` as `text/plain`, not the JSON string `"hello"`. If you want a JSON string, return an object or declare `produces = "application/json"`.

### Customising

In Boot, the `ObjectMapper` that Jackson converters use is the auto-configured one, so most customisation happens through `spring.jackson.*` properties or a `Jackson2ObjectMapperBuilderCustomizer` - covered in [[c6-objectmapper-customization]] and [[c6-jackson-binding]]. To add a converter (for CSV or Protocol Buffers, say), declare it as a bean; Boot's `HttpMessageConverters` auto-configuration adds converter beans to the list. Overriding `configureMessageConverters` in a `WebMvcConfigurer` *replaces* the defaults entirely, which often removes support you were relying on; `extendMessageConverters` modifies the list after defaults are registered and is usually what you want.

## Content Negotiation {#c6-content-negotiation}

**Content negotiation** is how the server chooses the format of a response when it could produce more than one. The client states what it accepts, usually with the `Accept` header; the server intersects that with what it can produce and picks the best match. If there is no overlap, the correct answer is **406 Not Acceptable**.

### The `Accept` header and quality values

An `Accept` header is a comma-separated list of **media ranges**, each optionally weighted by a **quality value** `q` between 0 and 1 (default 1):

```text
Accept: application/xml;q=0.9, application/json
```

This says "JSON is ideal, XML is nearly as good". Wildcards are allowed: `application/*` matches any application type, and `*/*` matches anything. A range with `q=0` means "not acceptable". When two ranges have the same quality, the more specific one is preferred. Browsers send something like `text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8`, which is why calling a JSON endpoint from the address bar still works - the `*/*` range accepts JSON.

The following program implements the core of that algorithm - parse, sort by quality and specificity, pick the first producible type - against an endpoint that can write JSON or XML:

```java title="Negotiate.java"
import java.util.*;

public class Negotiate {
    record Range(String type, double q) {}

    static List<Range> parseAccept(String header) {
        List<Range> ranges = new ArrayList<>();
        for (String part : header.split(",")) {
            String[] bits = part.trim().split(";");
            double q = 1.0;
            for (int i = 1; i < bits.length; i++) {
                String b = bits[i].trim();
                if (b.startsWith("q=")) q = Double.parseDouble(b.substring(2));
            }
            ranges.add(new Range(bits[0].trim(), q));
        }
        // highest quality first; for equal q, more specific ranges win
        ranges.sort(Comparator.comparingDouble(Range::q).reversed()
                .thenComparing(r -> r.type().contains("*") ? 1 : 0));
        return ranges;
    }

    static boolean matches(String range, String type) {
        if (range.equals("*/*")) return true;
        if (range.endsWith("/*")) return type.startsWith(range.substring(0, range.length() - 1));
        return range.equals(type);
    }

    static String choose(String accept, List<String> producible) {
        for (Range r : parseAccept(accept)) {
            if (r.q() == 0) continue; // q=0 means "not acceptable"
            for (String type : producible) if (matches(r.type(), type)) return type;
        }
        return "406 Not Acceptable";
    }

    public static void main(String[] args) {
        List<String> canWrite = List.of("application/json", "application/xml");
        System.out.println(choose("application/xml;q=0.9, application/json", canWrite));
        System.out.println(choose("text/html, application/xml;q=0.8, */*;q=0.1", canWrite));
        System.out.println(choose("*/*", canWrite));
        System.out.println(choose("text/csv", canWrite));
    }
}
```

```output
application/json
application/xml
application/json
406 Not Acceptable
```

The second case is the interesting one: the client's favourite, `text/html`, is not producible, so the next range in quality order, XML at 0.8, wins over the `*/*` fallback at 0.1. The third shows that when the client accepts anything, the server's own order decides - in Spring, that is the converter order, which is why JSON is the default. Spring's real implementation (`ContentNegotiationManager` plus the logic in `AbstractMessageConverterMethodProcessor`) adds details such as media-type parameters and its own specificity rules, but the shape is the same.

### Where Spring does it

Content negotiation happens in two places:

- **During mapping.** A `produces` attribute (`@GetMapping(value = "/{id}", produces = "application/json")`) is a condition. If the `Accept` header cannot be satisfied by any matching method's `produces`, mapping fails with 406 before the controller runs. Two methods on the same path with different `produces` let you serve different representations from different code.
- **During writing.** For `@ResponseBody` values, Spring computes the acceptable types from the request (via the `ContentNegotiationManager`), the producible types (from `produces`, or else from every converter that can write the return type), intersects and sorts them, and selects the most acceptable compatible type. No compatible type gives `HttpMediaTypeNotAcceptableException`, a 406.

`consumes` is the request-side counterpart: it matches against the request's `Content-Type`, and a mismatch gives 415. Remember the pair as **Accept/produces → 406** and **Content-Type/consumes → 415**.

### Strategies other than `Accept`

The `ContentNegotiationManager` can also look at a query parameter, enabled in Boot with `spring.mvc.contentnegotiation.favor-parameter=true` (then `?format=xml` works; the parameter name is configurable). Path-extension negotiation (`/users/1.json`) was deprecated in Spring Framework 5.3 and is off by default, because it caused security issues (reflected file download attacks) and ambiguity with real dots in paths. Prefer the header; use the parameter when clients, such as links in a browser, cannot set headers.

> [!WARNING] Negotiating errors
> If a client sends `Accept: text/csv` and the handler throws, Spring's error response is JSON or `ProblemDetail`, which the client did not accept. The error itself may then fail with 406, hiding the original problem. Make error handlers produce a type most clients accept, and test error paths with realistic `Accept` headers.

## MVC Async: Callable, DeferredResult & Streaming {#c6-mvc-async}

In the default model, the container thread that received a request is busy until the response is complete. If the controller waits two seconds for a remote service, that thread waits two seconds too. **Asynchronous request processing** in Spring MVC lets the controller return *before* the result exists, so the container thread goes back to its pool, and the response is completed later from another thread. It is built on the Servlet 3.0 async API (`request.startAsync()` and `AsyncContext`).

### How it works

When a handler returns an async type, Spring calls `request.startAsync()` and the container thread unwinds out of `DispatcherServlet` and the filters - but the response stays open. When the result becomes available, Spring calls `asyncContext.dispatch()`, the container **dispatches the request again** (dispatcher type `ASYNC`) on a container thread, and `DispatcherServlet` resumes processing with the result as if the handler had returned it directly: return value handling, message conversion, interceptors' completion callbacks.

```mermaid title="Async request: two dispatches, one response"
sequenceDiagram
  participant T1 as Container thread 1
  participant D as DispatcherServlet
  participant W as Worker thread
  participant T2 as Container thread 2
  T1->>D: REQUEST dispatch
  D->>W: submit Callable
  D-->>T1: startAsync, thread returns to pool
  W->>W: slow work
  W->>T2: result ready, dispatch()
  T2->>D: ASYNC dispatch
  D-->>T2: write response
```

Consequences you will meet in practice: filters run on both dispatches unless they opt out (`OncePerRequestFilter` skips the async dispatch by default); interceptors that implement `AsyncHandlerInterceptor` get `afterConcurrentHandlingStarted` instead of `postHandle` on the first pass; and thread-locals such as MDC logging context or the security context do not automatically follow the work to another thread (Spring Security does propagate its context for `Callable`; for others, see [[c6-task-context-propagation]]).

### `Callable`: Spring runs it for you

```java title="ReportController.java"
@GetMapping("/reports/{id}")
Callable<Report> report(@PathVariable long id) {
    return () -> reportService.build(id); // runs on an AsyncTaskExecutor thread
}
```

Spring submits the `Callable` to an `AsyncTaskExecutor` - in Boot, the auto-configured `applicationTaskExecutor` (configurable with `spring.task.execution.*`). This frees the container thread but occupies a worker thread instead, so it helps only when the container pool is the bottleneck, or to move slow work to a separately sized pool. A `CompletableFuture<T>` return value behaves similarly, except you supply the thread.

### `DeferredResult`: someone else completes it

```java title="OrderStatusController.java"
@GetMapping("/orders/{id}/status")
DeferredResult<OrderStatus> awaitStatus(@PathVariable long id) {
    var result = new DeferredResult<OrderStatus>(30_000L); // 30 s timeout
    result.onTimeout(() -> result.setResult(OrderStatus.UNCHANGED));
    statusEvents.register(id, result::setResult); // completed by an event listener later
    return result;
}
```

No thread is occupied while waiting. The result is completed from **any** thread - a message-queue listener, a scheduled job, a callback from a non-blocking client - by calling `setResult` or `setErrorResult`. This is the tool for long polling and for bridging event-driven code into a request.

### Streaming: `ResponseBodyEmitter`, `SseEmitter`, `StreamingResponseBody`

`ResponseBodyEmitter` sends several objects over one response, each converted by a message converter. Its subclass **`SseEmitter`** formats them as **Server-Sent Events** (`text/event-stream`), which browsers consume with `EventSource`. **`StreamingResponseBody`** gives you the raw `OutputStream`, executed on the task executor, for writing large files or exports without loading them into memory.

```java title="ProgressController.java"
@GetMapping(path = "/jobs/{id}/progress", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
SseEmitter progress(@PathVariable long id) {
    SseEmitter emitter = new SseEmitter(60_000L);
    jobs.onProgress(id, percent -> {
        try {
            emitter.send(SseEmitter.event().name("progress").data(percent));
            if (percent == 100) emitter.complete();
        } catch (IOException clientGone) {
            emitter.completeWithError(clientGone);
        }
    });
    return emitter;
}
```

### Timeouts and failure

Every async request has a timeout - `spring.mvc.async.request-timeout` in Boot, or the per-result value shown above. When it expires without a result and no `onTimeout` handler provides one, Spring raises `AsyncRequestTimeoutException`, which by default becomes **503 Service Unavailable**. Clients that disconnect show up as `IOException` on the next write to an emitter; handle them so the emitter is cleaned up. Every filter in the chain must support async processing - Boot registers its own filters correctly, but a filter registered by hand with async support disabled fails with "Async support must be enabled".

### Async versus virtual threads

Since Java 21 and Spring Boot 3.2, `spring.threads.virtual.enabled=true` makes Tomcat run each request on a **virtual thread** ([[c3-virtual-threads]], [[c6-virtual-threads-boot]]). Blocking a virtual thread is cheap, so for the common "my controller waits on I/O" case, plain blocking code on virtual threads achieves the scalability that `Callable` and `DeferredResult` were introduced for, with simpler code. Async return types remain the right tool when the result is genuinely produced by *another* event (long polling, `DeferredResult`) and for streaming responses.

## Spring MVC vs WebFlux {#c6-webmvc-vs-webflux}

Spring offers two web frameworks. **Spring MVC** (`spring-webmvc`) is the servlet-based stack this lesson has described: blocking I/O, typically one thread per request. **Spring WebFlux** (`spring-webflux`) is a **reactive** stack: non-blocking I/O, a small fixed number of event-loop threads, and Project Reactor's `Mono` (zero or one value) and `Flux` (zero to many values) as the programming model. Both support the same annotated controllers, which makes them look more alike than they are.

### The threading difference

In MVC, a thread blocked in a JDBC call simply waits; scalability comes from having many threads. WebFlux runs on Netty by default (or on a servlet container in non-blocking mode), with roughly one event-loop thread per CPU core. Those few threads must **never block**: each request is a chain of callbacks, and when it waits for I/O it releases the thread to serve others. One blocked event-loop thread stalls every request assigned to it, so all I/O in the path - database, HTTP calls, caches - must be non-blocking too (R2DBC instead of JDBC, `WebClient` instead of `RestTemplate`).

### The same pipeline, different types

WebFlux mirrors MVC's architecture: `DispatcherHandler` instead of `DispatcherServlet`, `WebFilter` instead of servlet `Filter`, and its own `HandlerMapping`, `HandlerAdapter`, argument resolvers and `HttpMessageReader`/`HttpMessageWriter` codecs. So everything you learned in this lesson transfers conceptually; only the types differ.

```java title="Same endpoint, two stacks"
// Spring MVC: blocking, returns the value
@GetMapping("/users/{id}")
UserResponse getMvc(@PathVariable long id) {
    return userService.findById(id);
}

// Spring WebFlux: non-blocking, returns a promise of the value
@GetMapping("/users/{id}")
Mono<UserResponse> getFlux(@PathVariable long id) {
    return userRepository.findById(id).map(UserResponse::from); // reactive repository
}
```

### Choosing

| Factor | Spring MVC | Spring WebFlux |
|---|---|---|
| Programming model | Imperative, easy to debug, readable stack traces | Reactive chains; steeper learning curve |
| Blocking libraries (JDBC, JPA) | Natural fit | Must be avoided on the event loop |
| Concurrency model | Thread per request; virtual threads make this cheap | Few event-loop threads |
| Streaming, backpressure | Possible (SSE, emitters) | First-class |
| Ecosystem | Largest; most Spring libraries assume it | Good, but some libraries are MVC-only |

The usual recommendation in the Spring documentation still holds: if you have a working MVC application or depend on blocking libraries, stay with MVC. Choose WebFlux for services that are mostly I/O fan-out (gateways, aggregators calling many services), that stream data, or that need fine-grained backpressure. Since Java 21, virtual threads remove much of the original scalability argument for WebFlux in typical CRUD services.

Two practical facts: you can use `WebClient` (from WebFlux) inside an MVC application as an HTTP client without switching stacks - though in Boot 3.2+ `RestClient` is the simpler synchronous choice ([[c6-restclient]]). And if both starters are on the classpath, Boot configures **MVC**; set `spring.main.web-application-type=reactive` to force WebFlux ([[c6-web-application-type]]).

## Worked example: following one POST through every stage

Here is a request and the stages it touches, assuming Spring Security, a request-id filter, a timing interceptor and a controller method `create(@Valid @RequestBody CreateUserRequest req)` that returns `ResponseEntity.created(location).body(user)`.

```text
POST /api/users HTTP/1.1
Content-Type: application/json
Accept: application/json

{"email":"ada@example.com","name":"Ada"}
```

| Step | Component | What happens |
|---|---|---|
| 1 | Tomcat | Parses the request, assigns a worker thread |
| 2 | `RequestIdFilter` | Puts a request id in MDC and a response header |
| 3 | Spring Security filters | Authenticates the bearer token; on failure writes 401 and stops |
| 4 | `DispatcherServlet` | `RequestMappingHandlerMapping` matches `POST /api/users`, `consumes` JSON |
| 5 | `TimingInterceptor.preHandle` | Records the start time |
| 6 | `RequestResponseBodyMethodProcessor` | Jackson reads the body into `CreateUserRequest` |
| 7 | Validation | `@Valid` runs Bean Validation; a violation throws `MethodArgumentNotValidException` |
| 8 | Controller | Calls the service, returns `ResponseEntity` with 201 and `Location` |
| 9 | `HttpEntityMethodProcessor` | Negotiates `application/json`, Jackson writes the body |
| 10 | `postHandle`, `afterCompletion` | Timing recorded |
| 11 | Filters unwind | MDC cleared; Tomcat sends the response |

Now vary the input and watch which step answers:

- `Content-Type: text/plain` → step 4 finds the path but not a matching `consumes`: **415**, controller never called.
- Malformed JSON → step 6 fails: **400** (`HttpMessageNotReadableException`), before validation.
- Missing `email` with `@NotBlank` → step 7: **400** (`MethodArgumentNotValidException`), the controller never runs; `postHandle` is skipped, `afterCompletion` runs.
- `Accept: application/xml` without the XML module → step 4 or step 9: **406**.
- No token → step 3: **401**, and Spring MVC never sees the request at all; your `@ControllerAdvice` cannot customise it (that is Security's `AuthenticationEntryPoint`).
- `PUT /api/users` when only `POST` is mapped → step 4: **405**, with an `Allow` header naming the methods that are mapped.

## In real systems

Production services lean on this lifecycle in predictable places. **Observability**: Spring Boot Actuator's `http.server.requests` metric is recorded by a filter (`ServerHttpObservationFilter`) and tagged with the matched URI *pattern* (`/api/users/{id}`) taken from the handler mapping, so metrics are grouped per endpoint rather than per user id. **Security** sits in the filter chain so it also protects static resources and error pages. **Request ids and logging context** go in an early filter so every log line, including those from Security, carries them ([[c6-mdc-correlation]]). **Error contracts** are centralised in `@ControllerAdvice` returning `ProblemDetail` ([[c6-problemdetail]]). And **testing** uses `@WebMvcTest` with `MockMvc`, which drives a real `DispatcherServlet` with all of these strategies but no network or Tomcat ([[c6-webmvctest]]) - the fastest way to check status codes, binding and serialisation.

## Trade-offs and alternatives

The strategy-based design gives MVC its extensibility: you can change parameter binding, response formats, error handling or async behaviour by registering beans, without forking the framework. The cost is indirection. When something misbehaves, the cause may be in a filter, a resolver, a converter or an advice that the controller does not mention, and the only way to find it is to know the pipeline (and to turn on `logging.level.org.springframework.web=DEBUG`, which logs the mapped handler, chosen converter and resolved exception for each request).

The default threading model is simple and debuggable but ties one platform thread to each in-flight request; that limit is addressed by virtual threads, by MVC's async types, or by moving to WebFlux, in increasing order of complexity. For very small services, alternatives exist - plain servlets, functional `RouterFunction` endpoints in MVC, or other frameworks - but they trade away the binding, validation and error machinery described above.

## Common mistakes

**Reading the body in a filter.** The input stream is consumed and the controller sees an empty body ("Required request body is missing"). Wrap the request in a caching wrapper before reading, and only log bodies you need.

**Expecting `@ControllerAdvice` to handle filter exceptions.** Exceptions thrown in filters happen outside `DispatcherServlet`, so its exception resolvers never see them. They go to the container's `/error` dispatch. Handle them in the filter, or delegate to a `HandlerExceptionResolver` bean from inside the filter.

**Recording metrics in `postHandle`.** It does not run when the handler throws. Use `afterCompletion`, which receives the exception, or rely on Actuator's metrics.

**Returning `false` from `preHandle` without writing a response.** The client receives an empty 200. If an interceptor rejects a request, it must set a status (and usually a body) first.

**Forgetting `@RequestBody`.** The object is bound from query parameters instead and arrives full of nulls, with no error. When a DTO is unexpectedly empty, check this first.

**Overriding `configureMessageConverters`.** It replaces all defaults, so `String` or `byte[]` responses may suddenly be written as JSON or fail. Use `extendMessageConverters` or converter beans.

**Treating 405, 406 and 415 as controller bugs.** All three are produced during mapping or conversion, before your method runs. Check the HTTP method, the `Accept` header against `produces`, and `Content-Type` against `consumes`.

## Interview perspective

**"Walk me through what happens when a request hits a Spring Boot application."** Strong answers name the stages in order - container thread, filter chain (including Security), `DispatcherServlet`, `HandlerMapping`, interceptor `preHandle`, `HandlerAdapter` with argument resolvers, controller, return value handler and message converter, `postHandle`/`afterCompletion`, filters unwinding - and mention the exception branch through `HandlerExceptionResolver`. Bonus points for saying which component produces 404, 405, 406 and 415.

**"What is the difference between HandlerMapping and HandlerAdapter?"** Mapping chooses *which* handler; adapter knows *how to invoke* that kind of handler. Separation lets Spring support annotated methods, functional endpoints and legacy handler interfaces through one dispatcher.

**"Filter or interceptor?"** Filters are servlet-level, run for every request including static files and errors, and can wrap or replace the request and response. Interceptors are Spring MVC-level, see the chosen handler, and run only for dispatched requests. Security and request ids belong in filters; handler-aware concerns (annotation-driven checks, per-endpoint timing) suit interceptors.

**"Where does JSON deserialisation happen?"** In `RequestResponseBodyMethodProcessor`, which acts as the argument resolver for `@RequestBody`; it selects an `HttpMessageConverter` by `Content-Type` (Jackson for JSON) before the method is invoked. Follow-up: a malformed body gives 400 without calling the controller.

**"An exception is thrown in a controller - what runs?"** `postHandle` is skipped; `processDispatchResult` sends the exception through the resolver chain (`@ExceptionHandler` in the controller, then `@ControllerAdvice`, then `@ResponseStatus`, then Spring's defaults); `afterCompletion` runs with the exception; if no resolver handled it, the container forwards to `/error`.

**"When would you use DeferredResult?"** When the result is produced by a different event, not by work the request thread could do - long polling, waiting for a message, bridging a callback API. Compare with `Callable`, which only moves blocking work to another pool.

## Practice

1. Using the `MiniDispatcher` program, add a `@Post` annotation and make `dispatch` return `405 Method Not Allowed` when the path matches a mapping but the method does not. Which loop structure change is needed to distinguish 404 from 405?
2. In a Boot application, add a filter that reads `request.getInputStream()` for logging, and observe the controller's error. Then fix it with `ContentCachingRequestWrapper` and explain why the wrapper only works after downstream code has read the body.
3. Write an interceptor that logs handler name and duration. Make a controller throw, and confirm which callbacks run.
4. Add `produces = "application/json"` to an endpoint and call it with `Accept: text/html` using `curl -i`. Record the status and explain which component produced it.
5. Implement a long-polling endpoint with `DeferredResult` that is completed by a `@Scheduled` method, and set a timeout. What does the client receive if the timeout fires with no `onTimeout` handler?
6. Extend `Negotiate.java` so that `application/*;q=0.5` is handled, and so that an explicit `application/json;q=0` excludes JSON even when `*/*` is present.

## Quick revision {#quick-revision}

- Order: container thread → filters → `DispatcherServlet` → `HandlerMapping` → interceptor `preHandle` → `HandlerAdapter` (argument resolvers → method → return value handler → message converter) → `postHandle` → `afterCompletion` → filters unwind.
- Servlet container owns sockets, threads, HTTP parsing; Boot maps one `DispatcherServlet` to `/`.
- Request body stream is read-once; a committed response cannot change status or headers.
- Filters see everything (static, errors, unmapped paths); interceptors see only dispatched requests and know the handler.
- `RequestMappingHandlerMapping` builds its registry at startup; most specific pattern wins; duplicate mappings fail at startup.
- 404 no mapping (`NoResourceFoundException` in Boot 3.2+); 405 path matches but not method; 406 `Accept` vs `produces`; 415 `Content-Type` vs `consumes`; 400 conversion, unreadable body or validation.
- Argument resolvers: one per parameter kind; custom ones run after built-ins; unannotated objects bind as `@ModelAttribute`; `-parameters` needed for unnamed `@PathVariable` (Framework 6.1+).
- Return value handlers: `@ResponseBody` / `ResponseEntity` write via converters; plain `String` in `@Controller` is a view name.
- Converters: chosen by Java type plus media type; `String` return uses `StringHttpMessageConverter` (`text/plain`); `configureMessageConverters` replaces defaults, `extendMessageConverters` amends.
- Exceptions: `postHandle` skipped, resolvers (`@ExceptionHandler`, `@ControllerAdvice`, `@ResponseStatus`, defaults), then `/error` if unhandled; filter exceptions bypass `@ControllerAdvice`.
- Async: `Callable` (executor thread), `DeferredResult` (completed by any thread), emitters and `StreamingResponseBody` for streaming; two dispatches; timeout → 503.
- WebFlux: event loop, `Mono`/`Flux`, never block; same pipeline shape (`DispatcherHandler`, `WebFilter`); both starters present → MVC.

## Key takeaways {#key-takeaways}

- Spring MVC is one front controller, `DispatcherServlet`, coordinating pluggable strategies; each stage of a request is a strategy you can identify and replace.
- Filters wrap the whole servlet pipeline and run first, which is why security and request ids live there and why their exceptions bypass `@ControllerAdvice`.
- HandlerMapping decides *which* method; HandlerAdapter decides *how to call it*, using argument resolvers on the way in and return value handlers plus message converters on the way out.
- Many error statuses - 404, 405, 406, 415 and binding 400s - are produced before your controller runs; the status tells you which stage to inspect.
- Content negotiation intersects the client's `Accept` (with quality values) with what the handler and converters can produce.
- Async return types free the container thread; virtual threads now solve the common blocking-I/O case more simply, while `DeferredResult` and emitters remain the tools for event-driven and streaming responses.
- WebFlux shares the architecture but not the threading model; choose it for non-blocking, streaming workloads, not by default.

```quiz
Q: A client sends `PUT /api/users/7`. The controller has only `@GetMapping("/{id}")` and `@DeleteMapping("/{id}")` under `/api/users`. What does Spring return?
- [ ] 404 Not Found, because no handler exists for this request
- [x] 405 Method Not Allowed with an `Allow` header listing the supported methods
- [ ] 400 Bad Request from argument resolution
- [ ] 500, because the controller throws
> The path pattern matches, so the mapping knows the resource exists; only the method condition fails, which is `HttpRequestMethodNotSupportedException` → 405 with the allowed methods. 404 would mean no pattern matched at all, and the controller is never invoked, so neither 400 from binding nor a controller exception is possible.
```

```quiz
Q: A logging filter calls `request.getInputStream().readAllBytes()` to log every request body. What happens to a controller method with `@RequestBody OrderRequest req`?
- [ ] It works, because Spring re-reads the body from the socket
- [ ] It receives an `OrderRequest` with all fields null
- [x] The request fails with 400 because the body is now empty ("Required request body is missing")
- [ ] The filter throws, because only Spring may read the body
> The servlet input stream can be consumed only once. The message converter finds no bytes, and with `@RequestBody` required by default Spring rejects the request with `HttpMessageNotReadableException`. All-null fields is the symptom of a *missing* `@RequestBody` annotation, not of a consumed stream. The fix is a caching request wrapper.
```

```quiz
Q: A `@RestController` method returns the `String` "hello" and the client sends `Accept: */*`. What is the response body?
- [x] `hello` with `Content-Type: text/plain`, written by `StringHttpMessageConverter`
- [ ] `"hello"` (a JSON string) written by Jackson
- [ ] The template named `hello`, rendered by a view resolver
- [ ] 406, because a String cannot be negotiated
> `@RestController` makes the return value a response body, so no view is resolved. With `*/*` acceptable, the first converter in the list that can write a `String` wins, and `StringHttpMessageConverter` comes before Jackson. To get a JSON string you would declare `produces = "application/json"` or return an object.
```

```quiz
Q: An interceptor records request duration in `postHandle`. Why are failed requests missing from its data?
- [ ] Interceptors are not invoked for requests that fail
- [ ] `preHandle` is skipped for failing requests
- [x] `postHandle` does not run when the handler throws, while `afterCompletion` does and receives the exception
- [ ] Exceptions are resolved before `preHandle` runs
> `doDispatch` calls `postHandle` only after a successful `handle()`. When the handler throws, control jumps to exception resolution, and `afterCompletion` is still called for every interceptor whose `preHandle` returned true. Move the measurement to `afterCompletion`.
```

```quiz
Q: Which scenario is the best fit for `DeferredResult` rather than `Callable`?
- [ ] Running a slow, blocking database query off the container thread
- [x] Long polling where the response is completed when a message arrives from a queue listener
- [ ] Streaming a 2 GB CSV export to the client
- [ ] Returning a reactive `Mono` from a WebFlux controller
> `DeferredResult` holds no thread while waiting and can be completed from any thread, which suits event-driven completion such as a queue listener. `Callable` simply runs blocking work on an executor thread, so it fits the first option. Large downloads suit `StreamingResponseBody`, and `Mono` belongs to WebFlux.
```
