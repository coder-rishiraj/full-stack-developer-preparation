---
summary: Sealed classes and interfaces let you state exactly which types may extend them, so a hierarchy becomes a closed set the compiler knows about. You will learn the permits rules, the final / sealed / non-sealed choice for each subtype, and how sealing makes pattern-matching switches exhaustive.
difficulty: intermediate
minutes: 35
objectives:
  - Declare sealed classes and interfaces with and without a permits clause
  - Choose final, sealed or non-sealed for each permitted subtype and justify the choice
  - Explain the package and module rules that restrict where permitted subtypes may live
  - Model a closed domain (results, events, shapes) with a sealed interface and records
  - Explain how sealing enables exhaustive switch expressions without a default
---

## Introduction

Java has always had two extremes for controlling inheritance. A class marked `final` cannot be extended at all. Any other public class can be extended by anyone, anywhere, forever. Many real designs sit between those extremes: a payment result is either `Approved`, `Declined` or `Pending`, and nothing else. A JSON value is an object, array, string, number, boolean or null. You want subtypes, but only the ones you wrote.

Before Java 17, the usual workarounds were package-private constructors or documentation saying "do not extend". Neither told the compiler anything, so code that handled "all the cases" needed a defensive `else throw` branch.

A **sealed** class or interface (JEP 409, standard in Java 17) lists the types allowed to extend or implement it. The hierarchy becomes **closed**: the compiler and the JVM both reject any other subtype. That knowledge pays off in [[c1-switch-expressions|switch expressions]] and [[c1-pattern-matching]], where a switch over a sealed type can be checked for completeness, exactly like a switch over an enum, while each case can still carry its own data.

## Before you start

- **Inheritance and interfaces** — `extends`, `implements`, abstract types. See [[c1-inheritance]] and [[c1-interfaces]].
- **Records** — compact immutable data classes; they pair naturally with sealed interfaces. See [[c1-records]].
- **Enums** — the closest older tool for a fixed set of alternatives. See [[c1-enums]].

## The intuition

An enum is a fixed set of **values**: there is exactly one `RED`. A sealed hierarchy is a fixed set of **kinds**: there are exactly three kinds of shape, but you can create as many circles as you like, each with its own radius. Sealing gives you the "closed list" guarantee of an enum while keeping the "each one has different fields" flexibility of classes.

The trade is direction of change. With a sealed hierarchy, adding a new operation (a new `switch`) is easy and adding a new kind is deliberately loud: every exhaustive switch stops compiling until it handles the new kind.

## Declaring a sealed hierarchy

```java title="Shapes.java"
public class Shapes {
    sealed interface Shape permits Circle, Rect, Square {}
    record Circle(double r) implements Shape {}
    record Rect(double w, double h) implements Shape {}
    non-sealed static class Square implements Shape {
        final double side;
        Square(double side) { this.side = side; }
    }
    static class Tile extends Square { Tile() { super(1); } }

    static double area(Shape s) {
        return switch (s) {
            case Circle c -> Math.PI * c.r() * c.r();
            case Rect r -> r.w() * r.h();
            case Square sq -> sq.side * sq.side;
        };
    }

    public static void main(String[] args) {
        Shape[] all = { new Circle(1), new Rect(2, 3), new Square(4), new Tile() };
        for (Shape s : all) {
            System.out.printf("%s -> %.2f%n", s.getClass().getSimpleName(), area(s));
        }
        System.out.println(Shape.class.isSealed());
        for (Class<?> c : Shape.class.getPermittedSubclasses()) {
            System.out.print(c.getSimpleName() + " ");
        }
        System.out.println();
    }
}
```

```output
Circle -> 3.14
Rect -> 6.00
Square -> 16.00
Tile -> 1.00
true
Circle Rect Square 
```

Step by step:

- `sealed interface Shape permits Circle, Rect, Square` declares the closed set. Only these three may implement `Shape` directly.
- `Circle` and `Rect` are records. Records are implicitly `final`, which satisfies the rule below without writing the keyword.
- `Square` is declared `non-sealed`, which reopens that branch: `Tile` extends `Square` without being listed anywhere. `Tile` is still a `Shape`, through `Square`.
- `area` switches over `Shape` with no `default`. The compiler knows the only direct subtypes are the three permitted ones, so three cases are exhaustive. `Tile` is handled by `case Square sq`.
- Reflection exposes the seal: `Class.isSealed()` and `getPermittedSubclasses()` (both Java 17).

## The rules for permitted subtypes

**Every permitted subtype must state how it continues the seal**, using exactly one of three modifiers:

| Modifier | Meaning | Typical use |
|---|---|---|
| `final` | No further subclasses | Leaf types; records and enums are implicitly final |
| `sealed` | Further subclasses, but only those it permits | A closed sub-hierarchy, e.g. `Declined` permits `Fraud`, `InsufficientFunds` |
| `non-sealed` | Open again to any subclass | An extension point you deliberately leave open |

Leaving the modifier out is an error:

```java title="NoMod.java"
public class NoMod {
    sealed interface Pet permits Dog {}
    static class Dog implements Pet {}
}
```

```output
NoMod.java:3: error: sealed, non-sealed or final modifiers expected
1 error
```

Forcing the choice is the point of the design. Whoever writes a subtype must decide consciously whether the closed world ends there, continues to be closed, or opens up.

Implementing a sealed type without being permitted is also an error:

```java title="Escape.java"
public class Escape {
    sealed interface Pet permits Dog, Cat {}
    final static class Dog implements Pet {}
    final static class Cat implements Pet {}
    final static class Fox implements Pet {}
}
```

```output
Escape.java:5: error: class is not allowed to extend sealed class: Pet (as it is not listed in its 'permits' clause)
1 error
```

Two further rules govern where permitted subtypes can live:

- **Same module, or same package.** If the sealed type is in a named module (see [[c1-modules]]), permitted subtypes must be in the same module. If it is in the unnamed module (ordinary classpath code), they must be in the same package. The author of the sealed type controls all its subtypes, so they are compiled together.
- **Each permitted class must actually extend the sealed type directly.** Listing a class in `permits` that does not extend it is an error.

**The `permits` clause is optional** when every subtype is declared in the same source file as the sealed type, as nested classes or as other top-level classes in that file. The compiler then infers the permitted list. That is the common style for small hierarchies of records.

Sealing works for abstract classes as well as interfaces: `public abstract sealed class Vehicle permits Car, Truck`. Interfaces are more common because records can implement interfaces but cannot extend classes.

## Modelling with sealed interfaces and records

The combination of a sealed interface and records is often called an **algebraic data type**: a type that is *one of* a fixed set of alternatives (the sealed interface), each of which is *a combination of* fields (a record). It models results and events precisely:

```java title="Payments.java"
public class Payments {
    sealed interface PaymentResult {}
    record Approved(String transactionId, long amountCents) implements PaymentResult {}
    record Declined(String reason) implements PaymentResult {}
    record Pending(int retryAfterSeconds) implements PaymentResult {}

    static String message(PaymentResult r) {
        return switch (r) {
            case Approved a -> "Paid " + a.amountCents() / 100.0 + " (" + a.transactionId() + ")";
            case Declined d -> "Declined: " + d.reason();
            case Pending p -> "Try again in " + p.retryAfterSeconds() + "s";
        };
    }

    public static void main(String[] args) {
        System.out.println(message(new Approved("tx-81", 2599)));
        System.out.println(message(new Declined("card expired")));
        System.out.println(message(new Pending(30)));
    }
}
```

```output
Paid 25.99 (tx-81)
Declined: card expired
Try again in 30s
```

There is no `permits` clause because all three records are in the same file. Compare this to returning a nullable object plus an error string: here each outcome carries only the fields that make sense for it, and the caller cannot forget a case.

## How it works internally

javac records the permitted list in a `PermittedSubclasses` attribute in the sealed type's class file (class file version 61, Java 17). The JVM checks this attribute when it loads a subclass: if a class claims to extend a sealed type that does not list it, loading fails with `IncompatibleClassChangeError`. So sealing is enforced at runtime too, not only by the compiler — hand-written bytecode or a class compiled against an older version of the hierarchy cannot sneak in.

For exhaustiveness, the compiler reasons about the hierarchy at compile time. If a switch compiled against three permitted subtypes later meets an instance of a fourth (because the sealed type was changed and recompiled, but the switch was not), the hidden default that javac inserts throws `MatchException`.

## In real systems

- **Domain results and errors**: `Result<T>` with `Ok` and `Err`, or the payment example above, in place of exceptions for expected failures.
- **Events and commands**: an `OrderEvent` sealed interface with `Created`, `Paid`, `Shipped`, consumed by an exhaustive switch in an event handler.
- **Abstract syntax trees**: compilers and query parsers model expression nodes as a sealed hierarchy (see the evaluator in [[c1-pattern-matching]]).
- **JDK itself**: `java.lang.constant.ConstantDesc` is a sealed interface (Java 17), and the class-file API in recent JDKs uses sealed hierarchies heavily.
- **Library APIs**: authors seal interfaces they must be able to evolve, so users can consume but not implement them.

## Trade-offs and alternatives

**Enum** — use one when each alternative is a single constant without per-instance data. Enums are simpler and have `values()`, `EnumMap` and `EnumSet`.

