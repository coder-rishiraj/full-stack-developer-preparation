---
summary: Above-the-fold rendering is the strategy of making the first screen of a page appear as early as possible by giving its HTML, CSS, images and fonts priority and pushing everything else later. You will learn how to identify what the first viewport needs, which browser features prioritise it, and how to defer the rest without causing layout shift.
difficulty: intermediate
minutes: 35
objectives:
  - Identify the resources that the first viewport depends on and the ones that can wait
  - Prioritise the Largest Contentful Paint element with server rendering, preload and fetchpriority
  - Defer below-the-fold images, iframes, scripts and rendering work safely
  - Reserve space for late content so deferral does not cause layout shift
  - Evaluate an above-the-fold strategy with Core Web Vitals
---

## Introduction

"Above the fold" is a newspaper term: the top half of a folded front page, the part seen on the stand. On the web it means the part of the page visible in the first viewport, before the user scrolls. **Above-the-fold rendering** is the strategy of treating that part differently: everything it needs is loaded first and at high priority, and everything else is delayed until it is needed.

The idea follows from the [[b3-critical-rendering-path]]. The browser can show the first screen as soon as it has the HTML, CSS, fonts and key images for that screen. Every byte spent on content three screens down — a carousel, a comments widget, a footer map — competes for bandwidth and main-thread time with what the user is looking at. Core Web Vitals measure the result: Largest Contentful Paint (LCP) is almost always an above-the-fold element ([[b3-lcp]]), and Cumulative Layout Shift (CLS) punishes deferred content that pushes the first screen around ([[b3-cls]]).

## Before you start

- **The critical rendering path** and render-blocking resources. See [[b3-critical-rendering-path]] and [[b3-blocking-vs-nonblocking]].
- **Critical CSS** — inlining the styles the first viewport needs. See [[b3-critical-css]].
- **Lazy loading** — delaying resources until they approach the viewport. See [[b3-lazy-loading]].

## The intuition

A waiter brings bread and water within a minute of you sitting down, and the main course later. You feel served even though the kitchen is still working. Above-the-fold rendering is the same: make the first thing the user sees complete and quick, and let the rest arrive while they read. Where the analogy stops: on the web, if the main course arrives and shoves the bread plate off the table — late content moving the first screen — the user notices, and CLS records it.

## What the first viewport needs

There is no single fold. A 375 × 667 phone, a 1440 × 900 laptop and a 2560-pixel monitor see very different amounts of the page. In practice, teams pick a few representative viewports and ask, for each: which elements are visible, and which resources do those elements need?

The answer usually has five parts: the **HTML** for those elements (ideally server-rendered, so it arrives in the first response), their **CSS**, the **LCP image** if there is one (often a hero image or product photo), the **fonts** used by visible text, and any **JavaScript** that is truly needed for that content to appear. The last is the one to question hardest. If the first screen cannot appear until a JavaScript bundle runs and fetches data, no amount of image tuning will make it fast.

## Prioritising the first screen

### Render the HTML on the server

Client-side rendering puts JavaScript download, parse, execution and an API request on the critical path of every visible element. Server-side rendering or static generation sends that HTML in the first response, so the browser can paint it immediately. Streaming server rendering goes further by sending the top of the page before the rest is ready ([[b4-streaming-ssr]]).

### Make the LCP image discoverable and urgent

The browser finds images when the parser or preload scanner sees them. An `<img>` in server-rendered HTML is found early. An image set as a CSS `background-image`, or inserted by JavaScript, is found late. For the LCP image, help the browser in three ways:

```html title="hero.html"
<head>
  <!-- Needed only if the image is not in the HTML (e.g. CSS background) -->
  <link rel="preload" as="image" href="/hero-1200.avif"
        imagesrcset="/hero-600.avif 600w, /hero-1200.avif 1200w"
        imagesizes="100vw" fetchpriority="high">
</head>
<body>
  <img src="/hero-1200.avif"
       srcset="/hero-600.avif 600w, /hero-1200.avif 1200w"
       sizes="100vw"
       width="1200" height="600"
       fetchpriority="high"
       alt="Spring collection">
</body>
```

