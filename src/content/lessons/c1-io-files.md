---
summary: Java reads and writes data through streams of bytes, readers and writers of characters, buffers that cut the cost of each call, and the modern java.nio.file API built around Path and Files. You will learn which tool fits which job, why character encoding and buffering matter, and how to handle files safely in production code.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the difference between byte streams and character streams and choose the right one for a given file
  - Explain what a charset does and debug garbled text caused by a wrong encoding
  - Use BufferedReader and BufferedWriter correctly, including flushing, closing and line handling
  - Build and manipulate paths with Path, and perform common file operations with Files
  - Write file-handling code that always releases resources and reports failures clearly
---

## Introduction

Almost every real program touches data that lives outside its own memory. A web service reads its configuration file at startup, a batch job processes a 2 GB CSV export, a logging library appends lines to a file, an upload endpoint stores an image on disk. All of these are **input/output (I/O)**: moving data between the program and something external — a file, a network socket, the console, another process.

Java has two generations of file APIs, and you will meet both in real code. The original **`java.io`** package (Java 1.0) is built around **streams**: objects you read from or write to one piece at a time. On top of it sit decorators that add buffering, character decoding and convenience methods. The newer **`java.nio.file`** package (Java 7, often called NIO.2) adds `Path`, a proper representation of a file location, and `Files`, a utility class with one-line methods for reading, writing, copying, walking directories and inspecting attributes.

The two are not rivals. `Files.newBufferedReader(path)` returns a `java.io.BufferedReader`; the modern API creates the classic objects for you with better defaults. So the lesson teaches them in the order they stack: first the raw distinction between bytes and characters, then buffering, then the `Path`/`Files` API that you should reach for first in new code.

## Before you start

- **Exceptions and `try-with-resources`** — nearly every I/O method throws `IOException`, and every open file must be closed. See [[c1-exceptions]], [[c1-checked-unchecked]] and [[c1-try-with-resources]].
- **Strings** — what a `String` and a `char` are. See [[c1-strings]].
- **Streams API** (helpful for the `Files.lines` and `Files.walk` parts) — `filter`, `map`, `count`. See [[c1-streams]].
- **Interfaces and inheritance** — `InputStream` and `Reader` are abstract classes with many subclasses. See [[c1-abstract-classes]].

## The intuition

Picture a file as a long tape of numbers, each between 0 and 255. That is all a disk stores: **bytes**. Whether those bytes are a JPEG, a ZIP archive or the text of a novel is a matter of interpretation.

Text adds one layer of interpretation. To turn bytes into letters you need a codebook that says, for example, "byte 99 means `c`" and "the two bytes 195 169 together mean `é`". That codebook is a **character encoding**, or **charset** in Java's vocabulary. Java therefore has two families of stream: one that hands you the raw numbers, and one that applies a charset and hands you characters.

Buffering is a separate idea. Asking the operating system for data has a fixed cost per request, like a trip to a warehouse. Fetching one byte per trip is ruinous; fetching a crate of 8,192 and serving later requests from the crate is cheap. A buffered stream is that crate.

Finally, before reading anything you must say *which* file. A `Path` is the address; `Files` is the clerk who carries out operations at that address.

```mermaid title="How the classic I/O layers stack when reading a text file"
flowchart LR
  D["Disk: bytes"] --> F["FileInputStream (bytes)"]
  F --> R["InputStreamReader (bytes to chars, using a charset)"]
  R --> B["BufferedReader (8192-char buffer, readLine)"]
  B --> P["Your code: String lines"]
```

## Byte vs Character Streams {#c1-byte-char-streams}

Java's classic I/O divides every stream into one of two families. A **byte stream** moves raw 8-bit bytes and never interprets them; its base classes are `InputStream` and `OutputStream`. A **character stream** moves 16-bit `char` values and converts to and from bytes using a charset; its base classes are `Reader` and `Writer`. Choosing the right family is the first decision in any I/O code: use byte streams for binary data (images, ZIP files, serialized objects, network protocols) and character streams for text.

