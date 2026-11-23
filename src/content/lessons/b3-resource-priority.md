---
summary: Browsers do not fetch a page's resources in the order they appear; they assign each request a priority based on its type and position, and schedule bandwidth accordingly. You will learn how those priorities are chosen, how to read them in DevTools, and how to adjust them with fetchpriority, preload and loading attributes.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why browsers prioritise requests and what a priority actually changes
  - Predict the default priority of common resource types in Chromium
  - Use fetchpriority, preload and loading="lazy" to raise or lower priorities deliberately
  - Diagnose a page where an important resource is fetched too late or too slowly
---

## Introduction

A typical page requests dozens of resources: HTML, a few stylesheets, scripts, fonts, a hero image, thumbnails, icons, analytics. They share one network connection and limited bandwidth. If the browser fetched them all with equal urgency, a 300 KB footer image could slow down the stylesheet that the first paint is waiting for. So browsers assign every request a **priority** and use it to decide what to send first and how to share bandwidth.

Priorities are mostly invisible, and most of the time the defaults are good. But they explain a lot of real performance problems — "why does my hero image start downloading after 30 icons?" — and since 2022 there is a standard way to influence them, the `fetchpriority` attribute. This lesson explains the defaults, the mechanisms behind them and the controls you have.

## Before you start

- **HTML parsing and the preload scanner** — how resources are discovered. See [[b3-html-parsing]] and [[b3-preload-scanner]].
- **Script and stylesheet loading** — which resources block rendering. See [[b3-script-loading]] and [[b3-stylesheet-loading]].
- **HTTP basics** — requests, responses and connections; HTTP/2 multiplexing helps but is not required.

## The intuition

A hospital emergency department does not treat patients in arrival order. A triage nurse labels each one — critical, urgent, standard, minor — and doctors take the most critical first, while still seeing the others when capacity allows. The browser's resource scheduler is the triage nurse. The label depends mainly on *what kind* of resource it is (a stylesheet is critical, an offscreen image is minor) and *where* it was found (a script in `<head>` matters more than one at the end).

The analogy is imperfect in one way: requests are not strictly served one at a time. Over HTTP/2 and HTTP/3, many requests are in flight at once, and priority influences how the server and network share bandwidth among them, not a simple queue.

## What priority changes

A priority affects two separate things:

1. **When the request is sent.** Chromium holds back some low-priority requests while the page's critical resources are still loading — for example, it limits how many low-priority requests are in flight before the `<body>` is reached — so that they do not compete with render-blocking CSS and scripts.
2. **How bandwidth is shared after sending.** With HTTP/2 the browser sends a priority signal with each stream; with HTTP/3 (and optionally HTTP/2) it uses the `Priority` header and frames from RFC 9218, with an urgency from 0 (highest) to 7. The server uses these to decide which response bytes to send first. Servers and CDNs vary a lot in how well they honour this, so the same page can behave differently behind different hosts.

Priority never makes a request *faster* than the network allows. It only decides who waits.

## Default priorities in Chromium

Chromium uses five levels, displayed in DevTools as **Highest, High, Medium, Low, Lowest**. The table shows typical defaults. They are implementation details that change between versions, so use them to reason, then check the Priority column in your own browser's Network panel (right-click the column headers to enable it).

| Resource | Typical priority | Notes |
|---|---|---|
| Main HTML document | Highest | |
| `<link rel="stylesheet">` in `<head>` | Highest | Render-blocking |
| Stylesheet with non-matching `media` | Lowest | Not render-blocking |
| `<link rel="preload" as="font">` and fonts | High | Fonts are discovered late, so preloading helps |
| Classic script in `<head>` | High | Parser-blocking |
| Classic script late in `<body>` | Medium | |
| `async` / `defer` / module scripts | Low | Not blocking |
| Images | Low, raised to High if in the viewport after layout | First few large images may start at Medium in recent versions |
| `fetch()` / `XMLHttpRequest` | High | Adjustable with the `priority` option |
| Prefetch (`rel="prefetch"`) | Lowest | For future navigations |

