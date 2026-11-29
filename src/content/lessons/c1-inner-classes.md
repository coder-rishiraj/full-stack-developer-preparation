---
summary: Java lets you declare a class inside another class, or even inside a method. You will learn the four kinds of nested class — static nested, inner, local and anonymous — what each one can access, what the compiler and JVM actually create, and how to choose between them and lambdas.
difficulty: intermediate
minutes: 45
objectives:
  - Distinguish static nested, inner, local and anonymous classes and state what each can access
  - Explain how an inner class holds a hidden reference to its outer instance and the memory leaks this can cause
  - Write a static nested builder and explain why static should be the default for nested classes
  - Write anonymous classes and compare their scoping of this and captured variables with lambdas
  - Predict the class files the compiler produces for nested types
---

## Introduction

Some classes only make sense in the context of another class. A `Map.Entry` exists to describe one entry of a `Map`. A `Builder` exists to construct one particular class. A small `Comparator` is written once, for one call to `sort`. Making each of these a separate top-level file would scatter related code and expose helpers that nobody else should use.

Java's answer is the **nested class**: a class declared inside another class (or interface, enum or record). Nesting does three useful things. It **groups** a helper with the only class that uses it. It **encapsulates**: a nested class can be `private`, invisible outside its enclosing class. And it gives **access**: code in a nested class can read the enclosing class's private members, and vice versa.

There are four kinds, and the differences between them matter for correctness and memory:

| Kind | Declared | Has an outer instance? | Typical use |
|---|---|---|---|
| **Static nested class** | In a class body, with `static` | No | Builders, `Map.Entry`-style helpers, grouping |
| **Inner class** (non-static member) | In a class body, without `static` | Yes | Iterators and views over the outer object's state |
| **Local class** | Inside a method or block, with a name | Yes, if declared in an instance method | A helper needed by one method, used more than once |
| **Anonymous class** | Inside an expression, no name | Yes, if created in an instance context | One-off implementations of an interface or class |

The Java Language Specification calls the last three together **inner classes**, because all of them can be tied to an instance of the enclosing class. This lesson teaches inner classes first, then [[c1-static-nested|static nested classes]] and [[c1-anonymous-classes|anonymous classes]] in their own sections.

## Before you start

- **Classes, objects and `this`** — see [[c1-classes]] and [[c1-this-keyword]].
- **Access modifiers** — see [[c1-access-modifiers]]; nested classes change who can see private members.
- **Interfaces** — see [[c1-interfaces]]; anonymous classes usually implement one.
- **Lambdas** — helpful for the comparison at the end; see [[c1-lambdas]].

## The intuition

A static nested class is like a separate building that happens to share a street address with its outer class: it is filed under the outer class's name (`Pizza.Builder`), and it has a key to the outer class's private rooms, but it lives on its own.

An inner class is more like a room inside a specific house. Every inner object is created *inside* one particular outer object and permanently carries a reference to it. That is what lets it read the outer object's fields directly — and also why it keeps the outer object alive for as long as the inner object lives.

## Inner classes

An **inner class** is a non-static class declared in the body of another class. Each instance is bound to an instance of the enclosing class, and can use that instance's fields and methods, including private ones, without qualification.

```java title="Inner.java"
import java.util.*;

public class Inner {
    static class Counter {
        private int count;
        private final String name;

        Counter(String name) { this.name = name; }

        class Clicker {
            private final String name = "clicker";
            void click() {
                count++;
                System.out.println(name + " -> " + Counter.this.name + " = " + count);
            }
        }

        Clicker newClicker() { return new Clicker(); }
    }

    public static void main(String[] args) {
        Counter c = new Counter("visits");
        Counter.Clicker a = c.newClicker();
        Counter.Clicker b = c.new Clicker();
        a.click();
        b.click();
        System.out.println("total " + c.count);
    }
}
```

```output
clicker -> visits = 1
clicker -> visits = 2
total 2
```

Three things happen here that are specific to inner classes.

**Creating an inner object needs an outer object.** Inside `Counter`, `new Clicker()` implicitly uses `this` as the outer instance. From outside, you must name the outer instance explicitly with the unusual syntax `c.new Clicker()`. Writing `new Counter.Clicker()` in `main` would not compile: there is no `Counter` for it to belong to.

**Both clickers share the same counter.** `count++` inside `Clicker` modifies the `count` field of the `Counter` that created it. Two clickers made from the same counter increment the same number, which is why the total is 2.

