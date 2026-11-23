---
summary: "The Notifications API lets a web app show system-level notifications outside the page. You will learn how notification permission works, how to show notifications from a page and from a service worker, what options like `tag` and `requireInteraction` do, and how to handle clicks — plus the platform rules that make page-created notifications fail on mobile."
difficulty: intermediate
minutes: 35
objectives:
  - Request notification permission from a user gesture and handle all three permission values
  - Show a notification with the constructor and with `ServiceWorkerRegistration.showNotification()`, and explain when each is required
  - Use `tag`, `renotify`, `requireInteraction`, `silent` and `data` to control how notifications behave
  - Handle notification clicks by focusing or opening the right page
  - Distinguish the Notifications API from the Push API
---

## Introduction

A user starts a long export, switches to their email, and wants to know when the export finishes. A chat app wants to say "New message from Priya" while its tab is in the background. An in-page toast cannot do this: it is only visible if the user is looking at the page. The **Notifications API** asks the operating system to show a notification in its own notification centre — the same place native apps use — so the message reaches the user wherever they are on their device.

Because system notifications can be abused for spam, the API is permission-gated, and browsers have grown strict about *how* permission may be requested. The API has two ways to display a notification — a constructor on the page, and a method on a service-worker registration — and choosing the wrong one is the most common reason notifications work on a desktop and silently fail on a phone.

This lesson covers showing notifications. Receiving a server message while the site is closed is the job of the Push API, taught in [[b3-sw-push-notifications]]; that lesson shows a notification using exactly the tools taught here.

## Before you start

- [[b3-permissions-api]] — permission states and the lifecycle of a prompt.
- [[b3-service-workers]] — needed for the service-worker form of `showNotification()` and click handling.
- [[b3-page-visibility]] — useful for deciding whether to notify at all.

## The intuition

A notification is a letter you hand to the operating system's postal service. You choose the envelope (title), the contents (body, icon, image), and a reference number (`tag`). If you hand over a second letter with the same reference number, the postal service swaps it for the old one instead of delivering two. When the recipient opens the letter, the postal service tells whoever is still at your address — your page or, if the page has gone, your service worker.

## Permission

`Notification.permission` is a synchronous, read-only string:

- **`"default"`** — not decided yet. The Permissions API calls this state `"prompt"`.
- **`"granted"`** — notifications may be shown.
- **`"denied"`** — notifications are blocked; requesting again resolves to `"denied"` without a prompt.

`Notification.requestPermission()` shows the prompt and returns a promise that resolves to the new value. (Older browsers used a callback argument instead; the promise form is standard everywhere today.)

```js
document.querySelector('#notify-me').addEventListener('click', async () => {
  if (!('Notification' in window)) return showHelp('Notifications are not supported here.');

  const result = await Notification.requestPermission();
  if (result === 'granted') enableNotificationSettings();
  else if (result === 'denied') showHelp('Notifications are blocked in site settings.');
  // 'default': the user dismissed the prompt; we may offer again later
});
```

This needs a browser and was not run here. Call it from a click: Firefox (since version 72) and Safari only show the prompt in response to a user gesture, and Chrome shows a quieter, easy-to-miss prompt to sites that ask without context. Cross-origin iframes cannot request notification permission in Chrome. The UX advice from [[b3-permission-lifecycle]] applies with special force here: ask after the user has done something that makes notifications obviously useful, never on page load.

## Showing a notification from the page

```js
const n = new Notification('Export finished', {
  body: 'sales-2026-q3.csv is ready to download.',
  icon: '/icons/app-192.png',
  tag: 'export-42',
  data: { url: '/exports/42' },
});

n.addEventListener('click', () => {
  window.focus();
  location.href = n.data.url;
  n.close();
});
```

The constructor shows the notification immediately (if permission is `granted`) and returns a `Notification` object with events `show`, `click`, `close` and `error`, and a `close()` method. If permission is not granted, no notification appears and the object fires `error`.

The constructor has a major limitation: **in Chrome on Android, `new Notification()` throws a `TypeError`**, because Android notifications must be able to outlive the page, and only a service worker can handle them after the page is gone. Safari on iOS (16.4+) supports web notifications only for sites added to the Home Screen, again through a service worker. So the constructor is fine for a desktop-only internal tool, and the service-worker form is the portable choice.

