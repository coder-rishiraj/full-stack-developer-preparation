---
summary: Background Sync lets a page hand a task to its service worker with the instruction "run this when the network is back", and the browser runs it even if the user has closed the tab. You will learn how one-off sync works, how it fits with an IndexedDB outbox, its retry rules, its limited browser support and the fallback every app needs, plus an overview of periodic sync and Background Fetch.
difficulty: intermediate
minutes: 30
objectives:
  - Explain the problem Background Sync solves that an online event in a page cannot
  - Implement a one-off sync that flushes an IndexedDB outbox from the service worker
  - Describe how the browser retries a failed sync and what lastChance means
  - Design a fallback for browsers without Background Sync, which currently include Firefox and Safari
  - Distinguish one-off sync, Periodic Background Sync and Background Fetch
---

## Introduction

A user writes a message on a train and presses Send while there is no signal. An offline-first app accepts the message, stores it in a local queue and tries to send it when the connection returns ([[b3-sw-offline]] builds that queue, called an outbox). But "when the connection returns" has a catch: the code that would notice it lives in the page. If the user puts the phone away and the tab is closed or frozen before the train leaves the tunnel, nothing runs, and the message sits in the queue until the user happens to open the app again.

**Background Sync** removes that dependency on the page. The page registers a named sync with the browser. The browser, which knows far better than a page when connectivity is real, fires a `sync` event in the site's service worker as soon as the device is online — immediately if it already is, later otherwise — even if no page of the site is open anymore. The service worker sends the queued data. If sending fails, the browser tries again later.

This is an overview lesson: the API is small, but where it can be used and what to do where it cannot matters as much as the code.

## Before you start

- **Service workers** — the `sync` event is delivered to a service worker and uses `waitUntil`: [[b3-service-workers]].
- **Offline-first and the outbox pattern** — what is being synced: [[b3-sw-offline]].
- **IndexedDB** — the queue must be in storage both the page and the worker can read: [[b3-indexeddb]].

## The intuition

Think of leaving a parcel with a hotel's front desk instead of carrying it to the post office yourself. You hand it over, say "please post this", and leave. The desk posts it when the post office opens, and if it is closed, tries again later. You do not have to be in the building.

The page is the guest, the browser is the front desk, and the service worker is the porter who does the posting. The analogy has one important limit: the browser only promises to *try* — a small, browser-chosen number of times. It does not promise success, so the queue must be kept until the server confirms.

## How one-off sync works

There are two halves. The page stores the work and registers a sync **tag**, a string naming the job:

```js title="main.js (runs in the page)"
async function sendMessage(message) {
  await addToOutbox(message); // IndexedDB write; must finish before registering

  const reg = await navigator.serviceWorker.ready;
  if ('sync' in reg) {
    await reg.sync.register('flush-outbox');
  } else {
    flushOutbox(); // no Background Sync: try now, and again on later triggers
  }
}
```

The service worker handles the `sync` event for that tag:

```js title="sw.js"
self.addEventListener('sync', (event) => {
  if (event.tag === 'flush-outbox') {
    event.waitUntil(flushOutbox());
  }
});
```

`addToOutbox` and `flushOutbox` are the app's own IndexedDB functions, shared between the page and the worker (for example through `importScripts` or a module worker). `flushOutbox` must send entries in order, remove each only after the server confirms it, and **reject** if anything is left unsent — that rejection is how the browser learns that the sync failed.

The important points:

- **The data does not travel with the sync.** `register` takes only a tag. The work must already be in IndexedDB, where the worker can read it, because the page may be gone by the time the event fires. That is why the outbox write is awaited first.
- **Tags coalesce.** Registering a tag that is already pending does not create a second sync; ten messages queued offline produce one `sync` event, and one flush sends all ten. Use one tag per kind of work, not per item.
- **Timing is the browser's decision.** If the device is online when `register` is called, the event usually fires almost immediately. If not, it fires once the browser believes connectivity is back.
- **`waitUntil` decides success.** If the promise fulfils, the sync is done. If it rejects (or the worker runs too long and is stopped), the sync is rescheduled.

`reg.sync.getTags()` lists pending tags, which is useful for showing "3 messages waiting to send".

## Retries and lastChance

When a sync fails, the browser schedules another attempt with an increasing delay. The number of attempts and the delays are not defined by the specification; Chromium makes a few attempts spaced minutes apart and then gives up. On the final attempt, the event's **`event.lastChance`** property is `true`, so the worker can react — for example by showing a notification ("Your message could not be sent — open the app to retry") instead of failing silently:

```js title="sw.js"
self.addEventListener('sync', (event) => {
  if (event.tag !== 'flush-outbox') return;
  event.waitUntil((async () => {
    try {
      await flushOutbox();
    } catch (err) {
      if (event.lastChance) {
        await self.registration.showNotification('Messages not sent', {
          body: 'Open the app to try again.',
        });
      }
      throw err; // rethrow so the browser records the failure
    }
  })());
});
```

Showing a notification requires notification permission ([[b3-sw-push-notifications]]); without it, the worker can only leave the entries in the outbox for the page to report on next open. A sync event is also not allowed to run indefinitely: browsers stop a worker whose sync takes too long (Chromium allows a few minutes), so a huge backlog should be sent in batches rather than one long request.

Because the browser may retry after a partial success — some entries sent, then the connection dropped — the requests must be **idempotent**: each outbox entry carries a key the server uses to ignore duplicates, exactly as in the offline-first outbox.

## Browser support and the fallback

Background Sync is supported in **Chromium-based browsers** (Chrome since version 49, Edge, Opera, Samsung Internet). **Firefox and Safari do not support it** as of late 2026, and neither has announced shipping it. The feature check (`'sync' in registration`) is therefore not optional, and the outbox must work without it.

The fallback is to flush the same outbox from the page at every opportunity:

- when the app starts (every page load);
- when the `online` window event fires (a hint, not a guarantee — see the connectivity section of [[b3-sw-offline]]);
- after any successful request, since that proves the network works;
- optionally, on `visibilitychange` when the page becomes visible again.

With that design, Background Sync becomes an **enhancement**: in Chromium, queued work is sent even after the tab closes; elsewhere, it is sent the next time the user opens the app. The data is never lost in either case, because the outbox is the source of truth and the sync is only a trigger.

## Periodic Background Sync

A different API with a similar name. **Periodic Background Sync** lets a service worker run a task at intervals — refreshing a news feed so it is fresh when the user opens the app offline in the morning:

```js title="main.js (runs in the page)"
const reg = await navigator.serviceWorker.ready;
if ('periodicSync' in reg) {
  const status = await navigator.permissions.query({ name: 'periodic-background-sync' });
  if (status.state === 'granted') {
    await reg.periodicSync.register('refresh-feed', { minInterval: 12 * 60 * 60 * 1000 });
  }
}
```

The worker receives a `periodicsync` event with the tag. Restrictions are strict: it is available only in Chromium (Chrome 80 and later), only for sites **installed as a PWA**, the permission is granted based on how much the user engages with the site, and `minInterval` is a minimum — the browser decides the actual frequency, may run it far less often, and runs it only on a network the device has used before. It is for freshness, not for anything time-critical.

## Background Fetch

One-off sync events are limited in duration, so they are unsuitable for downloading a 500 MB podcast or uploading a long video. **Background Fetch** (`registration.backgroundFetch.fetch(id, requests, options)`) hands large transfers to the browser itself, which shows download progress in the system UI, continues while the page and worker are closed, and fires `backgroundfetchsuccess` or `backgroundfetchfail` in the service worker at the end, where the worker can store the results in the Cache API. It is also Chromium-only.

| | One-off sync | Periodic sync | Background Fetch |
|---|---|---|---|
| Trigger | Connectivity after `register(tag)` | Browser-chosen intervals | Started explicitly by the page |
| Typical job | Send queued writes | Refresh content | Large download or upload |
| Event | `sync` | `periodicsync` | `backgroundfetchsuccess` / `fail` / `abort` / `click` |
| Duration | Short (minutes at most) | Short | Long; the browser does the transfer |
| Support | Chromium | Chromium, installed PWAs | Chromium |

## In real systems

Workbox's `workbox-background-sync` module packages this pattern: a failed `POST` in the service worker is stored in IndexedDB and replayed on `sync`, with a fallback replay when the worker starts in browsers without the API. Messaging and email web apps use it to send queued messages after the tab closes; analytics libraries use it to deliver events recorded offline. In every case the server endpoints accept idempotency keys, because replays are a normal event, not an exception.

## Trade-offs and alternatives

Background Sync is simple and makes delivery more reliable where supported, at almost no cost. Its weaknesses are coverage (no Firefox or Safari), the browser's control over timing and retry count, and the short execution window. The page-based fallback alone is often good enough; Background Sync shortens the delay in the cases where the user leaves the app before connectivity returns. For work that must happen at a specific time or regardless of the user's device, use the server — schedule it there, and use push to inform the user.

## Common mistakes

