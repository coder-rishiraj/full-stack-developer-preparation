---
summary: An enum is a type with a fixed, named set of instances. You will learn why enums replaced integer constants, what the compiler turns an enum into, how to give constants fields, constructors and behaviour, and how EnumSet and EnumMap make enum-keyed data fast.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why enums are safer than int or String constants and what guarantees the JVM gives about enum instances
  - Use values, valueOf, name, ordinal and enum switches correctly, including exhaustive switch expressions
  - Write enums with constructors, fields and constant-specific behaviour, and explain the order in which they are initialised
  - Choose EnumSet and EnumMap over HashSet and HashMap for enum keys and explain why they are faster
  - Avoid common enum pitfalls such as persisting ordinals and touching static fields from an enum constructor
---

## Introduction

Many values in a program come from a small, fixed list: the days of the week, the states of an order (`PENDING`, `PAID`, `SHIPPED`), HTTP methods, log levels. Before Java 5, the usual way to represent them was a set of integer constants:

```java
static final int ORDER_PENDING = 0;
static final int ORDER_PAID = 1;
static final int ORDER_SHIPPED = 2;
```

This works until it does not. A method that takes `int status` accepts `42`, or a day-of-week constant by accident; the compiler cannot help. Printing a status prints `1`, not `PAID`. Adding a new status means hunting for every `if` that checks the old ones.

An **enum** (enumerated type) fixes these problems by making the list of values a type of its own:

```java
enum OrderStatus { PENDING, PAID, SHIPPED }
```

Now a method that takes `OrderStatus` can only receive one of those three values (or `null`), the values print their names, and the compiler can check that a `switch` handles all of them. Java enums go further than enums in C: each constant is a real object that can carry fields and methods, so an enum can hold data and behaviour, not only a name.

## Before you start

- **Classes, constructors and static members** — see [[c1-classes]] and [[c1-constructors]].
- **`switch` statements and expressions** — see [[c1-switch]] and [[c1-switch-expressions]].
- **Interfaces** — enums can implement them; see [[c1-interfaces]].
- For the EnumSet/EnumMap section, it helps to know what a `HashMap` does ([[c1-hashmap-internals]]).

## The intuition

Picture a class that has handed out all its instances in advance and then destroyed the constructor. `OrderStatus` has exactly three objects, created once, and nobody can make a fourth. Because there is only ever one `PAID` object, you can compare statuses with `==` safely, use them as map keys without thinking about `equals`, and know that the set of possibilities will not grow at runtime.

## Enum basics

```java title="Enums.java"
import java.util.*;

public class Enums {
    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }

    static String kind(Day d) {
        return switch (d) {
            case SAT, SUN -> "weekend";
            case MON, TUE, WED, THU, FRI -> "weekday";
        };
    }

    public static void main(String[] args) {
        Day d = Day.valueOf("WED");
        System.out.println(d + " " + d.name() + " " + d.ordinal());
        System.out.println(kind(d) + " " + kind(Day.SUN));
        System.out.println(Day.MON.compareTo(Day.FRI));
        System.out.println(Day.values().length + " " + (Day.values() == Day.values()));
        System.out.println(d == Day.WED);
        try {
            Day.valueOf("wed");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
        EnumSet<Day> weekend = EnumSet.of(Day.SAT, Day.SUN);
        System.out.println(EnumSet.complementOf(weekend));
        EnumMap<Day, Integer> hours = new EnumMap<>(Day.class);
        hours.put(Day.FRI, 6);
        hours.put(Day.MON, 8);
        System.out.println(hours);
    }
}
```

```output
WED WED 2
weekday weekend
-4
7 false
true
No enum constant Enums.Day.wed
[MON, TUE, WED, THU, FRI]
{MON=8, FRI=6}
```

Walk through it line by line:

- **`valueOf(String)`** looks a constant up by its exact name. It is case-sensitive: `"wed"` throws `IllegalArgumentException`. When parsing user input, normalise the string first and catch the exception (or write a lookup that returns `Optional`, shown later).
- **`name()`** returns the declared name. **`toString()`** returns the same by default, but can be overridden for display; `name()` cannot be overridden, so use it when you need the stable identifier.
- **`ordinal()`** is the zero-based position in the declaration. `WED` is 2.
- **`compareTo`** compares ordinals, which is why `MON.compareTo(FRI)` is negative (the exact value, `-4`, is the ordinal difference in the current JDK, but only the sign is part of the contract). Enums implement `Comparable`, so sorting a list of `Day` sorts it in declaration order.
- **`values()`** returns an array of all constants. It returns a **new array each call** (arrays are mutable, so handing out a shared one would let callers corrupt it). Cache it in a static field if you call it in a hot loop.
- **`==`** is the correct way to compare enum constants. It cannot throw on `null` (unlike `d.equals(...)` when `d` is null) and is checked at compile time against unrelated types.
- The **switch expression** in `kind` has no `default` branch and still compiles, because it covers every constant. That is an **exhaustive switch**: if someone adds `HOLIDAY` to `Day`, `kind` stops compiling until it is updated. If you add a `default`, you lose that safety net. (Old-style `switch` *statements* over enums are not required to be exhaustive.)

