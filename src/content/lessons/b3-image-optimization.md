---
summary: Images are usually the heaviest part of a web page and often its Largest Contentful Paint element. You will learn how to serve each device an image of the right size and format with `srcset`, `sizes` and `<picture>`, how WebP and AVIF compare with JPEG and PNG, and which loading attributes make images fast without layout shift.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how the browser chooses an image candidate from `srcset` and `sizes`
  - Write responsive image markup for fixed-size and fluid layouts
  - Use `<picture>` for art direction and for format fallback, and explain the difference
  - Choose between JPEG, PNG, WebP, AVIF and SVG for a given image
  - Debug oversized, blurry or late-loading images using DevTools
---

## Introduction

On a typical web page, images make up a large share of the bytes downloaded — often more than all scripts and styles combined — and the largest element in the first viewport is very often an image. That makes images the single biggest lever on both page weight and [[b3-lcp]].

The waste usually comes from one of three mismatches:

1. **Size mismatch**: a phone with a 390 px wide screen downloads a 2400 px wide photo designed for a desktop monitor.
2. **Format mismatch**: a photo is served as PNG, or as JPEG to a browser that would accept AVIF at half the size.
3. **Timing mismatch**: the hero image starts late, or images below the fold compete with it.

**Image optimization** in the browser means fixing all three: letting each device download the smallest file that still looks sharp, in the most efficient format it supports, at the right moment. This lesson teaches the HTML features that do this — `srcset`, `sizes` and `<picture>` — and the formats they choose between. Lazy loading is covered in [[b3-lazy-loading]].

## Before you start

- [[b5-responsive]] — viewport units and media queries, which `sizes` and `<picture>` reuse.
- [[b3-preload-scanner]] — why `<img>` in the HTML is found early and CSS backgrounds are not.
- [[b3-lcp]] and [[b3-cls]] — the metrics images affect most.

## The intuition: pixels on screen, not pixels in the file

A screen displays images in **CSS pixels**, the unit your layout is written in. A phone's screen packs more physical pixels into each CSS pixel; the ratio is the **device pixel ratio (DPR)**, `window.devicePixelRatio`. An image shown 400 CSS pixels wide on a phone with DPR 3 covers 1200 physical pixels, so it needs a source about 1200 px wide to look crisp. The same slot on a DPR 1 laptop needs only 400.

So the "right" image width is:

```text
needed width ≈ displayed CSS width × device pixel ratio
```

The difficulty is that the server cannot know the displayed width — it depends on the layout and the viewport — and when the HTML parser meets the `<img>`, the browser has not computed layout yet either. The responsive image features solve this by letting *you* tell the browser the displayed width in advance.

## srcset and sizes {#b3-srcset-sizes}

`srcset` and `sizes` are attributes of `<img>` (and `<source>`) that give the browser a list of image files and enough information to pick the right one **before layout**. The browser, not your code, makes the final choice, so it can account for DPR, zoom and even the user's data-saver settings.

### Fixed-size images: x descriptors

If an image is always shown at the same CSS size — a 64 × 64 avatar — the only variable is DPR. Use **x descriptors**:

```html
<img src="avatar-64.jpg"
     srcset="avatar-64.jpg 1x, avatar-128.jpg 2x, avatar-192.jpg 3x"
     width="64" height="64" alt="Ada's profile picture">
```

A DPR 2 device picks `avatar-128.jpg`. `src` is the fallback for browsers without `srcset` support and is treated as the `1x` candidate if none is listed.

### Fluid images: w descriptors and sizes

If the image's width depends on the layout — full width on phones, a 600 px column on desktop — describe each file by its **intrinsic width** with a **w descriptor**, and describe the layout with `sizes`:

```html
<img src="hero-800.jpg"
     srcset="hero-400.jpg 400w, hero-800.jpg 800w,
             hero-1200.jpg 1200w, hero-1600.jpg 1600w, hero-2400.jpg 2400w"
     sizes="(max-width: 700px) 100vw, 600px"
     width="1600" height="900" alt="Team at the launch event">
```

`sizes` is a comma-separated list of `(media condition) length` pairs, read left to right; the first matching condition wins and the last entry, without a condition, is the default. Here it says "on viewports up to 700 px wide the image is the full viewport width; otherwise it is 600 px". Lengths can use `vw`, `px`, `em` and `calc()`, but not percentages, because percentages would need layout.

