---
summary: DOM manipulation means changing the page's structure from JavaScript, by creating nodes, inserting them in the right place, removing or replacing them, and copying them. You will learn the old and the modern methods for each job, what they return, how they differ on edge cases, and how to apply them without slow or broken pages.
difficulty: beginner
minutes: 50
objectives:
  - Create element and text nodes and explain why createTextNode is safe for user data
  - Choose between append, prepend, appendChild, insertBefore, before, after and insertAdjacentElement for a given position
  - Remove and replace nodes with both the classic parent-based methods and the modern ChildNode methods
  - Predict what cloneNode copies and what it leaves behind, including listeners and ids
  - Batch structural changes to avoid unnecessary rendering work
---

## Introduction

Selecting elements ([[b3-dom-selecting]]) gives you references. Manipulation is what you do with them: build new nodes, put them somewhere, take them out, swap them, copy them. Every dynamic UI is built from these operations. Adding a chat message is "create an `li`, fill it, append it to the list". Closing a modal is "remove it". Moving a card between Kanban columns is "insert it into the other column", which, because a node has only one parent, moves it.

The DOM grew these methods in two waves. The **classic** methods (`appendChild`, `insertBefore`, `removeChild`, `replaceChild`) date from the late 1990s. They are called on the *parent*, take exactly one node, and return the node they handled. The **modern** methods (`append`, `prepend`, `before`, `after`, `remove`, `replaceWith`, `replaceChildren`), standardised around 2016 to 2020 and supported by every current browser, are more convenient: they accept several nodes and plain strings, can be called on the node itself, and return nothing. You will meet both in real code, so this lesson teaches both and says when each fits.

## Before you start

- [[b3-dom]] — elements, `document`, detached nodes.
- [[b3-dom-tree-model]] — node types, parent/child/sibling links, the one-parent rule, `DocumentFragment`.
- [[b3-dom-selecting]] — getting references with `querySelector`.

## The intuition

Think of the tree as a set of ordered shelves where every item sits in exactly one place. Creating a node is making a new item on the workbench: it exists but is on no shelf. Inserting puts it on a shelf at a precise position: at the end, at the start, or just before or after a specific neighbour. Picking up an item that is already on a shelf and putting it elsewhere is a move, never a copy. Removing takes it off the shelf back to the workbench, where it stays as long as you are holding it. Cloning is the only way to get a second copy.

## Creating nodes: createElement / createTextNode {#b3-createelement}

`document.createElement(tagName)` creates a new, empty element of the given tag, and `document.createTextNode(text)` creates a new text node containing exactly the given characters. Both return a node that is **not in the document yet**: it has no parent, is invisible, and only appears once you insert it somewhere.

```js title="create.js"
const button = document.createElement('button');
console.log(button.tagName, button.parentNode, button.isConnected);

button.type = 'button';
button.className = 'primary';
button.append(document.createTextNode('Save'));

document.body.append(button);
console.log(button.isConnected, document.body.innerHTML);
```

```output
BUTTON null false
true <button type="button" class="primary">Save</button>
```

The new button is fully usable before insertion: you can set properties, add classes, attach event listeners and append children. That is the preferred order, because a node that is configured off-page and inserted once causes one change to the live document instead of many.

### The tag name

HTML tag names are case-insensitive, so `createElement('DIV')` and `createElement('div')` both create a `div` (its `tagName` reports `"DIV"`). An unknown name such as `'fancy-card'` creates an `HTMLElement` (custom element names with a hyphen) or an `HTMLUnknownElement` (no hyphen) rather than throwing, so typos produce silently inert elements. A name that is not valid at all, such as `'my tag'` with a space, throws an `InvalidCharacterError`. For SVG or MathML, `createElement('circle')` creates an *HTML* element named `circle` that will not render; use `document.createElementNS('http://www.w3.org/2000/svg', 'circle')`.

The second, optional argument `{ is: 'name' }` creates a **customised built-in element**, a Web Components feature that Safari has declined to implement; most code never needs it.

### Text nodes and safety

`createTextNode` treats its argument as literal characters. Angle brackets in it are never parsed as tags:

```js title="text-node-safety.js"
const userInput = '<img src=x onerror="alert(1)">';
const p = document.createElement('p');
p.append(document.createTextNode(userInput));
document.body.replaceChildren(p);

console.log(p.childNodes.length, p.firstChild.nodeType);
console.log(p.querySelector('img'));
console.log(p.innerHTML);
```

