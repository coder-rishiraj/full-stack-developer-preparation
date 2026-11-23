---
summary: localStorage, sessionStorage and cookies all keep small amounts of data in the browser, but they differ in who can read the data, how long it lives, whether it travels to the server, and how much fits. You will learn to choose between them, handle storage limits, and keep tabs in sync with the storage event.
difficulty: intermediate
minutes: 40
objectives:
  - Compare localStorage, sessionStorage and cookies on scope, lifetime, size, server visibility and script access
  - Choose the right mechanism for a given piece of client state and justify the choice
  - Explain storage quotas, detect QuotaExceededError and design writes that survive it
  - Use the storage event to synchronise tabs and explain when it does and does not fire
---

## Introduction

A frontend engineer regularly has to answer "where should this piece of state live?" The theme preference, the session id, the half-written comment, the cart, the A/B test bucket: each could go in a cookie, in `localStorage`, in `sessionStorage`, in IndexedDB, in the URL, or only in memory. Picking wrong has real costs. A large value in a cookie is re-uploaded with every image request. A session token in `localStorage` can be stolen by one cross-site scripting bug. A preference in `sessionStorage` mysteriously disappears in the next tab.

This lesson puts the three classic mechanisms side by side, explains the differences from the browser's point of view, and then covers two concerns that apply when you actually use Web Storage: how much you can store (quotas) and how tabs learn that another tab changed something (the `storage` event).

## Before you start

- [[b3-web-storage]] — the `Storage` API, `localStorage` and `sessionStorage` scoping.
- [[b3-cookies]] — what a cookie is and how `Set-Cookie` and `Cookie` headers carry it.
- [[b3-same-origin]] — origins, since storage is partitioned by them.

## The intuition

Think about *who carries the note*. A **cookie** is a note the browser pins to every letter it sends to your server: the server always sees it, whether it needs it or not, and the server can write it. **Web Storage** is a note kept in a drawer at home: the server never sees it unless your JavaScript reads it and sends it explicitly. `localStorage` is a drawer for the whole household (every tab); `sessionStorage` is a drawer in one room (one tab).

Everything else follows from that difference. Because cookies travel on requests, they must be small and they are the natural carrier of authentication. Because Web Storage stays local, it can be larger and costs nothing on the network, but it is only useful to JavaScript.

## The comparison

| | Cookies | `localStorage` | `sessionStorage` |
|---|---|---|---|
| Sent to server automatically | yes, on matching requests | no | no |
| Who can write | server (`Set-Cookie`) and JavaScript (unless `HttpOnly`) | JavaScript only | JavaScript only |
| Readable by page JavaScript | yes, unless `HttpOnly` | always | always |
| Scope | domain (optionally subdomains) + path, plus `SameSite` rules | origin | origin + tab |
| Lifetime | session, or `Expires`/`Max-Age` | until removed or evicted | until the tab closes |
| Size | about 4 KB per cookie | about 5 MiB per origin | about 5 MiB per origin |
| API | `document.cookie` string, Cookie Store API | synchronous `Storage` | synchronous `Storage` |
| Available in workers | Cookie Store API in service workers | no | no |
| Cross-tab | shared | shared | not shared |

Three rows deserve explanation.

**Server visibility.** A cookie is attached to requests by the browser according to its domain, path and `SameSite` attributes. That is why cookies are how servers recognise a logged-in user, and also why they carry a bandwidth cost: a 3 KB cookie on a page that loads 80 same-site assets adds about 240 KB of upload. Web Storage never leaves the browser by itself, so it has no bandwidth cost but cannot authenticate a plain request, such as an `<img>` load or a server-rendered page navigation.

**Script access.** Only cookies can be hidden from JavaScript, with the **`HttpOnly`** attribute. Web Storage has no equivalent: anything on the page can read it. This is the single most important difference for security, covered in [[b3-storage-security]] and [[b3-cookie-security-model]].

**Scope.** Cookies can be shared across subdomains (`Domain=example.com`) and narrowed by path; Web Storage is strictly one origin, with no path narrowing. So `localStorage` cannot share a value between `app.example.com` and `www.example.com`, and cookies cannot be isolated between two apps on the same domain as cleanly as you might hope.

## Choosing

A few rules settle most decisions:

1. **The server must see it on every request** (session id, CSRF token pairing, locale for server rendering): a cookie, `HttpOnly` and `Secure` if it is a credential.
2. **Only the client needs it, it should persist and be shared across tabs** (theme, layout, dismissed banners, cached settings): `localStorage`.
3. **It belongs to one tab's workflow** (wizard step, per-tab filter, "return to" URL during a flow): `sessionStorage`.
4. **It is large, structured, binary or needed in a worker** (offline data, image cache, thousands of records): IndexedDB ([[b3-idb-vs-localstorage]]) or the Cache API.
5. **It should be shareable or bookmarkable** (search query, selected tab): the URL.
6. **It is secret and does not need to survive a reload** (a short-lived access token): memory only.

| State | Choice | Why |
|---|---|---|
| Session identifier | `HttpOnly; Secure; SameSite=Lax` cookie | server needs it; script must not read it |
| Dark mode | `localStorage` (plus a cookie if the server renders the theme) | persistent, all tabs |
| Checkout step | `sessionStorage` | two tabs = two independent checkouts |
| 20 MB offline catalogue | IndexedDB | too large and structured for Web Storage |
| Search filters | URL query string | shareable, survives reload |

The dark-mode row shows a common hybrid: if the server renders HTML, it cannot read `localStorage`, so the first paint would flash the wrong theme. Writing the preference to a small cookie as well lets the server render the right theme immediately.

## Storage quotas and limits {#b3-storage-quota}

A **storage quota** is the maximum amount of data a browser lets an origin keep in a given storage mechanism. Quotas exist because storage is a shared, finite resource on the user's device, and because without limits any site could fill the disk. Web Storage and cookies have small fixed limits; IndexedDB and the Cache API share a much larger, dynamic quota.

### The numbers

| Mechanism | Typical limit (Chrome, Firefox, Safari, 2025) |
|---|---|
| Cookie | about 4,096 bytes per cookie (name plus value, per RFC 6265bis); a per-domain cap that varies by browser (Chrome allows 180) |
| `localStorage` | about 5 MiB per origin |
| `sessionStorage` | about 5 MiB per origin, per tab |
| IndexedDB + Cache API | a share of free disk space, often gigabytes ([[b3-indexeddb]]) |

The Web Storage limit is not set by the specification, which only recommends a limit and asks browsers to tell the user when it is hit. The 5 MiB figure is what browsers implement in practice. How it is *counted* differs: Chromium measures keys plus values in UTF-16 code units, roughly two bytes per character for ordinary text, so the practical limit is about 2.5 to 5 million characters depending on the browser. Do not design around the exact number; design for "a few megabytes at most, and it can fail".

Note that `navigator.storage.estimate()` reports usage and quota for the larger quota-managed storage (IndexedDB, Cache API, service-worker registrations); do not treat its numbers as the Web Storage limit.

### What happens when you exceed it

`setItem` throws a `DOMException` whose `name` is `"QuotaExceededError"`, and nothing is written: the previous value of that key, if any, is kept. Nothing else is deleted for you. The browser does not evict old `localStorage` keys to make room.

```js title="quota.js"
function trySave(key, value) {
  try {
    localStorage.setItem(key, value);
    return true;
  } catch (err) {
    if (err instanceof DOMException && err.name === 'QuotaExceededError') {
      return false; // caller decides: drop a cache, warn the user, skip
    }
    throw err; // a SecurityError or a bug: do not hide it
  }
}

// Fill storage with 1 MiB-ish chunks until the browser refuses
localStorage.clear();
const chunk = 'x'.repeat(1024 * 1024);
let saved = 0;
while (trySave('chunk' + saved, chunk)) saved++;
console.log('chunks stored before quota:', saved);
localStorage.clear();
```

With a limit of about 5 MiB this prints a small number such as 2 or 4, depending on how the browser counts characters. It was not run in a browser here, and the exact number varies by browser and version, which is the point: write code that handles the error rather than code that assumes a size.

Older code also checks `err.code === 22` (or `1014` in old Firefox, whose name was `NS_ERROR_DOM_QUOTA_REACHED`). Checking `name === 'QuotaExceededError'` is enough for current browsers.

### Measuring what you use

You can approximate how much an origin uses by summing key and value lengths:

```js title="usage.js"
function webStorageChars(storage) {
  let total = 0;
  for (let i = 0; i < storage.length; i++) {
    const k = storage.key(i);
    total += k.length + storage.getItem(k).length;
  }
  return total; // UTF-16 code units, roughly 2 bytes each in Chromium's accounting
}
console.log(webStorageChars(localStorage));
```

### Designing within the limit

Keep Web Storage for small things, and give every cached value a recovery path: if a write fails, the app should still work, perhaps more slowly. Common strategies are to store a size-bounded cache (evict your own oldest entries, recording a timestamp in each value), to compress only when measurements show you need it, and to move anything that grows with the user's data (messages, documents, images) to IndexedDB. Storing binary data as base64 strings is a particularly bad fit: base64 inflates size by a third, and UTF-16 accounting can double it again.

