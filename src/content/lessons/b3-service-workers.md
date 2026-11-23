---
summary: A service worker is a script the browser keeps registered for your site and runs on its own, outside any page, so it can answer your pages' network requests, cache files and wake up for push messages. You will learn its lifecycle from registration to replacement, how it intercepts requests, how it uses the Cache API, and how scope decides which pages it controls.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what a service worker is, how it differs from a page script and a Web Worker, and why it requires a secure context
  - Trace the lifecycle of a service worker through install, waiting, activate and redundant, including what happens on a site's first visit and on every update
  - Implement install, activate and fetch handlers that precache files, delete old caches and answer requests correctly
  - Choose between waiting, skipWaiting and clients.claim when shipping an update, and explain the risks of each
  - Predict which pages and requests a registration controls from its scope and script location
---

## Introduction

A normal web page has a short life. When the user closes the tab, every script on it stops, and the next visit starts from nothing: the browser asks the network for the HTML, the network answers or it does not, and if the user is on a train in a tunnel the page simply fails to load. Pages also have no way to react to anything while they are closed. A chat app cannot show "new message" if no tab is open, because no code of that app is running.

A **service worker** fills that gap. It is a JavaScript file that a page *registers* with the browser. From then on the browser keeps it on record for that site and starts it whenever there is something for it to do — a page from the site requesting a file, a push message arriving from the server, connectivity returning after an outage. It runs on a separate thread, has no access to the page's DOM, and is stopped again when it goes idle.

Its most important power is that it sits between your pages and the network. Every request a controlled page makes — for the HTML document itself, for scripts, images, API calls — is first offered to the service worker as a `fetch` event. The worker can let the request through, answer it from a cache it manages, build a response from scratch, or combine those. That one ability is what makes offline web apps, instant repeat loads and installable Progressive Web Apps (PWAs) possible.

This lesson teaches the service worker itself: how it is registered, its lifecycle and the events that drive it, how updates roll out, how requests are intercepted, how it uses the Cache API, and how scope limits what it controls. Each of those is also a section you can read on its own. The patterns built on top — offline-first design, push notifications and background sync — have their own lessons: [[b3-sw-offline]], [[b3-sw-push-notifications]] and [[b3-sw-background-sync]].

## Before you start

- **Promises and `async`/`await`** — every service worker API returns a promise, and the lifecycle depends on telling the browser "wait for this promise". See [[b1-promises]] and [[b1-async-await]].
- **The Fetch API** — `Request`, `Response` and `fetch()`, because a service worker receives `Request` objects and must return `Response` objects. See [[b3-fetch]].
- **Origins** — what makes two URLs the same origin, because a service worker belongs to exactly one origin. See [[b3-origin-definition]].
- **Web Workers** — helpful but not required. A service worker is a special kind of worker; [[b3-web-workers]] explains what running off the main thread means.
- **HTTP caching** — useful for the section on updates, because the browser's normal HTTP cache sits underneath everything here. See [[b3-http-caching]].

## The intuition

Picture a building where every letter leaving or arriving passes through a mailroom. Before the mailroom existed, staff posted letters straight to the outside world. Now the mailroom clerk sees each letter first and decides: send it out, answer it from the filing cabinet of copies kept from last time, or both — hand over the old copy now and post the letter anyway to refresh the file.

The service worker is that clerk, the pages of your site are the staff, and the filing cabinet is the Cache API. Three details of the picture carry over exactly:

- The clerk only handles mail for **one department**: a service worker controls only pages inside its scope on its own origin.
- The clerk is only in the room **when there is mail**. The browser starts the worker for an event and stops it when idle, so the worker cannot keep anything important in variables.
- A new clerk does not take over in the middle of a working day. A **new version** of the worker waits until no page is using the old one, unless you explicitly tell it to take over.

Where the analogy stops working: the clerk does not see mail from other buildings or other departments' rooms, and a page can bypass the mailroom entirely (a hard reload, for example). We will be precise about those cases below.

## What a service worker is (and is not)

A service worker is a **worker**: it runs JavaScript on a thread separate from the page, in its own global scope (`self` is a `ServiceWorkerGlobalScope`, not `window`). That rules out everything tied to a document: there is no `document`, no DOM, no `localStorage` and no synchronous `XMLHttpRequest`. What it does have is `fetch`, the Cache API (`caches`), IndexedDB, `postMessage`, timers, and APIs specific to service workers such as `clients`, `registration` and `skipWaiting`.

It differs from a dedicated Web Worker in three ways that matter:

| | Dedicated Web Worker | Service worker |
|---|---|---|
| Created by | `new Worker(url)` from a page | `navigator.serviceWorker.register(url)` |
| Lives as long as | The page that created it | Its registration; started and stopped by the browser per event |
| Talks to | The one page that created it | Every page in its scope, plus the browser (fetch, push, sync events) |
| Can intercept network requests | No | Yes, for pages it controls |

Because one script can intercept and rewrite every request of every page on the site, a malicious service worker would be a powerful persistent attack. Browsers therefore only allow them in a **secure context**: pages served over HTTPS, or from `localhost` (and `127.0.0.1`), which browsers treat as potentially trustworthy for development. On plain `http://` to any other host, `navigator.serviceWorker` is `undefined`. See [[b3-https-browser]] for what a secure context means more generally.

### Registering a service worker

A page registers the worker once; calling `register` again with the same script and scope is cheap and returns the existing registration.

```js title="main.js (runs in the page)"
if ('serviceWorker' in navigator) {
  window.addEventListener('load', async () => {
    try {
      const reg = await navigator.serviceWorker.register('/sw.js');
      console.log('registered with scope', reg.scope);
    } catch (err) {
      console.error('registration failed', err);
    }
  });
}
```

