---
summary: Aspect-Oriented Programming lets you write logging, timing, security and transaction logic once and apply it to many methods without touching them. You will learn how Spring selects methods with pointcuts, runs advice around them through proxies, orders several aspects, and why @Transactional is the AOP feature you already use every day.
difficulty: intermediate
minutes: 60
objectives:
  - Explain join points, pointcuts, advice and aspects, and write pointcut expressions that select the intended methods
  - Choose the right advice type (@Before, @After, @AfterReturning, @AfterThrowing, @Around) for a cross-cutting task
  - Implement an @Around advice that times, retries or short-circuits a call using ProceedingJoinPoint
  - Predict the execution order of several aspects from their @Order values
  - Compare Spring's proxy-based AOP with AspectJ weaving and decide when each is needed
  - Trace how @Transactional is implemented as an AOP advisor and debug the cases where it silently does nothing
---

## Introduction

Look at the service layer of any real backend and you find code that has nothing to do with the business rule it sits in. A method that places an order also logs that it started, measures how long it took, checks that the caller has the right role, opens a database transaction, commits or rolls it back, and records a metric. The business logic might be six lines; the scaffolding around it is fifteen, and the same fifteen lines appear in fifty other methods.

These are **cross-cutting concerns**: requirements that cut across many classes instead of living in one. Object-oriented design handles them badly. You cannot put "open a transaction" in a base class, because services already have their own hierarchies, and copy-pasting it into every method means one forgotten `rollback()` corrupts data.

**Aspect-Oriented Programming (AOP)** solves this by letting you write the concern once, in a module called an **aspect**, and declare *where* it applies with an expression. The framework then inserts that code at the selected points without the business classes knowing. In Spring, this is how `@Transactional`, `@Cacheable`, `@Async`, `@PreAuthorize` and `@Retryable` work: each is an annotation that an aspect looks for.

This lesson builds the vocabulary first, then each kind of advice, then how several aspects are ordered, how Spring's runtime approach differs from full AspectJ, and finally how `@Transactional` is assembled from these same pieces.

## Before you start

- [[c5-beans]] and [[c5-applicationcontext]] — AOP only applies to objects the Spring container manages.
- [[c5-bean-lifecycle]] — Spring swaps a bean for its proxy in a `BeanPostProcessor` after initialization; that lesson explains when that happens.
- [[c1-annotations]] — aspects are declared and targeted with annotations.
- [[d2-proxy]] — the Proxy design pattern. Spring AOP is that pattern generated automatically. [[c5-proxies]] goes deeper into how the proxies are built.

## The intuition

Think of a building with a security desk in the lobby. Visitors do not walk straight to an office; they pass the desk, which checks a badge, writes an entry in the log, and only then lets them through. The people in the offices never write security code. If the policy changes, only the desk changes.

A Spring AOP proxy is that desk. When another bean calls `orderService.place(order)`, the reference it holds is not the real `OrderService` but a proxy object with the same methods. The proxy runs the advice that applies to `place`, hands the call to the real object, and runs more advice on the way back.

The analogy has one important limit, and it causes most AOP bugs: the desk only sees people who come in through the lobby. Once inside, someone walking from one office to another in the same suite never passes the desk again. In code, when a method calls another method on `this`, the call does not go through the proxy, so no advice runs. Keep that in mind; it returns in the `@Transactional` section.

```mermaid title="A call through a Spring AOP proxy"
sequenceDiagram
  participant Caller
  participant Proxy
  participant Target as OrderService (target)
  Caller->>Proxy: place(order)
  Proxy->>Proxy: before advice (log, security, begin tx)
  Proxy->>Target: place(order)
  Target-->>Proxy: result
  Proxy->>Proxy: after advice (commit, metrics)
  Proxy-->>Caller: result
```

## The vocabulary in one example

Before the details, here is a complete aspect so every term has something concrete to point to. It logs the time taken by any method annotated with a custom `@Timed` annotation.

```java title="Timed.java and TimingAspect.java (Spring Boot 3, spring-boot-starter-aop)"
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME) // must be visible at runtime for the pointcut to see it
public @interface Timed {}

@Aspect
@Component
public class TimingAspect {
    private static final Logger log = LoggerFactory.getLogger(TimingAspect.class);

    @Around("@annotation(com.example.Timed)")
    public Object time(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.nanoTime();
        try {
            return pjp.proceed();
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            log.info("{} took {} ms", pjp.getSignature().toShortString(), ms);
        }
    }
}
```

This needs a Spring Boot application with `spring-boot-starter-aop` on the classpath (it brings in `aspectjweaver`, whose annotations and pointcut parser Spring uses), so it is not run here. In that setting, calling a `@Timed` method `OrderService.place` logs a line such as `OrderService.place(..) took 12 ms`.

The pieces:

- The **aspect** is the class `TimingAspect`: a module holding cross-cutting behaviour. `@Aspect` marks it; `@Component` makes it a bean, because `@Aspect` alone is not picked up by component scanning.
- The **advice** is the method `time`: the code to run. `@Around` is its kind.
- The **pointcut** is the expression `@annotation(com.example.Timed)`: which places the advice applies to.
- A **join point** is one of those places — here, one execution of `place`.
- **Weaving** is linking the advice to the join points. Spring does it at runtime by creating a proxy around each matching bean.
- The **target** is the real `OrderService` object; the **proxy** is the generated object callers actually hold. An **advisor** is Spring's internal pairing of one pointcut with one advice.

