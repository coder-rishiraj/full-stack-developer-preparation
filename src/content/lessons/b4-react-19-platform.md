---
summary: React DOM 19 understands the document head — titles, meta tags, stylesheets, scripts and resource hints — so components can declare what they need and React places, orders and de-duplicates it. You will learn how metadata hoisting, stylesheet precedence, async script de-duplication and the preload APIs work, and when a framework's own APIs are still the better choice.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why managing the document head from components was hard before React 19
  - Render title, meta and link tags from any component and predict where React places them
  - Use stylesheet precedence to control CSS order and explain how it interacts with Suspense
  - Choose between preconnect, prefetchDNS, preload and preinit for a given resource
  - Identify the cases where React does not hoist a tag, and the cases where a framework metadata API is better
---

## Introduction

A web page has two parts: the `<body>`, which holds the visible content, and the `<head>`, which holds information *about* the document — its title (shown in the browser tab and in search results), `<meta>` tags for search engines and social previews, stylesheets, scripts, and hints that tell the browser to start downloading resources early.

React has always rendered into a container inside `<body>`. The `<head>` was outside its reach, which created awkward problems. The component that knows the page title — a `ProductPage` that has just loaded a product — is deep in the tree, but the `<title>` element lives in `<head>`. Teams solved this with an effect (`useEffect(() => { document.title = product.name }, [product])`), which does nothing during server rendering, so crawlers and link previews saw the wrong title; or with a library such as `react-helmet`, which collected tags from the tree and wrote them into the head, with its own quirks around streaming and concurrent rendering.

Stylesheets had a similar problem. A component that needs `card.css` cannot easily guarantee the sheet is loaded before the card appears, or that it is loaded only once when twenty cards render, or that it comes after `reset.css` in the cascade.

React DOM 19 brings these concerns into React. This lesson covers:

- [[b4-document-metadata|Document Metadata Support]] — `<title>`, `<meta>` and `<link>` rendered anywhere and hoisted into `<head>`.
- [[b4-resource-handling|Stylesheet & Resource Handling]] — stylesheet `precedence`, Suspense integration, async script de-duplication, and the `preload`/`preinit` family.

## Before you start

- **How React renders to the DOM** — [[b4-react-dom]]. You need to know that React normally only controls the subtree it renders into.
- **Server rendering basics** — [[b4-ssr]] and [[b4-hydration]]. Head management matters most when HTML is produced on the server.
- **Suspense** — [[b4-suspense]], because stylesheet loading plugs into Suspense boundaries.
- **The browser's loading pipeline** — [[b3-critical-rendering-path]] explains why CSS blocks rendering and why early hints help.

## The intuition

Think of the `<head>` as a building's front desk and your components as offices on different floors. Before React 19, an office that wanted a visitor badge printed had to send someone down to the desk itself (an effect), or rely on a messenger service (a library). In React 19, every office can drop a request in its internal mail tray, and React — which runs the building — carries it to the front desk, removes duplicate requests, and files them in the right order. The office still decides *what* it needs; React decides *where* it goes.

## Document Metadata Support {#b4-document-metadata}

**Document metadata support** is React DOM 19's ability to render `<title>`, `<meta>` and `<link>` elements from any component and place them in the document's `<head>`, both when rendering on the server and when rendering on the client.

### Writing metadata next to the data

```jsx title="BlogPost.jsx"
function BlogPost({ post }) {
  return (
    <article>
      <title>{post.title}</title>
      <meta name="author" content={post.author} />
      <meta name="keywords" content={post.keywords.join(', ')} />
      <link rel="canonical" href={`https://example.com/blog/${post.slug}`} />
      <h1>{post.title}</h1>
      <p>{post.body}</p>
    </article>
  );
}
```

The tags are written inside `<article>` but do not end up there. During client rendering, React inserts them into `document.head`; during server rendering, React emits them in the `<head>` of the streamed HTML. When the component unmounts, React removes its tags; when `post.title` changes, the `<title>` in the head updates. There is no effect and no library.

You can see the server behaviour directly:

```js title="hoist-metadata.mjs"
import { createElement as h } from 'react';
import { renderToString } from 'react-dom/server';

