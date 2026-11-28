---
summary: Next.js is a React framework that adds a server, file-based routing, data fetching, caching and deployment on top of React. You will learn how the App Router turns folders into routes, where code runs, how data is fetched, cached and changed, and how the pieces fit into a production architecture.
difficulty: intermediate
minutes: 75
objectives:
  - Explain which problems a React framework solves that a client-only React app leaves to you
  - Map a folder structure under app/ to URLs, layouts, loading states and error boundaries
  - Fetch data in Server Components and choose between static, dynamic and revalidated rendering
  - Implement a mutation with a Server Action and invalidate the right cached data afterwards
  - Design authentication so every protected page, action and route handler checks the user on the server
  - Compare deployment targets and explain what each one supports
---

## Introduction

React on its own is a library for describing user interfaces. It does not decide how URLs map to screens, where data comes from, how HTML reaches the browser, or how the app is built and deployed. In a client-only app built with Vite you make all of those decisions yourself, and the default result is a [[b4-csr|client-rendered]] page: an empty HTML shell, a large JavaScript bundle, and data that starts loading only after the bundle runs.

**Next.js** is a React framework that makes those decisions for you. It adds a server that can render React to HTML, a router where folders are URLs, conventions for loading and error states, a data-fetching and caching model built around [[b4-server-components|React Server Components]], a way to run mutations on the server without writing an API, and a build that produces something you can deploy.

This lesson covers the **App Router** (the `app/` directory), which has been the recommended router since Next.js 13.4 and is the default in current versions. Where behaviour changed between versions it says so; the examples target Next.js 15 and 16 with React 19. The older **Pages Router** (`pages/`, `getServerSideProps`, `getStaticProps`) still works and you will meet it in existing codebases, but new features are built for the App Router.

You will need this whenever you work on a production React site that cares about first paint, search engines, or keeping secrets and database access off the client: marketing sites, e-commerce, documentation, SaaS dashboards.

## Before you start

- [[b4-csr]], [[b4-ssr]] and [[b4-ssg]] — the three rendering strategies Next.js combines per route.
- [[b4-hydration]] — how server HTML becomes an interactive page.
- [[b4-server-components]] — the Server/Client Component split that the App Router is built on.
- [[b4-suspense]] and [[b4-error-boundaries]] — `loading.tsx` and `error.tsx` are built from them.
- [[b4-actions]] — React 19 Actions, which Server Actions plug into.
- Basic HTTP: requests, responses, status codes, headers and cookies ([[b3-cookies]]).

## The intuition

Think of a plain React app as a box of high-quality building parts. You can build anything, but first you must design the foundation, plumbing and wiring: a router, a data layer, a server for HTML, a build pipeline. A framework is a house plan with the foundation already poured. The rooms (your components) are still yours, but the plan says where the doors (routes), the wiring (data flow) and the fuse box (error handling) go.

The plan's central idea is that **every component runs on the server unless you say otherwise**. A page can query a database directly, because its code never ships to the browser. Only components marked `'use client'` become JavaScript in the bundle. So instead of "a React app that sometimes talks to a server", a Next.js app is "a server that renders React, with interactive islands that hydrate in the browser".

The analogy stops working in one place: a house plan is fixed, while Next.js lets each route choose how it renders. One route can be built once at deploy time and another rendered on every request, in the same app.

## Why React Frameworks Exist {#b4-why-react-frameworks}

A **React framework** is a layer around React that supplies the parts every production app needs and React deliberately leaves out: routing, data loading, server rendering, bundling and deployment conventions. Next.js, React Router in framework mode (formerly Remix), TanStack Start and Gatsby are examples. The React team has recommended starting new apps with a framework since the 2023 react.dev documentation, because the parts are hard to build well and they depend on each other.

Consider what a client-only app built with `createRoot` and a client router does when a user opens `/products/42`:

1. The server returns `index.html` with an empty `<div id="root">`.
2. The browser downloads the JavaScript bundle and runs it.
3. React renders the product page component, which starts a `fetch` in an effect.
4. The data arrives and the page finally shows the product.

Each step waits for the previous one. That chain is called a **waterfall**, and it has three costs. First paint waits for the whole bundle. Search engines and link-preview bots that do not run JavaScript see an empty page. And if the product component renders a reviews component that fetches its own data, a second waterfall starts only after the first finishes.

Fixing this by hand means solving several problems that are tangled together:

| Problem | What you have to build without a framework |
|---|---|
| Fast first paint, SEO | A Node server that renders React to HTML and sends data for [[b4-hydration\|hydration]] |
| Data waterfalls | A way to know a route's data needs before rendering it, so fetches start in parallel |
| Code splitting | Splitting the bundle per route so `/admin` code is not shipped to `/` visitors |
| Mutations | API endpoints, request validation, and code to refresh stale UI afterwards |
| Caching | Deciding which pages can be built once and which must be fresh per request |
| Secrets | Keeping database credentials and API keys out of the bundle |

These pieces interlock. The router must know about data loading to avoid waterfalls; server rendering must know about routing to render the right page; code splitting must follow routes. This is why frameworks exist: the value is less in any one feature than in the fact that they are designed together.

Next.js's particular answer is **route-based architecture plus Server Components**. Because routes are files, the build knows every route and can split code and pre-render static ones. Because components run on the server by default, data fetching happens next to the database, before HTML is sent, and the code that does it adds nothing to the bundle.

A framework is not always the right call. An embeddable widget, a browser extension, or an internal tool behind a login with no SEO needs may be simpler as a Vite single-page app. You trade control and simplicity for the framework's conventions, and with Next.js some features (such as image optimisation and incremental regeneration) need a server or a platform that supports them. The rest of this lesson shows what you get in exchange.

## App Router Concepts {#b4-next-app-router}

The **App Router** is Next.js's router built on React Server Components. It lives in the `app/` directory, and its basic rule is that **folders define URL segments and special file names define what a segment does**.

```text title="Project structure"
app/
  layout.tsx          -> root layout, wraps every page
  page.tsx            -> "/"
  about/
    page.tsx          -> "/about"
  blog/
    layout.tsx        -> wraps everything under /blog
    page.tsx          -> "/blog"
    [slug]/
      page.tsx        -> "/blog/hello-world", "/blog/any-slug"
  api/
    health/
      route.ts        -> GET /api/health (a route handler, not a page)
```

A folder without a `page.tsx` is not a route by itself; it only groups children. Other files in a folder (components, utilities, tests) are not routable, so you can **colocate** code next to the route that uses it.

The special files, and what Next.js does with each:

| File | Role |
|---|---|
| `page.tsx` | The UI for the URL; makes the segment publicly reachable |
| `layout.tsx` | Shared UI that wraps the segment and its children and stays mounted across navigation |
| `template.tsx` | Like a layout, but remounts on every navigation |
| `loading.tsx` | Suspense fallback for the segment |
| `error.tsx` | Error boundary for the segment |
| `not-found.tsx` | UI for `notFound()` and unmatched URLs |
| `route.ts` | An HTTP endpoint (GET, POST, …) instead of a page |