Boot auto-configures AOP when the starter is present. In a plain Spring Framework application you add `@EnableAspectJAutoProxy` to a `@Configuration` class to register the infrastructure that finds `@Aspect` beans and creates proxies.

## Join points and pointcuts {#c5-join-point-pointcut}

A **join point** is a point in the running program where extra behaviour could be inserted. In general AOP theory there are many kinds: a method being called, a method executing, a field being read, an object being constructed, an exception handler starting. **Spring AOP supports exactly one kind: the execution of a method on a Spring bean**, invoked through its proxy. Field access, constructors, static methods and calls on objects you created with `new` are not join points for Spring AOP. (Full AspectJ supports them; see [[c5-spring-aop-vs-aspectj]].)

A **pointcut** is a predicate over join points: an expression that is true for the method executions you want and false for the rest. Choosing pointcuts well is most of the skill in AOP, because a pointcut that is too narrow misses methods and one that is too broad puts logging, timing or locking on code that never expected it.

### The execution designator

The most common designator is `execution`, which matches on the method signature. Its shape is:

```text
execution(modifiers? return-type declaring-type? method-name(params) throws?)
```

Parts with `?` are optional. `*` matches any one name or type, and in the parameter list `..` matches zero or more parameters of any type. A `..` in a package position means "this package or any sub-package".

| Expression | Matches |
|---|---|
| `execution(public * *(..))` | Any public method |
| `execution(* com.shop.service.*.*(..))` | Any method of any class directly in `com.shop.service` |
| `execution(* com.shop.service..*.*(..))` | The same, including sub-packages |
| `execution(* com.shop..*Service.find*(..))` | Methods starting with `find` on classes ending in `Service` |
| `execution(* *(String, ..))` | Methods whose first parameter is a `String` |
| `execution(void com.shop.OrderService.place(com.shop.Order))` | One exact method |

Return type is mandatory. The common beginner mistake is writing `execution(com.shop.service.*.*(..))` and getting a parse error, because the first token is read as a return type and the rest no longer fits.

### Other designators

| Designator | Selects join points where… | Typical use |
|---|---|---|
| `within(com.shop.web..*)` | the method is declared in a type in that package | Everything in a layer |
| `@annotation(com.shop.Timed)` | the method carries the annotation | Opt-in behaviour, like `@Timed` |
| `@within(org.springframework.stereotype.Service)` | the declaring class carries the annotation | Every method of every `@Service` |
| `this(com.shop.Auditable)` | the **proxy** is an instance of the type | Rare; depends on proxy kind |
| `target(com.shop.Auditable)` | the **target** object is an instance of the type | Every bean implementing an interface |
| `args(java.util.UUID, ..)` | the runtime arguments match the types | Methods taking an id first |
| `@target(...)`, `@args(...)` | the target's class / the arguments' classes carry an annotation | Rare |
| `bean(*Repository)` | the bean name matches (Spring-only, not AspectJ) | Naming conventions |

The difference between `this` and `target` exists because the proxy and the target are different objects. With a JDK interface proxy, the proxy implements the interfaces but is not an instance of the class, so `this(OrderServiceImpl)` would not match while `target(OrderServiceImpl)` would. [[c5-jdk-vs-cglib]] explains why.

Pointcuts combine with `&&`, `||` and `!`. A pointcut can also be named, by putting `@Pointcut` on an empty method, and then referenced by that method's name. Naming them keeps the expressions in one place:

```java title="ShopPointcuts.java"
public class ShopPointcuts {
    @Pointcut("within(com.shop.service..*)")
    public void serviceLayer() {}

    @Pointcut("execution(* *.find*(..)) || execution(* *.get*(..))")
    public void readOperation() {}

    @Pointcut("serviceLayer() && !readOperation()")
    public void serviceWrite() {}
}

// In an aspect: @Before("com.shop.ShopPointcuts.serviceWrite()")
```

### Binding values

Designators can also hand values to the advice instead of only filtering. If the advice method has a parameter with the same name used in the expression, Spring binds the matched argument or annotation to it:

```java title="Binding an argument and an annotation"
@Before("execution(* com.shop.service..*.*(..)) && args(orderId, ..)")
public void logOrderId(UUID orderId) { /* first argument, only when it is a UUID */ }

@Around("@annotation(limit)")
public Object rateLimit(ProceedingJoinPoint pjp, RateLimited limit) throws Throwable {
    // limit.perSecond() is the value written on this particular method
    return pjp.proceed();
}
```

Binding by name requires the advice parameter names to be available at runtime. Spring Boot's build plugins compile with `-parameters`, which is what Spring 6.1 and later need; if names are missing, use the `argNames` attribute.

### Getting pointcuts right

Matching happens in two stages. When a bean is created, Spring checks statically whether any method of its class *could* match; only then does it get a proxy. At call time, designators like `args` that depend on runtime values are checked again. A wide pointcut therefore costs twice: more beans become proxies, and more calls run matching logic.

Practical guidance: prefer `@annotation` for opt-in behaviour (the method author sees the annotation and knows something extra happens), use `within` for layer-wide behaviour, and avoid bare `execution(* *(..))`, which matches every method of every bean, including Spring's own infrastructure beans.

```quiz
Q: A pointcut `execution(* com.shop.service.*.*(..))` does not advise `com.shop.service.billing.InvoiceService.issue()`. Why?
- [ ] `execution` only matches public methods with no arguments
- [x] A single `.*.` matches classes directly in `com.shop.service`; sub-packages need `..`
- [ ] The return type must be written explicitly instead of `*`
> In a type pattern, `com.shop.service.*` means one class name directly under that package. `com.shop.service..*` means that package or any sub-package. `(..)` already matches any arguments, and `*` is a valid return type.
```

