---
summary: Resource hints are small `<link>` tags that tell the browser about work it will need to do before it discovers that work on its own. You will learn what preload, prefetch, preconnect, dns-prefetch and modulepreload each do, when each one helps, and how each one can quietly make a page slower.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why the browser discovers some resources late and how a hint shortens that delay
  - Choose between preload, prefetch, preconnect, dns-prefetch and modulepreload for a given resource
  - Write correct hint markup, including the `as` and `crossorigin` attributes that make a hint reusable
  - Debug wasted or duplicated downloads caused by mismatched or unused hints
  - Compare hints with `fetchpriority`, HTTP `Link` headers and 103 Early Hints
---

## Introduction

A browser loading a page is a reader who only learns about the next chapter when it reaches the reference to it. It downloads the HTML, then finds a stylesheet, downloads it, then finds a font referenced inside that stylesheet, downloads that, and so on. Every step in that chain costs at least one network round trip, and on a mobile connection a round trip can be 100–300 ms. A page whose most important image is referenced from a CSS file that is itself loaded by JavaScript can spend a second just *discovering* what it needs.

**Resource hints** let you skip the discovery. They are `<link>` elements (or the equivalent HTTP `Link` header) that say "you are going to need this — start now". The browser can then open connections or start downloads in parallel with parsing, instead of in a slow chain.

There are five hints in common use, each answering a different question:

| Hint | What the browser does | Typical use |
|---|---|---|
| `preload` | Fetches a specific resource now, at high priority, for *this* page | LCP image, critical font, CSS-referenced background |
| `prefetch` | Fetches a resource at idle priority for a *future* navigation | Next page's JS chunk |
| `preconnect` | Opens DNS + TCP + TLS to an origin, downloads nothing | API or CDN origin used early |
| `dns-prefetch` | Resolves only the DNS name | Many third-party origins, fallback |
| `modulepreload` | Fetches *and compiles* an ES module for this page | Deep module graphs |

Hints are advisory. The browser may ignore them (for example under data-saver mode or memory pressure), and none of them change what your page does — only when the work happens. Used well they cut hundreds of milliseconds from Largest Contentful Paint (LCP); used badly they steal bandwidth from things the page actually needs.

## Before you start

- [[b3-critical-rendering-path]] — the sequence HTML → CSS → render tree → paint, and why some resources block it.
- [[b3-preload-scanner]] — the secondary parser that already finds `<img>`, `<script>` and `<link rel=stylesheet>` early; hints matter most for what it *cannot* see.
- [[b3-tcp-tls-handshake]] and [[b3-dns-resolution]] — the connection setup that `preconnect` performs ahead of time.
- [[b3-http-caching]] — hinted responses are stored in caches and must match the later request to be reused.

## The intuition: discovery is the bottleneck

Consider this page:

```html title="index.html"
<!doctype html>
<html>
  <head>
    <link rel="stylesheet" href="/app.css">
  </head>
  <body>
    <div class="hero"></div>
    <script src="/app.js" defer></script>
  </body>
</html>
```

```css title="app.css"
@font-face {
  font-family: "Brand";
  src: url("/fonts/brand.woff2") format("woff2");
}
.hero { background-image: url("/img/hero.avif"); font-family: "Brand"; }
```

The preload scanner sees `app.css` and `app.js` while the HTML is still arriving, so those start immediately. It cannot see `brand.woff2` or `hero.avif`: they live inside CSS, and the browser only requests them once the CSS has been downloaded, parsed, and matched against elements that need them. That gives a waterfall like this:

```mermaid title="Without hints: the hero image is discovered two round trips late"
sequenceDiagram
  participant B as Browser
  participant S as Server
  B->>S: GET /index.html
  S-->>B: HTML
  B->>S: GET /app.css
  S-->>B: CSS
  Note over B: parse CSS, match .hero, compute style
  B->>S: GET /img/hero.avif
  B->>S: GET /fonts/brand.woff2
  S-->>B: image + font
```

Adding two hints moves the last two requests up to run beside the CSS request:

```html
<link rel="preload" href="/img/hero.avif" as="image" type="image/avif">
<link rel="preload" href="/fonts/brand.woff2" as="font" type="font/woff2" crossorigin>
```

