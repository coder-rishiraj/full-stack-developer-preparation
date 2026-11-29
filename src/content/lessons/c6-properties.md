---
summary: Spring Boot reads its settings from a stack of property sources — files, environment variables, command-line arguments, mounted secrets — and binds them into typed Java objects. You will learn the precedence order that decides which value wins, how config files are located and imported, how profiles switch configuration per environment, and how to bind, convert and validate settings safely with @ConfigurationProperties.
difficulty: intermediate
minutes: 60
objectives:
  - Predict which value wins when the same property is set in several sources, using Boot's precedence order
  - Explain how Boot locates application.properties/YAML files and how spring.config.import and profile-specific files layer on top
  - Translate a property name into its environment-variable and command-line forms using relaxed binding
  - Design a validated, immutable @ConfigurationProperties record with Duration and DataSize fields
  - Choose between @Value and @ConfigurationProperties for a given setting
  - Supply secrets through environment variables or configtree: mounts instead of committed files
---

## Introduction

An application that talks to a database needs a URL, a username, a password and a pool size. The same jar runs on a laptop, in a test pipeline and in production, and each place needs different values. If those values are written in code, every environment needs its own build, and every password ends up in source control.

**Externalized configuration** is the practice of keeping such values outside the compiled code and supplying them when the application starts. Spring Boot builds this in. At startup it collects key/value pairs from many places — `application.properties` or `application.yml` files, operating-system environment variables, Java system properties, command-line arguments, files mounted by Kubernetes — and merges them into one view called the `Environment`. Your code then asks for `spring.datasource.url` without caring where the value came from.

Three questions drive the rest of this lesson. When the same key is set in two places, *which value wins*? How do you get settings into typed, validated Java objects instead of scattered strings? And how do you deliver secrets without committing them? Every Boot service in production depends on the answers, and many outages ("it works locally but uses the wrong database in staging") are precedence mistakes.

## Before you start

- [[c5-environment-abstraction]] — Spring's `Environment`, `PropertySource` and placeholder resolution; Boot fills that structure.
- [[c5-value-propertysource]] — `@Value("${...}")` and `@PropertySource` in plain Spring.
- [[c5-profiles]] — what a profile is and how `@Profile` switches beans on and off.
- [[c6-spring-application]] — when during `SpringApplication.run()` the environment is prepared.
- [[c6-auto-configuration]] — auto-configured beans read most of the `spring.*` and `server.*` keys you will set.

## The intuition

Picture a stack of transparent sheets, each with some keys written on it. The bottom sheet holds defaults packaged in the jar. On top of it lies a sheet from an external config file, then one with environment variables, then one with command-line arguments. Looking down from above, for each key you see the value on the highest sheet that mentions it; sheets that do not mention a key let the ones below show through.

That is exactly how Boot resolves a property: an ordered list of `PropertySource` objects, searched from highest priority to lowest, first match wins. Nothing is merged inside a single value — a higher source replaces a whole key, not part of it. Where the analogy needs care: lists and maps bound by `@ConfigurationProperties` are taken from a single source as a whole (covered in the binding section), so a higher sheet that defines `app.hosts[0]` replaces the entire list, not just its first element.

## Property source precedence {#c6-property-source-order}

**Property source precedence** is the fixed order in which Spring Boot consults its configuration sources; a source higher in the order overrides any lower source that defines the same key. It exists so that values can be supplied as defaults in the jar and overridden at deployment time without rebuilding.

Spring Boot 3.x documents this order, from **lowest to highest** priority:

| # | Source | Typical use |
|---|---|---|
| 1 | Default properties (`SpringApplication.setDefaultProperties`) | Fallbacks set in code |
| 2 | `@PropertySource` on `@Configuration` classes | Legacy extra property files |
| 3 | Config data files (`application.properties`/`.yml` and profile variants) | Normal application settings |
| 4 | `RandomValuePropertySource` (`random.*` keys) | `${random.uuid}`, `${random.int(100)}` |
| 5 | OS environment variables | Container and platform settings, secrets |
| 6 | Java system properties (`-Dkey=value`) | JVM-level overrides |
| 7 | JNDI attributes (`java:comp/env`) | Traditional app servers |
| 8 | `ServletContext` init parameters | WAR deployments |
| 9 | `ServletConfig` init parameters | WAR deployments |
| 10 | `SPRING_APPLICATION_JSON` | Inline JSON blob in one variable |
| 11 | Command-line arguments (`--key=value`) | One-off overrides |
| 12 | `properties` attribute on test annotations such as `@SpringBootTest` | Tests |
| 13 | `@DynamicPropertySource` | Tests with Testcontainers |
| 14 | `@TestPropertySource` | Tests |
| 15 | Devtools global settings (`~/.config/spring-boot`) when devtools is active | Developer machine |

Three consequences are worth memorising. First, **environment variables beat files**: setting `SERVER_PORT=9000` overrides `server.port=8080` in `application.properties`. A common misconception is the reverse. Second, **command-line arguments beat environment variables**, so `java -jar app.jar --server.port=7000` wins over both. Third, `@PropertySource` sits *below* the config files, so it cannot override `application.properties` — and its files are added only when the configuration class is processed during context refresh, too late to affect settings such as `logging.*` or `spring.main.*` that Boot reads earlier.

### Seeing the order at work

Suppose the jar contains:

```properties title="src/main/resources/application.properties"
app.greeting=hello from the jar
app.region=eu-west-1
server.port=8080
```

and it is started like this:

```bash
APP_REGION=us-east-1 SERVER_PORT=9000 java -jar orders.jar --server.port=7000
```

The resolved values are:

| Key | Winning source | Value |
|---|---|---|
| `app.greeting` | config file (nothing higher sets it) | `hello from the jar` |
| `app.region` | environment variable `APP_REGION` | `us-east-1` |
| `server.port` | command line | `7000` |

The environment variable `SERVER_PORT=9000` was consulted but lost to the command line. You can confirm such decisions at runtime: the Actuator `/actuator/env/server.port` endpoint lists every source that defines the key, in order, and marks the one in effect (see [[c6-actuator-endpoints]]; secure it, because it can reveal values).

```mermaid title="Lookup of server.port: first source that defines it wins"
flowchart TB
  CLI["Command line --server.port=7000"] -->|defines key: stop| R["server.port = 7000"]
  CLI -.->|"not consulted further"| ENV["Env SERVER_PORT=9000"]
  ENV -.-> FILE["application.properties 8080"]
  FILE -.-> DEF["Default properties"]
```

### Placeholders resolve against the whole stack

A value may refer to other keys with `${...}`. The reference is resolved against the full, ordered environment, not just the file it appears in:

```properties title="application.properties"
app.db-host=localhost
spring.datasource.url=jdbc:postgresql://${app.db-host}:5432/orders
spring.datasource.password=${DB_PASSWORD:dev-only-password}
```

If the environment sets `APP_DBHOST=db.internal`, the URL becomes `jdbc:postgresql://db.internal:5432/orders`. The second line uses a **default after the colon**: if no source defines `DB_PASSWORD`, the literal `dev-only-password` is used. Defaults like this are convenient locally, but for a production secret a missing value should fail loudly rather than fall back silently, so many teams avoid defaults for credentials.

## Config Data API and imports {#c6-config-data}

The **Config Data API** (introduced in Spring Boot 2.4) is the mechanism that finds and loads configuration files — `application.properties`, `application.yml`, their profile variants, and anything they import — and inserts them into the environment as row 3 of the table above. Understanding it answers "which file is actually being read?".

### Where Boot looks

By default Boot looks for files named `application` (change it with `spring.config.name`) in these locations, each later location overriding the earlier ones:

1. The classpath root (`src/main/resources/application.properties` ends up here).
2. The classpath `/config` package.
3. The current working directory.
4. A `config/` subdirectory of the working directory.
5. Immediate child directories of `config/` (for example `config/db/application.properties`).

The packaged files act as defaults; a file placed next to the jar on a server overrides them without rebuilding. Within each group, **profile-specific files override the plain file**, and files outside the jar override files inside it. The full order of config files, lowest to highest, is therefore: packaged `application.properties`, packaged `application-{profile}.properties`, external `application.properties`, external `application-{profile}.properties`. If both `application.properties` and `application.yml` exist in the *same* location, the `.properties` file wins; keeping one format per project avoids that confusion.

Two properties change the search. `spring.config.location` **replaces** the default locations entirely, so the packaged defaults are no longer read unless you list them. `spring.config.additional-location` **adds** locations that are consulted after (and so override) the defaults. Both must be set before files are read — as an environment variable, system property or command-line argument, not inside `application.properties`.

### Importing more files

`spring.config.import` pulls further configuration into the file that declares it:

```yaml title="application.yml"
spring:
  application:
    name: orders
  config:
    import:
      - optional:file:./local-overrides.yml
      - classpath:db-defaults.yml
      - optional:configtree:/run/secrets/
```

Each import is loaded **after the document that declares it, and its values override that document**, regardless of where in the file the `import` line sits. An import that cannot be found fails startup with `ConfigDataLocationNotFoundException`; prefix it with **`optional:`** to make it skippable. The prefix before the path selects a loader: `classpath:`, `file:`, `configtree:` (mounted secrets, taught later in this lesson), and others registered by libraries — Spring Cloud Config contributes `configserver:`, for example. Imports only work in config-data files and in the sources visible at startup; `@PropertySource` cannot declare them.

A file with an extension Boot does not recognise can be imported by naming the format in brackets, for instance `optional:file:/etc/app/settings.conf[.yaml]`.

### Multi-document files

One physical file can contain several logical documents. In YAML they are separated by `---`; in `.properties` files Boot 2.4+ uses a comment line `#---`. Later documents override earlier ones, and each can carry activation conditions:

```properties title="application.properties"
server.port=8080
#---
spring.config.activate.on-profile=prod
server.port=80
#---
spring.config.activate.on-cloud-platform=kubernetes
management.endpoint.health.probes.enabled=true
```

`spring.config.activate.on-profile` limits a document to an active profile (expressions such as `prod & !eu` work), and `on-cloud-platform` to a detected platform. These documents are processed in the same pass as profile-specific files.

## application.properties vs YAML {#c6-properties-vs-yaml}

Spring Boot reads two file formats for the same data. **`application.properties`** is the Java properties format: one `key=value` pair per line. **`application.yml`** is YAML, which expresses the dotted key hierarchy with indentation. Boot flattens YAML into exactly the same dotted keys, so the choice affects how files read, not what your code sees.

```properties title="application.properties"
app.name=orders
app.retry.max-attempts=3
app.retry.backoff=500ms
app.hosts[0]=a.internal
app.hosts[1]=b.internal
app.endpoints.[/orders]=orders-v2
```

```yaml title="application.yml (same keys)"
app:
  name: orders
  retry:
    max-attempts: 3
    backoff: 500ms
  hosts:
    - a.internal
    - b.internal
  endpoints:
    "[/orders]": orders-v2
```

Both produce `app.retry.max-attempts=3`, `app.hosts[0]=a.internal`, and so on. The bracketed map key `[/orders]` keeps the key's characters exactly; without brackets, Boot removes characters that are not alphanumeric, `-` or `.`, so the key would bind as `orders` and lose its slash.

How to choose:

