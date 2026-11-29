---
summary: Before a single line of your code runs, the JVM has to find its bytecode, check it, wire it up and run its static initialisers. You will learn the three phases of class loading, the loader hierarchy and parent delegation, exactly when static initialisation happens, and how to diagnose the class-loading failures that show up in production.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the loading, linking and initialization phases and what the JVM does in each
  - Trace which class loader defines a given class and why parent delegation picks it
  - Predict when a class's static initialiser runs, including the cases that do not trigger it
  - Distinguish ClassNotFoundException from NoClassDefFoundError and debug each from its stack trace
  - Explain how a class loader leak exhausts Metaspace and how to prevent it
---

## Introduction

When you run `java -cp app.jar com.shop.Main`, the JVM does not read every class in the jar up front. It starts with `com.shop.Main`, and only when the code needs `OrderService`, `ArrayList` or `java.sql.Connection` does it go and find those classes. Each time, something has to locate the bytes of a `.class` file, decide whether to trust them, turn them into an in-memory representation the interpreter can execute, and run the class's static setup code. That whole process is **class loading**.

It is easy to treat this as plumbing that never matters, until it does. A Spring Boot app that starts fine on your laptop fails in a container with `NoClassDefFoundError`. A plugin system needs two versions of the same library side by side. An application server runs out of Metaspace after the tenth redeploy. A static field turns out to be read before it was set. Every one of these is a class-loading question, and each is easy to diagnose once you know the model and close to impossible if you do not.

This lesson covers the lifecycle of a class (load, link, initialize), the chain of **class loaders** that find classes and the **parent delegation** rule they follow, exactly when static initialisation runs, the two exceptions that signal class-loading trouble, and how classes are unloaded again.

## Before you start

- **The JVM's overall structure** — that the JVM has a class loader subsystem, runtime data areas and an execution engine. See [[c2-jvm-architecture]].
- **What bytecode is** — `javac` compiles `.java` into `.class` files containing bytecode, not machine code. See [[c2-bytecode]] and [[c2-class-file-format]].
- **Static members and nested classes** — what `static` fields and `static { }` blocks are. See [[c1-classes]] and [[c1-static-nested]].
- **Exceptions** — the difference between checked exceptions and `Error`s. See [[c1-exceptions]].

## The intuition

Think of a library with a strict lending procedure. When you ask for a book, the desk clerk first checks whether the central archive holds it; only if the archive does not have it does the clerk look on the local shelves. Once a book is issued, it is stamped with the name of the branch that issued it, and two copies of the "same" book from different branches are treated as different items. Before you may read a book, someone checks that it is not damaged, gives it a shelf slot, and the first time anyone opens it, a one-off introduction is read aloud.

Mapped onto the JVM: the desk clerk is a class loader, the central archive is its parent loader, the stamp is the **defining loader** that becomes part of the class's identity, the damage check is verification, the shelf slot is preparation, and the introduction is the static initialiser. The analogy stops working in one place: real class loaders do not copy books. A class is defined exactly once per loader, and other code shares that single definition.

## Loading → Linking → Initialization {#c2-loading-linking-init}

The JVM Specification (chapter 5) divides the life of a class before use into three phases. They always happen in this order for a given class, but the JVM has freedom about *when* the first two happen; only the third has a precisely defined trigger.

**Loading** finds the binary representation of a class and creates a `Class` object for it. The loader is given a name such as `com.shop.OrderService`, locates bytes (usually a `.class` entry in a jar or directory, but they can come from a network, a database or be generated at runtime), and passes them to the JVM. The JVM parses the class file format, records the class's metadata (its fields, methods, constant pool and bytecode) in **Metaspace**, the native memory area that holds class metadata (see [[c2-metaspace]]), and creates the `java.lang.Class` object you can reach with `OrderService.class`. Loading a class also requires loading its superclass and its interfaces, because the JVM cannot lay out a class without knowing what it inherits.

**Linking** takes the loaded class and makes it ready to run. It has three sub-steps, covered in detail in the next section: **verification** checks that the bytecode is safe, **preparation** allocates static fields and sets them to default values, and **resolution** replaces symbolic references (names in the constant pool) with direct references to real classes, fields and methods.

**Initialization** runs the class's initialiser: the special method `<clinit>` that `javac` builds from the static field initialisers and `static { }` blocks, in the order they appear in the source. This is the first moment any of *your* code in that class executes. Before it, static fields hold their default values: `0`, `false` or `null`.

```mermaid title="The lifecycle of a class"
flowchart LR
  A["Loading: find bytes, define Class"] --> B["Verify"]
  B --> C["Prepare: statics = defaults"]
  C --> D["Resolve: symbols to references"]
  D --> E["Initialize: run clinit"]
  E --> F["In use"]
  F --> G["Unloaded (when its loader is unreachable)"]
```

### Laziness: when each phase happens

HotSpot, the JVM in OpenJDK, is lazy. A class is loaded the first time it is needed, typically when code that refers to it is linked or executed. Resolution is lazier still: HotSpot resolves each constant-pool entry the first time the instruction that uses it runs, not all at once during linking. That is why you can have a reference to a missing class inside a method that never runs, and the program works fine.

Initialization, by contrast, has exact rules. The specification (JLS §12.4.1) says a class is initialized immediately before the first of these happens:

- an instance of it is created (`new`, or reflection such as `newInstance`);
- one of its static methods is called;
- one of its static fields is assigned, or read, unless the field is a **constant variable** (a `static final` field of primitive or `String` type initialised with a compile-time constant expression);
- it is the target of certain reflective calls, such as `Class.forName(name)`;
- one of its subclasses is initialized (superclasses are initialized first);
- it is the main class when the JVM starts.

