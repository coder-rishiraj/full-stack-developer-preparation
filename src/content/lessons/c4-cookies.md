---
summary: How HTTP cookies let a stateless protocol remember a browser, how the browser decides which cookies to send where, and which attributes turn a cookie from a liability into a safe session carrier.
difficulty: intermediate
minutes: 45
objectives:
  - Trace the Set-Cookie and Cookie headers through a login and later requests
  - Predict which cookies a browser attaches to a given URL from Domain, Path and Secure
  - Explain what Secure, HttpOnly and SameSite each protect against, and what they do not
  - Choose between session and persistent cookies using Expires and Max-Age
  - Design a hardened session cookie using the __Host- prefix
---

## Introduction

HTTP is **stateless**: each request stands alone, and the server has no built-in way to know that
the `GET /cart` arriving now comes from the same browser that sent `POST /login` a second ago.
Yet almost every website needs that continuity: logged-in users, shopping carts, language
preferences, A/B test buckets.

An **HTTP cookie** is the browser's answer. It is a small name-value pair that a server asks
the browser to store, and that the browser then sends back automatically on later requests that
match the cookie's scope. The mechanism is defined in RFC 6265 (2011); browsers today follow its
in-progress revision, usually called RFC 6265bis, which adds `SameSite`, cookie prefixes and
lifetime caps.

Cookies matter to a backend engineer for two reasons. First, they are the transport for most
browser sessions ([[c4-sessions]]), so your login security depends on getting their attributes
right. Second, they are attached *automatically*, which is exactly what makes attacks like
Cross-Site Request Forgery (CSRF, [[c9-csrf]]) possible. Understanding precisely when a browser
sends a cookie is the foundation for both.

## Before you start

- [[c4-http]] and [[c4-http-message]] — you need to read request and response headers.
- [[c4-https]] — `Secure` cookies only make sense once you know what TLS protects.
- [[b3-same-origin]] is helpful but not required; this lesson explains "site" where it is needed.

## The intuition

Think of a cloakroom ticket. You hand over your coat, and the attendant gives you a numbered
ticket. The ticket itself is worthless information — just "47" — but whenever you show it, the
attendant knows which coat is yours. You do not need to describe the coat each time.

A cookie is that ticket, with two twists. First, the browser shows the ticket *without being
asked*, every time it visits a matching address. Second, the ticket has rules printed on it:
"show me only at this building", "only through the front door" (HTTPS), "never let the person
holding it read it out" (HttpOnly). The analogy stops working in one place: a cloakroom ticket
is shown by a person who decides to show it, while a browser attaches cookies even to requests
a malicious page triggers. That gap is the root of CSRF.

## Set-Cookie and Cookie: the two headers

A server creates a cookie by including a `Set-Cookie` header in a response. Each header sets
exactly one cookie; to set three cookies, the server sends three `Set-Cookie` headers.

```http title="Response from POST /login"
HTTP/1.1 302 Found
Location: /dashboard
Set-Cookie: sid=7F3k9QwX; Path=/; Secure; HttpOnly; SameSite=Lax
Set-Cookie: theme=dark; Path=/; Max-Age=31536000
```

The first `name=value` pair is the cookie. Everything after the first semicolon is an
**attribute**: an instruction to the browser about where to send the cookie, how long to keep
it, and who may read it. Attributes are never sent back to the server.

On every later request that matches, the browser adds a single `Cookie` header with all
matching cookies joined by `"; "`:

```http title="Next request"
GET /dashboard HTTP/1.1
Host: shop.example.com
Cookie: sid=7F3k9QwX; theme=dark
```

Notice what the server does *not* get back: no expiry, no path, no flags. The server cannot tell
from the `Cookie` header which domain a cookie was set for or whether it was marked `Secure`.
This matters later, when we discuss how a sibling subdomain can plant a cookie that looks
identical to yours.

