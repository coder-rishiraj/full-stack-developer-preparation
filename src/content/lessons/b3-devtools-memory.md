---
summary: The Memory panel shows what is living in a page's JavaScript heap and why it is still alive. You will learn the panel's profiling types, how to read a heap snapshot's sizes and retainer paths, and a repeatable method for finding memory leaks such as detached DOM nodes and forgotten listeners.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why reachable objects stay in memory and what a leak looks like in a garbage-collected language
  - Choose between heap snapshots, allocation timelines and allocation sampling for a memory question
  - Interpret shallow size, retained size, distance and the retainers pane in a heap snapshot
  - Apply the three-snapshot comparison technique to find objects that leak per action
  - Diagnose and fix detached DOM nodes, forgotten listeners and unbounded caches
---

## Introduction

JavaScript manages memory for you. You create objects, and a **garbage collector (GC)** frees them when nothing can use them any more. So how can a JavaScript page leak memory? Because "nothing can use them" has a precise meaning: an object is kept as long as it is **reachable** — there is a chain of references to it from a **root**, such as the global object, the current call stack, or a DOM node in the document. If your code keeps a reference to something it no longer needs, the GC must assume it is still needed. That forgotten reference is a **memory leak**.

Leaks matter most in long-lived pages: single-page applications, dashboards left open all day, editors. Each navigation or opened dialog leaves a little behind, memory climbs to hundreds of megabytes, GC pauses grow longer, the page slows, and on phones the tab is eventually killed. The **Memory panel** in Chrome DevTools lets you see the heap, find what is growing, and follow the chain of references that keeps it alive.

## Before you start

- **Garbage collection** — reachability and how V8 collects. See [[b1-garbage-collection]].
- **Closures** — a closure keeps its captured variables alive. See [[b1-closures]] and [[b1-closure-memory]].
- **Common leak patterns** — see [[b1-memory-leaks]] and [[b1-weakmap]].
- **The DevTools layout** — see [[b3-devtools-overview]].

## The intuition

Picture the heap as balloons tied together by strings, with a few strings tied to fixed hooks on the wall (the roots). The garbage collector cuts loose every balloon not connected to a hook, directly or through other balloons. A leak is a balloon you meant to let go, still tied by one string you forgot. The Memory panel lets you pick any balloon and trace its strings back to the wall: that path tells you which piece of code to change.

## Is there a leak at all?

Before taking snapshots, confirm that memory grows. Two quick tools:

- The **Performance panel** with the **Memory** checkbox records a JS heap graph over time. Repeat an action (open and close a dialog) ten times. If the heap returns to roughly the same level after each GC, there is no leak; if the floor rises step by step, there is.
- The **Performance monitor** (Command menu, `Cmd/Ctrl+Shift+P`, "Show Performance monitor") shows live JS heap size and DOM node count. A DOM node count that keeps rising after you close views is a strong sign of detached nodes.

Memory that grows and then drops in a sawtooth is normal: allocations accumulate until a GC runs. Only a rising *floor* is a leak. The Memory panel's trash-can button (**Collect garbage**) forces a GC so you can see the floor.

## The Memory panel's profiling types

Open **Memory** in DevTools. It offers several profile types:

| Type | What it records | Cost | Best for |
|---|---|---|---|
| **Heap snapshot** | Every object in the heap at one moment, with references between them | Pauses the page; snapshot can be hundreds of MB | Finding what is retained and why |
| **Allocation instrumentation on timeline** | Every allocation over a period, with which ones are still alive at the end | High overhead | Seeing *when* leaked objects were created |
| **Allocation sampling** | A sample of allocations with their call stacks | Low overhead; usable on long sessions | Finding which functions allocate the most memory |
| **Detached elements** (recent Chrome) | DOM nodes removed from the document but still referenced | Low | A quick check for detached DOM leaks |

The bottom of the panel also shows the heap size of each JavaScript context (the main page, iframes, workers), so you can select which one to profile.

In the allocation timeline, blue bars are allocations still alive at the end of the recording and grey bars are allocations that were collected. Blue bars that appear every time you repeat an action are your leak; selecting a bar's time range filters the object list to those allocations, and each one shows the stack that created it.

## Heap Snapshots {#b3-devtools-heap-snapshot}

