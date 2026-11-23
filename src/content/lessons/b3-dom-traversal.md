---
summary: DOM traversal is moving from one node of the page's tree to its parent, children and siblings without searching the whole document again. You will learn the node-level and element-level navigation properties, why whitespace text nodes surprise beginners, and when the TreeWalker and NodeIterator objects are the better tool.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the difference between node-level properties (childNodes, firstChild, nextSibling) and element-level properties (children, firstElementChild, nextElementSibling)
  - Predict which text and comment nodes the parser creates from a piece of HTML, and how they affect traversal
  - Walk up, down and sideways through a tree with loops that terminate correctly at null
  - Use TreeWalker and NodeIterator with whatToShow masks and filters to visit a subtree
  - Choose between traversal properties, closest, querySelector and the traverser objects for a given task
---

## Introduction

Once you hold a reference to one element — the button that was clicked, the row being edited — you usually need its neighbours: the form that contains the button, the next row, the label before an input, every piece of text inside an article. You could search the whole document again with `querySelector`, but you already know *where* you are. The tree is right there; you only need to walk it.

**DOM traversal** is that walking: moving from a node to its parent, its children or its siblings by following the links every node keeps to its neighbours. The browser stores those links anyway, so following one is a constant-time pointer hop, not a search.

Traversal shows up in a great deal of real code. Event handlers move from `event.target` up to the component that owns it. Accessibility code moves focus to the next or previous item in a list. Rich-text editors, spell-checkers, search highlighters and translation tools visit every text node under a root. Testing libraries walk the tree to find what a user would see. Frameworks such as React keep their own trees, but when they reconcile with the page they still hop through `firstChild` and `nextSibling` on real DOM nodes.

This lesson covers three layers, from simplest to most powerful: parent and child properties, first/last and sibling properties, and the `TreeWalker` and `NodeIterator` objects for visiting whole subtrees.

## Before you start

- [[b3-dom]] — what the DOM is and the `Node → Element → HTMLElement` hierarchy.
- [[b3-dom-tree-model]] — the tree vocabulary: root, parent, child, sibling, descendant.
- [[b3-node-types]] — element, text, comment and document nodes, and their `nodeType` numbers (1, 3, 8, 9). Traversal constantly asks "what kind of node is this?".
- [[b3-dom-selecting]] — `querySelector` and friends, so you can compare searching with walking.

## The intuition

Think of the DOM as a family tree printed on paper. Every person has exactly one parent line above them, an ordered row of children below them, and brothers and sisters to their left and right. To get from yourself to your cousin you do not scan the whole page; you go up to your parent, up to your grandparent, then down to the right branch.

The DOM adds one twist that the family-tree picture hides: **not every member of the family is an element**. The text between tags, the line breaks and indentation you typed to make HTML readable, and comments are all nodes too, sitting in the same row of siblings as the elements. That is why the DOM gives you two sets of navigation properties — one that sees every node, and one that sees only elements.

## Nodes versus elements: why there are two sets of properties

Here is a small list, written the way people write HTML, with line breaks and indentation:

```html
<ul id="list">
  <li>Milk</li>
  <!-- seasonal -->
  <li>Eggs</li>
</ul>
```

The parser keeps every character between `<ul>` and `</ul>`. The newline and two spaces before the first `<li>` become a **text node**. The comment becomes a **comment node**. So the `<ul>` has seven child nodes, not two:

```mermaid title="Child nodes of the ul"
flowchart TD
  UL["ul#list"] --> T1["#text (whitespace)"]
  UL --> L1["li Milk"]
  UL --> T2["#text (whitespace)"]
  UL --> C["#comment"]
  UL --> T3["#text (whitespace)"]
  UL --> L2["li Eggs"]
  UL --> T4["#text (whitespace)"]
```

The DOM therefore offers each navigation in two flavours:

| Direction | Every node (`Node`) | Elements only (`Element` / `ParentNode`) |
|---|---|---|
| Up | `parentNode` | `parentElement` |
| All children | `childNodes` | `children` |
| First / last child | `firstChild`, `lastChild` | `firstElementChild`, `lastElementChild` |
| Siblings | `nextSibling`, `previousSibling` | `nextElementSibling`, `previousElementSibling` |
| Count | `childNodes.length` | `childElementCount` |

**Rule of thumb**: when you care about the page's structure (rows, items, buttons), use the element-only properties. Use the node-level ones when text and comments matter — editors, text extraction, and code that must preserve everything exactly.

