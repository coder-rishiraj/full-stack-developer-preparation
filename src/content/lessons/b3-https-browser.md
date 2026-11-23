---
summary: HTTPS is HTTP carried inside a TLS connection, and it is what lets a browser promise the user that a page really came from the site in the address bar and was not read or changed on the way. You will learn what TLS protects, how certificates and the chain of trust prove a server's identity, how browsers handle insecure resources on secure pages, and the platform features that only work on HTTPS.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the three guarantees TLS gives HTTP — confidentiality, integrity and server authentication — and what it does not protect
  - Trace how a browser validates a certificate chain up to a trusted root, and list the checks that make validation fail
  - Distinguish upgradable and blockable mixed content and predict what a modern browser does with each
  - Fix a site that has mixed content using HTTPS URLs, upgrade-insecure-requests and HSTS
  - Identify browser features restricted to secure contexts and why
---

## Introduction

Your laptop on café Wi-Fi does not talk to `bank.example` directly. Its packets pass through the café's router, the café's internet provider, several backbone networks and probably a CDN before reaching the bank. With plain HTTP, every one of those machines can read the request — including the `Cookie` header that identifies your session — and can change the response, inserting ads, scripts or a fake login form. Nothing in HTTP itself would tell the browser anything had happened.

**HTTPS** solves this. It is ordinary HTTP — the same methods, headers and status codes — sent inside a **TLS** (Transport Layer Security) connection. TLS gives three guarantees:

- **Confidentiality** — the content is encrypted, so observers on the path see only ciphertext.
- **Integrity** — any change to the data in transit is detected and the connection is aborted.
- **Authentication** — the browser verifies that the server holds a valid **certificate** for the host name in the URL, so it is talking to the real `bank.example` and not an impostor.

Encryption without authentication would be nearly useless: an attacker in the middle could simply set up an encrypted connection to you *and* another to the bank and relay everything. The certificate is what stops that, which is why most of this lesson is about trust.

HTTPS is no longer optional. Browsers label HTTP pages "Not secure", search engines rank HTTPS higher, HTTP/2 and HTTP/3 are HTTPS-only in browsers ([[b3-http-versions]]), and a growing list of web APIs — service workers, geolocation, the clipboard, Web Crypto's `subtle` interface — refuse to run outside a secure context. Since free automated certificates arrived with Let's Encrypt in 2015–2016, the share of page loads over HTTPS has passed 90% in Chrome.

## Before you start

- **HTTP message structure and headers** — what HTTPS protects. See [[b3-browser-http]] and [[b3-http-headers]].
- **The TCP and TLS handshake** sequence in detail. See [[b3-tcp-tls-handshake]].
- **Origins** — HTTPS and HTTP versions of the same host are different origins. See [[b3-origin-definition]].

## The intuition

Think of sending a letter through a postal system run by strangers. Encryption is a locked box: carriers cannot read the letter. Integrity is a tamper-evident seal: if someone forces the box, the recipient knows. Authentication is the hard part — how do you know the box you are locking was given to you by your bank and not by a carrier pretending to be the bank? You need someone you already trust to vouch for it. In TLS that someone is a **certificate authority**, and your browser comes with a list of the ones it trusts.

The analogy stops in one important place: a padlock icon proves you are connected to the site in the address bar, not that the site is honest. `paypa1-login.example` can have a perfectly valid certificate. HTTPS authenticates *names*, not intentions.

## What TLS protects and what it does not

Inside a TLS connection, everything at the HTTP layer is encrypted: the method, the path and query string, all headers including cookies and `Authorization`, and the body. An observer on the network can still see:

- the **IP addresses** of client and server, and the timing and sizes of traffic;
- the **host name**, through DNS lookups (unless DNS over HTTPS is used) and through the **Server Name Indication** (SNI) field the browser sends in the TLS handshake so a server hosting many sites knows which certificate to present. Encrypted Client Hello (ECH), now supported by Chrome and Firefox with participating servers, closes the SNI leak.

TLS also protects only the **transport**. It does nothing about cross-site scripting, a compromised server, malware on the user's device or a phishing site with its own valid certificate.

The handshake that sets up a TLS connection is covered step by step in [[b3-tcp-tls-handshake]]. In outline for TLS 1.3 (the version browsers prefer; TLS 1.0 and 1.1 were removed from browsers in 2020): the browser and server exchange key shares and agree on a fresh symmetric key using ephemeral Diffie–Hellman, the server sends its certificate chain and proves it holds the matching private key by signing the handshake, and from then on all data is encrypted with the shared key. Because the key is ephemeral, recorded traffic cannot be decrypted later even if the server's private key leaks — **forward secrecy**.

