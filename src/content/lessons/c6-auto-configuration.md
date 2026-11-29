---
summary: Auto-configuration is how Spring Boot turns "this library is on the classpath" into working, correctly wired beans without any configuration code from you. You will learn how it is switched on and discovered, how @ConditionalOn* annotations decide what applies, why your own beans win, how to see, order and exclude auto-configurations, how to write your own starter, and how Spring Boot 4 split auto-configuration into modules.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how @EnableAutoConfiguration discovers candidates from AutoConfiguration.imports and why they are processed after user configuration
  - Predict whether an auto-configured bean is created by reading its @ConditionalOn* annotations
  - Override or disable auto-configured behaviour with your own beans, properties or exclusions
  - Debug a missing or unexpected bean using the condition evaluation report
  - Implement and test a custom auto-configuration and starter
  - Describe how Spring Boot 4's modular auto-configuration changes dependencies and package names
---

## Introduction

Add `spring-boot-starter-data-jpa` and a PostgreSQL driver to a Spring Boot project, set three properties (`spring.datasource.url`, `username`, `password`), and you can inject a `JpaRepository` into a service. Nobody wrote a `DataSource` bean, a connection pool, an `EntityManagerFactory`, a `TransactionManager` or the repository implementations. In a plain Spring Framework application each of those is a `@Bean` method you must write and keep correct.

The beans came from **auto-configuration**: ordinary `@Configuration` classes, shipped inside Spring Boot's jars and third-party libraries, that register beans *only when conditions say they make sense*. The JDBC auto-configuration creates a `DataSource` only if a `DataSource` class and a driver are on the classpath, only if you have not defined a `DataSource` yourself, and configures it from `spring.datasource.*` properties. Change the classpath or define your own bean, and the outcome changes.

This is the single most important mechanism in Spring Boot, and the one that feels most like magic until you see how it works. Engineers need it to answer everyday questions: *why do I have this bean? why don't I have that one? how do I replace Boot's `ObjectMapper` without losing the rest? how do I stop Boot from configuring a database in this service?* — and, on platform teams, *how do I ship our internal library so it configures itself the same way?* The answer to all of them is a small set of rules, which this lesson teaches in order.

## Before you start

- [[c6-spring-application]] — `@SpringBootApplication` includes `@EnableAutoConfiguration`, and auto-configuration runs during the context refresh described there.
- [[c5-configuration]] — `@Configuration` classes, `@Bean` methods and `proxyBeanMethods`; an auto-configuration is one of these.
- [[c5-conditional-beans]] — Spring Framework's `@Conditional` and the `Condition` interface, on which every Boot condition is built.
- [[c5-configuration-class-postprocessor]] — the post-processor that parses configuration classes and processes `@Import`; auto-configuration plugs into it.
- [[c6-properties]] — how `application.properties`/`.yml` values reach beans; auto-configurations read their settings through `@ConfigurationProperties`.
- [[c6-starters]] — what a starter dependency is.

## The intuition

Picture a hotel room that sets itself up based on what the guest brings. If the guest unpacks a laptop, a desk lamp and a power adapter appear; if they bring a baby, a cot appears. But if the guest brought their own lamp, the hotel's lamp stays in the cupboard, and the guest can leave a note at reception — "no cot, please" — that overrides everything.

Auto-configuration follows the same rules. What the guest unpacks is your **classpath**. The hotel's lamp is a **default bean** that is created only when you have not supplied your own. The note at reception is a **property** or an **exclusion**. The hotel applies these rules *after* the guest has unpacked — Boot evaluates auto-configuration after your own configuration has been read — which is exactly why your choices win. Where the analogy stops: Boot's decisions are all made once, at startup, when the context is refreshed. Adding a jar at runtime changes nothing until the next start.

## A runnable model of the idea

Before the real annotations, here is the whole idea in plain Java. Each "candidate" says which class must be on the classpath and which bean type it provides. The program registers a candidate's bean only if the class can be loaded and no bean of that type exists yet — and the user's bean is put in first.

```java title="MiniAutoConfig.java"
import java.util.*;
import java.util.function.Supplier;

public class MiniAutoConfig {

    record Candidate(String name, String requiredClass, Class<?> beanType, Supplier<Object> factory) {}

    static boolean onClass(String className) {
        try {
            // Like @ConditionalOnClass: is the class loadable? Do not initialise it.
            Class.forName(className, false, MiniAutoConfig.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void main(String[] args) {
        Map<Class<?>, Object> beans = new LinkedHashMap<>();
        // The "user configuration" is processed first and defines its own StringBuilder.
        beans.put(StringBuilder.class, new StringBuilder("user-defined"));

        List<Candidate> candidates = List.of(
            new Candidate("JsonAutoConfiguration", "com.fasterxml.jackson.databind.ObjectMapper",
                    Object.class, Object::new),
            new Candidate("BuilderAutoConfiguration", "java.lang.StringBuilder",
                    StringBuilder.class, () -> new StringBuilder("auto-configured")),
            new Candidate("RandomAutoConfiguration", "java.util.Random",
                    Random.class, Random::new));

        for (Candidate c : candidates) {
            if (!onClass(c.requiredClass())) {
                System.out.println(c.name() + ": skipped, " + c.requiredClass() + " not found");
            } else if (beans.containsKey(c.beanType())) {
                System.out.println(c.name() + ": backed off, user bean exists");
            } else {
                beans.put(c.beanType(), c.factory().get());
                System.out.println(c.name() + ": registered " + c.beanType().getSimpleName());
            }
        }
        System.out.println("StringBuilder bean = " + beans.get(StringBuilder.class));
        System.out.println("bean types = " + beans.keySet().stream()
                .map(Class::getSimpleName).toList());
    }
}
```

```output
JsonAutoConfiguration: skipped, com.fasterxml.jackson.databind.ObjectMapper not found
BuilderAutoConfiguration: backed off, user bean exists
RandomAutoConfiguration: registered Random
StringBuilder bean = user-defined
bean types = [StringBuilder, Random]
```

