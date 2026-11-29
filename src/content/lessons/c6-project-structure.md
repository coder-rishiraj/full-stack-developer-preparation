---
summary: Spring Boot is an opinionated layer over the Spring Framework that turns "assemble a container by hand" into "generate a project and run it". You will learn what Boot adds, how a project is generated and laid out, how starters and the dependency BOM pick compatible library versions, how the build plugins produce an executable or layered JAR, and how DevTools restarts the app quickly during development.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what Spring Boot adds on top of the Spring Framework and what it deliberately leaves unchanged
  - Generate a project with Spring Initializr and explain every file and directory it produces
  - Choose between package-by-layer and package-by-feature, and place the main class so component scanning finds every bean
  - Explain how starters and the spring-boot-dependencies BOM manage versions, and override a version safely
  - Describe how the Boot Maven and Gradle plugins build an executable JAR, how it boots, and why layered JARs make container images faster
  - Explain how DevTools' two classloaders give fast restarts and why it is disabled in production
---

## Introduction

With the plain Spring Framework, starting a web service means many decisions before the first line of business code. Which version of Spring MVC goes with which version of Jackson, Hibernate and the servlet container? Who creates the `DispatcherServlet`, the `DataSource`, the `ObjectMapper`? How do you package the result — a WAR file for an external Tomcat, or something else? Every team answered these questions slightly differently, and each answer was configuration someone had to maintain.

**Spring Boot** answers them by default. It is a project from the Spring team that sits on top of the Spring Framework and adds three things: **curated dependencies** (starters plus a bill of materials that fixes compatible versions), **auto-configuration** (beans created automatically when the right library is on the classpath, unless you define your own), and **production packaging** (a single executable JAR with an embedded web server). You still write ordinary Spring beans with the same annotations; Boot removes the assembly work around them.

This lesson covers the foundation every Boot project shares: how it differs from plain Spring, how a project is generated with Spring Initializr, how the source tree and packages are organised, what the build plugins and starters do, how versions are managed, how the executable JAR works, and how DevTools speeds up the edit–run loop. The examples use Spring Boot 3.x (Java 17 or later is required); where Spring Boot 4.0 differs, the text says so.

## Before you start

- **The ApplicationContext and beans** — Boot creates and configures a context for you. See [[c5-applicationcontext]] and [[c5-beans]].
- **Component scanning** — where you put the main class decides which packages are scanned. See [[c5-component-scanning]] and [[c5-base-packages]].
- **Java configuration and conditional beans** — auto-configuration is made of `@Configuration` classes with conditions. See [[c5-configuration]] and [[c5-conditional-beans]].
- **Class loaders** — needed for the executable JAR and DevTools sections. See [[c2-classloader-subsystem]].
- Familiarity with Maven or Gradle as tools that download dependencies and build a JAR.

## The intuition

Building a Spring application by hand is like building a computer from parts: you choose a motherboard, a compatible CPU, memory of the right generation, a power supply big enough, and you check every pairing yourself. Spring Boot is a pre-built computer from a manufacturer who has tested that the parts work together. You can still open the case and swap any part — Boot calls that "backing off" — but you do not have to make every choice to turn it on.

The analogy stops at one point: nothing in Boot is hidden hardware. Every auto-configured bean is an ordinary Spring bean defined in an ordinary (if conditional) configuration class that you can read, and every managed version is a line in a published file. Boot is convention, not magic.

## Spring Framework vs Spring Boot {#c6-spring-vs-boot}

The **Spring Framework** is the core library: the IoC container, dependency injection, AOP, transaction management, Spring MVC, WebFlux, data-access support and the test framework. **Spring Boot** is a separate project that *uses* the Framework and adds conventions for building a runnable application quickly. Boot does not replace any Framework concept: a `@Service` is still a bean, `@Transactional` still works through a proxy, and a controller is still dispatched by `DispatcherServlet`.

What Boot adds, concretely:

| Concern | Plain Spring Framework | Spring Boot |
|---|---|---|
| Dependency versions | You pick each one and check compatibility | A BOM fixes tested versions; starters group them |
| Infrastructure beans | You define `DataSource`, `DispatcherServlet`, `ObjectMapper`... | **Auto-configuration** creates them if absent, from properties |
| Configuration | Your own property files and `@PropertySource` | `application.properties`/`.yml`, profiles, env vars, typed `@ConfigurationProperties`, a defined precedence order |
| Web server | Deploy a WAR to an external servlet container | Embedded Tomcat (or Jetty, Undertow) started by `main` |
| Packaging | WAR or a plain JAR plus a classpath | Executable "fat" JAR, layered JAR, container images |
| Operations | Build your own health checks and metrics | Actuator endpoints, Micrometer metrics |
| Startup | You write the bootstrap code | `SpringApplication.run(...)` |

Here is the entire bootstrap of a Boot web application:

```java title="OrdersApplication.java"
package com.example.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OrdersApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
```

`@SpringBootApplication` is a composed annotation for three older ones: `@SpringBootConfiguration` (a specialised `@Configuration`), `@EnableAutoConfiguration` (turn on auto-configuration), and `@ComponentScan` (scan this class's package and all sub-packages). `SpringApplication.run` creates the right kind of `ApplicationContext` (servlet, reactive or none, depending on the classpath), loads configuration, refreshes the context and starts the embedded server. Those steps are covered in [[c6-spring-application]] and [[c6-springbootapplication]].

The plain-Framework equivalent needs a configuration class for MVC, a servlet container (external, or embedded and started by your own code), registration of `DispatcherServlet`, a Jackson `ObjectMapper`, message converters and a property-loading strategy. None of that is hard individually; Boot's value is that the defaults are consistent across thousands of projects and documented in one place.

**Auto-configuration in one paragraph.** Boot ships many `@AutoConfiguration` classes, listed in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. Each is guarded by conditions such as `@ConditionalOnClass(DataSource.class)` and `@ConditionalOnMissingBean`. If you have a JDBC driver on the classpath and have not defined a `DataSource`, Boot defines one from `spring.datasource.*` properties; if you define your own, Boot's backs off. The details belong to [[c6-auto-configuration]]; for this lesson, remember that **your beans win**.

> [!NOTE] Is Boot required?
> No. Many libraries and some applications use the Framework alone. But for new services, Boot is the default choice in the Spring ecosystem, and most Spring jobs mean Spring Boot.

## Spring Initializr {#c6-spring-initializr}

**Spring Initializr** is the official project generator. You choose a build tool, language, Boot version, project coordinates and a list of dependencies, and it gives you a ready-to-build project as a ZIP. It is available as the website start.spring.io, through IntelliJ IDEA, VS Code and Eclipse (Spring Tools) project wizards, and through a plain HTTP API that tools call.

The choices it asks for:

| Field | Meaning | Typical value |
|---|---|---|
| Project | Build tool | Maven, Gradle - Groovy, or Gradle - Kotlin |
| Language | JVM language | Java (also Kotlin, Groovy) |
| Spring Boot | Boot version | Latest GA (snapshot and milestone versions are marked) |
| Group / Artifact | Maven coordinates | `com.example` / `orders` |
| Package name | Root Java package | `com.example.orders` |
| Packaging | Output | Jar (War only for external servlet containers) |
| Java | Java release | 17, 21 or later |
| Dependencies | Starters and integrations | Spring Web, Spring Data JPA, PostgreSQL Driver, Validation, Actuator |

The generated Maven project looks like this:

```text title="Generated project"
orders/
├── pom.xml                      # parent = spring-boot-starter-parent; starters; boot plugin
├── mvnw, mvnw.cmd, .mvn/        # Maven Wrapper: pins the Maven version, no install needed
├── .gitignore                   # ignores target/, IDE files
├── HELP.md                      # links to guides for the chosen dependencies
└── src/
    ├── main/
    │   ├── java/com/example/orders/OrdersApplication.java
    │   └── resources/
    │       ├── application.properties
    │       ├── static/          # served as-is by Spring MVC (only with Spring Web)
    │       └── templates/       # view templates (only with Spring Web)
    └── test/java/com/example/orders/OrdersApplicationTests.java
```

Each piece has a reason. The **wrapper scripts** (`mvnw`, or `gradlew` for Gradle) download and run a fixed build-tool version, so every developer and CI agent builds the same way. `src/main/java` holds production code, `src/main/resources` holds non-code files copied to the root of the classpath — `application.properties` lives here, and database migrations go in `db/migration` if you add Flyway. `src/test/java` mirrors the main package so tests can use package-private classes; test classes and test-only resources are on the test classpath only, never in the packaged JAR. The generated test, annotated `@SpringBootTest`, starts the whole context and fails if wiring is broken — a useful smoke test from the first commit.

Initializr is not a runtime dependency; it only writes files. Nothing it generates is special, and you can create the same project by hand. The value is that the starting point is correct for the chosen Boot version, including the right plugin configuration.

> [!TIP] Repeatable project creation
> Initializr's HTTP API means project creation can be scripted, for example `curl https://start.spring.io/starter.zip -d dependencies=web,actuator -d javaVersion=21 -o orders.zip`. Organisations sometimes run their own Initializr instance with company starters pre-selected.

## Package by Layer vs Package by Feature {#c6-package-by-feature}

Inside the root package you decide how to group classes. **Package by layer** groups classes by technical role: all controllers in one package, all services in another, all repositories in a third. **Package by feature** groups classes by business capability: everything about orders in `orders`, everything about customers in `customers`, each containing its own controller, service and repository.

```text title="Package by layer"
com.example.shop
├── ShopApplication.java
├── controller/   OrderController, CustomerController, ProductController
├── service/      OrderService, CustomerService, ProductService
├── repository/   OrderRepository, CustomerRepository, ProductRepository
└── model/        Order, Customer, Product
```

```text title="Package by feature"
com.example.shop
├── ShopApplication.java
├── orders/      OrderController, OrderService, OrderRepository, Order
├── customers/   CustomerController, CustomerService, CustomerRepository, Customer
└── catalog/     ProductController, ProductService, ProductRepository, Product
```

Package by layer is easy to understand on day one and is what many tutorials show. Its weakness appears as the application grows. One change to "orders" touches four packages. Every class must be `public`, because the controller in `controller` must call the service in `service` — so Java's access control cannot stop `CustomerService` from reaching into `OrderRepository` directly. The packages tell you what *kind* of code exists, not what the application *does*.

Package by feature keeps the code for one capability together. Classes can be package-private: `OrderRepository` can be invisible outside `orders`, and only `OrderService` (or a small public API class) is exposed. That makes feature boundaries enforceable by the compiler, keeps changes local, and makes it far easier later to split a feature into its own module or service. The cost is a little more thought about what each feature exposes and where shared code lives (a `common` or `shared` package, kept small). Tools such as **Spring Modulith** build on this structure and can verify that features only use each other's public APIs.

A reasonable default: start with package by feature for any service you expect to grow beyond a few entities; package by layer is acceptable for small services. Many teams use a hybrid — features at the top, layers inside a large feature.

### Where the main class goes

Whatever you choose, **put the `@SpringBootApplication` class in the root package**, above every other package. Its `@ComponentScan` scans its own package and all sub-packages. If the main class is in `com.example.shop.app`, then beans in `com.example.shop.orders` are siblings, not children, and are silently not found — the application starts, but requests fail with 404s or startup fails with "No qualifying bean". The same root package is used by `@EnableAutoConfiguration` to find JPA entities and Spring Data repositories by default. If you really must scan elsewhere, use `@SpringBootApplication(scanBasePackages = ...)`, but moving the class is almost always the better fix.

> [!MISTAKE] Main class in the default package
> A class with no `package` statement puts Boot in the default package, so component scanning would scan every class on the classpath, including all library JARs. Boot logs a warning and startup may fail. Always give the application a real package.

## Maven & Gradle Boot Plugins {#c6-maven-gradle-plugins}

The **Spring Boot build plugins** — `spring-boot-maven-plugin` for Maven and `org.springframework.boot` for Gradle — connect your build tool to Boot's packaging and run support. Without them, your build produces a plain JAR containing only your own classes, which cannot run without someone assembling the right classpath.

A generated Maven POM:

```xml title="pom.xml (trimmed)"
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.5.0</version>
</parent>

<properties>
    <java.version>21</java.version>
</properties>

<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>   <!-- no version: from the BOM -->
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>

<build>
    <plugins>
        <plugin>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-maven-plugin</artifactId>
        </plugin>
    </plugins>
</build>
```

The equivalent Gradle build (Kotlin DSL):

```kotlin title="build.gradle.kts"
plugins {
    java
    id("org.springframework.boot") version "3.5.0"
    id("io.spring.dependency-management") version "1.1.7"
}

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
```

Version numbers above are examples; Initializr fills in current ones.

The main tasks each plugin provides:

| Job | Maven goal | Gradle task |
|---|---|---|
| Run the app from source | `./mvnw spring-boot:run` | `./gradlew bootRun` |
| Build the executable JAR | `repackage` (bound to `package`, so `./mvnw package`) | `bootJar` (part of `assemble` / `build`) |
| Build an OCI container image with Cloud Native Buildpacks | `spring-boot:build-image` | `bootBuildImage` |
| Write build info for Actuator | `build-info` | `springBoot { buildInfo() }` |
| Ahead-of-time processing for native images | `process-aot` | `processAot` (with the GraalVM plugin) |

On Maven, `repackage` takes the plain JAR that `package` produced, renames it with a `.original` suffix, and writes the executable JAR in its place. On Gradle, the Boot plugin adds `bootJar` and keeps the plain `jar` task too (its output gets a `-plain` classifier). The Gradle plugin also *reacts* to other plugins: with `java` it creates `bootJar` and `bootRun`; with `io.spring.dependency-management` it imports Boot's BOM automatically; with the `war` plugin it creates `bootWar`.

`spring-boot-starter-parent` (Maven only) is more than a version source. It sets the Java release from `java.version`, UTF-8 encoding, sensible plugin configuration, and resource filtering of `application*.properties`/`.yml` using `@...@` delimiters (so `@project.version@` is replaced at build time; `${...}` is left for Spring to resolve at runtime). If your POM must have a different parent, you can import the BOM instead, as the next sections show, and configure the plugin yourself.

## Starter Dependencies {#c6-starters}

A **starter** is a dependency that contains almost no code and exists to pull in a coherent set of other dependencies for one capability. You declare `spring-boot-starter-web`, and you get Spring MVC, an embedded Tomcat, Jackson for JSON, validation API support, and Boot's own core and logging starters — all at mutually compatible versions.

Some common starters:

| Starter | Brings in |
|---|---|
| `spring-boot-starter` | Core: Boot, auto-configuration, logging (Logback via SLF4J), YAML support |
| `spring-boot-starter-web` | Spring MVC, embedded Tomcat, Jackson |
| `spring-boot-starter-webflux` | Spring WebFlux, Reactor Netty |
| `spring-boot-starter-data-jpa` | Spring Data JPA, Hibernate, HikariCP, Spring JDBC |
| `spring-boot-starter-validation` | Hibernate Validator (Jakarta Bean Validation) |
| `spring-boot-starter-security` | Spring Security |
| `spring-boot-starter-actuator` | Actuator endpoints, Micrometer |
| `spring-boot-starter-test` | JUnit Jupiter, AssertJ, Mockito, Hamcrest, JSONassert, JsonPath, Spring Test |

Starters work together with auto-configuration but are not the same thing. The starter puts libraries *on the classpath*; auto-configuration *notices* those libraries and creates beans. You could add `spring-webmvc` and `tomcat-embed-core` yourself and auto-configuration would still configure them — the starter is a convenience that picks the set and keeps it consistent.

Because a starter is only a list of dependencies, you can change its contents with ordinary build-tool features. To use Jetty instead of Tomcat, exclude `spring-boot-starter-tomcat` from the web starter and add `spring-boot-starter-jetty`. The naming convention is part of the contract: official starters are `spring-boot-starter-*`; third-party starters should be named `thirdparty-spring-boot-starter`, so they never look official.

Run `./mvnw dependency:tree` or `./gradlew dependencies --configuration runtimeClasspath` to see exactly what a starter brought in. It is the fastest way to answer "why is this library on my classpath?".

> [!NOTE] Spring Boot 4.0 modularization
> Spring Boot 4.0 split the large `spring-boot-autoconfigure` JAR into smaller, focused modules and reorganised several starters around them. The idea of starters is unchanged; some starter names and test dependencies differ. See [[c6-boot4-modularization]].

## BOM & Dependency Management {#c6-dependency-management}

A **BOM (bill of materials)** is a Maven POM whose only job is to declare versions for many artifacts in a `<dependencyManagement>` section. Importing it does not add any dependency; it says "if you use any of these artifacts, use this version". Spring Boot publishes one called **`spring-boot-dependencies`**, which lists versions for several hundred libraries — Spring Framework, Spring Data, Jackson, Hibernate, Tomcat, Micrometer, database drivers, test libraries and more — that the Boot team has tested together for that Boot release.

That is why the starters in the POM above have no `<version>`. Maven looks up `spring-boot-starter-web` in the managed versions inherited from `spring-boot-starter-parent` (whose own parent is `spring-boot-dependencies`). Upgrading Boot from 3.4.x to 3.5.x upgrades every managed library in one consistent step.

There are three ways to use the BOM:

1. **Inherit `spring-boot-starter-parent`** (Maven) — simplest; also gives plugin defaults.
2. **Import the BOM** (Maven) when you need another parent:

```xml title="pom.xml (importing the BOM)"
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-dependencies</artifactId>
            <version>3.5.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

3. **Gradle**: apply `io.spring.dependency-management` (which the Boot plugin then configures with Boot's BOM), or use Gradle's native platform support, `implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))`.

**Overriding a version.** Sometimes you need a newer patch of one library, for a security fix. With the parent or the dependency-management plugin, override the version *property* the BOM uses rather than writing a version on the dependency, so every artifact in that library family moves together:

```xml title="pom.xml"
<properties>
    <jackson-bom.version>2.19.1</jackson-bom.version>
