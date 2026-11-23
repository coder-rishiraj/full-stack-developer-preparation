---
summary: The Selection API describes what the user has highlighted on the page, and the Range interface describes any stretch of the DOM between two boundary points. You will learn how to read and change the selection, how ranges are positioned with containers and offsets, and how editors, highlighters and "share this quote" buttons use them.
difficulty: intermediate
minutes: 40
objectives:
  - Explain anchor, focus, collapsed and direction for a `Selection`
  - Read the selected text and its position with `window.getSelection()` and `getRangeAt`
  - Create and manipulate `Range` objects using container/offset boundary points
  - Save and restore a caret position across re-renders
  - Choose between `Range`, `StaticRange` and the CSS Custom Highlight API for a feature
---

## Introduction

When you drag across a paragraph, the browser paints the text blue. Behind that paint is a data structure your code can read and change: the **selection**. It powers features you use every day — the floating "Quote" or "Share" button on Medium, the comment bubble in Google Docs, "copy as Markdown" tools, the caret (blinking cursor) in every rich-text editor, and spell-check underlines.

The browser exposes it through two interfaces. **`Selection`**, from `window.getSelection()`, represents what the user has highlighted or where the caret is. **`Range`** represents a stretch of the document between two points, whether selected or not. A selection *contains* a range, so learning one means learning both. This lesson covers both, then shows how they fit together in real features.

## Before you start

- **The DOM tree** — nodes, text nodes, children and offsets within them. See [[b3-dom-tree-model]] and [[b3-dom-traversal]].
- **DOM events** — the `selectionchange` event and mouse events. See [[b3-dom-events]].
- **contenteditable** — most caret manipulation happens in editable regions, covered in [[b3-contenteditable]].

## The intuition

Think of the document as a long line of characters and elements laid end to end. A **boundary point** is a position *between* two things on that line, like the gap where a text cursor sits. A range is the stretch between two such gaps. A collapsed range — both gaps the same — is just a caret.

The selection is the range the *user* controls, plus one extra fact: which end they started at. If you drag from left to right, the start is where you pressed and the end is where you let go. Drag right to left and it is reversed, even though the highlighted text is identical. That is why `Selection` speaks of **anchor** (where it began) and **focus** (where it is now), while `Range` speaks of **start** and **end** (always in document order).

## Boundary points: container and offset

Every position the API uses is a pair **(container node, offset)**. The meaning of the offset depends on the container:

- If the container is a **text node**, the offset counts characters (strictly, UTF-16 code units) inside it. `(text "Hello", 2)` is between `e` and `l`.
- If the container is an **element**, the offset counts child nodes. `(<p>, 1)` is between the paragraph's first and second child.

Given `<p>Hello <b>world</b></p>`, the paragraph has two children: the text node `"Hello "` and the `<b>` element. The position just before "world" can be written as `(<p>, 1)`, as `(<b>, 0)`, or as `("world" text node, 0)`. All three describe the same visual spot. The browser may report whichever form fits how the selection was made, so code that compares positions should use `Range.compareBoundaryPoints` or `Node.compareDocumentPosition`, not compare containers and offsets directly.

## window.getSelection() {#b3-window-getselection}

`window.getSelection()` returns the document's `Selection` object: the browser's record of what the user has highlighted, or where the caret is when nothing is highlighted. It is a single, live object per document — calling `getSelection()` twice returns the same object, and its properties change as the user selects. (`document.getSelection()` returns the same thing.)

### Reading the selection

```js title="log-selection.js"
document.addEventListener('selectionchange', () => {
  const sel = window.getSelection();
  console.log({
    text: sel.toString(),
    type: sel.type,              // 'None' | 'Caret' | 'Range'
    collapsed: sel.isCollapsed,  // true when it is just a caret
    anchor: [sel.anchorNode?.nodeName, sel.anchorOffset],
    focus: [sel.focusNode?.nodeName, sel.focusOffset],
    ranges: sel.rangeCount,
    direction: sel.direction,    // 'forward' | 'backward' | 'none' (newer browsers)
  });
});
```

Selecting "llo wo" in `<p>Hello <b>world</b></p>` from left to right would log text `"llo wo"`, type `"Range"`, anchor `["#text", 2]` inside "Hello ", focus `["#text", 2]` inside "world". Dragging the other way swaps anchor and focus. (The logging was described from the specification; selection needs a real browser and was not run here.)

The key properties are:

| Property | Meaning |
|---|---|
| `anchorNode`, `anchorOffset` | where the user started selecting |
| `focusNode`, `focusOffset` | where the selection currently ends (moves with Shift+arrow) |
| `isCollapsed` | anchor and focus are the same point (a caret, or nothing) |
| `type` | `"None"` (no selection), `"Caret"` (collapsed), `"Range"` (something highlighted) |
| `rangeCount` | number of ranges: 0 or 1 in practice |
| `toString()` | the selected text as rendered, without markup |

