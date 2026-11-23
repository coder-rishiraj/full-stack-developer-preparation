---
summary: "`navigator.mediaDevices` is the browser's entry point to cameras, microphones and screens. You will learn how to list devices, ask for a camera or microphone stream with `getUserMedia()`, express requirements as constraints, show and stop the stream, and handle every way it can fail."
difficulty: intermediate
minutes: 45
objectives:
  - List available input and output devices with `enumerateDevices()` and explain why labels can be empty
  - Request camera and microphone streams with `getUserMedia()` using `ideal`, `exact` and `deviceId` constraints
  - Display a stream in a `<video>` element and release the hardware correctly
  - Map each `getUserMedia()` error to its cause and a useful message
  - Build a device picker that reacts to devices being plugged in or removed
---

## Introduction

Video calls, voice notes, QR-code scanners, "take a profile photo", live captions — all of them need raw audio or video from the user's hardware. Before 2012 that meant Flash or a native plugin. Today the browser exposes it through the **Media Capture and Streams** specification, centred on one object: **`navigator.mediaDevices`**, an instance of `MediaDevices`.

`MediaDevices` does three jobs. It **lists** devices (`enumerateDevices()`), it **opens** cameras and microphones and hands back a live stream (`getUserMedia()`), and it **notifies** you when the set of devices changes (the `devicechange` event). Screen capture (`getDisplayMedia()`) lives on the same object.

Cameras and microphones are the most sensitive hardware a page can reach, so this is a powerful feature in the full sense of [[b3-permissions-api]]: secure context only, a permission prompt, Permissions Policy for iframes, and a visible recording indicator the page cannot hide.

## Before you start

- [[b3-permissions-api]] — how `camera` and `microphone` permissions are queried and stored.
- [[b1-async-await]] — every method here returns a promise.
- [[b3-https-browser]] — on plain HTTP, `navigator.mediaDevices` is `undefined`.

## The intuition

Think of a recording studio's equipment room. `enumerateDevices()` is the inventory list on the door: it tells you what is inside, but until the studio manager (the user) has let you in once, the list only says "a camera, a microphone" — no brand names. `getUserMedia()` is booking equipment: you describe what you need ("a camera, ideally HD, the one facing me"), the manager approves, and you are handed a live feed. Each piece of equipment you are handed is a **track**; the bundle of tracks is a **stream**. When you are done you must hand each piece back (`track.stop()`), or its light stays on.

## Streams and tracks

Two objects carry media through every API in this area:

- A **`MediaStreamTrack`** is one source of media: one camera's video, or one microphone's audio. Its `kind` is `"video"` or `"audio"`, its `label` names the device, and its `readyState` is `"live"` until it ends.
- A **`MediaStream`** is a container of tracks that should be played together — typically one video and one audio track.

You attach a stream to a `<video>` or `<audio>` element with `element.srcObject = stream`, send it to a peer with WebRTC, record it with `MediaRecorder`, or process it with the Web Audio API or a canvas.

## Listing devices

```js
const devices = await navigator.mediaDevices.enumerateDevices();
for (const d of devices) {
  console.log(d.kind, JSON.stringify(d.label), d.deviceId.slice(0, 8), d.groupId.slice(0, 8));
}
```

Run in a browser (not run here), each entry is a `MediaDeviceInfo` with:

- **`kind`** — `"videoinput"`, `"audioinput"` or `"audiooutput"`.
- **`deviceId`** — an identifier you can pass back in constraints. It is unique to your origin (so sites cannot correlate users by it) and is reset when the user clears site data.
- **`label`** — a human-readable name such as "FaceTime HD Camera".
- **`groupId`** — devices that share a `groupId` are physically one unit, such as a headset's microphone and earpiece.

The catch is privacy. Device lists are a rich fingerprinting signal, so **before the page has been granted camera or microphone access, labels are empty strings**, and browsers may return only one generic entry per kind with an empty `deviceId`. After a successful `getUserMedia()` call, the full list becomes available. The practical consequence: a device picker is something you show *after* the first permission grant, not before it.

### Reacting to plugged-in devices

```js
navigator.mediaDevices.addEventListener('devicechange', async () => {
  const devices = await navigator.mediaDevices.enumerateDevices();
  renderDevicePicker(devices.filter((d) => d.kind === 'videoinput'));
});
```

The `devicechange` event fires when a device is connected or removed (a USB webcam, Bluetooth headphones). Re-enumerate inside the handler; the event carries no list of its own in most browsers.

## getUserMedia() {#b3-getusermedia}