| Concern | `.properties` | `.yml` |
|---|---|---|
| Deep hierarchies, lists | Repetitive prefixes | Compact, readable |
| Whitespace mistakes | Not possible | Wrong indentation silently changes structure |
| Type surprises | Everything is a string | `no`, `on`, `off` may be read as booleans by YAML 1.1 parsers; `010` may become octal — quote such values |
| Multi-document | `#---` (Boot 2.4+) | `---` |
| `@PropertySource` support | Yes | No (YAML is not supported by `@PropertySource` without a custom factory) |

Two YAML traps catch beginners. An indentation slip such as putting `backoff` two spaces too far left moves it to `app.backoff`, which binds to nothing and is ignored. And an unquoted value like `country: NO` (Norway) can be read as the boolean `false`; quote such values. Neither format is "better"; teams generally pick YAML for large hierarchical config and properties for small services, and stay consistent.

## Environment variables, command line and SPRING_APPLICATION_JSON {#c6-env-cli-json}

Files hold defaults; deployments override them through the process's surroundings. This section covers the three ways to do that and the naming rules each needs.

### Environment variables

Operating-system **environment variables** are the standard way platforms such as Docker, Kubernetes and cloud runtimes configure a process, and the approach recommended by twelve-factor apps. Most shells do not allow dots or dashes in variable names, so Boot maps names using a rule (part of relaxed binding, explained fully below): replace `.` with `_`, remove `-`, and upper-case. List indexes become underscore-wrapped numbers.

```java title="EnvNames.java"
import java.util.Locale;

public class EnvNames {
    // Spring Boot's documented rule for turning a canonical property name into
    // an environment variable name: '.' -> '_', drop '-', upper-case.
    static String toEnvVar(String canonical) {
        return canonical.replace(".", "_").replace("-", "").toUpperCase(Locale.ROOT);
    }

    public static void main(String[] args) {
        String[] keys = {
            "server.port",
            "spring.datasource.url",
            "app.max-retries",
            "spring.main.log-startup-info",
            "app.servers[0].host"
        };
        for (String k : keys) {
            String env = toEnvVar(k.replace("[", ".").replace("]", ""));
            System.out.printf("%-30s -> %s%n", k, env);
        }
    }
}
```

```output
server.port                    -> SERVER_PORT
spring.datasource.url          -> SPRING_DATASOURCE_URL
app.max-retries                -> APP_MAXRETRIES
spring.main.log-startup-info   -> SPRING_MAIN_LOGSTARTUPINFO
app.servers[0].host            -> APP_SERVERS_0_HOST
```

This program only reproduces the naming rule so you can see it; Boot itself works in the other direction, matching each environment variable against the property names it is binding. Note `APP_MAXRETRIES`: the dash disappears rather than becoming an underscore, because an underscore means "next level". `APP_MAX_RETRIES` would be read as `app.max.retries`, a different key.

### Command-line arguments

Any argument of the form `--key=value` passed to `SpringApplication.run(..., args)` becomes a property with the highest non-test priority:

```bash
java -jar orders.jar --server.port=7000 --spring.profiles.active=prod
```

Arguments without `--` are not turned into properties. If you do not want users to override settings this way, call `application.setAddCommandLineProperties(false)` before `run`. Java system properties (`java -Dserver.port=7000 -jar orders.jar`) work too: they beat environment variables but lose to `--` arguments. Note that `-D` options must come before `-jar`.

### SPRING_APPLICATION_JSON

When a platform makes it awkward to set many variables — or when values contain structure such as lists — you can pass a whole JSON object in one place: the environment variable `SPRING_APPLICATION_JSON`, the system property `spring.application.json`, or the argument `--spring.application.json`. Boot flattens it into dotted keys:

```bash
SPRING_APPLICATION_JSON='{"app":{"hosts":["a.internal","b.internal"],"retry":{"max-attempts":5}}}' \
  java -jar orders.jar
```

This yields `app.hosts[0]=a.internal`, `app.hosts[1]=b.internal` and `app.retry.max-attempts=5`, placed at row 10 — above ordinary environment variables and system properties, below command-line arguments. A JSON `null` is added to the source but treated as "missing" when resolving, so it cannot be used to blank out a value from a lower source. Keep secrets out of it when the platform logs or displays environment variables.

## Profiles, groups and activation {#c6-profiles-groups}

A **profile** is a named switch — `dev`, `test`, `prod`, `kafka` — that turns on extra configuration files, documents and beans. Plain Spring profiles control beans (taught in [[c5-profiles]] and [[c5-active-profiles]]); Spring Boot adds profile-specific *configuration*.

### Activating profiles

Set `spring.profiles.active` in any property source: `--spring.profiles.active=prod`, `SPRING_PROFILES_ACTIVE=prod,eu`, or in `application.properties` as a default. When no profile is active, Boot activates the profile named `default` (change it with `spring.profiles.default`). For each active profile, Boot loads `application-{profile}.properties`/`.yml` from every location and activates matching `on-profile` documents. Profile-specific files **merge with** the base file — they override only the keys they define; they do not replace the base file. When several profiles are active, the one listed last wins on conflicting keys.

```properties title="application.properties"
app.cache.ttl=10m
spring.datasource.url=jdbc:postgresql://localhost/orders
```

```properties title="application-prod.properties"
spring.datasource.url=jdbc:postgresql://db.prod.internal/orders
```

With `prod` active, `spring.datasource.url` comes from the prod file and `app.cache.ttl=10m` still comes from the base file.

### Groups and includes

Real environments are combinations: production needs the `proddb` and `prodmq` settings. A **profile group** names that combination once:

```yaml title="application.yml"
spring:
  profiles:
    group:
      production:
        - proddb
        - prodmq
```

