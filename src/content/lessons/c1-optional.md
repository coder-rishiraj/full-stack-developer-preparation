---
summary: Optional is a container that either holds one value or is empty, used as a return type to say "there might be no result" in the method signature itself. You will learn how to create and consume Optionals safely, how map and flatMap chain lookups, why orElse and orElseGet differ, and where Optional should not be used.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the problem Optional solves and why it is designed mainly as a return type
  - Create Optionals with of, ofNullable and empty and predict which one throws on null
  - Consume an Optional without get using orElse, orElseGet, orElseThrow, ifPresent and ifPresentOrElse
  - Chain transformations with map, flatMap, filter and or, and explain the difference between map and flatMap
  - Judge when Optional is the wrong tool (fields, parameters, collections, serialised DTOs)
---

## Introduction

Consider a method `User findByEmail(String email)`. What does it return when no user has that email? Often `null` — but nothing in the signature says so. The caller has to read the documentation or the source, remember to check, and if they forget, the program fails later with a `NullPointerException` (NPE), usually far from the real cause. Tony Hoare, who introduced null references in 1965, later called them his "billion-dollar mistake" for exactly this reason.

`java.util.Optional<T>` (Java 8+) makes absence visible in the type. A method declared `Optional<User> findByEmail(String email)` tells every caller, and the compiler, that there may be no user. The caller cannot use the result as a `User` directly; they must decide what happens when it is empty.

```java title="FindUser.java"
import java.util.*;

public class FindUser {
    record User(String email, String name) {}

    static final List<User> USERS = List.of(new User("ana@x.io", "Ana"), new User("bo@x.io", "Bo"));

    static Optional<User> findByEmail(String email) {
        return USERS.stream().filter(u -> u.email().equals(email)).findFirst();
    }

    public static void main(String[] args) {
        String a = findByEmail("ana@x.io").map(User::name).orElse("guest");
        String b = findByEmail("zed@x.io").map(User::name).orElse("guest");
        System.out.println(a + " " + b);
    }
}
```

```output
Ana guest
```

`Optional` is everywhere in modern Java: stream terminal operations (`findFirst`, `max`, `reduce`), Spring Data's `findById`, and `ProcessHandle`, `Runtime.version()` and many other JDK methods return it.

## Before you start

- **Lambdas and method references** — almost every `Optional` method takes one. See [[c1-lambdas]] and [[c1-method-references]].
- **Functional interfaces** — `Function`, `Predicate`, `Supplier`, `Consumer`. See [[c1-functional-interfaces]].
- **Reference types and null** — what a null reference is. See [[c1-reference-types]].
- **Exceptions** — `orElseThrow` throws them. See [[c1-exceptions]].

## The intuition

Think of `Optional` as a **box that holds at most one item**. You cannot use the item without opening the box, and opening it forces you to think about the case where the box is empty. A `null` reference is like a box that might not exist at all: you only find out when you reach for it.

The box also lets you work with its contents without opening it. "If there is a user, take their name" is `map(User::name)` — the result is another box, empty if the first was. You open the box once at the end, with a fallback. This is what makes chains of possibly-missing lookups readable.

Where the analogy stops: an `Optional` is a real object on the heap, and the reference to it can itself be `null` if someone writes bad code. The type only helps when everyone follows the convention that an `Optional` reference is never `null`.

## Creating an Optional

There are three factory methods, and the difference between the first two is a common bug:

| Factory | When the argument is null | Use it when |
|---|---|---|
| `Optional.of(value)` | throws `NullPointerException` immediately | you know the value is non-null |
| `Optional.ofNullable(value)` | returns `Optional.empty()` | wrapping a value that might be null (legacy APIs, `Map.get`) |
| `Optional.empty()` | — | returning "no result" |

```java title="Create.java"
import java.util.*;

public class Create {
    public static void main(String[] args) {
        Map<String, String> config = Map.of("host", "db.local");

        Optional<String> host = Optional.ofNullable(config.get("host"));
        Optional<String> port = Optional.ofNullable(config.get("port"));
        System.out.println(host + " " + port);

        try {
            Optional.of(config.get("port"));
        } catch (NullPointerException e) {
            System.out.println("Optional.of(null) throws NPE");
        }
    }
}
```

```output
Optional[db.local] Optional.empty
Optional.of(null) throws NPE
```

`Optional.of` failing early is deliberate: if you claim a value is present and it is not, you learn about it at the point of creation rather than three methods later. `Optional.empty()` returns a shared singleton, so empty Optionals cost no allocation.

For primitives there are `OptionalInt`, `OptionalLong` and `OptionalDouble`, returned by `IntStream.max()`, `average()` and similar. They use `getAsInt()` instead of `get()` and avoid boxing, but lack `map`, `filter` and `flatMap`.