Inside a `case` label you write the bare constant name `SAT`, not `Day.SAT`; Java 21 also accepts the qualified form.

## What the compiler generates

An enum declaration is compiled to a class. `enum Day { MON, TUE }` becomes, in spirit:

```java
// Approximation for understanding; you cannot write this yourself.
public final class Day extends java.lang.Enum<Day> {
    public static final Day MON = new Day("MON", 0);
    public static final Day TUE = new Day("TUE", 1);
    private static final Day[] $VALUES = { MON, TUE };

    private Day(String name, int ordinal) { super(name, ordinal); }
    public static Day[] values() { return $VALUES.clone(); }
    public static Day valueOf(String name) { return Enum.valueOf(Day.class, name); }
}
```

Several guarantees follow:

- Every enum implicitly extends **`java.lang.Enum<E>`**, so it cannot extend another class. It can implement interfaces.
- The constants are **`public static final`** fields, created when the class is initialised. Class initialisation in the JVM is thread-safe, so every thread sees the same, fully built instances without any locking.
- The constructor is **always private**. `new Day(...)` is a compile error anywhere.
- `Enum` makes `clone()` throw, makes serialisation write only the name and read back the existing constant, and reflection refuses to call an enum constructor (`Constructor.newInstance` throws `IllegalArgumentException: Cannot reflectively create enum objects`). Together these mean **there is exactly one instance per constant per class loader**. That is why a single-constant enum (`enum Registry { INSTANCE; ... }`) is the most robust way to write a singleton in Java.
- `equals` and `hashCode` are `final` in `Enum` and based on identity. The hash code is the object's identity hash, *not* the ordinal, so it can differ between JVM runs; never persist it.

## Enum Constructors & Fields {#c1-enum-constructor}

Each enum constant is an object, so it can have **fields**, set by an **enum constructor**. You pass the constructor arguments in parentheses after the constant's name. This lets the constant carry the data that belongs to it, instead of scattering that data across lookup tables and `switch` statements.

Here is a realistic example: HTTP status codes, each with a numeric code and a reason phrase.

```java title="Status.java"
import java.util.*;

public class Status {
    enum HttpStatus {
        OK(200, "OK"),
        CREATED(201, "Created"),
        NOT_FOUND(404, "Not Found"),
        INTERNAL_ERROR(500, "Internal Server Error");

        private static final Map<Integer, HttpStatus> BY_CODE = new HashMap<>();
        static {
            for (HttpStatus s : values()) BY_CODE.put(s.code, s);
        }

        private final int code;
        private final String reason;

        HttpStatus(int code, String reason) {
            this.code = code;
            this.reason = reason;
            System.out.println("constructing " + name());
        }

        int code() { return code; }
        boolean isSuccess() { return code >= 200 && code < 300; }
        static Optional<HttpStatus> fromCode(int code) {
            return Optional.ofNullable(BY_CODE.get(code));
        }
        @Override public String toString() { return code + " " + reason; }
    }

    enum Op {
        ADD("+") { int apply(int a, int b) { return a + b; } },
        MUL("*") { int apply(int a, int b) { return a * b; } };

        final String symbol;
        Op(String symbol) { this.symbol = symbol; }
        abstract int apply(int a, int b);
    }

    public static void main(String[] args) {
        System.out.println("main starts");
        HttpStatus s = HttpStatus.NOT_FOUND;
        System.out.println(s + " success=" + s.isSuccess() + " name=" + s.name());
        System.out.println(HttpStatus.fromCode(201));
        System.out.println(HttpStatus.fromCode(418));
        for (Op op : Op.values()) {
            System.out.println("6 " + op.symbol + " 7 = " + op.apply(6, 7));
        }
        System.out.println(Op.ADD.getClass() == Op.class);
        System.out.println(Op.ADD.getDeclaringClass() == Op.class);
    }
}
```

```output
main starts
constructing OK
constructing CREATED
constructing NOT_FOUND
constructing INTERNAL_ERROR
404 Not Found success=false name=NOT_FOUND
Optional[201 Created]
Optional.empty
6 + 7 = 13
6 * 7 = 42
false
true
```

### The rules of enum constructors

- **The constant list comes first.** It must be the first thing in the enum body, separated by commas and terminated by a semicolon when anything follows it.
- **Constructors are implicitly private.** You may write `private`, but `public` or `protected` is a compile error. Only the constant declarations can call the constructor.
- **Fields should be `final`.** Constants are shared by the whole program; a mutable field on an enum is global mutable state, with all the threading problems that brings. Treat an enum's fields as fixed configuration.
- **Constructors can be overloaded**, and constants can use different ones: `A(1), B(1, "x"), C`.