**Sealed hierarchy** — use it when alternatives carry different data, and you add operations more often than kinds.

**Open hierarchy with polymorphic methods** — use it when you add kinds more often than operations, or when third parties must add kinds (plugins). Sealing would block them.

**Visitor pattern** — the pre-Java-17 way to get compiler-checked handling of a fixed hierarchy. It works but needs an `accept`/`visit` method pair for every type. Sealed types plus pattern switches replace most visitors with far less code.

The cost of sealing is coupling: the parent names its children, they must be compiled together, and adding a kind is a breaking change for every exhaustive switch — intended inside one codebase, painful in a published library.

## Common mistakes

**Forgetting the modifier on a subclass.** Every permitted class needs `final`, `sealed` or `non-sealed` (records and enums are implicitly final).

**Putting subtypes in another package on the classpath.** Without a named module they must share the sealed type's package.

**Adding `default` to a switch over a sealed type.** As with enums, it silences the compiler when a new subtype appears. Leave it out.

**Using `non-sealed` casually.** It reopens the hierarchy below that point. Switches remain exhaustive (the `non-sealed` type covers its subclasses), but you lose control of what those subclasses are.

**Expecting `sealed` to mean immutable.** Sealing limits *which* types exist, not whether their fields can change. Use records or `final` fields for immutability (see [[c1-immutability]]).

## Interview perspective

**"What problem do sealed classes solve?"** They let a type declare a closed set of subtypes, which the compiler and JVM enforce. That enables exhaustive pattern matching and documents the design in code.

**"Why must each subclass be final, sealed or non-sealed?"** So the author makes the closed-or-open decision explicitly at each level instead of the hierarchy silently opening up.

**"Sealed interface versus enum?"** Enums are fixed values; sealed types are fixed kinds with their own data. A strong answer adds the expression-problem trade-off: sealed types make new operations cheap and new kinds deliberate.

Follow-ups: "Where must permitted classes live?" (same module, or same package in the unnamed module) and "Is it enforced at runtime?" (yes, through the `PermittedSubclasses` attribute).

## Practice

1. Model a `JsonValue` sealed interface with records for object, array, string, number, boolean and null, and write an exhaustive `toJson` switch.
2. Make `Declined` in the payment example `sealed` with two subtypes and update the switch. Which cases are now required?
3. Add a fourth shape to `Shapes` and observe which code stops compiling.

```quiz
Q: `sealed interface Vehicle permits Car, Truck {}`. `Car` is declared `non-sealed class Car implements Vehicle`. A switch over `Vehicle` has `case Car c` and `case Truck t` and no default. Someone adds `class SportsCar extends Car`. What happens?
- [ ] The switch stops compiling until `SportsCar` is handled
- [x] It still compiles; `SportsCar` instances match `case Car c`
- [ ] `SportsCar` fails to compile because it is not permitted
- [ ] A `MatchException` is thrown for `SportsCar`
> `non-sealed` reopens the hierarchy below `Car`, so `SportsCar` is legal without being permitted. Every `SportsCar` is a `Car`, so `case Car c` matches it and the switch remains exhaustive.
```

```quiz
Q: Which statement about the `permits` clause is true?
- [ ] It is always required
- [x] It can be omitted when all subtypes are in the same source file
- [ ] It can list classes from any package on the classpath
- [ ] It makes the listed classes implicitly final
> When subtypes are declared in the same compilation unit, javac infers them. Otherwise `permits` is required, and the listed classes must be in the same package (unnamed module) or module, and must each declare final, sealed or non-sealed.
```

## Quick revision {#quick-revision}

- `sealed` class/interface + `permits A, B` → only A and B may extend it directly. Standard in Java 17 (JEP 409).
- Each permitted subtype: `final`, `sealed` or `non-sealed` (records and enums are implicitly final).
- `permits` optional when subtypes are in the same source file.
- Subtypes in same module (named module) or same package (classpath).
- Enforced by javac and by the JVM (`PermittedSubclasses` attribute).
- Enables exhaustive switch without `default`; stale switch meets new subtype → `MatchException`.
- Sealed interface + records = algebraic data type. Replaces most visitors.
- Reflection: `isSealed()`, `getPermittedSubclasses()`.

## Key takeaways {#key-takeaways}

- Sealing makes a hierarchy a closed, compiler-known set of kinds.
- Every subtype explicitly ends, continues or reopens the seal.
- The real payoff is exhaustive pattern matching: new kinds break the build, not production.
- Use enums for fixed values, sealed types for fixed kinds with data, open hierarchies when others must add kinds.
- Sealing restricts subtypes; it does not make objects immutable.