```mermaid title="Cookie lifecycle across a login"
sequenceDiagram
  participant B as Browser
  participant S as shop.example.com
  B->>S: POST /login (username, password)
  S-->>B: 302 + Set-Cookie sid=7F3k9QwX; Secure; HttpOnly
  Note over B: stores sid in its cookie jar
  B->>S: GET /dashboard, Cookie sid=7F3k9QwX
  S-->>B: 200 personalised page
  B->>S: GET /logo.png, Cookie sid=7F3k9QwX
  Note over B,S: sent on every matching request, even images
```

The last arrow is easy to overlook: cookies ride along on *every* matching request, including
images, scripts and API calls. Large cookies therefore cost bandwidth on every request.

### Size and count limits

RFC 6265 asks browsers to support **at least 4096 bytes per cookie** (name, value and attributes
together), at least 50 cookies per domain and at least 3000 cookies in total. Browsers implement
roughly those minimums, and when a limit is exceeded they drop cookies silently — `Set-Cookie`
never produces an error. On the server side, a request whose total `Cookie` header is too large
may be rejected: Tomcat and most proxies cap total header size (around 8 KB by default), and
the client sees `400` or `431 Request Header Fields Too Large`. The lesson: keep cookies small.
Store an identifier in the cookie and the data on the server.

### Cookies are not encrypted

A cookie value is plain text in a header. Over plain HTTP anyone on the network path can read
and copy it. Over HTTPS it is encrypted in transit like any other header, but it is still plain
text on the user's disk and in the browser's developer tools. If the value must not be tampered
with or read, the server must sign or encrypt it, or — better — make it an opaque random id
with no meaning on its own.

## Domain, Path, Expires and Max-Age {#c4-cookie-attributes}

Four attributes answer two questions: *which requests* carry the cookie (`Domain`, `Path`) and
*how long* the browser keeps it (`Expires`, `Max-Age`). The browser stores each cookie keyed by
its name, domain and path, so `sid` for `/` and `sid` for `/admin` are two separate cookies that
can coexist.

### Domain: which hosts receive the cookie

If `Set-Cookie` has **no Domain attribute**, the cookie is **host-only**: it is sent back only to
the exact host that set it. A cookie set by `shop.example.com` without `Domain` goes to
`shop.example.com` and nowhere else — not `api.example.com`, not `example.com`.

If the server writes `Domain=example.com`, the cookie is sent to `example.com` **and every
subdomain** of it: `shop.example.com`, `api.example.com`, `old-staging.example.com`. A leading
dot (`Domain=.example.com`) is ignored by modern browsers; it means the same thing. This is the
counter-intuitive part: adding a `Domain` attribute *widens* the scope. Omitting it is the
narrowest setting.

A server may only name its own domain or a parent of it. `shop.example.com` may set
`Domain=example.com`, but not `Domain=other.com` and not `Domain=api.example.com`. Browsers also
refuse **public suffixes** such as `com` or `co.uk` (from the Public Suffix List), otherwise one
site could set a cookie for every `.com` site.

### Path: which URLs on that host

`Path=/cart` limits the cookie to request paths that equal `/cart` or start with `/cart/`. The
match is by path segment, so `/cart/items` matches but `/cartoon` does not. If `Path` is
omitted, the default is the "directory" of the URL that set the cookie: a cookie set by a
response to `/account/login` defaults to `Path=/account`. Because that default surprises
people, production cookies almost always say `Path=/` explicitly.

> [!WARNING] Path is not a security boundary
> Pages on the same origin can read each other's DOM, so a script at `/blog` can open an iframe
> to `/admin` and read its cookies. Use `Path` to reduce how often a cookie is sent, never to
> isolate secrets between applications on one host. Use separate hosts for that.

### A worked matching example

The following program models the browser's matching rules for a small cookie jar. It is a
simplification of RFC 6265 sections 5.1.3 and 5.1.4, but it behaves like a browser for these
cases.

