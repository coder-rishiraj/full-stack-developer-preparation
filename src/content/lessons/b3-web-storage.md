---
summary: The Web Storage API gives every origin two small key-value stores in the browser, localStorage and sessionStorage. You will learn how they are scoped, how long their data lives, exactly what each method does, and why the API's synchronous, string-only design shapes how you should use it.
difficulty: beginner
minutes: 40
objectives:
  - Explain what the Web Storage API is and which problem it solves compared with cookies
  - Use getItem, setItem, removeItem, clear, key and length correctly, including their edge cases
  - Explain how localStorage is scoped to an origin and shared by every tab of that origin
  - Trace the lifetime of sessionStorage across reloads, navigations, new tabs and duplicated tabs
  - Choose between localStorage and sessionStorage for a given piece of UI state
---

## Introduction

A web page is forgetful. Every time the user reloads, every variable in your JavaScript is gone, because the page's JavaScript heap is thrown away and rebuilt. Yet many small pieces of state should outlive a reload: the user picked dark mode, collapsed the sidebar, or typed half a support message before the tab crashed. Sending each of these to a server is overkill, and storing them in a cookie means the browser attaches them to *every* HTTP request to your site, whether the server needs them or not.

The **Web Storage API**, defined in the HTML Living Standard, solves this with two built-in key-value stores that live in the browser:

- **`localStorage`** keeps data per origin until something deletes it. It survives reloads, closing the tab and restarting the browser.
- **`sessionStorage`** keeps data per origin *and per tab*. It survives reloads in that tab and disappears when the tab is closed.

Both expose the same small interface, called `Storage`: you store a string under a string key and read it back later. Nothing is sent to the server automatically. That makes Web Storage the simplest form of client-side persistence, and it shows up everywhere: theme switches, "remember my last filter", feature-flag caches, multi-step forms, analytics session ids, and the persisted state of libraries such as Redux Persist or Zustand's `persist` middleware.

The simplicity comes with three design decisions you must understand to use it well. The API is **synchronous**, so every call blocks the main thread. It stores **only strings**, so objects need explicit serialisation. And any script running on the page can read it, so it is **not a place for secrets**. This lesson teaches the API and its scoping rules; the follow-up lessons go deeper into [[b3-storage-comparison|how it compares with cookies]], [[b3-storage-security|security]] and [[b3-storage-serialization|serialisation]].

## Before you start

- **Origins** — an origin is the scheme, host and port of a URL together, and it is the boundary Web Storage uses. See [[b3-origin-definition]] and [[b3-same-origin]].
- **Cookies** — the older way to keep client-side state, useful for contrast. See [[b3-cookies]].
- **The browser event loop** — enough to know that the main thread runs your JavaScript and rendering one task at a time. See [[b3-browser-event-loop]].
- **JSON** — `JSON.stringify` and `JSON.parse`, used to store objects. See [[b1-json-stringify-parse]].

## The intuition

Picture the browser keeping a small labelled filing cabinet for each website. Each drawer label is a key and each drawer holds one sheet of paper with text on it, the value. `localStorage` is a cabinet bolted to the floor of the building: every tab you open on that website walks up to the same cabinet, and it is still there tomorrow. `sessionStorage` is a cabinet on wheels that belongs to one tab: the tab carries it around as it navigates, nobody in other tabs can open it, and it is thrown away when the tab closes.

The analogy breaks in two places worth noting now. First, the drawers hold only text: if you put a number or an object in, the browser writes down its string form. Second, the cabinet has no lock: anything running JavaScript on that website, including a malicious script injected through a bug, can open every drawer.

## The Storage interface

Both stores are objects implementing the same `Storage` interface. Here is the whole of it:

| Member | What it does |
|---|---|
| `length` | Number of key-value pairs currently stored |
| `key(index)` | Name of the key at position `index`, or `null` if out of range |
| `getItem(key)` | The stored string, or `null` if the key does not exist |
| `setItem(key, value)` | Creates or overwrites the entry; converts both arguments to strings |
| `removeItem(key)` | Deletes the entry; does nothing if it does not exist |
| `clear()` | Deletes every entry in this store |

