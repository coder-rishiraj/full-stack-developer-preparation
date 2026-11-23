---
summary: The same-origin policy is the browser rule that keeps one website's scripts from reading another website's pages, responses and storage. You will learn exactly what an origin is, how it differs from a "site", and what the policy allows and blocks for the DOM, the network and storage.
difficulty: intermediate
minutes: 60
objectives:
  - Compute the origin of any URL and decide whether two URLs are same-origin
  - Compare same-origin with same-site and predict which one a browser feature (cookies, storage, SameSite) uses
  - Explain what a script can and cannot do with a cross-origin window or iframe
  - Classify cross-origin network actions as writes, embeds or reads, and explain why only reads are blocked
  - Explain how storage is keyed by origin and why that does not make the policy a CSRF defence
---

## Introduction

You are logged in to your bank in one tab. In another tab you open a page from a site you have never heard of. That page runs JavaScript written by a stranger, on your computer, inside the same browser that holds your bank session cookie. What stops that script from loading `https://bank.example/account` and reading your balance? Or from opening the bank in a hidden iframe and reading the page's text? Or from reading the bank's `localStorage`?

The answer is the **same-origin policy (SOP)**: a rule built into every browser that says a script may freely read data belonging to its own **origin**, and may not read data belonging to a different origin unless that other origin explicitly agrees. The policy is the foundation of web security. Almost every other browser security feature you will meet — Cross-Origin Resource Sharing (CORS), `postMessage`, `SameSite` cookies, Content Security Policy, cross-origin isolation — either relaxes the same-origin policy in a controlled way or plugs a gap it leaves.

The policy is not one rule written in one place. It is a family of checks spread across the HTML, Fetch, DOM and storage standards, and each one is a little different. That is why developers often hold a slightly wrong picture of it — for example, believing it stops cross-origin requests from being sent (it mostly does not), or that it protects cookies by origin (cookies follow their own, older rules). This lesson builds the exact picture:

1. What an origin is, precisely (origin definition).
2. How "same-site" differs from "same-origin", and which features use which.
3. What the policy does to access between windows and documents.
4. What it does to network requests.
5. What it does to storage.

## Before you start

- **URLs and their parts** — scheme, host, port and path. See [[b3-url-components]].
- **HTTP requests and responses** — methods, headers, cookies. See [[b3-browser-http]] and [[b3-cookies]].
- **The `window` object and iframes** — what a browsing context is. See [[b3-bom]] and [[b3-iframes]].
- **`fetch`** — how scripts make requests. See [[b3-fetch]].

## The intuition

Think of the browser as an apartment building. Each origin is an apartment with its own lock. Scripts from an origin live inside that apartment: they can open every drawer, read every letter and rearrange the furniture. They can also send letters to other apartments, post things through other apartments' letterboxes, and hang a picture that another apartment painted on their own wall. What they cannot do is walk into another apartment and read what is inside.

That analogy captures the most important and most misunderstood property of the policy: **it restricts reading, not sending**. A page on `evil.example` can make your browser send a request to `bank.example`, with your cookies attached. It just cannot read the answer. Keep that in mind; the rest of the lesson keeps returning to it.

