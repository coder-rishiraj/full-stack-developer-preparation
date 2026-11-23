---
summary: IndexedDB is the browser's built-in transactional database for structured data. You will learn how databases, object stores, indexes, transactions and cursors fit together, how schema versions are upgraded, and how to write IndexedDB code that does not lose data or hit the classic transaction-lifetime bugs.
difficulty: intermediate
minutes: 70
objectives:
  - Explain the IndexedDB hierarchy of database, object store, index and record, and how keys identify records
  - Open a database and write a versioned onupgradeneeded migration that works for every older version
  - Choose transaction scope and mode, and predict when a transaction commits, aborts or becomes inactive
  - Design object stores and indexes (in-line vs out-of-line keys, unique and multiEntry indexes) for a given query
  - Iterate and page through records with cursors and IDBKeyRange
  - Debug the common failures — missing stores, TransactionInactiveError, ConstraintError and blocked upgrades
---

## Introduction

A notes app wants to work on a train with no signal. The user writes ten notes offline, attaches two photos, closes the tab, and expects everything to be there when they reopen it tomorrow. Later, when the network returns, the app must know which notes still need to be uploaded.

[[b3-web-storage|`localStorage`]] cannot do this well. It stores only strings, every call blocks the main thread, and browsers give it about 5 MB per origin. Photos would have to be base64-encoded into strings, and finding "all notes not yet synced" would mean loading and parsing every note.

**IndexedDB** is the browser's answer: an asynchronous, transactional database built into every modern browser. It stores JavaScript values — objects, arrays, dates, `Blob`s and `File`s — not just strings. It can hold hundreds of megabytes or more (subject to [[b3-storage-quota|quota]]), it can look records up by secondary fields through **indexes**, and every read and write happens inside a **transaction**, so a group of writes either all happen or none do.

You meet IndexedDB in offline-first apps and Progressive Web Apps (PWAs), in mail and chat clients that cache thousands of messages, in editors that keep drafts, in libraries that persist a query cache between visits, and in service workers that need structured data alongside the [[b3-sw-cache-api|Cache API]]. Firebase, Workbox and many state-persistence libraries use it under the hood.

The raw API is famously verbose, and most production code uses a small wrapper ([[b3-idb-libraries]]). But wrappers do not remove the underlying rules — transactions still auto-commit, schema changes still need a version bump — and the bugs people hit with wrappers are bugs in their understanding of those rules. This lesson teaches the real API so the rules make sense.

## Before you start

- **Objects, arrays and closures in JavaScript** — the values you will store and the callbacks you will write.
- **Events and callbacks** — IndexedDB reports results through `success` and `error` events. See [[b3-browser-event-loop]].
- **Promises and `async`/`await`** — used to wrap the event API. See [[b1-promises]] and [[b1-async-await]].
- **Structured clone** — the algorithm IndexedDB uses to copy values in. See [[b1-structured-clone]].
- **Web Storage** — useful as the point of comparison. See [[b3-web-storage]].

## The intuition

Picture a filing cabinet that belongs to one website. The cabinet is a **database**. Inside are drawers, each holding one kind of thing — a `notes` drawer, a `photos` drawer. Each drawer is an **object store**. Every folder in a drawer has a label on its tab, and the drawer keeps folders sorted by that label; the label is the record's **key**. Because folders are sorted, "give me folders `n-100` to `n-200`" is fast.

If you often need notes by tag, you can add a card index to the drawer: a second sorted list mapping each tag to the labels of the folders that carry it. That card index is an **index**. The drawer keeps it up to date automatically every time a folder is added or changed.

Finally, you cannot open drawers whenever you like. You ask a clerk for a **transaction** — "I need the `notes` and `photos` drawers, read-write" — do your work through the clerk, and the clerk files everything in one go when you stop asking for things. If anything goes wrong midway, the clerk puts every folder back the way it was.

The analogy stops in two places. The clerk does not wait for you to say "done" — a transaction finishes as soon as you have no outstanding requests and your current callback ends, which is the root of the most common IndexedDB bug. And changing which drawers exist is not something you can do in an ordinary transaction; it needs a special **version change** that happens only when the database is opened with a higher version number.

```mermaid title="How IndexedDB is organised for one origin"
flowchart TB
  O["Origin https://notes.example"] --> D1[("Database notes-app v3")]
  O --> D2[("Database analytics v1")]
  D1 --> S1["Object store notes (keyPath id)"]
  D1 --> S2["Object store photos (out-of-line keys)"]
  S1 --> I1["Index by_updated"]
  S1 --> I2["Index by_tag (multiEntry)"]
  S1 --> R1["Records sorted by key"]
  S2 --> R2["Blob records"]
```

## What IndexedDB is, precisely

IndexedDB is a **key-value object database**, not a relational one. There is no SQL, no joins, no schema for the *fields* of a record — only for which stores and indexes exist. Each record is a pair of a **key** and a **value**:

- The **value** is any value the [[b1-structured-clone|structured clone algorithm]] can copy: plain objects, arrays, strings, numbers, booleans, `null`, `Date`, `RegExp`, `Map`, `Set`, `ArrayBuffer` and typed arrays, `Blob`, `File`, and nested combinations of them. Functions, DOM nodes and class prototypes cannot be stored; trying to store a function throws a `DataCloneError`, and a class instance comes back as a plain object without its methods.
- The **key** must be a *valid key*: a number (not `NaN`), a valid `Date`, a string, a binary value (`ArrayBuffer` or a typed-array view), or an array whose elements are all valid keys. Booleans, `null`, `undefined` and plain objects are **not** valid keys.

