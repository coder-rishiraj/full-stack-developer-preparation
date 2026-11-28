---
summary: The Sources panel is where you stop running JavaScript, look at its state and walk through it one line at a time. You will learn the panel's layout, every kind of breakpoint and when to use each, how stepping and scopes work, and how source maps let you debug the code you wrote instead of the code the browser runs.
difficulty: intermediate
minutes: 55
objectives:
  - Navigate the Sources panel and explain what each pane (navigator, editor, debugger sidebar) shows
  - Choose between line, conditional, logpoint, DOM, fetch/XHR, event-listener and exception breakpoints for a given bug
  - Step through code and use the Scope, Watch and Call Stack panes to explain why a value is wrong
  - Explain how a source map connects bundled code to original files, and debug a map that fails to load
  - Use the ignore list, local overrides and workspaces to keep a debugging session focused
---

## Introduction

Most beginners debug JavaScript with `console.log`. That works until it does not: you add a log, reload, see a value you did not expect, add three more logs, reload again, and twenty minutes later the file is full of prints and you still do not know *when* the value changed. The problem is that a log shows one value at one moment that you had to guess in advance.

A **debugger** removes the guessing. You tell the browser "stop here", and when execution reaches that line the whole program freezes. You can now read every variable in every enclosing function, see which chain of calls led to this line, evaluate expressions against the paused state, and then move forward one statement at a time, watching values change. In Chrome and other Chromium browsers (Edge, Brave, Opera), the debugger lives in the **Sources panel** of DevTools. Firefox has the same features in its Debugger panel and Safari in its Sources tab; the names differ slightly, the ideas do not.

This lesson teaches the Sources panel as it is in current Chrome (2025–2026 releases). Menu wording moves between versions, so if a label is slightly different in your browser, look for the same idea nearby.

## Before you start

- **The DevTools layout** — how to open DevTools and switch panels. See [[b3-devtools-overview]].
- **The Console** — you will evaluate expressions while paused. See [[b3-devtools-console]].
- **The event loop** — a breakpoint pauses the current task; nothing else on the main thread runs until you resume. See [[b3-browser-event-loop]].
- **Closures and scope** — the Scope pane shows closure variables directly. See [[b1-closures]].

## The intuition

Think of your program as a film. `console.log` is like asking someone to describe one frame they picked before the film started. A debugger is the pause button plus frame-by-frame controls: you stop at the moment that matters, look at everything on screen, and advance one frame at a time. A **breakpoint** is a bookmark that says "pause the film when it reaches this point".

The analogy stops working in one way that matters: pausing a page is not invisible to the page. Timers keep counting in real time, network responses keep arriving and queue up, and code that measures time (animations, timeouts, rate limiters) can behave differently after a long pause. Debugging changes timing; keep that in mind when a bug "disappears" under the debugger.

## The Sources panel layout

Open DevTools (`F12`, or `Cmd+Option+I` on macOS / `Ctrl+Shift+I` elsewhere) and choose **Sources**. The panel has three areas.

The **navigator** on the left lists files. Its tabs include **Page** (every resource the page loaded, grouped by origin and frame), **Workspace** (a local folder you connected, covered below), **Overrides** (local copies of network files), **Content scripts** (code injected by extensions) and **Snippets** (small scripts you save in DevTools and run on any page). Press `Cmd+P` / `Ctrl+P` to open any file by name, which is faster than browsing the tree.

The **editor** in the middle shows the selected file. Minified files can be expanded with the **pretty print** button (`{}`), which reformats them with line breaks so you can set breakpoints on individual statements. Clicking a line number sets a breakpoint there. While paused, the editor shows **inline values** — the current value of variables next to the lines that use them.

The **debugger sidebar** on the right holds the controls and the panes you read while paused: **Breakpoints**, **Scope**, **Call Stack**, **Watch**, and sections for XHR/fetch, DOM, global listener, event listener and CSP violation breakpoints.

## Breakpoints & Conditional Breakpoints {#b3-devtools-breakpoints}

