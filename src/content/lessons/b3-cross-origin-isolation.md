---
summary: Cross-origin isolation is an opt-in state in which a page promises that nothing cross-origin shares its process unless that content agreed to it. You will learn why Spectre made it necessary, how the COOP and COEP headers turn it on, and what it unlocks, such as SharedArrayBuffer and precise timers.
difficulty: advanced
minutes: 45
objectives:
  - Explain why Spectre-style attacks made the same-origin policy insufficient for powerful APIs
  - Configure Cross-Origin-Opener-Policy and Cross-Origin-Embedder-Policy to make a page cross-origin isolated
  - Choose between require-corp and credentialless and set Cross-Origin-Resource-Policy on subresources
  - Debug a page whose crossOriginIsolated flag is false or whose resources stopped loading
  - Decide whether a product actually needs cross-origin isolation, given its costs to popups and embeds
---

## Introduction

The [[b3-same-origin|same-origin policy]] stops a script from *reading* another origin's data through APIs. It says nothing about data that is already sitting in the script's process memory. For two decades that did not matter: a script had no way to read raw memory. In January 2018 the **Spectre** family of CPU vulnerabilities changed that. Spectre lets code trick the processor into speculatively reading memory it should not, then recover the value by measuring tiny timing differences in the cache. In a browser, that means JavaScript could in principle read anything in its own renderer process — including a cross-origin image or JSON response it had loaded through `<img>`, or the memory of a cross-origin page sharing the process.

Browsers responded in two ways. They removed or coarsened the **high-resolution timers** Spectre needs: `SharedArrayBuffer`, which can be used to build a nanosecond-scale clock, was disabled everywhere, and `performance.now()` was rounded. And they began moving sites into separate processes ([[b3-site-isolation]]). Process isolation alone cannot protect resources a page *embeds*, though, because embedded resources land in the embedder's process.

**Cross-origin isolation** is the bargain that restores the powerful features. A page that is cross-origin isolated has promised two things with HTTP headers: no cross-origin window can hold a reference to it, and every cross-origin resource it loads has explicitly agreed to be loaded. Given those promises, the browser can put the page in a process containing only content that agreed to be there, and it re-enables:

- **`SharedArrayBuffer`** (memory shared between the main thread and workers), required for multithreaded WebAssembly such as video editors, games, and tools like FFmpeg compiled to Wasm;
- **finer `performance.now()`** precision (Chrome uses 5 microseconds when isolated versus 100 microseconds otherwise);
- **`performance.measureUserAgentSpecificMemory()`**, for measuring a page's memory use.

The JavaScript flag `self.crossOriginIsolated` tells you whether you got it.

## Before you start

- **Same-origin policy** — what an origin is and what cross-origin reads are blocked. See [[b3-same-origin]].
- **CORS** — how a server allows a cross-origin read. See [[b3-cors]].
- **Web Workers** — `SharedArrayBuffer` matters because workers share it. See [[b3-web-workers]].
- **HTTP headers** — the whole mechanism is response headers. See [[b3-browser-http]].

## The intuition

Imagine a shared office where any visitor can glance at papers left on the desks. The building rule "do not read other people's files" (the same-origin policy) works only while no one can see through walls. Spectre is the discovery that, with a stopwatch and patience, people can. Two fixes follow: take the stopwatches away from everyone (coarse timers), or give a team a private room and let them keep their stopwatches, on the condition that they only bring in papers whose owners signed a form saying "fine to bring this in". Cross-origin isolation is the private room; COOP locks the door against other windows, COEP is the signed-form rule for everything carried in.

## COOP & COEP headers {#b3-coop-coep}

**COOP** (Cross-Origin-Opener-Policy) and **COEP** (Cross-Origin-Embedder-Policy) are the two HTTP response headers that, together, make a document cross-origin isolated. COOP controls which windows can share a **browsing context group** with the page — the set of windows that can reach each other through `window.opener` and `window.open()` and therefore must live in one process. COEP controls which **subresources** the page is allowed to load: only those that opt in.

The minimal configuration, sent on the top-level HTML document, is:

```http title="Response headers for the HTML document"
Cross-Origin-Opener-Policy: same-origin
Cross-Origin-Embedder-Policy: require-corp
```