### The four base classes

| | Reading | Writing |
|---|---|---|
| Bytes | `InputStream` — `int read()` returns 0–255, or `-1` at end | `OutputStream` — `write(int b)` |
| Characters | `Reader` — `int read()` returns a `char` value, or `-1` at end | `Writer` — `write(int c)`, `write(String s)` |

Each has concrete subclasses for a particular source or destination: `FileInputStream`, `ByteArrayInputStream` and a socket's input stream for bytes; `FileReader`, `StringReader` for characters. Each also has **decorator** subclasses that wrap another stream and add behaviour: `BufferedInputStream`, `DataInputStream` (reads `int`, `long`, `double` in binary), `BufferedReader`. This is the decorator pattern: you build the stream you need by wrapping one object in another, as the diagram above showed.

Notice that `read()` returns an `int`, not a `byte` or a `char`. That is deliberate. Every possible byte value 0–255 is valid data, so the method needs one extra value to say "no more data". Returning `int` leaves room for `-1`. If you stored the result in a `byte` first, the byte value 255 would become `-1` and you would stop reading early.

### What a charset actually does

The bridge between the two families is a pair of classes: **`InputStreamReader`** decodes bytes into characters, and **`OutputStreamWriter`** encodes characters into bytes. Both take a `Charset`. The program below shows the same four-letter word through both lenses.

```java title="ByteVsChar.java"
import java.io.*;
import java.nio.charset.StandardCharsets;

public class ByteVsChar {
    public static void main(String[] args) throws IOException {
        String text = "café";
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        System.out.println("chars: " + text.length() + ", UTF-8 bytes: " + utf8.length);

        // Byte stream: sees raw numbers, knows nothing about characters
        try (InputStream in = new ByteArrayInputStream(utf8)) {
            int b;
            StringBuilder sb = new StringBuilder();
            while ((b = in.read()) != -1) sb.append(b).append(' ');
            System.out.println("bytes: " + sb.toString().trim());
        }

        // Character stream: a Reader decodes bytes using a charset
        try (Reader r = new InputStreamReader(
                new ByteArrayInputStream(utf8), StandardCharsets.UTF_8)) {
            int c;
            StringBuilder sb = new StringBuilder();
            while ((c = r.read()) != -1) sb.append((char) c).append(' ');
            System.out.println("chars: " + sb.toString().trim());
        }

        // Same bytes, wrong charset: classic mojibake
        String wrong = new String(utf8, StandardCharsets.ISO_8859_1);
        System.out.println("decoded as ISO-8859-1: " + wrong);
    }
}
```

```output
chars: 4, UTF-8 bytes: 5
bytes: 99 97 102 195 169
chars: c a f é
decoded as ISO-8859-1: cafÃ©
```

Walk through it. `getBytes(UTF_8)` encodes four characters into five bytes, because UTF-8 uses one byte for ASCII letters and two for `é`. The byte stream reports exactly those five numbers; it has no idea that 195 and 169 belong together. The `InputStreamReader` knows the UTF-8 rules, so it consumes both bytes and produces a single `é`. The last line decodes the same bytes with ISO-8859-1, a charset in which every byte is one character: 195 becomes `Ã` and 169 becomes `©`. That garbled result is called **mojibake**, and when you see `Ã©` in a web page or a database, this is the cause: UTF-8 bytes read as Latin-1.

### The default charset changed in Java 18

Constructors that take no charset — `new FileReader(file)`, `new InputStreamReader(in)`, `String.getBytes()` — use the platform default. Before Java 18 that default came from the operating system, so the same program could read a file correctly on Linux (usually UTF-8) and wrongly on a Windows machine using a legacy code page. **JEP 400 made UTF-8 the default in Java 18**, which removes most of that variation on Java 18 and later. Two caveats remain: console output still follows the terminal's encoding, and code may run on older JVMs. Passing a charset explicitly costs nothing and documents intent, so production code should always do it. `FileReader` and `FileWriter` gained charset-taking constructors in Java 11.

