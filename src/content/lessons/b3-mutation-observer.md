---
summary: MutationObserver tells you, shortly after the fact, that part of the DOM changed — nodes added or removed, attributes changed, or text edited. You will learn exactly what it reports and when, how to configure it narrowly, and the real situations where watching the DOM is the right answer.
difficulty: intermediate
minutes: 45
objectives:
  - Configure observe() with the right combination of childList, attributes, characterData and subtree
  - Read MutationRecord fields to reconstruct what changed, including old values
  - Explain why callbacks are delivered as a microtask and predict their order relative to promises
  - Use takeRecords and disconnect correctly and avoid feedback loops
  - Decide when DOM observation is justified and when application state should be used instead
---

## Introduction

Usually your own code changes the page, so you already know when it changed. But a lot of code
on real pages reacts to DOM changes it did not cause. A browser extension wants to restyle every
new comment that a site's JavaScript inserts. An analytics script wants to know when a
third-party chat widget finally renders its button. A test wants to wait until a spinner
disappears. A rich-text editor wants to notice that the user typed inside a `contenteditable`
region.

Early browsers offered **mutation events** (`DOMNodeInserted`, `DOMAttrModified` and friends) for
this. They fired synchronously in the middle of every single change, which made the DOM
extremely slow to modify and let a handler change the tree while the browser was still in the
middle of changing it. They are deprecated and have been removed from Chrome (from version 127).

**MutationObserver** is their replacement. You tell it which node to watch and which kinds of
change you care about. The browser records each change as a **MutationRecord** and, once the
current script has finished, hands you all of the records together in one callback. You get a
complete, ordered account of what happened, without slowing down each individual DOM operation.

## Before you start

- **The DOM tree** — nodes, elements, text nodes, attributes. See [[b3-dom-tree-model]].
- **DOM manipulation** — `append`, `remove`, `setAttribute`, `textContent`. See
  [[b3-dom-manipulation]].
- **Microtasks** — what runs after the current task and before rendering. See [[b1-microtasks]]
  and [[b3-task-queue-microtask]].

## The intuition

Think of a court stenographer. They do not interrupt the hearing every time someone speaks; they
write everything down, and at the next recess they hand over a transcript in the order things
were said. MutationObserver works the same way: the "hearing" is your synchronous code, the
"transcript" is the array of records, and the "recess" is the **microtask checkpoint** that
follows the current task.

Two parts of that picture carry over precisely. You get **every** change you subscribed to, in
order, not a summary. And you get them **after** the code that made them, never in the middle.
Where the analogy stops: the stenographer only covers the room you put them in (the observed node
and, with `subtree`, its descendants), and only the kinds of change you asked for.

## A first observer

```js title="first-observer.js"
const list = document.createElement('ul');
document.body.append(list);

const observer = new MutationObserver((records) => {
  console.log('callback with', records.length, 'records');
  for (const r of records) {
    console.log(r.type, 'added:', r.addedNodes.length, 'removed:', r.removedNodes.length);
  }
});
observer.observe(list, { childList: true });

list.append(document.createElement('li'));
list.append(document.createElement('li'));
list.firstChild.remove();
console.log('synchronous code finished');
Promise.resolve().then(() => console.log('earlier microtask'));
setTimeout(() => console.log('timeout'), 0);
```

```output
synchronous code finished
callback with 3 records
childList added: 1 removed: 0
childList added: 1 removed: 0
childList added: 0 removed: 1
earlier microtask
timeout
```

(Output captured with Node 22 and jsdom, which implements the DOM Standard's observer algorithm;
browsers print the same.)

Read the output in order. Nothing is logged during the three DOM operations: the callback does
not run inside `append()`. `synchronous code finished` comes first, proving the callback is
deferred. Then one callback receives all three changes as separate records, in the order they
happened.

Notice that the callback runs **before** the promise callback. The first
mutation, `list.append(...)`, is what queued the observer's microtask. The promise's microtask
was queued afterwards, so it runs afterwards. Microtasks run in the order they were queued, and
MutationObserver uses one microtask per batch, queued at the first mutation. The `setTimeout`
callback is a task, so it waits until all microtasks are done.

## observe Options & Callback {#b3-mo-observe-options}

`observer.observe(target, options)` starts watching `target`. The **options object** decides
which kinds of change produce records. Being precise here is what keeps an observer both correct
and cheap.

