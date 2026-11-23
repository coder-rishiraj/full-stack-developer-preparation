---
summary: The HTML Drag and Drop API lets users drag elements, text and files within a page, between pages and in from the desktop. You will learn the event sequence, why drops are refused unless you cancel `dragover`, and how the `dataTransfer` object carries data and controls the cursor.
difficulty: intermediate
minutes: 45
objectives:
  - Trace the order of drag events on the source and on drop targets
  - Explain why a drop target must call `preventDefault()` in `dragover`
  - Use `dataTransfer` to set, read and protect dragged data, including files
  - Implement a sortable list and a file drop zone with correct feedback
  - Compare native drag and drop with pointer-event libraries and choose between them
---

## Introduction

Dragging a file onto an upload box, reordering cards on a board, dragging a link from one tab into another — these are all the same browser feature: **HTML Drag and Drop** (often shortened to DnD). It is built into the browser and the operating system, which is why it can do things no JavaScript library can on its own: accept files dragged from the desktop, and move data between windows and even between applications.

It also has a reputation for being awkward. Out of the box, almost nothing is allowed to be dropped anywhere; the data you set is unreadable during most of the drag; and the browser draws its own drag image. These are not accidents. Each rule exists because a drag can carry data across security boundaries — from a banking tab into an attacker's tab, for instance. Once you know the rules, the API is small: one attribute, seven events and one data object.

## Before you start

- **DOM events, bubbling and `preventDefault()`** — drag events bubble and are cancelable; the whole API depends on cancelling the right one. See [[b3-dom-events]], [[b3-event-bubbling]] and [[b3-event-preventdefault]].
- **Mouse and pointer events** — drag events replace normal mouse events while a drag is in progress. See [[b3-mouse-events]].
- **File and Blob** — dropped files arrive as `File` objects. See [[b3-file-object]].
- An overview of the event names is in [[b3-drag-events]]; this lesson goes deeper.

## The intuition

Picture a drag as a parcel being carried across a building. The **source** packs the parcel at the start (`dragstart`), writing labels on it — "this is plain text", "this is a URL". As the parcel is carried over rooms, each room (**potential drop target**) is asked "will you accept this?" (`dragenter` and, repeatedly, `dragover`). A room that says nothing is assumed to refuse. Only rooms that explicitly say yes can receive it (`drop`). Finally the source is told how it went (`dragend`).

The labels are visible to every room, but the contents are sealed until the parcel is actually delivered. That is the security model: targets can decide based on *types* during the drag, and can only read the *data* on drop.

## Making something draggable

Some things are draggable by default: selected text, images, and links. Any other element becomes draggable with the `draggable` attribute:

```html title="card.html"
<li draggable="true" data-id="42">Review PR</li>
```

The value must be the string `"true"`; writing only `draggable` with no value does not enable it, because it is an enumerated attribute, not a boolean one. Setting `draggable="false"` on an image or link stops the browser's default dragging, which is useful for images inside a custom slider.

## dragstart / dragover / drop {#b3-drag-events-detail}

Drag events are the DOM events the browser fires during a drag operation. Some fire on the **source** element being dragged; others fire on whichever element is under the pointer, the **target**. All of them are `DragEvent` objects, which extend `MouseEvent` with a `dataTransfer` property, and all of them bubble, so you can handle them with event delegation.

| Event | Fires on | When | Cancelable | Cancelling means |
|---|---|---|---|---|
| `dragstart` | source | user starts dragging | yes | abort the drag |
| `drag` | source | repeatedly during the drag | yes | (rarely used) |
| `dragenter` | target | pointer enters an element | yes | this element is a valid drop target |
| `dragover` | target | repeatedly while over an element | yes | allow a drop here |
| `dragleave` | target | pointer leaves an element | no | — |
| `drop` | target | user releases over an element that allowed it | yes | "I handled this", stops browser default |
| `dragend` | source | drag finishes, dropped or cancelled | no | — |

### The sequence

