---
summary: Why browsers stop one website's JavaScript from reading another site's responses, and how Cross-Origin Resource Sharing lets a server safely opt in, including preflight requests, credentials and caching.
difficulty: intermediate
minutes: 45
objectives:
  - Decide whether two URLs are same-origin and explain what the same-origin policy blocks
  - Predict whether a fetch triggers a preflight and trace the OPTIONS exchange
  - Configure CORS headers correctly for credentialed requests, including Vary Origin
  - Debug a "blocked by CORS policy" error and distinguish it from an authentication failure
  - Explain why CORS is not an access-control mechanism for the server
---

## Introduction

You are logged in to your bank in one tab. In another tab you open a random website. That site's
JavaScript can ask your browser to send `fetch("https://bank.example/api/accounts")`, and your
browser would attach your bank cookies ([[c4-cookies]]). If the script could then read the
response, every website you visit could read your balance, your messages and your email.

Browsers prevent this with the **same-origin policy**: scripts may freely read responses from
their own origin, but not from other origins. That rule is essential, and it is also in the way
of perfectly legitimate designs, such as a single-page app on `app.example.com` calling an API
on `api.example.com`.

**Cross-Origin Resource Sharing (CORS)** is the controlled exception. The browser tells the
server which origin is asking, and the server answers with `Access-Control-*` headers saying
whether that origin may read the response. CORS is defined in the WHATWG Fetch standard and
implemented by every modern browser. For a backend engineer, it is the source of one of the
most common integration errors and one of the most misunderstood security topics: CORS loosens a
browser protection; it does not protect your server.

## Before you start

- [[c4-http]] and [[c4-http-methods]] — methods, headers and the `OPTIONS` method.
- [[c4-cookies]] — credentialed requests and `SameSite` are discussed here.
- [[b3-fetch]] is useful for the browser-side API; the examples here are self-explanatory.

## The intuition

Imagine an office building with a strict rule for its post room: a resident can receive any
letter, but a letter addressed to *another* company is handed to them only if that company has
left a note saying "it's fine for this resident to see our mail". The post room (browser)
enforces the rule. The other company (server) writes the note (CORS headers). Crucially, the
letter has still been *delivered* to the building; the rule controls who may open it.

Where the analogy stops working: someone who walks into the other company directly (curl,
Postman, a backend service) never passes through this post room at all. CORS exists only inside
browsers.

## Same-origin policy {#c4-same-origin-policy}

The **same-origin policy (SOP)** is the browser rule that a document or script from one origin
may not read data belonging to a different origin. It is the browser's basic isolation boundary
between websites, and CORS only makes sense as a controlled relaxation of it.

### What an origin is

An **origin** is the triple **(scheme, host, port)**. Two URLs are same-origin only when all three
match exactly. Path, query and fragment do not matter, and a default port is the same as no port
(`:443` for `https`, `:80` for `http`).

```js title="origins.js"
// Same-origin check: scheme, host and port must all be equal.
function sameOrigin(a, b) {
  return new URL(a).origin === new URL(b).origin;
}

const page = "https://app.example.com/dashboard";
for (const target of [
  "https://app.example.com/api/users",
  "http://app.example.com/api/users",
  "https://api.example.com/users",
  "https://app.example.com:8443/users",
  "https://app.example.com:443/users",
]) {
  console.log(target.padEnd(38), sameOrigin(page, target) ? "same-origin" : "cross-origin");
}
```

```output
https://app.example.com/api/users      same-origin
http://app.example.com/api/users       cross-origin
https://api.example.com/users          cross-origin
https://app.example.com:8443/users     cross-origin
https://app.example.com:443/users      same-origin
```

The scheme change (`http`), the subdomain change (`api.`) and the port change (`8443`) each make
the target cross-origin. `api.example.com` being "part of the same company" does not matter;
the browser compares strings, not ownership. Note that **same-site** (used by cookie `SameSite`)
is a looser notion: `app.example.com` and `api.example.com` are cross-origin but same-site.

### What the policy blocks, and what it does not

A common misconception is that the SOP stops cross-origin *requests*. Mostly it does not. The
web has always allowed pages to *send* to other origins and to *embed* their resources:

| Cross-origin action | Allowed? |
|---|---|
| `<img src>`, `<script src>`, `<link rel=stylesheet>`, `<iframe>`, `<video>` | Embedding allowed; the page cannot read the raw bytes |
| Submitting an HTML `<form>` to another origin | Sent; the page cannot read the response |
| Navigating or linking to another origin | Allowed |
| `fetch` / `XMLHttpRequest` and **reading** the response | Blocked unless the server allows it with CORS |
| Reading another origin's DOM in an iframe, or its cookies or storage | Blocked |

