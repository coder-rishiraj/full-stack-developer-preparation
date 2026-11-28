---
summary: Server-state libraries package the caching, deduplication, revalidation and mutation patterns of a server cache into hooks. You will learn the core concepts of TanStack Query and SWR, how their APIs map onto those patterns, and how to choose a fetching architecture for a given app.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what problems a server-state library solves compared with effect-based fetching
  - Use TanStack Query's queries, query keys, mutations and invalidation correctly
  - Use SWR's key-based fetching, revalidation and `mutate` correctly
  - Compare TanStack Query, SWR, RTK Query, GraphQL clients and Server Components
  - Choose a fetching architecture from an app's rendering model, data shape and team constraints
---

## Introduction

[[b4-data-fetching]] showed how much code a correct effect-based fetch needs, and [[b4-server-cache]] showed the machinery that fixes its structural problems: a shared cache keyed by request, deduplication, stale-while-revalidate, revalidation triggers, optimistic updates and infinite pagination. Writing that machinery yourself is possible, but it is subtle — every bug in it shows up as wrong data on screen.

A **server-state library** is a tested implementation of that machinery exposed as React hooks. A component declares *what* data it needs (a key) and *how* to get it (a fetch function); the library decides *when* to fetch, whether to reuse cached data, how to dedupe, when to retry and when to refresh. The two most widely used general-purpose libraries are **TanStack Query** (formerly React Query) and **SWR** (from Vercel). Others fill specific niches: **RTK Query** for Redux apps, **Apollo Client** and **Relay** for GraphQL.

This lesson teaches the concepts of TanStack Query and SWR, then how to choose an overall architecture. The code uses each library's real API, but these packages are not available in the lesson runner, so the snippets are written to be read and copied into a project rather than run here.

## Before you start

- **Server cache concepts** — keys, freshness, revalidation, invalidation, optimistic updates. See [[b4-server-cache]]; this lesson assumes them.
- **Server versus client state** — what belongs in these libraries and what does not. See [[b4-server-vs-client-state]].
- **Hooks and Suspense** — custom hooks, and Suspense boundaries for the optional Suspense mode. See [[b4-suspense]].

## The intuition

Think of the library as a smart assistant sitting between your components and the network. Components no longer phone the server; they tell the assistant "I need `['todos', 'open']`, and here is how to get it". The assistant keeps a notebook of answers with timestamps, phones the server only when the notebook is missing or old, makes one call when five components ask at once, and calls everyone back when an answer changes. When you change data, you tell the assistant which notebook pages are now wrong.

## TanStack Query Concepts {#b4-tanstack-query}

**TanStack Query** is a server-state library built around a central `QueryClient` that owns a cache of **queries** (reads) and tracks **mutations** (writes). It is framework-agnostic at its core, with adapters for React, Vue, Solid, Svelte and Angular. This section describes version 5, the current major version; v5 made several breaking changes from v4 that are noted where relevant.

### Setup and the query client

You create one `QueryClient` and provide it at the root of the app. Defaults set here apply to every query.

```tsx title="main.tsx"
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { staleTime: 30_000 },   // treat data as fresh for 30 seconds
  },
});

export function Root() {
  return (
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  );
}
```

Create the client once, outside components (or with `useState(() => new QueryClient())`), so it is not recreated — and the cache emptied — on every render.

### Queries

`useQuery` takes an options object (v5 accepts only the object form) with two essential fields: a **`queryKey`**, an array that uniquely identifies the data and contains every variable the fetch depends on, and a **`queryFn`**, an async function that returns the data or throws.

```tsx title="TodoList.tsx"
import { useQuery } from '@tanstack/react-query';

function TodoList({ status }: { status: 'open' | 'done' }) {
  const { data, error, isPending, isFetching } = useQuery({
    queryKey: ['todos', { status }],
    queryFn: async ({ signal }) => {
      const res = await fetch(`/api/todos?status=${status}`, { signal });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return (await res.json()) as Todo[];
    },
  });

  if (isPending) return <p>Loading…</p>;
  if (error) return <p role="alert">{error.message}</p>;
  return (
    <ul style={{ opacity: isFetching ? 0.6 : 1 }}>
      {data.map((t) => <li key={t.id}>{t.title}</li>)}
    </ul>
  );
}
```

