---
summary: A stale request is one whose answer is no longer wanted by the time it arrives, or one that duplicates a request already in flight. You will learn how to detect and ignore stale responses, how to share one in-flight request between many callers, and how these techniques fit with cancellation.
difficulty: intermediate
minutes: 45
objectives:
  - Define a stale request and identify the situations that produce one
  - Ignore stale responses using generation counters, mounted flags and input comparison
  - Implement in-flight request deduplication with a Map of promises and explain its cleanup
  - Choose between ignoring, cancelling and deduplicating for a given UI scenario
  - Avoid the bugs that dedup and staleness checks introduce, such as cached failures and shared aborts
---

## Introduction

Frontend code starts requests in response to things that keep changing: the user's input, the current route, which tab is open, whether a component is still on screen. By the time a response arrives, the thing that caused it may have changed. A **stale request** is one whose result no longer matches the current state of the UI. Applying its result shows wrong data; applying it after a component has gone wastes work and can trigger warnings.

There is a second kind of waste. Five components on a page all need the current user, and each calls `getUser()` on mount. Five identical requests go out for one answer. Those requests are not stale in the "too late" sense, but they are redundant.

**Stale request handling** is the set of techniques that deal with both problems:

- **Ignoring stale responses**: let the request finish but refuse to apply its result.
- **Cancelling**: stop the request with AbortController ([[b3-abort-controller]]).
- **Deduplicating**: make identical concurrent requests share one network call.

The ordering problem, where an old response overwrites a newer one, is covered in depth in [[b3-race-conditions-fetch]]. This lesson focuses on the general staleness check and on deduplication.

## Before you start

- **Promises** — a promise can be awaited by many callers. See [[b1-promises]].
- **Closures** — staleness checks rely on values captured per call. See [[b1-closures]].
- **AbortController** — see [[b3-abort-controller]].
- **Fetch errors** — see [[b3-fetch-error-handling]].

## The intuition

Think of a restaurant kitchen. If a customer changes an order, the cook can either stop cooking the old dish (cancel) or finish it and throw it away instead of serving it (ignore). If three waiters put in the same order for the same table at the same moment, a sensible kitchen cooks it once and serves it to all three (deduplicate). Each strategy fits a different situation, and a kitchen uses all three.

## Ignoring stale responses {#b3-ignore-stale-responses}

**Ignoring a stale response** means letting a request complete but discarding its result because the conditions that started it have changed. It is the simplest form of staleness handling and the most general: it works with any promise, any library and any API, whether or not it supports cancellation.

The technique always has the same shape: capture something that identifies "the situation when I started", await, then compare with "the situation now" before applying the result.

### Three ways to capture the situation

**A generation counter.** A shared number increments each time a new request starts; each request remembers its own number.

```js title="generation.js"
let generation = 0;
let profile = null;

function fakeLoad(userId, ms) {
  return new Promise((r) => setTimeout(() => r({ userId, name: `user ${userId}` }), ms));
}

async function showProfile(userId, ms) {
  const mine = ++generation;
  const data = await fakeLoad(userId, ms);
  if (mine !== generation) {
    console.log('stale, dropped', data.name);
    return;
  }
  profile = data;
  console.log('applied', data.name);
}

showProfile(1, 200);
showProfile(2, 50);
await new Promise((r) => setTimeout(r, 250));
console.log('profile is', profile.name);
```

```output
applied user 2
stale, dropped user 1
profile is user 2
```

**A comparison with current input.** If the request was made for a value that is still visible, compare directly: `if (data.userId !== currentUserId) return;`. This is the most readable check when the response carries its own key, and it stays correct even if the user switches away and back.

**A liveness flag.** Something that becomes false when the owner goes away: an effect's `let ignore = false` set to `true` in cleanup, or `signal.aborted` from the controller aborted on unmount. In React this is the standard way to avoid applying data to an effect that has been cleaned up; see [[b4-effect-cleanup]].

### Where to check

The check belongs **after the last `await`** and **immediately before the side effect** (state update, DOM write, navigation). Any `await` between the check and the effect reopens the window in which the situation can change. If a handler does several awaits, check after each one that is followed by an effect.

### What ignoring does not do

Ignoring saves correctness, not resources. The request still uses a connection, the server still does the work, the body is still downloaded and parsed. For large responses or busy servers, add cancellation on top. And ignoring a *write* request's result does not mean the write did not happen; it did, and you have just chosen not to look at the answer.

> [!TIP] Ignore for correctness, abort for efficiency
> A reliable recipe: abort the old request so the network stops, and still check staleness before writing state, because an abort that lands after the body was read changes nothing.

## Request deduplication {#b3-request-deduplication}

**Request deduplication** means that when several callers ask for the same resource while a request for it is already in flight, they all receive the result of that one request instead of each sending their own. The key observation is that a promise can be awaited any number of times; every awaiter gets the same settled value.

### The in-flight map

Keep a `Map` from a request key to the pending promise. If a key is present, return the existing promise; otherwise start the request, store it, and remove it when it settles.

```js title="dedupe.js"
let calls = 0;
function getUser(id) {
  calls++;
  return new Promise((r) => setTimeout(() => r({ id, name: 'Ada' }), 50));
}

const inFlight = new Map();
function dedupedGetUser(id) {
  const key = `user:${id}`;
  if (inFlight.has(key)) return inFlight.get(key);
  const p = getUser(id).finally(() => inFlight.delete(key));
  inFlight.set(key, p);
  return p;
}

const [a, b, c] = await Promise.all([dedupedGetUser(7), dedupedGetUser(7), dedupedGetUser(8)]);
console.log(calls, a === b, a.name, c.id);

await dedupedGetUser(7); // the first request finished, so this one is new
console.log(calls);
```