Three choices in that snippet are deliberate. The feature check lets old or locked-down browsers keep working without offline support — a service worker should always be an enhancement, never a requirement. Waiting for `load` avoids the worker's first install (which may download and cache many files) competing for bandwidth with the page's own first load. And `/sw.js` lives at the root of the site on purpose: where the file lives limits which pages it may control, as the scope section explains.

`register` returns a **`ServiceWorkerRegistration`**. That object, not the script, is the long-lived thing: it remembers the scope, holds up to three versions of the worker in its `installing`, `waiting` and `active` slots, and survives browser restarts. Registration data is stored by the browser per origin and is cleared when the user clears site data.

The page sees which worker controls it through `navigator.serviceWorker.controller` — a `ServiceWorker` object, or `null` if no worker controls this page. Remember the `null` case; it explains several surprises below.

## Service Worker Lifecycle {#b3-sw-lifecycle}

The **service worker lifecycle** is the fixed sequence of states a service worker script passes through, from the moment the browser downloads it until it is replaced. It exists to answer a hard question safely: how can new code take over a site's network traffic while pages built against the old code are still open?

A worker script moves through these states, readable on any `ServiceWorker` object as `worker.state`:

| State | Meaning |
|---|---|
| `parsed` | Downloaded and evaluated; not yet installing (rarely observed from a page) |
| `installing` | The `install` event is running; the worker is preparing (for example, caching files) |
| `installed` | Install succeeded; the worker is waiting to become active. The registration holds it in `waiting` |
| `activating` | The `activate` event is running; the worker is cleaning up after the previous version |
| `activated` | The worker is active and receives `fetch`, `push`, `sync` and `message` events |
| `redundant` | Discarded — install failed, or a newer version replaced it |

```mermaid title="States of one service worker script"
stateDiagram-v2
    [*] --> installing: script downloaded and evaluated
    installing --> installed: install succeeded
    installing --> redundant: install failed
    installed --> activating: no clients use the old worker, or skipWaiting()
    activating --> activated: activate finished
    activated --> redundant: replaced by a newer worker
    installed --> redundant: replaced before activating
```

### First visit

On a user's very first visit, there is no active worker. The page calls `register`, the browser downloads `sw.js`, runs it, fires `install`, and — because no older version is in the way — moves straight to `activate` and then `activated`.

Here is the surprise: **the page that registered the worker is still not controlled by it.** That page loaded before any worker existed, so its requests went straight to the network, and by default a page keeps whichever controller (or none) it had when it loaded. `navigator.serviceWorker.controller` stays `null` until the user navigates or reloads. The reason is consistency: a page that started without a worker should not have half its requests answered by the network and the other half by a worker. A worker can override this with `clients.claim()`, covered under the activate event.

### Updates and the waiting state

Later you deploy a changed `sw.js`. The browser notices (how it notices is covered in the update section below), downloads the new script and installs it *alongside* the old one. The old worker keeps controlling the open pages while the new one runs its `install` event. When installation finishes, the new worker does not take over. It sits in the registration's `waiting` slot.

It waits because the two versions may be incompatible. Version 2 might have renamed a cache that version 1 pages depend on, or changed an API's response shape. If version 2 took over a tab that was running version 1's JavaScript, that tab would be served a mixture of old and new behaviour. So the browser lets the new worker activate only when **no clients** (tabs, windows, iframes and workers in scope) are using the old one.

A detail that trips almost everyone: **reloading the only open tab does not activate the waiting worker.** During a reload the browser requests the new page *before* it unloads the old one, so there is never a moment with zero clients. The tab has to be closed (or navigated out of scope), or the worker has to skip waiting.

### A trace of the slots

The following model is not a browser API; it is ordinary JavaScript that imitates a registration's three slots so you can see the rules play out. One tab is open while versions 1 and 2 install; the tab then closes; a later version 3 calls `skipWaiting`.

```js title="lifecycle-model.js"
// A toy model of one registration's three slots.
const reg = { installing: null, waiting: null, active: null };
const clients = new Set();
function log(step) {
  const n = (w) => (w ? w.version : '-');
  console.log(`${step.padEnd(28)} installing=${n(reg.installing)} ` +
    `waiting=${n(reg.waiting)} active=${n(reg.active)} tabs=${clients.size}`);
}
function install(version, skipWaiting = false) {
  reg.installing = { version };
  log(`v${version} installing`);
  reg.waiting = reg.installing; reg.installing = null;
  log(`v${version} installed`);
  if (!reg.active || clients.size === 0 || skipWaiting) activate();
}
function activate() {
  reg.active = reg.waiting; reg.waiting = null;
  log(`v${reg.active.version} activated`);
}
clients.add('tab1');
install(1);
install(2);
clients.delete('tab1');
if (reg.waiting && clients.size === 0) activate();
clients.add('tab2');
install(3, true);
```

```output
v1 installing                installing=1 waiting=- active=- tabs=1
v1 installed                 installing=- waiting=1 active=- tabs=1
v1 activated                 installing=- waiting=- active=1 tabs=1
v2 installing                installing=2 waiting=- active=1 tabs=1
v2 installed                 installing=- waiting=2 active=1 tabs=1
v2 activated                 installing=- waiting=- active=2 tabs=0
v3 installing                installing=3 waiting=- active=2 tabs=1
v3 installed                 installing=- waiting=3 active=2 tabs=1
v3 activated                 installing=- waiting=- active=3 tabs=1
```

Version 1 activates immediately because nothing was active. Version 2 stays in `waiting` while `tab1` exists, and activates only once the tab count reaches zero. Version 3 activates with a tab open because it skipped waiting. (The model leaves out that `tab1`, which loaded before version 1, would not be *controlled* by it; it only tracks the slots.)

### Watching the lifecycle from a page

Pages can follow the lifecycle through events on the registration and its workers. This is how "a new version is available" banners are built:

```js title="main.js (runs in the page)"
const reg = await navigator.serviceWorker.register('/sw.js');

reg.addEventListener('updatefound', () => {
  const worker = reg.installing; // the new version
  worker.addEventListener('statechange', () => {
    // 'installed' with an existing controller means: an update is waiting
    if (worker.state === 'installed' && navigator.serviceWorker.controller) {
      showUpdateBanner(worker);
    }
  });
});

// Fires when this page's controller changes (for example after skipWaiting)
navigator.serviceWorker.addEventListener('controllerchange', () => {
  console.log('now controlled by a new service worker');
});
```

The check on `navigator.serviceWorker.controller` separates the first install (no controller yet, so there is nothing to "update") from a real update. `showUpdateBanner` is your own UI function.

### The worker is started and stopped

Being `activated` does not mean the script is running. The browser starts the worker thread when an event needs handling and terminates it when idle — Chromium stops an idle worker after about 30 seconds, and other engines have similar limits that are not fixed by the specification. Each start re-runs the top level of `sw.js` from scratch, so **global variables do not persist** between events. Anything that must survive — a queue of unsent messages, user settings — belongs in IndexedDB ([[b3-indexeddb]]) or the Cache API.

## install Event {#b3-sw-install}

The **`install` event** is the first event a new service worker receives, fired once per version of the script. It is the worker's chance to prepare everything it will need before it is allowed to control any page — most often by downloading and caching the files the site needs to start offline, which is called **precaching**.

```js title="sw.js"
const CACHE = 'static-v3';
const PRECACHE = ['/', '/index.html', '/styles.css', '/app.js', '/offline.html'];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE).then((cache) => cache.addAll(PRECACHE)),
  );
});
```

### Why `waitUntil` matters

A browser does not know that your event handler started asynchronous work. Without help, it would consider installation finished the moment the handler returned — before any file was cached — and might even stop the worker mid-download. **`event.waitUntil(promise)`** tells the browser "this event is not finished until this promise settles". It extends the event's lifetime and links the outcome to the promise:

- If the promise **fulfils**, installation succeeds and the worker moves to `installed`.
- If the promise **rejects**, installation fails and the worker becomes `redundant`. The previous version, if any, keeps working as if nothing happened. The browser tries the update again at the next update check.

That failure behaviour is a safety net, not a nuisance. It guarantees that a worker never activates with a half-filled cache it believes is complete.

`waitUntil` must be called synchronously while the event is being dispatched — inside the handler, before any `await`. Calling it later, after the handler has already returned, throws an `InvalidStateError`.

### `addAll` is all-or-nothing

`cache.addAll(urls)` fetches every URL and stores all the responses only if every fetch succeeds with an OK status (200–299). If one URL returns 404 or the network fails, the whole call rejects and nothing is stored. Combined with `waitUntil`, a single typo in the precache list makes installation fail on every visit, and users silently stay on the old version. Keep the precache list small and generated by your build tool from files that really exist.

Note also that `addAll` (like `fetch`) goes through the browser's HTTP cache. If `/app.js` is served with a long `max-age`, `addAll` may store a stale copy from the HTTP cache rather than the file you just deployed. Precache files whose names contain a content hash (`app.3f9a1c.js`), or request them with `{ cache: 'reload' }` when building your own list — see [[b3-cache-busting]].

### Precache only what you must

Everything in the install step downloads during the first visit, competing with the page for bandwidth, and occupies storage on the user's device. A good rule: precache the **app shell** — the minimal HTML, CSS, JavaScript and fallback page needed to render the interface — and cache everything else at runtime, when it is first requested. Large media and per-user data do not belong in `install`.

### Pitfalls

- **Caching into a fixed name.** If version 3 writes into the same cache name as version 2 while version 2 is still serving pages, the old pages start receiving new files. Use a versioned name per release, as `static-v3` above, and delete old names in `activate`.
- **Doing work outside `waitUntil`.** A `caches.open(...)` started without `waitUntil` may be killed halfway and leaves installation reporting success.
- **Assuming install means control.** Installation does not give the worker any pages; activation and control come later.

## activate Event {#b3-sw-activate}

The **`activate` event** fires when a service worker is about to become the active worker for its registration: on first install right after `install`, and on later updates once the old version is out of the way. Its job is **cleanup and migration** — deleting caches the previous version used, upgrading IndexedDB schemas, and anything else that is only safe once no page depends on the old version.

```js title="sw.js"
const CURRENT_CACHES = ['static-v3', 'images-v1'];

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    const names = await caches.keys();
    await Promise.all(
      names
        .filter((name) => /^(static|images)-v\d+$/.test(name))
        .filter((name) => !CURRENT_CACHES.includes(name))
        .map((name) => caches.delete(name)),
    );
  })());
});
```

The filter is deliberately two-stage. The pattern limits deletion to caches *this app* created, so a cache written by a library or another part of the same origin is left alone; the second filter keeps the current versions. You can check the selection logic in isolation:

```js title="cleanup-filter.js"
const CURRENT = ['static-v3', 'images-v1'];
const existing = ['static-v1', 'static-v2', 'static-v3', 'images-v1', 'other-lib-cache'];
const OURS = /^(static|images)-v\d+$/;
const toDelete = existing.filter((name) => OURS.test(name) && !CURRENT.includes(name));
console.log('delete:', toDelete);
console.log('keep:', existing.filter((n) => !toDelete.includes(n)));
```

```output
delete: [ 'static-v1', 'static-v2' ]
keep: [ 'static-v3', 'images-v1', 'other-lib-cache' ]
```

### Why cleanup waits for activate

Cleanup cannot happen in `install`, because during installation the old worker may still be serving open pages from `static-v2`. Deleting it there would break those pages. By the time `activate` fires, the old worker has finished controlling anything, so its caches are safe to remove.

