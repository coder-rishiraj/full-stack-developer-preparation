---
summary: Cross-site request forgery (CSRF) tricks a logged-in user's browser into sending a state-changing request to your site, with the user's cookies attached. You will learn why browsers make this possible, which requests are at risk, and how the main defences work — synchronizer tokens, SameSite cookies, the double-submit cookie pattern, and Origin and Fetch Metadata checks.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how ambient cookie authentication lets another site forge requests, and why the attacker never sees the response
  - Decide whether a given endpoint is CSRF-prone based on its method, content type and authentication
  - Implement and verify session-bound CSRF tokens, including timing-safe comparison
  - Explain what SameSite=Strict, Lax and None do for CSRF, including the same-site versus same-origin gap
  - Compare the double-submit cookie pattern with synchronizer tokens and identify the cookie-tossing weakness of the naive version
---

## Introduction

You are logged in to your bank in one tab. In another tab you open a page that, unknown to you, contains this:

```html
<form action="https://bank.example/transfer" method="POST" id="f">
  <input type="hidden" name="to" value="attacker">
  <input type="hidden" name="amount" value="1000">
</form>
<script>document.getElementById('f').submit();</script>
```

The form posts to the bank. Your browser, following its normal rules, attaches the bank's session cookie because the request is going to `bank.example`. The bank sees a valid session and a well-formed transfer request, and performs it. You never clicked anything on the bank's site.

That is **cross-site request forgery (CSRF)**: an attack in which a malicious site causes a victim's browser to send an authenticated request to a target site, performing an action the victim did not intend. "Forgery" because the request appears to come from the user; "cross-site" because it originates on another site.

CSRF is an attack on **authorisation by ambient credentials**. It does not steal anything and the attacker never reads the response — the Same-Origin Policy still hides it. It does not need to: the damage is the *side effect* of the request (money moved, email changed, admin added).

## Before you start

- [[b3-browser-security]] — the read/send asymmetry of the Same-Origin Policy.
- [[b3-cookies]] and [[b3-cookie-samesite]] — how cookies are attached to requests and what the `SameSite` attribute means.
- [[b3-same-site-vs-same-origin]] — "site" (scheme + registrable domain) versus "origin".
- [[b3-cors-simple-requests]] and [[b3-cors-preflight]] — which cross-origin requests the browser sends without asking first.

## The intuition

Picture a company where the mail room processes any form that arrives in an envelope with a valid employee badge clipped to it. Employees' badges are clipped on automatically by the postal service whenever a letter is addressed to the company. An outsider writes "Pay invoice #42 to Mallory", hands it to an employee to post, and the postal service clips on the employee's badge. The mail room sees a badge and pays.

The fix is for the mail room to require something the outsider cannot get: a code printed only on forms handed out inside the building (a **CSRF token**), or to look at the postmark and reject letters posted from outside (an **Origin check**), or for the postal service to stop clipping badges on letters that came from elsewhere (**SameSite cookies**).

## When is a request vulnerable?

A request is CSRF-prone when all of these hold:

1. **It changes state** — transfer, update, delete, purchase, log in. (Reads are protected by the Same-Origin Policy, because the attacker cannot see the response.)
2. **The browser authenticates it automatically** — cookies, HTTP Basic auth, client TLS certificates, or IP-based trust on an intranet. An API that requires an `Authorization: Bearer …` header set by your JavaScript is not CSRF-prone, because another site cannot make the browser add that header.
3. **The attacker can produce a request the server accepts** — they know or can guess every parameter, and the browser will send it cross-site without a preflight.

Point 3 is where the request's shape matters. A cross-site page can make the browser send, with no permission check:

- `GET` via `<img src>`, `<link>`, links, or `fetch` in `no-cors` mode;
- `POST` with content type `application/x-www-form-urlencoded`, `multipart/form-data` or `text/plain` via an auto-submitted form or `fetch`.

