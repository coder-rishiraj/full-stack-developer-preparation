---
summary: An immutable object cannot change after it is built. You will learn why that property removes whole classes of bugs, the exact rules for writing an immutable Java class, why final alone is not enough, and how defensive copies protect an object from the mutable data it is given.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how immutability prevents aliasing bugs, broken hash keys and data races
  - Apply the rules for writing an immutable class and explain what each rule protects against
  - Distinguish a final reference from an immutable object, and an unmodifiable view from a copy
  - Write defensive copies in constructors and accessors, in the right order relative to validation
  - Decide when immutability is worth its allocation cost and when a builder or mutable object is better
---

## Introduction

Here is a bug that every Java developer meets eventually. A method receives a list, stores it in a field, and later finds that the list has different contents — because the caller kept a reference and added to it. Or an object is used as a `HashMap` key, someone changes one of its fields, and the map can no longer find it. Or two threads update the same object and one sees a half-finished change.

All three bugs have the same root: **shared mutable state**. Several parts of the program hold references to one object, and any of them can change it behind the others' backs.

An **immutable object** is one whose observable state cannot change after its constructor finishes. If you want a different value, you create a new object. Java's `String`, `Integer`, `LocalDate`, `BigDecimal` and `List.of(...)` are all immutable. Immutability does not make sharing go away; it makes sharing *harmless*, because nobody holding a reference can change what the others see.

## Before you start

- **Reference types and aliasing** — two variables can point to the same object; see [[c1-reference-types]].
- **`final`** and constructors — see [[c1-classes]] and [[c1-constructors]].
- **Collections** — `List`, `ArrayList`, `List.of`; see [[c1-list-set-map]].
- Records ([[c1-records]]) are referred to throughout; they are the shortest way to write many immutable classes.

## The intuition

Think of a printed receipt versus a whiteboard. Anyone you hand a photocopy of the receipt to sees exactly what you see, forever; if the amount must change, a new receipt is printed. A whiteboard shared by a team is convenient, but anyone can wipe it while you are reading, and you never know whether what you saw a minute ago is still there.

Immutable objects are receipts. Mutable objects are whiteboards. Both are useful, but only receipts can be handed out freely.

```java title="Immut.java"
import java.util.*;

public class Immut {
    static final class Money {
        private final String currency;
        private final long cents;

        Money(String currency, long cents) {
            this.currency = Objects.requireNonNull(currency);
            if (cents < 0) throw new IllegalArgumentException("negative: " + cents);
            this.cents = cents;
        }

        Money plus(Money other) {
            if (!currency.equals(other.currency)) {
                throw new IllegalArgumentException("currency mismatch");
            }
            return new Money(currency, cents + other.cents);
        }

        @Override public String toString() {
            return String.format("%s %d.%02d", currency, cents / 100, cents % 100);
        }
    }

    public static void main(String[] args) {
        String s = "hello";
        String t = s.toUpperCase();
        System.out.println(s + " " + t);

        Money price = new Money("USD", 1999);
        Money total = price.plus(new Money("USD", 501));
        System.out.println(price + " -> " + total);

        final List<String> tags = new ArrayList<>();
        tags.add("final-does-not-freeze");
        System.out.println(tags);
    }
}
```

```output
hello HELLO
USD 19.99 -> USD 25.00
[final-does-not-freeze]
```

`toUpperCase` does not change `s`; it returns a new string. `plus` does not change `price`; it returns a new `Money`. Code that holds `price` can rely on it being 19.99 forever. The last three lines show the trap that the rest of this lesson is about: `tags` is `final`, yet its contents changed.

## The rules for an immutable class

An immutable class follows five rules. Each exists to close a specific way that state could change.

1. **No methods that modify state.** No setters, no `add`, no `increment`. Operations that "change" the value return a new instance (`plus`, `withX`, `toUpperCase`).
2. **Make every field `private final`.** `final` stops reassignment after construction and documents intent. `private` stops other code from reaching in.
3. **Prevent subclassing.** Make the class `final`, or give it only private constructors with static factories. Otherwise a subclass can add mutable fields or override methods so that an instance *typed* as your immutable class behaves mutably.
4. **Validate in the constructor.** An immutable object can never be repaired later, so reject invalid states up front. Every instance is then valid for its whole life.
5. **Do not share mutable components.** If a field refers to a mutable object (an array, an `ArrayList`, a `java.util.Date`), copy it on the way in and never hand out the original on the way out. This is the subject of the [[c1-defensive-copies|defensive copies]] section below.

A record satisfies rules 1–3 automatically and gives you a compact constructor for rule 4. Rule 5 is still your job.

### `final` is not immutability

`final` applies to the **variable**, not the object. A `final` field always points to the same object, but if that object is mutable, its contents can change. Java has no keyword that makes an object deeply read-only.

