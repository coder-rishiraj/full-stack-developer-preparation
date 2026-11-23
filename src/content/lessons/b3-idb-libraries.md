---
summary: The raw IndexedDB API is event-based and verbose, so production apps usually reach it through a wrapper. You will learn what the main wrappers — idb, idb-keyval, Dexie and localForage — add, which rules they cannot remove, and how to choose one for a project.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what problems IndexedDB wrapper libraries solve and which IndexedDB rules still apply through them
  - Write open, upgrade, read, write and cursor code with idb's promise API
  - Compare idb, idb-keyval, Dexie and localForage by abstraction level, size and features
  - Choose a wrapper for a given project, including persisting a query cache
  - Recognise transaction-lifetime bugs in wrapper-based code
---

## Introduction

Reading one record with the raw IndexedDB API ([[b3-indexeddb]]) takes an open request with three handlers, a transaction, an object store and a get request with two more handlers. Every team that uses IndexedDB ends up writing the same promise helpers, the same migration scaffolding and the same "wait for the transaction to complete" function. **Wrapper libraries** package those helpers, test them across browsers and, in some cases, add a query language, typed schemas and reactive queries.

They differ a lot in how much they hide. At one end, `idb` is a thin promise layer that keeps the IndexedDB model intact. At the other, Dexie is a small database library with its own schema syntax and query builder. In between sit `idb-keyval`, which pretends IndexedDB is a simple key-value map, and the older `localForage`, which offers a `localStorage`-style API over whatever storage is available.

No wrapper changes what the browser does. Transactions still auto-commit when you stop issuing requests ([[b3-idb-async-model]]); schemas still change only through version upgrades; data is still origin-scoped, evictable and readable by any script on the page. A wrapper makes the right code shorter. It cannot make the wrong code correct.

## Before you start

- [[b3-indexeddb]] — databases, stores, indexes, transactions, cursors.
- [[b3-idb-async-model]] — requests, events and why some awaits end a transaction.
- [[b1-async-await]] and [[b1-async-iterators]] — the syntax the libraries lean on.
- [[b4-tanstack-query]] — for the cache-persistence section.

## The intuition

Think of the raw API as a manual gearbox and the wrappers as progressively more automatic cars. `idb` adds power steering: same controls, less effort. `idb-keyval` is a scooter: one job, no gears to think about. Dexie is an automatic with cruise control: you describe where you want to go (`where('age').above(30)`) and it chooses the gears. The road — the browser's storage engine with its rules — is the same for all of them, and you can still drive off it.

## What every wrapper solves

1. **Promises instead of events.** `await db.get('notes', id)` instead of `onsuccess`/`onerror` pairs.
2. **A completion signal.** A promise for the transaction's `complete`, so "saved" means saved.
3. **Upgrade scaffolding.** A callback that receives `oldVersion` and the version-change transaction.
4. **Shortcuts.** One-call reads and writes that open a transaction, do one operation and finish.
5. **Cross-browser fixes.** Workarounds for historical engine bugs, tested in CI.

Most also offer TypeScript types for stores and values.

## idb: a thin promise layer

`idb` (by Jake Archibald; version 8 at the time of writing) mirrors the IndexedDB API one to one but returns promises. Everything in [[b3-indexeddb]] maps directly onto it, which makes it the default choice when you understand IndexedDB and want less boilerplate. It is about 1 kB compressed.

### Opening and upgrading

```js title="idb-open.js"
import { openDB } from 'idb';

const db = await openDB('notes-app', 2, {
  upgrade(db, oldVersion, newVersion, transaction) {
    // Same fall-through migration as the raw API.
    switch (oldVersion) {
      case 0:
        db.createObjectStore('notes', { keyPath: 'id' });
      case 1:
        transaction.objectStore('notes').createIndex('by_updated', 'updatedAt');
    }
  },
  blocked() {
    console.warn('Close other tabs of this app to finish the update.');
  },
  blocking() {
    // Another tab wants a newer version: let it proceed.
    db.close();
  },
  terminated() {
    console.warn('The browser closed the database connection.');
  },
});
```

