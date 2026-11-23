---
summary: Offline-first means designing a web app so that it works from local data first and treats the network as something that may or may not be there. You will learn the app-shell model, how to split caching between the Cache API and IndexedDB, how to queue writes with an outbox, and how to handle the conflicts and storage limits that come with it.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the difference between an online-first app with an offline fallback and an offline-first app
  - Design an app shell that is precached by a service worker and renders without the network
  - Choose where each kind of data lives (Cache API, IndexedDB, memory) and which caching strategy serves it
  - Implement an outbox that queues writes while offline and replays them safely with idempotency keys
  - Explain why navigator.onLine is unreliable and how to detect connectivity in practice
---

## Introduction

Most web apps are built **online-first**: every screen starts by asking the server for data, and when the network is missing the app shows an error or a spinner that never ends. "Offline" is treated as a rare failure. On real devices it is not rare. Phones move between Wi-Fi and cellular, trains pass through tunnels, conference Wi-Fi accepts a connection and then delivers nothing. The worst case is not *no* network — that fails fast — but a slow, flaky one, where each request hangs for many seconds before failing. Users call that state "Lie-Fi".

**Offline-first** flips the default. The app reads from data stored on the device first, renders immediately, and then talks to the network in the background to refresh what it shows and to send what the user changed. The network becomes an enhancement, not a precondition. The result is an app that works on a plane, *and* one that feels instant on a good connection, because the first paint never waits for a round trip.

This lesson builds on [[b3-service-workers]] (the worker that intercepts requests) and [[b3-service-worker-cache]] (the caching strategies). Here we put them together into an architecture: what to cache, where to keep data, how writes survive being offline, and what goes wrong.

## Before you start

- **Service workers** — registration, the install/activate/fetch events and the Cache API: [[b3-service-workers]].
- **Caching strategies** — cache-first, network-first and stale-while-revalidate: [[b3-service-worker-cache]].
- **IndexedDB** — the browser's transactional database, used for structured app data: [[b3-indexeddb]].
- **Promises and `async`/`await`**: [[b1-async-await]].

## The intuition

Think of a field notebook. A researcher in a remote area writes observations in the notebook as they happen; they do not need a satellite link to write. When they get back to base, they copy the new entries to the central archive and pick up any updates others made. If two people edited the same record, someone decides whose version wins.

That is the whole offline-first design in miniature. The notebook is local storage on the device; writing in it is always possible. Copying to base is **synchronisation**, which happens whenever connectivity allows. And the "two people edited the same record" problem is **conflict resolution**, which every offline-first app must answer in some way. The analogy stops working in one place: a browser can delete your notebook under storage pressure, which a real notebook does not do, so the app must never treat local data as the only copy of something important for long.

## The app shell model

An offline-first web app splits what it delivers into two parts:

- The **app shell**: the HTML, CSS, JavaScript, fonts and icons needed to draw the interface — navigation, layout, empty states. It changes only when you deploy.
- The **content**: the data shown inside the shell — messages, articles, products. It changes constantly and is often per user.

The shell is precached by the service worker in its `install` event and served cache-first: it is versioned with your deploys, so the cached copy is correct until the next version installs. Content is fetched separately, by JavaScript inside the shell, and stored in IndexedDB. A visit then goes: navigation answered from cache in milliseconds → shell renders → shell reads the last known content from IndexedDB and shows it → shell asks the network for updates and re-renders if anything changed.

```js title="sw.js"
const SHELL = 'shell-v7';
const SHELL_FILES = ['/', '/app.4c1e.js', '/app.91ad.css', '/offline.html'];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(SHELL).then((c) => c.addAll(SHELL_FILES)));
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.mode === 'navigate') {
    // Single-page app: every navigation renders the same shell.
    event.respondWith(caches.match('/').then((r) => r ?? fetch(request)));
    return;
  }
  if (SHELL_FILES.includes(new URL(request.url).pathname)) {
    event.respondWith(caches.match(request).then((r) => r ?? fetch(request)));
  }
  // Everything else (API calls) is left to the page's own logic.
});
```

Serving `/` for every navigation fits a single-page app whose client-side router renders the right screen. A site with server-rendered pages cannot do that, because each URL has different HTML; there the usual choice is network-first for navigations with a cached copy or a generic `/offline.html` as the fallback.

