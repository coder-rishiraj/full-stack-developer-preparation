---
summary: Pattern matching lets Java test an object's shape and pull out its parts in one step, with instanceof patterns, type patterns in switch, record patterns and guards. You will learn each form, the scoping and dominance rules the compiler enforces, and how patterns with sealed types replace casts and visitors.
difficulty: intermediate
minutes: 45
objectives:
  - Use instanceof type patterns and explain where the pattern variable is in scope
  - Write pattern-matching switches with guards, case null and correct case order
  - Deconstruct records, including nested records, with record patterns
  - Combine sealed types and record patterns to write exhaustive, cast-free logic
  - Debug dominance and exhaustiveness errors reported by javac
---

## Introduction

A lot of Java code asks "what kind of object is this?" and then immediately uses it as that kind:

```java title="OldStyle.java"
public class OldStyle {
    public static void main(String[] args) {
        Object o = "hello";
        if (o instanceof String) {
            String s = (String) o;
            System.out.println(s.length());
        }
    }
}
```

```output
5
```

The type is named three times — in the test, the declaration and the cast — and nothing stops you from testing one type and casting to another. Code that handles several kinds of object becomes a ladder of `instanceof` checks and casts.

**Pattern matching** fuses the test and the extraction. A **pattern** describes a shape, such as "a `String`, call it `s`" or "a `Point` whose `x` and `y` you want as `x` and `y`". If the value has that shape, the pattern matches and binds the named variables. Java added patterns in stages:

| Feature | Standard in | JEP |
|---|---|---|
| Type patterns in `instanceof` | Java 16 | 394 |
| Patterns in `switch`, guards (`when`), `case null` | Java 21 | 441 |
| Record patterns (deconstruction) | Java 21 | 440 |
| Unnamed patterns and variables (`_`) | Java 22 | 456 |

This lesson targets Java 21 and notes the Java 22 addition separately. Pattern matching is the feature that makes [[c1-records|records]] and [[c1-sealed|sealed types]] fit together: records give data a shape, sealed types close the set of shapes, and patterns take shapes apart with compiler-checked completeness.

## Before you start

- **Switch expressions** — arrow labels, `yield`, exhaustiveness. See [[c1-switch-expressions]].
- **Records** — components and accessor methods. See [[c1-records]].
- **Sealed classes** — closed hierarchies. See [[c1-sealed]].
- **Casting** — what a downcast does and when it throws `ClassCastException`. See [[c1-type-casting]].

## The intuition

Think of sorting parcels. The old approach is: check the label says "fragile", then open the box, then take the item out, as three separate steps that could disagree. A pattern is a mould: you press the parcel against it, and if it fits, the item drops out into your hand already labelled. If it does not fit, nothing happens and you try the next mould.

Record patterns go further: the mould has inner moulds, so in one press you can check "a `Mul` whose left side is the number 1" and get the right side out.

## Type patterns with instanceof

```java title="InstanceofPattern.java"
public class InstanceofPattern {
    public static void main(String[] args) {
        Object o = "hello";
        if (o instanceof String s && s.length() > 3) {
            System.out.println("long string: " + s.toUpperCase());
        }
        if (!(o instanceof String str)) {
            return;
        }
        System.out.println("str in scope: " + str);
    }
}
```

```output
long string: HELLO
str in scope: hello
```

`o instanceof String s` tests the type and, if it matches, declares `s` as a `String` holding the same reference. No cast is written; the compiler inserts it.

The pattern variable's scope follows **flow scoping**: it is in scope exactly where the compiler can prove the match succeeded.

- In `o instanceof String s && s.length() > 3`, the right side of `&&` runs only if the left side was true, so `s` is usable there. With `||`, it would not be, because the right side runs when the match *failed*.
- In the second `if`, the body returns when the match fails. After the `if`, the match must have succeeded, so `str` is in scope for the rest of the method. This "early return" style removes a level of nesting.

`instanceof` never matches `null`, so a pattern variable is never null. Also note that a pattern must be able to fail: `"abc" instanceof String s`, where the static type is already `String`, was an error in Java 16–20 and is allowed from Java 21.

## Patterns in switch