### The three kinds of mutation

| Option | Records produced | `record.type` |
|---|---|---|
| `childList: true` | Children of the target added or removed | `'childList'` |
| `attributes: true` | Attributes of the target set, changed or removed | `'attributes'` |
| `characterData: true` | The text of a Text, Comment or ProcessingInstruction node changed | `'characterData'` |

At least one of these must end up `true`, or `observe()` throws a `TypeError`: an observer that
watches nothing is a bug.

### Options that refine the three

- **`subtree: true`** extends the chosen kinds to **all descendants** of the target, not just
  the target itself (or its direct children, for `childList`). Without it, an attribute change on
  a grandchild is invisible.
- **`attributeFilter: ['class', 'aria-expanded']`** limits attribute records to the named
  attributes. Setting it implies `attributes: true`.
- **`attributeOldValue: true`** stores the attribute's previous value in `record.oldValue`.
  Implies `attributes: true`.
- **`characterDataOldValue: true`** stores the previous text in `record.oldValue`. Implies
  `characterData: true`.

Old values are opt-in because keeping them costs memory and copying; most observers only need
to know *that* something changed and can read the current value from the DOM.

`characterData` is easy to misunderstand. It watches changes to the **data of an existing text
node**, such as `textNode.data = 'new'` or a user typing in `contenteditable`. Setting
`element.textContent = 'new'` does something different: it removes the element's children and
inserts a new text node, so it produces a `childList` record on the element, not a
`characterData` record.

### The MutationRecord

Each record describes one change:

| Field | Meaning |
|---|---|
| `type` | `'childList'`, `'attributes'` or `'characterData'` |
| `target` | For `childList`, the parent whose children changed; otherwise the node that changed |
| `addedNodes`, `removedNodes` | `NodeList`s of the nodes added or removed (empty for other types) |
| `previousSibling`, `nextSibling` | The siblings around the inserted or removed nodes, so you can tell where |
| `attributeName`, `attributeNamespace` | Which attribute changed |
| `oldValue` | Previous attribute value or text, only if the matching `…OldValue` option was set |

The full example below uses most of them:

```js title="options-demo.js"
const box = document.createElement('div');
box.id = 'box';
box.className = 'card';
box.innerHTML = '<p>Hello</p>';
document.body.append(box);
const text = box.querySelector('p').firstChild;

const observer = new MutationObserver((records) => {
  for (const r of records) {
    if (r.type === 'attributes') {
      const now = r.target.getAttribute(r.attributeName);
      console.log(`attr ${r.attributeName}: ${r.oldValue} -> ${now}`);
    } else if (r.type === 'characterData') {
      console.log(`text: ${r.oldValue} -> ${r.target.data}`);
    } else {
      console.log(`childList on <${r.target.nodeName.toLowerCase()}>`);
    }
  }
});

observer.observe(box, {
  subtree: true,
  childList: true,
  attributes: true,
  attributeOldValue: true,
  attributeFilter: ['class'],
  characterData: true,
  characterDataOldValue: true,
});

box.className = 'card active';
box.id = 'renamed';             // filtered out by attributeFilter
text.data = 'Hello, world';     // a change inside a descendant text node
box.querySelector('p').append(document.createElement('span'));
```

```output
attr class: card -> card active
text: Hello -> Hello, world
childList on <p>
```

Four changes were made and three records arrived. The `id` change was dropped by
`attributeFilter`. The text edit was seen only because of `subtree: true` (the text node is a
grandchild of `box`), and its old value is available because of `characterDataOldValue`. The
`childList` record's `target` is the `<p>`, the parent whose children changed, not `box`.

Note that the attribute line reads the *current* value with `getAttribute` when the callback
runs. If the class had been changed twice before the callback, both records would show the same
"now" value; only `oldValue` is a true snapshot. When the exact sequence of values matters,
chain the `oldValue`s.

### The callback and its arguments

The callback receives `(records, observer)`. Records arrive in the order the mutations happened,
across every node this observer watches. The second argument lets the callback disconnect or
re-observe without referring to an outer variable.

### Calling observe again

Calling `observe()` again on the **same node** with the same observer replaces that node's
options; it does not add a second registration. Calling it on a **different node** adds another
watched node to the same observer, and all records arrive in one shared callback.

### takeRecords and disconnect

