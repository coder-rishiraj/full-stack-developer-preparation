---
summary: The JVM runs bytecode, the runtime adds the class libraries a program needs, and the JDK adds the tools that build it. You will learn what each layer contains, what really happens between `javac` and a running program, how modern runtime images replaced the old standalone JRE, and what "write once, run anywhere" does and does not promise.
difficulty: beginner
minutes: 45
objectives:
  - Explain the difference between the JVM, the Java runtime and the JDK, and which one each environment needs
  - Trace the path from a .java file through javac, class loading, verification, interpretation and JIT compilation
  - Use javac, java, jar and jlink to compile, package, run and build a runtime image
  - Compare a jlink runtime image with the legacy JRE and choose one for a container deployment
  - Explain why bytecode is portable while JVM builds are platform-specific, and diagnose UnsupportedClassVersionError
---

## Introduction

When you install "Java", you install several layers at once, and people use their names loosely: "install the JRE", "the JVM crashed", "which JDK are you on?" The confusion causes real problems — a build server without a compiler, a container image ten times bigger than it needs to be, or a program that fails with `UnsupportedClassVersionError` in production while working on a laptop.

There are three layers:

- The **Java Virtual Machine (JVM)** is the program that executes Java **bytecode** — the compact, platform-neutral instruction format that Java source is compiled into. It manages memory, threads and garbage collection, and turns bytecode into native machine instructions for the CPU it runs on.
- The **Java runtime** is the JVM plus the standard class libraries (`java.lang`, `java.util`, `java.net`, ...) that every program uses. Historically it was shipped as the **Java Runtime Environment (JRE)**.
- The **Java Development Kit (JDK)** is the runtime plus development tools: the compiler `javac`, the archiver `jar`, the linker `jlink`, documentation and diagnostics tools such as `javadoc`, `javap`, `jcmd`, `jstack` and `jfr`.

So a JDK contains a runtime, and a runtime contains a JVM. Developers and build servers need the JDK. A production server only needs a runtime — and since Java 9, that runtime is usually a **runtime image** built to contain exactly the modules the application uses.

## Before you start

- **A first Java program** — classes, `main`, `System.out.println`. See [[c1-main-method]] and [[c1-syntax]].
- **Packages** — how `package com.example;` maps to directories. See [[c1-packages]].

Everything else is introduced here. Deeper JVM topics are linked as they come up.

## The intuition

Think of a recipe written in a universal notation, a kitchen, and a cookery school. The **bytecode** is the recipe: written once, readable in any kitchen. The **JVM** is the cook, trained for one particular kitchen — gas or induction, metric or imperial — who reads the universal recipe and turns it into actions that work with that equipment. The **runtime** is the cook plus a stocked pantry of standard ingredients (the class libraries). The **JDK** is the cookery school: everything in the kitchen, plus the tools for writing and checking new recipes.

The analogy breaks in one place: a real cook reads a recipe step by step forever, while the JVM notices which steps it repeats most and rewrites them into fast native code (JIT compilation, below).

## From source file to running program

```mermaid title="Build time and run time"
flowchart LR
  A["Hello.java"] --> B["javac (JDK)"]
  B --> C["Hello.class (bytecode)"]
  C --> D["jar (optional)"]
  D --> E["app.jar"]
  C --> F["java launcher"]
  E --> F
  F --> G["Class loader"]
  G --> H["Bytecode verifier"]
  H --> I["Interpreter"]
  I --> J["JIT compiler (hot code)"]
  J --> K["Native code on the CPU"]
```

**Build time.** `javac` reads `.java` source and writes one `.class` file per class. A class file holds bytecode for each method, a **constant pool** (the names, strings and numbers the code refers to), and metadata such as the class file version. It contains no machine code for any CPU. See [[c2-bytecode]] and [[c2-class-file-format]].

**Run time.** The `java` launcher starts the JVM, which then:

1. **Loads** the main class. Class loaders find classes on the module path or classpath and read their bytes. They work in a hierarchy — bootstrap (core JDK classes), platform, then application — and a loader asks its parent first, so your code cannot replace `java.lang.String`. Classes load lazily, the first time they are used. See [[c2-class-loading]] and [[c2-parent-delegation]].
2. **Verifies** the bytecode: types are used consistently, the operand stack never overflows or underflows, jumps land on real instructions. A class file might come from anywhere, so the JVM refuses to trust it until it passes. See [[c2-bytecode-verifier]].
3. **Links and initialises** the class: prepares static fields, resolves symbolic references, runs static initialisers. See [[c2-loading-linking-init]].
4. **Executes** `main`. HotSpot, the JVM in OpenJDK builds, starts by **interpreting** bytecode one instruction at a time, which starts quickly. It counts how often methods and loops run; **hot** code is compiled to native code by the **Just-In-Time (JIT)** compilers: C1 compiles quickly with modest optimisation, and C2 later recompiles the hottest code with aggressive optimisation based on what it has observed. This is **tiered compilation**. See [[c2-jit]] and [[c2-tiered-compilation]].

While the program runs, the JVM manages the **heap** (where objects live, reclaimed by the garbage collector), a **stack** per thread (method frames and local variables), **Metaspace** (class metadata, native memory since Java 8, replacing PermGen), and the **code cache** (JIT output). See [[c2-runtime-data-areas]] and [[c2-garbage-collection]].

That is why "is Java compiled or interpreted?" has no one-word answer: it is compiled to bytecode ahead of time, then interpreted and JIT-compiled to native code at run time.

## javac, java, jar & jlink {#c2-javac-java-tools}

The JDK's command-line tools take a program from source to a deployable form. Build tools such as Maven and Gradle call these tools for you, but knowing them directly is what lets you debug a build, read an error from CI, or produce a lean deployment. The four you use most are `javac` (compile), `java` (run), `jar` (package) and `jlink` (build a runtime). All examples here use this program:

```java title="Hello.java"
package com.example;

public class Hello {
    public static void main(String[] args) {
        System.out.println("Hello from " + System.getProperty("os.name")
                + " on " + System.getProperty("os.arch"));
        System.out.println("VM: " + System.getProperty("java.vm.name"));
        System.out.println("args: " + String.join(",", args));
    }
}
```

It prints the operating system and CPU architecture it runs on, so the first line differs between machines. The output below is from macOS on Apple silicon (`aarch64`).

### javac — compile

```bash
javac --release 21 -d classes src/com/example/Hello.java
ls classes/com/example
```

```output
Hello.class
```

