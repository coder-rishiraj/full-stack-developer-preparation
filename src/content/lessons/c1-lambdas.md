---
summary: A lambda expression is a compact way to write a piece of behaviour and pass it around as a value. You will learn the syntax, how the compiler decides what a lambda means from its target type, the effectively-final capture rule, how lambdas differ from anonymous classes, and how the JVM runs them.
difficulty: intermediate
minutes: 45
objectives:
  - Write lambdas in each syntactic form and explain when parentheses, braces and return are required
  - Explain target typing and why a lambda has no meaning without a functional interface to convert to
  - Apply the effectively-final rule and fix code that tries to mutate a captured local
  - Compare lambdas with anonymous inner classes, including the meaning of this
  - Describe how invokedynamic and LambdaMetafactory turn a lambda into an object at run time
  - Handle checked exceptions and debugging inside lambda-heavy code
---

## Introduction

Many Java APIs need you to hand them a small piece of behaviour rather than a value: *how* to compare two strings when sorting, *what* to do when a button is clicked, *which* orders to keep when filtering a list. Before Java 8 the only way to pass behaviour was to wrap it in an object, usually an **anonymous inner class** — a class declared and instantiated in one expression. Sorting names by length looked like this:

```java title="SortOld.java"
import java.util.*;

public class SortOld {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>(List.of("charlie", "Ada", "bob"));
        Collections.sort(names, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return Integer.compare(a.length(), b.length());
            }
        });
        System.out.println(names);
    }
}
```

```output
[Ada, bob, charlie]
```

Five lines of ceremony surround one line of real logic: `Integer.compare(a.length(), b.length())`. A **lambda expression** (Java 8+) lets you write just the logic:

```java title="SortNew.java"
import java.util.*;

public class SortNew {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>(List.of("charlie", "Ada", "bob"));
        names.sort((a, b) -> Integer.compare(a.length(), b.length()));
        System.out.println(names);
    }
}
```

```output
[Ada, bob, charlie]
```

A lambda is an anonymous function: a parameter list, an arrow `->`, and a body. It has no name and does not belong to a class you declare. It is still an object at run time — Java did not add free-standing functions to the language — but the compiler and JVM build that object for you.

Lambdas are everywhere in modern Java: the Stream API ([[c1-streams]]), `Optional` ([[c1-optional]]), `Comparator` factories, `CompletableFuture`, `Map.computeIfAbsent`, Spring configuration callbacks, and event listeners. Reading and writing them fluently is a basic skill for any backend engineer.

## Before you start

- **Interfaces** — what an abstract method is and how a class implements an interface. See [[c1-interfaces]].
- **Generics** — reading types like `Comparator<String>` and `Function<String, Integer>`. See [[c1-generics]].
- **Methods and local variables** — parameters, return types and scope. See [[c1-methods]].

The interfaces that lambdas convert to are taught in detail in [[c1-functional-interfaces]]; this lesson uses a few of them (`Comparator`, `Runnable`, `Function`, `Predicate`) and explains each where it appears.

## The intuition

Think of a lambda as a **recipe card** you hand to someone else. `names.sort(...)` already knows how to sort — it knows the algorithm, the loop, the swapping. What it does not know is your rule for "which comes first". You write that rule on a card and hand it over; the sort method reads the card each time it needs to compare two elements.

The card does nothing on its own. Writing `(a, b) -> Integer.compare(a.length(), b.length())` does not compare anything; it creates an object that *can* compare when someone calls it. This is called **deferred execution**: the body runs later, possibly many times, possibly never. Keep this in mind — many lambda surprises come from forgetting that the code inside the arrow runs at a different time from the code around it.

Where the analogy stops working: a recipe card is just text, but a lambda can also **capture** values from the place where it was written, such as a local variable holding a threshold. Those captured values travel with it.

## Lambda syntax

A lambda has three parts: parameters, the arrow token `->`, and a body.

