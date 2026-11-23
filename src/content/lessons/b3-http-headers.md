---
summary: Headers are the labelled metadata on every HTTP request and response — they negotiate formats, describe bodies, control caching, carry cookies and switch on security policies. You will learn how headers work as a mechanism and what the most common request and response headers do, so you can read any exchange in the Network panel and fix the bugs that live in headers.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how header fields are structured, combined and normalised, and why some cannot be set by page scripts
  - Identify the purpose of common request headers such as Accept, Authorization, Origin and the Sec-Fetch family
  - Interpret common response headers that describe content, control caching, set cookies and enable security policies
  - Debug character-encoding bugs by reasoning about Content-Type and charset
  - Choose Cache-Control directives for HTML, hashed assets and private API responses
---

## Introduction

The request line says *what* the client wants (`GET /products`), and the status line says *how it went* (`200 OK`). Everything else that makes the web work — which format to send, how the body is compressed, whether it may be cached and for how long, who the user is, which origins may read the response, whether scripts from other domains may run — is expressed in **header fields**.

A **header field** (usually just "header") is a name–value pair attached to an HTTP message, such as `Content-Type: application/json`. Headers are metadata: they describe the message and tell the other side how to treat it. They are also where most real-world HTTP bugs live. A response that "won't cache", a cookie that "isn't being saved", text showing `Ã©` instead of `é`, an API call that works in Postman but fails in the browser — each is usually one header that is missing, wrong or not allowed.

This lesson first explains headers as a mechanism, then walks through the headers you will meet every day, grouped into five sections: request headers, response headers, `Content-Type` and character sets, caching headers, and cookie headers. It assumes the message structure from [[b3-browser-http]].

## Before you start

- **HTTP message structure** — request line, status line, headers, blank line, body. See [[b3-http-request-structure]] and [[b3-http-response-structure]].
- **Origins** — scheme + host + port, and what "cross-origin" means. See [[b3-origin-definition]].
- **`fetch` basics** help for the examples. See [[b3-fetch]].

## The intuition

Think of an HTTP message as a parcel. The body is the contents. The headers are the labels on the outside: "contains JSON, UTF-8", "compressed with Brotli", "keep for one hour", "only for the addressee", "fragile — do not open in a frame". Couriers along the route (proxies, CDNs, the browser cache) read the labels and act on them without opening the parcel. The recipient reads them to know how to unpack it.

Two properties of this analogy hold exactly. Labels are written by the sender and trusted by the reader only as far as the reader chooses — a server should not trust a client's headers blindly. And labels can be read by intermediaries, which is why caching and compression work without either end knowing about the CDN in between. Where the analogy fails: some "labels" are actually instructions to the browser's security machinery (`Content-Security-Policy`, `Strict-Transport-Security`), with no courier involved at all.

## How headers work

**Syntax.** Each header is `Name: value`. Names are **case-insensitive** — `Content-Type`, `content-type` and `CONTENT-TYPE` are identical. HTTP/2 and HTTP/3 require lower-case names on the wire, and DevTools shows them that way for those protocols. Values are mostly case-sensitive and have per-header grammars; many are comma-separated lists, and many accept parameters after a semicolon (`text/html; charset=utf-8`).

**Repetition.** A header may appear more than once. For list-valued headers, two lines `Accept-Language: en-GB` and `Accept-Language: fr;q=0.8` mean exactly the same as one line `Accept-Language: en-GB, fr;q=0.8`. The exception is `Set-Cookie`: its values contain commas (in dates), so combining them would corrupt them, and each cookie needs its own line.

The `Headers` class used by `fetch` shows both rules:

```js title="headers-object.mjs"
const h = new Headers();
h.append('Accept-Language', 'en-GB');
h.append('accept-language', 'fr;q=0.8');
h.append('Set-Cookie', 'theme=dark; Path=/');
h.append('Set-Cookie', 'lang=en; Path=/');

console.log(h.get('ACCEPT-LANGUAGE'));
console.log(h.get('set-cookie'));
console.log(h.getSetCookie());
console.log(h.has('Accept-language'));
```

