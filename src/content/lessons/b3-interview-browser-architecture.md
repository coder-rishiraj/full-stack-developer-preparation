---
summary: A modern browser is not one program but a group of cooperating processes — browser, renderers, GPU, network and more — each with its own threads. You will learn what each process does, why the split exists (stability, security, performance), how site isolation decides which pages share a process, and how this explains everyday frontend behaviour.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the roles of the browser, renderer, GPU, network and utility processes
  - Trace a navigation from typing a URL to pixels across processes
  - Explain site isolation and why Spectre made it necessary
  - Describe the main, compositor and raster threads inside a renderer and what blocks each
  - Use the architecture to explain real symptoms such as a frozen tab, a crashed tab and smooth CSS animations during heavy JavaScript
---

## Introduction

Open a heavy page in one tab and run an infinite loop in its console. That tab freezes, but the
other tabs keep working, the address bar still responds and you can close the frozen tab. If a
page crashes, you see an error page in that tab only. Neither would be possible if the whole
browser were a single program with a single thread.

Modern browsers — Chrome and other Chromium-based browsers (Edge, Brave, Opera), Firefox and
Safari — run as **multiple operating-system processes**. A **process** is a running program with
its own private memory; the operating system stops one process from reading another's memory,
and a crash in one does not take down the others. Inside each process are **threads**, which
share that process's memory and run code in parallel.

"Explain the browser's process architecture" is a classic interview question because it ties
together security (why one site cannot read another's memory), performance (why the main
thread matters and why `transform` animations stay smooth) and reliability (why one tab can
crash alone). This lesson uses Chromium as the main example because its design is the best
documented; Firefox and Safari follow the same ideas with different names, noted where it
matters.

## Before you start

- [[b3-same-origin]] and [[b3-origin-definition]] — what an origin and a site are; process
  decisions are made by site.
- [[b3-browser-event-loop]] — the renderer's main thread runs an event loop.
- [[b3-critical-rendering-path]] — the rendering steps (style, layout, paint, composite) that this
  lesson places on specific threads.

## The intuition

Think of the browser as a restaurant. The **browser process** is the front of house: it owns the
door, the menus (address bar, tabs) and decides which kitchen handles each order. Each
**renderer process** is a separate, locked kitchen cooking one website's pages; cooks in one
kitchen cannot walk into another. The **GPU process** is the shared plating station that
assembles finished plates for display. The **network process** is the delivery service that
fetches ingredients for everyone.

If one kitchen catches fire, the others keep cooking and the front of house puts up a sign
("Aw, Snap!"). Kitchens work behind locked doors (the **sandbox**) and must ask the front of house
for anything outside — files, the network, the camera. The analogy stops in one place: real
processes do not cost "one kitchen" each; there is a memory cost per process, so browsers limit
how many they create and sometimes put several pages from the same site in one renderer.

## The processes

Chromium splits work into these process types. The names come from Chromium's design documents;
you can see them live in Chrome's Task Manager (Shift+Esc on Windows and Linux, or Window menu →
Task Manager on macOS).

| Process | Main responsibilities | Privileges |
|---|---|---|
| Browser | Tabs, address bar, navigation decisions, permissions, cookies and storage coordination, launching other processes | Full user privileges |
| Renderer | Runs Blink (HTML, CSS, layout, paint) and V8 (JavaScript) for one site's documents | Heavily sandboxed |
| GPU | Talks to the graphics driver; draws composited frames to the screen | Partly sandboxed |
| Network (a utility process) | All HTTP, DNS, TLS, cache, cookies on the wire, CORS checks | Sandboxed where the OS allows |
| Utility / other | Audio, storage, video decoding, data decoding, extensions | Varies, usually sandboxed |

The **browser process** is the coordinator. It is trusted, so it is kept small in what it does
with web content: it never parses page HTML or runs page JavaScript. When a renderer wants
something sensitive — read a cookie, open a file picker, use the microphone — it sends a message
to the browser process, which checks permissions before acting.

