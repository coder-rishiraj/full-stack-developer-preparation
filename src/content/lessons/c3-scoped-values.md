---
summary: A scoped value passes data such as a request id or the current user down a call chain, and into structured subtasks, without adding parameters — and unlike a ThreadLocal it is immutable, bounded to a block, and cheap to share with many virtual threads. You will learn the `ScopedValue` API (final since JDK 25), how it compares with `ThreadLocal`, and how to design an immutable request context.
difficulty: advanced
minutes: 45
objectives:
  - Explain the problem of passing implicit context through deep call chains and why ThreadLocal is a flawed answer
  - Use `ScopedValue.where(...).run/call`, `get`, `isBound` and `orElse` correctly, including nested rebinding
  - Compare ScopedValue and ThreadLocal on mutability, lifetime, inheritance and cost
  - Trace how bindings are inherited by `StructuredTaskScope` subtasks and why plain threads do not see them
  - Design an immutable request-context record and avoid sharing mutable state through a scoped value
---

## Introduction

A web request arrives. Deep inside the code that handles it — five or ten method calls down — a logging call wants the request id, a repository wants the tenant id, and an authorisation check wants the current user. None of the methods in between care about these values. Threading them through every signature (`placeOrder(cart, requestId, tenant, user)`) clutters the code and breaks every time a new value is needed; and some of the methods in between belong to a framework or library whose signatures you cannot change.

What you want is **implicit context**: a value set once near the top of the call chain and readable anywhere below it, for the duration of that chain only. For decades Java's answer was `ThreadLocal` — a variable with one value per thread. It works, but it has three long-standing problems: values are mutable from anywhere, they live until someone remembers to remove them, and inheriting them into child threads means copying. Those problems become serious with [[c3-virtual-threads]], where a server may run a million threads.

A **scoped value** (`java.lang.ScopedValue`) is the modern replacement for that use case. You **bind** a value for the duration of a block; code called from inside the block, directly or indirectly, can read it; when the block exits the binding disappears automatically. The value cannot be changed — only shadowed by a new binding in a nested block. Scoped values were previewed from JDK 21 to JDK 24 and became a **final, permanent API in JDK 25** (JEP 506), so the plain programs in this lesson compile without any flags on JDK 25 or later. The sections on inheritance use [[c3-structured-concurrency|`StructuredTaskScope`]], which is still a preview in JDK 26 and needs `--enable-preview`. The in-browser runner here is OpenJDK 21, where scoped values were a preview with a slightly different API, so these programs will not compile there; the outputs shown come from OpenJDK 26.0.1.

## Before you start

- **ThreadLocal** — per-thread variables and their typical uses. See [[c3-threadlocal]].
- **Virtual threads** — why there can be very many threads, and why per-thread memory matters. See [[c3-virtual-threads]] and [[c3-vt-threadlocal]].
- **Lambdas and records** — passing a `Runnable` or `Callable`, and defining an immutable `record`.
- **Immutability** — why immutable objects are safe to share between threads. See [[c3-immutable-state]].

## The intuition

Think of a scoped value as a **parameter that every method in a dynamic call chain receives invisibly**. When you write

```java
ScopedValue.where(USER, alice).run(() -> service.handle());
```

it is as if `handle` — and everything `handle` calls, all the way down — received an extra hidden argument `USER = alice`. When `run` returns, the hidden argument is gone, exactly as a parameter goes away when its method returns.

That picture explains the rules. Parameters are read-only to the callee, so scoped values have no `set` method. A callee can call another method with a *different* argument, so nested code can rebind a scoped value for its own callees without affecting the caller. And parameters do not leak into unrelated calls, so a binding is invisible outside its block and to threads that are not part of the call tree. The analogy stops at one point: a real parameter is passed explicitly and the compiler checks it, while reading an unbound scoped value is a run-time error (`NoSuchElementException`).

## The ScopedValue API

A scoped value is declared once, usually as a `static final` field that acts as the key:

```java
static final ScopedValue<RequestContext> CONTEXT = ScopedValue.newInstance();
```

The field never holds the value itself; it is the handle used to bind and look up values. The core methods are:

| Method | Purpose |
|---|---|
| `ScopedValue.where(key, value)` | Creates a `Carrier` — a set of bindings not yet in effect. Chain `.where(...)` to bind several keys |
| `carrier.run(Runnable)` | Runs the code with the bindings in effect |
| `carrier.call(CallableOp)` | Same, but returns a value; may throw a checked exception declared by the lambda |
| `key.get()` | Reads the current binding; throws `NoSuchElementException` if unbound |
| `key.isBound()` | Whether the current thread has a binding |
| `key.orElse(other)` | The binding, or `other` if unbound (since JDK 25, `other` may not be `null`) |
| `key.orElseThrow(supplier)` | The binding, or throw a chosen exception |

