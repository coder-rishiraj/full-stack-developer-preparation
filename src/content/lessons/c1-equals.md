---
summary: equals and hashCode decide when two Java objects count as "the same value", and every HashMap, HashSet and TreeSet depends on them. You will learn the contracts both methods must obey, how to write them correctly, how hash-based collections use them, and why ordering with compareTo should agree with equals.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the difference between == and equals and why Object's default equals is identity
  - Implement equals that satisfies the reflexive, symmetric, transitive, consistent and non-null rules, and explain how inheritance can break symmetry
  - Implement hashCode consistent with equals and explain how HashMap uses both to find a key
  - Debug lost HashMap entries caused by a missing hashCode or a mutated key
  - Explain what it means for compareTo to be consistent with equals and predict how HashSet and TreeSet differ when it is not
---

## Introduction

Ask Java whether two objects are "the same" and you can mean two different things. You might mean **identity**: are these two references pointing to the very same object in memory? Or you might mean **equality**: do these two objects represent the same value — the same amount of money, the same coordinates, the same user id — even if they are separate objects?

The `==` operator answers the identity question for references. The `equals` method is where a class answers the equality question. Its partner, `hashCode`, gives a numeric summary that lets hash tables find equal objects quickly. Collections build on both: `HashSet` uses them to decide whether an element is a duplicate, `HashMap` to find the value for a key, and `List.contains` and `indexOf` to search.

Getting these two methods wrong does not cause a compile error or an exception. It causes a `HashSet` with duplicates, a `HashMap` that returns `null` for a key you just inserted, or a cache that grows without bound. This lesson explains the rules precisely so you can write the methods correctly, and recognise the bugs when you meet them.

## Before you start

- **Reference types** — variables hold references, and `==` compares them; see [[c1-reference-types]].
- **The `Object` class** — every class inherits `equals`, `hashCode` and `toString`; see [[c1-object-class]].
- **Pattern matching for `instanceof`** (Java 16+) — `o instanceof Point p`; see [[c1-pattern-matching]].
- Some familiarity with `HashMap` helps; its internals are taught in [[c1-hashmap-internals]].

## The intuition

Think of two banknotes with the same serial number printed by mistake. They are two physical objects (`==` is false), yet a bank would say they represent the same note (`equals` is true). The definition of "same" belongs to the domain, not to the computer — that is why each class decides for itself by overriding `equals`.

`hashCode` is like the first letter of a surname in a filing cabinet. It tells you which drawer to open. Two different people can share a drawer (a **collision**), so you still compare carefully inside it. But the system only works if the *same* person is always filed under the *same* letter — equal objects must have equal hash codes.

## Identity versus equality

```java title="Eq.java"
import java.util.*;

public class Eq {
    static final class NoHash {
        final int id;
        NoHash(int id) { this.id = id; }
        @Override public boolean equals(Object o) {
            return o instanceof NoHash n && id == n.id;
        }
    }

    static final class Point {
        private final int x, y;
        Point(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Point p)) return false;
            return x == p.x && y == p.y;
        }
        @Override public int hashCode() { return 31 * Integer.hashCode(x) + Integer.hashCode(y); }
    }

    static final class MutableKey {
        int v;
        MutableKey(int v) { this.v = v; }
        @Override public boolean equals(Object o) { return o instanceof MutableKey m && v == m.v; }
        @Override public int hashCode() { return Integer.hashCode(v); }
    }

    public static void main(String[] args) {
        String a = new String("hi");
        String b = new String("hi");
        System.out.println((a == b) + " " + a.equals(b));

        Set<NoHash> broken = new HashSet<>();
        broken.add(new NoHash(1));
        broken.add(new NoHash(1));
        System.out.println("NoHash set size: " + broken.size());

        Set<Point> pts = new HashSet<>();
        pts.add(new Point(1, 2));
        pts.add(new Point(1, 2));
        System.out.println("Point set size: " + pts.size() + " contains " + pts.contains(new Point(1, 2)));

        Set<MutableKey> keys = new HashSet<>();
        MutableKey k = new MutableKey(1);
        keys.add(k);
        k.v = 2;
        System.out.println(keys.contains(k) + " " + keys.size());

        System.out.println("Aa".hashCode() + " " + "BB".hashCode());
        int[] x = {1, 2}, y = {1, 2};
        System.out.println(x.equals(y) + " " + Arrays.equals(x, y)
            + " " + (Arrays.hashCode(x) == Arrays.hashCode(y)));
        System.out.println(Double.valueOf(Double.NaN).equals(Double.NaN) + " " + (Double.NaN == Double.NaN));
        System.out.println(Double.valueOf(0.0).equals(-0.0) + " " + (0.0 == -0.0));
    }
}
```