That is the whole idea of every hint: move work that is certain (or likely) to happen earlier, to a moment when the network would otherwise be idle or underused. The rest of this lesson is about each hint's precise contract — because the details decide whether the early work is reused or thrown away.

## preload {#b3-preload}

`<link rel="preload">` tells the browser: **fetch this exact resource now, because the current page will use it soon**. It is a mandatory fetch, not a suggestion about the future — once the browser supports preload it starts the request immediately, with a priority based on the resource type. Preload only *downloads*; it does not apply a stylesheet, run a script or display an image. The resource sits in the memory cache until the real request (from CSS, an `<img>`, a `<script>`) arrives and picks it up.

### The `as` attribute

```html
<link rel="preload" href="/css/above-fold.css" as="style">
<link rel="preload" href="/js/checkout.js" as="script">
<link rel="preload" href="/img/hero.webp" as="image">
<link rel="preload" href="/fonts/inter.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="/api/config.json" as="fetch" crossorigin>
```

`as` is not decoration. It tells the browser what kind of request this will be, which determines four things: the **priority** (a font or stylesheet is high, an image starts lower), the **`Accept` header** sent, which **Content Security Policy (CSP)** directive applies (`font-src`, `img-src`…), and the **request destination** used when matching the preload to the later real request. If `as` is missing or wrong, the browser either ignores the hint or fetches it as a generic resource that the real request does not match — so the file is downloaded twice.

### Why fonts need `crossorigin`

Fonts are always fetched in CORS mode, even from your own origin. A preload without `crossorigin` is a no-CORS request, so it lands in a different cache slot from the font request that `@font-face` makes later. The font is downloaded twice and the console warns that a preload was not used. The rule: **a preload must match the later request's URL, destination and credentials mode**. For fonts and `fetch()` calls that means adding `crossorigin` (which means `anonymous`); use `crossorigin="use-credentials"` only if the real request sends credentials.

### Responsive images

Preloading one image URL is wrong if the `<img>` will choose from a `srcset`. Preload accepts the same selection attributes:

```html
<link rel="preload" as="image"
      imagesrcset="hero-640.avif 640w, hero-1280.avif 1280w, hero-1920.avif 1920w"
      imagesizes="100vw">
```

The browser runs the same selection algorithm as the `<img>` (see [[b3-srcset-sizes]]) and fetches only the candidate it will really use.

### When preload helps and when it hurts

Preload helps for **late-discovered, critical** resources: a font referenced only in CSS, a hero image set as a CSS background, a script injected by another script, the data file a single-page app fetches before rendering anything. It does not help for an `<img>` or `<script src>` already in the HTML — the preload scanner finds those anyway, and a duplicate hint only adds markup.

Preload hurts when it is overused. Every preloaded resource competes for bandwidth with the HTML and CSS that block rendering. Preloading ten images makes all ten high priority, which is the same as making none of them high priority, and can delay the stylesheet that first paint is waiting for. Chromium also prints a console warning when a preloaded resource is not used within a few seconds of the `load` event — a strong sign the hint is wrong (mismatched attributes) or stale (the page no longer uses the file).

> [!WARNING] Preload is not a priority knob for everything
> If the resource is already discoverable and you only want it sooner, use `fetchpriority="high"` on the element itself (covered below). Reserve preload for resources the parser cannot see.

### Preload from the server

The same hint can arrive as an HTTP header, which lets the browser act before it has parsed any HTML:

```http
Link: </fonts/inter.woff2>; rel=preload; as=font; type="font/woff2"; crossorigin
```

Combined with **103 Early Hints** — an informational response the server sends while it is still generating the real `200` response — the browser can start fetching critical assets during server "think time". Chromium (103+) supports Early Hints for `preload` and `preconnect`; other browsers have varying support, and a page must not depend on them.

## prefetch {#b3-prefetch}

`<link rel="prefetch">` is about the **next** page, not this one. It asks the browser to download a resource at the **lowest priority**, when the network is idle, so that a likely future navigation finds it already in cache.

