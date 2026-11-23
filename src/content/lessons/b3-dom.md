---
summary: The Document Object Model (DOM) is the live tree of objects the browser builds from your HTML, and the only way JavaScript can read or change what is on the page. You will learn what that tree is, how it differs from the HTML source, what an element object really is, and why careless DOM work causes slow pages and security holes.
difficulty: beginner
minutes: 40
objectives:
  - Explain the difference between HTML source text and the DOM tree the browser builds from it
  - Describe the Node → Element → HTMLElement hierarchy and what each level adds
  - Find, create, change and remove elements with the core DOM APIs
  - Explain why textContent is safe for user data and innerHTML is not
  - Recognise DOM work that forces extra layout and batch it instead
---

## Introduction

A web page arrives at the browser as a long string of text: HTML. Text is a poor thing to program against. If a script wanted to change the heading of a page by editing that string, it would have to find the right characters, splice in new ones and ask the browser to re-read the whole page. Every small change would throw away the user's scroll position, form input and focus.

Browsers solve this by parsing the HTML once into a structure of **objects**, one object for every element, piece of text and comment, connected into a tree. That structure is the **Document Object Model (DOM)**. JavaScript gets references to those objects and calls methods on them: change the text of one object, add a new child to another, remove a third. The browser notices what changed and updates only the affected part of the screen.

Every frontend technology you will use sits on top of this. A `click` handler is attached to a DOM object. A form's value is read from a DOM object. React, Vue and Angular all end up calling the same DOM methods described here; they only decide *which* calls to make for you (see [[b4-virtual-dom]]). When a page is slow, leaks memory, or is vulnerable to script injection, the cause is very often in how it touches the DOM.

This lesson builds the overall picture. The lessons that follow go deeper into the tree structure ([[b3-dom-tree-model]]), finding elements ([[b3-dom-selecting]]), changing the tree ([[b3-dom-manipulation]]), reading and writing content ([[b3-dom-content]]) and attributes ([[b3-dom-attributes]]).

## Before you start

- **Basic HTML** — tags, attributes and nesting, e.g. `<ul><li class="done">Milk</li></ul>`.
- **JavaScript objects and methods** — calling `obj.method()` and reading `obj.prop`. The DOM is a large set of objects with methods.
- **How a browser turns a page into pixels**, at a high level — see [[b3-rendering-engine]] and [[b3-html-parsing]]. You only need to know that parsing comes first and that layout and paint happen afterwards.

## The intuition

Think of the HTML file as the architect's blueprint and the DOM as the building constructed from it. Once the building exists, people move furniture, knock through walls and add rooms. The blueprint on the shelf does not change. If you want to know what the building looks like *now*, you walk through the building, not the blueprint.

That is exactly the relationship between the HTML source and the DOM. When you choose **View Source** in a browser you see the blueprint: the bytes the server sent. When you open the **Elements** panel in DevTools you see the building: the current DOM, including everything scripts have added or removed since the page loaded (see [[b3-devtools-elements]]).

The analogy stops working in one place: a building is not rebuilt each time you move a chair, but the browser *does* redo some work after DOM changes. It may need to recompute styles, re-run layout (work out sizes and positions) and repaint. That cost is why the last part of this lesson is about batching.

## From HTML text to a tree of objects

Take this small document:

```html title="index.html"
<!doctype html>
<html>
  <head><title>Shop</title></head>
  <body>
    <h1>Basket</h1>
    <ul id="items">
      <li>Milk</li>
      <li class="done">Bread</li>
    </ul>
  </body>
</html>
```

The browser's HTML parser reads it from top to bottom and builds this tree:

```mermaid title="The DOM tree built from index.html (whitespace text nodes omitted)"
flowchart TB
  D["Document"] --> H["html"]
  H --> HEAD["head"]
  H --> BODY["body"]
  HEAD --> T["title"]
  T --> TT["text: Shop"]
  BODY --> H1["h1"]
  H1 --> H1T["text: Basket"]
  BODY --> UL["ul#items"]
  UL --> LI1["li"]
  UL --> LI2["li.done"]
  LI1 --> X1["text: Milk"]
  LI2 --> X2["text: Bread"]
```

