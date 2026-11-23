---
summary: Before a script can change an element it has to find it. You will learn the DOM's selection methods, from querySelector and getElementById to the older getElementsBy* family and the matches/closest pair, and how to choose between them based on what they return, whether the result stays live, and how they fail.
difficulty: beginner
minutes: 45
objectives:
  - Select elements with querySelector and querySelectorAll using any CSS selector
  - Explain the difference between a static NodeList and a live HTMLCollection and predict the bugs each can cause
  - Choose between getElementById, querySelector and the getElementsBy* methods for a given task
  - Use matches and closest to test elements and climb to ancestors, especially in event delegation
  - Handle missing elements and invalid selectors safely
---

## Introduction

Almost every piece of DOM code starts the same way: get a reference to an element. "Disable *the submit button*." "Highlight *every row whose status is overdue*." "When something inside *a card* is clicked, find *that card*." The DOM provides several methods for this, built at different times in the web's history, and they differ in ways that matter: what selector syntax they accept, whether they return one element or many, whether a returned list updates itself when the page changes, and what happens when nothing matches.

This lesson teaches all of them. The modern default is the pair `querySelector` and `querySelectorAll`, which take any CSS selector. `getElementById` remains the fastest and clearest way to fetch one element by id. The `getElementsByClassName` and `getElementsByTagName` methods return **live** collections, a property you must understand both to use them and to avoid their traps. Finally, `matches` and `closest` work in the opposite direction: instead of searching for elements, they test an element you already have.

## Before you start

- [[b3-dom]] and [[b3-dom-tree-model]] — elements, the tree, document order.
- **CSS selectors** — type (`li`), class (`.done`), id (`#cart`), attribute (`[data-id="3"]`), descendant (`ul li`), child (`ul > li`) and pseudo-classes such as `:checked`. Specificity ([[b5-specificity]]) does not matter for selection, only whether an element matches.
- **Iterables and arrays** — `for...of`, spread and `Array.from` ([[b1-array-from-isarray]]).

## The intuition

Think of the document as a library. `getElementById` is the catalogue lookup by unique call number: one answer, instantly. `querySelectorAll` is a librarian who walks the shelves with a written description ("red books on the third floor published after 2000") and hands you a printed list of what matched at that moment; if books move later, your printed list does not change. `getElementsByClassName` is more like a live screen on the wall listing every red book; it stays up to date as books arrive and leave, which is convenient until you remove books while reading down the screen and the entries shift under your finger.

`closest` is different again: you are holding one book and ask "which shelf, which room, which floor am I in?", walking upwards until something matches.

## Selection methods at a glance

| Method | Called on | Accepts | Returns | Live? | No match |
|---|---|---|---|---|---|
| `getElementById(id)` | `document` (and fragments) | An id string | `Element` | n/a | `null` |
| `querySelector(sel)` | Document, element, fragment | Any CSS selector | First `Element` | n/a | `null` |
| `querySelectorAll(sel)` | Document, element, fragment | Any CSS selector | `NodeList` | Static | Empty list |
| `getElementsByClassName(names)` | Document, element | Space-separated classes | `HTMLCollection` | Live | Empty collection |
| `getElementsByTagName(name)` | Document, element | Tag name or `*` | `HTMLCollection` | Live | Empty collection |
| `el.matches(sel)` | Element | Any CSS selector | `boolean` | n/a | `false` |
| `el.closest(sel)` | Element | Any CSS selector | Ancestor-or-self `Element` | n/a | `null` |

All results are in **document order**, regardless of the order of parts in a selector list.

## querySelector / querySelectorAll {#b3-queryselector}

`querySelector(selector)` returns the **first** element, in document order, that matches a CSS selector, or `null` if none does. `querySelectorAll(selector)` returns **all** matching elements as a `NodeList`. Because they accept the full CSS selector language, they can express almost any "find" you need in one line, and they are the default choice in modern code.

### Basic use

```js title="query-basics.js"
document.body.innerHTML = `
  <ul id="tasks">
    <li class="task" data-status="open">Write tests</li>
    <li class="task done" data-status="closed">Fix login</li>
    <li class="task" data-status="open">Update docs</li>
  </ul>
  <input type="checkbox" checked>`;

console.log(document.querySelector('.task').textContent);
console.log(document.querySelector('.task.done').textContent);
console.log(document.querySelectorAll('[data-status="open"]').length);
console.log(document.querySelector('#tasks > li:last-child').textContent);
console.log(document.querySelector('input:checked') !== null);
console.log(document.querySelector('.missing'));
```

```output
Write tests
Fix login
2
Update docs
true
null
```

