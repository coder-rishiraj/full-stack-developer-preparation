---
summary: When several requests are in flight at once, their responses can arrive in any order, and the UI can end up showing the answer to an old question. You will learn why this happens, how to reproduce it, and how the latest-request-wins pattern fixes it with request ids or AbortController.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why responses to concurrent requests can arrive out of order
  - Reproduce a fetch race condition and predict which result a naive implementation shows
  - Implement latest-request-wins with a request id and with AbortController, and compare them
  - Apply the pattern in a React effect using cleanup
  - Recognise which situations need latest-wins and which need other strategies
---

## Introduction

A **race condition** is a bug where the result depends on the timing of operations that run concurrently. In data fetching, the classic case is this: the user types "r", "re", "rea" into a search box; your code sends three requests; the server answers "rea" first (fewer matches, faster query) and "r" last. If every response simply writes its results to the screen, the last one to *arrive* wins, and the box says "rea" while the list shows results for "r".

Nothing crashed, no error was logged, and the bug appears only on slow or uneven networks, which is why it survives testing on a fast laptop. It shows up anywhere input changes faster than responses arrive: search boxes, filters, pagination, tabs, route parameters, autocomplete, and React effects that depend on props.

This lesson explains why the order is not guaranteed and teaches the standard fix, **latest-request-wins**. The sibling lesson [[b3-stale-requests]] covers related techniques: ignoring stale responses more generally and deduplicating identical requests.

## Before you start

- **Promises and `async`/`await`** — see [[b1-promises]] and [[b1-async-await]].
- **The event loop** — each response's handler runs whenever its promise settles. See [[b1-event-loop]].
- **AbortController** — how to cancel a fetch. See [[b3-abort-controller]].
- **Closures** — handlers remember the variables of the call that created them. See [[b1-closures]].

## The intuition

Imagine asking three colleagues three questions by email, one after another, then acting on whichever reply lands last in your inbox. Reply order depends on how long each person takes, not on the order you asked. If you only care about your latest question, you need a rule that says "act only on the answer to the newest question", regardless of arrival order.

## Why responses arrive out of order

Sending requests in order does not mean receiving responses in order. Each request has its own timing:

- **Server work varies.** A broad query ("r") scans more rows than a narrow one ("rea").
- **Connections vary.** Over HTTP/2, requests share one connection but are answered independently; over HTTP/1.1, the browser may use several connections with different states.
- **Caches vary.** One request might hit a CDN or the browser cache and return in 5 ms; another goes to the origin.
- **Retries and packet loss** can delay any single request.

JavaScript adds no ordering of its own. Each `await fetch(...)` resumes when *its* response arrives, so the handlers run in arrival order.

## Reproducing the bug

The program below simulates a search API where shorter queries are slower. It runs in Node or in the lesson runner because it uses timers instead of a network.

```js title="naive-search.js"
const delays = { r: 300, re: 200, rea: 100 };
function search(q) {
  return new Promise((resolve) => setTimeout(() => resolve(`results for "${q}"`), delays[q]));
}

let shown = '';
async function onInput(q) {
  shown = await search(q);
  console.log('shows', shown);
}

for (const q of ['r', 're', 'rea']) onInput(q);
await new Promise((r) => setTimeout(r, 350));
console.log('final:', shown);
```

```output
shows results for "rea"
shows results for "re"
shows results for "r"
final: results for "r"
```

The right results appear briefly, then get overwritten twice by stale ones. The timeline makes the cause visible:

```mermaid title="Responses overtaking each other"
sequenceDiagram
  participant UI
  participant Server
  UI->>Server: search "r" (t=0)
  UI->>Server: search "re" (t=0)
  UI->>Server: search "rea" (t=0)
  Server-->>UI: "rea" at 100 ms, shown
  Server-->>UI: "re" at 200 ms, overwrites
  Server-->>UI: "r" at 300 ms, overwrites (wrong)
```

## Latest-request-wins {#b3-latest-request-wins}

**Latest-request-wins** is the rule that only the response to the most recently *started* request may update the state; responses to earlier requests are discarded (or the requests are cancelled). It fits whenever a new request fully replaces the meaning of the old one: a new search term, a new filter, a new page, a new route parameter.

