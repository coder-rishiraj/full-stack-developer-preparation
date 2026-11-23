---
summary: Browsers hide, throttle, freeze and sometimes discard pages to save battery and memory, and they rarely ask first. The Page Lifecycle API describes those states and the events that announce them. You will learn which events are reliable, what to do in each, and why `unload` is the wrong place for your last-chance code.
difficulty: intermediate
minutes: 40
objectives:
  - Name the lifecycle states (active, passive, hidden, frozen, terminated, discarded) and the event for each transition
  - Use document.visibilityState and visibilitychange to pause work and save state
  - Explain why visibilitychange to hidden is the last event you can rely on, especially on mobile
  - Handle freeze and resume in Chromium and detect discarded tabs with document.wasDiscarded
  - Choose between visibilitychange, pagehide, beforeunload and unload for a given job
---

## Introduction

On a desktop, a user might have forty tabs open. On a phone, they switch to a chat app in the middle of
filling in your form and come back an hour later. Running every one of those pages at full speed would drain
the battery and exhaust memory, so browsers and operating systems intervene: background tabs get their
timers slowed down, some are **frozen** so their JavaScript stops entirely, and under memory pressure some
are **discarded** — the page is thrown away and silently reloaded when the user returns.

If your app does not know this, things go wrong in ways that are hard to reproduce: analytics that never
send, a chat that misses messages after waking up, a form whose half-typed contents vanish. The **Page
Lifecycle API** is the set of states and events that let a page notice these transitions and react. Part
of it is standard everywhere (`visibilitychange`, `pagehide`, `pageshow`); part is Chromium-only (`freeze`,
`resume`, `document.wasDiscarded`).

## Before you start

- **Event loop and task queues** — what it means for timers and callbacks to stop running. See
  [[b3-browser-event-loop]].
- **beforeunload and unload** — the older page-exit events. See [[b3-beforeunload-unload]].
- **The back/forward cache** — pages that are kept alive after you leave. See [[b3-bfcache]].

## The intuition

Think of a page as an employee. **Active**: at the desk and being spoken to. **Passive**: at the desk but
someone else has the meeting room. **Hidden**: gone home — still reachable, but should stop expensive work.
**Frozen**: asleep — nothing they were working on progresses. **Terminated**: resigned, with a chance to
hand over notes. **Discarded**: let go without notice. The handover notes must have been written *before*
the employee went home, because there may be no chance later.

## The states and their events

| State | Meaning | Visible? | JavaScript runs? |
|---|---|---|---|
| **active** | Visible and has input focus | Yes | Yes |
| **passive** | Visible but not focused (e.g. another window has focus) | Yes | Yes |
| **hidden** | Not visible: background tab, minimised, screen off, another app in front | No | Yes, throttled |
| **frozen** | Browser has suspended its freezable tasks | No | No |
| **terminated** | Being unloaded; the browser will release it | No | Only exit handlers |
| **discarded** | Unloaded by the browser to save resources | No | No — the page no longer exists |

Each transition is announced by an event, except one. The model below lists them and walks three
everyday scenarios; it runs in Node because it is only a table lookup:

```js title="lifecycle-model.js"
// The Page Lifecycle states and the event fired on each transition (Chromium model).
const transitions = {
  'active>passive': 'blur',
  'passive>active': 'focus',
  'passive>hidden': 'visibilitychange (hidden)',
  'hidden>passive': 'visibilitychange (visible)',
  'hidden>frozen': 'freeze',
  'frozen>hidden': 'resume',
  'hidden>terminated': 'pagehide',
  'frozen>discarded': '(no event)',
};

function walk(name, states) {
  console.log(name);
  for (let i = 1; i < states.length; i++) {
    const key = `${states[i - 1]}>${states[i]}`;
    const event = transitions[key];
    if (!event) throw new Error(`impossible transition ${key}`);
    console.log(`  ${states[i - 1].padEnd(7)} -> ${states[i].padEnd(10)} ${event}`);
  }
}

walk('Switch tab away and back:', ['active', 'passive', 'hidden', 'passive', 'active']);
walk('Background tab frozen, then discarded:', ['active', 'passive', 'hidden', 'frozen', 'discarded']);
walk('Close the tab:', ['active', 'passive', 'hidden', 'terminated']);
```

