---
summary: A search box looks simple but combines timing, networking, caching, ranking and accessibility. You will learn how to send the right number of requests, never show results for an old query, design results, empty and no-results states, and make typeahead feel instant with caching and prefetching.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why a search box needs debouncing, cancellation and a stale-response guard, and implement all three
  - Trace a keystroke timeline and predict which requests are sent, aborted and rendered
  - Design result, loading, empty and no-results states, including highlighting and an accessible combobox
  - Implement a typeahead cache that reuses results across prefixes and choose sensible eviction and freshness rules
  - Decide when to prefetch and when client-side filtering beats server search
---

## Introduction

Type "react hooks" into a search box that calls the server on every keystroke and you send eleven requests, for "r", "re", "rea" and so on. Most of their answers are useless by the time they arrive. Worse, responses can arrive **out of order**: if the request for "rea" is slow and the one for "react" is fast, the screen can end up showing results for "rea" under a box that says "react". Multiply eleven requests by every user on every keystroke and the search backend carries a load several times larger than it needs.

**Search and autocomplete architecture** on the frontend is the design of everything between the keystroke and the rendered results: when to send a request, how to cancel or ignore outdated ones, how to cache and prefetch so results feel instant, how to present results and the states around them, and how to make it all usable by keyboard and screen reader. The ranking itself is mostly a backend concern; the client's job is to ask efficiently, show the right answer, and make the experience trustworthy.

This is one of the most frequent frontend system design interview questions ("Design an autocomplete" or "Design the search bar for an e-commerce site") because it touches timing, networking, caching, UX and accessibility in one small component.

## Before you start

- **Debounce and throttle** — delaying work until input pauses. See [[b1-debounce]] and [[b1-debounce-vs-throttle]].
- **Cancelling fetch** — `AbortController` and `AbortSignal`. See [[b3-abort-fetch]].
- **Race conditions in fetching** — see [[b3-race-conditions-fetch]].
- **The event loop and timers** — see [[b1-event-loop]].
- **API-layer design** — where cancellation and caching policies live. See [[b6-api-layer]].

## The intuition

Imagine asking a librarian for a book while you are still deciding the title. If you shout every partial word — "R!", "Re!", "Rea!" — the librarian runs off after each one and comes back with piles you do not want, in whatever order they happen to be found. A better protocol: wait until you pause before asking (debounce), call "never mind" when you change your mind (cancel), and if a pile arrives for a question you no longer care about, ignore it (stale guard). A smart librarian also remembers what they fetched recently (cache) and starts walking toward the shelf you are most likely to want next (prefetch).

The analogy is close but not exact: calling "never mind" to a server does not always stop the work. Aborting a `fetch` stops the browser from waiting for and processing the response, but the server may already be computing the result. That is why cancellation saves client work and bandwidth but is not a substitute for reducing how many requests are sent in the first place.

## The pipeline from keystroke to results

```mermaid title="One keystroke through the search pipeline"
flowchart LR
  K["keystroke"] --> N["normalise query"]
  N --> C{"in cache?"}
  C -- "yes" --> R["render"]
  C -- "no" --> D["debounce timer"]
  D --> A["abort previous request"]
  A --> F["fetch with signal"]
  F --> G{"still latest query?"}
  G -- "yes" --> S["store in cache"] --> R
  G -- "no" --> X["discard"]
```

Normalising first (trim, lowercase, collapse spaces) means "React", "react " and "react" share one cache entry and one request. The cache check happens *before* the debounce, so a query already answered (for example, when the user deletes a character) renders immediately. The remaining steps are the subject of the three sections below.

## Debounce, Cancel & Stale Responses {#b6-search-debounce}

Three separate techniques protect a search box, and each solves a different problem. **Debouncing** waits until the user pauses typing for a set time before sending a request, which reduces how many requests are sent. **Cancellation** aborts the previous in-flight request when a new one starts, which saves bandwidth and client work. A **stale-response guard** checks, when a response arrives, that it belongs to the latest query, which guarantees correctness. Teams often implement only one and assume it covers the others; it does not.

Debouncing alone cannot guarantee order: if the user pauses, types again and pauses again, two requests are in flight and the slower one may finish last. Cancellation alone does not reduce the number of requests sent, and some code paths (a cache layer, a library that ignores the signal) may not honour it. The stale guard alone still sends a request per keystroke. Together they give few requests, little wasted work and correct output.

The program below simulates a server whose latency varies by query and a user typing with pauses. Timers run in real time in Node; the output order follows from the delays chosen.