There are two ways to implement it. Both are short; they differ in whether the old request keeps running.

### Version 1: a request id

Give each request a number from a counter. When a response arrives, compare its number to the counter; if they differ, a newer request has started since, so drop the response.

```js title="latest-wins-id.js"
const delays = { r: 300, re: 200, rea: 100 };
function search(q) {
  return new Promise((resolve) => setTimeout(() => resolve(`results for "${q}"`), delays[q]));
}

let shown = '';
let latestId = 0;
async function onInput(q) {
  const id = ++latestId;           // this call's ticket
  const result = await search(q);
  if (id !== latestId) {           // someone newer started while we waited
    console.log('ignored', result);
    return;
  }
  shown = result;
  console.log('shows', shown);
}

for (const q of ['r', 're', 'rea']) onInput(q);
await new Promise((r) => setTimeout(r, 350));
console.log('final:', shown);
```

```output
shows results for "rea"
ignored results for "re"
ignored results for "r"
final: results for "rea"
```

Why it works: `id` is a local constant captured by this call's closure, while `latestId` is shared. After the `await`, the comparison asks "am I still the newest?". The check must happen *after* the await and *before* any state update; checking before the await is useless, because nothing has changed yet.

The id approach works with any promise, including libraries that do not accept a signal. Its cost is that stale requests still run to completion, using bandwidth, server time and a connection slot.

### Version 2: abort the previous request

Keep the current controller in a variable. Each new call aborts the previous one before starting its own.

```js title="latest-wins-abort.js"
const delays = { r: 300, re: 200, rea: 100 };
function search(q, signal) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(`results for "${q}"`), delays[q]);
    signal.addEventListener('abort', () => { clearTimeout(t); reject(signal.reason); });
  });
}

let shown = '';
let current = null;
async function onInput(q) {
  current?.abort();                  // the previous request is now stale
  current = new AbortController();
  try {
    shown = await search(q, current.signal);
    console.log('shows', shown);
  } catch (e) {
    if (e.name === 'AbortError') console.log('aborted', q);
    else throw e;
  }
}

for (const q of ['r', 're', 'rea']) onInput(q);
await new Promise((r) => setTimeout(r, 350));
console.log('final:', shown);
```

```output
aborted r
aborted re
shows results for "rea"
final: results for "rea"
```

`search` stands in for `fetch`, which honours a signal the same way. With real `fetch`, aborting also closes the connection, so the browser stops downloading the stale response. The aborts are logged first because each `abort()` rejects the old promise immediately, long before the 100 ms timer.

> [!WARNING] Abort alone is not quite enough
> An abort that arrives after the response body has been fully read has no effect. If you `await res.json()` and then `await` something else before setting state, an old request can slip past. Either set state immediately after the last await, or also check `signal.aborted` (or the id) right before writing state.

### Choosing between them

| | Request id | AbortController |
|---|---|---|
| Stops network work | No | Yes |
| Works with any promise | Yes | Only APIs that accept a signal |
| Correct by itself | Yes, if checked after the last await | Mostly; add an `aborted` check before writing state |
| Typical use | Third-party SDKs, non-fetch work | `fetch`, Node APIs |

In practice many codebases combine them: abort to save the network, and check `signal.aborted` before setting state as the guarantee.

### In React

A React effect that fetches based on props is exactly this situation: each new `query` starts a new request. The effect cleanup runs before the next effect, so it is the natural place to abort or to flag the old run as stale:

```jsx
function Results({ query }) {
  const [items, setItems] = useState([]);
  useEffect(() => {
    const controller = new AbortController();
    fetch(`/api/search?q=${encodeURIComponent(query)}`, { signal: controller.signal })
      .then((r) => r.json())
      .then((data) => { if (!controller.signal.aborted) setItems(data); })
      .catch((e) => { if (e.name !== 'AbortError') console.error(e); });
    return () => controller.abort();
  }, [query]);
  return <ul>{items.map((i) => <li key={i.id}>{i.name}</li>)}</ul>;
}
```