function Post() {
  return h('article', null,
    h('title', null, 'My post'),
    h('meta', { name: 'author', content: 'Ada' }),
    h('p', null, 'Hi'));
}

console.log(renderToString(h(Post)));
console.log(renderToString(
  h('html', null, h('head'), h('body', null, h(Post)))));
```

```output
<title>My post</title><meta name="author" content="Ada"/><article><p>Hi</p></article>
<html><head><title>My post</title><meta name="author" content="Ada"/></head><body><article><p>Hi</p></article></body></html>
```

When React renders a whole document (second line), the tags go into `<head>`. When it renders only a fragment (first line), there is no head to target, so the hoistable tags are emitted at the start of the output instead.

### Which tags are hoisted

| Tag | Hoisted? |
|---|---|
| `<title>` | Yes, unless it is inside an `<svg>` (where `<title>` means an accessible label) or has an `itemProp` |
| `<meta>` | Yes, unless it has an `itemProp` |
| `<link>` | Yes, unless it has an `itemProp` or an `onLoad`/`onError` handler. Stylesheets get extra handling (next section) |

The `itemProp` exception exists because microdata (`itemProp`) uses `<meta>` and `<link>` *inside* the body to annotate the surrounding element; hoisting them would break their meaning. React leaves those in place.

### Multiple titles

React does **not** decide which of several titles wins. If two mounted components each render `<title>`, both are placed in the head, and browsers use the first one in document order. Render the title in exactly one place per page — usually the route component — or build a small wrapper that only the leaf route uses. A related rule: a `<title>` must have a single string child. `<title>{count} unread</title>` produces two text children (`count` and `" unread"`) and React warns; write ``<title>{`${count} unread`}</title>`` instead.

### Metadata and frameworks

React's built-in tags are deliberately simple: they render what you write, where you write it. Frameworks add more. Next.js's `metadata` export and `generateMetadata` function, for example, compute metadata on the server before rendering, merge values from nested layouts (a layout's default title overridden by a page's title), and generate Open Graph images. In such frameworks, prefer the framework API; use plain tags in client-side apps, in simple server setups, or for one-off tags. React's support also replaces most uses of `react-helmet` in single-page apps.

### Why it matters for SEO and sharing

Search engines and social networks read metadata from the HTML response. A title set in `useEffect` exists only after JavaScript runs, so a crawler that does not execute JavaScript, and every link-preview bot, sees the default title. Hoisted tags are part of the server-rendered HTML, so they are visible to all of them. In a purely client-rendered app this advantage is smaller, because there is no server HTML, but the code is still simpler than an effect.

## Stylesheet & Resource Handling {#b4-resource-handling}

**Stylesheet and resource handling** is React DOM 19's support for loading external resources — stylesheets, scripts, fonts and connection hints — declared from components, with React controlling their order, de-duplication and timing.

### Stylesheets with precedence

A `<link rel="stylesheet">` with a `precedence` prop becomes a **managed stylesheet**:

- React hoists it into `<head>` and inserts it only **once**, however many components render it (the `href` is the identity).
- React orders managed stylesheets by precedence group. Sheets in the same group appear together, in the order React first saw them.
- On the client, content inside a Suspense boundary is **not revealed until the stylesheets it needs have loaded**, so users do not see a flash of unstyled content.

The order of groups is decided by the order in which React *first encounters* each precedence value, not by the name. `precedence="high"` has no special meaning; it is just a label. Here is a page whose layout uses a `base` group and whose buttons use a `components` group, with two buttons and a duplicated async script:

```js title="stylesheets.mjs"
import { createElement as h } from 'react';
import { renderToString } from 'react-dom/server';

function Button() {
  return h('button', null,
    h('link', { rel: 'stylesheet', href: '/button.css', precedence: 'components' }),
    'OK');
}
function Layout({ children }) {
  return h('main', null,
    h('link', { rel: 'stylesheet', href: '/reset.css', precedence: 'base' }),
    children);
}
function Page() {
  return h(Layout, null,
    h('link', { rel: 'stylesheet', href: '/theme.css', precedence: 'base' }),
    h('script', { async: true, src: '/chat-widget.js' }),
    h(Button), h(Button),
    h('script', { async: true, src: '/chat-widget.js' }));
}
const html = renderToString(
  h('html', null, h('head'), h('body', null, h(Page))));