```output
Switch tab away and back:
  active  -> passive    blur
  passive -> hidden     visibilitychange (hidden)
  hidden  -> passive    visibilitychange (visible)
  passive -> active     focus
Background tab frozen, then discarded:
  active  -> passive    blur
  passive -> hidden     visibilitychange (hidden)
  hidden  -> frozen     freeze
  frozen  -> discarded  (no event)
Close the tab:
  active  -> passive    blur
  passive -> hidden     visibilitychange (hidden)
  hidden  -> terminated pagehide
```

The second scenario is the important one. A frozen page runs no code, so when the browser discards it
there is nobody to tell. The last moment the page was guaranteed to run was the `visibilitychange` to
`hidden`. That leads to the central rule of this lesson:

> [!IMPORTANT] Save on hidden
> Treat `visibilitychange` with `document.visibilityState === 'hidden'` as possibly the last event your page
> will ever receive. Persist unsaved state and send pending analytics there.

The model is a simplification. Real browsers may skip `blur` when a tab is closed directly, and on mobile
the operating system can kill a hidden browser process outright, which is the same as a discard from the
page's point of view. Only the hidden transition is reliable across browsers and platforms.

## Page Visibility (document.visibilityState) {#b3-page-visibility}

The **Page Visibility API** tells a page whether it can currently be seen. It has three parts, all on
`document`:

- `document.visibilityState` — the string `'visible'` or `'hidden'`. (An old third value, `'prerender'`,
  has been removed from the specification.)
- `document.hidden` — a boolean equal to `visibilityState === 'hidden'`, kept for compatibility.
- the `visibilitychange` event, fired on `document` whenever the value changes.

A page is **hidden** when it is in a background tab, when the browser window is minimised, when the device
screen turns off or locks, and on mobile when the user switches to another app or to the tab overview. It
is also hidden when the user navigates away or closes the tab: `visibilitychange` to `hidden` fires before
`pagehide` in that case in current browsers. A page in a visible window that is merely covered by other
windows is generally still `'visible'`.

### What to do with it

The visible-to-hidden transition is when to **stop work nobody can see** and **save what matters**. The
hidden-to-visible transition is when to **resume and refresh**:

```js title="visibility.js"
let pollTimer;

function startPolling() {
  pollTimer = setInterval(refreshInbox, 30_000);
  refreshInbox(); // catch up immediately on return
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') {
    clearInterval(pollTimer);
    video.pause();
    localStorage.setItem('draft', editor.value);
    navigator.sendBeacon('/analytics', JSON.stringify(pendingEvents.splice(0)));
  } else {
    startPolling();
  }
});

startPolling();
```

This needs a page and the app's own `refreshInbox`, `video`, `editor` and `pendingEvents`, so it is not run
here. Each line has a reason. Polling while hidden wastes battery and server capacity, and the browser
would throttle it anyway. The video should not keep playing sound the user cannot see the source of
(though many apps intentionally let audio continue). The draft is written synchronously to
`localStorage` because there may be no later chance. Analytics use `navigator.sendBeacon`, which hands the
request to the browser to deliver even if the page dies a moment later; `fetch(url, { keepalive: true })`
offers the same guarantee with more control.

### What the browser does to hidden pages anyway

Even if you do nothing, browsers reduce the work of hidden pages:

- `requestAnimationFrame` callbacks stop running, because no frames are produced.
- Timers are **throttled**. Chromium limits most timers in background tabs to running at most once per
  second, and after a page has been hidden for several minutes it can align chained timers to once per
  minute ("intensive throttling"). Other browsers have comparable policies. Exact numbers vary by version.
- Pages playing audio or holding certain connections are often exempted from the strongest throttling.

This is why a countdown built from `setInterval(tick, 1000)` and a counter drifts in background tabs. Compute
remaining time from `Date.now()` or `performance.now()` on each tick, and recompute on `visibilitychange`
to `visible`.

> [!MISTAKE] Using `blur` and `focus` for visibility
> `blur` fires when focus moves to another window or to the address bar, while the page is still visible.
> Use `visibilitychange` for "can the user see this?" and focus events only for "is the user typing here?"

## freeze / resume Events {#b3-freeze-resume}