A **heap snapshot** is a complete picture of the JavaScript heap at one moment: every object, its size, and every reference between objects. Taking one (select **Heap snapshot**, click **Take snapshot**) first runs a full garbage collection, so everything in the snapshot was reachable at that moment. That makes a snapshot the right tool for the question "why is this object still alive?".

### The views

A snapshot can be shown in four views, chosen from the drop-down above the table:

- **Summary** groups objects by constructor name: `Array`, `Object`, `HTMLDivElement`, your own classes such as `ChatMessage`, and internal groups such as `(string)`, `(closure)`, `(compiled code)`, `(array)` and `(system)`. Expanding a group lists its instances, each with an id like `@12345`.
- **Comparison** shows the difference between two snapshots: how many objects of each constructor were added (`# New`), deleted (`# Deleted`), and the size change. This is the main leak-hunting view.
- **Containment** shows the heap as a tree starting from roots (global objects, GC roots), useful for exploring what a particular global holds.
- **Statistics** shows a chart of memory by type (code, strings, arrays, typed arrays, system objects).

The class filter box filters by constructor name. Typing `Detached` lists DOM nodes that are no longer in the document but are still reachable; depending on the Chrome version they appear as `Detached HTMLDivElement` or `Detached <div>`.

### Sizes and distance

Every row has columns that are easy to misread:

**Shallow size** is the memory the object itself occupies: its header and its own fields. A plain object with three properties is a few dozen bytes, regardless of what those properties point to. Large shallow sizes come from strings, arrays' backing stores and typed arrays.

**Retained size** is the memory that would be freed if this object were deleted, meaning the object plus everything that is reachable *only* through it. An array of 100,000 strings has a small shallow size per element but a retained size of megabytes, because removing the array frees all the strings. When hunting leaks, sort by retained size: the object at the top of a large retained size is usually the one to fix.

**Distance** is the number of references in the shortest path from a GC root. A distance far larger than its siblings' can hint at an object held through an unusual path.

### Reading retainers

Select an object and the bottom pane, **Retainers**, shows what references it, then what references that, up to a root. Read it bottom-up as a sentence. For example:

```text title="Retainers pane (abridged)"
Detached <div> @48211
  ▸ bigNode in system / Context @48190
    ▸ context in function onMessage() @48170
      ▸ [1] in Set @21004
        ▸ listeners in system / Context @20990
          ▸ context in function emit() @20980
            ▸ bus in Window / http://localhost:5173 @3
```

This says: the detached `<div>` is captured by a closure's **Context** (the variables a closure keeps alive), that closure is the function `onMessage`, which is element `[1]` of a `Set` named `listeners`, which is captured by `emit`, which is reachable from the global `bus`. The fix is not in the `<div>` code; it is that `onMessage` was never removed from `listeners`. `system / Context` entries are how closures appear in snapshots, which is why named functions make retainer paths much easier to read than anonymous arrow functions.

Entries shown in grey or labelled as weak references (from `WeakMap`, `WeakRef`, or internal weak links) do not keep the object alive; ignore them and follow the strong path.

### The three-snapshot technique

Comparing two snapshots shows everything that changed, including caches and lazily created objects that are not leaks. A more reliable procedure:

1. Load the page, perform the action once (to warm caches and lazy code), and take **snapshot 1**.
2. Perform the action (for example, open and close a dialog) a fixed number of times, say 5. Take **snapshot 2**.
3. Perform it another 5 times. Take **snapshot 3**.
4. Select snapshot 3 and in the Summary view's filter choose **Objects allocated between Snapshot 1 and Snapshot 2**.

Those are objects created during the first batch and still alive after the second. Legitimate one-off allocations would have been made in the warm-up. Look for counts that are multiples of 5 (one per action): 5 `ChatPanel` objects, 5 detached `<div>` trees, 10 closures. Then follow their retainers.

### Snapshots and privacy

A heap snapshot contains every string in the heap: tokens, user data, message contents. Treat a `.heapsnapshot` file like a database dump; do not attach production snapshots to public bug reports.

## Worked example: a listener leak

This is the pattern behind most single-page-app leaks. A widget subscribes to an event bus when mounted and returns an unmount function, but the unmount function does not unsubscribe.