```output
false true
NoHash set size: 2
Point set size: 1 contains true
false 1
2112 2112
false true true
true false
false true
```

This one program shows most of the lesson; the sections below explain each line. Briefly: two `new String("hi")` objects are different objects but equal values. `NoHash` overrides `equals` but not `hashCode`, so a `HashSet` keeps both "equal" elements. `Point` overrides both and behaves. `MutableKey` is lost after its field changes. `"Aa"` and `"BB"` collide. Arrays use identity. And `Double.equals` deliberately differs from `==` for `NaN` and `-0.0`.

The `NoHash` result depends on identity hash codes, which are effectively random; in principle the two could collide and land in the same bucket, but in practice the set almost always reports 2. The point is that you cannot rely on it reporting 1.

`Object.equals`, the version every class inherits, is simply `this == obj`. For many classes that is correct: a `Thread`, a database connection or a `Socket` is identified by being that particular object. Override `equals` only for **value classes**, whose instances stand for a value.

## The equals contract

The Javadoc for `Object.equals` lists five requirements. Collections are written assuming them, so violating any one produces strange behaviour far from the bug. For non-null references `x`, `y`, `z`:

1. **Reflexive**: `x.equals(x)` is `true`. (Hard to break by accident; a collection would fail to find an element you just added.)
2. **Symmetric**: `x.equals(y)` is `true` exactly when `y.equals(x)` is.
3. **Transitive**: if `x.equals(y)` and `y.equals(z)`, then `x.equals(z)`.
4. **Consistent**: repeated calls return the same result as long as the fields used in the comparison do not change. So `equals` must not depend on the clock, randomness or a network call.
5. **Non-null**: `x.equals(null)` is `false` — it must not throw.

### Writing equals step by step

The `Point.equals` above is the standard shape for a final class:

```java
@Override public boolean equals(Object o) {
    if (this == o) return true;                 // fast path; also guarantees reflexivity
    if (!(o instanceof Point p)) return false;  // handles null and other types
    return x == p.x && y == p.y;                // compare significant fields
}
```

Each line has a job. The `this == o` check is an optimisation for the common case of comparing an object with itself. The `instanceof` check returns `false` for `null` (as rule 5 requires) and for objects of other types, and with Java 16's pattern matching binds `p` without a separate cast. Then compare the **significant fields** — the ones that define the value:

- primitives `int`, `long`, `boolean`, `char`: `==`;
- `float` and `double`: `Float.compare(a, b) == 0` / `Double.compare(a, b) == 0`, because `==` says `NaN != NaN` (breaking reflexivity) and `0.0 == -0.0`. `Double.equals` uses the same bit-level rules, which is why the program printed `true false` and `false true`;
- object references that may be `null`: `Objects.equals(a, b)`;
- arrays: `Arrays.equals` (or `Arrays.deepEquals` for nested arrays), because arrays inherit identity `equals` — as `x.equals(y)` printing `false` showed.

The parameter type must be `Object`. Writing `public boolean equals(Point p)` **overloads** instead of overriding: collections call `equals(Object)` and never see your method. The `@Override` annotation turns that mistake into a compile error, so always use it.

### How inheritance breaks symmetry

Suppose `Point` is not final and someone writes:

```java
class ColorPoint extends Point {
    final String color;
    // equals: o instanceof ColorPoint cp && super.equals(cp) && color.equals(cp.color)
}
```

Now `point.equals(colorPoint)` is `true` (a `ColorPoint` is a `Point` with matching coordinates), but `colorPoint.equals(point)` is `false` (a `Point` is not a `ColorPoint`). Symmetry is broken, and a `HashSet` containing one may or may not "contain" the other depending on which object's `equals` it calls.

Making `ColorPoint.equals` ignore colour when comparing with a plain `Point` restores symmetry but breaks transitivity: red (1,2) equals plain (1,2), which equals blue (1,2), yet red does not equal blue. *Effective Java* states the general result: **there is no way to extend an instantiable class with a new value field and keep the equals contract**, if you use `instanceof`.