The **renderer process** is where your frontend code lives. It parses HTML, builds the DOM,
computes styles and layout, runs JavaScript, and produces paint instructions. Because it handles
untrusted content from the internet, it is the most likely to be exploited, so it runs in the
tightest **sandbox**: an operating-system mechanism that removes the process's ability to open
files, make network connections or start programs directly. An attacker who finds a bug in V8
still has to break out of the sandbox — a second, separate exploit — to touch the user's machine.

The **GPU process** exists because graphics drivers are large, crash-prone and need privileges
renderers should not have. Renderers send it drawing commands; it executes them. If the driver
crashes, Chromium restarts the GPU process and pages redraw, often with only a flicker.

The **network service** used to be a thread in the browser process; since around Chrome 67–75
it runs as its own process on desktop. Every `fetch` your page makes goes renderer → network
process → server, and the network process applies cookies and CORS checks ([[b3-network-process]]).
Moving it out means a networking bug no longer crashes the whole browser.

Processes talk through **Inter-Process Communication (IPC)** — in Chromium a system called Mojo.
IPC messages are slower than function calls in the same process, which is one reason the
architecture is carefully divided: chatty work stays inside one process.

Other browsers draw the lines slightly differently. Firefox has a parent process, content
processes (with site isolation, called Fission), a GPU process, a socket (network) process and
utility processes. Safari/WebKit has a UI process, web content processes, a networking process
and a GPU process. The interview point is the same for all: untrusted content runs in sandboxed
processes separate from the trusted coordinator.

## Why split into processes at all

Before Chrome launched in 2008, mainstream browsers ran most of their work in one process. Three
pressures pushed every browser to the multi-process model.

**Stability.** A crash or infinite loop in one page took down every tab. With one renderer per
site, a crash kills only that renderer; the browser process shows an error page and the rest
keep running.

**Security.** Web pages are untrusted code. Putting them in sandboxed processes means an engine
bug becomes a contained incident rather than control of the computer. Since 2018, separating
*sites from each other* has also become essential (next section).

**Performance and responsiveness.** Separate processes run on separate CPU cores, and a busy
page cannot block the browser's own UI. You can always switch tabs or close a frozen one
because the tab strip lives in the browser process, not the stuck renderer.

The cost is **memory**: each process carries its own copy of V8's heap setup, Blink's data and
other overhead. That is why Chrome uses more memory than a single-process design would, and why
it applies process limits and shares renderers when memory is low.

## Site isolation

**Site isolation** is the rule that pages from different **sites** are put in different renderer
processes, including cross-site iframes inside one page. A **site** is the scheme plus the
registrable domain (eTLD+1): `https://app.example.com` and `https://shop.example.com` are the
same site (`https://example.com`), while `https://example.com` and `https://evil.test` are
different sites. [[b3-same-site-vs-same-origin]] explains the difference from origins.

### Why it became necessary

The **same-origin policy** used to be enforced only by code inside the renderer: Blink refused to
let a script from `evil.test` read a frame from `bank.example`. But if both were in the same
process, their data shared one address space. In January 2018 the **Spectre** CPU vulnerabilities
showed that JavaScript could use speculative execution and precise timers to read memory it was
never given a reference to — anywhere in its own process. A malicious page could therefore read
another site's data if that data was in the same process, no engine bug required.

The fix had to be at the process level: if `bank.example` is never in the same process as
`evil.test`, there is nothing for Spectre to read. Chrome enabled full site isolation by default
on desktop in Chrome 67 (2018); on Android it applies to sites where users log in and other
sensitive sites, because of memory limits. Firefox shipped it as Project Fission, on by default
from Firefox 95 (2021).

### What it changes

```mermaid title="One tab with a cross-site iframe under site isolation"
flowchart LR
  BP["Browser process"]
  R1["Renderer A: news.example"]
  R2["Renderer B: ads.test (iframe)"]
  GPU["GPU process"]
  NET["Network process"]
  BP --> R1
  BP --> R2
  R1 --> GPU
  R2 --> GPU
  R1 --> NET
  R2 --> NET
```