`-d classes` sets the output directory; javac creates `com/example/` under it to match the package. `--release 21` compiles against the Java 21 API and writes Java 21 class files (version 65), even when the JDK doing the compiling is newer. Always set `--release` (or the build tool's equivalent) to the oldest Java version you deploy on; otherwise the class files get the compiler's own version and older runtimes refuse them. Other common options are `-cp` / `--module-path` for dependencies, `-g` for full debug information, and `-Xlint:all` to turn on warnings.

### java — run

```bash
java -cp classes com.example.Hello a b
```

```output
Hello from Mac OS X on aarch64
VM: OpenJDK 64-Bit Server VM
args: a,b
```

`java` takes the **fully qualified class name** (`com.example.Hello`, not a file path) and searches the classpath (`-cp`) for `com/example/Hello.class`. Arguments after the class name become `args`. Options before it configure the JVM: `-Xmx512m` (maximum heap), `-XX:+UseZGC` (garbage collector), `-Dkey=value` (system property), `--module-path` and `-m` for modular programs (see [[c1-modules]]).

Since Java 11 (JEP 330), `java` can also run a single source file directly, compiling it in memory: `java src/com/example/Hello.java direct`. Java 22 (JEP 458) extended this to programs spread over several source files. This is convenient for scripts and experiments; real projects still compile ahead of time.

### jar — package

A **JAR** (Java ARchive) is a ZIP file of class files and resources plus a manifest in `META-INF/MANIFEST.MF`.

```bash
jar --create --file hello.jar --main-class com.example.Hello -C classes .
jar tf hello.jar
java -jar hello.jar x
```

```output
META-INF/
META-INF/MANIFEST.MF
com/
com/example/
com/example/Hello.class
Hello from Mac OS X on aarch64
VM: OpenJDK 64-Bit Server VM
args: x
```

`--main-class` writes a `Main-Class` entry into the manifest, which is what lets `java -jar` start the program without naming the class. `-C classes .` means "change into `classes` and add everything". A Spring Boot "fat JAR" is still a JAR, with dependencies nested inside and a special launcher as its `Main-Class`.

### jlink — build a runtime

`jlink` (Java 9) assembles a custom runtime from JDK modules plus your own modular code. It is covered with the runtime image section next; the essential command is:

```bash
jlink --module-path out --add-modules com.shop.app \
      --launcher shop=com.shop.app/com.shop.app.Main \
      --strip-debug --no-header-files --no-man-pages --output img
img/bin/shop
```

The result in `img/` is a directory with its own `bin/java`, containing only the modules reachable from `com.shop.app`. For non-modular applications, run `jdeps --print-module-deps app.jar` to find the JDK modules needed and pass them to `--add-modules`.

### Other JDK tools worth knowing

| Tool | Purpose |
|---|---|
| `javap` | Disassemble class files; `javap -c` shows bytecode ([[c2-javap]]) |
| `jdeps` | List a JAR's package and module dependencies |
| `jcmd` | Send diagnostic commands to a running JVM: thread dumps, heap dumps, flags ([[c2-jcmd-jstat]]) |
| `jstack`, `jmap`, `jstat` | Older single-purpose diagnostics |
| `jfr` | Read Java Flight Recorder recordings ([[c2-jfr-jmc]]) |
| `jpackage` | Build native installers (`.msi`, `.dmg`, `.deb`) with a bundled runtime (Java 16) |
| `jshell` | Interactive REPL (Java 9) |

## Modern Runtime Images vs Legacy JRE {#c2-runtime-image}

A **runtime image** is a directory containing a JVM and a chosen set of Java modules — everything needed to run an application and nothing needed to build one. It is how Java applications are deployed today, and it replaced the **legacy JRE**, a fixed, one-size-fits-all runtime that users installed separately on their machines.

Until Java 8, Oracle shipped two downloads: the JDK for developers and the JRE for everyone else. Desktop users installed the JRE system-wide, browsers ran applets with it, and servers usually had one too. Every JRE contained the entire class library — Swing, AWT, CORBA, XML, everything — whether an application used it or not, and it was shared by every Java program on the machine, so upgrading it for one program could break another.

Java 9 split the JDK into modules (see [[c1-modules]]) and added `jlink`. Once the platform is modular, the runtime does not need to be fixed: `jlink` can produce a runtime image containing `java.base` plus exactly the modules an application needs. From Java 11, Oracle stopped publishing a separate JRE download, applets and Java Web Start were removed, and the intended model became "the application ships its own runtime".

Two clarifications prevent common misunderstandings:

- **The JRE did not vanish everywhere.** Some OpenJDK distributors still publish JRE-style packages — Eclipse Temurin offers JRE builds for Java 11, 17 and 21, and Linux distributions package headless runtimes. These are simply prebuilt runtime images containing all the standard modules.
- **A JDK can run programs too.** Its `bin/java` is a full runtime. Many container images simply use a JDK image, trading size for convenience and having diagnostic tools available.

### What changes in practice

| | Legacy JRE (Java 8 and earlier) | Runtime image (Java 9+) |
|---|---|---|
| Contents | Fixed: whole class library | Chosen: only required modules |
| Who builds it | The vendor | Vendor (prebuilt) or you with `jlink` |
| Installation | Shared, system-wide | Bundled with each app or container |
| Size | Fixed, large | Often a fraction of a full JDK |
| Updates | One upgrade affects all apps | Each app upgrades on its own schedule |
| Diagnostic tools | None | Only if you add `jdk.jcmd` etc. |

In a local test (macOS, JDK 26), linking the small two-module application from [[c1-modules]] produced a 43 MB image, against about 380 MB for the full JDK installation. Numbers vary with platform, JDK version and which modules are included, but the order of magnitude is typical for small services.

### Runtime images in containers

A typical multi-stage Docker build uses a JDK image to compile and run `jlink`, then copies only the resulting image into a minimal base image:

```bash
# build stage (JDK image)
jdeps --ignore-missing-deps --print-module-deps app.jar
#   -> java.base,java.logging,java.naming,java.sql
jlink --add-modules java.base,java.logging,java.naming,java.sql \
      --strip-debug --no-header-files --no-man-pages --output /opt/runtime
# runtime stage: copy /opt/runtime and app.jar, then run
/opt/runtime/bin/java -jar app.jar
```

The module list above is an illustrative example of what `jdeps` might print for a small service; run it on your own JAR.

The trade-offs are worth knowing. A smaller image downloads and starts faster and has less code to patch for security issues. But if `jdeps` misses a module used only through reflection or service loading — `jdk.crypto.ec` for TLS elliptic-curve ciphers on older JDKs, or `java.naming` for some logging configurations — the failure appears at runtime as a `ClassNotFoundException`. Test the linked image, not only the JDK. And without `jdk.jcmd` and `jdk.jfr` in the image, you cannot take thread dumps or flight recordings in production unless you add those modules deliberately.

Beyond runtime images, **GraalVM Native Image** compiles an application ahead of time into a single native executable with no JVM at all. It starts in milliseconds and uses less memory, at the cost of long builds, restrictions on reflection and dynamic class loading, and losing the JIT's runtime optimisation.

## WORA & Platform-Specific JVM Builds {#c2-wora}

**Write once, run anywhere (WORA)** is Java's original promise: compile your program once, and the same compiled files run on any operating system and CPU that has a compatible JVM. It works because the portable artefact is **bytecode**, and the platform-specific part — the JVM — is supplied separately for each platform.

The key point is that portability is split across two layers. **Bytecode is platform-neutral**: a `.class` file compiled on a Mac contains no x86 or ARM instructions, no Windows or Linux system calls, and its format (including byte order) is fixed by the JVM specification. **JVM builds are platform-specific**: the JVM is a native program, written mostly in C++, compiled separately for each operating system and CPU pair — Linux x64, Linux aarch64, macOS aarch64, Windows x64 and so on. Each build knows how to allocate memory, create threads and generate machine code for its own platform. That is why you download a different JDK for each platform, while your JAR stays the same.

The `Hello` program above demonstrates it. The same `hello.jar`, run on different machines, prints the platform it finds itself on:

```output
Hello from Mac OS X on aarch64
```

On a Linux x64 server the same, unmodified file would report `Linux` and `amd64`. Nothing was recompiled; a different JVM build translated the same bytecode.

### What WORA does not cover

WORA is about the compiled code, not about everything a program touches. Portability still breaks in predictable places:

- **Java version.** Bytecode is portable across platforms, but not backwards across Java versions. A class file records its version (Java 17 = 61, Java 21 = 65), and a JVM refuses newer versions than its own. Running Java 21 bytecode on a Java 17 runtime gives:

  ```output
  Error: LinkageError occurred while loading main class com.example.Hello
  	java.lang.UnsupportedClassVersionError: com/example/Hello has been compiled by a more recent version of the Java Runtime (class file version 65.0), this version of the Java Runtime only recognizes class file versions up to 61.0
  ```

  The fix is to compile with `--release 17` (or upgrade the runtime). Old bytecode, in contrast, runs on newer JVMs: Java's backward compatibility is strong, apart from removed APIs and encapsulated internals. See [[c2-class-version]].
- **Native code.** Libraries that call C code through the Java Native Interface (JNI) or the Foreign Function & Memory API ship separate native binaries per platform (database drivers, compression libraries, Netty's native transports). See [[c2-jni]].
- **The environment.** File paths and separators (`\` versus `/`), line endings, default character encoding before Java 18 (JEP 400 made UTF-8 the default), case sensitivity of file systems, and available fonts all differ. Use `Path` and `Path.of` rather than string concatenation for paths (see [[c1-nio-path]]).
- **Behaviour that is deliberately unspecified.** Thread scheduling, exact garbage collection timing and `HashMap` iteration order may differ between JVMs or versions; code that depends on them is not portable even if it compiles.

### Choosing a JVM build

Many vendors build OpenJDK — Oracle, Eclipse Temurin (Adoptium), Amazon Corretto, Azul Zulu, Microsoft, Red Hat and others. Builds that pass the Technology Compatibility Kit behave the same for the Java SE specification; they differ in supported platforms, licence terms, support periods and extras. In practice teams pick a **long-term support (LTS)** release (17, 21, 25) from a vendor whose update schedule and licence suit them, and match the build to the deployment platform — for example aarch64 builds for ARM cloud instances. In containers, the JVM detects the container's CPU and memory limits and sizes the heap from them, which matters when choosing `-Xmx` (see [[c2-container-memory]]).

## Worked example: diagnosing a version mismatch

A team builds with JDK 21 on their laptops and deploys to a server whose runtime is Java 17. The deploy fails with the `UnsupportedClassVersionError` above. Working through it:

1. **Read the numbers.** Class file version 65 is Java 21; the runtime accepts up to 61, Java 17.
2. **Confirm the class file version** with `javap -v Hello.class | grep major`, which prints `major version: 65`.
3. **Choose the fix.** Either upgrade the server runtime to 21, or compile with `--release 17`. The second is only possible if the code uses no Java 18+ features or APIs; `--release` makes javac reject them at compile time instead of failing later.
4. **Prevent recurrence.** Set the release in the build file (`maven.compiler.release` in Maven, `options.release` or a Java toolchain in Gradle), and run CI on the same runtime version as production.

Compiled with `--release 17`, the same source ran on the Java 17 runtime without errors.

## In real systems

- **Build pipelines** install a JDK; production containers carry either a vendor runtime image or a custom `jlink` image.
- **Diagnostics in production**: `jcmd <pid> Thread.print` or `jcmd <pid> GC.heap_info` need the JDK tools (or the relevant modules in the image), so teams decide early whether production images include them.
- **Multi-architecture images**: the same JAR is packaged on top of x64 and aarch64 runtime images, published as one multi-architecture container tag.
- **Version policy**: organisations standardise on an LTS release and a vendor, and use `--release` so that builds on newer JDKs still produce compatible bytecode.

## Trade-offs and alternatives

The JVM model buys portability, safety (verification, managed memory) and excellent peak performance from JIT compilation, especially for long-running servers. It costs startup time (loading classes, warming up the JIT), memory overhead (object headers, JIT data, Metaspace), and tuning complexity. Alternatives address those costs: GraalVM Native Image for fast startup and low memory, Class Data Sharing (CDS) and Java 24's ahead-of-time class loading cache to start faster on the JVM, or a language that compiles directly to native code, such as Go or Rust, when a minimal runtime matters more than the Java ecosystem.

## Common mistakes

**Installing only a runtime on a build server.** `javac: command not found` — builds need a JDK.

**Building without `--release`.** Class files get the compiler's version and fail on older runtimes with `UnsupportedClassVersionError`.

**Assuming "Java is interpreted" or "Java is compiled".** It is both: bytecode is compiled ahead of time and then interpreted and JIT-compiled at run time.

**Believing WORA covers native libraries and file paths.** It covers bytecode. Native code, paths, encodings and the Java version still need care.

**Shipping a `jlink` image without testing it.** Modules used only via reflection or services can be missing.

**Confusing the JVM with the runtime.** The JVM executes bytecode; the class libraries are part of the runtime around it.

## Interview perspective

**"Difference between JDK, JRE and JVM?"** JVM executes bytecode; the runtime (historically the JRE) adds the class libraries; the JDK adds compiler and tools. A strong answer adds that a separate JRE has not been shipped by Oracle since Java 11 and that applications now usually ship a runtime image built with `jlink` or provided by a vendor.

**"What happens when you run `java Main`?"** Launcher starts the JVM; class loaders load `Main` with parent delegation; the verifier checks it; it is linked and initialised; `main` runs in the interpreter; hot methods are JIT-compiled by C1 and then C2.

**"Why is Java platform-independent?"** Bytecode is platform-neutral; each platform has its own JVM build. Follow-up: what breaks portability (class version, native code, environment).

**"How do you make a small Java container image?"** `jdeps` to find modules, `jlink` to build a runtime, multi-stage build, test the image; mention GraalVM Native Image as an alternative with its trade-offs.

## Practice

1. Compile `Hello` with `--release 17` and `--release 21` and compare `javap -v` output for the major version.
2. Package it as an executable JAR, then run `jdeps --print-module-deps` on it. Which modules does it need?
3. Build a `jlink` image for a small modular program, compare its size with your JDK, and check which tools are missing from its `bin/`.

```quiz
Q: A production container must run a Spring Boot JAR but never compile code. What is the leanest correct runtime choice?
- [ ] A full JDK, because Spring needs javac at runtime
- [x] A runtime image containing the modules the application needs, prebuilt or made with jlink
- [ ] Only the JVM binary, without class libraries
- [ ] The Java 8 JRE, because modern Java has no runtime
> Running needs the JVM plus the class libraries the app uses; it does not need javac. A JVM alone cannot run anything, since even `java.lang.Object` lives in `java.base`. A JDK works but is larger than needed.
```

```quiz
Q: Code compiled with JDK 21 without `--release` fails on a Java 17 server with UnsupportedClassVersionError. Why?
- [ ] Bytecode is platform-specific and the server has a different CPU
- [ ] Java 17 cannot run any bytecode compiled by a newer JDK, even with `--release 17`
- [x] The class files are version 65 (Java 21) and a Java 17 JVM accepts at most version 61
- [ ] The JAR manifest is missing a Main-Class entry
> Class files record the Java version they target. JVMs reject newer versions. Compiling with `--release 17` writes version-61 class files and checks that only Java 17 APIs are used, so they run on Java 17. The CPU is irrelevant: bytecode is platform-neutral.
```

```quiz
Q: Which statement about write once, run anywhere is accurate?
- [ ] The JVM is the same binary on every platform
- [x] The same bytecode runs on any platform with a compatible JVM build, but native libraries and environment differences still need care
- [ ] WORA means Java programs never need recompiling, even for newer Java versions
- [ ] WORA requires compiling separately for each operating system
> Bytecode is the portable part; the JVM is a native program built per OS and CPU. WORA does not cover JNI libraries, file paths and encodings, or running new bytecode on an old JVM.
```

## Quick revision {#quick-revision}

- JVM: executes bytecode, manages heap, stacks, GC, threads, JIT.
- Runtime: JVM + class libraries (historically the JRE). JDK: runtime + `javac`, `jar`, `jlink`, `javap`, `jcmd`, `jfr`, ...
- Pipeline: `.java` → `javac` → `.class` → load (parent delegation) → verify → link/init → interpret → JIT (C1, then C2).
- Memory: heap, per-thread stacks, Metaspace (Java 8+), code cache.
- `javac --release N -d out`; `java -cp out pkg.Main`; `java File.java` (Java 11); `jar --create --main-class`; `java -jar`.
- `jlink` (Java 9) builds a runtime image with only required modules; `jdeps --print-module-deps` finds them.
- Oracle: no separate JRE since Java 11; some vendors still ship JRE-style builds.
- Images: smaller and isolated, but test for reflection-loaded modules and include diagnostics if needed.
- WORA: bytecode portable, JVM builds platform-specific.
- Class file versions: 61 = Java 17, 65 = Java 21; newer bytecode on older JVM → `UnsupportedClassVersionError`.
- Not covered by WORA: native libraries, paths, encodings (UTF-8 default from Java 18), unspecified behaviour.

## Key takeaways {#key-takeaways}

- The JDK contains a runtime, which contains the JVM: build with a JDK, run on a runtime.
- Java is compiled to bytecode ahead of time, then interpreted and JIT-compiled to native code at run time.
- `javac`, `java`, `jar` and `jlink` cover compile, run, package and runtime-building; always set `--release`.
- Modern deployments ship a runtime image per application instead of relying on a shared, system-wide JRE.
- Portability comes from platform-neutral bytecode plus a platform-specific JVM build for each OS and CPU.
- Version mismatches, native code and environment assumptions are where portability actually breaks.
