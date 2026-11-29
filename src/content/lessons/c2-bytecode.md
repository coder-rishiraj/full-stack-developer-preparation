---
summary: Java source is compiled to bytecode, a portable instruction set for a stack-based virtual machine, stored in .class files. You will learn how a class file is laid out, how the constant pool and verifier work, how to read bytecode with javap, and why a class compiled for a newer Java fails on an older runtime.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what bytecode is and why Java compiles to it instead of machine code
  - Trace a short method's bytecode on the operand stack and local variable array
  - Describe the sections of a .class file and the role of the constant pool
  - Explain what the bytecode verifier checks and which errors it produces
  - Use javap to inspect a class and diagnose UnsupportedClassVersionError
---

## Introduction

When you run `javac Hello.java`, you do not get a program your CPU can execute. You get `Hello.class`, a file full of instructions for a machine that does not physically exist: the **Java Virtual Machine (JVM)**. Those instructions are **bytecode** — so called because each operation code (**opcode**) fits in a single byte.

This extra layer is the reason "write once, run anywhere" works. The same `Hello.class` runs on Linux on x86, macOS on ARM and Windows, because each platform has its own JVM that understands bytecode and turns it into native work, first by interpreting it and later by compiling hot methods to machine code with a Just-In-Time (JIT) compiler. The bytecode is the stable contract between the compiler and the runtime. Kotlin, Scala, Groovy and Clojure compile to the same format, which is why they can call Java libraries and run on the same JVM.

An engineer needs to read bytecode less often than source, but when it matters it matters a lot: explaining why `i++` is not atomic, finding out how a lambda or string concatenation is really compiled, debugging a `VerifyError` from a bytecode-generating library, or understanding why a jar built on a CI machine refuses to start in production with `UnsupportedClassVersionError`. This lesson teaches the model behind all of those.

## Before you start

- **The JDK and the JVM** — the difference between the tools that compile (`javac`) and the runtime that executes. See [[c2-jvm-jdk-jre]].
- **Classes, fields and methods** in Java. See [[c1-classes]] and [[c1-methods]].
- **Exceptions** — you will see how `try`/`catch` is represented. See [[c1-exceptions]].

## The intuition: a stack machine

Most real CPUs are **register machines**: an instruction such as `add r1, r2, r3` names where its inputs and output live. The JVM is a **stack machine**. Instructions take their inputs from the top of a small stack and push their results back onto it. `iadd` does not say *what* to add; it pops two `int`s, adds them and pushes the sum.

A good picture is a pocket calculator using Reverse Polish Notation: to compute `(2 + 3) * 4` you press `2`, `3`, `+`, `4`, `*`. Every operator works on whatever is on top. Bytecode is that calculator, plus a numbered row of boxes for variables.

Each method call gets a **frame** with two working areas:

- The **local variable array** — numbered slots. For an instance method, slot 0 holds `this`, then the parameters in order, then local variables. `long` and `double` take two slots.
- The **operand stack** — the scratch stack the instructions push to and pop from. Its maximum depth is computed by `javac` and stored in the class file.

Why choose a stack design? It makes bytecode compact (no register numbers inside most instructions) and independent of how many registers any real CPU has. The JIT compiler later maps stack slots onto real registers for the specific machine, so the stack is a description format, not how optimised code ends up running.

## Reading your first bytecode

Here is a small class. It runs as a normal program.

```java title="Calc.java"
public class Calc {
    static final String GREETING = "hi";
    private int total;

    int add(int a, int b) {
        return a + b;
    }

    void accumulate(int x) {
        total += x;
    }

    static int sumTo(int n) {
        int s = 0;
        for (int i = 1; i <= n; i++) {
            s += i;
        }
        return s;
    }

    public static void main(String[] args) {
        System.out.println(sumTo(4));
        String name = args.length > 0 ? args[0] : "JVM";
        System.out.println("Hello " + name);
    }
}
```

```output
10
Hello JVM
```

