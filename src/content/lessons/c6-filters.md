---
summary: Some work has to happen on every request — assigning a request ID, checking a token, logging timings, rejecting oversized bodies. You will learn the three places Spring MVC lets you hook into a request (servlet filters, HandlerInterceptors and controller advice), how each is ordered and registered in Spring Boot, how to read a request body twice safely, and how to choose the right hook for a job.
difficulty: intermediate
minutes: 60
objectives:
  - Trace a request through the servlet filter chain, DispatcherServlet and HandlerInterceptors, predicting the order of every callback
  - Implement a request ID filter with OncePerRequestFilter and explain which dispatches it skips
  - Register and order filters in Spring Boot with @Order and FilterRegistrationBean
  - Implement a HandlerInterceptor and register it through WebMvcConfigurer with path patterns
  - Choose between a filter, an interceptor, AOP and controller advice for a cross-cutting concern
  - Log request and response bodies with content-caching wrappers without breaking the controller
---

## Introduction

Imagine you are asked for four features in one sprint: every log line should carry a request ID; every request to `/api/**` should be timed and the slow ones logged; requests without a valid API key should be rejected before any controller code runs; and the audit team wants request bodies of payment calls written to a log. None of these belong in a controller. Copying them into fifty controller methods would be repetitive and fragile, and the first new endpoint would forget them.

These are **cross-cutting concerns**: behaviour that applies across many endpoints and is unrelated to what each endpoint does. A Spring MVC application has several hooks for them, at different depths of the request:

- **Servlet filters** wrap the whole request at the servlet container level, before Spring MVC sees it.
- **HandlerInterceptors** run inside `DispatcherServlet`, after it has decided which controller method will handle the request.
- **Controller advice hooks** (`@InitBinder`, `@ModelAttribute`, `RequestBodyAdvice`, `ResponseBodyAdvice`) shape data binding and body reading and writing for controllers.
- **AOP (Aspect-Oriented Programming) advice** wraps calls to Spring beans, with no knowledge of HTTP at all.

This lesson teaches all of them, how Spring Boot registers and orders them, and how to pick the right one.

## Before you start

- [[c6-servlet-foundations]] — what a servlet container, `HttpServletRequest` and `HttpServletResponse` are.
- [[c6-dispatcherservlet]] — the front controller that routes requests to handlers.
- [[c6-handler-mapping-adapter]] — how `DispatcherServlet` finds a handler; interceptors attach at that step.
- [[c6-request-lifecycle]] — the full path of a request through Spring MVC.
- [[c5-aop]] — proxies and advice, for the comparison section.

## The intuition

Picture a building with a security gate on the street, a reception desk in the lobby and the offices upstairs. The gate (a filter) sees everyone who approaches — couriers, visitors, people who walked to the wrong address — and knows nothing about which office they want beyond the address on the envelope. The reception desk (an interceptor) sees only visitors the building has accepted, and it knows exactly which office and which person they are meeting, so it can apply rules like "the finance floor requires an escort". The offices (controllers) do the actual work.

Filters therefore see more requests but know less; interceptors see fewer requests but know which handler method will run. The analogy stops in one place: in a servlet application, both the gate and the desk are visited *again on the way out*, in reverse order, which is what makes timing and cleanup possible.

```mermaid title="Layers a request passes through"
flowchart TB
  Client --> F1["Filter: request ID"]
  F1 --> F2["Filter: Spring Security chain"]
  F2 --> DS["DispatcherServlet"]
  DS --> HM["HandlerMapping picks controller method"]
  HM --> I1["Interceptor preHandle"]
  I1 --> ARG["Argument resolution, RequestBodyAdvice, @InitBinder"]
  ARG --> C["Controller method"]
  C --> RB["ResponseBodyAdvice, message converter writes body"]
```

## Servlet filters

A **servlet filter** is an object implementing `jakarta.servlet.Filter` (Spring Boot 3 uses the Jakarta EE 9+ namespace; Boot 2 used `javax.servlet`). The container builds a **filter chain** for each request: an ordered list of filters, with the target servlet — `DispatcherServlet` — at the end. Each filter's `doFilter` method receives the request, the response and the chain, and decides what to do:

```java title="TimingFilter.java"
public class TimingFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);       // everything downstream runs here
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            HttpServletRequest http = (HttpServletRequest) request;
            log.info("{} {} took {} ms", http.getMethod(), http.getRequestURI(), ms);
        }
    }
}
```

The call to `chain.doFilter` is the pivot. Code before it runs on the way in; code after it runs on the way out, when the rest of the chain, the controller and the response writing have finished. A filter has three choices:

1. **Pass through** — call `chain.doFilter(request, response)`.
2. **Short-circuit** — do not call it, and write a response instead (for example `response.sendError(401)`). Nothing downstream runs, including `DispatcherServlet`.
3. **Wrap** — pass *different* request or response objects down the chain, such as a wrapper that caches the body or adds a header. Covered in [[c6-request-wrappers]].

Because each filter calls the next from inside its own `doFilter`, the chain is a nested call stack, not a loop. That nesting is what produces the "in, in, in, out, out, out" order you see in the worked example below.

### What filters are used for

Filters suit work that must apply to **every** request regardless of which handler — or whether any handler — will run: request IDs and MDC setup, authentication (Spring Security is entirely a filter chain, see [[c9-security-filter-chain]]), CORS preflight responses, character encoding, compression, request size limits, and access logging. Spring and Boot already register several: `CharacterEncodingFilter`, `FormContentFilter`, `RequestContextFilter`, `ServerHttpObservationFilter` for metrics and tracing, and Spring Security's `DelegatingFilterProxy`.

A filter knows nothing about Spring MVC. It cannot see which controller method will run, and exceptions it throws are not handled by `@ExceptionHandler` methods (those run inside `DispatcherServlet`, further down the stack). An exception escaping a filter reaches the container, which forwards to Boot's `/error` page; see [[c6-handler-exception-resolvers]].

