---
summary: Pagination shows a large ordered collection in bounded pieces. You will learn how to choose between numbered pages, load-more and infinite scrolling, why cursor pagination stays correct when data changes, and how windowing lets the browser display tens of thousands of rows without slowing down.
difficulty: intermediate
minutes: 50
objectives:
  - Choose between numbered pages, load-more and infinite scroll for a given product and justify the choice
  - Explain with an example why offset pagination duplicates or skips rows under concurrent writes and how cursors fix it
  - Implement infinite scrolling with IntersectionObserver, request deduplication and an accessible fallback
  - Calculate which rows a virtualized list renders and explain how it keeps the scrollbar correct
  - Preserve page or scroll position across navigation using the URL and cached pages
---

## Introduction

An admin table has 2 million users. A social feed has no end at all. Neither can be sent to the browser in one response: the payload would take seconds to download, the JSON would take seconds to parse, and rendering 2 million table rows would freeze the tab and exhaust memory. **Pagination** is the general answer: show a bounded, navigable piece of an ordered collection, and fetch more only when the user asks for it.

There are really three decisions hidden in "add pagination", and confusing them is the source of most bugs:

1. **The UI pattern** — numbered pages, a "Load more" button, or infinite scrolling.
2. **The API contract** — offset or cursor, what is returned with each page, what happens when data changes. The full contract design is in [[b6-pagination-contracts]]; this lesson covers what the client needs from it.
3. **Rendering** — how many DOM nodes exist at once. Even after fetching in pages, a list that has accumulated 5,000 rows needs **windowing** to stay fast.

This lesson takes them in that order, then puts them together for two classic interview cases: an admin table and an infinite feed.

## Before you start

- **Fetch and cancellation** — see [[b3-fetch]] and [[b3-abort-controller]].
- **The rendering pipeline** — why DOM size affects layout and paint cost. See [[b3-critical-rendering-path]] and [[b3-layout]].
- **Server-state caching** — see [[b4-tanstack-query]].
- **Rendering lists in React** — keys and re-rendering. See [[b4-pagination-rendering]].

## The intuition

Think of a library catalogue. A numbered-page catalogue lets you say "the answer is on page 37" to a colleague — but if the librarian adds books while you read, everything after the insertion shifts and page 37 now starts with a different book. A bookmark works differently: "continue after *Moby-Dick*" stays correct however many books are added before it, but you cannot jump to "page 37" with a bookmark. That is the offset-versus-cursor trade-off in one picture.

Windowing is a different idea: a reading room with only twenty desks. The catalogue may list a million books, but only the ones on desks are physically present; as you move along, books are swapped onto and off the desks. The analogy breaks in one place — the browser must also fake the *size* of the whole catalogue so the scrollbar behaves as though all million were present.

## Choosing the UI pattern

| Pattern | Good for | Weak at |
|---|---|---|
| Numbered pages | Tables, search results, admin tools: users jump, compare and share positions | Browsing flow; total counts can be expensive |
| Load more button | Product listings, comments: continuous browsing with user control | Jumping far ahead |
| Infinite scroll | Feeds and discovery, where content has no natural end | Reaching the footer, finding an item again, keyboard and screen-reader use |

Numbered pages make position part of the URL: `/users?page=3&sort=name&role=admin`. That gives shareable links, working Back/Forward buttons and refresh that lands in the same place — which is why tables and search results almost always use them. Infinite scrolling optimises for continuous consumption but makes "where was I?" hard. "Load more" is the pragmatic middle: continuous like a feed, but the user stays in control and the footer is reachable.

Whatever the pattern, the page state (page or cursor, sort, filters) must be one coherent query. When the user changes a filter or sort, the client resets to the first page and discards cached later pages, because a page 4 or a cursor computed for the old filter means nothing for the new one. While typing into a filter box, cancel the previous request or ignore its response so a slow, outdated result cannot overwrite the latest one ([[b3-race-conditions-fetch]]).

## Cursor vs Offset Pagination {#b6-cursor-vs-offset}

There are two ways a client can ask for "the next piece" of a list. **Offset pagination** asks by position: "skip 20 items, give me the next 20" (`?offset=20&limit=20`, or `?page=2`). **Cursor pagination** asks by bookmark: "give me 20 items after this one" (`?after=<cursor>&limit=20`), where the cursor is an opaque string the server returned with the previous page, encoding the sort key of its last item. The difference matters because real lists change while users read them.