These are called **active uses**. Everything else, such as declaring a variable of the type, creating an array of it, or reading `Foo.class`, is a passive use and does not trigger initialization. The `<clinit>` section below shows this happening in a real program.

> [!NOTE] Loading a class does not mean initialising it
> `ClassLoader.loadClass("X")` loads (and may link) `X` but does not run its static initialiser. `Class.forName("X")` loads, links *and* initializes. The three phases can be separated by long periods, or never complete: a class can be loaded and never initialized.

### Why three phases instead of one

Splitting the work lets the JVM give guarantees at each boundary. After loading, the class has an identity that cannot change. After verification, the interpreter can trust that the bytecode will not corrupt memory, so it does not have to recheck at every instruction. After preparation, static fields exist with predictable defaults. After initialization, the class's own invariants hold. Delaying each step until it is needed keeps startup fast: a typical Spring Boot service may reference tens of thousands of classes, but loads only those on the paths it actually exercises.

## Verify, Prepare & Resolve {#c2-linking-phases}

Linking is the middle phase of the class lifecycle: the JVM has the class's bytes parsed into metadata, and now must check them, allocate the class's static storage, and connect the class's symbolic references to real targets. These three steps are verification, preparation and resolution.

### Verification

A `.class` file is just bytes. It might have been produced by `javac`, by another compiler such as `kotlinc`, by a bytecode library at runtime, or by an attacker. **Verification** checks that the bytecode obeys the rules of the JVM so that executing it cannot break the JVM's own safety guarantees. The verifier checks, among other things, that:

- every instruction's operands have the right types (`iadd` gets two `int`s, not an `int` and a reference);
- the operand stack never underflows or overflows its declared maximum;
- jumps land on the start of an instruction inside the same method;
- local variables are assigned before they are read;
- `final` classes are not subclassed and `final` methods not overridden;
- private members are not accessed from other classes in ways the access rules forbid.

Since class file version 50 (Java 6), compilers emit a `StackMapTable` attribute that records the expected types at branch targets, so the verifier can check each method in one linear pass (**type checking**) instead of inferring types by data-flow analysis. Classes at version 51 (Java 7) and later must be verified this way. A failure produces `java.lang.VerifyError`. You will rarely see one from `javac` output; they usually come from broken bytecode-manipulation tools or mismatched agent versions. See [[c2-bytecode-verifier]] for the verifier itself.

### Preparation

**Preparation** allocates storage for the class's static fields and sets each to its type's default value: `0` for numeric types, `false` for `boolean`, `'\u0000'` for `char`, and `null` for references. No user code runs here. A field declared as `static int limit = 100;` holds `0` after preparation and only becomes `100` when the initialiser runs.

The exception is a **constant variable**: a `static final` primitive or `String` field initialised with a compile-time constant, such as `static final int MAX = 10;`. `javac` stores the value in the field's `ConstantValue` attribute, and the JVM assigns it during preparation, so the field never holds a default. Even more importantly, `javac` *copies* the value into every class that reads it. Code that uses `Config.MAX` is compiled to the literal `10` and never touches `Config` at runtime.

### Resolution

Bytecode does not contain addresses. An instruction that calls `orderRepo.save(order)` refers to a constant-pool entry that says, in effect, "method `save` with descriptor `(Lcom/shop/Order;)V` in class `com/shop/OrderRepository`". **Resolution** turns that symbolic reference into a direct reference: it loads `OrderRepository` if needed, finds the method by name and descriptor (searching superclasses and interfaces), checks access, and caches the result in the constant pool so later executions skip the lookup. See [[c2-constant-pool]].

The specification allows resolution to be eager (all at link time) or lazy (on first use). HotSpot is lazy, which has a visible consequence: a missing class or a method removed from a dependency fails only when the code path that uses it first runs, perhaps hours after startup. The error then appears as a `NoClassDefFoundError`, `NoSuchMethodError` or `NoSuchFieldError`, all subclasses of `LinkageError`.

```java title="LazyResolution.java (fragment)"
// Compiled against library v2, run with library v1 on the classpath.
void export(Report r) {
    if (r.isLarge()) {
        r.compress();   // added in v2: NoSuchMethodError here, only when isLarge() is true
    }
    r.write();
}
```

The program starts normally and handles small reports for as long as it likes. The first large report triggers resolution of `Report.compress()`, which does not exist in v1, and that call throws. This is why version conflicts between dependencies often show up as intermittent production failures rather than startup crashes.

## Bootstrap, Platform & Application Loaders {#c2-loader-hierarchy}

A **class loader** is the component that, given a class name, finds its bytes and asks the JVM to define a class from them. Since Java 9, every JVM starts with three built-in loaders arranged in a parent chain, and each class remembers the loader that defined it.

| Loader | Implemented as | Loads | `getClassLoader()` returns |
|---|---|---|---|
| **Bootstrap** | Native code inside the JVM | Core modules: `java.base` (`java.lang`, `java.util`, …), `java.logging` and others | `null` |
| **Platform** | `jdk.internal.loader.ClassLoaders$PlatformClassLoader` | Other Java SE and JDK modules, such as `java.sql` and `java.net.http` | loader named `platform` |
| **Application** (system) | `jdk.internal.loader.ClassLoaders$AppClassLoader` | Your code and libraries on the class path and module path | loader named `app` |