Three things about this picture matter from day one.

First, **the root is the `Document` object**, not the `<html>` element. In a browser script it is available as the global `document`. The `<html>` element is its child, available as `document.documentElement`; the body is `document.body`.

Second, **text is a separate node**. The `li` object does not *contain* the string `"Milk"` as a property; it has a child node of type Text whose value is `"Milk"`. The newlines and spaces between tags also become text nodes, which is why the diagram says they were omitted. [[b3-dom-tree-model]] explains why this matters when you walk the tree.

Third, **the parser repairs bad HTML**. If you write `<p>One<p>Two` without closing tags, the DOM still contains two separate `p` elements. If you put a `<tr>` directly inside a `<table>`, the parser inserts a `<tbody>` element that was never in your source. So the DOM is not a faithful copy of the source; it is the browser's interpretation of it according to the HTML parsing rules.

### The DOM is a Web API, not part of JavaScript

The JavaScript language specification (ECMAScript) says nothing about `document`, elements or `querySelector`. Those come from the **DOM Standard** and the **HTML Standard**, maintained by WHATWG, and browsers expose them to JavaScript as **host objects**. This is why `document` does not exist in Node.js: Node runs the same language without a page. (Test tools such as jsdom recreate the DOM APIs in JavaScript so code can be tested outside a browser.)

## The DOM is live

The tree is not a snapshot. Change it and the page changes; read it and you get the current state. The example below starts from a small page, changes it, and reads it back.

```js title="live-dom.js"
document.body.innerHTML = '<h1>Basket</h1><ul id="items"><li>Milk</li></ul>';

const list = document.getElementById('items');
console.log(list.children.length);

const li = document.createElement('li');
li.textContent = 'Bread';
list.append(li);

console.log(list.children.length);
console.log(document.body.innerHTML);
```

```output
1
2
<h1>Basket</h1><ul id="items"><li>Milk</li><li>Bread</li></ul>
```

Walk through it. The first line replaces the body's content with a parsed fragment of HTML (a convenient way to set up the example; [[b3-dom-content]] explains `innerHTML` and its dangers). `getElementById` returns the existing `ul` object. `createElement` makes a brand-new `li` object that is not yet in the document; it only becomes visible when `append` attaches it under the `ul`. Reading `innerHTML` afterwards **serialises** the current tree back to HTML text, and you can see the new item in it. The original source was never edited; only the tree was.

## DOM Elements {#b3-dom-elements}

A **DOM element** is the object the browser creates for one HTML tag. The `<button>` in your markup becomes an `HTMLButtonElement` object; `<input>` becomes an `HTMLInputElement`; `<div>` becomes an `HTMLDivElement`. Elements are the nodes you work with most: you find them, read and set their attributes, put text inside them, attach event listeners to them, and add or remove them.

### Elements are one kind of node

Everything in the tree is a **node**, but not every node is an element. Text, comments and the document itself are nodes too. The DOM expresses this with a chain of interfaces, each adding abilities to the one above it:

| Interface | What it adds | Examples of members |
|---|---|---|
| `EventTarget` | Can receive events | `addEventListener`, `dispatchEvent` |
| `Node` | Takes part in the tree | `parentNode`, `childNodes`, `appendChild`, `textContent`, `nodeType` |
| `Element` | Has a tag name and attributes | `tagName`, `id`, `getAttribute`, `classList`, `querySelector`, `append`, `remove` |
| `HTMLElement` | Is an HTML (not SVG) element | `hidden`, `title`, `dataset`, `style`, `click()`, `focus()` |
| `HTMLInputElement`, … | Tag-specific behaviour | `value`, `checked`, `disabled` |

You can check this chain directly with `instanceof`:

```js title="element-hierarchy.js"
const button = document.createElement('button');

console.log(button.constructor.name);
console.log(button instanceof HTMLButtonElement);
console.log(button instanceof HTMLElement);
console.log(button instanceof Element);
console.log(button instanceof Node);
console.log(button instanceof EventTarget);

const text = document.createTextNode('Save');
console.log(text instanceof Node, text instanceof Element);
```

