---
summary: Cross-Origin Resource Sharing (CORS) is how a server tells the browser that JavaScript from another origin may read its responses. You will learn which requests go straight through and which need a preflight, what every Access-Control-* header does, how cookies change the rules, and how to read and fix a CORS error.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what the Same-Origin Policy blocks and how CORS relaxes it without replacing authentication
  - Classify a fetch call as simple or preflighted and predict the OPTIONS request the browser sends
  - Choose the correct Access-Control-* response headers for a given request, including credentialed ones
  - Debug a CORS failure from the DevTools console and network panel and name the fix on the right side
  - Compare CORS with a same-origin proxy and say when each fits
---

## Introduction

Your single-page app is served from `https://app.example.com` and its API lives at `https://api.example.com`. You write `fetch('https://api.example.com/me')`, open the page, and the console shows a red message saying the request was "blocked by CORS policy". The same URL works in `curl`, works in Postman, and the server log shows it answered with `200`. Something in between refused to hand the response to your code — and that something is the browser.

The browser does this on purpose. By default, the **Same-Origin Policy** stops JavaScript on one origin from reading responses from another origin. Without it, any page you visit could quietly call your bank, your company's intranet or your email provider using your cookies and read the results. **Cross-Origin Resource Sharing (CORS)** is the controlled exception: the *server* sends `Access-Control-*` response headers that say "this origin may read me", and the browser checks them before giving the response to JavaScript.

Every frontend engineer meets CORS as soon as the frontend and the API are deployed separately — a different subdomain, a different port in development, a third-party API. Understanding it turns an opaque console error into a two-minute fix, and stops you from "fixing" it in ways that open security holes.

## Before you start

- **Origins and the Same-Origin Policy** — an origin is scheme + host + port, and scripts may read only same-origin responses by default. See [[b3-same-origin]] and [[b3-origin-definition]].
- **The Fetch API** — `fetch()`, request options and the `Response` object. See [[b3-fetch]].
- **HTTP headers and methods** — what request and response headers are, and what `GET`, `POST`, `PUT` and `OPTIONS` mean.
- **Cookies** — how the browser attaches cookies to requests. See [[b3-cookies]].

## The intuition

Picture a reception desk in an office building. Anyone can walk up and hand over a letter addressed to any company in the building (the *request*). When the reply comes back, the receptionist — the browser — will only hand it to you if the reply itself says your company is allowed to read it. If the reply has no such note, the receptionist throws it away and tells you only "access denied".

Three things follow from this picture, and they are the three things people most often get wrong:

1. **The request usually still reaches the server.** CORS mostly controls *reading the response*, not sending the request. (The exception, preflight, comes next.)
2. **The permission note is written by the server, not the client.** No `fetch` option can grant your page permission. You fix CORS on the server or by changing the architecture.
3. **The receptionist exists only in browsers.** `curl`, Postman, a Node script and another backend have no receptionist. CORS protects *users' browsers*, not your API.

Where the analogy stops working: for requests that could have side effects an old server never expected (a `PUT`, a JSON body, an `Authorization` header), the browser first sends a small permission question — the **preflight** — and sends the real request only if the answer is yes.

## What CORS does and does not protect

The Same-Origin Policy exists to protect the **user's ambient authority**: the cookies, client certificates and network position (an intranet, `localhost`) their browser has. A malicious page at `https://evil.example` runs inside the user's browser, so a request it makes to `https://bank.example` carries the user's bank cookies. If the evil page could read the response, it could steal the user's account data. So the browser lets the request happen (the web always allowed cross-site form posts, images and scripts) but hides the response.

CORS lets a server opt specific origins back in. A request from `https://app.example.com` to `https://api.example.com` carries an `Origin: https://app.example.com` header, which the browser sets and page scripts cannot forge. The server replies with `Access-Control-Allow-Origin: https://app.example.com`, and the browser compares the two. Match: JavaScript gets the response. No match or no header: JavaScript gets a `TypeError`.