Each call shows a different selector feature: a class, two classes on the same element (no space), an attribute value, a child combinator with a structural pseudo-class, and a state pseudo-class. A selector that matches nothing is not an error; `querySelector` returns `null`, so code that immediately does `.textContent` on the result throws a `TypeError`. Guard it, or use optional chaining when the element is genuinely optional.

### Scoping to an element

Called on an element, the methods search only that element's **descendants**. That is how components avoid accidentally grabbing a matching element elsewhere on the page:

```js title="scoped-query.js"
document.body.innerHTML = `
  <section id="a"><p class="msg">A</p></section>
  <section id="b"><p class="msg">B</p></section>`;
const b = document.getElementById('b');
console.log(b.querySelector('.msg').textContent);
console.log(b.querySelector('section .msg').textContent);
console.log(b.querySelector(':scope > .msg').textContent);
```

```output
B
B
B
```

The second line hides a classic surprise. The selector `section .msg` is matched against the **whole document**, and only then are results limited to descendants of `b`. The `section` part can therefore match `b` itself, or even an ancestor of `b`. Here it matches `b`, so the result looks fine, but `b.querySelector('body p')` would also succeed even though `body` is outside `b`. When you mean "relative to this element", start the selector with `:scope`, which refers to the element the method was called on: `:scope > .msg` means "a `.msg` that is a direct child of `b`".

### The static NodeList

`querySelectorAll` returns a **static** `NodeList`: a snapshot taken when the call ran. Elements added or removed later are not reflected in it. This makes it safe to loop over while changing the page:

```js title="static-nodelist.js"
document.body.innerHTML = '<ul><li>a</li><li>b</li><li>c</li></ul>';
const items = document.querySelectorAll('li');

for (const li of items) li.remove();          // safe: the list does not shrink
console.log(items.length, document.querySelectorAll('li').length);
console.log(items[0].textContent, items[0].isConnected);
```

```output
3 0
a false
```

The snapshot still holds three references, now to detached elements (`isConnected` is `false`). A `NodeList` is not an `Array`: it has `length`, index access, `forEach`, `entries`, `keys`, `values` and is iterable, but has no `map`, `filter` or `reduce`. Convert with `[...list]` or `Array.from(list)` when you need them. Note that the `NodeList` from `childNodes` *is* live; static-ness belongs to `querySelectorAll`, not to the `NodeList` type.

### Invalid selectors throw

A syntactically invalid selector throws a `SyntaxError` (a `DOMException`), rather than returning `null`. This matters when a selector contains user input or an id that is not a valid CSS identifier, such as an id starting with a digit:

```js title="escape-selector.js"
document.body.innerHTML = '<div id="1st">first</div>';
try {
  document.querySelector('#1st');
} catch (e) {
  console.log(e.name);
}
console.log(document.querySelector('#' + CSS.escape('1st')).textContent);
console.log(document.getElementById('1st').textContent);
```

```output
SyntaxError
first
first
```

`CSS.escape` turns any string into a valid CSS identifier. Or, for ids, use `getElementById`, which takes the raw id and never parses a selector. (`CSS.escape` is a browser API; it is not available in plain Node.)

### Performance

`querySelector` stops at the first match; `querySelectorAll` must walk the whole subtree. Browsers match selectors **right to left**: for `.sidebar a`, they find candidate `a` elements and then check whether some ancestor has class `sidebar`. Engines also have fast paths for simple selectors such as a lone `#id` or `.class`. In practice, selection is rarely a bottleneck; repeatedly querying inside a tight loop or a scroll handler is the pattern to avoid. Query once, keep the reference.

## getElementById {#b3-getelementbyid}

`document.getElementById(id)` returns the element whose `id` attribute equals the given string, or `null`. It is the oldest and most direct lookup: no selector parsing, an exact case-sensitive string match, and in all major engines an internal map from id to element, so it is effectively constant-time however large the page is.

```js title="get-by-id.js"
document.body.innerHTML = `
  <form id="signup"><input id="email"></form>
  <p id="Email">Note the capital E</p>`;

const email = document.getElementById('email');
console.log(email.tagName, email.id);
console.log(document.getElementById('Email').tagName);
console.log(document.getElementById('#email'));
```

```output
INPUT email
P
null
```

Two points show up here. Ids are **case-sensitive**: `email` and `Email` are different. And the argument is an id, not a selector, so passing `'#email'` looks for an element whose id literally is `#email` and finds none. That is the most common beginner bug with this method.

### Where it is available

