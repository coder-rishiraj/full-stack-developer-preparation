---
summary: document.domain was the old way for pages on sibling subdomains to relax the same-origin policy and script each other. You will learn how it worked, why it weakened security, how browsers have disabled it, and how to replace it with postMessage.
difficulty: intermediate
minutes: 25
objectives:
  - Explain how setting document.domain made two subdomain pages same-origin for DOM access
  - Predict which values the document.domain setter accepts and which throw SecurityError
  - Explain why the setter became a no-op in Chrome 115 and how Origin-Agent-Cluster affects it
  - Migrate code that relies on document.domain to postMessage
---

## Introduction

Before `postMessage` existed (it arrived around 2008–2009 in browsers), a site with a page on `www.example.com` and an iframe on `static.example.com` had a problem. The two are different origins, so the [[b3-same-origin|same-origin policy]] stopped the page from reading or calling into the iframe's document. Both belonged to one company, and they needed to cooperate.

The escape hatch was the **`document.domain`** property. Each page could set it to a shared parent domain:

```js title="Both pages (legacy, browser-only)"
document.domain = 'example.com';
```

After both did so, the browser treated them as same-origin for DOM access: the parent could read `iframe.contentDocument`, and each could call the other's functions.

It worked, but it weakened the origin model in ways that matter today, and browsers have been switching it off. Chrome made the setter do nothing by default in **Chrome 115 (2023)**. You meet `document.domain` now mainly in old code you are asked to migrate, and in interviews as an example of why the platform moved to explicit, consent-based channels.

## Before you start

- **Origins and the same-origin policy**, especially DOM access between frames. See [[b3-same-origin]] and its section [[b3-sop-dom-access]].
- **Same-site vs same-origin** — `document.domain` could only ever widen toward the registrable domain. See [[b3-same-site-vs-same-origin]].
- **`postMessage`**, the replacement. See [[b3-postmessage]].

## How it worked

### The getter

Reading `document.domain` returns the host of the document's origin, without the scheme or port. On `https://shop.example.com:8443/cart` it returns `"shop.example.com"`. For a document with an opaque origin, such as a sandboxed iframe, it returns the empty string.

### The setter

Assigning to `document.domain` asks the browser to record a **domain** on the document's origin. The HTML standard allows only values that cannot widen the page beyond what its owner controls:

1. The new value must equal the current host or be a parent of it, matched on whole labels (`example.com` is a parent of `shop.example.com`; `ample.com` is not).
2. It must not be a public suffix such as `com` or `co.uk`, which would let any `.com` site join.
3. If the host is an IP address, only the same value is allowed.

Anything else throws a `SecurityError` `DOMException`. The checks can be modelled in a few lines; this Node program uses a three-entry stand-in for the Public Suffix List:

```js title="document-domain-rules.js"
// Models the checks the HTML standard runs when script sets document.domain.
const PUBLIC_SUFFIXES = new Set(['com', 'co.uk', 'github.io']);

function trySetDomain(currentHost, requested) {
  const value = requested.toLowerCase();
  if (PUBLIC_SUFFIXES.has(value)) return `${requested}: SecurityError (public suffix)`;
  const isSuffix = currentHost === value || currentHost.endsWith('.' + value);
  if (!isSuffix) return `${requested}: SecurityError (not a suffix of ${currentHost})`;
  return `${requested}: ok`;
}

const host = 'shop.example.com';
for (const v of ['example.com', 'shop.example.com', 'com', 'other.com', 'ample.com']) {
  console.log(trySetDomain(host, v));
}
```

```output
example.com: ok
shop.example.com: ok
com: SecurityError (public suffix)
other.com: SecurityError (not a suffix of shop.example.com)
ample.com: SecurityError (not a suffix of shop.example.com)
```

The `ample.com` row shows why matching is by label: a plain string `endsWith('ample.com')` would accept it. The model leaves out the IP-address rule and the sandbox case (setting the property in a sandboxed iframe also throws).

### The comparison

Normally two documents are compared by scheme, host and port. Once a domain has been set, the browser uses a different comparison, **same origin-domain**: if *both* origins have a domain set, they match when the schemes and the set domains are equal — **the port is ignored**. If only one has set it, they do not match. That is why both pages had to assign, and why a page that wanted to stay compatible wrote `document.domain = document.domain`: the assignment does not change the value, but it switches the origin into "domain set" mode.

```mermaid title="Two subdomains opting in with document.domain"
sequenceDiagram
  participant P as "Page www.example.com"
  participant F as "Iframe static.example.com"
  P->>P: "document.domain = 'example.com'"
  F->>F: "document.domain = 'example.com'"
  P->>F: "iframe.contentDocument.title (allowed: same origin-domain)"
```

The relaxation applied only to DOM access between windows. It never changed network rules (a `fetch` from `www` to `static` still needed CORS) or storage (each origin kept its own `localStorage`).

## Why it was deprecated

**It widens trust to every sibling.** Setting `example.com` on `www` lets *any* page on any subdomain that also sets `example.com` script it — including `old-blog.example.com` running unpatched software, or `user-content.example.com`. One compromised subdomain compromises the rest.

**It ignores the port.** Two services on different ports, possibly run by different teams, become mutually scriptable.

