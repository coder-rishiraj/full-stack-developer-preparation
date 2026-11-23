---
summary: The `deviceorientation` and `devicemotion` events let a page read how a phone is tilted and how it is moving. This lesson explains what the numbers mean, how to get permission on every browser, and how to turn noisy readings into a usable interface.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what `alpha`, `beta` and `gamma` measure and in which frame of reference
  - Compare the data in `DeviceOrientationEvent` and `DeviceMotionEvent`
  - Implement a permission flow that works on iOS Safari and on other browsers
  - Choose how to smooth, throttle and screen-rotate raw sensor readings
  - Debug a page that receives no orientation events
---

## Introduction

A phone knows how it is being held. Its **accelerometer** measures acceleration (including
the constant pull of gravity), its **gyroscope** measures how fast it is rotating, and its
**magnetometer** measures the Earth's magnetic field. Native apps use these to make a level
tool, a compass, a game you steer by tilting, or a panorama viewer that turns as you turn.

The web exposes the same hardware through two old, widely supported events defined in the
W3C *Device Orientation and Motion* specification:

- `deviceorientation` reports the device's **orientation**: three angles describing how it is
  rotated relative to the Earth.
- `devicemotion` reports **motion**: acceleration and rotation rate, sampled at a fixed
  interval.

They look trivial — add a listener, read three numbers — but almost every first attempt
fails. On iPhones nothing arrives until you ask permission from a button click. On an
insecure `http://` page nothing arrives at all. Inside an iframe nothing arrives unless the
parent allows it. The angles are relative to the *device*, not the screen, so a game that
works in portrait steers sideways in landscape. And the raw values jitter enough to make a
cursor shake. This lesson covers each of those so that your first attempt works.

> [!NOTE] Nothing here was run on a device
> The browser-only code in this lesson follows the specification and vendor documentation;
> it was not executed on hardware for this lesson. The pure helper functions were run with
> Node, and their output is shown.

## Before you start

- [[b3-dom-events]] — both APIs are ordinary events on `window`.
- [[b3-event-listener-options]] — you will add and remove listeners as permission changes.
- [[b1-promises]] — the iOS permission call returns a promise.
- [[b3-permissions-api]] and [[b3-permissions-policy]] — the permission and iframe rules
  that gate these sensors.
- [[b3-raf]] — the right place to apply sensor values to the screen.

## The intuition

Lay a phone flat on a table, screen up, top edge pointing north. Call that the resting
position. Every orientation the phone can be in is reached from there by three turns:

1. spin it flat on the table (like a record) — that angle is **alpha**;
2. tip the top edge up toward you or down away — that is **beta**;
3. roll it to the left or right edge — that is **gamma**.

`deviceorientation` tells you those three angles. `devicemotion` instead tells you how hard
the phone is being pushed (acceleration) and how fast it is spinning (rotation rate) right
now. Orientation answers "how is it held?"; motion answers "what is it doing?". A spirit
level needs orientation. Shake-to-undo needs motion.

## The coordinate frame

Both events use the same **device coordinate frame**, fixed to the phone in its natural
(usually portrait) orientation:

| Axis | Direction | Rotation about it |
|---|---|---|
| x | toward the right edge of the screen | `beta` |
| y | toward the top edge of the screen | `gamma` |
| z | out of the screen toward your face | `alpha` |

