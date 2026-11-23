---
summary: Cookies are small by design and are copied onto every matching request. You will learn the per-cookie, per-domain and header-size limits that apply, how to measure a cookie's real size in bytes, and why oversized cookies cause silent data loss and hard-to-diagnose server errors.
difficulty: intermediate
minutes: 25
objectives:
  - State the cookie size and count limits from RFC 6265bis and how browsers apply them
  - Measure a cookie's size in bytes, including encoding overhead
  - Explain what happens when a limit is exceeded on the client and on the server
  - Choose a design that keeps cookies small
---

## Introduction

A cookie is not free storage. The browser sends every matching cookie on **every** request to that host — page loads, images, scripts, API calls. A 4 KB cookie on a page that makes 80 requests adds about 320 KB of upload, and upload bandwidth on mobile networks is often the slow direction. For that reason the standards and browsers put hard limits on cookie size and count, and servers put limits on request header size.

Knowing these limits matters because they fail **quietly**: a browser drops an oversized cookie without an error, or evicts an older cookie to make room, and the first symptom is a user who is unexpectedly logged out or a `431 Request Header Fields Too Large` response.

## Before you start

- [[b3-cookies]] — what a cookie and its attributes are.
- [[b3-document-cookie]] — writing cookies from script.

## The limits

**RFC 6265bis**, the current revision of the cookie specification, sets limits that browsers must at least support, and in practice they enforce close to these numbers:

| Limit | Value | What happens when exceeded |
|---|---|---|
| Name + value of one cookie | 4096 bytes | Cookie is ignored (not stored) |
| One attribute value (for example `Path`) | 1024 bytes | That attribute is ignored |
| Cookies per domain | at least 50; Chrome allows 180 | Oldest/least recently used cookies evicted |
| Cookies in total | at least 3000 | Browser-wide eviction |

The per-domain count is where browsers differ most, and exact numbers change between versions, so do not design to the maximum. The **4096-byte limit covers name plus value** in current Chrome and Firefox (older RFC 6265 text allowed counting attributes too). Limits are in **bytes**, not characters: `"é"` is two bytes in UTF-8 and `"€"` is three, and percent-encoding inflates them further.

Eviction is the dangerous part. When a domain reaches its count limit, the browser deletes older cookies to fit the new one. If marketing scripts write dozens of cookies on your domain, your session cookie can be the one that goes. Chrome evicts by priority and recency, and it avoids evicting `Secure` cookies before non-secure ones, but you should not rely on details.

## Server-side header limits

The browser can hold up to 180 cookies of 4 KB each, but servers refuse such requests long before. The `Cookie` header is one request header, and web servers cap header sizes:

| Server | Default limit |
|---|---|
| Node.js `http` | 16 KB total for all headers |
| nginx | `large_client_header_buffers 4 8k` (a single header line over 8 KB fails) |
| Apache httpd | `LimitRequestFieldSize 8190` bytes per header |

These defaults can be configured and differ across CDNs and load balancers. Exceeding them gives `400 Bad Request` or `431 Request Header Fields Too Large`, and because the cookie is sent on every request, the user cannot load *any* page until the cookies are cleared. This is a classic production incident: a feature adds a few hundred bytes to a cookie, and a subset of users with many other cookies on the domain suddenly see errors.

## Measuring a cookie in bytes

```js title="cookie-bytes.js"
const bytes = s => new TextEncoder().encode(s).length;

const name = 'prefs';
const value = JSON.stringify({ theme: 'dark', city: 'Zürich' });

console.log(value.length, bytes(value), bytes(encodeURIComponent(value)));
console.log(bytes(name) + bytes(encodeURIComponent(value)));
console.log(bytes('€'), encodeURIComponent('€'));
```

```output
32 33 63
68
3 %E2%82%AC
```

The JSON string is 32 characters but 33 bytes, because `ü` takes two bytes in UTF-8. After `encodeURIComponent` (needed because JSON contains `"`, `,` and `{`), it is 63 bytes — nearly double. `€` becomes nine ASCII bytes once percent-encoded. So the budget you have for data is much smaller than 4096 characters of JSON.

## Designing within the limits

Keep cookies for **identifiers**, not data. A random session id of 16–32 bytes points to data stored on the server, where size is not a constraint. If you need client-side data, use `localStorage` or IndexedDB ([[b3-storage-comparison]]), which are not sent on requests.

When you must store data in a cookie — for example a signed token in a stateless design — compress what you can, keep claims minimal, and watch the size. Some frameworks split large session cookies into chunks (`session.0`, `session.1`); that respects the per-cookie limit but still grows the header.

Scope cookies tightly: set `Path` and avoid `Domain` when possible, so static asset hosts and unrelated paths do not receive them. Serving static assets from a separate cookie-less domain is an older optimisation with the same goal.

## Common mistakes

> [!MISTAKE] Counting characters instead of bytes
> `value.length < 4096` is not a safe check. Measure `new TextEncoder().encode(encoded).length`.

- **Storing JSON blobs in cookies**, which grow until they break.
- **Ignoring third-party scripts' cookies** on your domain when estimating header size.
- **No monitoring of 431 errors**, so header-size incidents look like random outages.

## Interview perspective

Interviewers ask "Why not store the user's cart in a cookie?" The strong answer covers the 4 KB limit, per-request overhead, eviction risk, tampering (unsigned data) and server header limits — then proposes a session id with server-side storage or `localStorage` for non-sensitive client state.

```quiz
Q: A user suddenly gets `431 Request Header Fields Too Large` on every page of your site. What is the most likely cause?
- [ ] The response is too large for the browser
- [x] The combined `Cookie` header exceeds the server's header size limit
- [ ] One cookie exceeds 4096 bytes and the browser sent it anyway
- [ ] The user has too many tabs open
> Browsers drop single cookies above the limit instead of sending them, but many valid cookies together can exceed a server's header limit, and since they go on every request every page fails.
```

```quiz
Q: Why is `JSON.stringify(data).length` a poor measure of a cookie's size?
- [ ] JSON is always compressed by the browser
- [x] Limits are in bytes, and non-ASCII characters plus percent-encoding add bytes
- [ ] Cookie names do not count
- [ ] The limit is 4096 characters, so it is accurate
> `length` counts UTF-16 code units. UTF-8 bytes and `%XX` escapes make the stored size larger.
```

## Practice

1. Write a `setCookieSafe` helper that throws if name plus encoded value exceeds 4000 bytes.
2. Estimate the upload cost of a 1.5 KB cookie on a page making 60 same-host requests.
3. Redesign a cookie that stores the last 20 viewed product ids.

## Quick revision {#quick-revision}

- Per cookie: name + value ≤ 4096 bytes; attribute values ≤ 1024 bytes.
- Per domain: at least 50 (Chrome 180); exceeding evicts older cookies silently.
- Servers limit headers (Node 16 KB total, nginx 8 KB per header line by default) → 400/431.
- Measure bytes after encoding with `TextEncoder`.
- Store ids in cookies, data on the server or in Web Storage.

## Key takeaways {#key-takeaways}

- Cookies travel on every matching request, so their size costs bandwidth everywhere.
- Limits fail silently in the browser and loudly on the server.
- Eviction can remove your session cookie when other cookies crowd the domain.
- Keep cookies to small identifiers and scope them narrowly.