**It forces the browser to keep same-site pages together.** Because any same-site pages *might* later set `document.domain` and need synchronous access to each other's objects, browsers had to put them in the same **agent cluster** (the unit that shares one event loop and memory, and so one process). That blocked isolating origins from each other at the process level, which matters after Spectre (see [[b3-cross-origin-isolation]]).

### How browsers turned it off

The **`Origin-Agent-Cluster`** response header lets a page ask for an origin-keyed agent cluster. In such a cluster, the `document.domain` setter silently does nothing. Chrome 115 made **origin-keyed agent clusters the default**, so the setter is a no-op unless the page sends:

```http title="Opting back in (temporary, Chrome)"
Origin-Agent-Cluster: ?0
```

Cross-origin isolated pages are always origin-keyed, so the setter is a no-op there too. A `document-domain` Permissions Policy also exists for disabling it, though browser support for it varies. Other browsers have not all made the same default change, so check current release notes if old code must keep working in a specific browser. The getter still works everywhere.

## Migrating to postMessage

The replacement is message passing. Instead of reaching into the other document, each side sends messages and checks who they came from.

Legacy code:

```js title="parent.js (legacy, browser-only)"
document.domain = 'example.com';
const frameDoc = document.getElementById('editor').contentDocument;
frameDoc.getElementById('title').textContent = 'Draft 3';
```

Replacement, parent on `https://www.example.com`:

```js title="parent.js (browser-only, not run here)"
const frame = document.getElementById('editor');
frame.contentWindow.postMessage(
  { type: 'set-title', value: 'Draft 3' },
  'https://static.example.com', // deliver only to this origin
);
```

Iframe on `https://static.example.com`:

```js title="editor.js (browser-only, not run here)"
window.addEventListener('message', (event) => {
  if (event.origin !== 'https://www.example.com') return; // exact match only
  if (event.data?.type === 'set-title') {
    document.getElementById('title').textContent = event.data.value;
  }
});
```

The migration changes the design from "share everything" to a small, explicit protocol: the iframe exposes only the operations it chooses, the sender names the exact receiver, and the receiver verifies the exact sender. The cost is that calls become asynchronous; code that read a value synchronously from the other frame now sends a request message and waits for a reply (often wrapped in a promise, or using a `MessageChannel`). See [[b3-postmessage-origin-check]] for the checks that make this safe.

If the two pages only shared state, other options may be simpler: a cookie scoped with `Domain=example.com`, or moving both pages onto one origin behind a reverse proxy.

## Common mistakes

**Assuming the assignment still works.** In Chrome 115 and later it silently does nothing; the code then fails later with a `SecurityError` on `contentDocument`. Fix: migrate, or send `Origin-Agent-Cluster: ?0` only as a temporary measure.

**Setting it on one side only.** Both documents must set a domain, or they stay cross-origin.

**Thinking it relaxes CORS or storage.** It affects only DOM access between windows.

## Interview perspective

**"How did subdomains share DOM access before postMessage, and why is that bad?"** Both set `document.domain` to the parent; it widened trust to every subdomain, ignored ports and prevented origin-level process isolation. The modern answer is `postMessage` with exact origin checks.

```quiz
Q: `https://a.example.com` sets `document.domain = 'example.com'`. The iframe at `https://b.example.com` does not set it. In an old browser that still honours the setter, can the parent read the iframe's `contentDocument`?
- [ ] Yes, because they are same-site
- [ ] Yes, because the parent set the shared domain
- [x] No, both documents must set a domain for the relaxed comparison to match
- [ ] No, because `document.domain` only affects cookies
> The same origin-domain comparison matches only when both origins have a domain set and the values and schemes are equal. One side opting in is not enough. Same-site alone never grants DOM access.
```

```quiz
Q: What happens in Chrome 115+ when a page without special headers runs `document.domain = 'example.com'`?
- [ ] It throws `SecurityError`
- [x] Nothing: the setter is a no-op in an origin-keyed agent cluster
- [ ] It works as before
- [ ] It reloads the page
> Chrome made origin-keyed agent clusters the default, and there the setter silently does nothing. Pages can opt out temporarily with `Origin-Agent-Cluster: ?0`. Invalid values (such as a public suffix) still throw.
```

## Quick revision {#quick-revision}

- `document.domain` getter: the origin's host, no port; `""` for opaque origins.
- Setter accepts only the current host or a label-wise parent that is not a public suffix; otherwise `SecurityError`.
- Both pages must set it; then comparison is scheme + set domain, port ignored. Affects DOM access only.
- Deprecated: widens trust to all subdomains, ignores ports, blocks per-origin process isolation.
- Chrome 115+: setter is a no-op by default (origin-keyed agent clusters); `Origin-Agent-Cluster: ?0` opts back in. Also a no-op when cross-origin isolated.
- Replace with `postMessage` plus exact `event.origin` checks.

## Key takeaways {#key-takeaways}

- `document.domain` let sibling subdomains become same-origin for DOM access by both setting a shared parent domain.
- It traded security for convenience: every subdomain and port became trusted, and browsers could not isolate origins.
- Modern Chrome ignores the setter by default; treat any use as code to migrate.
- `postMessage` replaces it with an explicit, origin-checked protocol.