Notice how much of [[b4-data-fetching]] disappears. There is no effect, no ignore flag and no manual state. The `signal` passed to `queryFn` is aborted automatically when the query is no longer needed. Races cannot occur because data is stored per key: when `status` changes, the component reads a different entry, and a late response for the old status fills the old entry.

The query state has two independent dimensions, which is the precise version of the "first load versus refetch" distinction:

| Field | Values | Meaning |
|---|---|---|
| `status` | `'pending'`, `'error'`, `'success'` | Do we have data (or an error) yet? |
| `fetchStatus` | `'fetching'`, `'paused'`, `'idle'` | Is a request running right now? (`paused` = offline) |

Convenience booleans derive from them: `isPending` (no data yet), `isFetching` (any request running, including background refetches), `isLoading` (`isPending && isFetching`, the first load in progress), `isError`, `isSuccess`. In v4, today's `isPending` was called `isLoading`; v5 renamed it, which is a common source of confusion in older tutorials.

### Query keys

Keys are the cache identity and the basis of invalidation. They are hashed deterministically — object key order inside the array does not matter, but array order does — and invalidation matches by prefix. Teams therefore organise keys hierarchically, often with a **key factory**:

```ts title="todo-keys.ts"
export const todoKeys = {
  all: ['todos'] as const,
  lists: () => [...todoKeys.all, 'list'] as const,
  list: (filters: { status: string }) => [...todoKeys.lists(), filters] as const,
  detail: (id: number) => [...todoKeys.all, 'detail', id] as const,
};
```

`invalidateQueries({ queryKey: todoKeys.lists() })` now refreshes every list regardless of filters while leaving detail entries alone. v5 also provides `queryOptions({ queryKey, queryFn, ... })` to bundle a key and its fetch function so the same definition is reused in `useQuery`, prefetching and `getQueryData` with full type inference.

### Freshness, retention and refetching

The defaults reflect a deliberate bias toward fresh data: `staleTime: 0`, `gcTime: 5 minutes`, `refetchOnWindowFocus`, `refetchOnMount` and `refetchOnReconnect` all `true` (they act on stale queries), and `retry: 3` with exponential backoff for failed queries in the browser. The meaning of each is covered in [[b4-data-caching]] and [[b4-revalidation]]. Other commonly used options:

- `enabled: false` (or a boolean expression such as `!!userId`) to hold a **dependent query** until its inputs exist.
- `select: (data) => ...` to derive a slice; the component re-renders only when the selected value changes.
- `placeholderData: keepPreviousData` to keep the previous key's data on screen while a new page loads (in v4 this was `keepPreviousData: true`).
- `refetchInterval` for polling.

### Mutations

Writes use `useMutation`, which does not cache results by key; it tracks the state of one write and runs callbacks. The usual pattern updates or invalidates affected queries:

```tsx title="AddTodo.tsx"
import { useMutation, useQueryClient } from '@tanstack/react-query';

function AddTodo() {
  const queryClient = useQueryClient();
  const mutation = useMutation({
    mutationFn: (title: string) =>
      fetch('/api/todos', { method: 'POST', body: JSON.stringify({ title }) })
        .then((r) => { if (!r.ok) throw new Error(`HTTP ${r.status}`); return r.json(); }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: todoKeys.lists() }),
  });

  return (
    <button disabled={mutation.isPending} onClick={() => mutation.mutate('New todo')}>
      {mutation.isPending ? 'Saving…' : 'Add'}
    </button>
  );
}
```

Mutation callbacks `onMutate`, `onError`, `onSuccess` and `onSettled` are the hooks for the optimistic pattern described in [[b4-optimistic-updates]]. Mutations are not retried by default, because repeating a non-idempotent write could duplicate it.

### Other building blocks

`useInfiniteQuery` handles paginated feeds with `initialPageParam` and `getNextPageParam` ([[b4-infinite-queries]]). `useSuspenseQuery` integrates with Suspense: it suspends instead of returning a pending state and throws errors to the nearest error boundary, and its `data` is always defined. `queryClient.prefetchQuery` warms the cache in route loaders or on hover. For server rendering, `dehydrate` serialises the cache on the server and `HydrationBoundary` restores it on the client. The separate Devtools package shows every query's key, state and data, which is the fastest way to debug caching.

## SWR Concepts {#b4-swr}