```output
1 3
null
&lt;img src=x onerror="alert(1)"&gt;
```

The paragraph contains a single text node; there is no `img` element, so nothing can run. Serialising it escapes `<` and `>`. This is the core defence against DOM-based cross-site scripting ([[b3-xss-dom-based]]): **put untrusted strings into text nodes, never into HTML parsers**. Setting `el.textContent = userInput` and passing a string to `append` are equivalent shortcuts that also create text nodes ([[b3-dom-content]]).

### Building a small component

A realistic helper combines these steps. This one builds a notification element from data:

```js title="build-alert.js"
function createAlert({ level, title, body }) {
  const box = document.createElement('div');
  box.className = `alert alert-${level}`;
  box.setAttribute('role', 'alert');

  const heading = document.createElement('strong');
  heading.textContent = title;
  box.append(heading, ' ', body);        // strings become text nodes

  return box;
}

document.body.replaceChildren(
  createAlert({ level: 'warn', title: 'Heads up:', body: 'Disk <90% full' }),
);
console.log(document.body.innerHTML);
```

```output
<div class="alert alert-warn" role="alert"><strong>Heads up:</strong> Disk &lt;90% full</div>
```

Everything from data ends up as text, so `<90%` is shown literally rather than confusing the parser. The function returns a detached element and leaves the decision of where to put it to the caller, which keeps it easy to test.

> [!TIP] `createElement` versus HTML strings
> Building with `createElement` is more verbose than writing an HTML string, but it is safe by construction and lets you keep references to the nodes you made. For larger static structures, a `<template>` element cloned with `cloneNode(true)` gives you markup readability without parsing strings at runtime ([[b3-dom-tree-model]]).

## Inserting at the ends: append / prepend / appendChild {#b3-append-prepend}

`parent.append(...items)` adds items as the **last** children of `parent`; `parent.prepend(...items)` adds them as the **first** children; `parent.appendChild(node)` is the older single-node version of `append`. All three insert inside the parent, and all three *move* a node that is already in the tree.

```js title="append-prepend.js"
document.body.innerHTML = '<ul id="list"><li>b</li></ul>';
const list = document.getElementById('list');

const a = document.createElement('li');
a.textContent = 'a';
list.prepend(a);

const c = document.createElement('li');
c.textContent = 'c';
const d = document.createElement('li');
d.textContent = 'd';
list.append(c, d, 'plain text');

console.log(list.innerHTML);
```

```output
<li>a</li><li>b</li><li>c</li><li>d</li>plain text
```

`append` accepted three items at once, and the string became a text node after the last `li`. (A text node directly inside a `ul` is valid DOM but invalid HTML content for a list, which is why real code would not do that; it is here to show the conversion.)

### append versus appendChild

| | `appendChild(node)` | `append(...nodesOrStrings)` |
|---|---|---|
| Arguments | Exactly one `Node` | Any number of nodes and strings |
| Strings | `TypeError` | Converted to text nodes |
| Returns | The appended node | `undefined` |
| Defined on | `Node` | `Element`, `Document`, `DocumentFragment` |

The return value is the reason `appendChild` still appears in modern code: `const row = table.appendChild(document.createElement('tr'))` creates, inserts and keeps a reference in one expression. With `append`, you write the creation and insertion on separate lines. Functionally, for a single node, they do the same thing.

### Moving, not copying

Because a node can have only one parent, inserting an attached node detaches it from its old place first:

```js title="move-node.js"
document.body.innerHTML =
  '<ul id="todo"><li>Write</li><li>Test</li></ul><ul id="done"></ul>';
const todo = document.getElementById('todo');
const done = document.getElementById('done');

done.append(todo.firstElementChild);           // moves "Write"
console.log(todo.children.length, done.children.length);

todo.append(todo.firstElementChild);           // moving within the same parent
console.log(todo.innerHTML);
```

```output
1 1
<li>Test</li>
```

That second call appended the only child of `todo` to `todo` itself, which leaves it where it was. Appending an element to its current parent is the idiomatic way to move it to the end. Moving a node keeps its identity, listeners and state such as an input's typed value; but an element being removed and re-inserted loses focus, restarts CSS animations and, for an `<iframe>`, reloads it. (Chrome 133 added `moveBefore()`, which moves a node while preserving that state; it is not yet in every browser.)

Inserting a `DocumentFragment` with any of these methods inserts the fragment's children and empties it. `append` with several arguments is internally exactly that: the arguments are gathered into a fragment, then inserted once.