`fetchpriority="high"` tells the browser to fetch this image ahead of other images, which it would otherwise start at low priority until layout shows they are in the viewport. It is supported in Chromium 101+, Safari 17.2+ and Firefox 132+. The `width` and `height` attributes give the browser the aspect ratio before the image arrives, so it reserves space. And the hero image must **not** have `loading="lazy"`: lazy images wait for layout to confirm they are near the viewport, which delays exactly the image that matters most.

### Keep render-blocking work small

Inline the critical CSS, load the rest non-blocking, mark scripts `defer` or `type="module"`, and preload the font files the first screen uses. Each of these is covered in its own lesson in this module.

## Deferring the rest

Content below the fold can wait. The browser offers built-in tools for this:

- **`loading="lazy"`** on `<img>` and `<iframe>` delays the fetch until the element is within a browser-chosen distance of the viewport ([[b3-lazy-loading-images]], [[b3-lazy-loading-iframes]]).
- **`IntersectionObserver`** lets your code start work — load a widget, fetch data, hydrate a component — when a placeholder approaches the viewport ([[b3-io-lazy-loading]]).
- **Dynamic `import()`** splits rarely used code into a separate bundle that loads on demand ([[b3-script-dynamic-import]]).
- **`content-visibility: auto`** keeps below-fold elements in the DOM but skips their layout and paint until they approach the viewport ([[b3-content-visibility]]).

Here is a small, runnable page that defers a heavy widget until its placeholder scrolls near view. Run it in the preview and scroll down.

```js title="defer-widget.js"
document.body.innerHTML = `
  <h1 style="height: 120vh">First screen (scroll down)</h1>
  <section id="reviews" style="min-height: 300px; background: #eee">Loading reviews…</section>
`;

const target = document.getElementById('reviews');
const observer = new IntersectionObserver((entries) => {
  for (const entry of entries) {
    if (!entry.isIntersecting) continue;
    observer.disconnect(); // load once
    console.log('reviews near viewport: loading');
    // In a real app: const { mountReviews } = await import('./reviews.js');
    entry.target.textContent = '4.6 out of 5 from 1,204 reviews';
  }
}, { rootMargin: '200px' }); // start 200 px before it scrolls into view

observer.observe(target);
console.log('page ready; reviews not loaded yet');
```

```output
page ready; reviews not loaded yet
reviews near viewport: loading
```

The second line appears only once you scroll within 200 pixels of the section; that timing depends on the reader. Notice the placeholder's `min-height: 300px`. Without it, the section would start empty and grow when the content arrived, shifting anything below it.

## In real systems

E-commerce product pages are the textbook case. The product photo, title, price and "Add to cart" button are server-rendered, the photo has `fetchpriority="high"`, and the CSS for that region is inlined. Reviews, recommendations and the footer load lazily, often hydrated only when they approach the viewport. News sites do the same with the headline and lead image.

Frameworks build parts of this in. Next.js's `Image` component has a `priority` option (named `preload` in newer versions) that adds preload and high fetch priority and turns off lazy loading; other images default to lazy. React Server Components and streaming let the server flush the first screen before slower sections are ready, wrapping the slow parts in Suspense boundaries.

To check the strategy, measure LCP and CLS from real users (field data), not only from a lab run: the fold differs by device, and a strategy tuned on a laptop can put the LCP element below a lazy-loading threshold on a phone, or the reverse. See [[b3-core-web-vitals]].

## Trade-offs and alternatives

Deferral trades first-screen speed for later work. Content loaded on scroll can appear with a delay if the user scrolls fast, so a generous `rootMargin` or loading distance matters. Lazy-loading too much — including above-fold images — makes LCP worse. Preloading too much defeats the point: if five resources are all "high priority", none is.