The practical options:

- **Make value classes `final`** (or records, which are always final). This is the usual answer.
- **Prefer composition**: `ColorPoint` holds a `Point` field and a colour, rather than extending `Point`.
- **Use `getClass() != o.getClass()`** instead of `instanceof`. Objects of different classes are then never equal, which keeps the contract but means a subclass that adds no state (a `CountingPoint` that only logs) is never equal to its parent. It also defeats proxy classes generated by frameworks such as Hibernate, which subclass your entity.

For records, the compiler writes a correct `equals` comparing every component, and because records are final the inheritance problem cannot arise ([[c1-records]]).

## hashCode() {#c1-hashcode}

`hashCode()` returns an `int` that summarises an object for hash-based collections — `HashMap`, `HashSet`, `LinkedHashMap`, `ConcurrentHashMap`. Those collections use the hash code to pick a bucket to search, then use `equals` to find the exact match among the few objects in that bucket. A hash code is a fast first filter, not a proof of equality.

### The contract

The Javadoc for `Object.hashCode` gives three rules:

1. **Consistent**: repeated calls on the same object return the same value, as long as fields used by `equals` do not change. (It may differ between runs of the program.)
2. **Equal objects must have equal hash codes**: if `a.equals(b)`, then `a.hashCode() == b.hashCode()`.
3. **Unequal objects may share a hash code**, though spreading them out improves performance.

Rule 2 is the one that matters, and the converse is *not* required: equal hash codes do not imply equal objects. `"Aa"` and `"BB"` both hash to `2112`, as the program printed — a collision. Collisions are unavoidable, since there are only 2³² `int` values and infinitely many strings.

### Why overriding equals without hashCode breaks collections

Look at how `HashMap.get(key)` works (simplified; see [[c1-hashmap-internals]] for details):

```mermaid title="How HashMap uses hashCode and then equals"
flowchart TD
  A["get(key)"] --> B["h = key.hashCode()"]
  B --> C["spread: h ^ (h >>> 16)"]
  C --> D["bucket index = spread & (capacity - 1)"]
  D --> E{"Any entry in bucket with same hash and key.equals(entryKey)?"}
  E -->|yes| F["return entry value"]
  E -->|no| G["return null"]
```

The map only calls `equals` on entries **in the bucket chosen by the hash code**. `NoHash` inherits `Object.hashCode`, which is an identity-based number, so two equal `NoHash(1)` objects almost certainly have different hash codes, land in different buckets, and are never compared with `equals`. The set happily stores both. The same failure makes `map.get(new NoHash(1))` return `null` after `put(new NoHash(1), …)`.

The fix is always the same: **whenever you override `equals`, override `hashCode` using the same fields.**

### Writing a good hashCode

Use exactly the fields that `equals` compares — fewer is legal but weakens the hash (more collisions); more would break rule 2. Two standard ways:

```java
@Override public int hashCode() {
    return Objects.hash(currency, cents);        // concise; boxes and allocates an array
}

@Override public int hashCode() {
    int result = currency.hashCode();            // manual: no allocation, faster in hot paths
    result = 31 * result + Long.hashCode(cents);
    return result;
}
```

The multiplier 31 is traditional (it is odd and prime, so multiplication does not discard information, and `31 * i` compiles to a shift and subtraction). It makes the order of fields matter, so `(1, 2)` and `(2, 1)` hash differently, unlike a simple sum. Use the wrapper helpers (`Integer.hashCode`, `Long.hashCode`, `Double.hashCode`, `Boolean.hashCode`) for primitives, `Objects.hashCode(x)` for nullable references (returns 0 for `null`) and `Arrays.hashCode` for arrays.

### Built-in hash codes worth knowing

| Type | `hashCode` behaviour |
|---|---|
| `String` | `s[0]*31^(n-1) + s[1]*31^(n-2) + … + s[n-1]`, computed once and cached in the object |
| `Integer` | The value itself |
| `Long` | `(int) (value ^ (value >>> 32))` — mixes high and low halves |
| `Boolean` | `1231` for true, `1237` for false |
| Arrays | Identity-based (inherited from `Object`); use `Arrays.hashCode` for contents |
| Enum constants | Identity-based and `final` in `java.lang.Enum` — not the ordinal, and differs between runs |
| Records | Derived from all components; the exact formula is unspecified |
| `List`, `Set`, `Map` | Specified by the interface (for `List`: `31 * h + elementHash` over elements), so equal collections of different implementations hash equally |