Anything else — `PUT`, `DELETE`, `POST` with `application/json`, any custom header — triggers a [[b3-cors-preflight|CORS preflight]], and unless your server approves the attacker's origin, the real request is never sent. That is why the **custom-header defence** (require `X-Requested-With` or any custom header on state-changing requests) works for APIs called only by your own JavaScript. But beware of servers that parse a JSON body regardless of `Content-Type`: an attacker can send JSON-looking text as `text/plain` from a form and skip the preflight. Reject unexpected content types.

Two more notes. **State-changing GETs** (`GET /logout`, `GET /delete?id=5`) are trivially forgeable with an `<img>` tag, and `SameSite=Lax` still sends cookies on top-level GET navigations — so never change state on `GET`. And **login CSRF** forges a request to your *login* endpoint with the attacker's credentials, silently logging the victim into the attacker's account; whatever they then enter (a card, search history) is saved where the attacker can read it. Login forms need CSRF protection too, even though there is no session yet.

```mermaid title="A forged request"
sequenceDiagram
  participant U as Victim browser
  participant E as evil.example
  participant B as bank.example
  U->>B: Log in (sets session cookie)
  U->>E: Visit attacker page
  E-->>U: Page with auto-submitting form
  U->>B: POST /transfer (cookie attached automatically)
  B-->>U: 200 OK - transfer done (attacker cannot read it, does not need to)
```

## CSRF Tokens {#b3-csrf-tokens}

A **CSRF token** (or anti-forgery token, synchronizer token) is an unpredictable value the server gives to its own pages and requires back on every state-changing request. The attacker's page can make the browser *send* a request, but it cannot *read* your pages (Same-Origin Policy), so it cannot learn the token and cannot include it. A request without the right token is rejected.

### The synchronizer token pattern

The classic design:

1. When a session is created, the server generates a random token (at least 128 bits from a cryptographically secure generator) and stores it in the session.
2. Every HTML form includes it as a hidden field: `<input type="hidden" name="_csrf" value="…">`. Single-page apps receive it in the page or from an endpoint and send it in a header such as `X-CSRF-Token`.
3. On every unsafe request (`POST`, `PUT`, `PATCH`, `DELETE`), the server compares the submitted token with the session's, and rejects with `403` if missing or different.

Why the token goes in the **body or a header and not a cookie**: anything in a cookie is attached automatically, which is exactly the property we are trying to escape. The token proves the request was built by a page that could read your site's content.

### Stateless, session-bound tokens

Storing a token per session is simple, but some services prefer not to keep server state. Then the token can be an **HMAC** — a keyed hash only the server can compute — of the session identifier plus a random nonce. The server recomputes it on each request. The token is tied to one session, so a token an attacker obtains for their own account is useless against a victim.

```js title="csrf-token.js"
const { randomBytes, createHmac, timingSafeEqual } = require('node:crypto');

const SECRET = 'server-side-secret-from-config'; // never sent to the browser

// Token bound to the session: HMAC(secret, sessionId + random nonce).
function issueToken(sessionId) {
  const nonce = randomBytes(16).toString('base64url');
  const mac = createHmac('sha256', SECRET)
    .update(`${sessionId}!${nonce}`)
    .digest('base64url');
  return `${nonce}.${mac}`;
}

function verifyToken(sessionId, token) {
  const [nonce, mac] = String(token).split('.');
  if (!nonce || !mac) return false;
  const expected = createHmac('sha256', SECRET)
    .update(`${sessionId}!${nonce}`)
    .digest();
  const given = Buffer.from(mac, 'base64url');
  // Length check first: timingSafeEqual throws on different lengths.
  return given.length === expected.length && timingSafeEqual(given, expected);
}

const token = issueToken('session-alice');
console.log('token looks like:', token.length, 'chars');
console.log('alice, own token:   ', verifyToken('session-alice', token));
console.log('mallory, same token:', verifyToken('session-mallory', token));
console.log('alice, missing:     ', verifyToken('session-alice', undefined));
console.log('alice, tampered:    ', verifyToken('session-alice', token.replace('.', '.x')));
```

```output
token looks like: 66 chars
alice, own token:    true
mallory, same token: false
alice, missing:      false
alice, tampered:     false
```