`getElementById` exists on `Document`, `DocumentFragment` and `ShadowRoot`, but **not on elements**: `form.getElementById('email')` is a `TypeError`. That is a deliberate design choice, since ids are meant to be unique in a document, scoping a lookup to an element adds nothing. To look up within an element, use `el.querySelector('#email')`.

### Duplicate ids

HTML requires ids to be unique, but the browser does not enforce it. If two elements share an id, `getElementById` returns the **first in document order**, and other code (labels with `for`, `aria-labelledby`, fragment links like `#section`) may behave unpredictably. Duplicate ids often appear when a component that hard-codes an id is rendered twice. Frameworks provide generated ids for this reason (React 18's `useId`).

### Named access on window

For historical reasons, browsers also expose elements with an id as properties of `window`: an element with `id="cart"` is reachable as the global `cart`. Do not rely on this. It is shadowed by any real global variable of the same name, it silently changes meaning when markup changes, and linters and TypeScript do not know about it.

### TypeScript and the return type

`getElementById` is typed as returning `HTMLElement | null`, because the type system cannot know which tag has that id. If you need an input's `value`, narrow it with an `instanceof` check rather than a blind cast, which also catches the case where someone changed the markup:

```ts title="typed-lookup.ts"
function getInput(id: string): HTMLInputElement {
  const el = document.getElementById(id);
  if (!(el instanceof HTMLInputElement)) {
    throw new Error(`#${id} is missing or not an <input>`);
  }
  return el;   // narrowed: .value is available and correctly typed
}
```

This fragment needs a page with an `<input id="...">` to call it on. Failing loudly at the lookup is far easier to debug than a later `undefined` from reading `.value` on a `div`.

## getElementsByClassName {#b3-getelementsbyclassname}

`getElementsByClassName(names)` returns every element in the subtree that has **all** of the given classes, as a **live `HTMLCollection`**. It predates `querySelectorAll` and is still common in older code. The argument is a space-separated list of class names, not a selector: `'card active'` means elements with both `card` and `active`, in any order and with any other classes.

```js title="by-class-name.js"
document.body.innerHTML = `
  <div class="card active">A</div>
  <div class="card">B</div>
  <div class="active card featured">C</div>`;

const both = document.getElementsByClassName('card active');
console.log(both.length, [...both].map(el => el.textContent).join(','));
console.log(document.getElementsByClassName('.card').length);   // not a selector
```

```output
2 A,C
0
```

### Live means it updates itself

A **live collection** re-evaluates its contents whenever you access it after the DOM changed. That is useful when you keep a collection around and want it to stay current, and dangerous when your own loop changes which elements match:

```js title="live-class-trap.js"
document.body.innerHTML =
  '<p class="new">1</p><p class="new">2</p><p class="new">3</p><p class="new">4</p>';
const fresh = document.getElementsByClassName('new');

for (let i = 0; i < fresh.length; i++) {
  fresh[i].classList.remove('new');   // the element leaves the collection
}
console.log(fresh.length, [...fresh].map(p => p.textContent).join(','));
```

```output
2 2,4
```

When item 1 loses its class, it disappears from the collection, item 2 slides into index 0, and the loop's `i` moves on to index 1, which is now item 3. Half the elements are skipped. Three fixes work: copy first (`for (const el of [...fresh])`), loop backwards, or `while (fresh.length) fresh[0].classList.remove('new')`. Using `querySelectorAll('.new')` avoids the issue entirely, because its result is static.

`HTMLCollection` is also more limited than `NodeList`: it is iterable and has `length`, `item()` and `namedItem()`, but no `forEach`. Spread it into an array for anything more.

### When it is still the right tool

The live behaviour has a real use: a collection you create once and read many times always reflects the current page, with no re-query. Engines cache live collections and update them cheaply, so `getElementsByClassName` can be faster than repeated `querySelectorAll` calls on a hot path. In most application code, the clarity of `querySelectorAll` wins.

## getElementsByTagName {#b3-getelementsbytagname}

`getElementsByTagName(name)` returns a live `HTMLCollection` of all descendant elements with the given tag name. For HTML elements in an HTML document the match is case-insensitive (`'DIV'` and `'div'` both work). The special value `'*'` returns every element in the subtree.

```js title="by-tag-name.js"
document.body.innerHTML = `
  <table><tr><td>1</td><td>2</td></tr></table>
  <p>Hello</p>`;

console.log(document.getElementsByTagName('td').length);
console.log(document.getElementsByTagName('TBODY').length);   // inserted by the parser
console.log(document.body.getElementsByTagName('*').length);

