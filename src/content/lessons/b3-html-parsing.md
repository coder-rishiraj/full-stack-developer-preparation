---
summary: HTML parsing is how the browser turns a stream of bytes into the DOM tree your JavaScript works with. You will learn how the tokenizer and tree builder cooperate, why a plain script tag can freeze that process, and how the preload scanner keeps the network busy while the parser waits.
difficulty: intermediate
minutes: 50
objectives:
  - Trace how bytes become characters, tokens and finally DOM nodes
  - Explain how the tree builder repairs malformed markup using the stack of open elements
  - Identify which resources block the parser and explain why the browser cannot skip them
  - Describe what the preload scanner finds, what it misses, and how to design pages that help it
  - Predict the DOM a browser builds from a small piece of invalid HTML
---

## Introduction

When you type a URL and press Enter, the server does not send a DOM. It sends **bytes**: a long stream of text that happens to contain angle brackets. Everything you later do with `document.querySelector`, every style rule that matches an element, every pixel painted on screen depends on the browser first converting that stream into a tree of objects. That conversion is **HTML parsing**.

Parsing sounds like a solved, boring problem, but three properties make HTML parsing unusual and worth understanding.

First, it is **incremental**. The browser does not wait for the whole file. It parses the first kilobytes as soon as they arrive, builds DOM nodes for them, and can even start downloading images and stylesheets mentioned near the top while the rest of the HTML is still on the network. This is why a server that flushes the `<head>` early makes pages feel faster.

Second, it is **error-tolerant**. A compiler rejects a program with a missing brace. An HTML parser never rejects a document. Missing end tags, wrongly nested tags, a `<div>` inside a `<table>` — every one of these has a precisely specified recovery in the HTML Living Standard, so all modern browsers produce the same DOM from the same broken markup.

Third, it can be **interrupted by JavaScript**. A classic `<script>` may call `document.write()` and inject more HTML into the very stream being parsed, so the parser must stop, run the script, and only then continue. That one historical decision explains a large part of web performance advice: `defer`, `async`, putting scripts at the end of `<body>`, and the existence of the preload scanner.

This lesson follows the bytes through the parser, then looks at the three nested ideas that matter most in practice: [[b3-tokenization|tokenization and tree construction]], [[b3-parser-blocking|parser-blocking resources]] and the [[b3-preload-scanner|preload scanner]].

## Before you start

- **The DOM tree** — what nodes, elements and parent/child relationships are. See [[b3-dom-tree-model]].
- **The rendering pipeline at a high level** — parsing feeds style, layout and paint. See [[b3-critical-rendering-path]].
- **The event loop** — scripts run as tasks on the main thread, one at a time. See [[b3-browser-event-loop]].

## The intuition

Picture an assembly line with two workers. The first worker, the **tokenizer**, reads characters one by one and cuts them into labelled pieces: "start tag `p` with attribute `class=intro`", "the text `Hi `", "end tag `p`". The second worker, the **tree builder**, receives those pieces in order and attaches each one to a growing tree. To know *where* to attach, the tree builder keeps a pile of elements that are currently open — the most recently opened one is on top, and new children go inside it.

A third person, the **preload scanner**, walks ahead of the line, glances at the raw text, and phones the warehouse ("we will need `app.css` and `hero.jpg`") before the workers reach those lines.

Now and then the line hits a `<script>` without `defer` or `async`. The workers must stop entirely, because the script is allowed to rewrite the material still on the belt. Only the scanner keeps going.

The analogy is accurate in one important way and wrong in another. It is accurate that tokenizing and tree building are interleaved — they do not run as two separate passes over the whole file. It is wrong if it suggests the two workers are independent: the tree builder sometimes tells the tokenizer to switch modes (inside `<script>` or `<textarea>`, for example, `<` stops meaning "tag"), so they are tightly coupled.

## From bytes to the DOM

The full path has four stages.

1. **Bytes to characters.** The browser decides the character encoding — from the `Content-Type` header's `charset`, a byte order mark, or a `<meta charset="utf-8">` in the first 1024 bytes — and decodes bytes into Unicode code points. If the meta tag appears too late, the browser may have to guess, and in the worst case re-parse. That is why `<meta charset>` belongs at the very top of `<head>`.
2. **Characters to tokens.** The tokenizer, a state machine, emits tokens: DOCTYPE, start tag, end tag, comment, character, end-of-file.
3. **Tokens to nodes.** The tree builder creates `Element`, `Text` and `Comment` nodes and inserts them into the `Document`.
4. **The DOM is ready for use.** Scripts can query it, CSS can be matched against it, and the render tree can be built from it together with the CSSOM (see [[b3-dom-cssom-merge]]).

