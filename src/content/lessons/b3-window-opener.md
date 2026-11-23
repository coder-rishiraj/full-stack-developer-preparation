---
summary: A page opened in a new tab can get a live reference back to the page that opened it, through `window.opener`. You will learn what that reference allows, how attackers abuse it to swap your tab for a phishing page, and how `rel="noopener"`, modern browser defaults and Cross-Origin-Opener-Policy close the hole.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what `window.opener` is and which operations it allows across origins
  - Trace a reverse tabnabbing attack step by step
  - Choose between `noopener`, `noreferrer` and `opener` for links and `window.open`
  - Describe how Cross-Origin-Opener-Policy severs opener relationships and what it breaks
  - Keep a legitimate popup flow, such as OAuth, working under these protections
---

## Introduction

When one page opens another — a link with `target="_blank"`, or a script calling `window.open()` — the browser can keep the two connected. The new page sees a property, `window.opener`, that points back at the window that opened it. The opener in turn holds the new window's reference as the return value of `window.open()`.

This connection exists for real reasons. A "Sign in with Google" popup needs to tell the page that opened it "here is the result" and close itself. A print-preview window may need to read data from its opener. But the reference also travels to pages you did not write: every link your users post in a forum or chat that opens in a new tab hands that external site a handle on *your* tab. For years, that handle was enough to quietly redirect your tab to a fake login page while the user was looking at the other tab. The attack is called **reverse tabnabbing**, and preventing it is why `rel="noopener"` exists and why browsers changed their defaults.

## Before you start

- [[b3-iframes]] — the list of `WindowProxy` members that stay accessible across origins; `window.opener` obeys the same list.
- [[b3-postmessage]] — the safe way for an opener and a popup to communicate.
- [[b3-same-origin]] — opener access rules depend on whether the two pages share an origin.

## The intuition

Opening a tab with an opener relationship is like giving a visitor a walkie-talkie tuned to your front desk. If the visitor is a colleague, that is convenient. If the visitor is a stranger, they cannot walk into your office (same-origin policy), but they can press the button and tell your receptionist "send everyone to the conference room downstairs" — and the receptionist obeys. `noopener` simply means: do not hand out the walkie-talkie.

## What `window.opener` allows

In the opened page, `window.opener` is a `WindowProxy` for the opener, or `null` if there is no opener relationship. If the two pages are same-origin, the popup can do anything: read the opener's DOM, call its functions. If they are cross-origin, the same restricted surface as for cross-origin iframes applies — `postMessage`, `close`, `focus`, `closed`, the frame-tree properties, and, critically, **writing `location`**.

That last item is the problem. A cross-origin page cannot read where your tab is, but it can *navigate* it:

```js title="evil.example/landing.js (browser)"
if (window.opener) {
  // Cross-origin, but setting location is permitted.
  window.opener.location = 'https://y0ur-bank.example/login?session-expired';
}
```

## Reverse tabnabbing

Follow the attack from the victim's point of view:

1. The user is logged in to `forum.example` and clicks a link in a post. It opens `evil.example` in a new tab, with an opener relationship.
2. `evil.example` runs the script above. In the *background* tab, `forum.example` is replaced by `forum-example.evil/login`, an exact copy of the forum's login page with a "your session expired" banner.
3. The user reads the new tab, closes it, and returns to what they believe is the forum. They see a login form and type their password.

```mermaid title="Reverse tabnabbing"
sequenceDiagram
  participant F as Tab 1 forum.example
  participant E as Tab 2 evil.example
  F->>E: user clicks target=_blank link
  E->>F: window.opener.location = phishing URL
  Note over F: Tab 1 now shows a fake login page
  Note over E: user closes tab 2, returns to tab 1
```

Nothing here exploited a browser bug; it used the opener relationship exactly as specified. The attack works because users trust tabs they opened themselves and do not re-check the address bar. Opened pages can also read `document.referrer` to learn which page linked to them, which helps the attacker tailor the fake page.

A same-origin variant is worse: if the opened page shares your origin (say, user-uploaded HTML served from your own domain), `window.opener` gives it full access to the opener's DOM and data.

## rel="noopener" {#b3-rel-noopener}

`rel="noopener"` is a link relation that tells the browser to open the target in a new browsing context **without** an opener relationship. In the new page, `window.opener` is `null`, so it has no handle to navigate or message the original tab. It exists precisely to stop reverse tabnabbing while still letting links open in a new tab.

```html
<a href="https://external.example" target="_blank" rel="noopener">External link</a>
```

### The modern default

