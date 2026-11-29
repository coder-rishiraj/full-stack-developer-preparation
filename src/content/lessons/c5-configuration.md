---
summary: Java configuration lets you declare beans in ordinary Java code with @Configuration classes and @Bean methods, which is how Spring applications wire third-party objects, compose modules and register beans conditionally. You will learn how @Bean methods become beans, why full @Configuration classes are proxied, how to split and combine configuration, and how XML configuration maps onto all of it.
difficulty: intermediate
minutes: 50
objectives:
  - Write @Bean methods that receive dependencies as parameters and configure names, scope and lifecycle
  - Explain why inter-bean method calls return the same singleton in full @Configuration but not in lite mode
  - Compose configuration with @Import, ImportSelector and @ImportResource
  - Implement a custom Condition and choose between @Profile, @Conditional and Spring Boot's @ConditionalOn annotations
  - Translate a legacy XML bean definition into Java configuration
---

## Introduction

Component scanning ([[c5-component-scanning]]) works for classes you write: you add `@Service` and Spring finds it. It cannot help with a `HikariDataSource`, an `ObjectMapper` or a `BCryptPasswordEncoder`. Those classes come from libraries; you cannot add annotations to them, and even if you could, they need constructor arguments — a URL, a pool size, a strength — that only your application knows.

**Java configuration** solves that. A class annotated with `@Configuration` contains methods annotated with `@Bean`; each method constructs and returns an object, and Spring registers the return value as a bean. The methods are plain Java, so you get type checking, refactoring support and the ability to compute values, while the container still owns the result: it injects it, applies the lifecycle ([[c5-bean-lifecycle]]) and destroys it at shutdown.

Java configuration also carries the features that make larger applications manageable: splitting configuration into modules and importing them, registering a bean only when a condition holds, and interoperating with older XML files. Spring Boot's auto-configuration is itself nothing more than a large set of conditional `@Configuration` classes, so understanding this lesson is understanding how Boot works under the hood.

## Before you start

- [[c5-beans]] and [[c5-bean-definition]] — a bean definition is the recipe; the bean is the object made from it.
- [[c5-di]] — how Spring resolves dependencies by type, and [[c5-autowired-qualifier-primary]] for choosing among several candidates.
- [[c5-component-scanning]] — how `@Configuration` classes themselves are usually discovered.
- [[c5-proxies]] — the idea of a generated subclass that intercepts method calls (needed for the full-mode section).

## The intuition

Think of a `@Configuration` class as a **recipe book** and the container as a **kitchen with a pantry**. Each `@Bean` method is a recipe for one dish. When a recipe needs an ingredient produced by another recipe, a careful kitchen does not cook that ingredient again — it fetches the one already in the pantry. That is what full `@Configuration` mode guarantees: calling another `@Bean` method from inside a recipe returns the existing singleton.

The analogy marks the one place where it gets subtle. If the recipe book is read *without* the kitchen's rules — lite mode — calling another recipe really does cook a fresh dish every time, because it is just a Java method call. The rest of the lesson explains where each behaviour comes from.

## @Bean Factory Methods {#c5-bean-methods}

A **`@Bean` method** is a method whose return value Spring registers as a bean. Spring calls the method once (for a singleton) during context startup, stores the result, and injects it wherever a matching type is required. The method is a **factory method**: it plays the role a constructor plays for a scanned component.

```java title="SecurityConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // strength 12: about 4x slower to hash than the default 10
        return new BCryptPasswordEncoder(12);
    }
}
```

This registers one bean, of type `PasswordEncoder`, named `passwordEncoder` after the method. Any component with a `PasswordEncoder` constructor parameter now receives this instance. Declaring the interface as the return type is deliberate: it is what the container advertises, so consumers depend on `PasswordEncoder`, not on BCrypt.

### Dependencies as method parameters

A `@Bean` method can declare parameters, and Spring resolves them from the container exactly like constructor parameters:

```java title="PersistenceConfig.java"
@Configuration
public class PersistenceConfig {

    @Bean
    public HikariDataSource dataSource(@Value("${db.url}") String url,
                                       @Value("${db.pool-size:10}") int poolSize) {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(url);
        cfg.setMaximumPoolSize(poolSize);
        return new HikariDataSource(cfg);
    }

    @Bean
    public JdbcClient jdbcClient(DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
```

