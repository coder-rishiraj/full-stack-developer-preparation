---
summary: A switch expression turns Java's switch into something that produces a value, with arrow labels that never fall through and a compiler that checks every case is covered. You will learn how it differs from the classic switch statement, how yield works, and why exhaustiveness makes code safer when new cases are added.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the difference between a switch statement and a switch expression
  - Write switch expressions with arrow labels, multiple constants per case and yield blocks
  - Predict when the compiler demands a default branch and when it does not
  - Debug fall-through bugs and NullPointerExceptions in older switch code
  - Choose between a switch expression, an if-else chain and a lookup map
---

## Introduction

Much everyday code is "pick one value based on another": map an HTTP status code to a category, a day of the week to a working-hours rule, an order state to a label. Java's original `switch` was designed in the 1990s after C's, and it is a **statement**: it runs code, but it does not produce a value. To compute a value with it you declare a variable first, assign it in every branch, remember a `break` after each assignment, and hope you did not forget a case.

Java 14 (JEP 361) made the **switch expression** a standard feature. It can appear anywhere a value is expected — on the right of `=`, in a `return`, as a method argument — and it brings two safety properties with it. Arrow labels (`case X ->`) never fall through into the next case, and the compiler rejects a switch expression that does not cover every possible input. Java 21 then extended the same construct with type patterns and `case null`, which [[c1-pattern-matching]] covers in depth.

You will meet switch expressions in modern Spring services, in parsers and state machines, and in any codebase that uses enums or [[c1-sealed|sealed types]] to model a fixed set of alternatives.

## Before you start

- **The classic switch statement** — `case`, `break`, `default`. See [[c1-switch]].
- **Enums** — a type with a fixed set of named constants. See [[c1-enums]].
- **Expressions versus statements** — an expression evaluates to a value (`a + b`); a statement performs an action (`if`, `for`). See [[c1-control-flow]].

## The intuition

Think of a switch statement as a corridor of doors: you enter at the matching door and keep walking through every door after it unless a `break` stops you. A switch expression is a lookup counter instead: you hand over a value, and exactly one answer comes back. There is no corridor to keep walking down, and the counter refuses to open at all if some possible question has no answer.

That second property is what turns the switch from a convenience into a correctness tool. When someone later adds a new enum constant, every switch expression over that enum without a `default` stops compiling until it says what to do with the new constant.

## The problem with the classic switch

Here is the old way of computing a value, and the bug that comes with it.

```java title="Fallthrough.java"
public class Fallthrough {
    public static void main(String[] args) {
        int level = 2;
        String access = "";
        switch (level) {
            case 1: access += "read ";
            case 2: access += "write ";
            case 3: access += "admin ";
        }
        System.out.println("statement: " + access);

        String arrow = switch (level) {
            case 1 -> "read";
            case 2 -> "write";
            case 3 -> "admin";
            default -> "none";
        };
        System.out.println("expression: " + arrow);
    }
}
```

```output
statement: write admin 
expression: write
```

The statement version jumps to `case 2` and then **falls through** into `case 3`, because nothing stops it. A user at level 2 silently receives admin rights. The colon-style switch behaves this way on purpose — fall-through lets several labels share code — but in most code it is an accident waiting for a missing `break`.

The expression version cannot have this bug. With `->`, the right-hand side is the whole branch. After it runs, control leaves the switch.

## Switch expression syntax

A switch expression has the form `switch (selector) { case ... -> result; ... }` and is followed by whatever surrounds it — usually a `;` because it sits inside an assignment or `return`.

```java title="SwitchDemo.java"
public class SwitchDemo {
    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }

    static int letters(Day d) {
        return switch (d) {
            case MON, FRI, SUN -> 6;
            case TUE -> 7;
            case THU, SAT -> 8;
            case WED -> 9;
        };
    }

    static String kind(int code) {
        return switch (code) {
            case 200, 201, 204 -> "success";
            case 301, 302 -> "redirect";
            case 404 -> {
                String msg = "not found";
                yield msg.toUpperCase();
            }
            default -> "other (" + code + ")";
        };
    }

    static int oldStyle(String s) {
        int result = switch (s) {
            case "one":
            case "uno":
                yield 1;
            case "two":
                yield 2;
            default:
                yield -1;
        };
        return result;
    }

    public static void main(String[] args) {
        for (Day d : Day.values()) System.out.print(d + "=" + letters(d) + " ");
        System.out.println();
        System.out.println(kind(201) + ", " + kind(404) + ", " + kind(500));
        System.out.println(oldStyle("uno") + " " + oldStyle("two") + " " + oldStyle("x"));
    }
}
```

```output
MON=6 TUE=7 WED=9 THU=8 FRI=6 SAT=8 SUN=6 
success, NOT FOUND, other (500)
1 2 -1
```

Walk through the pieces:

- **Multiple constants per label.** `case MON, FRI, SUN -> 6` replaces three stacked labels. This works in both arrow and colon form since Java 14.
- **A single expression on the right.** `case TUE -> 7` yields `7` directly.
- **A block on the right.** When a branch needs several statements, wrap them in braces and finish with `yield value;`. `yield` is the switch-expression equivalent of `return`: it ends the branch and supplies the value. A `return` inside a switch expression is a compile error, because it would try to leave the whole method halfway through evaluating an expression.
- **Colon form still works.** `oldStyle` shows that a switch expression can use `case ...:` labels too. Then fall-through *is* possible again, and each path must end in `yield`. Arrow form is clearer for nearly all new code; you mostly see colon-form switch expressions when old statements are converted mechanically.

You cannot mix `->` and `:` labels in the same switch. The selector can be any of the types the classic switch accepts — `int` and the smaller integer types and their wrappers, `char`, `String`, an enum — and since Java 21 any reference type, when the cases use patterns.

The arrow form is also available for switch *statements*: `switch (x) { case 1 -> doA(); case 2 -> doB(); }`. You get the no-fall-through behaviour without producing a value. Whether a switch is a statement or an expression depends on where it appears, not on which arrow you use.

## Exhaustiveness: every input needs an answer

An expression must always produce a value, so a switch expression must be **exhaustive**: for every possible selector value, some case must match. How the compiler checks this depends on the selector type.

| Selector type | Exhaustive when |
|---|---|
| `int`, `String`, `char`, ... | There is a `default` (the compiler cannot enumerate all strings) |
| enum | Every constant has a case, or there is a `default` |
| sealed interface or class (Java 21) | Every permitted subtype is covered by a pattern, or there is a `default` |

Leave out an enum constant and compilation fails:

```java title="Miss.java"
public class Miss {
    enum Light { RED, AMBER, GREEN }
    static int seconds(Light l) {
        return switch (l) {
            case RED -> 30;
            case GREEN -> 25;
        };
    }
}
```

```output
Miss.java:4: error: the switch expression does not cover all possible input values
        return switch (l) {
               ^
1 error
```

This is the main reason to **avoid adding a `default` to an enum switch expression** that already lists every constant. With the default, adding a new constant `FLASHING` compiles silently and falls into whatever the default does. Without it, the compiler points to every switch you need to update.

The classic switch *statement* over an enum is not checked this way (unless it uses patterns or `case null`): missing constants simply do nothing. That asymmetry surprises people who convert code in only one direction.

## How it works internally

At the bytecode level a switch expression compiles much like a switch statement, followed by code that leaves the result on the operand stack. For `int` selectors javac emits a `tableswitch` (a jump table, used when the case values are dense) or a `lookupswitch` (sorted key–target pairs searched by the JVM). For `String`, javac first switches on `hashCode()` and then confirms with `equals`, so the cost is one hash plus usually one comparison. For enums it switches on the constant's position, through a small mapping table so that reordering constants in a separately compiled enum does not break the switch. Pattern switches in Java 21 compile to an `invokedynamic` call (`SwitchBootstraps.typeSwitch`) that finds the first matching case. You can inspect any of this with [[c2-javap]].

Exhaustiveness has one runtime consequence. If an enum switch with no `default` was compiled when the enum had three constants, and a fourth is added to the enum and compiled separately, the old switch has no branch for the new constant. Rather than silently produce nothing, the compiler inserts a hidden default that throws: `IncompatibleClassChangeError` when the switch was compiled with `--release` 20 or earlier, and `MatchException` when it was compiled for Java 21 or later (checked with JDK 26 using `--release 17` and `--release 21`). Recompiling the switch turns that runtime failure back into a compile error.

## Null handling

A classic switch, and a switch expression without `case null`, throws `NullPointerException` when the selector is `null`. Java 21 allows `case null` (JEP 441), which makes null an ordinary case:

```java title="NullSwitch.java"
public class NullSwitch {
    public static void main(String[] args) {
        String s = null;
        try {
            switch (s) {
                case "a" -> System.out.println("a");
                default -> System.out.println("d");
            }
        } catch (NullPointerException e) {
            System.out.println("NPE without case null");
        }
        String r = switch (s) {
            case null -> "was null";
            case "a" -> "a";
            default -> "other";
        };
        System.out.println(r);
    }
}
```

```output
NPE without case null
was null
```

Note that `default` alone does **not** match null. You can combine them as `case null, default -> ...` when null should be treated like any unmatched value.

## In real systems

Switch expressions show up wherever a value is chosen from a closed set:

- **Mapping layers**: domain enum to HTTP status, database code to enum, error type to user message. These are short, pure functions that read well as a single `return switch`.
- **State machines**: `nextState = switch (state) { case PENDING -> ...; case PAID -> ...; }` where each new state forces every transition table to be revisited.
- **Command and event handling** with sealed types, where the switch replaces a visitor pattern (see [[c1-pattern-matching]]).
- **Configuration parsing**: `switch (key)` over strings with a `default -> throw new IllegalArgumentException(...)`, which is allowed because a `throw` counts as completing the branch.

## Trade-offs and alternatives

