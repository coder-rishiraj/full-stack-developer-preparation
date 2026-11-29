---
summary: Before Spring creates a single bean, it builds a registry of recipes called bean definitions, lets special post-processors edit them, and then follows those recipes while other hooks step in around instantiation. You will learn that pipeline, the extension points at each stage, and how @Configuration classes are themselves processed by one of those hooks.
difficulty: advanced
minutes: 55
objectives:
  - Explain what a BeanDefinition holds and why Spring separates definitions from bean instances
  - Trace the phases of AbstractApplicationContext.refresh() and place each extension point in them
  - Implement a BeanFactoryPostProcessor or BeanDefinitionRegistryPostProcessor and explain why it must be registered with a static @Bean method
  - Compare the callbacks of InstantiationAwareBeanPostProcessor with ordinary BeanPostProcessor callbacks
  - Describe how ConfigurationClassPostProcessor turns @Configuration, @ComponentScan, @Import and @Bean into bean definitions and why full configuration classes are CGLIB-enhanced
---

## Introduction

From the outside, Spring looks simple: annotate classes, start the application, and objects appear wired together. Inside, the container works in two clearly separated stages. First it collects **descriptions** of every bean — what class, what scope, which constructor arguments, which init method — without creating any of them. Only then does it create the objects, following those descriptions.

That separation is what makes Spring extensible. Because the descriptions exist before the objects, code can inspect and change them: replace `${db.url}` placeholders with real values, register extra beans discovered by scanning, drop beans whose `@Conditional` does not hold, or change a bean's scope. And because creation follows a fixed sequence of steps, other code can step in at precise moments: before an object is constructed, after it is constructed but before its fields are injected, after it is initialized.

This lesson opens that machinery. You will rarely write these extension points in application code, but Spring Boot, Spring Data, Spring Cloud and most libraries are built on them, and when startup misbehaves — a placeholder is not resolved, a bean "is not eligible for getting processed by all BeanPostProcessors", a `@Bean` method is called twice — the explanation lives here.

## Before you start

- [[c5-beans]] and [[c5-applicationcontext]] — what beans are and the container that holds them; [[c5-beanfactory-vs-context]] for how `BeanFactory` and `ApplicationContext` relate.
- [[c5-bean-lifecycle]] — the per-bean steps (instantiate, populate, initialize, destroy) and ordinary `BeanPostProcessor`s ([[c5-bpp-in-lifecycle]]). This lesson builds directly on it.
- [[c5-configuration]] and [[c5-bean-methods]] — `@Configuration` classes and `@Bean` methods, which the last section explains from the inside.
- [[c5-proxies]] — CGLIB subclass proxies, used to enhance configuration classes.

## The intuition

Think of a factory that builds custom furniture. Orders arrive as **work orders** — paper sheets saying "one oak table, 180 cm, varnished". Before anything is cut, a planning office goes through the stack: it fills in missing measurements from a catalogue, merges duplicate orders, adds the orders that an existing order implies ("a table order includes four chairs"), and throws out orders that cannot be fulfilled. Only when the stack is final does the workshop start building, one work order at a time, and at each workstation inspectors can check the piece, adjust it, or wrap it in packaging.

In Spring:

- the work order is a **`BeanDefinition`**;
- the stack of work orders is the **`BeanDefinitionRegistry`**, held by a `DefaultListableBeanFactory`;
- the planning office is the set of **`BeanFactoryPostProcessor`s**, which edit definitions before any bean is created;
- the inspectors at each workstation are **`BeanPostProcessor`s**, including the more invasive **`InstantiationAwareBeanPostProcessor`s**, which act on bean instances.

The analogy is accurate on the main point — definitions are edited first, instances are processed later — but one detail differs: the planning office itself consists of beans. Spring has to create the post-processor objects before it can run them, which leads to the ordering rules discussed below.

## The refresh pipeline

Everything in this lesson happens inside `AbstractApplicationContext.refresh()`, which an `ApplicationContext` calls once on startup (Spring Boot calls it from `SpringApplication.run`). Its main steps, in order, are:

| Step | Method in `refresh()` | What happens |
|---|---|---|
| 1 | `obtainFreshBeanFactory()` | Create the `DefaultListableBeanFactory`; for XML contexts, load definitions now |
| 2 | `prepareBeanFactory()` | Register standard infrastructure (class loader, `Environment`, a few built-in post-processors) |
| 3 | `postProcessBeanFactory()` | Hook for context subclasses (web contexts register request/session scopes) |
| 4 | `invokeBeanFactoryPostProcessors()` | Run `BeanDefinitionRegistryPostProcessor`s, then `BeanFactoryPostProcessor`s; definitions are finalized |
| 5 | `registerBeanPostProcessors()` | Instantiate all `BeanPostProcessor`s and register them in order |
| 6 | `initMessageSource()`, `initApplicationEventMulticaster()` | Internationalization and events infrastructure |
| 7 | `onRefresh()` | Subclass hook (Spring Boot starts the embedded web server here) |
| 8 | `registerListeners()` | Register `ApplicationListener`s |
| 9 | `finishBeanFactoryInitialization()` | Instantiate all remaining non-lazy singletons, each through the full per-bean lifecycle |
| 10 | `finishRefresh()` | Start `SmartLifecycle` beans, publish `ContextRefreshedEvent` |

Steps 4 and 9 are the two stages from the introduction: definitions are final after step 4, and ordinary beans are created in step 9. Step 5 sits between them so that every `BeanPostProcessor` is in place before the first application bean is created.

```mermaid title="Definitions first, instances second"
flowchart TD
  A["Sources: @Configuration, @ComponentScan, XML, @Import"] --> B["BeanDefinitionRegistry"]
  B --> C["BeanDefinitionRegistryPostProcessors (add definitions)"]
  C --> D["BeanFactoryPostProcessors (edit definitions)"]
  D --> E["Register BeanPostProcessors"]
  E --> F["Instantiate singletons"]
  F --> G["InstantiationAware hooks, populate, init, BPP after-init"]
  G --> H["Ready beans"]
```

### A toy model

The following plain-Java program is a deliberately tiny container with the same two stages: a registry of definitions, a factory post-processor that edits a definition before anything exists, and a bean post-processor that sees each instance. It is not Spring code, but each step corresponds to a real one.

```java title="Main.java"
import java.util.*;
import java.util.function.Supplier;

public class Main {
    // Phase 1 data: a recipe, not an object.
    static final class Definition {
        final Supplier<Object> factory;
        String scope = "singleton";
        Definition(Supplier<Object> factory) { this.factory = factory; }
    }

    interface FactoryPostProcessor { void process(Map<String, Definition> registry); }
    interface BeanPostProcessor { Object after(String name, Object bean); }

    static final class Greeter {
        Greeter() { System.out.println("  new Greeter()"); }
        String greet(String who) { return "Hello, " + who; }
    }

    public static void main(String[] args) {
        Map<String, Definition> registry = new LinkedHashMap<>();
        registry.put("greeter", new Definition(Greeter::new));
        System.out.println("1. definitions registered: " + registry.keySet());

        List<FactoryPostProcessor> bfpps = List.of(reg -> {
            reg.get("greeter").scope = "prototype"; // edits the recipe; no Greeter exists yet
            System.out.println("2. BFPP changed greeter scope to prototype");
        });
        bfpps.forEach(p -> p.process(registry));

        List<BeanPostProcessor> bpps = List.of((name, bean) -> {
            System.out.println("  BPP saw " + name + " (" + bean.getClass().getSimpleName() + ")");
            return bean;
        });

        System.out.println("3. getBean twice:");
        Object a = getBean("greeter", registry, bpps);
        Object b = getBean("greeter", registry, bpps);
        System.out.println("same instance? " + (a == b));
    }

    static final Map<String, Object> singletons = new HashMap<>();

    static Object getBean(String name, Map<String, Definition> registry,
                          List<BeanPostProcessor> bpps) {
        Definition d = registry.get(name);
        if (d.scope.equals("singleton") && singletons.containsKey(name)) {
            return singletons.get(name);
        }
        Object bean = d.factory.get();
        for (BeanPostProcessor p : bpps) bean = p.after(name, bean);
        if (d.scope.equals("singleton")) singletons.put(name, bean);
        return bean;
    }
}
```

```output
1. definitions registered: [greeter]
2. BFPP changed greeter scope to prototype
3. getBean twice:
  new Greeter()
  BPP saw greeter (Greeter)
  new Greeter()
  BPP saw greeter (Greeter)
same instance? false
```

The factory post-processor changed the scope while the bean was still only a recipe, so every later `getBean` call followed the edited recipe and produced a new object. A bean post-processor could not have done that: by the time it sees an instance, the decision to create one has already been made. That is the essential difference between the two families of hooks.

## BeanDefinition {#c5-bean-definition}

A **`BeanDefinition`** is Spring's description of how to create one bean. It is metadata, not an object of your class: it says which class to instantiate (or which factory method to call), with which constructor arguments and property values, in which scope, whether lazily, with what init and destroy methods, and which other beans must exist first. The container keeps one definition per bean name and creates instances from them when needed.

### Why definitions exist

