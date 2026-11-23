---
summary: Security headers are HTTP response headers that switch on stricter browser behaviour for your site — forcing HTTPS, limiting what leaks in the Referer, disabling powerful features, blocking framing and MIME sniffing. You will learn what each important header does, how HSTS, Referrer-Policy and Permissions-Policy work in detail, and how to roll out a sensible baseline without breaking your site.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why browsers need opt-in headers and which threat each common security header addresses
  - Configure Strict-Transport-Security safely, including includeSubDomains, preload and the first-visit problem
  - Choose a Referrer-Policy and predict the Referer a browser sends for a given navigation
  - Write a Permissions-Policy header and iframe allow attribute that grant powerful features only where needed
  - Audit a response's headers and recognise obsolete or harmful ones
---

## Introduction

Browsers keep a great deal of risky behaviour switched on by default, because turning it off would break older websites. They will load a site over plain HTTP if the user types `example.com`. They will send the full URL of the current page to every site it links to. They let any embedded iframe ask for the camera. They will guess that a file served as `text/plain` is really JavaScript.

A site that does not need that behaviour can tell the browser to turn it off with **security headers**: HTTP response headers whose only job is to make the browser apply stricter rules to the site's pages. They cost almost nothing to send and protect every user whose browser supports them.

This lesson gives an overview of the headers a production site should send, then teaches three of them in depth: **HSTS** (force HTTPS), **Referrer-Policy** (control what URL information leaks) and **Permissions-Policy** (control access to powerful features). Content Security Policy has its own lessons ([[b3-csp]]), and framing protection is covered in [[b3-clickjacking]].

## Before you start

- [[b3-browser-security]] — the threat model; headers are one layer of defence in depth.
- [[b3-https-browser]] and [[b3-tls-certificates]] — what HTTPS protects and how the browser verifies a certificate.
- [[b3-fetch-headers]] — request and response headers in general.
- [[b3-iframes]] — needed for the Permissions-Policy section.

## The intuition

A website and a browser have a standing agreement full of permissive defaults written in the 1990s. Security headers are the website adding clauses: "never contact me without encryption", "do not tell other sites which page my users came from", "nobody on my pages may use the microphone". The browser honours the clauses for that site. A clause the browser does not understand is ignored, so headers fail *open*: an old browser simply keeps the defaults. That is why they are a layer of defence and never the only one.

## The baseline set

| Header | Protects against | Typical value |
|---|---|---|
| `Content-Security-Policy` | XSS impact, data exfiltration, clickjacking (`frame-ancestors`) | Nonce-based `script-src` + `object-src 'none'; base-uri 'none'; frame-ancestors 'self'` |
| `Strict-Transport-Security` | Downgrade to HTTP, SSL stripping | `max-age=31536000; includeSubDomains` |
| `X-Content-Type-Options` | MIME sniffing turning uploads into scripts/styles | `nosniff` |
| `X-Frame-Options` | Clickjacking in old browsers | `DENY` or `SAMEORIGIN` |
| `Referrer-Policy` | URL leaks via `Referer` | `strict-origin-when-cross-origin` |
| `Permissions-Policy` | Abuse of camera, geolocation, etc. by your pages or embeds | `camera=(), microphone=(), geolocation=()` |
| `Cross-Origin-Opener-Policy` | Cross-window attacks, XS-Leaks; needed for cross-origin isolation | `same-origin` |
| `Cross-Origin-Resource-Policy` | Other sites embedding your resources (Spectre-style reads) | `same-origin` or `same-site` |

A few notes on headers not covered in depth below:

- **`X-Content-Type-Options: nosniff`** tells the browser to trust the `Content-Type` you send. Without it, browsers may "sniff" content and, for example, run a user-uploaded file served as `text/plain` as a script when it is referenced by a `<script>` tag. With `nosniff`, scripts and stylesheets with the wrong MIME type are blocked. It has one valid value and essentially no cost.
- **`Cross-Origin-Opener-Policy`**, **`Cross-Origin-Embedder-Policy`** and **`Cross-Origin-Resource-Policy`** control how your documents and resources interact with other origins at the process level. They are the subject of [[b3-cross-origin-isolation]].
- **Obsolete headers.** `X-XSS-Protection` controlled browser XSS filters that have been removed (Chrome 78 and later have none); where any filter remains, it could be abused, so omit the header or send `X-XSS-Protection: 0`. `Expect-CT` and `Public-Key-Pins` (HPKP) are deprecated; HPKP in particular could lock users out of a site permanently and was removed from browsers.
- **Information headers.** Removing `Server` versions and `X-Powered-By` does not fix anything, but avoids advertising exact software versions to scanners.

