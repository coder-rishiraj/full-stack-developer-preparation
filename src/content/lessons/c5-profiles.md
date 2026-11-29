---
summary: Profiles let one Spring application build a different set of beans and load different configuration in each environment, decided at startup rather than at compile time. You will learn how profiles are activated, how the Environment resolves properties from layered sources, and how @Value, @PropertySource and SpEL pull those values into your beans.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how @Profile decides whether a bean definition is registered, including the default profile and profile expressions
  - Activate profiles through properties, environment variables, command-line arguments, tests and code, and predict which wins
  - Trace how the Environment resolves a property through an ordered chain of property sources
  - Inject configuration with @Value placeholders and defaults, and add property files with @PropertySource
  - Distinguish ${...} placeholders from #{...} SpEL expressions and choose when each is appropriate
---

## Introduction

A typical backend runs in at least three places: on a developer's laptop, in a staging environment and in production. The code is the same, but the surroundings are not. On the laptop you want an in-memory H2 database, debug logging and an email sender that only prints messages. In production you want PostgreSQL, quiet logs and a real SMTP server. The connection URLs, pool sizes, timeouts and API keys differ in every environment.

There are bad ways to handle this. You can scatter `if (env.equals("prod"))` checks through the code, which mixes deployment decisions into business logic and is easy to get wrong. Or you can build a different JAR per environment, which means the artifact you tested in staging is not the artifact you ship. The rule that mature teams follow is **one artifact, many environments**: build once, and let the environment decide behaviour at startup.

Spring supports that rule with two related features. A **profile** is a named label, such as `dev`, `test` or `prod`, that you attach to bean definitions; at startup Spring registers only the beans whose profile is active. The **Environment** is the object that knows which profiles are active and answers questions like "what is `db.url`?" by searching an ordered list of property sources: command-line arguments, environment variables, property files and so on. On top of the Environment sit the injection tools you use every day: `@Value("${db.url}")` to copy a property into a bean, `@PropertySource` to add a property file, and `#{...}` expressions for the rare value that has to be computed.

This lesson covers all four pieces. They show up in every Spring Boot service you will work on: the `application-prod.yml` file, the `SPRING_PROFILES_ACTIVE` variable in a Kubernetes manifest, the `@ActiveProfiles("test")` on an integration test.

## Before you start

- **Beans and the container** — profiles decide which bean definitions are registered, so you need to know what a bean definition is. See [[c5-beans]] and [[c5-applicationcontext]].
- **Java configuration** — `@Profile` is usually placed on `@Configuration` classes and `@Bean` methods. See [[c5-configuration]].
- **Dependency injection** — `@Value` is a form of injection; the same constructor-versus-field reasoning applies. See [[c5-di]].
- **Conditional beans** — `@Profile` is one specific kind of condition. See [[c5-conditional-beans]] for the general mechanism.

## The intuition

Think of a theatre company touring with one production. The script and the actors never change, but each venue has a different stage. Before each show, the stage manager reads a sheet that says "this venue: small stage, no orchestra pit". Props marked *large-stage only* stay in the truck; everything unmarked is always used. The sheet is the set of active profiles, the marked props are profile-specific beans, and the unmarked props are ordinary beans.

The venue sheet also lists facts: the stage width, the house lights' channel. When a stagehand needs one, they ask the stage manager, who checks the venue's own notes first, then the touring company's defaults. That is the Environment: a single place to ask, backed by several sources searched in a fixed order.

The analogy has one limit. In Spring, a bean whose profile is inactive is not merely unused — it never exists. Its definition is skipped before any object is created, so nothing can inject it, and its constructor never runs.

## Profiles

A profile is attached with the `@Profile` annotation. Spring evaluates it while it reads bean definitions, before any bean is created. If the expression is false, the definition is dropped.

```java title="EmailConfig.java"
public interface EmailSender {
    void send(String to, String body);
}

@Component
@Profile("prod")
class SmtpEmailSender implements EmailSender {
    @Override
    public void send(String to, String body) {
        // talks to the real mail server
    }
}

@Component
@Profile("!prod")
class LoggingEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(String to, String body) {
        log.info("Would send to {}: {}", to, body);
    }
}
```

With `prod` active, only `SmtpEmailSender` is registered. With any other combination — `dev`, `test`, or nothing at all — only `LoggingEmailSender` is. Exactly one `EmailSender` exists in every case, so a class that injects `EmailSender` works everywhere without knowing which one it got. That is the payoff: the decision lives in one annotation per implementation, not in the code that uses them.

`@Profile` can go in three places:

| Placement | Effect |
|---|---|
| On a `@Component` class (or `@Service`, `@Repository`, …) | That one scanned bean is registered only when the expression matches |
| On a `@Configuration` class | None of its `@Bean` methods are processed unless it matches — a whole module switched on or off |
| On a `@Bean` method | That single factory method is conditional |

A bean with **no** `@Profile` belongs to no profile and is always registered. Most beans in an application should be like this; profiles are for the few that genuinely differ between environments.

### Profile expressions