</properties>
```

In Gradle with the dependency-management plugin the same is `extra["jackson-bom.version"] = "2.19.1"`. The property names are listed in the Boot reference documentation's "Dependency Versions" appendix. Note that a property override does not work when you *import* the BOM in Maven; there you declare your own BOM or managed version **before** the Spring Boot import, since the first declaration wins.

Override sparingly and only within compatible ranges. The BOM's value is that the combination was tested; replacing Hibernate 6 with an arbitrary other major version breaks that guarantee.

> [!WARNING] Hard-coded versions drift
> Adding `<version>` to a dependency that the BOM already manages pins it forever. The next Boot upgrade moves every other library forward and leaves that one behind, which is how projects end up with mismatched Jackson modules or a driver that no longer works with the pool. Remove such versions unless you have a written reason.

## Executable & Layered JARs {#c6-executable-jar}

An **executable JAR** (often called a fat JAR or uber JAR) is a single file that contains your classes, all your dependency JARs and a small launcher, and runs with `java -jar orders.jar`. No application server and no separate classpath are needed, which makes deployment a matter of copying one file or one container image.

Java itself has no standard way to load a JAR that is *inside* another JAR. Many "uber JAR" tools solve that by unpacking every dependency's classes into one flat JAR, which causes clashes when two libraries contain files with the same name. Boot keeps the dependency JARs intact and nests them, then uses its own launcher to read them. The layout:

```text title="Inside orders.jar"
META-INF/
  MANIFEST.MF
    Main-Class: org.springframework.boot.loader.launch.JarLauncher
    Start-Class: com.example.orders.OrdersApplication
