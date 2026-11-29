---
summary: Java serialization turns a live object graph into a stream of bytes and rebuilds it later, possibly in another JVM. You will learn how Serializable, transient and serialVersionUID control that process, what happens inside ObjectInputStream, and why modern systems usually prefer JSON or Protocol Buffers — and treat native deserialization of untrusted data as a security risk.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what serialization and deserialization do to an object graph, including shared references
  - Use Serializable and transient correctly and predict which fields survive a round trip
  - Explain how serialVersionUID decides compatibility and why it should be declared explicitly
  - Customise serialization with writeObject, readObject and readResolve, and validate data on the way in
  - Compare Java serialization with JSON and binary formats, and explain its security risks
---

## Introduction

An object in a running JVM is a block of memory full of field values and references to other objects. It exists only while that JVM runs. Sometimes you need it to outlive the process or travel to another one: saving a game's state to disk, caching a session in Redis, sending a request to another service, or putting a message on a queue. For any of these the object must become a flat sequence of bytes, and later the bytes must become an equivalent object again.

Turning an object into bytes is **serialization**; turning the bytes back into an object is **deserialization**. Java has had a built-in mechanism for this since Java 1.1: implement the marker interface `java.io.Serializable`, hand the object to an `ObjectOutputStream`, and the JVM writes every field — following references to other objects — into a binary format. `ObjectInputStream` reads it back.

The mechanism is convenient, but it has sharp edges: fields you did not mean to save, class changes that make old data unreadable, and a long history of security vulnerabilities. This lesson covers how it works, the two controls you use most — `transient` and `serialVersionUID` — and when to choose a different format altogether.

## Before you start

- **Byte streams** — `ObjectOutputStream` is a decorator over any `OutputStream`. See [[c1-io-files]] and [[c1-byte-char-streams]].
- **Interfaces and inheritance** — `Serializable` is an interface, and the rules for superclasses matter. See [[c1-interfaces]] and [[c1-inheritance]].
- **Reference types** — the difference between an object and a reference to it, and `==` vs `equals`. See [[c1-reference-types]] and [[c1-equals]].
- **Records and enums** (for the special cases) — see [[c1-records]] and [[c1-enums]].

## The intuition

Think of moving house with flat-pack furniture. You take a wardrobe apart, label every piece and write instructions; at the new house someone follows the instructions and reassembles it. The result is a different physical wardrobe built to the same design. Serialization works the same way: the deserialized object is a **new object** with the same state, not the original. Code that holds a reference to the original will not see it change.

The instructions also include the design's name and a version number. If the factory changed the design in between — a shelf removed, a door added — the person reassembling needs to know whether the old instructions still fit. In Java, that version number is the `serialVersionUID`.

The analogy stops at one point: some pieces are deliberately left behind. A wardrobe does not contain a password or an open database connection, but objects do. Marking a field `transient` tells Java "do not pack this".

## How a round trip works

The program below serializes a `User` to a byte array and reads it back. It is a single file, so the classes are nested; in real code they would be top-level.

```java title="SerialBasics.java"
import java.io.*;

public class SerialBasics {
    static class Address implements Serializable {
        private static final long serialVersionUID = 1L;
        String city;
        Address(String city) { this.city = city; }
    }

    static class User implements Serializable {
        private static final long serialVersionUID = 1L;
        static int instances = 0;          // static: belongs to the class, never written
        String name;
        transient String password;         // transient: skipped on purpose
        transient int loginCount = 7;      // initializer does NOT run on deserialization
        Address home;
        Address work;
        User(String name, String password, Address home, Address work) {
            this.name = name; this.password = password;
            this.home = home; this.work = work;
            instances++;
            System.out.println("constructor ran for " + name);
        }
    }

    static byte[] toBytes(Object o) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(o);
        }
        return bytes.toByteArray();
    }

    static Object fromBytes(byte[] b) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(b))) {
            return in.readObject();
        }
    }

    public static void main(String[] args) throws Exception {
        Address shared = new Address("Pune");
        User u = new User("asha", "s3cret", shared, shared);
        byte[] b = toBytes(u);
        System.out.println("serialized size: " + b.length + " bytes");

        User copy = (User) fromBytes(b);
        System.out.println("name=" + copy.name + " password=" + copy.password
                + " loginCount=" + copy.loginCount);
        System.out.println("same object? " + (copy == u));
        System.out.println("home == work in copy? " + (copy.home == copy.work));
        System.out.println("instances=" + User.instances);
    }
}
```