```js title="bus-leak.js"
// A tiny event bus, like many apps have
const listeners = new Set();
const bus = {
  on(fn) { listeners.add(fn); return () => listeners.delete(fn); },
  emit(msg) { for (const fn of listeners) fn(msg); },
};

function mountWidget(id, cleanUp) {
  const bigBuffer = new Array(100_000).fill(id); // data the widget holds
  const off = bus.on(msg => { if (msg === id) console.log(bigBuffer.length); });
  return () => { if (cleanUp) off(); };      // the "unmount" function
}

for (let i = 0; i < 50; i++) mountWidget(i, false)(); // mount + unmount, no cleanup
console.log('leaky listeners:', listeners.size);

listeners.clear();
for (let i = 0; i < 50; i++) mountWidget(i, true)();
console.log('with cleanup:', listeners.size);
```

```output
leaky listeners: 50
with cleanup: 0
```

Each `mountWidget` call creates `bigBuffer` (an array of 100,000 elements, roughly 800 KB on a 64-bit V8 build) and a listener arrow function that captures it. After the first loop, all 50 widgets are "unmounted", yet `listeners` still holds 50 functions, and each closure holds its buffer, so about 40 MB stays reachable from the global `listeners` set. In a heap snapshot, the Summary view would show 50 large `(array)` entries; each array's retainers would lead through `system / Context` to an anonymous function, to the `Set`, to `listeners`. The second loop calls `off()` on unmount, the `Set` empties, and the buffers become unreachable and collectable.

In React the same fix is a cleanup function returned from `useEffect`; in plain DOM code it is `removeEventListener` or an `AbortController` signal passed to `addEventListener`, so one `abort()` removes every listener registered with it.

## Common leak patterns and what they look like

| Pattern | What you see in a snapshot | Fix |
|---|---|---|
| Listener or subscription not removed | Closures retained by a `Set`/array in a bus, store or `EventTarget` | Unsubscribe on unmount; use `AbortController` |
| Detached DOM nodes | `Detached` elements retained by a JS variable, array or closure | Clear references when removing nodes |
| Unbounded cache (`Map` keyed by object or id) | One huge `Map` with a large retained size | Limit size (LRU), or use `WeakMap` when the key is an object whose lifetime should decide the entry's |
| Timers never cleared | Closures retained by `(system)` timer entries | `clearInterval`/`clearTimeout` on teardown |
| Closures capturing more than needed | Large objects in a `Context` of a small long-lived function | Copy only the needed value into the closure |
| Console logging of objects | Objects retained by the DevTools console | Clear the console before snapshots; objects you logged stay reachable while DevTools shows them |

That last row is a measurement trap rather than an app bug: anything you `console.log` while DevTools is open is retained so you can expand it. Clear the console, and avoid logging large objects, when measuring.

## In real systems

Memory work in production usually starts with a symptom: support reports that a dashboard becomes slow after a day, or a mobile web app crashes after long use. Teams reproduce with the action that users repeat, confirm growth in the Performance monitor, and then use the three-snapshot technique. Automated checks exist too: tools such as Meta's open-source MemLab drive a page with Puppeteer, take snapshots before and after an action, and report leaked objects with retainer traces in CI.

For field measurement, `performance.measureUserAgentSpecificMemory()` reports a page's memory usage from real users, but it is only available in cross-origin isolated pages (`Cross-Origin-Opener-Policy` and `Cross-Origin-Embedder-Policy` set) in Chromium browsers. The older `performance.memory` is non-standard, Chrome-only and imprecise.

## Trade-offs and alternatives

Heap snapshots show *why* something is alive but not *when* it was created; the allocation timeline shows creation stacks but slows the page heavily; allocation sampling is cheap but statistical. A typical session uses the Performance monitor to confirm, snapshots to find the retained object and path, and the allocation timeline when you need the creating stack. For Node.js servers, the same snapshot format is produced by `node --inspect` or `v8.writeHeapSnapshot()` and opened in the same Memory panel.

## Common mistakes

- **Calling every increase a leak.** Caches, JIT-compiled code and lazily loaded modules grow once and then stop. Warm up first and look for growth *per repeated action*.
- **Reading shallow size instead of retained size.** The leaking object is often small; what it retains is large.
- **Profiling a development build only.** Development builds of frameworks keep extra debug data; confirm on a production build.
- **Leaving extensions on.** Extensions run in their own contexts but can hold references to page DOM; profile in a clean profile.
- **Fixing the leaked object instead of the retainer.** Setting a variable to `null` in the object's own code does nothing if a listener set still holds it; fix the reference in the retainer path.

## Interview perspective