A complete program, where a logger deep in the call chain reads the request context:

```java title="RequestDemo.java"
public class RequestDemo {
    record RequestContext(String requestId, String user) {}

    static final ScopedValue<RequestContext> CONTEXT = ScopedValue.newInstance();

    public static void main(String[] args) {
        System.out.println("bound before? " + CONTEXT.isBound());
        handle(new RequestContext("r-1", "alice"));
        handle(new RequestContext("r-2", "bob"));
        System.out.println("bound after? " + CONTEXT.isBound());
    }

    static void handle(RequestContext ctx) {
        ScopedValue.where(CONTEXT, ctx).run(() -> {
            log("loading cart");
            new OrderService().placeOrder();
        });
    }

    static class OrderService {
        void placeOrder() {               // no context parameter needed
            log("placing order");
            ScopedValue.where(CONTEXT, new RequestContext(CONTEXT.get().requestId(), "system"))
                       .run(() -> log("audit write"));
            log("order placed");
        }
    }

    static void log(String msg) {
        RequestContext c = CONTEXT.get();
        System.out.println("[" + c.requestId() + " " + c.user() + "] " + msg);
    }
}
```

```output
bound before? false
[r-1 alice] loading cart
[r-1 alice] placing order
[r-1 system] audit write
[r-1 alice] order placed
[r-2 bob] loading cart
[r-2 bob] placing order
[r-2 system] audit write
[r-2 bob] order placed
bound after? false
```

Trace the first request. `handle` binds `CONTEXT` to `r-1/alice` and runs the lambda. `log` and `placeOrder` read it without receiving it as a parameter. Inside `placeOrder`, the audit write needs to run as `system`, so it **rebinds** `CONTEXT` for a nested block; `log` inside that block sees `system`. When the nested `run` returns, the outer binding is visible again — "order placed" is logged as `alice`. When the outer `run` returns, nothing is bound, which is why the second request starts clean and the final line prints `false`. No `remove()` call appears anywhere: the block structure does the cleanup.

## ScopedValue vs ThreadLocal {#c3-scoped-vs-threadlocal}

`ScopedValue` and `ThreadLocal` both let code read a value without receiving it as a parameter, but they make opposite design choices. A `ThreadLocal` is a **mutable per-thread variable** with an unbounded lifetime; a `ScopedValue` is an **immutable binding with a lifetime bounded by a block**. Knowing the differences tells you which to use.

### Mutability

Any code that can see a `ThreadLocal` can call `set`, at any time. Reading code therefore has to assume the value may have been changed by some method it called — the data flow is invisible. A scoped value has no `set`; within a block the value is fixed, and the only way to change what callees see is a nested `where(...).run(...)`, which is visible in the code and automatically undone.

### Lifetime and leaks

A `ThreadLocal` value lives until `remove()` is called or the thread dies. In a thread pool, threads never die, so forgetting `remove()` leaks the value into the next task:

```java title="TLLeak.java"
import java.util.concurrent.*;

public class TLLeak {
    static final ThreadLocal<String> USER = new ThreadLocal<>();

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        pool.submit(() -> {
            USER.set("alice");                  // never removed
            System.out.println("task 1 sees " + USER.get());
        }).get();
        pool.submit(() -> System.out.println("task 2 sees " + USER.get())).get();
        pool.shutdown();
    }
}
```

```output
task 1 sees alice
task 2 sees alice
```

Task 2 belongs to a different request but sees Alice's identity — a security bug in a real server. The fix with `ThreadLocal` is a disciplined `try { set } finally { remove }`. With a scoped value the bug cannot be written: the binding ends when `run` returns, whatever happens.

### Inheritance and cost

To pass a thread-local value to a child thread you use `InheritableThreadLocal`, which **copies** every inheritable value into each new thread at creation. With a million virtual threads that is a million copies, and because the values are mutable the copies can then drift apart. Scoped-value bindings are shared, not copied: a subtask of a `StructuredTaskScope` reads the same immutable binding as its parent, at essentially zero cost. That works only because the binding cannot change and cannot outlive the parent's block — exactly the guarantees structured concurrency provides. See [[c3-scoped-inheritance]].

Reading a scoped value is also designed to be fast: the JVM caches recent lookups per thread, and repeated `get()` calls in a loop are typically comparable to reading a field. Precise numbers depend on the JDK version and workload.

### Side by side

