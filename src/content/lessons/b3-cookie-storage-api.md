---
summary: The Cookie Store API is the modern, promise-based way to read and write cookies from JavaScript, with structured results, change events and service worker support. You will learn its methods, defaults and limits, and when to use it instead of document.cookie.
difficulty: intermediate
minutes: 25
objectives:
  - Read, write and delete cookies with cookieStore.get, set and delete
  - Explain how the API's defaults differ from document.cookie
  - React to cookie changes with the change event and in a service worker
  - Decide when the API is available and how to fall back
---

## Introduction

[[b3-document-cookie]] gives you one string to parse, writes through a header-shaped string, blocks the main thread, offers no way to know when a cookie changes, and does not exist in service workers. The **Cookie Store API** replaces it with an object, `cookieStore`, whose methods return promises and whose results are plain objects.

It does **not** change what scripts may do: HttpOnly cookies are still invisible, and the same `Domain`, `Path`, `Secure` and `SameSite` rules from [[b3-cookies]] apply. It is only a better interface.

## Before you start

- [[b3-document-cookie]] — the older interface and its problems.
- [[b3-service-workers]] — for the service worker section.
- Promises and `async`/`await`.

## The intuition

Think of `document.cookie` as a clerk who, when asked "what cookies do I have?", reads out one long sentence, and who, when handed a note, files it without saying whether it was accepted. The Cookie Store API is a clerk who hands you a form for each cookie, tells you clearly when a request is rejected, and phones you when something in the drawer changes. The drawer — the browser's cookie jar — is the same in both cases, and the clerk still refuses to show you anything marked HttpOnly.

## Why asynchronous matters

In modern browsers the cookie jar is not owned by the page. Chromium keeps it in the network service, a separate process, because the network stack needs cookies for every request. Firefox and Safari have similar process splits. A synchronous `document.cookie` read therefore has to block the page's main thread while it asks another process for the current cookies, or keep a cached copy and accept staleness. Neither is ideal: blocking costs frame time ([[b3-frame-budget]]), and caching can return stale values after a `Set-Cookie` response arrived.

A promise-based API lets the browser send the request to the network process and resume your code when the answer arrives, without freezing rendering or input handling. It also makes the API usable in service workers, which are forbidden from synchronous blocking APIs. That design choice is the main reason the Cookie Store API exists, not only convenience.

## Availability

The API needs a **secure context** (HTTPS or `localhost`). It shipped in Chrome and Edge 87, Safari 18.4 and Firefox 140. Feature-detect before use:

```js
if ('cookieStore' in globalThis) {
  // use cookieStore
} else {
  // fall back to document.cookie helpers
}
```

All examples on this page are browser-only and were not run here; outputs describe documented behaviour.

## Reading

```js
const c = await cookieStore.get('theme');
console.log(c);
// { name: 'theme', value: 'dark', domain: null, path: '/', expires: 1795000000000,
//   secure: true, sameSite: 'lax', partitioned: false }

const all = await cookieStore.getAll();   // every script-visible cookie for this URL
console.log(all.map(c => c.name));        // ['theme', 'banner']
```

`get` resolves to `null` when the cookie does not exist — no string parsing, no prefix-matching bugs. Unlike `document.cookie`, results include attributes such as `path` and `expires` (milliseconds since the epoch). Browsers differ in how many attributes they fill in; Chrome reports the most. `domain` is `null` for a host-only cookie.

## Writing and deleting

```js
await cookieStore.set('theme', 'dark');

await cookieStore.set({
  name: 'banner',
  value: 'closed',
  expires: Date.now() + 30 * 24 * 60 * 60 * 1000, // 30 days, in ms
  sameSite: 'lax',
});

await cookieStore.delete('banner');
```

Note the different defaults from `document.cookie`. `path` defaults to `'/'`, not the page's directory. `sameSite` defaults to `'strict'`. Cookies are always `Secure`. `expires` is a timestamp in milliseconds (there is no `maxAge` option); omitting it creates a session cookie. `delete` takes a name or an object with `name`, `path`, `domain` and `partitioned`; as with headers, these must match the cookie you mean to delete.

Promises reject for invalid input — for example a name starting with `__Host-` combined with a `domain` — which turns silent failures into errors you can catch:

```js
try {
  await cookieStore.set({ name: '__Host-x', value: '1', domain: location.hostname });
} catch (e) {
  console.log(e.name); // 'TypeError'
}
```

## Listening for changes

```js
cookieStore.addEventListener('change', event => {
  for (const c of event.changed) console.log('set', c.name, c.value);
  for (const c of event.deleted) console.log('deleted', c.name);
});
```

The event fires for changes from scripts *and* from `Set-Cookie` responses, for cookies visible to this page. That makes it easy to react when another tab logs out (if a readable "logged-in" marker cookie is removed) without polling `document.cookie` on a timer.

## In service workers

Service workers cannot use `document.cookie`, but they have `cookieStore` and a subscription mechanism for changes even while no page is open:

```js title="sw.js"
self.addEventListener('activate', event => {
  event.waitUntil(self.registration.cookies.subscribe([{ name: 'session_marker', url: '/' }]));
});

self.addEventListener('cookiechange', event => {
  if (event.deleted.some(c => c.name === 'session_marker')) {
    event.waitUntil(caches.delete('user-data')); // clear per-user cache on logout
  }
});
```

Subscriptions and `cookiechange` are supported in Chromium; check other browsers before relying on them.

## Trade-offs

| | `document.cookie` | Cookie Store API |
|---|---|---|
| Style | Synchronous string | Promises, objects |
| Default path | Page directory | `/` |
| Change notifications | None | `change` event, SW `cookiechange` |
| Workers | No | Service workers |
| Errors | Silent | Rejected promises |
| Support | Everywhere | Recent browsers, secure contexts only |

Use the Cookie Store API when it is available and your code reads cookies often or needs change events; keep a `document.cookie` fallback for older browsers. For data that the server does not need, prefer [[b3-web-storage]] over cookies entirely.

## Common mistakes

> [!MISTAKE] Expecting HttpOnly cookies
> `cookieStore.get('sid')` returns `null` for an HttpOnly session cookie, exactly like `document.cookie`.

- **Passing seconds to `expires`.** It takes milliseconds since the epoch.
- **Forgetting `await`**, then reading a cookie before the write finished.
- **Using it on `http://` pages**, where `cookieStore` is undefined.

## Interview perspective

If asked how to detect a logout in another tab, mention the `change` event on a readable marker cookie (or `BroadcastChannel`/storage events). If asked about `document.cookie` drawbacks, name the Cookie Store API as the modern answer and its default `SameSite=Strict`, `Path=/`.

```quiz
Q: What does `await cookieStore.get('sid')` return when `sid` exists but is HttpOnly?
- [ ] The cookie object with an `httpOnly: true` flag
- [x] `null`
- [ ] A rejected promise
- [ ] The value, since the API runs in a privileged context
> The API has the same visibility as `document.cookie`; HttpOnly cookies do not exist for scripts.
```

```quiz
Q: `cookieStore.set('a', '1')` on `/settings/profile` creates a cookie with which path?
- [ ] `/settings`
- [x] `/`
- [ ] `/settings/profile`
- [ ] No path; it is sent everywhere
> Unlike `document.cookie`, whose default is the page's directory (`/settings`), the Cookie Store API defaults `path` to `/`.
```

## Practice

1. Rewrite the `getCookie`/`setCookie` helpers from [[b3-document-cookie]] with feature detection and a Cookie Store path.
2. Show a toast in every open tab when a `theme` cookie changes.
3. In a service worker, clear cached API responses when a marker cookie is deleted.

## Quick revision {#quick-revision}

- `cookieStore.get(name)`, `getAll()`, `set(name, value | options)`, `delete(name | options)` — all return promises.
- Secure contexts only; Chrome 87, Safari 18.4, Firefox 140.
- Defaults: `path: '/'`, `sameSite: 'strict'`, always `Secure`; `expires` in ms, none = session cookie.
- HttpOnly cookies remain invisible.
- `change` event with `changed`/`deleted`; service workers use `registration.cookies.subscribe` and `cookiechange`.

## Key takeaways {#key-takeaways}

- The Cookie Store API is a better interface, not a new permission.
- Structured results and rejected promises remove whole classes of parsing and silent-failure bugs.
- Its defaults are safer than `document.cookie`'s, so do not assume they match.
- Change events let pages and service workers react to logins and logouts.
- Feature-detect and keep a fallback until all your target browsers support it.