Hydrating only visible components (sometimes called partial or progressive hydration, as in Astro's islands) reduces JavaScript cost, but components below the fold are not interactive until they hydrate, which can surprise a user who scrolls quickly and clicks.

## Common mistakes

> [!MISTAKE] Lazy-loading the hero image
> A blanket `loading="lazy"` on every `<img>`, or a framework default, delays the LCP image. Mark the first-screen images eager (the default) and give the LCP one `fetchpriority="high"`.

**Placeholders without dimensions.** Deferred content that starts with zero height pushes later content down when it loads. Give placeholders a `min-height`, an `aspect-ratio`, or explicit `width`/`height`.

**Hero as a CSS background.** The preload scanner does not see images referenced from CSS, so the download starts after the CSS is parsed. Use an `<img>`, or add a `preload` for it.

**Optimising for one fold.** Test at least a common phone and a common laptop viewport, and check which element is the LCP on each.

**Client-rendering the first screen.** If the hero's HTML depends on a JavaScript bundle and an API call, the image cannot even be discovered until both finish.

## Interview perspective

**"How would you make a product page's first screen load faster?"** Describe a priority order: server-render the first screen, inline its CSS, give the LCP image `fetchpriority="high"` and dimensions, preload the fonts it uses, defer scripts, and lazy-load everything below. Then say how you would measure it (LCP, CLS, field data).

**"Why not lazy-load every image?"** Because lazy loading waits for layout to show the image is near the viewport, and above-the-fold images are exactly the ones that should start immediately.

> [!INTERVIEW] Follow-up: how do you avoid layout shift from deferred content?
> Reserve space before it loads — `width`/`height` on media, `aspect-ratio`, `min-height` on placeholders, `contain-intrinsic-size` with `content-visibility` — and never insert content above what the user is already reading.

## Practice

1. For a page you use daily, list the first-viewport elements on a phone and on a laptop, and the resources each depends on.
2. Change the `rootMargin` in the widget example to `0px` and to `800px`. Describe the trade-off each makes for a user scrolling quickly on a slow network.
3. A team adds `loading="lazy"` to all images and LCP gets worse. Explain why and propose a rule they can apply automatically.

```quiz
Q: Which attribute combination is right for a page's main hero image?
- [ ] `loading="lazy"` and `fetchpriority="low"`
- [ ] `loading="lazy"` and `fetchpriority="high"`
- [x] No `loading` attribute (eager) and `fetchpriority="high"`
- [ ] `decoding="async"` only
> The hero is usually the LCP element, so it should start downloading immediately and ahead of other images. Lazy loading delays it until layout, which is the opposite of what is needed; `decoding` does not change when the fetch starts.
```

```quiz
Q: A reviews section loads when it scrolls into view and pushes the footer down. Which metric does that affect?
- [ ] Largest Contentful Paint
- [x] Cumulative Layout Shift
- [ ] Time to First Byte
- [ ] First Contentful Paint
> Content moving after it was rendered counts as layout shift. Reserving space with a `min-height` placeholder prevents it. (Shifts within 500 ms of a user input are excluded, but shifts triggered by scrolling are not.)
```

## Quick revision {#quick-revision}

- Above the fold = first viewport; it differs per device, so test several.
- First screen needs: server-rendered HTML, critical CSS, LCP image, fonts for visible text, minimal JS.
- LCP image: `<img>` in HTML (or `preload`), `fetchpriority="high"`, `width`/`height`, never `loading="lazy"`.
- Defer: `loading="lazy"` for below-fold images and iframes, `IntersectionObserver`, dynamic `import()`, `content-visibility: auto`.
- Reserve space for deferred content (`min-height`, `aspect-ratio`, dimensions) to avoid CLS.
- Measure with LCP and CLS, ideally field data.

## Key takeaways {#key-takeaways}

- Above-the-fold rendering means loading what the first viewport needs first and everything else later.
- The LCP element deserves special treatment: discoverable in HTML, high priority, never lazy.
- Deferred content must have reserved space, or speed gains turn into layout shift.
- Client-side rendering of the first screen undermines every other optimisation.
- There is no single fold; verify on real devices and with field metrics.