| | `ThreadLocal` | `ScopedValue` |
|---|---|---|
| Write | `set` anywhere, anytime | Bind with `where(...).run/call` only |
| Lifetime | Until `remove()` or thread death | Until the block exits |
| Leak risk in pools | High if `remove()` is forgotten | None |
| Child threads | `InheritableThreadLocal` copies values | Shared with structured subtasks, no copy |
| Status | Since JDK 1.2 | Final since JDK 25 |

### When ThreadLocal is still right

`ThreadLocal` remains the right tool when you genuinely need **per-thread mutable state** that persists across tasks — for example, caching an expensive non-thread-safe object such as a `MessageDigest` per pool thread, or a framework that must work on JDK versions before 25. Note that per-thread caches are pointless with virtual threads, which are created per task; [[c3-vt-threadlocal]] covers that. For one-way, request-scoped context, prefer scoped values.

## Inheritance into structured subtasks {#c3-scoped-inheritance}

**Inheritance** here means that subtasks forked inside a `StructuredTaskScope` automatically see the scoped-value bindings that were in effect when the scope was opened. Nothing is copied or passed: the child threads read the parent's bindings directly. This is how a request id bound by a handler reaches every concurrent call the handler makes.

```java title="Inherit.java"
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Joiner;

public class Inherit {
    static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

    public static void main(String[] args) throws Exception {
        ScopedValue.where(REQUEST_ID, "r-42").call(() -> {
            try (var scope = StructuredTaskScope.open(Joiner.<String>allSuccessfulOrThrow())) {
                scope.fork(() -> "user lookup in " + REQUEST_ID.get());
                scope.fork(() -> ScopedValue.where(REQUEST_ID, "r-42/retry")
                        .call(() -> "child rebinds to " + REQUEST_ID.get()));
                scope.join().forEach(System.out::println);
            }
            System.out.println("parent still sees " + REQUEST_ID.get());

            Thread plain = Thread.ofVirtual().start(
                    () -> System.out.println("plain thread bound? " + REQUEST_ID.isBound()));
            plain.join();
            return null;
        });
    }
}
```

```output
user lookup in r-42
child rebinds to r-42/retry
parent still sees r-42
plain thread bound? false
```

Run it with `java --enable-preview --source 26 Inherit.java` on JDK 26. Four behaviours are visible:

1. **Subtasks inherit.** The first subtask runs in a different (virtual) thread, yet `REQUEST_ID.get()` returns `r-42`.
2. **Children can rebind for themselves.** The second subtask binds a new value for its own nested block. That is its private business.
3. **Rebinding never flows upward.** After the scope, the parent still sees `r-42`. Bindings are a stack per thread; a child's nested binding cannot touch the parent's.
4. **Unstructured threads do not inherit.** A thread started with `Thread.ofVirtual().start` — or a task submitted to an `ExecutorService` — sees no binding. This is deliberate: such a thread could outlive the `call` block, and then it would hold a binding whose block had already ended.

### Why inheritance is safe only with structure

Sharing a binding with another thread is sound only if that thread is guaranteed to finish before the binding ends. `StructuredTaskScope` guarantees exactly that: the scope is opened and closed inside the binding's block, and `close()` waits for every subtask. The runtime enforces it: the scope captures the bindings at `open()`, and if the owner tries to fork while a *different* set of bindings is in effect — for example, forking from inside a nested `where(...).run(...)` that began after `open()` — `fork` throws `StructureViolationException`.

```java
try (var scope = StructuredTaskScope.open()) {
    ScopedValue.where(K, "x").run(() -> scope.fork(() -> 1));  // StructureViolationException
    scope.join();
}
```

The fix is to bind first and open the scope inside the binding, so the scope's bindings and the fork's bindings are the same.

```mermaid title="Bindings shared down a task tree"
flowchart TD
    B["where(REQUEST_ID, r-42).call(...) on handler thread"]
    B --> S["StructuredTaskScope.open() captures bindings"]
    S --> C1["subtask 1 reads r-42"]
    S --> C2["subtask 2 rebinds r-42/retry for its own block"]
    B --> P["Thread.ofVirtual().start: no binding"]
```

## Immutable request context {#c3-scoped-immutability}

An **immutable request context** is a single object, created once when a request enters the system, that holds everything downstream code needs to know about the request — id, user, tenant, deadline, locale — and that never changes afterwards. Binding such an object to one scoped value is the idiomatic way to carry request context in modern Java.

### Why the bound value must itself be immutable