A `switch` in Java 21 can take a selector of any reference type and use patterns as case labels. Each case is tried **top to bottom**, and the first match wins.

```java title="Describe.java"
import java.util.List;

public class Describe {
    static String describe(Object o) {
        return switch (o) {
            case null -> "null";
            case Integer i when i < 0 -> "negative int " + i;
            case Integer i -> "int " + i;
            case String s when s.isBlank() -> "blank string";
            case String s -> "string of length " + s.length();
            case int[] arr -> "int array of " + arr.length;
            case List<?> list -> "list of " + list.size();
            default -> "something else: " + o.getClass().getSimpleName();
        };
    }

    public static void main(String[] args) {
        Object[] samples = { -5, 42, "  ", "java", new int[3], List.of(1, 2), 3.5, null };
        for (Object x : samples) System.out.println(describe(x));
    }
}
```

```output
negative int -5
int 42
blank string
string of length 4
int array of 3
list of 2
something else: Double
null
```

New pieces:

- **Guards.** `case Integer i when i < 0` matches only if the type matches *and* the boolean after `when` is true. The guard can use the pattern variable. If it is false, matching continues with the next case.
- **`case null`.** Without it, a null selector throws `NullPointerException` before any case is tried. With it, null is handled like any other value.
- **Arrays and generic types.** `int[] arr` is a valid type pattern. For generic types, use a wildcard (`List<?>`), because type arguments are erased at runtime (see [[c1-type-erasure]]) and the JVM cannot check `List<String>` versus `List<Integer>`.
- **`default` is required here** because `Object` has unlimited subtypes.

### Dominance: order matters

Because the first match wins, a case that can never be reached is an error. A case is **dominated** if an earlier case matches everything it would match:

```java title="Dominated.java"
public class Dominated {
    static String f(Object o) {
        return switch (o) {
            case CharSequence cs -> "cs";
            case String s -> "s";
            default -> "o";
        };
    }
}
```

```output
Dominated.java:5: error: this case label is dominated by a preceding case label
1 error
```

Every `String` is a `CharSequence`, so `case String s` is dead code. The fix is to put more specific cases first. A guarded case does not dominate an unguarded case of the same type (the guard might be false), which is why `case Integer i when i < 0` must come *before* `case Integer i`, not after.

## Record patterns {#record-patterns}

A **record pattern** matches a record and binds its components in one step: `case Add(Expr l, Expr r)` means "an `Add`; call its components `l` and `r`". Components are extracted by calling the record's accessor methods. Record patterns nest, and component patterns may use `var` to let the compiler infer the type.

Here is a small arithmetic evaluator — the kind of code that previously needed the visitor pattern:

```java title="Expressions.java"
public class Expressions {
    sealed interface Expr permits Num, Add, Mul, Neg {}
    record Num(int value) implements Expr {}
    record Add(Expr left, Expr right) implements Expr {}
    record Mul(Expr left, Expr right) implements Expr {}
    record Neg(Expr inner) implements Expr {}

    static int eval(Expr e) {
        return switch (e) {
            case Num n -> n.value();
            case Add(Expr l, Expr r) -> eval(l) + eval(r);
            case Mul(Expr l, Expr r) -> eval(l) * eval(r);
            case Neg(var inner) -> -eval(inner);
        };
    }

    static Expr simplify(Expr e) {
        return switch (e) {
            case Mul(Num(int v), Expr other) when v == 1 -> simplify(other);
            case Mul(Num(int v), Expr other) when v == 0 -> new Num(0);
            case Neg(Neg(Expr inner)) -> simplify(inner);
            default -> e;
        };
    }

    public static void main(String[] args) {
        Expr e = new Add(new Num(2), new Mul(new Num(3), new Neg(new Num(4))));
        System.out.println(eval(e));
        System.out.println(simplify(new Mul(new Num(1), new Neg(new Neg(new Num(7))))));
    }
}
```

```output
-10
Num[value=7]
```

Trace `eval` on `2 + 3 * -4`. The top value is an `Add`, so the second case matches and binds `l = Num(2)` and `r = Mul(Num(3), Neg(Num(4)))`. `eval(l)` matches `case Num n` and returns 2. `eval(r)` matches the `Mul` case; its right side matches `Neg(var inner)` with `inner = Num(4)`, giving −4, so the product is −12 and the total is −10.