| Form | Example | Notes |
|---|---|---|
| No parameters | `() -> System.out.println("hi")` | Empty parentheses are required |
| One parameter | `s -> s.trim()` | Parentheses optional for exactly one untyped parameter |
| Several parameters | `(a, b) -> a.compareTo(b)` | Parentheses required |
| Explicit types | `(String a, String b) -> a.compareTo(b)` | All or none of the parameters must be typed |
| `var` parameters (Java 11+) | `(var a, var b) -> a.compareTo(b)` | Useful when you want an annotation, e.g. `(@NonNull var a)` |
| Block body | `x -> { int y = x * 2; return y + 1; }` | Braces, semicolons and `return` as in a method |

The body comes in two shapes. An **expression body** is a single expression; its value is the lambda's result, with no `return` keyword: `x -> x * 2`. A **block body** is a braced block of statements, exactly like a method body; if the lambda must return a value, every path needs a `return`. Mixing the two is a common compile error: `x -> { x * 2 }` is wrong because `x * 2;` is not a statement and nothing is returned. Write `x -> x * 2` or `x -> { return x * 2; }`.

A void-compatible expression is allowed where no result is expected. `s -> list.add(s)` can be used as a `Consumer<String>` (which returns nothing) even though `add` returns a `boolean`; the result is discarded. The reverse is not true: `s -> { list.add(s); }` cannot be used where a value must be returned.

## Target typing: a lambda needs a home

A lambda on its own has no type. The statement `var f = x -> x * 2;` does not compile — the compiler cannot tell whether `x` is an `int`, a `String` or anything else, or what interface the object should implement. A lambda is only legal in a place where the compiler expects a **functional interface**: an interface with exactly one abstract method. That expected type is the lambda's **target type**.

Target types come from context: the declared type of a variable, a method parameter, a return type, or a cast.

```java title="TargetTyping.java"
import java.util.function.*;

public class TargetTyping {
    public static void main(String[] args) {
        Function<String, Integer> length = s -> s.length();
        Predicate<String> isEmpty = s -> s.isEmpty();
        Runnable hello = () -> System.out.println("hello");

        System.out.println(length.apply("lambda"));
        System.out.println(isEmpty.test(""));
        hello.run();

        Object o = (Runnable) () -> System.out.println("cast gives the target");
        ((Runnable) o).run();
    }
}
```

```output
6
true
hello
cast gives the target
```

From the target type the compiler learns three things: the parameter types (`Function<String, Integer>` says `s` is a `String`), the required return type (`Integer`), and which method the lambda implements (`apply`). That is why the same text can mean different things. `s -> s.isEmpty()` could be a `Predicate<String>`, a `Function<String, Boolean>`, or your own `interface Check { boolean ok(String s); }`. The body is identical; the object created implements whichever interface the context asks for.

You call a lambda through the interface's method name: `length.apply(...)`, `isEmpty.test(...)`, `hello.run()`. There is no `length("lambda")` call syntax in Java, because `length` is an ordinary reference to an object.

> [!NOTE] Overloads and ambiguity
> When a method is overloaded with two different functional interface parameters, a lambda may fit both and the call becomes ambiguous. `ExecutorService.submit` accepts both `Runnable` and `Callable<T>`; `submit(() -> work())` picks `Callable` if `work()` returns a value and `Runnable` if it is `void`. When the compiler cannot decide, add explicit parameter types or a cast.

## Capturing variables: the effectively-final rule

A lambda can read variables from the scope where it is written. This is called **capturing**.

```java title="Capture.java"
import java.util.*;
import java.util.function.*;

public class Capture {
    public static void main(String[] args) {
        int minLength = 4;  // never reassigned, so it is effectively final
        Predicate<String> longEnough = s -> s.length() >= minLength;

        List<String> words = List.of("go", "java", "jvm", "lambda");
        for (String w : words) {
            System.out.println(w + " " + longEnough.test(w));
        }
    }
}
```

```output
go false
java true
jvm false
lambda true
```

Java imposes one rule: a captured **local variable** (or parameter) must be **final or effectively final**. *Effectively final* means it is never assigned again after initialisation, so adding `final` in front would not cause an error. If you add `minLength = 5;` anywhere in `main`, even after the lambda, the code no longer compiles:

```text
error: local variables referenced from a lambda expression must be final or effectively final
```