## The advice types {#c5-advice-types}

**Advice** is the code an aspect runs at a join point. Spring has five kinds, defined by *when* they run relative to the method and *what they can see or change*. Four of them are covered here; `@Around` gets its own section next because it is more powerful and more dangerous.

### @Before

Runs before the method. It receives a `JoinPoint` (method signature, arguments, target), cannot stop the call from happening except by throwing an exception, and cannot change the return value.

```java title="Validation before writes"
@Before("com.shop.ShopPointcuts.serviceWrite()")
public void requireTenant(JoinPoint jp) {
    if (TenantContext.current() == null) {
        throw new IllegalStateException("No tenant for " + jp.getSignature().getName());
    }
}
```

If `@Before` throws, the target method never runs and the exception goes to the caller. That makes it suitable for guards: authorization checks, argument validation, enforcing that a context value is set.

### @AfterReturning

Runs only when the method returns normally. With the `returning` attribute it receives the return value. It can read the value (and mutate it if the object is mutable) but cannot replace it with a different object.

```java title="Auditing successful creations"
@AfterReturning(pointcut = "execution(* com.shop..*Service.create*(..))",
                returning = "created")
public void audit(JoinPoint jp, Object created) {
    auditLog.record(jp.getSignature().getName(), created);
}
```

The declared parameter type also filters: if `created` were typed as `Order`, the advice would run only when the returned object is an `Order`.

### @AfterThrowing

Runs only when the method throws. The `throwing` attribute binds the exception, and its declared type filters which exceptions trigger the advice.

```java title="Translating failures into metrics"
@AfterThrowing(pointcut = "within(com.shop.payment..*)", throwing = "ex")
public void countFailure(PaymentDeclinedException ex) {
    meterRegistry.counter("payments.declined", "reason", ex.reason()).increment();
}
```

A key point: **`@AfterThrowing` does not handle the exception**. After the advice finishes, the original exception continues to the caller. The advice can throw a different exception instead (for example, translate a vendor exception into your own), but it cannot make the failure disappear. Swallowing an exception needs `@Around`.

### @After

Runs after the method no matter how it ended, like a `finally` block. It sees neither the return value nor the exception. Use it for clean-up that must always happen, such as clearing a `ThreadLocal` ([[c3-threadlocal]]) that a `@Before` advice set.

### Choosing between them

| Advice | Runs when | Sees | Can change outcome? |
|---|---|---|---|
| `@Before` | before the call | arguments | only by throwing (call is skipped) |
| `@AfterReturning` | after a normal return | return value | no (can mutate a mutable result) |
| `@AfterThrowing` | after an exception | the exception | can throw a different one; cannot swallow |
| `@After` | after either outcome | neither | no |
| `@Around` | around the call | everything | yes: skip, retry, replace result, swallow |

The rule from the Spring reference documentation is to **use the least powerful advice that does the job**. A `@Before` cannot forget to call the method; an `@Around` can. A reader seeing `@AfterReturning` knows immediately the advice will not alter control flow.

### Order of advice inside one aspect

When one aspect has several advice methods that apply to the same join point, Spring 5.2.7 and later give them a fixed precedence, highest first: `@Around`, `@Before`, `@After`, `@AfterReturning`, `@AfterThrowing`. Because "after" advice with higher precedence runs *later* on the way out, the effective sequence for a successful call is:

```text
@Around (code before proceed)
  @Before
    target method
  @AfterReturning
  @After
@Around (code after proceed)
```

`@After` runs after `@AfterReturning`/`@AfterThrowing`, which matches AspectJ's semantics of `@After` being a `finally`. If two advice methods of the *same kind* in the same aspect hit the same join point, their order is undefined; merge them into one method or move one into a separate aspect with its own `@Order`.

```quiz
Q: You want to count every `SQLException` thrown from repositories and still let the caller see the failure. Which advice fits best?
- [ ] `@Around`, catching the exception and returning `null`
- [x] `@AfterThrowing` with `throwing = "ex"` typed as `SQLException`
- [ ] `@After`, checking whether an exception occurred
> `@AfterThrowing` runs only on exceptions, filters by the declared type, and lets the original exception continue. `@After` cannot see the exception at all. `@Around` would work but is more powerful than needed, and returning `null` would hide the failure the caller must see.
```

## @Around and ProceedingJoinPoint {#c5-around-advice}

**Around advice** wraps the method call completely. The advice receives a `ProceedingJoinPoint`, and the target method runs only if, and when, the advice calls `pjp.proceed()`. Whatever the advice returns is what the caller receives. That one mechanism gives it powers no other advice has: it can decide not to call the method, call it more than once, change the arguments, replace the return value, or catch and swallow an exception.

`@Around` is the right choice when the behaviour needs state shared between "before" and "after" (a start time, an open span, an acquired lock) or needs to control whether the call happens at all. It is the wrong choice when `@Before` or `@AfterReturning` would do, because every `@Around` is an opportunity to break the call.

### The contract

The method signature has a fixed shape:

```java
@Around("pointcut")
public Object advice(ProceedingJoinPoint pjp) throws Throwable
```

- The first parameter must be `ProceedingJoinPoint`.
- The return type should be `Object`, and the advice must return what `proceed()` returned (or a substitute). If you declare `void`, callers of non-void methods receive `null` — and a method returning a primitive such as `int` then fails with an exception, because `null` cannot be unboxed.
- `throws Throwable` is needed because `proceed()` declares it: the target might throw anything.
- `pjp.proceed()` calls the next advice in the chain, or the target if there is none. `pjp.proceed(Object[] args)` does the same with replacement arguments.

