---
summary: The browser console is more than `console.log`: it has log levels, format specifiers, tables, groups, counters, timers, stack traces and DevTools-only helpers. You will learn what each method does, why logged objects can show values that are newer than the moment you logged them, and how to keep logging useful and safe in production.
difficulty: beginner
minutes: 35
objectives:
  - Choose the right console method and log level for a debugging task
  - Use format specifiers, console.table, groups, counters and timers to make output readable
  - Explain why an expanded object in DevTools can show values newer than when it was logged
  - Distinguish the console API available to page scripts from DevTools-only utilities such as $0 and copy()
  - Decide what logging should remain in production code and why
---

## Introduction

Every web developer's first debugging tool is `console.log`. It prints a value to the DevTools Console panel, and for many bugs that is enough. But the `console` object offers about twenty methods, and the browser console renders their output in ways a terminal cannot: expandable objects, clickable DOM nodes, sortable tables, collapsible groups, links back to the exact line of source. Knowing them turns "add twenty logs and scroll" into targeted, readable output.

`console` is not part of the JavaScript language. It is a host API defined by the WHATWG **Console Standard** and implemented by browsers, Node.js and Deno. The method names are the same everywhere, but the presentation differs: in the browser, output goes to the DevTools Console of that tab; in Node it goes to standard output and standard error. This lesson focuses on the browser, and points out where Node behaves differently.

The runnable examples below print the same text in Node and in this site's runner, which formats like Node; output shown is from Node. In a browser's DevTools the same calls render as interactive widgets, described in the text.

## Before you start

- [[b3-devtools-console]] — opening the Console panel and running expressions in it.
- [[b3-window-object]] — `console` is a property of the global object.
- [[b3-dom]] — some methods behave differently when given DOM elements.

## Levels: log, info, debug, warn, error

Every message has a **log level**. The level decides how DevTools styles it and whether the default filters show it.

| Method | Level | Chrome DevTools display |
|---|---|---|
| `console.log`, `console.info` | Info | Plain message |
| `console.debug` | Verbose | Hidden unless the "Verbose" level is enabled |
| `console.warn` | Warning | Yellow background, warning icon, collapsible stack trace |
| `console.error` | Error | Red background, error icon, collapsible stack trace |

Levels matter because the Console is shared by your code, third-party scripts, browser warnings and network errors. Logging diagnostics with `console.debug` keeps them out of the default view until you ask for them; using `console.error` for real failures means the "Errors" filter shows exactly what is broken. Note that `console.error` only prints. It does not throw, stop execution or report to any server.

In Node, `log`, `info` and `debug` write to standard output, and `warn` and `error` to standard error, which is why redirecting a Node program's output can hide warnings.

## Formatting output

### Multiple arguments and format specifiers

`console.log` accepts any number of arguments and prints them separated by spaces. If the first argument is a string containing **format specifiers**, the following arguments are substituted into it:

| Specifier | Inserts |
|---|---|
| `%s` | Value as a string |
| `%d` or `%i` | Value converted to an integer |
| `%f` | Value as a floating-point number |
| `%o` | Object, expandable (browser) |
| `%O` | Object, generic JavaScript object view |
| `%c` | Applies the next argument as CSS to the following text (browser only) |

```js title="format-specifiers.js"
const user = { name: 'Asha', age: 31 };
console.log('User %s is %d years old', user.name, user.age);
console.log('Pi is roughly %i, more precisely %f', 3.14159, 3.14159);
console.log('Extra args are appended:', 1, [2, 3]);
```

```output
User Asha is 31 years old
Pi is roughly 3, more precisely 3.14159
Extra args are appended: 1 [ 2, 3 ]
```

`%i` truncated 3.14159 to 3. Arguments without a matching specifier are appended after the string. In practice, template literals (`` `User ${user.name}` ``) have replaced `%s` for strings, but specifiers are still the only way to style output with `%c`:

```js title="styled-log.js"
console.log('%cCheckout%c ready', 'color: white; background: green; padding: 2px 6px', '');
```

In DevTools, "Checkout" appears as a green label followed by plain " ready". Node prints only the text, since a terminal has no CSS (the `%c` arguments are consumed and ignored).

### Logging objects: log versus dir

When you `console.log` an object in the browser, DevTools shows a one-line preview that you can expand. For a **DOM element**, `console.log` shows it as HTML markup, like the Elements panel, and hovering highlights it on the page. `console.dir(element)` instead shows the element as a JavaScript object with all its properties (`id`, `className`, `childNodes`, ...). Use `dir` when you want properties, `log` when you want to see the markup. `console.dirxml` shows an XML/HTML tree view.

### Tables

`console.table(data, columns?)` renders an array of objects (or an object of objects) as a table: one row per item, one column per property. In DevTools the table's columns are sortable by clicking a header. The optional second argument limits the columns shown.

```js title="table.js"
console.table([{ id: 1, item: 'pen', qty: 2 }, { id: 2, item: 'ink', qty: 1 }]);
```

