---
summary: A functional interface is an interface with exactly one abstract method, and it is the type every lambda and method reference turns into. You will learn the single-abstract-method rule, the standard interfaces in java.util.function, how composition works, why primitive specialisations exist, and how default methods let interfaces carry behaviour without breaking that rule.
difficulty: intermediate
minutes: 50
objectives:
  - Decide whether an interface is functional, including the treatment of default, static and Object methods
  - Choose the right java.util.function type (Predicate, Function, Consumer, Supplier and their variants) for a given callback
  - Compose behaviour with andThen, compose, and, or, negate and Comparator combinators
  - Explain why primitive specialisations such as IntPredicate exist and when they matter
  - Explain how default methods work, why they were added, and how the diamond conflict rules resolve clashes
---

## Introduction

A lambda such as `s -> s.length()` is not useful by itself; the compiler needs to know what kind of object to build from it. The answer is always an interface with **exactly one abstract method**. Java calls such an interface a **functional interface**, and its one method is often called the **Single Abstract Method (SAM)**. When you write a lambda, you are supplying the body of that one method.

You have used functional interfaces for years without the name. `Runnable` has one abstract method, `run()`. `Comparator<T>` has `compare(T, T)`. `Callable<V>` has `call()`. Java 8 added the package `java.util.function` with about forty general-purpose ones — `Predicate`, `Function`, `Consumer`, `Supplier` and friends — so that APIs like streams and `Optional` share one vocabulary.

Knowing these interfaces well pays off in three ways. You can read any stream or `CompletableFuture` signature and know what to pass. You can design your own APIs that accept behaviour cleanly. And you can combine small behaviours (`isActive.and(isPaid)`) instead of writing ever-larger lambdas.

This lesson also teaches **default methods** — interface methods with a body — because they are what make composition methods like `and` and `andThen` possible without breaking the one-abstract-method rule.

## Before you start

- **Lambdas** — syntax and target typing. See [[c1-lambdas]].
- **Interfaces** — abstract methods and implementing interfaces. See [[c1-interfaces]].
- **Generics and wildcards** — reading `Function<? super T, ? extends R>`. See [[c1-generics]] and [[c1-wildcards]].
- **Autoboxing** — the conversion between `int` and `Integer`, needed for the primitive specialisations. See [[c1-autoboxing]].

## The intuition

Think of a functional interface as a **socket with one shape**. `Predicate<String>` is a socket shaped "takes a `String`, gives back a `boolean`". Any lambda or method reference with that shape plugs in: `s -> s.isEmpty()`, `String::isBlank`, `s -> s.startsWith("#")`. The interface does not care what the lambda does inside, only that it fits.

The socket also has a label — the method name (`test`) — which is how code on the other side calls whatever was plugged in. And a socket can come with built-in accessories: `Predicate` provides `and`, `or` and `negate`, which take two plugged-in behaviours and give you a new one. Those accessories are default methods.

## The single-abstract-method rule

An interface is functional when it has **exactly one abstract method**, after excluding three kinds of method:

- **default methods**, which have a body;
- **static methods**, which belong to the interface, not to instances;
- **abstract methods that match a public method of `Object`**, such as `boolean equals(Object)`, `int hashCode()` or `String toString()`. Every implementing class inherits these from `Object`, so they never need implementing.

`Comparator<T>` is the classic test case. It declares two abstract methods, `compare(T, T)` and `equals(Object)`, plus many default and static methods — yet it is functional, because `equals` matches `Object.equals` and does not count.

```java title="SamRule.java"
import java.util.*;

public class SamRule {
    @FunctionalInterface
    interface Validator<T> {
        boolean validate(T value);                // the one abstract method

        default Validator<T> and(Validator<T> other) {   // has a body: not counted
            return v -> validate(v) && other.validate(v);
        }

        static <T> Validator<T> notNull() {        // static: not counted
            return v -> v != null;
        }

        boolean equals(Object o);                 // matches Object: not counted
    }

    public static void main(String[] args) {
        Validator<String> notBlank = s -> !s.isBlank();
        Validator<String> rule = Validator.<String>notNull().and(notBlank);
        System.out.println(rule.validate("ok"));
        System.out.println(rule.validate("  "));
        System.out.println(rule.validate(null));
    }
}
```

