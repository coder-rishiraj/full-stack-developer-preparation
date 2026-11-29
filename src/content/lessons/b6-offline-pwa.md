---
summary: An offline strategy decides what a web app can still do when the network is slow or gone — which screens load from a local cache, which actions are queued for later, and how the user is told. You will learn how service workers intercept requests, how to choose a caching strategy per resource, and how to build an offline outbox with sync and conflict handling.
difficulty: advanced
minutes: 55
objectives:
  - Explain the service worker lifecycle and how updates reach users
  - Choose between cache-first, network-first, stale-while-revalidate and network-only for each type of request
  - Design an offline outbox in IndexedDB with idempotent replay and ordered sync
  - Design conflict detection and conflict UI for edits made offline
  - Describe what makes a web app installable as a Progressive Web App and the platform limits involved
---

## Introduction

A field engineer fills in an inspection form in a basement with no signal. A commuter opens a notes app in a tunnel. A shopper on a flaky train connection taps "Add to cart" and the request hangs for 30 seconds. In all three cases a normal web app fails: the page will not load, or the action spins and then errors, and the user's work may be lost.

An **offline strategy** is the plan for what the app does in those moments. It answers three questions. What can the user still *see* — which pages and data load from a local copy? What can the user still *do* — which actions are saved locally and sent later? And what does the user *know* — how does the UI explain that something is pending, stale or in conflict? "Offline" is a spectrum: fully disconnected, but also slow, intermittent and "connected to Wi-Fi with no internet", which is often worse because requests hang instead of failing fast.

The browser features that make this possible are the **service worker** (a script that sits between the page and the network), the **Cache Storage API** (for responses) and **IndexedDB** (for structured data and queued actions). A **Progressive Web App (PWA)** combines these with a web app manifest so the app can be installed and launched like a native one. This lesson takes the design view; the browser mechanics are in [[b3-service-workers]] and [[b3-indexeddb]].

## Before you start

- [[b3-service-workers]] — what a service worker is and how it is registered.
- [[b3-sw-cache-api]] — the Cache Storage API used to store responses.
- [[b3-indexeddb]] — the browser database used for app data and the outbox.
- [[b6-caching]] — HTTP and API caching, which offline caching builds on.
- [[b4-optimistic-updates]] — showing an action as done before the server confirms it.

## The intuition

Think of a travelling salesperson with a paper order book. In town, they phone each order in immediately. On a remote road, they write orders in the book and phone them in when they reach a signal — in the order they were written, each with an order number so the office does not enter one twice if the call drops halfway. They also carry last week's price list; it might be out of date, so they check it when they can, and if a price changed they sort it out with the customer.

The service worker is the salesperson's habit of checking the book before making a call. The cached app shell and data are the price list. The outbox is the order book. Order numbers are idempotency keys, and "sort it out with the customer" is conflict handling. The analogy breaks in one place: the browser, not the salesperson, decides when the book can be thrown away — browsers may evict stored data under storage pressure, so an offline design must survive that too.

## Service Worker Caching Strategies {#b6-sw-strategy}

A **service worker** is a JavaScript file that the browser runs in the background, separate from any page, for a given origin and path **scope**. Once installed, it receives a `fetch` event for every request the pages in its scope make — the HTML document, scripts, images, API calls — and can answer each one from a cache, from the network, or from code. A **caching strategy** is the rule the service worker applies to a class of requests: where to look first, and what to do when that fails. Choosing the right strategy per resource is the core design decision for offline support.

### The lifecycle and why updates are tricky

A page registers the worker with `navigator.serviceWorker.register('/sw.js')`. Service workers require HTTPS (with `localhost` allowed for development), because a script that can intercept every request is powerful. The browser then runs the worker's `install` event, where it typically **precaches** the app shell — the HTML, CSS, JavaScript and icons needed to start the app. Next comes `activate`, where it usually deletes caches left by older versions. From then on, it handles `fetch` events.

