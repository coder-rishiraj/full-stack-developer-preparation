---
summary: localStorage and IndexedDB both keep data in the browser across visits, but they differ in almost every other way — sync vs async, strings vs structured values, a few megabytes vs a share of the disk, no transactions vs full transactions. You will learn to compare them precisely and pick the right one for a given feature.
difficulty: intermediate
minutes: 35
objectives:
  - Compare localStorage and IndexedDB on API model, data types, capacity, querying, transactions and worker availability
  - Explain why synchronous localStorage calls can hurt responsiveness and when that matters
  - Choose the right storage for a feature, including when neither is right
  - Identify the security properties both share and what that means for tokens and secrets
  - Plan a migration of existing localStorage data into IndexedDB
---

## Introduction

Two features in the same app: remembering whether the user picked dark mode, and keeping 3,000 cached chat messages with their image attachments so the app works offline. Both need data that survives a page reload. They should not use the same storage.

The browser gives you two general-purpose, script-controlled stores that persist across sessions: **`localStorage`**, from the [[b3-web-storage|Web Storage API]], and **IndexedDB** ([[b3-indexeddb]]). `localStorage` is a tiny synchronous string map: easy to use, hard to misuse for small things, and wrong for big ones. IndexedDB is an asynchronous transactional database: more ceremony, and the right tool once data is large, structured, binary, queried by field, or needed in a worker.

This lesson compares them on every axis that decides real choices, with the reasoning behind each difference, and ends with a decision guide.

## Before you start

- [[b3-web-storage]] — `getItem`, `setItem`, the `storage` event, and how `sessionStorage` differs.
- [[b3-indexeddb]] — databases, object stores, transactions and indexes.
- [[b3-storage-serialization]] — why Web Storage only holds strings.
- [[b3-browser-event-loop]] — why blocking the main thread delays clicks and rendering.

## The intuition

`localStorage` is a sticky note on the monitor: you can read it at a glance, without asking anyone, but it fits only a few words, and if you try to write a novel on it everything else stops while you write. IndexedDB is a filing room with a clerk: you hand over a request and get on with your work, the clerk comes back with the answer, and the room holds as much as the building allows — but you have to fill in a request slip every time.

The analogy captures the trade-off: direct and instant versus delegated and scalable. Where it stops working: the sticky note is not actually tiny on disk, and the browser does read it from memory most of the time; the real cost is that *your* thread waits for any work it does need.

## The comparison

| Aspect | `localStorage` | IndexedDB |
|---|---|---|
| API style | Synchronous methods; result returned directly | Asynchronous requests; result delivered by events (or promises via a wrapper) |
| Values | Strings only | Any structured-cloneable value: objects, arrays, `Date`, `Map`, `Blob`, `File`, typed arrays |
| Keys | Strings | Numbers, strings, dates, binary, arrays (sorted, so ranges work) |
| Capacity | About 5 MB per origin in current browsers (counted in UTF-16 characters) | A share of available disk, decided by the browser's quota policy; typically hundreds of MB or more |
| Querying | Look up by exact key, or iterate all keys | Key ranges, secondary indexes, cursors, counts |
| Atomic multi-write | No; each `setItem` is separate | Yes; transactions commit or roll back as a unit |
| Schema | None | Object stores and indexes, versioned with migrations |
| Workers and service workers | Not available | Available |
| Cross-tab change notification | `storage` event in other tabs | None built in; use [[b3-broadcast-channel]] |
| Readable by any script on the origin | Yes | Yes |
| Ergonomics | Trivial | Verbose; usually wrapped ([[b3-idb-libraries]]) |

The rest of the lesson explains the rows that drive decisions.

## Synchronous vs asynchronous

`localStorage.getItem('theme')` returns the string immediately. That convenience has a cost: the call runs on the thread that made it. Browsers load an origin's `localStorage` into memory, typically on first access, so the very first call on a page can wait for disk, and every `setItem` must at some point be persisted. On a slow device or with a few megabytes of data, these calls can take milliseconds — on the main thread, during which no click handler, animation frame or rendering can run.

For a theme flag read once on startup, this does not matter. For an app that serialises a 2 MB state tree into `localStorage` on every keystroke, it does: `JSON.stringify` of the whole tree plus the write happens synchronously each time, and typing becomes sluggish.

IndexedDB calls return immediately with a request object; the disk work and much of the bookkeeping happen elsewhere, and the result arrives as a later event. The main thread keeps handling input in the meantime. Note what is *not* free: the value you `put` is structured-cloned synchronously on your thread, so storing a huge object still costs CPU at the call site. For very large writes, doing them from a [[b3-dedicated-workers|worker]] moves even that off the main thread — something `localStorage` cannot do, since it does not exist in workers.

The asynchronous model brings its own rules — chiefly that transactions commit when you stop issuing requests. Those are covered in [[b3-idb-async-model]].

## Strings vs structured values