The file names contain content hashes (`app.4c1e.js`), so a new deploy produces new names and a new `sw.js`, which triggers a service worker update ([[b3-service-workers]] covers how updates roll out). Without hashes, a cache-first shell can serve a stale script indefinitely.

## Where each kind of data lives

The choice of storage is not a matter of taste; each has properties that fit some data and not others.

| Data | Store | Strategy | Why |
|---|---|---|---|
| App shell (HTML, JS, CSS, icons) | Cache API, precached | Cache-first | Versioned with deploys; correct until the next version |
| Static media seen while browsing | Cache API, runtime | Cache-first with an entry limit | Immutable once published; must not grow without bound |
| Frequently changing public data (feeds) | Cache API or IndexedDB | Stale-while-revalidate | Show something now, refresh in the background |
| User's own records (notes, drafts, todos) | IndexedDB | Read locally; sync with server | Needs queries, indexes, partial updates, transactions |
| Pending writes | IndexedDB (outbox) | Replay when online | Must survive closing the tab and the worker being stopped |
| Live, short-lived values (prices, presence) | Memory only | Network-only | A stale value is worse than none |

IndexedDB is the right home for structured data because the Cache API stores whole HTTP responses keyed by URL; it cannot update one field of one record or query "all notes tagged *work*". `localStorage` is unsuitable: it is synchronous (blocks the main thread), limited to a few megabytes of strings, and not available in service workers at all.

## Writes: the outbox pattern

Reading offline is the easy half. Writing offline means the user's action — sending a message, ticking a todo — must be accepted now and delivered later. The standard design is an **outbox**: a queue, stored in IndexedDB, of operations not yet confirmed by the server.

The flow is:

1. The user acts. The app applies the change to its local data immediately and shows it (often marked "sending…"). This is an **optimistic update**.
2. The app appends the operation to the outbox, with a unique **idempotency key**.
3. Whenever a send opportunity arises — page load, an `online` event, a successful request, a Background Sync event ([[b3-sw-background-sync]]) — the app flushes the outbox **in order**, removing each entry only after the server confirms it.

The idempotency key handles the hardest failure: the request reached the server and was applied, but the response was lost on the way back. From the client's point of view it failed, so it will retry. Without a key, the retry creates a duplicate message. With one, the server sees a key it has already processed and returns the earlier result instead of applying the operation twice.

The following model uses an array for the outbox and a `Map` for the server, so it runs anywhere; in an app both would be IndexedDB and a real API.

```js title="outbox-model.js"
// Outbox pattern: queue writes locally, replay them in order when the network returns.
const outbox = [];
let online = false;
let nextId = 1;
const server = new Map(); // idempotency key -> stored item

async function send(item) {
  if (!online) throw new Error('offline');
  if (!server.has(item.key)) server.set(item.key, item.text);
  return { ok: true };
}

function addTodo(text) {
  const item = { key: `todo-${nextId++}`, text };
  outbox.push(item);
  console.log('queued', item.key, `(outbox: ${outbox.length})`);
}

async function flush() {
  while (outbox.length > 0) {
    try {
      await send(outbox[0]);
      console.log('sent', outbox.shift().key);
    } catch (err) {
      console.log('flush stopped:', err.message, `(${outbox.length} left)`);
      return;
    }
  }
}

async function main() {
  addTodo('buy milk');
  addTodo('call Sam');
  await flush();
  online = true;
  await send({ key: 'todo-1', text: 'buy milk' }); // a retry that already reached the server
  await flush();
  console.log('server has', server.size, 'items:', [...server.values()]);
}
main();
```

```output
queued todo-1 (outbox: 1)
queued todo-2 (outbox: 2)
flush stopped: offline (2 left)
sent todo-1
sent todo-2
server has 2 items: [ 'buy milk', 'call Sam' ]
```

Walk through it. Both todos are queued while offline, and the first flush stops at the first failure without losing anything — the entry is removed only after `send` succeeds. Then the network returns, and the line marked "a retry" simulates the lost-response case: `todo-1` reaches the server once on its own. When the flush then sends `todo-1` again, the server recognises the key and does not store a duplicate, so it ends with exactly two items.

Stopping at the first failure preserves order, which matters when operations depend on each other ("create list", then "add item to list"). In a real app, generate keys with `crypto.randomUUID()` and distinguish failure kinds: a network error or 5xx means retry later; a 4xx such as "validation failed" will never succeed by retrying, so that entry must be surfaced to the user and removed, or it blocks the queue forever.