For cookies, the limits bite sooner and fail silently: an oversized cookie is simply not stored, and large `Cookie` headers can make servers reply `431 Request Header Fields Too Large` ([[b3-cookie-size-limits]]).

## The storage event {#b3-storage-events}

The **`storage` event** is how a document learns that *another* document changed a Web Storage area it shares. When a script in one tab calls `setItem`, `removeItem` or `clear` on `localStorage`, the browser fires a `storage` event on the `window` of every *other* same-origin document using that storage area, such as other tabs and their same-origin iframes. It is the platform's built-in, if narrow, cross-tab messaging channel.

### When it fires and when it does not

- It does **not** fire in the document that made the change. That document already knows; it called `setItem`.
- It fires only when something actually changed. Setting a key to the value it already has, or removing a key that does not exist, fires nothing. `clear()` on an empty store fires nothing.
- For `localStorage`, every other same-origin tab and frame in the same browser profile receives it.
- For `sessionStorage`, only other same-origin documents *in the same tab* receive it (typically iframes), because no other tab shares that storage area. In practice it is rarely useful for `sessionStorage`.

### What the event contains

A `StorageEvent` has five useful properties:

| Property | Meaning |
|---|---|
| `key` | The key that changed, or `null` when `clear()` was called |
| `oldValue` | Previous string value, or `null` if the key was new (or on `clear()`) |
| `newValue` | New string value, or `null` if the key was removed (or on `clear()`) |
| `url` | URL of the document whose script made the change |
| `storageArea` | The `Storage` object that changed (`localStorage` or `sessionStorage`) |

The event does not bubble and cannot be cancelled: the change has already happened by the time any listener runs.

```mermaid title="Tab A writes; tab B is notified"
sequenceDiagram
    participant A as Tab A script
    participant S as Browser storage for origin
    participant B as Tab B window
    A->>S: setItem("app:theme", "dark")
    S-->>A: returns (no event in Tab A)
    S->>B: queue a task: storage event
    B->>B: listener runs with key, oldValue, newValue
```

### Syncing tabs

```js title="sync-theme.js"
const KEY = 'app:theme';

function applyTheme(theme) {
  document.documentElement.dataset.theme = theme;
}

// This tab: apply immediately after writing, because no event arrives here
function setTheme(theme) {
  localStorage.setItem(KEY, theme);
  applyTheme(theme);
}

// Other tabs: react to the event
window.addEventListener('storage', (e) => {
  if (e.storageArea !== localStorage) return;
  if (e.key === KEY) applyTheme(e.newValue ?? 'light');
  if (e.key === null) applyTheme('light'); // storage was cleared
});

applyTheme(localStorage.getItem(KEY) ?? 'light');
```

The writer updates its own UI directly, and every other tab updates in its listener. The `key === null` branch handles `clear()`. A common production use of the same pattern is **cross-tab logout**: on logout, write `localStorage.setItem('app:logout', Date.now())`; other tabs see the event and redirect to the login page. The timestamp makes each write a real change, so the event fires even if the user logs out twice. The key carries a signal, not a secret.

The event is delivered as a task on each receiving document's event loop, so it arrives asynchronously, after the writer's current code has finished. Exactly when depends on scheduling across processes; do not rely on ordering between tabs. (Browser behaviour from the specification; not run here.)

### Limits, and the alternative

The `storage` event can only carry strings, only reflects storage writes, and only reaches same-origin documents in the same browser profile. If what you want is *messaging* rather than *persisted state*, the **BroadcastChannel API** ([[b3-broadcast-channel]]) is the better tool: it sends structured-cloneable objects, reaches the sender's own other contexts (including workers), and does not write anything to disk. Use the `storage` event when the persisted value is the point and the notification is a bonus.

## In real systems

State-persistence libraries such as Redux Persist and Zustand's `persist` middleware default to `localStorage`, writing a serialised snapshot of chosen slices; their cross-tab options listen to the `storage` event. Authentication libraries increasingly keep refresh tokens in `HttpOnly` cookies and access tokens in memory, using `localStorage` only for a non-secret "is logged in" flag and the logout broadcast. Analytics SDKs commonly keep a visitor id in a first-party cookie (so it survives on subdomains) and a session id in `sessionStorage` or a short-lived cookie.

## Common mistakes

> [!MISTAKE] Expecting the storage event in the writer tab
> Update your own UI after `setItem`; the event only reaches other documents.