```js title="cookie-jar.js"
// A tiny model of the browser's cookie-matching rules (RFC 6265, sections 5.1.3-5.1.4).
function domainMatches(cookie, host) {
  if (cookie.hostOnly) return host === cookie.domain;
  return host === cookie.domain || host.endsWith("." + cookie.domain);
}

function pathMatches(cookiePath, requestPath) {
  if (requestPath === cookiePath) return true;
  if (!requestPath.startsWith(cookiePath)) return false;
  return cookiePath.endsWith("/") || requestPath[cookiePath.length] === "/";
}

function cookieHeader(jar, url) {
  const u = new URL(url);
  return jar
    .filter((c) => domainMatches(c, u.hostname))
    .filter((c) => pathMatches(c.path, u.pathname))
    .filter((c) => !c.secure || u.protocol === "https:")
    .map((c) => `${c.name}=${c.value}`)
    .join("; ");
}

const jar = [
  { name: "sid", value: "a1", domain: "shop.example.com", hostOnly: true, path: "/" },
  { name: "lang", value: "en", domain: "example.com", hostOnly: false, path: "/" },
  { name: "cart", value: "3", domain: "shop.example.com", hostOnly: true, path: "/cart",
    secure: true },
];

for (const url of [
  "https://shop.example.com/cart/items",
  "https://shop.example.com/cartoon",
  "http://shop.example.com/cart",
  "https://api.example.com/",
  "https://badexample.com/",
]) {
  console.log(url.padEnd(38), "->", cookieHeader(jar, url) || "(no Cookie header)");
}
```

```output
https://shop.example.com/cart/items    -> sid=a1; lang=en; cart=3
https://shop.example.com/cartoon       -> sid=a1; lang=en
http://shop.example.com/cart           -> sid=a1; lang=en
https://api.example.com/               -> lang=en
https://badexample.com/                -> (no Cookie header)
```

Walk through each line. `sid` is host-only, so it reaches `shop.example.com` on every path but
never `api.example.com`. `lang` was set with `Domain=example.com`, so it reaches both
subdomains. `cart` needs both a path under `/cart` and HTTPS, so `/cartoon` (wrong segment) and
the `http:` URL miss it. `badexample.com` ends with the characters `example.com` but not with
`.example.com`, so the domain rule correctly rejects it — a naive `endsWith("example.com")`
would have leaked the cookie. A real browser additionally sorts cookies with longer paths first,
which is why `cart` would appear before `sid` in a real `Cookie` header.

### Expires and Max-Age: how long the cookie lives

A cookie with neither attribute is a **session cookie**: the browser deletes it when the
browsing session ends. "Session" here means the browser's notion, not your server's, and
browsers that restore tabs on restart often keep session cookies alive across restarts. Do not
rely on "closing the browser logs the user out".

A cookie with an expiry is a **persistent cookie**, stored on disk until it expires.

- `Expires=Wed, 21 Oct 2026 07:28:00 GMT` gives an absolute date, interpreted by the user's
  clock — which may be wrong.
- `Max-Age=3600` gives a lifetime in seconds from when the browser receives it, which avoids
  clock skew. If both are present, **Max-Age wins**.

To **delete** a cookie, the server sends the same name, domain and path with `Max-Age=0` (or an
`Expires` date in the past). The name, `Domain` and `Path` must match the original exactly,
otherwise you create a second cookie instead of deleting the first — a classic logout bug.

```http title="Deleting the session cookie on logout"
Set-Cookie: sid=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Lax
```

Under RFC 6265bis, browsers cap cookie lifetimes at **400 days**; Chrome has enforced this since
version 104 (2022). A `Max-Age` of ten years is silently shortened.

### Setting cookies from Java

In a Servlet container (Jakarta Servlet 6, used by Spring Boot 3), the `Cookie` class sets these
attributes. Servlet 6 added a generic `setAttribute`, which is how you set `SameSite`:

```java title="LoginServlet fragment (inside doPost)"
Cookie c = new Cookie("sid", sessionId);
c.setPath("/");
c.setMaxAge(3600);         // seconds; -1 (the default) means session cookie, 0 deletes
c.setSecure(true);
c.setHttpOnly(true);
c.setAttribute("SameSite", "Lax");
response.addCookie(c);

// Reading: the container parses the Cookie header for you; null if there are none
Cookie[] cookies = request.getCookies();
```

Spring also offers `ResponseCookie.from("sid", id).path("/").maxAge(3600).secure(true)
.httpOnly(true).sameSite("Lax").build()`, whose `toString()` is the header value to add with
`response.addHeader("Set-Cookie", ...)`. Either way, nothing is sent until the response headers
are committed, so set cookies before writing the body.