```js title="search-box.js"
const latency = { r: 300, re: 250, rea: 400, reac: 150, react: 100 };
function search(q, signal) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(`results for "${q}"`), latency[q]);
    signal.addEventListener('abort', () => {
      clearTimeout(t);
      reject(new DOMException('aborted', 'AbortError'));
    });
  });
}

function createSearchBox({ delay }) {
  let timer, controller, latestId = 0;
  return function onInput(q) {
    clearTimeout(timer);
    timer = setTimeout(async () => {
      controller?.abort(); // cancel the request for the previous query
      controller = new AbortController();
      const id = ++latestId;
      console.log(`fetch "${q}"`);
      try {
        const result = await search(q, controller.signal);
        if (id === latestId) console.log('render', result); // ignore stale responses
      } catch (e) {
        if (e.name !== 'AbortError') throw e;
        console.log(`aborted "${q}"`);
      }
    }, delay);
  };
}

const onInput = createSearchBox({ delay: 200 });
// Keystrokes at t = 0, 100, 200 ms; a pause; then two more at t = 450, 900 ms.
[['r', 0], ['re', 100], ['rea', 200], ['reac', 450], ['react', 900]]
  .forEach(([q, at]) => setTimeout(() => onInput(q), at));
```

```output
fetch "rea"
fetch "reac"
aborted "rea"
render results for "reac"
fetch "react"
render results for "react"
```

Trace the timeline:

| Time (ms) | Event | Effect |
|---|---|---|
| 0, 100 | "r", "re" typed | Each resets the 200 ms timer; nothing is sent |
| 200 | "rea" typed | Timer reset again |
| 400 | Timer fires | `fetch "rea"` (takes 400 ms, would finish at 800) |
| 450 | "reac" typed | Timer reset |
| 650 | Timer fires | Abort "rea"; `fetch "reac"` (finishes at 800) |
| 800 | "reac" responds | Its id is latest, so it renders |
| 900 → 1100 | "react" typed, timer fires | `fetch "react"`, renders at 1200 |

Five keystrokes produced three requests instead of five, and the slow "rea" request — which would have finished at the same moment as "reac" — never reached the screen. Delete the `controller?.abort()` line and "rea" would resolve at 800 ms but be dropped by the `id === latestId` check; delete both and whichever response arrives last wins.

### Choosing the numbers and the edges

A debounce delay of about **150–300 ms** is typical: shorter feels more responsive but sends more requests; longer feels laggy. Fast local or cached results can skip the debounce entirely. A **minimum query length** (often 2 characters) avoids requesting enormous, useless result sets for "a"; but for lists where a single character is meaningful (picking a country by its first letter) keep it at 1.

Pressing **Enter** should submit immediately, cancelling any pending debounce, because the user has explicitly asked. **Clearing** the box should cancel pending work and show the initial state, not results for the last query. With IME composition (Chinese, Japanese and Korean input methods), a word is assembled over several keystrokes; wait for `compositionend` before searching, or users get requests for half-built characters. Abort errors are expected events, not failures: filter out `AbortError` so they do not show error messages or reach error tracking.

In React, the same logic lives in an effect keyed on the debounced query, with the abort in the effect's cleanup. Libraries like TanStack Query key requests by query string, pass an `AbortSignal` to your fetcher and only show data for the current key, which covers cancellation and the stale guard; you still add the debounce. React's `useDeferredValue` is different: it defers *rendering* of a slow results list so typing stays responsive, but it does not reduce network requests ([[b4-tanstack-query]]).

Server-side, a **rate limit** protects the backend from clients that ignore all of this; the client should treat 429 as "back off" and keep showing the previous results rather than an error.

## Ranking, Empty States & No-Results {#b6-search-ranking-ux}

Once the right response arrives, the client must present it so users can find what they meant. This covers three things: how results are **ordered and shown** (ranking signals, grouping, highlighting), what appears **before and during** a search (empty and loading states), and what happens when **nothing matches**. Ranking is computed mostly on the server, but the frontend decides how ranking is surfaced and owns every state around the results.

### Ranking and presentation

Search engines score results by relevance. Classic text relevance (TF-IDF or its successor BM25) rewards documents where the query terms are frequent but rare across the collection. Product search layers on business signals — popularity, availability, the user's history — and typo tolerance through fuzzy matching. For autocomplete specifically, **prefix matches** on the start of a word usually rank above matches in the middle, and popular completions above rare ones: typing "ip" should offer "iphone" before "zip code".

