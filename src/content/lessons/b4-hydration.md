---
summary: Hydration is how React takes over HTML that was rendered on the server or at build time, attaching event handlers without rebuilding the page. You will learn how it works, why server and client output must match, how streaming sends HTML in pieces, and how React hydrates parts of a page independently so users can interact sooner.
difficulty: advanced
minutes: 55
objectives:
  - Explain what hydrateRoot does and how it differs from createRoot
  - Diagnose hydration mismatches from their causes and fix them with the right technique
  - Trace how streaming SSR sends a shell first and fills in Suspense boundaries later
  - Explain selective hydration and how it lets users interact before the whole page is hydrated
  - Compare full hydration, selective hydration, islands and Server Components as ways to reduce hydration cost
---

## Introduction

[[b4-ssr|Server-side rendering]] and [[b4-ssg|static generation]] send the browser real HTML, so content appears before JavaScript runs. But that HTML is inert: the "Add to cart" button has no click handler, the search box has no state, the tabs do not switch. Something has to connect the static markup to the React components that produced it.

That step is **hydration**. The client bundle runs, React renders the component tree in memory, walks the existing DOM alongside it, confirms that the two agree, and **adopts** the existing DOM nodes — attaching event listeners, setting up state and running effects. It does not throw the HTML away and rebuild it; doing so would cause a flash and waste the work the server already did.

The name comes from the image of "adding water" to dried, static HTML to bring it to life. The process has three consequences that shape everything else in this lesson:

1. The client's first render must produce **exactly the same output** as the server's. When it does not, you get a [[b4-hydration-mismatches|hydration mismatch]].
2. Hydration needs **all the JavaScript for the hydrated components** and costs CPU time proportional to their size. Until it finishes, those parts of the page look ready but are not.
3. Because hydration was originally all-or-nothing, React 18 introduced [[b4-streaming-ssr|streaming SSR]] and [[b4-selective-hydration|selective hydration]] so that pages can be sent and made interactive piece by piece.

## Before you start

- [[b4-ssr]] — how the server produces the HTML being hydrated.
- [[b4-reconciliation]] — React compares a new tree with an existing one; hydration is a special case where the "existing tree" is the DOM.
- [[b4-suspense]] — Suspense boundaries are the unit of streaming and selective hydration.
- [[b4-effect-lifecycle]] — effects do not run on the server; that is the tool for browser-only work.

## The intuition

Think of a theatre set built before the actors arrive. The scenery, furniture and props are all in place and the audience can already see the stage (the server HTML). When the actors arrive (the JavaScript), they do not rebuild the set; they walk to their marked positions and start performing (hydration). Each actor expects a chair at a specific spot. If the stagehands put the chair elsewhere, the actor cannot continue the scene as rehearsed — that is a mismatch, and the production has to rebuild that part of the set on the spot.

Where the analogy stops: actors arrive one by one, but before React 18, React would not let any of them start until all of them had arrived. Selective hydration is what lets each actor start as soon as their own scene is ready.

## How hydration works

On the client, an SSR app starts with `hydrateRoot` instead of `createRoot`:

```jsx title="client-entry.jsx"
import { hydrateRoot } from 'react-dom/client';
import { App } from './App.jsx';

// The container already holds the server's HTML for <App />.
hydrateRoot(document.getElementById('root'), <App />);
```

This fragment needs a page that already contains the server-rendered markup, so it has no standalone output. The difference from `createRoot(...).render(<App />)` is fundamental:

| | `createRoot` + `render` | `hydrateRoot` |
|---|---|---|
| Expects the container to be | Empty (or it clears it) | Filled with HTML for this exact tree |
| Creates DOM nodes | Yes, all of them | No — it reuses existing nodes |
| On differences | Not applicable | Reports a mismatch and re-renders part of the tree on the client |

During hydration, React performs a render pass as it normally would, producing [[b4-fiber|fibers]] for each component. Instead of creating a DOM node for each host element, it takes the next existing DOM node, checks that its type (and text, for text nodes) matches what the component produced, and links the fiber to it. Event handlers are not attached to each node individually: React listens at the root container and dispatches events to the right component through its fiber tree, which is why hydration mostly consists of building that tree and linking it to the DOM. Once the tree is complete, React runs layout effects and effects, exactly as after a normal mount.

The **server data** used for rendering must be available to the client before hydration. Frameworks embed it in the HTML (as JSON or as the [[b4-rsc-serialization|RSC payload]]), so the client renders with identical inputs.