`Object.hashCode` itself is the **identity hash code**, also available as `System.identityHashCode(obj)`. HotSpot generates it lazily (by default from a thread-local pseudo-random generator) and stores it in the object header the first time it is requested ([[c2-object-header]]). It is not a memory address, despite older documentation suggesting so.

### Mutable keys

The `MutableKey` lines printed `false 1`: the set still has one element, but cannot find it. The key was filed in the bucket for hash 1; after `k.v = 2` its hash is 2, so `contains` searches a different bucket. The entry is still there — it shows up in iteration and in `size()` — but cannot be looked up or removed by key. In a long-running service this is a memory leak.

The rule: **never modify the fields used by `equals`/`hashCode` while the object is a key in a hash map or a member of a hash set.** Making key classes immutable ([[c1-immutability]]) guarantees it.

### Performance: quality affects speed, not correctness

A hash code that returns the same constant for every object is legal — rule 2 is satisfied — but every entry lands in one bucket and lookups degrade to a linear search. Since Java 8, `HashMap` converts a bucket into a balanced red-black tree once it holds 8 entries (and the table has at least 64 buckets), bounding the worst case at O(log n) if the keys are `Comparable`; otherwise the tree still has to search much of the bucket ([[c1-hash-collision]]). Good spreading keeps the average at O(1).

Hash codes are **not** for security or identity across systems. They are 32 bits, predictable and collide easily; attackers have exploited predictable string hashes to fill a single bucket (hash-flooding denial-of-service). Use `MessageDigest` (SHA-256) for content fingerprints and `SecureRandom` or UUIDs for tokens.

> [!IMPORTANT] The two-line rule
> Override `equals` and `hashCode` together, from the same fields. Do not mutate those fields while the object is in a hash-based collection.

## equals vs Comparable {#c1-comparable-equals}

`Comparable.compareTo` defines an **ordering** — whether one object comes before, after, or at the same position as another — while `equals` defines **equality**. They answer different questions, but sorted collections use `compareTo` to answer the equality question too. When the two disagree, objects behave differently depending on which collection holds them.

The `Comparable` Javadoc calls an ordering **consistent with equals** when `a.compareTo(b) == 0` has the same boolean value as `a.equals(b)` for every pair. It "strongly recommends" (but does not require) this. The reason is that `TreeSet` and `TreeMap` never call `equals`: they treat two elements as duplicates when `compareTo` (or the supplied `Comparator`) returns 0. `HashSet` and `HashMap` use `equals` and `hashCode`. An inconsistent ordering makes the "same" set of objects have different sizes in different set types.

```java title="Cmp.java"
import java.math.BigDecimal;
import java.util.*;

public class Cmp {
    record Person(String name, int age) {}

    public static void main(String[] args) {
        BigDecimal one = new BigDecimal("1.0");
        BigDecimal oneOO = new BigDecimal("1.00");
        System.out.println(one.equals(oneOO) + " " + one.compareTo(oneOO));
        System.out.println(new HashSet<>(List.of(one, oneOO)).size());
        System.out.println(new TreeSet<>(List.of(one, oneOO)).size());
        System.out.println(one.stripTrailingZeros().equals(oneOO.stripTrailingZeros()));

        Comparator<Person> byAge = Comparator.comparingInt(Person::age);
        Set<Person> tree = new TreeSet<>(byAge);
        tree.add(new Person("Ada", 36));
        tree.add(new Person("Linus", 36));
        System.out.println(tree);

        Set<Person> fixed = new TreeSet<>(byAge.thenComparing(Person::name));
        fixed.add(new Person("Ada", 36));
        fixed.add(new Person("Linus", 36));
        System.out.println(fixed);
    }
}
```

```output
false 0
2
1
true
[Person[name=Ada, age=36]]
[Person[name=Ada, age=36], Person[name=Linus, age=36]]
```

### The BigDecimal case

