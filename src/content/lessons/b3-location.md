---
summary: The location object is the live, writable view of the current page's URL. You will learn how a URL breaks into href, origin, pathname, search and hash, which changes reload the page and which do not, and when to use assign, replace or reload — including how to redirect safely.
difficulty: beginner
minutes: 35
objectives:
  - Break a URL into the parts location exposes and read query parameters with URLSearchParams
  - Predict which location changes start a navigation and which only change the fragment
  - Choose between location.assign, location.replace and location.reload based on their effect on history
  - Validate redirect targets to prevent open redirects and javascript URLs
  - Compare location-based navigation with the History API used by single-page apps
---

## Introduction

Every page is loaded from a URL, and scripts constantly need pieces of it. A search page reads `?q=shoes`. A docs site reads `#installation` to scroll to a heading. A login page reads `?next=/account` and later sends the user there. A "log out" button moves the user to `/login` and should stop Back from returning to the private page.

The **`location`** object handles all of this. It is a live view of the current document's URL: reading its properties gives you URL parts, and writing them — or calling its three methods — tells the browser to go somewhere. It is reachable as `window.location` and `document.location` (the same object), and, because `window` is the global object, simply as `location`.

The power to navigate is also why `location` appears in security reviews: a URL taken from user input and handed to `location` is a classic open redirect, or worse.

## Before you start

- **URL structure** — scheme, host, path, query and fragment. See [[b3-url-components]].
- **What happens on navigation** — the browser unloads the page and loads a new one. See [[b3-url-navigation]].
- **The BOM** — where `location` sits beside `history`. See [[b3-bom]].
- **Origins** — scheme plus host plus port. See [[b3-same-origin]].

## The intuition

`location` is the address bar, made programmable. Reading it is like looking at the address bar. Typing a new address and pressing Enter is `location.assign()`. Typing over the address so that Back does not return to the old one is `location.replace()`. Pressing the refresh button is `location.reload()`. Editing only the part after `#` jumps within the same page without reloading — exactly what happens when you click a table-of-contents link.

The analogy stops at one point: assigning to `location` does not stop your script. The navigation starts in the background, and the current page keeps running code until it is actually unloaded.

## href / origin / pathname / search / hash {#b3-location-properties}

**Location properties** are the parts of the current page's URL, each exposed as a string on the `location` object. They are the same parts the standard `URL` class exposes, so the examples below use `new URL(...)` — that lets them run anywhere, including Node — and everything shown applies to `location` on a page with that address.

```js title="url-parts.js"
// URL exposes the same parts as window.location, so we can study them anywhere.
const u = new URL('https://user:pw@shop.example.com:8443/cart/items?page=2&sort=price#summary');

console.log(u.href);
console.log(u.protocol);
console.log(u.username, u.password);
console.log(u.host);
console.log(u.hostname);
console.log(u.port);
console.log(u.origin);
console.log(u.pathname);
console.log(u.search);
console.log(u.hash);
```

```output
https://user:pw@shop.example.com:8443/cart/items?page=2&sort=price#summary
https:
user pw
shop.example.com:8443
shop.example.com
8443
https://shop.example.com:8443
/cart/items
?page=2&sort=price
#summary
```

Map each line to its meaning:

| Property | Value here | Meaning |
|---|---|---|
| `href` | the whole URL | The full address; `location.toString()` returns the same |
| `protocol` | `https:` | Scheme, **with** the trailing colon |
| `host` | `shop.example.com:8443` | Hostname plus port (port omitted when it is the default) |
| `hostname` | `shop.example.com` | Host without port |
| `port` | `8443` | Port as a string; `""` for the scheme's default |
| `origin` | `https://shop.example.com:8443` | Scheme + host + port — the security boundary. Read-only |
| `pathname` | `/cart/items` | The path, always starting with `/` for web URLs |
| `search` | `?page=2&sort=price` | The query string, **with** its `?` |
| `hash` | `#summary` | The fragment, **with** its `#` |

`username` and `password` exist on `URL` but **not on `Location`** — browsers strip or block credentials in page URLs, and `location` never exposes them. `location` also has `ancestorOrigins` in Chromium and Safari: a list of the origins of the frames containing this one.

A few details from the output are easy to get wrong. The separators are included: `protocol` ends with `:`, `search` starts with `?`, `hash` starts with `#`. When a part is empty, the property is the empty string, not `"?"` or `"#"`. And default ports disappear:

```js title="url-edge-cases.js"
const u = new URL('https://example.com/search?q=red+shoes&size=9&size=10');

const params = new URLSearchParams(u.search);
console.log(params.get('q'));
console.log(params.getAll('size'));
console.log(params.get('colour'));

// Default ports are normalised away.
console.log(new URL('https://example.com:443/').port === '');
console.log(new URL('https://example.com:443/').origin);

// Setting one part re-serialises the whole URL.
u.searchParams.set('page', '2');
u.hash = 'results';
console.log(u.href);

// Empty search and hash are empty strings, not '?' or '#'.
const bare = new URL('https://example.com/a?#');
console.log(JSON.stringify(bare.search), JSON.stringify(bare.hash));
```

```output
red shoes
[ '9', '10' ]
null
true
https://example.com
https://example.com/search?q=red+shoes&size=9&size=10&page=2#results
"" ""
```

### Reading query parameters

Never split `location.search` by hand. `new URLSearchParams(location.search)` decodes percent-escapes and `+` as a space (`red+shoes` became `red shoes` above), handles repeated keys with `getAll`, and returns `null` for missing keys. Details live in [[b3-urlsearchparams]].

### Writing properties

`location`'s properties are writable (except `origin`), and writing one **navigates** to the resulting URL:

| Assignment | Effect |
|---|---|
| `location.href = '/login'` | Full navigation to `/login` (same as `assign`) |
| `location = '/login'` | Same — assigning to `window.location` sets `href` |
| `location.pathname = '/help'` | Navigation to `/help`, keeping the scheme, host and port |
| `location.search = '?page=3'` | Navigation: the page reloads with the new query |
| `location.hash = 'faq'` | **No reload**: scrolls to `id="faq"`, adds a history entry, fires `hashchange` |

Only the fragment is special. The fragment is never sent to the server, so changing it does not need a new document; the browser scrolls to the matching element and fires `hashchange` on `window`. That property is what early single-page apps used for routing (`/#/users/7`) before the History API existed, and some still do because it needs no server configuration.

By contrast, a single-character change to `search` reloads the whole page. To update the query string without a reload, use `history.pushState` or `replaceState` with the new URL, as single-page routers do ([[b3-history-api]]).

### Location versus URL

Both expose the same parts, but they are different kinds of object. A `URL` is a plain value you create, edit and pass around; editing it changes nothing in the browser. `location` is bound to the browsing context; editing it navigates. The usual pattern combines them: copy `location.href` into a `URL`, change what you need, then navigate once.

```js title="update-query.js"
const next = new URL(location.href);
next.searchParams.set('page', '3');
next.searchParams.delete('debug');
location.assign(next); // one navigation, with a correctly encoded query
```

## assign / replace / reload {#b3-location-assign-replace}

**`location.assign(url)`**, **`location.replace(url)`** and **`location.reload()`** are the three methods that start a navigation from script. `assign` and `replace` both load a new URL; they differ only in what they do to the tab's **session history** — the list of entries Back and Forward move through. `reload` loads the current URL again.

### assign and replace

Picture the history of a tab that visited `/home` and is now on `/cart`:

| Call on `/cart` | History afterwards | What Back does |
|---|---|---|
| `location.assign('/checkout')` | `/home`, `/cart`, **`/checkout`** | Returns to `/cart` |
| `location.replace('/checkout')` | `/home`, **`/checkout`** | Returns to `/home` |

`assign` **adds** an entry; it is the scripted equivalent of clicking a link, and `location.href = url` does exactly the same. `replace` **overwrites** the current entry, so the page you leave can no longer be reached with Back.

Use `replace` whenever going back to the current page would be wrong or pointless:

- **Redirect pages**: an old URL that forwards to a new one. With `assign`, Back lands on the redirect page, which immediately forwards again — the user is trapped.
- **After logging out**: replace the private page so Back does not show cached private content (the server must still reject the session; history is not a security boundary).
- **After a form completes** a one-time step that should not be revisited.

Use `assign` (or a plain link) for ordinary navigation, where the user expects Back to work.

### reload

`location.reload()` reloads the current document, like the browser's refresh button. The browser may revalidate cached resources, and if the page was the result of a `POST`, it asks the user before re-submitting the form. Firefox historically accepted `reload(true)` to force a network fetch; that argument is non-standard and ignored by other browsers. Modern apps rarely need `reload`: re-fetching data and re-rendering is faster and keeps client state. It remains useful after a service-worker update, or as a last-resort recovery from an unrecoverable error.

### Navigation is asynchronous

Calling any of these methods does **not** stop your script:

```js title="redirect-then-continue.js"
function requireLogin(user) {
  if (!user) {
    location.replace('/login');
    // Without this return, the code below still runs on the old page.
    return;
  }
  renderDashboard(user);
}
```

The navigation is queued and the current page keeps executing until the browser actually unloads it. Forgetting the `return` means the dashboard renders, maybe sends requests with a missing user, and only then does the page change.

### Relative URLs and cross-origin windows

Relative arguments resolve against the document's base URL: on `https://example.com/docs/intro`, `assign('setup')` goes to `/docs/setup` and `assign('/setup')` goes to `/setup`. You may also navigate *other* windows you hold a reference to — `iframe.contentWindow.location.replace(url)` or `popup.location.href = url` — even when they are cross-origin. Reading a cross-origin window's location, however, throws a `SecurityError`.

### Safe redirects

Login pages often accept a `?next=` parameter and redirect there after sign-in. If the value goes straight into `location.assign`, an attacker can send a victim a link to your real login page that ends at a phishing site — an **open redirect** ([[b3-open-redirect]]). Worse, a value like `javascript:fetch(...)` passed to `location.href` *runs as script on your page*: a DOM-based cross-site scripting (XSS) bug ([[b3-xss-dom-based]]).

The fix is to resolve the value as a URL and allow only your own origin:

```js title="safe-redirect.js"
// Decide whether a ?next= value is safe to pass to location.assign().
function safeRedirectTarget(next, currentOrigin) {
  let target;
  try {
    // Resolving against our origin turns '/account' into a full URL.
    target = new URL(next, currentOrigin);
  } catch {
    return '/';
  }
  // Only same-origin http(s) destinations are allowed.
  if (target.origin !== currentOrigin) return '/';
  return target.pathname + target.search + target.hash;
}

const origin = 'https://app.example.com';
for (const next of [
  '/account?tab=billing',
  'https://evil.example.net/login',
  '//evil.example.net',
  'javascript:alert(1)',
  '/\\evil.example.net',
]) {
  console.log(JSON.stringify(next), '->', safeRedirectTarget(next, origin));
}
```

```output
"/account?tab=billing" -> /account?tab=billing
"https://evil.example.net/login" -> /
"//evil.example.net" -> /
"javascript:alert(1)" -> /
"/\\evil.example.net" -> /
```

Each rejected case is a real attack shape. A full URL to another site is the obvious one. `//evil.example.net` is a **protocol-relative** URL: it looks like a path but resolves to another host. `javascript:` URLs have the opaque origin `"null"`, so they fail the origin check. And `/\evil.example.net` exploits the URL parser treating `\` like `/` in web URLs, turning it into `//evil.example.net`. String checks such as `next.startsWith('/')` accept two of these; comparing parsed origins rejects them all. In a page you would call `safeRedirectTarget(params.get('next'), location.origin)`.

## How it works internally

`Location` is an unusual object. Its properties are marked **unforgeable** in the HTML standard: they are defined on the object itself and cannot be redefined or deleted, so a malicious script cannot replace `location.href` with a fake getter to fool other code. `window.location` itself cannot be replaced either — assigning to it navigates instead.

When you assign a URL, the browser parses it relative to the document's base URL, checks that the navigation is allowed (sandboxed iframes, for example, may forbid navigating the top window), and starts the same navigation process as a link click: unload handlers, a request, a new document. For a fragment-only change it skips all of that and performs a **fragment navigation**: update the URL, add a history entry, scroll, fire `hashchange`.

## In real systems

- **Search and listing pages** read filters from `location.search` so URLs are shareable, and update them with `history.replaceState` to avoid reloads.
- **Authentication flows** use `location.replace` for redirects and validate `next` parameters against the origin.
- **Documentation sites** rely on `location.hash` and `hashchange` for in-page navigation.
- **Error boundaries** offer a "Reload" button that calls `location.reload()`.
- **Single-page routers** read `location` once at start-up, then use the History API for every in-app transition.

## Trade-offs and alternatives

`location` navigation is simple and always correct: the server sees a real request and the page starts fresh. The cost is a full page load — lost JavaScript state, re-downloaded HTML, a blank moment. The History API trades that simplicity for speed: `pushState` changes the URL instantly with no load, but the app must render the new view, handle `popstate`, and the server must serve deep links. Hash-based routing sits between them: no reload and no server configuration, at the price of less clean URLs and fragments that cannot also be used for in-page anchors.

## Common mistakes