`upgrade` is `onupgradeneeded`; `blocked` and `blocking` correspond to the open request's `blocked` event and the connection's `versionchange` event; `terminated` is the connection's abnormal `close`. The callbacks have the same rules as the events they wrap — in particular, `upgrade` must not await anything other than its own transaction's requests.

### Shortcuts and transactions

For single operations, the database object has shortcut methods that each run in their own transaction:

```js title="idb-shortcuts.js"
await db.put('notes', { id: 'n1', text: 'Buy milk', updatedAt: Date.now() });
const note = await db.get('notes', 'n1');
const recent = await db.getAllFromIndex('notes', 'by_updated',
  IDBKeyRange.lowerBound(Date.now() - 86_400_000));
const total = await db.count('notes');
```

Shortcuts are convenient but each is a separate transaction, so two shortcut calls are **not** atomic. For related writes, open a transaction explicitly:

```js title="idb-transaction.js"
const tx = db.transaction(['notes', 'outbox'], 'readwrite');
await Promise.all([
  tx.objectStore('notes').put(note),
  tx.objectStore('outbox').put({ noteId: note.id, op: 'upsert' }, note.id),
  tx.done,
]);
```

`tx.done` resolves on `complete` and rejects on `error` or `abort`. Placing both writes and awaiting them together with `tx.done` is the pattern the library recommends: all requests are issued while the transaction is active, and one `await` waits for the commit. When a transaction has a single store, `tx.store` is a shortcut for it.

### Cursors as async iteration

`idb` makes cursors async-iterable:

```js title="idb-cursor.js"
const tx = db.transaction('notes', 'readwrite');
for await (const cursor of tx.store.iterate()) {
  if (cursor.value.archived === undefined) {
    cursor.update({ ...cursor.value, archived: 0 });
  }
}
await tx.done;
```

Each loop step resumes on the cursor's own success event, so the transaction stays active. Put an `await fetch()` inside that loop and the transaction commits underneath you exactly as with the raw API. (These `idb` snippets need a browser and the `idb` package; they were not run here.)

### TypeScript

`idb` accepts a schema type that types every store, key, value and index:

```ts title="idb-types.ts"
import { openDB, type DBSchema } from 'idb';

interface NotesDB extends DBSchema {
  notes: {
    key: string;
    value: { id: string; text: string; updatedAt: number };
    indexes: { by_updated: number };
  };
}

const db = await openDB<NotesDB>('notes-app', 1, {
  upgrade(db) {
    db.createObjectStore('notes', { keyPath: 'id' }).createIndex('by_updated', 'updatedAt');
  },
});
const n = await db.get('notes', 'n1'); // typed as the value type | undefined
```

The types are a compile-time promise only. IndexedDB does not validate record shapes, so data written by older app versions can still differ; validate on read (for example with zod) if that matters.

## idb-keyval: a key-value store

`idb-keyval` (by the same author) gives you `get`, `set`, `del`, `update`, `keys`, `values`, `entries` and `clear` over a single object store in its own database:

```js title="idb-keyval.js"
import { get, set, update } from 'idb-keyval';

await set('settings', { theme: 'dark', fontSize: 16 });
await update('visits', (n) => (n ?? 0) + 1);
console.log(await get('settings'));
```

It is the natural replacement for `localStorage` when values are structured, large or binary, or when you need storage in a service worker ([[b3-idb-vs-localstorage]]). There are no indexes and no ranges; if you need queries, you have outgrown it. `createStore(dbName, storeName)` lets you use a custom database and store, but each `idb-keyval` store expects to own its database, so do not point it at a database you also manage with migrations.

`update` reads and writes inside one transaction, which makes it safe against two concurrent increments in the same page — something `get` followed by `set` is not.

## Dexie: a database library

Dexie (version 4 at the time of writing) defines schema with a compact string syntax and adds a query builder, bulk operations, hooks and reactive queries.