console.log(html.replace('</head>', '</head>\n'));
```

```output
<html><head><link rel="stylesheet" href="/reset.css" data-precedence="base"/><link rel="stylesheet" href="/theme.css" data-precedence="base"/><link rel="stylesheet" href="/button.css" data-precedence="components"/><script async="" src="/chat-widget.js"></script></head>
<body><main><button>OK</button><button>OK</button></main></body></html>
```

Read the output carefully. `base` was encountered first (in `Layout`), so both `base` sheets come before `components`, even though `theme.css` was written *after* `reset.css` in a different component. `button.css` appears once despite two buttons. The async script appears once despite being rendered twice. React marks managed sheets with `data-precedence` so that, on the client, it can find existing groups and insert new sheets in the right place.

Why does order matter? In CSS, when two rules with equal specificity conflict, the later one wins. A reset that loads after component styles would undo them. Precedence lets a component declare "I belong with the component styles" without knowing what else is on the page.

A `<link rel="stylesheet">` **without** `precedence` is treated as an ordinary element: React renders it where you wrote it, does not de-duplicate it and does not wait for it. That keeps existing code working unchanged.

### Stylesheets and Suspense

When a component inside a Suspense boundary renders a managed stylesheet that has not loaded yet, React treats the boundary as not ready: it keeps showing the fallback (or the previous content, during a transition) until the sheet loads. During streaming server rendering, React makes sure the sheet is in the stream before the HTML of the boundary that depends on it is revealed. The practical effect is that a lazily loaded, code-split component can bring its own CSS, and users never see it unstyled. See [[b4-suspense-boundaries]].

### Async scripts

`<script async src="...">` can be rendered anywhere in the tree. React hoists it to `<head>` during server rendering and de-duplicates it by `src`, so a `<Map>` component used three times loads the map library once. Only **async** scripts get this treatment: a normal, synchronous script's position in the document affects execution order, so React leaves it where it is and does not de-duplicate it.

### Resource hints: preconnect, prefetchDNS, preload, preinit

Often you know about a resource before any component renders the tag that uses it. A font referenced from CSS, for example, is discovered only after the CSS is downloaded and parsed. React DOM 19 exports functions you can call during render or in event handlers to tell the browser early:

| Function | What the browser does | Use it for |
|---|---|---|
| `prefetchDNS(href)` | Looks up the domain's IP address | Domains you *might* request from |
| `preconnect(href)` | Opens a connection (DNS, TCP, TLS) | Domains you *will* request from soon |
| `preload(href, { as })` | Downloads the resource, does not execute or apply it | Fonts, images, stylesheets, scripts needed soon |
| `preloadModule(href)` | Downloads an ES module | Modules you will import soon |
| `preinit(href, { as })` | Downloads **and** executes the script or inserts the stylesheet | Scripts or styles needed for the current page |
| `preinitModule(href)` | Downloads and executes an ES module | Module scripts needed now |

```jsx title="MapPage.jsx"
import { preconnect, prefetchDNS, preload, preinit } from 'react-dom';