```output
en-GB, fr;q=0.8
theme=dark; Path=/, lang=en; Path=/
[ 'theme=dark; Path=/', 'lang=en; Path=/' ]
true
```

Lookups ignore case, and repeated values are joined with `", "`. For `Set-Cookie`, joining produces a string that cannot be split back reliably, so `getSetCookie()` (available in browsers and Node since 2023) returns the separate values. This runs in Node because Node lets server code build `Set-Cookie` headers; in a page, a `Response` from the network never exposes `Set-Cookie` at all.

**Who may set what.** A page script controls only some request headers. The browser reserves a list of **forbidden request headers** — including `Host`, `Cookie`, `Origin`, `Referer`, `Content-Length`, `Connection`, `Accept-Encoding` and any name starting with `Sec-` or `Proxy-`. Calls that try to set them are silently ignored. The reason is trust: servers use these headers to make security decisions (which site sent this? which user is this?), and letting any script forge them would let a malicious page impersonate the user's browser. On the response side, CORS limits which headers a cross-origin script can *read* ([[b3-cors-headers]]).

**Custom headers.** Applications may define their own headers, such as `X-Request-Id` or `Idempotency-Key`. The old convention of prefixing custom names with `X-` is deprecated (RFC 6648) but still common. Any non-safelisted custom request header on a cross-origin `fetch` triggers a CORS preflight ([[b3-cors-preflight]]).

### End-to-end and hop-by-hop

Most headers are **end-to-end**: meant for the final recipient and forwarded unchanged by proxies. A few are **hop-by-hop**, describing only the current connection: `Connection`, `Keep-Alive`, `Transfer-Encoding`, `Upgrade`. HTTP/2 and HTTP/3 forbid these connection-specific headers entirely, because those protocols manage connections differently ([[b3-http-versions]]).

## Common Request Headers {#b3-request-headers}

**Request headers** are the headers a client attaches to a request to describe itself, what it can accept, who it is acting for and what context the request comes from. A browser fills in most of them automatically. Grouping them by purpose makes them easier to remember.

### Content negotiation

**Content negotiation** is how one URL can serve different representations — JSON or HTML, English or French, gzip or Brotli — depending on what the client says it can handle.

- `Accept` lists media types the client prefers, with optional **quality values** (`q`, from 0 to 1, default 1). A navigation sends something like `text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8`; an `<img>` sends image types such as `image/avif,image/webp,*/*`; a plain `fetch` sends `*/*` unless you set it.
- `Accept-Language` lists preferred languages from the user's browser settings, for example `en-GB,en;q=0.9,fr;q=0.8`.
- `Accept-Encoding` lists compression schemes the client can decode: `gzip, deflate, br` and, in recent Chrome, `zstd`. The browser sets this itself; scripts cannot.

The server picks one and states its choice in response headers (`Content-Type`, `Content-Language`, `Content-Encoding`). If its choice depended on a request header, it must also send `Vary` naming that header, so caches do not serve the French page to an English reader.

### Identity and credentials

- `Cookie` carries the cookies the browser has stored for the target site, as `name=value` pairs separated by `; `. See [[b3-cookie-headers]].
- `Authorization` carries explicit credentials, most often `Bearer <token>` for APIs, or `Basic <base64(user:pass)>`. Unlike cookies, the browser does not attach it automatically (except for HTTP authentication the user typed into a browser dialog), so your code must set it on each request.
- `User-Agent` identifies the browser and platform. It is long, historically messy and increasingly frozen; Chromium browsers supplement it with **User-Agent Client Hints** (`Sec-CH-UA`, `Sec-CH-UA-Mobile`, `Sec-CH-UA-Platform`). Prefer feature detection to user-agent sniffing.

### Request context