```js title="dexie-basics.js"
import Dexie from 'dexie';

const db = new Dexie('notes-app');
db.version(1).stores({
  // Primary key first, then indexed fields.
  notes: 'id, updatedAt, *tags, [listId+dueAt]',
});

await db.notes.bulkPut([
  { id: 'n1', listId: 'l1', dueAt: 5, updatedAt: 1, tags: ['work'] },
  { id: 'n2', listId: 'l1', dueAt: 2, updatedAt: 2, tags: ['home'] },
]);
const work = await db.notes.where('tags').equals('work').toArray();
const due = await db.notes
  .where('[listId+dueAt]').between(['l1', Dexie.minKey], ['l1', Dexie.maxKey])
  .toArray();
```

In the schema string, the first entry is the primary key (`++id` would mean auto-increment, `&email` a unique index), `*tags` is a multiEntry index, and `[listId+dueAt]` is a compound index. Dexie translates each `where` into the matching key range on the matching index — the same work you would do by hand with `IDBKeyRange`. When a query cannot use an index, `filter(fn)` scans in JavaScript, which is correct but no faster than iterating yourself.

Dexie also handles schema changes declaratively: add `db.version(2).stores({...})` with the new definition and an optional `.upgrade(tx => ...)` for data migration; Dexie computes which stores and indexes to create or delete.

Two features set it apart. **`liveQuery`** (and `useLiveQuery` from `dexie-react-hooks`) re-runs a query when relevant data changes, including changes made in other tabs, which makes IndexedDB usable as a reactive local state store. **Dexie Cloud** is an optional paid sync service built on it.

Dexie transactions are explicit too: `db.transaction('rw', db.notes, db.outbox, async () => { ... })`. Inside the callback, Dexie tracks its own promises so that awaiting Dexie operations keeps the transaction alive. Awaiting a `fetch` inside it still lets the underlying IndexedDB transaction commit, and Dexie then throws an error telling you so.

## localForage: a localStorage-style API

localForage offers `getItem`, `setItem`, `removeItem` with promises, storing in IndexedDB when available and falling back to other drivers (historically WebSQL, then `localStorage`). It was very popular when IndexedDB support was uneven. Today every browser supports IndexedDB, the fallbacks rarely matter, and the project has had few releases in recent years. For new code, `idb-keyval` covers the same use case with a smaller, maintained library; you will still meet localForage in existing codebases.

## Persisting a query cache

Server-state libraries keep fetched data in memory. Persisting that cache to IndexedDB lets a returning user see the last data instantly while fresh data loads. With [[b4-tanstack-query]] v5 this uses a persister:

```js title="query-persist.js"
import { QueryClient } from '@tanstack/react-query';
import { persistQueryClient } from '@tanstack/react-query-persist-client';
import { createAsyncStoragePersister } from '@tanstack/query-async-storage-persister';
import { get, set, del } from 'idb-keyval';

const queryClient = new QueryClient({
  defaultOptions: { queries: { gcTime: 24 * 60 * 60 * 1000 } },
});

persistQueryClient({
  queryClient,
  persister: createAsyncStoragePersister({
    storage: { getItem: get, setItem: set, removeItem: del },
  }),
  maxAge: 24 * 60 * 60 * 1000,
});
```

`idb-keyval` acts as the async storage; the persister serialises the cache and writes it under one key, throttled. `gcTime` must be at least `maxAge`, or queries are garbage-collected from memory before they are worth restoring. Bump the persister's `buster` string when the shape of cached data changes, so stale caches are discarded. (Requires the listed packages; not run here.)

## Choosing

| Library | Abstraction | Queries | Size | Use when |
|---|---|---|---|---|
| Raw API | None | Manual ranges and cursors | 0 | Learning, tiny utilities, or building a wrapper |
| `idb` | Promises over the real API | Same as raw, typed | About 1 kB | You know IndexedDB and want it ergonomic |
| `idb-keyval` | Key-value map | None | Very small | Replacing `localStorage`, caches, persisters |
| Dexie | Database library | Query builder, compound indexes, live queries | Tens of kB | App-level local database, reactive UI, sync |
| localForage | `localStorage`-like | None | Larger | Existing code; rarely for new projects |

The deciding questions are: do you need queries beyond "get by key" (then `idb` or Dexie), do you want reactivity or sync (Dexie), and how much does bundle size matter (`idb` or `idb-keyval`). Whichever you pick, centralise store names and the open/upgrade code in one module, so every part of the app shares one schema and one connection.