`BigDecimal` is the JDK's best-known example of an ordering that is inconsistent with equals. A `BigDecimal` has an unscaled value and a **scale** (digits after the decimal point). `equals` compares both, so `1.0` (scale 1) and `1.00` (scale 2) are **not** equal. `compareTo` compares numeric value only, so it returns 0. The result: a `HashSet` holds two elements and a `TreeSet` holds one, from the same input.

Which is "right" depends on what you mean. For money, `1.0` and `1.00` are the same amount, so compare with `compareTo(...) == 0`, or normalise with `stripTrailingZeros()` (or `setScale(2)`) before using values as hash keys. The fourth line shows that normalised values are `equals`.

### The Comparator case

The `Person` example is the bug engineers actually write. A `TreeSet` sorted only by age treats Ada and Linus — both 36 — as duplicates, and silently **drops** Linus. Nothing throws; the second `add` simply returns `false`. The fix is to make the comparator a **total order** that only returns 0 for objects that are really equal, by adding tie-breakers with `thenComparing`. A good rule: the comparator used for a `TreeSet` or `TreeMap` key should compare every field that `equals` compares.

Sorting a `List` with `Collections.sort` or `List.sort` is different: ties are fine there, because sorting never removes elements, and Java's sort is **stable** (equal elements keep their relative order). Consistency with equals matters for sorted *sets and maps*, not for sorting a list. See [[c1-comparable-comparator]] and [[c1-list-sorting]].

| Collection | Duplicate test | Requires |
|---|---|---|
| `HashSet`, `HashMap` | `hashCode` then `equals` | Consistent `equals`/`hashCode` |
| `LinkedHashSet`, `LinkedHashMap` | Same as hash versions | Same |
| `TreeSet`, `TreeMap` | `compareTo` / `compare` returns 0 | Ordering consistent with equals, or accept "equal by order" semantics |
| `List.contains`, `indexOf` | `equals` | `equals` |

### Writing compareTo consistently

Implement `compareTo` by comparing the same fields as `equals`, in priority order, using `Integer.compare`, `Long.compare` and `Comparator` combinators — never subtraction (`a.age - b.age` overflows for extreme values). For records and value classes, a static comparator such as `Comparator.comparing(Person::name).thenComparingInt(Person::age)` is clearer than implementing `Comparable` by hand. And `compareTo` should throw `NullPointerException` for a null argument, whereas `equals(null)` returns `false`.

## In real systems

- **Value objects and keys**: records give correct `equals`/`hashCode` for cache keys, composite map keys and deduplication.
- **JPA entities**: equality based on a database-generated id breaks before the entity is saved (the id is null) and changes on save, moving it to another hash bucket. Common approaches are a natural business key (an ISBN, an email), or id-based `equals` with a constant `hashCode` (for example, `getClass().hashCode()`), and `instanceof` rather than `getClass()` because of Hibernate proxies.
- **Monetary amounts** with `BigDecimal`: compare with `compareTo`, normalise scale before hashing or storing in sets.
- **Distributed systems**: never send `hashCode` values between processes or persist them; identity hashes and enum hashes differ between runs.

## Common mistakes

> [!MISTAKE] Overriding equals but not hashCode
> Equal objects then have different hash codes, and `HashSet`/`HashMap` treat them as different. Generate both together, from the same fields, or use a record.

**`equals(MyType other)` instead of `equals(Object o)`.** It overloads and is ignored by collections. Use `@Override`.

**Comparing strings with `==`.** It sometimes works because literals are interned ([[c1-string-pool]]), then fails for strings built at runtime. See [[c1-string-equals]].

**Mutating a key** after inserting it into a `HashMap`.

**Using `Arrays` as keys or record components** and expecting content equality.

**A `TreeSet` comparator that ignores fields**, silently dropping elements that compare equal.

**Floating-point fields compared with `==`** inside `equals`, breaking reflexivity for `NaN`.

## Interview perspective

**"What is the equals/hashCode contract and what happens if you break it?"** State the rules, then describe the failure: with a missing `hashCode`, equal keys go to different buckets and `get` returns `null`. Draw the bucket lookup if you can.

**"Can two unequal objects have the same hash code?"** Yes — collisions; give `"Aa"`/`"BB"`. Equal hash codes do not imply equality.

**"`instanceof` or `getClass()` in equals?"** Explain the symmetry problem with subclasses, the Liskov trade-off, and that final classes or records avoid the question.