### Choosing between the families

Use a byte stream whenever the data is not text or when you are copying bytes without needing to understand them — for example streaming an uploaded file to disk, where decoding and re-encoding would waste time and could corrupt data that is not valid text. Use a character stream when you need to work with characters, words or lines. A rule of thumb: if you would ever call `String` methods on the content, you want a `Reader`; if you are passing it along unchanged, you want an `InputStream`.

> [!MISTAKE] Reading a binary file with a Reader
> Opening a PNG with `FileReader` decodes arbitrary bytes as text. Invalid byte sequences are replaced with `U+FFFD`, so writing the characters back out produces a different, broken file. Binary data must stay in byte streams end to end.

## BufferedReader / BufferedWriter {#c1-buffered-io}

`BufferedReader` and `BufferedWriter` are decorators that place an in-memory buffer between your code and another `Reader` or `Writer`. A buffered reader fetches a large block of characters (8,192 by default) from the underlying source in one call and serves your small reads from memory; a buffered writer collects your small writes in memory and passes them on as one large write when the buffer fills, when you call `flush()`, or when you close it. They also add the two line-oriented methods most text processing needs: `readLine()` and `newLine()`.

### Why buffering matters

Reading from a file eventually means asking the operating system for data through a **system call**, which costs far more than a method call inside the JVM: the CPU switches into kernel mode, the kernel checks permissions, copies data, and switches back. If every `read()` of one character caused one system call, a 100,000-character file would need 100,000 of them. The program below counts how many times the underlying reader is asked for data, with and without a buffer. A `StringReader` stands in for a file so the count is deterministic.

```java title="BufferDemo.java"
import java.io.*;

public class BufferDemo {
    // Counts how many times someone asks the underlying stream for data
    static class CountingReader extends FilterReader {
        int calls = 0;
        CountingReader(Reader in) { super(in); }
        @Override public int read() throws IOException { calls++; return super.read(); }
        @Override public int read(char[] buf, int off, int len) throws IOException {
            calls++; return super.read(buf, off, len);
        }
    }

    public static void main(String[] args) throws IOException {
        String data = "x".repeat(100_000);

        CountingReader raw = new CountingReader(new StringReader(data));
        while (raw.read() != -1) { }
        System.out.println("unbuffered calls: " + raw.calls);

        CountingReader under = new CountingReader(new StringReader(data));
        try (BufferedReader buffered = new BufferedReader(under)) {
            while (buffered.read() != -1) { }
        }
        System.out.println("buffered calls:   " + under.calls);
    }
}
```

```output
unbuffered calls: 100001
buffered calls:   14
```

The unbuffered loop asks the source 100,001 times: once per character plus the final call that returns `-1`. The buffered version asks in blocks of 8,192: 100,000 / 8,192 rounds up to 13 block reads, plus one that reports end of input. Against a real file each of those calls can be a system call, so the difference is several orders of magnitude in overhead. This is why the standard advice is to always wrap file streams in a buffer unless you already read in large chunks yourself.

### Reading and writing lines

The realistic use is processing a text file line by line. `readLine()` returns the next line **without** its line terminator, and returns `null` (not an empty string) at end of file. It recognises `\n`, `\r` and `\r\n`, so files from any operating system work. `newLine()` writes the platform's line separator (`\n` on Linux and macOS, `\r\n` on Windows); if you need a fixed format, such as `\n` for a protocol, write `"\n"` yourself.

```java title="LogSummary.java"
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class LogSummary {
    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory("demo");
        Path log = dir.resolve("app.log");

        try (BufferedWriter w = Files.newBufferedWriter(log, StandardCharsets.UTF_8)) {
            w.write("INFO started");   w.newLine();
            w.write("WARN disk 91%");  w.newLine();
            w.write("ERROR db timeout"); w.newLine();
            w.write("INFO request ok"); w.newLine();
            w.write("ERROR db timeout"); w.newLine();
        } // close() flushes the buffer; without it the file could be empty

        int lines = 0, errors = 0;
        try (BufferedReader r = Files.newBufferedReader(log, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {   // null means end of file
                lines++;
                if (line.startsWith("ERROR")) errors++;
            }
        }
        System.out.println(lines + " lines, " + errors + " errors");
        System.out.println("size on disk: " + Files.size(log) + " bytes");

        Files.delete(log);
        Files.delete(dir);
    }
}
```