`ProceedingJoinPoint` also offers `getArgs()`, `getSignature()` (cast to `MethodSignature` for the `Method` and its annotations), `getTarget()` (the real object) and `getThis()` (the proxy).

### How a chain of around advice works

When several around advices apply, each one's `proceed()` calls the next. The following plain-Java program reproduces that mechanism with a tiny `JoinPoint` interface, so you can see the control flow without Spring. A security check wraps a transaction, which wraps the target.

```java title="Main.java"
import java.util.List;
import java.util.function.Supplier;

public class Main {
    // A tiny stand-in for ProceedingJoinPoint: proceed() runs the rest of the chain.
    interface JoinPoint { Object proceed() throws Exception; String name(); }

    interface Around { Object invoke(JoinPoint jp) throws Exception; }

    static Object run(List<Around> chain, int i, String name, Supplier<Object> target)
            throws Exception {
        if (i == chain.size()) return target.get();
        JoinPoint next = new JoinPoint() {
            public Object proceed() throws Exception { return run(chain, i + 1, name, target); }
            public String name() { return name; }
        };
        return chain.get(i).invoke(next);
    }

    public static void main(String[] args) throws Exception {
        Around security = jp -> {
            System.out.println("security: check caller for " + jp.name());
            return jp.proceed();
        };
        Around tx = jp -> {
            System.out.println("tx: begin");
            try {
                Object r = jp.proceed();
                System.out.println("tx: commit");
                return r;
            } catch (RuntimeException e) {
                System.out.println("tx: rollback (" + e.getMessage() + ")");
                throw e;
            }
        };
        // Lower @Order value = outer layer = runs first on the way in, last on the way out.
        List<Around> chain = List.of(security, tx);

        Object r = run(chain, 0, "placeOrder", () -> {
            System.out.println("target: placeOrder runs");
            return "order-42";
        });
        System.out.println("returned " + r);

        try {
            run(chain, 0, "placeOrder", () -> { throw new IllegalStateException("out of stock"); });
        } catch (IllegalStateException e) {
            System.out.println("caller saw: " + e.getMessage());
        }
    }
}
```

```output
security: check caller for placeOrder
tx: begin
target: placeOrder runs
tx: commit
returned order-42
security: check caller for placeOrder
tx: begin
tx: rollback (out of stock)
caller saw: out of stock
```

Each layer runs its "before" code, calls `proceed()`, and runs its "after" code when the inner layers return. The exception thrown by the target travels outward through `tx`, which rolls back and rethrows, and then through `security` to the caller. Spring's `ReflectiveMethodInvocation` does the same thing with an index into a list of `MethodInterceptor`s.

### Common patterns

**Retry.** Calling `proceed()` in a loop retries the method. This is safe only if the method is idempotent and, for database work, only if each attempt runs in a fresh transaction — so the retry aspect must be *outside* the transaction aspect.

```java title="A minimal retry aspect"
@Around("@annotation(retry)")
public Object retry(ProceedingJoinPoint pjp, Retry retry) throws Throwable {
    for (int attempt = 1; ; attempt++) {
        try {
            return pjp.proceed();
        } catch (TransientDataAccessException e) {
            if (attempt >= retry.attempts()) throw e; // give up: let the caller see it
        }
    }
}
```

In production, Spring Retry's `@Retryable` or Resilience4j provide backoff and metrics; this shows the mechanism.

**Short-circuit.** A caching aspect looks up the key and returns the cached value without calling `proceed()`. This is exactly what Spring's `@Cacheable` interceptor does.

**Replace arguments.** `pjp.proceed(newArgs)` with a modified copy of `pjp.getArgs()` — for example trimming strings. Use sparingly: callers do not expect their arguments to change.

### Mistakes specific to @Around

- **Forgetting to return the result.** Writing `pjp.proceed();` without `return` makes every advised method return `null`.
- **Swallowing exceptions by accident.** `catch (Throwable t) { log.error(...); }` with no rethrow turns failures into silent `null` returns. If the advice wraps a transaction, the transaction commits because it never saw the exception.
- **Calling `proceed()` twice by accident**, for example once for logging and once for the result, runs the business method twice.
- **Wrapping checked exceptions.** If the target declares `throws IOException`, rethrowing the `Throwable` as-is preserves the contract. Throwing a new checked exception the method does not declare makes the proxy throw `UndeclaredThrowableException`.

```quiz
Q: An @Around advice is declared `public void log(ProceedingJoinPoint pjp) throws Throwable { pjp.proceed(); }`. What happens when it advises `public Order find(long id)`?
- [ ] Spring rejects the aspect at startup because the return type is wrong
- [x] The method runs, but the caller always receives `null`
- [ ] The caller receives the `Order`, because Spring returns the target's value automatically
> The value returned by the advice is what the caller gets. A `void` advice returns nothing, so the proxy hands back `null` even though `find` produced an `Order`. Spring does not reject it at startup; the bug appears only at runtime, and for a primitive return type it becomes an exception.
```

## Ordering aspects with @Order {#c5-aspect-order}

As soon as an application has more than one aspect, several of them can apply to the same method: a security check, a transaction, a timing aspect, a retry. The order in which they wrap the method changes behaviour, sometimes dramatically. **Aspect ordering** is how you control it.

### Precedence and nesting

Spring orders aspects by precedence. You set it by putting `@Order(n)` on the aspect class or implementing `org.springframework.core.Ordered`. **The lower the value, the higher the precedence**, and the aspect with the highest precedence is the **outermost** layer:

- On the way in, the highest-precedence aspect runs first.
- On the way out, it runs last.

Picture nested boxes: `@Order(1)` is the outer box, `@Order(2)` is inside it, the target method is at the centre. The plain-Java chain in [[c5-around-advice]] shows the same nesting.

```mermaid title="Aspects nest by precedence (lower @Order is outer)"
flowchart LR
  C[Caller] --> S["Security @Order(1)"]
  S --> R["Retry @Order(2)"]
  R --> T["Transaction @Order(3)"]
  T --> M[Target method]
```

Aspects without an order get `Ordered.LOWEST_PRECEDENCE` (that is, `Integer.MAX_VALUE`), and among aspects with equal precedence the order is **undefined**. Spring does not promise registration order or alphabetical order. If the relative order matters, set it explicitly.

`@Order` works on the aspect class, not on individual advice methods; ordering within one aspect follows the fixed rules in [[c5-advice-types]].

### Why order changes behaviour

**Retry and transaction.** If retry is outside the transaction, each attempt gets a new transaction: attempt one fails and rolls back, attempt two starts clean. If retry is *inside* the transaction, every attempt runs in the same transaction, which may already be marked rollback-only or hold a broken connection after the first failure; the retries cannot succeed. Retry must have a **lower** order value than the transaction.

**Security and transaction.** If the security check is outside, an unauthorized caller is rejected before a connection is taken from the pool. If it is inside, every rejected request still opens and rolls back a transaction, wasting a connection and possibly holding locks.

**Timing.** An outermost timing aspect measures everything, including the transaction commit, which can be the slowest part. An innermost one measures only the business code. Neither is wrong; they answer different questions.

### Ordering Spring's built-in advisors

`@Transactional`, `@Cacheable` and method security are applied by advisors whose order you set on the enabling annotation, not with `@Order`:

```java title="Giving the transaction advisor a known position"
@Configuration
@EnableTransactionManagement(order = 100) // default is Ordered.LOWEST_PRECEDENCE
public class TxConfig {}

@Aspect
@Component
@Order(50) // lower than 100: wraps the transaction, so each attempt gets a fresh one
public class RetryAspect { /* ... */ }
```

In Spring Boot you still add `@EnableTransactionManagement(order = ...)` yourself when you need to change the order; Boot's auto-configuration backs off for the parts you declare. `@EnableCaching` and `@EnableMethodSecurity` have the same kind of attribute. Because the transaction advisor defaults to the lowest precedence, a custom aspect with any explicit `@Order` value runs *outside* the transaction unless you change it — usually what you want, but check it rather than assume it.

### Verifying the order

Write an integration test that applies all the aspects to a test bean and records the sequence of calls, or temporarily log in each aspect. Reading `@Order` values across several files and computing the result in your head is how ordering bugs survive code review.

```quiz
Q: A retry aspect has `@Order(10)`. The transaction advisor uses the default order. A method fails with a deadlock on the first attempt. What happens on the retry?
- [x] It runs in a new transaction, because retry is the outer layer
- [ ] It runs in the same transaction as the first attempt
- [ ] Undefined: Spring cannot order a custom aspect relative to @Transactional
> The transaction advisor defaults to `Ordered.LOWEST_PRECEDENCE`, so `@Order(10)` has higher precedence and wraps it. Each `proceed()` from the retry aspect enters the transaction interceptor again, which starts a new transaction. They can be ordered relative to each other; the default just has to be known.
```

## Spring AOP versus AspectJ weaving {#c5-spring-aop-vs-aspectj}

"AOP in Spring" can mean two different technologies, and confusing them explains a lot of surprises. **Spring AOP** is Spring's own proxy-based implementation. **AspectJ** is a separate, complete AOP language and toolset. They share the annotation syntax — `@Aspect`, `@Before`, `@Around`, the pointcut expression language — because Spring deliberately reused AspectJ's annotations and its pointcut parser. What differs is **weaving**: how and when the advice gets attached to the code.

### Spring AOP: runtime proxies

Spring AOP weaves at runtime, as the container creates beans. A `BeanPostProcessor` (the auto-proxy creator) inspects each bean after initialization; if any advisor's pointcut could match one of its methods, it returns a proxy instead of the bean. The bytecode of your classes is never changed.

Consequences, all of which follow from "a proxy sits in front of the object":

- Only **method executions** are join points.
- Only **Spring beans** are advised. An object created with `new` has no proxy.
- Only calls that **pass through the proxy** are advised. A method calling another method on `this` bypasses it ([[c5-self-invocation]]).
- Only methods the proxy can **override or implement** are advised: interface methods for JDK proxies; for class (CGLIB) proxies, non-final, non-private methods ([[c5-final-methods-aop]]).
- There is a small per-call cost for going through the interceptor chain, usually negligible next to I/O.

In exchange, Spring AOP needs no special compiler, no Java agent and no build changes. For the cross-cutting concerns of typical services — transactions, caching, security, metrics — those limits rarely matter.

### AspectJ: bytecode weaving

AspectJ modifies the bytecode of the classes themselves, so advice is part of the class and no proxy is involved. It can weave at three points:

| Weaving type | When | How |
|---|---|---|
| Compile-time | while compiling source | the AspectJ compiler `ajc` (Maven/Gradle plugins) |
| Post-compile (binary) | after compilation | `ajc` weaves existing `.class` files or JARs |
| Load-time weaving (LTW) | as classes are loaded by the JVM | a Java agent (`-javaagent:aspectjweaver.jar`) with `META-INF/aop.xml` |