## TLS Certificates & Trust {#b3-tls-certificates}

A **TLS certificate** is a signed document that binds a **public key** to one or more **domain names**. When a server presents a certificate for `shop.example`, it is saying "this public key belongs to `shop.example`, and here is a signature from someone you trust confirming it." The browser decides whether to believe that by checking the signature chain back to an authority it already trusts.

### What is inside a certificate

Certificates use the X.509 format. The fields that matter for the web:

| Field | Meaning |
|---|---|
| Subject Alternative Name (SAN) | The host names the certificate is valid for, such as `shop.example`, `www.shop.example`, `*.shop.example` |
| Public key | The key the server proves it controls during the handshake |
| Issuer | Which certificate authority signed it |
| Validity period | `Not Before` and `Not After` dates |
| Signature | The issuer's signature over all of the above |
| Extensions | Key usage, revocation-check URLs, embedded Certificate Transparency proofs |

Browsers match host names only against the SAN list; the old Common Name field is ignored. A **wildcard** such as `*.shop.example` covers exactly one label — `api.shop.example` but not `shop.example` itself and not `a.b.shop.example`.

### The chain of trust

A browser cannot know every website's key in advance. Instead it trusts a small set of **root certificate authorities** (CAs) whose certificates ship in the operating system or browser **root store** — roughly 150 roots. Roots are kept offline for safety, so they sign **intermediate** CA certificates, and intermediates sign the server's **leaf** certificate.

```mermaid title="Certificate chain validation"
flowchart LR
  L["Leaf: shop.example (signed by Intermediate)"] --> I["Intermediate CA (signed by Root)"]
  I --> R["Root CA (self-signed, in the browser's root store)"]
```

During the handshake the server sends its leaf and the intermediates. The browser **builds a path** from the leaf to a root it trusts and checks each link:

1. Each certificate's signature verifies against its issuer's public key.
2. Every certificate in the chain is within its validity period.
3. The leaf's SAN list contains the host name in the URL.
4. Intermediates are allowed to act as CAs, and the leaf is allowed to be used for TLS server authentication.
5. The leaf has valid **Certificate Transparency** proofs (Chrome and Safari require them).
6. Nothing in the chain is known to be revoked.

If any check fails, the browser shows a full-page interstitial — "Your connection is not private" in Chrome, with codes such as `NET::ERR_CERT_DATE_INVALID`, `NET::ERR_CERT_COMMON_NAME_INVALID` or `NET::ERR_CERT_AUTHORITY_INVALID`. A failed `fetch` to such a server rejects with a `TypeError`, and the page cannot see why — the details appear only in DevTools.

Finally, the handshake proves the server holds the **private key** matching the leaf's public key. A copied certificate is useless without that key, which is why private keys must never leave the server.

### Validation levels

CAs issue three kinds of certificate. **Domain Validated** (DV) certificates prove only control of the domain — by serving a file at a well-known URL or creating a DNS record. **Organisation Validated** (OV) and **Extended Validation** (EV) certificates add checks on the legal organisation. Browsers stopped displaying EV specially around 2019, because users did not notice the difference, so for browser security DV is equivalent. Most of the web uses free DV certificates from Let's Encrypt and similar CAs, issued and renewed automatically with the **ACME** protocol.

### Lifetimes, revocation and transparency

Publicly trusted certificates are limited to 398 days of validity, and the CA/Browser Forum has voted to reduce that in stages to 47 days by 2029; Let's Encrypt certificates last 90 days. Short lifetimes limit the damage of a stolen key and force automation, which in turn prevents the classic outage of a certificate that silently expired.

**Revocation** — declaring a certificate invalid before its expiry — has never worked well on the web. Checking a CA's revocation server on every connection was slow and leaked browsing history, and browsers ignored failures. Chrome and Firefox now push compressed revocation lists to browsers themselves (CRLSets, CRLite), and short lifetimes do much of the rest. Servers can also **staple** a fresh signed revocation status into the handshake (OCSP stapling), though Let's Encrypt ended its OCSP service in 2025 in favour of revocation lists.

**Certificate Transparency** (CT) requires CAs to record every certificate they issue in public, append-only logs. Anyone, including you, can search those logs for certificates issued for their domain (for example on crt.sh), which makes a mis-issued certificate for `shop.example` discoverable.

