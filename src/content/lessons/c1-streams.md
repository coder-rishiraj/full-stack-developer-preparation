---
summary: The Stream API lets you describe a data-processing pipeline — filter, transform, group, summarise — as a chain of operations instead of hand-written loops. You will learn how streams are built and executed lazily, the difference between intermediate and terminal operations, how collectors shape results, and when parallel streams help or hurt.
difficulty: intermediate
minutes: 60
objectives:
  - Build stream pipelines from collections, arrays and generators, and explain the source-operations-terminal structure
  - Distinguish intermediate from terminal operations and trace lazy, element-by-element execution including short-circuiting
  - Use collectors to produce lists, sets, maps, groupings, partitions and summary statistics
  - Choose primitive streams to avoid boxing and use reduce correctly
  - Explain when parallel streams are safe and beneficial, and avoid side-effect bugs
---

## Introduction

Most business code processes collections: find the paid orders, take their totals, sum them per customer, return the top five. With loops you write the *how* — create a result list, iterate, test, add, then sort and slice — and the *what* is buried inside the mechanics.

A **stream** (Java 8+, package `java.util.stream`) lets you write the *what*:

```java title="FirstStream.java"
import java.util.*;

public class FirstStream {
    record Order(String customer, double total, boolean paid) {}

    public static void main(String[] args) {
        List<Order> orders = List.of(
            new Order("ana", 120, true), new Order("ben", 40, false),
            new Order("cy", 75, true), new Order("ana", 30, true));

        List<String> bigPaid = orders.stream()
            .filter(Order::paid)
            .filter(o -> o.total() >= 50)
            .map(Order::customer)
            .distinct()
            .sorted()
            .toList();

        System.out.println(bigPaid);
    }
}
```

```output
[ana, cy]
```

A stream is **a sequence of elements that you process with a pipeline of operations**. It is not a collection: it stores nothing, it does not modify its source, and it can be consumed only once. It is closer to an assembly line that elements travel along. Each stage is a lambda or method reference ([[c1-lambdas]], [[c1-method-references]]) whose type is one of the functional interfaces from [[c1-functional-interfaces]].

Streams show up in nearly every modern Java codebase: mapping database entities to Data Transfer Objects (DTOs), grouping records for reports, validating batches of input, and building lookup maps. They also come with a few traps — laziness, single use, side effects and parallelism — that this lesson explains.

## Before you start

- **Lambdas and method references** — the stages of a pipeline are lambdas. See [[c1-lambdas]].
- **Functional interfaces** — `Predicate`, `Function`, `Consumer`, `Supplier`, `BinaryOperator`. See [[c1-functional-interfaces]].
- **Collections** — `List`, `Set`, `Map` and their behaviour. See [[c1-list-set-map]].
- **Optional** — some terminal operations return one. See [[c1-optional]].

## The intuition

Picture a factory conveyor belt. Items come off a pallet (the **source**), pass through stations that inspect, reject or reshape them (the **intermediate operations**), and arrive at a packing station that produces one finished product (the **terminal operation**): a box of items, a count, a total.

Two details of this factory matter. First, the belt does not move until someone stands at the packing station: building the line does nothing by itself. Second, items travel one at a time through all stations, not as a batch through station one then station two. If the packing station only needs the first three items, the belt stops after three. Both details have exact counterparts in streams, and both are where beginners are most often surprised.

## Anatomy of a pipeline

Every stream pipeline has three parts:

1. **A source** that produces elements.
2. **Zero or more intermediate operations**, each returning a new stream.
3. **Exactly one terminal operation**, which runs the pipeline and produces a result or side effect.

Common sources:

| Source | Example |
|---|---|
| Any `Collection` | `list.stream()`, `set.parallelStream()` |
| Arrays | `Arrays.stream(arr)`, `Arrays.stream(intArr)` gives an `IntStream` |
| Explicit values | `Stream.of("a", "b")`, `Stream.empty()`, `Stream.ofNullable(x)` (Java 9+) |
| Number ranges | `IntStream.range(0, 5)` (0–4), `IntStream.rangeClosed(1, 5)` (1–5) |
| Generators | `Stream.iterate(1, x -> x * 2)`, `Stream.iterate(1, x -> x < 100, x -> x * 2)` (Java 9+), `Stream.generate(Math::random)` |
| Text and files | `"abc".chars()`, `str.lines()` (Java 11+), `Files.lines(path)`, `pattern.splitAsStream(s)` |
| Maps | `map.entrySet().stream()` — maps are not collections, so go through a view |

`iterate` and `generate` can be **infinite**; they are safe only with a later short-circuiting operation such as `limit` or `takeWhile`.

## Intermediate vs terminal operations {#c1-intermediate-terminal}

Stream operations come in two kinds. An **intermediate operation** (such as `filter`, `map` or `sorted`) returns a new stream and does no work yet; it only adds a stage to the pipeline. A **terminal operation** (such as `toList`, `count`, `forEach` or `reduce`) returns something that is not a stream — a value, a collection, an `Optional`, or nothing — and it is what actually pulls elements through the pipeline. Without a terminal operation, nothing runs.

### Laziness: nothing happens until the terminal operation

```java title="Lazy.java"
import java.util.*;
import java.util.stream.*;

public class Lazy {
    public static void main(String[] args) {
        Stream<String> s = Stream.of("a", "bb", "ccc")
            .filter(x -> {
                System.out.println("filter " + x);
                return x.length() > 1;
            });
        System.out.println("pipeline built, nothing filtered yet");
        System.out.println(s.toList());
    }
}
```

```output
pipeline built, nothing filtered yet
filter a
filter bb
filter ccc
[bb, ccc]
```

The filter lambda did not run when `filter` was called. Calling an intermediate operation only records the stage. The terminal `toList()` started the flow.

### Vertical execution: one element at a time

Intermediate stages are fused: each element goes through the whole chain before the next element starts. Beginners often expect "filter everything, then map everything"; that is not what happens.

```java title="Vertical.java"
import java.util.*;
import java.util.stream.*;

public class Vertical {
    public static void main(String[] args) {
        List<String> out = Stream.of("one", "two", "three", "four")
            .peek(x -> System.out.println("source " + x))
            .filter(x -> x.length() > 3)
            .peek(x -> System.out.println("  passed " + x))
            .map(String::toUpperCase)
            .limit(1)
            .toList();
        System.out.println(out);
    }
}
```

```output
source one
source two
source three
  passed three
[THREE]
```

Trace it: `one` fails the filter, `two` fails, `three` passes and is mapped, and `limit(1)` is now satisfied, so the pipeline stops. `four` is never read from the source. This is **short-circuiting**, and it is why `Stream.iterate(1, x -> x + 1).filter(...).findFirst()` terminates even though the source is infinite. (`peek` is used here only to observe execution; see the warning about it below.)

```mermaid title="Each element travels the whole pipeline before the next starts"
sequenceDiagram
  participant Src as source
  participant F as filter
  participant M as map
  participant L as limit(1)
  participant T as toList
  Src->>F: one
  F-->>Src: rejected
  Src->>F: two
  F-->>Src: rejected
  Src->>F: three
  F->>M: three
  M->>L: THREE
  L->>T: THREE
  L-->>Src: done, stop pulling
```

### Stateless vs stateful intermediate operations

Most intermediate operations are **stateless**: they handle each element without knowing about others (`filter`, `map`, `flatMap`, `peek`, `mapToInt`). Some are **stateful**: they need to remember elements already seen. `distinct` keeps a set of seen elements; `sorted` must see *every* element before emitting the first, because the smallest might be last. `limit` and `skip` keep a counter.

