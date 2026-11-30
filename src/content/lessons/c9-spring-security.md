---
summary: Spring Security protects a Spring Boot 3 application with an ordered chain of servlet filters that run before any controller. You will learn how a request travels through that chain, where the current user is stored, how to write and place your own filters, how to keep the user visible on other threads, and how to validate JWT access tokens as an OAuth2 resource server.
difficulty: intermediate
minutes: 70
objectives:
  - Trace an HTTP request through DelegatingFilterProxy, FilterChainProxy and a SecurityFilterChain to the controller
  - Write a SecurityFilterChain bean for a stateless JSON API and justify each setting
  - Implement a custom OncePerRequestFilter and place it correctly in the chain
  - Explain how SecurityContextHolder stores the current user and debug context loss on async threads
  - Configure multiple filter chains and a JWT resource server, including authority mapping
---

## Introduction

Every request that reaches a backend raises two questions before any business logic should run: **who is calling** (authentication) and **are they allowed to do this** (authorization). You could answer them by hand in each controller method — read a header, check a token, look up roles — but then every new endpoint is a fresh chance to forget a check, to check in the wrong order, or to leak a stack trace on failure. Security bugs rarely come from one clever attack; they come from one forgotten line.

**Spring Security** is the framework that answers both questions in one place for Spring applications. It plugs into the servlet container as a chain of **filters** — small objects that see the request before your controller does and may stop it, change it, or let it continue. Some filters authenticate (read a session cookie, a username and password, or a bearer token), some write protective response headers, one checks Cross-Site Request Forgery (CSRF) tokens, and the last one decides whether the authenticated user may reach the URL. By the time your `@RestController` method runs, the request has already been accepted, and the current user is available from a well-known holder.

This lesson covers Spring Security 6 as shipped with Spring Boot 3. The configuration style changed substantially from Spring Security 5 (no more `WebSecurityConfigurerAdapter`, no more `antMatchers`), so code from older tutorials often does not compile. The same ideas reappear in every Spring backend you will work on: securing a REST API with JWTs, locking down Actuator endpoints, adding an API-key filter, or debugging why `SecurityContextHolder.getContext().getAuthentication()` returns `null` inside an `@Async` method.

## Before you start

- **Servlets and the request lifecycle** — what a servlet filter is and how `DispatcherServlet` hands requests to controllers. See [[c6-servlet-foundations]] and [[c6-dispatcherservlet]].
- **Authentication vs authorization** — the difference between proving identity and granting access. See [[c9-authentication]] and [[c9-authz-after-authn]].
- **JWTs** — header, payload, signature and claims, for the resource-server section. See [[c9-jwt]].
- **ThreadLocal** — for understanding where the current user lives. See [[c3-threadlocal]].

## The intuition

Picture the entrance to an office building. A visitor passes a sequence of checkpoints: a doorman who stamps the time, a desk that checks an ID badge or issues a visitor pass, a scanner, and finally a guard at each floor who checks whether the badge opens that floor. Each checkpoint does one job and either waves the visitor on or turns them away. The visitor's badge, once issued, travels with them; later checkpoints read it rather than re-checking ID.

Spring Security works the same way. The checkpoints are filters, run in a fixed order. The badge is an `Authentication` object, held in a `SecurityContext` that later filters and your code can read. The floor guard is the `AuthorizationFilter`, the last filter before your controller.

The analogy stops in one place: in a building, the checkpoint sequence is the same for every visitor. Spring Security can hold *several* chains and pick one per request based on the URL, so `/actuator/**` and `/api/**` can pass through completely different checkpoints. That is covered in [[c9-multiple-filter-chains]].

## How a request reaches Spring Security

The servlet container (Tomcat, by default, in Boot) knows nothing about Spring beans. It only runs `jakarta.servlet.Filter` instances registered with it. Spring Security bridges that gap in three layers:

1. **`DelegatingFilterProxy`** is a plain servlet filter registered with Tomcat under the name `springSecurityFilterChain`. It does no security work; it looks up a Spring bean with that name and forwards every request to it. This lets the real filters be Spring beans with dependency injection, created after the container starts.
2. **`FilterChainProxy`** is that bean. It holds a list of `SecurityFilterChain` objects and, for each request, picks the **first** chain whose request matcher matches. It also does housekeeping that must happen for every request, such as rejecting malformed URLs through its `HttpFirewall` and clearing the security context when the request ends.
3. **`SecurityFilterChain`** is one ordered list of security filters plus a matcher saying which requests it handles. You define these as beans.

```mermaid title="From Tomcat to your controller"
flowchart LR
  T["Tomcat filter chain"] --> D["DelegatingFilterProxy"]
  D --> F["FilterChainProxy"]
  F -->|"first matching chain"| S["SecurityFilterChain: ordered filters"]
  S --> R["rest of servlet filters"]
  R --> DS["DispatcherServlet"]
  DS --> C["@RestController"]
```

The important consequence: **security runs before Spring MVC**. A request rejected by a security filter never reaches `DispatcherServlet`, so your `@ControllerAdvice` exception handlers never see it. Security errors are rendered by security components (`AuthenticationEntryPoint` for 401, `AccessDeniedHandler` for 403), not by your MVC error handling.

## SecurityFilterChain Beans {#c9-security-filter-chain}

A **`SecurityFilterChain` bean** is how you tell Spring Security which filters to run, in what configuration, for which requests. You build it with the `HttpSecurity` builder that Spring injects into your `@Bean` method; each method on the builder (`csrf`, `sessionManagement`, `oauth2ResourceServer`, `authorizeHttpRequests`) adds or configures one or more filters. Calling `build()` produces the immutable chain.