const ps = document.getElementsByTagName('p');
document.body.append(document.createElement('p'));
console.log(ps.length);                                       // live: now 2
```

```output
2
1
6
2
```

The `tbody` count is a reminder that the DOM is the parsed tree: the source had no `<tbody>`, but the HTML parser inserted one. The `'*'` count includes `table`, `tbody`, `tr`, two `td`s and `p`. The final line shows liveness: the collection `ps` was created before the new paragraph existed, and still counts it.

### Typical uses

Older code uses it to process all elements of a type: every `img` for lazy loading, every `a` to rewrite links, every `script`. `document.getElementsByTagName('script')` in a classic (non-module) script is a known trick to find the currently running script as the last item, though `document.currentScript` is the modern way. For namespaced XML or SVG elements, `getElementsByTagNameNS(namespace, localName)` matches by namespace.

Compared with `querySelectorAll('td')`, the result is live rather than static, `HTMLCollection` instead of `NodeList`, and the call can be cheaper because it involves no selector parsing and the engine can cache the collection. As with class lookups, prefer `querySelectorAll` unless you specifically want a live view.

## matches / closest {#b3-matches-closest}

`element.matches(selector)` answers a yes-or-no question: does *this* element match this CSS selector? `element.closest(selector)` walks **up** from the element itself through its ancestors and returns the first one that matches, or `null`. Selection methods start from a container and search down; these two start from an element you already have, which is exactly the situation inside an event handler.

```js title="matches-closest.js"
document.body.innerHTML = `
  <article class="card" data-id="42">
    <h2>Title</h2>
    <button class="like"><span class="icon">*</span> Like</button>
  </article>`;
const icon = document.querySelector('.icon');

console.log(icon.matches('span.icon'), icon.matches('.like'));
console.log(icon.closest('.like').tagName);
console.log(icon.closest('.card').dataset.id);
console.log(icon.closest('span') === icon);     // checks itself first
console.log(icon.closest('form'));
```

```output
true false
BUTTON
42
true
null
```

`closest` includes the starting element in its search, which is why `icon.closest('span')` is the icon itself. When nothing up to the root matches, it returns `null`. Both methods throw `SyntaxError` on invalid selectors, like `querySelector`.

### The event delegation pattern

The main reason these exist is **event delegation** ([[b3-event-delegation]]): put one listener on a container instead of one on every child, then work out which child the event came from. `event.target` is the innermost element clicked, which might be an icon or a text-wrapping `span` deep inside the button you care about. `closest` climbs from that target to the meaningful element:

```js title="delegation.js"
document.body.innerHTML = `
  <ul id="list">
    <li data-id="1"><button class="delete"><span>x</span></button> Milk</li>
    <li data-id="2"><button class="delete"><span>x</span></button> Eggs</li>
  </ul>`;
const list = document.getElementById('list');

list.addEventListener('click', (event) => {
  const button = event.target.closest('button.delete');
  if (!button || !list.contains(button)) return;   // click was elsewhere
  const item = button.closest('li');
  console.log('delete', item.dataset.id);
  item.remove();
});