```output
5 lines, 2 errors
size on disk: 77 bytes
```

The output was produced on macOS. On Windows the size is 82 bytes, because `newLine()` writes two bytes per line there. `Files.newBufferedWriter` and `Files.newBufferedReader` are the modern way to get these objects: they take a `Path` and a charset and build the whole stack (file stream, encoder, buffer) for you. The older equivalent is `new BufferedReader(new InputStreamReader(new FileInputStream(file), UTF_8))`, which does the same thing with more ceremony.

The `while ((line = r.readLine()) != null)` idiom assigns and tests in one expression. It reads only one line at a time, so memory use stays constant whether the file is 1 KB or 50 GB. That property is the main reason to prefer a reader loop (or `Files.lines`) over loading the whole file.

### Flushing and closing

A `BufferedWriter` holds data in memory until its buffer fills. If the program ends or crashes before `flush()` or `close()`, whatever is still in the buffer never reaches the file. `close()` flushes first and then closes the underlying stream, so closing the outermost decorator is enough — you never need to close each layer separately. `try-with-resources` guarantees that close happens even when an exception is thrown halfway through.

`flush()` on its own is for long-lived writers where another reader needs to see data promptly, such as a log file being tailed. Note what flushing does *not* do: it hands data to the operating system, which may still hold it in its own page cache. Surviving a power failure requires forcing the data to the device, for example `FileChannel.force(true)` or opening with `StandardOpenOption.SYNC`, at a significant cost in speed.

> [!WARNING] PrintWriter swallows errors
> `PrintWriter` (and `PrintStream`, the type of `System.out`) never throw `IOException`. A full disk sets an internal flag that you only see if you call `checkError()`. For files whose contents matter, prefer `BufferedWriter`, which reports failures as exceptions.

## NIO Path & Files {#c1-nio-path}

`java.nio.file.Path` represents the location of a file or directory as a sequence of names, such as `/srv/app/config/app.yml`. `java.nio.file.Files` is a class of static methods that act on paths: create, read, write, copy, move, delete, list and inspect. Together they replaced the old `java.io.File` class in Java 7, and they are what you should use in new code. A `Path` is only an address: creating one never touches the disk, and the file it names need not exist.

### Why `java.io.File` was replaced

The old `File` class had real design problems. Many methods reported failure by returning `false` instead of throwing — `file.delete()` returning `false` does not say whether the file was missing, locked or protected. It had no support for symbolic links, file attributes or permissions, no efficient directory walking, and inconsistent behaviour across platforms. `Files.delete(path)` instead throws `NoSuchFileException`, `DirectoryNotEmptyException` or `AccessDeniedException`, so the cause is in the exception type. When you must call an older API, `file.toPath()` and `path.toFile()` convert between the two.

### Building and manipulating paths

Create a path with `Path.of(...)` (Java 11; `Paths.get(...)` is the older equivalent and does the same thing). All the operations below are pure string-like manipulation; none of them checks the file system.

```java title="PathDemo.java"
import java.nio.file.*;

public class PathDemo {
    public static void main(String[] args) {
        Path base = Path.of("/srv/app");
        Path cfg = base.resolve("config/app.yml");
        System.out.println(cfg);
        System.out.println(cfg.getFileName());
        System.out.println(cfg.getParent());
        System.out.println(cfg.getNameCount());

        Path messy = Path.of("/srv/app/logs/../config/./app.yml");
        System.out.println(messy.normalize());
        System.out.println(base.relativize(Path.of("/srv/app/logs/today.log")));
        System.out.println(Path.of("reports", "2026", "nov.csv"));
        System.out.println(cfg.startsWith(base) + " " + cfg.isAbsolute());
    }
}
```