While `activate`'s `waitUntil` promise is pending, the browser holds back functional events (`fetch`, `push`, `sync`) for this worker and delivers them once activation completes. That is helpful — requests never see a half-migrated state — but it also means a slow activate handler (a large IndexedDB migration, say) delays every request of every page in scope. Keep it short.

### `clients.claim()`

After activation, the worker controls new page loads, but pages that were already open and *uncontrolled* (like the page from the first visit) stay uncontrolled until they reload. **`self.clients.claim()`** makes the active worker take control of every in-scope client immediately, and each claimed page receives a `controllerchange` event.

```js title="sw.js"
self.addEventListener('activate', (event) => {
  event.waitUntil(self.clients.claim());
});
```

Use it when the first page load should already go through the worker — for example, so that runtime caching starts on the first visit. Be aware of what it means: a page that loaded its HTML from the network now has the rest of its requests answered by the worker. That is usually harmless on the first install. On updates (combined with `skipWaiting`) it means pages running old JavaScript are suddenly controlled by new worker code, which is the risk discussed in the next section.

## Update & skipWaiting {#b3-sw-update}

An **update** is how a site replaces its active service worker with a newer version. Two separate questions are involved: *when does the browser notice a new version*, and *when does the new version take over*. `skipWaiting` changes only the second.

### When the browser checks for updates

The browser re-fetches the service worker script and compares it with the installed one:

- on a **navigation** to a page in scope;
- on functional events such as `push` and `sync`, if no update check has happened in the last 24 hours;
- when `register()` is called with a script URL different from the current one;
- when your code calls **`registration.update()`**, for example on a timer for apps that stay open for days.

If the new script differs **byte for byte** from the installed one — including the scripts it pulls in through `importScripts()` — the browser starts installing it as a new version. Changing anything, even a comment or a version constant, therefore triggers an update. Changing only a file the worker caches does not; that is why build tools write a content hash or a precache manifest into `sw.js` itself.

The HTTP cache can get in the way of this check. Since Chrome 68 and Firefox 57, the update check for the main script **bypasses the HTTP cache by default**, controlled by the `updateViaCache` option of `register` (`'imports'` is the default: the main script bypasses the cache but imported scripts may use it; `'all'` uses the cache for both; `'none'` bypasses it for both). Older browsers honoured `Cache-Control` on `sw.js` up to a cap of 24 hours. Serving `sw.js` with `Cache-Control: no-cache` remains a sensible default.

### Why the new version waits

As the lifecycle section showed, a newly installed version waits until no page uses the old one, so a page never runs old JavaScript against new worker logic. In practice users rarely close every tab of an app they use daily, so an update can sit in `waiting` for days. You have three ways to deal with that.

**1. Let it wait.** The default is the safest. Users get the new version next time all tabs are closed. Fine for content sites; frustrating for apps with long-lived tabs.

**2. `self.skipWaiting()` in the worker.** Calling it — usually during `install` — tells the browser to activate this worker as soon as it is installed, even while old pages are open. Its returned promise can be ignored; it does not need `waitUntil`.

```js title="sw.js"
self.addEventListener('install', (event) => {
  self.skipWaiting();
  event.waitUntil(precache());
});
```

The cost is **version mixing**. A tab that loaded `app.v2.js` keeps running it, but now its future requests are handled by worker version 3. If version 3 has deleted `static-v2` in `activate`, that tab's next lazy-loaded chunk may 404 from the cache and fail. `skipWaiting` is safe when the worker's changes are compatible with old pages (for example, it only adds caching); it is risky when it changes cache names, routes or API assumptions.

**3. Ask the user, then skip waiting.** The common production pattern: detect the waiting worker, show "A new version is available — Reload", and when the user clicks, tell the waiting worker to skip waiting and reload the page once it takes control.

```js title="main.js (runs in the page)"
function showUpdateBanner(worker) {
  const button = document.querySelector('#reload-button');
  button.hidden = false;
  button.onclick = () => worker.postMessage({ type: 'SKIP_WAITING' });
}

let reloading = false;
navigator.serviceWorker.addEventListener('controllerchange', () => {
  if (reloading) return; // avoid a reload loop if this fires again
  reloading = true;
  window.location.reload();
});
```

```js title="sw.js"
self.addEventListener('message', (event) => {
  if (event.data?.type === 'SKIP_WAITING') self.skipWaiting();
});
```

The reload means the page and the worker are the same version again, so nothing is mixed. Note that a `controllerchange` listener that reloads unconditionally also fires on the very first install if the worker calls `clients.claim()`, causing one unexpected reload; guard against that by registering the listener only when `navigator.serviceWorker.controller` was already non-null.

### Emergency: removing a broken worker

If you ship a worker that breaks the site, you cannot delete it remotely; you have to ship a replacement. The usual "kill switch" is a new `sw.js` with no `fetch` handler that unregisters itself:

```js title="sw.js (kill switch)"
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    for (const name of await caches.keys()) await caches.delete(name);
    await self.registration.unregister();
    const tabs = await self.clients.matchAll({ type: 'window' });
    tabs.forEach((tab) => tab.navigate(tab.url)); // reload without the worker
  })());
});
```

This only works if the replacement is served at the **same URL** the browser registered, which is one reason never to put a version number in the service worker's file name (`sw-v3.js`): the old registration keeps checking the old URL.

## fetch Event & Request Interception {#b3-sw-fetch-intercept}

The **`fetch` event** is how a service worker intercepts network requests. For every request made by a page it controls — the page's navigation itself, plus its scripts, stylesheets, images, fonts and `fetch()` calls — the browser first fires a `fetch` event in the worker, carrying the request. The worker decides what the response will be.

