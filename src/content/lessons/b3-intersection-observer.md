---
summary: IntersectionObserver lets the browser tell you when an element enters, leaves or crosses a chosen fraction of a viewport or scroll container, without you reading layout on every scroll event. You will learn how its geometry and timing work, how root, rootMargin and threshold shape it, and how to build lazy loading and infinite scroll on top of it correctly.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why IntersectionObserver replaced scroll listeners that call getBoundingClientRect
  - Predict when the callback fires and what isIntersecting and intersectionRatio will contain
  - Choose root, rootMargin and threshold values for a given UI requirement
  - Implement image lazy loading with an observer and decide when native loading="lazy" is enough
  - Build sentinel-based infinite scroll that never double-loads and never stalls
---

## Introduction

Many interface features depend on one question: **is this element on screen yet?** An image
should start downloading shortly before the user scrolls to it. A feed should fetch the next
page when the user nears the bottom. An analytics tag wants to know whether an advert was
actually seen. A "back to top" button should appear once the page header has scrolled away.

For years the only way to answer that question was to listen for the `scroll` event and, inside
the handler, call `element.getBoundingClientRect()` for every element you cared about. That
works, but it is expensive in exactly the wrong place. Scroll events can fire many times per
frame, every handler runs on the main thread, and reading an element's position forces the
browser to have an up-to-date layout. If anything on the page changed since the last layout,
that read triggers a synchronous layout calculation (see [[b3-layout-thrashing]]). A page with a
hundred lazy images could easily spend most of its frame budget answering "is it visible?".

**IntersectionObserver** moves that work into the browser. You describe which elements you care
about and how you define "visible", and the browser computes the intersections itself, during
its own rendering step, and calls you back only when something you asked about has changed. You
never read layout yourself, and you are not called on frames where nothing interesting happened.

This lesson covers the API from first principles, then the three nested concepts that make up
most real usage: the `root`, `rootMargin` and `threshold` options, lazy loading, and infinite
scroll detection.

## Before you start

- **The DOM** — elements, `document.querySelector`, attributes. See [[b3-dom]].
- **The browser event loop** — tasks, microtasks and the "update the rendering" step. See
  [[b3-browser-event-loop]]; the timing section below builds on it.
- **Layout and the box model** — what an element's border box is and why reading geometry can
  force layout. See [[b3-layout-box-model]] and [[b3-layout-thrashing]].
- **Scroll events** — how they fire and why they are a performance concern. See [[b3-scroll-events]].

## The intuition

Picture a security guard watching a doorway. The slow way to know when someone walks through is
to run to the doorway every few seconds and look. That is the scroll-listener approach: you
check constantly, and most checks find nothing new.

IntersectionObserver is a motion sensor mounted on the doorway. You configure it once: which
doorway (the **root**), how far in front of the doorway it should start sensing (the
**rootMargin**), and how much of a person must be through before it reports (the
**threshold**). After that it stays silent until something crosses the line, then it sends you
a report describing what happened.

The analogy has one limit worth stating now. The sensor does not report continuously while
something moves; it reports **when a threshold is crossed**, and it only checks once per
rendered frame. If an element jumps from 0% to 100% visible between two frames, you get one
report saying "100%", not a series of reports for every value in between.

## Creating an observer

The API has three parts: a constructor that takes a callback and options, `observe()` to start
watching an element, and a callback that receives a batch of entries.

```js title="basic-observer.js"
const banner = document.createElement('div');
banner.textContent = 'Watch me';
banner.style.cssText = 'height: 120px; margin-top: 150vh; background: #ddd';
document.body.append(banner);

const observer = new IntersectionObserver((entries, obs) => {
  for (const entry of entries) {
    const pct = Math.round(entry.intersectionRatio * 100);
    console.log(`${entry.target.textContent}: visible=${entry.isIntersecting} (${pct}%)`);
  }
}, { threshold: [0, 0.5, 1] });

observer.observe(banner);
```

