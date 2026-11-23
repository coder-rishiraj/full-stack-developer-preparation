---
summary: Writing a Content Security Policy is the easy part; getting a strict one into production without breaking the site is the real engineering work. You will learn a step-by-step rollout using Report-Only, how to generate nonces in server-rendered and static apps, how to handle third-party scripts and frameworks, and how to keep a policy healthy once it is enforced.
difficulty: advanced
minutes: 45
objectives:
  - Plan a staged CSP rollout from inventory through Report-Only to enforcement and monitoring
  - Choose a nonce-based, hash-based or allowlist policy based on how the app's HTML is rendered and cached
  - Implement per-response nonces in a server-rendered app without leaking them through caches
  - Handle third-party scripts, frameworks and development tooling without weakening script-src
  - Design ongoing ownership, reporting and review so the policy stays strict over time
---

## Introduction

The lesson on [[b3-csp]] explains what each directive does. This lesson is about the situation most engineers actually face: an existing application, built over years, with inline scripts in templates, a tag manager adding marketing pixels, a chat widget, a payment iframe and an analytics library, and a security review that says "add a strict CSP". Turning the header on with a strict policy would break half of it. Turning it on with a loose policy would protect nothing.

A **CSP deployment strategy** is the sequence of steps that gets you from no policy to a strict, enforced one without an outage, and the practices that keep it strict as the app changes. The core idea is simple: observe first, fix the causes of violations, enforce only what you have observed working, and keep observing.

## Before you start

- **CSP directives, nonces, hashes and Report-Only** — all taught in [[b3-csp]], especially [[b3-csp-nonces-hashes]] and [[b3-csp-report-only]].
- **XSS** — what the policy is defending against. See [[b3-xss]].
- **HTTP caching** — why a cached page and a per-response nonce conflict. See [[b3-http-caching]].
- **Server-side rendering** — how HTML is produced per request in frameworks. See [[b4-ssr]].

## The intuition

Think of introducing a new access-control system in an office that has run without one for years. If you lock every door on Monday, people whose badges were never registered cannot reach their desks. So you install the readers in **logging mode** first: every swipe is recorded, nobody is stopped. After a few weeks you know who goes where, you register the badges that should exist, you remove the side door nobody needed, and only then do you switch the readers to **enforce**. After that, new hires get badges as part of onboarding, not by propping doors open. Report-Only is logging mode, enforcement is locking the doors, and the review process is onboarding.

## Choosing the target policy

Decide what kind of policy you are aiming for before collecting reports, because it changes what you look for.

| Policy style | How scripts are approved | Fits | Weakness |
|---|---|---|---|
| Nonce-based strict | `'nonce-…' 'strict-dynamic'` | Pages rendered per request (SSR, server templates) | Needs per-response HTML; conflicts with shared caching |
| Hash-based strict | `'sha256-…' 'strict-dynamic'` | Static sites and single-page apps served as fixed files | Every inline script change needs a rebuilt hash |
| Host allowlist | `'self' https://cdn…` | Quick start, legacy apps | Often bypassable through allowed hosts |

Browser security teams recommend the first two, because they do not depend on every allowed host being free of attacker-usable content. For a single-page app whose `index.html` is a build artifact, the usual answer is to have the build tool compute hashes of any inline bootstrap script, or to have no inline scripts at all and approve the entry bundle by hash or by a nonce added at the edge. For server-rendered apps (Next.js, Rails, Django, Spring with Thymeleaf), nonces fit naturally because the server already writes every `<script>` tag.

Whatever the script strategy, the non-script parts of the target policy are similar: `object-src 'none'`, `base-uri 'none'` (or `'self'` if you use `<base>`), `frame-ancestors` set to `'none'` or your real embedders, `form-action 'self'`, and explicit `connect-src`, `img-src` and `font-src` lists.

## The rollout, step by step

### 1. Inventory

Before writing anything, list what the page loads. Open a few key pages with DevTools' Network panel and record, per resource type, the hosts involved; search templates for `<script>` without `src`, `on…=` attributes, `javascript:` URLs, `eval`, `new Function` and string timers. Inventory every third-party tag, including those added by a tag manager at runtime, which you will not find in your source.

The inventory usually shows that most inline code falls into a few buckets: configuration blobs, framework hydration data, small UI handlers, and third-party snippets pasted from vendor documentation. Each bucket has a standard fix.

### 2. Deploy a Report-Only policy

Ship the target policy as `Content-Security-Policy-Report-Only`, with both reporting mechanisms so every browser reports:

```http
Content-Security-Policy-Report-Only: script-src 'nonce-{N}' 'strict-dynamic'; object-src 'none';
  base-uri 'none'; report-uri https://shop.example/csp-reports; report-to csp
Reporting-Endpoints: csp="https://shop.example/csp-reports"
```