`sorted` breaks the one-at-a-time picture: it acts as a barrier that buffers the entire upstream before anything flows downstream. On an infinite stream, `sorted()` never finishes. In parallel streams, stateful operations also need extra coordination, which is part of why they are slower in parallel.

### Reference tables

| Intermediate | Purpose | Notes |
|---|---|---|
| `filter(Predicate)` | keep matching elements | stateless |
| `map(Function)` | transform each element | stateless |
| `flatMap(Function<T, Stream<R>>)` | one element to zero or more | flattens nested structures |
| `mapMulti` (Java 16+) | imperative alternative to `flatMap` | pushes outputs to a consumer |
| `mapToInt` / `mapToLong` / `mapToDouble` / `boxed` | switch between object and primitive streams | avoids boxing |
| `distinct()` | remove duplicates by `equals` | stateful |
| `sorted()` / `sorted(Comparator)` | order elements | stateful barrier |
| `limit(n)` / `skip(n)` | slice by count | short-circuiting (`limit`) |
| `takeWhile` / `dropWhile` (Java 9+) | slice by condition | stop at first failure |
| `peek(Consumer)` | observe elements | for debugging only |

| Terminal | Returns | Short-circuits |
|---|---|---|
| `toList()` (Java 16+), `collect(...)`, `toArray()` | collection or array | no |
| `forEach`, `forEachOrdered` | nothing | no |
| `count()`, `sum()`, `average()`, `min`, `max` | number or `Optional` | no |
| `reduce(...)` | value or `Optional` | no |
| `anyMatch`, `allMatch`, `noneMatch` | `boolean` | yes |
| `findFirst`, `findAny` | `Optional` | yes |

The match operations follow logic: `allMatch` on an empty stream is `true` and `anyMatch` on an empty stream is `false`, because there is no counterexample and no example respectively.

### A stream can be used only once

After a terminal operation the stream is **consumed**. Calling another operation on the same object throws `IllegalStateException`:

```java title="Once.java"
import java.util.stream.*;

public class Once {
    public static void main(String[] args) {
        Stream<String> s = Stream.of("x", "y");
        System.out.println(s.count());
        try {
            s.forEach(System.out::println);
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

```output
2
stream has already been operated upon or closed
```

The fix is to create a new stream from the source each time (`list.stream()` is cheap), or to pass around a `Supplier<Stream<T>>` if the source must be rebuilt.

### Don't rely on side effects in intermediate operations

Because of laziness and short-circuiting, intermediate lambdas may run for fewer elements than you expect, or not at all. Since Java 9, `count()` may skip the pipeline entirely when it can compute the size from the source: `List.of(1, 2, 3).stream().peek(System.out::println).count()` prints nothing and returns 3. Keep intermediate lambdas free of side effects; use `peek` only for temporary debugging.

## Mapping, flattening and slicing

`map` produces exactly one output per input. `flatMap` produces a *stream* per input and concatenates them, which is what you want for nested data:

```java title="Flat.java"
import java.util.*;
import java.util.stream.*;

public class Flat {
    record Order(String id, List<String> items) {}

    public static void main(String[] args) {
        List<Order> orders = List.of(
            new Order("o1", List.of("pen", "ink")),
            new Order("o2", List.of()),
            new Order("o3", List.of("pen", "pad")));

        List<String> items = orders.stream()
            .flatMap(o -> o.items().stream())
            .distinct()
            .toList();
        System.out.println(items);

        System.out.println(Stream.of(1, 2, 3, 10, 4).takeWhile(x -> x < 5).toList());
        System.out.println(Stream.of(1, 2, 3, 10, 4).filter(x -> x < 5).toList());
    }
}
```

```output
[pen, ink, pad]
[1, 2, 3]
[1, 2, 3, 4]
```

With `map`, the first pipeline would have produced a `Stream<Stream<String>>`. Note the difference between `takeWhile`, which stops at the first failing element, and `filter`, which checks every element.

## Reducing and primitive streams

`reduce` combines all elements into one value with an **associative** binary operation:

- `reduce(identity, op)` returns a value; `identity` must be a true neutral element (`0` for `+`, `1` for `*`, `""` for concatenation).
- `reduce(op)` returns an `Optional`, empty if the stream was empty.
- `reduce(identity, accumulator, combiner)` handles a result type different from the element type, mainly for parallel streams.

For numbers, **primitive streams** — `IntStream`, `LongStream`, `DoubleStream` — are both faster and more convenient. They hold raw primitives (no `Integer` objects) and offer `sum()`, `average()`, `max()` and `summaryStatistics()` directly. Convert with `mapToInt` and back with `boxed()` or `mapToObj`.

```java title="Numbers.java"
import java.util.*;
import java.util.stream.*;