## Conflicts

When a user edits data offline that someone else (or the same user on another device) also edited, the server receives two versions. The app must have a rule:

- **Last write wins** — the later write replaces the earlier. Simple, and acceptable for data with one owner, such as personal settings. It silently loses the other edit.
- **Version checks** — each record carries a version number or `ETag`. The client sends the version it edited; the server rejects the write with `409 Conflict` (or `412 Precondition Failed` with `If-Match`) if the record has moved on, and the app asks the user or merges.
- **Merge by design** — model data so concurrent edits combine: append-only logs, sets where adds and removes commute, or Conflict-free Replicated Data Types (CRDTs), which libraries such as Yjs and Automerge implement for collaborative documents.

Choose per kind of data. A todo's "done" flag can be last-write-wins; a shared document needs merging; a bank transfer should not be done offline at all.

## Detecting connectivity

`navigator.onLine` and the `online`/`offline` window events look like the answer, but `navigator.onLine === true` only means the device has *some* network interface up. A laptop on hotel Wi-Fi behind a login page, or a phone with one bar, reports online while every request fails. Only `false` is reliable, and even it differs between browsers.

The robust approach is to treat **every request as possibly failing**: give requests a timeout (with `AbortSignal.timeout(ms)`), keep the outbox regardless of what `onLine` says, and use the `online` event only as a hint to try flushing sooner. Show connection state in the interface based on whether recent requests succeeded, not on the flag.

```js title="main.js (runs in the page)"
async function fetchWithTimeout(url, ms = 5000) {
  // Lie-Fi protection: give up on a hanging request and fall back to local data.
  return fetch(url, { signal: AbortSignal.timeout(ms) });
}

window.addEventListener('online', () => flushOutbox()); // a hint, not a guarantee
```

`flushOutbox` is the app's own flush function, as in the model above.

## Storage limits and eviction

Offline data lives in the origin's storage quota, shared by the Cache API and IndexedDB. Quotas are generous in current browsers (a large share of free disk in Chromium and Firefox), but data is **best-effort** by default: under storage pressure the browser may delete an origin's data entirely. Safari additionally deletes script-written storage for sites that have not been interacted with in seven days of browser use, unless the site is installed to the home screen.

Two APIs help. `navigator.storage.estimate()` reports usage and quota, so the app can trim old caches before hitting the limit. `navigator.storage.persist()` asks for **persistent** storage that is not evicted automatically; browsers grant or deny it based on their own heuristics (for example, an installed app or bookmarked site), and Firefox may ask the user. Design for eviction anyway: the outbox should be flushed promptly, and the app must cope with a cold start in which local data is gone.

## In real systems

Offline-first is common in email, notes, task, maps and field-work apps, and in documentation sites. Most use **Workbox** for the service worker side and either hand-written IndexedDB code or a library (`idb`, Dexie) for data. Sync engines — for example, the ones in Replicache, PouchDB/CouchDB or Firebase's offline persistence — package the outbox, versioning and conflict handling so that app code reads and writes locally and synchronisation happens underneath.

A good test regime includes DevTools' offline and throttling modes, but those simulate clean failure. Testing with a deliberately flaky proxy, or on a real phone on a weak signal, finds the "hangs for 30 seconds" bugs that clean offline never shows.

## Trade-offs and alternatives

Offline-first is significant engineering: two sources of truth, sync logic, conflict rules, migrations of local schemas, and storage that can vanish. It pays off when users genuinely work in poor connectivity or when perceived speed matters a lot. For a marketing site or a dashboard of live numbers, a lighter option is usually better: an **offline fallback page** served by the service worker for failed navigations, plus HTTP caching for assets. Between those extremes, "offline reading" (cache what was viewed, no offline writes) captures much of the value with no conflict problem at all.

## Common mistakes

- **Trusting `navigator.onLine`.** It reports an interface, not working connectivity. Use timeouts and request outcomes.
- **Removing outbox entries before the server confirms.** A crash or closed tab between "sent" and "confirmed" loses the write. Delete only after success.
- **Retrying without idempotency keys.** Lost responses then become duplicate orders or messages.
- **Letting a permanently failing entry block the queue.** Treat 4xx responses as final, show them to the user and move on.
- **Caching per-user API responses in a shared cache and never clearing it.** On a shared device the next user sees the previous user's data. Clear local data on sign-out.
- **Cache-first HTML without hashed assets.** Users get a stale shell forever, or a new shell pointing at scripts that are not cached.