### Server Components by default

Every component in `app/` is a **Server Component** unless its file, or a file that imports it, starts with `'use client'`. Server Components run only on the server (at build time or per request). They can be `async`, can read files, query databases and use secrets, and their code is never sent to the browser. They cannot use state, effects, or browser APIs, because there is no browser where they run.

**Client Components** are the ones marked `'use client'`. They are rendered to HTML on the server too, then hydrated in the browser, where they can use `useState`, event handlers and `window`. The `'use client'` directive marks a **boundary**: the file and everything it imports become part of the client bundle.

```tsx title="app/products/[id]/page.tsx"
import { db } from '@/lib/db';
import { AddToCartButton } from './add-to-cart-button';

// Server Component: async, talks to the database, ships no JavaScript.
export default async function ProductPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const product = await db.product.findUnique({ where: { id } });

  return (
    <main>
      <h1>{product?.name}</h1>
      <p>{product?.description}</p>
      {/* Only this small piece becomes client JavaScript. */}
      <AddToCartButton productId={id} />
    </main>
  );
}
```

```tsx title="app/products/[id]/add-to-cart-button.tsx"
'use client';

import { useState } from 'react';

export function AddToCartButton({ productId }: { productId: string }) {
  const [added, setAdded] = useState(false);
  return (
    <button onClick={() => setAdded(true)}>
      {added ? 'Added' : `Add ${productId} to cart`}
    </button>
  );
}
```

The page reads from the database and renders the heading and description as HTML. The browser receives that HTML plus the JavaScript for `AddToCartButton` only. Props passed from a Server Component to a Client Component must be serialisable (strings, numbers, plain objects, arrays, Dates, Promises, and Server Actions), because they travel over the network. Passing a regular function such as `onClick={() => …}` from a Server Component is an error.

Note `params: Promise<…>`. Since Next.js 15, `params` and `searchParams` are Promises that you `await`; in Next.js 14 they were plain objects. Next.js 15 still allowed synchronous access with a warning to ease migration; Next.js 16 removed it.

### How a request is served

On the first visit, Next.js matches the URL to a chain of layouts and a page, renders the Server Components, and produces two things: HTML for the first paint, and the **RSC payload**, a compact description of the rendered Server Component tree with placeholders where Client Components go. The browser paints the HTML, loads the client JavaScript, and hydrates.

On later navigations through `<Link>`, the browser does not load a new HTML document. The client router asks the server only for the RSC payload of the segments that changed, and React merges it into the existing tree. Layouts that both URLs share are not re-rendered, and their client state (an open sidebar, a scroll position, text in a search box) survives. `<Link>` also **prefetches** routes when the link enters the viewport in production, so many navigations feel instant.

```mermaid title="First load versus client navigation"
sequenceDiagram
    participant B as Browser
    participant N as Next.js server
    B->>N: GET /blog/hello (first visit)
    N-->>B: HTML + RSC payload + script tags
    Note over B: paint, then hydrate client components
    B->>N: navigate to /blog/other (via Link)
    N-->>B: RSC payload for the changed segment only
    Note over B: React merges it; blog layout stays mounted
```

### Route handlers

A `route.ts` file exports functions named after HTTP methods. It uses the Web `Request` and `Response` APIs. Use route handlers for webhooks, endpoints called by mobile apps or third parties, and anything that is not a page. You do not need them for your own pages' data, because Server Components can fetch directly.

```ts title="app/api/health/route.ts"
export async function GET() {
  return Response.json({ ok: true, time: new Date().toISOString() });
}
```

A folder cannot contain both `page.tsx` and `route.ts`, since both would answer the same URL.

## Layouts & Pages {#b4-next-layouts-pages}

A **page** is the component Next.js renders for a URL: `app/dashboard/page.tsx` is the content of `/dashboard`. A **layout** is a component that wraps a page and every page below it in the folder tree. Layouts nest: the root layout wraps the dashboard layout, which wraps the dashboard page.

```tsx title="app/layout.tsx"
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: { default: 'Acme', template: '%s | Acme' },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
```

```tsx title="app/dashboard/layout.tsx"
import { Sidebar } from './sidebar';

export default function DashboardLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="dashboard">
      <Sidebar />
      <section>{children}</section>
    </div>
  );
}
```

For the URL `/dashboard/settings`, React renders this tree:

```text title="Rendered tree for /dashboard/settings"
RootLayout
  DashboardLayout
    SettingsPage   (app/dashboard/settings/page.tsx)
```

The **root layout** is required and must render `<html>` and `<body>`; Next.js does not add them for you. It is the only place for those tags.

### Why layouts do not re-render

When the user moves from `/dashboard/settings` to `/dashboard/billing`, only the page changes. `RootLayout` and `DashboardLayout` are kept mounted, their Client Components keep their state, and the server does not re-run them. This is called **partial rendering**, and it is why the sidebar does not flicker or lose its scroll position.

That design has a consequence beginners trip over: **a layout does not receive `searchParams`**, and it cannot read the current pathname on the server, because if it depended on them it would have to re-render on every navigation. A layout that needs to highlight the active link uses the `usePathname()` hook in a small Client Component:

```tsx title="app/dashboard/nav-link.tsx"
'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

export function NavLink({ href, children }: { href: string; children: React.ReactNode }) {
  const active = usePathname() === href;
  return (
    <Link href={href} aria-current={active ? 'page' : undefined}>
      {children}
    </Link>
  );
}
```

If you need a wrapper that **does** reset on every navigation (for example, to replay an enter animation or reset a form), use `template.tsx` instead. It sits in the same position as a layout but gets a new key per URL, so its children remount.

### Metadata

Layouts and pages can export a `metadata` object or an async `generateMetadata` function to set `<title>`, description and Open Graph tags. Next.js merges metadata from the root down, so a page's `title` fills the root layout's `template`: a page exporting `title: 'Settings'` produces `<title>Settings | Acme</title>`. Because metadata is resolved on the server, crawlers see it in the initial HTML.

```tsx title="app/blog/[slug]/page.tsx (metadata part)"
export async function generateMetadata({
  params,
}: {
  params: Promise<{ slug: string }>;
}) {
  const { slug } = await params;
  const post = await getPost(slug);
  return { title: post.title, description: post.excerpt };
}
```

If `getPost` is also called by the page, the two calls are deduplicated within the request when `getPost` uses `fetch` or is wrapped in React's `cache()` (covered in [[b4-next-data-fetching]]).

### Pages are leaves

Only `page.tsx` makes a URL reachable. A folder with a layout but no page produces a 404 at its own URL, while its children still work. Pages are always the leaf of the tree for their URL, and they are the only special file that receives `searchParams`.

## Routing & Dynamic Routes {#b4-next-routing}

**Routing** in the App Router is the mapping from URL to folder. Fixed folder names match fixed URL segments. Folder names in brackets create **dynamic segments** that match any value and pass it to the page as a parameter.

