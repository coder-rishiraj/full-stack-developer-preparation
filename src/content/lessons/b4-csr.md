---
summary: Client-side rendering sends the browser an almost empty HTML page and lets JavaScript build the whole interface. You will learn exactly what happens between the first request and the first useful pixel, why that makes CSR great for app-like products and weak for content pages, and how to make a CSR app load fast.
difficulty: intermediate
minutes: 40
objectives:
  - Trace the request-to-paint sequence of a client-rendered React app and name what blocks each step
  - Explain how CSR affects Time to First Byte, First Contentful Paint and Largest Contentful Paint
  - Choose between CSR, SSR and SSG for a given product and justify the choice
  - Diagnose and fix the common CSR problems — huge bundles, fetch waterfalls, missing loading states and leaked secrets
---

## Introduction

Open a typical React app built with Vite and choose "View page source". You will not see the product list, the dashboard or the article you are looking at. You will see something close to this:

```html title="index.html"
<!doctype html>
<html>
  <head>
    <title>Orders</title>
    <script type="module" src="/assets/index-4f2a1c.js"></script>
  </head>
  <body>
    <div id="root"></div>
  </body>
</html>
```

Everything you see on screen was created *after* that page arrived, by JavaScript running in your browser. That approach is **Client-Side Rendering (CSR)**: the server delivers a minimal HTML shell plus a JavaScript bundle, and the browser runs React to build the Document Object Model (DOM), fetch data and draw the interface.

CSR is the default shape of a **Single-Page Application (SPA)**: one HTML document is loaded once, and from then on every "page change" is JavaScript swapping components while the address bar is updated through the History API. It powers dashboards, admin tools, editors, chat apps and most things that live behind a login.

Understanding CSR precisely matters for two reasons. First, it is the baseline that every other rendering strategy — [[b4-ssr|server-side rendering]], [[b4-ssg|static generation]], [[b4-server-components|Server Components]] — is defined against; each one exists to fix a specific CSR weakness. Second, most performance problems in client-rendered apps come straight from the sequence of steps CSR forces on the browser, and you cannot fix them without knowing that sequence.

## Before you start

- [[b4-react-root]] — how `createRoot(...).render(...)` mounts a React tree into a DOM node.
- [[b4-effect-lifecycle]] — when `useEffect` runs, since CSR apps usually fetch data in effects or in a query library.
- [[b4-spa-routing]] — how a client router changes the visible page without a document reload.
- Basic HTTP: a browser requests a URL and the server answers with a response body.

## The intuition

Think of ordering furniture. With CSR the delivery van drops off a flat-pack box and an instruction booklet. Nothing usable arrives — you have to assemble the table yourself before you can put anything on it. The delivery itself is quick and cheap (the box is the same for every customer, so the warehouse ships it from stock), but you stare at a pile of parts until the assembly is done.

[[b4-ssr|Server-side rendering]] is the shop assembling the table before delivery: it arrives ready to look at, but the shop does work for every order.

The analogy stops working in one useful place: once a CSR app is "assembled", moving to another page is nearly instant, because you already own the tools and most of the parts. A furniture customer would need a new delivery for every new piece.

## What happens, step by step

Here is the full journey of a first visit to `https://shop.example/orders` in a client-rendered app.

1. **The browser requests the URL.** The server (often a Content Delivery Network (CDN) serving static files) returns the same `index.html` for every route. It contains an empty `<div id="root">` and `<script>` tags.
2. **The browser parses the HTML** and discovers the script and stylesheet links. It starts downloading them. The screen is blank or shows whatever static content the shell contains.
3. **The JavaScript bundle downloads, then is parsed and compiled.** On a slow phone, parsing and compiling a 1 MB bundle can take longer than downloading it.
4. **The bundle executes.** Your entry file calls `createRoot(document.getElementById('root')).render(<App />)`. React renders the component tree and commits real DOM nodes. This is the first moment anything app-specific can appear.
5. **The router reads the URL** (`/orders`) and renders the matching route component.
6. **Components start fetching data.** The orders list mounts with a loading state, its effect (or query library) calls `/api/orders`, and the browser makes a *second* round trip to the network.
7. **Data arrives, state updates, React re-renders,** and the real content is painted.
8. **Later navigations** are handled entirely on the client: clicking a link calls `history.pushState`, the router renders a different component, and only that route's data (and perhaps a lazily loaded code chunk) is fetched. No new HTML document is requested.

