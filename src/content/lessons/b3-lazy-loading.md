---
summary: Lazy loading postpones downloading images, iframes and code until the user is about to need them. You will learn how native `loading="lazy"` decides when to fetch, how to build the same behaviour with IntersectionObserver, and why lazy-loading the wrong element makes a page slower.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what lazy loading saves and what it costs in latency
  - Apply `loading="lazy"` correctly to images and iframes, with dimensions that prevent layout shift
  - Identify elements that must never be lazy-loaded, such as the LCP image
  - Implement a fallback lazy loader with IntersectionObserver and `rootMargin`
  - Compare native lazy loading with JavaScript libraries and facade patterns
---

## Introduction

A long article page might contain forty images and three embedded videos. Most visitors read the first screen, scroll a little and leave. If the browser downloads everything when the page opens, it spends bandwidth, battery and CPU on content most users never see — and, worse, those downloads compete with the content at the top of the page that the user *is* waiting for.

**Lazy loading** is the technique of deferring a resource until it is likely to be needed, usually when it is about to scroll into view. **Eager loading**, the default, fetches a resource as soon as the browser discovers it. The trade is simple: lazy loading saves work on resources that are never reached, and adds a small delay to resources that are reached.

The web platform has two native forms — `loading="lazy"` on `<img>` and on `<iframe>` — and the same idea appears for code as dynamic `import()` (see [[b3-code-splitting-browser]]). This lesson covers the media forms and the general mechanism behind them.

## Before you start

- [[b3-critical-rendering-path]] — what must load before first paint.
- [[b3-lcp]] and [[b3-cls]] — the two Core Web Vitals lazy loading can improve or damage.
- [[b3-intersection-observer]] — the API that tells you when an element nears the viewport; used for fallbacks and custom loaders.

## The intuition

Think of a restaurant that cooks dishes only when the customer is about to reach that course, instead of cooking the whole tasting menu when they sit down. Less food is wasted when someone leaves early, and the kitchen is free to make the first course fast. The risk is the opposite case: if the kitchen waits until the plate is already needed, the customer sits in front of an empty table. Good lazy loading therefore starts work **a little before** the content is needed — the browser's "distance threshold" is the kitchen's head start.

The analogy stops working in one place: a browser can also run out of nothing to do. If the page is idle and the network is free, eager loading costs little, which is why lazy loading matters most on slow networks and long pages.

## What lazy loading saves

Each image or iframe that is never fetched saves:

- **Bytes** — often the bulk of a page's weight is below the fold.
- **Connection and priority contention** — fewer requests competing with the LCP image and critical CSS.
- **Decode and memory** — decoded images take width × height × 4 bytes of memory; a 2000×1500 photo is about 12 MB once decoded.
- **Third-party work** — an embedded video player or map iframe can load megabytes of JavaScript and run it on the main thread.

The cost is latency for content the user does reach: the request starts when the element approaches the viewport, so on a slow connection a fast scroll can outrun it and the user briefly sees an empty box.

## loading="lazy" on images {#b3-lazy-loading-images}

`loading="lazy"` is an HTML attribute that tells the browser to defer fetching an image until it is close to the viewport. It is supported in all current engines (Chromium 77+, Firefox 75+, Safari 15.4+). Browsers that do not know the attribute ignore it and load the image eagerly, so it is safe to add.

```html
<img src="/photos/beach-800.jpg"
     srcset="/photos/beach-400.jpg 400w, /photos/beach-800.jpg 800w"
     sizes="(max-width: 600px) 100vw, 600px"
     width="800" height="533"
     alt="Waves breaking on a sandy beach"
     loading="lazy" decoding="async">
```

The attribute has two values: `eager` (the default) and `lazy`. It works with `srcset`, `sizes` and `<picture>`: the browser still picks the right candidate, it just picks it later.

### When does the image actually load?

The specification leaves the exact moment to the browser, describing it only as "when the element is about to intersect the viewport". Chromium uses a **distance-from-viewport threshold**: an image starts loading when it is within a certain distance below the visible area. Since 2020 Chromium uses about 1250 px on fast connections and about 2500 px on slower ones (based on the effective connection type). Firefox and Safari use their own, generally smaller, margins. In practice this means images on the first screen or two load immediately even when marked lazy, and that you cannot rely on a precise pixel value.

The decision is made against **layout**: the browser needs to know where the image is. That has two consequences. First, the page must have computed layout before lazy images can start, so a lazy image can never start as early as an eager one found by the [[b3-preload-scanner]]. Second, the image's box must have the right size before it loads, or the page will jump when it arrives.

### Always reserve space

