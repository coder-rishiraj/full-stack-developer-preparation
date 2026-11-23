---
summary: A page goes through a fixed sequence of lifecycle events from the first byte to the moment the user leaves. You will learn what DOMContentLoaded, load, beforeunload, unload and their modern replacements actually wait for, the exact order they fire in, and which one to use for each job.
difficulty: intermediate
minutes: 45
objectives:
  - Trace document.readyState and the lifecycle events in order for a real page
  - Explain exactly what DOMContentLoaded and load wait for, and what they do not
  - Choose the right event for initialising UI, measuring resources and saving state on exit
  - Explain why unload is deprecated and replace it with pagehide and visibilitychange
  - Use beforeunload correctly to warn about unsaved changes without breaking the back/forward cache
---

## Introduction

Every page goes through the same life: the browser starts receiving HTML, builds the DOM, fetches images and other subresources, becomes fully loaded, lives for a while, and eventually the user navigates away, closes the tab or switches apps. At each milestone the browser fires an event, and code that hooks the wrong one is a classic source of bugs: a script that touches an element too early, a spinner that waits for a 4 MB image it does not need, analytics that never send because the event they rely on never fires on phones.

This lesson walks through the lifecycle in order. The three nested concepts are the events engineers use most: [[b3-domcontentloaded|DOMContentLoaded]], the [[b3-load-event|load event]] and the exit pair [[b3-beforeunload-unload|beforeunload and unload]].

## Before you start

- **HTML parsing** — the DOM is built incrementally. See [[b3-html-parsing]].
- **Script loading** — how `defer`, `async` and modules are timed. See [[b3-script-loading]].
- **DOM events** — `addEventListener` and event objects. See [[b3-dom-events]].
- **The event loop** — events are dispatched as tasks. See [[b3-browser-event-loop]].

## The intuition

Think of moving into a new flat. **DOMContentLoaded** is the moment the walls and furniture are in place: you can walk around and use the rooms, even though some boxes of pictures are still in the van. **load** is the moment the last box is unpacked. **beforeunload** is a friend asking "are you sure you want to leave? You have not finished packing." **pagehide** and **visibilitychange** are the moment you actually walk out of the door. `unload` used to be that moment too, but on modern devices people often "leave" by locking their phone, and nobody rings the `unload` bell then.

## The timeline

`document.readyState` tracks the first half of the life:

| `readyState` | Meaning |
|---|---|
| `"loading"` | The parser is still reading HTML |
| `"interactive"` | Parsing is finished; deferred and module scripts run now, then `DOMContentLoaded` fires |
| `"complete"` | All subresources have finished; `load` fires right after |

Each change fires a `readystatechange` event on `document`. The full order for a typical navigation is:

```mermaid title="Page lifecycle events in order"
flowchart TD
  A["readyState = loading; parser runs; classic and async scripts may run"] --> B["Parsing finished: readyState = interactive"]
  B --> C["defer and module scripts run in order"]
  C --> D["DOMContentLoaded on document"]
  D --> E["Remaining images, iframes, async scripts finish"]
  E --> F["readyState = complete"]
  F --> G["load on window"]
  G --> H["pageshow on window"]
  H --> I["...user leaves: beforeunload, pagehide, visibilitychange, unload"]
```

Here is a test page that logs each step. It needs a browser; the expected order below follows the HTML standard's "the end" steps and was not run for this lesson.

```html title="lifecycle.html"
<!DOCTYPE html>
<script>
  const log = (m) => console.log(`${m} (readyState=${document.readyState})`);
  document.addEventListener('readystatechange', () => log('readystatechange'));
  document.addEventListener('DOMContentLoaded', () => log('DOMContentLoaded'));
  window.addEventListener('load', () => log('load'));
  window.addEventListener('pageshow', (e) => log(`pageshow persisted=${e.persisted}`));
</script>
<script defer src="data:text/javascript,console.log('defer script (readyState=' + document.readyState + ')')"></script>
<img src="/img/large-photo.jpg" alt="">
```

Expected console order: `readystatechange (readyState=interactive)`, the defer script logging `interactive`, `DOMContentLoaded (readyState=interactive)`, then once the image arrives `readystatechange (readyState=complete)`, `load (readyState=complete)`, `pageshow persisted=false (readyState=complete)`. Note that `readystatechange` to `interactive` fires *before* deferred scripts run, and that the data-URL defer script needs no network wait, which keeps the example deterministic apart from the image.

