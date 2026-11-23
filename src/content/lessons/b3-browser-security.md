---
summary: The browser runs code from many mutually distrustful websites side by side, and its security model is the set of rules that keeps them apart. You will learn the threat model a web app faces, the boundaries the browser enforces (origins, sites, cookies, frames), where those boundaries leave gaps, and how the attacks in this module — XSS, CSRF, clickjacking and open redirects — each exploit one of those gaps.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the web's threat model and why the attacker is usually "another website the user visits"
  - Distinguish the origin and site boundaries and say which browser features are keyed on each
  - Map XSS, CSRF, clickjacking and open redirects to the specific gap in the browser model each one exploits
  - Explain defence in depth for a web app and name the layer that stops each attack class
  - Choose the right lesson-level defence (encoding, tokens, SameSite, frame-ancestors, security headers) for a described vulnerability
---

## Introduction

When you open a banking tab and a news tab in the same browser, both pages run JavaScript on the same machine, in the same program, sharing the same cookie jar and network connection. The news page might carry adverts from a dozen companies you have never heard of. None of that code should be able to read your bank balance or move your money. Yet the browser cannot simply isolate every page completely, because the web depends on pages linking to, embedding, and sending requests to one another.

**Browser security** is the set of rules a browser uses to let pages interact while stopping them from abusing each other. The central rule is the **Same-Origin Policy**: code from one origin cannot read data belonging to another. Around it sit cookie rules, frame rules, process isolation and opt-in response headers that a server sends to tighten the defaults.

This lesson is the map for the module. It explains who the attacker is, what the browser protects by default, and where the defaults leave holes. Each later lesson takes one hole and shows how attacks use it and how to close it:

- [[b3-xss]] — the attacker gets *their script* to run inside *your origin*, so the Same-Origin Policy no longer helps.
- [[b3-csrf]] — the attacker's page makes the browser *send* a request to your site, with your user's cookies attached.
- [[b3-clickjacking]] — the attacker *frames* your page and tricks the user into clicking it.
- [[b3-open-redirect]] — your own site forwards users to a URL the attacker chose.
- [[b3-security-headers]] — the headers that switch on stricter browser behaviour.

## Before you start

- **Origins** — scheme, host and port, and what the Same-Origin Policy blocks. See [[b3-same-origin]] and [[b3-origin-definition]].
- **Cookies** — how the browser stores them and attaches them to requests. See [[b3-cookies]] and [[b3-cookie-attributes]].
- **HTTP basics** — requests, responses and headers. See [[b3-fetch]].

## The intuition

Think of the browser as an apartment building. Each origin is an apartment with its own lock: residents of 4B cannot walk into 7A and read the mail on the table. That is the Same-Origin Policy.

But the building also has shared facilities. Anyone can slip a letter under any door (a page can *send* a request to any site). The doorman hands each resident's keys to whoever arrives with a parcel addressed to that apartment (cookies are attached to requests based on where they go, not who sent them). Apartments have windows that other apartments can look into if the curtains are open (framing). And if an intruder gets *inside* an apartment — by being invited in through a badly checked delivery — the lock on the door no longer matters at all (XSS).

Every attack in this module is one of those shared facilities used against the resident. The analogy stops working in one place: in a real building, the doorman would notice who is asking. Browsers historically did not, which is why most defences in this module amount to teaching the browser or the server to ask "who sent this?".

## The threat model

A **threat model** says who the attacker is and what they can do. For browser security the standard model is the **web attacker**:

- They control their own website (`evil.example`) and can get your user to visit it — by email, an advert, a forum link or a compromised third-party page.
- They can put any HTML and JavaScript on that site, including forms, iframes and `fetch` calls aimed at your site.
- They **cannot** read network traffic or change your server. They are not on the user's machine.

A second model, the **network attacker**, can see or alter traffic between the user and your server — a hostile Wi-Fi hotspot, for example. HTTPS is the defence against them; [[b3-hsts]] stops them from downgrading a user to plain HTTP.