## Secure, HttpOnly and SameSite {#c4-secure-httponly-samesite}

Domain and Path decide *where* a cookie goes. Three more attributes protect it against the three
classic ways a session cookie is stolen or abused: being read off the network, being read by a
malicious script, and being sent along with a request that another site triggered.

### Secure: only over HTTPS

A cookie marked **Secure** is only sent on HTTPS requests (browsers also treat
`http://localhost` as secure for development). Without it, one plain `http://` request — a
mistyped URL, an old link, an image on an insecure page — sends the session id in clear text to
anyone on the Wi-Fi network, who can replay it and become the user. This is **session
hijacking**.

Modern browsers add two rules. A page served over `http://` cannot set a `Secure` cookie, and it
cannot overwrite an existing `Secure` cookie of the same name ("leave secure cookies alone").
`Secure` does not encrypt anything itself; it only guarantees the cookie travels inside TLS. Pair
it with HTTP Strict Transport Security (HSTS) so the browser never makes the plain request at all.

### HttpOnly: invisible to JavaScript

A cookie marked **HttpOnly** is still sent on requests, but it is hidden from
`document.cookie` and other script APIs. The threat is Cross-Site Scripting (XSS, [[c9-xss]]):
if an attacker manages to run JavaScript on your page, a non-HttpOnly session cookie can be read
and sent to the attacker's server in one line, and the attacker can then use the session from
anywhere.

`HttpOnly` limits the damage of XSS but does not prevent it. Injected script running in the
victim's page can still call your API with `fetch`, and the browser will attach the HttpOnly
cookie. What the attacker loses is the ability to *carry the session away* and use it after the
victim closes the tab. This is why the usual guidance is to keep session tokens in HttpOnly
cookies rather than `localStorage`, which any script can read ([[c9-localstorage-xss]]).

### SameSite: who may trigger a cookie-carrying request

Without restriction, a browser attaches your cookies to requests to your site *no matter which
page started them*. If you are logged in to `bank.example` and visit `evil.example`, a hidden
form there can `POST` to `bank.example/transfer`, and the browser helpfully attaches your
session cookie. That is CSRF. **SameSite** tells the browser to withhold the cookie on
requests initiated from a different **site**.

"Site" is broader than "origin". Two URLs are **same-site** if they have the same scheme and the
same **registrable domain** (the public suffix plus one label). `https://shop.example.com` and
`https://api.example.com` are same-site (both `example.com`) but cross-origin. `https://a.github.io`
and `https://b.github.io` are cross-site, because `github.io` is a public suffix.

| Value | Cookie sent on cross-site requests? | Typical use |
|---|---|---|
| `Strict` | Never. Not even when the user clicks a link from another site to yours | Admin or banking cookies where a forced re-login is acceptable |
| `Lax` | Only on top-level navigations with safe methods (clicking a link, a `GET` that changes the address bar). Not on cross-site `POST`, `fetch`, iframes or images | Default choice for session cookies |
| `None` | Always. **Requires `Secure`**, otherwise the cookie is rejected | Embedded widgets, third-party login iframes, cross-site APIs |

The difference between `Strict` and `Lax` shows up when a user follows a link from their email to
your site. With `Strict`, that first request arrives without the session cookie, so the user
looks logged out until they click again inside the site. `Lax` sends it, because the navigation
is a top-level `GET`, and `GET` should never change state.

**Defaults differ by browser.** Chrome (since version 80, 2020) and Edge treat a cookie with no
`SameSite` attribute as `Lax`, with a short exception that lets such cookies ride along on a
cross-site top-level `POST` within two minutes of being set (to keep some single sign-on flows
working). Firefox and Safari did not adopt Lax-by-default. So never rely on the default: write
`SameSite=Lax` (or `Strict`) explicitly.