Compiling it and running `javap -c Calc` (the disassembler, covered in detail below) shows the bytecode of `add`:

```output
  int add(int, int);
    Code:
         0: iload_1
         1: iload_2
         2: iadd
         3: ireturn
```

The number on the left is the **byte offset** of each instruction inside the method. Slot 0 holds `this` (it is an instance method), so `a` is slot 1 and `b` is slot 2. Step by step, for `add(2, 3)`:

| Offset | Instruction | Operand stack after | Meaning |
|---|---|---|---|
| 0 | `iload_1` | `[2]` | push the `int` in local slot 1 (`a`) |
| 1 | `iload_2` | `[2, 3]` | push local slot 2 (`b`) |
| 2 | `iadd` | `[5]` | pop two ints, push their sum |
| 3 | `ireturn` | `[]` | pop an int and return it to the caller |

The letter at the start of an opcode names the type it works on: `i` for `int`, `l` for `long`, `f` for `float`, `d` for `double`, `a` for a reference (an object pointer). The JVM has separate instructions per type so that the verifier can check types without running the code — more on that later.

### Fields and why `total += x` is not atomic

```output
  void accumulate(int);
    Code:
         0: aload_0
         1: dup
         2: getfield      #7                  // Field total:I
         5: iload_1
         6: iadd
         7: putfield      #7                  // Field total:I
        10: return
```

`aload_0` pushes `this`. `dup` copies it, because we need the reference twice: once to read the field and once to write it. `getfield #7` pops one reference and pushes the field's value; `#7` is an index into the **constant pool**, which describes which field ("`Calc.total`, type `I`" — `I` means `int`). Then the method adds `x` and `putfield` writes the result back.

This is the clearest way to see why `total += x` (and `count++`) is a **read-modify-write** of three separate steps. Two threads can both execute `getfield` and read the same old value before either executes `putfield`, and one update is lost. Atomic classes and locks exist to close that gap.

### Loops are jumps

```output
  static int sumTo(int);
    Code:
         0: iconst_0
         1: istore_1
         2: iconst_1
         3: istore_2
         4: iload_2
         5: iload_0
         6: if_icmpgt     19
         9: iload_1
        10: iload_2
        11: iadd
        12: istore_1
        13: iinc          2, 1
        16: goto          4
        19: iload_1
        20: ireturn
```

The method is `static`, so there is no `this`: `n` is slot 0, `s` is slot 1 and `i` is slot 2. Bytecode has no `for` statement. `javac` turns the loop into a test and two jumps: at offset 6, `if_icmpgt 19` pops `i` and `n` and jumps to offset 19 if `i > n` (the loop condition inverted, because the jump means *leave the loop*). Otherwise the body runs, `iinc 2, 1` adds 1 to slot 2 directly without touching the stack, and `goto 4` returns to the test. Every `if`, `while`, `for`, `break` and ternary operator becomes this kind of conditional and unconditional jump.

### Method calls

The `main` method shows the five invoke instructions you need to know:

| Instruction | Used for |
|---|---|
| `invokestatic` | `static` methods, such as `sumTo(4)` |
| `invokevirtual` | ordinary instance methods on a class type, dispatched on the runtime class (`println`) |
| `invokeinterface` | instance methods called through an interface type (`list.add(x)` where `list` is a `List`) |
| `invokespecial` | constructors (`<init>`), `private` methods in older class files, and `super.method()` calls — no dynamic dispatch |
| `invokedynamic` | call sites whose target is decided at runtime by a bootstrap method: lambdas, string concatenation (Java 9+), `switch` pattern matching and records' `toString`/`equals`/`hashCode` |

In `main`, `"Hello " + name` compiles to `invokedynamic ... makeConcatWithConstants`. Before Java 9, `javac` emitted a `StringBuilder` chain instead. Moving the strategy behind `invokedynamic` means the JDK can improve concatenation without recompiling your class: the bytecode only says "concatenate these", and the runtime decides how.

