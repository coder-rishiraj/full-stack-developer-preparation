---
summary: Every page load, image, script and fetch call is an HTTP exchange — a text-shaped request from the browser and a response from a server. You will learn what those two messages contain, what each HTTP method promises, and how the browser decides what to send on your behalf, so you can read the Network panel and design requests that behave correctly.
difficulty: beginner
minutes: 45
objectives:
  - Explain the request–response model of HTTP and what the browser does before and after each exchange
  - Identify the parts of an HTTP request (method, target, version, headers, body) and of a response (status line, headers, body)
  - Choose the right HTTP method for an operation using the safe, idempotent and cacheable properties
  - Predict which requests a browser makes for a given page and which headers it adds automatically
  - Debug common mistakes such as GET requests with side effects and treating every non-2xx response as a network failure
---

## Introduction

When you type `https://shop.example/products` into the address bar, your browser does not receive "a web page" in one piece. It sends a short message to a server asking for one resource — the HTML document — and gets back a message containing that document. Reading the HTML, it discovers a stylesheet, three scripts, a dozen images and a font, and sends one more message for each. Later, when you click "Add to cart", JavaScript sends yet another message to an API. A typical page makes between a few dozen and a few hundred of these exchanges.

The language of those messages is **HTTP**, the Hypertext Transfer Protocol. HTTP is a **request–response protocol**: the client (here, the browser) sends a **request** saying what it wants, and the server sends back exactly one **response** saying what happened and carrying any data. The server never speaks first; every exchange starts with a request.

A frontend engineer meets HTTP constantly, usually without noticing. The Network panel in DevTools is a list of HTTP exchanges ([[b3-devtools-network]]). `fetch()` is a JavaScript API for building requests and reading responses ([[b3-fetch]]). Caching, cookies, CORS, redirects and authentication are all features expressed in HTTP headers. When an API call "fails", the first question is always: did a response come back, and if so, what did it say? You cannot answer that without knowing what HTTP messages look like.

This lesson builds that foundation. It explains how a browser makes a request, the exact structure of requests and responses, and what each HTTP method means. The following lessons go deeper into individual parts: [[b3-http-headers]], [[b3-http-status-codes]], [[b3-http-versions]], [[b3-https-browser]] and [[b3-cookies-http]].

## Before you start

- **URLs** — you should be able to split `https://shop.example:443/api/orders?page=2#top` into scheme, host, port, path, query and fragment. See [[b3-url-components]].
- **Promises and `async`/`await`** — the code examples use `await` to read request and response bodies. See [[b1-async-await]].
- **The browser's process model** helps but is optional: network requests are made by a dedicated network process, not by the page's own thread. See [[b3-network-process]].

## The intuition

Think of HTTP as a very strict postal form. Every letter the browser sends must start with one line saying *what action* it wants and *on which thing* ("GET /products"). Then come labelled fields, one per line ("Accept: text/html", "Cookie: session=…"). Then a blank line. Then, optionally, an enclosed package (the body). The server's reply follows the same shape: one line with a numbered verdict ("200 OK", "404 Not Found"), labelled fields, a blank line, and the package.

The strictness is the point. Because every message has the same structure, any client can talk to any server, and so can every box in between — proxies, load balancers, CDNs and caches. A CDN does not need to understand your shop to cache `GET /logo.png`; it only needs to read the method, the URL and a few headers.

The analogy stops working in two places. First, a letter can arrive unprompted; an HTTP response cannot. Second, from HTTP/2 onward the "form" is no longer literally text on the wire — it is encoded as binary frames — but its *meaning* (method, target, headers, body) is unchanged, so the text form remains the way everyone reads and reasons about it. [[b3-http-versions]] explains the encodings.

## What the browser does for one request

Before a single HTTP byte is sent, the browser has work to do. Suppose the page runs `fetch('https://api.shop.example/cart')`:

1. **Resolve the URL.** A relative URL is resolved against the page's base URL ([[b3-url-base-relative]]).
2. **Apply policies.** The browser checks Content Security Policy ([[b3-csp]]), mixed-content rules ([[b3-mixed-content]]) and whether this is a cross-origin request that needs CORS handling ([[b3-cors]]).
3. **Check the HTTP cache.** If a fresh stored response exists, the browser can answer from the cache without touching the network ([[b3-http-caching]]).
4. **Find or open a connection.** It reuses an open connection to that origin if it has one. Otherwise it resolves the host name with DNS ([[b3-dns-resolution]]), opens a TCP connection (or a QUIC one for HTTP/3) and performs the TLS handshake for `https` ([[b3-tcp-tls-handshake]]).
5. **Send the request**, including headers the browser adds automatically: `User-Agent`, `Accept-Encoding`, cookies for that site, and so on.
6. **Receive the response**, decompress it, possibly store it in the cache, store any cookies it sets, follow redirects, and hand the result to the page.

```mermaid title="One fetch, from call to response"
sequenceDiagram
  participant Page as Page script
  participant Net as Browser network stack
  participant Cache as HTTP cache
  participant Server
  Page->>Net: fetch("/cart")
  Net->>Cache: fresh copy?
  Cache-->>Net: miss
  Net->>Server: GET /cart + headers
  Server-->>Net: 200 OK + headers + body
  Net->>Cache: store if cacheable
  Net-->>Page: Response object
```

The important consequence is that **your code controls only part of the request**. You choose the method, URL, some headers and the body; the browser decides the rest and enforces rules you cannot override from a page. That split explains many surprises, such as being unable to set the `Cookie` header from `fetch` (it is a forbidden request header) or seeing a request in the Network panel that your code never "made" (a CORS preflight or a redirect hop).

## HTTP Request Structure {#b3-http-request-structure}

An **HTTP request** is the message a client sends to ask a server to do something with a resource. In HTTP/1.1, where it is plain text, a request looks like this:

```http
POST /api/orders?page=2 HTTP/1.1
Host: shop.example
Content-Type: application/json
Accept: application/json
Content-Length: 22

{"sku":"A-17","qty":2}
```

It has four parts, always in this order.

**The request line** is the first line: `POST /api/orders?page=2 HTTP/1.1`. It holds the **method** (`POST`, what to do), the **request target** (`/api/orders?page=2`, which resource, as a path plus query string) and the **protocol version**. Notice what is *not* there: the scheme and the host. The host travels in the `Host` header, and the scheme is implied by the connection (plain TCP or TLS). The URL **fragment** (`#top`) is never sent at all — it exists only inside the browser, which is why a server cannot see which section of a page you linked to.

**The header fields** follow, one per line, each `Name: value`. Header names are case-insensitive: `content-type` and `Content-Type` are the same header, and HTTP/2 and HTTP/3 send all names in lower case. Headers describe the request (`Content-Type` says what the body is), state what the client can accept (`Accept`, `Accept-Language`, `Accept-Encoding`), carry credentials (`Cookie`, `Authorization`) and give context (`Referer`, `Origin`, `User-Agent`). `Host` is mandatory in HTTP/1.1 because one IP address often serves many sites. The common headers are covered one by one in [[b3-request-headers]].

**An empty line** ends the headers. It is how a parser knows the metadata is over.

**The body** (also called the payload or content) is optional. It carries data the server should process: JSON for an API, form fields for a form submission, file bytes for an upload. The server learns where the body ends from `Content-Length` or, in HTTP/1.1, from chunked `Transfer-Encoding`. `GET` and `HEAD` requests normally have no body; the Fetch standard goes further and forbids giving them one.

You can see the same four parts through the browser's own `Request` object, which `fetch` uses internally. This program runs in Node 18+ as well as in the browser, because Node implements the same Fetch API:

```js title="request-parts.mjs"
const req = new Request('https://shop.example/api/orders?page=2', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
  body: JSON.stringify({ sku: 'A-17', qty: 2 }),
});

const url = new URL(req.url);
console.log(req.method, url.pathname + url.search);
for (const [name, value] of req.headers) console.log(`${name}: ${value}`);
console.log(await req.text());

try {
  new Request('https://shop.example/api/orders', { method: 'GET', body: 'x' });
} catch (err) {
  console.log(err.name + ':', err.message);
}
```