`localStorage` converts everything to a string with `String(value)`. That is easy to forget and produces quiet bugs. This program runs in Node 22 with its experimental Web Storage implementation, which follows the same rules as browsers:

```js title="string-coercion.js"
localStorage.clear();
localStorage.setItem('count', 5);
localStorage.setItem('user', { name: 'Ada' });
localStorage.setItem('flag', false);
console.log(typeof localStorage.getItem('count'), localStorage.getItem('count') + 1);
console.log(localStorage.getItem('user'));
console.log(localStorage.getItem('flag') ? 'truthy' : 'falsy');
console.log(localStorage.getItem('missing'));
```

```output
string 51
[object Object]
truthy
null
```

The number came back as `'5'`, so `+ 1` concatenated. The object became the useless string `'[object Object]'`. And `false` became `'false'`, a non-empty string, which is truthy — a classic feature-flag bug. The fix is to `JSON.stringify` on the way in and `JSON.parse` on the way out, which brings its own limits: `Date` becomes a string, `Map` and `Set` become `{}`, `undefined` disappears, and binary data needs base64 encoding that inflates it by about a third ([[b3-storage-serialization]]).

IndexedDB stores the value itself via structured clone. A `Date` comes back as a `Date`, a `Blob` as a `Blob`, without encoding. For images and files this is decisive: a 3 MB photo stored in `localStorage` as base64 takes about 4 MB of characters — which, at two bytes per UTF-16 character, can exceed the whole quota on its own.

## Capacity and eviction

The HTML specification suggests an arbitrary limit for Web Storage and browsers settled on about 5 MB per origin (in practice, about 5 million UTF-16 characters for keys plus values). Exceeding it throws a `QuotaExceededError` from `setItem`.

IndexedDB shares the origin's general storage quota with the Cache API, OPFS and service-worker caches ([[b3-storage-quota]]). The limit depends on the browser and free disk space and is much larger — commonly a large fraction of free disk in Chromium, with different policies in Firefox and Safari. Do not hard-code a number; ask `navigator.storage.estimate()`, and request `navigator.storage.persist()` if losing the data would hurt the user.

Both are "best effort" by default: under storage pressure, the browser may evict an origin's data, and Safari removes script-writable storage — both `localStorage` and IndexedDB — for sites without user interaction in the last seven days of use. Neither is a place for the *only* copy of important user data unless it is persisted and synced.

## Querying and transactions

With `localStorage` the only lookup is by exact key. To find "all drafts updated today" you would read every key, parse every value and filter in JavaScript. With IndexedDB you create an index on `updatedAt` and ask for a key range; the engine walks only the matching part of a sorted structure.

Equally important is atomicity. Saving a draft and adding it to an "unsynced" list is two `setItem` calls in `localStorage`; if the tab crashes between them, the two are inconsistent. In IndexedDB, both writes go in one `readwrite` transaction and commit together or not at all.

## What they share: origin scope and security

Both are scoped to the origin (scheme, host, port), both are partitioned when the page runs inside a third-party iframe in modern browsers, both persist until cleared, and both are **fully readable and writable by any JavaScript running on the origin**. An [[b3-xss|XSS]] vulnerability exposes them equally. Moving an access token from `localStorage` to IndexedDB is not a security improvement. If a token must not be readable by scripts, keep it in an `HttpOnly` cookie ([[b3-storage-security]]).

Also shared: neither is synced across devices or browsers, and private browsing modes give both a temporary store that is discarded when the session ends.

## Choosing

```mermaid title="Picking browser storage"
flowchart TD
  A{"Secret the page's scripts should not read?"} -->|yes| C["HttpOnly cookie, or keep it on the server"]
  A -->|no| B{"HTTP responses to replay offline?"}
  B -->|yes| CA["Cache API"]
  B -->|no| D{"Small, string-like, read synchronously at startup?"}
  D -->|yes| LS["localStorage"]
  D -->|no| IDB["IndexedDB (via a wrapper)"]
```

Good fits for `localStorage`: theme, language, a dismissed-banner flag, the last selected tab, a feature flag override for development — a few short values, read synchronously so the first render is right without flicker.

Good fits for IndexedDB: offline data, cached API payloads beyond a few hundred kilobytes, drafts with attachments, sync queues, anything accessed from a service worker, anything queried by a field other than its key.

Also consider `sessionStorage` (per-tab, cleared when the tab closes) for wizard state, and OPFS for large file-like data with random access.

## Migrating from localStorage to IndexedDB

Apps often start with `localStorage` and outgrow it. A safe one-time migration:

```js title="migrate-to-idb.js"
async function migrateDrafts(db) {
  const raw = localStorage.getItem('drafts');
  if (raw === null) return 0; // nothing to migrate, or already migrated
  const drafts = JSON.parse(raw);
  await new Promise((resolve, reject) => {
    const tx = db.transaction('drafts', 'readwrite');
    for (const d of drafts) tx.objectStore('drafts').put(d);
    tx.oncomplete = resolve;
    tx.onerror = () => reject(tx.error);
  });
  // Remove the old copy only after the transaction is durable.
  localStorage.removeItem('drafts');
  return drafts.length;
}
```