> [!NOTE] Constructors in bytecode
> Even a class with no constructor has one in bytecode: `javac` generates `public Calc()` whose body is `aload_0; invokespecial Object."<init>":()V; return`. Static initialisers compile to a method named `<clinit>`.

## .class File Structure {#c2-class-file-format}

A **class file** is the binary file `javac` writes for each class or interface — including each nested, inner, local and anonymous class, which get names like `Outer$Inner.class` and `Outer$1.class`. Its layout is defined precisely in chapter 4 of the Java Virtual Machine Specification, so any compliant JVM can read any compliant file. All multi-byte numbers are stored big-endian.

In order, a class file contains:

| Section | Contents |
|---|---|
| `magic` | four bytes `0xCAFEBABE`, identifying the file as a class file |
| `minor_version`, `major_version` | the class file format version (Java 21 writes major 65) |
| `constant_pool` | a table of constants: strings, numbers, class names, field and method references |
| `access_flags` | `public`, `final`, `abstract`, `interface`, `enum`, `annotation`, … |
| `this_class`, `super_class` | constant-pool indexes naming this class and its superclass |
| `interfaces` | constant-pool indexes of the implemented interfaces |
| `fields` | each field's flags, name, descriptor and attributes |
| `methods` | each method's flags, name, descriptor and attributes |
| `attributes` | class-level extra data such as `SourceFile`, `InnerClasses`, `Record`, `PermittedSubclasses` |

You can see the first eight bytes yourself with a hex dump of the compiled `Calc.class`:

```bash
xxd -l 8 Calc.class
```

```output
00000000: cafe babe 0000 0041                      .......A
```

`cafe babe` is the magic number, `0000` is the minor version, and `0x41` is 65 — the major version for Java 21.

**Descriptors** are the compact type strings the class file uses everywhere. Primitive types are single letters (`I` int, `J` long, `Z` boolean, `B` byte, `C` char, `S` short, `F` float, `D` double, `V` void), objects are `L` + internal name + `;` (`Ljava/lang/String;`, with slashes instead of dots), and arrays are prefixed with `[`. A method descriptor lists parameters in parentheses followed by the return type: `sumTo` is `(I)I`, `main` is `([Ljava/lang/String;)V`. Generic type arguments are erased from descriptors; the generic information survives only in an optional `Signature` attribute used by reflection and compilers.

**Attributes** are named, length-prefixed blobs, which lets the format grow without breaking old readers — a JVM ignores attributes it does not recognise. The most important one is `Code`, attached to every non-abstract, non-native method. It holds:

- `max_stack` and `max_locals` — the operand stack depth and number of local slots the frame needs, so the JVM can allocate the frame up front;
- the bytecode array itself (a method's bytecode is limited to 65,535 bytes, which is why enormous generated methods fail to compile with "code too large");
- the **exception table** — rows of *start, end, handler, catch type*. A `try` block does not appear as an instruction. Instead, if an exception is thrown at an offset inside a row's range and matches its type, execution jumps to the handler offset. `finally` is compiled by copying its code onto every exit path (normal and exceptional); the old `jsr`/`ret` instructions for it are forbidden in class files version 51 (Java 7) and later;
- nested attributes such as `LineNumberTable` (maps offsets to source lines for stack traces), `LocalVariableTable` (variable names, present only with `javac -g`) and `StackMapTable` (used by the verifier, explained below).

The compiler also emits **synthetic** and **bridge** methods that you never wrote: a lambda's body becomes a private method named like `lambda$main$0`, and a class overriding a generic method gets a bridge method with the erased signature that forwards to the real one. They are visible with `javap -p`.

## Runtime Constant Pool {#c2-constant-pool}

The **constant pool** is a numbered table inside each class file that holds every constant the class refers to. Instructions do not contain names or strings directly; they contain a two-byte index into this table. `getfield #7` means "the field described by entry 7".

Here are the first entries for `Calc`, printed with `javap -v`:

```output
Constant pool:
   #1 = Methodref          #2.#3          // java/lang/Object."<init>":()V
   #2 = Class              #4             // java/lang/Object
   #3 = NameAndType        #5:#6          // "<init>":()V
   #4 = Utf8               java/lang/Object
   #5 = Utf8               <init>
   #6 = Utf8               ()V
   #7 = Fieldref           #8.#9          // Calc.total:I
   #8 = Class              #10            // Calc
   #9 = NameAndType        #11:#12        // total:I
  #10 = Utf8               Calc
  #11 = Utf8               total
  #12 = Utf8               I
```

Entries refer to other entries, building larger descriptions from small shared pieces. `#7` (`Fieldref`) points to a class (`#8`) and a name-and-type (`#9`); those point to raw `Utf8` strings. The string `I` or `java/lang/Object` is stored once and shared by every reference that needs it, which keeps class files small. Exact index numbers depend on the compiler and version, so do not rely on them.

The entry kinds you will meet most are `Utf8` (raw text), `Integer`/`Long`/`Float`/`Double` (numeric constants too large for an inline instruction), `String` (a string literal, pointing to a `Utf8`), `Class`, `Fieldref`, `Methodref`, `InterfaceMethodref`, `NameAndType`, and the `MethodHandle`, `MethodType` and `InvokeDynamic` entries that `invokedynamic` uses. Small integers do not need an entry: `iconst_0` to `iconst_5`, `bipush` and `sipush` carry them inside the instruction, while `ldc` loads anything bigger, or a string, from the pool — as `ldc #29 // String JVM` did in `main`.

The important idea is that these references are **symbolic**. `Calc.total:I` is just a name, not a memory address. When the JVM loads the class, it copies the file's constant pool into an in-memory structure called the **runtime constant pool**, stored per class in the method area (Metaspace in HotSpot; see [[c2-runtime-data-areas]]). The first time an instruction uses a symbolic reference, the JVM **resolves** it: it finds and loads the referenced class if needed, looks up the field or method, checks access rights, and caches the result (for example a field offset or a method pointer) so later executions are fast. HotSpot resolves lazily, at first use, which the specification permits.

This late binding has two consequences you will see in practice:

1. **Binary compatibility errors appear at runtime, not at compile time.** If you compiled against version 2 of a library that had a method `void send(String)`, but version 1 is on the runtime classpath, resolution of that `Methodref` fails with `NoSuchMethodError` the first time the call executes. `NoSuchFieldError`, `NoClassDefFoundError` and `IncompatibleClassChangeError` come from the same step.
2. **Compile-time constants are copied, not referenced.** A `static final` field of primitive or `String` type initialised with a constant expression (like `GREETING = "hi"`) is inlined into every class that reads it. If another class uses `Calc.GREETING` and you change it to `"hello"` and recompile only `Calc`, the other class still prints `"hi"` until it is recompiled.

String literals are resolved to `String` objects that are **interned**: every class's literal `"JVM"` resolves to the same object in the JVM-wide string table, which is why `"JVM" == "JVM"` is `true` across classes.

> [!MISTAKE] Confusing the two pools
> The constant pool is a section of the class file. The runtime constant pool is the per-class in-memory version the JVM builds from it at load time, with references resolved on demand. The string intern pool is a third, separate thing: one JVM-wide table of interned `String` objects on the heap.

## Bytecode Verification {#c2-bytecode-verifier}

**Bytecode verification** is the check the JVM performs on a class's bytecode during linking, before any of its code runs, to prove the code cannot break the JVM's safety rules. It exists because the JVM cannot trust that a class file came from a correct `javac`. Class files can be generated by other compilers, by bytecode libraries such as ASM or Byte Buddy, modified by agents at load time, or deliberately crafted. Without verification, a malicious or buggy file could treat an `int` as an object pointer and read arbitrary memory.

The verifier checks, among other things, that:

- every instruction gets operands of the right type — `iadd` really has two `int`s on the stack, and `getfield` gets a reference to an object of a compatible class;
- the operand stack never underflows and never exceeds `max_stack`, and local slots stay within `max_locals`;
- a local variable is not read before it is assigned;
- every jump lands on the start of an instruction inside the method, and execution cannot fall off the end of the code;
- at every point where two control paths meet (such as a loop head), the stack has the same depth and compatible types on both paths;
- objects are not used before their constructor (`<init>`) has run, and `final` and `private` rules and the class hierarchy are respected (a class cannot extend a `final` class).

Notice how this depends on the typed opcodes from earlier. Because `iload` loads an `int` and `aload` loads a reference, the verifier can simulate the method using *types* instead of values: it walks the bytecode tracking "slot 1 holds an int, the stack holds [int, int]" and rejects any instruction whose inputs do not match.

The hard part is branches. Doing that analysis by iterating over all paths until types stop changing (the old **type-inference verifier**) is slow. Since class file version 50 (Java 6), `javac` writes a **`StackMapTable`** attribute recording the expected types of locals and stack at each branch target. The newer **type-checking verifier** then needs a single linear pass: at each branch target it checks that the incoming state matches the recorded frame. For class files version 51 (Java 7) and later the `StackMapTable` is mandatory, and older class files still use the inference verifier.

A class that fails verification causes a `java.lang.VerifyError` (a subclass of `LinkageError`) when it is linked, with a message such as "Expecting a stackmap frame at branch target" or "Bad type on operand stack". In practice you see this when a bytecode-manipulating tool — a mocking framework, a Java agent, an old version of a weaving library — generates bad code, often because it does not support a new Java version. Upgrading the tool is usually the fix.

Classes loaded by the bootstrap class loader (the JDK's own classes) are not verified by default in HotSpot, because they are trusted. The old switches to turn verification off for application classes, `-Xverify:none` and `-noverify`, were deprecated in JDK 13. Disabling verification trades a small startup gain for the risk of crashing the JVM, and should not be used.

## Inspecting Bytecode with javap {#c2-javap}

`javap` is the class file disassembler shipped with the JDK, in the same `bin` directory as `javac`. It reads compiled classes — from a `.class` path, a class name on the classpath, or a jar via `-cp` — and prints their structure in readable text. It does not decompile to Java source; for that you would use a decompiler such as the one built into IntelliJ IDEA. `javap` shows what the JVM really sees.

With no options it prints the public and protected API:

```bash
javap Calc
```

```output
Compiled from "Calc.java"
public class Calc {
  static final java.lang.String GREETING;
  public Calc();
  int add(int, int);
  void accumulate(int);
  static int sumTo(int);
  public static void main(java.lang.String[]);
}
```

Package-private members appear here because `javap`'s default shows package, protected and public members; `private total` is hidden. The useful options are:

| Option | Shows |
|---|---|
| `-c` | the disassembled bytecode of each method |
| `-p` | private members too (and synthetic lambda methods) |
| `-v` | everything: version, flags, the full constant pool, `max_stack`, `max_locals`, exception tables, `StackMapTable`, line numbers |
| `-s` | internal type descriptors such as `(I)I` |
| `-l` | line-number and local-variable tables |
| `-constants` | values of `static final` constants |

`javap -v Calc` begins like this (the path, date and checksum lines vary):

```output
  Compiled from "Calc.java"
public class Calc
  minor version: 0
  major version: 65
  flags: (0x0021) ACC_PUBLIC, ACC_SUPER
  this_class: #8                          // Calc
  super_class: #2                         // java/lang/Object
  interfaces: 0, fields: 2, methods: 5, attributes: 3
```

Typical uses in day-to-day work:

- **Check which Java version a jar targets.** `javap -v -cp app.jar com.example.Main | grep major` — the fastest diagnosis for the version error in the next section.
- **See what syntax compiles to.** Lambdas (`invokedynamic` plus a private `lambda$` method), enhanced `for` over a list (an `Iterator` with `hasNext`/`next` calls), autoboxing (`Integer.valueOf`), string `switch` (a `hashCode` switch followed by `equals`), and `try`-with-resources (generated `close` calls and suppressed-exception handling).
- **Check binary compatibility.** Comparing `javap -s` output of two library versions shows whether a method's descriptor changed.

Remember that the bytecode is a starting point for the JIT, not the code that finally runs. Counting instructions in `javap` output does not predict performance; measure with a benchmark harness instead.

## Class Version & UnsupportedClassVersionError {#c2-class-version}

Every class file records the **class file version**, a `major.minor` pair in its header, which says which version of the class file format it uses. Each Java release that changes the format increments the major version. The JVM uses it to decide whether it understands the file and which rules apply (for example whether a `StackMapTable` is required).

| Java release | Major version |
|---|---|
| Java 8 | 52 |
| Java 11 | 55 |
| Java 17 | 61 |
| Java 21 | 65 |
| Java 25 | 69 |

The rule is: major version = Java feature release + 44, for Java 5 onwards. The minor version is normally 0; the value `0xFFFF` (65535) marks a class compiled with preview features enabled (`--enable-preview`), which runs only on exactly the same Java release with preview enabled. You can ask a running JVM which version it supports through the `java.class.version` system property:

```java title="Probe.java"
public class Probe {
    public static void main(String[] args) {
        // Highest class file version this JVM accepts, e.g. 65.0 on Java 21.
        System.out.println(System.getProperty("java.class.version"));
    }
}
```

```output
65.0
```

That output is for a Java 21 runtime; a newer JVM prints a higher number.

JVMs are **backward compatible**: a Java 21 JVM runs class files from Java 8 or even 1.2. They are not forward compatible: a JVM refuses any class whose major version is higher than it supports, because the file may use instructions, constant-pool kinds or attributes it does not know. The refusal is `java.lang.UnsupportedClassVersionError`, thrown when the class is loaded. Compiling `Hello.java` for Java 21 and running it on a Java 17 runtime gives:

```output
Error: LinkageError occurred while loading main class Hello
	java.lang.UnsupportedClassVersionError: Hello has been compiled by a more recent version of the Java Runtime (class file version 65.0), this version of the Java Runtime only recognizes class file versions up to 61.0
```

Read it as "the class needs 65 (Java 21), this runtime only goes up to 61 (Java 17)". There are two fixes:

1. **Run on a newer JVM.** Check what `java -version` reports in the failing environment — often a different `JAVA_HOME`, an old Docker base image, or a build server's default JDK.
2. **Compile for the older target.** Use `javac --release 17` (or `<maven.compiler.release>17</maven.compiler.release>` in Maven, `options.release = 17` or a toolchain in Gradle). `--release N` emits version-N class files *and* compiles against the Java N API, so using a method that only exists in Java 21 is a compile error. The older `-source 17 -target 17` pair sets only the language level and file version; it still compiles against the newer JDK's library, so code can compile but fail at runtime with `NoSuchMethodError`. Prefer `--release`.

A frequent trap is a **dependency** compiled for a newer Java than the application runs on. Your own classes are fine, but one library class has version 65, and the error appears only when that class is first loaded — possibly long after startup. `javap -v` on the class named in the message shows its major version.

## How it all fits together

```mermaid title="From source to execution"
flowchart LR
  A["Calc.java"] --> B["javac"]
  B --> C["Calc.class: header, constant pool, methods"]
  C --> D["Class loader reads bytes"]
  D --> E{"Version supported?"}
  E -- "no" --> X["UnsupportedClassVersionError"]
  E -- "yes" --> F["Verifier checks types and jumps"]
  F -- "fails" --> Y["VerifyError"]
  F -- "passes" --> G["Interpreter / JIT executes"]
  G --> H["Symbolic refs resolved on first use"]
```

Loading, linking and initialisation are taught in [[c2-class-loading]]; the interpreter and JIT in [[c2-jvm-architecture]].

## In real systems

Bytecode is a working tool, not only theory. **Java agents** such as OpenTelemetry's auto-instrumentation and Application Performance Monitoring (APM) tools rewrite methods as classes load, inserting timing calls around them. **Frameworks** generate classes at runtime: Spring creates proxy subclasses for `@Transactional` beans, Hibernate creates lazy-loading proxies, and Mockito generates mock classes, using libraries such as Byte Buddy and ASM. Since JDK 24 the JDK also ships a standard Class-File API (`java.lang.classfile`) for reading and writing class files. **Build checks** compare class file versions and descriptors to catch binary-incompatible library upgrades. All of them depend on the format, constant pool and verification rules in this lesson.

## Trade-offs and alternatives

The bytecode layer buys portability, a verifiable safety boundary, a stable target for many languages, and the ability of the JIT to optimise using runtime profile information that an ahead-of-time compiler does not have. The costs are startup time (loading, verifying and interpreting before the JIT warms up) and memory for class metadata. Bytecode also decompiles to readable source easily, which matters for client-side code that contains secrets.

The main alternative on the JVM is **ahead-of-time native compilation** with GraalVM Native Image, which compiles bytecode into a standalone executable at build time. It starts in milliseconds and uses less memory, but gives up dynamic class loading without configuration and some peak performance. Android uses a different format again: `.class` files are converted to DEX bytecode for its register-based runtime.

## Common mistakes

- **Thinking bytecode is machine code.** It is instructions for a virtual machine; the CPU never executes it directly. The JIT produces machine code later, at runtime.
- **Assuming `javac` optimises.** `javac` does little optimisation beyond constant folding; it leaves optimisation to the JIT. Unoptimised-looking bytecode is normal.
- **Using `-source`/`-target` instead of `--release`.** This can produce class files that load on the old JVM but call methods that do not exist there.
- **Expecting a changed constant to take effect without recompiling its users.** Compile-time constants are inlined; rebuild everything that uses them.
- **Reading `NoSuchMethodError` as a code bug.** It almost always means the runtime classpath has a different library version from the one you compiled against. Check the dependency tree.

## Interview perspective

**"How is Java platform-independent if it is compiled?"** Explain that `javac` compiles to bytecode for the JVM, not to native code, and each platform's JVM interprets or JIT-compiles it. Strong answers add that the class file format and verification rules are specified, so the contract is precise.

**"What is the difference between `invokevirtual`, `invokeinterface`, `invokespecial` and `invokestatic`?"** Virtual dispatch on a class type, dispatch through an interface type (the implementing class may be anywhere in the hierarchy, so the lookup differs), non-virtual calls for constructors, `super` calls and (in older files) private methods, and static calls with no receiver. Follow-up: `invokedynamic` links the call site at runtime through a bootstrap method; lambdas and string concatenation use it.

**"What does the verifier do, and what is `StackMapTable` for?"** It proves type safety and structural correctness before execution; stack map frames at branch targets turn a fixpoint analysis into a single linear check.

**"You get `UnsupportedClassVersionError`. What do you do?"** Read the two versions in the message, map them to Java releases (subtract 44), then either upgrade the runtime or compile with `--release`, and check dependencies with `javap -v`.

## Practice

1. Compile `Calc.java` and run `javap -c -p`. Add a method `long twice(long x) { return x * 2; }` and predict the instructions before checking (`lload_1`, `ldc2_w`, `lmul`, `lreturn`) and why `x` uses slots 1 and 2.
2. Write a class with a lambda `Runnable r = () -> System.out.println("hi");` and find the `invokedynamic` instruction and the synthetic method with `javap -c -p`.
3. Write a method with `try { ... } catch (IllegalStateException e) { ... } finally { ... }` and read its exception table in `javap -v`. Count how many copies of the `finally` code exist.
4. Compile a class with `--release 11`, then with `--release 21`, and compare the `major version` line.

```quiz
Q: In an instance method `int add(int a, int b)`, why does the bytecode load `a` with `iload_1` instead of `iload_0`?
- [ ] Local slots are numbered from 1
- [x] Slot 0 holds `this`, so the parameters start at slot 1
- [ ] Slot 0 is reserved for the return value
> For instance methods the JVM passes the receiver in local slot 0. Static methods have no `this`, so their first parameter is slot 0. There is no slot for the return value; results go on the operand stack.
```

```quiz
Q: A service compiled against library v2 runs with library v1 on the classpath and throws `NoSuchMethodError` on one call. When is that error raised?
- [ ] At compile time
- [ ] When the JVM starts
- [x] When the call's symbolic method reference is first resolved at runtime
> Method references in the constant pool are symbolic and resolved lazily on first use. That is why code compiled against a different library version can start normally and fail only when the missing method is first called.
```

```quiz
Q: A class built with Java 21 fails on a server with "only recognizes class file versions up to 55.0". Which runtime is the server using?
- [ ] Java 8
- [x] Java 11
- [ ] Java 17
> Major version minus 44 gives the Java release: 55 − 44 = 11. Java 8 is 52 and Java 17 is 61. Fix it by running Java 21 there or compiling with `--release 11` if the code allows.
```

```quiz
Q: Why does the JVM verify bytecode instead of trusting that `javac` produced it?
- [ ] Verification makes the code faster
- [x] Class files can come from other compilers, tools or attackers, and invalid bytecode could break memory safety
- [ ] `javac` does not check types
> `javac` does check types, but the JVM cannot know a class file came from `javac`. Bytecode libraries, agents and hand-crafted files are all possible, so the verifier proves type and structural safety at link time. It costs a little startup time rather than saving any.
```

## Quick revision {#quick-revision}

- Bytecode: one-byte opcodes for the JVM's stack machine, stored in `.class` files; portable across platforms.
- Frame = local variable array (slot 0 = `this` for instance methods; `long`/`double` take 2 slots) + operand stack.
- Typed opcodes: `i`, `l`, `f`, `d`, `a` prefixes. Loops and `if` become `if_*` and `goto` jumps.
- `x += y` on a field = `getfield`, add, `putfield`: not atomic.
- Invokes: `invokestatic`, `invokevirtual`, `invokeinterface`, `invokespecial` (ctors, `super`), `invokedynamic` (lambdas, string concat since Java 9).
- Class file: `0xCAFEBABE`, minor/major version, constant pool, flags, this/super, interfaces, fields, methods, attributes. `Code` holds bytecode, `max_stack`, `max_locals`, exception table, `StackMapTable`.
- Descriptors: `(I)I`, `Ljava/lang/String;`, `[I`, `V`. Generics erased.
- Constant pool: symbolic refs; runtime constant pool per class in Metaspace; resolved lazily → `NoSuchMethodError` etc. at runtime. Compile-time constants are inlined.
- Verifier: type safety, stack bounds, valid jumps, init before use. `StackMapTable` mandatory from version 51. Failure → `VerifyError`.
- `javap -c` bytecode, `-p` private, `-v` everything, `-s` descriptors.
- Major = Java release + 44 (8→52, 11→55, 17→61, 21→65). Newer class on older JVM → `UnsupportedClassVersionError`. Fix: newer runtime or `--release N`.

## Key takeaways {#key-takeaways}

- `javac` produces bytecode for a virtual stack machine; the JVM interprets and JIT-compiles it on each platform.
- Reading a method's bytecode means tracking the operand stack and local slots instruction by instruction.
- Class files reference everything through a constant pool of symbolic names, resolved at runtime, which is why library mismatches fail at runtime.
- The verifier proves bytecode safe before it runs; `StackMapTable` makes that a fast single pass.
- `javap` is the tool for seeing what the JVM really runs, including class file versions.
- `UnsupportedClassVersionError` means a class targets a newer Java than the runtime; compile with `--release` or upgrade the runtime.
