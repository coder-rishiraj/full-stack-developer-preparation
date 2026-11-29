---
summary: Exceptions are Java's way of reporting that a method could not do its job. You will learn how a thrown exception travels up the call stack, how checked and unchecked exceptions differ, how try / catch / finally and try-with-resources guarantee cleanup, and how to design exceptions that make failures easy to diagnose.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how a thrown exception unwinds the call stack and which handler catches it
  - Classify any exception as checked, unchecked or an Error and say what the compiler requires for each
  - Predict the execution order of try, catch and finally blocks, including the return-override trap
  - Use try-with-resources correctly and explain suppressed exceptions
  - Design custom exceptions that preserve the cause and carry useful context
---

## Introduction

Every method makes a promise. `Integer.parseInt("42")` promises to return the number 42. But what should `Integer.parseInt("forty-two")` return? There is no correct `int` for that input. The method cannot keep its promise, and it needs a way to say so.

Older languages such as C answer this with **return codes**: the function returns `-1` or sets a global error variable, and the caller is supposed to check. The weakness is that checking is optional. A caller who forgets gets a garbage value and carries on, and the program fails much later, far away from the real cause.

Java's answer is the **exception**: an object that describes what went wrong, which the method **throws** instead of returning a value. Once thrown, the exception does not come back to the next line of the caller. It travels up the chain of method calls until some code that has declared "I can deal with this" **catches** it. If nobody catches it, the thread dies and the JVM prints a **stack trace**: the exception's type, its message, and the exact sequence of method calls that led to it.

That design gives three things return codes cannot. A failure cannot be silently ignored. The error path is separated from the normal path, so the main logic reads cleanly. And the stack trace points to the exact line where the problem began. Every Java codebase depends on this: reading files, calling databases, parsing JSON and validating input all report failure through exceptions, and Spring Boot turns uncaught exceptions in a controller into HTTP error responses.

This lesson covers the whole mechanism: the exception hierarchy, the checked / unchecked split, `try` / `catch` / `finally`, try-with-resources, `throw` versus `throws`, and how to write your own exception classes.

## Before you start

- **Classes, objects and inheritance** — exceptions are ordinary objects in a class hierarchy, and catching works by subtype. See [[c1-classes]] and [[c1-inheritance]].
- **Methods and the call stack** — you should know that each method call gets a frame that is removed when the method returns. See [[c1-methods]].
- **Interfaces** — try-with-resources works with any class implementing the `AutoCloseable` interface. See [[c1-interfaces]].

## The intuition