The browser then computes, for each candidate, its **effective density**: `candidate width ÷ slot width`. It picks a candidate whose density is at least the device's DPR, preferring the smallest such candidate. Let us run that algorithm.

```js title="pick-candidate.js"
const candidates = [400, 800, 1200, 1600, 2400];

// sizes="(max-width: 700px) 100vw, 600px"
function slotWidth(viewport) {
  return viewport <= 700 ? viewport : 600;
}

// simplified version of what browsers do: smallest candidate whose
// density (candidate / slot) reaches the device pixel ratio
function pick(viewport, dpr) {
  const slot = slotWidth(viewport);
  const needed = slot * dpr;
  const chosen = candidates.find((w) => w >= needed) ?? candidates.at(-1);
  return { slot, needed, chosen };
}

const devices = [
  ['small phone', 360, 2],
  ['large phone', 430, 3],
  ['laptop', 1440, 1],
  ['retina laptop', 1440, 2],
];
for (const [name, viewport, dpr] of devices) {
  const { slot, needed, chosen } = pick(viewport, dpr);
  console.log(`${name.padEnd(13)} slot ${slot}px x${dpr} = ${needed}px -> ${chosen}w`);
}
```

```output
small phone   slot 360px x2 = 720px -> 800w
large phone   slot 430px x3 = 1290px -> 1600w
laptop        slot 600px x1 = 600px -> 800w
retina laptop slot 600px x2 = 1200px -> 1200w
```

Notice the laptop: although its viewport is 1440 px wide, `sizes` tells the browser the image occupies only 600 px, so it downloads the 800 w file instead of the 2400 w one. Without `sizes`, the browser assumes the default `100vw` and would pick a 1600 w file on the laptop — over three times the pixels. **A missing or wrong `sizes` is the most common reason responsive images still download too much.**

The real algorithm has more freedom than this sketch. The specification lets the browser choose any candidate, so engines may pick a smaller file on a slow connection or reuse a *larger* candidate already in the cache (Chromium does this — if `hero-1600.jpg` is cached, it will not download `hero-800.jpg`). When you resize the window, the browser may switch to a larger candidate but typically does not downgrade to a smaller one. These are reasons not to treat `srcset` as a deterministic rule your JavaScript can rely on; read `img.currentSrc` to see what was chosen.

### Choosing the widths

A good candidate list covers the range from the smallest phone slot at DPR 1 to the largest slot at DPR 2 or 3, with steps of roughly 300–500 px or about 20–30% in file size. Many teams cap at DPR 2 for large photos: the visual difference between 2× and 3× is small, and the 3× file can be more than twice as large.

### sizes="auto"

For lazy images, the browser *does* know the layout by the time it loads them. Chromium (126+) supports `sizes="auto"` together with `loading="lazy"`, which uses the laid-out width directly. Browsers that do not support it need a fallback, written as `sizes="auto, (max-width: 700px) 100vw, 600px"`.

## The picture element {#b3-picture-element}

`<picture>` is a wrapper around an `<img>` that lets you supply alternative sources chosen by **media query** or by **file type**. It does not render anything itself: the browser evaluates the `<source>` children in order, takes the first one that matches, and loads its URL into the inner `<img>`. The `<img>` is required — it is the element that is laid out, carries `alt`, `width`, `height`, `loading` and `fetchpriority`, and provides the fallback for browsers that match no source.

```html
<picture>
  <source type="image/avif" srcset="hero-800.avif 800w, hero-1600.avif 1600w"
          sizes="(max-width: 700px) 100vw, 600px">
  <source type="image/webp" srcset="hero-800.webp 800w, hero-1600.webp 1600w"
          sizes="(max-width: 700px) 100vw, 600px">
  <img src="hero-800.jpg" srcset="hero-800.jpg 800w, hero-1600.jpg 1600w"
       sizes="(max-width: 700px) 100vw, 600px"
       width="1600" height="900" alt="Team at the launch event" fetchpriority="high">
</picture>
```

### Two different jobs

`<picture>` is used for two distinct purposes, and confusing them leads to wrong markup.

**Format fallback** uses `type`. All the sources show the same image; they differ only in encoding. A browser that supports AVIF takes the first source, one that supports only WebP takes the second, and anything else uses the `<img>`'s JPEG. The browser never downloads a file to find out whether it can decode it — it checks the MIME type in the `type` attribute, so that attribute must be present and correct.