```mermaid title="First visit to a client-rendered page"
sequenceDiagram
    participant B as Browser
    participant C as CDN
    participant A as API server
    B->>C: GET /orders
    C-->>B: index.html (empty root div)
    B->>C: GET /assets/index.js
    C-->>B: JS bundle
    Note over B: parse, compile, execute, render shell
    B->>A: GET /api/orders
    A-->>B: JSON
    Note over B: re-render with data, paint content
```

The important observation is that content depends on a **chain**: HTML, then JavaScript, then execution, then data. Each step can only start when the previous one has finished, so their latencies add up.

### Seeing it in code

The program below simulates that sequence in the browser. A container starts empty, as the HTML from a CSR server does; React renders a loading state; the "API" answers 50 ms later and the real content appears.

```jsx title="csr-sequence.jsx"
import { useState, useEffect } from 'react';
import { createRoot } from 'react-dom/client';

// Stand-in for fetch('/api/orders'): resolves after 50 ms.
function fetchOrders() {
  return new Promise((resolve) => {
    setTimeout(() => resolve([{ id: 7, total: 42 }]), 50);
  });
}

function Orders() {
  const [orders, setOrders] = useState(null);
  useEffect(() => {
    fetchOrders().then(setOrders);
  }, []);
  if (orders === null) return <p>Loading…</p>;
  return (
    <ul>
      {orders.map((o) => <li key={o.id}>Order {o.id}: ${o.total}</li>)}
    </ul>
  );
}

// The "index.html" a CSR server sends: one empty container.
const container = document.createElement('div');
document.body.append(container);
console.log('1. HTML from server:', JSON.stringify(container.innerHTML));

createRoot(container).render(<Orders />);
setTimeout(() => console.log('2. after first render:', container.innerHTML), 10);
setTimeout(() => console.log('3. after data arrives:', container.innerHTML), 100);
```

```output
1. HTML from server: ""
2. after first render: <p>Loading…</p>
3. after data arrives: <ul><li>Order 7: $42</li></ul>
```

Line 1 is what a search engine crawler that does not run JavaScript, or a user whose script failed to load, would see: nothing. Line 2 appears only after the bundle has run. Line 3 needs one more network round trip. The exact millisecond values here are chosen by the simulation; on a real network, step 2 depends on bundle size and device speed, and step 3 on API latency.

## How CSR shows up in performance metrics

Web performance is usually measured with a handful of standard metrics. CSR moves them in a characteristic way.

| Metric | What it measures | Effect of CSR |
|---|---|---|
| **Time to First Byte (TTFB)** | How long until the first byte of the HTML arrives | Very good: the shell is a static file, often served from a CDN edge close to the user |
| **First Contentful Paint (FCP)** | When any text or image first appears | Delayed until JavaScript has downloaded and executed, unless the shell contains static content |
| **Largest Contentful Paint (LCP)** | When the main content (hero image, headline, list) appears | Delayed the most: it waits for JavaScript *and* the data request |
| **Interaction to Next Paint (INP)** | How quickly the page responds to input | Good after load if the main thread is not busy; poor while a big bundle is still executing |

So CSR is fast to *start* and slow to *show*. That is acceptable for an app a user opens once and keeps open all day, and costly for a landing page a visitor from a search result will abandon if it stays blank for three seconds.

## Search engines and social previews

Google's crawler renders JavaScript, but it does so in a second, deferred pass, with limits on time and resources. Many other consumers of your HTML — link-preview bots for chat apps and social networks, some search engines, simple scrapers — read only the raw HTML. For them a CSR page has no title beyond the shell's, no description and no content.

That is why the usual rule is: **public content that must be discovered and previewed should not depend on CSR alone.** Use [[b4-ssr|SSR]] or [[b4-ssg|SSG]] for those pages. Never assume a CSR page is indexed correctly; check what the crawler actually sees with the search engine's own inspection tools.

## Where CSR shines

CSR has real strengths, and they are why it remains the right choice for a large class of products.

- **Simple, cheap hosting.** The build output is a folder of static files. Any CDN or object store can serve it, it scales to any traffic with no servers to run, and deploys are a file upload.
- **Fast navigation after load.** Once the bundle is in memory, route changes render locally. Combined with client-side caching ([[b4-tanstack-query]] or similar), returning to a page can be instant.
- **Rich, stateful interactivity.** Editors, drag-and-drop boards, maps and real-time dashboards keep a lot of state in the browser. CSR keeps all of it in one long-lived JavaScript process instead of rebuilding the page.
- **Clear separation.** The frontend is a static app that talks to an Application Programming Interface (API). Backend and frontend teams can deploy independently, and the same API can serve a mobile app.