Separating "how to make it" from "the thing itself" serves three purposes:

1. **Configuration sources become interchangeable.** XML `<bean>` elements, `@Component` classes found by scanning, `@Bean` methods, Kotlin bean DSLs and programmatic registration all produce the same thing: definitions. Everything after that stage does not care where they came from.
2. **The whole graph is known before anything is built.** Spring can resolve types, detect which bean satisfies an injection point, order creation by dependencies, and report missing beans with full context.
3. **Definitions can be changed before use.** That is what [[c5-beanfactory-post-processor]] is for.

### What a definition holds

| Property | Meaning | Comes from, for example |
|---|---|---|
| `beanClassName` | class to instantiate | the `@Component` class, `class="..."` in XML |
| `factoryBeanName` + `factoryMethodName` | instead of a constructor, call this method on this bean | a `@Bean` method on a configuration class |
| `scope` | `singleton`, `prototype`, `request`, … | `@Scope` |
| `lazyInit` | create on first use instead of at startup | `@Lazy` |
| `dependsOn` | beans to create first | `@DependsOn` |
| `primary` | preferred candidate for its type | `@Primary` |
| `autowireCandidate` | may be injected by type | `@Bean(autowireCandidate = false)` |
| `constructorArgumentValues`, `propertyValues` | explicit arguments and properties | XML `<constructor-arg>`, `<property>` |
| `initMethodName`, `destroyMethodName` | lifecycle callbacks | `@Bean(initMethod = ...)` |
| `role` | application, support or infrastructure | `@Role` |
| `resolvableType`, attributes | generic type information and free-form metadata | set by post-processors |

The common implementations are `GenericBeanDefinition`, `RootBeanDefinition`, and the annotated variants `ScannedGenericBeanDefinition` (from component scanning) and `AnnotatedGenericBeanDefinition` (from registered classes). `@Bean` methods produce `ConfigurationClassBeanDefinition`s, an internal subclass of `RootBeanDefinition`.

### Registering definitions yourself

The container that stores definitions implements `BeanDefinitionRegistry`. You can register into it directly, which is what frameworks do:

```java title="Programmatic registration (fragment; needs spring-context)"
var ctx = new AnnotationConfigApplicationContext();

GenericBeanDefinition def = new GenericBeanDefinition();
def.setBeanClass(Greeter.class);
def.setScope(BeanDefinition.SCOPE_PROTOTYPE);
def.setLazyInit(true);
ctx.registerBeanDefinition("greeter", def);

// Or the functional style, with a Supplier instead of reflection:
ctx.registerBean("clock", java.time.Clock.class, java.time.Clock::systemUTC);

ctx.refresh(); // definitions are final from here; instances are created on demand
```

Spring is not on the classpath of the in-browser runner, so this is not run here. After `refresh()`, `ctx.getBean("greeter")` returns a new `Greeter` each time because the definition says prototype.

### Merged definitions

XML allows a definition to inherit from a parent definition (`parent="baseService"`), overriding some properties. Before creating a bean, Spring computes a **merged bean definition**, a `RootBeanDefinition` combining the child with its ancestors, and caches it. `MergedBeanDefinitionPostProcessor` is a kind of `BeanPostProcessor` that sees this merged definition just before properties are populated; `AutowiredAnnotationBeanPostProcessor` uses it to find and cache `@Autowired` fields and methods for the class.

### Inspecting definitions

`ConfigurableListableBeanFactory.getBeanDefinition(name)` returns the definition, and `getBeanDefinitionNames()` lists them all. Spring Boot's Actuator `/actuator/beans` endpoint shows the resulting beans with scope, type and dependencies, which is often the quickest way to see what the container actually decided.

```quiz
Q: Which statement about a BeanDefinition is correct?
- [ ] It is the bean instance plus some metadata stored next to it
- [x] It is a recipe describing how to create a bean, and it exists before any instance is created
- [ ] It is created only for beans declared in XML
> A BeanDefinition holds class, scope, constructor arguments, init methods and similar metadata. All configuration styles — scanning, @Bean, XML, programmatic — produce definitions, and the container creates instances from them later. That is why definitions can be modified before any bean exists.
```

## BeanFactoryPostProcessor {#c5-beanfactory-post-processor}

A **`BeanFactoryPostProcessor`** (BFPP) is a hook that runs once, after all bean definitions have been loaded and **before any ordinary bean is instantiated**. It receives the bean factory and can read and modify any definition: change a property value, a scope, a class, mark beans lazy or primary. It acts on recipes, not objects.

```java title="The interface"
@FunctionalInterface
public interface BeanFactoryPostProcessor {
    void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory)
            throws BeansException;
}
```