## OncePerRequestFilter {#c6-once-per-request-filter}

**`OncePerRequestFilter`** is a Spring base class for filters that must run **exactly once per request**, even when the servlet container dispatches the same request through the filter chain more than once. Almost every filter you write in a Spring application should extend it rather than implement `Filter` directly.

### Why a request can pass through the chain more than once

A single HTTP request can produce several **dispatches**, each identified by a `DispatcherType`:

| Dispatch type | When it happens |
|---|---|
| `REQUEST` | The original request from the client |
| `FORWARD` | Server-side `RequestDispatcher.forward`, e.g. to a JSP view |
| `INCLUDE` | Server-side include of another resource |
| `ERROR` | The container forwards to the error page (Boot's `/error`) after an exception or `sendError` |
| `ASYNC` | Processing resumes after an async controller (`Callable`, `DeferredResult`, `CompletableFuture`) completes |

A filter registered for several dispatch types would run once per dispatch: a request that throws would be logged twice, a token validated twice, a metric incremented twice. `OncePerRequestFilter` prevents that by marking the request with an attribute named `<filterName>.FILTERED` the first time and skipping the filter on later dispatches of the same request while that attribute is present.

### Using it

You implement `doFilterInternal` instead of `doFilter`, and you get typed `HttpServletRequest` and `HttpServletResponse` parameters for free:

```java title="RequestIdFilter.java"
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestIdFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Request-Id";
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        // Trust a caller-supplied ID only if it is short and harmless in a log line.
        String requestId = (incoming != null && SAFE.matcher(incoming).matches())
                ? incoming
                : UUID.randomUUID().toString();

        MDC.put("requestId", requestId);
        response.setHeader(HEADER, requestId);    // before the body commits the response
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove("requestId");              // the thread goes back to a pool
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator/health");
    }
}
```

Three details carry the weight here. The header is set **before** `chain.doFilter`, because once the controller starts writing the body the response is committed and headers can no longer be added. The MDC entry is removed in **`finally`**, because servlet containers reuse threads: without it, the next request on this thread would log the previous request's ID, a confusing bug that only appears under load. And `shouldNotFilter` excludes health checks, which run every few seconds and would flood the logs.

### Skipped dispatches and how to change it

`OncePerRequestFilter` has two more hooks with defaults that matter:

- `shouldNotFilterAsyncDispatch()` returns `true` by default, so the filter does not run again when an async request resumes. Your code before and after `chain.doFilter` runs on the initial dispatch only — and `chain.doFilter` *returns as soon as the async processing starts*, before the response is written. A timing filter would then report a meaninglessly short duration. If a filter must see the end of async requests, override this to return `false` and use `isAsyncStarted(request)` to tell which phase you are in.
- `shouldNotFilterErrorDispatch()` returns `true` by default, so the filter does not run during the `/error` dispatch. That is usually right for authentication, but for a request ID filter it means MDC is empty while `/error` is processed. Since the original filter invocation's `finally` runs before the container's error dispatch, the error page's log lines lose the ID unless the filter also runs for `ERROR` and the registration includes that dispatch type.

> [!NOTE] Once per request, not once per filter bean
> The marker attribute name comes from the filter's name. Two registrations of the same filter class under different names are treated as different filters and both run.

## FilterRegistrationBean & Ordering {#c6-filter-registration}

A filter does nothing until it is **registered** with the servlet container, which needs three facts: which filter, which URL patterns, and in what order. Spring Boot offers three ways to register, and **`FilterRegistrationBean`** is the one that controls all three explicitly.

### Way 1: declare the filter as a bean

In a Spring Boot application with an embedded server, **any bean that implements `Filter`** is registered automatically, mapped to all URLs (`/*`), for `REQUEST` dispatches. `@Component` on the class (or a `@Bean` method) is enough. Its position in the chain comes from `@Order` or the `Ordered` interface; lower numbers run earlier, and unordered filters go last (`Ordered.LOWEST_PRECEDENCE`).

This is convenient and is how `RequestIdFilter` above was registered. Its weakness is that it is all-or-nothing: you cannot restrict URL patterns, and a filter bean declared for some other purpose — for example, one you only meant to add to Spring Security's chain — gets registered with the container as well, so it runs twice.

### Way 2: FilterRegistrationBean

A `FilterRegistrationBean<T>` bean wraps a filter instance and carries its registration details:

```java title="FilterConfig.java"
@Configuration
class FilterConfig {

    @Bean
    FilterRegistrationBean<ApiKeyFilter> apiKeyFilter(ApiKeyService keys) {
        var reg = new FilterRegistrationBean<>(new ApiKeyFilter(keys));
        reg.addUrlPatterns("/api/*");          // servlet URL pattern syntax, not Ant style
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        reg.setName("apiKeyFilter");
        return reg;
    }

    @Bean
    FilterRegistrationBean<RequestIdFilter> requestIdFilter(RequestIdFilter filter) {
        var reg = new FilterRegistrationBean<>(filter);
        reg.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return reg;
    }

    @Bean
    FilterRegistrationBean<JwtFilter> disableJwtAutoRegistration(JwtFilter filter) {
        var reg = new FilterRegistrationBean<>(filter);
        reg.setEnabled(false);                 // used only inside Spring Security's chain
        return reg;
    }
}
```

The first bean limits the API key check to `/api/*`. Note the syntax: servlet URL patterns support only exact paths, `/prefix/*` (which matches everything below the prefix, any depth) and `*.ext`; there is no `/**` and no wildcards in the middle. For finer matching, check the path inside the filter or override `shouldNotFilter`.

The second registers `RequestIdFilter` for both `REQUEST` and `ERROR` dispatches, fixing the missing-ID-on-error problem described in the previous section. When a `FilterRegistrationBean` exists for a filter bean, Boot uses it instead of auto-registering the bean a second time.

The third is the standard trick for a filter that should *not* be registered with the container: a disabled registration bean. Without it, a `@Component` filter you add to Spring Security with `http.addFilterBefore(...)` runs twice — once in the container chain and once inside security's chain.

### Way 3: @WebFilter and @ServletComponentScan

Classes annotated with the Servlet API's `@WebFilter(urlPatterns = "/api/*")` are registered when `@ServletComponentScan` is on a configuration class. This exists mainly for code ported from a traditional WAR deployment; it offers no `order` attribute, so order between such filters is not defined. Prefer the other two.

### Where your filter sits among Boot's

Ordering is easiest to reason about when you know the built-in values:

| Filter | Order |
|---|---|
| `OrderedCharacterEncodingFilter` | `Ordered.HIGHEST_PRECEDENCE` |
| `ServerHttpObservationFilter` (metrics, tracing) | `Ordered.HIGHEST_PRECEDENCE + 1` |
| `OrderedRequestContextFilter` | `-105` |
| Spring Security's filter chain (`DelegatingFilterProxy`) | `-100` (`spring.security.filter.order`) |
| `OrderedFormContentFilter` | `-9900` |
| Your unordered `@Component` filter | `Ordered.LOWEST_PRECEDENCE` |

These are Boot 3 defaults. Two consequences follow. A request ID filter that should tag security's log lines must sort **before** `-100`; at `Ordered.HIGHEST_PRECEDENCE + 10` it does. And an unordered filter runs **after** security, which is right for something that needs the authenticated user, and wrong for something that should apply to rejected requests too.

```quiz
Q: You annotate a filter with `@Component` and also add it to Spring Security with `http.addFilterBefore(myFilter, ...)`. What happens?
- [ ] It runs once, inside the security chain
- [x] It runs twice: once registered with the container as a bean, once inside the security chain
- [ ] Spring Boot fails to start because the filter is registered twice
> Boot registers every `Filter` bean with the servlet container. Spring Security's chain is itself one container filter that runs its own internal list. Add a `FilterRegistrationBean` with `setEnabled(false)` for the bean, or do not make it a bean. `OncePerRequestFilter` reduces the damage but only if both runs share the same filter name.
```

## HandlerInterceptor {#c6-interceptors}

A **`HandlerInterceptor`** is a Spring MVC hook around the invocation of a handler — usually a controller method. It runs inside `DispatcherServlet`, after the `HandlerMapping` has chosen which handler will run, which gives it something a filter never has: the **handler object**, typically a `HandlerMethod` that exposes the controller class, the Java method and its annotations.

The interface has three default methods, so you override only what you need:

| Method | When it runs | Typical use |
|---|---|---|
| `boolean preHandle(request, response, handler)` | Before the handler. Return `false` to stop. | Authorization based on annotations, tenant resolution, rate limiting per endpoint |
| `void postHandle(request, response, handler, modelAndView)` | After the handler returns normally, before a view renders | Adding model attributes for HTML views |
| `void afterCompletion(request, response, handler, ex)` | After the response is complete, whether or not an exception occurred | Timing, cleaning up `ThreadLocal`s, metrics |

### An interceptor that reads annotations

This interceptor times requests and enforces a custom `@RequiresFeature("beta-pricing")` annotation on controller methods — a decision a filter could only make by duplicating URL rules:

```java title="FeatureFlagInterceptor.java"
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
@interface RequiresFeature { String value(); }

@Component
class FeatureFlagInterceptor implements HandlerInterceptor {

    private static final String START = FeatureFlagInterceptor.class.getName() + ".start";
    private final FeatureFlags flags;

    FeatureFlagInterceptor(FeatureFlags flags) { this.flags = flags; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws IOException {
        request.setAttribute(START, System.nanoTime());
        if (handler instanceof HandlerMethod hm) {   // static resources are not HandlerMethods
            RequiresFeature rf = hm.getMethodAnnotation(RequiresFeature.class);
            if (rf == null) rf = hm.getBeanType().getAnnotation(RequiresFeature.class);
            if (rf != null && !flags.isEnabled(rf.value())) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return false;                        // controller is never called
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        Object start = request.getAttribute(START);
        if (start instanceof Long t) {
            log.info("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(),
                    response.getStatus(), (System.nanoTime() - t) / 1_000_000);
        }
    }
}
```

Interceptors are usually singletons shared by all request threads, so per-request state must not live in fields. Request attributes, as used for `START` here, are the safe place; a `ThreadLocal` also works if `afterCompletion` clears it.

### The exact rules of the three callbacks

With several interceptors, `preHandle` runs in registration order and `postHandle` and `afterCompletion` run in **reverse** order, like nested `try`/`finally` blocks. The precise rules are worth memorising because each one appears in real bugs:

- If an interceptor's `preHandle` returns `false`, the remaining interceptors and the handler are skipped, and `afterCompletion` is called **only for the interceptors whose `preHandle` already returned `true`**. The interceptor that returned `false` is responsible for writing the response.
- `postHandle` is **not** called if the handler throws.
- For `@ResponseBody` and `ResponseEntity` methods — every REST endpoint — the body has already been written and usually committed by the time `postHandle` runs, so changing headers or the status there has no effect. Use `ResponseBodyAdvice` for that ([[c6-controller-advice-hooks]]).
- `afterCompletion` receives the exception only if it was **not resolved**. If an `@ExceptionHandler` handled it, `ex` is `null` — check `response.getStatus()` instead. (Spring records a handled exception in the request attribute `DispatcherServlet.EXCEPTION_ATTRIBUTE` for observability, which you can read if needed.)
- For async requests, `postHandle` and `afterCompletion` are not called on the initial thread; an `AsyncHandlerInterceptor` gets `afterConcurrentHandlingStarted` instead, and the normal callbacks run on the async dispatch.

The runnable program below models a filter chain and a miniature `DispatcherServlet` in plain Java so you can see the order. It mirrors Spring's rules, including the `null` exception after resolution.

```java title="ChainDemo.java"
import java.util.List;

public class ChainDemo {
    interface Filter { void doFilter(String req, Chain chain); }
    interface Interceptor {
        boolean preHandle(String req);
        void afterCompletion(String req, Exception ex);
    }

    static class Chain {
        private final List<Filter> filters;
        private final List<Interceptor> interceptors;
        private int pos = 0;
        Chain(List<Filter> f, List<Interceptor> i) { filters = f; interceptors = i; }

        void doFilter(String req) {
            if (pos < filters.size()) {
                filters.get(pos++).doFilter(req, this);
            } else {
                dispatch(req);
            }
        }

        // A miniature DispatcherServlet: interceptors forward, then reverse.
        private void dispatch(String req) {
            int passed = 0;
            Exception failure = null;
            try {
                for (Interceptor i : interceptors) {
                    if (!i.preHandle(req)) return;
                    passed++;
                }
                System.out.println("      controller handles " + req);
                if (req.contains("boom")) throw new IllegalStateException("boom");
            } catch (Exception ex) {
                failure = null; // resolved, so Spring reports no exception
                System.out.println("      resolver turns " + ex.getMessage() + " into 500");
            } finally {
                for (int k = passed - 1; k >= 0; k--) {
                    interceptors.get(k).afterCompletion(req, failure);
                }
            }
        }
    }

    static Filter filter(String name) {
        return (req, chain) -> {
            System.out.println(name + " before");
            try {
                chain.doFilter(req);
            } finally {
                System.out.println(name + " after");
            }
        };
    }

    static Interceptor interceptor(String name, boolean allow) {
        return new Interceptor() {
            public boolean preHandle(String req) {
                System.out.println("    " + name + ".preHandle -> " + allow);
                return allow;
            }
            public void afterCompletion(String req, Exception ex) {
                System.out.println("    " + name + ".afterCompletion ex="
                        + (ex == null ? "null" : ex.getMessage()));
            }
        };
    }

    public static void main(String[] args) {
        List<Filter> filters = List.of(filter("RequestIdFilter"), filter("  AuthFilter"));
        System.out.println("--- GET /orders");
        new Chain(filters, List.of(interceptor("Timing", true),
                interceptor("Tenant", true))).doFilter("/orders");
        System.out.println("--- GET /boom");
        new Chain(filters, List.of(interceptor("Timing", true))).doFilter("/boom");
        System.out.println("--- GET /admin (Tenant says no)");
        new Chain(filters, List.of(interceptor("Timing", true),
                interceptor("Tenant", false))).doFilter("/admin");
    }
}
```

```output
--- GET /orders
RequestIdFilter before
  AuthFilter before
    Timing.preHandle -> true
    Tenant.preHandle -> true
      controller handles /orders
    Tenant.afterCompletion ex=null
    Timing.afterCompletion ex=null
  AuthFilter after
RequestIdFilter after
--- GET /boom
RequestIdFilter before
  AuthFilter before
    Timing.preHandle -> true
      controller handles /boom
      resolver turns boom into 500
    Timing.afterCompletion ex=null
  AuthFilter after
RequestIdFilter after
--- GET /admin (Tenant says no)
RequestIdFilter before
  AuthFilter before
    Timing.preHandle -> true
    Tenant.preHandle -> false
    Timing.afterCompletion ex=null
  AuthFilter after
RequestIdFilter after
```

In the first request, everything nests: two filters in, two interceptors in, controller, then out in reverse. In the second, the exception is resolved *inside* the dispatcher, so the filters never see it and `Timing.afterCompletion` gets `null`. In the third, `Tenant` refuses: the controller is skipped, `Tenant.afterCompletion` is not called (its `preHandle` did not return `true`), but `Timing.afterCompletion` is. The filters complete normally in all three cases.

Interceptors are registered through `WebMvcConfigurer`, covered next. An older class, `HandlerInterceptorAdapter`, was deprecated in Spring 5.3 and removed in Spring 6; it existed only to provide empty methods, which Java 8 default methods made unnecessary.

## WebMvcConfigurer {#c6-webmvcconfigurer}

**`WebMvcConfigurer`** is the callback interface for customising Spring MVC's configuration without replacing it. You implement it in a `@Configuration` class, override only the methods you need (all are `default` no-ops), and Spring MVC calls each method while building its infrastructure, passing a registry to which you add your settings. In Spring Boot, these customisations are applied **on top of** Boot's auto-configured MVC setup.

### Registering interceptors

```java title="WebConfig.java"
@Configuration
class WebConfig implements WebMvcConfigurer {

    private final FeatureFlagInterceptor featureFlags;
    private final TenantInterceptor tenants;

    WebConfig(FeatureFlagInterceptor featureFlags, TenantInterceptor tenants) {
        this.featureFlags = featureFlags;
        this.tenants = tenants;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(featureFlags)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/public/**")
                .order(1);
        registry.addInterceptor(tenants)
                .addPathPatterns("/api/**")
                .order(2);
    }
}
```

Unlike filter URL patterns, interceptor path patterns use Spring's **`PathPattern`** syntax (the default since Spring 5.3 / Boot 2.6): `/**` matches any number of segments, `{id}` captures a segment, `*` matches within one segment. Patterns are matched against the path inside the application, without the context path. Without `addPathPatterns`, an interceptor applies to every handler, including static resource handlers and Boot's `/error` controller. `order` controls position; without it, registration order decides.

Interceptors registered here apply to handlers found by Spring MVC's `HandlerMapping`s — controllers and resource handlers. A request that matches no controller can still reach your interceptors through the static resource handler (which, since Spring 6.1, raises `NoResourceFoundException` for missing files), so check `handler instanceof HandlerMethod` before reading annotations.

### The other callbacks you will use

| Method | Purpose |
|---|---|
| `addCorsMappings(CorsRegistry)` | Cross-Origin Resource Sharing rules per path; see [[c6-cors-mvc]] |
| `addFormatters(FormatterRegistry)` | Converters and formatters for path variables and query parameters; see [[c6-type-conversion]] |
| `addArgumentResolvers(List<HandlerMethodArgumentResolver>)` | Custom controller parameter types, such as a `@CurrentUser User user`; see [[c6-argument-resolvers]] |
| `extendMessageConverters(List<HttpMessageConverter<?>>)` | Add or adjust converters while keeping the defaults; see [[c6-message-converters]] |
| `configureContentNegotiation(...)` | How the response media type is chosen; see [[c6-content-negotiation]] |
| `addResourceHandlers(ResourceHandlerRegistry)` | Serve static files from custom locations with cache headers |
| `addViewControllers(ViewControllerRegistry)` | Map a URL straight to a view or redirect with no controller |
| `configurePathMatch(PathMatchConfigurer)` | Path prefixes per controller type, e.g. `/api` for all `@RestController`s |
| `configureAsyncSupport(...)` | Default timeout and executor for async request processing |
| `extendHandlerExceptionResolvers(...)` | Add exception resolvers after the defaults |

Note the `configureXxx` versus `extendXxx` pairs: `configureMessageConverters` *replaces* the default converter list if you add anything, while `extendMessageConverters` modifies the list after defaults are added. The `extend` variant is almost always what you want.

> [!WARNING] Do not add @EnableWebMvc in Spring Boot
> `@EnableWebMvc` imports `DelegatingWebMvcConfiguration`, and Boot's `WebMvcAutoConfiguration` backs off when it sees that bean. You lose Boot's MVC defaults: its `ObjectMapper` integration, static resource locations, `spring.mvc.*` properties and more. In a Boot application, a plain `@Configuration` implementing `WebMvcConfigurer` is the right way to customise.

Any number of `WebMvcConfigurer` beans may exist — Boot itself contributes one, and libraries add others. Spring calls all of them; for list-valued settings the contributions accumulate, so different modules can each register their own interceptors.

## Filter vs Interceptor vs AOP {#c6-filter-vs-interceptor}

Filters, HandlerInterceptors and AOP advice can all "run code around a request", so choosing between them is a recurring design question — and a common interview question. The deciding factors are **what the hook can see** and **which requests or calls it applies to**.

| | Servlet filter | HandlerInterceptor | Spring AOP advice |
|---|---|---|---|
| Defined by | Servlet API (`jakarta.servlet`) | Spring MVC | Spring AOP (proxies around beans) |
| Runs | Before and after `DispatcherServlet` | Inside `DispatcherServlet`, around the handler | Around calls to methods of Spring beans |
| Applies to | Every request matching its URL pattern, including static files, `/error`, unmapped paths and non-Spring servlets | Requests mapped to a Spring MVC handler, by path pattern | Any bean method matching a pointcut, whether or not HTTP is involved |
| Knows the handler | No | Yes: `HandlerMethod`, its annotations | Yes: the `JoinPoint`'s method and arguments |
| Access to request body | Raw stream; can wrap it | Raw stream, but reading it breaks the controller | Deserialised arguments only |
| Can replace request or response objects | Yes, by passing wrappers to `chain.doFilter` | No | No (can change method arguments and return values) |
| Can stop processing | Yes, by not calling `chain.doFilter` | Yes, `preHandle` returns `false` | Yes, by not calling `proceed()` or throwing |
| Sees exceptions from controllers | Only if unresolved | `afterCompletion` (`null` if resolved) | Yes, before any resolver |

Reading the table as rules of thumb:

- **Use a filter** for concerns about the raw HTTP exchange that must cover everything: authentication, request IDs, CORS preflight, compression, body caching, request size limits.
- **Use an interceptor** for concerns that depend on which controller method will run: annotation-driven checks, per-endpoint metrics tagged with the handler name, locale or tenant resolution for MVC requests only.
- **Use AOP** for concerns about business methods regardless of how they are called — transactions, caching, retry, method-level security, auditing of service calls invoked from HTTP, messaging and scheduled jobs alike. AOP has the usual proxy limits: it does not intercept self-invocation, `private` or `final` methods; see [[c5-proxies]].
- **Use controller advice** for exception mapping ([[c6-exception-handling]]), data binding customisation and body pre- and post-processing ([[c6-controller-advice-hooks]]).

One concrete case shows why the choice matters. "Log the duration of every API call" sounds like a filter. But if the requirement is "tag the metric with the controller method", only an interceptor (or AOP) knows the method. And if it is "include requests that were rejected by security", only a filter that runs before security sees them. Most mature applications use all three layers, each for what it alone can do — and Spring Boot's built-in `ServerHttpObservationFilter` already records duration and status per URI template for every request, so check what exists before writing your own.

```quiz
Q: You need to reject requests whose controller method is annotated `@Internal` unless they come from the internal network. Which hook fits best?
- [ ] A servlet filter, because it runs earliest
- [x] A HandlerInterceptor, because preHandle receives the HandlerMethod and its annotations
- [ ] ResponseBodyAdvice, because it runs for every controller
> A filter runs before handler mapping, so it does not know which method will handle the request and cannot read its annotations without duplicating routing. An interceptor's `preHandle` gets the resolved `HandlerMethod` and can return `false`. ResponseBodyAdvice runs after the controller, too late to prevent it from executing.
```

## Request/Response Wrappers & Body Caching {#c6-request-wrappers}

A **request wrapper** is an object that implements `HttpServletRequest` by delegating to the real request while changing some behaviour; a **response wrapper** does the same for `HttpServletResponse`. The Servlet API provides `HttpServletRequestWrapper` and `HttpServletResponseWrapper` as base classes. A filter passes the wrapper down the chain instead of the original, and everything downstream — other filters, `DispatcherServlet`, controllers — sees the modified behaviour without knowing.

### The problem: a body can be read only once

The request body arrives as an `InputStream` from the network. Once something reads it — Jackson deserialising a `@RequestBody`, or your logging filter — the bytes are consumed. If a filter reads the body to log it and then calls `chain.doFilter`, the controller receives an empty stream and Jackson fails with `HttpMessageNotReadableException: Required request body is missing`. The response has the mirror problem: once bytes are written to the response's output stream they are on their way to the client, so you cannot inspect them afterwards.

### Spring's content-caching wrappers

Spring provides two wrappers in `org.springframework.web.util`:

- **`ContentCachingRequestWrapper`** copies bytes into an internal buffer **as they are read** by downstream code. It does not read the body up front. After `chain.doFilter` returns, `getContentAsByteArray()` returns what the controller consumed.
- **`ContentCachingResponseWrapper`** buffers everything written to it instead of sending it. After the chain returns, you can read the body with `getContentAsByteArray()`, and you **must** call `copyBodyToResponse()` to send it to the client.

```java title="PaymentAuditFilter.java"
public class PaymentAuditFilter extends OncePerRequestFilter {

    private static final int MAX_LOGGED = 10_000;   // bytes

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        var req = new ContentCachingRequestWrapper(request, MAX_LOGGED);
        var res = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(req, res);                 // controller reads req, writes res
        } finally {
            String in = new String(req.getContentAsByteArray(), StandardCharsets.UTF_8);
            String out = new String(res.getContentAsByteArray(), StandardCharsets.UTF_8);
            audit.info("{} {} status={} req={} res={}", request.getMethod(),
                    request.getRequestURI(), res.getStatus(), mask(in), mask(out));
            res.copyBodyToResponse();                 // without this the client gets nothing
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/payments");
    }
}
```

Walking through it: the request wrapper is constructed with a cache limit, so a 2 GB upload does not become a 2 GB byte array in memory. The controller reads the body through the wrapper, which caches it on the side. After the chain, the filter logs both bodies — masked, because payment payloads contain card data — and copies the buffered response to the real one.

Important consequences of this design:

- The cached request content is available only **after** downstream code reads it. Reading `getContentAsByteArray()` *before* `chain.doFilter` returns an empty array. If you need the body before the controller (for example to verify an HMAC signature of a webhook), write your own wrapper that reads the whole stream into a byte array up front and serves a fresh `ServletInputStream` over it for each `getInputStream()` call — with a size limit.
- If no one reads the body (a controller method without `@RequestBody`), there is nothing in the cache.
- `ContentCachingResponseWrapper` holds the whole response in memory and delays sending it, which breaks streaming responses and Server-Sent Events. Exclude such endpoints.
- With async requests, the response is written on a later dispatch; `copyBodyToResponse()` in the first dispatch's `finally` would send an empty body. Skip the wrapper for async requests or handle the async dispatch.

### Other uses of wrappers

Wrappers are a general tool. A request wrapper can add or normalise headers (`getHeader` overrides), expose a different remote address after validating a trusted proxy's `X-Forwarded-For` (Spring's `ForwardedHeaderFilter` does exactly this, see [[c4-proxy-forwarded-headers]]), or decompress a gzip request body. A response wrapper can count bytes written or add headers at the last moment. In every case, the filter controls what the rest of the application sees, which is why this is a filter-only capability.