Three outcomes appear, and they are the three outcomes of real auto-configuration. Jackson is not on this program's classpath, so its candidate is **skipped** (the real equivalent is `@ConditionalOnClass` failing). The `StringBuilder` candidate's class is present, but a user bean of that type already exists, so it **backs off** (`@ConditionalOnMissingBean`). The `Random` candidate passes both checks and is **registered**. Notice that the order matters: if the candidates had run before the user's bean was added, the auto-configured `StringBuilder` would have taken the slot. Spring Boot guarantees the right order, as the next section shows. Everything else in this lesson is detail on top of these three rules.

## @EnableAutoConfiguration {#c6-enable-auto-configuration}

`@EnableAutoConfiguration` is the annotation that switches auto-configuration on. You rarely write it, because `@SpringBootApplication` includes it ([[c6-springbootapplication]]), but knowing what it does explains the whole mechanism.

Its declaration in Spring Boot 3.x is essentially:

```java title="EnableAutoConfiguration.java (simplified)"
@AutoConfigurationPackage
@Import(AutoConfigurationImportSelector.class)
public @interface EnableAutoConfiguration {
    String ENABLED_OVERRIDE_PROPERTY = "spring.boot.enableautoconfiguration";
    Class<?>[] exclude() default {};
    String[] excludeName() default {};
}
```

**`@Import(AutoConfigurationImportSelector.class)`** is the engine. An `ImportSelector` is a Spring Framework hook that returns, at configuration-parsing time, a list of class names to import as if each had been written in an `@Import`. `AutoConfigurationImportSelector` returns the names of the auto-configuration classes that should be considered. Its steps are:

1. If `spring.boot.enableautoconfiguration=false`, return nothing.
2. Load all **candidate** class names from `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` files on the classpath ([[c6-auto-configuration-imports]]).
3. Remove duplicates, and remove **exclusions** from `exclude`, `excludeName` and the `spring.autoconfigure.exclude` property ([[c6-excluding-auto-config]]).
4. Apply a fast pre-filter (`AutoConfigurationImportFilter`) that discards candidates whose `@ConditionalOnClass`, `@ConditionalOnBean` or `@ConditionalOnWebApplication` cannot possibly match, using metadata generated at build time, without loading the classes.
5. Fire an event recording what was imported and excluded, used later by the condition report.
6. Sort the survivors ([[c6-auto-config-ordering]]) and hand them to Spring as configuration classes. Each then has its full conditions evaluated in the normal way.

**It is a deferred import.** `AutoConfigurationImportSelector` implements `DeferredImportSelector`, a variant that Spring runs only *after all other configuration classes* — your `@Configuration` classes and everything component scanning found — have been parsed. This single design decision is what makes "your beans win" work: by the time an auto-configuration asks "is there already a bean of type `DataSource`?", all of your bean definitions have been registered. It is the real-world version of putting the user's bean into the map first in the model above.

**`@AutoConfigurationPackage`** records the package of the annotated class (your main class) as an **auto-configuration package**. Auto-configurations that need to scan your code — Spring Data looking for repository interfaces, JPA looking for `@Entity` classes — use this package as their default base package, which is a second reason the main class belongs in the root package.

> [!NOTE] Auto-configuration does not scan for components
> Auto-configuration classes are not found by `@ComponentScan`; they are named in the imports file. `@SpringBootApplication` even adds `AutoConfigurationExcludeFilter` to its component scan to make sure an auto-configuration that happens to sit in a scanned package is not also registered as a plain component, bypassing its ordering.

Without `@SpringBootApplication` — for example in a test that builds a minimal context — you can apply `@EnableAutoConfiguration` directly, or `@ImportAutoConfiguration(JacksonAutoConfiguration.class)` to import a chosen few auto-configurations rather than all of them. Test slices such as `@WebMvcTest` work exactly that way.

## AutoConfiguration.imports {#c6-auto-configuration-imports}

Boot needs a list of every auto-configuration on the classpath, and it cannot find them by scanning — scanning every package of every jar would be far too slow. Instead each jar that provides auto-configurations declares them in a plain text file at a fixed location:

```text title="META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"
# One fully-qualified class name per line; '#' starts a comment.
com.acme.metrics.autoconfigure.MetricsAutoConfiguration
com.acme.metrics.autoconfigure.MetricsWebAutoConfiguration
```

At startup Boot uses `ImportCandidates.load(AutoConfiguration.class, classLoader)`, which reads *every* file with this name across all jars (the class loader returns all of them) and concatenates their lines. `spring-boot-autoconfigure.jar` in Spring Boot 3.x contributes well over a hundred entries; each third-party starter adds its own.

### History: spring.factories

Before Spring Boot 2.7, auto-configurations were registered in `META-INF/spring.factories` under the key `org.springframework.boot.autoconfigure.EnableAutoConfiguration`:

```properties title="META-INF/spring.factories (Spring Boot 2.x style)"
org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
com.acme.metrics.autoconfigure.MetricsAutoConfiguration
```

Spring Boot 2.7 introduced the imports file and the `@AutoConfiguration` annotation, and **Spring Boot 3.0 removed support for registering auto-configurations in `spring.factories`**. A library that only uses the old key is silently ignored by Boot 3 — its classes are never loaded, and no error appears. This is a common cause of "the library worked on Boot 2 but does nothing on Boot 3". Note that `spring.factories` itself still exists for *other* extension points — `ApplicationListener`, `EnvironmentPostProcessor`, `FailureAnalyzer` — just not for auto-configuration.

### The @AutoConfiguration annotation

Classes listed in the imports file should be annotated with `@AutoConfiguration` (Spring Boot 2.7+), not plain `@Configuration`:

```java title="MetricsAutoConfiguration.java"
@AutoConfiguration(after = JacksonAutoConfiguration.class)
@ConditionalOnClass(MetricsExporter.class)
public class MetricsAutoConfiguration { ... }
```

`@AutoConfiguration` is meta-annotated with `@Configuration(proxyBeanMethods = false)` — auto-configurations avoid CGLIB proxies because they never call their own `@Bean` methods directly and proxying costs startup time — and with `@AutoConfigureBefore`/`@AutoConfigureAfter`, exposed as the attributes `before`, `beforeName`, `after` and `afterName`.