An image without dimensions has zero height until it loads. With lazy loading that problem gets worse: the image loads while the user is reading nearby content, so the layout shift happens right in front of them and counts toward Cumulative Layout Shift ([[b3-cls]]). Give every lazy image `width` and `height` attributes (the intrinsic pixel size). Modern browsers use them to compute an `aspect-ratio`, so the box is correctly sized even when CSS scales the image:

```css
img { max-width: 100%; height: auto; }
```

With `width="800" height="533"` and this CSS, a 400 px-wide column reserves a 400 × 266.5 px box before a single byte arrives. Alternatively set `aspect-ratio` in CSS.

### Never lazy-load the LCP image

The most damaging mistake is adding `loading="lazy"` to every image, including the hero. The hero is usually the Largest Contentful Paint element. Marked lazy, it cannot start until layout is done, and it skips the preload scanner's early discovery — LCP regressions of several hundred milliseconds are common. The rule:

- Images visible in the **initial viewport**: eager (the default), and the LCP image gets `fetchpriority="high"`.
- Images **below the fold**: `loading="lazy"`.

The fold differs per device, so a practical rule is to keep the first one to three images in the DOM eager. Frameworks automate this: Next.js `<Image>` is lazy by default and takes a `priority` prop for the LCP image.

### Behaviour you might not expect

- **Scripting disabled**: browsers load lazy images eagerly when JavaScript is disabled. Without script, a page could otherwise track the user's scroll position through which images were requested, which lazy loading was designed not to enable.
- **Printing**: lazy images that never loaded are fetched before printing in current browsers, though behaviour has varied across versions.
- **Hidden images**: an image inside `display: none` has no layout position and does not load until it becomes visible. That is usually what you want for collapsed sections.
- **Background images**: `loading` applies only to `<img>` and `<iframe>`. CSS `background-image` is not lazy-loadable natively; use IntersectionObserver to add the class that sets it, or switch to an `<img>`.

### decoding="async"

`decoding="async"` is a separate hint: it lets the browser decode the image off the critical path rather than synchronously with the next paint. It does not affect *when* the image downloads. It is a reasonable default for below-the-fold images and has little effect on most modern browsers, which already decode asynchronously in many cases.

## Lazy loading iframes {#b3-lazy-loading-iframes}

An `<iframe>` embeds a whole second document — a YouTube player, a Google Map, a social post, a payment widget. Each one loads its own HTML, CSS and often hundreds of kilobytes of JavaScript, and runs that JavaScript. A single video embed can cost more than the rest of a blog post combined. Lazy loading iframes therefore usually saves far more than lazy loading images.

```html
<iframe src="https://www.youtube-nocookie.com/embed/VIDEO_ID"
        width="560" height="315"
        title="Product demo video"
        loading="lazy"
        allow="accelerometer; encrypted-media; picture-in-picture"
        allowfullscreen></iframe>
```

`loading="lazy"` on iframes is supported in Chromium (77+), Safari (16.4+) and Firefox (121+). The same rules apply as for images: the browser defers the iframe's navigation until it nears the viewport, and you must reserve its dimensions to avoid layout shift. As with images, an iframe above the fold should stay eager.

### Hidden iframes

Some iframes are invisible by design — older analytics or messaging setups used `width="0" height="0"` or `display: none` frames that must load to work. Chromium's early implementation avoided lazy-loading frames that looked hidden in this way; the specification itself simply says a lazy iframe loads when it would intersect the viewport, so a `display: none` lazy iframe may never load. Do not put `loading="lazy"` on a frame whose job is to run in the background.

### The facade pattern

Even a lazily loaded video embed loads its full player as soon as the user scrolls near it, though most users never press play. A **facade** goes further: render a lightweight placeholder that looks like the player — a thumbnail image and a play button — and only insert the real iframe when the user clicks.

```html
<button class="video-facade" data-id="VIDEO_ID" aria-label="Play: Product demo">
  <img src="/thumbs/demo.jpg" width="560" height="315" alt="" loading="lazy">
</button>
<script>
  document.querySelectorAll('.video-facade').forEach((btn) => {
    btn.addEventListener('click', () => {
      const frame = document.createElement('iframe');
      frame.src = `https://www.youtube-nocookie.com/embed/${btn.dataset.id}?autoplay=1`;
      frame.width = 560;
      frame.height = 315;
      frame.title = btn.getAttribute('aria-label');
      frame.allow = 'autoplay; encrypted-media';
      btn.replaceWith(frame);
    });
  });