The page must also be a **secure context** (served over HTTPS, or from `localhost`).

### Cross-Origin-Opener-Policy

A page opened with `window.open()` normally keeps a link to its opener through `window.opener`, and the opener keeps the returned `WindowProxy`. Linked windows must share a process, so a cross-origin popup could pull a sensitive page into a process it can attack. COOP breaks those links.

| Value | Effect |
|---|---|
| `unsafe-none` (default) | Normal behaviour; the page can share a group with cross-origin windows |
| `same-origin-allow-popups` | Keeps references to popups this page opens (if they do not set COOP themselves), but is cut off from cross-origin openers |
| `same-origin` | Only same-origin documents with the same COOP value share the group; cross-origin openers and popups lose their references |

With `same-origin`, if `https://app.example.com` opens `https://pay.example.net` in a popup, each side sees the other as gone: `window.opener` in the popup is `null`, and the opener's reference reports `closed === true`. Only `same-origin` qualifies for isolation, and that is the main cost of COOP: **OAuth and payment flows that pass results back through `window.opener`** stop working. Those flows need a redirect-based design, or the isolated part of the app moved to its own page.

COOP is useful even without isolation: `same-origin-allow-popups` or `same-origin` on a sensitive page protects it from cross-window attacks (an attacker opening it and probing `frames.length` or redirecting it).

### Cross-Origin-Embedder-Policy

COEP makes the page refuse to load any cross-origin resource that has not consented to being embedded.

| Value | Cross-origin subresource loads only if… |
|---|---|
| `unsafe-none` (default) | Always (normal web behaviour) |
| `require-corp` | It is loaded with CORS (`crossorigin` attribute or `fetch` in `cors` mode) and passes, **or** it sends a `Cross-Origin-Resource-Policy` header allowing this page |
| `credentialless` | No-CORS requests are sent **without cookies**, so whatever comes back cannot be user-specific and is allowed. CORS requests behave as usual |

`credentialless` (Chrome 96, Firefox 119) exists because `require-corp` is hard to deploy: every third-party image, font, analytics script and ad must add a header you do not control. With `credentialless`, a public CDN image loads without changes, because a request without cookies can only return public data — exactly what an attacker could fetch for themselves anyway.

Cross-origin iframes need consent too. Under `require-corp` an iframe's document must itself send COEP, and a `Cross-Origin-Resource-Policy` header if it is cross-origin. Chrome also supports `<iframe credentialless>` to load third-party iframes in a fresh, cookie-less context.

### Cross-Origin-Resource-Policy

**CORP** (Cross-Origin-Resource-Policy) is the header a *resource* sends to state who may embed it. It is how a CDN or API says "yes, you may load me" to a page using `require-corp`:

```http title="Response headers on an image served by a CDN"
Cross-Origin-Resource-Policy: cross-origin
```

| Value | Who may load it in no-CORS mode |
|---|---|
| `same-origin` | Only the same origin |
| `same-site` | Pages on the same site |
| `cross-origin` | Anyone |

CORP is also a defence on its own: sending `Cross-Origin-Resource-Policy: same-origin` on private API responses stops other sites pulling them into their process via `<img>` or `<script>`, regardless of COEP.

### Predicting the result

The rule for a top-level document is short enough to write as code. This Node program encodes it; in a browser you would simply read `crossOriginIsolated`.

```js title="isolation-check.js"
// Predicts whether a top-level document becomes cross-origin isolated from its headers.
function isolationReport(headers) {
  const coop = (headers['cross-origin-opener-policy'] ?? 'unsafe-none').trim();
  const coep = (headers['cross-origin-embedder-policy'] ?? 'unsafe-none').trim();
  const coopOk = coop === 'same-origin';
  const coepOk = coep === 'require-corp' || coep === 'credentialless';
  return { coop, coep, crossOriginIsolated: coopOk && coepOk };
}

console.log(isolationReport({}));
console.log(isolationReport({ 'cross-origin-opener-policy': 'same-origin' }));
console.log(isolationReport({
  'cross-origin-opener-policy': 'same-origin-allow-popups',
  'cross-origin-embedder-policy': 'require-corp',
}));
console.log(isolationReport({
  'cross-origin-opener-policy': 'same-origin',
  'cross-origin-embedder-policy': 'credentialless',
}));
```

