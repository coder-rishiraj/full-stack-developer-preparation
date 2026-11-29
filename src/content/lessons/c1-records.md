---
summary: A record is a Java class whose whole job is to carry a fixed group of values. You will learn what the compiler generates for a record, how to validate and normalise its data, where records fit (and do not fit), and how they combine with sealed interfaces and pattern matching.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what the compiler generates from a record header and why records are called transparent carriers
  - Write compact constructors that validate and normalise component values
  - Predict the behaviour of a record's equals, hashCode and toString, including the array-component pitfall
  - Choose between a record, a regular class and a JPA entity for a given piece of data
  - Deconstruct records with record patterns in switch and instanceof (Java 21)
---

## Introduction

Much of the code in a backend service exists only to move data around: a request body, a database row turned into a response, a pair of values returned from a method, a key for a cache. Before Java 16, each of these needed a class with private fields, a constructor, getters, `equals`, `hashCode` and `toString`. A two-field class easily ran to forty lines, and the hand-written `equals` and `hashCode` were a reliable source of bugs: add a field, forget to update `hashCode`, and a `HashMap` silently stops finding your keys.

A **record** removes that boilerplate. You write one line naming the data:

```java
record Point(int x, int y) {}
```

and the compiler generates the fields, the constructor, the accessors and value-based `equals`, `hashCode` and `toString`. Records were previewed in Java 14 and 15 and became a standard feature in **Java 16** (JEP 395). Everything in this lesson applies to Java 16 and later; record patterns, covered near the end, need **Java 21**.

Records are more than a shortcut. They make a statement about the class: *this type is nothing more than its data, and that data does not change*. That statement is what makes records safe as map keys, easy to share between threads and natural to take apart with pattern matching.

## Before you start

- **Classes, constructors and fields** — see [[c1-classes]] and [[c1-constructors]].
- **`equals` and `hashCode`** — what the two methods are for and why they must agree. They are taught fully in [[c1-equals]]; this lesson only needs the idea that hash-based collections rely on them.
- **Interfaces** — see [[c1-interfaces]]. Records can implement them.

## The intuition

Think of a record as a labelled envelope with a fixed set of slots, sealed at the moment it is filled. Two envelopes with the same contents in the same slots are interchangeable; nobody cares which physical envelope they hold. You can read any slot, but you cannot swap what is inside — if you need different contents, you make a new envelope.

That gives the three properties to keep in mind:

1. **Named components.** The record header `(int x, int y)` is the complete list of its state.
2. **Value equality.** Two records are equal when their components are equal, not when they are the same object.
3. **Shallow immutability.** Component fields are `final`. The analogy stops working here in one important way: if a slot holds a reference to a mutable object (a list, an array), the envelope cannot be refilled, but the object inside it can still be changed. More on this below.

## What the compiler generates

Take `record Point(int x, int y) {}`. The parenthesised list is the **record header**, and each entry is a **record component**. From it, the compiler produces a class that behaves like this hand-written version:

```java title="WhatPointMeans.java"
import java.util.Objects;

// Roughly what `record Point(int x, int y) {}` gives you.
final class Point { // real records implicitly extend java.lang.Record
    private final int x;
    private final int y;

    Point(int x, int y) {          // the canonical constructor
        this.x = x;
        this.y = y;
    }

    public int x() { return x; }   // accessor named after the component, no "get"
    public int y() { return y; }

    @Override public boolean equals(Object o) {
        return o instanceof Point p && x == p.x && y == p.y;
    }
    @Override public int hashCode() { return Objects.hash(x, y); }
    @Override public String toString() { return "Point[x=" + x + ", y=" + y + "]"; }
}
```

