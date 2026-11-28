---
summary: List virtualization renders only the rows the user can see, so a list of 10,000 items costs about as much as a list of 20. You will learn the arithmetic behind it, build a small virtualizer, use a library for real work, and compare it with pagination and infinite scrolling.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why long lists are slow even when every row is memoized
  - Compute the visible range, spacer heights and overscan for a fixed-height virtual list
  - Implement a minimal virtualized list in React and use TanStack Virtual for production cases
  - Handle variable row heights, stable keys, accessibility and find-in-page limits
  - Choose between virtualization, pagination and infinite scrolling for a product requirement
---

## Introduction

A log viewer receives 10,000 lines. Rendered as a plain `<ul>`, the page takes seconds to appear, scrolling stutters, and typing in the filter box freezes the tab. [[b4-memoization-perf|Memoization]] does not save it: even if no row re-renders, the browser still holds 10,000 `<li>` elements, and React still mounts all of them once. The cost is not React being slow — it is that the page contains far more DOM than any screen can show.

**List virtualization** (also called **windowing**) fixes this by rendering only the rows inside the visible viewport, plus a few extra, and replacing the rest with empty space of the right height. The scrollbar behaves as if all 10,000 rows exist, but only about 20 are in the DOM at any moment. As the user scrolls, rows leaving the viewport are removed and rows entering it are rendered.

This lesson teaches how virtualization works, how to build and use it, and two product alternatives that also limit how much is rendered: [[b4-pagination-rendering|pagination]] and [[b4-infinite-scrolling-rendering|infinite scrolling]].

## Before you start

- **Rendering lists and keys** — `map` over data with stable `key`s. See [[b4-rendering-lists]] and [[b4-keys]].
- **The performance model** — render, commit and browser layout costs. See [[b4-performance-model]].
- **Refs and effects** — reading a DOM element's `scrollTop`. See [[b4-refs]] and [[b4-useeffect]].
- **Scroll events** — how often they fire. See [[b3-scroll-events]].

## The intuition

Think of a train window. The landscape outside is hundreds of kilometres long, but the window only shows a few hundred metres at a time. Nobody builds the whole landscape in front of the window; it only has to look right through the glass. A virtual list is a window on your data: the scroll container is the glass, the full height of the list is the length of the track, and React paints only the stretch currently behind the glass.

## Why long lists are slow

Each rendered row costs in three places. React must create and reconcile its elements (render phase). The DOM must hold its nodes, each with styles to compute (commit and memory). The browser must lay out and paint it, and a change that shifts layout can force the browser to recompute positions for every row. Memoization addresses only the first cost, and only on updates — never on the first mount. With 10,000 rows of five DOM nodes each, the page holds 50,000 nodes; style recalculation and layout scale with that number. Virtualization addresses all three costs at once by keeping the row count proportional to the viewport, not the data.

## The arithmetic

For rows of fixed height the calculation is exact. Given:

- `scrollTop` — how many pixels the container is scrolled
- `viewportHeight` — the container's visible height
- `rowHeight` — every row's height
- `count` — total number of items
- `overscan` — extra rows to render above and below

the first visible row is `floor(scrollTop / rowHeight)`, the last visible row is `floor((scrollTop + viewportHeight - 1) / rowHeight)`, and the total scrollable height is `count * rowHeight`. **Overscan** extends the range by a few rows on each side so that fast scrolling does not briefly show blank space before React renders the next rows.

```js title="visibleRange.js"
function visibleRange({ scrollTop, viewportHeight, rowHeight, count, overscan }) {
  const first = Math.floor(scrollTop / rowHeight);
  const last = Math.min(count - 1, Math.floor((scrollTop + viewportHeight - 1) / rowHeight));
  return {
    start: Math.max(0, first - overscan),
    end: Math.min(count - 1, last + overscan),
    totalHeight: count * rowHeight,
  };
}

const base = { viewportHeight: 400, rowHeight: 40, count: 10_000, overscan: 3 };
for (const scrollTop of [0, 1000, 1020, 399_600]) {
  const r = visibleRange({ ...base, scrollTop });
  console.log(scrollTop, r, 'rows rendered:', r.end - r.start + 1);
}
```

```output
0 { start: 0, end: 12, totalHeight: 400000 } rows rendered: 13
1000 { start: 22, end: 37, totalHeight: 400000 } rows rendered: 16
1020 { start: 22, end: 38, totalHeight: 400000 } rows rendered: 17
399600 { start: 9987, end: 9999, totalHeight: 400000 } rows rendered: 13
```