## Strict-Transport-Security (HSTS) {#b3-hsts}

**HTTP Strict Transport Security (HSTS)** is a response header that tells the browser: *for the next N seconds, only ever contact this host over HTTPS.* Once a browser has seen it, it rewrites any `http://` URL for that host to `https://` internally, before a single byte leaves the machine, and it refuses to let the user click through certificate errors for that host.

### The problem it solves

Without HSTS, a typical first request looks like this: the user types `bank.example`, the browser tries `http://bank.example`, and the server answers with a redirect to `https://`. That first HTTP request is unencrypted. An attacker on the same Wi-Fi can intercept it and, instead of passing on the redirect, act as a proxy that talks HTTPS to the bank and plain HTTP to the victim. The victim never reaches HTTPS and sees no warning, because no certificate is ever involved. This is **SSL stripping**. The same issue arises with old `http://` links and bookmarks, and with cookies lacking the `Secure` flag being sent over HTTP.

HSTS removes the HTTP request. After the first successful HTTPS visit, the browser upgrades by itself.

### The header

```text
Strict-Transport-Security: max-age=31536000; includeSubDomains; preload
```

- **`max-age`** — seconds the policy lasts, refreshed on every response that carries the header. `31536000` is one year. `max-age=0` deletes the policy, which is how you back out.
- **`includeSubDomains`** — applies the policy to every subdomain (`api.bank.example`, `old-intranet.bank.example`). This also protects against cookies being set or read over HTTP on a forgotten subdomain.
- **`preload`** — not part of the RFC 6797 standard; it signals consent to be included in the browser preload list (below).

The browser only accepts the header **over HTTPS** with a valid certificate. Sent over plain HTTP it is ignored — otherwise a network attacker could inject a policy for any site.

### The first-visit problem and the preload list

HSTS cannot protect the very first visit, or the first visit after the policy expires, because the browser has not yet seen the header. To close that gap, Chromium maintains the **HSTS preload list**, a list of domains compiled into Chrome, Firefox, Safari and Edge that are treated as HSTS from the first request. A site applies at hstspreload.org; the requirements include a valid certificate, redirecting HTTP to HTTPS on the same host, serving all subdomains over HTTPS, and sending the header on the base domain with `max-age` of at least one year, `includeSubDomains` and `preload`.

Some top-level domains are preloaded entirely — `.dev`, `.app` and several other Google-operated TLDs — so every site under them must use HTTPS.

### Rolling it out safely

HSTS is easy to get wrong in one direction: you cannot quickly undo it. If any subdomain still needs plain HTTP (an old printer interface, an internal tool), `includeSubDomains` will make it unreachable in every browser that has the policy until `max-age` expires. Preload is slower still: removal requests take weeks to months to ship in browser releases, and old browsers keep the entry.

A safe rollout ramps `max-age`:

1. Ensure every host and subdomain serves HTTPS and HTTP redirects to it.
2. Send `max-age=300` (five minutes), then a week, then a month, watching for breakage.
3. Add `includeSubDomains` once all subdomains are confirmed.
4. Move to one year, then add `preload` and submit only when you are sure.

### What HSTS does not do

It does not protect the content of an HTTPS connection or replace correct TLS configuration, and it does not help users of browsers that ignore it. It also does not stop an attacker who controls a *different* domain you link to over HTTP.

## Referrer-Policy {#b3-referrer-policy}

When a page loads a resource or the user follows a link, the browser normally tells the destination where the request came from in the **`Referer`** request header (the misspelling is historical; the policy header spells it correctly). **`Referrer-Policy`** is the response header, or attribute, that controls how much of the current page's URL is placed in that header.

### Why it matters

URLs often contain more than their authors realise: password-reset tokens (`/reset?token=…`), session or invite identifiers, search terms, user IDs, document names in internal tools. If such a page contains a link to another site, or loads an image, font or analytics script from one, the full URL can leak to that third party in `Referer`. That has caused real account takeovers via reset links.

### The values

| Policy | Same-origin request | Cross-origin, HTTPS → HTTPS | HTTPS → HTTP |
|---|---|---|---|
| `no-referrer` | none | none | none |
| `no-referrer-when-downgrade` | full URL | full URL | none |
| `origin` | origin only | origin only | origin only |
| `origin-when-cross-origin` | full URL | origin only | origin only |
| `same-origin` | full URL | none | none |
| `strict-origin` | origin only | origin only | none |
| `strict-origin-when-cross-origin` | full URL | origin only | none |
| `unsafe-url` | full URL | full URL | full URL |