- **Passing data to `register`.** It takes only a tag; the data must already be in IndexedDB.
- **Registering before the outbox write finishes.** The sync can fire immediately and find an empty queue.
- **Resolving `waitUntil` when sends failed.** The browser then believes the work is done and will not retry. Reject when entries remain.
- **One tag per item.** Use one tag for the queue; tags coalesce, and the flush handles every entry.
- **No fallback.** In Firefox and Safari the sync never fires; without page-side flushing the queue waits forever.
- **Confusing Background Sync with Periodic Background Sync.** One runs once when the network returns; the other runs repeatedly at browser-chosen intervals for installed apps.

## Interview perspective

**"How would you make sure a message typed offline is sent even if the user closes the tab?"** Store it in an IndexedDB outbox, register a Background Sync tag, flush the outbox in the service worker's `sync` handler with `waitUntil`, reject on failure so the browser retries, use idempotency keys, and fall back to page-side flushing where Background Sync is unsupported.

**"Why does the browser decide when sync runs?"** It has the best view of connectivity and battery state, and it batches work so sites cannot keep waking the device.

**Follow-up: "What does `lastChance` let you do?"** React to the final failed attempt, typically by notifying the user, rather than losing the action silently.

## Practice

1. In Chromium on `localhost`, register a `sync` tag while DevTools has the network set to offline. Watch the Application → Background services → Background sync panel, then go back online and observe the event.
2. Make `flushOutbox` reject on purpose and log `event.lastChance` on each attempt.
3. Add the page-side fallback and test the same flow in Firefox.
4. Explain, for a podcast app, which of the three APIs (sync, periodic sync, Background Fetch) you would use for queued likes, morning episode lists and episode downloads.

```quiz
Q: What happens if the promise passed to `event.waitUntil` in a `sync` handler rejects?
- [ ] The sync tag is permanently discarded
- [x] The browser schedules another attempt later, up to its own limit
- [ ] The service worker is unregistered
- [ ] The page receives an `error` event immediately
> A rejected promise tells the browser the sync failed, so it retries with increasing delays until it gives up; the final attempt has `lastChance` set to `true`. The registration and the pages are not affected.
```

```quiz
Q: A page queues 10 messages while offline and calls `registration.sync.register('flush-outbox')` after each one. How many `sync` events fire when the network returns, assuming the first flush succeeds?
- [ ] 10, one per registration
- [x] 1, because registrations with the same tag coalesce while pending
- [ ] 0, because sync only fires if the page is open
- [ ] It depends on the size of the messages
> A tag that is already pending is not registered twice, so one event fires and the flush sends everything in the outbox. Background Sync fires even when no page is open; that is its purpose.
```

```quiz
Q: Why must the outbox data be in IndexedDB rather than in a variable in the page?
- [ ] Because `sync.register` serialises IndexedDB records automatically
- [ ] Because variables cannot hold JSON
- [x] Because the sync event runs in the service worker, possibly after the page has closed, and only shared durable storage reaches it
- [ ] Because the Cache API is not available in service workers
> `register` carries only a tag. The worker runs in a separate global scope and may run after the page is gone, so the data must be in storage both can access. The Cache API is available in workers, but it stores HTTP responses and is a poor fit for a queue of operations.
```

## Quick revision {#quick-revision}

- One-off Background Sync: page writes to IndexedDB outbox, then `registration.sync.register(tag)`; worker handles `sync`, checks `event.tag`, flushes inside `event.waitUntil`.
- Runs when the browser sees connectivity, even with no open page; immediately if already online.
- Rejecting `waitUntil` → retry with backoff; `event.lastChance` on the final attempt; attempts and limits are browser-defined.
- Only a tag is passed; same tag coalesces; `getTags()` lists pending.
- Make requests idempotent; send in batches; sync events have limited duration.
- Support: Chromium only; Firefox and Safari need page-side flushing on load, `online`, and after successful requests.
- Periodic Background Sync: `periodicSync.register(tag, { minInterval })`, `periodicsync` event, Chromium, installed PWAs, engagement-based permission.
- Background Fetch: browser-managed large transfers with progress UI; Chromium only.

## Key takeaways {#key-takeaways}

- Background Sync moves "send it when the network is back" from the page to the browser, so it works after the tab is closed.
- The outbox in IndexedDB is the source of truth; the sync tag is only a trigger.
- Reject the `waitUntil` promise on failure so the browser retries, and use `lastChance` to tell the user when it gives up.
- Only Chromium supports it, so every app needs a page-side fallback that flushes the same outbox.
- Periodic Background Sync and Background Fetch are separate APIs for refreshing content and for large transfers.
