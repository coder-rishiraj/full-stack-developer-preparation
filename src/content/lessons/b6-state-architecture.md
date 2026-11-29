---
summary: State architecture decides where every piece of frontend state lives and who is allowed to change it. You will learn to separate server, URL, local and shared client state, draw store boundaries, design optimistic updates with rollback, and choose between derived and normalized data so the UI never shows two versions of the truth.
difficulty: advanced
minutes: 70
objectives:
  - Classify any piece of frontend state as server, URL, local or shared client state and choose its owner
  - Design store boundaries so each piece of state has one owner and a narrow public API
  - Implement an optimistic update with snapshot rollback and explain when optimism is unsafe
  - Decide when to derive a value instead of storing it, and when to normalize entities
  - Explain how stale responses, identity changes and refetches can corrupt client state, and prevent them
---

## Introduction

Open any medium-sized frontend and ask, for one value on the screen, "where does this come from, and who can change it?" In a healthy codebase the answer is one sentence. In an unhealthy one it is a tour: the product list is in a Redux store, but also copied into a component's `useState` "for editing", the selected filter is in the store *and* the URL, and the logged-in user's name is cached in three places that disagree after a profile update.

**State architecture** is the set of decisions that prevents this. It assigns every piece of state to the **smallest owner that can manage it correctly**, gives that owner a clear way to update it, and makes everything else read from (or derive from) that owner. The core insight is that "state" is not one thing. Data fetched from a server, a filter the user wants to bookmark, whether a dropdown is open, and the current theme have different lifetimes, different sources of truth and different failure modes. Putting them all in one global store mixes cache invalidation with modal visibility and makes update paths invisible; scattering them randomly loses intent between routes. Both are failures of architecture.

This lesson is the state step of a frontend system design answer (the "D" in [[b6-radio-framework]]). It builds on React's component-level state rules and scales them up to a whole application.

## Before you start

- [[b4-state-ownership]] and [[b4-lifting-state]] — owner of a value inside a component tree.
- [[b4-server-vs-client-state]] — the basic split this lesson extends.
- [[b4-derived-state]] and [[b4-avoid-redundant-state]] — not storing what you can compute.
- [[b4-tanstack-query]] or [[b4-swr]] — what a query cache does.
- [[b4-url-state]] — reading and writing search parameters.
- [[b6-component-architecture]] — components and controller hooks that consume this state.

## The intuition

Think of a company's records. Customer orders live in the company database; staff do not keep personal copies, they look them up (and accept that a looked-up copy can be slightly stale). A link to "all unpaid invoices in March" is something you can paste to a colleague because the filter is written into the link. The note on your desk saying which file you are reading right now matters only to you, and you throw it away when you leave. A handful of things, like the office opening hours, everyone needs and nobody owns locally.

These map directly to **server state** (looked up, cached, can be stale), **URL state** (shareable, survives refresh), **local state** (ephemeral, owned by one component) and **shared client state** (genuinely global, and rare). Most bugs come from treating one kind as another: keeping a personal copy of an order and editing it, or forgetting to put the filter in the link.

## Client, server and URL state {#b6-client-server-url-state}

Frontend state falls into four kinds. The kind decides the owner and the tools.

| Kind | Source of truth | Lifetime | Example | Typical owner |
|---|---|---|---|---|
| **Server state** | A remote system | Until invalidated or stale | Products, comments, the current user's profile | Query cache (TanStack Query, SWR, RTK Query, Apollo) |
| **URL state** | The address bar | Survives refresh, back button and sharing | Search term, filters, sort, page, selected tab | Router search params |
| **Local (UI) state** | One component | Until the component unmounts | Is the menu open, draft text in an input, hover | `useState` / `useReducer` |
| **Shared client state** | The client | The session, sometimes persisted | Theme, sidebar collapsed, multi-step wizard progress, unsaved editor document | Context or a small store (Zustand, Redux) |

**Server state** is the largest category in most apps and the one most often mismanaged. The client does not own it; it holds a **cached copy** of something that lives on the server and can change without the client knowing. That makes server state a caching problem: you need keys, deduplication of identical requests, background refetching, invalidation after mutations, and rules about how stale is acceptable. Writing this by hand in a global store means re-implementing a cache badly. A dedicated query library treats each request as a key (`["products", { category: "shoes", page: 2 }]`) and handles loading and error states, deduplication, retries and refetch-on-focus. The rule: **do not copy server state into client state**. If a form needs to edit a product, initialise the form's local draft from the cached product, and write back through a mutation; do not move the product into a store.