Because the advice lives in the class, AspectJ can advise things Spring AOP cannot: field reads and writes (`get`, `set`), constructor calls and executions, static initializers, the *call* site of a method (`call`, as opposed to its `execution`), private and final methods, self-invocations, and objects not managed by Spring at all.

### Using AspectJ with Spring

Spring supports both. Two integrations are common:

- **`mode = AdviceMode.ASPECTJ`** on `@EnableTransactionManagement`, `@EnableCaching` or `@EnableAsync`. Spring then uses its AspectJ-woven versions of those aspects (from `spring-aspects`) instead of proxies, so `@Transactional` works on self-invocations and non-public methods. It only takes effect if weaving actually happens, at compile time or via LTW.
- **`@EnableLoadTimeWeaving`** with the `spring-instrument` or `aspectjweaver` agent, to enable LTW inside a Spring application. `@Configurable` uses this to inject dependencies into objects created with `new`.

### Choosing

| Question | Spring AOP | AspectJ |
|---|---|---|
| Build or JVM changes | none | `ajc` plugin or a `-javaagent` flag |
| Join points | method execution on beans | methods, constructors, fields, call sites, static init |
| Self-invocation advised | no | yes |
| Private/final methods | no | yes |
| Objects created with `new` | no | yes |
| Debugging | proxy frames in stack traces | woven code; IDE support needed to see where advice applies |
| Startup and memory | proxy class generation at startup | weaving cost at build time or class-load time |

Start with Spring AOP. Move to AspectJ only when you hit a limitation that matters and cannot be fixed by restructuring — for example, a large legacy codebase full of self-invocations that need transactions, or a requirement to advise domain objects. A pure-Spring workaround such as splitting a class is often simpler than adding a weaving step every developer and CI job must understand.

```quiz
Q: A team wants an audit log every time a `balance` field on a JPA entity is assigned. Why can't Spring AOP do this?
- [ ] Spring AOP cannot advise classes in the `javax`/`jakarta` packages
- [x] Field assignment is not a join point in Spring AOP, and entities are not Spring beans
- [ ] It can, with a `set(* balance)` pointcut in an @Aspect bean
> Spring AOP only advises method executions through proxies of beans. JPA entities are created by Hibernate or with `new`, and field writes are not method calls. AspectJ's `set(...)` designator can do it, but only with real bytecode weaving; Spring AOP rejects that designator as unsupported.
```

## @Transactional as AOP {#c5-transactional-as-aop}

`@Transactional` looks like magic: put an annotation on a method and the database work inside commits together or rolls back together. It is ordinary Spring AOP, built from the same parts this lesson has covered: a pointcut, an around advice and a proxy. Knowing that turns its strange failures — "my method isn't transactional", "it didn't roll back" — into predictable consequences.

For what transactions guarantee at the database level, see [[c7-transactions]]; for propagation and isolation options, see [[c8-propagation-isolation]]. This section is about the mechanism.

### The parts

When transaction management is enabled (`@EnableTransactionManagement`, auto-configured by Spring Boot when a `DataSource` or JPA is present), Spring registers three beans:

1. **`AnnotationTransactionAttributeSource`** reads `@Transactional` from a method or its class and turns it into a `TransactionAttribute`: propagation, isolation, timeout, read-only flag, rollback rules.
2. **`TransactionInterceptor`** is the advice — effectively an `@Around` advice written as a `MethodInterceptor`.
3. **`BeanFactoryTransactionAttributeSourceAdvisor`** pairs them: its pointcut matches any method for which the attribute source finds a `@Transactional`.

The auto-proxy creator then wraps every bean that has a matching method in a proxy, exactly as it does for your own aspects.

### What the interceptor does

Stripped of detail, `TransactionInterceptor.invoke` follows this shape (simplified pseudo-code of `TransactionAspectSupport.invokeWithinTransaction`):

```java title="What the transaction advice does (simplified)"
Object invoke(MethodInvocation invocation) throws Throwable {
    TransactionAttribute attr = attributeSource.getTransactionAttribute(method, targetClass);
    TransactionStatus status = txManager.getTransaction(attr); // begin, join or suspend
    Object result;
    try {
        result = invocation.proceed();                      // the next advice or the target
    } catch (Throwable ex) {
        if (attr.rollbackOn(ex)) txManager.rollback(status);
        else txManager.commit(status);                      // e.g. a checked exception
        throw ex;
    }
    txManager.commit(status);
    return result;
}
```

`getTransaction` consults the propagation setting: `REQUIRED` joins an existing transaction or starts one; `REQUIRES_NEW` suspends the current one and starts another. The transaction is bound to the current thread through `TransactionSynchronizationManager` (a set of `ThreadLocal`s), which is how a repository deep in the call stack finds the same connection without being passed it.

```mermaid title="A @Transactional call"
sequenceDiagram
  participant C as Controller
  participant P as OrderService proxy
  participant I as TransactionInterceptor
  participant T as OrderService target
  participant DB as Database
  C->>P: placeOrder(o)
  P->>I: invoke
  I->>DB: begin (connection bound to thread)
  I->>T: proceed: placeOrder(o)
  T->>DB: insert order, update stock
  T-->>I: return
  I->>DB: commit
  I-->>C: result
```

### Consequences you can now predict

**Self-invocation is not transactional.** If `placeOrder()` (no annotation) calls `this.saveOrder()` (annotated), the call goes from the target to itself, never through the proxy, so the interceptor never runs. The fix is to move the method to another bean or call it through the proxy; [[c5-self-invocation]] covers the options.

