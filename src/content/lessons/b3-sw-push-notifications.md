---
summary: Web push lets your server send a message to a user's browser even when none of your pages are open; the browser wakes your service worker, which shows a notification. You will learn the pieces involved (Notifications API, Push API, push services, VAPID keys, encryption), the full subscribe-send-display flow, and the permission and platform rules that decide whether it works.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the roles of the Push API, the Notifications API, the browser's push service and your application server
  - Trace a push message from your server to a displayed notification and a click that opens the app
  - Implement subscription in the page and the push and notificationclick handlers in a service worker
  - Explain VAPID keys and payload encryption at the level needed to use a web-push library correctly
  - Apply the permission, user-visibility and platform rules (including iOS) that decide whether push works
---

## Introduction

Some events matter to a user while they are not looking at your site: a new chat message, a delivery arriving, a build failing. A web page cannot tell them, because a closed page runs no code. Native apps solved this long ago with push notifications delivered by the operating system. **Web push** brings the same ability to the web: your server sends a message, the browser wakes your service worker even though no tab is open, and the worker displays a system notification.

It is built from two separate browser APIs that are often confused. The **Push API** delivers a message from a server into your service worker. The **Notifications API** shows a notification on the user's screen. You can show a notification without push (from an open page), and in principle receive a push without showing anything — but browsers do not allow the second, as you will see. This lesson is an overview: the full flow and the rules, with enough code to build a working implementation.

## Before you start

- **Service workers** — the push message is delivered as an event to your service worker, so you need registration and events: [[b3-service-workers]].
- **Promises and `async`/`await`**: [[b1-async-await]].
- **HTTPS and secure contexts** — push only works on HTTPS (or `localhost`): [[b3-https-browser]].

## The intuition

Your server cannot open a connection to a user's browser: the browser is behind a home router or a phone carrier, its address changes, and it may be asleep. So browsers keep **one** connection open to a mailbox service run by the browser vendor, and give your site a private address in that mailbox. Your server drops letters at that address; the vendor's mailbox forwards them down the browser's connection; the browser hands each letter to your service worker.

The address is the **subscription endpoint**. The mailbox is the **push service** — Firebase Cloud Messaging for Chrome, Mozilla's autopush for Firefox, Apple's push service for Safari. The letters are sealed, so the vendor carries them without being able to read them; that is the payload encryption.

## The parts and the flow

```mermaid title="Web push from subscription to notification"
sequenceDiagram
    participant P as Page
    participant SW as Service worker
    participant B as Browser
    participant PS as Push service
    participant S as Your server
    P->>B: Notification.requestPermission()
    P->>B: pushManager.subscribe(VAPID public key)
    B->>PS: create subscription
    PS-->>P: PushSubscription (endpoint, keys)
    P->>S: POST subscription to store it
    S->>PS: encrypted message to endpoint, signed with VAPID
    PS->>B: deliver when the device is reachable
    B->>SW: push event
    SW->>B: showNotification()
    B->>SW: notificationclick when the user clicks
```

There are four actors. Your **page** asks permission and creates the subscription. The **browser** owns the subscription and the connection to its push service. The **push service** queues and delivers messages. Your **application server** stores subscriptions and sends messages. The service worker connects the last mile: it receives the `push` event and turns it into a visible notification.

## Step 1: permission

Showing notifications requires the user's permission, requested with `Notification.requestPermission()`, which resolves to `'granted'`, `'denied'` or `'default'` (dismissed without choosing). Once `'denied'`, the page cannot ask again; only the user can change it in browser settings. Browsers also penalise sites that ask on page load: Chrome and Firefox show a quieter prompt or block it for sites with low acceptance, and Safari and Firefox require the request to come from a **user gesture** such as a click.

So ask in context: after the user clicks "Notify me when my order ships", not as a pop-up on first visit. The click both satisfies the gesture rule and explains why the permission is useful.

## Step 2: subscribe in the page