```output
{
  coop: 'unsafe-none',
  coep: 'unsafe-none',
  crossOriginIsolated: false
}
{
  coop: 'same-origin',
  coep: 'unsafe-none',
  crossOriginIsolated: false
}
{
  coop: 'same-origin-allow-popups',
  coep: 'require-corp',
  crossOriginIsolated: false
}
{
  coop: 'same-origin',
  coep: 'credentialless',
  crossOriginIsolated: true
}
```

Only the last case qualifies: COOP must be exactly `same-origin`, and COEP must be one of the two enforcing values. The model leaves out two real conditions — the secure-context requirement, and that an iframe is isolated only if its top-level page is and it was allowed the `cross-origin-isolated` permission policy (granted to same-origin frames by default).

## How it works internally

```mermaid title="What the two headers guarantee"
flowchart TD
  P["Top-level page sends COOP same-origin"] --> G["New browsing context group: no cross-origin openers or popups"]
  P2["Page sends COEP require-corp or credentialless"] --> R["Every cross-origin subresource consented via CORS, CORP, or carries no credentials"]
  G --> I["Browser can give the group its own process"]
  R --> I
  I --> F["crossOriginIsolated = true: SharedArrayBuffer and precise timers enabled"]
```

When a navigation response carries COOP, the browser compares it with the current browsing context group's policy. If they do not match, it **swaps** to a new group, severing opener links, and can place the page in a fresh process. COEP then filters every subresource response as it arrives: under `require-corp`, a no-CORS cross-origin response without an acceptable CORP header is turned into a network error (DevTools reports it as blocked by COEP). Because everything left in the process either belongs to the page's origin or chose to be readable by it, a Spectre attack inside that process finds nothing it was not already allowed to see — and the browser can safely hand out a precise clock.

`SharedArrayBuffer` itself is a normal ES2017 object; isolation only decides whether the constructor is exposed. In environments without the Spectre threat model, such as Node.js, it is always available:

```js title="sab.js"
const sab = new SharedArrayBuffer(4);
const counter = new Int32Array(sab);
Atomics.add(counter, 0, 5);
console.log(Atomics.load(counter, 0), sab.byteLength);
```

```output
5 4
```

In a browser page without isolation, the same code fails with `ReferenceError: SharedArrayBuffer is not defined` (Chrome 92 and later on desktop; Firefox since version 79).

## Worked example: enabling isolation for a Wasm editor

A team ships a video editor that runs FFmpeg compiled to multithreaded WebAssembly. Users see "SharedArrayBuffer is not defined". The steps:

1. **Report first.** Send `Cross-Origin-Embedder-Policy-Report-Only: require-corp` and `Cross-Origin-Opener-Policy-Report-Only: same-origin` (both support a `report-to` endpoint). Nothing breaks; the console and reports list resources that would be blocked.
2. **Fix subresources.** Own-origin assets are fine. For the font CDN, add `crossorigin` to the `<link>` (it already sends CORS). For the image CDN that sends no headers, switch to `COEP: credentialless`, since those images are public.
3. **Fix popups.** The "Sign in with provider" popup relied on `window.opener.postMessage`. Move sign-in to a redirect flow, or keep sign-in on a non-isolated page and isolate only `/editor`.
4. **Enforce** the real headers on `/editor` and check in the console:

```js title="editor.js (browser-only, not run here)"
if (!self.crossOriginIsolated) {
  // Fall back to the single-threaded build instead of crashing.
  console.warn('Not cross-origin isolated; using single-threaded encoder');
}
```

Development servers need the same headers; Vite, for example, takes them under `server.headers` in its config.

## Trade-offs and alternatives

Isolation costs compatibility: popups lose openers, every third-party embed must consent, and some ad and analytics scripts will not. Most sites do not need it. Choose it when you need `SharedArrayBuffer` (threaded Wasm, `Atomics.wait` on shared memory) or precise memory measurement. If you only want protection, not features, send COOP (`same-origin-allow-popups`) and CORP on sensitive responses; that gets most of the defensive value with less breakage. Chrome is also developing **Document-Isolation-Policy**, which aims to isolate one document without the popup cost; treat it as experimental.