| Declaration | Can the reference be reassigned? | Can the contents change? |
|---|---|---|
| `List<String> a = new ArrayList<>()` | Yes | Yes |
| `final List<String> a = new ArrayList<>()` | No | Yes |
| `List<String> a = List.of("x")` | Yes | No (`add` throws) |
| `final List<String> a = List.of("x")` | No | No |

An object is only fully immutable if every field is final and every object reachable through those fields is itself immutable (or private and never modified). That is called **deep immutability**; an object whose fields are final but may point to mutable objects is **shallowly immutable**.

## Why immutability pays off

**No aliasing bugs.** You can pass an immutable object to any method, store it in any field, return it from any getter, and nobody can change it under you. You never need to copy it.

**Safe hash keys and set members.** A `HashMap` files a key under its hash code at insertion time. If the key's fields change, its hash changes, and the map looks in the wrong bucket — the entry becomes unreachable though it is still there (see [[c1-equals]]). Immutable keys cannot have this problem, which is why `String`, `Integer` and records make good keys.

**Thread safety without locks.** A data race needs at least one thread writing. Immutable objects are never written after construction, so any number of threads can read them concurrently. The Java Memory Model adds a specific guarantee for `final` fields: once a constructor finishes (and `this` did not escape during construction), every thread that obtains a reference to the object sees the final fields' constructed values, even without synchronisation ([[c3-final-field-semantics]], [[c3-jmm]]). This is why immutable objects are the easiest way to share data in concurrent code ([[c3-thread-safety]]).

**Simpler reasoning and caching.** An immutable object's behaviour depends only on how it was built. It can be cached, reused and shared freely — `Integer.valueOf` caches small values ([[c1-integer-cache]]) and `String` caches its hash code — because nobody can invalidate the cached result.

**Failure atomicity.** If an operation on an immutable object throws halfway, the original is untouched, because the operation was building a new object.

## Defensive Copies {#c1-defensive-copies}

A **defensive copy** is a private copy of a mutable object, made so that code outside your class cannot change your object's state through a reference it still holds. It is the technique that turns a shallowly immutable class into a really immutable one, and it is also how mutable classes protect their invariants.

There are two leaks to close. An **incoming leak**: the constructor stores the caller's mutable object, and the caller later modifies it. An **outgoing leak**: an accessor returns the internal mutable object, and the receiver modifies it.

```java title="Copies.java"
import java.util.*;

public class Copies {
    static final class BrokenRoster {
        private final List<String> names;
        BrokenRoster(List<String> names) { this.names = names; }
        List<String> names() { return names; }
    }

    static final class Roster {
        private final List<String> names;
        Roster(List<String> names) { this.names = List.copyOf(names); }
        List<String> names() { return names; }
    }

    static final class Period {
        private final int[] days;
        Period(int[] days) { this.days = days.clone(); }
        int[] days() { return days.clone(); }
    }

    public static void main(String[] args) {
        List<String> input = new ArrayList<>(List.of("Ada", "Grace"));
        BrokenRoster broken = new BrokenRoster(input);
        Roster safe = new Roster(input);
        input.add("Mallory");
        broken.names().add("Eve");
        System.out.println("broken: " + broken.names());
        System.out.println("safe:   " + safe.names());

        List<String> view = Collections.unmodifiableList(input);
        input.remove("Eve");
        System.out.println("view sees: " + view);

        int[] d = {1, 2, 3};
        Period p = new Period(d);
        d[0] = 99;
        p.days()[1] = 99;
        System.out.println(Arrays.toString(p.days()));

        List<String> already = List.of("x");
        System.out.println(List.copyOf(already) == already);
    }
}
```

```output
broken: [Ada, Grace, Mallory, Eve]
safe:   [Ada, Grace]
view sees: [Ada, Grace, Mallory]
[1, 2, 3]
true
```

Trace the objects. `BrokenRoster` stores the caller's `ArrayList` itself, so `broken.names` and `input` are two names for one list. Adding `"Mallory"` through `input` (incoming leak) and `"Eve"` through the accessor (outgoing leak) both change the roster.

`Roster` calls `List.copyOf`, which builds a new **unmodifiable** list holding the same elements. Later changes to `input` do not affect it, and because the stored list is unmodifiable, the accessor can return it directly: `safe.names().add(...)` would throw `UnsupportedOperationException`. This is the cheapest correct pattern for collections: **copy into an unmodifiable collection once, then share it freely**.

`Period` stores an array. Arrays can never be made read-only, so it must copy twice: `clone()` in the constructor (the caller's `d[0] = 99` is not seen) and `clone()` in the accessor (the receiver's write goes into a throwaway copy). The output `[1, 2, 3]` shows both leaks closed.

### Copy versus unmodifiable view