> [!MISTAKE] Logging every body in production
> Request and response bodies contain passwords, tokens and personal data, and buffering them costs memory per request. Log bodies only for specific paths, cap their size, mask sensitive fields, and check that the log destination is allowed to hold that data.

## Controller Advice Binding Hooks {#c6-controller-advice-hooks}

Besides `@ExceptionHandler`, a `@ControllerAdvice` class can hold three more kinds of cross-cutting hook, and Spring MVC offers two body-processing interfaces that are registered the same way. Together these are the **controller advice binding hooks**: they customise how request data is bound to controller parameters and how response bodies are written, for many controllers at once. Each of them can also be declared inside a single controller, where it applies only to that controller.

### @InitBinder: customising data binding

**Data binding** is how Spring fills objects from request parameters: a `@ModelAttribute` form object, or values for `@RequestParam` and `@PathVariable` that need conversion. It is done by a **`WebDataBinder`**, created per request (and per bound object). An `@InitBinder` method is called with that binder before binding, so it can configure it:

```java title="BindingAdvice.java"
@ControllerAdvice
class BindingAdvice {

    @InitBinder
    void configure(WebDataBinder binder) {
        // Trim strings and turn "" into null for every form field and parameter.
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @InitBinder("signupForm")                 // only the model attribute with this name
    void signupFields(WebDataBinder binder) {
        binder.setAllowedFields("email", "password", "displayName");
    }
}
```