**Visibility.** With interface-based JDK proxies, only interface methods can be intercepted. With class-based proxies (the Spring Boot default), Spring Framework 6.0 and later honour `@Transactional` on `public`, `protected` and package-private methods; earlier versions only on `public` ones. **Private methods** are never intercepted by a proxy, and **final** methods cannot be overridden by the CGLIB subclass. Neither produces an error; the annotation is silently ignored. [[c5-final-methods-aop]] explains the details.

**Default rollback rules.** The interceptor rolls back on `RuntimeException` and `Error`, but **commits on checked exceptions**. This mirrors EJB conventions: checked exceptions were meant as expected business outcomes. Use `@Transactional(rollbackFor = Exception.class)` if a checked exception should roll back.

**Catching inside the method hides the failure.** If the method catches an exception and returns normally, the interceptor sees a normal return and commits. If an inner `REQUIRED` method already marked the shared transaction rollback-only, the outer commit then throws `UnexpectedRollbackException`.

**Order with other aspects.** The transaction advisor defaults to lowest precedence, so it is usually the innermost layer. That is why a retry aspect normally works out of the box, and why [[c5-aspect-order]] shows how to change it.

**Objects created with `new`** are not proxied; `@Transactional` on them does nothing.

### Example: the self-invocation trap

```java title="OrderService.java (fragment; needs Spring and a DataSource)"
@Service
public class OrderService {
    private final OrderRepository orders;
    OrderService(OrderRepository orders) { this.orders = orders; }

    public void importAll(List<Order> batch) {
        for (Order o : batch) {
            saveOne(o); // this.saveOne(o): the proxy is not involved
        }
    }

    @Transactional
    public void saveOne(Order o) {
        orders.save(o);
        if (o.total() < 0) throw new IllegalArgumentException("negative total");
    }
}
```

A caller invoking `orderService.saveOne(o)` from another bean gets a transaction and a rollback on the exception. A caller invoking `importAll` does not: `saveOne` runs without the interceptor, so with Spring Data JPA each `save` runs in the repository's own short transaction (Spring Data repository methods are themselves `@Transactional`), and the rows saved before the bad order stay in the database. Moving `saveOne` into a separate `OrderWriter` bean injected into `OrderService` fixes it, because the call then goes through `OrderWriter`'s proxy.

### Declarative versus programmatic

When the AOP rules get in the way, `TransactionTemplate` gives the same behaviour without a proxy:

```java title="Programmatic transaction (fragment)"
transactionTemplate.executeWithoutResult(status -> {
    orders.save(o);
    stock.decrement(o.sku());
});
```

It is explicit, works on self-calls and private methods, and makes the transaction boundary visible in the code. Declarative `@Transactional` remains the default because it keeps service methods free of plumbing.

```quiz
Q: A `@Transactional` method throws `java.io.IOException` after inserting a row. Nothing else is configured. What happens to the row?
- [ ] It is rolled back, because any exception leaving a transactional method rolls back
- [x] It is committed, because checked exceptions do not trigger rollback by default
- [ ] It depends on whether the method is public
> `TransactionInterceptor` rolls back by default only for `RuntimeException` and `Error`. A checked exception such as `IOException` leads to a commit, and the exception is then rethrown to the caller. Add `rollbackFor = Exception.class` (or `IOException.class`) to change that.
```

## How it works internally

Putting the pieces together, this is what happens from startup to a single call:

1. **Infrastructure registration.** `@EnableAspectJAutoProxy` (or Boot's `AopAutoConfiguration`) registers `AnnotationAwareAspectJAutoProxyCreator`, a `BeanPostProcessor`.
2. **Advisor discovery.** The creator finds `Advisor` beans (such as the transaction advisor) and every bean annotated with `@Aspect`, and turns each advice method into an advisor: pointcut plus `MethodInterceptor`.
3. **Per-bean matching.** After each bean's initialization callbacks, `postProcessAfterInitialization` checks which advisors' pointcuts could match any method on the bean's class. If none match, the bean is returned unchanged.
4. **Proxy creation.** If any match, a `ProxyFactory` builds a JDK dynamic proxy or a CGLIB subclass proxy holding the target and the sorted advisor list. The proxy, not the bean, is stored in the container and injected everywhere.
5. **Invocation.** On each call, the proxy computes (and caches per method) the chain of interceptors whose pointcuts match that method, wraps the call in a `ReflectiveMethodInvocation`, and calls `proceed()`, which walks the chain and finally invokes the target by reflection.

Aspect beans themselves are not proxied by the auto-proxy creator. And because the swap happens at the end of a bean's initialization, code in that bean's own `@PostConstruct` runs on the raw target, before any proxy exists ([[c5-bean-lifecycle]]).

## In real systems

Spring's own features are the largest users of AOP: `@Transactional`, `@Cacheable`/`@CacheEvict`, `@Async`, `@PreAuthorize`/`@PostAuthorize` (Spring Security method security), `@Retryable` (Spring Retry), `@Validated` method validation and Micrometer's `@Timed`/`@Observed`. Each is an advisor in front of your beans.

Custom aspects in production code are usually small and few: an audit log for write operations, tenant-context enforcement, timing for a specific annotation, translating vendor exceptions into domain exceptions at a repository boundary, or a distributed-lock annotation. Teams that get value from AOP keep aspects opt-in through annotations, document their order in one place, and test them with integration tests that start a context.

Teams that suffer from AOP have aspects with broad `execution` pointcuts that change business behaviour — modifying arguments, swallowing exceptions, injecting defaults. When a method's behaviour cannot be understood from its source, debugging takes hours.

## Trade-offs and alternatives

AOP removes duplication and puts policies in one place; changing the audit format means editing one class instead of two hundred methods. Its cost is **invisibility**: the code that runs is not the code you read. Stack traces gain proxy and interceptor frames, and a missing proxy (self-invocation, `new`, a final method) fails silently.

Alternatives, depending on the concern:

- **Explicit calls** — `TransactionTemplate`, a `Timer.record(...)` lambda, a helper method. Visible and debuggable; more repetitive.
- **Hand-written decorators** ([[d2-decorator]]) — a class wrapping one interface, clear but one per interface.
- **Web filters and `HandlerInterceptor`s** — for concerns tied to HTTP requests (request logging, correlation ids, authentication), handle them at the edge rather than on every service method.

Use AOP for genuinely cross-cutting, infrastructure-level policies. Do not use it for business rules: if a discount depends on an aspect, the next developer will not find it.

## Common mistakes

- **Expecting advice on self-calls.** `this.method()` bypasses the proxy. Call through another bean.
- **Aspect not a bean.** `@Aspect` without `@Component` (or an `@Bean` method) does nothing; component scanning does not pick up `@Aspect` by itself.
- **Pointcut matches nothing.** A typo in a package name gives no error. Add a startup test asserting the expected bean is a proxy (`AopUtils.isAopProxy(bean)`).
- **Pointcut matches too much.** `execution(* *(..))` advises infrastructure beans too and can create circular-dependency or startup failures.
- **`@Around` that drops the return value or swallows exceptions.** Always `return pjp.proceed()` unless you mean to replace it, and rethrow what you do not handle.
- **Assuming an order.** Unordered aspects run in an undefined order. Set `@Order` whenever the order matters.
- **Assuming checked exceptions roll back.** They commit unless `rollbackFor` says otherwise.

## Interview perspective

**"What is AOP and how does Spring implement it?"** Name the concern it solves (cross-cutting logic), define join point, pointcut, advice and aspect, and say that Spring weaves at runtime using JDK or CGLIB proxies created by a `BeanPostProcessor`. Mentioning that `@Transactional` is an advisor shows you understand it is not special.

**"Why does `@Transactional` not work when I call the method from the same class?"** Explain the proxy: the caller holds the proxy, but inside the target `this` is the raw object. Offer fixes: move the method to another bean, inject the proxy (`@Lazy` self-injection or `ObjectProvider`), `AopContext.currentProxy()` with `exposeProxy`, `TransactionTemplate`, or AspectJ mode.

**"`@Around` versus `@Before`?"** `@Around` controls whether and how the method runs and what it returns; use it only when you need that. Point out the `return pjp.proceed()` pitfall.

**Follow-ups** often ask about ordering a retry with a transaction (retry outside), what Spring AOP cannot intercept (fields, constructors, private/final methods, objects not managed by Spring), and when you would choose AspectJ.

## Practice

1. Write an `@Audited` annotation and an aspect that logs the method name, arguments and the authenticated user after a successful return. Which advice type did you pick, and why not `@Around`?
2. Write pointcuts for: every public method in `com.shop.web` and its sub-packages; every method on beans whose names end with `Repository`; every method whose first argument is a `UUID`.
3. Add a retry aspect and a timing aspect to a `@Transactional` service. Choose `@Order` values so that each retry gets a new transaction and the timing includes the commit. Write a test that records the order of calls.
4. Take the self-invocation example from [[c5-transactional-as-aop]] and fix it in two different ways. Compare the two fixes for readability.

## Quick revision {#quick-revision}

- Cross-cutting concern: behaviour needed across many classes (transactions, logging, security, metrics).
- Aspect = module of advice + pointcuts; advice = code to run; pointcut = predicate selecting join points; join point in Spring AOP = a method execution on a bean through its proxy.
- `execution(ret pkg.Type.method(params))`: return type mandatory, `*` one name, `..` any params or any sub-packages. Also `within`, `@annotation`, `@within`, `target`, `this`, `args`, `bean`.
- `@Before` (guard, can throw), `@AfterReturning` (sees result), `@AfterThrowing` (sees exception, cannot swallow), `@After` (finally), `@Around` (full control; must `return pjp.proceed()`).
- Within one aspect: `@Around`, `@Before`, `@After`, `@AfterReturning`, `@AfterThrowing` precedence (5.2.7+); same-kind advice order undefined.
- `@Order`: lower value = higher precedence = outer layer; unordered = lowest precedence; equal = undefined.
- Retry must be outside the transaction; security outside the transaction saves connections.
- Spring AOP: runtime proxies, method execution only, beans only, no self-calls, no private/final. AspectJ: bytecode weaving (compile, post-compile, load-time), fields/constructors/self-calls/any object.
- `@Transactional` = `AnnotationTransactionAttributeSource` + `TransactionInterceptor` + advisor; rollback on `RuntimeException`/`Error`, commit on checked by default; transaction advisor defaults to lowest precedence.

## Key takeaways {#key-takeaways}

- AOP writes a cross-cutting concern once and applies it to many methods selected by a pointcut.
- Spring AOP works by handing callers a proxy; advice runs only when a call passes through that proxy.
- Pick the weakest advice that does the job; `@Around` is powerful and easy to get wrong.
- Several aspects nest by `@Order`: lower values wrap higher ones, and unspecified order is undefined.
- AspectJ weaving removes the proxy limits at the cost of a build or agent step.
- `@Transactional` is an ordinary around advice, so its failures — self-invocation, private methods, checked exceptions — follow directly from how AOP works.