Run this in a page and the console prints `Watch me: visible=false (0%)` almost immediately, even
though nothing has scrolled. That first line is the **initial notification**: whenever you start
observing a target, the browser reports its current state once, at the next rendering
opportunity, so you never have to compute the starting state yourself. Scroll down and you will
see further lines as the banner passes 0%, 50% and 100% visibility, and again on the way out.
(The exact frames depend on how fast you scroll; this is browser-only code and its output here
is described, not captured.)

A few details in that code matter:

- The callback receives an **array** of entries, because several targets — or several crossings
  of one target — can be reported in the same batch. Always loop over it.
- The second argument, `obs`, is the observer itself, which is convenient for calling
  `obs.unobserve(entry.target)` from inside the callback.
- One observer can watch many targets. Creating one observer per element works, but a shared
  observer is cheaper and is the normal pattern for lists of images or cards.

### The entry object

Each `IntersectionObserverEntry` is a snapshot taken at the moment of the crossing:

| Property | Meaning |
|---|---|
| `target` | The observed element |
| `isIntersecting` | Whether the target now intersects the root (see below for the edge case) |
| `intersectionRatio` | Visible area of the target divided by its total area, from `0` to `1` |
| `boundingClientRect` | The target's border box at that moment, like `getBoundingClientRect()` |
| `intersectionRect` | The part of the target that is inside the root |
| `rootBounds` | The root's rectangle after `rootMargin` is applied; `null` for cross-origin iframes |
| `time` | A `DOMHighResTimeStamp` (same clock as `performance.now()`) of when it was computed |

Because the browser already computed `boundingClientRect` for you, reading it from the entry
costs nothing. Calling `entry.target.getBoundingClientRect()` inside the callback, by contrast,
is a fresh layout read and can reintroduce the cost you were trying to avoid.

### isIntersecting versus intersectionRatio

It is tempting to treat `intersectionRatio > 0` and `isIntersecting` as the same thing. They
differ in one case: a target that touches the root **edge to edge** with zero visible area, or a
target with zero width or height (an empty `<div>` used as a marker). Such an element can be
"intersecting" with an area of zero, so `isIntersecting` is `true` while `intersectionRatio` is
`0`. For visibility decisions use `isIntersecting`; use `intersectionRatio` when you need the
fraction, for example "at least half the advert was visible".

### Stopping observation

Three methods end observation:

- `observer.unobserve(element)` stops watching one target. Use it when the work for that element
  is done, such as after an image has started loading.
- `observer.disconnect()` stops watching every target. Call it when the component or page
  section that owns the observer goes away.
- `observer.takeRecords()` returns entries that have been queued but not yet delivered and
  removes them from the queue. It is rarely needed; it exists so you can process pending entries
  synchronously, for instance immediately before disconnecting.

> [!WARNING] Disconnect when the owner goes away
> An observer keeps working until you stop it. In a single-page app, a component that creates an
> observer in an effect must call `disconnect()` in the effect's cleanup (see [[b4-effect-cleanup]]).
> Otherwise the callback keeps a closure over stale component state, can call `setState` on an
> unmounted component, and keeps the objects it references alive (see [[b1-memory-leaks]]).

## root / rootMargin / threshold {#b3-io-root-margin}

An IntersectionObserver answers "how much of the target is inside a rectangle?". The three
options define that rectangle and decide which answers are worth reporting. Getting them right
is most of the skill in using the API.

### root: what the target is measured against

The **root** is the element whose visible area counts as "on screen". The default,
`root: null`, means the **viewport** of the top-level document (the browser window), which is
what you want for most page-level features.

Set `root` to an element when the target scrolls inside a container, such as a chat panel, a
horizontally scrolling carousel or a modal with its own scrollbar. The root must be an
**ancestor** of the target in the containing-block chain: the target has to be inside it for
the intersection to mean anything. If the target is not a descendant of the root, it is never
reported as intersecting. The visible area used is the root's **content area** if it clips its
content (for example `overflow: auto`), otherwise its border box.

