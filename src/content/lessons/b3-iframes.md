---
summary: An iframe embeds a whole second document, with its own window, history and origin, inside your page. You will learn how that nested document relates to its parent, what each origin can and cannot touch, how to restrict an embed with `sandbox`, how iframes load, and which attacks they enable or prevent.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a nested browsing context is and how `contentWindow`, `parent` and `top` connect frames
  - Predict which cross-frame property accesses succeed and which throw, based on origin
  - Choose `sandbox` tokens for an untrusted embed and explain why `allow-scripts` with `allow-same-origin` is dangerous
  - Control iframe loading cost with `loading="lazy"`, facades and correct load-event handling
  - Defend a site against clickjacking and harden third-party embeds with `allow`, `referrerpolicy` and `sandbox`
---

## Introduction

Some content on a page is not yours. A YouTube player, a Stripe card form, a map, a chat widget, an ad, a preview of user-written HTML: each of these is a complete web page built by someone else, and you want it to appear inside a rectangle on your page without letting it read your user's data or break your layout.

The `<iframe>` element (inline frame) solves this. It does not paste markup into your Document Object Model (DOM); it creates a **nested browsing context** — a second, independent browser "tab" that lives inside a box in your page. That nested context has its own `window`, its own `document`, its own JavaScript globals, its own event loop tasks and, crucially, its own **origin**. If the embedded page comes from a different origin, the browser's same-origin policy keeps the two documents almost completely apart.

