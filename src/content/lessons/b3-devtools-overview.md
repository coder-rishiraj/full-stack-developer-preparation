---
summary: Browser DevTools are the instruments built into every modern browser for looking inside a running page. You will learn what each panel is for, how DevTools connects to the page, and a repeatable way to pick the right panel for a bug.
difficulty: beginner
minutes: 30
objectives:
  - Open DevTools and its Command Menu with keyboard shortcuts on any platform
  - Explain what each core panel (Elements, Console, Sources, Network, Performance, Memory, Application) is for
  - Describe how DevTools talks to the page through the Chrome DevTools Protocol
  - Choose the right panel to start with for a given symptom
  - Recognise the ways DevTools itself changes what you are measuring
---

## Introduction

A web page is a running program, but unlike a backend service you did not start it from a terminal and you cannot attach a debugger from your editor in the usual way. It runs inside the browser, on someone else's machine, fed by network responses you never see directly. When a button does nothing, a layout breaks only at one width, or the page takes nine seconds to become usable, you need a way to look *inside* that running program.

**Browser Developer Tools (DevTools)** are that window. Every major browser ships them: Chrome and Edge share the Chromium DevTools, Firefox has the Firefox DevTools, and Safari has Web Inspector. They let you inspect and edit the live DOM and CSS, run JavaScript in the page's context, pause on breakpoints, watch every network request, record a timeline of what the main thread did, inspect storage, and measure memory.

This module uses **Chrome DevTools** as the reference, because Chromium-based browsers have most of the desktop market and most tutorials, job interviews and performance tooling (Lighthouse, Core Web Vitals reports) assume it. Panel names and exact menus change between versions; the ideas in this lesson carry over to Firefox and Safari almost one to one.

The single most useful skill DevTools gives you is replacing guesses with observations. Instead of "I think the API is slow", you can see that the request spent 40 ms waiting for the server and 2.1 s queued behind six other requests. That difference decides what you fix.

## Before you start

- **The DOM** — DevTools shows and edits the DOM tree, so you need to know that HTML is parsed into a tree of nodes. See [[b3-render-tree]] and [[b3-critical-rendering-path]].
- **The browser event loop** — many panels (Performance, Console) show work happening as tasks on the main thread. See [[b3-browser-event-loop]].
- **HTTP basics** — the Network panel is a view of HTTP requests and responses. See [[b3-fetch]] and [[b3-cache-control-headers]].

## The intuition

Think of the page as a car engine running on a test bench, and DevTools as the bench's instrument cluster. Some instruments are **observational**: a gauge that shows oil pressure (the Network panel listing requests, the Performance panel recording a timeline). Some are **interactive**: a valve you can turn while the engine runs (editing a CSS rule, changing a variable at a breakpoint, typing JavaScript into the Console). And some are **environmental**: you can make the bench simulate a hill or cold weather (network throttling, CPU throttling, device emulation).

The analogy has a limit worth stating: a gauge on a real engine barely affects it, but DevTools does affect the page. Having DevTools open disables some caches when you tick "Disable cache", keeps objects alive because the Console holds references to them, and adds instrumentation overhead while recording. You will meet each of these later in the module.

## Opening DevTools

| Action | Windows / Linux | macOS |
|---|---|---|
| Open DevTools (last used panel) | `F12` or `Ctrl+Shift+I` | `Cmd+Option+I` |
| Open and inspect an element | `Ctrl+Shift+C` | `Cmd+Shift+C` |
| Open straight to the Console | `Ctrl+Shift+J` | `Cmd+Option+J` |
| Command Menu | `Ctrl+Shift+P` | `Cmd+Shift+P` |
| Search across all loaded files | `Ctrl+Shift+F` | `Cmd+Option+F` |

You can also right-click any element and choose **Inspect**, which opens the Elements panel with that node selected.

The **Command Menu** is the shortcut worth memorising. DevTools has well over a hundred features and many are hidden in the "More tools" menu or in settings. Typing in the Command Menu finds them by name: "screenshot" offers to capture a full-page screenshot, "disable JavaScript" turns scripts off for this tab, "show rendering" opens the Rendering drawer with paint flashing and layout-shift regions. Typing `?` in the Command Menu lists its modes; deleting the leading `>` turns it into a file finder like an editor's "go to file".

DevTools can be docked to the bottom, right or left of the page, or undocked into its own window (the three-dot menu, "Dock side"). Undocking matters when you test responsive layouts, because a docked DevTools steals width from the viewport and can trigger a different media query than the one you intended to test.

## The panels and what each is for

DevTools is organised as **panels** across the top, plus a **drawer** that slides up from the bottom (`Esc` toggles it) and can hold a second tool such as the Console, so you can watch logs while working in another panel.

