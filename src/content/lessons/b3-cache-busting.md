---
summary: Cache busting is how you get users onto new code after a deploy even though their browsers and CDNs were told to keep old files for a long time. You will learn why changing the URL is the only reliable way to do it, compare the common strategies, and see how build tools fingerprint assets with content hashes so files can be cached forever and still update instantly.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why a long-cached file cannot be updated without changing its URL
  - Compare query-string versions, filename versions, content hashes and CDN purges as cache-busting strategies
  - Trace how a build tool produces fingerprinted filenames and rewrites references to them
  - Design the Cache-Control policy and deploy order for HTML, hashed assets and unhashed files
  - Diagnose errors such as missing chunks after a deploy
---

## Introduction

You fix a bug in `app.js`, deploy, and tell your team it is live. An hour later a user reports the same bug. Their browser is still running the old `app.js` — because last week your server sent it with `Cache-Control: max-age=604800`, and for seven days the browser is entitled to use it without asking ([[b3-http-caching]]).

You face a dilemma. Long cache lifetimes make repeat visits fast: no requests, no round trips. But during the lifetime, nothing you do on the server reaches the user. A browser holding a fresh copy does not contact you, so you cannot tell it the file changed. You cannot purge a user's browser.

**Cache busting** resolves the dilemma by making updates use a **different URL**. The cache key is the URL, so a new URL is a cache miss by definition: the browser downloads the new file, while the old file stays in cache, harmlessly unused. Do this well and you get both properties at once — assets cached for a year *and* users on new code the moment they load the page. The standard technique, putting a hash of the file's content in its name, is taught in the [[b3-fingerprinting-assets]] section below.

## Before you start

- **HTTP caching** — `Cache-Control`, `max-age`, `no-cache`, `immutable`, freshness vs validation. See [[b3-http-caching]].
- **How a page loads its assets** — HTML referencing scripts and stylesheets. See [[b3-critical-rendering-path]].
- **Bundlers at a high level** — a build step turns source files into output files. See [[b2-vite-typescript]].

## The intuition

Imagine a library that lends books and tells readers to keep them for a year. If the publisher fixes a typo, the library cannot recall the copies. What it can do is publish a **second edition** with a new catalogue number and update the catalogue. Anyone who looks at the catalogue sees the new number and borrows the new edition. Their old copy is not wrong; it is simply no longer referenced.

On the web, the "catalogue" is the HTML document and the "catalogue number" is the asset URL. That reveals the one rule the whole technique depends on: the catalogue itself must never be kept for a year. **HTML must be revalidated on every load**, so that users always see the latest asset URLs.

## The strategies

There are four ways to make updates reach users, in roughly historical order.

### 1. Short lifetimes everywhere

Send `Cache-Control: no-cache` (always revalidate) or a short `max-age` on everything. Nothing is ever badly stale, but every page load revalidates every asset. With 60 assets that is 60 round trips, each mostly a `304`. This is correct but slow, and it is not really cache busting — it gives up on long caching.

### 2. Query-string versions

Keep the filename and append a version: `app.js?v=42`, bumped by hand or by build number on each release.

```html
<script src="/app.js?v=42"></script>
```

The query string is part of the URL, so `?v=43` is a cache miss everywhere. The approach is simple, but has three weaknesses. The version is per *release*, not per *file*, so every asset is re-downloaded on every deploy even if it did not change. Forgetting to bump it ships stale code. And some older proxies and CDN configurations ignore query strings when caching, or refuse to cache URLs with them at all — check your CDN's cache-key settings before relying on it.

### 3. Fingerprinted filenames

Put a hash of the file's content into its name: `app.3f9a1c.js`. The URL changes exactly when the content changes, so unchanged files keep their URL (and their cache entries) across deploys. This is what every modern bundler does by default for production builds and is the subject of the next section.

### 4. CDN purge (invalidation)

Keep the URL and tell the CDN to drop its copy (most CDNs have a purge API). This fixes the shared cache but **not browsers**: anyone holding a fresh copy keeps it. Purging is the right tool for content whose URL must stay stable — the HTML document, `robots.txt`, an image at a public URL — and for which browsers get a short lifetime. See [[d5-cdn-ttl-invalidation]] for the CDN side.