- `Host` names the target host and port; required in HTTP/1.1, replaced by the `:authority` pseudo-header in HTTP/2 and HTTP/3.
- `Origin` names the origin that initiated the request (scheme, host, port, no path). Browsers send it on CORS requests and on most `POST` requests. Servers use it for CORS decisions and as a CSRF check ([[b3-csrf]]).
- `Referer` (the misspelling is part of the standard) gives the URL of the page that made the request. The page's **Referrer-Policy** controls how much of it is sent; the default in modern browsers, `strict-origin-when-cross-origin`, sends the full URL to the same origin, only the origin cross-origin, and nothing when downgrading from HTTPS to HTTP.
- **Fetch metadata headers** — `Sec-Fetch-Site` (`same-origin`, `same-site`, `cross-site`, `none`), `Sec-Fetch-Mode` (`navigate`, `cors`, `no-cors`, `same-origin`), `Sec-Fetch-Dest` (`document`, `image`, `script`, `empty`…) and `Sec-Fetch-User`. Supported in all major browsers since 2023, they let a server reject, for example, a cross-site request that tries to load an API endpoint as an image — a cheap, strong defence layer.

### Body description and conditions

- `Content-Type` and `Content-Length` describe a request body, exactly as they do for a response.
- **Conditional headers** — `If-None-Match` (carrying an `ETag`) and `If-Modified-Since` — ask the server to send the body only if it changed. The browser adds them when revalidating a cached response ([[b3-cache-validation]]).
- `Range: bytes=0-1023` asks for part of a resource; video players and resumable downloads use it, and the server answers `206 Partial Content`.

> [!NOTE] Headers you set in `fetch`
> In practice you will usually set only `Content-Type`, `Accept`, `Authorization` and application-specific headers. Everything else is either added by the browser or forbidden. If a header you set is "missing" on the server, check whether it is on the forbidden list or stripped by a proxy.

## Common Response Headers {#b3-response-headers}

**Response headers** are the headers a server attaches to describe the body it sent, tell clients and caches how to handle it, store state in the browser and turn on browser security features. Grouped by purpose:

### Describing the body

- `Content-Type` — the media type and, for text, the character set. See the next section.
- `Content-Length` — body size in bytes after compression, if known in advance. Without it, HTTP/1.1 uses `Transfer-Encoding: chunked`.
- `Content-Encoding` — the compression applied (`gzip`, `br`, `zstd`). The browser decompresses transparently; your code sees the original bytes.
- `Content-Language` — the natural language of the content.
- `Content-Disposition: attachment; filename="report.pdf"` — tells the browser to download rather than display.

### Caching and validation

- `Cache-Control` — the main caching instruction. See [[b3-cache-control-headers]].
- `ETag` — an opaque identifier of this version of the resource, such as `"v42-abc"`. The browser sends it back in `If-None-Match`.
- `Last-Modified` — the time of last change, a weaker validator than `ETag`.
- `Vary` — which request headers the response depends on (`Vary: Accept-Encoding, Accept-Language`). Caches key stored responses by those headers too.
- `Age` — set by shared caches: how many seconds the response has spent in a cache.
- `Expires` — an absolute expiry date; superseded by `Cache-Control: max-age` when both appear.

### State and navigation

- `Set-Cookie` — asks the browser to store a cookie. One header per cookie. See [[b3-cookie-headers]].
- `Location` — the target URL of a redirect (3xx) or the URL of a newly created resource (`201`).
- `Retry-After` — for `429` and `503`, how long to wait before retrying.

### Cross-origin access

- `Access-Control-Allow-Origin`, `Access-Control-Allow-Credentials`, `Access-Control-Allow-Methods`, `Access-Control-Allow-Headers`, `Access-Control-Expose-Headers`, `Access-Control-Max-Age` — the CORS headers, which let a server opt in to being read by scripts from other origins ([[b3-cors-headers]]).

### Security policy

These headers are instructions to the browser, not descriptions of the content:

| Header | What it tells the browser |
|---|---|
| `Strict-Transport-Security` | Only ever use HTTPS for this host, for `max-age` seconds ([[b3-hsts]]) |
| `Content-Security-Policy` | Which sources of scripts, styles, images and connections are allowed ([[b3-csp]]) |
| `X-Content-Type-Options: nosniff` | Do not guess a different type than `Content-Type` says; block mismatched scripts and stylesheets |
| `X-Frame-Options` / CSP `frame-ancestors` | Whether other sites may embed this page in a frame (clickjacking defence) |
| `Referrer-Policy` | How much of the URL to send in `Referer` from this page |
| `Permissions-Policy` | Which powerful features (camera, geolocation) the page and its frames may use |
| `Cross-Origin-Opener-Policy` / `Cross-Origin-Embedder-Policy` | Isolation from other origins ([[b3-cross-origin-isolation]]) |