Starting with `--spring.profiles.active=production` activates `production`, `proddb` and `prodmq`. `spring.profiles.include` instead adds profiles unconditionally on top of whatever is active, which is useful for a profile every environment needs.

### Rules that prevent surprises

Boot rejects `spring.profiles.active`, `spring.profiles.include` and `spring.profiles.group` inside profile-specific files and inside `on-profile` documents, failing startup with `InvalidConfigDataPropertyException`. The reason is circularity: whether that file is loaded depends on the profile list it is trying to change. Set the active profile from outside (environment or command line) in deployed environments rather than baking `prod` into the jar, so a jar cannot accidentally start as production in a developer's IDE.

## @ConfigurationProperties {#c6-configuration-properties}

`@ConfigurationProperties` marks a class whose fields Spring Boot fills from all properties under a given **prefix**. Instead of asking the environment for individual strings, you declare a typed Java object that describes a group of settings, and Boot's `Binder` converts and assigns the values. It is the recommended way to consume your own configuration.

### A complete record-based example

```yaml title="application.yml"
app:
  payments:
    base-url: https://psp.example.com
    timeout: 2s
    max-retries: 3
    allowed-currencies: [EUR, USD]
    webhook:
      secret: ${PAYMENTS_WEBHOOK_SECRET}
```

```java title="PaymentsProperties.java"
package com.acme.orders.payments;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.payments")
public record PaymentsProperties(
        URI baseUrl,
        @DefaultValue("5s") Duration timeout,
        @DefaultValue("2") int maxRetries,
        List<String> allowedCurrencies,
        Webhook webhook) {

    public record Webhook(String secret) {}
}
```

```java title="OrdersApplication.java"
package com.acme.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan   // registers every @ConfigurationProperties class in this package tree
public class OrdersApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
```

```java title="PaymentClient.java"
@Service
class PaymentClient {
    private final PaymentsProperties props;

    PaymentClient(PaymentsProperties props) {   // injected like any other bean
        this.props = props;
    }

    void charge() {
        System.out.println(props.baseUrl() + " timeout=" + props.timeout()
                + " retries=" + props.maxRetries());
    }
}
```

These are Spring application fragments (they need a Boot project to run, and were not executed here). With the YAML above, `charge()` prints `https://psp.example.com timeout=PT2S retries=3`: `base-url` was converted to `URI`, `2s` to a `Duration` (whose `toString` is ISO-8601 `PT2S`), and the nested `webhook` block to a nested record.

What happens step by step. The class must first become a bean: `@ConfigurationPropertiesScan` finds it, or you list it with `@EnableConfigurationProperties(PaymentsProperties.class)` on a configuration class. Annotating it with `@Component` also works for JavaBean-style classes but not for constructor binding. Because a record has a single canonical constructor, Boot 3 uses **constructor binding**: it collects every property under `app.payments`, converts each to the parameter type, and calls the constructor once. The result is immutable — no setter can change it later. In Boot 2.x you needed `@ConstructorBinding` for this; in Boot 3 it is only required when a class has several constructors and you must say which one to use.

`@DefaultValue` supplies a value when no source defines the key. Without it, a missing object parameter is `null` and a missing primitive is its zero value. For a nested record, `@DefaultValue` with no arguments on the parameter asks Boot to create an empty instance rather than leave it `null`.

### JavaBean style

Older code uses a mutable class with a no-argument constructor and setters; Boot calls the setters:

```java title="CacheProperties.java"
@ConfigurationProperties(prefix = "app.cache")
public class CacheProperties {
    private Duration ttl = Duration.ofMinutes(10);   // field initializer is the default
    private final Map<String, Duration> perRegion = new HashMap<>();

    public Duration getTtl() { return ttl; }
    public void setTtl(Duration ttl) { this.ttl = ttl; }
    public Map<String, Duration> getPerRegion() { return perRegion; }
}
```

A map or list with only a getter is populated in place. This style is fine, but because the object stays mutable any bean holding it can change shared configuration; prefer records for new code.

### Lists, maps and unknown keys

Lists bind from indexed keys (`app.hosts[0]`) or a comma-separated value (`app.hosts=a,b`). Maps bind from `app.cache.per-region.eu=5m`. A list is always taken whole from the highest-priority source that defines any element of it, so an environment variable `APP_HOSTS_0_=x` replaces the entire YAML list with a one-element list. For maps, entries from several sources are merged by key.

By default, `ignoreUnknownFields` is `true`: a property under the prefix that matches no field is silently ignored. A typo such as `app.payments.max-retires` therefore does nothing and you keep the default. Setting `@ConfigurationProperties(prefix = "app.payments", ignoreUnknownFields = false)` turns such keys into a startup failure, a cheap safeguard for important groups.

### Metadata for IDEs

Adding the annotation processor `org.springframework.boot:spring-boot-configuration-processor` makes the build generate `META-INF/spring-configuration-metadata.json` describing your properties, types and Javadoc. IDEs use it for completion and warnings on unknown keys in `application.yml`, catching typos before runtime.

## @Value vs @ConfigurationProperties {#c6-value-vs-properties}

Spring offers two ways to read a property into a bean. **`@Value("${key}")`** injects a single resolved value into a field, constructor parameter or method parameter, and comes from core Spring. **`@ConfigurationProperties`** binds a whole prefix into a typed object, and comes from Spring Boot. Both read from the same `Environment`, so precedence is identical; they differ in what they offer around the read.

```java title="FeatureService.java"
@Service
class FeatureService {
    private final boolean newCheckout;
    private final int maxItems;

    FeatureService(@Value("${app.features.new-checkout:false}") boolean newCheckout,
                   @Value("#{${app.cart.max-items:50} * 2}") int maxItems) {
        this.newCheckout = newCheckout;
        this.maxItems = maxItems;   // SpEL doubled the configured value
    }
}
```