```output
true
false
false
```

The call `rule.validate(null)` returns `false` without a `NullPointerException` because `&&` short-circuits: `notNull` fails, so `notBlank` is never called.

**`@FunctionalInterface`** is an optional annotation on the interface declaration. It does not change behaviour; it asks the compiler to verify the rule. If someone later adds a second abstract method, compilation fails at the interface with a clear message ("multiple non-overriding abstract methods found") rather than at some distant lambda. Use it on every interface you intend as a lambda target. You never annotate the lambdas themselves.

Generic methods are a limitation: if the single abstract method is itself generic (`<T> T convert(String s)`), the interface is functional but a lambda cannot implement it, because a lambda cannot declare type parameters. A method reference can.

## The standard interfaces in java.util.function

Most callbacks fit one of four basic shapes. Learn these first; everything else is a variation.

| Interface | Method | Shape | Typical use |
|---|---|---|---|
| `Predicate<T>` | `boolean test(T t)` | T → boolean | `filter`, `removeIf`, validation |
| `Function<T, R>` | `R apply(T t)` | T → R | `map`, converting one type to another |
| `Consumer<T>` | `void accept(T t)` | T → nothing | `forEach`, side effects such as logging |
| `Supplier<T>` | `T get()` | nothing → T | lazy defaults (`orElseGet`), factories |

Then come the variations, which follow a regular naming scheme:

| Family | Members | Meaning |
|---|---|---|
| Two arguments | `BiFunction<T,U,R>`, `BiPredicate<T,U>`, `BiConsumer<T,U>` | Same shapes with two inputs, e.g. `Map.forEach((k, v) -> ...)` |
| Same type in and out | `UnaryOperator<T>` (extends `Function<T,T>`), `BinaryOperator<T>` (extends `BiFunction<T,T,T>`) | `List.replaceAll`, `reduce` |
| Primitive inputs | `IntPredicate`, `IntFunction<R>`, `IntConsumer`, `LongSupplier`, `DoubleUnaryOperator`, ... | Take or return `int`/`long`/`double` without boxing |
| Primitive outputs | `ToIntFunction<T>`, `ToLongBiFunction<T,U>`, `ToDoubleFunction<T>` | `mapToInt`, `Comparator.comparingInt` |
| Conversions | `IntToLongFunction`, `DoubleToIntFunction`, ... | Primitive to primitive |
| Odd ones | `BooleanSupplier`, `ObjIntConsumer<T>` | Rarely needed |

Older interfaces from before Java 8 are functional too: `Runnable` (nothing → nothing), `Callable<V>` (nothing → V, may throw `Exception`), `Comparator<T>` ((T, T) → int), and `java.io.FileFilter`.

```java title="CoreFour.java"
import java.util.*;
import java.util.function.*;

public class CoreFour {
    public static void main(String[] args) {
        Predicate<String> isLong = s -> s.length() > 4;
        Function<String, Integer> length = String::length;
        Consumer<String> print = s -> System.out.println("> " + s);
        Supplier<List<String>> fresh = ArrayList::new;

        List<String> out = fresh.get();
        for (String w : List.of("java", "lambda", "stream")) {
            if (isLong.test(w)) {
                out.add(w + ":" + length.apply(w));
            }
        }
        out.forEach(print);

        BiFunction<String, Integer, String> repeat = String::repeat;
        BinaryOperator<Integer> max = BinaryOperator.maxBy(Comparator.naturalOrder());
        System.out.println(repeat.apply("ab", 3) + " " + max.apply(3, 9));
    }
}
```

```output
> lambda:6
> stream:6
ababab 9
```

`Consumer` versus `Function` is a frequent interview question: a `Consumer` returns nothing and exists for side effects; a `Function` returns a value and should ideally have none. `Predicate<T>` versus `Function<T, Boolean>`: same shape, but `Predicate` returns a primitive `boolean` (no boxing) and comes with `and`/`or`/`negate`.

## Composing behaviour

