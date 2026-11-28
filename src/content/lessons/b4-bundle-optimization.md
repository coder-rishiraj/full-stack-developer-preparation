---
summary: Every kilobyte of JavaScript must be downloaded, parsed, compiled and executed before a React app becomes interactive. You will learn how bundlers shrink that cost with tree shaking, minification, compression, chunking and caching, how to measure a bundle before cutting it, and how images and other resources fit into the same budget.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why JavaScript bytes cost more than image bytes of the same size
  - Use a bundle analyzer to find the largest and most avoidable modules
  - Explain how tree shaking works and why CommonJS, side effects and barrel files defeat it
  - Design a chunking and caching strategy with content-hashed file names
  - Choose image formats, sizes and loading strategies for a page's resources
---

## Introduction

A React app ships as one or more **bundles**: JavaScript files produced by a bundler (Vite with Rollup, webpack, esbuild, Turbopack) from your source and every package you import. Users pay for those files twice. First the bytes travel over the network. Then the browser's JavaScript engine must **parse** the text, **compile** it, and **execute** it before your components can render or respond to clicks. On a mid-range phone, the second cost is often larger than the first.

**Bundle-size optimization** is the discipline of shipping less JavaScript and shipping it in a way the browser can cache and load efficiently. Its main tools are measuring the bundle, removing code nobody uses (**tree shaking**), shortening what remains (**minification**), compressing it in transit, splitting it into **chunks** loaded when needed, and naming files so browsers can cache them forever. The nested section [[b4-resource-optimization]] applies the same thinking to images, fonts and other resources.

The topic matters because bundle size is one of the few performance problems that grows silently. Each dependency added for one feature costs every user on every page that includes it, and nobody notices until load time has doubled.

## Before you start

- **ES modules** — `import`/`export` and how they differ from `require`. See [[b1-modules]].
- **Code splitting and lazy loading** — `import()` and `React.lazy`. See [[b4-code-splitting]] and [[b4-lazy-loading]].
- **HTTP caching** — `Cache-Control` and cache busting. See [[b3-http-caching]] and [[b3-cache-busting]].
- **Core Web Vitals** — what LCP and INP measure. See [[b3-core-web-vitals]].

## The intuition

Think of the bundle as luggage for a trip. You pay to carry every item, whether you use it or not. Packing well means three things: leave behind what you will not use (tree shaking and dependency choices), fold what you take tightly (minification and compression), and send some items ahead only if you will need them at a later stop (code splitting). A fourth idea has no luggage equivalent: a returning traveller who still has last trip's bag only needs the items that changed — that is caching with content-hashed file names.

## Why JavaScript is the expensive byte

A 200 KB JPEG and 200 KB of compressed JavaScript take the same time to download. After that, the image is decoded (often off the main thread) and painted. The JavaScript, which might be 700 KB once decompressed, must be parsed and compiled, then its top-level code runs — every module's initialisation, every `createContext`, every library setup — on the **main thread**, the same thread that handles input. While it runs, the page cannot respond. Long script evaluation shows up as poor **Interaction to Next Paint (INP)** and a late **Largest Contentful Paint (LCP)** when the content depends on React rendering.

Engines have improved — V8 parses lazily and caches compiled code for repeat visits — but the rule of thumb holds: shipping less JavaScript is the most reliable way to make a client-rendered app faster on slow devices.

## Measure first

Never optimise a bundle blind. A **bundle analyzer** draws a treemap where each rectangle is a module sized by its bytes. Options include `rollup-plugin-visualizer` for Vite, `webpack-bundle-analyzer`, and `source-map-explorer`, which works from any production source map. Look for:

- one large dependency used in a small way (a charting or date library for one widget);
- the same package twice at different versions;
- large modules in the initial chunk that only one rarely visited route needs;
- locale data, icon sets or polyfills you never asked for.

Note which size you are comparing. **Raw** (minified) size predicts parse and execution cost; **compressed** (gzip or Brotli) size predicts download time. A tool like bundlephobia shows a package's cost before you install it.

## Tree shaking

**Tree shaking** is dead-code elimination at the module level: the bundler includes only the exports your code actually imports, and drops the rest. It depends on **ES module** syntax, because `import { debounce } from 'lodash-es'` is static — the bundler can read, without running anything, which names are used. CommonJS `require` is a normal function call whose result is an object that can be accessed dynamically (`lib[name]`), so bundlers generally cannot prove an export is unused and keep the whole module.

