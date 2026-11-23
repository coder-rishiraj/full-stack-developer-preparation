---
summary: The `screen` object describes the display the browser window is on — its size, the space left after taskbars, its colour depth and its orientation. You will learn what each property measures, how it differs from the window and viewport sizes, and why responsive layouts should rarely read it.
difficulty: beginner
minutes: 25
objectives:
  - Distinguish screen size, available screen size, window size and viewport size
  - Explain the CSS pixel and how devicePixelRatio relates screen values to physical pixels
  - Use screen.orientation to read and react to orientation changes
  - Choose media queries or viewport measurements over screen values for layout decisions
---

## Introduction

A web page sometimes needs to know about the physical display it is shown on: how large it is, whether it is in portrait or landscape, how many colours it can show. Where should a popup window open so it fits on screen? Is this a phone held sideways? Should a video player offer a higher resolution? The browser answers such questions through `window.screen`, a read-only `Screen` object describing **the display the window is currently on**.

The `screen` object is easy to misuse. Its numbers are often not what beginners expect — they are not the size of the browser window, not the size of the page, and on high-density displays not the number of physical pixels. This lesson explains each measurement, compares it with the other size APIs, and shows where `screen` is the right tool and where it is not.

The examples here read live browser values, so they were not run for this lesson; typical values are given as examples, not exact output.

## Before you start

- [[b3-window-object]] — `screen` is a property of `window`, alongside `innerWidth`, `outerWidth` and `devicePixelRatio`.
- [[b3-window-properties]] — the window size and position properties this lesson compares against.
- Basic CSS media queries, such as `@media (max-width: 600px)`.

## The intuition

Think of nested rectangles. The outermost is the **screen**: the whole monitor or phone display. Inside it, the operating system reserves strips for a taskbar, dock or status bar; what is left is the **available screen**. Inside that sits the **browser window**, including tabs and toolbars. Inside the window is the **viewport**, the area where the page is drawn. Each rectangle has its own API, and mixing them up is the source of most bugs with `screen`.

| Rectangle | Width / height | Measures |
|---|---|---|
| Screen | `screen.width`, `screen.height` | The whole display |
| Available screen | `screen.availWidth`, `screen.availHeight` | Display minus OS taskbars and docks |
| Browser window | `window.outerWidth`, `window.outerHeight` | The window including browser UI |
| Viewport | `window.innerWidth`, `window.innerHeight` | Page drawing area, including scrollbars |
| Layout viewport without scrollbars | `document.documentElement.clientWidth` | What CSS layout uses for width |

## The properties

`screen.width` and `screen.height` give the display size in **CSS pixels**. A CSS pixel is the unit of CSS and the DOM, not a hardware pixel. On a laptop whose panel has 2880 physical pixels across and a scale factor of 2, `screen.width` is 1440. The ratio between the two is `window.devicePixelRatio` (2 in that example; it is a property of `window`, not of `screen`). Multiply to estimate physical pixels: `screen.width * devicePixelRatio`. Browser zoom changes `devicePixelRatio` and, in most browsers, the screen values too, because zooming makes each CSS pixel larger.

`screen.availWidth` and `screen.availHeight` subtract space that the operating system keeps for itself. On a Windows laptop with a 48-pixel taskbar at the bottom, `availHeight` is 48 less than `height`. They are what you need when positioning a window you open so that it is not hidden under the taskbar. `screen.availLeft` and `screen.availTop` (non-standard but widely supported) give the top-left corner of that area, which can be non-zero on multi-monitor setups.

`screen.colorDepth` and `screen.pixelDepth` report bits per pixel. The spec now requires both to return 24 in practice, so they rarely carry information. To ask whether a display supports a wide colour gamut or HDR, use the media queries `(color-gamut: p3)` and `(dynamic-range: high)`.

`screen.orientation` is a `ScreenOrientation` object, covered next.

```js title="screen-report.js"
console.log(`screen      ${screen.width} x ${screen.height}`);
console.log(`available   ${screen.availWidth} x ${screen.availHeight}`);
console.log(`window      ${outerWidth} x ${outerHeight}`);
console.log(`viewport    ${innerWidth} x ${innerHeight}`);
console.log(`dpr         ${devicePixelRatio}`);
console.log(`orientation ${screen.orientation.type} (${screen.orientation.angle} deg)`);
```

On a 1440 x 900 laptop display with a dock at the bottom and a maximised browser, you might see `screen 1440 x 900`, `available 1440 x 875`, a window of the same size as the available area, and a viewport noticeably shorter because of the tab strip and toolbar. Run it in DevTools on your own machine; then drag the window to a second monitor and run it again — the `screen` values change, because they describe the display the window is on now.

## Orientation

`screen.orientation.type` is one of `'portrait-primary'`, `'portrait-secondary'`, `'landscape-primary'` or `'landscape-secondary'` ("secondary" means rotated 180 degrees from the primary). `screen.orientation.angle` is the rotation in degrees from the device's natural orientation: 0, 90, 180 or 270. On most phones the natural orientation is portrait; on most tablets and all laptops it is landscape, so the same angle can mean different things on different devices. Prefer `type` when you mean "portrait or landscape".

The object fires a `change` event when orientation changes:

```js title="orientation-change.js"
screen.orientation.addEventListener('change', () => {
  const landscape = screen.orientation.type.startsWith('landscape');
  document.body.classList.toggle('landscape', landscape);
});
```

`screen.orientation.lock('landscape')` asks the browser to fix the orientation — useful for games and video. It returns a promise and is restricted: browsers generally only allow it in fullscreen mode (after `element.requestFullscreen()`), it is mainly supported on mobile, and desktop browsers reject it with a `NotSupportedError`. Always catch the rejection. Before `ScreenOrientation` existed, pages used `window.orientation` and the `orientationchange` event; both are deprecated.