| Folder | Matches | `params` |
|---|---|---|
| `app/blog/[slug]/page.tsx` | `/blog/hello` | `{ slug: 'hello' }` |
| `app/shop/[...path]/page.tsx` (catch-all) | `/shop/a/b/c` | `{ path: ['a', 'b', 'c'] }` |
| `app/docs/[[...path]]/page.tsx` (optional catch-all) | `/docs` and `/docs/a/b` | `{}` and `{ path: ['a', 'b'] }` |

A catch-all `[...path]` requires at least one segment, so `/shop` alone does not match it; the optional form `[[...path]]` also matches the bare parent URL. Values arrive as strings, already URL-decoded, so validate and convert them (`Number(id)`, a schema check) before trusting them.

### Pre-rendering dynamic routes

By default a dynamic route is rendered when requested. If you know the values in advance, export `generateStaticParams` and Next.js renders those pages at build time:

```tsx title="app/blog/[slug]/page.tsx"
import { notFound } from 'next/navigation';

export async function generateStaticParams() {
  const posts = await fetch('https://cms.example.com/posts').then((r) => r.json());
  return posts.map((post: { slug: string }) => ({ slug: post.slug }));
}

export default async function PostPage({
  params,
}: {
  params: Promise<{ slug: string }>;
}) {
  const { slug } = await params;
  const post = await getPost(slug);
  if (!post) notFound();
  return <article><h1>{post.title}</h1></article>;
}
```

A slug that was not returned by `generateStaticParams` is still rendered on its first request and then cached, unless the route exports `dynamicParams = false`, in which case unknown slugs return 404. `notFound()` throws a special error that stops rendering and shows the nearest `not-found.tsx` with a 404 status.

### Organising without changing URLs

Two folder conventions change structure without changing the URL:

- **Route groups** — a folder in parentheses, such as `(marketing)`, is left out of the URL. `app/(marketing)/pricing/page.tsx` serves `/pricing`. Groups let different sections have different layouts: `(marketing)/layout.tsx` with a public header and `(app)/layout.tsx` with a dashboard shell.
- **Private folders** — a folder starting with an underscore, such as `_components`, is never routable, which makes intent explicit.

### Navigating

Use `<Link href="/blog/hello">` for links: it renders a real `<a>` (so it works without JavaScript and is accessible) and upgrades to client navigation with prefetching. For navigation from code, such as after a successful form submission in a Client Component, use the `useRouter()` hook from `next/navigation` (`router.push('/done')`). On the server, `redirect('/login')` throws a special error that sends the user elsewhere; it works in Server Components, Server Actions and route handlers.

### Advanced: parallel and intercepting routes

A folder starting with `@`, such as `@analytics`, is a **slot** — a **parallel route**. The parent layout receives it as a prop next to `children` and can render several independent sections, each with its own loading and error states. **Intercepting routes** (folders such as `(.)photo/[id]`) let a link open a route inside the current layout, typically as a modal, while a direct visit or refresh of the same URL shows the full page. Photo galleries and login modals are the classic uses. These are powerful but add complexity; reach for them when a feature needs them, not by default.

## Loading & Error UI {#b4-next-loading-errors}

**Loading UI** and **error UI** in the App Router are files that Next.js wraps around a route segment so that slow data shows a placeholder and failures show a fallback, instead of a blank screen or a crashed app. They are built on two React features: [[b4-suspense]] and [[b4-error-boundaries]].

### loading.tsx

Put a `loading.tsx` next to a `page.tsx` and Next.js wraps the page in a Suspense boundary that uses it as the fallback. The effective tree is:

```tsx title="What Next.js builds for one segment (conceptual)"
<Layout>
  <ErrorBoundary fallback={<Error />}>
    <Suspense fallback={<Loading />}>
      <Page />
    </Suspense>
  </ErrorBoundary>
</Layout>
```

Because the layout is outside the boundary, it stays visible while the page loads. On navigation the user sees the shared layout plus the loading skeleton immediately, and the page content replaces it when its data is ready. On a first visit with server rendering, this works through **streaming**: the server sends the HTML for the layout and the fallback first, keeps the connection open, and streams the page's HTML when it is ready, together with a small script that swaps it in. See [[b4-streaming-ssr]].

```tsx title="app/dashboard/loading.tsx"
export default function Loading() {
  return <div className="skeleton" aria-busy="true">Loading dashboard…</div>;
}
```

`loading.tsx` covers the whole page. For finer control, put `<Suspense>` boundaries inside the page around the slow parts, so the fast parts appear first:

```tsx title="app/dashboard/page.tsx"
import { Suspense } from 'react';

export default function Dashboard() {
  return (
    <>
      <h1>Dashboard</h1>
      <Suspense fallback={<p>Loading revenue…</p>}>
        <Revenue /> {/* async Server Component that takes 2 s */}
      </Suspense>
      <Suspense fallback={<p>Loading orders…</p>}>
        <LatestOrders /> {/* takes 300 ms */}
      </Suspense>
    </>
  );
}
```

Both async components start rendering at the same time. The heading is sent immediately, orders appear after about 300 ms and revenue after about 2 s, independently. Without the boundaries, the whole page would wait for the slowest one.

### error.tsx

`error.tsx` creates an error boundary around the segment's page (and its children). It must be a Client Component, because error boundaries are a client-side React feature, and it receives the `error` and a `reset` function that re-renders the segment:

```tsx title="app/dashboard/error.tsx"
'use client';

export default function DashboardError({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return (
    <div role="alert">
      <p>Could not load the dashboard.</p>
      <button onClick={() => reset()}>Try again</button>
    </div>
  );
}
```

In production, errors thrown in Server Components reach the client with the message replaced by a generic one and a `digest` — a hash you can match against server logs. This stops stack traces and internal details (such as a database error mentioning table names) from leaking to users.

Three boundary rules are worth memorising:

1. **An `error.tsx` does not catch errors in the layout of the same segment**, because the boundary sits inside that layout. To catch a layout's errors, put `error.tsx` in the parent segment.
2. **The root layout's errors need `app/global-error.tsx`**, which replaces the root layout when active and therefore must render its own `<html>` and `<body>`.
3. **Errors in event handlers and async code after render are not caught** by boundaries — the same rule as in plain React. Handle them with `try/catch` or state.

### not-found.tsx

Calling `notFound()` from a page or layout renders the nearest `not-found.tsx` and sets a 404 status. The root `app/not-found.tsx` also handles URLs that match no route. Use it for "this product does not exist" rather than throwing a generic error, so users see a helpful message and search engines get the right status code.

## Data Fetching {#b4-next-data-fetching}

**Data fetching** in the App Router means getting data inside Server Components, during rendering on the server, instead of in browser effects. An async Server Component awaits its data and returns JSX; the HTML that reaches the browser already contains the result.

```tsx title="app/orders/page.tsx"
import { db } from '@/lib/db';
import { getCurrentUser } from '@/lib/auth';

export default async function OrdersPage() {
  const user = await getCurrentUser();
  const orders = await db.order.findMany({
    where: { userId: user.id },
    select: { id: true, total: true, status: true }, // only what the UI needs
  });

  return (
    <ul>
      {orders.map((o) => (
        <li key={o.id}>{o.status}: {o.total}</li>
      ))}
    </ul>
  );
}
```