So the SOP is primarily about **reads**. The request may well reach the server; what the browser
withholds is the response body and headers from the calling script. That has two consequences
that shape the rest of this lesson. First, a cross-origin "simple" `POST` can still change state
on the server even though the attacker cannot read the reply — preventing that is the job of
CSRF defences ([[c9-csrf]]), not CORS. Second, for requests the old web could *not* send (a
`PUT`, a JSON body, a custom header), the browser asks the server first, which is the preflight.

Without the SOP, cookies and the browser's privileged network position (it can reach your
intranet and holds your logins) would let any page act as you and read the results. Before CORS,
developers worked around the SOP with JSONP — loading data as a `<script>` that called a
global function — which gave the remote server full script execution on your page and is now
considered unsafe ([[b3-jsonp-legacy]]). CORS replaced it with an explicit, header-based opt-in.

## Simple requests and preflight {#c4-cors-simple-preflight}

When a script makes a cross-origin request, the browser follows one of two paths. A **simple
request** is sent directly, with an `Origin` header, and the browser checks the response headers
before handing the response to the script. A **preflighted request** is preceded by an automatic
`OPTIONS` request — the **preflight** — that asks the server whether the real request is
permitted; the real request is only sent if the preflight's answer allows it.

The dividing line is historical. A request is "simple" if an ordinary HTML form or image tag
could already have sent it before CORS existed. Servers have always had to cope with those, so
the browser gains nothing by asking first. Anything beyond that might reach servers that never
expected cross-origin traffic of that shape, so the browser asks permission first.

### The simple-request rules

Per the Fetch standard, a request needs no preflight when all of these hold:

- the method is `GET`, `HEAD` or `POST`;
- the only headers set by the script are **CORS-safelisted** ones: `Accept`, `Accept-Language`,
  `Content-Language`, `Content-Type`, and `Range` with a simple byte range (headers the browser
  sets itself, like `User-Agent` or `Cookie`, do not count);
- `Content-Type`, if present, is `application/x-www-form-urlencoded`, `multipart/form-data` or
  `text/plain`;
- no upload event listeners on an `XMLHttpRequest` and no streaming request body.

The rules have more detail (for example a per-header length limit of 128 bytes for safelisted
values), but the program below captures the cases you meet daily.

```js title="preflight-check.js"
// Simplified version of the Fetch standard's "does this need a preflight?" rule.
const SIMPLE_METHODS = new Set(["GET", "HEAD", "POST"]);
const SIMPLE_TYPES = new Set([
  "application/x-www-form-urlencoded", "multipart/form-data", "text/plain",
]);
const SAFE_HEADERS = new Set(["accept", "accept-language", "content-language", "content-type"]);

function needsPreflight(method, headers = {}) {
  if (!SIMPLE_METHODS.has(method)) return `method ${method}`;
  for (const [name, value] of Object.entries(headers)) {
    const n = name.toLowerCase();
    if (!SAFE_HEADERS.has(n)) return `header ${name}`;
    if (n === "content-type" && !SIMPLE_TYPES.has(value.split(";")[0].trim())) {
      return `Content-Type ${value}`;
    }
  }
  return null;
}

for (const [method, headers] of [
  ["GET", {}],
  ["POST", { "Content-Type": "text/plain;charset=UTF-8" }],
  ["POST", { "Content-Type": "application/json" }],
  ["GET", { Authorization: "Bearer abc" }],
  ["DELETE", {}],
]) {
  const reason = needsPreflight(method, headers);
  console.log(method.padEnd(6), JSON.stringify(headers).padEnd(46),
    reason ? `preflight (${reason})` : "no preflight");
}
```

```output
GET    {}                                             no preflight
POST   {"Content-Type":"text/plain;charset=UTF-8"}    no preflight
POST   {"Content-Type":"application/json"}            preflight (Content-Type application/json)
GET    {"Authorization":"Bearer abc"}                 preflight (header Authorization)
DELETE {}                                             preflight (method DELETE)
```

The two lines that surprise people are the third and fourth: almost every real API call from a
single-page app sends JSON or an `Authorization` header, so **most API calls are preflighted**.
The second line is also worth noting: a `text/plain` POST is simple, which is why CORS alone
does not stop cross-site form-style writes.

### The preflight exchange

For `fetch("https://api.example.com/orders/7", { method: "PUT", headers: { "Content-Type":
"application/json" }, ... })` from `https://app.example.com`, the browser first sends:

```http title="Preflight request (sent by the browser automatically)"
OPTIONS /orders/7 HTTP/1.1
Host: api.example.com
Origin: https://app.example.com
Access-Control-Request-Method: PUT
Access-Control-Request-Headers: content-type
```

The preflight never carries cookies or the request body. The server must reply with a success
status (any 2xx) and headers that cover what was asked:

```http title="Preflight response"
HTTP/1.1 204 No Content
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: Content-Type, Authorization
Access-Control-Max-Age: 600
Vary: Origin
```

Only then does the browser send the real `PUT`, again with `Origin`, and the server's response
to *that* must also include `Access-Control-Allow-Origin`, or the script still cannot read it.

```mermaid title="A preflighted cross-origin PUT"
sequenceDiagram
  participant JS as Script on app.example.com
  participant B as Browser
  participant API as api.example.com
  JS->>B: fetch PUT /orders/7 (JSON)
  B->>API: OPTIONS /orders/7, Origin, Request-Method PUT
  API-->>B: 204, Allow-Origin, Allow-Methods, Allow-Headers
  B->>API: PUT /orders/7, Origin, JSON body
  API-->>B: 200, Allow-Origin, JSON
  B-->>JS: response readable
```

If the preflight fails — wrong status, missing or mismatched headers — the real request is
**never sent**, and the script sees a generic `TypeError: Failed to fetch`. The detailed reason
appears only in the browser console, deliberately, so a malicious page cannot use CORS errors to
probe which servers exist.

`Access-Control-Max-Age` lets the browser cache a successful preflight for that origin, URL and
request shape, saving a round trip on later calls. Browsers cap it: Chromium at 7200 seconds
(2 hours) and Firefox at 86400 seconds (24 hours); without the header the default is 5 seconds.

### Reading response headers

Even after a successful CORS check, a script can read only **CORS-safelisted response headers**:
`Cache-Control`, `Content-Language`, `Content-Length`, `Content-Type`, `Expires`,
`Last-Modified` and `Pragma`. To let the client read others, such as `Location` or a custom
`X-Request-Id`, the server must list them in `Access-Control-Expose-Headers`.

## Credentials, origins and cache variation {#c4-cors-credentials}

By default, a cross-origin `fetch` sends **no credentials**: no cookies, no HTTP authentication,
no client certificates. A request that should carry the user's session to another origin is a
**credentialed request**, and CORS applies stricter rules to it, because a credentialed response
contains *that user's* private data.

### Opting in on both sides

The client must ask explicitly:

```js title="Client fragment: sending cookies to another origin"
const res = await fetch("https://api.example.com/me", { credentials: "include" });
// XMLHttpRequest equivalent: xhr.withCredentials = true
```

The server must agree explicitly:

```http title="Response allowing a credentialed read"
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Credentials: true
Vary: Origin
```

With credentials, three rules apply:

1. `Access-Control-Allow-Origin` **must name the exact origin**. The wildcard `*` is rejected for
   credentialed requests. Otherwise a single header would let *every* website read every
   logged-in user's data.
2. `Access-Control-Allow-Credentials: true` must be present, on the preflight response and the
   actual response.
3. In `Allow-Headers`, `Allow-Methods` and `Expose-Headers`, `*` is treated as the literal name
   `*`, not a wildcard, so list them explicitly.

Cookies still obey their own rules. A cookie sent to `api.example.com` from a page on
`app.example.com` is a same-site request, so `SameSite=Lax` cookies are included. If the API is on
a different site (`api.other.com`), the cookie must be `SameSite=None; Secure`, and browsers
that block third-party cookies may refuse to send it at all ([[b3-third-party-cookies]]). That
fragility is one reason teams avoid cross-site cookie APIs.

### Allowing several origins safely

`Access-Control-Allow-Origin` holds one origin, not a list. To allow several (production,
staging, local development), the server reads the request's `Origin` header, checks it against an
**allowlist**, and echoes it back only if it matches. The dangerous shortcut is echoing *any*
`Origin` together with `Allow-Credentials: true`: that is equivalent to `*` with credentials,
except the browser can no longer stop it, and any website can read your users' data through
their own browsers ([[c9-cors-dynamic-origin]], [[c9-cors-wildcard-trap]]). Pattern-matching
mistakes are equally harmful: a check like `origin.endsWith("example.com")` accepts
`https://evilexample.com`. Compare full origins or anchor on `.example.com` with the scheme.

