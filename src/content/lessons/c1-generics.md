---
summary: Generics let one class or method work with many types while the compiler still checks every use. You will learn how type parameters, bounds and wildcards work, why List<String> is not a List<Object>, how the PECS rule guides API design, and what type erasure removes at runtime.
difficulty: intermediate
minutes: 55
objectives:
  - Write generic classes and generic methods and explain what the compiler checks for you
  - Explain invariance and why List<Integer> cannot be assigned to List<Number>
  - Choose between ? extends, ? super and unbounded wildcards using the PECS rule
  - Explain type erasure and predict which operations it forbids at runtime
  - Diagnose raw-type and heap-pollution bugs from compiler warnings
---

## Introduction

Before Java 5, a `List` held `Object`s. You could add a `String` and later get it back, but only as an `Object`, so every read needed a cast:

```java title="Pre-generics style"
List names = new ArrayList();
names.add("Ada");
names.add(42);                     // nothing stops this
String first = (String) names.get(0);
String second = (String) names.get(1); // ClassCastException at runtime
```

The bug on the last line is invisible to the compiler. It appears only when that line runs, possibly in production, possibly far from the code that added the `42`.

**Generics** (Java 5, 2004) fix this by letting a type take **type parameters**. `List<String>` is "a list whose elements are `String`". The compiler then rejects `names.add(42)` and lets you write `String first = names.get(0)` without a cast. The same `ArrayList` code serves `List<String>`, `List<Order>` and `List<Integer>`, and each use is checked separately.

Generics are everywhere in modern Java: every collection, `Optional<T>`, `Stream<T>`, `Comparator<T>`, `CompletableFuture<T>`, Spring's `ResponseEntity<T>` and `JpaRepository<T, ID>`. To read those APIs, and to write reusable code of your own, you need to understand three ideas: **type parameters**, **wildcards** that make APIs flexible, and **type erasure**, the implementation trick that explains generics' strange limits.

## Before you start

- **Classes and interfaces** — generics parameterise them. See [[c1-classes]] and [[c1-interfaces]].
- **Inheritance and polymorphism** — wildcards are about how subtyping interacts with generic types. See [[c1-inheritance]] and [[c1-polymorphism]].
- **Wrapper types** — type arguments must be reference types, so `List<int>` is not allowed; you use `List<Integer>`. See [[c1-autoboxing]].

## The intuition

A generic class is like a labelled storage box. The box design is the same whatever you put in it, but once you label a box "Books", the warehouse staff (the compiler) refuse to put shoes in it, and anyone taking something out knows they will get a book without checking.

The label exists for the staff, not for the box. When the boxes are shipped (when the program runs), the labels are peeled off: at runtime the JVM sees only "a box". That second half of the analogy is type erasure, and it is where the analogy is exact rather than loose. Generic type checks happen at compile time, and most generic type information is gone at runtime.

## Generic classes and methods

### Declaring a generic class

A type parameter is declared in angle brackets after the class name and then used like a type inside the class.

```java title="Main.java"
public class Main {
    static class Box<T> {
        private T value;
        Box(T value) { this.value = value; }
        T get() { return value; }
        void set(T value) { this.value = value; }
    }

    static class Pair<K, V> {
        final K key;
        final V value;
        Pair(K key, V value) { this.key = key; this.value = value; }
        @Override public String toString() { return key + "=" + value; }
    }

    public static void main(String[] args) {
        Box<String> name = new Box<>("Ada");
        String s = name.get();          // no cast needed
        // name.set(42);                // compile error: int is not a String
        System.out.println(s.toUpperCase());

        Pair<String, Integer> p = new Pair<>("age", 36);
        System.out.println(p);
    }
}
```

```output
ADA
age=36
```

`T`, `K` and `V` are **type parameters**; `String` and `Integer` in `Box<String>` and `Pair<String, Integer>` are **type arguments**. The `<>` on the right-hand side is the **diamond operator** (Java 7): the compiler infers the type arguments from the declared type. Conventional names are single capitals: `T` for type, `E` for element, `K`/`V` for key/value, `R` for result.

### Generic methods

A method can declare its own type parameters, placed before the return type. The compiler infers them from the arguments at each call.

