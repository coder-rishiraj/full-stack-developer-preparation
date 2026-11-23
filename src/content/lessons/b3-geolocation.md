---
summary: "The Geolocation API gives a page the user's position, with permission. You will learn how `getCurrentPosition()` and `watchPosition()` work, what the accuracy figure really means, how the timeout and caching options interact, and how to build location features that stay useful when location is slow, imprecise or refused."
difficulty: intermediate
minutes: 35
objectives:
  - Request a one-off position with `getCurrentPosition()` and handle all three error codes
  - Choose values for `enableHighAccuracy`, `timeout` and `maximumAge` and explain their trade-offs
  - Track movement with `watchPosition()` and stop it with `clearWatch()`
  - Interpret `coords.accuracy` correctly when deciding whether a user is inside an area
  - Design a location feature with a manual fallback
---

## Introduction

"Stores near you", "Use my current location" in a delivery form, a running tracker, a map that opens where you stand — all of these need the device's position. The **Geolocation API**, exposed as `navigator.geolocation`, provides it. The page asks; the browser obtains a fix from whatever sources the device has (GPS, Wi-Fi networks, cell towers, IP address) and hands back latitude, longitude and an accuracy estimate.

Location is personal data, so the API is a **powerful feature**: the first call shows a permission prompt, the page must be a secure context, and the user can refuse. The design of the API reflects that: everything is asynchronous and callback-based, because the answer may take seconds, may need a human decision, or may never come. This lesson builds on the permission model from [[b3-permissions-api]].

## Before you start

- [[b3-permissions-api]] — permission states, prompts and why a `denied` state is sticky.
- [[b1-promises]] — the API uses callbacks; you will wrap it in a promise.
- [[b3-https-browser]] — the API only works on HTTPS or `localhost`.

## The intuition

Asking for a position is like asking a friend "where are you?" over the phone. They might answer at once from memory ("I was at the station five minutes ago" — a **cached** position), take a moment to check a map (a **fresh fix**), give a vague answer ("somewhere in the city centre" — low **accuracy**), refuse to say (**permission denied**), not know (**position unavailable**), or keep you waiting until you give up (**timeout**). The API's options let you say which of those answers you are willing to accept.

## Getting a position once

```js
navigator.geolocation.getCurrentPosition(onSuccess, onError, {
  enableHighAccuracy: false,
  timeout: 10_000,     // give up 10 s after the browser starts looking
  maximumAge: 60_000,  // a fix up to 1 minute old is fine
});

function onSuccess(position) {
  const { latitude, longitude, accuracy } = position.coords;
  console.log(latitude, longitude, `±${accuracy} m`, new Date(position.timestamp));
}

function onError(error) {
  console.log(error.code, error.message);
}
```

This runs only in a browser and was not run here. `getCurrentPosition` returns `undefined` immediately; one of the two callbacks runs later, exactly once.

### The position object

A `GeolocationPosition` has a `timestamp` (milliseconds since the epoch, when the fix was taken) and a `coords` object:

| Property | Meaning | When it is `null` |
|---|---|---|
| `latitude`, `longitude` | decimal degrees (WGS 84) | never |
| `accuracy` | radius in metres of the 95% confidence circle around the point | never |
| `altitude` | metres above the WGS 84 ellipsoid | no altitude source (most non-GPS fixes) |
| `altitudeAccuracy` | metres, 95% confidence | when `altitude` is `null` |
| `heading` | degrees clockwise from true north | not moving, or no source |
| `speed` | metres per second | no source |

**`accuracy` is the most misread field.** A result of `±900 m` means "the device is probably somewhere in a circle of radius 900 m around this point" — the point itself is just the centre. Desktop browsers without GPS often locate by Wi-Fi or IP address, giving accuracies from tens of metres to several kilometres.

### Errors

The error callback receives a `GeolocationPositionError` with a numeric `code`:

| `code` | Constant | Cause |
|---|---|---|
| 1 | `PERMISSION_DENIED` | user refused, page is not a secure context, or a Permissions Policy blocks the frame |
| 2 | `POSITION_UNAVAILABLE` | the device could not determine a position (location services off, no signal) |
| 3 | `TIMEOUT` | no fix within `timeout` milliseconds |

`message` is a human-readable string for debugging; do not show it to users or parse it, because its text differs across browsers.

## The options

The third argument tunes the request, and each option answers a different question.

**`enableHighAccuracy`** (default `false`) asks the device to use its most precise source, typically GPS on phones. It costs more battery and is slower to produce a first fix — sometimes many seconds indoors, where GPS struggles. It is a hint: desktop machines without GPS return the same result either way.

