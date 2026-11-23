---
summary: "`document.cookie` is the original JavaScript interface to cookies: a string property whose getter returns every visible cookie and whose setter writes one cookie at a time. You will learn its odd semantics, how to read, write and delete cookies safely with it, and where its limits push you to other tools."
difficulty: beginner
minutes: 30
objectives:
  - Explain why reading and writing document.cookie behave differently
  - Write helpers that read, set and delete a cookie with correct encoding
  - Predict which cookies document.cookie can see and which it cannot
  - Debug a cookie write that silently fails
---

## Introduction

Servers set cookies with the `Set-Cookie` header (see [[b3-cookies]]). Sometimes the page itself needs to: remembering a dismissed banner, storing a theme choice the server should also see, or reading a CSRF token. Since the 1990s the browser has offered one interface for that, **`document.cookie`**.

It looks like an ordinary string property, but it is an **accessor** with two unrelated behaviours. Reading it returns all cookies the page may see, as one string. Assigning to it does not replace that string; it parses your value as a single `Set-Cookie` line and adds or updates one cookie. Most bugs with `document.cookie` come from forgetting that asymmetry.

## Before you start

- [[b3-cookies]] — what cookie attributes (`Path`, `Domain`, `Max-Age`, `SameSite`, `Secure`, `HttpOnly`) mean.
- [[b3-document-object]] — `document` and its properties.

## Reading: one string, names and values only

```js
// Browser console on a page holding three cookies (one HttpOnly)
console.log(document.cookie);
```

```output
theme=dark; banner=closed
```

This browser snippet was not run here; the output shows the documented format. Three things are worth noting:

1. Pairs are separated by `"; "` (semicolon and space).
2. **No attributes** appear. You cannot learn a cookie's expiry, path or domain from `document.cookie`.
3. **HttpOnly cookies are missing.** The session cookie exists and is sent with requests, but scripts never see it. That is the point of `HttpOnly` ([[b3-cookie-httponly]]).

The string reflects the cookies that would be sent to the *current document's URL*: cookies scoped to another path or another host are not included, and `Secure` cookies are omitted on an `http:` page.

## Writing: one cookie per assignment

```js
document.cookie = 'theme=dark; Path=/; Max-Age=31536000; SameSite=Lax; Secure';
document.cookie = 'banner=closed; Path=/';
// document.cookie now contains both, plus whatever existed before
```

Each assignment is parsed like a `Set-Cookie` header: the first `name=value` is the cookie, the rest are attributes. You cannot set two cookies in one assignment; anything after the first `;` is read as attributes. You also cannot set `HttpOnly` from script — the browser ignores such a write, because a script-created cookie that scripts cannot see makes no sense.

Defaults are the same as for `Set-Cookie`, which surprises people: without `Path`, the cookie gets the **directory of the current page**, so a write on `/settings/profile` creates a cookie only visible under `/settings`. Always pass `Path=/` unless you mean otherwise.

## Encoding values

The value may not contain `;`, `,`, whitespace or control characters unescaped; a `;` would end the value and start an attribute. The safe practice is `encodeURIComponent` on write and `decodeURIComponent` on read. The program below models `document.cookie` with a tiny fake `doc` object so it runs outside a browser; the helpers are what you would use on a real page with `document` in place of `doc`.

```js title="cookie-helpers.js"
// A minimal stand-in for document.cookie so this runs in Node
const doc = {
  _jar: new Map(),
  set cookie(s) {
    const [pair] = s.split(';');
    const i = pair.indexOf('=');
    const name = pair.slice(0, i).trim(), value = pair.slice(i + 1);
    if (/max-age=0/i.test(s)) this._jar.delete(name); else this._jar.set(name, value);
  },
  get cookie() {
    return [...this._jar].map(([n, v]) => `${n}=${v}`).join('; ');
  },
};

function getCookie(name) {
  for (const part of doc.cookie.split('; ')) {
    const i = part.indexOf('=');
    if (part.slice(0, i) === name) return decodeURIComponent(part.slice(i + 1));
  }
  return undefined;
}

function setCookie(name, value, { maxAge, path = '/', sameSite = 'Lax' } = {}) {
  let s = `${encodeURIComponent(name)}=${encodeURIComponent(value)}; Path=${path}`;
  if (maxAge !== undefined) s += `; Max-Age=${maxAge}`;
  s += `; SameSite=${sameSite}; Secure`;
  doc.cookie = s;
  return s;
}

console.log(setCookie('theme', 'dark', { maxAge: 31536000 }));
console.log(setCookie('note', 'a=b; c', {}));
console.log(doc.cookie);
console.log(getCookie('note'));
setCookie('theme', '', { maxAge: 0 });
console.log(doc.cookie);
```