```html
<!-- On the product list: most users go on to a product page -->
<link rel="prefetch" href="/assets/product-page.4f9a2c.js">
```

Because prefetch is speculative, browsers treat it as optional: it can be skipped on slow or metered connections, and it never competes with the current page's own requests. A prefetched response is placed in the HTTP cache. Chromium additionally keeps prefetched resources reusable for a short window (about five minutes) even if their caching headers would not normally allow reuse, so a prefetch of an uncacheable resource is not entirely wasted; other engines behave differently, so check the browser you target. Safari does not enable `rel=prefetch` by default, so treat it as a progressive enhancement.

### Prefetch vs preload

| | `preload` | `prefetch` |
|---|---|---|
| For which page | Current | Future navigation |
| Priority | Based on `as`, often high | Lowest |
| Can the browser skip it | No (if supported) | Yes |
| Wasted if unused | Yes, and it competed with critical work | Yes, but only idle bandwidth |

The common mistake is using preload for next-page assets. That makes them compete with the current page's critical resources, which is the opposite of what you want.

### Prefetching whole pages

Prefetching individual files requires knowing their hashed names. For whole documents, Chromium-based browsers (from Chrome 109, extended in 121) support the **Speculation Rules API**, a JSON block that can prefetch or even fully prerender likely next pages:

```html
<script type="speculationrules">
{
  "prefetch": [{ "where": { "href_matches": "/products/*" }, "eagerness": "moderate" }]
}
</script>
```

With `"eagerness": "moderate"`, Chrome starts the prefetch when the user hovers a matching link for a moment. Browsers without support ignore the block. Frameworks do something similar in JavaScript: Next.js and others prefetch route chunks when a link enters the viewport or is hovered (see [[b3-code-splitting-browser]]).

### Costs

Prefetching spends the user's data on a guess. On a metered mobile plan, prefetching five pages to save 200 ms on one of them is a poor trade. Good targets are high-probability next steps — the second step of a checkout, the article the user is hovering — not every link on the page. Prefetching a document also runs no JavaScript on it, but it does make a request to your server, which shows up in server logs and analytics unless you filter it (Chromium sends `Sec-Purpose: prefetch`).

## preconnect and dns-prefetch {#b3-preconnect}

Before a browser can download anything from an origin, it must set up a connection: resolve the hostname with **DNS**, open a **TCP** connection, and (for HTTPS) complete a **TLS handshake**. With TLS 1.3 over TCP that is typically three round trips before the first byte of the request is sent; on a 150 ms mobile round trip that is close to half a second, and none of it depends on knowing *which* file you will request.

`<link rel="preconnect">` performs that setup early:

```html
<link rel="preconnect" href="https://api.example.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
```

Later, when the page requests `https://api.example.com/v1/user`, the connection is already warm and only the request itself is on the critical path.

### The `crossorigin` subtlety

Browsers keep separate connection pools for credentialed and anonymous (CORS without credentials) requests. Fonts are fetched in anonymous CORS mode, so a preconnect to a font host needs `crossorigin`; without it, the browser opens a connection the font request will not use and then opens another. If an origin receives both kinds of request, you can include two preconnect tags, one with and one without the attribute.

### Use few of them

A preconnect costs CPU on the device and a socket on both ends, and Chromium closes an idle preconnected socket after roughly ten seconds if nothing uses it. Preconnecting to eight third-party origins can therefore waste work and even delay more important connections. The usual guidance is **two to four** origins that are both critical and used early in the load. If an origin is used only later (an analytics script loaded after interaction), a preconnect will likely expire before it is used.

### dns-prefetch

`<link rel="dns-prefetch">` does only the first step, the DNS lookup:

```html
<link rel="dns-prefetch" href="https://cdn.thirdparty.example">
```

It is much cheaper than preconnect — a lookup result is a few bytes in a cache — so it is reasonable for a longer list of origins that the page *might* use. It also has the broadest support, so a common pattern is to pair it with preconnect so older browsers still get something:

```html
<link rel="preconnect" href="https://images.example.com">
<link rel="dns-prefetch" href="https://images.example.com">
```