## Getting the value out

The worst way to consume an `Optional` is `get()`, which throws `NoSuchElementException` when empty. Pairing it with `isPresent()` works but is just a null check with extra steps. Prefer methods that state what should happen when the value is missing:

| Method | Empty case | Notes |
|---|---|---|
| `orElse(other)` | returns `other` | `other` is always evaluated |
| `orElseGet(supplier)` | calls `supplier` | lazy; use for expensive defaults |
| `orElseThrow()` (Java 10+) | throws `NoSuchElementException` | same as `get()` but honest about it |
| `orElseThrow(supplier)` | throws the exception you build | e.g. a 404 in a web service |
| `ifPresent(consumer)` | does nothing | side effect only when present |
| `ifPresentOrElse(consumer, runnable)` (Java 9+) | runs `runnable` | both branches |
| `isPresent()` / `isEmpty()` (Java 11+) | `false` / `true` | for conditions, not to guard `get()` |

### orElse versus orElseGet

This difference costs real performance in production code. The argument of `orElse` is an ordinary method argument, so Java evaluates it **before** calling `orElse`, whether or not the Optional is empty. `orElseGet` takes a `Supplier` and only calls it when needed.

```java title="OrElse.java"
import java.util.*;

public class OrElse {
    static String loadDefault() {
        System.out.println("  loading default (expensive)");
        return "default";
    }

    public static void main(String[] args) {
        Optional<String> present = Optional.of("cached");

        System.out.println("orElse:");
        System.out.println("  " + present.orElse(loadDefault()));
        System.out.println("orElseGet:");
        System.out.println("  " + present.orElseGet(OrElse::loadDefault));
    }
}
```

```output
orElse:
  loading default (expensive)
  cached
orElseGet:
  cached
```

With `orElse`, `loadDefault()` ran and its result was thrown away. If that method queries a database or creates a new object, you pay for it on every call. Rule: use `orElse` for constants and already-computed values (`orElse("guest")`, `orElse(0)`); use `orElseGet` for anything that computes, allocates or has side effects. Do not write `orElse(null)` unless you are deliberately leaving Optional-land to talk to a legacy API.

### Throwing a domain exception

```java title="NotFound.java"
import java.util.*;

public class NotFound {
    static class OrderNotFound extends RuntimeException {
        OrderNotFound(long id) { super("order " + id + " not found"); }
    }

    static Map<Long, String> orders = Map.of(1L, "pen x2");

    static Optional<String> find(long id) { return Optional.ofNullable(orders.get(id)); }

    public static void main(String[] args) {
        System.out.println(find(1).orElseThrow(() -> new OrderNotFound(1)));
        try {
            find(7).orElseThrow(() -> new OrderNotFound(7));
        } catch (OrderNotFound e) {
            System.out.println(e.getMessage());
        }
        find(1).ifPresentOrElse(o -> System.out.println("ship " + o),
                                () -> System.out.println("nothing to ship"));
    }
}
```

```output
pen x2
order 7 not found
ship pen x2
```

In a Spring service, `repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))` is the idiomatic way to turn "no row" into an HTTP 404.

## Transforming: map, flatMap, filter, or

These methods let you work inside the box. Each returns a new `Optional`; if the input is empty, they return empty without calling your lambda.

- **`map(f)`** applies `f` to the value and wraps the result. If `f` returns `null`, the result is empty — `map` uses `ofNullable` internally.
- **`flatMap(f)`** is for when `f` itself returns an `Optional`. `map` would give `Optional<Optional<T>>`; `flatMap` flattens it to `Optional<T>`.
- **`filter(p)`** keeps the value only if the predicate holds.
- **`or(supplier)`** (Java 9+) supplies an alternative *Optional* when empty — useful for fallback lookups.
- **`stream()`** (Java 9+) gives a stream of zero or one element, handy for flattening a stream of Optionals.

```java title="Chain.java"
import java.util.*;

public class Chain {
    record Address(String city) {}
    record Customer(String name, Optional<Address> address) {}  // illustration only, see note
    record Order(long id, Customer customer) {}

    static Map<Long, Order> db = Map.of(
        1L, new Order(1, new Customer("Ana", Optional.of(new Address("Pune")))),
        2L, new Order(2, new Customer("Bo", Optional.empty())));

    static Optional<Order> find(long id) { return Optional.ofNullable(db.get(id)); }

    static String cityOf(long id) {
        return find(id)
            .map(Order::customer)          // Optional<Customer>
            .flatMap(Customer::address)    // Optional<Address>, not Optional<Optional<...>>
            .map(Address::city)
            .filter(c -> !c.isBlank())
            .orElse("unknown");
    }

    public static void main(String[] args) {
        System.out.println(cityOf(1) + " " + cityOf(2) + " " + cityOf(3));

        Optional<String> fromCache = Optional.empty();
        String v = fromCache.or(() -> Optional.of("from db")).get();
        System.out.println(v);

        List<Optional<String>> maybe = List.of(Optional.of("a"), Optional.empty(), Optional.of("c"));
        System.out.println(maybe.stream().flatMap(Optional::stream).toList());
    }
}
```