```mermaid title="Event order for a successful drop"
sequenceDiagram
    participant S as Source
    participant T as Target
    S->>S: dragstart (set data)
    S->>S: drag (repeats)
    T->>T: dragenter
    T->>T: dragover (repeats, must preventDefault)
    T->>T: drop (read data)
    S->>S: dragend (check dropEffect)
```

If the user moves over several elements, each one gets `dragenter` when entered and `dragleave` when left. If the user presses Escape or releases over an element that did not allow dropping, there is no `drop`; the source still gets `dragend`, with `dataTransfer.dropEffect` equal to `"none"`. Drags that start outside the page (a file from the desktop) have no source in the document, so you only see the target events.

### Why dragover must be cancelled

The browser's default answer to "can I drop here?" is **no** for almost every element. The way a target says yes is to cancel `dragover` (and, for older browser compatibility, `dragenter`):

```js title="drop-zone.js"
const zone = document.querySelector('#zone');

zone.addEventListener('dragover', (event) => {
  event.preventDefault(); // "a drop is allowed here"
});

zone.addEventListener('drop', (event) => {
  event.preventDefault(); // stop the browser opening the data as a page
  console.log(event.dataTransfer.getData('text/plain'));
});
```

Forget the `dragover` line and the `drop` handler never runs: the cursor shows a "not allowed" sign and the drop is refused. This is the single most common drag-and-drop bug. The design is deliberate — an opt-in default means a page that does nothing special cannot accidentally receive dropped data.

The `preventDefault()` in `drop` matters for a different reason. If a file or link is dropped on a page that does not cancel `drop`, the browser performs its default action: it navigates to the link or opens the file, replacing your app. File drop zones usually also cancel `dragover` and `drop` on `window` so a slightly missed drop does not navigate away.

### dragenter, dragleave and flicker

Highlighting a drop zone looks easy — add a class in `dragenter`, remove it in `dragleave` — but `dragleave` also fires when the pointer moves from the zone onto one of its *own children*, because the pointer has left the zone's box for the child's. The highlight flickers off while the pointer is still visually inside.

Two fixes are common. One counts enters and leaves:

```js title="highlight.js"
let depth = 0;
zone.addEventListener('dragenter', () => {
  depth += 1;
  zone.classList.add('over');
});
zone.addEventListener('dragleave', () => {
  depth -= 1;
  if (depth === 0) zone.classList.remove('over');
});
zone.addEventListener('drop', () => {
  depth = 0;
  zone.classList.remove('over');
});
```

The other checks `event.relatedTarget` in `dragleave` and ignores the event if the pointer moved to a descendant (`zone.contains(event.relatedTarget)`). A third, CSS-only option sets `pointer-events: none` on the zone's children while a drag is active, so only the zone itself receives events.

### dragend on the source

`dragend` fires on the source after the drop handler (or after cancellation). It is where the source cleans up — removes a "dragging" class, restores opacity — and where it learns the outcome through `dataTransfer.dropEffect`: `"move"` means the target accepted a move, so the source might delete its copy; `"none"` means the drop failed or was cancelled.

### Throttling

`drag` and `dragover` fire repeatedly, even when the pointer does not move: the specification asks for roughly every 350 ms, and browsers fire more often as the pointer moves (exact rates vary by browser). Keep their handlers cheap: no layout reads that force reflow on every call, no network requests. Compute positions once in `dragenter` when you can.

## dataTransfer Object {#b3-data-transfer}

The `dataTransfer` property of every drag event is a `DataTransfer` object: the parcel in the intuition above. It holds the dragged data as a list of entries, each identified by a format string (usually a MIME type), plus any files, and two properties that control which operation the drop performs. The same `DataTransfer` type is used by the `paste` event's `clipboardData`.

### Setting and reading data

The source sets data in `dragstart`:

```js title="source.js"
card.addEventListener('dragstart', (event) => {
  const dt = event.dataTransfer;
  dt.setData('text/plain', card.textContent);              // for other apps and text fields
  dt.setData('application/x-task-id', card.dataset.id);   // for our own board
  dt.effectAllowed = 'move';
});
```

Setting several formats is good practice. Dropping the card into a text editor uses `text/plain`; dropping it on another column of your own board uses the custom type, which carries the identifier you really need. `text/uri-list` is the standard format for links (one URL per line). Format names are case-insensitive and are converted to lowercase.

The target reads data with `getData(format)`, which returns the string or `''` if that format is absent. `dt.types` lists the formats present, and a drag carrying files includes `"Files"` in `types`.

### Protected mode: why getData returns '' during dragover

The HTML specification gives the drag data store three modes:

| Mode | When | What you can do |
|---|---|---|
| read/write | during `dragstart` | `setData`, `clearData`, read everything |
| read-only | during `drop` | `getData`, read files |
| protected | every other drag event | read `types` only; `getData` returns `''`, files list is empty |

So in `dragover` you cannot inspect the content, only its types. This prevents a page from snooping on data the user is merely dragging *across* it — a password selected in one window dragged over a malicious page on its way somewhere else. Write your accept/reject logic in terms of `types`:

```js title="accept-only-tasks.js"
column.addEventListener('dragover', (event) => {
  if (event.dataTransfer.types.includes('application/x-task-id')) {
    event.preventDefault();
    event.dataTransfer.dropEffect = 'move';
  }
});
```

### effectAllowed and dropEffect

These two properties decide which cursor is shown and what the operation means. The source sets **`effectAllowed`** in `dragstart` to the operations it permits: `none`, `copy`, `move`, `link`, `copyMove`, `copyLink`, `linkMove`, `all` (the default is `uninitialized`, which behaves like `all`). The target sets **`dropEffect`** in `dragenter`/`dragover` to the one operation it wants: `copy`, `move`, `link` or `none`.

The browser combines them. If the target asks for an effect the source did not allow, the drop is refused. The user can also influence it: holding a modifier key (Ctrl/Option for copy on most systems) changes the initial `dropEffect`. After the drop, the source reads `dropEffect` in `dragend` to learn what happened. Note that these properties do not move anything themselves; your code performs the move or copy.

### Files

Files dragged in from the operating system appear in `dataTransfer.files`, a `FileList`, during `drop`:

```js title="file-drop.js"
zone.addEventListener('drop', async (event) => {
  event.preventDefault();
  for (const file of event.dataTransfer.files) {
    console.log(file.name, file.type, file.size);
    // e.g. upload with fetch and FormData, or preview with URL.createObjectURL(file)
  }
});
```

`dataTransfer.items` is a richer view: a `DataTransferItemList` whose entries have `kind` (`"string"` or `"file"`) and `type`, with `getAsFile()` for files. In Chromium-based browsers and Firefox, `item.webkitGetAsEntry()` also exposes dropped *folders*, which lets an uploader walk a directory tree. That method is non-standard despite wide support, so feature-detect it.

Two cautions. The `DataTransfer` is only usable during the event: if you `await` something in the `drop` handler and then touch `event.dataTransfer`, its data is gone. Copy what you need (files into an array, strings into variables) before the first `await`. And `file.type` comes from the file name's extension, not its contents, so validate uploads on the server.

### Custom drag images

By default the browser draws a translucent snapshot of the source element. `setDragImage(element, x, y)`, called in `dragstart`, replaces it with an image or an element (which must be in the document when the snapshot is taken), with `x` and `y` as the pointer's offset inside it. Multi-select interfaces use this to show "3 items" while dragging.

## Worked example: a sortable list

The pieces combine into a short reorderable list. The data logic is separate from the DOM so it can be tested alone:

```js title="move-item.js"
function moveItem(list, from, to) {
  const copy = [...list];
  const [item] = copy.splice(from, 1);
  copy.splice(to, 0, item);
  return copy;
}

const tasks = ['Write spec', 'Review PR', 'Deploy', 'Retro'];
console.log(moveItem(tasks, 0, 2));
console.log(moveItem(tasks, 3, 0));
console.log(tasks);
```