```output
HTMLButtonElement
true
true
true
true
true
true false
```

The last line is the key distinction: a text node is a `Node` but not an `Element`, so it has no `classList`, no `getAttribute` and no `querySelector`. This is why APIs come in pairs such as `childNodes` (all child nodes, including text) and `children` (child *elements* only). When code fails with "`x.classList` is undefined", a common cause is that `x` is a text node picked up by a node-level API.

### Creating, inserting, finding and removing

The everyday life cycle of an element uses four groups of methods, each covered in depth later in this module:

```js title="element-lifecycle.js"
const el = document.createElement('button');   // create (not yet on the page)
el.textContent = 'Save';                       // give it text
el.setAttribute('type', 'button');             // give it an attribute
document.body.append(el);                      // insert: now it is in the document

const found = document.querySelector('button');
console.log(found.textContent, found === el);  // same object, not a copy

el.remove();                                   // detach from the document
console.log(document.querySelector('button'), el.textContent);
```

```output
Save true
null Save
```

`found === el` is `true` because querying the document hands back a reference to the *same object* you created, not a copy. After `remove()`, the document no longer contains the button, so the query returns `null`, but the `el` variable still holds the object and its text. A removed element is **detached**: alive in JavaScript memory, absent from the page. You can append it again later. If you forget about it while some variable or array still references it, it stays in memory, which is the classic **detached DOM node leak** you can find with a heap snapshot ([[b3-devtools-heap-snapshot]]).

### Elements are not plain JavaScript objects

Because elements are host objects, ordinary object tricks do not do what you might expect. Spreading an element, `{ ...el }`, copies only its own enumerable properties (usually none), not its tag, attributes or children. `structuredClone(el)` throws a `DataCloneError`. `JSON.stringify(el)` gives `{}`. To copy an element, use `el.cloneNode(true)` ([[b3-dom-manipulation]]). To serialise it, use `el.outerHTML`.

Each element also belongs to exactly one document and can sit in only one place in the tree at a time. Appending an element that is already in the tree **moves** it rather than copying it. An `<iframe>` has its own separate `document` (`iframe.contentDocument`, available only when the frame is same-origin; see [[b3-sop-dom-access]]), and elements created by one document belong to that document.

> [!MISTAKE] Running a query before the element exists
> A script in `<head>` that runs `document.querySelector('#items')` gets `null`, because the parser has not reached the `ul` yet. Either put scripts at the end of `<body>`, mark them `defer` ([[b3-script-defer]]), or wait for `DOMContentLoaded` ([[b3-domcontentloaded]]). Then guard with a null check or `?.` anyway, because selectors can be wrong.

## How it works internally

Inside the browser, the real DOM lives in the rendering engine (Blink in Chrome and Edge, WebKit in Safari, Gecko in Firefox) as C++ (or Rust) objects. What your script holds is a **wrapper**: a JavaScript object that points to the engine's native node. The engine keeps one wrapper per node, which is why the same element is always `===` to itself however you reach it.

Calling a DOM method crosses from the JavaScript engine into the rendering engine. Each crossing is cheap, but not free, and some calls do far more work than they look like they do. The pipeline after a change looks like this:

```mermaid title="What a DOM change can trigger"
flowchart LR
  JS["Script mutates DOM"] --> S["Style recalculation"]
  S --> L["Layout"]
  L --> P["Paint"]
  P --> C["Composite"]
```

The browser is lazy about this. It marks the tree as **dirty** and normally waits until the script finishes and the next frame is due before running style, layout and paint once for all the changes together ([[b3-render-steps]]). The trap is that *reading* certain values, such as `offsetHeight`, `getBoundingClientRect()` or `getComputedStyle()`, needs up-to-date layout, so if the tree is dirty the browser must run layout immediately, in the middle of your script. That is a **forced synchronous layout**.

Other machinery worth knowing exists:

- **MutationObserver** lets code be told, asynchronously, about changes to a subtree ([[b3-mutation-observer]]).
- **Shadow DOM** lets a component keep a private subtree that outside selectors and styles do not reach ([[b3-dom-shadow-dom-intro]]).
- The DOM and the CSS Object Model (CSSOM) are combined into the render tree that layout works on ([[b3-dom-cssom-merge]]).

