---
summary: Scroll restoration is the browser putting you back where you were when you press Back. You will learn when browsers do this automatically, why it often fails in single-page apps, and how to take control with history.scrollRestoration and a per-entry position store.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how browsers save and restore scroll position for each history entry
  - Diagnose why automatic restoration lands in the wrong place in an SPA
  - Choose between 'auto' and 'manual' history.scrollRestoration and implement manual restoration
  - Handle new navigations, fragment links, sticky headers and inner scroll containers correctly
---

## Introduction

A user scrolls two thousand pixels down a product list, opens a product, then presses Back. They expect
to see the same products they were looking at, not the top of the list. On a traditional website the
browser usually manages this on its own. In a single-page application (SPA) it frequently goes wrong:
the list reappears at the top, or at some random point, or jumps after a moment.

**Scroll restoration** is the behaviour of returning a page to its previous scroll position when the user
traverses history (Back, Forward, or reload of the same entry). It sounds trivial, but it depends on *when*
the content exists, *who* renders it and *which* element scrolls. Getting it wrong is one of the most visible
differences between a polished app and a clumsy one, and infinite-scroll feeds, search results and long
lists are where users notice it most.

## Before you start

- **Session history and the History API** — entries, `pushState`, `popstate`. See [[b3-spa-navigation]]
  and [[b3-history-api-spa]].
- **sessionStorage** — per-tab storage that survives reloads. See [[b3-sessionstorage]].
- **The back/forward cache** — some Back navigations restore a frozen page with its scroll intact. See
  [[b3-bfcache]].

## The intuition

Imagine leaving a bookmark ribbon in a book. The browser does exactly that: every history entry carries a
remembered scroll position, written when you leave the entry. On return, the browser opens to the ribbon.

The trick fails when the book is reprinted between visits. If, when you come back, the pages before the
ribbon have not been printed yet — the list is still loading — the browser cannot open to page 200 of a
50-page book. It opens as far as it can, and when the rest arrives you are in the wrong place.

## What browsers do automatically

The HTML specification stores a **scroll position** in each session history entry. The browser saves the
current document's scroll offsets into the entry you are leaving, and when an entry becomes current again it
"restores persisted state", including scroll. How well this works depends on the kind of navigation:

| Situation | What restores the scroll | Usually correct? |
|---|---|---|
| Back to a page in the back/forward cache | The whole page is revived, scroll included | Yes, exactly |
| Back to a multi-page app page that reloads | Browser reapplies the offset as the page loads | Usually; can be off if content above loads late |
| Back in an SPA (same-document entry) | Browser reapplies the offset, then fires `popstate` | Often wrong |
| New navigation in an SPA (`pushState`) | Nothing — the browser does not scroll at all | Wrong unless the app scrolls |
| Link to `#section` | Browser scrolls the target into view | Yes, unless a fixed header covers it |

Two rows explain most SPA bugs.

First, **`pushState` does not scroll**. A full navigation starts the new document at the top; a same-document
navigation leaves the viewport where it was. If the user clicked a link 3,000 pixels down the list, the
product page opens 3,000 pixels down — or at the bottom of a shorter page. The router must call
`window.scrollTo(0, 0)` (or scroll to the fragment) after rendering a new route.

Second, on **same-document traversal the browser restores scroll before your app has re-rendered**. In
the specification's order, the browser restores persisted state for the entry, then fires `popstate`. Your
router only starts rendering the list in the `popstate` handler, and its data may come from an async fetch.
At the moment of restoration the page is short, so the requested offset is clamped.

## Why early restoration fails

Scroll offsets are always clamped to the scrollable range: you cannot scroll further than the document
height minus the viewport height. The simulation below models one page with an 800-pixel viewport:

```js title="clamp-demo.js"
// Simulates why restoring scroll too early lands in the wrong place.
const viewport = 800;
const page = { height: 900, scrollY: 0 };

function scrollTo(y) {
  // Browsers clamp scroll offsets to the scrollable range.
  page.scrollY = Math.max(0, Math.min(y, page.height - viewport));
}

const saved = 2400; // where the user was on the long list

// 'auto' restoration happens when the entry becomes current: the list is not rendered yet.
scrollTo(saved);
console.log('restored before data:', page.scrollY);

// The list data arrives a moment later and the page grows.
page.height = 6000;
console.log('after data, still at:', page.scrollY);

// Manual restoration waits for the content, then scrolls.
scrollTo(saved);
console.log('restored after data: ', page.scrollY);
```

```output
restored before data: 100
after data, still at: 100
restored after data:  2400
```

The browser's restore was not wrong — it did the best it could with a 900-pixel page. Growing the page later
does not move the viewport, so the user is stuck near the top. Restoring **after** the content exists puts
them back exactly. That is the case for taking control.

## history.scrollRestoration {#b3-history-scroll-restoration}

`history.scrollRestoration` is a property on the `History` object that tells the browser whether to restore
scroll position when the user traverses to the current history entry. It has two values:

- `'auto'` — the default. The browser restores the saved scroll position for the entry.
- `'manual'` — the browser does not restore scroll for this entry; the page is responsible.

```js title="set-manual.js"
if ('scrollRestoration' in history) {
  history.scrollRestoration = 'manual';
}
```

This needs a browser (it is not run here). The feature check is cheap and keeps old browsers safe;
the property is supported by all current major browsers.

### How the setting is stored

The setting is not global to the tab. The specification stores a **scroll restoration mode** on each
history entry. Assigning the property sets the mode of the *current* entry, and entries created by
`pushState` copy the mode of the entry they were pushed from. A new document starts with an entry in
`'auto'` mode. In practice that means: set it once at app startup, on every document load, and every
same-document entry your router pushes afterwards inherits `'manual'`. Setting it in one route
component and expecting it to apply to entries created earlier is a mistake.

`'manual'` only stops the **restoration on traversal**. The browser still scrolls to a fragment target on
a `#section` navigation, and still does not scroll on `pushState`. It also does not affect the back/forward
cache: a page revived from bfcache keeps whatever scroll it had, because nothing was ever torn down.

### Implementing manual restoration

With `'manual'` set, the router owns three moments:

1. **Before leaving an entry**, save the current scroll position under a key for that entry.
2. **After rendering a new entry**, scroll to the top, or to the fragment target if the URL has one.
3. **After rendering a traversed entry**, once its content is in the DOM, scroll to the saved position.

The key must identify the *entry*, not the URL: the same URL can appear twice in history with two
different positions. Routers store a random key in `history.state` for each entry. The logic is pure data
handling, so here it is as a model that runs in Node:

```js title="scroll-store.js"
// Per-entry scroll memory for a router using scrollRestoration = 'manual'.
const positions = new Map();
let counter = 0;
const newKey = () => `k${++counter}`;

// Each history entry gets a key stored in its state; positions are keyed by it.
let current = { url: '/products', key: newKey() };

function navigate(url, scrollY) {
  positions.set(current.key, scrollY); // remember where we leave from
  current = { url, key: newKey() };
  return 0; // new entries start at the top
}

function traverse(entry, scrollY) {
  positions.set(current.key, scrollY);
  current = entry;
  return positions.get(entry.key) ?? 0;
}

const list = current;
console.log('open product, scroll to', navigate('/products/9', 3150));
const product = current;
console.log('back to list, scroll to', traverse(list, 420));
console.log('forward,      scroll to', traverse(product, 1800));
console.log('stored:', Object.fromEntries(positions));
```

```output
open product, scroll to 0
back to list, scroll to 3150
forward,      scroll to 420
stored: { k1: 1800, k2: 420 }
```

Following the trace: leaving the list at 3,150 stores that under `k1`, and the product opens at 0. Going
back stores the product's 420 under `k2` and returns 3,150 for the list. Going forward returns the product
to 420. Each entry keeps its own value, and the list's value is overwritten with 1,800 because the user
scrolled further before leaving it again.

In a page, the same idea is wired to real APIs:

```js title="manual-restoration.js"
history.scrollRestoration = 'manual';
const STORE = 'scroll-positions';
const load = () => JSON.parse(sessionStorage.getItem(STORE) ?? '{}');

function entryKey() {
  if (!history.state?.key) {
    history.replaceState({ ...history.state, key: crypto.randomUUID() }, '');
  }
  return history.state.key;
}

function saveScroll() {
  const all = load();
  all[entryKey()] = window.scrollY;
  sessionStorage.setItem(STORE, JSON.stringify(all));
}

async function navigate(url) {
  saveScroll();
  history.pushState({ key: crypto.randomUUID() }, '', url);
  await render(); // the router's render, which may fetch data
  const id = decodeURIComponent(location.hash.slice(1));
  const target = id && document.getElementById(id);
  if (target) target.scrollIntoView();
  else window.scrollTo(0, 0);
}

window.addEventListener('popstate', async () => {
  await render(); // content first...
  window.scrollTo(0, load()[entryKey()] ?? 0); // ...then position
});

window.addEventListener('pagehide', saveScroll); // reloads and leaving the app
```

This depends on `render` from your router and on a page, so it is not run here. Three choices in it are
deliberate. Positions go to **sessionStorage**, not a variable, so that reloading the tab (which keeps the
history entries but starts a new document) still restores. The `popstate` handler **awaits render** before
scrolling, which is the whole point of going manual. And the position is saved in `pagehide`, the reliable
"leaving this document" event (see [[b3-page-lifecycle]]).

There is one gap. On `popstate` the user has already left the previous entry, and its scroll position was
not saved by this code. Saving in a throttled `scroll` listener, or in the click handler before any
navigation, closes it. React Router's `<ScrollRestoration>` component and similar router features
implement this same pattern for you.

## Fragments, sticky headers and inner scrollers