The **bootstrap loader** is not a Java object; it is part of the JVM. That is why `String.class.getClassLoader()` returns `null`: there is no `ClassLoader` instance to return. The **platform loader** replaced the pre-Java 9 *extension loader*, which loaded jars from `jre/lib/ext`; that directory and the `-Djava.ext.dirs` option were removed in Java 9. The **application loader**, also called the *system class loader* because `ClassLoader.getSystemClassLoader()` returns it, reads the `-cp`/`--class-path` and `--module-path` you give the `java` command.

This program asks three classes for their defining loader and then walks the parent chain:

```java title="LoaderChain.java"
public class LoaderChain {
    public static void main(String[] args) throws Exception {
        System.out.println("String       -> " + String.class.getClassLoader());
        ClassLoader sql = java.sql.Connection.class.getClassLoader();
        System.out.println("Connection   -> " + sql.getName());
        ClassLoader app = LoaderChain.class.getClassLoader();
        System.out.println("LoaderChain  -> " + app.getName());
        for (ClassLoader l = app; l != null; l = l.getParent()) {
            System.out.println("  chain: " + l.getName());
        }
        System.out.println("  chain: bootstrap (null)");
        System.out.println(ClassLoader.getSystemClassLoader() == app);
    }
}
```

```output
String       -> null
Connection   -> platform
LoaderChain  -> app
  chain: app
  chain: platform
  chain: bootstrap (null)
true
```

`String` lives in `java.base`, so the bootstrap loader defined it and you get `null`. `java.sql.Connection` lives in the `java.sql` module, which is mapped to the platform loader. `LoaderChain` came from the class path, so the application loader defined it. The loop follows `getParent()` from `app` to `platform` and stops when the parent is `null`, which stands for the bootstrap loader. (Loader names were added in Java 9; on Java 8 you would see class names like `sun.misc.Launcher$AppClassLoader` instead.)

### Class identity includes the loader

At runtime, a class is identified by **its binary name plus its defining loader**. `com.shop.Plugin` defined by loader A and `com.shop.Plugin` defined by loader B are two distinct classes, with separate static fields, and an instance of one cannot be cast to the other. Each loader therefore has its own **namespace**. This is the foundation of isolation in application servers, plugin systems and build tools: they create a loader per application or plugin so that each can have its own version of a library. The parent delegation section shows a demonstration.

### Custom loaders

You write a custom loader by extending `ClassLoader` (or `URLClassLoader`) and overriding `findClass(String name)`: find the bytes, then call `defineClass(name, bytes, 0, bytes.length)`. Common real uses are servlet containers (one loader per web app), plugin frameworks such as OSGi and IDE plugin systems, Spring Boot's `LaunchedURLClassLoader` that reads jars nested inside the executable jar, test frameworks that isolate tests, and tools that generate classes at runtime. Since Java 15, frameworks can also define hidden classes with `MethodHandles.Lookup.defineHiddenClass`, which is how lambdas and some proxies are produced today without a visible loader.

There is one more loader you meet in practice: the **thread context class loader** (`Thread.currentThread().getContextClassLoader()`). It is not part of the parent chain; it is a per-thread slot that frameworks set so that library code loaded high in the hierarchy can find classes that belong to the application, as the next section explains.

## Parent Delegation {#c2-parent-delegation}

**Parent delegation** is the rule every built-in class loader follows when asked for a class: first ask the parent, and only if the parent cannot find it, look yourself. Because each parent also delegates upward, every request travels to the bootstrap loader first and then comes back down until some loader finds the class.

The rule lives in `ClassLoader.loadClass(String name, boolean resolve)`, and the JDK's implementation boils down to three steps:

1. Call `findLoadedClass(name)`. If this loader has already defined or been recorded for this class, return it. Loading happens at most once per loader.
2. Otherwise ask the parent: `parent.loadClass(name)`, or the bootstrap loader if the parent is `null`.
3. If the parent throws `ClassNotFoundException`, call this loader's own `findClass(name)`.

The method holds a per-class-name lock (`getClassLoadingLock(name)`) while doing this, so two threads asking for the same class from the same loader cannot define it twice. Loaders that register as *parallel capable* lock per name rather than on the whole loader.

```mermaid title="Resolving com.shop.OrderService from the application loader"
sequenceDiagram
  participant C as Calling code
  participant A as App loader
  participant P as Platform loader
  participant B as Bootstrap loader
  C->>A: loadClass("com.shop.OrderService")
  A->>P: delegate to parent
  P->>B: delegate to parent
  B-->>P: not found
  P-->>A: not found
  A->>A: findClass: read from class path
  A-->>C: Class defined by app
```

For `java.lang.String`, the same walk ends at the first hop up: the bootstrap loader finds it and returns it to everyone. That is the point.

### Why delegate to the parent first

**Security and consistency.** If the application loader looked in its own class path first, a jar containing a class called `java.lang.String` could replace the real one for your entire application. Delegation guarantees that core classes always come from the most trusted loader. The JVM goes further and refuses to define any class in a `java.*` package from a non-bootstrap/platform loader, throwing `SecurityException: Prohibited package name`.

**One shared type.** Because everyone's request for `java.util.List` ends at the same loader, all code agrees on what `List` is. Without that, a `List` created by one library could not be passed to another.

**Efficiency.** Each class is defined once, in the highest loader that can see it, and shared by everything below.

### Breaking delegation on purpose

Delegation has a limitation: a parent can never see classes defined by its children. That is a problem when a library loaded high up needs to load code supplied by the application. Two standard solutions exist.

