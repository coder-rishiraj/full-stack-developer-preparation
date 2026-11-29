---
summary: The Java Platform Module System (JPMS) groups packages into modules that declare what they need and what they expose, so the compiler and JVM can enforce boundaries that the classpath never could. You will learn module-info.java, exports, requires and opens, how strong encapsulation affects reflection, and how modules relate to jlink and the classpath most projects still use.
difficulty: advanced
minutes: 45
objectives:
  - Explain the classpath problems that the module system was designed to solve
  - Write module-info.java files using requires, exports, opens and uses/provides
  - Compile and run a multi-module program from the command line and read its errors
  - Explain strong encapsulation and diagnose InaccessibleObjectException with --add-opens
  - Compare named, automatic and unnamed modules and decide how far to modularise an application
---

## Introduction

Until Java 9, every Java program ran on the **classpath**: a flat list of directories and JAR files. The JVM searched it in order whenever it needed a class. That model is simple, and it has three long-standing problems.

First, **no real encapsulation across JARs**. If a library has a public class in a package called `internal`, any code can use it. Library authors could only plead in documentation, and when they changed those internals, users broke. The JDK itself suffered from this: thousands of applications depended on `sun.misc.Unsafe` and other internals.

Second, **no reliable configuration**. Nothing records that your application needs a particular library. A missing JAR shows up as a `NoClassDefFoundError` at runtime, possibly hours after startup when that code path first runs.

Third, **no way to ship less**. The JDK was a single monolith; even a "hello world" needed the whole runtime, including Swing and CORBA.

The **Java Platform Module System** (JPMS, Project Jigsaw, Java 9, JEP 261) addresses all three. A **module** is a named group of packages with a descriptor, `module-info.java`, that states which other modules it **requires** and which of its packages it **exports**. The compiler and JVM enforce both. The JDK itself was split into about 70 modules (`java.base`, `java.sql`, `java.net.http`, ...), which is what makes custom runtime images with `jlink` possible (see [[c2-runtime-image]]).

## Before you start

- **Packages and access modifiers** — `public`, package-private, and how packages organise classes. See [[c1-packages]] and [[c1-access-modifiers]].
- **Compiling and running from the command line** — `javac`, `java`, classpath. See [[c2-javac-java-tools]].
- **Class loading basics** help with the internals section. See [[c2-class-loading]].

## The intuition

On the classpath, every public class is like a shop with its door open to the whole street. Modules add a building around each group of shops. The building has a front entrance listing which shops the public may enter (`exports`) and a list of other buildings it depends on (`requires`). A `public` class in a non-exported package is still public *inside its building*, but nobody outside can reach it. Accessibility now has two layers: is the class public, and is its package exported to you?

## module-info.java

A module descriptor lives at the root of the module's source tree. Here is a small two-module application: a pricing library with a public API package and an internal package, and an app that uses it.

```text
src/
  com.shop.pricing/
    module-info.java
    com/shop/pricing/api/PriceCalculator.java
    com/shop/pricing/internal/TaxTable.java
  com.shop.app/
    module-info.java
    com/shop/app/Main.java
```

```java title="com.shop.pricing/module-info.java"
module com.shop.pricing {
    exports com.shop.pricing.api;
}
```

```java title="com.shop.app/module-info.java"
module com.shop.app {
    requires com.shop.pricing;
}
```

```java title="TaxTable.java"
package com.shop.pricing.internal;

public class TaxTable {
    public static long ratePercent(String country) {
        return switch (country) {
            case "DE" -> 19;
            case "IN" -> 18;
            default -> 0;
        };
    }
}
```

```java title="PriceCalculator.java"
package com.shop.pricing.api;

import com.shop.pricing.internal.TaxTable;

public class PriceCalculator {
    public long totalCents(long netCents, String country) {
        return netCents + netCents * TaxTable.ratePercent(country) / 100;
    }
}
```

```java title="Main.java"
package com.shop.app;

import com.shop.pricing.api.PriceCalculator;

public class Main {
    public static void main(String[] args) {
        PriceCalculator calc = new PriceCalculator();
        System.out.println("DE: " + calc.totalCents(10_000, "DE"));
        System.out.println("IN: " + calc.totalCents(10_000, "IN"));
        System.out.println("module: " + Main.class.getModule().getName());
    }
}
```

Module names follow reverse-domain style like packages, and by convention a module is named after its main package. Compile both modules and run on the **module path** instead of the classpath:

```bash
javac -d out --module-source-path src -m com.shop.app,com.shop.pricing
java --module-path out -m com.shop.app/com.shop.app.Main
```

```output
DE: 11900
IN: 11800
module: com.shop.app
```

`--module-source-path src` tells javac that each subdirectory of `src` is a module. `-m com.shop.app/com.shop.app.Main` names the module and its main class. (These programs were compiled and run with a local JDK using `--release 21`; module commands are not runnable in the in-page Java runner.)

Now try to use the internal class from the app by adding `import com.shop.pricing.internal.TaxTable;` to `Main`:

```output
src/com.shop.app/com/shop/app/Main.java:4: error: package com.shop.pricing.internal is not visible
import com.shop.pricing.internal.TaxTable;
                       ^
  (package com.shop.pricing.internal is declared in module com.shop.pricing, which does not export it)
1 error
```

`TaxTable` is `public`, but its package is not exported, so it is invisible outside its module. On the classpath this import would have compiled. That is **strong encapsulation**, and the JVM enforces it at runtime too.

## Directives

| Directive | Meaning |
|---|---|
| `requires M;` | This module reads module `M`: its exported packages are accessible here |
| `requires transitive M;` | Also make `M` readable to anyone who requires this module (use when `M`'s types appear in your API) |
| `requires static M;` | Needed at compile time, optional at runtime (annotations, optional integrations) |
| `exports p;` | Public types in package `p` are accessible to all modules that read this one |
| `exports p to M1, M2;` | Qualified export: only to the named modules |
| `opens p;` | Allow deep reflection (private members) on `p` at runtime, without compile-time access |
| `open module M { }` | Opens every package in the module |
| `uses S;` / `provides S with Impl;` | Service loading through `ServiceLoader` |

Every module implicitly requires `java.base` (which holds `java.lang`, `java.util` and the other basics). `java --describe-module` prints what a module declares:

```output
com.shop.pricing file:///app/out/com.shop.pricing/
exports com.shop.pricing.api
requires java.base mandated
contains com.shop.pricing.internal
```

**`requires transitive`** matters for API design. If `com.shop.pricing` had a method returning a type from `com.shop.money`, every user of pricing would also need to read `com.shop.money`. Declaring `requires transitive com.shop.money` in pricing grants that automatically.

**Services** decouple an API from its implementations. A module declares `provides com.shop.pricing.api.TaxSource with com.shop.de.GermanTaxSource;`; a consumer declares `uses com.shop.pricing.api.TaxSource;` and calls `ServiceLoader.load(TaxSource.class)`. The consumer never names, or even reads, the implementing module.

## Strong encapsulation and reflection

Frameworks such as Spring, Hibernate and Jackson use **reflection** to read private fields and call private constructors. `exports` does not allow that: it grants access to public members of public types at compile time and run time, but not to private members through `setAccessible(true)`. That is what `opens` is for.

The JDK's own modules are strongly encapsulated, and since Java 17 (JEP 403) this cannot be switched off globally. Code on the classpath trying to reach into JDK internals fails:

```java title="Refl.java"
import java.lang.reflect.Field;

public class Refl {
    public static void main(String[] args) throws Exception {
        Field f = String.class.getDeclaredField("value");
        try {
            f.setAccessible(true);
            System.out.println("opened");
        } catch (RuntimeException e) {
            System.out.println(e.getClass().getSimpleName());
        }
    }
}
```

```output
InaccessibleObjectException
```

Running the same class with `java --add-opens java.base/java.lang=ALL-UNNAMED Refl` prints `opened`. `--add-opens` (and the related `--add-exports` and `--add-reads`) are command-line escape hatches for code that has not yet been fixed. Seeing them in a production start script is a sign of technical debt worth tracking.

In your own modular application, the fix is in `module-info.java`: `opens com.shop.app.entities to org.hibernate.orm.core;` lets Hibernate reflect on your entities without exposing them to the rest of the world.

## Named, automatic and unnamed modules

The module system had to work with the millions of existing JARs, so there are three kinds of module:

- **Named (explicit) modules** have a `module-info.class`. They declare everything and get full checking.
- **Automatic modules** are ordinary JARs placed on the **module path**. The JVM gives them a name (from `Automatic-Module-Name` in the manifest, or derived from the file name), makes them export and open every package, and lets them read every other module. They are a bridge for libraries that have not modularised yet.
- **The unnamed module** contains everything on the **classpath**. It reads every module and, for compatibility, exports all its packages, but named modules cannot `requires` it.

You can mix the two paths in one launch. Most Spring Boot applications today run entirely on the classpath, inside the unnamed module, and still benefit from the module system indirectly: the JDK below them is modular and strongly encapsulated.

## How it works internally

At startup, the JVM performs **resolution**: starting from the root module (the one given with `-m`, or the default set of system modules for classpath launches), it follows `requires` edges to build a **module graph**. Resolution fails immediately, before `main` runs, if a required module is missing, if two modules export the same package to one reader (a **split package**), or if there is a cycle in `requires`. This turns the classpath's late `NoClassDefFoundError` into an early, clear startup error — the "reliable configuration" goal.

Each package belongs to exactly one module in a layer, so the class loader knows which module to ask for a class instead of scanning the whole path. Access checks combine the old rules (is the member `public`?) with **readability** (does module A read B?) and **accessibility** (does B export the package to A?). Reflection applies the same checks, plus the `opens` rule for private members.

Module descriptors are compiled to `module-info.class`. The JDK's modules are stored in a single optimised file, `lib/modules`, in the jimage format, which `jlink` copies selectively into custom runtimes (see [[c2-runtime-image]]).

## In real systems

- **Custom runtimes with jlink**: a fully modular application can be linked with only the modules it uses into a small self-contained runtime. In a local test, the two modules above plus `java.base` produced a 43 MB image, compared with roughly 380 MB for the full JDK installation used (sizes vary by JDK version and platform).
- **Libraries**: many popular libraries now ship a `module-info.class`, or at least an `Automatic-Module-Name`, so they work on the module path.
- **Large codebases**: some teams use modules to enforce architecture (the `web` module cannot touch `persistence.internal`). Others get similar checks with build tools or ArchUnit while staying on the classpath.
- **Migration pain**: the main practical impact on most teams came from JDK internals being encapsulated, which broke old versions of libraries using `sun.misc` or deep reflection when upgrading past Java 16–17.

## Trade-offs and alternatives

Modules give enforced boundaries, early failure for missing dependencies, and the ability to produce small runtimes. Their costs are real: every dependency must be module-friendly, reflection-heavy frameworks need `opens` directives, split packages that worked on the classpath must be untangled, and build tool support, while solid, adds configuration. For a typical Spring Boot service deployed in a container, many teams decide the classpath is good enough and get size savings from `jlink` with `jdeps` analysis instead.

Modules are not a versioning system. A module declaration cannot say "requires version 2.x", and two versions of the same module cannot coexist in the default layer. Version selection stays the job of Maven or Gradle. Nor are they an alternative to OSGi-style hot swapping.

## Common mistakes

**Assuming `public` means accessible everywhere.** In a module, a public type in a non-exported package is hidden from other modules.

**Confusing `exports` with `opens`.** Frameworks that reflect on private fields need `opens`; `exports` alone causes `InaccessibleObjectException` at runtime.

**Split packages.** Two JARs containing the same package work on the classpath but fail as modules. Rename or merge the package.

**Exposing types without `requires transitive`.** Consumers get compile errors about types they cannot see.

**Reaching for `--add-opens` permanently.** It is a migration aid. Upgrade the library or declare `opens` properly.

**Believing modules handle versions.** They do not; the build tool still does.

## Interview perspective

**"What problems does the module system solve?"** Strong encapsulation across JARs, reliable configuration with early detection of missing dependencies, and a modular JDK that enables small runtime images.

**"Difference between `exports` and `opens`?"** `exports` grants compile-time and runtime access to public members; `opens` grants runtime deep reflection, including private members, without compile-time access.

**"What are automatic and unnamed modules?"** Automatic: a plain JAR on the module path, given a name and full exports. Unnamed: everything on the classpath.

**"Why did upgrading to Java 17 break some apps?"** JEP 403 strongly encapsulated JDK internals with no global switch, so libraries using deep reflection into `java.*` packages failed until updated or given `--add-opens`.

## Practice

1. Reproduce the two-module example and then add a third module `com.shop.money` whose `Money` type appears in `PriceCalculator`'s API. Make it compile using `requires transitive`.
2. Define a `TaxSource` service in pricing and provide an implementation from a separate module. Load it with `ServiceLoader` from the app.
3. Run `jdeps --print-module-deps` on a JAR you have built and interpret the result.

```quiz
Q: Module `lib` declares `exports com.lib.api;`. Module `app` requires `lib` and calls `setAccessible(true)` on a private field of a class in `com.lib.api`. What happens?
- [ ] It works, because the package is exported
- [x] `InaccessibleObjectException`, because exported is not the same as opened
- [ ] A compile error, because private fields cannot be named in reflection
- [ ] It works only if `app` declares `opens com.lib.api`
> `exports` covers public members only. Deep reflection on private members needs the owning module, `lib`, to `opens` the package (to everyone or to `app`). Only the owner can open its packages, so a directive in `app` cannot grant it.
```

```quiz
Q: A JAR without module-info is placed on the module path. What does it become?
- [ ] Part of the unnamed module
- [x] An automatic module that exports all its packages and reads all modules
- [ ] An error; only modular JARs are allowed there
- [ ] A named module that exports nothing
> Plain JARs on the module path become automatic modules, named from `Automatic-Module-Name` or the file name. Plain JARs on the classpath go into the unnamed module.
```

## Quick revision {#quick-revision}

- JPMS: Java 9 (JEP 261). Module = named set of packages + `module-info.java`.
- Solves: encapsulation across JARs, reliable configuration (startup resolution), modular JDK for `jlink`.
- `requires`, `requires transitive`, `requires static`, `exports [to]`, `opens [to]`, `open module`, `uses`/`provides`.
- Public type in non-exported package is invisible to other modules.
- `exports` = public access; `opens` = deep reflection at runtime.
- JDK internals strongly encapsulated; no global switch since Java 17 (JEP 403). Escape hatch: `--add-opens`.
- Named / automatic (plain JAR on module path) / unnamed (classpath).
- Resolution fails early on missing modules, split packages, cycles.
- Modules do not handle versions.

## Key takeaways {#key-takeaways}

- The module system adds a second layer of access control: a package must be exported before its public types are usable elsewhere.
- Missing dependencies and split packages fail at startup instead of mid-run.
- `opens` exists for frameworks that reflect on private members; `exports` is not enough for them.
- Most applications still run on the classpath, but the modular, strongly encapsulated JDK affects them all.
- A fully modular application can be linked into a small custom runtime with `jlink`.