`${...}` is a property placeholder with a default after the colon; `#{...}` is a Spring Expression Language (SpEL) expression evaluated after placeholders are resolved (see [[c5-spel-injection]]).

| Feature | `@ConfigurationProperties` | `@Value` |
|---|---|---|
| Relaxed binding | Full | Limited: write the key in canonical kebab-case and env vars still match; camelCase keys in `@Value` do not |
| Grouping, nesting, lists, maps | Yes | One key per annotation |
| Validation with `@Validated` | Yes | No |
| IDE metadata via annotation processor | Yes | No |
| SpEL expressions | No | Yes |
| Usable without Spring Boot | No | Yes |
| Immutability | Records, constructor binding | Final fields via constructor injection |

Prefer `@ConfigurationProperties` whenever you have more than one or two related settings, or anything you want validated or documented. A string key repeated in five `@Value` annotations across the code is impossible to rename safely and invisible to tooling; one properties record is a single, testable place that also documents the configuration. Use `@Value` for an isolated flag, or when you need SpEL. With `@Value`, always write keys in kebab-case lower case (`${app.max-retries}`) so that `APP_MAXRETRIES` and other relaxed forms still match.

## Relaxed binding {#c6-relaxed-binding}

**Relaxed binding** is the set of rules that lets one property be written in several spellings and still bind to the same Java field. It exists because properties arrive from places with different naming conventions: YAML files favour kebab-case, Java fields use camelCase, and environment variables must be UPPER_SNAKE_CASE.

For a field `maxRetries` in a class with prefix `app.payments`, all of these bind:

| Spelling | Where it is used |
|---|---|
| `app.payments.max-retries` | **Canonical form** (kebab-case); recommended in `.properties` and `.yml` |
| `app.payments.maxRetries` | camelCase, accepted in files |
| `app.payments.max_retries` | underscore, accepted in files |
| `APP_PAYMENTS_MAXRETRIES` | Environment variables |

The **canonical form** is lower case, segments separated by dots, words separated by dashes. Prefixes in `@ConfigurationProperties(prefix = ...)` must be written in canonical form; `prefix = "app.myService"` is rejected at startup.

Environment variables follow the conversion shown earlier: `.` becomes `_`, `-` is removed, everything upper-cased, and list indexes become `_0_`. Since dashes vanish, `APP_PAYMENTS_MAXRETRIES` matches a field `maxRetries` because binding compares names with dashes and case ignored within a segment. The underscore is reserved for the dot, which is why `APP_PAYMENTS_MAX_RETRIES` would target a nested `max.retries` and fail to bind to `maxRetries`.

Map keys need care. When binding a `Map<String, String>` from `.properties` or YAML, Boot's documentation advises bracket notation for any key that is not lower-case alphanumeric with dashes; characters such as `/` are otherwise removed (`app.endpoints.[/orders]` keeps the slash). Environment variables cannot express mixed-case map keys at all, because they are upper-case and underscores become dots; use a file, `SPRING_APPLICATION_JSON` or `configtree:` for such keys.

Relaxed binding is strongest with `@ConfigurationProperties`. `@Value` only supports it in one direction: if the placeholder uses the canonical name, other spellings in sources still match; if the placeholder uses camelCase, they may not.

## Duration, DataSize and custom conversion {#c6-duration-datasize}

Configuration often describes *amounts*: a timeout, a cache size, a retention period. Spring Boot converts strings into typed values so you never parse `"30s"` yourself. **`java.time.Duration`** represents a time span, **`org.springframework.util.unit.DataSize`** a quantity of bytes, and **`java.time.Period`** a date-based amount of days, months and years.

### Duration

A `Duration` property accepts a plain number, a number with a unit suffix (`ns`, `us`, `ms`, `s`, `m`, `h`, `d`), or ISO-8601 text such as `PT30S`. A bare number is read as **milliseconds** unless the field says otherwise with `@DurationUnit`:

```java title="TimeoutProperties.java"
@ConfigurationProperties("app.timeouts")
public record TimeoutProperties(
        Duration connect,                                  // "500" -> 500 ms, "2s" -> 2 s
        @DurationUnit(ChronoUnit.SECONDS) Duration read) {} // "30" -> 30 s
```

The default unit matters when you migrate from an `int` or `long` field. If the old field was `long readTimeoutSeconds` and existing deployments set `app.timeouts.read=30`, changing the type to `Duration` without `@DurationUnit(ChronoUnit.SECONDS)` silently turns 30 seconds into 30 milliseconds. The JDK side of the conversion can be seen in plain Java:

```java title="Durations.java"
import java.time.Duration;

public class Durations {
    public static void main(String[] args) {
        System.out.println(Duration.parse("PT30S").toMillis());
        System.out.println(Duration.parse("PT1M30S"));
        System.out.println(Duration.ofSeconds(90));
        System.out.println(Duration.ofMillis(500).toString());
        System.out.println(1L * 10 * 1024 * 1024 + " bytes in 10MB (binary)");
    }
}
```

```output
30000
PT1M30S
PT1M30S
PT0.5S
10485760 bytes in 10MB (binary)
```

`Duration.toString()` always prints ISO-8601, which is why logs of bound properties show `PT0.5S` rather than `500ms`.

### DataSize and Period

`DataSize` accepts `B`, `KB`, `MB`, `GB`, `TB` suffixes; a bare number means bytes unless `@DataSizeUnit(DataUnit.MEGABYTES)` says otherwise. Spring's units are **binary**: `10MB` is 10 × 1024 × 1024 = 10,485,760 bytes, as the last line above computes. Boot uses it for keys like `spring.servlet.multipart.max-file-size=10MB`. `Period` accepts `y`, `m`, `w`, `d` suffixes (`1y3d`) or ISO text like `P1Y3D`, with days as the default unit and `@PeriodUnit` to change it.

