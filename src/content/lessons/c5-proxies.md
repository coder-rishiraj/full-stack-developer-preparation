---
summary: The object Spring injects is often not your class but a generated proxy standing in front of it. You will learn how JDK dynamic proxies and CGLIB proxies are built, why calls inside the same object skip them, how scoped proxies let a singleton use a request-scoped bean, and which Java features (final, private, static) a proxy cannot reach.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how a JDK dynamic proxy and a CGLIB subclass proxy intercept calls, and predict which one Spring creates
  - Debug a self-invocation bug and choose between the available fixes
  - Use AopContext.currentProxy() with exposeProxy and explain its costs
  - Design request- and session-scoped beans that are safely injected into singletons with scoped proxies
  - Identify methods and classes that a proxy cannot advise because of final, private, static or visibility rules
---

## Introduction

When a Spring bean has `@Transactional`, `@Cacheable`, `@Async` or a custom aspect on one of its methods, the object other beans receive is not an instance of your class as you wrote it. It is a **proxy**: a generated object with the same methods that runs extra logic and then forwards each call to your real object, the **target**.

Java offers no built-in way to intercept method calls on an existing object. A class's methods do what their bytecode says. Spring's answer is to put a different object in front of yours and make sure everyone talks to that one instead. This lesson explains the two ways Spring builds that object, and then the consequences — most of which show up as "my annotation is silently ignored" bugs.

The aspects that decide *what* the proxy does are covered in [[c5-aop]]. This lesson is about the proxy itself.

## Before you start

- [[d2-proxy]] — the Proxy design pattern: an object with the same interface as another that controls access to it.
- [[c5-aop]] — what advice and pointcuts are, and that Spring applies them through proxies.
- [[c5-bean-lifecycle]] — proxies are created by a `BeanPostProcessor` after a bean's initialization callbacks.
- [[c5-singleton-scope]], [[c5-prototype-scope]] and [[c5-web-scopes]] — needed for the scoped-proxy section.
- Basic reflection: a `java.lang.reflect.Method` object can be invoked on an instance with `method.invoke(target, args)`.

## The intuition

A proxy is a receptionist with exactly the same phone extensions as the person behind them. Callers dial the receptionist without knowing it, the receptionist does some work (logs the call, checks permissions, opens a transaction), and then transfers the call. Callers cannot tell the difference unless they look closely — check the type, or call from inside the office, where nobody goes through reception.

Spring builds that receptionist in one of two ways:

- If your class implements interfaces, Spring *can* create a brand-new class that implements the same interfaces. That is a **JDK dynamic proxy**.
- Otherwise, or when configured to, Spring creates a **subclass** of your class that overrides its methods. That is a **CGLIB proxy**.

Both lead to the same picture:

```mermaid title="Where the proxy sits"
flowchart LR
  Caller["Caller bean"] -->|"injected reference"| Proxy
  Proxy --> Chain["Interceptor chain (tx, cache, aspects)"]
  Chain --> Target["Target: your object"]
  Target -->|"this.other()"| Target
```

The last arrow is the source of the most common proxy bug: a call from the target to itself never goes back through the proxy.

## JDK dynamic proxy versus CGLIB {#c5-jdk-vs-cglib}

Spring creates proxies in two different ways. A **JDK dynamic proxy** is a class generated at runtime by `java.lang.reflect.Proxy` that implements a list of interfaces and sends every call to one handler. A **CGLIB proxy** is a runtime-generated subclass of the target's class that overrides its methods. Both stand in front of a target, but they differ in what type the proxy has, what methods they can intercept, and what they require of your class.

### JDK dynamic proxies

Since Java 1.3, the JDK can generate, at runtime, a class that implements any set of interfaces. Every method call on an instance of that class goes to a single `InvocationHandler.invoke(proxy, method, args)` method. The handler decides what to do — typically some work, then `method.invoke(target, args)`.

The following program builds one by hand. It needs nothing but the JDK, and it shows exactly what Spring does for an interface-based bean, including the self-invocation problem covered next.

