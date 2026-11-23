---
summary: Cookies are how a stateless protocol remembers who you are — small values a server asks the browser to store and the browser sends back automatically. You will learn the full cookie lifecycle, what every Set-Cookie attribute controls, how the browser decides which cookies go with each request, and how to configure session cookies that resist theft and cross-site attacks.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how cookies add state to HTTP through the Set-Cookie and Cookie headers
  - Predict which cookies the browser attaches to a given request from their Domain, Path, Secure and SameSite attributes
  - Configure a session cookie with Secure, HttpOnly, SameSite and a cookie prefix, and justify each choice
  - Distinguish session and persistent cookies, first-party and third-party cookies, and know each browser's default handling
  - Debug cookies that are not stored or not sent, using DevTools and the browser's rejection reasons
---

## Introduction

HTTP is **stateless**: each request stands alone, and nothing in the protocol links your second request to your first. Yet when you log in to a shop and then open your basket, the server knows it is you. Something must carry "this is the same user" from one request to the next.

That something is usually a **cookie**: a small piece of named data that a server asks the browser to store, and that the browser then sends back automatically on later requests to the same site. The server sets it with a `Set-Cookie` response header; the browser returns it in a `Cookie` request header. The header mechanics are introduced in [[b3-cookie-headers]]; this lesson covers the whole model — what each attribute does, how the browser chooses which cookies to send, and how to make cookies secure.

Cookies have three classic jobs. **Session management**: keeping you logged in, holding a basket, tracking a multi-step form. **Personalisation**: remembering a language or theme. **Tracking**: recognising a browser across visits and across sites. The first job is why every web developer must understand cookies; the third is why browsers have spent the last decade restricting them.

Because the browser attaches cookies by itself, cookies are also a security boundary. A session cookie *is* the user's identity to the server — whoever presents it is logged in. So most of the attributes below exist to answer one question: under what conditions should the browser hand this identity over?

## Before you start

- **HTTP headers** — especially how `Set-Cookie` and `Cookie` are formatted. See [[b3-cookie-headers]].
- **Origins and sites** — "same-site" (same registrable domain, such as `example.com`) is broader than "same-origin". See [[b3-same-site-vs-same-origin]].
- **HTTPS** — `Secure` cookies depend on it. See [[b3-https-browser]].

## The intuition

A cookie is like a cloakroom ticket. When you hand in your coat, the attendant gives you a ticket with a number. You present the ticket to get the coat back; the attendant does not need to remember your face. A session cookie is that ticket: a random id that the server maps to "user 42, logged in, basket with three items".

The attributes are the rules printed on the ticket: valid until midnight (`Max-Age`), only at this cloakroom (`Domain`), only at the coat desk, not the bag desk (`Path`), only show it through a secure window (`Secure`), keep it in your inside pocket where pickpockets — malicious scripts — cannot reach (`HttpOnly`), and do not present it when a stranger sends you to the desk (`SameSite`).

The analogy breaks in one dangerous way: you choose when to hand over a real ticket, but the browser hands over cookies automatically, even on requests that another site triggered. That is the root of cross-site request forgery.

## The cookie lifecycle

1. The server sends `Set-Cookie: sid=a3fWa9; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=3600`.
2. The browser parses it, applies its rules (is this site allowed to set this cookie? is the connection secure enough?) and stores it in its **cookie jar** with the name, value, domain, path, expiry and flags.
3. On every later request — navigation, image, script, `fetch` — the browser finds the stored cookies that match the request's URL and context and sends them as `Cookie: sid=a3fWa9`.
4. The cookie is replaced when the server sets the same name with the same domain and path, and removed when it expires, when the server expires it, or when the user clears it.

```mermaid title="A login session with cookies"
sequenceDiagram
  participant B as Browser
  participant S as shop.example
  B->>S: POST /login (username, password)
  S-->>B: 303 See Other, Set-Cookie sid=a3f; HttpOnly; Secure
  B->>S: GET /account, Cookie sid=a3f
  S-->>B: 200 OK (page for user 42)
  B->>S: POST /logout, Cookie sid=a3f
  S-->>B: 303, Set-Cookie sid=; Max-Age=0
```

The cookie's **identity** in the jar is the triple of name, domain and path. Two cookies called `sid` with different paths are two separate cookies, and both may be sent. Deleting a cookie only works if the deleting `Set-Cookie` repeats the same domain and path.

The value is usually an opaque, random **session id**, with the session data on the server. The alternative is storing data in the cookie itself, typically a signed token such as a JWT. That avoids a server-side lookup but makes the cookie larger and hard to revoke before it expires.

## Lifetime: session and persistent cookies

