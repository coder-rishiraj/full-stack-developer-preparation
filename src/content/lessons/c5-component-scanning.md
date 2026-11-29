---
summary: Component scanning is how Spring finds your annotated classes on the classpath and turns them into beans without a line of registration code. You will learn exactly which packages are searched, how to include and exclude classes, what each stereotype annotation really adds, and why a missing bean is almost always a scanning problem.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how Spring decides which packages and classes to scan, starting from @SpringBootApplication
  - Debug a "No qualifying bean" error caused by a class outside the scanned packages
  - Configure includeFilters and excludeFilters with the right FilterType for a given rule
  - Compare @Component, @Service, @Repository, @Controller and @Configuration by the behaviour each adds
  - Describe what the spring.components index does and why it is deprecated in Spring 6.1
---

## Introduction

In a Spring application with two hundred classes, you do not want to write two hundred registration lines. Early Spring applications did exactly that, in XML: one `<bean>` element per class. **Component scanning** removes that work. At startup, Spring walks through chosen packages on the classpath, finds classes marked with `@Component` (or an annotation built on it), and registers each one as a bean definition — the recipe the container later uses to create the object.

The convenience has a cost: registration becomes *implicit*. When a class is not found, nothing tells you at the point of the mistake; you learn about it later, when some other bean asks for it and startup fails with `NoSuchBeanDefinitionException` ("No qualifying bean of type ..."). Understanding exactly what is scanned, and how, turns that error from a mystery into a two-minute fix.

This lesson covers the scanning mechanism, the base-package rules (and the default-package trap), filters for including and excluding classes, the real differences between stereotype annotations, and the optional compile-time index.

## Before you start

- [[c5-beans]] and [[c5-bean-definition]] — a bean definition is metadata (class, scope, dependencies) registered before any object is created.
- [[c5-stereotypes]] — the stereotype annotations by name; this lesson explains how scanning uses them.
- [[c5-applicationcontext]] — the container that owns the bean definitions.
- [[c1-annotations]] — how Java annotations and meta-annotations (annotations on annotations) work.

## The intuition

Think of a library that needs a catalogue of its books. Writing every title by hand is slow and error-prone. Instead, a librarian walks the shelves in certain rooms and records every book that carries a library sticker. Books in other rooms, or books without a sticker, are not catalogued — not because they are invalid, but because nobody looked at them.

Component scanning works the same way. The **rooms** are base packages, the **sticker** is `@Component` (directly or through another annotation), and the **catalogue** is the set of bean definitions. The two ways a class goes missing are exactly the two ways a book goes missing: it is in a room nobody walked, or it has no sticker. The analogy breaks in one place: Spring's walk is not physical browsing of objects; it reads class files' metadata (bytecode) without loading the classes, which is part of why it is reasonably fast.

## How scanning works

When the context processes a configuration class annotated with `@ComponentScan` — and `@SpringBootApplication` includes one — Spring does the following:

1. Determine the **base packages** (next section).
2. For each base package, turn it into a resource pattern such as `classpath*:com/example/shop/**/*.class` and find every matching class file, in directories and in JAR files.
3. Read each class file's metadata with ASM, a bytecode reader, **without loading the class** into the JVM.
4. Apply **filters**: exclude filters first, then include filters. By default the only include filter is "annotated with `@Component`, directly or as a meta-annotation".
5. Keep only concrete, independent classes: top-level classes or static nested classes that are not interfaces or abstract (an abstract class is accepted only if it has `@Lookup` methods).
6. Generate a **bean name** — by default the simple class name with its first letter lower-cased (`OrderService` → `orderService`) — and register a bean definition.

The classes doing this are `ComponentScanAnnotationParser`, which reads the annotation's attributes, and `ClassPathBeanDefinitionScanner`, which performs steps 2–6. Both run inside `ConfigurationClassPostProcessor` ([[c5-configuration-class-postprocessor]]) early in `refresh()`, before any of your beans are created.

### Meta-annotations: why @Service counts as @Component

`@Service` is declared like this in Spring:

```java title="Service.java (Spring source, simplified)"
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Component
public @interface Service {
    String value() default "";
}
```

`@Component` sits *on the annotation itself*. That is a **meta-annotation**. Spring's scanner looks not just at a class's annotations but at their annotations, recursively. This program reproduces that search with plain Java reflection, so you can see the idea run:

```java title="Main.java"
import java.lang.annotation.*;
import java.util.HashSet;
import java.util.Set;

public class Main {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
    @interface Component {}

    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
    @Component
    @interface Service {}

    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
    @Service
    @interface DomainService {}

    @Service static class OrderService {}
    @DomainService static class PricingService {}
    static class Helper {}

    static boolean isComponent(Class<?> type) {
        return hasMeta(type.getAnnotations(), new HashSet<>());
    }

    // Search the annotations, then their annotations, and so on
    static boolean hasMeta(Annotation[] annotations, Set<Class<?>> seen) {
        for (Annotation a : annotations) {
            Class<? extends Annotation> t = a.annotationType();
            if (t == Component.class) return true;
            if (seen.add(t) && hasMeta(t.getAnnotations(), seen)) return true;
        }
        return false;
    }

    public static void main(String[] args) {
        for (Class<?> c : new Class<?>[] {OrderService.class, PricingService.class,
                Helper.class}) {
            System.out.println(c.getSimpleName() + " -> component? " + isComponent(c));
        }
    }
}
```

```output
OrderService -> component? true
PricingService -> component? true
Helper -> component? false
```

`OrderService` is found one level up, `PricingService` two levels up (through the custom `@DomainService`), and `Helper` has no sticker at all. The `seen` set matters because Java's own meta-annotations refer to themselves (`@Retention` is annotated with `@Retention`), so a naive recursion would never end. Spring's real implementation reads bytecode rather than using reflection, but follows the same rule.

## Base Packages & Default-Package Trap {#c5-base-packages}

A **base package** is a package where component scanning starts; Spring searches it and **all of its sub-packages**, and nothing else. Choosing base packages is therefore choosing which part of the classpath Spring can see. Most "bean not found" problems come down to a class sitting outside them.

### The default rule

If `@ComponentScan` is given no packages, Spring uses **the package of the class that carries the annotation**. `@SpringBootApplication` is meta-annotated with `@ComponentScan`, so in Spring Boot the default base package is the package of your main application class:

```java title="ShopApplication.java"
package com.example.shop;

@SpringBootApplication
public class ShopApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShopApplication.class, args);
    }
}
```

| Class | Scanned? | Why |
|---|---|---|
| `com.example.shop.web.CartController` | Yes | Sub-package of `com.example.shop` |
| `com.example.shop.order.internal.OrderService` | Yes | Any depth below the base package |
| `com.example.payments.PaymentClient` | No | Sibling package, not below |
| `com.example.ShopUtils` | No | Parent package |

This is why Spring Boot's guidance is to put the main class in a **root package** above everything else. If `ShopApplication` moves into `com.example.shop.app`, every class in `com.example.shop.web` silently drops out of the scan, and the next startup fails with an error about some unrelated-looking bean that needed them.

### Diagnosing a missing bean

The failure usually looks like this:

```output
***************************
APPLICATION FAILED TO START
***************************

Description:

Parameter 0 of constructor in com.example.shop.web.CheckoutController required a bean of type 'com.example.payments.PaymentClient' that could not be found.
```

Check, in order: is the class in or below a base package; does it carry `@Component` or a stereotype; is it concrete; and is it excluded by a filter or a condition such as `@Profile` ([[c5-profiles]])? The first is by far the most common.

### Widening the scan

There are three ways to bring `com.example.payments` in:

```java title="ShopApplication.java"
// 1. String package names (simple, but not checked by the compiler)
@SpringBootApplication(scanBasePackages = {"com.example.shop", "com.example.payments"})

// 2. Marker classes: type-safe, survives package renames in an IDE
@SpringBootApplication(scanBasePackageClasses = {ShopApplication.class, PaymentClient.class})

// 3. Import specific classes instead of scanning a package
@SpringBootApplication
@Import(PaymentClient.class)
```

Specifying `scanBasePackages` *replaces* the default; it does not add to it. Forgetting to list the main class's own package is a common slip, which is why the first line repeats `com.example.shop`. The third option, [[c5-import-compose|@Import]], is the right choice for a few classes from a library you do not own: you get exactly what you name, rather than everything in its package.

### The default-package trap

A class with no `package` statement lives in the **default package**. If your `@SpringBootApplication` class is in the default package, its "own package" is the empty package, and the base package becomes the root of the entire classpath. Spring then reads every class file in every JAR — Spring itself, Hibernate, Jackson, the JDK's extra modules — looking for components. Startup becomes slow, and often fails outright when the scan registers library classes that were never meant to be beans (some libraries ship classes annotated with `@Component` or `@Configuration` intended for explicit import).