The standard interfaces carry default methods that combine two behaviours into a new one. This lets you build complex rules from small, named, testable parts.

| Interface | Combinator | Result |
|---|---|---|
| `Predicate` | `a.and(b)`, `a.or(b)`, `a.negate()`, `Predicate.not(a)` (Java 11+), `Predicate.isEqual(x)` | Logical combination; `and`/`or` short-circuit left to right |
| `Function` | `f.andThen(g)` | `x -> g(f(x))` — run `f` first |
| `Function` | `f.compose(g)` | `x -> f(g(x))` — run `g` first |
| `Function` | `Function.identity()` | `x -> x` |
| `Consumer` | `c1.andThen(c2)` | Run `c1` then `c2` on the same input |
| `Comparator` | `comparing(key)`, `thenComparing(key)`, `reversed()`, `nullsFirst(cmp)` | Multi-key sort orders |

```java title="Compose.java"
import java.util.*;
import java.util.function.*;

public class Compose {
    public static void main(String[] args) {
        Function<Integer, Integer> plus2 = x -> x + 2;
        Function<Integer, Integer> times3 = x -> x * 3;
        System.out.println(plus2.andThen(times3).apply(1));  // (1 + 2) * 3
        System.out.println(plus2.compose(times3).apply(1));  // 1 * 3 + 2

        Predicate<String> blank = String::isBlank;
        List<String> lines = List.of("a", " ", "b", "");
        System.out.println(lines.stream().filter(Predicate.not(blank)).toList());

        record Emp(String name, String dept, int salary) {}
        List<Emp> emps = new ArrayList<>(List.of(
            new Emp("Raj", "eng", 90), new Emp("Ana", "ops", 70),
            new Emp("Bo", "eng", 120), new Emp("Cy", "ops", 70)));
        emps.sort(Comparator.comparing(Emp::dept)
            .thenComparing(Emp::salary, Comparator.reverseOrder())
            .thenComparing(Emp::name));
        emps.forEach(e -> System.out.println(e.dept() + " " + e.salary() + " " + e.name()));
    }
}
```

```output
9
5
[a, b]
eng 120 Bo
eng 90 Raj
ops 70 Ana
ops 70 Cy
```

The order of `andThen` versus `compose` is the trap: `f.andThen(g)` reads in execution order, `f.compose(g)` reads like mathematical composition f∘g. Predicate composition evaluates left to right and stops early, so put the cheap or null-guarding check first.

## Primitive specialisations and boxing

Generics in Java work only with reference types, so `Predicate<Integer>` takes an `Integer` object, not an `int`. Calling it with an `int` **autoboxes** the value: the compiler inserts `Integer.valueOf(x)`, which allocates a new object for values outside the cached range −128 to 127. In a loop over millions of numbers, that is millions of short-lived allocations and extra garbage-collection pressure.

Primitive specialisations avoid this. `IntPredicate.test(int)` takes a raw `int`; `ToIntFunction<T>.applyAsInt(T)` returns a raw `int`. Their method names differ (`applyAsInt`, `getAsInt`, `applyAsDouble`) precisely so overloads do not clash. Streams follow the same idea with `IntStream`, `LongStream` and `DoubleStream` and methods like `mapToInt` — see [[c1-streams]]. Use the specialisations in numeric hot paths; for ordinary business code with a few hundred objects the difference is not measurable, and readability wins.

Only `int`, `long` and `double` have specialisations (plus `BooleanSupplier`). There is no `CharPredicate` or `FloatFunction`; `char` values are usually widened to `int`, as in `String.chars()`.

## Writing your own functional interfaces

Use a standard interface when the shape is generic: a filter is a `Predicate`, a mapper is a `Function`. Declare your own when it adds meaning or capability the standard ones lack:

- **Domain names.** `interface PricingRule { Money price(Order o); }` documents intent in signatures, Javadoc and stack traces far better than `Function<Order, Money>`.
- **Checked exceptions.** `interface IoAction<T> { T run() throws IOException; }` lets callers propagate the exception; `Supplier` cannot.
- **More than two parameters.** There is no `TriFunction` in the JDK.
- **Primitive combinations** not covered by the JDK, such as `(int, int) -> boolean`.