A cookie without `Expires` or `Max-Age` is a **session cookie**: it is deleted when the browser session ends. "Session" here means the browser's session, not your login — and browsers that restore tabs on restart often restore session cookies too, so do not rely on them for security-critical expiry.

A cookie with either attribute is a **persistent cookie**:

- `Max-Age=3600` — lifetime in seconds from now. `Max-Age=0` (or negative) deletes the cookie immediately.
- `Expires=Wed, 21 Oct 2026 07:28:00 GMT` — an absolute date in the client's clock, so a wrong system clock skews it.

If both are present, `Max-Age` wins. Prefer `Max-Age`. Browsers also cap lifetimes: Chrome limits new cookies to **400 days**, and Safari's tracking prevention caps cookies set by script (`document.cookie`) to 7 days, or 24 hours in some tracking situations.

The server's own session should expire too. A cookie lifetime only limits how long the *browser* keeps the id; the server must invalidate stale sessions independently.

## Scope: Domain and Path

These two attributes decide **which URLs** receive the cookie.

**`Domain`**. If `Set-Cookie` has no `Domain` attribute, the cookie is **host-only**: sent only to exactly the host that set it. If the server sets `Domain=shop.example`, the cookie is sent to `shop.example` *and all its subdomains* — `api.shop.example`, `www.shop.example`. Counter-intuitively, **adding `Domain` widens the scope**, never narrows it. A site may only set `Domain` to its own host or a parent domain that is not a **public suffix**: `api.shop.example` can set `Domain=shop.example`, but nobody can set `Domain=example` or `Domain=co.uk`, because the browser's Public Suffix List marks those as shared by unrelated owners.

**`Path`**. The cookie is sent only for request paths at or below `Path`. `Path=/cart` matches `/cart` and `/cart/items` but not `/cartoon`, because the match is on whole path segments. Without `Path`, the default is the directory of the URL that set the cookie, which surprises people when a cookie set at `/account/login` is not sent to `/`. Set `Path=/` explicitly. Note that `Path` is not a security boundary: any page on the same origin can read cookies for other paths, for instance by opening an iframe to that path.

The following program implements the matching rules for these attributes and `Secure`. It is a simplified model of the browser's algorithm (it leaves out `SameSite`, expiry and partitioning):

```js title="cookie-matching.mjs"
// A simplified version of the browser's "should this cookie be sent?" check.
function domainMatches(host, cookie) {
  if (cookie.hostOnly) return host === cookie.domain;
  return host === cookie.domain || host.endsWith('.' + cookie.domain);
}

function pathMatches(path, cookiePath) {
  if (path === cookiePath) return true;
  if (!path.startsWith(cookiePath)) return false;
  return cookiePath.endsWith('/') || path[cookiePath.length] === '/';
}

function cookieHeaderFor(url, jar) {
  const u = new URL(url);
  return jar
    .filter((c) => domainMatches(u.hostname, c))
    .filter((c) => pathMatches(u.pathname, c.path))
    .filter((c) => !c.secure || u.protocol === 'https:')
    .sort((a, b) => b.path.length - a.path.length) // longer paths first, as RFC 6265 asks
    .map((c) => `${c.name}=${c.value}`)
    .join('; ');
}

const jar = [
  { name: 'sid', value: 'a3f', domain: 'shop.example', hostOnly: true, path: '/', secure: true },
  { name: 'lang', value: 'en', domain: 'shop.example', hostOnly: false, path: '/', secure: false },
  { name: 'cart', value: '7', domain: 'shop.example', hostOnly: true, path: '/cart', secure: true },
];

for (const url of [
  'https://shop.example/cart/items',
  'https://shop.example/cartoon',
  'http://shop.example/',
  'https://api.shop.example/v1',
]) {
  console.log(url.padEnd(34), '->', JSON.stringify(cookieHeaderFor(url, jar)));
}
```

```output
https://shop.example/cart/items    -> "cart=7; sid=a3f; lang=en"
https://shop.example/cartoon       -> "sid=a3f; lang=en"
http://shop.example/               -> "lang=en"
https://api.shop.example/v1        -> "lang=en"
```

Walk through each line. The first request matches all three cookies, and `cart` comes first because cookies with longer paths are listed first. `/cartoon` does not match `Path=/cart`, because the character after `/cart` is `o`, not `/`. Over plain `http://`, the two `Secure` cookies are withheld. And `api.shop.example` receives only `lang`, the one cookie set with a `Domain` attribute; the host-only `sid` stays with `shop.example`. That last result is usually what you want for a session cookie: a compromised or careless subdomain never sees it.

## Security attributes