```output
theme=dark; Path=/; Max-Age=31536000; SameSite=Lax; Secure
note=a%3Db%3B%20c; Path=/; SameSite=Lax; Secure
theme=dark; note=a%3Db%3B%20c
a=b; c
note=a%3Db%3B%20c
```

Walk through it. `setCookie` builds one header-shaped string; encoding turns `a=b; c` into `a%3Db%3B%20c`, so the `;` cannot be mistaken for an attribute separator. `getCookie` splits on `"; "` and compares names exactly — a substring search such as `includes('id=')` would wrongly match `sid=`. Splitting each part at the *first* `=` matters because values may contain `=`. Deletion is a write with `Max-Age=0`.

## Deleting

There is no delete method. Write the same name with an expiry in the past and the **same `Path` and `Domain`** used when it was created:

```js
document.cookie = 'theme=; Path=/; Max-Age=0';
```

If the cookie was created with `Domain=example.com`, the delete must include `Domain=example.com` too, or it targets a different cookie and the original survives. Since `document.cookie` does not reveal the original path or domain, you must know them from your own code.

## Why it is awkward

`document.cookie` is **synchronous**: reading and writing go through the browser's cookie store, which in multi-process browsers lives in the network process, so each access may block the main thread on inter-process communication. Calling it in a hot loop is a measurable cost. It returns a string you must parse yourself, gives no change notifications, and is unavailable in workers and service workers. The [[b3-cookie-storage-api]] fixes these with a promise-based, structured API.

Browser privacy features also apply: Safari caps cookies written by script at seven days of lifetime, so long-lived "remember me" state should be set by the server.

## Common mistakes

> [!MISTAKE] Treating assignment as replacement
> `document.cookie = ''` does not clear cookies; it is an invalid write that does nothing. Delete each cookie individually.

- **Forgetting `Path=/`.** Cookie visible on one page, missing on another.
- **Not encoding values.** A JSON value with `;` gets truncated.
- **Parsing with `split(';')` and no trim**, leaving leading spaces in names.
- **Expecting to read the session cookie.** If it is HttpOnly, and it should be, scripts cannot see it.

## Interview perspective

A common question is "Why can't my front end read the auth cookie?" — answer: it is HttpOnly by design, and the front end should not need it, since the browser attaches it. Follow-ups ask how to delete a cookie (same name, path, domain, `Max-Age=0`) and why `document.cookie` is a poor fit for frequent access (synchronous, string parsing, no events).

```quiz
Q: After `document.cookie = 'a=1; b=2'`, which cookies were created?
- [x] Only `a`, with an unknown attribute `b=2` ignored
- [ ] `a` and `b`
- [ ] None; the write is rejected
- [ ] One cookie named `a` with value `1; b=2`
> A write is parsed as one Set-Cookie line. Everything after the first `;` is an attribute; `b` is not a known attribute name, so it is ignored.
```

```quiz
Q: Why does `document.cookie` not show the `sid` cookie that is clearly sent on every request?
- [ ] It is a session cookie
- [x] It has the `HttpOnly` attribute
- [ ] It has `SameSite=Strict`
- [ ] It was set by the server rather than by script
> HttpOnly cookies are hidden from script while still sent on requests. Server-set cookies without HttpOnly are visible; SameSite affects sending, not visibility.
```

## Practice

1. Write `deleteCookie(name, { path, domain })` and explain why both options are needed.
2. Extend `getCookie` to return all cookies as an object.
3. A banner reappears on `/blog/post-1` after being dismissed on `/blog`. Explain why and fix the write.

## Quick revision {#quick-revision}

- Getter: `"n1=v1; n2=v2"` — visible cookies for this URL, no attributes, no HttpOnly.
- Setter: one cookie per assignment, parsed like `Set-Cookie`; cannot set HttpOnly.
- Default path is the page's directory; pass `Path=/`.
- Encode with `encodeURIComponent`; parse by splitting on `"; "` and at the first `=`.
- Delete with `Max-Age=0` plus the original path and domain.
- Synchronous, string-based, main thread only; Cookie Store API is the modern alternative.

## Key takeaways {#key-takeaways}

- `document.cookie` reads all and writes one; it is not a normal string property.
- Scripts never see HttpOnly cookies, which is exactly what protects sessions from XSS.
- Always encode values and always set `Path`.
- A delete must match the cookie's path and domain.
- For anything more than occasional access, prefer the Cookie Store API or server-set cookies.