`jdbcClient` asks for a `DataSource`; Spring finds the `HikariDataSource` bean (it implements `DataSource`) and passes it in. Parameters can also be `@Value` placeholders (with a default after the colon), `Optional<T>`, `ObjectProvider<T>` for lazy or optional lookup, or `List<T>` for all beans of a type. Parameter injection is the clearest way to express dependencies between beans, and — unlike calling the other method directly — it works identically in full and lite mode.

`JdbcClient` is part of Spring Framework 6.1 and later. Note also that the return type here is `HikariDataSource`, not `DataSource`: returning the concrete type lets Spring see its public `close()` method and call it at shutdown through destroy-method inference ([[c5-init-destroy-methods]]).

### Configuring the bean

`@Bean` attributes and companion annotations on the method cover the rest of the bean definition:

| Setting | How | Default |
|---|---|---|
| Name and aliases | `@Bean({"primaryDb", "db"})` | Method name |
| Init / destroy | `@Bean(initMethod = "start", destroyMethod = "stop")` | No init; destroy `(inferred)` |
| Scope | `@Scope("prototype")` | Singleton |
| Preferred candidate | `@Primary` | — |
| Qualifier | `@Qualifier("reporting")` | — |
| Lazy creation | `@Lazy` | Eager for singletons |
| Ordering of creation | `@DependsOn("flyway")` | Dependency order |
| Excluded from autowiring by type | `@Bean(autowireCandidate = false)` | `true` |

### Static @Bean methods

A `@Bean` method may be `static`. Spring can then call it without creating the configuration class first. That matters for beans that must exist very early, notably `BeanFactoryPostProcessor`s such as `PropertySourcesPlaceholderConfigurer`, and `BeanPostProcessor`s:

```java title="PlaceholderConfig.java"
@Configuration
public class PlaceholderConfig {

    @Bean
    public static PropertySourcesPlaceholderConfigurer placeholders() {
        return new PropertySourcesPlaceholderConfigurer();
    }
}
```

If this method were not static, Spring would have to create `PlaceholderConfig` before post-processors run, so any `@Value` or `@Autowired` field *in that configuration class* would not be processed. Spring logs a warning when it detects a non-static method returning a `BeanFactoryPostProcessor`. Static methods are never intercepted by the full-mode proxy described next, since a subclass cannot override a static method.

### When to use @Bean versus a stereotype

Use `@Bean` for objects you **cannot annotate** (library types), objects that need **construction logic** (builders, computed settings), and when you need **several beans of one class** with different settings (two `RestClient`s for two services). Use `@Service` and friends for your own application classes, so that adding a class does not mean editing a configuration file.

## Full @Configuration vs Lite @Bean {#c5-full-vs-lite-config}

`@Bean` methods can live in two kinds of classes, and they behave differently when one `@Bean` method **calls another**. In **full mode** — a class annotated with `@Configuration` (with its default `proxyBeanMethods = true`) — Spring replaces the class with a generated subclass that intercepts `@Bean` method calls and returns the container's bean. In **lite mode** — `@Bean` methods in a `@Component`, in a plain class registered some other way, or in `@Configuration(proxyBeanMethods = false)` — there is no subclass, and a call to a `@Bean` method is an ordinary Java call that creates a new object.

### The problem full mode solves

```java title="RepoConfig.java"
@Configuration
public class RepoConfig {

    @Bean
    public DataSource dataSource() {
        return new HikariDataSource(hikariConfig());
    }

    @Bean
    public OrderRepository orderRepository() {
        return new OrderRepository(dataSource());   // calls the method directly
    }

    @Bean
    public UserRepository userRepository() {
        return new UserRepository(dataSource());
    }
}
```

Read as plain Java, `dataSource()` runs three times: once when Spring registers the `dataSource` bean, and once inside each repository method. That would create three connection pools, and two of them would never be closed by the container because they are not beans. Developers who write this style mean "use *the* data source bean", and full mode makes that true.

### How full mode works