### Secure

`Secure` means the cookie is sent only over HTTPS (and over `http://localhost`, which browsers treat as secure). Without it, a session cookie set on an HTTPS site would still be sent if the user ever followed an `http://` link to the site, where anyone on the network could read it. Browsers also refuse to let an `http://` page **set** a cookie with `Secure`, or overwrite an existing `Secure` cookie. Every cookie on an HTTPS site should be `Secure`. See [[b3-cookie-secure]].

### HttpOnly

`HttpOnly` hides the cookie from JavaScript: it does not appear in `document.cookie` and cannot be read or written by script. It is still sent with requests. The purpose is to limit **cross-site scripting** (XSS) ([[b3-xss]]): if an attacker manages to run script on your page, they cannot simply read the session id and use it from their own machine. They can still make requests *from* the victim's page while it is open — `HttpOnly` reduces the damage of XSS rather than preventing it. Session and authentication cookies should always be `HttpOnly`; a cookie that client code genuinely needs to read (a UI preference, a CSRF double-submit token) cannot be. See [[b3-cookie-httponly]].

### SameSite

`SameSite` controls whether a cookie is sent on **cross-site** requests — requests to your site that were triggered by a page on a different site. "Site" means scheme plus registrable domain, so `https://app.shop.example` and `https://shop.example` are same-site, while `https://evil.example` is cross-site.

| Value | Sent on same-site requests | Sent on cross-site requests |
|---|---|---|
| `Strict` | Yes | Never |
| `Lax` | Yes | Only top-level navigations with a safe method (`GET`), such as following a link |
| `None` | Yes | Always — requires `Secure` |

`Lax` is the practical default for session cookies. Following a link from an email or search result to your site keeps the user logged in, but a cross-site form `POST`, an `<img>` or a `fetch` from another site goes without the cookie. That blocks the classic **CSRF** attack, in which a malicious page silently submits a form to your site and the browser attaches the victim's session cookie ([[b3-csrf]], [[b3-csrf-samesite-defense]]).

`Strict` withholds the cookie even when the user follows a link from another site, so they arrive looking logged out. It suits high-value actions — some banks use a second `Strict` cookie for them alongside a `Lax` session cookie.

`None` is for cookies that must work in cross-site contexts: an embedded widget, a payment iframe, single sign-on across domains. It must be combined with `Secure`, or the browser rejects the cookie.

When `SameSite` is omitted, **Chrome and Edge treat the cookie as `Lax`** (since 2020), with a temporary exception that allows a top-level cross-site `POST` within two minutes of the cookie being set, to keep some single-sign-on flows working. Firefox and Safari do not apply Lax-by-default in the same way, relying instead on their tracking protections. Because defaults differ, always set `SameSite` explicitly. See [[b3-cookie-samesite]].

> [!IMPORTANT] SameSite is not a complete CSRF defence
> "Same-site" includes every subdomain of your registrable domain, so a vulnerable `blog.shop.example` can forge requests to `shop.example` with `Lax` cookies attached. `GET` endpoints with side effects are also exposed by `Lax`. Combine `SameSite` with CSRF tokens or an `Origin` / `Sec-Fetch-Site` check for state-changing requests.

### Cookie prefixes

A cookie's name can carry a promise that the browser enforces. **`__Secure-`** cookies are accepted only if set with `Secure` from an HTTPS page. **`__Host-`** cookies must also have `Path=/` and **no** `Domain` attribute, which makes them host-only and locked to one origin. This blocks a subtle attack where a compromised subdomain, or an attacker on plain HTTP, plants a cookie with the same name that shadows yours. The strongest session cookie on the web looks like this:

```http
Set-Cookie: __Host-sid=8f1c9e2b7d; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=86400
```

## Size and count limits

Cookies are sent on **every matching request**, including every image and script, so their size is a performance cost as well as a storage limit. Browsers follow RFC 6265's minimums and more: a name plus value of up to **4096 bytes** per cookie, and at least 50 cookies per domain (Chrome allows 180). Servers and proxies also cap total header size, often around 8–16 KB, and answer larger requests with `431 Request Header Fields Too Large` or `400`. Ten kilobytes of cookies on a page with a hundred subresources means a megabyte of upload. Keep cookies small, scope them with `Path` and host-only domains, and serve static assets from a cookieless domain when cookies are large. See [[b3-cookie-size-limits]].

## First-party and third-party cookies

A cookie is **first-party** when it belongs to the site in the address bar and **third-party** when it belongs to a different site whose resource is embedded in the page — an ad iframe, an analytics script's requests, a social "like" button. Because the same third-party cookie is sent from every site embedding that resource, it lets the third party recognise one browser across the web. That is cross-site tracking.