### What happens if you define nothing

Add `spring-boot-starter-security` to a Boot 3 project and do nothing else, and Boot's auto-configuration creates a default chain: every request requires authentication, form login and HTTP Basic are enabled, and a single in-memory user named `user` is created with a random password printed at startup ("Using generated security password: …"). The moment you declare your own `SecurityFilterChain` bean, that default chain backs off. This is why adding the starter "suddenly breaks" an application with 401s — it is secure by default, which is the right default.

### A chain for a stateless JSON API

```java title="SecurityConfig.java"
import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
            // Bearer tokens are not sent automatically by browsers, so CSRF does not apply.
            .csrf(csrf -> csrf.disable())
            // Never create an HttpSession; each request carries its own credentials.
            .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
            // Adds BearerTokenAuthenticationFilter and a JWT decoder.
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .build();
    }
}
```

This is a configuration fragment, not a runnable program: it needs a Spring Boot 3 application with `spring-boot-starter-security` and `spring-boot-starter-oauth2-resource-server`, plus the issuer settings described in [[c9-resource-server-jwt]].

Read it top to bottom as decisions:

- **`csrf(csrf -> csrf.disable())`** is safe *only* because authentication comes from an `Authorization: Bearer …` header that JavaScript must attach deliberately. CSRF attacks exploit credentials the browser attaches automatically, such as cookies. A cookie-session application must keep CSRF protection on; see [[c9-csrf-disable-stateless]].
- **`STATELESS`** tells Spring Security never to create or use an `HttpSession` for storing the security context. Each request must authenticate itself.
- **`oauth2ResourceServer(...jwt...)`** adds the filter that reads bearer tokens and validates them as JWTs.
- **`authorizeHttpRequests`** configures the `AuthorizationFilter`. Rules are evaluated **in the order written, first match wins**, so specific rules must come before general ones. `anyRequest().authenticated()` at the end is a **default-deny** catch-all: any URL nobody thought about still requires a logged-in user.

> [!WARNING] Rule order is evaluated top to bottom
> If `anyRequest().authenticated()` were placed first, Spring Security 6 refuses to start, because no rule after `anyRequest()` could ever match. Less obviously, writing `.requestMatchers("/admin/**").authenticated()` before `.requestMatchers("/admin/**").hasRole("ADMIN")` silently lets every logged-in user into admin pages: the first rule matches and the second is never reached.

### The filters inside a chain

You do not add security filters by class name; the DSL methods add them. Spring Security keeps them in a fixed relative order regardless of the order you call the builder methods. A simplified view of the order in 6.x, for the filters you will meet most:

| Filter | Job |
|---|---|
| `SecurityContextHolderFilter` | Loads any saved `SecurityContext` (for example from the session) into `SecurityContextHolder` |
| `HeaderWriterFilter` | Adds security headers such as `X-Content-Type-Options`, `Cache-Control`, `X-Frame-Options` |
| `CorsFilter` | Answers CORS preflight requests when `cors()` is configured |
| `CsrfFilter` | Rejects state-changing requests without a valid CSRF token |
| `LogoutFilter` | Handles the logout URL |
| `UsernamePasswordAuthenticationFilter` | Processes form-login POSTs |
| `BearerTokenAuthenticationFilter` | Reads `Authorization: Bearer` and authenticates the token |
| `BasicAuthenticationFilter` | Reads `Authorization: Basic` |
| `AnonymousAuthenticationFilter` | If nobody authenticated, inserts an anonymous `Authentication` |
| `ExceptionTranslationFilter` | Turns security exceptions thrown later into 401 or 403 responses |
| `AuthorizationFilter` | Decides whether the current `Authentication` may access this request |

Two of these are easy to misunderstand. The **anonymous filter** means the context is never truly empty by the time authorization runs: an unauthenticated user is an `AnonymousAuthenticationToken` with the principal `"anonymousUser"`. And **`ExceptionTranslationFilter` sits before `AuthorizationFilter`** so that it can catch the `AccessDeniedException` thrown there: if the user is anonymous, it starts authentication (a 401, or a redirect to the login page); if the user is authenticated, it returns 403. You can see the full list for your own app at startup by setting `logging.level.org.springframework.security=DEBUG`, which logs every filter and, per request, which ones ran.

### Seeing the mechanism without Spring

The behaviour of a filter chain — each filter either calls the next or stops — is easy to model in plain Java. This program imitates the authentication, anonymous and authorization filters:

```java title="FilterChainDemo.java"
import java.util.*;

public class FilterChainDemo {
    record Request(String path, String authHeader) {}

    interface Filter { void doFilter(Request req, Chain chain); }

    // Like Servlet's FilterChain: each filter decides whether to call the next one.
    static final class Chain {
        private final List<Filter> filters;
        private int position = 0;
        String user;                      // plays the role of the SecurityContext
        Chain(List<Filter> filters) { this.filters = filters; }
        void next(Request req) {
            if (position < filters.size()) filters.get(position++).doFilter(req, this);
            else System.out.println("  controller runs for " + user);
        }
    }

    static Filter authentication = (req, chain) -> {
        if ("Bearer good-token".equals(req.authHeader())) chain.user = "alice";
        else if (req.authHeader() != null) {
            System.out.println("  401 Unauthorized (bad token)");
            return;                       // short-circuit: later filters never run
        }
        chain.next(req);
    };

    static Filter anonymous = (req, chain) -> {
        if (chain.user == null) chain.user = "anonymousUser";
        chain.next(req);
    };

    static Filter authorization = (req, chain) -> {
        boolean isPublic = req.path().equals("/health");
        if (!isPublic && chain.user.equals("anonymousUser")) {
            System.out.println("  401 Unauthorized (login required)");
            return;
        }
        chain.next(req);
    };

    public static void main(String[] args) {
        List<Request> requests = List.of(
            new Request("/health", null),
            new Request("/orders", null),
            new Request("/orders", "Bearer bad"),
            new Request("/orders", "Bearer good-token"));
        for (Request r : requests) {
            System.out.println(r.path() + " auth=" + r.authHeader());
            new Chain(List.of(authentication, anonymous, authorization)).next(r);
        }
    }
}
```