Spring Boot detects this and logs a warning at startup: "Your ApplicationContext is unlikely to start due to a @ComponentScan of the default package." The fix is always the same: give every class a package (`package com.example.shop;`). The default package is also inaccessible from named packages in Java, so it is unsuitable for anything beyond a single-file experiment anyway.

### Multi-module projects

In a Gradle or Maven build with modules such as `shop-web`, `shop-orders` and `shop-shared`, keep a common root (`com.example.shop.*`) across modules so the default scan picks everything up. For modules meant to be reused by *other* applications, prefer exposing a `@Configuration` class (or Spring Boot auto-configuration) that the consumer imports, rather than expecting the consumer to scan your packages. Explicit opt-in keeps library beans from appearing by accident.

## includeFilters & excludeFilters {#c5-scan-filters}

**Scan filters** decide which of the classes found in the base packages become beans. `excludeFilters` remove candidates; `includeFilters` add candidates the default rules would skip. Each filter is a `@ComponentScan.Filter` with a `type` and a value. Spring checks exclude filters **first**: a class matching any exclude filter is rejected even if an include filter also matches.

### Filter types

| `FilterType` | Matches when | Example value |
|---|---|---|
| `ANNOTATION` (default) | Class has the annotation (directly or as meta-annotation) | `Repository.class` |
| `ASSIGNABLE_TYPE` | Class is, extends or implements the type | `LegacyService.class` |
| `REGEX` | Fully qualified class name matches the regular expression | `".*\\.internal\\..*"` |
| `ASPECTJ` | Class matches an AspectJ type pattern (needs `aspectjweaver`) | `"com.example..*Stub"` |
| `CUSTOM` | Your `TypeFilter` implementation returns `true` | `MyFilter.class` |

### Excluding classes

```java title="AppConfig.java"
@Configuration
@ComponentScan(
    basePackages = "com.example.shop",
    excludeFilters = {
        @ComponentScan.Filter(type = FilterType.REGEX,
                              pattern = "com\\.example\\.shop\\.experimental\\..*"),
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                              classes = LegacyInvoiceExporter.class)
    })
public class AppConfig { }
```

Everything in `com.example.shop.experimental` is ignored, as is `LegacyInvoiceExporter` and any subclass of it. Note that the regular expression is matched against the **whole fully qualified name**, so it needs the leading `com\\.example...` or a `.*` prefix, and dots must be escaped (an unescaped `.` matches any character).

### Including classes without @Component

With `useDefaultFilters = false`, Spring stops looking for `@Component` and registers only what your include filters match. This turns scanning into a naming convention:

```java title="HandlerConfig.java"
@Configuration
@ComponentScan(
    basePackages = "com.example.shop.handlers",
    useDefaultFilters = false,
    includeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE, classes = CommandHandler.class))
public class HandlerConfig { }
```

Every concrete class implementing `CommandHandler` in that package becomes a bean, annotated or not — and an annotated `@Service` that does *not* implement it is now ignored. Leaving `useDefaultFilters` at `true` and adding include filters is also possible; the result is the union of `@Component` classes and your extra matches.

### Custom TypeFilter

```java title="DeprecatedFilter.java"
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;

public class DeprecatedFilter implements TypeFilter {
    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
        // works on bytecode metadata: the class has not been loaded
        return reader.getAnnotationMetadata().hasAnnotation(Deprecated.class.getName());
    }
}
```

Used as `excludeFilters = @Filter(type = FilterType.CUSTOM, classes = DeprecatedFilter.class)`, it skips every `@Deprecated` component. The filter receives a `MetadataReader`, not a `Class`, because the scanner deliberately avoids loading classes; calling `Class.forName` in a filter defeats that and can trigger static initializers.

### Filters in Spring Boot and in tests

`@SpringBootApplication`'s own `@ComponentScan` already carries two exclude filters: `TypeExcludeFilter`, which lets test slices hide beans, and `AutoConfigurationExcludeFilter`, which stops auto-configuration classes being picked up by scanning (they must be loaded through the auto-configuration mechanism instead). If you declare your own `@ComponentScan` on the main class, it *replaces* that scan, dropping both filters — a subtle source of test-slice problems. Prefer `scanBasePackages` on `@SpringBootApplication`.