`observer.takeRecords()` synchronously returns the records queued so far and empties the queue,
so the callback will not receive them. `observer.disconnect()` stops all observation and
**discards** any queued records. Together they let you shut down without losing information:

```js title="take-records.js"
const app = document.createElement('div');
document.body.append(app);

const observer = new MutationObserver((records) => {
  console.log('callback saw', records.length);
});
observer.observe(app, { attributes: true });

app.dataset.step = '1';
app.dataset.step = '2';
const flushed = observer.takeRecords();
console.log('flushed', flushed.length, 'before disconnect');
app.dataset.step = '3';
observer.disconnect();
setTimeout(() => console.log('no callback ran'), 0);
```

```output
flushed 2 before disconnect
no callback ran
```

The two `data-step` changes were pulled out by `takeRecords()`. The third change was queued and
then thrown away by `disconnect()`, so the callback never ran. If you are about to disconnect and
the pending changes matter — saving a draft, for example — call `takeRecords()` first and
process the result yourself.

### Avoiding feedback loops

A callback that changes the DOM it observes generates new records, which call the callback
again. If each run makes another change, the page hangs in an endless chain of microtasks (see
[[b1-microtask-starvation]]). Three defences work:

1. **Make changes idempotent**: check whether the work is already done (`if
   (!el.classList.contains('processed'))`) before doing it, so the second pass makes no change.
2. **Narrow the options** so your own changes are not observed — for example, observe
   `childList` while your callback only changes attributes.
3. **Pause around your writes**: call `disconnect()`, make the changes, then `observe()` again.
   Changes made while disconnected produce no records.

> [!WARNING] subtree on document.body
> `observe(document.body, { childList: true, subtree: true, attributes: true })` in a large,
> busy application produces a record for almost every update the framework makes. Each record is
> an object allocation and each callback runs on the main thread. Observe the smallest subtree
> that can contain the change, filter attributes, and do cheap checks first in the callback.

## How it works internally

The DOM Standard defines the mechanism. Each node keeps a list of **registered observers**: the
observer plus the options it was registered with. When a mutation happens — inside `append`,
`setAttribute`, `data =` and every other mutating operation — the browser walks from the changed
node up through its ancestors, collecting observers whose registration covers this change (the
node itself, or an ancestor registered with `subtree: true`), and checks each one's options and
filters. For each interested observer it appends a MutationRecord to that observer's record
queue.

The first time any observer gets a record in a given turn, the browser queues a **microtask**
("notify mutation observers"). When that microtask runs, it takes each observer's queue, empties
it, and invokes the callback with the records. Because the microtask is shared, all observers
are notified in the same checkpoint, in the order the observers were created.

```mermaid title="From DOM change to callback"
sequenceDiagram
  participant S as Your script
  participant DOM
  participant Q as Observer record queue
  participant MT as Microtask queue
  S->>DOM: append(li)
  DOM->>Q: push childList record
  DOM->>MT: queue notify (first record only)
  S->>DOM: setAttribute(...)
  DOM->>Q: push attributes record
  S-->>MT: script ends, microtask checkpoint
  MT->>S: callback(records)
```

A few further details explain behaviour you will meet:

- **Removed subtrees stay observed briefly.** When a node is removed from an observed subtree,
  the browser adds a temporary "transient" registration so changes to the detached node made in
  the same turn are still reported. It is cleared at the next notification.
- **Lifetime.** Nodes hold strong references to their registered observers, while the observer
  holds only weak references to nodes. A connected observer therefore stays alive as long as an
  observed node does, even if your variable goes out of scope, and is collected along with its
  nodes. This is why forgetting `disconnect()` on a long-lived node keeps your callback (and its
  closure) alive.
- **Shadow DOM boundaries.** `subtree` follows the normal tree, which does not enter shadow
  roots. To see changes inside a component's shadow DOM, observe its `shadowRoot` (only possible
  for open shadow roots or from the component itself). See [[b3-dom-shadow-dom-intro]].
- **Parsing.** While the HTML parser builds the page, insertions are reported to observers that
  exist already, so a script early in the document can observe elements as they are parsed.

## DOM Change Detection Use Cases {#b3-mo-use-cases}

MutationObserver detects changes to the DOM tree — insertions, removals, attribute and text
edits — after they happen. That makes it the right tool when **the DOM is the only source of
truth you can see**, and the wrong tool when you own the code that makes the change.

### When it is the right tool