```mermaid title="From HTML to an interactive page"
flowchart LR
    A["Server HTML painted"] --> B["Client JS downloads"]
    B --> C["hydrateRoot renders tree in memory"]
    C --> D{"Matches the DOM?"}
    D -->|"yes"| E["Adopt nodes, attach handlers, run effects"]
    D -->|"no"| F["Client re-renders up to nearest Suspense boundary"]
    F --> E
```

## Hydration Mismatches {#b4-hydration-mismatches}

A **hydration mismatch** happens when the HTML from the server differs from what React renders on the client's first pass. React cannot safely adopt DOM nodes that do not correspond to its components, so it has to fix the difference.

### What a mismatch looks like

The program below renders a component on the "server" with one value, puts that HTML into a container, and then hydrates it with a different value — exactly what happens when a component prints the current time.

```jsx title="mismatch.jsx"
import { renderToString } from 'react-dom/server';
import { hydrateRoot } from 'react-dom/client';

function Clock({ now }) {
  return <p>Page built at {now}</p>;
}

// Server: renders with its own clock value and sends the HTML.
const container = document.createElement('div');
document.body.append(container);
container.innerHTML = renderToString(<Clock now="10:00:00" />);
console.log('server HTML:  ', container.innerHTML);

// Client: renders again a moment later, with a different value.
hydrateRoot(container, <Clock now="10:00:02" />, {
  onRecoverableError(error) {
    console.log('recoverable:  ', error.message.split('.')[0]);
  },
});
setTimeout(() => console.log('final HTML:   ', container.innerHTML), 50);
```

```output
server HTML:   <p>Page built at <!-- -->10:00:00</p>
recoverable:   Hydration failed because the server rendered text didn't match the client
final HTML:    <p>Page built at 10:00:02</p>
```

This output was produced with React 19. React detected the difference, reported it through `onRecoverableError` (in development it also logs a detailed diff to the console), threw away the server HTML for the affected part, and **rendered it from scratch on the client**. The page ends up correct, but the user may see content flicker, the server's work for that part is wasted, and the client did a full render instead of a cheap hydration. React re-renders client-side up to the **nearest Suspense boundary** above the mismatch, or the whole root if there is none — one mismatch near the top of a page without boundaries discards all of its server HTML.

React 18 and 19 treat text and element mismatches this way. Attribute differences (a `className` or `style` that differs) are reported in development but are not reliably patched, so the wrong attribute can remain in the DOM. Treat every mismatch warning as a bug.

### Common causes

| Cause | Example | Why server and client differ |
|---|---|---|
| Time | `new Date().toLocaleTimeString()` in render | Rendered at different moments |
| Randomness | `Math.random()` for an id or a shuffle | Different random value each run |
| Environment checks | `typeof window !== 'undefined' ? A : B` in render | Server takes branch B, client branch A |
| Browser-only data | `localStorage`, `window.innerWidth`, `navigator.language` in render | Not available on the server |
| Locale and time zone | `price.toLocaleString()`, `date.getHours()` | Server and user have different locale or zone |
| Invalid HTML nesting | `<p><div>…</div></p>`, `<a>` inside `<a>` | The browser's HTML parser repairs the markup, so the DOM differs from what React rendered |
| Third parties | Browser extensions or scripts that modify the DOM before hydration | The DOM no longer matches the server's HTML |
| Different data | Client fetches again instead of reusing server data | Data changed between the two reads |

### Fixes, and when to use each

**Render deterministically from props.** The best fix is to make both renders use the same inputs. Compute the value once on the server and pass it down (or embed it in the page data), so the client renders the identical string.