### BeanDefinitionRegistryPostProcessor

A sub-interface, **`BeanDefinitionRegistryPostProcessor`**, adds a method that runs even earlier and receives the registry itself, so it can **add or remove** definitions:

```java title="Registry post-processor"
public interface BeanDefinitionRegistryPostProcessor extends BeanFactoryPostProcessor {
    void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry)
            throws BeansException;
}
```

Spring's most important post-processor, `ConfigurationClassPostProcessor`, is of this kind: it adds the definitions found through `@ComponentScan`, `@Import` and `@Bean` ([[c5-configuration-class-postprocessor]]). Spring Data uses registrars on the same stage to add a definition for each repository interface.

### Execution order

`invokeBeanFactoryPostProcessors` runs them in a fixed order:

1. `BeanDefinitionRegistryPostProcessor`s that implement `PriorityOrdered`, sorted; then those implementing `Ordered`; then the rest — repeated until no new registry post-processors appear (one may register another).
2. `postProcessBeanFactory` of all those registry post-processors.
3. Plain `BeanFactoryPostProcessor`s: `PriorityOrdered`, then `Ordered`, then the rest.

### Real examples

- **`PropertySourcesPlaceholderConfigurer`** replaces `${...}` placeholders in definition property values and `@Value` annotations with values from the `Environment`. Spring Boot registers it automatically. It is a BFPP because placeholders must be resolved in the recipe before any bean is built with them.
- **`CustomScopeConfigurer`** registers custom scopes with the bean factory.
- **`EventListenerMethodProcessor`** is a BFPP (and `SmartInitializingSingleton`) that finds `@EventListener` methods.

### Writing one

The following example makes every bean whose class lives in an `adapters` package lazy, so slow external clients are only created on first use:

```java title="LazyAdaptersPostProcessor.java (fragment; needs spring-context)"
public class LazyAdaptersPostProcessor implements BeanFactoryPostProcessor {
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory factory) {
        for (String name : factory.getBeanDefinitionNames()) {
            BeanDefinition def = factory.getBeanDefinition(name);
            String cls = def.getBeanClassName(); // null for @Bean-method definitions
            if (cls != null && cls.contains(".adapters.")) {
                def.setLazyInit(true);
            }
        }
    }
}

@Configuration
class InfraConfig {
    @Bean
    static LazyAdaptersPostProcessor lazyAdapters() { // static: see below
        return new LazyAdaptersPostProcessor();
    }
}
```

Note that `getBeanClassName()` is `null` for beans defined by `@Bean` methods, because their type is determined by the factory method's return type; robust post-processors also check `getFactoryMethodName()` or use `factory.getType(name)`.

### Why the @Bean method must be static

BFPPs have to be instantiated very early, before the configuration class that declares them would normally be created. If the `@Bean` method is an instance method, Spring must first create the configuration class instance to call it. That instance is then created before `BeanPostProcessor`s are registered, so it misses processing such as `@Autowired` and `@Value` injection, and the configuration class is not proxied as expected. Spring logs a warning for this case, mentioning that a non-static `@Bean` method returns a `BeanFactoryPostProcessor`. A **static** `@Bean` method can be called without an instance of the class, which avoids the problem.

### Rules for BFPPs

- **Do not call `getBean` on application beans** inside a BFPP. That forces them to be created before the bean post-processors exist, so they miss autowiring and proxying, and Spring logs `Bean '...' is not eligible for getting processed by all BeanPostProcessors`.
- **Do not inject application beans into a BFPP** for the same reason.
- Keep them about definitions. If you need to modify bean instances, write a `BeanPostProcessor` instead.

```quiz
Q: Why is PropertySourcesPlaceholderConfigurer a BeanFactoryPostProcessor rather than a BeanPostProcessor?
- [ ] BeanPostProcessors cannot read the Environment
- [x] Placeholders must be replaced in the bean definitions before any bean is created from them
- [ ] BeanFactoryPostProcessors run after every bean is initialized, which is when values are known
> A BFPP runs after definitions are loaded but before instantiation, so it can rewrite `${...}` values in the recipes and annotations. A BeanPostProcessor sees beans only after they have been constructed — too late for values used as constructor arguments.
```

## InstantiationAwareBeanPostProcessor {#c5-instantiation-aware}

A **`InstantiationAwareBeanPostProcessor`** (IABPP) is a `BeanPostProcessor` with three extra callbacks that run *around the construction and property population* of each bean, earlier than the ordinary before- and after-initialization callbacks. It can replace a bean before it is constructed, stop Spring from injecting its properties, or supply and change the property values. Dependency injection of `@Autowired` and `@Resource` fields is itself implemented with this interface.