A **breakpoint** is an instruction to the browser's JavaScript engine: when execution reaches this place, or when this event happens, pause before going further. While paused, the page is frozen in that exact state, and DevTools lets you inspect it. Breakpoints are the main reason to use a debugger instead of logging, and choosing the right kind saves most of the time a debugging session takes.

### Line-of-code breakpoints

Click a line number in the Sources editor and a blue marker appears. The next time that line is about to run, execution pauses *before* it runs. If a line contains several expressions (common in minified or chained code), DevTools shows small inline markers on the line so you can pause at a specific call, such as the second `.then()` in a chain.

You can also write `debugger;` in your source. When DevTools is open, that statement acts like a breakpoint; when DevTools is closed, it does nothing. It is useful when the code is generated or hard to find in the navigator, but it must never ship to production, because anyone who opens DevTools on your site would be paused there.

### Conditional breakpoints

A plain breakpoint inside a loop that runs 10,000 times is useless: you would press resume 9,999 times. A **conditional breakpoint** pauses only when an expression you give it is truthy. Right-click a line number, choose **Add conditional breakpoint**, and type an expression. The expression runs in the scope of that line, so it can use any local variable.

Here is a realistic bug. A cart total comes out as `NaN` and you do not know which item causes it.

```js title="cart.js"
function cartTotal(items) {
  let total = 0;
  for (const item of items) {
    // A conditional breakpoint here with `Number.isNaN(item.price * item.qty)`
    // pauses only on the bad item instead of on every iteration.
    total += item.price * item.qty;
  }
  return total;
}

const items = [
  { sku: 'A1', price: 12.5, qty: 2 },
  { sku: 'B7', price: 4, qty: 3 },
  { sku: 'C3', price: 9.99, quantity: 1 }, // wrong key from an old API
];
console.log(cartTotal(items));
console.log(items.filter(i => Number.isNaN(i.price * i.qty)).map(i => i.sku));
```

```output
NaN
[ 'C3' ]
```

With the condition `Number.isNaN(item.price * item.qty)` on the `total +=` line, the debugger stays silent for `A1` and `B7` and pauses on `C3`. Hovering `item` shows `{sku: 'C3', price: 9.99, quantity: 1}`, and the cause is visible at once: the field is called `quantity`, so `item.qty` is `undefined`, and `9.99 * undefined` is `NaN`. Once one `NaN` enters `total`, every later addition is `NaN` too, which is why the final total hides which item was at fault. The last line of the program does in code what the condition does in the debugger.

Conditions are also handy for pausing on the *n*th call (`i === 500`), on a particular user (`user.id === 'u_42'`) or on a state you suspect (`list.length === 0`). Keep them free of side effects: a condition that changes state (`count++ > 3`) runs every time the line is reached and changes the program you are trying to observe.

### Logpoints

A **logpoint** is a breakpoint that logs instead of pausing. Right-click a line number, choose **Add logpoint**, and type an expression such as `'item', item.sku, total`. Every time the line runs, the values appear in the Console, and the page never stops. Logpoints give you `console.log` without editing the source, rebuilding, or risking a stray log reaching production. They are the right tool when pausing would change the bug, for example in code that runs during an animation or a drag.

### Breakpoints that are not on a line

Sometimes you know *what* happens but not *where* the code is. DevTools can pause on the event instead:

| Breakpoint type | Where to set it | Use it when |
|---|---|---|
| DOM change | Elements panel, right-click a node, **Break on** subtree modifications, attribute modifications or node removal | Something changes or removes an element and you cannot find the code that does it |
| XHR/fetch | Sources sidebar, **XHR/fetch Breakpoints**, enter part of a URL | You want the code that sends a particular request |
| Event listener | Sources sidebar, **Event Listener Breakpoints**, tick a category such as `click` or `keydown` | You want the handler that runs for an event |
| Exception | Sources sidebar, **Pause on uncaught exceptions** / **Pause on caught exceptions** | An error is swallowed or reported far from where it was thrown |
| Function | Console: `debug(fnName)`; remove with `undebug(fnName)` | You have a reference to a function and want to pause whenever it is called |
| CSP violation | Sources sidebar, **CSP Violation Breakpoints** | A Content Security Policy blocks something and you want to see the code that triggered it |