## Common mistakes

**Setting the headers on the JavaScript file or the API instead of the HTML document.** COOP and COEP are read from the document's own response. Fix: send them on the HTML (and on worker scripts, which need COEP too).

**Using `same-origin-allow-popups` and expecting isolation.** Only `same-origin` counts. Fix: check `crossOriginIsolated`, not the header.

**Testing over plain HTTP on a LAN IP.** Not a secure context, so isolation is never granted. Fix: use HTTPS or `localhost`.

**Confusing CORP with CORS.** CORP is a one-header "may embed" declaration and does not let scripts read the response; CORS lets scripts read it. Either satisfies `require-corp`.

## Interview perspective

**"Why is SharedArrayBuffer gated?"** It allows building a high-resolution timer, the key ingredient of Spectre timing attacks. It is re-enabled only when the process contains nothing the page could not already read. Interviewers like to hear the chain: Spectre → coarse timers → COOP + COEP → isolated process → features back.

**"What breaks when you add COOP: same-origin?"** Cross-origin popups and openers lose their references, which breaks `window.opener`-based OAuth and payment flows.

```quiz
Q: A page sends `Cross-Origin-Opener-Policy: same-origin` and `Cross-Origin-Embedder-Policy: require-corp` over HTTPS. A cross-origin `<img>` with no CORS and no `Cross-Origin-Resource-Policy` header fails to load. Why?
- [ ] COOP blocks all cross-origin images
- [x] `require-corp` refuses no-CORS cross-origin resources that have not opted in with CORP
- [ ] Images always need CORS on HTTPS pages
- [ ] The image counts as a popup
> COEP decides which subresources may load. Under `require-corp` the image needs either a passing CORS load (with `crossorigin`) or a CORP header. COOP only governs window relationships. Switching to `credentialless` would let it load without cookies.
```

```quiz
Q: Which header does a third-party CDN send so that its images load on a page using `COEP: require-corp`?
- [ ] `Cross-Origin-Opener-Policy: same-origin`
- [ ] `Access-Control-Allow-Credentials: true`
- [x] `Cross-Origin-Resource-Policy: cross-origin`
- [ ] `Cross-Origin-Embedder-Policy: credentialless`
> CORP is the resource's own declaration of who may embed it. COOP and COEP are set by the embedding page, not the resource, and `Allow-Credentials` only matters to CORS requests with credentials.
```

## Practice

1. Serve a page with each of the four header combinations from the worked check above and record `crossOriginIsolated` and `typeof SharedArrayBuffer` in the console.
2. List every third-party resource on a site you know and decide, for each, whether `require-corp` or `credentialless` would let it load.
3. Explain why `credentialless` is safe even though the resource never consented.

## Quick revision {#quick-revision}

- Spectre lets script read its own process memory; the same-origin policy cannot stop that.
- Cross-origin isolated = COOP `same-origin` + COEP `require-corp` or `credentialless` + secure context; check `self.crossOriginIsolated`.
- Unlocks `SharedArrayBuffer`, precise `performance.now()`, `measureUserAgentSpecificMemory()`.
- COOP: `unsafe-none`, `same-origin-allow-popups`, `same-origin`; cuts opener links, breaks opener-based OAuth.
- COEP `require-corp`: cross-origin subresources need CORS or CORP. `credentialless`: no-CORS requests go without cookies.
- CORP (`same-origin`, `same-site`, `cross-origin`) is sent by resources; also a standalone defence for private responses.
- Roll out with the `-Report-Only` variants first.

## Key takeaways {#key-takeaways}

- Cross-origin isolation exists because Spectre made shared process memory readable, so powerful timers were withdrawn.
- A page earns isolation by cutting cross-origin window links (COOP) and loading only consenting resources (COEP).
- Resources consent through CORS or the `Cross-Origin-Resource-Policy` header; `credentialless` avoids needing consent by stripping cookies.
- The main costs are broken popup flows and third-party embeds, so isolate only pages that need the features.
