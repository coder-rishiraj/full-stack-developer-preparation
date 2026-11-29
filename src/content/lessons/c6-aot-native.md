---
summary: Spring normally works out your application's structure at start-up, using reflection, classpath scanning and runtime proxies. Ahead-of-time (AOT) processing moves that work to build time, which makes start-up faster on the JVM and makes GraalVM native images possible. You will learn what Spring generates, why native images need reflection hints, how to build and test them, and when the trade-off — or an alternative such as CRaC — is worth it.
difficulty: advanced
minutes: 55
objectives:
  - Explain what Spring AOT processing does at build time and which runtime flexibility it removes
  - Describe how a GraalVM native image is built under the closed-world assumption and why reflection breaks without metadata
  - Register RuntimeHints for reflection, resources, serialization and proxies, and test that they are present
  - Build and test a Spring Boot application as a native image, and diagnose typical native-only failures
  - Compare native images, AOT on the JVM, CDS/AOT caches and CRaC for a given workload
---

## Introduction

A typical Spring Boot service takes a few seconds to start and uses a few hundred megabytes of
memory before it handles a single request. For a long-running service that is fine: it starts
once and runs for weeks. For a function that scales from zero on each burst of traffic, a CLI
tool, or a fleet of hundreds of small containers, those seconds and megabytes cost money and
latency.

Where does the start-up time go? Much of it is Spring discovering your application: scanning the
classpath for `@Component` classes, parsing annotations, evaluating hundreds of
`@ConditionalOn…` conditions in auto-configuration, creating bean definitions, generating proxy
classes with CGLIB, and calling constructors through reflection. The JVM adds its own costs:
loading and verifying thousands of classes and interpreting code until the Just-In-Time (JIT)
compiler has optimised the hot paths.

Spring Framework 6 and Spring Boot 3 offer a different deal. **Ahead-of-time (AOT) processing**
does the discovery once, at build time, and writes the result out as plain Java code. That code
can run on the normal JVM for a modest start-up gain, or it can be fed to **GraalVM Native Image**,
which compiles the whole application into a standalone native executable that starts in tens of
milliseconds. The price is flexibility: decisions that Spring used to make at start-up are frozen
at build time, and anything the build cannot see — reflection on a class named in a string, a
resource loaded by path — must be declared explicitly.

This lesson covers that whole chain: Spring AOT, native images, the hints that connect them, the
generated code, how to build and test, the trade-offs, and **CRaC**, a JVM-based alternative that
attacks start-up time from the opposite direction.

## Before you start

- **Spring Boot start-up and auto-configuration** — what happens inside `SpringApplication.run`
  and how conditions select beans. See [[c6-spring-application]] and [[c6-auto-configuration]].
- **Bean definitions and the container** — the difference between a bean definition and a bean
  instance, and the refresh lifecycle. See [[c5-bean-definition]] and [[c5-container-internals]].
- **Proxies** — why Spring creates JDK and CGLIB proxies for `@Transactional` and
  `@Configuration`. See [[c5-proxies]] and [[c5-jdk-vs-cglib]].
- **The JVM's class loading and JIT** — loading, linking and tiered compilation. See
  [[c2-class-loading]] and [[c2-jit]].
- **Spring Boot testing** — for the native testing section. See [[c6-testing]].

## The intuition

Imagine a restaurant that, every morning before opening, reads every recipe book on its shelves,
decides which dishes it will serve today, buys the ingredients and lays out the stations. Opening
takes an hour, but the kitchen can react to anything: a new recipe book on the shelf is picked up
the next morning.

AOT processing is deciding the menu the night before and printing a precise prep sheet. In the
morning the staff follow the sheet and open in ten minutes. A native image goes further: the
restaurant is rebuilt overnight to contain only the stations and ingredients on that menu, with
the stations already set up. It opens almost instantly and takes less floor space. But if a
customer orders something not on the printed menu, there is no recipe book left to consult. That
is the trade: speed in exchange for knowing, in advance, everything you will need.

The analogy stops working in one place: a native image is not simply "the JVM, but faster". It
is a different runtime with no JIT compiler, so long-running peak throughput can be lower than a
warmed-up JVM. That trade-off is covered in [[c6-native-tradeoffs]].

## Spring AOT processing {#c6-spring-aot}

**Spring AOT processing** is a build-time step, introduced in Spring Framework 6.0 and Spring Boot
3.0, that starts your application context far enough to compute its bean definitions, then writes
those definitions out as Java source code instead of creating the beans. At run time, Spring can
load the generated code directly and skip classpath scanning, annotation parsing and condition
evaluation.

### What the build step does

When you run `./gradlew processAot` (Gradle) or `mvn spring-boot:process-aot` (Maven, usually
triggered by the `native` profile), the Spring Boot build plugin:

1. Runs your `main` class in a special AOT mode. `SpringApplication` creates the application
   context and calls `refreshForAotProcessing` rather than `refresh`. This runs the bean factory
   post-processors — component scanning, `@Configuration` class parsing, auto-configuration
   imports and condition evaluation — so the full set of **bean definitions** is known. It does
   **not** instantiate your beans: no constructors run, no database connections open.
2. Hands each bean definition to AOT contributors, which generate Java code that recreates that
   definition directly: which class, which constructor or factory method, which dependencies.
3. Collects **runtime hints** — notes about reflection, resources, serialization and proxies that
   the application will need at run time — from Spring itself, from libraries and from your code.
4. Writes everything out: generated source files, generated class files (such as CGLIB proxy
   classes), and GraalVM metadata files.

Where it lands depends on the build tool. With Gradle the sources go to
`build/generated/aotSources` and the metadata to `build/generated/aotResources`; with Maven they go
under `target/spring-aot/main/`. You can open these files; they are ordinary Java.

### Running AOT-processed code on the JVM

The generated code is used automatically in a native image. On a normal JVM it is ignored unless
you ask for it with the system property `spring.aot.enabled`:

```bash title="terminal"
java -Dspring.aot.enabled=true -jar build/libs/shop-0.0.1-SNAPSHOT.jar
```

With that flag, Spring registers the pre-computed bean definitions instead of scanning and
evaluating conditions. Start-up typically improves somewhat (the exact amount depends on the
application; scanning and condition evaluation are only part of start-up), and, more usefully, you
can check on the JVM that your application still works under AOT's restrictions before investing
in a slow native build.

### The closed-world restrictions

Because the bean definitions were computed at build time, anything that would have changed them at
run time is no longer consulted. The Spring Boot documentation lists these restrictions, and every
one follows from that single fact:

- **The classpath is fixed at build time.** A JAR added later is not scanned.
- **Bean definitions cannot change at run time.** You cannot register beans conditionally based on
  something only known at start-up.
- **`@Profile` and profile-specific configuration are evaluated at build time.** Activating a
  different profile at run time does not add or remove beans; the profiles that matter must be set
  when AOT processing runs.
- **Conditions are evaluated at build time.** `@ConditionalOnProperty(name = "cache.enabled")`
  is decided by the property value seen during the build. Changing the property at run time still
  changes the *values* bound into beans, but not *which* beans exist.

Property values themselves stay dynamic. `server.port`, a database URL, a timeout in
`@ConfigurationProperties` — all of these are still read from the environment at start-up. What is
frozen is the *shape* of the context, not its configuration values. Keeping that distinction clear
answers most "does this still work with AOT?" questions.

A few coding habits make AOT's job harder. A `@Bean` method should declare the most precise return
type it can (`MyServiceImpl` rather than `Object`), because the generated code and the hints are
derived from declared types. Bean definitions registered programmatically with an instance
supplier lambda cannot be turned into code, because a lambda's body is not inspectable. And
`BeanFactoryPostProcessor` implementations that modify definitions based on run-time state will
not behave the same.

## Generated initializers and proxies {#c6-aot-generated-code}

The output of Spring AOT is plain Java source code that rebuilds your application context without
reflection-based discovery. Two kinds of artifact matter most: **generated bean definition and
initializer classes**, which replace scanning and condition evaluation, and **pre-generated proxy
classes**, which replace runtime bytecode generation.

### Bean definitions as code

For a configuration class like this:

```java title="ShopConfig.java"
@Configuration(proxyBeanMethods = false)
public class ShopConfig {

    @Bean
    PriceService priceService(TaxRates rates) {
        return new PriceService(rates);
    }
}
```

AOT generates a companion class named after it with a `__BeanDefinitions` suffix. Simplified, it
looks like this:

```java title="ShopConfig__BeanDefinitions.java (generated, simplified)"
public class ShopConfig__BeanDefinitions {

    public static BeanDefinition getShopConfigBeanDefinition() {
        RootBeanDefinition def = new RootBeanDefinition(ShopConfig.class);
        def.setInstanceSupplier(ShopConfig::new);
        return def;
    }

    private static BeanInstanceSupplier<PriceService> getPriceServiceInstanceSupplier() {
        return BeanInstanceSupplier.<PriceService>forFactoryMethod(
                ShopConfig.class, "priceService", TaxRates.class)
            .withGenerator((registeredBean, args) -> registeredBean.getBeanFactory()
                .getBean(ShopConfig.class).priceService(args.get(0)));
    }

    public static BeanDefinition getPriceServiceBeanDefinition() {
        RootBeanDefinition def = new RootBeanDefinition(PriceService.class);
        def.setInstanceSupplier(getPriceServiceInstanceSupplier());
        return def;
    }
}
```

This is a fragment for reading, not for running; the real file has more detail and Spring
generates it for you. What matters is what it *contains*: a direct call to
`ShopConfig::new` and a direct call to `priceService(...)`. At run time no annotation needs to be
read and no method needs to be found by reflection. GraalVM, analysing this code, can see that
`PriceService`'s constructor is reachable, because there is an ordinary Java call to it.