```java title="Main.java"
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

interface OrderService {
    void place(String id);
    void save(String id);
}

class OrderServiceImpl implements OrderService {
    public void place(String id) {
        System.out.println("  target.place(" + id + ")");
        save(id); // this.save(...): a plain call on the target, not on the proxy
    }
    public void save(String id) {
        System.out.println("  target.save(" + id + ")");
    }
}

public class Main {
    public static void main(String[] args) {
        OrderService target = new OrderServiceImpl();
        InvocationHandler handler = (proxy, method, methodArgs) -> {
            System.out.println("[advice] before " + method.getName());
            Object result = method.invoke(target, methodArgs);
            System.out.println("[advice] after  " + method.getName());
            return result;
        };
        OrderService proxy = (OrderService) Proxy.newProxyInstance(
                OrderService.class.getClassLoader(),
                new Class<?>[] {OrderService.class},
                handler);

        System.out.println("proxy is OrderService?     " + (proxy instanceof OrderService));
        System.out.println("proxy is OrderServiceImpl? " + (proxy instanceof OrderServiceImpl));
        System.out.println("call proxy.place:");
        proxy.place("A-1");
        System.out.println("call proxy.save:");
        proxy.save("A-2");
    }
}
```

```output
proxy is OrderService?     true
proxy is OrderServiceImpl? false
call proxy.place:
[advice] before place
  target.place(A-1)
  target.save(A-1)
[advice] after  place
call proxy.save:
[advice] before save
  target.save(A-2)
[advice] after  save
```

Three things to notice:

1. The proxy **is an `OrderService` but not an `OrderServiceImpl`**. It is a sibling of your class, not a subclass. Injecting the bean by its concrete class (`@Autowired OrderServiceImpl service`) fails with a `BeanNotOfRequiredTypeException` when a JDK proxy is used — one reason Spring Boot defaults to CGLIB.
2. Only interface methods exist on the proxy. A public method on `OrderServiceImpl` that is not declared in an interface cannot be called through the proxy at all, so it cannot be advised.
3. When `place` calls `save`, there is no `[advice] before save` line. That is self-invocation.

Spring's `JdkDynamicAopProxy` is an `InvocationHandler` whose `invoke` builds the interceptor chain for the method and runs it, as described in [[c5-around-advice]].

### CGLIB proxies

CGLIB (Code Generation Library) generates bytecode for a **subclass** of the target class at runtime. The subclass overrides each overridable method so that it calls the interceptor chain, which eventually invokes the method on the separate target object. Spring ships a repackaged copy inside `spring-core` (`org.springframework.cglib`), so no extra dependency is needed.

Because the proxy is a subclass, it is an instance of your class and of all its interfaces, so injection by concrete class works and public methods not declared in any interface can be advised. The limits come from what a subclass cannot do:

- It cannot extend a `final` class.
- It cannot override `final`, `private` or `static` methods.
- It needs to be instantiated. Since Spring 4.0, Spring uses **Objenesis** to create the proxy instance without calling your constructor, so a constructor with side effects runs only once (for the target), and a class without a no-argument constructor can still be proxied. The proxy's own fields are therefore left at their default values (`null`, `0`); this matters in [[c5-final-methods-aop]].

There is still a **separate target object**. The CGLIB proxy does not run your methods on itself; it forwards to the target, just as the JDK proxy does. That is why self-invocation is bypassed with both proxy kinds.

### Which one Spring picks

| Situation | Proxy created |
|---|---|
| Plain Spring Framework, bean implements at least one interface (not just marker interfaces like `Serializable`) | JDK dynamic proxy |
| Plain Spring Framework, bean implements no interfaces | CGLIB |
| `proxyTargetClass = true` anywhere in the configuration | CGLIB |
| Spring Boot 2.0 and later (`spring.aop.proxy-target-class=true` by default) | CGLIB |

The details of that switch are in [[c5-proxy-target-class]].

### Recognising them at runtime

Printing `bean.getClass().getName()` tells you which kind you have. A JDK proxy on Java 17 or 21 prints a name like `jdk.proxy2.$Proxy58` (older JDKs used `com.sun.proxy.$Proxy58`). A Spring 6 CGLIB proxy prints `com.shop.OrderService$$SpringCGLIB$$0`; Spring 5 and earlier produced `OrderService$$EnhancerBySpringCGLIB$$1a2b3c`. Programmatically, `AopUtils.isAopProxy(bean)`, `AopUtils.isJdkDynamicProxy(bean)` and `AopUtils.isCglibProxy(bean)` answer the question, and `AopProxyUtils.ultimateTargetClass(bean)` gives your class.

### Comparing them

| | JDK dynamic proxy | CGLIB |
|---|---|---|
| Mechanism | new class implementing the interfaces | generated subclass |
| Requires | at least one interface | non-final class |
| Interceptable methods | interface methods | non-final, non-private, non-static methods |
| Injectable as concrete class | no | yes |
| Constructor called for proxy | n/a | no (Objenesis) |
| Startup cost | very low | bytecode generation per class; small |