At the top, rows 0–9 are visible and overscan adds three below. At `scrollTop` 1000, rows 25–34 are visible (row 25 starts at exactly 1000 px), and overscan adds 22–24 and 35–37. At 1020 the viewport straddles row boundaries, so a partly visible eleventh row appears. At the bottom, the range is clamped to the last index. In every case 13–17 rows are rendered out of 10,000.

## Building a minimal virtual list

The structure has three layers: an outer **scroll container** with a fixed height and `overflow: auto`; an inner **spacer** whose height is the full list height, which gives the scrollbar its correct size; and the **rendered rows**, positioned absolutely at `index * rowHeight` inside the spacer.

```jsx title="VirtualList.jsx"
import { useState } from 'react';

const ROW_HEIGHT = 32;
const VIEWPORT = 320;
const OVERSCAN = 4;
const items = Array.from({ length: 10_000 }, (_, i) => `Log line ${i}`);

function VirtualList({ items }) {
  const [scrollTop, setScrollTop] = useState(0);

  const first = Math.floor(scrollTop / ROW_HEIGHT);
  const last = Math.floor((scrollTop + VIEWPORT - 1) / ROW_HEIGHT);
  const start = Math.max(0, first - OVERSCAN);
  const end = Math.min(items.length - 1, last + OVERSCAN);

  const rows = [];
  for (let i = start; i <= end; i++) {
    rows.push(
      <div
        key={i}
        style={{ position: 'absolute', top: i * ROW_HEIGHT, height: ROW_HEIGHT, left: 0, right: 0 }}
      >
        {items[i]}
      </div>,
    );
  }

  return (
    <div
      style={{ height: VIEWPORT, overflowY: 'auto', border: '1px solid #999' }}
      onScroll={e => setScrollTop(e.currentTarget.scrollTop)}
    >
      <div style={{ height: items.length * ROW_HEIGHT, position: 'relative' }}>{rows}</div>
    </div>
  );
}

function App() {
  return <VirtualList items={items} />;
}
```

Scrolling fires `onScroll`, which stores the new `scrollTop`; the component re-renders and computes a new range. React reconciles by key: rows still in range keep their DOM nodes, rows that left the range are removed, new ones are added. Inspect the DOM while scrolling and you will see about eighteen row elements, never 10,000.

Two details matter. The key here is the index because the data never reorders; with real data, use the item's id so that inserting or filtering items does not attach the wrong state to a row ([[b4-keys]]). And setting state on every scroll event is acceptable because each render is tiny, but production libraries also avoid re-rendering when the range has not changed and position rows with `transform: translateY()`, which the browser can apply without relaying out other elements.

## Using a library

Real lists need variable heights, horizontal and grid layouts, window-level scrolling, scroll-to-index and resize handling. Use a maintained library rather than growing the minimal version. The two common choices are **TanStack Virtual** (`@tanstack/react-virtual`, headless: it computes positions and you render the markup) and **react-window** (ready-made list and grid components; version 2, released in 2025, renamed its components, so check which API a code base uses). The example uses TanStack Virtual version 3. It needs the npm package, so it is not runnable in this page's sandbox.

```tsx title="LogList.tsx"
import { useRef } from 'react';
import { useVirtualizer } from '@tanstack/react-virtual';

export function LogList({ lines }: { lines: { id: string; text: string }[] }) {
  const parentRef = useRef<HTMLDivElement>(null);
  const virtualizer = useVirtualizer({
    count: lines.length,
    getScrollElement: () => parentRef.current,
    estimateSize: () => 32,
    overscan: 5,
  });

  return (
    <div ref={parentRef} style={{ height: 400, overflowY: 'auto' }}>
      <div style={{ height: virtualizer.getTotalSize(), position: 'relative' }}>
        {virtualizer.getVirtualItems().map(row => (
          <div
            key={lines[row.index].id}
            data-index={row.index}
            ref={virtualizer.measureElement}
            style={{ position: 'absolute', top: 0, left: 0, width: '100%',
                     transform: `translateY(${row.start}px)` }}
          >
            {lines[row.index].text}
          </div>
        ))}
      </div>
    </div>
  );
}
```