If you already enforce a weaker policy, keep it and add the stricter one in Report-Only alongside; both are evaluated independently. Start with a sample of traffic if report volume is a worry, and add `'report-sample'` to `script-src` so reports include the first 40 characters of blocked inline code.

### 3. Collect, triage and fix

Let reports accumulate across a full usage cycle (a week covers most weekly jobs and rarely used flows). Aggregate them by effective directive and blocked origin or `inline`/`eval`, and filter out noise from browser extensions, injected proxies and bots. What remains is a list of real gaps, and each has a standard fix:

- **Inline configuration and hydration data** → render with the nonce, or move to a `<script type="application/json">` data block parsed by the bundle.
- **Inline event handlers and `javascript:` URLs** → replace with `addEventListener` in a bundled file. Nonces cannot approve handler attributes.
- **`eval` and string timers** → replace with real functions; upgrade libraries that compile code at runtime; reach for `'unsafe-eval'` only for a dependency you cannot replace, and record why.
- **Third-party scripts** → load them from a nonce-approved script (with `'strict-dynamic'` their descendants are trusted), or add the vendor's documented nonce option.
- **Images, fonts and API calls on other origins** → add those origins to `img-src`, `font-src`, `connect-src`.
- **Things nobody recognises** → investigate; occasionally a report reveals an injection bug or a forgotten tracker.

Repeat until a full cycle produces only noise.

### 4. Enforce

Switch the header name to `Content-Security-Policy`. Keep reporting directives in the enforced policy so you still see violations, now meaning real breakage or blocked attacks. Roll out gradually if your infrastructure allows it (a percentage of traffic, then all), and have a rollback ready: since the policy is one header, rollback is usually a configuration change.

### 5. Ratchet and maintain

Once enforced, tighten in the same way: put the next stricter version in Report-Only, observe, then enforce. Make the policy part of code review, so that adding a vendor or an inline script is an explicit change to the policy with a reviewer, not a production surprise. Give the report endpoint an owner, alerting on spikes, and a dashboard. A sudden spike of `script-src` violations from one page after a deploy is a bug; a steady trickle of blocked inline scripts from user-content pages may be blocked attacks.

```mermaid title="CSP rollout loop"
flowchart LR
  A["Inventory resources and inline code"] --> B["Ship target policy as Report-Only"]
  B --> C["Aggregate and filter reports"]
  C --> D{"Real violations left?"}
  D -- yes --> E["Fix code or adjust policy"]
  E --> C
  D -- no --> F["Enforce, keep reporting"]
  F --> G["Next stricter policy in Report-Only"]
  G --> C
```

## Implementing nonces correctly

Nonce handling is where most strict deployments go wrong, so look at the whole flow in one place. The handler below is reduced to a pure function so it can run anywhere; a real server would call it inside its request handler and write the headers and body to the response.

```js title="render-page.js"
// A request handler reduced to a pure function so the nonce flow is visible.
// randomBytes is passed in; a real server uses crypto.getRandomValues.
function renderPage(randomBytes, user) {
  const nonce = btoa(String.fromCharCode(...randomBytes(16)));
  const csp = [
    `script-src 'nonce-${nonce}' 'strict-dynamic'`,
    "object-src 'none'",
    "base-uri 'none'",
    "report-to csp",
  ].join('; ');
  // Escape '<' so user data cannot close the script element.
  const boot = JSON.stringify({ name: user.name }).replace(/</g, '\\u003c');
  const html = `<script nonce="${nonce}">window.__BOOT__ = ${boot};</script>\n`
    + `<script nonce="${nonce}" src="/assets/app.js"></script>`;
  return {
    headers: {
      'Content-Security-Policy-Report-Only': csp,
      'Reporting-Endpoints': 'csp="https://shop.example/csp-reports"',
      'Cache-Control': 'private, no-store',  // a nonce must never be shared via a cache
    },
    html,
  };
}

const fakeRandom = (n) => Uint8Array.from({ length: n }, (_, i) => i * 7);
const page = renderPage(fakeRandom, { name: '</script><script>alert(1)</script>' });
console.log(page.headers);
console.log(page.html);
```

```output
{
  'Content-Security-Policy-Report-Only': "script-src 'nonce-AAcOFRwjKjE4P0ZNVFtiaQ==' 'strict-dynamic'; object-src 'none'; base-uri 'none'; report-to csp",
  'Reporting-Endpoints': 'csp="https://shop.example/csp-reports"',
  'Cache-Control': 'private, no-store'
}
<script nonce="AAcOFRwjKjE4P0ZNVFtiaQ==">window.__BOOT__ = {"name":"</script><script>alert(1)</script>"};</script>
<script nonce="AAcOFRwjKjE4P0ZNVFtiaQ==" src="/assets/app.js"></script>
```