Performance per call is similar on modern JVMs; neither is a reason to choose. The deciding factors are type compatibility and what you need to intercept. For ahead-of-time compiled native images ([[c6-graalvm-native]]), Spring Boot 3 generates the CGLIB proxy classes at build time, because a native image cannot define new classes at runtime.

```quiz
Q: A bean `PaymentServiceImpl implements PaymentService` has `@Transactional` methods. In a plain Spring Framework app (not Boot, default settings), another bean declares `@Autowired PaymentServiceImpl payments`. What happens?
- [ ] It works; Spring injects the target object instead of the proxy
- [x] Startup fails, because the JDK proxy implements `PaymentService` but is not a `PaymentServiceImpl`
- [ ] It works, but transactions are ignored
> With an interface present and default settings, Spring creates a JDK dynamic proxy. That proxy's class implements `PaymentService` and extends `java.lang.reflect.Proxy`, so it cannot be assigned to `PaymentServiceImpl` and injection fails. Injecting the interface, or switching to class-based proxies, fixes it.
```

## The self-invocation bypass {#c5-self-invocation}

**Self-invocation** is when a method of a bean calls another method of the same bean through `this` — explicitly or, as is usual, implicitly. The call goes straight from the target object to itself, so the proxy in front of the bean is never involved, and **no advice runs on the inner method**. `@Transactional`, `@Cacheable`, `@Async`, `@Retryable` and custom aspects on that inner method are silently ignored. There is no error and no warning.

The program in [[c5-jdk-vs-cglib]] shows it: `proxy.save(...)` prints advice lines, but `save` called from inside `place` does not.

### Why it happens

The caller holds a reference to the proxy. The proxy calls `place` on the target. Inside the target, `save(id)` means `this.save(id)`, and `this` is the target, not the proxy. The proxy has no way to see a call that never reaches it. CGLIB proxies behave the same way, because they forward to a separate target object, and inside that object `this` is still the target.

```mermaid title="Two calls, only one advised"
sequenceDiagram
  participant C as Caller
  participant P as Proxy
  participant T as Target
  C->>P: place()
  P->>P: advice for place
  P->>T: place()
  T->>T: this.save() — no advice
  T-->>P: return
  P-->>C: return
```

### What it breaks in practice

- `@Transactional(propagation = REQUIRES_NEW)` on an inner method expected to commit independently (an audit record, say) runs in the outer transaction — or in no transaction if the outer method has none.
- `@Async` on an inner method runs synchronously on the caller's thread.
- `@Cacheable` on an inner lookup never caches.
- A `@Transactional` method called from a non-transactional method of the same class runs without a transaction, so each repository call commits on its own; a failure halfway leaves partial data.

### Fixes, in order of preference

**1. Move the method to another bean.** This is the cleanest fix and usually reveals a design improvement: the inner method had a different responsibility. `OrderService` calls `orderWriter.saveOne(o)`, and `OrderWriter` is a separate bean with its own proxy.

**2. Inject the proxy into the bean itself.** Ask Spring for the bean and call through that reference:

```java title="Self-injection (fragment; needs Spring)"
@Service
public class OrderService {
    private final OrderService self;

    // @Lazy injects a lazy-resolution proxy, avoiding a circular reference at startup
    public OrderService(@Lazy OrderService self) {
        this.self = self;
    }

    public void importAll(List<Order> batch) {
        batch.forEach(self::saveOne); // goes through the proxy
    }

    @Transactional
    public void saveOne(Order o) { /* ... */ }
}
```

Constructor self-injection without `@Lazy` is a circular dependency and fails. Field self-injection (`@Autowired private OrderService self;`) has been supported since Spring 4.3 but relies on circular-reference resolution, which Spring Boot 2.6 and later disable by default ([[c5-allow-circular-references]]). An `ObjectProvider<OrderService>` field with `getObject()` at call time also works.

**3. `AopContext.currentProxy()`.** Look up the current proxy from a thread-local. It works but couples the class to Spring AOP; see [[c5-expose-proxy]].

**4. Programmatic API.** For transactions, `TransactionTemplate` inside the method sidesteps proxies entirely.

**5. AspectJ weaving.** With `@EnableTransactionManagement(mode = AdviceMode.ASPECTJ)` and real weaving, advice is part of the class bytecode, so self-calls are advised ([[c5-spring-aop-vs-aspectj]]).

### Related trap: calls during initialization

A bean's `@PostConstruct` method runs before the bean is wrapped in its proxy ([[c5-bean-lifecycle]]). Calling a `@Transactional` method from `@PostConstruct` is a self-invocation on the raw target, so it has no transaction. Run such work from an `ApplicationReadyEvent` listener or a `SmartLifecycle` bean, calling the proxied bean.