```output
Pune unknown unknown
from db
[a, c]
```

Order 1 has a city. Order 2 exists but has no address, so `flatMap(Customer::address)` yields empty and the rest is skipped. Order 3 does not exist, so the very first `Optional` is empty. One expression handles all three cases without a single `if` or null check. Compare the null-checking version: `Order o = find(id); if (o != null) { Customer c = o.customer(); if (c != null) { ... } }` — four levels of nesting for the same logic.

The `Customer` record stores an `Optional` field here only to demonstrate `flatMap`; the next section explains why real code should usually avoid that.

## Where not to use Optional

`Optional` was designed by the JDK team as a **return type** for methods that may have no result. Its Javadoc says so, and Brian Goetz (Java language architect) and Joshua Bloch (*Effective Java*, Item 55) both advise against wider use. The reasons are concrete:

- **Fields.** `Optional` is not `Serializable`, so it breaks Java serialization and some frameworks. It adds an object per field. Store the plain nullable field privately and expose an `Optional` from the getter: `public Optional<Address> address() { return Optional.ofNullable(address); }`.
- **Method parameters.** `void send(Optional<String> cc)` forces callers to wrap arguments and still allows them to pass `null` for the Optional itself. Use overloading or a nullable parameter documented as such.
- **Collections.** Return an empty list, not `Optional<List<T>>` or `null`. An empty collection already means "nothing". Likewise `List<Optional<T>>` is almost always better as a list of present values.
- **JSON DTOs.** Without the Jackson `jdk8` module, an `Optional` field serialises as `{"present": true}` or similar instead of the value. Even with the module, plain nullable fields are simpler.
- **Performance-critical code.** Each non-empty `Optional` is an allocation (escape analysis can sometimes remove it, but do not rely on it in hot loops).
- **Identity.** `Optional` is a value-based class: do not use `==` on it, synchronize on it, or rely on identity.

`Optional` also does not remove nulls from Java. A method returning `Optional` can still return `null` by mistake, and fields and parameters remain nullable. It helps only as a consistent convention: **a method that returns `Optional` never returns `null`**.

## How it works internally

`Optional` is a small final class with a single field, `private final T value`. An empty `Optional` is a shared instance whose `value` is `null`; `isPresent()` is literally `value != null`. That is why `Optional.ofNullable(null)` and `Optional.empty()` are equal, and why an `Optional` cannot hold `null` as a present value — "present null" does not exist, which removes a three-valued-logic ambiguity some other languages have.

`map` is implemented roughly as `isEmpty() ? empty() : Optional.ofNullable(mapper.apply(value))`, and `flatMap` as `isEmpty() ? empty() : Objects.requireNonNull(mapper.apply(value))` — so a `flatMap` function that returns `null` instead of `Optional.empty()` throws an NPE. `equals` compares the contained values, and `toString` prints `Optional[value]` or `Optional.empty`, as seen in the output above.

## In real systems

- **Repositories:** Spring Data's `CrudRepository.findById` returns `Optional<T>`; services typically end in `orElseThrow` with a not-found exception.
- **Configuration:** `Optional.ofNullable(System.getenv("PORT")).map(Integer::parseInt).orElse(8080)`.
- **Stream results:** `orders.stream().max(comparing(Order::total))` returns `Optional<Order>` because the list may be empty.
- **Caches with fallback:** `cache.get(key).or(() -> db.load(key))` reads naturally as "try the cache, else the database".

## Trade-offs and alternatives

`Optional` makes absence explicit in signatures and enables readable chains. Its costs are an allocation per present result, slightly longer code for trivial cases, and the temptation to overuse it. Alternatives: nullability annotations (`@Nullable` from JSpecify or similar) with a static checker such as NullAway give compile-time null safety without wrappers, and work for fields and parameters; returning an empty collection is better for multi-valued results; and the Null Object pattern (an object that does nothing, like `NoDiscount`) can replace absence entirely when a sensible default behaviour exists.

## Common mistakes

