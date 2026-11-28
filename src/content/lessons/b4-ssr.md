---
summary: Server-side rendering runs your React components on the server for each request and sends real HTML, so users and crawlers see content before any JavaScript runs. You will learn the full request lifecycle, the React APIs that do the rendering, what it costs, and the bugs it introduces.
difficulty: intermediate
minutes: 45
objectives:
  - Trace an SSR request from the incoming HTTP request to an interactive, hydrated page
  - Use renderToString and renderToPipeableStream and explain how they differ
  - Explain how SSR changes TTFB, FCP, LCP and server cost compared with CSR
  - Pass server data to the client safely without leaking secrets or enabling script injection
  - Decide when SSR is the right strategy and when SSG or CSR is better
---

## Introduction

A [[b4-csr|client-rendered]] app sends the browser an empty page and a bundle of JavaScript. The user sees nothing useful until the bundle has downloaded and run and the data has arrived. A crawler that does not execute JavaScript sees nothing at all.

**Server-Side Rendering (SSR)** fixes that by running the same React components on the server. When a request comes in, the server fetches the data that page needs, renders the component tree to an HTML string (or stream), and sends it. The browser paints that HTML immediately. Then the JavaScript bundle loads and React **hydrates** the existing markup — it attaches event handlers and takes over, without rebuilding the DOM from scratch.

So an SSR page is shown twice in a sense: once as HTML that looks finished but cannot respond to clicks, and again as a live React app after hydration. Getting the best of both, and avoiding the bugs that come from the gap between them, is what this lesson is about.

SSR is used for pages that must show content quickly, be indexable, and differ per request: product pages with live stock levels, search result pages, news front pages, personalised home pages. Frameworks such as Next.js, React Router (formerly Remix) and TanStack Start do it for you, but they are all built on the React APIs you will see here.

## Before you start

- [[b4-csr]] — the client-rendering sequence SSR improves on.
- [[b4-react-root]] — `createRoot`; SSR uses its sibling `hydrateRoot`.
- [[b4-suspense]] — streaming SSR is organised around Suspense boundaries.
- Basic Node.js and HTTP: a server receives a request (URL, headers, cookies) and writes a response.

## The intuition

Imagine a restaurant. With CSR, the waiter hands you a box of ingredients and a recipe: you see nothing edible until you cook. With SSR, the kitchen cooks your order and brings a plated dish — you can see and smell it right away. But the dish arrives under a glass cover: you cannot eat (interact) until the cover is lifted. Lifting the cover is **hydration**.

The analogy captures two real costs. The kitchen does work for every single order (server load per request), and the waiting time before the dish arrives includes cooking time (TTFB includes data fetching and rendering). It also hints at the main risk: if the dish under the cover is not what your order says, something has gone wrong — that is a [[b4-hydration-mismatches|hydration mismatch]].

## The SSR request lifecycle

Here is what happens when a user requests `/dashboard` from an SSR app.

1. **The server receives the HTTP request**, including cookies and headers. These identify the user and their preferences.
2. **Data loading runs on the server.** The page's loader, or an async [[b4-server-components|Server Component]], queries the database or calls internal APIs. Because this happens inside your data centre, it is usually much faster than the same calls made from a phone.
3. **React renders the component tree to HTML** with that data.
4. **The server responds** with the HTML, a `<script>` tag pointing at the client bundle, and the data the client needs to reproduce the same render.
5. **The browser paints the HTML.** FCP and often LCP happen now, before any JavaScript has run.
6. **The bundle downloads and executes**, and calls `hydrateRoot(container, <App />)`.
7. **React hydrates**: it renders the tree in memory, walks the existing DOM in parallel, checks that they match, and attaches event listeners. After this the page is fully interactive.

```mermaid title="SSR: content first, interactivity after hydration"
sequenceDiagram
    participant B as Browser
    participant S as SSR server
    participant D as Database
    B->>S: GET /dashboard (cookie)
    S->>D: load user and widgets
    D-->>S: rows
    Note over S: render React tree to HTML
    S-->>B: full HTML + script tag + data
    Note over B: paint content (FCP, LCP)
    B->>S: GET /client.js
    S-->>B: JS bundle
    Note over B: hydrateRoot attaches handlers
```

Compare it with CSR: the data round trip has moved from the browser to the server, and content no longer waits for JavaScript. Interactivity still does.

## Rendering on the server with React

React's server rendering APIs live in `react-dom/server`. The simplest is `renderToString`, which renders a tree synchronously and returns HTML.