## Showing a notification from a service worker

```js
// In a page, once a service worker is registered
const registration = await navigator.serviceWorker.ready;
await registration.showNotification('Export finished', {
  body: 'sales-2026-q3.csv is ready to download.',
  icon: '/icons/app-192.png',
  badge: '/icons/badge-72.png',
  tag: 'export-42',
  data: { url: '/exports/42' },
  actions: [
    { action: 'open', title: 'Open' },
    { action: 'dismiss', title: 'Dismiss' },
  ],
});
```

`ServiceWorkerRegistration.showNotification()` can be called from the page (as here) or from inside the service worker (with `self.registration.showNotification()`, which is what a push handler does). It returns a promise that resolves once the notification is shown, and it does not return a `Notification` object. Clicks are delivered to the service worker as a `notificationclick` event:

```js
// sw.js
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  if (event.action === 'dismiss') return;

  const url = new URL(event.notification.data.url, self.location.origin).href;
  event.waitUntil((async () => {
    const windows = await clients.matchAll({ type: 'window', includeUncontrolled: true });
    const existing = windows.find((w) => w.url === url);
    // Reuse an open tab if there is one; otherwise open a new one
    if (existing) return existing.focus();
    return clients.openWindow(url);
  })());
});
```

`event.waitUntil()` keeps the service worker alive until the tab is focused or opened. `clients.openWindow()` and `focus()` are allowed here because a notification click counts as a user interaction. There is also a `notificationclose` event when the user dismisses it.

## Options that change behaviour

| Option | Effect | Support notes |
|---|---|---|
| `body`, `icon`, `image`, `badge` | text, small icon, large image, monochrome status-bar icon | `image` and `badge` mainly Chromium/Android |
| `tag` | a notification with the same `tag` **replaces** the previous one instead of stacking | everywhere |
| `renotify` | with a `tag`, alert again (sound/vibration) when replacing | Chromium |
| `requireInteraction` | stay on screen until the user acts, instead of auto-hiding | not on all platforms; macOS settings may override |
| `silent` | no sound or vibration | — |
| `data` | any structured-cloneable value, returned on `notification.data` | everywhere |
| `actions` | buttons on the notification; only with `showNotification()` | Chromium; `Notification.maxActions` gives the limit |
| `dir`, `lang` | text direction and language | — |

`tag` deserves attention. A chat app that shows one notification per message floods the notification centre; using `tag: 'chat-' + conversationId` keeps one notification per conversation, updated with the latest message. `registration.getNotifications({ tag })` returns the currently displayed ones so you can merge counts ("3 new messages").

## How it works internally

Notifications are drawn by the **operating system**, not the browser — on macOS by Notification Center, on Windows by the Action Center, on Android by the system tray (Chrome on desktop can also use its own UI on some platforms). The browser translates your options into the platform's format and drops what the platform cannot show; that is why the same options look different on each system and why OS-level "Do Not Disturb" or per-app settings can hide notifications even with permission `granted`. A notification shown via a registration is tied to that service worker, so the browser can wake the worker to deliver `notificationclick` even after every tab has closed.

```mermaid title="Notification click with no open tab"
sequenceDiagram
    participant SW as "Service worker"
    participant OS as "OS notification centre"
    participant User
    SW->>OS: "showNotification(title, options)"
    User->>OS: "clicks notification"
    OS->>SW: "notificationclick (browser wakes the worker)"
    SW->>SW: "clients.matchAll()"
    SW->>User: "clients.openWindow(url)"
```

## In real systems

Webmail and chat apps (Gmail, Slack, Discord on the web) ask for notification permission from a settings toggle or after the first conversation, show notifications only when the tab is hidden (`document.visibilityState === 'hidden'`), group them with `tag`, and route clicks to the exact thread with `data.url`. Most also pair it with the Push API so notifications arrive when no tab is open.

## Trade-offs and alternatives