## Interview perspective

**"How would you make this app work offline?"** A strong answer separates shell from data, names where each lives (precached Cache API versus IndexedDB), chooses a strategy per resource, and then — the part many candidates skip — addresses writes: outbox, idempotency, conflict policy, and what the user sees while changes are pending.

**"Why not just check `navigator.onLine` before each request?"** Because it is true on networks that do not work and does not help with slow responses; timeouts and retry are the real mechanism.

**Follow-up: "Two devices edit the same note offline. What happens?"** Describe the chosen conflict rule and its cost: last write wins loses data; version checks need UI; CRDTs merge automatically at the cost of complexity.

## Practice

1. Take a small notes app and add an app shell: precache the HTML, CSS and JS, and serve navigations from the cache. Verify it loads with DevTools set to offline.
2. Move the notes into IndexedDB and render from it before calling the API.
3. Implement the outbox with IndexedDB and `crypto.randomUUID()` keys. Kill the network mid-flush and confirm nothing is lost or duplicated.
4. Add a 5-second timeout to API calls and show a "working offline" indicator based on request outcomes.
5. Decide and justify a conflict rule for three fields: a note's title, its tag list, and its "archived" flag.

```quiz
Q: Why does an offline-first app need idempotency keys on queued writes?
- [ ] To compress the outbox in IndexedDB
- [x] Because a write may succeed on the server while its response is lost, so the client retries it
- [ ] Because the Cache API refuses POST requests without a key
- [ ] To make `navigator.onLine` accurate
> From the client's side, "request applied but response lost" looks identical to "request failed", so the client must retry. The key lets the server recognise the retry and avoid applying it twice. It has nothing to do with storage size, the Cache API (which never stores POSTs) or connectivity detection.
```

```quiz
Q: A phone shows full Wi-Fi bars on a hotel network that redirects everything to a login page. What does `navigator.onLine` report?
- [x] `true`, because a network interface is connected
- [ ] `false`, because requests to your API fail
- [ ] It throws until the login completes
- [ ] `undefined` in a service worker context
> `onLine` reflects whether the device has a network connection, not whether your server is reachable. Captive portals and weak signals leave it `true`. That is why apps rely on timeouts and request outcomes.
```

```quiz
Q: Where should a notes app store the user's notes for offline use?
- [ ] `localStorage`, because it is simple and persistent
- [ ] The Cache API, as one cached response per note URL
- [x] IndexedDB, because notes need queries, partial updates and access from the service worker
- [ ] In memory in the service worker
> IndexedDB is a transactional database available in pages and workers. `localStorage` is synchronous, small and unavailable in service workers; the Cache API stores whole HTTP responses keyed by URL; and service worker memory is lost every time the worker is stopped.
```

## Quick revision {#quick-revision}

- Offline-first: read local data first, render, then sync with the network; online-first with a fallback is the lighter alternative.
- App shell (HTML/CSS/JS) precached and served cache-first; hashed file names keep it consistent with deploys.
- Content and user data in IndexedDB; Cache API for responses keyed by URL; never `localStorage` for this.
- Strategies per resource: shell cache-first, media cache-first with limits, feeds stale-while-revalidate, live values network-only.
- Outbox: optimistic local update, queued operation with idempotency key, flush in order, delete only on confirmation, 4xx is final.
- Conflicts: last-write-wins, version checks (409/412), or mergeable data (CRDTs).
- `navigator.onLine` is unreliable when `true`; use timeouts (`AbortSignal.timeout`) and request outcomes.
- Storage is best-effort; `navigator.storage.estimate()` and `persist()`; Safari 7-day eviction for non-installed sites.

## Key takeaways {#key-takeaways}

- Offline-first treats the network as optional, which makes apps both usable offline and fast online.
- The shell comes from the service worker's precache; the data comes from IndexedDB; the network refreshes both in the background.
- Writes need an outbox in durable storage, idempotency keys, and a clear rule for failures that will never succeed.
- Every offline-capable app with shared data needs an explicit conflict policy.
- Connectivity must be inferred from real requests with timeouts, not from `navigator.onLine`.
- Local storage can be evicted, so local data is a working copy, not the system of record.