```jsx title="render-to-string.jsx"
import { renderToString } from 'react-dom/server';

function ProductPage({ product }) {
  return (
    <main>
      <h1>{product.name}</h1>
      <p>Price: ${product.price}</p>
      <button onClick={() => console.log('added')}>Add to cart</button>
    </main>
  );
}

const product = { name: 'Desk lamp', price: 39 };
console.log(renderToString(<ProductPage product={product} />));
```

```output
<main><h1>Desk lamp</h1><p>Price: $<!-- -->39</p><button>Add to cart</button></main>
```

Three details in that output are worth understanding:

- **The `onClick` handler is gone.** HTML cannot carry JavaScript functions. The button is visible but does nothing until hydration attaches the handler. That window between "visible" and "interactive" is real and can last seconds on slow devices.
- **`<!-- -->` separates adjacent text nodes.** `Price: $` and `39` are two separate text children in JSX. In HTML they would merge into one text node, and React would not be able to match them to its two children during hydration. The comment keeps them apart.
- **Nothing app-specific is lost.** The text, structure and attributes are all there, which is what crawlers and the first paint need.

### A complete request handler

A real SSR handler loads per-request data, renders, and sends the data along so the client can render the identical tree during hydration.

```jsx title="handle-request.jsx"
import { renderToString } from 'react-dom/server';

function Dashboard({ user }) {
  return <h1>Welcome back, {user.name}</h1>;
}

// Stand-in for a database lookup keyed by the session cookie.
async function loadUser(sessionId) {
  return { id: sessionId, name: sessionId === 'abc' ? 'Asha' : 'guest' };
}

function serialize(data) {
  // Escape "<" so a value containing "</script>" cannot close the tag early.
  return JSON.stringify(data).replace(/</g, '\\u003c');
}

async function handleRequest({ cookies }) {
  const user = await loadUser(cookies.session); // 1. fetch data for THIS request
  const html = renderToString(<Dashboard user={user} />); // 2. render to HTML
  return [
    // 3. send markup + the data the client needs to hydrate the same tree
    '<!doctype html><html><body>',
    `<div id="root">${html}</div>`,
    `<script>window.__DATA__ = ${serialize({ user })}</script>`,
    '<script type="module" src="/client.js"></script>',
    '</body></html>',
  ].join('\n');
}

console.log(await handleRequest({ cookies: { session: 'abc' } }));
```

```output
<!doctype html><html><body>
<div id="root"><h1>Welcome back, <!-- -->Asha</h1></div>
<script>window.__DATA__ = {"user":{"id":"abc","name":"Asha"}}</script>
<script type="module" src="/client.js"></script>
</body></html>
```

The matching client entry reads the same data and hydrates:

```jsx title="client.jsx"
import { hydrateRoot } from 'react-dom/client';
import { Dashboard } from './Dashboard.jsx';

hydrateRoot(document.getElementById('root'), <Dashboard user={window.__DATA__.user} />);
```

This fragment runs only in a page that contains the server's HTML and data, so it has no output here. The key rule it illustrates: **the client's first render must produce exactly the same output as the server's render.** That is why the data travels with the HTML instead of being fetched again — a second fetch could return different values, and the client would not have them in time for hydration anyway.

Why escape `<`? `JSON.stringify` does not escape it. If a user's name were `</script><script>alert(1)</script>`, the raw JSON would close the data script and run attacker code — a **Cross-Site Scripting (XSS)** hole. Replacing `<` with its `<` escape keeps the JSON valid and harmless. Frameworks do this for you; hand-written SSR must not forget it.

## Streaming: renderToPipeableStream

`renderToString` has two limits. It must finish the *whole* page before sending a single byte, so one slow query delays everything. And it cannot wait for data that suspends: when a component inside a [[b4-suspense|Suspense]] boundary suspends, `renderToString` just emits that boundary's fallback.

Since React 18, the recommended APIs are streaming ones: `renderToPipeableStream` for Node.js streams and `renderToReadableStream` for Web Streams (Deno, Bun, edge runtimes, Cloudflare Workers). They send the **shell** — everything outside unresolved Suspense boundaries — as soon as it is ready, then stream each boundary's HTML when its data arrives.

