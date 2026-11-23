---
summary: "Powerful browser features such as location, camera and notifications are gated behind user permission. You will learn how the Permissions API reports a permission's state without prompting, how permission decisions are made, stored and revoked, and how to design UI that asks at the right moment."
difficulty: intermediate
minutes: 45
objectives:
  - Explain what a "powerful feature" is and why browsers gate it behind a permission
  - Use `navigator.permissions.query()` to read a permission's state and react to changes
  - Trace the lifecycle of a permission from `prompt` to `granted` or `denied`, including dismissals and one-time grants
  - Design a permission flow that asks in context, after a user action, and degrades gracefully when denied
  - Distinguish the Permissions API from Permissions Policy and from each feature's own request method
---

## Introduction

A web page is code from a stranger. You load it by clicking a link, and the browser runs it with no installation step and no review. That is fine for drawing text and buttons, but some features would be dangerous in a stranger's hands: knowing where you are, turning on your camera, showing system notifications after you leave, reading your clipboard. The web platform calls these **powerful features**, and the browser lets a page use one only after the user has said yes.

Each powerful feature has its own way of triggering that question. `getCurrentPosition()` asks for location, `getUserMedia()` asks for the camera, `Notification.requestPermission()` asks for notifications. What they lacked for years was a common way to ask the *browser* — not the user — "what is the current answer?" Without it, a page could not tell whether pressing a "Find stores near me" button would show a prompt, work silently, or fail at once, so it could not label the button honestly.

The **Permissions API** fills that gap. Its main method, `navigator.permissions.query()`, returns the current state of a named permission — `granted`, `denied` or `prompt` — without ever showing a prompt, and lets you subscribe to changes. It is a read-only status window: it does not grant anything by itself.

This lesson covers the API, the life of a permission decision inside the browser, and the UX rules that decide whether users say yes. The device APIs that follow in this module — [[b3-geolocation]], [[b3-media-devices]], [[b3-notifications-api]] — all plug into this model.

## Before you start

- [[b1-promises]] and [[b1-async-await]] — `query()` returns a promise, and every example awaits it.
- [[b3-same-origin]] — permissions are stored per origin, so you need to know what an origin is.
- [[b3-https-browser]] — almost every powerful feature exists only in a **secure context** (HTTPS or `localhost`).
- [[b3-iframes]] — helpful for the section on embedded content.

## The intuition

Think of a building with a front desk. Some rooms (the lobby, the café) are open to everyone. Others — the server room, the roof — need the owner's sign-off. Each locked room has its own intercom that calls the owner: "Visitor from `maps.example` wants the location room. Allow?" That intercom is the feature's own request method.

The Permissions API is the clipboard at the front desk that lists, for each visitor and each room, what the owner last said: allowed, refused, or never asked. A visitor can read their own line on the clipboard, but reading it never rings the owner, and they cannot write on it.

The analogy stops in one place: the owner can change their mind at any time from the browser's settings, without the visitor doing anything. The clipboard updates, and the API can tell the page that it did.

## Powerful features and secure contexts

A **powerful feature** is any API the specifications mark as needing express permission. The registry in the Permissions specification gives each one a **permission name** — a string like `"geolocation"` — which is what you pass to `query()`. Common ones:

| Permission name | Feature it guards | How the feature itself asks |
|---|---|---|
| `geolocation` | [[b3-geolocation]] | first `getCurrentPosition()` / `watchPosition()` call |
| `notifications` | [[b3-notifications-api]] | `Notification.requestPermission()` |
| `push` | [[b3-sw-push-notifications]] | `pushManager.subscribe()` |
| `camera`, `microphone` | [[b3-getusermedia]] | `getUserMedia()` |
| `persistent-storage` | durable storage | `navigator.storage.persist()` |
| `clipboard-read`, `clipboard-write` | async clipboard (Chromium names) | `navigator.clipboard.readText()` |
| `screen-wake-lock` | Screen Wake Lock | `navigator.wakeLock.request()` |
| `midi` | Web MIDI | `navigator.requestMIDIAccess()` |

Support for each *name* varies by browser even where the API itself exists. Chrome, Edge, Firefox and Safari (16 and later) all ship `navigator.permissions.query()`, but, for example, the clipboard names are Chromium-only, and `camera`/`microphone` arrived in Firefox later than elsewhere. Always treat an unknown name as "I cannot tell" rather than as an error in your app.