```js title="sw.js"
self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);

  // Leave anything we do not handle to the browser's default behaviour.
  if (event.request.method !== 'GET' || url.origin !== self.location.origin) return;

  event.respondWith((async () => {
    const cached = await caches.match(event.request);
    return cached ?? fetch(event.request);
  })());
});
```

### `respondWith` and the default path

The event object exposes `event.request` (a `Request`) and the method **`event.respondWith(promiseOrResponse)`**. Calling `respondWith` takes over the request: whatever `Response` the promise resolves to is what the page receives, exactly as if the network had sent it. If the promise rejects, or resolves to something that is not a `Response`, the page sees a network error — the same thing as `fetch` failing.

If the handler returns **without** calling `respondWith`, the browser performs the request normally, as though no worker existed. That is the cleanest way to say "not my concern", much better than `respondWith(fetch(event.request))`, which adds the worker's overhead for nothing and can subtly change requests (credentials, redirects, request modes). The early `return` in the example uses this for non-GET requests and cross-origin URLs.

Like `waitUntil`, `respondWith` must be called **synchronously** during the event dispatch. This does not work:

```js title="sw.js (wrong)"
self.addEventListener('fetch', async (event) => {
  const cached = await caches.match(event.request);
  event.respondWith(cached ?? fetch(event.request)); // too late: throws InvalidStateError
});
```

By the time the `await` resumes, the browser has already concluded that the handler did not respond and sent the request to the network. Always call `respondWith` first and put the asynchronous work inside the promise you pass to it.

### What the worker sees and what it does not

A controlled page's requests include cross-origin ones: an image from a Content Delivery Network (CDN) or a call to `api.other.example` also passes through the `fetch` event, and the worker may respond to it. For a cross-origin request made in `no-cors` mode (a plain `<img>` or `<script>` tag without `crossorigin`), the network response is **opaque**: status `0`, no readable headers or body. The worker can pass it through or cache it, but cannot inspect it, so it cannot tell a 200 from a 500. Some requests never reach the worker at all:

- requests from pages **outside its scope** or on another origin;
- requests the worker makes itself with `fetch()` — they go to the network (through the HTTP cache), not back into its own `fetch` event, which is what prevents infinite loops;
- page loads made with a **hard reload** (Shift + reload in most browsers), which bypass the worker for that page and leave `navigator.serviceWorker.controller` `null`;
- WebSocket connections ([[b3-websockets]]) and, in current browsers, requests made by `<iframe>`s whose document is in a different scope — each document has its own controller.

### Useful request properties

- **`event.request.mode === 'navigate'`** identifies a page navigation (the HTML document). Navigations are where offline fallback pages are served.
- **`event.request.destination`** says what the request is for: `'document'`, `'script'`, `'style'`, `'image'`, `'font'` or `''` for `fetch()` calls. It lets you choose a strategy per resource type.
- **`event.clientId`** and **`event.resultingClientId`** identify the page making the request and, for navigations, the page that will be created.
- **`event.preloadResponse`** is a promise for the navigation preload response, explained below.

### Bodies can be read once

`Request` and `Response` bodies are streams: once read, they are gone. A worker that caches a response and also returns it to the page needs two copies, made with **`clone()`** before either is read. The rule is easy to observe in Node 22, whose `Response` follows the same Fetch standard:

```js title="body-once.js"
async function main() {
  const res = new Response('{"items":[1,2,3]}', {
    headers: { 'Content-Type': 'application/json' },
  });
  const copy = res.clone(); // clone BEFORE anything reads the body
  console.log(await res.json());
  console.log(await copy.text());
  try {
    await res.text();
  } catch (err) {
    console.log(err.name + ':', err.message);
  }
  console.log('bodyUsed:', res.bodyUsed, copy.bodyUsed);
}
main();
```

```output
{ items: [ 1, 2, 3 ] }
{"items":[1,2,3]}
TypeError: Body is unusable: Body has already been read
bodyUsed: true true
```

Every engine throws a `TypeError` on the second read; the exact message varies by browser. The same applies to request bodies: a worker that inspects a POST body must clone the request before reading it if it still wants to send the original to the network.

### Navigation preload

When a worker is stopped and a navigation arrives, the browser must first start the worker (often tens of milliseconds, more on slow devices) before the HTML request can even begin. For pages that go to the network anyway, that startup delay is pure loss. **Navigation preload** lets the browser start the navigation request in parallel with booting the worker:

```js title="sw.js"
self.addEventListener('activate', (event) => {
  event.waitUntil(self.registration.navigationPreload?.enable());
});

self.addEventListener('fetch', (event) => {
  if (event.request.mode !== 'navigate') return;
  event.respondWith((async () => {
    const preloaded = await event.preloadResponse; // undefined if not enabled
    if (preloaded) return preloaded;
    try {
      return await fetch(event.request);
    } catch {
      return caches.match('/offline.html');
    }
  })());
});
```

The optional chaining guards browsers without the feature. Navigation preload is supported in Chromium, Firefox (since 99) and Safari (since 15.4).

## Cache API with Service Workers {#b3-sw-cache-api}

The **Cache API** is a storage system for pairs of `Request` and `Response` objects, controlled entirely by your code. It is what a service worker uses to keep copies of files and answer requests without the network. It is available as the global `caches` in service workers and in pages alike, but it is in service workers that it becomes powerful, because there it can answer requests.

Its full design — how it differs from the HTTP cache and the standard caching strategies (cache-first, network-first, stale-while-revalidate, cache-only, network-only) — is taught in [[b3-service-worker-cache]]. This section covers the operations and the rules you meet when using it from the lifecycle events above.

### The pieces

`caches` is a `CacheStorage`: a collection of named caches for the origin.

