---
summary: A method reference such as String::length is a shorthand for a lambda that only calls an existing method. You will learn the four kinds of method reference, how the compiler matches them to a functional interface, the subtle difference between bound and unbound references, and when a lambda is clearer.
difficulty: intermediate
minutes: 35
objectives:
  - Identify the four kinds of method reference and write the equivalent lambda for each
  - Explain how the compiler matches a method reference to a functional interface's parameters and return type
  - Distinguish bound (expr::method) from unbound (Type::method) references, including when the receiver is evaluated
  - Use constructor and array-constructor references with Supplier, Function and toArray
  - Diagnose ambiguity and arity errors with overloaded methods
---

## Introduction

Many lambdas do nothing except pass their arguments to a method that already exists:

```java
names.forEach(n -> System.out.println(n));
words.stream().map(w -> w.toUpperCase());
ids.stream().map(id -> new UserId(id));
```

The lambda adds nothing but parameter names. A **method reference** (Java 8+) names the method directly with the `::` operator:

```java
names.forEach(System.out::println);
words.stream().map(String::toUpperCase);
ids.stream().map(UserId::new);
```

A method reference is not a different kind of object. Like a lambda, it is converted to an instance of a functional interface ([[c1-functional-interfaces]]); it is purely a more compact way to write a lambda whose body is a single method call. When the method's name describes the operation well, the reference reads better than the lambda: `map(Order::total)` says "map each order to its total" with nothing to decode.

## Before you start

- **Lambdas** — target typing and capture. See [[c1-lambdas]].
- **Functional interfaces** — `Function`, `BiFunction`, `Supplier`, `Consumer`, `Predicate`. See [[c1-functional-interfaces]].
- **Static versus instance methods and constructors** — see [[c1-methods]] and [[c1-constructors]].
- **Method overloading** — needed for the ambiguity section. See [[c1-method-overloading]].

## The intuition

A lambda is a recipe you write out step by step; a method reference is pointing at a recipe that already exists in a book and saying "use that one". The interface still decides *how many ingredients go in and what comes out*; the referenced method must accept those ingredients and produce that result.

The one idea that makes all four kinds click is: **where do the functional interface's arguments go?** They become the method's parameters — and, for one kind, the first argument becomes the object the method is called on.

## The four kinds

| Kind | Syntax | Example | Equivalent lambda |
|---|---|---|---|
| Static method | `Type::staticMethod` | `Integer::parseInt` | `s -> Integer.parseInt(s)` |
| Bound instance method (particular object) | `expr::method` | `System.out::println`, `prefix::concat` | `x -> System.out.println(x)` |
| Unbound instance method (arbitrary object of a type) | `Type::instanceMethod` | `String::toUpperCase`, `String::compareTo` | `s -> s.toUpperCase()`, `(a, b) -> a.compareTo(b)` |
| Constructor | `Type::new`, `int[]::new` | `ArrayList::new`, `UserId::new` | `() -> new ArrayList<>()`, `n -> new int[n]` |

```java title="FourKinds.java"
import java.util.*;
import java.util.function.*;

public class FourKinds {
    record UserId(String value) {}

    public static void main(String[] args) {
        Function<String, Integer> parse = Integer::parseInt;          // static
        String prefix = "user-";
        Function<String, String> addPrefix = prefix::concat;          // bound
        Function<String, String> upper = String::toUpperCase;         // unbound, 1 arg
        BiFunction<String, String, Boolean> starts = String::startsWith; // unbound, 2 args
        Function<String, UserId> makeId = UserId::new;                // constructor
        IntFunction<String[]> makeArray = String[]::new;              // array constructor

        System.out.println(parse.apply("42") + 1);
        System.out.println(addPrefix.apply("ana"));
        System.out.println(upper.apply("shout"));
        System.out.println(starts.apply("stream", "str"));
        System.out.println(makeId.apply("u-7"));
        System.out.println(makeArray.apply(3).length);
    }
}
```

```output
43
user-ana
SHOUT
true
UserId[value=u-7]
3
```

