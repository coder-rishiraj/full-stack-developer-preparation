---
summary: The critical rendering path is the sequence of work a browser must finish before it can show the first pixels of a page — building the DOM, building the CSSOM, merging them into a render tree, then layout and paint. You will learn what each stage needs, what makes it wait, and how to shorten the path so pages appear sooner.
difficulty: intermediate
minutes: 50
objectives:
  - Trace the stages from HTML bytes to pixels and name what each stage produces
  - Explain what the CSSOM is, how the cascade turns rules into computed styles, and why CSS blocks rendering
  - Explain how the DOM and CSSOM combine into a render tree and which nodes are left out
  - Identify the critical resources, critical bytes and critical round trips of a page
  - Choose changes that shorten the critical rendering path and predict their effect on first paint
---

## Introduction

When you type a URL, the server sends back HTML as a stream of bytes. Those bytes are not a picture. Before anything appears on screen, the browser has to understand the HTML, find and understand every stylesheet that might change how the page looks, decide which elements are actually visible, work out where each one goes, and finally fill in pixels. The ordered chain of work that has to happen before that **first paint** is called the **critical rendering path** (CRP).

The word *critical* matters. A page may reference fifty files, but only some of them stand between the user and the first useful frame. A stylesheet in `<head>` is on the path, because the browser refuses to paint until it has it. An image is not: the browser can paint the page and fill the image in later. A script tag without `async` or `defer` is on the path, because it stops the HTML parser. Optimising the CRP means finding the resources that are on the path and either removing them, shrinking them, or moving them off it.

This is the foundation for most loading-performance work. Metrics such as First Contentful Paint (FCP) and Largest Contentful Paint (LCP) — see [[b3-first-paint-timing]] and [[b3-lcp]] — measure how long this path takes in practice. Techniques you will meet later in this module, such as [[b3-critical-css]], [[b3-blocking-vs-nonblocking|non-blocking resources]] and [[b3-font-loading-render|font loading]], are all ways of shortening it.

## Before you start

- **The DOM** — the tree of node objects the browser builds from HTML. See [[b3-dom-tree-model]].
- **What the rendering engine does** — the component (Blink, WebKit, Gecko) that parses, styles, lays out and paints. See [[b3-rendering-engine]].
- **HTML parsing** — that the parser reads the document incrementally and can be paused by scripts. See [[b3-html-parsing]].

You do not need to know layout or paint in depth; they are introduced here and taught fully in [[b3-layout]] and [[b3-paint]].

## The intuition

Think of a print shop laying out a magazine page. The editor sends the text and its structure — headline, paragraphs, sidebar. The designer sends a style guide — fonts, column widths, which boxes to leave out of this edition. The layout artist cannot start until they have *both*: text without the style guide would be laid out in the wrong fonts and widths, and everything would have to be redone when the guide arrives. Once both are in hand, the artist drops the boxes that are cut from this edition, measures where every remaining box goes, and the press prints it.

The browser behaves the same way. The HTML is the text, the CSS is the style guide, the **render tree** is the list of boxes that actually appear, **layout** is the measuring, and **paint** is the printing. The analogy stops working in one place: a browser does not print once. It keeps re-running parts of this pipeline whenever the DOM or styles change, which is the subject of [[b3-reflow-repaint]].

## The stages at a glance

```mermaid title="The critical rendering path"
flowchart LR
  H["HTML bytes"] --> D["DOM"]
  C["CSS bytes"] --> S["CSSOM"]
  D --> R["Render tree"]
  S --> R
  R --> L["Layout"]
  L --> P["Paint"]
  P --> K["Composite"]
  J["Sync script"] -. "pauses parser" .-> D
  S -. "must finish before" .-> J
```

1. **Build the DOM.** The HTML parser turns bytes into characters, characters into tokens, tokens into nodes, and nodes into the DOM tree. It works incrementally: the DOM grows while bytes are still arriving.
2. **Build the CSSOM.** Every stylesheet — external `<link>`, `<style>` blocks, inline `style` attributes, and the browser's own default stylesheet — is parsed into the CSS Object Model.
3. **Compute styles and build the render tree.** For each DOM node, the browser works out which rules apply and computes the final value of every property. Nodes that will not be drawn are dropped.
4. **Layout.** The browser computes the exact position and size of every box, starting from the viewport size.
5. **Paint.** It records drawing commands — backgrounds, borders, text, images — for each box, then rasterises them into pixels.
6. **Composite.** Painted layers are combined, often on the GPU, into the frame that reaches the screen. See [[b3-compositing]].

