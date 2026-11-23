---
summary: XMLHttpRequest was the browser's original API for HTTP from JavaScript; fetch replaced it with promises and streams. You will learn how each works, the real differences in errors, credentials, progress and environments, and when XHR is still the better tool.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the XMLHttpRequest event model, readyState and how it reports errors
  - Translate an XHR request into an equivalent fetch call and back
  - Compare fetch and XHR on error handling, credentials, progress, cancellation, timeouts and streaming
  - Choose XHR for upload progress and fetch for everything else, and justify the choice
---

## Introduction

Before 2015 there was one way for a web page to make an HTTP request from JavaScript: **`XMLHttpRequest`** (XHR). Microsoft introduced its ancestor in Internet Explorer 5 in 1999 for Outlook Web Access; other browsers copied it, and in 2005 the term "Ajax" (Asynchronous JavaScript and XML) named the style of application it enabled — Gmail, Google Maps, pages that update without reloading. Despite the name, XHR handles any data, not only XML, and any protocol the browser supports, not only HTTP.

XHR was designed before promises existed in JavaScript. It reports progress through events on a mutable object, and its behaviour accumulated flags and quirks over fifteen years. The **Fetch API** (shipped in Chrome 42 and Firefox 39 in 2015, Safari 10.1 in 2017) redesigned the same capability around promises, immutable request and response values, and streams, and it defines the networking model that the rest of the platform (including XHR itself, in today's specifications) is described in terms of.

You will meet XHR in older codebases, in libraries such as Axios (whose browser adapter uses XHR by default), and in interviews. More practically, XHR still has one feature fetch lacks: **upload progress events**. This lesson explains both APIs well enough to translate between them and to choose.

## Before you start

- **fetch basics**: `Response`, `ok`, body methods, credentials. See [[b3-fetch]] and [[b3-fetch-error-handling]].
- **Callbacks versus promises.** See [[b1-sync-vs-async-callbacks]] and [[b1-promises]].
- **DOM events and listeners**, since XHR reports everything through events. See [[b3-dom-events]].

## The intuition

XHR is like a **form you fill in at a counter and then watch**: you create the object, set fields on it (`open`, headers, `responseType`), hand it over with `send()`, and then the clerk keeps calling out updates — "received headers", "loading", "done" — by changing a status on the same form. All the information lives on that one mutable object, and you learn about changes by listening for events.

fetch is like **ordering online**: you submit a complete order (a `Request`) and receive a single receipt that resolves later (a promise of a `Response`). The response is a separate, read-only object; the body arrives as a stream you open when you choose. Composition is easy because promises chain and `await` reads like synchronous code.

## How XMLHttpRequest works

A complete XHR GET for JSON:

```js
function getJson(url, onDone) {
  const xhr = new XMLHttpRequest();
  xhr.open('GET', url);                 // method, URL; async by default
  xhr.responseType = 'json';            // parse for me
  xhr.setRequestHeader('Accept', 'application/json');
  xhr.timeout = 5000;                   // milliseconds; 0 = none

  xhr.onload = () => {                  // fires for ANY completed response, 404 included
    if (xhr.status >= 200 && xhr.status < 300) onDone(null, xhr.response);
    else onDone(new Error(`HTTP ${xhr.status}`));
  };
  xhr.onerror = () => onDone(new Error('Network error'));   // status is 0 here
  xhr.ontimeout = () => onDone(new Error('Timed out'));
  xhr.send();                           // body goes here for POST
  return () => xhr.abort();             // caller can cancel
}
```

XHR exists only in browsers and Web Workers, so this fragment is not run here. Its structure shows XHR's model. You configure the object, then `send()`. The object moves through `readyState` values: `0` UNSENT, `1` OPENED, `2` HEADERS_RECEIVED, `3` LOADING (body arriving), `4` DONE. The old way to react was a `readystatechange` handler checking `xhr.readyState === 4`; the `load`, `error`, `timeout`, `abort`, `progress` and `loadend` events are clearer.

Notice that XHR and fetch agree on the main error rule. `load` fires for a 404 or 500, exactly as fetch fulfils for them; `error` fires only for network-level failures, CORS refusals included, and then `xhr.status` is `0`. Every XHR wrapper therefore contains the same `status >= 200 && status < 300` check that fetch code writes as `res.ok`.

`responseType` chooses how `xhr.response` is delivered: `''` or `'text'` (a string), `'json'`, `'blob'`, `'arraybuffer'`, or `'document'` (a parsed HTML or XML `Document`, which fetch has no direct equivalent for; with fetch you would call `new DOMParser().parseFromString(await res.text(), 'text/html')`).

XHR also supports **synchronous** requests with `xhr.open('GET', url, false)`. The calling thread stops until the response arrives. On the main thread that freezes the page, so browsers deprecate it there, warn in the console, and refuse to combine it with `responseType` or `timeout`. Its last legitimate home is inside Web Workers. fetch has no synchronous form.

## The same requests in both APIs

| Task | XMLHttpRequest | fetch |
|---|---|---|
| Start a GET | `xhr.open('GET', url); xhr.send()` | `fetch(url)` |
| Send JSON | `setRequestHeader('Content-Type', 'application/json'); send(JSON.stringify(data))` | `{ method: 'POST', headers: {...}, body: JSON.stringify(data) }` |
| Get parsed JSON | `responseType = 'json'`, then `xhr.response` | `await res.json()` |
| Check success | `xhr.status` 200–299 in `onload` | `res.ok` |
| Network error | `onerror`, `status === 0` | promise rejects with `TypeError` |
| Read a header | `xhr.getResponseHeader('ETag')` | `res.headers.get('ETag')` |
| Cookies cross-origin | `xhr.withCredentials = true` | `credentials: 'include'` |
| Timeout | `xhr.timeout = 5000` | `signal: AbortSignal.timeout(5000)` |
| Cancel | `xhr.abort()` | `controller.abort()` |
| Download progress | `onprogress` with `loaded`/`total` | read `res.body` and count bytes |
| Upload progress | `xhr.upload.onprogress` | not available |

A promise wrapper around XHR, which is what libraries did before fetch, makes the correspondence concrete:

```js
function xhrRequest(method, url, body) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open(method, url);
    xhr.onload = () => resolve({
      ok: xhr.status >= 200 && xhr.status < 300,
      status: xhr.status,
      text: xhr.responseText,
    });
    xhr.onerror = () => reject(new TypeError('Network request failed'));
    xhr.send(body ?? null);
  });
}
```

That is essentially how the fetch "polyfills" for old browsers worked: same semantics, built on XHR events.

## The differences that matter

**Programming model.** fetch returns promises, so it composes with `async`/`await`, `Promise.all` and `try`/`catch`. XHR uses events on a mutable object; sequencing several requests leads to nested callbacks unless you wrap it as above.

**Credentials.** XHR has a boolean, `withCredentials`, default `false`. Same-origin requests always include cookies; `true` adds them cross-origin. fetch's `credentials` has three values, and `'omit'` can exclude cookies even for same-origin requests, which XHR cannot do. Both need the same server-side CORS headers (`Access-Control-Allow-Credentials: true` and a specific origin).

**Progress.** XHR fires `progress` events for the download (`xhr.onprogress`) and, separately, for the upload (`xhr.upload.onprogress`), each with `loaded`, `total` and `lengthComputable`. fetch can measure download progress by reading the body stream ([[b3-fetch-streaming]]), but it has no way to observe how much of a request body has been sent. For a file-upload widget with a percentage bar, XHR is the standard answer. Attaching an `upload` listener on a cross-origin request makes it non-simple, so the browser sends a CORS preflight.

```js
function uploadWithProgress(url, file, onPercent) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', url);
    xhr.upload.onprogress = (e) => {
      if (e.lengthComputable) onPercent(Math.round((e.loaded / e.total) * 100));
    };
    xhr.onload = () => (xhr.status < 300 ? resolve(xhr.response) : reject(xhr.status));
    xhr.onerror = () => reject(new TypeError('Network error'));
    const form = new FormData();
    form.append('file', file);
    xhr.send(form);
  });
}
```

**Timeouts and cancellation.** XHR has a built-in `timeout` and `abort()`, both tied to one object. fetch uses `AbortSignal`, which is more flexible: one controller can cancel many requests, a signal can combine a timeout with user cancellation (`AbortSignal.any([...])`), and the same signal works with event listeners and streams (see [[b3-abort-other-apis]]).

**Streaming.** fetch exposes the body as a `ReadableStream` with backpressure. XHR's `responseText` grows during `readyState` 3, so you can peek at partial text, but the whole body accumulates in memory and binary data cannot be read incrementally.

**Environments.** XHR exists in windows and dedicated or shared workers, not in Service Workers, and not in Node. fetch exists in all of those. Service Workers are built on fetch's `Request` and `Response` objects, which XHR has no equivalent for.

**Request control.** fetch adds options XHR lacks: `cache` modes, `redirect: 'manual' | 'error'`, `mode`, `referrerPolicy`, `integrity`, `keepalive` (send analytics as the page unloads; previously done with `navigator.sendBeacon`) and `priority` hints in browsers that support them.

**What they share.** Underneath, both use the same browser networking: the same HTTP cache, the same connection pool, the same CORS checks, the same forbidden headers. Neither is faster at the network level; any measurable difference comes from how your code processes the body.

```mermaid title="Same network layer, two front doors"
flowchart TD
    X["XMLHttpRequest: events, mutable object"] --> F["Fetch Standard algorithm"]
    Y["fetch(): promises, Request/Response"] --> F
    F --> C["CORS checks, cookies, HTTP cache"]
    C --> N["Network"]
```

## In real systems

New code uses fetch, directly or through a wrapper or data library. XHR survives in three places. Upload widgets that show progress (many file-upload libraries use XHR for this reason). Axios, which uses an XHR adapter by default in browsers; since version 1.7 it also offers a fetch adapter. And legacy code from the jQuery era (`$.ajax` is XHR underneath). When migrating, the classic regression is losing an implicit behaviour: Axios rejects on non-2xx statuses and parses JSON automatically; plain fetch does neither.

## Trade-offs and alternatives

Choose **fetch** by default: cleaner composition, streams, Service Worker support, finer control of credentials, cache and redirects, and availability on servers. Choose **XHR** when you need upload progress, or when maintaining code already built on it. A third option for uploads is the tus protocol or chunked uploads, which send a large file in pieces with fetch and report progress per chunk; it also lets uploads resume after a failure. For server push, neither is ideal: use Server-Sent Events or WebSockets.

## Common mistakes

**Believing fetch rejects on 404 because XHR "errors".** Neither treats HTTP errors as network errors. XHR fires `load` for a 404; fetch fulfils.

**Using synchronous XHR to "wait" for data.** It freezes the page and is deprecated on the main thread. Use `await`.

**Expecting `withCredentials` semantics from fetch.** fetch's default `same-origin` matches XHR's `false`; `include` matches `true`; `omit` has no XHR equivalent.

**Assuming fetch can report upload progress.** It cannot today. Use XHR for that one feature.

**Reading `xhr.response` before `load`.** During loading it is incomplete or `null`, depending on `responseType`.

## Interview perspective

**"Why was fetch introduced if XHR worked?"** Promise-based API, separate immutable `Request`/`Response` objects reusable by Service Workers and the Cache API, streaming bodies, a cleaner options model, and a single specification for all browser fetching.

**"What can XHR do that fetch cannot?"** Upload progress events; synchronous requests (in workers); `responseType: 'document'`; partial `responseText` during loading. Mention that only the first is a good reason to choose it.

**"How does each report a 500?"** Both as a completed response: XHR via `load` with `status` 500, fetch by fulfilling with `ok: false`.

## Practice

1. Rewrite the `getJson` XHR function using fetch and `AbortSignal.timeout`, keeping the same callback interface.
2. Write a `fetch`-compatible function `xhrFetch(url, init)` that returns a promise of a real `Response` built with `new Response(xhr.response, { status, headers })`. What can it not support?
3. Build an upload form that uses XHR for progress and falls back to fetch when progress is not needed.

```quiz
Q: What can XMLHttpRequest do that fetch cannot do today?
- [ ] Send cookies cross-origin
- [ ] Cancel an in-flight request
- [x] Report how many bytes of the request body have been uploaded
- [ ] Bypass CORS
> `xhr.upload.onprogress` reports upload progress; fetch has no equivalent. Both can send credentials and cancel, and neither can bypass CORS because both go through the same browser network layer.
```

```quiz
Q: A cross-origin XHR fails its CORS check. What does your code observe?
- [ ] `onload` with status 403
- [x] `onerror`, with `xhr.status` equal to 0
- [ ] `ontimeout`
- [ ] An exception thrown from `send()`
> Like fetch's `TypeError`, XHR reports a blocked cross-origin response as a network error with no details, so a page cannot learn why the request failed. The cause appears only in DevTools.
```

```quiz
Q: Which fetch `credentials` value behaves like XHR's default `withCredentials = false`?
- [ ] `'omit'`
- [x] `'same-origin'`
- [ ] `'include'`
- [ ] None; XHR never sends cookies by default
> With `withCredentials` false, XHR still sends cookies to its own origin but not cross-origin, which is exactly `same-origin`. `omit` goes further and strips them even for same-origin requests.
```

## Quick revision {#quick-revision}

- XHR (1999, IE5; "Ajax" 2005): mutable object, `open` → configure → `send`, events `load`/`error`/`timeout`/`abort`/`progress`/`loadend`, `readyState` 0–4.
- fetch (2015–2017): promises, immutable `Request`/`Response`, streamed bodies.
- Both: HTTP 4xx/5xx are completed responses; network and CORS failures are errors (`onerror` with status 0, or rejection with `TypeError`).
- Credentials: `withCredentials` boolean vs `credentials` `'omit' | 'same-origin' | 'include'`.
- Only XHR: upload progress (`xhr.upload.onprogress`), synchronous mode (deprecated on main thread), `responseType: 'document'`.
- Only fetch: streams with backpressure, Service Worker and Node availability, `cache`, `redirect`, `mode`, `keepalive`, `AbortSignal` composition.
- Same network layer: same cache, CORS, cookies and performance.

## Key takeaways {#key-takeaways}

- fetch is the modern default; XHR is the historical API it replaced, still present in libraries and legacy code.
- Both treat HTTP error statuses as responses, not failures; wrappers must check status either way.
- The one strong reason to use XHR today is upload progress.
- fetch's design (promises, `Request`/`Response` values, streams, `AbortSignal`) is what makes Service Workers, streaming and server-side reuse possible.
