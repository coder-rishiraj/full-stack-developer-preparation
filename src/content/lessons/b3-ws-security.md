---
summary: WebSockets bypass several protections that ordinary HTTP requests get from the browser, so securing them is mostly the server's job. You will learn why wss:// is required, how Cross-Site WebSocket Hijacking works and how origin checks stop it, how to authenticate a connection the browser API cannot add headers to, and how to defend against malicious messages and resource exhaustion.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what wss:// protects and why ws:// is blocked on https pages
  - Describe Cross-Site WebSocket Hijacking and prevent it with an Origin allowlist
  - Choose an authentication method for a WebSocket and explain its trade-offs
  - Validate incoming messages and limit sizes, rates and connections on the server
  - Apply Content Security Policy connect-src to WebSocket URLs
---

## Introduction

A WebSocket starts as an HTTP request and then becomes a long-lived channel that carries whatever both sides send. That flexibility removes several safety nets developers are used to. The browser does not apply CORS to WebSockets. The API cannot send an `Authorization` header. Every message after the handshake bypasses the request-level middleware (authentication, rate limiting, logging) that protects your HTTP routes. And one connection can stay open for hours, through token expiry and permission changes.

So WebSocket security is mostly about deliberately rebuilding those protections on the server. This lesson covers the transport (`wss://`), the handshake (origin and authentication), the messages (validation and authorisation), and the resources (limits). It builds on the protocol in [[b3-websockets]].

## Before you start

- **WebSocket handshake** — the `Upgrade` request, the `Origin` header and the `101` response. See [[b3-ws-handshake]].
- **Same-Origin Policy and CORS** — what browsers normally block. See [[b3-same-origin]] and [[b3-cors]].
- **CSRF and cookies** — how cookies ride along on cross-site requests. See [[b3-csrf]] and [[b3-cookie-samesite]].
- **TLS** — what HTTPS encryption provides. See [[b3-https-browser]].

## The intuition

Think of a building with a guarded front door (HTTP middleware) where every visitor shows ID for every room they enter. A WebSocket is a private corridor: you check ID once at the corridor's entrance, and after that the visitor walks in and out of rooms without passing the guard again. If you check carelessly at the entrance — or never check what they carry down the corridor — the guard on the front door no longer protects you.

The analogy's limit: the "visitor" here is the user's *browser*, which may be running a hostile page. The question is not only "who is this user?" but also "which website is using this user's browser to connect?".

## Encryption: wss://

`wss://` is WebSocket over TLS — the same encryption, integrity and server authentication as HTTPS, on port 443 by default. `ws://` is plaintext: anyone on the path (public Wi-Fi, a compromised router, an ISP) can read every message and, worse, inject or modify messages, because nothing authenticates the bytes.

Browsers enforce this through **mixed content** rules: a page loaded over `https://` cannot open a `ws://` connection; the attempt fails (in current browsers, the constructor throws a `SecurityError` or the connection is blocked). Use `ws://` only for `localhost` development.

There is a practical reason too. Many corporate proxies and middleboxes mangle or drop unencrypted upgrade requests they do not understand. Inside TLS they cannot see the traffic, so `wss://` connections succeed far more reliably on real networks.

TLS protects data in transit only. It says nothing about who the *user* is or whether the connecting page is trusted — that is the rest of this lesson.

## Cross-Site WebSocket Hijacking

The browser's Same-Origin Policy stops a page on one origin from *reading* HTTP responses from another, unless CORS allows it. **WebSockets are not covered by CORS.** Any page can call `new WebSocket('wss://chat.example.com/ws')`, and the browser will connect and deliver messages to that page if the server accepts.

Now combine that with cookies. If the server authenticates the handshake with a session cookie, the browser attaches the user's cookie to the upgrade request (subject to `SameSite`) regardless of which page started it. The result is **Cross-Site WebSocket Hijacking (CSWSH)**: a malicious page the user visits opens a WebSocket to your server *as the user*, reads their private messages and sends commands in their name. It is like CSRF ([[b3-csrf]]), but worse, because the attacker can also read the responses.

