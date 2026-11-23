---
summary: IndexedDB reports every result through request objects and DOM events, and its transactions live only as long as you keep issuing requests. You will learn how requests, events, tasks and microtasks interact, how to wrap the API in promises safely, and why some awaits inside a transaction work while others make it commit too early.
difficulty: advanced
minutes: 40
objectives:
  - Trace the lifecycle of an IDBRequest from call to success or error event
  - Explain, in event-loop terms, when a transaction is active and when it auto-commits
  - Wrap IndexedDB requests and transactions in promises without breaking transaction lifetime
  - Predict whether an await inside a transaction causes TransactionInactiveError
  - Debug ordering and error-propagation bugs in event-based IndexedDB code
---

## Introduction

IndexedDB was designed in 2010, before promises were part of JavaScript. Its asynchronous model is therefore built on **requests and DOM events**: you call a method, get back a request object, and later the browser fires a `success` or `error` event on it. Modern code almost always hides this behind promises and `async`/`await`, either by hand or through a library ([[b3-idb-libraries]]).

That translation is where people get hurt. A promise-based IndexedDB call looks like any other `await`, but transactions have a lifetime tied to the event loop, and some `await`s silently end it. Code that works in a quick test fails as soon as someone adds an `await fetch()` in the middle. Understanding the model — what runs as a task, what runs as a microtask, and when the transaction checks whether you are done — lets you write wrappers that are safe and spot the bugs on sight.

## Before you start

- [[b3-indexeddb]] — transactions, object stores and the lifetime rule in brief.
- [[b3-browser-event-loop]] — tasks, rendering and the loop.
- [[b1-microtasks]] — what a microtask is and when the queue is drained.
- [[b1-promises]] and [[b1-async-await]] — `await` resumes in a microtask.

## The intuition

Imagine a shop counter with a clerk (the transaction). The clerk stays at the counter while you are handing over slips or reading a reply. The moment you walk away with nothing outstanding, the clerk closes the till and files everything. If you come back five minutes later with another slip, the counter is closed.

"Reading a reply and immediately writing the next slip" — even if that takes a few sub-steps — counts as staying at the counter. "Going to make a phone call" (a `fetch`, a timer, a user prompt) counts as walking away. In event-loop terms, staying means **the current task plus its microtasks**; walking away means **anything that waits for a later task**.

## Requests and events

Every data operation returns an **`IDBRequest`** immediately:

```js title="request-lifecycle.js"
const request = store.get('n1');
console.log(request.readyState); // 'pending'
request.onsuccess = () => console.log('value:', request.result);
request.onerror = () => console.log('failed:', request.error.name);
console.log('handlers attached');
```

Run inside an open transaction in a browser, this logs `pending`, then `handlers attached`, and only later `value: …`. (Browser-only; not run in Node.) Attaching handlers *after* the call is safe because the result can never arrive in the same task: the browser does the work elsewhere and queues a **task** to fire the event.

The request object carries the state:

- `readyState` — `'pending'` until the event fires, then `'done'`.
- `result` — the value, available once done. Reading it while pending throws `InvalidStateError`.
- `error` — a `DOMException` (`ConstraintError`, `DataError`, `QuotaExceededError`, …) or `null`.
- `source` and `transaction` — the store or index, and the transaction it belongs to.

Requests within one transaction execute **in the order you placed them**, and their events fire in that order. That is why you can issue `put` then `get` without waiting between them and the `get` sees the `put`.

### Event propagation

`success` and `error` are DOM events with a propagation path: request → transaction → database. A `success` event does not bubble. An `error` event does, so one `tx.onerror` or `db.onerror` can catch every failed request. If no listener calls `event.preventDefault()` on an `error`, the transaction **aborts**, rolls back its changes, and fires `abort` on the transaction (which then bubbles to the database).

Transactions add two events of their own: `complete` (committed) and `abort` (rolled back, with `tx.error` saying why, or `null` if you called `abort()`). Open requests add `upgradeneeded` and `blocked`; connections get `versionchange` and `close`.

## When a transaction is active

The IndexedDB specification gives each transaction a state: **active**, **inactive**, **committing** or **finished**. You may place a request only while it is active; otherwise the call throws `TransactionInactiveError` synchronously.

A transaction is active:

1. From creation until the end of the task that created it.
2. While the browser dispatches one of its requests' `success` or `error` events — that is, while your handler runs, **and during the microtask checkpoint that follows the handler**, because the browser drains the microtask queue as part of cleaning up after running a callback, before it marks the transaction inactive again.

After each of those windows, the transaction becomes inactive. If at that point it has no pending requests, it starts **committing**. This is the auto-commit rule.

The ordering of tasks and microtasks that this relies on is ordinary event-loop behaviour, and you can see it in Node:

```js title="task-vs-microtask.js"
setTimeout(() => {
  console.log('1. success handler runs (a task)');
  Promise.resolve().then(() => console.log('2. await continuation (microtask)'));
  setTimeout(() => console.log('4. setTimeout callback (a later task)'), 0);
  console.log('   handler returns');
}, 0);
setTimeout(() => console.log('3. some other task'), 0);
```

```output
1. success handler runs (a task)
   handler returns
2. await continuation (microtask)
3. some other task
4. setTimeout callback (a later task)
```

Map this onto IndexedDB: the outer timeout plays the role of a request's `success` handler. Step 2 runs before anything else gets a turn — still inside the window where the transaction is active. Step 4 runs in a later task, after the transaction has been deactivated and, with nothing pending, committed.

```mermaid title="Which await keeps the transaction alive"
sequenceDiagram
  participant Code as Your async function
  participant Tx as Transaction
  participant Loop as Event loop
  Code->>Tx: store.get(k) (active, request pending)
  Loop->>Code: success task, resolve promise
  Code->>Tx: await resumes in microtask, store.put(v) OK
  Note over Tx: still active during the microtask checkpoint
  Code->>Loop: await fetch(url)
  Loop->>Tx: task ends with no pending requests
  Note over Tx: auto-commits
  Loop->>Code: fetch resolves in a later task
  Code->>Tx: store.put(v2) throws TransactionInactiveError
```

### Why awaiting IndexedDB's own promises works

Wrap a request in a promise:

```js title="promisify.js"
function promisify(request) {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

async function rename(db, id, title) {
  const tx = db.transaction('notes', 'readwrite');
  const store = tx.objectStore('notes');
  const note = await promisify(store.get(id)); // resumes in a microtask
  note.title = title;
  await promisify(store.put(note)); // transaction still active: allowed
  await done(tx); // defined below — wait for complete, not just success
}
```

The `resolve` call happens inside the `success` handler. The code after `await` resumes in a microtask, which runs during the checkpoint while the transaction is still active, so `store.put` is accepted. This works in all current browsers; some older browser versions ran those microtasks too late, which is why older articles say "never use promises with IndexedDB".

The final line needs a different wrapper, because a transaction is not a request:

```js title="tx-done.js"
function done(tx) {
  return new Promise((resolve, reject) => {
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
    tx.onabort = () => reject(tx.error ?? new DOMException('Aborted', 'AbortError'));
  });
}
```

Waiting for `complete` is the only way to know the writes are committed. Attach these handlers *before* awaiting anything else, or you may miss the event.

### Why awaiting anything else breaks it

```js title="await-bug.js"
async function syncNote(db, id) {
  const tx = db.transaction('notes', 'readwrite');
  const store = tx.objectStore('notes');
  const note = await promisify(store.get(id));
  const res = await fetch(`/api/notes/${id}`, { method: 'PUT', body: JSON.stringify(note) });
  note.serverVersion = (await res.json()).version;
  await promisify(store.put(note)); // TransactionInactiveError
}
```

`fetch` resolves in a task many event-loop turns later. Long before then, the transaction ran out of pending requests and committed. The fix is to split the work: one transaction to read, the network call with no transaction open, then a second transaction to write. Because something else may have changed the note in between, the second transaction should re-read the record and merge, rather than blindly overwrite.

Other things that walk away from the counter: `setTimeout`, `requestAnimationFrame`, waiting for a user click, `await` on a promise that resolves from a non-IndexedDB event, and — subtly — `await` on an IndexedDB request from a *different* transaction.

> [!IMPORTANT] Rule of thumb
> Inside a transaction, await only requests that belong to that transaction. Do all other asynchronous work before you open it or after it completes.

## Ordering and parallel requests

Because requests run in order and the transaction stays active while any are pending, you do not need to `await` each one. Placing all writes first and awaiting once is both correct and faster, since the browser can pipeline them:

```js title="batch-write.js"
async function saveAll(db, notes) {
  const tx = db.transaction('notes', 'readwrite');
  const store = tx.objectStore('notes');
  for (const n of notes) store.put(n); // all placed synchronously while active
  await done(tx);
}
```

If one `put` fails, its `error` bubbles to the transaction, the transaction aborts, and `done` rejects — every other `put` is rolled back. That is usually what you want for a batch.

A subtle consequence of promise wrappers: an unhandled `ConstraintError` from one request both rejects that request's promise *and* aborts the transaction. Catching the rejection with `try/catch` does **not** stop the abort; only `event.preventDefault()` in the error event does. Wrapper libraries document how they expose this.

## Upgrades, blocked and versionchange

The open request follows the same model. `upgradeneeded` fires in a task; its handler runs inside the version-change transaction, which follows the same lifetime rule — so the upgrade handler must not await unrelated work either. An `await fetch()` inside an async `upgradeneeded` handler lets the version change commit with your migration half-done. `success` fires only after the version change completes.

