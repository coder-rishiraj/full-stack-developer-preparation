---
summary: "`navigator.vibrate()` makes a phone's vibration motor buzz in a pattern you choose. You will learn the pattern format, how browsers normalise and cancel patterns, the user-activation rule that silently blocks most calls, and why support is limited to Chromium-based browsers on Android."
difficulty: beginner
minutes: 20
objectives:
  - Write vibration patterns as a number or an alternating array of on/off durations
  - Predict how a pattern is normalised (truncation, clamping, trailing pause removal)
  - Cancel a running vibration and explain how a new call replaces an old one
  - Explain why a call returns `false` or does nothing, and feature-detect safely
  - Decide when haptic feedback helps and when it should not be used
---

## Introduction

Phones use short buzzes all the time: a tick when you long-press, a pulse when a payment succeeds, a pattern for an incoming call. The **Vibration API** gives web pages a small slice of that: one method, `navigator.vibrate()`, that drives the device's vibration motor with a pattern of on and off durations.

It is the simplest API in this module — no permission prompt, no promise, no events — but it has more rules than its size suggests, and the most important fact about it is where it does *not* work. It is a nice extra for touch interfaces on Android, never something a feature can depend on.

## Before you start

- [[b3-permissions-api]] — useful context on why some APIs need permission and this one does not.
- [[b3-browser-event-loop]] — `vibrate()` returns immediately; the motor runs on its own.

## The intuition

A vibration pattern is Morse code for a motor: "buzz for this long, rest for this long, buzz again". You hand the whole message to the device at once, and it plays it out in the background while your code continues. Handing over a new message tears up the old one mid-sentence.

## The method and the pattern format

```js
navigator.vibrate(200);                // buzz for 200 ms
navigator.vibrate([100, 50, 100]);     // buzz 100, pause 50, buzz 100
navigator.vibrate([500, 200, 500, 200, 500]); // three long pulses
navigator.vibrate(0);                  // stop any vibration
navigator.vibrate([]);                 // also stops
```

A **pattern** is either one number (vibrate for that many milliseconds) or an array of numbers whose entries alternate between **vibrate** and **pause**, starting with vibrate. Calls return a boolean immediately: `true` if the pattern was accepted, `false` if the browser refused it (for example, no user activation yet). `true` does not mean the device has a motor; on a laptop Chrome may return `true` and nothing happens.

These calls need a phone and were not run here.

### How a pattern is normalised

Before vibrating, the specification "validates and normalises" the pattern. The browser picks two limits — Chromium uses a maximum of 99 entries and 10 000 ms per entry — and then:

1. A number becomes a one-entry list.
2. A list longer than the maximum length is **truncated**.
3. Any entry longer than the maximum duration is **clamped** to it.
4. If the list has an even, non-zero length, the **last entry is removed** — it would be a pause after the final buzz, which has no effect.

The function below re-implements those steps so you can see their effect; it is plain JavaScript and runs anywhere:

```js
// The steps the Vibration spec applies before vibrating
const MAX_LENGTH = 99;      // Chromium's limits; the spec leaves them to the browser
const MAX_DURATION = 10000;

function normalise(pattern) {
  let list = typeof pattern === 'number' ? [pattern] : [...pattern];
  if (list.length > MAX_LENGTH) list = list.slice(0, MAX_LENGTH);
  list = list.map((ms) => Math.min(ms, MAX_DURATION));
  // A trailing pause does nothing, so an even-length list loses its last entry
  if (list.length > 0 && list.length % 2 === 0) list.pop();
  return list;
}

console.log(normalise(200));
console.log(normalise([100, 50, 100, 500]));
console.log(normalise([30000]));
console.log(normalise([]));
console.log(normalise(new Array(120).fill(10)).length);
```

```output
[ 200 ]
[ 100, 50, 100 ]
[ 10000 ]
[]
99
```

The second line is the common surprise: a trailing `500` pause meant as "wait before the next pattern" is discarded. If you want spacing between repeated patterns, schedule the next call yourself.

### Cancelling and replacing

Only one pattern runs at a time. **Any new call cancels the running pattern** and starts the new one, and an empty pattern (`0` or `[]`) cancels without starting anything. The browser also stops vibration when the page becomes hidden — switching tabs or locking the screen — so a page cannot keep buzzing in the background.

## The user-activation rule

Early on, pages abused vibration (ads buzzing phones on load). Chrome responded with an intervention: **`navigator.vibrate()` is ignored until the user has interacted with the page** — tapped, clicked or pressed a key. Before that, the call returns `false` and logs a console message. In cross-origin iframes the rule is stricter. Practically, call `vibrate()` from event handlers, which is where haptic feedback belongs anyway.