| Need | Better tool |
|---|---|
| Tell a user who is looking at the page | an in-page toast or banner; no permission needed |
| Alert while the tab is open but hidden | Notifications API |
| Alert when the site is closed | Push API + `showNotification()` in the service worker ([[b3-sw-push-notifications]]) |
| Signal unread count quietly | `document.title` change, or the Badging API for installed apps |

Notifications cost trust. Every unwanted one is a reason to click "Block", which is close to permanent.

## Common mistakes

- **Requesting permission on page load.** Ignored in Firefox and Safari, demoted in Chrome, and users who see it tend to block.
- **Using `new Notification()` on mobile.** Throws in Chrome for Android; use `registration.showNotification()`.
- **No `tag`.** Floods the notification centre with stale items.
- **Forgetting `event.waitUntil()` in `notificationclick`.** The worker may stop before the window opens.
- **Notifying while the user is looking at the page.** Check `document.visibilityState` first.
- **Assuming `granted` means visible.** OS settings and focus modes can still hide notifications.

## Interview perspective

**"Show a notification when a background job finishes."** Request permission from a user action earlier, check `Notification.permission === 'granted'`, prefer `registration.showNotification()` for mobile support, set `tag` and `data`, and handle `notificationclick` by focusing or opening the right URL.

**"Notifications API vs Push API?"** Notifications *display* a message; Push *delivers* a message from your server to the service worker when the site is closed. Push almost always ends in a notification, but you can notify without push.

**Follow-up: "Why does the constructor throw on Android?"** Android notifications can be clicked after the page is gone, and only a service worker can receive that click.

## Practice

1. Build a "Remind me in 1 minute" button that requests permission on click, then uses `setTimeout` and `registration.showNotification()`. What happens if you close the tab before the minute is up, and why?
2. Use `tag` and `getNotifications()` so repeated messages from one conversation produce a single notification with a running count.
3. Add `actions` with "Mark as read" and "Reply", and log `event.action` in the service worker.

```quiz
Q: Your notification code works in desktop Chrome but throws `TypeError` in Chrome on Android. What is the fix?
- [ ] Request permission again from a click handler
- [x] Show the notification with `ServiceWorkerRegistration.showNotification()` instead of `new Notification()`
- [ ] Add `requireInteraction: true`
- [ ] Use `Notification.permission = 'granted'`
> Chrome on Android does not allow the page constructor, because the notification must be
> clickable after the page is gone and only a service worker can handle that. Permission is not
> the problem, and `Notification.permission` is read-only.
```

```quiz
Q: A chat app shows a new notification for every message with the same `tag: 'chat-7'`. What does the user see after five messages?
- [ ] Five notifications
- [x] One notification showing the latest message
- [ ] Only the first notification; the rest are dropped
- [ ] An error, because tags must be unique
> A notification with the same `tag` replaces the earlier one. Add `renotify: true` (in
> Chromium) if each replacement should alert the user again.
```

## Quick revision {#quick-revision}

- `Notification.permission`: `"default"` (= Permissions API `"prompt"`), `"granted"`, `"denied"`.
- `Notification.requestPermission()` → promise of the new value; call from a user gesture (required in Firefox 72+ and Safari).
- Page: `new Notification(title, options)` — events `click`, `close`, `show`, `error`; throws on Chrome for Android.
- Portable: `registration.showNotification(title, options)` (page or worker); clicks arrive as `notificationclick` in the service worker; use `event.waitUntil` with `clients.matchAll` / `openWindow` / `focus`.
- Options: `body`, `icon`, `image`, `badge`, `tag` (replace), `renotify`, `requireInteraction`, `silent`, `data`, `actions` (SW only).
- OS draws notifications; OS settings can hide them even when granted.
- Push API delivers; Notifications API displays. iOS Safari: Home Screen web apps only (16.4+).

## Key takeaways {#key-takeaways}

- Notifications reach users outside the page, so they are permission-gated and must be requested in context from a user action.
- `registration.showNotification()` is the portable way to display a notification; the page constructor fails on Android.
- Use `tag` to replace instead of stack, and `data` plus `notificationclick` to send the user to the right place.
- Notify only when the user is not already looking at the page.
- Showing a notification and receiving a server push are separate APIs that are often used together.