Since 2021, all major browsers treat `target="_blank"` on `<a>`, `<area>` and `<form>` as if `rel="noopener"` were present, unless you explicitly write `rel="opener"` (Chrome 88, Firefox 79, Safari 12.1). The HTML standard was changed to match. So in current browsers, a plain `target="_blank"` link is no longer vulnerable. Writing `rel="noopener"` explicitly is still common practice: it documents intent, protects users on old browsers, and keeps linters such as ESLint's `react/jsx-no-target-blank` quiet.

### `noreferrer`

`rel="noreferrer"` goes further: it suppresses the `Referer` header and `document.referrer` in the new page **and implies `noopener`**. Use it when the destination should not learn which page linked to it — for example links out of a private admin tool, where the URL might contain IDs. The cost is that the destination's analytics see the visit as direct traffic, which is why sites that want referral credit use `noopener` alone and rely on [[b3-referrer-policy]] to trim the referrer to the origin.

| `rel` value | `window.opener` in new page | Referrer sent |
|---|---|---|
| (none, `target="_blank"`, modern browser) | `null` | Yes, per referrer policy |
| `noopener` | `null` | Yes, per referrer policy |
| `noreferrer` | `null` | No |
| `opener` | Opener reference | Yes, per referrer policy |

### `window.open` does not get the default

The new default applies to *links and forms*, not to scripts. `window.open(url)` still creates an opener relationship, because the script asked for a window reference. If you open an untrusted URL from code, pass the `noopener` feature:

```js title="open-external.js (browser)"
const win = window.open('https://external.example', '_blank', 'noopener');
console.log(win); // null — with noopener you get no reference back either
```

With `noopener` (or `noreferrer`) in the features string, `window.open` returns `null`, because handing *you* a reference while denying the new page one would not make sense in a single shared relationship. A common older workaround, `const w = window.open(); w.opener = null; w.location = url;`, also works but is easy to get wrong; prefer the feature flag.

> [!MISTAKE] Thinking `noopener` hides you from analytics
> `noopener` only removes the window reference. The destination still receives the `Referer` header according to your referrer policy. Use `noreferrer` or a stricter `Referrer-Policy` if the linking URL itself is sensitive.

### Performance side effect

Without an opener relationship, the browser is free to put the new tab in a separate process and event loop, because no script can reach across. With one, Chromium historically kept same-site pages in the same process so they could synchronously script each other, which meant heavy work in a popup could slow the opener. `noopener` therefore also helps performance.

## Cross-Origin-Opener-Policy

`noopener` is decided by the page that creates the link. **Cross-Origin-Opener-Policy (COOP)** is decided by the page that is opened (or does the opening), as an HTTP response header, and it severs opener relationships across origins regardless of how the link was written.

```http
Cross-Origin-Opener-Policy: same-origin
```

| Value | Effect |
|---|---|
| `unsafe-none` (default) | Opener relationships allowed |
| `same-origin-allow-popups` | Keeps references to popups *this* page opens, unless they set their own COOP; cross-origin pages that open it lose the reference |
| `same-origin` | Only same-origin, same-COOP documents share the browsing context group; every cross-origin opener or opened window gets `null` |

A document with `same-origin` is placed in its own **browsing context group**, so `window.opener` is `null` for cross-origin openers and a cross-origin popup's `window.opener` back to it is `null` too. This protects the page from both tabnabbing and cross-window XS-leaks, and it is one half of **cross-origin isolation** (with COEP), which unlocks `SharedArrayBuffer` and high-precision timers. See [[b3-coop-coep]] and [[b3-cross-origin-isolation]].

The cost: popups to other origins can no longer reach you. That breaks OAuth and payment popups that post their result to `window.opener`. Sites that use such flows choose `same-origin-allow-popups` on the page that opens the popup, which keeps references to the popups it opens.

## Keeping a legitimate popup flow working

An OAuth flow needs the opposite of `noopener`: a popup at the identity provider should report back to your page. The safe version keeps the relationship but uses messaging with strict origins instead of direct access:

```js title="login.js (browser)"
const IDP = 'https://auth.example.com';
const popup = window.open(`${IDP}/authorize?client_id=shop`, 'login', 'popup');

window.addEventListener('message', (event) => {
  if (event.origin !== IDP || event.source !== popup) return;
  console.log('signed in as', event.data.user);
});
```

```js title="auth.example.com/callback.js (browser)"
// The provider posts only to the registered client origin, then closes.
window.opener?.postMessage({ user: 'ann' }, 'https://shop.example');
window.close();
```

The opener relationship is intentional here, and each side still names the exact origin. Many providers now prefer a full-page redirect flow precisely because COOP and third-party restrictions make popups fragile.