### Keep the list complete and the classes out of scan range

Two rules follow. First, every top-level auto-configuration class must appear in the imports file; nested static classes inside an auto-configuration are processed automatically as part of their enclosing class and must not be listed. Second, auto-configuration classes should live in a package that the application's component scan will not cover — `com.acme.metrics.autoconfigure`, not `com.acme` if applications use `com.acme` as their root package — so they are only ever loaded through the imports mechanism.

## @ConditionalOn* annotations {#c6-conditional-annotations}

A **condition** is a test, evaluated at startup, that decides whether a configuration class or a single `@Bean` method is used. Spring Framework provides the base mechanism — `@Conditional(SomeCondition.class)` with a `Condition` whose `matches` method returns true or false ([[c5-conditional-beans]]). Spring Boot adds a family of ready-made, declarative conditions, all named `@ConditionalOn...`. Placed on a class, a condition applies to the whole class (if it fails, none of its beans exist); placed on a `@Bean` method, it applies to that bean only. When several conditions are present, **all must match**.

### Class conditions

`@ConditionalOnClass` matches if the named classes are on the classpath; `@ConditionalOnMissingClass` if they are not. This is how a starter "notices" a library:

```java title="Class conditions"
@AutoConfiguration
@ConditionalOnClass({ DataSource.class, EmbeddedDatabaseType.class })
public class DataSourceAutoConfiguration { ... }
```

You may wonder how `@ConditionalOnClass(DataSource.class)` can even be read when the class is missing — would loading the annotation not fail? It works because Spring reads annotations on configuration classes from the **bytecode** using ASM-based metadata readers, without loading the class, so a reference to a missing class is just a name. This is safe on a *class*. On a `@Bean` *method*, the method's return and parameter types are resolved through reflection when the class is loaded, which can fail with `NoClassDefFoundError`. The standard pattern is therefore a nested configuration class:

```java title="Guarding an optional library inside an auto-configuration"
@AutoConfiguration
public class ReportingAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.lowagie.text.Document") // string form: no class reference
    static class PdfReportingConfiguration {
        @Bean
        PdfRenderer pdfRenderer() { return new PdfRenderer(); }
    }
}
```

### Bean conditions

`@ConditionalOnBean` matches if a bean of the given type (or name, or annotation) is already defined; `@ConditionalOnMissingBean` if none is. `@ConditionalOnSingleCandidate` matches if exactly one bean of the type exists, or one is marked `@Primary` — useful when an auto-configuration needs to inject "the" `DataSource`.

```java title="The default-bean pattern"
@Bean
@ConditionalOnMissingBean // with no attributes: "no bean of this method's return type"
public ObjectMapper jacksonObjectMapper(Jackson2ObjectMapperBuilder builder) {
    return builder.createXmlMapper(false).build();
}
```

Bean conditions only see bean **definitions registered so far**. That is why they are reliable in auto-configurations (which run after all user configuration and in a defined order among themselves) and unreliable in your own `@Configuration` classes, whose processing order relative to each other is not guaranteed. The Spring Boot documentation states it directly: use `@ConditionalOnBean`/`@ConditionalOnMissingBean` only in auto-configuration classes. Bean conditions check definitions, not instances, and they match by the definition's declared type — so a `@Bean` method declared to return `Object` will not be seen by a condition looking for `ObjectMapper`. Declare `@Bean` return types as specifically as possible.

### Property conditions

`@ConditionalOnProperty` matches based on an `Environment` property:

```java title="Property conditions"
@Bean
@ConditionalOnProperty(prefix = "acme.metrics", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public MetricsExporter metricsExporter(MetricsProperties props) { ... }
```

The rules are easy to get wrong:

| Property value | No `havingValue` | `havingValue = "true"` |
|---|---|---|
| absent | `matchIfMissing` (default `false`) | `matchIfMissing` (default `false`) |
| `true` | match | match |
| `false` | **no match** | no match |
| `yes` | match | no match |

Without `havingValue`, the condition matches when the property is present and not equal to `false`. `matchIfMissing = true` is how "enabled by default, switch off with `enabled=false`" is written. Spring Boot 3.5 added `@ConditionalOnBooleanProperty("acme.metrics.enabled")` as a clearer spelling for the boolean case.

### Other conditions

| Annotation | Matches when |
|---|---|
| `@ConditionalOnWebApplication(type = SERVLET)` | The application is a web application (of the given type); see [[c6-web-application-type]] |
| `@ConditionalOnNotWebApplication` | The application is not a web application |
| `@ConditionalOnResource(resources = "classpath:banner.txt")` | A resource exists |
| `@ConditionalOnExpression("${a:false} and ${b:false}")` | A SpEL expression is true (avoid if a simpler condition works: it forces early property resolution) |
| `@ConditionalOnJava(JavaVersion.TWENTY_ONE)` | Running on at least that Java version |
| `@ConditionalOnCloudPlatform(CloudPlatform.KUBERNETES)` | Running on that platform |
| `@ConditionalOnThreading(Threading.VIRTUAL)` | Virtual threads are enabled (Spring Boot 3.2+) |
| `@ConditionalOnWarDeployment` | Deployed as a WAR to an external container |

To combine conditions with OR instead of AND, extend `AnyNestedCondition` (or `AllNestedConditions`, `NoneNestedConditions`) and declare the alternatives as nested classes. Custom conditions extend `SpringBootCondition`, which adds the logging that feeds the condition report.