**Defer browser-only values to an effect.** When the correct value genuinely exists only in the browser (the user's time zone, a saved preference, the window width), render a value the server can also produce, then update it after hydration:

```jsx title="local-time.jsx"
import { useState, useEffect } from 'react';
import { renderToString } from 'react-dom/server';
import { hydrateRoot } from 'react-dom/client';

function LocalTime({ iso }) {
  // First render uses only the prop, so server and client agree.
  const [text, setText] = useState(iso);
  useEffect(() => {
    // Runs only in the browser, after hydration has matched the HTML.
    setText(new Date(iso).toLocaleString('en-GB', { timeZone: 'Asia/Tokyo' }));
  }, [iso]);
  return <time dateTime={iso}>{text}</time>;
}

const container = document.createElement('div');
document.body.append(container);
const iso = '2026-03-01T09:30:00Z';
container.innerHTML = renderToString(<LocalTime iso={iso} />);
console.log('server HTML:', container.innerHTML);

hydrateRoot(container, <LocalTime iso={iso} />, {
  onRecoverableError: (e) => console.log('recoverable:', e.message),
});
setTimeout(() => console.log('final HTML: ', container.innerHTML), 50);
```

```output
server HTML: <time datetime="2026-03-01T09:30:00Z">2026-03-01T09:30:00Z</time>
final HTML:  <time datetime="2026-03-01T09:30:00Z">01/03/2026, 18:30:00</time>
```

No mismatch is reported: hydration matched the ISO string, and the effect then switched to a formatted value. The example fixes the time zone to `Asia/Tokyo` so the output is reproducible; a real app would omit `timeZone` to use the visitor's own. The cost is a second render and a brief moment where the fallback text is visible, so choose a fallback that looks acceptable (or a placeholder of the same size to avoid layout shift).

**Generate ids with `useId`.** For ids that link labels to inputs, `useId()` produces values that are stable between server and client, unlike counters or random numbers.

**Suppress only unavoidable differences.** `suppressHydrationWarning` on an element tells React to accept that element's own text or attributes as they are. Applied to the `Clock` example, `<p suppressHydrationWarning>` produces no error, and the final HTML keeps the *server's* time `10:00:00` — React does not patch it. It works **only one level deep**: with `<p suppressHydrationWarning>Built at <b>{now}</b></p>`, the mismatched text inside `<b>` still fails hydration. Use it for things such as a timestamp you accept being slightly stale, not to silence real bugs.

**Fix the HTML.** Invalid nesting must be corrected in the markup. React's development build warns about it (for example, that a `<div>` cannot be a descendant of a `<p>`) before hydration even starts.

> [!WARNING] Do not branch on `typeof window` in render
> It avoids a server crash but guarantees a mismatch: the server renders one branch and the client
> the other. Move browser-only logic into `useEffect`, or use a client-only boundary that renders a
> placeholder on the server.

### Debugging a mismatch

Start from the development console message, which in React 19 shows a diff of the server and client output for the first mismatch. Then ask what input differed: a time, a random value, a locale, a browser API, or data. Reproduce by viewing the page source (the server HTML) next to the DOM in developer tools after hydration. If only some users see the error, suspect browser extensions or locale and time-zone differences.

## Streaming SSR {#b4-streaming-ssr}

**Streaming SSR** sends server-rendered HTML in pieces as it becomes ready, instead of waiting for the entire page. The browser starts painting the first piece while the server is still working on the rest.

### The problem it solves

With classic SSR (`renderToString`), the response is all-or-nothing in three ways, each waiting for the slowest part of the page:

1. **Fetch everything before sending anything.** A product page whose reviews query takes 800 ms cannot send its header, image and price until those reviews arrive.
2. **Load all JavaScript before hydrating anything.**
3. **Hydrate everything before anything is interactive.**

Streaming fixes the first; [[b4-selective-hydration|selective hydration]] fixes the other two. Both are organised around [[b4-suspense|Suspense]] boundaries.

### How it works

With `renderToPipeableStream` (Node) or `renderToReadableStream` (Web Streams), React renders the tree, and wherever a component **suspends** — because it is waiting for data or for lazily loaded code — it emits the nearest Suspense boundary's fallback instead. Everything outside unresolved boundaries forms the **shell**, which is sent as soon as it is ready. When a suspended part resolves, React sends its HTML in a later chunk of the *same* HTTP response, together with a tiny inline script that moves it into place.

The program below shows the actual chunks. `Reviews` suspends on a promise that resolves after 100 ms. (React's inline scripts are long and minified, so the sink abbreviates them to `<script>…</script>`.)

```jsx title="streaming.jsx"
import { Suspense, use } from 'react';
import { renderToPipeableStream } from 'react-dom/server';
import { Writable } from 'node:stream';

const start = Date.now();
const reviewsPromise = new Promise((resolve) =>
  setTimeout(() => resolve(['Great lamp', 'Too bright']), 100),
);

function Reviews() {
  const reviews = use(reviewsPromise); // suspends until the promise resolves
  return <ul>{reviews.map((r) => <li key={r}>{r}</li>)}</ul>;
}

function Page() {
  return (
    <main>
      <h1>Desk lamp</h1>
      <Suspense fallback={<p>Loading reviews…</p>}>
        <Reviews />
      </Suspense>
    </main>
  );
}

const sink = new Writable({
  write(chunk, _enc, done) {
    const ms = Math.round((Date.now() - start) / 100) * 100;
    const html = chunk.toString().replace(/<script>[\s\S]*?<\/script>/g, "<script>…</script>");
    console.log(`--- chunk at ~${ms}ms ---\n${html}`);
    done();
  },
});

const stream = renderToPipeableStream(<Page />, {
  onShellReady() {
    stream.pipe(sink);
  },
});
```

```output
--- chunk at ~0ms ---
<main><h1>Desk lamp</h1><!--$?--><template id="B:0"></template><p>Loading reviews…</p><!--/$--></main><script>…</script>
--- chunk at ~100ms ---
<div hidden id="S:0"><ul><li>Great lamp</li><li>Too bright</li></ul></div><script>…</script>
```

This output comes from React 19.2 on Node.js 22; the marker format is an internal detail and may change between React versions. Reading it:

- **First chunk (the shell).** The heading is sent immediately. The Suspense boundary is marked with `<!--$?-->` (meaning "pending") and contains a `<template id="B:0">` placeholder plus the fallback. The browser paints the heading and "Loading reviews…" right away.
- **Second chunk.** When the promise resolves, React sends the real reviews inside a hidden `<div id="S:0">`, followed by a script that finds placeholder `B:0`, removes the fallback, and moves the content of `S:0` into its place.

All of this happens inside one HTTP response; no extra request is made, and the swap works before React itself has loaded, because the inline script is plain JavaScript.

```mermaid title="One response, several chunks"
sequenceDiagram
    participant B as Browser
    participant S as Server
    B->>S: GET /product/lamp
    S-->>B: chunk 1: shell with fallback
    Note over B: paint heading and fallback
    Note over S: reviews query resolves
    S-->>B: chunk 2: reviews HTML + swap script
    Note over B: fallback replaced by reviews
    S-->>B: end of response
```

### Practical details

**Status codes and headers** can only be set before the first byte is sent. Decide them in `onShellReady` (or `onShellError` for a 500). If a component *inside* a boundary throws after the shell has been sent, React calls `onError`, emits the boundary's fallback, and retries rendering that part on the client — the status code is already 200. Code that must return a 404 for missing data should run before the shell is sent, outside any boundary.

**Crawlers** may not wait for streamed chunks or run the swap scripts. Many servers detect bots and wait for `onAllReady`, which fires when everything has resolved, then send the complete HTML at once.

**Where to put boundaries** is a design decision. Put them around independent, slower regions (reviews, recommendations, a comments thread), not around every component. Too few boundaries and the shell waits on slow data; too many and the page fills in as a jittery sequence of pops. See [[b4-suspense-boundaries]].

**Infrastructure must not buffer.** Some proxies, compression settings or serverless platforms collect the whole response before forwarding it, which silently removes the benefit. Check that the first chunk really reaches the browser early.

In the Next.js App Router, `loading.tsx` files and `<Suspense>` around async [[b4-server-components|Server Components]] produce exactly this streaming behaviour; see [[b4-rsc-suspense-streaming]] in the Server Components lesson, which is the continuation of this idea.

## Selective / Progressive Hydration {#b4-selective-hydration}

**Selective hydration** is React's ability to hydrate different parts of a page independently, in priority order, instead of hydrating the whole tree in one blocking pass. **Progressive hydration** is the broader term for any approach that makes a server-rendered page interactive gradually rather than all at once.

### The problem: all-or-nothing hydration

Before React 18, `hydrate` processed the entire tree in one uninterruptible pass, and could only begin once the JavaScript for every component was loaded. On a large page on a mid-range phone, that pass could take several hundred milliseconds or more, during which the main thread was blocked. A user who tapped the menu button saw nothing happen; the tap might be lost entirely.

### What React 18+ does

With `hydrateRoot` and streaming SSR, every Suspense boundary becomes a separate unit of hydration:

1. **Hydration can start before all HTML or code has arrived.** The shell hydrates as soon as its own code is loaded. A boundary whose HTML is still streaming, or whose component is a [[b4-lazy-loading|lazy-loaded]] chunk that has not downloaded yet, is skipped for now and hydrated later.
2. **Hydration yields to the browser.** React hydrates in small units of work and gives the main thread back between them, so the page stays responsive — the same [[b4-concurrent-rendering|concurrent rendering]] machinery used for transitions.
3. **User interaction raises priority.** If the user clicks inside a boundary that is not yet hydrated, React hydrates that boundary first, ahead of others. For discrete events such as clicks, React records the event and replays it once the target is hydrated, so the click is not lost.

```jsx title="product-page.jsx"
import { Suspense, lazy } from 'react';

const Comments = lazy(() => import('./Comments.jsx'));
const Recommendations = lazy(() => import('./Recommendations.jsx'));

export function ProductPage() {
  return (
    <>
      <Header /> {/* part of the shell: hydrates first */}
      <ProductDetails />
      <Suspense fallback={<Spinner />}>
        <Comments /> {/* its own hydration unit */}
      </Suspense>
      <Suspense fallback={<Spinner />}>
        <Recommendations /> {/* another independent unit */}
      </Suspense>
    </>
  );
}
```

This fragment refers to components defined elsewhere, so it has no output on its own. Suppose the page has streamed in fully, but neither lazy chunk has hydrated yet. The user clicks a "Reply" button in the comments. React pauses whatever lower-priority hydration it was doing, hydrates `Comments` (loading its chunk if needed), then dispatches the click to the now-live button. `Recommendations` hydrates afterwards. Without the boundaries, the whole page would hydrate as one block and the click would have to wait for all of it.

| Timeline | Without boundaries | With Suspense boundaries |
|---|---|---|
| HTML | Sent after slowest data | Shell first, sections streamed |
| Hydration starts | After all JS for the page loads | After the shell's JS loads |
| Main thread | Blocked for one long pass | Yields between units |
| Click on comments | Waits for everything | Comments hydrate first, click replayed |

### Other forms of progressive hydration

React's selective hydration still hydrates *every* client component eventually. Other approaches avoid hydrating some parts at all:

- **Islands architecture** (Astro, and similar tools): the page is static HTML by default, and only marked components ("islands") ship JavaScript and hydrate. Astro lets each island choose when, for example `client:load`, `client:idle` or `client:visible` (hydrate when scrolled into view).
- **React Server Components**: server components never hydrate because they never ship code; only client components do. This is the React-native way to shrink hydration work — see [[b4-server-components]] and [[b4-rsc-bundle-size]].
- **Resumability** (Qwik): serialises enough state into the HTML that the app resumes without re-executing components, loading code only for the handler that is triggered.

The trade-off is the same throughout: less hydration means less JavaScript and faster interactivity, at the cost of a stricter split between interactive and static parts of the page.

## In real systems

- Next.js, React Router and TanStack Start use `hydrateRoot` with streaming; you mostly control hydration by where you place Suspense boundaries and which components are client components.
- Hydration errors are tracked in production through `onRecoverableError` (and framework equivalents) and sent to error monitoring, because they silently waste server work and hurt performance.
- Teams measure the gap between LCP (content visible) and the point where key controls respond, often through INP. A page that paints at 1 s but hydrates at 4 s feels broken.
- Browser extensions that inject elements are a common source of production-only mismatch reports; React 19 is more tolerant of unexpected tags injected into `<head>` and `<body>` by third parties, but changes inside your app's markup still mismatch.

## Common mistakes

**Assuming hydration is free.** It costs JavaScript download and CPU proportional to the hydrated tree. A page that is mostly static text but rendered entirely by client components pays to hydrate all of it.

**Silencing mismatches with `suppressHydrationWarning` everywhere.** It only covers one element's own content, it leaves server content unpatched, and it hides real bugs. Fix the cause.

**Rendering browser-only state in the first render.** Reading `localStorage` or `matchMedia` during render guarantees a mismatch for some users. Read them in an effect, or use a cookie the server can also see.

**No Suspense boundaries.** Without boundaries, streaming has nothing to stream and hydration has one giant unit; one mismatch re-renders the whole page on the client.

**Fetching again on the client.** Components that fetch their data in an effect after hydration, even though the server already rendered with it, cause a second request and may flash different content. Reuse the server data that the framework embeds.

## Interview perspective

**"What is hydration?"** React attaching to server-rendered HTML: rendering in memory, matching the existing DOM, adopting nodes and attaching handlers, without recreating the DOM. Contrast it with `createRoot`.

**"What causes hydration mismatches and how do you fix them?"** Non-deterministic or environment-dependent render output: time, randomness, `window` checks, locale, invalid nesting, extensions. Fix by rendering from shared data, deferring browser-only values to effects, using `useId`, correcting HTML, and only rarely `suppressHydrationWarning`.

**"How does streaming SSR work?"** Shell first with Suspense fallbacks; resolved boundaries arrive later in the same response as hidden HTML plus an inline script that swaps them in.

**"What is selective hydration?"** Suspense boundaries hydrate independently, hydration yields to the main thread, and boundaries the user interacts with are hydrated first, with the event replayed.

**Follow-up: "How would you reduce time-to-interactive on a large SSR page?"** Wrap independent regions in Suspense, lazy-load heavy below-the-fold components, move non-interactive UI to Server Components so it never hydrates, and check the main thread with a performance profile.

## Practice

1. Run the mismatch example, then fix it twice: once by passing the same value to both renders, once with an effect. Compare the final HTML in each case.
2. In the streaming example, add a second Suspense boundary whose promise resolves after 50 ms. Predict the order of the chunks, then run it.
3. Take a page you know (a news article, a product page) and draw its Suspense boundaries for streaming and hydration. Mark which parts could be Server Components and never hydrate.

```quiz
Q: A component renders `<span>{Math.random()}</span>` and the page is server-rendered with no Suspense boundaries. What happens during hydration in React 19?
- [ ] React keeps the server number and attaches handlers normally
- [ ] React throws an uncaught error and the page goes blank
- [x] React reports a recoverable error and re-renders the whole root on the client, replacing the server HTML
- [ ] React patches only the text of that span and keeps the rest of the server HTML
> A text mismatch makes React discard server HTML up to the nearest Suspense boundary; with none,
> that is the entire root, which is then client-rendered. The error is recoverable, so the page does
> not go blank. Keeping the server number happens only with `suppressHydrationWarning`, and React
> does not patch a single text node in place after a mismatch.
```

```quiz
Q: In streaming SSR, why should a 404 for a missing product be decided before the shell is sent?
- [ ] Because Suspense boundaries cannot render error messages
- [x] Because the status code and headers are sent with the first byte and cannot be changed afterwards
- [ ] Because `onAllReady` never fires for missing data
- [ ] Because crawlers ignore status codes in streamed responses
> HTTP sends the status line and headers before the body. Once the shell chunk has gone out with a
> 200, a later chunk cannot turn it into a 404. Boundaries can render error UI, `onAllReady` still
> fires, and crawlers do read status codes, so the timing constraint is the real reason.
```

```quiz
Q: A user clicks a button inside a Suspense boundary that has streamed in but not hydrated yet. What does React 18+ do?
- [ ] Ignores the click; the user must click again after hydration
- [ ] Hydrates the entire page synchronously, then handles the click
- [x] Raises that boundary's hydration priority, hydrates it, then replays the click
- [ ] Converts the boundary to client rendering and discards the click
> Selective hydration prioritises the boundary the user interacted with and replays discrete events
> such as clicks once it is hydrated. React does not need to hydrate the whole page first, and
> neither ignoring the click nor discarding server HTML is part of the design.
```

## Quick revision {#quick-revision}

- Hydration: `hydrateRoot` renders in memory, matches the existing DOM, adopts nodes, attaches handlers, runs effects.
- First client render must equal server output; data used on the server is embedded in the page.
- Mismatch: React reports a recoverable error and client-renders up to the nearest Suspense boundary (or root).
- Causes: time, randomness, `typeof window` in render, browser APIs, locale/time zone, invalid nesting, extensions, refetched data.
- Fixes: shared props/data, effects for browser-only values, `useId`, valid HTML, `suppressHydrationWarning` (one level, unpatched) as a last resort.
- Streaming: shell first with fallbacks (`<!--$?-->`, `template B:0`), resolved content later (`div hidden S:0` + swap script), one response.
- Status/headers fixed at first byte; bots → `onAllReady`; watch for buffering proxies.
- Selective hydration: per-boundary, yields to the main thread, interaction-prioritised, clicks replayed.
- Less hydration: islands, Server Components, resumability.

## Key takeaways {#key-takeaways}

- Hydration turns inert server HTML into a live React app by adopting existing DOM rather than recreating it.
- Server and client must agree on the first render; every mismatch costs a client re-render and is a bug to fix.
- Streaming SSR lets the server send the fast parts of a page immediately and the slow parts when ready.
- Selective hydration lets users interact with one part of the page before the rest is hydrated.
- Suspense boundaries are the unit for streaming, hydration and mismatch recovery — place them deliberately.
- The cheapest hydration is none: keep non-interactive UI out of the client bundle where your framework allows.