Walk through it. `issueToken` creates 16 random bytes (22 characters in base64url), then a 32-byte SHA-256 HMAC (43 characters) over the session id and nonce, giving `22 + 1 + 43 = 66` characters. `verifyToken` recomputes the HMAC for the *current* session; the same token presented with Mallory's session fails, because the session id is part of the hashed input. `timingSafeEqual` compares in constant time so that response timing does not reveal how many leading bytes were right. The `!` separator stops ambiguity between session ids and nonces that could otherwise be concatenated to the same string.

### Rules that keep tokens effective

- **Never put tokens in URLs.** URLs leak through logs, browser history and the `Referer` header ([[b3-referrer-policy]]).
- **Check on every unsafe method**, and keep `GET` free of side effects so it does not need one.
- **Per-session tokens are usually enough.** Per-request tokens add little security and break the back button and multiple tabs.
- **Rotate on login** so a token issued before authentication (possibly to an attacker-planted session) is not reused after.
- **XSS defeats tokens.** Script running on your origin can read the token from the page and send it. CSRF defences assume you have no XSS ([[b3-xss]]).

Most server frameworks implement this for you — Django's `{% csrf_token %}`, Rails' `protect_from_forgery`, Spring Security's CSRF filter, ASP.NET antiforgery — and the main failure in practice is disabling the check for "API" routes that are still cookie-authenticated.

## SameSite Cookie Defense {#b3-csrf-samesite-defense}

The **`SameSite` cookie attribute** tells the browser whether to attach a cookie to requests initiated from *another site*. Since CSRF depends on cross-site requests carrying cookies, restricting that is a direct, browser-enforced defence.

The three values:

| Value | Cookie sent on cross-site requests? | Effect on CSRF |
|---|---|---|
| `Strict` | Never — not even when the user clicks a link from another site | Blocks all cross-site forgery; users arriving from a link appear logged out on the first page |
| `Lax` | Only on **top-level navigations** with a **safe method** (`GET`, `HEAD`), e.g. clicking a link | Blocks forged `POST` forms, `fetch`, images and iframes; still sends on cross-site link clicks |
| `None` | Always (must also be `Secure`) | No protection; needed for genuine cross-site use such as embedded widgets |

**Default behaviour depends on the browser.** Chrome made cookies without a `SameSite` attribute behave as `Lax` by default from Chrome 80 (2020), with a temporary exception ("Lax-allowing-unsafe") that lets a cookie younger than two minutes be sent on a top-level cross-site `POST`, so that single-sign-on flows kept working. Firefox and Safari did not adopt Lax-by-default for unattributed cookies (Firefox experimented with it and reverted). So **set `SameSite` explicitly**; do not rely on the default.

**Why `Lax` is the common choice.** It stops the classic auto-submitted POST form, cross-site `fetch` with credentials, and image/iframe tricks, while keeping the experience users expect: clicking a link to your site from an email lands them logged in. `Strict` is safer for highly sensitive cookies; a pattern some banks use is a `Strict` cookie for sensitive actions and a separate `Lax` cookie for "is logged in" display.

**Why `SameSite` alone is not enough:**

- **Site is not origin.** `SameSite` compares *sites* (scheme + registrable domain). A request from `https://forum.example.com` to `https://bank.example.com` is **same-site**, so `Strict` cookies are sent. Any XSS or takeover of a sibling subdomain — including abandoned DNS records pointing to deprovisioned hosts — can mount CSRF. (Browsers compare the scheme too since "schemeful same-site", so `http://` to `https://` is cross-site in Chromium.)
- **`Lax` allows top-level `GET`.** If any `GET` endpoint changes state, a link or `window.open` forges it.
- **Method override.** Frameworks that accept `POST` disguised as `GET` with a `_method` parameter, or the reverse, can turn a "safe" navigation into a write.
- **Browser coverage.** Very old browsers ignore the attribute, and defaults differ as described.
- **Client-side gadgets.** If a page on your site performs a request based on URL parameters when loaded, a cross-site *navigation* to that page (allowed under `Lax`) causes a same-site request from your own page.