```quiz
Q: `ReportService.generate()` calls `this.loadData()`, which is annotated `@Cacheable("reports")`. Callers always call `generate()`. Why is the cache never hit?
- [ ] `@Cacheable` requires the method to be `final`
- [x] The internal call bypasses the proxy, so the caching interceptor never runs for `loadData`
- [ ] CGLIB proxies do not support caching, only JDK proxies do
> Caching is advice applied by the proxy. `generate()` goes through the proxy, but `this.loadData()` is a direct call on the target. Both proxy kinds behave the same. Moving `loadData` to another bean, or calling it through an injected self-reference, fixes it.
```

## AopContext.currentProxy and exposeProxy {#c5-expose-proxy}

`AopContext.currentProxy()` is a static method that returns the proxy through which the current method was called. It lets a target object call its own methods *through* the proxy, so advice applies — a direct fix for [[c5-self-invocation]]. It only works when **`exposeProxy`** is enabled, because by default Spring does not record the proxy anywhere the target can reach.

### How it works

When `exposeProxy` is true, the proxy stores itself in a `ThreadLocal` (inside `AopContext`) at the start of each call and restores the previous value when the call finishes. Code running inside the target on the same thread can read it:

```java title="Using the exposed proxy (fragment; needs Spring)"
@Configuration
@EnableAspectJAutoProxy(exposeProxy = true)
public class AopConfig {}

@Service
public class OrderService {
    public void importAll(List<Order> batch) {
        OrderService proxy = (OrderService) AopContext.currentProxy();
        for (Order o : batch) {
            proxy.saveOne(o); // through the proxy: each call gets its own transaction
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveOne(Order o) { /* ... */ }
}
```

If `exposeProxy` is false, or if the method was not called through a proxy at all, `currentProxy()` throws `IllegalStateException` with a message telling you to set `exposeProxy` to true.

Setting it on `@EnableAspectJAutoProxy` applies to the shared auto-proxy creator, so it also covers `@Transactional` and other advisors that creator handles. In XML the equivalent is `<aop:aspectj-autoproxy expose-proxy="true"/>`.

### Limits

- **Same thread only.** The value lives in a `ThreadLocal`. Code running on another thread — inside `CompletableFuture.supplyAsync`, a parallel stream or an `@Async` method — does not see it.
- **Only during a proxied call.** In a constructor, in `@PostConstruct`, or in a method called directly on the target, there is no current proxy.
- **The cast must match the proxy kind.** With a JDK proxy, cast to the interface; casting to the implementation class throws `ClassCastException`.
- **Cost.** Every advised call on every proxy from that creator does a `ThreadLocal` set and restore. Small, but paid everywhere.

### Should you use it?

It works, but it makes business code depend on `org.springframework.aop.framework.AopContext` and on knowing it is proxied, which is exactly what AOP was meant to hide. Unit tests that call the class without a Spring context throw at the `currentProxy()` line. Moving the method to a separate bean, or self-injection, keep the class a plain Java object. Reach for `exposeProxy` mainly in legacy code where restructuring is not practical.

```quiz
Q: A method calls `AopContext.currentProxy()` inside a lambda passed to `CompletableFuture.runAsync(...)`. exposeProxy is enabled. What happens?
- [ ] It returns the proxy, because exposeProxy makes it globally available
- [x] It throws IllegalStateException, because the proxy is stored in a ThreadLocal of the calling thread
- [ ] It returns the target object instead of the proxy
> The proxy is placed in a ThreadLocal on the thread executing the proxied call. `runAsync` runs the lambda on a pool thread where nothing was set, so `currentProxy()` finds nothing and throws. Obtain the proxy before handing work to another thread.
```

## Scoped proxies {#c5-scoped-proxies}

A **scoped proxy** solves a different problem from AOP. It lets a long-lived bean, typically a singleton, hold a reference to a shorter-lived bean — request-scoped, session-scoped, or prototype — and always reach the *current* instance. The injected object is a proxy that, on each method call, looks up the right target from its scope and forwards the call.

### The problem

A singleton is created once, at startup, and its dependencies are injected once. Suppose it needs a `CurrentUser` bean that is request-scoped: one per HTTP request. At startup there is no request, so injection fails with an exception saying the scope is not active for the current thread. Even if it worked, the singleton would keep the first instance forever, and every later request would see the wrong user.

### The solution

Mark the shorter-lived bean with a proxy mode:

```java title="A request-scoped bean injected into a singleton (fragment; Spring Boot web app)"
@Component
@Scope(value = WebApplicationContext.SCOPE_REQUEST, proxyMode = ScopedProxyMode.TARGET_CLASS)
public class CurrentUser {
    private String username;
    public String username() { return username; }
    public void setUsername(String u) { this.username = u; }
}

@Service // singleton
public class AuditService {
    private final CurrentUser currentUser; // actually a scoped proxy

    public AuditService(CurrentUser currentUser) { this.currentUser = currentUser; }

    public void record(String action) {
        // On each call the proxy fetches the CurrentUser bound to this request's thread
        log.info("{} did {}", currentUser.username(), action);
    }
}
```

At startup Spring injects a singleton proxy of type `CurrentUser`. Each call such as `currentUser.username()` makes the proxy ask the request scope for the current instance (creating it on first access in that request) and delegate. Two concurrent requests calling `record` see their own users, because the request scope is bound to the thread handling each request.

`@RequestScope`, `@SessionScope` and `@ApplicationScope` are shortcuts that default to `proxyMode = TARGET_CLASS`. `ScopedProxyMode.INTERFACES` creates a JDK proxy instead, and `NO` (the default for plain `@Scope`) creates none.

### How it is built

When Spring sees a scoped bean with a proxy mode, it registers two bean definitions: the real one under a hidden name (`scopedTarget.currentUser`), and a singleton proxy under the original name. The proxy's target source calls `beanFactory.getBean("scopedTarget.currentUser")` on every invocation, and the scope decides which instance to return.

### Prototype beans and scoped proxies

You can put a scoped proxy on a prototype bean, but the result surprises people: because the proxy calls `getBean` on **every method call**, and a prototype gives a new instance every time, **each method call gets a new object**. Calling `cart.add(item)` and then `cart.items()` operates on two different carts. When a singleton needs a fresh prototype per *use*, inject `ObjectProvider<T>` and call `getObject()` once per unit of work, or use `@Lookup` ([[c5-lookup-method]]).

### Pitfalls

- **Using it outside a request.** A call on a request-scoped proxy from a scheduled job or a thread pool throws `IllegalStateException` (no thread-bound request). Copy the needed values before handing work to another thread.
- **Identity checks and `getClass()`.** The injected object is the proxy, not the instance.
- **Mutable state in session-scoped beans** is shared by concurrent requests from the same user, so it needs thread-safe handling.

```quiz
Q: A prototype bean `Counter` is declared with `proxyMode = TARGET_CLASS` and injected into a singleton. The singleton calls `counter.increment()` twice and then prints `counter.value()`. What does it print, assuming the counter starts at 0?
- [ ] 2
- [ ] 1
- [x] 0
> Each method call on the scoped proxy fetches a new prototype instance. The two `increment()` calls changed two different objects that were then discarded, and `value()` runs on a third, fresh instance whose value is 0.
```

## proxy-target-class {#c5-proxy-target-class}

**`proxyTargetClass`** (written `proxy-target-class` in XML and Spring Boot properties) is the switch that decides whether Spring proxies a bean through its interfaces or through its class. When false, Spring creates a JDK dynamic proxy for a bean that implements interfaces and falls back to CGLIB only when it has none. When true, Spring always creates a CGLIB subclass proxy. [[c5-jdk-vs-cglib]] explains what each proxy can do; this section explains where the switch lives and what changes when you flip it.

### Where to set it

| Place | Default |
|---|---|
| `@EnableAspectJAutoProxy(proxyTargetClass = true)` | false |
| `@EnableTransactionManagement(proxyTargetClass = true)` | false |
| `@EnableCaching(proxyTargetClass = true)`, `@EnableAsync(proxyTargetClass = true)` | false |
| XML: `<aop:config proxy-target-class="true">`, `<tx:annotation-driven proxy-target-class="true"/>` | false |
| Spring Boot property `spring.aop.proxy-target-class` | **true** (since Boot 2.0) |
| Per bean: `@Scope(proxyMode = ScopedProxyMode.TARGET_CLASS)` | scoped proxies only |

There is one important subtlety: the `@EnableAspectJAutoProxy`, `@EnableTransactionManagement` and `<aop:...>` settings all configure the **same shared auto-proxy creator**, and Spring keeps the *strongest* setting. If any one of them asks for `proxyTargetClass = true`, every auto-proxy in that context becomes a CGLIB proxy. You cannot have JDK proxies for transactions and CGLIB for your aspects in the same context through these switches.

### Why Spring Boot changed the default