The shape is the same as the hand-written version: `getTotalSize()` is the spacer height, `getVirtualItems()` is the visible range with each item's `start` offset, and `overscan` is the buffer. Passing `measureElement` as a ref makes the library measure each rendered row's real height and correct its positions, which is how it supports variable heights.

## Variable heights

With variable heights, `floor(scrollTop / rowHeight)` no longer works because row positions depend on the heights of all earlier rows. Libraries keep a list of **offsets**: each row's start position is the sum of the heights before it. Rows not yet rendered use an **estimated** height; once a row renders, its measured height replaces the estimate and later offsets shift. Finding the first visible row becomes a binary search over the offsets ([[a3-binary-search]]). Two consequences follow. A bad estimate makes the scrollbar thumb jump as real sizes arrive, so estimate close to the typical height. And content that changes height after rendering (images loading, text expanding) must be re-measured — TanStack Virtual does this with a `ResizeObserver` on measured elements.

## Costs and limits of virtualization

Virtualization removes DOM, so anything that relies on all rows being in the DOM breaks or needs extra work:

- **Find in page.** The browser's Ctrl+F searches only rendered text. Provide an in-app search for large virtual lists.
- **Accessibility.** Screen readers see only the rendered rows. Give the container a role (`list`, `grid` or `table`) and set `aria-rowcount` on the container and `aria-rowindex` (or `aria-setsize`/`aria-posinset` for list items) on rows so assistive technology knows the real size and position. Keyboard focus must not be lost when a focused row scrolls out of range.
- **Row state.** A row that scrolls out is unmounted, so local state such as an expanded flag is lost. Keep that state above the list, keyed by item id.
- **Scroll restoration and SSR.** Server rendering cannot know the user's viewport; render the first window and let the client take over. Returning to a list requires saving and restoring the scroll offset ([[b3-scroll-restoration]]).
- **Small lists.** For a few dozen rows the extra code and edge cases are not worth it. Consider virtualization when lists reach hundreds of complex rows or thousands of simple ones and measurement shows a problem.

A lighter alternative for moderate lists is the CSS property `content-visibility: auto`, which lets the browser skip rendering work for off-screen elements while keeping them in the DOM (so find-in-page still works). It reduces layout and paint cost but not DOM size or React's mount cost.

## Pagination {#b4-pagination-rendering}

**Pagination** splits a large collection into numbered pages and shows one page at a time, with controls to move between pages. As a rendering strategy it limits the DOM to one page's worth of items — 20, 50, 100 — so the cost is bounded just as with virtualization, but by product design rather than by scroll position. It is the oldest solution to "too many items" and still the right one for many interfaces.

Pagination usually works together with the server: the client requests one page at a time, so it also limits network transfer and database work. There are two common server styles. **Offset pagination** asks for `?page=3&pageSize=20` (the server skips 40 rows). It allows jumping to any page and showing "page 3 of 50", but it gets slower on deep pages because the database still walks past skipped rows, and items shift between pages if data is inserted while the user browses. **Cursor pagination** asks for "20 items after cursor X", where the cursor encodes the last item seen (an id or timestamp). It stays fast and stable under inserts, but cannot jump to an arbitrary page number.

A client-side paginated list in React is simple:

```jsx title="PaginatedList.jsx"
import { useState } from 'react';

const all = Array.from({ length: 95 }, (_, i) => `Order #${1000 + i}`);
const PAGE_SIZE = 20;

