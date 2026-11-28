---
summary: Server state is data the backend owns and your app only borrows a copy of; client state is data the browser owns outright. You will learn to tell them apart, why they need different tools, and how to avoid the bugs that come from storing one as if it were the other.
difficulty: intermediate
minutes: 35
objectives:
  - Classify a piece of application data as server state, client state, URL state or derived state
  - Explain why server state needs caching, revalidation and invalidation while client state does not
  - Choose an appropriate home (query cache, component state, URL, store) for each kind of state
  - Debug bugs caused by copying server data into local state
  - Design an edit form that keeps a local draft without duplicating the server copy
---

## Introduction

A typical React screen mixes very different kinds of data. A product page shows the product's name and price, which come from a database. It also tracks which image in the gallery is selected, whether the reviews panel is expanded and what the user has typed into the quantity box. All of this is "state" in the loose sense that it changes and the UI re-renders when it does, yet the two groups behave nothing alike.

The product data is **server state**: the server is the source of truth, other people can change it, it arrives asynchronously, and the copy in your browser can be out of date. The gallery index and the expanded panel are **client state**: the browser is the only owner, changes are synchronous, and the value is always exactly what the user last did.

For years React apps stored both in the same place — usually a global Redux store, filled by effects — and spent much of their code re-implementing loading flags, refetching and cache invalidation for the server half. Recognising that these are two different problems is one of the most useful architectural ideas in modern frontend work. It is why server-state libraries ([[b4-query-libraries]]) exist and why global client stores have become much smaller.

## Before you start

- **Effect-based fetching** — how server data gets into components without a library. See [[b4-data-fetching]].
- **`useState` and lifting state** — the default home for client state. See [[b4-state-kinds]] for the broader classification this lesson narrows.
- **What a server cache does** — keys, staleness and revalidation. See [[b4-server-cache]]; this lesson explains *why* it is needed.

## The intuition

Think of a library book versus your own notebook. The library book belongs to someone else. You have it on loan; other readers may annotate the library's master copy; your copy might be an older edition; you have to return it and borrow it again. Your notebook is yours. Nobody else changes it, and what is written in it is, by definition, correct.

Server state is the library book. You manage a *copy*, so you need rules about when to get a newer edition and what to do when it is out of date. Client state is the notebook: you simply write in it. Bugs appear when you treat the library book like your notebook (scribbling in it and assuming that is the truth) or the notebook like a library book (building a borrowing system for your own shopping list).

## What makes state "server state"

Server state has a set of properties that client state lacks:

- **Remote ownership.** The authoritative value lives in a database or external service. Your app cannot change it directly; it sends a request and the server decides.
- **Asynchronous access.** Reading it takes time and can fail, so every read has loading and error outcomes.
- **Shared and mutable by others.** Other users, other tabs, background jobs and other devices can change it while your copy sits in memory. Your copy can go stale without your app doing anything.
- **Shared within the app.** The current user's profile is needed by the header, the settings page and the comments section. Many components need the same data.
- **Potentially large and paginated.** You often hold a window of it — page 3 of the orders — not all of it.

Each property implies a responsibility. Remote ownership means mutations go through the server and must be reconciled. Asynchrony means loading and error states. Staleness means **revalidation**. Sharing means **deduplication and a single cached copy**. Size means **pagination and garbage collection**. Those responsibilities are exactly the feature list of a server cache.

## What makes state "client state"

Client state is owned by the browser session: whether a modal is open, the active tab, a form draft before submission, the current theme, a drag position, the text in a search box. It is:

- **Synchronous** — you set it and it is immediately correct.
- **Authoritative** — nothing else can change it behind your back, so it never goes stale.
- **Usually local** — most of it matters to one component or a small subtree.
- **Ephemeral** — lost on refresh unless deliberately persisted to the URL or `localStorage`.

Because it has none of server state's problems, client state needs none of server state's machinery. `useState` or `useReducer` in the nearest component that needs it is usually enough; lift it or put it in context when siblings share it; reach for a client store such as Zustand or Redux only when many distant components read and write it ([[b4-zustand]], [[b4-redux]]).