| Panel | Question it answers | Lesson |
|---|---|---|
| Elements | What does the DOM look like right now, and why does this element have these styles and this size? | [[b3-devtools-elements]] |
| Console | What did the page log, what errors were thrown, and what is the value of this expression? | [[b3-devtools-console]] |
| Sources | What code is running, and what are the variables when it pauses here? | [[b3-devtools-sources]] |
| Network | Which requests were made, in what order, how long did each phase take, and what came back? | [[b3-devtools-network]] |
| Performance | What did the main thread spend its time on, and why was this interaction or load slow? | [[b3-devtools-performance]] |
| Memory | What is holding on to memory, and is it growing? | [[b3-devtools-memory]] |
| Application | What is stored (cookies, localStorage, IndexedDB, caches) and what service worker controls this page? | [[b3-devtools-application]] |
| Lighthouse | How does this page score on an automated audit of performance, accessibility and best practices? | [[b3-devtools-lighthouse]] |

Beyond these, the drawer and "More tools" hold specialised tools: **Rendering** (paint flashing, layout-shift regions, emulating `prefers-color-scheme` and `prefers-reduced-motion`), **Sensors** (geolocation, device orientation), **Coverage** (which bytes of CSS and JavaScript were actually used), **Animations**, **Layers**, and **Issues** (a list of problems the browser detected, such as cookies blocked by `SameSite` rules or mixed content).

### Device Mode

The **Device Toolbar** (`Ctrl+Shift+M` / `Cmd+Shift+M`, or the phone icon) emulates a viewport size, device pixel ratio, touch input and a mobile user-agent string. It is the quickest way to check a responsive layout. It does **not** emulate a phone's CPU, GPU, memory or real network — a page that is fine in Device Mode on a laptop can still be slow on a mid-range phone. For that you combine it with CPU throttling in the Performance panel and network throttling ([[b3-network-throttling]]), or test on a real device with remote debugging.

### Remote debugging

You can attach desktop Chrome DevTools to Chrome on an Android phone over USB (enable USB debugging on the phone, then open `chrome://inspect` on the desktop). Safari's Web Inspector does the same for iOS Safari over a cable after enabling "Web Inspector" in the phone's Safari advanced settings. Remote debugging is how you investigate bugs that only reproduce on real hardware.

## How it works internally

DevTools is itself a web application, written in TypeScript, running in a separate frontend. It does not reach into the page's memory directly. Instead it speaks the **Chrome DevTools Protocol (CDP)**: a JSON message protocol, organised into domains such as `DOM`, `CSS`, `Network`, `Runtime`, `Debugger` and `Tracing`. When you expand a node in the Elements panel, the frontend sends a `DOM.requestChildNodes` command; when a request starts, the browser emits a `Network.requestWillBeSent` event that the Network panel turns into a row.

```mermaid title="DevTools frontend and the page communicate over CDP"
flowchart LR
  F["DevTools frontend (panels)"] -- "commands: DOM.getDocument, Runtime.evaluate" --> B["Browser / renderer backend"]
  B -- "events: Network.requestWillBeSent, Console messages" --> F
  B --> R["Renderer process: DOM, V8, layout"]
  B --> N["Network service"]
```

Three practical consequences follow from this design:

1. **Some data only exists while DevTools is open.** The Network panel records requests only after it is open, which is why you reload the page after opening it. A request made before you opened DevTools is simply not in the list.
2. **The same protocol powers automation.** Puppeteer, Playwright (for Chromium) and Lighthouse all drive Chrome through CDP. When you script "click this and record a trace", you are sending the same messages the DevTools frontend sends.
3. **Console code runs in the page.** `Runtime.evaluate` executes your Console input in the page's JavaScript realm, with the page's globals, origin and permissions. It is not a sandbox — code typed there can read the page's cookies (those not marked `HttpOnly`) and make requests as the page.

## A worked debugging session

The symptom: "After clicking **Save**, the success toast never appears." Here is how the panels combine.

1. **Console first.** Open it and click Save. A red `TypeError: Cannot read properties of undefined (reading 'id')` with a link to `save.js:42` tells you the handler crashed. No error? Move on.
2. **Network.** Filter to `Fetch/XHR` and click Save. Is there a request at all? If not, the handler never ran — check [[b3-devtools-event-listeners]] to see whether a listener is attached. If there is, its status (say `422`) and its Response tab tell you whether the server rejected the input.
3. **Sources.** Set a breakpoint at the line that should show the toast and click again. If it never pauses, the code path is not reached; if it pauses, step through and inspect the variables.
4. **Elements.** If the code runs but nothing appears, find the toast in the DOM. It may be there with `display: none`, off-screen, or behind another element with a higher `z-index`. The Styles and Computed panes show which rule wins ([[b3-devtools-computed-layout]]).

Each step rules out a whole category of cause, which is the same discard-half reasoning you would use in any debugging.

## Choosing where to start

| Symptom | Start in |
|---|---|
| Something is thrown or nothing happens | Console, then Sources |
| Data is wrong or missing | Network (look at the actual response) |
| Element looks or sits wrong | Elements (Styles, Computed, Layout) |
| Page loads slowly | Network waterfall, then Performance |
| Clicks feel laggy | Performance (record the interaction) |
| Tab gets slower the longer it is open | Memory (heap snapshots) |
| User is "logged out randomly" or offline mode fails | Application (cookies, service worker) |