Why this rule? A local variable lives in the method's stack frame, which disappears when the method returns — but a lambda can outlive the method (it can be stored in a field, returned, or run on another thread). So Java does not let the lambda refer to the variable itself; it **copies the value** into the lambda object when the lambda is created. If the variable could still change afterwards, the copy and the original would silently disagree. Requiring the variable to be effectively final makes the copy indistinguishable from the original, and it also rules out data races on locals between threads.

The rule applies only to local variables and parameters. A lambda can read *and* write **fields** (instance or static), because fields live on the heap and the lambda reaches them through a reference (`this` or the class). That freedom is also the danger: mutating a shared field from a lambda used in a parallel stream is a race condition.

The rule restricts reassignment of the variable, not mutation of the object it points to. `List<String> seen = new ArrayList<>(); words.forEach(w -> seen.add(w));` compiles because `seen` itself is never reassigned. It works in sequential code, but it is the wrong habit: in a parallel stream `ArrayList.add` from several threads corrupts the list. Prefer producing a result (`collect`, `toList()`, `reduce`) over mutating outside state — see [[c1-streams]].

> [!MISTAKE] The single-element array trick
> To "get around" the rule, people write `int[] count = {0}; list.forEach(x -> count[0]++);`. It compiles, but it hides the real problem rather than solving it: the counter is shared mutable state and breaks under parallelism. Use `list.size()`, `stream().count()`, or an `AtomicInteger` when a counter really is shared across threads.

## Lambdas versus anonymous inner classes

A lambda is not just shorter syntax for an anonymous class. They differ in four ways that matter.

| Aspect | Anonymous inner class | Lambda |
|---|---|---|
| What it can implement | Any interface or class, any number of methods | Only a functional interface (one abstract method) |
| Meaning of `this` | The anonymous class instance | The enclosing instance (same as outside the lambda) |
| Scope | Introduces a new scope; may shadow outer names | Same scope as the enclosing block; cannot redeclare a local |
| Compilation | A separate `Outer$1.class` file per class | No class file; generated at run time via `invokedynamic` |
| State | Can declare its own fields | Cannot declare fields |

The `this` difference is the one that surprises people:

```java title="ThisDemo.java"
public class ThisDemo {
    private final String name = "outer";

    @Override
    public String toString() { return "ThisDemo(" + name + ")"; }

    void run() {
        Runnable anon = new Runnable() {
            @Override public void run() { System.out.println("anon this = " + this); }
            @Override public String toString() { return "anonymous Runnable"; }
        };
        Runnable lambda = () -> System.out.println("lambda this = " + this);
        anon.run();
        lambda.run();
    }

    public static void main(String[] args) {
        new ThisDemo().run();
    }
}
```

```output
anon this = anonymous Runnable
lambda this = ThisDemo(outer)
```

Inside the anonymous class, `this` is the new `Runnable` object. Inside the lambda, `this` means exactly what it means on the line before the lambda: the `ThisDemo` instance. This is called **lexical scoping**: the lambda's body is treated as part of the surrounding code. The same rule explains why `int x = 1; Runnable r = () -> { int x = 2; };` fails — the lambda body is in the same scope, so `x` is already declared.

Choose an anonymous class when you need more than one method, need fields, need `this` to refer to the callback object itself, or are extending an abstract class. Otherwise prefer a lambda. If an existing method already does the work, a method reference (`String::length`) is shorter still — see [[c1-method-references]].

## How it works internally

When `javac` compiles an anonymous class, it emits a separate class file. For a lambda it does something different, and lazier.

1. The lambda body is moved into a **private synthetic method** in the enclosing class, named something like `lambda$main$0`. Captured variables become extra parameters of that method.
2. At the place where the lambda appears, `javac` emits an **`invokedynamic`** instruction instead of `new`. Its bootstrap method is `LambdaMetafactory.metafactory`.
3. The first time that instruction executes, the JVM calls the bootstrap method. It spins up (at run time, in memory) a small hidden class that implements the functional interface and whose single method calls `lambda$main$0`. The call site is then linked to a factory for that class.
4. Every later execution of the same instruction calls the linked factory directly. If the lambda **captures nothing**, current HotSpot JVMs return the same instance every time; if it captures values, each evaluation creates a new small object holding the copies.