The important consequence of the web attacker model is that most attacks need **no bug in the browser**. They use legitimate features — forms that post cross-site, iframes, redirects, user-supplied text rendered into HTML — in combination with a mistake in *your* application. That is why these are application-security topics a frontend engineer is responsible for.

## The boundaries the browser enforces

### Origin

An **origin** is the triple of scheme, host and port: `https://app.example:443`. The Same-Origin Policy stops a script on one origin from *reading* responses, DOM, or storage belonging to another. `localStorage`, IndexedDB, and access to another window's `document` are all keyed by origin. Cross-origin *reads* need the other side's consent through [[b3-cors]].

Note the asymmetry: the policy restricts **reading**, not **sending**. A page on `evil.example` can submit a form to `https://bank.example/transfer`, load an image from it, or navigate a frame to it. It just cannot read what comes back. This asymmetry is the root of CSRF and clickjacking.

### Site

A **site** is coarser: the scheme plus the **registrable domain** (also called eTLD+1 — the public suffix such as `.com` or `.co.uk` plus one label). `https://app.example.com` and `https://api.example.com` are different origins but the **same site**. Cookies are scoped by domain rather than origin, and the `SameSite` cookie attribute, Chromium's process isolation ([[b3-site-isolation]]) and several Fetch Metadata headers all work at site granularity. The difference is explained in [[b3-same-site-vs-same-origin]].

| Boundary | Defined by | Features keyed on it |
|---|---|---|
| Origin | scheme + host + port | DOM access, `localStorage`, IndexedDB, CORS, `postMessage` target checks |
| Site | scheme + registrable domain | `SameSite` cookies, site isolation, `Sec-Fetch-Site` |
| Cookie domain/path | `Domain` and `Path` attributes | which requests carry a cookie |

### Ambient authority

Cookies are **ambient credentials**: the browser attaches them automatically to every request going to the cookie's domain, whoever initiated it. That convenience is what makes "stay logged in" work, and it is also what makes CSRF possible. The `SameSite` attribute ([[b3-cookie-samesite]]) is the modern restriction on it.

### Frames and windows

A page can embed any other page in an `<iframe>` unless that page forbids it. Cross-origin frames cannot read each other, but they render on top of one another, which is what clickjacking abuses. Frames can communicate safely through [[b3-postmessage]], provided the receiver checks `event.origin`.

### Process isolation

Modern browsers put different sites in different operating-system processes ([[b3-site-isolation]], [[b3-browser-security-sandbox]]), so that a memory-reading bug such as Spectre in one renderer cannot read another site's data. This protects against browser and CPU flaws; it does nothing about application bugs such as XSS, because injected script runs inside the victim's own process with full rights.

## Where the gaps are

```mermaid title="Each attack exploits one gap in the default model"
flowchart LR
  SOP["Same-Origin Policy: blocks cross-origin reads"]
  SOP --> G1["Gap: attacker code runs inside your origin"]
  SOP --> G2["Gap: cross-site sends still carry cookies"]
  SOP --> G3["Gap: any page may frame yours"]
  SOP --> G4["Gap: your site navigates where a URL says"]
  G1 --> XSS["XSS"]
  G2 --> CSRF["CSRF"]
  G3 --> CJ["Clickjacking"]
  G4 --> OR["Open redirect"]
```

| Attack | What the attacker achieves | Primary defence | Second layer |
|---|---|---|---|
| XSS | Runs script as your origin: reads data, acts as the user | Context-aware output encoding, sanitising HTML | CSP, Trusted Types, `HttpOnly` cookies |
| CSRF | Makes the user's browser perform a state-changing request | CSRF tokens or Fetch Metadata / `Origin` checks | `SameSite` cookies |
| Clickjacking | Tricks a click on your framed page | CSP `frame-ancestors` | `X-Frame-Options` |
| Open redirect | Uses your trusted domain to send users anywhere | Allow-list redirect targets | Interstitial warning page |
| Network downgrade | Reads or alters traffic | HTTPS everywhere | HSTS, preload list |