**Thread context class loader.** `java.util.ServiceLoader` (used for JDBC drivers, logging back-ends and more) uses the context class loader by default to find implementations. Old code called `Class.forName("org.postgresql.Driver")`, whose static initialiser registers itself with `DriverManager`; since JDBC 4 (Java 6), drivers are discovered automatically through `ServiceLoader` and `META-INF/services/java.sql.Driver`, so that line is no longer needed.

**Child-first (parent-last) loaders.** Servlet containers such as Tomcat look in the web application's own `WEB-INF/classes` and `WEB-INF/lib` before delegating to the shared loaders (still delegating for `java.*` and the Servlet API). That lets each web app bundle its own version of, say, Jackson. The price is complexity: if the same class ends up defined by two loaders and instances cross between them, you get a `ClassCastException` whose message names the same class twice, or a `LinkageError` with "loader constraint violation".

The following program writes a tiny child-first loader that defines one class itself instead of delegating, creates two of these loaders, and shows the consequences.

```java title="TwoLoaders.java"
import java.io.InputStream;

public class TwoLoaders {
    public static class Plugin {
        static { System.out.println("  Plugin initialised by " + Plugin.class.getClassLoader()); }
    }

    // Child-first loader for one class: defines it itself instead of asking the parent.
    static class IsolatingLoader extends ClassLoader {
        private final String target;
        IsolatingLoader(String name, String target, ClassLoader parent) {
            super(name, parent);
            this.target = target;
        }
        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                if (!name.equals(target)) return super.loadClass(name, resolve);
                Class<?> c = findLoadedClass(name);
                if (c == null) c = findClass(name);
                return c;
            }
        }
        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            String path = name.replace('.', '/') + ".class";
            try (InputStream in = getParent().getResourceAsStream(path)) {
                if (in == null) throw new ClassNotFoundException(name);
                byte[] bytes = in.readAllBytes();
                return defineClass(name, bytes, 0, bytes.length);
            } catch (java.io.IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
        @Override public String toString() { return getName(); }
    }

    public static void main(String[] args) throws Exception {
        ClassLoader app = TwoLoaders.class.getClassLoader();
        String name = "TwoLoaders$Plugin";
        Class<?> a = new IsolatingLoader("loaderA", name, app).loadClass(name);
        Class<?> b = new IsolatingLoader("loaderB", name, app).loadClass(name);
        System.out.println("same name?  " + a.getName().equals(b.getName()));
        System.out.println("same class? " + (a == b));
        System.out.println("same as app's Plugin? " + (a == Plugin.class));
        Object obj = a.getDeclaredConstructor().newInstance();
        try {
            Plugin p = (Plugin) obj;
        } catch (ClassCastException e) {
            System.out.println("ClassCastException: " + e.getMessage().split(" \\(")[0]);
        }
    }
}
```

```output
same name?  true
same class? false
same as app's Plugin? false
  Plugin initialised by loaderA
ClassCastException: class TwoLoaders$Plugin cannot be cast to class TwoLoaders$Plugin
```

Walk through it. `IsolatingLoader.loadClass` delegates normally for every class except the target; for the target it skips the parent and calls `findClass`, which reads the same `.class` bytes the application loader would use and defines them. Loader A and loader B each define their own `TwoLoaders$Plugin`. The names are equal, but the `Class` objects are different, and neither equals the `Plugin` that the application loader defines for `main`'s own reference. Notice that loading did not print anything; the static block ran only when `newInstance` created an instance (an active use). The cast fails because `Plugin` in `main` means "the `Plugin` defined by `app`", and the object is an instance of loader A's `Plugin`. The full JVM message continues with "is in unnamed module of loader 'loaderA' @…; … loader 'app'", which is the clue to look for in production; the program trims it because the hash code changes on every run.

> [!TIP] Override `findClass`, not `loadClass`
> For an ordinary custom loader that should follow delegation, override only `findClass`. Override `loadClass` only when you deliberately want child-first behaviour, as above, and then still delegate for `java.*`.

## <clinit>, Static Blocks & Initialization Order {#c2-clinit}

**`<clinit>`** is the class initialisation method: a method with that literal name, which `javac` generates by concatenating every static field initialiser and every `static { }` block in a class, **in textual order**. The JVM runs it exactly once per class (per loader), at initialization, the last phase of the lifecycle. You cannot call it from Java code. A class with no static initialisation work gets no `<clinit>` at all.

### When it runs: a demonstration

The rule from the specification is "immediately before the first active use". The following program probes every edge of that rule.

```java title="InitOrder.java"
public class InitOrder {
    static class Config {
        static final int MAX = 10;                 // compile-time constant
        static final String NAME = "cfg";          // also a constant
        static int counter = log("counter = 1", 1);
        static {
            log("static block runs", 0);
        }
        static final Integer BOXED = log("BOXED = 42", 42); // not a constant
        static int log(String msg, int v) {
            System.out.println("  [Config] " + msg);
            return v;
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("1. read MAX: " + Config.MAX);
        System.out.println("2. read NAME: " + Config.NAME);
        ClassLoader cl = InitOrder.class.getClassLoader();
        Class<?> c = cl.loadClass("InitOrder$Config");
        System.out.println("3. loadClass done: " + c.getSimpleName());
        Config[] array = new Config[3];
        System.out.println("4. array created, length " + array.length);
        System.out.println("5. read BOXED:");
        System.out.println("   value " + Config.BOXED);
        System.out.println("6. read counter again: " + Config.counter);
    }
}
```

```output
1. read MAX: 10
2. read NAME: cfg
3. loadClass done: Config
4. array created, length 3
5. read BOXED:
  [Config] counter = 1
  [Config] static block runs
  [Config] BOXED = 42
   value 42
6. read counter again: 1
```