**Integrating with code you do not control.** A third-party widget (a support chat, a consent
banner, an embedded payment form) renders its own markup at an unknown time. If you need to
attach a listener or move focus to its button, there is no event to wait for. Observe the
container with `childList` and `subtree`, react when the element appears, then disconnect.

```js title="wait-for-element.js"
function waitForElement(selector, root = document.body, timeoutMs = 5000) {
  const existing = root.querySelector(selector);
  if (existing) return Promise.resolve(existing);

  return new Promise((resolve, reject) => {
    const observer = new MutationObserver(() => {
      const el = root.querySelector(selector);
      if (el) {
        observer.disconnect();
        clearTimeout(timer);
        resolve(el);
      }
    });
    const timer = setTimeout(() => {
      observer.disconnect();
      reject(new Error(`Timed out waiting for ${selector}`));
    }, timeoutMs);
    observer.observe(root, { childList: true, subtree: true });
  });
}

// Simulate a widget that renders late.
setTimeout(() => {
  const button = document.createElement('button');
  button.className = 'chat-launcher';
  document.body.append(button);
}, 100);

waitForElement('.chat-launcher').then((el) => console.log('found', el.className));
```

This prints `found chat-launcher` about 100 ms after it runs. The design choices are deliberate.
It checks for the element first, because it may already exist and no mutation would ever arrive.
In the callback it runs one `querySelector` rather than walking `addedNodes`, because the target
may be nested inside an added subtree. It disconnects as soon as it succeeds, and it has a
timeout so a widget that never loads does not leave an observer running forever.

**Browser extensions and user scripts.** An extension that hides spoilers or adds buttons to a
site's posts must handle posts the site loads later through infinite scroll. Observing the feed
container and processing each added node (once, marked with a data attribute) is the standard
approach.

**Testing libraries.** DOM Testing Library's `waitFor` and `findBy*` queries use a
MutationObserver on the container to re-check the assertion whenever the DOM changes, with a
timeout, instead of polling only on a timer.

**Editors and `contenteditable`.** Rich-text editors observe their editable root with
`characterData`, `childList` and `subtree` to keep their internal document model in sync with
what the browser changed in response to typing, spellcheck corrections or IME input, and to
build undo history.

**Reacting to attribute changes from outside.** Code that must react when another library toggles
`aria-expanded`, `hidden` or a class (for example to sync a custom tooltip with a third-party
dropdown) can observe that element with an `attributeFilter`.

**Autosave and change tracking.** A CMS preview might mark a document "dirty" on any change in
its editing area; a debounced callback (see [[b1-debounce]]) then saves.

### When it is the wrong tool

**Your own framework state.** In a React or Vue application, the framework changed the DOM
because your state changed. Reacting to that state directly is simpler, synchronous with your
logic, and does not depend on markup details. Observing your own rendered output to drive more
state is a sign of a missing data flow. (See [[b4-when-not-effects]].)

**Element size or visibility.** A MutationObserver sees attribute and node changes, not layout.
An element can change size because its parent resized, a font loaded or the window changed,
with no DOM mutation at all. Use [[b3-resize-observer]] for sizes and
[[b3-intersection-observer]] for visibility.

**Form input values.** Typing in an `<input>` changes its `value` property, not its `value`
attribute, so no `attributes` record is produced. Listen for `input` events instead.

**Style changes from stylesheets.** A `:hover` rule or a media query changes computed style
without touching the DOM. Only inline `style` attribute edits are mutations.

### Performance guidance for use cases

The cost of an observer is roughly proportional to the number of records times the work per
record. For a long-lived observer: observe the narrowest root; use `attributeFilter`; avoid
`subtree` with `attributes` on large trees unless needed; keep the callback cheap and batch
expensive work (for example collect added nodes into a `Set` and process them in one
`requestAnimationFrame`); and disconnect as soon as the job is finished.

## Trade-offs and alternatives

| Approach | Timing | Cost | Status |
|---|---|---|---|
| Mutation events | Synchronous, per change | Very high; slows all DOM operations | Deprecated; removed in Chrome 127 |
| Polling with `setInterval` | Fixed delay | Wasted work, delayed detection | Works everywhere, rarely right |
| MutationObserver | Microtask after the change | Proportional to matching changes | Standard, all browsers |
| Framework state or events | Synchronous with your logic | Lowest | Best when you own the code |