## Inserting relative to a node: insertBefore / insertAdjacentElement {#b3-insertbefore-after}

Sometimes the right position is not an end of the list but next to a specific node: insert a new row after the selected one, put an error message before an input. Three APIs do this. `parent.insertBefore(newNode, referenceNode)` is the classic method. `node.before(...items)` and `node.after(...items)` are the modern ones, called on the neighbour itself. `el.insertAdjacentElement(position, newEl)` takes a position keyword and covers inside and outside positions in one method.

### insertBefore

`insertBefore` is called on the **parent**, and inserts `newNode` immediately before `referenceNode`, which must be a child of that parent. If `referenceNode` is `null`, it appends at the end. There has never been an `insertAfter`; the classic idiom is to insert before the reference's next sibling, which works even for the last child because `nextSibling` is then `null`.

```js title="insert-before.js"
document.body.innerHTML = '<ol id="steps"><li>one</li><li>three</li></ol>';
const steps = document.getElementById('steps');
const three = steps.lastElementChild;

const two = document.createElement('li');
two.textContent = 'two';
steps.insertBefore(two, three);

const four = document.createElement('li');
four.textContent = 'four';
steps.insertBefore(four, three.nextSibling);   // "insert after" three; null means end

console.log(steps.textContent);
try {
  steps.insertBefore(document.createElement('li'), document.body);
} catch (e) {
  console.log(e.name);
}
```

```output
onetwothreefour
NotFoundError
```

The last call fails because `document.body` is not a child of `steps`; the reference node must belong to the parent you call the method on.

### before and after

The modern methods remove the need to know the parent:

```js title="before-after.js"
document.body.innerHTML = '<label for="email">Email</label><input id="email">';
const input = document.getElementById('email');

const error = document.createElement('p');
error.className = 'error';
error.textContent = 'Required';
input.after(error);
input.before('* ');

console.log(document.body.innerHTML);
```

```output
<label for="email">Email</label>* <input id="email"><p class="error">Required</p>
```

Like `append`, they accept several nodes and strings. Called on a node with no parent, they do nothing rather than throw.

### insertAdjacentElement

`el.insertAdjacentElement(position, newEl)` inserts relative to `el` using one of four position names. The names describe where the new element goes relative to `el`'s **tags**:

```text title="insertAdjacent positions"
<!-- beforebegin -->
<div id="target">
  <!-- afterbegin -->
  existing content
  <!-- beforeend -->
</div>
<!-- afterend -->
```

| Position | Equivalent modern call |
|---|---|
| `'beforebegin'` | `el.before(newEl)` |
| `'afterbegin'` | `el.prepend(newEl)` |
| `'beforeend'` | `el.append(newEl)` |
| `'afterend'` | `el.after(newEl)` |

It returns the inserted element, or `null` if the position is outside the tree (`'beforebegin'` or `'afterend'` on a detached element). An unknown position string throws a `SyntaxError`. Its siblings `insertAdjacentText(position, text)` and `insertAdjacentHTML(position, html)` use the same positions; the HTML version parses markup and is covered in [[b3-dom-content]].

```js title="insert-adjacent-element.js"
document.body.innerHTML = '<div id="card">body</div>';
const card = document.getElementById('card');
const tag = (name) => Object.assign(document.createElement(name), { textContent: name });

card.insertAdjacentElement('beforebegin', tag('header'));
card.insertAdjacentElement('afterbegin', tag('h2'));
card.insertAdjacentElement('beforeend', tag('small'));
const returned = card.insertAdjacentElement('afterend', tag('footer'));

console.log(document.body.innerHTML);
console.log(returned.tagName);
```

```output
<header>header</header><div id="card"><h2>h2</h2>body<small>small</small></div><footer>footer</footer>
FOOTER
```

Use whichever reads best. Modern code mostly uses `before`/`after`/`prepend`/`append`; `insertAdjacentElement` is handy when the position is a variable, such as a tooltip helper that accepts `'beforebegin'` or `'afterend'` from its caller.

## Removing and replacing: remove / replaceChild / replaceWith {#b3-remove-replace}

Removing a node detaches it from its parent; replacing a node removes it and puts other content in exactly its position. The classic methods are called on the parent: `parent.removeChild(child)` and `parent.replaceChild(newChild, oldChild)`, and both return the node that left the tree. The modern methods are called on the node itself: `node.remove()` and `node.replaceWith(...items)`, which return nothing. `parent.replaceChildren(...items)` swaps out all of a parent's children at once.