There is no API endpoint, no loading state in the component and no `useEffect`. The query runs next to the database, the credentials never reach the browser, and the ORM is not in the client bundle. Compare this with [[b4-fetching-in-effects|fetching in effects]], which delays data until after hydration and removes it from the server HTML.

### Avoiding waterfalls

`await` pauses the function, so two awaits in a row run one after the other. If the requests are independent, start them together:

```tsx title="Sequential versus parallel"
// Sequential: total time = user + posts
const user = await getUser(id);
const posts = await getPosts(id);

// Parallel: total time = the slower of the two
const [user2, posts2] = await Promise.all([getUser(id), getPosts(id)]);
```

Waterfalls also happen across components: a parent that awaits data and then renders a child that awaits its own data creates a chain. Fetch in the component that needs the data and let siblings run concurrently, using `<Suspense>` boundaries to stream them independently.

### Request deduplication

It is normal for a layout, a page and `generateMetadata` to all need the current user. Rather than threading the value through props, each can call `getCurrentUser()`. Two mechanisms make that cheap within a single request:

- `fetch` calls with the same URL and options in one render pass are **memoised** automatically, so the network request happens once.
- For non-`fetch` work such as a database query, wrap the function in React's `cache()`:

```ts title="lib/auth.ts"
import { cache } from 'react';
import { cookies } from 'next/headers';

export const getCurrentUser = cache(async () => {
  const token = (await cookies()).get('session')?.value;
  return token ? verifySessionAndLoadUser(token) : null;
});
```

`cache()` memoises per server request; the next request starts empty, so one user's data never leaks to another user this way.

### Keeping server code on the server

A module that reads secrets or the database should never be imported by a Client Component by mistake. Add `import 'server-only'` at its top: the build fails if a Client Component imports it. Environment variables are also protected by naming: only variables prefixed `NEXT_PUBLIC_` are inlined into client code; others are `undefined` in the browser. See [[b4-server-only-code]].

### When client fetching still makes sense

Data that changes while the user watches (live prices, chat messages, polling dashboards), or that depends on client-only state (an infinite scroll position), is still fetched in the browser, usually through a library such as [[b4-tanstack-query]]. A common pattern is to load the first page on the server and pass it to the client library as initial data, so first paint is fast and later updates happen in the browser.

## Caching & Revalidation {#b4-next-cache-revalidation}

**Caching** is keeping the result of work (a fetch response, a rendered page) so the next request can reuse it. **Revalidation** is deciding when that stored result is too old and must be produced again. Next.js has several caches, and most confusion about Next.js comes from not knowing which one is answering.

### The layers

| Layer | Where | What it stores | Lifetime |
|---|---|---|---|
| Request memoisation | Server, one request | Return values of `fetch` and `cache()` | That request only |
| Data Cache | Server, persistent | `fetch` responses you opt in to caching | Until revalidated |
| Full Route Cache | Server, persistent | Rendered HTML and RSC payload of static routes | Until revalidated or redeployed |
| Router Cache | Browser memory | RSC payloads of visited and prefetched routes | The session, with time limits |
| CDN / HTTP cache | In front of the server | Responses with cache headers | Per `Cache-Control` |

The defaults changed in **Next.js 15**: `fetch` requests are no longer cached by default, GET route handlers are not cached by default, and the client Router Cache no longer reuses page segments for dynamic routes (`staleTimes.dynamic` defaults to 0). In Next.js 14 the opposite was true, which surprised many developers who saw stale data. When reading older tutorials, check the version.

### Static and dynamic routes

At build time Next.js tries to render each route once and store it in the Full Route Cache. A route becomes **dynamic** (rendered per request) when it uses request-time information: `cookies()`, `headers()`, `searchParams`, `connection()`, or an uncached data fetch. A route that uses none of these is **static**. `next build` prints which routes are which, and checking that output is the fastest way to catch a page that you expected to be static but is not.

You can set the behaviour explicitly with route segment config:

```ts title="Route segment config"
export const dynamic = 'force-static'; // or 'force-dynamic'
export const revalidate = 3600;        // regenerate at most once an hour
```

### Time-based revalidation

Time-based revalidation is **stale-while-revalidate**: after the period passes, the next visitor still gets the old page immediately, and that visit triggers a regeneration in the background. The visitor after that gets the new page. Nobody waits for the rebuild, at the cost of one stale response. This small model shows the exact sequence:

```js title="isr-model.mjs"
// A tiny model of time-based revalidation (stale-while-revalidate).
function createIsrCache(render, revalidateSeconds) {
  let entry = null; // { html, generatedAt }
  let regenerating = false;

  return async function get(now) {
    if (!entry) {
      entry = { html: await render(now), generatedAt: now };
      return `MISS  -> ${entry.html}`;
    }
    const age = now - entry.generatedAt;
    if (age < revalidateSeconds) return `HIT   -> ${entry.html}`;
    if (!regenerating) {
      regenerating = true;
      // Serve the old page now; rebuild in the background for the next visitor.
      render(now).then((html) => {
        entry = { html, generatedAt: now };
        regenerating = false;
      });
    }
    return `STALE -> ${entry.html}`;
  };
}

let price = 100;
const render = async (now) => `<p>price ${price} (built at t=${now})</p>`;
const get = createIsrCache(render, 60);

console.log('t=0  ', await get(0));
console.log('t=30 ', await get(30));
price = 120; // the database changes
console.log('t=45 ', await get(45));
console.log('t=70 ', await get(70));
await Promise.resolve(); // let the background render finish
console.log('t=71 ', await get(71));
```

```output
t=0   MISS  -> <p>price 100 (built at t=0)</p>
t=30  HIT   -> <p>price 100 (built at t=0)</p>
t=45  HIT   -> <p>price 100 (built at t=0)</p>
t=70  STALE -> <p>price 100 (built at t=0)</p>
t=71  HIT   -> <p>price 120 (built at t=70)</p>
```

The price changed at t=45, but visitors kept seeing 100 until t=71 — up to the whole revalidation period plus one request. That is fine for a blog, and wrong for a checkout page. The model simplifies the real system (Next.js keeps the cache on disk or in a shared store, and the "time" is wall-clock time), but the order of events is the same.

You can set the period per route (`export const revalidate = 60`) or per request:

```ts title="Per-fetch caching"
// Cached in the Data Cache, refreshed at most every 60 s, tagged for invalidation.
const res = await fetch('https://api.example.com/products', {
  next: { revalidate: 60, tags: ['products'] },
});

// Cached until explicitly invalidated.
await fetch(url, { cache: 'force-cache' });
```

### On-demand revalidation

Waiting for a timer is wasteful when you know exactly when data changed: right after a mutation, or when a Content Management System (CMS) sends a webhook. **On-demand revalidation** marks cached data stale immediately:

- `revalidatePath('/products')` — invalidates the cached render of a path.
- `revalidateTag('products')` — invalidates every cached fetch tagged `products`, on every page that used it.

Tags scale better than paths: one product edit may affect the product page, the category page and the home page, and tagging the data means you do not need to list every URL. In **Next.js 16**, `revalidateTag` takes a second argument naming a cache profile (`revalidateTag('products', 'max')` gives stale-while-revalidate behaviour), and a new `updateTag('products')`, usable only in Server Actions, expires the data immediately so the user who made a change sees it on the next render ("read your own writes").

```ts title="app/api/cms-webhook/route.ts"
import { revalidateTag } from 'next/cache';

export async function POST(request: Request) {
  if (request.headers.get('x-webhook-secret') !== process.env.CMS_WEBHOOK_SECRET) {
    return new Response('Unauthorized', { status: 401 });
  }
  revalidateTag('posts', 'max'); // Next.js 16 signature; in 15 use revalidateTag('posts')
  return Response.json({ revalidated: true });
}
```

### The newer model: Cache Components

Next.js 16 introduced an opt-in model, enabled with `cacheComponents: true` in `next.config.ts`, where nothing is cached unless marked with the `'use cache'` directive (on a function, component or file), with `cacheLife()` setting durations and `cacheTag()` adding tags. It combines with **Partial Prerendering**: a page's static shell is pre-rendered and dynamic holes stream in per request. The underlying ideas — cache explicitly, tag, invalidate on change — are the same as above, so learning the classic model first transfers directly.

### The Router Cache

The browser keeps RSC payloads of visited routes in memory so back/forward navigation is instant. After a mutation, a Server Action that calls `revalidatePath` or `revalidateTag` also clears the relevant client entries. A Client Component can call `router.refresh()` to re-fetch the current route from the server without losing client state.

## Server Actions {#b4-next-server-actions}

A **Server Action** is an async function that runs on the server but can be called from the browser, most often as a form's `action`. It is how you write mutations — create, update, delete — in the App Router without building an API endpoint. Next.js implements React's [[b4-server-actions|Server Functions]] feature: the `'use server'` directive tells the bundler to keep the function on the server and give the client a reference to it instead.

```ts title="app/todos/actions.ts"
'use server';

import { z } from 'zod';
import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { getCurrentUser } from '@/lib/auth';

const TodoInput = z.object({ title: z.string().trim().min(1).max(200) });

export async function addTodo(prevState: { error?: string }, formData: FormData) {
  const user = await getCurrentUser();
  if (!user) return { error: 'Please sign in.' };

  const parsed = TodoInput.safeParse({ title: formData.get('title') });
  if (!parsed.success) return { error: 'Title must be 1-200 characters.' };

  await db.todo.create({ data: { title: parsed.data.title, userId: user.id } });
  revalidatePath('/todos'); // the list on /todos will show the new item
  return {};
}
```

```tsx title="app/todos/new-todo-form.tsx"
'use client';

import { useActionState } from 'react';
import { addTodo } from './actions';

export function NewTodoForm() {
  const [state, formAction, isPending] = useActionState(addTodo, {});
  return (
    <form action={formAction}>
      <input name="title" required />
      <button disabled={isPending}>{isPending ? 'Adding…' : 'Add'}</button>
      {state.error && <p role="alert">{state.error}</p>}
    </form>
  );
}
```

### What happens on submit

1. The user submits the form. React prevents the full-page navigation and sends a POST request to the current URL carrying the form data and an **action ID** that identifies `addTodo`.
2. On the server, Next.js finds the function by ID and runs it.
3. The action checks the user, validates input, writes to the database and calls `revalidatePath('/todos')`.
4. The response carries the action's return value and, because a path was revalidated, a fresh RSC payload for the page. React updates the list and `useActionState` delivers `state` to the form, all in one round trip.

If JavaScript has not loaded yet (or failed), a form whose `action` is a Server Action still submits as a normal HTML form POST, and the server renders the result. This **progressive enhancement** comes free when the action is passed to `<form action>` and the form is rendered by a Server Component or through `useActionState`.

[[b4-use-action-state]] gives pending state and the returned result; `useFormStatus` gives pending state to a submit button nested in the form; `useOptimistic` shows the new item before the server confirms. See [[b4-form-actions]].

### Server Actions are public endpoints

This is the most important security fact about them: **every exported Server Action is reachable by anyone who can send an HTTP POST**. Hiding the button in the UI does not protect it. The action ID is in the client bundle, and an attacker can call it with any arguments. So every action must:

- **Authenticate and authorise** inside the action — check who the user is and whether they may modify *this* record — not only in the page that shows the form.
- **Validate input** with a schema; `FormData` values are untrusted strings, and typed parameters are not checked at runtime.
- **Return only safe data**; return values are sent to the browser.

Next.js adds some protection: actions only accept POST, it compares the `Origin` header with the host to block cross-site requests (a defence against [[b3-csrf|CSRF]]; extra trusted origins go in `serverActions.allowedOrigins`), action IDs are unguessable and change between builds, unused actions are removed from the build, and values captured in a closure of an inline action are encrypted before being sent to the client. The default request body limit is 1 MB (`serverActions.bodySizeLimit`). None of these replace the authorisation check.

Use Server Actions for mutations triggered from your own UI. Use route handlers for webhooks, public APIs and clients that are not your Next.js frontend. Server Actions are called sequentially per client and are not designed for reading data; fetch reads in Server Components.

## SSR / SSG / ISR Strategies {#b4-next-rendering-strategies}

**Rendering strategy** means when a page's HTML is produced: at build time, on every request, or at build time with periodic refreshes. Next.js chooses per route, mostly from what the route's code does, so one app can mix all three.

| Strategy | HTML produced | How you get it in the App Router | Typical page |
|---|---|---|---|
| [[b4-ssg\|SSG]] (Static Site Generation) | Once, at build | Default when the route uses no request data | Docs, marketing, blog post |
| ISR (Incremental Static Regeneration) | At build, refreshed after a period or on demand | `revalidate` export, `fetch` with `next.revalidate`, `revalidateTag` | Product catalogue, news index |
| [[b4-ssr\|SSR]] (Server-Side Rendering) | On every request | Using `cookies()`, `headers()`, `searchParams`, uncached fetches, or `dynamic = 'force-dynamic'` | Dashboard, search results, cart |
| [[b4-csr\|CSR]] (Client-Side Rendering) | In the browser | Client Component fetching after mount | Live widgets inside a page |

All four are still React Server Component rendering in the App Router. "Static" and "dynamic" describe **when** the server render happens, not a different programming model. The same `async function Page()` becomes SSG, ISR or SSR depending on whether it reads request data and how its fetches are cached.

```mermaid title="How Next.js decides a route's rendering"
flowchart TD
    A["Route renders"] --> B{"Uses cookies, headers, searchParams or uncached fetch?"}
    B -- yes --> C["Dynamic: render per request (SSR)"]
    B -- no --> D{"revalidate set or tagged fetch?"}
    D -- yes --> E["Static + revalidation (ISR)"]
    D -- no --> F["Static at build (SSG)"]
```