### Where its callbacks fit

For each bean, `AbstractAutowireCapableBeanFactory.createBean` performs these steps in order:

| Step | Callback | Can do |
|---|---|---|
| 1 | `postProcessBeforeInstantiation(Class<?> beanClass, String name)` | Return a non-null object to **replace** the bean; normal creation is skipped |
| 2 | (constructor or factory method runs) | |
| 3 | `MergedBeanDefinitionPostProcessor.postProcessMergedBeanDefinition` | Inspect the merged definition (find injection points) |
| 4 | `postProcessAfterInstantiation(Object bean, String name)` | Return `false` to **skip property population** for this bean |
| 5 | `postProcessProperties(PropertyValues pvs, Object bean, String name)` | Inject fields and methods; return modified property values |
| 6 | (property values applied) | |
| 7 | Aware callbacks, then `BeanPostProcessor.postProcessBeforeInitialization` | |
| 8 | init methods (`@PostConstruct` runs inside step 7, `afterPropertiesSet`, `initMethod`) | |
| 9 | `BeanPostProcessor.postProcessAfterInitialization` | Wrap in a proxy |

If step 1 returns an object, Spring jumps straight to step 9 for it (only `postProcessAfterInitialization` is applied) and skips everything in between. That short-circuit is rarely what an application wants; it exists for frameworks that supply objects in a completely different way, such as `AbstractAutoProxyCreator` returning a proxy over a custom `TargetSource`.

### The built-in users

- **`AutowiredAnnotationBeanPostProcessor`** finds `@Autowired`, `@Value` and `@Inject` injection points in step 3 and injects them in step 5. It also helps choose the constructor for constructor injection through the `SmartInstantiationAwareBeanPostProcessor` sub-interface.
- **`CommonAnnotationBeanPostProcessor`** does the same for `@Resource`, and handles `@PostConstruct` and `@PreDestroy`.
- **`AbstractAutoProxyCreator`** (the AOP auto-proxy creator) is a `SmartInstantiationAwareBeanPostProcessor`: it predicts proxy types, provides early proxy references for circular dependencies, and creates proxies after initialization ([[c5-proxies]]).

### SmartInstantiationAwareBeanPostProcessor

This sub-interface adds three more callbacks used mostly by the container itself:

- `predictBeanType` — tell the container what type a bean *will* have (for example, a proxy type) before it exists, so type-based lookups work early.
- `determineCandidateConstructors` — choose which constructors may be used for injection.
- `getEarlyBeanReference` — when a singleton is still being created and another bean needs it (a circular reference), return the object to hand out early. The auto-proxy creator returns the proxy here, so both beans end up with the same proxied reference ([[c5-circular-dependencies]]).

### An example: skipping injection

```java title="Skipping property population for a bean (fragment; needs spring-beans)"
public class SkipInjectionPostProcessor implements InstantiationAwareBeanPostProcessor {
    @Override
    public boolean postProcessAfterInstantiation(Object bean, String beanName) {
        // Returning false means: no @Autowired fields, no setter injection for this bean.
        return !(bean instanceof LegacyHandler);
    }
}
```

Returning `false` skips the remaining `postProcessProperties` calls for that bean as well, including the one in `AutowiredAnnotationBeanPostProcessor`, so its `@Autowired` fields stay `null`. Constructor injection is unaffected, because the constructor already ran in step 2.

### When to write one

Almost never in application code. A plain `BeanPostProcessor` after initialization covers wrapping and validation; `@PostConstruct` covers per-bean setup. Implement an IABPP only when building framework-level features — a custom injection annotation (for example, injecting a configuration value from an external store into fields marked `@RemoteConfig`) is the textbook case, implemented in `postProcessProperties` like `@Autowired` is.

```quiz
Q: An InstantiationAwareBeanPostProcessor returns a non-null object from postProcessBeforeInstantiation for bean "x". Which of these still happens for "x"?
- [ ] Its constructor runs, and then the returned object replaces it
- [ ] @Autowired fields on the returned object are injected
- [x] Only postProcessAfterInitialization of the registered BeanPostProcessors is applied to the returned object
> A non-null return short-circuits creation: no constructor call, no property population, no init callbacks. Spring applies only the after-initialization callbacks (so AOP can still wrap it) and registers the result as the bean.
```

## ConfigurationClassPostProcessor {#c5-configuration-class-postprocessor}