```mermaid title="The parsing pipeline"
flowchart LR
  A["Network bytes"] --> B["Decoder (UTF-8)"]
  B --> C["Tokenizer"]
  C --> D["Tree builder"]
  D --> E["DOM"]
  D -- "classic script" --> F["Pause and run JS"]
  F --> C
  B -.-> G["Preload scanner"]
  G -.-> H["Early fetches"]
```

### The DOCTYPE and rendering modes

The first token in a well-formed page is `<!DOCTYPE html>`. It does not name a version of HTML; its only job is to put the document into **no-quirks mode** (standards mode). If it is missing or is an old, unusual DOCTYPE, the browser switches to **quirks mode**, which emulates bugs of late-1990s browsers — for example, in quirks mode the height of a table cell and how percentage heights resolve differ from the standard. You can check the mode with `document.compatMode`: `"CSS1Compat"` means standards mode, `"BackCompat"` means quirks mode. Always start pages with `<!DOCTYPE html>`.

## Tokenization & Tree Construction {#b3-tokenization}

**Tokenization** is the stage that reads a stream of characters and groups them into **tokens**, the meaningful units of HTML. **Tree construction** is the stage that consumes those tokens one at a time and builds DOM nodes from them. The HTML standard defines both stages as state machines in exact detail, which is why Chrome, Firefox and Safari agree on the DOM for any input, valid or not.

### The tokenizer is a state machine

The tokenizer is always in one of roughly eighty named **states**. It reads one character, decides what to do based on the current state, and possibly moves to another state. A simplified walk through `<p class="intro">Hi</p>` looks like this:

| Character(s) | State before | Action |
|---|---|---|
| `<` | Data | Switch to *tag open* |
| `p` | Tag open | Start a new start-tag token named `p`; switch to *tag name* |
| space | Tag name | Switch to *before attribute name* |
| `class` | Attribute name | Build attribute name `class` |
| `=` `"` | After name / before value | Switch to *attribute value (double-quoted)* |
| `intro` `"` | Attribute value | Store `intro`; switch to *after attribute value* |
| `>` | After attribute value | **Emit** the start-tag token; back to *data* |
| `Hi` | Data | Emit character tokens |
| `</p>` | Tag open → end tag open → tag name | **Emit** an end-tag token `p` |

Two details are worth knowing. Tag and attribute names are **lowercased** during tokenization, which is why `<DIV>` and `<div>` produce the same element. And the tokenizer's state can be changed from outside: when the tree builder inserts a `<script>`, `<style>`, `<textarea>` or `<title>` element, it switches the tokenizer into a special text state where `<b>` is plain text, not a tag. That is how `<script>if (a < b) {}</script>` survives — inside a script, only the matching `</script>` ends the content.

### The tree builder: insertion modes and the stack of open elements

The tree builder has its own state, called the **insertion mode**: *initial*, *before html*, *before head*, *in head*, *after head*, *in body*, *in table*, and so on. The same token means different things in different modes. A `<title>` in *in head* mode goes into `<head>`; text in *before head* mode makes the builder create a `<head>` and `<body>` implicitly.

The builder also maintains the **stack of open elements**. When it sees a start tag, it creates an element, appends it to the element on top of the stack, and pushes it. When it sees an end tag, it pops elements until it removes the matching one. Text is appended to whatever is on top.

This is why a page as short as the following still produces a full tree:

```html title="minimal.html"
<!DOCTYPE html>
<title>Tiny</title>
<p>Hello
```

The tree builder sees `<title>` in *before html* mode, so it creates `<html>`, then `<head>`, inserts the title, and when `<p>` arrives it implicitly closes `<head>` and opens `<body>`. At end-of-file it closes everything still open. The resulting DOM is `html > (head > title, body > p > "Hello")`.

### Error recovery is specified, not improvised

Every kind of broken markup has a defined outcome. Three rules come up often:

- **Implied end tags.** A `<p>` cannot contain block-level elements such as `<div>`, `<ul>` or another `<p>`. When one of those starts while a `<p>` is open, the builder closes the `<p>` first. So `<p>One<div>Two</div></p>` yields a `<p>` and a sibling `<div>` — and then the trailing `</p>`, which now has no open `<p>` to close, creates a new **empty** `<p></p>`. That surprises people who inspect the DOM in DevTools.
- **Misnested formatting.** `<b>1<i>2</b>3</i>` is repaired by the **adoption agency algorithm**, which tracks a list of active formatting elements (`b`, `i`, `a`, `em` and friends) and reopens them where needed. The result is `<b>1<i>2</i></b><i>3</i>`.
- **Foster parenting.** Text or a `<div>` placed directly inside `<table>` (outside any cell) is not allowed there. The builder moves it to just *before* the table. If your table content mysteriously appears above the table, this is why.

> [!NOTE] Why not just reject bad HTML?
> XHTML served as `application/xhtml+xml` did reject it — one unclosed tag and the user saw an error page. The web largely refused that model. The HTML5 parsing algorithm (first specified around 2008 and now part of the HTML Living Standard) wrote down what browsers were already doing, so that recovery became consistent instead of browser-specific.

### Worked example: a tiny tokenizer and tree builder

The real algorithm is far bigger, but a toy version makes the two stages concrete. This program tokenizes a string, then builds a tree with a stack of open elements, implementing two genuine rules from the standard: a `<div>` closes an open `<p>`, and a stray `</p>` creates an empty paragraph.

```js title="toy-parser.js"
// A deliberately tiny tokenizer: start tags, end tags and text only.
function tokenize(html) {
  const tokens = [];
  let i = 0;
  while (i < html.length) {
    if (html[i] === '<') {
      const close = html.indexOf('>', i);
      const raw = html.slice(i + 1, close);
      if (raw.startsWith('/')) {
        tokens.push({ type: 'EndTag', name: raw.slice(1).toLowerCase() });
      } else {
        const [name, ...rest] = raw.split(/\s+/);
        const attrs = Object.fromEntries(
          rest.filter(Boolean).map((a) => {
            const [k, v = ''] = a.split('=');
            return [k, v.replace(/"/g, '')];
          }),
        );
        tokens.push({ type: 'StartTag', name: name.toLowerCase(), attrs });
      }
      i = close + 1;
    } else {
      const next = html.indexOf('<', i);
      const end = next === -1 ? html.length : next;
      tokens.push({ type: 'Character', data: html.slice(i, end) });
      i = end;
    }
  }
  return tokens;
}

// Tree construction with a stack of open elements, plus one real rule:
// a <p> is closed automatically when a block element such as <div> starts.
function build(tokens) {
  const root = { name: '#document', children: [] };
  const stack = [root];
  const top = () => stack[stack.length - 1];
  for (const t of tokens) {
    if (t.type === 'StartTag') {
      if (t.name === 'div' && stack.some((n) => n.name === 'p')) {
        while (stack.pop().name !== 'p');
        console.log('  implied </p> before <div>');
      }
      const el = { name: t.name, children: [] };
      top().children.push(el);
      stack.push(el);
    } else if (t.type === 'EndTag') {
      const idx = stack.map((n) => n.name).lastIndexOf(t.name);
      if (idx > 0) stack.length = idx; // pop up to and including the match
      else if (t.name === 'p') {
        // The spec's rule: a stray </p> creates an empty <p> element.
        top().children.push({ name: 'p', children: [] });
        console.log('  stray </p> becomes an empty <p></p>');
      } else console.log(`  stray </${t.name}> ignored`);
    } else {
      top().children.push({ name: '#text', text: t.data });
    }
  }
  return root;
}

function print(node, depth = 0) {
  const label = node.name === '#text' ? JSON.stringify(node.text) : node.name;
  console.log('  '.repeat(depth) + label);
  for (const c of node.children ?? []) print(c, depth + 1);
}

const tokens = tokenize('<p class="intro">Hi <b>there</b><div>box</div></p>');
for (const t of tokens) console.log(JSON.stringify(t));
console.log('building:');
print(build(tokens));
```

