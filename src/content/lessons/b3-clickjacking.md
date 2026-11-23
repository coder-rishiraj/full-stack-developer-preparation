---
summary: Clickjacking loads your page invisibly inside an attacker's page and tricks users into clicking it, so they perform real actions on your site without knowing. You will learn how the attack is built, why the browser allows it by default, and how to stop it with CSP frame-ancestors and X-Frame-Options — and why the older JavaScript frame-busting scripts are not enough.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how clickjacking uses transparent iframes and why the Same-Origin Policy does not prevent it
  - Configure CSP frame-ancestors and X-Frame-Options correctly, including how they interact
  - Explain why frame-busting scripts fail and when a defensive script still adds value
  - Decide which pages need framing protection and how to allow legitimate embedders
---

## Introduction

An attacker builds a page offering a prize: "Click the button to claim it." Underneath the visible button — or rather, *on top of it* — sits an invisible iframe containing your site's "Delete my account" page, positioned so that your real "Confirm" button is exactly where the user will click. The user clicks the prize button and, in fact, clicks your Confirm button. Your server sees a genuine click from a logged-in user in a genuine page of your site, with the right CSRF token, and deletes the account.

This is **clickjacking**, also called a **UI redress attack**: the attacker frames a target page and disguises or hides it so that the user's clicks (or keystrokes, or drags) land on the target while the user believes they are interacting with something else.

Clickjacking is worth understanding on its own because it defeats defences that stop other attacks. CSRF tokens do not help — the request is made by your own page, token included. `SameSite=Lax` or `Strict` session cookies help — they are not sent to a cross-site iframe, so the framed page loads logged out — but that protection disappears for `SameSite=None` cookies (common for apps that are meant to be embedded) and for framers on a sibling subdomain, which count as same-site. The only reliable fix is to stop other sites from framing the page at all.

## Before you start

- [[b3-browser-security]] — why the browser lets any page embed any other by default.
- [[b3-iframes]] and [[b3-iframe-security]] — how iframes work, cross-origin frame isolation and the `sandbox` attribute ([[b3-iframe-sandbox]]).
- [[b3-csp]] — Content Security Policy headers in general; this lesson focuses on `frame-ancestors`, which is also covered from the CSP side in [[b3-csp-frame-ancestors]].

## The intuition

Imagine signing a document through a hole cut in a sheet of paper. You can see only a line saying "Sign here to receive your free gift card." Beneath the sheet is a loan agreement. Your signature is real; your intent is not.

The browser's role is the paper. Cross-origin iframes are isolated in *data* — the attacker cannot read your page's contents — but not in *presentation*: the parent controls where the frame sits, how big it is, its opacity and what lies on top of it. The parent can make your page invisible and arrange its own decoys around your buttons. The analogy is accurate for clicks; it goes further in that the attacker can also capture drags (dragging text into a framed field) and, with more elaborate set-ups, keystrokes typed into a framed form.

## How the attack is built

The essential ingredients are an iframe of the target, made transparent, layered above a decoy:

```html title="attacker.html"
<style>
  iframe {
    position: absolute; top: 0; left: 0;
    width: 500px; height: 300px;
    opacity: 0;          /* invisible, but still receives clicks */
    z-index: 2;
  }
  .decoy { position: absolute; top: 210px; left: 60px; z-index: 1; }
</style>
<button class="decoy">Claim your prize</button>
<iframe src="https://shop.example/account/delete"></iframe>
```

`opacity: 0` hides the frame while leaving it fully interactive. The attacker measures where the target button renders and places the decoy at the same coordinates. Variants include:

- **Cursorjacking** — a custom cursor image drawn offset from the real pointer, so users aim at the wrong place.
- **Multi-step attacks** — moving the iframe between clicks ("click here, then here to confirm"), which defeats a single confirmation dialog.
- **Likejacking** — framing a social "Like" or "Follow" button, historically the most common real-world use.
- **Permission prompts** — tricking a click on "Allow" for camera or notifications in a framed page; browsers now restrict permission requests from cross-origin frames ([[b3-permissions-policy]]).

Pages at risk are those where a single click or short sequence performs something valuable: account settings, payments, "authorise this app" OAuth consent screens, admin actions, social actions, and anything that changes security settings. Pages with no authenticated state or actions (a marketing page) gain little from protection, but most sites simply protect everything.