```js title="remove-replace.js"
document.body.innerHTML =
  '<ul id="list"><li id="a">a</li><li id="b">b</li><li id="c">c</li></ul>';
const list = document.getElementById('list');

const removed = list.removeChild(document.getElementById('a'));
console.log(removed.id, removed.isConnected);

document.getElementById('b').remove();

const fresh = document.createElement('li');
fresh.textContent = 'C!';
const old = list.replaceChild(fresh, document.getElementById('c'));
console.log(old.textContent, list.innerHTML);

fresh.replaceWith('text', document.createElement('hr'));
console.log(list.innerHTML);
list.replaceChildren();
console.log(list.childNodes.length);
```

```output
a false
c <li>C!</li>
text<hr>
0
```

Step by step: `removeChild` detaches `#a` and returns it, still a complete element with `isConnected` false. `remove()` does the same for `#b` without needing the parent. Note the argument order of `replaceChild`: **new first, old second**, the opposite of how many people read it aloud, and a common source of bugs. It returns the old node. `replaceWith` accepts several nodes and strings, so one `li` became a text node and an `hr`. Finally, `replaceChildren()` with no arguments removes every child, the clearest way to empty an element.

### Differences that matter

| | Classic (`removeChild`, `replaceChild`) | Modern (`remove`, `replaceWith`) |
|---|---|---|
| Called on | The parent | The node itself |
| Node not a child / no parent | Throws `NotFoundError` | Does nothing |
| Several replacements | No | Yes, nodes and strings |
| Returns | The removed or replaced node | `undefined` |

The quiet failure of `remove()` on a detached node is usually what you want: closing a toast that was already closed is harmless. The throwing behaviour of `removeChild` is useful when a missing node indicates a real bug.

### Emptying an element

There are several ways to clear a container, and they are not equal:

```js title="empty-container.js"
document.body.innerHTML = '<div id="box"><p>1</p><p>2</p><p>3</p></div>';
const box = document.getElementById('box');
const first = box.firstElementChild;

box.replaceChildren();                        // modern and explicit
console.log(box.childNodes.length, first.isConnected, first.textContent);

box.innerHTML = '<p>4</p><p>5</p>';
while (box.firstChild) box.firstChild.remove();   // classic loop
console.log(box.childNodes.length);
```

```output
0 false 1
0
```

`replaceChildren()` and the loop both remove nodes properly and keep references you hold valid (the `first` paragraph still exists, detached). Setting `box.textContent = ''` also works and is fast. `box.innerHTML = ''` works but invokes the HTML parser for nothing. Avoid looping forward over `box.children` while removing, because the live collection shrinks under the loop ([[b3-dom-tree-model]]).

### What removal does not do

Removing an element does not delete it from memory, cancel its timers, or remove listeners attached elsewhere (on `window` or `document`) that reference it. If a component sets up a `setInterval` or a global listener, it must tear those down when its element is removed, or the closure keeps the detached subtree alive. `AbortController` signals passed to `addEventListener` ([[b3-add-event-listener]]) make that cleanup a single `abort()` call. Listeners attached to the removed element itself are freed with it once nothing else references the element.

## Copying nodes: cloneNode {#b3-clonenode}

`node.cloneNode(deep)` returns a **copy** of a node. With `deep` set to `true`, the copy includes all descendants; with `false` (the default since 2014, though it was required to be passed in older browsers), it copies only the node itself, so a shallow-cloned element is an empty element with the same tag and attributes. The copy is detached, and is a new object with its own identity.

```js title="clone-deep-shallow.js"
document.body.innerHTML =
  '<div id="card" class="card" data-id="7"><h2>Title</h2><p>Body</p></div>';
const card = document.getElementById('card');

const shallow = card.cloneNode();
const deep = card.cloneNode(true);

console.log(shallow.outerHTML);
console.log(deep.outerHTML);
console.log(deep === card, deep.isConnected);
```

```output
<div id="card" class="card" data-id="7"></div>
<div id="card" class="card" data-id="7"><h2>Title</h2><p>Body</p></div>
false false
```

### What is and is not copied

A clone copies the node's tag, **attributes** (including `id`, `class`, `style`, `data-*`) and, for a deep clone, the child nodes. It does **not** copy:

- **Event listeners added with `addEventListener`**. Inline handler *attributes* such as `onclick="..."` are attributes, so they are copied.
- **Most JavaScript state**: properties you set as expandos (`el.myData = ...`), and anything a framework keeps for the element.
- **Some live state that is not an attribute**. Form controls are a partial exception: the HTML Standard defines cloning steps so an input's current `value` and `checked` state are copied, but things like focus, scroll position and selection are not.

```js title="clone-listeners.js"
document.body.innerHTML = '<button id="save">Save</button>';
const save = document.getElementById('save');
save.addEventListener('click', () => console.log('saved'));
save.extra = 'expando';

const copy = save.cloneNode(true);
document.body.append(copy);

save.click();
copy.click();
console.log(copy.extra, copy.id === save.id);
```

```output
saved
undefined true
```

Clicking the clone prints nothing, because its listener was not copied, and the expando is missing. The last value also shows the main pitfall: the clone has the **same `id`**, so the document now contains a duplicate id. Change or remove ids on clones before inserting them.

### Typical uses

The most common use is stamping out copies of a `<template>`'s content (`template.content.cloneNode(true)`, shown in [[b3-dom-tree-model]]) or of a hidden "prototype" row. Cloning is also the only way to put "the same" structure in two places, since inserting an existing node moves it. For element-level event behaviour on many clones, attach one delegated listener to their container rather than re-adding listeners to each copy ([[b3-event-delegation]]).

`document.importNode(node, deep)` is the same operation for nodes from another document (for example an `iframe` or a parsed `DOMParser` result): it clones the node into the current document. Modern browsers also adopt nodes automatically when you insert one from another document, so it is mostly needed for clarity.

## How it works internally

Every insertion method runs the same algorithm from the DOM Standard: validate (is the parent allowed children, would this create a cycle, is the reference node really a child), adopt the node into this document if it came from another, remove it from its old parent if it has one, link it into the sibling list, then run per-element **insertion steps**. Those steps are where side effects happen: an inserted `<img>` or `<link rel="stylesheet">` starts loading, a newly created `<script>` element runs (scripts that arrive via `innerHTML` do not), custom elements get their `connectedCallback`, and `MutationObserver` records are queued.

Insertion does not run layout. It marks style and layout as dirty, and the browser recomputes them once, later, unless your script asks for a layout value in between. That is why the order "create and configure off-page, insert once, then read layout if needed" is efficient, and why a loop that appends then reads `offsetHeight` on each iteration is slow ([[b3-layout-thrashing]]).

## Worked example: an editable list

This program ties the operations together into a small list widget. It adds items, moves an item up, duplicates one and removes one, the operations behind most list UIs.

```js title="editable-list.js"
document.body.innerHTML = '<ul id="list"></ul>';
const list = document.getElementById('list');

function addItem(text) {
  const li = document.createElement('li');
  li.textContent = text;
  list.append(li);
  return li;
}

function moveUp(li) {
  const prev = li.previousElementSibling;
  if (prev) prev.before(li);                 // inserting an attached node moves it
}

function duplicate(li) {
  const copy = li.cloneNode(true);
  copy.textContent += ' (copy)';
  li.after(copy);
  return copy;
}

const [milk, eggs, tea] = ['Milk', 'Eggs', 'Tea'].map(addItem);
moveUp(tea);
duplicate(eggs);
milk.remove();
moveUp(milk);                                // detached: no previous sibling, no-op

console.log([...list.children].map((li) => li.textContent).join(' | '));
```

```output
Tea | Eggs | Eggs (copy)
```

`moveUp(tea)` places Tea before Eggs. `duplicate(eggs)` inserts a copy right after Eggs. Removing Milk leaves Tea first. The last `moveUp(milk)` is safe because a detached node has no `previousElementSibling`; this kind of graceful no-op is a reason to prefer the modern methods in UI code.

## In real systems

Frameworks perform exactly these operations when they commit an update: React's reconciler calls `appendChild`, `insertBefore` and `removeChild` on the host DOM, and keyed list updates translate into moves rather than re-creation when keys are stable ([[b4-reconciliation]]). In framework-free code, the common shape is a `render` function that builds nodes with `createElement` or a cloned `<template>`, inserts them in one batch with `replaceChildren` or a fragment, and relies on delegated listeners so that replaced nodes need no rewiring. When content from users or APIs is involved, teams enforce "text via `textContent`/`createTextNode` only", sometimes with lint rules that ban `innerHTML`.

## Trade-offs and alternatives