Here is the failure in miniature. A feed shows the newest posts first, three per page. The user loads page 1, and someone publishes a new post before the user loads page 2:

```js title="offset-drift.js"
// Newest first. Each page holds 3 posts.
let posts = ['p9', 'p8', 'p7', 'p6', 'p5', 'p4', 'p3'];
const byOffset = (offset, limit) => posts.slice(offset, offset + limit);
const byCursor = (after, limit) => {
  const start = after ? posts.indexOf(after) + 1 : 0;
  return posts.slice(start, start + limit);
};

const offsetPage1 = byOffset(0, 3);
const cursorPage1 = byCursor(null, 3);
posts = ['p10', ...posts]; // someone publishes while the user reads page 1
console.log('offset :', offsetPage1, byOffset(3, 3));
console.log('cursor :', cursorPage1, byCursor(cursorPage1.at(-1), 3));
```

```output
offset : [ 'p9', 'p8', 'p7' ] [ 'p7', 'p6', 'p5' ]
cursor : [ 'p9', 'p8', 'p7' ] [ 'p6', 'p5', 'p4' ]
```

With offsets, `p7` appears twice: the insertion pushed every item one position down, so "skip 3" now lands on `p7` again. A deletion has the opposite effect, silently skipping an item the user never sees. With a cursor, page 2 is "everything after `p7`", which the insertion did not change. (The demo finds the cursor position with `indexOf`; a real server turns the cursor into an indexed condition such as `WHERE (created_at, id) < ($1, $2)`.)

The second difference is cost. `LIMIT 20 OFFSET 100000` makes the database produce and throw away 100,000 rows before returning 20, so deep pages get progressively slower. A cursor's seek condition uses an index to jump straight to the bookmark, so page 5,000 costs the same as page 1.

Offsets still have real strengths. They allow **random access** — "go to page 37" and "last page" — and they pair naturally with totals ("1–20 of 4,312"). For a small or rarely changing table, especially an internal admin tool sorted by name, those features matter more than drift. Cursors cannot jump; you can only walk forward (or backward, if the API supports `before`), and totals are typically omitted because `COUNT(*)` over a large filtered set is itself expensive.

| | Offset / page number | Cursor |
|---|---|---|
| Jump to page N, show "page X of Y" | Yes | No (forward/back only) |
| Stable under inserts/deletes | No: duplicates and skips | Yes |
| Cost of deep pages | Grows with offset | Constant with an index |
| URL shareability | `?page=37` is meaningful | Cursor URLs work but are opaque and may expire |
| Typical use | Admin tables, search results | Feeds, timelines, large or fast-changing data |

Hybrid designs are common. Search engines show page numbers but cap depth (few people go beyond page 10, and the backend refuses offsets past some limit). Some admin tables use cursors internally but show "Next / Previous" instead of numbers. For a "page X of Y" UI over a huge table, an estimated or capped total ("10,000+") avoids the expensive exact count. Whichever you choose, the cursor sort must include a unique tie-breaker, as explained in [[b6-pagination-contracts]].

On the client, offset state is usually `{ page, pageSize }` in the URL. Cursor state is a list of loaded pages, each with the cursor needed for the next one; for numbered-style navigation over cursors, keep a stack of previous cursors so "Previous" can go back.

## Infinite Scrolling {#b6-infinite-scrolling}

**Infinite scrolling** loads the next page automatically as the user nears the end of what is already shown, so the list appears continuous. It suits exploratory feeds — social timelines, image galleries, recommendations — where users browse rather than look for a specific item. Done naively it causes duplicate items, bursts of requests, an unreachable footer, lost scroll position and content that keyboard users cannot reach, so the design is mostly about controlling those failure modes.

### Detecting the end with IntersectionObserver

Place an empty **sentinel** element after the last item, and ask the browser to report when it comes near the viewport. `IntersectionObserver` ([[b3-intersection-observer]]) does this without listening to every scroll event, and its `rootMargin` lets you start loading before the user actually reaches the bottom:

```jsx title="Feed.jsx"
function Feed() {
  const { items, hasMore, status, loadMore } = useFeed(); // cursor-based, see below
  const sentinelRef = useRef(null);

  useEffect(() => {
    const el = sentinelRef.current;
    if (!el || !hasMore) return;
    const observer = new IntersectionObserver(
      ([entry]) => { if (entry.isIntersecting) loadMore(); },
      { rootMargin: '0px 0px 800px 0px' }, // start ~800px before the end
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [hasMore, loadMore]);

  return (
    <section aria-label="Feed">
      <div role="feed" aria-busy={status === 'loading'}>
        {items.map((post) => <article key={post.id}>{post.text}</article>)}
      </div>
      <div ref={sentinelRef} />
      {status === 'error' && <button onClick={loadMore}>Retry loading posts</button>}
      {hasMore && status === 'idle' && <button onClick={loadMore}>Load more</button>}
      {!hasMore && <p>You are all caught up.</p>}
    </section>
  );
}
```

This fragment assumes an app-defined `useFeed` hook, so it is not runnable as shown. A few things are deliberate. The `rootMargin` of 800 px means the next page is requested while the user still has roughly a screen of content left, hiding latency. The observer is disconnected when the component unmounts or `hasMore` becomes false, so it cannot keep firing. `loadMore` must ignore calls while a request is already in flight — the sentinel may intersect repeatedly while a page is loading, and without that guard you get a **request storm** of duplicate fetches for the same cursor. Errors stop auto-loading and show an explicit retry, rather than retrying on every intersection.

### Merging pages safely

Even with guards, the same item can arrive twice: a retried request, a page boundary that shifted, or a real-time insertion. Store items by id and keep an ordered id list, skipping ids already present:

```js title="merge-pages.js"
function mergePage(state, page) {
  const seen = new Set(state.ids);
  const fresh = page.items.filter((item) => !seen.has(item.id));
  return {
    ids: [...state.ids, ...fresh.map((i) => i.id)],
    byId: { ...state.byId, ...Object.fromEntries(page.items.map((i) => [i.id, i])) },
    cursor: page.nextCursor,
    hasMore: page.nextCursor !== null,
  };
}
let state = { ids: [], byId: {}, cursor: null, hasMore: true };
state = mergePage(state, { items: [{ id: 'a' }, { id: 'b' }], nextCursor: 'c1' });
// The same page arrives twice (a retry), then an overlapping page.
state = mergePage(state, { items: [{ id: 'a' }, { id: 'b' }], nextCursor: 'c1' });
state = mergePage(state, { items: [{ id: 'b' }, { id: 'c' }], nextCursor: null });
console.log(state.ids, state.cursor, state.hasMore);
```

```output
[ 'a', 'b', 'c' ] null false
```

Three pages arrived, six items in total, but each id appears once. Updated copies still replace older versions in `byId`, so a post whose like count changed shows the new count. `hasMore` comes from the server's cursor, not from "the page was full", because a full page does not prove more items exist. Libraries such as TanStack Query's `useInfiniteQuery` manage the page list and cursors for you; deduplication across pages is still your job.

### Memory, position and accessibility

A feed scrolled for twenty minutes may hold thousands of items. Combine infinite loading with windowing (next section) so only nearby items are in the DOM, and cap retained pages in long sessions by dropping far-away pages and re-fetching them if the user scrolls back.

Returning to the feed after opening a post must restore the user's place. Keep loaded pages in the query cache rather than in component state that dies on navigation, and restore the scroll position, or better, remember an **anchor item** (the id at the top of the viewport) and scroll it back into view, which survives items above it changing height. New items arriving at the top should not push content down while the user reads; show a "5 new posts" button instead.

Accessibility needs real attention. Infinite scroll makes the footer effectively unreachable, so move important footer links elsewhere or stop auto-loading after a few pages and switch to a button. Keyboard and screen-reader users must be able to load more without scrolling — the visible "Load more" button above does that. The WAI-ARIA `feed` role with `article` children and `aria-busy` while loading lets assistive technology understand the structure; announce newly loaded content politely rather than moving focus. Behaviour of specific screen readers with `role="feed"` varies and was not tested for this lesson.

## Windowing & Virtualization {#b6-virtualization-sd}

**Windowing**, also called **virtualization**, renders only the list items currently visible (plus a small buffer) instead of every item, while making the scroll container behave as if all items were present. It solves a rendering problem, not a network one: once a table has 10,000 rows in memory, creating 10,000 rows of DOM costs memory and makes every style recalculation, layout and React re-render slower. Pagination limits what you fetch; windowing limits what you *draw*.

