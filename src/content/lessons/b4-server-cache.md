---
summary: A server cache is a client-side store of data that belongs to the server, keyed by the request that produced it. You will learn how deduplication, caching, staleness, revalidation, optimistic updates and infinite queries work, and why together they replace hand-written fetching in most React apps.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a server cache stores, how entries are keyed and why it outlives components
  - Implement request deduplication and stale-while-revalidate in a small cache
  - Choose freshness and garbage-collection times for different kinds of data
  - Design an optimistic update with snapshot, rollback and revalidation
  - Trace how an infinite query stores pages and computes the next page parameter
---

## Introduction

In [[b4-data-fetching]] you saw that fetching inside each component's effect leads to duplicate requests, spinners on every back-navigation and races. All of those come from one design decision: the data lives in component state, so it is born and dies with the component, and no two components can share it.

A **server cache** removes that decision. It is a store, living outside any component for as long as the app runs, that holds copies of server data indexed by the request that produced them. Components no longer own data; they *subscribe* to an entry in the cache. If the entry exists, they render it immediately. If it is missing or old, the cache fetches it — once, no matter how many components asked.

The word "cache" undersells it. A browser HTTP cache ([[b3-http-caching]]) only stores responses. A server cache in a React app also tracks whether each entry is still trustworthy, refreshes entries in the background, tells subscribed components to re-render, lets you change entries before the server confirms, and assembles paginated lists. These responsibilities are the nested concepts of this lesson. Libraries such as TanStack Query and SWR implement them ([[b4-query-libraries]]); here you learn the mechanisms so the libraries stop being magic.

## Before you start

- **Effect-based fetching and its pitfalls** — the problems this lesson solves. See [[b4-data-fetching]].
- **Server versus client state** — why server data needs different handling. See [[b4-server-vs-client-state]].
- **Promises** — the cache shares promises between callers. See [[b1-promises]] and [[b1-promise-all]].
- **HTTP caching basics** help with comparison but are not required. See [[b3-http-caching]].

## The intuition

Think of a newsroom's shared wire feed instead of each reporter phoning the source. When one reporter needs today's exchange rate, the desk calls the bank once and pins the figure on the board with a timestamp. Other reporters read the board. If the figure is a few minutes old they still use it, but the desk quietly calls again for an update. If someone makes a change that affects the figure, the desk crosses it out and calls again. That board is a server cache: **shared, timestamped, refreshed in the background and invalidated when you know it is wrong**.

Where the analogy stops: a server cache cannot know the server's data changed unless it asks again or is told. It is always a copy, and the design question is how stale a copy you are willing to show.

## The shape of a cache entry

Everything in this lesson is easier with a concrete picture. A server cache is essentially a map from a **key** to an **entry**:

- The **key** identifies the request: typically an array like `['user', 42]` or `['todos', { status: 'done', page: 2 }]`, serialised deterministically so that equal requests produce equal keys. TanStack Query calls this a `queryKey`; SWR uses the key string or array you pass.
- The **entry** holds the latest `data`, the latest `error`, `dataUpdatedAt` (when data last arrived), the in-flight promise if a fetch is running, and the set of components currently observing it.

A key must contain **every input the fetch depends on**. If the fetch uses `userId` and the key is just `['user']`, every user shares one entry and you show the wrong person. This is the cache equivalent of an effect's dependency array.

## Request Deduplication {#b4-request-deduplication}

**Request deduplication** means that when several callers ask for the same data at the same time, only one network request is made and all callers receive its result. Without it, a page with an avatar in the header, a name in the sidebar and a profile form would request `/api/me` three times on load.

The mechanism is simple once you remember that a promise can be awaited by any number of callers. The cache stores the **in-flight promise** on the entry. The first caller creates it; later callers see that a promise already exists and return the same one instead of starting another fetch. When it settles, the cache records the data and clears the promise.