`rangeCount` can technically exceed 1: Firefox lets users Ctrl-drag to select several separate regions, and exposes each as a range. Chromium and Safari support only one. Write code that uses `getRangeAt(0)` but does not crash if there are more.

### The selectionchange event

`selectionchange` fires on `document` whenever the selection changes, whether by mouse, keyboard or script. It does not bubble from elements and carries no data, so read the selection inside the handler. It can fire many times per second during a drag; for a floating toolbar, many apps wait for `mouseup`/`keyup`, or debounce, before showing UI. Text inside `<input>` and `<textarea>` is a special case covered below.

### Changing the selection

`Selection` has methods to set it from code:

| Method | Effect |
|---|---|
| `removeAllRanges()` | clear the selection |
| `addRange(range)` | select a `Range` (after clearing, normally) |
| `collapse(node, offset)` | place a caret at a point |
| `selectAllChildren(node)` | select everything inside a node |
| `setBaseAndExtent(aNode, aOff, fNode, fOff)` | set anchor and focus directly, including backwards |
| `extend(node, offset)` | move the focus, keeping the anchor |
| `modify(alter, direction, granularity)` | move like the keyboard does, e.g. `('extend', 'forward', 'word')` (non-standard but supported in all major engines) |

Selecting the contents of a code block when it is clicked:

```js title="select-code.js"
document.querySelectorAll('pre code').forEach((code) => {
  code.addEventListener('dblclick', () => {
    window.getSelection().selectAllChildren(code);
  });
});
```

Changing the selection moves the user's caret and their highlight, so only do it in response to a clear user action.

### Form fields are different

Text in `<input>` and `<textarea>` is not part of the DOM tree as text nodes, so `window.getSelection()` cannot describe positions inside it. Use the element's own properties: `selectionStart`, `selectionEnd`, `selectionDirection`, `setSelectionRange(start, end)` and `setRangeText(text)`:

```js title="wrap-bold.js"
// Wraps the selected text in a textarea with ** for Markdown bold.
function wrapBold(textarea) {
  const { selectionStart: s, selectionEnd: e } = textarea;
  textarea.setRangeText(`**${textarea.value.slice(s, e)}**`, s, e, 'select');
  textarea.focus();
}
```

`setRangeText` replaces the characters between `s` and `e`; the final `'select'` argument selects the inserted text. What the document selection reports while the user selects inside a textarea differs between browsers, so do not rely on it.

## Selection Ranges {#b3-selection-ranges}

A **`Range`** is an object that represents a fragment of the document between two boundary points: a start `(startContainer, startOffset)` and an end `(endContainer, endOffset)`, with the start always before or at the end in document order. Ranges exist independently of the selection; you can create many of them, use them to measure or change content, and only sometimes hand one to the selection.

### Creating ranges

```js title="range-basics.js"
// Assumes <p id="p">Hello <b>world</b></p>.
const p = document.querySelector('#p');
const text = p.firstChild;              // the "Hello " text node

const range = document.createRange();   // or new Range()
range.setStart(text, 1);                // after "H"
range.setEnd(p.querySelector('b').firstChild, 3); // after "wor"

console.log(range.toString());          // "ello wor"
console.log(range.commonAncestorContainer === p); // true
```

`setStart`/`setEnd` take a container and offset. Helpers set positions relative to nodes: `setStartBefore(node)`, `setStartAfter(node)`, `setEndBefore`, `setEndAfter`, `selectNode(node)` (the node itself) and `selectNodeContents(node)` (everything inside it). `collapse(toStart)` makes the range a caret at one end. If you set the end before the start, the browser collapses the range to the new point instead of throwing; an offset larger than the container's length throws `IndexSizeError`.

### Getting the user's range

The connection between the two interfaces is `sel.getRangeAt(index)`:

```js title="selected-range.js"
const sel = window.getSelection();
if (sel.rangeCount > 0) {
  const range = sel.getRangeAt(0);
  console.log(range.startContainer, range.startOffset, range.endContainer, range.endOffset);
}
```

The returned range is in document order even for a backward selection. In current browsers it is **live** and linked to the selection: changing the range moves the highlight. Clone it with `range.cloneRange()` before storing or modifying it if you do not want that.

### Measuring

`range.getBoundingClientRect()` gives the box around the range on screen, and `getClientRects()` one rectangle per line. This is how a floating toolbar is positioned:

```js title="toolbar.js"
// Assumes a hidden, absolutely positioned <div id="toolbar">.
const toolbar = document.querySelector('#toolbar');
document.addEventListener('mouseup', () => {
  const sel = window.getSelection();
  if (sel.isCollapsed || sel.rangeCount === 0) {
    toolbar.hidden = true;
    return;
  }
  const rect = sel.getRangeAt(0).getBoundingClientRect();
  toolbar.style.left = `${rect.left + rect.width / 2 + window.scrollX}px`;
  toolbar.style.top = `${rect.top + window.scrollY - 40}px`;
  toolbar.hidden = false;
});
```

`getBoundingClientRect` is relative to the viewport, so the code adds the scroll offset for a document-positioned toolbar.

### Changing content with ranges

Ranges can extract, copy, delete and insert content, splitting text nodes and elements at the boundaries as needed:

| Method | Effect |
|---|---|
| `cloneContents()` | returns a `DocumentFragment` copy; the document is unchanged |
| `extractContents()` | removes the content and returns it as a fragment |
| `deleteContents()` | removes the content |
| `insertNode(node)` | inserts a node at the range's start |
| `surroundContents(newParent)` | wraps the content in an element |

`surroundContents` is the obvious way to build a highlighter — wrap the selection in `<mark>` — but it throws `InvalidStateError` if the range *partially* contains a non-text node, such as a selection that begins in plain text and ends halfway through a `<b>`. The robust alternative is `const frag = range.extractContents(); mark.append(frag); range.insertNode(mark);`, which splits the `<b>` properly. Even that changes the DOM structure, which conflicts with frameworks that own the DOM. The next subsection gives a better tool for pure highlighting.

### Live ranges, StaticRange and highlights

A `Range` is **live**: when the DOM changes, the browser updates its boundaries so they still point at sensible places (inserting text before the range shifts its offsets). That bookkeeping has a cost on every DOM mutation while the range exists. **`StaticRange`** (`new StaticRange({ startContainer, startOffset, endContainer, endOffset })`) is a lightweight snapshot that does not update; it is what `beforeinput` events report in `getTargetRanges()`.

The **CSS Custom Highlight API** paints ranges without changing the DOM. You register ranges under a name and style them with `::highlight(name)`:

```js title="highlight.js"
const range = document.createRange();
range.selectNodeContents(document.querySelector('#p'));
CSS.highlights.set('search', new Highlight(range));
// CSS: ::highlight(search) { background: yellow; }
```

It is supported in Chromium 105+, Safari 17.2+ and Firefox 140+, and is the modern choice for search-result highlighting and collaborative cursors, since it never fights a framework's DOM.

### Saving and restoring a caret

Editors that re-render content lose the caret, because the text nodes the selection pointed at are replaced. The standard fix is to save the caret as a *character offset* from the start of the editable element and convert back after rendering:

```js title="caret.js"
function getCaretOffset(root) {
  const sel = window.getSelection();
  if (!sel.rangeCount) return 0;
  const range = sel.getRangeAt(0).cloneRange();
  range.selectNodeContents(root);
  range.setEnd(sel.focusNode, sel.focusOffset);
  return range.toString().length; // characters before the caret
}

function setCaretOffset(root, offset) {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  let node;
  while ((node = walker.nextNode())) {
    if (offset <= node.length) {
      window.getSelection().collapse(node, offset);
      return;
    }
    offset -= node.length;
  }
  window.getSelection().collapse(root, root.childNodes.length);
}
```

`getCaretOffset` builds a range from the root's start to the caret and counts its text. `setCaretOffset` walks text nodes, subtracting their lengths until it finds the node containing the offset. Line breaks from `<br>` or block elements are not text, so production editors count them explicitly — one reason they use a model, not the DOM, as their source of truth.

## How it works internally

Each document holds one selection object, associated with at most one range. The rendering engine tracks the selection's endpoints, repaints the highlighted area (using `::selection` styles), and draws the caret in editable content. The **anchor/focus** pair is stored in addition to the range, which is why the selection can remember direction while the range is always ordered. Every live range is registered with the document; DOM mutation algorithms (insert, remove, split text, normalise) contain explicit steps, defined in the DOM Standard, that adjust each live range's boundary points. Many live ranges therefore slow down mutations, which is why `StaticRange` and highlights exist.

## In real systems

Medium-style "highlight to share" buttons read `toString()` and position a toolbar from `getBoundingClientRect()`. Google Docs comments and Hypothesis annotations convert a range into a durable anchor — usually text quote plus surrounding context, or character offsets — because DOM nodes do not survive reloads. Code editors such as CodeMirror and ProseMirror map between the browser selection and their own document model on every `selectionchange`. Browsers' own "find in page" and text fragment links (`#:~:text=`) use the same range machinery.

## Trade-offs and alternatives

