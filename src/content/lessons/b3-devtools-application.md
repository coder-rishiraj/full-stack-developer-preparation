---
summary: The Application panel shows everything a page stores and installs in the browser — cookies, Web Storage, IndexedDB, Cache Storage, service workers and the web app manifest. You will learn to inspect and edit that state, clear it precisely, and debug service worker lifecycles and offline behaviour.
difficulty: intermediate
minutes: 45
objectives:
  - Inspect, edit and delete cookies, localStorage, sessionStorage and IndexedDB data for an origin
  - Explain cookie attributes shown in the panel and why a cookie may be blocked
  - Debug a service worker's install, waiting and activate states using the panel's controls
  - Use Offline, Update on reload and Bypass for network correctly when testing service workers
  - Clear site data selectively and check storage usage and quota
---

## Introduction

A page's state does not live only in JavaScript variables. Login sessions sit in cookies, user preferences in `localStorage`, offline data in IndexedDB, cached responses in Cache Storage, and a **service worker** may sit between the page and the network, answering requests from its own cache. Many "works on my machine" bugs come from this state: a stale cookie, an old service worker serving last week's JavaScript, a corrupted IndexedDB record.

The **Application panel** is where you see and control all of it. It lists storage by origin, lets you edit and delete individual entries, shows service worker status with buttons to update or unregister them, displays the web app manifest, and can clear everything an origin has stored in one click.

## Before you start

- **Cookies** — attributes like `HttpOnly`, `Secure` and `SameSite`. See [[b3-cookies]] and [[b3-cookie-attributes]].
- **Web Storage and IndexedDB** — what each stores and its limits. See [[b3-web-storage]], [[b3-indexeddb]] and [[b3-storage-comparison]].
- **Service workers** — lifecycle and fetch interception. See [[b3-service-workers]] and [[b3-sw-fetch-intercept]].
- **Same-origin policy** — storage is partitioned by origin. See [[b3-sop-storage-access]].

## The intuition

Think of each origin as a tenant with a storage unit in the browser's warehouse. The unit has several lockers: a small one with labelled tags that is shown to the server on every visit (cookies), a key–value shelf (localStorage), a temporary shelf cleared when the tab closes (sessionStorage), a filing cabinet with indexes (IndexedDB), and a crate of saved responses (Cache Storage). The service worker is the tenant's doorman, who can answer deliveries from the crate instead of sending them out. The Application panel is the warehouse manager's view: you can open any locker, read or change what is inside, and evict the doorman.

## Navigating the panel

The left sidebar is grouped into sections. Names vary slightly by version, but recent Chrome shows:

- **Application** — Manifest, Service workers, Storage (usage overview and Clear site data).
- **Storage** — Local storage, Session storage, Extension storage, IndexedDB, Cookies, Private state tokens, Interest groups, Shared storage, Cache storage, Storage buckets.
- **Background services** — Back/forward cache, Background fetch, Background sync, Bounce tracking mitigations, Notifications, Payment handler, Periodic background sync, Speculative loads, Push messaging, Reporting API.
- **Frames** — each frame's origin, security context and isolation status (for example whether it is cross-origin isolated).

Each storage entry is listed per origin, so a page with embedded iframes from other origins shows several. The **Back/forward cache** pane can test whether the page is eligible for bfcache and lists blockers ([[b3-bfcache-blockers]]).

## Storage Inspector (Cookies, LS, IDB) {#b3-devtools-storage-inspector}

The **storage inspector** is the part of the Application panel that displays and edits a site's client-side storage: cookies, `localStorage`, `sessionStorage` and IndexedDB, plus Cache Storage. It shows the stored data exactly as the browser holds it, which is often different from what your code assumes.

### Cookies

Select an origin under **Cookies** to see a table with one row per cookie. The columns map directly onto cookie attributes ([[b3-cookie-attributes]]):

| Column | Meaning |
|---|---|
| Name, Value | The cookie itself |
| Domain, Path | Which requests it is sent with ([[b3-cookie-domain-path]]) |
| Expires / Max-Age | `Session` for session cookies, otherwise a date |
| Size | Bytes of name plus value |
| HttpOnly | Not readable from `document.cookie` ([[b3-cookie-httponly]]) |
| Secure | Sent only over HTTPS |
| SameSite | `Strict`, `Lax`, `None`, or blank (treated as `Lax` by default in Chrome) |
| Partition Key | Set for partitioned (CHIPS) cookies, keyed to the top-level site |
| Priority | Chrome-specific eviction priority |

