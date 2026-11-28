---
summary: Static site generation renders pages to HTML once, at build time, and serves those files from a CDN to everyone. You will learn how a build turns routes and data into files, how pages are kept fresh with incremental regeneration, and when static is the right choice and when it is not.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what happens during a static build and what gets deployed
  - Compare SSG with SSR and CSR in terms of freshness, cost, TTFB and personalisation
  - Generate dynamic routes statically and choose a strategy for paths unknown at build time
  - Keep static content fresh with time-based and on-demand revalidation
  - Diagnose common SSG problems such as accidental dynamic rendering, stale pages and slow builds
---

## Introduction

A documentation page, a blog post or a pricing page looks the same to every visitor. With [[b4-ssr|server-side rendering]], the server would render that identical page again for every request — thousands of times a minute, producing the same bytes. That is wasted work.

**Static Site Generation (SSG)** does the rendering once, ahead of time. During the build, the framework runs your React components with their data and writes the resulting HTML to files: `/docs/intro/index.html`, `/blog/why-ssg/index.html`, and so on. Those files are deployed to a **Content Delivery Network (CDN)** — a network of servers spread around the world that caches files close to users. A request is then answered by the nearest CDN server with a ready-made file: no rendering, no database query.

SSG is about **when** HTML is produced: at build time instead of per request (SSR) or in the browser ([[b4-csr|CSR]]). It does not mean "no JavaScript". A statically generated React page still ships a client bundle and [[b4-hydration|hydrates]], so interactive parts work as usual.

Static generation powers documentation sites, marketing sites, blogs, and the catalogue pages of many shops. Frameworks that do it include Next.js, Astro, Gatsby, Docusaurus and VitePress; non-React tools such as Hugo and Jekyll follow the same idea.

## Before you start

- [[b4-ssr]] — SSG reuses server rendering; it only changes *when* it happens.
- [[b4-csr]] — the baseline both strategies improve on.
- [[b4-hydration]] — how static HTML becomes interactive in the browser.
- What a CDN cache is: a copy of a response kept near users, served until it expires or is purged.

## The intuition

A newspaper prints tonight's edition once and distributes identical copies to every shop. Nobody prints a fresh paper for each reader, and every reader gets their copy instantly from the nearest shop. The cost is freshness: news that breaks after printing waits for the next edition, unless the paper prints a special edition for that one story.

That maps closely onto SSG. The build is the printing press, CDN locations are the shops, a full rebuild is a new edition, and **incremental regeneration** is the special edition — reprinting one page without reprinting the whole paper. The analogy breaks only in that a CDN can replace a single page in seconds, whereas no printer can.

## What a static build does

A static build is a program that pretends to receive a request for every route, renders it, and saves the result.

1. **Discover routes.** Fixed routes (`/about`) are known from the file system or router config. Dynamic routes (`/blog/[slug]`) need a list of parameter values, which you supply from your data source.
2. **Load data** for each route, once, from a CMS (Content Management System), Markdown files, a database or an API.
3. **Render each route to HTML** with the same server rendering APIs SSR uses.
4. **Write files**: HTML per route, plus hashed JavaScript and CSS assets and, in frameworks such as Next.js, a data payload used for client-side navigation.
5. **Deploy** the output folder to a CDN or static host.

The program below is a miniature static site generator. It renders one page per post and collects the files in memory instead of writing them to disk.

```jsx title="mini-ssg.jsx"
import { renderToString } from 'react-dom/server';

// At build time this would come from a CMS or Markdown files.
const posts = [
  { slug: 'hello-world', title: 'Hello, world', body: 'First post.' },
  { slug: 'why-ssg', title: 'Why SSG?', body: 'Because CDNs are fast.' },
];

function PostPage({ post }) {
  return (
    <article>
      <h1>{post.title}</h1>
      <p>{post.body}</p>
    </article>
  );
}

function build() {
  const files = new Map();
  for (const post of posts) {
    const html = renderToString(<PostPage post={post} />);
    files.set(`/posts/${post.slug}/index.html`, `<!doctype html><body>${html}</body>`);
  }
  return files;
}

const output = build();
for (const [path, html] of output) {
  console.log(path);
  console.log('  ' + html);
}
console.log(`built ${output.size} pages`);
```

```output
/posts/hello-world/index.html
  <!doctype html><body><article><h1>Hello, world</h1><p>First post.</p></article></body>
/posts/why-ssg/index.html
  <!doctype html><body><article><h1>Why SSG?</h1><p>Because CDNs are fast.</p></article></body>
built 2 pages
```

Everything a real framework adds — routing conventions, asset hashing, script tags for hydration, image optimisation — is built around this loop. Notice the data was read **once per build**, not once per visitor: that is the source of both SSG's speed and its staleness. React 19 also provides `prerender` in `react-dom/static`, which, unlike `renderToString`, waits for all [[b4-suspense|Suspense]] data to resolve before returning the HTML, so pages that suspend while loading data can still be fully pre-rendered.