### Choosing

Ask two questions. **Is the HTML the same for every visitor?** If it depends on who is logged in, it must be rendered per request (or the personal parts must be client-rendered inside a static shell). **How stale may it be?** Never-changing content is SSG; content that may lag by minutes is ISR; content that must be current to the second is SSR.

A product page is a good example of mixing. The description and images are the same for everyone and change rarely (ISR, invalidated by tag when edited). Stock level must be current (fetched per request inside a `<Suspense>` boundary, or client-side). "Recommended for you" depends on the user (dynamic). Next.js 16's Partial Prerendering, with `cacheComponents`, makes this mix a single route: the static shell is served instantly from cache and the dynamic sections stream in.

### Streaming is orthogonal

Streaming changes **how** dynamic HTML is delivered (in pieces as Suspense boundaries resolve), not **when** it is produced. A dynamic route with good Suspense boundaries can show its shell as fast as a static page shows everything. See [[b4-rsc-suspense-streaming]].

### Static export

`output: 'export'` in `next.config.ts` turns the whole app into plain HTML, CSS and JavaScript files for any static host. It supports SSG and client-side features only: no per-request rendering, no ISR, no Server Actions, no middleware/proxy, and no default image optimisation, because there is no server at runtime.

## Middleware Concepts {#b4-next-middleware}

**Middleware** is code that runs before a request reaches a route, and can let it through, redirect it, rewrite it to a different route, or change request and response headers. It lives in one file at the project root (or in `src/`). It is the right place for cheap, request-wide decisions: redirecting old URLs, choosing a locale from the `Accept-Language` header, running A/B test bucketing, and making a fast "is there a session cookie?" check before a protected section.

In **Next.js 16** the file was renamed from `middleware.ts` to `proxy.ts` and the exported function from `middleware` to `proxy`, to make clear it sits in front of the app like a network proxy; `proxy.ts` runs on the Node.js runtime. `middleware.ts` still works in 16 but is deprecated. Earlier versions used `middleware.ts`, which by default ran on the restricted Edge runtime (Node.js runtime became available in 15.5). The API inside is the same:

```ts title="proxy.ts (middleware.ts with export function middleware in Next.js 15)"
import { NextResponse, type NextRequest } from 'next/server';

export function proxy(request: NextRequest) {
  const hasSession = request.cookies.has('session');

  if (!hasSession && request.nextUrl.pathname.startsWith('/dashboard')) {
    const login = new URL('/login', request.url);
    login.searchParams.set('next', request.nextUrl.pathname);
    return NextResponse.redirect(login);
  }

  const response = NextResponse.next();
  response.headers.set('x-request-id', crypto.randomUUID());
  return response;
}

// Run only for these paths; skip static files and images.
export const config = {
  matcher: ['/dashboard/:path*', '/account/:path*'],
};
```

The `matcher` matters for performance: without it the function runs on every request, including JavaScript chunks and images.

The difference between a **redirect** and a **rewrite** is visible to the user. A redirect sends a 307/308 response and the browser's address bar changes. A rewrite serves a different route's content while the URL stays the same — useful for serving `/` from `/en` without showing `/en`, or for multi-tenant apps that map `customer.example.com` to `/sites/customer`.

### What middleware should not do

Middleware runs on every matched request before anything is cached or streamed, so slow middleware slows the whole site. Avoid database queries and large libraries there.

More importantly, **middleware is not your authorisation layer**. It is an optimistic first filter. In March 2025, CVE-2025-29927 showed why: in affected Next.js versions (fixed in 15.2.3, 14.2.25 and backports), a crafted `x-middleware-subrequest` header made Next.js skip middleware entirely, so apps that checked auth only in middleware exposed their protected pages. Apps that also checked the session in their pages, actions and route handlers were unaffected. Beyond bugs, middleware's matcher can miss paths, and Server Actions post to the page URL, so a matcher written for pages can easily not cover them. Keep the real check next to the data.

## Authentication Architecture {#b4-next-auth}

**Authentication** is establishing who the user is; **authorisation** is deciding what that user may do. In a Next.js app both have to be designed across several places code runs — middleware/proxy, Server Components, Server Actions, route handlers and Client Components — and the most common security bug is checking in one place and forgetting another.

### Sessions

A **session** is how the server remembers a logged-in user across requests. Two designs dominate (see [[c9-session-vs-token-auth]]):

- **Stateless (token) sessions** store signed, often encrypted, user data such as the user ID and expiry in a cookie (a JSON Web Token (JWT) or similar). The server verifies the signature on each request without a database lookup. They are cheap but hard to revoke before expiry.
- **Database sessions** store a random session ID in the cookie and the session in a database or Redis. Each check is a lookup, but logging a user out everywhere is a single delete.

Either way, the cookie should be `HttpOnly` (JavaScript cannot read it, which blunts [[b3-xss|XSS]] token theft), `Secure`, and `SameSite=Lax` or `Strict` ([[b3-cookie-samesite]]). Do not store session tokens in `localStorage`. Libraries such as Auth.js (NextAuth), Better Auth, Clerk and others implement this; the architecture below applies whichever you use.

### The data access layer

The recommended structure, from the Next.js authentication guide, is a **Data Access Layer (DAL)**: a server-only module where every function that reads or writes protected data first verifies the session.

```ts title="lib/dal.ts"
import 'server-only';
import { cache } from 'react';
import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { decrypt } from './session';
import { db } from './db';

export const verifySession = cache(async () => {
  const token = (await cookies()).get('session')?.value;
  const session = token ? await decrypt(token) : null;
  if (!session?.userId) redirect('/login');
  return { userId: session.userId as string };
});

export async function getInvoice(invoiceId: string) {
  const { userId } = await verifySession();
  // Authorisation: the WHERE clause guarantees users only see their own invoices.
  return db.invoice.findFirst({
    where: { id: invoiceId, ownerId: userId },
    select: { id: true, amount: true, status: true },
  });
}
```

Pages, Server Actions and route handlers call `getInvoice`, never the database directly, so the check cannot be forgotten. `cache()` means calling `verifySession()` in a layout, a page and three components costs one cookie decryption per request. Returning **Data Transfer Objects** (`select` with only safe fields) prevents a whole user row, password hash included, from reaching a Client Component's props.

### Where each check goes

| Place | Role | Why |
|---|---|---|
| Middleware / proxy | Optimistic redirect if no session cookie | Fast UX; never the only check |
| Layout | Avoid relying on it for auth | Layouts do not re-render on navigation between their pages, so a check there may not run |
| Page / Server Component | Verify session through the DAL before reading data | This is where data is read |
| Server Action | Verify session and ownership every time | Actions are public POST endpoints |
| Route handler | Verify session or API token | Public HTTP endpoints |
| Client Component | Show or hide UI only | Anything on the client can be changed by the user |