Two other categories sit beside these and are worth naming so they do not get stored in the wrong place:

- **URL state** — filters, sort order, the selected tab or page number that should survive a refresh and be shareable as a link. It belongs in the URL's path or query string ([[b4-url-state]]). Notice that URL state is often the *input* to server state: `?status=open&page=2` is part of the query key.
- **Derived state** — anything computable from other state during render: a filtered list, a total, a "can submit" flag. It should not be stored at all; compute it (with `useMemo` if expensive).

| Question | Server | Client | URL | Derived |
|---|---|---|---|---|
| Who owns the truth? | Backend | This browser session | The address bar | Other state |
| Can it go stale? | Yes | No | No | No (recomputed) |
| Survives refresh? | Refetched | Only if persisted | Yes | Recomputed |
| Typical home | Query cache, Server Components | `useState`, store | Router search params | Render-time computation |

## The classic bug: copying server data into local state

The most common symptom of mixing the two is copying fetched data into `useState` and then treating the copy as truth. Consider an edit form:

```jsx title="copy-bug.jsx"
function ProfileForm({ user }) {   // `user` comes from a query cache
  const [name, setName] = useState(user.name);
  return <input value={name} onChange={(e) => setName(e.target.value)} />;
}
```

The `useState` initial value is read **only on the first render**. If the cached `user` is refreshed in the background — because another tab renamed the user, or a revalidation brought fresher data — the input keeps the old name, and saving the form writes stale data back to the server. Developers often "fix" this with an effect that copies `user.name` into `name` whenever it changes, which then overwrites whatever the user was typing whenever a refetch lands.

The underlying error is having **two sources of truth for one value**. The resolution is to decide, per value, which one is authoritative:

- If the field simply *displays* server data, read it from the cache every render; never copy it.
- If the user is *editing*, the draft is legitimately client state — but make that explicit. Initialise the draft once per entity and reset it only when the entity changes, by giving the form a `key`:

```jsx title="draft-with-key.jsx"
function ProfilePage({ user }) {
  // A new user id mounts a fresh form; a background refresh of the same user does not.
  return <ProfileForm key={user.id} user={user} />;
}
```

Alternatively, store only the *edits* (`{ name: 'Ada' }`) and render `draft.name ?? user.name`, so untouched fields keep following the server while edited fields keep the user's input. After a successful save, invalidate or update the server copy and clear the draft.

The same mistake at larger scale is putting API responses into a global client store with hand-written `loading`/`error` flags and reducers. It works, but you end up re-implementing caching, deduplication and refetching badly. RTK Query exists precisely so that Redux apps can stop doing this.

## How the separation plays out in architecture

In a modern React app the separation usually looks like this:

```mermaid title="Where each kind of state lives"
flowchart LR
  API[(Server / API)] --> QC[Query cache]
  QC --> C1[Components]
  URL[URL search params] -->|part of query key| QC
  URL --> C1
  LS[Local useState / useReducer] --> C1
  ST[Small client store] --> C1
  C1 -->|mutations| API
```

Server data flows through a query cache (or arrives as props from Server Components, which fetch on the server and never hold it in a client cache at all — see [[b4-rsc-data-fetching]]). URL parameters feed both the components and the query keys. Genuine UI state stays local, with a small client store for the few truly global things — theme, a shopping cart before checkout, an open command palette. Mutations go to the server and then update or invalidate the cache.

A useful consequence: once server state moves to a query cache, many apps find that their global client store shrinks to a handful of values, and some remove it entirely.

Some state crosses the line over time. A shopping cart can be pure client state for anonymous users (persisted in `localStorage`) and become server state once the user logs in and the cart syncs across devices. When that happens, its tooling should change with it.

## Trade-offs and edge cases

Separating the two adds a second tool to learn and a boundary to maintain. The benefit is that each tool is simpler: components stop managing loading flags, and client stores stop pretending to be caches.

Some edge cases need judgement:

- **Offline-first apps** keep server data in a local database and sync it, so the client copy behaves more like owned state with conflict resolution. That is a different architecture (sync engines, CRDTs) beyond a plain cache.
- **Real-time data** (chat, collaboration) is still server state, but updates are pushed. The cache is updated from socket messages instead of refetched.
- **Optimistic updates** temporarily make the client copy run *ahead* of the server ([[b4-optimistic-updates]]). The server remains authoritative; the optimistic value is rolled back if it disagrees.

## Common mistakes

- **Copying fetched data into `useState`** and missing later refreshes. Read from the cache, or keep an explicit draft keyed by entity.
- **Syncing state with effects** (`useEffect(() => setX(data.x), [data])`). It creates a render with stale values, then a second render, and fights user input.
- **Putting UI flags in the server cache or a global store.** A modal's open state does not need to be global, cached or persisted.
- **Keeping filters in component state** when they should be in the URL, so refresh and shared links lose them.
- **Storing derived values.** A stored `filteredItems` falls out of sync with `items`; compute it instead.
- **Trusting the client copy for decisions.** Prices, permissions and stock must be validated by the server at the time of the action.

## Interview perspective

"What is the difference between server state and client state?" is a common opener for React architecture discussions. A strong answer lists the properties — remote ownership, asynchrony, staleness, sharing — and derives the tooling from them: a cache with revalidation for server state, local state or a small store for client state, the URL for shareable state, and computation for derived state. Follow-ups often probe the edit-form problem ("how do you edit server data in a form without losing updates?") and whether Redux is still needed ("for client state that is truly global, possibly; for server data, a query library or RTK Query"). A misconception to avoid is that server state "should be in Redux because it is global" — being shared does not make it client-owned.

```quiz
Q: Which of these is server state?
- [ ] Whether the sidebar is collapsed
- [ ] The text typed into a search box before submitting
- [x] The list of unread notifications for the current user
- [ ] The number of items in a filtered list computed from loaded data
> Notifications are owned by the backend, can change without this browser doing anything, and must be fetched asynchronously. The sidebar and draft text are client-owned, and the filtered count is derived state that should be computed, not stored.
```

```quiz
Q: A form does `useState(user.name)` where `user` comes from a query cache. A background refetch brings a new name. What does the input show?
- [ ] The new name, because the component re-renders
- [x] The old name, because the initial value is used only on the first render
- [ ] An empty string, because state resets on refetch
- [ ] It throws, because state cannot be derived from props
> `useState`'s argument initialises state once. Later renders ignore it, so the copy diverges from the cache. Either read the value directly from the cache or treat the draft as deliberate client state reset by a `key` per entity.
```

## Practice

1. List every piece of state on a page you know well (an email inbox, a shop's product page). Classify each as server, client, URL or derived, and name where it should live.
2. Build a profile form that keeps edits in a `draft` object and renders `draft.field ?? user.field`. Show that untouched fields update when the server copy changes while edited fields keep the user's text.
3. Take an app that stores API responses in a global store with `loading` flags and sketch how it would look with a query cache. Which store slices disappear?

## Quick revision {#quick-revision}

- Server state: backend-owned, async, can go stale, shared; needs caching, deduplication, revalidation, invalidation.
- Client state: browser-owned, synchronous, always correct, usually local; `useState`/`useReducer`, context or a small store.
- URL state: shareable, survives refresh; often feeds query keys. Derived state: compute, do not store.
- Do not copy server data into `useState`; `useState(initial)` reads `initial` once.
- Edit forms: draft is client state; reset with `key={entity.id}` or store only edits over the server value.
- Server Components keep server data on the server and pass results as props.
- Validate decisions on the server; cached copies are for display.

## Key takeaways {#key-takeaways}

- Ownership decides the category: if the backend owns the truth, it is server state no matter how global it feels.
- Server state's problems — staleness, asynchrony, sharing — are what query caches solve; client state has none of them.
- Most state bugs in this area come from two sources of truth for one value, usually a server copy duplicated into local state.
- Give each value one home: query cache, component state, URL or a render-time computation.
- Moving server data into a dedicated cache usually shrinks global client stores dramatically.