Keys are kept in a defined sort order, which is why ranges and cursors work. Across types the order is: numbers < dates < strings < binary < arrays. Within a type the order is natural — numbers numerically, strings by UTF-16 code unit, arrays element by element. So `[2024, 'b']` sorts after `[2024, 'a']`, and every string key sorts after every number key.

The scope of everything is the **origin** (scheme, host and port). `https://app.example` cannot read `https://admin.example`'s databases. In recent browsers storage is additionally **partitioned** when your page is embedded as a third-party iframe, so the same origin embedded under two different top-level sites sees two separate sets of databases.

The value-copy rule has a consequence that surprises people: IndexedDB stores a *copy*, taken at the moment you call `put` or `add`. Mutating your object afterwards changes nothing in the database. This Node program shows the clone rules on their own (IndexedDB uses the same algorithm as `structuredClone`):

```js title="clone-rules.js"
const original = { id: 1, when: new Date(0), tags: new Set(['a']), nested: { n: 1 } };
const copy = structuredClone(original);
original.nested.n = 99;
console.log(copy.nested.n, copy.when instanceof Date, copy.tags.has('a'));
try { structuredClone({ fn() {} }); } catch (e) { console.log(e.name); }
class User { constructor(n) { this.name = n; } greet() { return 'hi'; } }
const u = structuredClone(new User('Ada'));
console.log(u instanceof User, u.name, typeof u.greet);
```

```output
1 true true
DataCloneError
false Ada undefined
```

The copy kept the `Date` and the `Set` as real types (something `JSON.stringify` cannot do), was unaffected by the later mutation, refused the function, and turned the `User` instance into a plain object. When you read records back, you get the same shape: data, not behaviour.

## The API at a glance

Every IndexedDB operation follows the same rhythm:

1. Call a method such as `store.get(key)`. It returns immediately with an **`IDBRequest`** object; no result yet.
2. Attach `onsuccess` and `onerror` handlers (or `addEventListener`).
3. Later, as a separate task on the [[b3-browser-event-loop|event loop]], the browser fires `success` with the answer in `request.result`, or `error` with a `DOMException` in `request.error`.

The main objects and how you reach them:

| Object | Obtained from | Role |
|---|---|---|
| `IDBFactory` | `indexedDB` (global, also in workers) | Open and delete databases |
| `IDBOpenDBRequest` | `indexedDB.open(name, version)` | Delivers the connection, plus `upgradeneeded` and `blocked` |
| `IDBDatabase` | `openRequest.result` | A connection; starts transactions |
| `IDBTransaction` | `db.transaction(stores, mode)` | Unit of work with a fixed scope and mode |
| `IDBObjectStore` | `tx.objectStore(name)` | Read and write records |
| `IDBIndex` | `store.index(name)` | Look records up by an indexed field |
| `IDBCursor` | `store.openCursor(range)` | Walk records one at a time in key order |
| `IDBKeyRange` | `IDBKeyRange.bound(a, b)` etc. | Describe a range of keys |

The next four sections take these in turn. Each section is written to make sense on its own.

## IDBDatabase {#b3-idb-database}

An **`IDBDatabase`** is an open *connection* to one named, versioned IndexedDB database. You never construct it directly; you ask `indexedDB.open()` for it, and once you have it you use it to start transactions, to inspect which object stores exist, and — only during an upgrade — to create or delete stores. The database itself lives on disk; the `IDBDatabase` object is your handle to it, and a page can hold several handles to the same database (or other tabs can).

### Opening a database

`indexedDB.open(name, version)` takes a database name (any string; it is scoped to your origin) and an optional **version**, a positive integer. It returns an `IDBOpenDBRequest`, which can fire up to four events:

| Event | When | What you do |
|---|---|---|
| `upgradeneeded` | The database does not exist yet, or exists with a lower version | Create or change stores and indexes |
| `success` | The connection is ready | Keep `request.result` as your `IDBDatabase` |
| `error` | Opening failed (for example, the requested version is lower than the stored one: `VersionError`) | Report it; fall back |
| `blocked` | An upgrade is needed but another connection to the old version is still open | Ask the user to close other tabs |

If you omit the version, the browser opens the existing database at whatever version it has, or creates it at version 1. Passing `0` throws a `TypeError`; versions must be 1 or more. Versions only go up — there is no downgrade, so opening `('app', 2)` when the stored version is 3 fails with a `VersionError`.

Here is a complete open function, written as a promise because almost every app wants one:

```js title="open-db.js"
function openNotesDb() {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open('notes-app', 1);

    request.onupgradeneeded = () => {
      // Runs only when the database is new or older than version 1.
      const db = request.result;
      const notes = db.createObjectStore('notes', { keyPath: 'id' });
      notes.createIndex('by_updated', 'updatedAt');
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
    request.onblocked = () => console.warn('Close other tabs to upgrade the database');
  });
}

openNotesDb().then((db) => {
  console.log(db.name, db.version, [...db.objectStoreNames]);
  db.close();
});
```

