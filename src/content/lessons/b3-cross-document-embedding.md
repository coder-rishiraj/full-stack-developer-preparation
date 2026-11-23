---
summary: Real products embed other documents everywhere — payment fields, video players, chat widgets, micro-frontends, sign-in popups. This lesson combines iframes, `postMessage`, ports and security headers into the patterns teams actually ship, with the trade-offs of each.
difficulty: advanced
minutes: 45
objectives:
  - Choose between a script embed, an iframe embed and a popup for a third-party integration
  - Design a versioned, validated message protocol between a host page and an embedded document
  - Implement iframe auto-resizing with `ResizeObserver` and `postMessage`
  - Configure both sides of an embed with `sandbox`, `allow`, `frame-ancestors` and origin checks
  - Evaluate iframes as a micro-frontend boundary against module federation and Web Components
---

## Introduction

The previous lessons gave you the parts: [[b3-iframes]] create an isolated document, [[b3-postmessage]] lets it talk to its host, [[b3-channel-messaging]] gives the conversation a private pipe, and [[b3-window-opener]] covers popups. This lesson is about assembling them. When a company says "we ship an embeddable widget" or "checkout uses hosted fields", these are the patterns behind it, and the same handful of decisions recur every time: where the code runs, how the two documents talk, how the embed gets sized, and which side enforces which security rule.

**Cross-document embedding** means running one web application's document inside, or alongside, another's page while they cooperate through a defined interface. The defining constraint is that the two documents are usually controlled by different teams or companies, deploy independently and do not fully trust each other.

## Before you start

- [[b3-iframes]] — sandbox tokens, lazy loading, clickjacking defences.
- [[b3-postmessage]] and [[b3-postmessage-origin-check]] — sending and validating messages.
- [[b3-channel-messaging]] — ports and request/response.
- [[b3-csp-frame-ancestors]] and [[b3-permissions-policy]] — the headers and attributes each side sets.

## The three ways to embed

| | Script embed | Iframe embed | Popup / redirect |
|---|---|---|---|
| What the host adds | `<script src="vendor.js">` | `<iframe src="vendor.com/…">` | `window.open` or a link |
| Vendor code runs as | **The host's origin** | The vendor's origin | The vendor's origin, own tab |
| Can read host DOM, cookies | Yes, everything | No | No |
| Host can read vendor data | Yes | No | No |
| Layout | Free, in the page | Fixed rectangle | Separate window |
| Typical use | Analytics, tag managers, UI kits | Payments, video, maps, chat | OAuth, 3-D Secure, consent |

A **script embed** is the cheapest and the most dangerous: the vendor's code has every power your own code has, so a compromised vendor CDN is a compromise of your site (Subresource Integrity (SRI) hashes and CSP reduce, but do not remove, that risk). An **iframe embed** costs a separate document and a messaging interface, but turns the trust relationship into an explicit contract. A **popup or redirect** gives the vendor a whole top-level page, which matters when the user must see the vendor's address bar — signing in, approving a payment — because an iframe can be faked by the host.

The most common production design is a hybrid: a small vendor script that *creates* an iframe and wraps the messaging in a friendly API (`Stripe(...).elements().create('card')`). The script gives developers a convenient API; the iframe keeps sensitive data out of the host's reach.

## Designing the message protocol

Once two documents talk only through messages, those messages are an API and deserve the same care as an HTTP API. Four rules keep them manageable:

1. **Namespace every message** with a protocol name, so you can ignore traffic from extensions, dev tools and other widgets that post to the same window.
2. **Use a `type` field and a fixed set of types**, each with a validated shape. Unknown types are ignored, not errors.
3. **Version the protocol** in the handshake, so a host built against version 1 keeps working while the widget ships version 2.
4. **Handshake before anything else**: the embed announces `ready` (and its version) once its listener is registered.

The following program shows the receiving side's validation as a pure function, with a realistic inbox:

```js title="widget-protocol.js"
const PROTOCOL = 'acme-widget';
const VERSION = 2;

const schemas = {
  ready: (m) => typeof m.version === 'number',
  resize: (m) => Number.isFinite(m.height) && m.height >= 0 && m.height <= 10000,
  event: (m) => typeof m.name === 'string' && m.name.length <= 64,
};

function parseMessage(data) {
  if (data === null || typeof data !== 'object') return { ok: false, why: 'not an object' };
  if (data.protocol !== PROTOCOL) return { ok: false, why: 'other protocol' };
  const check = schemas[data.type];
  if (!check) return { ok: false, why: `unknown type ${data.type}` };
  if (!check(data)) return { ok: false, why: `bad ${data.type} payload` };
  return { ok: true, message: data };
}

const inbox = [
  { protocol: PROTOCOL, type: 'ready', version: VERSION },
  { protocol: PROTOCOL, type: 'resize', height: 640 },
  { protocol: PROTOCOL, type: 'resize', height: 1e9 },
  { protocol: PROTOCOL, type: 'navigate', url: 'javascript:alert(1)' },
  { source: 'react-devtools-bridge', payload: {} },
  'hello',
];
for (const data of inbox) {
  const r = parseMessage(data);
  console.log(r.ok ? `accept ${r.message.type}` : `ignore (${r.why})`);
}
```

