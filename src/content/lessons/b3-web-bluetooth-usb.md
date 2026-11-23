---
summary: Web Bluetooth and WebUSB let a web page talk directly to nearby hardware — heart-rate straps, microcontrollers, printers — after the user picks the device in a browser chooser. This overview explains the connection model, the security design and where the APIs are (and are not) available.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the chooser-based permission model and why there is no device enumeration
  - Trace the Web Bluetooth path from `requestDevice` to a characteristic notification
  - Trace the WebUSB path from `requestDevice` through `open`, `claimInterface` and transfers
  - Parse binary device data with `DataView`
  - Decide when Web Bluetooth, WebUSB, WebHID or Web Serial fits, given browser support
---

## Introduction

For most of the web's history, talking to hardware meant installing something: a native app,
a driver, or a browser plugin. A fitness site could not read your chest strap; a
microcontroller tutorial needed a desktop IDE to flash a board. **Web Bluetooth** and
**WebUSB** remove that step. With them, a page can connect to a Bluetooth Low Energy device
or a USB device, exchange bytes with it, and show the result — no install.

The obvious danger is that a malicious page could scan for and control your devices. Both
APIs answer it the same way: the page never sees a list of devices. It asks the browser for
*a kind of* device, the browser shows a **chooser** dialog, and only the device the user
picks is handed to the page. That design, plus HTTPS, a user-gesture requirement and
blocklists, is what makes the APIs acceptable to ship.

They ship only in Chromium-based browsers (Chrome, Edge, Opera, Samsung Internet). Firefox
and Safari have declined to implement them, citing security and privacy concerns. That fact
shapes every product decision about them, so it comes up again below.

> [!NOTE] Browser code was not run here
> Talking to hardware needs a real device and a Chromium browser. The device code below
> follows the specifications and Chrome documentation and was not executed for this lesson.
> The byte-parsing and filtering helpers were run with Node, and their output is shown.

## Before you start

- [[b1-promises]] and [[b1-async-await]] — every step of a connection is asynchronous.
- [[b3-permissions-api]] and [[b3-permissions-policy]] — how permissions persist and how
  iframes are allowed in.
- [[b3-dom-events]] — notifications and disconnects arrive as events.
- Typed arrays: device data arrives as an `ArrayBuffer` wrapped in a `DataView`.

## The intuition

Think of a hotel front desk. A guest (the page) cannot walk the corridors trying doors. They
ask the desk, "I need a heart-rate monitor." The desk (the browser) shows the *owner* of the
devices (the user) a list of matching ones; the owner picks one, and the desk hands the guest
a key to that single room. The key can be remembered for later visits, and the owner can
revoke it at any time. The guest never learns what else is in the building.

## The shared security model

Both APIs follow the same rules, which is worth learning once:

| Rule | Why |
|---|---|
| Secure context (HTTPS or `localhost`) only | stops network attackers injecting device code |
| `requestDevice` needs transient user activation (a click) | no surprise prompts |
| The user picks the device in a browser chooser | the page cannot enumerate or fingerprint devices |
| Filters say which devices may appear in the chooser | the user sees only relevant devices |
| Blocklists hide dangerous services or interfaces | e.g. security keys, keyboards |
| Permissions Policy features `bluetooth` and `usb` | cross-origin iframes need `allow` |
| Granted devices can be listed later with `getDevices()` | reconnect without a new prompt |

```mermaid title="Chooser-based access"
sequenceDiagram
  participant U as User
  participant P as Page
  participant B as Browser
  participant D as Device
  U->>P: clicks "Connect"
  P->>B: requestDevice(filters)
  B->>U: chooser with matching devices
  U->>B: picks one
  B->>P: device object
  P->>D: connect / open
  D-->>P: data
```

If the user cancels the chooser, the promise rejects with a `NotFoundError` DOMException.
Treat that as a normal outcome, not a bug.

## Web Bluetooth

Web Bluetooth speaks **Bluetooth Low Energy (BLE)** using the **Generic Attribute Profile
(GATT)**. Classic Bluetooth (audio headsets, serial-port profiles) is not supported. GATT
organises a device as a small tree:

- a **service** is a group of related features, identified by a UUID — for example the
  standard `heart_rate` service (`0x180D`) or `battery_service` (`0x180F`);
- a **characteristic** is one value inside a service — `heart_rate_measurement` (`0x2A37`)
  or `battery_level` (`0x2A19`) — which can be read, written, or subscribed to for
  notifications.