Since Spring 5.1, the value of `@Profile` is an expression. The operators are `!` (not), `&` (and) and `|` (or), with parentheses for grouping.

| Expression | Registered when |
|---|---|
| `"prod"` | `prod` is active |
| `"!prod"` | `prod` is not active (including when no profile is set) |
| `"dev \| staging"` | either is active |
| `"prod & eu"` | both are active |
| `"prod & (eu \| us)"` | `prod` and at least one region |

Listing several values, `@Profile({"dev", "staging"})`, means OR — the same as `"dev | staging"`. Mixing `&` and `|` without parentheses, as in `"a & b | c"`, is rejected with an error at startup rather than silently given a precedence, because the reader's intent would be ambiguous.

> [!WARNING] Do not put @Profile on the main application class
> `@SpringBootApplication` is itself a `@Configuration` class that triggers component scanning. A `@Profile("prod")` on it switches off scanning and auto-configuration for every other profile, which usually leaves an application that starts with almost no beans.

### Profiles are not only for beans

In Spring Boot, profiles also select **configuration files**. Next to `application.yml`, Boot loads `application-{profile}.yml` (or `.properties`) for each active profile, and values there override the base file. Boot 2.4 and later can also put profile-specific sections inside one YAML file with `spring.config.activate.on-profile`:

```yaml title="application.yml"
spring:
  datasource:
    url: jdbc:h2:mem:devdb
logging:
  level:
    com.example: DEBUG
---
spring:
  config:
    activate:
      on-profile: prod
  datasource:
    url: ${DATABASE_URL}
logging:
  level:
    root: WARN
```

The `---` separates documents. The second document applies only when `prod` is active; when it applies, its values override the first document's. The `${DATABASE_URL}` placeholder is resolved from the operating system environment, which keeps the real URL and password out of the repository. Before Boot 2.4 the property was called `spring.profiles` inside the document; that form is deprecated.

In practice, most environment differences are just **different values** (URLs, sizes, timeouts) and belong in these files. `@Profile` on beans is for **different behaviour** — a different implementation class. Keeping that distinction stops a codebase from accumulating dozens of near-identical profile-specific beans.

## Active & Default Profiles {#c5-active-profiles}

An **active profile** is a profile name that Spring treats as switched on for this run of the application. Any number can be active at once, and `@Profile` expressions are evaluated against that set. If none is set explicitly, Spring falls back to the **default profiles**, which out of the box is a single profile literally named `default`.

### Ways to activate profiles

The underlying property is `spring.profiles.active`, a comma-separated list. Because Spring reads it through the Environment, you can set it from any property source:

| Where | Example | Typical use |
|---|---|---|
| Environment variable | `SPRING_PROFILES_ACTIVE=prod,eu` | Containers, Kubernetes, CI |
| Command-line argument (Boot) | `java -jar app.jar --spring.profiles.active=prod` | Manual runs, scripts |
| JVM system property | `java -Dspring.profiles.active=prod -jar app.jar` | Application servers, IDE run configs |
| `application.properties` | `spring.profiles.active=dev` | A local default (see the warning below) |
| Test annotation | `@ActiveProfiles("test")` | Integration tests |
| Code, before refresh | `context.getEnvironment().setActiveProfiles("prod")` | Plain Spring bootstrapping |

The environment variable works because Spring Boot's **relaxed binding** maps `SPRING_PROFILES_ACTIVE` (upper case, underscores) to `spring.profiles.active`. When the property is set in several places, the source with higher precedence wins outright — the lists are not merged. A command-line `--spring.profiles.active=staging` replaces whatever the file says.

> [!WARNING] A committed `spring.profiles.active=prod` is a trap
> If `application.properties` in the repository activates `prod`, every developer and every test run starts in production mode unless they override it — sometimes pointing at real systems. Keep the committed default harmless (`dev`, or nothing), and set `prod` only in the production deployment.

In a plain Spring application without Boot, you must set profiles **before** the context refreshes, because bean definitions are filtered during refresh:

```java title="Main.java (plain Spring)"
var ctx = new AnnotationConfigApplicationContext();
ctx.getEnvironment().setActiveProfiles("prod");
ctx.register(AppConfig.class);
ctx.refresh();
```

Calling `setActiveProfiles` after `refresh()` changes what the Environment reports but does not register or remove any beans.

### The default profile

When no profile is active, Spring uses the default profiles instead. A bean marked `@Profile("default")` is registered **only** when nothing else is active; as soon as you activate `dev`, the `default` profile turns off. This makes `default` useful for a safe fallback, but it surprises people who expect it to mean "always". You can rename the fallback with `spring.profiles.default=local`.

This table shows which of three beans exist under different activations:

| Active profiles | `@Profile("default")` | `@Profile("dev")` | no `@Profile` |
|---|---|---|---|
| none set | registered | — | registered |
| `dev` | — | registered | registered |
| `dev,eu` | — | registered | registered |