```output
constructor ran for asha
serialized size: 178 bytes
name=asha password=null loginCount=0
same object? false
home == work in copy? true
instances=1
```

Read the output line by line, because each one shows a rule.

1. **The constructor ran once**, for the original. Deserialization creates the copy without calling `User`'s constructor, which is why `instances` is still 1 and why the field initializer `loginCount = 7` did not run.
2. **The size is 178 bytes** for two short strings. The stream also carries class names, field names and types, and a version number for each class — Java serialization is self-describing and verbose. (The exact count depends on class and field names.)
3. **Transient fields come back as defaults**: `null` for references, `0` for numbers, `false` for booleans.
4. **The copy is a new object**, so `copy == u` is false.
5. **Shared references are preserved.** `home` and `work` pointed to the same `Address`, and in the copy they still point to one (new) `Address`. The stream writes each object once and uses a back-reference ("same as object #3") for repeats. This also lets cyclic graphs, such as a doubly linked list, serialize without looping forever.
6. **Static fields are not serialized.** They belong to the class, not the instance.

`writeObject` and `readObject` are where `IOException` and `ClassNotFoundException` come from. The second happens when the reading JVM does not have the class on its classpath — the stream contains the class *name*, never its code.

## transient & Serializable {#c1-transient}

`Serializable` is a **marker interface**: it has no methods, and implementing it only tells the JVM that instances of the class may be serialized. `transient` is a field modifier that excludes a field from default serialization, so it is restored with its type's default value (`null`, `0`, `false`). Together they decide which state is saved: a class must opt in with `Serializable`, and within it, every non-static, non-transient field is written.

### Why opt-in?

Serialization is opt-in because it exposes a class's private fields as a permanent external format, bypasses constructors, and creates objects without the class's own checks. Making a class serializable is a commitment the author should make deliberately. If `ObjectOutputStream` meets an object whose class does not implement `Serializable`, it throws `NotSerializableException` — and that applies to every object reachable through non-transient fields, not only the top one.

```java title="NotSerial.java"
import java.io.*;

public class NotSerial {
    static class Logger { }                        // does not implement Serializable
    static class Order implements Serializable {
        String id = "A-17";
        Logger log = new Logger();
    }

    public static void main(String[] args) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(new ByteArrayOutputStream())) {
            out.writeObject(new Order());
        } catch (NotSerializableException e) {
            System.out.println("NotSerializableException: " + e.getMessage());
        }
    }
}
```

```output
NotSerializableException: NotSerial$Logger
```

`Order` is serializable, but its `log` field refers to a `Logger` that is not. The fix depends on what the field means. If the logger is infrastructure that can be recreated, mark it `transient` and rebuild it after reading (shown below). If it is real data, make its class `Serializable` too.

### When to use transient

Use `transient` for three kinds of field:

- **Secrets** — passwords, tokens, keys. Serialized bytes end up in files, caches and logs. Note that `transient` only keeps a field out of the stream; it is not encryption.
- **Resources tied to this JVM** — threads, sockets, open streams, database connections. They are meaningless in another process, and their classes are not serializable.
- **Derived or cached data** — a computed hash, a lookup cache — which is cheaper to rebuild than to store.

A transient field comes back as `null` or `0`, so code that uses it must either tolerate that or restore it. Field initializers and constructors of the serializable class do not run on deserialization, so writing `transient List<String> cache = new ArrayList<>();` does not help: `cache` is still `null` in the copy. Restore it in a `readObject` method:

```java title="Restoring a transient field (fragment from CustomSerial.java below)"
private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
    in.defaultReadObject();             // read the normal fields first
    cache = new StringBuilder();        // then rebuild what was not saved
}
```

### Inheritance: the non-serializable parent rule

What if a serializable class extends a class that is not serializable? Java does not save the parent's fields. When reading, it creates the object by running the **no-argument constructor of the nearest non-serializable superclass**, then fills in the serializable fields from the stream.

```java title="ParentDemo.java"
import java.io.*;

public class ParentDemo {
    static class Entity {                      // NOT Serializable
        long id;
        Entity() { System.out.println("Entity() no-arg constructor ran"); }
    }
    static class Product extends Entity implements Serializable {
        String title;
        Product(long id, String title) { this.id = id; this.title = title; }
    }

    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(new Product(42, "Lamp"));
        }
        System.out.println("--- reading back");
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            Product p = (Product) in.readObject();
            System.out.println("id=" + p.id + " title=" + p.title);
        }
    }
}
```

```output
Entity() no-arg constructor ran
--- reading back
Entity() no-arg constructor ran
id=0 title=Lamp
```

The first line comes from creating the original. After reading, `Entity()` runs again and `id` is `0`: the parent's state was silently lost. If the non-serializable parent has no accessible no-argument constructor, deserialization fails with `InvalidClassException` ("no valid constructor"). If a parent *is* serializable, its subclasses are serializable automatically, because they inherit the interface.

### Customising the format

A class can take control by declaring these exact private methods, which `ObjectOutputStream` and `ObjectInputStream` find by reflection:

- `private void writeObject(ObjectOutputStream out)` — usually calls `out.defaultWriteObject()` and then writes extra data.
- `private void readObject(ObjectInputStream in)` — reads in the same order, restores transient fields, and **validates** the result.
- `private Object readResolve()` — replaces the freshly deserialized object with another one; the classic use is preserving a singleton.

```java title="CustomSerial.java"
import java.io.*;

public class CustomSerial {
    static class Session implements Serializable {
        private static final long serialVersionUID = 1L;
        final String user;
        transient StringBuilder cache = new StringBuilder();   // cheap to rebuild
        Session(String user) { this.user = user; }

        private void writeObject(ObjectOutputStream out) throws IOException {
            out.defaultWriteObject();               // writes the non-transient fields
            out.writeInt(2);                        // extra data: a format version
        }
        private void readObject(ObjectInputStream in)
                throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            int version = in.readInt();
            cache = new StringBuilder();            // restore the transient field
            System.out.println("readObject: format v" + version);
        }
    }

    enum Mode { ON }                                 // enums keep identity for free

    static final class Config implements Serializable {
        private static final long serialVersionUID = 1L;
        static final Config INSTANCE = new Config();
        private Config() { }
        private Object readResolve() { return INSTANCE; }   // replace the fresh copy
    }

    record Range(int lo, int hi) implements Serializable {
        Range {
            if (lo > hi) throw new IllegalArgumentException("lo > hi");
        }
    }

    static Object roundTrip(Object o) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(o); }
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();
        }
    }

    public static void main(String[] args) throws Exception {
        Session s = (Session) roundTrip(new Session("asha"));
        System.out.println("user=" + s.user + " cache restored? " + (s.cache != null));
        System.out.println("enum same? " + (roundTrip(Mode.ON) == Mode.ON));
        System.out.println("singleton same? " + (roundTrip(Config.INSTANCE) == Config.INSTANCE));
        System.out.println("record: " + roundTrip(new Range(1, 5)));
    }
}
```

```output
readObject: format v2
user=asha cache restored? true
enum same? true
singleton same? true
record: Range[lo=1, hi=5]
```