These benefits matter most when users are **logged in** (so search engines do not matter), sessions are **long** (so the one-time loading cost is amortised), and the UI is **highly interactive**.

## How to make a CSR app load fast

Because the chain *HTML → JS → execute → data* is the root cause of slow CSR loads, every effective optimisation shortens or parallelises a link in that chain.

### Ship less JavaScript up front

The bundle is the longest link on most devices. [[b4-code-splitting|Code splitting]] breaks it into chunks so the first visit downloads only what the current route needs; [[b4-route-lazy-loading|route-level lazy loading]] with `React.lazy` and `Suspense` is the standard way to do it. Track bundle size in Continuous Integration (CI) with a budget, so a careless import of a large library fails the build instead of reaching users.

### Start data requests earlier

In the example above, the request for orders started only after React had rendered `Orders` and run its effect. That is a **render-then-fetch** pattern. When a parent fetches, renders a child, and the child then fetches again, you get a **waterfall** of sequential requests — see [[b4-network-waterfalls]].

Fixes, in rough order of effort:

- Fetch independent data **in parallel** (one effect starting several requests with `Promise.all`, or several queries that start together).
- Move fetching to the **router**: route loaders (React Router's data APIs, TanStack Router) start the request as soon as navigation begins, in parallel with downloading the route's code.
- **Prefetch on intent**: start loading a route's code and data when the user hovers over or focuses its link.

### Show something immediately

A blank white screen feels broken. Put a lightweight skeleton or static header directly in `index.html`, so FCP happens before JavaScript runs. Inside the app, give every data-driven region an explicit loading state and an error state — an [[b4-error-boundaries|error boundary]] for render errors, and a visible message for failed requests.

## Trade-offs and alternatives

| Strategy | When HTML is produced | Best for |
|---|---|---|
| **CSR** | In the browser, after JavaScript runs | Logged-in apps, dashboards, tools with long sessions |
| [[b4-ssr\|SSR]] | On the server, per request | Personalised or frequently changing pages that need fast first paint or Search Engine Optimisation (SEO) |
| [[b4-ssg\|SSG]] | At build time | Content that is the same for everyone: docs, blogs, marketing |
| [[b4-server-components\|Server Components]] + streaming | On the server, streamed, with client islands | Data-heavy pages that want small bundles and fast first paint |

Frameworks such as Next.js, Remix/React Router and Astro let you mix these per route. A common production setup is SSG for the marketing site, SSR for public product pages, and CSR for the logged-in app — sometimes all in one codebase.

Avoid CSR as the only strategy when the page is **public and content-led**, when users arrive mainly from **search or shared links**, or when your audience uses **low-powered devices on slow networks** and your bundle is large. Prefer it when none of those apply; the operational simplicity is a real advantage.

## In real systems

- **Admin consoles and internal tools** are almost always CSR: no SEO needs, users on good hardware, and the team gains a simple static deploy.
- **Hybrid apps** serve a server-rendered or static landing page and switch to CSR after login. The login boundary is the natural seam.
- **Authentication** in CSR apps is usually an `HttpOnly` cookie sent automatically with API requests, or a short-lived token held in memory. Storing long-lived tokens in `localStorage` exposes them to any script injected into the page.
- **Monitoring** uses Real User Monitoring (RUM) of LCP and INP, because lab tests on a fast laptop hide the cost of parsing a large bundle on a mid-range phone.

## Common mistakes

**One giant bundle.** Every route, chart library and date library is imported from the entry file, so a 2 MB bundle must download and execute before the login form appears. Split by route and load heavy widgets lazily.

**Fetch waterfalls on mount.** A page component fetches the user, renders, then a child fetches the user's projects, then a grandchild fetches tasks. Three sequential round trips appear as three successive spinners. Start independent requests together, or hoist them into a route loader.

**No loading or error UI.** The component renders `orders.map(...)` before `orders` exists and crashes, or a failed request leaves a spinner forever. Model the three states — loading, error, success — explicitly.

**Leaking secrets into the bundle.** Everything in the client bundle is public. Vite exposes environment variables prefixed with `VITE_` through `import.meta.env`, and Create React App did the same with `REACT_APP_`. A variable like `VITE_STRIPE_SECRET_KEY` ends up in a file anyone can download. Keep secrets on a server and call it.

**Assuming SEO works.** A team launches a CSR blog, sees "Loading…" as the indexed snippet weeks later, and loses traffic. Check rendered HTML with the search engine's tools, or render content pages on the server.

**Effects that misbehave in development.** In React 18 and 19, [[b4-strict-mode|Strict Mode]] mounts, unmounts and remounts components in development, so an effect without cleanup may fire two requests. This is deliberate: it exposes effects that would break under real remounts. Add cleanup (or an abort controller) rather than disabling Strict Mode.

## Interview perspective

**"What is client-side rendering, and what does the browser receive?"** A minimal HTML document with an empty root element and script tags. The UI is created by JavaScript in the browser, which also fetches the data. Mention the chain HTML → JS → execute → data.

**"Why is the first load of a CSR app slow even though TTFB is great?"** Because TTFB measures only the shell. Content waits for the bundle to download, parse and execute, and then for at least one API round trip. Good answers name parsing and execution cost on slow devices, not only network time.

**"When would you still choose CSR?"** Logged-in, interactive products with long sessions, where SEO is irrelevant and static hosting simplifies operations. Mention that you would still split code and avoid waterfalls.

**Follow-up: "How would you improve LCP of a CSR dashboard without moving to SSR?"** Route-level code splitting, starting data fetches in route loaders or in parallel, prefetching on link hover, a static skeleton in `index.html`, preloading the LCP image, and measuring with real-user data.

## Practice

1. Build a small Vite app, open it with the network throttled to "Slow 4G" and CPU throttled 4×, and record when the first meaningful text appears. Then lazy-load one heavy route and measure again.
2. Take the `Orders` example and add a second request for the customer's name that the orders list does *not* depend on. Make both requests start at the same time and confirm that only one loading phase is visible.
3. Write down, for an e-commerce company, which of these should be CSR, SSR or SSG and why: the home page, a product page, the checkout, the order history page, the internal warehouse dashboard.

```quiz
Q: A client-rendered page has a TTFB of 40 ms but an LCP of 3.5 s on a mid-range phone. What is the most likely main cause?
- [ ] The CDN is too far away from the user
- [x] The browser must download and execute a large JavaScript bundle, then fetch data, before content can be painted
- [ ] The HTML document is too large to parse
- [ ] React re-renders the page twice in production
> TTFB only measures the arrival of the small HTML shell, and 40 ms shows the CDN is fine. In CSR,
> content needs the bundle to download, parse and run, and then a data request, so LCP absorbs
> those costs. The shell is tiny, so parsing HTML is not the issue, and double rendering happens
> only in development Strict Mode.
```

```quiz
Q: Which variable is safe to read in a Vite client bundle?
- [ ] `VITE_DATABASE_PASSWORD`
- [ ] `VITE_PAYMENT_SECRET_KEY`
- [x] `VITE_PUBLIC_API_URL`
- [ ] None — Vite strips environment variables from the bundle
> Vite inlines every `VITE_`-prefixed variable into the JavaScript it ships, so its value is
> readable by anyone. A public API base URL is fine to expose; passwords and secret keys are not.
> Vite does not strip these variables — exposing them is exactly what the prefix opts into.
```

## Quick revision {#quick-revision}

- CSR: server sends an empty HTML shell + JS; the browser renders the UI and fetches data.
- Sequence: HTML → download JS → parse/compile → execute (`createRoot().render`) → route → fetch → re-render.
- TTFB is good (static file, CDN); FCP and LCP are delayed by JavaScript and data.
- Navigation after load is client-side via the History API — no new document.
- Weak for SEO and link previews; many bots read only raw HTML.
- Strong for logged-in, interactive, long-session apps; trivial static hosting.
- Optimise: code splitting, parallel fetches, route loaders, prefetch on intent, skeleton in `index.html`, bundle budgets.
- Every `VITE_*` variable is public.

## Key takeaways {#key-takeaways}

- In CSR the browser receives instructions, not content; the UI exists only after JavaScript runs.
- Content waits for a chain of dependent steps, so their latencies add up — shorten or parallelise each link.
- CSR trades a slower first view for cheap hosting and fast, rich interaction afterwards.
- Choose CSR for app-like products behind a login; use SSR or SSG for public, content-led pages.
- Many hybrid products combine strategies by route, with CSR taking over after login.