A common production failure follows from this: if every implementation of an interface carries a profile and the deployment forgets to set one, only `default` is active, none of them match, and startup fails with `NoSuchBeanDefinitionException`. The `!prod` pattern from the earlier example avoids it, because "not prod" is true when nothing is set.

### Groups and includes (Spring Boot)

Boot 2.4 added **profile groups**: one name that expands to several.

```yaml title="application.yml"
spring:
  profiles:
    group:
      production: "prod,postgres,metrics"
```

Activating `production` activates all three. Groups replaced the older pattern of setting `spring.profiles.include` inside a profile-specific file. Since Boot 2.4 you also cannot set `spring.profiles.active` or `spring.profiles.include` inside a profile-specific document — Boot reports an error, because a profile activating further profiles made the loading order hard to reason about. Groups are covered further in [[c6-profiles-groups]].

### Checking profiles in code

Occasionally code needs to ask which profiles are active — for example a startup banner, or a guard that refuses to run a data-wiping job in production:

```java title="DangerousJob.java"
@Component
class DangerousJob {
    private final Environment env;

    DangerousJob(Environment env) {
        this.env = env;
    }

    void wipeTestData() {
        if (env.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("Refusing to wipe data in prod");
        }
        // ...
    }
}
```

`Profiles.of(...)` accepts the same expression syntax as `@Profile`. `env.getActiveProfiles()` returns the explicitly active names (an empty array when the default is in use). Prefer `@Profile` on beans over these checks; a runtime `if` on profile names is the scattered-conditional problem that profiles were meant to remove.

### Profiles in tests

`@ActiveProfiles` sets the profiles for a Spring test context:

```java title="OrderServiceIT.java"
@SpringBootTest
@ActiveProfiles("test")
class OrderServiceIT {
    @Autowired
    EmailSender emailSender;   // the logging sender, because "test" is not "prod"
}
```

Spring's test framework caches application contexts and reuses them between test classes with the same configuration. The active profiles are part of the cache key, so test classes with different `@ActiveProfiles` values each build their own context — correct, but slower. Settling on one or two test profiles keeps the suite fast. See [[c5-spring-core-testing]].

## Environment Abstraction {#c5-environment-abstraction}

The **Environment** is the Spring interface that models the application's surroundings. It has two jobs. The first is **profiles**: it holds the active and default profile sets you just saw. The second is **properties**: it answers "what is the value of this key?" by searching a list of **property sources**. Every `@Value`, every `application.yml` entry and every `@ConfigurationProperties` class ultimately reads from it.

### Property sources and their order

A **property source** is a named collection of key-value pairs: the JVM system properties, the operating system environment variables, a `.properties` file, the command-line arguments. The Environment keeps them in an ordered list, the `MutablePropertySources`. To look up a key, it asks each source in turn and returns the **first** value it finds. Earlier sources therefore override later ones, and nothing is merged.

A plain Spring `StandardEnvironment` starts with two sources:

1. `systemProperties` — values from `-Dkey=value` and `System.getProperties()`.
2. `systemEnvironment` — the operating system environment variables.

Spring Boot adds many more. The simplified order, highest precedence first, is:

1. Properties set by tests (`@TestPropertySource`, `@SpringBootTest(properties = ...)`).
2. Command-line arguments (`--server.port=9090`).
3. `SPRING_APPLICATION_JSON` (inline JSON in an environment variable or system property).
4. Java system properties (`-D...`).
5. OS environment variables.
6. Profile-specific files: `application-{profile}.yml` outside the JAR, then inside it.
7. `application.yml` outside the JAR, then inside it.
8. `@PropertySource` files on your `@Configuration` classes.
9. Defaults set with `SpringApplication.setDefaultProperties`.

The full list has more entries and is in [[c6-property-source-order]]. The shape to remember: **things set at deploy time (arguments, environment variables) beat things packaged in the JAR**, and profile-specific files beat the base file. That ordering is what makes "one artifact, many environments" work: the JAR carries sensible defaults, and the deployment overrides only what differs.

### A model of the lookup

The program below is not Spring; it models what the Environment does with four sources, using plain Java so you can run it and change the order.

