---
summary: Cookies, localStorage and sessionStorage all keep small amounts of data in the browser, but they differ in who can read them, how long they live, whether they travel to the server, and how they fail under attack. You will learn to compare them precisely and choose the right one — especially for authentication tokens.
difficulty: intermediate
minutes: 40
objectives:
  - Compare cookies, localStorage and sessionStorage by scope, lifetime, size and server visibility
  - Explain each cookie attribute and the attack it mitigates
  - Predict sessionStorage behaviour across tabs, reloads and duplicated tabs
  - Choose a storage mechanism for session tokens and justify it against XSS and CSRF
  - Avoid serialisation, quota and synchronous-API pitfalls of Web Storage
---

## Introduction

A web app constantly needs to remember things between page loads: who is logged in, which theme the user picked, the half-written form they had open. Browsers offer several places to keep such data. The three classics are **cookies**, **`localStorage`** and **`sessionStorage`**, and "what is the difference and which would you use for an auth token?" is a standard interview question.

The question is really about trade-offs. Cookies are sent automatically to the server, which makes them perfect for sessions and dangerous for CSRF. Web Storage is readable by any script on the page, which makes it convenient and dangerous under XSS. Lifetime and sharing between tabs differ in ways that cause real bugs. This lesson builds a precise comparison and then applies it. Detailed references: [[b3-cookies]], [[b3-cookie-attributes]], [[b3-localstorage]], [[b3-sessionstorage]] and [[b3-storage-comparison]].

## Before you start

- **HTTP requests and headers** — what `Set-Cookie` and `Cookie` headers are. See [[b3-cookies-http]].
- **Origins and sites** — scheme + host + port, and the difference from a site. See [[b3-interview-same-origin]].
- **JSON** — `JSON.stringify` and `JSON.parse`.

## The intuition

A cookie is like a wristband at a festival. The organiser (the server) puts it on you, and you show it automatically at every gate (every request) without thinking. That is convenient — and it means anyone who can push you through a gate (a malicious site making a request) gets the wristband shown too.

`localStorage` is a locker the site rents in your browser. Only that site's pages can open it, it stays until emptied, and the server never sees inside unless the page sends the contents. `sessionStorage` is a tray on your desk for one browsing tab: it survives reloading the page but is cleared when you close the tab, and the tab next to you has its own tray.

Where the analogies stop: a cookie marked `HttpOnly` is a wristband the festival-goer cannot even look at — page JavaScript cannot read it — which is exactly what makes it valuable for sessions.

## The comparison

| | Cookies | `localStorage` | `sessionStorage` |
|---|---|---|---|
| Set by | Server (`Set-Cookie`) or JS (`document.cookie`) | JS only | JS only |
| Sent to server | Automatically, on matching requests | Never | Never |
| Readable by JS | Yes, unless `HttpOnly` | Yes, same origin | Yes, same origin and tab |
| Scope | Domain + path (and site rules for cross-site) | Origin | Origin + top-level tab |
| Lifetime | Session, or until `Expires`/`Max-Age` | Until cleared | Until the tab closes |
| Size | About 4 KB per cookie | About 5 MiB per origin (browser-dependent) | About 5 MiB per origin |
| API | String header / `document.cookie`, async `cookieStore` | Synchronous | Synchronous |
| Available in workers | `cookieStore` in service workers | No | No |

Size limits are not standardised; the figures are typical for Chromium, Firefox and Safari. Safari may delete script-written storage — including `localStorage` — for sites the user has not interacted with for seven days under its Intelligent Tracking Prevention, so neither Web Storage nor JS-set cookies are guaranteed permanent there.

## Cookies {#cookies}

A server sets a cookie with a response header, and the browser stores it and attaches it to later matching requests:

```http title="Server response"
HTTP/1.1 200 OK
Set-Cookie: session=abc123; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=3600
```

```http title="Later request from the browser"
GET /account HTTP/1.1
Host: app.example.com
Cookie: session=abc123
```

Each attribute controls one risk. See [[b3-cookie-attributes]].