Three special cases appear here. **Enums** are serialized by name and resolved to the existing constant, so identity is preserved without any code. A **singleton** class would normally produce a second instance on deserialization; `readResolve` returns the real `INSTANCE` instead and the copy is discarded. **Records** (Java 16) are deserialized through their canonical constructor, so the compact constructor's check runs on incoming data; a stream claiming `lo=9, hi=1` is rejected. That makes records the safest shape for serializable data. Ordinary classes get no such check: `readObject` bypasses constructors, so an attacker-crafted stream can produce an object that breaks your invariants unless `readObject` validates the fields itself.

> [!WARNING] Deserialization bypasses your constructor
> A class that validates arguments in its constructor is not protected against crafted bytes. Validate in `readObject` (throwing `InvalidObjectException`), use a record, or use the **serialization proxy pattern**, where `writeReplace` writes a small proxy object and the proxy's `readResolve` rebuilds the real object through its public constructor.

There is also `Externalizable`, an interface with `writeExternal` and `readExternal` methods that gives the class complete control of the format. It requires a public no-argument constructor, which is called on deserialization. It is rarely used in new code.

## serialVersionUID {#c1-serialversionuid}

`serialVersionUID` is a `private static final long` field that identifies the version of a serializable class's format. It is written into the stream with the class name; when reading, Java compares the number in the stream with the number of the class loaded in the current JVM. If they differ, deserialization fails with `InvalidClassException`. Declaring it yourself lets you decide when a class change should break old data, instead of leaving it to a calculation that changes when almost anything in the class changes.

```java title="Declaration"
private static final long serialVersionUID = 1L;
```

### What happens if you do not declare it

If the field is missing, the JVM computes a default value at runtime: a hash over the class name, its interfaces, its fields, its constructors and methods, and their modifiers. Adding a field, adding a method, or even compiling with a different compiler that generates different synthetic members can change it. The serialization specification therefore strongly recommends declaring it, and `javac -Xlint:serial` warns when a serializable class lacks it.

The following experiment saved an object with one version of a class and read it with a version that has one extra field. It needs two separate compilations, so it is shown as two runs rather than a single program.

```java title="Account.java, version 1 (no serialVersionUID)"
import java.io.Serializable;
public class Account implements Serializable {
    String owner = "asha";
}
```

```java title="Account.java, version 2 (a field added later)"
import java.io.Serializable;
public class Account implements Serializable {
    String owner = "asha";
    long balance;                       // field added after data was saved
}
```