Imperative manipulation is precise and fast for targeted updates, but every change is a step you must get right, and keeping the DOM in sync with application state by hand gets error-prone as screens grow. Replacing a whole subtree (`replaceChildren` with freshly built nodes) is simpler to reason about but throws away focus, scroll positions and input state inside it. Declarative frameworks keep the simplicity of "re-render everything" while computing minimal changes. For trivial static markup, `insertAdjacentHTML` with trusted strings can be shorter ([[b3-dom-content]]).

## Common mistakes

**Expecting `append` to copy.** It moves; use `cloneNode(true)` for a copy.

**Swapping `replaceChild` arguments.** It is `(newChild, oldChild)`.

**Calling `insertBefore` with a reference node that is not a child.** It throws `NotFoundError`; use `ref.parentNode.insertBefore(...)` or `ref.before(...)`.

**Assuming clones keep their listeners.** They do not; use delegation or re-attach.

**Duplicating ids by cloning.** Update `id`, `for` and ARIA references on copies.

**Assuming removal cleans up.** Timers and global listeners keep detached nodes alive.

**Creating SVG with `createElement`.** Use `createElementNS` with the SVG namespace.

## Interview perspective

Interviewers often ask for the difference between `append` and `appendChild` (multiple nodes and strings, return value), how to insert after a node without `after` (`parent.insertBefore(node, ref.nextSibling)`), or what `cloneNode` copies. Strong answers mention that inserting moves, that listeners are not cloned, and that batching via a fragment or `replaceChildren` reduces work on the live tree. A common coding task is "render this array as a list and support delete", where you are judged on using `textContent` for data, delegation for events and a single batch insertion.

## Practice

1. Implement `insertAfter(newNode, ref)` using only `insertBefore`.
2. Write `swap(a, b)` that exchanges two sibling elements' positions without cloning.
3. Build a table of 1,000 rows from data with one insertion into the live document, then delete every row whose status is `done`.

```quiz
Q: `list.append(item)` is called where `item` is currently a child of another list. What happens?
- [ ] `item` now appears in both lists
- [x] `item` is moved: removed from the old list and added at the end of `list`
- [ ] It throws, because `item` already has a parent
- [ ] A clone of `item` is appended
> A node can have only one parent, so every insertion method first detaches the node from its current position. To show the same content in two places, clone it with `cloneNode(true)`.
```

```quiz
Q: A button with a click listener added by `addEventListener` is copied with `cloneNode(true)`. Clicking the copy does what?
- [ ] Runs the same listener, because deep clones copy everything
- [x] Nothing, because listeners added with `addEventListener` are not copied
- [ ] Throws, because the clone shares the original's id
- [ ] Runs the listener only if the clone is inserted in the same parent
> Cloning copies the node, its attributes and (when deep) its descendants. Listeners registered with `addEventListener` are not part of that and stay on the original. Duplicate ids are a separate problem: they make lookups ambiguous but do not throw.
```

## Quick revision {#quick-revision}

- `createElement(tag)` / `createTextNode(text)` → new detached nodes; configure, then insert once.
- Text nodes and `textContent` never parse HTML: safe for user data.
- SVG needs `createElementNS('http://www.w3.org/2000/svg', tag)`.
- `append`/`prepend(...nodesOrStrings)` → end/start, return `undefined`; `appendChild(node)` → one node, returns it.
- Inserting an attached node moves it (loses focus, restarts animations).
- `parent.insertBefore(new, ref)`; `ref === null` appends; insert after = `insertBefore(new, ref.nextSibling)`.
- `before`/`after` on the node; `insertAdjacentElement('beforebegin' | 'afterbegin' | 'beforeend' | 'afterend', el)`.
- `removeChild(child)`, `replaceChild(new, old)`: on parent, throw if not a child, return the node.
- `remove()`, `replaceWith(...)`: on the node, no-op if detached; `replaceChildren()` empties.
- `cloneNode(true)` deep, `cloneNode()` shallow; copies attributes, not `addEventListener` listeners or expandos; watch duplicate ids.

## Key takeaways {#key-takeaways}

- Build nodes off-page with `createElement` and text nodes, then insert them in one batch.
- A node lives in one place: insertion moves, cloning copies.
- Modern methods (`append`, `before`, `after`, `remove`, `replaceWith`, `replaceChildren`) accept several nodes and strings and fail quietly on detached nodes; classic methods take one node, return it and throw on wrong parents.
- Removal detaches but does not free; clean up timers and outside listeners yourself.
- Clones lose their listeners and keep their ids, so use delegation and fix ids.
