---
summary: "The Battery Status API reports whether the device is charging, its charge level and time estimates. You will learn how `navigator.getBattery()` and its events work, how to read the `Infinity` and `0` special values, and why privacy concerns led Firefox and Safari to drop or never ship it."
difficulty: beginner
minutes: 20
objectives:
  - Read battery state with `navigator.getBattery()` and the four `BatteryManager` properties
  - Interpret `chargingTime` and `dischargingTime` special values (`0`, `Infinity`)
  - Subscribe to battery change events and keep UI in sync
  - Explain the fingerprinting problem that limited this API's support
  - Choose better signals for adapting work to the device's power state
---

## Introduction

A web app that syncs large files, plays video or runs heavy animations uses power. If the device is about to die, it might be kinder to postpone a big upload, lower video quality or pause background work. The **Battery Status API** exposes the information needed for that decision: whether the device is plugged in, how full the battery is, and the system's estimate of how long until it is full or empty.

It is also a cautionary tale. Researchers showed in 2015 that the precise readings could help track users across sites, and the API's support collapsed: Firefox removed it from web pages, Safari never shipped it, and today it works only in Chromium-based browsers. Understanding why is as useful as knowing the methods.

## Before you start

- [[b1-promises]] — `getBattery()` returns a promise.
- [[b3-permissions-api]] — context on how browsers gate device information; this API has no prompt.
- [[b3-fingerprinting-assets]] — useful background on how small pieces of device data identify users.

## The intuition

The API is a fuel gauge on the dashboard: one needle (level), a light that says "plugged in" (charging), and the trip computer's guess of range left (discharging time). You read the dashboard once, and then the car tells you whenever a reading changes.

## Reading the battery

```js
const battery = await navigator.getBattery();

console.log(battery.charging);        // true or false
console.log(battery.level);           // 0.0 to 1.0, e.g. 0.42
console.log(battery.chargingTime);    // seconds until full, 0 if full, Infinity if unknown
console.log(battery.dischargingTime); // seconds until empty, Infinity if charging or unknown
```

This needs a Chromium browser and was not run here. `navigator.getBattery()` returns a promise that resolves to a **`BatteryManager`**. In Chrome 103 and later the method exists only in secure contexts. There is no permission prompt.

The four properties are read-only and live — they update as the battery changes. Two have special values that you must handle:

- **`chargingTime`** is `0` when the battery is full and `Infinity` when the device is discharging *or* when the system cannot estimate it.
- **`dischargingTime`** is `Infinity` when the device is charging *or* the estimate is unavailable.

Desktop machines without a battery report `charging: true`, `level: 1`, `chargingTime: 0`, `dischargingTime: Infinity` — indistinguishable from a full laptop on its charger.

The formatting function below shows how to turn those values into text without printing "Infinity minutes"; it is plain logic, so it runs anywhere:

```js
function describe({ charging, level, chargingTime, dischargingTime }) {
  const pct = Math.round(level * 100);
  if (charging) {
    if (chargingTime === 0) return `${pct}% - full`;
    if (chargingTime === Infinity) return `${pct}% - charging`;
    return `${pct}% - full in ${Math.round(chargingTime / 60)} min`;
  }
  if (dischargingTime === Infinity) return `${pct}% - on battery`;
  return `${pct}% - about ${Math.round(dischargingTime / 60)} min left`;
}

console.log(describe({ charging: true, level: 1, chargingTime: 0, dischargingTime: Infinity }));
console.log(describe({ charging: true, level: 0.42, chargingTime: 3120, dischargingTime: Infinity }));
console.log(describe({ charging: true, level: 0.42, chargingTime: Infinity, dischargingTime: Infinity }));
console.log(describe({ charging: false, level: 0.18, chargingTime: Infinity, dischargingTime: 2700 }));
console.log(describe({ charging: false, level: 0.73, chargingTime: Infinity, dischargingTime: Infinity }));
```

```output
100% - full
42% - full in 52 min
42% - charging
18% - about 45 min left
73% - on battery
```

## Listening for changes

`BatteryManager` is an `EventTarget` with one event per property:

| Event | Fires when |
|---|---|
| `chargingchange` | the device is plugged in or unplugged |
| `levelchange` | the charge level changes |
| `chargingtimechange` | the time-to-full estimate changes |
| `dischargingtimechange` | the time-to-empty estimate changes |

```js
const battery = await navigator.getBattery();

function update() {
  document.querySelector('#battery').textContent = describe(battery);
  // Save work: pause optional background sync when low and unplugged
  syncer.setPaused(!battery.charging && battery.level < 0.15);
}

update();
for (const type of ['chargingchange', 'levelchange', 'chargingtimechange', 'dischargingtimechange']) {
  battery.addEventListener(type, update);
}
```

Passing the live `battery` object to `describe` works because destructuring reads the current property values each time. The events fire only when values change, so `update()` must also run once at the start.