```java title="Save.java and Load.java"
import java.io.*;

class Save {
    public static void main(String[] a) throws Exception {
        try (var out = new ObjectOutputStream(new FileOutputStream("account.ser"))) {
            out.writeObject(new Account());
        }
        System.out.println("saved, UID = "
            + ObjectStreamClass.lookup(Account.class).getSerialVersionUID());
    }
}

class Load {
    public static void main(String[] a) throws Exception {
        System.out.println("local UID = "
            + ObjectStreamClass.lookup(Account.class).getSerialVersionUID());
        try (var in = new ObjectInputStream(new FileInputStream("account.ser"))) {
            Account acc = (Account) in.readObject();
            System.out.println("loaded " + acc.owner + ", balance=" + acc.balance);
        } catch (InvalidClassException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

Running `Save` with version 1, then `Load` with version 2, on OpenJDK:

```output
saved, UID = -8157638916157674547
local UID = 2499488923309753672
Account; local class incompatible: stream classdesc serialVersionUID = -8157638916157674547, local class serialVersionUID = 2499488923309753672
```

Adding one harmless field changed the computed number, so the saved data became unreadable. (The exact numbers come from the hash and will be the same for identical classes, but you should never depend on them.) Repeating the experiment with `private static final long serialVersionUID = 1L;` in both versions gives:

```output
saved, UID = 1
local UID = 1
loaded asha, balance=0
```

With matching numbers, Java reads the fields that exist in both versions, sets the new field `balance` to its default, and ignores fields that are in the stream but no longer in the class.

### Compatible and incompatible changes

The Java Object Serialization Specification (section 5.6) divides class changes into two groups, assuming the `serialVersionUID` is kept the same:

| Compatible | Incompatible |
|---|---|
| Adding fields (old streams leave them at defaults) | Deleting fields (older readers of new data get defaults for values that should exist) |
| Adding or removing `writeObject`/`readObject` | Changing a field's declared type (e.g. `int` to `long`) |
| Changing access modifiers (`private` to `public`) | Making a non-static field `static`, or a stored field `transient` |
| Adding classes to the hierarchy, or adding `Serializable` | Moving a class up or down the hierarchy |
| Making a `static` field non-static or a `transient` field stored | Switching between `Serializable` and `Externalizable`, or class and enum |

Deleting a field is listed as incompatible because it breaks the *other* direction: a newer JVM reading old data simply skips the extra value, but an older JVM reading new data finds the field missing and leaves it at its default, which may violate that version's assumptions. A changed field type fails at read time with `InvalidClassException`.

When you make an incompatible change on purpose — the meaning of the data changed and old bytes must not be accepted — **increment the number**: old streams then fail fast with a clear error instead of producing a subtly wrong object. When you make a compatible change, **keep the number** so stored data continues to work. Many teams use `1L` and increase it by hand; IDEs can also generate the computed value of the current class, which is useful when a class that never declared the field must stay compatible with data already written.

> [!NOTE] Records and enums
> Enums always have a `serialVersionUID` of `0L`, and any declared value is ignored. Records may declare one, but the JVM does not require matching values for records: they are matched by component name, which makes them naturally tolerant of added components.

## How it works internally

`ObjectOutputStream.writeObject(obj)` walks the object graph depth-first. For each object it writes, in order: a class descriptor (class name, `serialVersionUID`, flags, field names and types — once per class, then a back-reference), then the field values, superclass fields first. It keeps an identity hash table of objects already written; when it meets one again it writes a handle number instead of the object. Primitives are written in big-endian binary; strings as modified UTF-8.

`ObjectInputStream.readObject()` reverses this. For each class descriptor it loads the local class by name and checks the `serialVersionUID`. To create an instance it calls the no-argument constructor of the first non-serializable superclass (for most classes that is `Object()`), using a special mechanism that skips the constructors of every serializable class in between. It then assigns fields by reflection — including `final` ones — calls any `readObject` methods, and finally `readResolve`.

```mermaid title="What readObject does for one serializable object"
flowchart TD
  A["Read class descriptor"] --> B{"Local class found?"}
  B -- no --> E1["ClassNotFoundException"]
  B -- yes --> C{"serialVersionUID matches?"}
  C -- no --> E2["InvalidClassException"]
  C -- yes --> D["Allocate object, run no-arg ctor of first non-serializable superclass"]
  D --> F["Fill fields from stream, superclass first (or call readObject)"]
  F --> G["Call readResolve if present"]
  G --> H["Return object"]