Nearly all powerful features also require a **secure context**: a page served over HTTPS, or from `localhost`/`127.0.0.1` during development. On plain HTTP the feature is usually missing entirely — `navigator.mediaDevices` is `undefined`, `navigator.geolocation` calls fail with a permission error. The reason is simple: a permission is granted to an *origin*, and on HTTP anyone on the network path can inject script into that origin and inherit its camera access. You can check with the global `isSecureContext` boolean.

## navigator.permissions.query() {#b3-permission-query}

`navigator.permissions.query()` is the method that reports the state of one permission for the current page. You pass a **permission descriptor** — an object whose `name` is a permission name — and it resolves to a `PermissionStatus` object. It never shows a prompt, so it is safe to call on page load.

```js
const status = await navigator.permissions.query({ name: 'geolocation' });

console.log(status.name);  // "geolocation"
console.log(status.state); // "granted", "denied" or "prompt"

status.addEventListener('change', () => {
  console.log('geolocation is now', status.state);
});
```

This needs a browser; it was not run here. The three states mean:

- **`granted`** — the user (or a browser policy) has allowed the feature. Calling the feature will work without a prompt.
- **`denied`** — the user has blocked it, or something outside the user's choice blocks it (enterprise policy, a Permissions Policy on the frame, an insecure context). Calling the feature will fail without a prompt.
- **`prompt`** — no lasting decision exists. Calling the feature will ask the user. This is the state for a first visit, and also the state after a user dismisses a prompt or after a one-time grant expires.

### Reacting to changes

The `PermissionStatus` object is *live*: the browser updates its `state` and fires a `change` event whenever the decision changes — for instance when the user clicks the padlock icon and flips location from "Allow" to "Block" while your page is open. That makes it the right place to keep UI in sync, instead of polling.

```js
async function watchPermission(name, onState) {
  try {
    const status = await navigator.permissions.query({ name });
    onState(status.state);
    status.onchange = () => onState(status.state);
  } catch {
    // Unknown name in this browser: we cannot know until we try the feature
    onState(undefined);
  }
}

watchPermission('geolocation', (state) => {
  document.querySelector('#locate').textContent = locationButton(state);
});
```

`locationButton` is a pure function that turns a state into a label. Keeping that decision separate from the browser call means you can reason about it — and test it — on its own:

```js
// What the UI should show for each permission state
function locationButton(state) {
  switch (state) {
    case 'granted':
      return 'Show my location';          // calling the API will not prompt
    case 'prompt':
      return 'Use my location (asks once)'; // the click will trigger a prompt
    case 'denied':
      return 'Location blocked - see site settings'; // the API will fail at once
    default:
      return 'Use my location';            // query unsupported: just try the API
  }
}

for (const s of ['granted', 'prompt', 'denied', undefined]) {
  console.log(String(s).padEnd(9), '->', locationButton(s));
}
```

```output
granted   -> Show my location
prompt    -> Use my location (asks once)
denied    -> Location blocked - see site settings
undefined -> Use my location
```

The `denied` label is the important one. Once a user blocks a permission, the page **cannot ask again** — the feature fails immediately and no prompt appears. The only way back is for the user to change the setting in the browser's site settings, so the honest UI tells them where that is instead of showing a button that silently does nothing.

### Descriptors with extra fields

Some permissions take more than a name, because the same feature has variants with different risk:

```js
// Push: Chrome only supports subscriptions that always show a notification
await navigator.permissions.query({ name: 'push', userVisibleOnly: true });

// MIDI with system-exclusive messages (can reprogram devices) is a stronger permission
await navigator.permissions.query({ name: 'midi', sysex: true });
```

In Chrome, querying `push` without `userVisibleOnly: true` rejects, because Chrome never allows silent push.

### What `query()` rejects with

If the browser does not recognise the name, the promise rejects with a `TypeError`. That is why the helper above wraps the call in `try`/`catch`: an unrecognised name says nothing about whether the feature exists, only that this browser cannot report on it. `query()` is also available in workers through `WorkerNavigator.permissions`, so a service worker can check `notifications` before trying to show one.

### What `query()` does not do

There is no standard `navigator.permissions.request()` and no `revoke()`. Both were drafted; `revoke()` shipped briefly behind flags and was removed because letting pages revoke permissions confused users and was rarely useful. To *get* a permission you call the feature itself. To reset one, the user uses browser settings.