```mermaid title="From lambda expression to object"
flowchart LR
  A["Source: s -> s.length() >= min"] --> B["javac: private static lambda$main$0(int, String)"]
  A --> C["javac: invokedynamic call site"]
  C -->|"first execution"| D["LambdaMetafactory bootstrap"]
  D --> E["hidden class implementing Predicate"]
  C -->|"each execution"| F["Predicate object holding copy of min"]
  F -->|"test(s)"| B
```

You can see the synthetic method with `javap -p`:

```text
$ javap -p Capture.class
public class Capture {
  public Capture();
  public static void main(java.lang.String[]);
  private static boolean lambda$main$0(int, java.lang.String);
}
```

Notice the `int` parameter: that is the captured `minLength` being passed in. This design has practical consequences. There are no extra class files to load at start-up; the strategy for building lambda objects can change between JDK versions without recompiling your code; and after the Just-In-Time (JIT) compiler inlines the call, a lambda is usually as fast as the equivalent hand-written class. The first execution pays a one-off linkage cost, which is why very lambda-heavy start-up code is slightly slower the first time through.

Whether two evaluations return the *same* object is an implementation detail. Never use `==` on lambdas or rely on their `toString()` (which prints something like `Capture$$Lambda/0x...@1b6d3586`).

> [!NOTE] Serialization
> Lambdas are not serializable by default. A lambda becomes serializable only if its target type is serializable, for example through an intersection cast `(Runnable & Serializable) () -> ...`. Serializing lambdas is fragile across code changes and is best avoided.

## Checked exceptions and control flow

The standard functional interfaces (`Function`, `Predicate`, `Consumer`, `Supplier`) declare no checked exceptions on their abstract method. A lambda body therefore cannot throw a checked exception like `IOException` when it targets one of them:

```java
// Does not compile: unreported exception IOException
paths.forEach(p -> Files.readString(p));
```

There are three common fixes. Catch it inside the lambda and rethrow as an unchecked exception (`UncheckedIOException` exists for exactly this); move the body into a named method that handles the exception, and refer to that method; or declare your own functional interface whose method `throws IOException` when the calling code really should propagate it. Callers of `Callable<V>` already allow `throws Exception`, which is one reason `ExecutorService.submit` accepts it.

```java title="Unchecked.java"
import java.io.*;
import java.util.*;

public class Unchecked {
    static String load(String name) throws IOException {
        if (name.isEmpty()) throw new IOException("empty name");
        return "contents of " + name;
    }

    public static void main(String[] args) {
        List<String> names = List.of("a.txt", "b.txt");
        names.forEach(n -> {
            try {
                System.out.println(load(n));
            } catch (IOException e) {
                throw new UncheckedIOException(e);  // keeps the original as the cause
            }
        });
    }
}
```

```output
contents of a.txt
contents of b.txt
```

Control flow is also local to the lambda. `return` inside a block body returns from the *lambda*, not from the enclosing method. `break` and `continue` cannot jump to a loop outside the lambda. In `list.forEach(x -> { if (x == 3) return; ... })`, the `return` only skips the rest of that one element's body — it behaves like `continue`. If you need to stop early, use a plain `for` loop or a stream short-circuiting operation such as `anyMatch`, `findFirst` or `takeWhile`.

## Worked example: a configurable discount rule

Here lambdas let one method apply different business rules without a class per rule. The rule is chosen at run time, captured values carry configuration, and the rules compose.

```java title="Discounts.java"
import java.util.*;
import java.util.function.*;

public class Discounts {
    record Order(String customer, double total, boolean firstOrder) {}

    static List<String> apply(List<Order> orders, Predicate<Order> eligible,
                              UnaryOperator<Double> discount) {
        List<String> out = new ArrayList<>();
        for (Order o : orders) {
            double price = eligible.test(o) ? discount.apply(o.total()) : o.total();
            out.add(o.customer() + "=" + String.format("%.2f", price));
        }
        return out;
    }

    public static void main(String[] args) {
        List<Order> orders = List.of(
            new Order("ana", 120.0, false),
            new Order("ben", 40.0, true),
            new Order("cy", 80.0, true));

        double threshold = 50.0;            // captured: effectively final
        Predicate<Order> big = o -> o.total() >= threshold;
        Predicate<Order> first = Order::firstOrder;

        System.out.println(apply(orders, big, t -> t * 0.9));
        System.out.println(apply(orders, big.or(first), t -> t - 5));
        System.out.println(apply(orders, big.and(first), t -> t * 0.5));
    }
}
```