For components with constructor injection the pattern is the same, with the constructor called
directly. Field and setter injection with `@Autowired` still need reflective access to the field
or method, which Spring registers as hints automatically — one more reason constructor injection
is preferred ([[c5-constructor-injection]]).

### The application context initializer

The generated definitions are tied together by a class named after your application, for example
`ShopApplication__ApplicationContextInitializer`. It is an `ApplicationContextInitializer` that
registers every bean definition, in order, into the bean factory. When AOT mode is active,
`SpringApplication` looks for this class and uses it instead of running component scanning and
configuration parsing. In effect, the work that `ConfigurationClassPostProcessor` did at every
start-up was done once, and its result is replayed.

### Proxies generated at build time

Spring creates two kinds of proxy at run time on the JVM. **CGLIB** proxies are subclasses
generated as bytecode while the application runs — used for `@Configuration` classes with
`proxyBeanMethods = true` and for class-based AOP proxies such as `@Transactional` on a class
without an interface. **JDK dynamic proxies** implement interfaces using
`java.lang.reflect.Proxy`.

A native image cannot define new classes at run time, so runtime CGLIB generation is impossible.
Spring AOT therefore generates CGLIB proxy classes during the build and writes them out as class
files (with names like `ShopConfig$$SpringCGLIB$$0`) that are compiled into the image like any
other class. For JDK proxies, the interfaces of each proxy must be registered as proxy hints so
GraalVM can generate the proxy class at image build time; Spring registers hints for the proxies it
knows it will create, such as Spring Data repository interfaces.

The consequence for you: AOP proxies that Spring itself creates generally work. Proxies your own
code creates at run time with `Proxy.newProxyInstance` need a hint
([[c6-runtime-hints]]). And this is one reason `@Configuration(proxyBeanMethods = false)` is common
in Boot code: no proxy is needed at all.

### Other generated output

AOT also generates code for `@Autowired` injection points (`__Autowiring` classes), for
persistence-unit scanning in JPA (so entity classes do not have to be found by classpath scanning),
and, for tests, a separate set of initializers for each test context ([[c6-native-testing]]).
Reading these files is the best way to understand what Spring is doing; they live in the generated
sources directory named earlier.

## GraalVM native images {#c6-graalvm-native}

A **native image** is a standalone executable produced by GraalVM's `native-image` tool from your
compiled Java classes. It contains your code, the parts of the JDK and libraries it uses, and a
small runtime called **Substrate VM** that provides garbage collection and thread management. It
does not contain a JVM in the usual sense: no bytecode interpreter, no JIT compiler, no class
loading from JAR files at run time. You run it like any native program: `./shop`.

### How the image is built

`native-image` performs a **points-to analysis** starting from entry points (your `main` method
and anything registered as reachable). It follows every method call, field access and allocation it
can see to compute the set of reachable classes, methods and fields. Only those are compiled — ahead
of time, to machine code — and everything else is left out. This rests on the
**closed-world assumption**: all code that will ever run is known at build time.

During the build, some classes are also **initialised at build time**: their static initialisers
run inside the build, and the resulting objects are stored in an **image heap** that is part of the
executable. At start-up that heap is mapped into memory rather than rebuilt, which is a large part
of why native images start so quickly. GraalVM initialises classes at run time by default and only
initialises at build time those that are safe or explicitly configured; Spring and its libraries
configure this where appropriate.

```mermaid title="From source to native executable in a Spring Boot build"
flowchart LR
  A["Java sources"] --> B["javac: class files"]
  B --> C["Spring AOT: generated code + hints"]
  C --> D["javac: compile generated code"]
  D --> E["native-image: points-to analysis"]
  E --> F["AOT compile reachable code + image heap"]
  F --> G["Native executable"]
```

### Why reflection breaks

Static analysis sees ordinary calls. It cannot see what a string will name at run time. Consider
this program:

```java title="ReflectionByName.java"
import java.lang.reflect.Method;

public class ReflectionByName {
    public static class Greeter {
        public String greet(String name) { return "Hello, " + name; }
    }

    public static void main(String[] args) throws Exception {
        // The class name is only known at run time, so a static analysis cannot see it.
        String className = args.length > 0 ? args[0] : "ReflectionByName$Greeter";
        Class<?> type = Class.forName(className);
        Object instance = type.getDeclaredConstructor().newInstance();
        Method greet = type.getMethod("greet", String.class);
        System.out.println(greet.invoke(instance, "native"));
    }
}
```

```output
Hello, native
```

On the JVM this prints `Hello, native`: the JVM loads `Greeter` on demand when `Class.forName`
asks for it. In a native image, the analysis sees a `Class.forName` call whose argument comes from
`args`. It cannot know that `Greeter`, its constructor or `greet` will be needed. (GraalVM does
fold simple cases where the argument is a compile-time constant, but here it is not.) Unless
metadata says otherwise, the image is built without reflective access to them, and at run time the
call fails — typically with `ClassNotFoundException` or a `MissingReflectionRegistrationError`,
depending on the GraalVM version and settings. The native behaviour was not run for this lesson;
it is described from the GraalVM documentation.