```js title="main.js (runs in the page)"
// VAPID public key generated on your server, shipped as base64url text.
const VAPID_PUBLIC_KEY = 'BElided...';

async function enablePush() {
  const permission = await Notification.requestPermission();
  if (permission !== 'granted') return;

  const reg = await navigator.serviceWorker.ready;
  const subscription = await reg.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: urlBase64ToUint8Array(VAPID_PUBLIC_KEY),
  });

  await fetch('/api/push-subscriptions', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(subscription), // includes endpoint and keys
  });
}

document.querySelector('#notify-me').addEventListener('click', enablePush);
```

`navigator.serviceWorker.ready` resolves once the registration has an active worker; push subscriptions belong to a registration. `pushManager.subscribe` takes two important options:

- **`userVisibleOnly: true`** is a promise that every push will result in a visible notification. Chrome rejects subscriptions without it; there are no silent pushes on the web.
- **`applicationServerKey`** is your server's **VAPID** public key, which ties the subscription to your server so only it can send to this endpoint.

The resulting `PushSubscription` serialises (through its `toJSON`) to an object with an `endpoint` URL on the push service and `keys`: `p256dh`, the browser's public key for encryption, and `auth`, a shared secret. Your server stores all three against the user. If the page calls `subscribe` again, it receives the existing subscription.

The VAPID key is usually distributed as base64url text, while `applicationServerKey` wants bytes. The specification also allows passing the base64url string directly, but browser support for that form varied, so the conversion is still the common, portable choice:

```js title="vapid-key.js"
// PushManager.subscribe wants the VAPID public key as bytes, but keys are
// usually shipped as base64url text. This is the usual conversion.
function urlBase64ToUint8Array(base64url) {
  const padding = '='.repeat((4 - (base64url.length % 4)) % 4);
  const base64 = (base64url + padding).replace(/-/g, '+').replace(/_/g, '/');
  const raw = atob(base64);
  return Uint8Array.from(raw, (ch) => ch.charCodeAt(0));
}

const key = 'BP8_-w';
const bytes = urlBase64ToUint8Array(key);
console.log(bytes);
console.log(bytes.length, 'bytes; first byte 0x' + bytes[0].toString(16));
```

```output
Uint8Array(4) [ 4, 255, 63, 251 ]
4 bytes; first byte 0x4
```

The short input keeps the output readable; a real VAPID public key is a 65-byte uncompressed P-256 point, which is why it always starts with byte `0x04` (and its base64url text with `B`). Base64url replaces `+` and `/` with `-` and `_` and drops the `=` padding, so the function restores both before decoding.

## Step 3: the server sends

Sending is an HTTP `POST` from your server to the subscription's `endpoint`. Three standards define it: the **Web Push protocol** (RFC 8030) for the request itself, **message encryption** (RFC 8291) so the push service cannot read the payload, and **VAPID** (Voluntary Application Server Identification, RFC 8292), a signed token in the `Authorization` header proving the request comes from the holder of the private key matching the subscription's `applicationServerKey`.

Nobody implements that by hand. Libraries such as `web-push` for Node.js, `pywebpush` for Python and equivalents for Java and Go take the stored subscription, your VAPID keys and a payload, and do the encryption and signing:

```js title="server/send.js (Node.js, needs the web-push package)"
import webpush from 'web-push';

webpush.setVapidDetails(
  'mailto:ops@example.com',
  process.env.VAPID_PUBLIC_KEY,
  process.env.VAPID_PRIVATE_KEY,
);

export async function notify(subscription, payload) {
  try {
    await webpush.sendNotification(subscription, JSON.stringify(payload), { TTL: 3600 });
  } catch (err) {
    // 404 or 410 from the push service: the subscription is gone for good.
    if (err.statusCode === 404 || err.statusCode === 410) await deleteSubscription(subscription);
    else throw err;
  }
}
```

This block needs the `web-push` package and a database function, so it cannot run on this page. The **TTL** (time to live, in seconds) tells the push service how long to keep trying if the device is offline; after that, the message is dropped. The `Urgency` header (`very-low` to `high`) lets the push service batch low-priority messages to save battery. Payloads are limited to about 4 KB, so send an identifier and a short text, not the whole content.

