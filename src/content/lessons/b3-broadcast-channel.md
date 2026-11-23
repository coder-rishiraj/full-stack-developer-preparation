---
summary: "`BroadcastChannel` lets every tab, iframe and worker of the same origin publish and subscribe to named channels. You will learn its delivery rules, how it compares with the `storage` event and service workers, and how to use it for logout sync, cache invalidation and simple leader election."
difficulty: intermediate
minutes: 30
objectives:
  - Explain which contexts receive a `BroadcastChannel` message and which do not
  - Implement cross-tab synchronisation such as logout and cart updates
  - Compare `BroadcastChannel` with the `storage` event, `MessageChannel` and service-worker messaging
  - Recognise the limits of broadcast messaging, including no history and no delivery guarantee
---

## Introduction

Users open the same web app in several tabs. They log out in one; the others keep showing private data and sending requests with a dead session. They add an item to the cart in one; the badge in the others stays stale. Each tab is a separate document with its own memory, so nothing updates unless the tabs talk to each other.

**`BroadcastChannel`** is the browser's built-in publish/subscribe bus for this. Any context — window, iframe, dedicated or shared worker, service worker — creates a channel object with a name. A message posted on it is delivered to every *other* object with the same name in the same origin. No window references, no handshake and no server are needed.

It is supported in all current browsers (Safari since 15.4) and in Node.js as a global, where it connects worker threads; that is why the example below runs as an ordinary script.

## Before you start

- [[b3-postmessage]] — message events and structured cloning, which `BroadcastChannel` reuses.
- [[b3-same-origin]] — the channel is scoped to one origin.
- [[b3-channel-messaging]] — the point-to-point alternative.
- [[b3-storage-events]] — the older cross-tab technique this replaces.

## The intuition

A `BroadcastChannel` is an office intercom on a named frequency. Anyone in the building (same origin) who tunes to "cart" hears every announcement on "cart", except the person speaking. People in other buildings (other origins) hear nothing, and anyone who walks in after an announcement has missed it — there is no recording.

## The API

```js title="broadcast-basic.js"
const a = new BroadcastChannel('cart');
const b = new BroadcastChannel('cart');
const c = new BroadcastChannel('cart');
a.onmessage = (e) => console.log('a got', e.data);
b.onmessage = (e) => console.log('b got', e.data);
c.onmessage = (e) => console.log('c got', e.data);

a.postMessage({ type: 'item-added', id: 7 });
setTimeout(() => { a.close(); b.close(); c.close(); }, 50);
```

```output
b got { type: 'item-added', id: 7 }
c got { type: 'item-added', id: 7 }
```

The sending object `a` does not receive its own message, but `b` and `c` do — even though all three live in the same script. Delivery is per *object*, not per tab. In a real app, each tab typically creates one channel object, and the effect is "every other tab hears it". The `setTimeout` gives the asynchronous deliveries time to happen before closing; a channel with a handler keeps a Node process alive until it is closed.

The surface is small:

- `new BroadcastChannel(name)` joins a channel; the name is any string.
- `postMessage(data)` sends a structured clone of `data`. There is no `targetOrigin` (everyone is same-origin by definition) and **no transfer list** — a broadcast has many receivers, so ownership cannot move.
- `onmessage` / `addEventListener('message', …)` receives a `MessageEvent` with `data`. A `messageerror` event fires if a message cannot be deserialised.
- `close()` leaves the channel and lets the object be garbage collected.

## Delivery rules

A message reaches every `BroadcastChannel` object that:

1. has the same channel name,
2. belongs to a context with the **same origin** as the sender, and in browsers that partition storage, the same **storage key** — a `widget.example` iframe embedded on two different top-level sites gets two separate channel spaces, so a third-party frame cannot use it to track users across sites;
3. exists and is not closed at the moment the message is sent.

The third rule has consequences. There is **no history**: a tab opened after the logout broadcast never hears it, so new tabs must read the current state from somewhere durable (a cookie, `localStorage`, the server) when they start. There is **no acknowledgement**: you cannot know how many receivers there were. And there is no ordering guarantee between different senders, only per sender.

Messages are cloned once per receiver, so broadcasting large data to many tabs multiplies the cost; send small notifications ("cart changed, version 12") and let each tab fetch what it needs.

## Worked example: logout and cart sync

```js title="session-sync.js (browser)"
const channel = new BroadcastChannel('session');

export function logout() {
  clearLocalSession();
  channel.postMessage({ type: 'logout' });
  location.assign('/login');
}

export function cartChanged(version) {
  channel.postMessage({ type: 'cart', version });
}

channel.onmessage = ({ data }) => {
  if (data.type === 'logout') {
    clearLocalSession();
    location.assign('/login');
  } else if (data.type === 'cart' && data.version > currentCartVersion()) {
    refreshCartBadge();
  }
};
```

The logging-out tab both acts locally *and* broadcasts, because it will not receive its own message. Receivers repeat the local clean-up. The cart message carries a version number so a tab can ignore stale or duplicate notifications. Since a tab opened after the broadcast learns nothing, the app also checks the session on load — the broadcast speeds up the common case but is not the source of truth.