### When the constructors run

The output shows the constructors running *after* `main starts` and before the first use of `HttpStatus`. The JVM initialises a class lazily, the first time it is actively used (here, reading `HttpStatus.NOT_FOUND`). Initialisation runs the static initialisers in textual order, and the constants are first in the text. So the order is: create `OK`, `CREATED`, `NOT_FOUND`, `INTERNAL_ERROR`, *then* run the `BY_CODE` initialiser and the `static` block.

That ordering explains a rule that confuses many people: **an enum constructor cannot read a non-constant static field of its own enum**. If the constructor tried `BY_CODE.put(code, this)`, `BY_CODE` would still be `null` at that moment. The compiler rejects such references with "illegal reference to static field from initializer"; the fix is the pattern shown above, filling the map in a `static` block that runs after all constants exist. (Compile-time constants such as `static final int MAX = 5` are allowed, because they are inlined.)

The `fromCode` method is the standard **reverse lookup**: given external data (a numeric code from a response, a string from a database), find the constant. Returning `Optional` makes "no such status" an explicit case instead of a `null` or an exception.

### Constant-specific bodies

`Op` shows the other way to attach behaviour: each constant has its own **class body** that implements an abstract method. This is the strategy pattern built into the language. Adding a new operation forces you to implement `apply`, because the enum will not compile otherwise; a `switch` elsewhere in the code would not give you that guarantee.

Constants with bodies are compiled to **anonymous subclasses** of the enum (see [[c1-anonymous-classes]]). That is why `Op.ADD.getClass() == Op.class` is `false`. Use `getDeclaringClass()` when you need the enum type itself; `EnumSet`, `EnumMap` and `Enum.valueOf` do this internally.

> [!TIP] Data or behaviour?
> If constants differ only in data, use fields. If they differ in an algorithm, use an abstract method with constant-specific bodies, or have the enum implement an interface and pass a lambda to the constructor: `ADD("+", (a, b) -> a + b)`.

## EnumSet and EnumMap

Because an enum has a small, fixed number of constants, each with a unique ordinal from 0 upward, the JDK provides collections that use the ordinal directly instead of hashing.

**`EnumSet`** stores membership as bits. For enums with up to 64 constants it uses a single `long` (`RegularEnumSet`); bit *i* is set when the constant with ordinal *i* is present. `add`, `remove` and `contains` are a shift and a bitwise operation, and set operations like `complementOf`, `addAll` or `retainAll` combine whole words at once. Larger enums use a `long[]` (`JumboEnumSet`). Iteration is in declaration order.

**`EnumMap`** stores values in an array indexed by ordinal. `get(key)` is `vals[key.ordinal()]` plus a type check — no `hashCode` call, no buckets, no collisions — and iteration follows declaration order, as `{MON=8, FRI=6}` showed above even though `FRI` was inserted first.

| Need | Use | Instead of |
|---|---|---|
| A set of flags or permissions | `EnumSet.of(READ, WRITE)` | `HashSet<Permission>` or bit-mask ints |
| Data per constant | `EnumMap<Day, Integer>` | `HashMap<Day, Integer>` |
| All / none / range | `EnumSet.allOf`, `noneOf`, `range(MON, FRI)` | Loops over `values()` |

Neither collection permits `null` keys. Neither is thread-safe; wrap or synchronise if shared.

## In real systems

- **State machines.** An `OrderStatus` enum where each constant knows its allowed next states (`boolean canMoveTo(OrderStatus next)`) keeps transition rules in one place.
- **Spring and JPA.** Spring converts request parameters and JSON strings to enums by name. JPA's `@Enumerated(EnumType.STRING)` stores the name; the default, `EnumType.ORDINAL`, stores the position.
- **Configuration and feature flags** read from properties files via `valueOf`.
- **Singletons** (`enum Clock { INSTANCE; ... }`) where serialisation and reflection safety matter.
- **Domain codes** — currencies, country codes, error codes — with fields for display names and external codes, and a reverse lookup map.

## Trade-offs and alternatives

Enums are the right choice when the set of values is known at compile time and changes only with a code release. When values come from data (product categories editable by admins, a list of tenants), use a database table or a class with instances loaded at runtime instead; changing an enum means redeploying.

Enums cannot extend other classes or be extended. If you need an open set of values that some modules can add to, use an interface that enums (and other classes) implement. If you need a closed set whose members carry *different* data shapes, a sealed interface of records ([[c1-sealed]], [[c1-records]]) fits better than an enum with nullable fields.

## Common mistakes