The fake random source makes the output reproducible; in production it must be `crypto.getRandomValues(new Uint8Array(16))` (or `crypto.randomBytes(16)` in Node.js), called once per response. Several details in this short function each prevent a real failure:

- **One nonce, generated per call, used in the header and every tag.** Generating it in a module-level constant at startup would give every user the same value for the life of the process.
- **The user's name cannot break out.** The attacker-controlled name contains `</script>`; escaping `<` as `<` keeps it inside the JSON string. Without that escape, the browser's HTML parser would end the script element early and parse the attacker's `<script>`; CSP would then block that script because it has no nonce, but you should not rely on CSP to catch a bug you can prevent.
- **`Cache-Control: private, no-store`.** If a CDN or shared proxy cached this HTML, every visitor would receive the same nonce, and an attacker could read it from their own copy and use it in an injection. Pages that must be cached at the edge need the edge itself to generate and substitute the nonce, or a hash-based policy.

Frameworks wrap this pattern. In Next.js (App Router), the documented approach is middleware that generates a nonce per request, sets the CSP header and passes the nonce in a request header, after which Next.js applies it to the scripts it renders; that makes those pages dynamically rendered rather than statically cached, which is the same caching trade-off. Spring Security, Helmet and similar libraries can set the header, but you still need to plumb the nonce into your templates.

## Third parties and frameworks

**Tag managers and marketing scripts** are the hardest part. With `'strict-dynamic'`, a nonce-approved tag manager may load whatever its configuration says, which keeps the site working but means anyone with access to the tag manager can run script on your pages. That is a governance problem rather than a CSP one: restrict who can publish tags. Some vendors' snippets use `document.write` or inline handlers, which `'strict-dynamic'` does not cover; prefer vendors that document CSP support.

**Embedded widgets in iframes** (payment fields, video players, maps) need `frame-src` entries for their origins. Their own scripts run in their own documents under their own policies, so they do not need your `script-src`.

**Development tooling** frequently needs things production must not allow: bundler configurations that use `eval`-based source maps, hot-module-replacement clients that open WebSockets to a dev server, injected inline style tags. Use a separate, looser policy in development, and test the production policy against a production build, ideally in an end-to-end test that fails on any `securitypolicyviolation` event.

**CSS-in-JS and component libraries** often inject `<style>` elements. Pass the nonce through their configuration if they support it; otherwise accept `'unsafe-inline'` in `style-src` only, as discussed in [[b3-csp-style-src]].

## Going beyond script-src: Trusted Types

A strict `script-src` stops injected markup from running, but DOM-based XSS can also occur through approved code that passes an attacker-controlled string to a dangerous sink such as `innerHTML`, `document.write` or `script.src`. **Trusted Types** close that path. With `require-trusted-types-for 'script'` in the policy, those sinks reject plain strings and accept only objects created by a named policy function that you write and review (for example one that runs DOMPurify). Violations are reported like any other CSP violation, so the same Report-Only rollout applies: enable it in report mode, find each sink that receives a string, and fix it. Trusted Types shipped first in Chromium-based browsers; check current support in other browsers before relying on it, and treat it as an additional layer.

## In real systems

Teams that run strict CSP at scale typically keep the policy in one place in code (a middleware or edge function), with tests asserting its exact value so that changes show up in review. They run a report collector (self-hosted or a hosted service) with filtering and alerting, and treat a jump in violations after a deploy as a release blocker. Large sites often run different policies on different surfaces, strict on authenticated and payment pages and looser on marketing pages that depend on many third-party tags, because the header is per response and the risk is not uniform. CSP sits alongside other response headers such as HSTS and `X-Content-Type-Options`; see [[b3-security-headers]].

## Trade-offs

A staged rollout costs time: weeks of Report-Only, triage effort, and code changes to remove inline handlers. The payoff is an enforced policy that did not cause an outage and that the team understands. Skipping straight to enforcement with a loose policy is faster but mostly cosmetic. Nonces cost per-request rendering and limit caching; hashes cost build-step complexity and break on any inline change. Host allowlists are cheapest to start and weakest in the end. Choose based on how your HTML is produced, and remember that a slightly weaker policy that is actually enforced beats a perfect one stuck in Report-Only.

## Common mistakes

- **Enforcing without a Report-Only phase.** The first sign of a missing source is a support ticket.
- **Never leaving Report-Only.** A report-only policy blocks nothing; set an enforcement date and an owner.
- **Static or cached nonces.** A nonce in a cached page or generated at server start is reusable by attackers.
- **Fixing every report by widening the policy.** Adding `'unsafe-inline'` or a whole CDN to silence reports undoes the work; fix the code instead.
- **Ignoring report noise or drowning in it.** Filter extension and bot reports, then alert on what remains.
- **Testing only in development.** Dev servers need a looser policy; verify the production policy against a production build.