Subscriptions end: the user revokes permission, clears site data or uninstalls the browser, or the push service rotates the endpoint. The push service answers **410 Gone** (or 404) for a dead endpoint, and your server must delete it. A server that keeps sending to dead endpoints wastes work and may be rate-limited.

## Step 4: the service worker shows it

```js title="sw.js"
self.addEventListener('push', (event) => {
  const data = event.data?.json() ?? { title: 'New activity', body: '' };
  event.waitUntil(
    self.registration.showNotification(data.title, {
      body: data.body,
      icon: '/icons/192.png',
      tag: data.threadId,          // a new message in the same thread replaces the old one
      data: { url: data.url },     // kept for the click handler
    }),
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const url = event.notification.data?.url ?? '/';
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    const existing = windows.find((w) => new URL(w.url).pathname === url);
    if (existing) return existing.focus();
    return self.clients.openWindow(url);
  })());
});
```

`event.data` is a `PushMessageData` with `json()`, `text()` and `arrayBuffer()` methods, or `null` if the server sent no payload. The `showNotification` promise is passed to `waitUntil` so the worker stays alive until the notification is shown — and, more importantly, so the browser can see that this push produced a visible notification. If a push does not lead to one, Chrome shows a generic "This site has been updated in the background" notification; Safari may revoke the subscription after repeated silent pushes; Firefox limits pushes without notifications with a quota.

The `tag` option groups notifications: showing one with an existing tag replaces it, so ten messages in one chat thread produce one notification, not ten. On click, `clients.openWindow` and `client.focus()` are only allowed in response to the click — the browser grants that permission briefly, which is why they are inside the `notificationclick` handler's `waitUntil`.

A related event, `pushsubscriptionchange`, fires in the worker when the browser renews or invalidates the subscription; a robust app re-subscribes there and sends the new subscription to the server. Support for it is inconsistent across browsers, which is another reason to re-check the subscription with `pushManager.getSubscription()` whenever the app opens.

## Platform support

| Platform | Web push support |
|---|---|
| Chrome, Edge, Firefox, Opera (desktop and Android) | Yes |
| Safari on macOS | Yes, since Safari 16 (macOS Ventura and later) using standard Web Push |
| Safari and all browsers on iOS / iPadOS | Since iOS 16.4, **only for web apps added to the Home Screen**, with a web app manifest; not in ordinary browser tabs |

The iOS rule shapes product decisions: on iPhone, you must first persuade users to install the site to the Home Screen before you can even ask for notification permission.

## In real systems

Teams usually store subscriptions per user and per device (a user with a phone and a laptop has two), send through a queue so a burst of notifications does not block requests, and keep a preference table so users can choose categories. Some use a push provider such as Firebase Cloud Messaging or OneSignal, which wraps the protocol and adds analytics. The payload carries an identifier; the service worker or the opened page fetches the details, which keeps sensitive content out of the push service and within the 4 KB limit.

## Trade-offs and alternatives

Push re-engages users who are not on your site, which no other web mechanism can do. The costs are permission friction, the strong temptation to over-notify (users who are annoyed revoke permission, and the browser may quiet your prompts for everyone), platform gaps on iOS, and delivery that is best-effort with no guarantee of timing. For updates while a page is open, a **WebSocket** ([[b3-websockets]]) or Server-Sent Events channel is simpler and faster. For important transactional messages, email or SMS remain the dependable channels; push complements them.

## Common mistakes

- **Asking for permission on page load.** Low acceptance, and once denied you cannot ask again. Ask after a related click.
- **Not passing `showNotification` to `waitUntil`.** The worker may stop first, and the browser may treat the push as silent.
- **Trying to send silent data pushes.** `userVisibleOnly: true` is mandatory in Chrome; every push must show something.
- **Never deleting dead subscriptions.** Handle 404/410 from the push service.
- **Putting secrets or full content in the payload.** It is encrypted in transit but shown on lock screens and limited in size. Send an ID and fetch details.
- **Expecting push in an iPhone browser tab.** It only works for Home Screen web apps on iOS 16.4+.