```output
{"type":"StartTag","name":"p","attrs":{"class":"intro"}}
{"type":"Character","data":"Hi "}
{"type":"StartTag","name":"b","attrs":{}}
{"type":"Character","data":"there"}
{"type":"EndTag","name":"b"}
{"type":"StartTag","name":"div","attrs":{}}
{"type":"Character","data":"box"}
{"type":"EndTag","name":"div"}
{"type":"EndTag","name":"p"}
building:
  implied </p> before <div>
  stray </p> becomes an empty <p></p>
#document
  p
    "Hi "
    b
      "there"
  div
    "box"
  p
```

Read the output in two halves. The token list is flat: the tokenizer has no idea that `<div>` is illegal inside `<p>`; it only recognises shapes. The structure decisions all happen in `build`. When `<div>` arrives, the stack is `[#document, p]`, so the builder pops `p` before pushing `div` — that is the implied end tag. When the final `</p>` arrives the stack is `[#document]`, no `p` is open, and the standard says to insert an empty `<p>`. A real browser produces the same three siblings: `<p>Hi <b>there</b></p><div>box</div><p></p>`.

What the toy leaves out is just as instructive: it does not handle quoted attributes containing spaces, comments, character references such as `&amp;`, raw-text elements like `<script>`, or the dozens of insertion modes. Never parse HTML with hand-written code like this in production; use `DOMParser` in the browser or a spec-compliant library on the server.

### Incremental parsing and `innerHTML`

Because tokens are consumed as they are produced, the DOM grows while the network is still delivering bytes. A script near the top of `<body>` that runs `document.querySelectorAll('p')` sees only the paragraphs parsed so far, not the ones further down the file.

The same parser runs in other places too. Assigning `element.innerHTML = '<td>x</td>'` invokes the **fragment parsing algorithm** with the element as context, so the result depends on where it is used: inside a `<tr>` you get a cell, inside a `<div>` the `<td>` tags are dropped and only the text remains. Scripts inserted through `innerHTML` do not run. Treat `innerHTML` with untrusted strings as a security risk (see [[b3-innerhtml-outerhtml]]).

## Parser-Blocking Resources {#b3-parser-blocking}

A **parser-blocking resource** is one that makes the HTML parser stop building the DOM until the resource has been fetched and handled. In today's browsers there is essentially one kind: a **classic script** — a `<script>` without `async`, `defer` or `type="module"` — that the parser itself encounters in the markup. Understanding why that script must block, and what it in turn waits for, explains most "why is my page blank for two seconds" problems.

### Why a classic script stops the parser

When the tree builder reaches `<script src="app.js"></script>`, the standard requires it to fetch the script, execute it, and only then resume tokenizing. The reason is `document.write()`. A classic script may call it to inject markup into the input stream at the current position:

```html title="write.html"
<p>Before</p>
<script>
  document.write('<p>Written by script</p>');
</script>
<p>After</p>
```

The DOM ends up with three paragraphs in the order Before, Written by script, After. The parser could only produce that order by stopping at the script, running it, feeding the written text into the tokenizer, and then continuing. Since the browser cannot know in advance whether a script will call `document.write`, it must assume any classic script might.

A second, more ordinary reason: a script near the top of the page might read the DOM, and authors expect it to see exactly the elements above it and nothing below. Running it later would break that expectation.

For an external classic script, the block lasts for the **whole network round trip plus the execution time**. On a slow mobile connection, one 200 ms download in `<head>` delays every pixel of the page by at least 200 ms, because nothing below the script — including the visible content — has been parsed yet.

### CSS blocks scripts, so CSS can block the parser too

Stylesheets are not parser-blocking on their own. The parser happily continues past `<link rel="stylesheet">`. But a script may ask for computed styles, for example `getComputedStyle(el).color` or `el.offsetWidth`. If the stylesheet above it had not loaded yet, the script would read wrong values. So browsers delay **executing** a classic script until the stylesheets that appear before it in the document have loaded. The HTML standard models this as a "style sheet that is blocking scripts".

The chain is therefore:

```mermaid title="How CSS ends up blocking the parser"
flowchart LR
  A["link rel=stylesheet (slow)"] -- "blocks execution of" --> B["classic script below it"]
  B -- "blocks" --> C["HTML parser"]
  C -- "delays" --> D["DOM for the rest of the page"]
```