"Full URL" here never includes the fragment or any `user:password@` part; browsers always strip those. "Origin only" means `https://shop.example/` with no path or query.

**The default.** Since around 2020–2021, Chrome (85), Firefox (87) and Safari default to `strict-origin-when-cross-origin` when a page sets no policy. That is a reasonable choice: your own analytics still see full paths for internal navigation, other sites see only your origin, and nothing goes to HTTP. Before that, the default was `no-referrer-when-downgrade`, which leaked full URLs to every HTTPS site. Setting the header explicitly removes any doubt about older browsers.

### Where to set it

- Site-wide header: `Referrer-Policy: strict-origin-when-cross-origin`.
- Per page with a meta tag: `<meta name="referrer" content="no-referrer">` — useful on password-reset pages.
- Per element: `<a href="…" referrerpolicy="no-referrer">`, `<img referrerpolicy="…">`, and `fetch(url, { referrerPolicy: 'no-referrer' })`.
- `rel="noreferrer"` on links also suppresses the header (and implies `noopener`).

You can also give a comma-separated fallback list, where the browser uses the last value it understands: `Referrer-Policy: no-referrer, strict-origin-when-cross-origin`.

### Trade-offs

Stricter policies can break things that depend on `Referer`: affiliate attribution, some analytics, and servers that check `Referer` as a CSRF signal ([[b3-csrf]]) or to prevent hot-linking. `no-referrer` everywhere is the most private but makes those checks impossible. Prefer `strict-origin-when-cross-origin` site-wide and `no-referrer` on pages whose URLs contain secrets — and better still, keep secrets out of URLs.

## Permissions-Policy {#b3-permissions-policy}

**`Permissions-Policy`** is a response header (and a matching iframe attribute) that declares which powerful browser features a page and the frames it embeds may use at all: camera, microphone, geolocation, fullscreen, payment, USB, autoplay and others. It replaced an earlier header called `Feature-Policy`, which used a different syntax.

It is different from the permission prompt users see. The **user permission** answers "does this person agree to share their camera with this site?". The **Permissions-Policy** answers "is this document even allowed to ask?". If the policy disallows a feature, the API fails or the request is denied without a prompt.

### Why you want it

- **Least privilege for your own pages.** If your site never uses the camera, declaring that means an XSS or a compromised third-party script on your page cannot prompt for it under your trusted domain.
- **Control over embeds.** Third-party iframes (adverts, widgets, maps) get only the features you explicitly delegate.
- **Disabling legacy or performance-sensitive features**, such as synchronous XMLHttpRequest or certain sensors, where a browser supports controlling them.

### Syntax

The header is a list of `feature=allowlist` entries, using HTTP structured-field syntax:

```text
Permissions-Policy: camera=(), microphone=(), geolocation=(self "https://maps.example"), fullscreen=*
```