The analogy stops working in one place: in a real building the doors stop people from entering. In a browser, the "other apartment" (the other origin's server) usually still receives the request and acts on it. Only the reply is withheld from the sender's script.

## Origin definition (scheme + host + port) {#b3-origin-definition}

An **origin** is the security identity of a piece of web content. For an ordinary URL it is the triple of three parts of the URL:

- the **scheme** (also called the protocol), such as `https` or `http`;
- the **host**, such as `shop.example.com` (a domain name or an IP address);
- the **port**, such as `443`.

Two URLs are **same-origin** if and only if all three parts are equal. Everything else in the URL — the path, the query string, the fragment, any username or password — is ignored. The origin is written as `scheme://host:port`, with the port left out when it is the scheme's default (`80` for `http`, `443` for `https`).

You can see a URL's origin with the `URL` class, which behaves the same in browsers and in Node.js:

```js title="origins.js"
const base = 'https://shop.example.com/cart';
const candidates = [
  'https://shop.example.com/checkout?step=2',
  'http://shop.example.com/cart',
  'https://shop.example.com:8443/cart',
  'https://api.example.com/cart',
  'https://shop.example.com:443/cart',
  'https://SHOP.Example.com/cart#top',
];
const baseOrigin = new URL(base).origin;
console.log('base origin:', baseOrigin);
for (const c of candidates) {
  const o = new URL(c).origin;
  console.log(o === baseOrigin ? 'same ' : 'cross', o);
}
```

```output
base origin: https://shop.example.com
same  https://shop.example.com
cross http://shop.example.com
cross https://shop.example.com:8443
cross https://api.example.com
same  https://shop.example.com
same  https://shop.example.com
```

Walk through each line. The checkout page differs only in path and query, which are not part of the origin, so it is same-origin. The `http` URL differs in scheme: an unencrypted page could have been tampered with by anyone on the network, so it must not get the encrypted page's data. The `:8443` URL differs in port: two servers on one machine may belong to different owners. `api.example.com` differs in host, even though it shares the parent domain — subdomains are separate origins. The `:443` URL is same-origin because the URL parser removes the default port, so `https://shop.example.com:443` and `https://shop.example.com` are the same tuple. The last URL is same-origin because hostnames are case-insensitive and the parser lower-cases them, and the fragment is ignored.

Comparing `URL.origin` strings, as above, is the correct way to check origins in code. Comparing raw strings with `startsWith` is a classic bug: `'https://shop.example.com.evil.net'.startsWith('https://shop.example.com')` is `true`.

### Opaque origins

Some content has no meaningful scheme/host/port. The standard gives it an **opaque origin**: a unique, unforgeable identity that is equal only to itself. When serialised it becomes the string `"null"`. Content gets an opaque origin when it comes from:

- a `data:` URL that is navigated to or loaded in an iframe (modern browsers give it a fresh opaque origin, so it cannot script its embedder);
- an iframe with the `sandbox` attribute that does not include `allow-same-origin` (see [[b3-iframe-sandbox]]);
- in most browsers, a `file:` URL (the exact rules for local files differ between browsers).

Some URLs **inherit** an origin instead. A `blob:` URL carries the origin of the document that created it, and `about:blank` or `about:srcdoc` frames take the origin of the document that created them.

```js title="special-origins.js"
console.log(new URL('data:text/html,<p>hi</p>').origin);
console.log(new URL('blob:https://app.example.com/1b2c').origin);
console.log(new URL('http://[::1]:3000/').origin);
```

```output
null
https://app.example.com
http://[::1]:3000
```

> [!WARNING] "null" is not a safe value to trust
> Because every opaque origin serialises to `"null"`, a server that answers `Access-Control-Allow-Origin: null` or a `postMessage` handler that accepts `event.origin === 'null'` trusts every sandboxed iframe and `data:` page on the web, including an attacker's.

### Where the origin of a page comes from

A document's origin is normally the origin of the URL it was loaded from, and a script runs with the origin of the **document** it executes in, not the URL it was downloaded from. A `<script src="https://cdn.example/lib.js">` included by `https://app.example.com` runs as `https://app.example.com` with full access to that page. That is why including third-party scripts is a trust decision: the policy protects origins from each other, not a page from the code it chose to include.

## Same-site vs same-origin {#b3-same-site-vs-same-origin}

**Same-site** is a looser comparison than same-origin, and the two are easy to confuse. A **site** is the scheme plus the **registrable domain** — the part of the hostname that someone can actually register, one label below a **public suffix**. Ports are ignored, and so are subdomains.

A public suffix is a domain under which anyone can register names: `com`, `org`, `co.uk`, and also hosting domains such as `github.io`, where each user's subdomain belongs to a different person. Browsers ship the **Public Suffix List**, a list maintained by Mozilla, to know where those boundaries are. So:

- `app.example.com` and `api.example.com` have the registrable domain `example.com` → same-site.
- `alice.github.io` and `bob.github.io` → cross-site, because `github.io` is on the list and the registrable domains are `alice.github.io` and `bob.github.io`.

The scheme is part of the site too. Early definitions ignored it; browsers moved to **schemeful same-site** (Chrome 89 for cookies, and the HTML standard's definition), so `http://example.com` and `https://example.com` are cross-site.

The program below compares both relations. It uses a three-entry stand-in for the Public Suffix List to stay self-contained; a browser uses the full list.

```js title="site-vs-origin.js"
// A tiny stand-in for the Public Suffix List; real browsers ship the full list.
const PUBLIC_SUFFIXES = new Set(['com', 'co.uk', 'github.io']);

function registrableDomain(host) {
  const labels = host.split('.');
  for (let i = 0; i < labels.length; i++) {
    const suffix = labels.slice(i).join('.');
    if (PUBLIC_SUFFIXES.has(suffix)) {
      return i === 0 ? null : labels.slice(i - 1).join('.');
    }
  }
  return null;
}

function compare(a, b) {
  const ua = new URL(a);
  const ub = new URL(b);
  const sameOrigin = ua.origin === ub.origin;
  const sameSite = ua.protocol === ub.protocol &&
    registrableDomain(ua.hostname) === registrableDomain(ub.hostname);
  return `${sameOrigin ? 'same-origin' : 'cross-origin'}, ${sameSite ? 'same-site' : 'cross-site'}`;
}

const pairs = [
  ['https://app.example.com', 'https://api.example.com'],
  ['https://example.com', 'https://example.com:8443'],
  ['https://example.com', 'http://example.com'],
  ['https://shop.example.co.uk', 'https://blog.example.co.uk'],
  ['https://alice.github.io', 'https://bob.github.io'],
  ['https://example.com', 'https://evil.com'],
];
for (const [a, b] of pairs) console.log(`${a} vs ${b}: ${compare(a, b)}`);
```

```output
https://app.example.com vs https://api.example.com: cross-origin, same-site
https://example.com vs https://example.com:8443: cross-origin, same-site
https://example.com vs http://example.com: cross-origin, cross-site
https://shop.example.co.uk vs https://blog.example.co.uk: cross-origin, same-site
https://alice.github.io vs https://bob.github.io: cross-origin, cross-site
https://example.com vs https://evil.com: cross-origin, cross-site
```

Same-origin always implies same-site; the reverse is false. The `github.io` row shows why the Public Suffix List matters: without it, every GitHub Pages user would be "same-site" with every other.

### Which features use which

The distinction matters because different browser features draw their boundary at different lines:

| Feature | Boundary | Consequence |
|---|---|---|
| DOM access, `fetch` response reading, `localStorage`, IndexedDB | Origin | `app.example.com` cannot read `api.example.com`'s storage |
| `SameSite` cookie attribute | Site | A request from `app.example.com` to `api.example.com` is a same-site request, so `SameSite=Strict` cookies are sent |
| `Sec-Fetch-Site` request header | Both | Values `same-origin`, `same-site`, `cross-site`, `none` |
| Site isolation (separate processes) | Site | Same-site pages may share a process (see [[b3-site-isolation]]) |
| Storage partitioning of third-party iframes | Top-level site | Embedded content's storage is keyed by the site it is embedded in |

The practical lesson is that **same-site is not a security boundary between your own subdomains**. If `blog.example.com` runs an old, vulnerable CMS, an attacker who takes it over sends same-site requests to `app.example.com`, and `SameSite` cookies do not stop them. `SameSite` protects you from *other* sites (see [[b3-cookie-samesite]] and [[b3-csrf]]); it does not protect subdomains from one another.

## The policy in three parts

The same-origin policy is applied at three points where one origin could otherwise reach another origin's data: when scripts touch another window's document, when a script makes a network request, and when it touches client-side storage. The next three sections take them in turn.

```mermaid title="Where the same-origin policy applies"
flowchart LR
  S["Script running as origin A"] --> D["DOM of a window or frame from origin B"]
  S --> N["Response from origin B's server"]
  S --> T["Storage belonging to origin B"]
  D -->|"Only a few window properties and postMessage"| R1["Blocked otherwise"]
  N -->|"Send allowed, read needs CORS"| R2["Body hidden otherwise"]
  T -->|"Never shared"| R3["Separate storage per origin"]
```

## SOP & DOM access {#b3-sop-dom-access}

Under the same-origin policy, **DOM access** means a script reaching into the document of another window or frame — reading its text, changing its elements, calling its functions. Two windows of the same origin can do all of that freely; two windows of different origins can do almost none of it.

Scripts get references to other windows in several ways: `iframe.contentWindow`, `window.open()`'s return value, `window.opener`, `window.parent`, `window.top` and `window.frames[i]`. Each reference is a **`WindowProxy`**. When the window behind it is same-origin, the proxy gives full access. When it is cross-origin, the proxy exposes only a short, fixed allow-list and throws a `SecurityError` `DOMException` for everything else.

The program below shows both cases. It is browser-only: save it as `index.html`, serve it from `https://app.example.com`, and the iframe loads a page from a different origin. It was not run for this lesson; the comments state the behaviour the HTML standard requires.

```html title="index.html"
<iframe id="same" src="/help.html"></iframe>
<iframe id="other" src="https://widgets.example.net/clock.html"></iframe>
<script>
  window.addEventListener('load', () => {
    const same = document.getElementById('same');
    const other = document.getElementById('other');

    // Same origin: full access to the frame's document.
    console.log(same.contentDocument.title);      // the help page's title

    // Cross origin: the element is yours, its document is not.
    console.log(other.contentDocument);           // null
    console.log(other.contentWindow.length);      // allowed: number of child frames
    try {
      console.log(other.contentWindow.document);  // not on the allow-list
    } catch (err) {
      console.log(err.name);                      // "SecurityError"
    }
    other.contentWindow.postMessage('ping', 'https://widgets.example.net');
  });
</script>
```

Notice the difference between the `<iframe>` *element* and the window inside it. The element belongs to your document, so you can resize it, move it, or remove it. The document inside belongs to the other origin. `contentDocument` returns `null` rather than throwing, while touching `contentWindow.document` throws; both mean "no access".

### What a cross-origin window still exposes

The HTML standard lists exactly what remains available on a cross-origin `Window`:

| Allowed | Why it is safe or needed |
|---|---|
| `window.postMessage()` | The deliberate, consenting communication channel |
| `closed`, `close()`, `focus()`, `blur()` | Managing a popup you opened |
| `frames`, `length`, `parent`, `top`, `opener`, `self`, `window` | Navigating the frame tree to find the right window to message |
| `location` — setting `href`, calling `replace()` | Navigating the other window (but not reading where it is) |

Everything else — `document`, `localStorage`, global variables, functions defined by the other page — throws. Even reading `location.href` throws, because the URL of another origin's page can itself be private (it can contain search terms or tokens).

Some of these leftovers are still leaks. `length` tells an attacker how many iframes a page has, which can reveal whether a user is logged in to it. Navigating `location` lets an opener redirect the page it opened. That is part of the motivation for `rel="noopener"` and for the `Cross-Origin-Opener-Policy` header covered in [[b3-cross-origin-isolation]].

### Communicating across origins

When two origins genuinely need to cooperate — a payment widget and the shop that embeds it — the answer is `postMessage`, not relaxing the policy. The sender names the origin it is willing to deliver to, and the receiver checks `event.origin`:

```js title="parent.js (browser-only)"
window.addEventListener('message', (event) => {
  // Compare the exact origin string; never use includes() or startsWith().
  if (event.origin !== 'https://widgets.example.net') return;
  console.log('widget says', event.data);
});
```

See [[b3-postmessage]] and [[b3-postmessage-origin-check]]. The older way to let two subdomains script each other was `document.domain`, which is now deprecated; see [[b3-document-domain-legacy]].

### Why the DOM rule exists

If any page could read any frame's document, the bank attack from the introduction would be three lines long: embed the bank in an invisible iframe, wait for it to load with the user's cookies, read `contentDocument.body.innerText`. The DOM rule closes that. It does not stop the embedding itself — framing is a separate threat (clickjacking), handled by the framed site with `X-Frame-Options` or CSP `frame-ancestors` (see [[b3-clickjacking]]).

## SOP & network access {#b3-sop-network-access}

The network part of the same-origin policy decides what a page may do with **resources on other origins** — requests it makes and the responses that come back. Its rule is easiest to understand by splitting cross-origin interactions into three kinds:

| Kind | Examples | Allowed? |
|---|---|---|
| **Cross-origin writes** | Links, redirects, form submissions, `fetch` with `method: 'POST'` | Generally allowed |
| **Cross-origin embedding** | `<img>`, `<script>`, `<link rel="stylesheet">`, `<video>`, `<iframe>`, fonts via `@font-face` (fonts need CORS) | Generally allowed |
| **Cross-origin reads** | Reading a `fetch` body or `XMLHttpRequest` response, reading pixels from a cross-origin image | Blocked unless the server opts in with CORS |

The web was built on linking and embedding across sites, so the first two could not be banned without breaking it. What the policy protects is the *contents* of responses. An `<img>` from another origin is displayed, but your script cannot read its pixels; a `<script>` from another origin runs, but your script cannot read its source text.

### What fetch actually does

When a page at `https://app.example.com` calls `fetch('https://api.other.com/data')`:

1. The browser sends the request (for "simple" requests immediately; for others it first sends a CORS preflight — see [[b3-cors-preflight]]).
2. The server receives it and responds. Any side effect on the server has already happened.
3. The browser checks the response for `Access-Control-Allow-Origin`. If it allows `https://app.example.com`, the script gets the response. If not, the `fetch` promise rejects with a `TypeError`, and the script cannot see the status, headers or body.

With `mode: 'no-cors'`, step 3 is different: the promise resolves with an **opaque response** whose `status` is `0`, whose headers are empty and whose body cannot be read. It is useful only for handing the response to something that may use it without exposing it, such as a service worker cache.

The rule applies to more than `fetch`. Drawing a cross-origin image (without CORS) onto a `<canvas>` **taints** the canvas, after which `getImageData()` and `toDataURL()` throw a `SecurityError`. An error thrown by a cross-origin script is reported to `window.onerror` only as `"Script error."` with no message or line, unless the script was loaded with the `crossorigin` attribute and served with CORS headers.

> [!IMPORTANT] The same-origin policy is not a CSRF defence
> Because writes are allowed, a page on `evil.example` can submit a form to `https://bank.example/transfer`, and the browser may attach the user's cookies. The policy stops the attacker reading the result, not the transfer from happening. Servers must protect state-changing requests themselves, with `SameSite` cookies, CSRF tokens and origin checks. See [[b3-csrf]].

### Gaps the network rule leaves

The "embedding is allowed" rule has been abused. Old JSON APIs served data as a JavaScript array, which an attacker could load with `<script src>` and observe; JSONP turned that into an intentional (and unsafe) feature — see [[b3-jsonp-legacy]]. Since the Spectre CPU attacks of 2018, a bigger gap matters: a response loaded via `<img>` or `<script>` still lands in the attacker page's process memory, where a speculative-execution attack could read it. Browsers answer with **Opaque Response Blocking (ORB)** (formerly Cross-Origin Read Blocking, CORB), which refuses to hand JSON, HTML or XML responses to an `<img>` or `<script>` that clearly cannot use them, and with process isolation — the subject of [[b3-cross-origin-isolation]].

### Relaxing the rule on purpose

The server, never the client, decides whether a cross-origin read is allowed. **CORS** is the mechanism: response headers that name which origins may read, with which methods, headers and credentials. Client code cannot grant itself access; a "CORS error" is fixed on the server or by putting both parts behind one origin (a reverse proxy). See [[b3-cors]].

## SOP & storage access {#b3-sop-storage-access}

Client-side storage is the third area the same-origin policy guards. **Storage access** here means reading or writing data a browser keeps on behalf of a site: Web Storage (`localStorage`, `sessionStorage`), IndexedDB, the Cache API, service worker registrations, and the Origin Private File System. All of these are **keyed by origin**: each origin gets its own separate set, and no API exists to read another origin's set.

So `https://app.example.com` and `https://api.example.com` have two different `localStorage` areas, even though they are same-site, and `http://app.example.com` has a third. A common surprise is moving a site from `http` to `https`, or from `www.example.com` to `example.com`, and finding every user's saved state gone: the data still exists, under the old origin, unreachable from the new one.

```js title="storage-per-origin.js (browser-only, not run here)"
// On https://app.example.com
localStorage.setItem('theme', 'dark');

// Later, on https://api.example.com (same site, different origin)
console.log(localStorage.getItem('theme')); // null: a different storage area
```

`sessionStorage` is narrower still: it is keyed by origin *and* by the top-level tab, so two tabs of the same origin do not share it (see [[b3-sessionstorage]]).

### Cookies are the exception

Cookies predate the same-origin policy and follow their own scoping rules, which are looser in several ways:

- A cookie set with `Domain=example.com` is sent to every subdomain.
- Cookies historically ignored the port, so `example.com:3000` and `example.com:8080` share cookies.
- Without the `Secure` attribute, a cookie set over `https` was also sent over `http`.

That is why cookie security is a topic of its own: the `Secure`, `HttpOnly`, `SameSite` attributes and `__Host-` prefix exist to tighten what the origin model would have given for free. See [[b3-cookie-domain-path]] and [[b3-cookie-security-model]].

### Storage partitioning

Origin-keyed storage alone leaves a tracking hole: an iframe from `tracker.example` embedded on a thousand sites is the same origin everywhere, so it shares one `localStorage` and can recognise a user across all of them. Browsers now **partition** storage for embedded content: the key is the embedded origin *plus* the top-level site. Safari did this first, Firefox enabled it by default as State Partitioning, and Chrome shipped storage partitioning in Chrome 115 (2023). The tracker iframe on `news.example` and on `shop.example` now sees two unrelated storage areas. Third-party cookies are on a similar path; see [[b3-third-party-cookies]].

### Storage and XSS

Origin keying protects storage from *other* origins. It does nothing against script running *as your origin*. If an attacker injects script into your page through cross-site scripting (XSS), that script is same-origin and can read every token in `localStorage`. That is the main argument for keeping session tokens in `HttpOnly` cookies, which scripts cannot read at all (see [[b3-xss]] and [[b3-storage-security]]).

## How it works internally

Browsers do not run the policy as one check. Each subsystem compares origins at its own boundary:

- **Bindings layer.** Every `Window` and `Location` object is reached through a `WindowProxy`. When script accesses a property, the engine compares the accessor's origin with the target's and, if they differ, consults the cross-origin allow-list before throwing `SecurityError`.
- **Fetch.** The Fetch standard records each request's *origin* and *mode* (`cors`, `no-cors`, `same-origin`, `navigate`). The response is wrapped as a *basic*, *cors* or *opaque* filtered response, and the wrapper decides which fields script can see.
- **Storage.** Storage backends are indexed by a **storage key** — today the origin plus, for embedded content, the top-level site.
- **Processes.** Since Chrome 67 (desktop) and Firefox 95, sites are placed in separate operating-system processes, so a renderer compromised by one site cannot read another site's memory even if a bug defeated the checks above. See [[b3-site-isolation]].

The last point explains a gap: process isolation is per *site*, so two same-site, cross-origin pages may share a process. The policy's checks still apply between them; the operating-system boundary does not.

## In real systems

- **Single-page app with an API on a subdomain.** `app.example.com` calling `api.example.com` is cross-origin, so the API needs CORS headers, and requests with cookies need `credentials: 'include'` and `Access-Control-Allow-Credentials: true`. Many teams avoid this by routing `/api` through the same origin.
- **Embedded widgets** (payments, chat, maps) run in a cross-origin iframe so the host page cannot read card numbers, and talk to the host via `postMessage` with strict origin checks.
- **OAuth popups** use `window.opener.postMessage` to return a result to the opener across origins.
- **Content on user subdomains.** Services that host user content (GitHub Pages, Google's `googleusercontent.com`) put it on separate registrable domains on the Public Suffix List, so user pages are not same-site with each other or with the main product.

## Trade-offs and alternatives

The policy is a compromise. Blocking only reads kept the web's linking and embedding model, at the cost of leaving cross-site writes (CSRF) and side channels (frame counting, timing, Spectre) to other defences. Keying by origin, not site, isolates subdomains from each other, which is safer but forces CORS or proxies between parts of the same product. Each relaxation mechanism has a narrow purpose:

| Need | Use | Avoid |
|---|---|---|
| Read another origin's API | CORS on that server | JSONP, disabling web security in the browser |
| Talk between windows of different origins | `postMessage` with origin checks | `document.domain` |
| Share login across subdomains | A cookie with `Domain=` and server-side checks | Copying tokens through `localStorage` |
| Stronger isolation for powerful APIs | Cross-origin isolation (COOP + COEP) | Relying on SOP alone |

## Common mistakes

**Believing SOP blocks the request.** The request is usually sent and processed; only the response is hidden. Fix: protect state-changing endpoints with CSRF defences.

**Comparing origins with string prefixes.** `event.origin.startsWith('https://example.com')` accepts `https://example.com.attacker.net`. Fix: compare full origin strings for equality, or check membership in a set of exact origins.

**Treating subdomains as same-origin.** `www.example.com` and `example.com` are different origins with different storage. Fix: pick one canonical host and redirect the other.

**Allowing the `null` origin.** Accepting `Origin: null` trusts every sandboxed iframe. Fix: never allow-list `null`.

**Trying to fix a CORS error in the client.** Adding `Access-Control-Allow-Origin` to the *request* does nothing. Fix: configure the server, or proxy through your own origin.

## Interview perspective

**"What is the same-origin policy?"** A strong answer defines the origin as scheme + host + port, says the policy stops scripts *reading* cross-origin data (DOM, responses, storage), and immediately adds that it does not stop requests being sent, which is why CSRF exists.

**"Are `https://a.example.com` and `https://b.example.com` same-origin? Same-site?"** Cross-origin, same-site. Follow-up: which matters for `SameSite=Lax` cookies? Site, so a request between them carries `Lax` and `Strict` cookies.

**"Why can I load an image from any site but not `fetch` it?"** Embedding displays the resource without giving its bytes to script; `fetch` would hand the bytes to script, so it requires the server's CORS consent.

**"How would you let two origins communicate?"** `postMessage` with a specific `targetOrigin` and an exact `event.origin` check; for HTTP reads, CORS.

```quiz
Q: Which pair of URLs is same-origin?
- [ ] `http://example.com/a` and `https://example.com/a`
- [ ] `https://example.com` and `https://www.example.com`
- [x] `https://example.com:443/x?y=1` and `https://example.com/z#top`
- [ ] `https://example.com:8080` and `https://example.com:8081`
> The origin is scheme, host and port only. `:443` is the default HTTPS port and is normalised away, and path, query and fragment are ignored. The other pairs differ in scheme, host (`www` is a different host) or port.
```

```quiz
Q: A page on `https://evil.example` submits a hidden form with `method="POST"` to `https://bank.example/transfer`. What does the same-origin policy do?
- [ ] It blocks the request before it leaves the browser
- [ ] It strips the user's cookies from the request
- [x] It lets the request through but prevents `evil.example`'s script from reading the response
- [ ] It turns the request into a CORS preflight
> Cross-origin writes such as form submissions are allowed; the policy restricts reads. Whether cookies are attached depends on their `SameSite` attribute, not on SOP, and plain HTML form posts never trigger a preflight. Protecting the transfer is the server's job.
```

```quiz
Q: `https://app.example.com` stores a value in `localStorage`. Which page can read it?
- [ ] `https://api.example.com`, because it is same-site
- [ ] `http://app.example.com`, because the host is the same
- [x] Another page on `https://app.example.com`
- [ ] Any page that has the user's cookies
> Web Storage is keyed by origin. A different subdomain or a different scheme is a different origin with a separate storage area, whatever cookies are present.
```

## Practice

1. Write a function `isSameOrigin(a, b)` using `new URL()` and test it on ten tricky pairs (default ports, upper-case hosts, `data:` URLs, IPv6 hosts).
2. For each of these, say whether the policy allows it from `https://app.example.com`: reading `contentDocument` of an iframe from `https://help.example.com`; submitting a form to `https://pay.other.com`; drawing a CORS-less image from `https://cdn.other.com` and calling `toDataURL()`; reading `sessionStorage` from a second tab of the same origin.
3. Explain to a colleague why moving `www.example.com` to `example.com` logged users out of a feature that kept its state in `localStorage`, and how you would migrate the data.

## Quick revision {#quick-revision}

- Origin = scheme + host + port; default ports are normalised; path, query, fragment ignored.
- Opaque origins (sandboxed iframes, `data:` documents, usually `file:`) serialise to `"null"` and equal only themselves; never trust `"null"`.
- Site = scheme + registrable domain (via the Public Suffix List); ports and subdomains ignored. Same-origin implies same-site, not the reverse.
- Cookies (`SameSite`), `Sec-Fetch-Site` and process isolation use site; DOM, fetch reads and storage use origin.
- Cross-origin windows expose only `postMessage`, `closed`, `close`/`focus`/`blur`, frame-tree properties and write-only `location`; everything else throws `SecurityError`.
- Network: writes and embeds allowed, reads blocked without CORS; `no-cors` gives opaque responses; cross-origin images taint canvases.
- Storage (Web Storage, IndexedDB, Cache API, service workers) is per origin, and for embedded content also partitioned by top-level site. Cookies follow looser domain rules.
- SOP is not CSRF protection and does not protect against XSS.

## Key takeaways {#key-takeaways}

- The same-origin policy restricts what a script can *read* from other origins, not what it can send.
- An origin is exactly scheme, host and port; compare origins by full equality, never by prefix.
- Same-site is a wider, cookie-oriented boundary; your own subdomains are same-site but cross-origin.
- Cross-origin windows can only be messaged and navigated, not inspected; use `postMessage` to cooperate.
- Cross-origin reads need the server's consent through CORS; nothing the client does can grant it.
- Storage is isolated per origin (and partitioned per top-level site when embedded), while cookies follow older, looser rules.
