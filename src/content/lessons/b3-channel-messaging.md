---
summary: "`MessageChannel` creates a private, two-ended pipe whose ends (`MessagePort`s) can be handed to an iframe, a popup or a worker. You will learn how ports are created, transferred and started, why a dedicated channel is safer and simpler than window-level messages, and how to build request/response calls on top of one."
difficulty: intermediate
minutes: 35
objectives:
  - Create a `MessageChannel` and explain the relationship between `port1` and `port2`
  - Transfer a port to an iframe or worker after an origin-checked handshake
  - Explain when a port must be started explicitly and why messages queue until then
  - Implement promise-based request/response messaging over a port
  - Choose between `MessageChannel`, `window.postMessage` and `BroadcastChannel`
---

## Introduction

`window.postMessage` delivers every message to a window's single global `message` event. Everything that talks to that window — your payment iframe, an analytics frame, a browser extension, an attacker's popup — shares the same inbox, so every handler must re-check origin and source on every message and filter out traffic meant for someone else.

A **`MessageChannel`** gives two parties their own private line instead. Creating one produces two connected endpoints, `port1` and `port2`, each a **`MessagePort`**. A message posted on one port arrives only at the other. You keep one port and transfer the other to the frame or worker you want to talk to; from then on, nobody else can post into the conversation, because nobody else holds the port.

`MessageChannel` is part of the HTML standard, available in every browser and in workers, and in Node.js as a global (since Node 15). That lets you run the examples in this lesson directly.

## Before you start

- [[b3-postmessage]] — window-level messaging, origin checks and the structured clone algorithm; ports reuse all of them.
- [[b3-postmessage-structured-clone]] — what can be sent, and what transferring means.
- [[b3-web-workers]] — the other common place ports are sent.

## The intuition

`window.postMessage` is a company's shared reception desk: anyone can walk in and leave a note, so the receptionist checks ID every time. A `MessageChannel` is a private telephone line installed between two offices. You check ID once, when you hand over the handset; after that, anything that comes down the line is from the person you gave it to. The analogy breaks in one place: a handset can be passed on. If the partner transfers its port to a third party, that party now owns the line — ports are capabilities, and whoever holds one can use it.

## Creating a channel

```js title="channel-basic.js"
const { port1, port2 } = new MessageChannel();

port2.onmessage = (event) => {
  console.log('port2 got', event.data);
  port2.postMessage({ reply: event.data.n * 2 });
};
port1.onmessage = (event) => {
  console.log('port1 got', event.data);
  port1.close();
};

port1.postMessage({ n: 21 });
console.log('sent');
```

```output
sent
port2 got { n: 21 }
port1 got { reply: 42 }
```

Three things are visible here. First, the two ports are **entangled**: whatever goes into one comes out of the other, in both directions. Second, delivery is asynchronous — `sent` prints before either handler runs, because each message is queued as a task. Third, a port's `postMessage(data, transfer)` has no `targetOrigin` argument; a port does not belong to a window, so there is nothing to check. The security moved to the moment of handing over the port.

Calling `close()` on either port disentangles the pair; further messages are discarded and the ports stop keeping the event loop (or a Node process) alive.

## Handing a port to another context

The real use is to give one end to a different realm. Ports are **transferable**: you list them in the transfer array of a `postMessage` call, the receiver finds them in `event.ports`, and the sender's copy becomes unusable.

The setup between a page and a cross-origin iframe usually piggybacks on one window-level handshake (browser-only; described from the HTML standard, not run here):

```html title="host.html"
<iframe id="widget" title="Widget" src="https://widget.example.net/app"></iframe>
<script>
  const WIDGET = 'https://widget.example.net';
  const frame = document.getElementById('widget');

  window.addEventListener('message', (event) => {
    if (event.origin !== WIDGET || event.source !== frame.contentWindow) return;
    if (event.data?.type !== 'ready') return;

    const { port1, port2 } = new MessageChannel();
    port1.onmessage = (e) => console.log('from widget:', e.data);
    // Origin checked once; port2 now belongs to the widget alone.
    frame.contentWindow.postMessage({ type: 'connect' }, WIDGET, [port2]);
    port1.postMessage({ type: 'theme', value: 'dark' });
  });
</script>
```