org/springframework/boot/loader/...   # the launcher classes
BOOT-INF/
  classes/                            # your compiled classes and resources
  lib/                                # dependency JARs, stored unchanged
  classpath.idx                       # order of JARs on the classpath
  layers.idx                          # which files belong to which layer
```

When you run `java -jar`, the JVM reads `Main-Class` and starts Boot's `JarLauncher`. The launcher creates a class loader that can read classes from `BOOT-INF/classes` and from each JAR in `BOOT-INF/lib` (the nested JARs are stored uncompressed so they can be read in place), then calls the `main` method of the `Start-Class` — your application. From then on, your application runs normally.

```mermaid title="Starting an executable JAR"
flowchart LR
    A["java -jar orders.jar"] --> B["JVM reads MANIFEST.MF"]
    B --> C["JarLauncher (Main-Class)"]
    C --> D["Builds class loader over BOOT-INF/classes and BOOT-INF/lib/*.jar"]
    D --> E["Calls Start-Class main()"]
    E --> F["SpringApplication.run"]
```

The launcher package changed in **Spring Boot 3.2**: it is now `org.springframework.boot.loader.launch.JarLauncher`. Older articles show `org.springframework.boot.loader.JarLauncher`, which is the pre-3.2 class. A WAR built by Boot works the same way with `WarLauncher`, and can also be deployed to an external servlet container (see [[c6-war-deployment]]).

### Layered JARs

Container images are built in layers, and an image registry and runtime only transfer a layer when it changes. If the whole fat JAR is copied into an image as one file, then changing one line of your code produces a new 80 MB layer, even though the 79 MB of dependencies did not change.

A **layered JAR** solves this. The `layers.idx` file, written by default since Boot 2.4, splits the JAR's contents into four layers ordered from least to most frequently changed:

| Layer | Contents | Changes |
|---|---|---|
| `dependencies` | Released (non-SNAPSHOT) dependency JARs | On dependency upgrades |
| `spring-boot-loader` | The launcher classes | On Boot upgrades |
| `snapshot-dependencies` | SNAPSHOT dependency JARs | Often, in active development |
| `application` | Your classes and resources | Every build |

A Dockerfile can extract the layers and copy each into its own image layer, so a code change rebuilds and pushes only the small `application` layer. Since Boot 3.3 the extraction command is `java -Djarmode=tools -jar orders.jar extract --layers --launcher`, which writes one directory per layer; the older `-Djarmode=layertools` mode is deprecated. Cloud Native Buildpacks (`build-image` / `bootBuildImage`) use the same layer information automatically, so you get layered images without writing a Dockerfile. Image building is covered in [[c6-layered-container-images]] and [[c6-buildpacks]].

## DevTools & Restart Classloader {#c6-devtools}

**Spring Boot DevTools** (`spring-boot-devtools`) is a development-only dependency that makes the edit–run loop faster: when you recompile, it restarts the application automatically in a fraction of the time a full JVM restart takes, and it switches several defaults to values that suit development.

The fast restart comes from splitting classes across **two class loaders**. Classes that do not change — everything in third-party JARs — are loaded by a **base class loader** once, when the JVM starts. Classes you are actively editing — your project's `classes` directories — are loaded by a **restart class loader**. When DevTools sees a file change on the classpath, it closes the application context, throws away the restart class loader and every class it loaded, creates a new restart class loader, and starts the context again. The JVM stays up, and the thousands of library classes in the base loader are already loaded and JIT-compiled, so the restart typically takes a second or two instead of a cold start.

```mermaid title="DevTools restart"
flowchart TB
    Base["Base class loader: Spring, Hibernate, Jackson... (kept)"]
    R1["Restart class loader #1: com.example.orders.*"]
    R2["Restart class loader #2: com.example.orders.* (new code)"]
    Base --> R1
    R1 -. "file change: context closed, loader discarded" .-> R2
    Base --> R2