## The defence: tell the browser who may frame you

The fix is a response header that tells the browser which origins are allowed to put this page in a frame. The browser enforces it at load time: if the parent is not allowed, it refuses to render the framed document. There are two headers; modern sites send the CSP one and often the legacy one too.

### CSP frame-ancestors

```text
Content-Security-Policy: frame-ancestors 'none'
Content-Security-Policy: frame-ancestors 'self'
Content-Security-Policy: frame-ancestors 'self' https://partner.example https://*.trusted.example
```

`'none'` forbids all framing, `'self'` allows only same-origin parents, and explicit sources allow named partners. The key property is that the browser checks **every ancestor**, not only the immediate parent: if `evil.example` frames `partner.example` which frames you, the check fails because `evil.example` is not in the list. That closes a hole in the older header. `frame-ancestors` does not fall back to `default-src`, and it is ignored in a `<meta>` CSP tag — it must be sent as an HTTP header.

## X-Frame-Options {#b3-x-frame-options}

**`X-Frame-Options`** (XFO) is the original HTTP response header for clickjacking protection, introduced by Internet Explorer 8 in 2009 and adopted by every browser before CSP `frame-ancestors` existed. It is now standardised in the HTML specification and tells the browser whether the page may be shown inside a `<frame>`, `<iframe>`, `<embed>` or `<object>`.

It has two values that work today:

| Value | Meaning |
|---|---|
| `DENY` | The page cannot be displayed in a frame at all, whoever the parent is. |
| `SAMEORIGIN` | The page can be framed only by a page of the same origin. |

```text
X-Frame-Options: DENY
```

A third value, `ALLOW-FROM https://partner.example`, appeared in an informational RFC (7034) and was implemented only by some browsers. Current Chrome, Firefox and Safari **ignore it** and treat the header as absent — so a site using `ALLOW-FROM` is unprotected in them. If you need to allow particular partners, you must use `frame-ancestors`.

**Limitations compared with `frame-ancestors`:**

- **No allow-list.** You can choose none or same-origin, nothing in between.
- **Ancestor checking was historically inconsistent.** Older browsers compared `SAMEORIGIN` only against the top-level page or only against the immediate parent. The HTML specification now requires checking all ancestors, but `frame-ancestors` has always specified this.
- **Header only.** `<meta http-equiv="X-Frame-Options">` is ignored.
- **Duplicates.** Multiple or comma-separated values that disagree are treated as invalid by modern browsers, which then *ignore* the header. Proxies that append a second copy can silently remove your protection.

**How the two headers interact.** If a response carries a CSP with a `frame-ancestors` directive, browsers that support it **ignore `X-Frame-Options`** — the CSP specification says `frame-ancestors` takes precedence. So sending both is safe: modern browsers use the precise CSP rule and very old ones (Internet Explorer 11, which never supported `frame-ancestors`) fall back to XFO. A common pair is:

```text
Content-Security-Policy: frame-ancestors 'self'
X-Frame-Options: SAMEORIGIN
```

When a frame is blocked, the browser shows an error page or an empty frame inside the parent, and logs a console message such as "Refused to display … in a frame because it set 'X-Frame-Options' to 'deny'". The parent page receives no detailed error, which is intentional: it should not learn about your page.

**Where to set it.** XFO is only meaningful on responses that render as documents — HTML pages. Setting it on images, scripts or JSON does nothing harmful but has no effect. Usually it is added by a central middleware (for example `helmet` in Node.js sets `X-Frame-Options: SAMEORIGIN` by default) or at the reverse proxy, so new pages are protected automatically.

## Frame Busting (Legacy) {#b3-frame-busting}

**Frame busting** (or frame breaking) is the old JavaScript technique a page used to protect itself from being framed, before anti-framing headers existed: a script checks whether the page is the top-level window and, if not, navigates the top window to itself, "breaking out" of the frame.

```html title="classic frame buster (do not rely on this)"
<script>
  if (top !== self) {
    top.location = self.location;
  }
</script>
```

`self` is the page's own window and `top` is the outermost window in the frame tree. If they differ, the page is framed, and assigning `top.location` replaces the attacker's page with yours. For a few years this was the standard advice, and many large sites used variants.

### Why it fails

A 2010 study of the top sites' frame-busting code ("Busting Frame Busting", Rydstedt et al., Stanford) found that essentially all of them could be defeated, because the attacker controls the parent page and has several levers:

- **The `sandbox` attribute.** `<iframe sandbox="allow-scripts allow-forms" src="…">` runs your script but omits `allow-top-navigation`, so the assignment to `top.location` is blocked. The framed page still works for clicks and forms. This alone defeats every script-based buster, and is the decisive reason they are obsolete.
- **Blocking navigation of the top window.** A parent can register an `onbeforeunload` handler that asks the user "Are you sure you want to leave?", and many users click "Stay". Historically, parents also cancelled the navigation by repeatedly navigating to a URL that returned `204 No Content`.
- **Disabling the script.** Old browser XSS filters could be tricked into removing a page's inline buster script by including its text in the frame URL. Mobile-specific or alternate versions of a site often lacked the script.
- **Shadowing variables.** Older engines let the parent define `location` or `top` in ways that confused naive checks (`if (top.location != location)`).
- **Timing.** A busting script that runs late gives the attacker a window in which the framed page is visible and clickable.

### The defensive version that still has a role

Where headers cannot be set — a static host that does not allow custom headers, for example — OWASP suggests a variant that *fails closed*: hide the page by default and only reveal it if it is not framed.

```html title="fail-closed anti-framing fallback"
<style id="antiClickjack">body { display: none !important; }</style>
<script>
  if (self === top) {
    // Not framed: remove the style that hides the page.
    document.getElementById('antiClickjack').remove();
  } else {
    // Framed: try to break out; if that is blocked, the page stays hidden.
    top.location = self.location;
  }
</script>
```

If the attacker uses `sandbox` without `allow-scripts`, the script never runs and the page stays hidden; if scripts run but top navigation is blocked, the page still stays hidden. The cost is that users with JavaScript disabled see a blank page, and the content is invisible until the script runs. Treat it as a fallback only: `frame-ancestors` is enforced by the browser before your page renders and cannot be bypassed by the framer.

## How it works internally

When a browser navigates a frame and receives a response, it checks anti-framing rules before it renders: the HTML specification's navigation algorithm runs the CSP `frame-ancestors` check and, only if no such directive is present, the `X-Frame-Options` check, walking up the chain of ancestor browsing contexts and comparing each ancestor's origin. If a check fails, the response body is discarded and an error document is shown instead. Because the decision happens in the browser before any of your script executes, the framer has nothing to interfere with — the opposite of frame busting, which runs inside an environment the attacker shapes.

## Worked example: protecting an embeddable widget

A company runs `app.example` (account pages) and offers an embeddable booking widget at `app.example/widget` for partner sites.

1. Account pages: `Content-Security-Policy: frame-ancestors 'none'` plus `X-Frame-Options: DENY`.
2. Widget route: `Content-Security-Policy: frame-ancestors https://partner-a.example https://partner-b.example` and **no** `X-Frame-Options` (XFO cannot express the allow-list; sending `DENY` would break the widget in browsers that lack `frame-ancestors`, and they would ignore `ALLOW-FROM`).
3. The widget avoids one-click destructive actions: "Cancel booking" opens a confirmation in a new top-level window, so even an allowed partner cannot clickjack it.
4. Session cookies used by the widget must be `SameSite=None; Secure` to be sent in a cross-site frame, and browsers increasingly partition or block third-party cookies ([[b3-third-party-cookies]]), so the widget may need its own authentication flow.

## In real systems

Most frameworks and security middleware now send an anti-framing header by default (Spring Security sends `X-Frame-Options: DENY`; `helmet` sends `SAMEORIGIN` and its CSP defaults include `frame-ancestors 'self'`). The real-world bugs are routes that bypass the middleware, pages served from a CDN or static bucket without headers, `ALLOW-FROM` still in configuration, and conflicting duplicate headers added by proxies. Pentesters check clickjacking with a one-line HTML file that frames each sensitive page.

## Trade-offs and alternatives

`frame-ancestors` is precise and checks all ancestors, but very old browsers ignore it. `X-Frame-Options` covers those old browsers but cannot allow specific partners. Script-based protection works without header control but can be defeated, harms users without JavaScript, and is a last resort. Beyond framing, design can reduce risk: requiring re-authentication or a typed confirmation for destructive actions, and opening sensitive flows such as OAuth consent in a top-level window, makes a single disguised click insufficient.

## Common mistakes