Notice that XSS is different in kind from the others. CSRF, clickjacking and open redirect all happen *from outside*; the attacker's code stays on their own origin. XSS puts the attacker *inside*, and once there, every same-origin protection — including CSRF tokens, which script on the page can read — is defeated. That is why XSS is usually treated as the most serious client-side vulnerability.

## Defence in depth

No single control is perfect, so production apps stack them. A typical stack for a logged-in web app:

1. **Correct code.** Encode output by context, validate redirect targets, require a CSRF token or check `Origin` on every state-changing endpoint.
2. **Safer defaults from frameworks.** React and other templating systems escape text automatically; server frameworks include CSRF middleware.
3. **Cookie attributes.** `Secure`, `HttpOnly`, `SameSite=Lax` (or `Strict`), and the `__Host-` prefix ([[b3-cookie-security-model]]).
4. **Response headers.** `Content-Security-Policy` ([[b3-csp]]), `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`.
5. **Browser isolation.** Site isolation and, where you need it, cross-origin isolation ([[b3-cross-origin-isolation]]).

The reasoning behind stacking is that each layer covers a different failure. If a developer forgets to escape one field, CSP can stop the injected script from running. If CSP has a gap, `HttpOnly` still stops the session cookie from being read directly. None of these layers replaces the first one: headers are a safety net, not the fix.

> [!IMPORTANT] Headers do not fix bugs
> A strict CSP or `SameSite` cookie reduces the damage of an application bug. It does not make the bug go away, and browsers differ in what they support. Always fix the root cause first, then keep the header as the backstop.

## Worked example: classifying a vulnerability report

A security review of a shop app produces four findings. For each, decide the attack class and the defence.

1. *"The search page prints `?q=` back into the HTML without escaping."* User-controlled text becomes markup in your origin — **reflected XSS**. Fix: HTML-encode the value; add CSP as a backstop.
2. *"`POST /account/email` changes the email with only the session cookie as authentication."* Another site can submit this form and the browser attaches the cookie — **CSRF**. Fix: require a CSRF token or reject requests whose `Origin` or `Sec-Fetch-Site` shows a cross-site sender; set `SameSite=Lax`.
3. *"The 'Delete account' page can be loaded in an iframe on any site."* — **clickjacking**. Fix: `Content-Security-Policy: frame-ancestors 'self'`.
4. *"`/login?next=https://anything` redirects there after login."* — **open redirect**. Fix: resolve `next` with the URL API and only follow same-origin targets.

The skill being practised is the mapping in the table above: once you can name the gap, the defence follows.

## In real systems

Security work on a frontend team usually looks like this: the framework handles most encoding; a shared middleware sets security headers on every response; session cookies are `HttpOnly; Secure; SameSite=Lax`; CSRF protection is on by default in the server framework; and a CSP is rolled out in report-only mode first ([[b3-csp-deployment]]). Reviews concentrate on the places those defaults are bypassed: `innerHTML` and `dangerouslySetInnerHTML`, URL parameters used for navigation, endpoints that accept `GET` for state changes, and third-party scripts loaded into the page — which run with full rights in your origin and are effectively trusted code.

## Common mistakes

- **Believing CORS is a security feature that protects the server.** CORS relaxes the Same-Origin Policy for reads. Without CORS, the request is often *still sent*; only the response is hidden. It does not stop CSRF.
- **Treating `HttpOnly` as an XSS defence.** It stops script from reading the cookie, but injected script can still send requests that carry the cookie and read the responses, because it is same-origin.
- **Storing tokens in `localStorage` "to avoid CSRF".** It removes ambient authority, which does stop CSRF, but any XSS can then read the token outright. See [[b3-storage-security]] for the trade-off.
- **Thinking a framework makes the app immune.** Frameworks escape the common case; the escape hatches (`dangerouslySetInnerHTML`, `v-html`, `bypassSecurityTrust…`) and URL attributes still need care.