That separation is the whole point. It is why payment providers ship card fields as iframes (your scripts cannot read the card number), why code playgrounds render user code in iframes (the user's code cannot steal your session), and why attackers like to put *your* site in *their* iframe (clickjacking). Understanding iframes is the base for everything else in this module: [[b3-postmessage]] is how separated frames talk, [[b3-channel-messaging]] gives them private pipes, and [[b3-cross-document-embedding]] combines the pieces into real widget architectures.

## Before you start

- [[b3-same-origin]] — what an origin is (scheme, host, port) and why the browser isolates them; every rule below depends on it.
- [[b3-origin-definition]] — exact origin comparison, including opaque `"null"` origins.
- [[b3-browser-event-loop]] — tasks and events; a frame's `load` event and messages are queued tasks.
- [[b3-lazy-loading]] — the general `loading="lazy"` mechanism, reused here for frames.

## The intuition

Picture an apartment building. Your page is one apartment; an iframe is a window in your wall that looks into a neighbour's apartment. You can see their living room and set the size of the window, but you cannot reach through it and open their drawers, and they cannot reach into yours. If the neighbour is family (same origin), the wall has a door and you can walk in freely. If the neighbour is a stranger (cross-origin), the only thing you can do is knock and pass a note through a slot — that slot is `postMessage`.

The analogy stops working in one place: the neighbour's apartment is drawn *inside* your rectangle, so you control where it sits and how big it is, and a malicious host can even make it invisible. That gap — the parent controls presentation but not content — is where clickjacking comes from.

## What an iframe creates

A minimal embed looks like this:

```html title="index.html"
<iframe
  src="https://player.example.net/video/42"
  title="Product demo video"
  width="640"
  height="360"
></iframe>
```

When the parser reaches this element, the browser creates a new browsing context (the HTML standard now calls it a child **navigable**). It starts with an initial `about:blank` document, then navigates to `src`. From that point it behaves like a tab: it has its own `Window` object, runs its own scripts, can navigate (links clicked inside it change only the frame), and its navigations join the **joint session history** of the tab — which is why the browser Back button can step backwards through navigations that happened inside an iframe.

The parts that matter for code are a small set of references:

| From | Expression | Gives you |
|---|---|---|
| Parent | `iframe.contentWindow` | The child's `WindowProxy` (always available) |
| Parent | `iframe.contentDocument` | The child's `document`, or `null` if cross-origin |
| Parent | `window.frames[0]`, `window.length` | Child windows by index, and how many there are |
| Child | `window.parent` | The window one level up (itself at the top) |
| Child | `window.top` | The outermost window of the tab |
| Child | `window.frameElement` | The `<iframe>` element in the parent, or `null` if cross-origin |

Two other ways to give a frame content are worth knowing. `srcdoc` supplies the HTML inline (`<iframe srcdoc="<p>Hello</p>">`); such a document inherits the parent's origin unless sandboxed, so treat it exactly like same-origin code. And `name` gives the frame a target name, so `<a target="preview">` or `<form target="preview">` loads into it.

> [!TIP] Always set `title`
> Screen readers announce an iframe by its `title`. An untitled frame is announced as "frame" with no hint of what is inside, which fails WCAG 4.1.2. Give every iframe a short descriptive title.

## Same-origin versus cross-origin frames

When the child document has the **same origin** as the parent, the two are effectively one application. The parent can read and modify `iframe.contentDocument`, call functions defined in the child, and the child can call `parent.someFunction()`. This is occasionally useful (an editor preview pane, a legacy admin panel), but nothing is isolated.

When the origins differ, the same-origin policy applies to the `WindowProxy`. The browser still hands out the object — you need *something* to call `postMessage` on — but nearly every property access throws a `SecurityError`. The small set of members that stay accessible across origins is defined by the HTML standard:

| Accessible cross-origin | Notes |
|---|---|
| `postMessage()` | The supported way to communicate |
| `location` | Write only (`location.href = …`, `location.replace()`); reading throws |
| `close()`, `closed`, `focus()`, `blur()` | Mainly for popups |
| `frames`, `length`, `window`, `self`, `top`, `parent`, `opener` | Navigating the window tree only |

So a parent at `https://shop.example.com` embedding `https://pay.example.net` sees this behaviour (browser-only code; described from the standard, not run here):

```js title="parent.js (browser)"
const frame = document.querySelector('iframe');
frame.addEventListener('load', () => {
  console.log(frame.contentDocument);       // null — cross-origin
  console.log(frame.contentWindow.length);  // number of frames inside, allowed
  try {
    frame.contentWindow.document;           // forbidden property
  } catch (err) {
    console.log(err.name);                  // "SecurityError"
  }
});
```

Notice that `length` *is* readable. That small leak is real: an attacker who frames your page can count its sub-frames and infer state ("a logged-in page has three frames"). Leaks like this are called cross-site leaks (XS-leaks), and they are one reason sites block framing altogether (see the security section below).

### How it works internally

Modern browsers isolate frames by process as well as by policy. Chromium's **site isolation** (on by default on desktop since Chrome 67) runs a cross-site iframe in a different renderer process from its parent — an out-of-process iframe (OOPIF). Firefox ships the same idea as Fission. The parent process composites both frames' pixels into one page, and input events are routed to whichever process owns the frame under the pointer. Because the memory is in another process, even a renderer bug or a Spectre-style side channel in the parent cannot read the child's data. See [[b3-site-isolation]] and [[b3-cross-site-iframes]].

Same-site but cross-origin frames (for example `a.example.com` inside `b.example.com`) may share a process in Chromium, but the same-origin policy still blocks DOM access. Process isolation is a defence in depth; the policy is what your code observes.

## sandbox Attribute {#b3-iframe-sandbox}

The `sandbox` attribute switches an iframe into a heavily restricted mode, then lets you grant back individual capabilities with **tokens**. It exists for content you are willing to display but not to trust: user-written HTML, ads, previews of email bodies, code playground output, or a third-party widget whose script you have not audited.

An empty attribute applies every restriction at once:

```html
<iframe sandbox src="/user-content/post-123.html" title="User post"></iframe>
```

A frame sandboxed this way:

- runs no scripts at all, including inline handlers and `javascript:` URLs;
- gets a unique **opaque origin**, which serialises as the string `"null"` — so even if the page is served from your own domain, it cannot read your cookies, `localStorage` or DOM, and it is cross-origin to everything;
- cannot submit forms, open popups, show `alert`/`confirm`/`prompt` dialogs, start downloads, lock the pointer or orientation, or navigate the top-level page;
- cannot use plugins.

The opaque origin is the most important effect and the least obvious. The document's URL is still `https://yoursite.com/user-content/post-123.html`, but its *origin* is a fresh unique value that equals nothing, not even another sandboxed frame. That is what keeps a malicious post from reading your session.

Each token re-enables one capability:

| Token | Re-enables |
|---|---|
| `allow-scripts` | JavaScript execution |
| `allow-same-origin` | The document's real origin instead of an opaque one |
| `allow-forms` | Form submission |
| `allow-popups` | `window.open`, `target="_blank"` |
| `allow-popups-to-escape-sandbox` | Popups opened from the frame are *not* sandboxed (needed for "open in new tab" links to real sites) |
| `allow-modals` | `alert`, `confirm`, `prompt`, `print` |
| `allow-downloads` | Downloads triggered from the frame |
| `allow-top-navigation-by-user-activation` | Navigating the top page, only from a user click |
| `allow-top-navigation` | Navigating the top page at any time |
| `allow-pointer-lock`, `allow-orientation-lock`, `allow-presentation` | Those specific APIs |
| `allow-storage-access-by-user-activation` | Calling the Storage Access API |

A typical configuration for a code playground preview is `sandbox="allow-scripts allow-modals"`: the user's code runs and can call `alert`, but in an opaque origin, so it cannot touch the playground's cookies or storage. The preview and the editor then talk through [[b3-postmessage]].

### The dangerous combination

`allow-scripts allow-same-origin` together, on a document served from **the parent's own origin**, cancels the sandbox. The framed script runs with the real origin, which is the parent's origin, so it can reach `parent.document`, find its own `<iframe>` element, remove the `sandbox` attribute and reload itself unsandboxed. Browsers warn about this in the console for exactly this reason. The combination is reasonable only when the framed content comes from a *different* origin (for example a separate `usercontent.example` domain), where the real origin is already isolated by the same-origin policy and the sandbox is an extra layer.

> [!WARNING] Changes apply on the next navigation
> Sandbox flags are captured when the frame navigates. Adding or removing `sandbox` tokens on an already-loaded frame changes nothing until it loads a new document. Set the attribute before setting `src`.

### Consequences of the opaque origin

Because a sandboxed frame without `allow-same-origin` has origin `"null"`, several things behave differently and surprise people:

- Messages it sends arrive with `event.origin === "null"`. You cannot verify *which* sandboxed frame sent them by origin; compare `event.source` against your frame's `contentWindow` instead (see [[b3-postmessage-origin-check]]).
- You cannot address it with a specific `targetOrigin` in `postMessage`; you must use `"*"`, which is safe only because you are posting to a window reference you created.
- Requests it makes carry `Origin: null`, so [[b3-cors]] responses must not allow `null` casually — any sandboxed attacker page can produce that origin too.
- Storage APIs such as `localStorage` throw a `SecurityError`.

The same restrictions can also be applied from the server with the Content Security Policy (CSP) `sandbox` directive (`Content-Security-Policy: sandbox allow-scripts`), which sandboxes a document even when it is opened directly in a tab rather than framed. That is useful for a user-content domain. See [[b3-csp]].

## iframe Loading & Lazy Loading {#b3-iframe-loading}

Every iframe is a full page load: an HTML document, its CSS, its scripts, its fonts and often its own third-party trackers. A single video embed commonly costs several hundred kilobytes of JavaScript and many requests. Loading strategy therefore matters more for iframes than for almost any other element.

### What happens by default

An iframe with a `src` starts loading when the parser inserts it. Its loading competes for bandwidth with your page's own resources, and — easy to forget — the parent's `window` `load` event waits for every eagerly loaded iframe to finish loading too. A slow ad frame therefore delays anything you have hooked to `load`. It does not delay `DOMContentLoaded`, which fires once the parent's own HTML is parsed.

The iframe element fires its own `load` event when the frame's document finishes loading. Two details trip people up:

1. `load` fires even when the server returned a 404 or 500 page — an error page is still a document. There is no reliable `error` event for HTTP failures. Cross-origin, you cannot inspect the content to tell; the framed page must report its own status with `postMessage`.
2. A frame created without `src` has already completed loading its initial `about:blank` document by the time you attach a listener in some browsers, and others fire `load` for it asynchronously. Attach the listener *before* setting `src`, and ignore loads where the URL is still `about:blank` if that matters to you.

```js title="embed.js (browser)"
const frame = document.createElement('iframe');
frame.title = 'Order status';
// Listener first, src second, so no load event can be missed.
frame.addEventListener('load', () => console.log('frame document loaded'));
frame.src = 'https://status.example.net/orders/991';
document.body.append(frame);
```

### Native lazy loading

`loading="lazy"` tells the browser to defer fetching the frame until it is close to the viewport, using the same distance-from-viewport logic as lazy images (see [[b3-lazy-loading]] and [[b3-lazy-loading-iframes]]):

```html
<iframe
  src="https://maps.example.net/embed?q=office"
  title="Map to our office"
  width="600"
  height="400"
  loading="lazy"
></iframe>
```

It is supported in Chromium (since Chrome 77), Safari 16.4 and Firefox 121. Browsers without support ignore the attribute and load eagerly, so it is a safe progressive enhancement. A lazy frame that is never scrolled near does not hold up the parent's `load` event at all. Set `width` and `height` (or a CSS `aspect-ratio`) so the reserved box does not shift layout when the content arrives — [[b3-cls]] counts that shift.

Never lazy-load a frame that is visible on first paint; it only adds delay to something the user is already looking at.

### Facades

Even a lazy frame loads the full embed the moment the user scrolls past it, whether or not they press play. A **facade** goes further: render a static placeholder (a thumbnail image and a play button) and create the real iframe only on click. The cost of the embed is paid only by users who actually use it. Most video and chat-widget performance guides recommend this; the trade-off is one extra click-to-content delay and the need to move focus into the new frame for keyboard users.

### Reloads, history and moving frames

Several operations restart the frame's document, which surprises people who think of iframes as ordinary elements:

- **Setting `src`** navigates the frame and, after the first load, adds an entry to the tab's session history, so the user's Back button rewinds the iframe instead of leaving your page. Use `frame.contentWindow.location.replace(url)` to navigate without a history entry; `location.replace` is permitted cross-origin.
- **Removing an iframe from the DOM** destroys its browsing context. Re-inserting it loads the document from scratch, losing its state.
- **Moving an iframe** with `appendChild` or `insertBefore` is a remove plus an insert, so it reloads too. This is why reordering a list of embedded players in a framework can restart every video. Chrome 133 added `Element.prototype.moveBefore()`, which moves a node while preserving iframe state; check support before relying on it.

## iframe Security Considerations {#b3-iframe-security}

Iframe security has two directions, and you need to defend both: **your page being framed by someone else**, and **you framing someone else's content**.

### Being framed: clickjacking

In **clickjacking**, an attacker's page loads your page in an iframe, makes it transparent with `opacity: 0`, and positions it so that your "Delete account" or "Transfer" button sits exactly under a harmless-looking button on their page. The victim, logged in to your site, clicks what they think is "Play video" and actually clicks your button. Their cookies go with the framed request, so the action is authenticated. See [[b3-clickjacking]].

JavaScript "frame busting" (`if (top !== self) top.location = self.location`) was the old defence and is unreliable: the attacker can sandbox the frame without `allow-top-navigation`, and modern browsers block top navigation from a cross-origin frame without user activation anyway (see [[b3-frame-busting]]). The real defence is an HTTP response header that tells the browser not to render your page inside someone else's frame:

```http
Content-Security-Policy: frame-ancestors 'self' https://partner.example.com
X-Frame-Options: SAMEORIGIN
```

`frame-ancestors` (see [[b3-csp-frame-ancestors]]) is the modern control: it accepts a list of allowed embedders and checks every ancestor in the chain, not only the direct parent. `X-Frame-Options` (see [[b3-x-frame-options]]) is the older header with only `DENY` and `SAMEORIGIN`; when both are present, browsers that support `frame-ancestors` ignore `X-Frame-Options`. Sending both covers old clients. Note that these must be response headers; `frame-ancestors` in a `<meta>` CSP tag is ignored.

### Framing others: limiting what the embed can do

When you embed third-party content you are trusting it with a rectangle of your page and some capabilities. Narrow that trust with three attributes:

- **`sandbox`** (above) — restrict scripting, forms, popups and navigation; especially `allow-top-navigation`, which otherwise lets an ad redirect your whole page.
- **`allow`** — the iframe's **Permissions Policy** (see [[b3-permissions-policy]]). Powerful features like camera, microphone, geolocation, fullscreen and payment are disabled in cross-origin frames unless you delegate them: `allow="camera; microphone"` or `allow="fullscreen"`. Delegate only what the widget needs. You can scope a feature to an origin: `allow="geolocation https://maps.example.net"`.
- **`referrerpolicy`** — controls the `Referer` header sent when loading the frame; `referrerpolicy="no-referrer"` or `strict-origin` avoids leaking the full URL of your page (which may contain IDs or tokens) to the embed provider. See [[b3-referrer-policy]].

### Storage and cookies in third-party frames

A frame from another site is a **third-party context**. Browsers now partition most storage in such frames: `localStorage`, IndexedDB, caches and service workers of `widget.example.net` embedded on `shop.example.com` are kept separate from the same widget's storage on `news.example.org`, so the widget cannot use storage to follow users across sites (Chrome 115+, Firefox and Safari all partition). Third-party cookies are blocked by default in Safari and Firefox; Chrome still allows them unless the user restricts them. An embed that genuinely needs its first-party cookies, such as a comments widget that should know who is logged in, requests them with the Storage Access API after a user gesture (see [[b3-sop-storage-access]]).

### Trusting what crosses the boundary

The frame boundary protects you only if you validate the messages that cross it. Any page can `postMessage` to your window, so a message listener that does not check `event.origin` and `event.source` turns isolation back into a hole. That is the subject of [[b3-postmessage-origin-check]].

## Worked example: a safe preview pane

A markdown editor shows a live preview of user-written HTML. The requirements: the preview must run no script that can reach the editor's session, links in the preview should open in a new, unrestricted tab, and the preview must not navigate the editor away.

```html title="editor.html"
<textarea id="source"><h1>Hi</h1><a href="https://example.org">link</a></textarea>
<iframe
  id="preview"
  title="Preview"
  sandbox="allow-popups allow-popups-to-escape-sandbox"
  width="600"
  height="300"
></iframe>
<script>
  const source = document.getElementById('source');
  const preview = document.getElementById('preview');
  const render = () => {
    // A <base> makes plain links open in a new tab, which allow-popups permits.
    preview.srcdoc = '<base target="_blank">' + source.value;
  };
  source.addEventListener('input', render);
  render();
</script>
```

Walk through the decisions. `srcdoc` would normally give the preview the editor's own origin, but `sandbox` without `allow-same-origin` replaces it with an opaque origin, so even a `<script>` in the user's HTML would be harmless — and without `allow-scripts` it will not run at all. `allow-popups` lets links open new tabs; `allow-popups-to-escape-sandbox` makes those tabs normal pages, otherwise the linked site would load sandboxed and break. Top navigation is not granted, so `<a target="_top">` in the user's HTML does nothing. Each keystroke replaces `srcdoc`, which reloads the frame; for a large document you would debounce `render`.

If the preview needed to run the user's scripts (a code playground), you would add `allow-scripts` — still without `allow-same-origin` — and receive output via `postMessage`.

## In real systems

- **Payments.** Stripe Elements, Adyen and Braintree render card inputs in iframes from their own origin. The merchant's page never touches the card number, which keeps the merchant out of most Payment Card Industry (PCI) compliance scope.
- **Embeds.** YouTube, Google Maps, Figma, CodePen and social posts are iframes. Performance teams replace them with facades or `loading="lazy"`.
- **User content.** GitHub, Google and others serve user-uploaded HTML from a separate domain (for example `githubusercontent.com`) so that even unsandboxed content is cross-origin to the main application.
- **Micro-frontends and legacy apps.** Some large organisations embed independently deployed apps as iframes to get hard isolation, accepting the cost in communication and layout (see [[b3-cross-document-embedding]]).
- **Auth.** Old "silent refresh" flows loaded an identity provider in a hidden iframe; third-party-cookie restrictions have broken many of them, which is why modern OAuth uses refresh tokens or redirects instead.

## Trade-offs and alternatives

| Approach | Isolation | Cost | Use when |
|---|---|---|---|
| Cross-origin iframe | Strong (origin + process) | Full page load, messaging only, fixed rectangle | Untrusted or third-party content, payments |
| Sandboxed iframe | Strong, configurable | As above | User-generated HTML, previews |
| Same-origin iframe | None | Full page load | Rarely; legacy or print previews |
| Third-party `<script>` | None — runs as your origin | Cheaper, integrates with your DOM | Vendor you fully trust |
| Shadow DOM / Web Component | Style isolation only | Cheap | Your own components |

The iframe's main costs are performance (a second document and often a second process), layout rigidity (the parent must size the box; content cannot overflow it), and communication friction (asynchronous messages instead of function calls).

## Common mistakes

- **Expecting `contentDocument` cross-origin.** It is `null`, and other property reads throw. Design for `postMessage` from the start.
- **Using `sandbox="allow-scripts allow-same-origin"` on same-origin content.** The frame can remove its own sandbox. Serve untrusted content from another origin, or drop `allow-same-origin`.
- **Treating `load` as success.** It fires for error pages too. Have the framed page post a "ready" message.
- **Forgetting `frame-ancestors`.** Without it, any site can frame your logged-in pages. Set it on every HTML response, not only the login page.
- **Lazy-loading above-the-fold frames.** This delays visible content; use `loading="lazy"` only below the fold.
- **Moving iframes around the DOM.** Each move reloads the document. Keep embedded frames at stable positions or hide them with CSS instead of detaching them.
- **No `title`.** Assistive technology cannot describe the frame.

## Interview perspective

**"What can a parent page access inside a cross-origin iframe?"** Almost nothing: the `WindowProxy` exposes `postMessage`, writable `location`, `close`, `focus`/`blur`, `closed` and the frame-tree properties. A strong answer adds *why* — reading would let any site read your bank balance in a frame — and mentions that `length` still leaks frame counts.

**"How would you safely render user-supplied HTML?"** A sandboxed iframe without `allow-same-origin` (opaque origin), ideally on a separate domain, plus a CSP. Mention that sanitising HTML is a second layer, not a substitute.

**"Explain clickjacking and its fix."** Transparent framing over a decoy; fix with `Content-Security-Policy: frame-ancestors` (and `X-Frame-Options` for old browsers), not JavaScript frame busting.

Follow-ups often probe the `allow-scripts allow-same-origin` escape and why an iframe reloads when moved.

```quiz
Q: A page on `https://app.example.com` embeds a sandboxed iframe with `sandbox="allow-scripts"` and `src="/widgets/chart.html"`. What is the frame's origin?
- [ ] `https://app.example.com`, because the URL is same-origin
- [x] An opaque origin that serialises as `"null"`
- [ ] `about:blank`
- [ ] It has no origin until it calls `postMessage`
> Without `allow-same-origin`, a sandboxed document gets a fresh opaque origin regardless of its URL. That is why it cannot read `app.example.com` cookies or storage. The URL being same-origin is the tempting answer, but sandboxing deliberately overrides it.
```

```quiz
Q: Why is `sandbox="allow-scripts allow-same-origin"` on a frame that loads a page from the parent's own origin considered unsafe?
- [ ] Scripts in the frame can read cross-origin cookies
- [ ] The browser ignores both tokens when combined
- [x] The framed script has the parent's origin, so it can reach the parent DOM and remove its own sandbox attribute
- [ ] It disables the same-origin policy for the whole tab
> With its real origin and scripting enabled, the frame is same-origin with its parent and can edit `parent.document`, including its own `<iframe>` element. After a reload it runs unsandboxed. From a different origin the combination is fine, because the same-origin policy still separates the two.
```

```quiz
Q: An embedded ad frame is slow. Which parent event does it delay when loaded eagerly?
- [ ] `DOMContentLoaded`
- [x] `window` `load`
- [ ] Neither, iframes load independently
- [ ] Both
> The parent's `load` event waits for subresources including eager iframes. `DOMContentLoaded` depends only on parsing the parent's HTML (and deferred scripts), so it is unaffected. A lazy frame that is never reached does not delay `load` either.
```

## Practice

1. Create two local pages on different ports (different origins). From the parent, log `contentDocument`, `contentWindow.length` and try reading `contentWindow.location.href`. Predict each result first.
2. Build the preview pane above, then add `<script>alert(document.cookie)</script>` to the source. Explain what happens with no tokens, with `allow-scripts`, and with `allow-scripts allow-modals`.
3. Replace a YouTube embed on a test page with a click-to-load facade. Compare the number of requests on initial load in the DevTools Network panel.
4. Add `Content-Security-Policy: frame-ancestors 'none'` to a local server response and confirm that framing the page now shows an error in the console.

## Quick revision {#quick-revision}

- An iframe creates a nested browsing context: own `window`, `document`, history entries, origin.
- Parent → child: `iframe.contentWindow` (always), `contentDocument` (same-origin only). Child → up: `parent`, `top`, `frameElement` (same-origin only).
- Cross-origin `WindowProxy` allows only `postMessage`, write-only `location`, `close`/`closed`/`focus`/`blur` and frame-tree properties; anything else throws `SecurityError`.
- Cross-site frames run in separate processes (site isolation / Fission).
- `sandbox` (empty) = no scripts, opaque `"null"` origin, no forms, popups, modals, downloads or top navigation. Tokens grant back capabilities; flags apply on next navigation.
- Never combine `allow-scripts` + `allow-same-origin` for same-origin content.
- Eager frames delay the parent `load` event; `loading="lazy"` defers off-screen frames; facades defer until click.
- Iframe `load` fires on error pages too; setting `src` adds history entries; moving or removing a frame reloads it.
- Clickjacking defence: `Content-Security-Policy: frame-ancestors` (+ `X-Frame-Options`); not JS frame busting.
- Harden embeds with `sandbox`, `allow` (Permissions Policy delegation) and `referrerpolicy`; third-party frames get partitioned storage.

## Key takeaways {#key-takeaways}

- An iframe is a whole second page with its own origin, not a chunk of your DOM.
- Cross-origin frames can only exchange messages; design the communication protocol up front.
- `sandbox` turns any document into an untrusted, opaque-origin page, and its tokens should be granted one at a time.
- Iframes are expensive: lazy-load or use facades for anything below the fold or behind a click.
- Protect your own pages from being framed with `frame-ancestors`, and protect your page from embeds with `sandbox`, `allow` and message validation.