```output
/health auth=null
  controller runs for anonymousUser
/orders auth=null
  401 Unauthorized (login required)
/orders auth=Bearer bad
  401 Unauthorized (bad token)
/orders auth=Bearer good-token
  controller runs for alice
```

Notice three real behaviours. A request with **no** credentials is not rejected by the authentication filter; it becomes anonymous and the authorization filter decides. A request with **bad** credentials is rejected immediately — Spring's `BearerTokenAuthenticationFilter` does the same, returning 401 even for a public URL, because a client sending an invalid token has a bug worth surfacing. And the public `/health` path is reached by an anonymous user because the authorization rule permits it, not because authentication was skipped.

### authorizeHttpRequests in Spring Security 6

`authorizeHttpRequests` replaced the older `authorizeRequests`. It is backed by `AuthorizationManager` (the older `AccessDecisionManager` and voters are deprecated) and, importantly, it applies to **every dispatch type** by default in 6.x — including `ERROR` and `FORWARD` dispatches. A common surprise: an unauthenticated request to a missing URL gets a 401 rather than a 404, because Boot's `/error` page is itself protected. If you want error pages visible, add `.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()` or permit `/error`.

`requestMatchers(String)` replaced `antMatchers` and `mvcMatchers`, which were removed in 6.0. When Spring MVC is on the classpath, string patterns are matched the way MVC matches them, so `/admin` and `/admin/` are treated consistently with how controllers resolve them.

## OncePerRequestFilter {#c9-once-per-request-filter}

**`OncePerRequestFilter`** is a Spring base class for writing your own servlet filter that is guaranteed to run at most once per request, even when the request is internally forwarded or dispatched again. You extend it and implement `doFilterInternal` instead of `doFilter`. It is the standard starting point for custom security filters: API-key authentication, attaching a correlation ID, tenant resolution, or rejecting requests from a blocked client.

### Why "once" needs guaranteeing

A single HTTP request can pass through the servlet filter chain more than once. When a controller forwards to another path, when an error triggers Boot's `/error` page (an `ERROR` dispatch), or when an async request resumes on a new thread (an `ASYNC` dispatch), the container runs the filter chain again for the same request object. A filter that authenticates an API key and writes an audit record would then do it twice, and a filter that counts requests for rate limiting would charge the client double.

`OncePerRequestFilter` solves this by setting a request attribute (named after the filter, ending in `.FILTERED`) the first time it runs, and skipping itself when it sees that attribute on a later dispatch. It also offers hooks: `shouldNotFilter(request)` to skip certain paths, `shouldNotFilterAsyncDispatch()` (default `true`, so it does not rerun when async processing resumes), and `shouldNotFilterErrorDispatch()` (default `false`).

### An API-key filter

```java title="ApiKeyFilter.java"
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class ApiKeyFilter extends OncePerRequestFilter {
    private final byte[] expectedKey;

    public ApiKeyFilter(String expectedKey) {
        this.expectedKey = expectedKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String key = request.getHeader("X-Api-Key");
        if (key == null) {
            chain.doFilter(request, response);   // let authorization decide
            return;
        }
        // Constant-time comparison so response timing does not leak the key.
        if (!MessageDigest.isEqual(expectedKey, key.getBytes(StandardCharsets.UTF_8))) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;                              // stop: do not call the chain
        }
        var auth = UsernamePasswordAuthenticationToken.authenticated(
            "batch-service", null, List.of(new SimpleGrantedAuthority("ROLE_SERVICE")));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
```

This fragment needs Spring Security on the classpath. Walk through it in order. `shouldNotFilter` limits the filter to `/internal/**`, so ordinary traffic pays nothing. A missing header is **not** an error here; the filter passes the request on and lets `AuthorizationFilter` reject it if the URL needs a user. That keeps "who are you" and "may you" in separate places. A wrong key is rejected immediately. A correct key produces an authenticated token (the static factory `authenticated(...)` marks it as already verified) with an authority, stored in a *fresh* `SecurityContext` — the reason for creating a new context rather than mutating the existing one is explained in [[c9-security-context-holder]]. Finally, `chain.doFilter` lets the request continue. Forgetting that last call is a classic bug: the request silently ends with an empty 200 response.

### Placing the filter in the chain

A custom filter only makes sense at a specific position. An authentication filter must run *after* the context is loaded and *before* authorization. You place it relative to a known filter:

```java title="SecurityConfig.java (excerpt)"
http.addFilterBefore(new ApiKeyFilter(apiKey), BearerTokenAuthenticationFilter.class);
```

`addFilterBefore`, `addFilterAfter` and `addFilterAt` take an existing filter class as the anchor. Placing it before the bearer-token filter means API-key clients are authenticated before Spring tries to treat them as JWT clients, and both happen before the anonymous and authorization filters.