`Collections.unmodifiableList(list)` does **not** copy. It returns a read-only *view* that forwards reads to the original list. Nobody can modify the list *through the view*, but anyone holding the original can, and the view shows those changes — `view sees: [Ada, Grace, Mallory]` above. A view is the right tool for an accessor of a class that legitimately mutates its own internal list; it is the wrong tool for storing an argument.

| Method | Copies? | Later changes to source visible? | Null elements |
|---|---|---|---|
| `new ArrayList<>(src)` | Yes (mutable copy) | No | Allowed |
| `List.copyOf(src)` (Java 10+) | Yes, unless `src` is already an unmodifiable `List.of`-style list | No | Throws `NullPointerException` |
| `Collections.unmodifiableList(src)` | No (view) | Yes | Allowed |
| `List.of(a, b)` (Java 9+) | Builds new unmodifiable list | — | Throws |

The last line of the program shows that `List.copyOf` of a list that is already unmodifiable generally returns the same instance — copying something nobody can change would be wasted work. The Javadoc says it "will generally not create a copy"; do not rely on identity either way.

### Copy before you validate

When a constructor both validates and copies its input, **copy first, then validate the copy**:

```java
Period(Date start, Date end) {
    this.start = new Date(start.getTime());   // copy first...
    this.end = new Date(end.getTime());
    if (this.start.after(this.end)) {         // ...then check the copies
        throw new IllegalArgumentException(start + " after " + end);
    }
}
```

If you validated the caller's objects and then copied them, another thread could change them in the gap between the check and the copy — a **time-of-check to time-of-use (TOCTOU)** attack. Checking the private copies closes that window. (Modern code would use the immutable `java.time.Instant` and need no copies at all; `Date` is used here because it is mutable.)

Note the copy uses a constructor, not `clone()`. For a non-final class like `Date`, an attacker could pass a subclass whose `clone()` returns something malicious. `clone()` is safe for arrays, which cannot be subclassed.

### Shallow and deep copies

`List.copyOf` and `array.clone()` are **shallow** copies: the new container holds the same element references. That is enough when the elements are immutable (`String`, records of immutable values). If the elements are themselves mutable — a `List<int[]>`, a `List<StringBuilder>` — a caller can still change them through references it kept, and you need a **deep copy** that copies each element too. The simplest fix is usually to make the element type immutable.

### When you can skip the copy

Copies cost allocation and time. You can skip them when the component is immutable already (`String`, `LocalDate`, `List.of` results), when the class and its caller are in the same trusted module and the contract documents that ownership transfers ("the caller must not modify the array after passing it"), or in measured hot paths where the copy dominates. Skipping a copy should be a documented decision, not an accident.

## How it works internally

At the bytecode level, a `final` field is an ordinary field with the `ACC_FINAL` flag. The compiler ensures it is assigned exactly once on every constructor path. The JVM's just-in-time compiler and the memory model treat it specially: a **freeze** action happens at the end of the constructor, and the JIT inserts the barrier needed so that other threads cannot see the object reference before they can see its final fields. Reflection can still change a final instance field via `setAccessible(true)` in many cases, so `final` is a correctness tool, not a security boundary against code running in the same JVM. Record fields and hidden-class fields cannot be changed even that way.

Every "change" to an immutable object allocates a new one. Modern garbage collectors make short-lived small objects cheap (allocation is a pointer bump in a thread-local buffer, and young-generation collection only touches live objects; see [[c2-object-allocation]]), so the cost is usually much smaller than people fear. It becomes real for large objects changed frequently.

## In real systems

- **Value objects** in domain models (`Money`, `EmailAddress`, `DateRange`) are immutable, usually as records.
- **Configuration** loaded at startup is built once and shared across request threads without locks.
- **Event sourcing and messaging**: events describe what happened and must never change after publication.
- **Caches** store immutable values so readers cannot corrupt shared entries.
- **Builders** (see [[c1-static-nested]]) collect values mutably, then `build()` produces an immutable result — the standard way around long constructors.
- **`java.time`** replaced mutable `Date` and `Calendar` with immutable types in Java 8, eliminating a whole family of bugs.

## Trade-offs and alternatives

| Approach | Strengths | Costs |
|---|---|---|
| Immutable object | Safe sharing, thread safety, simple reasoning | New allocation per change; awkward for large, frequently changing data |
| Mutable object with encapsulation | Efficient in-place updates | Must guard invariants and synchronise across threads |
| Builder, then immutable | Readable construction, immutable result | Extra class |
| Copy-on-write collection (`CopyOnWriteArrayList`) | Lock-free reads of a mutable collection | Each write copies the whole array; for read-mostly data only |
| Persistent data structures (libraries such as Vavr, PCollections) | Cheap "modified copies" through structural sharing | Not in the JDK; different API |

Immutability is a poor fit for large buffers built incrementally (use `StringBuilder`, then `toString()`), entities whose identity persists while their state evolves (a JPA `Customer`), and objects in tight numerical loops where allocation per step would dominate.