Spring Boot 2.0 switched the default to true because of a recurring failure: developers injected beans by concrete class, or added a public method not declared on an interface, and either injection failed or the method could not be advised. With CGLIB, the proxy has the same type as the class, so both cases work. To go back to JDK proxies in Boot, set `spring.aop.proxy-target-class=false`.

### What changes when you flip it to true

- Injection by concrete class works.
- Public methods not on any interface can be advised.
- `this(...)` pointcuts start matching the concrete class.
- Annotations declared only on an interface method: Spring Framework 5.0 and later detect `@Transactional` on interface methods for class-based proxies too, so this mostly works today; older versions needed the annotation on the class. Putting it on the implementation is still the clearest choice.
- `final` classes can no longer be proxied (startup fails), and `final` methods are silently not advised ([[c5-final-methods-aop]]). Kotlin classes are final by default, which is why Spring projects use the `kotlin-spring` (all-open) compiler plugin.

### What changes when you flip it to false

Beans with interfaces get JDK proxies, so any injection point using the concrete class breaks at startup, and public methods not declared on an interface lose their advice. In return, `final` classes that implement an interface can be proxied, and the proxy's behaviour is limited to the contract the interface defines. Some teams prefer that for the clearer boundary.

```quiz
Q: A plain Spring Framework app has `@EnableTransactionManagement` (defaults) and `@EnableAspectJAutoProxy(proxyTargetClass = true)`. A bean implementing an interface has `@Transactional` methods. Which proxy does it get?
- [ ] A JDK proxy, because @EnableTransactionManagement defaults to proxyTargetClass = false
- [x] A CGLIB proxy, because both annotations configure one shared auto-proxy creator and the stronger setting wins
- [ ] Two proxies, one per annotation, stacked on each other
> Both enable annotations register or upgrade the same auto-proxy creator, and Spring applies `proxyTargetClass = true` if any of them requests it. The bean gets a single CGLIB proxy containing both the transaction advisor and any matching aspects.
```

## final classes, methods and visibility {#c5-final-methods-aop}

A proxy can only intercept a method it can **override** (CGLIB) or **implement** (JDK). Java rules decide what that includes, and every method outside those rules is called directly on the target with **no advice and no warning at call time**. This section lists those rules and shows the most dangerous case: a `final` method on a CGLIB proxy.

### The rules

| Element | JDK dynamic proxy | CGLIB proxy |
|---|---|---|
| `final` class | proxied, if it implements an interface | **startup fails**: cannot subclass a final class |
| `final` method | not on the proxy unless declared in an interface | **not intercepted** (cannot be overridden) |
| `private` method | not intercepted | not intercepted |
| `static` method | not intercepted | not intercepted |
| package-private / `protected` method | not intercepted (not on an interface) | intercepted if the proxy can override it (same package for package-private) |
| `public` method not on an interface | not on the proxy | intercepted |

Spring's own `@Transactional` adds one more rule: before Spring Framework 6.0, it only applied to `public` methods even on CGLIB proxies. Since 6.0, `protected` and package-private methods on class-based proxies are transactional too.

### Why a final method is dangerous on a CGLIB proxy

A CGLIB proxy is a subclass. It inherits your `final` method unchanged, so a call to it executes your code **on the proxy object itself**, not on the target. And because Spring creates the proxy instance through Objenesis without running a constructor, the proxy's own fields are `null`. So a final method does not just lose its advice; it may run with every injected dependency missing.

The program below imitates that with a hand-written subclass proxy. It passes `null` to the superclass constructor to mimic a proxy whose fields were never initialized.

```java title="Main.java"
public class Main {
    static class OrderService {
        protected final String repo;
        OrderService(String repo) { this.repo = repo; }

        public void place(String id) {
            System.out.println("  place " + id + " using " + repo);
        }
        public final void cancel(String id) { // a subclass cannot override this
            System.out.println("  cancel " + id + " using " + repo);
        }
    }

    // What a CGLIB proxy amounts to: a subclass that overrides every method it can.
    // Spring creates it without running a real constructor, so its own fields stay empty;
    // here we pass null to get the same effect.
    static class OrderServiceProxy extends OrderService {
        private final OrderService target;
        OrderServiceProxy(OrderService target) { super(null); this.target = target; }

        @Override public void place(String id) {
            System.out.println("[tx] begin");
            target.place(id);
            System.out.println("[tx] commit");
        }
        // cancel(...) is final: no override possible, so no advice.
    }

    public static void main(String[] args) {
        OrderService bean = new OrderServiceProxy(new OrderService("orderRepo"));
        bean.place("A-1");
        bean.cancel("A-2");
    }
}
```

```output
[tx] begin
  place A-1 using orderRepo
[tx] commit
  cancel A-2 using null
```