- `()` — the empty list: nobody, including your own origin, may use the feature.
- `(self)` — only your own origin; frames from other origins are refused.
- `(self "https://maps.example")` — your origin and an iframe from that origin (if the iframe also requests it).
- `*` — any origin (still subject to the iframe's `allow` attribute).

Origins are quoted strings; `self` is a bare token. The older `Feature-Policy` syntax looked like `camera 'none'; geolocation 'self'` — do not mix the two.

### Delegating to an iframe

Cross-origin iframes get powerful features only when *both* the parent's policy allows that origin *and* the iframe element delegates it with the `allow` attribute:

```html
<!-- Parent sends: Permissions-Policy: geolocation=(self "https://maps.example") -->
<iframe src="https://maps.example/embed" allow="geolocation"></iframe>
<iframe src="https://ads.example/banner"></iframe>
```

The map frame may request location (and the user is then prompted); the ad frame may not. Most powerful features default to `self` for top-level pages, so an iframe without an `allow` entry cannot use them even when the parent sends no header at all.

You can check from script with `document.featurePolicy.allowsFeature('camera')` in Chromium, or simply observe that `navigator.mediaDevices.getUserMedia()` rejects with a `NotAllowedError` when the policy disallows it.

### Browser support

The `allow` attribute on iframes is supported by all major engines. Support for the `Permissions-Policy` *header* and for individual features is most complete in Chromium-based browsers; Firefox and Safari implement it partly and vary by feature. Check MDN's per-feature tables before relying on it, and treat it as least-privilege hardening.

## How it works internally

All of these headers are stored per response and applied by the browser at defined points. HSTS is stored per host in a browser database (alongside the compiled-in preload list) and consulted before the network request is made, which is why it can prevent the HTTP request entirely. `Referrer-Policy` is attached to the document (and can be overridden per request) and consulted by the Fetch algorithm when it computes the `Referer` for each outgoing request. `Permissions-Policy` is parsed when a document is created; the browser builds a policy for that document by combining the header with the inherited policy from the parent frame and the iframe's `allow` attribute, then every feature-gated API checks it before acting. `nosniff`, `X-Frame-Options` and CSP `frame-ancestors` are checked when a response is about to be used as a script, style or framed document.

## Worked example: auditing headers in code

A small audit function is handy in an integration test that hits your staging site and fails the build if a header disappears:

```js title="audit-headers.js"
// Checks a response's headers against a baseline. Header names are case-insensitive.
function auditHeaders(raw) {
  const h = new Headers(raw);
  const findings = [];
  const hsts = h.get('strict-transport-security') ?? '';
  const maxAge = Number(/max-age=(\d+)/i.exec(hsts)?.[1] ?? 0);
  if (maxAge < 15552000) findings.push('HSTS missing or max-age under 180 days');
  if (h.get('x-content-type-options') !== 'nosniff') findings.push('nosniff missing');
  if (!/frame-ancestors/.test(h.get('content-security-policy') ?? '') &&
      !h.has('x-frame-options')) findings.push('no framing protection');
  if (!h.has('referrer-policy')) findings.push('Referrer-Policy not set (browser default applies)');
  if (h.has('x-xss-protection') && h.get('x-xss-protection') !== '0') {
    findings.push('X-XSS-Protection is obsolete: remove it or send 0');
  }
  return findings.length ? findings : ['ok'];
}

console.log(auditHeaders({
  'Strict-Transport-Security': 'max-age=31536000; includeSubDomains',
  'X-Content-Type-Options': 'nosniff',
  'Content-Security-Policy': "default-src 'self'; frame-ancestors 'none'",
  'Referrer-Policy': 'strict-origin-when-cross-origin',
}));
console.log(auditHeaders({
  'Strict-Transport-Security': 'max-age=3600',
  'X-XSS-Protection': '1; mode=block',
}));
```

```output
[ 'ok' ]
[
  'HSTS missing or max-age under 180 days',
  'nosniff missing',
  'no framing protection',
  'Referrer-Policy not set (browser default applies)',
  'X-XSS-Protection is obsolete: remove it or send 0'
]
```

The `Headers` class (the same one `fetch` uses) normalises names, so `Strict-Transport-Security` and `strict-transport-security` are the same key. In a real test you would pass `response.headers` from a `fetch` to the staging URL. The second response shows the typical state of an unmaintained site: a short HSTS, missing basics, and an obsolete header copied from an old tutorial.

## In real systems

Teams set security headers in one place — a reverse proxy (nginx, a CDN edge rule), or middleware such as `helmet` for Express or Spring Security's header writers — so every route is covered, including error pages and static files. Static hosting and CDNs are the usual gap, because their default responses carry no headers. Observatory-style scanners grade a site's headers and are a quick check. HSTS preload is common for banks and large consumer sites; `Permissions-Policy` is most often used to switch off features globally and to sandbox advert iframes.

## Trade-offs and alternatives

Headers are cheap and broad, but they fail open in browsers that do not support them and can break things when too strict: HSTS can lock out HTTP-only subdomains for months, strict `Referrer-Policy` can break attribution and `Referer`-based checks, and an aggressive Permissions-Policy can disable an embedded payment or video widget. Roll out with short lifetimes and monitoring, and keep the fixes in code (no secrets in URLs, HTTPS everywhere) as the primary control.

## Common mistakes

- **Sending HSTS over HTTP** and assuming it works; browsers ignore it there.
- **Enabling `includeSubDomains` or `preload` before checking every subdomain**, then breaking internal HTTP-only tools for a year.
- **Putting secrets in URLs** and relying on Referrer-Policy to hide them; the URL still lands in history, logs and proxies.
- **Using `Feature-Policy` syntax in `Permissions-Policy`** (`camera 'none'`), which is not parsed as intended.
- **Leaving `X-XSS-Protection: 1; mode=block`** from old guides; it is obsolete.
- **Setting headers only on the HTML route**, leaving error pages, redirects and static files unprotected.

## Interview perspective

**"Which security headers would you set on a new web app, and why?"** CSP (XSS mitigation, `frame-ancestors`), HSTS (no HTTP downgrade), `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy` disabling unused features, `X-Frame-Options` for old browsers, and COOP/CORP where isolation matters. Explain each in one line and say they are a layer, not a fix.

**"How does HSTS prevent SSL stripping, and what is its weakness?"** The browser upgrades to HTTPS before sending, so no HTTP request exists to intercept. Weakness: first visit — solved by the preload list.

**"What does the browser send as Referer by default today?"** `strict-origin-when-cross-origin`: full URL same-origin, origin only cross-origin, nothing on HTTPS → HTTP.

```quiz
Q: A site sends `Strict-Transport-Security: max-age=31536000` only on its `http://` responses, which redirect to HTTPS. What protection do users get?
- [x] None, because browsers ignore HSTS received over plain HTTP
- [ ] Full protection after the first visit
- [ ] Protection for one year on all subdomains
> The policy must arrive over a valid HTTPS connection; otherwise a network attacker could
> inject or remove it. The site must send the header on its HTTPS responses. Subdomains would
> also need `includeSubDomains`.
```

```quiz
Q: With the default `strict-origin-when-cross-origin`, a page at `https://app.example/reset?token=abc` loads an image from `https://cdn.other.example`. What `Referer` does the CDN receive?
- [ ] `https://app.example/reset?token=abc`
- [x] `https://app.example/`
- [ ] No Referer header
> The request is cross-origin and HTTPS to HTTPS, so only the origin is sent: the token in the
> query string does not leak. A same-origin request would carry the full URL, and an HTTPS to
> HTTP request would carry none.
```

```quiz
Q: The parent sends `Permissions-Policy: camera=(self)`. An iframe from `https://meet.example` has `allow="camera"`. Can it use the camera?
- [ ] Yes, because the iframe's allow attribute grants it
- [x] No, because the parent's policy allows only its own origin
- [ ] Yes, if the user accepts the prompt
> Delegation needs both: the parent policy must include the frame's origin and the iframe
> must request it with `allow`. `(self)` excludes other origins, so the API is denied without
> a prompt. `camera=(self "https://meet.example")` would allow it.
```

## Practice

1. Run the audit function against the headers of a site you deploy (copy them from the Network panel). Fix one finding.
2. Write an HSTS rollout plan for a company with `www`, `api` and an internal HTTP-only `printer` subdomain.
3. Write a Permissions-Policy that disables camera, microphone and geolocation everywhere but allows fullscreen for an embedded `https://video.example` player, plus the iframe tag.

## Quick revision {#quick-revision}

- Security headers opt in to stricter browser behaviour; they fail open in old browsers → defence in depth.
- Baseline: CSP, HSTS, `X-Content-Type-Options: nosniff`, `X-Frame-Options`/`frame-ancestors`, `Referrer-Policy`, `Permissions-Policy`, COOP/CORP. Obsolete: `X-XSS-Protection` (send 0 or omit), HPKP, `Expect-CT`.
- HSTS: `max-age` (s), `includeSubDomains`, `preload`; only honoured over HTTPS; prevents SSL stripping by upgrading internally; no cert click-through. First visit unprotected → preload list (≥1 year, includeSubDomains, preload, HTTPS redirect). Ramp `max-age`; `max-age=0` removes; preload removal is slow.
- Referrer-Policy: default `strict-origin-when-cross-origin` (Chrome 85+, Firefox 87+, Safari): full same-origin, origin cross-origin, none on downgrade. `no-referrer` for secret-bearing pages. Fragments never sent. Set per header, meta, element or fetch.
- Permissions-Policy: `feature=()` none, `(self)`, `(self "https://x")`, `*`. Cross-origin iframes need parent allow-list **and** `allow="feature"`. Replaced `Feature-Policy`. Header support fullest in Chromium.

## Key takeaways {#key-takeaways}

- Security headers turn off permissive defaults the browser keeps for compatibility; they are cheap, broad and fail open.
- HSTS removes the plain-HTTP first hop that SSL stripping attacks, but cannot protect a first visit unless the domain is preloaded, and it is slow to undo.
- Referrer-Policy limits how much of your URLs reaches other sites; the modern default already sends only the origin cross-origin, but secrets should not be in URLs at all.
- Permissions-Policy enforces least privilege for powerful features, both for your own pages and for anything you embed.
- Set headers centrally so every response, including error pages and static files, carries them.