They are covered together in [[b3-security-headers]].

> [!WARNING] `Server` and `X-Powered-By`
> Many frameworks announce themselves with `Server: nginx/1.25.3` or `X-Powered-By: Express`. These help attackers match known vulnerabilities to your stack and help nobody else. Remove or genericise them in production.

## Content-Type & Charset {#b3-content-type-charset}

The **`Content-Type`** header states the **media type** (also called MIME type) of a message body, and for text formats its **character encoding**. Bytes on the wire have no inherent meaning; `Content-Type` is the label that tells the receiver how to interpret them.

A media type has the form `type/subtype`, optionally followed by parameters:

```http
Content-Type: text/html; charset=utf-8
Content-Type: application/json
Content-Type: image/webp
Content-Type: multipart/form-data; boundary=----WebKitFormBoundary7MA4YWxk
```

The **type** is a broad category (`text`, `image`, `audio`, `video`, `application`, `font`, `multipart`), and the **subtype** names the exact format. Common ones for frontend work are `text/html`, `text/css`, `text/javascript` (the officially preferred type for JavaScript since RFC 9239; `application/javascript` still works), `application/json`, `image/svg+xml`, `font/woff2`, `application/x-www-form-urlencoded` (default form encoding) and `multipart/form-data` (forms with files, see [[b3-formdata-fetch]]).

### Why the browser cares

The browser decides what to *do* with a response from its `Content-Type`. `text/html` is parsed and rendered; `application/json` in a navigation is shown as text; `application/octet-stream` is downloaded. For scripts and stylesheets, a wrong type is a hard failure: a module script served as `text/plain` is refused with a "disallowed MIME type" error, and with `X-Content-Type-Options: nosniff` classic scripts and stylesheets with the wrong type are blocked too.

Without `nosniff`, browsers may **sniff** — inspect the first bytes and guess a type. Sniffing once let attackers upload a "picture" that was actually HTML or script and have it executed in a site's origin. `nosniff` plus correct `Content-Type` values removes that guesswork, so set both.

### Characters and bytes

Text is stored and transmitted as bytes, and a **character encoding** is the mapping between characters and bytes. **UTF-8** encodes every Unicode character, uses one byte for ASCII characters and two to four bytes for others, and is the encoding of nearly every page today. Older single-byte encodings such as `windows-1252` (often mislabelled `ISO-8859-1`) map each byte to one character.

The `charset` parameter says which mapping to use. Decode with the wrong one and you get **mojibake**. The word `café` in UTF-8 is five bytes, because `é` takes two (`0xC3 0xA9`):

```js title="charset.mjs"
const bytes = new Uint8Array([0x63, 0x61, 0x66, 0xc3, 0xa9]); // "café" in UTF-8

console.log(new TextDecoder('utf-8').decode(bytes));
console.log(new TextDecoder('windows-1252').decode(bytes));

const res = new Response(bytes, {
  headers: { 'Content-Type': 'text/plain; charset=windows-1252' },
});
console.log(await res.text());
```

```output
café
cafÃ©
café
```

Decoded as `windows-1252`, each of the two bytes of `é` becomes its own character, `Ã` and `©` — the classic signature of UTF-8 bytes read with a single-byte encoding. The third line shows a detail that surprises people: **`Response.text()` always decodes as UTF-8**, whatever `charset` the header claims. If an API really sends another encoding, read `res.arrayBuffer()` and decode with a `TextDecoder` for that charset.

For HTML documents the browser does honour the declared charset. It looks, in order, for a byte-order mark, the `charset` in `Content-Type`, and a `<meta charset="utf-8">` within the first 1024 bytes of the document. Declare it in both the header and the `<meta>` tag, and put the `<meta>` first in `<head>`, so the parser never has to restart. JSON is defined to be UTF-8 (RFC 8259), so `application/json` needs no `charset` parameter.