| Call | Does |
|---|---|
| `caches.open(name)` | Opens (creating if needed) the cache called `name`, resolving to a `Cache` |
| `caches.match(request)` | Searches every cache, in creation order, and resolves to the first matching `Response` or `undefined` |
| `caches.keys()` | Resolves to the list of cache names |
| `caches.delete(name)` | Deletes a whole cache |
| `cache.add(url)` / `cache.addAll(urls)` | Fetches and stores; rejects on any non-OK response |
| `cache.put(request, response)` | Stores a response you already have, whatever its status |
| `cache.match(request, options)` | Finds a stored response |
| `cache.delete(request)` / `cache.keys()` | Removes one entry / lists stored requests |

Matching is by URL and method, and by default it honours the `Vary` header of the stored response. Three options relax it: `ignoreSearch` ignores the query string (useful when `/?utm_source=x` should match `/`), `ignoreMethod` lets a non-GET request match, and `ignoreVary` skips the `Vary` check.

### A runtime-caching handler

Combining the events, a common pattern for images is "use the cache, otherwise fetch and remember":

```js title="sw.js"
const IMAGES = 'images-v1';

self.addEventListener('fetch', (event) => {
  if (event.request.destination !== 'image') return;
  event.respondWith((async () => {
    const cache = await caches.open(IMAGES);
    const cached = await cache.match(event.request);
    if (cached) return cached;
    const response = await fetch(event.request);
    if (response.ok) {
      // put() consumes the body, so store a clone and return the original
      event.waitUntil(cache.put(event.request, response.clone()));
    }
    return response;
  })());
});
```

Notice the `event.waitUntil` around `put`: `fetch` events support `waitUntil` too, so the response can be returned to the page immediately while the worker stays alive until the write finishes. The `response.ok` check keeps error pages out of the cache — `put` would happily store a 500.

### Rules that cause bugs

- **Only GET can be stored.** `cache.put` with a POST request throws a `TypeError`. Requests with side effects are not cacheable by nature.
- **Nothing expires automatically.** Unlike the HTTP cache, the Cache API ignores `Cache-Control` and `Expires`. An entry stays until your code deletes it or the browser evicts the whole origin's storage. Every cache you create needs a deletion plan: versioned names cleaned in `activate`, and entry limits for runtime caches.
- **Storage is limited and evictable.** Cache API data counts against the origin's storage quota, shared with IndexedDB. `navigator.storage.estimate()` reports usage and quota. Under storage pressure the browser may evict an origin's data entirely unless it was granted persistent storage (`navigator.storage.persist()`). Safari may also delete script-writable storage for sites the user has not interacted with for seven days.
- **Opaque responses are expensive.** Because an opaque response's real size cannot be revealed, Chromium counts each one against the quota with a large padding (several megabytes). Caching hundreds of cross-origin images without CORS can exhaust the quota. Request them with CORS (`crossorigin` attribute) where the server allows it.

## Service Worker Scope {#b3-sw-scope}

The **scope** of a service worker registration is a URL prefix: the registration controls every page whose URL starts with that prefix, on the same origin, and only those. Scope is how one origin can have several independent service workers — one for `/app/`, another for `/docs/` — and how a site keeps a worker from controlling pages it was not written for.

### Default and maximum scope

By default the scope is the **directory containing the script**. `register('/sw.js')` gets scope `/`; `register('/app/sw.js')` gets `/app/`. You can narrow it:

```js title="main.js (runs in the page)"
navigator.serviceWorker.register('/app/sw.js', { scope: '/app/cart/' });
```

You cannot, by default, widen it. `register('/app/sw.js', { scope: '/' })` is rejected with a `SecurityError`, because the script's location sets the **maximum scope**. The reason is security: a site may let users upload files under `/uploads/`, and if a script there could claim scope `/`, any user could take over the whole site. A server that genuinely wants a script in a subdirectory to control more can send the response header `Service-Worker-Allowed: /` with the script, which raises the maximum.

This is why `sw.js` usually lives at the site root. Bundlers that emit everything under `/assets/` need either an exception for the worker file or the header.

### Matching is a string prefix

Scope matching is a plain prefix test on the URL, not a path-segment test, and when several registrations match, the one with the **longest** scope wins. The model below applies those two rules:

```js title="scope-match.js"
// Which registration controls a page? Longest matching scope wins.
const scopes = [
  'https://shop.example/',
  'https://shop.example/app/',
  'https://shop.example/admin',
];

function controllingScope(pageUrl) {
  const matches = scopes.filter((s) => pageUrl.startsWith(s));
  if (matches.length === 0) return null;
  return matches.reduce((a, b) => (b.length > a.length ? b : a));
}

for (const page of [
  'https://shop.example/',
  'https://shop.example/app/cart',
  'https://shop.example/app',
  'https://shop.example/admin/users',
  'https://shop.example/administrator',
  'https://other.example/app/',
]) {
  console.log(page.padEnd(38), '->', controllingScope(page));
}
```

```output
https://shop.example/                  -> https://shop.example/
https://shop.example/app/cart          -> https://shop.example/app/
https://shop.example/app               -> https://shop.example/
https://shop.example/admin/users       -> https://shop.example/admin
https://shop.example/administrator     -> https://shop.example/admin
https://other.example/app/             -> null
```

Two lines deserve attention. `/app` (no trailing slash) is *not* inside scope `/app/`, so it falls back to the root worker. And a scope written without a trailing slash, `/admin`, also captures `/administrator` — almost never what was intended. Write scopes with a trailing slash. The last line shows that scope never crosses origins.

### Scope controls pages, not requests

A common misunderstanding is that scope filters which *requests* the worker sees. It does not. Scope decides which **pages** (clients) the worker controls; once it controls a page, it sees *all* of that page's requests, including ones to URLs outside the scope and to other origins. A worker with scope `/app/` that controls `/app/index.html` receives the `fetch` event for `/assets/logo.png` and for `https://cdn.example/lib.js`. Conversely, a request for `/app/data.json` made by a page at `/blog/` goes to `/blog/`'s worker, if any, not to `/app/`'s.