Steps 1 and 2 read constant variables. `javac` replaced `Config.MAX` with `10` and `Config.NAME` with `"cfg"` in `InitOrder`'s bytecode, so `Config` was not even consulted. Step 3 loads the class with `ClassLoader.loadClass`, which does not initialize. Step 4 creates an array of `Config`; the array's type is a different class (`[LInitOrder$Config;`) and creating it is not an active use of `Config`. Step 5 reads `BOXED`, which is `static final` but of type `Integer`, so it is not a constant variable: reading it triggers initialization, and `<clinit>` runs every initialiser top to bottom, in source order. Step 6 shows that `<clinit>` ran once: the later read prints no log lines.

Had step 3 used `Class.forName("InitOrder$Config")`, initialization would have happened there. `Class.forName(name, false, loader)` loads without initializing, if you need that.

### Order rules worth memorising

**Textual order within a class.** Initialisers and static blocks run in the order written. A static block that reads a field declared *below* it sees the default value (if it reads it via a qualified name; an unqualified forward read is a compile error, "illegal forward reference").

**Superclass first.** Initializing a class first initializes its superclass (but not its interfaces, unless they declare default methods). So for `class B extends A`, `A`'s static blocks run before `B`'s.

**Static before instance.** For `new B()` on a cold class, the order is: `A`'s static init, `B`'s static init, then for the object, `A`'s instance initialisers and constructor body, then `B`'s.

**Subclass static access through a parent.** Reading a static field via a subclass name (`B.fieldDeclaredInA`) initializes only the class that declares the field, `A`.

### Thread safety and the holder idiom

The JVM guarantees that `<clinit>` runs exactly once even when several threads trigger initialization at the same moment: one thread runs it while the others block on a per-class initialization lock, and all of them then see the fully initialised state (JLS §12.4.2). That guarantee is why the **initialization-on-demand holder** idiom is a correct, lock-free lazy singleton:

```java title="Registry.java (fragment)"
public final class Registry {
    private Registry() { /* expensive setup */ }

    private static final class Holder {
        static final Registry INSTANCE = new Registry();  // runs on first getInstance()
    }

    public static Registry getInstance() {
        return Holder.INSTANCE;
    }
}
```

`Holder` is not initialized until `getInstance()` first reads `Holder.INSTANCE`, and the JVM's initialization lock makes it safe without `volatile` or `synchronized`. Compare it with [[c3-double-checked-locking]].

The same lock is also a hazard. If class `A`'s `<clinit>` touches class `B` while another thread is inside `B`'s `<clinit>` touching `A`, both threads wait for each other forever: a **class initialization deadlock**. A thread dump shows the stuck threads with `<clinit>` frames at the top of their stacks, each waiting for the other class. Keep static initialisers small, and avoid cyclic static dependencies between classes.

> [!WARNING] Exceptions in a static initialiser poison the class
> If `<clinit>` throws, the JVM wraps the exception in `ExceptionInInitializerError` the first time, marks the class as erroneous, and every later attempt to use it in that loader throws `NoClassDefFoundError: Could not initialize class …`. There is no retry. The next section shows it.

## ClassNotFoundException vs NoClassDefFoundError {#c2-cnfe-vs-ncdfe}

These two names look like synonyms, and confusing them sends people looking in the wrong place. **`ClassNotFoundException`** is a checked exception thrown when code *explicitly asks* for a class by name, through `Class.forName`, `ClassLoader.loadClass` or `findSystemClass`, and no loader can find it. **`NoClassDefFoundError`** is an `Error` (a `LinkageError`) thrown when the JVM itself needs a class that the code was *compiled against*, while executing a `new`, a method call or a field access, and cannot provide a usable definition.

| | `ClassNotFoundException` | `NoClassDefFoundError` |
|---|---|---|
| Type | Checked `Exception` (extends `ReflectiveOperationException`) | `Error` (extends `LinkageError`) |
| Raised by | Your reflective request: `Class.forName`, `loadClass` | The JVM, resolving a reference in compiled code |
| Class known at compile time? | No: the name was a string | Yes: `javac` compiled against it |
| Typical causes | Typo in a class name; driver or plugin jar not on the class path; wrong loader asked | Jar present at compile time but missing at runtime; earlier failed static initialisation; class visible only to a different loader |

The following program produces one of each, and shows the static-initialiser trap from the previous section.

```java title="Errors.java"
public class Errors {
    static class Fragile {
        static final int VALUE = Integer.parseInt("not a number");
    }

    public static void main(String[] args) {
        try {
            Class.forName("com.example.MissingDriver");
        } catch (ClassNotFoundException e) {
            System.out.println("1: " + e);
        }
        for (int attempt = 2; attempt <= 3; attempt++) {
            try {
                System.out.println(Fragile.VALUE);
            } catch (Throwable t) {
                System.out.println(attempt + ": " + t.getClass().getName());
                System.out.println("   " + t.getMessage());
                if (t.getCause() != null) System.out.println("   cause: " + t.getCause());
            }
        }
    }
}
```

```output
1: java.lang.ClassNotFoundException: com.example.MissingDriver
2: java.lang.ExceptionInInitializerError
   null
   cause: java.lang.NumberFormatException: For input string: "not a number"
3: java.lang.NoClassDefFoundError
   Could not initialize class Errors$Fragile
   cause: java.lang.ExceptionInInitializerError: Exception java.lang.NumberFormatException: For input string: "not a number" [in thread "main"]
```