This is a fragment for a page with a `/api/search` endpoint. The older form of the same idea is a local `let ignore = false` set to `true` in cleanup; it is the request-id approach scoped to one effect run. See [[b4-effect-cleanup]] and [[b4-data-fetching]].

## In real systems

- **Autocomplete** combines latest-wins with debouncing ([[b1-debounce]]): debouncing reduces how many requests start, latest-wins guarantees the right one is shown. Debouncing alone does not fix the race; two requests 300 ms apart can still return out of order.
- **Data libraries** (TanStack Query, SWR, RTK Query) key results by query parameters, so a late response for "r" is stored under "r" and never displayed for "rea". Keying by input is another form of latest-wins.
- **Route loaders** in routers such as React Router abort the loaders of a navigation that was superseded by a newer one.

## Trade-offs and alternatives

Latest-wins is the wrong tool when every request matters. A list of "Like" clicks, a chat composer, or a sequence of saves must not drop earlier operations. Those need **queueing** (send one at a time, in order), **server-side versioning** (each write carries a version; the server rejects stale ones), or **first-request-wins** for duplicate submissions (disable the button or deduplicate; see [[b3-request-deduplication]]).

## Common mistakes

**Checking the id before the await.** The condition is always true there. Check after.

**Debounce as a fix.** It reduces the chance of the race, it does not remove it.

**One shared controller for all searches.** After the first abort every new search fails instantly. Create a new controller per request.

**Treating the abort rejection as an error.** Users see an error toast every time they type. Filter `AbortError`.

**Applying latest-wins to writes.** Aborting a save does not stop the server from saving; you can lose track of what really happened.

## Interview perspective

**"Implement a search box that never shows stale results."** Describe the race, then give either version above; mention debouncing as a separate optimisation, and say that abort saves bandwidth while the id check is the correctness guarantee.

**Follow-up: "Why can responses arrive out of order on one HTTP/2 connection?"** Streams are multiplexed and answered as the server finishes each, so completion order follows server work, not request order.

**Follow-up: "What about React 18+ Strict Mode?"** The effect runs twice in development; with cleanup that aborts, the first run is cancelled and the behaviour stays correct.

## Practice

1. Change `delays` so that responses arrive in request order. Confirm both versions still show "rea", and explain why the naive version now looks correct.
2. Write a generic `latest(fn)` wrapper that turns any `async (args, signal) => result` into a function where only the latest call resolves and earlier calls reject with `AbortError`.
3. Add a 250 ms debounce in front of the abort version and count how many requests start when the three inputs arrive 100 ms apart.

```quiz
Q: In the request-id version, where must the `id !== latestId` check go?
- [ ] Before `await search(q)`
- [x] After the await and before updating state
- [ ] Inside `search`
- [ ] In a `finally` block
> The question is "did a newer request start while I was waiting?", which can only be answered after waiting. Before the await nothing has changed, and a `finally` would run after the state was already written.
```

```quiz
Q: A search box is debounced by 300 ms. Is latest-request-wins still needed?
- [x] Yes, two requests sent 300 ms apart can still complete out of order
- [ ] No, debouncing guarantees order
- [ ] No, the browser queues requests to the same origin
- [ ] Only on HTTP/1.1
> Debouncing reduces the number of requests, but any two requests that do start can still finish in either order. Browsers do not serialise requests to an origin.
```

## Quick revision {#quick-revision}

- Responses complete in order of server/network speed, not request order.
- Naive "await then set state" shows the last response to arrive, which may be stale.
- Latest-wins with an id: `const id = ++latest; await ...; if (id !== latest) return;`.
- Latest-wins with abort: `current?.abort(); current = new AbortController();` then pass `current.signal`; ignore `AbortError`.
- Abort saves network work; an `aborted`/id check before writing state guarantees correctness.
- React: abort or flag in effect cleanup.
- Debounce reduces requests; it does not remove the race. Do not use latest-wins for writes.

## Key takeaways {#key-takeaways}

- Concurrent requests race; arrival order is not request order.
- The fix is to decide which response is allowed to update state, not to hope for good timing.
- Request ids work with any promise; AbortController also stops the wasted work.
- Check staleness after the last await, right before writing state.
- Latest-wins suits reads that replace each other; writes need queueing or versioning.