A slow stylesheet followed by a tiny inline script stalls parsing for as long as the stylesheet takes. Moving inline scripts above stylesheets, or making them not depend on styles, avoids this. The details of how CSS blocks rendering are in [[b3-render-blocking-css]].

### What does *not* block the parser

| Resource | Blocks parsing? | Why |
|---|---|---|
| Classic `<script src>` (no attributes) | Yes | May call `document.write`; must run in document order |
| Inline classic `<script>` | Yes, while it runs (and while preceding CSS loads) | Same reasons, but no download |
| `<script defer>` / `type="module"` | No | Runs after parsing finishes |
| `<script async>` | Not during download; it pauses the parser briefly when it executes | Runs as soon as downloaded |
| `<link rel="stylesheet">` | No (but blocks rendering and later scripts) | Parser can continue; painting waits |
| `<img>`, `<video>`, fonts | No | Fetched in parallel; layout updates when they arrive |
| Script inserted with `document.createElement('script')` | No | Dynamically inserted scripts behave as `async` by default |

Script attributes are covered in detail in [[b3-script-loading]].

### `document.write` today

Chromium-based browsers intervene against `document.write` in one specific case: on a 2G-like connection, a parser-blocking **cross-origin** script injected through `document.write` in the top-level document may not be fetched at all (Chrome shipped this intervention in version 55, 2016). More generally, `document.write` called after the document has finished loading implicitly calls `document.open()` and wipes the page. Treat it as legacy: never use it in new code, and be wary of third-party tags that still do.

### Measuring parser blocking

The DevTools Performance panel shows "Parse HTML" tasks on the main thread; gaps between them where the network track shows a script download are parser-blocking waits. Lighthouse reports blocking scripts under "Eliminate render-blocking resources". Neither of those was run for this lesson; the descriptions follow the tools' documentation.

## Preload Scanner / Speculative Parsing {#b3-preload-scanner}

The **preload scanner** (also called the speculative parser or look-ahead parser) is a second, lightweight parser that reads the raw HTML *ahead* of the main parser and starts fetching the resources it finds, even while the main parser is stopped at a blocking script. It does not build a DOM and it does not run scripts. Its only output is network requests.

### The problem it solves

Imagine a `<head>` with three classic scripts, one after another. Without a preload scanner, the browser would download the first, run it, only then discover the second, download it, run it, and so on. Three serial round trips. Meanwhile the hero image in the `<body>` would not even be requested until all scripts finished.

With a preload scanner, as soon as the main parser blocks on the first script, the scanner tokenizes the rest of the received HTML, finds `second.js`, `third.js`, `styles.css` and `hero.jpg`, and requests them all. The downloads overlap. The main parser still *executes* the scripts in order, but by the time it gets to each one, the bytes are often already there.

```mermaid title="Without and with the preload scanner"
sequenceDiagram
  participant P as Main parser
  participant S as Preload scanner
  participant N as Network
  P->>N: request a.js (blocks)
  S->>N: request b.js
  S->>N: request style.css
  S->>N: request hero.jpg
  N-->>P: a.js arrives, runs
  P->>P: reaches b.js, already downloaded
```

Browsers have shipped preload scanners since around 2008 (Internet Explorer 8, then WebKit and Gecko). It is one of the largest single performance optimisations in the browser, and you get it for free — as long as your page does not hide its resources.

### What the scanner finds

It recognises URLs in markup it can see without running code: `<script src>`, `<link rel="stylesheet">`, `<link rel="preload">` and `rel="modulepreload"`, `<img src>` and `srcset`, `<picture><source srcset>`, `<video poster>`, and similar attributes. Implementations differ in the details; the list above is the common core.

### What it cannot find

The scanner cannot see resources that only exist after code runs or after styles are computed:

- **Script-injected resources.** A loader that does `const s = document.createElement('script'); s.src = '/app.js'` is invisible until that code executes.
- **CSS-referenced resources.** `background-image: url(hero.jpg)`, web fonts declared in `@font-face`, and stylesheets pulled in by `@import` are discovered only after the CSS is downloaded and parsed — and fonts often only after layout decides text needs them.
- **Client-rendered markup.** In a single-page app whose HTML is `<div id="root"></div>`, every image is created by JavaScript, so the scanner has nothing to find.
- **Lazy-loading patterns using `data-src`.** Libraries that keep the real URL in `data-src` and copy it to `src` later hide the URL from the scanner. That is the point for below-the-fold images, and a mistake for the main hero image.