Neither hint helps for your own origin: the connection used to fetch the HTML is already open and is reused (with HTTP/2 or HTTP/3, all same-origin requests share it — see [[b3-http2]]).

## modulepreload {#b3-modulepreload}

Modern applications ship JavaScript as **ES modules**, files linked by `import` statements. A module graph has the same discovery problem as CSS fonts, but deeper: the browser fetches `main.js`, parses it, finds `import './router.js'`, fetches that, parses it, finds `import './store.js'`, and so on. Each level of the graph costs a round trip.

`<link rel="modulepreload">` lists modules ahead of time:

```html
<link rel="modulepreload" href="/js/router.js">
<link rel="modulepreload" href="/js/store.js">
<script type="module" src="/js/main.js"></script>
```

It differs from `<link rel="preload" as="script">` in three ways:

1. **It fetches the right way.** Module scripts are fetched in CORS mode with the `same-origin` credentials mode by default. `modulepreload` uses those defaults automatically, so the result matches the later `import`. A plain `preload as="script"` uses classic-script settings and needs `crossorigin` to match, which is easy to forget.
2. **It does more work.** The browser can parse and compile the module and place it in the document's **module map**, the registry that `import` consults. When `main.js` later imports `router.js`, the module is already there.
3. **It may fetch dependencies.** The HTML specification allows (but does not require) a browser to also fetch the modulepreloaded module's own imports. Do not rely on that: Chromium has historically fetched only the listed file, so list every module that is on the critical path.

`modulepreload` is supported in Chromium (66+), Firefox (115+) and Safari (17+). Older browsers ignore it, and the page still works, only slower.

You rarely write these tags by hand. Vite, for example, injects `modulepreload` links for an entry chunk's static imports into the generated HTML, and for dynamic imports it preloads a chunk's dependencies when the dynamic import runs. That is why a Vite build's `index.html` contains several `modulepreload` tags you did not write. See [[b1-script-module]] and [[b3-script-module]] for how module scripts load.

## Hints compared with fetchpriority

Hints decide *when* the browser learns about work. **`fetchpriority`** (Chromium 101+, Safari 17.2+, Firefox 132+) adjusts the *priority* of a request the browser already knows about:

```html
<img src="/img/hero.avif" alt="…" width="1200" height="600" fetchpriority="high">
<img src="/img/carousel-3.avif" alt="…" fetchpriority="low">
```

Chromium starts every image at low priority and raises the ones it finds in the viewport only after layout. `fetchpriority="high"` on the LCP image skips that wait. The rule of thumb: if the parser can see the element, use `fetchpriority`; if it cannot, use `preload` (and you can add `fetchpriority="high"` to the preload link too).

## How it works internally

When the HTML parser or preload scanner meets a hint, it creates a fetch with the destination, mode and credentials implied by the hint's attributes. The response goes into the **memory cache** keyed by URL plus those request properties, and (if cacheable) into the HTTP cache. When the real consumer — a CSS rule, an `<img>`, an `import` — issues its own request, the browser looks for a matching in-flight or completed preload. A match means no second request. A mismatch on any key (`as`, `crossorigin`, the chosen `srcset` candidate) means a second request and the "preloaded but not used" warning.

```mermaid title="Matching a preload to the real request"
flowchart LR
  A["link rel=preload"] --> B["fetch: url + destination + mode"]
  B --> C["memory cache entry"]
  D["CSS / img / import"] --> E{"same url, destination, mode?"}
  E -- yes --> C
  E -- no --> F["second network request"]
```

Connection hints work at a lower level: `preconnect` asks the network stack to open a socket in the right pool, and `dns-prefetch` asks the resolver to warm its cache. Neither creates any cache entry for content.

## Worked example: finding which hints a page needs

The script below models a page's discovery chain and computes when each resource can start with and without hints. It is a simplification (one round trip per discovery step, fixed download times), but it shows why hints matter most for resources discovered deep in the chain. Copy it into Node or run it in the lesson's runner.