Browsers restrict this differently. **Safari** blocks third-party cookies by default (since 2020). **Firefox** partitions them by default with Total Cookie Protection (since 2022): an embedded `tracker.example` gets a separate cookie jar on each top-level site, so it cannot link visits. **Chrome** planned to remove third-party cookies, then in 2025 abandoned that plan; it still allows them by default and lets users block them. Code that depends on third-party cookies therefore works in some browsers and not others, and new designs should avoid them. See [[b3-third-party-cookies]] and [[b3-cookie-deprecation]].

For legitimate embedded use, **CHIPS** (Cookies Having Independent Partitioned State) lets a third party opt in to a partitioned cookie with the `Partitioned` attribute — a chat widget's cookie on `site-a.example` stays separate from the same widget on `site-b.example`:

```http
Set-Cookie: __Host-widget=1; Secure; Path=/; SameSite=None; Partitioned
```

Chrome supports `Partitioned` since version 114, and Firefox's partitioning applies to it as well.

## Cookies and JavaScript

Pages can read and write non-`HttpOnly` cookies through `document.cookie` ([[b3-document-cookie]]) and, in Chromium browsers, through the asynchronous Cookie Store API ([[b3-cookie-storage-api]]). Both go through the same jar and the same rules: script cannot set `HttpOnly`, cannot set `Secure` cookies from an insecure page, and sees only name–value pairs, never attributes. For data that the server does not need on every request, Web Storage or IndexedDB is usually a better fit ([[b3-storage-comparison]]).

With `fetch`, the `credentials` option decides whether cookies are sent and stored: `'same-origin'` (the default) for the page's own origin only, `'include'` for cross-origin requests as well (which also needs `Access-Control-Allow-Credentials: true` and a specific, non-wildcard `Access-Control-Allow-Origin` on the server), and `'omit'` never ([[b3-fetch-credentials]], [[b3-cors-credentials]]).

## Debugging cookies

When a cookie "does not work", there are two separate questions: was it **stored**, and is it **sent**?

In Chrome DevTools, the Network panel's **Cookies** tab for a request shows the cookies sent and the `Set-Cookie` headers received, and marks rejected ones with a reason, such as "this Set-Cookie had the Secure attribute but was not received over a secure connection" or "SameSite=None without Secure". The **Application → Cookies** view lists what is stored, with every attribute. Typical causes:

- Set over `http://` with `Secure`, or `SameSite=None` without `Secure` — rejected at storage.
- A `Domain` attribute the host is not allowed to set — rejected.
- A missing `Path=/`, so the cookie is stored under `/account` only — stored but not sent elsewhere.
- A cross-site `fetch` with the default `credentials`, or a `SameSite=Lax` cookie on a cross-site `POST` — stored but not sent.
- Third-party context in a browser that blocks third-party cookies — blocked silently.

## Common mistakes

**Session cookie readable by script.** Without `HttpOnly`, one XSS bug leaks every user's session. Make authentication cookies `HttpOnly`.

**Setting `Domain` "to be safe".** It widens the cookie to all subdomains. Omit `Domain` (or use `__Host-`) unless subdomains need the cookie.

**Deleting with mismatched attributes.** `Set-Cookie: sid=; Max-Age=0` without the original `Path` or `Domain` creates or expires a *different* cookie, and the real one survives.

**Relying on default `SameSite`.** Defaults differ by browser. Set it explicitly.

**Storing large or sensitive data in cookies.** Cookies travel on every request and are visible in the browser. Store an id; keep data on the server.

## Interview perspective

"How do cookies make HTTP stateful?" — describe the `Set-Cookie`/`Cookie` loop, session ids versus tokens in cookies, and that the server must still validate and expire sessions.

"What attributes would you put on a session cookie, and why?" — `__Host-` prefix, `Secure`, `HttpOnly`, `SameSite=Lax`, `Path=/`, a bounded `Max-Age`, and no `Domain`. Tie each to the attack it prevents: network sniffing, XSS theft, CSRF, subdomain shadowing.

"Cookies versus localStorage for auth tokens?" — cookies are sent automatically (CSRF risk, mitigated by `SameSite` and tokens) but can be `HttpOnly` (resist XSS theft); `localStorage` is never sent automatically (no CSRF) but is readable by any script (XSS theft). Most security guidance prefers `HttpOnly` cookies with CSRF protection ([[b3-interview-cookies-vs-storage]]).

"What is SameSite and what does Lax allow?" — explain cross-site versus same-site, and that `Lax` permits top-level `GET` navigations only.

