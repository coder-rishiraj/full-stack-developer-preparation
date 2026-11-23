---
summary: The DOM is a tree of typed nodes linked by parent, child and sibling pointers. You will learn the node types the browser creates, how to move around the tree without tripping over whitespace text nodes, and how DocumentFragment lets you build a subtree off-page and insert it in one step.
difficulty: beginner
minutes: 45
objectives:
  - Identify the node types in a document and test for them with nodeType and instanceof
  - Explain why whitespace in HTML produces text nodes and how that affects navigation
  - Navigate the tree with node-level and element-level parent, child and sibling properties
  - Explain the rules every tree obeys (one parent, no cycles, ordered children)
  - Use DocumentFragment to batch insertions and explain what happens to it after insertion
---

## Introduction

In [[b3-dom]] you saw that the browser turns HTML into a tree of objects. This lesson looks at that tree as a data structure: what kinds of node it holds, how the nodes are linked, and what rules the tree enforces when you change it.

This matters for very practical reasons. A loop that walks `firstChild` and `nextSibling` will meet text nodes made of nothing but newlines and crash when it calls an element method on them. Code that appends the same element in two places will find it only in the second one. A function that builds 500 rows directly in the live document can be noticeably slower than one that builds them in a fragment. All three are consequences of the tree model, and once you know the model they stop being surprises.

## Before you start

- [[b3-dom]] — what the DOM is, the `Node` → `Element` hierarchy, and `childNodes` versus `children`.
- **Trees as a data structure** — a root, parents, children and leaves. If the words are unfamiliar, [[a6-binary-trees]] introduces them.
- Basic HTML nesting.

## The intuition

Picture a family tree drawn on paper, but with a strict rule: everybody has exactly one parent (except the founder at the top), and siblings stand in a fixed left-to-right order. Every person also has a label saying what kind of entry they are: a person, a note scribbled in the margin, or the book itself.

The DOM is that tree. The founder is the `Document`. Elements are the people. Text and comments are the notes, which can sit between people as siblings but can never have children of their own. Each node knows its parent, its first and last child, and its immediate neighbours to the left and right. Everything else, such as "all descendants" or "the closest ancestor that is a form", is computed by following those links.

## Node Types (Element, Text, Comment, Document) {#b3-node-types}

Every object in the DOM tree is a **node**, and every node has a **node type**: a number in its `nodeType` property that says what kind of node it is. The type decides which properties the node has and where it is allowed to appear in the tree.

### The types you will meet

The DOM Standard defines twelve node type constants, but several are legacy (attribute nodes are no longer in the tree; entity types were removed). In HTML documents you work with six:

| Constant | Value | Interface | Created from | `nodeName` |
|---|---|---|---|---|
| `Node.ELEMENT_NODE` | 1 | `Element` | A tag such as `<p>` | Upper-case tag name, `"P"` |
| `Node.TEXT_NODE` | 3 | `Text` | Characters between tags, including whitespace | `"#text"` |
| `Node.COMMENT_NODE` | 8 | `Comment` | `<!-- ... -->` | `"#comment"` |
| `Node.DOCUMENT_NODE` | 9 | `Document` | The page itself | `"#document"` |
| `Node.DOCUMENT_TYPE_NODE` | 10 | `DocumentType` | `<!doctype html>` | `"html"` |
| `Node.DOCUMENT_FRAGMENT_NODE` | 11 | `DocumentFragment` | Created by script (and `<template>` content, shadow roots) | `"#document-fragment"` |

Two more exist but are rare in HTML: `ATTRIBUTE_NODE` (2) for `Attr` objects, which you get from `el.getAttributeNode()` but which are never children in the tree, and `PROCESSING_INSTRUCTION_NODE` (7) and `CDATA_SECTION_NODE` (4), which appear only in XML documents.

### Seeing them in a real tree

```js title="node-types.js"
document.body.innerHTML = '<p>Hi <!-- note --><b>there</b></p>';
const p = document.querySelector('p');

for (const node of p.childNodes) {
  console.log(node.nodeType, node.nodeName, JSON.stringify(node.nodeValue));
}
console.log(document.nodeType, document.nodeName);
console.log(document.doctype.nodeType, document.doctype.name);
```