### Content-Type on requests

When you send a body, `fetch` sets `Content-Type` for some body types: a string becomes `text/plain;charset=UTF-8`, `URLSearchParams` becomes `application/x-www-form-urlencoded;charset=UTF-8`, `FormData` becomes `multipart/form-data` with a generated boundary, and a `Blob` uses its own `type`. For JSON you must set `application/json` yourself. Do **not** set `Content-Type` manually for `FormData` — you would omit the boundary parameter and the server could not split the parts.

## Cache-Control Headers {#b3-cache-control-headers}

**`Cache-Control`** is the header that tells browsers and shared caches (CDNs, proxies) whether a response may be stored, for how long it can be reused without asking the server, and what to do when it goes stale. Getting it right is the cheapest performance win on the web; getting it wrong causes either slow sites or users stuck on old code.

### Fresh, stale and revalidation

A stored response is **fresh** while its age is below its freshness lifetime; a fresh response can be reused with no network request at all. After that it is **stale**. A stale response is not thrown away: the browser **revalidates** it by sending a conditional request with `If-None-Match` (or `If-Modified-Since`). If nothing changed, the server replies `304 Not Modified` with no body, and the stored copy becomes fresh again. Revalidation costs a round trip but saves the download.

### The directives you need

| Directive | Meaning |
|---|---|
| `max-age=N` | Fresh for N seconds after the response was generated |
| `s-maxage=N` | Like `max-age` but only for shared caches (CDNs); overrides `max-age` there |
| `no-cache` | May be stored, but must be revalidated before **every** reuse |
| `no-store` | Must not be stored anywhere |
| `private` | Only the browser may store it, not shared caches |
| `public` | Shared caches may store it, even if the request had `Authorization` |
| `immutable` | Will never change during its freshness lifetime; do not revalidate even on reload |
| `must-revalidate` | Once stale, must not be served without successful revalidation |
| `stale-while-revalidate=N` | For N seconds after going stale, serve the stale copy and revalidate in the background |

The most misunderstood pair is `no-cache` versus `no-store`. **`no-cache` does not mean "do not cache"**: it means "store it, but check with me each time", which still saves bandwidth through `304` responses. `no-store` is the one that forbids storage, appropriate for sensitive data such as banking pages.

### Three standard recipes

**Fingerprinted static assets** — files whose name contains a content hash, such as `app.3f9a1c.js`:

```http
Cache-Control: public, max-age=31536000, immutable
```

A changed file gets a new name, so the old URL can be cached for a year. This is the **cache-busting** pattern ([[b3-cache-busting]]).

**HTML documents**, which reference those assets and must update promptly:

```http
Cache-Control: no-cache
ETag: "page-v812"
```

Every navigation revalidates; unchanged pages cost a tiny `304`.

**Personalised or sensitive API responses**:

```http
Cache-Control: private, no-store
```

Use `private` (with a short `max-age`) for per-user data that can be cached in that user's browser; use `no-store` when nothing should be kept.

If a response has no `Cache-Control` and no `Expires` but has `Last-Modified`, browsers apply **heuristic freshness**, typically 10% of the time since last modification. That is why a missing header can cause "random" staleness. Always send an explicit `Cache-Control`.

The full caching model — the memory and disk caches, partitioning, and the interaction with service workers — is the subject of [[b3-http-caching]] and [[b3-cache-control-directives]].

> [!MISTAKE] Long max-age on un-hashed files
> Serving `/app.js` (no hash in the name) with `max-age=31536000` means users keep the old script for up to a year after you deploy, and nothing short of them clearing the cache fixes it. Only give long lifetimes to URLs whose content can never change.

## Set-Cookie / Cookie Headers {#b3-cookie-headers}

Cookies travel in two headers. The server sends **`Set-Cookie`** in a response to ask the browser to store a small named value; the browser then sends the stored values back in a **`Cookie`** request header on later requests to matching URLs. This pair is how HTTP — which treats every request independently — gets sessions, logins and preferences.

### Set-Cookie