The **`freeze` event** fires on `document` when the browser is about to put the page into the **frozen**
state, and **`resume`** fires when it leaves that state. They exist only in Chromium-based browsers (Chrome
68 and later, Edge, Opera, Samsung Internet); Firefox and Safari do not fire them, so code that depends on
them must also work without them.

### What freezing means

A frozen page is not destroyed: its DOM and JavaScript heap stay in memory. The browser simply stops running
its **freezable tasks** — timers, network callbacks, most event handlers. Pending `setTimeout` callbacks wait;
a `fetch` that completes while frozen has its promise settled only after resume. Nothing in the page
progresses.

Chromium freezes pages in two situations:

1. **Background tabs**, when its resource-saving policies decide to. Which tabs qualify depends on the
   version and settings (for example energy-saving modes) and on what the page is doing — pages playing
   audio or using certain real-time APIs are usually left alone. Treat freezing as something that can
   happen to any hidden page.
2. **Entering the back/forward cache.** When the user navigates away and the page is cached, Chromium fires
   `pagehide` (with `persisted` true) and then `freeze`. On Back it fires `resume` and then `pageshow`
   (with `persisted` true). See [[b3-bfcache]].

### What to do in each handler

Handlers must be **fast and synchronous**: the browser is about to stop running your code, so any `await`
inside `freeze` will not complete until after resume.

```js title="freeze-resume.js"
document.addEventListener('freeze', () => {
  // Nothing async will finish before the page is frozen.
  sessionStorage.setItem('ui-state', JSON.stringify(captureUiState()));
  socket.close(1000, 'page frozen'); // the server would time it out anyway
  db.close(); // an open IndexedDB connection can block other tabs' upgrades
});

document.addEventListener('resume', () => {
  socket = connect(); // reopen what freeze closed
  db = openDatabase();
  refreshStaleData(); // time passed: assume everything is out of date
});
```

This needs Chromium and the app's own helpers, so it is not run here. The pattern is "release on freeze,
reacquire on resume". A WebSocket left open while frozen will look dead to the server, which will close it;
better to close it cleanly. An open IndexedDB connection held by a frozen page can block another tab from
upgrading the database schema. And on resume, an unknown amount of time has passed, so cached data should be
refreshed.

Because these events are Chromium-only, the same work should already happen on `visibilitychange` to
`hidden`: every frozen page was hidden first. `freeze` is the place for things that are costly to tear down
on every tab switch, such as connections, that you only want to release when the page truly stops.

### Discarded pages

A frozen page may later be **discarded** to free memory. No event fires — the page is not running. When the
user returns to the tab, the browser loads the URL again from scratch. In Chromium the new document can detect
this:

```js title="was-discarded.js"
if (document.wasDiscarded) {
  // The tab was reloaded by the browser, not by the user.
  restoreUiState(JSON.parse(sessionStorage.getItem('ui-state') ?? 'null'));
}
```

`sessionStorage` survives a discard because it belongs to the tab, not the document — which is exactly why
the previous handlers saved to it. `document.wasDiscarded` is `undefined` in browsers that do not support
it, so the check is safely false there.

## Exit events: which one to use

| Event | Fires when | Reliable on mobile? | Blocks bfcache? | Use it for |
|---|---|---|---|---|
| `visibilitychange` (hidden) | Tab hidden, app switched, navigating away | Yes | No | Saving state, final analytics |
| `pagehide` | Document is being navigated away from or closed | Mostly | No | Cleanup when actually leaving; `event.persisted` says if cached |
| `beforeunload` | Before navigation/close, can prompt | No | Can, in some browsers | Only the "unsaved changes" prompt, added while there are unsaved changes |
| `unload` | Document being destroyed | No | Yes (Chromium, Firefox) | Nothing — avoid |

`unload` is the trap. It does not fire when a mobile OS kills a backgrounded browser, it does not fire when
a page enters the back/forward cache, and its mere presence makes pages ineligible for that cache in
Chromium and Firefox. Chrome is phasing out support for it. Code that used `unload` belongs in `pagehide` or
`visibilitychange`.

## In real systems

Analytics libraries such as Google's `web-vitals` report their final values on `visibilitychange` to
`hidden`, because Cumulative Layout Shift and Interaction to Next Paint are only final when the user leaves.
Document editors autosave on hide. Chat and trading apps reconnect and resync on `visible`/`resume` instead
of trusting a socket that may have been frozen for an hour. Media sites pause muted autoplaying video when
hidden.

