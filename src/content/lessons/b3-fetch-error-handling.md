---
summary: A fetch call can fail in several different ways, and only some of them reject the promise. You will learn to tell network failures from HTTP errors, check status correctly, read error bodies, and build one error-handling layer that retries only what is safe to retry.
difficulty: intermediate
minutes: 45
objectives:
  - Explain which failures make fetch() reject and which fulfil with an unsuccessful Response
  - Distinguish TypeError, AbortError and TimeoutError rejections and react to each correctly
  - Check response.ok and status ranges, and read the error body before throwing
  - Design a fetch wrapper that throws typed errors and retries only transient, idempotent failures
  - Debug "Failed to fetch" and "Unexpected token '<'" errors from symptoms
---

## Introduction

A request can go wrong at many points. The device may be offline. The server's name may not resolve. The browser may refuse to hand over a cross-origin response. The user may navigate away and the request is cancelled. The server may answer, but with `404 Not Found`, `401 Unauthorized` or `503 Service Unavailable`. Or it may answer `200 OK` with an HTML error page where your code expected JSON.

`fetch` sorts these into two very different channels. Problems that prevent a usable HTTP response from arriving **reject** the promise. Problems the server reports with a status code **fulfil** the promise with a normal `Response`, and it is up to you to notice. Code written as if every failure lands in `catch` silently treats a 500 as success, then crashes later on missing data, far from the cause.

This lesson teaches the two channels separately — [[b3-fetch-network-errors|network versus HTTP errors]] and [[b3-fetch-ok-status|status checking]] — and then combines them into one wrapper you can use in an application. It builds directly on [[b3-fetch]].

## Before you start

- **The fetch call and the `Response` object** — `ok`, `status` and the body methods. See [[b3-fetch]].
- **Promises, `async`/`await` and `try`/`catch`** — how a rejection becomes a thrown exception. See [[b1-promises]] and [[b1-async-await]].
- **HTTP status codes** — what the 2xx, 3xx, 4xx and 5xx classes mean. See [[b3-http-status-codes]].
- **Cancellation** helps for the abort cases. See [[b3-abort-controller]].

## The intuition

Think of phoning a shop. If the line is dead, the number does not exist or you hang up, **the call never connected**. That is a rejection: there is nobody's answer to interpret. If someone picks up and says "we don't have that item" or "we're closed", **the call worked**: you got a clear answer, it just is not the one you wanted. That is a fulfilled promise with `ok: false`.

The phone company is right not to treat "we're closed" as a broken line: the conversation happened, and the shop told you something specific. Likewise `fetch` hands you every response it received, including the error ones, because they carry information (a status, often a message body) you may need. Turning a "no" into an exception is an application decision.

## Network vs HTTP Errors {#b3-fetch-network-errors}

A **network error** in the Fetch sense is any failure that leaves the browser without a response it can give your code. An **HTTP error** is a complete response whose status code signals failure (4xx or 5xx). `fetch` rejects for the first and fulfils for the second.

What causes a rejection:

| Cause | Rejection | Typical message (varies by browser) |
|---|---|---|
| Offline, DNS failure, connection refused or reset, TLS error | `TypeError` | Chrome: "Failed to fetch"; Firefox: "NetworkError when attempting to fetch resource."; Safari: "Load failed" |
| CORS check failed (missing or wrong `Access-Control-Allow-*` headers) | `TypeError` | Same generic messages; details only in the DevTools console |
| Blocked by Content Security Policy, mixed content (HTTP from an HTTPS page), or `mode: 'same-origin'` violated | `TypeError` | Generic |
| Invalid request: bad URL, GET with a body, forbidden method | `TypeError` | Specific, thrown before sending |
| Aborted with an `AbortController` | `DOMException` named `AbortError` | "The user aborted a request." or similar |
| `AbortSignal.timeout(ms)` fired | `DOMException` named `TimeoutError` | |
| `redirect: 'error'` and the server redirected | `TypeError` | |