```output
2 true Ada 8
3
```

Three calls produced two requests: the two calls for user 7 shared one promise, so `a === b` is the very same object. After that promise settled, `finally` removed the key, so the next call for user 7 made a fresh request.

Three design choices in those few lines:

- **The key** must capture everything that changes the response: URL, method, query string, relevant headers, the logged-in user. Two requests with the same URL but different auth are not duplicates.
- **Removing in `finally`** means a failed request is not remembered. Without it, one network blip would make every later caller receive the same rejection forever.
- **Only in-flight requests are shared.** This is deduplication, not caching. Keeping results after they settle, with an expiry, turns the map into a cache, which brings invalidation questions.

### Deduplication and cancellation do not mix naively

If caller A aborts, should the shared request stop? Not if callers B and C still want it. Two common answers: do not pass any single caller's signal to the shared request (each caller can stop *waiting* by racing its own signal against the promise), or count subscribers and abort the shared request only when the last one leaves. Libraries such as TanStack Query implement the second approach.

### Shared objects

Every caller receives the same object. If one caller mutates it (`user.name = '...'`), the others see the change. Treat deduplicated results as read-only, or clone them per caller.

### Deduplicating writes

For writes the motivation is different: a double-clicked "Pay" button must not charge twice. Client-side deduplication (disable the button, or return the in-flight promise for the same form submission) helps, but the reliable protection is on the server with an **idempotency key**: the client sends a unique id per intended operation, and the server performs it at most once.

## Choosing a strategy

| Situation | Strategy |
|---|---|
| New input replaces the old question (search, filters) | Latest-wins: abort and check ([[b3-latest-request-wins]]) |
| Component unmounts or route changes | Abort in cleanup; check liveness before writing |
| Many components need the same data at once | Deduplicate in-flight requests |
| Library cannot cancel | Ignore stale responses |
| Repeated submissions of a write | Disable UI, deduplicate, and use idempotency keys server-side |

## In real systems

Data-fetching libraries build all three techniques in. TanStack Query and SWR deduplicate by query key, store results per key so a late response for an old key never shows for a new one, and pass an abort signal to the query function. Next.js deduplicates identical `fetch` calls during one server render. Even if you use such a library, knowing the mechanics explains its options (`staleTime`, `dedupingInterval`) and its bugs.

## Common mistakes

**Caching failures.** Forgetting to remove the key on rejection makes every later call fail. Clean up in `finally`.

**A key that is too coarse.** Keying on URL alone and sharing results between users or between `GET` and `POST`.

**Letting one caller abort for everyone.** Passing the first caller's signal into the shared request.

**Checking staleness, then awaiting again.** The situation can change during that second await.

**Treating ignored writes as not happened.** The server still processed them.

## Interview perspective

**"Five components request the current user on load. How do you avoid five requests?"** An in-flight promise map keyed by request, cleaned up in `finally`; mention the key design, failure cleanup, shared-object mutation and how cancellation interacts.

**"Ignore or cancel?"** Ignore for correctness with any API; cancel to save resources when the API supports it; usually both.

**Follow-up: "How is this different from a cache?"** Dedup shares a request only while it is pending; a cache keeps results afterwards and must decide when they expire.

## Practice

1. Extend `dedupedGetUser` to accept `{ signal }` so a caller can stop waiting without cancelling the shared request.
2. Add subscriber counting so the shared request is aborted when every caller has aborted.
3. Make a version that keeps results for 5 seconds after they settle, and list the new bugs that become possible.

```quiz
Q: In the dedup map, why is the key deleted in `finally` instead of only after success?
- [ ] To make successful requests faster
- [x] So a failed request is not handed to every future caller
- [ ] Because `then` cannot access the key
- [ ] To abort the request on error
> If the key stayed after a rejection, every later call would return the same rejected promise and never retry. `finally` runs on both outcomes, so the map only ever holds pending requests.
```

```quiz
Q: A response handler checks `if (gen !== current) return`, then awaits `res.json()`, then sets state. What is wrong?
- [ ] Nothing, the check already ran
- [x] A newer request can start during `res.json()`, so the check must come after that await
- [ ] `res.json()` cannot be awaited after a check
- [ ] The generation must be compared with `>=`
> The check is only valid for the moment it runs. Any await between it and the state update reopens the window, so check after the last await.
```

## Quick revision {#quick-revision}

- Stale request: its result no longer matches current UI state. Redundant request: duplicates one in flight.
- Ignore: capture a generation, input or liveness flag; after the last await, compare before writing.
- Ignoring keeps correctness but not resources; add abort for efficiency.
- Dedup: `Map<key, Promise>`; return existing promise; delete in `finally`.
- Key must include everything that changes the response (method, URL, params, user).
- Dedup is not caching; shared results should be read-only; one caller's abort must not cancel others.
- Writes: idempotency keys on the server.

## Key takeaways {#key-takeaways}

- Staleness is checked by comparing the situation at start with the situation now, right before the side effect.
- Ignoring, cancelling and deduplicating solve different problems and are often combined.
- A promise can be shared by many awaiters, which makes in-flight dedup a few lines of code.
- Clean up dedup entries on failure, and design keys and cancellation carefully.
- None of these client techniques undo server-side writes.