**`Outer.this` resolves name clashes.** `Clicker` declares its own `name` field, which **shadows** the outer one. A bare `name` means the clicker's field; `Counter.this.name` reaches the enclosing instance's field.

### How it works internally

The JVM has no concept of inner classes; the compiler translates them into ordinary classes. `Counter.Clicker` becomes a class file named `Inner$Counter$Clicker.class`. To give it access to its outer instance, the compiler:

1. adds a hidden final field to `Clicker`, conventionally named `this$0`, of type `Counter`;
2. adds a hidden first parameter to every `Clicker` constructor, and stores it in `this$0`;
3. rewrites `count++` as `this$0.count++`.

So `c.new Clicker()` is really `new Clicker(c)`, with a null check on `c`. Before Java 11, reading the outer class's private `count` also required compiler-generated accessor methods (`access$008`-style names), because the JVM saw two unrelated classes. Since Java 11, **nestmates** (JEP 181) let the JVM know the classes belong together, so private access is direct.

```mermaid title="An inner object holds its outer object"
flowchart LR
  A["Clicker a"] -->|"this$0"| C["Counter c (count, name)"]
  B["Clicker b"] -->|"this$0"| C
  M["main's variable c"] --> C
```

That hidden reference has a cost. **As long as any inner object is reachable, its outer object is reachable too**, so the garbage collector cannot free it. If an inner object is stored somewhere long-lived — a static cache, a listener registry, a thread pool queue — the outer object (and everything *it* references) leaks with it. The classic Android bug is an inner `Handler` or listener keeping a whole `Activity` alive after the screen closed. JDK 18 and later javac omits the `this$0` field when the inner class never uses its outer instance, but code should not rely on that; if you do not need the outer instance, declare the class `static`.

Since Java 16, inner classes may declare `static` members (previously only compile-time constants were allowed). They still cannot be instantiated without an outer instance.

### When to use an inner class

Use an inner class when the helper genuinely operates on the state of a particular outer object. The best-known example is an iterator:

```java title="Bag.java"
import java.util.Iterator;

public class Bag<T> implements Iterable<T> {
    private final Object[] items = new Object[16];
    private int size;

    public Iterator<T> iterator() { return new BagIterator(); }

    private class BagIterator implements Iterator<T> {
        private int i = 0;
        public boolean hasNext() { return i < size; }        // reads Bag.this.size
        @SuppressWarnings("unchecked")
        public T next() { return (T) items[i++]; }          // reads Bag.this.items
    }
}
```

`ArrayList`'s own iterator (`ArrayList.Itr`) is a private inner class for exactly this reason. Views such as `HashMap.keySet()` are inner classes too.

## Local classes

A **local class** is a named class declared inside a method or block. It is visible only within that block, and it can use the block's local variables provided they are **effectively final** (never reassigned after initialisation).

```java title="Local.java"
import java.util.*;

public class Local {
    static List<String> longWords(List<String> words, int min) {
        class LengthFilter {
            boolean keep(String w) { return w.length() >= min; }
        }
        LengthFilter f = new LengthFilter();
        List<String> out = new ArrayList<>();
        for (String w : words) if (f.keep(w)) out.add(w);
        return out;
    }

    public static void main(String[] args) {
        System.out.println(longWords(List.of("a", "tree", "is", "green"), 4));
    }
}
```

```output
[tree, green]
```

`LengthFilter` reads the parameter `min`. The compiler implements this **capture** by copying `min`'s value into a hidden field of `LengthFilter` when the object is created (the class file is named `Local$1LengthFilter.class`). Because it is a copy, Java requires the variable to be effectively final: if you could reassign `min` after the copy was made, the method and the object would disagree about its value. Adding `min++` anywhere in the method makes the reference inside `LengthFilter` a compile error.

Local classes are rare in modern code; a lambda or a private method usually reads better. They remain useful when a helper needs several methods or its own state and is meaningful only inside one method.

## Static Nested Classes {#c1-static-nested}

A **static nested class** is a class declared inside another class with the `static` modifier. It is *not* tied to any instance of the outer class: it is an ordinary class that happens to be named and scoped inside another. It is the most common and safest kind of nested class.

What "static" means here is often misunderstood. It does **not** mean the class has only static members, or that there is one shared instance. You can create as many instances of a static nested class as you like, each with its own instance fields. It means only that instances have **no hidden reference to an outer object**.

Because there is no outer instance, a static nested class cannot read the outer class's *instance* fields directly — there is no object to read them from. It can still access the outer class's **private static members**, and private instance members of any outer object it is given a reference to. In the other direction, the outer class can access the nested class's private members.

