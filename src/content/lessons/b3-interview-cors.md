---
summary: Cross-Origin Resource Sharing (CORS) is how a server tells the browser that a page from another origin may read its responses. You will follow a cross-origin request end to end — simple requests, preflights, credentials and errors — and learn to explain what CORS protects, what it does not, and how to fix it correctly.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why CORS exists as a controlled relaxation of the same-origin policy
  - Trace a simple request and a preflighted request header by header
  - Configure credentialed CORS correctly, including why `*` is not allowed with cookies
  - Debug common CORS errors from the browser console message
  - Explain what CORS does not protect against, such as CSRF and server-to-server calls
---

## Introduction

Your frontend runs on `https://app.example.com` and calls an API on `https://api.example.com`. The request leaves the browser, the server handles it and replies `200 OK` — and yet your code gets `TypeError: Failed to fetch` and the console says the request was "blocked by CORS policy". This is one of the most common confusions in web development, and one of the most common interview questions, because answering it well requires understanding what the browser is protecting and from whom.

The short version: the **same-origin policy** ([[b3-interview-same-origin]]) stops a page from *reading* responses from another origin. **Cross-Origin Resource Sharing (CORS)** is an HTTP-header protocol that lets the *server* opt in to being read by specific other origins. The browser enforces it; the server only declares its policy.

This lesson follows a request end to end. The header reference is in [[b3-cors-headers]], preflights in [[b3-cors-preflight]], and credentials in [[b3-cors-credentials]].

## Before you start

- **What an origin is** — scheme + host + port. See [[b3-origin-definition]].
- **HTTP methods and headers** — GET, POST, `Content-Type`, request vs response headers.
- **`fetch`** — making requests from JavaScript and the `mode`/`credentials` options. See [[b3-fetch]].

## The intuition

Imagine your browser is a courier who carries letters for many clients at once and holds keys to all their mailboxes (their cookies). A shady website, `evil.example`, asks the courier: "Please fetch the contents of the user's bank inbox and hand them to me." If the courier obliged, any site you visit could read your email, bank balance and private messages — using *your* logged-in session.

So the courier has a rule: it will fetch things on behalf of a site, but it will only *hand the contents back* if the owner of the other mailbox has explicitly said "this particular site may read my mail". CORS is that permission note, written in response headers.

Where the analogy stops: the courier still *delivers* many requests before checking permission — the server may receive and act on the request. CORS controls who can read the answer, not whether the request reaches the server. That distinction is the heart of most good interview answers.

## What counts as cross-origin

Two URLs are **same-origin** if scheme, host and port all match. `https://app.example.com` and `https://api.example.com` differ in host, so they are cross-origin, even though they share a site. `http://` vs `https://`, or port `3000` vs `8080` on `localhost`, are also cross-origin — which is why local development with a frontend on one port and an API on another hits CORS immediately.

CORS applies to requests made by scripts — `fetch`, `XMLHttpRequest` — and to some resource loads that opt in, such as fonts, `<img crossorigin>` used in a canvas, and module scripts. Plain `<img>`, `<script src>` and `<link rel="stylesheet">` loads can embed cross-origin resources without CORS; the page can display them but not read their raw bytes.

## Simple requests

Some requests are allowed to be sent without asking first. The Fetch standard calls these **CORS-safelisted** requests; most people say **simple requests**. A request is simple when:

- the method is `GET`, `HEAD` or `POST`;
- the only manually set headers are safelisted ones such as `Accept`, `Accept-Language`, `Content-Language` and `Content-Type`;
- `Content-Type`, if set, is `text/plain`, `multipart/form-data` or `application/x-www-form-urlencoded`.

These are exactly the requests an HTML form or an `<img>` could already send before CORS existed, so allowing them adds no new risk to servers. See [[b3-cors-simple-requests]].

```mermaid title="A simple cross-origin GET"
sequenceDiagram
  participant P as Page on app.example.com
  participant B as Browser
  participant S as api.example.com
  P->>B: fetch("https://api.example.com/items")
  B->>S: GET /items with Origin app.example.com
  S-->>B: 200 OK with Access-Control-Allow-Origin app.example.com
  B-->>P: Response readable by the page
```

The browser adds the **`Origin`** request header itself; page code cannot forge it. The server answers normally and includes **`Access-Control-Allow-Origin`** (ACAO). The browser compares: if ACAO equals the page's origin (or is `*` for a non-credentialed request), the page can read the response. If not, the browser **still received the response** but hides it, and `fetch` rejects with a `TypeError`. The server has already done the work — which is why a "simple" `POST` that deletes something is not protected by CORS.

## Preflighted requests

Anything else — `PUT`, `DELETE`, `PATCH`, a `Content-Type: application/json` body, an `Authorization` header, any custom header like `X-Request-Id` — could not have been sent by a pre-CORS web page. An old server might assume such requests only come from trusted clients. So before sending one, the browser asks permission with a **preflight**: an `OPTIONS` request describing what it is about to do.

```http title="Preflight request (sent by the browser)"
OPTIONS /items/42 HTTP/1.1
Host: api.example.com
Origin: https://app.example.com
Access-Control-Request-Method: PUT
Access-Control-Request-Headers: authorization, content-type
```