**"How do you find a memory leak in a single-page app?"** A strong answer is a procedure: reproduce with a repeatable action, confirm a rising floor with the Performance panel or monitor, take three snapshots, filter objects allocated between the first two, sort by retained size, and follow retainers to the reference that should have been removed. Then fix and verify with the same measurement.

**"Shallow versus retained size?"** Shallow is the object's own memory; retained is what would be freed if it were removed, including everything only it keeps alive.

**"What is a detached DOM node?"** A node removed from the document but still referenced from JavaScript, so it and its subtree cannot be collected. Search `Detached` in a snapshot and follow its retainers.

```quiz
Q: A heap snapshot shows an object with a shallow size of 48 bytes and a retained size of 30 MB. What does that tell you?
- [ ] The snapshot is corrupted
- [ ] The object itself is very large
- [x] Removing this object's references would free about 30 MB that only it keeps alive
- [ ] 30 MB of other objects reference this object
> Retained size counts the object plus everything reachable only through it. A tiny object such as a `Map` or a closure context can retain a huge amount, which is why you sort by retained size. The direction matters: it is what this object holds, not what holds it.
```

```quiz
Q: Why does the three-snapshot technique filter for objects allocated between snapshots 1 and 2 but inspect snapshot 3?
- [ ] Snapshot 3 is the only one with retained sizes
- [x] Objects from the first batch that are still alive after a second batch are likely leaks, not one-off allocations
- [ ] Chrome can only compare the first two snapshots
- [ ] Snapshot 1 always contains a GC bug
> Warm-up allocations happen before snapshot 1; temporary objects from the first batch are collected by snapshot 3. What remains from that window was created per action and never released, which is the signature of a leak.
```

```quiz
Q: A closed modal's DOM tree appears as `Detached` in a snapshot, retained through `system / Context` and a function in a `Set` named `listeners`. What is the right fix?
- [ ] Call `element.remove()` again when closing
- [ ] Set the modal's root element to `null` inside the modal code
- [x] Remove the modal's listener from `listeners` when it closes
- [ ] Take the snapshot again after clicking Collect garbage
> The retainer path shows the listener closure keeps the tree alive. Removing the element from the document already happened (it is detached), and nulling one variable does not cut the closure's reference. Collecting garbage changes nothing because snapshots already run a full GC.
```

## Practice

1. Load the bus example into a page (wrap it in a `<script>`), take a heap snapshot, filter by `Array`, and find the retainer path to `listeners`.
2. Write a page that removes an element but keeps it in a global array. Find it with the `Detached` filter, then fix it and confirm it disappears.
3. Open and close a dialog in an app you know five times, using the three-snapshot technique, and list the constructors whose counts are multiples of five.
4. Record **Allocation instrumentation on timeline** while repeating an action and find the stack that creates the blue bars.
5. Replace a `Map` cache keyed by DOM elements with a `WeakMap` and verify with snapshots that removed elements are now collected.

## Quick revision {#quick-revision}

- Leak in a GC language = unneeded object still reachable from a root.
- Confirm first: rising floor in the Performance panel memory graph or Performance monitor (JS heap, DOM nodes).
- Profile types: heap snapshot (why alive), allocation timeline (when created, blue = still alive), allocation sampling (who allocates, low cost), detached elements (recent Chrome).
- Taking a snapshot forces a full GC first.
- Views: Summary (by constructor), Comparison (# New / # Deleted), Containment (from roots), Statistics.
- Shallow size = object itself; retained size = what would be freed if it went; distance = hops from a root.
- Retainers pane read bottom-up; `system / Context` = closure variables; weak references do not retain.
- Three-snapshot technique: warm up, snapshot, N actions, snapshot, N actions, snapshot; filter "allocated between 1 and 2" in snapshot 3.
- Typical leaks: listeners/subscriptions, detached DOM, unbounded caches, timers, over-capturing closures, console-logged objects.
- Snapshots contain all strings in memory; treat them as sensitive.

## Key takeaways {#key-takeaways}

- JavaScript leaks are references you forgot, not memory you failed to free.
- Measure before investigating: only a rising floor across repeated actions is a leak.
- Heap snapshots answer "why is this alive" through retained size and retainer paths.
- The three-snapshot technique separates per-action leaks from warm-up allocations.
- Fix the reference in the retainer chain, usually a listener, cache or timer, and confirm with the same measurement.
- Clear the console and use a clean profile so DevTools and extensions do not distort results.