| Strategy | Unchanged files re-downloaded? | Works on browsers? | Typical use |
|---|---|---|---|
| Short lifetimes | Revalidated every load | Yes | HTML, `sw.js` |
| `?v=` query string | Yes, every release | Yes, mostly | Legacy sites, quick fixes |
| Content hash in filename | No | Yes | JS, CSS, fonts, images from a build |
| CDN purge | No | No | Stable URLs with short browser lifetimes |

## Asset Fingerprinting / Hashing {#b3-fingerprinting-assets}

**Asset fingerprinting** means naming each built file after a hash of its own content, such as `app.3f9a1c.js` instead of `app.js`. A **hash function** turns any input into a short fixed-length string; the same input always gives the same output, and any change to the input — even one character — gives a completely different output. So the filename becomes a fingerprint of the content: same bytes, same name; different bytes, different name.

That property is exactly what long caching needs. Because a URL like `/assets/app.3f9a1c.js` can only ever contain one version of the file, it is safe to send:

```http
Cache-Control: public, max-age=31536000, immutable
```

A year of freshness, and `immutable` to suppress revalidation on reload. When the code changes, the build produces `app.b71e04.js`, the HTML points to it, and the browser downloads it on the next page load.

### What the build does

The program below performs the core of what Vite, webpack, Rollup or esbuild do: hash each file's content, build a manifest mapping logical names to hashed names, and rewrite the HTML to reference the hashed names. It uses the Web Crypto API's SHA-256, available in browsers and in Node 20+.

```js title="fingerprint.js"
async function contentHash(text, length = 8) {
  const bytes = new TextEncoder().encode(text);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  const hex = [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, '0'));
  return hex.join('').slice(0, length);
}

async function build(sources, html) {
  const manifest = {};
  for (const [name, content] of Object.entries(sources)) {
    const dot = name.lastIndexOf('.');
    manifest[name] = `${name.slice(0, dot)}.${await contentHash(content)}${name.slice(dot)}`;
  }
  let page = html;
  for (const [name, hashed] of Object.entries(manifest)) page = page.replace(name, hashed);
  return { manifest, page };
}

async function main() {
  const html = '<link href="app.css"><script src="app.js"></script>';
  const v1 = { 'app.js': 'console.log("v1")', 'app.css': 'body{margin:0}' };
  const v2 = { ...v1, 'app.js': 'console.log("v2")' }; // only the JS changed

  const a = await build(v1, html);
  const b = await build(v2, html);
  console.log('release 1:', a.manifest);
  console.log('release 2:', b.manifest);
  console.log('html 2   :', b.page);
  for (const name of Object.keys(v1)) {
    const same = a.manifest[name] === b.manifest[name];
    console.log(`${name}: ${same ? 'same URL, stays cached' : 'new URL, downloaded'}`);
  }
}
main();
```

```output
release 1: { 'app.js': 'app.bee07646.js', 'app.css': 'app.20077037.css' }
release 2: { 'app.js': 'app.af414ebf.js', 'app.css': 'app.20077037.css' }
html 2   : <link href="app.20077037.css"><script src="app.af414ebf.js"></script>
app.js: new URL, downloaded
app.css: same URL, stays cached
```

Only the file that changed gets a new name. A user returning after release 2 downloads one new script and reuses the stylesheet from cache — that is the per-file advantage over a `?v=` query string, which would have re-downloaded both. Eight hex characters (32 bits) is a common length: collisions between versions of the same file are very unlikely, and the name stays short. Real bundlers hash the *final* output bytes (after minification) or a hash of the inputs and their dependencies, and name it with patterns such as `[name].[contenthash].js` in webpack or `assets/[name]-[hash].js` in Vite.

### Hashes cascade through references