- **Relying on a frame-busting script.** The `sandbox` attribute disables it.
- **Using `X-Frame-Options: ALLOW-FROM`.** Modern browsers ignore it, leaving the page unprotected.
- **Putting `frame-ancestors` in a `<meta>` CSP.** It is ignored there; send it as a header.
- **Protecting only the home page.** The attack targets action pages; protect every HTML response.
- **Assuming CSRF tokens cover this.** The framed page includes its own valid token.
- **Sending conflicting XFO headers** from app and proxy, which makes browsers ignore both.

## Interview perspective

**"What is clickjacking and how do you prevent it?"** An attacker frames your page invisibly over a decoy so the user's click lands on your button. Prevent with `Content-Security-Policy: frame-ancestors` (`'none'`, `'self'` or an allow-list), with `X-Frame-Options: DENY`/`SAMEORIGIN` for old browsers. Mention that the browser blocks rendering before your code runs.

**"Why not use JavaScript frame busting?"** The framer controls the environment: `sandbox` without `allow-top-navigation` blocks the escape, `onbeforeunload` can stall it, and scripts can fail to run. Headers are enforced by the browser.

**Follow-up: "XFO and frame-ancestors both present — which wins?"** `frame-ancestors`, in browsers that support it; XFO is the fallback for those that do not.

```quiz
Q: A page sends `X-Frame-Options: ALLOW-FROM https://partner.example`. What happens when `evil.example` frames it in current Chrome?
- [ ] The frame is blocked because evil.example is not the allowed origin
- [x] The frame loads, because modern browsers ignore ALLOW-FROM and treat the header as absent
- [ ] The frame loads only if evil.example is HTTPS
> `ALLOW-FROM` was never widely supported, and current Chrome, Firefox and Safari ignore it.
> An ignored header means no protection. To allow specific embedders, use
> `Content-Security-Policy: frame-ancestors https://partner.example`.
```

```quiz
Q: Why does `<iframe sandbox="allow-scripts allow-forms">` defeat `if (top !== self) top.location = self.location`?
- [ ] Sandboxed frames make `top === self` always true
- [x] Without `allow-top-navigation`, the framed page may run script but is not allowed to navigate the top window
- [ ] Sandboxed frames do not render, so there is nothing to click
> The sandbox keeps scripts and forms working, so the framed page is still usable for the
> attack, but blocks the one capability the buster needs. The assignment fails, and the page
> remains framed. Browser-enforced headers do not have this weakness.
```

## Practice

1. Write a minimal HTML file that frames a page of a site you own. Check the console message when the page sends `frame-ancestors 'none'`.
2. A partner needs to embed `/embed/*` but nothing else. Write the headers for `/embed/*` and for every other route.
3. Explain, in two sentences each, why CSRF tokens and `HttpOnly` cookies do not help against clickjacking.

## Quick revision {#quick-revision}

- Clickjacking (UI redress): target page framed transparently (`opacity: 0`) over a decoy; user's real click performs an action on your site. Bypasses CSRF tokens.
- Variants: likejacking, cursorjacking, multi-step, permission-prompt tricks.
- Main defence: `Content-Security-Policy: frame-ancestors 'none' | 'self' | <origins>`; checks every ancestor; header only (not `<meta>`); no `default-src` fallback.
- `X-Frame-Options`: `DENY` or `SAMEORIGIN`; `ALLOW-FROM` ignored by modern browsers; header only; conflicting duplicates → ignored.
- If both present, `frame-ancestors` wins; send XFO as legacy fallback.
- Frame busting `if (top !== self) top.location = self.location` is defeated by `sandbox` (no `allow-top-navigation`), `onbeforeunload`, disabled scripts. Fail-closed variant hides body unless `self === top`; fallback only.
- Design: confirmations, re-auth, top-level windows for sensitive flows.

## Key takeaways {#key-takeaways}

- Cross-origin frames are isolated in data but not in presentation, which is what clickjacking exploits.
- Because the user's own click on your own page makes the request, CSRF defences do not stop clickjacking; only preventing hostile framing does.
- `frame-ancestors` is the modern control: browser-enforced, checks all ancestors and supports allow-lists; `X-Frame-Options` is the legacy fallback with only `DENY` and `SAMEORIGIN`.
- Script-based frame busting runs in an environment the attacker controls and can be disabled with the `sandbox` attribute, so it is never the primary defence.