```java title="PropertyLookup.java"
import java.util.*;
import java.util.regex.*;

public class PropertyLookup {
    // One named source of key/value pairs, like Spring's PropertySource.
    record Source(String name, Map<String, String> values) {}

    static final List<Source> sources = new ArrayList<>();

    // Earlier sources win: the first one that contains the key answers.
    static String getProperty(String key) {
        for (Source s : sources) {
            if (s.values().containsKey(key)) {
                return s.values().get(key);
            }
        }
        return null;
    }

    // Replaces ${key} and ${key:default}, like Environment.resolvePlaceholders.
    static String resolve(String text) {
        Matcher m = Pattern.compile("\\$\\{([^:}]+)(?::([^}]*))?}").matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = getProperty(m.group(1));
            if (value == null) value = m.group(2);
            if (value == null) throw new IllegalArgumentException(
                "Could not resolve placeholder '" + m.group(1) + "'");
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }

    public static void main(String[] args) {
        sources.add(new Source("commandLineArgs", Map.of("server.port", "9090")));
        sources.add(new Source("systemEnvironment", Map.of("db.host", "prod-db")));
        sources.add(new Source("application-prod", Map.of("db.host", "staging-db",
            "server.port", "8443", "pool.size", "20")));
        sources.add(new Source("application", Map.of("server.port", "8080",
            "pool.size", "5", "app.name", "shop")));

        System.out.println("server.port = " + getProperty("server.port"));
        System.out.println("db.host     = " + getProperty("db.host"));
        System.out.println("pool.size   = " + getProperty("pool.size"));
        System.out.println(resolve("${app.name} on ${db.host}:${db.port:5432}"));
        try {
            resolve("${mail.host}");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

```output
server.port = 9090
db.host     = prod-db
pool.size   = 20
shop on prod-db:5432
Could not resolve placeholder 'mail.host'
```

Walk through each line. `server.port` is defined in three sources, and the command line is first, so `9090` wins even though two files say otherwise. `db.host` comes from the environment variable, beating the value someone left in `application-prod`. `pool.size` is not on the command line or in the environment, so the profile file answers with `20`, overriding the base file's `5`. The placeholder line shows defaults: `db.port` exists nowhere, so the text after the colon, `5432`, is used. The last line shows what happens to a placeholder with no value and no default: an error naming the key. Spring's message for this case begins with the same words.

### Using the Environment directly

You can inject `Environment` like any bean and query it:

```java title="StartupInfo.java"
@Component
class StartupInfo {
    StartupInfo(Environment env) {
        String name = env.getProperty("app.name", "unnamed");
        int pool = env.getProperty("pool.size", Integer.class, 10);
        String url = env.getRequiredProperty("spring.datasource.url");
        String banner = env.resolvePlaceholders("Starting ${app.name} on port ${server.port:8080}");
        // ...
    }
}
```

`getProperty(key)` returns `null` when the key is missing; the overload with a default returns the default instead. The typed overload converts the string with Spring's conversion service, so `"20"` becomes an `Integer` — and a value like `"twenty"` fails with a conversion error. `getRequiredProperty` throws `IllegalStateException` when the key is missing, which is what you want for values that have no sensible default. `resolvePlaceholders` replaces `${...}` in a string and leaves unresolvable placeholders untouched; `resolveRequiredPlaceholders` throws instead.

Application code rarely injects `Environment` for ordinary settings: `@Value` and, in Boot, `@ConfigurationProperties` are clearer and easier to test. The Environment is the right tool for infrastructure code that does not know its keys in advance, such as a library that reads `"feature." + name + ".enabled"`.

### Adding property sources programmatically

Framework and library code sometimes needs to add a source — values fetched from a secrets manager at startup, for example. `ConfigurableEnvironment.getPropertySources()` exposes the list with `addFirst`, `addLast`, `addBefore` and `addAfter`, so you choose the precedence explicitly. In Boot, the supported hook for this is an `EnvironmentPostProcessor`, which runs before the context is created; adding sources from an ordinary bean is too late for beans that were already configured.

## @Value & @PropertySource {#c5-value-propertysource}

`@Value` is an annotation that tells Spring to inject a value — usually a configuration property — into a field, a setter parameter or a constructor parameter. `@PropertySource` is an annotation on a `@Configuration` class that adds a `.properties` file to the Environment so those values can be found. Together they are the core-Spring way to get configuration into beans.

### Placeholders and defaults

The usual form is a **property placeholder**, `${key}`:

```java title="PaymentClient.java"
@Component
class PaymentClient {
    private final String baseUrl;
    private final Duration timeout;
    private final int retries;