```mermaid title="Defence in depth for /dashboard/invoices/7"
flowchart LR
    R["Request"] --> P["Proxy: session cookie present?"]
    P -- no --> L["Redirect to /login"]
    P -- yes --> G["Page calls getInvoice(7)"]
    G --> V["DAL: verifySession()"]
    V --> Q["Query WHERE id=7 AND owner=user"]
    Q --> H["Render invoice or notFound()"]
```

### Passing user data to the client

A Client Component that needs the user (an avatar menu) should receive only the fields it shows, as props from a Server Component, or from a small context provider initialised on the server. Never pass a token or a full user object. After sign-in or sign-out in a Server Action, set or delete the cookie with `(await cookies()).set(...)` / `.delete(...)` and `redirect()`, which also refreshes server-rendered UI. For details on route-level patterns in client routers, compare [[b4-protected-routes]] and [[b4-auth-integration]].

## Deployment Concepts {#b4-next-deployment}

**Deployment** is turning the project into something that serves users. `next build` compiles the app (with Turbopack by default since Next.js 16, webpack before), pre-renders static routes, and writes the result to `.next/`. What you run afterwards depends on which features you use and where you host.

| Target | How | Supports | Notes |
|---|---|---|---|
| Node.js server | `next build && next start` | Everything | Any VM or container; you run and scale the process |
| Docker | `output: 'standalone'` | Everything | Copies only needed `node_modules` into a small folder with a `server.js` |
| Static export | `output: 'export'` | SSG and client features only | Any static host or CDN; no server at runtime |
| Managed platforms | Vercel, Netlify, Cloudflare, AWS Amplify and others | Varies by platform | Map routes to serverless/edge functions and a CDN through adapters |

Next.js is maintained by Vercel, and on Vercel every feature works without configuration. Self-hosting with `next start` also supports every feature, but some become your responsibility. Next.js 16 added a stable Build Adapters API so other platforms can integrate more cleanly.

### What self-hosting changes

- **Shared cache for ISR and the Data Cache.** By default, the cache is stored on the server's file system. With several instances behind a load balancer, each has its own copy, so a `revalidateTag` on one instance does not clear the others, and users see different versions. Configure a shared `cacheHandler` (for example backed by Redis) for multi-instance deployments.
- **A CDN in front.** Static assets under `/_next/static/` have content hashes in their names and are served with long-lived immutable cache headers, so a CDN can cache them forever. Pages are served with headers that reflect their rendering mode.
- **Image optimisation** with `next/image` runs on the server and uses CPU; on a static export or busy server you may configure an external image loader.
- **Version skew.** During a rolling deploy, a browser holding old JavaScript may call a Server Action ID that the new build does not have. Keep old assets available briefly and set a stable `NEXT_SERVER_ACTIONS_ENCRYPTION_KEY` across instances so encrypted action closures can be decrypted by any server.

### Runtimes

Server code can run on the **Node.js runtime** (full Node APIs, any npm package, the default for pages, actions and route handlers) or the **Edge runtime** (a restricted Web-API environment that starts fast and runs close to users, but lacks many Node APIs and packages). Edge only helps if your data is also close to the user; a function in Tokyo querying a database in Virginia is slower than a server next to the database.

### Environment variables and secrets

`process.env.X` is read at runtime on the server. `NEXT_PUBLIC_X` is **inlined into the client bundle at build time**, so changing it requires a rebuild, and it is visible to anyone. Never put a secret in a `NEXT_PUBLIC_` variable.

## In real systems

- **Most of the tree is server, with small client islands.** Teams keep `'use client'` at the leaves — a button, a dropdown, a chart — so that the bulk of the page ships no JavaScript. A `'use client'` near the root silently turns the whole app back into a client-rendered bundle.
- **Content sites** pre-render pages with `generateStaticParams`, tag fetches by content type, and call `revalidateTag` from a CMS webhook, so editors see changes in seconds without a rebuild.
- **SaaS dashboards** are mostly dynamic (they depend on the user), use a DAL for every read, Server Actions for mutations, and Suspense boundaries so slow widgets do not block the page.
- **E-commerce** mixes strategies on one page: cached product data, per-request stock and prices, client-side cart state.
- **Observability**: `next build` output shows static versus dynamic routes; an `instrumentation.ts` file hooks in OpenTelemetry tracing for server renders; Web Vitals are reported from the client.

## Trade-offs and alternatives

Next.js gives fast first paint, good SEO, less client JavaScript through Server Components, data access without an API layer, and one deployable unit for frontend and backend-for-frontend. It costs a steeper mental model (server versus client, several caches), server infrastructure for dynamic features, framework-specific conventions that change between major versions (the caching defaults in 15 and the middleware rename in 16 are recent examples), and some features that work most smoothly on Vercel.

Alternatives: **React Router v7 in framework mode** (the successor to Remix) centres on route loaders and actions and web-standard forms, and supports Server Components with a more explicit data model. **TanStack Start** offers type-safe routing and server functions on top of Vite. **Astro** suits content sites with little interactivity, shipping zero JavaScript by default and using React only for islands. A **Vite single-page app** is simplest for an internal tool with no SEO needs.

## Common mistakes

**`'use client'` at the top of the tree.** Marking a layout or a big page as a Client Component so one `onClick` works pulls everything it imports into the bundle and removes server data fetching. Extract the interactive part into a small Client Component and keep the parent on the server.

**Fetching in `useEffect` on pages that could fetch on the server.** It brings back the CSR waterfall and leaves the HTML empty for crawlers. Fetch in a Server Component and pass the data down.

**Checking auth only in middleware or a layout.** Middleware can be bypassed or mismatched, and layouts do not re-run on navigation between their children. Verify the session in the DAL used by pages, actions and route handlers.

**Unprotected Server Actions.** Assuming an action is private because only an admin page renders its button. Any action can be called directly; check the user and ownership inside it.

**Expecting fresh data from an old mental model.** In Next.js 14, `fetch` was cached by default and pages looked stale; in 15+ it is not cached by default, and pages may be dynamic when you expected static. Read the `next build` route table and set caching explicitly.

**Forgetting to revalidate after a mutation.** The database changes but the cached page does not. Call `revalidatePath`/`revalidateTag` (or `updateTag` in 16) in the action.

**Secrets in `NEXT_PUBLIC_` variables or in props.** Both end up in the browser. Keep secrets in server-only variables and pass Client Components only the fields they render.

**ISR on a multi-instance self-hosted deployment without a shared cache.** Instances disagree about which version is current. Configure a shared cache handler.

## Interview perspective

**"Why would you use Next.js instead of a plain React SPA?"** Name the problems: first-paint and SEO with server rendering, routing and code splitting by convention, server data access without an API, built-in caching, mutations with Server Actions. Then name when you would not: a widget, or an internal tool where a SPA is simpler.

**"What is the difference between a Server Component and a Client Component?"** Server Components run only on the server, can be async and access secrets, and add no JavaScript; Client Components hydrate in the browser and can use state, effects and events. `'use client'` marks the boundary, and props crossing it must be serialisable. A strong answer adds that Client Components are still rendered to HTML on the server.

