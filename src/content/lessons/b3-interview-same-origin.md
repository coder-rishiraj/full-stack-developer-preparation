---
summary: The same-origin policy is the browser's basic security boundary — it lets pages embed content from anywhere but stops them reading or scripting content from other origins. You will learn to decide whether two URLs share an origin, predict what a page can and cannot do across origins in common scenarios, and explain the safe ways to cross that boundary.
difficulty: intermediate
minutes: 40
objectives:
  - Determine whether two URLs are same-origin, same-site or neither
  - Explain the three categories of cross-origin interaction — writes, embeds and reads
  - Predict the outcome of cross-origin scenarios involving fetch, iframes, storage and canvas
  - Use postMessage safely, including origin checks on both sides
  - Distinguish same-origin from same-site and explain why cookies use the latter
---

## Introduction

You are logged in to your bank in one tab and reading a random blog in another. The blog's JavaScript runs in your browser, with your network connection and your cookies nearby. What stops it from loading your bank's account page in a hidden frame and reading your balance? The **same-origin policy (SOP)**.

The SOP is the oldest and most important security rule on the web: **scripts from one origin cannot read data belonging to another origin**. Almost every other browser security feature — CORS, cookie `SameSite`, Content Security Policy, site isolation — either relaxes it, tightens it, or builds on it.

Interviewers ask "same-origin policy scenarios" because the rule is easy to state and surprisingly subtle to apply: a page *can* load a cross-origin image but not read its pixels, *can* submit a form to another origin but not read the reply, *can* embed an iframe but not touch its DOM. This lesson gives you a framework that answers every one of those cases. The detailed mechanics are in [[b3-same-origin]] and [[b3-origin-definition]].

## Before you start

- **URLs** — scheme, host, port and path.
- **The DOM and iframes** — that an `<iframe>` holds a separate document with its own `window`.
- **`fetch`** — see [[b3-fetch]]. CORS, which relaxes SOP, is covered in [[b3-interview-cors]].

## The intuition

Think of each origin as a separate flat in an apartment building. You can post letters to any flat (send requests). You can hang a neighbour's painting on your own wall if they lend it to you (embed an image or script) — guests see it, but you are not allowed to take it apart and examine its canvas. What you cannot do is walk into the neighbour's flat and read their diary (read their DOM, storage or private responses) unless they hand it to you through the letterbox (CORS or `postMessage`).

The analogy stops in one place: some things you hang on your wall do run in your flat. A cross-origin `<script src>` executes with *your* page's privileges — so including someone's script means trusting it completely.

## What is an origin

An **origin** is the triple **scheme + host + port**. Path, query string and fragment do not matter. Default ports count: `https://example.com` means port 443.

Compare each URL with `https://shop.example.com/cart`:

| URL | Same origin? | Why |
|---|---|---|
| `https://shop.example.com/checkout?step=2` | Yes | Only path and query differ |
| `https://shop.example.com:443/` | Yes | 443 is the default HTTPS port |
| `http://shop.example.com/cart` | No | Scheme differs |
| `https://api.example.com/cart` | No | Host differs (subdomains count) |
| `https://shop.example.com:8443/cart` | No | Port differs |
| `https://example.com/cart` | No | Host differs |

Some URLs get an **opaque origin**: a sandboxed iframe without `allow-same-origin`, a `data:` URL document, or a file opened from disk in most browsers. An opaque origin is never same-origin with any other document's origin, so these documents cannot read anything cross-origin and nobody can read them.

### Same origin vs same site

A **site** is the scheme plus the **registrable domain** — the part just below a public suffix such as `.com` or `.co.uk`. `https://shop.example.com` and `https://api.example.com` are **cross-origin but same-site**. `https://a.github.io` and `https://b.github.io` are cross-site, because `github.io` is on the Public Suffix List and each subdomain is a separate registrable domain.

The distinction matters because **cookies** use site, not origin, for `SameSite` decisions, and Chromium's process isolation is per site. SOP for scripts and DOM is per origin. Mixing the two up is a common interview slip. See [[b3-same-site-vs-same-origin]].

## The three kinds of cross-origin interaction

The cleanest way to reason about SOP, used by MDN and the specs, is to split interactions into three kinds.

**Cross-origin writes are typically allowed.** Links, redirects and form submissions can send requests to any origin. That is how the web works — you can link to anyone. It also means SOP does not stop **Cross-Site Request Forgery (CSRF)**, where a malicious page submits a form to your bank using your cookies ([[b3-csrf]]).

**Cross-origin embedding is typically allowed.** `<img>`, `<script src>`, `<link rel="stylesheet">`, `<video>`, `<iframe>` and `@font-face` (with CORS) can all display or run resources from other origins. The embedding page uses the resource but does not get its raw content.