```js title="discovery.js"
const RTT = 150; // ms per round trip on a mobile network

// each resource: who discovers it, and how long it takes to download once requested
const resources = {
  html: { parent: null, download: 300 },
  css: { parent: 'html', download: 200 },
  font: { parent: 'css', download: 250 },
  hero: { parent: 'css', download: 400 },
};

function finishTimes(preloaded) {
  const done = {};
  const order = ['html', 'css', 'font', 'hero'];
  for (const name of order) {
    const r = resources[name];
    let start;
    if (r.parent === null) start = 0;
    // a preload in the HTML head starts as soon as the head arrives
    else if (preloaded.has(name)) start = RTT;
    else start = done[r.parent];
    done[name] = start + RTT + r.download;
  }
  return done;
}

const before = finishTimes(new Set());
const after = finishTimes(new Set(['font', 'hero']));
for (const name of Object.keys(resources)) {
  console.log(`${name.padEnd(5)} ${String(before[name]).padStart(5)} ms -> ${after[name]} ms`);
}
```

```output
html    450 ms -> 450 ms
css     800 ms -> 800 ms
font   1200 ms -> 550 ms
hero   1350 ms -> 700 ms
```

The HTML and CSS are unchanged: they were already found as early as possible. The font and hero image finish 650 ms earlier because their requests no longer wait for the CSS to arrive. In a real browser the gain is smaller when bandwidth is the limit (parallel downloads share the pipe), which is exactly why preloading *everything* stops helping.

## In real systems

- **Fonts**: sites that self-host a brand font preload the one or two WOFF2 files used above the fold (see [[b3-font-loading-perf]]).
- **LCP images**: e-commerce product pages preload the main product image when it is rendered by client-side JavaScript, or use `fetchpriority="high"` when it is in the HTML.
- **Third-party origins**: a page that calls an API origin and a CDN on load preconnects to both; it uses `dns-prefetch` for ad and analytics hosts.
- **Build tools**: Vite and webpack generate `modulepreload` or `preload` tags for critical chunks, and webpack's `/* webpackPrefetch: true */` comment generates prefetch tags for lazily loaded chunks.
- **Servers and CDNs**: Cloudflare and others can turn `Link: rel=preload` headers into 103 Early Hints automatically.

Measure each hint. In DevTools' Network panel, the *Initiator* column shows whether a request came from a preload, and the *Priority* column shows its priority. In the Performance panel, check whether LCP moved. The [[b3-resource-timing]] API lets you measure the same in the field.

## Trade-offs and alternatives

Hints are cheap to add and easy to get wrong. The main alternatives remove the need for a hint instead of working around it:

- **Make the resource discoverable**: put the hero image in an `<img>` rather than a CSS background, or render it server-side, and the preload scanner finds it with no hint.
- **Inline it**: critical CSS inlined in the HTML has no discovery cost at all ([[b3-critical-css]]). Small images can be inlined as data URIs, at the cost of cacheability.
- **Flatten the chain**: a bundler that combines a deep module graph into a few chunks reduces the round trips modulepreload would otherwise hide.
- **Self-host third-party assets**: serving fonts from your own origin removes a connection entirely, which beats preconnecting to it.

Hints win when the resource genuinely must be referenced indirectly, when it lives on another origin, or when the next navigation is predictable.

## Common mistakes

**Missing `crossorigin` on a font preload.** The font downloads twice. Always add `crossorigin` to `as="font"` preloads, even for same-origin fonts.

**Wrong or missing `as`.** The preload is ignored or not matched. Set `as` to the real destination: `style`, `script`, `image`, `font`, `fetch`.

**Preloading what the parser already sees.** `<link rel="preload" href="app.js" as="script">` next to `<script src="app.js">` adds nothing. Use `fetchpriority` instead if priority is the problem.

**Preloading for the next page.** Use `prefetch` (or Speculation Rules) so the download does not compete with the current page.

**Preconnecting to everything.** Unused connections are closed after a few seconds and cost CPU. Limit preconnect to a few critical origins and use dns-prefetch for the rest.

**Forgetting to remove hints.** A redesign removes the hero image but the preload stays, and every visitor downloads a file nobody uses. Watch for the "preloaded but not used" console warning.

## Interview perspective