`blocked` and `versionchange` are how separate connections (usually other tabs) coordinate. They are ordinary events; your job is to respond by closing old connections, as described in [[b3-idb-database]].

## Workers and the end of the sync API

An early draft of the specification had a synchronous IndexedDB API for workers. No browser shipped it, and it was removed. In workers you use the same asynchronous API — which is fine, because blocking a worker is not a responsiveness problem, but consistency with the main thread mattered more. If you need synchronous, file-like access in a worker, the Origin Private File System offers `createSyncAccessHandle()`.

## Common mistakes

- **`await fetch()` or a timer inside a transaction.** Split into read transaction, network, write transaction.
- **Resolving "saved" on a request's success.** Await the transaction's `complete`.
- **Attaching `oncomplete` too late.** Attach transaction handlers immediately after creating it.
- **Expecting `try/catch` to prevent an abort.** Only `preventDefault()` on the error event does.
- **Awaiting each write in a loop.** Correct but slower; place all requests, then await the transaction once.
- **Async `upgradeneeded` handlers that await network work.** The migration commits partially.

## Interview perspective

**"Why does IndexedDB throw TransactionInactiveError after an await?"** A strong answer explains active windows (creating task, request event dispatch plus microtask checkpoint), auto-commit when no requests are pending, and the difference between awaiting the transaction's own requests (microtasks) and awaiting a fetch or timer (later tasks).

**"How would you promisify IndexedDB?"** Wrap requests on `success`/`error`; wrap transactions on `complete`/`error`/`abort`; keep transactions short; or use `idb`, which does exactly this and adds a `tx.done` promise.

**Follow-up: "How do you write data that depends on a server response?"** Read, close, fetch, then a new transaction that re-reads and merges, accepting that the record may have changed in between.

```quiz
Q: Inside a readwrite transaction, which await lets the next `store.put` still succeed?
- [x] `await promisify(store.get(id))` on the same transaction
- [ ] `await fetch('/api')`
- [ ] `await new Promise(r => setTimeout(r, 0))`
- [ ] `await promisify(otherTx.objectStore('x').get(1))` on a different transaction
> The same-transaction request resolves inside its own success dispatch, and the continuation runs as a microtask while the transaction is active. The others resume in later tasks; by then this transaction had no pending requests and committed.
```

```quiz
Q: A request fails with `ConstraintError`. Your code wraps it in a promise and catches the rejection with `try/catch`. What happens to the transaction?
- [ ] It continues normally because the error was caught
- [x] It still aborts, because only `event.preventDefault()` on the error event prevents the abort
- [ ] It commits the successful writes and skips the failed one
- [ ] It retries the failed request
> The abort decision is made during event dispatch: an error event that is not default-prevented aborts the transaction. Catching the promise rejection later does not affect that.
```

```quiz
Q: Why can you attach `onsuccess` after calling `store.get()` without missing the event?
- [ ] `get` is synchronous
- [x] The result is delivered in a later task, never during the current one
- [ ] Browsers replay missed events
- [ ] `onsuccess` is checked when the transaction commits
> IndexedDB queues the event as a task once the operation finishes. The current task, including the line that attaches the handler, always completes first.
```

## Practice

1. Write `promisify(request)` and `done(tx)`, then `moveNote(db, id, fromStore, toStore)` that deletes from one store and adds to another atomically.
2. Reproduce `TransactionInactiveError` with `setTimeout` in a browser, then fix it two ways: by removing the timer, and by splitting into two transactions.
3. Write `syncNote` correctly: read, network, then a write transaction that re-reads and only updates if the local `updatedAt` has not changed.
4. Explain in three sentences why `await` on a request from another transaction ends the current one.

## Quick revision {#quick-revision}

- Every operation returns an `IDBRequest`; `success`/`error` fire later as tasks, in request order.
- `error` bubbles request → transaction → database; unhandled (no `preventDefault()`) aborts the transaction.
- Transaction events: `complete`, `abort`; "committed" means `complete`.
- Active: during the creating task, and during each of its requests' event dispatch plus the following microtask checkpoint.
- Inactive with no pending requests → auto-commit.
- `await` of the same transaction's request: safe (microtask). `await` of fetch, timers, user input, other transactions: unsafe (later task).
- Place batch requests without awaiting each; await the transaction once.
- `try/catch` on a rejected promise does not prevent abort.
- `upgradeneeded` runs inside the version-change transaction with the same rules.

## Key takeaways {#key-takeaways}

- IndexedDB's asynchrony is events delivered as tasks; promises are a layer on top.
- A transaction lives as long as you keep issuing requests in its active windows.
- Microtasks keep it alive; anything that waits for another task lets it commit.
- Do non-database async work outside transactions, and re-read before writing based on it.
- Treat the transaction's `complete`, not a request's `success`, as the moment data is saved.