**`timeout`** (default `Infinity`) is the maximum time, in milliseconds, to wait for a position. The spec starts this clock only *after* permission is granted, so time the user spends reading the prompt does not count. With the default, a request that cannot get a fix may never call either callback — set a timeout on every call.

**`maximumAge`** (default `0`) is how old, in milliseconds, a cached position may be. With `0` the browser must get a fresh fix; with `Infinity` it may return any cached fix at all, or fail fast with `TIMEOUT` if it has none and `timeout` is `0`. A store finder can happily accept a position from a minute ago; turn-by-turn navigation cannot.

## A promise wrapper

The callback style dates from 2008. Most code wraps it:

```js
function getPosition(options) {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new Error('Geolocation not supported'));
      return;
    }
    navigator.geolocation.getCurrentPosition(resolve, reject, options);
  });
}

try {
  const { coords } = await getPosition({ timeout: 8000, maximumAge: 300_000 });
  showStoresNear(coords);
} catch (err) {
  // err.code: 1 denied, 2 unavailable, 3 timeout - all lead to the same fallback here
  showPostcodeForm();
}
```

The fallback is not an afterthought. Location fails for many reasons that are not the user's fault — a laptop in a basement, location services off at the OS level, a corporate policy — and the feature should still work with a typed postcode.

## Tracking movement

`watchPosition()` takes the same three arguments but calls the success callback **every time the position changes significantly**, until you stop it. It returns a numeric watch ID:

```js
const watchId = navigator.geolocation.watchPosition(
  (pos) => addPointToRoute(pos.coords),
  (err) => showStatus(`Location problem (code ${err.code})`),
  { enableHighAccuracy: true, maximumAge: 0, timeout: 15_000 },
);

// When the run ends - or the component unmounts
navigator.geolocation.clearWatch(watchId);
```

Two details trip people up. First, the error callback can fire and the watch *keeps going*: a `TIMEOUT` means "no update within 15 s", and a later fix can still arrive. Second, a forgotten watch keeps the GPS on and drains the battery; in a framework component, clear the watch in the cleanup function. Browsers typically pause watches while a tab is hidden, so a web page is not a reliable background tracker — see [[b3-page-visibility]].

## Worked example: a geofence check

A coffee chain wants to show "Order ahead" only when a customer is within 200 m of a shop. The naive check — compute the distance from the reported point and compare with 200 — ignores accuracy. A point 26 m away with `±900 m` accuracy could really be a kilometre away.

The program below computes great-circle distance with the haversine formula and makes a three-way decision that respects the accuracy circle:

```js
function distanceMetres(a, b) {
  const R = 6371008.8; // mean Earth radius in metres
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(b.latitude - a.latitude);
  const dLon = toRad(b.longitude - a.longitude);
  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(a.latitude)) * Math.cos(toRad(b.latitude)) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

const office = { latitude: 51.5074, longitude: -0.1278 }; // central London
const fixes = [
  { latitude: 51.5079, longitude: -0.1281, accuracy: 12 },
  { latitude: 51.5155, longitude: -0.1419, accuracy: 30 },
  { latitude: 51.5076, longitude: -0.128, accuracy: 900 },
];

for (const fix of fixes) {
  const d = distanceMetres(office, fix);
  // Only trust "inside" if the whole accuracy circle fits in the 200 m geofence
  const verdict = d + fix.accuracy <= 200 ? 'inside'
    : d - fix.accuracy > 200 ? 'outside' : 'unsure';
  console.log(`${Math.round(d)} m (±${fix.accuracy} m) -> ${verdict}`);
}
```

```output
59 m (±12 m) -> inside
1328 m (±30 m) -> outside
26 m (±900 m) -> unsure
```

The third fix is the interesting one: its centre is closer than the first, yet the honest answer is "unsure". In the real app, "unsure" would trigger a second request with `enableHighAccuracy: true`, or a "Which shop?" picker. The fixes here are hard-coded so the logic runs anywhere; in the browser they come from `position.coords`.

## How it works internally

When a page calls the API, the renderer forwards the request to the browser process, which checks the permission store and secure-context rules (see [[b3-permission-lifecycle]]). Once allowed, the browser asks a **location provider**. On Android, iOS, macOS and Windows that is the operating system's location service, which fuses GPS, Wi-Fi scans and cell data; on some desktop builds Chromium sends nearby Wi-Fi access points to a network location service and receives an estimate back. The browser caches the latest fix, which is what `maximumAge` can reuse.

The OS adds its own permission layer: if the operating system has not allowed the *browser* to use location, every site gets `POSITION_UNAVAILABLE` or `PERMISSION_DENIED`, even when the site permission says `granted`. This is a frequent source of "works on my machine" bugs.

## In real systems