## Interview perspective

A common question is "How would you add CSP to an existing large application?" A strong answer walks through inventory, a Report-Only deployment of a nonce- or hash-based target policy, report aggregation and filtering, fixing inline code rather than loosening the policy, staged enforcement with continued reporting, and ownership afterwards. Good follow-ups to anticipate: how nonces interact with CDN caching (they must not be shared; use hashes or edge-generated nonces), how to deal with a tag manager (`'strict-dynamic'` plus governance of who can publish tags), and what CSP does not cover (DOM XSS through approved code, addressed by Trusted Types).

```quiz
Q: A server-rendered page uses a nonce-based CSP, and the team puts the HTML behind a CDN that caches it for 10 minutes. What is the problem?
- [ ] The CDN strips the CSP header, so nothing is enforced
- [x] Every visitor in that window gets the same nonce, so an attacker can read it from their own copy and reuse it in an injection
- [ ] Browsers reject nonces on cached responses
- [ ] Nothing; nonces only need to be unpredictable, not unique per response
> A nonce's protection depends on the attacker not knowing it at injection time. A shared cached page gives every visitor, including the attacker, the same value. Use `private, no-store`, generate the nonce at the edge, or switch that page to hashes.
```

```quiz
Q: During Report-Only, reports show inline `onclick` handlers on the settings page. Which fix keeps `script-src` strict?
- [ ] Add the page's nonce to each `onclick` attribute
- [ ] Add `'unsafe-inline'` to `script-src` for that page
- [x] Move the handlers into a bundled script that uses `addEventListener`
- [ ] Add `'strict-dynamic'`
> Nonces apply to `<script>` elements, not event-handler attributes, and `'strict-dynamic'` only propagates trust to scripts created by trusted scripts. `'unsafe-inline'` would re-enable injected handlers too. Moving the code into a file is the fix that removes the inline code instead of permitting it.
```

```quiz
Q: Why keep reporting directives in a policy after it has been switched to enforcement?
- [ ] Browsers ignore enforced policies without a reporting directive
- [ ] Reporting makes the policy evaluate faster
- [x] Violations now indicate real breakage or blocked injection attempts, and you need to see them
- [ ] Reports are required for `'strict-dynamic'` to work
> Enforcement works without reporting, but then breakage after a deploy is only visible in users' consoles, and blocked attacks leave no trace. Continued reporting turns the policy into a monitoring signal.
```

## Practice

1. Pick an app you have built. Write its inventory: every script, style, image, font and connection origin, every inline script and handler. Decide whether it fits a nonce or hash policy and write the target header.
2. Add a Report-Only header to that app with a local report endpoint that logs request bodies. Click through every page and group the reports with the triage program from [[b3-csp-report-only]].
3. Fix the reported inline code without adding `'unsafe-inline'`, then switch to enforcement and confirm no reports remain on a normal session.
4. Write an end-to-end test that listens for `securitypolicyviolation` on each page and fails if one fires.

## Quick revision {#quick-revision}

- Goal: a strict, enforced policy reached without an outage, then kept strict.
- Target style: nonce + `'strict-dynamic'` for per-request HTML; hash + `'strict-dynamic'` for static/cached HTML; host allowlists are weakest.
- Always add `object-src 'none'`, `base-uri 'none'`, explicit `frame-ancestors`, `form-action`, `connect-src`, `img-src`, `font-src`.
- Steps: inventory → Report-Only (both `report-uri` and `report-to`) → aggregate, filter noise, fix code → enforce with reporting on → ratchet via Report-Only.
- Fixes: inline config → nonce or JSON data block; inline handlers → `addEventListener`; `eval` → real functions; third parties → load from nonce-approved script.
- Nonces: ≥128-bit, per response, same value in header and tags, never in shared caches (`private, no-store`, edge-generated nonces, or hashes).
- Separate dev policy; test the production policy on a production build.
- Trusted Types (`require-trusted-types-for 'script'`) cover DOM-XSS sinks; roll out the same way.
- Ownership: policy in code with review, report collector with alerting.

## Key takeaways {#key-takeaways}

- Deploying CSP is an observe–fix–enforce loop, with Report-Only as the observation tool and reports as the to-do list.
- Choose nonces or hashes based on how the HTML is rendered and cached; a nonce in a shared cache is no protection.
- Fix violations by removing inline code and `eval`, not by widening the policy.
- Third-party scripts are mostly a governance problem once `'strict-dynamic'` is in place.
- An enforced, monitored, owned policy is the end state; a Report-Only header with nobody reading it is not.