```mermaid title="Cross-Site WebSocket Hijacking"
sequenceDiagram
  participant U as "User's browser on evil.example"
  participant S as "chat.example.com"
  U->>S: "GET /ws Upgrade (Origin: https://evil.example, Cookie: session=...)"
  Note over S: "Checks cookie only: valid user"
  S-->>U: "101 Switching Protocols"
  S-->>U: "user's private messages"
  U->>S: "commands as the user"
```

### The fix: check Origin during the handshake

The browser always sends an `Origin` header on the upgrade request, and page scripts cannot forge it. The server must compare it against an **allowlist** of its own front-end origins and refuse the handshake (with `403`) when it does not match — before running any application logic.

Use an exact match against a set of full origins (`https://app.example.com`). Substring or suffix checks such as `origin.endsWith('example.com')` also accept `https://evilexample.com`. Reject missing or `null` origins for browser clients.

`SameSite=Lax` or `Strict` cookies help as defence in depth: they are not sent on cross-site requests, and a WebSocket handshake from a page on another *site* counts as one. But `SameSite` is about sites, not origins — `https://blog.example.com` is the same site as `https://app.example.com` ([[b3-same-site-vs-same-origin]]) — and older or misconfigured cookies may have `SameSite=None`. The origin check is the primary control.

Non-browser clients (a native app, `curl`) can send any `Origin` they like, so the origin check protects *users' browsers*, not your API. It does not replace authentication.

## Authenticating the connection

The browser `WebSocket` constructor accepts only a URL and subprotocols; it cannot set `Authorization` or any custom header. That leaves four common approaches:

| Method | How | Watch out for |
|---|---|---|
| Session cookie | Browser sends it with the handshake automatically | Must be paired with a strict Origin check (CSWSH) |
| Short-lived ticket in the URL | Page fetches a one-time ticket over authenticated HTTPS, then connects to `wss://…/ws?ticket=…` | URLs end up in server and proxy logs; keep tickets single-use and expiring in seconds |
| Token in the first message | Connect, then send `{"type":"auth","token":…}`; server ignores everything else until it validates | Server must hold unauthenticated sockets briefly and close them on timeout |
| Token in `Sec-WebSocket-Protocol` | Smuggle the token as a subprotocol string | A hack: the server must echo a protocol back, and the header is logged like any other. Avoid unless a platform forces it |

Putting a long-lived access token directly in the URL is the option to avoid: query strings are written to access logs, proxy logs and monitoring tools. The **ticket** pattern keeps the useful property (authentication before the `101`) without that risk:

```js title="ws-ticket.mjs"
import { randomBytes } from 'node:crypto';

const ALLOWED_ORIGINS = new Set(['https://app.example.com']);
const tickets = new Map();   // ticket -> { userId, expires }

// Called by an authenticated HTTPS endpoint (POST /ws-ticket) before connecting
function issueTicket(userId, now = Date.now()) {
  const ticket = randomBytes(16).toString('hex');
  tickets.set(ticket, { userId, expires: now + 30_000 });
  return ticket;
}

// Called for every upgrade request, before answering 101
function checkUpgrade(headers, url, now = Date.now()) {
  if (!ALLOWED_ORIGINS.has(headers.origin)) return { ok: false, status: 403 };
  const ticket = new URL(url, 'https://api.example.com').searchParams.get('ticket');
  const entry = tickets.get(ticket);
  tickets.delete(ticket);                         // single use
  if (!entry || entry.expires < now) return { ok: false, status: 401 };
  return { ok: true, userId: entry.userId };
}

const t = issueTicket('user-7');
console.log(checkUpgrade({ origin: 'https://evil.example' }, `/ws?ticket=${t}`));
console.log(checkUpgrade({ origin: 'https://app.example.com' }, `/ws?ticket=${t}`));
const t2 = issueTicket('user-7');
console.log(checkUpgrade({ origin: 'https://app.example.com' }, `/ws?ticket=${t2}`));
console.log(checkUpgrade({ origin: 'https://app.example.com' }, `/ws?ticket=${t2}`));
```