> [!IMPORTANT] SameSite is defence in depth, not a complete CSRF fix
> `SameSite` stops cross-*site* attacks, but an attacker who controls any subdomain of your
> registrable domain is same-site. `Lax` also still allows top-level `GET`, so a state-changing
> `GET` endpoint remains exploitable. Keep CSRF tokens for cookie-authenticated mutations
> ([[c9-csrf-tokens]], [[c9-csrf-samesite]]).

### Third-party cookies and partitioning

A **third-party cookie** is one sent to a site other than the one in the address bar — for
example an ad network's cookie on an iframe embedded in a news site. Browsers have moved
against these for privacy reasons: Safari blocks them by default, and Firefox's Total Cookie
Protection gives each top-level site its own separate cookie jar for embedded content. Chrome
announced a phase-out in 2020 but in 2024–2025 abandoned the plan to remove them by default, so
behaviour still varies by browser and user settings. The `Partitioned` attribute (CHIPS) lets an
embed opt into a per-top-level-site jar that works everywhere. The practical takeaway for
backend design: do not build authentication that depends on cookies working inside a
cross-site iframe. See [[b3-third-party-cookies]] for the browser side.

## Cookie scope, __Host- and __Secure- prefixes {#c4-cookie-scope-prefixes}

The `Cookie` request header carries only names and values. When your server receives
`Cookie: sid=abc`, it cannot tell whether that `sid` was set by your own host over HTTPS with
`Path=/`, or by some other subdomain over plain HTTP with `Domain=example.com`. Cookie **scope**
is therefore asymmetric: a cookie set for a parent domain is visible to every subdomain, and
*any subdomain can set a cookie for the parent*.

### The attack this enables

Suppose your app lives at `app.example.com`, and a forgotten marketing site at
`promo.example.com` is compromised (or a dangling DNS record lets someone take it over). That
site can respond with:

```http title="Response from the compromised promo.example.com"
Set-Cookie: sid=ATTACKER_KNOWN_ID; Domain=example.com; Path=/
```

Now the victim's browser holds two cookies named `sid` when visiting `app.example.com`: your
host-only one and the attacker's domain-wide one. Both are sent, in an order the server cannot
rely on. This is **cookie tossing**, and it is one way to carry out session fixation
([[c4-session-fixation]]) or to break CSRF double-submit defences. Overly broad `Domain`
settings make it worse in the other direction: a session cookie set with `Domain=example.com`
is sent to *every* subdomain, including ones running third-party software you do not control.

The first defence is to keep session cookies host-only (no `Domain`). But host-only only
controls where *your* cookie goes; it cannot stop someone else's domain-wide cookie of the same
name from arriving. For that, browsers implement **cookie prefixes**: rules encoded in the
cookie *name*, which the browser enforces at the moment the cookie is set.

### `__Secure-`

A cookie whose name starts with `__Secure-` is only accepted if it has the `Secure` attribute
and was set from an HTTPS page. This stops a network attacker or an `http://` page from
planting or overwriting it.

### `__Host-`

A cookie whose name starts with `__Host-` is only accepted if it:

1. has the `Secure` attribute and was set from an HTTPS page,
2. has **no `Domain` attribute** (so it is host-only), and
3. has `Path=/`.

Together these mean a `__Host-` cookie can only have been set by *this exact host*, over HTTPS,
for the whole site. A sibling subdomain cannot create a cookie named `__Host-sid` that your
server will receive, because the browser refuses any `__Host-` cookie carrying a `Domain`. When
your server reads `__Host-sid`, the name itself is proof of where it came from.

```http title="A hardened session cookie"
Set-Cookie: __Host-sid=k3Jd8sLq0vX2; Path=/; Secure; HttpOnly; SameSite=Lax
```

| Set-Cookie header | Accepted? | Reason |
|---|---|---|
| `__Host-sid=x; Path=/; Secure` from `https://app.example.com` | Yes | All three rules met |
| `__Host-sid=x; Path=/; Secure; Domain=example.com` | No | `__Host-` forbids `Domain` |
| `__Host-sid=x; Path=/app; Secure` | No | `__Host-` requires `Path=/` |
| `__Host-sid=x; Path=/` from `http://app.example.com` | No | Needs `Secure` and HTTPS |
| `__Secure-pref=x; Secure; Domain=example.com` from HTTPS | Yes | `__Secure-` allows `Domain` |