In a browser where `notes-app` did not exist, this logs `notes-app 1 ['notes']`. (This program needs a browser; it was not run in Node, which has no IndexedDB.) On the first visit both `upgradeneeded` and then `success` fire. On every later visit with the same version only `success` fires, because the schema is already in place.

### What a connection gives you

The properties and methods on `IDBDatabase` are few:

- `name` and `version` — the database's name and the version this connection opened.
- `objectStoreNames` — a `DOMStringList` of existing stores. Use `contains('notes')` to check before an upgrade step, or spread it into an array.
- `transaction(storeNames, mode, options)` — start a transaction on one store name or an array of them. `mode` is `'readonly'` (the default) or `'readwrite'`. The optional `{ durability }` is a hint: `'strict'` asks the browser to flush to disk before reporting `complete`, `'relaxed'` lets it report as soon as the change is visible to other readers, and `'default'` leaves the choice to the browser. Use `'strict'` for data you cannot afford to lose on a crash; supported in Chromium-based browsers and Safari, ignored elsewhere.
- `createObjectStore(name, options)` and `deleteObjectStore(name)` — **only** legal inside the `upgradeneeded` handler (that is, inside the version-change transaction). Calling them anywhere else throws `InvalidStateError`.
- `close()` — closes the connection once its pending transactions finish. A closed connection cannot start new transactions.

It also fires events: `versionchange` (another connection wants to upgrade or delete the database), `close` (the browser closed the connection for you, for example because the user cleared site data), and it receives `error` and `abort` events that bubble up from its transactions.

### Versions are schema versions

The version number does not describe your data; it describes your **schema** — which stores and indexes exist. The only way to change the schema is to open with a higher version, which makes the browser run `upgradeneeded` inside a special `versionchange` transaction. The handler's event tells you where you are coming from:

```js title="migrations.js"
const request = indexedDB.open('notes-app', 3);

request.onupgradeneeded = (event) => {
  const db = request.result;
  const tx = request.transaction; // the versionchange transaction
  // Fall through on purpose: a user on v0 needs every step, a user on v2 only the last.
  switch (event.oldVersion) {
    case 0:
      db.createObjectStore('notes', { keyPath: 'id' });
    case 1:
      tx.objectStore('notes').createIndex('by_updated', 'updatedAt');
    case 2:
      tx.objectStore('notes').createIndex('by_tag', 'tags', { multiEntry: true });
  }
};
```

`event.oldVersion` is `0` for a brand-new database. The deliberate fall-through means each user runs exactly the migration steps they have not yet run, in order — whether they last visited a year ago or yesterday. Writing the handler as "create everything for the latest version" instead breaks for existing users: `createObjectStore('notes')` throws `ConstraintError` because the store already exists, the upgrade aborts, and the open fails.

Note the use of `request.transaction` to reach an existing store during an upgrade. You cannot call `db.transaction()` while an upgrade is in progress; the version-change transaction is the only one, and it covers every store.

### Multiple tabs and the `blocked` / `versionchange` dance

Suppose tab A has `notes-app` open at version 2 and the user opens a newly deployed version of the app in tab B, which asks for version 3. The upgrade cannot run while tab A holds a connection to the old schema. The browser fires `versionchange` at tab A's `IDBDatabase`. If tab A does not close its connection, tab B's request receives `blocked` and waits.

The fix is a two-line convention every app should follow:

```js title="version-change-handler.js"
db.onversionchange = () => {
  db.close();
  // The schema is about to change under this tab; reload to pick up new code.
  console.log('A newer version of this app is open in another tab. Please reload.');
};
```

Once tab A closes, tab B's upgrade proceeds and its `success` fires. If you skip this handler, tab B hangs until the user closes tab A, which users do not know to do.

> [!WARNING] Connections can be closed under you
> Browsers may close connections when the user clears site data, when storage is evicted, or when a mobile browser discards a background tab. Listen for the `close` event (or handle `InvalidStateError` on `transaction()`) and reopen the database instead of assuming one connection lives forever.

### Deleting a database

`indexedDB.deleteDatabase(name)` removes the database and all its data. It also triggers `versionchange` on open connections and can be `blocked` by them. `indexedDB.databases()` returns a promise of `{ name, version }` objects for the origin — supported in Chromium browsers, Safari and Firefox 126 or later — which is useful for cleanup tooling.

## Transactions & Version Changes {#b3-idb-transactions}

A **transaction** in IndexedDB is the unit of work that every read and write must happen inside. You create it with a fixed **scope** (which object stores it may touch) and a **mode** (whether it may write). Everything you do through it either all commits or, if it aborts, is all rolled back. A **version change** is the special third kind of transaction that runs during an upgrade and is the only place where the shape of the database can change.

### Creating one

```js title="transaction-basics.js"
const tx = db.transaction(['notes', 'outbox'], 'readwrite');
const notes = tx.objectStore('notes');
const outbox = tx.objectStore('outbox');

notes.put({ id: 'n1', text: 'Buy milk', updatedAt: Date.now() });
outbox.put({ noteId: 'n1', op: 'upsert' }, 'n1');

tx.oncomplete = () => console.log('saved note and outbox entry together');
tx.onerror = () => console.error('a request failed', tx.error);
tx.onabort = () => console.error('rolled back', tx.error);
```