**URL state** is any state a user would expect to survive a refresh, a shared link or the back button. Filters, search terms, sort order, pagination, the open tab of a settings page and the selected item in a master-detail view usually qualify. If such state lives only in memory, refreshing loses it and a colleague opening your link sees a different page. The URL then becomes an *input* to server state: the router parses `?category=shoes&page=2`, and those values form the query key. Validate URL parameters before use; the URL is user-editable, so `page=-3` or `sort=DROP TABLE` must fall back to defaults (a schema library such as Zod does this cleanly). Not everything belongs in the URL: secrets and personal data must not go there, because URLs are logged by servers and stored in history, and transient UI state (a tooltip) only clutters it.

**Local state** is the default for everything else. If only one component (and its children) needs it, keep it there, as close as possible to where it is used ([[b4-state-colocation]]). Local state is cheap, disappears on unmount (usually desired), and its update paths are visible in one file.

**Shared client state** is what remains: values that are genuinely client-owned and needed in distant parts of the tree. It is smaller than people expect once server and URL state are removed. Theme, locale, a feature-flag snapshot, the contents of a draft document in an editor, or the steps of a long wizard are typical. Persisting it to `localStorage` is fine for non-sensitive preferences, treated as a cache that may be cleared; it must never be the authority for permissions.

```mermaid title="Classifying a piece of state"
flowchart TD
  A["New piece of state"] --> B{"Does the server own it?"}
  B -- yes --> S["Server state: query cache"]
  B -- no --> C{"Should it survive refresh or be shareable?"}
  C -- yes --> U["URL state: search params"]
  C -- no --> D{"Needed by distant components?"}
  D -- no --> L["Local state: useState near its use"]
  D -- yes --> G["Shared client state: context or small store"]
```

A product catalogue shows all four at once: the category filter lives in the URL, the products for that filter live in the query cache keyed by the filter, the open/closed state of the filter panel is local, and the theme is shared client state.

> [!WARNING] Identity changes
> Server state is scoped to a user. When the user logs out or switches account, clear the query cache (or key every query by user id). Otherwise the next user can briefly see the previous user's cached data.

## Store boundaries and ownership {#b6-store-boundaries}

Once you know what kind of state you have, you still have to decide *how many* containers hold it and who may change each one. A **store boundary** is the edge of one owned unit of state: the data, the operations that can change it, and the public way other code reads it.

The principle is **single ownership**: every piece of state has exactly one owner, and only that owner writes it. Others read through a public API, usually selectors and named actions. When two places can write the same value, you get bugs that depend on which wrote last. When every component can write anywhere in a global store, you cannot answer "what changes the cart?" without searching the whole codebase.

Practical rules for drawing boundaries:

- **Split by feature or domain, not by data type.** A `cart` store owned by the checkout feature, a `editor` store owned by the document editor. Avoid one `store/index.ts` holding everything, and avoid splitting by technical category (`loadingStore`, `errorStore`), which scatters one feature's logic everywhere.
- **Expose operations, not setters.** `cart.addItem(productId, qty)` encodes the rules (merge quantities, enforce limits); `setCart(newCart)` lets every caller invent its own rules. Redux expresses this with action types and reducers, Zustand with functions inside the store, `useReducer` with a reducer.
- **Read through selectors.** Components subscribe to the slice they need (`useCart((s) => s.items.length)`), which keeps re-renders narrow and hides the internal shape so it can change.
- **Keep scope as small as the lifetime.** State used only within one route lives in a provider mounted by that route and disappears when the route unmounts. A global singleton for route-scoped state leaks old values into the next visit.
- **Cross-boundary communication goes through public APIs or events.** If checkout needs to know the user's region, it reads it from the session owner; it does not reach into the session store's internals.

Here is a small store with an explicit boundary, built without any library so the idea is visible:

```js title="cart-store.js"
// A store owns its state; the outside world sees only operations and reads.
function createCartStore() {
  let state = { items: {} }; // productId -> quantity
  const listeners = new Set();
  const emit = () => listeners.forEach((l) => l(state));

  return {
    getSnapshot: () => state,
    subscribe(listener) {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    addItem(productId, qty = 1) {
      const current = state.items[productId] ?? 0;
      // Business rule lives here, once: never more than 5 of one product.
      const next = Math.min(current + qty, 5);
      state = { items: { ...state.items, [productId]: next } };
      emit();
    },
    removeItem(productId) {
      const { [productId]: _removed, ...rest } = state.items;
      state = { items: rest };
      emit();
    },
  };
}

// Selector: derived read, outside the stored state.
const itemCount = (s) => Object.values(s.items).reduce((a, b) => a + b, 0);

const cart = createCartStore();
cart.subscribe((s) => console.log("count:", itemCount(s)));
cart.addItem("shoe", 3);
cart.addItem("shoe", 4); // capped at 5
cart.addItem("sock");
cart.removeItem("shoe");
```

```output
count: 3
count: 5
count: 6
count: 1
```

The `getSnapshot`/`subscribe` pair is exactly the shape React's `useSyncExternalStore` expects, which is how libraries such as Zustand connect a store to components. Each update creates a new `state` object rather than mutating, so `getSnapshot` returns a different reference when anything changes, which is how React detects updates ([[b4-state-immutability]]). The cap of five is enforced in one place; no component can bypass it.

Boundaries also apply between **server state and client state**. A common smell is a Redux slice named `products` with `loading`, `error` and `items` fields filled by a thunk: that is a hand-written query cache inside a client store. Move it to the query library and the client store shrinks to what the client actually owns. Similarly, **form state** is its own boundary: a form owns a draft, and only on submit does the draft become a mutation of server state.

> [!INTERVIEW] Saying it out loud
> In a design round, for each piece of state name its kind, its owner, who may write it and how others read it. "Filters are URL state, parsed by the route; results are server state in the query cache keyed by filters; the cart is a client store owned by checkout, exposing addItem and removeItem." That sentence shows architecture, not just library names.

## Optimistic UI and rollback {#b6-optimistic-sd}

When a user clicks "Like", the request might take 300 ms on a good connection and two seconds on a poor one. Waiting for the server before updating the heart icon makes the app feel sluggish. An **optimistic update** applies the expected result to the UI immediately, sends the request in the background, and then either keeps the change (on success) or **rolls back** to the previous state (on failure) and tells the user.

The essential mechanism is the **snapshot**: before applying the optimistic change, save the state you will restore if the request fails.

```js title="optimistic-like.js"
// Optimistic toggle with rollback to the snapshot taken before the change.
let state = { liked: false, likes: 10 };
const render = (label) => console.log(label.padEnd(10), JSON.stringify(state));

function fakeApi(shouldFail) {
  return new Promise((resolve, reject) =>
    setTimeout(() => (shouldFail ? reject(new Error("500")) : resolve()), 100));
}

async function toggleLike(shouldFail) {
  const snapshot = state;
  state = { liked: !state.liked, likes: state.likes + (state.liked ? -1 : 1) };
  render("optimistic");
  try {
    await fakeApi(shouldFail);
    render("confirmed");
  } catch (err) {
    state = snapshot;
    render("rollback");
    console.log("toast: could not save like (" + err.message + ")");
  }
}

async function main() {
  await toggleLike(false);
  await toggleLike(true);
}
main();
```

```output
optimistic {"liked":true,"likes":11}
confirmed  {"liked":true,"likes":11}
optimistic {"liked":false,"likes":10}
rollback   {"liked":true,"likes":11}
toast: could not save like (500)
```

The first click succeeds and the optimistic state is simply kept. The second click un-likes optimistically, the server fails, and the state returns to the snapshot (liked, 11), followed by a message. The user is never left believing a change was saved when it was not.

In production, query libraries provide this flow. In TanStack Query, `onMutate` cancels in-flight refetches for the key (so a stale refetch cannot overwrite the optimistic value), saves the previous cache data and writes the optimistic value; `onError` restores the snapshot; `onSettled` invalidates the key to refetch the authoritative value. React 19's `useOptimistic` hook ([[b4-use-optimistic]]) shows an optimistic value while an action is pending and automatically falls back to the real state when the action finishes, which removes the manual rollback for component-level cases.

### Where optimism gets hard