The mechanism is arithmetic. If every row is 40 px high and the viewport is 600 px, at most 16 rows can be visible. Given the current `scrollTop`, the first visible index is `floor(scrollTop / rowHeight)`. Add some **overscan** rows on each side so quick scrolling does not reveal blank space before React renders:

```js title="visible-range.js"
function visibleRange({ scrollTop, viewportHeight, rowHeight, count, overscan }) {
  const first = Math.floor(scrollTop / rowHeight);
  const last = Math.ceil((scrollTop + viewportHeight) / rowHeight) - 1;
  const start = Math.max(0, first - overscan);
  const end = Math.min(count - 1, last + overscan);
  return { start, end, rendered: end - start + 1,
    offsetY: start * rowHeight, totalHeight: count * rowHeight };
}
console.log(visibleRange({ scrollTop: 0, viewportHeight: 600, rowHeight: 40,
  count: 10000, overscan: 5 }));
console.log(visibleRange({ scrollTop: 123456, viewportHeight: 600, rowHeight: 40,
  count: 10000, overscan: 5 }));
```

```output
{ start: 0, end: 19, rendered: 20, offsetY: 0, totalHeight: 400000 }
{
  start: 3081,
  end: 3106,
  rendered: 26,
  offsetY: 123240,
  totalHeight: 400000
}
```

At the top, 15 rows are visible and 5 overscan rows follow, so 20 are rendered (no rows exist above index 0). Deep in the list, rows 3086–3101 are visible and 5 overscan rows on each side give 26 rendered rows out of 10,000. The DOM structure is an outer scroll container, an inner element with `height: totalHeight` (400,000 px) so the scrollbar's size and position match the full list, and the rendered rows positioned at `offsetY` with `transform: translateY(...)`. On each scroll event (throttled to animation frames) the range is recomputed and React renders the new slice.

Variable-height rows complicate this. Libraries such as TanStack Virtual and react-window estimate heights, measure rows after they render (often with `ResizeObserver`), and correct offsets as measurements arrive; the scrollbar may jump slightly while estimates are refined. Images without reserved dimensions make this worse, so give media an `aspect-ratio` or fixed size.

Windowing has real costs. **Find in page** (Ctrl+F) cannot find rows that are not in the DOM. Screen readers see only rendered rows, so set `aria-rowcount` and `aria-rowindex` on grids, or `aria-setsize` and `aria-posinset` on list items, to communicate the true size and position. Focus is lost if the focused row scrolls out of the window and unmounts, so keyboard navigation must keep the focused row rendered. Printing shows only the window. For lists of a few hundred simple rows, the CSS property `content-visibility: auto` is a lighter alternative: the browser skips rendering work for off-screen elements while keeping them in the DOM, so find-in-page and accessibility keep working. As a rule of thumb, measure first — virtualize when a list reaches the low thousands of rows or when profiling shows long tasks during scroll. See [[b4-virtualization]] for React-specific implementation.

## Worked design: admin table and infinite feed

**Admin users table.** Requirements: filter by role and status, sort by name or creation date, jump between pages, share a link with a colleague. Use numbered pages with offset pagination capped at a reasonable depth, or cursor pagination with Next/Previous if the table is large and frequently written. Encode `page`, `sort` and filters in the URL so refresh and sharing work. Debounce the search filter, cancel stale requests, and reset to page 1 on any filter change. Keep the previous page visible with a subtle loading indicator while the next one loads, rather than flashing an empty table. Show an estimated total if exact counts are slow.

**Infinite feed.** Requirements: endless browsing, new items arriving, smooth on mid-range phones. Use cursor pagination (`GET /feed?cursor=…&limit=30`), an IntersectionObserver sentinel with an 800 px margin, an in-flight guard, deduplication by id, windowing once more than a few hundred items are loaded, a "Load more" fallback button, anchor-based scroll restoration from the query cache, and a "new posts" pill instead of inserting above the reader.

## Common mistakes

- **Offset pagination on a live feed.** Inserts cause duplicates, deletes cause skips. Use cursors.
- **Keeping the page or cursor when filters change.** Reset to the first page.
- **No in-flight guard on the sentinel.** One scroll fires several identical requests.
- **Deriving `hasMore` from page fullness.** Use the server's `hasNextPage` or next cursor.
- **Array-index keys in an appended or windowed list.** React reuses the wrong DOM and state; key by stable id.
- **Infinite scroll with no button.** Keyboard users and users who need the footer are stuck.
- **Virtualizing without size information for assistive technology,** or virtualizing a 50-row list that never needed it.