## parentElement / children / childNodes {#b3-parentelement-children}

These three properties answer "who is above me?" and "who is directly below me?". `parentElement` returns the element that contains a node, `children` returns a collection of a node's child *elements*, and `childNodes` returns a collection of *all* its child nodes, including text and comments.

### Seeing the difference

```js title="children-vs-childnodes.js"
document.body.innerHTML = `<ul id="list">
  <li>Milk</li>
  <!-- seasonal -->
  <li>Eggs</li>
</ul>`;
const list = document.getElementById('list');

console.log('childNodes:', list.childNodes.length);
for (const node of list.childNodes) {
  console.log(' ', node.nodeType, node.nodeName, JSON.stringify(node.nodeValue));
}

console.log('children:', list.children.length);
for (const el of list.children) console.log(' ', el.tagName, el.textContent);

const eggs = list.children[1];
console.log(eggs.parentElement.id, eggs.parentNode === eggs.parentElement);
console.log(document.documentElement.parentNode.nodeName);
console.log(document.documentElement.parentElement);
```

```output
childNodes: 7
  3 #text "\n  "
  1 LI null
  3 #text "\n  "
  8 #comment " seasonal "
  3 #text "\n  "
  1 LI null
  3 #text "\n"
children: 2
  LI Milk
  LI Eggs
list true
#document
null
```

Walk through what happened. `childNodes` returned seven nodes: four whitespace text nodes (type 3), two `<li>` elements (type 1) and one comment (type 8). An element's `nodeValue` is `null`; a text or comment node's `nodeValue` is its text. `children` skipped everything that is not an element, so it holds exactly the two items you see on screen.

The last two lines show the one place where `parentNode` and `parentElement` differ. The `<html>` element's parent is the `Document` object. A document is a node but not an element, so `parentNode` returns it while `parentElement` returns `null`. The same happens for the top element inside a `DocumentFragment` or a shadow root (see [[b3-dom-shadow-dom-intro]]). Anywhere else the two properties return the same object.

### What the collections are

`childNodes` is a `NodeList` and `children` is an `HTMLCollection`. Both are **live**: they are views onto the tree, not copies, so adding or removing a child changes their `length` immediately. The next lesson, [[b3-dom-live-collections]], explains why this matters and how it causes loops to skip items. For now, two practical facts:

- Both have `length`, numeric indexing (`list.children[0]`) and work with `for...of`.
- Neither is an array. `NodeList` has `forEach`; `HTMLCollection` does not. Neither has `map` or `filter`. Use `Array.from(list.children)` or `[...list.children]` when you need array methods.

### Walking upward

Moving up is a loop over `parentElement` until it returns `null`:

```js title="ancestors.js"
document.body.innerHTML = `<main><section class="card"><p><b id="x">hi</b></p></section></main>`;
let el = document.getElementById('x');
const path = [];
while (el) {
  path.push(el.tagName);
  el = el.parentElement;
}
console.log(path.join(' > '));
```

```output
B > P > SECTION > MAIN > BODY > HTML
```

Writing this loop by hand is rarely necessary. `element.closest(selector)` walks the same chain, starting with the element itself, and returns the first ancestor that matches a CSS selector — for example `event.target.closest('.card')` in a delegated click handler (see [[b3-matches-closest]] and [[b3-event-delegation]]). Reach for the manual loop when the test is not expressible as a selector, such as "the nearest ancestor that scrolls".

> [!MISTAKE] Indexing childNodes as if it held elements
> `list.childNodes[0]` in formatted HTML is almost always a whitespace text node, so `list.childNodes[0].classList` is `undefined` and the next line throws. If you want the first item, use `list.children[0]` or `list.firstElementChild`. The bug often hides in development because some build steps minify HTML and remove the whitespace, then appears when the markup is hand-written.

### Cost

Reading `parentElement` is a pointer read. Indexing `children[i]` or reading `.length` is usually fast too, because browsers cache the collection's contents, but the cache is thrown away whenever the subtree changes. A loop that alternates "change the tree" and "read `children[i]`" can make the browser recount repeatedly. Read what you need first, then modify.

## firstChild / lastChild / nextSibling / previousSibling {#b3-first-last-child}