- **Concurrent mutations.** If the user likes, unlikes and likes again quickly, three requests overlap. A per-request snapshot can roll back to a state that a later mutation already changed. Solutions: serialize mutations per entity, roll back only the specific change (apply the inverse rather than restoring a whole snapshot), or always refetch the authoritative value after the last mutation settles.
- **Server-assigned values.** Creating a comment optimistically needs a temporary client id; on success, replace it with the server id and update any references. Keys must change carefully so React does not remount the item and lose focus.
- **Ambiguous outcomes.** A timeout does not tell you whether the server applied the change. Retrying a non-idempotent request can duplicate it, so mutations that can be retried carry an **idempotency key**, and after an ambiguous failure the client refetches the authoritative state rather than guessing.
- **Validation on the server.** If the server may reject for business reasons (out of stock, permission denied), optimism shows a success that is then retracted, which is confusing for important actions.

| Good fit for optimism | Poor fit |
|---|---|
| Likes, reactions, toggles, reordering a personal list | Payments, orders, anything with money |
| Adding a comment or a to-do | Actions the server often rejects |
| Marking as read | Irreversible or externally visible actions (sending an email) |

For poor fits, show a pending state instead: disable the button, show progress, and update on confirmation. Offline-first apps extend optimism into a persisted **queue** of pending mutations replayed on reconnect ([[b6-offline-queue]]). See [[b4-optimistic-ui]] for the React-level mechanics.

## Derived vs normalized state {#b6-derived-normalized}

Two habits keep stored state small and consistent: **derive** anything that can be computed, and **normalize** entities that appear in several places.

### Derived state

**Derived state** is a value computed from other state: a cart total from items, a filtered list from items plus a filter, a percentage from counts, `isValid` from form fields. The rule is to **compute it on read instead of storing it**. Storing a derived value creates a second source of truth that must be updated every time its inputs change, and the day someone forgets, the UI shows a total that does not match the items.

```jsx title="Store inputs, derive outputs"
// Wrong: total is stored and must be kept in sync by hand.
// const [total, setTotal] = useState(0);

function Cart() {
  const [items, setItems] = useState([
    { id: "a", price: 20, qty: 1 },
    { id: "b", price: 5, qty: 3 },
  ]);
  // Right: derived during render, always consistent with items.
  const total = items.reduce((sum, i) => sum + i.price * i.qty, 0);
  return (
    <div>
      <p>Total: ${total}</p>
      <button onClick={() =>
        setItems((xs) => xs.map((i) => (i.id === "b" ? { ...i, qty: i.qty + 1 } : i)))}>
        Add another B
      </button>
    </div>
  );
}
```

