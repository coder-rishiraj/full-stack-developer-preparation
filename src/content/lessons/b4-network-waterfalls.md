---
summary: A network waterfall is a chain of requests where each one cannot start until the previous one finishes, so their latencies add up. You will learn to spot waterfalls in a React app, tell real dependencies from accidental ones, and restructure fetching so independent work runs in parallel.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why serial requests cost one round trip each and how that adds up on slow networks
  - Identify the common React waterfalls — nested effect fetches, lazy-then-fetch and sequential awaits
  - Distinguish a genuine data dependency from an accidental one
  - Restructure fetching with route-level loading, Promise.all and early-started promises
  - Read a DevTools network timeline and recognise a staircase pattern
---

## Introduction

Open a slow page on a phone and watch the Network panel in DevTools. Often you will see a staircase: the HTML arrives, then the JavaScript bundle starts, then once the bundle runs an API request starts, then once that answers a second API request starts, then an image. Each step waits for the one above it. That staircase is a **network waterfall**: a sequence of requests in which each request begins only after an earlier one completes.

Waterfalls matter because network time is dominated by **latency**, not bandwidth. A **Round-Trip Time (RTT)** — the time for a request to reach the server and the first byte of the answer to come back — is often 50–100 ms on good broadband and 200–400 ms or more on a congested mobile network. A small JSON response costs about one RTT plus server time regardless of how fast the connection's bandwidth is. Four requests in a row on a 200 ms connection therefore cost at least 800 ms, while the same four requests started together cost about 200 ms.

Some ordering is unavoidable: you cannot fetch a user's posts before you know which user is signed in. But many waterfalls in React apps are **accidental** — they exist only because of where the fetching code happens to live in the component tree. This lesson teaches you to see them and remove them; the nested section [[b4-avoid-request-waterfalls]] collects the concrete techniques.

## Before you start

- **Promises and `Promise.all`** — how to start several async operations and wait for all of them. See [[b1-promises]] and [[b1-promise-all]].
- **`fetch`** — making HTTP requests from the browser. See [[b3-fetch]].
- **`useEffect` and fetching in effects** — when effects run relative to rendering. See [[b4-useeffect]] and [[b4-fetching-in-effects]].
- **Code splitting** — that `React.lazy` loads a component's code in a separate request. See [[b4-code-splitting]].
- **DevTools Network panel** — reading the timing columns. See [[b3-devtools-network]].

## The intuition

Imagine cooking pasta with sauce. A careless cook boils the water, cooks the pasta, drains it, and only then starts chopping onions for the sauce. Dinner takes the sum of both jobs. A good cook starts the water, chops onions while it heats, and finishes both together: dinner takes as long as the *longer* job.

The careless cook did not need to wait — the sauce never depended on the pasta. That is the accidental waterfall. But some waits are real: you cannot drain pasta that has not been cooked. That is a genuine dependency.

The rule that follows is short: **the total time of a set of requests is the length of the longest dependency chain, not the sum of all requests** — provided you start each request as soon as everything it truly needs is available. A waterfall happens when you start a request later than that.

## What a waterfall looks like

The classic single-page-app load has several stages, and each is a request that can only start once the previous one has done something:

1. The browser requests the HTML document.
2. The HTML references `main.js`; the browser fetches it.
3. `main.js` runs, React renders the app shell, and a component's effect requests `/api/user`.
4. The response arrives, React renders the profile, and a child component's effect requests `/api/user/7/posts`.
5. The posts render and include images, which the browser fetches.

Steps 1 to 3 are a dependency chain built into how single-page apps work: the browser cannot run code it has not downloaded, and the request in step 3 is written inside that code. Step 4 is where the app's own structure starts to matter.

```mermaid title="Serial chain versus parallel fetches after the bundle runs"
sequenceDiagram
  participant B as Browser
  participant S as API
  B->>S: GET /api/user
  S-->>B: user 7
  B->>S: GET /api/user/7/posts
  S-->>B: posts
  B->>S: GET /api/settings
  S-->>B: settings
  Note over B,S: Three RTTs. Settings never needed the user.
```

### Measuring the cost

The program below simulates three API calls, each taking 200 ms. The first version awaits them one after another; the second starts the independent request immediately and runs the two that can overlap together.

