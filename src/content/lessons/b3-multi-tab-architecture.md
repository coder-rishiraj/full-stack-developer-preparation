---
summary: Users open your app in several tabs and windows at once, and the browser decides which of them share a process, a thread, storage and a JavaScript heap. You will learn how tabs map to processes and browsing context groups, what is shared and what is not, how tabs talk to each other, and how background tabs are throttled, frozen and discarded.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how browsers map tabs, windows and iframes to renderer processes, and why two tabs of one site may or may not share a process
  - Describe browsing context groups, window.opener, and how noopener and COOP break the link between windows
  - Classify which state is shared across tabs (cookies, localStorage, IndexedDB, service workers) and which is per tab (sessionStorage, the JS heap)
  - Choose between BroadcastChannel, storage events, SharedWorker, service workers and Web Locks for cross-tab coordination
  - Predict how background throttling, freezing and tab discarding affect timers and state, and design for them
---

## Introduction

Your application is rarely open in exactly one tab. A user may have the dashboard in one tab, a settings page in another, and a link they middle-clicked in a third. They log out in one tab and expect the others to notice. They leave a tab in the background for an hour and expect it to still work when they return.

Each of those expectations depends on the browser's **multi-tab architecture**: how it assigns tabs and windows to processes, which state those tabs share, which channels exist between them, and how aggressively it puts hidden tabs to sleep. None of this is visible in a single-tab development session, which is why multi-tab bugs — stale data, duplicate WebSocket connections, two tabs both refreshing the same token, a form that loses its state after the tab is discarded — tend to be found by users.

This lesson builds the model from processes up to application patterns.

## Before you start

- **Browser processes** — the browser, renderer, GPU and network processes. See [[b3-browser-processes]].
- **Site isolation** — sites are kept in separate renderer processes. See [[b3-site-isolation]] and [[b3-same-site-vs-same-origin]].
- **The engine in the browser** — isolates, realms and the main thread. See [[b3-javascript-engine-browser]].
- **Web storage** — `localStorage` and `sessionStorage` basics. See [[b3-web-storage]].

## The intuition

Think of the browser as an office building. Each **tab** is a desk where one document is worked on. **Renderer processes** are rooms: several desks can share a room, but desks for different companies (sites) are never put in the same room. The **browser process** is the building's reception, which owns the shared filing cabinets (cookies, storage, cache) and assigns desks to rooms.

Two desks in the same room still have their own notes in front of them — each tab has its own JavaScript heap objects and its own `window`. They can, however, both read and write the shared filing cabinet, and they can leave messages for each other through reception. The model breaks down in one place: two tabs in the same room do not see each other's notes even though they are physically close, unless one opened the other and they are allowed to script each other.

## Tabs, windows and processes

A **tab** and a **window** are user-interface ideas. What the browser actually manages is a **browsing context** (in current spec language, a *navigable*): something that displays a document and has session history. A tab's top-level page is one browsing context; each iframe inside it is another.

Chromium's default rule on desktop is roughly **one renderer process per site instance**. That leads to outcomes that surprise people:

| Situation | Typical result in desktop Chromium |
|---|---|
| Two unrelated tabs of different sites | Different processes (always, because of site isolation) |
| Two unrelated tabs of the same site, opened by typing the URL | Often different processes, but Chromium may reuse one when there are many processes or memory is low |
| A tab and a popup it opened with `window.open` (same site, no `noopener`) | Same process, because they can script each other synchronously |
| A page and its cross-site iframe | Different processes (an out-of-process iframe) |
| Many tabs on a low-memory Android device | More sharing; site isolation is applied only to some sites |

The rule behind the table is that **documents that can script each other synchronously must share a process and a thread**, because they share one event loop and can call each other's functions directly. Documents that cannot do so are free to be split, and the browser splits them whenever resources allow. The exact process limit and reuse heuristics are implementation details that change between versions; your code must never depend on two tabs sharing or not sharing a process.

## Browsing context groups and window.opener