Steps 4 to 6 are covered in module B3.7. This lesson concentrates on steps 1 to 3, because that is where loading decisions — which file blocks what — have their effect.

## CSSOM {#b3-cssom}

The **CSS Object Model (CSSOM)** is the browser's in-memory representation of all the CSS that applies to a document. Where the DOM describes *what is on the page*, the CSSOM describes *how things should look*. The browser builds it by parsing every stylesheet the page uses, and it is exposed to JavaScript through APIs such as `document.styleSheets` and `getComputedStyle`.

### Where its rules come from

A page's styles come from more places than the stylesheets you write. The browser has a **user-agent stylesheet** that makes `<h1>` large and bold, gives `<body>` an 8-pixel margin and sets `display: none` on `<head>`, `<script>` and anything with the `hidden` attribute. Your **author stylesheets** — `<link rel="stylesheet">`, `<style>` blocks and `style="…"` attributes — come next. Users can add their own preferences as well, such as a minimum font size. All of these feed the same model.

Each stylesheet becomes a `CSSStyleSheet` object containing a list of rules, and each rule pairs a selector with a block of declarations. You can see this structure directly:

```js
// Build a stylesheet in code and inspect its rules: the same objects the parser makes.
const sheet = new CSSStyleSheet();
sheet.replaceSync(`
  .card { padding: 16px; color: navy; }
  @media (min-width: 600px) { .card { padding: 24px; } }
`);
for (const rule of sheet.cssRules) {
  console.log(rule.constructor.name, '→', rule.cssText.replace(/\s+/g, ' '));
}
```

```output
CSSStyleRule → .card { padding: 16px; color: navy; }
CSSMediaRule → @media (min-width: 600px) { .card { padding: 24px; } }
```

This snippet needs a browser (constructable stylesheets are a DOM API, not part of Node), so it runs in the page preview. It shows that the CSSOM keeps rules in their original structure — a media rule still contains its nested rule. Deciding which rules apply to which element is a separate step.

### From rules to computed values

Knowing the rules is not enough to draw anything. For each element the browser must answer: what is this element's `padding`, really? That answer comes from three mechanisms.

The **cascade** picks a winner when several declarations set the same property on the same element. It compares, in order, origin and importance (author `!important` beats normal author styles, which beat user-agent styles), then cascade layers, then **specificity** (an ID selector beats a class, which beats a type selector), and finally source order (later wins). **Inheritance** fills in properties nobody set: `color` and `font-family` inherit from the parent, while `padding` and `border` do not. **Defaulting** supplies the initial value for anything still unset — `display: inline` for an unknown element, for example.

The result is the **computed style**: one value for every CSS property on every element. `getComputedStyle(element)` returns a read-only view of it (strictly, the *resolved* value, which for a few properties such as `width` is the final used pixel value after layout).

```html
<style>
  p { color: gray; }
  .note { color: navy; }
  #intro { font-size: 20px; }
</style>
<div style="font-family: Georgia">
  <p id="intro" class="note">Hello</p>
</div>
<script>
  const s = getComputedStyle(document.getElementById('intro'));
  // color: class beats type selector; font-family: inherited from the div
  console.log(s.color, '|', s.fontSize, '|', s.fontFamily);
</script>
```

```output
rgb(0, 0, 128) | 20px | Georgia
```

This is browser behaviour (not run here); the values follow directly from the cascade rules above, and browsers report colours in `rgb()` form.

### Why CSS blocks rendering

Here is the key fact for the critical rendering path: **the browser will not paint until it has built the CSSOM from every render-blocking stylesheet.** By default, a `<link rel="stylesheet">` in `<head>` is render-blocking.

The reason is that CSS rules are not local. A rule at the very end of a stylesheet — `body { display: grid }` — can change how every element on the page is laid out. If the browser painted using a half-parsed stylesheet, it would paint the page wrong and then repaint it when the rest arrived. That visible jump is the **Flash of Unstyled Content (FOUC)**. Browsers choose to show nothing for a moment rather than show the wrong thing.

CSS has a second, less obvious effect: it is **script-blocking**. A classic `<script>` can call `getComputedStyle` or read `offsetWidth`, and it must see correct answers. So a parser-blocking script that comes after a stylesheet waits until that stylesheet has loaded and been parsed. The chain is: stylesheet blocks the script, the script blocks the parser, so a slow stylesheet ends up delaying DOM construction too. CSS on its own does not stop the HTML parser; it is the script in between that does.