Line 1 is the plain reflective failure: no loader has `com.example.MissingDriver`. Attempt 2 is the first use of `Fragile`: its `<clinit>` throws `NumberFormatException`, which the JVM wraps in `ExceptionInInitializerError`. Attempt 3 uses the class again. `Fragile.class` exists and is loaded, but it is now in the erroneous state, so the JVM throws `NoClassDefFoundError: Could not initialize class`. On JDK 17 and later this error carries the original failure as its cause, as shown in the last line; older JDKs gave no cause, which made the original exception easy to lose.

### Diagnosing each in production

For `ClassNotFoundException`, check the exact name (including nested class `$` separators), check that the jar is on the runtime class path (`java -verbose:class` or `-Xlog:class+load` prints every class loaded and where it came from), and check *which loader* was asked: framework code that uses the wrong loader often needs the context class loader instead.

For `NoClassDefFoundError`, first read the message. "Could not initialize class X" means static initialisation failed earlier, so search the logs for the first `ExceptionInInitializerError` (it may be from minutes before, on another thread) and fix that. A plain `NoClassDefFoundError: com/foo/Bar` means the class was missing when it was needed: a `provided` or `test`-scoped Maven dependency that is absent at runtime, a shaded jar that stripped a package, or a class visible only to a sibling loader. Note the path-style name with slashes, which is how the JVM reports it.

Related errors in the same family: `UnsupportedClassVersionError` (a class compiled for a newer Java than the running JVM, see [[c2-class-version]]), `NoSuchMethodError` / `NoSuchFieldError` (the class exists but is a different version than the one you compiled against), and `LinkageError: loader constraint violation` (the same class name defined by two loaders met in one signature). See [[c2-runtime-errors]] for the wider catalogue.

## Class Unloading & Loader Leaks {#c2-class-unloading}

**Class unloading** is the garbage collector removing a class's metadata from Metaspace and freeing its `Class` object once nothing needs that class any more. Classes are not unloaded one at a time: a class can be unloaded only when its **defining class loader** becomes unreachable, and then all classes that loader defined go together.