### Example: the builder pattern

The most famous use is the **builder**, which constructs an object with many optional settings without a long, error-prone constructor:

```java title="Nested.java"
public class Nested {
    static final class Pizza {
        private final String size;
        private final boolean cheese;
        private final boolean olives;

        private Pizza(Builder b) {
            size = b.size;
            cheese = b.cheese;
            olives = b.olives;
        }

        @Override public String toString() {
            return size + (cheese ? " +cheese" : "") + (olives ? " +olives" : "");
        }

        static final class Builder {
            private final String size;
            private boolean cheese;
            private boolean olives;

            Builder(String size) { this.size = size; }
            Builder cheese() { cheese = true; return this; }
            Builder olives() { olives = true; return this; }
            Pizza build() { return new Pizza(this); }
        }
    }

    public static void main(String[] args) {
        Pizza p = new Pizza.Builder("large").cheese().olives().build();
        System.out.println(p);
        System.out.println(new Pizza.Builder("small").build());
    }
}
```

```output
large +cheese +olives
small
```

Follow the flow. `new Pizza.Builder("large")` creates a builder; no `Pizza` exists yet, and none is needed, which is exactly why `Builder` must be static. Each setter changes the builder and returns it, enabling chaining. `build()` calls `Pizza`'s **private** constructor — allowed because nested and enclosing classes can see each other's private members — and the constructor copies the builder's fields into the immutable pizza. The private constructor means the builder is the only way to make a `Pizza`.

### Other common uses

- **Entry and node types inside data structures.** `HashMap.Node`, `LinkedList.Node` and `Map.Entry` implementations are static nested classes: each node needs its own fields, not a link back to the map.
- **Grouping related types.** Records, enums and interfaces declared inside a class are **implicitly static** (`record`, `enum` and `interface` members can never be inner). `Shapes.Circle` in [[c1-records]] is an example.
- **Private helpers.** A `private static class` is invisible outside the file but keeps the top-level namespace clean.
- **Lazy holder singleton.** A static nested `Holder` class with a `static final INSTANCE` field is initialised only on first access, thread-safely, because class initialisation is lazy and synchronised by the JVM.

### Static by default

Joshua Bloch's guidance in *Effective Java* sums up the rule: **if a member class does not need access to an enclosing instance, always make it static.** An unnecessary inner class costs an extra reference per object, makes construction awkward (`outer.new Inner()`), prevents creating the helper without an outer object, and risks the memory leak described above. Many static analysis tools (for example SpotBugs' `SIC_INNER_SHOULD_BE_STATIC`) flag it.

| | Static nested | Inner |
|---|---|---|
| Hidden outer reference | No | Yes (`this$0`) |
| Create from outside | `new Outer.Nested()` | `outerObj.new Inner()` |
| Access outer instance fields | Only through an explicit reference | Directly |
| Access outer private statics | Yes | Yes |
| Leak risk | None from nesting | Keeps outer object alive |

## Anonymous Classes {#c1-anonymous-classes}

An **anonymous class** is a class without a name, declared and instantiated in a single expression. You write `new`, a supertype (an interface or a class), constructor arguments if the supertype is a class, and then a class body. The result is one object of a brand-new class that implements the interface or extends the class.

Before lambdas arrived in Java 8, anonymous classes were the standard way to pass behaviour: comparators, event listeners, `Runnable` tasks. They remain necessary whenever a lambda cannot do the job.

```java title="Anon.java"
import java.util.*;

public class Anon {
    interface Greeter { String greet(String who); }

    String label = "outer";

    void demo() {
        Greeter anon = new Greeter() {
            String label = "anon";
            @Override public String greet(String who) {
                return "Hi " + who + " from " + this.label + " in " + Anon.this.label;
            }
        };
        Greeter lambda = who -> "Hi " + who + " from " + this.label;
        System.out.println(anon.greet("Ada"));
        System.out.println(lambda.greet("Ada"));
        System.out.println(anon.getClass().getName());
        System.out.println(anon.getClass().isAnonymousClass());
    }

    public static void main(String[] args) {
        new Anon().demo();

        List<String> words = new ArrayList<>(List.of("pear", "fig", "banana"));
        int minLen = 4;
        words.sort(new Comparator<String>() {
            @Override public int compare(String a, String b) {
                return Integer.compare(a.length(), b.length());
            }
        });
        System.out.println(words);

        Iterator<Integer> evens = new Iterator<>() {
            private int next = 0;
            @Override public boolean hasNext() { return next <= 6; }
            @Override public Integer next() { int v = next; next += 2; return v; }
        };
        while (evens.hasNext()) System.out.print(evens.next() + " ");
        System.out.println();

        Runnable r = new Runnable() {
            public void run() { System.out.println("min length " + minLen); }
        };
        r.run();
    }
}
```