This writes the note and its "needs upload" marker atomically. If the second `put` failed, the first would be undone too, so the app can never have a saved note that it forgot to upload. That is the reason to put related writes into *one* transaction rather than two.

Requesting a store outside the scope — `tx.objectStore('photos')` here — throws `NotFoundError`. The scope is fixed at creation; you cannot widen it later.

### The three modes

| Mode | How you get it | May do | Concurrency |
|---|---|---|---|
| `readonly` | `db.transaction(stores)` or `'readonly'` | Reads only | Many can run at once, even on the same stores |
| `readwrite` | `db.transaction(stores, 'readwrite')` | Reads and writes records | Serialised with any transaction whose scope overlaps |
| `versionchange` | Created by the browser for `upgradeneeded` | Everything, including creating and deleting stores and indexes | Exclusive: no other transaction on the database runs |

Calling `put` in a `readonly` transaction throws `ReadOnlyError`. Choose the narrowest mode and scope you need: a `readwrite` transaction on `notes` makes every other transaction that touches `notes` wait, while two `readonly` transactions — or two `readwrite` transactions on *different* stores — can proceed in parallel. That is why "open everything read-write, just in case" quietly hurts performance in a busy app.

Overlapping `readwrite` transactions run in the order they were created. A transaction that only reads and is created *after* a `readwrite` transaction on the same store sees that transaction's committed changes.

### The lifetime rule: active, inactive, committing

This is the rule that causes most IndexedDB bugs. A transaction is **active** only at certain moments:

1. In the same task that created it, until that task's code finishes.
2. Inside the `success` or `error` handler of one of its own requests (and the microtasks that run right after that handler).

You may only place new requests while it is active. When control returns to the event loop and the transaction has **no pending requests**, it **auto-commits**. There is no "keep open" switch.

```mermaid title="A transaction's lifetime"
stateDiagram-v2
  [*] --> Active: db.transaction()
  Active --> Inactive: current task ends
  Inactive --> Active: a request's success or error handler runs
  Inactive --> Committing: no pending requests remain
  Active --> Aborted: abort() or unhandled request error
  Committing --> Finished: complete event
  Aborted --> Finished: abort event
  Finished --> [*]
```

Now see the bug. This code reads a note, waits for something unrelated, then tries to write:

```js title="lifetime-bug.js"
const tx = db.transaction('notes', 'readwrite');
const store = tx.objectStore('notes');
const req = store.get('n1');
req.onsuccess = () => {
  const note = req.result;
  setTimeout(() => {
    note.text += ' (edited)';
    store.put(note); // throws TransactionInactiveError
  }, 0);
};
```

By the time the `setTimeout` callback runs, the success handler has returned, no request was pending, and the transaction has already committed. The `put` throws `TransactionInactiveError` ("the transaction is not active" or "has finished", depending on the browser). The same happens if you `await fetch(...)` in the middle of a transaction: a network round trip is many tasks long.

The fix is to never wait on anything *outside* IndexedDB while a transaction is open. Fetch first, then open the transaction and do all the database work back to back. Or, if the two halves are independent, use two transactions. Awaiting IndexedDB's *own* requests through promises is fine in current browsers, because promise reactions run as microtasks before the transaction is deactivated; [[b3-idb-async-model]] explains exactly why.

### Commit, abort and errors

A transaction ends in one of two ways:

- **Commit.** Normally automatic. Since Chrome 76, Firefox 74 and Safari 15 you can also call `tx.commit()` to commit as soon as pending requests finish, without waiting for the event loop; useful to shave latency, never required. After `complete` fires, the changes are durable (subject to the durability hint).
- **Abort.** Calling `tx.abort()` rolls back every change the transaction made. A transaction also aborts if a request fails and you do not stop it, if the transaction is still running when the page unloads, or if a quota error occurs during commit.

Error handling follows DOM event bubbling: a failed request fires `error` on the **request**, then the **transaction**, then the **database**. If no handler calls `event.preventDefault()`, the transaction aborts. That default is what makes transactions safe — a failure anywhere rolls back everything — but it also means one expected failure kills the whole unit. For example, `add()` on an existing key fails with `ConstraintError`. If "already exists" is fine for you, handle it on the request:

```js title="expected-error.js"
const req = store.add({ id: 'n1', text: 'draft' });
req.onerror = (event) => {
  if (req.error.name === 'ConstraintError') {
    event.preventDefault(); // keep the transaction alive; the note already exists
  }
};
```

> [!MISTAKE] Treating `success` of a request as "saved"
> A request's `success` means that operation was accepted into the transaction, not that it is on disk. If a later request fails and the transaction aborts, the earlier write is rolled back. Wait for the transaction's `complete` before telling the user "saved" or removing data from another place.

### Version change transactions

The `versionchange` transaction is created by the browser when you open with a higher version. It covers every object store, it is the only transaction that can call `createObjectStore`, `deleteObjectStore`, `createIndex` and `deleteIndex`, and while it runs no other transaction on the database can start. When it completes, the open request's `success` fires with the upgraded connection. If anything throws or fails inside `upgradeneeded`, the version change aborts, the database stays at its old version with its old schema, and the open request fails with an `AbortError`.