</script>
```

The cost is one extra click-to-load delay (the player has to load after the click), and features like autoplay may behave differently on mobile because the player's own JavaScript has not run. For maps, chat widgets and video, facades often save hundreds of kilobytes of JavaScript on every page view. Lighthouse flags heavy third-party embeds that could use one.

## Building it yourself with IntersectionObserver

Before native support, lazy loading was done in JavaScript, and that approach is still needed for things the attribute does not cover: background images, animations that should start when visible, custom thresholds, or loading a component's data. The modern tool is [[b3-intersection-observer]], which reports asynchronously when an element enters a margin around the viewport, without scroll listeners.

```html
<img data-src="/photos/forest.jpg" width="800" height="600" alt="Pine forest" class="lazy">
<script>
  const io = new IntersectionObserver((entries, observer) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      const img = entry.target;
      img.src = img.dataset.src; // starting the download is the only thing that was deferred
      observer.unobserve(img);   // each image needs to load once
    }
  }, { rootMargin: '300px 0px' }); // start 300 px before the image is visible

  document.querySelectorAll('img.lazy').forEach((img) => io.observe(img));
</script>
```

`rootMargin` plays the role of the browser's distance threshold: a positive bottom margin starts the load early. `unobserve` stops the observer from doing work after the image has loaded. The weakness of this approach is that the real URL is in `data-src`, which the preload scanner cannot see, and nothing loads at all if the script fails or is blocked. That is why native `loading="lazy"` is preferred wherever it applies.

The scheduling logic can be separated from the DOM and tested on its own. The snippet below models which images in a long page start loading for a given scroll position and margin:

```js title="lazy-model.js"
const viewportHeight = 800;
// top positions of 8 images in a long article, 400 px tall each
const images = [0, 500, 1100, 1700, 2400, 3200, 4100, 5000].map((top, i) => ({
  id: `img${i}`, top, height: 400,
}));

function shouldLoad(img, scrollY, margin) {
  const viewTop = scrollY - margin;
  const viewBottom = scrollY + viewportHeight + margin;
  return img.top < viewBottom && img.top + img.height > viewTop;
}

for (const margin of [0, 1250]) {
  const loaded = images.filter((img) => shouldLoad(img, 0, margin)).map((i) => i.id);
  console.log(`margin ${margin}px at scrollY 0:`, loaded.join(', '));
}
const later = images.filter((img) => shouldLoad(img, 2000, 1250)).map((i) => i.id);
console.log('margin 1250px at scrollY 2000:', later.join(', '));
```

```output
margin 0px at scrollY 0: img0, img1
margin 1250px at scrollY 0: img0, img1, img2, img3
margin 1250px at scrollY 2000: img1, img2, img3, img4, img5
```

With no margin only the two visible images load and the third would appear blank as the user scrolls. With a Chromium-like 1250 px margin, the next two images are already loading on the first screen, and the four images at the bottom are never fetched for a user who stops reading near the top.

## How it works internally

When the parser creates an `<img loading="lazy">`, the browser does not start the fetch. It registers the element with an internal intersection observer whose margin is the browser's distance threshold. After layout, the rendering steps of the [[b3-browser-event-loop]] compute intersections; when the element's box comes within the margin, the browser starts the image request with the normal image priority. Once started, the load is the same as an eager image's.

```mermaid title="Lifecycle of a lazy image"
stateDiagram-v2
  [*] --> Deferred: parser creates img loading=lazy
  Deferred --> Deferred: layout, element outside margin
  Deferred --> Fetching: element within distance threshold
  Deferred --> Fetching: scripting disabled or printing
  Fetching --> Decoded
  Decoded --> [*]