**Cross-origin reads are blocked.** Reading a `fetch` response body, reading another frame's DOM, reading pixels from a canvas tainted by a cross-origin image, or reading another origin's storage is blocked unless the other side opts in.

> [!IMPORTANT] The one-line rule
> Sending and embedding are allowed; reading is blocked by default. Every scenario question reduces to "is this page trying to read something that belongs to another origin?"

## Scenarios

### Fetching another origin's API

`fetch('https://api.other.com/me')` from `https://app.com` sends the request, but the page cannot read the response unless `api.other.com` returns matching CORS headers. Simple requests still reach the server. See [[b3-interview-cors]].

### Scripting an iframe

```js title="parent page on https://app.com (illustrative, not run)"
const frame = document.querySelector('iframe');   // src="https://bank.com/"

frame.contentWindow.location.href = 'https://bank.com/logout'; // allowed: navigation
frame.contentWindow.postMessage('hi', 'https://bank.com');      // allowed
frame.contentWindow.document;   // throws SecurityError: cross-origin read
```

A cross-origin `window` reference exposes only a small set of members: `location` (navigation, not reading `href`), `postMessage`, `close`, `closed`, `focus`, `blur`, `frames`, `length`, `opener`, `parent`, `self`, `top` and `window`. Everything else throws a `SecurityError`. The same rules apply to a window opened with `window.open`.

To stop being framed at all — the defence against **clickjacking**, where a site shows yours in a transparent iframe and tricks users into clicking — a site sends `Content-Security-Policy: frame-ancestors 'self'` (or the older `X-Frame-Options: DENY`). See [[b3-csp-frame-ancestors]].

### Canvas tainting

Drawing a cross-origin image onto a `<canvas>` is allowed — it is embedding. But the canvas becomes **tainted**, and `getImageData()`, `toDataURL()` and `toBlob()` then throw a `SecurityError`, because they would read the other origin's pixels. If the image server sends CORS headers and the image is loaded with `crossorigin="anonymous"`, the canvas stays clean.

### Storage and cookies

`localStorage`, `sessionStorage` and IndexedDB are keyed by origin. `app.example.com` cannot read `api.example.com`'s `localStorage`, even though they are same-site. Cookies are different: they are scoped by domain and path, not origin, and a cookie set with `Domain=example.com` is shared by all subdomains. In modern browsers, storage in third-party iframes is also **partitioned** by the top-level site, so an embedded widget gets separate storage on each site that embeds it. See [[b3-sop-storage-access]] and [[b3-interview-cookies-vs-storage]].

### Cross-origin scripts and errors

A `<script src="https://cdn.other.com/lib.js">` runs with your page's full privileges. If it throws, your `window.onerror` sees only "Script error." without details, unless the script was loaded with `crossorigin` and served with CORS headers — the browser hides error details so a page cannot learn what another origin's script contained.

## Crossing the boundary safely: postMessage

When two origins genuinely need to talk — a payment iframe and its host page, an OAuth popup — use `window.postMessage`. The sender names the receiver's origin; the receiver checks the sender's origin.

```js title="safe-messaging.js (illustrative, not run)"
// In the parent on https://shop.com: send only to the expected origin.
widget.contentWindow.postMessage({ type: 'resize?' }, 'https://pay.example');

// In the iframe on https://pay.example: verify who is talking.
window.addEventListener('message', (event) => {
  if (event.origin !== 'https://shop.com') return;      // ignore everyone else
  if (event.data?.type === 'resize?') {
    event.source.postMessage({ type: 'height', value: 480 }, event.origin);
  }
});
```

Two checks make this safe. The **`targetOrigin`** argument (never `'*'` for sensitive data) ensures the message is delivered only if the receiving window is still at that origin — the iframe may have been navigated elsewhere. The **`event.origin` check** ensures the receiver does not act on messages from any page that can get a reference to it. Treat `event.data` as untrusted input even after the check. See [[b3-postmessage-origin-check]].

`document.domain` once let two same-site pages relax SOP by both setting it to the parent domain. It is deprecated; Chromium disables setting it by default since Chrome 115 unless the page opts out of origin-keyed agent clusters. Do not use it in new code.

```quiz
Q: Which pair is same-origin?
- [ ] `http://example.com` and `https://example.com`
- [ ] `https://example.com` and `https://www.example.com`
- [x] `https://example.com/a?x=1` and `https://example.com:443/b`
- [ ] `https://example.com:8080` and `https://example.com:8081`
> Origin is scheme, host and port. Paths and queries are ignored, and 443 is the default HTTPS port, so the third pair matches. The others differ in scheme, host or port.