`navigator.mediaDevices.getUserMedia(constraints)` is the method that asks for access to a camera, a microphone or both and, if allowed, resolves to a live `MediaStream`. On first use for an origin it shows a permission prompt; after a grant it opens the hardware directly, and the browser shows a recording indicator for as long as any track is live.

### The minimum

```js
const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: true });

const video = document.querySelector('video');
video.srcObject = stream;
video.muted = true;       // never play your own microphone back to you
video.playsInline = true; // iOS Safari would otherwise go full-screen
await video.play();
```

The **constraints** object names which kinds you want. `true` means "any device of this kind". At least one of `video` and `audio` must be requested; `getUserMedia({})` rejects with a `TypeError`. Muting the preview avoids audio feedback and also satisfies autoplay rules, which allow muted video to play without a user gesture.

Prefer this promise form. The old `navigator.getUserMedia(constraints, success, error)` callback API, often with vendor prefixes, is deprecated.

### Constraints: describing what you need

Instead of `true`, each kind can take an object of **constraints** — properties such as `width`, `height`, `frameRate`, `facingMode`, `deviceId`, `echoCancellation` and `noiseSuppression`. Each property can be given in several strengths:

```js
const stream = await navigator.mediaDevices.getUserMedia({
  video: {
    width: { ideal: 1280 },        // try for 1280; accept something else
    height: { ideal: 720 },
    frameRate: { max: 30 },        // never above 30 fps
    facingMode: 'user',            // a bare value is treated as ideal
  },
  audio: { echoCancellation: true, noiseSuppression: true },
});
```

- A **bare value** or `{ ideal: v }` is a preference. The browser picks the device and settings that come closest, and succeeds even if none matches.
- `{ min: v }`, `{ max: v }` and `{ exact: v }` are **requirements**. If no device can satisfy one, the call rejects with `OverconstrainedError`, whose `constraint` property names the culprit.

The usual advice is to use `ideal` almost everywhere and reserve `exact` for the one case where it is right: choosing a specific device the user picked.

```js
async function openCamera(deviceId) {
  return navigator.mediaDevices.getUserMedia({
    video: deviceId ? { deviceId: { exact: deviceId } } : true,
  });
}
```

`facingMode` selects the front (`"user"`) or back (`"environment"`) camera on phones — a QR scanner wants `{ facingMode: { ideal: 'environment' } }`, which still works on a laptop with only a front camera.

### Finding out what you got

Constraints are negotiated, so read back the result rather than assuming:

```js
const [track] = stream.getVideoTracks();
console.log(track.label, track.getSettings()); // e.g. { width: 1280, height: 720, frameRate: 30, deviceId: '…' }
console.log(navigator.mediaDevices.getSupportedConstraints()); // which property names the browser understands
await track.applyConstraints({ width: { ideal: 640 } }); // change settings on a live track
```

`getSettings()` reports the values actually in force, which is how you learn the real resolution or which `deviceId` was chosen for `true`. `applyConstraints()` changes a live track — useful to drop resolution when the network is poor — without asking for permission again.

### Releasing the hardware

A stream holds the device open until **every track is stopped**. Removing the `<video>` element or setting `srcObject = null` does not turn off the camera light.

```js
function stopStream(stream) {
  for (const track of stream.getTracks()) track.stop();
}
```

After `stop()` a track's `readyState` becomes `"ended"` permanently; to restart, call `getUserMedia()` again (it will not prompt if permission is still granted). Tracks also end on their own if the device is unplugged or the user revokes permission, firing the track's `ended` event — listen for it to update the UI.

### Errors

`getUserMedia()` rejects with a `DOMException` (or `TypeError`) whose **`name`** tells you what went wrong:

| `name` | Typical cause |
|---|---|
| `NotAllowedError` | user or browser denied permission; iframe lacks `allow="camera"`; prompt dismissed in some browsers |
| `NotFoundError` | no device of the requested kind exists |
| `NotReadableError` | device exists but the OS or another app holds it, or a hardware error |
| `OverconstrainedError` | a `min`/`max`/`exact` constraint cannot be met; see `err.constraint` |
| `SecurityError` | media is disabled for the document |
| `AbortError` | some other failure stopped the device from being used |
| `TypeError` | empty constraints, or both kinds `false` |

Translating them into actionable messages is most of the work of a good camera UI. The function below is plain logic, so it runs anywhere:

```js
// Turn a getUserMedia rejection into something a user can act on
function cameraErrorMessage(err) {
  switch (err.name) {
    case 'NotAllowedError':
      return 'Camera access was blocked. Allow it from the address bar and retry.';
    case 'NotFoundError':
      return 'No camera was found. Connect one and retry.';
    case 'NotReadableError':
      return 'The camera is in use by another app. Close it and retry.';
    case 'OverconstrainedError':
      return `No camera supports the requested ${err.constraint}.`;
    default:
      return `Could not start the camera (${err.name}).`;
  }
}

const samples = [
  { name: 'NotAllowedError' },
  { name: 'NotReadableError' },
  { name: 'OverconstrainedError', constraint: 'deviceId' },
  { name: 'AbortError' },
];
for (const e of samples) console.log(cameraErrorMessage(e));
```

```output
Camera access was blocked. Allow it from the address bar and retry.
The camera is in use by another app. Close it and retry.
No camera supports the requested deviceId.
Could not start the camera (AbortError).
```

Note that a user who simply dismisses the prompt may never cause a rejection at all in some browsers — the promise stays pending. Show a "Waiting for permission…" state rather than a spinner with no explanation.

> [!NOTE] Screen capture
> `navigator.mediaDevices.getDisplayMedia({ video: true })` asks the user to pick a screen, window or tab and returns a stream of it. It must be called from a user gesture, always shows the browser's own picker (a page cannot choose the source), and is not supported on most mobile browsers.

## Worked example: a camera preview with device switching

```js
let current = null;

async function start(deviceId) {
  if (current) stopStream(current); // release the old camera before opening another
  try {
    current = await navigator.mediaDevices.getUserMedia({
      video: deviceId ? { deviceId: { exact: deviceId } } : { width: { ideal: 1280 } },
      audio: false,
    });
    const video = document.querySelector('#preview');
    video.srcObject = current;
    await video.play();
    await fillPicker(current.getVideoTracks()[0].getSettings().deviceId);
  } catch (err) {
    document.querySelector('#status').textContent = cameraErrorMessage(err);
  }
}

async function fillPicker(selectedId) {
  // Labels are populated now that permission has been granted
  const cams = (await navigator.mediaDevices.enumerateDevices())
    .filter((d) => d.kind === 'videoinput');
  const select = document.querySelector('#camera');
  select.replaceChildren(...cams.map((c, i) =>
    new Option(c.label || `Camera ${i + 1}`, c.deviceId, false, c.deviceId === selectedId)));
}

document.querySelector('#start').onclick = () => start();
document.querySelector('#camera').onchange = (e) => start(e.target.value);
navigator.mediaDevices.addEventListener('devicechange', () => current && fillPicker());
```

This assumes a page with `#preview`, `#status`, `#start` and a `<select id="camera">`, plus `stopStream` and `cameraErrorMessage` from above; it was not run here. The order of operations is the point: request first, *then* enumerate (so labels exist), stop the old stream before opening a new one (some systems cannot open two cameras at once and would raise `NotReadableError`), and use the settings of the live track to pre-select the device that was actually chosen.

## How it works internally

The page never touches the hardware. `getUserMedia()` sends a request from the renderer to the browser process, which checks the permission store, Permissions Policy and secure context, shows the prompt if needed, then asks the OS media service to open the device. Frames are captured in a separate process (in Chromium, a dedicated audio service and the GPU or video-capture process) and shared with the renderer, which is why a frozen page does not freeze the camera indicator. The browser owns the recording indicator and keeps it on as long as any live track exists.

The OS has its own permission layer: macOS, Windows and mobile systems can deny camera access to the browser as a whole, which surfaces as `NotAllowedError` or `NotReadableError` even with the site permission granted.

## In real systems

Video-conferencing apps open the camera on a "pre-join" screen, show the preview and a device picker, and remember the chosen `deviceId` in local storage — falling back to `ideal` matching if that device is gone. They call `applyConstraints()` to lower resolution under bandwidth pressure, and listen for `devicechange` to follow a user who plugs in a headset mid-call. Identity-verification and document-scanning flows use `facingMode: 'environment'` and high resolution constraints, then grab frames into a canvas.

## Trade-offs and alternatives

For a single photo or recording, `<input type="file" accept="image/*" capture="environment">` opens the native camera app on mobile with **no permission prompt** — the user takes the photo in the OS UI and the page only gets the file. It gives up live preview and custom UI, but it is simpler, works on more devices and asks for less trust. Use `getUserMedia()` when you need a live stream: calls, scanners, real-time effects.

## Common mistakes

- **Enumerating before asking.** Labels are empty and IDs may be blank; request access first.
- **Not stopping tracks.** The camera light stays on and other apps cannot use the device.
- **Using `exact` for resolution.** It fails on devices that do not support that size; use `ideal`.
- **Unmuted self-preview.** Causes feedback and blocks autoplay.
- **Missing `playsinline` on iOS.** The preview jumps to full-screen.
- **Testing in a cross-origin iframe without `allow="camera; microphone"`.** Always `NotAllowedError`.
- **Treating every failure as "permission denied".** `NotReadableError` (device busy) needs a completely different message.