```output
3 #text "Hi "
8 #comment " note "
1 B null
9 #document
10 html
```

The paragraph has three children, not one. The text `"Hi "` (with its trailing space) is a text node; the comment is a comment node whose `nodeValue` is its contents; the `<b>` is an element. For elements, `nodeValue` is `null` because an element's content lives in its children, not in the element itself. For text and comment nodes, `nodeValue` (and the equivalent `data` property) holds the characters.

### Whitespace becomes text nodes

The most surprising consequence is that indentation in your HTML becomes part of the tree. Between `<ul>` and the first `<li>` there is a newline and some spaces; the parser keeps them as a text node.

```js title="whitespace-nodes.js"
document.body.innerHTML = `<ul>
  <li>One</li>
  <li>Two</li>
</ul>`;
const ul = document.querySelector('ul');

console.log(ul.childNodes.length, ul.children.length);
console.log(ul.firstChild.nodeName, JSON.stringify(ul.firstChild.data));
console.log(ul.firstElementChild.nodeName);
```

```output
5 2
#text "\n  "
LI
```

Five child nodes, two child elements: text, `li`, text, `li`, text. The browser does not render this whitespace inside a list, but it is still in the DOM. This is the reason to prefer the element-only navigation properties covered in the next section.

### Testing a node's type