Q: A page draws an image from another origin (no CORS) onto a canvas and calls `canvas.toDataURL()`. What happens?
- [ ] The image fails to draw
- [ ] It works because drawing is embedding
- [x] Drawing works, but `toDataURL()` throws a `SecurityError` because the canvas is tainted
- [ ] The browser sends a preflight
> Embedding the image is allowed. Reading its pixels back out is a cross-origin read, so the tainted canvas refuses.
```

## How it works internally

SOP checks happen in several places. The DOM bindings check the origin before letting one `window` access another's properties. The network layer applies CORS before delivering response bodies. Storage is looked up by an origin key (and, for third-party contexts, the top-level site). Since Spectre-class CPU attacks showed that a script can sometimes read memory in its own process, Chromium and Firefox also put different sites in different operating-system processes (**site isolation**), and **Cross-Origin Read Blocking (CORB)**, now part of the Fetch standard as Opaque Response Blocking, stops sensitive cross-origin responses such as JSON from ever entering the wrong process. See [[b3-origin-keyed-processes]] and [[b3-cross-origin-isolation]].

## In real systems

Single sign-on flows use redirects (cross-origin writes) and `postMessage` from popups rather than reading cross-origin frames. Embedded payment forms run in iframes on the payment provider's origin, so the merchant page's scripts — and any XSS on the merchant — cannot read card numbers. Teams that host user-generated content (GitHub's `githubusercontent.com`, Google's `googleusercontent.com`) put it on a separate *site* so that a malicious upload cannot read the main application's cookies or DOM. APIs and frontends on different subdomains are cross-origin and need CORS, but are same-site, so `SameSite=Lax` cookies still flow between them.

## Trade-offs and alternatives

SOP is strict by default so that mistakes fail closed. Each relaxation trades safety for capability: CORS exposes responses to chosen origins; `postMessage` opens a channel that must be validated; `Domain=` cookies share sessions across every subdomain, including a forgotten one an attacker might take over. A reverse proxy that puts everything on one origin avoids these relaxations but also removes the isolation between parts of the app — an XSS in the blog then has full access to the account pages.

## Common mistakes

> [!MISTAKE] "SOP stops cross-site requests"
> SOP stops *reading* responses. Requests, including form posts with cookies, still go out. CSRF defences — `SameSite` cookies, CSRF tokens — are separate. See [[b3-interview-xss-csrf]].

**Treating subdomains as the same origin.** `app.example.com` and `api.example.com` are cross-origin for scripts and storage.

**`postMessage(data, '*')` with secrets.** Any page that now occupies the target window receives the data.

**Skipping the `event.origin` check.** Any site that can open or frame your page can send it messages.

**Trusting third-party scripts.** A cross-origin `<script>` runs with your origin's privileges; SOP does not sandbox it. Use Subresource Integrity (`integrity=`) and CSP.

## Interview perspective

> [!INTERVIEW] A framework answer
> "An origin is scheme, host and port. SOP lets a page send requests and embed resources cross-origin, but blocks it from reading cross-origin data: response bodies, another frame's DOM, canvas pixels, storage. Opting in is the other side's choice — CORS for responses, `postMessage` with origin checks for windows, CORS-enabled images for canvas. SOP is about reads, so it doesn't stop CSRF, and it is about origins, while cookies and `SameSite` use sites."

Expect scenario questions: *Can `a.example.com` read `b.example.com`'s localStorage?* (No.) *Can a page tell whether a cross-origin image loaded?* (Yes, via `onload`/`onerror` — a known small leak.) *Why does my iframe's `contentDocument` return `null`?* (Cross-origin.)

## Practice

1. For `https://app.example.com:443`, classify ten URLs you invent as same-origin, same-site cross-origin, or cross-site.
2. Write the `message` listener for an OAuth popup that only accepts a `{ code }` message from your auth origin.
3. Explain why user uploads should be served from a different site, not only a different subdomain.
4. List what a cross-origin `window` reference lets you do, and why each allowed member is safe.

## Quick revision {#quick-revision}

- Origin = scheme + host + port; path, query and fragment are ignored.
- Site = scheme + registrable domain (eTLD+1); subdomains are cross-origin but same-site.
- Writes (links, forms, redirects) and embeds (img, script, iframe) are allowed; reads are blocked.
- Cross-origin frames: only `location`, `postMessage` and a few properties; `document` throws.
- Canvas with a non-CORS cross-origin image is tainted; reading pixels throws.
- Web storage is per origin (and partitioned in third-party contexts); cookies are per domain/path.
- `postMessage`: send with exact `targetOrigin`, verify `event.origin`, validate data.
- SOP does not prevent CSRF; `document.domain` is deprecated.

## Key takeaways {#key-takeaways}

- The same-origin policy blocks reading another origin's data, not sending requests to it or embedding it.
- Origin and site are different, and cookies follow site rules while scripts and storage follow origin rules.
- Every legitimate cross-origin read requires the other side to opt in — CORS, `postMessage` or CORS-enabled media.
- Scenario questions become easy once you ask: "is this a write, an embed or a read?"