### Notification's two vocabularies

`Notification.permission` predates the Permissions API and uses different words: `"default"`, `"granted"`, `"denied"`. Its `"default"` is the same as the Permissions API's `"prompt"`. Both views read the same underlying decision, so they always agree; only the spelling differs.

> [!WARNING] A `prompt` state does not guarantee a prompt
> Browsers may suppress a prompt even when the state is `prompt` — for example Chrome's "quieter" notification UI for sites with low acceptance rates, or a temporary block after repeated dismissals. Your code must handle "I called the feature and nothing visible happened" as a normal outcome, usually by treating it like a denial for this session.

## Permission Lifecycle & Prompts {#b3-permission-lifecycle}

The **permission lifecycle** is the path a single permission takes for one origin: from never asked, through a prompt, to a decision that is stored, possibly expires, and can be changed by the user at any time. Understanding it explains most "why did nothing happen?" bugs with device APIs.

### The states and transitions

```mermaid title="One origin's permission for one feature"
stateDiagram-v2
    [*] --> prompt
    prompt --> granted: "user clicks Allow"
    prompt --> denied: "user clicks Block"
    prompt --> prompt: "user dismisses prompt"
    granted --> prompt: "one-time grant expires"
    granted --> denied: "user changes site settings"
    denied --> granted: "user changes site settings"
    denied --> prompt: "user resets permissions"
```

Every transition into `prompt` from a decision, and every transition out of `denied`, is user-driven or time-driven. No page code moves a permission out of `denied`.

### What triggers a prompt

A prompt appears only when **all** of these hold:

1. The page calls the feature's own method (`getCurrentPosition`, `getUserMedia`, `requestPermission`…). Querying never prompts.
2. The page is a secure context.
3. The state is `prompt`.
4. The frame is allowed to use the feature. A cross-origin iframe is blocked unless the embedding page delegates the feature with a Permissions Policy, e.g. `<iframe allow="camera; geolocation">`. See [[b3-permissions-policy]].
5. The browser does not decide to suppress it.

Some browsers add a sixth rule for certain features: **user activation**. Firefox (since version 72) and Safari only show a notification prompt when `requestPermission()` runs in response to a click or key press; called on page load, it is ignored or auto-denied. Chrome does not require activation for most prompts, but it tracks how users respond and applies quieter UI to sites that ask unprompted.

### Who the prompt names

The prompt names an origin, and the decision is stored for that origin. In an iframe that has been delegated a feature, Chrome and Firefox show the **top-level** origin in the prompt and store the decision against it, because users understand "this website" — the address in the bar — not the third party inside it. This is why a maps widget embedded on two sites asks once per embedding site.

### Dismissing is not denying

A user who closes the prompt with the X, presses Escape, or navigates away has **dismissed** it. The state stays `prompt` and the page can ask again later. Browsers guard against pages that nag: Chrome, for example, places an origin under a temporary automatic block for a feature after the user dismisses its prompt several times in a row, and during that period the feature fails as if denied while `query()` may still say `prompt`. The exact thresholds are browser internals and change between versions, so do not design around them — design so users do not dismiss in the first place.

### How long a decision lasts

Browsers differ here, and the differences matter for testing:

| Browser behaviour | What it means for your code |
|---|---|
| **One-time grants** — Chrome 116+ offers "Allow this time" for location, camera and microphone; Firefox grants are temporary unless "Remember this decision" is ticked | A permission can return to `prompt` after the tab closes; do not cache "granted" in `localStorage` |
| **Safari** stores camera/microphone grants per session by default and offers per-site settings | Expect prompts more often than in Chrome |
| **Auto-revoke** — Chrome can remove permissions from sites the user has not visited for a while | A returning user may be in `prompt` again |
| **Settings changes** at any time from the address-bar padlock | Listen for `change` instead of reading the state once |

The common conclusion: **ask the browser every time**. Cache nothing; call `query()` on load and listen for changes.

### Designing the request

Acceptance rates depend almost entirely on *when* and *why* the user is asked. A prompt on page load, with no context, gets blocked — and a block is close to permanent. The pattern that works is the **pre-prompt** (sometimes called a "double opt-in"):

1. Show your own in-page explanation at the moment the user wants the feature: "Show stores near you? We'll ask your browser for your location."
2. Only when they click your button, call the real API, which shows the browser prompt.
3. If they decline your in-page prompt, you have lost nothing — the browser permission is still `prompt` and you can offer again later.