**Art direction** uses `media`. The sources show *different crops or compositions* for different layouts — a wide landscape shot on desktop, a tight crop on the subject on mobile, where the full scene would make the people tiny.

```html
<picture>
  <source media="(max-width: 600px)" srcset="team-portrait-600.jpg 600w, team-portrait-1200.jpg 1200w"
          sizes="100vw" width="600" height="800">
  <img src="team-wide-1600.jpg" srcset="team-wide-1200.jpg 1200w, team-wide-1600.jpg 1600w"
       sizes="(max-width: 1200px) 100vw, 1200px"
       width="1600" height="700" alt="Our team on the office terrace">
</picture>
```

Unlike `sizes`, which is a hint the browser may weigh, `media` on `<source>` is a **rule**: when the condition matches, that source must be used. That is what art direction needs. Note the `width` and `height` on the `<source>` (supported in current browsers): the two crops have different aspect ratios, so each source declares its own to keep layout space correct.

Use `<picture>` only when you need one of these two jobs. For simple resolution switching, an `<img>` with `srcset` and `sizes` is enough, and a `<picture>` wrapper adds nothing.

### Styling

Because the `<img>` is what renders, style the `<img>`, not the `<picture>`. `<picture>` is an inline element with no box of its own that matters for the image; `object-fit` and sizing belong on the `<img>`.

## Modern image formats: WebP and AVIF {#b3-modern-image-formats}

An image format is a way of encoding pixels into bytes. Formats differ in how small they can make a picture at a given visual quality, which features they support (transparency, animation, wide colour, HDR), and how expensive they are to encode and decode. Two formats designed in the last decade, **WebP** and **AVIF**, are usually much smaller than the older JPEG and PNG.

| Format | Compression | Transparency | Animation | Browser support | Best for |
|---|---|---|---|---|---|
| JPEG | Lossy | No | No | Universal | Photo fallback |
| PNG | Lossless | Yes | No (APNG yes) | Universal | Screenshots, images needing exact pixels |
| WebP | Lossy and lossless | Yes | Yes | All current browsers (Safari 14+ on macOS 11+) | Default modern format |
| AVIF | Lossy and lossless | Yes | Yes | Chrome 85+, Firefox 93+, Safari 16+ | Photos where bytes matter most |
| SVG | Vector (text) | Yes | Yes (CSS/SMIL) | Universal | Icons, logos, diagrams |

**WebP**, from Google, is based on the VP8 video codec. For photos it is typically around 25–35% smaller than JPEG at similar quality, and its lossless mode usually beats PNG. Support is now universal across current browsers.

**AVIF** is based on the AV1 video codec. It commonly saves around 50% compared with JPEG at similar quality — more on images with smooth gradients — and supports high bit depth and HDR. Its costs are slower encoding (important if you resize images on the fly) and, for very large images, slower decoding on low-end devices. It also tends to blur fine texture at aggressive settings rather than producing JPEG's blocky artefacts, so check quality visually.

The exact savings depend heavily on the image and encoder settings; treat the percentages as typical, not guaranteed. **JPEG XL** is another modern format with strong compression and lossless JPEG recompression; Safari supports it (17+), but Chromium and Firefox do not enable it by default, so it is not yet a general-purpose choice.

### Serving the format: markup or negotiation

There are two ways to deliver a modern format with a fallback.

1. **In markup**, with `<picture>` and `type` as shown above. This works with any static host and is explicit.
2. **By content negotiation**: the browser's `Accept` header for images lists the formats it supports (for example `image/avif,image/webp,*/*`), and an image CDN returns the best one from a single URL. The response must include `Vary: Accept` so caches do not serve AVIF to a browser that asked without it. This keeps the HTML simple — a plain `<img>` — and is how most image CDNs (Cloudinary, imgix, Cloudflare Images, Next.js image optimizer) work.

### Choosing the format

- Photographs: AVIF with WebP or JPEG fallback, or WebP alone if encoding cost matters.
- Screenshots and UI with text: lossless WebP or PNG; lossy formats blur text edges.
- Logos, icons, charts: SVG, which is sharp at every DPR and often only a few hundred bytes. Optimise it (remove editor metadata) and never embed bitmaps inside it.
- Animated GIFs: replace with a muted, looping `<video>` (MP4/WebM) or animated WebP/AVIF; GIFs are often ten times larger.

