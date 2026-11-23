---
summary: The navigator object describes the browser and device a page runs in, and is also the doorway to many capabilities — clipboard, service workers, geolocation, permissions. You will learn which navigator properties are trustworthy, how User-Agent Client Hints are replacing the user-agent string, how to use language and online status correctly, and the basics of the async Clipboard API.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what the navigator object exposes and why feature detection beats browser detection
  - Compare the user-agent string with User-Agent Client Hints and choose the right one for a task
  - Use navigator.language and navigator.languages to pick a locale and format data
  - Interpret navigator.onLine and the Network Information API without over-trusting them
  - Copy and paste text with navigator.clipboard while handling permissions and secure-context rules
---

## Introduction

The page cannot see the browser it runs in. It does not know whether the user is on a phone, which languages they read, whether the network just dropped, or whether it may write to the clipboard. **`navigator`** is the object the browser provides to answer those questions. Its name dates from Netscape Navigator, and the object has grown in two directions since.

First, it **describes the environment**: the user-agent string, preferred languages, online status, number of CPU cores, whether cookies are enabled. Second, it has become the **entry point for device and browser capabilities**: `navigator.clipboard`, `navigator.serviceWorker`, `navigator.geolocation`, `navigator.permissions`, `navigator.mediaDevices`, `navigator.share`, `navigator.sendBeacon`.

Two forces shape how you should use it. Browsers increasingly **reduce** what `navigator` reveals, because every detail helps trackers fingerprint users. And powerful capabilities are guarded by **secure contexts, permissions and user gestures**. Code that ignores either force breaks in the field.

## Before you start

- **The BOM** — where `navigator` fits next to `window` and `location`. See [[b3-bom]].
- **Promises and async/await** — clipboard and client-hint methods return promises. See [[b1-async-await]].
- **Secure contexts** — HTTPS or localhost; read `window.isSecureContext` in [[b3-window-object]].

## The intuition

Think of `navigator` as the front desk of a hotel answering questions about a guest. Some answers are public and approximate ("speaks French and English", "arrived by car"). Others are private and handed over only if the guest agrees ("room number", "what is in their bag"). And the desk deliberately gives vague answers to anyone who seems to be compiling a dossier. That is navigator: a mix of approximate facts, permission-gated capabilities and privacy-motivated vagueness.

## A tour of navigator

| Property or method | What it gives you | Notes |
|---|---|---|
| `userAgent` | Browser identification string | Being reduced; see below |
| `userAgentData` | Structured client hints | Chromium only, secure contexts |
| `language`, `languages` | Preferred UI and content languages | Ordered by preference |
| `onLine` | Whether the device has a network connection | `false` is reliable; `true` is not |
| `connection` | Network quality estimates | Chromium only |
| `hardwareConcurrency` | Logical CPU cores | Useful for sizing worker pools |
| `deviceMemory` | Approximate RAM in GB (rounded) | Chromium only |
| `maxTouchPoints` | Simultaneous touches supported | `0` on most desktops |
| `cookieEnabled` | Whether cookies can be set | — |
| `webdriver` | `true` when automated (Selenium, Playwright) | — |
| `clipboard` | Async Clipboard API | Secure contexts |
| `serviceWorker`, `geolocation`, `permissions`, `mediaDevices`, `storage`, `locks` | Capability APIs | Each has its own lesson |
| `sendBeacon(url, data)` | Fire-and-forget POST that survives page unload | For analytics |
| `share(data)` | Native share sheet | Needs a user gesture |

Some legacy properties still exist only for compatibility and return fixed values in every browser: `appName` is `"Netscape"`, `appCodeName` is `"Mozilla"`, `product` is `"Gecko"`. `platform` is deprecated in favour of client hints.

### Feature detection first

The most important rule about `navigator` is what *not* to do with it: do not detect the browser to decide whether a feature works. Ask for the feature directly.

```js title="feature-detect.js"
async function copyText(text) {
  if (navigator.clipboard?.writeText) {
    await navigator.clipboard.writeText(text);
    return 'copied with the Clipboard API';
  }
  return 'Clipboard API unavailable: show the text for manual copying';
}

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/sw.js');
}
```

Browser detection guesses; feature detection checks. A browser that gains a feature, or a new browser you have never heard of, works automatically with the second approach.

### sendBeacon for analytics