### Self-signed certificates and local development

A **self-signed** certificate is signed by its own key, with no CA. Browsers reject it because nothing vouches for it. For local development, tools such as `mkcert` create a private CA, install it in your machine's root store and issue certificates from it, so `https://myapp.test` is trusted on *your* machine only. Browsers also treat `http://localhost` as a secure context, so many features work locally without any certificate.

> [!WARNING] Corporate interception
> Some company networks install their own root CA on employee machines and decrypt HTTPS at a proxy. Certificate validation passes because the device was told to trust that root. It is a reminder that the root store is the foundation of trust: whoever can add a root can impersonate any site to that device.

## Mixed Content {#b3-mixed-content}

**Mixed content** is an insecure `http://` resource loaded by a page that was itself delivered over `https://`. The page is encrypted, but the resource is not, so an attacker on the network can read or replace that resource — and depending on what it is, take over the whole "secure" page.

Consider why this matters. If an HTTPS page loads `http://cdn.example/analytics.js`, an attacker on the café Wi-Fi can replace that script with their own. The script runs with full access to the HTTPS page: it can read the DOM, steal form input and make authenticated requests. The padlock would be a lie. That is why browsers treat mixed content strictly.

### Two categories

The Mixed Content specification divides resources by how much damage a tampered copy can do:

- **Upgradable** (historically "passive" or "optionally-blockable") content cannot change the rest of the page: images, audio and video. A replaced image can mislead the user, but it cannot run code.
- **Blockable** ("active") content can: scripts, stylesheets, iframes, `fetch` and `XMLHttpRequest`, WebSockets (`ws://`), web fonts, workers, `<object>`, and form submissions to `http://` targets.

Modern browsers **block all blockable mixed content** outright. For upgradable content, current Chrome and Firefox **automatically rewrite** the URL to `https://`; if the resource is not available over HTTPS, it simply fails to load. Plain-HTTP media is therefore effectively gone from secure pages in those browsers.

This program models those rules:

```js title="mixed-content.mjs"
// How a modern browser treats http:// subresources on an https:// page
// (current Chrome and Firefox behaviour, simplified).
const upgradable = new Set(['img', 'audio', 'video']);

function mixedContent(pageUrl, kind, resourceUrl) {
  const page = new URL(pageUrl);
  const res = new URL(resourceUrl, page);
  if (page.protocol !== 'https:' || res.protocol !== 'http:') return 'not mixed';
  if (upgradable.has(kind)) {
    res.protocol = 'https:';
    return `auto-upgraded to ${res.href}`;
  }
  return 'blocked';
}

const page = 'https://shop.example/checkout';
console.log(mixedContent(page, 'img', 'http://cdn.example/logo.png'));
console.log(mixedContent(page, 'script', 'http://cdn.example/analytics.js'));
console.log(mixedContent(page, 'fetch', 'http://api.example/cart'));
console.log(mixedContent(page, 'img', '//cdn.example/logo.png'));
```

```output
auto-upgraded to https://cdn.example/logo.png
blocked
blocked
not mixed
```

The last line shows that a **protocol-relative URL** (`//cdn.example/…`) resolves against the page's scheme, so on an HTTPS page it is already HTTPS. Relative URLs and protocol-relative URLs never cause mixed content. Writing `https://` explicitly is clearer still. Mixed content is about the **scheme** only — loading an `https://` resource from a different domain is not mixed.

In a real browser, a blocked script produces a console error such as "Mixed Content: The page at 'https://…' was loaded over HTTPS, but requested an insecure script 'http://…'. This request has been blocked". A blocked `fetch` rejects its promise with a `TypeError`, indistinguishable in code from a network failure.

### Fixing mixed content

1. **Use HTTPS URLs everywhere** — in templates, CMS content, CSS `url()` values and third-party snippets. Database content from before a site's HTTPS migration is the usual source of leftovers.
2. **`Content-Security-Policy: upgrade-insecure-requests`** tells the browser to rewrite every `http://` subresource URL on the page to `https://` before fetching, including blockable ones. It is a fast fix for large legacy sites, provided every resource really is available over HTTPS.
3. **Find what remains** with the DevTools console and Security panel, or with a report-only CSP (`Content-Security-Policy-Report-Only: default-src https:`) that reports violations without blocking ([[b3-csp-report-only]]).

### Related: insecure navigations and forms