## DOMContentLoaded {#b3-domcontentloaded}

**`DOMContentLoaded`** is the event fired on `document` when the HTML has been completely parsed and all deferred and module scripts have run. It means "the DOM is built"; it does not mean images, iframes or late stylesheets have loaded. It bubbles, so a listener on `window` also receives it.

```js title="init.js"
document.addEventListener('DOMContentLoaded', () => {
  // Every element in the HTML now exists.
  document.querySelector('#menu-button').addEventListener('click', toggleMenu);
});
```

That fragment assumes a page with `#menu-button` and a `toggleMenu` function.

### What it waits for, precisely

- **Parsing of the whole document.** That includes waiting for any parser-blocking classic scripts, which in turn wait for earlier stylesheets. So CSS can delay `DOMContentLoaded` indirectly.
- **Defer scripts and non-async module scripts**, which run just before it. A slow `defer` bundle delays `DOMContentLoaded` by its full download and run time.

It does **not** wait for:

- `async` scripts — they may run before or after it.
- Images, video, iframes, fonts.
- Stylesheets, unless a script needed them (above).

### When to use it, and when not to

Use it when code that touches the DOM must run from a place where the DOM may not be ready — an inline or classic script in `<head>`, or an `async` script. If your code is already a `defer` or module script, you do not need it: those run after parsing anyway, and wrapping them adds nothing.

Do not add the listener too late. If a script runs after `DOMContentLoaded` has fired — for example, an async script that arrives late, or code loaded with `import()` — the listener never fires. The robust pattern checks the state first:

```js title="dom-ready.js"
function onDomReady(fn) {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', fn, { once: true });
  } else {
    fn(); // already parsed: "interactive" or "complete"
  }
}
```

This is essentially what jQuery's `$(fn)` did. In practice, using `defer` or modules for all DOM code makes the helper unnecessary.

### Measuring it

`performance.getEntriesByType('navigation')[0]` returns a `PerformanceNavigationTiming` entry with `domInteractive`, `domContentLoadedEventStart`, `domContentLoadedEventEnd` and `domComplete`, all in milliseconds relative to navigation start. The gap between `domContentLoadedEventStart` and `End` is the time your listeners took. A large `domInteractive` value means slow HTML delivery or parser-blocking scripts; a large gap between `domInteractive` and `domContentLoadedEventStart` means slow deferred scripts. See [[b3-performance-timing]].

## load Event {#b3-load-event}

The **`load` event** on `window` fires when the whole page has loaded: the document is parsed and every subresource the page depends on has finished — images, stylesheets, scripts (including async ones), iframes and their own subresources, and objects. At that point `document.readyState` is `"complete"`.

```js title="after-load.js"
window.addEventListener('load', () => {
  // Images have their natural sizes now, so measuring them is reliable.
  const hero = document.querySelector('img.hero');
  console.log(hero.naturalWidth, hero.naturalHeight);
});
```

### What counts, and what does not

Resources whose fetch started before `load` fires generally delay it, including images inserted by script during loading. Things that do not delay it include images with `loading="lazy"` that are outside the viewport (they have not been requested), fetches started with `fetch()` or `XMLHttpRequest`, and resources requested after `load` has fired. Web fonts are a grey area — they are requested only when text needs them, and engines differ on whether a pending font delays `load`; do not rely on it either way. Use `document.fonts.ready` for fonts.

Two related but distinct events often get confused with it:

- **Element `load` events.** Each `<img>`, `<script>`, `<link>` and `<iframe>` fires its own `load` (or `error`) when that resource finishes. These events **do not bubble** to `window`, so `window.onload` is not "any image loaded". Listen on the element, or use the capture phase.
- **`pageshow`.** Fires after `load` on a normal navigation, and *instead of* `load` when the page is restored from the back/forward cache (with `event.persisted === true`). Code that must run every time the page becomes visible from history should listen for `pageshow`. See [[b3-bfcache]].

### Why you rarely want to wait for load