Here is the full path to live heart-rate readings:

```js title="heart-rate.js"
async function connectHeartRate() {
  // 1. Chooser: only devices advertising the heart-rate service are listed.
  const device = await navigator.bluetooth.requestDevice({
    filters: [{ services: ['heart_rate'] }],
    optionalServices: ['battery_service'],  // other services we may use later
  });
  device.addEventListener('gattserverdisconnected', () => console.log('disconnected'));

  // 2. Connect to the device's GATT server, then walk the tree.
  const server = await device.gatt.connect();
  const service = await server.getPrimaryService('heart_rate');
  const characteristic = await service.getCharacteristic('heart_rate_measurement');

  // 3. Subscribe: the device pushes a value roughly once per second.
  characteristic.addEventListener('characteristicvaluechanged', (event) => {
    console.log(parseHeartRate(event.target.value));
  });
  await characteristic.startNotifications();
}

document.querySelector('#connect').addEventListener('click', () => {
  connectHeartRate().catch((err) => console.log(err.name, err.message));
});
```

Read it step by step. `requestDevice` must run from the click and shows the chooser; the
`filters` limit what appears, and **`optionalServices` is required for any service you did
not filter on** — accessing an unlisted service later throws a `SecurityError`. If you
really want every nearby device, `acceptAllDevices: true` exists, but you must still list
`optionalServices`. `gatt.connect()` establishes the radio link, which can take a second or
fail if the device is out of range. Notifications are cheaper than polling with
`readValue()`, because the device sends data only when it changes.

The value arrives as a `DataView`, and its layout is defined by the Bluetooth specification
for that characteristic. For heart rate, the first byte is a set of flags; bit 0 says
whether the beats-per-minute value is one byte or two (little-endian):

```js title="parse-heart-rate.js"
// Parse a Bluetooth "Heart Rate Measurement" characteristic value (0x2A37).
function parseHeartRate(view) {
  const flags = view.getUint8(0);
  const is16Bit = (flags & 0x01) !== 0;      // bit 0: value format
  const bpm = is16Bit ? view.getUint16(1, /* littleEndian */ true) : view.getUint8(1);
  const contactBits = (flags >> 1) & 0x03;   // bits 1-2: sensor contact status
  const contact = contactBits === 0x03 ? 'yes' : contactBits === 0x02 ? 'no' : 'unknown';
  return { bpm, contact };
}

// Fake notifications as a device would send them.
const samples = [
  new Uint8Array([0x00, 72]),             // 8-bit value, contact not supported
  new Uint8Array([0x06, 81]),             // 8-bit value, contact detected
  new Uint8Array([0x01, 0x2c, 0x01]),     // 16-bit value 0x012c = 300
];
for (const bytes of samples) {
  console.log(parseHeartRate(new DataView(bytes.buffer)));
}
```

```output
{ bpm: 72, contact: 'unknown' }
{ bpm: 81, contact: 'yes' }
{ bpm: 300, contact: 'unknown' }
```

The third sample shows why the endianness argument matters: bytes `2c 01` read
little-endian are `0x012c` = 300; read big-endian they would be 11,265. Most Bluetooth
values are little-endian, and forgetting the `true` flag is a classic bug.

Writing is symmetrical: `characteristic.writeValueWithResponse(bytes)` sends bytes and waits
for the device to acknowledge; `writeValueWithoutResponse` is faster but unconfirmed.

**Blocklist and limits.** Chrome keeps a public GATT blocklist of services and
characteristics a page may never touch (for example the FIDO security-key service, and
some writable configuration values). Platform support also varies: Chrome supports Web
Bluetooth on ChromeOS, Android, macOS and Windows 10 or later, while Linux support has
historically been partial. `navigator.bluetooth.getDevices()` and advertisement scanning
(`requestLEScan`) have long been behind flags, so most apps ask the user to pick the device
again after a reload.

## WebUSB

WebUSB gives a page raw access to a USB device's **interfaces** and **endpoints**. It suits
devices that have no standard operating-system driver the page could use instead —
microcontroller boards, lab instruments, custom hardware — and whose firmware is written
with the web in mind.

USB has its own tree. A device has **configurations** (usually one); a configuration has
**interfaces** (functions such as "data" or "debug"); each interface has **endpoints**,
numbered one-way channels for **bulk**, **interrupt** or **isochronous** transfers. Every
device also has endpoint 0 for **control transfers**, small request/response commands.