Mixed content rules cover subresources. Two neighbours are worth knowing. A **form** on an HTTPS page whose `action` is `http://` triggers a warning in Chrome before submission, because the user's input would travel in cleartext. And **top-level navigation** to an `http://` link is allowed but leaves the secure context; browsers increasingly try HTTPS first for such links (Chrome's HTTPS-Upgrades, Firefox's HTTPS-First), falling back to HTTP only if HTTPS fails.

## HSTS: removing the first insecure request

Even a fully HTTPS site has a weak moment: when a user types `shop.example`, the browser first tries `http://shop.example`, and the server answers with a redirect to HTTPS. An attacker on the network can intercept that first cleartext request and keep the user on HTTP — an **SSL-stripping** attack.

**HTTP Strict Transport Security** (HSTS) closes the gap. The server sends, over HTTPS:

```http
Strict-Transport-Security: max-age=63072000; includeSubDomains; preload
```

For the next `max-age` seconds (here two years), the browser converts every `http://` URL for that host to `https://` **internally, before any request is sent**, and refuses to let the user click through certificate errors. `includeSubDomains` extends it to every subdomain. Because the very first visit is still unprotected, browsers ship a built-in **HSTS preload list**; sites can apply to be included, after which no request to them ever goes out over HTTP. HSTS is covered in detail in [[b3-hsts]].

> [!MISTAKE] Enabling `includeSubDomains` blindly
> If any subdomain — an old intranet tool, a printer page — cannot serve HTTPS, `includeSubDomains` makes it unreachable for every visitor for the whole `max-age`, and preload-list removal takes months. Roll HSTS out with a short `max-age`, verify every subdomain, then lengthen it.

## Secure contexts

A **secure context** is a page (or worker) delivered over HTTPS, or from a local origin such as `http://localhost` or `http://127.0.0.1`, whose ancestors are also secure. `window.isSecureContext` reports it. Powerful APIs are restricted to secure contexts because, on an insecure page, a network attacker could inject a script and use them as the site — and users grant permissions to *sites*.

Restricted APIs include service workers ([[b3-service-workers]]), `navigator.geolocation`, camera and microphone access, the asynchronous Clipboard API, Web Crypto's `crypto.subtle`, `crypto.randomUUID()`, Web Bluetooth and USB, push notifications and the Payment Request API. Cookies with the `Secure` attribute, and therefore cookies with `SameSite=None`, can only be set and sent over HTTPS too ([[b3-cookies-http]]).

## In real systems

Most production sites **terminate TLS** at a load balancer or CDN, which holds the certificate, decrypts requests and forwards them to application servers, often over a private network or a second TLS connection. That design centralises certificate management and makes HTTP/2 and HTTP/3 easy to enable, but it means the application sees plain HTTP. It must then trust the proxy's `X-Forwarded-Proto` (or the standard `Forwarded`) header to know the original request was HTTPS — for example, to mark cookies `Secure` and avoid redirect loops.

Certificate operations are automated: ACME clients such as certbot or the CDN's built-in issuance renew certificates weeks before expiry. Monitoring for expiry and for unexpected CT-log entries for your domains is standard practice.

## Common mistakes

**Assuming the padlock means the site is trustworthy.** It means the connection is private and the name matches the certificate, nothing more.

**Hard-coded `http://` URLs after migrating to HTTPS.** Scripts and API calls break silently as blocked mixed content. Search code and stored content, and use `upgrade-insecure-requests` as a safety net.

**Missing intermediate certificates.** A server that sends only its leaf may work in a desktop browser that cached or fetched the intermediate, and fail on mobile or in server-side clients. Always serve the full chain (leaf plus intermediates, not the root).

**Wildcards that do not match.** `*.shop.example` does not cover `shop.example` or `a.b.shop.example`. List every name in the SAN.

**Letting certificates expire.** Automate renewal and monitor it; short lifetimes make manual renewal untenable.

## Interview perspective

"What happens when you visit an HTTPS site?" expects the TLS handshake summary, then certificate validation: chain to a trusted root, signatures, validity dates, host name in the SAN, proof of private key possession. Strong candidates mention forward secrecy and that TLS 1.3 needs one round trip.