## Common mistakes

**Expecting the callback inside the mutating call.** It runs in a microtask after the current
script. Code right after `append()` cannot see records yet; use `takeRecords()` if you need them
synchronously.

**Forgetting `subtree`.** Observing a container with `{ childList: true }` sees only its direct
children. Nested insertions are invisible.

**Confusing `textContent` with `characterData`.** Assigning `textContent` replaces children and
produces a `childList` record.

**Processing only `addedNodes` items themselves.** A single added node can be a whole subtree;
use `querySelectorAll` on each added element (or on the root) to find matches inside it, and
skip text nodes.

**Mutating inside the callback without a guard.** Leads to an infinite microtask loop.

**Calling `disconnect()` and expecting pending changes to be delivered.** They are discarded.

## Interview perspective

**"How is MutationObserver different from mutation events?"** Mutation events fired
synchronously during each change, could re-enter the DOM mid-operation and slowed every
mutation; MutationObserver batches records and delivers them in a microtask after the script,
with options that limit what is recorded.

**"When does the callback run relative to a `Promise.then` and a `setTimeout`?"** It is a
microtask queued at the first mutation, so it runs before any timer, and in queue order relative
to other microtasks.

**"Write `waitForElement(selector)`."** Check first, observe with `childList` + `subtree`,
disconnect on success, add a timeout, and resolve with the element.

**Follow-up: "Why not use this to react to state in your React app?"** You already own the state;
observing your output couples logic to markup and adds a frame of delay and extra work.

## Practice

1. Write a script that logs every element added anywhere inside `#feed` that matches
   `.post`, including posts nested inside added wrappers.
2. Build a tiny "dirty flag": observe a `contenteditable` element and set `dirty = true` on any
   change, then save with a one-second debounce.
3. Predict the output order of a script that appends a node, queues a microtask, then appends
   another node. Then check it in the runner.
4. Create a feedback loop on purpose (a callback that toggles a class it observes), observe the
   hang in a scratch page, and fix it with each of the three defences.

```quiz
Q: You observe `container` with `{ childList: true }`. Code then runs `container.querySelector('ul').append(li)`. What happens?
- [ ] One `childList` record with `target` = `container`
- [ ] One `childList` record with `target` = the `<ul>`
- [x] No record, because the change is not to `container`'s own children
- [ ] `observe()` throws because `subtree` is missing
> Without `subtree: true`, `childList` only watches the observed node's direct children. The
> `<ul>`'s children changed, so nothing is recorded. With `subtree: true` there would be a record
> whose `target` is the `<ul>`.
```

```quiz
Q: A script makes three attribute changes to an observed element, then calls `observer.disconnect()`. What does the callback receive?
- [ ] One call with three records
- [ ] Three calls with one record each
- [x] Nothing; the queued records are discarded
- [ ] One call with only the last record
> `disconnect()` empties the record queue. To keep those changes, call `takeRecords()` before
> disconnecting and process the returned array.
```

## Quick revision {#quick-revision}

- `new MutationObserver((records, observer) => …).observe(node, options)`.
- Options: `childList`, `attributes`, `characterData` (at least one), plus `subtree`,
  `attributeFilter`, `attributeOldValue`, `characterDataOldValue` (the last three imply their
  base option).
- Records: `type`, `target`, `addedNodes`, `removedNodes`, `previousSibling`, `nextSibling`,
  `attributeName`, `oldValue`.
- Delivered in a **microtask** queued at the first mutation; all records, in order, one callback
  per observer per checkpoint.
- `takeRecords()` returns and clears the queue; `disconnect()` stops and discards.
- `textContent =` is a `childList` change; input `value` typing is not a mutation.
- `subtree` does not enter shadow roots; observe the `shadowRoot`.
- Use for foreign DOM (widgets, extensions, tests, editors); not for your own framework state,
  sizes or visibility.

## Key takeaways {#key-takeaways}

- MutationObserver gives a complete, ordered record of DOM changes, delivered as a microtask after
  the code that made them.
- The options object is the main design decision: observe the smallest subtree, only the
  mutation kinds you need, and filter attributes.
- Records describe changes; current values must be read from the DOM unless you asked for
  `oldValue`.
- Callbacks that mutate what they observe need a guard, or they loop.
- Reach for MutationObserver when the DOM is the only signal available; when you own the change,
  use your own state and events.