You can double-click a value to edit it, delete a single cookie (`Delete` key), clear all cookies for the origin, and filter by name. Editing a cookie here is a powerful testing trick: change a feature-flag cookie, shorten an expiry, or corrupt a session cookie to test what happens when it is invalid.

Note the panel shows `HttpOnly` cookies that JavaScript cannot see. If `document.cookie` in the Console does not show a session cookie that the table does, that is why — and it is the intended protection against cross-site scripting stealing it.

**Why a cookie is not set or not sent.** The Network panel's **Cookies** tab for a request shows cookies that were blocked, with the reason: for example, `SameSite=None` without `Secure`, a domain mismatch, or third-party cookies blocked by browser settings ([[b3-third-party-cookies]]). A `Set-Cookie` header with a yellow warning icon in Headers means the browser rejected it. The Issues panel also reports these. The Application panel then confirms the final state: whether the cookie actually exists.

### localStorage and sessionStorage

**Local storage** and **Session storage** show a key–value table per origin. You can add a row (double-click the empty row), edit keys and values, delete entries and filter. Values are always strings ([[b3-storage-serialization]]); a JSON value appears as a string, and selecting the row shows a parsed preview below the table.

The table updates as the page writes, which makes it useful for checking that a feature persists the right data. Remember the lifetimes: `sessionStorage` is per tab (per top-level browsing context) and is cleared when the tab closes; duplicating a tab copies it, opening a new tab does not ([[b3-sessionstorage-lifecycle]]). If you see different sessionStorage in two tabs of the same site, that is correct behaviour.

You can do the same from the Console, which runs in the page's origin:

```js title="Console (browser, not run here)"
localStorage.setItem('theme', JSON.stringify({ mode: 'dark' }));
JSON.parse(localStorage.getItem('theme')).mode; // 'dark'
localStorage.removeItem('theme');
```

### IndexedDB

**IndexedDB** lists each database for the origin, with its version, and inside it each **object store** and its **indexes**. Selecting a store shows its records as a table of key and value, with values as expandable objects. You can:

- Start from a given key (the "Start from key" box) to page through large stores.
- Browse an index, which shows records in index order — a quick way to verify an index is defined the way your queries expect.
- Delete a selected record, clear an object store, or delete the whole database.
- Refresh, because the view does not always update live while the page writes.

A common debugging scenario is a **version upgrade** bug: users on an old schema hit an error after deployment. The database's version shown in the panel, plus deleting the database to force a fresh `onupgradeneeded`, reproduces both paths. Another is a blocked upgrade: an upgrade waits while another tab holds an open connection at the old version. Closing other tabs of the site (or handling the `blocked` and `versionchange` events) fixes it.

### Cache Storage

**Cache storage** lists the caches created with the Cache API (usually by a service worker, [[b3-sw-cache-api]]). Selecting a cache shows the stored requests with response type, content type, size and time cached; selecting an entry previews the response. You can delete individual entries or the whole cache. This is where you confirm that a precache contains the files you expect and that an old cache was actually deleted during `activate`.

Cache Storage is separate from the HTTP cache. The HTTP cache is controlled by response headers and is not shown here; the Network panel shows its hits as `(disk cache)`.

### Storage usage and clearing site data

**Application → Storage** shows how much the origin uses, broken down by type, and the **quota** available ([[b3-storage-quota]]). It also has **Clear site data** with checkboxes per storage type (unregister service workers, local and session storage, IndexedDB, cookies, cache storage). Clearing selectively is valuable: you can reset IndexedDB while keeping your login cookie. A checkbox to **simulate custom storage quota** lets you test what happens when quota is low and writes fail with `QuotaExceededError`.

The server-side equivalent is the `Clear-Site-Data` response header (for example on logout), which tells the browser to wipe the same categories.

## Service Workers in DevTools {#b3-devtools-service-workers}

The **Service workers** pane in the Application panel shows each service worker registered for the current origin — its script, its lifecycle state, which clients it controls — and provides controls to update, stop, unregister and test it. Because service workers outlive the page and intercept its network requests, they cause some of the most confusing bugs in web development, and this pane is how you see what is really happening.

### Reading the pane

For each registration you see:

- **Source** — the script URL and when it was received; clicking opens it in Sources.
- **Status** — the version number and state, for example `#42 activated and is running` or `#43 waiting to activate`. A **Stop** or **Start** link controls whether the worker thread is running (the browser stops idle workers on its own anyway).
- **Clients** — the tabs this worker controls. A controlled tab's requests go through its `fetch` handler.
- **Push**, **Sync**, **Periodic sync** — buttons that dispatch those events to the worker for testing.
- **Update** — fetch the script and install it if it changed. **Unregister** — remove the registration.