```http
HTTP/1.1 200 OK
Set-Cookie: sid=a3fWa9; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=3600
Set-Cookie: theme=dark; Path=/; Max-Age=31536000
```

Each `Set-Cookie` header defines exactly one cookie: a `name=value` pair first, then **attributes** separated by `; `. The attributes are instructions to the browser and are never sent back:

- `Expires` / `Max-Age` — when to delete the cookie. Without either, it is a **session cookie**, removed when the browser session ends.
- `Domain` and `Path` — which URLs receive it.
- `Secure` — send only over HTTPS.
- `HttpOnly` — hide from JavaScript's `document.cookie`.
- `SameSite` (`Strict`, `Lax`, `None`) — whether to send it on cross-site requests.

Each attribute is covered in depth in [[b3-cookies-http]]. To delete a cookie, the server sends the same name, `Domain` and `Path` with `Max-Age=0` or a past `Expires`.

Two rules about the header itself catch people out. Multiple cookies need **multiple `Set-Cookie` headers**; you cannot comma-separate them, because `Expires` dates contain commas. And a page script can never read `Set-Cookie` from a `fetch` response — the browser processes it and strips it — so the way to confirm a cookie was stored is the Application/Storage panel in DevTools, not `res.headers`.

### Cookie

```http
GET /account HTTP/1.1
Host: shop.example
Cookie: sid=a3fWa9; theme=dark
```

The `Cookie` header contains only `name=value` pairs, joined by `; `. No attributes come back, so the server cannot tell when a cookie expires or which domain set it — it sees only the names and values. The browser includes every stored cookie whose domain, path, `Secure` and `SameSite` rules match the request, which means cookies ride along automatically on requests your code never touches, including images and cross-site form posts. That automatic attachment is what makes cookies convenient for sessions and also what makes cross-site request forgery possible ([[b3-csrf]]).

For `fetch`, whether cookies are attached depends on the `credentials` option: the default `same-origin` sends them only to the page's own origin; `include` sends them cross-origin too, which also requires the server to respond with `Access-Control-Allow-Credentials: true` ([[b3-cors-credentials]]).

## Common mistakes

**Forgetting `Vary`.** A server that returns different content based on `Accept-Language` or `Accept-Encoding` but omits `Vary` lets a CDN serve one user's version to everyone.

**Setting forbidden headers and assuming they were sent.** `headers: { Cookie: '…' }` in a browser `fetch` is silently dropped. Use `credentials` for cookies.

**Using `no-cache` to mean "never store".** It means "revalidate every time". Use `no-store` for sensitive responses.

**Manually setting `Content-Type` for `FormData`.** The boundary parameter goes missing and the server cannot parse the body. Let the browser set it.

**Expecting `res.text()` to honour a non-UTF-8 charset.** It does not; decode `arrayBuffer()` with `TextDecoder`.

## Interview perspective

"What is the difference between `no-cache` and `no-store`?" is common and a good filter. Answer with the revalidation flow: `no-cache` stores and revalidates with `ETag`/`If-None-Match` and can be answered by a cheap `304`; `no-store` never stores. Then give the HTML-versus-hashed-assets recipe to show you can apply it.

"How would you cache a single-page application?" expects hashed assets with `max-age=31536000, immutable`, `index.html` with `no-cache` plus an `ETag`, and API responses with `private` or `no-store` depending on sensitivity.

"Why can't JavaScript set the `Origin` or `Cookie` header?" tests whether you understand that servers make trust decisions on browser-controlled headers. Follow-ups often move to CORS: why can the script not read a custom response header? Because `Access-Control-Expose-Headers` is missing.

```quiz
Q: An HTML page shows `Ã©` wherever the text should show `é`. What is the most likely cause?
- [ ] The font does not contain the `é` glyph
- [x] UTF-8 bytes are being decoded with a single-byte encoding such as windows-1252
- [ ] The server compressed the response with Brotli
- [ ] The page is missing `X-Content-Type-Options: nosniff`
> In UTF-8, `é` is the two bytes `C3 A9`; windows-1252 maps those to `Ã` and `©`. A missing glyph shows a box or fallback font, not two different characters. Compression is reversed before decoding, and `nosniff` affects type guessing, not character sets. The fix is declaring `charset=utf-8` in `Content-Type` and `<meta charset>`.
```

