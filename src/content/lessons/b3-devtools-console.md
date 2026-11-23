---
summary: The Console panel is both a log viewer and a JavaScript prompt running inside the page. You will learn how messages reach it, how to filter them by level and source, how to evaluate code against the live page, and how Live Expressions watch values without logging.
difficulty: beginner
minutes: 40
objectives:
  - Explain the two roles of the Console - message log and REPL in the page's context
  - Choose the right logging level and filter the Console by level, text, regex and source
  - Use Console utilities such as $0, $_, $$, copy() and monitorEvents() during debugging
  - Explain why logged objects can show values that differ from the moment they were logged
  - Use Live Expressions to watch changing values without flooding the log
---

## Introduction

The **Console panel** has two jobs. It is a **log**: everything the page writes with `console.log` and friends, every uncaught error and unhandled promise rejection, and many warnings the browser itself raises (blocked mixed content, a deprecated API, a failed CORS check) appear there. And it is a **REPL** (read–eval–print loop): you type JavaScript, it runs in the page, and the result is printed.

Both roles make it the first place to look when something is wrong. An exception with a stack trace often points straight at the bug, and the prompt lets you test a hypothesis — "is this element really in the DOM?", "what does this API return?" — in seconds, against the real state of the page.

The `console` API itself (format specifiers, `console.table`, groups, timers) is taught in [[b3-console-browser]]. This lesson is about the **panel**: how messages get there, how to find the one you need, and how to use the prompt well.

## Before you start

- **The console API** — `console.log`, `warn`, `error`, `table`, `group`. See [[b3-console-browser]].
- **DevTools basics** — opening DevTools and the drawer. See [[b3-devtools-overview]].
- **Promises and the event loop** — unhandled rejections and async stack traces. See [[b3-browser-event-loop]].

## The intuition

Picture the Console as a radio receiver tuned to the page. Every frame, worker and extension in the tab is broadcasting: logs, errors, browser warnings. Without filtering, you hear all stations at once. The sidebar and filter bar are the tuner: pick a level (only errors), a source (only this file), or a phrase. The prompt is the microphone: you can talk back to the page and it answers.

## Where messages come from

Messages arrive from several sources, and knowing them explains a lot of confusion:

- **Your code** calling `console.*`.
- **Uncaught exceptions** — shown in red with "Uncaught" and a stack trace. An `error` event that no code handles ends up here.
- **Unhandled promise rejections** — shown as `Uncaught (in promise)`. If a rejection is handled later, Chrome updates the message.
- **The browser** — network failures (`GET … 404`), CORS errors, Content Security Policy violations, deprecation and intervention warnings. These have no line in your code; their source link points at the request or the document. JavaScript cannot read CORS error details, but the Console shows them, which is why the Console is where you debug CORS ([[b3-cors-errors]]).
- **Other contexts** — iframes, web workers, service workers and extensions log here too. The **JavaScript context** dropdown at the top (default `top`) decides which context *your typed code* runs in. Choosing an iframe there runs your input inside that frame's window.

Each message shows its source location on the right (`app.js:42`). Clicking it opens Sources at that line, with source maps applied if available. Expanding an error shows the stack; with **async stack traces** (on by default), the stack continues across `await`, `setTimeout` and promise callbacks so you can see what scheduled the failing code.

## Logging Levels & Filtering {#b3-console-logging-levels}

**Logging levels** classify each Console message by severity, and **filtering** hides the messages you do not need right now. On a busy page the Console can show hundreds of lines per second; the levels and filters are what make it usable.

### The levels

Chrome groups messages into four levels:

| Level | Produced by | Appearance |
|---|---|---|
| Verbose | `console.debug`, some browser diagnostics (such as violation reports) | Hidden by default |
| Info | `console.log`, `console.info`, `console.table`, `console.dir`, `console.count`, `console.time` | Plain |
| Warnings | `console.warn`, browser deprecation warnings | Yellow, with a stack you can expand |
| Errors | `console.error`, uncaught exceptions, failed requests, `console.assert` failures | Red, with a stack you can expand |

Note that `console.debug` is **Verbose**, which is hidden unless you tick it in the "Default levels" dropdown. A beginner who writes `console.debug('here')` and sees nothing has usually hit this, not a bug. `console.log` and `console.info` are the same level in Chrome; Firefox shows `info` with an icon but still at the same filter level.