Look at the unbound examples closely. `String::toUpperCase` takes no parameters as a method, yet it fits `Function<String, String>`, which has one input. The function's input becomes the **receiver** — the object before the dot. `String::startsWith` takes one parameter as a method, yet fits a `BiFunction` with two inputs: the first input is the receiver and the second is the argument. This is why `Type::instanceMethod` is called **unbound**: the object it runs on is not fixed yet; it is supplied each time the function is called.

A **bound** reference, `prefix::concat`, has its receiver fixed already — the string `"user-"`. All of the function's inputs become method arguments.

## How the compiler matches a reference

Given a target functional interface with parameter types `P1..Pn` and return type `R`, the compiler looks for a method that fits:

1. **Static or bound:** a method callable with arguments `(P1, ..., Pn)`.
2. **Unbound (`Type::m`):** an instance method on `P1` (which must be `Type` or a subtype) callable with `(P2, ..., Pn)`.
3. **Constructor:** a constructor callable with `(P1, ..., Pn)`.

Then the return type must be compatible with `R` (with boxing, unboxing or widening as needed); if `R` is `void`, any result is discarded. Overload resolution happens among the candidates exactly as for an ordinary call.

So the *same reference* can mean different methods depending on the target. `Integer::new` with `Function<String, Integer>` would pick the `String` constructor; with `Supplier<Integer>` it fails because `Integer` has no no-argument constructor. (Those constructors are deprecated since Java 9 in favour of `Integer.valueOf`, but they show the rule.) Similarly, with a record `Point(int x, int y)`, `Point::new` fits `BiFunction<Integer, Integer, Point>` but not `Function<Integer, Point>` — the arity must match.

### Ambiguity with overloads

When both the static and unbound interpretations fit, the compiler refuses to guess. `Integer::toString` is the textbook case: `Integer` has both `static String toString(int i)` and an instance method `String toString()`. As a `Function<Integer, String>`, the static form takes the `Integer` as its argument, and the unbound form takes it as the receiver — both match.

```java
Function<Integer, String> f = Integer::toString;
// error: incompatible types: invalid method reference
//   reference to toString is ambiguous
```

Write the lambda you mean instead: `i -> Integer.toString(i)` or `i -> i.toString()`, or use `String::valueOf`.

Overloaded *receiving* methods are the mirror case. `executor.submit(this::work)` must choose between `submit(Runnable)` and `submit(Callable<T>)`: if `work()` returns a value, `Callable` is chosen; if it is `void`, only `Runnable` fits.

## Bound references evaluate their receiver early

A bound reference `expr::method` evaluates `expr` **once, when the reference is created**, and stores the result. A lambda `x -> expr.method(x)` evaluates `expr` **every time it is called**. Usually this makes no difference, but it does when `expr` is null or changes:

```java title="BoundTiming.java"
import java.util.function.*;

public class BoundTiming {
    static String greeting = "hello";

    public static void main(String[] args) {
        Supplier<Integer> ref = greeting::length;          // receiver captured now
        Supplier<Integer> lambda = () -> greeting.length(); // field read on each call
        greeting = "hi";
        System.out.println(ref.get() + " " + lambda.get());

        String missing = null;
        try {
            Supplier<Integer> bad = missing::length;       // NPE here, at creation
        } catch (NullPointerException e) {
            System.out.println("NPE when the reference is created");
        }
        Supplier<Integer> lazy = () -> missing.length();   // fine until called
        System.out.println("lambda created without error");
    }
}
```

```output
5 2
NPE when the reference is created
lambda created without error
```

The bound reference kept the original `"hello"` object; the lambda read the field again and saw `"hi"`. And `missing::length` throws `NullPointerException` at the line where it is created, because Java checks the receiver immediately (the same reason `Optional.of(null)` fails fast — see [[c1-optional]]).

`this::method` and `super::method` are bound references too, with `this` as the receiver. `super::method` calls the superclass version even if the current class overrides it.

## Worked example: a small pipeline with every kind