```js title="carousel-root.js"
const track = document.createElement('div');
track.style.cssText = 'display: flex; overflow-x: auto; width: 300px';
for (let i = 1; i <= 6; i++) {
  const slide = document.createElement('div');
  slide.textContent = `Slide ${i}`;
  slide.style.cssText = 'flex: 0 0 280px; height: 80px; background: #eee; margin: 4px';
  track.append(slide);
}
document.body.append(track);

const io = new IntersectionObserver((entries) => {
  for (const e of entries) {
    if (e.isIntersecting) console.log('fully in view:', e.target.textContent);
  }
}, { root: track, threshold: 1 });

for (const slide of track.children) io.observe(slide);
```

Here the root is the carousel track, not the window. If the whole page is scrolled so the
carousel is off screen, the slides still count as "in view" when they are inside the track's
visible area — the root decides what "visible" means. That is usually what a carousel's dot
indicator wants. If you need "inside the track *and* on screen", observe with the default root
as well, or check both conditions.

A root can also be a `Document`. Passing an iframe's own `document` as `root` lets code inside
the iframe measure against the iframe's viewport.

### rootMargin: growing or shrinking the root

**rootMargin** adjusts the root's rectangle before intersections are computed. It uses the same
syntax as the CSS `margin` shorthand — one to four values, each in `px` or `%` — but positive
values **grow** the rectangle outward and negative values **shrink** it. Percentages are
relative to the root's own width (for left/right) or height (for top/bottom).

| Value | Effect | Typical use |
|---|---|---|
| `'0px'` (default) | Root is exactly the viewport or element | Plain visibility checks |
| `'300px 0px'` | Extends 300px above and below | Start loading content before it scrolls in |
| `'0px 0px -40% 0px'` | Cuts off the bottom 40% | "Active section" highlighting in a table of contents |
| `'-50% 0px'` | Leaves only a zero-height line at the vertical centre | Detect which item is crossing the middle of the screen |

The positive case is what makes pre-loading work. With `rootMargin: '300px 0px'`, an image
counts as intersecting when it is still 300 pixels below the fold, giving the network a head
start so the image is ready when the user arrives.

The negative case changes *where* on screen the decision is made. A documentation site that
highlights the current heading in its sidebar typically shrinks the root from the bottom so a
heading only becomes "current" once it reaches the upper part of the viewport, rather than the
moment its first pixel appears at the bottom edge.

There are two restrictions to remember. Values must be in pixels or percentages; `em`, `vh` and
other units throw a `SyntaxError`. And rootMargin is applied only when the target is in the
**same origin** as the root. For targets inside a cross-origin iframe observed against the
top-level viewport, the margin is ignored, so a third-party frame cannot use it to probe the
geometry of the page around it.

A related, newer option, `scrollMargin`, applies margins to nested scroll containers between the
target and the root (useful for lazy-loading inside carousels). It shipped in Chromium 120;
check support before relying on it.

### threshold: which crossings are reported

The **threshold** is the visibility ratio, or list of ratios, at which you want to be told. The
default is `0`, meaning "report when the target goes from not intersecting to intersecting, or
back". `threshold: 1` means "report when the target becomes fully visible and when it stops
being fully visible". An array such as `[0, 0.25, 0.5, 0.75, 1]` reports each time the ratio
crosses any of those values, in either direction.

Internally the browser stores, per target, the index of the highest threshold the target had
reached at the previous check. On each rendering update it computes the new ratio, finds the new
index, and queues an entry **only if the index changed**. Three consequences follow:

1. You are told about **crossings**, not about every change. Moving from 30% to 45% with
   thresholds `[0, 0.5]` produces no callback.
2. Fast movement can **skip** thresholds. If an element goes from 10% to 90% between two
   frames, you get one entry with a ratio near 0.9, not one for 0.25, 0.5 and 0.75.
3. The reported `intersectionRatio` is the **actual** ratio at that check, which is rarely
   exactly equal to the threshold that was crossed. Compare with `>=`, never `===`.