Not every stylesheet blocks. A `<link>` whose `media` attribute does not match — `media="print"` on a screen, `media="(min-width: 1200px)"` on a phone — is still downloaded, at low priority, but does not block rendering. See [[b3-css-media-queries-loading]].

### Costs and pitfalls

The CSSOM has a cost proportional to how much CSS you ship and how complicated your selectors are. Every byte must be downloaded and parsed before first paint, and every element must be matched against the rules. Browsers match selectors **right to left**: for `.sidebar ul li a`, they start with every `a` and walk up the ancestors looking for an `li`, a `ul` and a `.sidebar`. Deep descendant selectors and broad `:has()` selectors make that work grow on large DOMs.

Two practical pitfalls come up often. Reading `cssRules` from a stylesheet served by another origin without CORS throws a `SecurityError`, so tools that inspect styles must handle it. And calling `getComputedStyle` and then reading a layout value inside a loop that also writes styles forces the browser to recompute styles and layout repeatedly — the problem described in [[b3-layout-thrashing]].

## Render Tree {#b3-render-tree}

The **render tree** is the tree of things the browser will actually lay out and draw. It is built from the DOM and the CSSOM together, and it differs from the DOM in a simple but important way: it contains only what is rendered, and each entry carries the computed style the browser will use. Engines give it different internal names — Blink calls its objects `LayoutObject`s and the result the layout tree, Gecko uses "frames" — but the idea is the same.

### What is in it and what is not

Most DOM elements produce one render-tree entry. Some produce none, and some produce entries that have no DOM node of their own.

| DOM content | In the render tree? | Why |
|---|---|---|
| `<head>`, `<script>`, `<meta>`, `<link>` | No | The user-agent stylesheet gives them `display: none` |
| Any element with `display: none` (and all its descendants) | No | It generates no box at all |
| Element with `visibility: hidden` | Yes | It still takes up space, so layout needs it; it is just not painted |
| Element with `opacity: 0` | Yes | It is laid out and painted, only fully transparent |
| `::before` / `::after` with `content` | Yes, with no DOM node | The CSS creates the box |
| Text inside a visible element | Yes | Text gets its own render objects (line boxes, text fragments) |
| Children of `display: contents` | Yes, but the element itself has no box | Its children are promoted to its parent |

Two rows deserve attention because they cause most confusion. First, `display: none` removes the *whole subtree*: a child cannot set itself back to visible. Second, `visibility: hidden` keeps the element in the render tree because the box still occupies space. The full comparison is in [[b3-display-none-visibility]].

The render tree is also why pseudo-elements matter for performance and debugging. A decorative `::before` on every list item is a real box with its own layout and paint, even though you will never find it with `querySelector`.

### What the render tree enables

Separating "what exists" (DOM) from "what is drawn" (render tree) lets the browser skip work. Layout runs over the render tree, so an element hidden with `display: none` costs nothing in layout and paint, however large its subtree. It still costs memory in the DOM, which is why huge hidden panels are not free. Modern features build on this: [[b3-content-visibility]] lets the browser keep elements in the render tree but skip their layout and paint while off screen.

When something changes, the browser updates only the affected parts. Changing a class on one element recomputes styles for that element (and possibly its descendants and siblings, depending on selectors), then re-runs layout for the affected region and repaints. Changing `display` from `none` to `block` creates a new branch of the render tree, which then has to be laid out from scratch.

## DOM + CSSOM → Render Tree {#b3-dom-cssom-merge}

Combining the DOM and the CSSOM into a render tree is the step where structure and style meet. It is often drawn as two arrows joining, but it is really a walk over the DOM in which each node is styled and either kept or skipped. The step is usually called **style recalculation** (Chrome DevTools labels it *Recalculate Style*), followed by building or updating the layout tree.

### The algorithm

The browser starts at the root of the DOM and, for each node:

1. Finds every CSSOM rule whose selector matches the node.
2. Runs the cascade to pick the winning declaration for each property, takes inherited values from the parent's computed style, and fills defaults.
3. Checks the computed `display`. If it is `none`, the node and its entire subtree are skipped — the walk does not descend.
4. Otherwise it creates a render object holding the computed style, and continues into the children.

The model below captures that walk in plain JavaScript. It is deliberately tiny — real engines match selectors, share styles between similar elements and handle dozens of special cases — but the skip-or-create decision is the same.