The subtle part is updating. When you deploy a new `sw.js`, the browser installs it alongside the old one, but the new worker **waits** until every tab controlled by the old one is closed — so that two versions never serve the same app at once. A user who keeps a tab open for a week keeps the old version for a week. Two APIs shorten this: `self.skipWaiting()` makes the new worker activate immediately, and `clients.claim()` makes it take control of open pages. Using them is safe only if the old page can work with the new worker's caches; otherwise a page running old JavaScript may request chunks the new cache no longer has. A common product pattern is to detect the waiting worker and show "A new version is available — Reload", calling `skipWaiting()` only when the user agrees.

```mermaid title="Service worker lifecycle"
stateDiagram-v2
  [*] --> Installing: register / new sw.js found
  Installing --> Waiting: precache done
  Waiting --> Activating: old tabs closed or skipWaiting()
  Activating --> Active: old caches cleaned
  Active --> [*]: replaced by newer version
  Installing --> Redundant: install failed
```

### The five strategies

| Strategy | How it works | Use for | Risk |
|---|---|---|---|
| **Cache first** | Return the cached response; go to the network only on a miss | Hashed static assets, fonts, icons | Serves outdated content if used for anything that changes at the same URL |
| **Network first** | Try the network; on failure (or after a timeout), fall back to cache | HTML pages, API data where freshness matters | Slow networks make users wait for the timeout |
| **Stale-while-revalidate** | Return the cached copy immediately and update the cache from the network in the background | Avatars, non-critical API data, article lists | Users see one-visit-old content |
| **Network only** | Always use the network | Payments, authentication, analytics beacons | No offline support at all |
| **Cache only** | Only use the cache | Precached app-shell files | Fails if the file was not precached |

The choice follows from the same question as all caching: how harmful is stale data, and does the URL change when the content changes? Hashed bundles never change at the same URL, so cache-first is safe and fastest. The HTML document references the current bundles and may contain fresh data, so network-first with a cache fallback keeps users current online and still lets the app start offline. A list of articles can be a little old, so stale-while-revalidate gives instant display. A payment must never be answered from a cache.

For network-first, add a **timeout** (say three seconds). Without one, a "connected but no internet" network can hang the request for tens of seconds before failing, which is worse than being plainly offline. Also provide an **offline fallback page**: when a navigation fails and nothing is cached for that URL, return a precached `/offline.html` that explains the situation rather than the browser's error page.

### A worker with per-route strategies

The fragment below is a service worker file (`sw.js`). It only runs in a browser as a registered service worker, so it was not executed for this lesson; it uses the standard Service Worker and Cache Storage APIs.

```js title="sw.js"
const VERSION = 'v42';
const SHELL = `shell-${VERSION}`;
const RUNTIME = `runtime-${VERSION}`;
const SHELL_FILES = ['/', '/offline.html', '/assets/app.3f9a1c.js', '/assets/app.8d2e.css'];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(SHELL).then((cache) => cache.addAll(SHELL_FILES)));
});

self.addEventListener('activate', (event) => {
  // Delete caches from older versions so storage does not grow forever.
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => !k.endsWith(VERSION)).map((k) => caches.delete(k))),
    ),
  );
});

async function cacheFirst(request) {
  return (await caches.match(request)) ?? fetch(request);
}

async function networkFirst(request, timeoutMs) {
  const cache = await caches.open(RUNTIME);
  try {
    const timeout = new Promise((_, reject) =>
      setTimeout(() => reject(new Error('timeout')), timeoutMs));
    const response = await Promise.race([fetch(request), timeout]);
    if (response.ok) cache.put(request, response.clone());
    return response;
  } catch {
    return (await cache.match(request)) ?? (await caches.match('/offline.html'));
  }
}

async function staleWhileRevalidate(request) {
  const cache = await caches.open(RUNTIME);
  const cached = await cache.match(request);
  const network = fetch(request).then((response) => {
    if (response.ok) cache.put(request, response.clone());
    return response;
  });
  return cached ?? network;
}

self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== location.origin) return; // let the browser handle it

  if (url.pathname.startsWith('/assets/')) event.respondWith(cacheFirst(request));
  else if (request.mode === 'navigate') event.respondWith(networkFirst(request, 3000));
  else if (url.pathname.startsWith('/api/articles')) event.respondWith(staleWhileRevalidate(request));
  // Everything else (auth, payments, other APIs) falls through to the network.
});
```

