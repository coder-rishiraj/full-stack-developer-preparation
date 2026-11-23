---
summary: fetch() is the browser's promise-based way to make HTTP requests. You will learn the objects it is built from (Request, Response, Headers), how to send each kind of request, how to read the body, and what the credentials, mode and cache options really change.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what fetch() returns, when its promise rejects and why an HTTP 404 does not reject
  - Build requests with the Request and Headers objects and send GET, POST, PUT and DELETE correctly
  - Read a response body with json(), text(), blob() or arrayBuffer() and explain why a body can be read only once
  - Choose the right credentials, mode and cache options and predict what the browser will send and expose
  - Debug common fetch bugs such as missing Content-Type, unread error bodies and opaque responses
---

## Introduction

Almost every web application talks to a server after the page has loaded. A search box asks for suggestions while you type, a "Save" button sends a form without leaving the page, a dashboard refreshes its numbers every minute. Each of those is an HTTP request started by JavaScript rather than by the browser navigating to a new page.

The **Fetch API** is the standard way to make such requests. Its centre is one global function:

```js
const response = await fetch('/api/items');
```

`fetch(url, options)` starts an HTTP request and returns a **promise** that settles with a `Response` object once the server's status line and headers have arrived. The body is not downloaded yet at that point; you read it afterwards with a second call such as `response.json()`.

That two-step shape, plus a handful of options, is the whole API. The difficulty is in the details that the short form hides: when the promise rejects and when it does not, which cookies are sent, what the browser lets your code see from another origin, and how the HTTP cache is involved. Getting those wrong produces some of the most common frontend bugs: a "successful" request that was really a 500, a logged-in user who appears logged out, a CORS error that no amount of client code can fix.

`fetch` is not part of the JavaScript language (ECMAScript). It is a **Web API** defined by the WHATWG Fetch Standard and provided by the host: every modern browser, Web Workers and Service Workers, and also Node.js (stable since Node 18) and Deno. The browser-specific parts of this lesson, such as cookies, CORS and the HTTP cache, apply only in browsers; Node's `fetch` has no cookie jar and does not enforce CORS.

## Before you start

- **Promises and `async`/`await`** — `fetch` returns a promise and every body method returns another. See [[b1-promises]] and [[b1-async-await]].
- **HTTP requests and responses** — methods, status codes and headers. See [[b3-browser-http]], [[b3-http-status-codes]] and [[b3-http-headers]].
- **Origins** — what makes two URLs "same-origin". See [[b3-same-origin]] and, for the cross-origin rules, [[b3-cors]].
- **JSON** — `JSON.stringify` and `JSON.parse`. See [[b1-json]].

## The intuition

Think of `fetch` as posting a letter and receiving a parcel in reply.

You fill in a **request**: an address (URL), what you want done (the method), some labels on the envelope (headers) and optionally a letter inside (the body). The postal service is the browser: it decides which of your labels it will actually allow, whether to attach your identity card (cookies), and whether the parcel can come from a cached copy at the local depot.

When the reply arrives you first see the **outside of the parcel**: a status stamp (`200`, `404`) and labels (response headers). That is the moment the `fetch` promise fulfils. A `404` stamp is still a parcel that arrived, so it is not a failure of delivery; deciding that "not found" is an error for your application is your job. Only when the parcel cannot be delivered at all (no network, the address does not exist, the browser refused to hand it over) does the promise reject.

The **contents** come next, and they are a stream: you unpack them once, as JSON, text or raw bytes. Once unpacked, the box is empty.

The analogy stops working in one place: the browser can refuse to show you a parcel it did receive. With cross-origin requests the bytes may well have reached your computer, but CORS rules decide whether your JavaScript may see them.

## The shape of a fetch call

Here is a complete, typical call, with the parts labelled:

```js
async function loadUser(id) {
  const response = await fetch(`/api/users/${id}`, {
    method: 'GET',                         // default
    headers: { Accept: 'application/json' },
    credentials: 'same-origin',            // default: cookies only to own origin
    signal: AbortSignal.timeout(5000),     // give up after 5 s
  });

  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  return response.json();                  // second await: read and parse body
}
```

This is a fragment for a page that has an `/api/users/:id` endpoint, so it does not print anything on its own. Read it top to bottom:

1. `fetch` receives a URL (relative URLs resolve against the page's address) and an **init object** of options. Every option has a default, so `fetch(url)` alone is a GET.
2. The first `await` waits for the **response head**: status and headers. Network failures, CORS refusals and aborts reject here.
3. `response.ok` is `true` for status 200–299. Anything else still arrives as a normal `Response`, so the code turns it into an error itself.
4. `response.json()` reads the rest of the body and parses it. It returns another promise because the body may still be downloading.

The init object accepts these options, each covered below: `method`, `headers`, `body`, `credentials`, `mode`, `cache`, `redirect` (`'follow'` by default, or `'error'`, `'manual'`), `referrer` and `referrerPolicy`, `integrity` (a subresource-integrity hash the body must match), `keepalive` (lets a small request outlive the page, useful for analytics on unload), and `signal` (an `AbortSignal` for cancellation, see [[b3-abort-controller]]).

## Request Object {#b3-fetch-request}

A **`Request`** object is a complete description of one HTTP request: URL, method, headers, body, and the fetch options (mode, credentials, cache, redirect and so on). Every call to `fetch` builds one internally. You can also build one yourself with `new Request(url, init)` and pass it to `fetch(request)`, which is exactly equivalent to passing the same URL and init directly.

Why would you build one explicitly? Three reasons come up in practice. First, a `Request` is a value you can pass around: a function can prepare it and another can send it, which makes retries and request queues easy to write. Second, Service Workers receive incoming requests as `Request` objects (`event.request`) and use them as cache keys in the Cache API (see [[b3-sw-cache-api]]). Third, `new Request(existing, overrides)` copies a request and changes only what you specify, which is the cleanest way to add a header to a request someone else created.

```js title="request.js"
async function main() {
  const req = new Request('https://api.example.com/items?page=2', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name: 'Lamp' }),
  });

  console.log(req.method, req.url);
  console.log(req.headers.get('content-type'));
  console.log(req.mode, req.credentials, req.cache, req.redirect);

  // Copy the request but change the method.
  const copy = new Request(req, { method: 'PUT' });
  console.log(copy.method, copy.url);
  console.log(await copy.json());
  console.log(req.bodyUsed, copy.bodyUsed);
}
main();
```

```output
POST https://api.example.com/items?page=2
application/json
cors same-origin default follow
PUT https://api.example.com/items?page=2
{ name: 'Lamp' }
true true
```

This program makes no network call; it only creates and inspects `Request` objects, so it runs anywhere `Request` exists (output shown is from Node 22).

The third line shows the **defaults**: `mode: 'cors'`, `credentials: 'same-origin'`, `cache: 'default'`, `redirect: 'follow'`. Every request you have ever sent with `fetch(url)` used these.

The last line is the surprising one. Copying `req` into `copy` *moved* its body: a body is a stream, and a stream can have only one consumer. After the copy, `req.bodyUsed` is `true` and `req` can no longer be sent. Reading `copy.json()` then consumed the copy's body too. If you need to send the same request twice (a retry, for example), call `req.clone()` *before* using it, or keep the plain data and build a fresh `Request` for each attempt. The second approach is usually simpler.

A `Request` also enforces some rules when it is created, not when it is sent. A `GET` or `HEAD` request with a body throws a `TypeError` immediately, because those methods have no defined body semantics. A URL with embedded credentials (`https://user:pass@host/`) also throws. Its properties are read-only: you change a request by making a new one.

> [!NOTE] Request has a body API too
> Because `Request` and `Response` share the same body methods (`json()`, `text()`, `blob()`, `arrayBuffer()`, `formData()`), a Service Worker can read the body of the request it intercepted the same way your page reads a response.

## Response Object {#b3-fetch-response}

A **`Response`** represents the server's reply: a status code, a status text, headers, and a body that can be read once. `fetch` fulfils its promise with one as soon as the response headers arrive, before the body has finished downloading.

The properties you will use most:

| Property | Meaning |
|---|---|
| `status` | Numeric HTTP status, e.g. `200`, `404`. `0` for opaque or network-error responses |
| `ok` | `true` when `status` is 200–299 inclusive |
| `statusText` | The reason phrase, e.g. `"Not Found"`. Empty over HTTP/2 and HTTP/3, which have no reason phrase |
| `headers` | A read-only `Headers` object |
| `url` | The final URL, after any redirects were followed |
| `redirected` | `true` if at least one redirect was followed |
| `type` | `basic` (same-origin), `cors` (cross-origin, allowed), `opaque` (no-cors), `opaqueredirect`, `error`, or `default` for one you constructed |
| `body` | A `ReadableStream` of bytes, or `null` |
| `bodyUsed` | `true` once the body has been read |

Do not rely on `statusText` for logic: HTTP/2 and HTTP/3 have no reason phrase, so it is an empty string on most modern sites. Use `status`.

You can construct responses yourself with `new Response(body, { status, statusText, headers })`. That is how Service Workers answer requests from code and how tests fake a server. It also makes the behaviour easy to see without a network:

```js title="response.js"
async function main() {
  const res = new Response(JSON.stringify({ id: 7 }), {
    status: 404,
    statusText: 'Not Found',
    headers: { 'Content-Type': 'application/json' },
  });
  console.log(res.status, res.statusText, res.ok, res.type);
  console.log(res.headers.get('Content-Type'));

  const data = await res.json();
  console.log(data, res.bodyUsed);

  try {
    await res.text();                 // second read of the same body
  } catch (e) {
    console.log(e.name);
  }

  const original = new Response('hello');
  const twin = original.clone();      // clone BEFORE reading
  console.log(await original.text(), await twin.text());

  console.log(Response.json({ ok: true }).headers.get('content-type'));
  const failed = Response.error();
  console.log(failed.type, failed.status, failed.ok);
}
main();
```

```output
404 Not Found false default
application/json
{ id: 7 } true
TypeError
hello hello
application/json
error 0 false
```

Several facts appear here. A 404 response is a perfectly normal object with `ok: false`; nothing threw. Its body still holds data: many APIs put an error description in it, which you should read and report. After `json()` the body is consumed, so `text()` rejects with a `TypeError`. `clone()` gives two independent bodies, but it must happen before the first read, and the browser buffers the data for whichever clone is slower, so cloning a 200 MB download doubles your memory risk. `Response.json(value)` (a static method added in 2022–2023 across browsers and in Node 18) builds a JSON response with the correct header. `Response.error()` is what a network failure looks like inside a Service Worker: type `error`, status `0`.

The `type` property tells you how much the browser lets you see. For a same-origin response (`basic`) you see everything except `Set-Cookie`. For a cross-origin response allowed by CORS (`cors`) you see the status, the body, and only the **CORS-safelisted response headers** (`Cache-Control`, `Content-Language`, `Content-Length`, `Content-Type`, `Expires`, `Last-Modified`, `Pragma`) plus any the server names in `Access-Control-Expose-Headers`. For an `opaque` response you see nothing at all, as explained under [[b3-fetch-mode|mode]].

## Headers Object {#b3-fetch-headers}

HTTP headers are name–value pairs, but they have rules a plain JavaScript object does not capture: names are **case-insensitive**, a name may appear more than once, and the browser forbids some of them. The **`Headers`** class models those rules. Both `request.headers` and `response.headers` are `Headers` objects, and you can create one with `new Headers(init)`, where `init` is an object, an array of pairs, or another `Headers`.

```js title="headers.js"
const h = new Headers({ 'Content-Type': 'text/plain' });
h.append('Accept', 'application/json');
h.append('accept', 'text/html');          // same name, different case
console.log(h.get('ACCEPT'));

h.set('Accept', 'application/xml');       // set replaces all values
console.log(h.has('accept'), h.get('accept'));

h.delete('content-type');
for (const [name, value] of h) console.log(name, '=', value);

const s = new Headers();
s.append('Set-Cookie', 'a=1');
s.append('Set-Cookie', 'b=2');
console.log(s.get('set-cookie'));
console.log(s.getSetCookie());
```

```output
application/json, text/html
true application/xml
accept = application/xml
a=1, b=2
[ 'a=1', 'b=2' ]
```

`append` adds another value; `get` returns all values for a name joined by `", "`, which is how HTTP defines combining repeated headers. `set` replaces every existing value. Iteration yields **lower-cased** names in sorted order, so never compare header names with `===` against a capitalised string you read from an iteration. `Set-Cookie` is the one header whose values cannot be safely joined with commas (cookie dates contain commas), so `getSetCookie()` returns them as an array. In a browser you will rarely see it, since page scripts never receive `Set-Cookie`; it matters in Service Workers and server-side runtimes.

**Guards** decide whether a `Headers` object can be modified. The headers of a `Response` returned by `fetch` are immutable: calling `set` on them throws a `TypeError`. To change them you build a new `Response` with new headers. Request headers you create are mutable, but the browser silently drops **forbidden request headers** that only it may set: `Cookie`, `Host`, `Origin`, `Referer`, `Content-Length`, `Connection`, `Accept-Encoding`, any name starting with `Sec-` or `Proxy-`, and a few more. That is a security rule: a page must not be able to forge the cookies or origin a server uses to make trust decisions. Node's `fetch` does not apply this browser rule, so a header that "works" in a Node test may vanish in the browser.

The header you will set most often is `Content-Type`, which tells the server how to parse the body. Get it wrong and a JSON body arrives as `text/plain` and many server frameworks leave the parsed body empty. Note also that adding a custom header such as `Authorization` or `X-Request-Id` to a cross-origin request makes it a non-simple request, which triggers a CORS preflight (see [[b3-cors-preflight]]).

> [!TIP] Prefer a plain object for literal headers
> `headers: { Authorization: `Bearer ${token}` }` is accepted everywhere `Headers` is. Reach for the `Headers` class when you need to merge, inspect or append repeated values.

## GET / POST / PUT / DELETE with fetch {#b3-fetch-methods}

The `method` option sets the HTTP verb. It defaults to `GET`. Methods are normalised to upper case only for the standard names (`get` becomes `GET`), so always write them in capitals; `patch` in lower case is sent literally as `patch`, which many servers reject.

Each method carries a convention about what the request means, and those conventions shape how you call `fetch` (the full semantics are in [[b3-http-methods]]):

| Method | Typical meaning | Body? | Safe to retry? |
|---|---|---|---|
| `GET` | Read a resource | Not allowed | Yes (safe and idempotent) |
| `POST` | Create, or run an action | Usually | No — may create duplicates |
| `PUT` | Replace a resource at a known URL | Yes | Yes (idempotent) |
| `PATCH` | Change part of a resource | Yes | Not guaranteed |
| `DELETE` | Remove a resource | Rarely | Yes (idempotent) |

**GET** sends parameters in the URL. Build query strings with `URLSearchParams` so values are encoded correctly; concatenating raw user input breaks on `&`, `#` or spaces.

```js
const params = new URLSearchParams({ q: 'red shoes', page: '2' });
const res = await fetch(`/api/search?${params}`);   // /api/search?q=red+shoes&page=2
```

**POST** with JSON needs three things: the method, a body, and a `Content-Type` header. `fetch` does not serialise objects for you; passing an object as `body` sends the string `"[object Object]"`.

```js
const res = await fetch('/api/orders', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ productId: 42, quantity: 1 }),
});
const created = await res.json();     // e.g. 201 Created with the new order
```

**PUT** and **PATCH** look the same, aimed at the specific resource URL: `fetch('/api/orders/17', { method: 'PATCH', headers, body })`. **DELETE** usually has no body and often returns `204 No Content`, which has no body at all, so calling `res.json()` on it rejects with a `SyntaxError`. Check the status first:

```js
const res = await fetch('/api/orders/17', { method: 'DELETE' });
if (!res.ok) throw new Error(`Delete failed: ${res.status}`);
const result = res.status === 204 ? null : await res.json();
```

These are fragments that need a real server, so no output is shown.

The `body` option accepts more than strings, and the type you pass decides the `Content-Type` the browser sets when you have not set one: a string becomes `text/plain;charset=UTF-8`, `URLSearchParams` becomes `application/x-www-form-urlencoded;charset=UTF-8`, `FormData` becomes `multipart/form-data` with a generated boundary (see [[b3-formdata-fetch]]), a `Blob` uses the blob's own type, and an `ArrayBuffer` or typed array gets no type. A `ReadableStream` body is also possible, with extra restrictions covered in [[b3-fetch-streaming]].

Methods matter for CORS too. `GET`, `HEAD` and `POST` with a simple content type can be sent cross-origin without a preflight; `PUT`, `PATCH`, `DELETE`, or a `POST` with `Content-Type: application/json`, cause the browser to send an `OPTIONS` preflight first and proceed only if the server approves.

## response.json() / text() / blob() {#b3-fetch-json-text}

The body of a response arrives as a stream of bytes. The **body-reading methods** each read the whole stream to its end and convert it into one convenient value. They all return promises, because the bytes may still be arriving over the network.

| Method | Resolves with | Use for |
|---|---|---|
| `json()` | The parsed JavaScript value | APIs returning JSON |
| `text()` | A string, decoded as UTF-8 | HTML, CSV, plain text, or an error body of unknown format |
| `blob()` | A `Blob` (bytes plus a MIME type) | Images, downloads, files to show via `URL.createObjectURL` |
| `arrayBuffer()` | An `ArrayBuffer` of raw bytes | Binary formats you parse yourself, WebAssembly, audio |
| `bytes()` | A `Uint8Array` | Same as `arrayBuffer()` but ready to index; newer (2024–2025), check support |
| `formData()` | A `FormData` | Multipart or URL-encoded bodies, mainly in Service Workers |

```js title="body-methods.js"
async function main() {
  const make = () => new Response('{"name":"Ada","age":36}', {
    headers: { 'Content-Type': 'application/json' },
  });

  console.log(await make().json());
  console.log(await make().text());

  const blob = await make().blob();
  console.log(blob.size, blob.type);

  const buf = await make().arrayBuffer();
  console.log(buf.byteLength, new Uint8Array(buf)[0]);   // 123 is "{"

  try {
    await new Response('<html>oops</html>').json();
  } catch (e) {
    console.log(e.name);
  }
}
main();
```

```output
{ name: 'Ada', age: 36 }
{"name":"Ada","age":36}
23 application/json
23 123
SyntaxError
```

Each call uses a fresh response from `make()`, because each method consumes the body. Notice three details. `text()` always decodes as **UTF-8** and ignores any `charset` in `Content-Type`; for a legacy encoding read `arrayBuffer()` and use `new TextDecoder('windows-1252')`. `blob()` copies the `Content-Type` into `blob.type`. And `json()` on a non-JSON body rejects with a `SyntaxError`, which is the usual symptom of a proxy or server returning an HTML error page where you expected JSON.

`json()` does not look at `Content-Type`; it parses whatever bytes arrived. A robust client therefore checks the status before parsing, and when the body might not be JSON, reads `text()` first and parses inside a `try`:

```js
const raw = await res.text();
let data;
try {
  data = JSON.parse(raw);
} catch {
  throw new Error(`Expected JSON, got: ${raw.slice(0, 100)}`);
}
```

Including the first characters of the body in the error message turns a mysterious "Unexpected token '<'" into an obvious "got: <!DOCTYPE html>".

**Why only once?** The body is a `ReadableStream` that flows from the network into your page; the browser does not keep a copy after delivering the bytes, so there is nothing left to deliver to a second reader. That design lets a 2 GB video stream through without ever sitting in memory. It is why `bodyUsed` exists, why a second read throws a `TypeError`, and why `clone()` must come before the first read. All of these methods also wait for the *entire* body; if you want to process data as it arrives, read `response.body` directly, as [[b3-readablestream-body]] shows.

> [!WARNING] Forgetting the second await
> `const data = res.json();` gives you a pending promise, not the data. `data.name` is then `undefined` with no error. Write `await res.json()`, or `return res.json()` from an `async` function.

## credentials: include / same-origin / omit {#b3-fetch-credentials}

**Credentials** in the Fetch Standard means three things the browser can attach automatically: cookies, HTTP authentication (the browser's own `Authorization` from a basic-auth prompt) and TLS client certificates. The `credentials` option decides when the browser attaches them to a request, and whether it stores cookies the response tries to set.

| Value | Sends and stores credentials for | Typical use |
|---|---|---|
| `'same-origin'` (default) | Same-origin requests only | Your page talking to its own backend |
| `'include'` | Every request, including cross-origin | SPA on `app.example.com` calling `api.example.com` with a session cookie |
| `'omit'` | Never | Public APIs, anything where cookies must not leak |

The default has not always been `same-origin`. Early versions of the spec defaulted to `'omit'`, and browsers switched around 2017–2019 (Chrome 72, Firefox 61, Safari 12.1). Old tutorials that insist you add `credentials: 'same-origin'` to send cookies to your own site are describing that era.

Notice that "same-origin" is about the **origin** — scheme, host and port — not about the site. `https://app.example.com` calling `https://api.example.com` is cross-origin, so with the default setting the session cookie is not sent, and the API sees an anonymous user. This is the usual cause of "logged in on the page, 401 from the API".

Setting `credentials: 'include'` on a cross-origin request is only half the job. The server must opt in too:

```http
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Credentials: true
```

If the server answers with `Access-Control-Allow-Origin: *`, or omits `Allow-Credentials`, the browser sends the cookies, the server may even process the request, but the browser refuses to give the response to your script, and `fetch` rejects with a `TypeError`. The wildcard is forbidden for credentialed requests because it would let any website read a logged-in user's data. The details are in [[b3-cors-credentials]].

Even with `include`, cookie attributes still decide what is sent. A cookie with `SameSite=Lax` (the default in Chromium when none is given) or `Strict` is not sent on cross-site `fetch` requests; `SameSite=None; Secure` is required (see [[b3-cookie-samesite]]). Browsers that block third-party cookies (Safari and Firefox by default) can also withhold cookies when the API is on a different *site* from the page. The robust arrangement is to serve the API from the same site, for example `example.com/api` or a subdomain of the same registrable domain.

`credentials` does not affect headers you set yourself. A token in `headers: { Authorization: 'Bearer …' }` is sent whatever the setting, which is one reason token-based APIs ignore this option entirely. `'omit'` is a useful hardening for third-party requests: it guarantees your users' cookies for that origin are never attached and that the response cannot set new ones.

## mode: cors / no-cors / same-origin {#b3-fetch-mode}

The **`mode`** option tells the browser how to treat a request that leaves your origin. The **same-origin policy** normally stops a page from reading responses from other origins; **CORS** (Cross-Origin Resource Sharing) is the protocol by which a server grants exceptions. `mode` chooses which of those rules applies (background in [[b3-same-origin]] and [[b3-cors]]).

| Mode | Cross-origin request allowed? | What your code can read |
|---|---|---|
| `'cors'` (default) | Yes, if the server's CORS headers approve | Status, body, safelisted and exposed headers |
| `'same-origin'` | No — rejects with `TypeError` before sending | Everything (same-origin only) |
| `'no-cors'` | Yes, but only simple requests | Nothing: an **opaque** response |

With **`cors`**, the browser adds an `Origin` header, sends a preflight `OPTIONS` request first if the request is not "simple", and checks the response's `Access-Control-Allow-*` headers. If they do not approve, the promise rejects with a `TypeError` whose message gives no detail; the reason appears only in DevTools' console. That opacity is deliberate: a page must not be able to probe other servers by reading error details. Same-origin requests in `cors` mode behave as if CORS did not exist.

**`same-origin`** is a safety catch. If a URL was supposed to be on your own origin but is built from user input or configuration, this mode guarantees the request never goes anywhere else.

**`no-cors`** is the most misunderstood option. It does *not* turn CORS off. It sends the request the way an `<img>` or `<script>` tag would, without asking permission, and therefore hides the result from you completely. The request is limited to `GET`, `HEAD` or `POST`, with only CORS-safelisted request headers and content types. The response is **opaque**: `type: 'opaque'`, `status: 0`, `ok: false`, empty headers and a `null` body. So:

```js
const res = await fetch('https://other.example/data.json', { mode: 'no-cors' });
console.log(res.type, res.status, res.ok);   // "opaque" 0 false in a browser
```

(A browser-only fragment, described from the specification and not run here; Node's `fetch` does not implement opaque responses in the same way.)

What is an opaque response good for? A Service Worker can store it in the Cache API and hand it back later to an `<img>` tag, which is allowed to display cross-origin images it cannot read. And a fire-and-forget request, such as pinging an analytics endpoint, does not need to read the reply. It is never a fix for a CORS error in application code: you would receive a response you cannot read. The fix for a CORS error is on the server, or a same-origin proxy (see [[b3-cors-proxy]]).

Navigations have a fourth mode, `'navigate'`, which pages cannot set; you will see it on `event.request.mode` in a Service Worker when the browser loads a page.

## cache Option {#b3-fetch-cache}

Browsers keep an **HTTP cache**: stored responses that can be reused for later requests, governed by response headers such as `Cache-Control`, `ETag` and `Last-Modified` (see [[b3-http-caching]]). Every `fetch` goes through that cache. The **`cache`** option changes how a single request interacts with it, without changing the server's headers.

| Value | Reads from cache? | Writes to cache? | Behaviour |
|---|---|---|---|
| `'default'` | If fresh | Yes | Normal rules: use fresh copy, revalidate stale copy, otherwise fetch |
| `'no-store'` | No | No | Always fetch from the network; leave the cache untouched |
| `'reload'` | No | Yes | Always fetch from the network, then store the new response |
| `'no-cache'` | Only after revalidating | Yes | Always ask the server (conditional request); use cache if it says `304` |
| `'force-cache'` | Even if stale | Yes | Use any cached copy; network only if none exists |
| `'only-if-cached'` | Even if stale | — | Cache or fail; allowed only with `mode: 'same-origin'` |

The names are easy to confuse. **`no-cache` does not mean "don't cache"**; it means "do not use the cache without checking with the server". If the server answers `304 Not Modified`, the cached body is used and little data crosses the network. `no-store` is the one that bypasses the cache entirely. `reload` is the right choice when you know the cached copy is wrong and want to replace it; `no-store` when you want a fresh answer but must not keep it.

A common use: a "Refresh" button on a dashboard should use `cache: 'no-cache'` (fresh but cheap if nothing changed). An offline-friendly view might try `force-cache` first. `only-if-cached` with a cross-origin URL, or without `mode: 'same-origin'`, throws a `TypeError`.

Some limits are worth knowing. The option affects only the browser's HTTP cache. A **Service Worker** sees the request first and can answer it however it likes, ignoring this option unless it passes the request on. CDNs and proxies between you and the server have their own caches, controlled by the server's headers, not by this option. And older code often adds `?_=${Date.now()}` to bust caches; `cache: 'no-store'` states the intent more clearly and does not pollute the cache with one-off URLs.

## How it works internally

When you call `fetch`, the browser runs the algorithm in the Fetch Standard, roughly in this order:

```mermaid title="What happens between fetch() and response.json()"
sequenceDiagram
    participant JS as Page script
    participant B as Browser fetch layer
    participant SW as Service Worker
    participant C as HTTP cache
    participant S as Server
    JS->>B: fetch(url, init) returns pending promise
    B->>B: build Request, check mode and CSP
    B->>SW: fetch event, if a worker controls the page
    SW-->>B: response or pass through
    B->>C: look up according to cache option
    C-->>B: hit, or miss
    B->>S: preflight OPTIONS if needed, then request
    S-->>B: status line and headers
    B->>B: CORS check, filter headers by type
    B-->>JS: promise fulfils with Response
    S-->>B: body bytes stream in
    JS->>B: response.json()
    B-->>JS: promise fulfils with parsed value
```

The request is built and validated synchronously, so a malformed URL or a GET with a body throws before anything is sent; with `fetch` that surfaces as a rejected promise. Network work happens off the main thread in the browser's network service, so a slow server never freezes the page. When headers arrive, the browser applies CORS and wraps the result in a **filtered response** (`basic`, `cors` or `opaque`) that hides what your origin may not see. The promise resolution is a microtask queued onto the event loop (see [[b1-event-loop]]), so your `then` callback runs after the current script finishes.

The body is then piped into a `ReadableStream`. The body methods read that stream to the end, which is why they return promises and why `bodyUsed` flips. Parsing in `json()` runs on the main thread: a multi-megabyte JSON response can block rendering for tens of milliseconds, which you can see in the Performance panel.

## Worked example: a small API client

Real code wraps `fetch` once so every call gets the same headers, error handling and parsing. This version runs against a fake transport so you can see each path; in a page you would pass the real `fetch`.

```js title="api-client.js"
function createClient(baseUrl, transport) {
  async function request(path, { method = 'GET', body, headers } = {}) {
    const init = { method, headers: new Headers(headers) };
    init.headers.set('Accept', 'application/json');
    if (body !== undefined) {
      init.headers.set('Content-Type', 'application/json');
      init.body = JSON.stringify(body);
    }
    const res = await transport(new Request(baseUrl + path, init));
    if (!res.ok) {
      const detail = await res.text();
      throw new Error(`${method} ${path} -> ${res.status}: ${detail}`);
    }
    return res.status === 204 ? null : res.json();
  }
  return {
    get: (p) => request(p),
    post: (p, body) => request(p, { method: 'POST', body }),
    del: (p) => request(p, { method: 'DELETE' }),
  };
}

// A fake server: inspects the Request and returns a Response.
const db = new Map([[1, { id: 1, title: 'Buy milk' }]]);
async function fakeFetch(req) {
  const id = Number(new URL(req.url).pathname.split('/')[2]);
  if (req.method === 'GET' && db.has(id)) return Response.json(db.get(id));
  if (req.method === 'POST') {
    const todo = { id: db.size + 1, ...(await req.json()) };
    db.set(todo.id, todo);
    return Response.json(todo, { status: 201 });
  }
  if (req.method === 'DELETE' && db.delete(id)) return new Response(null, { status: 204 });
  return new Response('{"error":"not found"}', { status: 404 });
}

async function main() {
  const api = createClient('https://example.com', fakeFetch);
  console.log(await api.get('/todos/1'));
  console.log(await api.post('/todos', { title: 'Walk dog' }));
  console.log(await api.del('/todos/1'));
  try {
    await api.get('/todos/1');
  } catch (e) {
    console.log(e.message);
  }
}
main();
```

```output
{ id: 1, title: 'Buy milk' }
{ id: 2, title: 'Walk dog' }
null
GET /todos/1 -> 404: {"error":"not found"}
```

Walk through it. `request` builds a `Headers` object so callers can pass headers in any form and the client can add `Accept` without overwriting theirs. It sets `Content-Type` only when there is a body, because a `Content-Type` on a GET is meaningless and, cross-origin, would trigger a preflight for nothing. It checks `ok` before touching the body, reads the error body as text (it might not be JSON) and puts it in the message. It returns `null` for `204` instead of calling `json()` on an empty body. The fake server shows the other side: a Service Worker or test double reads `req.method`, `req.url` and `await req.json()` with the very same API.

## In real systems

Production frontends rarely call `fetch` directly from components. They wrap it in a client like the one above, or use a data library (TanStack Query, SWR, RTK Query, Apollo) that calls `fetch` underneath and adds caching, deduplication and retries. Knowing `fetch` itself is still necessary: every one of those libraries leaves `ok` checking, credentials and CORS behaviour to the function you give it.

Authentication usually takes one of two shapes. Cookie sessions rely on `credentials` and the server's CORS configuration, and need CSRF protection (see [[b3-csrf]]). Token schemes add an `Authorization` header in the wrapper and need the server to allow that header in preflights.

Server-side rendering frameworks such as Next.js and Remix call `fetch` on the server too, where Node's implementation has no cookie jar and no CORS. Code that works on the server and fails in the browser (or the reverse) is very often a credentials or CORS difference between the two environments.

Cancellation and timeouts use `signal`; in a React effect you abort the request in the cleanup function so a stale response cannot overwrite newer state. That is the subject of [[b3-abort-controller]] and [[b3-race-conditions-fetch]].

## Trade-offs and alternatives

`fetch` is built in, promise-based, streams bodies, works in workers and Service Workers, and has the same API on the server. Its costs are the things it leaves to you: HTTP errors do not reject, there is no built-in timeout (use `AbortSignal.timeout(ms)`), no automatic JSON encoding, no interceptors, and no upload progress events. `XMLHttpRequest` still has upload progress, which is the main reason it survives (compared in [[b3-fetch-vs-xhr]]). Libraries such as Axios or ky add interceptors, automatic JSON and rejecting on non-2xx statuses, at the price of a dependency. For a server pushing many messages, Server-Sent Events ([[b3-sse]]) or WebSockets ([[b3-websockets]]) fit better than repeated fetches.

## Common mistakes

**Treating a resolved promise as success.** `fetch` resolves for 404 and 500. Always check `res.ok` or `res.status`. This is covered in depth in [[b3-fetch-error-handling]].

**Passing an object as the body.** `body: { a: 1 }` sends `"[object Object]"`. Use `JSON.stringify` and set `Content-Type: application/json`.

**Setting `Content-Type` for `FormData`.** Writing `multipart/form-data` yourself drops the boundary parameter and the server cannot parse the body. Leave it out and let the browser set it.

**Reading the body twice.** Logging `await res.text()` and then calling `res.json()` throws. Read once and keep the value, or `clone()` first.

**Using `no-cors` to "fix" CORS.** It hides the response completely. Fix the server's headers or proxy through your own origin.

**Expecting cookies cross-origin by default.** The default `same-origin` does not send them to `api.example.com` from `app.example.com`. Use `include` and the matching server headers.

## Interview perspective

**"What does `fetch` return and when does it reject?"** A promise of a `Response` that fulfils when headers arrive. It rejects with a `TypeError` for network failures, CORS refusals, invalid requests and `mode` violations, and with an `AbortError` (a `DOMException`) when aborted. HTTP error statuses fulfil with `ok: false`. Strong answers add that the body is read separately with another promise.

**"Why can you read a response body only once?"** The body is a stream from the network; the browser does not buffer a second copy. `clone()` before reading creates a tee of the stream.

**"Your SPA's API calls return 401 but the user is logged in."** Walk through `credentials` (default same-origin), the server's `Access-Control-Allow-Credentials` and specific `Allow-Origin`, and the cookie's `SameSite`/`Secure` attributes and third-party cookie blocking.

**"What is an opaque response?"** The result of `mode: 'no-cors'`: status 0, no headers, null body. Usable by Service Worker caches and media elements, unreadable by your code.

**Follow-up: `no-cache` vs `no-store`.** `no-cache` revalidates and may reuse the cached body; `no-store` bypasses the cache entirely.

## Practice

1. Write `getJson(url)` that rejects with an error containing the status and the first 200 characters of the body for any non-2xx response, and returns `null` for `204`.
2. Using only `new Request` and `new Response`, demonstrate that `request.clone()` must happen before the body is read. Print `bodyUsed` at each step.
3. A page on `https://shop.example` calls `https://api.shop.example/cart` with `credentials: 'include'`. List every response header and cookie attribute needed for the cart cookie to be sent and the response to be readable.
4. For each case pick a `cache` value and justify it: a "check for updates" button; a large static dictionary file that may be stale; a one-time password check.

```quiz
Q: The server answers `fetch('/api/user')` with `500 Internal Server Error`. What happens?
- [ ] The promise rejects with a TypeError
- [x] The promise fulfils with a Response whose `ok` is false
- [ ] The promise never settles
- [ ] `response.json()` returns `null`
> `fetch` rejects only when no usable response was obtained (network failure, CORS refusal, abort). A 500 is a complete HTTP response, so the promise fulfils and `ok` is `false`. The body may still contain an error description, which `json()` will parse if it is JSON.
```

```quiz
Q: A page on `https://app.example.com` sends `fetch('https://api.example.com/me')` with no options. The user has a session cookie for `api.example.com`. Is it sent?
- [ ] Yes, cookies are always sent to their own domain
- [x] No, the default `credentials: 'same-origin'` only sends them to the page's own origin
- [ ] Yes, because both are on example.com
- [ ] No, fetch never sends cookies
> Different subdomains are different origins. With the default `same-origin`, credentials go only to `https://app.example.com`. `credentials: 'include'` is needed, plus `Access-Control-Allow-Credentials: true` and a specific `Access-Control-Allow-Origin` on the server.
```

```quiz
Q: What does `cache: 'no-cache'` do?
- [ ] Never stores the response
- [ ] Always uses the cached copy
- [x] Always revalidates with the server, reusing the cached body on a 304
- [ ] Disables the Service Worker for this request
> `no-cache` forces a conditional request but still uses and updates the cache. `no-store` is the option that bypasses the cache entirely; the similar names are a classic trap.
```

```quiz
Q: Why does `mode: 'no-cors'` not fix a CORS error when you need the JSON?
- [ ] It is not supported in modern browsers
- [ ] It only works for GET
- [x] The response becomes opaque: status 0 and a null body your code cannot read
- [ ] It sends cookies that the server rejects
> `no-cors` sends the request without asking for CORS permission, and in exchange the browser hides the response from your script entirely. Only the server (or a same-origin proxy) can make the data readable.
```

## Quick revision {#quick-revision}

- `fetch(url, init)` returns `Promise<Response>`; fulfils when headers arrive; body is read with a second promise.
- Rejects (`TypeError`) on network failure, CORS refusal, invalid request, `mode` violation; `AbortError` on abort. 4xx/5xx fulfil with `ok: false`.
- `ok` means status 200–299. `statusText` is empty on HTTP/2+.
- Defaults: `GET`, `mode: 'cors'`, `credentials: 'same-origin'`, `cache: 'default'`, `redirect: 'follow'`.
- `Request`: full request description; `new Request(req, overrides)` copies and moves the body; `clone()` before use to reuse.
- `Response`: `status`, `ok`, `headers`, `url`, `redirected`, `type`, `body`, `bodyUsed`; `Response.json()`, `Response.error()`.
- `Headers`: case-insensitive, `append` vs `set`, `get` joins with `", "`, `getSetCookie()`; fetched response headers are immutable; forbidden request headers (`Cookie`, `Origin`, `Host`…) are dropped.
- POST JSON = method + `Content-Type: application/json` + `JSON.stringify(body)`. GET cannot have a body. 204 has no body.
- Body methods: `json`, `text` (always UTF-8), `blob`, `arrayBuffer`, `bytes`, `formData`; one read per body.
- `credentials`: `same-origin` default, `include` needs `Allow-Credentials: true` and non-wildcard origin; `omit` never.
- `mode`: `cors` default, `same-origin` blocks cross-origin, `no-cors` gives opaque responses.
- `cache`: `no-cache` revalidates, `no-store` bypasses, `reload` refreshes, `force-cache` accepts stale, `only-if-cached` needs same-origin mode.

## Key takeaways {#key-takeaways}

- `fetch` separates "a response arrived" from "the request succeeded"; checking `ok` is your job.
- The body is a one-shot stream, which explains `bodyUsed`, `clone()` and why the body methods are asynchronous.
- What your code can see and send cross-origin is controlled by the browser (forbidden headers, filtered responses) and the server (CORS headers), not by client options alone.
- `credentials`, `mode` and `cache` each change one specific browser behaviour; knowing their defaults explains most surprising fetch results.
- Wrap `fetch` once in your application so headers, errors and parsing are handled the same way everywhere.