function MapPage() {
  preconnect('https://tiles.example.com');
  prefetchDNS('https://analytics.example.com');
  preload('/fonts/inter.woff2', { as: 'font', type: 'font/woff2', crossOrigin: 'anonymous' });
  preinit('/map-library.js', { as: 'script' });
  return <div id="map">…</div>;
}
```

During server rendering, these calls turn into tags near the top of `<head>`. Rendering this component inside a full document with React 19.2's `renderToString` produced, in the head: `<link rel="preconnect" href="https://tiles.example.com"/>`, `<link href="https://analytics.example.com" rel="dns-prefetch"/>`, `<link rel="preload" href="/fonts/inter.woff2" as="font" crossorigin="" type="font/woff2"/>` and `<script src="/map-library.js" async=""></script>`. On the client, the same calls insert the tags into `document.head` if they are not already present. Each call is de-duplicated, so calling them on every render is cheap.

Fonts need `crossOrigin` even on the same origin, because font requests are always made in CORS mode; a preload without it is fetched twice. Calling these functions in an event handler is useful too: on hover over a "Open map" button, `preload` the map script so it is ready by the time the click happens.

### How this differs from adding tags by hand

You could always write `<link rel="preload">` in a static `index.html`. The difference is that React's version is *dynamic and colocated*: the component that needs a resource declares it, and only pages that render that component pay for it. That makes it compatible with code splitting ([[b4-code-splitting]]).

## How it works internally

```mermaid title="Where a hoistable tag goes"
flowchart TD
  A["Component renders a tag"] --> B{"title, meta or link?"}
  B -- No --> Z["Render in place"]
  B -- Yes --> C{"itemProp, inside svg, or link with onLoad/onError?"}
  C -- Yes --> Z
  C -- No --> D{"stylesheet with precedence?"}
  D -- Yes --> E["Managed resource: dedupe by href, order by group, block Suspense reveal until loaded"]
  D -- No --> F["Hoist to head; removed on unmount"]