## Common mistakes

- **Relying on `unload` or `beforeunload` for analytics.** Neither fires reliably on mobile. Use
  `visibilitychange` plus `sendBeacon`.
- **Async work in `freeze` or the hidden handler.** `await fetch(...)` may never complete. Use synchronous
  storage and `sendBeacon`/`keepalive`.
- **Assuming time stood still.** After resume or returning visible, timers fire late and data is stale.
- **Depending on `freeze` cross-browser.** It is Chromium-only; put essential saving on hidden.
- **Confusing hidden with blurred.** A blurred page is still visible.

## Interview perspective

**"How do you make sure analytics are sent when the user leaves?"** Listen for `visibilitychange` to
`hidden` (and `pagehide` as a backup), send with `navigator.sendBeacon` or `fetch` with `keepalive`, and
explain why `unload` fails on mobile and blocks the bfcache.

**"What is a frozen page?"** Still in memory, no tasks running; happens to background tabs in Chromium and
to bfcache entries. Release connections on `freeze`, reacquire on `resume`, and note that the events are
Chromium-only.

```quiz
Q: Which event is the most reliable last chance to save state on a mobile browser?
- [ ] `unload`
- [ ] `beforeunload`
- [x] `visibilitychange` when `document.visibilityState` becomes `'hidden'`
- [ ] `freeze`
> When the user switches apps, the page becomes hidden; afterwards the OS may kill the browser with no
> further events. `unload`/`beforeunload` do not fire in that case, and `freeze` exists only in Chromium
> and may never be reached before a kill.
```

```quiz
Q: A page in Chromium is frozen with a `setTimeout` pending. What happens to the callback?
- [ ] It is cancelled
- [ ] It runs immediately before the page freezes
- [x] It waits and runs after the page is resumed
- [ ] It runs on schedule because timers are not freezable
> Freezing suspends freezable task queues, timers included, without destroying them. The callback runs
> once the page resumes, possibly long after its scheduled time.
```

```quiz
Q: Why should state saved for a discarded tab go to `sessionStorage` rather than a JavaScript variable?
- [ ] Variables are cleared on every `visibilitychange`
- [x] A discard destroys the document and its heap, but `sessionStorage` belongs to the tab and survives the reload
- [ ] `sessionStorage` writes are asynchronous and therefore faster
- [ ] Discarded pages keep their heap but lose the DOM
> Discarding throws the whole page away; returning reloads the URL into a fresh document. Per-tab
> sessionStorage outlives that, and `document.wasDiscarded` tells the new document to read it back.
```

## Practice

1. Add a scenario to `lifecycle-model.js` for "navigate away into the bfcache, then Back", using states
   `hidden`, `frozen`, `hidden`, and print `pagehide`/`pageshow` alongside `freeze`/`resume`.
2. Write a countdown timer that stays correct after the tab is hidden for five minutes.
3. Audit a codebase for `unload` listeners and rewrite each one using the table above.

## Quick revision {#quick-revision}

- States: active, passive, hidden, frozen, terminated, discarded.
- `visibilitychange` (hidden) is the last reliable event; save and send analytics there.
- `document.visibilityState` is `'visible'` or `'hidden'`; `document.hidden` mirrors it.
- Hidden pages: no `requestAnimationFrame`, throttled timers (Chromium: about 1/s, longer after minutes).
- `freeze`/`resume` are Chromium-only; frozen pages keep memory but run no tasks; handlers must be
  synchronous.
- Entering bfcache in Chromium: `pagehide` (persisted) then `freeze`; returning: `resume` then `pageshow`.
- Discard fires no event; `document.wasDiscarded` (Chromium) is true on the reload; use sessionStorage.
- Avoid `unload`; use `beforeunload` only for unsaved-changes prompts.

## Key takeaways {#key-takeaways}

- Browsers hide, throttle, freeze and discard pages without asking; the lifecycle events are your only
  notice.
- Do essential saving on hidden, because a hidden page may never run again.
- Release connections on `freeze` and refresh everything on `resume` or return to visible.
- `unload` is unreliable and blocks the back/forward cache; use `pagehide` and `visibilitychange`.