```output
┌─────────┬────┬───────┬─────┐
│ (index) │ id │ item  │ qty │
├─────────┼────┼───────┼─────┤
│ 0       │ 1  │ 'pen' │ 2   │
│ 1       │ 2  │ 'ink' │ 1   │
└─────────┴────┴───────┴─────┘
```

That is Node's text rendering; the browser draws a real grid followed by the expandable array.

## Structuring output: groups, counters, assertions

```js title="groups-counters.js"
for (const tag of ['a', 'b', 'a']) console.count(tag);
console.countReset('a');
console.count('a');
console.group('Checkout');
console.log('validate cart');
console.group('Payment');
console.log('authorise card');
console.groupEnd();
console.groupEnd();
console.log('done');
console.assert(1 + 1 === 2, 'never printed');
console.assert([].length > 0, 'cart is empty');
console.log('assert did not throw');
```

```output
a: 1
b: 1
a: 2
a: 1
Checkout
  validate cart
  Payment
    authorise card
done
Assertion failed: cart is empty
assert did not throw
```

`console.count(label)` keeps a counter per label and prints how many times it has been called — ideal for "how often does this render?" without writing a variable. `countReset` restarts it. With no label, the label is `'default'`.

`console.group(label)` indents everything after it until the matching `groupEnd()`; groups nest. In DevTools each group is a collapsible section, and `console.groupCollapsed` starts it closed, which keeps noisy detail one click away. Forgetting `groupEnd` leaves all later output indented — a common annoyance after an exception skipped the closing call; put it in a `finally` block when that can happen.

`console.assert(condition, ...data)` prints an error-level "Assertion failed" message only when the condition is falsy. Unlike assertions in test frameworks or Java's `assert`, it **does not throw** and execution continues, as the last line shows.

## Timing and tracing

`console.time(label)` starts a named timer, `console.timeLog(label)` prints the elapsed time so far, and `console.timeEnd(label)` prints it and stops the timer:

```js title="timing.js"
console.time('sort');
const values = Array.from({ length: 200_000 }, () => Math.random());
values.sort((a, b) => a - b);
console.timeEnd('sort');
```

It prints something like `sort: 41.237ms`; the number varies between runs and machines, so no fixed output is shown. Timers measure wall-clock time between the calls, including anything else the thread did in between. For serious analysis, use the Performance panel ([[b3-devtools-performance]]) or `performance.mark()` and `performance.measure()`, which appear in the recorded timeline.

`console.trace(...data)` prints the message plus the current **call stack**: which function called which to reach this line. In DevTools every frame links to its source line. It answers "who is calling this function with a bad value?" faster than setting breakpoints in every caller.

## Logged objects are live references

This is the browser behaviour that causes the most confusion:

```js title="live-reference.js"
const cart = { items: 1 };
console.log(cart);
cart.items = 5;
```

In Chrome DevTools, the collapsed preview line shows `{items: 1}`, because the preview is captured when the message is logged. But when you click to expand the object, the expanded view shows `items: 5`. DevTools keeps a **reference** to the object and reads its properties only when you expand it, and a small "i" icon warns that the value was evaluated just now. With nested objects the preview itself may be partial, so you can see a mix of old and new values.

Two fixes give you a snapshot: log a copy (`console.log(structuredClone(cart))` or `JSON.parse(JSON.stringify(cart))`), or log primitive values (`console.log(cart.items)`). Better still, for state that changes over time, pause execution with a breakpoint ([[b3-devtools-breakpoints]]) and inspect it at the exact moment.

The same reference has a memory cost. While DevTools is open, every logged object stays reachable from the console, so it cannot be garbage-collected. Logging large objects in a loop can make a page appear to leak memory only when DevTools is open. Clearing the console releases them.

## DevTools-only utilities

The Console panel's input line adds **Console Utilities** that exist only when you type there, not in your page's scripts:

| Utility | Does |
|---|---|
| `$0` | The element currently selected in the Elements panel (`$1`–`$4` are earlier selections) |
| `$(selector)`, `$$(selector)` | `querySelector`, and `querySelectorAll` returned as an array (unless the page defines `$` itself, as jQuery does) |
| `$_` | The value of the last evaluated expression |
| `copy(value)` | Copies a value to the clipboard, objects as JSON |
| `monitor(fn)` | Logs each call to `fn` with its arguments |
| `getEventListeners(el)` | Lists listeners registered on `el` |

If code using `$0` or `copy` is pasted into a source file, it throws a `ReferenceError` for users. Treat these as interactive tools only.

## How it works internally

When a page calls a console method, the browser's implementation formats the arguments according to the Console Standard and posts a message to its DevTools backend, along with the level, timestamp, source location and, for warnings, errors and traces, a stack trace. Objects are sent as remote references rather than copies, which is why expanding them reads current values. If DevTools is closed, browsers still record messages (Chrome keeps them, so opening DevTools later shows earlier logs) but capture less detail.