> [!MISTAKE] Annotating a security filter with @Component
> Spring Boot automatically registers every `Filter` bean with the servlet container. If your security filter is a `@Component` *and* you add it with `addFilterBefore`, it is registered twice: once in Tomcat's own chain (outside Spring Security, at an order you did not choose) and once inside the security chain. Because `OncePerRequestFilter` skips its second run, whichever position comes first wins — often the container one, where it may run before the security context is set up or for URLs you meant to exclude. Either create the filter with `new` inside the configuration, as above, or keep it a bean and disable the container registration with a `FilterRegistrationBean` whose `setEnabled(false)` is called.

## SecurityContextHolder {#c9-security-context-holder}

**`SecurityContextHolder`** is the static class through which any code finds the user of the current request. It holds a `SecurityContext`, which holds an `Authentication`. The `Authentication` carries three things you will use constantly: the **principal** (who — a `UserDetails`, a `Jwt`, or a username), the **authorities** (what they may do — a collection of `GrantedAuthority` such as `ROLE_ADMIN` or `SCOPE_orders.read`), and `isAuthenticated()`. Credentials such as passwords are usually erased after login.

```java title="Reading the current user"
Authentication auth = SecurityContextHolder.getContext().getAuthentication();
String name = auth.getName();
boolean admin = auth.getAuthorities().stream()
    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
```

In a controller you rarely need the static call: Spring MVC can inject the current user with a parameter of type `Authentication`, `Principal`, or with `@AuthenticationPrincipal Jwt jwt`. Those are easier to test, because a test can pass the value in.

### Where the context lives: a ThreadLocal

By default, `SecurityContextHolder` stores the context in a **`ThreadLocal`** — a variable that holds a separate value per thread. This works because a servlet container serves each request on one thread from start to finish (in the classic, non-async model): the authentication filter sets the context on that thread, the controller and services read it on the same thread, and nobody has to pass the user as a method parameter through ten layers.

The ThreadLocal has two consequences you must design around:

- **It must be cleared when the request ends.** Tomcat reuses threads from a pool. If the context were left behind, the next request on that thread — from a different user — would start out authenticated as the previous one. `FilterChainProxy` clears the holder in a `finally` block after every request; this is one reason security must go through the framework rather than ad-hoc filters that set a context and forget to clean up.
- **It does not follow work to other threads.** Code that runs on another thread sees an empty context. That is the subject of the next section.

The storage strategy is configurable: `MODE_THREADLOCAL` (default), `MODE_INHERITABLETHREADLOCAL` (child threads created by the request thread copy the value at creation time), and `MODE_GLOBAL` (one context for the whole JVM, for desktop apps). Inheritable mode looks like a fix for async code, but thread pools create their threads once, long before any particular request, so pooled tasks still inherit nothing useful — or worse, whatever was set when the pool thread was first created.

### Setting a context safely

When you authenticate manually (in a custom filter or a test), create a new context rather than mutating the existing one:

```java title="Correct way to set the user"
SecurityContext context = SecurityContextHolder.createEmptyContext();
context.setAuthentication(authentication);
SecurityContextHolder.setContext(context);
```

`SecurityContextHolder.getContext().setAuthentication(...)` looks equivalent, but the object returned by `getContext()` may be shared — for example, the same context instance can be referenced from an HTTP session that concurrent requests from the same user are reading. Mutating it changes the user for those other requests too.

### Saving the context between requests

In a session-based application, the user logs in once and later requests are recognised by their session cookie. The component that loads the context at the start of a request is `SecurityContextHolderFilter`, backed by a `SecurityContextRepository` (by default it can read from the `HttpSession`). In Spring Security 6 the context is **no longer saved automatically** at the end of the request; code that authenticates someone must save it explicitly through the repository. The built-in form login does this for you. A hand-written login endpoint that only calls `SecurityContextHolder.setContext(...)` will appear to work for that one request and then forget the user on the next — a frequent upgrade bug from Spring Security 5. With `STATELESS`, nothing is saved at all, which is what a bearer-token API wants.

## Security Context Across Async & Reactive Threads {#c9-async-security-context}

Because the default `SecurityContextHolder` strategy stores the user in a **ThreadLocal**, the security context belongs to the thread that handled the request. When you hand work to another thread — an `@Async` method, a `CompletableFuture.supplyAsync`, a task submitted to an `ExecutorService`, a scheduled job — that thread has its own, empty ThreadLocal. Code there that calls `SecurityContextHolder.getContext().getAuthentication()` gets `null`, and method security (`@PreAuthorize`) on that thread denies access or throws `AuthenticationCredentialsNotFoundException`. This section explains how to carry the context across that boundary, and why reactive code uses a different mechanism entirely.

### The failure, reproduced

This plain-Java program uses a `ThreadLocal` exactly the way `SecurityContextHolder` does, and shows both the failure and the fix Spring uses:

```java title="ContextLoss.java"
import java.util.concurrent.*;

public class ContextLoss {
    // A stand-in for SecurityContextHolder's default ThreadLocal strategy.
    static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    static String whoAmI() {
        String user = CURRENT_USER.get();
        return user == null ? "anonymous" : user;
    }

    // What DelegatingSecurityContextRunnable does: capture now, restore later.
    static Runnable withContext(Runnable task) {
        String captured = CURRENT_USER.get();
        return () -> {
            String previous = CURRENT_USER.get();
            CURRENT_USER.set(captured);
            try {
                task.run();
            } finally {
                // Pool threads are reused, so leaving the value behind leaks it.
                if (previous == null) CURRENT_USER.remove();
                else CURRENT_USER.set(previous);
            }
        };
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CURRENT_USER.set("alice");
        System.out.println("request thread: " + whoAmI());

        pool.submit(() -> System.out.println("plain task:     " + whoAmI())).get();
        pool.submit(withContext(() -> System.out.println("wrapped task:   " + whoAmI()))).get();
        pool.submit(() -> System.out.println("next task:      " + whoAmI())).get();

        CURRENT_USER.remove();
        pool.shutdown();
    }
}
```