When one page opens another with `window.open()` or a link with `target="_blank"`, the two are placed in the same **browsing context group**. Within that group, the opened page gets a reference back to its opener in `window.opener`, and the opener gets a `WindowProxy` for the new page as the return value of `window.open`.

If both pages are same-origin, that reference is fully usable: either can read the other's DOM and call its functions, which is exactly why they must share a process. If they are cross-origin, the reference still exists but exposes only a few cross-origin-safe members, such as `location` (which can be set but not read), `postMessage`, `close` and `closed`. That limited reference is the source of the **reverse tabnabbing** attack: a page you linked to sets `window.opener.location = 'https://evil.example/login'` and quietly replaces your tab with a phishing copy while the user is looking at the new tab. See [[b3-window-opener]].

Three tools break the link:

- **`rel="noopener"`** on a link (or the `noopener` feature in `window.open`) opens the page in a new browsing context group with `window.opener` set to `null`. Since 2021 all major browsers apply `noopener` by default to `target="_blank"` links, but `window.open` calls still need it explicitly. See [[b3-rel-noopener]].
- **`rel="noreferrer"`** implies `noopener` and also omits the `Referer` header.
- **Cross-Origin-Opener-Policy (COOP)**, a response header. With `same-origin`, a top-level document refuses to share its browsing context group with cross-origin documents, in either direction. This frees the browser to put it in its own process and is a requirement for cross-origin isolation. See [[b3-coop-coep]].

Because the opener link forces the two pages into one process, breaking it is good for security **and** for performance: a heavy page opened from your app no longer shares your main thread.

## What tabs share and what they do not

Two tabs of the same origin in the same browser profile share everything that is stored **per origin** and managed by the browser process. They do not share anything that lives in a page's JavaScript heap.

| State | Scope | Notes |
|---|---|---|
| JavaScript variables, module state, in-memory caches, React state | Per document | Each tab has its own heap objects and realm; a module loaded in two tabs runs twice |
| `sessionStorage` | Per tab, per origin | Copied (not shared) when a tab is duplicated or opened with `window.open` without `noopener`; see [[b3-sessionstorage-lifecycle]] |
| Cookies | Per site, shared across tabs | Changes are visible to the next request from any tab |
| `localStorage` | Per origin, shared | Writes fire a `storage` event in other tabs; see [[b3-storage-events]] |
| IndexedDB, Cache Storage | Per origin, shared | Concurrent tabs can open the same database; schema upgrades are blocked while older connections stay open |
| Service worker | Per origin and scope, shared | One active worker controls every matching tab; see [[b3-service-workers]] |
| HTTP cache | Shared (partitioned by top-level site in modern browsers) | — |

Third-party contexts are different. Since Chrome 115 and in Firefox and Safari earlier, storage for an iframe is **partitioned** by the top-level site: `widget.example` embedded in `a.example` and in `b.example` sees two separate `localStorage` areas. Cross-tab coordination inside third-party iframes therefore only works between tabs with the same top-level site.

## Talking between tabs

Because heaps are separate, every cross-tab feature is built on a channel the browser provides. Choose by what you need.

### BroadcastChannel: simple messages to every same-origin tab

A [[b3-broadcast-channel]] delivers messages to every other `BroadcastChannel` object with the same name in the same origin (and, in modern browsers, the same storage partition). The data is copied with the structured clone algorithm, so objects, arrays, `Map`s and dates work, but functions do not. The following also runs in Node 18+, where `BroadcastChannel` is global; here both channels are in one program to stand in for two tabs:

```js title="cart-sync.js"
const a = new BroadcastChannel('cart');
const b = new BroadcastChannel('cart');

b.onmessage = (event) => {
  console.log('tab B received:', event.data);
  a.close();
  b.close();
};

a.onmessage = () => console.log('tab A received its own message');
a.postMessage({ type: 'item-added', sku: 'BOOK-42', count: 2 });
console.log('tab A posted');
```

```output
tab A posted
tab B received: { type: 'item-added', sku: 'BOOK-42', count: 2 }
```