```http title="Preflight response (from the server)"
HTTP/1.1 204 No Content
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: Authorization, Content-Type
Access-Control-Max-Age: 600
Vary: Origin
```

If the response allows the origin, method and every requested header, the browser sends the real `PUT`, which must *also* carry `Access-Control-Allow-Origin` for its response to be readable. If the preflight fails, the real request is **never sent** — that is the protection preflights give servers.

`Access-Control-Max-Age` lets the browser cache the preflight result so it does not repeat it for every call. Browsers cap it: Chromium at 2 hours (7200 seconds), Firefox at 24 hours. Preflight responses must be successful (2xx); a redirect or `401` on the `OPTIONS` request fails the preflight, which is a common bug when authentication middleware runs before CORS handling. See [[b3-cors-preflight]].

## Credentials

By default a cross-origin `fetch` does not send cookies (`credentials: 'same-origin'`). To send them, the page must ask: `fetch(url, { credentials: 'include' })`. Then the server must opt in more strictly:

- `Access-Control-Allow-Credentials: true` must be present.
- `Access-Control-Allow-Origin` must be the **exact origin**, not `*`.
- `Access-Control-Allow-Headers` and `Allow-Methods` likewise cannot use `*` as a wildcard for credentialed requests.

The reason is that credentialed responses contain the user's private data. A wildcard would mean "any website may read this user's account", which is exactly what the same-origin policy exists to stop. Servers that need several allowed origins check the incoming `Origin` against an allow-list and echo it back, adding `Vary: Origin` so caches do not serve one origin's headers to another. Also note that cookies are subject to their own rules: a `SameSite=Lax` or `Strict` cookie is not sent on cross-site requests at all, whatever the CORS headers say ([[b3-cookie-samesite]]). See [[b3-cors-credentials]].

To let page code read response headers beyond the safelisted few (`Cache-Control`, `Content-Language`, `Content-Length`, `Content-Type`, `Expires`, `Last-Modified`, `Pragma`), the server lists them in `Access-Control-Expose-Headers`.

## Worked example: a server that gets CORS right

This Node program starts an HTTP server with an origin allow-list. It was not run against a browser for this lesson; the headers follow the Fetch standard.

```js title="server.js"
import http from 'node:http';

const ALLOWED = new Set(['https://app.example.com', 'http://localhost:5173']);

http.createServer((req, res) => {
  const origin = req.headers.origin;
  if (origin && ALLOWED.has(origin)) {
    res.setHeader('Access-Control-Allow-Origin', origin);   // echo, never '*'
    res.setHeader('Access-Control-Allow-Credentials', 'true');
  }
  res.setHeader('Vary', 'Origin');                          // caches key on Origin

  if (req.method === 'OPTIONS') {
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
    res.setHeader('Access-Control-Max-Age', '600');
    res.writeHead(204).end();                               // before any auth check
    return;
  }

  res.setHeader('Content-Type', 'application/json');
  res.end(JSON.stringify({ items: [1, 2, 3] }));
}).listen(8080);
```

Three details matter. The origin is echoed only if it is on the list, so an unknown site gets no ACAO header and the browser blocks reading. `Vary: Origin` prevents a CDN from caching a response with one origin's header and serving it to another. And the `OPTIONS` branch returns before authentication, because the browser never sends cookies or `Authorization` on a preflight. See [[b3-cors-server-config]].

## Reading CORS errors

The browser deliberately tells JavaScript almost nothing — `fetch` rejects with a bare `TypeError` — so that a page cannot use error details to probe another origin. The useful detail is in the console and the Network panel. Common messages and causes ([[b3-cors-errors]]):

| Console says | Usual cause |
|---|---|
| No 'Access-Control-Allow-Origin' header is present | Server did not add ACAO, or an error page (500, proxy 502) skipped the CORS middleware |
| The value of ACAO must not be the wildcard '*' when credentials mode is 'include' | Credentialed request with `*` |
| Response to preflight request doesn't pass access control check | `OPTIONS` route missing, returns 401/404, or redirects |
| Request header field x-foo is not allowed by Access-Control-Allow-Headers | Header missing from the allow-list |