A threshold of exactly `1` has a practical trap: an element **taller than the root** can never
be 100% visible, so it never reaches that threshold. If "fully read" matters for a tall element,
use a smaller ratio, or observe a small marker element at its end.

> [!TIP] Picking options from a requirement
> Translate the product requirement into geometry first. "Load before the user sees it" means a
> positive `rootMargin`. "Count it as seen when half is visible" means `threshold: 0.5`. "Inside
> this scrolling panel" means `root: panel`. Then read the resulting rectangle back in words to
> check it says what you meant.

### Options are fixed per observer

`root`, `rootMargin` and `thresholds` are read-only properties of the observer; you cannot change
them after construction. If two parts of the page need different settings — images that preload
300px early and adverts that count at 50% visibility — create two observers.

## How it works internally

IntersectionObserver is specified in the W3C Intersection Observer specification and hooked into
the HTML event loop. Understanding where it runs explains both its efficiency and its timing.

```mermaid title="Where intersection checks happen in a frame"
flowchart LR
  A["Task: scroll / script"] --> B["Microtasks"]
  B --> C["Update the rendering"]
  C --> D["Style and layout"]
  D --> E["Run intersection steps"]
  E --> F["Paint"]
  E -. "queue task" .-> G["Your callback runs later as a task"]
```

During the **update the rendering** step of the event loop (see [[b3-render-steps]]), after the
browser has computed style and layout for the frame, it runs the "update intersection
observations" steps for every document. Layout is already up to date at that point, so computing
each target's rectangle is cheap; nothing is forced. For each observed target the browser
computes the intersection rectangle against the (margin-adjusted) root, compares the threshold
index with the previous one, and appends an entry to the observer's queue if it changed.

If any observer has new entries, the browser queues a **task** (not a microtask) on the
IntersectionObserver task source to call the callbacks. So the callback runs some time after the
frame that observed the crossing, as an ordinary task. In practice that is within a frame or so,
but you should treat it as asynchronous and slightly delayed. Browsers may also defer
intersection work for documents that are not being rendered, such as background tabs.

Two practical results follow from this design:

- The callback **never runs synchronously** inside `observe()`, a style change or a scroll. Code
  after `observe()` cannot rely on the initial notification having arrived.
- The order of entries in a batch is not guaranteed to match DOM order. If order matters — for
  example choosing the topmost visible heading — sort by `entry.boundingClientRect.top`.

## Lazy Loading with Intersection Observer {#b3-io-lazy-loading}

**Lazy loading** means delaying the download of a resource until it is likely to be needed,
instead of fetching everything when the page loads. On a long article with forty images, the
reader may only look at the first five. Downloading the other thirty-five up front wastes the
user's data, competes for bandwidth with things that matter for the first view (fonts, the hero
image, scripts), and slows down metrics such as [[b3-lcp]]. Lazy loading defers that cost until
the image approaches the viewport.

### First choice: native loading="lazy"

Before writing any JavaScript, know that browsers lazy-load images and iframes natively:

```html title="native-lazy.html"
<img src="/photos/harbour.jpg" alt="Harbour at dusk" width="800" height="533" loading="lazy">
<iframe src="https://example.com/embed" title="Map" loading="lazy"></iframe>
```

`loading="lazy"` is supported in all current major browsers for `<img>` and `<iframe>`. The
browser decides how early to start each download based on its own distance-from-viewport
heuristics, which take connection speed into account, and it does this without any script. The
`width` and `height` attributes (or a CSS `aspect-ratio`) matter: they let the browser reserve
the image's space before it loads, so content does not jump when it arrives (see [[b3-cls]]).
The general strategy is covered in [[b3-lazy-loading-images]].

> [!MISTAKE] Lazy-loading the hero image
> Never put `loading="lazy"` (or an observer-based equivalent) on the image that is likely to be
> the Largest Contentful Paint element, such as a hero banner. Deferring it delays the page's
> most important paint. Lazy-load what is below the fold only.