```js title="widget.example.net/app.js (browser)"
const HOST = 'https://shop.example.com';
window.addEventListener('message', (event) => {
  if (event.origin !== HOST || event.data?.type !== 'connect') return;
  const port = event.ports[0];
  port.onmessage = (e) => console.log('from host:', e.data);
  port.postMessage({ type: 'height', px: 420 });
});
window.parent.postMessage({ type: 'ready' }, HOST);
```

After the exchange, neither side needs the window `message` listener for this conversation. Each additional widget gets its own channel, so the host never has to figure out which frame a message came from — the port it arrived on already says so. Messages posted on `port1` before the widget received `port2` are not lost: they wait in the port's queue and are delivered once the other end is started.

The same pattern connects a page to a worker (`worker.postMessage(msg, [port2])`), and is how you connect *two workers to each other* directly: create the channel in the page and send one port to each worker. Service workers use it to reply to a specific client request.

## Starting a port

A port has a **message queue** that is closed until the port is started. Messages that arrive before that are held, not dropped. There are two ways to start it:

- Assigning **`port.onmessage = handler`** starts the port implicitly.
- Using **`port.addEventListener('message', handler)`** does *not*; you must call **`port.start()`** yourself, or the messages sit in the queue forever.

This asymmetry is specified in HTML and is a classic bug in browser code: a listener added with `addEventListener` silently never fires. (Node.js's `MessagePort` behaves differently and starts on `addEventListener` too, so this is one browser detail that a quick Node test will not reveal.) The held queue is also what makes the handshake above safe: the host can post on `port1` immediately, and the widget receives those messages as soon as it assigns `onmessage`.

## Request/response over a port

Messages are fire-and-forget. To call a function in another context and get a result, attach an id to each request and resolve a promise when the reply with that id arrives. This complete program runs both ends in one process, which is enough to see the protocol work:

```js title="port-rpc.js"
// The "server" side: answers requests that arrive on its port.
function serve(port, handlers) {
  port.onmessage = async ({ data }) => {
    try {
      const result = await handlers[data.method](...data.args);
      port.postMessage({ id: data.id, result });
    } catch (err) {
      port.postMessage({ id: data.id, error: err.message });
    }
  };
}

// The "client" side: turns postMessage into promise-returning calls.
function connect(port) {
  let nextId = 1;
  const pending = new Map();
  port.onmessage = ({ data }) => {
    const { resolve, reject } = pending.get(data.id);
    pending.delete(data.id);
    data.error ? reject(new Error(data.error)) : resolve(data.result);
  };
  return (method, ...args) =>
    new Promise((resolve, reject) => {
      const id = nextId++;
      pending.set(id, { resolve, reject });
      port.postMessage({ id, method, args });
    });
}

const { port1, port2 } = new MessageChannel();
serve(port2, {
  add: (a, b) => a + b,
  slow: (ms) => new Promise((r) => setTimeout(() => r(`waited ${ms}`), ms)),
  fail: () => { throw new Error('not allowed'); },
});
const call = connect(port1);

async function main() {
  const results = await Promise.allSettled([
    call('slow', 30), call('add', 2, 3), call('fail'),
  ]);
  for (const r of results) console.log(r.status, r.value ?? r.reason.message);
  port1.close();
}
main();
```

```output
fulfilled waited 30
fulfilled 5
rejected not allowed
```

The `slow` call is sent first and answered last, yet each promise receives the right value, because replies are matched by `id`, not by arrival order. Errors are sent as strings (an `Error` would also clone, but a plain message keeps the protocol language-neutral) and turned back into rejections on the client. In production you would add a timeout that rejects and deletes the pending entry if no reply arrives, since a crashed or navigated frame never answers. Libraries such as Comlink implement exactly this over ports, adding proxies so remote functions look local.

```mermaid title="Request/response matched by id"
sequenceDiagram
  participant C as client (port1)
  participant S as server (port2)
  C->>S: id 1 slow(30)
  C->>S: id 2 add(2, 3)
  S->>C: id 2 result 5
  S->>C: id 1 result "waited 30"
```

## How it works internally

Each `MessagePort` has a **port message queue**; posting serialises the data with the structured clone algorithm and appends it to the *entangled* port's queue, which, once started, dispatches each message as a task on the event loop of the realm that owns that port. Transferring a port moves the queue and its entanglement to the new realm — the browser tracks the pair across processes when the receiver is a cross-site iframe in another renderer. A port that is transferred stops working in the sender (posting on it does nothing), which is why a port can only ever have one owner.

Garbage collection follows the pair: an entangled port with a message handler stays alive while the other side is reachable, which is how a forgotten channel leaks memory. Close ports you are done with.

## Trade-offs and alternatives

| Need | Best fit |
|---|---|
| First contact with a cross-origin frame or popup | `window.postMessage` with origin checks |
| Ongoing private conversation with one context | `MessageChannel` |
| Talk to a dedicated worker you created | `worker.postMessage` (it already has an implicit channel) |
| Notify every same-origin tab and worker | [[b3-broadcast-channel]] |

`MessageChannel` adds a little setup (a handshake to deliver the port) and a resource to close. In exchange it removes repeated origin checks, isolates conversations, and lets you connect contexts that have no direct reference to each other.

## Common mistakes

- **Using `addEventListener` without `start()`.** In browsers the handler never fires. Use `onmessage` or call `start()`.
- **Keeping and using the transferred port.** After transfer, the sender's port is dead; keep `port1`, send `port2`.
- **Sending the port without checking the receiver's origin.** Whoever receives the port owns the channel. Do the origin check before the transfer, and send with an exact `targetOrigin`.
- **No timeouts on requests.** A navigated iframe never replies; pending promises pile up.
- **Never closing ports.** Open entangled ports keep their handlers and closures alive.

## Interview perspective

**"Why use a `MessageChannel` when `postMessage` already exists?"** A private, two-way pipe that only its holders can use; it avoids filtering a shared window inbox, it can link two workers or a worker and an iframe, and it naturally scopes one conversation (often one request).

**"How would you implement RPC between a page and an iframe?"** Handshake on the window channel with origin checks, transfer a port, then send `{ id, method, args }` and resolve pending promises by id, with timeouts and error propagation.

```quiz
Q: In a browser, `port.addEventListener('message', handler)` is registered on a newly received port, but `handler` never runs. What is the most likely cause?
- [ ] Ports cannot carry objects, only strings
- [x] The port was never started; `addEventListener` does not start it, unlike assigning `onmessage`
- [ ] The sender must also call `addEventListener`
- [ ] Ports only work between same-origin documents
> A port's message queue is held until the port is started. Setting `onmessage` starts it implicitly; `addEventListener` does not, so you must call `port.start()`. Ports work across origins and carry any structured-cloneable value.
```

```quiz
Q: A page creates a channel and posts `port2` to a worker with `worker.postMessage(msg, [port2])`. What happens if the page then calls `port2.postMessage('hi')`?
- [ ] The worker receives `'hi'` twice
- [ ] The page's `port1` receives `'hi'`
- [x] Nothing useful: the page's `port2` was transferred and is no longer entangled
- [ ] It throws a `DataCloneError`
> Transferring moves ownership. The page's `port2` object is left detached, so posting on it delivers nothing. The page should use `port1`, which is still entangled with the worker's `port2`.
```

## Practice

1. Run `port-rpc.js`, then add a `timeoutMs` option to `connect` that rejects and cleans up pending calls.
2. In a browser, create two dedicated workers and connect them directly with a channel created in the page; have one worker send numbers to the other without passing through the page.
3. Rewrite a parent/iframe integration that uses window-level messages so that it uses one port per iframe.

## Quick revision {#quick-revision}

- `new MessageChannel()` → `{ port1, port2 }`, two entangled `MessagePort`s; messages posted on one arrive at the other.
- Port `postMessage(data, transfer)` has no `targetOrigin`; security is in who receives the port.
- Deliver a port by transferring it: `win.postMessage(msg, origin, [port2])`; receiver reads `event.ports[0]`; sender's copy dies.
- Port queues hold messages until started: `onmessage =` starts implicitly; `addEventListener` needs `port.start()` (browser rule).
- Messages are structured-cloned, asynchronous, ordered per port.
- RPC: `{ id, method, args }` + map of pending promises + timeouts.
- `close()` disentangles; close ports to avoid leaks.
- Use for private ongoing channels, worker-to-worker links, per-request replies.

## Key takeaways {#key-takeaways}

- A `MessageChannel` is a private two-way pipe; holding a port is the permission to use it.
- Check origin once, when transferring the port, instead of on every message.
- Remember the start rule: `onmessage` starts a port, `addEventListener` does not.
- Request/response needs ids, a pending map, error propagation and timeouts.