`eval` has **no `default`**. `Expr` is sealed with four permitted records and there is one case for each, so the switch is exhaustive. Add a `Div` record and `eval` stops compiling until it handles division — exactly the safety the visitor pattern used to provide with much more ceremony.

`simplify` shows **nested patterns with guards**. `Mul(Num(int v), Expr other)` matches only a multiplication whose left side is a literal number, binding the number as `v`. `Neg(Neg(Expr inner))` matches a double negation. Because these patterns cover only some shapes, `simplify` needs a `default`.

Record patterns also work with `instanceof`, and with generic records:

```java title="GenericRecord.java"
public class GenericRecord {
    record Pair<A, B>(A first, B second) {}
    public static void main(String[] args) {
        Object o = new Pair<>("x", 10);
        if (o instanceof Pair<?, ?>(String a, Integer b)) {
            System.out.println(a + b);
        }
        Pair<String, Integer> p = new Pair<>("k", 2);
        if (p instanceof Pair(var a, var b)) System.out.println(a.length() + b);
    }
}
```

```output
x10
3
```

In the second test the compiler infers `Pair<String, Integer>` from the static type of `p`, so `a` is a `String` and `b` an `Integer`.

> [!NOTE] Null inside record patterns
> A type pattern at the top level never matches null. Inside a record pattern, a component pattern whose type covers the component's declared type (like `Expr l` for an `Expr` component, or `var`) *does* match a null component. A narrower component pattern such as `Num(int v)` does not match null.

From Java 22 (JEP 456) you can write `_` for a component you do not need: `case Add(Num _, var r)`. In Java 21 you must name every component.

## How it works internally

`instanceof` patterns compile to an `instanceof` bytecode check followed by a `checkcast` into a local variable — the same bytecode you would have written by hand, so there is no runtime cost.

Pattern switches compile to an `invokedynamic` call to `java.lang.runtime.SwitchBootstraps.typeSwitch`. The bootstrap receives the list of case types and returns the index of the first case whose type matches. The generated code then evaluates any guard; if the guard fails, it calls the bootstrap again starting from the next index. The JDK can optimise that dispatch without changing your bytecode.

Record patterns compile to a type test followed by calls to the record's accessor methods, then matching each component against its nested pattern. If an accessor throws, the exception is wrapped in `MatchException`. When an exhaustive switch meets a subtype that did not exist at compile time, a synthetic default throws `MatchException` too.

## In real systems

- **Domain logic over sealed results**: switching over `PaymentResult` or `OrderEvent` records, as in [[c1-sealed]].
- **Parsers, interpreters and rule engines**: AST evaluation and rewriting, like `eval` and `simplify` above.
- **Message handling**: deserialised messages modelled as records, routed with one switch instead of a map of handlers.
- **`equals` methods**: `return o instanceof Point p && x == p.x && y == p.y;` is now the idiomatic one-liner (see [[c1-equals]]).
- **Replacing visitors** in code that used them only to get type-safe dispatch over a fixed hierarchy.

## Trade-offs and alternatives

Pattern switches are best when the set of types is closed (sealed) and the logic is an *operation over* that set. When each type should own its behaviour and new types appear often, a polymorphic method (`shape.area()`) is still the better design; it keeps behaviour next to data and needs no central switch to update.

Matching on `Object` with many unrelated types is a design smell in most business code: it gives up the static typing that would catch mistakes. It is reasonable at boundaries, such as handling values from a JSON parser or a generic event bus.

Deeply nested record patterns are compact but can become hard to read. When a case needs more than two levels, consider matching the outer shape and calling a helper.

## Common mistakes

**Wrong case order.** Put specific and guarded cases before general ones; the compiler reports dominance errors, but it cannot reorder for you.

**Expecting a pattern to match null.** Top-level type patterns do not. Use `case null`, or `case null, default ->`.

**Using `||` with a pattern variable.** `if (o instanceof String s || s.isEmpty())` does not compile, because `s` is not definitely bound on the right side.