```jsx title="stream-server.jsx"
import { renderToPipeableStream } from 'react-dom/server';
import { App } from './App.jsx';

export function handler(req, res) {
  const stream = renderToPipeableStream(<App url={req.url} />, {
    bootstrapScripts: ['/client.js'],
    onShellReady() {
      // The shell is ready: status and headers can still be set.
      res.statusCode = 200;
      res.setHeader('Content-Type', 'text/html');
      stream.pipe(res);
    },
    onShellError() {
      res.statusCode = 500;
      res.end('<h1>Something went wrong</h1>');
    },
    onError(error) {
      console.error(error); // errors inside boundaries: logged, client retries
    },
  });
}
```

This is a fragment of a Node server (`req` and `res` come from `http.createServer` or Express), so it has no standalone output. For crawlers that should get the complete page in one go, wait for `onAllReady` instead of `onShellReady`. How the streamed chunks look on the wire, and how the browser slots them into place, is covered in [[b4-streaming-ssr]].

| API | Output | Waits for Suspense data | Use |
|---|---|---|---|
| `renderToString` | String, all at once | No — emits fallbacks | Simple cases, tests, legacy code |
| `renderToStaticMarkup` | String without hydration markers | No | Emails, non-interactive HTML |
| `renderToPipeableStream` | Node stream | Yes, streams boundaries as they resolve | Node.js servers |
| `renderToReadableStream` | Web `ReadableStream` | Yes | Edge and Web-standard runtimes |

## What SSR does to performance

| Metric | CSR | SSR |
|---|---|---|
| TTFB | Very low (static file) | Higher: includes server data fetching and rendering |
| FCP / LCP | Late: after JS and data | Early: content is in the HTML |
| Time until interactive | After JS executes | Still after JS executes *and* hydration |
| Server cost | Near zero (CDN) | CPU and memory per request |
| JavaScript shipped | The whole app | The whole app (plus the serialized data) |

Two lessons hide in that table. First, SSR **raises TTFB** — a slow database query now delays the first byte. Streaming, parallel fetching and caching are the fixes. Second, SSR does **not reduce JavaScript**: every component still ships to the client to be hydrated. Reducing JavaScript is what [[b4-server-components]] add on top.

## Running only on the client

Code that touches browser-only objects — `window`, `localStorage`, `document`, `navigator` — crashes on the server, where those globals do not exist. The usual pattern is to keep such code in effects or event handlers, which never run during server rendering:

```jsx title="theme-toggle.jsx"
import { useState, useEffect } from 'react';

export function ThemeToggle() {
  const [theme, setTheme] = useState('light'); // same on server and first client render
  useEffect(() => {
    // Effects run only in the browser, after hydration.
    setTheme(localStorage.getItem('theme') ?? 'light');
  }, []);
  return <button onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}>{theme}</button>;
}
```

Checking `typeof window !== 'undefined'` *during render* avoids the crash but creates a different bug: server and client render different output, which is a [[b4-hydration-mismatches|hydration mismatch]].

## In real systems

- **Frameworks own the plumbing.** In the Next.js App Router, a route that reads per-request information (`cookies()`, `headers()`, search params) is rendered dynamically on each request; in the older Pages Router, `getServerSideProps` played that role. React Router and TanStack Start use route loaders. See [[b4-next-rendering-strategies]].
- **Caching softens the cost.** Pages that are the same for many users can be cached at a CDN for a short time (`Cache-Control: s-maxage=60, stale-while-revalidate=300`), turning SSR into something close to [[b4-ssg|SSG]] for popular URLs. Never cache personalised HTML in a shared cache.
- **Edge rendering** runs SSR in data centres close to the user, which helps only if the data is also nearby; an edge server calling a database on another continent can be slower than a central one.
- **Observability** matters more than in CSR: server render time, data-loader latency and error rates become part of your frontend's performance.

## Trade-offs and alternatives

Choose SSR when a page is **public or must load fast**, its content **changes per request or very often**, and you can afford to **run servers**. Typical examples are search results, product pages with live prices, and personalised feeds that still need fast first paint.

Prefer [[b4-ssg|SSG]] (or SSG with periodic revalidation) when the content is the same for everyone and changes rarely — it gives SSR's first paint with CDN-level cost. Prefer [[b4-csr|CSR]] for logged-in, highly interactive tools where SEO does not matter and simple hosting wins. Use [[b4-server-components]] with streaming when you want SSR's first paint *and* less client JavaScript.

## Common mistakes

**Non-deterministic rendering.** Calling `Date.now()`, `Math.random()` or `toLocaleString()` in render produces different output on server and client and triggers hydration errors. Compute such values once on the server and pass them down, or set them in an effect.

**Using `window` during render.** It throws `ReferenceError: window is not defined` on the server. Move it into `useEffect` or an event handler.