Security note: messages come only from your own origin, so you do not need origin checks, but anything that runs in your origin (including an XSS payload) can post on the channel. Treat messages as input and validate their `type` like any other.

## Leader election and its limits

Sometimes exactly one tab should do a job: hold the WebSocket, poll the server, play notification sounds. Tabs can coordinate over a `BroadcastChannel` ("I am leader", heartbeats, timeouts), but doing it correctly with messages alone is subtle, because tabs can freeze or close without saying goodbye.

The **Web Locks API** solves the hard part: `navigator.locks.request('leader', () => new Promise(() => {}))` grants the lock to one tab and releases it automatically when that tab closes. A common design combines the two — the lock decides the leader, and the channel carries data from the leader to the others (for example, messages received on the single shared WebSocket).

## How it compares

| Mechanism | Who receives | Cross-origin | Data | Notes |
|---|---|---|---|---|
| `BroadcastChannel` | All same-origin contexts on the channel, except sender | No | Structured clone | Workers included; no history |
| `storage` event ([[b3-storage-events]]) | Other same-origin *windows* | No | Strings only, via `localStorage` | Leaves data stored; no workers |
| `MessageChannel` ([[b3-channel-messaging]]) | One port holder | Yes, after transfer | Structured clone + transfer | Point-to-point, needs a handshake |
| Service worker `clients.matchAll()` + `postMessage` | Chosen clients | No | Structured clone | Needs a service worker; can target specific tabs |
| `SharedWorker` ([[b3-shared-workers]]) | Connected ports | No | Structured clone | A central hub with state; not in all mobile browsers |

Before `BroadcastChannel` reached Safari, apps wrote a value to `localStorage` purely to trigger the `storage` event in other tabs. That still works and remains a fallback for old browsers, but it can only carry strings, does not reach workers, and the sender's write itself persists.

## Common mistakes

- **Expecting the sender to receive its own message.** It does not; perform the local action as well as broadcasting.
- **Relying on broadcasts for state.** New tabs miss earlier messages; keep the source of truth durable.
- **Using it across origins.** `app.example.com` and `www.example.com` are different origins and do not share channels. Use `postMessage` through an iframe for that.
- **Sending large payloads.** Each receiver gets a full clone; broadcast small change notifications.
- **Forgetting `close()`.** A channel with a handler keeps the object alive, for example in single-page app (SPA) components that mount repeatedly. Close it on unmount.

## Interview perspective

**"How do you sync logout across tabs?"** `BroadcastChannel` (or the `storage` event as a fallback) to notify, plus a session check on load and server-side session invalidation as the real enforcement. Mentioning that the sender does not get its own message and that there is no history shows real experience.

**"BroadcastChannel versus SharedWorker?"** A channel is a stateless bus; a shared worker is a process with state that tabs connect to.

```quiz
Q: Tab A posts `{ type: 'logout' }` on a `BroadcastChannel('session')`. Tab C is opened one second later and creates the same channel. What does tab C receive?
- [ ] The logout message, replayed when it joins
- [x] Nothing; channels have no history
- [ ] Only the most recent message on that channel
- [ ] An error, because the sender has closed
> A broadcast reaches only channel objects that exist at send time. Late joiners must read durable state, such as a cookie or a session check against the server, when they start.
```

```quiz
Q: Why does `BroadcastChannel.postMessage` not accept a transfer list?
- [ ] Transfer only works between workers
- [x] A broadcast can have many receivers, but a transferred object can have only one owner
- [ ] Structured clone cannot copy `ArrayBuffer`s
- [ ] It does accept one, as the second argument
> Transferring moves ownership of an object to a single receiver. With any number of receivers, the data must be cloned for each of them instead. `ArrayBuffer`s are still sent, just copied.
```

## Practice

1. Implement cart-badge sync across tabs, including a version number and an initial fetch on page load.
2. Add a `storage`-event fallback behind a feature check, and compare what each approach delivers to a dedicated worker.
3. Use Web Locks to elect one tab that polls `/notifications` and broadcasts results to the rest; close the leader tab and watch another take over.

## Quick revision {#quick-revision}

- `new BroadcastChannel(name)`; `postMessage(data)`; `onmessage`; `close()`.
- Receivers: every other channel object with the same name, same origin (and storage partition), open at send time. The sending object is excluded; other objects in the same tab are not.
- Works in windows, iframes, all worker types; Node.js has it too.
- Structured clone per receiver; no transfer list; no `targetOrigin`.
- No history, no acknowledgement, ordering only per sender.
- Use for logout/cart/theme sync and cache invalidation notices; keep state durable elsewhere.
- Leader election: Web Locks for the leader, channel for data.
- Fallback: `localStorage` write + `storage` event (strings only, windows only).

## Key takeaways {#key-takeaways}

- `BroadcastChannel` is a same-origin publish/subscribe bus with no setup beyond a shared name.
- It notifies; it does not store. Late joiners must load current state themselves.
- The sender does not hear its own message, so apply changes locally too.
- Pick it for same-origin fan-out, `MessageChannel` for private pairs and `postMessage` for crossing origins.