```output
[ 'Review PR', 'Deploy', 'Write spec', 'Retro' ]
[ 'Retro', 'Write spec', 'Review PR', 'Deploy' ]
[ 'Write spec', 'Review PR', 'Deploy', 'Retro' ]
```

`moveItem` removes the item first, then inserts it at the target index of the shortened array, and never mutates its input — the third line shows the original is untouched. The page code wires drag events to it (this part needs a real browser and was not run here):

```js title="sortable.js"
// Assumes <ul id="list"></ul> exists on the page.
let tasks = ['Write spec', 'Review PR', 'Deploy', 'Retro'];
const list = document.querySelector('#list');

function render() {
  list.replaceChildren(...tasks.map((text, i) => {
    const li = document.createElement('li');
    li.textContent = text;
    li.draggable = true;
    li.dataset.index = String(i);
    return li;
  }));
}

list.addEventListener('dragstart', (e) => {
  e.dataTransfer.setData('application/x-index', e.target.dataset.index);
  e.dataTransfer.effectAllowed = 'move';
});

list.addEventListener('dragover', (e) => {
  if (e.dataTransfer.types.includes('application/x-index')) {
    e.preventDefault();
    e.dataTransfer.dropEffect = 'move';
  }
});

list.addEventListener('drop', (e) => {
  e.preventDefault();
  const from = Number(e.dataTransfer.getData('application/x-index'));
  const li = e.target.closest('li');
  const to = li ? Number(li.dataset.index) : tasks.length - 1;
  tasks = moveItem(tasks, from, to);
  render();
});

render();
```