```output
POST /api/orders?page=2
accept: application/json
content-type: application/json
{"sku":"A-17","qty":2}
TypeError: Request with GET/HEAD method cannot have body.
```

Three details in that output are worth noticing. The `Headers` object reports names in **lower case** and iterates them in sorted order, because names are case-insensitive and the object normalises them. The body is just a string of bytes until something interprets it — `Content-Type: application/json` is the label that tells the server how. And the attempt to give a `GET` a body throws before anything is sent. The exact error message is engine-specific (this is Node 22's wording); the `TypeError` is required by the standard.

Not every header in the final request comes from your code. When the browser actually sends this request, it adds `Host`, `Origin` (for a cross-origin `POST`), `User-Agent`, `Accept-Encoding: gzip, deflate, br`, `Accept-Language`, any cookies for the target site (depending on the credentials mode, see [[b3-fetch-credentials]]), and `Content-Length`. Some of these are **forbidden request headers**: page scripts are not allowed to set them, because letting a script forge `Cookie`, `Host` or `Origin` would break the security model that servers rely on.

> [!TIP] Reading the raw request
> In Chrome or Firefox DevTools, select a request in the Network panel and open its Headers tab. The "Request Headers" section shows what was sent, including the headers the browser added. Firefox has a "Raw" toggle that shows the HTTP/1.1-style text form even for HTTP/2 requests.

## HTTP Response Structure {#b3-http-response-structure}

An **HTTP response** is the server's single reply to a request: a verdict on what happened, metadata about the result, and usually the data itself. In text form:

```http
HTTP/1.1 201 Created
Content-Type: application/json
Location: /api/orders/981
Cache-Control: no-store
Content-Length: 10

{"id":981}
```

The structure mirrors the request.

**The status line** holds the protocol version, a three-digit **status code** (`201`) and a **reason phrase** (`Created`). The code is what programs act on; its first digit gives the class — 1xx informational, 2xx success, 3xx redirection, 4xx client error, 5xx server error. The reason phrase is for humans only and is optional: HTTP/2 and HTTP/3 drop it entirely, which is why `response.statusText` is often an empty string in the browser. Never branch on the reason phrase. [[b3-http-status-codes]] covers the codes.

**The header fields** describe the response: what the body is (`Content-Type`, `Content-Encoding`, `Content-Length`), how it may be cached (`Cache-Control`, `ETag`, `Last-Modified`), state to store (`Set-Cookie`), where to go next (`Location` for redirects and newly created resources) and security policies (`Content-Security-Policy`, `Strict-Transport-Security`, `Access-Control-Allow-Origin`). See [[b3-response-headers]].

**An empty line**, then **the body**: the HTML, JSON, image bytes or nothing at all. Some responses never have a body regardless of headers: any reply to `HEAD`, and `204 No Content` and `304 Not Modified` responses.

The browser's `Response` object exposes the same parts:

```js title="response-parts.mjs"
const res = new Response(JSON.stringify({ id: 981 }), {
  status: 201,
  headers: { 'Content-Type': 'application/json', Location: '/api/orders/981' },
});

console.log(res.status, res.ok, JSON.stringify(res.statusText));
console.log(res.headers.get('location'));
console.log(await res.json());

const notFound = new Response('missing', { status: 404 });
console.log(notFound.status, notFound.ok);
```

```output
201 true ""
/api/orders/981
{ id: 981 }
404 false
```

`res.ok` is a convenience that is `true` exactly when the status is in the range 200–299. The `404` response is still a perfectly valid response: the server answered, and its answer was "no such resource". This distinction is the single most useful thing to remember about responses in frontend code — `fetch` only rejects its promise when **no response arrived** (DNS failure, refused connection, CORS block, abort). An HTTP error status resolves normally, and your code must check `ok` or `status` itself ([[b3-fetch-ok-status]]).

Two further details trip people up. The headers arrive **before** the body, and the body may stream in slowly afterwards; that is why `fetch` resolves once headers are in, and reading the body (`res.json()`, `res.text()`) is a second asynchronous step ([[b3-fetch-streaming]]). And a page script cannot always read every header: for cross-origin responses, CORS exposes only a small safe list unless the server names more in `Access-Control-Expose-Headers` ([[b3-cors-headers]]). `Set-Cookie` is never readable from a `Response` in the browser.

## HTTP Methods (GET, POST, PUT, PATCH, DELETE) {#b3-http-methods}

The **method** is the verb at the start of a request. It tells the server — and every cache and proxy in between — what kind of action the client intends on the target resource. HTTP defines a small set of methods with agreed meanings, and the value of using them correctly comes from that agreement: browsers, CDNs and libraries make decisions (retry this? cache this? prefetch this?) based on the method alone.

### Three properties that matter

Methods are classified by three properties, defined in RFC 9110.

A method is **safe** if the client does not request any change on the server by using it. `GET`, `HEAD` and `OPTIONS` are safe. Safe does not mean the server does nothing — it may log the request or increment a counter — but the *client* did not ask for a state change and cannot be blamed for one. Browsers and crawlers rely on this: they prefetch links, follow them speculatively and replay them after a back navigation, all on the assumption that `GET` is harmless.

A method is **idempotent** if sending the same request once or ten times has the same intended effect on the server. All safe methods are idempotent, and so are `PUT` and `DELETE`: putting the same document twice leaves the same document, and deleting an already-deleted resource leaves it deleted (even though the second response may be `404` instead of `204` — idempotency is about server state, not identical responses). `POST` and `PATCH` are not guaranteed idempotent. This matters for **retries**: if a connection drops after the request was sent but before a response arrived, the client cannot know whether the server acted. Retrying an idempotent request is safe; retrying a `POST /payments` might charge the customer twice. Browsers will automatically retry some idempotent requests on connection failures, but never a `POST`.

A method is **cacheable** if a response to it may be stored and reused. In practice that means `GET` and `HEAD`. (`POST` responses are cacheable only under conditions that browsers do not implement for reuse.)

### The common methods

| Method | Meaning | Safe | Idempotent | Body in request |
|---|---|---|---|---|
| `GET` | Retrieve a representation of the resource | Yes | Yes | No |
| `HEAD` | Same as `GET` but return headers only | Yes | Yes | No |
| `POST` | Process the enclosed data (create, submit, run an action) | No | No | Yes |
| `PUT` | Replace the resource at this URL with the enclosed one, creating it if needed | No | Yes | Yes |
| `PATCH` | Apply a partial modification | No | Not guaranteed | Yes |
| `DELETE` | Remove the resource | No | Yes | Rarely |
| `OPTIONS` | Ask what the server supports; used by CORS preflight | Yes | Yes | No |

**`GET`** is what the browser uses for navigations, images, scripts, stylesheets and, by default, `fetch`. Parameters go in the query string. Because the URL ends up in history, server logs and the `Referer` header of later requests, do not put secrets in a `GET` URL.

**`POST`** is the general-purpose "do something with this data" method. HTML forms can only send `GET` or `POST`, so `POST` is also what a classic form submission uses. A common REST convention is `POST /orders` to create a new order whose id the server chooses; a `201 Created` response with a `Location` header then points to the new resource.

**`PUT`** sends a complete replacement. `PUT /users/42/avatar` with an image body means "the avatar is now exactly this". Because the client names the URL and sends the full state, repeating the request changes nothing further — hence idempotent.

**`PATCH`** sends only a change. `PATCH /users/42` with `{"displayName":"Ana"}` updates one field and leaves the others alone. Whether a patch is idempotent depends on its format: "set displayName to Ana" is, "append item to cart" is not. That is why HTTP does not promise idempotency for `PATCH`.

**`DELETE`** removes the resource at the URL.

Method names are case-sensitive in HTTP, but `fetch` normalises the six common names (`delete`, `get`, `head`, `options`, `post`, `put`) to upper case for convenience. `patch` is not in that list, so `fetch(url, { method: 'patch' })` sends lower-case `patch`, which many servers reject. Always write methods in upper case.

### Methods and the browser

The method also changes how the browser treats a request. A cross-origin `fetch` with `PUT`, `PATCH` or `DELETE` (or a `POST` with a JSON content type) is not a CORS "simple request", so the browser first sends an `OPTIONS` **preflight** asking permission ([[b3-cors-preflight]]). A `POST` form submission that you reload triggers the "Confirm Form Resubmission" dialog, because the browser knows `POST` is not safe to repeat silently — the reason the **Post/Redirect/Get** pattern exists, where the server answers a `POST` with a `303 See Other` redirect to a `GET` page ([[b3-status-3xx]]). And cookies with `SameSite=Lax` are sent on cross-site top-level navigations only when the method is safe, which is one of the defences against cross-site request forgery ([[b3-csrf-samesite-defense]]).

> [!MISTAKE] Side effects behind a GET link
> A "Delete" link such as `<a href="/items/7/delete">` performs a destructive action with `GET`. Link-prefetching browsers, browser extensions and crawlers may follow it, and an attacker can trigger it with an `<img src>` on another site. Destructive actions belong behind `POST`, `DELETE` or another unsafe method, never behind a URL that a `GET` can hit.

## Requests the page did not write

A useful exercise is to open the Network panel and account for every row. Most fall into one of these groups:

- **Navigation requests** — the HTML document itself, sent as `GET` with `Accept: text/html,…` and `Sec-Fetch-Mode: navigate`.
- **Subresource requests** — scripts, stylesheets, images, fonts, discovered by the HTML parser and preload scanner ([[b3-html-parsing]]). Each has its own `Accept` header suited to its type.
- **Script-initiated requests** — `fetch`, `XMLHttpRequest`, `navigator.sendBeacon`, `EventSource`.
- **Browser-initiated helpers** — CORS preflights (`OPTIONS`), redirect hops, favicon requests, service worker script updates, and `Range` requests for media.

The **Initiator** column tells you which group a row belongs to ([[b3-network-initiator]]). Knowing that the browser issues requests on its own behalf is what lets you explain a mysterious extra `OPTIONS` row or a `304` you did not expect.

## Common mistakes

**Treating a 404 or 500 as a rejected promise.** `fetch` resolves for any HTTP response. Code like `const data = await (await fetch(url)).json()` will happily try to parse an HTML error page as JSON and throw a confusing `SyntaxError`. Check `res.ok` first and handle error statuses explicitly.

**Sending JSON without `Content-Type`.** If you pass a string body without a content type, `fetch` labels it `text/plain;charset=UTF-8`. Many server frameworks then refuse to parse it as JSON. Set `Content-Type: application/json` whenever the body is JSON.

**Putting secrets in query strings.** Tokens in `?token=…` leak into history, logs, analytics and the `Referer` header. Send credentials in headers (`Authorization`) or cookies.

**Assuming `statusText` is meaningful.** Over HTTP/2 and HTTP/3 it is empty. Use `status`.

**Expecting to read every header.** On cross-origin responses, only CORS-safelisted headers are visible unless the server exposes more. An empty `res.headers.get('x-request-id')` is often a CORS setting, not a missing header.

## Interview perspective

A frequent opening question is "What happens when you type a URL and press Enter?" A strong answer walks the steps in this lesson in order — URL parsing, cache check, DNS, TCP and TLS, the request line and headers, the response status and headers, then parsing and subresource requests — and says which steps are skipped when a connection or cache entry already exists. Interviewers then pick one step to drill into, so link each step to its mechanism rather than reciting a list.

Another classic is "What is the difference between PUT and POST?" or "between PUT and PATCH?" The strongest answers are framed in terms of idempotency and who chooses the URL: `PUT` replaces the resource at a client-chosen URL and is idempotent; `POST` asks the server to process data and may create a resource at a server-chosen URL; `PATCH` applies a partial change and is not guaranteed idempotent. Then explain *why it matters*: retries after network failures, and caching.

A follow-up is often "Why does `fetch` not reject on 404?" — because the HTTP exchange succeeded; rejecting is reserved for failures where there is no response to inspect.

```quiz
Q: A user's connection drops after the browser sent a request but before any response arrived. Which request is safe for the client to retry automatically?
- [ ] `POST /payments` with the same body
- [ ] `PATCH /cart` with `{"op":"add","sku":"A-17"}`
- [x] `PUT /users/42/avatar` with the same image
- [ ] Any of them, because the server did not respond
> `PUT` is idempotent: applying the same full replacement twice leaves the same state, so a retry cannot cause extra effects. `POST` and this `PATCH` are not idempotent — the first attempt may have succeeded on the server, and a retry would charge twice or add the item twice. "The server did not respond" tells you nothing about whether it acted.
```

```quiz
Q: Which part of `https://shop.example/docs?v=2#install` is never sent to the server in the request?
- [ ] `/docs`
- [ ] `?v=2`
- [x] `#install`
- [ ] `shop.example`
> The fragment exists only in the browser; it is used to scroll to an element or by client-side routers. The path and query form the request target, and the host travels in the `Host` header (or `:authority` in HTTP/2 and HTTP/3).
```

```quiz
Q: `const res = await fetch('/api/items/999')` and the server answers `404 Not Found`. What happens?
- [ ] The promise rejects with a `TypeError`
- [x] The promise resolves; `res.ok` is `false` and `res.status` is `404`
- [ ] The promise resolves with `res.status` set to `0`
- [ ] The browser retries the request once
> A 404 is a complete, valid HTTP response, so `fetch` resolves. It only rejects when no response is available, such as on a network error, a CORS block or an abort. Status `0` appears for opaque or error responses, not for a normal 404.
```

## Practice

1. Open any site with DevTools' Network panel and pick five rows. For each, write down the method, the request target, the status code, the `Content-Type` of the response, and its initiator.
2. Write a `fetch` call that creates a comment with `POST`, sends JSON correctly, and throws an `Error` containing the status code when the response is not in the 2xx range.
3. Design the methods and URLs for a to-do API: list tasks, create a task, replace a task, mark a task done, delete a task. Justify each method using safety and idempotency.
4. Explain why `<form method="post">` followed by a page reload shows a confirmation dialog, and how a `303` redirect avoids it.

## Quick revision {#quick-revision}

- HTTP is request–response: the client sends one request, the server sends one response. The server never starts an exchange.
- Request = request line (method, target, version) + headers + blank line + optional body. The host is in `Host`; the fragment is never sent.
- Response = status line (version, code, optional reason phrase) + headers + blank line + optional body. HTTP/2 and HTTP/3 have no reason phrase, so `statusText` is often empty.
- Header names are case-insensitive; the `Headers` object lower-cases them.
- Browsers add many headers themselves (`User-Agent`, `Accept-Encoding`, `Cookie`, `Origin`); forbidden request headers cannot be set by scripts.
- Safe: `GET`, `HEAD`, `OPTIONS`. Idempotent: those plus `PUT`, `DELETE`. Not guaranteed idempotent: `POST`, `PATCH`. Cacheable in practice: `GET`, `HEAD`.
- `GET`/`HEAD` cannot carry a body in `fetch`. Write method names upper case — `fetch` does not normalise `patch`.
- `fetch` rejects only when no response arrives; check `res.ok` (status 200–299) yourself.

## Key takeaways {#key-takeaways}

- Every resource on a page arrives through an HTTP exchange with the same fixed structure, which is why browsers, caches and proxies can all participate without understanding your application.
- Your code shapes only part of a request; the browser adds headers, enforces security rules, checks its cache and may send extra requests such as preflights and redirects.
- The method is a promise to the whole network: safe methods may be prefetched and repeated, idempotent ones may be retried, and only `GET`/`HEAD` responses are reused from caches.
- An HTTP error status is still a successful exchange; distinguishing "no response" from "an error response" is the foundation of correct error handling in the frontend.