The same applies to anything dynamic: resources loaded with `getResource("templates/x.html")`,
Java serialization, JDK proxies, and JNI. Spring historically used all of these heavily, which is
why Spring AOT exists: it converts most of Spring's own dynamic behaviour into either plain code or
explicit metadata.

### Building a Spring Boot native image

Spring Boot 3 requires GraalVM for JDK 17 or later (GraalVM Community, Oracle GraalVM, or
BellSoft Liberica Native Image Kit). There are two routes:

```bash title="terminal"
# 1. Native executable using a local GraalVM (Gradle with org.graalvm.buildtools.native)
./gradlew nativeCompile          # output: build/native/nativeCompile/shop

# Maven equivalent (spring-boot-starter-parent provides the 'native' profile)
mvn -Pnative native:compile      # output: target/shop

# 2. Container image via Cloud Native Buildpacks; needs Docker, not a local GraalVM
./gradlew bootBuildImage         # with the native plugin applied, builds a native image
mvn -Pnative spring-boot:build-image
```

The build is slow and memory-hungry: several minutes and several gigabytes of RAM for a medium
application is normal, compared with seconds for a JAR. The result is platform-specific: an image
built on macOS ARM runs only on macOS ARM, which is why the buildpack route (building inside a
Linux container) is common for deployment. See [[c6-buildpacks]].

### What is different at run time

- **No JIT.** Code was compiled once, ahead of time, without run-time profiles. Oracle GraalVM
  offers Profile-Guided Optimisation (PGO) to recover some peak performance.
- **Garbage collection.** GraalVM Community Edition uses the Serial GC by default; Oracle GraalVM
  also offers G1 on Linux. Neither offers the full range of HotSpot collectors or tuning flags.
- **No dynamic class loading.** You cannot load plugins or agents at run time; Java agents for
  monitoring, for example, are not supported in the same way.
- **Tooling differs.** JFR, heap dumps and JMX have partial native support, enabled at build time.
  Debugging uses native debuggers (GDB) with debug info.

## RuntimeHints and reflection metadata {#c6-runtime-hints}

**RuntimeHints** is Spring's API for declaring, at build time, the dynamic behaviour your application
will need at run time: which classes, constructors, methods and fields will be accessed by
reflection; which resources will be loaded; which types will go through Java serialization; and
which interface combinations will be used for JDK proxies. Spring AOT collects all registered hints
and writes them as **GraalVM reachability metadata** — JSON files under
`META-INF/native-image/<groupId>/<artifactId>/` (historically `reflect-config.json`,
`resource-config.json` and friends; newer GraalVM releases use a single
`reachability-metadata.json`). `native-image` reads these files and keeps the declared elements.

You need hints only for dynamic behaviour that neither Spring nor your libraries already cover.
Spring registers hints for its own infrastructure, for your beans, and for many common cases such as
`@RequestBody`/`@ResponseBody` types in controllers. Library hints come from the libraries
themselves or from the community **GraalVM Reachability Metadata Repository**, which the native
build plugin uses automatically.

### Registering hints with a RuntimeHintsRegistrar

```java title="ShopRuntimeHints.java"
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.TypeReference;

public class ShopRuntimeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        // A plugin class we instantiate by name from configuration
        hints.reflection().registerType(
            TypeReference.of("com.shop.discounts.SeasonalDiscount"),
            MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS,
            MemberCategory.INVOKE_PUBLIC_METHODS);

        // Files read with ClassPathResource at run time
        hints.resources().registerPattern("pricing/*.csv");

        // A type sent through Java serialization (e.g. a legacy cache)
        hints.serialization().registerType(CartSnapshot.class);

        // A JDK proxy we create ourselves with Proxy.newProxyInstance
        hints.proxies().registerJdkProxy(AuditedRepository.class);
    }
}
```

Activate the registrar from any configuration class or bean:

```java title="ShopConfig.java"
@Configuration(proxyBeanMethods = false)
@ImportRuntimeHints(ShopRuntimeHints.class)
public class ShopConfig { }
```

Each call corresponds to one kind of dynamic access. `MemberCategory` controls how much is kept:
`INVOKE_PUBLIC_METHODS` keeps public methods invocable, `DECLARED_FIELDS` keeps field access, and so
on. Registering the minimum keeps the image smaller.

### Shortcuts for common cases

- **`@RegisterReflectionForBinding(Type.class)`** on a bean or configuration class registers the
  type and the types of its properties for data binding — the usual fix when you serialise JSON with
  a manually created `ObjectMapper` or `RestClient` and the type is not a controller parameter.