Also be careful with the `Origin: null` value, which browsers send from sandboxed iframes, local
files and some redirects. Never put `null` in an allowlist; attackers can produce it on purpose.

### Vary: Origin and caches

When the response's `Access-Control-Allow-Origin` depends on the request's `Origin`, the
response differs per origin. If a shared cache — a CDN, a reverse proxy ([[c4-reverse-proxies]])
or even the browser's HTTP cache — stores the response for origin A and serves it to a request
from origin B, B sees A's `Allow-Origin` and the browser blocks it; or worse, a cached
"allowed" response is served where it should not be. The fix is **`Vary: Origin`**, which tells
caches to key the stored response on the `Origin` header as well as the URL
([[c4-http-caching]]). Send it whenever the CORS headers are computed per origin, including on
responses where you decided *not* to allow the origin.

### Configuring it in Spring

Spring MVC handles preflights and headers for you once configured. With credentials, use exact
origins or `allowedOriginPatterns` (which echoes the matched origin), never `allowedOrigins("*")`
— Spring rejects `*` combined with credentials with an `IllegalArgumentException`.

```java title="WebConfig.java (Spring Boot 3, fragment of an application)"
@Configuration
class WebConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins("https://app.example.com", "http://localhost:5173")
            .allowedMethods("GET", "POST", "PUT", "DELETE")
            .allowedHeaders("Content-Type", "Authorization")
            .exposedHeaders("Location")
            .allowCredentials(true)
            .maxAge(600);
    }
}
```

Spring adds `Vary: Origin` (and the `Access-Control-Request-*` headers) automatically. If you use
Spring Security, enable CORS in the security filter chain with `http.cors(...)`; otherwise the
security filters may reject the cookie-less preflight with `401` before Spring MVC's CORS
handling runs, and the browser reports a CORS error rather than the real cause.

## Debugging CORS errors

A browser message such as "has been blocked by CORS policy: No
'Access-Control-Allow-Origin' header is present" means the browser received a response (or a
failed preflight) without acceptable CORS headers. The usual causes, in order of frequency:

1. **The server returned an error without CORS headers.** A `500` or `401` produced by an error
   handler, proxy or gateway often skips the CORS filter, so the real error is hidden behind a
   CORS message. Check the status in the Network tab and add CORS headers to error responses too.
2. **The preflight `OPTIONS` was not handled**: it returned `404`, `405` or `401` from an auth
   filter that demanded a token the preflight never carries.
3. **Origin mismatch**: `http` versus `https`, a missing port (`localhost:5173` versus
   `localhost:3000`), or a trailing slash written in the allowlist (`https://app.example.com/`
   is not an origin).
4. **Credentials with `*`**, or `Allow-Credentials` missing.

The fact that `curl` works proves nothing about CORS: curl does not enforce it. Conversely, a
CORS error does not mean the request did not reach the server — for simple requests it did, and
any side effects happened.

## In real systems

Many teams avoid CORS entirely by serving the frontend and API from **one origin**: a reverse
proxy or the Backend-for-Frontend ([[c9-bff-cookie-session]]) routes `/api/*` to the backend, so
the browser sees same-origin requests, cookies can be `__Host-` and `SameSite=Strict`, and there
are no preflights. In development the same effect comes from the dev server's proxy. When
CORS is needed — a public API, a separate API domain, third-party widgets — it is usually
configured once at the API gateway or framework level with an explicit allowlist. Public,
non-credentialed read-only APIs and CDNs serving fonts commonly use `Access-Control-Allow-Origin: *`,
which is safe precisely because no credentials are involved.

## Trade-offs and alternatives

CORS lets a browser application talk directly to APIs on other origins with fine-grained,
per-origin control, without proxies. The costs are preflight latency (an extra round trip per
uncached request shape), configuration that fails with deliberately vague errors, and a security
model that is easy to misconfigure into an open door. A same-origin proxy removes all three at the
cost of routing traffic through one more layer. JSONP is not an acceptable alternative today.

## Common mistakes

- **Treating CORS as server security.** Attackers use curl or their own servers; CORS only limits
  what *browser scripts on other origins* can read. Authenticate and authorize every request
  ([[c9-cors-not-firewall]]).
- **Reflecting any `Origin` with credentials.** It hands every website read access to your users'
  data. Use an exact allowlist.
- **`*` with credentials.** The browser rejects it; use the specific origin.
- **Forgetting `Vary: Origin`** with per-origin responses, causing cache-dependent failures.
- **Auth filters blocking `OPTIONS`.** Preflights carry no credentials; let them through.
- **Confusing CORS with CSRF.** CORS controls reading responses; CSRF is about forged state
  changes, which simple requests can still cause.