The lifecycle states correspond to the service worker lifecycle ([[b3-service-workers]]):

```mermaid title="Service worker lifecycle as shown in DevTools"
stateDiagram-v2
  [*] --> installing
  installing --> installed: "install event done"
  installed --> activating: "no old worker controls clients (or skipWaiting)"
  installed --> waiting: "old worker still controls tabs"
  waiting --> activating: "all old-worker tabs closed or skipWaiting"
  activating --> activated: "activate event done"
  installing --> redundant: "install failed"
  activated --> redundant: "replaced or unregistered"
```

### The "my changes don't show up" problem

You deploy a fix, reload, and still see the old version. Here is what usually happened: the browser fetched the new service worker script, installed it, and it is now **waiting**. The old worker keeps controlling the open tab, serving old cached assets, until every tab it controls is closed. A normal reload does not release control, because the old page stays alive until the new one commits. The pane shows this clearly: two entries, one `activated and is running`, one `waiting to activate`, with a **skipWaiting** link.

You have three DevTools tools for development:

- **skipWaiting** link — activates the waiting worker now.
- **Update on reload** checkbox — on every reload, DevTools fetches the worker script, installs it and activates it immediately, skipping the waiting phase. Turn it on while developing a service worker; it does not reflect real users' behaviour.
- **Bypass for network** checkbox — requests go to the network instead of the worker's `fetch` handler. Use it when you are working on the page, not the worker, and do not want the worker's cache in the way. The worker still installs and runs its other events.

In production, users get the waiting behaviour, so your app must handle it: show a "New version available — reload" prompt that posts a message to the waiting worker to call `self.skipWaiting()`, or design caching so that old and new assets can coexist.

### Testing offline

The **Offline** checkbox (in the Service workers pane, synced with the Network panel throttling menu) makes the tab behave as if there were no network. Reload and see whether the worker serves the app from cache. The Network panel then shows which requests were served `(ServiceWorker)` and which failed. A request handled by the worker also appears a second time with a gear icon if the worker itself fetched it from the network.

### Debugging the worker's code

The worker runs in its own thread with its own console. Its `console.log` output appears in the page's Console (with the worker selectable in the context dropdown), and you can set breakpoints in its script under Sources → the worker's thread. Errors during `install` (for example, one failed `cache.addAll` URL rejects the whole install) show in the pane next to the version and in the Console; the version then becomes `redundant`. Checking the pane's error count after an install that "didn't work" saves a lot of guessing.

`chrome://serviceworker-internals` lists every registration in the browser profile, across all origins, with logs — useful when a worker from another site, or from a long-forgotten local project on `localhost:3000`, is intercepting requests. That stale `localhost` worker is a classic: a new project on the same port is served by an old project's worker. Unregister it from the Application panel or `chrome://serviceworker-internals`.

### Background services

Under Background services, panes for Background fetch, Background sync, Notifications, Push messaging and Periodic background sync can **record** events for up to three days, even with DevTools closed, so you can see whether a sync or push event fired while you were away.

## The manifest pane

**Manifest** shows the parsed web app manifest: name, icons, start URL, display mode, theme colour and any errors or warnings, plus whether the app meets installability criteria. Icons are previewed, including maskable safe zones. Errors here explain why a progressive web app shows no install prompt.

## How it works internally

The storage views are backed by Chrome DevTools Protocol domains such as `Storage`, `DOMStorage`, `IndexedDB`, `CacheStorage` and `ServiceWorker`. They read the browser's storage directly rather than running code in the page, which is why `HttpOnly` cookies are visible and why the IndexedDB view sometimes needs a manual refresh: it is a snapshot read, not a live subscription. Storage is keyed by origin and, for third-party contexts in recent Chrome versions, partitioned by top-level site ([[b3-cache-partitioning]]), which is why the same iframe origin can show different data under different top-level pages.

## In real systems

Engineers reproduce a user's bug by editing cookies or storage to match the user's state. QA checklists include "clear site data and test a fresh visit" and "test with an outdated service worker". PWA teams test offline flows with the Offline checkbox and audit Cache Storage size after releases. Security reviews check that session cookies are `HttpOnly`, `Secure` and have an appropriate `SameSite`, all visible in the cookie table.

## Common mistakes