Two points about this table matter in practice. First, **almost everything is a `TypeError` with a vague message**. Your code cannot tell a CORS failure from an unplugged cable. This is deliberate: if a page could read the reason a cross-origin request failed, it could scan the user's internal network ("connection refused" versus "CORS failure" reveals whether a host exists). The real reason appears only in the DevTools console and Network panel, for the developer, not the page. Second, the messages differ between browsers, so **never branch on `error.message`**. Branch on `error.name`.

Here is the classification you can do reliably, using requests that fail without needing a network:

```js title="rejections.js"
async function attempt(label, promise) {
  try {
    await promise;
    console.log(label, '-> fulfilled');
  } catch (e) {
    console.log(label, '->', e.name);
  }
}

async function main() {
  await attempt('invalid URL', fetch('not a url'));

  const controller = new AbortController();
  controller.abort();
  await attempt('aborted', fetch('https://example.com', { signal: controller.signal }));

  // An HTTP error status is not a rejection. A constructed Response stands in
  // for what a server would send.
  await attempt('HTTP 500', Promise.resolve(new Response('boom', { status: 500 })));
}
main();
```

```output
invalid URL -> TypeError
aborted -> AbortError
HTTP 500 -> fulfilled
```

This runs in Node 22 without network access: the invalid URL fails during request construction, and the pre-aborted signal rejects before anything is sent. In a browser the same names appear.

What each case should make your application do differs:

- **`AbortError`** usually means *your own code* cancelled the request (the component unmounted, the user typed another character). It is not a failure to show the user. Ignore it, or return silently.
- **`TimeoutError`** means the server was too slow. Treat it as transient: report "taking too long" and perhaps retry.
- **`TypeError`** from a network failure is also often transient, so a retry for idempotent requests is reasonable. But if it happens every time on one endpoint, suspect CORS or CSP and look at the console. Check `navigator.onLine` to tell the user they appear to be offline, keeping in mind that `true` only means a network interface is up, not that the internet is reachable.

The other side, HTTP errors, never reach `catch` unless you put them there. A request that returned 500 has `ok: false`, a status, headers and usually a body. The next section is about handling those.

> [!IMPORTANT] A rejection does not mean the server did nothing
> A request can reach the server, be processed, and still reject in the browser: the connection drops before the response arrives, or the CORS check fails on the response. So a rejected `POST` may have created the order. That is why retrying non-idempotent requests is dangerous, and why payment APIs use idempotency keys.

## response.ok & Status Checking {#b3-fetch-ok-status}

**`response.ok`** is a boolean that is `true` exactly when `response.status` is between 200 and 299 inclusive. It is the simplest correct test for "did the server say this worked?". **Status checking** means reading `ok` or `status` after every `fetch`, before trusting the body, and converting unsuccessful statuses into something your code handles deliberately.

```js title="ok-values.js"
for (const status of [200, 201, 204, 299, 304, 400, 401, 404, 500, 503]) {
  const body = [204, 304].includes(status) ? null : '';
  const res = new Response(body, { status });
  console.log(status, res.ok);
}
```

```output
200 true
201 true
204 true
299 true
304 false
400 false
401 false
404 false
500 false
503 false
```

(`204` and `304` are created with a `null` body because those statuses may not carry one; the constructor throws otherwise.)

Some statuses need a closer look than `ok` alone gives:

- **Redirects (3xx)** are normally followed automatically (`redirect: 'follow'`), so you see the final response, not the 301. `response.redirected` and `response.url` tell you it happened. A common case: an expired session makes the API redirect to an HTML login page, the final status is 200, `ok` is `true`, and `json()` fails with a `SyntaxError`. Checking `Content-Type` catches it.
- **`304 Not Modified`** usually never reaches your code: the browser's HTTP cache turns a 304 into the cached 200 response. You see a raw 304 only if you sent your own conditional headers such as `If-None-Match`.
- **`204 No Content`** has `ok: true` and no body; calling `json()` on it rejects.
- **`401` versus `403`**: 401 means "who are you?" (log in again, refresh a token), 403 means "I know who you are and the answer is no". They need different UI.
- **`429 Too Many Requests`** and **`503`** may include a `Retry-After` header telling you when to retry. Cross-origin, that header is readable only if the server lists it in `Access-Control-Expose-Headers`.