These properties move one step at a time. `firstChild` and `lastChild` jump from a node to the first or last of its children; `nextSibling` and `previousSibling` move to the neighbour immediately after or before a node under the same parent. Each returns `null` when there is nowhere to go. Like `childNodes`, they see **every** node, so their element-only twins — `firstElementChild`, `lastElementChild`, `nextElementSibling` and `previousElementSibling` — are what you normally want.

### Seeing them on a navigation bar

```js title="siblings.js"
document.body.innerHTML = `<nav>
  <a href="/">Home</a>
  <a href="/docs">Docs</a>
  <a href="/blog">Blog</a>
</nav>`;
const nav = document.querySelector('nav');

console.log(nav.firstChild.nodeName, '|', nav.firstElementChild.textContent);
console.log(nav.lastChild.nodeName, '|', nav.lastElementChild.textContent);

const docs = nav.children[1];
console.log(docs.nextSibling.nodeName, docs.nextElementSibling.textContent);
console.log(docs.previousElementSibling.textContent);
console.log(nav.lastElementChild.nextElementSibling);

for (let n = nav.firstChild; n !== null; n = n.nextSibling) {
  if (n.nodeType === Node.ELEMENT_NODE) console.log('link:', n.getAttribute('href'));
}
```

```output
#text | Home
#text | Blog
#text Blog
Home
null
link: /
link: /docs
link: /blog
```

`nav.firstChild` is the newline-and-spaces text node before the first link, so its `nodeName` is `#text`; `firstElementChild` skips it and lands on "Home". `docs.nextSibling` is again whitespace, while `nextElementSibling` is the "Blog" link. Asking for the sibling after the last link gives `null`, which is how every sibling loop knows to stop.

The final loop is the classic **sibling walk**: start at `firstChild`, follow `nextSibling` until `null`, and filter by `nodeType`. It visits each child exactly once and needs no collection, so it is safe even if you insert a node *after* the current one during the loop (the walk reaches it later). Removing the current node is not safe: once removed, its `nextSibling` is `null` and the loop ends early. Save the next pointer before removing:

```js title="remove-comments.js"
document.body.innerHTML = `<div id="d">a<!--1-->b<!--2--><!--3-->c</div>`;
const d = document.getElementById('d');
for (let n = d.firstChild; n !== null; ) {
  const next = n.nextSibling; // read before n leaves the tree
  if (n.nodeType === Node.COMMENT_NODE) n.remove();
  n = next;
}
console.log(d.innerHTML, d.childNodes.length);
```

```output
abc 3
```

The three text nodes "a", "b" and "c" remain as separate nodes, which is why `childNodes.length` is 3 even though they print as one string. `d.normalize()` would merge adjacent text nodes into one.

### Where sibling movement is used

- **Keyboard navigation.** In a menu or listbox, the Down arrow moves focus to `current.nextElementSibling ?? list.firstElementChild` (wrapping at the end). See [[b3-roving-tabindex]].
- **Insertion points.** `parent.insertBefore(newNode, ref.nextSibling)` inserts after `ref`; when `ref` is last, `nextSibling` is `null` and `insertBefore(x, null)` appends, so one line covers both cases. Modern code can write `ref.after(newNode)` (see [[b3-insertbefore-after]]).
- **Framework reconciliation.** DOM diffing code walks the old children with `firstChild`/`nextSibling` because text nodes matter to it: a text node rendered by a component must be updated, not skipped.

> [!WARNING] Whitespace is fragile
> Code like `label.nextSibling.focus()` works only while nothing sits between the label and the input. Reformatting the HTML, adding a comment, or a template engine changing indentation inserts a text node and breaks it. Prefer `nextElementSibling`, or better, a relationship that does not depend on position at all, such as `document.getElementById(label.htmlFor)`.

### Edge cases

- `firstChild` of an element with no children is `null`, and so is `firstChild` of a text node — text nodes never have children.
- Siblings must share a parent. The last `<li>` of one list has no `nextSibling` pointing into the next list, even when they are adjacent on screen.
- `document.firstChild` is often the `<!doctype html>` node (a `DocumentType`), not `<html>`. Use `document.documentElement` for the root element.

## TreeWalker / NodeIterator {#b3-traverser-apis}

The properties above move one step. To visit **every** node in a subtree — every text node in an article, every focusable element in a dialog — you could write a recursive function, but the DOM already ships two objects for this. A `TreeWalker` is a cursor that can move in any direction through a filtered view of a subtree. A `NodeIterator` is a simpler cursor that only moves forward and backward through the subtree in document order. Both are created from the document and take a root, a **`whatToShow`** bitmask of node types, and an optional **filter**.