The news page and its ad iframe are now in **different processes** even though they appear in
one tab. Chromium calls these **out-of-process iframes (OOPIFs)**. The page cannot touch the
iframe's DOM anyway (cross-origin), so this is invisible to correct code; `postMessage`
([[b3-postmessage-origin-check]]) still works, carried by IPC between the two renderers. The
GPU process composites both renderers' output into a single picture.

Two further protections complete the model:

- **Cross-Origin Read Blocking (CORB)**, now part of the Fetch spec as **Opaque Response
  Blocking (ORB)**, stops the network process from even delivering a cross-site HTML, JSON or XML
  response into a renderer that requested it through `<img>` or `<script>`. Without it, an
  attacker could load your JSON API as an "image" and pull it into their process.
- The **browser process double-checks** renderer requests: a renderer for `evil.test` asking for
  `bank.example`'s cookies is refused, because the browser process knows which site that
  renderer is locked to. A fully compromised renderer still cannot read other sites' storage.

### Origin-keyed processes and cross-origin isolation

Site isolation groups by *site*, so `a.example.com` and `b.example.com` may share a process. A
page can ask for stricter, per-origin grouping with the `Origin-Agent-Cluster: ?1` header
([[b3-origin-keyed-processes]]); the browser treats it as a hint and recent Chrome versions make
origin-keyed agent clusters the default in some cases.

Powerful features that make Spectre attacks easier — `SharedArrayBuffer` and high-precision
timers — are only available to **cross-origin isolated** pages, which send
`Cross-Origin-Opener-Policy: same-origin` and `Cross-Origin-Embedder-Policy: require-corp` (or
`credentialless`). Together these guarantee no cross-origin data ends up in the process without
consent. See [[b3-coop-coep]] and [[b3-cross-origin-isolation]].

## Inside the renderer: threads

A renderer process runs several threads. Knowing which work happens where explains most frontend
performance behaviour.

- **Main thread.** Runs your JavaScript, the event loop, DOM updates, style calculation, layout
  and paint *recording* (building a list of drawing commands). There is one per renderer
  ([[b3-main-thread]]). Anything slow here — a long script, a forced synchronous layout — delays
  everything else on it, including input handling.
- **Compositor thread.** Takes painted layers, decides what is visible, handles scrolling and
  runs `transform` and `opacity` animations that do not need the main thread
  ([[b3-compositor-thread]]).
- **Raster threads.** Turn paint commands into pixels (tiles), often with GPU help
  ([[b3-raster-threads]]).
- **Worker threads.** Each Web Worker runs JavaScript on its own thread with its own event loop
  and no DOM access ([[b3-web-workers]]).
- Plus threads for parsing preloads, media, and IPC.

Here is what "one main thread" means in practice. This snippet behaves the same in a browser tab
and in Node, because both run JavaScript on a single thread with an event loop:

```js title="long-task.js"
const start = Date.now();

// Asked to run after 10 ms...
setTimeout(() => {
  const late = Date.now() - start;
  console.log(`timer ran after at least 200 ms: ${late >= 200}`);
}, 10);

// ...but the one thread is busy for 200 ms, so it cannot.
while (Date.now() - start < 200) {
  // simulate a long task: parsing, layout, heavy JS
}
console.log('long task finished');
```

```output
long task finished
timer ran after at least 200 ms: true
```

The timer is due after 10 ms but cannot run until the loop finishes, because the timer callback
needs the same thread. In a page, clicks, typing and `requestAnimationFrame` wait the same way —
that is a frozen tab. But because scrolling and compositor-only animations run on the compositor
thread, a page can still scroll smoothly during this freeze, unless a non-passive `wheel` or
`touchstart` listener forces the compositor to wait for the main thread to decide whether to
cancel the scroll.

```mermaid title="Where one frame's work happens"
flowchart LR
  JS["JavaScript"] --> ST["Style"] --> LY["Layout"] --> PR["Paint record"]
  PR --> CT["Compositor thread: layers"]
  CT --> RT["Raster threads: tiles"]
  RT --> GP["GPU process: draw"]
```