```java title="Report.java"
import java.util.*;
import java.util.stream.*;

public class Report {
    record Sale(String region, int amount) {
        static Sale parse(String line) {
            String[] p = line.split(",");
            return new Sale(p[0].strip(), Integer.parseInt(p[1].strip()));
        }
        boolean isLarge() { return amount >= 100; }
    }

    private final StringBuilder log = new StringBuilder();

    private void record(Sale s) { log.append(s.region()).append(';'); }

    void run(List<String> lines) {
        List<Sale> sales = lines.stream()
            .map(Sale::parse)                          // static
            .toList();

        sales.stream()
            .filter(Sale::isLarge)                     // unbound
            .forEach(this::record);                    // bound to this

        String[] regions = sales.stream()
            .map(Sale::region)                         // unbound (record accessor)
            .distinct()
            .sorted(Comparator.comparing(String::length).thenComparing(String::compareTo))
            .toArray(String[]::new);                   // array constructor

        TreeMap<String, Integer> totals = sales.stream()
            .collect(Collectors.toMap(Sale::region, Sale::amount, Integer::sum,
                                      TreeMap::new));  // constructor + static

        System.out.println(log);
        System.out.println(Arrays.toString(regions));
        System.out.println(totals);
    }

    public static void main(String[] args) {
        new Report().run(List.of("north, 120", "east, 40", "north, 30", "south, 250"));
    }
}
```

```output
north;south;
[east, north, south]
{east=40, north=150, south=250}
```

Each reference maps to the shape its position needs. `map` wants a `Function<String, Sale>`, so the static `Sale::parse(String)` fits. `filter` wants a `Predicate<Sale>`; the unbound `Sale::isLarge` takes the sale as receiver and returns `boolean`. `forEach` wants a `Consumer<Sale>`; the bound `this::record` passes the sale as the argument. `toArray(String[]::new)` gets an `IntFunction<String[]>` that creates an array of the right size — without it, `toArray()` returns `Object[]`. `Integer::sum` is a static `(int, int) -> int` used as a `BinaryOperator<Integer>`, with unboxing and boxing handled by the compiler. `String::compareTo` is an unbound two-argument reference serving as a `Comparator<String>`.

## How it works internally

Method references compile to the same `invokedynamic` + `LambdaMetafactory` mechanism as lambdas (described in [[c1-lambdas]]), with one difference: for most references `javac` does not need to generate a synthetic `lambda$...` method, because the target method already exists. The bootstrap is handed a method handle pointing straight at `String::toUpperCase` (or the constructor). For a bound reference, the receiver is evaluated, null-checked (via `Objects.requireNonNull`) and captured as the lambda object's state.

Performance is the same as the equivalent lambda after JIT compilation. Choose between them for readability, not speed. Method references are also **not function pointers** in the C sense: the result is an object implementing an interface, and you cannot reference arbitrary expressions, only methods and constructors.

## Trade-offs: reference or lambda?

Use a method reference when it names exactly the operation and nothing else: `map(User::email)`, `forEach(System.out::println)`, `toArray(String[]::new)`. Use a lambda when the method reference would be ambiguous, when arguments need reordering or extra constants (`s -> s.substring(0, 3)`), when you need several steps, or when the receiver should be evaluated lazily. A reference that forces the reader to think about which of four kinds it is and which overload applies has stopped being a readability win. A good middle ground for long logic is to extract a well-named private method and refer to it: `filter(this::isEligibleForRefund)`.

For comparators, prefer primitive-specialised factories when the key is a number: `Comparator.comparingInt(String::length)` avoids boxing every length into an `Integer`, unlike `Comparator.comparing(String::length)`. Both sort identically.

## Common mistakes

- **Wrong arity for a constructor reference.** `Supplier<Point> s = Point::new;` fails when `Point` has only a two-argument constructor. Match the interface: `BiFunction<Integer, Integer, Point>`.
- **Confusing static with unbound.** `Function<String, Integer> f = String::length;` works (unbound); writing `Integer::parseInt` expecting it to be called on the string confuses which object receives the call. Ask: does the method take the input as an argument, or run on it?
- **Ambiguous references** like `Integer::toString` with `Function<Integer, String>`. Use a lambda or `String::valueOf`.
- **Null receivers in bound references.** `obj::method` throws immediately if `obj` is null; use a lambda if `obj` may legitimately be null until the call.
- **Expecting a bound reference to see later changes** to the variable or field it came from. It captured the object at creation.
- **`toArray()` without a generator** returns `Object[]`, and casting it to `String[]` throws `ClassCastException`. Pass `String[]::new`.