The body of an error response is valuable. APIs typically return details such as `{"error":"email already registered"}` or the standard `application/problem+json` format (RFC 9457) with `title` and `detail` fields. Read it before throwing, and read it as text first because a gateway in front of the API might answer with HTML:

```js title="check-status.js"
class HttpError extends Error {
  constructor(response, body) {
    super(`HTTP ${response.status}`);
    this.name = 'HttpError';
    this.status = response.status;
    this.body = body;
  }
}

async function parseOrThrow(response) {
  const type = response.headers.get('Content-Type') ?? '';
  const text = await response.text();
  const body = type.includes('json') && text ? JSON.parse(text) : text;
  if (!response.ok) throw new HttpError(response, body);
  return body;
}

async function main() {
  const replies = [
    Response.json({ id: 1 }),
    Response.json({ detail: 'email already registered' }, { status: 409 }),
    new Response('<h1>Bad Gateway</h1>', {
      status: 502, headers: { 'Content-Type': 'text/html' } }),
  ];
  for (const r of replies) {
    try {
      console.log('ok:', await parseOrThrow(r));
    } catch (e) {
      console.log(e.name, e.status, JSON.stringify(e.body));
    }
  }
}
main();
```

```output
ok: { id: 1 }
HttpError 409 {"detail":"email already registered"}
HttpError 502 "<h1>Bad Gateway</h1>"
```

The order is deliberate: read the body once as text, decide how to parse it from `Content-Type`, then decide success or failure from `ok`. Reading first means the error carries the server's explanation; parsing by content type means an HTML 502 page does not cause a confusing `SyntaxError` that hides the real 502. A subclass of `Error` with a `status` lets callers branch with `if (e instanceof HttpError && e.status === 409)` instead of parsing messages.

> [!MISTAKE] Checking only for 200
> `if (res.status === 200)` treats `201 Created` and `204 No Content` as failures. Use `res.ok` for "any success", and compare specific statuses only when you need to act on them.

## Putting it together: one error-handling layer

Applications should handle errors in one place. The wrapper below classifies every outcome, retries only what is safe, and gives callers typed errors. It runs here with a scripted fake transport so the retry behaviour is visible; in a page you would pass `fetch`.

```js title="robust-fetch.js"
class HttpError extends Error {
  constructor(status, body) {
    super(`HTTP ${status}`);
    this.name = 'HttpError';
    this.status = status;
    this.body = body;
  }
}

const RETRYABLE_STATUS = new Set([408, 429, 500, 502, 503, 504]);
const IDEMPOTENT = new Set(['GET', 'HEAD', 'PUT', 'DELETE', 'OPTIONS']);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function robustFetch(transport, url, init = {}, { retries = 2, baseDelay = 100 } = {}) {
  const method = (init.method ?? 'GET').toUpperCase();
  const canRetry = IDEMPOTENT.has(method);

  for (let attempt = 0; ; attempt++) {
    let response;
    try {
      response = await transport(url, init);
    } catch (e) {
      if (e.name === 'AbortError') throw e;          // caller cancelled: never retry
      if (!canRetry || attempt === retries) throw e;
      console.log(`  attempt ${attempt + 1}: ${e.name}, retrying`);
      await sleep(baseDelay * 2 ** attempt);
      continue;
    }
    if (response.ok) return response.status === 204 ? null : response.json();

    const body = await response.text();
    if (canRetry && RETRYABLE_STATUS.has(response.status) && attempt < retries) {
      console.log(`  attempt ${attempt + 1}: HTTP ${response.status}, retrying`);
      await sleep(baseDelay * 2 ** attempt);
      continue;
    }
    throw new HttpError(response.status, body);
  }
}

// Each call to the fake transport takes the next scripted outcome.
function scripted(outcomes) {
  return async () => {
    const next = outcomes.shift();
    if (next instanceof Error) throw next;
    return next;
  };
}

async function main() {
  console.log('flaky GET:');
  const flaky = scripted([
    new TypeError('Failed to fetch'),
    new Response('', { status: 503 }),
    Response.json({ items: 3 }),
  ]);
  console.log(await robustFetch(flaky, '/api/items'));

  console.log('POST that fails once:');
  try {
    await robustFetch(scripted([new Response('', { status: 503 })]), '/api/orders',
      { method: 'POST' });
  } catch (e) {
    console.log(e.name, e.status);
  }

  console.log('GET 404:');
  try {
    await robustFetch(scripted([new Response('missing', { status: 404 })]), '/api/x');
  } catch (e) {
    console.log(e.name, e.status, e.body);
  }
}
main();
```