**Pause on caught exceptions** deserves a special mention. Many bugs are an error caught by a `try/catch` (or a promise `.catch`) that logs a vague message or nothing. With this option on, the debugger stops at the `throw`, with the original stack, before the catch swallows it. It also stops on every caught exception in libraries, so combine it with the ignore list described below.

### Managing breakpoints

The **Breakpoints** pane lists every breakpoint with a checkbox. Unchecking disables without deleting, which is useful when you want to return to a breakpoint later. The **Deactivate breakpoints** button (`Cmd+F8` / `Ctrl+F8`) turns them all off at once without losing them. Breakpoints persist across reloads, keyed by file URL and line, so if a rebuild moves code to a different line, a breakpoint can end up on the wrong statement; source maps (below) reduce but do not remove this problem.

## Stepping through code

When execution pauses, a banner says **Paused in debugger** and the sidebar controls become active. The controls, with their default Chrome shortcuts:

| Control | Shortcut | What it does |
|---|---|---|
| Resume | `F8` | Run until the next breakpoint |
| Step over | `F10` | Run the current line, including any functions it calls, and pause on the next line |
| Step into | `F11` | If the current line calls a function, pause on that function's first line |
| Step out | `Shift+F11` | Run the rest of the current function and pause in its caller |
| Step | `F9` | Move to the next statement, entering function calls (also follows async code) |

The usual rhythm is: pause near the bug, **step over** lines whose internals you trust, **step into** the call you suspect, and **step out** as soon as you realise you are in the wrong function. While paused, right-clicking a line number and choosing **Continue to here** runs until that line without leaving a permanent breakpoint.

Step into also follows asynchronous code. If you step into a `setTimeout` callback registration or an `await`, Chrome can carry you to where the callback or the continuation actually runs, even though that happens in a later task.

## Reading paused state

### Scope