```quiz
Q: Which `Cache-Control` value suits `index.html` of a single-page app whose script files have content hashes in their names?
- [ ] `public, max-age=31536000, immutable`
- [x] `no-cache` together with an `ETag`
- [ ] `no-store`
- [ ] No header, so the browser decides
> The HTML must pick up new deployments immediately because it references the new hashed file names. `no-cache` makes the browser revalidate every time, and an unchanged page costs only a `304`. A year-long `max-age` would pin users to old HTML; `no-store` wastes bandwidth by re-downloading; no header leaves freshness to unpredictable heuristics.
```

```quiz
Q: A server needs to set three cookies in one response. How must it send them?
- [ ] One header: `Set-Cookie: a=1, b=2, c=3`
- [ ] One header: `Set-Cookie: a=1; b=2; c=3`
- [x] Three separate `Set-Cookie` headers
- [ ] One `Cookie` header with three pairs
> Each `Set-Cookie` defines exactly one cookie; text after the first `;` is read as attributes, so `b=2` and `c=3` would be ignored as unknown attributes. Commas cannot be used because `Expires` dates contain commas. The `Cookie` header goes the other way, from browser to server.
```

## Practice

1. Pick a large site and inspect its main document, one hashed script and one API call in the Network panel. Record each response's `Cache-Control`, `ETag`, `Vary` and `Content-Type`, and explain the choice behind each.
2. Write a `fetch` helper that sends JSON, sets `Accept: application/json` and an `Authorization: Bearer` token, and throws if the response `Content-Type` is not JSON.
3. Given a font file served as `application/octet-stream` with `nosniff`, predict what the browser does and how to fix it.
4. Design response headers for a login endpoint that sets a session cookie, including `Set-Cookie` attributes and caching.

## Quick revision {#quick-revision}

- Header names are case-insensitive; HTTP/2+ uses lower case. Repeated list headers are equivalent to one comma-joined header; `Set-Cookie` is the exception.
- Forbidden request headers (`Cookie`, `Host`, `Origin`, `Referer`, `Accept-Encoding`, `Sec-*`…) cannot be set by scripts.
- Request headers: negotiation (`Accept*`), identity (`Cookie`, `Authorization`, `User-Agent`), context (`Origin`, `Referer`, `Sec-Fetch-*`), conditions (`If-None-Match`, `Range`).
- Response headers: body (`Content-Type`, `-Length`, `-Encoding`), caching (`Cache-Control`, `ETag`, `Vary`), state (`Set-Cookie`, `Location`), CORS (`Access-Control-*`), security (HSTS, CSP, `nosniff`, framing, referrer).
- `Content-Type` = `type/subtype; params`. Wrong types break module scripts; `nosniff` stops guessing. `text/javascript` is the preferred JS type.
- UTF-8 read as windows-1252 gives `Ã©`. `res.text()` always decodes UTF-8. Declare charset in header and `<meta charset>` early.
- `fetch` sets `Content-Type` for string, `URLSearchParams`, `FormData`, `Blob` bodies; set JSON yourself; never set it for `FormData`.
- `no-cache` = store but revalidate; `no-store` = never store; hashed assets get `max-age=31536000, immutable`; HTML gets `no-cache` + `ETag`.
- `Set-Cookie`: one cookie per header, attributes never sent back. `Cookie`: `name=value; name=value` only.

## Key takeaways {#key-takeaways}

- Headers are the shared vocabulary that lets browsers, servers and every cache in between cooperate without understanding each other's applications.
- The browser owns many request headers and hides some response headers; knowing which is which explains most "my header disappeared" bugs.
- `Content-Type` and its `charset` decide how bytes become a page, a script or text; declare them explicitly instead of letting anything guess.
- Caching is controlled with a handful of `Cache-Control` directives, and the standard recipe — immutable hashed assets, revalidated HTML, private or unstored personal data — covers most sites.
- Cookies are a request–response loop of `Set-Cookie` and `Cookie`, and their automatic attachment is both their convenience and their security risk.