Wrapping selections in elements (`<mark>`) is simple and works everywhere but mutates the DOM and breaks easily with overlapping highlights. The Custom Highlight API paints without mutation but only styles a few properties (colours, text decoration) and requires recent browsers. Storing positions as nodes and offsets is precise but fragile across re-renders; storing them as text offsets is robust but must account for non-text content. Choose based on whether the highlight must persist, overlap or survive re-rendering.

## Common mistakes

> [!MISTAKE] Calling getRangeAt(0) with no selection
> `getRangeAt(0)` throws `IndexSizeError` when `rangeCount` is 0, which happens on page load and after clicks on non-text areas. Check `rangeCount` first.

- **Treating anchor as start.** For backward selections the anchor is after the focus. Use the range's `start*`/`end*` when order matters.
- **Using `window.getSelection()` for textarea text.** Use `selectionStart`/`selectionEnd`.
- **Storing a live range across re-renders.** Its nodes are gone; store text offsets.
- **`surroundContents` throwing.** The range partially selects an element; use `extractContents` plus `insertNode`, or a highlight.
- **Heavy work in `selectionchange`.** It fires constantly during drags; debounce.

## Interview perspective

Expect "What is the difference between `Selection` and `Range`?" — the selection is the user's single highlight with direction (anchor/focus), a range is any ordered span (start/end), and the selection holds a range. "How would you implement a highlight-to-tweet button?" tests `selectionchange` or `mouseup`, `toString()`, `getBoundingClientRect()` and scroll offsets. "How would you keep the cursor in place when re-rendering a contenteditable?" tests the save-as-offset idea. Strong candidates mention the Custom Highlight API and the textarea exception.

```quiz
Q: A user drags from the end of a sentence back to its start. What is true?
- [ ] `getRangeAt(0).startOffset` is greater than `endOffset`
- [x] `anchorNode`/`anchorOffset` point at the end of the sentence, but the range's start is still the sentence's beginning
- [ ] `isCollapsed` is true because the selection is backwards
- [ ] `rangeCount` is 2
> The selection remembers where dragging began (anchor) and where it ended (focus). Ranges are
> always ordered, so start comes first in the document regardless of direction. A non-empty
> selection is not collapsed, and direction does not create extra ranges.
```

```quiz
Q: Why does `range.surroundContents(mark)` throw for a selection from plain text into the middle of a `<b>` element?
- [ ] `<mark>` cannot contain text
- [ ] Ranges cannot span more than one text node
- [x] The range partially contains the `<b>` element, which would have to be split to wrap it
- [ ] The selection must be cleared first
> `surroundContents` refuses ranges that partially select a non-text node. `extractContents()`
> followed by `insertNode` splits the element correctly. Ranges spanning multiple text nodes
> are normal.
```

## Practice

1. Build a "copy quote with source" button that appears above selected text and copies the text plus the page URL.
2. Write a function that returns the number of words selected, ignoring selections inside textareas, and one that handles textareas with `selectionStart`/`selectionEnd`.
3. Highlight every occurrence of a search term using the Custom Highlight API, with a fallback that wraps matches in `<mark>`.
4. Make a contenteditable that uppercases its text on every input without losing the caret.

## Quick revision {#quick-revision}

- Boundary point = (container, offset): characters in text nodes, child indexes in elements.
- `window.getSelection()` returns the document's single live `Selection`.
- Selection: `anchor*` (start of drag), `focus*` (end), `isCollapsed`, `type`, `rangeCount`, `toString()`, `direction`.
- Change it with `removeAllRanges`, `addRange`, `collapse`, `selectAllChildren`, `setBaseAndExtent`, `extend`, `modify`.
- `selectionchange` fires on `document`, often; read the selection inside it.
- Inputs/textareas: `selectionStart`, `selectionEnd`, `setSelectionRange`, `setRangeText`.
- Range: ordered start/end; `setStart`, `setEnd`, `selectNode(Contents)`, `collapse`, `cloneRange`.
- Content: `cloneContents`, `extractContents`, `deleteContents`, `insertNode`, `surroundContents` (throws on partial elements).
- Measure with `getBoundingClientRect`/`getClientRects` (viewport coordinates).
- Ranges are live; `StaticRange` is a snapshot; `CSS.highlights` paints ranges without DOM changes.

## Key takeaways {#key-takeaways}

- Every position in these APIs is a container plus an offset, and the same spot can have several valid descriptions.
- A selection is the user's range plus direction; a range is any ordered span of the document.
- Always check `rangeCount` before `getRangeAt(0)`, and use form-field APIs for text inside inputs.
- Store positions as text offsets when the DOM will be re-rendered.
- Prefer the Custom Highlight API to DOM wrapping for highlights that must not disturb the page structure.