`place` is overridden, so it gets the transaction and runs on the target, which has its repository. `cancel` is final: the call runs the inherited code on the proxy, outside any transaction, with `repo` set to `null`. In a real application that is a `NullPointerException` the first time `cancel` uses a dependency — confusing, because the constructor clearly assigned the field. When a final method belongs to an interface the bean implements, Spring logs a message at startup that it cannot proxy it; for other final methods it logs at debug level only.

### Private methods

A `private` method is invisible to a subclass and absent from interfaces, so neither proxy kind can intercept it. `@Transactional` or `@Cacheable` on a private method does nothing. And since private methods are only callable from inside the class, every call to them is self-invocation anyway. IntelliJ IDEA flags this case; the compiler does not.

### Static methods

Static methods belong to the class, not an object, so there is no instance call for a proxy to intercept.

### What to do

- Do not make Spring-managed service classes or their advised methods `final`. If a coding standard requires final classes, either exempt beans or use interface-based proxies.
- For Kotlin, apply the `kotlin-spring` plugin, which opens classes annotated with Spring stereotypes, `@Transactional`, `@Async` and similar.
- Put advice annotations on methods that are called through the proxy from other beans; treat private and static methods as never advised.
- If intercepting these methods is a real requirement, use AspectJ weaving ([[c5-spring-aop-vs-aspectj]]).

```quiz
Q: A CGLIB-proxied service has `public final void refund()` that uses an injected `PaymentGateway gateway`. Calling `refund()` through the injected bean throws NullPointerException on `gateway`. Why?
- [ ] The gateway bean was not created yet
- [ ] Final methods are called through reflection, which loses field values
- [x] The final method runs on the proxy object itself, whose fields were never initialized because Spring skips the constructor
> CGLIB cannot override a final method, so the inherited code runs on the proxy instance. Spring creates that instance with Objenesis without calling a constructor, so `gateway` on the proxy is `null`. The target object, which does have the gateway, is never involved.
```

## How it works internally

All Spring AOP proxies come from `ProxyFactory` (via `ProxyCreatorSupport` and `DefaultAopProxyFactory`). Given a target, its interfaces, a list of advisors and the `proxyTargetClass` and `exposeProxy` flags, the factory chooses `JdkDynamicAopProxy` or `ObjenesisCglibAopProxy` and asks it for a proxy object.

On each call the proxy:

1. Handles `equals`, `hashCode` and calls on the `Advised` interface (every Spring proxy can be cast to `Advised` to inspect its advisors).
2. If `exposeProxy` is set, puts itself into `AopContext`'s thread-local.
3. Obtains the target from its `TargetSource`. Usually a `SingletonTargetSource` returning the same object every time; scoped proxies use a source that calls `getBean` each time.
4. Gets the interceptor chain for this method from a per-method cache, built by matching each advisor's pointcut.
5. If the chain is empty, invokes the method directly on the target; otherwise runs a `ReflectiveMethodInvocation` (JDK) or `CglibMethodInvocation`, which calls each interceptor in turn and finally the target.
6. Restores the previous `AopContext` value.

The `AbstractAutoProxyCreator` family of `BeanPostProcessor`s calls the factory for each bean that has matching advisors, in `postProcessAfterInitialization`, or earlier in `getEarlyBeanReference` when a circular reference needs the proxy before initialization finishes. [[c5-container-internals]] shows where those hooks sit in the container.

## In real systems

You meet proxies mostly through their side effects. A stack trace through a service shows frames like `CglibAopProxy$DynamicAdvisedInterceptor.intercept` and `TransactionInterceptor.invoke` between your controller and your service. A debugger shows a field of type `OrderService$$SpringCGLIB$$0` whose own fields are `null`, which confuses people until they find the `CGLIB$CALLBACK_0` field holding the interceptor and, inside it, the target.

Teams typically settle a few conventions: never call advised methods on `this`; keep transactional entry points on separate beans from orchestration code; do not make bean classes `final`; and add a test asserting critical beans are proxies (`AopUtils.isAopProxy`). In tests, `@MockitoBean` (Spring Boot 3.4+, replacing `@MockBean`) replaces a bean with a Mockito mock, and the replacement is not wrapped by the same advice as the real bean — a test that mocks a transactional service does not test its transactions.

## Trade-offs and alternatives

Proxies let Spring add behaviour without changing your classes or your build. The price is a set of rules that are invisible in source code: calls on `this`, private and final methods, objects created with `new` and calls during initialization are not advised. The rules are easy to learn but easy to forget, and their failures are silent.