```output
[ana=108.00, ben=40.00, cy=72.00]
[ana=115.00, ben=35.00, cy=75.00]
[ana=120.00, ben=40.00, cy=40.00]
```

Walk through it. `apply` contains the loop once; it knows nothing about which orders qualify or how the discount is computed — those arrive as a `Predicate<Order>` (a function from `Order` to `boolean`, called with `test`) and a `UnaryOperator<Double>` (a function from `Double` to `Double`, called with `apply`). The lambda `big` captures `threshold`; if you later wrote `threshold = 60;` the program would stop compiling, which protects you from wondering which threshold `big` uses. `big.or(first)` and `big.and(first)` build new predicates from existing ones using default methods on `Predicate`, explained in [[c1-functional-interfaces]]. For `ben`, the first line leaves 40.00 unchanged because 40 is below the threshold; the second line gives 35.00 because `first` matches.

## In real systems

- **Collections and streams.** `list.removeIf(o -> o.isExpired())`, `map.computeIfAbsent(key, k -> new ArrayList<>())`, and every `filter`/`map` in a stream pipeline take lambdas.
- **Sorting.** `orders.sort(Comparator.comparing(Order::total).reversed())` builds comparators from small functions instead of writing `compare` methods.
- **Asynchronous code.** `CompletableFuture.supplyAsync(() -> client.fetch(id)).thenApply(r -> r.body())` chains work that runs later on other threads — deferred execution in its purest form.
- **Frameworks.** Spring Security's `http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())` and many builder-style configuration APIs take lambdas so you can customise one part of a configuration in place.
- **Lazy logging.** `logger.debug(() -> "state=" + expensiveDump())` (supported by Log4j 2 and `java.util.logging`) only builds the message if debug logging is enabled.

## Trade-offs and alternatives

Lambdas make behaviour cheap to write and pass, which removes boilerplate and enables lazy, composable APIs. The costs are mainly about readability and diagnostics. A ten-line lambda nested three levels deep inside a stream is harder to read than a named method with a descriptive name. Stack traces through lambdas contain frames like `lambda$main$0`, which are less informative than a real method name. Checked exceptions need wrapping. And because a lambda cannot hold its own state, stateful callbacks need a class.

Rules of thumb: keep lambdas to one or two lines; when the logic grows, extract a `private` method and use a method reference to it; use an anonymous or named class when you need several methods, fields, or a `this` that refers to the callback; and use a plain loop when you need `break`, early `return` from the enclosing method, or checked exceptions to flow naturally.

## Common mistakes

- **Reassigning a captured local.** `int count = 0; list.forEach(x -> count++);` does not compile. Compute the value instead (`list.size()`, `stream().filter(...).count()`), or use a field or `AtomicInteger` if it really is shared state.
- **Missing `return` in a block body.** `x -> { x * 2; }` fails. Either drop the braces or write `return x * 2;`.
- **Expecting `return` to leave the outer method.** Inside `forEach`, `return` only ends that element's lambda call. Use a loop or a short-circuiting stream operation.
- **Mutating shared state from lambdas in parallel streams.** `parallelStream().forEach(x -> results.add(x))` with an `ArrayList` loses elements or throws. Use `collect` or `toList()`.
- **Assigning a lambda to a non-functional type.** `Object o = () -> {};` fails because `Object` is not a functional interface. Use a functional interface type, or cast.
- **Calling a null lambda.** A field `Predicate<T> rule;` left `null` throws `NullPointerException` when you call `rule.test(x)`. Validate callbacks at construction time with `Objects.requireNonNull`.

## Interview perspective

**"What is a lambda expression?"** A strong answer: an anonymous function that implements the single abstract method of a functional interface; its parameter and return types come from the target type; it allows behaviour to be passed as a value with deferred execution. Mention that at run time it is an object.