The cost is interoperability: a `PricingRule` is not a `Function`, so you cannot pass one where the other is expected without adapting (`rule::price` works as a `Function<Order, Money>` because a method reference re-targets).

## Default methods on interfaces {#c1-default-methods}

A **default method** is an interface method with a body, marked with the keyword `default` (Java 8+). Every class that implements the interface inherits that body unless it overrides it. Before Java 8, interfaces could only declare abstract methods and constants; all code lived in classes.

```java title="DefaultBasics.java"
public class DefaultBasics {
    interface Greeter {
        String name();                               // abstract

        default String greet() {                     // default: inherited
            return "Hello, " + name();
        }
    }

    record English(String name) implements Greeter {}

    record Pirate(String name) implements Greeter {
        @Override public String greet() { return "Ahoy, " + name(); }
    }

    public static void main(String[] args) {
        System.out.println(new English("Ada").greet());
        System.out.println(new Pirate("Bo").greet());
        Greeter lambda = () -> "Cy";                 // still functional: one abstract method
        System.out.println(lambda.greet());
    }
}
```

```output
Hello, Ada
Ahoy, Bo
Hello, Cy
```

`English` inherits `greet`; `Pirate` overrides it; and because `Greeter` still has exactly one abstract method, a lambda can implement it and gets `greet` for free. That last line is the link to functional interfaces: default methods do not count against the SAM rule, which is how `Predicate` can have one abstract method (`test`) plus `and`, `or` and `negate`.

### Why default methods exist

The motivating problem was **interface evolution**. Java 8 wanted `Collection` to have a `stream()` method and `Iterable` to have `forEach`. Adding an abstract method to a published interface breaks every class that implements it — every custom `List` in every library in the world would stop compiling. A default method adds behaviour with an implementation, so existing implementations keep compiling and immediately gain the new method. `List.sort`, `Map.getOrDefault`, `Map.computeIfAbsent`, `Collection.removeIf` and `Iterator.remove` (which by default throws `UnsupportedOperationException`) are all default methods.

A default method can only use what the interface can see: its own abstract methods, other default methods, and static methods. It cannot touch instance fields, because interfaces have none (only `public static final` constants). That is the main remaining difference from an abstract class — see [[c1-abstract-vs-interface]].

### Static and private interface methods

Interfaces can also hold **static methods** (Java 8+), called through the interface name — `Comparator.naturalOrder()`, `Predicate.not(...)`, `List.of(...)`. They are not inherited by implementing classes: `ArrayList.of(...)` is not valid as a call to `List.of`. **Private methods** (Java 9+) let several default methods share helper code without exposing it.

```java title="Helpers.java"
public class Helpers {
    interface Formatter {
        String raw(Object o);

        default String bracket(Object o) { return wrap("[", raw(o), "]"); }
        default String quote(Object o)   { return wrap("\"", raw(o), "\""); }

        private String wrap(String l, String s, String r) { return l + s + r; }

        static Formatter plain() { return String::valueOf; }
    }

    public static void main(String[] args) {
        Formatter f = Formatter.plain();
        System.out.println(f.bracket(42) + " " + f.quote("hi"));
    }
}
```

```output
[42] "hi"
```

### Conflict resolution: the diamond rules

A class may implement two interfaces that both supply a default method with the same signature. Java resolves this with three rules applied in order:

1. **Classes win.** A method declared in the class or inherited from a superclass beats any interface default. This is also why an interface cannot provide a default `equals`, `hashCode` or `toString` — the `Object` version would always win, so the compiler rejects it.
2. **More specific interfaces win.** If interface `B extends A` and both define `hello()`, `B`'s version is chosen.
3. **Otherwise it is an error.** The class must override the method, and may delegate to one of the parents with `InterfaceName.super.method()`.

```java title="Diamond.java"
public class Diamond {
    interface Camera { default String describe() { return "camera"; } }
    interface Phone  { default String describe() { return "phone"; } }

    static class SmartPhone implements Camera, Phone {
        // Without this override: "inherits unrelated defaults for describe()"
        @Override public String describe() {
            return Phone.super.describe() + " with " + Camera.super.describe();
        }
    }

    public static void main(String[] args) {
        System.out.println(new SmartPhone().describe());
    }
}
```