```output
request thread: alice
plain task:     anonymous
wrapped task:   alice
next task:      anonymous
```

The plain task runs on the pool thread and sees nothing. The wrapped task works because `withContext` **captures** the value on the submitting thread at submission time, then **installs** it on the worker thread just before running and **restores** the previous value afterwards. The last line proves the cleanup matters: the same pool thread runs the next task and correctly sees no user. Without the `finally`, that unrelated task would run as alice — a privilege leak that is far worse than a missing user.

### Spring's wrappers

Spring Security ships this pattern ready-made:

| Type | Wraps |
|---|---|
| `DelegatingSecurityContextRunnable` / `DelegatingSecurityContextCallable` | A single task |
| `DelegatingSecurityContextExecutor` / `DelegatingSecurityContextExecutorService` | Any `Executor`, wrapping every submitted task |
| `DelegatingSecurityContextAsyncTaskExecutor` | A Spring `AsyncTaskExecutor`, suitable for `@Async` |

For `@Async`, the clean solution is to define the executor once:

```java title="AsyncConfig.java (excerpt)"
@Bean(name = "taskExecutor")
Executor taskExecutor() {
    ThreadPoolTaskExecutor delegate = new ThreadPoolTaskExecutor();
    delegate.setCorePoolSize(8);
    delegate.initialize();
    return new DelegatingSecurityContextAsyncTaskExecutor(delegate);
}
```

Every `@Async` method using that executor now sees the caller's context. For `CompletableFuture.supplyAsync(supplier, executor)`, pass a `DelegatingSecurityContextExecutor` as the executor. Never use the overload without an executor for security-sensitive work: it runs on the shared `ForkJoinPool.commonPool()`, which you cannot wrap.

Spring MVC's own async return types are handled for you. When a controller returns a `Callable`, the `WebAsyncManagerIntegrationFilter` (first in the chain) arranges for the context to be propagated to the thread that runs it. `DeferredResult` completed from your own threads is not covered — the code completing it must already have the context if it needs one.

> [!IMPORTANT] Propagate the identity, then re-check authorization
> Copying the context answers "who asked for this work". It does not make background work safe by itself. A job that runs minutes later should not rely on a captured context whose token may have expired or whose user may have been disabled; for long-running or scheduled work, pass the user id explicitly and run as a dedicated service identity with its own permissions.

### Virtual threads

Virtual threads (Java 21; see [[c3-virtual-threads]]) do not change the rule. Each virtual thread has its own ThreadLocal values, and the request's virtual thread carries the context just as a platform thread would. A *new* virtual thread you start from the request still starts empty, so the same wrappers apply. Because virtual threads are cheap and not pooled, the leak-to-next-task risk mostly disappears, but the missing-context problem does not.

### Reactive applications: no ThreadLocal at all

In Spring WebFlux, a single request may hop between several event-loop threads, and one thread interleaves many requests. A ThreadLocal would be wrong most of the time. Reactive Spring Security therefore uses **`ReactiveSecurityContextHolder`**, which stores the context in the **Reactor `Context`** — data attached to the subscription of a reactive pipeline rather than to a thread. You read it as part of the pipeline:

```java title="Reading the user in WebFlux"
Mono<String> name = ReactiveSecurityContextHolder.getContext()
    .map(ctx -> ctx.getAuthentication().getName());
```

Calling the servlet `SecurityContextHolder` from WebFlux code returns nothing useful, and blocking calls such as `.block()` to escape the pipeline lose the Reactor context. The configuration side differs too: WebFlux uses a `SecurityWebFilterChain` bean built from `ServerHttpSecurity`, not `SecurityFilterChain`. See [[c6-webmvc-vs-webflux]] for the broader model.

## Multiple Filter Chains & Request Matchers {#c9-multiple-filter-chains}

An application can declare **several `SecurityFilterChain` beans**, each responsible for a different set of URLs. `FilterChainProxy` tries them in order and uses the **first** whose request matcher matches the request; the rest are ignored for that request. This lets one application have genuinely different security models side by side: stateless JWT authentication for `/api/**`, form login with sessions and CSRF for an `/admin/**` web console, and HTTP Basic for Actuator endpoints scraped by a monitoring system.

### Two different kinds of matcher

Beginners often confuse two methods with similar names:

- **`securityMatcher(...)`** decides *whether this chain handles the request at all*. It is on `HttpSecurity` and applies to the chain as a whole.
- **`requestMatchers(...)` inside `authorizeHttpRequests`** decides *which authorization rule applies* once the chain has been chosen.

A chain without `securityMatcher` matches every request. So exactly one chain — the last one — should be the catch-all, and every other chain must have a `securityMatcher` and a higher priority set with `@Order` (lower numbers run first).

```java title="SecurityConfig.java with three chains"
@Configuration
public class SecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain actuator(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/actuator/**")
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .anyRequest().hasRole("OPS"))
            .httpBasic(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
            .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/api/**")
            .csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
            .authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        // No securityMatcher: this is the catch-all for everything else.
        return http
            .formLogin(Customizer.withDefaults())
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/css/**").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .build();
    }
}
```