- **Concluding a cookie does not exist because `document.cookie` lacks it.** It may be `HttpOnly`; check the Cookies table.
- **Leaving "Update on reload" or "Bypass for network" on** and then wondering why production behaviour differs.
- **Assuming a deploy failed when the new service worker is waiting.** Look for "waiting to activate".
- **Confusing Cache Storage with the HTTP cache.** They are separate; clearing one does not clear the other.
- **Forgetting a stale service worker on `localhost`** from another project.
- **Clearing everything when you only needed to reset one store**, losing your login and other state.

## Interview perspective

**"Users report they still see the old version after a deploy of your PWA. Why, and how do you fix it?"** The new service worker is installed but waiting while old tabs are open, and the old worker serves cached assets. Fix with an update prompt that triggers `skipWaiting` plus `clients.claim()`, or a cache strategy that tolerates mixed versions; in DevTools, confirm with the Service workers pane.

**"How do you check whether a session cookie is protected?"** Application → Cookies: `HttpOnly` checked, `Secure` checked, `SameSite` set to `Lax` or `Strict` unless cross-site use is required, and a sensible expiry.

```quiz
Q: A session cookie appears in Application → Cookies but `document.cookie` in the Console does not include it. Why?
- [ ] The cookie expired
- [x] The cookie has the `HttpOnly` attribute, which hides it from JavaScript
- [ ] The Console runs in a different origin
- [ ] `document.cookie` only shows cookies set by JavaScript
> `HttpOnly` cookies are still sent with requests and visible to DevTools, but scripts cannot read them, which limits damage from XSS. An expired cookie would not be listed at all.
```

```quiz
Q: After deploying, the Service workers pane shows version #12 "activated and is running" and #13 "waiting to activate". What is happening?
- [ ] #13 failed to install
- [x] #13 installed successfully but waits until no tab is controlled by #12, unless it calls skipWaiting
- [ ] The browser will activate #13 on the next normal reload
- [ ] Both versions control the page simultaneously
> A new worker waits while the old one controls any client. A plain reload keeps the old worker in control because the old page is alive until the new one commits. A failed install would mark #13 redundant.
```

```quiz
Q: What does the "Bypass for network" checkbox do?
- [ ] Unregisters the service worker
- [ ] Makes the page offline
- [x] Sends page requests to the network instead of the service worker's fetch handler, while DevTools is open
- [ ] Clears Cache Storage on every reload
> Bypass for network skips the worker's fetch interception during development; the worker stays registered. Offline is a different checkbox, and clearing caches is under Storage → Clear site data.
```

## Practice

1. On a site you are logged into, find the session cookie and list its `HttpOnly`, `Secure`, `SameSite` and expiry values. Explain whether each is appropriate.
2. Write a page that stores a preference object in `localStorage`; watch the value change in the Application panel as you toggle it, then delete it there and reload.
3. Create an IndexedDB database with an object store and an index; browse the store by index in the panel. Bump the version and observe the upgrade.
4. Register a small service worker that caches `index.html`; go Offline, reload, and confirm `(ServiceWorker)` in the Network panel. Change the worker and observe the waiting state, then use skipWaiting.

## Quick revision {#quick-revision}

- Application panel: Manifest, Service workers, Storage overview, Cookies, Local/Session storage, IndexedDB, Cache storage, Background services, Frames.
- Cookies table shows Domain, Path, Expires, HttpOnly, Secure, SameSite, Partition Key; editable; shows `HttpOnly` cookies JavaScript cannot read.
- Blocked cookies: Network → request → Cookies tab, and Issues panel.
- Local/session storage: string key–value tables, editable; sessionStorage is per tab.
- IndexedDB: databases, versions, object stores, indexes, records; refresh manually; delete DB to retest upgrades.
- Cache Storage (Cache API) ≠ HTTP cache.
- Storage pane: usage, quota, selective Clear site data, simulated quota.
- Service worker states: installing → installed/waiting → activating → activated; redundant on failure or replacement.
- Dev controls: Update on reload, Bypass for network, Offline, skipWaiting, Update, Unregister, push/sync test events.
- `chrome://serviceworker-internals` shows all registrations.

## Key takeaways {#key-takeaways}

- Much of a page's behaviour depends on stored state the code does not show; the Application panel makes that state visible and editable.
- The cookie table answers security and "why am I logged out" questions directly from the attributes.
- Clear storage selectively to reproduce bugs without losing unrelated state.
- Most service worker confusion is the waiting state; the Service workers pane shows it and lets you resolve it.
- Development toggles (Update on reload, Bypass for network) change behaviour compared with real users, so turn them off before judging production behaviour.
