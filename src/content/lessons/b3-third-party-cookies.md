---
summary: A third-party cookie belongs to a site other than the one in the address bar, typically set by an embedded iframe, script or image. You will learn how they enable cross-site tracking and embedded logins, how each major browser restricts them today, and the replacements — partitioned cookies (CHIPS) and the Storage Access API.
difficulty: intermediate
minutes: 40
objectives:
  - Classify a cookie as first-party or third-party from the top-level site and the request's site
  - Explain how third-party cookies enable cross-site tracking
  - Compare how Safari, Firefox and Chrome handle third-party cookies today
  - Choose between partitioned cookies and the Storage Access API for a legitimate embed
---

## Introduction

When you visit `news.example`, the page might load an ad from `ads.example`, a video player from `video.example` and a comment widget from `comments.example`. Each of those requests is to a different site from the one you are looking at. Cookies sent or set on those requests are **third-party cookies**: their site is not the **top-level site** — the site shown in the address bar.

Third-party cookies power useful things — embedded comment widgets that know you are logged in, single sign-on across a company's domains, payment iframes — and one thing users widely object to: **cross-site tracking**. That tension has driven a decade of browser changes, and it is why a feature that works in Chrome can silently fail in Safari.

## Before you start

- [[b3-cookies]] — especially `SameSite` ([[b3-cookie-samesite]]).
- [[b3-same-site-vs-same-origin]] — what "site" means (scheme plus registrable domain).

## First-party or third-party?

The classification depends on context, not on the cookie. The same `ads.example` cookie is first-party when you visit `ads.example` directly, and third-party when an `ads.example` iframe is embedded in `news.example`.

| Top-level site | Request to | Cookie is |
|---|---|---|
| `https://shop.example` | `https://api.shop.example` | First-party (same site) |
| `https://shop.example` | `https://cdn.other.example` | Third-party |
| `https://news.example` | `https://ads.example` (iframe) | Third-party |

Subdomains of the same registrable domain are first-party. That is why moving your API from `api-shop.herokuapp.example` to `api.shop.example` often fixes "cookies not working" bugs.

For a third-party cookie to be sent at all, it must have `SameSite=None; Secure`; `Lax` and `Strict` cookies are never sent in a cross-site subresource or iframe request.

## How tracking works

`ads.example` is embedded on thousands of sites. On your first visit to any of them, its response sets `Set-Cookie: uid=777; SameSite=None; Secure; Max-Age=31536000`. On every later site that embeds `ads.example`, the browser sends `uid=777` along with a `Referer` or a URL parameter naming the page. The ad company can now join your visits to `news.example`, `shoes.example` and `health.example` into one profile, without you ever visiting `ads.example`.

```mermaid title="One cookie, many sites"
sequenceDiagram
  participant B as Browser
  participant A as ads.example
  B->>A: from news.example (no cookie yet)
  A-->>B: Set-Cookie uid=777; SameSite=None; Secure
  B->>A: from shoes.example, Cookie uid=777
  B->>A: from health.example, Cookie uid=777
  Note over A: uid 777 visited news, shoes and health
```

The cookie is the same in every context because, classically, the browser keyed the cookie jar only by the cookie's own domain. That is what browsers have changed.

## Browser behaviour today

| Browser | Default behaviour (late 2026) |
|---|---|
| Safari | Blocks all third-party cookies by default since Safari 13.1 (2020), via Intelligent Tracking Prevention (ITP) |
| Firefox | **Total Cookie Protection** (default since 2022): third-party cookies are partitioned per top-level site, so `uid` on `news.example` and `uid` on `shoes.example` are separate cookies |
| Chrome | Third-party cookies still allowed by default; users can block them in settings, and Incognito blocks them |
| Brave | Blocks cross-site tracking cookies by default |

Partitioning, as Firefox does, is a clever middle ground: an embedded widget still has cookies, so it works within one site, but it cannot recognise the user across sites. Blocking, as Safari does, is stricter; embeds that need their own login must ask for access explicitly.

## Third-Party Cookie Deprecation {#b3-cookie-deprecation}

**Third-party cookie deprecation** is the name for the industry-wide effort to stop browsers from sending unpartitioned third-party cookies by default. Safari and Firefox completed their versions years ago. Chrome's plan was the most watched, because Chrome has the largest share and because Google also runs a large ad business.

The timeline matters because a great deal of outdated advice still circulates:

1. **2020** — Google announced it would phase out third-party cookies in Chrome within two years, and started the **Privacy Sandbox**, a set of proposed APIs (Topics, Protected Audience, Attribution Reporting and others) meant to support advertising use cases without cross-site identifiers.
2. **2022–2023** — the date slipped several times, partly due to oversight by the UK Competition and Markets Authority.
3. **January 2024** — Chrome disabled third-party cookies for 1% of users as a test.
4. **July 2024** — Google announced it would not remove third-party cookies outright, proposing user choice instead.
5. **April 2025** — Google said it would keep the current approach, with third-party cookies controlled through Chrome's existing settings, and would not show a new standalone prompt.
6. **Later in 2025** — Google announced it was retiring most of the Privacy Sandbox advertising APIs.

The practical conclusion for an engineer in 2026: **you cannot rely on third-party cookies.** Safari and Firefox users, Chrome Incognito users, and Chrome users who blocked them already do not send them, which together is a large share of traffic. The deprecation effort also produced standards that do work across browsers, and those are what new code should use:

- **CHIPS** (Cookies Having Independent Partitioned State): the `Partitioned` attribute described below.
- **Storage Access API**: lets an embed ask for its unpartitioned cookies after a user gesture.
- **Federated Credential Management (FedCM)**: a browser-mediated sign-in flow for identity providers that used to depend on third-party cookies (Chromium browsers and Firefox).

Some sources still say "Chrome will remove third-party cookies in 2024" or "2025"; treat that as outdated. Policy may change again, which is one more reason to design embeds that work without third-party cookies.

## Partitioned cookies (CHIPS)

A cookie with the **`Partitioned`** attribute is stored in a jar keyed by the pair (top-level site, cookie's site):

```http
Set-Cookie: __Host-widget=abc; Secure; Path=/; SameSite=None; Partitioned
```

When `chat.example` is embedded on `shop.example`, it gets one jar; embedded on `news.example`, another. A support chat widget can keep its conversation per site, but cannot link the two. CHIPS is supported in Chrome (since 114), Edge, Firefox and Safari (in recent versions). Partitioned cookies require `Secure`, and the `__Host-` prefix is recommended.

## The Storage Access API

Some embeds need the user's *real* first-party cookies — for example a document viewer from `docs.example` embedded in `wiki.example`, showing the user's own files. The **Storage Access API** lets the iframe ask:

```js
// Inside the docs.example iframe, in response to a click
button.addEventListener('click', async () => {
  if (await document.hasStorageAccess()) return loadFiles();
  try {
    await document.requestStorageAccess(); // may show a browser prompt
    loadFiles(); // requests now carry docs.example's unpartitioned cookies
  } catch {
    showSignInPopup(); // denied: fall back to opening docs.example in a window
  }
});
```

This is browser-only code and was not run here. The request requires a user gesture, and browsers apply heuristics (for example, Safari requires the user to have interacted with `docs.example` as a top-level site before). It is supported in Safari, Firefox, Chrome and Edge.

## In real systems

Single sign-on that relied on hidden iframes checking a session at the identity provider broke under ITP; providers moved to top-level redirects, popups, and FedCM. Analytics moved to first-party collection endpoints on the site's own domain. Embedded widgets adopted `Partitioned` cookies or token-based auth passed via `postMessage` ([[b3-postmessage-origin-check]]). The general lesson: **put your API on a subdomain of the site that uses it**, so its cookies are first-party.

## Common mistakes

> [!MISTAKE] Testing only in Chrome
> An embedded login that works in Chrome may fail in Safari and Firefox. Test cross-site flows in every engine, and in Chrome with third-party cookies blocked.

- **Forgetting `SameSite=None; Secure`** on a cookie that genuinely must be sent cross-site.
- **Hosting the API on an unrelated domain** such as a PaaS default host, making all its cookies third-party.
- **Assuming "same-site" means "same-origin"**; subdomains are same-site and first-party.

## Interview perspective

Expect "What is a third-party cookie and why are browsers blocking them?" Define it relative to the top-level site, explain cross-site tracking with one example, then list the replacements (partitioning/CHIPS, Storage Access API, FedCM) and state current browser behaviour precisely, including that Chrome did not complete its removal.

```quiz
Q: A page on `https://shop.example` calls `https://api.shop.example`. Are cookies for `api.shop.example` third-party?
- [ ] Yes, because the host differs
- [x] No, both are the same site `shop.example`
- [ ] Yes, unless the API sets CORS headers
- [ ] Only for POST requests
> Third-party is about sites, not hosts. Subdomains of the same registrable domain are same-site and first-party. CORS concerns reading responses, not cookie classification.
```

```quiz
Q: What does the `Partitioned` attribute achieve for a cookie set by an embedded `chat.example` iframe?
- [ ] It makes the cookie first-party
- [ ] It hides the cookie from JavaScript
- [x] It stores a separate copy per top-level site, so the embed works but cannot track across sites
- [ ] It removes the need for `Secure`
> CHIPS keys the cookie by top-level site. The widget keeps state on each site separately; it still needs `Secure`.
```

## Practice

1. Classify five request/top-level pairs as first- or third-party.
2. Your embedded support widget loses state in Safari. Propose a fix using CHIPS.
3. Explain why moving an identity provider's session check from an iframe to a top-level redirect works in all browsers.

## Quick revision {#quick-revision}

- Third-party = cookie's site differs from the top-level site; subdomains are first-party.
- Cross-site cookies need `SameSite=None; Secure`.
- Safari blocks them (ITP, 2020); Firefox partitions them (Total Cookie Protection, 2022); Chrome still allows by default after abandoning removal (2024–2025).
- CHIPS: `Partitioned` → per-top-level-site jar.
- Storage Access API: `document.requestStorageAccess()` after a user gesture.
- FedCM replaces iframe-based identity flows.

## Key takeaways {#key-takeaways}

- First- versus third-party depends on the page you are on, not on the cookie.
- Third-party cookies enable tracking because one identifier is shared across sites.
- Never depend on third-party cookies; a large share of users already do not send them.
- Use first-party hosting, partitioned cookies, or the Storage Access API for embeds.
- Chrome's deprecation plan changed several times; check dates before quoting it.