```output
Hi Ada from anon in outer
Hi Ada from outer
Anon$1
true
[fig, pear, banana]
0 2 4 6 
min length 4
```

### What the example shows

**`this` means different things.** Inside the anonymous class, `this` is the anonymous object, so `this.label` is `"anon"`; `Anon.this.label` reaches the enclosing object. Inside the lambda, `this` is the enclosing `Anon` instance, because a lambda does not create a new scope for `this`. This is the single most important behavioural difference between the two.

**The compiler names the class for you.** The first anonymous class in `Anon` is compiled to `Anon$1.class`, the next to `Anon$2.class`, and so on, in order of appearance. You will see these names in stack traces and heap dumps.

**Anonymous classes can hold state.** The `Iterator` keeps a `next` field between calls. A lambda cannot have fields; this is one of the cases where an anonymous class is the right tool. The `new Iterator<>()` form with a diamond is allowed since Java 9.

**Capture works like local classes.** The `Runnable` reads `minLen`, which must be effectively final; its value is copied into the anonymous object.

**An anonymous object created in an instance method keeps the enclosing instance alive.** The `Greeter` in `demo` holds a reference to its `Anon` object (it uses `Anon.this`). The anonymous classes in the static `main` have no enclosing instance at all.

### Rules and limits

- An anonymous class can extend **one** class or implement **one** interface, never both, and never several interfaces.
- It cannot declare a constructor (it has no name). Pass arguments to the superclass constructor in the `new` expression, and use an **instance initialiser block** (`{ ... }`) inside the body for extra setup.
- Methods you add beyond the supertype's are only callable through a `var` variable, because the class has no name to declare a variable with. `var x = new Object() { int hello() { return 1; } }; x.hello();` works since Java 10.
- Enum constants with bodies (see [[c1-enums]]) are anonymous classes that extend the enum.

### Anonymous class or lambda?

| Situation | Use |
|---|---|
| Implementing a **functional interface** (one abstract method) with no state | Lambda or method reference |
| Need fields or several methods | Anonymous class (or a named class) |
| Extending an **abstract class** or concrete class | Anonymous class — lambdas only target interfaces |
| Need `this` to refer to the implementation itself (for example, to unregister a listener from inside it) | Anonymous class |
| Implementation is long or reused | Named (usually static nested) class |

Lambdas are also cheaper: they do not produce a class file per lambda at compile time; the JVM links them at runtime through `invokedynamic` and `LambdaMetafactory`, and a lambda that captures nothing can be reused as a single instance. Each evaluation of an anonymous class expression always creates a new object. See [[c1-lambdas]] and [[c1-functional-interfaces]].

> [!WARNING] Double-brace initialisation
> `new HashMap<>() {{ put("a", 1); }}` creates an anonymous subclass of `HashMap` with an instance initialiser. It looks clever, but it makes a new class per use, captures the enclosing instance when written in an instance method (a leak risk if the map is stored), and breaks `getClass()`-based equality and serialisation. Use `Map.of("a", 1)` instead.

## In real systems

- **Static nested builders and DTOs** appear throughout Spring, Jackson and gRPC-generated code (`Request.newBuilder()` returns a static nested `Builder`).
- **Collections** use private inner classes for iterators and views, and static nested classes for nodes.
- **Callbacks and listeners** in older Swing or Android code are anonymous classes; modern code uses lambdas where possible.
- **Tests** often use anonymous subclasses to override one method of a collaborator, although mocking libraries mostly replace this.
- **Leak hunting.** When a heap dump shows a large object kept alive by a `$1` or `this$0` reference, an anonymous or inner class registered somewhere long-lived is the usual culprit.

## Common mistakes

> [!MISTAKE] Inner class where a static nested class was meant
> Forgetting `static` on a helper class compiles fine, then forces `outer.new Helper()` and silently keeps outer objects alive. Make nested classes static unless they need the outer instance.

**Trying to modify a captured local variable.** `int count = 0; list.forEach(new Consumer<>() { public void accept(String s) { count++; } });` does not compile. Use a field, an `AtomicInteger`, or restructure the loop.