```js title="usb.js"
async function connectBoard() {
  const device = await navigator.usb.requestDevice({
    filters: [{ vendorId: 0x2341 }],          // only this maker's boards in the chooser
  });

  await device.open();                         // start a session
  if (device.configuration === null) await device.selectConfiguration(1);
  await device.claimInterface(2);              // take exclusive use of interface 2

  // Control transfer: a vendor-specific command defined by the firmware.
  await device.controlTransferOut({
    requestType: 'class', recipient: 'interface', request: 0x22, value: 0x01, index: 2,
  });

  await device.transferOut(4, new TextEncoder().encode('hello'));  // bulk OUT, endpoint 4
  const result = await device.transferIn(5, 64);                    // bulk IN, up to 64 bytes
  console.log(result.status, new TextDecoder().decode(result.data));
}
```

The order matters. `open()` starts a session; `selectConfiguration` picks the active
configuration; `claimInterface` fails with a `NetworkError` if the operating system or
another program already uses that interface; only then can you transfer. Interface and
endpoint numbers come from the device's descriptors (`device.configuration.interfaces`),
not from guesswork — the numbers above are an example for a particular board.

Filters work by matching fields such as `vendorId`, `productId`, `classCode` and
`serialNumber`. A device appears in the chooser if it matches *any* filter, and within a
filter *all* given fields must match:

```js title="filters.js"
function hex(n, width) { return '0x' + n.toString(16).padStart(width, '0'); }

const filters = [{ vendorId: 0x2341 }, { vendorId: 0x239a, productId: 0x8022 }];
function matches(device, filter) {
  return Object.entries(filter).every(([k, v]) => device[k] === v);
}
const devices = [
  { name: 'Board A', vendorId: 0x2341, productId: 0x0043 },
  { name: 'Board B', vendorId: 0x239a, productId: 0x8022 },
  { name: 'Mouse',   vendorId: 0x046d, productId: 0xc077 },
];
for (const d of devices) {
  const shown = filters.some((f) => matches(d, f));
  console.log(d.name, hex(d.vendorId, 4), hex(d.productId, 4), shown ? 'listed' : 'hidden');
}
```

```output
Board A 0x2341 0x0043 listed
Board B 0x239a 0x8022 listed
Mouse 0x046d 0xc077 hidden
```

This simulation models the chooser's rule only; the real browser also hides blocked
devices.

**Protected interfaces.** Chrome refuses to let pages claim interfaces of classes the
operating system should own — audio, video, HID (keyboards, mice), mass storage, smart card,
wireless controllers and a few others — so a page cannot read keystrokes or a USB stick
through WebUSB. A device may also opt out entirely. On Windows, an interface usually needs
the WinUSB driver for the browser to reach it; on Linux, udev rules must give the user
access to the device node.

Unlike Web Bluetooth, `navigator.usb.getDevices()` is available and returns devices the
user already granted, and `navigator.usb` fires `connect` and `disconnect` events as granted
devices are plugged and unplugged. WebUSB is also available in dedicated workers in Chrome,
which keeps heavy transfer loops off the main thread.

## The wider family

| API | Talks to | Typical use |
|---|---|---|
| Web Bluetooth | BLE GATT devices | fitness sensors, toys, beacons, smart lights |
| WebUSB | raw USB interfaces | microcontroller flashing, custom instruments |
| WebHID | HID devices (`navigator.hid`) | game controllers, macro pads, specialised input |
| Web Serial | serial ports, including USB-serial adapters (`navigator.serial`) | Arduino-style boards, GPS, 3D printers |

If a board shows up as a serial port, Web Serial is simpler than WebUSB because the OS
driver keeps working. If a device is HID, WebUSB cannot claim it; WebHID is the route. All
four share the chooser model and are Chromium-only.

## In real systems

- **Firmware flashing**: projects such as microcontroller web flashers use WebUSB or Web
  Serial so users update a board from a page.
- **Fitness and health dashboards** read standard BLE heart-rate and cycling sensors.
- **Education** platforms program robots and boards from the browser on Chromebooks, where
  installing software is restricted.
- **Point-of-sale and kiosks** reach receipt printers and scanners in a controlled Chrome
  deployment.

## Trade-offs and alternatives