```output
flaky GET:
  attempt 1: TypeError, retrying
  attempt 2: HTTP 503, retrying
{ items: 3 }
POST that fails once:
HttpError 503
GET 404:
HttpError 404 missing
```

The decisions encoded here are the important part:

- **Abort is never retried.** It came from your own code; retrying would undo the cancellation.
- **Only idempotent methods are retried.** A `POST` that failed with 503 may or may not have been processed; the wrapper reports it instead of risking a duplicate order. (To retry POSTs safely, the server must support an idempotency key header.)
- **Only transient statuses are retried.** 408, 429 and 5xx may succeed later; 400, 401, 403, 404 and 409 will fail the same way every time, so retrying wastes requests.
- **Exponential backoff** (100 ms, then 200 ms) avoids hammering a struggling server. Production code adds random jitter so thousands of clients do not retry in lockstep, and honours `Retry-After` when present.

```mermaid title="How the wrapper classifies an outcome"
flowchart TD
    A["await fetch()"] -->|rejects| B{"error.name"}
    B -->|AbortError| C["rethrow, no retry"]
    B -->|"TypeError / TimeoutError"| D{"idempotent and retries left?"}
    A -->|fulfils| E{"response.ok?"}
    E -->|yes| F["parse body, return"]
    E -->|no| G{"retryable status, idempotent, retries left?"}
    D -->|yes| H["back off, try again"]
    D -->|no| I["throw network error"]
    G -->|yes| H
    G -->|no| J["throw HttpError with body"]
```

## In real systems

Data libraries encode the same rules. TanStack Query retries failed queries three times with exponential backoff by default but does not retry mutations; you supply the `queryFn`, and it is your `queryFn` that must throw on `!res.ok`, because the library only sees rejections. Axios rejects on non-2xx by default, which is why teams moving from Axios to `fetch` often ship bugs where 500s are treated as success.