```

That second step — "load any class named in the stream and run its `readObject`" — is the root of the security problem. The bytes decide which classes are instantiated. If the classpath contains a class whose `readObject` (or methods it triggers, such as `hashCode` during `HashMap` reconstruction) does something powerful, a crafted stream can chain such classes into a **gadget chain** that runs arbitrary code. Real incidents in 2015–2017, involving Apache Commons Collections and many application servers, led to remote code execution through endpoints that deserialized request data.

Java 9 added **deserialization filters** (JEP 290) to limit what a stream may contain, and Java 17 added context-specific filter factories (JEP 415):

```java title="FilterDemo.java"
import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class FilterDemo {
    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(new ArrayList<>(List.of("a", "b")));
        }
        // Allow only String; reject everything else ("!*")
        ObjectInputFilter onlyStrings =
                ObjectInputFilter.Config.createFilter("java.lang.String;!*");
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray()))) {
            in.setObjectInputFilter(onlyStrings);
            in.readObject();
        } catch (InvalidClassException e) {
            System.out.println("rejected: " + e.getMessage());
        }
    }
}
```

```output
rejected: filter status: REJECTED
```

The stream starts with `java.util.ArrayList`, which is not on the allow-list, so reading stops before the object is built. Filters can also limit graph depth, array sizes and total bytes. They reduce risk; the safest policy is still never to deserialize Java objects from untrusted sources at all.

## In real systems

- **Where you still meet it.** Java RMI, older application-server session replication, some caches (`HttpSession` attributes must be `Serializable` for servlet containers that persist or replicate sessions), and frameworks such as Apache Spark, which serializes closures to send to workers.
- **Where it has been replaced.** Service-to-service APIs use JSON (Jackson in Spring Boot), Protocol Buffers, Avro or similar. Message queues such as Kafka store bytes produced by an explicit serializer, usually JSON, Avro or Protobuf with a schema registry. Spring Data Redis can use JDK serialization, but JSON serializers are common so other languages can read the data.
- **Why the shift.** Java serialization is Java-only, verbose, tied to class internals (renaming a private field breaks stored data), slow compared with binary formats, and dangerous with untrusted input. The Java architects themselves have described it as a design mistake and are working on alternatives.

## Trade-offs and alternatives

| Format | Strengths | Weaknesses |
|---|---|---|
| Java serialization | Zero code; handles arbitrary graphs, cycles, shared references | Java-only, verbose, brittle to refactoring, security risk |
| JSON (Jackson, Gson) | Human-readable, every language reads it, tolerant of extra fields | Larger and slower than binary; no references or cycles by default; types implicit |
| Protocol Buffers / Avro | Compact, fast, explicit schema with clear evolution rules, cross-language | Needs schema files and code generation or a registry |

Use Java serialization only when both ends are Java processes you control, the data is trusted, and a framework requires it. For anything stored long-term or exchanged between services, choose a format with an explicit schema.

## Common mistakes

**Assuming `transient` fields come back initialised.** Initializers and constructors of serializable classes do not run on deserialization. Restore transient fields in `readObject`.

**Omitting `serialVersionUID`.** The computed default changes on almost any edit, so stored sessions or cached objects become unreadable after a harmless deployment. Declare it.

**Forgetting a nested object.** `NotSerializableException` names the class at fault, which is often a field several levels deep (a logger, a lambda, a non-static inner class that drags its outer instance along). Make it serializable or mark the field `transient`.

**Expecting `static` state to travel.** Static fields are per-class, per-JVM. A counter or configuration held statically will have whatever value the receiving JVM has.

**Breaking singletons.** Deserializing a serializable singleton creates a second instance unless it has `readResolve` — or is an enum.

**Deserializing untrusted input.** Never call `readObject` on bytes from a request, cookie or other untrusted source. If you must, apply a strict allow-list filter.

## Interview perspective

> [!INTERVIEW] What does transient do, and when do you use it?
> It excludes a field from default serialization; after deserialization the field has its default value. Use it for secrets, JVM-local resources (sockets, threads) and derived caches. Mention that initializers do not re-run, so restore the field in `readObject`, and that `static` fields are not serialized either, for a different reason.

Other common questions:

- **What is `serialVersionUID` and what happens without it?** A version stamp compared during deserialization; without it the JVM computes a hash of the class's structure, so small edits cause `InvalidClassException`.
- **Is a constructor called during deserialization?** Not the serializable class's own; only the no-arg constructor of the first non-serializable superclass.
- **Parent not serializable, child serializable?** Parent fields are not saved; the parent's no-arg constructor initialises them on read, and it must exist.
- **How do you preserve a singleton?** `readResolve` returning the instance, or make it an enum.
- **Why is Java deserialization a security risk?** The stream chooses which classes are instantiated and which `readObject` methods run, enabling gadget-chain attacks; mitigate with filters (JEP 290) or avoid it.
- **Follow-up: what would you use instead?** JSON for readability and interoperability; Protobuf or Avro for compact data with explicit schema evolution.

## Practice

1. Serialize a `List<User>` to a file with `ObjectOutputStream` over `Files.newOutputStream`, read it back, and confirm with `==` and `equals` which objects are new.
2. Build a doubly linked list of three nodes, serialize it, and check that the cycle of `prev`/`next` references is preserved in the copy.
3. Remove `serialVersionUID` from a class, save an instance, add a method, and try to read it back. Then repeat with an explicit UID.
4. Give a class an invariant (`start <= end`) and write a `readObject` that throws `InvalidObjectException` when a stream violates it. Then rewrite the class as a record and compare.
5. Write a filter that accepts only your own package plus `java.lang` and `java.util`, and limits graph depth to 10.

```quiz
Q: After deserialization, what value does a field declared `transient int retries = 3;` have?
- [ ] `3`, because the initializer runs again
- [x] `0`, because transient fields get defaults and the initializer does not run
- [ ] The value it had when the object was serialized
> Transient fields are not written. On reading, the object is created without running the serializable class's constructors or field initializers, so the field holds the type default. Restore it in `readObject` if needed.
```

```quiz
Q: Two fields of a serialized object refer to the same `Address`. What is true of the deserialized copy?
- [ ] The two fields refer to two different `Address` copies
- [x] The two fields refer to one new `Address` object
- [ ] The two fields refer to the original `Address`
> The stream writes each object once and uses a back-reference for repeats, so sharing (and cycles) are preserved within one stream. The object is new, not the original instance from the writing JVM.
```

```quiz
Q: A class has no `serialVersionUID`. You add a new method and redeploy. What happens when old serialized data is read?
- [ ] It loads normally because methods are not serialized
- [x] It likely fails with `InvalidClassException` because the computed UID changed
- [ ] It loads, but the new method is unavailable on old objects
> Methods are not stored, but the default UID is a hash that includes method signatures. Changing them changes the hash, so stream and class no longer match. Declaring the UID explicitly avoids this.
```

```quiz
Q: A serializable class `Product` extends a non-serializable `Entity` with a field `id`. What does `id` hold after deserialization?
- [ ] The serialized value of `id`
- [x] Whatever `Entity`'s no-argument constructor sets it to
- [ ] Deserialization always fails in this case
> Fields of a non-serializable superclass are not written. On reading, its no-arg constructor runs to initialise them. Deserialization fails only if that constructor is missing or inaccessible.
```

## Quick revision {#quick-revision}

- Serialization: object graph to bytes (`ObjectOutputStream.writeObject`); deserialization: bytes to a **new** equivalent graph (`ObjectInputStream.readObject`).
- Opt in with marker interface `Serializable`; every reachable non-transient object must be serializable or you get `NotSerializableException`.
- `transient` and `static` fields are not written; transient fields return as `null`/`0`/`false`. Initializers and the class's constructors do not run.
- Shared references and cycles are preserved via back-references within a stream.
- Non-serializable superclass: its fields are not saved; its no-arg constructor runs on read and must exist.
- Hooks: `writeObject`/`readObject` (custom data, restore transient, validate), `readResolve` (singletons), `writeReplace` (serialization proxy). Enums keep identity; records deserialize through the canonical constructor.
- `serialVersionUID`: `private static final long`, compared on read; mismatch gives `InvalidClassException`. Without it the JVM hashes the class structure, so small edits break old data. Declare it; bump it only for intentional incompatible changes.
- Compatible: add/remove fields, change access. Incompatible: change field type, move in hierarchy, switch to `Externalizable` or enum.
- Never deserialize untrusted data; use `ObjectInputFilter` (Java 9) allow-lists if you must. Prefer JSON or Protobuf/Avro for storage and APIs.

## Key takeaways {#key-takeaways}

- Java serialization saves an object's non-static, non-transient fields and rebuilds a new object without calling its own constructor.
- `transient` is how you keep secrets, JVM-bound resources and caches out of the stream; plan to restore those fields after reading.
- Always declare `serialVersionUID`, so you, not a hash, decide when a class change invalidates stored data.
- Because deserialization skips constructors, validate in `readObject`, or prefer records, whose canonical constructor runs.
- The format is Java-only, brittle and a known attack surface; use it only between trusted Java processes, and choose JSON or a schema-based binary format elsewhere.