```js title="waterfall-cost.js"
const wait = (ms, value) => new Promise((r) => setTimeout(() => r(value), ms));
const api = {
  user: () => wait(200, { id: 7, name: 'Ada' }),
  posts: (id) => wait(200, [`post-1 by ${id}`, `post-2 by ${id}`]),
  settings: () => wait(200, { theme: 'dark' }),
};

async function sequential() {
  const start = Date.now();
  const user = await api.user();
  const posts = await api.posts(user.id);
  const settings = await api.settings(); // does not need user, still waits
  const ms = Math.round((Date.now() - start) / 100) * 100;
  console.log('sequential', ms, 'ms', posts.length, settings.theme);
}

async function parallel() {
  const start = Date.now();
  const settingsPromise = api.settings(); // starts now
  const user = await api.user();
  const [posts, settings] = await Promise.all([api.posts(user.id), settingsPromise]);
  const ms = Math.round((Date.now() - start) / 100) * 100;
  console.log('parallel  ', ms, 'ms', posts.length, settings.theme);
}

async function main() {
  await sequential();
  await parallel();
}
main();
```

```output
sequential 600 ms 2 dark
parallel   400 ms 2 dark
```

The elapsed times are rounded to the nearest 100 ms because real timers drift by a few milliseconds. The sequential version pays for three round trips. The parallel version still pays for two, because `posts` genuinely needs `user.id`; that is the longest dependency chain, and no restructuring can beat it without changing the API. What it removes is the third, accidental wait.

## Where waterfalls come from in React

### Nested effect fetches

The most common React waterfall comes from **fetch-on-render**: each component fetches its own data in an effect after it mounts. That is tidy for code organisation, but a child cannot mount until its parent has rendered it, and a parent that shows a spinner while loading does not render its children at all.

```tsx title="ProfilePage.tsx"
function ProfilePage({ userId }: { userId: string }) {
  const [user, setUser] = useState<User | null>(null);
  useEffect(() => {
    fetch(`/api/users/${userId}`).then((r) => r.json()).then(setUser);
  }, [userId]);

  if (!user) return <Spinner />;
  // Posts only mounts after user arrives, so its fetch starts one RTT late.
  return (
    <>
      <h1>{user.name}</h1>
      <Posts userId={userId} />
    </>
  );
}

function Posts({ userId }: { userId: string }) {
  const [posts, setPosts] = useState<Post[] | null>(null);
  useEffect(() => {
    fetch(`/api/users/${userId}/posts`).then((r) => r.json()).then(setPosts);
  }, [userId]);
  return posts ? <PostList posts={posts} /> : <Spinner />;
}
```

This is a fragment: `User`, `Post`, `Spinner` and `PostList` are assumed to exist. Look at what `Posts` needs: only `userId`, which `ProfilePage` already had from its props before any request. The posts request does not depend on the user response at all, yet it waits for it, because the component that makes it is not mounted until the user arrives. The dependency is in the **component tree**, not in the data. Every extra level of nesting with its own loading state adds another step to the staircase.

### Lazy code, then data

`React.lazy` splits a component into its own JavaScript chunk, fetched the first time the component renders. If that component then fetches its data in an effect, a navigation costs: request the chunk, wait, run it, request the data, wait. Two RTTs where one would do, because the data request could have started at the same moment as the chunk request — the route already knows what it will need. Nested lazy layouts make this worse: layout chunk, then page chunk, then data.

### Sequential `await` in one function

Even code that fetches in one place can serialise by accident:

```ts title="loader.ts"
export async function dashboardLoader() {
  const stats = await getStats();
  const alerts = await getAlerts();   // starts only after stats resolves
  const feed = await getFeed();       // starts only after alerts resolves
  return { stats, alerts, feed };
}
```

`await` pauses the function, so the second call does not start until the first finishes. Nothing here depends on anything else, so the loader should start all three before waiting on any (see [[b4-avoid-request-waterfalls]]).

### Assets discovered late

Waterfalls are not only API calls. A font referenced from a CSS file is only discovered after the CSS downloads; an image set as a CSS background is only discovered after the stylesheet is parsed and the element matched; a module imported from a module imported from `main.js` is discovered one level at a time. The browser's **preload scanner** finds `<img>`, `<script>` and `<link>` tags in HTML early, but it cannot see URLs that only exist inside JavaScript or CSS. That is why resource hints like `<link rel="preload">` and `<link rel="modulepreload">` exist ([[b3-modulepreload]]).