The first method makes `"  alice@example.com "` arrive as `alice@example.com` and an empty input as `null`, so `@NotNull` catches blank submissions. The second protects against **mass assignment**: if `SignupForm` also has an `isAdmin` field, a malicious request with `isAdmin=true` would otherwise bind it. An allow-list names the only fields that may be bound. (Spring 6.1 also added `setDeclarativeBinding(true)` and constructor binding to make this safer by design.)

`@InitBinder` applies to binding from request parameters, path variables and headers, **not to `@RequestBody`**, which is read by an `HttpMessageConverter` (Jackson) without the binder's editors or allowed fields. To trim strings in JSON bodies, configure Jackson instead (see [[c6-jackson-binding]]). The binder's validators (added with `binder.addValidators(...)`) do apply when a `@Valid @RequestBody` argument is validated, which is a convenient way to plug in a Spring `Validator` for cross-field rules.

### @ModelAttribute methods: common model data

An `@ModelAttribute` method in an advice runs **before every handler method** in scope and adds its return value to the model. It matters for server-rendered views — for example, adding the current user's display name to every page:

```java
@ControllerAdvice(annotations = Controller.class)
class LayoutAdvice {
    @ModelAttribute("currentUserName")
    String currentUserName(Principal principal) {
        return principal == null ? "Guest" : principal.getName();
    }
}
```