- **`@Reflective`** on a method or class marks it for reflection; Spring processes it during AOT.
- **`@RegisterReflection`** (Spring Framework 6.2) declares reflection on types listed in the
  annotation, without writing a registrar.

### Testing that hints exist

Hints are code, and a missing hint is a bug that only appears in a slow native build. Spring
provides `RuntimeHintsPredicates` to check them in an ordinary, fast JVM unit test:

```java title="ShopRuntimeHintsTest.java"
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

class ShopRuntimeHintsTest {

    @Test
    void registersPricingFilesAndDiscountClass() {
        RuntimeHints hints = new RuntimeHints();
        new ShopRuntimeHints().registerHints(hints, getClass().getClassLoader());

        assertThat(RuntimeHintsPredicates.resource().forResource("pricing/eu.csv"))
            .accepts(hints);
        assertThat(RuntimeHintsPredicates.reflection().onType(SeasonalDiscount.class))
            .accepts(hints);
    }
}
```

### Finding what is missing: the tracing agent

When you do not know which hints a library needs, run the application (or its tests) on a normal
JVM with GraalVM's tracing agent attached:

```bash title="terminal"
java -agentlib:native-image-agent=config-output-dir=/app/native-config -jar shop.jar
```

The agent records every reflective call, resource load, proxy and serialization the run performs
and writes metadata files. Exercise the code paths you care about while it runs, because it only
records what actually happens. Treat its output as a starting point to review and trim, not as a
final answer: it captures test-only paths and misses paths you did not exercise.

## Native build and test lifecycle {#c6-native-testing}

Building a native image takes minutes, so a sensible lifecycle catches as many problems as possible
in the cheap stages and uses native builds as a final gate. Spring Boot and the GraalVM Native Build
Tools support three levels, each slower and more faithful than the last.

### Level 1: JVM tests with hints checks

Your normal unit, slice and integration tests run on the JVM as always ([[c6-testing]]). Add
`RuntimeHintsPredicates` tests for any registrar you write. These run on every commit.

### Level 2: AOT on the JVM

Run the AOT-processed application on the JVM with `-Dspring.aot.enabled=true`. This catches
AOT-specific failures — a bean that depended on a run-time condition, a profile that was expected to
add beans — in seconds rather than minutes, because no native compilation happens. Tests can also be
processed: `processTestAot` (Gradle) generates initializers for each distinct test context, which
the native test run then uses.

### Level 3: native tests

```bash title="terminal"
./gradlew nativeTest            # Gradle: AOT-process tests, build a native test image, run it
mvn -PnativeTest test           # Maven equivalent
```

`nativeTest` AOT-processes your test classes, compiles them together with the application and
JUnit into a native executable, and runs that executable. This is the only level that proves the
image works: reflection, resources and proxies behave exactly as in production.

It has limitations. Mockito relies on run-time bytecode generation, so tests using Mockito or
`@MockitoBean` are not supported in native images; mark them with `@DisabledInAotMode` or keep them
out of the native test run. Because a test context's shape is fixed at build time, features that
change it at run time are limited in the same way as for the application. Testcontainers works,
because containers are started by your test code, but the native test executable must be able to
reach Docker.

A common CI arrangement is: unit and slice tests on every push; AOT-on-JVM smoke test on every
push; `nativeTest` and a native build on merges to the main branch or nightly, because they take
several minutes and a lot of memory.

### Diagnosing native-only failures

The failures that appear only in the native image fall into a few families, and the message usually
tells you which:

| Symptom | Likely cause | Fix |
|---|---|---|
| `ClassNotFoundException` or `MissingReflectionRegistrationError` | Reflection on a type without a hint | `RuntimeHintsRegistrar` or `@RegisterReflectionForBinding` |
| JSON field missing or empty object `{}` | Jackson cannot see getters/record components | `@RegisterReflectionForBinding` on the type |
| Resource returns `null` | Resource not included in the image | `hints.resources().registerPattern(...)` |
| Error mentioning a proxy class | JDK proxy interfaces not registered | `hints.proxies().registerJdkProxy(...)` |
| Bean missing that exists on the JVM | Condition or profile evaluated differently at build time | Set profiles/properties during AOT, or restructure |
| Error at image build about class initialisation | A class initialised at build time captured run-time state | Configure run-time initialisation for that class |

## Startup and memory versus build and compatibility {#c6-native-tradeoffs}

Choosing a native image is an engineering trade-off with measurable benefits and real costs. The
benefits are at **start-up and idle memory**; the costs are at **build time, peak throughput,
tooling and compatibility**. Whether it is worth it depends on how your service is deployed and
how long each instance lives.

### What you gain

- **Start-up time.** A small Spring Boot web service that starts in 1–3 seconds on the JVM commonly
  starts in well under 100 milliseconds as a native image. The exact numbers depend heavily on the
  application and hardware, so measure your own.