Files reference other files. A CSS file references a font by URL; a JavaScript entry chunk imports other chunks by URL. If the font changes, its name changes, so the CSS text that mentions it changes, so the CSS file's hash changes too. Bundlers handle this ordering for you, hashing leaves first. It has a cost: a change deep in the graph can ripple up and change the names of files whose own code did not change. Webpack's `runtimeChunk` and Vite's manifest-based chunk loading exist partly to contain this ripple, so that one changed module does not invalidate the whole bundle.

### Why the hash must come from content

Some older setups named files after the build number or timestamp (`app.20261103.js`). That changes every file's name on every build, losing the per-file advantage. Others hashed non-deterministic input — embedded build times, absolute paths, unstable module IDs — so identical source produced different names on different machines. A good fingerprint is **deterministic**: build the same source twice and you get the same names. Modern bundlers default to deterministic IDs for this reason.

### What not to fingerprint

Some URLs must stay stable because other people or systems know them: the HTML document itself, `sw.js` (the browser looks it up by URL to check for updates — see [[b3-service-worker-cache]]), `robots.txt`, `favicon.ico`, `manifest.webmanifest`, and images referenced by external sites or emails. These get short lifetimes or `no-cache` and validation instead.

## The complete policy

Put the pieces together and a production site uses three rules:

| Resource | Example | `Cache-Control` |
|---|---|---|
| Fingerprinted assets | `/assets/app.3f9a1c.js` | `public, max-age=31536000, immutable` |
| HTML documents | `/`, `/products/42` | `no-cache` (with `ETag`) |
| Stable unhashed URLs | `/sw.js`, `/favicon.ico` | `no-cache`, or a short `max-age` |

```mermaid title="What a returning visitor's browser does after a deploy"
sequenceDiagram
  participant B as Browser
  participant S as Server or CDN
  B->>S: GET / (If-None-Match: old ETag)
  S-->>B: 200 new HTML, references app.b71e04.js
  Note over B: app.20077037.css still fresh, no request
  B->>S: GET /assets/app.b71e04.js
  S-->>B: 200, max-age=31536000, immutable
```

### Deploy order and old files

Two practical rules prevent broken deploys. First, **upload new assets before switching the HTML**: if the new HTML goes live first, a user can receive HTML pointing at `app.b71e04.js` before that file exists. Second, **keep old assets for a while after a deploy**. A user who loaded the old HTML ten minutes ago still has a running page that will lazily load old chunks — such as a route split out with dynamic `import()` ([[b3-code-splitting-browser]]). If those files were deleted, the import fails with a "Failed to fetch dynamically imported module" or "ChunkLoadError". Teams keep previous releases' assets for days or weeks, and some apps catch chunk-load errors and reload the page once to pick up the new HTML.

## In real systems

Vite writes production assets to `dist/assets/` with hashed names and a `manifest.json` (when enabled) for server-side rendering frameworks to look up the right names. Next.js serves its build output under `/_next/static/` with hashed paths and sends `public, max-age=31536000, immutable` for them automatically. Rails' asset pipeline, Django's `ManifestStaticFilesStorage` and Laravel Mix do the same on the server-rendered side. CDNs are configured to cache `/assets/*` for a year and to purge or revalidate HTML on deploy.

## Trade-offs and alternatives

Fingerprinting needs a build step and a way to rewrite references, which every bundler provides but a hand-written static site does not. In exchange, it makes the best possible caching safe. Query-string versions need no build tooling and are acceptable for small sites; their cost is re-downloading everything on each release. CDN purges complement fingerprinting rather than replace it. A service worker can serve a precached version even after a deploy, so it must be updated in step with the assets.

## Common mistakes

**Long-caching the HTML.** The HTML is the catalogue; caching it means users never discover new asset URLs. Fix: `no-cache` on documents.

**Long-caching unhashed files.** `max-age=31536000` on `/logo.png` or `/app.js` makes updates impossible until the year is up. Fix: only `immutable` long caching on fingerprinted URLs.

**Deleting the previous release's assets on deploy.** Open tabs fail to load lazy chunks. Fix: keep old assets for a grace period; handle chunk errors with a reload.