```js
async function onFindStoresClick() {
  const status = await navigator.permissions
    .query({ name: 'geolocation' })
    .catch(() => null);

  if (status?.state === 'denied') {
    showHelp('Location is blocked. Enable it from the padlock icon in the address bar.');
    return;
  }

  // In a click handler, so browsers that require user activation will show the prompt
  navigator.geolocation.getCurrentPosition(
    (pos) => showStoresNear(pos.coords),
    () => showPostcodeForm(), // denied, dismissed or failed: offer a manual fallback
  );
}
```

The fallback in the error callback matters as much as the success path: a store finder that becomes useless without location punishes the user for saying no. Every permission-gated feature should have a non-permission alternative — a postcode field, a file upload instead of the camera, an email instead of a notification.

## How it works internally

Inside the browser, permission decisions live in a per-profile store keyed by **(origin, permission name)** — in Chromium this is the content-settings system that also backs the site-settings page. When a feature method runs, the browser process (not the page's renderer process, which might be compromised) checks the store, applies Permissions Policy for the frame, checks the secure-context and user-activation rules, and either answers directly or shows the prompt UI. The renderer only receives the result.

`query()` reads the same store through the same checks but skips the prompt step, which is why it can say `denied` for a feature blocked by policy even though the user never saw a prompt. The `PermissionStatus` object registers an observer on the store entry; a settings change in the browser process is pushed to every open page for that origin, which fires `change`.

```mermaid title="Calling a gated feature"
sequenceDiagram
    participant Page
    participant Browser as "Browser process"
    participant User
    Page->>Browser: "getCurrentPosition()"
    Browser->>Browser: "secure context? policy allows frame?"
    Browser->>Browser: "look up (origin, geolocation)"
    alt "stored decision"
        Browser-->>Page: "position, or PERMISSION_DENIED"
    else "state is prompt"
        Browser->>User: "Allow maps.example to know your location?"
        User-->>Browser: "Allow / Block / dismiss"
        Browser-->>Page: "position, or PERMISSION_DENIED"
    end
```

## In real systems

Production apps treat permissions as part of onboarding design. Video-call products (Google Meet, Zoom's web client) show a device-check screen with their own explanation before calling `getUserMedia()`, and display a specific "Camera blocked" guide when `query()` reports `denied`. Messaging apps ask for notifications only after the user has sent their first message, when the value is obvious. Delivery and ride apps fall back to a typed address when location fails.

Analytics teams track permission outcomes (`granted`, `denied`, dismissed) by the moment they were asked, because a single badly timed prompt can lock a large share of users into `denied` with no in-app way to recover.

## Trade-offs and alternatives

The Permissions API is a **status** API, and it is only as good as browser support for each name. Where `query()` cannot answer, the fallback is to try the feature in response to a user action and handle failure — which you need anyway, because a `granted` state can still fail for other reasons (no camera attached, location hardware off).

It is easy to confuse with **Permissions Policy** (the `Permissions-Policy` header and iframe `allow` attribute, [[b3-permissions-policy]]). Policy is the *site owner's* control over which frames may use a feature at all; the Permissions API reports the *user's* decision. A feature disabled by policy shows up as `denied` in `query()`, whatever the user would have chosen.

## Common mistakes

- **Prompting on page load.** Users block what they did not ask for, and a block is hard to undo. Ask in context, after a click.
- **Caching the state.** Storing `granted` in `localStorage` breaks with one-time grants and settings changes. Query each time and listen for `change`.
- **Treating a `TypeError` from `query()` as "feature missing".** It only means the browser cannot report that name. Try the feature.
- **Showing a button that does nothing when denied.** Detect `denied` and explain how to re-enable it, plus offer a fallback.
- **Forgetting the iframe `allow` attribute.** A widget that works standalone fails silently when embedded cross-origin without delegation.
- **Testing only over HTTP on a LAN IP.** `http://192.168.1.5:3000` is not a secure context; the feature disappears. Use `localhost` or HTTPS.

## Interview perspective

**"How would you tell whether a user will be prompted for the camera?"** Call `navigator.permissions.query({ name: 'camera' })`; `prompt` means a call will ask, `granted` means it will not, `denied` means it will fail. Mention the `TypeError` fallback for unsupported names and that the result can change.

**"Can a page request a permission again after the user blocked it?"** No. Calls fail immediately until the user changes site settings. Good answers explain why browsers do this (preventing nagging) and what the UI should do instead.

**"What's the difference between Permissions API and Permissions Policy?"** One reports the user's decision for this origin; the other is a header/attribute by which a site restricts or delegates features to frames.

**Follow-up: "Why do these APIs require HTTPS?"** Because the grant is per origin; on HTTP a network attacker could inject script into the trusted origin and inherit the grant.

## Practice

1. Write `permissionSummary(names)` that queries each name in an array and resolves to an object like `{ geolocation: 'prompt', 'clipboard-read': 'unsupported' }`. Use `Promise.allSettled` so one unsupported name does not fail the rest.
2. Build a "Notifications" toggle that shows three different UIs for `prompt`, `granted` and `denied`, and updates live when you change the setting from the padlock menu.
3. Embed a page that calls `getCurrentPosition()` in a cross-origin iframe, first without and then with `allow="geolocation"`. Record what `query()` reports inside the frame each time.

```quiz
Q: A user blocked location for your site last week. Today your code calls `getCurrentPosition()` from a click handler. What happens?
- [ ] The browser shows the prompt again because the call came from a user gesture
- [x] The error callback runs with `PERMISSION_DENIED` and no prompt appears
- [ ] `navigator.permissions.query()` must be called first to reset the state
- [ ] The call hangs until the user changes settings
> A `denied` decision is stored per origin and makes the feature fail immediately. User
> activation only matters for showing a prompt when the state is `prompt`. Nothing the page
> can call resets a denial; the user must change it in site settings.
```

```quiz
Q: What does `await navigator.permissions.query({ name: 'notifications' })` do if the state is `prompt`?
- [ ] Shows the notification permission prompt
- [ ] Rejects, because the user has not decided yet
- [x] Resolves to a `PermissionStatus` whose `state` is `"prompt"`, without showing anything
- [ ] Resolves to `"default"`
> `query()` never prompts; it reports. `"default"` is the spelling used by the older
> `Notification.permission` property, not by the Permissions API, which says `"prompt"`.
```

```quiz
Q: A third-party video widget calls `getUserMedia()` inside a cross-origin iframe and always fails with `NotAllowedError`, even on a first visit. What is the most likely cause?
- [ ] The user denied the camera on the widget's own site
- [ ] `getUserMedia()` is not available in iframes
- [x] The embedding page did not delegate the feature with `allow="camera; microphone"`
- [ ] The widget did not call `navigator.permissions.query()` first
> Cross-origin frames get powerful features only when the parent delegates them through
> Permissions Policy. Without it the request is blocked before any prompt. Querying first is
> optional and changes nothing about whether a prompt can appear.
```

## Quick revision {#quick-revision}

- Powerful features (location, camera, mic, notifications, push, clipboard read…) need user permission and, almost always, a secure context (HTTPS or `localhost`).
- `navigator.permissions.query({ name })` → `PermissionStatus` with `state` `granted` / `denied` / `prompt` and a `change` event. It never prompts.
- Unknown names reject with `TypeError`; some descriptors take extra fields (`push` + `userVisibleOnly`, `midi` + `sysex`).
- No standard `request()`/`revoke()`: request via the feature's own method; users revoke via site settings.
- `Notification.permission` `"default"` = Permissions API `"prompt"`.
- Lifecycle: `prompt` → `granted`/`denied` by user choice; dismissal stays `prompt`; one-time grants return to `prompt`; only the user leaves `denied`.
- Prompts need: a feature call, secure context, `prompt` state, frame allowed by Permissions Policy, and in some browsers user activation.
- Embedded frames: delegate with `<iframe allow="…">`; prompts name the top-level origin.
- UX: ask in context after a click, pre-prompt with your own UI, always offer a fallback, never cache the state.

## Key takeaways {#key-takeaways}

- The Permissions API is a read-only window onto the browser's per-origin permission store; asking is done by each feature's own method.
- `denied` is effectively permanent from the page's point of view, so the timing and context of the first prompt decide whether a feature is usable at all.
- Permission state is live and can change from outside the page; query it each time and listen for `change`.
- Secure context, Permissions Policy and user activation can each block a feature independently of the user's choice.
- Every permission-gated feature needs a working path for users who say no.