- **Memory footprint.** Resident memory at idle is typically a fraction of the JVM's, because there
  is no JIT compiler, no class metadata for unused classes, and no bytecode to keep.
- **Instant peak performance.** There is no warm-up: the first request runs compiled code. On the
  JVM, early requests run in the interpreter until the JIT catches up.
- **Smaller container images and attack surface**, since no JDK is shipped.

### What you pay

- **Build time and resources.** Minutes and gigabytes per build instead of seconds. That slows CI
  and the inner development loop, which is why developers work on the JVM and build native in CI.
- **Peak throughput.** For long-running, CPU-heavy services, a warmed-up HotSpot JIT, which
  optimises using live profiles, often matches or beats native code compiled without profiles.
  Oracle GraalVM's PGO narrows the gap.
- **Garbage collector choice.** Fewer collectors and tuning options than HotSpot (no ZGC or
  Shenandoah), which matters for large heaps and strict latency targets. See [[c2-gc-collectors]].
- **Compatibility.** Every library that uses reflection, dynamic proxies or bytecode generation needs
  metadata. Most mainstream Spring ecosystem libraries work; less common ones may not.
- **Flexibility.** Fixed classpath, fixed bean set, profiles decided at build time, no Java agents.
- **Observability tooling** is less mature than on HotSpot.

### Choosing

| Workload | Good fit | Reasoning |
|---|---|---|
| Serverless function, scale-to-zero | Native image | Start-up latency is paid on every cold start |
| CLI tool | Native image | Start-up dominates total run time |
| Many small, mostly idle microservices | Native image or CRaC | Memory per instance dominates cost |
| Large, long-running, CPU-heavy service | JVM (HotSpot) | Peak throughput and GC choice matter more than start-up |
| Application using agents or plugins | JVM | Dynamic loading unavailable in native |

There is a middle ground on the JVM. **Class Data Sharing (CDS)** stores pre-parsed class metadata
in an archive; Spring Boot 3.3 added support for creating one with a training run, and JDK 24's
**AOT cache** (JEP 483, from Project Leyden) extends the idea to cache loaded and linked classes,
which Spring Boot 3.5 supports. These give a meaningful start-up improvement with no change to the
programming model and no closed-world restrictions. They are smaller gains than a native image but
cost almost nothing. CRaC, the next section, is another JVM-based option.

## CRaC checkpoint/restore {#c6-crac}

**CRaC (Coordinated Restore at Checkpoint)** is an OpenJDK project that lets you take a snapshot of a
running, warmed-up JVM process and later start new processes from that snapshot. Instead of making
start-up cheaper, it skips start-up entirely: the restored process resumes with Spring's context
already refreshed, classes loaded and the JIT's compiled code in place. Restores typically take tens
of milliseconds.

The word *coordinated* is the key idea. A raw process snapshot would capture open sockets, file
handles and database connections that are meaningless when the snapshot is restored later on a
different machine. CRaC gives the application a chance to close those resources before the
checkpoint and reopen them after restore.

### How it works

CRaC uses CRIU (Checkpoint/Restore In Userspace), a Linux facility, to save process memory to
files. It therefore needs Linux and a **CRaC-enabled JDK** — for example Azul Zulu with CRaC or
BellSoft Liberica JDK with CRaC; standard OpenJDK builds do not include it. The `org.crac` API
provides a `Resource` interface with `beforeCheckpoint` and `afterRestore` callbacks.