The **Scope** pane shows every variable visible at the paused line, grouped by where it lives: **Local** (the current function's parameters and variables), **Closure** (variables captured from enclosing functions, labelled with the function name), **Script** or **Module** (top-level `let`/`const` in the file) and **Global** (`window`). This is the most direct view of closures you will find anywhere: a stale-closure bug shows up as a Closure entry holding an old value. See [[b1-stale-closures]].

You can double-click a value in Scope and edit it, then resume. This is a quick way to test a hypothesis ("if this flag were true, would the rest work?") without changing code.

### Call Stack

The **Call Stack** pane lists the functions that are currently running, innermost first. Clicking a frame moves the editor and the Scope pane to that frame, so you can see the arguments the caller passed. Chrome joins asynchronous stacks: below an `async` boundary the pane shows the code that scheduled the work (for example the `setTimeout` or the `await`), so you can trace a callback back to its origin. Right-clicking a frame offers **Restart frame**, which re-runs that function from its start with the current state, useful after you edited a variable.

### Watch and the Console

The **Watch** pane holds expressions you want re-evaluated at every pause, such as `items.length` or `state.user?.id`. The **Console** also runs in the paused context: type any expression and it is evaluated with the current frame's variables, which makes it the place for one-off questions. Hovering a variable in the editor shows its value in a popup.

## The ignore list

When you step into a function, you often land inside a framework or a library: React's scheduler, a router, a polyfill. That code is almost never the bug. The **ignore list** (previously called *blackboxing*) tells DevTools to skip such scripts. Ignored scripts are hidden from the call stack (collapsed into a single entry you can expand), stepping goes straight through them, and exceptions thrown inside them do not trigger "pause on caught exceptions".

Right-click a file in the editor or a frame in the call stack and choose **Add script to ignore list**, or add a regular expression such as `/node_modules/` in DevTools **Settings → Ignore list**. Recent Chrome versions also honour an `ignoreList` field in source maps (originally `x_google_ignoreList`), which bundlers such as Vite and webpack use to mark third-party files, so with modern tooling much of this happens automatically.

## Source Maps in DevTools {#b3-devtools-source-maps}

A **source map** is a JSON file that tells DevTools how each position in the code the browser actually runs corresponds to a position in the files you wrote. Production JavaScript is rarely the code you wrote: TypeScript is compiled to JavaScript, JSX becomes function calls, modules are bundled into a few files, and a minifier renames `calculateShippingCost` to `e` and removes all whitespace. A stack trace like `TypeError at app.3f9a.js:1:48213` is nearly useless. With a source map, DevTools shows `Checkout.tsx`, lets you set breakpoints in it, shows original variable names in Scope, and reports errors at the original line.

### How DevTools finds the map

The build tool writes the map next to the bundle and adds a comment as the last line of the bundle:

```js title="app.3f9a.js (last line)"
//# sourceMappingURL=app.3f9a.js.map
```

The server can send an HTTP header `SourceMap: /maps/app.3f9a.js.map` instead (older tools use `X-SourceMap`). When DevTools is open, it fetches the map, and the original files appear in the navigator, typically under a folder named after the bundler's source root, such as `webpack://` or the project folder for Vite. The browser does not fetch maps when DevTools is closed, so maps cost real users nothing even if you publish them.

### What is inside a map

A map (format version 3, standardised by Ecma as ECMA-426 in 2024) looks like this:

```json title="app.3f9a.js.map"
{
  "version": 3,
  "file": "app.3f9a.js",
  "sources": ["src/cart.ts", "src/main.ts"],
  "sourcesContent": ["export function cartTotal(...", "import { cartTotal } ..."],
  "names": ["cartTotal", "items", "total"],
  "mappings": "AAAA,SAASA;AACA,..."
}
```

`sources` lists the original files and `sourcesContent` optionally embeds their full text, so DevTools can show them without fetching anything else. `names` holds original identifiers. `mappings` is the compact core: generated lines are separated by `;`, positions within a line by `,`, and each position (a **segment**) is a few numbers encoded in **Base64 VLQ** (variable-length quantity). A segment has 1, 4 or 5 numbers: generated column, then source file index, original line, original column, and optionally a `names` index. To keep the file small, each number is stored as the *difference* from the previous segment's value, not as an absolute value.

The decoder below shows exactly how DevTools turns that string into positions. Each Base64 character holds 6 bits: 5 bits of data and a continuation bit saying whether more characters follow. The lowest data bit of the finished number is its sign.

```js title="decode-mappings.js"
const B64 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';

function decodeVlq(segment) {
  const values = [];
  let value = 0;
  let shift = 0;
  for (const ch of segment) {
    const digit = B64.indexOf(ch);
    value += (digit & 31) << shift;      // low 5 bits carry data
    if (digit & 32) { shift += 5; continue; } // bit 6 = "more digits follow"
    const negative = value & 1;          // lowest bit is the sign
    values.push(negative ? -(value >>> 1) : value >>> 1);
    value = 0;
    shift = 0;
  }
  return values;
}

function decodeMappings(mappings) {
  let src = 0, line = 0, col = 0, name = 0;   // carried across lines
  return mappings.split(';').map((group, genLine) => {
    let genCol = 0;                             // resets on each generated line
    return group.split(',').filter(Boolean).map(seg => {
      const v = decodeVlq(seg);
      genCol += v[0];
      const out = { genLine, genCol };
      if (v.length >= 4) {
        src += v[1]; line += v[2]; col += v[3];
        Object.assign(out, { src, line, col });
      }
      if (v.length === 5) { name += v[4]; out.name = name; }
      return out;
    });
  });
}

console.log(decodeVlq('AAAA'), decodeVlq('SAASA'), decodeVlq('D'), decodeVlq('gB'));
for (const seg of decodeMappings('AAAA,SAASA,IAAI;AACA').flat()) console.log(seg);
```

```output
[ 0, 0, 0, 0 ] [ 9, 0, 0, 9, 0 ] [ -1 ] [ 16 ]
{ genLine: 0, genCol: 0, src: 0, line: 0, col: 0 }
{ genLine: 0, genCol: 9, src: 0, line: 0, col: 9, name: 0 }
{ genLine: 0, genCol: 13, src: 0, line: 0, col: 13 }
{ genLine: 1, genCol: 0, src: 0, line: 1, col: 13 }
```

Read the output line by line. `AAAA` is four zeros: generated column 0 maps to file 0, line 0, column 0 (all zero-based). `SAASA` adds 9 to the generated and original columns and points at `names[0]`, meaning "the identifier at generated column 9 was originally called `cartTotal`". `IAAI` adds 4 more. After the `;`, the generated column resets to 0, but the original line and column carry over from the previous segment, which is why `AACA` (line +1, column +0) lands on original line 1, column 13. `D` decodes to −1 and `gB` shows a two-character number (16) using the continuation bit. Every time you set a breakpoint in `cart.ts`, DevTools performs this lookup in reverse to find the generated position where the engine should actually pause.

### Generating maps

Every mainstream tool can emit maps: `tsc` with `"sourceMap": true`, Vite with `build.sourcemap`, webpack with the `devtool` option, esbuild with `--sourcemap`. The main choices are about *where* the map goes and *what* it contains:

| Choice | What it means | Typical use |
|---|---|---|
| External map + comment | Separate `.map` file, bundle references it | Development, open-source sites |
| Inline map | Map embedded as a `data:` URL in the bundle | Quick development builds; bloats files, avoid in production |
| Hidden map (webpack `hidden-source-map`, Vite `sourcemap: 'hidden'`) | Map generated but no comment added | Upload to an error tracker such as Sentry without publishing it |
| No sources content (webpack `nosources-source-map`) | Map has positions but not file text | Readable stack traces without exposing source |

For TypeScript specifics, see [[b2-source-maps-ts]]; the JavaScript side of the same idea is covered in [[b1-source-maps]].

### When maps do not work

The most common failures and how to spot them:

- **The map 404s.** DevTools shows a warning in the Console ("DevTools failed to load source map"). Check the URL in the `sourceMappingURL` comment against what the server actually serves; a relative path is resolved against the *bundle's* URL.
- **The map is stale.** The bundle was rebuilt but an old map was cached, so breakpoints land on the wrong lines. Content-hashed file names (`app.3f9a.js`) prevent this.
- **The server requires authentication.** DevTools may fetch the map without the same cookies as the page; hosting maps behind a VPN or giving DevTools access to a private map server avoids publishing them.
- **Variables show as `undefined` or minified names.** Minifiers inline and remove variables; the map describes positions, and DevTools can only restore names the map lists. Debug with a development build when this gets in the way.

If you need to attach a map by hand, right-click in the editor of the generated file and choose **Add source map…**, then enter its URL.

> [!WARNING] Public maps publish your source
> If `sourcesContent` is included and the map is reachable, anyone can read your original code, comments included. That is often acceptable for a frontend (the minified code is public anyway), but never put secrets in frontend code in the first place, and choose hidden maps if your organisation treats source as confidential.

## Editing and persisting changes

DevTools can change the code that runs, which is useful for testing a fix before rebuilding.

**Live editing**: edit a JavaScript file in the Sources editor and save (`Cmd+S` / `Ctrl+S`). Chrome replaces the function in the running page. Functions already on the stack keep their old version until they are called again, and the change is lost on reload.

**Local overrides**: in the **Overrides** tab, choose a local folder and allow access. Then any network file you edit (JavaScript, CSS, HTML, even response headers and JSON from APIs) is saved to that folder and served from there on every reload. This lets you try a fix on a production site you cannot deploy to, or mock an API response. A purple dot marks overridden files; remember to disable overrides when done, because forgetting them is a common source of "it works on my machine".

**Workspaces**: connect your project folder in the **Workspace** tab, and DevTools maps served files to files on disk, so edits in DevTools are saved straight into your source. With modern dev servers that already hot-reload, many teams prefer to edit in their editor, but workspaces are handy for CSS tweaks.

**Snippets**: small scripts saved in DevTools that you run with `Cmd+Enter` / `Ctrl+Enter` on any page, for example a script that lists all images without `alt` text.

## Worked example: finding who removes an element

A toast notification disappears too early and the codebase has hundreds of files. Searching for `remove(` returns 80 matches. A structured approach:

1. In the Elements panel, right-click the toast's container and choose **Break on → subtree modifications**.
2. Trigger the toast. When anything is added to or removed from the container, the debugger pauses on the exact line that changed it.
3. The Call Stack shows `setTimeout` as an async boundary, and below it the function that scheduled the removal. Clicking that frame shows `hideAfter(toast, 300)`, where you expected `3000`.
4. Hover the argument, or check the Scope pane, to confirm the value; the fix is in the caller, not in the removal code.

That took four steps and no edits. The same pattern works for "who sends this request?" (XHR/fetch breakpoint on part of the URL) and "what happens on click?" (event listener breakpoint on `click`, then step into until you leave framework code, with the ignore list turned on).

## In real systems

In a production team, the Sources panel is mostly used in three situations. During development, engineers put conditional breakpoints and logpoints in hot paths instead of committing logs. During incident response, an engineer reproduces a bug on the live site, with hidden source maps loaded from the error tracker or added by hand, and uses exception breakpoints to find where a swallowed error originates. And when a third-party script misbehaves, local overrides let the team patch the script locally to confirm a fix before asking the vendor.

Frameworks add their own tools on top: [[b4-react-devtools]] shows component props and state, but when the question is "why did this function compute that value", you are back in the Sources panel.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| `console.log` | Works everywhere, including CI logs and remote users | Must guess what to print in advance; requires edits and rebuilds |
| Logpoints | No code changes; no pause, so timing stays realistic | Lost when DevTools closes; only you see them |
| Breakpoints and stepping | Full state at the exact moment; can explore without guessing | Pausing changes timing; slow for bugs needing many iterations |
| Editor debugger (VS Code attached to Chrome) | Breakpoints in your own editor | More setup; same underlying protocol, so same capabilities |

Use logs for questions about *many* events over time, breakpoints for questions about *one* moment.

## Common mistakes

- **Setting a breakpoint in the bundled file instead of the original.** It works, but it breaks on every rebuild. Set it in the source-mapped file.
- **Stepping into library code for minutes.** Add frameworks and `node_modules` to the ignore list and use Step out as soon as you are somewhere you do not own.
- **Side effects in conditions or watch expressions.** `arr.pop()` in a Watch expression removes an element every time the debugger pauses. Watch only read-only expressions.
- **Leaving `debugger;` statements in committed code.** Lint rules such as ESLint's `no-debugger` catch them.
- **Forgetting overrides are on.** A local override silently replaces the real file on every reload until you turn it off.
- **Believing a "fixed by the debugger" bug is fixed.** If the bug disappears when you pause, it is probably a timing or race issue; use logpoints and the Performance panel instead.

## Interview perspective

Interviewers ask about debugging to see whether you work methodically. Good answers describe a process, not a feature list.

**"How would you debug a value that is wrong only sometimes?"** Start by reproducing it, then set a conditional breakpoint that fires only when the value is wrong, so the debugger pauses at the first bad moment. Inspect Scope and the Call Stack to see who produced it. If pausing changes the outcome, switch to logpoints.

**"Production shows an error at `main.js:1:84522`. What do you do?"** Explain source maps: the build emits maps; either the site serves them or they are uploaded to an error tracker that symbolicates stack traces. Locally, you can attach a hidden map with **Add source map**. A strong answer mentions not exposing source if that matters, and content hashes to avoid stale maps.

**"How do you find which code modifies a DOM node?"** DOM change breakpoints in the Elements panel, then read the Call Stack, including async frames.

```quiz
Q: A loop runs 10,000 times and fails on one unknown iteration. What is the fastest way to pause on the failing iteration?
- [ ] A line breakpoint, then press Resume until the bug appears
- [x] A conditional breakpoint whose expression is true only for the bad state
- [ ] A `debugger;` statement inside the loop
- [ ] An event listener breakpoint on the loop
> A conditional breakpoint evaluates its expression each time the line is reached and pauses only when it is truthy, so you land directly on the bad iteration. A plain breakpoint or `debugger;` pauses on every iteration, and event listener breakpoints are for DOM events, not loops.
```

```quiz
Q: In a source map's `mappings` string, why does the second line's first segment `AACA` map to original column 13 instead of 0?
- [ ] VLQ cannot encode zero
- [ ] The generated column carries over between lines
- [x] Original line and column are stored relative to the previous segment, even across generated lines
- [ ] `C` means column 13 in Base64
> Only the generated column resets at each `;`. The source index, original line, original column and name index are deltas from the previous segment wherever it was, so `+1` line and `+0` column keep the column of 13 from before. `C` decodes to +1, which here applies to the line.
```

```quiz
Q: Your source maps work locally but DevTools reports "failed to load source map" on staging. What is the most likely first thing to check?
- [ ] Whether the minifier was turned off
- [x] Whether the `sourceMappingURL` resolves to a URL the server actually serves
- [ ] Whether the browser is in incognito mode
- [ ] Whether `sourcesContent` is present
> The message means the fetch of the map failed: a wrong relative path, a missing upload, or a server that blocks `.map` files. A missing `sourcesContent` causes missing file text, not a failed load, and minification does not affect loading.
```

## Practice

1. On any page you build, set a logpoint inside a click handler that logs `event.target` and one piece of state. Confirm the page never pauses.
2. Write a function with a closure that captures a counter, call it from a `setTimeout`, pause inside it, and identify the Closure entry in the Scope pane and the async boundary in the Call Stack.
3. Turn on **Pause on caught exceptions**, load a site that uses a large framework, and notice how often it pauses. Then add `/node_modules/` to the ignore list and compare.
4. Build a tiny TypeScript project with source maps on, break the `sourceMappingURL` comment, observe the warning, then attach the map by hand.
5. Decode `AAAA;AACA;AACA` with the decoder above and explain each segment.

## Quick revision {#quick-revision}

- Sources panel = navigator (Page, Workspace, Overrides, Content scripts, Snippets) + editor + debugger sidebar.
- Breakpoint types: line, conditional (pause if expression truthy), logpoint (log, never pause), DOM change, XHR/fetch, event listener, exception (uncaught/caught), function (`debug(fn)`), CSP violation.
- `debugger;` pauses only when DevTools is open; never commit it.
- Stepping: Resume `F8`, Step over `F10`, Step into `F11`, Step out `Shift+F11`, Step `F9`.
- Scope shows Local, Closure, Script/Module, Global; Call Stack shows async frames; Watch re-evaluates expressions on each pause.
- Ignore list hides library frames and skips them while stepping; source maps can mark files via `ignoreList`.
- Source map v3 (ECMA-426): `sources`, `sourcesContent`, `names`, `mappings`; `;` = generated line, `,` = segment, Base64 VLQ numbers stored as deltas.
- Maps are found via `//# sourceMappingURL=` or the `SourceMap` header and fetched only when DevTools is open.
- Hidden maps give readable error traces without publishing source.
- Local overrides persist edits to network files across reloads; turn them off afterwards.

## Key takeaways {#key-takeaways}

- A debugger replaces guessing with inspection: pause at the right moment and read all the state.
- Choose the breakpoint that matches what you know: a line, a condition, an event, a request or an exception.
- Conditional breakpoints and logpoints make debugging loops and timing-sensitive code practical.
- Scope and Call Stack answer "what is the value" and "who caused it"; the ignore list keeps you in your own code.
- Source maps let DevTools show and break in original code by mapping generated positions back to source positions.
- Pausing changes timing, so a bug that disappears under the debugger is usually a race.