```ts title="imports.ts"
// Pulls in the entire CommonJS lodash build (about 70 KB minified).
import _ from 'lodash';
_.debounce(save, 300);

// ES module build: only debounce and its internal helpers are bundled.
import { debounce } from 'lodash-es';
debounce(save, 300);
```

Tree shaking has a second requirement: the bundler must know that dropping a module has no **side effects**. A module that runs `import './polyfill'` or registers a global, or a CSS import, does work just by being imported. Bundlers assume any module might have side effects unless told otherwise. Package authors declare `"sideEffects": false` in `package.json` (or a list like `["*.css"]`) to say "unused modules of mine can be dropped safely". Declaring it falsely is a real bug: the bundler removes a module whose import mattered, and styles or polyfills disappear in production only.

**Barrel files** — an `index.ts` that re-exports everything in a folder — can defeat tree shaking. Importing one icon from a barrel makes the bundler process every module it re-exports; if any of them is not provably side-effect free, it stays. Barrels also slow builds and dev servers. Import from the specific file, or use tools that rewrite barrel imports (Next.js `optimizePackageImports`).

## Minification and compression

**Minification** rewrites code to be shorter without changing behaviour: removing whitespace and comments, renaming local variables to one letter, folding constants, and deleting unreachable branches. Terser, esbuild and SWC are common minifiers. Minification is *not* tree shaking — it shortens code that remains rather than removing unused modules — although its dead-branch removal is what eliminates `if (process.env.NODE_ENV !== 'production')` blocks once the bundler replaces that expression with a constant. That replacement is why React's production build is much smaller and faster than its development build: warnings and checks vanish.

**Compression** happens in transit. The server (usually a CDN) sends the file with `Content-Encoding: gzip` or `br` (Brotli), and the browser decompresses it. Minified JavaScript is repetitive text, so it compresses very well:

```js title="compression.js"
import { gzipSync, brotliCompressSync } from 'node:zlib';

// Repetitive source, like real bundles full of similar function bodies.
const code = Array.from({ length: 400 }, (_, i) =>
  `export function handler${i}(event) { return event.target.value.trim(); }`).join('\n');
const raw = Buffer.byteLength(code);
console.log('raw    ', raw, 'bytes');
console.log('gzip   ', gzipSync(code).length < raw / 10 ? 'under 10% of raw' : 'over 10%');
console.log('brotli <= gzip:', brotliCompressSync(code).length <= gzipSync(code).length);
```

```output
raw     28689 bytes
gzip    under 10% of raw
brotli <= gzip: true
```

This uses Node's `zlib`, so it runs in Node, not in the browser runner. The artificially repetitive input exaggerates the ratio; real bundles typically compress to roughly 25–35% of their minified size. Compression shrinks download time only — the browser still parses the full decompressed text, which is why reducing raw size matters too.

## Chunking and caching

**Code splitting** breaks the bundle into chunks. A dynamic `import()` — and `React.lazy`, which uses it — makes the bundler put that module and its unique dependencies in a separate file loaded on demand. Splitting per route ([[b4-route-lazy-loading]]) is usually the highest-value split: users download the page they are on, not every page. Heavy widgets that appear after interaction (a rich text editor, a chart in a modal) are the next candidates.

Bundlers also extract **shared chunks** — code imported by several chunks — and let you configure **vendor chunks**:

```ts title="vite.config.ts"
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        // Libraries change less often than app code, so they stay cached across deploys.
        manualChunks: {
          vendor: ['react', 'react-dom', 'react-router-dom'],
        },
      },
    },
  },
});
```

This object form of `manualChunks` is the Rollup option used by Vite through version 6; check your bundler version's docs, since newer Vite releases built on Rolldown offer a different chunking API.

The point of a vendor chunk is **caching**. Production builds put a **content hash** in every file name (`vendor-3f9a1c.js`): the hash changes only when the content changes. That makes it safe to serve `/assets/*` with `Cache-Control: public, max-age=31536000, immutable` — a returning visitor reuses every unchanged chunk without asking the server. The HTML that references the chunks must *not* be cached long (`no-cache`, which means revalidate each time), otherwise users get old HTML pointing at old chunk names; when old chunks are deleted on deploy, that produces 404s for lazily loaded routes. Keep the previous deploy's assets available for a while to cover open tabs.

Splitting has limits. Each chunk is a request, and too many tiny chunks add overhead and can create waterfalls where one chunk imports the next ([[b4-network-waterfalls]]). HTTP/2 makes many requests cheaper but not free.

## Choosing dependencies