Spring Framework 6.1 and Spring Boot 3.2 integrate CRaC with the Spring lifecycle. When a checkpoint
is requested, Spring **stops** all `Lifecycle` beans (closing connection pools, stopping the web
server's connectors, pausing schedulers); after restore it **starts** them again. You add the
`org.crac:crac` dependency so Spring can detect CRaC support.

```bash title="terminal"
# 1. Start the app with a checkpoint directory, warm it up with some traffic
java -XX:CRaCCheckpointTo=/app/checkpoint -jar shop.jar

# 2. From another shell, trigger the checkpoint (the process exits after saving)
jcmd shop.jar JDK.checkpoint

# 3. Later, possibly many times and on other machines with the same JDK and CPU type
java -XX:CRaCRestoreFrom=/app/checkpoint
```

Spring can also checkpoint automatically at the end of start-up with
`-Dspring.context.checkpoint=onRefresh`. That is convenient in a container build step, but the
snapshot then contains a context that has started and not served traffic, so the JIT has done little
warm-up.

### What to watch

- **Secrets and state in the snapshot.** Everything in memory is in the checkpoint files: loaded
  credentials, tokens, cached data. Treat checkpoint images as sensitive, and prefer loading secrets
  after restore. See [[c9-secrets]].
- **Values captured at checkpoint time.** Random seeds, `Instant.now()` cached at start-up, host
  names and generated IDs are restored as they were. Anything that must be unique per instance
  should be created after restore.
- **Resources that are not coordinated.** If a library holds an open file or socket and does not
  implement CRaC's callbacks, the checkpoint fails with an error naming it. Spring's lifecycle
  covers its own components; others may need a custom `Resource`.
- **Platform constraints.** Linux only, CRaC-enabled JDK only, and the restore machine needs a
  compatible CPU and kernel. Running CRIU may need extra container privileges.

### CRaC versus native images

| | Native image | CRaC |
|---|---|---|
| Start-up | Tens of ms | Tens of ms (restore) |
| Peak performance | No JIT; PGO helps | Full HotSpot JIT, already warm if trained |
| Memory | Low | JVM-sized |
| Restrictions | Closed world, hints, fixed bean set | Resource coordination, Linux, special JDK |
| Build | Slow native compile | Run the app once to create the checkpoint |
| Risk | Library compatibility | Secrets and stale state in the snapshot |

CRaC keeps the full JVM and its programming model and suits services that need both fast start-up
and HotSpot's peak performance; native images win when memory footprint matters as much as start-up
time.

## In real systems

- **Serverless and scale-to-zero platforms** (AWS Lambda, Google Cloud Run, Knative) are the most
  common home for native Spring Boot images, because cold starts are visible to users. AWS Lambda
  SnapStart takes a CRaC-like snapshot approach for JVM functions.
- **Teams develop on the JVM and build native in CI.** The inner loop uses normal `bootRun` and JVM
  tests; a pipeline stage runs `nativeTest` and builds the image with buildpacks.
- **Hints live next to the code that needs them.** A feature that reads a resource file by path ships
  its own `RuntimeHintsRegistrar` and a predicate test.
- **Libraries publish metadata.** Mature libraries include `META-INF/native-image` metadata or appear
  in the GraalVM reachability metadata repository; checking that is part of choosing a dependency for
  a native service.

## Common mistakes

> [!MISTAKE] Expecting run-time profiles to change beans
> With AOT, `SPRING_PROFILES_ACTIVE=prod` at run time still changes property values but does not
> add or remove `@Profile("prod")` beans that were evaluated at build time. Set the profiles that
> shape the context during AOT processing, or use properties instead of profiles to switch
> behaviour.

- **Testing only on the JVM, then building native once before release.** Native-only failures
  appear late and slowly. Run AOT on the JVM early and `nativeTest` regularly.
- **Copying the tracing agent's output wholesale.** It contains test-only and incidental entries and
  misses unexercised paths. Review it and convert it to targeted hints.
- **Creating `RestClient` or `ObjectMapper` payload types outside controllers without hints.**
  Jackson needs reflection on those types; use `@RegisterReflectionForBinding`.
- **Loose `@Bean` return types.** Returning an interface or `Object` hides the concrete type from
  AOT; return the most specific type.
- **Assuming native is always faster.** For long-running CPU-bound services, measure throughput
  against a warmed JVM before switching.
- **Shipping CRaC checkpoints with secrets inside.** Load credentials after restore and protect
  checkpoint files like any credential store.

## Interview perspective

**"What does Spring AOT do?"** It runs the context's bean factory post-processing at build time,
computes the bean definitions without instantiating beans, and generates Java code that registers
them directly, plus runtime hints for GraalVM. A strong answer adds the consequence: classpath,
profiles and conditions are fixed at build time, while property values stay dynamic.

**"Why do native images need reflection configuration?"** Because `native-image` builds under the
closed-world assumption from a static reachability analysis and cannot see classes named in strings.
Anything accessed reflectively must be declared, or it is left out of the image. Follow-up: "How do
you add it in Spring?" — `RuntimeHintsRegistrar` with `@ImportRuntimeHints`, or
`@RegisterReflectionForBinding`, tested with `RuntimeHintsPredicates`.

**"When would you not use a native image?"** Long-running, CPU-heavy services that benefit from JIT
profiles; applications needing agents, dynamic class loading or specific GC tuning; teams for whom
multi-minute builds hurt more than start-up time does.

**"How does CRaC differ from a native image?"** CRaC snapshots a warmed-up HotSpot JVM and restores
it, keeping the JIT and full Java dynamism but requiring Linux, a CRaC JDK, and coordinated resource
handling; native images compile ahead of time into a smaller executable with closed-world
restrictions.

## Practice

1. Run `processAot` on a small Spring Boot application and open the generated sources. Find the
   `__BeanDefinitions` class for one of your `@Configuration` classes and identify the direct
   constructor or factory-method call for each bean.
2. Start the same application with `-Dspring.aot.enabled=true`. Add `@Profile("dev")` to a bean,
   run AOT without the `dev` profile, then start with `--spring.profiles.active=dev`. Is the bean
   present? Explain why.
3. Write a `RuntimeHintsRegistrar` that registers a resource pattern and a class used through
   `Class.forName`, plus a `RuntimeHintsPredicates` test that fails if either registration is
   removed.
4. Modify `ReflectionByName` so the class name comes from a resource file. List every hint a native
   image would now need.
5. For three services you know (for example a nightly batch job, a public API under steady load, and
   a webhook receiver that is idle most of the day), decide between JVM, JVM with an AOT cache,
   native image and CRaC, and justify each choice in two sentences.

```quiz
Q: A Spring Boot 3 application built as a native image has a bean annotated @ConditionalOnProperty(name = "cache.enabled", havingValue = "true"). The AOT build ran with cache.enabled unset. At run time the operator sets cache.enabled=true. What happens?
- [ ] The cache bean is created, because properties are read at start-up
- [x] The cache bean is absent, because conditions were evaluated during AOT processing
- [ ] The application fails to start with a condition error
- [ ] The bean is created lazily on first use
> AOT fixes the set of bean definitions at build time, including the outcome of conditions. Property values are still read at start-up, so beans that exist get the new values, but a bean excluded at build time cannot appear. No error is raised; the bean is simply not there.
```

```quiz
Q: Which situation most needs an explicit RuntimeHints registration in a Spring Boot native image?
- [ ] A @RestController method returning a record as JSON
- [ ] A @Service injected into a controller by constructor
- [x] Code that loads a class with Class.forName using a name read from configuration
- [ ] A @Transactional method on a Spring bean
> Spring AOT already handles controller payload types, constructor injection and the proxies it creates for @Transactional. A class name read from configuration cannot be seen by static analysis or by Spring, so the class and the members you use must be registered for reflection.
```

```quiz
Q: A team wants fast start-up but their service runs for days under heavy CPU load and relies on HotSpot's JIT for throughput. Which option best fits?
- [ ] GraalVM native image, because it is always faster
- [x] CRaC, because it restores a warmed-up HotSpot JVM with JIT-compiled code
- [ ] Running AOT-processed code on the JVM, because it removes the JIT
- [ ] DEFINED_PORT tests, because they warm the server
> CRaC restores a JVM snapshot, so start-up is fast and the HotSpot JIT and its compiled code are kept. Native images lack a JIT and may lose peak throughput. AOT on the JVM does not remove the JIT; it only skips start-up discovery. Test settings are unrelated.
```

## Quick revision {#quick-revision}

- Spring AOT (Framework 6 / Boot 3): `processAot` / `spring-boot:process-aot` runs
  `refreshForAotProcessing`, computes bean definitions without creating beans, generates Java code
  and runtime hints.
- Output: `__BeanDefinitions` classes, an `…__ApplicationContextInitializer`, CGLIB proxy classes,
  and GraalVM metadata under `META-INF/native-image/`.
- Run on the JVM with `-Dspring.aot.enabled=true`; used automatically in native images.
- Frozen at build time: classpath, bean definitions, `@Profile`, conditions. Still dynamic: property
  values.
- Native image: `native-image` points-to analysis from entry points, closed-world assumption, AOT
  machine code, image heap, Substrate VM; no JIT, no dynamic class loading, Serial GC by default.
- Build: `./gradlew nativeCompile`, `mvn -Pnative native:compile`, or buildpacks
  (`bootBuildImage`). Slow, memory-hungry, platform-specific.
- Reflection, resources, serialization and JDK proxies need metadata. Register with
  `RuntimeHintsRegistrar` + `@ImportRuntimeHints`, `@RegisterReflectionForBinding`, `@Reflective`.
  Test with `RuntimeHintsPredicates`. Discover with the tracing agent.
- Lifecycle: JVM tests + hint tests → AOT on JVM → `nativeTest` / `-PnativeTest`. Mockito is not
  supported in native tests (`@DisabledInAotMode`).
- Trade-off: native gives fast start-up, low memory, no warm-up; costs build time, peak throughput,
  GC choice, compatibility and flexibility. JVM alternatives: CDS (Boot 3.3), AOT cache (JDK 24,
  Boot 3.5).
- CRaC: checkpoint a warmed JVM, restore in tens of ms; Linux + CRaC JDK; Spring 6.1 / Boot 3.2 stop
  and restart `Lifecycle` beans; `-XX:CRaCCheckpointTo`, `jcmd … JDK.checkpoint`,
  `-XX:CRaCRestoreFrom`, `spring.context.checkpoint=onRefresh`. Beware secrets in snapshots.

## Key takeaways {#key-takeaways}

- Spring AOT moves context discovery from start-up to build time and writes it out as plain Java,
  which is what makes native images possible.
- AOT freezes the shape of the context — which beans exist — but not configuration values.
- Native images rely on a closed world: anything reached dynamically must be declared with runtime
  hints, and those hints deserve their own tests.
- Build and test in stages: JVM first, AOT on the JVM next, native tests as the final gate.
- Native images trade build time, peak throughput and flexibility for start-up speed and small
  memory; choose them for short-lived or scale-to-zero workloads.
- CRaC reaches similar start-up times while keeping the full HotSpot JVM, at the cost of Linux-only
  tooling and care with state captured in the snapshot.