public class Numbers {
    public static void main(String[] args) {
        List<String> words = List.of("stream", "map", "filter", "reduce");

        int total = words.stream().mapToInt(String::length).sum();
        OptionalDouble avg = words.stream().mapToInt(String::length).average();
        IntSummaryStatistics st = words.stream().mapToInt(String::length).summaryStatistics();
        int product = IntStream.rangeClosed(1, 5).reduce(1, (a, b) -> a * b);
        Optional<String> longest = words.stream().reduce((a, b) -> a.length() >= b.length() ? a : b);

        System.out.println(total + " " + avg.getAsDouble());
        System.out.println(st);
        System.out.println(product + " " + longest.get());
    }
}
```

```output
21 5.25
IntSummaryStatistics{count=4, sum=21, min=3, average=5.250000, max=6}
120 stream
```

`average()` returns an `OptionalDouble` because the average of nothing is undefined. `longest` picks `"stream"` over the equally long `"filter"` because the lambda keeps `a` on ties and the stream is ordered.

## Collectors {#c1-collectors}

A **collector** is a recipe that tells the terminal operation `collect` how to gather a stream's elements into a final result — a list, a set, a map, a string, a number or a nested grouping. The class `java.util.stream.Collectors` provides ready-made collectors through static factory methods. Usually you write `import static java.util.stream.Collectors.*;` and then `stream.collect(groupingBy(...))`.

Under the hood, a `Collector<T, A, R>` is four functions: a **supplier** that creates an empty mutable container of type `A` (for example a new `ArrayList`), an **accumulator** that adds one element to the container, a **combiner** that merges two containers (used when parallel threads each fill their own), and a **finisher** that converts the container to the result type `R`. This design is called **mutable reduction**: rather than creating a new value for every element as `reduce` would, it fills one container per thread and merges at the end.

### Collecting into collections

| Collector | Result | Notes |
|---|---|---|
| `toList()` | `List<T>` | No guarantee about mutability; currently an `ArrayList` |
| `stream.toList()` (Java 16+) | unmodifiable `List<T>` | Allows `null` elements; not a `Collector`, a terminal method |
| `toUnmodifiableList()` (Java 10+) | unmodifiable `List<T>` | Throws on `null` elements |
| `toSet()`, `toUnmodifiableSet()` | `Set<T>` | Duplicates removed |
| `toCollection(TreeSet::new)` | the collection you choose | When you need a specific type |
| `joining(", ", "[", "]")` | `String` | Elements must be `CharSequence` |

The difference between `stream.toList()` and `collect(Collectors.toList())` matters: calling `add` on the former throws `UnsupportedOperationException`. If you need to modify the result afterwards, use `toCollection(ArrayList::new)`.

### toMap and its duplicate-key trap

`toMap(keyFn, valueFn)` builds a map. If two elements produce the same key, it throws `IllegalStateException` ("Duplicate key"). Supply a **merge function** as the third argument to decide what happens instead, and a map factory as the fourth if you need a particular map type. `toMap` also throws `NullPointerException` if a value is `null`, because it uses `Map.merge` internally.

```java title="ToMap.java"
import java.util.*;
import java.util.stream.*;