**Expecting `this` in an anonymous class to mean the outer object.** Use `Outer.this` explicitly, or switch to a lambda.

**Instantiating an inner class from a static method** with `new Inner()`. There is no `this` to bind to. Either make the class static or create it through an outer instance.

**Registering anonymous listeners and never removing them.** Because the class is unnamed and the listener holds the outer object, it is easy to lose the reference needed to unregister it. Keep the listener in a field.

## Interview perspective

**"What is the difference between a static nested class and an inner class?"** An inner class instance holds a reference to an outer instance and can use its fields directly; a static nested class does not. Follow with the consequences: creation syntax, memory leaks, and the default-to-static rule.

**"Why must captured variables be effectively final?"** The value is copied into the nested object; allowing reassignment would make the two copies diverge.

**"Anonymous class vs lambda?"** `this` scoping, state, abstract classes, multiple methods, one class file per anonymous class vs `invokedynamic` linking for lambdas.

**Follow-up: "How does an inner class access the outer's private fields?"** Through the hidden `this$0` field; since Java 11 the JVM's nestmate mechanism allows the private access directly (previously synthetic accessor methods were generated).

```quiz
Q: Why does a builder class need to be a static nested class rather than an inner class?
- [ ] Static classes are faster to instantiate
- [x] An inner class needs an existing outer instance, but a builder runs before the outer object exists
- [ ] Inner classes cannot call private constructors
> An inner class can only be created through an outer object (`outer.new Inner()`), and the whole point of a builder is to produce the first outer object. Inner and nested classes can both call the outer class's private constructor, so that is not the reason.
```

```quiz
Q: Inside an anonymous `Runnable` created in an instance method of class `Job`, what does `this` refer to?
- [ ] The `Job` instance
- [x] The anonymous `Runnable` object
- [ ] Nothing — `this` is not allowed in anonymous classes
> An anonymous class is a class, so `this` is its own instance. Use `Job.this` for the enclosing object. In a lambda, by contrast, `this` would be the `Job` instance.
```

```quiz
Q: Which statement about a static nested class is true?
- [ ] It can have only one instance
- [ ] It can contain only static members
- [x] Its instances have no hidden reference to an instance of the enclosing class
> `static` on a nested class only removes the link to an enclosing instance. It can have any number of instances with ordinary instance fields.
```

## Practice

1. Write a `LinkedStack<T>` with a private static nested `Node<T>` and a private inner `Iterator`. Explain why each one has the modifier it has.
2. Take a class with an inner `Listener` registered in a static list, and show in a short program that the outer object cannot be garbage collected while registered. Fix it by making the class static and passing only what it needs.
3. Rewrite three anonymous classes from older code (a `Comparator`, a `Runnable`, a `Callable`) as lambdas. Find one case where the conversion changes behaviour because of `this`.
4. Write an anonymous subclass of an abstract class `Shape` with a constructor argument and an instance initialiser block, and print the class name the compiler gave it.

## Quick revision {#quick-revision}

- Four kinds: static nested, inner (member), local, anonymous. The last three are "inner classes" and may capture an outer instance.
- Inner class: hidden `this$0` field and constructor parameter; create with `outer.new Inner()`; `Outer.this.x` for shadowed names; keeps the outer object alive.
- Static nested: no outer reference; create with `new Outer.Nested()`; may access outer private statics; nested records, enums and interfaces are implicitly static.
- Default to `static` unless the outer instance is needed (builders, nodes, entries).
- Local and anonymous classes capture effectively final locals by copying.
- Anonymous class: `new Type(args) { body }`; one supertype; no constructor (use initialiser block); compiled to `Outer$1`, `Outer$2`.
- `this` in an anonymous class is the anonymous object; in a lambda it is the enclosing instance.
- Prefer lambdas for stateless functional interfaces; anonymous classes for state, abstract classes or self-reference.
- Java 11 nestmates: private access between nested classes is direct. Java 16: inner classes may declare static members.
- Avoid double-brace initialisation.

## Key takeaways {#key-takeaways}

- Nesting groups a helper with the class it serves and lets the two share private access.
- The real difference between kinds is whether the nested object is tied to an outer object.
- That tie gives inner classes direct access to outer state and also makes them a memory-leak risk.
- Make member classes static unless they truly need the enclosing instance.
- Anonymous classes are one-off implementations; lambdas replace them for functional interfaces but not for stateful or class-extending cases.
- Captured local variables must be effectively final because the nested object holds a copy.
