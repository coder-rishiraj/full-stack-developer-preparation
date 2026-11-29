---
summary: The Java Native Interface (JNI) lets Java code call functions written in C or C++ and lets native code call back into the JVM. You will learn how a native method is declared, compiled and linked, where its frames live, what can go wrong, and when the newer Foreign Function & Memory API is the better choice.
difficulty: advanced
minutes: 35
objectives:
  - Explain why Java needs a native interface and where the JDK itself uses it
  - Implement a native method end to end, from the Java declaration to a loaded shared library
  - Describe the native method stack and how native frames relate to Java frames
  - Diagnose UnsatisfiedLinkError and recognise the safety risks of native code
  - Compare JNI with the Foreign Function & Memory API
---

## Introduction

Java code runs inside the JVM's safe world: verified bytecode, bounds-checked arrays, garbage-collected memory. But some work can only be done outside it. Reading a file or opening a socket ultimately means calling the operating system. Some libraries exist only in C — a hardware driver, a compression codec, a decades-old numerical library. Something has to cross the boundary.

The **Java Native Interface (JNI)** is the standard bridge, available since Java 1.1. It defines how a Java method marked `native` is connected to a C or C++ function, how arguments and return values are converted between the two worlds, and an API (a table of functions) that native code uses to create Java objects, call Java methods, throw exceptions and talk to the garbage collector.

You use JNI every day without writing any: `FileInputStream.read`, socket I/O, `System.currentTimeMillis` and `Object.hashCode` are all native methods inside the JDK. Libraries such as Netty's native transports, SQLite drivers and RocksDB also ship JNI code. Writing JNI yourself is rare and risky, which is exactly why it is worth understanding.

## Before you start

- **JVM architecture** — the execution engine and the per-thread runtime data areas. See [[c2-jvm-architecture]].
- **Class loading** — native libraries are tied to the class loader that loaded them. See [[c2-class-loading]].
- Reading simple C (functions, pointers, `#include`) helps for the worked example.

## How JNI connects a Java method to C

A JNI call has four parts.

1. **Declare** a method with the `native` modifier and no body. This tells the compiler and JVM the implementation lives elsewhere.
2. **Generate a header.** `javac -h <dir>` writes a C header with the exact function signature the JVM will look for. (The old `javah` tool was removed in JDK 10.)
3. **Implement and compile** the function in C or C++ into a shared library: `libname.so` on Linux, `libname.dylib` on macOS, `name.dll` on Windows.
4. **Load the library** at runtime with `System.loadLibrary("name")`, which searches the directories in the `java.library.path` system property, or `System.load("/absolute/path/libname.so")`.

When the native method is first called, the JVM **links** it: it looks up a symbol named by a fixed rule — `Java_`, the fully qualified class name with `_` for dots, `_`, then the method name, as in `Java_NativeDemo_add` — in the libraries loaded by that class's loader. Native code can instead register functions explicitly with `RegisterNatives`, usually from the `JNI_OnLoad` function that runs when the library loads.

Every JNI function receives two extra leading parameters. `JNIEnv *env` is a pointer to the JNI function table, valid only on the current thread. The second is `jobject this` for an instance method or `jclass` for a static one. Java types map to C types: `int` → `jint`, `long` → `jlong`, `boolean` → `jboolean`, references → `jobject`, `jstring`, `jintArray` and so on.

## Worked example

The Java side declares the native method and loads the library:

```java title="NativeDemo.java"
public class NativeDemo {
    // Implemented in C; the JVM looks for Java_NativeDemo_add in a loaded library.
    private static native int add(int a, int b);

    public static void main(String[] args) {
        try {
            System.loadLibrary("nativedemo");
        } catch (UnsatisfiedLinkError e) {
            System.out.println("load failed: " + e.getClass().getSimpleName());
        }
        try {
            System.out.println(add(2, 3));
        } catch (UnsatisfiedLinkError e) {
            System.out.println("call failed: " + e.getMessage());
        }
    }
}
```

If the library is not on `java.library.path` — which is the case in this page's browser runner, where native code cannot be loaded — both steps fail, and the program prints:

```output
load failed: UnsatisfiedLinkError
call failed: 'int NativeDemo.add(int, int)'
```

The first error comes from `loadLibrary` not finding `libnativedemo`. The second comes from the JVM failing to link `add` the first time it is called: compiling `NativeDemo` succeeded, because the compiler only needs the declaration, so a missing implementation is found only at runtime.

Running `javac -h . NativeDemo.java` generates `NativeDemo.h`, whose key line is:

```c title="NativeDemo.h (excerpt)"
JNIEXPORT jint JNICALL Java_NativeDemo_add
  (JNIEnv *, jclass, jint, jint);
```

The implementation includes that header:

```c title="nativedemo.c"
#include "NativeDemo.h"

JNIEXPORT jint JNICALL Java_NativeDemo_add(JNIEnv *env, jclass cls, jint a, jint b) {
    return a + b;
}
```

On macOS it was compiled and run like this (on Linux use `-fPIC`, `include/linux` and `libnativedemo.so`):

```bash
clang -shared -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/darwin" \
  -o libnativedemo.dylib nativedemo.c
java -Djava.library.path=. NativeDemo
```

```output
5
```

On JDK 24 and later the JVM also prints a warning that a restricted method (`System.loadLibrary`) was called, because of JEP 472, which prepares to restrict native access by default. Adding `--enable-native-access=ALL-UNNAMED` (or the module's name) to the `java` command silences it. Java 21 prints no such warning.

## Native Method Stack {#c2-native-method-stack}

The **native method stack** is the per-thread memory area that holds the call frames of native code — C or C++ functions called through JNI — in the same way the JVM stack holds frames of Java methods. The JVM specification lists it as a separate runtime data area and lets each implementation decide how to provide it, including not providing one at all if the JVM cannot run native methods.

In HotSpot, there is no separate structure: each Java thread is an operating-system thread, and its **one native thread stack** holds both kinds of frames, interleaved. When `main` calls `add`, the stack holds `main`'s Java frame, then a small transition frame the JVM creates to switch from Java to native conventions, then the C function's frame. If the C code calls back into Java with `env->CallVoidMethod`, a Java frame is pushed on top again. This is why a thread dump or crash log for a thread inside native code can show Java and native frames mixed in one stack trace.

```mermaid title="One HotSpot thread stack during a JNI call"
flowchart TB
  A["C callback target: Java frame (optional)"] --> B["Java_NativeDemo_add: native C frame"]
  B --> C["JVM transition frame"]
  C --> D["NativeDemo.main: Java frame"]
```

The top box is the most recent frame.

Some consequences follow from this design:

- **Stack size applies to both.** `-Xss` sets the thread's stack size, and deep recursion or large local arrays in C consume it just as Java frames do. The specification allows overflow of the native stack to raise `StackOverflowError`; HotSpot reserves guard pages so that overflow in Java code becomes that error, but overflow in native code can crash the whole process instead.
- **Thread state changes.** While a thread runs native code its PC register is undefined and HotSpot marks it as "in native". The garbage collector does not need to stop it at a safepoint, since native code cannot touch Java objects directly — only through JNI functions, which check for safepoints. A thread blocked for a long time in native code therefore does not delay GC.
- **Errors are native errors.** A segmentation fault in a native frame is not a Java exception that can be caught; it kills the JVM and produces an `hs_err_pid<pid>.log` file whose stack section shows native frames marked `C` and Java frames marked `J` or `j`.

Native code also allocates memory outside the heap — `malloc` in C, which the garbage collector neither sees nor frees. Leaks there show up as growing process memory with a stable heap; see [[c2-native-memory-leaks]].

## Safety, performance and common mistakes

Native code runs without the JVM's protections. An out-of-bounds write corrupts memory silently, a bad pointer crashes the process, and the verifier never sees C code. A few rules prevent most JNI bugs:

- **Check for pending exceptions.** JNI calls that run Java code can leave an exception pending; native code must check with `ExceptionCheck` and return promptly. Calling most JNI functions with an exception pending is undefined behaviour.
- **Do not keep local references.** References received as parameters or created during the call are **local references**, valid only until the native method returns. To keep an object across calls, create a **global reference** with `NewGlobalRef` and delete it later, or it leaks and its object can never be collected.
- **Do not share `JNIEnv` between threads.** It is per thread. A native thread that wants to call Java must attach with `AttachCurrentThread`.
- **Release array and string access.** `GetIntArrayElements` and `GetStringUTFChars` may copy data; every call needs a matching `Release...` call.
- **Load libraries once per class loader.** A native library can be loaded by only one class loader at a time; loading it from a second loader (for example after a redeploy) throws `UnsatisfiedLinkError`.

Use `-Xcheck:jni` during development: it makes the JVM validate JNI arguments and report misuse instead of crashing later. Crossing the boundary also costs time — argument conversion, thread state transitions and lost inlining — so calling a tiny native function in a tight loop is often slower than pure Java. Native code is worth it for large units of work or capabilities Java lacks.

## JNI versus the Foreign Function & Memory API

Java 22 finalised the **Foreign Function & Memory (FFM) API** (`java.lang.foreign`, JEP 454), the modern replacement for most JNI use. With FFM you call an existing C function from pure Java: you describe its signature, look it up with a `Linker`, and invoke it through a `MethodHandle`. No C glue code, no header generation, no extra shared library to build. Off-heap memory is managed through `MemorySegment` and `Arena`, with bounds checks and deterministic freeing. The `jextract` tool can generate bindings from C headers.

| | JNI | FFM API |
|---|---|---|
| Available | Java 1.1+ | final in Java 22 (preview in 19–21) |
| Glue code | C/C++ wrapper per method | none; written in Java |
| Memory safety | none | bounds and lifetime checks on segments |
| Typical use today | existing libraries, the JDK itself | new native integrations |

On Java 21, FFM is still a preview API and needs `--enable-preview`. Existing JNI libraries will keep working, but new code on Java 22 or later should usually prefer FFM.

## Interview perspective

**"What is JNI and when would you use it?"** A bridge for calling native C/C++ code from Java and back; used for OS access, existing native libraries and hardware. A strong answer adds the costs (crashes, portability, build complexity) and mentions FFM as the modern alternative.

**"What is the native method stack?"** The per-thread area for native frames; in HotSpot the same OS thread stack is shared by Java and native frames, so `-Xss` covers both.

**"What causes `UnsatisfiedLinkError`?"** A library not found on `java.library.path`, a missing or misnamed `Java_...` symbol, a library built for the wrong architecture, or a library already loaded by another class loader.

## Practice

1. Build the worked example on your machine. Then rename the C function to `Java_NativeDemo_sum` and observe the error when `add` is called.
2. Add a native method that receives a `String` and returns its length, using `GetStringUTFLength`.
3. Rewrite the `add` call (or a call to the C library's `strlen`) using the FFM API on Java 22 or later.

```quiz
Q: `NativeDemo` compiles, but calling `add` throws `UnsatisfiedLinkError`. Why did the compiler not catch it?
- [ ] The compiler does not check `native` methods' parameter types
- [x] A `native` method has no body, so the implementation is looked up only when the JVM links the method at runtime
- [ ] JNI methods are verified only by the bytecode verifier
> The declaration is all `javac` needs. The JVM searches the loaded native libraries for the `Java_NativeDemo_add` symbol at the first call, so a missing library or misnamed function shows up only then.
```

```quiz
Q: In HotSpot, where do the frames of a C function called through JNI live?
- [ ] On the Java heap
- [ ] In a stack shared by all threads
- [x] On the calling thread's native stack, together with its Java frames
> HotSpot threads are OS threads with one stack each; Java frames and native frames are interleaved on it. That is why `-Xss` limits both and why crash logs show mixed frames.
```

## Quick revision {#quick-revision}

- JNI: bridge between Java and C/C++ since Java 1.1; the JDK's own I/O uses it.
- Steps: `native` method → `javac -h` header → C implementation in shared library → `System.loadLibrary` (searches `java.library.path`) or `System.load`.
- Symbol name `Java_<class>_<method>`, or `RegisterNatives` in `JNI_OnLoad`. Params `JNIEnv*` + `jobject`/`jclass`.
- Native method stack: per-thread area for native frames; in HotSpot the same OS thread stack as Java frames; `-Xss` covers both.
- Native crashes kill the JVM (`hs_err_pid` log); native `malloc` is invisible to GC.
- Rules: check exceptions, local vs global refs, `JNIEnv` per thread, release arrays/strings, one class loader per library; `-Xcheck:jni`.
- `UnsatisfiedLinkError`: library missing, wrong symbol, wrong architecture, loaded by another loader.
- FFM API (`java.lang.foreign`), final in Java 22: call C from pure Java, safer memory. JDK 24+ warns on native access unless `--enable-native-access`.

## Key takeaways {#key-takeaways}

- JNI lets Java call native code and native code call Java, at the cost of the JVM's safety guarantees.
- A native method is linked by symbol name when first called, so missing libraries surface at runtime as `UnsatisfiedLinkError`.
- Native frames live on the thread's native stack; in HotSpot that stack also holds the thread's Java frames.
- Bugs in native code crash the process and leak memory the GC cannot see, so keep native code small and checked.
- For new integrations on Java 22 and later, prefer the Foreign Function & Memory API.