## Common mistakes

- **Using shortcuts for writes that must be atomic.** Each `db.put` shortcut is its own transaction.
- **Awaiting network work inside a wrapper's transaction.** The browser rule still applies.
- **Forgetting `tx.done`.** Without it, errors surface late or not at all and "saved" is premature.
- **Two libraries managing one database.** Each expects to own versions and schema; give them separate databases.
- **Trusting TypeScript schema types as validation.** Old records may not match; validate on read.

## Interview perspective

**"Would you use IndexedDB directly in production?"** Usually through `idb` or Dexie, and explain why: promises, a commit signal, upgrade scaffolding and tested browser workarounds. Then show you know what wrappers cannot change: transaction lifetime, versioned schema, quota and security.

**"idb or Dexie?"** `idb` when you want the real model with minimal size; Dexie when you want queries, declarative schema changes and live queries for a local-first UI.

```quiz
Q: With idb, you call `await db.put('notes', a)` then `await db.put('outbox', b)`. A crash happens between them. What state can the database be in?
- [ ] Neither write, because idb batches shortcuts
- [x] The note saved without the outbox entry
- [ ] Both writes, because idb retries
- [ ] The database is corrupted
> Each shortcut runs its own transaction, so the first can commit and the second never run. Put both in one `db.transaction(['notes', 'outbox'], 'readwrite')` and await `tx.done`.
```

```quiz
Q: In the Dexie schema string `'++id, &email, *tags'`, what does `*tags` declare?
- [ ] A unique index on `tags`
- [ ] The primary key
- [x] A multiEntry index, so each array element of `tags` is indexed
- [ ] A compound index
> `++` marks an auto-increment primary key, `&` a unique index, `*` a multiEntry index, and `[a+b]` a compound index.
```

```quiz
Q: Which statement about wrappers is true?
- [ ] They let you await fetch() inside a transaction safely
- [ ] They remove the need for version numbers
- [x] They make correct IndexedDB code shorter but keep the browser's transaction and schema rules
- [ ] They encrypt stored data
> Wrappers sit on top of the same browser API. Transactions still auto-commit, schema changes still need upgrades, and data is still plain and readable by page scripts.
```

## Practice

1. Rewrite the raw `openNotesDb` and `rename` functions from the earlier lessons with `idb`, including `blocking` and `tx.done`.
2. Replace a `localStorage`-based settings module with `idb-keyval`, keeping a synchronous in-memory copy for the first render.
3. Model a to-do app in Dexie with a compound index `[listId+dueAt]`, and write the query for "overdue items in list `l1`, oldest first".
4. Persist a TanStack Query cache with `idb-keyval` and verify in DevTools → Application → IndexedDB that the cache key appears.

## Quick revision {#quick-revision}

- Wrappers add promises, a completion signal, upgrade scaffolding, shortcuts, types and browser fixes.
- They do not change transaction auto-commit, versioned schema, quota, eviction or XSS exposure.
- `idb`: thin, about 1 kB; `openDB(name, version, { upgrade, blocked, blocking, terminated })`; shortcuts are separate transactions; `tx.done`; async-iterable cursors; `DBSchema` types.
- `idb-keyval`: `get/set/del/update/keys`; no queries; good `localStorage` replacement and persister storage.
- Dexie: schema strings (`++id`, `&unique`, `*multi`, `[a+b]`), `where` query builder, declarative versions, `liveQuery`, optional cloud sync.
- localForage: `localStorage`-style API with fallbacks; legacy for new code.
- TanStack Query persistence: `createAsyncStoragePersister` with idb-keyval; `gcTime ≥ maxAge`; `buster` on shape changes.

## Key takeaways {#key-takeaways}

- Use a wrapper in production, but learn the raw model first; every wrapper bug is a raw-API rule.
- `idb` keeps the real API and adds ergonomics; Dexie adds a query layer and reactivity.
- Shortcut methods are not atomic together; use an explicit transaction and await its completion.
- Pick by query needs, reactivity and bundle size, and keep one module that owns the schema.