- **Splitting `location.search` manually** and mishandling encoding or repeated keys. Use `URLSearchParams`.
- **Forgetting that `search` and `hash` include `?` and `#`.**
- **Expecting `location.search = ...` to update the URL without reloading.** Only `hash` avoids a reload; use `history.replaceState` otherwise.
- **Using `assign` for redirects**, which traps users in a Back loop. Use `replace`.
- **Assuming code stops after `location.assign`.** Add `return`.
- **Passing unvalidated input to `location.href`**, creating open redirects or `javascript:` XSS.

## Interview perspective

**"What is the difference between `location.assign` and `location.replace`?"** Both navigate; `assign` adds a session-history entry so Back returns, `replace` overwrites the current entry so it does not. Give a redirect or logout example.

**"How do you change the URL without reloading?"** Change `location.hash` (fires `hashchange`), or use `history.pushState`/`replaceState`, which is what modern routers do. Changing any other `location` part reloads.

**Follow-up: "How would you secure a `?next=` redirect?"** Parse with `new URL(next, location.origin)`, require the same origin, and fall back to a safe default. Explain why `startsWith('/')` is not enough.

```quiz
Q: The current URL is `https://example.com/products?page=1`. Which assignment changes the URL without loading a new document?
- [ ] `location.search = '?page=2'`
- [ ] `location.pathname = '/products'`
- [x] `location.hash = 'reviews'`
- [ ] `location.href = location.href`
> Only fragment changes are handled in-page: the browser scrolls, adds a history entry and fires `hashchange`. Changing `search`, `pathname` or `href` starts a real navigation; assigning `href` to the current URL (with no fragment) reloads the page.

Q: A redirect page at `/old-pricing` runs `location.assign('/pricing')`. What goes wrong?
- [ ] Nothing; `assign` and `replace` are identical
- [x] Back returns to `/old-pricing`, which redirects again, so the user cannot go back past it
- [ ] The browser blocks the navigation as a redirect loop
- [ ] The new page loses its query string
> `assign` adds a history entry, leaving the redirect page in history. `replace` would overwrite it, so Back skips it entirely.

Q: Which `next` value does a `next.startsWith('/')` check wrongly accept as a same-site path?
- [ ] `/account`
- [ ] `https://evil.example.net`
- [x] `//evil.example.net`
- [ ] `javascript:alert(1)`
> `//evil.example.net` is a protocol-relative URL: it starts with `/` but resolves to another host. Parsing it with `new URL(next, location.origin)` and comparing origins catches it.

Q: What does `location.protocol` return on `https://example.com/`?
- [ ] `https`
- [x] `https:`
- [ ] `https://`
- [ ] `HTTPS`
> The protocol property includes the trailing colon, just as `search` includes `?` and `hash` includes `#`. Comparing against `'https'` is a common bug.
```

## Practice

1. On any site, print every `location` property in the console and match each to the address bar.
2. Write `getFilters()` that reads `category`, `minPrice` and repeated `tag` parameters from `location.search`, returning numbers where appropriate and defaults for missing keys.
3. Build a two-page demo where page A redirects to page B once with `assign` and once with `replace`, and describe what Back does in each case.
4. Extend `safeRedirectTarget` to allow one extra trusted origin from a list, and add tests for upper-case hosts and an explicit `:443` port.

## Quick revision {#quick-revision}

- `location` = live, writable view of the current URL; `window.location === document.location`.
- Parts: `href`, `protocol` (with `:`), `host` (with port), `hostname`, `port` (`""` for default), `origin` (read-only), `pathname`, `search` (with `?`), `hash` (with `#`).
- No `username`/`password` on `Location` (they exist on `URL`).
- Read the query with `URLSearchParams`; build new URLs with `URL`, then navigate once.
- Writing any part navigates, except `hash`: scroll + history entry + `hashchange`, no reload.
- `assign(url)` = `href = url` = adds history entry; `replace(url)` = overwrites current entry; `reload()` = refresh (may prompt to resubmit POST).
- Navigation is async: `return` after redirecting.
- Cross-origin windows: may set location, may not read it.
- Redirect safely: `new URL(next, location.origin)`, compare origins; rejects `//host`, `javascript:`, `/\host`.

## Key takeaways {#key-takeaways}

- `location` exposes the URL in parts and navigates when you change them.
- Only fragment changes avoid a reload; use the History API for other URL changes in single-page apps.
- `assign` keeps the current page in history, `replace` removes it — pick by what Back should do.
- Script keeps running after a navigation call until the page unloads.
- Never navigate to an unvalidated URL; parse it and require your own origin.