**SWR** is a smaller server-state library whose design centres on the stale-while-revalidate strategy it is named after: return cached data immediately, revalidate in the background, update when fresh data arrives. Its API is intentionally minimal — one main hook — and it suits apps that mostly read data and want sensible behaviour with little configuration. This section describes SWR 2.x.

### The core hook

`useSWR(key, fetcher, options?)` takes a **key** (a string, an array or `null`) and a **fetcher** that receives the key and returns a promise. It returns the current data and state.

```tsx title="Profile.tsx"
import useSWR from 'swr';

const fetcher = (url: string) =>
  fetch(url).then((r) => {
    if (!r.ok) throw new Error(`HTTP ${r.status}`);
    return r.json();
  });

function Profile({ userId }: { userId: number | null }) {
  const { data, error, isLoading, isValidating } = useSWR(
    userId ? `/api/users/${userId}` : null,   // null key: do not fetch yet
    fetcher
  );

  if (error) return <p role="alert">Failed to load</p>;
  if (isLoading) return <p>Loading…</p>;
  return <h2>{data.name}{isValidating ? ' (refreshing)' : ''}</h2>;
}
```

The key does double duty: it identifies the cache entry and is passed to the fetcher. A common convention is to use the URL as the key. Passing `null` (or a function that throws or returns a falsy value) disables the request, which is how SWR expresses **conditional and dependent fetching**. `isLoading` is true only for the first load with no data; `isValidating` is true for any in-flight request, matching TanStack Query's `isPending`/`isFetching` distinction.

### Revalidation and deduplication

By default SWR revalidates when a component mounts with the key (`revalidateOnMount`, or when stale data exists, `revalidateIfStale`), when the window regains focus (`revalidateOnFocus`), and when the network reconnects (`revalidateOnReconnect`). `refreshInterval` adds polling. Requests for the same key within `dedupingInterval` (default 2000 ms) are deduplicated — this window is SWR's main freshness control, playing a role similar to a short `staleTime`. Failed requests retry with exponential backoff (`shouldRetryOnError`, on by default). Global defaults, including a shared fetcher, are set with `<SWRConfig value={{ fetcher, ... }}>`.

### Mutation and invalidation

SWR uses one function, `mutate`, for both updating and revalidating cached data. The bound version returned from `useSWR` targets that hook's key; the global version from `useSWRConfig()` (or `import { mutate } from 'swr'`) takes a key.

```tsx title="rename.tsx"
const { data, mutate } = useSWR('/api/user', fetcher);

async function rename(name: string) {
  await mutate(
    fetch('/api/user', { method: 'PATCH', body: JSON.stringify({ name }) })
      .then((r) => r.json()),
    {
      optimisticData: { ...data, name },  // show immediately
      rollbackOnError: true,              // restore if the request fails
      revalidate: false,                  // the response is already the new user
    }
  );
}
```

Calling `mutate()` with no arguments simply revalidates the key, the SWR equivalent of invalidation. A global `mutate` can also take a filter function to revalidate many keys. SWR 2 added `useSWRMutation` for remote mutations triggered manually, with `isMutating` state, and `useSWRInfinite` for pagination using a `getKey(pageIndex, previousPageData)` function.

### SWR compared with TanStack Query

Both implement the same core ideas; the differences are emphasis and surface area. SWR is smaller, uses keys that are often plain URLs, and has fewer concepts. TanStack Query offers more structure for complex apps: explicit `staleTime`/`gcTime`, prefix-based invalidation of hierarchical keys, a dedicated mutation lifecycle, query cancellation, offline-aware `paused` state, and official devtools. A read-heavy dashboard may be perfectly served by SWR; an app with many mutations, optimistic updates and complex invalidation often benefits from TanStack Query.

| Concept | TanStack Query v5 | SWR 2 |
|---|---|---|
| Identity | `queryKey` array | key string/array |
| Fetch function | `queryFn({ queryKey, signal })` | `fetcher(key)` |
| First load / any fetch | `isPending` / `isFetching` | `isLoading` / `isValidating` |
| Freshness control | `staleTime` | `dedupingInterval` + revalidate options |
| Invalidate | `invalidateQueries({ queryKey })` (prefix) | `mutate(key)` or filter function |
| Writes | `useMutation` | `mutate`, `useSWRMutation` |
| Disable | `enabled: false` | `null` key |
| Pagination | `useInfiniteQuery` | `useSWRInfinite` |