The alternatives each move the cost somewhere else: AspectJ weaving removes the rules but adds a compiler or Java agent; explicit decorators ([[d2-decorator]]) are visible but must be written per interface; programmatic APIs such as `TransactionTemplate` make boundaries explicit at the cost of some boilerplate.

## Common mistakes

- **Expecting `this.method()` to be advised.** Call through another bean or an injected proxy.
- **Injecting the implementation class with JDK proxies.** Inject the interface, or use class-based proxies.
- **Final classes or methods on beans with advice.** Startup failure for the class; silent no-advice and possibly `null` fields for the method.
- **Annotating private methods.** Nothing happens.
- **Calling advised methods from `@PostConstruct`.** The proxy does not exist yet for that bean.
- **Scoped proxy on a prototype**, expecting one instance per injection point. It is one instance per method call.
- **`AopContext.currentProxy()` without `exposeProxy`**, or on another thread. It throws.

## Interview perspective

**"How does Spring AOP work internally?"** A `BeanPostProcessor` wraps beans whose methods match advisors in a JDK or CGLIB proxy; the proxy runs a chain of `MethodInterceptor`s and then the target. Name `InvocationHandler` for JDK proxies and subclassing for CGLIB.

**"JDK proxy or CGLIB — which does Spring use?"** Framework default: JDK if there is an interface, else CGLIB; Boot default: CGLIB via `spring.aop.proxy-target-class=true`. Explain the type consequence (JDK proxy is not an instance of the class).

**"Why is my `@Transactional` ignored?"** Walk through the list: self-invocation, private method, final method or class, object created with `new`, called from `@PostConstruct`, pre-6.0 non-public method.

**Follow-ups:** how to fix self-invocation (separate bean, `@Lazy` self-injection, `ObjectProvider`, `exposeProxy`, `TransactionTemplate`, AspectJ); how a singleton safely uses a request-scoped bean (scoped proxy); what `proxyTargetClass` changes.

## Practice

1. Extend the JDK proxy program so the handler measures how long each call takes. Then add a `findAll` method to the implementation but not the interface, and explain why it cannot be called through the proxy.
2. Fix the self-invocation in the JDK proxy program by giving `OrderServiceImpl` a reference to the proxy and calling `save` through it. Confirm the advice lines now appear for both methods.
3. Design a `TenantContext` request-scoped bean used by three singleton services. Which proxy mode would you use, and what happens if a `@Scheduled` job calls one of those services?
4. A colleague wants all classes final by policy. List what breaks in a Spring Boot app and propose a policy that keeps the intent.

## Quick revision {#quick-revision}

- Spring injects a proxy in front of the target when advice applies; the proxy runs interceptors, then calls the target.
- JDK dynamic proxy: implements the bean's interfaces, `InvocationHandler`, not an instance of the class, intercepts interface methods only.
- CGLIB: generated subclass, created via Objenesis (no constructor, empty fields), intercepts non-final, non-private, non-static methods; cannot proxy final classes.
- Framework default: JDK if interfaces, else CGLIB. Boot 2.0+: CGLIB (`spring.aop.proxy-target-class=true`). Any `proxyTargetClass=true` on the shared creator applies to all.
- Self-invocation: `this.x()` skips the proxy for both kinds; fix with a separate bean, `@Lazy` self-injection, `ObjectProvider`, `AopContext.currentProxy()`, `TransactionTemplate`, or AspectJ.
- `exposeProxy=true` puts the proxy in a `ThreadLocal`; `currentProxy()` throws if not enabled or on another thread.
- Scoped proxy: singleton proxy that fetches `scopedTarget.<name>` from the scope on every call. `@RequestScope`/`@SessionScope` default to `TARGET_CLASS`. On prototypes: new instance per method call.
- Class names: `jdk.proxy2.$ProxyNN` (JDK 16+), `X$$SpringCGLIB$$0` (Spring 6).
- `@Transactional` on protected/package-private methods works with class proxies since Spring 6.0; private never.

## Key takeaways {#key-takeaways}

- The bean other beans receive is often a proxy, and advice runs only for calls that pass through it.
- JDK proxies implement interfaces; CGLIB proxies subclass the class. Spring Boot uses CGLIB by default.
- Calls on `this` skip the proxy with either kind; the cleanest fix is moving the method to another bean.
- `exposeProxy` and `AopContext.currentProxy()` work but tie business code to Spring AOP.
- Scoped proxies let singletons reach the current request, session or prototype instance on every call.
- Final, private and static methods are never advised, and a final method on a CGLIB proxy can even run with `null` fields.