Walk through the important choices. Cache names include the version, so `activate` can delete everything from older versions. Only same-origin `GET` requests are intercepted; `POST` requests cannot be stored in Cache Storage and are handled by the outbox in the next section. Each successful network response is `clone()`d before caching because a response body can only be read once. In the stale-while-revalidate branch, a background fetch failure while a cached copy was returned would surface as an unhandled rejection in real code; production workers add a `.catch`. Not returning from the listener (`return;` without `respondWith`) means the browser performs the request normally. Libraries such as Workbox package these strategies, precache manifests generated at build time, and expiry plugins, so most teams configure rather than hand-write them.

### Data offline, not just pages

A cached HTML shell that renders "No data" offline is only half a solution. For data the user needs offline — their notes, today's inspection jobs, the last viewed messages — store structured records in IndexedDB rather than relying on cached API responses. IndexedDB can be queried, updated record by record and modified while offline, which Cache Storage cannot. A common design persists the query cache ([[b6-api-swr]]) or a local database, renders from it first, and syncs with the server in the background.

### Storage limits and eviction

Browser storage is generous but not unlimited, and by default it is **best effort**: under storage pressure the browser may delete an origin's data, typically the least recently used origin first. `navigator.storage.estimate()` reports usage and quota; `navigator.storage.persist()` requests persistent storage that is not evicted automatically (browsers decide whether to grant it). Safari has an additional policy: script-writable storage for a site may be deleted after seven days of browser use without user interaction with that site, unless the web app was added to the Home Screen. An offline design must therefore treat local data as a cache that can vanish, and never as the only copy of user work for long.

> [!IMPORTANT] Never cache personalised responses blindly
> A service worker cache is per origin, not per user. If two people share a device and one logs out, cached API responses and IndexedDB data from the first account must be cleared on logout, or the second user may see them.

## Offline Queue, Sync & Conflict UI {#b6-offline-queue}

Reading offline is about caches. Writing offline needs an **offline queue** (often called an **outbox**): a durable, ordered list of actions the user performed while disconnected, stored locally and sent to the server when the connection returns. **Sync** is the process of replaying that queue. **Conflict handling** decides what happens when the server's data changed in the meantime, and the **conflict UI** is how the user is shown and asked about it. Together they turn "your change could not be saved" into "your change is saved on this device and will be sent".

### The outbox

When the user performs an action — creates a note, edits a field, ticks a checklist item — the app does three things at once: it updates local state optimistically so the UI reflects the change, it writes a **command** to the outbox in IndexedDB, and it tries to send it. Each command carries an **idempotency key** generated on the client (a UUID), the operation and its payload, and usually the version of the record it was based on. Storing commands in IndexedDB rather than memory means they survive a reload, a crash or the browser closing.

The key property the server must provide is **idempotency** ([[d4-idempotency]]): if it receives the same key twice, it applies the command once and returns the same result. This matters because the most dangerous failure is not "request failed" but "request succeeded and the response was lost". The client cannot tell the difference, so it must retry, and the retry must be harmless.