At startup, `ConfigurationClassPostProcessor` ([[c5-configuration-class-postprocessor]]) uses CGLIB, a bytecode-generation library bundled in Spring, to create a **subclass** of `RepoConfig` and registers that subclass in place of the original. The subclass overrides every non-static `@Bean` method. When `orderRepository()` calls `dataSource()`, the call lands in the override, which asks the container: "is there already a bean named `dataSource`?" If yes, it returns that instance; if not (first call), it calls the real method, and the container stores the result.

This plain-Java program imitates the mechanism with a hand-written subclass and a map, so you can see the difference run:

```java title="Main.java"
import java.util.HashMap;
import java.util.Map;

public class Main {
    static class DataSource {
        // identity is what matters here
    }

    static class Repo {
        final DataSource ds;
        Repo(DataSource ds) { this.ds = ds; }
    }

    // The configuration class as you write it
    static class AppConfig {
        DataSource dataSource() { return new DataSource(); }
        Repo orderRepo() { return new Repo(dataSource()); }
        Repo userRepo() { return new Repo(dataSource()); }
    }

    // Roughly what full mode generates: a subclass that asks a cache first
    static class EnhancedAppConfig extends AppConfig {
        private final Map<String, Object> singletons = new HashMap<>();

        @Override
        DataSource dataSource() {
            return (DataSource) singletons.computeIfAbsent("dataSource",
                    k -> super.dataSource());
        }
    }

    public static void main(String[] args) {
        AppConfig lite = new AppConfig();
        System.out.println("lite, same DataSource? "
                + (lite.orderRepo().ds == lite.userRepo().ds));

        AppConfig full = new EnhancedAppConfig();
        System.out.println("full, same DataSource? "
                + (full.orderRepo().ds == full.userRepo().ds));
    }
}
```

```output
lite, same DataSource? false
full, same DataSource? true
```