Prefixes are supported in all current major browsers. Older browsers simply treat the prefix as
part of the name, so it degrades to an ordinary cookie rather than breaking. The cost is that a
`__Host-` cookie cannot be shared across subdomains; if `api.example.com` must see the session,
either serve the API on the same host (for example under `/api` behind a reverse proxy,
[[c4-reverse-proxies]]) or accept a `__Secure-` cookie with `Domain` and trust all subdomains.

In Spring Boot, renaming the session cookie is configuration:
`server.servlet.session.cookie.name=__Host-SESSION` plus `secure=true`, `http-only=true`,
`same-site=lax` and `path=/` under the same prefix.

## In real systems

A typical server-rendered Spring application sets one cookie that matters: the session id
(`JSESSIONID` from Tomcat, or `SESSION` from Spring Session), `HttpOnly`, `Secure`,
`SameSite=Lax`, host-only. All user data lives server-side. Single-page applications backed by
a Backend-for-Frontend ([[c9-bff-cookie-session]]) use the same pattern so tokens never touch
JavaScript. Pure APIs used by mobile apps and other servers usually skip cookies entirely and
send `Authorization: Bearer` tokens, because those clients have no automatic cookie jar and are
immune to CSRF for the same reason ([[c9-bearer-vs-cookie-transport]]).