User interfaces map errors to messages by class: offline or timeout ("Check your connection — retrying"), 401 (redirect to login or refresh the token, then retry once), 403 ("You don't have access"), 404 (an empty or not-found state), 409 or 422 (show the server's validation message next to the field), 5xx ("Something went wrong on our side"). Error-monitoring tools should receive HTTP errors with method, URL and status, but not response bodies that may contain personal data.

## Common mistakes

**Assuming `catch` sees HTTP errors.** Without an `ok` check, a 500 flows into `res.json()` and either returns an error object your UI renders as data, or throws a `SyntaxError` on an HTML page.

**Parsing before checking.** Calling `json()` first turns a clear "502 Bad Gateway" into "Unexpected token '<'". Check status and content type, then parse.

**Showing an error for an aborted request.** When a search box aborts the previous query, the old request rejects with `AbortError`. Ignore that name.

**Branching on the error message.** "Failed to fetch", "Load failed" and "NetworkError…" are the same failure in different browsers. Use `error.name`, `instanceof` and your own error classes.

**Retrying everything.** Retrying 4xx responses or POSTs causes duplicate side effects and wasted load. Retry only transient failures of idempotent requests.

**Trying to debug CORS from code.** The page cannot see why a CORS request failed. Open the console and the Network panel, read the message, and fix the server's headers.

## Interview perspective

**"Does `fetch` reject on a 404?"** No. Explain the two channels, list what rejects (network, CORS, CSP, invalid request, abort, timeout), and show the `if (!res.ok)` pattern. Mention that Axios behaves differently.

**"Why is a CORS failure indistinguishable from a network failure in JavaScript?"** To prevent cross-origin information leaks: distinct errors would let a page probe hosts and ports on the user's network. The details go to DevTools only.

**"Design retry logic for a fetch client."** Good answers mention idempotency, retryable status codes, backoff with jitter, `Retry-After`, a maximum attempt count, never retrying aborts, and idempotency keys for POSTs.

**Follow-up: "A POST rejected with TypeError. Did the server process it?"** You cannot know. The request may have been processed and the response lost. Make the operation idempotent or query its state before retrying.

## Practice

1. Extend `robustFetch` to honour a numeric `Retry-After` header (seconds) on 429 and 503, capped at 10 seconds.
2. Add jitter: wait a random time between 0 and `baseDelay * 2 ** attempt`. Why does full jitter spread load better than a fixed delay?
3. Write `classify(error)` returning `'aborted' | 'timeout' | 'network' | 'http-client' | 'http-server'` and the user-facing message for each.
4. An API sometimes redirects expired sessions to `/login` (HTML, status 200). Change `parseOrThrow` so this produces a clear "session expired" error.

```quiz
Q: Which of these makes the fetch promise reject?
- [ ] The server responds 404 Not Found
- [ ] The server responds 500 with a JSON error body
- [x] The cross-origin response lacks an Access-Control-Allow-Origin header
- [ ] The server responds 204 No Content
> A CORS failure means the browser will not give the response to the page, so `fetch` rejects with a `TypeError`. The other three are complete HTTP responses: the promise fulfils, with `ok` false for 404 and 500 and true for 204.
```

```quiz
Q: A search box aborts the previous request whenever the user types. What should the error handler do with `AbortError`?
- [x] Ignore it, because the application cancelled the request on purpose
- [ ] Retry the request with backoff
- [ ] Show "network error" to the user
- [ ] Treat it like a 500
> An `AbortError` is the expected result of your own cancellation. Retrying would resurrect a stale query, and showing an error would alarm the user about something that is working as designed.
```

```quiz
Q: Why should a generic retry wrapper avoid retrying a failed POST by default?
- [ ] Browsers forbid sending a POST twice
- [x] The first attempt may have been processed even though the client saw a failure, so a retry can duplicate the side effect
- [ ] POST responses cannot have a status code
- [ ] fetch caches POST requests
> A connection can drop after the server committed the change. GET, PUT and DELETE are idempotent, so repeating them is harmless; POST generally is not, unless the API supports idempotency keys.
```

## Quick revision {#quick-revision}

- Two channels: rejection = no usable response; fulfilment with `ok: false` = HTTP error status.
- Rejections: `TypeError` (offline, DNS, TLS, CORS, CSP, mixed content, invalid request, `same-origin` mode, `redirect: 'error'`), `AbortError` (cancelled), `TimeoutError` (`AbortSignal.timeout`).
- Network-error messages differ by browser and hide the cause on purpose; branch on `error.name`, debug in DevTools.
- `ok` is true for 200–299 only. 3xx are usually followed already; 304 usually becomes the cached 200; 204 has no body.
- Read error bodies (as text first), parse by `Content-Type`, throw a typed `HttpError` with `status` and `body`.
- Retry only idempotent methods, only on network errors, timeouts, 408, 429 and 5xx; back off exponentially with jitter; respect `Retry-After`; never retry aborts.
- A rejected POST may still have been processed.

## Key takeaways {#key-takeaways}

- `fetch` rejects only when there is no response to give you; every HTTP status, good or bad, fulfils.
- Check `response.ok` (or the specific status) before using the body, every time, ideally in one shared wrapper.
- The error body usually explains the failure; read it and attach it to the error you throw.
- Distinguish aborts, timeouts, network failures, client errors and server errors, because each needs a different reaction.
- Retries must respect idempotency; otherwise error handling creates duplicate side effects.