The advantage is zero install and instant updates. The cost is reach: no Firefox, no Safari
and therefore no iOS browsers at all, since every iOS browser uses WebKit. A product that
must work on iPhones needs a native app (or a native companion) regardless. Other costs:
connection steps are slow and can fail at each stage, a reload loses the Bluetooth
connection, and device protocols are binary formats you must parse carefully.

Use these APIs for Chromium-heavy audiences (desktop, Android, ChromeOS), for developer
tools, and as a progressive enhancement with a clear "use Chrome or Edge" message elsewhere.
Always feature-detect: `'bluetooth' in navigator`, `'usb' in navigator`.

## Common mistakes

> [!MISTAKE] Forgetting `optionalServices`
> Filtering on one service and then calling `getPrimaryService` for another throws a
> `SecurityError`. List every extra service up front.

- **Calling `requestDevice` on load.** It needs a user gesture; put it in a click handler.
- **Treating a cancelled chooser as an error.** `NotFoundError` usually means the user
  closed it; return quietly.
- **Wrong endianness.** Pass `true` to `getUint16` for little-endian protocol fields.
- **Assuming the connection lasts.** Handle `gattserverdisconnected` and USB `disconnect`;
  offer a reconnect button.
- **Trying to read a keyboard or USB drive with WebUSB.** Those classes are protected; use
  WebHID or the File System Access API as appropriate.
- **Embedding in an iframe without `allow="bluetooth"` or `allow="usb"`.**

## Interview perspective

> [!INTERVIEW] "How can a web page safely talk to USB devices?"
> Describe the chooser: no enumeration, user picks one device, filters narrow the list,
> HTTPS and a gesture are required, protected classes and blocklists are excluded,
> Permissions Policy governs iframes, and grants can be revoked. Then mention the cost — it
> is Chromium-only — and when Web Serial or WebHID is the better fit.

```quiz
Q: Why does Web Bluetooth not offer a function that lists all nearby devices to the page?
- [ ] BLE hardware cannot scan for devices
- [x] Listing devices would let any site fingerprint or target users; the browser chooser exposes only the device the user picks
- [ ] Scanning is too slow to run in JavaScript
- [ ] The Bluetooth specification forbids scanning
> BLE scanning is routine for the OS. The API withholds it deliberately: the user's choice in
> the chooser is the permission, and the page learns about one device only.
```

```quiz
Q: A page calls `device.claimInterface(0)` on a USB keyboard and it fails. Why?
- [ ] `claimInterface` must be called before `open`
- [ ] Keyboards need `selectConfiguration(2)`
- [x] HID is a protected interface class that WebUSB will not let pages claim
- [ ] WebUSB only works with bulk endpoints
> Chrome blocks classes like HID, audio and mass storage so pages cannot capture keystrokes
> or files. `open` must come first, but that is not the cause here; WebHID is the API for HID.
```

## Practice

1. Extend `parseHeartRate` to read the optional energy-expended and RR-interval fields
   (flag bits 3 and 4) and test it with hand-built byte arrays in Node.
2. Write a `connectWithRetry(device, attempts)` helper that retries `gatt.connect()` with
   exponential backoff and stops when the user disconnects.
3. Design the UI for a USB flasher that degrades gracefully: what does a Safari user see?

## Quick revision {#quick-revision}

- Chooser model: `requestDevice({ filters })` from a click, HTTPS only; no enumeration.
- Bluetooth: BLE GATT only; device → `gatt.connect()` → service → characteristic →
  `readValue` / `writeValueWithResponse` / `startNotifications` +
  `characteristicvaluechanged`.
- Extra services must be in `optionalServices`; GATT blocklist applies.
- USB: `open` → `selectConfiguration` → `claimInterface` → `controlTransferIn/Out`,
  `transferIn/Out` on endpoint numbers from descriptors.
- Protected USB classes: HID, audio, video, mass storage, smart card and others.
- `navigator.usb.getDevices()`, `connect`/`disconnect` events; WebUSB works in workers.
- Permissions Policy: `bluetooth`, `usb`. Chromium-only; feature-detect.
- Related: WebHID, Web Serial.

## Key takeaways {#key-takeaways}

- The user's choice in a browser chooser is the permission; pages never see other devices.
- Web Bluetooth is a GATT tree of services and characteristics; WebUSB is a tree of
  configurations, interfaces and endpoints.
- Device data is binary: parse it with `DataView` and the right endianness.
- Protected classes and blocklists keep keyboards, drives and security keys out of reach.
- Only Chromium browsers ship these APIs, so plan a fallback for Firefox, Safari and iOS.