```output
{ ok: false, status: 403 }
{ ok: true, userId: 'user-7' }
{ ok: true, userId: 'user-7' }
{ ok: false, status: 401 }
```

The functions are plain Node 22 code; in a real server, `checkUpgrade` runs inside the HTTP server's `upgrade` handler with the request's headers and URL. The first call is refused for its origin before the ticket is touched, so the evil page cannot burn the user's ticket. The second succeeds. The fourth reuses a ticket and is refused, because the first use deleted it. In a multi-server deployment the ticket map lives in a shared store such as Redis.

### Long-lived sessions

A socket authenticated at 9:00 is still open at 17:00, long after the access token expired or an administrator removed the user from a room. Either re-check periodically (have the client send a fresh token before expiry, and close with an application code such as `4001` if it does not), or have the server close affected sockets when permissions change. Logout should close the user's sockets too.

## Validating and authorising messages

Every message is untrusted input from a client you do not control. The server must:

- **Parse defensively.** Malformed JSON should be rejected, not crash the process.
- **Validate shape and size.** Check types and lengths of every field against a schema (for example with Zod).
- **Authorise each action.** Being connected does not mean being allowed to post in room 42 or read document 7. Check permission per message, as you would per HTTP request.
- **Escape on output.** Chat text broadcast to other users and inserted with `innerHTML` is stored XSS ([[b3-xss]]); render it as text.

```js title="validate-message.mjs"
// Validate every incoming message before acting on it
const MAX_LEN = 4_096;
const handlers = {
  chat: (m) => typeof m.text === 'string' && m.text.length <= 500,
  typing: (m) => typeof m.roomId === 'string',
};

function handleIncoming(raw) {
  if (typeof raw !== 'string' || raw.length > MAX_LEN) return 'rejected: size/type';
  let msg;
  try {
    msg = JSON.parse(raw);
  } catch {
    return 'rejected: not JSON';
  }
  const check = Object.hasOwn(handlers, msg?.type) ? handlers[msg.type] : null;
  if (!check) return `rejected: unknown type ${msg?.type}`;
  return check(msg) ? `accepted ${msg.type}` : 'rejected: bad fields';
}

console.log(handleIncoming('{"type":"chat","text":"hi"}'));
console.log(handleIncoming('{"type":"__proto__"}'));
console.log(handleIncoming('not json'));
console.log(handleIncoming('{"type":"chat","text":42}'));
console.log(handleIncoming('x'.repeat(5000)));
```

```output
accepted chat
rejected: unknown type __proto__
rejected: not JSON
rejected: bad fields
rejected: size/type
```

Note the `Object.hasOwn` check: looking up `handlers[msg.type]` directly would find inherited properties such as `__proto__` or `constructor`, letting a client invoke something you never registered. The same validation applies on the *client* for messages from the server — a compromised or buggy server should not be able to inject script into your page.

## Limiting resources

A WebSocket server holds memory per connection and processes whatever arrives, which makes it an attractive denial-of-service target. Standard limits:

- **Maximum message size**, enforced by the WebSocket library before buffering the whole message (close with `1009`). The default in some libraries is very large.
- **Rate limits per connection and per user**, because HTTP rate limiting at the gateway sees only the handshake.
- **Connections per user and per IP**, and a cap on total connections per server.
- **Handshake and authentication timeouts**, so idle unauthenticated sockets are closed.
- **Compression limits.** `permessage-deflate` lets a small compressed message expand hugely ("decompression bomb"); cap the decompressed size, or disable compression if you do not need it.

## Content Security Policy

The `connect-src` directive of Content Security Policy governs WebSocket URLs as well as `fetch`. A policy such as `connect-src 'self' wss://realtime.example.com` lets your page reach only that socket endpoint, which limits where injected script could send stolen data. Older browsers did not treat `'self'` as matching `wss://` on the same host, so list the WebSocket origin explicitly. See [[b3-csp]].