For REST controllers this is rarely useful and has a cost: the method runs on every request even when the endpoint ignores the model. Scope such advice with `annotations = Controller.class` or `basePackages` so it does not run for JSON endpoints.

### RequestBodyAdvice and ResponseBodyAdvice

These two interfaces hook into reading and writing bodies by message converters — the step filters see only as raw bytes and interceptors cannot touch at all. A bean annotated `@ControllerAdvice` that implements one of them is picked up automatically.

**`ResponseBodyAdvice<T>`** is called after a `@ResponseBody` or `ResponseEntity` method returns and **before** the converter writes the body, so it can still change the body and the headers:

```java title="ApiVersionHeaderAdvice.java"
@RestControllerAdvice
class ApiVersionHeaderAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        return returnType.getContainingClass().getPackageName().startsWith("com.acme.api");
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType,
                                  MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        response.getHeaders().add("X-Api-Version", "2026-11");
        return body;                       // could also wrap it in an envelope
    }
}
```

This solves the problem noted in the interceptor section: for REST endpoints, `postHandle` runs after the body is written, while `beforeBodyWrite` runs just before. It also runs for bodies returned by `@ExceptionHandler` methods, so headers added here appear on error responses too. Common uses are adding headers, wrapping responses in an envelope, and masking fields. Spring itself uses this mechanism for `@JsonView` support.