**Fragment targets.** For `#pricing`, scroll the element with that id into view after rendering, as above.
A fixed or sticky header will cover the target's top. The CSS property `scroll-margin-top` on the target
tells every scroll-into-view operation — browser-driven or `scrollIntoView()` — to stop that many pixels
short:

```css title="anchors.css"
:target,
h2[id] {
  scroll-margin-top: 72px; /* height of the sticky header */
}
```

**Inner scroll containers.** Browsers save and restore the *viewport's* scroll position. If your layout
scrolls a `<main style="overflow: auto">` while the window itself never scrolls, the browser has nothing
to restore, in `'auto'` mode or not. The router must save `element.scrollTop` for each container that
matters.

**Content that shifts after restore.** Images without dimensions and late-loading ads push content down
after you scroll. Chromium and Firefox apply **scroll anchoring** (CSS `overflow-anchor`), which adjusts the
offset so visible content stays put when content above it changes size; Safari support has lagged behind, so check current status. Give
images `width` and `height` (see [[b3-cls]]) rather than relying on anchoring.

## In real systems

Feeds with infinite scrolling are the hardest case: on Back the app must rebuild enough of the list to
reach the saved offset. Production apps keep the loaded pages in a client cache (React Query, Apollo) so that
re-rendering the list on `popstate` is synchronous, and the restore can run in the same frame. Virtualised
lists save the first visible item index rather than a pixel offset, because their total height is an
estimate. Multi-page sites get correct restoration almost for free when pages are eligible for the
back/forward cache, which is a good reason to keep them eligible ([[b3-bfcache-blockers]]).

## Common mistakes

- **New route opens scrolled down.** `pushState` never scrolls. Call `scrollTo(0, 0)` or scroll to the
  fragment after render.
- **Restoring in `popstate` before rendering.** The page is still short and the offset is clamped. Render,
  then scroll.
- **Keying positions by URL.** Two visits to `/search?q=a` can have different positions. Key by a
  per-entry id in `history.state`.
- **Setting `'manual'` late.** It applies to the current entry and entries pushed afterwards; set it at
  startup on every load.
- **Forgetting inner scroll containers.** The browser only remembers the viewport.
- **Turning on `'manual'` and implementing nothing.** Back then leaves the viewport wherever the previous
  route happened to be.

## Interview perspective

**"Why does Back in our SPA land at the wrong position?"** Explain that the browser restores the entry's
saved offset before `popstate`, that the app renders afterwards (often after a fetch), and that offsets are
clamped to the current document height. Then describe the fix: `'manual'`, per-entry keys, restore after
render.

**"What does `history.scrollRestoration` actually control?"** Only whether the browser restores scroll on
traversal to the entry. Not fragment scrolling, not scroll on push, not bfcache.

```quiz
Q: An SPA sets `history.scrollRestoration = 'manual'` and does nothing else. What happens when a user presses Back from a product to a long list?
- [ ] The browser still restores the list's position because the URL changed
- [x] The browser leaves the viewport where it was; the list appears at whatever offset the product page had
- [ ] The page scrolls to the top automatically
- [ ] The page reloads to restore the scroll
> 'manual' tells the browser not to restore scroll on traversal, and same-document traversal never
> resets scroll on its own. Without app code, the viewport keeps its offset from the previous route.
```

```quiz
Q: Why should scroll positions be keyed by an id stored in `history.state` rather than by URL?
- [ ] URLs cannot be used as Map keys
- [ ] `history.state` is faster to read than `location.href`
- [x] The same URL can occur in several history entries, each with its own position
- [ ] The URL is not available inside `popstate`
> Visiting `/list`, then a product, then `/list` again via a link creates two `/list` entries. Each needs
> its own remembered offset, so the key must identify the entry, not the address.
```

## Practice

1. Extend `scroll-store.js` to support `replace(url)`, which should keep the current key's position.
2. Add saving of a `<main>` container's `scrollTop` to `manual-restoration.js`.
3. Explain, in two sentences, why a multi-page site in the bfcache never has this problem.

## Quick revision {#quick-revision}

- Each history entry stores a scroll position; on traversal the browser restores it (`'auto'`).
- bfcache restores are exact; SPA traversals are often wrong because restore runs before `popstate` and
  before the app renders.
- Offsets are clamped to the current scrollable height, so restoring too early fails permanently.
- `pushState` never scrolls; the app must scroll to top or to the fragment.
- `history.scrollRestoration = 'manual'` disables only restoration on traversal; it is stored per entry and
  inherited by pushed entries — set it on every load.
- Manual pattern: save on leave (and `pagehide`) under a per-entry key in sessionStorage; render, then
  `scrollTo`.
- `scroll-margin-top` fixes sticky headers; inner scroll containers need app-managed positions.

## Key takeaways {#key-takeaways}

- Scroll restoration is about timing: the position must be applied after the content exists.
- Browsers handle multi-page and bfcache cases well; SPAs usually need `'manual'` mode and their own store.
- Key positions by history entry, store them in sessionStorage, and restore after render.
- New navigations need an explicit scroll to the top or to the fragment target.