```java title="Main.java"
import java.util.List;

public class Main {
    static <T> T firstOrDefault(List<T> list, T fallback) {
        return list.isEmpty() ? fallback : list.get(0);
    }

    // Bounded type parameter: T must be comparable to itself
    static <T extends Comparable<T>> T max(List<T> list) {
        T best = list.get(0);
        for (T item : list) {
            if (item.compareTo(best) > 0) best = item;
        }
        return best;
    }

    public static void main(String[] args) {
        System.out.println(firstOrDefault(List.of(), "none"));
        System.out.println(firstOrDefault(List.of(7, 8), 0));
        System.out.println(max(List.of("pear", "apple", "plum")));
        System.out.println(max(List.of(3, 9, 4)));
    }
}
```

```output
none
7
plum
9
```

`<T extends Comparable<T>>` is a **bounded type parameter**: `T` may be any type that implements `Comparable<T>`. The bound is what lets the body call `compareTo`; without it, `T` could be anything, and the compiler would allow only `Object`'s methods. `extends` in a bound means "is a subtype of", covering both classes and interfaces. Multiple bounds are written with `&`: `<T extends Number & Comparable<T>>`, where a class bound, if any, must come first.

(The JDK's own `Collections.max` uses the more flexible `<T extends Object & Comparable<? super T>>`. The `? super T` part becomes clear in the wildcards section, and the `Object &` part is an erasure detail explained later.)

### Invariance: the rule that surprises everyone

`Integer` is a subtype of `Number`. Is `List<Integer>` a subtype of `List<Number>`? It seems it should be. It is not, and the reason is worth understanding:

```java title="Why invariance is necessary"
List<Integer> ints = new ArrayList<>();
List<Number> nums = ints;   // compile error. Suppose it were allowed:
nums.add(3.14);             // a Double is a Number, so this would be legal
Integer i = ints.get(0);    // but ints now contains a Double
```

If the assignment were allowed, the list known as `ints` would end up holding a `Double`. So generic types are **invariant**: `List<A>` and `List<B>` are unrelated types whenever `A` and `B` are different, whatever the relationship between `A` and `B`. In the same way, `List<Object>` is not a supertype of `List<String>`.

Arrays behave differently. They are **covariant**: `Integer[]` *is* a subtype of `Number[]`. Java pays for that with a runtime check: storing a `Double` into a `Number[]` that is really an `Integer[]` throws `ArrayStoreException`. Generics chose compile-time safety instead. Invariance is safe, but too strict for many APIs, and wildcards relax it in a controlled way.

## Wildcards & Bounds {#c1-wildcards}

A **wildcard**, written `?`, stands for "some specific type that I do not need to name". It lets a method accept a family of generic types instead of exactly one. There are three forms, and they differ in what you may read from and write to the object.

### Upper-bounded wildcard: `? extends T`

Consider a method that sums a list of numbers. With `List<Number>` as the parameter type, invariance means it cannot accept a `List<Integer>` or a `List<Double>`. With `List<? extends Number>` it accepts a list of `Number` or of any subtype:

```java title="Main.java"
import java.util.ArrayList;
import java.util.List;

public class Main {
    static double sum(List<? extends Number> nums) {
        double total = 0;
        for (Number n : nums) total += n.doubleValue(); // reading is safe
        // nums.add(1);   // compile error: the real element type is unknown
        return total;
    }

    static void fillWithOnes(List<? super Integer> target, int count) {
        for (int i = 0; i < count; i++) target.add(1); // writing Integer is safe
        Object o = target.get(0); // reading gives only Object
        System.out.println("first element as Object: " + o);
    }

    public static void main(String[] args) {
        System.out.println(sum(List.of(1, 2, 3)));
        System.out.println(sum(List.of(1.5, 2.5)));

        List<Number> numbers = new ArrayList<>();
        List<Object> objects = new ArrayList<>();
        fillWithOnes(numbers, 2);
        fillWithOnes(objects, 1);
        System.out.println(numbers + " " + objects);
    }
}
```

```output
6.0
4.0
first element as Object: 1
first element as Object: 1
[1, 1] [1]
```

Why is `nums.add(1)` forbidden? Inside `sum`, `nums` might be a `List<Double>`. The compiler only knows "a list of some subtype of `Number`", so adding any particular type could break someone's list. But anything you *read* out is certainly a `Number`. An `? extends` parameter is therefore **read-only** in practice: you can get elements as `T`, and the only value you can add is `null`.

### Lower-bounded wildcard: `? super T`

`List<? super Integer>` means "a list of `Integer` or of some supertype of `Integer`": `List<Integer>`, `List<Number>` or `List<Object>`. Any of them can safely accept an `Integer`, so **writing** `Integer`s is allowed. Reading is the restricted direction: the element could be an `Object`, so `get` returns only `Object`.

### PECS: Producer Extends, Consumer Super

The two cases combine into a memorable rule, from Joshua Bloch's *Effective Java*: **Producer `extends`, Consumer `super`**. Look at a parameter from the method's point of view:

- If the method **reads** `T` values out of it, the parameter **produces** values: use `? extends T`.
- If the method **writes** `T` values into it, the parameter **consumes** values: use `? super T`.
- If it does both, use plain `T` (no wildcard).

The JDK's `Collections.copy` is the textbook case:

```java title="java.util.Collections (signature)"
public static <T> void copy(List<? super T> dest, List<? extends T> src)
```

`src` produces elements, `dest` consumes them. This signature lets you copy a `List<Integer>` into a `List<Number>`, which a signature of `copy(List<T> dest, List<T> src)` would reject. Comparators follow the same rule: `list.sort(Comparator<? super E> c)` accepts a `Comparator<Object>` or `Comparator<Number>` for a `List<Integer>`, because a comparator *consumes* elements (it takes them as arguments).

### Unbounded wildcard: `?`

`List<?>` means "a list of some type, I do not care which". You can call methods that do not depend on the element type (`size()`, `clear()`, `isEmpty()`), read elements as `Object`, and add only `null`. It is the right type for a method like `printAll(List<?> list)`.

`List<?>` and `List<Object>` are different. `List<Object>` is a list that can hold anything, and you can add anything to it, but by invariance only an actual `List<Object>` can be passed. `List<?>` accepts a `List<String>`, a `List<Order>` or any other list, and in exchange forbids adding.

| Declaration | Accepts | Read elements as | Add |
|---|---|---|---|
| `List<Number>` | only `List<Number>` | `Number` | any `Number` |
| `List<? extends Number>` | `List<Number>`, `List<Integer>`, `List<Double>`... | `Number` | only `null` |
| `List<? super Integer>` | `List<Integer>`, `List<Number>`, `List<Object>` | `Object` | `Integer` |
| `List<?>` | any `List` | `Object` | only `null` |

### Wildcard or type parameter?

Bounded **type parameters** (`<T extends Number>`) name the type so you can use it several times — to tie a parameter to the return type, or two parameters to each other. **Wildcards** are for a single use where the name would never be referenced. Compare `static <T> void swap(List<T> list, int i, int j)` with `static void swap(List<?> list, int i, int j)`: the second is the nicer public signature, but its body cannot `set` an element read from the list (the compiler cannot prove the types match), so the JDK implements it with a private generic helper. That helper trick is called **wildcard capture**.

As a rule, use wildcards in **parameters** of public APIs to make them flexible, and avoid them in **return types**, where they force every caller to deal with the unknown type.

> [!MISTAKE] Wildcards on everything
> Wildcards make sense on reusable library methods. For internal code that only ever handles `List<Order>`, writing `List<? extends Order>` everywhere adds noise without adding flexibility anyone uses.

## Type Erasure {#c1-type-erasure}

When Java 5 added generics, it had a hard constraint: billions of lines of existing code and every existing JVM had to keep working, and old non-generic code had to interoperate with new generic code. The solution was **type erasure**: generics exist **only at compile time**. The compiler checks all generic types, then removes them, producing bytecode that looks almost exactly like the pre-generics code with casts.

### What the compiler does

1. **Replaces each type parameter with its erasure**: its first bound, or `Object` if it is unbounded. `Box<T>`'s `T value` becomes `Object value`; in `<T extends Comparable<T>>`, `T` becomes `Comparable`.
2. **Inserts casts** where generic values are used as specific types. `String s = box.get();` compiles to `String s = (String) box.get();`. Because the compiler has already proved the cast safe, it never fails for code without warnings.
3. **Generates bridge methods** where needed to keep overriding working (below).

So at runtime a `List<String>` and a `List<Integer>` are the same class, `ArrayList`, with no record of their element type:

```java title="Main.java"
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        List<String> strings = new ArrayList<>();
        List<Integer> ints = new ArrayList<>();
        System.out.println(strings.getClass() == ints.getClass());
        System.out.println(strings.getClass().getName());

        // Heap pollution: a raw reference bypasses the compile-time check
        @SuppressWarnings({"rawtypes", "unchecked"})
        List raw = strings;
        raw.add(42);                        // compiles with a warning, runs fine
        System.out.println(strings.size()); // the List<String> now holds an Integer
        try {
            String s = strings.get(0);      // the inserted cast fails here
        } catch (ClassCastException e) {
            System.out.println("ClassCastException");
        }
    }
}
```

```output
true
java.util.ArrayList
1
ClassCastException
```

The second half shows **heap pollution**: a variable of a parameterised type refers to an object holding the wrong type. The JVM could not stop `raw.add(42)` because at runtime the list has no idea it is meant to hold strings. The failure appears later, at the cast the compiler inserted on `get`. This is the same delayed failure generics were designed to eliminate, and it comes back whenever raw types or unchecked casts are used.

### What erasure forbids

Because the type argument is not available at runtime, any operation that needs it is rejected:

| Not allowed | Why | Workaround |
|---|---|---|
| `new T()` | The JVM does not know which class to construct | Pass a `Supplier<T>` or `Class<T>` |
| `new T[10]`, `new List<String>[10]` | Arrays check element types at runtime and need the real type | Use `List<T>`, or `(T[]) new Object[n]` internally with care |
| `obj instanceof List<String>` | No element type to check | `instanceof List<?>` |
| `List<String>.class` | Only one `Class` object exists, `List.class` | Use `List.class` or a type token |
| `static T field` | One static field shared by all parameterisations | Make it non-static or non-generic |
| `class MyEx<T> extends Exception` | `catch` is a runtime type test and cannot distinguish `MyEx<A>` from `MyEx<B>` | Use a non-generic exception with a field |
| Overloads `f(List<String>)` and `f(List<Integer>)` | Both erase to `f(List)`, the same signature | Give them different names |
| `List<int>` | Erasure needs `Object`, and primitives are not objects | `List<Integer>`, or `IntStream`/`int[]` |

Since Java 16, `instanceof` with a generic type *is* allowed when the compiler can prove it safe, for example `if (collection instanceof List<String> l)` where `collection` is declared as `Collection<String>`. Only the check the compiler cannot verify is rejected.

A **reifiable type** is one whose full type information is available at runtime: primitives, non-generic classes, raw types, arrays of reifiable types, and generic types with only unbounded wildcards such as `List<?>`. Exactly these may be used in `instanceof` and array creation without restrictions.

### Type tokens: getting the type back

When code genuinely needs the type at runtime, the convention is to pass it explicitly as a `Class<T>` object, called a **type token**:

```java title="Main.java"
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class Main {
    static <T> List<T> filterByType(List<?> items, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Object o : items) {
            if (type.isInstance(o)) out.add(type.cast(o)); // checked at runtime
        }
        return out;
    }

    static <T> List<T> makeN(int n, Supplier<T> factory) {
        List<T> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(factory.get()); // instead of new T()
        return out;
    }

    public static void main(String[] args) {
        List<Object> mixed = List.of("a", 1, "b", 2.5);
        List<String> strings = filterByType(mixed, String.class);
        System.out.println(strings);
        System.out.println(makeN(2, StringBuilder::new).size());
    }
}
```

```output
[a, b]
2
```

This is why libraries ask for a class argument: Jackson's `mapper.readValue(json, Order.class)`, JPA's `entityManager.find(Order.class, id)`. For fully parameterised types such as `List<Order>`, `Class` is not enough, and libraries use a trick: a generic *superclass* type is recorded in the class file, so an anonymous subclass `new TypeReference<List<Order>>() {}` lets Jackson read `List<Order>` back with reflection. Erasure removes type arguments from objects and method bodies, but declarations (fields, method signatures, superclasses) keep their generic signatures as metadata.

### Bridge methods

Erasure can break overriding. Suppose `class Name implements Comparable<Name>` defines `compareTo(Name other)`. After erasure, the interface method is `compareTo(Object)`, which `compareTo(Name)` does not override. The compiler fixes this by generating a synthetic **bridge method** in `Name`: `compareTo(Object o) { return compareTo((Name) o); }`. You never write it, but it appears in stack traces and reflection output, and it is why `Collections.max` declares `T extends Object & Comparable<? super T>`: the first bound determines the erasure, and `Object` keeps the method's erased return type identical to its pre-generics version for binary compatibility.

### Erasure versus reification

C# took the other path: its generics are **reified**, so `List<int>` and `List<string>` are distinct runtime types, and `new T()` works with a constraint. Java's choice bought complete backward compatibility at the cost of these restrictions. Project Valhalla is an ongoing OpenJDK effort to allow generics over primitive-like value types; it has not shipped in Java 21, so the restrictions above all apply.

## How it works internally

The life of a generic call, `String s = names.get(0);` where `names` is a `List<String>`:

1. **Type checking.** The compiler substitutes `String` for `E` in `E get(int)` and confirms the result can be assigned to `String`.
2. **Erasure.** The call compiles to an invocation of `List.get(int)` returning `Object`. The bytecode is `invokeinterface java/util/List.get:(I)Ljava/lang/Object;`.
3. **Cast insertion.** The compiler emits `checkcast java/lang/String` after the call.
4. **Runtime.** The JVM performs the `checkcast`. For code that compiled without unchecked warnings it always succeeds, and the JIT compiler can often remove it.

Generic code therefore has the same speed as hand-written casting code. The real runtime cost is elsewhere: because type arguments must be objects, `List<Integer>` stores boxed `Integer` objects, each a separate heap allocation, rather than packed `int` values. For large numeric data, `int[]` or `IntStream` can be many times faster.

## In real systems

- **Repositories and services.** Spring Data's `interface OrderRepository extends JpaRepository<Order, Long>` gives you `Optional<Order> findById(Long id)` and `List<Order> findAll()` fully typed, generated from a single generic implementation.
- **API response wrappers.** `ResponseEntity<OrderDto>`, `Page<OrderDto>`, `CompletableFuture<Invoice>`: the type argument documents and checks what flows through.
- **Functional pipelines.** `Stream<T>.map(Function<? super T, ? extends R>)` uses PECS in both positions, so a `Function<Object, Integer>` works on a `Stream<String>` and the result can be treated as a `Stream<Integer>`.
- **Deserialisation boundaries.** JSON libraries need type tokens because of erasure; mistakes here (deserialising to raw `List`) produce `LinkedHashMap` objects where you expected DTOs, and a `ClassCastException` later.

## Trade-offs and alternatives

Generics give compile-time safety, removal of casts, and APIs that document their own types. The costs are verbosity (especially wildcards), boxing for primitives, and erasure's limits on runtime type information. Alternatives are mostly worse: raw types (unsafe, legacy only), `Object` parameters with casts (the pre-2004 world), or code generation per type. Kotlin's `reified` type parameters on inline functions recover the type at compile time by inlining, which Java does not offer.

## Common mistakes

- **Using raw types.** `List list = new ArrayList();` disables all checking and produces "unchecked" warnings. Always supply type arguments; treat unchecked warnings as bugs to fix, and suppress one only with a comment explaining why the cast is safe.
- **Expecting `List<Object>` to accept a `List<String>`.** It does not, by invariance. Use `List<?>` or `List<? extends T>`.
- **Adding to a `? extends` list.** It is a producer; you can only read. If you need to add, the parameter should be `? super T` or `T`.
- **Expecting a specific type from a `? super` list.** Only `Object` is guaranteed.
- **Unchecked casts that hide bugs.** `(T) obj` compiles with a warning and checks nothing at runtime (it erases to a cast to the bound), so the failure surfaces somewhere else.
- **`List.of(1, 2.0)`** infers `List<Number & Comparable<...>>`, an intersection type, which may not be what you meant. Declare the target type explicitly when inference surprises you.

## Interview perspective

**"What is type erasure?"** The compiler checks generic types, then replaces type parameters with their bounds (or `Object`), inserts casts, and generates bridge methods; at runtime `List<String>` and `List<Integer>` are both `ArrayList`. Explain the motivation (backward compatibility with pre-Java-5 code) and give two consequences (no `new T()`, no `instanceof List<String>`).

**"Difference between `List<Object>` and `List<?>`?"** You can add anything to the first but it accepts only actual `List<Object>`s; the second accepts any list but you cannot add (except `null`).

**"Explain PECS."** Give the `copy(List<? super T> dest, List<? extends T> src)` example and reason from what each parameter does.

**"Bounded type parameter versus wildcard?"** A type parameter names the type so it can be reused (relating parameters or the return type); a wildcard is anonymous and single-use.

**"Why can't you create a generic array?"** Arrays enforce their element type at runtime (`ArrayStoreException`), which needs a reifiable element type; erasure would make the check impossible and silently unsafe.

## Practice

1. Write a generic `Stack<E>` class backed by an `ArrayList<E>` with `push`, `pop` (throwing `NoSuchElementException` when empty) and `peek`.
2. Write `static <T extends Comparable<? super T>> T minOf(List<? extends T> list)`. Explain why each wildcard is there, and test it with a list of a class that inherits `compareTo` from its parent.
3. Write `static <T> void addAll(Collection<? super T> target, T... items)`. Then try changing the parameter to `Collection<T>` and find a call that stops compiling.
4. Show heap pollution: write a method that takes a raw `List`, adds an `Integer`, and pass it a `List<String>`. Find the line where the exception is finally thrown.
5. Explain, without running it, why `static void f(List<String> a) {}` and `static void f(List<Integer> a) {}` cannot both exist in one class. Then confirm with the compiler message.

```quiz
Q: Which call compiles, given `static double sum(List<? extends Number> nums)`?
- [ ] Inside `sum`: `nums.add(5);`
- [x] `sum(List.of(1, 2, 3))` with a `List<Integer>`
- [ ] `sum(List.of("1", "2"))`
- [ ] Inside `sum`: `Integer first = nums.get(0);`
> `? extends Number` accepts lists of any `Number` subtype, so a `List<Integer>` is fine.
> Adding is forbidden because the real list might be a `List<Double>`, and reading yields only
> `Number`, not `Integer`. A `List<String>` is not a list of numbers at all.
```

```quiz
Q: Why does `obj instanceof List<String>` fail to compile when `obj` is declared as `Object`?
- [ ] `instanceof` cannot be used with interfaces
- [ ] It does compile, and returns true for any list
- [x] Erasure removes the element type, so the JVM has no way to check it
- [ ] Strings cannot be stored in lists
> At runtime every list is just an instance of its raw class, with no record of `String`.
> The compiler therefore rejects a check it cannot carry out. `instanceof List<?>` compiles
> because it asks only what the JVM can answer.
```

```quiz
Q: By PECS, what is the best parameter type for a method that adds `Integer` values to a caller-supplied list?
- [ ] `List<Integer>`
- [ ] `List<? extends Integer>`
- [x] `List<? super Integer>`
- [ ] `List<?>`
> The list consumes values, so it should be `? super Integer`, which accepts `List<Integer>`,
> `List<Number>` and `List<Object>`. `List<Integer>` works but rejects the other two. Neither
> `? extends Integer` nor `?` allows adding anything except `null`.
```

## Quick revision {#quick-revision}

- Generics move type errors from runtime (`ClassCastException`) to compile time; type arguments must be reference types.
- Generic class: `class Box<T>`; generic method: `static <T> T pick(...)`; diamond `new Box<>()` infers arguments.
- Bounded parameter `<T extends Comparable<T>>` lets the body call the bound's methods; multiple bounds `A & B`, class first.
- Generic types are invariant: `List<Integer>` is not a `List<Number>`. Arrays are covariant and check at runtime (`ArrayStoreException`).
- `? extends T`: read as `T`, add only `null` (producer). `? super T`: add `T`, read as `Object` (consumer). `?`: any type, read `Object`.
- PECS: Producer Extends, Consumer Super; e.g. `copy(List<? super T> dest, List<? extends T> src)`.
- Erasure: type params replaced by first bound or `Object`, casts inserted, bridge methods generated; `List<String>.getClass() == List<Integer>.getClass()`.
- Forbidden by erasure: `new T()`, generic array creation, `instanceof List<String>` (unless provably safe, Java 16+), generic exception classes, overloads differing only in type arguments.
- Raw types and unchecked casts cause heap pollution; failure shows up later at an inserted cast.
- Need the type at runtime: pass `Class<T>` (type token) or `Supplier<T>`.

## Key takeaways {#key-takeaways}

- Generics let one implementation serve many types while the compiler checks every use.
- Invariance is what keeps generic collections safe; wildcards relax it deliberately, and PECS tells you which way.
- Use wildcards in parameters of reusable APIs, plain type parameters when you need to name and reuse the type, and neither in return types.
- Type erasure makes generics a compile-time feature; any operation that needs the type argument at runtime is impossible without passing it in explicitly.
- Unchecked warnings are the compiler telling you its safety guarantee no longer holds.
- Generics underpin [[c1-list-set-map]] and the rest of the Collections Framework, which is the natural next step.