Two patterns stand out. **Blocking resources get the top priorities**, because everything waits for them. And **images start low**, because the browser cannot know which images are visible until layout runs. When layout shows an image is in the viewport, Chromium raises its priority — but by then the request may have spent hundreds of milliseconds queued behind scripts. That delay is a common cause of a slow [[b3-lcp|Largest Contentful Paint]].

Firefox and Safari have their own schemes with different labels and rules; the broad ordering (documents and CSS first, blocking scripts next, images and async work last) is similar.

## Adjusting priority

### `fetchpriority`

The **`fetchpriority`** attribute (Priority Hints) takes `high`, `low` or `auto` (the default), and works on `<img>`, `<link>`, `<script>` and `<iframe>`. The `fetch()` API takes the same values as a `priority` option. It is a hint that shifts a resource up or down relative to its default, not an absolute level. Support: Chromium 101 (2022), Safari 17.2 (2023) and Firefox 132 (2024).

```html title="priority-hints.html"
<!-- The LCP image: start it at high priority instead of waiting for layout -->
<img src="/img/hero.avif" alt="Product photo" width="1200" height="600"
     fetchpriority="high">

<!-- Carousel slides that are hidden at first: keep them out of the way -->
<img src="/img/slide-2.avif" alt="" fetchpriority="low">

<!-- An async script that matters more than other async scripts -->
<script async src="/js/checkout.js" fetchpriority="high"></script>
```

```js title="low-priority-fetch.js"
// Background refresh that should never compete with user-visible requests.
const res = await fetch('/api/recommendations', { priority: 'low' });
console.log(res.status);
```

That snippet needs a server with that endpoint, so it is shown without output.

Google reported in its 2022 case studies that adding `fetchpriority="high"` to the LCP image improved LCP noticeably on some sites (for example, Google Flights). Results depend entirely on how much the image was delayed before, so measure on your own page.

### `rel="preload"`

`<link rel="preload" href="…" as="…">` does two things: it makes a resource **discoverable early** (useful for fonts, CSS background images and late-discovered scripts), and it fetches it at the priority that its `as` type would normally get. A preloaded image is still Low unless you add `fetchpriority="high"`. A preload with a missing or wrong `as` is fetched with the wrong priority and may be downloaded twice. Unused preloads trigger a console warning after a few seconds. See [[b3-preload]].

### `loading="lazy"`

Lazy loading is the strongest form of deprioritisation: the request is not sent at all until the element approaches the viewport. Apply it to offscreen images and iframes, never to the LCP image. See [[b3-lazy-loading]].

### Moving and restructuring

Sometimes the fix is structural: put the hero image in markup instead of a CSS background, move a blocking script out of `<head>`, reduce the number of high-priority resources. Marking everything `high` defeats the purpose — if everything is urgent, nothing is.

## How it works internally

In Chromium, the renderer computes a priority for each request from its type, its position relative to `<body>`, attributes such as `async`, `defer` and `fetchpriority`, and (for images) viewport information. The network service holds the request queue: before the page's body is parsed, it lets only a few low-priority requests per host start in parallel ("tight mode" in Chromium's documentation), and relaxes this once layout begins. Priorities are then sent to the server as HTTP/2 stream priorities or HTTP/3 priority headers. When an image's visibility becomes known, Chromium can send a reprioritisation signal for the in-flight request.

```mermaid title="From discovery to bytes on the wire"
flowchart LR
  A["Resource discovered (parser or preload scanner)"] --> B["Initial priority: type + position + attributes"]
  B --> C["Scheduler: send now or hold"]
  C --> D["HTTP/2 or HTTP/3 priority signal"]
  D --> E["Server orders response bytes"]
  F["Layout: image in viewport"] -.-> G["Priority raised"]
  G -.-> D
```

## In real systems