Test slices such as `@WebMvcTest` use `TypeExcludeFilter` subclasses to include only web-layer components (controllers, `@ControllerAdvice`, converters) and exclude services and repositories, which is why a `@WebMvcTest` needs `@MockitoBean` (Spring Boot 3.4+; `@MockBean` earlier) for the services a controller injects ([[c5-mock-beans]]).

## Stereotype Semantics {#c5-stereotype-semantics}

A **stereotype annotation** marks a class as having a particular *role* in the architecture: `@Component` (generic), `@Service` (business logic), `@Repository` (data access), `@Controller`/`@RestController` (web), and `@Configuration` (bean definitions). All of them are meta-annotated with `@Component`, so all are found by scanning. The question worth answering precisely is: **what does each one add beyond `@Component`?** Some add real behaviour; some add only meaning.

| Annotation | Extra behaviour (beyond being scanned) |
|---|---|
| `@Component` | None — the base marker |
| `@Service` | None today; documents intent and is a pointcut target |
| `@Repository` | Exception translation to `DataAccessException`, via a post-processor |
| `@Controller` | Detected as a web request handler by Spring MVC |
| `@RestController` | `@Controller` + `@ResponseBody` on every method |
| `@Configuration` | `@Bean` methods processed in "full" mode with a CGLIB proxy |

### @Repository: exception translation

Different persistence technologies throw different exceptions: JDBC throws `SQLException` with vendor-specific codes, JPA throws `PersistenceException`, Hibernate its own types. **Exception translation** converts them into Spring's `DataAccessException` hierarchy — `DuplicateKeyException`, `DataIntegrityViolationException`, `QueryTimeoutException` — so service code can catch a meaningful type regardless of technology.

The mechanism is a `BeanPostProcessor`, `PersistenceExceptionTranslationPostProcessor`, which wraps every `@Repository` bean in a proxy that catches technology exceptions and translates them. Spring Boot registers that post-processor automatically when Spring Data or JDBC support is on the classpath; in plain Spring you declare it yourself. Spring Data JPA repository interfaces get translation without the annotation, because Spring Data creates their proxies itself. JPA `@Entity` classes, conversely, are not beans at all and must not be annotated with `@Repository` or `@Component`.

### @Controller: handler detection

Spring MVC's `RequestMappingHandlerMapping` examines every bean and registers its `@RequestMapping` methods as request handlers only if the bean type has `@Controller` (which `@RestController` includes). Since Spring Framework 6.0, a class with only a type-level `@RequestMapping` and no `@Controller` is no longer detected. An `@Service` with `@GetMapping` methods would be scanned and created, but no URL would reach it.

### @Service: meaning, not mechanics

`@Service` adds no behaviour in Spring Framework 6. Its value is communication: a reader, an architecture test (for example with ArchUnit), or an AOP pointcut such as `@within(org.springframework.stereotype.Service)` can find all business-layer classes. Using `@Component` for a service works identically at runtime; using the specific stereotype makes the codebase easier to navigate and lets tooling enforce layering. The Spring documentation notes that stereotypes may gain semantics in future releases, which is another reason to pick the accurate one.

### Custom stereotypes and composed annotations

Because scanning follows meta-annotations, you can define your own:

```java title="UseCase.java"
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Service
@Transactional
public @interface UseCase { }
```

A class annotated `@UseCase` is scanned (through `@Service` → `@Component`) and every public method is transactional. Composed annotations like this keep conventions in one place.

### Bean names

The default name comes from `AnnotationBeanNameGenerator`: the simple class name with the first letter lower-cased, using `java.beans.Introspector.decapitalize` — so `OrderService` becomes `orderService`, but `URLShortener` stays `URLShortener` (when the first *two* letters are upper case, the name is kept). Override it with the annotation's value, `@Service("orders")`. Two scanned classes with the same simple name in different packages produce the same default bean name and a `ConflictingBeanDefinitionException` at startup; give one of them an explicit name. See [[c5-bean-names-aliases]].

## spring.components Index {#c5-spring-indexed}

The **component index** is an optional file, `META-INF/spring.components`, generated at compile time, that lists the candidate components in a module. When Spring finds this file on the classpath, it reads the list instead of scanning class files, which can shorten startup for very large applications. The index is produced by the `spring-context-indexer` annotation processor, and it is **deprecated as of Spring Framework 6.1**, in favour of ahead-of-time (AOT) processing.