```output
phone with camera
```

`Phone.super.describe()` is the only way to call a specific parent's default; plain `super.describe()` would refer to the superclass (`Object`), which has no such method.

### Pitfalls of default methods

Default methods are inherited silently, which can surprise you. A library adding a default to an interface you implement can clash with an existing method in your class with the same name but a different contract; your method wins (rule 1) and the library may call it expecting different behaviour. Defaults are also no substitute for state: they cannot keep a counter or cache, so code that needs fields belongs in an abstract class. Finally, do not use default methods to turn an interface into a grab-bag of utilities; static methods on the interface, or a separate helper class, keep the contract focused.

## How it works internally

At run time a functional interface is an ordinary interface. When a lambda targets it, `LambdaMetafactory` generates a hidden class that implements the interface and whose implementation of the single abstract method calls the lambda body (see [[c1-lambdas]] for the full sequence). The generated class does not implement the default methods; it inherits them from the interface like any implementing class would, which is why `isLong.negate()` works on a lambda.

Default methods are compiled as ordinary non-abstract interface methods. Calling one uses `invokeinterface`, and the JVM's method resolution follows the same class-first, most-specific-interface rules the compiler checked. Because of type erasure, `Function<String, Integer>` and `Function<Order, Money>` are the same interface at run time; the generic types exist only for compile-time checking, and the compiler inserts casts on `apply`'s result. See [[c1-type-erasure]].

## In real systems

- **Stream and `Optional` signatures** are written entirely in these types: `filter(Predicate<? super T>)`, `map(Function<? super T, ? extends R>)`, `orElseGet(Supplier<? extends T>)`.
- **Retry and resilience libraries** accept a `Predicate<Throwable>` to decide which failures to retry, and a `Supplier<T>` for the call itself.
- **Spring** uses domain-named functional interfaces such as `Converter<S, T>`, `RowMapper<T>` in `JdbcTemplate`, and `Customizer<T>` in Spring Security, all implementable with lambdas.
- **Validation rules and feature flags** are often built as composed `Predicate<Request>` values so each rule is unit-tested alone.

## Trade-offs and alternatives

The standard interfaces give every API a shared vocabulary and free composition methods. Their weaknesses: generic names say nothing about intent, long signatures like `BiFunction<Map<String, List<Order>>, Integer, Optional<Order>>` are hard to read, and none of them can throw checked exceptions. Domain-specific interfaces fix readability and exceptions at the cost of interoperability. When behaviour needs several related methods or state, a regular interface or class is clearer than forcing it into one lambda.

## Common mistakes

- **Adding a second abstract method** to an interface that lambdas already target. Every lambda breaks. Annotate with `@FunctionalInterface` so the error appears at the interface.
- **Mixing up `andThen` and `compose`.** `f.andThen(g)` runs `f` first. Write a one-line test when in doubt.
- **Using `Predicate<Integer>` in a hot numeric loop.** Each call boxes. Use `IntPredicate` or `IntStream`.
- **Using raw types** such as `Consumer c = x -> ...`. The parameter becomes `Object` and you lose type checking; always supply type arguments.
- **Expecting a default `toString` or `equals`** in an interface. It is a compile error because `Object`'s methods always win.
- **Forgetting the override when two interfaces clash.** The compiler requires it; delegate with `X.super.m()`.

## Interview perspective

**"What is a functional interface?"** Exactly one abstract method; default, static and `Object`-matching methods do not count; it is the target type for lambdas and method references. Give `Comparator` as the example with `equals` declared.

**"Name the core functional interfaces."** `Predicate`, `Function`, `Consumer`, `Supplier`, then mention `Bi*` versions, `UnaryOperator`/`BinaryOperator` and primitive specialisations, with the reason for the latter (no boxing).

**"Why were default methods added?"** To evolve interfaces such as `Collection` (adding `stream`, `forEach`, `removeIf`) without breaking existing implementations. Strong candidates then explain the diamond rules and `X.super.m()`.