Performance teams check priority whenever LCP is slow. The usual findings are a hero image discovered late (CSS background, JavaScript rendering) or discovered on time but queued at Low behind scripts. The standard remedies are a real `<img>` with `fetchpriority="high"` and no `loading="lazy"`, plus reducing blocking resources in `<head>`. Frameworks expose this: Next.js's `<Image priority>` adds high priority and a preload for the image.

CDNs differ in HTTP/2 prioritisation quality; some ignore client priorities entirely, which can make careful hints useless. When priorities seem not to matter, test the server.

## Trade-offs and alternatives

Raising one resource lowers the others in effect. A `high` hint on a large image can delay a render-blocking font or script; three "high" images compete with each other. Use `high` for the single most important visible resource, `low` for things you know are hidden, and let defaults handle the rest. Preload is more powerful than a hint because it changes discovery time, but it is also easier to misuse.

## Common mistakes

> [!MISTAKE] Lazy-loading the hero image
> `loading="lazy"` on the largest above-the-fold image delays it until after layout. Remove it and add `fetchpriority="high"`.

- **Preloading without `as`.** The request gets the wrong priority and may be fetched twice.
- **Setting `fetchpriority="high"` on many resources.** They compete with one another and with CSS.
- **Expecting priority to fix a late discovery.** If the browser finds the image only after JavaScript runs, priority cannot help; make it discoverable.
- **Treating the default table as a guarantee.** Defaults change between browser versions; verify in DevTools.

## Interview perspective

**"How does the browser decide what to download first?"** Explain priority by type and position, the special handling of images before and after layout, and HTTP/2/3 priority signalling. Mention that the server must cooperate.

**"How would you speed up an LCP image?"** Make it discoverable in HTML, do not lazy-load it, add `fetchpriority="high"`, preconnect to its origin if cross-origin, and serve an efficient format at the right size.

## Practice

1. Open a news site, enable the Priority column in the Network panel and list which resources are Highest and which images change priority during load.
2. Rewrite a hero section that uses `background-image` so the browser fetches the image early and at high priority.

```quiz
Q: In Chromium, why does an above-the-fold image often start at Low priority?
- [ ] Images are always the least important resource
- [x] Until layout runs, the browser does not know whether the image is visible
- [ ] Images can only be fetched after DOMContentLoaded
- [ ] Image servers ignore priority
> Visibility depends on layout, which needs CSS. So images start Low and are raised once layout shows they are in the viewport. fetchpriority="high" lets you skip that wait for an image you know matters.
```

```quiz
Q: What does `<link rel="preload" href="hero.jpg" as="image">` change by itself?
- [ ] It makes the image the highest-priority request on the page
- [x] It makes the image discoverable early, at the normal priority for images
- [ ] It delays the image until it is needed
- [ ] It prevents the image from being downloaded twice even if `as` is wrong
> Preload changes discovery time, not the priority class. Add fetchpriority="high" to raise it. A wrong `as` can cause a duplicate download, the opposite of the last option.
```

## Quick revision {#quick-revision}

- Priorities decide send order and bandwidth sharing; they never make the network faster.
- Chromium levels: Highest, High, Medium, Low, Lowest. HTML and head CSS highest; blocking head scripts high; async/defer/module low; images low until layout shows them in viewport.
- Non-matching `media` CSS → Lowest; prefetch → Lowest.
- `fetchpriority="high|low|auto"` on img/link/script/iframe; `fetch(url, { priority })`.
- `preload` fixes late discovery; needs correct `as`; priority follows `as`.
- `loading="lazy"` defers entirely; never on the LCP image.
- HTTP/2 priorities and HTTP/3 `Priority` header (RFC 9218); server support varies.

## Key takeaways {#key-takeaways}

- The browser triages requests by type and position so that blocking resources arrive first.
- Images start low because visibility is unknown before layout, which often delays LCP.
- `fetchpriority` adjusts relative priority; `preload` fixes discovery; lazy loading removes requests from the start-up path.
- Hint sparingly and verify in DevTools, because defaults and server behaviour vary.