## Choosing a Fetching Architecture {#b4-fetching-architecture}

A **fetching architecture** is the app-wide decision about *where* data is fetched (browser or server), *when* (on mount, on navigation, at build time) and *what* caches it. Choosing one is less about picking a favourite library and more about matching the app's rendering model, data shape and constraints. The wrong choice shows up later as waterfalls, duplicated caching layers or a team fighting its tools.

Start with the questions that narrow the options:

1. **Where does rendering happen?** A client-rendered single-page app (Vite, Create React App successors) fetches in the browser. A framework with Server Components (Next.js App Router) can fetch on the server for initial data. Server-rendered pages without RSC can prefetch on the server and hydrate a client cache.
2. **Is the API REST or GraphQL?** GraphQL clients (Apollo, Relay, urql) understand the schema, normalise entities and co-locate fragments with components; using a REST-oriented cache with GraphQL gives up those benefits.
3. **Is there already a state library?** A Redux Toolkit app gets RTK Query in the same package, integrated with the store and devtools.
4. **How interactive is the data?** Read-mostly content needs little beyond fetching and caching. Highly interactive apps with frequent mutations, optimistic UI and live updates need strong mutation and invalidation support.
5. **How fresh must it be?** Static content can be built or cached at the edge; collaborative data needs push updates feeding the cache.

Common architectures that come out of those answers:

| Situation | Typical architecture |
|---|---|
| Small app or widget, one-off data | `useEffect` + `fetch` with cleanup, or a route loader |
| Client-rendered SPA with a REST API | TanStack Query or SWR, route loaders prefetching into the cache |
| Redux Toolkit codebase | RTK Query |
| GraphQL API | Apollo Client, Relay or urql |
| Next.js App Router | Server Components fetch initial data; a client library only for interactive client-side data |
| Real-time collaboration | Query cache updated by WebSocket events, or a sync engine |

```mermaid title="A rough decision path"
flowchart TD
  A{"Server Components available?"} -->|yes| B["Fetch initial data on the server"]
  A -->|no| C{"GraphQL API?"}
  B --> D{"Client-side interactive data too?"}
  D -->|yes| E["Add TanStack Query or SWR"]
  D -->|no| F["Server fetch + revalidation is enough"]
  C -->|yes| G["Apollo / Relay / urql"]
  C -->|no| H{"Redux Toolkit already?"}
  H -->|yes| I["RTK Query"]
  H -->|no| E
```

Whatever the choice, a few principles hold across all of them:

- **Start requests as early as possible.** Fetch in route loaders or on the server instead of waiting for deep components to mount; prefetch on hover for likely navigations. This is the main defence against waterfalls.
- **Keep one cache per piece of data.** Combining Next.js's server data cache with a client query cache is fine when they cover different data or the client cache is hydrated from the server; caching the same data twice with independent invalidation rules leads to confusing staleness.
- **Fetch where the data is used, cache where it is shared.** Co-locating `useQuery` with the component that needs it keeps components self-contained, while the shared cache prevents duplicate requests.
- **Wrap the library in your own hooks.** `useTodos(filters)` hides keys and fetch functions so a later migration — or a switch from client to server fetching — touches one module.
- **Keep the server authoritative.** Whatever caches you add, validation and permissions happen on the server.

The trend in React 19-era frameworks is to move initial data loading to the server (Server Components, loaders) and keep client libraries for what is genuinely interactive: polling dashboards, infinite feeds, optimistic toggles and data that changes after the page loads. That does not make client server-state libraries obsolete; it narrows what they need to cover.

## Common mistakes

- **Using a query library as a global client store.** Putting UI flags into `setQueryData` mixes client state into the server cache; use local state or a store.
- **Copying `data` into `useState`.** It cuts the component off from refreshes; render from the hook directly.
- **Unstable or incomplete keys.** A missing variable shares one entry across inputs; a new object identity is fine (keys are hashed by value), but missing fields are not.
- **Recreating the `QueryClient` on render.** The cache is emptied on every render.
- **Following v4 tutorials on v5.** `isLoading` versus `isPending`, `cacheTime` versus `gcTime` and `keepPreviousData` changed.
- **Adding two client caches for the same data.** Pick one per piece of data.

## Interview perspective