The biggest wins are often decisions, not configuration. Moment.js (about 70 KB minified plus locales, and in maintenance mode) can usually be replaced by `date-fns` (tree-shakeable functions) or Day.js (about 3 KB), or by the built-in `Intl.DateTimeFormat`. Importing a whole icon pack for three icons can cost hundreds of kilobytes if the package is not tree-shakeable. Check for duplicate versions of the same package (two Reacts also breaks hooks), and resolve them with your package manager's dedupe or the bundler's `resolve.dedupe`. Set the build **target** to the browsers you support: modern targets skip transpiling syntax and including polyfills that every supported browser already has.

## Budgets in CI

A **performance budget** is a limit, such as "initial JavaScript under 170 KB compressed", checked on every pull request with tools like `size-limit` or bundler warnings. Budgets turn silent growth into a visible decision. Combine them with field data — JavaScript bytes and Web Vitals from Real User Monitoring — to confirm that lab savings reach users.

## Image & Resource Optimization Concepts {#b4-resource-optimization}

**Resource optimization** is shipping images, fonts, video and other non-JavaScript files in the smallest form that still looks right, and loading each at the moment it is needed. On most pages images are the largest bytes and the LCP element is often an image, so they matter as much as the bundle — even though, unlike JavaScript, they do not block the main thread.

### Format

Pick the format by content. **AVIF** and **WebP** compress photographs much better than JPEG at similar quality; all current major browsers support WebP, and AVIF is supported in current Chrome, Firefox and Safari (Safari from version 16). **SVG** suits icons and logos — it is vector text that scales and compresses well. PNG remains for lossless images that need it. The `<picture>` element lets the browser choose the first format it supports ([[b3-modern-image-formats]]).

### Size

Serve each image at the size it is displayed, not the size it was uploaded. A 4000-pixel photo shown in a 400-pixel card wastes most of its bytes. `srcset` with width descriptors and `sizes` lets the browser pick the right file for the screen and device pixel ratio:

```html title="card-image.html"
<img
  src="/img/hike-800.avif"
  srcset="/img/hike-400.avif 400w, /img/hike-800.avif 800w, /img/hike-1600.avif 1600w"
  sizes="(max-width: 600px) 100vw, 400px"
  width="800" height="533"
  alt="Trail along a ridge"
  loading="lazy" decoding="async">
```

The `width` and `height` attributes give the browser the aspect ratio before the file arrives, so it reserves space and the layout does not jump — that prevents **Cumulative Layout Shift (CLS)**.

### Timing

Images below the fold should load lazily (`loading="lazy"`, [[b3-lazy-loading-images]]). The LCP image should do the opposite: never lazy-load it, and give it `fetchpriority="high"`, plus `<link rel="preload" as="image">` if it is not discoverable in the HTML (for example a CSS background, or an image rendered only after JavaScript runs). Frameworks wrap these rules — the Next.js `Image` component generates `srcset`, sizes, formats and lazy loading, and its `priority` prop marks the LCP image.

### Fonts and everything else

Web fonts block text rendering until they load, unless you set `font-display: swap` (show fallback text, then swap) or `optional`. Use WOFF2, subset fonts to the characters you need, self-host or `preconnect` to the font origin, and preload the one or two critical files ([[b3-font-loading-render]]). Video should not autoplay large files on load; use a poster image and `preload="none"` or `metadata`. Third-party scripts — analytics, chat widgets, ads — are resources too; load them with `async`/`defer` or after interaction, and audit them like dependencies.

All of these assets benefit from the same caching rule as chunks: content-hashed names with long `immutable` caching, served from a CDN with compression for text formats (SVG, fonts are already compressed in WOFF2).

> [!TIP] Same workflow, different files
> Measure (Lighthouse and the Network panel sorted by size), fix the largest items first, and set a budget. Images respond to format, size and timing; JavaScript responds to removal, splitting and caching.

## In real systems

A typical audit of a slow React app finds: one chart library in the main chunk used on an admin page (move it behind `React.lazy`), Moment with all locales (replace it), a 1 MB hero image served to phones (AVIF plus `srcset`), no Brotli at the CDN (enable it), and `index.html` cached for a day (set `no-cache`). Each fix is small; together they often halve load time. Teams then add a `size-limit` check so the gains stick.

## Trade-offs and alternatives

| Technique | Benefit | Cost or risk |
|---|---|---|
| Route splitting | Much smaller initial load | Navigation fetches a chunk; prefetch to hide it |
| Vendor chunk | Library cache survives app deploys | Manual configuration to maintain |
| Aggressive splitting | Minimal unused code | Many requests, possible chunk waterfalls |
| `sideEffects: false` | Better tree shaking | Breaks CSS or polyfill imports if wrong |
| Modern build target | No unneeded polyfills | Drops old browsers |
| Server components or SSR | Logic and libraries stay on the server | Server infrastructure and complexity |