Console calls are synchronous and run on the main thread. Each one is cheap but not free: formatting arguments, capturing stack traces and holding references all cost time and memory, which matters inside hot loops or animation frames.

## In real systems

Production applications usually route logging through a small wrapper rather than calling `console` directly. The wrapper drops `debug` output in production builds, attaches context such as the current route and user session ID, and forwards `error`-level events to an error-tracking service, because messages logged in a user's browser are visible only to that user. Bundlers and minifiers can strip console calls at build time (for example, esbuild's `drop: ['console']` option, or Terser's `drop_console`).

Logs in production should never contain secrets or personal data: anyone can open DevTools on their own machine, and browser extensions and error-reporting tools may capture console output. Many large sites print a styled `%c` warning telling users not to paste code into the console, because "paste this to unlock a feature" scams use it to steal sessions.

## Common mistakes

- **Trusting an expanded object as a snapshot.** It shows current values; log a copy or use a breakpoint.
- **Expecting `console.assert` or `console.error` to stop execution.** Neither throws.
- **Using `$0`, `copy()` or `$$()` in source code.** They exist only in the DevTools console.
- **Leaving noisy logs in production.** They cost performance, retain memory, leak information and drown real errors.
- **Hidden `console.debug` output.** Enable the Verbose level in the Console's level filter if debug messages seem to vanish.

## Interview perspective

Interviewers rarely ask for method lists, but they do ask "why does the object in the console show a different value from what I expected?" — explain lazy evaluation of references and how to snapshot. Another favourite is the difference between `console.log` and `console.dir` on a DOM element. Mentioning that console calls retain objects while DevTools is open, and that production builds strip or wrap logging, shows real-world experience.

```quiz
Q: You log an object, then mutate it, then expand it in Chrome DevTools. What do you see?
- [ ] The values at the moment it was logged, because console.log copies its arguments
- [x] The current values, because DevTools reads the properties when you expand it
- [ ] An error, because the object changed after logging
- [ ] Nothing, because mutated objects are removed from the console
> DevTools stores a reference and evaluates properties on expansion; only the collapsed preview was captured at log time. That is why logging a copy or primitive values gives a true snapshot.
```

```quiz
Q: What happens when `console.assert(false, 'bad state')` runs?
- [ ] It throws an AssertionError and stops the function
- [x] It prints an "Assertion failed: bad state" error message and execution continues
- [ ] It prints nothing unless DevTools is open
- [ ] It pauses in the debugger
> The console's assert only logs. Test-framework assertions and Node's `assert` module throw; `console.assert` does not, so it cannot be used to guard logic.
```

```quiz
Q: Which line works in a page's script file, not only when typed into the DevTools console?
- [ ] `copy(state)`
- [ ] `$0.style.outline = '1px solid red'`
- [x] `console.table(rows)`
- [ ] `getEventListeners(button)`
> `console.table` is part of the Console Standard and available to scripts. The others are DevTools Console Utilities and are undefined in page code.
```

## Practice

1. Log an array of five products with `console.table`, then show only the `name` and `price` columns using the second argument.
2. Wrap a recursive function's body in `console.group`/`console.groupEnd` so its output shows the recursion depth, and use `finally` so an exception does not break the indentation.
3. Reproduce the live-reference behaviour in Chrome with a nested object, then fix it two different ways.
4. Write a `logger` module with `debug`, `info`, `warn` and `error` that does nothing for `debug` when a `PRODUCTION` flag is true and adds a timestamp prefix otherwise.

## Quick revision {#quick-revision}

- `console` is a host API (Console Standard), not ECMAScript. Browser output goes to DevTools; Node writes `log`/`info`/`debug` to stdout, `warn`/`error` to stderr.
- Levels: `debug` (Verbose, hidden by default in Chrome) < `log`/`info` < `warn` < `error`. `error` does not throw.
- Specifiers: `%s %d %i %f %o %O %c`; extra args appended. `%c` styles text in the browser only.
- `log(el)` shows markup; `dir(el)` shows properties. `table(data, cols?)` renders rows.
- `group`/`groupCollapsed`/`groupEnd`; `count`/`countReset`; `assert` logs on falsy without throwing.
- `time`/`timeLog`/`timeEnd` measure wall-clock time; `trace` prints the call stack.
- Logged objects are references: expansion shows current values; they stay in memory while shown.
- `$0`, `$`, `$$`, `$_`, `copy`, `monitor`, `getEventListeners`: DevTools console only.
- Production: wrap or strip logs, never log secrets.

## Key takeaways {#key-takeaways}

- Choose the method that matches the question: `table` for collections, `group` for nested flows, `count` for frequency, `time` for rough durations, `trace` for callers.
- Log levels let you and your filters separate diagnostics from real problems.
- DevTools shows objects by reference, so expanded values may be newer than the log line; snapshot when it matters.
- DevTools utilities such as `$0` and `copy()` are not available to page scripts.
- Treat console output in production as public and costly: keep it intentional and free of sensitive data.