> [!WARNING] Conditions decide once
> Conditions are evaluated when the context refreshes. A property changed later (through Actuator's environment endpoint, or a config server refresh) does not create or remove auto-configured beans. Restart the application to apply such changes.

## Back-off and user overrides {#c6-auto-config-backoff}

**Back-off** is the behaviour where an auto-configuration steps aside because you have configured the thing yourself. It is the heart of Boot's promise of "sensible defaults you can replace": defaults appear only where you have expressed no opinion. Back-off is implemented almost entirely with `@ConditionalOnMissingBean` on auto-configured `@Bean` methods, combined with the deferred processing described in [[c6-enable-auto-configuration]].

### Replacing a bean entirely

Define a bean of the same type and the auto-configured one is not created:

```java title="Your own DataSource"
@Configuration
class DataSourceConfig {
    @Bean
    DataSource dataSource() {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl("jdbc:postgresql://db:5432/orders");
        ds.setMaximumPoolSize(30);
        return ds;
    }
}
```

`DataSourceAutoConfiguration`'s pooled data source configuration is guarded by `@ConditionalOnMissingBean(DataSource.class)`, so it backs off. Auto-configurations that *depend* on a `DataSource` — `JdbcTemplate`, Flyway, JPA — do not back off; they use your bean. That is the point: you replace one piece without losing the rest of the stack. Also note what you lose — `spring.datasource.*` properties are bound by the auto-configured data source, so with your own bean they no longer apply unless you bind them yourself (for example with `@ConfigurationProperties("spring.datasource.hikari")` on your `@Bean` method).

### Prefer customising to replacing

Replacing a bean discards every default Boot applied to it. For many components Boot offers a gentler route: a **customizer** callback or a **properties** namespace that adjusts the auto-configured bean while keeping its defaults.

| Goal | Coarse approach | Better approach |
|---|---|---|
| Change JSON naming | Define your own `ObjectMapper` | `spring.jackson.property-naming-strategy=SNAKE_CASE`, or a `Jackson2ObjectMapperBuilderCustomizer` bean ([[c6-objectmapper-customization]]) |
| Tune Tomcat | Define your own web server factory | `server.tomcat.*` properties, or a `WebServerFactoryCustomizer` ([[c6-server-customization]]) |
| Pool size | Define your own `DataSource` | `spring.datasource.hikari.maximum-pool-size=30` |
| HTTP client defaults | Build `RestClient` from scratch | Inject Boot's `RestClient.Builder` or define a `RestClientCustomizer` |

Replacing Boot's `ObjectMapper`, for example, also drops the Java time module registration and Boot's feature defaults that Spring MVC relies on — a classic source of dates suddenly serialised as arrays of numbers.

### @Primary is not back-off

If you add a second bean with `@Primary`, the auto-configured bean may *still* exist, depending on its condition. With `@ConditionalOnMissingBean` on the same type, your bean (whatever its name) makes it back off and `@Primary` is irrelevant. But some auto-configured beans back off only by *name* or another type, and in that case there are now two beans, with `@Primary` deciding which is injected where a single one is requested. Use `@Primary` when you deliberately want two beans of a type; use a plain bean to replace one. The condition report ([[c6-condition-report]]) shows which happened.

### Back-off at the class level

Some auto-configurations back off as a whole when you take over a whole area. Defining your own `SecurityFilterChain` bean makes Boot's default security configuration (`SpringBootWebSecurityConfiguration`) back off; annotating a configuration class with `@EnableWebMvc` makes Boot's `WebMvcAutoConfiguration` back off entirely (it is guarded by `@ConditionalOnMissingBean(WebMvcConfigurationSupport.class)`), which removes Boot's MVC conveniences such as static resource handling and message converter customisation. To add MVC configuration while keeping Boot's, implement `WebMvcConfigurer` without `@EnableWebMvc` ([[c6-webmvcconfigurer]]).

> [!MISTAKE] Adding @EnableWebMvc "to enable MVC"
> In a Spring Boot application MVC is already enabled. `@EnableWebMvc` tells Boot "I will configure MVC myself", and Boot backs off. If static files or Jackson settings stopped working after someone added it, remove the annotation.

## Auto-configuration ordering {#c6-auto-config-ordering}

Auto-configurations depend on each other. The `JdbcTemplate` auto-configuration needs a `DataSource` bean to exist, and it decides that with `@ConditionalOnSingleCandidate(DataSource.class)` — a bean condition, which only sees definitions registered so far. If it were evaluated before `DataSourceAutoConfiguration`, the condition would fail and you would have no `JdbcTemplate`. **Ordering** guarantees that providers are processed before consumers.

### How the order is decided

`AutoConfigurationSorter` sorts the candidates in three passes, each refining the previous:

1. **Alphabetically** by fully-qualified class name, to give a deterministic base.
2. By **`@AutoConfigureOrder`** (lowest value first, default `0`), a coarse priority like `@Order`.
3. By **`@AutoConfigureBefore`/`@AutoConfigureAfter`** relationships, or the equivalent `before`/`after` attributes of `@AutoConfiguration`, applied as a topological sort. A cycle (A after B, B after A) fails startup with an `IllegalStateException`.

```java title="Declaring a dependency between auto-configurations"
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnSingleCandidate(DataSource.class)
public class JdbcTemplateAutoConfiguration { ... }
```

```mermaid title="Order of processing for a JPA application (simplified)"
flowchart LR
    U["your @Configuration and scanned components"] --> D["DataSourceAutoConfiguration"]
    D --> H["HibernateJpaAutoConfiguration"]
    D --> J["JdbcTemplateAutoConfiguration"]
    D --> F["FlywayAutoConfiguration"]
    H --> R["JpaRepositoriesAutoConfiguration"]
```

Use `beforeName`/`afterName` with string class names when the other auto-configuration may not be on the classpath, so your class does not reference a missing type.

### What ordering does and does not control

Ordering controls the sequence in which auto-configuration classes are **parsed and their conditions evaluated**, and therefore the order in which their bean definitions are registered. It does **not** control the order in which beans are *instantiated* — that follows dependencies, as always in Spring ([[c5-bean-lifecycle]]). If bean A injects bean B, B is created first regardless of which configuration class declared it. Ordering matters only because bean conditions read the registry as it stands.

It also does not apply to your own configuration classes. `@AutoConfigureOrder` and `@AutoConfigureAfter` are ignored on ordinary `@Configuration` classes, and your classes are always processed before all auto-configurations. Do not try to make your configuration run "after Boot's" with these annotations; if you need to react to Boot's beans, inject them.

## Condition evaluation report {#c6-condition-report}

The **condition evaluation report** lists, for every auto-configuration candidate, whether it matched and the exact condition that decided it. It is the primary tool for the two questions every Boot developer eventually asks: *why do I have this bean?* and *why don't I have that one?*

### Producing the report

- Run with `--debug` (`java -jar app.jar --debug`), or set `debug=true` in properties. The report is logged at `INFO` level at the end of startup.
- On a startup failure Boot hints at this: `To display the condition evaluation report re-run your application with 'debug' enabled.` ([[c6-startup-failure-analysis]])
- With Actuator, the `conditions` endpoint (`/actuator/conditions`, when exposed — see [[c6-endpoint-exposure]]) returns the same data as JSON for a running application.
- Setting the logger `org.springframework.boot.autoconfigure.logging=DEBUG` produces the report without the other debug output.

### Reading it

An abbreviated report from a Spring Boot 3.x application with Spring Web and no database:

```output
============================
CONDITIONS EVALUATION REPORT
============================

Positive matches:
-----------------

   JacksonAutoConfiguration matched:
      - @ConditionalOnClass found required class 'com.fasterxml.jackson.databind.ObjectMapper' (OnClassCondition)

   JacksonAutoConfiguration.JacksonObjectMapperConfiguration#jacksonObjectMapper matched:
      - @ConditionalOnMissingBean (types: com.fasterxml.jackson.databind.ObjectMapper; SearchStrategy: all) did not find any beans (OnBeanCondition)

Negative matches:
-----------------

   DataSourceAutoConfiguration:
      Did not match:
         - @ConditionalOnClass did not find required class 'org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType' (OnClassCondition)

   RabbitAutoConfiguration:
      Did not match:
         - @ConditionalOnClass did not find required class 'com.rabbitmq.client.Channel' (OnClassCondition)

Exclusions:
-----------

    None

Unconditional classes:
----------------------

    org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration
```

The sections are:

- **Positive matches** — configurations and `@Bean` methods whose conditions all passed. Entries with `#` name a single `@Bean` method; entries with `.` name a nested configuration class.
- **Negative matches** — candidates that did not apply, each with the first condition that failed.
- **Exclusions** — candidates you excluded explicitly.
- **Unconditional classes** — auto-configurations with no class-level conditions.

The real report has hundreds of entries; search it for the type you care about.

### A debugging walk-through

Problem: a service has a `@Bean ObjectMapper` with custom settings, yet after an upgrade dates come out as numbers. Searching the report for `ObjectMapper` shows:

```output
   JacksonAutoConfiguration.JacksonObjectMapperConfiguration#jacksonObjectMapper:
      Did not match:
         - @ConditionalOnMissingBean (types: com.fasterxml.jackson.databind.ObjectMapper; SearchStrategy: all) found beans of type 'com.fasterxml.jackson.databind.ObjectMapper' objectMapper (OnBeanCondition)
```

So Boot's mapper backed off because of the user bean, and with it went Boot's defaults. The fix is to delete the custom bean and use a `Jackson2ObjectMapperBuilderCustomizer` or `spring.jackson.*` properties, keeping Boot's mapper. The report turned a guessing game into a one-line diagnosis.

Typical patterns: a missing bean whose configuration shows `@ConditionalOnClass did not find required class` means a missing dependency; `@ConditionalOnProperty ... did not find property` or `found different value` means a property is missing or misspelt; `@ConditionalOnBean did not find any beans` means a prerequisite bean (often another auto-configuration's) is absent, so look that one up in turn.

## Excluding auto-configuration {#c6-excluding-auto-config}

**Excluding** an auto-configuration removes it from the candidate list before any of its conditions are evaluated, as if its jar had never declared it. Use it when an auto-configuration would apply but you do not want it at all, and no property switches it off.

There are three equivalent ways:

```java title="By class, on the main class"
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class ReportingApplication { ... }
```

```java title="By name, when the class may not be on the classpath"
@SpringBootApplication(excludeName =
        "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
public class ReportingApplication { ... }
```

```yaml title="application.yml (per environment, no recompilation)"
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
```

All sources are combined. The property form is useful when only some environments need the exclusion — for example excluding a messaging auto-configuration in a local profile — or in tests (`@SpringBootTest(properties = "spring.autoconfigure.exclude=...")`).

Boot validates exclusions: excluding a class that *is* on the classpath but is not an auto-configuration fails startup with `The following classes could not be excluded because they are not auto-configuration classes`. Excluding a name that does not exist is tolerated, so a typo in `excludeName` or the property fails silently — check the **Exclusions** section of the condition report to confirm it took effect.

### When to exclude and when not to

Excluding is the right tool when a library pulled in transitively brings an auto-configuration you do not want — say a shared module depends on `spring-jdbc`, and a service that has no database fails at startup with "Failed to configure a DataSource". It is often *not* the best tool:

- If you want different behaviour, define your own bean (back-off) or set properties; excluding also removes everything else the configuration provided.
- If a property exists to switch the feature off (`management.endpoints.enabled-by-default`, `spring.cache.type=none`, `spring.sql.init.mode=never`), use it.
- If the dependency should not be there, remove it from the build; exclusion hides the symptom while the jar remains.

Over-excluding produces half-configured contexts: excluding `DataSourceAutoConfiguration` while JPA is still on the classpath makes JPA's auto-configuration fail for lack of a `DataSource`, so exclude the dependents too or remove the dependency.

To switch off auto-configuration altogether, `spring.boot.enableautoconfiguration=false` exists, but at that point you are writing a plain Spring application.

## Custom auto-configuration and starters {#c6-custom-auto-config}

Your own libraries can configure themselves exactly like Boot's. An internal platform team that ships an audit-logging client, a tenant-resolution filter or a company-standard metrics setup can make it work by *adding a dependency*, with the same defaults, properties and back-off that Boot's own modules offer. This section builds one.

### Anatomy of a starter

By convention a reusable feature is split into two artifacts:

| Artifact | Contains |
|---|---|
| `acme-audit-spring-boot-autoconfigure` | The `@AutoConfiguration` classes, `@ConfigurationProperties` classes and the imports file. Optional library dependencies are marked optional |
| `acme-audit-spring-boot-starter` | No code. A POM/Gradle module that depends on the autoconfigure module and the libraries needed by default |

For a small library the two may be merged into a single module. **Naming**: do not start your artifact with `spring-boot`, which is reserved for Spring Boot's own modules; use `acme-audit-spring-boot-starter`, putting your name first. Likewise put properties under your own prefix (`acme.audit.*`), never in Boot's namespaces such as `server` or `spring`.

### The auto-configuration

```java title="AuditProperties.java"
package com.acme.audit.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("acme.audit")
public record AuditProperties(boolean enabled, String endpoint, int batchSize) {
    public AuditProperties {
        // Defaults for a record-based properties class (Spring Boot 3.x constructor binding).
        if (endpoint == null) endpoint = "http://audit.internal:8080";
        if (batchSize <= 0) batchSize = 100;
    }
}
```

```java title="AuditAutoConfiguration.java"
package com.acme.audit.autoconfigure;

import com.acme.audit.AuditClient;
import com.acme.audit.AuditFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration
@ConditionalOnClass(AuditClient.class)
@ConditionalOnProperty(prefix = "acme.audit", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(AuditProperties.class)
public class AuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    AuditClient auditClient(AuditProperties props) {
        return new AuditClient(props.endpoint(), props.batchSize());
    }

    // Only in servlet web applications, and only if the servlet API is present.
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class AuditWebConfiguration {
        @Bean
        @ConditionalOnMissingBean
        AuditFilter auditFilter(AuditClient client) {
            return new AuditFilter(client);
        }
    }
}
```

```text title="src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"
com.acme.audit.autoconfigure.AuditAutoConfiguration
```

Each choice follows from earlier sections. `@ConditionalOnClass` makes the configuration inert if the client library is excluded. The property condition gives an "on by default" switch. `@ConditionalOnMissingBean` on every `@Bean` lets an application replace any piece. The web part sits in a nested class so non-web applications never touch servlet types. And `@EnableConfigurationProperties` registers the properties class without component scanning, which auto-configurations never rely on.

Two further touches make a starter feel professional. Adding `spring-boot-configuration-processor` as an annotation processor generates `META-INF/spring-configuration-metadata.json`, which gives users IDE auto-completion and documentation for `acme.audit.*`. Adding `spring-boot-autoconfigure-processor` generates `META-INF/spring-autoconfigure-metadata.properties`, the build-time metadata that lets Boot's pre-filter discard your configuration without loading it when its classes are absent.

### Testing it

`ApplicationContextRunner` (from `spring-boot-test`) starts a tiny context in milliseconds, with exactly the configurations you name, so every branch of the conditions can be tested:

```java title="AuditAutoConfigurationTest.java"
class AuditAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditAutoConfiguration.class));

    @Test
    void createsClientWithDefaults() {
        runner.run(ctx -> assertThat(ctx).hasSingleBean(AuditClient.class)
                .doesNotHaveBean(AuditFilter.class)); // not a web context
    }

    @Test
    void backsOffWhenUserDefinesClient() {
        runner.withBean("custom", AuditClient.class, () -> new AuditClient("x", 1))
              .run(ctx -> assertThat(ctx).hasSingleBean(AuditClient.class)
                      .hasBean("custom"));
    }

    @Test
    void canBeDisabled() {
        runner.withPropertyValues("acme.audit.enabled=false")
              .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditClient.class));
    }

    @Test
    void inertWithoutLibrary() {
        runner.withClassLoader(new FilteredClassLoader(AuditClient.class))
              .run(ctx -> assertThat(ctx).doesNotHaveBean(AuditClient.class));
    }
}
```

`WebApplicationContextRunner` does the same for a servlet web context, which is how the `AuditFilter` branch is covered. `FilteredClassLoader` hides classes to simulate a missing dependency — the only practical way to test `@ConditionalOnClass`.

## Boot 4 modular auto-configuration {#c6-boot4-modularization}

Up to Spring Boot 3.x, almost all of Boot's auto-configuration lived in **one jar**, `spring-boot-autoconfigure`, which every application depends on. It contained configuration classes for dozens of technologies — JDBC, JPA, Kafka, RabbitMQ, Cassandra, GraphQL, Mustache and many more — guarded by `@ConditionalOnClass` so that only the relevant ones applied. That design works, but it has costs: every application ships classes for technologies it does not use, every one of those candidates must be at least pre-filtered at startup, IDE completion offers properties for libraries you do not have, and the single jar couples the release of every integration together.

**Spring Boot 4.0** (released November 2025, built on Spring Framework 7) splits this monolith into **technology-specific modules**. Each integration now has its own module containing its auto-configuration, its `@ConfigurationProperties`, and related support code — for example `spring-boot-jdbc`, `spring-boot-data-jpa`, `spring-boot-webmvc`, `spring-boot-kafka`, `spring-boot-jackson`. Starters follow the same structure, with one starter per technology and matching test starters (for example `spring-boot-starter-webmvc-test`) that bring the slice-test support for that technology.

### What changes for an application

- **Dependencies.** Applications that use starters mostly keep working, because each starter pulls in its module. Applications that relied on an auto-configuration being present merely because a library was on the classpath — without its starter — may find the auto-configuration absent, since the library alone no longer brings Boot's configuration for it. The fix is to add the matching starter or module.
- **Package names.** Auto-configuration classes moved into module-specific packages. `org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration` in Boot 3 becomes a class under `org.springframework.boot.jdbc.autoconfigure` in Boot 4. Any code that names auto-configurations — `exclude` attributes, `spring.autoconfigure.exclude` values, `@ImportAutoConfiguration`, `@AutoConfigureAfter` in your own starters — must be updated. Because excluding a non-existent name is tolerated, a stale string in `spring.autoconfigure.exclude` fails *silently*; check the condition report after upgrading.
- **Migration aid.** For a gradual upgrade, Boot 4 provides "classic" starters (`spring-boot-starter-classic`, and a matching classic test starter) that bring in all modules, approximating the Boot 3 classpath, so an application can upgrade first and trim dependencies afterwards.

### What does not change

The mechanism taught in this lesson is the same: `@EnableAutoConfiguration`, the `AutoConfiguration.imports` file (each module ships its own), `@AutoConfiguration`, the `@ConditionalOn*` family, back-off, ordering and the condition report all work as before. Modularisation changes *where* auto-configurations live, not *how* they work. Custom starters written against Boot 3 keep their structure; they mainly need to update references to Boot's own auto-configuration classes and depend on the specific Boot modules they integrate with rather than on `spring-boot-autoconfigure` as a whole.

> [!NOTE] Check the migration guide for exact names
> Module and package names are listed in the official Spring Boot 4.0 Migration Guide. When upgrading, use it rather than guessing a class's new package; the IDE's "find class" on the new dependencies is the quickest check.

## In real systems

Most production Boot applications never write an auto-configuration, but they live by its rules. A typical service overrides three or four beans (a custom `SecurityFilterChain`, perhaps a `RestClient` per downstream service built from Boot's `RestClient.Builder`), tunes many more through properties, and excludes one or two auto-configurations pulled in by shared libraries. Teams that know the rules keep their configuration small: they customise rather than replace, so Boot upgrades carry improved defaults into their beans automatically.

Platform teams use custom starters as the delivery vehicle for company standards. A single `acme-service-spring-boot-starter` might configure structured logging, tracing propagation, an audit client, standard health groups and security defaults — each with `@ConditionalOnMissingBean` so a service with unusual needs can opt out. This gives hundreds of services consistent behaviour while keeping every decision overridable.

The condition report and `/actuator/conditions` are routine debugging tools in production support: when a bean is unexpectedly present or absent in one environment, comparing the report between environments usually pinpoints a missing dependency or a property that differs.

Finally, auto-configuration interacts with Spring AOT and GraalVM native images ([[c6-spring-aot]]): AOT evaluates conditions at build time and freezes the result, so a native image cannot change its auto-configured beans in response to properties that affect conditions at runtime. Profiles and condition-affecting properties must be fixed at build time for native images.

## Trade-offs and alternatives

Auto-configuration's advantages are speed of setup, tested defaults that improve with each Boot release, and a uniform override model. Its costs are startup time (hundreds of candidates and condition checks; Boot's build-time metadata and Boot 4's modules both reduce this), and opacity — behaviour depends on the classpath, which can change through a transitive dependency without anyone editing the service. A library upgrade that adds a jar can switch on an auto-configuration nobody asked for.

The alternatives sit at either extreme. Plain Spring Framework with explicit `@Configuration` gives complete visibility and no surprises, at the cost of writing and maintaining every bean. Compile-time frameworks such as Micronaut and Quarkus resolve configuration during the build, giving fast startup and earlier errors, but with a different programming model. Within Boot, you can move toward explicitness by using `@ImportAutoConfiguration` with a curated list instead of `@EnableAutoConfiguration`, which some teams do for very small, startup-sensitive applications.

## Common mistakes

**"My library configured itself on Boot 2 but does nothing on Boot 3."** It registers auto-configuration in `spring.factories` under `EnableAutoConfiguration`. Move the entries to the `AutoConfiguration.imports` file.

**Using `@ConditionalOnBean` in application configuration.** In your own `@Configuration` classes the order relative to other user classes is undefined, so the condition may see an incomplete registry and give different answers as code changes. Keep bean conditions in auto-configurations; in application code, inject `ObjectProvider<T>` and check availability at runtime.

**Replacing a bean to change one setting.** A custom `ObjectMapper`, `DataSource` or web server factory throws away all of Boot's defaults for it. Look for a property or a customizer first.

**Adding `@EnableWebMvc`.** It makes `WebMvcAutoConfiguration` back off completely. Implement `WebMvcConfigurer` instead.

**Typos in property conditions or exclusions.** `acme.audit.enable=false` does not disable a configuration that checks `enabled`; a misspelt `spring.autoconfigure.exclude` entry is ignored. Both fail silently — the condition report shows the truth.

**Declaring a `@Bean` with a vague return type.** `@Bean Object mapper()` is invisible to `@ConditionalOnMissingBean(ObjectMapper.class)` because conditions read declared types. Return the most specific type.

**Referencing optional classes from `@Bean` method signatures.** It can throw `NoClassDefFoundError` when the class is absent. Move such beans into a nested configuration class guarded by `@ConditionalOnClass`.

**Letting component scanning pick up auto-configurations.** Putting `@AutoConfiguration` classes inside the application's root package can register them as normal components, bypassing ordering. Keep them in a separate package and list them in the imports file.

## Interview perspective

**"How does Spring Boot auto-configuration work?"** Strong answers follow the mechanism: `@SpringBootApplication` includes `@EnableAutoConfiguration`, which imports `AutoConfigurationImportSelector`; it reads candidate class names from `AutoConfiguration.imports` files, removes exclusions, sorts them, and — as a `DeferredImportSelector` — processes them after user configuration; each candidate's `@ConditionalOn*` annotations then decide whether its beans are registered. Saying "it scans the classpath for everything" is the weak answer.

**"How do you override an auto-configured bean?"** Define your own bean of that type; `@ConditionalOnMissingBean` makes the default back off. Good follow-ups to anticipate: *why does your bean win even though both are configuration?* (deferred processing), *what's the difference from `@Primary`?* (back-off removes the default; `@Primary` picks between two existing beans), and *what do you lose?* (the default's bound properties and customisations — so prefer customizers).

**"A bean you expect is missing. How do you debug it?"** Run with `--debug` or use `/actuator/conditions`, find the auto-configuration, read which condition failed, and fix the classpath, property or prerequisite bean.

**"How would you write a starter?"** Autoconfigure module with `@AutoConfiguration` classes, conditions on every bean, `@ConfigurationProperties` under your own prefix, the imports file, the metadata processors, `ApplicationContextRunner` tests, and a starter module that only aggregates dependencies — named `acme-...-spring-boot-starter`. Mentioning Boot 4's modular layout and package moves shows current knowledge.

## Practice

1. Run a Spring Web application with `--debug`. Find `JacksonAutoConfiguration` in the positive matches and `DataSourceAutoConfiguration` in the negative matches, and explain each entry.
2. Add `spring-boot-starter-jdbc` without a database URL and observe the startup failure. Fix it three ways: add an embedded database dependency, exclude the auto-configuration, and define your own `DataSource`. Compare the condition report each time.
3. Define a custom `ObjectMapper` bean and observe what changes in JSON output for an `Instant` field. Replace it with a `Jackson2ObjectMapperBuilderCustomizer` and confirm Boot's defaults return.
4. Build the audit starter from this lesson, publish it to your local repository, use it from a sample application, and write `ApplicationContextRunner` tests for all four condition branches.
5. Extend `MiniAutoConfig` with a property map and a `matchIfMissing` rule, mirroring `@ConditionalOnProperty`, and an "after" relationship between two candidates.

```quiz
Q: Why does a user-defined @Bean DataSource reliably make Boot's auto-configured DataSource back off?
- [ ] Spring always prefers beans whose names do not start with a Spring package
- [x] Auto-configurations are imported by a DeferredImportSelector after user configuration, so @ConditionalOnMissingBean already sees the user's bean
- [ ] Boot marks user beans @Primary automatically
- [ ] The two beans are both created and the auto-configured one is destroyed at the end of refresh
> Back-off depends on order: AutoConfigurationImportSelector is deferred until all user configuration has been parsed, so when the auto-configuration's @ConditionalOnMissingBean(DataSource.class) is evaluated, the user's definition is already registered and the default is never defined. Nothing is created and then destroyed, and @Primary plays no part.
```

```quiz
Q: A configuration is annotated @ConditionalOnProperty(prefix = "acme.audit", name = "enabled", matchIfMissing = true). Which setting stops it from applying?
- [ ] Leaving the property unset
- [ ] acme.audit.enabled=yes
- [x] acme.audit.enabled=false
- [ ] acme.audit.enable=false
> Without havingValue the condition matches when the property exists and is not "false", and matchIfMissing = true makes an absent property match too. Only the value false disables it. acme.audit.enable is a different property (missing letter), so the condition sees enabled as absent and still matches, which is why typos here fail silently.
```

```quiz
Q: An application upgraded from Spring Boot 3.5 to 4.0 still lists spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration, and now fails trying to configure a DataSource. What is the most likely cause?
- [ ] Boot 4 removed the spring.autoconfigure.exclude property
- [ ] Boot 4 no longer allows excluding the DataSource auto-configuration
- [x] The auto-configuration moved to a new module package, so the old name matches nothing and the exclusion is silently ignored
- [ ] Exclusions in Boot 4 must be written in spring.factories
> Boot 4's modularisation moved auto-configuration classes into technology-specific packages. Exclusion still works, but a name that does not exist is tolerated without error, so the stale string excludes nothing. Update it to the new class name and confirm in the Exclusions section of the condition report.
```

```quiz
Q: Where should @ConditionalOnMissingBean be used?
- [ ] On any @Configuration class, to avoid duplicate beans
- [x] In auto-configuration classes, whose processing order relative to user configuration and each other is defined
- [ ] Only on @Component classes found by component scanning
- [ ] On the main @SpringBootApplication class
> Bean conditions inspect the bean definitions registered so far. Auto-configurations run after all user configuration and in a sorted order, so the answer is reliable there. In ordinary configuration classes the relative order is not guaranteed and the condition may give inconsistent results; Spring Boot's documentation recommends bean conditions only in auto-configuration.
```

## Quick revision {#quick-revision}

- Auto-configuration = conditional `@Configuration` classes shipped in jars; applied at refresh based on classpath, existing beans and properties.
- `@EnableAutoConfiguration` (inside `@SpringBootApplication`) imports `AutoConfigurationImportSelector`, a **`DeferredImportSelector`**: candidates are processed after all user configuration. `@AutoConfigurationPackage` records the main package for entity/repository scanning.
- Candidates come from `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (one class per line). `spring.factories` registration was removed in Boot 3.0. Annotate with `@AutoConfiguration` (`proxyBeanMethods = false`, `before`/`after`).
- Conditions: `OnClass`/`OnMissingClass` (read from bytecode; on methods use nested classes), `OnBean`/`OnMissingBean`/`OnSingleCandidate` (only in auto-config; see definitions so far, by declared type), `OnProperty` (`havingValue`, `matchIfMissing`; `false` disables), `OnWebApplication`, `OnResource`, `OnExpression`, `OnJava`, `OnCloudPlatform`, `OnThreading`. All conditions on an element must match.
- Back-off: your bean of the type → default not created; dependents use yours. Prefer properties and customizers over replacement. `@Primary` ≠ back-off. `@EnableWebMvc` disables Boot's MVC auto-config.
- Ordering: alphabetical → `@AutoConfigureOrder` → before/after topological sort; controls definition registration, not instantiation; ignored on user configuration.
- Condition report: `--debug`, `debug=true`, `/actuator/conditions`; positive, negative, exclusions, unconditional.
- Exclude: `exclude`, `excludeName`, `spring.autoconfigure.exclude`; non-existent names ignored silently.
- Starter: autoconfigure module (+ imports file, properties, metadata processors) + dependency-only starter named `acme-xyz-spring-boot-starter`; test with `ApplicationContextRunner` and `FilteredClassLoader`.
- Boot 4: auto-configuration split into per-technology modules with new packages (e.g. `org.springframework.boot.jdbc.autoconfigure`); update exclusions and references; classic starters ease migration.

## Key takeaways {#key-takeaways}

- Auto-configuration is ordinary configuration plus conditions; nothing is created unless its conditions match at startup.
- Candidates are listed in `AutoConfiguration.imports` files and processed after your own configuration, which is why your beans win.
- `@ConditionalOnMissingBean` is the back-off mechanism; replace a bean to take full control, but prefer properties and customizers to keep Boot's defaults.
- Ordering between auto-configurations exists so bean conditions see their prerequisites; it does not order bean creation and does not apply to your classes.
- The condition evaluation report answers "why is this bean here or missing?" faster than any amount of guessing.
- Exclude auto-configurations sparingly, and verify exclusions took effect, because wrong names are ignored silently.
- Custom starters use exactly the same mechanism, and Spring Boot 4 changes where auto-configurations live, not how they work.