## Common mistakes

- **Optimising runtime before bytes.** Adding `useMemo` everywhere while a 400 KB library sits in the main chunk.
- **Thinking minification is tree shaking.** Minification shortens what is shipped; tree shaking decides what is shipped.
- **Caching `index.html` long.** Users receive stale chunk names; deploy causes 404s.
- **Importing from barrels or default-importing whole libraries.** Import specific modules from ES module builds.
- **Lazy-loading the LCP image.** It delays the most important content; give it high priority instead.
- **Comparing compressed sizes only.** Parse and execution cost follow the decompressed size.

## Interview perspective

"How would you reduce a React app's bundle size?" Strong answers start with measurement (analyzer, budgets), then list removal (tree shaking, lighter dependencies, modern targets), splitting (routes, heavy widgets) and caching (content hashes, immutable assets, `no-cache` HTML), and mention compression. Follow-ups: "What is tree shaking and why does it need ES modules?", "Why can barrel files hurt?", "Why a separate vendor chunk?", "Does the production React build include dev warnings?" (no — they are stripped by the `NODE_ENV` replacement and minification).

```quiz
Q: Why can a bundler tree-shake `import { debounce } from 'lodash-es'` but not `const _ = require('lodash')`?
- [ ] `require` is slower at runtime
- [x] ES module imports are static, so the bundler can see which exports are used without running code
- [ ] lodash-es is minified and lodash is not
- [ ] Tree shaking only works on TypeScript
> Static `import` declarations name exactly which bindings are used. `require` returns an object that code could access dynamically, so the bundler cannot prove any property unused. Minification is a separate step and does not decide which modules are included.
```

```quiz
Q: After a deploy, some users see a blank page when navigating to a lazily loaded route, with 404s for chunk files. What is the most likely cause?
- [ ] Brotli is not enabled
- [ ] The vendor chunk is too large
- [x] Old `index.html` (or an old JavaScript entry) is cached and references chunk names that the deploy removed
- [ ] `sideEffects: false` removed the route
> Content-hashed chunks change names on each build. If HTML is cached long, or a tab stays open across a deploy, it requests old names. Serve HTML with `no-cache` and keep previous assets available for a while.
```

```quiz
Q: Which is correct for a page's LCP hero image?
- [ ] `loading="lazy"` so it does not compete with JavaScript
- [x] Load it eagerly with `fetchpriority="high"`, and preload it if it is not in the initial HTML
- [ ] Always use PNG for the best quality
- [ ] Omit `width` and `height` so it can scale
> Lazy-loading the LCP element delays the metric it defines. High priority and early discovery speed it up. Modern formats like AVIF or WebP are smaller than PNG for photos, and dimensions prevent layout shift.
```

## Practice

1. Run a bundle analyzer on a project. List the three largest modules and, for each, decide whether to remove, replace, split or keep it.
2. Add a `size-limit` budget for the initial chunk and make it fail by importing a heavy library.
3. Convert a page's images to AVIF/WebP with `srcset`, set dimensions, lazy-load below-the-fold images, and compare Lighthouse before and after.

## Quick revision {#quick-revision}

- JS cost = download + parse + compile + execute on the main thread; images do not block the main thread the same way.
- Measure with an analyzer; compare raw size (parse) and compressed size (download).
- Tree shaking needs static ES modules and side-effect-free modules (`"sideEffects"`); barrels and CommonJS hurt it.
- Minification shortens code and removes dev-only branches; compression (Brotli/gzip) shrinks transfer only.
- Split by route and heavy widget; vendor chunk for stable libraries.
- Content-hashed assets: `max-age=31536000, immutable`; HTML: `no-cache`.
- Images: AVIF/WebP, `srcset`/`sizes`, `width`/`height`, lazy below the fold, high priority for LCP.
- Fonts: WOFF2, subset, `font-display`, preload critical files.
- Budgets in CI keep gains.

## Key takeaways {#key-takeaways}

- JavaScript is the most expensive byte because it runs on the main thread after downloading.
- Measure before cutting; the biggest wins are usually dependency choices and route splitting.
- Tree shaking works only when imports are static and modules are known to be side-effect free.
- Hash file names, cache assets forever and never cache the HTML that points to them.
- Images and fonts need the right format, the right size and the right timing.
- A CI budget is what keeps a bundle small over time.