- **Calling `get()` without checking.** Throws `NoSuchElementException`. Use `orElse`, `orElseThrow(...)` or `ifPresent`.
- **`isPresent()` then `get()`.** Correct but no better than a null check. Rewrite with `map`/`orElse` or `ifPresentOrElse`.
- **`Optional.of(maybeNull)`.** Throws NPE immediately. Use `ofNullable`.
- **`orElse(expensiveCall())`.** Runs every time. Use `orElseGet`.
- **Returning `null` from a method declared to return `Optional`.** Defeats the purpose; return `Optional.empty()`.
- **Using `map` when the function returns `Optional`.** You get `Optional<Optional<T>>`. Use `flatMap`.
- **Optional fields in entities or DTOs.** Serialization and framework problems; expose Optional from getters instead.

## Interview perspective

**"What problem does Optional solve?"** Making the possibility of no result explicit in a method's return type so callers must handle it, reducing NPEs from forgotten null checks. Strong answers add that it is meant for return types, not fields or parameters.

**"`orElse` versus `orElseGet`?"** Eager versus lazy evaluation of the default; give a concrete example of a wasted database call.

**"`map` versus `flatMap`?"** `flatMap` when the mapping function already returns an `Optional`.

**"`of` versus `ofNullable`?"** `of` throws on null by design.

**Follow-ups.** "Is Optional serializable?" — no. "Can Optional contain null?" — no; empty represents absence. "Should repository methods return Optional or null?" — Optional for single results, an empty list for multiple.

```quiz
Q: What does `Optional.of("x").orElse(compute())` do when `compute()` prints a message?
- [ ] Returns "x" without printing, because the Optional is present
- [x] Prints the message, then returns "x"
- [ ] Prints the message and returns the result of `compute()`
- [ ] Throws, because both a value and a default exist
> `orElse` takes an ordinary argument, which Java evaluates before the call regardless of the Optional's state. The value "x" is still returned. Use `orElseGet(() -> compute())` to call it only when empty.
```

```quiz
Q: `findUser(id)` returns `Optional<User>` and `User.manager()` returns `Optional<User>`. Which expression gives `Optional<User>` for the manager?
- [ ] `findUser(id).map(User::manager)`
- [x] `findUser(id).flatMap(User::manager)`
- [ ] `findUser(id).get().manager().get()`
- [ ] `Optional.of(findUser(id).manager())`
> `map` would wrap the already-Optional result again, giving `Optional<Optional<User>>`. `flatMap` expects a function returning an Optional and does not wrap it again. The `get()` chain throws when either value is missing.
```

```quiz
Q: Which use of Optional follows the recommended design?
- [ ] A JPA entity field `private Optional<String> nickname;`
- [ ] A method parameter `void notify(Optional<String> email)`
- [x] A repository method `Optional<Order> findById(long id)`
- [ ] A method returning `Optional<List<Order>>`
> Optional is intended as a return type for a possibly missing single result. It is not serializable and adds friction as a field or parameter, and an empty list already expresses "no orders".
```

## Practice

1. Refactor a method that returns `null` when an item is not found so it returns `Optional`, then update three callers to use `map`, `orElseThrow` and `ifPresentOrElse`.
2. Write a null-check chain four levels deep (order → customer → address → postcode) and rewrite it with `map`/`flatMap`.
3. Demonstrate `orElse` versus `orElseGet` with a counter that records how many times the default supplier ran.
4. Read an environment variable as an `int` with a default, handling both a missing and an unparseable value.

## Quick revision {#quick-revision}

- `Optional<T>`: holds one non-null value or is empty. Intended for return types.
- `of` throws on null; `ofNullable` gives empty; `empty()` is a shared singleton.
- Avoid `get()`; prefer `orElse` (eager), `orElseGet` (lazy), `orElseThrow`, `ifPresent`, `ifPresentOrElse`.
- `orElse(arg)` always evaluates `arg`; use `orElseGet` for expensive defaults.
- `map` wraps the result (null becomes empty); `flatMap` for functions returning Optional; `filter`, `or`, `stream`.
- Primitive versions: `OptionalInt`, `OptionalLong`, `OptionalDouble` (`getAsInt`).
- Not for fields, parameters, collections or JSON DTOs; not `Serializable`; value-based (no `==`).
- A method returning Optional must never return `null`.

## Key takeaways {#key-takeaways}

- `Optional` puts "might be missing" into the method signature so callers cannot forget to handle it.
- Create with `ofNullable` when unsure; `of` is for values you know are present.
- Consume with a fallback or an exception, not with `get()`.
- Chain with `map`, `flatMap` and `filter` to replace nested null checks.
- Use `orElseGet` whenever the default costs something.
- Keep it to return types; elsewhere, plain nullable values, empty collections or annotations work better.