`ScopedValue` guarantees that the **binding** cannot change: nobody can make `CONTEXT` point at a different object within the block. It does not, and cannot, make the **object** immutable. If you bind a mutable object, every subtask shares one mutable object across threads, which brings back all the problems of [[c3-shared-mutable-state]]:

```java
// Do not do this: one ArrayList shared by every subtask
static final ScopedValue<List<String>> WARNINGS = ScopedValue.newInstance();

ScopedValue.where(WARNINGS, new ArrayList<>()).run(() -> {
    // two subtasks calling WARNINGS.get().add(...) concurrently is a data race on ArrayList
});
```

Concurrent `add` calls on an `ArrayList` can lose elements or corrupt its internal array. The scoped value made sharing easy; it did nothing to make it safe.

### Designing the context

A Java `record` with immutable components is the natural shape:

```java
import java.time.Instant;
import java.util.Set;

public record RequestContext(String requestId, String userId, String tenantId,
                             Set<String> roles, Instant deadline) {
    public RequestContext {
        roles = Set.copyOf(roles);   // defensive, unmodifiable copy
    }

    public RequestContext asSystemUser() {
        return new RequestContext(requestId, "system", tenantId, Set.of("ADMIN"), deadline);
    }
}
```

Three design points are at work. Record fields are `final`, so the references cannot change. The compact constructor replaces the incoming `roles` with `Set.copyOf`, an unmodifiable copy, so a caller that keeps a reference to its own mutable set cannot change the context later. And "changes" are expressed as methods returning a **new** context — `asSystemUser()` — that you bind in a nested block, as the audit write did earlier. Because the object is immutable, sharing it with any number of virtual threads needs no locks; immutable objects published through a `final` field are safely visible to every thread (see [[c3-final-field-semantics]]).

### When code needs to report something back

Context flows **down**; results should flow **up** through return values. If subtasks need to report warnings, return them from the subtask and combine them after `join()`, or — if a shared collector is truly needed — bind a thread-safe object such as a `ConcurrentLinkedQueue` and document that it is a deliberate shared channel. Keep the request context itself read-only.

### Where to bind

Bind once, at the outermost point that knows the values: a servlet filter, an interceptor, or the top of a message handler. Everything after that reads the context. Avoid binding many separate scoped values for the user, tenant and locale individually; one record is easier to extend and to rebind consistently.

## How it works internally

Each thread holds a reference to a chain of **binding snapshots**. `where(...).run(op)` pushes a new snapshot containing the new bindings on top of the current one, runs `op`, and in a `finally` pops it — so the binding is removed even if `op` throws. `get()` walks the chain to find the innermost binding for that key; to make repeated reads fast, each thread also keeps a small cache of recently read scoped values, so most reads after the first are a cache hit.

When a `StructuredTaskScope` is opened, it records the owner's current snapshot. Each forked thread starts with that snapshot as its own base, which is why children see the parent's bindings without copying. Because snapshots are immutable and the scope cannot outlive the block that created the snapshot, sharing is safe.

## In real systems