You can also migrate **data** inside the upgrade — for example, add a computed field to every record using a cursor on `request.transaction.objectStore('notes')`. Keep it all within IndexedDB requests; an `await fetch()` inside `upgradeneeded` lets the version-change transaction commit early and leaves you half-migrated.

## Object Stores & Indexes {#b3-idb-object-stores}

An **object store** is a named collection of records inside a database, kept sorted by key — the IndexedDB equivalent of a table, except that records need not share any shape. An **index** is a second sorted view of an object store, keyed by a field of each record, that lets you find records by something other than their primary key. Both are created only during a version upgrade.

### Choosing how records get their keys

When you create a store you decide where each record's key comes from. There are four combinations:

| Options | Key comes from | Typical use |
|---|---|---|
| `{ keyPath: 'id' }` | The record's own `id` property (**in-line key**) | Records that already have an id from the server |
| `{ keyPath: 'id', autoIncrement: true }` | `id` if present, else a generated number written into the record | Local-only records like drafts |
| `{ autoIncrement: true }` | A generated number stored beside the value (**out-of-line**) | Logs, queues |
| `{}` | The key you pass: `store.put(value, key)` (**out-of-line**) | Blobs, strings, key-value caches |

A **key path** is a property name or a dotted path such as `'meta.id'`, and can also be an array of paths (`['userId', 'createdAt']`) to make a compound key. With an in-line key, passing a separate key argument throws `DataError`; with out-of-line keys and no generator, omitting it throws `DataError`. The generator produces 1, 2, 3, … per store and never reuses a number, even after deletes.

### Reading and writing records

All of these return an `IDBRequest`:

| Method | Does |
|---|---|
| `add(value, key?)` | Insert; fails with `ConstraintError` if the key exists |
| `put(value, key?)` | Insert or replace (an "upsert") |
| `get(keyOrRange)` | The first matching value, or `undefined` |
| `getKey(keyOrRange)` | The first matching key |
| `getAll(range?, count?)` | Array of values in key order |
| `getAllKeys(range?, count?)` | Array of keys |
| `count(range?)` | Number of matching records |
| `delete(keyOrRange)` | Remove matching records |
| `clear()` | Remove every record in the store |

`getAll` is the fastest way to load a modest set of records because it makes one request instead of one per record. For very large sets, use a cursor (see the cursors section below) or a `count` limit so you do not load everything into memory.

A complete example, run in a browser:

```js title="store-crud.js"
const open = indexedDB.open('crud-demo', 1);
open.onupgradeneeded = () => {
  open.result.createObjectStore('notes', { keyPath: 'id', autoIncrement: true });
};
open.onsuccess = () => {
  const db = open.result;
  const tx = db.transaction('notes', 'readwrite');
  const store = tx.objectStore('notes');
  store.add({ text: 'first' });
  store.add({ text: 'second' });
  store.put({ id: 1, text: 'first, edited' });
  const all = store.getAll();
  tx.oncomplete = () => {
    console.log(all.result);
    db.close();
    indexedDB.deleteDatabase('crud-demo');
  };
};
```

```output
[ { id: 1, text: 'first, edited' }, { text: 'second', id: 2 } ]
```

Requests in one transaction execute in the order they were placed, so `getAll` sees both adds and the edit. The generator wrote `id` into the second added value; the first was replaced by the `put`, whose object already had `id` first. (The exact console rendering of the array varies by browser; the data is as shown. Not run in Node.)

### Indexes

An index is declared with `store.createIndex(name, keyPath, options)` inside an upgrade. From then on, every write to the store also updates the index. Querying it looks like querying the store:

```js title="index-query.js"
// In the upgrade:
const notes = db.createObjectStore('notes', { keyPath: 'id' });
notes.createIndex('by_email', 'authorEmail', { unique: true });
notes.createIndex('by_updated', 'updatedAt');
notes.createIndex('by_tag', 'tags', { multiEntry: true });

// Later, in a readonly transaction:
const store = db.transaction('notes').objectStore('notes');
const recent = store.index('by_updated').getAll(IDBKeyRange.lowerBound(Date.now() - 864e5));
const work = store.index('by_tag').getAll('work');
```

The rules that matter:

- **The index key comes from the record.** If a record lacks the index's key path, or the value there is not a valid key (for example `null` or `true`), the record is still stored but is simply **not in that index**. This is why using booleans as an index on `synced: true/false` silently finds nothing — store `0`/`1` instead.
- **`unique: true`** makes a write fail with `ConstraintError` if another record already has the same index key, and (unless handled) aborts the transaction. Creating a unique index on a store whose existing data has duplicates aborts the upgrade.
- **`multiEntry: true`** is for array-valued fields. A record with `tags: ['work', 'urgent']` gets two index entries, so `getAll('work')` finds it. Without `multiEntry`, the array `['work', 'urgent']` itself would be one compound key. You cannot combine `multiEntry` with an array key path; that throws `InvalidAccessError`.
- **Compound indexes** use an array key path, `createIndex('by_list_date', ['listId', 'dueDate'])`. Querying with `IDBKeyRange.bound(['l1', 0], ['l1', Infinity])` gets every item in list `l1` sorted by due date — the closest thing IndexedDB has to a `WHERE listId = ? ORDER BY dueDate`.