```output
/srv/app/config/app.yml
app.yml
/srv/app/config
4
/srv/app/config/app.yml
logs/today.log
reports/2026/nov.csv
true true
```

This output is from a Unix-like system; on Windows the separator is `\` and `/srv/app` is not absolute because it lacks a drive letter. `resolve` joins a child onto a parent — the safe replacement for gluing strings with `"/"`. `normalize` removes `.` and resolves `..` textually. `relativize` answers "how do I get from here to there". `getNameCount` counts the name elements (`srv`, `app`, `config`, `app.yml`); the root is not counted. `Path.of("reports", "2026", "nov.csv")` uses the correct separator for the current platform. `startsWith` compares whole name elements, not characters, so `/srv/application` does not start with `/srv/app`.

A **relative path** like `reports/nov.csv` is resolved against the process's working directory when you use it, which depends on how the program was launched. Server code should build paths from a configured base directory rather than relying on the working directory.

### The `Files` toolbox

`Files` has methods for almost every everyday task. The program below exercises the most common ones in a temporary directory and cleans up after itself.

```java title="FilesDemo.java"
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.stream.Stream;

public class FilesDemo {
    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("files-demo");
        Path data = root.resolve("data");
        Files.createDirectories(data.resolve("archive"));

        Path a = Files.writeString(data.resolve("a.txt"), "alpha\nbeta\n");
        Files.write(data.resolve("archive/b.txt"), List.of("gamma", "delta", "epsilon"));
        Files.writeString(a, "zeta\n", StandardOpenOption.APPEND);

        System.out.println(Files.readAllLines(a));
        System.out.println(Files.exists(a) + " " + Files.isDirectory(data));

