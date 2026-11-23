---
summary: Cookies follow a security model older and looser than the same-origin policy — they ignore ports and schemes, flow between subdomains, and are sent automatically. You will learn the attacker types cookies face, why each attribute exists, the integrity weaknesses (cookie tossing), and how to design a session cookie scheme that holds up.
difficulty: advanced
minutes: 40
objectives:
  - Explain how the cookie scoping model differs from the same-origin policy
  - Identify which attacker (network, script, cross-site, related-domain) each cookie defence stops
  - Explain cookie tossing and how the __Host- prefix prevents it
  - Design a session cookie scheme with signing, rotation and server-side expiry
---

## Introduction

The **same-origin policy** isolates pages by scheme, host and port ([[b3-same-origin]]). Cookies predate it and follow different rules: a cookie for `example.com` is shared by `http://example.com`, `https://example.com:8443`, and, with `Domain`, every subdomain. Cookies also travel automatically on requests started by other sites. This lesson collects those gaps into one model, so you can reason about what an attacker can do with — or to — your cookies.

## Before you start

- [[b3-cookies]] — all cookie attributes.
- [[b3-xss]] and [[b3-csrf]] — the two main web attacks that involve cookies.

## The gaps in the model

| Same-origin policy | Cookies |
|---|---|
| Scheme is part of the origin | Scheme ignored, unless `Secure` |
| Port is part of the origin | **Port ignored** entirely |
| Subdomains are separate origins | Shared when `Domain` is set; any subdomain can *set* parent-domain cookies |
| Requests from other sites cannot read responses | Cookies are *sent* on cross-site requests unless `SameSite` |

Two properties follow. **Confidentiality** is weak: any service on the same host (any port), and any subdomain with `Domain` cookies, receives the cookie. **Integrity** is weaker: the server cannot tell who set a cookie, because the `Cookie` header carries only `name=value`. A cookie named `sid` might have come from your login handler, from a sibling subdomain, or from a plaintext response an attacker injected.

## Four attackers and their defences

| Attacker | What they can do | Defence |
|---|---|---|
| Network (Wi-Fi sniffer) | Read plaintext requests, inject plaintext responses | `Secure`, HTTPS everywhere, HSTS |
| Script (XSS) | Read `document.cookie`, act as the user | `HttpOnly`; prevent XSS with escaping and CSP |
| Cross-site page | Make the browser send requests with cookies | `SameSite`, CSRF tokens, `Origin` checks |
| Related domain (compromised or user-content subdomain) | Receive `Domain` cookies; set cookies for the parent | Host-only cookies, `__Host-` prefix, separate registrable domain for user content |

Each attribute you learned in [[b3-cookies]] covers one row. None covers all four, which is why a sound session cookie uses all of them.

## Cookie tossing and session fixation

**Cookie tossing**: an attacker controls `evil.shop.example` (a user-content subdomain, or an old forgotten marketing site). It responds with `Set-Cookie: sid=ATTACKER; Domain=shop.example; Path=/account`. The victim's browser now sends two `sid` cookies to `shop.example/account`, and the more specific path comes first. If the server takes the first one, the victim is acting in the attacker's session.

**Session fixation** is the related attack: the attacker plants a session id they know *before* login; if the server keeps the same id after the victim authenticates, the attacker shares the logged-in session.

The defences:

- Name the cookie **`__Host-sid`**. The browser only accepts `__Host-` cookies with `Secure`, `Path=/` and no `Domain`, so no subdomain can set it.
- **Rotate the session id on login** and on privilege changes, so a planted id is worthless.
- Host user content on a **separate registrable domain** (GitHub uses `githubusercontent.com`), so it is not same-site at all.

## Integrity: signing cookie values

When a cookie carries data the server trusts — a user id, a role — the user can edit it in DevTools. The fix is a **Message Authentication Code (MAC)**: the server appends an HMAC of the value computed with a secret key. On each request it recomputes the HMAC and rejects mismatches. This uses Web Crypto, available in browsers and Node.