When a page is closing, an ordinary `fetch` may be cancelled. `navigator.sendBeacon` queues a small POST that the browser delivers even after the page is gone. Send it from `visibilitychange` (when the page becomes hidden) or `pagehide`, not `unload`, which is unreliable on mobile and breaks the back/forward cache ([[b3-beforeunload-unload]]):

```js title="beacon.js"
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') {
    const payload = JSON.stringify({ event: 'session_end', at: Date.now() });
    navigator.sendBeacon('/analytics', payload);
  }
});
```

## userAgent & Client Hints {#b3-navigator-user-agent}

The **user-agent string** is a line of text in which the browser describes itself. It is sent to servers in the `User-Agent` request header and exposed to scripts as `navigator.userAgent`. **User-Agent Client Hints** are its structured replacement: instead of one long string sent everywhere, the browser sends a few low-detail fields by default and reveals more only when a site asks.

### Why the user-agent string is a mess

A current Chrome on Windows reports something like this:

```text
Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36
```

Almost every token is misleading. Every browser starts with `Mozilla/5.0` because 1990s servers sent better pages to Mozilla. Chrome mentions `AppleWebKit`, `KHTML`, `Gecko` and `Safari` because sites once sniffed for those. Microsoft Edge (Chromium-based) adds `Edg/131…` at the end — so a naive `includes('Chrome')` check also matches Edge, Opera and Samsung Internet. Decades of sniffing forced each browser to imitate the others.

Notice also `10.0` and `131.0.0.0`. Since 2022–2023 Chromium has shipped **user-agent reduction**: the minor version is always `0.0.0`, the Windows version is frozen at `10.0` even on Windows 11, and on Android the device model is replaced with `K`. Firefox and Safari freeze parts of their strings too. The reason is privacy: a detailed string makes each user more identifiable.

### User-Agent Client Hints

Client hints split the information into **low-entropy** values (which reveal little) and **high-entropy** values (which reveal more and must be requested).

On the HTTP side, Chromium sends three low-entropy headers on every HTTPS request:

```http
Sec-CH-UA: "Chromium";v="131", "Google Chrome";v="131", "Not_A Brand";v="24"
Sec-CH-UA-Mobile: ?0
Sec-CH-UA-Platform: "Windows"
```

A server that needs more sends an `Accept-CH` response header, for example `Accept-CH: Sec-CH-UA-Platform-Version, Sec-CH-UA-Model`, and the browser includes those headers on later requests to that origin.

In JavaScript, the same data is on `navigator.userAgentData`:

```js title="client-hints.js"
if (navigator.userAgentData) {
  const { brands, mobile, platform } = navigator.userAgentData;
  console.log(brands.map((b) => `${b.brand} ${b.version}`), mobile, platform);

  // High-entropy values are async: the browser may decide what to reveal.
  const details = await navigator.userAgentData.getHighEntropyValues([
    'platformVersion',
    'model',
    'fullVersionList',
  ]);
  console.log(details.platformVersion, details.model);
} else {
  console.log('No client hints: Firefox, Safari, or an insecure context');
}
```

The brand list contains a deliberately fake entry such as `"Not_A Brand"`. This is **GREASE** (Generate Random Extensions And Sustain Extensibility): random-looking brands that change between versions so servers cannot hard-code an exact list, which is how the old string got ossified.

Client hints are **Chromium-only** (Chrome, Edge, Opera, Samsung Internet) and require a secure context. Firefox and Safari have not implemented them, so any code that uses them needs a fallback.

### When reading the user agent is legitimate

Use feature detection for features, and CSS media queries (`(pointer: coarse)`, `(hover: none)`) for input type and layout. What remains for user-agent data is narrow: analytics about which browsers visit, working around a specific known browser bug that cannot be feature-detected, and choosing a download for an operating system. Even then, treat the result as a hint, because users and extensions can change the string freely.

## language & languages {#b3-navigator-language}