public class ToMap {
    record Product(String sku, String name, int stock) {}

    public static void main(String[] args) {
        List<Product> rows = List.of(
            new Product("A1", "pen", 5), new Product("B2", "pad", 3),
            new Product("A1", "pen", 7));

        try {
            rows.stream().collect(Collectors.toMap(Product::sku, Product::stock));
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }

        Map<String, Integer> stock = rows.stream()
            .collect(Collectors.toMap(Product::sku, Product::stock, Integer::sum, TreeMap::new));
        System.out.println(stock);
    }
}
```

```output
Duplicate key A1 (attempted merging values 5 and 7)
{A1=12, B2=3}
```

### groupingBy and partitioningBy

`groupingBy(classifier)` puts elements into a `Map<K, List<T>>`, keyed by whatever the classifier returns. Its real power is the optional **downstream collector**: a second collector applied to each group's elements. Instead of lists, you can count each group, sum it, take its maximum, or group it again. The three-argument form also takes a map factory, for example `TreeMap::new` to get sorted keys (the default is a `HashMap`, whose order is unspecified).

`partitioningBy(predicate)` is a special grouping into exactly two groups, keyed `false` and `true`. Both keys are always present, even if a group is empty — unlike `groupingBy`, which only creates keys it sees.

```java title="Grouping.java"
import java.util.*;
import java.util.stream.*;
import static java.util.stream.Collectors.*;

public class Grouping {
    record Emp(String name, String dept, int salary) {}

    public static void main(String[] args) {
        List<Emp> emps = List.of(
            new Emp("Ana", "eng", 120), new Emp("Bo", "eng", 90),
            new Emp("Cy", "ops", 70), new Emp("Di", "sales", 85),
            new Emp("Ed", "ops", 65));

        Map<String, Long> headcount = emps.stream()
            .collect(groupingBy(Emp::dept, TreeMap::new, counting()));
        Map<String, Integer> payroll = emps.stream()
            .collect(groupingBy(Emp::dept, TreeMap::new, summingInt(Emp::salary)));
        Map<String, List<String>> names = emps.stream()
            .collect(groupingBy(Emp::dept, TreeMap::new, mapping(Emp::name, toList())));
        Map<String, Optional<Emp>> top = emps.stream()
            .collect(groupingBy(Emp::dept, TreeMap::new,
                maxBy(Comparator.comparingInt(Emp::salary))));
        Map<Boolean, List<String>> highPaid = emps.stream()
            .collect(partitioningBy(e -> e.salary() >= 100, mapping(Emp::name, toList())));

        System.out.println(headcount);
        System.out.println(payroll);
        System.out.println(names);
        top.forEach((d, e) -> System.out.println(d + " -> " + e.get().name()));
        System.out.println(highPaid);
    }
}
```

```output
{eng=2, ops=2, sales=1}
{eng=210, ops=135, sales=85}
{eng=[Ana, Bo], ops=[Cy, Ed], sales=[Di]}
eng -> Ana
ops -> Cy
sales -> Di
{false=[Bo, Cy, Di, Ed], true=[Ana]}
```

Read each line as "group by department, then for each group, *downstream*". `counting()` returns `Long`, which is why `headcount` is `Map<String, Long>`. `maxBy` returns `Optional<Emp>` because, as a general collector, it cannot assume a group is non-empty, even though `groupingBy` never creates empty groups; wrap it in `collectingAndThen(maxBy(...), Optional::get)` to unwrap.

### Other useful collectors

- **Statistics:** `counting()`, `summingInt`, `averagingDouble`, `summarizingInt` (count, sum, min, average, max in one pass), `minBy`, `maxBy`.
- **Adapters:** `mapping(fn, downstream)`, `filtering(pred, downstream)` and `flatMapping(fn, downstream)` (Java 9+) transform elements inside a group; `collectingAndThen(downstream, finisher)` post-processes a result.
- **Combining:** `teeing(c1, c2, merger)` (Java 12+) runs two collectors over the same stream and merges their results, for example min and max in one pass.
- **General:** `reducing(...)`, and `Collector.of(supplier, accumulator, combiner, finisher)` to write your own.

```java title="Teeing.java"
import java.util.*;
import java.util.stream.*;
import static java.util.stream.Collectors.*;