```js title="signed-cookie.js"
const enc = new TextEncoder();

async function main() {
  const key = await crypto.subtle.importKey('raw', enc.encode('server-secret-from-env'),
    { name: 'HMAC', hash: 'SHA-256' }, false, ['sign', 'verify']);

  const toB64 = buf => btoa(String.fromCharCode(...new Uint8Array(buf)));
  const fromB64 = s => Uint8Array.from(atob(s), ch => ch.charCodeAt(0));

  async function sign(value) {
    const sig = await crypto.subtle.sign('HMAC', key, enc.encode(value));
    return `${value}.${toB64(sig)}`;
  }

  async function verify(cookieValue) {
    const i = cookieValue.lastIndexOf('.');
    if (i < 0) return null;
    const value = cookieValue.slice(0, i);
    // subtle.verify compares in constant time; === on strings would not.
    const ok = await crypto.subtle.verify('HMAC', key, fromB64(cookieValue.slice(i + 1)),
      enc.encode(value));
    return ok ? value : null;
  }

  const cookie = await sign('uid=42');
  console.log(cookie.length);
  console.log(await verify(cookie));
  console.log(await verify(cookie.replace('uid=42', 'uid=1')));
}

main();
```

```output
51
uid=42
null
```

The signature is 44 base64 characters for 32 bytes of HMAC-SHA-256, so the cookie grows to 51 bytes. Changing `uid=42` to `uid=1` invalidates the signature, so `verify` returns `null`. In a real cookie you would also base64url-encode the signature (base64 contains `+`, `/` and `=`) or percent-encode it. Signing gives **integrity, not confidentiality** — the user can still read `uid=42`. Use encryption (for example AES-GCM) if the content is secret, and prefer an opaque random id with server-side data when you can, because a signed cookie cannot be revoked before it expires.

## A robust session design

```http
Set-Cookie: __Host-sid=<128+ random bits>; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=1209600
```

On the server: store sessions with their own idle and absolute expiry; rotate the id at login; delete the server-side session on logout (expiring the cookie alone is not enough, since a stolen copy would keep working); require CSRF tokens or `Origin` checks on state-changing requests; and re-authenticate for sensitive actions. Send `Strict-Transport-Security` so plaintext requests never happen.

## Common mistakes

> [!MISTAKE] Trusting cookie values
> A cookie is user input. Never store `role=admin` unsigned; verify signatures or look the session up on the server.

- **Logging out by expiring the cookie only.** The session must be invalidated on the server.
- **Using `Domain=` for the session cookie** "to make subdomains work", which exposes it to every subdomain.
- **Assuming ports isolate cookies.** A dev tool on `:3001` receives cookies for `localhost:3000`.

## Interview perspective

Interviewers probe whether you know cookies ignore ports, how subdomains can toss cookies, and why `__Host-` exists. Structure answers by attacker type; mention rotation, server-side invalidation, and that `HttpOnly` limits but does not stop XSS.

```quiz
Q: Which measure stops a compromised sibling subdomain from overwriting your session cookie?
- [ ] `HttpOnly`
- [ ] `SameSite=Strict`
- [x] Naming it with the `__Host-` prefix
- [ ] `Max-Age=0`
> `__Host-` cookies must have no `Domain`, so a subdomain cannot set one for your host. HttpOnly limits scripts and SameSite governs cross-site sending; subdomains are same-site.
```

```quiz
Q: A cookie on `http://localhost:3000` is also sent to `http://localhost:4000`. Why?
- [x] Cookie scoping ignores ports
- [ ] Both are the same origin
- [ ] The cookie had `Domain=localhost`
- [ ] Because `SameSite=None` was set
> The origins differ (port is part of an origin), but cookies match only host and path. That is one gap between cookies and the same-origin policy.
```

## Practice

1. List each attribute of the robust session cookie above and the attacker it addresses.
2. Explain how session fixation works and the one server change that defeats it.
3. Extend `signed-cookie.js` to include an expiry timestamp in the signed value and reject expired cookies.

## Quick revision {#quick-revision}

- Cookies ignore ports and (without `Secure`) schemes; subdomains can share and set parent cookies.
- The `Cookie` header has no attributes, so the server cannot tell who set a cookie.
- Network → `Secure` + HSTS; XSS → `HttpOnly` + XSS prevention; CSRF → `SameSite` + tokens; related domain → host-only, `__Host-`.
- Rotate session ids at login; invalidate sessions server-side at logout.
- Sign (HMAC) for integrity, encrypt for confidentiality; opaque ids are simplest.

## Key takeaways {#key-takeaways}

- Cookie scope is looser than origin isolation; design as if every subdomain and port can see your cookies unless you restrict them.
- Every cookie value is untrusted input.
- Map each defence to an attacker; a session cookie needs all of them.
- `__Host-` plus id rotation closes cookie tossing and fixation.
- Real session control lives on the server.