list.querySelector('[data-id="2"] span').click();  // simulate a click on the icon
console.log(list.children.length);
```

```output
delete 2
1
```

The click lands on the `span`, bubbles to the `ul`, and the handler climbs from the `span` to its `button.delete`. The `list.contains(button)` check guards against a matching ancestor *outside* the list, which `closest` could otherwise find if the list itself were inside a larger element with the same class. New items added later need no new listeners, which is the point of the pattern.

`matches` is the lighter tool for filtering when you already have the element of interest, for example `if (event.target.matches('input[type="checkbox"]'))`. It also supports pseudo-classes for state, such as `el.matches(':hover')` or `el.matches(':focus-visible')`. Before standardisation, some browsers shipped it as `webkitMatchesSelector` or `msMatchesSelector`; every current browser supports the standard names.

## How it works internally

Engines parse each selector string into an internal structure and cache it, so repeated calls with the same string skip parsing. Matching runs right to left: the rightmost compound selector (the **key selector**) filters candidate elements, and only those are checked against the ancestors or siblings the combinators require. `getElementById` reads an id-to-element map that the engine maintains as ids are added and removed; when ids are duplicated it falls back to finding the first in tree order.

Live collections are implemented as objects that remember their root and filter, plus a cache of results that the engine invalidates when the subtree changes. Reading `length` or an index after a mutation re-runs the filter lazily. That is why they are cheap to keep and why they always reflect the current tree.

## In real systems

Most code standardises on `querySelector`/`querySelectorAll` plus `closest` for delegation, and uses `getElementById` for the handful of unique landmarks such as an app root (`createRoot(document.getElementById('root'))` in React). Teams commonly select by `data-*` attributes reserved for scripts and tests (`[data-testid="checkout"]`) so that renaming a styling class cannot break behaviour. Testing Library encourages querying by accessible role and label instead, which mirrors how users find things and catches accessibility regressions; under the hood, it still walks the DOM with these primitives.

## Trade-offs and alternatives

`querySelectorAll` offers the most expressive selectors and a predictable static snapshot, at the cost of a fresh search on each call. The `getElementsBy*` methods are narrower and live, which is efficient for repeated reads and error-prone during mutation. `getElementById` is the fastest and least flexible. `matches` and `closest` are not alternatives to these; they complement them for upward and in-place checks. For subtrees you created yourself, keeping references from `createElement` avoids querying at all.

## Common mistakes

**Passing a selector to `getElementById`** (`'#id'`) or to `getElementsByClassName` (`'.class'`). These take plain names.

**Not handling `null`.** Wrong selectors and scripts that run before parsing both give `null`.

**Mutating while looping a live collection.** Copy it to an array first or use `querySelectorAll`.

**Calling array methods on a `NodeList` or `HTMLCollection`.** Use `Array.from` or spread.

**Forgetting `:scope` in scoped queries.** `el.querySelector('div p')` can match through ancestors of `el`.

**Unescaped ids in selectors.** Use `CSS.escape` or `getElementById`.

## Interview perspective

Expect "What is the difference between `querySelectorAll` and `getElementsByClassName`?" The answer interviewers look for is static `NodeList` versus live `HTMLCollection`, with a concrete bug that liveness causes, and that `querySelectorAll` takes full selectors. "Why is `getElementById` fast?" is answered by the id map. A frequent practical task is "implement event delegation", where `closest` and a containment check are the strong signals. Follow-ups include how selector matching works right to left, why `closest` may return the element itself, and how you would find the currently running script.

## Practice

1. Select every `li` that is not `.done` and has a `data-priority` of `high`, with one selector.
2. Rewrite the live-collection loop above three different correct ways.
3. Implement a minimal `closest` using `parentElement` and `matches`, and compare its results with the built-in.

```quiz
Q: `const els = document.getElementsByClassName('item');` then a loop removes the `item` class from `els[i]` for `i` from 0 upwards. What happens?
- [ ] Every element loses the class
- [x] Roughly every other element is skipped, because the live collection shrinks as the loop runs
- [ ] It throws, because the collection cannot change during iteration
- [ ] Nothing changes until the loop ends
> `HTMLCollection` from `getElementsByClassName` is live: an element leaves it as soon as it stops matching, shifting later items down while `i` advances. A static list from `querySelectorAll` would visit every element.
```

```quiz
Q: In a click handler on a list, the user clicks an icon `<span>` inside `<button class="delete">`. Which expression reliably gets the button?
- [ ] `event.target`
- [ ] `event.target.matches('.delete')`
- [x] `event.target.closest('.delete')`
- [ ] `document.querySelector('.delete')`
> `event.target` is the `span`, not the button. `matches` only returns a boolean about the span itself. `document.querySelector` returns the first delete button on the page, not the clicked one. `closest` climbs from the span and returns the nearest ancestor-or-self matching `.delete`.
```

## Quick revision {#quick-revision}

- `querySelector` → first match or `null`; `querySelectorAll` → static `NodeList` (empty if none).
- Both accept any CSS selector; invalid syntax throws `SyntaxError`; escape with `CSS.escape`.
- On an element, they search descendants, but the selector is matched against the whole document; use `:scope`.
- `getElementById(id)` → exact, case-sensitive id, no `#`; on document/fragment/shadow root only; fastest; first match if duplicated.
- `getElementsByClassName('a b')` → all classes required; live `HTMLCollection`.
- `getElementsByTagName('td' | '*')` → live `HTMLCollection`; case-insensitive for HTML.
- Live collections update on DOM changes: copy before mutating in loops.
- `NodeList` has `forEach`; `HTMLCollection` does not; neither has `map`.
- `matches(sel)` → boolean for this element; `closest(sel)` → self or nearest ancestor, else `null`.
- Delegation: `event.target.closest(sel)` plus `container.contains(found)`.

## Key takeaways {#key-takeaways}

- Default to `querySelector`/`querySelectorAll`; use `getElementById` for unique ids.
- Static versus live is the most important difference between the selection methods, and liveness causes skipped-element bugs during mutation.
- Every lookup can fail: handle `null`, and remember that bad selectors throw.
- Scoped queries match selectors against the whole document; `:scope` anchors them.
- `closest` and `matches` turn "what was clicked" into "which component was clicked", which makes event delegation work.