### whatToShow and filters

`whatToShow` is a bitmask built from `NodeFilter` constants: `NodeFilter.SHOW_ELEMENT`, `SHOW_TEXT`, `SHOW_COMMENT`, `SHOW_ALL`, and others. Combine them with `|`, for example `NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT`.

The filter is either a function or an object with an `acceptNode(node)` method. It runs for every node that passes `whatToShow` and returns one of three answers:

| Return value | TreeWalker meaning | NodeIterator meaning |
|---|---|---|
| `NodeFilter.FILTER_ACCEPT` | Visit this node | Visit this node |
| `NodeFilter.FILTER_SKIP` | Do not visit this node, but do look at its children | Do not visit this node |
| `NodeFilter.FILTER_REJECT` | Do not visit this node **or anything below it** | Same as `FILTER_SKIP` |

The difference in the last row is the main reason to choose a `TreeWalker`: it can prune whole branches. Note one subtlety. A node excluded by `whatToShow` is treated like `FILTER_SKIP` — its children are still examined. So with `SHOW_TEXT`, the walker still descends into every element to find the text inside them.

### Collecting visible text with a TreeWalker

The task: gather the words of a blog post, ignoring whitespace-only text and anything inside `<script>`.

```js title="tree-walker-text.js"
document.body.innerHTML = `<article id="post">
  <h2>Release notes</h2>
  <p>Fixed <b>two</b> bugs.</p>
  <script>var x = 1;</script>
</article>`;
const root = document.getElementById('post');

const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
  acceptNode(node) {
    if (node.parentElement.closest('script')) return NodeFilter.FILTER_REJECT;
    return node.nodeValue.trim() ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP;
  },
});

const words = [];
while (walker.nextNode()) words.push(walker.currentNode.nodeValue.trim());
console.log(words);
```

```output
[ 'Release notes', 'Fixed', 'two', 'bugs.' ]
```

The walker starts with `currentNode` equal to the root. Each `nextNode()` call moves to the next accepted node in document order — a depth-first, pre-order walk — and returns it, or returns `null` at the end, which ends the loop. The filter dropped the whitespace text nodes and the script's text. "Fixed", "two" and "bugs." come out as three entries because they are three text nodes: the `<b>` splits the paragraph's text.

A filter using `closest` on every node is fine for an article; for very large trees it is cheaper to make the walker show elements too and return `FILTER_REJECT` when it meets the `<script>` element itself, so nothing under it is examined at all.

### Moving a TreeWalker in any direction

Besides `nextNode()` and `previousNode()`, a `TreeWalker` has `parentNode()`, `firstChild()`, `lastChild()`, `nextSibling()` and `previousSibling()`. Each moves `currentNode` within the filtered view and returns the new node, or returns `null` and stays put.

```js title="tree-walker-moves.js"
document.body.innerHTML = `<article id="post"><h2>T</h2><p>Fixed <b>two</b></p></article>`;
const w = document.createTreeWalker(document.getElementById('post'), NodeFilter.SHOW_ELEMENT);
console.log(w.currentNode.id);
console.log(w.firstChild().tagName, w.nextSibling().tagName, w.firstChild().tagName);
console.log(w.parentNode().tagName, w.parentNode().tagName, w.parentNode());
```

```output
post
H2 P B
P ARTICLE null
```

The last call returns `null` because a walker never leaves its root. That boundary is useful: a walker created on a dialog cannot wander into the rest of the page. You may also assign `walker.currentNode = someNode` to jump to any node.

### NodeIterator and what happens when the tree changes

A `NodeIterator` has only `nextNode()`, `previousNode()` and a `referenceNode`. Its strength is how it behaves when nodes are removed: the iterator is notified of removals and adjusts its position so it stays inside the tree. A `TreeWalker` keeps no such link; if its `currentNode` is removed, it is stranded in the detached node.