**Relying on a CDN purge to update browsers.** Purges clear the CDN only. Fix: change the URL.

**Non-deterministic builds.** Every deploy renames every file. Fix: use content hashes and deterministic module IDs, and check that two builds of the same commit produce the same names.

## Interview perspective

"How do you make sure users get new JavaScript after a deploy?" is a classic. A complete answer: fingerprinted filenames with a content hash, `max-age=31536000, immutable` on those, `no-cache` with an ETag on the HTML, new assets uploaded before the HTML switches, old assets retained, and the CDN purged for the HTML. Follow-ups: "Why not `?v=`?" (all files re-downloaded per release, some caches ignore queries), "What is a ChunkLoadError?" (old page asking for a deleted chunk), and "Why does a one-line change sometimes rename many files?" (hashes cascade through references).

## Practice

1. Run `fingerprint.js`, then change only the CSS in release 2 and predict which names change.
2. Extend it so `app.js` contains the string `app.css` in its source (as an import would). Hash files in dependency order so that changing the CSS also renames the JS, and explain why that is necessary.
3. Write the `Cache-Control` rules (as a table or nginx `location` blocks) for a site with `index.html`, `/assets/*.[hash].js`, `/images/team.jpg` and `/sw.js`.
4. A user reports a blank page with "Failed to fetch dynamically imported module" after every deploy. List two causes and the fix for each.

```quiz
Q: Why does a fingerprinted filename make `max-age=31536000, immutable` safe?
- [ ] Browsers skip caching rules for files with hashes in their names
- [x] The URL changes whenever the content changes, so a given URL only ever has one version
- [ ] The hash lets the browser detect corruption and refetch
- [ ] CDNs purge hashed files automatically on deploy
> A long freshness lifetime is only dangerous when the content behind a URL can change. Content hashing ties the URL to the bytes, so new code always arrives at a new URL that the browser has never cached.
```

```quiz
Q: A team purges its CDN after every deploy but serves `app.js` (unhashed) with `max-age=86400`. Why do some users still run old code?
- [ ] The purge API is asynchronous
- [x] Purging clears the CDN, not the copies already fresh in users' browsers
- [ ] Browsers ignore `max-age` for JavaScript
- [ ] The HTML was cached by the CDN
> A browser with a fresh copy does not contact the CDN at all during `max-age`, so it never learns about the purge. Only changing the URL reaches browsers.
```

```quiz
Q: Compared with fingerprinted filenames, what is the main cost of `app.js?v=43` style versioning?
- [x] Every file's version changes each release, so unchanged files are re-downloaded too
- [ ] Query strings make the file uncacheable in all browsers
- [ ] It breaks `ETag` validation
- [ ] It requires a service worker
> The release number is shared by all files, so a one-line JS change invalidates the CSS, fonts and every other asset as well. Browsers do cache query-string URLs; some proxies and CDN configurations may not, which is a secondary risk.
```

## Quick revision {#quick-revision}

- Cache busting = change the URL so the cache key misses; you cannot reach a fresh copy in a browser any other way.
- Strategies: short lifetimes (correct, slow), `?v=release` (simple, re-downloads all), content-hash filenames (per-file, best), CDN purge (CDN only, not browsers).
- Fingerprint: `name.[contenthash].ext`; deterministic; same bytes → same name; changes cascade to files that reference them.
- Policy: hashed assets `public, max-age=31536000, immutable`; HTML `no-cache` + ETag; stable URLs (`sw.js`, favicon) `no-cache` or short.
- Deploy: upload assets first, then HTML; keep old assets; handle ChunkLoadError with a reload; purge CDN for HTML.

## Key takeaways {#key-takeaways}

- A browser holding a fresh response will not ask the server, so new content must arrive under a new URL.
- Content hashes in filenames let unchanged files keep their cache entries while changed files update immediately.
- Long, immutable caching is only safe on fingerprinted URLs; HTML must always be revalidated because it points to them.
- Deploy order and keeping old assets matter as much as headers for avoiding broken pages.
- CDN purges help stable URLs but never update copies already in browsers.