```mermaid title="Build once, serve many"
flowchart LR
    A["CMS / Markdown"] --> B["Build: render every route"]
    B --> C["HTML + JS + CSS files"]
    C --> D["CDN edge caches"]
    D --> E["Visitor 1"]
    D --> F["Visitor 2"]
    D --> G["Visitor N"]
```

## SSG in Next.js

In the Next.js App Router (versions 13 to 15), a route is rendered statically at build time by default as long as it does not use anything that only exists per request — `cookies()`, `headers()`, `searchParams`, or uncached data fetching. Dynamic segments list their parameters with `generateStaticParams`:

```tsx title="app/blog/[slug]/page.tsx"
import { getAllPosts, getPost } from '@/lib/posts';

// Runs at build time: one static page per returned object.
export async function generateStaticParams() {
  const posts = await getAllPosts();
  return posts.map((post) => ({ slug: post.slug }));
}

// Regenerate a page in the background at most once an hour (see ISR below).
export const revalidate = 3600;

export default async function PostPage({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = await params; // params is a Promise from Next.js 15 onward
  const post = await getPost(slug);
  return (
    <article>
      <h1>{post.title}</h1>
      <div>{post.body}</div>
    </article>
  );
}
```

This file depends on Next.js and a `posts` module, so it runs only inside a Next.js project. In the older Pages Router, the same roles are played by `getStaticPaths` (which paths to build) and `getStaticProps` (data for each path).

Next.js has changed its caching model across major versions (Next.js 15 stopped caching `fetch` by default, and Next.js 16 introduced an opt-in "Cache Components" model). The underlying idea — a page with no per-request inputs can be produced ahead of time — is stable; check the documentation for the version you use. See [[b4-next-rendering-strategies]] and [[b4-next-cache-revalidation]] for the framework details.

## Paths you did not build

A shop with two million products cannot build two million pages on every deploy. A common approach is to build only the most popular pages and generate the rest on first request:

| Option | What happens on an unknown path |
|---|---|
| Build everything (`fallback: false`, or `dynamicParams = false` in the App Router) | 404 for any path not generated at build time |
| Generate on demand, blocking (`fallback: 'blocking'`; the App Router's default `dynamicParams = true`) | The first visitor waits while the server renders it; the result is cached and served statically afterwards |
| Generate on demand with a fallback UI (`fallback: true`, Pages Router) | The first visitor sees a loading version immediately, and the real page fills in when generated |

On-demand generation turns build time from "proportional to all pages" into "proportional to the pages you choose to pre-build". It does need a server (or serverless function) able to render — a purely static host such as a plain object store cannot generate missing pages.

## Keeping static pages fresh

Static HTML is a snapshot. If a writer fixes a typo in the CMS, the deployed page will not change until something regenerates it. There are three ways to do that.

**Full rebuild.** A CMS webhook triggers your CI pipeline, which rebuilds and redeploys the whole site. Simple and fine for small sites; slow when there are tens of thousands of pages.

**Time-based revalidation**, called **Incremental Static Regeneration (ISR)** in Next.js. With `revalidate = 3600`, a page older than an hour is still served instantly to the next visitor, while a fresh version is rendered in the background and replaces it for later visitors. This is the **stale-while-revalidate** pattern: one visitor after the interval may see slightly old content, but nobody waits.

**On-demand revalidation.** The CMS calls an endpoint of yours when content changes, which calls `revalidatePath('/blog/why-ssg')` or `revalidateTag('posts')` in Next.js. Only affected pages are regenerated, within seconds of the edit. This gives near-real-time freshness while keeping static serving.

```mermaid title="Time-based revalidation (stale-while-revalidate)"
sequenceDiagram
    participant V as Visitor
    participant C as CDN / cache
    participant S as Server
    V->>C: GET /blog/why-ssg (page is 2 hours old)
    C-->>V: cached HTML, served instantly
    C->>S: regenerate in background
    S-->>C: fresh HTML replaces the cached copy
    V->>C: next request
    C-->>V: fresh HTML
```

**Preview mode** (called Draft Mode in the App Router) lets editors bypass the static cache to see unpublished content rendered on demand, without changing what the public sees.

## Comparing the strategies

| | SSG | [[b4-ssr\|SSR]] | [[b4-csr\|CSR]] |
|---|---|---|---|
| HTML produced | At build (or regeneration) | Per request on the server | In the browser |
| TTFB | Lowest (CDN file) | Higher (render + data per request) | Low (static shell) |
| Content in first HTML | Yes | Yes | No |
| Freshness | As of last build/revalidation | Always current | Always current (fetched by client) |
| Per-user personalisation in HTML | No | Yes | Yes (client-side) |
| Server cost per request | None | CPU per request | None |
| Build time | Grows with page count | Small | Small |

The key limitation is **personalisation**. A static page is the same for everyone, so it cannot contain "Hello, Asha" or a user's cart. The usual workaround is a hybrid: serve the static page and let small client components fetch user-specific parts after load, or render those parts with SSR or streaming while the rest stays static.

## In real systems

- **Documentation and blogs** are almost always fully static, often rebuilt on every merge to the main branch.
- **E-commerce** often uses static or ISR product pages for the stable parts (description, images) while prices, stock and the cart load client-side or through dynamic regions.
- **Builds depend on external systems.** If the CMS is down during a build, CI fails. Robust pipelines retry, cache the last good data, or let the build continue with the previous version of affected pages.
- **Cache headers matter.** Hashed assets (`index-4f2a1c.js`) can be cached for a year with `immutable`, because a new build produces new file names. HTML must have a short lifetime or be purged on deploy, or visitors will request old asset names that no longer exist.

## Common mistakes

**Accidentally dynamic pages.** A shared layout calls `cookies()` to read a theme preference, and every page under it silently switches from static to per-request rendering. Check the build output, which in Next.js marks each route as static or dynamic, and move per-user reads into client components or a smaller dynamic region.

**Forgetting revalidation.** Pages built once never update, and the team discovers week-old prices. Set a `revalidate` interval or wire up on-demand revalidation from the CMS.

**Build explosion.** Generating every page of a large catalogue makes builds take an hour. Pre-build the most visited pages and generate the rest on demand.

**Hydration mismatch from build-time values.** A page shows "Updated 3 minutes ago" computed at build time; when the client hydrates days later, it computes "3 days ago" and the HTML does not match. Render the absolute timestamp, and convert to relative time in an effect. See [[b4-hydration-mismatches]].

**Treating static as "no JavaScript".** Teams assume a static page is light, but a large client bundle still downloads and hydrates. Static HTML improves first paint; bundle size still needs its own work.

## Interview perspective

**"What is SSG and when would you use it?"** Rendering pages to HTML at build time and serving them from a CDN. Use it when content is the same for every user and changes much less often than it is viewed: docs, blogs, marketing, catalogue pages.

**"How do you handle content that changes after the build?"** Full rebuilds for small sites, time-based ISR for "fresh within N minutes", on-demand revalidation triggered by CMS webhooks for near-instant updates. Explain the stale-while-revalidate behaviour.

**"How do you statically generate a site with millions of pages?"** Pre-build the popular subset, generate the rest on first request and cache them, and revalidate on demand. Mention that this needs a rendering server, not only a static host.

**Follow-up: "Can a static page show the logged-in user's name?"** Not in the static HTML. Load it on the client after hydration, or render that region dynamically while the rest stays static.

## Practice

1. Extend the mini generator to also produce `/posts/index.html` listing links to every post. Then add a third post and count how many files must change.
2. For a news site with a home page, article pages and a live-scores widget, decide which parts are static, which use ISR with what interval, and which are client-side or SSR.
3. A Next.js marketing page shows up as dynamic in the build output. List three things you would look for in its layout and page code.

```quiz
Q: A page uses time-based revalidation with a 60-second interval. A visitor arrives 10 minutes after the last regeneration. What do they get?
- [ ] They wait while the server renders a fresh page, then see it
- [x] They get the existing cached page immediately, and a fresh version is generated in the background for later visitors
- [ ] A 404, because the cached page has expired
- [ ] A client-rendered page, because the static file has expired
> Time-based revalidation follows stale-while-revalidate: an expired page is still served instantly
> and triggers background regeneration. Blocking on render would defeat the purpose of static
> serving, and an expired page is not removed, so it does not 404 or fall back to CSR.
```

```quiz
Q: Which content is the poorest fit for pure SSG?
- [ ] A company's pricing page updated monthly
- [ ] API documentation regenerated on each release
- [x] A user's account balance shown in the page HTML
- [ ] A blog with a few new posts per week
> Static HTML is identical for every visitor, so it cannot contain a specific user's balance. That
> data must come from SSR or from a client-side request after load. The other three are the same
> for everyone and change far less often than they are viewed, which is exactly where SSG shines.
```

## Quick revision {#quick-revision}

- SSG: render routes to HTML at build time; serve files from a CDN; hydrate on the client.
- Build loop: discover routes → load data once → render → write HTML/assets → deploy.
- Dynamic routes: list params (`generateStaticParams`, `getStaticPaths`); unknown paths → 404 or generate on demand.
- Freshness: full rebuild, time-based ISR (stale-while-revalidate), on-demand `revalidatePath` / `revalidateTag`.
- Best TTFB and lowest cost; no per-user HTML; build time grows with page count.
- Per-request APIs (`cookies()`, `headers()`) make a Next.js route dynamic.
- Hashed assets: long immutable cache; HTML: short cache or purge on deploy.
- React 19 `prerender` (`react-dom/static`) waits for Suspense data before returning HTML.

## Key takeaways {#key-takeaways}

- SSG moves rendering to build time, so every visitor gets a pre-built file from a nearby CDN.
- Its cost is freshness, managed with rebuilds, time-based regeneration or on-demand revalidation.
- Static pages cannot be personalised in their HTML; combine them with client-side or dynamic regions.
- Large sites pre-build the popular pages and generate the long tail on demand.
- Static HTML still hydrates — fast first paint does not mean a small JavaScript bundle.