Choosing a level is a decision about the reader. `error` should mean "something is broken and someone should act", because error-tracking tools and the red badge on the DevTools icon count these. `warn` means "suspicious but the page still works", such as a fallback being used. `log`/`info` record ordinary progress, and `debug` is for detail you only want while investigating.

### Seeing it in action

The program below exercises several kinds of message. In Node the output looks like this; in the browser Console the same calls render as an interactive table, a collapsible group, and a red assertion line.

```js title="levels.js"
const user = { name: 'Ada', roles: ['admin'] };
console.log('User %s has %d role(s)', user.name, user.roles.length);
console.table([{ id: 1, status: 'ok' }, { id: 2, status: 'failed' }]);
console.assert(user.roles.includes('editor'), 'missing editor role for', user.name);
console.count('render');
console.count('render');
console.group('checkout');
console.info('step 1');
console.groupEnd();
```

```output
User Ada has 1 role(s)
┌─────────┬────┬──────────┐
│ (index) │ id │ status   │
├─────────┼────┼──────────┤
│ 0       │ 1  │ 'ok'     │
│ 1       │ 2  │ 'failed' │
└─────────┴────┴──────────┘
Assertion failed: missing editor role for Ada
render: 1
render: 2
checkout
  step 1
```

`console.assert` prints only when its first argument is falsy, and at **error** level, so it shows up under an "Errors" filter. `console.count` keeps a per-label counter, handy for "how many times does this render?".

### Filtering

The filter bar offers several independent tools that combine:

- **Level dropdown** ("Default levels") — tick Verbose, Info, Warnings and Errors individually.
- **Text filter** — shows only messages containing the text. Prefix with `-` to *exclude* (`-analytics` hides anything mentioning analytics). Wrap in slashes for a **regular expression**: `/^\[cart\]/` shows messages starting with `[cart]`.
- **Source filters** — `url:cart.js` shows only messages from that file, `-url:chrome-extension` hides extension noise. (The `url:` and `-url:` prefixes are the documented way to filter by source.)
- **Sidebar** (the icon at the left of the filter bar) — groups messages by level and by the file or context that produced them, with counts. Clicking a file shows only its messages.
- **Settings gear** — "Hide network" removes failed-request messages, "Selected context only" limits the log to the context chosen in the context dropdown, "Group similar messages in console" collapses repeats into one line with a count, "Preserve log" keeps messages across reloads and navigations, and "Log XMLHttpRequests" adds a line per XHR/fetch.

A good habit is a **prefix convention** in your own logs, such as `[auth]` or `[cart]`, so a regex filter isolates one subsystem in a noisy app.

### Levels in production

`console.*` calls cost time even when DevTools is closed — the arguments are still evaluated, and logged objects stay referenced so the Console could show them. Production builds usually strip `log` and `debug` (bundler options such as Terser's `drop_console` or a lint rule like ESLint's `no-console`), keep `warn` and `error`, and route errors to a monitoring service. Never log tokens or personal data: anyone who opens DevTools on that machine, or any extension, can read them.

## Running code in the page

The prompt at the bottom evaluates JavaScript in the selected context, with the page's globals. Several behaviours differ from a normal script:

- **Eager evaluation**: as you type, a greyed preview of the result appears below the prompt, provided the expression has no side effects. DevTools refuses to preview anything that would mutate state.
- **Top-level `await`** works: `await fetch('/api/me').then(r => r.json())` prints the result.
- **`let` and `const` re-declaration** is allowed across separate entries in Chrome, so you can paste the same snippet twice; in a real script that would be a `SyntaxError`.
- `Shift+Enter` inserts a newline instead of running; the up arrow recalls history.
- Objects print as expandable trees; right-click a value to **Store as global variable** (`temp1`, `temp2`, …).

### Console utilities

The Console adds helpers that exist only at the prompt, not to page scripts:

| Utility | Meaning |
|---|---|
| `$0`–`$4` | The currently and previously selected nodes in Elements |
| `$_` | The value of the last evaluated expression |
| `$(sel)` / `$$(sel)` | `querySelector` / `querySelectorAll` returned as an array (if the page defines its own `$`, such as jQuery, the page's wins) |
| `$x(path)` | Evaluate an XPath expression |
| `copy(value)` | Copy a value (objects as JSON) to the clipboard |
| `inspect(node)` | Select a node in Elements or a function in Sources |
| `getEventListeners(node)` | List listeners on a node ([[b3-devtools-event-listeners]]) |
| `monitorEvents(node, 'click')` | Log events as they fire; `unmonitorEvents` stops |
| `debug(fn)` / `undebug(fn)` | Pause in the debugger whenever `fn` is called |
| `monitor(fn)` | Log each call to `fn` with its arguments |
| `queryObjects(Ctor)` | List live objects created by a constructor |

## Logged objects are evaluated lazily

When you log an object, the Console stores a **reference**, and expanding it later reads the object's *current* properties. The collapsed preview is captured when logged, but the expanded view can differ:

```js title="Console (browser, not run here)"
const cart = { items: [] };
console.log(cart);       // preview: {items: Array(0)}
cart.items.push('book');
// Expanding the logged object now shows items: ['book'];
// Chrome marks it with a small "i" icon: "value below was evaluated just now".
```

When you need a snapshot, log a copy: `console.log(structuredClone(cart))` or `JSON.stringify(cart)`. Holding references is also why logged objects cannot be garbage-collected while the Console keeps them, a frequent false alarm in memory investigations ([[b3-devtools-memory]]); clear the Console before taking heap snapshots.

## Live Expressions {#b3-console-live-expressions}

A **Live Expression** is a JavaScript expression pinned to the top of the Console that DevTools re-evaluates continuously and displays in place. It lets you watch a value change over time without adding `console.log` calls and without the log scrolling past.

### Creating one

Click the **eye icon** ("Create live expression") in the Console's filter bar and type an expression, then press `Enter` or click outside. The expression appears pinned above the log with its current value underneath. Add as many as you need; the `×` beside each removes it. They persist across page reloads in that DevTools session.

Useful examples:

- `document.activeElement` — which element has focus. Invaluable for keyboard and focus bugs ([[b3-focus-management]]), where clicking into DevTools would otherwise move focus away.
- `window.scrollY` or `document.documentElement.scrollTop` — watch scroll position while scrolling.
- `performance.memory?.usedJSHeapSize` — a rough heap gauge (Chromium-only, non-standard, and quantised for privacy).
- `$0.getBoundingClientRect().height` — the height of the element selected in Elements while you resize.
- `store.getState().cart.items.length` — a value from app state, if the store is reachable from a global.

### How it updates and its limits

DevTools re-evaluates live expressions roughly every quarter of a second (Chrome's documentation describes it as about every 250 ms) using the same side-effect-free evaluation as eager evaluation. Two consequences follow:

1. **It samples, it does not record.** A value that changes and changes back between two evaluations — a flag toggled within one task, a focus that moves and returns — will not show. For every transition, use a breakpoint, a logpoint, or `monitorEvents`.
2. **Expressions with side effects show nothing useful.** An expression that would assign, call a mutating method, or make a request is not run by the side-effect-free evaluator. Live expressions are for *reading* state.

Live expressions evaluate in the context selected in the context dropdown, so the variable must be reachable from there — module-scoped variables are not globals. A common trick is to expose a value temporarily (`window.__debugCart = cart`) during development.

### Live expressions versus the alternatives

| Need | Best tool |
|---|---|
| Current value, glanced at while interacting | Live Expression |
| Every value a variable took, in order | Logpoint or `console.log` |
| Inspect everything at one moment | Breakpoint and the Scope pane |
| Watch values while paused | Sources → Watch |

The **Watch** pane in Sources looks similar but evaluates only when the debugger pauses; live expressions update while the page runs.

## How it works internally

Console messages travel from the renderer to DevTools as Chrome DevTools Protocol `Runtime.consoleAPICalled` and `Runtime.exceptionThrown` events, with the arguments sent as **remote object** handles rather than copies. That is the mechanism behind lazy evaluation: expanding an object sends `Runtime.getProperties` for the handle and reads its current state. Typed input runs through `Runtime.evaluate` with a flag that enables top-level `await` and the command-line utilities; eager evaluation and live expressions use `throwOnSideEffect`, which makes V8 abort the evaluation as soon as it would write to state outside the expression.

## In real systems

Teams adopt a small logging wrapper that adds a prefix and level and is silenced in production, so filters and monitoring both work. Support engineers ask users to copy Console errors (right-click → "Save as…" exports the log). And during accessibility testing, a Live Expression on `document.activeElement` is a standard technique.

## Common mistakes

- **"My `console.debug` doesn't print."** Verbose is hidden by default; enable it in the level dropdown.
- **Trusting an expanded object** as a snapshot of the moment it was logged. Log a clone.
- **Typing code in the wrong context.** Errors like "x is not defined" may simply mean the context dropdown is set to an iframe or extension.
- **Leaving noisy logs in production** — they cost time, keep objects alive and can leak data.
- **Expecting a Live Expression to catch a brief change.** It samples; use a breakpoint.

## Interview perspective

**"Why might `console.log(obj)` show a value the object didn't have at that line?"** The Console keeps a live reference; the expanded view reads current state. Log a deep copy for a snapshot.

**"How would you debug a focus trap in a modal?"** Pin `document.activeElement` as a Live Expression, tab through the modal, and see where focus escapes, without moving focus into DevTools by clicking the Console.

```quiz
Q: You add `console.debug('loaded')` but nothing appears in Chrome's Console, and there is no error. What is the most likely cause?
- [ ] `console.debug` was removed from browsers
- [x] `console.debug` logs at Verbose level, which is hidden by default
- [ ] Debug messages only appear while paused at a breakpoint
- [ ] The message was grouped with similar messages
> Chrome maps `console.debug` to Verbose; tick Verbose in the level dropdown. Grouping similar messages still shows one line with a count, so it would not hide the message entirely.
```

```quiz
Q: Which filter text shows only messages whose text starts with `[cart]`?
- [ ] `[cart]`
- [ ] `url:[cart]`
- [x] `/^\[cart\]/`
- [ ] `-[cart]`
> Text between slashes is a regular expression; `^` anchors at the start and the brackets must be escaped. Plain `[cart]` matches anywhere in the message, `url:` filters by source file, and a leading `-` excludes matches.
```

```quiz
Q: You pin a Live Expression for a flag that a click handler sets to `true` and back to `false` within the same task. What will the Live Expression show?
- [x] Probably always `false`, because it samples periodically and never runs mid-task
- [ ] `true` briefly, then `false`
- [ ] Every transition, logged in order
- [ ] An error, because the value changes
> Live expressions are re-evaluated on a timer (about every 250 ms) between tasks, so a change that reverts within one task is never observed. A breakpoint or logpoint captures each transition.
```

## Practice

1. On a news site, use a negative text filter and `-url:` filters to hide all third-party noise until only first-party messages remain.
2. Write a tiny page that logs an object, mutates it, and logs it again. Compare the collapsed previews with the expanded views, then fix it with `structuredClone`.
3. Pin `document.activeElement` and tab through a site's navigation. Find an element that receives focus but has no visible focus style.
4. Use `monitorEvents(window, 'resize')` and resize the window; then stop it with `unmonitorEvents`.

## Quick revision {#quick-revision}

- Console = log of page/browser messages + REPL in the selected JavaScript context.
- Levels: Verbose (`debug`, hidden by default), Info (`log`, `info`), Warnings (`warn`), Errors (`error`, exceptions, `assert` failures).
- Filters: text, `-text` to exclude, `/regex/`, `url:` / `-url:` by source, sidebar by file/level, "Selected context only", "Preserve log".
- Prompt: eager evaluation, top-level `await`, `const` redeclaration allowed, Store as global variable.
- Utilities: `$0`, `$_`, `$`, `$$`, `$x`, `copy`, `inspect`, `getEventListeners`, `monitorEvents`, `debug`, `monitor`, `queryObjects`.
- Logged objects are live references; expanded views show current values.
- Live Expressions: eye icon, re-evaluated about every 250 ms, side-effect-free, sampling only.

## Key takeaways {#key-takeaways}

- The Console receives messages from your code, the browser and every context in the tab; filtering is what makes it readable.
- Choose log levels for the reader: errors demand action, warnings flag risk, debug is for investigation.
- Code typed at the prompt runs in the page with its globals and permissions, plus DevTools-only utilities.
- Logged objects are references; snapshot them if the moment matters.
- Live Expressions watch values continuously but sample, so use breakpoints when every change matters.