        try (Stream<String> lines = Files.lines(data.resolve("archive/b.txt"))) {
            System.out.println(lines.filter(s -> s.contains("e")).count() + " lines contain e");
        }

        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(Files::isRegularFile)
                .map(p -> root.relativize(p).toString().replace('\\', '/'))
                .sorted()
                .forEach(System.out::println);
        }

        Files.copy(a, data.resolve("a-copy.txt"));
        try {
            Files.copy(a, data.resolve("a-copy.txt"));
        } catch (FileAlreadyExistsException e) {
            System.out.println("copy refused: target exists");
        }
        Files.copy(a, data.resolve("a-copy.txt"), StandardCopyOption.REPLACE_EXISTING);

        try {
            Files.readString(root.resolve("missing.txt"));
        } catch (NoSuchFileException e) {
            System.out.println("NoSuchFileException");
        }

        try (Stream<Path> walk = Files.walk(root)) {   // delete children before parents
            for (Path p : walk.sorted((x, y) -> y.compareTo(x)).toList()) Files.delete(p);
        }
        System.out.println("cleaned up: " + !Files.exists(root));
    }
}
```

```output
[alpha, beta, zeta]
true true
2 lines contain e
data/a.txt
data/archive/b.txt
copy refused: target exists
NoSuchFileException
cleaned up: true
```

Step by step: `createDirectories` creates every missing directory in the chain and does nothing if they exist (unlike `createDirectory`, which fails if the parent is missing or the directory exists). `writeString` (Java 11) and `write` create or truncate the file by default; passing `StandardOpenOption.APPEND` changes that to append. `Files.write(path, List)` writes each element followed by the platform line separator. The `Files` methods that read text default to **UTF-8** (they always have, unlike `FileReader` before Java 18).

`readAllLines` loads the whole file into a `List<String>` — convenient for small files, dangerous for large ones. `Files.lines` returns a lazy `Stream<String>` that reads as you consume it, but it holds an open file handle, so it **must** be closed; that is why it sits in `try-with-resources`. `Files.walk` likewise returns a stream over the whole tree (depth-first) that must be closed. `Files.list` does the same for one directory level. Walk order is not guaranteed, which is why the program sorts before printing.

`copy` refuses to overwrite by default and throws `FileAlreadyExistsException`; `REPLACE_EXISTING` changes that. `Files.move` takes the same options plus `ATOMIC_MOVE`. The cleanup loop sorts the paths in reverse so that each file comes before the directory containing it, because `Files.delete` on a non-empty directory throws `DirectoryNotEmptyException`.

### Checking before acting is a race

`Files.exists(p)` followed by `Files.createFile(p)` looks safe but is not: another process can create the file between the two calls. This is a **time-of-check to time-of-use (TOCTOU)** race. The robust approach is to attempt the operation and handle the specific exception. `createFile` atomically fails with `FileAlreadyExistsException` if the file exists, which makes it usable as a simple lock or "claim this name" step. `exists` is fine for informational messages, not for correctness.

### Writing a file safely

A program that overwrites `config.json` in place and crashes halfway leaves a half-written, corrupt file. The standard production pattern is to write to a temporary file in the same directory and then move it over the original:

```java title="AtomicWrite.java (fragment)"
Path target = Path.of("/srv/app/config.json");
Path tmp = Files.createTempFile(target.getParent(), "config", ".tmp");
Files.writeString(tmp, newJson);
Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING);
```

Readers then see either the old file or the complete new one, never a partial one. `ATOMIC_MOVE` works only within one file system, which is why the temporary file is created in the target's own directory; if the platform cannot do it atomically it throws `AtomicMoveNotSupportedException` rather than silently doing a non-atomic copy.

## How it works internally

When you call `Files.newBufferedReader(path, UTF_8)` and then `readLine()`, several layers cooperate. The JVM opens a file descriptor through the operating system. A `CharsetDecoder` reads bytes from it into a byte buffer and decodes them into a character buffer, handling multi-byte sequences that straddle buffer boundaries. `BufferedReader` keeps its own 8,192-character array and an index into it; `readLine` scans that array for a terminator, copies the characters into a new `String`, and refills the array from the decoder when it runs out. Only refills reach the operating system.

```mermaid title="One readLine call on a buffered file reader"
sequenceDiagram
  participant App as Your code
  participant BR as BufferedReader
  participant Dec as StreamDecoder
  participant OS as Operating system
  App->>BR: readLine()
  alt buffer has a full line
    BR-->>App: String from buffer
  else buffer empty
    BR->>Dec: read(char[8192])
    Dec->>OS: read(fd, bytes)
    OS-->>Dec: bytes from page cache or disk
    Dec-->>BR: decoded chars
    BR-->>App: String
  end