```quiz
Q: `https://shop.example` sets `Set-Cookie: sid=a3f; Path=/; Secure; HttpOnly` with no `Domain` attribute. Is the cookie sent on a request to `https://api.shop.example/v1`?
- [ ] Yes, cookies are always shared with subdomains
- [x] No, without `Domain` the cookie is host-only and goes only to `shop.example`
- [ ] Only if `api.shop.example` is same-origin with `shop.example`
- [ ] Only if the request is made with `fetch` and `credentials: 'include'`
> Omitting `Domain` makes a cookie host-only. Adding `Domain=shop.example` would widen it to every subdomain. The two hosts are different origins anyway, and `credentials` controls whether matching cookies are attached, not which hosts match.
```

```quiz
Q: A user on `https://evil.example` loads a page that auto-submits a hidden `<form method="post" action="https://bank.example/transfer">`. The bank's session cookie is `SameSite=Lax`. What happens?
- [ ] The cookie is sent because the user is logged in
- [x] The cookie is not sent, because a cross-site `POST` is not a safe top-level navigation
- [ ] The browser blocks the form submission entirely
- [ ] The cookie is sent only if it is `HttpOnly`
> `Lax` sends cookies cross-site only on top-level navigations using safe methods such as `GET`. This `POST` arrives without the session cookie, so the bank sees an unauthenticated request. The form submission itself is allowed. `HttpOnly` concerns script access, not cross-site sending. (Chrome's two-minute exception applies only to cookies with no `SameSite` attribute.)
```

```quiz
Q: Which `Set-Cookie` header will a browser reject?
- [ ] `Set-Cookie: theme=dark; Path=/`
- [ ] `Set-Cookie: __Host-sid=1; Path=/; Secure; HttpOnly`
- [x] `Set-Cookie: widget=1; SameSite=None`
- [ ] `Set-Cookie: lang=en; Max-Age=0`
> `SameSite=None` requires `Secure`; modern browsers reject the cookie without it. The `__Host-` cookie satisfies its prefix rules (Secure, Path=/, no Domain). `theme` is an ordinary cookie, and `Max-Age=0` is a valid way to delete `lang`.
```

## Practice

1. Log in to a site you use and inspect its cookies in DevTools. For each, note the attributes and guess its purpose. Which ones are session cookies, and are they `HttpOnly`, `Secure` and `SameSite`?
2. Extend the matching program to support `SameSite`, given whether the request is cross-site, top-level and which method it uses.
3. Write the `Set-Cookie` headers for: a login session; a language preference readable by client script; and a cookie for a payment iframe embedded on merchant sites.
4. A cookie set by `/account/login` is not sent to `/`. Explain why and fix it.

## Quick revision {#quick-revision}

- HTTP is stateless; cookies add state via `Set-Cookie` (response) and `Cookie` (request). The browser attaches matching cookies automatically.
- Cookie identity is name + domain + path; delete with the same domain and path plus `Max-Age=0`.
- No `Expires`/`Max-Age` = session cookie; `Max-Age` beats `Expires`; Chrome caps lifetimes at 400 days.
- No `Domain` = host-only. `Domain=x` includes all subdomains of `x` and cannot be a public suffix.
- `Path` matches whole segments; default is the setting URL's directory — set `Path=/`. Not a security boundary.
- `Secure`: HTTPS only. `HttpOnly`: invisible to `document.cookie`, limits XSS theft.
- `SameSite`: `Strict` never cross-site; `Lax` cross-site only on top-level safe navigations; `None` always, needs `Secure`. Chrome defaults to `Lax`; set it explicitly.
- `__Secure-` requires `Secure`; `__Host-` requires `Secure`, `Path=/`, no `Domain`.
- ~4096 bytes per cookie; cookies cost bandwidth on every request; huge headers get `431`.
- Third-party cookies: blocked in Safari, partitioned in Firefox, still allowed by default in Chrome. `Partitioned` (CHIPS) opts in to per-top-level-site jars.
- `fetch` sends cookies per `credentials`; cross-origin `include` needs `Access-Control-Allow-Credentials`.

## Key takeaways {#key-takeaways}

- A session cookie is the user's identity to the server, and the browser hands it over automatically, so every attribute is a rule about when that hand-over is safe.
- `Domain` and `Path` decide which URLs get a cookie; omitting `Domain` is the narrower, safer choice.
- `Secure`, `HttpOnly`, `SameSite` and the `__Host-` prefix each block a specific attack: sniffing, script theft, cross-site forgery and subdomain shadowing.
- Browser defaults for `SameSite` and third-party cookies differ, so set attributes explicitly and test in more than one browser.