## Worked example: rendering a list

The following program renders a to-do list from data, the job every UI library does under the hood. It shows the patterns this module recommends: build off-document, insert once, use `textContent` for data, use `data-*` attributes for identifiers.

```js title="render-list.js"
document.body.innerHTML = '<ul id="todos"></ul>';

const todos = [
  { id: 1, title: 'Learn the DOM', done: true },
  { id: 2, title: '<b>Write</b> lessons', done: false },
];

function render(list, items) {
  const fragment = document.createDocumentFragment();
  for (const todo of items) {
    const li = document.createElement('li');
    li.dataset.id = String(todo.id);
    li.classList.toggle('done', todo.done);
    li.textContent = todo.title;           // treated as text, never parsed as HTML
    fragment.append(li);
  }
  list.replaceChildren(fragment);          // one insertion into the live document
}

const list = document.getElementById('todos');
render(list, todos);
console.log(list.outerHTML);
console.log(list.querySelectorAll('b').length);
```

```output
<ul id="todos"><li data-id="1" class="done">Learn the DOM</li><li data-id="2">&lt;b&gt;Write&lt;/b&gt; lessons</li></ul>
0
```

Each `li` is created and filled while it is inside a `DocumentFragment`, a lightweight container that is not part of the page, so none of that work touches the live document. `replaceChildren(fragment)` then empties the `ul` and moves all the fragment's children into it in a single operation. The second title contains `<b>`; because it was assigned with `textContent`, it is stored as literal text and the serialised HTML shows it escaped as `&lt;b&gt;`. There is no `b` element in the tree, which the final count confirms. If the code had used `innerHTML`, the browser would have created a real `<b>` element, and a malicious title such as `<img src=x onerror=alert(1)>` would have run script.

Notice also the second item: `classList.toggle('done', false)` on an element that has no `class` attribute does not create an empty one, so the serialised `li` has no `class` at all.

## In real systems

Production code rarely calls these APIs one by one in large applications. Frameworks keep a description of the UI in JavaScript, compare the new description to the previous one, and then apply the minimal set of DOM calls ([[b4-reconciliation]]). That exists precisely because hand-written DOM updates get hard to keep consistent as an app grows, not because the DOM is slow in itself.

Direct DOM work remains common and important in many places: small widgets on server-rendered pages, design-system components, browser extensions, analytics and testing tools, and the "escape hatches" in frameworks (React refs, Vue template refs) for focus management, measuring elements and integrating non-framework libraries. Teams that do it well follow a few conventions: select by `id` or `data-*` hooks rather than by styling classes, use event delegation for dynamic lists ([[b3-event-delegation]]), keep user data out of `innerHTML`, and batch reads before writes ([[b3-batch-dom-reads-writes]]).

## Trade-offs and alternatives

Working with the DOM directly gives you full control and no dependency. Its costs appear at scale: it is imperative (you describe each step rather than the desired result), so state and screen drift apart easily, and naive code can trigger repeated layout. Alternatives are declarative frameworks, templating libraries that produce DOM from strings safely, and for very heavy graphics such as charts with tens of thousands of points or games, drawing to a `<canvas>` where the DOM holds a single element and you manage everything inside it (at the cost of accessibility and text selection, which you must rebuild yourself).

## Common mistakes

**Treating the DOM as the HTML source.** Code that reads the response HTML with string methods, or expects the tree to match the source exactly, breaks on parser repairs (`<tbody>` insertion), whitespace text nodes and script changes. Inspect the DOM in DevTools, not View Source.

**Using `innerHTML` with user data.** It parses the string as HTML and is the most common way to create a DOM-based cross-site scripting (XSS) hole ([[b3-xss-dom-based]]). Use `textContent` for text.

**Assuming a NodeList is an array.** `querySelectorAll` returns a `NodeList`, which has `forEach` and is iterable, but no `map` or `filter`. Convert with `Array.from` or spread when you need them ([[b1-array-from-isarray]]).