Picture a chain of command. A manager asks a team lead for a report; the team lead asks an analyst; the analyst discovers the source data is missing. The analyst does not invent numbers. They raise the problem with the person who asked. The team lead can fix it (use last month's data) or pass it further up. If it reaches the top and nobody can fix it, the project stops, and the written record shows exactly who asked whom for what.

In Java the chain of command is the **call stack**. `throw` is the analyst raising the problem. A `catch` block is someone in the chain saying "I know how to handle this kind of problem". The stack trace is the written record. Two details make the analogy imperfect, and both matter. First, the problem is handed up *automatically*: a method that does not catch an exception is skipped over without running any more of its code (except `finally` blocks). Second, a handler is chosen by the **type** of the exception, not by who is nearest and willing.

## How a thrown exception travels

Run this program and read the output alongside the code.

```java title="Main.java"
public class Main {
    static int parseAge(String text) {
        System.out.println("parseAge start");
        int age = Integer.parseInt(text);   // throws NumberFormatException
        System.out.println("parseAge end"); // skipped when parsing fails
        return age;
    }

    static void register(String text) {
        System.out.println("register start");
        int age = parseAge(text);
        System.out.println("registered age " + age); // also skipped
    }

    public static void main(String[] args) {
        try {
            register("30");
            register("thirty");
            System.out.println("never printed");
        } catch (NumberFormatException e) {
            System.out.println("caught: " + e.getMessage());
        }
        System.out.println("main continues");
    }
}
```

```output
register start
parseAge start
parseAge end
registered age 30
register start
parseAge start
caught: For input string: "thirty"
main continues
```

The first call succeeds normally. In the second, `Integer.parseInt` throws a `NumberFormatException`. From that moment the JVM looks for a handler. `parseAge` has no `try` around the call, so its frame is popped without printing "parseAge end". `register` has no handler either, so its frame is popped too. `main` has a `try` whose `catch` accepts `NumberFormatException`, so control jumps into that block. After the `catch` finishes, execution continues with the statement after the whole `try` statement. The rest of the `try` block ("never printed") is abandoned; Java has no way to resume where the exception was thrown.

This search-and-pop process is called **stack unwinding**.

```mermaid title="Unwinding from parseInt to the handler in main"
sequenceDiagram
    participant M as main (try/catch)
    participant R as register
    participant P as parseAge
    participant I as Integer.parseInt
    M->>R: register("thirty")
    R->>P: parseAge("thirty")
    P->>I: parseInt("thirty")
    I--xP: throws NumberFormatException
    P--xR: no handler, frame popped
    R--xM: no handler, frame popped
    Note over M: catch (NumberFormatException e) runs
```

## The Throwable hierarchy

Anything you can `throw` must be an instance of `java.lang.Throwable` or a subclass. The standard library splits it into two branches:

```mermaid title="The top of the exception hierarchy"
classDiagram
    Throwable <|-- Error
    Throwable <|-- Exception
    Exception <|-- RuntimeException
    Exception <|-- IOException
    RuntimeException <|-- IllegalArgumentException
    RuntimeException <|-- NullPointerException
    IllegalArgumentException <|-- NumberFormatException
    Error <|-- OutOfMemoryError
    Error <|-- StackOverflowError
```

- **`Error`** means the JVM itself is in trouble: it ran out of memory (`OutOfMemoryError`), recursion went too deep (`StackOverflowError`), or a class could not be loaded. Application code normally does not catch these, because there is rarely a sensible recovery.
- **`Exception`** is for conditions an application may reasonably want to handle.
- **`RuntimeException`**, a subclass of `Exception`, is for failures that usually indicate a bug or a violated precondition: a `null` where an object was required, an index out of range, an illegal argument.

Every `Throwable` carries a **message** (`getMessage()`), an optional **cause** (`getCause()`, another `Throwable` that led to this one), a **stack trace** captured when the object is constructed, and a list of **suppressed** exceptions (explained under try-with-resources). Capturing the stack trace walks the current thread's frames, which is why constructing exceptions is noticeably more expensive than constructing ordinary objects.

Because catching is by type, a `catch (IllegalArgumentException e)` also catches `NumberFormatException`, since that is a subclass. This is the basis for everything that follows.

## Checked vs Unchecked {#c1-checked-unchecked}

Java divides exceptions into two groups according to what the **compiler** demands of you.

A **checked exception** is any `Throwable` that is not a `RuntimeException`, not an `Error`, and not a subclass of either. In practice that means subclasses of `Exception` outside the `RuntimeException` branch: `IOException`, `SQLException`, `InterruptedException`, `ClassNotFoundException`. The compiler enforces the **catch-or-declare rule**: if code inside a method can throw a checked exception, the method must either catch it or list it in a `throws` clause in its signature. Code that does neither does not compile.

An **unchecked exception** is a `RuntimeException` or `Error` (or any subclass). The compiler places no requirement on them. You may catch or declare them, but you do not have to.

| Category | Extends | Compiler requires catch or `throws`? | Typical meaning |
|---|---|---|---|
| Checked | `Exception` but not `RuntimeException` | Yes | An external condition the caller should plan for: file missing, network down |
| Unchecked | `RuntimeException` | No | A programming error or broken precondition |
| Error | `Error` | No | The JVM cannot continue normally |

Here is the rule in action. The first method below would not compile if its `throws` clause were removed, because `Files.readString` declares `throws IOException`.

```java title="Main.java"
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    // Declares the checked exception: the caller must deal with it.
    static String load(Path p) throws IOException {
        return Files.readString(p);
    }

    // Unchecked: no throws clause needed, the compiler is silent.
    static int half(int n) {
        if (n % 2 != 0) throw new IllegalArgumentException("odd: " + n);
        return n / 2;
    }

    public static void main(String[] args) {
        try {
            load(Path.of("does-not-exist.txt"));
        } catch (IOException e) {
            System.out.println(e.getClass().getSimpleName());
        }
        System.out.println(half(10));
        try {
            half(7);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

```output
NoSuchFileException
5
odd: 7
```

`NoSuchFileException` is a subclass of `IOException`, so the `catch (IOException e)` handles it.

### Why the split exists

The idea behind checked exceptions is that some failures are **not bugs**. A file can disappear between runs of a perfectly correct program; a remote server can be down. The caller must decide what to do — retry, use a default, tell the user — so the compiler forces the decision to be made somewhere. Unchecked exceptions describe situations that correct code should never reach. If you call `list.get(10)` on a three-element list, the fix is to change the code, not to add a handler at every call site; forcing a `catch` there would only add noise.

A useful test: **can a reasonable caller recover?** If yes and the failure is part of the method's normal contract, a checked exception communicates that. If the failure means the caller broke a rule, use an unchecked exception.

### The debate and modern practice

Checked exceptions are controversial. They make signatures longer, they force handling on callers who often cannot do anything useful, and they **do not work with lambdas**: the functional interfaces in `java.util.function` (such as `Function`) declare no checked exceptions, so a lambda passed to `stream().map(...)` cannot throw `IOException` without wrapping it. Most languages designed after Java (C#, Kotlin, Scala) dropped checked exceptions entirely.

As a result, much modern Java — Spring included — wraps checked exceptions in unchecked ones at the boundary where they arise. Spring's `JdbcTemplate`, for example, converts `SQLException` into its unchecked `DataAccessException` hierarchy. The JDK itself provides `java.io.UncheckedIOException` for this purpose. The balanced position is: use checked exceptions sparingly, for recoverable conditions that callers genuinely must consider, and use unchecked exceptions for everything else.

> [!INTERVIEW] Is `NullPointerException` checked?
> No. It extends `RuntimeException`, so it is unchecked. A common follow-up is "why?": a `null` dereference indicates a bug, and it can occur on almost any line, so requiring handlers for it would make every method signature meaningless.

## try / catch / finally {#c1-try-catch-finally}

The `try` statement is how you handle exceptions. Its parts are:

- the **`try` block**, containing code that might throw;
- zero or more **`catch` clauses**, each naming an exception type it handles;
- an optional **`finally` block**, which runs after the `try` (and any `catch`) no matter how they ended.

At least one `catch` or a `finally` is required.

### How a catch clause is chosen

When an exception escapes the `try` block, the JVM checks the `catch` clauses **in order, top to bottom**, and runs the **first** one whose type matches (the exception is an instance of that type). At most one `catch` runs. If none matches, the exception continues to propagate, after `finally` runs.

Because the first match wins, more specific types must come before more general ones. The compiler enforces this: putting `catch (Exception e)` before `catch (IOException e)` is a compile error ("exception IOException has already been caught"), since the second clause could never run.

**Multi-catch** (Java 7) handles several unrelated types with one block: `catch (IOException | SQLException e)`. The variable `e` is implicitly `final`, and the listed types may not be subclasses of each other (that would be redundant, and the compiler rejects it).

### When finally runs

`finally` is for cleanup that must happen whether the work succeeded or failed: releasing a lock, closing a connection, restoring state. The program below shows the order in the three common situations.

```java title="Main.java"
public class Main {
    static void run(String input) {
        System.out.println("-- " + input);
        try {
            System.out.println("try: start");
            int n = Integer.parseInt(input);
            System.out.println("try: parsed " + n);
            if (n < 0) throw new IllegalStateException("negative");
        } catch (NumberFormatException e) {
            System.out.println("catch: bad number");
        } finally {
            System.out.println("finally");
        }
        System.out.println("after try");
    }

    public static void main(String[] args) {
        run("5");
        run("x");
        try {
            run("-1");
        } catch (IllegalStateException e) {
            System.out.println("main caught: " + e.getMessage());
        }
    }
}
```

```output
-- 5
try: start
try: parsed 5
finally
after try
-- x
try: start
catch: bad number
finally
after try
-- -1
try: start
try: parsed -1
finally
main caught: negative
```

Read the three cases carefully:

1. **No exception**: the `try` block completes, the `catch` is skipped, `finally` runs, execution continues after the statement.
2. **Exception caught**: the `try` block is abandoned at the throw, the matching `catch` runs, then `finally`, then execution continues.
3. **Exception not caught**: `IllegalStateException` matches no `catch`. `finally` still runs, and then the exception keeps propagating, so "after try" is never printed and `main`'s handler catches it.

`finally` also runs when the `try` or `catch` block exits with `return`, `break` or `continue`. The only ways to skip it are for the JVM to stop (`System.exit`, a crash, the process being killed) or for the thread to never leave the `try` block (an infinite loop or deadlock).

### The return-override trap

Because `finally` runs after a `return` has been decided but before the method actually returns, a `return` inside `finally` **replaces** the earlier result. Worse, it also discards an exception that was propagating.

```java title="Main.java"
public class Main {
    @SuppressWarnings("finally")
    static int value() {
        try {
            return 1;
        } finally {
            return 2; // overrides the try's return
        }
    }

    @SuppressWarnings("finally")
    static int swallow() {
        try {
            throw new IllegalStateException("lost");
        } finally {
            return 0; // the exception silently disappears
        }
    }

    static int counter() {
        int x = 10;
        try {
            return x;   // the value 10 is saved here
        } finally {
            x = 99;     // changes the variable, not the saved value
        }
    }

    public static void main(String[] args) {
        System.out.println(value());
        System.out.println(swallow());
        System.out.println(counter());
    }
}
```

```output
2
0
10
```

The third method surprises many people. When `return x` executes, the *value* of `x` (10) is evaluated and stored. Changing the variable in `finally` does not change what is returned. (If `x` were a reference to a mutable object, mutating that object in `finally` *would* be visible to the caller, because the saved value is the reference.) The rule to take away: **never `return` or `throw` from `finally`**. The `@SuppressWarnings("finally")` annotations silence the compiler's lint warning about exactly this.

### Rethrowing and the empty catch

A `catch` block has three honest options: recover (use a default, retry), translate (wrap in a more meaningful exception and throw that), or log and rethrow. An **empty `catch` block** is almost always a bug: the failure vanishes and the program continues in a broken state with no trace. If ignoring an exception is genuinely correct, say why in a comment and name the variable `ignored`.

Catching `Exception` or `Throwable` broadly is acceptable only at the top of a thread or request (for example, a web framework's last-resort handler that logs and returns HTTP 500). Catching `Throwable` deep in application code also catches `Error`s such as `OutOfMemoryError`, after which the JVM may be in no state to continue.

## try-with-resources {#c1-try-with-resources}

Many objects hold resources that live outside the Java heap: open files, sockets, database connections, locks. The garbage collector reclaims memory, but it does not promptly close a file handle, and an operating system limits how many a process may keep open. Such objects must be **closed** explicitly, and closed even when an exception is thrown.

Before Java 7 that required this pattern:

```java title="Old style"
BufferedReader reader = Files.newBufferedReader(path);
try {
    return reader.readLine();
} finally {
    reader.close(); // if this throws, it hides any exception from readLine
}
```

It works, but it is verbose, it gets worse with two or three resources (nested `try` blocks), and it has a subtle flaw explained below.

**try-with-resources** (Java 7) declares resources in parentheses after `try`. Each resource must implement `java.lang.AutoCloseable`, whose single method is `void close() throws Exception`. (`java.io.Closeable` is an older sub-interface whose `close` throws only `IOException`.) Java guarantees that every resource that was successfully opened is closed when the block exits, by any route.

```java title="Main.java"
public class Main {
    static class Res implements AutoCloseable {
        private final String name;
        Res(String name) {
            this.name = name;
            System.out.println("open " + name);
        }
        @Override
        public void close() {
            System.out.println("close " + name);
        }
    }

    public static void main(String[] args) {
        try (Res a = new Res("A"); Res b = new Res("B")) {
            System.out.println("body");
            throw new IllegalStateException("boom");
        } catch (IllegalStateException e) {
            System.out.println("catch " + e.getMessage());
        } finally {
            System.out.println("finally");
        }
    }
}
```

```output
open A
open B
body
close B
close A
catch boom
finally
```

Three rules are visible here:

1. Resources are closed in **reverse order of declaration**: `B` before `A`. This matters when one resource depends on another (a statement must close before the connection it came from).
2. Resources are closed **before** any `catch` or `finally` of the same statement runs. By the time your `catch` executes, the resources are already closed.
3. If opening a later resource fails, the earlier ones that did open are still closed.

Since Java 9 you can also list an existing variable that is `final` or effectively final: `try (reader) { ... }`.

### Suppressed exceptions

What happens if the body throws, and then `close()` also throws? In the old `finally` pattern, the exception from `close()` replaces the original one, so the real cause of the failure is lost. try-with-resources keeps the **primary** exception (from the body) and attaches the one from `close()` to it as a **suppressed exception**, retrievable with `getSuppressed()`.

```java title="Main.java"
public class Main {
    static class Flaky implements AutoCloseable {
        @Override
        public void close() {
            throw new IllegalStateException("close failed");
        }
    }

    public static void main(String[] args) {
        try (Flaky f = new Flaky()) {
            throw new RuntimeException("work failed");
        } catch (RuntimeException e) {
            System.out.println("primary: " + e.getMessage());
            for (Throwable s : e.getSuppressed()) {
                System.out.println("suppressed: " + s.getMessage());
            }
        }
    }
}
```

```output
primary: work failed
suppressed: close failed
```

If only `close()` throws (the body succeeded), that exception is thrown normally. A printed stack trace shows suppressed exceptions under a `Suppressed:` heading, so the information is not lost in logs either.

> [!TIP]
> Use try-with-resources for anything with a `close()` method: streams, readers, JDBC `Connection`/`PreparedStatement`/`ResultSet`, `Scanner` on a file, `ExecutorService` (which implements `AutoCloseable` since Java 19). If you find yourself writing `close()` in a `finally`, switch.

## throw vs throws {#c1-throw-throws}

These two keywords look alike but do completely different jobs.

**`throw`** is a **statement** that raises an exception right now. It takes one expression whose type is a `Throwable`: `throw new IllegalArgumentException("amount must be positive");`. Execution of the current block stops immediately and unwinding begins. Code after a `throw` in the same block is unreachable, and the compiler reports it as an error.

**`throws`** is part of a **method or constructor declaration**. It lists the checked exceptions the method may let escape: `void save(Order o) throws IOException, SQLException`. It does nothing at runtime. It is a promise to the compiler and to callers, and it is how the catch-or-declare rule is satisfied.

| | `throw` | `throws` |
|---|---|---|
| What it is | A statement | A clause in a method signature |
| Where it appears | Inside a method body | After the parameter list |
| Followed by | One exception object | One or more exception types |
| Effect | Raises an exception now | Declares what may propagate; no runtime effect |
| Needed for | Any exception you raise | Checked exceptions that escape the method |

```java title="Main.java"
import java.io.IOException;

public class Main {
    // throws: this method may let a checked IOException escape
    static void connect(String host) throws IOException {
        if (host.isBlank()) {
            // throw: unchecked, no declaration required
            throw new IllegalArgumentException("host is blank");
        }
        // throw: checked, allowed because of the throws clause
        throw new IOException("cannot reach " + host);
    }

    public static void main(String[] args) {
        for (String h : new String[] {"", "db.local"}) {
            try {
                connect(h);
            } catch (IOException | IllegalArgumentException e) {
                System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
    }
}
```

```output
IllegalArgumentException: host is blank
IOException: cannot reach db.local
```

### Overriding and throws

A method that overrides another may declare **fewer or narrower** checked exceptions than the method it overrides, never broader or additional ones. If `Reader.read()` declares `throws IOException`, an override may declare `throws FileNotFoundException` (a subclass) or nothing at all, but not `throws Exception`. The reason is substitutability: code written against the parent type has only prepared for the parent's exceptions. Unchecked exceptions are unaffected by this rule.

### Wrapping: translating exceptions across layers

A common use of `throw` inside a `catch` is **exception translation**: catching a low-level exception and throwing one that makes sense at the current layer. Always pass the original as the **cause**:

```java title="Fragment inside a repository class"
try {
    return jdbc.query(sql);
} catch (SQLException e) {
    throw new OrderLookupException("could not load order " + id, e); // keep the cause
}
```

Passing `e` to the constructor means the stack trace prints `Caused by: java.sql.SQLException ...` with the original trace below it. Writing `throw new OrderLookupException(e.getMessage())` instead throws away the original type and stack trace, which is often the most useful part.

### Sneaky details worth knowing

Java 7 added **precise rethrow**: if a `catch (Exception e)` block only rethrows `e` and does not assign to it, the compiler knows `e` can only be one of the checked exceptions the `try` block actually throws, so the method needs to declare only those, not `Exception`. You will also meet `throw null;` in puzzles: it compiles, and throws a `NullPointerException` at runtime, because there is no exception object to throw.

## Custom Exceptions {#c1-custom-exceptions}

The standard library's exceptions describe *technical* failures. Applications have *domain* failures — an account has insufficient funds, an order is already shipped, a coupon has expired — and a **custom exception** gives each one a name. A custom exception is an ordinary class that extends `Exception` (making it checked) or `RuntimeException` (making it unchecked).

Custom exceptions are worth creating when callers need to **react differently** to this failure than to others, or when you want to **carry structured data** about the failure. They are not worth creating just to rename an existing exception: `IllegalArgumentException`, `IllegalStateException`, `UnsupportedOperationException` and `NoSuchElementException` already cover most precondition failures, and other developers recognise them instantly.

### Writing a good one

```java title="Main.java"
public class Main {
    static class InsufficientFundsException extends RuntimeException {
        private final String accountId;
        private final long requestedCents;
        private final long balanceCents;

        InsufficientFundsException(String accountId, long requestedCents, long balanceCents) {
            super("Account " + accountId + " cannot withdraw " + requestedCents
                    + " cents (balance " + balanceCents + ")");
            this.accountId = accountId;
            this.requestedCents = requestedCents;
            this.balanceCents = balanceCents;
        }

        long shortfallCents() {
            return requestedCents - balanceCents;
        }
    }

    static class PaymentFailedException extends Exception {
        PaymentFailedException(String message, Throwable cause) {
            super(message, cause); // preserve the underlying failure
        }
    }

    static long balance = 5_000;

    static void withdraw(String id, long cents) {
        if (cents > balance) throw new InsufficientFundsException(id, cents, balance);
        balance -= cents;
    }

    static void pay(String id, long cents) throws PaymentFailedException {
        try {
            withdraw(id, cents);
        } catch (InsufficientFundsException e) {
            throw new PaymentFailedException("payment declined", e);
        }
    }

    public static void main(String[] args) {
        try {
            pay("ACC-7", 8_000);
        } catch (PaymentFailedException e) {
            System.out.println(e.getMessage());
            InsufficientFundsException cause = (InsufficientFundsException) e.getCause();
            System.out.println("cause: " + cause.getMessage());
            System.out.println("short by " + cause.shortfallCents());
        }
    }
}
```

```output
payment declined
cause: Account ACC-7 cannot withdraw 8000 cents (balance 5000)
short by 3000
```

This example shows the habits that make custom exceptions useful:

- **A descriptive message built from the data.** The message is what appears in logs; include the identifiers someone debugging would need, but never secrets such as passwords or full card numbers.
- **Fields for structured context.** A handler can read `shortfallCents()` and show the user a precise message, instead of parsing text.
- **A constructor that accepts a cause** and passes it to `super(message, cause)`. Without this, wrapping loses the original stack trace.
- **Final fields.** An exception describes something that already happened; it should not change afterwards.

The nested `static class` form here keeps the example in one file. In a real project each exception normally lives in its own file.

### Checked or unchecked?

Apply the same test as before. If the caller can and should handle the condition as part of normal operation, and you want the compiler to remind them, extend `Exception`. If the condition usually means a rule was broken, or if callers in between have nothing useful to do with it, extend `RuntimeException`. Most domain exceptions in Spring applications are unchecked, and a single `@RestControllerAdvice` class maps them to HTTP status codes (for example `InsufficientFundsException` to 422 Unprocessable Content).

### Hierarchies and serialization

For a library or a large service, a small hierarchy helps: a base `PaymentException` with subclasses `CardDeclinedException` and `FraudSuspectedException` lets callers catch the whole family or one member. Keep it shallow; three levels is plenty.

`Throwable` implements `Serializable`, so the compiler's `-Xlint:serial` option warns when a custom exception lacks a `serialVersionUID` field. This matters only if exceptions are serialized (for example across Java RMI). See [[c1-serialversionuid]].

## How it works internally

When the compiler translates a method containing `try`/`catch`, it does not produce jump instructions for the error path. Instead each method's class-file entry has an **exception table**: rows of (start, end, handler, type) meaning "if an exception of this type is thrown between bytecode offsets start and end, jump to handler". When an exception is thrown, the JVM searches the current method's table for a matching row. If none matches, it pops the frame and repeats the search in the caller. That is stack unwinding at the bytecode level, and it is why a `try` block costs essentially nothing when no exception is thrown.

`finally` has no dedicated bytecode. Modern `javac` **copies** the `finally` code onto every exit path: the end of the `try`, the end of each `catch`, and a catch-all handler that runs the code then rethrows. try-with-resources is likewise compiled into ordinary `try`/`catch`/`finally` code that calls `close()` and `addSuppressed()`.

The expensive part of an exception is constructing it: `Throwable`'s constructor calls `fillInStackTrace()`, which records every frame on the current thread's stack. In a deep call stack, as in a Spring request, that can be dozens of frames. This is why using exceptions for ordinary control flow (for example, to exit a loop) is slow. Frameworks that throw exceptions in hot paths sometimes use the protected constructor `Throwable(String, Throwable, boolean enableSuppression, boolean writableStackTrace)` with `writableStackTrace = false` to skip it, at the cost of losing the trace.

The HotSpot JVM has one more optimisation to be aware of: if the same built-in exception (such as a `NullPointerException`) is thrown very often from the same compiled code, it may start throwing a preallocated instance with **no stack trace**. If logs show an NPE without a trace, run with `-XX:-OmitStackTraceInFastThrow` to get it back.

## In real systems

- **Validation at the edges.** Public methods check their arguments and throw `IllegalArgumentException` or `NullPointerException` (`Objects.requireNonNull(x, "x")`) immediately, so a bad value fails at the line that received it rather than three layers later. This style is called **fail fast**.
- **Translation at layer boundaries.** A repository catches `SQLException` and throws a domain or data-access exception; a service catches that and decides on retries; a controller advice turns the remaining exceptions into HTTP responses. Each layer speaks its own vocabulary.
- **Log once.** The common anti-pattern is catching, logging and rethrowing at every layer, producing the same stack trace five times. Log where the exception is finally handled.
- **Transactions.** In Spring, `@Transactional` rolls back by default on unchecked exceptions and `Error`s, but **not** on checked exceptions unless configured with `rollbackFor`. This surprises many teams and is one more reason domain exceptions are usually unchecked.
- **Expected outcomes are not exceptions.** "User not found" in a lookup is often a normal result; returning `Optional<User>` ([[c1-optional]]) expresses that better than throwing. A sealed interface of result types ([[c1-sealed]]) is another option for multi-outcome operations.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses | Good for |
|---|---|---|---|
| Unchecked exception | No signature noise, works with lambdas | Easy to forget a failure mode exists | Bugs, preconditions, most domain errors |
| Checked exception | Compiler forces a decision | Verbose; breaks lambdas; tends to get wrapped anyway | Recoverable I/O-like conditions in a stable API |
| `Optional<T>` | Absence is visible in the type, cheap | Carries no reason for the absence | "Maybe there is a value" lookups |
| Result / sealed outcome type | Every outcome explicit and typed | More types to write; Java has no built-in `Result` | Operations with several expected outcomes |
| Error code | Cheapest possible | Easily ignored | Tight inner loops, native interop |

## Common mistakes

> [!MISTAKE] Swallowing exceptions
> `catch (Exception e) {}` hides every failure, including bugs you have not written yet. At minimum log it with the exception object (`log.error("msg", e)`), and prefer to let it propagate.

- **Losing the cause.** `throw new ServiceException(e.getMessage())` drops the original stack trace. Use `new ServiceException("context", e)`.
- **Catching too broadly too early.** `catch (Exception e)` around a block that only throws `IOException` also catches the `NullPointerException` from your own bug and treats it like a network failure. Catch the narrowest type you can handle.
- **Returning from `finally`.** It overrides the real result and silently discards exceptions.
- **Closing resources manually.** Forgetting `close()` on one path leaks file handles or database connections until the pool is exhausted. Use try-with-resources.
- **Using exceptions for control flow.** Throwing to break out of a loop or to signal "not found" in a hot path is slow and obscures intent.
- **`e.printStackTrace()` in production.** It writes to standard error, bypassing the logging system's levels, formatting and routing. Use a logger.

## Interview perspective

**"What is the difference between checked and unchecked exceptions?"** Name the hierarchy (checked = `Exception` outside `RuntimeException`), the compiler rule (catch or declare), and the intent (recoverable external condition versus bug). Strong answers also mention the downsides of checked exceptions — lambdas, signature churn — and that frameworks like Spring prefer unchecked ones.

**"Does finally always run?"** Yes for normal completion, exceptions, `return`, `break` and `continue`. Not if the JVM halts (`System.exit`, crash, kill) or the thread never leaves the `try`. Follow-up: what does `try { return 1; } finally { return 2; }` return? `2`, and explain why that is bad practice.

**"What are suppressed exceptions?"** Explain the try-with-resources case where both the body and `close()` throw, and that the body's exception wins while the other is attached via `addSuppressed`.

**"Can an overriding method throw a broader exception?"** Not a broader checked one; it may throw fewer or narrower checked exceptions, and any unchecked ones.

**"How would you design exceptions for a service?"** A small unchecked hierarchy of domain exceptions with context fields and cause constructors, translation at the persistence boundary, one global handler mapping them to responses, and logging once.

## Practice

1. Write a method `int safeDivide(int a, int b)` that throws `IllegalArgumentException` with a helpful message when `b` is zero. Call it in a loop over several inputs, catching and printing failures without stopping the loop.
2. Predict the output, then run it: a method whose `try` prints "A" and returns `"try"`, whose `catch` is never entered, and whose `finally` prints "B". Then add `return "finally";` to the `finally` block and predict again.
3. Write a `Timer` class implementing `AutoCloseable` that prints the elapsed milliseconds in `close()`. Use it in a try-with-resources block around some work, and confirm it prints even when the work throws.
4. Create a checked `ConfigException` with a constructor that takes a cause. Write a method that reads a properties file and wraps any `IOException` in it. In `main`, print the message and the cause's class name.
5. Make `close()` of a resource throw, and the body throw as well. Print the primary exception and every suppressed exception.

```quiz
Q: A method has `try { throw new IOException(); } catch (Exception e) { ... } catch (IOException e) { ... }`. What happens?
- [ ] The second catch runs because it is more specific
- [ ] Both catch blocks run in order
- [x] It does not compile, because the second catch can never be reached
- [ ] The first catch runs and the second is silently ignored
> Catch clauses are tried top to bottom and the first match wins. Since `IOException` is a
> subclass of `Exception`, the first clause always matches, so the compiler rejects the
> unreachable second clause. Put the more specific type first.
```

```quiz
Q: In try-with-resources, the body throws exception A and the resource's `close()` throws exception B. What reaches the caller?
- [ ] B, because it was thrown last
- [x] A, with B attached as a suppressed exception
- [ ] Both, as two separate exceptions
- [ ] Neither; try-with-resources discards exceptions from close()
> The body's exception is the primary one because it describes the real failure. The
> exception from `close()` is recorded with `addSuppressed` and is available through
> `getSuppressed()`. The old `finally { close(); }` pattern is the one where B replaces A.
```

```quiz
Q: Which of these must be either caught or declared with `throws`?
- [ ] `IllegalArgumentException`
- [ ] `StackOverflowError`
- [x] `InterruptedException`
- [ ] `NullPointerException`
> `InterruptedException` extends `Exception` directly, so it is checked. The two exceptions
> extend `RuntimeException` and `StackOverflowError` extends `Error`; all three are unchecked,
> and the compiler requires nothing for them.
```

## Quick revision {#quick-revision}

- `Throwable` → `Error` (JVM trouble, don't catch) and `Exception`; `RuntimeException` extends `Exception`.
- Checked = `Exception` outside `RuntimeException`: must be caught or declared (`throws`). Unchecked = `RuntimeException`/`Error`: no requirement.
- Throwing unwinds the stack frame by frame until a `catch` whose type matches; uncaught → thread ends with a stack trace.
- `catch` clauses: first match wins, specific before general (compiler enforces); multi-catch `A | B`, variable implicitly final.
- `finally` runs on normal exit, exception, `return`/`break`/`continue`; not on `System.exit` or JVM halt. Never `return`/`throw` from `finally`.
- try-with-resources: `AutoCloseable` resources closed in reverse order, before `catch`/`finally`; exceptions from `close()` become suppressed on the primary exception.
- `throw` raises an object now; `throws` declares checked exceptions in a signature. Overrides may not broaden checked exceptions.
- Wrap with a cause: `new XException("context", e)`. Custom exceptions: descriptive message, final context fields, cause constructor; usually unchecked.
- Cost is in construction (`fillInStackTrace`), not in `try` blocks; don't use exceptions for control flow.
- Spring `@Transactional` rolls back on unchecked exceptions by default, not checked ones.

## Key takeaways {#key-takeaways}

- An exception replaces a method's return value when it cannot keep its promise, and travels up the call stack until a handler of a matching type catches it.
- The checked/unchecked split is about what the compiler demands: checked exceptions must be caught or declared; use them only for recoverable conditions callers must consider.
- `finally` and, better, try-with-resources guarantee cleanup; try-with-resources also preserves the original exception when closing fails.
- `throw` acts at runtime; `throws` is a compile-time declaration.
- Good exceptions preserve their cause, carry context, and are logged once where they are handled.
- Next, see how the compiler checks types more strictly with [[c1-generics]], which also explains why generic exception classes are not allowed.