The frontend's part is to make the ranking legible. **Highlight the matched portion** of each suggestion so users see why it appeared; do it by splitting the text into matched and unmatched segments and rendering each as text (a `<mark>` around the match), never by inserting HTML built from the query string, which turns a search box into an XSS hole ([[b3-xss]]). **Group** heterogeneous results ("Products", "Categories", "Help articles") with headings, and cap each group so one type does not crowd out the rest. Show recent searches for the current user and popular searches before typing. Keep the result list stable while the user is moving through it with the keyboard: if fresher results arrive while an item is highlighted, update without shifting the highlight to a different item.

### The states around the results

A search UI has more states than "results":

| State | When | What to show |
|---|---|---|
| Initial | Box focused, nothing typed | Recent searches, popular queries, shortcuts |
| Too short | Below minimum length | Nothing, or a hint |
| Loading (first) | No results yet for this query | Skeleton or spinner after a short delay (about 200 ms) |
| Loading (refining) | Previous results on screen | Keep previous results, subtle indicator |
| Results | Matches found | Ranked list, highlighted matches, count if cheap |
| No results | Query valid, nothing matches | Explanation and a way forward |
| Error | Request failed (not aborted) | Message, retry, keep previous results if shown |
| Offline | No network | Say so; offer cached or recent results |

Two details make these states feel right. Delaying the spinner by about 200 ms avoids a flash for fast responses. And keeping the **previous results** visible while refining (with reduced opacity or a small indicator) prevents the list from blinking empty on every keystroke.

A **no-results** page is a dead end unless it offers a next step. Echo the query exactly ("No results for 'iphnoe'") so users can spot their own typo. Offer a **spelling suggestion** if the server provides one ("Did you mean iphone?"), or apply it automatically with a clear "Showing results for iphone — search instead for iphnoe" link. Suggest **relaxing filters** when filters caused the empty set ("No results in Electronics under $50 — remove price filter"), which often matters more than spelling. Show popular items or categories as a fallback. Log zero-result queries (without personal data) — they tell the product team what users want and the search team which synonyms are missing.

### Accessibility: the combobox pattern

An autocomplete is a **combobox** in WAI-ARIA terms: an input that controls a popup `listbox`. The input has `role="combobox"`, `aria-expanded`, `aria-controls` pointing to the list, and `aria-autocomplete="list"`. Focus stays in the input; Arrow Down and Arrow Up move a *virtual* highlight, communicated with `aria-activedescendant` set to the id of the highlighted `role="option"`. Enter selects, Escape closes the popup (and a second Escape clears the input). Announce result counts through a polite live region ("8 suggestions available") so screen-reader users know results appeared, and avoid announcing on every keystroke while typing. Mouse hover and keyboard highlight must stay in sync. These requirements come from the WAI-ARIA Authoring Practices combobox pattern; actual screen-reader behaviour varies and was not tested for this lesson.

## Prefetch & Typeahead Caching {#b6-search-prefetch}

