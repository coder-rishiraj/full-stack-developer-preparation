---
summary: postMessage is the browser's sanctioned way for windows and iframes from different origins to talk, and it is also a common source of cross-site vulnerabilities. You will learn the two checks every message needs — who may receive it and who sent it — plus how to validate data, use private channels and design a safe parent–iframe protocol.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why postMessage exists given the same-origin policy, and how messages are delivered
  - Choose a precise targetOrigin when sending and explain what "*" leaks
  - Validate event.origin and event.source on receipt and explain why substring checks fail
  - Treat message data as untrusted input with a typed, allowlisted protocol
  - Design a secure parent–iframe channel using a handshake and MessageChannel
---

## Introduction

The **same-origin policy** stops a page on `https://shop.example` from reading the DOM or variables of an iframe on `https://pay.provider.com` ([[b3-same-origin]]). That protection is essential, but legitimate integrations still need to talk: a payment iframe must tell the shop "payment succeeded", an embedded video player must report its height, an OAuth popup must hand a result back to the window that opened it.

`window.postMessage` is the controlled hole in that wall. One window calls `otherWindow.postMessage(data, targetOrigin)`; the browser copies `data` and dispatches a `message` event in the other window, with `event.origin` set by the browser to the sender's origin. Neither side gets direct access to the other's objects — only copies of the data that was sent.

The security of the whole arrangement rests on two checks the browser cannot do for you, because only your code knows who it trusts:

1. **When sending:** name exactly which origin is allowed to receive the message (`targetOrigin`).
2. **When receiving:** check `event.origin` (and usually `event.source`) before using the data, and then validate the data itself.

Skipping either check is a well-known bug class. Bug-bounty reports regularly find listeners that accept messages from any origin and pass the data to `innerHTML`, `location.href` or an authenticated API call.

## Before you start

- **Origins and the same-origin policy** — scheme + host + port. See [[b3-same-origin]] and [[b3-interview-same-origin]].
- **Iframes and windows** — `iframe.contentWindow`, `window.opener`, `window.parent`. See [[b3-iframes]].
- **XSS** — why putting untrusted strings into HTML or URLs is dangerous. See [[b3-xss]].
- The API itself is introduced in [[b3-postmessage]]; this lesson is about using it safely.

## The intuition

postMessage is like a mail slot between two apartments. The sender writes an address on the envelope (`targetOrigin`) — if the apartment next door has a new tenant since you last checked, the post office will not deliver. The receiver sees a postmark the post office stamped (`event.origin`), which cannot be forged. But the post office does not read the letter: whether its contents are sensible or dangerous is the receiver's problem. Many bugs come from people who never look at the postmark, and many more from people who check the postmark and then trust whatever the letter says.

## Sending: always set targetOrigin

```js title="parent.js (browser, not run here)"
const frame = document.querySelector('#checkout');
frame.contentWindow.postMessage(
  { type: 'init', cartId: 'c_8812', currency: 'EUR' },
  'https://checkout.example.com',   // deliver only if the frame is still this origin
);
```

The browser compares `targetOrigin` with the origin of the document *currently* loaded in that window at delivery time. If they differ, the message is silently dropped. This matters because the frame might have navigated: an attacker-controlled redirect, an ad that replaced itself, or a popup the user steered elsewhere.

`'*'` means "deliver to whatever is there". Use it only for data that is genuinely public. Sending tokens, personal data or session identifiers with `'*'` hands them to any page that manages to occupy that window. `'/'` is a shorthand for "the same origin as me".

## Receiving: check the origin exactly

```js title="listener.js (browser, not run here)"
window.addEventListener('message', (event) => {
  if (event.origin !== 'https://checkout.example.com') return;   // who sent it
  if (event.source !== frame.contentWindow) return;               // which window
  handle(event.data);
});
```

`event.origin` is a string like `https://checkout.example.com` — scheme, host and port (port omitted when default), no path, no trailing slash. Compare it with **exact equality** or a `Set` of allowed origins. Substring and prefix checks are the classic mistake, as this comparison shows:

```js title="origin-checks.js"
const ALLOWED = new Set(['https://checkout.example.com']);

// Broken checks that real code has shipped with
const startsWithCheck = (o) => o.startsWith('https://checkout.example.com');
const includesCheck = (o) => o.includes('example.com');
// Correct: exact match on the full origin string
const exactCheck = (o) => ALLOWED.has(o);

const origins = [
  'https://checkout.example.com',
  'https://checkout.example.com.evil.io',
  'https://evil-example.com',
  'http://checkout.example.com',
  'null',
];

for (const o of origins) {
  console.log(
    o.padEnd(38),
    String(startsWithCheck(o)).padEnd(6),
    String(includesCheck(o)).padEnd(6),
    exactCheck(o),
  );
}
```

```output
https://checkout.example.com           true   true   true
https://checkout.example.com.evil.io   true   true   false
https://evil-example.com               false  true   false
http://checkout.example.com            false  true   false
null                                   false  false  false
```