So OWASP's guidance treats `SameSite` as **defence in depth**: set `SameSite=Lax` (or `Strict`) on session cookies, *and* keep a primary defence — tokens or origin verification.

### Origin and Fetch Metadata checks

A lightweight primary defence that pairs well with `SameSite` is checking who sent the request:

- The **`Origin` header** is sent by browsers on cross-origin requests and on all `POST`s. Reject unsafe requests whose `Origin` is not your own. If it is absent on an unsafe request, fall back to `Referer` or to a token.
- **Fetch Metadata** headers, sent by all current major browsers, tell the server how the request was made. `Sec-Fetch-Site` is `same-origin`, `same-site`, `cross-site` or `none` (user typed the URL). A simple **resource isolation policy** rejects unsafe requests with `Sec-Fetch-Site: cross-site` (and, if you are strict, `same-site`), and allows `none` and `same-origin`. The browser sets these headers and page script cannot override them.

```js title="fetch-metadata.js (fragment — Express-style middleware)"
app.use((req, res, next) => {
  const site = req.get('Sec-Fetch-Site');
  const unsafe = !['GET', 'HEAD', 'OPTIONS'].includes(req.method);
  // Old browsers send no header; let tokens handle them.
  if (unsafe && site && site !== 'same-origin' && site !== 'none') {
    return res.status(403).send('Cross-site request blocked');
  }
  next();
});
```

## Double-Submit Cookie Pattern {#b3-csrf-double-submit}

The **double-submit cookie pattern** is a stateless way to use CSRF tokens. The server sets a random token in a cookie *that JavaScript can read* (not `HttpOnly`), and the client copies that value into a request header or form field. The server accepts the request only if the cookie value and the submitted value match. It needs no server-side storage, which is why it became popular with stateless APIs and frameworks such as Angular (whose `HttpClient` reads an `XSRF-TOKEN` cookie and sends `X-XSRF-TOKEN`).

**Why it works.** An attacker's page can make the browser *send* your cookie, but cannot *read* it (cookies of another site are not visible to script), so it cannot put the matching value in the header or body. The browser supplies one copy; only same-origin script could supply the other.

```js title="client.js (fragment — page on the app's own origin)"
// Read the token cookie the server set, and echo it in a header.
const token = document.cookie
  .split('; ')
  .find((c) => c.startsWith('csrf='))
  ?.split('=')[1];

await fetch('/api/settings', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': token },
  body: JSON.stringify({ theme: 'dark' }),
});
```

### The weakness of the naive version: cookie tossing

The naive pattern trusts that only your server can set the `csrf` cookie. That is not true. A page on any **subdomain** of your site (`https://blog.example.com`), or a network attacker injecting a response over plain HTTP, can set a cookie with `Domain=example.com` that the browser will send to `app.example.com` too. This is **cookie tossing** or cookie injection. The attacker sets `csrf=attackervalue` in the victim's browser, then submits a forged form with field `csrf=attackervalue`. Cookie and field match; the naive server accepts.

There are two well-established fixes, ideally used together:

1. **Signed (HMAC) double submit.** Make the cookie value an HMAC bound to the user's session, exactly like the `issueToken` function in the tokens section. The server checks both that the two copies match *and* that the HMAC is valid for the current session. An attacker can toss a cookie but cannot forge a valid HMAC for the victim's session. OWASP recommends this signed variant over the naive one.
2. **The `__Host-` cookie prefix.** A cookie named `__Host-csrf` must be set with `Secure`, `Path=/` and *no* `Domain` attribute, so browsers refuse it unless it was set by that exact host over HTTPS. A sibling subdomain cannot set or overwrite it ([[b3-cookie-security-model]]).

### Comparing the patterns

| | Synchronizer token | Naive double submit | Signed double submit |
|---|---|---|---|
| Server state | Token stored in session | None | None (only a secret key) |
| Resists subdomain cookie tossing | Yes | No | Yes |
| Works when XSS exists | No | No | No |
| Typical use | Server-rendered apps with sessions | Legacy SPAs | Stateless APIs, SPAs |