### How it worked

You added the processor to the build:

```groovy title="build.gradle"
dependencies {
    annotationProcessor 'org.springframework:spring-context-indexer'
}
```

During compilation, the processor recorded every type annotated with an annotation that is itself marked `@Indexed`. `@Component` is meta-annotated with `@Indexed`, so every stereotype qualifies. The generated file maps class names to the stereotypes they carry:

```text title="META-INF/spring.components"
com.example.shop.order.OrderService=org.springframework.stereotype.Component
com.example.shop.web.CartController=org.springframework.stereotype.Component
```

At runtime, `ClassPathScanningCandidateComponentProvider` checks for the index. If one is present and every include filter is indexable (annotation filters on `@Indexed` annotations, or `ASSIGNABLE_TYPE` filters for `@Indexed` types), it answers from the index. Otherwise — for example with a `REGEX` include filter — it falls back to scanning.

### The all-or-nothing pitfall

Once *any* JAR on the classpath contains `META-INF/spring.components`, Spring uses the index for scanning **and does not scan JARs that lack one**. A module built without the processor then contributes no components, with no error. The escape hatch is the property `spring.index.ignore=true` (as a system property or in a `spring.properties` file at the classpath root), which makes Spring ignore the index and scan normally. This failure mode is a large part of why the feature never became mainstream.

### Why it is deprecated

The savings were modest: scanning reads class metadata without loading classes, and for most applications takes a small fraction of startup time compared with creating beans, opening connections and starting the server. Spring Framework 6 introduced **AOT processing** (used for GraalVM native images and optionally on the JVM), which evaluates the whole configuration at build time — scanning, conditions, bean definitions — and generates plain Java code that registers the beans directly. That removes scanning costs more completely, so the narrower index was deprecated in 6.1. New projects should not add it; existing ones can remove the processor dependency.

## In real systems

- **Package-by-feature layouts** (`com.example.shop.order`, `com.example.shop.cart`) under one root package keep the default scan correct as the codebase grows.
- **Shared libraries** expose an auto-configuration or a `@Configuration` class instead of relying on consumers' scans, so the library controls exactly which beans it contributes.
- **Architecture tests** use stereotypes to enforce rules such as "classes annotated `@Controller` must not depend on `@Repository` classes".
- **Startup debugging**: Spring Boot Actuator's `/actuator/beans` endpoint lists every registered bean with its type and origin, the quickest way to confirm whether a class was scanned.

## Trade-offs and alternatives