function App() {
  const [page, setPage] = useState(0);
  const pageCount = Math.ceil(all.length / PAGE_SIZE);
  const visible = all.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);

  return (
    <>
      <ul>{visible.map(o => <li key={o}>{o}</li>)}</ul>
      <button disabled={page === 0} onClick={() => setPage(p => p - 1)}>Previous</button>
      <span> Page {page + 1} of {pageCount} </span>
      <button disabled={page === pageCount - 1} onClick={() => setPage(p => p + 1)}>Next</button>
    </>
  );
}
```

With 95 items and a page size of 20 there are 5 pages; the last shows 15 items (`slice` stops at the end of the array). Only one page's elements exist at a time. In a real app, store the page in the URL (`?page=3`) so that back and forward navigation, bookmarks and shared links work, and reset scroll to the top of the list on page change.

Pagination suits tasks where users look for specific items, compare across visits or need to know where they are: search results, admin tables, order histories. Its costs are extra clicks and the break in flow between pages. When the data source is paged, a virtual list can also sit *inside* a page of 500 items when even one page is large.

## Infinite Scrolling {#b4-infinite-scrolling-rendering}

**Infinite scrolling** loads the next batch of items automatically as the user nears the end of the list, appending them so the list appears endless. It is the pattern of social feeds and image galleries. As a rendering strategy it controls *when data arrives*, not how much is in the DOM: on its own, every loaded item stays rendered, so after enough scrolling the page has the same problem as an unbounded list. Long-lived infinite feeds therefore combine it with virtualization.

The trigger is usually an [[b3-intersection-observer|`IntersectionObserver`]] watching a small **sentinel** element after the last item. When the sentinel comes within some distance of the viewport (the observer's `rootMargin`), the callback requests the next page. This is more efficient than listening to every scroll event and computing positions, because the browser does the intersection work. The example simulates a paged API with a timer.

```jsx title="InfiniteFeed.jsx"
import { useState, useEffect, useRef, useCallback } from 'react';

function fetchPage(cursor) {
  // Simulated API: 20 items per page, 5 pages in total.
  return new Promise(resolve =>
    setTimeout(() => {
      const items = Array.from({ length: 20 }, (_, i) => `Post ${cursor + i}`);
      resolve({ items, next: cursor + 20 < 100 ? cursor + 20 : null });
    }, 300),
  );
}