## In real systems

Teams use DevTools well beyond ad-hoc debugging. Performance traces recorded in the Performance panel are saved as JSON and attached to bug reports, so another engineer can load the exact same timeline. HAR files (HTTP Archive, exported from the Network panel) are what support teams ask customers for when a request fails only for them. Lighthouse runs in CI through the same engine as the DevTools panel. Local overrides (Sources → Overrides) let you edit a production site's JavaScript or response headers locally to test a fix before deploying it.

## Trade-offs and limits

DevTools shows what happened on *your* machine with *your* cache, extensions and network. That is a sample of one. Lab measurements from DevTools are good for finding causes; field data (Real User Monitoring, the Chrome User Experience Report) tells you what real users experience. Use both: field data to know *whether* there is a problem, DevTools to find *why*.

Browser extensions run in your profile and can inject scripts, slow pages and appear in traces. Profile in an Incognito or Guest window (extensions are off there by default) when you measure performance.

## Common mistakes

- **Opening DevTools after the problem happened.** The Network panel and most recordings start empty. Open DevTools first, then reload or reproduce. Enable "Preserve log" in Console and Network if the bug happens across a navigation or redirect.
- **Leaving "Disable cache" on.** It is useful while developing but makes every load look like a first visit, so you misjudge how fast repeat visits are. It also only applies while DevTools is open.
- **Trusting Device Mode for performance.** It changes viewport and input, not hardware speed. Add CPU and network throttling, or use a real device.
- **Editing in Elements and expecting it to persist.** DOM and style edits live only in the current page; a reload discards them unless you use Workspaces or Overrides.

## Interview perspective

**"Walk me through how you would debug a slow page."** A good answer separates measurement from diagnosis: check field data or Lighthouse to define "slow" (which metric — LCP, INP, CLS?), then use the Network waterfall to see whether the critical resources arrive late, then record in the Performance panel to see main-thread work, and name the specific thing you would look for (render-blocking CSS, a long task, a large image as the LCP element).

**"How does Puppeteer control Chrome?"** Through the Chrome DevTools Protocol over a WebSocket — the same protocol the DevTools UI uses. Knowing this shows you understand DevTools is a client, not magic.

```quiz
Q: You open DevTools on a page that has already finished loading, go to the Network panel, and see an empty list. Why?
- [ ] The page made no network requests
- [x] The Network panel only records requests made while DevTools is open; reload to capture them
- [ ] Network recording must be enabled in Settings first
- [ ] The requests were served from cache, which the panel hides
> DevTools receives network events over CDP only once it is attached, so earlier requests were never captured. Cached requests are still listed (with "(disk cache)" or "(memory cache)" in the Size column), and recording is on by default.
```

```quiz
Q: Which statement about Device Mode is accurate?
- [ ] It makes the page run as slowly as it would on a phone
- [ ] It runs the page in a real mobile browser engine
- [x] It emulates viewport size, pixel ratio, touch and user agent, but not mobile CPU or network speed
- [ ] It only changes the user-agent string
> Device Mode is a layout and input emulator. Hardware speed needs CPU throttling (Performance panel) and network throttling, or a real device over remote debugging.
```

## Practice

1. Open the Command Menu on any site and use it to (a) capture a full-size screenshot, (b) disable JavaScript and reload, (c) open the Rendering drawer and turn on paint flashing. Re-enable JavaScript afterwards.
2. Dock DevTools to the right and resize it until a site's mobile layout appears. Note the viewport width shown in the top-right corner while resizing.
3. Pick a site you use daily. Without reading its code, find: its largest JavaScript file (Network), any console errors (Console), and which cookies it sets (Application).

## Quick revision {#quick-revision}

- DevTools = built-in tools for inspecting a running page; Chrome DevTools is the common reference.
- Shortcuts: `F12`/`Cmd+Option+I` open; `Ctrl/Cmd+Shift+C` inspect; `Ctrl/Cmd+Shift+P` Command Menu.
- Panels: Elements (DOM/CSS), Console (logs/REPL), Sources (code/breakpoints), Network (requests), Performance (timeline), Memory (heap), Application (storage/service workers), Lighthouse (audits).
- `Esc` toggles the drawer; Rendering, Coverage, Sensors, Issues live there or under More tools.
- DevTools talks to the browser over the Chrome DevTools Protocol; Puppeteer, Playwright and Lighthouse use it too.
- Network data is captured only while DevTools is open; "Preserve log" keeps it across navigations.
- Device Mode emulates screen and touch, not hardware speed.
- Console input runs in the page's realm with the page's permissions.

## Key takeaways {#key-takeaways}

- DevTools turns debugging from guessing into observing: start from the symptom and pick the panel that observes that layer.
- The Command Menu is the fastest way to find any DevTools feature.
- DevTools is a client of the Chrome DevTools Protocol, which is also what automation tools use.
- Lab measurements in DevTools explain causes; field data tells you whether real users are affected.
- DevTools changes what it observes (cache settings, retained objects, recording overhead), so measure with that in mind.