public class Teeing {
    public static void main(String[] args) {
        List<Integer> temps = List.of(18, 25, 21, 30, 16);
        String range = temps.stream().collect(teeing(
            minBy(Integer::compare),
            maxBy(Integer::compare),
            (min, max) -> min.get() + ".." + max.get()));
        String joined = temps.stream().map(String::valueOf).collect(joining(", ", "[", "]"));
        System.out.println(range + " " + joined);
    }
}
```

```output
16..30 [18, 25, 21, 30, 16]
```

### Choosing a collector

Start from the shape of the result you want. A flat list: `toList()`. A lookup by unique key: `toMap` (with a merge function if keys can repeat). Buckets: `groupingBy`, with a downstream for what each bucket should contain. Two buckets by a condition: `partitioningBy`. A single summary number: a primitive stream's `sum`/`average`, or `summarizingInt`. A string: `joining`. If you find yourself calling `forEach` and adding to an outside map, there is almost always a collector that does it correctly — including in parallel.

## Parallel streams

`collection.parallelStream()` or `stream.parallel()` asks the library to split the source into chunks, process them on several threads, and combine the results. By default the work runs on the **common `ForkJoinPool`**, which has one fewer thread than the number of available processors and is shared by the whole Java Virtual Machine (JVM).

Parallelism helps only when all of these hold: plenty of data (typically tens of thousands of elements or more), CPU-heavy work per element, a source that splits cheaply (`ArrayList`, arrays, `IntStream.range` — not `LinkedList` or `Stream.iterate`), operations that are stateless and associative, and no ordering requirement. Otherwise splitting and merging cost more than they save. Measure before switching.

Parallel streams also expose side-effect bugs. This classic mistake loses elements or throws:

```java
List<Integer> out = new ArrayList<>();
IntStream.range(0, 10_000).parallel().forEach(out::add);   // data race on ArrayList
```

Several threads call `ArrayList.add` at once and overwrite each other's writes, so `out.size()` is often below 10,000 (the exact result varies between runs). The fix is to let the stream build the result: `IntStream.range(0, 10_000).parallel().boxed().toList()` is correct, because each thread fills its own container and the collector combines them.

In parallel, `forEach` processes elements in no particular order; `forEachOrdered` and `findFirst` preserve encounter order at a cost; `findAny` may return any element. Blocking I/O (HTTP calls, database queries) inside a parallel stream ties up the shared common pool and starves unrelated code that uses it; use an executor or virtual threads for I/O concurrency instead.

## How it works internally

Each intermediate call creates a new pipeline stage object (internally, subclasses of `AbstractPipeline` such as `StatelessOp` and `StatefulOp`) linked to the previous one. Nothing else happens. When the terminal operation runs, the library walks the chain backwards and wraps each stage's logic into a **`Sink`** — an object with `begin`, `accept(element)`, `end` and `cancellationRequested` methods — so the whole pipeline becomes one nested chain of sinks. Then it obtains a **`Spliterator`** (a "splittable iterator") from the source and pushes elements into the first sink, one by one. `filter`'s sink calls the next sink's `accept` only for matching elements; `sorted`'s sink buffers everything until `end`; short-circuiting operations make `cancellationRequested` return `true`, which stops the source.

Stream flags such as `SIZED`, `DISTINCT`, `SORTED` and `ORDERED`, reported by the spliterator, let the library skip work: `distinct()` on a `Set`'s stream is a no-op, and `count()` on a sized source with no filtering returns the size without traversal. For parallel execution, the spliterator's `trySplit()` divides the source in two recursively, each half becomes a fork/join task, and results are merged with the collector's combiner. A source that splits poorly (a linked list must be walked to find its middle) cannot be parallelised efficiently.

## In real systems

- **Entity to DTO mapping:** `users.stream().map(UserDto::from).toList()` in a Spring service.
- **Building indexes:** `products.stream().collect(toMap(Product::id, Function.identity()))` to replace repeated linear searches with map lookups.
- **Reporting:** `groupingBy` with `summingLong` or `summarizingDouble` to compute totals per day, customer or region.
- **Validation:** `requests.stream().filter(Predicate.not(Request::isValid)).map(Request::id).toList()` to collect all invalid ids at once.
- **Files:** `try (Stream<String> lines = Files.lines(path)) { ... }` — `Files.lines` holds an open file handle, so it must be closed, ideally with try-with-resources ([[c1-try-with-resources]]). Collection-based streams need no closing.

## Trade-offs and alternatives

Streams make transformation code declarative and composable, make grouping and summarising one-liners, and give laziness and short-circuiting for free. Their costs: stack traces are long and full of library frames; debugging needs `peek` or breakpoints inside lambdas; checked exceptions do not fit the lambdas; and for small collections a stream has slightly more overhead than a loop (rarely significant). A loop is still the better tool when you need to `break` or `return` early from the enclosing method, update several variables at once, mutate elements in place by index, or when the logic is so stateful that a pipeline would hide it.

## Common mistakes

- **Reusing a stream.** The second terminal operation throws `IllegalStateException`. Create a new one from the source.
- **Forgetting the terminal operation.** `list.stream().map(this::save);` does nothing. Add a terminal operation, or better, use a loop for side effects.
- **Modifying the source while streaming.** Adding to or removing from an `ArrayList` during its stream typically throws `ConcurrentModificationException`. Collect first, then modify; or use `removeIf`.
- **Mutating outside collections from `forEach`/`map`.** Breaks in parallel and hides intent. Use a collector.
- **`toMap` without a merge function** when keys can repeat; and `toMap` with `null` values. Add a merge function; filter or map out nulls.
- **Expecting `stream.toList()` to be mutable.** It is not; use `toCollection(ArrayList::new)`.
- **Boxing in numeric code.** `map(x -> x * 2)` on `Stream<Integer>` boxes each result; use `mapToInt`.
- **Infinite streams with a stateful barrier.** `Stream.iterate(...).sorted().limit(5)` never ends; `limit` must come before `sorted`.
- **Assuming `parallelStream` is faster.** It often is not, and it multiplies the impact of side effects.

## Interview perspective

**"Intermediate versus terminal operations?"** Intermediate ones are lazy and return streams; terminal ones trigger execution and return a non-stream result. Strong answers mention vertical (per-element) execution, short-circuiting, and stateful operations like `sorted` acting as barriers.

**"Collection versus stream?"** A collection stores data and can be iterated many times; a stream computes on demand, stores nothing, does not modify its source and can be consumed once.

**"`map` versus `flatMap`?"** One-to-one versus one-to-many with flattening.

**"How would you count orders per customer?"** `groupingBy(Order::customer, counting())`, and note the `Long` value type.

**Follow-ups.** "When would you use a parallel stream?" — large, CPU-bound, easily split, stateless, measured. "What does `toMap` do on duplicate keys?" — throws unless you pass a merge function. "Why is `peek` risky?" — it may not run for every element, or at all.

```quiz
Q: What does `Stream.of(1, 2, 3, 4).filter(x -> { System.out.print(x); return x > 1; }).findFirst()` print?
- [ ] `1234`
- [x] `12`
- [ ] `2`
- [ ] Nothing, because `findFirst` is lazy
> Elements flow one at a time. `1` is tested and rejected, `2` is tested and accepted, and `findFirst` is satisfied, so `3` and `4` are never pulled from the source. `findFirst` is a terminal operation, so the pipeline does run.
```

```quiz
Q: Which is a stateful intermediate operation that must see every element before emitting any?
- [ ] `filter`
- [ ] `map`
- [x] `sorted`
- [ ] `limit`
> `sorted` cannot know the smallest element until it has seen all of them, so it buffers the whole upstream. `limit` is stateful (it counts) but can emit elements immediately; `filter` and `map` are stateless.
```

```quiz
Q: `people.stream().collect(Collectors.toMap(Person::city, Person::name))` throws `IllegalStateException`. Why?
- [ ] A person's name is null
- [x] Two people share a city, and no merge function was given
- [ ] `toMap` cannot be used on a sequential stream
- [ ] The map must be declared as a `TreeMap`
> `toMap` without a merge function treats a repeated key as an error and throws `IllegalStateException: Duplicate key`. A null value would cause a `NullPointerException` instead. Pass a third argument, or use `groupingBy` if you want every name per city.
```

```quiz
Q: What is the type of `emps.stream().collect(groupingBy(Emp::dept, counting()))`?
- [ ] `Map<String, Integer>`
- [x] `Map<String, Long>`
- [ ] `Map<String, List<Emp>>`
- [ ] `Map<Emp, Long>`
> The key comes from the classifier (`String` department) and the value from the downstream collector. `counting()` produces a `Long`, a common compile error when people declare `Integer`. Without a downstream, the value would be `List<Emp>`.
```

## Practice

1. Given a list of sentences, produce the ten most frequent words (lower-cased) with their counts, sorted by count descending then alphabetically. Use `flatMap`, `groupingBy` and `counting`.
2. Rewrite three loops from a codebase you know as streams, and one stream as a loop. For each, note which version is clearer and why.
3. Use `partitioningBy` to split numbers 1–20 into primes and non-primes, with each side counted.
4. Demonstrate the parallel `ArrayList` race described above, run it a few times, record the sizes, then fix it with `toList()`.
5. Write a custom `Collector` with `Collector.of` that collects strings into a `StringBuilder` separated by `|`.

## Quick revision {#quick-revision}

- Pipeline = source → zero or more intermediate ops → one terminal op. Streams store nothing, don't modify the source, and are single-use.
- Intermediate ops are lazy and return a stream; the terminal op triggers execution.
- Execution is per element through the whole chain; short-circuiting ops (`limit`, `findFirst`, `anyMatch`, `takeWhile`) stop early.
- Stateful ops: `distinct`, `sorted` (full barrier), `limit`, `skip`.
- `map` one-to-one; `flatMap` one-to-many then flatten.
- Primitive streams (`IntStream` etc.) avoid boxing; `sum`, `average`, `summaryStatistics`.
- `reduce` needs an associative op and a true identity; no identity gives `Optional`.
- `stream.toList()` is unmodifiable; `Collectors.toList()` makes no mutability promise.
- `toMap` throws on duplicate keys without a merge function and on null values.
- `groupingBy(classifier, [mapFactory], downstream)`; `partitioningBy` always has `true` and `false` keys.
- Downstreams: `counting` (Long), `summingInt`, `mapping`, `filtering`, `maxBy` (Optional), `collectingAndThen`, `teeing`.
- Parallel streams use the common `ForkJoinPool`; only for large, CPU-bound, splittable, side-effect-free work.
- Close streams from `Files.lines`; keep intermediate lambdas side-effect free; `peek` for debugging only.

## Key takeaways {#key-takeaways}

- A stream describes *what* to compute; the terminal operation decides *when*, and elements flow through one at a time.
- Intermediate operations are lazy, terminal operations run the pipeline, and a stream can be consumed only once.
- Collectors are the right way to build lists, maps, groupings and summaries — never by mutating an outside collection.
- Use `groupingBy` with a downstream collector for reports, and remember `toMap`'s duplicate-key behaviour.
- Prefer primitive streams for numeric work.
- Parallel streams are an optimisation to measure, not a default.