**"Explain SSR, SSG and ISR in the App Router."** All are server rendering at different times. SSG at build, ISR at build plus stale-while-revalidate or on-demand refresh, SSR per request — chosen by whether the route uses request data and how fetches are cached. Mention that 15 changed the `fetch` default to uncached.

**"How do you secure a Server Action?"** It is a public POST endpoint: authenticate, authorise against the specific resource, validate with a schema, return minimal data. Next.js checks Origin against Host, but that does not replace authorisation.

**Follow-up: "A user edits a product but the product page shows old data for a minute. Why, and how do you fix it?"** Time-based revalidation serves stale content until the period passes and one request triggers regeneration. Fix with on-demand `revalidateTag` in the action that edits, or `updateTag` in Next.js 16 for immediate read-your-writes.

**Follow-up: "Your app uses middleware for auth. Is that enough?"** No — cite CVE-2025-29927 and matcher gaps; middleware is an optimistic filter, the DAL is the real check.

## Practice

1. Draw the `app/` folder tree for a site with a public marketing section (`/`, `/pricing`), a blog with posts at `/blog/<slug>`, and a logged-in area under `/app` with its own sidebar layout. Use route groups so the marketing and app sections have different root-level layouts.
2. Take a dashboard page that awaits `getUser()`, then `getStats()`, then `getNotifications()`. Rewrite it so independent requests run in parallel and the slowest section streams behind `<Suspense>`.
3. Run the ISR model above with `revalidateSeconds` set to 10. Predict each line before running it, then add a call at `t=12` and explain why it returns STALE or HIT.
4. Write a Server Action `deleteInvoice(id)` that is safe to call directly with any ID. List each check and what attack it prevents.
5. For an online bookshop, choose a rendering strategy for the home page, a book page, the search page and the order history page, and justify each choice in one sentence.

```quiz
Q: A layout at app/dashboard/layout.tsx checks the session and redirects to /login if it is missing. Why is this not a sufficient protection for the dashboard pages?
- [ ] Layouts cannot call redirect()
- [x] Layouts are not re-rendered when navigating between pages they wrap, and pages, actions and route handlers can be reached without the check
- [ ] Layouts run only in the browser, so the user can skip them
- [ ] Layouts run only at build time
> Partial rendering keeps a layout mounted across navigations between its children, so its check
> does not run for each page, and Server Actions and route handlers are separate entry points. The
> check belongs in a data access layer used wherever data is read. Layouts can call `redirect()`,
> and they are Server Components by default that run on the server, at build or request time.
```

```quiz
Q: In Next.js 15, a page fetches a product list with fetch(url) and no options, and does not read cookies, headers or searchParams. What happens when the data source changes?
- [ ] The page shows new data on the next request because fetch is always cached forever
- [ ] Nothing ever changes until the next deploy, because pages are always static
- [x] Without caching options the fetch is uncached, so the route is rendered dynamically and shows new data on the next request
- [ ] The browser refetches the data automatically every 60 seconds
> Since Next.js 15, `fetch` is not cached by default, and an uncached fetch makes the route dynamic,
> so each request renders with fresh data. In Next.js 14 the same code would have been cached and
> static until revalidated, which is why many old tutorials talk about stale pages. Nothing
> refetches on a timer unless you set `revalidate`.
```

```quiz
Q: Which statement about Server Actions is true?
- [ ] They can only be called by the form that renders them
- [ ] Next.js automatically checks that the caller is logged in
- [x] Each one is reachable by an HTTP POST from anyone, so it must authenticate, authorise and validate its input itself
- [ ] They run in the browser and send the result to the server
> The client receives an action ID that can be replayed with any arguments, so hiding the button is
> not protection. Next.js blocks cross-origin calls by comparing Origin with Host, but it knows
> nothing about your users. Actions run on the server; only a reference reaches the browser.
```

```quiz
Q: A page uses export const revalidate = 60. The data changes at 12:00:10, the page was generated at 12:00:00, and the next visits are at 12:01:05 and 12:01:06. What do those two visitors see?
- [ ] Both see new data
- [x] The 12:01:05 visitor sees the old page and triggers a background rebuild; the 12:01:06 visitor sees new data (once the rebuild has finished)
- [ ] Both see old data until 12:02:00
- [ ] The 12:01:05 visitor waits for a rebuild, then sees new data
> Time-based revalidation is stale-while-revalidate: the first request after the period gets the
> cached page immediately and starts regeneration; later requests get the new page once it is
> ready. Nobody waits for a rebuild, which is why the first visitor still sees old data.
```

## Quick revision {#quick-revision}

- Frameworks bundle routing, server rendering, data loading, code splitting, mutations, caching and deployment because they depend on each other.
- App Router: folders are URL segments; `page.tsx` makes a route; `layout.tsx` wraps and stays mounted; `route.ts` is an HTTP endpoint.
- Components are Server Components by default; `'use client'` marks a boundary; props across it must be serialisable.
- `params`/`searchParams` are Promises since Next.js 15.
- Dynamic segments `[id]`, catch-all `[...x]`, optional `[[...x]]`; `generateStaticParams` pre-renders; `(group)` folders do not affect URLs.
- `loading.tsx` = Suspense fallback with streaming; `error.tsx` = client error boundary (not for its own layout); `global-error.tsx` for root; `notFound()` → 404.
- Fetch in Server Components; avoid sequential awaits; dedupe with `fetch` memoisation and `cache()`; `server-only`; only `NEXT_PUBLIC_` env vars reach the client.
- Caches: request memoisation, Data Cache, Full Route Cache, Router Cache, CDN. Next.js 15: fetch and GET handlers uncached by default.
- Revalidation: time-based (stale-while-revalidate) or on-demand (`revalidatePath`, `revalidateTag`; `updateTag` in 16). Next.js 16 opt-in `'use cache'` with `cacheComponents`.
- Server Actions: `'use server'`, POST, progressive enhancement; public endpoints — authenticate, authorise, validate.
- SSG = static default, ISR = static + revalidate, SSR = uses request data; static export has no server features.
- Middleware (`proxy.ts` in 16): redirects, rewrites, headers; optimistic checks only (CVE-2025-29927).
- Auth: HttpOnly cookie session, DAL that verifies in every read, DTOs to the client.
- Deploy: `next start`, `standalone` for Docker, `export` for static; shared cache handler for multiple instances.

## Key takeaways {#key-takeaways}

- Next.js exists because routing, rendering, data loading and caching must be designed together; it does that design around route files and Server Components.
- The default is server: data fetching and secrets stay on the server, and only `'use client'` leaves become browser JavaScript.
- The file conventions (`layout`, `page`, `loading`, `error`, `not-found`, `route`) map directly onto React layouts, Suspense and error boundaries.
- Whether a route is static, revalidated or dynamic follows from what it reads and how its fetches are cached; always check the build output and know your Next.js version's defaults.
- Server Actions make mutations simple, but every one is a public endpoint that must check the user itself.
- Authorisation belongs in a data access layer used everywhere data is read or written; middleware and layouts are only first filters.