**`navigator.languages`** is the user's ordered list of preferred languages, as **BCP 47** language tags such as `"en-GB"` or `"fr"`. **`navigator.language`** is the first entry of that list — the most preferred one. They come from the browser's language settings (which default to the operating system's), and they are the same preferences the browser sends to servers in the `Accept-Language` header.

```js title="read-languages.js"
console.log(navigator.language);
console.log(navigator.languages);
```

In a browser configured for British English with French as a second choice this prints `en-GB` and `[ 'en-GB', 'en', 'fr' ]` (browser behaviour, not run here). When the user changes the setting, `window` fires a `languagechange` event.

### What language does not tell you

A language is not a location, a time zone or a currency. Someone reading `en-US` may live in Germany, and an `en-IN` user expects lakh grouping in numbers. For the time zone use `Intl.DateTimeFormat().resolvedOptions().timeZone`; for location you need the Geolocation API or server-side IP lookup, both with consent and accuracy caveats. Also, privacy-focused configurations (Firefox's fingerprinting resistance, Tor Browser) may report `en-US` regardless of the real setting.

### Picking a locale your app supports

Your app supports a fixed list of translations. Walk the user's preferences in order, fall back from a regional tag to its base language, and only then use a default:

```js title="pick-locale.js"
// Pick the best supported locale from the user's ordered preferences
// (in a page you would pass navigator.languages).
function pickLocale(preferred, supported, fallback) {
  for (const tag of preferred) {
    if (supported.includes(tag)) return tag;
    // 'fr-CA' can fall back to plain 'fr'.
    const base = new Intl.Locale(tag).language;
    if (supported.includes(base)) return base;
  }
  return fallback;
}

const supported = ['en', 'fr', 'de-DE'];
console.log(pickLocale(['fr-CA', 'en-US'], supported, 'en'));
console.log(pickLocale(['de-AT', 'de-DE'], supported, 'en'));
console.log(pickLocale(['ja-JP'], supported, 'en'));

for (const locale of ['en-US', 'de-DE', 'en-IN']) {
  console.log(locale, new Intl.NumberFormat(locale).format(1234567.891));
}
```

```output
fr
de-DE
en
en-US 1,234,567.891
de-DE 1.234.567,891
en-IN 12,34,567.891
```

Trace the three calls. `fr-CA` is not supported, but its base language `fr` is, so the first returns `fr` before ever looking at `en-US` — respecting the user's order matters more than finding an exact match. `de-AT` and its base `de` are both unsupported, so the loop moves on and finds `de-DE` exactly. Nothing matches `ja-JP`, so the fallback wins. The last loop shows why you pass a locale to `Intl` instead of formatting by hand: grouping and decimal separators differ by locale.

In production, use the detected locale as a **default** and let users override it, storing their choice. Server-rendered apps usually negotiate from `Accept-Language` on the first request so the HTML arrives in the right language.

## onLine & Connection Info {#b3-navigator-online}

**`navigator.onLine`** is a boolean that says whether the browser believes it has a network connection, and `window` fires `online` and `offline` events when it changes. The **Network Information API**, `navigator.connection`, adds estimates of connection quality. Both are useful for user experience, and both are easy to over-trust.

### What onLine really means

The two values are not equally reliable:

- **`false` is trustworthy.** The device has no network interface up — airplane mode, cable unplugged, no Wi-Fi.
- **`true` means only "a network interface is up".** The device might be on a Wi-Fi network with no internet, behind a captive portal at a hotel, or able to reach the router but not your server.

So use `onLine` to react quickly to obvious disconnection, and confirm actual reachability with a real request.

```js title="online-status.js"
function showStatus() {
  const banner = document.querySelector('#offline-banner');
  banner.hidden = navigator.onLine;
}

window.addEventListener('online', async () => {
  showStatus();
  // "online" is a hint; check that our server is really reachable.
  try {
    const res = await fetch('/api/health', { cache: 'no-store' });
    if (res.ok) await flushQueuedChanges();
  } catch {
    // Still unreachable: keep the queue and wait for the next event.
  }
});
window.addEventListener('offline', showStatus);
showStatus();
```

This shape is the core of an offline-capable app: show a banner when offline, queue the user's changes locally (IndexedDB), and replay them once a request succeeds. Service workers ([[b3-sw-lifecycle]]) let the queued work survive the tab closing.

### Network Information API

`navigator.connection` describes the connection quality, not just its presence:

| Property | Meaning |
|---|---|
| `effectiveType` | `'slow-2g'`, `'2g'`, `'3g'` or `'4g'` — a bucket based on measured latency and throughput, not the radio technology |
| `downlink` | Estimated bandwidth in megabits per second, rounded and capped |
| `rtt` | Estimated round-trip time in milliseconds, rounded |
| `saveData` | `true` when the user enabled a data-saver mode |

It fires a `change` event when the estimate changes. A typical use is adaptive loading: skip autoplaying video or load lower-resolution images when `saveData` is `true` or `effectiveType` is `'2g'`. The same preference reaches servers as the `Save-Data: on` request header.

The catch: the Network Information API is **Chromium-only**. Firefox and Safari do not implement it, so `navigator.connection` is `undefined` there. Treat it as progressive enhancement — default to sensible behaviour and only *reduce* work when the API says the connection is poor. The values are also coarse by design, again for privacy, so they are not a substitute for measuring your own request timings.

## clipboard (Overview) {#b3-navigator-clipboard}

**`navigator.clipboard`** is the entry point to the **async Clipboard API**: promise-based methods that write to and read from the system clipboard. It replaced `document.execCommand('copy')`, a synchronous, now-deprecated method that only worked with a selected element on the page.

The four methods are:

| Method | Does |
|---|---|
| `writeText(string)` | Puts plain text on the clipboard |
| `readText()` | Reads plain text |
| `write([new ClipboardItem({...})])` | Writes rich data such as `text/html` or `image/png` |
| `read()` | Reads rich data as `ClipboardItem` objects |

The API exists only in **secure contexts** (HTTPS or localhost) — on plain HTTP `navigator.clipboard` is `undefined`.

### A copy button

```js title="copy-button.js"
const button = document.querySelector('#copy');
const codeBlock = document.querySelector('#snippet');

button.addEventListener('click', async () => {
  try {
    await navigator.clipboard.writeText(codeBlock.textContent);
    button.textContent = 'Copied';
  } catch (err) {
    // NotAllowedError: no user gesture, page not focused, or permission denied.
    button.textContent = 'Copy failed: select the text manually';
    console.error(err.name);
  }
});
```

Calling `writeText` inside a click handler is what makes it work everywhere. Firefox and Safari require **transient user activation** (a recent click or key press) for clipboard writes. Chromium allows writes from a focused, visible page without a gesture, but rejects them with `NotAllowedError` if the document does not have focus — for example when DevTools has focus while you test.

### Reading is more guarded

Reading the clipboard can expose passwords and private messages the user copied elsewhere, so `readText()` and `read()` are protected more heavily. Chromium asks for the `clipboard-read` permission the first time. Safari and Firefox (from version 125) instead show a small "Paste" button near the cursor that the user must click, and require a user gesture. Expect reads to fail and design for it: a paste handler on an input, using the `paste` event, needs no permission at all.

```js title="paste-event.js"
document.querySelector('#target').addEventListener('paste', (event) => {
  // Data the user chose to paste; no permission prompt needed.
  const text = event.clipboardData.getData('text/plain');
  console.log('pasted', text.length, 'characters');
});
```

The clipboard has more depth — rich `ClipboardItem` types, permission queries with `navigator.permissions.query({ name: 'clipboard-read' })`, and the `copy`/`cut`/`paste` events. Those are covered in [[b3-clipboard-api]], [[b3-clipboard-read-write]] and [[b3-clipboard-permissions]].

## In real systems

- **Analytics** reads `userAgentData` or parses the user agent server-side, and sends events with `sendBeacon`.
- **Internationalised apps** use `navigator.languages` (client) or `Accept-Language` (server) for the default locale, with a user override.
- **Offline-first apps** (document editors, field-service tools) combine `online`/`offline` events with a request queue and a health check.
- **Developer documentation sites** put a copy button on every code block using `clipboard.writeText`.
- **Media sites** use `connection.saveData` to avoid autoplay on metered connections.

## Trade-offs and alternatives

`navigator` data is approximate by design, and the trend is towards less of it. That is a cost for analytics and a benefit for users. The alternatives are mostly better tools for the same job: CSS media queries for device capabilities, `Intl` for locale-aware formatting, real network requests for reachability, and the Permissions API for knowing whether a capability will prompt. The capability APIs on `navigator` (clipboard, geolocation, share) have no real alternative, but each is gated, so every call needs an error path.

## Common mistakes

- **Browser sniffing for features** — `userAgent.includes('Chrome')` also matches Edge and Opera, and breaks with reduction. Feature-detect.
- **Trusting `onLine === true`** to mean the server is reachable.
- **Assuming `navigator.connection` or `userAgentData` exists** — both are Chromium-only.
- **Treating `navigator.language` as the user's country or time zone.**
- **Calling `clipboard.writeText` outside a user gesture** or from an insecure page, then not catching `NotAllowedError`.
- **Sending analytics in `unload`** instead of `sendBeacon` on `visibilitychange`.

## Interview perspective

**"Why is user-agent sniffing discouraged?"** The string is historically misleading, user-controllable, and now frozen in places for privacy; feature detection answers the real question directly. Mentioning client hints and their Chromium-only support is a strong signal.

**"How would you detect that a user went offline?"** `offline` event and `navigator.onLine === false` for the fast path, but confirm recovery with a real request, because `onLine === true` does not guarantee internet access.

**Follow-up: "Why does `clipboard.writeText` fail in some browsers?"** Insecure context, no transient user activation (Firefox, Safari), or the document is not focused; always catch the rejection.

```quiz
Q: `navigator.onLine` is `true`. What can you safely conclude?
- [ ] Your API server is reachable
- [ ] The user has an internet connection
- [x] The device has some network connection up, which may or may not reach the internet
- [ ] The connection is at least 3G quality
> `true` only means a network interface is active. Captive portals, LAN-only Wi-Fi or a down server all leave it `true`. Only `false` is a reliable signal; confirm reachability with a request.

Q: Why does Chrome's `Sec-CH-UA` header include a brand like `"Not_A Brand"`?
- [ ] It is a bug that was never fixed
- [x] It is GREASE: a deliberately varying fake brand that stops servers hard-coding exact brand lists
- [ ] It marks requests from bots
- [ ] It is required by HTTP/2
> Exact-match parsing is what ossified the old user-agent string. Including changing fake brands forces servers to search the list properly, so new browsers are not locked out.

Q: A user prefers `['pt-BR', 'en']` and your app supports `['pt', 'en-US']`. Using the fallback algorithm from this lesson, which locale is chosen?
- [x] `pt`
- [ ] `en-US`
- [ ] `pt-BR`
- [ ] The default fallback
> `pt-BR` is not supported, but its base language `pt` is, and the user's first preference wins before `en` is considered. `en` would not match `en-US` anyway, because the algorithm only falls back from region to base, not the other way.

Q: Which of these needs no clipboard permission in any browser?
- [ ] `navigator.clipboard.readText()` on page load
- [x] Reading `event.clipboardData` inside a `paste` event the user triggered
- [ ] `navigator.clipboard.read()` in a timer
- [ ] `navigator.clipboard.writeText()` on an HTTP page
> A `paste` event carries only the data the user chose to paste, so no prompt is needed. Programmatic reads are permission- or gesture-gated, and on HTTP the API does not exist at all.
```

## Practice

1. In two browsers, log `navigator.userAgent` and `navigator.userAgentData`. List every token in the user-agent string that does not describe the real browser.
2. Build a language switcher that defaults with `pickLocale(navigator.languages, ...)` and remembers the user's override in `localStorage`.
3. Write an offline banner that also polls `/api/health` with exponential back-off after the `online` event.
4. Add copy buttons to every `<pre>` on a page, with a fallback message when `writeText` rejects.

## Quick revision {#quick-revision}

- `navigator` = facts about browser/device + entry point to capability APIs.
- Feature-detect (`'clipboard' in navigator`), do not browser-sniff.
- `userAgent`: legacy string, `Mozilla/5.0` for all; reduced in Chromium (frozen minor version, OS version, Android model).
- Client hints: `Sec-CH-UA`, `-Mobile`, `-Platform` by default; more via `Accept-CH`; JS `navigator.userAgentData.getHighEntropyValues()`; Chromium-only, secure contexts; GREASE brands.
- `languages` ordered BCP 47 tags; `language` = first; `languagechange` event; not a location or time zone.
- Match locales: exact, then base language, in the user's order; format with `Intl`.
- `onLine === false` reliable; `true` is not; `online`/`offline` events on `window`; confirm with a request.
- `connection`: `effectiveType`, `downlink`, `rtt`, `saveData`; Chromium-only; progressive enhancement.
- `clipboard`: `writeText`, `readText`, `write`, `read`; secure contexts; writes need a gesture in Firefox/Safari and focus everywhere; reads are permission/gesture-gated; `paste` event needs nothing.
- `sendBeacon` on `visibilitychange` for analytics.

## Key takeaways {#key-takeaways}

- `navigator` answers "where am I running?" approximately and opens gated device capabilities.
- Prefer feature detection and media queries to user-agent parsing; client hints are the structured, Chromium-only successor.
- Use `navigator.languages` as a default, not a decision, and format with `Intl`.
- `onLine` detects obvious disconnection only; real reachability needs a real request.
- Clipboard calls belong in user-gesture handlers on secure pages, with an error path every time.