## How it works internally

Why does each serial hop cost a full round trip even with a fast connection? A request has to travel to the server, the server has to do its work, and the first byte has to travel back. Bandwidth determines how quickly the *rest* of the bytes follow, but for small JSON responses there are few bytes to follow. So for API calls, time ≈ RTT + server time, and a chain of *n* dependent calls costs about *n* × (RTT + server time).

On a new connection it is worse: a fresh HTTPS connection to a new origin needs a DNS lookup, a TCP handshake and a TLS handshake before the first request — together often two or three extra RTTs on HTTP/1.1 and HTTP/2 with TLS 1.3 (HTTP/3 over QUIC combines the transport and TLS handshakes). If the first request to `api.example.com` only starts after the bundle runs, that setup time is part of the waterfall too. `<link rel="preconnect" href="https://api.example.com">` in the HTML lets the browser do the setup while the bundle downloads.

**HTTP/2 multiplexing** ([[b3-http2]]) lets many requests share one connection without waiting for each other. It fixes *transport* queuing — HTTP/1.1 browsers allowed only about six connections per origin, so a seventh request queued even when it was independent. It cannot fix a *logical* waterfall: if your code does not send the second request until the first response arrives, there is nothing for the connection to multiplex.

## Reading a waterfall in DevTools

In the Network panel, the Waterfall column draws each request as a horizontal bar positioned by its start time. Independent requests that start together form a stack of bars that **overlap** vertically. A waterfall forms a **staircase**: each bar begins where the previous one ends. Hover a bar to see its phases — Queueing, Stalled, DNS, Initial connection, SSL, Request sent, Waiting for server response (often labelled TTFB, Time To First Byte), Content Download. A long "Queueing" or "Stalled" phase points at connection limits or priority; a staircase of short "Waiting" phases points at code that starts requests too late.

The Initiator column tells you *why* a request started: the parser, a script, or another request. Following initiators backwards reconstructs the chain. Throttling to "Slow 4G" in DevTools makes waterfalls obvious, because each hop then costs hundreds of milliseconds. The Performance panel ([[b3-devtools-performance]]) shows the same requests aligned with script execution and rendering, which reveals gaps where the main thread was busy before it started the next request.

## Avoiding Request Waterfalls {#b4-avoid-request-waterfalls}

**Avoiding request waterfalls** means arranging code so that every request starts as soon as the information it truly needs exists, rather than when some component happens to mount or some earlier `await` happens to finish. The goal is for the total load time to match the longest *genuine* dependency chain.

The first step is always to draw the chain. For each request, write down what it needs. `/api/users/7/posts` needs `7`, which is in the URL. `/api/settings` needs nothing. `/api/recommendations?interests=…` needs the interests from the user profile — a real dependency. Only the last one has to wait.

### Start independent work before awaiting

In plain async code, call every independent function first, keeping the promises, and await them together:

```ts title="loader.ts"
export async function dashboardLoader() {
  // All three requests are in flight before the first await.
  const [stats, alerts, feed] = await Promise.all([getStats(), getAlerts(), getFeed()]);
  return { stats, alerts, feed };
}
```

`Promise.all` rejects as soon as any input rejects, so one failed widget fails the whole dashboard. If the page can show partial results, use `Promise.allSettled` ([[b1-promise-allsettled]]) and render an error state per widget. When one request does depend on another, start the independent ones *before* awaiting the dependency, as the `parallel` function in the earlier example did with `settingsPromise`.

### Fetch at the route, not in the leaf

The structural fix for nested effect fetches is to **hoist data requirements to the route**. When the router knows which page is about to render, it can start every request that page needs at once, before or alongside rendering. This is **render-as-you-fetch** (or fetch-then-render), as opposed to fetch-on-render. React Router's `loader` functions, Next.js server components and TanStack Router loaders all work this way: the route declares its data, the framework starts it on navigation, and components read the result.