The following program implements a tiny cache with deduplication and stale-while-revalidate (explained under [[#b4-stale-data]]):

```js title="mini-cache.js"
let networkCalls = 0;
function fetchUser(id) {
  networkCalls++;
  return new Promise((r) => setTimeout(() => r({ id, name: `User ${id}` }), 50));
}

const cache = new Map(); // key -> { data, updatedAt, promise }
const STALE_MS = 1000;

function getQuery(key, fn, now = Date.now()) {
  let entry = cache.get(key);
  if (!entry) { entry = { data: undefined, updatedAt: 0, promise: null }; cache.set(key, entry); }
  const stale = now - entry.updatedAt > STALE_MS;
  if (stale && !entry.promise) {
    // Deduplication: one in-flight promise is shared by every caller.
    entry.promise = fn().then((data) => {
      entry.data = data; entry.updatedAt = Date.now(); entry.promise = null;
      return data;
    });
  }
  // Stale-while-revalidate: hand back cached data now if we have any.
  return entry.data !== undefined ? Promise.resolve(entry.data) : entry.promise;
}

async function main() {
  const [a, b, c] = await Promise.all([
    getQuery('user:1', () => fetchUser(1)),
    getQuery('user:1', () => fetchUser(1)),
    getQuery('user:1', () => fetchUser(1)),
  ]);
  console.log(a.name, b === c, 'network calls:', networkCalls);

  await getQuery('user:1', () => fetchUser(1)); // fresh: served from cache
  console.log('after fresh read, network calls:', networkCalls);

  // Pretend 2 seconds have passed: data is stale.
  const d = await getQuery('user:1', () => fetchUser(1), Date.now() + 2000);
  console.log('stale read returned', d.name, 'immediately; network calls:', networkCalls);
}
main();
```

```output
User 1 true network calls: 1
after fresh read, network calls: 1
stale read returned User 1 immediately; network calls: 2
```

Three simultaneous reads produced one network call, and all three received the *same object* (`b === c` is `true`). That shared identity matters in React: components that receive the same reference can skip work in memoised children.

Libraries differ in *how long* they deduplicate. TanStack Query deduplicates while a request for that key is in flight, and additionally will not refetch at all while data is fresh (see `staleTime` below). SWR deduplicates requests for the same key within a time window, `dedupingInterval`, which defaults to 2 seconds. Either way, deduplication is per key, which is another reason keys must be precise: `['user', 1]` and `['user', '1']` are different keys and will both fetch.

Deduplication does not merge *different* requests. Fetching ten users by id still makes ten requests; combining them into one batch request (as GraphQL DataLoader does on servers) is a separate technique called **batching**.

## Caching {#b4-data-caching}

**Caching**, in a server-state layer, means keeping the result of a request after the components that used it have gone, so that the next time any component needs the same key, data can be shown instantly instead of after a round trip. It is what makes "back" navigation feel immediate: the list you left is still in memory.

A cache needs answers to two questions: **how long is an entry trustworthy**, and **how long is it kept at all**. These are separate, and confusing them is the most common misconfiguration.

- **Freshness** (TanStack Query: `staleTime`) is how long after arrival data is considered up to date. While fresh, reading the entry never triggers a fetch.
- **Retention** (TanStack Query: `gcTime`, called `cacheTime` before v5) is how long an entry with *no* subscribed components stays in memory before it is garbage-collected. Default: 5 minutes.

An entry therefore moves through a lifecycle:

```mermaid title="Lifecycle of a cache entry"
stateDiagram-v2
  [*] --> Fetching: first subscriber
  Fetching --> Fresh: data arrives
  Fresh --> Stale: staleTime elapses
  Stale --> Fetching: trigger (mount, focus, reconnect, invalidate)
  Fresh --> Inactive: last subscriber unmounts
  Stale --> Inactive: last subscriber unmounts
  Inactive --> Fresh: resubscribed (data shown at once)
  Inactive --> [*]: gcTime elapses
```

Choosing these values is a product decision about each kind of data:

| Data | Reasonable freshness | Why |
|---|---|---|
| Country list, feature flags | Hours or `Infinity` | Rarely changes |
| User profile | 1–5 minutes | Changes occasionally, mostly by this user |
| Notifications, prices | 0–30 seconds | Changes often; staleness is visible |
| Bank balance before a transfer | 0, and refetch explicitly | Must be authoritative at the moment of use |

TanStack Query's default `staleTime` is `0`: everything is stale the moment it arrives, so it is shown from cache *and* refetched in the background on the next trigger. That default favours correctness over request count; raising it is the usual first tuning step.

Caching also brings two risks. First, **memory**: every distinct key is an entry, so caching per-keystroke search results creates many entries — `gcTime` cleans up the inactive ones. Second, **data leaking across users**: when someone logs out, the cache still holds their data. Clear it on logout (`queryClient.clear()` in TanStack Query) or include the user id in keys, especially if `staleTime` is long.

Seeding the cache is a powerful companion technique. When a list response already contains each item, you can write each item into its detail key, or read it with `initialData`/`placeholderData`, so opening a detail page shows content immediately. **Prefetching** — starting a fetch on hover or in a route loader — fills the cache before the component even mounts.

## Stale Data {#b4-stale-data}

**Stale data** is cached data that may no longer match the server. It is not wrong data; it is data whose correctness is no longer guaranteed because time has passed. Every client-side copy of server data becomes stale eventually, the moment someone else can change the original.

The key insight of modern server caches is that **stale data is usually better than no data**. Showing a two-minute-old list immediately and refreshing it a moment later beats showing a spinner for 400 ms. This strategy is called **stale-while-revalidate (SWR)**, a name borrowed from the HTTP `Cache-Control: stale-while-revalidate` directive (RFC 5861): serve the stale copy now, revalidate in the background, then update the screen if the new data differs. The SWR library is named after it.

In the mini cache above, the last read happened when data was stale. It returned `User 1` immediately *and* started a second network call. A component using it would render the cached name at once and re-render when the refreshed value arrived — the user sees no spinner.

Staleness is a status, not an action. Becoming stale does not by itself trigger a refetch; it makes the entry *eligible* for one at the next trigger (see [[#b4-revalidation]]). A tab left open overnight with stale data sends no requests until something happens — the window regains focus, a component mounts, the network reconnects or a polling interval fires.

When is stale data unacceptable? When an action depends on it. Showing a stale stock count in a catalogue is fine; deciding whether checkout may proceed from a stale stock count is not — the server must validate at the time of the action. A good rule: **use cached data for display; let the server be authoritative for decisions.** Also, indicate staleness where it matters: "Updated 3 minutes ago", or a subtle refresh indicator driven by the library's "is fetching" flag.

Two misconceptions recur in interviews. "No loading spinner means the data is fresh" is false — stale data renders without a spinner by design. And "setting `staleTime: Infinity` means the data never updates" is only half true: explicit invalidation and `refetch()` still refetch it; only *automatic* staleness-based refetching stops.

## Revalidation {#b4-revalidation}

**Revalidation** is the act of re-fetching a cache entry to check whether it still matches the server, and replacing it if not. Caching decides what to keep; revalidation decides when to ask again. Good revalidation is what keeps a cached app feeling live without hammering the server.

Revalidation is driven by **triggers**. The common ones, with TanStack Query v5 option names and defaults (SWR has close equivalents such as `revalidateOnFocus`):

| Trigger | Option | Default | Why it exists |
|---|---|---|---|
| A component subscribes to a stale entry | `refetchOnMount` | `true` | Arriving on a screen is a good moment to check |
| The browser window or tab regains focus | `refetchOnWindowFocus` | `true` | The user may have changed data elsewhere |
| The network reconnects | `refetchOnReconnect` | `true` | Requests may have failed while offline |
| A timer fires | `refetchInterval` | off | Dashboards and live counts |
| Code says the data is wrong | `invalidateQueries` | — | After a mutation |
| User asks | `refetch()` | — | Pull-to-refresh, retry buttons |

The first three only fire for **stale** entries, which is why `staleTime` is the main lever for request volume. The last two ignore staleness.

**Invalidation** deserves special attention because it is how mutations keep the cache honest. After you create a todo, the cached `['todos']` list is known to be out of date. Calling `queryClient.invalidateQueries({ queryKey: ['todos'] })` marks every entry whose key *starts with* `['todos']` as stale and immediately refetches the ones currently on screen; inactive ones refetch when next used. Prefix matching is why hierarchical keys (`['todos']`, `['todos', 'list', filters]`, `['todos', 'detail', id]`) are recommended: one call invalidates the whole family.

```tsx title="invalidate-after-mutation.tsx"
const queryClient = useQueryClient();
const createTodo = useMutation({
  mutationFn: (title: string) => api.post('/todos', { title }),
  onSuccess: () => {
    // The list is now outdated; mark it stale and refetch what is on screen.
    return queryClient.invalidateQueries({ queryKey: ['todos'] });
  },
});
```

Returning the promise from `onSuccess` keeps the mutation in its pending state until the refetch finishes, so a "Saving…" label does not disappear before the list updates.

An alternative to invalidation is **writing the server's response directly into the cache** (`queryClient.setQueryData(['todos', 'detail', id], updated)`), which saves a request when the mutation returns the new entity. Many apps do both: write the detail directly and invalidate lists, because the server may have reordered or filtered them.

Revalidation also has costs. Focus refetching on a page with twenty queries fires twenty requests whenever a user alt-tabs back. Retries on failure (TanStack Query retries failed queries three times with exponential backoff by default in the browser) can multiply load during an outage. Tune `staleTime` per query, disable focus refetching for expensive endpoints, and consider push-based updates (WebSockets or server-sent events) that call `invalidateQueries` when the server announces a change.

## Optimistic Updates {#b4-optimistic-updates}

An **optimistic update** changes the UI as if a mutation has already succeeded, *before* the server responds, and undoes the change if the server reports failure. Ticking a checkbox, liking a post or reordering a list feels instant, because the user does not wait a network round trip to see the result of their own action.

The pattern always has the same four steps:

1. **Snapshot** the current cached value so you can restore it.
2. **Apply** the expected change to the cache immediately.
3. **Send** the mutation. On error, **roll back** to the snapshot and tell the user.
4. **Revalidate** afterwards in either case, so the cache ends up matching the server exactly.

This program shows the success path and the rollback path:

```js title="optimistic.js"
let todos = [{ id: 1, title: 'Write lesson', done: false }];
const render = (label) =>
  console.log(label.padEnd(10), todos.map((t) => `${t.title}:${t.done}`).join(', '));

function saveOnServer(todo, shouldFail) {
  return new Promise((resolve, reject) =>
    setTimeout(() => (shouldFail ? reject(new Error('500')) : resolve(todo)), 100));
}

async function toggle(id, shouldFail) {
  const snapshot = todos;                       // 1. remember the old state
  todos = todos.map((t) => (t.id === id ? { ...t, done: !t.done } : t));
  render('optimistic');                         // 2. show the change at once
  try {
    await saveOnServer(todos.find((t) => t.id === id), shouldFail);
    render('confirmed');
  } catch (err) {
    todos = snapshot;                           // 3. roll back on failure
    render('rolled back');
    console.log('error:', err.message);
  }
}

(async () => {
  await toggle(1, false);
  await toggle(1, true);
})();
```

```output
optimistic Write lesson:true
confirmed  Write lesson:true
optimistic Write lesson:false
rolled back Write lesson:true
error: 500
```

The snapshot is cheap because the update is immutable: `todos.map` creates a new array, so the old array is still intact and can be restored by reference.

In TanStack Query v5 the same steps map onto mutation callbacks:

```tsx title="optimistic-toggle.tsx"
useMutation({
  mutationFn: (todo: Todo) => api.patch(`/todos/${todo.id}`, { done: !todo.done }),
  onMutate: async (todo) => {
    // Stop in-flight refetches from overwriting the optimistic value.
    await queryClient.cancelQueries({ queryKey: ['todos'] });
    const previous = queryClient.getQueryData<Todo[]>(['todos']);
    queryClient.setQueryData<Todo[]>(['todos'], (old = []) =>
      old.map((t) => (t.id === todo.id ? { ...t, done: !t.done } : t)));
    return { previous };                       // becomes `context` below
  },
  onError: (_err, _todo, context) => {
    queryClient.setQueryData(['todos'], context?.previous);
  },
  onSettled: () => queryClient.invalidateQueries({ queryKey: ['todos'] }),
});
```

The `cancelQueries` call prevents a subtle race: a background refetch that started before the click could finish after the optimistic write and replace it with old server data, making the checkbox flicker back. TanStack Query v5 also offers a lighter variant: render the mutation's `variables` while `isPending` instead of writing to the cache, which needs no rollback because nothing was changed.

React 19 adds `useOptimistic` for the same idea at component level: it shows a temporary value while an async action (a transition) runs and automatically reverts to the real state when the action finishes. See [[b4-async-actions]].

Optimism is a bet. Use it when the action almost always succeeds and is easily reversible — toggles, likes, renames. Avoid it when failure is common or consequential, such as payments or anything where the server computes the result (an order total with tax), because showing a number the server later contradicts erodes trust. Always surface failures; a silent rollback looks like the app ignored the click.

## Infinite Queries {#b4-infinite-queries}

An **infinite query** is a cache entry that holds a *growing list of pages* of a paginated resource, used for "load more" buttons and infinite scroll feeds. Instead of one key per page, the whole feed is one entry whose data is `{ pages, pageParams }`, and the cache knows how to fetch the next page from the last one.

The reason for a special structure is that a normal query replaces its data on each fetch. A feed needs to *append*, remember which pages it has, and refetch them consistently. The program below implements the core with cursor-based pagination:

```js title="infinite.js"
const all = Array.from({ length: 7 }, (_, i) => `item-${i + 1}`);

// Server: cursor-based pages of 3 items.
async function fetchPage(cursor = 0) {
  const items = all.slice(cursor, cursor + 3);
  const nextCursor = cursor + 3 < all.length ? cursor + 3 : null;
  return { items, nextCursor };
}

// Client cache entry for one infinite query: a list of pages.
const entry = { pages: [], pageParams: [] };
const getNextPageParam = (last) => last.nextCursor;

async function fetchNextPage() {
  const last = entry.pages.at(-1);
  const param = last ? getNextPageParam(last) : 0;
  if (param === null) return false;       // hasNextPage === false
  entry.pages.push(await fetchPage(param));
  entry.pageParams.push(param);
  return true;
}

(async () => {
  while (await fetchNextPage()) {
    const flat = entry.pages.flatMap((p) => p.items);
    console.log(`pages=${entry.pages.length} params=${entry.pageParams} ->`, flat.join(' '));
  }
  console.log('hasNextPage:', getNextPageParam(entry.pages.at(-1)) !== null);
})();
```

```output
pages=1 params=0 -> item-1 item-2 item-3
pages=2 params=0,3 -> item-1 item-2 item-3 item-4 item-5 item-6
pages=3 params=0,3,6 -> item-1 item-2 item-3 item-4 item-5 item-6 item-7
hasNextPage: false
```

The pieces match TanStack Query's `useInfiniteQuery` almost exactly. `initialPageParam` (required in v5) is the first cursor, `0` here. `getNextPageParam(lastPage, allPages)` derives the next cursor from the last page and returns `null` or `undefined` when there are no more pages, which makes `hasNextPage` false. The component flattens `data.pages` for rendering and calls `fetchNextPage()` from a button or an `IntersectionObserver` watching a sentinel element near the bottom of the list. SWR provides `useSWRInfinite` with a `getKey(pageIndex, previousPageData)` function that plays the same role.

**Cursor versus offset pagination** matters here. With offset pagination (`?offset=20&limit=10`), inserting a new item at the top shifts every later item, so page 3 repeats an item you already saw. Cursor pagination (`?after=item_123`) asks for "items after this one", which stays correct as the list changes. Prefer cursors for feeds.

**Refetching an infinite query** refetches its pages *sequentially from the first*, recomputing each cursor from the fresh previous page, because cursors from old data may no longer be valid. A feed with 40 loaded pages therefore makes 40 requests on revalidation; `maxPages` (v5) caps how many pages are kept, and a long `staleTime` avoids frequent refetches.

Infinite lists also grow the DOM. Thousands of rendered rows slow scrolling and memory long before the cache becomes a problem; pair infinite queries with list virtualisation, which renders only the visible rows.

## How it works internally

A query library combines the pieces into an **observer pattern**. The `QueryClient` owns a `QueryCache` of entries. Each `useQuery` call creates an observer that subscribes to one entry (through `useSyncExternalStore`-style subscription) and re-renders its component when the entry's state changes. Triggers — mount, focus, reconnect, interval, invalidation — ask the entry to fetch if stale; the entry deduplicates by keeping a single in-flight promise; when it resolves, all observers are notified. When the last observer unsubscribes, a `gcTime` timer starts; if no one resubscribes before it fires, the entry is deleted. Optimistic updates and infinite queries are just particular ways of writing to an entry's `data`.

Because data in the cache is replaced with new objects only when it actually changes (TanStack Query performs "structural sharing", reusing unchanged parts of the previous data), components holding references to unchanged sub-objects do not need to re-render.

## In real systems

A typical production setup creates one `QueryClient` at the root, sets a sensible default `staleTime` (often 30–60 seconds), organises keys with a key-factory module (`todoKeys.detail(id)`), invalidates after each mutation, prefetches in route loaders, clears the cache on logout and uses the library's devtools to inspect entries. Server-rendered apps fetch on the server, serialise ("dehydrate") the cache into the HTML and "hydrate" it on the client so the first render has data. Frameworks like Next.js add their own server-side data cache and revalidation (see [[b4-next-cache-revalidation]]), which is a different layer from the client cache described here.

## Trade-offs and alternatives

A server cache trades **freshness for speed** and **simplicity of components for a new layer to understand**. Its benefits — instant navigation, fewer requests, uniform loading states — are large for any app with shared or revisited data. Its costs are the extra dependency, the mental model of stale versus fresh, and new classes of bug: stale data after a missed invalidation, leaked data after logout, and request storms from overly eager revalidation.

Alternatives include a normalised client store (Redux with RTK Query, Apollo Client's normalised cache for GraphQL), which stores each entity once and updates every view of it automatically at the cost of more configuration; server-side rendering with Server Components, which reduces how much server data the client needs to cache at all; and plain effect fetching for tiny apps.

## Common mistakes

- **Incomplete query keys.** Leaving a filter out of the key shows the wrong data for other filters. Every fetch input goes into the key.
- **Confusing `staleTime` and `gcTime`.** Raising `gcTime` does not reduce refetching; raising `staleTime` does.
- **Mutating without invalidating.** The server changed but the cache did not; the user sees old data until something else triggers a refetch.
- **Optimistic updates without cancelling refetches.** A late background response overwrites the optimistic value and the UI flickers.
- **Not clearing the cache on logout.** The next user briefly sees the previous user's data.
- **Offset pagination for live feeds.** Items repeat or disappear between pages.

## Interview perspective

Expect questions such as "What is stale-while-revalidate?", "How would you avoid fetching the same data twice?" and "How do optimistic updates work and what happens on failure?" Strong answers use the vocabulary precisely: the key is the cache identity, freshness and retention are different timers, stale data is shown and revalidated rather than discarded, invalidation is how mutations keep the cache correct, and optimistic updates need a snapshot, a rollback and a final revalidation. A good follow-up to raise yourself: the race between a background refetch and an optimistic write, and how cancelling queries solves it.

```quiz
Q: Three components mount at once and each requests key `['user', 1]`. With deduplication, what happens?
- [ ] Three requests are sent, and the last response wins
- [x] One request is sent and all three components receive its result
- [ ] The first component gets data and the other two show an error
- [ ] Three requests are sent but only one response is parsed
> The cache stores the in-flight promise on the entry. The first caller creates it; the others find it and await the same promise. One network call serves every subscriber of that key.
```

```quiz
Q: In TanStack Query, data has `staleTime: 60_000` and `gcTime: 300_000`. The only component using it unmounts. What happens after 2 minutes if it remounts?
- [ ] Data is gone; a spinner shows while it refetches
- [x] Cached data renders immediately and a background refetch runs because it is stale
- [ ] Cached data renders and no refetch happens until 5 minutes pass
- [ ] The query errors because the entry was garbage-collected
> The entry is kept for 5 minutes after the last observer leaves (`gcTime`), so it still exists at 2 minutes. Its data became stale after 1 minute (`staleTime`), so mounting shows it and triggers a background revalidation.
```

```quiz
Q: Why does a robust optimistic update call `cancelQueries` before writing to the cache?
- [ ] To stop the mutation request from being sent twice
- [ ] Because `setQueryData` throws while a query is fetching
- [x] So an in-flight refetch with old server data cannot overwrite the optimistic value
- [ ] To clear the snapshot needed for rollback
> A background refetch started before the click returns pre-mutation data. If it lands after the optimistic write, the UI reverts briefly. Cancelling in-flight queries for that key avoids the race; the final invalidation fetches the true state.
```

## Practice

1. Extend the mini cache with `invalidate(key)` that marks an entry stale and refetches it only if it has subscribers. Add a subscriber count.
2. Add a `gcTime`: when the subscriber count drops to zero, start a timer that deletes the entry; cancel the timer on resubscribe.
3. Modify the optimistic example so two toggles in quick succession, the first of which fails, end in the correct state. What should the rollback restore?
4. Change the infinite example to offset pagination, insert an item at the front between page fetches, and observe the duplicate.

## Quick revision {#quick-revision}

- Server cache: map from key (every fetch input) to entry (data, error, updatedAt, in-flight promise, observers); outlives components.
- Deduplication: share the in-flight promise per key; SWR also dedupes within `dedupingInterval` (2 s default).
- Freshness (`staleTime`, default 0) controls automatic refetching; retention (`gcTime`, default 5 min) controls memory.
- Stale-while-revalidate: show stale data instantly, refetch in background, update if changed. No spinner does not mean fresh.
- Revalidation triggers: mount, window focus, reconnect (only when stale), interval, `invalidateQueries` (prefix match), `refetch()`.
- Optimistic update: cancel refetches, snapshot, apply, roll back on error, invalidate on settle. Avoid for payments or server-computed results.
- Infinite query: `{ pages, pageParams }`, `initialPageParam`, `getNextPageParam` returning `null`/`undefined` ends; prefer cursors; refetch is sequential.
- Clear the cache on logout; use display data from cache, server for decisions.

## Key takeaways {#key-takeaways}

- A server cache gives server data its own lifetime, keyed by request, so components subscribe instead of owning data.
- Deduplication shares one promise per key, making simultaneous reads cost a single request.
- Freshness and retention are separate settings; tuning `staleTime` per kind of data is the main control over request volume.
- Stale data is shown, not discarded, and revalidated at sensible triggers; mutations keep it honest through invalidation.
- Optimistic updates trade certainty for responsiveness and need a snapshot, rollback and final revalidation.
- Infinite queries store pages in one entry and derive each next cursor from the previous page.