**"Why does a `TreeSet` lose elements that a `HashSet` keeps?"** Because it uses `compareTo` for duplicates; give the `BigDecimal` example or a comparator that ignores a field.

```quiz
Q: A class overrides `equals` to compare an `id` field but does not override `hashCode`. You add two objects with the same id to a `HashSet`. What is the most likely size?
- [ ] 1, because `equals` says they are equal
- [x] 2, because they usually get different identity hash codes and are never compared with `equals`
- [ ] It throws `IllegalStateException`
> `HashSet` only calls `equals` on elements in the same bucket, chosen by `hashCode`. The inherited identity hash codes almost always differ, so both objects are stored. No exception is thrown; the bug is silent.
```

```quiz
Q: Which statement about hash codes is required by the contract?
- [ ] If two objects have equal hash codes, they must be equal
- [x] If two objects are equal, they must have equal hash codes
- [ ] Hash codes must be unique within a running JVM
> Only equal-implies-same-hash is required. Collisions (same hash, unequal objects) are allowed and unavoidable with 32-bit hashes.
```

```quiz
Q: `new BigDecimal("2.0")` and `new BigDecimal("2.00")` are added to a `HashSet` and to a `TreeSet`. What are the sizes?
- [ ] 1 and 1
- [x] 2 and 1
- [ ] 1 and 2
> `BigDecimal.equals` compares scale as well as value, so the `HashSet` keeps both. `compareTo` compares only numeric value and returns 0, so the `TreeSet` treats them as duplicates.
```

```quiz
Q: A `TreeSet<Employee>` uses `Comparator.comparing(Employee::department)`. What happens when you add two different employees from the same department?
- [ ] Both are stored, ordered by insertion
- [ ] A `ClassCastException` is thrown
- [x] The second is not added, because the comparator returns 0
> Tree-based collections treat compare-result 0 as "already present". Add tie-breakers such as `thenComparing(Employee::id)` so the comparator only returns 0 for truly equal employees.
```

## Practice

1. Write `final class Isbn` holding a normalised `String`, with `equals`, `hashCode` and `Comparable`, and test all five `equals` rules with small assertions.
2. Reproduce the mutable-key leak: insert 1,000 mutable keys into a `HashMap`, mutate them, and show that `size()` stays 1,000 while `get` finds none. Fix it with an immutable key.
3. Write a `hashCode` that always returns 42 for a class with 100,000 instances in a `HashMap`, and time lookups against a proper `hashCode`. Then make the class `Comparable` and time again.
4. Write a `Comparator<Order>` for a `TreeSet` that sorts by date but never drops orders.

## Quick revision {#quick-revision}

- `==` compares references (identity); `equals` compares values. `Object.equals` is identity.
- equals contract: reflexive, symmetric, transitive, consistent, `x.equals(null) == false`.
- Shape: `this == o` → `instanceof` pattern → compare significant fields (`Double.compare`, `Objects.equals`, `Arrays.equals`). Parameter type `Object`; use `@Override`.
- Subclass adding a value field cannot keep the contract with `instanceof`; use `final` classes, records or composition (or `getClass()` with its trade-offs).
- hashCode contract: consistent; equal ⇒ same hash; collisions allowed.
- Override `equals` ⇒ override `hashCode` with the same fields (`Objects.hash` or `31 * result + …`).
- HashMap: hash → bucket → `equals` within bucket. Missing hashCode ⇒ duplicates and failed lookups.
- Never mutate key fields while in a hash collection.
- Arrays and enums use identity hashes; records and collections derive from contents.
- `compareTo` consistent with equals ⇔ `compareTo == 0` exactly when `equals`. TreeSet/TreeMap use `compareTo`; HashSet/HashMap use `equals`.
- `BigDecimal("1.0")` vs `"1.00"`: not `equals`, `compareTo` 0.
- Comparators for sorted sets need tie-breakers; plain list sorting tolerates ties.

## Key takeaways {#key-takeaways}

- Equality is a domain decision; Java's default is identity, and value classes override it.
- The five equals rules are what collections assume; breaking them causes silent wrong answers, not exceptions.
- `hashCode` picks the bucket and `equals` decides within it, so the two must agree.
- Keys must not change while stored — immutability is the simplest guarantee.
- Sorted collections use ordering as equality, so keep `compareTo` and comparators consistent with `equals`.
- Records and `final` value classes avoid most of these pitfalls by construction.