Trace three requests. `GET /actuator/prometheus` matches chain 1; the user needs `ROLE_OPS` via HTTP Basic. `POST /api/orders` skips chain 1, matches chain 2, and is authenticated by JWT with no CSRF check. `POST /admin/users` matches neither specific chain, falls to chain 3, gets a session, a login form, and CSRF protection — exactly right for a browser console.

```mermaid title="FilterChainProxy picks the first matching chain"
flowchart TD
  R["Incoming request"] --> A{"matches /actuator/** ?"}
  A -->|yes| C1["Chain 1: Basic auth, OPS role"]
  A -->|no| B{"matches /api/** ?"}
  B -->|yes| C2["Chain 2: JWT, stateless, no CSRF"]
  B -->|no| C3["Chain 3: form login, sessions, CSRF"]
```

### Mistakes that create holes

The danger with multiple chains is that a request lands in a chain you did not expect, and that chain's rules are weaker. Three patterns cause it:

- **Missing `@Order`**: bean order becomes undefined. If the catch-all happens to be tried first, it handles everything, and the specific chains never run. Spring Security detects two catch-all chains (both matching any request) and fails at startup, but it cannot know which specific chain you meant to come first.
- **Path mismatch**: `securityMatcher("/api/**")` but the controller is mapped at `/v1/orders`. The request falls to the catch-all, which may use form login and redirect a JSON client to an HTML page — or, if the catch-all says `permitAll()`, allow it with no authentication at all.
- **Copying rules between chains**: each chain is independent. A `permitAll` in chain 2 does not affect chain 3, and a `hasRole("ADMIN")` in chain 3 does not protect `/api/admin/**` in chain 2.

Test this with integration tests that send a request to one representative URL of each chain and assert the status code for anonymous, wrong-role and right-role callers. Debug logging (`org.springframework.security=DEBUG`) prints which chain was selected for each request.

### Ignoring requests completely

`WebSecurityCustomizer` with `web.ignoring().requestMatchers(...)` removes paths from Spring Security entirely: no headers, no context, no protection. Spring Security logs a warning when you use it. For static resources, prefer `permitAll()` in a chain; the request still gets security headers, and nothing is silently unprotected if someone later serves dynamic content under that path.

## OAuth2 Resource Server JWT {#c9-resource-server-jwt}

An **OAuth2 resource server** is an API that accepts access tokens issued by a separate **authorization server** (Keycloak, Okta, Auth0, Microsoft Entra ID, Spring Authorization Server) and uses them to decide what the caller may do. The API never sees the user's password. In the common setup the access token is a **JWT** (JSON Web Token): a signed, base64url-encoded set of claims (`sub`, `iss`, `aud`, `exp`, `scope`). The resource server's job is to verify the signature, check the claims, and turn the token into an `Authentication` with authorities. Spring Security does all of this with `oauth2ResourceServer(o -> o.jwt(...))`. For OAuth2 roles and flows, see [[c9-oauth2]] and [[c9-access-tokens]].

Do not confuse this with **OAuth2 login** (`oauth2Login()`), which makes your application a *client* that redirects a browser to the authorization server to log a user in. A resource server only validates tokens that arrive in requests.

### Configuration

With `spring-boot-starter-oauth2-resource-server` on the classpath:

```yaml title="application.yml"
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://auth.example.com/realms/shop
          audiences: orders-api
```

With `issuer-uri`, Boot fetches the issuer's discovery document (`/.well-known/openid-configuration`, or the OAuth metadata endpoint) to find the **JWKS** URL — the endpoint publishing the authorization server's public signing keys. Discovery happens lazily on first use in recent Boot versions, but the issuer must be reachable then. Alternatively set `jwk-set-uri` directly to avoid discovery. The `audiences` property (Boot 3.x) adds an audience check.

### What happens on each request

```mermaid title="Bearer token validation"
sequenceDiagram
  participant C as Client
  participant F as BearerTokenAuthenticationFilter
  participant D as JwtDecoder
  participant K as JWKS endpoint
  participant A as AuthorizationFilter
  C->>F: GET /api/orders, Authorization Bearer token
  F->>D: decode(token)
  D->>K: fetch public keys (cached)
  K-->>D: keys
  D-->>F: verified Jwt
  F->>A: Authentication with SCOPE_ authorities
  A-->>C: 200, or 403 if scope missing
```

Step by step:

1. `BearerTokenAuthenticationFilter` extracts the token from the `Authorization: Bearer` header. No header means no authentication attempt; the request continues as anonymous.
2. The `NimbusJwtDecoder` parses the token, picks the key matching the token's `kid` header from the cached JWKS, and **verifies the signature**. Only the algorithms configured for the decoder (RS256 by default) are accepted, which blocks `alg: none` and algorithm-confusion tricks; see [[c9-jwt-signature-alg]].
3. Validators check claims: `exp` and `nbf` with a default clock skew of 60 seconds, `iss` equal to the configured issuer when `issuer-uri` is used, and `aud` when audiences are configured.
4. The `JwtAuthenticationConverter` builds a `JwtAuthenticationToken`. By default it reads the `scope` or `scp` claim and turns each scope into an authority with the prefix `SCOPE_` — a token with `"scope": "orders.read orders.write"` yields `SCOPE_orders.read` and `SCOPE_orders.write`.
5. Authorization rules run against those authorities.