**"Lambda versus anonymous class?"** Cover the four differences: only functional interfaces, lexical `this`, no new scope, and `invokedynamic` instead of a class file. Interviewers listen for the `this` point.

**"What is effectively final and why is it required?"** Never reassigned after initialisation. Lambdas capture the *value* of locals because the stack frame may be gone when the lambda runs; immutability keeps the copy consistent and avoids races. Fields are not restricted.

**Follow-ups.** "How are lambdas compiled?" — synthetic private method, `invokedynamic`, `LambdaMetafactory`, non-capturing lambdas may be reused. "Can a lambda throw a checked exception?" — only if the functional interface's method declares it; otherwise wrap it.

```quiz
Q: Why does Java require captured local variables to be effectively final?
- [ ] Because lambdas are compiled to static methods, which cannot see locals
- [x] Because the lambda stores a copy of the value, and it may run after the method's stack frame is gone
- [ ] Because the garbage collector cannot track local variables
- [ ] Because lambdas always run on a different thread
> The lambda object receives a copy of the local's value when it is created; the original lives in a stack frame that may disappear. If the variable could change afterwards, the copy and the original would disagree, so Java forbids reassignment. Lambdas often run on the same thread, and instance-capturing lambdas compile to instance methods, so the other options are wrong.
```

```quiz
Q: Inside a lambda written in an instance method of class `Order`, what does `this` refer to?
- [ ] The lambda object itself
- [x] The `Order` instance whose method contains the lambda
- [ ] Nothing — `this` is not allowed in lambdas
- [ ] The functional interface type
> Lambdas are lexically scoped: their body behaves as if it were written in the surrounding method, so `this` is the enclosing `Order`. In an anonymous inner class, `this` would be the anonymous object, which is the difference interviewers look for.
```

```quiz
Q: What does `list.forEach(x -> { if (x == 2) return; System.out.print(x); })` print for `List.of(1, 2, 3)`?
- [ ] `1`
- [x] `13`
- [ ] `123`
- [ ] It does not compile
> `return` exits only the lambda call for the current element, so `2` is skipped and iteration continues with `3`. It acts like `continue`, not like `break` and not like a return from the enclosing method.
```

## Practice

1. Rewrite three anonymous `Comparator` classes from an old codebase (or your own) as lambdas, then as `Comparator.comparing(...)` calls.
2. Write `static <T> List<T> keep(List<T> items, Predicate<T> rule)` and call it with three different lambdas, one of which captures a local variable.
3. Take code that increments a local counter inside `forEach`, explain the compile error, and fix it in two ways: once with a stream, once with a plain loop.
4. Compile a class containing one capturing and one non-capturing lambda and inspect it with `javap -p`. Identify the synthetic methods and their parameters.

## Quick revision {#quick-revision}

- Syntax: `params -> body`; `()` for none, optional parens for one untyped parameter, all-or-none explicit types.
- Expression body returns its value implicitly; block body needs `return` on every path (unless void).
- A lambda has no type of its own; it needs a target functional interface (variable, parameter, return, cast).
- Call through the interface method: `apply`, `test`, `accept`, `get`, `run`.
- Captured locals must be final or effectively final; values are copied. Fields can be read and written.
- Lambda vs anonymous class: functional interfaces only, lexical `this`, same scope, no class file.
- Compiled to a private synthetic method plus `invokedynamic` bootstrapped by `LambdaMetafactory`; non-capturing lambdas may be reused.
- Standard functional interfaces cannot throw checked exceptions: wrap (`UncheckedIOException`) or define your own interface.
- `return` in a lambda leaves the lambda only; no `break`/`continue` to outer loops.

## Key takeaways {#key-takeaways}

- A lambda is behaviour passed as a value; its body runs later, when the receiving code calls it.
- Its meaning comes from the target functional interface, which supplies parameter types, return type and method name.
- Captured local variables are copied, so they must be effectively final; avoid mutating outside state from lambdas.
- `this` inside a lambda is the enclosing instance, unlike in an anonymous class.
- Lambdas compile to `invokedynamic` call sites and synthetic methods, not separate class files.
- Keep lambdas short; extract named methods when logic grows or needs checked exceptions.