Native `loading="lazy"` is different: the scanner sees the URL, but the browser deliberately postpones the request until layout shows the image is near the viewport. So a lazy-loaded hero image is still late, because the browser waits for layout. Never lazy-load the largest above-the-fold image; it directly hurts [[b3-lcp|Largest Contentful Paint]].

### Helping the scanner

When an important resource is hidden, declare it in the HTML:

```html title="head.html"
<!-- Found by the scanner even though only CSS references it -->
<link rel="preload" href="/fonts/inter.woff2" as="font" type="font/woff2" crossorigin>
<!-- The hero image is set as a CSS background in this design -->
<link rel="preload" href="/img/hero.avif" as="image" fetchpriority="high">
```

`rel="preload"` tells the browser "fetch this now, I will use it soon"; the `as` attribute sets the right priority and request type, and fonts require `crossorigin` even on the same origin because fonts are always fetched in CORS mode. Use it sparingly: each preload competes for bandwidth with resources the scanner would have found anyway. More in [[b3-preload]] and [[b3-resource-priority]].

### Speculation can be wasted

Speculative work can go wrong. If a blocking script calls `document.write('<!--')`, the rest of the markup becomes a comment and anything the scanner fetched from it was unnecessary. Browsers accept that occasional waste because it is rare and the usual gain is large. Also, the scanner only sees HTML that has **arrived**; if the server sends the whole document after a slow database query, there is nothing to scan early. Streaming the `<head>` first (an "early flush") gives both parsers a head start.

## In real systems

Server-rendered pages (Rails, Django, Next.js server components) benefit most from parsing knowledge, because their content is in the HTML and the scanner can see it. Common production practice is: `<meta charset>` first, then critical CSS (inline or a single small file), then `defer` or module scripts, with images in plain `<img src>` markup and an explicit `fetchpriority="high"` on the hero image.

Single-page apps pay for the opposite: an empty `<div id="root">` means the parser finishes in milliseconds but nothing useful exists until the JavaScript bundle downloads, parses and renders. Server-side rendering and streaming exist largely to give the HTML parser real content again.

Third-party tags (ads, analytics, A/B testing) are the most frequent source of parser blocking in the wild. A synchronous A/B test script in `<head>` is sometimes deliberate — it avoids showing the original version before the variant — but its cost is paid by every visitor.

## Trade-offs and alternatives

Incremental, error-tolerant parsing makes pages appear fast and robust, at the cost of a very complex specification. The ability of scripts to block parsing preserves backward compatibility and simple mental models ("the script sees everything above it"), at the cost of performance; `defer` and modules are the modern opt-out. The preload scanner recovers much of that cost but only for statically declared resources, so architecture choices (server rendering vs client rendering, CSS backgrounds vs `<img>`) decide how much it can help.

## Common mistakes

> [!MISTAKE] Expecting the DOM to match the source
> Writing `<p><div>…</div></p>` and then styling `p > div`. The parser closed the `<p>` before the `<div>`, so the selector matches nothing. Inspect the live DOM in DevTools, not the page source, and nest only what HTML content models allow.

- **Querying elements that have not been parsed yet.** A script in `<head>` that runs `document.getElementById('app')` gets `null`. Use `defer`, a module script, or wait for [[b3-domcontentloaded]].
- **Putting a small inline script after a large stylesheet.** The script waits for the stylesheet, and the parser waits for the script. Put inline scripts before `<link rel="stylesheet">` when they do not need styles.
- **Hiding the hero image from the scanner.** CSS backgrounds, `data-src` lazy loading and JavaScript-rendered images all delay the most important request. Use a real `<img>` or a `preload`.
- **Placing `<meta charset>` late.** If it is not within the first 1024 bytes, the browser may decode with the wrong encoding first.

## Interview perspective

**"What happens between receiving HTML and seeing the page?"** Good answers name the stages — decoding, tokenizing, tree construction, CSSOM, render tree, layout, paint — and point out that parsing is incremental and can be blocked by classic scripts. Linking to [[b3-critical-rendering-path]] shows the bigger picture.