## Interview perspective

**"What is a method reference?"** Shorthand for a lambda that calls one existing method or constructor; it converts to a functional interface like any lambda. Then list the four kinds with an example each.

**"Difference between `String::length` and `str::length`?"** Unbound versus bound: the first takes the string as the function's input; the second always uses `str` and takes no input (`Supplier<Integer>`).

**"Is a method reference faster than a lambda?"** No meaningful difference after JIT; both use `invokedynamic`. Readability is the reason.

**Follow-ups.** "When is the receiver of a bound reference evaluated?" — at creation, with an immediate null check. "Why does `Integer::toString` fail as a `Function<Integer, String>`?" — static and instance interpretations both match.

```quiz
Q: Which functional interface fits the unbound reference `String::concat` (signature `String concat(String other)`)?
- [ ] `Function<String, String>`
- [x] `BinaryOperator<String>`
- [ ] `Supplier<String>`
- [ ] `UnaryOperator<String>`
> In an unbound reference the first input is the receiver and the rest are arguments. `concat` needs a receiver and one argument, so two inputs and one output, all `String`: `BinaryOperator<String>` (a `BiFunction<String, String, String>`). A one-input `Function` only fits a bound reference such as `prefix::concat`.
```

```quiz
Q: `String s = null; Supplier<Integer> r = s::length;` — what happens?
- [ ] Compile error
- [x] `NullPointerException` on that line, when the reference is created
- [ ] `NullPointerException` only when `r.get()` is called
- [ ] `r.get()` returns 0
> A bound reference evaluates and null-checks its receiver at creation time. The lambda `() -> s.length()` would defer the failure until `get()` is called — the key behavioural difference between them.
```

```quiz
Q: `record Point(int x, int y)` — which target type accepts `Point::new`?
- [ ] `Supplier<Point>`
- [ ] `Function<Integer, Point>`
- [x] `BiFunction<Integer, Integer, Point>`
- [ ] `Consumer<Point>`
> The record's canonical constructor takes two `int`s. A constructor reference passes all of the interface's inputs to the constructor, so the interface must have two inputs (unboxed to `int`) and return `Point`. `Consumer` returns nothing, and the other two have the wrong number of inputs.
```

## Practice

1. For each of the four kinds, write a method reference and the equivalent lambda, assign both to the same functional interface type, and check they produce the same results.
2. Reproduce the `Integer::toString` ambiguity error, then fix it three different ways.
3. Write a stream that parses a list of CSV lines into records using a static factory reference, filters with an unbound boolean method, and collects to an array with an array constructor reference.
4. Demonstrate the bound-receiver timing difference with a mutable field, and explain the output to a colleague.

## Quick revision {#quick-revision}

- `::` creates a method reference: shorthand for a lambda whose body is one method or constructor call.
- Four kinds: static `Type::m`; bound `expr::m`; unbound `Type::instanceM` (first input is the receiver); constructor `Type::new`, `int[]::new`.
- Meaning comes from the target functional interface; arity and return type must fit.
- Bound receivers are evaluated and null-checked once, at creation; lambdas re-evaluate on each call.
- Ambiguity (e.g. `Integer::toString`) when static and unbound interpretations both fit: use a lambda.
- `this::m` and `super::m` are bound references.
- Same performance as lambdas; choose for readability.
- `toArray(String[]::new)` for typed arrays; `comparingInt(String::length)` to avoid boxing.

## Key takeaways {#key-takeaways}

- A method reference is a lambda that only delegates, written by naming the method.
- To understand any reference, ask where the interface's inputs go: arguments, receiver, or constructor parameters.
- Unbound `Type::method` uses the first input as the object; bound `expr::method` has its object fixed.
- Bound references capture their receiver early, which changes behaviour when it is null or reassigned.
- Prefer a lambda whenever a reference would be ambiguous or harder to read.