```js
document.querySelector('#pay').addEventListener('click', async () => {
  const ok = await submitPayment();
  // Feature-detect: Safari and Firefox do not have navigator.vibrate
  if ('vibrate' in navigator) navigator.vibrate(ok ? 50 : [80, 60, 80]);
  showResult(ok);
});
```

The haptic is a supplement to `showResult`, never a replacement: most users will not feel it.

## Support

The Vibration API is a W3C Recommendation, but support is narrow:

| Browser | Status |
|---|---|
| Chrome, Edge, Samsung Internet, Opera on Android | supported |
| Desktop Chromium | method exists; no effect without a motor |
| Safari (macOS and iOS) | never supported |
| Firefox | removed (desktop and Android) in 2024, around version 129 |

Because iPhones never vibrate from the web, any interaction that relies on vibration excludes a large share of mobile users. Feature-detect with `'vibrate' in navigator` and treat the result as optional polish.

## How it works internally

`vibrate()` runs synchronously on the main thread only long enough to check activation, visibility and normalise the pattern; it then posts the pattern to the browser process, which forwards it to the platform's vibration service (on Android, the system `Vibrator`). The timing is executed by the OS, not by JavaScript timers, so a busy main thread does not distort the pattern. The OS may also ignore it entirely — Android's "Do Not Disturb" or a disabled "touch vibration" setting can suppress it, and the page has no way to know.

## In real systems

Mobile web games use short pulses on collisions; checkout and form flows on Android use a brief buzz for success and a double pulse for an error; progressive web apps use it alongside notifications. Teams usually expose a "Haptics" toggle in settings, because some users find vibration intrusive and some rely on it for accessibility.

## Common mistakes

- **Calling on load.** Blocked until user activation; returns `false`.
- **Relying on it for information.** iOS and Firefox users get nothing; always pair with visual or audible feedback.
- **Ending a pattern with a pause.** The trailing pause is dropped.
- **Long or frequent patterns.** Drain the battery and annoy users; keep haptics under ~100 ms for feedback.
- **Assuming `true` means it buzzed.** It only means the pattern was accepted.

## Interview perspective

**"How would you add haptic feedback to a mobile web form?"** Feature-detect, call `vibrate()` from the submit handler, keep patterns short, provide a visual equivalent and a setting to turn haptics off, and note that iOS Safari does not support it.

**Follow-up: "Why might `navigator.vibrate(200)` return `false`?"** No user activation yet, the page is hidden, or a cross-origin frame without permission to vibrate.

## Practice

1. Write `pulse(times, onMs, offMs)` that builds a pattern array and calls `vibrate()`. Check with the `normalise` function what your output becomes for `times = 3`.
2. Build a "Haptics" toggle stored in `localStorage` and a `haptic(pattern)` helper that respects it and feature-detects.

```quiz
Q: What does `navigator.vibrate([200, 100, 200, 1000])` actually play?
- [ ] Buzz 200, pause 100, buzz 200, pause 1000, then repeat
- [x] Buzz 200, pause 100, buzz 200
- [ ] Nothing, because even-length patterns are invalid
- [ ] Buzz 200, pause 100, buzz 200, buzz 1000
> The final entry of an even-length pattern is a pause after the last vibration, which has no
> effect, so normalisation removes it. Patterns never repeat on their own.
```

```quiz
Q: A page calls `navigator.vibrate(100)` in its startup script on Chrome for Android, and nothing happens. Why?
- [ ] Vibration requires a permission prompt
- [ ] 100 ms is below the minimum duration
- [x] Chrome ignores vibration until the user has interacted with the page
- [ ] The page must be installed as a PWA
> Chrome's user-activation intervention blocks `vibrate()` before the first tap or key press.
> There is no permission prompt for vibration, and short durations are allowed.
```

## Quick revision {#quick-revision}

- `navigator.vibrate(pattern)` → boolean; pattern = number or `[vibrate, pause, vibrate, …]` in ms.
- `vibrate(0)` / `vibrate([])` cancels; a new call replaces the running pattern.
- Normalisation: truncate to max length, clamp each entry to max duration (Chromium: 99 entries, 10 s), drop a trailing pause.
- No permission prompt, but Chrome requires prior user activation; hidden pages stop vibrating.
- Supported in Chromium-based Android browsers only; never in Safari; removed from Firefox in 2024.
- Always feature-detect and pair with visual feedback.

## Key takeaways {#key-takeaways}

- The Vibration API is one synchronous method that hands a pattern to the OS motor.
- Patterns alternate vibrate and pause, start with vibrate, and lose a trailing pause.
- Calls before user interaction are ignored; call it from event handlers.
- Support is limited to Android Chromium browsers, so vibration is optional polish, never the only signal.