**"What is the difference between preload and prefetch?"** Preload is a high-priority, mandatory fetch for the current page; prefetch is a lowest-priority, optional fetch for a future navigation. A strong answer adds that preload must match the consumer's request (`as`, `crossorigin`) or it downloads twice.

**"How would you improve LCP when the hero image is a CSS background?"** Preload it with `as="image"` (with `imagesrcset` if responsive) and `fetchpriority="high"`, or better, move it into an `<img>` so it is discoverable; then confirm in the Performance panel that LCP moved.

**"Why not preconnect to every third-party origin?"** Each connection costs CPU and sockets, unused ones time out, and they compete with critical connections. Preconnect only to origins needed early; use dns-prefetch for the rest.

**Follow-up: "What does modulepreload do that preload doesn't?"** It uses module fetch settings automatically and can compile the module into the module map, so the later `import` finds it ready.

## Practice

1. Open a site you use in DevTools, filter the Network panel to *Font*, and check whether fonts start before or after the CSS finishes. Write the preload tag that would move them earlier.
2. Take the `discovery.js` model above and add a `bgImage` discovered by `app.js`, itself discovered by the HTML. Compute the gain from preloading it.
3. A page preloads a font without `crossorigin`. Predict what the Network panel shows, then explain why.
4. Decide which hint fits each: the next step of a checkout, the API origin called on load, a module three imports deep, an analytics host loaded after five seconds.

```quiz
Q: A page preloads `/fonts/brand.woff2` with `as="font"` but without `crossorigin`. What happens?
- [ ] The font loads once, slightly earlier
- [x] The font is downloaded twice, because the preload does not match the CORS-mode font request
- [ ] The browser blocks the font because of CORS
- [ ] Nothing; `crossorigin` only matters for other origins
> Font requests always use CORS mode, even same-origin. The preload without `crossorigin` is a no-CORS request, so it sits in a different cache slot and the real font request misses it. It is not blocked — it is wasted.
```

```quiz
Q: Which hint should you use for a JavaScript chunk needed only on the page users usually visit next?
- [ ] `preload`
- [x] `prefetch`
- [ ] `preconnect`
- [ ] `modulepreload`
> `prefetch` downloads at idle priority for a future navigation. `preload` and `modulepreload` are for the current page and would compete with its critical resources; `preconnect` only opens a connection.
```

```quiz
Q: Why is `preconnect` usually limited to a few origins?
- [ ] Browsers allow at most two preconnects
- [ ] It downloads the origin's homepage
- [x] Each preconnect costs CPU and a socket, and unused connections are closed after a few seconds
- [ ] It disables HTTP/2 for that origin
> A preconnect performs DNS, TCP and TLS work. If the connection is not used soon, Chromium closes it, so the work is wasted and may have delayed more important connections. There is no hard limit of two.
```

## Quick revision {#quick-revision}

- Hints move discovery earlier; they never change behaviour, and browsers may ignore them.
- `preload`: current page, mandatory, priority from `as`. Must match URL, `as` and `crossorigin` of the real request. Fonts always need `crossorigin`.
- `imagesrcset`/`imagesizes` on a preload pick the same candidate the `<img>` would.
- `prefetch`: future navigation, lowest priority, optional; Speculation Rules (Chromium) prefetch or prerender whole pages.
- `preconnect`: DNS + TCP + TLS ahead of time; separate pools for credentialed and anonymous; 2–4 origins; idle sockets close after about 10 s in Chromium.
- `dns-prefetch`: DNS only, cheap, widely supported; pair with preconnect as a fallback.
- `modulepreload`: module fetch mode by default, can compile into the module map; list every critical module.
- `fetchpriority` changes priority of resources the parser already sees; preload is for what it cannot see.
- Same hints can be sent as `Link` headers and in 103 Early Hints.

## Key takeaways {#key-takeaways}

- The browser learns about many critical resources late, one round trip at a time; hints remove that discovery delay.
- Pick the hint by asking "this page or the next?" and "a connection or a file?".
- A preload that does not match the real request is downloaded twice — check `as` and `crossorigin`.
- Overusing high-priority hints delays the very resources first paint needs.
- Prefer making resources discoverable (or inlining them) over hinting, and measure every hint you keep.