### Custom conversion

Other common types — `URI`, `InetAddress`, enums (matched case-insensitively, so `log-level: warn` binds to `WARN`), `Charset`, `Locale`, comma-separated lists — convert out of the box. For your own types, register a converter bean annotated with `@ConfigurationPropertiesBinding`:

```java title="MoneyConverterConfig.java"
record Money(BigDecimal amount, String currency) {}

@Configuration
class MoneyConverterConfig {
    @Bean
    @ConfigurationPropertiesBinding   // used by the properties Binder, created early
    static Converter<String, Money> moneyConverter() {
        return text -> {
            String[] parts = text.trim().split("\\s+");   // "25.00 EUR"
            return new Money(new BigDecimal(parts[0]), parts[1]);
        };
    }
}
```

The annotation is needed because properties binding happens while beans are still being created, before the general conversion service is ready; the method is `static` and has no dependencies so it can be built that early. With it, `app.limits.max-refund=25.00 EUR` binds to a `Money` field.

## Configuration validation {#c6-config-validation}

**Configuration validation** checks bound settings against rules — not null, in a range, a valid URL — when the application starts, so a bad deployment fails immediately with a clear message instead of misbehaving later. Boot applies Jakarta Bean Validation to `@ConfigurationProperties` classes annotated with `@Validated`, provided a validator implementation is on the classpath (add `spring-boot-starter-validation`, which brings Hibernate Validator). The constraint annotations themselves are covered in [[c6-jakarta-validation]].

```java title="PaymentsProperties.java"
@ConfigurationProperties("app.payments")
@Validated
public record PaymentsProperties(
        @NotNull URI baseUrl,
        @DefaultValue("5s") Duration timeout,
        @Min(0) @Max(10) int maxRetries,
        @NotEmpty List<@Pattern(regexp = "[A-Z]{3}") String> allowedCurrencies,
        @Valid @NotNull Webhook webhook) {

    public record Webhook(@NotBlank String secret) {}
}
```

If `app.payments.max-retries=25` is deployed, startup stops during context refresh and Boot's failure analyzer prints a report along these lines:

```output
***************************
APPLICATION FAILED TO START
***************************

Description:

Binding to target com.acme.orders.payments.PaymentsProperties failed:

    Property: app.payments.max-retries
    Value: "25"
    Origin: class path resource [application.yml] - 5:18
    Reason: must be less than or equal to 10
```