- **`Expires` / `Max-Age`** set the lifetime. Without either, it is a **session cookie** deleted when the browser session ends (browsers that restore sessions may keep them). `Max-Age` wins if both are present. See [[b3-cookie-max-age-expires]].
- **`Domain`** and **`Path`** set which requests carry it. Without `Domain`, the cookie is **host-only**: sent only to the exact host that set it. With `Domain=example.com`, it goes to every subdomain — broader, not narrower. See [[b3-cookie-domain-path]].
- **`Secure`** sends the cookie only over HTTPS, so it cannot leak on plain HTTP. See [[b3-cookie-secure]].
- **`HttpOnly`** hides the cookie from `document.cookie` and other JS APIs. An XSS script cannot steal it — though it can still *use* it by making requests from the page. See [[b3-cookie-httponly]].
- **`SameSite`** controls whether the cookie is sent on cross-site requests. `Strict`: never. `Lax`: only on top-level navigations with safe methods such as clicking a link (`GET`). `None`: always, and requires `Secure`. Chromium treats cookies with no `SameSite` as `Lax`. This is the main built-in CSRF defence. See [[b3-cookie-samesite]].

Cookie name prefixes add guarantees: a `__Host-` cookie must be `Secure`, have `Path=/` and no `Domain`, so a subdomain cannot overwrite it. `__Secure-` requires `Secure`.

Every matching request carries every matching cookie, including requests for images and scripts on the same domain. Large or many cookies add bytes to every request — one reason static assets are often served from a cookieless domain.

**Third-party cookies** — cookies set by a domain other than the site in the address bar, typically by embedded iframes or ads — are blocked by default in Safari and Firefox (Firefox partitions them per top-level site). Chrome had planned to phase them out but in 2025 announced it would keep them and let users choose; check the current state before relying on them. Partitioned cookies (CHIPS, the `Partitioned` attribute) give embeds a separate jar per top-level site. See [[b3-third-party-cookies]].

## localStorage {#localstorage}

`localStorage` is a per-origin key/value store of **strings** that persists across tabs, reloads and browser restarts until the site or the user clears it.

```js
localStorage.setItem('theme', 'dark');
localStorage.getItem('theme');      // 'dark'
localStorage.removeItem('theme');
localStorage.clear();               // everything for this origin
```

All tabs on the same origin share it. When one tab changes a value, other tabs of that origin receive a `storage` event — useful for logging out every tab at once. The tab that made the change does not receive the event. See [[b3-storage-events]].

The API is **synchronous**: reads and writes block the main thread. Small values are fast, but storing large JSON blobs on every keystroke can cause jank; IndexedDB is the asynchronous, larger alternative ([[b3-idb-vs-localstorage]]). Writes beyond the quota throw a `QuotaExceededError` `DOMException`, so wrap writes in `try/catch`. In some private-browsing modes the quota is very small or storage is cleared at the end of the session.

## sessionStorage {#sessionstorage}

`sessionStorage` has the same API but a narrower scope: one origin **within one top-level browsing context** (a tab or window).

- Reloading the page keeps the data. Restoring a closed tab (Ctrl+Shift+T) usually restores it too.
- Opening the same URL in a new tab starts with empty `sessionStorage`.
- Duplicating a tab, or opening a link with `window.open` from the page, **copies** the current contents into the new tab; after that they are independent.
- Iframes of the same origin inside the tab share the tab's `sessionStorage`.

That makes it a good fit for per-tab state such as a multi-step form in progress, and a poor fit for login state, because users expect to stay logged in when they open a second tab. See [[b3-sessionstorage-lifecycle]].

## Worked example: storing structured values

Web Storage only stores strings. Anything else is converted with `String()`, which loses information silently. The program below uses a small in-memory stand-in with the same conversion rule, because `localStorage` is not available in Node; the conversions are the same in a browser.

```js title="storage-strings.js"
// Web Storage only holds strings; values are converted with String().
const store = new Map();
const storage = {
  setItem: (k, v) => store.set(k, String(v)),
  getItem: (k) => (store.has(k) ? store.get(k) : null),
};

storage.setItem('count', 5);
storage.setItem('user', { name: 'Ada' });
storage.setItem('flags', [true, false]);

console.log(typeof storage.getItem('count'), storage.getItem('count'));
console.log(storage.getItem('user'));
console.log(storage.getItem('flags'));
console.log(storage.getItem('missing'));

storage.setItem('user', JSON.stringify({ name: 'Ada' }));
console.log(JSON.parse(storage.getItem('user')).name);
```