## Interview perspective

**"Walk me through starting a webcam preview."** Secure context, `getUserMedia({ video: true })` from a click, `srcObject`, `muted` + `playsinline`, `play()`, error handling by `name`, and `track.stop()` on teardown.

**"Why are device labels empty?"** Fingerprinting protection: full device info is exposed only after the user has granted media access.

**"`ideal` versus `exact`?"** `ideal` is a preference that never fails the call; `exact`, `min` and `max` are requirements that cause `OverconstrainedError`.

**Follow-up: "How would you switch cameras mid-call?"** Get a new track with `deviceId: { exact }`, swap it in (for WebRTC, `RTCRtpSender.replaceTrack()`), and stop the old track.

## Practice

1. Build a microphone level meter: get an audio-only stream, feed it to an `AnalyserNode` (Web Audio API) and draw the volume. Stop the track when a "Stop" button is pressed.
2. Add a "Back camera" button that requests `facingMode: { exact: 'environment' }` and falls back to `ideal` if it gets `OverconstrainedError`.
3. Unplug a USB camera while the preview is running. Which events fire, and what is the track's `readyState` afterwards?

```quiz
Q: A page removes its `<video>` element after a call ends, but the camera light stays on. Why?
- [ ] The browser keeps the camera on for 60 seconds as a cache
- [x] The stream's tracks were never stopped; the device stays open until every track is stopped
- [ ] `srcObject` must be set to `undefined`, not removed
- [ ] The permission must be revoked to release the device
> A `MediaStreamTrack` owns the device until `track.stop()` is called (or the device
> disappears). Detaching the element only stops displaying frames; capture continues.
```

```quiz
Q: You call `getUserMedia({ video: { width: { exact: 3840 } } })` on a laptop with a 720p webcam. What happens?
- [ ] The browser upscales the video to 3840 pixels wide
- [ ] It succeeds with the closest available width
- [x] It rejects with `OverconstrainedError` and `err.constraint === 'width'`
- [ ] It rejects with `NotFoundError`
> `exact` turns the preference into a requirement. The closest-match behaviour applies only to
> bare values and `ideal`. `NotFoundError` means no camera at all, not an unsatisfiable setting.
```

```quiz
Q: Before any permission grant, `enumerateDevices()` returns entries with empty `label` strings. What is the right fix?
- [ ] Call `enumerateDevices()` again after a short delay
- [ ] Use `groupId` to look up the device name
- [x] Call `getUserMedia()` first; after access is granted, enumeration returns labels
- [ ] Serve the page over HTTP/2
> Labels are hidden to limit fingerprinting until the user has trusted the origin with media
> access. Waiting or using other fields does not reveal them.
```

## Quick revision {#quick-revision}

- `navigator.mediaDevices` (secure context only): `enumerateDevices()`, `getUserMedia()`, `getDisplayMedia()`, `getSupportedConstraints()`, `devicechange` event.
- `MediaDeviceInfo`: `kind` (`videoinput`/`audioinput`/`audiooutput`), `deviceId` (per-origin), `label` (empty until permission), `groupId`.
- `getUserMedia(constraints)` → `MediaStream` of `MediaStreamTrack`s; `{}` or both `false` → `TypeError`.
- Constraints: bare value / `ideal` = preference; `min`/`max`/`exact` = requirement → `OverconstrainedError` (`err.constraint`).
- Pick a device with `deviceId: { exact: id }`; front/back camera with `facingMode: 'user' | 'environment'`.
- Read reality with `track.getSettings()`; change live with `track.applyConstraints()`.
- Show: `video.srcObject = stream`, `muted`, `playsInline`, `play()`. Release: `stream.getTracks().forEach(t => t.stop())`.
- Errors by `name`: `NotAllowedError`, `NotFoundError`, `NotReadableError`, `OverconstrainedError`, `SecurityError`, `AbortError`.
- Iframes need `allow="camera; microphone"`. For one-off photos, `<input type="file" capture>` needs no prompt.

## Key takeaways {#key-takeaways}

- `MediaDevices` lists, opens and watches media hardware; `getUserMedia()` is the gate to cameras and microphones.
- Request access before enumerating, because labels and IDs are hidden until the user grants permission.
- Use `ideal` constraints by default and `exact` only for a user-chosen `deviceId`, then read `getSettings()` to see what you got.
- The device stays on until every track is stopped; teardown code is part of the feature.
- Distinguish error names: denial, missing device and busy device each need a different message.