**Typeahead caching** stores results for queries already answered so repeating or refining a query can be served without a network request. **Prefetching** requests results the user is likely to need before they ask. Both exist to make autocomplete feel instant: research on response times (Nielsen's often-cited thresholds) puts the limit for feeling instantaneous at about 100 ms, which a network round trip on mobile rarely meets.

### Caching on the client

Users backspace, retype and revisit queries constantly, so even a small in-memory cache has a high hit rate. Key entries by the normalised query *plus* everything else that changes the answer: filters, locale, and the user's permission scope if results differ by user. Bound the cache with **least-recently-used (LRU) eviction**, which a JavaScript `Map` implements neatly because it preserves insertion order.

A further trick exploits the shape of autocomplete. If the server returns *all* matches for "re" (a **complete** result, not truncated by a limit), then the matches for "rea" are a subset that can be computed on the client by filtering. The server must say whether a result is complete; a top-10 list for "re" does not contain the top 10 for "rea".

```js title="typeahead-cache.js"
class LruCache {
  constructor(max) { this.max = max; this.map = new Map(); }
  get(k) {
    if (!this.map.has(k)) return undefined;
    const v = this.map.get(k);
    this.map.delete(k); this.map.set(k, v); // move to most-recent
    return v;
  }
  set(k, v) {
    this.map.delete(k); this.map.set(k, v);
    if (this.map.size > this.max) this.map.delete(this.map.keys().next().value);
  }
}

const cache = new LruCache(50);
let networkCalls = 0;
const catalog = ['react', 'react native', 'redux', 'remix', 'rust', 'ruby'];
function fetchSuggestions(q) {
  networkCalls++;
  // The server returns every match here; it flags truncated results with `complete`.
  return { items: catalog.filter((s) => s.startsWith(q)), complete: true };
}
function suggestions(raw) {
  const q = raw.trim().toLowerCase();
  const hit = cache.get(q);
  if (hit) return { ...hit, source: 'cache' };
  // A complete result for a shorter prefix already contains every answer.
  for (let i = q.length - 1; i > 0; i--) {
    const parent = cache.get(q.slice(0, i));
    if (parent?.complete) {
      const derived = { items: parent.items.filter((s) => s.startsWith(q)), complete: true };
      cache.set(q, derived);
      return { ...derived, source: `derived from "${q.slice(0, i)}"` };
    }
  }
  const fresh = fetchSuggestions(q);
  cache.set(q, fresh);
  return { ...fresh, source: 'network' };
}
for (const q of ['r', 're', 'Rea', 'rea', 'ru']) {
  const r = suggestions(q);
  console.log(q.padEnd(4), r.source.padEnd(18), r.items.join(', '));
}
console.log('network calls:', networkCalls);
```

```output
r    network            react, react native, redux, remix, rust, ruby
re   derived from "r"   react, react native, redux, remix
Rea  derived from "re"  react, react native
rea  cache              react, react native
ru   derived from "r"   rust, ruby
network calls: 1
```

Five queries cost one network call. "Rea" normalises to "rea", which is derived from the cached "re"; the later lowercase "rea" is then a direct hit. `get` re-inserts the key so recently used entries survive eviction; `set` evicts the oldest key, which is the first in the `Map`'s iteration order. With truncated results (`complete: false`) the prefix loop skips them and the code falls through to the network.

Freshness matters for some data more than others. Suggestions for a static catalogue can live for the whole session; inventory or prices go stale in minutes. Give entries a time-to-live, or use stale-while-revalidate: show the cached result immediately and refresh it in the background. Above the in-memory cache, HTTP caching helps too: making suggestion endpoints `GET` requests with `Cache-Control: public, max-age=300` lets the browser and a CDN serve popular prefixes without reaching the origin ([[b3-http-caching]]). Never let shared caches store results that depend on the user; mark those `private`. On logout, clear user-scoped search caches and recent searches.

### Prefetching and client-side search

Prefetch when a cheap signal predicts a likely request. Focusing the search box can warm the connection (a `preconnect` hint to the search host) and fetch "popular searches" for the initial state. Hovering or arrowing onto a suggestion for a moment can prefetch its results page, so selecting it navigates instantly. The cost is wasted bandwidth and server load for predictions that miss, so prefetch small payloads, only on strong signals, and skip it when the user has asked for reduced data (the `Save-Data` request header or `navigator.connection.saveData`, where supported). See [[b3-prefetch]].

For small, mostly static datasets — a few thousand commands in a command palette, a country list, a documentation index — **client-side search** beats any network: download the index once (compressed, perhaps a few hundred kilobytes), cache it, and search locally with a fuzzy-matching library or a precomputed prefix index. Every keystroke is answered in a millisecond and it works offline. The limits are the size of the download, keeping the index fresh, and data the user should not see in full; above tens of thousands of items or with per-user permissions, server search is the right choice. Large services combine both: a small local index of recent and popular items for instant results, merged with server results as they arrive. See [[d10-autocomplete-cache-shard]] for the backend side of autocomplete at scale.

## In real systems

Production search boxes are built from these parts: a normalise-then-cache layer, a debounce around 200 ms, `AbortController` passed through the API layer, and a query library guarding against stale responses. Suggestion endpoints are `GET`s cached at the CDN for popular prefixes; full results pages are server-rendered or fetched with the query in the URL (`/search?q=react&page=2`) so they can be shared, bookmarked and indexed. Analytics record query, result count, clicked position and time to click — the inputs to ranking improvements — while stripping personal data. Accessible combobox components (from design systems or headless libraries) handle the ARIA details, which are easy to get subtly wrong by hand.

## Trade-offs and alternatives

Longer debounces save server load at the cost of perceived speed; caching and prefix derivation recover that speed. Aggressive prefetching makes the UI feel instant but spends bandwidth on misses, which matters on metered mobile data. Client-side search eliminates latency but costs download size and freshness. Showing results as you type is right for suggestions, but for expensive full searches (large result pages with facets) many products search only on Enter, which is simpler and cheaper.

## Common mistakes

- **Debouncing and assuming order is safe.** Two requests can still overlap after a pause; add cancellation and a stale guard.
- **Showing `AbortError` as an error.** Aborts are expected; ignore them.
- **Not normalising queries.** "React" and "react " become separate cache entries and requests.
- **Building highlight HTML from the query.** Render text segments with `<mark>`; never inject HTML.
- **Blanking the list on every keystroke.** Keep previous results while refining.
- **A dead-end no-results page.** Echo the query, suggest corrections and filter relaxation.
- **Deriving prefix results from truncated lists.** Only complete results can be filtered client-side.
- **Moving focus into the suggestion list.** Keep focus in the input and use `aria-activedescendant`.

## Interview perspective

For "Design an autocomplete", strong candidates start with requirements (data size, freshness, personalisation, latency target), then walk the pipeline: normalise, cache check, debounce, abort, stale guard, render. They quantify ("200 ms debounce cuts requests per query from about 8 to 2"), cover every UI state, describe the combobox keyboard model, and discuss caching with prefix derivation and CDN caching for popular prefixes. Follow-ups: How do you handle out-of-order responses? (abort plus request id.) What if the dataset is 5,000 items? (client-side search.) How would you personalise without breaking CDN caching? (cache the generic part publicly, fetch personal suggestions separately.) A trap is claiming that debounce alone prevents race conditions.

## Practice

1. Modify the search-box simulation so Enter submits immediately and cancels any pending debounce. Add an Enter at 300 ms and predict the new output.
2. Add a time-to-live to `LruCache` so entries older than 60 seconds are treated as misses.
3. Write a `highlight(text, query)` function that returns an array of `{ text, match }` segments, case-insensitively, and render it in React without `dangerouslySetInnerHTML`.
4. Design the no-results state for a travel site searching hotels in a city with date and price filters.

```quiz
Q: A search box debounces input by 250 ms but does nothing else. Results for an older query sometimes appear. Why?
- [ ] The debounce delay is too short
- [x] After a pause two requests can be in flight, and the slower, older one can finish last and overwrite the newer results
- [ ] Browsers reorder fetch responses deliberately
- [ ] Debouncing causes requests to be sent twice
> Debouncing reduces the number of requests but cannot control response order. Aborting the previous
> request and checking that a response belongs to the latest query fixes it.
```

```quiz
Q: When can autocomplete results for "rea" be computed on the client from cached results for "re"?
- [ ] Always, because "rea" starts with "re"
- [ ] Never; each query must go to the server
- [x] Only when the cached "re" result contained every match rather than a truncated top-N list
- [ ] Only when the user is offline
> Filtering a complete list for the longer prefix gives exactly the right answer. A top-10 list for
> "re" can omit items that would be in the top 10 for "rea", so truncated results need a request.
```

```quiz
Q: In an accessible autocomplete, where should keyboard focus be while the user arrows through suggestions?
- [x] On the input, with `aria-activedescendant` pointing to the highlighted option
- [ ] On each option in turn, moved with `focus()`
- [ ] On the list container
- [ ] Nowhere; suggestions should be mouse-only
> The combobox pattern keeps focus in the input so the user can keep typing; the highlighted
> option is communicated to assistive technology through `aria-activedescendant`.
```

## Quick revision {#quick-revision}

- Pipeline: normalise → cache check → debounce → abort previous → fetch with signal → stale guard → cache → render.
- Debounce (150–300 ms) reduces requests; abort saves work; request id guard guarantees correctness. Use all three.
- Enter submits immediately; clear cancels; wait for `compositionend` with IMEs; ignore `AbortError`; back off on 429.
- Ranking: server-side relevance (BM25, popularity, fuzziness); client highlights matches safely with `<mark>` text segments, groups results, keeps highlight stable.
- States: initial, too short, first load (delayed spinner), refining (keep previous), results, no results, error, offline.
- No results: echo query, spelling suggestion, relax filters, popular fallback, log zero-result queries.
- Combobox: `role="combobox"`, `aria-expanded`, `aria-controls`, `aria-activedescendant`, focus stays in input, Escape closes, polite count announcements.
- Cache: key by normalised query + filters + locale + scope; LRU via `Map`; derive from complete shorter-prefix results; TTL or stale-while-revalidate; CDN `GET` caching for public suggestions; clear on logout.
- Prefetch on strong signals, respect Save-Data; client-side search for small static datasets.

## Key takeaways {#key-takeaways}

- Debouncing, cancellation and stale-response guards solve different problems; a correct search box needs all three.
- Normalising queries before caching turns many keystrokes into a few requests.
- The states around the results — loading, empty, no results, error — matter as much as the results themselves.
- Highlight matches by rendering text segments, never by injecting HTML built from the query.
- Prefix-derived caching, CDN caching and selective prefetching make typeahead feel instant without overloading the backend.
- Follow the combobox pattern so keyboard and screen-reader users can use the search box.