```js title="iterator-vs-walker-removal.js"
document.body.innerHTML = `<div id="box"><p>a</p><p>b</p><p>c</p></div>`;
const box = document.getElementById('box');

const it = document.createNodeIterator(box, NodeFilter.SHOW_ELEMENT);
console.log(it.nextNode().id, it.nextNode().textContent);
box.children[0].remove();   // remove "a", the iterator's current node
console.log(it.nextNode().textContent, it.nextNode().textContent, it.nextNode());

const tw = document.createTreeWalker(box, NodeFilter.SHOW_ELEMENT);
const b = tw.firstChild();
b.remove();                 // remove the walker's current node
console.log(tw.currentNode.textContent, tw.nextNode());
```

```output
box a
b c null
b null
```

The iterator was sitting on "a" when it was removed. It moved its reference to a node still in the tree, so the following calls produced "b" and "c" correctly. The walker was sitting on "b" when "b" was removed; `nextNode()` then searched inside the detached `<p>`, found nothing, and returned `null` — it never reached "c". If your loop removes nodes it visits, either use a `NodeIterator`, or collect the nodes into an array first and modify them after the walk.

### Why use these instead of recursion

A recursive function works and is often clearer for small jobs. The traverser objects earn their place when you need a cursor you can pause and resume (an editor's "find next" button), when the walk must go backwards (`previousNode()`), when you want pruning without writing it yourself, or when very deep trees could make recursion hit the JavaScript call-stack limit. `querySelectorAll` cannot help with text nodes at all, because CSS selectors only match elements.

> [!NOTE] Not run in a browser here
> The outputs in this lesson were produced with jsdom, a spec-based DOM implementation for Node. The behaviour shown follows the DOM Standard, which current Chrome, Firefox and Safari implement; open the browser console on a blank page to repeat them.

## How it works internally

Every node in a browser engine stores pointers to its parent, first child, last child, previous sibling and next sibling — a doubly linked list of children per parent. That is why `parentNode`, `firstChild` and `nextSibling` are constant-time reads, and why inserting a node in the middle of a long list is cheap.

`children[i]` and `childNodes[i]` are different. The engine has no array of children, so indexing means walking the linked list. Engines cache the last index visited and the length, so a forward loop `for (i = 0; i < c.length; i++)` stays linear overall, but the cache is invalidated by any change to the subtree. `firstElementChild` and `nextElementSibling` walk the sibling chain until they find an element, which is cheap in practice because only a few text nodes sit between elements.

None of these reads forces layout. Traversal only reads the tree structure, not geometry, so a traversal loop does not cause the layout thrashing described in [[b3-layout-thrashing]] — unless its body also reads something like `offsetHeight`.

## In real systems

- **Event delegation** uses `event.target.closest('[data-id]')`, an upward walk, to map a click on any inner element to the row that owns it.
- **Search highlighting** (browser extensions, documentation sites) uses a `TreeWalker` with `SHOW_TEXT` to find matches and wrap them in `<mark>`. Because wrapping changes the tree, robust implementations collect the text nodes first, then modify.
- **Focus traps** in modal dialogs walk the dialog's subtree to find the first and last focusable elements (see [[b3-focus-trap]]).
- **Sanitisers and linters** walk every node to remove disallowed elements and attributes before inserting untrusted HTML.

## Trade-offs and alternatives

| Need | Best tool | Why |
|---|---|---|
| Find matching elements anywhere | `querySelector` / `querySelectorAll` | Selector engine, concise, returns a static list |
| Nearest matching ancestor | `closest` | One call, includes the element itself |
| Immediate structure (parent, children, siblings) | Element-only properties | Constant time, ignore whitespace |
| Exact children including text | Node-level properties | Needed by editors and diffing code |
| Every text node in a subtree | `TreeWalker` with `SHOW_TEXT` | Selectors cannot match text |
| Walk while removing nodes | `NodeIterator`, or collect first | Survives removals |

## Common mistakes

- **Using `childNodes` or `firstChild` and getting whitespace.** Use `children` / `firstElementChild` unless text matters.
- **Calling array methods on collections.** `list.children.map` is `undefined`. Convert with `Array.from`.
- **Forgetting the `null` at the end.** `el.nextElementSibling.classList.add('x')` throws on the last element. Check, or use optional chaining: `el.nextElementSibling?.classList.add('x')`.
- **Removing the current node in a sibling loop.** Save `next` before removing.
- **Expecting `nextSibling` to cross parents.** Siblings share a parent; to reach the next item in a different list you must go up and down.
- **Expecting `parentElement` of `<html>` to be the document.** It is `null`; `parentNode` returns the document.

## Interview perspective

**"What is the difference between `children` and `childNodes`?"** A strong answer says `childNodes` is a `NodeList` of every child node including text and comments, `children` is an `HTMLCollection` of child elements only, both are live, and the practical difference comes from whitespace text nodes created by formatted HTML.

**"Write a function that returns all text in an element, excluding scripts."** Show a `TreeWalker` with `SHOW_TEXT` and a filter, or a recursive walk over `childNodes`. Mention that `textContent` would include script text and that `innerText` excludes it but triggers layout because it depends on CSS visibility (see [[b3-textcontent-innertext]]).

**Follow-up: "What is the difference between `FILTER_SKIP` and `FILTER_REJECT`?"** Skip hides the node but still examines its children; reject also hides its descendants — but only in a `TreeWalker`. A `NodeIterator` treats reject as skip.

**Follow-up: "How expensive is `nextSibling`?"** Constant time, because siblings are linked; contrast with `children[i]`, which may walk the list when the cache is cold.

```quiz
Q: For `<div>\n  <span>A</span>\n</div>`, what does `div.firstChild.nodeName` return?
- [ ] `SPAN`
- [x] `#text`
- [ ] `null`
- [ ] `DIV`
> The newline and spaces before `<span>` become a text node, and `firstChild` returns every kind of node, so the first one is that text node. `firstElementChild` would return the `SPAN`. `null` would only appear if the div had no children at all.
```

```quiz
Q: A TreeWalker filter returns `FILTER_REJECT` for a `<nav>` element. What happens to the links inside that nav?
- [ ] They are visited, because reject only affects the nav itself
- [x] They are not visited, because reject excludes the whole subtree in a TreeWalker
- [ ] The walker throws an error
- [ ] They are visited twice
> In a TreeWalker, `FILTER_REJECT` prunes the node and all its descendants. `FILTER_SKIP` is the value that hides only the node itself. In a NodeIterator the two would behave the same, which is the tempting confusion.
```

```quiz
Q: What does `document.documentElement.parentElement` return?
- [ ] The `document` object
- [ ] The `<head>` element
- [x] `null`
- [ ] `window`
> The parent of `<html>` is the Document node, which is not an element, so `parentElement` is `null`. `parentNode` would return the document.
```

## Practice

1. Write `nextItem(el)` that returns the next element sibling, wrapping to the first sibling at the end. Test it on the last item.
2. Using a `TreeWalker`, count how many words a page contains, excluding `<script>`, `<style>` and elements with the `hidden` attribute. Use `FILTER_REJECT` on those elements.
3. Write a function that removes every comment node in the document. Do it once with a `NodeIterator` and once with a `TreeWalker` that collects nodes first, and explain why the naive `TreeWalker` version can miss nodes.
4. Write `depth(node)` that returns how many `parentNode` steps lead to the document.

## Quick revision {#quick-revision}

- Node-level: `parentNode`, `childNodes`, `firstChild`, `lastChild`, `nextSibling`, `previousSibling` — include text and comment nodes.
- Element-level: `parentElement`, `children`, `firstElementChild`, `lastElementChild`, `nextElementSibling`, `previousElementSibling`, `childElementCount`.
- Formatted HTML creates whitespace text nodes between elements; that is why `firstChild` is often `#text`.
- `parentElement` is `null` when the parent is a Document, DocumentFragment or ShadowRoot; `parentNode` returns that node.
- `childNodes` is a live `NodeList` (has `forEach`); `children` is a live `HTMLCollection` (no `forEach`). Neither has `map`.
- All navigation properties return `null` at the edge; loops end on `null`.
- `closest(selector)` walks up including the element itself.
- `TreeWalker`: any direction, root-bounded, `FILTER_REJECT` prunes subtrees, stranded if its current node is removed.
- `NodeIterator`: forward/back only, reject behaves as skip, survives removals.
- Traversal reads structure only; it does not force layout.

## Key takeaways {#key-takeaways}

- The DOM is a linked tree; moving to a parent, child or sibling is a constant-time pointer hop, not a search.
- There are two sets of navigation properties because text and comments are nodes too; choose the element-only set for structure.
- Every walk ends at `null`, and code must handle that edge.
- `TreeWalker` and `NodeIterator` visit whole subtrees with type masks and filters, and are the only built-in way to visit text nodes in bulk.
- Modifying the tree during a walk is the most common traversal bug; save the next pointer, use a `NodeIterator`, or collect first.