The columns are `startsWith`, `includes` and exact match. An attacker can register `checkout.example.com.evil.io` and pass the prefix check, or `evil-example.com` and pass the substring check. The `includes` check also accepts plain `http`, which a network attacker could inject into. Only the exact check rejects all four. Regular expressions are just as risky if unanchored or if the dots are not escaped (`/checkout.example.com$/` matches `checkoutXexample.com`).

The value `'null'` deserves attention. Sandboxed iframes without `allow-same-origin`, `data:` URLs and some file pages have an **opaque origin**, serialised as the string `'null'`. Never put `'null'` in an allowlist: any attacker can create a sandboxed iframe and send messages from it.

### Why also check event.source

The origin says *which site* sent the message; `event.source` says *which window*. If your page embeds two iframes from the same provider, or the provider's origin hosts user content, checking `event.source === frame.contentWindow` ensures the message came from the frame you created. It is also how you reply: `event.source.postMessage(reply, event.origin)` answers exactly that sender.

## Treat the data as untrusted input

Passing the origin check means the message came from a site you trust — not that the site has no bugs. If the trusted iframe itself has an XSS hole, the attacker can send messages *as* it. Defence in depth means the receiver validates every message as if it came from the network:

```js title="validate-messages.js"
function handleMessage(event) {
  if (event.origin !== 'https://checkout.example.com') return 'ignored: origin';
  const data = event.data;
  if (typeof data !== 'object' || data === null) return 'ignored: shape';
  switch (data.type) {
    case 'resize':
      if (!Number.isFinite(data.height) || data.height < 0 || data.height > 5000) {
        return 'ignored: bad height';
      }
      return `set iframe height to ${data.height}px`;
    case 'paid':
      return typeof data.orderId === 'string' && /^[A-Z0-9-]{6,40}$/.test(data.orderId)
        ? `show receipt for ${data.orderId}`
        : 'ignored: bad orderId';
    default:
      return 'ignored: unknown type';
  }
}

const good = 'https://checkout.example.com';
console.log(handleMessage({ origin: good, data: { type: 'resize', height: 640 } }));
console.log(handleMessage({ origin: good, data: { type: 'paid', orderId: '<img onerror=x>' } }));
console.log(handleMessage({ origin: good, data: { type: 'eval', code: 'alert(1)' } }));
console.log(handleMessage({ origin: 'https://evil.io', data: { type: 'paid', orderId: 'ORD-1234' } }));
console.log(handleMessage({ origin: good, data: { type: 'paid', orderId: 'ORD-1234' } }));
```

```output
set iframe height to 640px
ignored: bad orderId
ignored: unknown type
ignored: origin
show receipt for ORD-1234
```

The handler is called with plain objects shaped like `MessageEvent` so it can run outside a browser. Three design rules are visible in it. First, a **closed set of message types**: anything not listed is ignored, so there is no generic "run this action" message. Second, **each field is type- and range-checked** before use; the HTML-looking `orderId` never reaches the DOM. Third, the receiver never uses message data as code or as a URL without an allowlist — no `eval`, no `innerHTML`, no `location.href = data.url`. In a larger app a schema library such as Zod does the same validation declaratively.

Messages are copied with the **structured clone algorithm**: plain objects, arrays, `Map`, `Date`, `ArrayBuffer` and similar survive; functions and DOM nodes cannot be cloned and cause a `DataCloneError` in the sender. Class instances arrive as plain objects without their prototype. So you cannot send behaviour — only data — but you also cannot assume the data has the shape your types claim.

## A secure parent–iframe protocol

For anything beyond one or two messages, set up a private channel once and stop using `window` messages afterwards.

```mermaid title="Handshake, then a private MessageChannel"
sequenceDiagram
  participant P as Parent (shop.example)
  participant F as Iframe (checkout.example.com)
  F->>P: postMessage({type: "ready"}, "https://shop.example")
  P->>P: check origin and source
  P->>F: postMessage({type: "connect"}, "https://checkout.example.com", [port2])
  F->>F: check origin, keep port
  P-->>F: further messages only over the MessagePort
  F-->>P: replies over the MessagePort
```

A `MessageChannel` creates two entangled `MessagePort` objects. The parent keeps `port1` and **transfers** `port2` to the iframe in the third argument of `postMessage`. After the handshake, both sides talk over the ports, which no other window can see or inject into — other scripts can still send `message` events to `window`, but they have no reference to the port. The origin checks only need to be right once, at the handshake.

```js title="parent-channel.js (browser, not run here)"
const CHECKOUT = 'https://checkout.example.com';
const channel = new MessageChannel();

window.addEventListener('message', function onReady(event) {
  if (event.origin !== CHECKOUT || event.source !== frame.contentWindow) return;
  if (event.data?.type !== 'ready') return;
  window.removeEventListener('message', onReady);
  frame.contentWindow.postMessage({ type: 'connect' }, CHECKOUT, [channel.port2]);
});

channel.port1.onmessage = (event) => handle(event.data); // still validate the data
```