Load balancers also set cookies for **sticky sessions** (for example AWS ALB's `AWSALB`), which
route a browser back to the same backend ([[c4-sticky-vs-shared-session]]). Analytics and
consent tools set long-lived persistent cookies, and cookie-consent law in the EU (ePrivacy
Directive and GDPR) applies to non-essential ones.

## Trade-offs and alternatives

Cookies are attached automatically, scoped by the browser, can be hidden from scripts and
survive page reloads; nothing else in the browser has all four properties. The automatic
attachment is also the cost: it creates CSRF exposure, it adds bytes to every request, and it
ties authentication to the browser's rules about sites and third parties.

| Option | Readable by JS | Sent automatically | CSRF exposure | Fits |
|---|---|---|---|---|
| HttpOnly cookie | No | Yes | Yes, mitigate with SameSite and tokens | Browser sessions |
| `localStorage` + `Authorization` header | Yes, XSS can steal it | No | No | Rarely the best choice for long-lived tokens |
| In-memory token + header | Yes, for the page's lifetime | No | No | SPAs with short-lived tokens and a refresh cookie |

## Common mistakes

- **Missing `Secure` in production.** One plain-HTTP request leaks the session. Always set it and
  enable HSTS.
- **Setting `Domain=example.com` "to be safe".** It widens the scope to every subdomain. Omit
  `Domain` unless you truly need sharing.
- **Believing HttpOnly prevents CSRF.** HttpOnly stops scripts reading the cookie; CSRF never
  reads it, it only makes the browser send it. Use SameSite plus CSRF tokens.
- **Logout that does not delete.** The deleting `Set-Cookie` must repeat the same name, `Path`
  and `Domain`, or the original cookie survives.
- **Storing data in cookies.** User ids, roles or cart contents in a cookie can be edited by the
  user unless signed, and bloat every request. Store an opaque id.
- **`SameSite=None` without `Secure`.** The browser rejects the cookie entirely.

## Interview perspective

**"How do cookies work?"** Describe the `Set-Cookie` response header, the browser's jar, and the
`Cookie` request header, then say the browser matches on domain, path, Secure and SameSite. Good
answers add that attributes are not sent back.

**"HttpOnly vs Secure?"** Secure is about the network (HTTPS only); HttpOnly is about the page
(no script access). They defend against different attackers, so session cookies need both.

**"Strict vs Lax vs None?"** Define same-site by registrable domain, give the link-from-email
example for Strict versus Lax, and mention `None` needs `Secure`. A strong follow-up: explain why
SameSite does not fully replace CSRF tokens (same-site subdomains, state-changing GETs, older
browsers).

**"Cookie or localStorage for tokens?"** The trap is recommending `localStorage` without
discussing XSS. The balanced answer: HttpOnly cookie plus CSRF protection for browsers, bearer
headers for non-browser clients.

## Practice

1. A response to `https://shop.example.com/account/login` sets `pref=1` with no `Path` or
   `Domain`. List which of these get it: `/account/orders`, `/`, `https://example.com/account`.
2. Write the `Set-Cookie` header for a session cookie that only this host can set, never
   travels over HTTP, is invisible to scripts and survives a cross-site link click.
3. Your logout sets `sid=; Max-Age=0` but users stay logged in. The login set
   `sid=...; Path=/; Domain=example.com`. Explain and fix.

```quiz
Q: `app.example.com` sets `Set-Cookie: sid=1` with no Domain attribute. Which request carries it?
- [ ] `https://example.com/`
- [ ] `https://api.example.com/`
- [x] `https://app.example.com/anything`
- [ ] All three, because they share `example.com`
> Without `Domain` the cookie is host-only and returns only to the exact host that set it.
> Sharing a registrable domain makes the hosts same-site, but that affects SameSite, not which
> hosts receive a host-only cookie.
```

```quiz
Q: An attacker finds an XSS hole in your site. What does marking the session cookie HttpOnly achieve?
- [ ] It stops the injected script from making requests with the user's session
- [x] It stops the script reading the cookie value and reusing the session elsewhere
- [ ] It blocks the XSS payload from running
- [ ] Nothing, because HttpOnly only affects HTTP versus HTTPS
> HttpOnly hides the cookie from `document.cookie`, so it cannot be exfiltrated. The browser
> still attaches it to `fetch` calls the script makes, so the attacker can act within the page;
> and the HTTP-versus-HTTPS restriction is `Secure`, not HttpOnly.
```

```quiz
Q: Why does the browser reject `Set-Cookie: __Host-sid=x; Path=/; Secure; Domain=example.com`?
- [ ] `__Host-` cookies cannot be Secure
- [ ] `Path=/` is not allowed with prefixes
- [x] `__Host-` cookies must be host-only, so any Domain attribute is forbidden
- [ ] Cookie names cannot start with underscores
> Forbidding Domain is what guarantees the cookie came from this exact host, which is the whole
> point of the prefix. `Secure` and `Path=/` are required, not forbidden.
```

## Quick revision {#quick-revision}

- `Set-Cookie` (response, one per cookie) stores; `Cookie` (request, all matching) returns. Attributes are never sent back.
- No `Domain` = host-only (narrowest). `Domain=example.com` = that domain and all subdomains. Public suffixes are refused.
- `Path` matches by segment (`/cart` matches `/cart/x`, not `/cartoon`); default is the setting URL's directory; not a security boundary.
- No `Expires`/`Max-Age` = session cookie. `Max-Age` beats `Expires`. Delete with same name/Domain/Path and `Max-Age=0`. Lifetimes capped at 400 days.
- Limits: about 4096 bytes per cookie, 50 per domain; overflow is dropped silently; big headers get `431`.
- `Secure` = HTTPS only. `HttpOnly` = hidden from JS (limits XSS theft, not CSRF). `SameSite`: Strict (never cross-site), Lax (top-level safe navigations), None (always, needs Secure).
- Same-site = same scheme + registrable domain; broader than same-origin.
- Chrome defaults missing SameSite to Lax; Firefox and Safari do not. Always set it.
- `__Secure-` requires Secure + HTTPS. `__Host-` also requires no Domain and `Path=/`, defeating cookie tossing from sibling subdomains.

## Key takeaways {#key-takeaways}

- Cookies turn stateless HTTP into a conversation by having the browser return a server-chosen value automatically.
- Scope is decided by the browser from Domain, Path, Secure and SameSite; the server only ever sees names and values.
- A good session cookie is an opaque random id named `__Host-...`, with `Path=/; Secure; HttpOnly; SameSite=Lax`.
- HttpOnly addresses XSS theft, Secure addresses network sniffing, SameSite addresses cross-site request forgery; each covers only its own threat.
- Automatic attachment is both the feature and the risk, so cookie-authenticated mutations still need CSRF protection.