On failure the responses follow RFC 6750. An invalid, expired or wrongly signed token gets **401** with `WWW-Authenticate: Bearer error="invalid_token", …`. A valid token without the needed authority gets **403**. No database call happened in either case: validation is local cryptography plus a cached key set, which is why JWT resource servers scale well — and why a JWT stays usable until it expires even if the user is disabled, unless you add revocation (see [[c9-token-revocation]] and [[c9-jwt-vs-opaque]]).

> [!WARNING] Audience is not checked unless you ask
> Without an audience check, a token your authorization server issued for a *different* API (say, a low-trust analytics service) is accepted by this one as long as the signature and issuer match. Configure `audiences`, or add a `JwtClaimValidator` for `aud`, so each API accepts only tokens minted for it. See [[c9-token-audience-binding]].

### Mapping roles instead of scopes

Many authorization servers put roles in a custom claim, such as `roles` or Keycloak's nested `realm_access.roles`. To use `hasRole("ADMIN")`, map that claim to `ROLE_`-prefixed authorities:

```java title="JwtAuthConfig.java (excerpt)"
@Bean
JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
    roles.setAuthoritiesClaimName("roles");   // read the "roles" claim, not "scope"
    roles.setAuthorityPrefix("ROLE_");        // so hasRole("ADMIN") matches "ADMIN"

    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(roles);
    converter.setPrincipalClaimName("preferred_username");
    return converter;
}
```

Boot picks up a `JwtAuthenticationConverter` bean automatically. A nested claim like Keycloak's needs a small custom `Converter<Jwt, Collection<GrantedAuthority>>` that reads the map. In controllers, `@AuthenticationPrincipal Jwt jwt` gives direct access to claims such as `jwt.getSubject()`. How roles, authorities and scopes relate is taught in [[c9-roles-authorities-scopes]].

### Failure behaviour

If the JWKS endpoint is unreachable, tokens signed with a key not yet in the cache cannot be verified, and requests fail with 401. That is **fail-closed** behaviour, the correct default (see [[c9-fail-closed]]), but it makes the authorization server a dependency: alert on JWKS fetch failures, and keep the key cache warm so key rotation does not coincide with an outage.

## In real systems

A typical production Spring Boot service has two or three chains: Actuator with health public and everything else restricted to an operations role or a separate management port; the main API as a JWT resource server; occasionally an internal path protected by mutual TLS or an API-key filter. Authorization is layered: coarse URL rules in the chain (authenticated, maybe a role per area) and fine-grained checks with method security on services, covered in [[c9-rbac]] and [[c9-method-security-enable]].

Teams observe it by counting 401 and 403 responses per endpoint (a jump in 401s after a deploy usually means a token validation setting changed; a jump in 403s usually means an authority mapping changed), and by logging authentication failures without ever logging the token itself. Security integration tests with `spring-security-test` — `@WithMockUser`, or `SecurityMockMvcRequestPostProcessors.jwt()` to fake a resource-server token — assert each chain's behaviour so a refactor cannot silently open a route.

## Trade-offs and alternatives

Spring Security's strength is that the defaults are secure and the integration is deep: CSRF, headers, session fixation protection and password encoding come configured, and the same `Authentication` is visible to URL rules, method security and controllers. The cost is the learning curve. The filter chain is invisible until you turn on debug logging, errors arrive as bare 401/403 responses, and configuration copied from Spring Security 5 tutorials fails to compile or behaves differently.

The alternatives are rarely better for a Spring application. Hand-written filters re-implement token validation, clock-skew handling and error responses, and usually miss the cleanup of thread state. Delegating all authentication to an API gateway works for edge validation, but the service still needs the user's identity and authorities for its own authorization, so it typically validates the token again (defense in depth, see [[c9-defense-in-depth]]). Other frameworks (Quarkus, Micronaut) have their own security modules with similar concepts.

## Common mistakes

- **Disabling CSRF on a cookie-session app** because a tutorial for a JWT API did. CSRF protection is unnecessary only when credentials are never sent automatically by the browser.
- **`permitAll()` on `/**` left over from development.** Always end rules with `anyRequest().authenticated()` (or `denyAll()`) and list public paths explicitly.
- **Expecting `@ControllerAdvice` to format 401/403.** Security failures happen in filters before MVC; customise `AuthenticationEntryPoint` and `AccessDeniedHandler` instead.
- **Reading the user on another thread** and getting `null`. Wrap the executor with a `DelegatingSecurityContext…` type.
- **Registering a custom filter as a `@Component`** so it also runs in the container chain.
- **Using `hasRole` with scope-based tokens.** Default JWT authorities are `SCOPE_…`; `hasRole("ADMIN")` looks for `ROLE_ADMIN` and never matches until you map a roles claim.
- **Assuming JWT validation checks the audience.** It does not unless configured.

## Interview perspective

**"Walk me through what happens when a request hits a Spring Boot API secured with JWT."** A strong answer names the layers: Tomcat runs `DelegatingFilterProxy`, which delegates to `FilterChainProxy`, which selects the first matching `SecurityFilterChain`. The bearer-token filter validates the JWT signature against cached JWKS keys and checks expiry and issuer, the converter maps scopes to `SCOPE_` authorities, the context is stored in a ThreadLocal, the authorization filter applies URL rules, and only then does `DispatcherServlet` route to the controller. Mention 401 versus 403 and that the context is cleared after the request.

**"When can you disable CSRF?"** When authentication is carried by a header that the browser does not attach automatically, such as a bearer token, and no cookie-based session exists. The follow-up is often "what if the JWT is stored in a cookie?" — then CSRF protection is needed again, because the browser sends that cookie with cross-site requests.