```

Changing `loading` from `lazy` to `eager` with JavaScript before the image loads starts the fetch immediately.

## In real systems

- **Content sites** mark every image after the first one or two as lazy and lazy-load all embeds; WordPress (since 5.5) adds `loading="lazy"` automatically and, since 6.3, skips it for images likely to be in the first viewport.
- **E-commerce** product grids lazy-load thumbnails beyond the first row and keep the first row eager.
- **Infinite feeds** combine lazy media with virtualised lists so that off-screen DOM nodes are also removed (see [[b3-content-visibility]] for a CSS option).
- **Frameworks** such as Next.js `<Image>` and Angular `NgOptimizedImage` make lazy the default and ask you to mark priority images explicitly.

## Trade-offs and alternatives

| Approach | Strength | Weakness |
|---|---|---|
| `loading="lazy"` | No JavaScript, browser-tuned thresholds, robust | Only `img` and `iframe`; threshold not configurable |
| IntersectionObserver | Any element or action, custom margins | URL hidden from preload scanner; fails without JS |
| Facade | Saves the whole embed until interaction | Extra click delay; more code to maintain |
| Eager + `fetchpriority="low"` | Loads early but out of the way | Still downloads content nobody sees |

Lazy loading is wrong for small pages where everything is visible anyway, for the LCP element, and for content users reach almost immediately (a carousel's second slide is often better eager with low priority).

## Common mistakes

**Lazy-loading the hero image.** LCP gets worse because the fetch waits for layout. Keep above-the-fold images eager and give the LCP image `fetchpriority="high"`.

**No dimensions on lazy images.** The page jumps as images arrive, raising CLS. Add `width` and `height` or a CSS `aspect-ratio`.

**Relying on JavaScript lazy loading for SEO-critical images.** Crawlers may not scroll, so `data-src` images may never be seen. Use native lazy loading, which keeps the real `src`.

**Lazy-loading a background iframe.** A hidden analytics or messaging frame may never load. Keep such frames eager.

**Using scroll event listeners.** Scroll handlers run on the main thread, often many times per frame, and call layout-forcing methods like `getBoundingClientRect`. IntersectionObserver does the same job asynchronously.

## Interview perspective

**"Should every image be lazy?"** No. Above-the-fold images, especially the LCP image, should be eager; lazy loading delays them until layout and hides them from the preload scanner. Lazy loading is for below-the-fold content.

**"How does the browser decide when to load a lazy image?"** It defers until the image is within a browser-chosen distance of the viewport, measured after layout; Chromium uses about 1250–2500 px depending on connection speed. The exact value is not specified.

**"How would you lazy-load a YouTube embed?"** `loading="lazy"` on the iframe at minimum; for the biggest saving, a facade that shows a thumbnail and inserts the iframe on click.

**Follow-up: "Why do lazy images need width and height?"** So the browser reserves the box before the image loads; otherwise the late load shifts content and hurts CLS.

## Practice

1. Take an article page with 20 images. Decide which get `loading="lazy"`, which stay eager, and which gets `fetchpriority="high"`, and justify each choice.
2. Extend `lazy-model.js` to report how many bytes are saved for a user who never scrolls past 1500 px, given each image is 150 KB.
3. Build a facade for a map embed and measure the JavaScript transferred before and after in the Network panel.
4. Write an IntersectionObserver loader for CSS background images that adds a class when the element is within 200 px of the viewport.

```quiz
Q: Why does `loading="lazy"` on the LCP image usually make LCP worse?
- [ ] Lazy images are always downloaded at the lowest priority forever
- [x] The fetch cannot start until layout shows the image is near the viewport, so it starts later than an eager image found by the preload scanner
- [ ] Lazy images are decoded synchronously
- [ ] Browsers never load lazy images in the first viewport
> Lazy images do load in the first viewport, but only after the browser has laid out the page and checked their position. An eager image starts as soon as the preload scanner sees it, which is much earlier.
```

```quiz
Q: What is the main purpose of `width` and `height` attributes on a lazy image?
- [ ] They tell the browser which `srcset` candidate to download
- [ ] They make the image load sooner
- [x] They let the browser reserve the image's box before it loads, preventing layout shift
- [ ] They are required for `loading="lazy"` to work at all
> The attributes give the browser the aspect ratio, so the space is reserved and content does not jump when the image arrives. Lazy loading still works without them, but with a CLS cost; candidate selection uses `sizes`, not these attributes.
```

```quiz
Q: When is a facade better than `loading="lazy"` on a video iframe?
- [ ] When the video is the LCP element
- [x] When most users scroll past the embed without playing it
- [ ] When JavaScript is disabled
- [ ] Never; they are equivalent
> A lazy iframe still loads the full player as soon as it nears the viewport. A facade waits for a click, so users who never play the video never download the player. Facades need JavaScript, and the LCP element should not be deferred at all.
```

## Quick revision {#quick-revision}

- Lazy loading defers fetching until an element nears the viewport; it saves bytes, contention, memory and third-party work, and costs latency for content that is reached.
- `loading="lazy"` works on `<img>` and `<iframe>` in all current engines; unknown attribute falls back to eager.
- Threshold is browser-defined, measured after layout (Chromium about 1250 px fast / 2500 px slow).
- Always give lazy media `width`/`height` or `aspect-ratio` to avoid CLS.
- Never lazy-load the LCP image or above-the-fold images; use `fetchpriority="high"` on LCP.
- Lazy images load eagerly with scripting disabled; `display: none` images and iframes do not load until shown.
- Facades replace heavy embeds until the user interacts.
- IntersectionObserver with `rootMargin` covers backgrounds and custom cases, but hides URLs from the preload scanner.

## Key takeaways {#key-takeaways}

- Lazy loading trades a little latency on reached content for large savings on unreached content.
- The decision depends on position, so lazy resources always start after layout — never use it for what the user sees first.
- Reserve space for every lazy element or the savings come with layout shift.
- Iframes are where lazy loading and facades save the most, because each embed is a whole page with its own JavaScript.
- Prefer the native attribute; use IntersectionObserver only for cases it does not cover.