### When an observer is still the right tool

Native lazy loading covers plain images and iframes. You need IntersectionObserver when:

- The thing to load is not an `<img>` or `<iframe>`: a CSS background image, a video poster, a
  chart that should only be rendered and hydrated when visible, or a JavaScript module loaded
  with dynamic `import()`.
- You need **control over the distance**: native thresholds are browser-defined, while
  `rootMargin` is yours to tune.
- You need to know **when** loading happened, for example to fade the image in or to record
  that a section was viewed.
- The content scrolls inside a container where you want loading decided relative to that
  container.

### The pattern

The observer-based pattern stores the real URL in a `data-` attribute, so the browser does not
fetch it, and moves it into `src` when the element approaches the viewport:

```html title="observer-lazy.html"
<img class="lazy" data-src="/photos/harbour.jpg" alt="Harbour at dusk" width="800" height="533">
<img class="lazy" data-src="/photos/market.jpg" alt="Morning market" width="800" height="533">
```

```js title="lazy-images.js"
function lazyLoadImages(selector = 'img.lazy') {
  const images = document.querySelectorAll(selector);

  // Older environments: load everything rather than nothing.
  if (!('IntersectionObserver' in window)) {
    images.forEach((img) => { img.src = img.dataset.src; });
    return () => {};
  }

  const observer = new IntersectionObserver((entries, obs) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      const img = entry.target;
      img.src = img.dataset.src;
      if (img.dataset.srcset) img.srcset = img.dataset.srcset;
      img.addEventListener('load', () => img.classList.add('loaded'), { once: true });
      obs.unobserve(img); // each image only needs to start loading once
    }
  }, { rootMargin: '200px 0px' });

  images.forEach((img) => observer.observe(img));
  return () => observer.disconnect();
}

const stop = lazyLoadImages();
```

Walk through it from the top. The function collects every lazy image and returns a cleanup
function, which a component framework would call on unmount. The feature check keeps old
browsers working by loading everything eagerly; a page that shows nothing would be worse than a
page that is slow.

One shared observer watches all images. In the callback, entries where `isIntersecting` is
`false` are skipped; they appear because of the initial notification for images far down the
page, and because images can leave the area again. For an image that has entered the extended
area, the code copies `data-src` into `src` — that assignment is what starts the download — and
copies `srcset` if present so responsive images still work.

`rootMargin: '200px 0px'` makes each image count as "intersecting" while it is still 200 pixels
outside the viewport, vertically. That distance is a trade-off: too small and users see blank
boxes when scrolling quickly; too large and you approach loading everything. 200–600 pixels is a
common range, and some teams pick a larger value on fast connections.

Finally, `obs.unobserve(img)` removes each image after its download starts. Without it the
observer would keep reporting the image every time it entered and left the area, running the
callback for no purpose for the rest of the page's life.

### Edge cases

- **Images with no size** collapse to zero height before loading, so dozens of them can sit
  inside the root at once and all load immediately. Always reserve space with `width`/`height`
  or `aspect-ratio`.
- **Search engines and no-JS users** see no `src`. Put a real `<img>` inside `<noscript>`, or
  prefer native `loading="lazy"` for content images where crawling matters.
- **Printing** a page renders images that were never scrolled to. Native lazy loading handles
  this; a script-based approach needs a `beforeprint` handler if printing matters.

## Infinite Scroll Detection {#b3-io-infinite-scroll}

**Infinite scroll** loads the next page of a list automatically as the user approaches the end of
what is already shown, instead of making them click "Next". Social feeds, search results and
product grids use it. The detection problem is "has the user scrolled near the bottom of the
list?", and the classic answer — comparing `scrollTop + clientHeight` with `scrollHeight` inside
a scroll listener — has the same cost problems described in the introduction, plus fiddly
arithmetic for nested containers.

### The sentinel pattern

The IntersectionObserver approach places a small, empty element called a **sentinel** after the
last item and observes it. When the sentinel comes into view (or within `rootMargin` of it), the
user is near the end, so you load more. The new items are inserted *before* the sentinel, which
pushes it down again.