`load` is late. On a page with a carousel of large images, it can come seconds after the content is visible and usable. Initialising UI there makes the page feel broken: buttons are visible but do nothing. Use `load` for work that genuinely needs everything — measuring final image sizes, starting low-priority prefetching, or loading non-essential third-party widgets after the important content. For performance measurement, the user-centric metrics [[b3-first-paint-timing|First Contentful Paint]] and [[b3-lcp|Largest Contentful Paint]] reflect experience far better than "load time".

As with `DOMContentLoaded`, a listener added after `load` has fired never runs, so check `document.readyState === 'complete'` first.

## beforeunload / unload {#b3-beforeunload-unload}

**`beforeunload`** fires on `window` when the page is about to be unloaded — the user clicks a link, closes the tab, reloads or types a new URL — and gives the page a chance to ask for confirmation. **`unload`** fires as the document is being torn down. The first is still useful in a narrow way; the second is unreliable and deprecated, and both have been replaced for most purposes by `pagehide` and `visibilitychange`.

### beforeunload: warning about unsaved changes

```js title="unsaved-guard.js"
function guard(event) {
  event.preventDefault();      // the standard way to request the dialog
  event.returnValue = true;    // older browsers need a truthy returnValue too
}

// Only listen while there is something to lose.
const form = document.querySelector('form');
form.addEventListener('input', () => {
  window.addEventListener('beforeunload', guard); // adding twice is a no-op
});
form.addEventListener('submit', () => {
  window.removeEventListener('beforeunload', guard);
});
```

That fragment needs a page with a form. Several rules shape how this behaves:

- **The text is not yours.** Browsers show their own generic message ("Leave site? Changes you made may not be saved"). Custom strings returned from the handler are ignored by Chrome, Firefox and Safari since 2016, because pages abused them to trap users.
- **User activation is required.** Browsers show the dialog only if the user has interacted with the page (clicked, typed). A page that was opened and immediately closed gets no prompt.
- **It is not guaranteed to fire.** On mobile, users often leave by switching apps; the browser may later discard the tab without firing `beforeunload`.
- **Add it only when needed.** A permanently attached `beforeunload` listener can stop the page from entering the back/forward cache in some browsers (notably Firefox), which slows down history navigation. Add it when the form becomes dirty and remove it after saving.

### unload: why it is deprecated

`unload` was traditionally used to send analytics or save state when a user left. It has three serious problems:

1. **It does not fire reliably on mobile.** When the user switches apps, the OS may later kill the background tab with no events at all.
2. **It blocks the back/forward cache.** A page with an `unload` listener cannot be frozen and restored instantly in Chromium and Firefox, because restoring it would mean the page had "unloaded" and then come back.
3. **Work inside it is cut short.** Asynchronous requests started in `unload` are often cancelled, which led to synchronous `XMLHttpRequest` hacks that delayed navigation.

Chromium began phasing out `unload` in 2023, gradually ignoring it on more sites, and offers a `Permissions-Policy: unload=()` header to disable it early. Treat it as gone.

### The replacements

| Goal | Use |
|---|---|
| Save state or send analytics when the user may be leaving | `visibilitychange` when `document.visibilityState === 'hidden'` |
| Run code when the page is being navigated away from or frozen into bfcache | `pagehide` (check `event.persisted`) |
| Run code when the page comes back from bfcache | `pageshow` with `event.persisted === true` |
| Warn about unsaved changes | `beforeunload`, added only while dirty |
| Send data that must survive the page closing | `navigator.sendBeacon(url, data)` or `fetch(url, { keepalive: true })` |

```js title="send-on-hide.js"
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') {
    // sendBeacon queues the request so it survives the page going away.
    navigator.sendBeacon('/analytics', JSON.stringify({ t: performance.now() }));
  }
});
```

`visibilitychange` to `hidden` is the last event you can reliably observe on every platform, including when a phone user switches apps. It may fire several times in a session (each tab switch), so make the handler idempotent or send incremental data. See [[b3-page-visibility]].

## In real systems

Frameworks mostly hide the early events: a React or Vue app is started by a module script, which already runs after parsing, so applications rarely touch `DOMContentLoaded`. Analytics and Real User Monitoring libraries (for example the `web-vitals` package) use `visibilitychange` and `pagehide` to flush data. Editors such as Google Docs and form-heavy admin tools use `beforeunload` while there are unsaved edits. Performance teams audit pages for `unload` listeners because they silently disable the back/forward cache.

## Common mistakes