Delivery and ride-hailing web apps use one quick `getCurrentPosition()` with a generous `maximumAge` to pre-fill the address, then let the user correct the pin. Fitness trackers use `watchPosition()` with high accuracy while a workout is active, discard points with poor accuracy, and smooth the route. Many sites skip browser geolocation entirely for coarse needs (currency, language, nearest region) and use server-side IP geolocation instead, because it needs no prompt.

## Trade-offs and alternatives

| Approach | Precision | Prompt? | Good for |
|---|---|---|---|
| Geolocation, default accuracy | tens of m to km | yes | store finders, pre-filled addresses |
| Geolocation, `enableHighAccuracy` | a few m outdoors on phones | yes | navigation, tracking |
| Server-side IP lookup | city or region, sometimes wrong | no | localisation, regional defaults |
| User-entered postcode or address | exact to what they type | no | always available as a fallback |

## Common mistakes

- **No `timeout`.** The default is `Infinity`; the UI spinner may never stop.
- **Ignoring `accuracy`.** Treating the centre point as exact leads to false geofence hits.
- **Requesting on page load.** Ask after the user clicks "Use my location", as covered in [[b3-permission-lifecycle]].
- **Forgetting `clearWatch`.** Watches outlive the component that started them and keep hardware busy.
- **Testing on `http://` LAN addresses.** Not a secure context; the call fails with code 1.
- **Assuming `heading`/`speed`/`altitude` exist.** They are `null` on most non-GPS fixes.

## Interview perspective

**"Implement 'Use my location' for an address form."** A good answer wraps the API in a promise, calls it from the click handler, sets `timeout` and `maximumAge`, maps each error code to UX, reverse-geocodes on the server, and keeps the manual form.

**"What does `accuracy` mean?"** The radius in metres of a 95% confidence circle; the true position can be anywhere inside it.

**Follow-up: "Why doesn't the prompt time count towards `timeout`?"** Because the spec starts the timer after permission is obtained, so a slow reader does not cause a `TIMEOUT`.

## Practice

1. Wrap `watchPosition` in a function that returns an unsubscribe function, and use it in a React effect so the watch is cleared on unmount.
2. Extend the geofence example so that an "unsure" result retries once with `enableHighAccuracy: true` and a 10-second timeout before giving up.
3. In DevTools, open **Sensors** (More tools) and override the location. Check which error code you get when you choose "Location unavailable".

```quiz
Q: You call `getCurrentPosition(ok, fail)` with no options on a desktop that cannot get a fix. The user granted permission. What can happen?
- [ ] `fail` is called with `TIMEOUT` after 30 seconds
- [x] Neither callback may ever run, because the default `timeout` is `Infinity`
- [ ] `ok` is called with `null` coordinates
- [ ] An exception is thrown synchronously
> With no `timeout`, the browser is allowed to wait forever for a fix. It may report
> `POSITION_UNAVAILABLE` if the provider gives up, but nothing guarantees it, which is why every
> call should set a timeout.
```

```quiz
Q: A fix reports a point 30 m from a shop with `accuracy: 500`. Is the user within 100 m of the shop?
- [ ] Yes, 30 m is less than 100 m
- [ ] No, the accuracy is larger than the radius
- [x] Unknown: the true position is anywhere within 500 m of the point
- [ ] Yes, accuracy only affects altitude
> `accuracy` is the radius of the confidence circle around the reported point. Here that
> circle extends far beyond 100 m on every side, so the data cannot decide either way.
```

## Quick revision {#quick-revision}

- `navigator.geolocation.getCurrentPosition(success, error, options)`; `watchPosition` (same args) returns an ID for `clearWatch(id)`.
- Secure context only; first call prompts; denial gives error code 1.
- Error codes: 1 `PERMISSION_DENIED`, 2 `POSITION_UNAVAILABLE`, 3 `TIMEOUT`.
- Options: `enableHighAccuracy` (default `false`, GPS hint, slower and costlier), `timeout` (default `Infinity`, starts after permission), `maximumAge` (default `0`, cache age allowed).
- `coords.accuracy` = 95% confidence radius in metres; `altitude`, `heading`, `speed` may be `null`.
- Watch callbacks can error and continue; clear watches on unmount; hidden tabs usually stop updates.
- Always provide a manual address or postcode fallback.

## Key takeaways {#key-takeaways}

- Geolocation is asynchronous and permission-gated; wrap it in a promise and call it from a user action.
- Set a `timeout` on every request and choose `maximumAge` to fit how fresh the position must be.
- A position is a circle, not a point; decisions should respect `accuracy`.
- `watchPosition` is for active tracking only and must be cleared.
- OS-level location settings can break the API even when the site permission is granted.