```mermaid title="Sentinel-based infinite scroll"
sequenceDiagram
  participant U as User
  participant IO as IntersectionObserver
  participant App as App code
  participant API as Server
  U->>IO: scrolls, sentinel enters root plus margin
  IO->>App: entry.isIntersecting = true
  App->>API: fetch page N+1
  API-->>App: items
  App->>App: insert items before sentinel
  Note over IO: sentinel pushed below the root
  IO->>App: entry.isIntersecting = false
```

```js title="infinite-scroll.js"
// Stand-in for a paginated API: three pages of five items.
async function fetchPage(page) {
  await new Promise((resolve) => setTimeout(resolve, 300));
  if (page > 3) return { items: [], hasMore: false };
  const items = Array.from({ length: 5 }, (_, i) => `Item ${(page - 1) * 5 + i + 1}`);
  return { items, hasMore: page < 3 };
}

const list = document.createElement('ul');
const sentinel = document.createElement('div');
sentinel.setAttribute('aria-hidden', 'true');
document.body.append(list, sentinel);

let page = 1;
let loading = false;
let hasMore = true;

const observer = new IntersectionObserver(async ([entry]) => {
  if (!entry.isIntersecting || loading || !hasMore) return;
  loading = true;
  try {
    const result = await fetchPage(page);
    for (const text of result.items) {
      const li = document.createElement('li');
      li.textContent = text;
      li.style.height = '60px';
      list.append(li);
    }
    console.log(`loaded page ${page}`);
    page += 1;
    hasMore = result.hasMore;
  } finally {
    loading = false;
  }
  if (!hasMore) {
    observer.disconnect();
    console.log('no more pages');
  } else {
    // If the sentinel is still visible, no new crossing will happen; re-arm it.
    observer.unobserve(sentinel);
    observer.observe(sentinel);
  }
}, { rootMargin: '0px 0px 400px 0px' });

observer.observe(sentinel);
```

On a normal desktop window this prints `loaded page 1`, `loaded page 2`, `loaded page 3` and
`no more pages` in quick succession, because fifteen 60-pixel items do not fill the screen and
the sentinel stays in view. On a short window, later pages appear only as you scroll. (Browser
behaviour; described, not captured.)

### The three bugs this code avoids

**Double loading.** The callback can fire again while a fetch is still in flight — for example
the sentinel leaves and re-enters the area as the user scrolls back and forth. Without the
`loading` flag, two requests for the same page would run and the list would contain duplicates.
In real code, also ignore a response if the list was reset (say, a new search query) while it
was loading; an `AbortController` is the clean way to cancel the stale request.

**Stalling when the page is not full.** This is the subtle one. IntersectionObserver reports
*crossings*. If the first page of results is too short to push the sentinel out of view, the
sentinel never stops intersecting, so no new crossing occurs and the callback never fires again:
the feed stops after one page even though there is room on screen. Calling `unobserve()` then
`observe()` resets the target's stored state, which produces a fresh initial notification at the
next rendering update; if the sentinel is still visible, that notification says so and the next
page loads. The loop ends naturally once the content is tall enough or `hasMore` is false.

**Observing forever.** When the server says there is nothing more, `disconnect()` stops the work
and lets the closure be collected.

### Design considerations

The `rootMargin` of `400px` at the bottom triggers loading before the user reaches the end, hiding
network latency. Use a root element instead of the viewport if the list scrolls inside a panel.

Infinite scroll has user-experience costs that detection does not solve. The page footer becomes
unreachable, keyboard and screen-reader users need a way to know new content arrived (an
`aria-live` status message or a visible "Load more" button as fallback), and the browser's
back button may lose the scroll position unless you restore it (see [[b3-scroll-restoration]]).
Very long lists also accumulate DOM nodes until scrolling slows down; at that point combine
infinite loading with **virtualization**, which renders only the rows near the viewport (see
[[b4-virtualization]] and [[b6-infinite-scrolling]]).