Index results return the store's **values** (from `get`/`getAll`) or the store's primary keys (from `getKey`/`getAllKeys`). Several records can share an index key in a non-unique index; `get` then returns the one with the lowest primary key.

### Designing stores for your queries

Because there are no joins and no query planner, you design stores around the queries you will make, the way you would for a document database. Ask "how will I look this up?" for each screen. A message list ordered by time within a conversation wants a compound index `['conversationId', 'sentAt']`. Counting unsynced items wants a numeric `dirty` field with an index. Large binary data (photos) is better in its own store keyed by id, so listing notes does not drag megabytes of `Blob` through structured clone.

Indexes are not free: each one adds work and storage to every write. Add the ones your queries need and no more. Changing an index later — adding, removing, or changing its key path — requires a version bump; to change one you `deleteIndex` and `createIndex` again in the migration.

## Cursors & Key Ranges {#b3-idb-cursor}

A **cursor** is a pointer that walks through the records of an object store or index one at a time, in key order, letting you read, update or delete each record as you go. A **key range** (`IDBKeyRange`) describes which keys to visit, such as "from `a` up to but not including `m`". Together they are how IndexedDB handles big scans, pagination and bulk edits without loading everything into memory at once.

### Key ranges

`IDBKeyRange` has four static constructors:

| Constructor | Matches keys `k` where |
|---|---|
| `IDBKeyRange.only(x)` | `k = x` |
| `IDBKeyRange.lowerBound(x)` / `lowerBound(x, true)` | `k ≥ x` / `k > x` |
| `IDBKeyRange.upperBound(y)` / `upperBound(y, true)` | `k ≤ y` / `k < y` |
| `IDBKeyRange.bound(x, y, lowerOpen, upperOpen)` | `x ≤ k ≤ y`, with either end optionally open |

`range.includes(k)` tests a key. `bound` throws `DataError` if `x > y`. Any method that takes a key (`get`, `getAll`, `count`, `delete`, `openCursor`) also accepts a range, so `store.delete(IDBKeyRange.upperBound(cutoff))` deletes all expired records in one request.

A useful trick for prefix search on string keys: `IDBKeyRange.bound('ab', 'ab￿')` matches every key starting with `ab`, because `￿` sorts after almost every other character.

### Walking with a cursor

`openCursor(range, direction)` returns a request whose `success` event fires **once per record**. Each time, `request.result` is the cursor positioned on the next record; at the end it is `null`. You move the cursor forward by calling `cursor.continue()`, which schedules the next `success`.

```js title="cursor-walk.js"
const open = indexedDB.open('cursor-demo', 1);
open.onupgradeneeded = () => {
  const s = open.result.createObjectStore('scores', { keyPath: 'name' });
  for (const [name, points] of [['ann', 7], ['bob', 3], ['cy', 9], ['dee', 5]]) {
    s.add({ name, points });
  }
};
open.onsuccess = () => {
  const db = open.result;
  const range = IDBKeyRange.bound('b', 'd'); // 'bob' and 'cy'; 'dee' > 'd'
  const req = db.transaction('scores').objectStore('scores').openCursor(range);
  req.onsuccess = () => {
    const cursor = req.result;
    if (!cursor) {
      console.log('done');
      db.close();
      indexedDB.deleteDatabase('cursor-demo');
      return;
    }
    console.log(cursor.key, cursor.value.points);
    cursor.continue();
  };
};
```

```output
bob 3
cy 9
done
```

The range starts at `'b'` and ends at `'d'`. `'bob'` and `'cy'` fall inside; `'dee'` sorts after `'d'` (a longer string with the same prefix is greater), so it is excluded, and `'ann'` is before `'b'`. (Browser-only; not run in Node.)

Because each step is a new `success` event on the same transaction, the transaction stays active throughout the walk. If you stop calling `continue()`, the walk ends and the transaction commits.

### Cursor options and methods

- **Direction**: `'next'` (ascending, the default), `'prev'` (descending), and `'nextunique'` / `'prevunique'`, which on an index visit only the first record for each distinct index key.
- **`cursor.key`** is the current key (the index key, for an index cursor); **`cursor.primaryKey`** is the record's store key; **`cursor.value`** is the record (absent on key cursors).
- **`continue(key)`** jumps to the first key at or after `key`; **`advance(n)`** skips `n` records; **`continuePrimaryKey(key, primaryKey)`** (index cursors only) jumps to a precise position when many records share an index key.
- **`update(value)`** replaces the current record and **`delete()`** removes it. Both need a `readwrite` transaction and a value cursor.
- **`openKeyCursor()`** walks keys only, skipping the cost of cloning each value — use it to count, collect ids, or delete.

A bulk edit with a cursor in a `readwrite` transaction:

```js title="cursor-update.js"
const tx = db.transaction('notes', 'readwrite');
tx.objectStore('notes').openCursor().onsuccess = (e) => {
  const cursor = e.target.result;
  if (!cursor) return;
  if (cursor.value.archived === undefined) {
    cursor.update({ ...cursor.value, archived: 0 });
  }
  cursor.continue();
};
tx.oncomplete = () => console.log('backfill finished');
```

### Pagination

To show page 2 of a list, `advance(pageSize)` works but still steps over every earlier record. For long lists, **keyset pagination** is better: remember the last key from the previous page and start the next range just after it.