You can inspect registrations from a page with `navigator.serviceWorker.getRegistrations()` and remove one with `registration.unregister()`; the change takes effect for pages after they next load.

## How it works internally

Putting the pieces together, a navigation to a controlled page goes like this:

```mermaid title="A navigation through a service worker"
sequenceDiagram
    participant Page as Browser tab
    participant B as Browser
    participant SW as Service worker
    participant C as Cache API
    participant N as Network
    Page->>B: navigate to /app/inbox
    B->>B: find registration with longest matching scope
    B->>SW: start worker if stopped, dispatch fetch event
    SW->>C: caches.match(request)
    C-->>SW: cached response or undefined
    SW->>N: fetch(request) if needed
    N-->>SW: response
    SW-->>B: respondWith(response)
    B-->>Page: render the response
    B->>N: update check for sw.js (byte comparison)
```

The browser keeps a **registration map** per origin: scope URL → registration. On navigation it finds the matching registration, and if that registration has an active worker, the new page becomes one of its **clients** and that worker its controller for life (unless `claim` or unregistration changes it). Each request from the page then becomes a `fetch` event, queued to the worker's event loop. The worker thread is a normal event loop with tasks and microtasks, like any page ([[b3-browser-event-loop]]); it is simply allowed to be stopped between events.

Events are dispatched to an active worker with an internal "extend lifetime" counter: each `waitUntil` or pending `respondWith` promise keeps the worker alive, within browser-imposed limits (an event that runs for minutes will be cut off). When nothing is pending and the idle timeout passes, the thread is terminated and its memory freed. That is why service workers cost almost nothing when idle, and why global variables cannot be trusted.

## In real systems

Most production sites do not hand-write all of this. **Workbox**, Google's library, generates the precache list from build output with content hashes, provides routing and the standard strategies, expires runtime caches by age or count, and handles the update banner pattern. Framework plugins (for Vite, Next.js and Angular) wrap it. Understanding the raw lifecycle is still necessary: almost every service worker bug in the wild is a lifecycle bug — a site stuck on an old version, an update that never activates, a broken precache that silently fails install.

Common real uses are: instant repeat loads for apps by serving the app shell from cache (Twitter Lite, Starbucks and many PWAs did this publicly); offline reading in news and documentation sites; push notifications for messaging and email apps; and fallback pages ("You are offline") for any site. Some sites use a service worker only for push, with no `fetch` handler, which keeps it from affecting page loads at all — a worker with no `fetch` listener is skipped for request routing.

Debugging happens in the browser's DevTools: in Chromium, the Application → Service workers panel shows each registration's active and waiting versions, and offers "Update on reload", "Bypass for network" and "Unregister". Turning on "Update on reload" while developing avoids most of the waiting-state confusion.

## Trade-offs and alternatives

A service worker gives you full control of the network layer, which is both its value and its cost. You gain offline support, faster repeat visits, and background capabilities a page alone cannot have. You also take on responsibility for cache correctness forever: a bug in a `fetch` handler can break the whole site, and the broken code persists on users' devices until a fixed version installs. Debugging is harder because behaviour depends on which version is installed on which device.

If your goal is only faster repeat loads of static assets, **HTTP caching** with content-hashed file names and long `max-age` ([[b3-http-caching]], [[b3-cache-busting]]) achieves most of it with no code and no lifecycle. If you need off-main-thread computation, a **Web Worker** is the right tool; a service worker should not do heavy computation because it is shared by every tab and may be stopped. Reach for a service worker when you need behaviour without the network (offline), behaviour without an open page (push, background sync), or programmable control over responses.

## Common mistakes

- **Expecting control on the first visit.** The registering page is not controlled until reload unless the worker calls `clients.claim()`. Tests that check `controller` right after `register` will see `null`.
- **"I deployed but users still have the old version."** The new worker is waiting. Either all tabs must close, or you need an update flow with `skipWaiting`. Check DevTools for a waiting version.
- **Calling `respondWith` or `waitUntil` after an `await`.** Both must be called synchronously in the handler; otherwise the browser has already moved on and the call throws.
- **Using `skipWaiting` together with deleting old caches without thinking.** Old pages lose files they still need. Either keep `skipWaiting` for compatible changes, or reload pages when the controller changes.
- **Putting the version in the worker's file name.** The registration keeps checking the old URL, which is now cached forever, so it never finds the new file. Keep `/sw.js` stable and change its contents.
- **Storing state in global variables.** The worker restarts often; anything kept in memory vanishes. Use IndexedDB.
- **Caching non-OK responses or authenticated data blindly.** A cached 500 or another user's data served to the next person who signs in on that device is worse than no cache. Check `response.ok` and keep per-user data out of shared caches, clearing it on sign-out.

## Interview perspective

**"Walk me through the service worker lifecycle."** Strong answers describe registration, `install` (precaching with `waitUntil`, failure makes the worker redundant), the waiting state and *why* it exists (no mixing of versions), `activate` (cache cleanup), and then control through `fetch`. Mention that the first page is not controlled until reload or `clients.claim()`.

**"A user reports they keep seeing an old version of the site. What could cause it?"** Waiting worker not activating; a cache-first strategy on HTML with no update path; `sw.js` itself cached by HTTP in an old browser; or a precache that fails install because one URL 404s, so the new version is discarded every time. The interviewer wants a systematic check of each layer.

**"What does `skipWaiting` do, and why not always use it?"** It activates the new worker without waiting for old clients; the risk is old pages being served by new worker logic. The good answer describes the prompt-and-reload pattern.