```tsx title="routes.tsx"
// React Router 6.4+ data router: runs on navigation, before the page renders.
export async function profileLoader({ params }: LoaderFunctionArgs) {
  const [user, posts] = await Promise.all([
    fetch(`/api/users/${params.userId}`).then((r) => r.json()),
    fetch(`/api/users/${params.userId}/posts`).then((r) => r.json()),
  ]);
  return { user, posts };
}

function ProfilePage() {
  const { user, posts } = useLoaderData() as { user: User; posts: Post[] };
  return (
    <>
      <h1>{user.name}</h1>
      <PostList posts={posts} />
    </>
  );
}
```

Because the loader belongs to the route, not to a lazily loaded component, the router can also fetch the data in parallel with the route's code chunk, which removes the lazy-then-fetch waterfall.

### Use a query cache and start queries in the parent

With a client data library such as TanStack Query ([[b4-tanstack-query]]), each `useQuery` with its own key starts when its component renders, so queries in the *same* component run in parallel, while queries in nested components that render conditionally still form a staircase. Two fixes: call both hooks in the parent (or use `useQueries`), or **prefetch** — `queryClient.prefetchQuery` (or `ensureQueryData`) in the route loader or on hover, so that by the time the child calls `useQuery` the data is already in the cache or on its way.

### Suspense: do not let one boundary serialise siblings

With Suspense-based data fetching ([[b4-suspense-data]]), a component that reads unavailable data suspends, and React shows the nearest fallback. If two sibling components each start their own fetch *during render*, the outcome depends on the React version: React 19 stops rendering the remaining siblings once one suspends, so the second sibling's fetch may only start after the first resolves. The fix is the same principle — start both fetches outside the components (in a loader, a parent, or a cache prefetch) and let the components only *read* the results. Then suspending no longer delays the start of any request.

### Server-side fetching

Moving fetches to the server removes client round trips entirely. With React Server Components ([[b4-server-components]]) or server-side rendering, the server — usually close to the database — runs the queries and sends HTML or a component payload. The waterfall rules still apply on the server: an async server component that awaits one query and then renders a child that awaits another is a server-side waterfall. Start the promises early in a parent and pass them down, or use `Promise.all`, and wrap slow parts in Suspense so the page streams instead of waiting for the slowest query ([[b4-rsc-suspense-streaming]]).

### Aggregate endpoints

If the client always needs `user`, `posts` and `settings` together, a single endpoint that returns all three — a **Backend For Frontend (BFF)** or a GraphQL query — turns three round trips into one. The server makes its own calls in parallel over a fast internal network. The cost is coupling: the endpoint is shaped by one screen and must change when the screen does.

### Tell the browser early

For assets: `<link rel="preload">` for a critical font or hero image the preload scanner cannot see, `<link rel="modulepreload">` for chunks a route will import, and `<link rel="preconnect">` for an API origin. Prefetching on intent — starting a route's chunk and data on link hover or when it scrolls into view — moves the waterfall to a moment when the user is not yet waiting ([[b3-prefetch]]).

> [!WARNING] Parallel is not free
> Fetching everything up front can over-fetch data the user never sees, and it competes for bandwidth with critical resources. Parallelise what the current screen needs; prefetch the likely next screen at low priority; leave rarely used data to load on demand.

## In real systems

Teams typically find waterfalls during a performance audit of the **Largest Contentful Paint (LCP)** ([[b3-core-web-vitals]]): the hero content depends on an API call that only starts after a bundle and two effects. Common production fixes, roughly in order of payoff: move page data into route loaders or server components; add `preconnect` for the API origin; prefetch the next route on hover; collapse chatty per-widget endpoints into one aggregate call; and add a release check that throttles the network and inspects the Network panel for staircases. Real User Monitoring (RUM) of navigation timing confirms the improvement in the field.

## Trade-offs and alternatives

| Approach | Removes | Costs |
|---|---|---|
| `Promise.all` in one function | Sequential awaits | All-or-nothing failure unless `allSettled` |
| Route loaders / render-as-you-fetch | Nested effect and lazy-then-fetch chains | Data needs declared away from components |
| Prefetch on intent | Navigation wait | Wasted requests if user does not navigate |
| Server components / SSR | Client round trips | Server cost; server-side waterfalls still possible |
| Aggregate endpoint (BFF, GraphQL) | Multiple round trips | Coupling between endpoint and screen |