## In real systems

- Content platforms (forums, chat, email clients, CMSs) add `rel="noopener noreferrer"` to every user-supplied external link, and often route them through a redirect page that strips the referrer.
- Frameworks and linters warn about `target="_blank"` without `rel`, a habit that predates the 2021 default change.
- Banks, identity providers and apps that need `SharedArrayBuffer` (Figma-style editors, video tools) send `Cross-Origin-Opener-Policy: same-origin`.
- Sign-in SDKs document which COOP value their popups need, usually `same-origin-allow-popups` on the page that opens them.

## Common mistakes

- **Assuming `window.open` is protected by the new default.** Only links and forms are. Pass `'noopener'`.
- **Expecting a window reference with `noopener`.** `window.open` returns `null`.
- **Setting COOP `same-origin` and breaking login popups.** Use `same-origin-allow-popups` on the opening page, or move to a redirect flow.
- **Using `noreferrer` everywhere.** It also hides referral traffic from partners; use it where the URL is sensitive.
- **Letting user-uploaded HTML live on your main origin.** If it opens or is opened by your app, `window.opener` gives it full same-origin access.

## Interview perspective

**"Why add `rel="noopener"` to `target="_blank"` links?"** Explain reverse tabnabbing and the writable cross-origin `location`. A strong answer notes that browsers have defaulted to `noopener` for such links since 2021, that `window.open` is still exposed, and that COOP is the server-side control.

**"What is the difference between `noopener` and `noreferrer`?"** `noopener` drops the window reference; `noreferrer` drops the referrer *and* implies `noopener`.

```quiz
Q: A cross-origin page opened by your tab holds `window.opener`. Which action can it perform on your tab?
- [ ] Read `window.opener.document.cookie`
- [ ] Read `window.opener.location.href`
- [x] Assign `window.opener.location` to a new URL
- [ ] Call a function defined in your page
> Cross-origin `WindowProxy` access allows writing `location` but not reading it, and gives no DOM or function access. Writing `location` is all reverse tabnabbing needs: your tab is silently replaced by a phishing page.
```

```quiz
Q: What does `window.open('https://x.example', '_blank', 'noopener')` return?
- [ ] The new window's `WindowProxy`
- [x] `null`
- [ ] A `MessagePort` connected to the new window
- [ ] It throws, because `noopener` is only valid on links
> With `noopener` the browser creates no opener relationship in either direction, so the caller gets no reference. If you need to talk to the popup, keep the relationship and use `postMessage` with exact origins.
```

```quiz
Q: Which statement about `rel="noreferrer"` is true?
- [ ] It only affects the `Referer` header and leaves `window.opener` set
- [x] It removes the referrer and also implies `noopener`
- [ ] It is identical to `noopener`
- [ ] It requires COOP to have any effect
> `noreferrer` was specified to imply `noopener`, so it covers both. It is stricter than `noopener` alone, which still sends a referrer according to the page's referrer policy.
```

## Practice

1. On two local origins, open the second with `window.open` and from it set `window.opener.location`. Repeat with `'noopener'` and with a `target="_blank"` link.
2. Add `Cross-Origin-Opener-Policy: same-origin` to the opener's response and observe `window.opener` in the popup.
3. Audit a page you maintain for `window.open` calls to user-controlled URLs.

## Quick revision {#quick-revision}

- `window.opener` = reference from an opened page back to its opener; `null` when there is no relationship.
- Cross-origin access via opener: `postMessage`, `close`, `focus`, `closed`, frame-tree properties, **write-only `location`**.
- Reverse tabnabbing: opened page sets `opener.location` to a phishing clone of the original tab.
- `rel="noopener"`: new page gets `window.opener === null`. `rel="noreferrer"`: no referrer, implies noopener. `rel="opener"`: opt back in.
- Since 2021 browsers apply noopener to `target="_blank"` links and forms by default; `window.open` is not covered.
- `window.open(url, '_blank', 'noopener')` returns `null`.
- COOP `same-origin` severs cross-origin opener links in both directions; `same-origin-allow-popups` keeps popups you open (OAuth).
- Legitimate popup flows: keep the opener, communicate only with `postMessage` and exact origins.

## Key takeaways {#key-takeaways}

- An opener relationship gives the new page a handle that can navigate your tab, even across origins.
- `noopener` removes that handle and is now the default for `target="_blank"` links, but not for `window.open`.
- `noreferrer` additionally hides where the user came from.
- COOP is the server-side, page-wide control and a prerequisite for cross-origin isolation.
- When a popup must report back, use `postMessage` with exact origins rather than direct DOM access.