> [!MISTAKE] Persisting ordinals
> Storing `status.ordinal()` in a database or message works until someone inserts a constant in the middle or reorders them; every stored value then means something different. Store the name (`EnumType.STRING`) or an explicit code field that you never change.

**Using `ordinal()` for logic.** `if (status.ordinal() > PAID.ordinal())` silently changes meaning on reordering. Give the enum an explicit field or method instead.

**`valueOf` on untrusted input without handling the exception.** `Day.valueOf(request.getParameter("day"))` throws on a typo or `null` (`NullPointerException`). Normalise and catch, or use a lookup that returns `Optional`.

**Mutable fields on constants.** Because each constant is a global singleton, a setter on an enum is shared state across every request and thread.

**Calling `values()` in a hot loop.** It allocates a fresh array each time. Store it once.

## Interview perspective

**"Why use an enum instead of constants?"** Type safety, readable `toString`, namespace, exhaustiveness checking in switch expressions, and the ability to attach data and behaviour.

**"How are enums singletons?"** Constants are `static final` instances created during thread-safe class initialisation; the constructor is private; serialisation, cloning and reflection are all blocked from creating new instances.

**"How do EnumMap and EnumSet work?"** Array indexed by ordinal; bit vector in a `long` (or `long[]` above 64 constants). No hashing.

**Follow-up: "Why can't an enum constructor access a static map of the enum?"** Constants are initialised before the rest of the static initialisers, so the map does not exist yet; populate it in a `static` block.

```quiz
Q: An enum's constructor tries to add `this` to a `private static final Map` declared in the same enum. What happens?
- [ ] It works, because static fields are initialised before instances
- [x] It does not compile, because enum constants are initialised before the enum's other static fields
- [ ] It compiles but the map ends up empty
> The constants are the first static initialisers, so when their constructors run, later static fields are still unassigned. The compiler rejects the reference ("illegal reference to static field from initializer"). Fill the map in a `static` block after the constants.
```

```quiz
Q: Why is `Op.ADD.getClass() == Op.class` false when `ADD` has its own class body?
- [ ] Because enums are not really classes
- [ ] Because `getClass()` returns `java.lang.Enum`
- [x] Because a constant with a body is an instance of an anonymous subclass of `Op`
> A constant-specific body compiles to an anonymous subclass, and `getClass()` returns that subclass. `getDeclaringClass()` returns `Op`. Constants without bodies are direct instances of `Op`.
```

```quiz
Q: Which way of storing an enum value in a database survives reordering the constants?
- [ ] `ordinal()`
- [ ] `hashCode()`
- [x] `name()` or an explicit, never-changed code field
> Ordinals change when constants move, and hash codes are identity-based and differ between runs. The name only changes if someone renames the constant, and a dedicated code field can be kept stable even then.
```

## Practice

1. Write `enum Planet` with mass and radius fields and a `surfaceGravity()` method. Print a table for all planets.
2. Model `OrderStatus` with `PENDING, PAID, SHIPPED, CANCELLED`, where each constant knows which statuses it can move to. Store the transitions in an `EnumMap<OrderStatus, EnumSet<OrderStatus>>` built in a static block.
3. Write `enum Currency` with an ISO code field and `fromCode(String)` that ignores case and returns `Optional<Currency>`.
4. Implement a calculator `enum Op` whose constants take a `IntBinaryOperator` lambda in the constructor rather than using class bodies. Compare the two styles.

## Quick revision {#quick-revision}

- `enum E { A, B }` — implicitly `final` (unless constants have bodies) subclass of `java.lang.Enum<E>`; constants are `public static final`.
- One instance per constant: private constructor; reflection, cloning and serialisation cannot create more. Compare with `==`.
- `values()` (fresh array), `valueOf(name)` (case-sensitive, throws), `name()`, `ordinal()`, `compareTo` by ordinal.
- Exhaustive `switch` expressions over enums need no `default`; adding a constant breaks compilation until handled.
- Constructors: implicitly private; arguments follow constant names; constant list first, ends with `;`.
- Initialisation order: constants first, then other statics; constructors cannot read non-constant statics.
- Reverse lookup: static map filled in a `static` block; return `Optional`.
- Constant-specific bodies are anonymous subclasses; use `getDeclaringClass()`.
- `EnumSet` = bit vector; `EnumMap` = ordinal-indexed array; both iterate in declaration order and reject null.
- Persist names or explicit codes, never ordinals or hash codes.

## Key takeaways {#key-takeaways}

- Enums turn a fixed list of values into a type the compiler can check.
- Each constant is a single, thread-safely created object, so `==`, map keys and singletons are safe.
- Fields and constructors let constants carry their own data; abstract methods let them carry their own behaviour.
- Constants are created before other static fields — design static lookups around that.
- Prefer `EnumSet` and `EnumMap` for enum-keyed data.
- Never let ordinals leak into storage or logic.