    PaymentClient(@Value("${payments.base-url}") String baseUrl,
                  @Value("${payments.timeout:5s}") Duration timeout,
                  @Value("${payments.retries:3}") int retries) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
        this.retries = retries;
    }
}
```

Spring resolves each placeholder against the Environment, then converts the resulting string to the parameter type. `payments.base-url` has no default, so if it is missing the context fails to start — a deliberate choice, because a payment client without a URL is useless and the error at startup is far better than one at the first payment. `payments.timeout:5s` uses `5s` when the key is absent. Converting `"5s"` to a `Duration` relies on Spring Boot's conversion service, which accepts both `5s` and the ISO-8601 form `PT5S`; in a plain Spring application, check which conversions your context registers or inject a `String` and parse it yourself. A missing key with an empty default, `${key:}`, injects an empty string.

Constructor injection, as here, is preferred for the same reasons as with other dependencies: the fields can be `final`, and a unit test can construct `PaymentClient` with plain values and no Spring at all. Field injection (`@Value` on a field) works but hides the configuration a class needs. `@Value` on a `static` field is not injected (Spring logs a message and skips it), because Spring injects instances, not classes.

### Who resolves placeholders

Placeholder resolution in `@Value` is performed by an **embedded value resolver** registered with the bean factory. In Spring Boot it is set up for you, and an unresolvable placeholder without a default fails startup. In plain Spring, the standard way is to declare a `PropertySourcesPlaceholderConfigurer`:

```java title="AppConfig.java (plain Spring)"
@Configuration
@PropertySource("classpath:app.properties")
class AppConfig {
    @Bean
    static PropertySourcesPlaceholderConfigurer placeholders() {
        return new PropertySourcesPlaceholderConfigurer();
    }
}
```

The method is `static` because the configurer is a `BeanFactoryPostProcessor`: it must exist before ordinary beans, including `AppConfig` itself, are created ([[c5-beanfactory-post-processor]]). Without any configurer, Spring 4.3 and later fall back to a lenient resolver that leaves an unresolvable `${...}` as literal text — so a typo injects the string `"${payments.base-url}"` instead of failing. Declaring the configurer makes the failure loud.

### @PropertySource

`@PropertySource` adds a file to the Environment's list of sources:

```java title="PaymentsConfig.java"
@Configuration
@PropertySource("classpath:payments.properties")
@PropertySource(value = "file:/etc/shop/payments.properties", ignoreResourceNotFound = true)
class PaymentsConfig {
}
```

The location uses resource prefixes: `classpath:` for files packaged in the JAR, `file:` for the filesystem ([[c5-resource-loader]] explains them). The annotation is repeatable. A file added later by `@PropertySource` takes precedence over one added earlier, so the optional file under `/etc` overrides the packaged one here. `ignoreResourceNotFound = true` makes a missing file acceptable; without it, startup fails. Locations may contain placeholders resolved against sources already present, such as `"file:${config.dir}/payments.properties"`.

Three limits matter in practice. First, `@PropertySource` supports `.properties` and XML properties files; YAML needs a custom `factory`. Second, in Spring Boot these sources are added late — after `application.yml` and environment variables — so they act as low-precedence defaults, and they are not available to properties read very early in startup, such as `logging.*` or `spring.main.*`. Third, a missing file mentioned without `ignoreResourceNotFound` is a startup error, which is usually the behaviour you want for required configuration.

In a Spring Boot application you rarely need `@PropertySource`: put values in `application.yml`, and for grouped settings prefer `@ConfigurationProperties` ([[c6-configuration-properties]]), which binds a whole prefix to a typed, validated class instead of many separate `@Value` strings.

### @Value or @ConfigurationProperties

| | `@Value` | `@ConfigurationProperties` (Boot) |
|---|---|---|
| Granularity | One key per annotation | A whole prefix bound to an object |
| Typos | Found only when that key is resolved | Binding plus `@Validated` reports problems at startup |
| Relaxed binding | Limited | Full (`base-url`, `baseUrl`, `BASE_URL`) |
| SpEL | Supported | Not supported |
| Best for | One or two isolated values | Any group of related settings |

## SpEL in Injection Points {#c5-spel-injection}

The **Spring Expression Language (SpEL)** is a small expression language that Spring evaluates at runtime. In an injection point it is written `#{...}` — note the `#` — and, unlike a `${...}` placeholder, it is not a lookup but a computation: it can call methods, reference other beans, do arithmetic and use conditional operators.

### Placeholders versus expressions

The two syntaxes look alike and are often confused:

| Syntax | What it does | Example |
|---|---|---|
| `${key}` | Looks up a property in the Environment | `${server.port}` |
| `${key:default}` | Lookup with fallback | `${server.port:8080}` |
| `#{expression}` | Evaluates SpEL | `#{2 * 60}` |
| `#{'${key}'}` | Placeholder resolved first, then the result used inside SpEL | `#{'${app.tags}'.split(',')}` |

The order in the last row matters: Spring resolves `${...}` placeholders in the annotation's string first, then evaluates `#{...}` on the result. In `#{'${app.tags}'.split(',')}`, the placeholder becomes, say, `a,b,c`; the quotes make it a SpEL string literal; and `.split(',')` calls `String.split`. Without the quotes, SpEL would try to parse `a,b,c` as an expression and fail.

### What SpEL can reference

```java title="CacheSettings.java"
@Component
class CacheSettings {
    @Value("#{systemProperties['user.region'] ?: 'eu'}")
    String region;

    @Value("#{${cache.ttl-minutes:10} * 60}")
    long ttlSeconds;

    @Value("#{pricingService.defaultCurrency}")
    String currency;

    @Value("#{T(java.lang.Runtime).getRuntime().availableProcessors() * 2}")
    int workerThreads;

    @Value("#{environment['feature.beta'] == 'true'}")
    boolean betaEnabled;
}
```

Each line uses a different capability:

- `systemProperties` and `systemEnvironment` are predefined variables holding the JVM system properties and OS environment. `?:` is the **Elvis operator**: if the left side is `null`, use the right side.
- `${cache.ttl-minutes:10}` is resolved to a number first, and SpEL multiplies it. This is one of the few good reasons for SpEL in `@Value`: deriving a value from a property.
- `pricingService.defaultCurrency` refers to the bean named `pricingService` and reads its `defaultCurrency` property through its getter. The bean must exist; this creates a dependency the reader cannot see in the constructor.
- `T(java.lang.Runtime)` refers to a class, so its static methods can be called.
- `environment` refers to the Environment bean, and `==` compares values.