"How does a browser know it is talking to the real server?" — the chain of trust; follow-ups probe what happens if a CA is compromised (Certificate Transparency, distrust of the CA by browsers) and how corporate proxies decrypt traffic (custom root in the device's store).

"What is mixed content and how do you fix it?" — the upgradable/blockable split, why scripts are dangerous, and the fixes: HTTPS URLs, `upgrade-insecure-requests`, HSTS. A good follow-up answer distinguishes mixed content from cross-origin loading.

```quiz
Q: An HTTPS page at `https://shop.example` loads `<script src="http://cdn.example/widget.js">`. What does a modern browser do?
- [ ] Loads it and shows a warning icon in the address bar
- [ ] Rewrites it to HTTPS automatically, like images
- [x] Blocks the request and logs a mixed-content error
- [ ] Loads it because scripts from other domains are allowed
> Scripts are blockable mixed content: a tampered script could take over the whole page, so browsers refuse it. Automatic upgrading applies only to images, audio and video unless the page sends `upgrade-insecure-requests`. Being on another domain is irrelevant; the problem is the `http://` scheme.
```

```quiz
Q: A certificate's SAN list contains only `*.shop.example`. For which host is it valid?
- [ ] `shop.example`
- [x] `api.shop.example`
- [ ] `v2.api.shop.example`
- [ ] Any host ending in `shop.example`
> A wildcard matches exactly one label in the leftmost position, so `api.shop.example` matches. The bare `shop.example` has no label for the wildcard, and `v2.api.shop.example` has two. Certificates commonly list both `shop.example` and `*.shop.example` for this reason.
```

```quiz
Q: What does HSTS protect against that a server-side redirect from HTTP to HTTPS does not?
- [ ] Expired certificates
- [x] An attacker intercepting the initial cleartext HTTP request before the redirect
- [ ] Cross-site scripting
- [ ] Mixed content inside the HTTPS page
> With only a redirect, the first request still goes out over HTTP, where an attacker can answer instead of the server (SSL stripping). HSTS makes the browser rewrite the URL to HTTPS before sending anything. It actually makes certificate errors stricter rather than fixing them, and it does nothing for XSS. Mixed content is a different control (`upgrade-insecure-requests`).
```

## Practice

1. Click the padlock (or site-information icon) on three sites and view their certificates. Note the SAN list, issuer, intermediate and validity period. Which ones use 90-day certificates?
2. Search crt.sh for a domain you own or know and explain why the log might show certificates you did not expect.
3. Take an HTML page with five resources: an image, a script, a stylesheet, a `fetch` to an API and a video, all with `http://` URLs. Predict what happens to each when the page is served over HTTPS, then with `upgrade-insecure-requests` added.
4. Write the `Strict-Transport-Security` header you would deploy on day one and on day thirty of an HSTS rollout, and explain the difference.

## Quick revision {#quick-revision}

- HTTPS = HTTP inside TLS. TLS gives confidentiality, integrity and server authentication. It hides paths, headers, cookies and bodies; IPs, sizes, timing and (without ECH) the host name remain visible.
- TLS 1.3: one-round-trip handshake, ephemeral key exchange, forward secrecy. TLS 1.0/1.1 removed from browsers.
- Certificate = public key + host names (SAN) + issuer + validity + signature. Wildcards match one leftmost label.
- Trust chain: leaf → intermediate(s) → root in the browser/OS root store. Checks: signatures, dates, SAN match, CA permissions, CT proofs, revocation, private-key proof.
- DV certificates via ACME are the norm; EV gets no special UI. Max lifetime 398 days, shrinking to 47 by 2029; Let's Encrypt uses 90.
- Certificate Transparency makes all issued certificates publicly auditable.
- Mixed content: `http://` subresource on an `https://` page. Blockable (scripts, CSS, iframes, fetch, fonts, workers) is blocked; images/audio/video are auto-upgraded in current Chrome and Firefox.
- Fixes: HTTPS URLs, `upgrade-insecure-requests`, report-only CSP to find leftovers.
- HSTS makes the browser use HTTPS before sending anything; preload list covers first visits; roll out `includeSubDomains` carefully.
- Secure contexts (HTTPS or localhost) are required for service workers, geolocation, camera, clipboard, `crypto.subtle`, `Secure` cookies.

## Key takeaways {#key-takeaways}

- Encryption is only meaningful with authentication; certificates and the chain of trust are what prove the browser reached the right server.
- A padlock vouches for the connection and the name, not for the honesty of the site.
- One insecure script can compromise an entire HTTPS page, which is why browsers block active mixed content and upgrade passive content.
- HSTS and secure-context restrictions push the whole platform toward HTTPS-only, and most powerful web APIs now depend on it.