Three details are visible. Delivery is **asynchronous**: `postMessage` returns first, and the message arrives later as a task. The **sender does not receive its own message**, so a tab that changes state must update itself directly. And closing the channels lets the program exit; in a page, an open channel is one of the things that can prevent the back/forward cache from storing the page in some browsers, so close channels you no longer need ([[b3-bfcache]]).

### The storage event

Writing to `localStorage` fires a `storage` event on `window` in every **other** same-origin document, with `key`, `oldValue` and `newValue`. It predates BroadcastChannel and is still useful when the data should also persist, for example a "logged out" flag. It only carries strings and only fires on change.

### SharedWorker and service workers

A [[b3-shared-workers]] is one worker instance shared by all same-origin tabs that connect to it, each through its own `MessagePort`. It is the natural place for a single shared connection, such as one WebSocket for all tabs. Support arrived late in Safari (16) and is absent in Chrome for Android, so plan a fallback.

A **service worker** also sees every tab it controls (`clients.matchAll()`), but it is event-driven and may be stopped when idle, so it is a poor home for long-lived connections or in-memory state.

### Web Locks: deciding who does the work

Sometimes the question is not "how do I tell the other tabs" but "which tab should do this": refresh the auth token, hold the WebSocket, run a sync job. The **Web Locks API** (`navigator.locks`, available in all major browsers since 2022) grants a named lock to one holder per origin at a time and queues the rest. The lock is released when the callback's promise settles or when the holding tab closes or is discarded, which makes it a robust **leader election** primitive. This fragment needs a browser (Node 22 does not provide `navigator.locks`); the output follows from the spec's queueing rules, assuming the two calls are in two tabs or in one tab as shown:

```js title="leader.js"
// Two "tabs" compete for the same lock; only one becomes leader at a time.
async function startTab(name) {
  await navigator.locks.request('sync-leader', async () => {
    console.log(`${name} is leader`);
    await new Promise((resolve) => setTimeout(resolve, 100)); // pretend to work
    console.log(`${name} steps down`);
  });
}

startTab('tab A');
startTab('tab B');
```

```output
tab A is leader
tab A steps down
tab B is leader
tab B steps down
```

In a real app the leader's callback returns a promise that never resolves while it runs the shared job, so leadership passes to a waiting tab only when the leader's tab goes away.

| Need | Best fit |
|---|---|
| Notify all tabs of an event (logout, cart change) | BroadcastChannel |
| Persist a value and notify | `localStorage` plus the `storage` event |
| One shared connection or computation | SharedWorker (with a fallback), or Web Locks leader plus BroadcastChannel |
| Exactly one tab does a job at a time | Web Locks |
| Talk to a specific window you opened or that opened you | `postMessage` on the `WindowProxy`; see [[b3-postmessage]] |

## Background tabs: throttling, freezing and discarding

A browser with forty tabs cannot let each run timers and animations at full speed. Hidden tabs are progressively slowed down. The details below are Chromium's and change between versions; other browsers apply similar policies.

1. **Hidden.** When a tab is not visible, `document.visibilityState` becomes `'hidden'` and a `visibilitychange` event fires ([[b3-page-visibility]]). `requestAnimationFrame` callbacks stop, because nothing is painted.
2. **Timer throttling.** Timers in hidden tabs are aligned to run at most about once per second.
3. **Intensive throttling** (Chrome 88+). After a page has been hidden for five minutes, has been silent, and timer chains are deep enough, wake-ups are batched to once per minute.
4. **Freezing.** Chromium may freeze a background tab entirely, firing the `freeze` event: no tasks run until it is resumed (`resume` event). Pages using certain features — playing audio, an active WebRTC call — are generally exempt.
5. **Discarding.** Under memory pressure, the browser can **discard** a tab: its process memory is released and the tab is reloaded when the user returns. After reload, `document.wasDiscarded` is `true`. All in-memory state is gone; `sessionStorage` survives.

The practical consequence is that **any logic that assumes timers keep running in the background is wrong**. A polling loop, a session-timeout countdown or a "token expires in 60 seconds" timer may run late by minutes. Compute elapsed time from `Date.now()` when the tab becomes visible again, rather than counting ticks.