**"Why do scripts block parsing and how do you avoid it?"** Mention `document.write` and in-order DOM visibility as the reason, then `defer`, `async`, modules, and placing scripts at the end of `<body>` as remedies, with their ordering differences.

**"What is the preload scanner?"** Explain that it is a secondary tokenizer that fetches resources ahead of a blocked main parser, and — the follow-up interviewers like — what it cannot see: CSS backgrounds, fonts, injected scripts, client-rendered content.

**"What DOM does `<b>1<i>2</b>3</i>` produce?"** `<b>1<i>2</i></b><i>3</i>`. Saying "the adoption agency algorithm reopens the formatting element" shows you know recovery is specified.

## Practice

1. Predict the DOM for `<table><tr><td>a</td></tr>oops</table>`. Then check your answer with `new DOMParser().parseFromString(html, 'text/html')` in a browser console. (Hint: foster parenting.)
2. Extend the toy parser so `<ul>` and `<p>` start tags also close an open `<p>`.
3. Take a page you know, list every resource it loads, and mark which ones the preload scanner can discover from the HTML.

```quiz
Q: A page has `<link rel="stylesheet" href="big.css">` followed by an inline `<script>console.log(1)</script>`. `big.css` takes 800 ms. What happens to parsing of the content below the script?
- [ ] Nothing; stylesheets never affect the parser
- [x] It waits roughly 800 ms, because the script cannot execute until the earlier stylesheet loads, and the parser waits for the script
- [ ] The script runs immediately and parsing continues; only painting waits
- [ ] The browser skips the script and runs it after DOMContentLoaded
> Classic scripts wait for stylesheets that come before them, because they might read computed styles. The parser in turn waits for the classic script. So a stylesheet that is not parser-blocking on its own blocks the parser indirectly. The third option describes the case with no script in between.
```

```quiz
Q: Which resource can the preload scanner discover?
- [ ] An image set with `background-image` in an external stylesheet
- [ ] A script added with `document.createElement('script')`
- [x] An `<img srcset="…">` further down the HTML
- [ ] A font declared in `@font-face`
> The scanner reads raw markup only. `srcset` on an `<img>` is markup. The other three exist only inside CSS or after script execution, so they are found later, which is why `rel="preload"` exists.
```

```quiz
Q: What DOM results from `<p>One<div>Two</div></p>`?
- [ ] A `<p>` containing a `<div>`
- [ ] A `<p>` and a `<div>`, with the final `</p>` ignored
- [x] A `<p>`, a sibling `<div>`, and a third, empty `<p>`
- [ ] A parse error and an empty body
> `<div>` implicitly closes the open `<p>`. The trailing `</p>` then finds no open paragraph, and the standard says to create an empty `<p>` for it. Ignoring it is a reasonable guess, but not what the specification requires.
```

## Quick revision {#quick-revision}

- Pipeline: bytes → decode (charset) → tokenizer (state machine) → tree builder (insertion modes + stack of open elements) → DOM.
- Parsing is incremental: the DOM grows as bytes arrive; scripts see only what is above them.
- Error recovery is fully specified: implied end tags, adoption agency for misnested formatting, foster parenting for table junk. Stray `</p>` creates an empty `<p>`.
- `<!DOCTYPE html>` → no-quirks mode; check `document.compatMode`.
- Classic scripts (no `async`/`defer`/`module`) block the parser for download + execution, because of `document.write` and in-order semantics.
- Stylesheets block execution of later classic scripts, so they indirectly block the parser.
- The preload scanner reads ahead and fetches `src`/`href`/`srcset` URLs while the parser is blocked; it misses CSS-referenced, script-injected and client-rendered resources.
- Help it with real `<img>` tags, `rel="preload"`, and early-flushed `<head>`.

## Key takeaways {#key-takeaways}

- HTML parsing turns a byte stream into the DOM incrementally, through a tokenizer and a tree builder that are both precisely specified.
- Browsers never reject HTML; they repair it the same way, so the live DOM can differ from your source.
- Classic scripts block parsing, and stylesheets before them extend that block; `defer`, `async` and modules remove it.
- The preload scanner hides much of the cost of blocking by fetching ahead, but only for resources visible in the markup.
- Page architecture — server-rendered markup, real image tags, few blocking scripts — decides how well the parser and scanner can work.