The reason is the web of references between them. Every object points to its class (via the header's klass pointer, see [[c2-object-header]]), every `Class` points to its defining loader (`getClassLoader()`), and every loader keeps references to all the classes it defined. So a single live object keeps alive its class, that class's loader, and therefore every other class the loader defined, along with all their static fields. A loader and its classes become collectable only when there are no live instances of any of its classes, no references to any of its `Class` objects, and no references to the loader itself.

Two consequences follow. Classes defined by the bootstrap, platform and application loaders are never unloaded, because those loaders live for the whole JVM run. Only classes from custom loaders, such as web apps in a container, plugins, scripting engines, or code generated at runtime, can be unloaded. Hidden classes (Java 15+) are an exception that can be unloaded individually when not strongly linked to their lookup class.

Unloading happens as part of garbage collection. With G1 (the default collector since Java 9), classes are unloaded during concurrent marking cycles and full GCs; ZGC and Shenandoah unload concurrently. It is on by default (`-XX:+ClassUnloading`). You can watch it with `-Xlog:class+unload`. See [[c2-garbage-collection]].

### The class loader leak

A **class loader leak** happens when an application is "undeployed" but something that lives longer, typically owned by a parent loader, still holds a reference into it. Picture an application server that creates a new loader for each deployment of your app. On redeploy it drops the old loader and creates a new one. If any object reachable from the server (or from the JDK's own static state) still references one object of the old app, the whole old loader, every class it loaded, and all their static data stay in memory. Redeploy ten times and you hold ten copies of your app's classes, until `java.lang.OutOfMemoryError: Metaspace` (see [[c2-oome-metaspace]]).

Typical culprits:

- **`ThreadLocal` values on pooled threads.** A container thread outlives the app; a value from the app stored in its `ThreadLocal` pins the app's loader. See [[c3-threadlocal]].
- **Threads the app started and never stopped**, including timers and executor threads; a thread's context class loader is the app's loader.
- **Registrations in JDK-level registries**: JDBC drivers in `DriverManager`, `java.beans.Introspector` caches, shutdown hooks, JMX MBeans, logging handlers.
- **Static caches in a shared library** (loaded by the parent) that store objects or `Class` keys from the app.

The fix is to undo every registration at shutdown (deregister drivers, stop executors, call `ThreadLocal.remove()` in `finally`), and to find leaks with a heap dump: look for multiple instances of your web app's loader class and follow the "path to GC roots" in Eclipse MAT or a similar tool. See [[c2-heap-dump-analysis]] and [[c2-memory-leaks]]. Tomcat logs warnings about many of these leaks when an app stops.

> [!MISTAKE] Raising MaxMetaspaceSize to "fix" redeploy OOMs
> If Metaspace grows with every redeploy, a larger limit only delays the crash. Count the loader instances in a heap dump; more than one per deployed app means a leak.

## How it works internally

Putting the pieces together for one line, `new OrderService()` in a running method, executed for the first time in HotSpot:

1. The interpreter reaches the `new` bytecode, whose operand is a constant-pool index naming `com/shop/OrderService`. The entry is unresolved.
2. Resolution asks the *current class's defining loader* to load `com.shop.OrderService`. That loader runs `loadClass`, delegating up the chain; the application loader finally finds the bytes in `app.jar`.
3. The JVM parses the class file, loads its superclass and interfaces (recursively, same process), creates the class metadata in Metaspace, and records the loader as the defining loader. It also records loader constraints that guarantee the two loaders agree on types in method signatures.
4. Linking: the verifier type-checks every method using the stack maps; preparation allocates the static fields with defaults.
5. The constant-pool entry is updated to point directly at the class, so the next `new OrderService()` skips all of this.
6. `new` is an active use, so the JVM checks the class's initialization state, takes its init lock, initializes the superclass if needed, runs `<clinit>`, and marks the class initialized.
7. Finally the object is allocated (see [[c2-object-allocation]]) and the constructor called.

You can watch steps 2–3 with `java -Xlog:class+load=info -cp app.jar com.shop.Main`, which prints one line per class with its source (`source: jrt:/java.base` for JDK classes, a jar path for yours). For startup speed, **Class Data Sharing** (CDS, and AppCDS since JDK 10) stores pre-parsed and pre-verified class metadata in an archive that the JVM maps in at startup, skipping much of loading and verification; JDK 24's ahead-of-time class loading (JEP 483) extends that idea further.

## In real systems

**Spring Boot executable jars.** A Boot fat jar contains your classes and dependency jars nested inside `BOOT-INF/lib`. The JDK's application loader cannot read nested jars, so the jar's real main class is Spring's launcher, which builds a custom loader over the nested entries and then calls your `main`. When a `NoClassDefFoundError` appears only in the packaged jar, look at what ended up in `BOOT-INF/lib`.

**Servlet containers.** Tomcat gives each web app its own child-first loader under a shared loader. That is what lets two apps run different library versions, and why leaks on redeploy are a Tomcat-era classic.

**JDBC and other service providers.** `DriverManager` finds drivers through `ServiceLoader`, reading `META-INF/services/java.sql.Driver` files from jars visible to the context loader. The same mechanism discovers logging back-ends, JSON providers and more.

**Agents and instrumentation.** Java agents (`-javaagent`) register a `ClassFileTransformer` that can rewrite a class's bytes during loading, before verification. Application performance monitoring tools, coverage tools such as JaCoCo, and mocking libraries use this.

**Modules (Java 9+).** With the module system, each module is mapped to a loader, and the module graph, not just the class path, decides what is visible. Accessing a non-exported package fails at link time with `IllegalAccessError`, regardless of which loader holds the class. See [[c1-modules]].

## Trade-offs and alternatives

Lazy loading keeps startup cheap and memory proportional to what you use, but moves failures to the first time a path runs. If you need early failure, write a startup smoke test that touches the critical paths, or check dependency consistency at build time (Maven Enforcer's dependency convergence, Gradle's conflict resolution reports).

Custom class loaders buy isolation and dynamic loading at the cost of subtle type-identity bugs, leaks and harder debugging. For a plain service with one class path, you need none. If you need plugins, prefer an established framework or the module system's `ModuleLayer`, which gives each plugin a layer with its own loaders and explicit dependencies, over hand-written loaders. If you need code generated at runtime, prefer hidden classes via `MethodHandles.Lookup` over a throwaway loader per class.

Parent-first delegation is safe and predictable; child-first lets apps override shared libraries but invites `ClassCastException` and loader constraint violations. Use child-first only when you control both sides of the boundary, and share only interfaces from the parent.

## Common mistakes

**Believing classes are loaded on every `new`.** A class is loaded and initialized once per loader; afterwards `new` only allocates. The cost of loading is a startup cost.

**Treating `Class.forName` and `loadClass` as the same.** `Class.forName(name)` initializes the class and uses the caller's loader; `loader.loadClass(name)` does neither. Code that relies on a static initialiser registering something (old JDBC drivers) breaks if you switch to `loadClass`.

**Expecting a `static final` change to propagate.** Changing `static final int TIMEOUT = 30` to `60` in a library and replacing only the library jar does nothing for callers compiled earlier: they inlined `30`. Recompile the callers, or make the value non-constant (for example, read it from a method).

**Ignoring the first `ExceptionInInitializerError`.** Teams often chase `NoClassDefFoundError: Could not initialize class` as a class-path problem. The class is present; its static initialiser failed earlier. Find that first failure.

**Thinking the bootstrap loader is a Java class.** It is native code inside the JVM, which is why it appears as `null`. Passing `null` as a parent to a custom loader means "the bootstrap loader is my parent", so your loader will not see class-path classes.

**Heavy work in static initialisers.** Network calls, file reads or anything that can fail in `<clinit>` turn a transient problem into a permanently broken class and can cause initialization deadlocks. Initialise lazily, in ordinary methods you can retry.

## Interview perspective

**"Walk me through what happens when a class is used for the first time."** Name the three phases and what each does: load (find bytes via the loader chain, create metadata in Metaspace and the `Class` object), link (verify, prepare statics with defaults, resolve symbols, lazily in HotSpot), initialize (run `<clinit>` once, superclass first, under a lock). Mention that initialization has precise triggers and loading does not.

**"Explain parent delegation and why it exists."** Ask parent first, then `findClass`. It prevents replacement of core classes, gives one shared definition of shared types, and avoids duplicate loading. A good follow-up: how does JDBC find a driver in your jar if `DriverManager` is loaded by a parent loader? `ServiceLoader` with the thread context class loader.

**"ClassNotFoundException vs NoClassDefFoundError?"** Checked exception from an explicit by-name request versus an error from the JVM resolving a compile-time reference; the "Could not initialize class" variant means a failed static initialiser.

**"How can a class loader leak memory?"** Describe the object → class → loader → all classes chain, give a concrete culprit (a `ThreadLocal` on a container thread, an unregistered JDBC driver), and how you would find it in a heap dump.

**"When does a static block run? Is lazy singleton via a holder class thread-safe?"** On first active use, not on load; constants and arrays do not trigger it. Yes, the holder idiom is safe because the JVM serialises initialization.

```quiz
Q: A class `Limits` declares `static final int MAX = 5;` and a static block that prints "init". Another class prints `Limits.MAX`. What appears?
- [ ] "init" then 5, because reading a static field initializes the class
- [x] Only 5, because `MAX` is a constant variable that javac inlines into the caller
- [ ] Only 5, because static blocks run only when an instance is created
- [ ] A compile error, because static blocks cannot appear alongside constants
> A `static final` primitive or String initialised with a compile-time constant is a constant variable. javac copies its value into the reading class, so `Limits` is never initialized. Reading a *non-constant* static field would trigger initialization; static blocks do not wait for instances.
```

```quiz
Q: Why does `String.class.getClassLoader()` return `null`?
- [ ] String was loaded before any class loader existed, so it has none recorded
- [ ] Core classes are loaded by the platform loader, which hides itself for security
- [x] String is defined by the bootstrap loader, which is native JVM code with no ClassLoader object
- [ ] The method returns null for every final class
> The bootstrap loader is implemented inside the JVM, so there is no Java object to return; `null` represents it. The platform loader is a real object named `platform` and loads modules such as `java.sql`, not `java.base`.
```

```quiz
Q: Your service logs `NoClassDefFoundError: Could not initialize class com.shop.TaxRules`. What should you do first?
- [ ] Add the jar containing TaxRules to the class path
- [x] Search earlier logs for the ExceptionInInitializerError thrown by TaxRules's static initialiser
- [ ] Restart with a larger Metaspace
- [ ] Replace `new TaxRules()` with `Class.forName("com.shop.TaxRules")`
> "Could not initialize class" means the class was found but its static initialisation failed earlier, leaving it permanently erroneous in that loader. The class path is fine. The root cause is in the first ExceptionInInitializerError (shown as the cause on JDK 17+).
```

```quiz
Q: Two plugin loaders each define `com.acme.Event` from identical bytes. An Event from plugin A is cast to `com.acme.Event` inside plugin B. What happens?
- [ ] The cast succeeds because the class names and bytes are identical
- [ ] The JVM merges the two classes on first cast
- [x] ClassCastException, because runtime class identity is the name plus the defining loader
- [ ] NoClassDefFoundError, because B cannot see A's classes
> A runtime type is (binary name, defining loader). The two Event classes are distinct types even with identical bytes. To share instances between plugins, load the shared type once in a common parent loader.
```

## Practice

1. Run any small program with `java -Xlog:class+load=info Main | head -50`. Identify which classes come from `jrt:/java.base` and which from your directory, and count how many JDK classes load before your `main` runs.
2. Extend `InitOrder` with a superclass that has its own static block, and a subclass static field read through the subclass name. Predict the output before running it.
3. Write a `URLClassLoader` that loads a class from a directory not on the class path, call a method on it reflectively, then drop every reference and call `System.gc()` with `-Xlog:class+unload`. Then store one instance in a static field of your main class and observe that the class is no longer unloaded.
4. Create a two-class circular static dependency (`A`'s static block reads `B.x`, `B`'s reads `A.y`) and trigger both from two threads at once. Take a thread dump with `jcmd <pid> Thread.print` and find the initialization deadlock. See [[c2-thread-dumps]].

## Quick revision {#quick-revision}

- Lifecycle: **load** (find bytes, define `Class`, metadata in Metaspace) → **link** (verify, prepare statics = defaults, resolve symbols) → **initialize** (run `<clinit>`) → use → unload.
- HotSpot loads and resolves lazily; missing classes/methods fail when the path first runs (`NoClassDefFoundError`, `NoSuchMethodError`).
- Initialization triggers (active use): `new`, static method call, non-constant static field read/write, `Class.forName`, subclass init, main class. Not: constants, arrays of the type, `Foo.class`, `loadClass`.
- Constant variables (`static final` primitive/String with constant initialiser) are inlined by javac into callers.
- `<clinit>` = static initialisers + static blocks in textual order; superclass first; runs once under a lock; holder idiom is safe; cyclic statics can deadlock.
- Loaders (Java 9+): bootstrap (native, `null`, `java.base`) → platform (`java.sql` etc.) → application (class path). Extension loader removed in 9.
- Class identity = name + defining loader; same name from two loaders → `ClassCastException`.
- Parent delegation: `findLoadedClass` → parent → `findClass`. Protects core classes, shares types. Broken on purpose by context class loader (ServiceLoader, JDBC) and child-first container loaders.
- CNFE: checked, explicit by-name lookup failed. NCDFE: error, compile-time class unavailable at runtime or failed static init ("Could not initialize class").
- Static initialiser exception → `ExceptionInInitializerError` once, then `NoClassDefFoundError` forever (in that loader).
- Unloading: whole loader at once, only when loader, its classes and all instances are unreachable; built-in loaders never unload.
- Loader leaks (ThreadLocals, threads, registries, static caches) → Metaspace growth per redeploy → `OutOfMemoryError: Metaspace`.

## Key takeaways {#key-takeaways}

- A class goes through loading, linking and initialization; only initialization has exact triggers, and it is the first time your static code runs.
- Class loaders form a parent chain, and delegation sends every request to the top first, so core classes cannot be replaced and shared types stay shared.
- A class's runtime identity includes its defining loader, which is both the basis of isolation and the cause of "X cannot be cast to X".
- `ClassNotFoundException` means a by-name lookup failed; `NoClassDefFoundError` means the JVM could not provide a class the code was compiled against, often because static initialisation failed earlier.
- Keep static initialisers small and infallible: a failure poisons the class for the life of its loader.
- Classes unload only with their loader, so one stray reference from a long-lived object can leak an entire application's classes.