Interviewers expect you to explain *why* these libraries exist (the effect pitfalls and the server-state problem), name TanStack Query or SWR, and describe query keys as cache identity, staleness and revalidation, and invalidation after mutations. Good follow-ups to be ready for: "What is the difference between `isPending` and `isFetching`?" (no data yet versus any request in flight), "How would you implement an optimistic update?" (the `onMutate` snapshot pattern or SWR's `optimisticData`), "When would you not use a query library?" (Server Components for initial data, GraphQL clients for GraphQL, trivial apps), and "SWR or TanStack Query?" (justify by mutation complexity and team needs rather than popularity).

```quiz
Q: In TanStack Query v5, a list is showing data and a background refetch starts after window focus. Which is true?
- [ ] `isPending` is true and `isFetching` is false
- [x] `isPending` is false and `isFetching` is true
- [ ] Both `isPending` and `isFetching` are true
- [ ] `status` becomes `'pending'` until the refetch finishes
> `isPending` means there is no data yet, which is false because the list is cached. `isFetching` is true for any in-flight request, including background refetches. `status` stays `'success'` while refetching.
```

```quiz
Q: In SWR, how do you prevent a request until `userId` is known?
- [ ] Pass `enabled: false` in the options
- [x] Pass `null` as the key while `userId` is missing
- [ ] Throw inside the fetcher
- [ ] Wrap the component in `Suspense`
> SWR skips fetching when the key is `null` (or a key function returns a falsy value or throws). `enabled` is TanStack Query's option. Throwing inside the fetcher would produce an error state instead of waiting.
```

```quiz
Q: A Next.js App Router page shows a product's details, fetched once per visit, with no client-side updates. What is the simplest suitable architecture?
- [ ] TanStack Query with `staleTime: 0` in a client component
- [ ] SWR with polling every 5 seconds
- [x] Fetch in a Server Component and pass the data as props
- [ ] Store the product in a Redux slice loaded by an effect
> Data that is fetched once and not changed on the client is best loaded on the server, which avoids a client waterfall and a client cache. A client library adds value only when the data must refresh or be mutated after the page loads.
```

## Practice

1. Convert the `UserCard` from [[b4-data-fetching]] to TanStack Query. Which lines of code disappear, and which behaviours (cancellation, race safety) do you get for free?
2. Write a key factory for an orders feature with lists filtered by status and date range, details by id and an order's line items. Which call refreshes all lists but no details?
3. Implement the same optimistic "like" button with TanStack Query (`onMutate`) and with SWR (`optimisticData`). Compare how rollback is expressed.
4. For three apps you know — a blog, an internal admin dashboard, a chat app — choose a fetching architecture and justify it with the five questions above.

## Quick revision {#quick-revision}

- Server-state libraries implement cache, dedupe, revalidation, retries, cancellation and mutation helpers as hooks.
- TanStack Query v5: one `QueryClient`; `useQuery({ queryKey, queryFn })`; key contains every input; prefix invalidation; `queryOptions`.
- v5 state: `status` (pending/error/success) and `fetchStatus` (fetching/paused/idle); `isPending` = no data, `isFetching` = request running, `isLoading` = both.
- Defaults: `staleTime 0`, `gcTime 5 min`, refetch on mount/focus/reconnect when stale, 3 query retries; mutations not retried.
- `useMutation` + `invalidateQueries`; `onMutate`/`onError`/`onSettled` for optimistic updates; `useInfiniteQuery`, `useSuspenseQuery`, `dehydrate`/`HydrationBoundary`.
- SWR 2: `useSWR(key, fetcher)`; `null` key disables; `isLoading` vs `isValidating`; revalidate on mount/focus/reconnect; `dedupingInterval` 2 s; `mutate` for update or revalidate with `optimisticData`/`rollbackOnError`.
- Architecture: decide by rendering model, API type, existing stack, interactivity and freshness; fetch early; one cache per piece of data; wrap libraries in your own hooks.

## Key takeaways {#key-takeaways}

- A server-state library replaces hand-written effects with a declared key and fetch function, and handles when and how to fetch.
- TanStack Query offers explicit freshness and retention, hierarchical keys with prefix invalidation and a full mutation lifecycle.
- SWR implements the same stale-while-revalidate model with a smaller API centred on keys and `mutate`.
- Both distinguish "no data yet" from "refreshing", which is what lets cached UIs avoid spinners.
- The right architecture follows from where you render, what API you use and how interactive the data is; Server Components narrow but do not eliminate the need for client caches.