**Sequential server fetches.** `await getUser(); await getOrders(); await getRecommendations();` makes TTFB the sum of three latencies. Start independent requests together with `Promise.all`, and stream slow sections behind Suspense.

**Leaking secrets through props.** Everything passed to the client for hydration ends up in the page source. Passing a whole user database row may expose a password hash or internal flags. Select only the fields the UI needs.

**Unescaped serialized data.** Injecting `JSON.stringify(data)` into a `<script>` without escaping `<` creates an XSS hole.

**Huge HTML payloads.** Rendering 5,000 table rows on the server and then sending the same data again for hydration can make the response larger and slower than the CSR version. Paginate or virtualise.

## Interview perspective

**"What is SSR and why use it?"** React renders on the server per request, so the HTML already contains content. Benefits: faster FCP/LCP, content visible to crawlers and link previews, works before JavaScript loads. Costs: server load, higher TTFB, hydration still needed.

**"Is the page interactive as soon as the HTML arrives?"** No. Handlers attach during hydration, after the bundle loads. Mention the "uncanny valley" where buttons look clickable but are not, and how [[b4-selective-hydration]] reduces it.

**"What is the difference between `renderToString` and `renderToPipeableStream`?"** The first blocks until the whole tree is done and cannot wait for suspended data; the second streams the shell first and fills Suspense boundaries as data resolves.

**Follow-up: "Your SSR page has a 1.2 s TTFB. How do you investigate?"** Measure loader timings, look for sequential awaits, parallelise, cache shared data, stream slow sections behind Suspense, and check database query plans.

## Practice

1. Run the `renderToString` example and add a second adjacent expression (`{product.currency}`). Predict where the `<!-- -->` markers appear before running it.
2. In the request handler, change a user's name to `</script><b>hi</b>` and print the output with and without the escaping step. Explain the difference.
3. Sketch the data loading for a product page that needs the product, its reviews and recommendations. Decide which data must be in the first byte and which can stream later.

```quiz
Q: A server-rendered page shows a "Buy" button immediately, but clicking it during the first two seconds does nothing. Why?
- [ ] The server sent the button without an `onclick` attribute by mistake
- [x] Event handlers are attached only when the client bundle loads and React hydrates the page
- [ ] Browsers ignore clicks until the `load` event fires
- [ ] `renderToString` disables buttons until hydration
> HTML cannot carry JavaScript functions, so server-rendered markup has no React handlers. They are
> attached by `hydrateRoot` after the bundle downloads and runs. React does not emit `onclick`
> attributes, browsers do accept clicks before `load`, and the button is not disabled — it just has
> no listener yet.
```

```quiz
Q: Which change most directly reduces TTFB for an SSR page that awaits three independent API calls one after another?
- [ ] Switching from `renderToString` to `renderToStaticMarkup`
- [ ] Moving the API calls into `useEffect`
- [x] Starting the three calls together with `Promise.all`
- [ ] Adding `suppressHydrationWarning` to the root element
> Sequential awaits make TTFB the sum of the three latencies; running them together makes it roughly
> the slowest one. `renderToStaticMarkup` only drops hydration markers. Moving fetches to effects
> would remove the data from the HTML, losing the point of SSR. `suppressHydrationWarning` hides
> mismatch warnings and has nothing to do with latency.
```

## Quick revision {#quick-revision}

- SSR: render React on the server per request → send HTML → browser paints → JS loads → `hydrateRoot` attaches handlers.
- Content is visible before JS; interactivity still waits for JS and hydration.
- `renderToString`: whole tree, synchronous, no waiting for Suspense data. Streaming: `renderToPipeableStream` (Node), `renderToReadableStream` (Web).
- `onShellReady` for users, `onAllReady` for crawlers; set status in the shell callbacks.
- Send the data used for rendering with the HTML; escape `<` in serialized JSON.
- First client render must equal server output — no `Date.now()`, random values or `window` in render.
- Costs: higher TTFB, server CPU per request, full JavaScript still shipped.
- Cache shared pages at the CDN briefly; never cache personalised HTML publicly.

## Key takeaways {#key-takeaways}

- SSR moves rendering and data fetching to the server so the first response contains real content.
- The page is visible before it is interactive; hydration closes that gap.
- Server and client must render identically on the first pass, which rules out non-deterministic values and browser-only APIs in render.
- SSR improves first paint and SEO but raises TTFB and server cost and does not reduce client JavaScript.
- Streaming SSR and Server Components are the modern answers to SSR's waiting and bundle-size limits.
