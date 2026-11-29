---
summary: Annotations attach structured metadata to code that the compiler, build tools and frameworks can read. You will learn how to use the built-in annotations, how to define your own with retention and target policies, and how frameworks such as Spring and JUnit turn annotations into behaviour through reflection and annotation processing.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what an annotation is and who reads it (compiler, annotation processor, runtime framework)
  - Use @Override, @Deprecated, @SuppressWarnings, @FunctionalInterface and @SafeVarargs correctly
  - Define a custom annotation with elements, defaults, @Retention and @Target
  - Read annotations at runtime with reflection and build a small annotation-driven feature
  - Choose the right retention policy and recognise common annotation pitfalls
---

## Introduction

Look at a typical Spring Boot class:

```java title="OrderController.java (Spring Boot 3)"
@RestController
@RequestMapping("/orders")
public class OrderController {
    @GetMapping("/{id}")
    public OrderDto get(@PathVariable long id) { ... }
}
```

None of the words starting with `@` change what the Java code computes. `get` would return the same thing without them. Yet together they cause Spring to create this object at startup, route `GET /orders/42` to the method, convert `"42"` from the URL into a `long`, and serialise the result to JSON. The behaviour comes from code elsewhere that **reads** these markers.

Those markers are **annotations**: structured metadata attached to declarations (classes, methods, fields, parameters and more). An annotation says something *about* the code: "this method overrides a parent method", "this field maps to a database column", "run this method as a test". Introduced in Java 5, annotations replaced large XML configuration files and naming conventions (such as JUnit 3's rule that test methods start with `test`) with information that lives right next to the code it describes.

There are three kinds of reader, and knowing which one reads a given annotation explains almost everything about how it behaves:

1. **The compiler** reads annotations such as `@Override` and reports errors or warnings.
2. **Annotation processors** are plugins that run inside `javac` and can generate new source files (Lombok, MapStruct, Dagger, record builders).
3. **Frameworks at runtime** use reflection to find annotated classes and methods and act on them (Spring, JUnit, Hibernate, Jackson).

## Before you start

- **Interfaces** — an annotation type is declared with `@interface` and behaves like a special interface. See [[c1-interfaces]].
- **Inheritance and overriding** — needed for `@Override` and `@Inherited`. See [[c1-inheritance]] and [[c1-overload-vs-override]].
- **Enums** — annotation elements are often enum-typed, and `RetentionPolicy` and `ElementType` are enums. See [[c1-enums]].

## The intuition

Annotations are like sticky notes on the pages of a manuscript. The notes do not change the text. But different readers act on them: the copy editor (the compiler) checks the note "this quote must match chapter 2"; the typesetter (an annotation processor) sees "insert table of contents here" and generates pages; the publisher's assistant (a runtime framework) collects every note saying "include in the press kit".

The analogy also explains **retention**: some notes are removed before printing (the copy editor's notes), some stay in the printer's files but not the final book, and some are printed into the book so anyone can read them later. Java annotations have exactly those three lifetimes.

## Built-in Annotations {#c1-builtin-annotations}

The `java.lang` package defines a handful of annotations that every Java developer uses. They are read by the compiler, and their purpose is to turn silent mistakes into compile errors or to control warnings.

### @Override

`@Override` on a method tells the compiler "this method is meant to override or implement a method from a supertype". If it does not — because of a typo, a wrong parameter type, or a parent method that was renamed — compilation fails. Without the annotation, the mistake compiles fine and quietly creates a new, unrelated method.

```java title="Main.java"
import java.util.HashSet;
import java.util.Set;

public class Main {
    static class Point {
        final int x, y;
        Point(int x, int y) { this.x = x; this.y = y; }

        // Bug: the parameter should be Object. This OVERLOADS equals, it does not override it.
        // Adding @Override here would turn the bug into a compile error.
        public boolean equals(Point other) {
            return other != null && x == other.x && y == other.y;
        }

        @Override
        public int hashCode() { return 31 * x + y; }
    }

    public static void main(String[] args) {
        Set<Point> set = new HashSet<>();
        set.add(new Point(1, 2));
        set.add(new Point(1, 2));
        System.out.println(set.size()); // HashSet calls equals(Object), the inherited one
    }
}
```

```output
2
```

`HashSet` calls `equals(Object)`, which `Point` never overrode, so the inherited identity comparison runs and the "duplicate" is kept. Writing `@Override` on `equals(Point other)` produces the error "method does not override or implement a method from a supertype", catching the bug immediately. Use `@Override` on every overriding method, including interface implementations (allowed since Java 6). See [[c1-equals]] for the full `equals` contract.

### @Deprecated

`@Deprecated` marks an API that should no longer be used. Code that uses it compiles but gets a warning. Since Java 9 it has two elements: `since` (the version in which it was deprecated) and `forRemoval` (if `true`, the API is expected to be deleted, and the warning is stronger, a "removal" warning that is on by default).

```java title="Fragment from a library class"
/**
 * @deprecated use {@link #findById(long)}, which returns an Optional.
 */
@Deprecated(since = "2.3", forRemoval = true)
public Order find(long id) { return findById(id).orElse(null); }
```

Pair the annotation with the Javadoc `@deprecated` tag. The annotation is the machine-readable part; the Javadoc tag is where you tell humans what to use instead. The JDK itself uses this: `Thread.stop()` is deprecated for removal, and `new Integer(5)` has been deprecated for removal since Java 16 in favour of `Integer.valueOf(5)`.

### @SuppressWarnings

`@SuppressWarnings("...")` tells the compiler not to emit certain warnings inside the annotated declaration. Common values are `"unchecked"` (unchecked generic casts, see [[c1-type-erasure]]), `"rawtypes"`, `"deprecation"`, `"removal"`, `"serial"` and `"finally"`. The strings other than `unchecked` and `deprecation` are compiler-specific, though `javac` and the major IDEs agree on the common ones.

Apply it to the **smallest possible scope** — a single local variable declaration if you can, not a whole class — and add a comment explaining why the warning is a false alarm. A suppression on a class hides future warnings that may be real.

### @FunctionalInterface

`@FunctionalInterface` (Java 8) on an interface asks the compiler to verify that the interface has **exactly one abstract method**, which is what makes it usable as a lambda target. Default and static methods do not count, and neither do abstract methods that match public methods of `Object` (such as `equals`). The annotation is optional: any single-abstract-method interface works with lambdas. Its value is protecting the contract — if someone later adds a second abstract method, the interface stops compiling instead of breaking every lambda that uses it. See [[c1-functional-interfaces]].

### @SafeVarargs

A **varargs** method with a generic parameter type, such as `static <T> List<T> listOf(T... items)`, makes the compiler warn about possible heap pollution at every call site, because the varargs array is created with an erased element type. If the method only reads from the array and never stores it or exposes it, it is safe, and `@SafeVarargs` on the method declaration suppresses those warnings for all callers. It is allowed only on methods that cannot be overridden: `static`, `final`, constructors, and (since Java 9) `private` instance methods. The JDK uses it on `List.of(E...)` and `Arrays.asList`. See [[c1-varargs]].

### Annotations about annotations

`java.lang.annotation` defines **meta-annotations**, used when declaring your own annotations: `@Retention`, `@Target`, `@Documented`, `@Inherited` and `@Repeatable`. They are explained in the next section.

| Annotation | Read by | Purpose |
|---|---|---|
| `@Override` | Compiler | Error if the method does not override anything |
| `@Deprecated(since, forRemoval)` | Compiler, tools | Warn on use of an outdated API |
| `@SuppressWarnings("...")` | Compiler | Silence named warnings in a scope |
| `@FunctionalInterface` | Compiler | Error unless exactly one abstract method |
| `@SafeVarargs` | Compiler | Assert a generic varargs method is safe; silence caller warnings |

> [!INTERVIEW] What does @Override actually do at runtime?
> Nothing. It has `SOURCE` retention, so it is discarded by the compiler and does not appear in the class file. Its whole value is the compile-time check.

## Defining your own annotation

An annotation type is declared with `@interface`. Its methods are called **elements**; each declares a value the user supplies, optionally with a `default`.

```java title="Audit.java"
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)    // keep it in the class file AND visible to reflection
@Target(ElementType.METHOD)            // only allowed on methods
public @interface Audit {
    String value();                    // required: the action name
    Level level() default Level.INFO;  // optional, with a default
    String[] tags() default {};

    enum Level { INFO, WARN }
}
```

Usage looks like `@Audit(value = "refund", level = Audit.Level.WARN)`. Two shortcuts: if the only element you set is named `value`, you may omit the name, `@Audit("refund")`; and a single-element array can be written without braces, `tags = "money"`. An annotation with no elements is a **marker annotation**, like `@Override`.

Element types are restricted to: primitives, `String`, `Class` (or `Class<? extends X>`), enums, other annotation types, and one-dimensional arrays of those. Values must be **compile-time constants**; `null` is never allowed as a value or a default. These limits exist because the values are stored in the class file's constant pool.

### @Retention: how long the annotation lives

| `RetentionPolicy` | In the class file? | Visible to reflection? | Typical use |
|---|---|---|---|
| `SOURCE` | No | No | Compiler checks and source processors: `@Override`, `@SuppressWarnings`, Lombok's `@Getter` |
| `CLASS` (the default) | Yes | No | Bytecode tools that read class files directly |
| `RUNTIME` | Yes | Yes | Frameworks that use reflection: `@Test`, `@Component`, `@Entity`, `@Deprecated` |

Forgetting `@Retention(RUNTIME)` is the most common custom-annotation bug: the default is `CLASS`, so the annotation compiles and appears in the bytecode, but `method.getAnnotation(Audit.class)` returns `null` and the framework silently ignores it.

### @Target: where it may be used

`@Target` lists the `ElementType`s where the annotation is allowed: `TYPE` (classes, interfaces, enums, records), `METHOD`, `FIELD`, `PARAMETER`, `CONSTRUCTOR`, `LOCAL_VARIABLE`, `ANNOTATION_TYPE`, `PACKAGE`, `RECORD_COMPONENT` (Java 16), and the two Java 8 **type annotation** targets `TYPE_PARAMETER` and `TYPE_USE`. `TYPE_USE` allows an annotation anywhere a type is written, such as `List<@NonNull String>` or `(@NonNull Object) x`; checkers such as the Checker Framework use this for nullness analysis. Without `@Target`, an annotation may be applied to almost any declaration, which invites misuse.

### @Inherited, @Repeatable, @Documented

- **`@Inherited`**: if a class is annotated, its subclasses are treated as annotated too when queried with `getAnnotation`. It works **only for class annotations**, not for methods, fields or interfaces. An annotation on an overridden method is not inherited by the override, whatever the meta-annotations say.
- **`@Repeatable(Container.class)`** (Java 8): allows the same annotation several times on one element, such as `@Schedule("mon") @Schedule("fri")`. The compiler wraps them in a container annotation whose `value()` is an array; read them with `getAnnotationsByType`.
- **`@Documented`**: include the annotation in generated Javadoc.

## Reading annotations at runtime

Here is a complete program that defines an annotation and acts on it with reflection — a miniature of what JUnit and Spring do.

```java title="Main.java"
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;

public class Main {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Check {
        String value();
        int priority() default 5;
    }

    static class HealthChecks {
        @Check(value = "database", priority = 1)
        public boolean db() { return true; }

        @Check("disk")
        public boolean disk() { return false; }

        public boolean helper() { return true; } // not annotated: ignored
    }

    public static void main(String[] args) throws Exception {
        HealthChecks target = new HealthChecks();
        Method[] methods = HealthChecks.class.getDeclaredMethods();
        // getDeclaredMethods() has no guaranteed order, so sort explicitly
        Arrays.sort(methods, Comparator.comparing(Method::getName));

        for (Method m : methods) {
            Check check = m.getAnnotation(Check.class);
            if (check == null) continue;
            boolean ok = (boolean) m.invoke(target);
            System.out.println(check.value() + " (priority " + check.priority() + "): "
                    + (ok ? "UP" : "DOWN"));
        }
    }
}
```

```output
database (priority 1): UP
disk (priority 5): DOWN
```

The framework code never mentions `db` or `disk` by name. It discovers them by scanning for the annotation, reads the element values through the annotation's methods (`check.value()`, `check.priority()`), and invokes the methods by reflection. Adding a new check is a matter of adding an annotated method. Note the explicit sort: the order of methods returned by reflection is unspecified, which is why relying on annotation or method order is a bug.

## How it works internally

At compile time `javac` turns an `@interface` into an interface that extends `java.lang.annotation.Annotation`. Each use of an annotation with `CLASS` or `RUNTIME` retention is written into the class file as an attribute (`RuntimeVisibleAnnotations` or `RuntimeInvisibleAnnotations`) holding the annotation type and its element values as constants. `SOURCE` annotations are dropped after compilation.

At runtime, when you call `getAnnotation(Check.class)`, the JVM parses that attribute and returns an object implementing the `Check` interface. In OpenJDK this is a dynamic proxy backed by a map of element values; calling `check.value()` looks the value up in that map. Results are cached per class, so repeated lookups are cheap, but scanning thousands of classes is not. That is why Spring Boot startup time grows with the number of classes it scans, and why Spring's ahead-of-time processing for GraalVM native images moves this work to build time.

**Annotation processors** work at the other end. During compilation, `javac` discovers processors on the processor path (via `META-INF/services/javax.annotation.processing.Processor`), hands each one the annotated elements in rounds, and lets them generate new source files that are compiled in the next round. MapStruct generates mapper implementations this way, and Dagger generates its dependency-injection code. Lombok is an exception: it modifies the compiler's internal syntax tree through non-public APIs rather than generating separate files, which is why it can add methods to an existing class but needs updating for new JDK versions.

## In real systems

- **Dependency injection**: `@Component`, `@Service`, `@Autowired`, `@Bean` in Spring; Spring scans packages for these at startup and builds the object graph.
- **Web routing and validation**: `@GetMapping`, `@RequestBody`, and Jakarta Bean Validation's `@NotNull`, `@Size(max = 100)`, `@Email`, checked when `@Valid` is on a controller parameter.
- **Persistence**: JPA's `@Entity`, `@Id`, `@Column(nullable = false)`, `@OneToMany` describe the mapping between classes and tables.
- **Testing**: JUnit 5's `@Test`, `@BeforeEach`, `@ParameterizedTest`.
- **Cross-cutting behaviour**: Spring's `@Transactional`, `@Cacheable` and `@Async` are implemented by proxies that check the annotation and wrap the method call. Because a proxy only intercepts calls coming from outside the object, a method calling its own `@Transactional` method directly bypasses the transaction, a classic Spring bug.
- **Serialisation**: Jackson's `@JsonProperty("order_id")` and `@JsonIgnore`.

Spring also supports **meta-annotations** of its own: `@RestController` is itself annotated with `@Controller` and `@ResponseBody`, and `@SpringBootApplication` combines three annotations. Spring's own annotation utilities follow these chains; plain Java reflection does not.

## Trade-offs and alternatives

Annotations keep configuration next to the code, remove boilerplate registration, and enable compile-time checks and code generation. The cost is **hidden behaviour**: reading a class no longer tells you everything it does, since the effect lives in a framework. Runtime scanning adds startup time, and stacking many annotations on one element can bury the logic. Alternatives include explicit configuration in code (Spring's functional bean registration, plain constructors and factories), external configuration files (YAML, XML), and naming conventions. For small programs, explicit wiring is often clearer.

## Common mistakes

> [!MISTAKE] Wrong retention for a runtime framework
> A custom annotation without `@Retention(RetentionPolicy.RUNTIME)` defaults to `CLASS`, so reflection never sees it. The code compiles and runs without error; the annotation simply has no effect.

- **Omitting `@Override`.** Overload-instead-of-override bugs (like `equals(Point)`) compile silently.
- **Missing `@Target`.** The annotation can be placed on elements where it means nothing, and users get no error.
- **Assuming `@Inherited` works on methods or interfaces.** It affects only class-level annotations inherited by subclasses.
- **Using a non-constant value.** `@Audit(value = someVariable)` fails to compile unless `someVariable` is a `static final` compile-time constant.
- **Broad `@SuppressWarnings`.** Suppressing `"unchecked"` on a whole class hides future real problems.
- **Relying on order.** Neither the order of annotations on an element nor the order of reflected methods is guaranteed.

## Interview perspective

**"What are retention policies?"** `SOURCE` (discarded by the compiler), `CLASS` (in bytecode, invisible to reflection, the default), `RUNTIME` (visible to reflection). Give one example of each, and point out that frameworks need `RUNTIME`.

**"How does Spring use annotations?"** Classpath scanning finds `@Component` and its stereotypes, reflection reads injection points, and proxies implement behavioural annotations such as `@Transactional`. A strong answer mentions the self-invocation pitfall.

**"Write a custom annotation and process it."** Declare it with `@Retention(RUNTIME)` and `@Target`, give it elements with defaults, then use `getDeclaredMethods()` and `getAnnotation` as in the example above.

**"Difference between annotation processing and reflection?"** Processing happens at compile time and can generate code; reflection happens at runtime and reads existing metadata.

## Practice

1. Remove `@Override` from a `toString()` method and misspell it as `tostring()`. Observe that it compiles. Add `@Override` back and read the error.
2. Define `@Range(min, max)` for fields with `RUNTIME` retention. Write a `validate(Object o)` method that reads each `int` field's annotation through reflection and reports values out of range.
3. Change the retention of the `@Check` annotation in the example to `CLASS` and run it again. Explain the output.
4. Make an annotation `@Repeatable` and read multiple instances with `getAnnotationsByType`.
5. Annotate a generic varargs method with `@SafeVarargs` and compare the compiler warnings at the call site before and after.

```quiz
Q: A custom annotation has no `@Retention`. A framework calls `method.getAnnotation(MyAnno.class)` on an annotated method. What does it get?
- [ ] The annotation, because RUNTIME is the default
- [x] `null`, because the default retention is CLASS
- [ ] A compile error, because @Retention is mandatory
- [ ] An exception at class-loading time
> The default is `RetentionPolicy.CLASS`: the annotation is recorded in the class file but
> not exposed to reflection, so `getAnnotation` returns `null`. Nothing fails loudly, which is
> what makes this bug hard to spot.
```

```quiz
Q: What is the main benefit of putting `@Override` on a method?
- [ ] It makes the method run faster through static dispatch
- [ ] It is required for polymorphism to work
- [x] The compiler reports an error if the method does not actually override anything
- [ ] It prevents subclasses from overriding the method further
> Overriding works without `@Override`; the annotation is a compile-time check. It turns an
> accidental overload or a typo into a compile error. Preventing further overriding is what
> `final` does.
```

## Quick revision {#quick-revision}

- Annotations are metadata on declarations; readers are the compiler, annotation processors (compile time) and frameworks (runtime reflection).
- Built-ins: `@Override` (error if nothing overridden), `@Deprecated(since, forRemoval)`, `@SuppressWarnings("unchecked")` (smallest scope), `@FunctionalInterface` (exactly one abstract method), `@SafeVarargs` (static/final/private/constructor only).
- Declare with `@interface`; elements are methods with optional `default`; element types: primitives, `String`, `Class`, enums, annotations, 1-D arrays; values must be constants, never `null`.
- `value` element can be set without its name; marker annotations have no elements.
- Retention: `SOURCE` (dropped), `CLASS` (default, not reflective), `RUNTIME` (reflective).
- `@Target(ElementType...)` restricts placement; `TYPE_USE` enables type annotations (Java 8).
- `@Inherited` works only for class annotations; `@Repeatable` needs a container annotation.
- Runtime annotations are returned as proxy objects; scanning costs startup time. Processors generate code during compilation (MapStruct, Dagger); Lombok rewrites the syntax tree.

## Key takeaways {#key-takeaways}

- Annotations do nothing on their own; behaviour comes from whichever tool reads them.
- Always use `@Override`; it is the cheapest bug prevention in Java.
- Custom annotations need deliberate `@Retention` and `@Target`; the wrong retention fails silently.
- Frameworks such as Spring, JUnit and JPA are largely annotation readers, using reflection, proxies and classpath scanning.
- Prefer annotations for declarative metadata, but remember the logic they trigger is out of sight when reading the class.
- Annotations often work hand in hand with [[c1-generics]] and reflection, and they configure the collections-heavy code in [[c1-list-set-map]].