Like all token schemes, double submit fails completely against XSS: same-origin script can read the cookie and set the header.

## How it works internally

CSRF follows from three browser rules interacting. First, the HTML form and `fetch` specifications allow cross-origin requests of "simple" shape without permission, because the web had them before CORS existed and blocking them would break navigation and forms. Second, the cookie specification (RFC 6265 and its successor drafts) attaches cookies by matching the request URL's domain and path, not the initiator — `SameSite` is the later addition that consults the initiator's site. Third, CORS only governs whether the *response* is exposed. So the browser decides "send?" using form rules plus `SameSite`, and "may script read?" using CORS. CSRF defences either change the first answer (`SameSite`, preflight-triggering requirements) or make the server reject what was sent (tokens, `Origin`, `Sec-Fetch-Site`).

## Worked example: securing a settings API

An SPA at `https://app.example.com` calls `POST /api/settings` with a session cookie. Plan:

1. Session cookie: `__Host-session=…; Secure; HttpOnly; SameSite=Lax; Path=/`.
2. Reject unsafe requests where `Sec-Fetch-Site` is present and not `same-origin`/`none`; else check `Origin` equals `https://app.example.com`.
3. Signed double-submit token in `__Host-csrf` (readable by JS) and an `X-CSRF-Token` header, verified with HMAC and session binding.
4. Accept only `Content-Type: application/json` for this route, so a `text/plain` form cannot reach the JSON parser.
5. No state changes on `GET`.

Now test the classic attack: a form on `evil.example` auto-posts to `/api/settings`. `SameSite=Lax` omits the session cookie on a cross-site POST, `Sec-Fetch-Site: cross-site` is rejected, the token header is missing, and the content type is wrong — four independent reasons to fail.

## In real systems

Most frameworks turn CSRF protection on by default for cookie sessions, and the most common production bug is a route excluded from it. Token-authenticated APIs (`Authorization` header) are not exposed to CSRF, but any API that *also* accepts the session cookie is. Login, logout and "connect account" OAuth flows need protection too; in OAuth, the `state` parameter is a CSRF token for the redirect back. Google and others have deployed Fetch Metadata resource isolation widely because it protects many endpoints at once with a few lines of middleware.

## Trade-offs and alternatives

Synchronizer tokens are the most robust but need state and plumbing into every form. Signed double submit removes server state at the cost of a secret key and careful implementation. `SameSite` is free and catches most attacks but compares sites, not origins, and has edge cases. Origin and Fetch Metadata checks are simple and stateless but depend on browsers sending the headers, so they need a fallback for old clients. Using bearer tokens in headers avoids CSRF entirely but means storing the token where script can read it, trading CSRF exposure for greater XSS exposure.

## Common mistakes

- **Changing state on `GET`.** `<img src="/delete?id=5">` forges it, and `SameSite=Lax` does not help for top-level navigation.
- **Relying on `SameSite` alone**, ignoring sibling subdomains and browser defaults.
- **Putting the CSRF token in a cookie only** and checking that cookie: the browser sends it automatically, so it proves nothing.
- **Naive double submit without `__Host-` or signing**, which subdomains can bypass by tossing a cookie.
- **Assuming JSON APIs are safe** while accepting `text/plain` bodies or skipping content-type checks.
- **Skipping CSRF protection on login**, enabling login CSRF.
- **Believing CORS blocks CSRF.** CORS controls reading responses; simple requests are sent anyway.

## Interview perspective

**"What is CSRF and why does it work?"** The browser attaches cookies by destination, so another site can make it send an authenticated request. The attacker cannot read the response, but the side effect is the attack. State the three conditions: state change, ambient auth, predictable request.

**"How do CSRF tokens prevent it?"** The token is in the page, the attacker's origin cannot read your pages, so it cannot include the token. Mention session binding and constant-time comparison.

**"Is SameSite=Lax enough?"** Usually it stops most attacks, but it is site- not origin-scoped, permits top-level GET, and defaults differ by browser. Use it as defence in depth with tokens or Origin/Fetch Metadata checks.