In `lite`, each repository method calls the real `dataSource()` and gets a new object. In `full`, the call is dispatched to the override (Java's virtual dispatch: `this` is an `EnhancedAppConfig`), which returns the cached instance. Spring's real subclass consults the bean factory rather than a private map, so it also respects scopes: if `dataSource` were prototype-scoped, each call would correctly return a new instance.

### Consequences of the proxy

Because full mode works by subclassing and overriding:

- The `@Configuration` class **must not be `final`**, and its `@Bean` methods **must not be `private` or `final`**; Spring reports an error at startup if they are.
- The configuration class needs a constructor CGLIB can call (constructor injection into `@Configuration` classes works).
- `getClass()` on the configuration bean returns something like `RepoConfig$$SpringCGLIB$$0`.
- Generating the subclass costs a little startup time and memory, and it is not compatible with every environment without extra work (GraalVM native images need AOT processing to pre-generate it).

### Lite mode and proxyBeanMethods = false

Spring Boot's own auto-configuration classes are declared `@Configuration(proxyBeanMethods = false)` (or `@AutoConfiguration`, which implies it). They avoid the subclass entirely and express dependencies through method parameters:

```java title="RepoConfig.java"
@Configuration(proxyBeanMethods = false)
public class RepoConfig {

    @Bean
    public DataSource dataSource() {
        return new HikariDataSource(hikariConfig());
    }

    @Bean
    public OrderRepository orderRepository(DataSource dataSource) {
        return new OrderRepository(dataSource);   // injected, not called
    }
}
```

This version is correct in both modes, starts slightly faster, and makes dependencies visible in method signatures. The rule of thumb: **inject through parameters, and you no longer care which mode you are in**. Keep `@Configuration` with the default proxying when existing code relies on inter-bean calls; choose `proxyBeanMethods = false` for new configuration and libraries.

> [!MISTAKE] @Component with @Bean methods
> Putting `@Bean` methods in a `@Component` class is legal and the beans are registered, but the class runs in lite mode. Any `@Bean` method that calls another one creates a separate, unmanaged object. The beans themselves are processed normally; only the inter-method call semantics differ.

## @Import & @ImportResource {#c5-import-compose}

As an application grows, one configuration class becomes many: `PersistenceConfig`, `SecurityConfig`, `MessagingConfig`. **`@Import`** composes them: it tells Spring to process the listed classes as if they had been registered directly, wherever they live. **`@ImportResource`** does the same for XML configuration files.

### Importing configuration classes

```java title="AppConfig.java"
@Configuration
@Import({PersistenceConfig.class, SecurityConfig.class, MessagingConfig.class})
public class AppConfig { }
```

Registering `AppConfig` alone now brings in all three. This is how you assemble an application from modules without relying on component scanning — useful when the classes are outside the scanned packages, when a module should be opt-in, and in tests that want only part of the configuration:

```java title="OrderRepositoryTest.java"
@SpringJUnitConfig(PersistenceConfig.class)   // just the persistence slice
class OrderRepositoryTest { /* ... */ }
```

Beans from one imported class can be injected into `@Bean` method parameters of another; the container resolves them by type regardless of which class declared them. Since Spring 4.2, `@Import` also accepts ordinary component classes, not only `@Configuration` classes.

### Selectors and registrars

`@Import` also accepts two kinds of programmatic hooks, which is how `@Enable...` annotations work:

- **`ImportSelector`** returns an array of class names to import, computed at runtime from the importing class's annotation metadata. A `DeferredImportSelector` runs after all other configuration has been processed; Spring Boot's `@EnableAutoConfiguration` uses one to load its candidate auto-configuration classes and evaluate their conditions last.
- **`ImportBeanDefinitionRegistrar`** receives the bean definition registry and registers definitions directly. Spring Data's `@EnableJpaRepositories` uses one to create a bean definition for each repository interface it finds.

```java title="EnableAuditing.java"
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(AuditingConfig.class)
public @interface EnableAuditing { }
```

Putting `@EnableAuditing` on any configuration class now imports `AuditingConfig`. A library can ship such an annotation so that consumers opt in with one line.

### Importing XML

```java title="AppConfig.java"
@Configuration
@ImportResource("classpath:legacy/payment-beans.xml")
public class AppConfig { }
```

Spring parses the XML file and registers its beans in the same container, so Java-configured beans can inject XML-defined ones and vice versa. This is the standard bridge when migrating an older application piece by piece.

## @Conditional Bean Registration {#c5-conditional-beans}

**Conditional registration** means a bean definition is registered only if some condition holds at startup: a property is set, a class is on the classpath, a profile is active, another bean is missing. The core mechanism is `@Conditional`, which takes one or more classes implementing `Condition`. It can be placed on a `@Bean` method, a `@Component`, or a whole `@Configuration` class (where it governs every bean inside).

### Writing a condition

```java title="OnLinuxCondition.java"
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

public class OnLinuxCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String os = context.getEnvironment().getProperty("os.name", "");
        return os.toLowerCase().contains("linux");
    }
}
```

```java title="WatcherConfig.java"
@Configuration(proxyBeanMethods = false)
public class WatcherConfig {

    @Bean
    @Conditional(OnLinuxCondition.class)
    public FileWatcher inotifyWatcher() { return new InotifyWatcher(); }
}
```

`ConditionContext` gives access to the `Environment` (properties and profiles), the bean factory (existing definitions), the class loader and the resource loader. `AnnotatedTypeMetadata` describes the annotated method or class, so one condition class can read attributes from a custom annotation. Conditions run while bean definitions are being *registered*, before any bean is created, so they must not try to obtain bean instances.

### @Profile is a condition

`@Profile("prod")` is defined as `@Conditional(ProfileCondition.class)`: the condition checks the active profiles in the environment. So profiles are a special case of conditional registration ([[c5-profiles]], [[c5-active-profiles]]):

```java title="CacheConfig.java"
@Configuration(proxyBeanMethods = false)
public class CacheConfig {

    @Bean
    @Profile("prod")
    public CacheManager redisCacheManager(RedisConnectionFactory cf) {
        return RedisCacheManager.create(cf);
    }

    @Bean
    @Profile("!prod")
    public CacheManager localCacheManager() {
        return new ConcurrentMapCacheManager("users");
    }
}
```

Exactly one `CacheManager` exists in any run, so consumers inject `CacheManager` without qualifiers.

### Spring Boot's condition annotations

Spring Boot adds a family of ready-made conditions in `org.springframework.boot.autoconfigure.condition`:

| Annotation | Registers the bean when |
|---|---|
| `@ConditionalOnClass(Name.class)` | The class is on the classpath |
| `@ConditionalOnMissingClass("…")` | The class is absent |
| `@ConditionalOnProperty(name = "x.enabled", havingValue = "true")` | The property has that value |
| `@ConditionalOnBean(Type.class)` | A bean of that type is already registered |
| `@ConditionalOnMissingBean` | No bean of the method's return type exists yet |
| `@ConditionalOnWebApplication` | The app is a web application |

`@ConditionalOnMissingBean` is the heart of Boot's "your beans win" behaviour: auto-configuration declares, say, an `ObjectMapper` only if you have not declared one. Because `OnBean` conditions depend on what has been registered *so far*, they are reliable only in auto-configuration classes, which Boot processes after all your configuration. In your own configuration classes, their outcome can depend on processing order — prefer properties or profiles there.

### Diagnosing conditions

Run a Spring Boot application with `--debug` (or `debug=true`) to print the **condition evaluation report**, which lists every auto-configuration and conditional bean with whether it matched and why. Actuator exposes the same information at `/actuator/conditions`.

## XML Configuration (Legacy) {#c5-xml-configuration}

Before Java configuration (introduced in Spring 3.0, 2009) and annotations, Spring applications were configured in **XML files** that listed bean definitions. XML configuration is still fully supported in Spring Framework 6, and you will meet it in older codebases, in some integration frameworks, and in interviews that ask how the container evolved. New code should use Java configuration.

### Reading an XML bean file

```xml title="applicationContext.xml"
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xmlns:context="http://www.springframework.org/schema/context"
       xsi:schemaLocation="
         http://www.springframework.org/schema/beans
         https://www.springframework.org/schema/beans/spring-beans.xsd
         http://www.springframework.org/schema/context
         https://www.springframework.org/schema/context/spring-context.xsd">

    <context:property-placeholder location="classpath:app.properties"/>

    <bean id="dataSource" class="com.zaxxer.hikari.HikariDataSource"
          destroy-method="close">
        <property name="jdbcUrl" value="${db.url}"/>
        <property name="maximumPoolSize" value="10"/>
    </bean>

    <bean id="orderRepository" class="com.example.shop.OrderRepository">
        <constructor-arg ref="dataSource"/>
    </bean>

    <context:component-scan base-package="com.example.shop.service"/>
</beans>
```

Each `<bean>` is a bean definition: `id` is the name, `class` the type to instantiate. `<property>` calls a setter (`setJdbcUrl`), `<constructor-arg>` passes a constructor argument; `value` supplies a literal (converted to the parameter type) and `ref` supplies another bean. `destroy-method` is explicit because, unlike `@Bean`, XML does not infer `close()` by default. The `context` namespace adds features such as placeholders and `<context:component-scan>`, the XML equivalent of `@ComponentScan`.

The same configuration in Java:

```java title="ShopConfig.java"
@Configuration(proxyBeanMethods = false)
@ComponentScan("com.example.shop.service")
@PropertySource("classpath:app.properties")
public class ShopConfig {

    @Bean
    public HikariDataSource dataSource(@Value("${db.url}") String url) {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(url);
        ds.setMaximumPoolSize(10);
        return ds;
    }

    @Bean
    public OrderRepository orderRepository(DataSource dataSource) {
        return new OrderRepository(dataSource);
    }
}
```

### Loading XML

A plain Spring program loads XML with `new ClassPathXmlApplicationContext("applicationContext.xml")`; a Java-configured application includes it with `@ImportResource`. In Spring Boot, `@ImportResource` on any configuration class is the supported route.

### Why XML lost

XML had real strengths: configuration was separate from code, could change without recompiling, and showed the whole wiring in one place. Its weaknesses decided the matter: class and property names are strings, so typos fail only at runtime and refactoring tools miss them; files grew to thousands of lines; and expressing conditional or computed configuration required custom namespaces. Java configuration keeps the "wiring in one place" benefit with compiler checking, and Spring Boot's externalized properties cover "change without recompiling" for values.

## How it works internally

All of this is driven by one `BeanFactoryPostProcessor`, `ConfigurationClassPostProcessor`, which runs at the start of `refresh()` before any ordinary bean is created:

1. It finds configuration candidates among registered definitions (the class passed to the context, or the Boot main class).
2. `ConfigurationClassParser` parses each one: `@PropertySource`, `@ComponentScan` (scanning may find more configuration classes, parsed recursively), `@Import` (including selectors), `@ImportResource`, and `@Bean` methods. `@Conditional` is evaluated at each step, so a skipped class contributes nothing.
3. `ConfigurationClassBeanDefinitionReader` turns the results into bean definitions; a `@Bean` method becomes a definition whose *factory method* is that method on the configuration bean.
4. Deferred import selectors (auto-configuration) are processed last.
5. Full-mode configuration classes have their bean class replaced by a CGLIB subclass via `ConfigurationClassEnhancer`.

Only after this do ordinary beans start being created, using those definitions.

## In real systems

- **Infrastructure configuration**: data sources, HTTP clients with timeouts (`RestClient.builder()...build()` in Spring Framework 6.1+), Jackson `ObjectMapper` customization, security filter chains — all declared as `@Bean`s, typically split by concern.
- **Spring Boot starters**: each starter's auto-configuration is a `@AutoConfiguration` class guarded by `@ConditionalOnClass` and `@ConditionalOnMissingBean`, listed in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
- **Feature flags at startup**: `@ConditionalOnProperty("features.new-pricing.enabled")` swaps an implementation without code changes.
- **Gradual migrations**: a legacy XML context imported with `@ImportResource` while modules move to Java configuration one at a time.

## Trade-offs and alternatives

Java configuration gives **explicit, type-checked wiring** at the cost of writing it. Large configuration classes become hard to read; split them by concern and keep each `@Bean` method thin, delegating complex construction to builders or factories. Full mode is convenient but hides a generated subclass; lite mode with parameter injection is more transparent and lighter. Conditions make configuration flexible but harder to reason about; the condition report is the remedy. Alternatives are component scanning for your own classes, Spring Boot properties for tuning auto-configured beans (often no `@Bean` is needed at all), and the programmatic `BeanDefinitionRegistryPostProcessor` or `GenericApplicationContext.registerBean` for fully dynamic registration.

## Common mistakes

1. **Calling `@Bean` methods from a lite-mode class** and getting several unmanaged instances. Inject through parameters.
2. **Making a full `@Configuration` class or its `@Bean` methods `final`/`private`.** CGLIB cannot override them; startup fails.
3. **Non-static `@Bean` methods for `BeanFactoryPostProcessor`s**, which break `@Value` in the same class.
4. **Calling a `@Bean` method from another class** (`new SecurityConfig().passwordEncoder()`), which bypasses the container entirely.
5. **`@ConditionalOnMissingBean` in application configuration**, where results depend on processing order.
6. **Duplicate bean names** across configuration classes: two `@Bean` methods named `objectMapper` collide, and Spring Boot by default refuses to override (`spring.main.allow-bean-definition-overriding=false`), failing startup.

## Interview perspective

**"What is the difference between `@Configuration` and `@Component` with `@Bean` methods?"** Both register the beans. `@Configuration` (full mode) is proxied by a CGLIB subclass, so a `@Bean` method calling another returns the container's singleton; in a `@Component` (lite mode) such a call creates a new object. Strong answers add `proxyBeanMethods = false` and parameter injection as the modern style.

**"How does Spring Boot auto-configuration work?"** Auto-configuration classes are listed in an imports file, loaded by a `DeferredImportSelector` from `@EnableAutoConfiguration`, processed after user configuration, and guarded by `@ConditionalOnClass`, `@ConditionalOnProperty` and `@ConditionalOnMissingBean` so user beans take precedence.

**"How is `@Profile` implemented?"** As `@Conditional(ProfileCondition.class)`.

**"When would you use `@Import` instead of component scanning?"** For opt-in modules, classes outside the scanned packages, library configuration, and focused test contexts.

## Practice

1. Rewrite the `RepoConfig` example so it is correct with `proxyBeanMethods = false`, and explain why your version no longer depends on the mode.
2. Write a `Condition` that matches only when a property `app.region` starts with `eu-`, and use it on a `@Bean` that registers a data-residency filter.
3. Create an `@EnableMetrics` annotation that imports a `MetricsConfig` class, and describe how a consumer application turns it on.
4. Translate this XML into Java configuration: a bean `mailer` of class `SmtpMailer` with properties `host="smtp.local"` and `port=2525`, and a bean `notifier` whose constructor takes `mailer`.

```quiz
Q: In a class annotated `@Component`, `@Bean` method `b()` calls `@Bean` method `a()`. What does `b` receive?
- [ ] The singleton bean `a` from the container
- [x] A new object from a plain Java call to `a()`, separate from the bean named `a`
- [ ] Startup fails, because `@Bean` methods are only allowed in `@Configuration` classes
- [ ] `null`, because `a` has not been created yet
> `@Component` classes run in lite mode: there is no CGLIB subclass to intercept the call, so `a()` executes normally and returns a fresh object the container does not manage. `@Bean` methods in a `@Component` are allowed and registered; only the inter-method semantics differ.
```

```quiz
Q: Why must `@Bean` methods in a full `@Configuration` class not be `final`?
- [ ] Final methods cannot return objects
- [x] Spring intercepts them by overriding them in a generated CGLIB subclass
- [ ] Final methods would make the bean immutable
- [ ] Spring calls `@Bean` methods through reflection, which ignores final methods
> Full mode works by subclassing the configuration class and overriding each non-static `@Bean` method so calls go to the container first. A final method cannot be overridden, so Spring rejects it at startup. Static methods are simply not intercepted.
```

```quiz
Q: How is `@Profile("prod")` implemented in Spring?
- [ ] As a special case in the component scanner
- [ ] As a `BeanPostProcessor` that discards beans after creation
- [x] As `@Conditional(ProfileCondition.class)`, evaluated before the bean definition is registered
- [ ] As a Spring Boot-only feature driven by auto-configuration
> `@Profile` is meta-annotated with `@Conditional`; `ProfileCondition` checks the active profiles. Conditions run at registration time, so a non-matching bean is never defined, never created. It is core Spring, not Boot-specific.
```

## Quick revision {#quick-revision}

- `@Bean` method = factory method; return value registered as a bean, named after the method; parameters are injected like constructor arguments.
- `@Bean` attributes: names/aliases, `initMethod`, `destroyMethod` (default `(inferred)`), `autowireCandidate`; plus `@Scope`, `@Primary`, `@Qualifier`, `@Lazy`, `@DependsOn`.
- `static @Bean` for `BeanFactoryPostProcessor`/`BeanPostProcessor`; static methods are not proxied.
- Full mode (`@Configuration`, `proxyBeanMethods = true`): CGLIB subclass, inter-bean calls return container beans; class and methods not final/private.
- Lite mode (`@Component`, plain class, `proxyBeanMethods = false`): calls are plain Java; inject via parameters. Boot auto-config uses lite mode.
- `@Import`: configuration classes, components, `ImportSelector`, `DeferredImportSelector`, `ImportBeanDefinitionRegistrar`; basis of `@Enable…`. `@ImportResource` for XML.
- `@Conditional(Condition)` evaluated at registration; `@Profile` = `@Conditional(ProfileCondition)`; Boot `@ConditionalOnClass/Property/Bean/MissingBean`; OnBean reliable only in auto-config; `--debug` condition report.
- XML: `<bean id class>`, `<property>` (setter), `<constructor-arg>`, `value` vs `ref`, `destroy-method` explicit, `<context:component-scan>`; still supported, legacy.
- Processed by `ConfigurationClassPostProcessor` before any ordinary bean exists.

## Key takeaways {#key-takeaways}

- `@Bean` methods let you register objects you cannot annotate, with full control over construction.
- Full `@Configuration` uses a generated subclass so that inter-bean method calls return singletons; lite mode does not.
- Injecting dependencies through `@Bean` method parameters is correct in both modes and is the modern style.
- `@Import` and `@Enable…` annotations compose configuration modules explicitly; `@ImportResource` bridges to XML.
- Conditional registration, including profiles and all of Spring Boot's auto-configuration, decides which bean definitions exist before any bean is created.