```

What triggers a restart is a change to the **classpath**, not to the source file. In Maven or Gradle that means recompiling; in IntelliJ IDEA you build the project (or enable automatic build), and Eclipse compiles on save. Changes under `static/`, `public/`, `templates/` and `META-INF/resources` do not restart the app by default, because they can be served fresh without one. DevTools also runs a **LiveReload** server (port 35729) that can tell a browser extension to refresh the page after a change.

Its **property defaults** turn off caching that gets in the way during development — for example template caching for Thymeleaf and other engines — and enable more detailed web logging. These defaults apply only while DevTools is active.

The restart approach has a known limit. Because your classes are in a different class loader from library classes, code that caches `Class` objects or deserialises objects across a restart can see two "versions" of the same class, producing a `ClassCastException` like `com.example.Order cannot be cast to com.example.Order`. When that happens, the fix is to configure which JARs belong in the restart loader (`META-INF/spring-devtools.properties`) or to restart fully. For much faster reloads without restarting the context, JVM tools such as JRebel replace classes in place; DevTools deliberately does not.

**Keeping it out of production.** Declare DevTools as `<optional>true</optional>` in Maven or with the `developmentOnly` configuration in Gradle; Initializr does this for you. Then it is not passed to other modules and, by default, not included in the repackaged JAR. As a second guard, DevTools disables itself when the application is launched from a fully packaged JAR with `java -jar`, or is started by a special class loader, because that is taken as a sign of production. It also offers remote restart support, which is off by default and should never be enabled on a public network.

## In real systems

Most teams create services from Initializr or from an internal template derived from it, check in the wrapper, and inherit `spring-boot-starter-parent` or a company parent that imports the Boot BOM and adds company starters (logging format, tracing, security defaults). Code review rejects hard-coded versions for managed libraries, and Boot upgrades are scheduled routinely because each one moves the whole tested set forward. Services grow from package by layer toward package by feature as they gain domains, sometimes with Spring Modulith tests enforcing boundaries. The deliverable is a layered JAR built into a container image by Buildpacks or a layered Dockerfile, and DevTools exists only on developer machines.

## Trade-offs and alternatives

Boot's conventions save enormous amounts of configuration, but they move some understanding out of sight: a developer can run a service for months without knowing which beans auto-configuration created. The cure is to look: `--debug` prints the condition evaluation report ([[c6-condition-report]]), and `/actuator/beans` lists every bean. The fat JAR is convenient but larger than a thin JAR on a shared classpath, and nested-JAR loading adds a small startup cost; for the fastest startup, GraalVM native images ([[c6-graalvm-native]]) or CRaC trade build time for start time. Plain Spring Framework remains reasonable for libraries, for applications embedded in an existing container, or where a team needs total control over every bean. Alternatives in the JVM world with similar goals include Quarkus and Micronaut, which do more work at build time.

## Common mistakes

- **Main class in a sub-package or the default package.** Beans outside the scan root are never registered. Keep the main class at the root.
- **Hard-coding versions of managed dependencies.** They drift on the next upgrade. Override the BOM property instead, and only when needed.
- **Mixing Boot versions across modules or plugins.** The Boot plugin version and the BOM version must match, or packaging and auto-configuration disagree.
- **Running the plain JAR.** On Maven the `.original` file and on Gradle the `-plain` JAR are not executable; run the repackaged one.
- **Shipping DevTools.** Without `optional` or `developmentOnly`, other modules inherit it; keep the default packaging exclusion.
- **Copying the fat JAR as one Docker layer.** Every build pushes the whole JAR; use layers or Buildpacks.
- **Confusing starters with auto-configuration.** Removing a starter removes libraries; excluding auto-configuration keeps libraries but stops Boot from configuring them.

## Interview perspective

- *"What is the difference between Spring and Spring Boot?"* Boot is built on the Framework and adds curated dependencies, auto-configuration with back-off, externalised configuration, embedded servers, executable packaging and Actuator. Stress that beans, DI and proxies are unchanged.
- *"What does `@SpringBootApplication` do, and why does its package matter?"* It combines `@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`; scanning starts at its package, so siblings are missed.
- *"How does Boot decide library versions?"* Through the `spring-boot-dependencies` BOM; explain overriding via properties.
- *"How does `java -jar` run a JAR with nested JARs?"* `JarLauncher` as `Main-Class`, a custom class loader over `BOOT-INF/lib`, then `Start-Class`. Follow-up: layered JARs and image caching.
- *"Why is DevTools restart faster than a cold start?"* Two class loaders; only the restart loader is discarded.

## Practice

1. Generate a Maven project with Spring Web and Actuator from Initializr. Explain each file in it to a colleague, then build and run it with `./mvnw spring-boot:run`.
2. Move the main class into a sub-package and add a controller in a sibling package. Observe the 404, then fix it two ways and decide which is better.
3. Run `./mvnw dependency:tree` and find which starter brings in Jackson. Override the Jackson version through the BOM property and confirm the change in the tree.
4. Build the JAR, run `jar tf` on it, and locate `MANIFEST.MF`, `BOOT-INF/lib` and `layers.idx`. Then extract the layers with the `tools` jar mode.
5. Add DevTools, change a controller's response, recompile, and time the restart. Compare with a full stop and start.
6. Reorganise a small package-by-layer project into package by feature, making repositories package-private.

```quiz
Q: The main class is `com.example.shop.app.ShopApplication` and a controller is `com.example.shop.orders.OrderController`. What happens?
- [ ] The controller is found because both are under `com.example.shop`
- [x] The controller is not registered, because component scanning starts at `com.example.shop.app` and only covers its sub-packages
- [ ] Startup always fails with a compile error
- [ ] Boot scans the whole classpath because no base package was given
> `@SpringBootApplication` scans the package of the annotated class and below. `com.example.shop.orders` is a sibling of `com.example.shop.app`, so it is outside the scan. The app usually still starts, which is why this bug is easy to miss — the endpoints just do not exist.
```

```quiz
Q: Why do starters in a Boot POM usually have no version element?
- [ ] Maven always picks the latest version when none is given
- [x] The versions are managed by the `spring-boot-dependencies` BOM inherited through the parent or imported
- [ ] Starters are bundled inside Spring Boot itself
- [ ] Initializr writes the versions into a hidden file
> Maven does not choose "latest" for a missing version; it fails unless a `dependencyManagement` entry supplies one. Boot's BOM supplies a tested version for each managed artifact.
```

```quiz
Q: What makes a DevTools restart faster than restarting the JVM?
- [ ] It hot-swaps changed methods inside the running classes
- [ ] It skips creating the ApplicationContext again
- [x] Library classes stay in a base class loader; only the restart class loader holding project classes is discarded and recreated
- [ ] It caches all beans to disk between restarts
> The context *is* rebuilt — that is what "restart" means. The saving is that the JVM and thousands of already-loaded library classes survive. In-place class replacement is what tools like JRebel do, not DevTools.
```

```quiz
Q: Why does a layered JAR speed up container image builds and deployments?
- [ ] It compresses dependencies more aggressively
- [x] It separates rarely changing dependencies from frequently changing application classes, so only the small changed layer is rebuilt and pushed
- [ ] It removes unused classes from dependencies
- [ ] It lets the JVM start without a class loader
> Image layers are cached by content. With dependencies in their own layer, a code change only produces a new `application` layer, and registries skip the unchanged ones.
```

## Quick revision {#quick-revision}

- Boot = Framework + curated dependencies (starters, BOM) + auto-configuration (backs off for your beans) + externalised config + embedded server + executable packaging + Actuator.
- `@SpringBootApplication` = `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`; main class in the root package.
- Initializr (start.spring.io, IDEs, HTTP API) generates build file, wrapper, main class, `application.properties`, a `@SpringBootTest` smoke test.
- Layout: `src/main/java`, `src/main/resources` (config, `static/`, `templates/`, `db/migration`), `src/test/java` mirrors main; never commit `target/` or `build/`.
- Package by layer: simple, but everything public and changes spread. Package by feature: cohesive, package-private internals, easier to split.
- Plugins: `spring-boot:run`/`bootRun`, `repackage`/`bootJar`, `build-image`/`bootBuildImage`, `build-info`, AOT.
- Starters are dependency bundles; auto-configuration reacts to the classpath.
- BOM `spring-boot-dependencies`; override with version properties (e.g. `jackson-bom.version`), not hard-coded versions.
- Executable JAR: `BOOT-INF/classes`, `BOOT-INF/lib`, `Main-Class: org.springframework.boot.loader.launch.JarLauncher` (3.2+), `Start-Class` = your app.
- Layers: `dependencies`, `spring-boot-loader`, `snapshot-dependencies`, `application`; extract with `-Djarmode=tools` (3.3+).
- DevTools: base + restart class loaders, restart on classpath change, LiveReload 35729, dev-friendly defaults, `optional`/`developmentOnly`, disabled under `java -jar`.

## Key takeaways {#key-takeaways}

- Spring Boot does not replace the Spring Framework; it assembles it for you with defaults you can override.
- The location of the main class defines the component-scan root, so keep it at the top of your package tree.
- Package by feature scales better than package by layer because it keeps related code together and lets the compiler hide internals.
- Let the Boot BOM choose versions; override a whole library family through its property only when you must.
- The executable JAR runs through Boot's own launcher and nested-JAR class loader, and its layers make container images cheap to rebuild.
- DevTools speeds up development by discarding only your classes on restart, and is designed never to run in production.