## Interview perspective

**"What is CORS?"** Start from the same-origin policy and the read-protection it gives, then
CORS as the server's opt-in via `Access-Control-Allow-Origin`. Stress that the browser enforces
it.

**"When is a preflight sent?"** Non-simple method, non-safelisted header such as
`Authorization`, or a `Content-Type` like `application/json`. Explain the reason: protect servers
from request shapes forms could never send.

**"Why does it work in curl but not the browser?"** curl does not enforce CORS; the server is
missing headers, or failing the preflight. Then check status codes on error responses.

**"Why can't I use `*` with cookies?"** Because it would let every site read every logged-in
user's data; the spec requires an exact origin plus `Allow-Credentials: true`. Follow-up: the
reflection anti-pattern and `Vary: Origin`.

## Practice

1. A page on `http://localhost:5173` calls `https://api.example.com` with a JSON `POST` and
   `credentials: "include"`. Write every header the preflight response and the actual response
   need.
2. An API works for weeks, then fails for staging users only after a CDN is added. The CORS
   headers are computed from `Origin`. Diagnose and fix.
3. Explain why a cross-origin `POST` with `Content-Type: text/plain` can change data on a server
   with no CORS configuration, and which defence stops that.

```quiz
Q: A script on `https://app.example.com` fetches `https://app.example.com:8443/data`. Is this cross-origin?
- [ ] No, the host is the same
- [x] Yes, because the port differs
- [ ] No, because both use HTTPS
- [ ] Only if the path differs
> An origin is scheme, host and port together; changing any one makes it cross-origin. The
> default HTTPS port is 443, so 8443 is a different origin. Paths never affect the origin.
```

```quiz
Q: Which request triggers a CORS preflight?
- [ ] `GET` with no custom headers
- [ ] `POST` with `Content-Type: application/x-www-form-urlencoded`
- [x] `POST` with `Content-Type: application/json`
- [ ] `HEAD` with an `Accept` header
> `application/json` is not one of the three content types an HTML form could send, so the
> browser asks first. The other options use simple methods with safelisted headers and values.
```

```quiz
Q: Your server returns `Access-Control-Allow-Origin: *` and `Access-Control-Allow-Credentials: true`. What happens to a `fetch` with `credentials: "include"`?
- [ ] It succeeds and cookies are sent and read
- [ ] It succeeds but cookies are stripped
- [x] The browser refuses to expose the response to the script
- [ ] The server rejects the request with 403
> The spec forbids the wildcard for credentialed requests, so the browser blocks the read. The
> server never sees anything wrong, since CORS is enforced in the browser; the fix is to echo the
> exact, allowlisted origin with `Vary: Origin`.
```

## Quick revision {#quick-revision}

- Origin = scheme + host + port. Same-site (registrable domain) is looser than same-origin.
- SOP blocks cross-origin **reads** by scripts; embedding, form posts and navigation still send requests.
- CORS: browser sends `Origin`; server opts in with `Access-Control-Allow-Origin`. Enforced only by browsers; curl ignores it.
- Simple: `GET`/`HEAD`/`POST`, safelisted headers, `Content-Type` form-urlencoded, multipart or text/plain. Otherwise preflight.
- Preflight: `OPTIONS` with `Access-Control-Request-Method/-Headers`, no cookies; needs 2xx + `Allow-Origin`, `Allow-Methods`, `Allow-Headers`. Cached via `Max-Age` (Chromium caps 2 h, Firefox 24 h, default 5 s).
- Failed preflight: real request never sent; script sees only a generic network error.
- `Access-Control-Expose-Headers` for non-safelisted response headers.
- Credentials: client `credentials: "include"`; server exact origin + `Allow-Credentials: true`; no `*` anywhere.
- Allowlist and echo `Origin`; never reflect blindly, never allow `null`; always `Vary: Origin`.
- Same-origin proxy or BFF avoids CORS entirely.

## Key takeaways {#key-takeaways}

- The same-origin policy protects users by stopping scripts from reading other origins' responses; CORS is a server-granted exception to it.
- Requests that old HTML could already send go straight through; anything else is preflighted with `OPTIONS` first.
- Credentialed CORS requires an exact origin and `Allow-Credentials: true`, and per-origin responses need `Vary: Origin`.
- CORS errors usually hide a different problem: an error response without headers, an unhandled preflight or an origin typo.
- CORS is not authentication or authorization; the server must still verify every request and use CSRF defences for cookie-based writes.