## In real systems

- **Image and component lazy loading** in frameworks: Next.js's `<Image>` uses native
  `loading="lazy"`, and many component libraries wrap IntersectionObserver in a hook such as
  `useInView` that returns a boolean.
- **Advert viewability**: industry measurement commonly counts a display advert as viewed when at
  least 50% of its pixels are visible for at least one continuous second. That maps to
  `threshold: 0.5` plus a timer started on entry and cancelled on exit.
- **Scroll-spy navigation**: documentation sites highlight the current section with a
  negative-bottom `rootMargin`.
- **Animations on reveal**: adding a class when a section enters view, then unobserving it.
- **Analytics impressions**: logging which products in a grid were actually displayed.
- **Pausing work off screen**: stopping a video, canvas animation or polling timer while its
  element is not visible.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| Scroll listener + `getBoundingClientRect()` | Exact, every event | Main-thread work on every scroll, forced layout, manual throttling |
| IntersectionObserver | Batched, no forced layout, handles iframes and containers | Asynchronous, reports crossings only, skips intermediate states |
| Native `loading="lazy"` | No script at all | Images and iframes only; distance not configurable |
| CSS scroll-driven animations | Runs on the compositor for visual effects | Visual only; no callback into script |

IntersectionObserver is the right default whenever you need a **decision** (load, log, pause)
rather than a **continuous value**. If you need to update something smoothly on every frame of
scrolling — a parallax offset or a progress bar — an observer is the wrong tool; use CSS
scroll-driven animations where available, or a passive scroll listener with
`requestAnimationFrame` (see [[b3-raf-scroll-sync]]).

It also does not tell you whether an element is **actually visible** to the eye. A target that
is inside the viewport but covered by another element, or has `opacity: 0`, still reports as
intersecting. Chromium has an experimental "IntersectionObserver v2" (`trackVisibility` and
`delay` options, with `entry.isVisible`) that accounts for occlusion, but it is not available in
other engines.

## Common mistakes

**Treating `intersectionRatio === threshold` as the trigger.** The ratio is whatever was measured
when the crossing was detected, so it is almost never exactly `0.5`. Use `>=` or check
`isIntersecting`.

**Ignoring the initial notification.** Every `observe()` produces one entry, which for elements
far down the page has `isIntersecting: false`. Code that runs "leave" logic for every entry with
`isIntersecting: false` will run it for things that never entered.

**Using `threshold: 1` on large elements.** An element taller than the viewport never reaches
100% and never fires.

**Forgetting to unobserve or disconnect.** Each kept target costs a little work per frame, and
the callback keeps references alive. Unobserve one-shot targets and disconnect on unmount.

**Expecting synchronous results.** Reading a "visible" flag right after `observe()` gives the old
value, because the callback runs as a later task.