That is all. There is no expiry time, no querying, no transactions and no events on the store itself (the cross-tab `storage` event is fired on `window`, covered in [[b3-storage-comparison]]). The detailed behaviour of each method is taught in the API section below.

You reach the stores as `window.localStorage` and `window.sessionStorage`. They exist only in documents: **Web Workers and Service Workers have no access to Web Storage**, precisely because a synchronous API shared with the page would force cross-thread locking. Code in workers uses IndexedDB instead ([[b3-indexeddb]]).

## localStorage {#b3-localstorage}

**`localStorage`** is the Web Storage area that persists data for an origin with no expiry. Whatever you write stays until your code removes it, the user clears site data, or the browser evicts it (for example under storage pressure, or Safari's seven-day rule described below).

### Scoped to an origin

The storage area is keyed by **origin**: scheme, host and port. These are four different origins, each with its own, completely separate `localStorage`:

| URL | Origin |
|---|---|
| `https://shop.example.com/cart` | `https://shop.example.com` |
| `https://shop.example.com/account` | same origin as above: same storage |
| `http://shop.example.com/` | different scheme: separate storage |
| `https://www.example.com/` | different host: separate storage |
| `https://shop.example.com:8443/` | different port: separate storage |

Two consequences surprise people. Unlike cookies, there is **no path scoping**: `/cart` and `/admin` on the same origin see the same data, so two unrelated apps hosted under different paths of one origin can read and overwrite each other's keys. And unlike cookies with a `Domain` attribute, there is **no sharing between subdomains**: `app.example.com` cannot read what `www.example.com` stored. If you need to move data between them, you pass it explicitly, for example with `postMessage`.

Since 2023 the major browsers also **partition** storage for third-party contexts: an iframe from `widget.com` embedded in `news.com` gets a different `localStorage` from the one it gets when embedded in `blog.com`, and from the one `widget.com` gets as a top-level page. Chrome shipped this as storage partitioning in version 115; Firefox and Safari had already done the same. This stops embedded content from using storage to track users across sites.

### Shared by every tab

All same-origin documents in a browser profile share one `localStorage` area. If you set a key in one tab, another tab of the same origin reads the new value on its next `getItem`. Tabs are not told about the change automatically by their variables, of course; their in-memory state is stale until they re-read storage. The browser fires a `storage` event in the *other* tabs so they can react, which is how "log out in one tab, log out everywhere" and theme syncing are built ([[b3-storage-events]]).

### What persistence really means

"Persists forever" is a simplification. The data is written to disk in the browser profile (in plain text, not encrypted by the browser) and survives restarts, but it can disappear:

- the user clears browsing data or site data for your origin;
- the browser is in a private or incognito window, where storage lives only until the private session ends;
- Safari (since 13.1, under Intelligent Tracking Prevention) deletes all script-writable storage, `localStorage` included, for a site the user has not interacted with in seven days of browser use;
- the device is under storage pressure and the browser evicts best-effort data.

So treat `localStorage` as a **cache of things you can lose**: preferences, drafts, cached responses. If losing it would hurt, keep the authoritative copy on a server.

### Using it

```js title="theme.js"
const KEY = 'app:theme';

function loadTheme() {
  // getItem returns null for a missing key, so ?? supplies the default
  return localStorage.getItem(KEY) ?? 'light';
}

function saveTheme(theme) {
  localStorage.setItem(KEY, theme);
}

saveTheme('dark');
console.log(loadTheme());
console.log(localStorage.length >= 1);
```

```output
dark
true
```

The key is namespaced with an `app:` prefix because every script on the origin shares one key space, including third-party libraries. A prefix (and a version, such as `app:prefs:v2`, when the stored shape may change) prevents collisions and makes migrations possible. This snippet needs a browser; the output above is what the specification requires, and the same calls were checked against Node 22's experimental Web Storage implementation.

### When to use it, and when not

Use `localStorage` for small, non-sensitive data that should be shared across tabs and survive restarts: theme, language, layout choices, dismissed banners, a cached copy of data that is cheap to refetch. Do not use it for authentication tokens or personal data ([[b3-storage-security]]), large data sets or binary blobs (use [[b3-indexeddb]]), or values written many times per second, because every write is synchronous and must eventually reach disk.

## sessionStorage {#b3-sessionstorage}

**`sessionStorage`** is the Web Storage area scoped to one origin *within one tab*. It has exactly the same `Storage` interface as `localStorage`; only the scope and lifetime differ. The HTML standard calls the tab a **top-level browsing context**, and each one has its own set of session storage areas, one per origin.

Concretely: if you open `https://shop.example.com` in two tabs, each tab has its own `sessionStorage`. Writing `checkout:step = 2` in the first tab does not affect the second, so two checkout flows running side by side do not trample each other. That independence is the main reason to choose `sessionStorage`.

| | `localStorage` | `sessionStorage` |
|---|---|---|
| Scope | origin | origin + tab |
| Shared across tabs | yes | no (each tab has its own copy) |
| Survives reload | yes | yes |
| Survives closing the tab | yes | no |
| Survives browser restart | yes | only if the browser restores the session |
| API | `Storage` | `Storage` (identical) |
| Sent to the server | never | never |

Within a tab, `sessionStorage` is shared by every same-origin document, including same-origin iframes. It is *not* cleared by in-app navigation: a single-page application changing routes, or a React component unmounting, has no effect on it. Only the tab's life matters.

```js title="wizard.js"
// Remember which step of a multi-step form this tab is on.
const STEP_KEY = 'checkout:step';

function currentStep() {
  return Number(sessionStorage.getItem(STEP_KEY) ?? '1');
}

function goToStep(n) {
  sessionStorage.setItem(STEP_KEY, String(n));
}

goToStep(currentStep() + 1);
console.log(currentStep());
```

```output
2
```

On the first run in a fresh tab the step is `1`, so the program stores `2` and prints `2`. Reload the tab and it prints `3`, because the value survived the reload. Open the same page in a new tab and it prints `2` again, because that tab starts with its own empty storage. (Browser behaviour from the specification; not run in a browser here.)

Typical uses: multi-step forms and wizards, scroll or filter state you want restored after a reload, a per-tab analytics session id, and "return to this URL after login" values. Avoid it for preferences that should apply everywhere (the user will be confused when a second tab ignores them) and, like `localStorage`, for secrets: it is equally readable by any script on the page.

## The API in detail: getItem, setItem, removeItem {#b3-localstorage-api}

The `Storage` methods look trivial, but each has precise rules that decide whether your code works. Everything here applies identically to `localStorage` and `sessionStorage`.

### setItem converts everything to strings

`setItem(key, value)` stores `String(value)` under `String(key)`. It does not throw for non-strings; it silently converts them, which is the source of a whole family of bugs.

```js title="coercion.js"
localStorage.clear();
localStorage.setItem('count', 5);
localStorage.setItem('flag', false);
localStorage.setItem('user', { name: 'Ada' });
localStorage.setItem('nothing', null);
localStorage.setItem('missing', undefined);

for (const k of ['count', 'flag', 'user', 'nothing', 'missing']) {
  const v = localStorage.getItem(k);
  console.log(k, typeof v, JSON.stringify(v));
}
```

```output
count string "5"
flag string "false"
user string "[object Object]"
nothing string "null"
missing string "undefined"
```

Every value comes back as a string. The object is lost entirely: `String({ name: 'Ada' })` is `"[object Object]"`. And `false` comes back as `"false"`, which is truthy, so `if (localStorage.getItem('flag'))` runs its body. Storing `null` gives the string `"null"`, which is not the same as a missing key. The fix is to serialise deliberately, normally with `JSON.stringify` on the way in and `JSON.parse` on the way out; [[b3-storage-serialization]] covers this properly. (Output verified with Node 22's `--experimental-webstorage` implementation, which follows the same specification.)

If the key already exists, `setItem` overwrites it. If storing the value would exceed the origin's quota, `setItem` throws a `DOMException` named `QuotaExceededError` and the old value is kept. Because the quota can be reached at any time, a robust app wraps writes in `try`/`catch` ([[b3-storage-quota]]).

### getItem returns null for a missing key

`getItem(key)` returns the stored string, or `null` if there is no such key. It never returns `undefined`. That makes `??` the natural way to supply a default: `localStorage.getItem('lang') ?? 'en'`. Use `??` rather than `||` when an empty string is a legitimate stored value, because `||` would replace `''` with the default.

A `null` from `getItem` is unambiguous only if you never store the string `"null"`. That is one more reason to always serialise with `JSON.stringify`: `JSON.stringify(null)` is `"null"`, and `JSON.parse("null")` gives back `null`, while a genuinely missing key gives `null` *before* parsing, which you can check first.

### removeItem and clear

`removeItem(key)` deletes one entry and is a no-op if the key is absent; it never throws for a missing key. `clear()` deletes every entry in that storage area, which for `localStorage` means every key written by every script on the origin, including third-party libraries and other apps hosted on the same origin. Prefer removing your own namespaced keys on logout over calling `clear()`.

### Enumerating keys with key() and length

`length` is the current number of entries and `key(i)` returns the name at index `i`. The order is defined by the browser, not by insertion time, and it can change when entries are added or removed. To iterate safely, copy the names first:

```js title="list-keys.js"
localStorage.clear();
localStorage.setItem('app:a', '1');
localStorage.setItem('app:b', '2');
localStorage.setItem('other', '3');

const names = [];
for (let i = 0; i < localStorage.length; i++) names.push(localStorage.key(i));

// Remove only our own keys; doing this inside the index loop would skip entries
for (const name of names) {
  if (name.startsWith('app:')) localStorage.removeItem(name);
}
console.log(localStorage.length, localStorage.getItem('other'));
```

```output
1 3
```

Removing entries while looping over indices shifts the remaining keys and skips some, which is why the names are collected first. `Object.keys(localStorage)` also lists the keys, because stored entries are exposed as properties.

### Why not use property syntax?

`localStorage.theme = 'dark'` and `localStorage.theme` do work: the `Storage` object exposes entries as named properties. But a key that collides with a member name breaks this. `localStorage.length` is always the count, never your key named `"length"`; `localStorage.key` is always the method. The methods have no such ambiguity, read clearly as storage operations, and are what every code reviewer expects. Use `getItem`/`setItem`.

### Synchronous by design

Every call completes before the next line runs. Browsers keep a copy of the origin's storage in memory and write it to disk in the background, so a small read is fast. But the first access in a page may load the whole area from disk, and a big `setItem` must serialise and copy a large string on the main thread. Both block input handling and rendering. Keep values small, avoid writing on every keystroke (debounce instead), and never store megabytes in a hot path.

### When storage is unavailable

Accessing `window.localStorage` can itself throw a `SecurityError`: in a sandboxed iframe without `allow-same-origin`, on a page with an opaque origin such as `data:` URLs, or when the user has blocked site data. During server-side rendering (Next.js, Remix) there is no `window` at all, so the reference throws `ReferenceError`. Production code reaches storage through a helper that guards both:

```js title="safe-storage.js"
function getStorage(kind = 'localStorage') {
  try {
    if (typeof window === 'undefined') return null; // server-side rendering
    const s = window[kind];
    const probe = '__probe__';
    s.setItem(probe, probe); // fails if blocked or already full
    s.removeItem(probe);
    return s;
  } catch {
    return null;
  }
}
```

Callers check for `null` and fall back to in-memory state, so the app still works with storage disabled. In React, read storage in a `useEffect` or a lazy `useState` initialiser that runs only in the browser, so the server-rendered HTML and the first client render agree ([[b4-hydration]]).

## The sessionStorage tab lifecycle {#b3-sessionstorage-lifecycle}

The **sessionStorage lifecycle** is the set of rules that decide when a tab's session storage is created, copied, kept and destroyed. "Cleared when the tab closes" is the headline, but real tabs reload, navigate, open other tabs and get restored, and each case has a specific rule.

```mermaid title="Life of one tab's sessionStorage"
stateDiagram-v2
    [*] --> Empty: new tab opened
    Empty --> HasData: setItem
    HasData --> HasData: reload or same-tab navigation
    HasData --> Copied: duplicate tab or window.open with opener
    HasData --> Destroyed: tab closed
    Destroyed --> HasData: browser restores the tab
    Destroyed --> [*]
```

### What keeps the data

**Reloading** the tab keeps it. **Navigating** within the tab keeps it too: follow a link to another page of the same origin, or even visit another site and press Back, and the origin's session storage is still there, because it belongs to the tab, not to the page. Client-side routing in a single-page app never touches it.

### What destroys it

**Closing the tab or window** ends the browsing context and, with it, its session storage. In a private window, everything is discarded when the private session ends.

### New tabs: copied or fresh?

A new tab opened by typing a URL or with a bookmark starts **empty**. When a page opens a new tab that keeps a reference to its opener (for example `window.open(url)` without `noopener`), the HTML standard says the new tab's session storage starts as a **copy** of the opener's for that origin. After that the two copies are independent: changes in one never reach the other.

If the new tab is opened with **`noopener`**, it is not linked to its opener and starts empty in current Chromium-based browsers (since Chrome 89) and Firefox. Since 2021 major browsers apply `noopener` by default to `<a target="_blank">` links, so a plain link opened in a new tab usually does *not* inherit session storage. Do not rely on the copy either way; pass needed state in the URL or via `postMessage`.

**Duplicating** a tab (the browser's "Duplicate" command) copies its session storage in Chrome and Firefox, as part of duplicating the whole tab state. This is the famous edge case for tab-unique ids: if you store a "tab id" in `sessionStorage`, a duplicated tab starts with the same id. Detect it by also recording the id in a `BroadcastChannel` ([[b3-broadcast-channel]]) handshake, or generate the id fresh on load when needed.

### Restoring closed tabs

Chrome and Firefox restore session storage when the user reopens a closed tab (Ctrl+Shift+T) or when the browser restores the previous session on start-up. So "closed" does not strictly mean "gone forever". Never treat `sessionStorage` as a security boundary that guarantees data is destroyed; it is a convenience scope.

### A lifecycle table

| Action | sessionStorage afterwards |
|---|---|
| Reload | kept |
| Navigate within the tab, then Back | kept |
| SPA route change | kept |
| New tab by typing the URL | new and empty |
| `window.open` from the page (with opener) | copy of the opener's, then independent |
| Link with `target="_blank"` (implicit `noopener`) | usually new and empty |
| Duplicate tab | copy |
| Close tab | destroyed |
| Reopen closed tab / session restore | usually restored |

The copy and restore rows describe Chrome and Firefox at the time of writing; Safari follows the specification for opener copies but its restore behaviour has varied between versions. These were not run here; check DevTools (Application panel, Session storage) in the browsers you support.

## How it works internally

Each browser keeps a **storage area** per origin (and, for `sessionStorage`, per tab), stored in a dedicated database in the user's profile. In Chromium, the storage service runs outside the renderer process; the renderer keeps a cached copy of the area so `getItem` can answer synchronously, and writes are sent to the storage service, which batches them to disk. Other renderers holding the same origin's area receive the change and fire `storage` events in their documents.

This architecture explains the API's character. Because reads come from a local cache, they are fast after the first load and must be synchronous to match the 2009-era API design. Because the whole area may be cached in every renderer that uses it, browsers keep the quota small (around 5 MiB per origin). And because writes are asynchronous under the hood, a crash immediately after `setItem` can in rare cases lose the last write; the specification does not guarantee durability.

## Common mistakes

> [!MISTAKE] Storing an object without serialising it
> `setItem('user', user)` stores `"[object Object]"`. Use `JSON.stringify(user)` and `JSON.parse` when reading, inside a `try` block.

- **Treating stored booleans as booleans.** `"false"` is truthy. Compare with `=== 'true'` or store JSON.
- **Expecting `sessionStorage` to be shared between tabs.** Each tab has its own; use `localStorage` or `BroadcastChannel` for cross-tab state.
- **Expecting the `storage` event in the tab that wrote.** It fires only in other documents.
- **Calling storage during server rendering.** Guard with `typeof window` and read in an effect.
- **Not handling `QuotaExceededError` or `SecurityError`.** Both throw; uncaught, they break the feature that wrote.
- **Putting tokens in Web Storage.** Any injected script can read them; see [[b3-storage-security]].

## Interview perspective

**"What is the difference between localStorage and sessionStorage?"** Same `Storage` interface, both origin-scoped and string-only. `localStorage` is shared by all tabs and persists across restarts; `sessionStorage` is per tab and is destroyed when the tab closes, surviving reloads. A strong answer adds the edge cases: copies into tabs opened with an opener and duplicated tabs, and restoration after reopening a closed tab.

**"Why is the API synchronous, and why does that matter?"** It was designed before promises were common, and synchronous reads are possible because browsers cache the area in memory. The cost is main-thread blocking on large values and first access, which is why it is unavailable in workers and why large data belongs in IndexedDB.

**"What does `localStorage.setItem('x', 5)` store?"** The string `"5"`. Follow-up: objects become `"[object Object]"`; the fix is JSON.

## Practice

1. Write `loadJSON(key, fallback)` and `saveJSON(key, value)` helpers that serialise, catch parse errors and quota errors, and return the fallback when storage is unavailable.
2. Build a page with a counter stored in `sessionStorage`. Predict, then check in DevTools, what happens on reload, in a new tab, and in a duplicated tab.
3. Write a function that removes every key starting with a given prefix without skipping any.

```quiz
Q: A page runs `localStorage.setItem('seen', false)` and later `if (localStorage.getItem('seen')) showTour()`. What happens?
- [ ] `showTour` is not called, because the stored value is `false`
- [x] `showTour` is called, because the stored value is the non-empty string `"false"`
- [ ] `setItem` throws a `TypeError` because the value is not a string
- [ ] `getItem` returns `null` because booleans cannot be stored
> `setItem` converts its value with `String()`, so the stored value is `"false"`, and every non-empty string is truthy. It does not throw for non-strings; it silently converts them.
```

```quiz
Q: A user fills in step 2 of a wizard whose state is in `sessionStorage`, then opens the same URL in a new tab by typing it. Which step does the new tab show?
- [x] Step 1, because the new tab has its own empty session storage
- [ ] Step 2, because both tabs share the origin's session storage
- [ ] Step 2, because session storage is copied to every new tab
- [ ] It throws, because two tabs cannot use sessionStorage at once
> Session storage is scoped to origin and tab. Only tabs created from an opener (or duplicated) start with a copy; a tab opened by typing the URL starts empty.
```

```quiz
Q: Why can a Web Worker not use `localStorage`?
- [ ] Workers run on a different origin
- [ ] Workers cannot access any persistent storage
- [x] The API is synchronous and shared with the page; exposing it to other threads would need blocking cross-thread locks
- [ ] Workers can use it, but only in read-only mode
> Workers can use IndexedDB and the Cache API, which are asynchronous. Web Storage's synchronous design is the reason it is limited to documents.
```

## Quick revision {#quick-revision}

- Web Storage = `localStorage` + `sessionStorage`; same `Storage` interface: `length`, `key`, `getItem`, `setItem`, `removeItem`, `clear`.
- Scope: origin (scheme + host + port). No path scoping, no subdomain sharing. Third-party iframes get partitioned storage.
- `localStorage`: shared across tabs, persists until removed or evicted (private mode, user clearing, Safari 7-day ITP rule).
- `sessionStorage`: per tab; survives reload and navigation; destroyed on close; copied to opener-created and duplicated tabs; often restored when a closed tab is reopened.
- `setItem` stores `String(value)`; `getItem` returns `null` for a missing key; `removeItem` on a missing key is a no-op.
- Errors: `QuotaExceededError` on write; `SecurityError` on access when blocked or sandboxed; no `window` during SSR.
- Synchronous, main-thread, documents only (not workers). Keep values small.
- Not sent with HTTP requests; readable by any script on the page.

## Key takeaways {#key-takeaways}

- Web Storage gives each origin a simple, synchronous string store that never travels to the server.
- `localStorage` is for small, non-sensitive data shared across tabs; `sessionStorage` is for state that belongs to one tab's workflow.
- Everything is a string: serialise deliberately and parse defensively.
- Storage can be full, blocked, absent on the server or wiped by the browser, so access it through a guarded helper and treat it as a cache.
- Its synchronous design is why it is limited to small data and unavailable in workers; larger or structured data belongs in IndexedDB.