**"Can a service worker at `/js/sw.js` control `/`?"** Not by default; maximum scope is the script's directory, unless the server sends `Service-Worker-Allowed`.

**Follow-up: how is a service worker different from a Web Worker?** Lifetime (registration versus page), audience (many pages versus one), and network interception.

## Practice

1. Register a worker on a page served from `localhost` that logs every `fetch` event's `request.url` and `request.destination`. Load the page twice and explain why the first load logs nothing.
2. Add an `install` handler that precaches three files, and deliberately misspell one. Observe in DevTools what happens to the new version, then fix it.
3. Change `sw.js` with one tab open and watch the new version wait. Close and reopen the tab, then repeat with `skipWaiting()`. Write down what happened to `controllerchange` each time.
4. Build the "new version available" banner from this lesson, including the guard against the first-install reload.
5. Register workers at scopes `/` and `/docs/`, then predict which worker controls `/docs`, `/docs/intro` and `/documents`. Check your prediction with `navigator.serviceWorker.controller.scriptURL`.

```quiz
Q: A user visits your site for the first time. The page registers `/sw.js`, which installs and activates without calling `clients.claim()`. What is `navigator.serviceWorker.controller` on that page afterwards?
- [ ] The new service worker, as soon as it is activated
- [x] `null`, until the user navigates or reloads
- [ ] The service worker, but only for requests made after activation
- [ ] It throws, because the page is not a secure context
> A page keeps the controller it had when it loaded, and this page loaded before any worker existed. Activation makes the worker control *future* page loads. Only `clients.claim()` changes the controller of an already-open page. The secure-context option is wrong because registration would have failed, not succeeded.
```

```quiz
Q: You deploy a new `sw.js`. A user has exactly one tab of your app open and presses reload. The new worker has installed. Is it active after the reload?
- [ ] Yes, a reload always activates the newest worker
- [x] No, the reload overlaps the old and new page, so the old worker always has a client
- [ ] Yes, but only if the HTML is served from the network
- [ ] No, workers only update every 24 hours
> During a reload the browser fetches the new page before unloading the old one, so the count of clients using the old worker never reaches zero. The tab must be closed, or the worker must call `skipWaiting()`. The 24-hour figure applies to update checks triggered by events like push, not to activation.
```

```quiz
Q: Why does this handler fail to serve cached responses? `self.addEventListener('fetch', async (e) => { const r = await caches.match(e.request); e.respondWith(r || fetch(e.request)); });`
- [ ] `caches.match` cannot be awaited inside a service worker
- [ ] `respondWith` needs a promise, not a `Response`
- [x] `respondWith` is called after an `await`, when the event has already been dispatched
- [ ] The handler must not be an `async` function
> `respondWith` must be called synchronously during dispatch. After the `await`, the browser has already sent the request to the network and the call throws `InvalidStateError`. `respondWith` accepts a `Response` or a promise for one, and an `async` handler is fine as long as `respondWith` is called before the first `await`.
```

```quiz
Q: A registration has scope `https://site.example/app/`. Which request does its worker receive as a `fetch` event?
- [ ] A request for `/app/data.json` made by a page at `/blog/post`
- [x] A request for `https://cdn.example/lib.js` made by the page `/app/index.html`
- [ ] The navigation to `https://site.example/app` (no trailing slash)
- [ ] A request the worker itself makes with `fetch('/app/config.json')`
> Scope selects which pages are controlled; a controlled page's requests all reach the worker, including cross-origin ones. The `/blog/` page is not controlled by this registration, `/app` without the slash does not start with `/app/`, and a worker's own `fetch` calls go to the network rather than back into its own handler.
```

## Quick revision {#quick-revision}

- Service worker: event-driven worker registered per origin and scope; no DOM; started per event and stopped when idle; secure context only (HTTPS or localhost).
- Registration holds `installing`, `waiting`, `active`; states: installing → installed → activating → activated, or redundant.
- First visit: installs and activates immediately, but the registering page is uncontrolled until reload or `clients.claim()`.
- `install`: precache with `event.waitUntil(cache.addAll(...))`; any failure makes the new version redundant; `addAll` is all-or-nothing.
- `activate`: delete old versioned caches and migrate data; functional events wait until it finishes; `clients.claim()` takes open pages.
- Update check: navigation, push/sync after 24h, `registration.update()`; byte comparison including `importScripts`; main script bypasses HTTP cache by default (`updateViaCache: 'imports'`).
- New versions wait until no client uses the old one; reloading one tab is not enough. `skipWaiting()` forces activation but risks version mixing; prompt then reload on `controllerchange` is the safe pattern.
- `fetch`: call `event.respondWith` synchronously; not calling it means default network; worker's own `fetch` is not intercepted; hard reload bypasses it.
- Bodies read once: `clone()` before caching and returning.
- Cache API: named caches of Request → Response; no automatic expiry; GET only for `put`; quota shared with IndexedDB; opaque responses padded.
- Scope: default and maximum = script directory; widen with `Service-Worker-Allowed`; prefix match, longest wins; controls pages, not requests.

## Key takeaways {#key-takeaways}

- A service worker is a programmable proxy between your pages and the network that the browser runs on demand, even when no page is open.
- Its lifecycle exists so that two versions of your code never serve the same page at once; most surprises (no control on first visit, updates that wait) follow from that rule.
- `waitUntil` and `respondWith` are how you tell the browser about asynchronous work, and both must be called synchronously inside the handler.
- The Cache API is yours to manage: version cache names, delete old ones in `activate`, and never assume anything expires by itself.
- Scope decides which pages a worker controls, is limited to the script's directory by default, and matches by string prefix.
- Ship updates deliberately: keep `sw.js` at a stable URL, and choose between waiting, `skipWaiting` and prompt-then-reload based on whether old pages can survive new worker code.