> [!WARNING] CORS is not authentication
> Anyone can call your API from `curl` with any `Origin` header they like. CORS only decides whether *a browser* exposes the response to *a page*. Your API still has to authenticate the caller (a token or session) and authorise every action on the server.

The distinction from **Cross-Site Request Forgery (CSRF)** matters too. CSRF is an attack where the evil page *sends* a state-changing request using the user's cookies; it does not need to read the response. CORS does not stop a simple cross-origin `POST` from being sent, so CORS is not a CSRF defence — see [[b3-csrf]]. Preflight does block non-simple requests until the server agrees, which is why a JSON API that rejects non-JSON content types is harder to attack, but rely on SameSite cookies and CSRF tokens, not on CORS.

## Simple vs Non-Simple Requests {#b3-cors-simple-requests}

A **simple request** is a cross-origin request the browser sends immediately, without asking the server first. A **non-simple request** (the spec's term is "not a CORS-safelisted request") is one the browser will not send until a preflight has succeeded. The dividing line is historical: before CORS existed, a page could already make a cross-origin `GET` with an `<img>` or `<script>` tag and a cross-origin `POST` with an HTML `<form>`. Servers had to cope with those requests anyway, so letting `fetch` send them too adds no new risk. Anything a form could *not* send — a `DELETE`, a JSON body, a custom header — might hit a server that assumed it could only come from its own pages, so the browser asks first.

The rules from the Fetch Standard are:

| Condition | Allowed in a simple request |
|---|---|
| Method | `GET`, `HEAD` or `POST` only |
| Request headers set by your code | Only `Accept`, `Accept-Language`, `Content-Language`, `Content-Type` and `Range` (a single byte range), each value at most 128 bytes and without certain unsafe bytes |
| `Content-Type` value | Only `application/x-www-form-urlencoded`, `multipart/form-data` or `text/plain` (parameters such as `charset` are allowed) |
| Body | Not a `ReadableStream`; with XMLHttpRequest, no listeners on `xhr.upload` |

Headers the browser adds itself (`User-Agent`, `Origin`, `Cookie`, `Accept-Encoding` and the other forbidden request headers) do not count. Only the headers *you* set are checked.

The rules can be expressed as a function. This one checks the method and header conditions (it ignores the byte-size limits and body rules for brevity) and reports why a request would be preflighted:

```js title="preflight-check.js"
const SAFELISTED_METHODS = new Set(['GET', 'HEAD', 'POST']);
const SAFELISTED_CONTENT_TYPES = new Set([
  'application/x-www-form-urlencoded',
  'multipart/form-data',
  'text/plain',
]);
const SAFELISTED_HEADERS = new Set([
  'accept', 'accept-language', 'content-language', 'content-type', 'range',
]);

// Returns the reasons a cross-origin fetch would need a preflight (empty = simple).
function preflightReasons(method, headers = {}) {
  const reasons = [];
  if (!SAFELISTED_METHODS.has(method.toUpperCase())) {
    reasons.push(`method ${method} is not GET, HEAD or POST`);
  }
  for (const [name, value] of Object.entries(headers)) {
    const lower = name.toLowerCase();
    if (!SAFELISTED_HEADERS.has(lower)) {
      reasons.push(`header ${name} is not safelisted`);
    } else if (lower === 'content-type') {
      const essence = value.split(';')[0].trim().toLowerCase();
      if (!SAFELISTED_CONTENT_TYPES.has(essence)) {
        reasons.push(`Content-Type ${essence} is not a form or text type`);
      }
    }
  }
  return reasons;
}

const cases = [
  ['GET', {}],
  ['POST', { 'Content-Type': 'text/plain;charset=UTF-8' }],
  ['POST', { 'Content-Type': 'application/json' }],
  ['GET', { Authorization: 'Bearer abc' }],
  ['DELETE', {}],
];
for (const [method, headers] of cases) {
  const reasons = preflightReasons(method, headers);
  console.log(method, JSON.stringify(headers), '->',
    reasons.length ? `preflight (${reasons.join('; ')})` : 'simple');
}
```

```output
GET {} -> simple
POST {"Content-Type":"text/plain;charset=UTF-8"} -> simple
POST {"Content-Type":"application/json"} -> preflight (Content-Type application/json is not a form or text type)
GET {"Authorization":"Bearer abc"} -> preflight (header Authorization is not safelisted)
DELETE {} -> preflight (method DELETE is not GET, HEAD or POST)
```

The output shows the cases that surprise people. A `POST` with a string body is simple, because `fetch` labels a string body `text/plain;charset=UTF-8`. The moment you set `Content-Type: application/json` — which nearly every API client does — the request becomes non-simple. And an `Authorization` header alone makes even a `GET` non-simple, so almost every token-authenticated API call from a browser is preflighted.

Two consequences are worth remembering. First, **simple does not mean allowed**: a simple request is sent without asking, but its response is still hidden unless it carries a matching `Access-Control-Allow-Origin`. The server has already done the work (and any side effect) by then. Second, some engineers deliberately send JSON as `text/plain` to avoid preflights. It works, but it means the server must parse a body it cannot identify by type, and it removes the protection preflight gives a JSON-only endpoint. Prefer caching the preflight (below) over disguising requests.

## Preflight Requests (OPTIONS) {#b3-cors-preflight}

A **preflight** is an automatic `OPTIONS` request the browser sends before a non-simple cross-origin request, asking the server whether the real request is allowed. Your code never writes it and cannot see it from JavaScript; it appears in the DevTools network panel as a separate row (Chrome groups it with the `Preflight` type).

Take this call from a page on `https://app.example.com`:

```js title="update-profile.js"
await fetch('https://api.example.com/users/7', {
  method: 'PUT',
  headers: {
    'Content-Type': 'application/json',
    Authorization: 'Bearer eyJhbGciOi...',
  },
  body: JSON.stringify({ name: 'Ada' }),
});
```

It needs a browser and a real API, so it is not run here. The browser first sends:

```http
OPTIONS /users/7 HTTP/1.1
Host: api.example.com
Origin: https://app.example.com
Access-Control-Request-Method: PUT
Access-Control-Request-Headers: authorization,content-type
```

The preflight carries the **origin**, the **method** the real request will use, and the **names** (never the values) of the non-safelisted headers, lower-cased and sorted. It never carries a body, cookies or the `Authorization` value. A server that agrees answers with an "ok" status (any `2xx`; `204 No Content` is common):

```http
HTTP/1.1 204 No Content
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: Authorization, Content-Type
Access-Control-Max-Age: 600
Vary: Origin
```

The browser checks that the origin matches, that `PUT` is in the allowed methods (or is a simple method), and that every requested header is listed. Only then does it send the real `PUT`. The real response must *again* carry `Access-Control-Allow-Origin`; passing the preflight does not exempt it.

```mermaid title="A preflighted request from start to finish"
sequenceDiagram
  participant JS as Page script
  participant B as Browser
  participant API as api.example.com
  JS->>B: fetch PUT /users/7
  B->>API: OPTIONS /users/7 with Origin and Request-Method
  API-->>B: 204 with Allow-Origin, Allow-Methods, Allow-Headers
  B->>B: check origin, method, headers
  B->>API: PUT /users/7 with body
  API-->>B: 200 with Allow-Origin
  B-->>JS: Response is readable
```

If any check fails, the browser never sends the `PUT`. That is the protection preflight adds: unlike a simple request, a non-simple request does not reach the server's business logic until the server has agreed.

**Caching.** Preflights cost a full round trip before every request, which on a high-latency mobile link can double the time to the first byte. `Access-Control-Max-Age` tells the browser how many seconds it may reuse the answer for the same origin, URL and credentials mode. Without the header the cache lifetime is 5 seconds. Browsers cap the value: Chromium at 7,200 seconds (2 hours) and Firefox at 86,400 seconds (24 hours). The cache is per URL, so an API with `/users/1`, `/users/2` and so on still preflights each distinct path once.

**What servers get wrong.** The `OPTIONS` request has no `Authorization` header and no cookies, so an API that runs authentication middleware before CORS handling answers it with `401`, and the preflight fails even though the real request would have been fine. Routers that have no `OPTIONS` handler answer `404` or `405`. Both show up in the console as a preflight failure. The fix is to answer preflights before authentication — most CORS middleware does this if it is registered first. A preflight that is answered with a redirect also fails: the preflight must get a `2xx` response directly.

## Access-Control-* Headers {#b3-cors-headers}

CORS is made of a small set of HTTP headers. Two are request headers the browser sets; the rest are response headers the server sets. Knowing exactly what each one controls is most of the skill.

| Header | Sent by | In which response | Meaning |
|---|---|---|---|
| `Origin` | Browser | — | The requesting page's origin; set by the browser, not by scripts |
| `Access-Control-Request-Method` | Browser | — | Preflight only: the method of the coming request |
| `Access-Control-Request-Headers` | Browser | — | Preflight only: the non-safelisted header names |
| `Access-Control-Allow-Origin` | Server | Preflight and actual | The one origin allowed to read, or `*` |
| `Access-Control-Allow-Methods` | Server | Preflight | Methods allowed for the actual request |
| `Access-Control-Allow-Headers` | Server | Preflight | Request headers allowed on the actual request |
| `Access-Control-Allow-Credentials` | Server | Preflight and actual | `true` lets credentialed requests through |
| `Access-Control-Expose-Headers` | Server | Actual | Extra response headers JavaScript may read |
| `Access-Control-Max-Age` | Server | Preflight | Seconds the preflight result may be cached |

**`Access-Control-Allow-Origin`** (often shortened to ACAO) takes exactly one value: a single origin such as `https://app.example.com`, or `*` meaning "any origin". It cannot be a list, and it cannot contain a wildcard pattern such as `https://*.example.com`. A server that wants to allow several origins must read the request's `Origin`, check it against an allowlist, and echo it back when it matches. Comparison is exact: `https://app.example.com` and `https://app.example.com/` (trailing slash) are different strings, and the second never matches.

**`Vary: Origin`** is not a CORS header but belongs with it. When the server echoes the origin, the response for `app.example.com` differs from the response for `admin.example.com`. Without `Vary: Origin`, a Content Delivery Network (CDN) or the browser's HTTP cache can store the first response and serve it to the second origin, whose request then fails for no visible reason.

**`Access-Control-Allow-Methods`** and **`Access-Control-Allow-Headers`** answer the preflight's questions. Simple methods (`GET`, `HEAD`, `POST`) are always allowed and need not be listed. Header names are case-insensitive. Both accept `*` as a wildcard, but only for requests without credentials, and `*` in `Allow-Headers` never covers `Authorization` — that one must be named explicitly.

**`Access-Control-Expose-Headers`** solves a different problem. Even when a cross-origin response is readable, JavaScript sees only the **CORS-safelisted response headers**: `Cache-Control`, `Content-Language`, `Content-Length`, `Content-Type`, `Expires`, `Last-Modified` and `Pragma`. If your API returns pagination in `Link` or an ID in `X-Request-Id`, `response.headers.get('X-Request-Id')` returns `null` until the server adds `Access-Control-Expose-Headers: X-Request-Id`. There is no error message for this — the header looks absent — which makes it a common source of confusion.

**`Access-Control-Max-Age`** and **`Access-Control-Allow-Credentials`** are covered in the preflight and credentials sections. One header value to never use is `Access-Control-Allow-Origin: null`. The `null` origin is sent by sandboxed iframes, `file:` pages and some redirects, and an attacker can produce it on purpose with `<iframe sandbox>`, so allowing it allows anyone.

## Credentials in CORS {#b3-cors-credentials}

**Credentials** in CORS means cookies, HTTP authentication and TLS client certificates — the things the browser attaches automatically. An `Authorization: Bearer` header your code sets is *not* a credential in this sense; it is an ordinary (non-safelisted) header.

By default, `fetch` sends credentials only to the same origin (`credentials: 'same-origin'`). For a cross-origin request that needs the user's session cookie, the page must opt in:

```js title="fetch-with-cookies.js"
const res = await fetch('https://api.example.com/me', {
  credentials: 'include', // attach cookies for api.example.com
});
```

With XMLHttpRequest the equivalent is `xhr.withCredentials = true`. Opting in on the client is only half the handshake. For the browser to expose a credentialed response, the server must reply with both:

```http
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Credentials: true
```

And with credentials, **every wildcard is disabled**. `Access-Control-Allow-Origin: *` is rejected, and `*` in `Allow-Methods`, `Allow-Headers` and `Expose-Headers` is treated as the literal header name `*`, not as "everything". The reason is the threat model from the start of the lesson: a response that depends on the user's cookies is private to that user, and `*` would let every site on the internet read it. The server must name the origin it trusts.

The same rule applies to the preflight. A credentialed `PUT` is preflighted (the preflight itself is always sent *without* cookies), and the preflight response must also include `Access-Control-Allow-Credentials: true`, or the browser never sends the real request.

**Cookies may still not be sent even when CORS is correct**, because cookie rules apply on top. A cookie set with `SameSite=Lax` (the default in Chromium when no `SameSite` attribute is given) or `SameSite=Strict` is not attached to cross-*site* subresource requests. `app.example.com` calling `api.example.com` is cross-origin but **same-site** (both under `example.com`), so Lax cookies are sent. `myapp.com` calling `api.other.com` is cross-site, so the cookie needs `SameSite=None; Secure`, and even then browsers that block third-party cookies (Safari, Firefox in strict mode, Chrome when the user chooses it) may drop it. See [[b3-same-site-vs-same-origin]] and [[b3-third-party-cookies]]. When a credentialed CORS request "works but the user is logged out", check the cookie's attributes in the Application panel before touching CORS headers.

| Client setting | Server needs | Wildcards allowed? |
|---|---|---|
| `credentials: 'omit'` or `'same-origin'` (cross-origin) | `Access-Control-Allow-Origin` | Yes |
| `credentials: 'include'` | Exact origin + `Access-Control-Allow-Credentials: true` | No |

## CORS Error Messages & Debugging {#b3-cors-errors}

A **CORS error** is the browser refusing to give a cross-origin response to JavaScript because the CORS checks failed. Debugging it is hard at first for one reason: **JavaScript is told almost nothing**. Whatever went wrong, `fetch` rejects with a generic `TypeError` — `Failed to fetch` in Chromium, `NetworkError when attempting to fetch resource.` in Firefox, `Load failed` in Safari — the same error as a DNS failure or a dropped connection. The browser hides the details deliberately: telling a script *why* a cross-origin request failed would leak information about the other server. The useful details go to the DevTools console, which page scripts cannot read.

So the first rule of debugging CORS is: **read the console message, then the network panel, not the JavaScript error**. Chromium's messages follow a pattern: `Access to fetch at '<url>' from origin '<origin>' has been blocked by CORS policy:` followed by the reason. The common reasons and their fixes:

| Console reason (Chromium wording, abbreviated) | What it means | Fix |
|---|---|---|
| No 'Access-Control-Allow-Origin' header is present | The response had no ACAO at all | Add CORS handling — or the server errored before adding it |
| The 'Access-Control-Allow-Origin' header has a value '...' that is not equal to the supplied origin | Allowlist mismatch (often `http` vs `https`, a port, or a trailing slash) | Fix the allowlist entry |
| Response to preflight request doesn't pass access control check: It does not have HTTP ok status | The `OPTIONS` got `401`, `404`, `405` or `500` | Answer `OPTIONS` before auth and routing |
| Request header field authorization is not allowed by Access-Control-Allow-Headers | Header missing from the preflight answer | Add it to `Allow-Headers` |
| The value of the 'Access-Control-Allow-Origin' header must not be the wildcard '*' when the request's credentials mode is 'include' | `*` with cookies | Echo the exact origin and add `Allow-Credentials: true` |
| Redirect is not allowed for a preflight request | `OPTIONS` was redirected (for example `http` to `https`, or a missing trailing slash) | Call the final URL directly |

The single most misleading case is the **error response without CORS headers**. Your API throws, the framework's error handler returns a `500` (or the gateway returns `502`, or auth returns `401`) — and that error path skips the CORS middleware. The browser sees a response with no `Access-Control-Allow-Origin` and reports a CORS error, hiding the real status. The network panel shows the true status code, so always check it. The fix is to add CORS headers on every response, including errors (in nginx, `add_header ... always`).

A systematic procedure:

1. **Open the Network panel** and find the failing request. If there is an `OPTIONS` row before it, the preflight is the problem; look at its status and response headers.
2. **Compare headers** in the failing response with what the request needs: does ACAO exactly equal the `Origin` request header? Are the requested method and headers allowed? Are credentials involved?
3. **Reproduce with curl**, sending the browser's headers yourself, to see exactly what the server returns:

```bash
curl -i -X OPTIONS https://api.example.com/users/7 \
  -H 'Origin: https://app.example.com' \
  -H 'Access-Control-Request-Method: PUT' \
  -H 'Access-Control-Request-Headers: authorization,content-type'
```

4. **Fix it on the server** (or remove the cross-origin call with a proxy). Changing the `fetch` call cannot grant permission.

> [!MISTAKE] mode: 'no-cors' does not fix CORS
> `fetch(url, { mode: 'no-cors' })` makes the error disappear because it asks for an **opaque response**: `status` is `0`, headers are empty and the body cannot be read. It is meant for things like caching a cross-origin image in a service worker, not for reading data. If the console error goes away and your data is empty, this is why.

Browser extensions that "disable CORS" and launching Chrome with `--disable-web-security` also hide the problem only on your machine; your users still see the error.

## How it works internally

When a script calls `fetch`, the browser's fetch algorithm decides the request's **mode**. Requests from `fetch` and XMLHttpRequest use `cors` mode by default; `<img>`, `<script>` and `<link>` without a `crossorigin` attribute use `no-cors` mode, which is why they can load cross-origin resources but scripts cannot read their bytes.

For a `cors`-mode request to another origin, the algorithm runs roughly as follows:

1. Add the `Origin` header.
2. If the request is not CORS-safelisted, look in the **preflight cache** for a match on origin, URL, credentials mode, method and header names. On a miss, send the preflight, check it, and store the result for `Max-Age` seconds. On failure, stop with a network error.
3. Send the actual request. If it is credentialed, attach cookies (subject to SameSite and third-party cookie rules).
4. Run the **CORS check** on the response: ACAO must be `*` (non-credentialed only) or byte-for-byte equal to the request origin; for credentialed requests, `Access-Control-Allow-Credentials` must be exactly `true`.
5. On success, return a `cors`-type `Response` that exposes only safelisted headers plus `Expose-Headers`. On failure, return a network error — the body is discarded, and JavaScript sees `TypeError`.

The check runs on the *response*, after the server processed the request. That is why a blocked simple `POST` can still create a record on the server — and why the server's own authorization is what actually protects data.

Redirects are followed for the actual request, with each hop checked; if a redirect crosses to another origin, the browser sets `Origin` to `null` for the rest of the chain, so the final server must handle that (or better, avoid cross-origin redirects).

## In real systems

**Separate API domain.** The common production shape is a Single-Page Application (SPA) on `app.example.com` with an API on `api.example.com`. The API's CORS configuration lists the app's production origin, its staging origin and `http://localhost:5173` for development (only in non-production config). [[b3-cors-server-config]] shows how to write this safely in Express, Spring and nginx.

**Avoiding CORS entirely.** Many teams serve the API under the same origin as the app — `app.example.com/api/*` routed by a reverse proxy, CDN rule or a Backend-for-Frontend (BFF). Same-origin requests need no CORS and no preflights, cookies are first-party, and there is no allowlist to maintain. In development, the dev server's proxy does the same job; see [[b3-cors-proxy]].

**Public APIs.** An API meant to be called from any website without user credentials (a public data feed, a font or map tile server) can safely send `Access-Control-Allow-Origin: *`, because its responses do not depend on who is asking.

**Before CORS.** Cross-origin data used to be loaded with JSONP, which executes the other server's response as a script. It still exists in old APIs; [[b3-jsonp-legacy]] explains why it was replaced.

## Trade-offs and alternatives

| Approach | Strengths | Costs |
|---|---|---|
| CORS on the API | Frontend and API deploy independently; fine-grained origin allowlist | Preflight latency; easy to misconfigure; cross-site cookies increasingly blocked |
| Same-origin reverse proxy / BFF | No CORS, no preflights, first-party cookies | One more hop to run; couples routing of app and API |
| `Access-Control-Allow-Origin: *` | Simplest for public, credential-free data | Cannot be used with cookies; wrong for anything user-specific |
| JSONP | Works in very old browsers | Runs remote code in your page; `GET` only; no error handling |

For new systems with a single frontend, the same-origin approach is usually the simplest. CORS earns its keep when several independent frontends, partners or third-party sites call the API.

## Common mistakes

- **Reflecting any `Origin`.** Echoing the request's `Origin` without checking it, combined with `Allow-Credentials: true`, lets every website read every logged-in user's data. Always check against an explicit allowlist.
- **Loose origin matching.** `origin.endsWith('example.com')` also matches `https://evilexample.com`; `origin.includes('example.com')` matches `https://example.com.evil.net`. Compare exact strings, or parse with `new URL(origin)` and compare the hostname.
- **Trying to fix CORS in the frontend** by adding `Access-Control-Allow-Origin` to the *request*. It is a response header; sending it from the client does nothing except make the request non-simple.
- **Authentication before CORS** so `OPTIONS` gets `401`. Register CORS handling first.
- **Missing CORS headers on error responses**, which turns every `500` into a misleading CORS error.
- **Forgetting `Vary: Origin`** when echoing origins, so a cache serves one origin's response to another.
- **Thinking CORS protects the API.** It protects users' browsers. Server-side authorization is still required.

## Interview perspective

**"What is CORS and why does it exist?"** A strong answer starts with the Same-Origin Policy and the user's cookies: browsers hide cross-origin responses so a malicious site cannot read data using the user's session. CORS is the server's opt-in to let specific origins read, enforced by the browser.

**"Why does my request work in curl but fail in the browser?"** Because CORS is enforced only by browsers. curl has no Same-Origin Policy to relax. Mention that the request may still have reached the server.

**"When is a preflight sent?"** For a non-safelisted method, any non-safelisted request header (such as `Authorization`), or a `Content-Type` other than the three form/text types. Mention `Max-Age` caching and its browser caps as the follow-up.

**"Why can't I use `*` with cookies?"** Credentialed responses are private to the user; a wildcard would let every site read them, so the spec requires an exact origin and `Allow-Credentials: true`.

**Follow-ups to expect:** CORS versus CSRF (CORS controls reading; CSRF is about sending), how a BFF avoids CORS, and why `mode: 'no-cors'` gives an unusable response.

```quiz
Q: A page on `https://app.example.com` sends a cross-origin simple `POST` to an API that returns no CORS headers. What happens?
- [ ] The browser never sends the request
- [x] The server receives and processes the request, but the page's script cannot read the response
- [ ] The request succeeds because simple requests are exempt from CORS
- [ ] The browser sends an OPTIONS request first and stops there
> Simple requests are sent without asking, so the server runs its handler. The CORS check then fails on the response and the script gets a `TypeError`. "Exempt" is the tempting wrong answer: simple requests skip only the preflight, not the response check.
```

```quiz
Q: Which of these `fetch` calls from another origin triggers a preflight?
- [ ] `fetch(url)`
- [ ] `fetch(url, { method: 'POST', body: 'hello' })`
- [x] `fetch(url, { headers: { Authorization: 'Bearer t' } })`
- [ ] `fetch(url, { method: 'HEAD' })`
> `Authorization` is not a CORS-safelisted request header, so even a `GET` with it is preflighted. A string body is sent as `text/plain`, which is safelisted, so that `POST` is simple.
```

```quiz
Q: The API sends `Access-Control-Allow-Origin: *` and the page uses `credentials: 'include'`. What happens?
- [ ] It works; `*` allows every origin
- [ ] It works only on same-site origins
- [x] The browser blocks the response; credentialed requests need the exact origin and `Access-Control-Allow-Credentials: true`
- [ ] The browser sends the request without cookies and succeeds
> The spec forbids the wildcard with credentials because a response built from the user's cookies is private. The browser does not silently drop the cookies; it fails the CORS check.
```

```quiz
Q: A cross-origin response is readable, but `res.headers.get('X-Total-Count')` returns `null` though the header is visible in DevTools. Why?
- [ ] The header name is case-sensitive
- [x] The server did not list it in `Access-Control-Expose-Headers`
- [ ] Custom headers are never readable cross-origin
- [ ] The response was opaque
> Only CORS-safelisted response headers are exposed by default. Listing the header in `Access-Control-Expose-Headers` makes it readable. An opaque response would not have a readable body either.
```

## Practice

1. Open any site's DevTools, call `fetch('https://example.org')` from the console, and read the exact console message. Then identify which row of the error table it matches.
2. For each request, say whether it is preflighted and list the `Access-Control-Request-Headers` value: a `GET` with `Accept: application/json`; a `POST` with a `FormData` body; a `PATCH` with `Content-Type: application/json` and `X-Trace-Id`.
3. Write the full set of response headers for a preflight and actual response that allow `https://shop.example` to send a credentialed `DELETE` with an `Authorization` header and read an `ETag` response header.
4. Use `preflightReasons` above and extend it to check the 128-byte limit on safelisted header values.

## Quick revision {#quick-revision}

- Same-Origin Policy: scripts cannot read cross-origin responses by default. CORS is the server's opt-in, enforced by browsers only.
- CORS controls reading responses; simple requests still reach the server. It is not authentication and not a CSRF defence.
- Simple request: `GET`/`HEAD`/`POST`, only safelisted headers, `Content-Type` only form-urlencoded, multipart or `text/plain`.
- `application/json`, `Authorization`, custom headers, `PUT`/`PATCH`/`DELETE` trigger an `OPTIONS` preflight with `Access-Control-Request-Method` and `-Headers`.
- Preflight must get a `2xx` without redirects; answer it before auth. Cache with `Access-Control-Max-Age` (default 5 s; Chromium caps 2 h, Firefox 24 h).
- ACAO is one exact origin or `*`; no lists or patterns. Echo from an allowlist and send `Vary: Origin`. Never allow `null`.
- `credentials: 'include'` needs exact origin + `Access-Control-Allow-Credentials: true`; all wildcards stop working. SameSite and third-party cookie rules still apply.
- JS reads only safelisted response headers unless `Access-Control-Expose-Headers` lists more.
- JS sees only `TypeError`; read the console and network panel. Error responses without CORS headers masquerade as CORS errors.
- `mode: 'no-cors'` gives an opaque, unreadable response.

## Key takeaways {#key-takeaways}

- CORS is a browser-enforced, server-granted exception to the Same-Origin Policy for reading cross-origin responses.
- Requests a 1990s HTML form could make are sent directly; anything else waits for a successful preflight.
- The server, not the client, fixes CORS — or the architecture removes the cross-origin call with a same-origin proxy.
- Credentials demand an exact origin and `Allow-Credentials: true`, and cookie rules can still block the session.
- Debug from the console message and the network panel, and make sure every response, including errors, carries the CORS headers.
- Your API must still authenticate and authorise every request, because non-browser clients ignore CORS completely.