## Delivery attributes that matter

Choosing the right file is half the job; the other half is when and how it is fetched and drawn.

- **`width` and `height`** on every `<img>`: the browser derives the aspect ratio and reserves space, preventing layout shift. Combine with `img { max-width: 100%; height: auto; }`.
- **`fetchpriority="high"`** on the LCP image: Chromium otherwise starts images at low priority until layout shows they are visible.
- **`loading="lazy"`** below the fold only, never on the LCP image ([[b3-lazy-loading-images]]).
- **`decoding="async"`**: allows decoding off the critical path of the next frame.
- **Preload** for an LCP image the preload scanner cannot see, such as a CSS background, using `imagesrcset` and `imagesizes` ([[b3-preload]]).
- **Caching**: image URLs with a content hash can use `Cache-Control: max-age=31536000, immutable` ([[b3-cache-busting]]).

## How it works internally

When the parser (or preload scanner) sees an `<img>`, it runs the **image source selection** algorithm: if inside `<picture>`, check each `<source>`'s `media` and `type` and use the first match; then parse that source's `srcset`, evaluate `sizes` against the viewport to get the slot width, compute densities and choose a candidate. All of this uses only the viewport and DPR, which is why it can happen before CSS and layout. The chosen URL is fetched, decoded into a bitmap (width × height × 4 bytes of memory) and painted, scaled to the laid-out box.

```mermaid title="How the browser picks an image URL"
flowchart TD
  A["img found by parser"] --> B{"inside picture?"}
  B -- yes --> C["first source whose media and type match"]
  B -- no --> D["img srcset"]
  C --> E["evaluate sizes: slot width"]
  D --> E
  E --> F["density = candidate width / slot width"]
  F --> G["pick candidate with density >= DPR (browser may adjust)"]
  G --> H["fetch, decode, paint scaled to layout box"]
```

Decoded size is why oversized images hurt even when bandwidth is fast: a 4000 × 3000 photo shown as a 400 px thumbnail costs 48 MB of decoded memory and time to decode and downscale on the main or raster thread.

## In real systems

Most production sites do not hand-write five sizes of every image. They use an **image CDN** or build pipeline: the source image is uploaded once at high resolution, and URLs carry the transformation (`/img/hero.jpg?w=800&q=75`). The CDN resizes, encodes AVIF/WebP via `Accept` negotiation, and caches each variant. Frameworks generate the `srcset` for you — Next.js `<Image>`, Astro `<Image>`, Nuxt Image — so your job reduces to giving the correct `sizes` and marking the LCP image as priority.