```js title="outbox.js"
// An offline outbox: commands are stored with an idempotency key and replayed in order.
function createOutbox(send) {
  const queue = []; // in a real app this lives in IndexedDB so it survives reloads

  function enqueue(type, payload) {
    const command = { id: crypto.randomUUID(), type, payload, attempts: 0 };
    queue.push(command);
    return command.id;
  }

  async function flush() {
    while (queue.length > 0) {
      const command = queue[0];
      try {
        const result = await send(command);
        queue.shift();
        console.log(`sent ${command.type}: ${result}`);
      } catch (err) {
        command.attempts++;
        console.log(`paused on ${command.type} (${err.message}), ${queue.length} left`);
        return; // keep order: later commands may depend on this one
      }
    }
  }

  return { enqueue, flush, size: () => queue.length };
}

// A fake server that remembers idempotency keys, so a replayed command is not applied twice.
let online = false;
let loseNextResponse = false; // simulates a timeout after the server already did the work
const seen = new Set();
async function send(command) {
  if (!online) throw new Error('offline');
  if (seen.has(command.id)) return 'already applied';
  seen.add(command.id);
  if (loseNextResponse) { loseNextResponse = false; throw new Error('response lost'); }
  return 'applied';
}

(async () => {
  const outbox = createOutbox(send);
  outbox.enqueue('createNote', { text: 'Buy milk' });
  outbox.enqueue('editNote', { text: 'Buy oat milk' });
  await outbox.flush();
  online = true;
  loseNextResponse = true;
  await outbox.flush();
  await outbox.flush();
  console.log('queued:', outbox.size());
})();
```

```output
paused on createNote (offline), 2 left
paused on createNote (response lost), 2 left
sent createNote: already applied
sent editNote: applied
queued: 0
```

The first flush fails because the device is offline; both commands stay queued. On the second flush the server applies `createNote` but the response is lost, so the client cannot know it succeeded and keeps the command. On the third flush it retries; the server recognises the idempotency key and answers "already applied" instead of creating a duplicate note, and then `editNote` goes through. The queue stops at the first failure rather than skipping ahead, because `editNote` depends on the note existing; sending it first would fail or edit the wrong thing.

### When to sync

The app should attempt to flush the outbox when it starts, when the browser fires the `online` event, when the tab becomes visible again, and periodically with backoff while items remain (see [[b6-reconnect-backoff]] for jittered retry). `navigator.onLine` is only a hint: `true` means a network interface is up, not that the server is reachable, so the real test is whether a request succeeds.

The **Background Sync API** lets a page ask the service worker to run a `sync` event when connectivity returns, even if the tab has been closed. It is supported in Chromium-based browsers but not in Safari or Firefox at the time of writing, so it can only be an enhancement on top of in-page syncing, never the only mechanism.

Errors need classification. A network failure or a `503` is **retryable**: keep the command and back off. A `400` (invalid data) or `403` (no permission) is **permanent**: retrying will never succeed, so remove the command from the queue, roll back the optimistic change and tell the user. A `409 Conflict` needs conflict handling.

### Detecting conflicts

A conflict happens when the user edited a record offline while someone else (or the same user on another device) changed it on the server. To detect it, every record carries a **version** — a counter or an ETag — and every edit command includes the version it was based on. The server applies the edit only if the version still matches (optimistic concurrency); otherwise it answers `409` with the current server version. HTTP has a standard form of this: send `If-Match: "<etag>"` and receive `412 Precondition Failed` if it no longer matches.

### Resolving conflicts

There are several resolution strategies, and the right one depends on the data:

| Strategy | How it works | Fits | Cost |
|---|---|---|---|
| **Last write wins** | The latest write replaces the earlier one | Low-value settings, presence | Silently loses one user's change |
| **Field-level merge** | Merge if the two edits touched different fields | Forms, records with independent fields | Still needs a rule when the same field changed |
| **Domain rules** | Business logic decides (e.g. stock can't go negative; additions to a set are unioned) | Carts, checklists, counters | Must be designed per entity |
| **Ask the user** | Show both versions and let the user choose or combine | Documents, notes, important records | Interrupts the user |
| **CRDTs / OT** | Data structures that merge concurrent edits automatically | Collaborative text and drawings | Significant complexity ([[d10-docs-ot-crdt]]) |

"Last write wins" is tempting because it needs no UI, but on an offline device "last" is ambiguous — the edit made earlier but synced later would overwrite the newer one — and the losing change disappears without a trace. For anything a user would be upset to lose, prefer a merge with a fallback to asking.

### Conflict and pending UI

The UI has to make three states visible without alarming the user. **Pending**: an item saved locally but not yet sent — shown with a subtle marker such as a clock icon or "Saving…", and a global indicator such as "3 changes waiting to sync" while offline. **Failed**: an item the server rejected — shown inline with the reason and an action (edit, retry, discard). **Conflict**: an item changed in two places — shown with both versions side by side, the differing fields highlighted, and clear choices ("Keep mine", "Keep theirs", or edit a merged version). Never discard the user's offline work silently; at minimum keep a copy they can recover.

Other details matter for trust. Warn before the user signs out with unsynced changes, since logout should clear local data. Show when cached data was last updated. Disable actions that genuinely cannot work offline (such as payment) with an explanation, rather than letting them fail. Announce sync status changes through a polite live region for screen-reader users.

```mermaid title="Lifecycle of an offline edit"
stateDiagram-v2
  [*] --> Pending: user edits (saved locally)
  Pending --> Synced: server accepts
  Pending --> Pending: network error, retry with backoff
  Pending --> Failed: 400 / 403
  Pending --> Conflict: 409 / 412
  Conflict --> Pending: user resolves
  Failed --> Pending: user edits and retries
  Failed --> [*]: user discards
  Synced --> [*]
```

## Making it a Progressive Web App

A **Progressive Web App** is a web app that can be installed and behaves like an application: its own window, an icon on the home screen or desktop, and fast, offline-capable startup. Installability needs HTTPS and a **web app manifest** (a JSON file linked from the HTML) with at least a name, icons, a `start_url` and a `display` mode such as `standalone`; Chromium browsers historically also required a service worker with a fetch handler, a requirement Chrome has relaxed in recent versions. Installation is a progressive enhancement: the same site works in a normal tab. Platform support differs — notably, on iOS, web push notifications work only for web apps added to the Home Screen (since iOS 16.4) — so check current support for the features you rely on.

## In real systems

Notes and task apps keep a full local database in IndexedDB, render from it, and sync an outbox with idempotent commands and per-record versions. Field-service and inspection apps precache the forms and the day's jobs at the start of a shift and queue submissions. News and documentation sites use cache-first for assets, network-first with a timeout for pages, and an offline page that lists previously read articles. E-commerce sites usually support offline browsing of cached pages but keep checkout network-only. Most teams build with Workbox or a framework plugin rather than writing service workers by hand, and keep a "kill switch" — a minimal service worker that unregisters itself — ready in case a bad worker is deployed, because a broken service worker can keep serving a broken app.

## Trade-offs and alternatives

Offline support adds real complexity: service worker update logic, cache versioning, a local database schema that must migrate, an outbox, conflict rules and new UI states. A buggy service worker is harder to fix than a buggy page because it controls what the browser loads. Cache-first gives speed but risks staleness; network-first gives freshness but waits on slow networks. Asking users to resolve conflicts preserves data but interrupts them; automatic strategies are smoother but can lose or garble changes. For many apps, a light approach — offline fallback page, cached shell and assets, and a clear "You're offline" banner — is enough; full offline editing is worth it when users genuinely work without connectivity.

## Common mistakes

- **Cache-first for HTML or unversioned files.** Users stay on old content indefinitely. Use network-first for documents; cache-first only for hashed assets.
- **No timeout on network-first.** Flaky networks hang for a long time. Fall back to cache after a few seconds.
- **Calling `skipWaiting()` unconditionally.** Old pages may request files the new worker deleted. Prompt for reload or make versions compatible.
- **Keeping queued actions only in memory.** A reload loses them. Store the outbox in IndexedDB.
- **Retrying without idempotency keys.** A lost response leads to duplicate records. Generate a key per command on the client.
- **Relying on Background Sync alone.** It is Chromium-only. Sync from the page as well.
- **Silent last-write-wins.** Offline edits vanish. Detect conflicts with versions and surface them.
- **Not clearing local data on logout.** The next user of the device sees the previous user's data.

## Interview perspective

Offline questions often arrive as a follow-up: "the field team works without signal — what changes?" A strong answer separates reading from writing. For reading: a service worker with per-route strategies, the app shell precached, critical data in IndexedDB, and a fallback page. For writing: an IndexedDB outbox, client-generated idempotency keys, ordered replay, error classification, version-based conflict detection and a conflict UI. Expect probes such as "how do you ship an update to a service worker?" (waiting state, `skipWaiting` with a reload prompt, versioned caches), "what if the browser deletes your storage?" (treat local data as a cache, sync promptly, request persistence), and "how do you avoid duplicate orders when the user taps Submit offline and then again online?" (one idempotency key per user action).

```quiz
Q: Which strategy best suits the HTML document of an app that should load offline but show fresh content when online?
- [ ] Cache first
- [x] Network first with a timeout, falling back to the cached copy or an offline page
- [ ] Network only
> Network first keeps users current whenever the network works, and the cache fallback lets the app start offline. A timeout prevents hanging on bad connections. Cache first would keep serving an old document, and network only gives no offline support.
```

```quiz
Q: An outbox command's request reached the server and was applied, but the response was lost. What makes the client's retry safe?
- [ ] Waiting longer before retrying
- [ ] Checking `navigator.onLine` before sending
- [x] A client-generated idempotency key that lets the server recognise the command and not apply it twice
> The client cannot tell a lost response from a failed request, so it must retry. With an idempotency key, the server returns the earlier result instead of creating a duplicate. Waiting or checking `navigator.onLine` does nothing to prevent double application.
```

```quiz
Q: Why does a newly deployed service worker often not take effect until the user closes all tabs?
- [ ] Browsers only check for updates once a day
- [x] The new worker waits so that two versions never control open pages at the same time, unless `skipWaiting()` is called
- [ ] Service workers can only be installed on first visit
> After installing, the new worker enters a waiting state while pages controlled by the old one remain open, to avoid mixing versions. `skipWaiting()` and `clients.claim()` override this, which is safe only if old pages work with the new caches.
```

## Practice

1. For a recipe app, list each request type (pages, images, recipe API, search API, login, analytics) and choose a service-worker strategy for each, with a one-line reason.
2. Extend `createOutbox` to classify errors: retry network errors with backoff, drop and report `400`/`403`, and move `409` commands into a `conflicts` list.
3. Design the conflict screen for a shared shopping list where one person ticked an item offline while another deleted it.
4. Write the update flow for a service worker that shows "New version available" and reloads only when the user clicks.

## Quick revision {#quick-revision}

- Offline = what users can see, what they can do, and what they are told; includes slow and "no internet" networks.
- Service worker: HTTPS, scope, `install` (precache) → waiting → `activate` (clean old caches) → `fetch`. Updates wait for old tabs unless `skipWaiting()` + `clients.claim()`; prefer a reload prompt.
- Strategies: cache first (hashed assets), network first with timeout (HTML, fresh data), stale-while-revalidate (tolerant data), network only (payments, auth), cache only (precached shell).
- Version cache names; delete old ones on activate; clone responses before caching; provide `/offline.html`.
- Data offline lives in IndexedDB; storage is best effort, can be evicted; `navigator.storage.persist()`; Safari may clear storage after 7 days without interaction unless installed.
- Outbox: commands in IndexedDB with client idempotency key, payload and base version; optimistic local update; ordered replay; stop at first failure.
- Sync triggers: start, `online`, visibility, periodic backoff; Background Sync is Chromium-only.
- Errors: network/5xx retry; 400/403 drop, roll back, inform; 409/412 conflict.
- Conflicts: versions or ETags with `If-Match`; resolve by last-write-wins, field merge, domain rules, user choice or CRDTs. Show pending, failed and conflict states; never discard work silently; clear data on logout.

## Key takeaways {#key-takeaways}

- Design offline behaviour separately for reading (caches and local data) and writing (an outbox).
- Pick a service-worker strategy per resource based on how harmful staleness is and whether the URL changes with content.
- Service worker updates wait for old tabs; manage them deliberately with versioned caches and a reload prompt.
- Every queued action needs a client-generated idempotency key, because lost responses force retries.
- Detect conflicts with record versions and show them to the user rather than silently overwriting.