Deriving during render is usually cheap. If a derivation is expensive (filtering and sorting 50,000 rows), memoize it with `useMemo` or a memoized selector (Reselect's `createSelector` in Redux), or rely on the React Compiler's automatic memoization ([[b4-react-compiler]]); memoization caches the derived value but still has one source of truth. The same idea applies to the URL: the filtered list is derived from server data plus URL state, not stored anywhere.

A common mistake is "syncing" state with an effect: `useEffect(() => setFiltered(items.filter(...)), [items, filter])`. This renders twice (once stale, once correct) and adds a state variable that only mirrors others. Compute it directly instead ([[b4-when-not-effects]]).

### Normalized state

**Normalization** means storing each entity once, in a lookup table keyed by id, and referring to it by id everywhere else. It is the same idea as normalization in relational databases. API responses are often nested: a list of posts, each with an embedded `author` object. If the same author appears on 20 posts, a nested store holds 20 copies, and renaming the author means finding and updating all of them; miss one and the screen disagrees with itself.

```js title="normalize.js"
const response = [
  { id: "p1", title: "Intro", author: { id: "u1", name: "Ada" } },
  { id: "p2", title: "Follow-up", author: { id: "u1", name: "Ada" } },
];

function normalize(posts) {
  const users = {};
  const postsById = {};
  for (const p of posts) {
    users[p.author.id] = p.author;
    postsById[p.id] = { id: p.id, title: p.title, authorId: p.author.id };
  }
  return { users, posts: postsById, postIds: posts.map((p) => p.id) };
}

let state = normalize(response);
// Renaming the user is now one write, and every post sees it.
state = { ...state, users: { ...state.users, u1: { id: "u1", name: "Ada L." } } };

// Derived data is computed on read, never stored.
const visiblePosts = (s) =>
  s.postIds.map((id) => ({ ...s.posts[id], author: s.users[s.posts[id].authorId].name }));
console.log(visiblePosts(state));
```

```output
[
  { id: 'p1', title: 'Intro', authorId: 'u1', author: 'Ada L.' },
  { id: 'p2', title: 'Follow-up', authorId: 'u1', author: 'Ada L.' }
]
```

The normalized shape has three parts: entity tables (`users`, `posts`), and an **ordered list of ids** (`postIds`) for the view. Keeping order separate from entities matters: the same post can appear in "latest", "search results" and "bookmarks" lists while being stored once, and updating it updates all three views. Updates are also cheaper in an immutable store: changing one entity copies one table entry instead of the whole nested path. Redux Toolkit's `createEntityAdapter` generates this shape, and GraphQL clients such as Apollo normalize their caches automatically by `__typename` and id.

Normalization has a cost. Reads need a join step (the selector above), and for data that is only ever displayed in one place and refetched as a whole, it is unnecessary. Document-style query caches (TanStack Query, SWR) do **not** normalize: each query key stores its response as returned, and consistency comes from **invalidating** related keys after a mutation, or updating them with `setQueryData`. That is simpler and usually sufficient; normalization pays off when the same entity is edited and displayed in many places at once, such as a chat app, a kanban board or a collaborative editor.

| | Nested (as returned) | Normalized |
|---|---|---|
| Reads | Direct | Need a join via ids |
| Updates to a shared entity | Every copy must be found | One write |
| Consistency across views | By invalidation and refetch | Automatic |
| Best for | Read-mostly screens, query caches | Highly interactive, entity-heavy apps |

## How it works internally

When you put the pieces together, a request through a well-architected screen flows like this. The router parses and validates URL state. Those values form a query key. The query cache returns cached data immediately if present (possibly stale) and starts a refetch if needed, deduplicating with any identical in-flight request. Components select the slice they need and derive display values during render. A user mutation goes through the owner's operation: it may apply an optimistic change to the cache, send the request with an idempotency key, then confirm, roll back or invalidate. Throughout, a request **generation** or `AbortSignal` ensures a late response for an old key never writes into the cache entry for the current key ([[b4-request-race-conditions]]).

```mermaid title="State flow for a filtered list with mutations"
sequenceDiagram
  participant URL as URL state
  participant C as Component
  participant Q as Query cache
  participant S as Server
  URL->>C: category=shoes&page=2
  C->>Q: useQuery(["products", filters])
  Q-->>C: cached data (stale ok)
  Q->>S: GET /products?category=shoes&page=2
  S-->>Q: fresh data
  Q-->>C: re-render with fresh data
  C->>Q: mutate like(p7): optimistic write + snapshot
  Q->>S: POST /likes (idempotency key)
  S-->>Q: 200 OK
  Q->>S: invalidate and refetch affected keys
```

## In real systems

A typical modern React stack uses a router (React Router, Next.js, TanStack Router) for URL state, TanStack Query, SWR, RTK Query or Apollo for server state, `useState`/`useReducer` for local state, and Context or Zustand for the small remainder of shared client state; Redux Toolkit remains common in larger codebases and is a good fit when much client-owned state needs strict, traceable updates (devtools, time travel). Server Components and frameworks such as Next.js move some server state to the server entirely, so the client never caches it ([[b4-server-components]]). Teams that adopt this split usually find that their global store shrinks dramatically, because most of what it held was a hand-built server cache.

## Trade-offs and alternatives

- **One global store** gives a single place to look and powerful devtools, but mixes lifetimes, invites copying server state and makes every feature depend on one file. It suits apps whose state is mostly client-owned (editors, games).
- **Query cache plus local state** removes most global state, but cross-cutting client state still needs a home, and cache invalidation rules must be designed.
- **URL state** gives shareability and back-button behaviour for free, but every parameter is public, user-editable, and must be validated; overusing it creates long, fragile URLs.
- **Optimistic updates** improve perceived speed but add rollback logic and can mislead users on failure-prone actions.
- **Normalization** gives consistency for shared entities at the cost of join logic and more code; invalidation-based document caches are simpler for most apps.

## Common mistakes

> [!MISTAKE] Copying server data into local state
> `const [user, setUser] = useState(queryData)` takes a copy once and never sees later refetches. Either render from the query directly or, for an edit form, treat the copy explicitly as a draft that is reset when the source id changes.

- **Storing derived values** such as totals, filtered lists or `isEmpty`, then forgetting to update them.
- **Filters only in memory**, so refresh and shared links lose them.
- **Global store for route-scoped state**, leaking a previous visit's selection into the next.
- **Not clearing caches on logout**, briefly showing another user's data.
- **Optimistic updates without cancelling in-flight refetches**, so an older refetch overwrites the optimistic value and the UI flickers back.
- **Retrying non-idempotent mutations** after a timeout, creating duplicates.

## Interview perspective

**"Where would you keep the state for an e-commerce listing page?"** Classify: filters, sort and page in the URL; products in the query cache keyed by those params; the filter drawer's open state local; the cart in a checkout-owned client store with operations; the theme in shared client state. Mention validation of URL params and cache clearing on logout.

**"How do you keep the UI correct after a mutation?"** Options: optimistic update with snapshot rollback, invalidation and refetch of affected keys, or direct cache updates from the response. Discuss concurrency and idempotency.

**"When would you normalize?"** When the same entity is shown and edited in many views at once; otherwise prefer invalidation. Strong candidates name the cost (join selectors) as well as the benefit.

## Practice

1. List every piece of state on a page you use daily (an email inbox, a store) and classify each as server, URL, local or shared client state.
2. Convert the `createCartStore` example into a React hook using `useSyncExternalStore` and render the item count.
3. Extend the optimistic-like example so three rapid clicks never roll back to a state another click already changed.
4. Normalize a response of comments with embedded authors and replies, then write a selector that rebuilds the view for one thread.

```quiz
Q: A product search page keeps its filters in a global store only. What is the most user-visible problem?
- [ ] Filters render more slowly
- [x] Refreshing the page or sharing the link loses the filters
- [ ] The store cannot hold arrays
- [ ] Server responses cannot be cached
> Filters are something users expect to survive refresh, the back button and sharing, which is the definition of URL state. In-memory state is lost on refresh and is not part of the link. Performance and caching are not the core issue.
```

```quiz
Q: Why save a snapshot before applying an optimistic update?
- [ ] To send it to the server as part of the request
- [x] To restore the previous state if the request fails
- [ ] To make the update render faster
- [ ] Because React requires it for state updates
> The optimistic change is a guess about what the server will accept. If the request fails, the UI must return to the last confirmed state; the snapshot is that state. It is not sent to the server and has nothing to do with React's rendering rules.
```

```quiz
Q: The same author object appears embedded in 30 posts in a client store, and renaming the author leaves some posts showing the old name. What fixes this at the root?
- [ ] Re-render all posts after a rename
- [ ] Store the author name in `localStorage`
- [x] Normalize: store authors once by id and reference them from posts
- [ ] Deep-clone the posts on every update
> Thirty embedded copies are thirty sources of truth, and any update that misses one leaves the UI inconsistent. Storing each author once and referencing it by id makes the rename a single write that every post reads. Re-rendering does not help if the stored data is still stale.
```

## Quick revision {#quick-revision}

- Four kinds of state: server (query cache), URL (search params), local (`useState`), shared client (context or small store). Assign each to the smallest correct owner.
- Server state is a cache of someone else's truth: keys, dedupe, refetch, invalidate. Never copy it into client stores; edit through drafts and mutations.
- URL state: anything that should survive refresh or be shared. Validate it; keep secrets and personal data out.
- Clear or user-key caches on identity change.
- Store boundaries: split by feature, single writer, operations not setters, selectors for reads, scope matches lifetime.
- `getSnapshot` + `subscribe` with immutable updates is the shape `useSyncExternalStore` consumes.
- Optimistic UI: snapshot, apply, send, confirm or roll back, then invalidate. Cancel in-flight refetches first. Use idempotency keys. Avoid for money and failure-prone actions; React 19 `useOptimistic` for component-level cases.
- Derived state: compute on read; memoize if expensive; no effect-based syncing.
- Normalized state: entity tables by id plus ordered id lists; one write per entity update; costs a join. Document caches use invalidation instead.

## Key takeaways {#key-takeaways}

- State architecture is about ownership: every value has one owner, one write path and a known lifetime.
- Separating server, URL, local and shared client state removes most of what used to live in global stores.
- URL state makes views shareable and refresh-safe, and the URL then drives server-state query keys.
- Optimistic updates trade a little complexity for speed and must always have a rollback path and safe retries.
- Derive what you can compute, and normalize entities that are shared and edited across many views.