## Common mistakes

- **Assuming CORS protects the socket.** It does not apply; check `Origin` on the server.
- **Cookie auth with no origin check.** The textbook CSWSH vulnerability.
- **Long-lived tokens in the URL.** They leak into logs; use a short single-use ticket.
- **Authenticating only at connect time.** Permissions and tokens change during a long-lived connection.
- **Trusting message contents.** Unvalidated JSON, missing per-action authorisation, and broadcast HTML lead to crashes, privilege escalation and XSS.
- **Shipping `ws://` because it worked locally.** It is blocked on https pages and readable on the network.

## Interview perspective

A frequent question is "how do you secure a WebSocket?". A strong answer is layered: `wss://` for transport; an Origin allowlist at the handshake because CORS does not apply (name CSWSH); an authentication method that works without custom headers (cookie plus origin check, or a short-lived ticket, or first-message auth) and why tokens in URLs are risky; per-message validation and authorisation; and limits on size, rate and connections. Follow-ups often ask how to handle token expiry on an open socket, or why the `Sec-WebSocket-Key` is not a security mechanism.

## Practice

1. Write the `upgrade` handler logic for a Node server that rejects unknown origins with `403` before calling your WebSocket library.
2. Extend the ticket store so each ticket is also bound to the origin that requested it.
3. Add a per-connection rate limit to `handleIncoming`: at most 10 chat messages per 5 seconds, closing with code `1008` when exceeded.

```quiz
Q: Why does a WebSocket server need to check the Origin header when it authenticates with cookies?
- [ ] Because TLS does not encrypt cookies
- [x] Because CORS does not apply to WebSockets, so any website can open a socket that carries the user's cookies
- [ ] Because browsers strip cookies from upgrade requests
- [ ] Because the Origin header contains the user's identity
> The browser lets any page start a WebSocket handshake and attaches cookies for the target host. Without an Origin allowlist, a hostile page can connect as the user and read the responses (CSWSH). TLS does encrypt cookies, and Origin identifies the page, not the user.
```

```quiz
Q: Which way of authenticating a browser WebSocket is generally preferred over putting a long-lived access token in the URL?
- [ ] Setting an Authorization header in the WebSocket constructor
- [ ] Sending the token in Sec-WebSocket-Key
- [x] Fetching a short-lived, single-use ticket over HTTPS and passing that in the URL
- [ ] Relying on wss:// alone
> The constructor cannot set Authorization, and Sec-WebSocket-Key is generated by the browser. A ticket that expires in seconds and works once is useless if it later appears in logs. wss:// encrypts the channel but does not identify the user.
```

## Quick revision {#quick-revision}

- `wss://` = TLS: confidentiality, integrity, server identity. `ws://` from an https page is blocked as mixed content.
- No CORS for WebSockets. Cookies ride along. Cross-Site WebSocket Hijacking = attacker page connects as the user and reads replies.
- Fix: exact-match `Origin` allowlist at the handshake, reject with 403; `SameSite` cookies as defence in depth.
- No custom headers from the browser API. Auth options: cookie + origin check, short-lived single-use ticket in URL, token in first message. Avoid long-lived tokens in URLs and the subprotocol hack.
- Re-validate during long sessions; close sockets on logout or permission change.
- Every message: parse safely, validate schema and size, authorise the action, escape on output.
- Limits: message size (1009), rate per connection, connections per user/IP, auth timeout, decompression size.
- CSP `connect-src` controls WebSocket URLs; list `wss://` origins explicitly.

## Key takeaways {#key-takeaways}

- Browsers give WebSockets fewer protections than HTTP requests, so the server must add them back.
- The Origin check at the handshake is the defence against Cross-Site WebSocket Hijacking.
- Authenticate without custom headers using cookies plus origin checks, short-lived tickets or a first-message token.
- Treat each message like an HTTP request: validate, authorise and rate-limit it.
- Always use `wss://` outside local development.