**"Why would an application have two SecurityFilterChain beans?"** Different parts of the app need different authentication mechanisms or session policies — Actuator with Basic auth, API with JWT, admin UI with form login. Explain `securityMatcher` and `@Order`, and the risk of a request falling through to a weaker catch-all.

**"Your `@Async` method can't see the current user. Why, and how do you fix it?"** ThreadLocal storage; wrap the executor with `DelegatingSecurityContextAsyncTaskExecutor`; mention that the wrapper also cleans up afterwards so pooled threads do not leak identity, and that WebFlux uses the Reactor context instead.

## Practice

1. Write a `SecurityFilterChain` for an API where `GET /api/products/**` is public, `POST /api/products/**` requires `SCOPE_products.write`, and everything else requires authentication. Order the rules and explain why the order matters.
2. Implement a `OncePerRequestFilter` that reads an `X-Tenant-Id` header, rejects requests without it on `/api/**` with 400, and stores the tenant in a request attribute. Decide where in the chain it belongs and why.
3. Modify `ContextLoss.java` so the wrapper is applied to a `CompletableFuture.supplyAsync` call with an explicit executor, and show that omitting the executor loses the user.
4. Given a token payload `{"sub":"u1","scope":"orders.read","roles":["ADMIN"]}` and default resource-server configuration, list the authorities Spring creates and say whether `hasRole("ADMIN")` passes.

```quiz
Q: A request with an expired JWT is sent to `/actuator/health`, which is configured with `permitAll()`. What does a default Spring Security resource server return?
- [ ] 200, because the path is public
- [x] 401, because the bearer-token filter rejects the invalid token before authorization runs
- [ ] 403, because the token lacks authorities
- [ ] 404, because the error page is protected
> `permitAll()` is an authorization rule, evaluated by `AuthorizationFilter` at the end of the chain. The bearer-token authentication filter runs earlier and rejects any token it cannot validate with 401 and `error="invalid_token"`. A request with *no* Authorization header would become anonymous and pass.
```

```quiz
Q: Why does Spring Security 6 recommend `SecurityContextHolder.createEmptyContext()` instead of `getContext().setAuthentication(...)`?
- [ ] `getContext()` is deprecated
- [ ] `setAuthentication` does not exist on the shared context
- [x] The existing context object may be shared, for example through the session, so mutating it can change the user seen by concurrent requests
- [ ] A new context is required for the ThreadLocal to be cleared
> The holder stores a reference to a `SecurityContext`. With session storage, several requests from the same user can reference the same instance. Creating a fresh context and setting it on the holder changes only the current thread. Cleanup is handled by `FilterChainProxy` either way.
```

```quiz
Q: An app has two chains: `@Order(1)` with `securityMatcher("/api/**")` and JWT, and `@Order(2)` with no matcher and form login. A controller is mapped at `/v2/orders`. What happens to `GET /v2/orders` with a valid bearer token?
- [ ] Chain 1 handles it because it is first
- [x] Chain 2 handles it, ignores the bearer token, and treats the caller as unauthenticated
- [ ] Both chains run, one after the other
- [ ] Spring Security fails at startup
> `FilterChainProxy` uses the first chain whose `securityMatcher` matches; `/v2/orders` does not match `/api/**`, so the catch-all chain runs. It has no bearer-token filter, so the token is ignored and the request is redirected to login (or rejected). Only one chain runs per request.
```

## Quick revision {#quick-revision}

- Tomcat → `DelegatingFilterProxy` → `FilterChainProxy` → first matching `SecurityFilterChain` → `DispatcherServlet`. Security runs before MVC.
- Defining any `SecurityFilterChain` bean replaces Boot's default (everything authenticated, form + Basic, generated password).
- `authorizeHttpRequests`: rules in order, first match wins; end with `anyRequest().authenticated()`. Applies to all dispatch types in 6.x.
- Key filters: context holder, headers, CORS, CSRF, auth filters, anonymous, `ExceptionTranslationFilter` (401 vs 403), `AuthorizationFilter`.
- `OncePerRequestFilter`: `doFilterInternal`, `shouldNotFilter`; skips re-dispatches via a `.FILTERED` attribute. Place with `addFilterBefore/After`. Do not also make it a `@Component` without disabling container registration.
- `SecurityContextHolder`: ThreadLocal by default; cleared after each request; create a new context to set the user; Security 6 requires explicit save for sessions.
- Async: wrap tasks/executors with `DelegatingSecurityContext…`; WebFlux uses `ReactiveSecurityContextHolder` (Reactor Context).
- Multiple chains: `securityMatcher` picks the chain, `requestMatchers` picks the rule; `@Order` with a single catch-all last.
- Resource server: `issuer-uri`/`jwk-set-uri`; verifies signature, `exp`/`nbf` (60 s skew), `iss`; `aud` only if configured; scopes → `SCOPE_`; 401 invalid token, 403 missing authority.

## Key takeaways {#key-takeaways}

- Spring Security is a chain of servlet filters that authenticates and authorizes every request before your controller code runs.
- A `SecurityFilterChain` bean is a set of decisions — session policy, CSRF, authentication mechanism, URL rules — and every one of them should be justified by how clients send credentials.
- The current user lives in a ThreadLocal that the framework sets and clears; any work you move to another thread needs the context carried explicitly.
- Multiple chains let different URL areas use different security models, but a request that matches the wrong chain inherits that chain's rules.
- A JWT resource server validates tokens locally with public keys; configure the audience and the authority mapping deliberately rather than relying on defaults.