## Interview perspective

**"How do web push notifications work?"** A strong answer separates the Push API from the Notifications API, describes the subscription (endpoint plus keys) being stored on your server, the server sending an encrypted, VAPID-signed request to the browser vendor's push service, and the service worker's `push` event calling `showNotification` inside `waitUntil`.

**"Why can't the server just connect to the browser?"** Browsers are behind NATs and firewalls and often asleep; the push service maintains the one connection the device already has, saving battery and allowing delivery after the device wakes.

**Follow-up: "What is VAPID for?"** It identifies your server to the push service and ensures only the holder of the private key matching the subscription can send to it.

## Practice

1. On `localhost`, add a button that requests permission and shows a notification directly with `registration.showNotification` (no push). Note what happens when you deny permission.
2. Subscribe with a VAPID key generated by the `web-push` CLI and log the subscription's JSON. Identify the endpoint's host: which push service does your browser use?
3. Send a push from a small Node script and handle it in the service worker, including a `notificationclick` that focuses an existing tab.
4. Use `tag` so that three pushes for the same conversation produce one notification.

```quiz
Q: What does `userVisibleOnly: true` in `pushManager.subscribe` commit your site to?
- [ ] Only showing notifications while a page of the site is visible
- [x] Showing a visible notification for every push message received
- [ ] Not encrypting payloads, so the user can read them
- [ ] Only subscribing users who are logged in
> The option promises there are no silent pushes. Chrome requires it, and if a push does not result in a notification it shows a generic one on your behalf. It says nothing about page visibility, encryption (always applied) or authentication.
```

```quiz
Q: Your server sends a push and the push service responds with 410 Gone. What should the server do?
- [ ] Retry with exponential backoff
- [ ] Regenerate its VAPID keys
- [x] Delete the stored subscription; it will never work again
- [ ] Increase the TTL and resend
> 410 means the endpoint no longer exists — the user unsubscribed, revoked permission or the subscription expired. Retrying cannot succeed. VAPID keys and TTL are unrelated to an endpoint that has been removed.
```

```quiz
Q: A user on iOS 17 visits your site in Safari and clicks "Enable notifications". What happens?
- [ ] It works exactly as on macOS Safari
- [x] Web push is unavailable in a normal tab; the site must first be added to the Home Screen as a web app
- [ ] It works only if the site has a valid VAPID key
- [ ] It works only on Wi-Fi
> On iOS and iPadOS 16.4 and later, web push is restricted to Home Screen web apps. In a normal browser tab the push APIs are not offered. A VAPID key is required everywhere, so it cannot be the deciding factor.
```

## Quick revision {#quick-revision}

- Push API delivers a server message to the service worker; Notifications API displays it. Different APIs.
- Flow: permission → `pushManager.subscribe({ userVisibleOnly: true, applicationServerKey })` → send subscription (endpoint, `p256dh`, `auth`) to server → server POSTs encrypted, VAPID-signed message to endpoint → push service delivers → `push` event → `showNotification` in `waitUntil` → `notificationclick` → `focus` / `openWindow`.
- Standards: Web Push protocol RFC 8030, encryption RFC 8291, VAPID RFC 8292; use a library.
- TTL controls how long an undelivered message is kept; payload about 4 KB; send IDs, not content.
- 404/410 from push service → delete subscription. `pushsubscriptionchange` and `getSubscription()` to refresh.
- No silent pushes. Ask for permission after a user gesture; denied is permanent from the page's side.
- iOS/iPadOS 16.4+: Home Screen web apps only. macOS Safari 16+ supports it.

## Key takeaways {#key-takeaways}

- Web push lets your server reach a user with no open tab by going through the browser vendor's push service to your service worker.
- The subscription is an address plus encryption keys; your server stores it and must remove it when the push service says it is gone.
- Every push must produce a visible notification, shown inside `event.waitUntil`.
- VAPID authenticates your server, and payload encryption keeps the push service from reading messages.
- Permission is precious: ask in context, notify sparingly, and remember iOS only supports push for installed web apps.