(Shape based on Boot 3.x's `BindValidationFailureAnalyzer`; exact wording and origin depend on your setup.) The **origin** line tells you which source supplied the bad value — invaluable when the culprit is an environment variable rather than the file you are looking at.

Two details trip people up. Constraints on a nested object are only checked if the field carries **`@Valid`**, so without it the empty webhook secret would pass. And validation needs `@Validated` on the class; `@Valid` alone on the class does nothing. Failing at startup is the point: a pod that refuses to start is caught by the deployment rollout, while one that starts with `maxRetries=25` hammers a payment provider for hours. For checks that span fields, such as "max must be greater than min", write a custom constraint or validate in the record's compact constructor and throw an exception, which Boot also reports as a binding failure.

## configtree: and mounted secrets {#c6-configtree-secrets}

Container platforms often deliver secrets as **files** rather than environment variables. Kubernetes can mount a Secret as a volume where each key becomes a file and the file's contents are the value; Docker Swarm puts secrets under `/run/secrets/`. Files avoid some risks of environment variables — those appear in `docker inspect`, crash dumps, and child processes — and mounted Kubernetes Secrets update without restarting the pod.

Spring Boot reads such directories with the **`configtree:`** import, a config data loader that turns a directory tree into properties: **each file name becomes a property name and the file's contents become its value**. Given this mount:

```text title="Mounted volume"
/etc/config/
  myapp/
    username        (contents: orders_svc)
    password        (contents: s3cr3t)
```

and this import:

```yaml title="application.yml"
spring:
  config:
    import: "optional:configtree:/etc/config/"
```

Boot adds `myapp.username=orders_svc` and `myapp.password=s3cr3t`; subdirectory names become dotted prefixes. File names can also be dotted (`myapp.username`) to express the full key directly. Map them to framework keys with placeholders, such as `spring.datasource.password=${myapp.password}`, or bind them into `@ConfigurationProperties`. Prefix with `optional:` so local runs without the mount still start.

When several secrets are mounted in sibling directories — `/etc/config/db/` and `/etc/config/mq/` — a wildcard imports each child directory as its own tree:

```properties
spring.config.import=optional:configtree:/etc/config/*/
```

Here the child directory name is *not* part of the key: files in `/etc/config/db/` produce top-level keys such as `db.username` only if the files themselves are named that way. The wildcard form is meant for directories whose files already carry full property names.

Values loaded this way are ordinary config data, so they sit at row 3 of the precedence table: an environment variable with the same name still overrides them. Boot reads the files at startup; a changed file is not rebound into an already-created bean unless you add a refresh mechanism (such as Spring Cloud's). Whatever the delivery method, the rule is the same: secrets never live in `application.yml` in the repository (see [[c9-no-secrets-in-git]] and [[c9-runtime-secret-ingest]]).

## How it works internally

Configuration is assembled very early in `SpringApplication.run()`, before any of your beans exist:

```mermaid title="From sources to a bound properties bean"
sequenceDiagram
  participant SA as SpringApplication
  participant Env as ConfigurableEnvironment
  participant CD as ConfigDataEnvironmentPostProcessor
  participant Ctx as ApplicationContext
  participant B as Binder
  SA->>Env: create, add system props, env vars, command line
  SA->>CD: EnvironmentPostProcessor runs
  CD->>Env: locate, import and add config files, profile docs
  SA->>Ctx: create and refresh context
  Ctx->>B: ConfigurationPropertiesBindingPostProcessor
  B->>Env: read keys under prefix, apply relaxed names
  B-->>Ctx: converted, validated properties bean
```

First `SpringApplication` creates a `StandardEnvironment` (or a servlet variant) containing system properties and environment variables, then adds the command-line source at the top. Next, during the `ApplicationEnvironmentPreparedEvent` phase, environment post-processors run. The most important is `ConfigDataEnvironmentPostProcessor`, which resolves `spring.config.location`/`import` entries, loads files, decides which profiles are active, then loads profile-specific files and `on-profile` documents in a second pass, inserting each as a `PropertySource` at the correct position. `SPRING_APPLICATION_JSON` and the `random.*` source are added by their own post-processors.

All sources are wrapped by `ConfigurationPropertySources`, which presents every key in canonical form; this is where relaxed binding lives. During context refresh, `ConfigurationPropertiesBindingPostProcessor` asks the `Binder` to bind each `@ConfigurationProperties` bean: the binder walks the target type, looks up each canonical name, converts strings with the conversion service (including the `Duration`/`DataSize` converters and any `@ConfigurationPropertiesBinding` converters), and runs the validator if `@Validated` is present. For constructor-bound records it collects all values first and then calls the constructor once.

`@Value` follows a different path: the bean factory's placeholder resolver (`PropertySourcesPlaceholderConfigurer`, auto-configured by Boot) resolves `${...}` against the same environment while injecting the bean, without the binder's type walk or validation.

## In real systems

A typical production Boot service keeps safe, non-secret defaults in a packaged `application.yml`, has `application-local.yml` for developers (often with Docker Compose URLs), and receives everything environment-specific from the platform: `SPRING_PROFILES_ACTIVE=prod` and plain settings as environment variables from a Kubernetes ConfigMap or Helm chart, and credentials either as environment variables sourced from Secrets or as files read through `configtree:`. Larger organisations add a central source — Spring Cloud Config, HashiCorp Vault, AWS Parameter Store or Secrets Manager — imported with `spring.config.import` so it can be overridden locally.

Each team's settings live in a few `@ConfigurationProperties` records with `@Validated`, plus the configuration processor so the IDE flags typos. Deployment documents list the required variables, and startup validation means a missing one stops the rollout instead of reaching users. Actuator's `/actuator/env` and `/actuator/configprops` endpoints help debug which source won, and are restricted (Boot masks values by default in 3.x unless `management.endpoint.env.show-values` is changed).

## Trade-offs and alternatives

Externalized configuration lets one artifact serve every environment and keeps secrets out of code, at the cost of indirection: the effective value of a key depends on a dozen sources, and a value you cannot see in the repository can surprise you. The precedence table and `/actuator/env` are your tools against that.

`@ConfigurationProperties` gives types, validation and documentation, but costs a class per group; `@Value` is quicker for one key but scatters magic strings. Environment variables are universal but flat and visible to anyone who can inspect the process; mounted files suit secrets and structured values but need a volume. A config server centralises and audits settings but adds a network dependency at startup — make it `optional:` or ensure it is highly available. Configuration is also the wrong home for things that change per request or need instant toggling across a fleet; a feature-flag service or database fits those better. Business constants that never vary by environment belong in code.

## Common mistakes

> [!MISTAKE] Believing application.properties overrides environment variables
> It is the other way round: environment variables (row 5) beat config files (row 3). A stray `SPRING_DATASOURCE_URL` left in a container definition will silently override the URL you edited in the file. Check `/actuator/env/<key>` to see every definer.

**Typos that bind to nothing.** `app.paymnets.timeout=1s` matches no field and is ignored; the default applies and nobody notices. Use the configuration processor for IDE warnings and `ignoreUnknownFields = false` on critical groups.

**Wrong environment variable name.** `APP_MAX_RETRIES` targets `app.max.retries`, not `app.max-retries`. Remove dashes; use underscores only where the dotted key has a dot.

**Changing a numeric field to `Duration` without a unit.** Existing values like `30` (meant as seconds) become 30 ms. Add `@DurationUnit` or require suffixed values.

**Forgetting `@Valid` on nested properties.** `@Validated` on the outer class does not cascade into nested objects without `@Valid` on the field.

**Setting `spring.profiles.active` inside `application-prod.yml`.** Boot rejects it at startup; activate profiles from outside, or use groups.

**Committing secrets in `application-prod.yml`.** Profile files are in the repository and the jar. Supply secrets from the environment, a mounted secret or a vault.

**Expecting `@PropertySource` to override `application.properties`.** It sits below config data and loads late; use `spring.config.import` instead.

## Interview perspective

> [!INTERVIEW] "A value in application.yml is not taking effect. How do you debug it?"
> A strong answer starts from precedence: some higher source — an environment variable, system property, command-line argument or profile file — probably defines the same key. Check `/actuator/env/<key>`, which lists each source in order. Then check spelling and relaxed-binding names, whether the expected profile is actually active (Boot logs `The following profiles are active`), whether the file is in a location Boot reads, and whether `spring.config.location` replaced the defaults.

Other common questions and what good answers include:

- *How does `DATABASE_URL` relate to `spring.datasource.url`?* It does not, automatically. The relaxed form of `spring.datasource.url` is `SPRING_DATASOURCE_URL`. To use a platform-provided `DATABASE_URL`, write `spring.datasource.url=${DATABASE_URL}`.
- *`@Value` or `@ConfigurationProperties`?* Grouped, validated, documented, relaxed-bound settings → `@ConfigurationProperties`; one-off value or SpEL → `@Value`.
- *Do profile files replace the base file?* No, they merge, overriding only the keys they define.
- *How do you fail fast on bad config?* `@Validated` with constraints, no defaults for required secrets, `ignoreUnknownFields = false` where useful.
- Follow-up: *how do lists override?* The whole list comes from the highest source that defines any element.

## Practice

1. A jar's `application.properties` sets `app.mode=batch`. The container sets `APP_MODE=web` and the start command is `java -Dapp.mode=test -jar app.jar`. Which value wins and why? Then add `--app.mode=cli` to the end of the command.
2. Write the environment variable names for `spring.kafka.bootstrap-servers`, `app.rate-limits[2].per-minute` and `management.server.port`.
3. Design a `@Validated` record `StorageProperties` under prefix `app.storage` with a required bucket name, an upload limit defaulting to `25MB`, and a presigned-URL lifetime that existing deployments set as a number of minutes.
4. Your team mounts a Kubernetes Secret with keys `db.username` and `db.password` at `/var/run/secrets/app`. Write the import line and the `spring.datasource.*` properties to use it, keeping local runs working without the mount.

```quiz
Q: application.properties sets server.port=8080, the environment has SERVER_PORT=9000, and the app starts with --server.port=7000. Which port is used?
- [ ] 8080, because the application's own file is authoritative
- [ ] 9000, because environment variables are the highest-priority source
- [x] 7000, because command-line arguments outrank environment variables and config files
- [ ] Startup fails because the key is defined three times
> Boot consults sources in a fixed order and the first that defines the key wins. Command-line arguments sit above environment variables, which sit above config files. Defining a key in several sources is normal and never an error.
```

```quiz
Q: Which environment variable binds to the field maxRetries in a class annotated @ConfigurationProperties("app.payments")?
- [ ] APP_PAYMENTS_MAX_RETRIES
- [x] APP_PAYMENTS_MAXRETRIES
- [ ] app.payments.max-retries
- [ ] APP-PAYMENTS-MAX-RETRIES
> The conversion replaces dots with underscores, removes dashes and upper-cases. An underscore always means a new level, so APP_PAYMENTS_MAX_RETRIES targets app.payments.max.retries. Dotted and dashed names are not valid environment variable names in most shells.
```

```quiz
Q: A field changes from `long timeoutSeconds` to `Duration timeout`, and deployments still set app.timeout=30. What value is bound if no unit annotation is added?
- [ ] 30 seconds, because Boot remembers the old field
- [x] 30 milliseconds, because a bare number defaults to milliseconds for Duration
- [ ] Binding fails because 30 has no unit
- [ ] 30 minutes
> Boot's Duration conversion reads unsuffixed numbers in the field's default unit, which is milliseconds unless @DurationUnit says otherwise. Binding succeeds, which is why the bug is silent; adding @DurationUnit(ChronoUnit.SECONDS) keeps old values meaning seconds.
```

```quiz
Q: A @Validated properties record has a nested record field `Webhook webhook` whose `secret` is annotated @NotBlank. The secret is empty but startup succeeds. Why?
- [ ] @NotBlank does not apply to records
- [ ] Validation only runs on the first request
- [x] The nested field lacks @Valid, so validation does not cascade into it
- [ ] Empty strings are converted to null before validation
> Bean Validation only descends into a nested object when the field is marked @Valid. Records are fully supported, and properties validation runs during startup binding, not on first use.
```

## Quick revision {#quick-revision}

- Precedence, low → high: default properties, `@PropertySource`, config files, `random.*`, env vars, system properties, JNDI, servlet params, `SPRING_APPLICATION_JSON`, command line, test sources, devtools.
- Config files: classpath root < classpath `/config` < `./` < `./config/` < `./config/*/`; profile file beats plain file; outside jar beats inside; `.properties` beats `.yml` in the same place.
- `spring.config.location` replaces defaults; `additional-location` adds; `spring.config.import` loads files that override the importer; `optional:` skips missing ones.
- Multi-document: `---` in YAML, `#---` in properties; `spring.config.activate.on-profile` / `on-cloud-platform`.
- Profiles: `spring.profiles.active`, `default` profile when none, groups expand names, profile files merge, last active profile wins; no profile switching inside profile-specific files.
- Env var form: `.`→`_`, drop `-`, upper-case, `[0]`→`_0_`.
- `@ConfigurationProperties` + `@ConfigurationPropertiesScan`; records use constructor binding; `@DefaultValue`; `ignoreUnknownFields=true` by default.
- Lists come whole from one source; maps merge.
- `Duration` bare numbers = ms (`@DurationUnit`), `DataSize` bare = bytes and binary units, `Period` bare = days; custom types via `@ConfigurationPropertiesBinding` converters.
- Validation: `@Validated` + validator on classpath; `@Valid` to cascade; fails at startup with origin.
- `configtree:` maps file names to keys and contents to values; secrets never in the repo.

## Key takeaways {#key-takeaways}

- Spring Boot resolves every key from an ordered stack of sources; the highest source that defines a key wins, and environment variables and command-line arguments outrank config files.
- Config files are found by fixed locations and naming rules, extended with `spring.config.import`; profiles add files that merge with, not replace, the base configuration.
- Relaxed binding lets one property be written as kebab-case in files and UPPER_SNAKE in the environment; dashes are removed, not turned into underscores.
- Bind related settings into immutable, validated `@ConfigurationProperties` records; reserve `@Value` for one-off values or SpEL.
- Typed `Duration` and `DataSize` fields remove parsing code, but watch the default unit of bare numbers.
- Supply secrets from the environment, mounted files via `configtree:` or a vault — never from committed files.