- **Logging and tracing.** A request or trace id bound at the edge and read by the logger or tracing code, including inside concurrent subtasks.
- **Security context.** The authenticated principal, read by authorisation checks deep in service code. Frameworks have traditionally used `ThreadLocal` for this (Spring Security's `SecurityContextHolder` defaults to a thread-local strategy); scoped values fit the same need without leak risk.
- **Multi-tenancy.** A tenant id read by the data-access layer to route queries or apply row filters.
- **Transactions and deadlines.** A per-request deadline that every outbound call checks.

Adoption in frameworks is still in progress, because libraries supporting JDK 17 and 21 cannot depend on a JDK 25 API; expect both mechanisms to coexist for some time.

## Trade-offs and alternatives

**Explicit parameters** remain the clearest option when the call chain is short and you own every signature: the data flow is visible and compile-time checked. Use scoped values for genuinely cross-cutting context, not to avoid designing method signatures.

**ThreadLocal** is still needed for per-thread mutable caches and for code that must run on older JDKs.

**Scoped values' costs**: reading an unbound value is a run-time failure rather than a compile error; the value is only available inside the block, so APIs that hand work to an executor or callback lose it (capture it into a local variable first and pass it explicitly); and inheritance works only through structured subtasks.

## Common mistakes

**Calling `get()` outside any binding.** It throws `NoSuchElementException`. Use `isBound()` or `orElse(...)` where an unbound state is legitimate (since JDK 25, `orElse(null)` throws `NullPointerException`; use a real default).

**Expecting tasks submitted to an executor to inherit bindings.** They do not. Read the value before submitting and pass it in, or use `StructuredTaskScope`.

**Binding a mutable object.** The binding is fixed but the object is shared; concurrent mutation is a data race. Bind immutable records.

**Trying to "set" a value for the caller.** Rebinding affects only the nested block. Return results instead.

**Using JDK 21–24 preview method names.** The static `ScopedValue.runWhere` and `callWhere` helpers from earlier previews were removed; use `ScopedValue.where(k, v).run(...)` and `.call(...)`.

## Interview perspective

**"Why were scoped values added when ThreadLocal exists?"** Mention the three ThreadLocal problems — unconstrained mutation, unbounded lifetime (leaks in pools), and expensive copying for inheritance — and how virtual threads amplify them. Scoped values are immutable, block-bounded and shared cheaply with structured subtasks.

**"How does a request id reach subtasks running in other threads?"** Bind it, open a `StructuredTaskScope` inside the binding, and fork; subtasks inherit the binding. Follow-up: why not for `ExecutorService` tasks? Because those threads could outlive the binding.

**"Is the value immutable?"** The binding is; the object is only as immutable as you make it. Use records with unmodifiable components.

## Practice

1. Convert a small program that passes `requestId` through four methods into one that uses a scoped value. Confirm that the value is unbound after the call.
2. Write a nested rebinding in which an inner block runs as `"system"`, and print the user before, inside and after.
3. Submit a task to an `ExecutorService` inside a binding and print `isBound()` in the task. Then fix it by capturing the value first.
4. Bind a mutable `ArrayList` and add to it from 100 structured subtasks; check the final size over several runs. Replace it with returned results.
5. Design a `RequestContext` record with a defensive copy and a `withDeadline(Instant)` method.

```quiz
Q: Inside `ScopedValue.where(USER, "alice").run(...)`, a method rebinds `USER` to `"system"` for a nested block. What does code see after the nested block returns, but still inside the outer `run`?
- [ ] `"system"`, because the last binding wins
- [x] `"alice"`, because the nested binding ends when its block ends
- [ ] Nothing — `USER` becomes unbound
> Bindings form a stack: the nested `run` pushes `"system"` and pops it on exit, revealing the outer `"alice"`. A scoped value has no assignment that could make the inner value persist.
```

```quiz
Q: A thread pool reuses threads, and a task sets a `ThreadLocal` without removing it. What can happen?
- [ ] Nothing, because each task gets a fresh copy of every ThreadLocal
- [x] A later task on the same thread sees the earlier task's value
- [ ] The JVM throws `IllegalStateException` when the next task starts
> A ThreadLocal value belongs to the thread, and pool threads outlive tasks, so the value leaks into the next task unless `remove()` is called. Scoped values avoid this because the binding ends with its block.
```

```quiz
Q: Which threads automatically see a scoped value bound by the current thread?
- [ ] Every thread started while the binding is active
- [ ] Tasks submitted to any `ExecutorService` during the binding
- [x] Subtasks forked in a `StructuredTaskScope` opened inside the binding
> Only structured subtasks inherit, because the scope guarantees they finish before the binding's block ends. Plain threads and executor tasks might outlive the block, so they see no binding.
```

## Quick revision {#quick-revision}

- `ScopedValue` is final in JDK 25 (JEP 506); previews in JDK 21–24.
- Declare: `static final ScopedValue<T> KEY = ScopedValue.newInstance();`
- Bind: `ScopedValue.where(KEY, v).run(...)` or `.call(...)`; chain `.where` for several keys.
- Read: `get()` (throws `NoSuchElementException` if unbound), `isBound()`, `orElse(nonNull)`, `orElseThrow(...)`.
- No `set`: rebind in a nested block; the outer value returns when it ends.
- Binding ends automatically when the block exits — no leaks in pools.
- ThreadLocal: mutable, lives until `remove()`, inherited by copying; still right for per-thread caches.
- `StructuredTaskScope` subtasks inherit bindings captured at `open()`; plain threads and executor tasks do not.
- Forking under different bindings than at `open()` throws `StructureViolationException`.
- Bind an immutable record (final fields, `Set.copyOf`); context flows down, results flow up.

## Key takeaways {#key-takeaways}

- A scoped value is an invisible, read-only parameter for a dynamic call chain, bounded by a block.
- It fixes ThreadLocal's problems for request context: no mutation, no leaks, cheap sharing.
- Rebinding is always nested and never visible to the caller.
- Bindings reach other threads only through structured subtasks, because only they are guaranteed to finish in time.
- The binding is immutable but the bound object is not automatically so; bind immutable records.
- Keep ThreadLocal for genuinely per-thread mutable state and for pre-JDK 25 code.