```js title="keyset-page.js"
function loadPage(db, afterKey, pageSize) {
  return new Promise((resolve, reject) => {
    const range = afterKey === undefined ? null : IDBKeyRange.lowerBound(afterKey, true);
    const req = db.transaction('notes').objectStore('notes').getAll(range, pageSize);
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}
```

For an index, where many records may share a key, start with a cursor and `continuePrimaryKey(lastIndexKey, lastPrimaryKey)` so ties are not skipped or repeated. For simple pages, `getAll(range, count)` is faster than a cursor because it makes one request.

## How it works internally

Browsers implement IndexedDB on top of an embedded storage engine: Chromium uses LevelDB, Firefox and Safari use SQLite. Your origin's databases live in the browser profile directory, and DevTools shows them under Application → IndexedDB (Chrome) or Storage (Firefox).

When you call `put`, the value is structured-cloned **synchronously**, then serialised. The actual disk write happens off the main thread. Requests are queued per transaction and executed in order; results are delivered back to your thread as tasks. A `readonly` transaction sees a consistent snapshot. On commit, the engine writes the transaction's changes atomically, so a crash mid-transaction leaves either all or none of them.

Indexes are maintained by the engine as separate sorted structures; every write to a store updates each of its indexes within the same transaction. That is why a unique-index violation can abort the write that caused it.

IndexedDB is available on the main thread, in dedicated and shared workers, and in service workers. Moving heavy reads or writes into a [[b3-dedicated-workers|worker]] keeps structured cloning of large values off the main thread too.

## In real systems

- **Offline-first apps** keep the source of truth for the UI in IndexedDB and a separate outbox store of pending changes, flushed when the network returns ([[b6-offline-queue]], [[b6-offline-pwa]]).
- **Service workers** cache HTTP responses with the Cache API but keep structured state — sync queues, metadata, settings — in IndexedDB, since `localStorage` is not available in workers.
- **Query cache persistence**: [[b4-tanstack-query]] can persist its cache with an async storage persister backed by IndexedDB, so the app paints cached data instantly on reload.
- **Media**: `Blob` and `File` objects are stored efficiently (not base64), which makes IndexedDB suitable for offline images, audio and attachments.

Storage is subject to the browser's quota and eviction policy ([[b3-storage-quota]]). Call `navigator.storage.estimate()` to see usage and quota, and `navigator.storage.persist()` to ask that your data not be evicted under pressure. Writes that exceed the quota fail with `QuotaExceededError`, usually reported as the transaction's abort error. Safari deletes all script-writable storage, IndexedDB included, for sites the user has not interacted with for seven days of browser use (Safari 13.1 and later), unless the site is installed to the home screen.

## Trade-offs and alternatives

| Need | Good fit |
|---|---|
| A few small preferences (theme, last tab) | `localStorage` — see [[b3-idb-vs-localstorage]] |
| Cached HTTP request/response pairs | Cache API ([[b3-sw-cache-api]]) |
| Structured records, queries by field, binary data, offline sync | **IndexedDB** |
| File-like random access, large binary files | Origin Private File System (OPFS) |
| Relational queries and joins in the browser | SQLite compiled to WebAssembly, usually on OPFS |

IndexedDB's strengths are large async storage, transactions, indexes and availability in workers. Its costs are a verbose event API, the transaction-lifetime rule, versioned migrations, and no ad-hoc querying. It is also not a security boundary: any script running on your origin, including one injected through [[b3-xss|XSS]], can read it. Do not store auth tokens or secrets there unless your threat model accepts that.

## Common mistakes

- **Forgetting a migration step.** A store added to the "create" branch of `upgradeneeded` but not given its own `case` exists only for brand-new users. Existing users get `NotFoundError` when you open a transaction on it. Always add schema changes as a new version step.
- **Awaiting non-IndexedDB work inside a transaction.** `await fetch()` or `setTimeout` between requests lets the transaction auto-commit; the next request throws `TransactionInactiveError`.
- **Reporting "saved" on request success.** Wait for the transaction's `complete`.
- **Indexing booleans or `null`.** They are not valid keys, so those records silently drop out of the index.
- **Ignoring `versionchange`.** Without `db.close()` there, a new deployment's upgrade is blocked by old tabs.
- **Storing class instances and expecting methods back.** Values come back as plain data.
- **No quota handling.** Catch `QuotaExceededError` and evict old cache entries.

## Interview perspective

**"How does IndexedDB differ from localStorage?"** Asynchronous vs synchronous, structured values and binary vs strings, transactions and indexes vs a flat string map, quota of a share of disk vs about 5 MB, available in workers vs main thread only. Both are origin-scoped and readable by any script on the origin.

**"How do IndexedDB transactions work?"** Fixed scope and mode at creation; readonly can run concurrently, overlapping readwrite are serialised; auto-commit when no requests are pending and control returns to the event loop; an unhandled request error aborts and rolls everything back. A strong answer mentions the async/await pitfall and why awaiting IndexedDB's own promises is safe.

**"How would you change the schema of an existing database?"** Bump the version, add a step to an `oldVersion`-switch migration, handle `blocked` and `versionchange` across tabs.

**Follow-up: "Design storage for an offline email client."** Messages store keyed by id with a compound index `[folderId, receivedAt]`; attachments store of `Blob`s; outbox store; keyset pagination through the index; quota and eviction policy; a wrapper library for ergonomics.