```js title="render-tree.js"
// A tiny model of render-tree construction: DOM + computed styles -> render tree.
const dom = {
  tag: 'body', children: [
    { tag: 'h1', text: 'Shop' },
    { tag: 'nav', className: 'menu', children: [{ tag: 'a', text: 'Home' }] },
    { tag: 'div', className: 'modal', children: [{ tag: 'p', text: 'Sign up' }] },
    { tag: 'p', className: 'ghost', text: 'Reserved space' },
    { tag: 'script' },
  ],
};
// Stand-in for the CSSOM after the cascade: selector -> declarations.
const rules = [
  { match: (n) => n.tag === 'script', style: { display: 'none' } }, // UA stylesheet
  { match: (n) => n.className === 'modal', style: { display: 'none' } },
  { match: (n) => n.className === 'ghost', style: { visibility: 'hidden' } },
  { match: (n) => n.tag === 'nav', style: { display: 'flex' } },
];
const inherited = ['visibility'];

function computeStyle(node, parentStyle) {
  const style = { display: node.tag === 'a' ? 'inline' : 'block', visibility: 'visible' };
  for (const p of inherited) style[p] = parentStyle[p] ?? style[p];
  for (const r of rules) if (r.match(node)) Object.assign(style, r.style);
  return style;
}

function buildRenderTree(node, parentStyle = {}) {
  const style = computeStyle(node, parentStyle);
  if (style.display === 'none') return null; // whole subtree skipped
  const kids = (node.children ?? [])
    .map((c) => buildRenderTree(c, style))
    .filter(Boolean);
  return { tag: node.tag, display: style.display, painted: style.visibility === 'visible', kids };
}

function print(box, depth = 0) {
  const note = box.painted ? '' : '  (laid out, not painted)';
  console.log(`${'  '.repeat(depth)}${box.tag} [${box.display}]${note}`);
  box.kids.forEach((k) => print(k, depth + 1));
}
print(buildRenderTree(dom));
```

```output
body [block]
  h1 [block]
  nav [flex]
    a [inline]
  p [block]  (laid out, not painted)
```

Walk through the output. The `<script>` is gone because the user-agent stylesheet hides it. The `.modal` div is gone *and so is its `<p>`*: the walk returned before visiting the children, which is why `display: none` cannot be overridden by a descendant. The `.ghost` paragraph is still present — it will get a position and size in layout — but it is marked as not painted. And `visibility` is passed down as an inherited property, which is how a child of a `visibility: hidden` parent can set `visibility: visible` and reappear, something no child of a `display: none` parent can do.

### Why both trees must be ready

The merge needs a computed style for every node, and a computed style depends on *all* rules, from every stylesheet, in order. That is the precise reason the CSSOM is render-blocking: the merge cannot produce a correct render tree from a partial CSSOM. The DOM, by contrast, can be partial. Browsers render progressively: they can build a render tree for the part of the DOM parsed so far and paint it, then extend it as more HTML arrives. That is why a long HTML page starts to appear before the parser reaches the bottom, while a slow stylesheet in `<head>` keeps the whole screen blank.

### Keeping the merge cheap

The cost of style recalculation grows with the number of elements whose style must be recomputed multiplied by the work to match rules against each one. Three habits keep it small. Keep the DOM reasonably sized; a page with 10,000 elements does ten times the work of one with 1,000. Prefer simple, class-based selectors so matching fails fast. And change classes on the smallest element that needs it: toggling a class on `<body>` can invalidate styles for every element below it, while toggling it on one card invalidates only that card.

## How it works internally

The critical rendering path is not a strict sequence of separate phases; the stages overlap, and the browser has tricks to start downloads early.

As HTML streams in, the parser builds the DOM. When it meets a `<link rel="stylesheet">`, it starts the download and keeps parsing, because CSS does not block the parser. When it meets a classic `<script src>` without `async` or `defer`, it must stop: the script might call `document.write` and insert more HTML. If a stylesheet is still loading at that moment, the script also waits for the stylesheet, as explained above.

While the main parser is stopped, the **preload scanner** reads ahead in the raw HTML and starts downloading other resources it can see — later stylesheets, scripts, images. This is why moving resources into JavaScript-injected tags can make pages slower: the preload scanner cannot see them. See [[b3-preload-scanner]].

Once the render-blocking stylesheets are parsed and enough of the DOM exists, the browser runs style, layout and paint and produces the first frame. In Chromium, a page with no render-blocking resources may paint the first content before the HTML has finished downloading.

### Measuring the path

Three numbers describe how long a page's critical rendering path is:

- **Critical resources** — how many files block first render (typically the HTML, the stylesheets in `<head>`, and any parser-blocking scripts).
- **Critical bytes** — the total size of those files.
- **Critical path length** — the number of network round trips needed to fetch them, accounting for which ones can download in parallel and which are only discovered after another arrives.

A page with HTML and one stylesheet has two critical resources and a path length of two round trips (fetch HTML, then fetch the CSS it references). Add a stylesheet that `@import`s another, and the path grows to three round trips, because the browser cannot discover the imported file until the first one has downloaded.

## Worked example

Consider this page:

```html title="index.html"
<!doctype html>
<html>
<head>
  <link rel="stylesheet" href="/styles.css">           <!-- 40 KB -->
  <link rel="stylesheet" href="/print.css" media="print">
  <script src="/app.js"></script>                       <!-- 120 KB, sync -->
</head>
<body>
  <h1>Today's deals</h1>
  <img src="/hero.jpg" alt="Sale banner">
</body>
</html>
```

Trace it. The parser starts building the DOM and finds `styles.css` — download begins. `print.css` is downloaded at low priority and does not block, because its media query does not match a screen. Then the parser reaches `app.js` and stops. The script downloads, but it cannot run until `styles.css` has been parsed. Only after both have arrived and the script has run does the parser continue to `<body>`. The image does not block anything; it will paint whenever it arrives.

So the critical resources are the HTML, `styles.css` and `app.js` — three files, about 160 KB plus the HTML, in two round trips if the two downloads overlap. The user sees nothing until the slower of the two finishes and `app.js` has executed.

The fixes follow directly:

- Add `defer` to the script. It now downloads in parallel and runs after parsing, so it leaves the critical path entirely ([[b3-script-defer]]).
- Inline the small amount of CSS needed for the visible part of the page and load the rest without blocking ([[b3-critical-css]]).
- Keep `print.css` as it is — it was never on the path.

After those changes the only critical resource is the HTML itself, and the first paint can happen after one round trip.

## In real systems

Performance teams treat the CRP as a budget. Frameworks such as Next.js and Astro emit server-rendered HTML with stylesheets in `<head>` and scripts marked `defer` or `type="module"` (which is deferred by default), so that the browser can paint content before any JavaScript runs. Build tools such as Beasties (the maintained fork of Critters) inline critical CSS automatically. Content delivery networks reduce the round-trip time of each critical request.

In Chrome DevTools, the Performance panel shows *Parse HTML*, *Parse Stylesheet*, *Recalculate Style*, *Layout* and *Paint* as separate events on the main thread, and the Network panel flags render-blocking requests. Lighthouse reports a "render-blocking requests" insight listing exactly the files on the path. See [[b3-devtools-performance]].

## Trade-offs and alternatives

Every CRP optimisation moves work rather than removing it. Inlining CSS removes a round trip but makes every HTML response bigger and uncacheable for that CSS. Deferring scripts makes content appear sooner but means the page may be visible before it is interactive. Server-side rendering puts HTML on the path instead of JavaScript, at the cost of server work.

The opposite extreme — a client-rendered single-page app that ships an empty `<div id="root">` — has a very short path to a *blank* first paint, but meaningful content waits for JavaScript to download, parse, run and fetch data. That is why the useful target is not "first paint" but first *contentful* paint and largest contentful paint.

## Common mistakes

> [!MISTAKE] Believing CSS stops the HTML parser
> The parser keeps going while a stylesheet downloads. What stops is rendering, and any synchronous script after the stylesheet. The fix for "CSS is slowing down my DOM" is usually to make the script `defer`, not to move the CSS.

**Loading CSS with `@import`.** An `@import` inside a stylesheet is discovered only after the outer file has downloaded and been parsed, adding a full round trip. Use separate `<link>` tags so the preload scanner finds them all at once.

**Putting scripts in `<head>` without `defer`.** Each one halts parsing until it downloads and runs. Use `defer` or `type="module"` unless the script really must run before the body is parsed.

**Optimising images to fix a blank screen.** Images do not block first paint. If the screen is blank, look at stylesheets, synchronous scripts, web fonts hiding text, or client-side rendering.

**Assuming a hidden element is free.** `display: none` removes an element from layout and paint, but its DOM nodes still use memory, its images may still download, and its styles are still computed when it becomes visible.

## Interview perspective

**"Walk me through what happens between receiving HTML and seeing pixels."** Name the stages in order — DOM, CSSOM, render tree, layout, paint, composite — and then add the two facts interviewers listen for: CSS blocks rendering (because a later rule can change anything), and synchronous scripts block parsing and wait for preceding CSS.