## Screen versus media queries

For layout, the question is almost never "how large is the monitor?" but "how much space does my page have?". A user with a 2560-pixel-wide monitor may have the browser in a 700-pixel-wide window beside their editor. Code that reads `screen.width > 1200` and renders a desktop layout will overflow. That is why responsive design uses viewport-based CSS media queries, which also update automatically as the window resizes:

```js title="match-media.js"
// Ask the same question CSS asks, and react when the answer changes.
const narrow = window.matchMedia('(max-width: 600px)');
function apply() {
  document.body.dataset.layout = narrow.matches ? 'compact' : 'full';
}
narrow.addEventListener('change', apply);
apply();
```

Use `screen` for questions that really concern the display: centring a popup with `window.open` features, choosing a video resolution, deciding whether a fullscreen presentation fits. For the size of an element, use [[b3-resize-observer]].

> [!IMPORTANT] Screen size is not device type
> Phones, tablets and laptops overlap in screen size, and desktop users resize windows. Detect capabilities instead: `(pointer: coarse)` for touch-first input, `(hover: hover)` for devices that can hover, viewport width for layout.

## How it works internally

The browser asks the operating system for the geometry of the display containing most of the window and converts it to CSS pixels using the current scale factor and zoom. The values update when the window moves to another monitor or the display settings change. With multiple monitors, `screen` only ever describes one of them. The Window Management API (Chromium-based browsers, behind a permission prompt) adds `screen.isExtended` and `window.getScreenDetails()` for apps such as slide presenters that need every display.

## Privacy

Screen measurements are a classic **fingerprinting** signal: combined with other values, an unusual resolution helps identify a user across sites without cookies. Privacy-focused configurations, such as Firefox with `privacy.resistFingerprinting` and the Tor Browser, report the viewport size as the screen size, or round values. Code must therefore tolerate `screen.width` equalling `innerWidth`, and should not use screen values for security decisions.

## Common mistakes

- **Using `screen.width` for responsive layout.** It ignores the window size. Use media queries, `innerWidth` or `clientWidth`.
- **Treating `screen.width` as physical pixels.** It is in CSS pixels; multiply by `devicePixelRatio` for an approximate hardware count.
- **Looking for `screen.devicePixelRatio`.** It does not exist; the property lives on `window`.
- **Assuming orientation angle 0 means portrait.** It means "natural orientation", which is landscape on many devices.
- **Calling `screen.orientation.lock()` without fullscreen or without a `catch`.** It rejects on most desktops and outside fullscreen.

## Interview perspective

A typical question is "What is the difference between `screen.width`, `window.outerWidth`, `window.innerWidth` and `document.documentElement.clientWidth`?". Draw the nested rectangles, mention that the inner width includes the scrollbar while `clientWidth` does not, and note that all are CSS pixels. A follow-up is "How would you detect mobile?": a strong answer rejects screen-size sniffing and user-agent sniffing in favour of feature and media queries.

```quiz
Q: A user's monitor is 2560 CSS pixels wide, but their browser window is 800 pixels wide. What does `screen.width` return?
- [ ] 800
- [x] 2560
- [ ] 2560 multiplied by devicePixelRatio
- [ ] The width of the page content
> `screen.width` describes the display, not the window, which is exactly why it is a poor basis for layout. It is already in CSS pixels, so it is not multiplied by the device pixel ratio.
```

```quiz
Q: Which is the best way to switch to a compact layout when the page has little horizontal space?
- [ ] `if (screen.width < 600)` on load
- [ ] `if (screen.availWidth < 600)` on load
- [x] `matchMedia('(max-width: 600px)')` with a change listener
- [ ] Checking `navigator.userAgent` for "Mobile"
> The media query measures the viewport and fires `change` when the window is resized. Screen values ignore window size, and user-agent sniffing guesses at device type rather than measuring the space available.
```

## Practice

1. Run the `screen-report.js` snippet with the window maximised, then half-width, then zoomed to 150 %. Record which values changed each time and explain why.
2. Write a function that opens a 600 x 400 popup centred on the available screen area using `screen.availLeft`, `availTop`, `availWidth` and `availHeight`.
3. Build a video player setting that picks 720p, 1080p or 4K from `screen.width * devicePixelRatio`, and explain why this is a reasonable use of `screen` whereas layout is not.

## Quick revision {#quick-revision}

- `screen` = the display the window is on (read-only, CSS pixels). Changes when the window moves to another monitor.
- `width`/`height`: whole display. `availWidth`/`availHeight`: minus OS taskbar/dock. `availLeft`/`availTop`: origin of that area.
- Nested rectangles: screen ⊃ available ⊃ window (`outerWidth`) ⊃ viewport (`innerWidth`, includes scrollbar) ⊃ `clientWidth`.
- Physical pixels ≈ CSS pixels × `window.devicePixelRatio`; zoom changes the ratio.
- `colorDepth`/`pixelDepth`: effectively always 24; use `color-gamut` / `dynamic-range` media queries.
- `screen.orientation`: `type`, `angle` (relative to natural orientation), `change` event, `lock()` (fullscreen, mostly mobile, may reject).
- Layout: media queries / `matchMedia` / ResizeObserver, not `screen`. Screen values are fingerprinting data and may be spoofed.

## Key takeaways {#key-takeaways}

- `screen` describes the monitor, not the window or the page; confusing those rectangles is the main source of bugs.
- All values are CSS pixels; `devicePixelRatio` connects them to hardware pixels.
- Orientation is best read from `screen.orientation.type` and observed with its `change` event.
- Responsive design should measure the viewport with media queries; reserve `screen` for display-level decisions such as popup placement or media resolution.
- Because screen data aids fingerprinting, some browsers deliberately report less precise values.