The first four steps run on the main thread; the rest do not. This is why animating `transform`
is cheap and animating `top` or `width` is not: the latter re-runs layout and paint on the main
thread every frame ([[b3-transform-opacity-compositing]]).

## Navigation across processes: a worked trace

What happens when you type `https://shop.example/cart` and press Enter? Following it shows every
process at work.

1. **Browser process, UI thread** decides whether the text is a URL or a search, then starts a
   navigation. If the current page has a `beforeunload` handler, it asks that page's renderer
   first.
2. **Network process** resolves DNS, opens a TLS connection, sends the request with cookies, and
   reads the response headers.
3. **Browser process** inspects the response: a redirect restarts the loop; a download goes to
   the download manager; an HTML document needs a renderer. It applies **Safe Browsing** checks
   and reads headers such as COOP that affect process choice.
4. **Process selection.** Based on the site (`https://shop.example`) and site isolation rules,
   the browser process picks or launches a renderer locked to that site. Chrome often starts a
   spare renderer speculatively at step 1 to save time.
5. **Commit.** The browser process tells the renderer to commit the navigation and streams the
   response body to it. The address bar updates, the back/forward history entry is created.
6. **Renderer main thread** parses HTML, requests subresources (through the network process),
   runs scripts, computes style and layout, records paint.
7. **Compositor and raster threads** produce tiles; the **GPU process** draws the frame.
8. The renderer reports load events back to the browser process, which stops the spinner.

If the new page is cross-site from the old one, it lands in a *different* renderer, and the old
renderer can be kept alive for the back/forward cache ([[b3-bfcache]]) or shut down.

## In real systems

The architecture explains symptoms you will debug:

- **"Page Unresponsive" dialog.** The browser process noticed a renderer's main thread did not
  answer for several seconds. Look for long tasks in the Performance panel
  ([[b3-devtools-performance]]).
- **"Aw, Snap!" / error code `Out of memory`.** One renderer crashed or hit its memory limit;
  other tabs survive. The Memory panel ([[b3-devtools-memory]]) helps find leaks.
- **Several same-site tabs freeze together.** They can share a renderer, especially when Chrome
  reuses processes under memory pressure, or when one tab opened the other with `window.open` and
  they can still script each other. `rel="noopener"` (the default for `target="_blank"` links in
  modern browsers) or COOP lets the browser separate them.
- **Heavy computation.** Move it to a Web Worker so the main thread stays free for input
  ([[b3-worker-heavy-computation]]).
- **Third-party iframes.** Cross-site ad or payment iframes run in their own processes, so their
  crashes and many of their CPU spikes do not stall your page's main thread — but they still use
  memory and CPU on the device.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| Process per site | Spectre-resistant isolation, crash containment | More memory per tab; cross-site iframes need IPC |
| Process per tab only (pre-2018 Chrome) | Lower memory | Cross-site iframes share memory with the page |
| Process per origin (origin-keyed) | Stronger isolation between subdomains | Even more processes; breaks `document.domain` |
| Single process | Least memory, simplest | One crash or exploit affects everything |

Browsers adjust per platform: on low-memory Android devices Chrome isolates fewer sites, and all
browsers cap renderer counts and reuse processes for same-site pages when needed. This is a
moving area, so state versions when you quote specifics.

## Common mistakes

- **"Each tab is one process."** Not exactly. A tab can use several renderers (cross-site iframes),
  and several same-site tabs can share one.
- **"Web Workers run in another process."** Dedicated workers are threads inside the renderer
  process of the page that created them. Service workers and shared workers also run in a
  renderer (sometimes a separate one), but they are not their own process type.
- **"The same-origin policy is enough protection."** Not against Spectre, where data in the same
  process can leak without any API call. Process isolation is what makes the policy hold.
- **"The GPU process runs my CSS."** Style and layout run on the renderer's main thread; the GPU
  process only draws what the compositor sends.