SpEL also has a safe-navigation operator, `?.`, which returns `null` instead of throwing when the left side is `null` (`#{pricingService.config?.region}`), and collection selection and projection (`list.?[active]`, `list.![name]`). The same language appears in `@EventListener(condition = ...)`, `@Cacheable(key = ...)` and Spring Security's `@PreAuthorize` — see [[c5-event-listener]].

### When not to use it

SpEL in configuration is code inside a string. The compiler does not check it, refactoring tools do not rename inside it, and errors appear only when the bean is created, as `SpelEvaluationException` or `SpelParseException` wrapped in a bean creation failure. A computation such as `availableProcessors() * 2` is clearer as ordinary Java in a constructor or a `@Bean` method, where it can be tested and debugged.

A reasonable rule: use `${...}` for configuration, and reach for `#{...}` only for a small derivation — a default from a system property, a unit conversion — that would otherwise need a separate configuration class. Never evaluate SpEL built from user input: expressions can call arbitrary methods, and doing so is a remote-code-execution vulnerability.

## How it works internally

Profiles and properties are processed at different moments of startup, which explains most of their behaviour.

```mermaid title="Where profiles and properties are applied during startup"
flowchart TD
  A["Create Environment"] --> B["Add property sources: args, env vars, files"]
  B --> C["Determine active profiles from spring.profiles.active"]
  C --> D["Load application-{profile} files (Boot)"]
  D --> E["Read bean definitions: scanning, @Configuration"]
  E --> F{"@Profile matches?"}
  F -->|yes| G["Register bean definition"]
  F -->|no| H["Skip definition"]
  G --> I["BeanFactoryPostProcessors run"]
  I --> J["Create singletons: resolve @Value, evaluate SpEL"]
```

1. **The Environment is built first.** In Boot, `SpringApplication` creates it and adds the command line, system properties and environment variables before reading any configuration file.
2. **Active profiles are decided.** Spring reads `spring.profiles.active` through the Environment, so any source can set it. In Boot, this then drives which `application-{profile}` files are loaded and added as sources.
3. **Bean definitions are read.** `@Profile` is meta-annotated with `@Conditional(ProfileCondition.class)`. When the `ConfigurationClassPostProcessor` and component scanner meet a candidate, `ProfileCondition` calls `environment.acceptsProfiles(...)` with the annotation's expression. A false result means the definition is never registered. This is why profiles cost nothing at runtime: the decision is made once.
4. **Bean factory post-processors run.** `PropertySourcesPlaceholderConfigurer` registers the embedded value resolver used for `${...}`, and `@PropertySource` files have already been added to the Environment by the configuration class processing.
5. **Beans are created.** When Spring injects a parameter or field marked `@Value`, `AutowiredAnnotationBeanPostProcessor` (or constructor resolution) takes the annotation's string, resolves placeholders through the embedded value resolver, evaluates any `#{...}` with the bean factory's `StandardBeanExpressionResolver`, and converts the result to the target type with the `TypeConverter` and conversion service.