**Follow-ups.** "Is `@FunctionalInterface` required?" — no, it is a compile-time check. "Interface with defaults versus abstract class?" — abstract classes can hold state and constructors; a class can implement many interfaces but extend one class.

```quiz
Q: An interface declares `int compare(T a, T b)`, `boolean equals(Object o)`, and three default methods. Is it a functional interface?
- [x] Yes, because `equals` matches a public `Object` method and defaults do not count
- [ ] No, because it declares two abstract methods
- [ ] No, because functional interfaces cannot have default methods
- [ ] Only if it is annotated with `@FunctionalInterface`
> Abstract methods matching `Object`'s public methods are excluded from the count because every class already inherits them, and default methods have bodies. That leaves one abstract method, exactly like `java.util.Comparator`. The annotation only asks the compiler to check; it is not required.
```

```quiz
Q: With `f = x -> x + 1` and `g = x -> x * 10`, what is `f.compose(g).apply(2)`?
- [ ] 30
- [x] 21
- [ ] 12
- [ ] 22
> `compose` runs its argument first: `g(2) = 20`, then `f(20) = 21`. `f.andThen(g).apply(2)` would give 30, which is the tempting answer if you read `compose` in left-to-right order.
```

```quiz
Q: A class implements interfaces `A` and `B`, which both define `default void hi()` and are unrelated. What happens?
- [ ] `A`'s method is used because it is listed first
- [ ] The JVM picks one at run time
- [x] Compilation fails unless the class overrides `hi()`, optionally delegating with `A.super.hi()`
- [ ] Both methods run in declaration order
> Neither interface is more specific and no class declares `hi()`, so the compiler reports a conflict. The class must override it; inside the override, `A.super.hi()` or `B.super.hi()` calls a specific parent default. Declaration order never matters.
```

## Practice

1. Write `@FunctionalInterface interface TriFunction<A, B, C, R>` and use it with a lambda. Then try adding a second abstract method and read the compiler error.
2. Build a `Predicate<String>` for "valid username" from three small predicates (length, allowed characters, not reserved) using `and` and `Predicate.not`.
3. Sort a list of records by three keys with `Comparator.comparing(...).thenComparing(...)`, with one key reversed and one possibly `null` (use `Comparator.nullsLast`).
4. Create two interfaces with the same default method, implement both, and resolve the conflict three ways: choose `A`, choose `B`, and combine both.

## Quick revision {#quick-revision}

- Functional interface = exactly one abstract method; excludes default, static, and `Object`-matching methods.
- `@FunctionalInterface` is optional and only enforces the rule at compile time.
- Core four: `Predicate` (T → boolean, `test`), `Function` (T → R, `apply`), `Consumer` (T → void, `accept`), `Supplier` (() → T, `get`).
- Variants: `Bi*`, `UnaryOperator`, `BinaryOperator`, `Int*`/`Long*`/`Double*`, `ToInt*`; older: `Runnable`, `Callable`, `Comparator`.
- Primitive specialisations avoid autoboxing; methods named `applyAsInt`, `getAsInt`, etc.
- `f.andThen(g)` = g(f(x)); `f.compose(g)` = f(g(x)); predicate `and`/`or` short-circuit.
- Default methods (Java 8) evolve interfaces without breaking implementers; no instance state.
- Static interface methods are not inherited; private interface methods (Java 9) share helper code.
- Diamond rules: class wins, then most specific interface, else override required; call `X.super.m()`.
- No default `equals`/`hashCode`/`toString` in interfaces.

## Key takeaways {#key-takeaways}

- Every lambda and method reference becomes an instance of a functional interface; the interface's one abstract method is what the lambda implements.
- Learn the four core shapes and the naming scheme; you can then read any modern Java API signature.
- Composition methods let you build behaviour from small, testable parts instead of large lambdas.
- Prefer primitive specialisations in numeric hot paths to avoid boxing.
- Default methods let interfaces carry behaviour and evolve safely, and they do not count against the single-abstract-method rule.
- When two defaults clash, the compiler forces you to choose explicitly.