**`RequestBodyAdvice`** has `beforeBodyRead`, `afterBodyRead` and `handleEmptyBody` callbacks around `@RequestBody` deserialisation. `afterBodyRead` receives the deserialised object, which makes it a cleaner place than a filter to audit or normalise request payloads: no wrapper, no buffering, and the object is already typed. `beforeBodyRead` can replace the `HttpInputMessage` to decrypt or decompress the bytes first.

### Scope and order

All these hooks honour the advice's scoping attributes (`basePackages`, `assignableTypes`, `annotations`), and multiple advice beans are applied in `@Order` order. Global `@InitBinder` and `@ModelAttribute` methods from advice run **before** the ones declared in the controller itself, so a controller can override an advice's settings for its own case.

## Worked example: the four sprint features

Returning to the introduction, here is where each feature goes and why:

| Feature | Hook | Reason |
|---|---|---|
| Request ID on every log line | `RequestIdFilter extends OncePerRequestFilter`, order before security, registered for `REQUEST` and `ERROR` | Must cover every request, including rejected ones and the `/error` dispatch |
| Reject requests without a valid API key on `/api/*` | `ApiKeyFilter` via `FilterRegistrationBean` with `/api/*` (or a filter in Spring Security's chain) | Stops the request before any MVC work; does not need the handler |
| Time `/api/**` requests and log slow ones with the controller method name | `HandlerInterceptor` registered in `WebMvcConfigurer` | Needs the `HandlerMethod`; `afterCompletion` runs even on failure |
| Audit payment bodies | `PaymentAuditFilter` with content-caching wrappers, or `RequestBodyAdvice.afterBodyRead` plus `ResponseBodyAdvice` | Filter if raw bytes are required; advice if the typed objects are enough, which avoids buffering |

A request to `POST /api/payments` then goes: `RequestIdFilter` sets MDC → security / `ApiKeyFilter` checks the key → `PaymentAuditFilter` wraps request and response → `DispatcherServlet` maps to `PaymentController.create` → timing interceptor `preHandle` → Jackson reads the body through the caching wrapper → controller runs → `ResponseBodyAdvice` adds headers → Jackson writes into the response buffer → interceptor `afterCompletion` logs the duration → audit filter logs and copies the body to the client → `RequestIdFilter` clears MDC. These steps follow from the rules above; the Spring code in this lesson was not run here.

## In real systems

- **Spring Security is a filter chain inside one filter.** `DelegatingFilterProxy` → `FilterChainProxy` → a `SecurityFilterChain` of a dozen or more filters. Custom authentication belongs there (`http.addFilterBefore(...)`), not as a separate container filter, so it shares security's ordering and exception handling.
- **Observability is already a filter.** Boot's `ServerHttpObservationFilter` creates the `http.server.requests` metric and the server span; it runs near the top of the chain, so its duration includes your filters. Add tags with an `ObservationFilter` or `ServerRequestObservationConvention` rather than writing a timing filter.
- **WebFlux has different hooks.** Reactive applications have no servlet filters or `HandlerInterceptor`; they use `WebFilter` for both roles, and context is carried in Reactor's `Context` rather than thread-locals.
- **Gateways move some concerns out.** Rate limiting, TLS and API key checks often live in an API gateway or ingress; the application keeps the filters that need application knowledge.

## Trade-offs and alternatives

Filters are the most powerful and the least informed: they can do anything to the exchange but know nothing about handlers, and their exceptions bypass your error contract unless you write responses yourself. Interceptors are well-informed but limited — they cannot replace the request or read the body safely, and for REST endpoints only `preHandle` and `afterCompletion` are useful. AOP is the most general for business logic but works at the level of Java methods, with proxy limitations and no HTTP context. Controller advice hooks are the most specific, operating on typed data, and are the right choice whenever the concern is about the content of request or response bodies rather than the HTTP exchange.

The usual mistake is reaching for a filter by habit. If the concern needs the handler, use an interceptor; if it needs the typed body, use body advice; if it is not about HTTP at all, use AOP.

## Common mistakes

**Forgetting `chain.doFilter`.** A filter that returns without calling it (or writing a response) produces an empty `200` for every request. Check every branch.

**Not cleaning up thread-locals.** MDC values, security contexts or tenant IDs set in a filter or interceptor must be cleared in `finally` or `afterCompletion`; pooled threads otherwise leak them into later requests.

**Filter beans registered twice.** A `@Component` filter added to Spring Security also runs as a container filter. Disable its auto-registration.

**Expecting `postHandle` to modify REST responses.** The body is already written. Use `ResponseBodyAdvice`.

**Reading the body in a filter or interceptor without a wrapper.** The controller gets an empty stream. Use a caching wrapper, or body advice.

**Forgetting `copyBodyToResponse()`.** Clients receive empty bodies with correct status codes, which is hard to diagnose.

**Using `/**` in `addUrlPatterns`.** Servlet patterns do not support it; use `/api/*`. Conversely, `/api/*` in an interceptor pattern matches only one segment; use `/api/**`.

**Adding `@EnableWebMvc` to a Boot app.** It disables Boot's MVC auto-configuration.

## Interview perspective

**"What is the difference between a filter and an interceptor?"** A filter is a Servlet API component that wraps the whole request before `DispatcherServlet`, applies to all requests matching a URL pattern, and can wrap or replace request and response. An interceptor is a Spring MVC component around handler execution, knows the `HandlerMethod`, and is registered with path patterns through `WebMvcConfigurer`. Good answers add when to use each and mention AOP as the non-HTTP option.

**"Why use OncePerRequestFilter?"** Because one HTTP request can pass through the filter chain several times (async and error dispatches), and it guarantees one execution per request, with hooks to opt into async and error dispatches.

**"In what order do interceptor callbacks run, and what happens if `preHandle` returns false?"** `preHandle` in order, `postHandle`/`afterCompletion` in reverse; on `false`, remaining interceptors and the handler are skipped and `afterCompletion` runs only for interceptors that already passed.

**Follow-ups:** "How do you log a request body without breaking the controller?" (content-caching wrapper; content available after the chain; size limits). "Why doesn't my `@ExceptionHandler` catch an exception from a filter?" (filters run outside `DispatcherServlet`). "How do you control filter order relative to Spring Security?" (`@Order` or `FilterRegistrationBean.setOrder`, security at `-100`).

## Practice

1. Write `RequestIdFilter` and log a line from a controller; confirm the ID appears in the log and the response header. Then throw from a filter and observe the `/error` log lines with and without `ERROR` dispatch registration.
2. Register two interceptors with `order(1)` and `order(2)`, print in every callback, and reproduce the output of `ChainDemo` with a real application, including a `preHandle` that returns `false`.
3. Read the body in a filter without a wrapper and watch the controller fail; fix it with `ContentCachingRequestWrapper`.
4. Try adding a header in `postHandle` for a `@RestController` endpoint and check with `curl -i` that it is missing; move it to `ResponseBodyAdvice`.
5. Add `@InitBinder` with `setAllowedFields` to a form-binding endpoint and show that an extra parameter is ignored; then show it has no effect on a `@RequestBody` endpoint.

```quiz
Q: A filter wraps the request in `ContentCachingRequestWrapper` and logs `getContentAsByteArray()` before calling `chain.doFilter`. What is logged?
- [ ] The full request body
- [x] An empty array, because the wrapper caches bytes only as downstream code reads them
- [ ] The first 8 KB of the body
> The wrapper does not read the stream itself; it records bytes as the controller's message converter consumes them. Before the chain runs, nothing has been read. Log after `chain.doFilter` returns, or write a wrapper that eagerly buffers the body when you need it up front.
```

## Quick revision {#quick-revision}

- Order of a request: container filters → `DispatcherServlet` → `HandlerMapping` → interceptor `preHandle` → argument resolution (`@InitBinder`, `RequestBodyAdvice`) → controller → `ResponseBodyAdvice` + converter → `postHandle` → `afterCompletion` → filters unwind.
- Filter: `doFilter(req, res, chain)`; code before/after `chain.doFilter`; can short-circuit or wrap; sees every request; exceptions bypass `@ExceptionHandler`.
- `OncePerRequestFilter`: once per request across dispatches (`<name>.FILTERED` attribute); `doFilterInternal`, `shouldNotFilter`; skips async and error dispatches by default.
- Boot registers every `Filter` bean for `/*`, `REQUEST` dispatches, ordered by `@Order`; `FilterRegistrationBean` sets URL patterns (servlet syntax), order, dispatcher types, `setEnabled(false)`.
- Built-in orders: character encoding at highest precedence, Spring Security at `-100`, unordered filters last.
- `HandlerInterceptor`: `preHandle` (return `false` stops), `postHandle` (not on exception, too late for REST bodies), `afterCompletion` (always for passed interceptors; `ex` null if resolved); reverse order on the way out.
- `WebMvcConfigurer`: `addInterceptors` with `PathPattern` (`/**`), CORS, formatters, argument resolvers, `extendMessageConverters`; never `@EnableWebMvc` in Boot.
- Filter = raw HTTP, everything; interceptor = needs handler; AOP = business methods, no HTTP; advice = binding and typed bodies.
- `ContentCachingRequestWrapper` caches as read (content after chain); `ContentCachingResponseWrapper` buffers, must `copyBodyToResponse()`; set limits, mask, avoid streaming endpoints.
- Advice hooks: `@InitBinder` (editors, allowed fields; not for `@RequestBody`), `@ModelAttribute` (runs before every handler), `RequestBodyAdvice`, `ResponseBodyAdvice` (change body and headers before writing).

## Key takeaways {#key-takeaways}

- Spring MVC offers hooks at several depths; choose by what the concern needs to see — the raw exchange, the handler, typed bodies, or business method calls.
- Filters wrap everything at the servlet level and nest like a call stack; extend `OncePerRequestFilter` and be explicit about registration, order and dispatcher types.
- Interceptors know which controller method will run; their callback rules (reverse order, `afterCompletion` only for passed interceptors, `null` exception when resolved) explain most surprises.
- Request bodies can be read once; content-caching wrappers make logging possible at a memory cost and with timing rules.
- `WebMvcConfigurer` customises Boot's MVC setup without replacing it, and controller advice hooks shape binding and body writing across controllers.