```output
accept ready
accept resize
ignore (bad resize payload)
ignore (unknown type navigate)
ignore (other protocol)
ignore (not an object)
```

In the browser, `parseMessage` runs only *after* the origin and source checks; it is the third layer. Notice what it rejects: a resize to a billion pixels (a buggy or hostile widget could otherwise break the host layout), a `navigate` type the host never agreed to support, and a message from React DevTools' bridge, which really does post to page windows. For larger protocols, a schema library such as Zod expresses the same checks declaratively.

After the handshake, many implementations move the conversation onto a `MessageChannel` port, so later messages need no origin checks and each widget instance has its own pipe.

## Auto-resizing iframes

An iframe has the size the *host* gives it; its content cannot grow the box. But a comments widget or a form with validation errors changes height constantly. The standard fix is for the embedded document to measure itself and tell the host:

```js title="inside the widget (browser)"
const HOST = 'https://shop.example.com';
const observer = new ResizeObserver(([entry]) => {
  const height = Math.ceil(entry.borderBoxSize[0].blockSize);
  parent.postMessage({ protocol: 'acme-widget', type: 'resize', height }, HOST);
});
observer.observe(document.documentElement);
```

```js title="on the host (browser)"
window.addEventListener('message', (event) => {
  if (event.origin !== 'https://widget.example.net') return;
  if (event.source !== frame.contentWindow) return;
  const r = parseMessage(event.data);
  if (r.ok && r.message.type === 'resize') frame.style.height = `${r.message.height}px`;
});
```

[[b3-resize-observer]] reports size changes without polling. Observing `document.documentElement` captures the full content height; the widget's own `html, body` should not have `height: 100%`, or the measurement follows the iframe instead of the content and the two sides chase each other in a feedback loop. The host clamps the value through validation and owns the final decision. Reserve an initial height (or a skeleton) so the first resize does not cause a large layout shift.

## Security responsibilities on each side

Embedding is secure only when both sides do their part. It helps to list them explicitly:

| Concern | Host page | Embedded document |
|---|---|---|
| Who may frame it | — | `Content-Security-Policy: frame-ancestors` listing allowed hosts |
| What it may do | `sandbox` tokens, `allow` (camera, payment, fullscreen…) | Request only needed features |
| Messages in | Exact origin + source check, validate shape | Exact origin + `event.source === parent`, validate shape |
| Messages out | Exact `targetOrigin` | Exact `targetOrigin` (host origin from config, not from `document.referrer` alone) |
| Leaking URLs | `referrerpolicy` on the iframe | Do not put secrets in its own URL |
| Clickjacking of the embed | — | `frame-ancestors`; require a deliberate gesture for sensitive actions |

Two points deserve emphasis. First, the embed needs to know its host's origin to send messages safely. A widget used by thousands of sites cannot hard-code it; it reads the origin from the first verified handshake, or from a configuration the host registered with the vendor (allowed domains per API key), which the vendor server also enforces through `frame-ancestors`. Second, even a perfectly isolated embed can be clickjacked *by its host*: a malicious site can frame a "Pay now" widget and overlay it. Payment and permission widgets therefore show critical confirmations in a popup or a top-level redirect, where the vendor's own address bar is visible.

Third-party frames also live under storage partitioning and third-party cookie restrictions (see [[b3-iframe-security]]), so an embed cannot assume it is logged in. Widgets that need the user's identity either ask the host for a short-lived token over `postMessage`, or call the Storage Access API after a click.

## Micro-frontends with iframes

A **micro-frontend** architecture splits one product's UI among teams that deploy independently. Iframes are the oldest way to do it: each team's app is a separate document, and a shell page arranges the frames.

The advantages are real: complete isolation of JavaScript, CSS and failures; each team can use any framework or version; a crash in one frame does not take down the shell. The costs are also real, and usually decisive for customer-facing apps:

- Each frame is a full document: its own framework bundle, fonts and memory.
- Layout cannot cross frame borders. Dropdowns, modals and tooltips are clipped by the rectangle unless the host renders them.
- Routing and history must be coordinated: frame navigations add history entries, and deep links must encode the inner route in the shell URL.
- Shared state (current user, theme, cart) must be synchronised by messages.
- Accessibility needs care: focus moving between frames and consistent landmarks.

So iframes tend to be chosen for *strong isolation needs* — embedding legacy apps, third-party plugins (as in Figma or Shopify admin extensions), or untrusted code — while same-document micro-frontends (module federation, import maps with Web Components) are chosen when the parts must feel like one app. Atlassian, Shopify and Salesforce all run third-party extensions in sandboxed iframes for exactly this reason.

## Popups and top-level flows