Genuine dependencies stay sequential: you need a token before a refresh call, or a search result before fetching its details. Do not invent speculation for those unless the payoff is measured.

## Common mistakes

- **Fetching in every component's effect "for encapsulation".** It creates a staircase as deep as the tree. Keep components reading data; start fetching higher up.
- **Believing HTTP/2 removes waterfalls.** It removes connection queuing, not the logical wait for a response before sending the next request.
- **`await` in a loop over independent IDs.** `for (const id of ids) await load(id)` is a waterfall of length `ids.length`. Use `Promise.all(ids.map(load))`, with a concurrency limit if the list is large.
- **Lazy-loading a route and fetching inside it.** Start the data request in the route loader so it overlaps the chunk download.
- **Ignoring third-party scripts.** A synchronous tag manager in `<head>` delays everything after it.

## Interview perspective

"What is a request waterfall and how would you fix one in a React app?" A strong answer defines it as serialised requests whose latencies add, separates genuine from accidental dependencies, names nested effect fetches and lazy-then-fetch as typical causes, and proposes route-level parallel loading, prefetching and server-side fetching. Follow-ups: "Does HTTP/2 fix this?" (no — explain transport versus logical dependency). "How does Suspense affect it?" (a suspending component can stop siblings rendering, so start fetches outside render). "How would you find one?" (throttled Network panel, Initiator column, staircase shape).

```quiz
Q: A page fetches `/api/user` in `ProfilePage`'s effect and renders `<Posts userId={props.userId} />` only after the user arrives. `Posts` fetches `/api/users/:id/posts` in its own effect. Why is this a waterfall?
- [ ] HTTP/1.1 only allows one request per connection
- [x] `Posts` is not mounted until the user response arrives, so its request starts one round trip late even though it only needs `userId`
- [ ] `useEffect` always runs requests sequentially
- [ ] The posts request genuinely depends on the user object
> The posts request needs only `userId`, which was available from props before any request. The delay comes from the component tree: the child mounts only after the parent finishes loading. Effects in different components do not serialise by themselves, and HTTP/1.1 allows several connections per origin.
```

```quiz
Q: Which change shortens the total time of `const a = await getA(); const b = await getB(a.id); const c = await getC();`?
- [ ] Wrapping all three in `Promise.all`
- [x] Starting `getC()` before awaiting `getA()`, then awaiting it alongside `getB`
- [ ] Switching the API to HTTP/2
- [ ] Nothing; three awaits always cost three round trips
> `getB` genuinely needs `a.id`, so `Promise.all` over all three is impossible as written. `getC` needs nothing, so starting it first overlaps it with the A→B chain, leaving two round trips. HTTP/2 cannot send a request the code has not issued yet.
```

## Practice

1. Take an app with three nested components that each fetch in an effect. Draw the dependency chain, then move the independent fetches to a route loader and compare the Network panel at "Slow 4G".
2. Rewrite `for (const id of ids) results.push(await load(id))` to run in parallel with at most four requests in flight.
3. In a Next.js or React Router app, add hover prefetching for one route and measure the navigation time before and after.

## Quick revision {#quick-revision}

- Waterfall: request B starts only after request A finishes; latencies add.
- Cost per serial hop ≈ one RTT + server time; mobile RTTs of 200 ms+ make 4 hops ≈ 1 s.
- Total time should equal the longest *genuine* dependency chain.
- React causes: nested effect fetches, lazy chunk then data, sequential `await`, late-discovered assets.
- Fixes: `Promise.all`/`allSettled`, start promises early, route loaders (render-as-you-fetch), prefetch on intent, server components, aggregate endpoints, `preload`/`modulepreload`/`preconnect`.
- HTTP/2 fixes connection queuing, not logical dependencies.
- DevTools: staircase in the Waterfall column; Initiator column shows the chain.

## Key takeaways {#key-takeaways}

- Latency, not bandwidth, dominates small requests, so every serial hop is expensive.
- Many waterfalls are accidental: they come from where fetching code lives, not from the data.
- Start every request as soon as its real inputs exist; fetch at the route, read in components.
- Suspense and server components help only if fetches start outside the component that waits.
- Parallelise the current screen, prefetch the likely next one, and measure with a throttled network.