**Follow-up: "Does a JWT in localStorage avoid CSRF?"** Yes, because it is not ambient, but it makes token theft by XSS trivial. Many teams prefer an `HttpOnly` cookie plus CSRF defences.

```quiz
Q: A session cookie has `SameSite=Lax`. Which forged request still carries it?
- [ ] An auto-submitted cross-site POST form
- [ ] A cross-site `fetch` with `credentials: 'include'`
- [x] A cross-site link that navigates the top-level page to `GET /account/delete?confirm=1`
> Lax sends cookies only for top-level navigations with safe methods. A link click or
> `location` change to a GET qualifies, which is why state-changing GET endpoints stay
> vulnerable. Forms that POST cross-site and `fetch`/subresource requests do not get the cookie.
```

```quiz
Q: Why does the naive double-submit cookie pattern fail when an attacker controls `blog.example.com` and the app is on `app.example.com`?
- [ ] The blog can read the app's cookies directly with `document.cookie`
- [x] The blog can set a `Domain=example.com` cookie with a value it chooses and submit the same value
- [ ] `SameSite` cookies are never sent between subdomains
> Subdomains cannot read each other's host-only cookies, but they can set cookies for the parent
> domain, which the browser then sends to `app.example.com`. The attacker knows the value they
> planted, so cookie and form field match. Signing the token or using a `__Host-` cookie fixes it.
```

```quiz
Q: An API reads the session cookie and requires `Content-Type: application/json`, rejecting any other type. Why is a cross-site HTML form unable to attack it?
- [ ] HTML forms cannot send POST requests across sites
- [x] Forms can only send urlencoded, multipart or text/plain, and a cross-site JSON fetch triggers a preflight the server does not approve
- [ ] JSON bodies are encrypted by the browser
> Forms are limited to three content types. A script on another site can set
> `application/json` with fetch, but that makes the request non-simple, so the browser sends
> a preflight first and only proceeds if the server's CORS headers allow that origin.
```

## Practice

1. List the state-changing endpoints of an app you know. For each, which of the three CSRF conditions holds, and which defence covers it?
2. Extend `verifyToken` so tokens expire after one hour (include a timestamp inside the HMAC input) and test with a token whose timestamp is two hours old.
3. Write the `Set-Cookie` header for a CSRF cookie that resists cookie tossing, and explain each attribute.

## Quick revision {#quick-revision}

- CSRF: another site makes the victim's browser send an authenticated, state-changing request. Attacker can't read the response and doesn't need to.
- Conditions: state change + ambient auth (cookies, Basic, client certs) + predictable, preflight-free request.
- Cross-site without preflight: GET (img, link, nav), POST with urlencoded / multipart / text/plain. JSON, custom headers, PUT/DELETE → preflight.
- Never change state on GET. Protect login (login CSRF). OAuth `state` = CSRF token.
- Synchronizer token: random ≥128-bit, stored in session, sent in hidden field/header, compared in constant time; not in URLs; rotate at login.
- Stateless token: HMAC(secret, sessionId + nonce).
- SameSite: Strict (never cross-site), Lax (top-level safe-method navigations only), None (+Secure). Chrome 80+ defaults to Lax; Firefox/Safari don't. Same-site ≠ same-origin → subdomains bypass.
- Origin check, `Sec-Fetch-Site` resource isolation as stateless primary defence.
- Double submit: cookie value echoed in header; naive version broken by cookie tossing → sign with HMAC and/or `__Host-` prefix.
- XSS defeats every CSRF defence.

## Key takeaways {#key-takeaways}

- CSRF exists because browsers attach cookies to requests based on where they go, not who started them.
- The primary defences make the server demand proof that the request came from your own pages: a token the attacker cannot read, or browser-set headers (`Origin`, `Sec-Fetch-Site`) the attacker cannot forge.
- `SameSite=Lax` blocks most forged requests cheaply, but it works on sites rather than origins and still allows top-level GET navigation, so it is a second layer.
- Double-submit cookies need signing or the `__Host-` prefix to resist subdomain cookie tossing.
- Any XSS on your origin defeats all CSRF protections, so the two must be defended together.