A switch expression is the clearest tool when the set of cases is fixed and known at compile time and each branch is short. When branches grow beyond a few lines, extract a method per case and keep the switch as a dispatcher.

An **if-else chain** is better when the conditions are ranges or unrelated booleans (`if (age < 13) ... else if (age < 20) ...`). Java 21 pattern guards (`case Integer i when i < 13`) can express ranges, but a plain `if` is often easier to read.

A **`Map` lookup** (`Map.of("DE", 19, "IN", 18)`) is better when the mapping is data — it changes without code changes, comes from configuration, or has hundreds of entries. You lose exhaustiveness checking.

**Polymorphism** — a method on each enum constant or subtype — is better when the behaviour belongs to the type and you add new types more often than new operations. A switch is better when you add new operations more often than new types.

## Common mistakes

**Adding `default` to an enum switch "just in case".** It disables the exhaustiveness check you most want. Leave it out when every constant is listed.

**Using `return` inside a switch expression block.** Use `yield`. `return` is only legal inside a switch *statement*.

**Forgetting the semicolon.** `int x = switch (v) { ... };` — the switch is the right-hand side of an assignment, and the statement still needs its `;`.

**Expecting `default` to catch null.** It does not. Add `case null` (Java 21) or check before the switch.

**Mixing arrow and colon labels.** The compiler rejects it; pick one form per switch.

**Assuming arrow syntax makes a switch exhaustive.** Only switch *expressions* (and pattern switches) are checked. An arrow-form switch statement over an enum may silently skip constants.

## Interview perspective

**"What is the difference between a switch statement and a switch expression?"** A strong answer names three things: the expression yields a value; arrow labels do not fall through; and expressions must be exhaustive, checked by the compiler. Mention that they became standard in Java 14.

**"What does `yield` do and why not `return`?"** `yield` supplies the value of the current switch expression branch. `return` would exit the enclosing method in the middle of evaluating an expression, so it is forbidden there.

**"Why might leaving out `default` be better?"** Because for enums and sealed types the compiler then verifies coverage, and adding a constant turns every incomplete switch into a compile error instead of a silent runtime path.

A follow-up is often "what happens if the enum changes and the switch is not recompiled?" — a runtime error (`MatchException` for code compiled for Java 21+, `IncompatibleClassChangeError` for older targets), never a silent fall-through.

## Practice

1. Convert a switch statement that assigns `String label` for six order states into a switch expression. Remove the `default` and add a seventh state to see the compile error.
2. Write `static int daysIn(int month, boolean leap)` with a switch expression that groups months with multiple labels per case and uses a `yield` block for February.
3. Write a switch over `String command` that returns an action and throws `IllegalArgumentException` from the default branch. Confirm that the throwing branch needs no `yield`.

```quiz
Q: An enum `Status` has constants `OPEN` and `CLOSED`. A switch expression over it has cases for both and no `default`. A developer adds `ARCHIVED` and recompiles everything. What happens?
- [ ] The switch returns null for `ARCHIVED`
- [ ] The switch falls through to the last case
- [x] Compilation fails because the switch expression is no longer exhaustive
- [ ] It compiles, and a `MatchException` is thrown for `ARCHIVED`
> A switch expression must cover every input. Without a `default`, the compiler checks enum coverage and reports "does not cover all possible input values". A runtime exception is only possible when the switch was compiled against the old enum and not recompiled.
```

```quiz
Q: Which line correctly ends a multi-statement branch in a switch expression?
- [ ] `return total;`
- [ ] `break total;`
- [x] `yield total;`
- [ ] `total;`
> `yield` supplies the branch's value. `return` would leave the enclosing method and is a compile error inside a switch expression; `break` with a value was a preview syntax in Java 12 that was replaced by `yield`.
```

## Quick revision {#quick-revision}

- Switch expression: produces a value; standard since Java 14 (JEP 361).
- `case A, B -> value;` — no fall-through; one branch runs.
- Block branch: `case X -> { ...; yield v; }`. `return` is illegal inside.
- Colon form in an expression is legal but falls through; each path ends in `yield`.
- Must be exhaustive: `default`, all enum constants, or all permitted subtypes of a sealed type.
- No `default` on a complete enum switch → adding a constant becomes a compile error (good).
- Stale compiled switch meets a new constant → `MatchException` (compiled for 21+) or `IncompatibleClassChangeError` (older).
- Null selector → NPE unless `case null` (Java 21). `default` does not match null.
- Arrow form also works for statements; statements are not exhaustiveness-checked (unless patterns are used).

## Key takeaways {#key-takeaways}

- A switch expression is a value-producing `switch`; arrow labels remove the fall-through bug.
- `yield` returns a value from a block branch; `return` is not allowed there.
- Exhaustiveness checking is the real win: omit `default` for enums and sealed types so new cases break the build, not production.
- `case null` (Java 21) is the only way to match null inside a switch.
- Use maps for data-driven mappings and polymorphism when behaviour belongs to the type; use switch expressions for closed sets of short alternatives.