**"Why is CSS render-blocking but images are not?"** Without the full CSS, the browser would paint the wrong layout and then have to repaint it visibly. An image's box can be laid out (especially with `width` and `height` set) and filled in later without changing the rest of the page.

**"How would you improve first paint on a slow page?"** Find the critical resources in DevTools, then reduce their count (defer scripts, mark non-matching stylesheets with `media`), their size (minify, inline only critical CSS), and the number of round trips (avoid `@import`, use `preload` for late-discovered files).

> [!INTERVIEW] Follow-up: what is the difference between the DOM and the render tree?
> The DOM contains every node from the HTML, including `<head>` and hidden elements; the render tree contains only what is drawn, plus pseudo-element boxes the DOM does not have. A good answer gives one example in each direction.

## Practice

1. For a page with `<link href="a.css">`, `<script src="b.js">` (no attributes) and `<img src="c.png">` in `<head>`, list the critical resources and explain which one waits for which.
2. Rewrite the `rules` array in the render-tree model so that the `.modal` paragraph appears but its div does not. Explain why that is impossible with `display: none` and which property you used instead.
3. A colleague says, "Moving our stylesheet to the end of `<body>` will make the page faster." Describe what the user would actually see.

```quiz
Q: A page has a stylesheet followed by a synchronous script in `<head>`. The stylesheet takes 800 ms to download. What happens to the HTML parser during that time?
- [ ] Nothing; CSS never affects parsing
- [x] It stops at the script, because the script must wait for the stylesheet before it can run
- [ ] It stops as soon as it sees the stylesheet link
- [ ] It skips the script and runs it later
> CSS does not block the parser directly, but a classic script may read computed styles, so it waits for preceding stylesheets. The parser, in turn, waits for the script. The first option ignores this chain; the third describes behaviour CSS does not have; the fourth is what `defer` would do.
```

```quiz
Q: Which of these elements is present in the render tree?
- [ ] A `<div>` with `display: none`
- [ ] A `<span>` inside a `display: none` parent that sets `display: inline`
- [x] A `<p>` with `visibility: hidden`
- [ ] A `<script>` element
> `visibility: hidden` still reserves space, so the element must be laid out and appears in the render tree. `display: none` removes the whole subtree, and a descendant cannot re-add itself. `<script>` is hidden by the user-agent stylesheet.
```

```quiz
Q: Why does the browser wait for the whole CSSOM rather than painting with the rules parsed so far?
- [ ] Parsing CSS is too slow to do incrementally
- [x] A later rule can change the style of any element, so a partial CSSOM would produce a wrong frame that must be repainted
- [ ] The DOM is not ready until CSS finishes
- [ ] GPUs cannot draw without a complete stylesheet
> CSS rules apply globally and later rules can override earlier ones, so painting early risks a Flash of Unstyled Content. The DOM can be rendered progressively; it is the CSSOM that must be complete.
```

## Quick revision {#quick-revision}

- CRP = HTML → DOM, CSS → CSSOM, DOM + CSSOM → render tree → layout → paint → composite.
- CSSOM: every rule from UA, user and author stylesheets; cascade + inheritance + defaults give computed styles (`getComputedStyle`).
- CSS is **render-blocking** (no paint until render-blocking sheets are parsed) and **script-blocking** (classic scripts wait for earlier sheets). It does not block the parser directly.
- Non-matching `media` stylesheets download at low priority and do not block.
- Render tree = only rendered boxes with computed styles; excludes `display: none` subtrees, `<head>`, `<script>`; includes `visibility: hidden`, `opacity: 0`, and `::before`/`::after`.
- Merge = walk DOM, match rules, cascade, skip `display: none` subtrees, create render objects.
- DOM can render progressively; CSSOM cannot.
- Measure with critical resources, critical bytes, critical path length (round trips). `@import` adds a round trip.
- Fixes: `defer`/`async`/`type="module"`, inline critical CSS, `media` attributes, avoid `@import`, preload late-discovered resources.

## Key takeaways {#key-takeaways}

- The critical rendering path is the minimum work before first paint; only some resources are on it.
- CSS is on the path because a partial stylesheet would produce a wrong frame; images are not.
- Synchronous scripts block parsing and wait for earlier CSS, which is how slow CSS delays the DOM.
- The render tree is the DOM filtered to what is drawn, plus generated boxes, with computed styles attached.
- Shortening the path means fewer critical files, fewer critical bytes and fewer round trips.