> [!MISTAKE] Initialising the UI on window load
> Buttons render early but stay dead until every image has loaded. Initialise on `DOMContentLoaded` or, better, in a deferred or module script.

- **Adding a ready listener after the event fired.** Check `document.readyState` first.
- **Expecting `window` to receive image `load` events.** They do not bubble; listen on the image.
- **Relying on `unload` for analytics.** Use `visibilitychange` + `sendBeacon`.
- **Setting a custom `beforeunload` message.** It is ignored; the browser shows its own.
- **Attaching `beforeunload` permanently.** Add it only while there are unsaved changes.
- **Forgetting bfcache restores.** On a back navigation from cache, neither `DOMContentLoaded` nor `load` fires again; use `pageshow`.

## Interview perspective

**"Difference between DOMContentLoaded and load?"** DOM parsed and deferred scripts run vs. everything including images and iframes loaded. Add: async scripts are not waited for by the first but are by the second; CSS delays the first only through scripts.

**"How do you reliably send analytics when a user leaves?"** `visibilitychange` to `hidden` plus `sendBeacon` or `fetch` with `keepalive`; explain why `unload` fails on mobile and blocks the bfcache.

**"What does `document.readyState` go through?"** `loading` → `interactive` → `complete`, with deferred scripts and `DOMContentLoaded` during `interactive`.

## Practice

1. Write `onLoadComplete(fn)` that runs `fn` after `load`, even if called after `load` has fired.
2. On a page with `<script async>` and `<script defer>`, list the two possible orders of the async script relative to `DOMContentLoaded` and explain what decides it.
3. Replace an `unload`-based "save draft" feature with `visibilitychange` and `pagehide`.

```quiz
Q: A page has a 2 MB hero image and a `defer` script. Which statement is true?
- [ ] DOMContentLoaded waits for the image, because it is in the HTML
- [x] DOMContentLoaded waits for the defer script but not the image; load waits for both
- [ ] load fires before DOMContentLoaded if the image is cached
- [ ] Neither event waits for the defer script
> Defer scripts run just before DOMContentLoaded, so they delay it. Images only delay load. DOMContentLoaded always fires before load, whatever is cached.
```

```quiz
Q: What is the most reliable event for saving state when a mobile user leaves the page?
- [ ] unload
- [ ] beforeunload
- [x] visibilitychange, when visibilityState becomes "hidden"
- [ ] load
> On mobile, switching apps hides the page and the OS may later discard it without firing unload or beforeunload. visibilitychange to hidden is the last event that fires reliably, and unload also prevents back/forward caching.
```

```quiz
Q: Why does a page show "Leave site?" instead of the message the code returned from beforeunload?
- [ ] The message was too long
- [ ] beforeunload only accepts booleans
- [x] Browsers ignore custom text to stop pages from misleading users
- [ ] The code forgot to call preventDefault
> Since around 2016 all major browsers show a fixed message, because custom text was abused by scam pages. preventDefault (or a truthy returnValue) decides whether a dialog appears, not what it says.
```

## Quick revision {#quick-revision}

- `readyState`: `loading` → `interactive` (defer/module scripts, then `DOMContentLoaded`) → `complete` (then `load`, then `pageshow`).
- `DOMContentLoaded`: on `document`, bubbles; waits for parsing + defer/module scripts; not images, not async scripts; CSS only via blocked scripts.
- `load`: on `window`; waits for images, styles, scripts (incl. async), iframes; not lazy offscreen images, not `fetch`.
- Element `load` events do not bubble.
- Late listeners never fire: check `readyState` first.
- bfcache restore fires `pageshow` (`persisted: true`), not `load`.
- `beforeunload`: `preventDefault()` + `returnValue`; generic text; needs user activation; add only while dirty.
- `unload`: unreliable on mobile, blocks bfcache, being removed in Chromium → use `visibilitychange` (hidden) and `pagehide`, with `sendBeacon` / `keepalive`.

## Key takeaways {#key-takeaways}

- Pick the earliest event that guarantees what your code needs; for DOM code that is usually "a deferred or module script".
- `DOMContentLoaded` means the DOM exists; `load` means everything has arrived, often much later.
- Always handle the case where the event already fired.
- Leaving a page is observed with `visibilitychange` and `pagehide`, not `unload`.
- `beforeunload` is only for protecting unsaved work, and only while there is work to protect.