```

On the server, React's streaming renderer (Fizz) collects hoistable elements and resources while rendering and writes them into the `<head>` part of the stream, before body content that needs them. Resources discovered later, inside a Suspense boundary that streams in afterwards, are written just before that boundary's content. On the client, React keeps a per-document map of resources keyed by `href`. Hydration matches the tags the server emitted, using attributes such as `data-precedence`, instead of inserting duplicates. Because hoisted tags live outside the root container, React also tolerates extra tags that browser extensions or third-party scripts put in the head during hydration.

## In real systems

**Framework apps** usually use the framework's metadata API for titles and descriptions and rely on the framework's CSS pipeline, which in turn uses React's stylesheet support to stream CSS alongside Suspense boundaries.

**Client-side apps** replace `react-helmet` and title effects with plain `<title>` tags in route components, and use `preload`/`preconnect` for fonts and API domains.

**Component libraries** that ship plain CSS files can render `<link rel="stylesheet" precedence="...">` inside their components, so consumers get the right CSS loaded once, without a global import. This works best with a small set of agreed precedence names across an app.

**Third-party widgets** (chat, maps, payments) are loaded with `<script async>` inside the component that uses them, removing the "load the script once" boilerplate.

## Trade-offs and alternatives

Built-in metadata is intentionally minimal: no merging of nested titles, no "title template" such as `%s | My Site`, no deduplication of different `<title>` elements. Frameworks or a tiny custom component fill that gap. Precedence ordering by first encounter is simple but implicit; if a page happens to render a component group before the base group, the order changes. Teams avoid surprises by rendering their base stylesheet group at the root. CSS-in-JS libraries and CSS Modules bundled by the build tool remain valid alternatives for styling; React's stylesheet support is most useful for plain CSS files loaded by URL. Resource hints are powerful but can waste bandwidth if overused: preload only what the current page will really use.

## Common mistakes

**Rendering titles in several components.** All are hoisted, and the first in the head wins. Render one title per page.

**Interpolating several children into `<title>`.** `<title>Hi {name}</title>` has two children. Use a template string.

**Forgetting `precedence`.** Without it, a stylesheet is an ordinary element: not hoisted, not de-duplicated, not awaited by Suspense.

**Assuming precedence names have meaning.** `"high"` and `"low"` are labels; order comes from first encounter.

**Expecting synchronous scripts to be de-duplicated.** Only `async` scripts are hoisted and de-duplicated.

**Preloading fonts without `crossOrigin`.** The preloaded response cannot be reused and the font downloads twice.

**Using built-in tags instead of the framework's metadata API in Next.js.** You lose server-side metadata generation and layout merging.

## Interview perspective

**"How does React 19 handle `<title>` inside a component?"** It hoists it into `<head>` on both server and client, updates it when it changes and removes it on unmount. Exceptions: inside `<svg>`, or with `itemProp`. React does not pick between multiple titles.

**"What does the `precedence` prop do?"** It turns a stylesheet link into a managed resource: hoisted, de-duplicated by `href`, ordered by group, and integrated with Suspense so content is not revealed before its CSS loads. Follow-up: groups are ordered by first encounter.

**"What is the difference between `preload` and `preinit`?"** `preload` only downloads; `preinit` downloads and executes the script or applies the stylesheet. `preconnect` and `prefetchDNS` only warm up connections.

**"Why was `react-helmet` needed, and is it still?"** React could not render into `<head>` from the component tree. In React 19 it can, so most client apps no longer need it; frameworks provide richer APIs.

## Practice

1. Replace a `useEffect` that sets `document.title` with a `<title>` tag. Verify with `renderToString` that the title now appears in server-rendered HTML.
2. Build three components that each render `<link rel="stylesheet" precedence="...">` with two precedence groups. Change the order in which they render and predict the resulting head order before running it.
3. Write a `<Map>` component that renders `<script async src="/map.js">` and use it three times. Confirm the script appears once.
4. On hover of a "Show video" button, call `preload` for the video player script. Explain what the user gains.

```quiz
Q: A page renders `<Layout>` (a stylesheet with `precedence="base"`) and inside it two `<Card>` components, each rendering a stylesheet with `href="/card.css"` and `precedence="components"`. What ends up in `<head>`?
- [ ] Two `card.css` links, then the base sheet
- [x] The base sheet, then one `card.css` link
- [ ] One `card.css` link, then the base sheet, because "components" sorts before "base"
- [ ] Nothing; stylesheets stay where they are rendered
> Managed stylesheets are de-duplicated by `href` and grouped by precedence, with groups ordered by first encounter. `Layout` renders first, so `base` comes first. Precedence names are not sorted alphabetically.
```

```quiz
Q: Which `<meta>` tag does React 19 leave in place instead of hoisting to `<head>`?
- [ ] `<meta name="description" content="...">`
- [ ] `<meta property="og:title" content="...">`
- [x] `<meta itemProp="price" content="9.99">`
- [ ] `<meta name="robots" content="noindex">`
> Tags with `itemProp` are microdata annotations of the surrounding body element, so moving them would change their meaning. React leaves them where they are rendered and hoists the others.
```

```quiz
Q: You know a page will need a script from a CDN and want it downloaded and executed as soon as possible. Which call fits?
- [ ] `prefetchDNS(url)`
- [ ] `preconnect(url)`
- [ ] `preload(url, { as: 'script' })`
- [x] `preinit(url, { as: 'script' })`
> `preinit` downloads and executes the script. `preload` only downloads, and `preconnect`/`prefetchDNS` only prepare the connection.
```

## Quick revision {#quick-revision}

- React DOM 19 hoists `<title>`, `<meta>`, `<link>` from anywhere into `<head>` (server and client); removed on unmount, updated on change.
- Not hoisted: `<title>` in `<svg>`; any with `itemProp`; `<link>` with `onLoad`/`onError`.
- Multiple titles: all hoisted, browser uses the first. One title per page; single string child.
- Frameworks (Next.js `metadata`/`generateMetadata`) offer merging and server generation — prefer them there.
- `<link rel="stylesheet" precedence="x">`: hoisted, de-duplicated by `href`, grouped, groups ordered by **first encounter**; Suspense waits for it to load. Without `precedence`: ordinary element.
- `<script async>`: hoisted and de-duplicated by `src`. Sync scripts untouched.
- `prefetchDNS` < `preconnect` < `preload`/`preloadModule` (download) < `preinit`/`preinitModule` (download + execute/apply). Callable in render or handlers; de-duplicated.
- Fonts: `preload(..., { as: 'font', crossOrigin: 'anonymous' })`.

## Key takeaways {#key-takeaways}

- React 19 lets components declare the head content they need; React handles placement, de-duplication and order.
- Metadata in server-rendered HTML is visible to crawlers and link-preview bots, which effects never were.
- The `precedence` prop turns a stylesheet into a managed resource that is ordered, loaded once and coordinated with Suspense.
- Resource hint functions let you start downloads early, from the component that knows what it needs.
- Built-in support is deliberately minimal; frameworks build richer metadata systems on top of it.