```mermaid title="Lifecycle of a tab in Chromium (simplified)"
stateDiagram-v2
  [*] --> Active
  Active --> Hidden: visibilitychange
  Hidden --> Active: visibilitychange
  Hidden --> Frozen: freeze
  Frozen --> Hidden: resume
  Frozen --> Discarded: memory pressure
  Discarded --> Active: user returns, page reloads
```

## Worked example: logging out everywhere

A banking dashboard is open in three tabs. The user clicks "Log out" in one. Requirements: every tab must stop showing account data within a second, and no tab may keep using an old token.

The design combines the pieces from this lesson:

1. The logout handler calls the server to end the session, which also clears the session cookie for every tab, because cookies are shared.
2. It posts `{ type: 'logout' }` on a `BroadcastChannel('auth')`. Each other tab clears its in-memory data and redirects to the login page. The sending tab does this itself, since it will not receive its own message.
3. Tabs that are frozen or discarded will not receive the message. To cover them, each tab re-checks the session on `visibilitychange` to `'visible'` and on `pageshow` with `event.persisted` (restored from the back/forward cache). A discarded tab reloads anyway and will find no valid cookie.
4. Token refresh runs only in the tab holding the `auth-refresh` Web Lock, so three tabs do not race to refresh the same token and invalidate each other's results.

Each step answers a specific architectural fact: separate heaps (so we must message), shared cookies (so the server action reaches all tabs), throttled and frozen tabs (so we re-validate on visibility), and multiple concurrent tabs (so one leader refreshes).

## In real systems

- **Collaborative and chat apps** keep one WebSocket per user per browser by electing a leader tab with Web Locks or using a SharedWorker, then fanning messages out with BroadcastChannel.
- **Authentication libraries** commonly synchronise logout and token refresh across tabs; MSAL and Auth0's SDKs, for example, use storage events or BroadcastChannel for this purpose.
- **Offline-first apps** using IndexedDB handle the `versionchange` event so that an old tab closes its database connection when a newer tab needs to upgrade the schema, instead of blocking the upgrade.
- **Analytics and monitoring** use `visibilitychange` (not `unload`) to send final beacons, because hidden tabs may be frozen or discarded without any further events.

## Trade-offs and alternatives

Separate processes per tab and site give crash isolation (one tab crashing does not take down the others), security, and parallelism across CPU cores. The costs are memory — each process carries its own engine heap and rendering structures — and the need for explicit messaging between tabs. Browsers balance this with process reuse limits and by throttling or discarding background tabs, which in turn pushes complexity onto applications that must survive being paused.

For cross-tab state, an alternative is to avoid client-side coordination entirely and let the server be the source of truth, with each tab subscribing to updates. That is simpler to reason about but costs one connection per tab and does not help with offline use. Most production apps combine both: the server for truth, BroadcastChannel for instant local feedback.

## Common mistakes

> [!MISTAKE] Treating a module-level variable as "global to the app"
> A singleton in a JavaScript module is per document. Two tabs each have their own copy, so an in-memory cache or "current user" variable can disagree between tabs. Use shared storage or messaging for state that must agree.

- **Assuming the sender receives its own BroadcastChannel or storage event.** It does not; update the local tab directly.
- **Counting `setInterval` ticks to measure time.** Background throttling makes ticks late or missing; compare timestamps instead.
- **Opening untrusted pages with `window.open` without `noopener`.** This exposes `window.opener` and keeps the new page in your process.
- **Relying on `beforeunload` or `unload` to save state.** These are not fired reliably on mobile, for frozen or discarded tabs, or with the back/forward cache. Save on `visibilitychange` to `hidden`.
- **Expecting `sessionStorage` to be shared between tabs.** It is per tab; duplicated tabs start with a copy that then diverges.

## Interview perspective

> [!INTERVIEW] "How would you keep a value in sync across tabs?"
> Name the architectural reason first: each tab has its own JavaScript heap, so in-memory state is never shared. Then pick a channel by need: BroadcastChannel for notifications, `localStorage` plus the `storage` event for persisted values, a SharedWorker or a Web Locks leader for one shared connection, and re-validation on `visibilitychange` for tabs that were asleep.