## Why support disappeared

In 2015 a study by Olejnik, Acar, Castelluccia and Diaz showed that some implementations reported `level` with very high precision. Combined with the time estimates, that gave a short-lived identifier: two sites loaded within the same minute or so would see the same unusual reading, letting trackers link visits even after cookies were cleared. Reading the level is passive — no prompt, no indicator — so users could not notice.

The response:

- The specification was changed to recommend reduced precision; Chromium rounds `level` to limit its precision.
- **Firefox removed the API from web content in version 52 (2017)**; it remains only for privileged browser code.
- **Safari has never shipped it.**
- Chrome kept it, later restricting it to secure contexts.

This is the standard example of a small device API turning into a **fingerprinting surface**, and it shaped how later APIs were designed: coarse values, permission or user activation for anything identifying, and Permissions Policy controls.

## How it works internally

The browser process subscribes to the operating system's power notifications (for example IOKit on macOS, the power APIs on Windows, `BatteryManager` on Android), applies precision rounding, and pushes updates to every renderer that holds a `BatteryManager`. All pages in a profile therefore see the same values at the same moment — the very property that enabled cross-site linking.

## In real systems

Use of this API in production is rare because of its limited support. Where it appears — some Android-focused PWAs and video players — it drives optional behaviour such as deferring uploads or lowering frame rates, always with a default for browsers where `getBattery` is missing.

## Trade-offs and alternatives

Most "save power" decisions are better made with signals that every browser supports:

| Goal | Better signal |
|---|---|
| Reduce animation | `prefers-reduced-motion` media query |
| Reduce data use | `navigator.connection.saveData` (Chromium) or the `Save-Data` request header |
| Stop work in background tabs | the Page Visibility API — [[b3-page-visibility]] |
| Let the browser schedule work | `requestIdleCallback`, background sync in a service worker |

## Common mistakes

- **Assuming it exists.** Feature-detect with `'getBattery' in navigator`; Firefox and Safari do not have it.
- **Showing `Infinity` to users.** Handle the special values explicitly.
- **Treating `charging: true, level: 1` as "laptop on charger".** It is also what a desktop without a battery reports.
- **Expecting precise levels.** Values are rounded deliberately.
- **Calling the removed `navigator.battery` property.** The old synchronous form was replaced by the promise-returning `getBattery()`.

## Interview perspective

**"Why isn't the Battery Status API available in Firefox?"** It was removed in version 52 after research showed precise battery readings could act as a short-term cross-site identifier — a fingerprinting surface with no user-visible prompt.

**Follow-up: "How would you make an app power-aware across browsers?"** Use visibility, `prefers-reduced-motion`, Save-Data and idle scheduling as the baseline, and treat battery data, where available, as an optional extra.

## Practice

1. Build a small battery widget with `describe()` and the four events, and test it by plugging and unplugging a laptop.
2. In DevTools, check whether your Chrome version exposes `navigator.getBattery` in an `http://` page served from a LAN IP. Explain the result.

```quiz
Q: On a laptop running on battery, what does `battery.chargingTime` report?
- [ ] `0`
- [ ] The time until empty, in seconds
- [x] `Infinity`
- [ ] `null`
> `chargingTime` is the time until full; when the device is not charging it is `Infinity`.
> `0` means already full, and the time until empty is `dischargingTime`.
```

```quiz
Q: Why did Firefox remove the Battery Status API from web pages?
- [ ] It drained the battery by polling the hardware
- [x] Precise readings could link a user's visits across sites, acting as a fingerprint
- [ ] It conflicted with the Vibration API
- [ ] It required a permission prompt that users always denied
> The API had no prompt, and high-precision values plus time estimates gave trackers a
> short-lived shared identifier. The fix chosen by Firefox was removal from web content.
```

## Quick revision {#quick-revision}

- `navigator.getBattery()` → promise of `BatteryManager`; Chromium only, secure context in Chrome 103+; no prompt.
- Properties: `charging`, `level` (0–1, rounded), `chargingTime` (s; `0` full, `Infinity` not charging/unknown), `dischargingTime` (s; `Infinity` charging/unknown).
- Events: `chargingchange`, `levelchange`, `chargingtimechange`, `dischargingtimechange`; call your update once at start too.
- No battery → reported as full and charging.
- Privacy: 2015 fingerprinting research → reduced precision; removed from Firefox 52; never in Safari.
- Prefer visibility, `prefers-reduced-motion`, Save-Data, idle callbacks for power-aware behaviour.

## Key takeaways {#key-takeaways}

- The Battery Status API reports charging state, level and time estimates through a live `BatteryManager`.
- `Infinity` and `0` in the time properties are normal values that UI code must handle.
- Passive, precise device data can identify users; this API is the textbook case.
- Because only Chromium supports it, battery data can inform optional behaviour but never be required.