The angles are applied in the order z, then x, then y (the specification calls these
intrinsic Tait-Bryan angles of type Z-X'-Y''), which is why their ranges differ:

| Property | Range | Meaning |
|---|---|---|
| `alpha` | 0 to 360 | rotation around z — the compass-like spin |
| `beta` | −180 to 180 | front-to-back tilt; 90 is standing upright facing you |
| `gamma` | −90 to 90 | left-to-right roll; positive when the right edge goes down |
| `absolute` | boolean | whether `alpha` is relative to magnetic north or to an arbitrary start |

Because the frame is fixed to the device, **rotating the screen does not change the axes**.
If the page is in landscape, "tilt left" on the screen is a change in `beta`, not `gamma`.
You must read `screen.orientation.angle` and remap, as the worked example shows.

`gamma` is limited to ±90 because combining the three turns can already describe every
orientation; when `gamma` would pass 90, the same pose is expressed with a different
`beta`. A consequence is that values jump near the edges of their ranges — for example
`beta` crossing from 179 to −179 — so code that averages angles must handle wrap-around.

## DeviceOrientationEvent

```js title="listen.js"
function onOrientation(event) {
  // Any of these can be null if the hardware cannot provide it.
  const { alpha, beta, gamma, absolute } = event;
  console.log(alpha, beta, gamma, absolute);
}

window.addEventListener('deviceorientation', onOrientation);
```

The event fires when the orientation changes by a meaningful amount, at a rate the browser
chooses. Values may be `null` on hardware without the needed sensor — a laptop typically
fires one event with all-`null` angles, or none.

**Relative versus absolute.** Without a magnetometer reading, `alpha` is measured from
wherever the device happened to point when sensing started, so it is useless as a compass.
`absolute: true` means `alpha` is referenced to the Earth's frame. Browsers differ here:

- Chromium (Chrome 50 and later) made `deviceorientation` relative and added a separate
  `deviceorientationabsolute` event that carries Earth-referenced angles.
- Safari on iOS keeps `deviceorientation` relative but adds two non-standard properties:
  `webkitCompassHeading` (degrees clockwise from magnetic north) and `webkitCompassAccuracy`.

So a compass feature needs a branch:

```js title="compass.js"
function headingFrom(event) {
  if (typeof event.webkitCompassHeading === 'number') {
    return event.webkitCompassHeading;     // iOS: already clockwise from north
  }
  if (event.absolute && event.alpha !== null) {
    return (360 - event.alpha) % 360;      // alpha grows counter-clockwise
  }
  return null;                             // no reliable north on this device
}

const eventName = 'ondeviceorientationabsolute' in window
  ? 'deviceorientationabsolute'
  : 'deviceorientation';
window.addEventListener(eventName, (e) => console.log(headingFrom(e)));
```

The `360 - alpha` conversion exists because `alpha` increases as the device turns
counter-clockwise seen from above, while a compass heading increases clockwise. The formula
is exact only when the phone lies flat; for a tilted phone, a correct heading needs the full
rotation, and magnetic interference from nearby metal makes any web compass approximate.

## DeviceMotionEvent

```js title="motion.js"
window.addEventListener('devicemotion', (event) => {
  const a = event.acceleration;                  // m/s², gravity removed (may be null)
  const g = event.accelerationIncludingGravity;  // m/s², raw accelerometer
  const r = event.rotationRate;                  // deg/s around z, x, y
  console.log(g.x, g.y, g.z, r && r.alpha, event.interval);
});
```

| Property | Units | Notes |
|---|---|---|
| `acceleration` | m/s² on x, y, z | gravity subtracted; needs a gyroscope to separate gravity, so may be `null` |
| `accelerationIncludingGravity` | m/s² | what the accelerometer measures; a phone at rest flat reads about 9.8 on z |
| `rotationRate` | degrees per second, as `alpha`/`beta`/`gamma` | from the gyroscope |
| `interval` | milliseconds | the fixed time between samples |

`devicemotion` fires at a regular interval (typically every 16 ms on modern phones) whether
or not anything changed, which makes it suitable for integrating or detecting peaks. That
same regularity makes it expensive: doing layout or React state updates in every handler
call is a common source of jank.

The sign of `accelerationIncludingGravity` surprises people. At rest, the accelerometer
measures the *reaction* to gravity, so a phone lying flat, screen up, reports roughly
`z ≈ +9.8`. Older iOS versions reported the opposite sign; if your feature depends on the
sign, test it on the platforms you support.

A **shake detector** is the classic motion use: compute the magnitude
`Math.hypot(x, y, z)` of `accelerationIncludingGravity`, subtract 9.8, and count how many
samples in the last half second exceed a threshold. Requiring several peaks rather than one
avoids firing when the user puts the phone down hard.

## Permissions and security

Motion sensors leak more than they seem to. Research has shown that accelerometer and
gyroscope streams can reveal what a user types on the on-screen keyboard, identify a device
from tiny calibration errors (fingerprinting), and even pick up speech vibrations. Browsers
therefore gate these events in four layers.

**Secure context.** Chrome, Firefox and Safari deliver the events only to pages served over
HTTPS (or `localhost`). On `http://` pages the listener stays silent and no error is thrown.

**Explicit permission on iOS.** Since iOS 13, Safari requires the page to call
`DeviceOrientationEvent.requestPermission()` or `DeviceMotionEvent.requestPermission()`.
The call must run inside a user gesture such as a click (it fails with a `NotAllowedError`
otherwise), shows a system prompt, and resolves to `'granted'` or `'denied'`. Other browsers
do not have this method, so detect it:

```js title="enable-sensors.js"
async function enableSensors() {
  const needsPrompt = typeof DeviceOrientationEvent !== 'undefined'
    && typeof DeviceOrientationEvent.requestPermission === 'function';

  if (needsPrompt) {
    // Must be called from the click handler itself, before any other await.
    const state = await DeviceOrientationEvent.requestPermission();
    if (state !== 'granted') return false;
  }
  window.addEventListener('deviceorientation', onOrientation);
  return true;
}

document.querySelector('#enable').addEventListener('click', async () => {
  const ok = await enableSensors();
  document.querySelector('#status').textContent = ok ? 'Tilt to play' : 'Sensors blocked';
});
```

Two details matter. The call must happen before any other `await` in the handler, because
an earlier `await` can end the user activation and the prompt is refused. And motion needs
its own `DeviceMotionEvent.requestPermission()` call; in Safari, granting one covers both in
practice, but calling the one you need is the documented approach.

**Permissions Policy.** The events are tied to the `accelerometer`, `gyroscope` and
`magnetometer` policy features. Their default allowlist is `self`, so a cross-origin iframe
receives nothing unless its parent grants access:

```html title="embed.html"
<iframe src="https://game.example" allow="accelerometer; gyroscope; magnetometer"></iframe>
```

**Reduced precision and background tabs.** The specification lets browsers round values
(for example to 0.1 degree) to resist fingerprinting, and browsers stop firing the events
for hidden tabs. Do not rely on more precision than about a tenth of a degree.

Chromium also exposes these as permissions you can query with
`navigator.permissions.query({ name: 'accelerometer' })` (and `gyroscope`, `magnetometer`),
which normally return `'granted'` there; Firefox and Safari do not recognise those names and
reject the query, so wrap it in `try`. See [[b3-permission-query]].

```mermaid title="Getting orientation events"
flowchart TD
  A["Page loads"] --> B{"Secure context?"}
  B -- no --> X["No events, no error"]
  B -- yes --> C{"Cross-origin iframe without allow?"}
  C -- yes --> X
  C -- no --> D{"requestPermission exists?"}
  D -- "no (Chrome, Firefox)" --> L["addEventListener"]
  D -- "yes (iOS Safari)" --> E["Show button"]
  E --> F["Click calls requestPermission"]
  F -- granted --> L
  F -- denied --> Y["Show fallback UI"]
```

## Worked example: tilt to steer

Suppose we build a marble game: tilting the phone rolls a ball. Three pieces of logic do
not need a device and can be tested on their own — remapping for screen rotation, scaling
tilt to speed, and smoothing.

```js title="tilt.js"
// Map device tilt to a 2D "ball" velocity, respecting the screen's rotation.
function tiltToScreen(beta, gamma, screenAngle) {
  // beta: front/back tilt, gamma: left/right tilt, both in degrees (device frame)
  switch (screenAngle) {
    case 0:   return { x: gamma,  y: beta };
    case 90:  return { x: beta,   y: -gamma };
    case 180: return { x: -gamma, y: -beta };
    case 270: return { x: -beta,  y: gamma };
    default:  throw new Error(`unexpected angle ${screenAngle}`);
  }
}

const clamp = (v, max) => Math.max(-max, Math.min(max, v));

function velocity(beta, gamma, screenAngle, maxTilt = 30) {
  const t = tiltToScreen(beta, gamma, screenAngle);
  // Treat 30 degrees as "full speed" so users need not hold the phone sideways.
  return { vx: clamp(t.x, maxTilt) / maxTilt, vy: clamp(t.y, maxTilt) / maxTilt };
}

console.log(velocity(0, 0, 0));
console.log(velocity(15, -45, 0));
console.log(velocity(15, -45, 90));
```

```output
{ vx: 0, vy: 0 }
{ vx: -1, vy: 0.5 }
{ vx: 0.5, vy: 1 }
```

Walk through it. A flat phone gives zero velocity. In portrait (`angle 0`), a 45 degree roll
to the left is clamped to the 30 degree maximum, so the ball moves left at full speed, while
the 15 degree tip moves it down at half speed. With the screen rotated 90 degrees, the *same
physical pose* now maps the front/back tilt to the horizontal axis. Without the remap the
game would steer sideways in landscape. The sign convention for each angle is the part most
worth checking on real hardware, because a single wrong sign makes a game feel inverted.

Raw readings jitter by a degree or more even when the phone is still. An **exponential
low-pass filter** moves the smoothed value a fraction of the way toward each new sample:

```js title="smooth.js"
// Exponential low-pass filter: smooths jittery sensor readings.
function lowPass(alpha) {
  let value = null;
  return (sample) => {
    value = value === null ? sample : value + alpha * (sample - value);
    return Number(value.toFixed(2));
  };
}

const smooth = lowPass(0.2);
const raw = [10, 12, 9, 30, 11, 10, 10];   // 30 is a one-off spike
console.log(raw.map(smooth).join(' '));

// Shortest signed difference between two compass headings (0..360).
function headingDelta(from, to) {
  return ((to - from + 540) % 360) - 180;
}
console.log(headingDelta(350, 10), headingDelta(10, 350), headingDelta(90, 270));
```

```output
10 10.4 10.12 14.1 13.48 12.78 12.23
20 -20 -180
```

The spike to 30 moves the smoothed value only to about 14, and it decays afterwards. A
smaller factor smooths more but lags more; around 0.1–0.3 is a common range for UI. The
`headingDelta` helper exists because filtering an angle naively fails at the wrap: going
from 350 to 10 degrees is a 20 degree turn, not −340. Filter the *difference*, then add it
back modulo 360.

Finally, wire it to the screen. Event handlers only store the latest values; a
`requestAnimationFrame` loop reads them once per frame, so a 60 Hz sensor and a 120 Hz
display do not fight:

```js title="game-loop.js"
let latest = { beta: 0, gamma: 0 };
window.addEventListener('deviceorientation', (e) => {
  latest = { beta: e.beta ?? 0, gamma: e.gamma ?? 0 };   // store only, no DOM work
});

function frame() {
  const angle = screen.orientation ? screen.orientation.angle : 0;
  const { vx, vy } = velocity(latest.beta, latest.gamma, angle);
  moveBall(vx, vy);   // your rendering code: one transform per frame
  requestAnimationFrame(frame);
}
requestAnimationFrame(frame);
```

## The Generic Sensor API

Chromium browsers also ship the newer **Generic Sensor API**: classes such as
`Accelerometer`, `Gyroscope`, `LinearAccelerationSensor`, `AbsoluteOrientationSensor` and
`RelativeOrientationSensor`. You construct one with a requested `frequency`, call `start()`,
and read properties in a `reading` event. Orientation sensors give a **quaternion**, which
avoids the wrap-around and gimbal-lock problems of three angles and can be fed to WebGL.

```js title="generic-sensor.js"
const sensor = new AbsoluteOrientationSensor({ frequency: 30 });
sensor.addEventListener('reading', () => console.log(sensor.quaternion));
sensor.addEventListener('error', (e) => console.log(e.error.name));
sensor.start();
```

Firefox and Safari do not implement it, so it is an enhancement, not a replacement: feature
detect with `'AbsoluteOrientationSensor' in window` and fall back to the events.

## In real systems

- **360° photo and video viewers** and WebXR fallbacks use orientation to pan the view.
- **Mobile games and playful marketing pages** use tilt steering — and a visible "Enable
  motion" button, because of iOS.
- **Maps and AR wayfinding** use the compass heading, usually combined with
  [[b3-geolocation]], and show a calibration hint when accuracy is poor.
- **Shake to report a bug or undo** uses `devicemotion` peak counting.
- **Accessibility**: motion-driven features need a non-motion alternative (buttons or drag)
  and must respect users who cannot hold a device steadily; WCAG 2.1 success criterion
  2.5.4 requires that motion-triggered functions can also be operated by UI controls and
  that motion response can be disabled.

## Trade-offs and alternatives

| Need | Prefer |
|---|---|
| Wide support, simple tilt | `deviceorientation` |
| Shake, step, impact | `devicemotion` |
| Smooth 3D orientation in Chromium | `AbsoluteOrientationSensor` (quaternion) |
| Detect portrait vs landscape only | `screen.orientation` and its `change` event, not sensors |
| Location heading while moving | `GeolocationCoordinates.heading` from GPS |

Sensors cost battery while listeners are attached, so remove them when the feature is not
visible. They also cannot work on desktops, and permission can be denied, so every sensor
feature needs a fallback.

## Common mistakes

> [!MISTAKE] Calling `requestPermission` on page load
> iOS rejects it outside a user gesture. Show a button and call it as the first thing in the
> click handler.

- **Testing over `http://` on a phone.** Using the laptop's LAN IP over HTTP is not a secure
  context, so no events arrive. Use HTTPS (a tunnel or a local certificate) when testing on
  a device.
- **Ignoring screen rotation.** The axes belong to the device. Remap with
  `screen.orientation.angle`.
- **Treating `alpha` as a compass everywhere.** It is relative in Chromium's
  `deviceorientation`; use `deviceorientationabsolute` or `webkitCompassHeading`.
- **Doing DOM work in every event.** Store values and render in `requestAnimationFrame`.
- **Averaging angles linearly.** Wrap-around at 0/360 and ±180 breaks naive averages.
- **Forgetting `null` values.** Desktops and some devices report `null`; guard with `??`.

## Interview perspective

> [!INTERVIEW] "Why do I get no orientation events on my iPhone?"
> Walk the checklist: is the page HTTPS; is it inside a cross-origin iframe without
> `allow="accelerometer; gyroscope"`; has `DeviceOrientationEvent.requestPermission()` been
> called from a click and returned `'granted'`. Mention why the gating exists — sensor data
> can leak keystrokes and fingerprint the device.

A good follow-up answer distinguishes orientation from motion, explains the device frame
versus screen frame, and mentions smoothing and `requestAnimationFrame`. Mentioning the
Generic Sensor API as a Chromium-only option shows breadth.

```quiz
Q: A tilt game works in portrait but steers the wrong way in landscape. What is the most likely cause?
- [ ] `deviceorientation` stops firing in landscape
- [x] The angles are in the device's frame, and the code does not remap them using the screen angle
- [ ] `gamma` is only defined in portrait
- [ ] The browser swaps `alpha` and `beta` in landscape
> The device axes stay fixed to the hardware when the screen rotates, so the same physical
> tilt changes a different on-screen direction. The event keeps firing and the properties
> keep their meaning; you must use `screen.orientation.angle` to remap.
```

```quiz
Q: Where must `DeviceOrientationEvent.requestPermission()` be called on iOS Safari?
- [ ] In a `DOMContentLoaded` handler
- [ ] Anywhere, as long as the page is HTTPS
- [x] Inside a user-gesture handler such as a click, before other awaits
- [ ] Inside the `deviceorientation` listener
> The prompt needs transient user activation. On load there is none, and the listener never
> fires before permission, so the click handler is the only place that works.
```

## Practice

1. Build a spirit level: show `beta` and `gamma` as a bubble, smoothed with `lowPass(0.15)`,
   with an "Enable sensors" button that works on iOS.
2. Write a shake detector over `devicemotion` that requires three peaks above 15 m/s² within
   600 ms, and test the counting logic with an array of fake samples in Node.
3. Make the compass helper return `null` when `webkitCompassAccuracy` is worse than 30
   degrees, and show a calibration hint.

## Quick revision {#quick-revision}

- `deviceorientation`: `alpha` (0–360, z), `beta` (−180–180, x), `gamma` (−90–90, y),
  `absolute`.
- `devicemotion`: `acceleration`, `accelerationIncludingGravity` (m/s²), `rotationRate`
  (deg/s), `interval` (ms); fires at a fixed rate.
- Axes are fixed to the device; remap with `screen.orientation.angle`.
- Compass: `deviceorientationabsolute` (Chromium) or `webkitCompassHeading` (iOS);
  heading ≈ `360 - alpha` when flat.
- Gates: HTTPS; iOS `requestPermission()` from a click; Permissions Policy
  `accelerometer`/`gyroscope`/`magnetometer` for iframes; reduced precision; hidden tabs
  get nothing.
- Smooth with a low-pass filter, handle angle wrap-around, render in `requestAnimationFrame`.
- Generic Sensor API (`AbsoluteOrientationSensor` etc.) is Chromium-only.

## Key takeaways {#key-takeaways}

- Orientation says how the device is held; motion says how it is moving.
- The three angles are relative to the device, not the screen, and wrap at their limits.
- Most "it doesn't work" bugs are gating: insecure origin, missing iOS permission from a
  gesture, or an iframe without `allow`.
- Sensor data is sensitive, which is why browsers restrict and round it.
- Treat sensor input as noisy: filter it, render once per frame, and always offer a
  non-motion fallback.