```output
string 5
[object Object]
true,false
null
Ada
```

The number comes back as the string `'5'`, so `getItem('count') + 1` would give `'51'`. The object is stored as the useless text `[object Object]`. A missing key returns `null`, not `undefined`. The fix is to serialise with `JSON.stringify` and parse on the way out — and to wrap `JSON.parse` in `try/catch`, because another version of your app (or a user) may have stored something that is not valid JSON. `Date` values become ISO strings and `Map`/`Set` become `{}`, so convert them explicitly. See [[b3-storage-serialization]].

```quiz
Q: A user opens your app in tab A, logs in, and stores a token in `sessionStorage`. They then open your app's URL in a new tab B by typing it. What does tab B see?
- [ ] The same token, because storage is per origin
- [x] Nothing, because sessionStorage is per tab and a new tab starts empty
- [ ] A copy of the token, because new tabs inherit storage
- [ ] An error
> sessionStorage is scoped to the origin and the top-level tab. Only tabs created by duplicating or opening from tab A start with a copy.

Q: Which cookie attribute prevents a successful XSS script from reading the session cookie value?
- [ ] `Secure`
- [ ] `SameSite=Strict`
- [x] `HttpOnly`
- [ ] `Max-Age`
> `HttpOnly` hides the cookie from JavaScript. `Secure` controls HTTPS-only transport and `SameSite` controls cross-site sending; neither stops page script from reading `document.cookie`.
```

## Where should the auth token go?

This is the follow-up every interviewer asks. Weigh the two main attacks ([[b3-interview-xss-csrf]]).

**Cross-Site Scripting (XSS)** — an attacker gets JavaScript running in your page. Anything in `localStorage`, `sessionStorage` or a non-`HttpOnly` cookie can be read and sent to the attacker's server, where it can be replayed from anywhere until it expires. An `HttpOnly` cookie cannot be read, so the attacker is limited to acting *through* the victim's open page while it stays open. XSS is still catastrophic, but `HttpOnly` limits the damage.

**Cross-Site Request Forgery (CSRF)** — another site makes the victim's browser send a request. Cookies are attached automatically, so cookie-based sessions are exposed; tokens in Web Storage are not, because the attacker's site cannot read them to add an `Authorization` header. `SameSite=Lax` or `Strict` largely closes this, and CSRF tokens close the rest. See [[b3-csrf-samesite-defense]].

The common recommendation, therefore, is a **session identifier in a `Secure; HttpOnly; SameSite=Lax` cookie** (or `__Host-` prefixed), plus CSRF protection for state-changing requests, plus a strict Content Security Policy against XSS. Single-page apps that must call APIs on another site with bearer tokens often keep a short-lived access token in memory (a JavaScript variable, lost on reload) and refresh it with an `HttpOnly` refresh cookie. Putting a long-lived token in `localStorage` is simple but turns any XSS into a stolen account.

> [!WARNING] No storage defeats XSS
> `HttpOnly` stops token theft, not abuse. Code injected into your page can still call your API with the user's cookies. Preventing XSS — output encoding, avoiding `innerHTML`, CSP — remains the real defence. See [[b3-storage-security]].

## In real systems

Server-rendered apps (Rails, Django, Spring) use `HttpOnly` session cookies by default. Analytics and A/B testing tools set first-party cookies from JavaScript to recognise returning visitors. `localStorage` holds user preferences, feature-flag caches, and drafts; frameworks such as React Query or Redux Persist can persist cache state to it. Banking and admin consoles sometimes use `sessionStorage` deliberately so state disappears when the tab closes. The Application panel in DevTools shows all three, lets you edit them, and lists each cookie's attributes ([[b3-devtools-application]]).

## Trade-offs and alternatives