Two consequences follow. Changing a property after startup does not change values already injected with `@Value`, because injection happens once at creation (Spring Cloud's `@RefreshScope` exists to recreate beans for that reason). And a `@Profile` on a bean cannot depend on a property defined in a profile-specific file that the same profile loads — profiles are settled before those files matter for bean registration.

## Worked example: one service, three environments

Here is a small but realistic configuration for a notification service. It needs a message store and an email sender, and the store and sender differ by environment.

```java title="NotificationConfig.java"
@Configuration
class NotificationConfig {

    @Bean
    @Profile("prod")
    EmailSender smtpSender(@Value("${mail.host}") String host,
                           @Value("${mail.port:587}") int port) {
        return new SmtpEmailSender(host, port);
    }

    @Bean
    @Profile("!prod")
    EmailSender loggingSender() {
        return new LoggingEmailSender();
    }

    @Bean
    NotificationService notificationService(EmailSender sender,
                                            @Value("${notify.batch-size:50}") int batchSize) {
        return new NotificationService(sender, batchSize);
    }
}
```

```yaml title="application.yml"
notify:
  batch-size: 20
---
spring:
  config:
    activate:
      on-profile: prod
notify:
  batch-size: 200
mail:
  host: smtp.internal
```

Trace three startups:

| Startup | Active profiles | `EmailSender` bean | `batchSize` | Why |
|---|---|---|---|---|
| `java -jar app.jar` | `default` | `loggingSender` | 20 | `!prod` matches; base document sets 20 |
| `SPRING_PROFILES_ACTIVE=prod` | `prod` | `smtpSender` (host `smtp.internal`, port 587) | 200 | prod document overrides; port uses the default |
| `SPRING_PROFILES_ACTIVE=prod` and `NOTIFY_BATCH_SIZE=500` | `prod` | `smtpSender` | 500 | the environment variable outranks every file |

Now the edge cases. If someone runs with `prod` but deletes the `mail.host` line, startup fails while creating `smtpSender`, naming the missing placeholder — better than a mail failure at 3 a.m. If someone activates `prod` and `dev` together, the result is still one sender, because `!prod` is false; had the second bean been `@Profile("dev")`, both would register, and injection of `EmailSender` would fail with `NoUniqueBeanDefinitionException` (see [[c5-multiple-candidates]]). `NotificationService` itself has no profile and no idea which environment it is in — the goal of the whole design.

These Spring snippets were not run for this lesson (no Spring runtime was available); the behaviour described follows the Spring Framework 6 and Spring Boot 3 reference documentation.

## In real systems

In production Spring Boot services, the pattern is consistent. The JAR contains `application.yml` with local-friendly defaults and perhaps `application-prod.yml` with non-secret production values. The deployment — a Kubernetes manifest, a Helm chart, an ECS task definition — sets `SPRING_PROFILES_ACTIVE` and supplies secrets as environment variables or mounted files, often from a secrets manager. Nothing secret is committed. Boot logs the active profiles at startup (`The following 1 profile is active: "prod"`), and the Actuator `/actuator/env` endpoint (secured, with values sanitised) shows which source supplied each property, which is the fastest way to answer "why is this value wrong?".

Teams usually keep profiles few and coarse: an environment profile (`dev`, `test`, `prod`) and sometimes an infrastructure profile (`kafka`, `postgres`). Feature switches go through `@ConditionalOnProperty` ([[c6-conditional-annotations]]) or a feature-flag service, because flags change independently of environments and need finer control. Integration tests typically use `@ActiveProfiles("test")` together with Testcontainers or embedded infrastructure.

## Trade-offs and alternatives

Profiles give you a single deployable artifact, clear separation of environment-specific beans and zero runtime cost. Their weakness is that behaviour becomes implicit: reading a class does not tell you which beans exist in production. Overused, they multiply — `prod-eu-kafka-legacy` — and every combination becomes a configuration nobody has tested.

| Need | Better tool |
|---|---|
| Same beans, different values | Externalised properties, no profile at all |
| Turn one feature on or off | `@ConditionalOnProperty` or a feature-flag service |
| Bean depends on a class being present | `@ConditionalOnClass` (Boot auto-configuration) |
| Configuration shared across many services | A config server (Spring Cloud Config) or platform-level config |
| Secrets | Environment variables, mounted secret files, a vault — never committed profile files |

`@Value` is simple and works anywhere, but scattered string keys are hard to discover; `@ConfigurationProperties` is better for groups. SpEL is powerful but unchecked; keep it rare.

## Common mistakes

- **Forgetting to activate any profile in production.** If all implementations are profile-scoped, the app fails to start or runs with dev beans. Set `SPRING_PROFILES_ACTIVE` explicitly in the deployment and use `!prod` for safe defaults.
- **Assuming `default` is always active.** It is active only when nothing else is. Beans that must always exist need no `@Profile`.
- **Committing `spring.profiles.active=prod`.** Every developer and test inherits it. Keep committed defaults harmless.
- **Misspelling a profile name.** `@Profile("production")` with `prod` active silently drops the bean, and `application-production.yml` is silently not loaded. Spring does not validate profile names.
- **Using `$` where `#` was meant, or the reverse.** `@Value("#{server.port}")` tries to read a bean called `server`; `@Value("${2 * 60}")` looks for a property literally named `2 * 60`.
- **Expecting `@Value` on a static field to work.** It is skipped. Inject into an instance field or constructor.
- **Relying on a lenient resolver in plain Spring.** Without `PropertySourcesPlaceholderConfigurer`, a typo injects the literal `${...}` text. Declare the configurer as a `static` `@Bean`.
- **Storing secrets in profile files.** `application-prod.yml` in git is visible to everyone with repository access. Reference `${DB_PASSWORD}` and supply it at deploy time.

## Interview perspective

**"How do Spring profiles work?"** A strong answer says that `@Profile` is a condition evaluated against the Environment's active profiles while bean definitions are read; non-matching definitions are never registered. Mention activation via `spring.profiles.active` or `SPRING_PROFILES_ACTIVE`, the `default` fallback, expressions like `!prod`, and Boot's `application-{profile}.yml`.

**"What happens if no profile is set?"** The `default` profile is active. Beans with no `@Profile` and beans with `@Profile("default")` or a negation like `!prod` register; beans requiring a specific profile do not. If that leaves an interface with no implementation, startup fails with `NoSuchBeanDefinitionException`.

**"Profile versus `@ConditionalOnProperty`?"** Profiles are coarse environment bundles; `@ConditionalOnProperty` guards one bean on one property and suits feature toggles.

**"Why does an environment variable override `application.yml`?"** Because the Environment searches property sources in order and OS environment variables come before packaged files. Strong candidates explain the design reason: deploy-time settings must override build-time defaults.

**"Difference between `${}` and `#{}`?"** Lookup versus evaluation; placeholders are resolved first, so they can be embedded in SpEL. Mention that SpEL is unchecked and must never be built from user input.

## Practice

1. Write two `Clock`-like beans, `FixedClock` for `test` and `SystemClock` otherwise, so that exactly one exists under every activation. State which expression each needs, and prove it with a table of activations.
2. Modify `PropertyLookup` so that a `--debug` source is inserted between `commandLineArgs` and `systemEnvironment` with `addBefore`-style logic, and predict the new output before running it.
3. A teammate's service starts fine locally but in staging injects `"${payments.base-url}"` as the URL. The project is plain Spring, not Boot. Explain the cause and the one-line fix.
4. Rewrite three related `@Value` fields (`payments.base-url`, `payments.timeout`, `payments.retries`) as a Boot `@ConfigurationProperties` record and list two problems that the change catches earlier.

```quiz
Q: A bean is annotated `@Profile("default")`. The application starts with `SPRING_PROFILES_ACTIVE=dev`. What happens to the bean?
- [ ] It is registered, because the default profile is always active
- [x] It is not registered, because `default` applies only when no profile is active
- [ ] Startup fails because `default` and `dev` conflict
- [ ] It is registered lazily on first use
> `default` is a fallback: as soon as any profile is explicitly active, the default profiles turn off. A bean that must always exist should have no `@Profile` at all. Nothing conflicts and there is no lazy registration — the definition is simply skipped.
```

```quiz
Q: `server.port` is `8080` in `application.yml`, `8443` in `application-prod.yml`, and the process is started with `--server.port=9090` and the `prod` profile. Which port is used?
- [ ] 8080, because the base file is always read
- [ ] 8443, because profile-specific files have the highest precedence
- [x] 9090, because command-line arguments come before configuration files
- [ ] Startup fails because the value is defined three times
> The Environment returns the value from the first property source that contains the key, and command-line arguments rank above every `application*.yml` file. Profile files do override the base file, but they are still below deploy-time sources. Defining a key in several sources is normal and expected.
```

```quiz
Q: What does `@Value("#{'${app.tags}'.split(',')}")` do when `app.tags=a,b,c`?
- [ ] Looks up a property literally named `'${app.tags}'.split(',')`
- [x] Resolves the placeholder to `a,b,c`, then evaluates SpEL that splits that string into an array
- [ ] Evaluates the SpEL first, then resolves the placeholder
- [ ] Fails, because `${}` cannot appear inside `#{}`
> Placeholders are resolved before SpEL is evaluated, so the expression SpEL sees is `'a,b,c'.split(',')`. The quotes matter: without them SpEL would try to parse `a,b,c` as an expression. Nesting a placeholder inside SpEL is allowed and common.
```

## Quick revision {#quick-revision}

- **Profile** = named label on bean definitions; non-matching definitions are never registered (decided once at startup, via `ProfileCondition`).
- `@Profile` on `@Component`, `@Configuration` (whole module) or `@Bean`; no `@Profile` = always registered.
- Expressions (Spring 5.1+): `!`, `&`, `|`, parentheses; mixing `&` and `|` needs parentheses. Array value = OR.
- Activate: `spring.profiles.active` from env var `SPRING_PROFILES_ACTIVE`, `--spring.profiles.active`, `-D`, file, `@ActiveProfiles`, or `setActiveProfiles` before `refresh()`.
- `default` profile is active **only** when no profile is set; rename with `spring.profiles.default`.
- Boot: `application-{profile}.yml`, `spring.config.activate.on-profile` (2.4+), profile groups `spring.profiles.group.*` (2.4+).
- **Environment** = profiles + ordered `PropertySources`; first source containing a key wins. Boot order: test props > command line > `SPRING_APPLICATION_JSON` > `-D` > env vars > profile files > `application.yml` > `@PropertySource` > defaults.
- `getProperty`, typed `getProperty(key, Integer.class, default)`, `getRequiredProperty`, `resolvePlaceholders`, `acceptsProfiles(Profiles.of(...))`.
- `@Value("${key:default}")`; prefer constructor parameters; static fields are ignored. Plain Spring: declare `static` `PropertySourcesPlaceholderConfigurer` for strict resolution.
- `@PropertySource("classpath:x.properties")`: repeatable, `.properties` only by default, low precedence in Boot, `ignoreResourceNotFound`.
- `#{...}` = SpEL: bean refs, `T(Class)`, `systemProperties`, `?:`, `?.`; placeholders resolve first. Keep it rare; never from user input.

## Key takeaways {#key-takeaways}

- Build one artifact and let the environment choose beans and values at startup; profiles choose behaviour, properties choose values.
- `@Profile` filters bean definitions before anything is created, so an inactive bean never exists.
- The `default` profile is a fallback, not an "always" profile; set `SPRING_PROFILES_ACTIVE` explicitly in every deployed environment.
- The Environment answers every property lookup from an ordered list of sources, and deploy-time sources beat packaged files.
- Use `@Value` placeholders with deliberate defaults for isolated values, `@ConfigurationProperties` for groups, and SpEL only for small derivations.
- Secrets come from the deployment, never from committed profile files.