Every handler sits on the `<ul>` and relies on bubbling, so re-rendering the items needs no re-binding. `dragover` checks only `types`, because the index is unreadable until `drop`. The drop reads the source index, finds the target item with `closest('li')` (the event target may be a text node's parent or the list itself), and re-renders from data.

## How it works internally

A native drag is owned by the operating system, not by the page. When `dragstart` is not cancelled, the browser takes a snapshot for the drag image, copies the data store into the system's drag session and enters a modal drag loop. During that loop the page receives no `mousemove` or `pointermove` events; only drag events. For each pointer position the browser hit-tests the element below, fires `dragenter`/`dragleave` on changes, fires `dragover` on a timer, and uses the result (cancelled or not, plus `dropEffect`) to tell the OS which cursor to show. On release the OS reports which window was under the pointer; if it is your page and the last `dragover` was cancelled, the browser switches the store to read-only mode and fires `drop`.

This is why native DnD works between browser windows and applications, and also why it cannot be fully customised: the drag image and cursor are drawn by the OS.

## In real systems

File uploaders (Gmail attachments, Google Drive, GitHub issue comments) use native DnD because it is the only way to receive files from the desktop. Kanban boards and sortable lists usually do *not*, and instead use libraries such as dnd-kit or SortableJS in pointer-event mode. The reasons are mobile support (native DnD on touch screens arrived late and is inconsistent: iOS Safari supports it from version 15, older Android browsers poorly), control over animation, and keyboard accessibility. Native DnD gives no keyboard interaction at all, so accessible sortable lists provide an alternative: move up/down buttons, or a keyboard mode where Space picks up an item and arrow keys move it, announced through a live region.

## Trade-offs and alternatives

| | Native HTML DnD | Pointer-event library |
|---|---|---|
| Files from desktop | Yes | No (needs native DnD for that part) |
| Between windows/apps | Yes | No |
| Touch devices | Inconsistent | Consistent |
| Custom visuals and animation | Limited (OS drag image) | Full control |
| Keyboard access | None built-in | Often included |

Choose native DnD for files and cross-window data; choose pointer events for in-page rearranging where you want polish and touch support.

## Common mistakes

> [!MISTAKE] Not cancelling dragover
> Without `event.preventDefault()` in `dragover`, `drop` never fires. If your drop handler seems dead, check this first.

- **Reading data in `dragover`.** `getData` returns `''` in protected mode. Decide using `dataTransfer.types`.
- **Forgetting `preventDefault()` in `drop`.** A dropped file or link navigates the page away.
- **Using `dataTransfer` after an `await`.** The store is cleared when the event ends; copy files first.
- **Flickering highlight.** `dragleave` fires when moving onto children; use a counter or `relatedTarget`.
- **Writing `<div draggable>`.** The attribute needs the value `"true"`.
- **Trusting `file.type`.** It reflects the extension; validate on the server.

## Interview perspective

Interviewers often ask "Why doesn't my drop handler fire?" (no `preventDefault` in `dragover`) and "Why is `getData` empty in `dragover`?" (protected mode, to stop pages reading data dragged across them). A good design answer to "Build a Trello-like board" mentions that native DnD lacks touch and keyboard support, and proposes either a pointer-event library or native DnD plus keyboard controls and an ARIA live region. For file uploads, mention guarding `window` against accidental navigation, reading files before awaiting, and server-side validation.

```quiz
Q: A drop zone handles `drop` but not `dragover`. What does the user see when dropping a file on it?
- [ ] The file is dropped and the handler runs normally
- [x] The drop is refused, and the browser may open the file instead of running the handler
- [ ] The `drop` handler runs, but `files` is empty
- [ ] A permission prompt for file access
> Elements refuse drops unless `dragover` is cancelled, so `drop` never fires on the zone. With
> nothing cancelling the default, the browser can navigate to the dropped file. No permission
> prompt exists for drag and drop.
```

```quiz
Q: Why does `event.dataTransfer.getData('text/plain')` return an empty string inside `dragover`?
- [ ] `setData` was asynchronous and has not finished
- [ ] `text/plain` is not a valid format
- [x] The data store is in protected mode during `dragover`; only `types` are readable until `drop`
- [ ] Data is only available on the source element
> The specification protects dragged data from pages it merely passes over. Targets decide
> using `types` and read the content in `drop`, when the store becomes read-only. `setData` is
> synchronous.
```

## Practice

1. Build a file drop zone that lists dropped file names and sizes, highlights without flicker, and does not navigate when a file is dropped beside it.
2. Extend the sortable list to move items between two lists using a custom type, and make each list accept only its own items plus one shared type.
3. Add keyboard reordering (Alt+ArrowUp/ArrowDown) with an `aria-live` announcement.
4. Log every drag event with timestamps while dragging slowly across nested elements, and explain each `dragleave`.

## Quick revision {#quick-revision}

- Make elements draggable with `draggable="true"`; text, images and links drag by default.
- Source events: `dragstart`, `drag`, `dragend`. Target events: `dragenter`, `dragover`, `dragleave`, `drop`.
- Cancel `dragover` (and `dragenter`) to allow a drop; cancel `drop` to prevent navigation.
- `drag` and `dragover` repeat on a timer and on movement; keep them cheap.
- `dataTransfer`: `setData`/`getData` by format, `types`, `files`, `items`, `setDragImage`.
- Store modes: read/write in `dragstart`, read-only in `drop`, protected (types only) elsewhere.
- `effectAllowed` (source) and `dropEffect` (target) choose copy/move/link; `dragend` reads the outcome.
- `dataTransfer` is cleared after the event; copy data before `await`.
- Native DnD: files and cross-window; no keyboard support; weaker on touch.

## Key takeaways {#key-takeaways}

- Drag and drop is opt-in for targets: nothing is accepted until `dragover` is cancelled.
- Dragged data is sealed until `drop`, so decide using `types` and read the content in `drop`.
- `effectAllowed` and `dropEffect` negotiate the operation, but your code performs it.
- Use native DnD for files and cross-application drags; use pointer-event libraries for polished in-page sorting.
- Always provide a keyboard alternative, because native drag and drop has none.