## Interview perspective

**"Explain the Same-Origin Policy and what it does not protect."** Define origin precisely, say the policy blocks cross-origin reads of DOM, storage and responses, then name the gaps: cross-site sends with cookies (CSRF), framing (clickjacking), and code injected into the origin (XSS). Interviewers listen for the read/send asymmetry.

**"Why is XSS worse than CSRF?"** CSRF lets an attacker trigger requests blind; XSS lets them run code as the origin, read every response, read CSRF tokens, and act indefinitely while the page is open. XSS defeats CSRF defences; the reverse is not true.

**"What does defence in depth look like for a login cookie?"** `Secure` (HTTPS only), `HttpOnly` (no script access), `SameSite=Lax` (not sent on cross-site subresource requests or POSTs), `__Host-` prefix (no `Domain`, path `/`, must be Secure), plus CSRF tokens and a CSP.

```quiz
Q: A page on `https://evil.example` runs `fetch('https://bank.example/api/balance', { credentials: 'include' })`. The bank sends no CORS headers. What happens?
- [ ] The browser refuses to send the request because it is cross-origin
- [x] The request is sent (with cookies, subject to SameSite), but the script cannot read the response
- [ ] The response is readable because cookies were included
> The Same-Origin Policy restricts reading, not sending. A simple GET goes out and the server
> processes it; the browser then hides the response from the calling script because no CORS
> header allows it. That is why CORS is not a defence against requests that *change* state.
```

```quiz
Q: Which attack defeats a correctly implemented CSRF token defence?
- [ ] Clickjacking
- [ ] An open redirect
- [x] XSS on the same origin
> Script injected into your origin can read the token from the page or a cookie and include it
> in its own request, because it is same-origin. Clickjacking makes the real user click, which
> also sends the token, but it needs your page framed — a separate defence. XSS bypasses tokens directly.
```

## Practice

1. For your current project, list every cookie it sets and write down its `Secure`, `HttpOnly` and `SameSite` values. Which ones would be sent on a cross-site form POST?
2. Open the Network panel on any logged-in site and find a cross-site request. Which `Sec-Fetch-Site` value does it carry?
3. Write one sentence for each attack in the table explaining *which gap* it uses. Check your answers against the lessons that follow.

## Quick revision {#quick-revision}

- Web attacker: controls their own site, gets the user to visit it; cannot read traffic. Network attacker: can read/alter traffic; stopped by HTTPS + HSTS.
- Origin = scheme + host + port; site = scheme + registrable domain (eTLD+1).
- Same-Origin Policy blocks cross-origin **reads**; cross-site **sends**, framing and navigation are allowed by default.
- Cookies are ambient: attached by destination, not by initiator → CSRF. `SameSite` limits this.
- XSS = attacker code inside your origin → bypasses SOP and CSRF tokens. Defence: encoding, sanitising, CSP, Trusted Types.
- CSRF → tokens, `Origin`/`Sec-Fetch-Site` checks, `SameSite`. Clickjacking → `frame-ancestors`, `X-Frame-Options`. Open redirect → allow-list targets.
- Defence in depth: correct code first, then framework defaults, cookie attributes, headers, isolation.

## Key takeaways {#key-takeaways}

- The browser protects reads across origins by default, but lets pages send requests, embed frames and navigate across sites; most attacks exploit those allowed interactions.
- Attacks in this module need no browser bug: they combine legitimate features with an application mistake.
- XSS is the most serious because it puts the attacker inside your origin, where every same-origin defence stops applying.
- Cookies carry authority automatically, which is the root cause of CSRF; `SameSite` and request-origin checks are the modern answers.
- Security headers and cookie attributes are a backstop that limits damage, never a substitute for fixing the bug.