**Interleaving layout reads and writes in a loop.** Reading `offsetHeight` right after changing a style forces layout every iteration. Read all values first, then write ([[b3-layout-thrashing]]).

**Leaking detached nodes.** Removing an element from the page does not free it while a variable, cache or listener closure still references it.

## Interview perspective

"What is the DOM?" A strong answer says it is the browser's live object tree built by parsing HTML, exposed to JavaScript as a Web API, rooted at `document`, made of nodes of several types; that it differs from the source; and that changing it causes style, layout and paint work.

"What is the difference between a Node and an Element?" Every element is a node, but text, comment and document nodes are not elements. `Element` adds tag names, attributes and selector methods. Mention `childNodes` versus `children` as the practical consequence.

"Why do frameworks use a virtual DOM?" Not because each DOM call is slow, but because computing the difference between two UI states in plain JavaScript lets the framework apply a small, batched set of real DOM changes while you write declarative code. Strong candidates add that the virtual DOM has its own costs ([[b4-virtual-dom-limitations]]).

Follow-ups often include `DocumentFragment`, live versus static collections ([[b3-dom-live-collections]]), what causes reflow ([[b3-reflow-repaint]]) and Shadow DOM.

## Practice

1. Open any site, compare View Source with the Elements panel, and find three differences (inserted `tbody`, script-added nodes, whitespace).
2. In the console, take `document.body`, and log `childNodes.length` and `children.length`. Explain the difference.
3. Rewrite the worked example so that clicking an item toggles its `done` class, using one listener on the `ul`.

```quiz
Q: A script runs `const el = document.querySelector('#total'); el.remove();` and keeps `el` in a module-level variable. What is true afterwards?
- [ ] The element is destroyed and `el` becomes `null`
- [x] The element is no longer in the document but still exists in memory and can be appended again
- [ ] The element stays on the page because `el` still references it
- [ ] `el.textContent` now throws because the node is detached
> `remove()` only detaches the node from its parent. The JavaScript reference keeps the object alive, with its children and text intact, so it can be re-inserted. If nothing ever uses it again, it is a detached-node memory leak. Variables never become `null` on their own.
```

```quiz
Q: Why is `document.createTextNode('x') instanceof Element` false?
- [ ] Text nodes are created by a different document
- [ ] Only nodes inside the document are elements
- [x] Text nodes implement `Node` but not `Element`; only tag-based nodes are elements
- [ ] `createTextNode` returns a string, not an object
> The DOM has several node types. Element nodes come from tags and implement `Element`; text, comment and document nodes implement `Node` (via other interfaces) but not `Element`. Being in or out of the document does not change an object's type.
```

## Quick revision {#quick-revision}

- DOM = live tree of objects built by the HTML parser; root is `document`, then `documentElement` (`<html>`).
- DOM is not the source: parser repairs markup, whitespace becomes text nodes, scripts change the tree.
- DOM APIs are Web APIs (WHATWG DOM and HTML standards), not ECMAScript; Node.js has no `document`.
- Interfaces: `EventTarget` → `Node` → `Element` → `HTMLElement` → tag-specific (`HTMLInputElement`).
- Text and comments are nodes, not elements: `childNodes` vs `children`.
- Querying returns references to the same objects; appending an attached node moves it.
- `remove()` detaches; references keep nodes alive (leak risk).
- `textContent` for user text; `innerHTML` parses HTML (XSS).
- Changes mark the tree dirty; layout reads (`offsetHeight`) force synchronous layout. Batch reads, then writes; use `DocumentFragment` or `replaceChildren` for bulk inserts.
- Copy elements with `cloneNode`, not spread or `structuredClone`.

## Key takeaways {#key-takeaways}

- The DOM is the browser's live, object-based model of the page; JavaScript changes the page only by changing this tree.
- What you see in DevTools Elements is the DOM; View Source is only the original text.
- Elements are one node type among several, and the `Node`/`Element` split explains many API pairs.
- Element objects are host objects with identity: queries return the same object, appending moves it, and removing only detaches it.
- Treat user data as text, never as HTML.
- DOM changes are cheap to make but can be expensive to render; batch them and avoid interleaving layout reads with writes.