The iframe side is symmetric: it checks that the `connect` message came from the expected parent origin before keeping the port. If the iframe is embedded by many sites (a widget), it should check the parent's origin against its customer allowlist, and the server should also restrict embedding with the Content Security Policy (CSP) `frame-ancestors` directive ([[b3-csp]]).

### Popups and window.opener

The same rules apply to popups. A page opened with `window.open` can message its opener through `window.opener`; an OAuth popup typically posts the result back with the opener's exact origin. Conversely, links to untrusted sites should use `rel="noopener"` (the default for `target="_blank"` in modern browsers) so the opened page gets no `window.opener` reference at all, and Cross-Origin-Opener-Policy (COOP) can sever the relationship for whole browsing groups ([[b3-cross-origin-isolation]]).

## Common mistakes

- **No origin check at all.** Any page that can get a reference to your window — by framing you or opening you — can send commands.
- **`targetOrigin: '*'` with secrets.** The message goes to whoever controls that window now.
- **Prefix, substring or unanchored regex checks.** Use exact string equality against an allowlist.
- **Allowlisting `'null'`.** Anyone can produce an opaque origin with a sandboxed iframe.
- **Trusting data after the origin check.** Validate type, shape and range; never feed message data to `innerHTML`, `eval` or navigation without an allowlist.
- **Listening forever.** One-off handshakes should remove their listener so a later, unexpected message is not accepted.

## Interview perspective

**"How do you make postMessage secure?"** A complete answer has four parts: exact `targetOrigin` on send; exact `event.origin` (plus `event.source`) check on receive; validate data against a closed set of message types; move ongoing communication onto a `MessageChannel` after a handshake. Mention `frame-ancestors` and `noopener` as surrounding defences.

**"Can event.origin be spoofed?"** Not by the sender — the browser sets it. That is why it is safe to rely on, *if* you compare it exactly. The weakness is always in the comparison or in trusting data from an origin that itself can be compromised.

**"What happens if you postMessage a function?"** The sender throws `DataCloneError`; structured clone cannot copy functions.

**Follow-up: "A widget is embedded on 2,000 customer sites. How does it check the parent?"** Keep a per-customer allowlist of origins on the server, pass the expected origin in the iframe URL signed by the server, verify the first message's `event.origin` matches, and enforce `frame-ancestors` so unknown sites cannot embed it at all.

## Practice

1. Change `origin-checks.js` to use a regular expression that is safe (anchored, escaped dots, `https` only) and show it gives the same results as the exact check.
2. Add a `navigate` message type to `handleMessage` that only accepts paths from a fixed list.
3. Write the iframe side of the handshake: send `ready` to the parent and accept `connect` only from the expected origin.

```quiz
Q: Which check correctly allows messages only from `https://pay.example.com`?
- [ ] `event.origin.startsWith('https://pay.example.com')`
- [ ] `event.origin.includes('pay.example.com')`
- [x] `event.origin === 'https://pay.example.com'`
- [ ] `event.data.origin === 'https://pay.example.com'`
> Origins compare as exact strings. A prefix check accepts `https://pay.example.com.attacker.io`, a substring check accepts look-alike domains and plain http, and `event.data.origin` is whatever the sender chose to write.
```

```quiz
Q: Why should a parent page set a specific targetOrigin when sending a token to an iframe?
- [ ] postMessage throws without one
- [x] If the iframe has navigated to another origin, the browser drops the message instead of delivering the token
- [ ] It encrypts the message
- [ ] It makes event.origin available to the receiver
> The browser checks targetOrigin against the document currently in that window. With `'*'`, a navigated or hijacked frame would receive the token. The receiver always gets `event.origin`, and nothing is encrypted.
```

## Quick revision {#quick-revision}

- postMessage = controlled cross-origin messaging; data is structured-cloned, never shared; functions cause `DataCloneError`.
- Send: `win.postMessage(data, 'https://exact.origin')`; `'*'` only for public data; `'/'` = own origin.
- Receive: `event.origin === allowed` (exact, from a `Set`), `event.source === expectedWindow`; reply via `event.source.postMessage(x, event.origin)`.
- Never prefix/substring/unanchored-regex checks; never allowlist `'null'` (opaque origins from sandboxed frames).
- Validate data: closed set of `type`s, check each field's type and range, no `innerHTML`/`eval`/URL navigation from message data.
- Prefer handshake + `MessageChannel` (transfer `port2`) for ongoing communication.
- Surrounding defences: CSP `frame-ancestors`, `rel="noopener"`, COOP.

## Key takeaways {#key-takeaways}

- postMessage is safe only when both sides check: the sender names the receiver, the receiver verifies the sender.
- `event.origin` is set by the browser and trustworthy; bugs come from comparing it loosely.
- A trusted origin can still send malicious data if it is compromised, so validate every message.
- Private `MessageChannel` ports reduce the attack surface to a single checked handshake.
- Exact-match allowlists beat clever string matching every time.