## Interview perspective

"Design an infinite-scrolling feed" and "Design a large data table" are staples of frontend system design interviews. Strong answers separate the three layers (UI pattern, API contract, rendering), choose cursors with a reason (stability under writes, constant cost), quantify ("30 items per page, about 5 KB each, prefetch one page ahead, render about 25 rows"), and cover failure: retry button on errors, dedupe, stale responses ignored. Follow-ups include restoring scroll position after Back, handling new items at the top, accessibility of infinite scroll, and why virtualization breaks find-in-page. A trap is answering "use react-window" without explaining what it does.

## Practice

1. Add a `before` cursor to the offset-drift example and implement "Previous page" for cursor navigation.
2. Make `loadMore` in a feed hook ignore calls while a request is in flight, and write a test showing three rapid calls cause one fetch.
3. Change `visibleRange` to support a header row that never scrolls. What changes in `offsetY`?
4. For a 50,000-row audit log viewed by compliance staff, choose the pagination pattern and say whether to virtualize. Justify each choice.

```quiz
Q: A user reads page 1 of a newest-first feed using offset pagination. Two posts are published, then they load page 2. What happens?
- [ ] Page 2 contains the two new posts
- [x] The last two posts of page 1 appear again at the top of page 2
- [ ] Two posts are skipped
- [ ] Nothing changes because offsets are stable
> Inserting at the top shifts every existing item down two positions, so "skip 20" lands two items
> earlier than before. Deletions cause skips instead. A cursor asks for items after a specific one
> and is unaffected.
```

```quiz
Q: Why does an IntersectionObserver-based infinite scroll still need an in-flight guard?
- [ ] IntersectionObserver fires on every pixel scrolled
- [x] The sentinel can report intersection again before the current page arrives, triggering duplicate requests for the same cursor
- [ ] Browsers limit pages to one IntersectionObserver
- [ ] Without it the observer never fires
> The observer reports changes in visibility, and layout shifts or re-observing can report the
> sentinel as intersecting again while a request is pending. Ignoring calls during a request
> prevents a request storm.
```

```quiz
Q: What does a virtualized list use to keep the scrollbar the right size?
- [ ] It renders invisible copies of every row
- [x] An inner element whose height equals the total height of all rows, with visible rows positioned at their offset
- [ ] It sets `overflow: hidden` and draws a custom scrollbar
- [ ] It loads every row and hides most of them with `display: none`
> The spacer makes the scroll container as tall as the full list, so scroll position maps to a row
> index; only rows in the window plus overscan are mounted and translated into place.
```

## Quick revision {#quick-revision}

- Three layers: UI pattern (pages, load more, infinite), API contract (offset, cursor), rendering (windowing).
- Numbered pages: URL state, jumping, sharing. Infinite scroll: feeds; hurts footer, findability and accessibility. Load more: middle ground.
- Offset: random access and totals; drifts under writes (duplicates on insert, skips on delete); deep pages slow.
- Cursor: bookmark after last item; stable and constant-cost; no jumps; needs unique tie-breaker.
- Reset to first page on filter or sort change; cancel or ignore stale responses.
- Infinite scroll: IntersectionObserver sentinel with `rootMargin`, in-flight guard, dedupe by id, `hasMore` from server, retry button, Load more fallback, anchor-based restoration, "new posts" pill.
- Windowing: render `floor(scrollTop / rowHeight)` ± overscan; spacer of `count × rowHeight`; measure variable heights; costs find-in-page, focus and AT size (use `aria-rowcount` or `aria-setsize`); `content-visibility: auto` for medium lists.

## Key takeaways {#key-takeaways}

- Pagination is three separate decisions; name each one before choosing tools.
- Cursors are correct for changing data because a bookmark does not move when items are inserted.
- Offsets earn their place where users need page numbers and the data is small or stable.
- Infinite scroll needs guards, deduplication and a manual fallback to be reliable and accessible.
- Windowing keeps the DOM small regardless of how much data is loaded, at the cost of find-in-page and extra accessibility work.