```quiz
Q: A user last opened your app when its database was version 1. You deploy version 3. Which approach to `onupgradeneeded` works for them?
- [ ] Recreate every store and index for version 3 unconditionally
- [x] Switch on `event.oldVersion` and fall through each step from 1 onwards
- [ ] Delete the database and start again whenever the version changes
- [ ] Nothing; IndexedDB migrates the schema automatically
> The fall-through runs exactly the steps they missed (v1→v2, v2→v3). Recreating everything throws `ConstraintError` for stores that already exist, aborting the upgrade. Deleting the database loses user data, and IndexedDB never infers schema changes itself.
```

```quiz
Q: Inside a request's `onsuccess` you call `setTimeout(() => store.put(x), 0)` on the same transaction. What happens?
- [ ] The put is queued and runs when the timer fires
- [ ] The put succeeds because the transaction is readwrite
- [x] The put throws `TransactionInactiveError` because the transaction already committed
- [ ] The browser extends the transaction until the timer fires
> When the handler returns with no pending requests, the transaction auto-commits. The timer callback runs in a later task, when the transaction is no longer active. The mode only decides whether writes are allowed, not how long the transaction lives.
```

```quiz
Q: Records have `tags: ['work', 'home']`. Which index makes `index.getAll('work')` find them?
- [ ] `createIndex('by_tag', 'tags')`
- [x] `createIndex('by_tag', 'tags', { multiEntry: true })`
- [ ] `createIndex('by_tag', 'tags', { unique: true })`
- [ ] `createIndex('by_tag', ['tags'])`
> `multiEntry` adds one index entry per array element. Without it, the whole array `['work', 'home']` is a single array key, which does not equal `'work'`. `unique` controls duplicates, and an array key path creates a compound key.
```

```quiz
Q: You call `store.add(record)` and the key already exists, with no error handlers anywhere. What is the effect on other writes in the same transaction?
- [ ] Only the `add` fails; other writes commit
- [x] The `ConstraintError` aborts the transaction and all its writes are rolled back
- [ ] The `add` overwrites the existing record
- [ ] The error is ignored because `add` is idempotent
> An unhandled request error bubbles to the transaction and aborts it. To tolerate it, call `event.preventDefault()` in the request's error handler, or use `put` if overwriting is intended.
```

## Practice

1. Write `openDb()` for a to-do app at version 1 with a `todos` store (`keyPath: 'id'`). Then write version 2, which adds a `by_list` index on `listId`, and version 3, which adds a compound index `['listId', 'dueAt']`. Check that a fresh user and a version-1 user both end at version 3.
2. Add a `versionchange` handler that closes the connection, open the app in two tabs, deploy a version bump, and observe the `blocked` event without the handler.
3. Using a cursor in a `readwrite` transaction, delete every todo whose `dueAt` is older than 30 days. Then rewrite it with `openKeyCursor` on a `by_due` index over `IDBKeyRange.upperBound(cutoff)`, deleting each `cursor.primaryKey` from the store, and explain why this avoids cloning every value (`IDBIndex` has no `delete` method).
4. Implement `loadPage(afterKey, size)` with keyset pagination and confirm page boundaries never repeat a record.

## Quick revision {#quick-revision}

- IndexedDB: async, transactional, origin-scoped key-value object database; values copied with structured clone; keys are numbers, dates, strings, binary or arrays of these.
- Key order: numbers < dates < strings < binary < arrays.
- `indexedDB.open(name, version)` → `upgradeneeded` (schema), `success`, `error`, `blocked`.
- Schema changes only in `upgradeneeded`; migrate with a fall-through `switch (event.oldVersion)`.
- Other tabs: handle `db.onversionchange = () => db.close()`.
- Transactions: scope + mode (`readonly`, `readwrite`, `versionchange`); readonly concurrent, overlapping readwrite serialised.
- Auto-commit when no pending requests and the task ends; waiting on timers or fetch → `TransactionInactiveError`.
- Unhandled request error aborts the whole transaction; `preventDefault()` to tolerate it. "Saved" means `complete`.
- Stores: in-line `keyPath` or out-of-line keys, optional `autoIncrement`; `add` vs `put`; `getAll(range, count)`.
- Indexes: `unique`, `multiEntry` for arrays, array key path for compound; invalid index values are not indexed.
- Cursors: `openCursor(range, direction)`, `continue`, `advance`, `update`, `delete`; `null` at end. `IDBKeyRange.only/lowerBound/upperBound/bound`.
- Quota via `navigator.storage.estimate()`; `persist()` to reduce eviction; XSS can read everything.

## Key takeaways {#key-takeaways}

- IndexedDB is a real database in the browser: structured values, indexes, transactions and large quotas, all asynchronous.
- The schema is versioned; every change is a new version step that must work for users on any older version.
- Transactions auto-commit when you stop issuing requests, so never wait on outside work while one is open.
- Errors roll back the entire transaction unless you handle them, which is what makes related writes safe together.
- Design stores and indexes around your queries; there are no joins or ad-hoc queries.
- Use cursors and key ranges for large scans and keyset pagination; use `getAll` for small sets.
- In production, a thin wrapper improves ergonomics, but the rules in this lesson still apply underneath.