This is a sketch for understanding; you cannot write `extends Record` yourself (hence the comment), and the real generated methods use `invokedynamic` bootstraps (`ObjectMethods`) rather than this exact code. The specification fixes the *behaviour*, not the formula: `equals` compares every component (primitives the way their wrapper's `compare` would, references with `Objects.equals`-like semantics), and `hashCode` is derived from the components' hash codes, but the exact hash value is not specified and you should never rely on it.

Several rules come with the generated class:

- The class is implicitly **`final`**. No class can extend a record, so a subclass can never add mutable state or break `equals`.
- It implicitly extends **`java.lang.Record`**, so it cannot extend anything else. It can implement any number of interfaces.
- The component fields are **`private final`**. You cannot declare additional instance fields; you can declare `static` fields.
- The accessors are named `x()` and `y()`, not `getX()`. Some older libraries that expect JavaBean getters need configuration to understand records (modern Jackson, 2.12 and later, handles them).
- The **canonical constructor** takes the components in header order.

Here is the generated behaviour in action:

```java title="Records.java"
import java.util.*;

public class Records {
    record Point(int x, int y) {}

    public static void main(String[] args) {
        Point a = new Point(1, 2);
        Point b = new Point(1, 2);
        System.out.println(a);
        System.out.println(a.x() + " " + a.y());
        System.out.println(a == b);
        System.out.println(a.equals(b));
        System.out.println(a.hashCode() == b.hashCode());

        Map<Point, String> labels = new HashMap<>();
        labels.put(a, "start");
        System.out.println(labels.get(new Point(1, 2)));
    }
}
```

```output
Point[x=1, y=2]
1 2
false
true
true
start
```

`a == b` is `false` because `new` created two separate objects on the heap. `a.equals(b)` is `true` because their components match, and the equal hash codes let the `HashMap` find the value using a brand-new `Point(1, 2)` as the lookup key. With an ordinary class that did not override `equals` and `hashCode`, that last line would print `null`.

## Customising a record

The body of a record (`{ ... }`) can hold methods, static fields, static factories, nested types and constructors. What it cannot do is add hidden instance state.

### Compact constructors: validation and normalisation

Most real records need to reject bad data. You could write out the canonical constructor in full, but records offer a shorter form, the **compact constructor**: the constructor name with no parameter list.

```java title="Records.java"
import java.util.*;

public class Records {
    record Range(int lo, int hi) {
        Range {
            if (lo > hi) {
                throw new IllegalArgumentException("lo > hi: " + lo + " > " + hi);
            }
        }
        int length() { return hi - lo; }
        static Range of(int a, int b) { return new Range(Math.min(a, b), Math.max(a, b)); }
    }

    record Team(String name, List<String> members) {
        Team {
            Objects.requireNonNull(name);
            members = List.copyOf(members);
        }
    }

    public static void main(String[] args) {
        System.out.println(Range.of(9, 3) + " length " + Range.of(9, 3).length());
        try {
            new Range(5, 1);
        } catch (IllegalArgumentException e) {
            System.out.println("rejected: " + e.getMessage());
        }

        List<String> names = new ArrayList<>(List.of("Ada", "Linus"));
        Team t = new Team("core", names);
        names.add("Mallory");
        System.out.println(t.members());
        try {
            t.members().add("Eve");
        } catch (UnsupportedOperationException e) {
            System.out.println("members list is unmodifiable");
        }
    }
}
```

```output
Range[lo=3, hi=9] length 6
rejected: lo > hi: 5 > 1
[Ada, Linus]
members list is unmodifiable
```

Inside a compact constructor, the component names refer to the **constructor parameters**, not the fields. The compiler appends the field assignments (`this.lo = lo; this.hi = hi;`) *after* your code runs. That ordering is why `members = List.copyOf(members);` works: you reassign the parameter, and the field receives the normalised value. You are not allowed to assign `this.members` yourself in a compact constructor; the compiler does it.

The `Team` example shows the most important customisation. The caller's `ArrayList` is copied into an unmodifiable list, so adding `"Mallory"` to the caller's list later has no effect on the team, and nobody can add to `t.members()`. Without that copy, the record's `final` field would point at the caller's mutable list and the "immutable" team could change under you. This technique is a **defensive copy**, taught in depth in [[c1-defensive-copies]].

`Range.of` illustrates a third pattern: a **static factory** that normalises input before calling the canonical constructor. Factories are useful when you want a friendlier name or want to accept input in a different shape.

### Other constructors and methods

You can add non-canonical constructors, but each must delegate to another constructor with `this(...)` as its first statement, so every instance still passes through the canonical constructor and its validation:

```java
record Money(long cents, String currency) {
    Money(long cents) { this(cents, "USD"); }
}
```

You may also explicitly declare an accessor, for example `public List<String> members() { ... }`, but it must be `public`, have the same return type and take no parameters. Overriding accessors to return something different from the component is legal and almost always a mistake: it breaks the expectation that deconstructing a record and rebuilding it gives an equal record.

Instance methods that compute derived values (`length()` above) are fine and encouraged. "Changing" a record means returning a new one, a style often called a **wither**:

```java
record Point(int x, int y) {
    Point withX(int newX) { return new Point(newX, y); }
}
```

## How it works internally

At the bytecode level a record is an ordinary final class with a `Record` attribute that lists its components. Reflection exposes that metadata: `Class.isRecord()` returns `true` and `Class.getRecordComponents()` returns the components with their names, types and accessor methods. Frameworks use this to serialise and deserialise records without guessing from getter names.

The generated `equals`, `hashCode` and `toString` are not spelled out as bytecode for each record. The compiler emits an `invokedynamic` call that is linked, the first time it runs, by `java.lang.runtime.ObjectMethods.bootstrap`. That bootstrap builds method handles that read each component field. This keeps class files small and lets the JDK improve the implementation without recompiling your code.

Memory-wise, a record instance is a normal heap object: an object header plus the component fields (see [[c2-object-allocation]]). There is no hidden cost compared with the equivalent final class.

Serialisation has one special rule worth knowing: when a `Serializable` record is deserialised, Java calls its **canonical constructor**, so your compact-constructor validation runs. Ordinary serialisable classes bypass constructors on deserialisation, which is a long-standing source of security bugs (see [[c1-serialization]]).

## Records, sealed interfaces and pattern matching

Records become most powerful when combined with **sealed interfaces** ([[c1-sealed]]), which list every permitted implementation, and **record patterns** ([[c1-pattern-matching]]), finalised in Java 21, which take a record apart into its components:

```java title="Shapes.java"
public class Shapes {
    sealed interface Shape permits Circle, Rect {}
    record Circle(double r) implements Shape {}
    record Rect(double w, double h) implements Shape {}

    static double area(Shape s) {
        return switch (s) {
            case Circle(double r) -> Math.PI * r * r;
            case Rect(double w, double h) -> w * h;
        };
    }

    record Pair<A, B>(A first, B second) {}

    public static void main(String[] args) {
        System.out.printf("%.2f%n", area(new Circle(1)));
        System.out.println(area(new Rect(2, 3)));
        Object o = new Pair<>("age", 42);
        if (o instanceof Pair<?, ?>(String k, Integer v)) {
            System.out.println(k + " -> " + (v + 1));
        }
        System.out.println(Pair.class.isRecord() + " " + Pair.class.getSuperclass().getName());
        System.out.println(java.lang.reflect.Modifier.isFinal(Pair.class.getModifiers()));
    }
}
```

```output
3.14
6.0
age -> 43
true java.lang.Record
true
```

The `switch` in `area` has no `default` branch, yet it compiles, because the compiler knows from `permits` that every `Shape` is a `Circle` or a `Rect`. If someone later adds `record Triangle(...) implements Shape`, every such `switch` stops compiling until it handles the new case. That is the main reason modern Java code models "one of several shapes of data" with a sealed interface of records: the compiler checks you handled them all.

The `instanceof` line shows that record patterns also nest type tests: it only matches if the pair's components really are a `String` and an `Integer`. `Pair` also shows that records can be generic.

## In real systems

- **Data Transfer Objects (DTOs).** Spring Boot 3 controllers accept and return records directly; Jackson maps JSON fields to components.
- **Value objects in domain code.** `UserId(long value)`, `Email(String value)`, `Money(long cents, String currency)` — wrapping a raw primitive in a record with a validating compact constructor stops you passing an order id where a user id was expected.
- **Composite map keys.** `Map<CacheKey, Result>` where `record CacheKey(String tenant, long productId)` — value equality is exactly what a key needs.
- **Multiple return values.** A private `record MinMax(int min, int max)` inside a method or class beats returning an `int[2]`.
- **Message and event types** in event-driven systems, often as a sealed hierarchy.
- **Configuration binding.** Spring Boot's `@ConfigurationProperties` can bind to records through constructor binding.

## Trade-offs and alternatives

| Choice | Good for | Not good for |
|---|---|---|
| Record | Immutable data with value equality; DTOs, keys, events | Mutable state, hidden fields, inheritance |
| Regular final class | Immutable data that needs encapsulated internals or a different public API | Nothing in particular, but more code |
| Mutable class / JavaBean | Objects whose state changes over time | Map keys, sharing across threads |
| Lombok `@Value` | Projects on Java 8–15 | Projects that can use records (extra build dependency) |

Records are **transparent**: every component is exposed through a public accessor and appears in `toString`. That is a cost when the internal representation should stay private (for example, a class that stores a cached derived value, or one whose representation you may want to change later). It is also a cost for secrets: a `record Credentials(String user, String password)` prints the password into your logs the first time someone logs the object. Override `toString` or do not use a record for such data.

**JPA entities should not be records.** Hibernate needs a no-argument constructor, mutable fields it can set, and proxies created by subclassing — all three are impossible with records. Records do work well as JPA *projections* (query results) and as embeddables in Hibernate 6.2 and later.

Records with many components (ten or more) become hard to construct correctly because arguments are positional. A static nested builder ([[c1-static-nested]]) or splitting the record into smaller records helps.

## Common mistakes

> [!MISTAKE] Assuming a record is deeply immutable
> `record Team(String name, List<String> members)` stores whatever list you pass. If the caller keeps a reference and mutates it, the team changes. Copy mutable components in the compact constructor with `List.copyOf`, `Map.copyOf` or an array `clone()`.

**Array components break equality.** Arrays inherit `equals` from `Object`, so two records holding arrays with the same contents are not equal:

```java title="Arr.java"
import java.util.Arrays;

public class Arr {
    record Scores(int[] values) {}

    public static void main(String[] args) {
        Scores a = new Scores(new int[] {90, 85});
        Scores b = new Scores(new int[] {90, 85});
        System.out.println(a.equals(b));
        System.out.println(Arrays.equals(a.values(), b.values()));
        a.values()[0] = 0;
        System.out.println(a.values()[0]);
    }
}
```

```output
false
true
0
```

The record is also mutable through its array. Prefer a `List<Integer>` component (copied with `List.copyOf`), or override `equals`, `hashCode` and `toString` and clone the array in both the constructor and accessor.

**Writing `getX()` out of habit.** The accessor is `x()`. Code that calls `p.getX()` does not compile.

**Assigning fields in a compact constructor.** `this.lo = lo;` inside a compact constructor is a compile error. Reassign the parameter instead.

**Using records for entities with identity.** A customer whose email changes is still the same customer. If two objects with identical data should still be different things, a record's value equality is the wrong model.

## Interview perspective

**"What does a record give you over a class?"** List the generated members, then say *why* it matters: correct `equals`/`hashCode` by construction, immutability of the component references, a guarantee that the type is just its data, and integration with record patterns. Mention that records are final and extend `java.lang.Record`.

**"Is a record immutable?"** The strong answer is "shallowly". Component fields are final, but the objects they reference may be mutable, so use defensive copies for collections and arrays.

**"How do you validate a record?"** Compact constructor. Explain that the parameters are reassigned and the compiler assigns the fields afterwards.

**Follow-up: "Could you use a record as a JPA entity?"** No, and give the reasons: no no-arg constructor, final fields, final class prevents proxies.

```quiz
Q: Inside `record Team(String name, List<String> members) { Team { members = List.copyOf(members); } }`, what does the assignment change?
- [ ] The `members` field directly, before the constructor body finishes
- [x] The constructor parameter, which the compiler then assigns to the field after the body runs
- [ ] Nothing, because record components are final and the line does not compile
> In a compact constructor the component names are the parameters. The compiler adds `this.members = members;` at the end, so the field receives the copied list. Assigning `this.members` yourself is the line that would not compile.
```

```quiz
Q: Two `record Scores(int[] values)` instances hold arrays with identical contents. What does `a.equals(b)` return?
- [ ] `true`, because records compare components by value
- [x] `false`, because array components are compared with the array's own `equals`, which is identity
- [ ] It throws, because arrays are not allowed as record components
> Records compare each component using that component's `equals`. Arrays do not override `Object.equals`, so two different array objects are unequal even with the same elements. Arrays are allowed as components; they are only a poor fit.
```

## Practice

1. Write `record Email(String value)` whose compact constructor trims the value, lowercases it, and rejects strings without exactly one `@`. Show that `new Email(" Ada@X.io ")` equals `new Email("ada@x.io")`.
2. Model a payment result as `sealed interface Result permits Approved, Declined` with two records, and write a `switch` that returns a message for each. Then add a third record and observe the compile error.
3. Write `record Matrix(int[][] cells)` that is genuinely immutable and has correct equality. (Hint: deep copy on the way in and out, and `Arrays.deepEquals`.)
4. Replace a method that returns `Object[] {name, count}` with a local record and compare readability.

## Quick revision {#quick-revision}

- `record Name(Type a, Type b) {}` — Java 16+. Generates `private final` fields, canonical constructor, accessors `a()`/`b()`, `equals`, `hashCode`, `toString` (`Name[a=…, b=…]`).
- Implicitly `final`, extends `java.lang.Record`; may implement interfaces; no extra instance fields (static fields allowed).
- Compact constructor `Name { ... }` validates/normalises parameters; fields are assigned after it runs.
- Other constructors must call `this(...)`.
- Equality is component-wise; exact `hashCode` value is unspecified.
- Shallowly immutable: copy lists/maps/arrays in the compact constructor. Arrays break equality.
- Deserialisation calls the canonical constructor.
- Pairs with sealed interfaces and record patterns (Java 21) for exhaustive `switch`.
- Not for JPA entities, mutable state or secrets in `toString`.

## Key takeaways {#key-takeaways}

- A record declares that a type *is* its data; the compiler then writes the boilerplate correctly.
- Value equality makes records natural map keys, DTOs and value objects.
- Final fields give shallow immutability only; defensive copies make it real.
- Put validation in the compact constructor so no invalid instance can exist.
- Use records with sealed interfaces and pattern matching to model closed sets of data shapes.
- Choose a regular class when you need encapsulation, mutable state or framework proxies.