- **Putting large data in cookies.** It is re-sent on every request and silently dropped when over about 4 KB.
- **Choosing `sessionStorage` for preferences.** A second tab will not see them.
- **Assuming a quota.** Catch `QuotaExceededError`; the number varies by browser.
- **Using `localStorage` to authenticate server requests.** The server cannot see it without JavaScript adding a header, and storing the token there exposes it to XSS.

> [!INTERVIEW] "Cookies vs localStorage for a JWT?"
> Strong answers compare threats rather than declaring a winner: `localStorage` is exposed to any XSS; an `HttpOnly` cookie is not readable by script but is sent automatically, so it needs CSRF defences (`SameSite`, tokens). Most teams choose the cookie.

## Interview perspective

**"Compare cookies, localStorage and sessionStorage."** Organise the answer by the rows of the table: server visibility, script access, scope, lifetime, size. Then give a use case for each.

**"How would you keep the logged-in state consistent across tabs?"** Session in an `HttpOnly` cookie; a `localStorage` key or `BroadcastChannel` message to tell other tabs to update their UI on login and logout.

**"What happens when localStorage is full?"** `setItem` throws `QuotaExceededError`, nothing is written or evicted; the app must catch it and degrade.

## Practice

1. For each of these, choose a mechanism and justify it: language preference used by server rendering, unsent chat draft, list of recently viewed products, CSRF token, per-tab analytics session id.
2. Build two tabs that share a counter through `localStorage`, updating both via the `storage` event. Then rebuild it with `BroadcastChannel` and compare.
3. Write a size-bounded cache over `localStorage` that evicts its own oldest entry when `QuotaExceededError` is thrown and retries once.

```quiz
Q: Tab A runs `localStorage.setItem('k', 'v')` when `k` already holds `'v'`. What happens in tab B (same origin)?
- [ ] A storage event with `oldValue` and `newValue` both `'v'`
- [x] No storage event, because nothing changed
- [ ] A storage event with `key` set to `null`
- [ ] Tab B's localStorage is reloaded from disk
> The specification fires the event only when the stored value actually changes. Setting the same value is a no-op for notifications, which is why cross-tab signals often write a timestamp.
```

```quiz
Q: Which mechanism can hold a value the page's JavaScript cannot read?
- [ ] localStorage with a `secure` flag
- [ ] sessionStorage, because it is per tab
- [x] A cookie with the `HttpOnly` attribute
- [ ] None; all client storage is readable by script
> Only cookies support `HttpOnly`, which hides them from `document.cookie`. Web Storage has no access control within an origin; any script on the page can read every key.
```

```quiz
Q: `localStorage.setItem('big', hugeString)` exceeds the quota. What is the state afterwards?
- [ ] The browser evicts the oldest keys to make room and stores `big`
- [ ] `big` is stored truncated to the remaining space
- [x] An exception named `QuotaExceededError` is thrown and `big` keeps its previous value, if any
- [ ] The write succeeds but is not persisted to disk
> Web Storage never evicts entries to make room and never stores partial values. The write fails atomically with a `DOMException`, and your code decides what to drop.
```

## Quick revision {#quick-revision}

- Cookies: sent on requests, ~4 KB each, can be `HttpOnly`, scoped by domain/path, server and script can write.
- `localStorage`: never sent, ~5 MiB per origin, all tabs, persistent, always script-readable.
- `sessionStorage`: never sent, ~5 MiB, per tab, gone on tab close.
- Choose: server needs it → cookie; client-only persistent → `localStorage`; per-tab → `sessionStorage`; big/structured/worker → IndexedDB; shareable → URL; secret → memory or `HttpOnly` cookie.
- Quota exceeded → `setItem` throws `DOMException` `QuotaExceededError`, nothing written or evicted.
- `navigator.storage.estimate()` is for IndexedDB/Cache API quota, not the Web Storage limit.
- `storage` event: on `window` of other same-origin documents only; not in writer; not on no-op writes; `key === null` on `clear()`; properties `key`, `oldValue`, `newValue`, `url`, `storageArea`.
- For messaging rather than persisted state, prefer `BroadcastChannel`.

## Key takeaways {#key-takeaways}

- The deciding question is who needs the data: the server (cookie) or only your JavaScript (Web Storage).
- Only cookies can be hidden from script; Web Storage is readable by anything on the page.
- Web Storage is small and can fail on write: always catch `QuotaExceededError` and keep large data in IndexedDB.
- The `storage` event syncs other tabs, never the writer, and only fires on real changes.
- Real apps combine mechanisms: credentials in `HttpOnly` cookies, preferences in `localStorage`, tab workflows in `sessionStorage`.