The order matters: write everything in one transaction, wait for `complete`, and only then remove the old key. Removing first, or removing on a request's `success`, risks losing data if the transaction aborts. Because `removeItem` happens last, a crash midway leaves the old data in place and the migration simply runs again next time; `put` makes the rerun safe. (Needs a browser with a `drafts` store; not run here.)

## Common mistakes

- **Storing non-strings in `localStorage` without JSON.** Numbers concatenate, booleans are always truthy, objects become `'[object Object]'`.
- **Large state in `localStorage` on every change.** Synchronous serialisation and writes block input; debounce, or move the data to IndexedDB.
- **Thinking IndexedDB is more secure.** Both are readable by any script on the origin.
- **Using `localStorage` from a service worker.** It is undefined there; use IndexedDB.
- **Assuming either is permanent.** Both can be evicted or cleared; persist important data to a server.

## Interview perspective

**"localStorage vs IndexedDB?"** Give the axes in order of importance: sync vs async, strings vs structured and binary values, about 5 MB vs a share of disk, key lookup vs indexes and ranges, no transactions vs transactions, main thread only vs workers. Then the shared properties: origin-scoped, XSS-readable, evictable. Close with a concrete rule of thumb.

**Follow-up: "Is IndexedDB always faster?"** No. For one tiny value read at startup, `localStorage` is simpler and avoids an asynchronous round trip and a flash of default content. IndexedDB wins as size, frequency and structure grow, because it does not block the main thread on disk and can query only what is needed.

**Follow-up: "Where would you store a JWT?"** In neither if you can avoid it; an `HttpOnly`, `Secure`, `SameSite` cookie keeps it away from scripts.

```quiz
Q: `localStorage.setItem('enabled', false)` then `if (localStorage.getItem('enabled'))` — which branch runs?
- [ ] The else branch, because the stored value is `false`
- [x] The if branch, because the stored value is the string `'false'`, which is truthy
- [ ] Neither; `setItem` throws for booleans
- [ ] It depends on the browser
> Web Storage converts values with `String()`, so `false` is stored as `'false'`. Any non-empty string is truthy. Parse it back with `JSON.parse` or compare to `'true'`.
```

```quiz
Q: Why is moving an access token from localStorage to IndexedDB not a security fix against XSS?
- [ ] IndexedDB is unencrypted while localStorage is encrypted
- [x] Any script running on the origin can read both
- [ ] IndexedDB data is sent to the server with every request
- [ ] It is a fix; IndexedDB is isolated from scripts
> Both stores are exposed to all JavaScript on the origin, which includes injected scripts. Neither is encrypted against the page's own code, and neither is sent automatically with requests (that is cookies).
```

```quiz
Q: A service worker needs to record failed POST requests for later retry. Which storage can it use?
- [ ] localStorage
- [ ] sessionStorage
- [x] IndexedDB
- [ ] Any of them
> Web Storage is not exposed in workers, including service workers, because its synchronous API would block them. IndexedDB is available in all worker types.
```

## Practice

1. Write `getJSON(key, fallback)` and `setJSON(key, value)` helpers for `localStorage` that survive missing keys and corrupt JSON.
2. Measure: in a browser, time `localStorage.setItem` of a 2 MB JSON string with `performance.now()`, then the same data as one IndexedDB `put`, measuring only the synchronous part of the call. Explain the difference.
3. Classify these: UI language, offline product catalogue of 20,000 items, a draft with an attached PDF, an "onboarding complete" flag, a retry queue in a service worker.
4. Implement the migration above for a `settings` key, and make it safe to run twice.

## Quick revision {#quick-revision}

- `localStorage`: synchronous, strings only, about 5 MB per origin, key lookup only, no transactions, main thread only, `storage` event across tabs.
- IndexedDB: asynchronous, structured and binary values, share of disk quota, indexes and ranges, transactions, available in workers.
- Non-string values in `localStorage` are coerced with `String()`; use JSON, mind its limits.
- Synchronous storage blocks the main thread; matters for large or frequent writes.
- Both: origin-scoped, partitioned in third-party contexts, XSS-readable, evictable, not synced.
- Use `localStorage` for tiny startup preferences; IndexedDB for data, offline, binary, workers; cookies (`HttpOnly`) for secrets; Cache API for HTTP responses.
- Migrate by writing to IndexedDB, waiting for `complete`, then removing the old key.

## Key takeaways {#key-takeaways}

- The two stores solve different problems: tiny synchronous preferences versus a real asynchronous database.
- `localStorage` stringifies everything, which causes silent bugs with numbers, booleans and objects.
- IndexedDB's advantages grow with size, structure, binary data, query needs and worker use.
- Neither protects secrets from scripts on the page, and neither is guaranteed permanent.
- Choose by asking what the data is, how big it gets, how it is queried and which threads need it.