```

The operating system has its own cache too. A file read twice in quick succession usually comes from the kernel's page cache in memory, not from the disk, which is why the second run of a file-processing benchmark is often much faster than the first.

File handles are a limited operating-system resource. Linux typically allows 1,024 open files per process by default (configurable with `ulimit -n`). A server that leaks one handle per request — for example by never closing a `Files.lines` stream — eventually fails with `Too many open files`. Garbage collection does not save you: a file stream's cleanup action runs only after the garbage collector notices the stream is unreachable, which may take minutes or never happen before the limit is hit.

## In real systems

- **Configuration loading.** Spring Boot reads `application.yml` through its resource abstraction, which ultimately opens an `InputStream`. Your own code typically uses `Files.readString` for small config files.
- **Large data processing.** Batch jobs read CSV or JSON-lines exports with `Files.newBufferedReader` or `Files.lines`, processing one record at a time so a multi-gigabyte file never sits in memory.
- **Uploads and downloads.** Web frameworks hand you an `InputStream` for an uploaded file. Copying it with `Files.copy(in, path)` or `in.transferTo(out)` (Java 9) moves bytes without decoding them.
- **Logging.** Logging frameworks such as Logback keep a buffered writer open on the log file and flush on a policy, trading a little durability for throughput.
- **Path traversal defence.** When a request supplies a file name, servers resolve it against a base directory, `normalize()` it, and reject it unless the result still `startsWith(base)`, so `../../etc/passwd` cannot escape.

## Trade-offs and alternatives

| Approach | Good for | Cost |
|---|---|---|
| `Files.readString` / `readAllLines` | Small files, config, tests | Whole file in memory |
| `Files.lines` / `BufferedReader` loop | Large text files, streaming | Must close; line-at-a-time logic |
| `InputStream` + `transferTo` / `Files.copy` | Binary data, copying | No text interpretation |
| `FileChannel` + `ByteBuffer`, memory-mapped files | Random access, very large files, zero-copy transfers | Lower-level, more complex |
| `java.io.File` | Legacy APIs only | Weak error reporting |

Buffer size rarely needs tuning; the 8 KB default is a good balance. Bigger buffers help a little for sequential reads of huge files and waste memory when thousands of streams are open at once.

## Common mistakes

**Not closing streams.** Opening a reader without `try-with-resources` leaks a file handle whenever an exception skips the `close()` call. Always use `try (var r = ...) { }`, including for `Files.lines`, `Files.list` and `Files.walk`.

**Relying on the default charset.** Code that reads correctly on a developer's Mac can garble text on a server running an older Java with a different locale. Pass `StandardCharsets.UTF_8` explicitly.

**Forgetting to flush a writer that stays open.** Data written to a `BufferedWriter` is invisible to other readers until a flush or close. Close the writer when done; call `flush()` when another process needs the data before then.

**Comparing `readLine()` with an empty string.** End of file is `null`. An empty line is `""`. Testing `line.isEmpty()` as the loop condition stops at the first blank line.

**Loading huge files into memory.** `readAllLines` or `readAllBytes` on a 4 GB file throws `OutOfMemoryError`. Stream it.

**Building paths with string concatenation.** `dir + "/" + name` breaks on Windows, doubles separators, and invites path-traversal bugs. Use `dir.resolve(name)`.

> [!TIP] Debugging garbled text
> When text looks wrong, print the raw bytes of a suspicious character (`Arrays.toString(s.getBytes(UTF_8))`). Patterns like `Ã©` or `â€™` almost always mean UTF-8 bytes decoded as ISO-8859-1 or Windows-1252.

## Interview perspective

> [!INTERVIEW] Byte streams vs character streams
> A strong answer says: byte streams (`InputStream`/`OutputStream`) move raw bytes and suit binary data; character streams (`Reader`/`Writer`) decode bytes into characters using a charset and suit text; `InputStreamReader`/`OutputStreamWriter` bridge them. Then add the charset point: before Java 18 the default depended on the platform, so always specify UTF-8.

Questions you may get, and what a good answer contains:

- **Why is `BufferedReader` faster than `FileReader` alone?** It reduces the number of calls into the underlying stream (and so system calls) by reading 8 KB blocks and serving small reads from memory.
- **What happens if you do not close a `BufferedWriter`?** Buffered data may never be written, and the file handle leaks.
- **`File` vs `Path`?** `Path` (Java 7) with `Files` reports errors via specific exceptions, supports symbolic links and attributes, and offers streaming directory walks; `File` returns booleans and lacks those features.
- **How would you process a 10 GB log file?** Stream it line by line with `Files.newBufferedReader` or `Files.lines` in `try-with-resources`, keep only aggregates in memory, specify the charset.
- **Follow-up: how do you replace a file without readers ever seeing a partial version?** Write a temp file in the same directory and `Files.move` it with `ATOMIC_MOVE`.

## Practice

1. Write a program that counts words in a text file using `Files.lines`, splitting on whitespace, and prints the 5 most frequent words. Make sure the stream is closed.
2. Copy a binary file (any image) using `InputStream.transferTo` and confirm the copy has the same size and the same bytes (`Files.mismatch(a, b)` returns `-1` when identical, Java 12).
3. Save a string containing `é` as ISO-8859-1, read it back as UTF-8, and explain the result.
4. Write a method `Path safeResolve(Path base, String userInput)` that throws if the result escapes `base`. Test it with `"../secret"` and `"a/../../b"`.
5. Write a method that deletes a directory tree with `Files.walk` and explain why the order of deletion matters.

```quiz
Q: A loop reads a file with `while ((b = in.read()) != -1)`, but stores the result in a `byte` variable. What goes wrong?
- [ ] Nothing; a byte can hold every value `read()` returns
- [x] A data byte of 255 becomes `-1` and the loop stops early
- [ ] The program fails to compile
> `read()` returns an `int` from 0 to 255, or `-1` at end of stream. Casting to `byte` maps 255 to `-1`, so a real data byte is mistaken for end of file. It does compile if you cast, which makes the bug easy to miss.
```

```quiz
Q: Why does `BufferedReader` make reading a file character by character much faster?
- [ ] It decodes characters with a faster charset
- [ ] It reads the whole file into memory at construction
- [x] It fetches large blocks from the underlying reader and serves small reads from memory
> The buffer (8,192 chars by default) turns thousands of tiny requests into a few large ones, and each request to a file can be a costly system call. It does not read the whole file up front and does not change the charset.
```

```quiz
Q: What does `Path.of("/srv/app/logs/../config").normalize()` do to the file system?
- [x] Nothing; it only returns the path `/srv/app/config`
- [ ] It checks that `/srv/app/logs` exists
- [ ] It creates `/srv/app/config` if missing
> `Path` operations like `normalize`, `resolve` and `relativize` are pure manipulations of names. Only `Files` methods touch the disk.
```

```quiz
Q: Which call must be closed to avoid leaking a file handle?
- [ ] `Files.readAllLines(path)`
- [x] `Files.lines(path)`
- [ ] `Path.of("a.txt")`
> `Files.lines` returns a lazy stream that keeps the file open until the stream is closed. `readAllLines` opens, reads and closes internally. `Path.of` never opens anything.
```

## Quick revision {#quick-revision}

- Byte streams: `InputStream`/`OutputStream`, raw bytes, for binary data. Character streams: `Reader`/`Writer`, decode via a charset, for text.
- `InputStreamReader` / `OutputStreamWriter` bridge bytes and characters. `read()` returns `int` so `-1` can mean end of stream.
- Mojibake like `Ã©` = UTF-8 bytes decoded as Latin-1. Default charset is UTF-8 since Java 18 (JEP 400); still pass it explicitly.
- `BufferedReader`/`BufferedWriter`: 8,192-char buffer, far fewer underlying calls. `readLine()` strips the terminator and returns `null` at end. `newLine()` writes the platform separator.
- Closing the outer decorator flushes and closes everything below. `flush()` reaches the OS, not necessarily the disk.
- `Path` = address (no disk access); `Files` = operations. `Path.of`, `resolve`, `normalize`, `relativize`, `getFileName`, `getParent`.
- `Files.readString`/`writeString` (Java 11), `readAllLines` (whole file), `lines`/`walk`/`list` (lazy, must close), `copy`/`move` with `REPLACE_EXISTING`/`ATOMIC_MOVE`, `createDirectories`, `delete` (throws specific exceptions).
- Avoid check-then-act races; attempt the operation and catch `FileAlreadyExistsException` / `NoSuchFileException`.
- Safe replace: write temp file in same directory, then atomic move.

## Key takeaways {#key-takeaways}

- Files hold bytes; text is bytes plus a charset, so choose byte streams for binary data and readers/writers with an explicit charset for text.
- Always buffer file I/O, and always close streams with `try-with-resources` — unclosed writers lose data and unclosed readers leak handles.
- In new code start with `Path` and `Files`: they report failures precisely and build correctly configured buffered readers and writers for you.
- Stream large files line by line instead of loading them whole.
- Treat file-system state as shared and changing: prefer atomic operations and exception handling over check-then-act.
- The same ideas carry into [[c1-serialization]], which writes whole objects to byte streams.