function App() {
  const [items, setItems] = useState([]);
  const [cursor, setCursor] = useState(0);
  const [loading, setLoading] = useState(false);
  const loadingRef = useRef(false);
  const sentinelRef = useRef(null);

  const loadMore = useCallback(async () => {
    if (loadingRef.current || cursor === null) return;
    loadingRef.current = true;
    setLoading(true);
    const page = await fetchPage(cursor);
    setItems(prev => [...prev, ...page.items]);
    setCursor(page.next);
    loadingRef.current = false;
    setLoading(false);
  }, [cursor]);

  useEffect(() => {
    const observer = new IntersectionObserver(
      entries => { if (entries[0].isIntersecting) loadMore(); },
      { rootMargin: '200px' },
    );
    if (sentinelRef.current) observer.observe(sentinelRef.current);
    return () => observer.disconnect();
  }, [loadMore]);

  return (
    <div>
      <ul>{items.map(p => <li key={p} style={{ height: 40 }}>{p}</li>)}</ul>
      {cursor !== null
        ? <div ref={sentinelRef}>{loading ? 'Loading…' : ''}</div>
        : <p>No more posts</p>}
    </div>
  );
}
```

Walk through it. On mount the effect observes the sentinel, which is visible because the list is empty, so `loadMore` runs and fetches posts 0–19. The appended items push the sentinel down. When the user scrolls within 200 px of it, the observer fires again and fetches the next page. `loadingRef` prevents duplicate requests if the observer fires twice before the first request finishes — a ref is used because the check must see the latest value immediately, not after a re-render. When the cursor becomes `null`, the sentinel is removed and "No more posts" is shown. The effect re-subscribes when `loadMore` changes (that is, when the cursor advances), so the callback always uses the current cursor. The order of observer callbacks depends on layout and timing, so the exact moment each page loads varies.

Production versions add error handling with a retry button, cancellation of requests when the component unmounts, and usually a data library (TanStack Query's `useInfiniteQuery`, for example) that handles cursors and caching.

Infinite scrolling has well-known product costs. Users cannot reach the page footer, cannot easily return to an item they saw earlier, and lose their place when navigating away and back unless the app restores both the loaded items and the scroll position. Keyboard and screen-reader users need a way to reach content after the feed. A common compromise is a "Load more" button, which keeps the appending behaviour but lets the user decide when to load.

## Choosing a strategy

| Need | Strategy |
|---|---|
| Thousands of items already on the client (logs, spreadsheet rows) | Virtualization |
| Users search, compare, bookmark positions; dataset on a server | Pagination |
| Continuous browsing feed, engagement over precise navigation | Infinite scrolling (+ virtualization when long) |
| Hundreds of moderate items, find-in-page matters | `content-visibility: auto` or plain rendering, measured |

## How it works internally

All three strategies bound the number of mounted fibers and DOM nodes. In a virtual list, each scroll update is a small React render: a handful of rows mount at one edge and unmount at the other, and keyed reconciliation keeps the rest. Because rows are absolutely positioned or transformed inside a fixed-height spacer, adding and removing them does not change the layout of their siblings, so the browser's layout work per frame stays small. The scroll itself is handled by the browser's compositor; React updates content slightly after the scroll position changes, which is why overscan exists — it hides the delay between the scroll and the next render.

## Common mistakes

- **Memoizing rows instead of virtualizing.** Memo does not reduce DOM size or first-mount cost.
- **Index keys with changing data.** Filtering or inserting attaches the wrong state to rows; key by item id.
- **Storing row state inside rows.** It disappears when the row scrolls out.
- **Infinite scroll without virtualization on long sessions.** The DOM grows without limit.
- **Duplicate page requests.** Guard with a loading flag or let a data library do it.
- **No scroll or page restoration.** Users lose their place on back navigation.

## Interview perspective

Questions range from "how would you render 100,000 rows?" to "design a news feed". A strong answer explains the window arithmetic, spacer and overscan; mentions variable heights via measurement and offset caching; names a library; and raises the trade-offs — accessibility, find-in-page, state loss. For feeds, combine infinite scrolling (IntersectionObserver sentinel, cursor pagination) with virtualization and discuss restoring position. [[b6-virtualization-sd]] and [[b6-infinite-scrolling]] cover the system-design versions.

```quiz
Q: A list of 20,000 rows has every row wrapped in `React.memo` with stable props, but the initial page load is still slow. Why?
- [ ] `memo` is broken for long lists
- [x] `memo` only skips re-renders; the first mount still creates all 20,000 rows and their DOM nodes
- [ ] The keys are wrong
- [ ] Shallow comparison of 20,000 props is the main cost
> Memoization needs a previous render to compare against, so it cannot help the first mount, and it never reduces the number of DOM nodes. Virtualization renders only the visible window, cutting both mount cost and DOM size.
```

```quiz
Q: Why does an infinite-scroll implementation use a sentinel element with `IntersectionObserver` rather than computing positions in a `scroll` handler?
- [ ] `scroll` events do not fire on lists
- [x] The browser computes intersections efficiently and calls back only when the sentinel nears the viewport, instead of running code on every scroll event
- [ ] `IntersectionObserver` loads the data automatically
- [ ] It removes the need for a loading guard
> `scroll` can fire many times per frame, and reading layout in each handler is expensive. The observer delivers a callback only when visibility changes. It does not fetch anything itself, and duplicate requests still need a guard.
```

## Practice

1. Add a `scrollToIndex(i)` button to `VirtualList.jsx` by setting the container's `scrollTop` through a ref.
2. Change `VirtualList.jsx` to key rows by an item id and filter items with an input; confirm only visible rows render.
3. Store `page` from `PaginatedList.jsx` in the URL query string so reload keeps the page.
4. Combine `InfiniteFeed.jsx` with a virtual list so that the DOM stays bounded after loading all 100 posts.

## Quick revision {#quick-revision}

- Virtualization: render visible rows + overscan; spacer of `count × rowHeight` keeps the scrollbar right.
- Fixed height: first = `floor(scrollTop / h)`, last = `floor((scrollTop + viewport − 1) / h)`, clamp, add overscan.
- Variable height: estimate, measure, cache offsets, binary search for first row; re-measure on resize.
- Libraries: TanStack Virtual (headless, v3 `useVirtualizer`), react-window (v2 renamed APIs).
- Limits: find-in-page, screen readers (`aria-rowcount`/`aria-rowindex`), lost row state, scroll restoration.
- Pagination: one page in DOM; offset (jump to page, slow deep, shifts) vs cursor (stable, no jumping); keep page in URL.
- Infinite scrolling: IntersectionObserver sentinel + `rootMargin`, loading guard, cursor; combine with virtualization for long feeds.
- `content-visibility: auto`: browser skips off-screen rendering but keeps DOM.

## Key takeaways {#key-takeaways}

- Long lists are slow because of DOM size and mount cost, which memoization cannot fix.
- Virtualization keeps rendered rows proportional to the viewport using simple arithmetic and a spacer.
- Use a library for variable heights, grids and resize handling.
- Removing off-screen DOM has costs: find-in-page, accessibility and row state need deliberate handling.
- Pagination bounds rendering by design and suits navigation-heavy tasks.
- Infinite scrolling controls when data loads; pair it with virtualization for long sessions.