**`ConfigurationClassPostProcessor`** is the component that makes annotation-based configuration work. It is a `BeanDefinitionRegistryPostProcessor` that finds `@Configuration` classes (and other configuration candidates) among the registered definitions, parses their annotations — `@ComponentScan`, `@Import`, `@ImportResource`, `@PropertySource`, `@Bean` — and registers the bean definitions they describe. Afterwards, it enhances full `@Configuration` classes with CGLIB so that calls between `@Bean` methods return container-managed singletons.

Without it, `@Configuration` and `@Bean` would just be annotations nobody reads.

### How it gets registered

`AnnotationConfigApplicationContext` (and Spring Boot's contexts) call `AnnotationConfigUtils.registerAnnotationConfigProcessors`, which registers definitions for `ConfigurationClassPostProcessor`, `AutowiredAnnotationBeanPostProcessor`, `CommonAnnotationBeanPostProcessor` and the event-listener processors. XML configurations get the same set from `<context:annotation-config/>` or `<context:component-scan/>`. It implements `PriorityOrdered`, so it runs before other registry post-processors.

### What it does in `postProcessBeanDefinitionRegistry`

Starting from the definitions already registered (in Spring Boot, the main application class), it repeatedly:

1. **Identifies configuration candidates.** A class with `@Configuration` is a *full* configuration class. A class with `@Component`, `@ComponentScan`, `@Import`, `@ImportResource` or with `@Bean` methods is a *lite* configuration class ([[c5-full-vs-lite-config]]).
2. **Evaluates `@Conditional`.** Classes and methods whose conditions fail are skipped. Spring Boot's `@ConditionalOnClass`, `@ConditionalOnMissingBean` and the rest are evaluated here.
3. **Processes `@PropertySource`**, adding property files to the `Environment`.
4. **Runs `@ComponentScan`**, registering definitions for discovered components immediately and parsing any of them that are themselves configuration classes.
5. **Processes `@Import`**, which accepts three kinds of class:
   - another configuration class — parsed recursively;
   - an **`ImportSelector`** — returns class names to import; a **`DeferredImportSelector`** runs after all other configuration is parsed, which is how Spring Boot's `AutoConfigurationImportSelector` (behind `@EnableAutoConfiguration`) makes auto-configuration back off when you defined your own beans;
   - an **`ImportBeanDefinitionRegistrar`** — registers definitions programmatically (Spring Data's `@EnableJpaRepositories` works this way).
6. **Processes `@ImportResource`** to load XML definitions.
7. **Collects `@Bean` methods**, including from interfaces' default methods and superclasses, and registers one definition per method with `factoryBeanName` set to the configuration bean and `factoryMethodName` set to the method.

New configuration classes found along the way are parsed in later rounds until no new ones appear.

```mermaid title="Parsing configuration classes"
flowchart TD
  S["Registered definitions (e.g. @SpringBootApplication class)"] --> P["Parse configuration class"]
  P --> C{"@Conditional passes?"}
  C -->|no| X["Skip"]
  C -->|yes| CS["@ComponentScan: register components"]
  CS --> I["@Import: classes, ImportSelector, Registrar"]
  I --> B["@Bean methods: factory-method definitions"]
  B --> N{"New config classes found?"}
  N -->|yes| P
  N -->|no| D["DeferredImportSelectors (auto-configuration)"]
```

### What it does in `postProcessBeanFactory`: enhancement

The second job concerns full `@Configuration` classes, where `proxyBeanMethods` is `true` (the default). Consider:

```java title="Inter-bean method calls (fragment; needs spring-context)"
@Configuration
public class DataConfig {
    @Bean
    public DataSource dataSource() { return new HikariDataSource(); }

    @Bean
    public JdbcTemplate jdbcTemplate() {
        return new JdbcTemplate(dataSource()); // plain Java call
    }

    @Bean
    public TransactionManager txManager() {
        return new DataSourceTransactionManager(dataSource()); // another call
    }
}
```

Read as plain Java, `dataSource()` is called three times — once by the container and twice by the other methods — creating three connection pools. To keep the singleton semantics, `ConfigurationClassPostProcessor` replaces the class in the configuration bean's definition with a **CGLIB subclass** generated by `ConfigurationClassEnhancer`. The subclass overrides each `@Bean` method: when called, it first asks the bean factory for the bean of that name and returns the existing singleton if there is one, calling the real method only to create it. All three users then share one `DataSource`.

Consequences:

- `@Bean` methods in full configuration classes must not be `private` or `final`, and the class must not be `final`, because the subclass must override them. Spring reports these as configuration errors at startup.
- With `@Configuration(proxyBeanMethods = false)` (common in Spring Boot's own auto-configurations, because it avoids generating a subclass and starts faster), there is no enhancement, and `dataSource()` would create a new object on every call. In such classes, express dependencies as `@Bean` method parameters instead: `jdbcTemplate(DataSource dataSource)`.
- Lite configuration classes (`@Component` with `@Bean` methods) are never enhanced, for the same effect.
- Static `@Bean` methods are not intercepted by the enhancement, since static methods cannot be overridden — another reason BFPP `@Bean` methods are static.

### Debugging configuration processing

Two Spring Boot tools show this processor's decisions: starting with `--debug` prints the **conditions evaluation report** (which auto-configurations matched and why), and `/actuator/conditions` shows the same at runtime. A bean that "should exist" but does not is usually a condition that failed, a scan that did not cover its package ([[c5-base-packages]]), or an `@Import` that was never reached.

```quiz
Q: In a `@Configuration(proxyBeanMethods = false)` class, `jdbcTemplate()` calls `dataSource()` directly, and `dataSource()` is also a `@Bean`. How many DataSource objects exist?
- [ ] One, because @Bean methods always return the singleton
- [x] Two: the container's bean, plus a separate one created by the direct call
- [ ] Startup fails because inter-bean calls are not allowed in this mode
> With `proxyBeanMethods = false`, ConfigurationClassPostProcessor does not create a CGLIB subclass, so `dataSource()` is an ordinary Java method call that constructs a new object. The container separately creates its own singleton. Declaring `DataSource` as a parameter of `jdbcTemplate` lets the container inject the singleton instead.
```

## How it works internally

The central class is **`DefaultListableBeanFactory`**. It implements `BeanDefinitionRegistry` (a map from names to definitions), `ConfigurableListableBeanFactory` (lookups by type and name across all definitions) and, through `AbstractAutowireCapableBeanFactory`, the creation logic.

When `getBean(name)` is called:

1. `doGetBean` converts aliases and `&` prefixes (for `FactoryBean`s, [[c5-factorybean]]) and checks the singleton cache. The cache has three levels: fully created singletons, early references (for circular dependencies), and factories that can produce an early reference by calling `getEarlyBeanReference`.
2. If not cached, it gets the merged definition, creates `dependsOn` beans first, and delegates to the scope: the singleton registry, a new instance for prototype, or a `Scope` object for request and session.
3. `createBean` runs the IABPP `postProcessBeforeInstantiation` short-circuit, then `doCreateBean`: choose a constructor (with `determineCandidateConstructors`), instantiate, apply `MergedBeanDefinitionPostProcessor`s, register an early reference if circular references are allowed, `populateBean` (IABPP after-instantiation and `postProcessProperties`), and `initializeBean` (aware callbacks, before-init BPPs, init methods, after-init BPPs).
4. A disposable-bean adapter is registered so destroy callbacks run on close ([[c5-bean-lifecycle]]).

`finishBeanFactoryInitialization` simply calls `preInstantiateSingletons`, which loops over definition names and calls `getBean` for each non-lazy singleton, then calls `afterSingletonsInstantiated` on `SmartInitializingSingleton` beans.

## In real systems

Spring Boot's auto-configuration is these mechanisms combined: `@SpringBootApplication` contains `@EnableAutoConfiguration`, whose `DeferredImportSelector` loads candidate classes listed in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`, and `ConfigurationClassPostProcessor` evaluates their conditions after your own configuration, so `@ConditionalOnMissingBean` sees your beans. Spring Data registers repository definitions with an `ImportBeanDefinitionRegistrar`. Spring Cloud's `@RefreshScope` is a custom scope registered by a BFPP. Spring Boot 3's ahead-of-time processing for native images ([[c6-aot-native]]) runs the definition phase at build time and generates Java code that registers the final definitions, which is only possible because definitions are separate from instances.

Application developers touch this layer mostly when writing a library or starter, when a placeholder or condition does not behave as expected, or when a startup log warns that a bean is "not eligible for getting processed by all BeanPostProcessors" — almost always caused by a post-processor depending on an application bean.

## Trade-offs and alternatives

The two-stage design gives Spring its flexibility: configuration can come from anywhere, be inspected as a whole, and be adjusted before anything is built. The cost is indirection and startup work. Classpath scanning, condition evaluation and CGLIB enhancement all take time, which is why Spring offers `proxyBeanMethods = false`, the `spring-context-indexer` ([[c5-spring-indexed]]), and AOT processing.

Frameworks such as Micronaut and Quarkus move most of this work to compile time (annotation processing generates the wiring code), trading some runtime flexibility for faster startup. Within Spring, the functional registration API (`registerBean` with suppliers) avoids reflection and scanning for small applications.

## Common mistakes

- **Non-static `@Bean` method returning a BFPP.** The configuration class is created too early and misses injection; make the method static.
- **Calling `getBean` or injecting application beans in a BFPP or BPP.** Those beans are created before the post-processors and miss autowiring or proxying.
- **Modifying instances in a BFPP**, or definitions in a BPP. BFPPs see recipes; BPPs see objects.
- **Assuming `getBeanClassName()` is always set.** It is `null` for `@Bean`-method definitions.
- **Inter-bean calls in `proxyBeanMethods = false` or lite configuration.** Each call creates a new object; use method parameters.
- **Final configuration classes or private/final `@Bean` methods** in full configuration classes. Startup fails because the enhancer cannot override them.

## Interview perspective

**"What happens when a Spring application context starts?"** Walk through `refresh()`: load definitions, run registry and factory post-processors, register bean post-processors, instantiate singletons through the lifecycle, finish with lifecycle start and the refreshed event. Mentioning that definitions are finalized before any ordinary bean exists is the key insight.

**"BeanFactoryPostProcessor versus BeanPostProcessor?"** The first edits definitions before instantiation and runs once; the second processes every bean instance around initialization. Give `PropertySourcesPlaceholderConfigurer` and `AutowiredAnnotationBeanPostProcessor` as examples.

**"How does `@Configuration` guarantee singletons when one `@Bean` method calls another?"** `ConfigurationClassPostProcessor` enhances the class with CGLIB; the overriding method returns the existing bean from the factory. Follow up with `proxyBeanMethods = false` and why Boot uses it.

**Follow-ups:** how auto-configuration backs off (`DeferredImportSelector` plus `@ConditionalOnMissingBean`), why BFPP `@Bean` methods are static, and where `@Autowired` is actually processed (`postProcessProperties` in an IABPP).

## Practice

1. Extend the toy container so a factory post-processor can register a brand-new definition, and make sure it runs before any `getBean` call. Which Spring interface does that correspond to?
2. Write a `BeanFactoryPostProcessor` that prints every bean definition's name, scope and class (or factory method). Register it correctly and explain why the method is static.
3. Implement an `InstantiationAwareBeanPostProcessor` that injects a value into fields annotated with a custom `@Env("NAME")` annotation from environment variables. Which callback did you use, and why not `postProcessBeforeInitialization`?
4. Change a configuration class from `proxyBeanMethods = true` to `false` and find every inter-bean method call that would now create duplicate objects. Rewrite them with method parameters.

## Quick revision {#quick-revision}

- Two stages: definitions are collected and finalized, then instances are created from them.
- `refresh()`: obtain factory → prepare → `invokeBeanFactoryPostProcessors` → `registerBeanPostProcessors` → message source, events → `onRefresh` (Boot web server) → listeners → `finishBeanFactoryInitialization` (non-lazy singletons) → `finishRefresh`.
- `BeanDefinition`: class or factory bean + method, scope, lazy, dependsOn, primary, constructor args, properties, init/destroy names, role. Merged definitions combine parent and child.
- `BeanDefinitionRegistryPostProcessor` adds/removes definitions (first); `BeanFactoryPostProcessor` edits them; order PriorityOrdered → Ordered → rest; register via static `@Bean`; never `getBean` app beans inside.
- IABPP: `postProcessBeforeInstantiation` (short-circuit, only after-init BPPs then apply), `postProcessAfterInstantiation` (false skips population), `postProcessProperties` (`@Autowired`/`@Resource` injection). Smart variant: `predictBeanType`, `determineCandidateConstructors`, `getEarlyBeanReference`.
- `ConfigurationClassPostProcessor`: registry post-processor, `PriorityOrdered`; handles `@Conditional`, `@PropertySource`, `@ComponentScan`, `@Import` (config, `ImportSelector`, `DeferredImportSelector`, `ImportBeanDefinitionRegistrar`), `@ImportResource`, `@Bean`; then CGLIB-enhances full `@Configuration` classes.
- `proxyBeanMethods = false` or lite mode: inter-bean calls create new objects; use parameters.

## Key takeaways {#key-takeaways}

- Spring builds a complete registry of bean definitions before it creates any ordinary bean, and that separation is the foundation of its extensibility.
- Bean factory post-processors change recipes; bean post-processors change objects. Using the wrong one, or creating application beans too early, causes subtle startup bugs.
- Instantiation-aware post-processors step in around construction and injection; `@Autowired` itself is implemented this way.
- `ConfigurationClassPostProcessor` turns configuration annotations into definitions and enhances `@Configuration` classes so `@Bean` methods behave as singletons.
- Spring Boot auto-configuration, Spring Data repositories and AOT compilation are all built from these same extension points.