## Common mistakes

> [!MISTAKE] Believing `final` makes an object immutable
> `private final List<String> items;` with a getter that returns `items` lets every caller add to the list. Copy into an unmodifiable list in the constructor.

**Storing an unmodifiable view of the caller's list.** `this.items = Collections.unmodifiableList(items);` still changes when the caller changes `items`. Use `List.copyOf`.

**Forgetting arrays in records.** `record Image(byte[] pixels)` is mutable through `pixels()`. Clone in the compact constructor and in an explicit accessor, or use an immutable wrapper.

**Leaving the class non-final.** A subclass of your "immutable" `Point` can add a `setX` that changes an overridden accessor's result.

**Letting `this` escape the constructor** (registering a listener or starting a thread with `this` before the constructor returns). Other threads may then see the object before its final fields are set, and the final-field guarantee no longer applies.

## Interview perspective

**"How do you make a class immutable?"** Give the five rules and the reason for each, and mention that records cover most of them. Interviewers often follow with "what about a `List` field?" — answer with `List.copyOf` and the view-versus-copy distinction.

**"Why is `String` immutable?"** Safe sharing in the string pool ([[c1-string-pool]]), cached hash codes for fast map keys, thread safety, and security (a validated file path or class name cannot be changed after the check).

**"Why are immutable objects thread-safe?"** No writes after construction means no data races, and final-field semantics guarantee visibility of constructed state once the reference is published.

**Follow-up: "Why copy before validating?"** TOCTOU: validating the caller's object leaves a window in which another thread can change it.

```quiz
Q: A class stores `this.items = Collections.unmodifiableList(callerList);`. The caller then adds an element to `callerList`. What does the class see?
- [ ] Nothing changes, because the list was made unmodifiable
- [x] The new element, because an unmodifiable list is a read-only view over the caller's list
- [ ] An `UnsupportedOperationException` is thrown in the caller
> `unmodifiableList` blocks writes through the view but does not copy. The caller still holds the original and can change it, and the view reflects those changes. `List.copyOf` is the fix.
```

```quiz
Q: Why should a constructor copy a mutable argument before validating it?
- [ ] Copying is faster after validation fails
- [x] Another thread could change the original between the check and the copy
- [ ] Validation methods only accept copies
> If you check the caller's object and then copy it, the object can change in between, so the stored copy may be invalid. Validating the private copy removes that window.
```

```quiz
Q: Which field declaration gives a genuinely unchangeable list of strings?
- [ ] `private final List<String> names = new ArrayList<>();`
- [x] `private final List<String> names = List.of("a", "b");`
- [ ] `private List<String> names = List.of("a", "b");` with a public setter
> `final` stops reassignment, and `List.of` returns a list whose contents cannot change; both are needed. The `ArrayList` version can be modified, and the setter version can be reassigned.
```

## Practice

1. Make this class immutable: `class Order { List<String> items; Date placedAt; void addItem(String s) {...} }`. Replace mutation with a method that returns a new `Order`.
2. Write a test that proves your class from exercise 1 has no incoming or outgoing leaks.
3. Write `record Polygon(List<Point> vertices)` where `Point` is a mutable class with `setX`. Show that `List.copyOf` alone is not enough, then fix it.
4. Benchmark (roughly, with `System.nanoTime`) building a 100,000-character string by repeated `String` concatenation versus `StringBuilder`, and explain the difference in terms of immutability.

## Quick revision {#quick-revision}

- Immutable = observable state never changes after construction; "changes" return new objects.
- Rules: no mutators; `private final` fields; class `final` (or private constructors); validate in constructor; no shared mutable components.
- `final` freezes the reference, not the object. Deep immutability needs every reachable object immutable.
- Benefits: no aliasing bugs, stable hash keys, thread safety (final-field semantics), cacheability, failure atomicity.
- Defensive copy in constructor and in accessors that would expose mutable internals.
- `List.copyOf` = unmodifiable copy (no nulls); `Collections.unmodifiableList` = view that tracks the source.
- Arrays: `clone()` in and out. Non-final classes like `Date`: copy with a constructor, not `clone()`.
- Copy first, then validate the copy (TOCTOU).
- Shallow copies are enough only when elements are immutable.
- Records give rules 1–4; you still copy mutable components.

## Key takeaways {#key-takeaways}

- Shared mutable state causes aliasing bugs, broken hash keys and data races; immutability removes the "mutable" part.
- Immutability is a set of rules working together, not a keyword — `final` alone is not enough.
- Defensive copies close the incoming and outgoing leaks that make a "final" object changeable.
- An unmodifiable view is not a copy.
- Immutable objects can be shared across threads and cached freely, at the cost of allocating new objects for each change.
- Use builders for complex construction and records for compact immutable data.