There are two reliable ways to ask "what is this node?". Comparing `node.nodeType === Node.ELEMENT_NODE` is fast, works across iframes (each frame has its own `Element` constructor, so `instanceof` against the wrong frame's constructor returns `false`), and is what most library code does. `instanceof` is more readable and also tells you the specific interface, for example `node instanceof HTMLInputElement`, which TypeScript uses to narrow types. Avoid comparing `nodeName` strings for type tests: it is upper case for HTML elements but preserves case for SVG elements such as `"linearGradient"`.

### What each type can contain

Node types also have structural rules. A `Document` can have at most one element child (the `<html>` element) and one doctype. Text and comment nodes are leaves; trying to append a child to a text node throws a `HierarchyRequestError`. Elements and fragments can hold elements, text and comments. These rules are enforced on every insertion, so the tree can never reach an invalid shape.

> [!NOTE] Text node splitting and merging
> Adjacent text nodes can exist, for example after `p.append('a', 'b')`. They render as one run of text. `p.normalize()` merges adjacent text nodes and removes empty ones; `textNode.splitText(n)` does the opposite. You rarely need either, but they explain why a paragraph that looks like one string can have several text children.

## Parent / Child / Sibling Relationships {#b3-parent-child-sibling}

Every node in the DOM sits in a fixed position defined by three relationships. Its **parent** is the node directly above it. Its **children** are the nodes directly below it, in document order. Its **siblings** are the other children of the same parent; the ones immediately before and after it are its previous and next siblings. Moving around the tree means following these links.

### Two families of properties

The DOM provides each link twice: once counting every node, and once counting only elements. Which you choose decides whether whitespace text and comments appear in your walk.

| Relationship | Any node (`Node`) | Elements only |
|---|---|---|
| Parent | `parentNode` | `parentElement` |
| All children | `childNodes` (live `NodeList`) | `children` (live `HTMLCollection`) |
| First / last child | `firstChild`, `lastChild` | `firstElementChild`, `lastElementChild` |
| Neighbours | `previousSibling`, `nextSibling` | `previousElementSibling`, `nextElementSibling` |
| Count | `childNodes.length` | `childElementCount` |

The node versions come from `Node`; the element versions come from the `ParentNode` and `NonDocumentTypeChildNode` mixins and exist on elements, documents and fragments. In application code you nearly always want the element versions. The node versions are for code that must see text, such as a rich-text editor or a function that counts words.

`parentNode` and `parentElement` differ only at the top. For the `<html>` element, `parentNode` is the `document`, while `parentElement` is `null`, because the document is not an element. The same happens for the top-level children of a `DocumentFragment` or shadow root.

```js title="relationships.js"
document.body.innerHTML = `<nav>
  <a href="/">Home</a>
  <a href="/shop" class="active">Shop</a>
  <a href="/help">Help</a>
</nav>`;
const active = document.querySelector('.active');

console.log(active.parentElement.tagName);
console.log(active.previousSibling.nodeName);          // whitespace text
console.log(active.previousElementSibling.textContent);
console.log(active.nextElementSibling.textContent);
console.log(active.parentElement.lastElementChild.nextElementSibling);

const html = document.documentElement;
console.log(html.parentNode === document, html.parentElement);
```

```output
NAV
#text
Home
Help
null
true null
```

`previousSibling` of the active link is the newline-and-spaces text node, which is useless to most code; `previousElementSibling` skips it and finds the Home link. Running off the end of a list of siblings gives `null`, never an error, so loops over siblings end naturally with `while (el)`.

### Walking a subtree

The links make it easy to write your own traversals. A depth-first walk over elements needs only `firstElementChild` and `nextElementSibling`:

```js title="walk.js"
document.body.innerHTML =
  '<main><h1>Title</h1><section><p>One</p><p>Two</p></section></main>';

function walk(el, depth = 0) {
  console.log('  '.repeat(depth) + el.tagName.toLowerCase());
  for (let child = el.firstElementChild; child; child = child.nextElementSibling) {
    walk(child, depth + 1);
  }
}
walk(document.querySelector('main'));
```

```output
main
  h1
  section
    p
    p
```

This visits nodes in **document order**: a node, then its first child's whole subtree, then the next sibling. It is the same order `querySelectorAll` returns results in. For large trees or when you need filtering, the built-in `TreeWalker` ([[b3-traverser-apis]]) does the same job without recursion, and [[b3-dom-traversal]] covers traversal patterns in depth.

### The rules the tree enforces

Three invariants hold at all times, and they explain several "surprising" behaviours.

**A node has at most one parent.** Inserting a node that is already in the tree first removes it from its old position. `list.append(list.firstElementChild)` moves the first item to the end; it does not duplicate it. To have the same content in two places, clone it.

**There are no cycles.** You cannot insert a node inside its own descendant: `child.append(parent)` throws `HierarchyRequestError`.

**Children are ordered.** `childNodes[0]` is always the first child in document order, which is the order the parser met them and the order they render in normal flow.

### Live collections

`childNodes` and `children` are **live**: they are views on the tree, not copies. If a child is added or removed, an existing collection object reflects it immediately. This bites in loops that remove items while iterating by index:

```js title="live-children.js"
document.body.innerHTML = '<ul><li>a</li><li>b</li><li>c</li><li>d</li></ul>';
const ul = document.querySelector('ul');

for (let i = 0; i < ul.children.length; i++) {
  ul.children[i].remove();          // the collection shrinks under the loop
}
console.log(ul.children.length, ul.textContent);
```

```output
2 bd
```

Removing `a` shifts `b` to index 0 while `i` moves to 1, so every other item survives. Copy first (`for (const li of [...ul.children])`) or remove from the end. [[b3-dom-live-collections]] covers live and static collections in detail.

## DocumentFragment {#b3-document-fragment}

A **DocumentFragment** is a lightweight node that can hold children but is not part of the document. You build a group of nodes inside it, and when you insert the fragment into the page, its children move into the page and the fragment itself is left empty. It has no parent, renders nothing and has no tag, so it never appears in the final tree.

### Why it exists

Adding nodes to the live document one at a time has two costs. Each insertion is a mutation of the rendered tree: the browser has to note style and layout as dirty, `MutationObserver`s are queued, and if code reads layout between insertions, layout runs again. And code that wants several sibling nodes to appear together has no single object to pass around. A fragment solves both: it is an off-document container you can fill freely, then insert in one operation.

### How insertion works

```js title="fragment-basics.js"
document.body.innerHTML = '<ul id="list"></ul>';
const list = document.getElementById('list');

const fragment = document.createDocumentFragment();   // or: new DocumentFragment()
for (const name of ['Ada', 'Grace', 'Linus']) {
  const li = document.createElement('li');
  li.textContent = name;
  fragment.append(li);
}

console.log(fragment.nodeType, fragment.childNodes.length, fragment.parentNode);
list.append(fragment);
console.log(list.children.length, fragment.childNodes.length);
console.log(list.innerHTML);
```

```output
11 3 null
3 0
<li>Ada</li><li>Grace</li><li>Linus</li>
```

Before insertion the fragment (node type 11) holds three items and has no parent. `list.append(fragment)` does not put the fragment into the list; it moves the fragment's **children** into the list, in order, and the fragment ends up empty. Appending the same fragment again would add nothing. If you need to insert the same structure twice, clone the fragment first with `fragment.cloneNode(true)`.

### Does it make things faster?

The usual explanation, "a fragment avoids a reflow per insertion", needs care. Modern browsers already defer layout until it is needed, so a loop that only appends elements to the live document does *not* run layout once per element. The measurable benefits of a fragment are that the insertion is a single tree mutation (one mutation record, one set of style invalidations for the parent), that you cannot accidentally force layout part-way through because the nodes are not yet rendered, and that the code is clearer. For a handful of nodes the difference is negligible; for hundreds or thousands it is real, and the habit costs nothing.

Modern APIs often make an explicit fragment unnecessary: `append`, `prepend`, `before`, `after`, `replaceWith` and `replaceChildren` all accept several nodes at once (`list.append(...items)`) and internally wrap them in a fragment exactly this way.

### Fragments you already use

Fragments appear in three other places. The `content` property of a `<template>` element is a `DocumentFragment` holding the template's parsed markup, inert until you clone it into the page:

```js title="template-content.js"
document.body.innerHTML =
  '<template id="row"><tr><td class="name"></td><td class="qty"></td></tr></template>' +
  '<table><tbody id="rows"></tbody></table>';

const template = document.getElementById('row');
console.log(template.content instanceof DocumentFragment);

for (const [name, qty] of [['Milk', 2], ['Eggs', 12]]) {
  const row = template.content.cloneNode(true);       // deep copy of the fragment
  row.querySelector('.name').textContent = name;
  row.querySelector('.qty').textContent = String(qty);
  document.getElementById('rows').append(row);
}
console.log(document.getElementById('rows').children.length);
```

```output
true
2
```

Each iteration clones the template's fragment (`cloneNode(true)` copies the whole subtree), fills it in using `querySelector`, which fragments support, and appends it. The template itself is untouched, so it can be cloned again. A **shadow root** is also a kind of `DocumentFragment` ([[b3-dom-shadow-dom-intro]]), and `Range.createContextualFragment()` parses an HTML string into a fragment.

> [!WARNING] Fragments do not keep references to inserted nodes
> After insertion the fragment is empty. Code that keeps `fragment` around and later calls `fragment.querySelector(...)` to update the inserted rows finds nothing. Keep references to the element nodes themselves, or query the live parent.

## How it works internally

Engines store each node with pointers to its parent, first child, last child, previous sibling and next sibling: essentially a doubly linked list of children per parent. That is why `nextSibling` and `parentNode` are constant-time, why `appendChild` is constant-time (link at the end), and why `childNodes[i]` for large `i` may require walking the list. Engines cache the last index accessed so sequential loops stay fast.

Every insertion runs the DOM Standard's **pre-insert validity checks** (is the parent allowed to have children, would this create a cycle, is the child type allowed here) and then the insertion steps: remove the node from its old parent, link it in, queue mutation records, and run "insertion steps" for special elements, such as starting a fetch for an `<img>` or executing a newly created `<script>` (scripts inserted via `innerHTML` do not run). Inserting a fragment performs these steps for each child but as a single mutation of the target parent.

## In real systems

Rendering lists is the main use of fragments and `template` elements in framework-free code, and frameworks use the same primitives: Lit and many Web Components clone `<template>` content; Vue and Svelte compile templates into code that builds nodes and inserts them in groups. Rich-text editors such as ProseMirror work at the node-type level, because formatted text is a sequence of text nodes inside inline elements, and selections are expressed as (node, offset) pairs. Testing libraries rely on node types too: Testing Library's text matchers read text nodes, and snapshot serialisers print comment nodes that frameworks leave as placeholders (Vue uses empty comment nodes to mark where a conditional block will appear).

## Common mistakes

**Calling element methods on text nodes.** `ul.firstChild.classList.add('x')` throws because `firstChild` is whitespace text. Use `firstElementChild`.

**Expecting `append` to copy.** It moves. To place a node twice, `cloneNode(true)` it.

**Modifying a live collection while indexing through it.** Copy to an array first.

**Reusing an emptied fragment.** After insertion it has no children; clone before inserting if you need it again.

**Using `parentElement` to climb to the document.** It returns `null` at the top; use `parentNode` or `ownerDocument`.

## Interview perspective

Common questions are "What node types are there?" (element 1, text 3, comment 8, document 9, doctype 10, fragment 11), "`childNodes` versus `children`?" (all nodes in a live `NodeList` versus element-only live `HTMLCollection`), and "What is a `DocumentFragment` for?". For the last one, a strong answer gives the mechanics (children move, fragment empties) and an honest account of performance: it batches the insertion into one mutation and prevents interleaved layout, rather than claiming the browser reflows on every append. Follow-ups might ask how `<template>` relates to fragments, or ask you to write a recursive tree walk.

## Practice

1. Write `countNodes(root)` that returns an object with counts of element, text and comment nodes under `root`.
2. Write `nextMatching(el, selector)` that returns the next element sibling matching a selector, or `null`.
3. Render 1,000 rows using a `<template>` and a single fragment insertion.

```quiz
Q: For `<ul>\n  <li>A</li>\n</ul>`, what is `ul.firstChild`?
- [ ] The `li` element
- [x] A text node containing the newline and spaces
- [ ] `null`, because whitespace is ignored
- [ ] The text node `"A"`
> The parser keeps whitespace between tags as text nodes, so the first child is `"\n  "`. `firstElementChild` would give the `li`. `"A"` is a child of the `li`, not of the `ul`.
```

```quiz
Q: After `list.append(fragment)`, what does `fragment.childNodes.length` return?
- [x] 0, because the fragment's children moved into `list`
- [ ] The same count as before, because the fragment was copied
- [ ] It throws, because a fragment can only be used once
- [ ] 1, because the fragment itself is now a child of `list`
> Inserting a fragment moves its children into the target and leaves the fragment empty but usable. The fragment is never inserted itself, and nothing is copied.
```

## Quick revision {#quick-revision}

- Node types: element 1, text 3, comment 8, document 9, doctype 10, fragment 11 (`Node.ELEMENT_NODE` etc.).
- Elements have `nodeValue === null`; text and comments hold their characters in `nodeValue`/`data`.
- Whitespace between tags becomes text nodes; use element-only properties to skip them.
- Node vs element pairs: `parentNode`/`parentElement`, `childNodes`/`children`, `firstChild`/`firstElementChild`, `nextSibling`/`nextElementSibling`.
- `html.parentElement` is `null`; `html.parentNode` is `document`.
- One parent per node: inserting moves; no cycles (`HierarchyRequestError`); children ordered.
- `childNodes` and `children` are live; copy before removing in a loop.
- `DocumentFragment`: off-document container; inserting moves its children and empties it.
- `<template>.content` is a fragment; clone it with `cloneNode(true)`.
- Multi-node `append(...nodes)` and `replaceChildren` batch like a fragment.

## Key takeaways {#key-takeaways}

- The DOM is a tree of typed nodes, and text, comments and whitespace are real nodes in it.
- Choose element-only navigation unless you need text, and expect `null` at the ends.
- The tree enforces one parent per node, so inserting an existing node moves it.
- Live collections change under you; take a static copy before mutating.
- A `DocumentFragment` lets you build a subtree off-page and insert it as one mutation, after which it is empty.