- **"A smooth scroll means the main thread is free."** Scrolling usually runs on the compositor
  thread, so the main thread can be blocked while scrolling still works.

## Interview perspective

A good answer has three layers. First, name the processes and their jobs (browser, renderer,
GPU, network, utility). Second, give the three reasons for the split — stability, security,
responsiveness — and the cost, memory. Third, go deeper on whichever the interviewer probes:
site isolation and Spectre for security questions, main/compositor/raster threads for
performance questions.

Common follow-ups and what they test:

- *"Why can `transform` animations stay smooth while JavaScript is busy?"* — Compositor thread,
  no layout or paint needed.
- *"What does site isolation protect that the same-origin policy does not?"* — Memory-level side
  channels (Spectre), and a compromised renderer.
- *"Why does `SharedArrayBuffer` need COOP and COEP?"* — High-resolution shared memory makes
  timing attacks easier, so it is only allowed when the process provably holds no unconsented
  cross-origin data.
- *"Walk through a navigation."* — The trace above, naming which process does each step.

```quiz
Q: A page runs a 3-second synchronous loop. Which statement is most accurate in a current desktop Chromium browser?
- [ ] Every tab in the browser freezes because JavaScript is single-threaded
- [x] That page's main thread is blocked, but other sites' tabs and the browser UI stay responsive
- [ ] Nothing freezes, because the GPU process takes over JavaScript execution
- [ ] Only the address bar freezes, because the browser process runs page JavaScript
> JavaScript is single-threaded per renderer main thread, not per browser. Other sites are in
> other renderer processes, and the tab strip lives in the browser process, so they keep
> working. The GPU process never runs page JavaScript.
```

```quiz
Q: Why did the Spectre vulnerabilities push browsers to adopt site isolation?
- [ ] Spectre let pages bypass CORS headers on the network
- [ ] Spectre made the sandbox stop working
- [x] Spectre lets script read memory in its own process, so other sites' data must be kept in other processes
- [ ] Spectre only affected plugins, which site isolation removed
> Speculative-execution attacks read data within the attacker's own address space without any
> API call, so in-process checks such as the same-origin policy cannot stop them. Moving each
> site to its own process means there is no secret data in reach.
```

## Practice

1. Open Chrome's Task Manager, load a page with a cross-site iframe (for example an embedded
   video), and identify the separate subframe process.
2. Explain to a beginner why closing a frozen tab still works.
3. Write an interview answer (under two minutes) for "what happens when you type a URL", naming
   the process at each step.
4. Take a janky animation that changes `left`; explain, in terms of threads, why switching to
   `transform: translateX()` helps.

## Quick revision {#quick-revision}

- Browser process: trusted coordinator — UI, navigation, permissions, storage, launches others.
- Renderer: Blink + V8 for one site, heavily sandboxed; main, compositor, raster, worker threads.
- GPU process: talks to driver, draws composited frames; restarts on crash.
- Network process: all HTTP/DNS/TLS, cookies, CORS, ORB; separate from browser process.
- IPC (Mojo in Chromium) connects them; costs more than in-process calls.
- Reasons: stability, security (sandbox), responsiveness; cost: memory.
- Site isolation: different sites (scheme + eTLD+1) in different renderers, including OOPIFs;
  default on desktop Chrome 67 (2018), Firefox 95 (Fission); motivated by Spectre.
- Cross-origin isolation (COOP + COEP) unlocks `SharedArrayBuffer`.
- Main thread runs JS, style, layout, paint record; compositor handles scroll and transform/opacity.

## Key takeaways {#key-takeaways}

- A browser is a set of sandboxed processes coordinated by a trusted browser process.
- Process boundaries give crash containment and real memory isolation between sites.
- Site isolation exists because Spectre made in-process checks insufficient.
- Your page's JavaScript, style and layout share one main thread; keep tasks short.
- Compositor-thread work (scrolling, transform and opacity animation) survives a busy main thread.
- Tabs, processes and sites do not map one-to-one; reason about sites, not tabs.