**Using units rootMargin does not accept.** `rootMargin: '10vh'` throws; convert to a percentage
of the root (`'10%'` relative to the root's height for top and bottom).

## Interview perspective

**"Why is IntersectionObserver faster than a scroll handler?"** A strong answer names the
mechanism: the browser computes intersections during its rendering update, after layout has
already been done for the frame, so no extra layout is forced; it compares against thresholds
and only queues callbacks for crossings; and callbacks are batched into a task instead of running
on every scroll event.

**"Implement lazy loading."** Mention native `loading="lazy"` first, then give the observer
pattern with `data-src`, `rootMargin`, `unobserve`, reserved dimensions, and a fallback. Saying
you would not lazy-load the LCP image shows real-world judgement.

**"Your infinite scroll loads one page and stops on large monitors. Why?"** The sentinel never left
the viewport, so no crossing occurred. Re-observe after each load, or check whether the content
fills the root.

**Follow-up: "When would the callback fire twice for the same position?"** When several
thresholds are crossed in different frames, when the element moves back and forth across a
threshold, or after `unobserve` + `observe` resets its state.

## Practice

1. Write an observer that logs which `<h2>` heading is "current" as you scroll, where current
   means it has passed the upper 30% of the viewport. Decide the `rootMargin` before coding.
2. Extend the lazy image loader to lazy-load CSS background images stored in
   `data-bg`. What changes, and what stays the same?
3. Implement advert viewability: log `viewed` once an element has been at least 50% visible for
   one continuous second. Handle leaving the viewport before the second is up.
4. Add an `AbortController` to the infinite-scroll example so that calling `reset()` cancels any
   in-flight page load and starts again from page 1.

```quiz
Q: You observe an empty `<div>` sentinel (height 0) with the default options. It scrolls into the viewport. What does the entry contain?
- [ ] Nothing — zero-area elements are never reported
- [ ] `isIntersecting: false`, `intersectionRatio: 0`
- [x] `isIntersecting: true`, `intersectionRatio: 0`
- [ ] `isIntersecting: true`, `intersectionRatio: 1`
> A zero-area target can intersect the root even though there is no visible area to divide, so
> the ratio stays 0 while `isIntersecting` is true. This is exactly why code should test
> `isIntersecting`, not `intersectionRatio > 0`, for sentinel elements.
```

```quiz
Q: An element goes from 10% to 90% visible between two rendering updates. The observer has `threshold: [0.25, 0.5, 0.75]`. How many entries are delivered for that change?
- [ ] Three, one per threshold crossed
- [x] One, with an `intersectionRatio` near 0.9
- [ ] None, because no threshold was exactly hit
- [ ] Two, for the first and last threshold
> The browser checks once per rendering update and only compares the previous threshold index
> with the new one. Intermediate thresholds that were passed between checks are not reported
> individually.
```

```quiz
Q: Which `rootMargin` starts lazy-loading images 300 pixels before they scroll into the viewport vertically?
- [x] `'300px 0px'`
- [ ] `'-300px 0px'`
- [ ] `'0px 300px'`
- [ ] `threshold: 300`
> Positive margins grow the root rectangle; two values mean vertical then horizontal, as in CSS
> `margin`. Negative values shrink the root, and `'0px 300px'` would extend it sideways instead.
```

## Quick revision {#quick-revision}

- `new IntersectionObserver(callback, { root, rootMargin, threshold })`; `observe`,
  `unobserve`, `disconnect`, `takeRecords`.
- `root: null` = top-level viewport; an element root must contain the target.
- `rootMargin` uses CSS margin syntax in `px`/`%`; positive grows, negative shrinks; ignored for
  cross-origin targets.
- `threshold` (default `0`): reports when the threshold index changes; fast moves skip values;
  `1` never fires for elements taller than the root.
- Every `observe()` produces an initial notification.
- Intersections are computed in "update the rendering" after layout; callbacks run as a later
  **task**, batched, in no guaranteed order.
- `isIntersecting` can be `true` with ratio `0` for zero-area or edge-touching targets.
- Lazy loading: prefer native `loading="lazy"`; observer for custom resources, with `data-src`,
  `rootMargin`, `unobserve`, reserved dimensions; never lazy-load the LCP image.
- Infinite scroll: sentinel after the list, `loading` guard, re-arm with `unobserve`+`observe`
  when the page is not full, disconnect when no more data.

## Key takeaways {#key-takeaways}

- IntersectionObserver replaces scroll-time layout reads with intersection checks the browser
  performs after its own layout, delivering batched callbacks only when thresholds are crossed.
- `root`, `rootMargin` and `threshold` together define a rectangle and the crossings you care
  about; translate the product requirement into that geometry before coding.
- The callback is asynchronous, includes an initial notification, and may skip intermediate
  thresholds, so write it as "react to the current state" rather than "count events".
- For images and iframes, native `loading="lazy"` is the first choice; the observer pattern is for
  everything else and for control over timing.
- Infinite scroll needs a sentinel, a re-entrancy guard and a re-arm step, or it will double-load
  or stall.
- Always unobserve one-shot targets and disconnect observers when their owner goes away.