To audit, use Lighthouse ("Properly size images", "Serve images in modern formats", "Largest Contentful Paint element"), the Network panel (compare each image's transferred size with its displayed size; hovering an `<img>` in the Elements panel shows its rendered and intrinsic size), and `img.currentSrc` to see which candidate was chosen.

## Trade-offs and alternatives

- **More candidates** mean better fit but more variants to generate, store and cache at the CDN edge.
- **AVIF** saves the most bytes but costs encoding CPU; for user-generated images resized on demand, WebP may be the better default.
- **Lower quality settings** save bytes without changing dimensions; quality around 60–80 is usually indistinguishable for photos, but text and sharp edges suffer first.
- **CSS backgrounds** can use `image-set()` for format and resolution, but they are discovered late and have no `alt`; content images belong in `<img>`.
- **Placeholders** (a blurred tiny preview or dominant colour) improve perceived speed but do not count as LCP, and inline base64 placeholders add to HTML size.

## Common mistakes

**Omitting `sizes` with w descriptors.** The browser assumes `100vw` and downloads images far larger than their slot. Write `sizes` from your CSS layout.

**Using `<picture>` with `media` for resolution switching.** It forces a choice the browser could have made better (with DPR and caching in mind). Use `srcset`/`sizes` on the `<img>` for resolution; reserve `media` for art direction.

**Forgetting `type` on format sources.** Without it, the browser may pick an AVIF source it cannot decode. Always set `type` on format-fallback sources.

**Missing `width` and `height`.** Layout shifts when the image arrives. Include intrinsic dimensions.

**Serving logos as PNG or JPEG.** SVG is smaller and sharp at every DPR.

**Lazy-loading the hero.** See [[b3-lazy-loading]]; use `fetchpriority="high"` instead.

## Interview perspective

**"How does the browser choose from srcset?"** It computes the slot width from `sizes` (default `100vw`), divides each candidate's width by it to get a density, and picks a candidate whose density meets the DPR; the browser can deviate for cache or network reasons. A strong answer explains why `sizes` is needed: selection happens before layout.

**"When do you use picture instead of srcset?"** For format fallback (`type`) and art direction (`media`). For resolution switching alone, `srcset` with `sizes` is enough.

**"How would you fix a slow LCP image?"** Make it discoverable in the HTML, give it `fetchpriority="high"`, serve the right size via `srcset`/`sizes`, use AVIF/WebP, ensure it is not lazy, and preload it if it must be a CSS background.

**Follow-up: "Why does an oversized image hurt even on fast Wi-Fi?"** Decoding and downscaling cost CPU and memory proportional to pixel count.

## Practice

1. For a card grid that is 1 column below 600 px, 2 columns up to 1000 px, and 3 columns in a 1200 px container above that (16 px gaps), write the `sizes` attribute.
2. Extend `pick-candidate.js` to cap DPR at 2 and report the bytes saved, assuming file size grows with width squared.
3. Write `<picture>` markup that art-directs a portrait crop for phones and serves AVIF and WebP for both crops.
4. Audit a page you built: for each image, compare `naturalWidth` with `clientWidth × devicePixelRatio` in the console.

```quiz
Q: A fluid image has `srcset` with w descriptors but no `sizes`. On a 1440 px wide, DPR 1 laptop where the image sits in a 600 px column, what happens?
- [ ] The browser waits for layout and picks a 600 px candidate
- [x] The browser assumes the slot is 100vw (1440 px) and downloads a candidate around 1440 px wide or larger
- [ ] The browser always uses `src`
- [ ] The browser picks the smallest candidate
> Selection happens before layout, so the browser uses `sizes` to know the slot width. Missing `sizes` means the default of `100vw`, so it fetches an image more than twice as wide as needed.
```

```quiz
Q: What is the difference between `type` and `media` on a `<source>` inside `<picture>`?
- [x] `type` offers the same image in different formats; `media` offers different images for different layouts
- [ ] `type` is for lazy loading; `media` is for priority
- [ ] They are interchangeable
- [ ] `media` chooses formats; `type` chooses crops
> `type` lets the browser skip formats it cannot decode without downloading them (format fallback). `media` is a rule for art direction: when it matches, that source must be used, so you can serve a different crop.
```

```quiz
Q: Which format is usually the best choice for a company logo?
- [ ] AVIF
- [ ] JPEG
- [x] SVG
- [ ] PNG at 3x resolution
> A logo is made of shapes, so a vector format is tiny and sharp at any DPR. Raster formats need several sizes and still blur when scaled.
```

## Quick revision {#quick-revision}

- Needed width ≈ displayed CSS width × DPR.
- x descriptors for fixed-size images; w descriptors plus `sizes` for fluid ones.
- `sizes`: first matching `(condition) length`, default `100vw`; no percentages; it describes the layout because selection happens before layout.
- Browser picks the smallest candidate with density ≥ DPR, but may use a cached larger file or adapt to network; check `currentSrc`.
- `sizes="auto"` with `loading="lazy"` in Chromium 126+.
- `<picture>`: `type` for format fallback, `media` for art direction; inner `<img>` required and carries `alt`, dimensions and loading attributes.
- WebP ~25–35% smaller than JPEG, AVIF ~50% (image-dependent); AVIF in Chrome 85+, Firefox 93+, Safari 16+.
- SVG for logos/icons; `<video>` instead of GIF.
- Content negotiation via `Accept` needs `Vary: Accept`.
- Always `width`/`height`; `fetchpriority="high"` on LCP; lazy only below the fold.

## Key takeaways {#key-takeaways}

- Most image waste comes from wrong size, wrong format or wrong timing — fix all three.
- `sizes` is the piece most often missing; without it responsive images still over-download.
- `<picture>` has two separate jobs, format fallback and art direction; use it only for those.
- AVIF and WebP cut bytes substantially; serve them with a fallback via markup or content negotiation.
- Decoded pixels cost memory and CPU, so oversized images hurt even on fast networks.
- Image CDNs and framework components automate generation, but you still need correct `sizes` and a prioritised LCP image.