In development, the simplest fix is often not CORS at all: a dev-server proxy (Vite's `server.proxy`) makes API calls same-origin from the browser's point of view. See [[b3-cors-proxy]].

```quiz
Q: A page on `https://a.com` sends `fetch('https://b.com/delete', { method: 'POST', body: 'id=5', headers: { 'Content-Type': 'application/x-www-form-urlencoded' } })`. `b.com` sends no CORS headers. What happens?
- [ ] The browser blocks the request before it is sent
- [x] The request is sent and processed; the page just cannot read the response
- [ ] The browser sends a preflight first
- [ ] The request is sent without the body
> This is a simple request, so no preflight. The server receives and acts on it; CORS only hides the response. That is why state-changing endpoints need CSRF protection, not just CORS.

Q: Why can't a credentialed response use `Access-Control-Allow-Origin: *`?
- [ ] Because `*` is invalid HTTP syntax
- [ ] Because it disables caching
- [x] Because it would let any website read responses that contain the user's private, logged-in data
- [ ] Because cookies are never sent cross-origin
> With credentials the response is personalised. The spec requires the server to name the exact origin it trusts, so a wildcard is rejected.
```

## How it works internally

CORS is implemented in the browser's network stack, not in JavaScript. In Chromium the check runs in the network service, outside the renderer process, so a compromised renderer cannot simply skip it. The response body for a blocked request is not delivered to the page at all. Responses from `mode: 'no-cors'` requests are **opaque**: status `0`, no headers, no readable body — useful only for things like service-worker caching, never for reading data ([[b3-fetch-mode]]).

## In real systems

APIs used by browser apps typically configure CORS at one layer — the API gateway, the framework (Spring's `CorsConfigurationSource`, Express's `cors` middleware) or the CDN — not in several places, because duplicate `Access-Control-Allow-Origin` headers are themselves a CORS error. Public read-only APIs and static assets on CDNs often use `Access-Control-Allow-Origin: *` without credentials, which is safe because no user-specific data is involved. Many teams avoid CORS entirely by serving the API under the same origin (`app.example.com/api`) through a reverse proxy.

## Trade-offs and alternatives

A same-origin reverse proxy removes preflights and CORS configuration but couples deployment of frontend and API. Bearer tokens in an `Authorization` header avoid cookie and `SameSite` complexity but always trigger a preflight, and storing tokens in JavaScript-readable storage exposes them to XSS ([[b3-interview-cookies-vs-storage]]). Preflight caching with `Access-Control-Max-Age` cuts latency for chatty APIs. JSONP — the old workaround of loading data as a `<script>` — executes arbitrary code from the other server and should not be used.

## Common mistakes

> [!MISTAKE] "CORS protects my API"
> CORS protects *users* from other websites reading their data through their browser. It does nothing against `curl`, server-to-server calls or a script running in Postman, which ignore CORS headers entirely. Authentication and authorisation still protect the API.

**Fixing CORS on the client.** Adding `Access-Control-Allow-Origin` as a *request* header does nothing; it is a response header. `mode: 'no-cors'` silences the error but gives an unreadable opaque response.

**Reflecting any `Origin`.** Echoing back every origin with `Allow-Credentials: true` is equivalent to having no same-origin protection. Always check against an allow-list.

**Forgetting `Vary: Origin`.** A cached response for one origin is served to another and fails unpredictably.

**Auth before preflight.** The `OPTIONS` request carries no credentials; requiring them makes every preflight fail.

## Interview perspective

> [!INTERVIEW] A strong end-to-end answer
> "The same-origin policy stops scripts from reading cross-origin responses. CORS lets a server opt in. The browser adds `Origin`; for simple requests it sends the request and only exposes the response if `Access-Control-Allow-Origin` matches. For non-simple requests — JSON bodies, custom headers, `PUT`/`DELETE` — it first sends an `OPTIONS` preflight, and only sends the real request if the server allows the origin, method and headers. With cookies, the server must send `Allow-Credentials: true` and an exact origin. CORS is enforced by browsers, so it is not API security, and simple requests still reach the server, so CSRF needs its own defence."

Follow-ups: *Why are some requests exempt from preflight?* (forms could always send them); *Why does my request work in Postman but not the browser?* (Postman does not enforce CORS); *How do you reduce preflight cost?* (`Max-Age`, avoid custom headers, same-origin proxy).

## Practice

1. For each request, say whether it is preflighted: `GET` with `Authorization`; `POST` with `Content-Type: text/plain`; `POST` with `application/json`; `DELETE` with no headers.
2. Write the minimal response headers for a credentialed `PATCH` from `https://admin.example.com` that sends `X-CSRF-Token`.
3. A CDN caches API responses and users on two frontends get intermittent CORS errors. Explain the cause and fix.
4. Explain why a `500` from your API shows up as a CORS error in the console.

## Quick revision {#quick-revision}

- Same-origin = same scheme, host and port. CORS lets servers allow cross-origin *reads*.
- Browser sends `Origin`; server replies `Access-Control-Allow-Origin`; browser decides whether JS can read.
- Simple: GET/HEAD/POST, safelisted headers, form-like `Content-Type` — sent without preflight.
- Otherwise `OPTIONS` preflight with `Access-Control-Request-Method/Headers`; real request only if allowed.
- `Max-Age` caches preflights (Chromium caps at 7200 s).
- Credentials: `credentials: 'include'` + `Allow-Credentials: true` + exact origin, no `*`; add `Vary: Origin`.
- `Expose-Headers` for non-safelisted response headers. `no-cors` gives opaque responses.
- CORS is not server security and not CSRF protection.

## Key takeaways {#key-takeaways}

- CORS relaxes the same-origin policy on the server's terms; the browser enforces it.
- Simple requests reach the server even when the response is blocked; preflights protect servers from non-simple requests.
- Credentialed CORS requires an exact, allow-listed origin and `Allow-Credentials: true`.
- Fix CORS on the server or with a same-origin proxy, never by tricks in client code.
- CORS protects users' data from other sites, not your API from direct callers.