Other frequent questions:

- *"Do two tabs of the same site share a process?"* — Sometimes; it is an implementation decision. Pages linked by `window.opener` and same-origin must share; unrelated tabs usually do not on desktop. Never rely on either.
- *"What is reverse tabnabbing and how do you prevent it?"* — A page opened from yours navigates your tab through `window.opener`; prevent with `noopener` (default for `target="_blank"` links in current browsers) and COOP.
- *"Why did my polling stop in a background tab?"* — Timer throttling, intensive throttling, freezing or discarding.

## Practice

1. Open the same site in two tabs, then in a tab opened from the first with `window.open()` (without `noopener`). Check Chrome's Task Manager: which tabs share a process?
2. Extend `cart-sync.js` so that the receiving tab replies with an acknowledgement on a second channel, and predict the order of all printed lines.
3. Write a `visibilitychange` handler that corrects a session-timeout countdown after the tab has been hidden for an unknown time.
4. Design a cross-tab token refresh for an app that must support Safari 15 (no SharedWorker). Which APIs do you use and why?

```quiz
Q: Tab A writes `localStorage.setItem('theme', 'dark')`. Which documents receive a `storage` event?
- [ ] Only tab A
- [ ] All tabs of the origin, including tab A
- [x] Every other same-origin document that has access to the same storage area, but not tab A
> The event exists to inform other documents of a change they did not make. The writer already knows, so the spec does not fire it there. The same "not to yourself" rule applies to BroadcastChannel.
```

```quiz
Q: Why must a page and a same-origin popup it opened with `window.open()` (without `noopener`) share a renderer process?
- [ ] Because they have the same cookies
- [x] Because they can call each other's functions and read each other's DOM synchronously through `window.opener`, so they need one event loop and thread
- [ ] Because popups cannot have their own process
> Synchronous scripting between documents needs a shared agent. Cookies are shared across all tabs regardless of process, so they do not force process sharing.
```

```quiz
Q: A tab uses `setInterval(tick, 1000)` to count down a 15-minute session timeout. After the tab is hidden for 20 minutes, what is the most reliable fix?
- [ ] Use `setTimeout` recursively instead of `setInterval`
- [ ] Lower the interval to 100 ms
- [x] Store the expiry time and compare it with `Date.now()` whenever the tab becomes visible or a tick runs
> Background throttling, freezing and discarding all delay or drop timer callbacks no matter how they are scheduled. Only computing from real timestamps gives the correct remaining time.
```

## Quick revision {#quick-revision}

- Tabs and windows are browsing contexts; process assignment is per site instance and is a browser decision.
- Documents that can script each other synchronously (same origin, linked by opener) share a process and event loop.
- `window.opener` links pages in a browsing context group; `noopener` (default for `target="_blank"` links) and COOP break the link.
- Per document: JS heap, module state. Per tab: `sessionStorage`. Shared per origin: cookies, `localStorage`, IndexedDB, Cache Storage, service worker. Third-party storage is partitioned by top-level site.
- Channels: BroadcastChannel (notify), `storage` event (persisted strings), SharedWorker (one shared instance), Web Locks (one holder, leader election), `postMessage` (specific window).
- Senders do not receive their own BroadcastChannel or `storage` events.
- Background tabs: rAF stops, timers about 1/s, intensive throttling 1/min after 5 minutes (Chrome 88+), freeze/resume, discard (`document.wasDiscarded`).
- Save state on `visibilitychange` to hidden; re-validate on visible and on `pageshow` with `persisted`.

## Key takeaways {#key-takeaways}

- Each tab has its own JavaScript heap, so any state that must agree across tabs has to live in shared storage or be sent through a browser channel.
- Whether tabs share a process is up to the browser, except that synchronously scriptable documents must share one; do not build on either assumption.
- Break opener links with `noopener` and COOP for security and so heavy pages do not share your main thread.
- Use BroadcastChannel for notifications and Web Locks to decide which single tab performs shared work.
- Hidden tabs are throttled, frozen and discarded, so compute time from timestamps and re-check state when a tab becomes visible.