Cookies give server visibility and `HttpOnly` protection but cost bandwidth on every request and need CSRF defences. Web Storage is simple and larger but synchronous, string-only, and fully exposed to XSS. **IndexedDB** stores structured data and binary blobs asynchronously with much larger quotas, and works in workers — the right choice for offline data. The **Cache API** stores request/response pairs for service workers. In-memory variables are the safest place for a short-lived token but do not survive a reload. The asynchronous **Cookie Store API** (`cookieStore.get/set`) is supported in Chromium and recent Safari and Firefox versions; feature-detect it. See [[b3-cookie-storage-api]] and [[b3-storage-quota]].

## Common mistakes

> [!MISTAKE] Storing objects without JSON
> `setItem('user', obj)` stores `"[object Object]"`. Always `JSON.stringify`, and parse defensively.

**Assuming `Domain=` restricts a cookie.** Setting `Domain=example.com` widens the cookie to all subdomains; omit it for host-only cookies.

**Using sessionStorage for login.** Users lose their session in every new tab.

**Expecting the `storage` event in the same tab.** It fires only in *other* same-origin documents.

**Ignoring quota errors.** `setItem` can throw; unhandled, it breaks the feature that tried to save.

**Putting secrets in `localStorage` "because it's per origin".** Same-origin scope does not protect against scripts running *in* your origin.

## Interview perspective

> [!INTERVIEW] A strong comparison
> "Cookies are sent automatically with matching requests, about 4 KB each, can be `HttpOnly`, `Secure` and `SameSite`, and live until they expire. `localStorage` is about 5 MB per origin, shared across tabs, persists until cleared, never sent to the server, and fully readable by JS. `sessionStorage` is the same but per tab and cleared when the tab closes. For sessions I prefer an `HttpOnly`, `Secure`, `SameSite=Lax` cookie with CSRF protection, because it can't be read by XSS; tokens in Web Storage are CSRF-safe but stolen by any XSS."

Follow-ups: *Can a server read `localStorage`?* (No, only what the page sends.) *How do you sync logout across tabs?* (`storage` event or `BroadcastChannel`.) *Why is `SameSite=None` required to be `Secure`?* (Browsers enforce it so cross-site cookies never travel over plain HTTP.)

## Practice

1. Write the `Set-Cookie` header for a session cookie that only the exact host can receive, only over HTTPS, hidden from JS, sent on top-level link navigations but not cross-site `POST`s.
2. Build a small `safeStorage` wrapper with `get(key, fallback)` and `set(key, value)` that serialises with JSON and handles parse and quota errors.
3. Explain what happens to a `sessionStorage` cart when the user middle-clicks a link to open a product in a new tab.
4. Argue for and against keeping a 15-minute access token in `localStorage`.

## Quick revision {#quick-revision}

- Cookies: sent with requests, ~4 KB, `Expires`/`Max-Age`, `Domain`/`Path`, `Secure`, `HttpOnly`, `SameSite`.
- No `Domain` = host-only; `Domain=` widens to subdomains. `SameSite=None` needs `Secure`; default is `Lax` in Chromium.
- `localStorage`: per origin, ~5 MiB, persistent, shared across tabs, sync, strings only, `storage` event in other tabs.
- `sessionStorage`: per origin per tab, survives reload, cleared on tab close, copied on duplicate.
- Store JSON; missing keys return `null`; writes may throw `QuotaExceededError`.
- Auth: `HttpOnly` cookie resists XSS theft but needs CSRF defence; Web Storage resists CSRF but is exposed to XSS.
- IndexedDB for large or structured data; memory for short-lived tokens.

## Key takeaways {#key-takeaways}

- The three mechanisms differ mainly in whether data is sent to the server, who can read it, and how long it lives.
- Cookies suit server sessions because `HttpOnly` hides them from scripts; `SameSite` and CSRF tokens handle the cost of automatic sending.
- `localStorage` is for non-sensitive, persistent client data; `sessionStorage` is for per-tab, temporary state.
- Web Storage only holds strings and blocks the main thread, so serialise carefully and keep values small.
- No storage choice makes XSS harmless; prevent XSS first, then choose storage to limit the damage.