When the embedded party must prove its identity to the user, it needs its own top-level page. OAuth sign-in, 3-D Secure card verification and some consent dialogs open a popup (or redirect the whole page), finish there, then report back with `window.opener.postMessage(result, exactHostOrigin)` or by redirecting to a registered return URL. The popup pattern depends on an opener relationship, so it interacts with COOP: a host that sends `Cross-Origin-Opener-Policy: same-origin` loses the reference and must use `same-origin-allow-popups` or switch to redirects (see [[b3-window-opener]]).

## Worked example: hosted card field

Putting the pieces together, a minimal hosted payment field looks like this at the protocol level:

```mermaid title="Hosted card field lifecycle"
sequenceDiagram
  participant H as Host page (shop)
  participant F as Card iframe (pay vendor)
  participant V as Vendor API
  H->>F: create iframe, sandbox and allow="payment"
  F->>H: ready, version 2 (targetOrigin shop)
  H->>F: config + MessagePort (targetOrigin pay)
  F->>H: resize, validity events over the port
  H->>F: tokenize request (id 1)
  F->>V: card number, directly to vendor
  V->>F: one-time token
  F->>H: id 1, token
  H->>H: send token to own server
```

The card number goes from the iframe straight to the vendor; the host only ever sees an opaque token. Every message carries the protocol name and type, the handshake fixes the version and moves to a private port, and the host's server charges the token using its secret key, which never reaches the browser.

## Common mistakes

- **Choosing a script embed for sensitive data.** If the vendor must keep data from the host (or vice versa), it needs an iframe or a top-level page.
- **Unversioned, unvalidated protocols.** Ship a protocol name, types, schemas and a version from day one.
- **`height: 100%` inside an auto-resizing widget.** The measurement follows the frame and loops; measure content height.
- **Taking the host origin from `document.referrer` alone.** Referrers can be trimmed or absent; use the handshake plus registered domains.
- **Showing critical confirmations inside the frame.** The host can overlay or fake it; use a top-level page for consent.
- **Iframe micro-frontends for one cohesive app.** Duplicate bundles and clipped overlays usually outweigh the isolation.

## Interview perspective

**"Design an embeddable chat widget."** Strong answers cover: a loader script that creates a lazily loaded iframe (or facade), a versioned postMessage protocol with origin allow-lists configured per customer, auto-resizing, `frame-ancestors` enforced from the customer's registered domains, identity passed as a short-lived signed token from the host's server, and graceful behaviour when third-party cookies are blocked.

**"Would you use iframes for micro-frontends?"** Explain the isolation benefits and the layout, routing and performance costs, and say when each wins.

```quiz
Q: A vendor must ensure the host page can never read card numbers typed by the user. Which embedding approach satisfies that?
- [ ] A `<script>` from the vendor's CDN with an SRI hash
- [x] An iframe served from the vendor's origin
- [ ] A Web Component with a closed shadow root
- [ ] Any approach, as long as the host uses HTTPS
> Only a separate origin stops the host's scripts from reading the inputs. A vendor script and a Web Component both run in the host's origin, where any host script can read the DOM or hook the input events. SRI only proves the script was not modified.
```

```quiz
Q: An embedded widget's height keeps growing in an endless loop after you add auto-resize. What is the most likely cause?
- [ ] `ResizeObserver` fires only once
- [x] The widget's `html`/`body` are sized to `100%` of the frame, so the measured height follows the iframe size the host just set
- [ ] `postMessage` reorders the resize messages
- [ ] The host forgot `loading="lazy"`
> If the document's height is tied to the frame, every host resize changes the measurement and triggers another message. Measuring the natural content height breaks the loop.
```

## Practice

1. Build a widget on one localhost port and a host on another, with a `ready` handshake, a versioned protocol, a transferred port and auto-resize.
2. Add `frame-ancestors` to the widget's responses listing only the host, and confirm a third origin cannot frame it.
3. Write a one-page design note comparing iframe micro-frontends with module federation for a product you know.

## Quick revision {#quick-revision}

- Embedding options: script (runs as host — full trust), iframe (vendor origin — contract via messages), popup/redirect (vendor top-level — user sees vendor URL).
- Common hybrid: vendor loader script creates an iframe and wraps messaging.
- Protocol: namespace, `type` allow-list with validated shapes, version, ready handshake, then optionally a `MessageChannel`.
- Auto-resize: widget `ResizeObserver` → `postMessage` height → host validates and sets `style.height`; avoid `height: 100%` in the widget.
- Host sets `sandbox`, `allow`, `referrerpolicy`, origin checks; embed sets `frame-ancestors`, origin checks, exact `targetOrigin`.
- Sensitive confirmations belong in a top-level page; hosts can overlay frames.
- Third-party frames face partitioned storage and blocked cookies; pass identity via tokens or Storage Access API.
- Iframe micro-frontends: strong isolation; costs in bundles, layout clipping, routing, state sync.

## Key takeaways {#key-takeaways}

- The embedding choice is a trust decision: whose origin the code runs in decides what it can read.
- Treat cross-document messages as a public API with namespacing, validation and versioning.
- Security is shared: the host limits the embed, the embed limits who can frame it, and both check origins.
- Iframes buy isolation with performance, layout and coordination costs; use them where isolation is the requirement.