Scanning trades **explicitness for convenience**. Adding a class is one annotation; the cost is that the full set of beans is not written down anywhere, and a misplaced class fails late. Explicit `@Bean` methods ([[c5-bean-methods]]) are the opposite: verbose, but every bean is visible in one place, and they work for third-party classes you cannot annotate. Most applications combine them: scanning for their own classes, `@Bean` for infrastructure and library objects, and Spring Boot auto-configuration (a separate mechanism driven by `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, not by scanning) for starters.

Scanning broad package trees costs some startup time, usually small. It matters more for very large monoliths and for functions where cold start dominates; AOT processing is the modern answer there.

## Common mistakes

1. **Main class in a sub-package.** Siblings and parents are not scanned. Move the class to the root package or set `scanBasePackages`.
2. **Overriding `scanBasePackages` and forgetting the main package.** It replaces the default; list every package you need.
3. **Annotating an interface or abstract class with `@Component`.** It is skipped; annotate the implementation.
4. **Adding `@ComponentScan` to the main class alongside `@SpringBootApplication`.** It replaces Boot's scan and loses its exclude filters. Use `scanBasePackages` instead.
5. **Annotating JPA entities or DTOs with `@Component`.** They are data, created per use, not singletons managed by the container.
6. **Regex filters that do not match the full class name.** Write the full pattern and escape the dots.

## Interview perspective

**"What does `@SpringBootApplication` scan?"** The package of the annotated class and all sub-packages — because it is meta-annotated with `@ComponentScan` with no explicit packages. Strong candidates mention it is a composite of `@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`, and that auto-configuration is a separate mechanism.

**"A bean cannot be found at startup. How do you debug it?"** Check the package against the base packages, the annotation, concreteness, filters and conditions (`@Profile`, `@Conditional`), then confirm with `/actuator/beans` or the condition evaluation report (`--debug`).

**"What is the difference between `@Component`, `@Service` and `@Repository`?"** All are scanned the same way; `@Repository` adds exception translation through a post-processor; `@Service` adds only meaning; `@Controller` makes Spring MVC detect handler methods.

**"How would you exclude a class from scanning?"** An exclude filter with the appropriate `FilterType`, or a condition on the class; for tests, a slice annotation or `TypeExcludeFilter`.

## Practice

1. A project has `com.acme.app.Application` with `@SpringBootApplication` and a service `com.acme.billing.InvoiceService`. List three different fixes that make the service a bean and say which you would choose for a class in the same codebase versus a class from a shared library.
2. Write a `@ComponentScan` that registers every class whose name ends in `Handler` in `com.acme.handlers`, whether or not it is annotated, and nothing else from that package.
3. Explain what happens if two classes, `com.acme.a.Mapper` and `com.acme.b.Mapper`, are both annotated `@Component`, and give the fix.
4. Define a `@ReadOnlyService` annotation that makes a class a scanned service whose methods run in read-only transactions.

```quiz
Q: `@SpringBootApplication` is on `com.shop.app.ShopApplication`. Which class is scanned by default?
- [ ] `com.shop.web.CartController`
- [x] `com.shop.app.order.OrderService`
- [ ] `com.shop.SharedConfig`
- [ ] All of them, because Spring scans the whole classpath
> The base package is the main class's package, `com.shop.app`, plus everything below it. `com.shop.web` is a sibling and `com.shop` is the parent, so neither is searched. Spring never scans the whole classpath unless the main class is in the default package, which is exactly the trap to avoid.
```

```quiz
Q: A class matches both an include filter and an exclude filter. Is it registered?
- [ ] Yes, include filters take priority
- [x] No, exclude filters are checked first and reject it
- [ ] It depends on the order the filters are declared
- [ ] Startup fails with a conflicting-filter error
> The scanner tests exclude filters before include filters, so any exclude match rejects the class regardless of declaration order. There is no error; the class is skipped silently.
```

```quiz
Q: What does `@Repository` add over `@Component` in a Spring Boot application with JDBC support?
- [ ] It makes every method transactional
- [ ] It allows the class to be scanned, which `@Component` does not
- [x] It marks the bean for translation of persistence exceptions into `DataAccessException`
- [ ] Nothing at all; it is purely documentation
> `PersistenceExceptionTranslationPostProcessor` proxies `@Repository` beans and translates technology-specific exceptions. Both annotations are scanned equally. Transactions come from `@Transactional`, not `@Repository`; `@Service` is the stereotype with no extra behaviour.
```

## Quick revision {#quick-revision}

- Scanning reads class-file metadata (ASM) in base packages, applies filters, registers bean definitions; classes are not loaded.
- Default base package = package of the `@ComponentScan` class; for Boot, the main class's package and sub-packages.
- `scanBasePackages` / `scanBasePackageClasses` replace the default; `@Import` adds specific classes.
- Default package → whole classpath scanned → slow or failing startup; Boot warns. Always use packages.
- Filters: `ANNOTATION`, `ASSIGNABLE_TYPE`, `REGEX` (full class name), `ASPECTJ`, `CUSTOM` (`TypeFilter` on `MetadataReader`); excludes checked first; `useDefaultFilters = false` disables the `@Component` rule.
- A custom `@ComponentScan` on the main class replaces Boot's scan and its `TypeExcludeFilter`/`AutoConfigurationExcludeFilter`.
- Stereotypes are meta-annotated with `@Component`; `@Repository` → exception translation; `@Controller` → MVC handler detection; `@Service` → meaning only; `@Configuration` → full-mode `@Bean` processing.
- Default bean name: decapitalized simple name (`URLShortener` stays); same simple name twice → `ConflictingBeanDefinitionException`.
- `META-INF/spring.components` index from `spring-context-indexer`: deprecated in 6.1; once present, unindexed JARs are skipped; `spring.index.ignore=true`.

## Key takeaways {#key-takeaways}

- Component scanning finds `@Component`-annotated classes, including through meta-annotations, in base packages and their sub-packages only.
- Where your main class lives decides what Spring Boot scans; keep it in the root package and never in the default package.
- Filters refine the scan; exclusions win, and regular expressions match the fully qualified class name.
- Pick the accurate stereotype: `@Repository` and `@Controller` change behaviour, `@Service` documents intent.
- The compile-time component index is deprecated; AOT processing is the modern way to remove scanning cost.