**Adding `default` to a sealed switch.** It removes the exhaustiveness check that warns you about new subtypes.

**Parameterised type patterns.** `case List<String> l` on an `Object` selector is rejected as an unchecked test. Use `List<?>`.

**Using `_` on Java 21.** Unnamed patterns are standard from Java 22.

## Interview perspective

**"What is pattern matching for instanceof, and what is flow scoping?"** It combines the type test and cast and binds a variable that is in scope only where the match is known to have succeeded — including after an `if (!(x instanceof T t)) return;`.

**"How would you replace a visitor with modern Java?"** Seal the hierarchy, make nodes records, and write each operation as an exhaustive switch with record patterns. A strong answer mentions that adding a node type causes compile errors in every operation, as a visitor's `visit` method would.

**"What is dominance?"** A case that can never match because an earlier case covers it; javac rejects it. Follow-up: why guarded cases do not dominate.

**"What happens if the switch meets a type it did not know about?"** `MatchException` from the compiler-inserted default.

## Practice

1. Rewrite an `equals` method that uses `instanceof` and a cast into a single pattern expression.
2. Extend `Expressions` with `Sub` and `Div`. Make `simplify` rewrite `x - x` into `Num(0)` when both sides are equal records.
3. Write `describe(Object)` for a JSON-like tree (`Map`, `List`, `String`, `Number`, `Boolean`, null), deciding which cases need guards.

```quiz
Q: Why does this switch fail to compile? `case Integer i -> "int"; case Integer i when i > 0 -> "positive"; default -> "other";`
- [ ] Guards are not allowed on `Integer`
- [x] The guarded case is dominated: the unguarded `case Integer i` above it matches every Integer first
- [ ] A switch with patterns cannot have a `default`
- [ ] Two cases cannot bind the same variable name
> Cases are tried top to bottom. The unguarded `Integer` case matches every Integer, so the guarded one could never run. Swap their order: specific (guarded) before general.
```

```quiz
Q: `sealed interface Expr permits Num, Add {}` with records `Num(int v)` and `Add(Expr l, Expr r)`. Which switch over `Expr e` is exhaustive without `default`?
- [ ] `case Num(int v) when v > 0 -> ...; case Add a -> ...;`
- [x] `case Num n -> ...; case Add(Expr l, Expr r) -> ...;`
- [ ] `case Add(Num l, Num r) -> ...; case Num n -> ...;`
- [ ] Only a switch with `default` can be exhaustive
> Both permitted types are fully covered: `Num n` matches every Num, and `Add(Expr l, Expr r)` matches every Add because its component patterns cover the declared component types. A guarded case never counts towards coverage, and `Add(Num l, Num r)` misses Adds with nested Adds.
```

## Quick revision {#quick-revision}

- `x instanceof T t` (Java 16): test + cast + bind. Never matches null.
- Flow scoping: `t` is in scope where the match is proven (`&&` right side, after a negated early return).
- Pattern switch (Java 21): any reference selector; first matching case wins; `default` unless exhaustive.
- Guards: `case T t when cond`. Guarded cases do not count for exhaustiveness or dominance.
- Dominance: a case covered by an earlier case is a compile error → specific first.
- `case null` (or `case null, default`); otherwise null selector → NPE.
- Record patterns (Java 21): `case Add(Expr l, var r)`, nestable, also in `instanceof`.
- Generic type patterns need wildcards (`List<?>`) because of erasure.
- Sealed + records + record patterns = exhaustive, cast-free, visitor-free.
- `MatchException`: unknown subtype at runtime, or an accessor threw during a record pattern.
- `_` unnamed patterns: Java 22.

## Key takeaways {#key-takeaways}

- A pattern tests a shape and extracts parts in one step, removing casts and their mistakes.
- Flow scoping makes pattern variables available exactly where the match is guaranteed.
- In switches, order matters: the first match wins and dead cases are compile errors.
- Record patterns deconstruct data, including nested data, by calling accessors.
- With sealed types, pattern switches are exhaustive without `default`, so new subtypes surface as compile errors.
- Prefer polymorphism when behaviour belongs to the type; prefer pattern switches for operations over a closed set.
