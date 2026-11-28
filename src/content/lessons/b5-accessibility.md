---
summary: Web accessibility means building interfaces that people with disabilities can perceive, operate and understand, using whatever device or assistive technology they rely on. You will learn the WCAG framework, the most common barriers and how CSS creates or removes them — especially visible focus and Windows forced-colors mode.
difficulty: beginner
minutes: 45
objectives:
  - Explain who accessibility serves and how WCAG's POUR principles and A/AA/AAA levels structure the requirements
  - Check text and component colour contrast against the WCAG AA ratios
  - Design focus indicators with :focus-visible that are visible, unobscured and survive forced-colors mode
  - Adapt a component for forced-colors mode using system colours and the forced-colors media query
  - Plan an accessibility test pass that combines automated tools, keyboard-only use and a screen reader
---

## Introduction

**Accessibility** (often shortened to **a11y** — "a", eleven letters, "y") is the practice of making software usable by people with disabilities. That covers a wide range of people: blind users with screen readers, low-vision users who zoom to 400% or use high-contrast themes, people who cannot use a mouse and navigate by keyboard, switch or voice, deaf users who need captions, people with cognitive or learning disabilities who need clear language and predictable interfaces, and people with vestibular disorders who are made ill by large motion. The World Health Organization estimates that about 1.3 billion people — roughly one in six — live with a significant disability, and many more have temporary or situational limits: a broken wrist, glare on a phone, a noisy train.

For an engineer accessibility matters for three concrete reasons. It is a **legal requirement** in many places: the Americans with Disabilities Act is applied to websites by US courts, and the European Accessibility Act has applied to many consumer products and services in the EU since June 2025, with standards that reference WCAG. It is a **quality** issue: accessible interfaces — clear focus, good contrast, keyboard support, readable forms — are better for everyone. And it is far **cheaper to build in** than to retrofit, because most barriers come from early decisions such as which element to use or which colours to pick.

This lesson gives you the framework (WCAG), the main categories of barriers and then two CSS-specific topics in depth: focus styles and forced-colors mode. Element choice is covered in [[b5-semantic-html]] and ARIA in [[b5-aria]].

## Before you start

- **Semantic HTML** — accessibility starts with the right elements. See [[b5-semantic-html]].
- **The cascade and selectors** — you will write pseudo-classes and media queries. See [[b5-cascade]] and [[b5-media-queries]].
- **Colour in CSS** — see [[b5-color]].

## The intuition

Think of a building. Stairs work for many people; a ramp works for those people and also for wheelchair users, parents with pushchairs and couriers with trolleys. A building designed with ramps from the start costs little extra; adding one later means breaking concrete. Web accessibility is the same: barriers are design and engineering decisions, and the "ramp" — a real button, a visible focus ring, sufficient contrast — helps far more people than the group it was aimed at.

The analogy stops at one point. A building has a few entrances; a web page has hundreds of interactive parts, and each can be a barrier. One unlabelled button in a checkout flow blocks the whole purchase. Accessibility is a property of every component, not a feature you add to the page.

## WCAG: the shared standard

The **Web Content Accessibility Guidelines (WCAG)** from the W3C are the reference most laws and company policies point to. The current version is **WCAG 2.2** (October 2023); 2.1 (2018) is still the version many regulations cite, and 2.2 is backward compatible with it. WCAG is organised around four principles, remembered as **POUR**:

| Principle | Meaning | Examples of success criteria |
|---|---|---|
| Perceivable | Users can perceive the content with at least one sense | Text alternatives for images, captions, contrast, content that reflows at 400% zoom |
| Operable | Users can operate every control | Everything works by keyboard, no keyboard traps, visible focus, enough time, no flashing |
| Understandable | Content and behaviour are predictable and clear | Labels and instructions, error identification, consistent navigation, page language set |
| Robust | Content works with current and future assistive technology | Valid names, roles and states for every component |

Each **success criterion** is testable and has a level: **A** (minimum), **AA** (the usual legal and contractual target) and **AAA** (enhanced, not expected for whole sites). When a company says it "conforms to WCAG 2.2 AA", it means every A and AA criterion is met on every page.

### Colour contrast

Contrast is one of the most frequently failed criteria and one of the easiest to check. WCAG defines a **contrast ratio** from the relative luminance of two colours, ranging from 1:1 (identical) to 21:1 (black on white).

| Content | AA minimum | AAA |
|---|---|---|
| Normal text | 4.5:1 | 7:1 |
| Large text (at least 24px regular, or about 18.7px bold) | 3:1 | 4.5:1 |
| UI components and meaningful graphics: borders of inputs, icons, focus indicators, chart lines (1.4.11) | 3:1 | — |

The ratio is computed like this, and it is short enough to run yourself:

```js title="contrast.js"
// Relative luminance per WCAG 2.x, from an sRGB hex colour.
function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((c) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

for (const fg of ['#767676', '#777777', '#999999']) {
  const ratio = contrast(fg, '#ffffff');
  console.log(fg, 'on white:', ratio.toFixed(2), ratio >= 4.5 ? 'passes AA' : 'fails AA');
}
```

```output
#767676 on white: 4.54 passes AA
#777777 on white: 4.48 fails AA
#999999 on white: 2.85 fails AA
```

The output shows how sharp the threshold is: `#767676` is the lightest neutral grey that passes on white, and one step lighter fails. The light grey placeholder and caption text common in modern designs (`#999`) fails clearly. Contrast is also why colour must never be the *only* signal: a red border on an invalid field is invisible to many colour-blind users unless it comes with text or an icon (criterion 1.4.1, Use of Color).

### Other barriers worth knowing

Beyond contrast, the barriers that appear again and again in audits are: controls not reachable or operable by keyboard; missing or invisible focus; images without text alternatives; form fields without labels; content that breaks when text is enlarged or the viewport is 320 CSS pixels wide (reflow, 1.4.10); disabled zoom (`user-scalable=no` in the viewport meta tag — never do this); autoplaying media and large motion (respect [[b5-prefers-reduced-motion]]); and touch targets that are too small (WCAG 2.2 adds 2.5.8, at least 24 by 24 CSS pixels or sufficient spacing, at AA).

## Focus styles {#b5-focus-styles}

A **focus style** is the visual indicator that shows which element currently receives keyboard input. When a keyboard user presses Tab, focus moves to the next link, button or field; the focus indicator is their equivalent of the mouse pointer. Without it they are navigating blind: they cannot tell which button Enter will press. WCAG 2.4.7 (Focus Visible, level AA) requires a visible indicator for every keyboard-operable element.

### The default ring and why people remove it

Browsers draw a default focus ring, usually an `outline`. Designers often dislike it because it appears when a mouse user clicks a button, and so the most common accessibility bug in CSS is this:

```css title="The bug"
/* Removes focus visibility for everyone, including keyboard users */
*:focus { outline: none; }
```

The correct fix for "the ring shows on mouse clicks" is not to remove focus styles but to use the right pseudo-class.

### :focus versus :focus-visible

`:focus` matches whenever an element has focus, however it got there. `:focus-visible` matches when the browser's heuristics decide a focus indicator *should* be shown. In current browsers (Chrome 86+, Firefox 85+, Safari 15.4+), the heuristics are roughly: focus that arrives by keyboard shows it; clicking a button with a mouse does not; focusing a text input shows it however it was focused, because the user needs to know where typing goes; and when script calls `focus()`, the indicator follows whether the previous focus was visible. Details are in [[b3-focus-visible]].

```css title="A robust focus style"
/* Remove the default ring only where a custom one replaces it */
:where(a, button, input, select, textarea, [tabindex]):focus-visible {
  outline: 3px solid var(--focus-color, #1a5fd6);
  outline-offset: 2px;
}

/* Inputs on a dark header need a ring that contrasts with that background */
.site-header :focus-visible {
  --focus-color: #ffd23f;
}
```

Several decisions are encoded here. **`outline` is preferred over `box-shadow` or `border`**: outline does not affect layout, so it does not shift content when it appears; it follows `border-radius` in all current browsers; and it remains visible in forced-colors mode, whereas `box-shadow` is removed there (explained in the next section). **`outline-offset`** separates the ring from the element so it contrasts with the surrounding background rather than the element's own fill. The colour comes from a custom property so it can be adjusted on dark surfaces — the indicator must contrast at least 3:1 with adjacent colours to satisfy 1.4.11. `:where()` keeps specificity at zero so component styles can override it easily (see [[b5-is-where]]).

### What makes a focus indicator good

WCAG 2.2 adds two criteria that turn "visible" into something measurable:

- **2.4.11 Focus Not Obscured (Minimum), AA.** The focused element must not be entirely hidden by author content such as a sticky header, cookie banner or chat widget. A common cause is a fixed header covering the element the browser scrolled to. The fix is `scroll-padding-top` on the scroll container (often `html`) equal to the header height, so scrolling into view leaves room.
- **2.4.13 Focus Appearance, AAA.** The indicator should have an area at least as large as a 2 CSS pixel perimeter around the element and 3:1 contrast between focused and unfocused states. It is AAA, but it is a good design target: a 2–3px solid outline meets it.

```css title="Keeping focused elements clear of a sticky header"
html { scroll-padding-top: 5rem; }   /* height of the sticky header plus a gap */
```

Two more practical points. Do not rely on a colour change of the element alone — a button turning slightly darker on focus often fails 3:1 against its unfocused state. And remember `:focus-within`, which matches an element when it or any descendant has focus; it is useful for highlighting a whole card or search bar when its input is focused, in addition to (not instead of) the input's own indicator.

> [!WARNING] Focus management is a separate job
> Focus styles make focus *visible*; they do not decide *where* focus goes. Opening a dialog, deleting a list item or changing route all require moving focus deliberately with script. See [[b3-focus-management]] and [[b3-focus-trap]].

## forced-colors {#b5-forced-colors}

**Forced colors mode** is an operating-system setting in which the user chooses a small palette — for example white text on black, with yellow links — and the browser overrides author colours to use that palette everywhere. Its main implementation is Windows **Contrast themes** (called High Contrast Mode before Windows 11), used by many people with low vision, light sensitivity or migraines, and by people who need very high contrast to read at all. The CSS media feature `forced-colors` lets you detect the mode, and the `forced-color-adjust` property lets you opt specific elements out.

### What the browser changes

When forced colors are active (Chromium-based browsers and Firefox on Windows; Safari does not implement the mode), the browser replaces the computed values of colour properties with **system colours** from the user's theme. The CSS Color Adjustment specification lists the affected properties: `color`, `background-color`, `border-color`, `outline-color`, `text-decoration-color`, `column-rule-color`, `caret-color`, `accent-color`, `scrollbar-color`, and SVG `fill` and `stroke`. It also forces `box-shadow` and `text-shadow` to `none`, and `color-scheme` to light or dark to match the theme. Text keeps a solid backplate behind it so that background images do not reduce readability.

The consequences for a typical design are predictable once you know the rules:

- **Information conveyed only by background colour disappears.** A selected tab shown by a blue background, a toggle whose on state is a filled colour, a progress bar drawn with `background-color` — all become the same system colour.
- **Box-shadow focus rings vanish.** A focus indicator built from `box-shadow` alone becomes invisible; one built from `outline` gets the theme's colour and survives. This is the main reason to use outlines for focus.
- **Borderless buttons lose their shape.** If a button is distinguished from text only by its background colour, it becomes plain text. A transparent border solves this, because the border colour is forced to a visible system colour while staying invisible in normal mode.

```css title="Transparent borders and outlines that appear in forced colors"
.button {
  background: #1a5fd6;
  color: white;
  border: 2px solid transparent;   /* invisible normally, drawn in forced colors */
}

.card:focus-visible {
  box-shadow: 0 0 0 3px #1a5fd6;    /* the designed ring, dropped in forced colors */
  outline: 3px solid transparent;  /* becomes a visible ring in forced colors */
}
```

The transparent outline is a well-known trick. In normal mode it draws nothing and the box-shadow is the visible ring; in forced colors the box-shadow is removed and the outline's colour is forced to a visible system colour, so keyboard users still see focus.

### Detecting the mode and using system colours

When you need more than the defaults, use the media query and the CSS **system colour keywords**, which resolve to the user's chosen palette:

```css title="Restoring a selected state in forced colors"
.tab[aria-selected="true"] {
  background: #e8f0fe;
  color: #174ea6;
}

@media (forced-colors: active) {
  .tab[aria-selected="true"] {
    /* Highlight/HighlightText are the user's selection colours */
    background: Highlight;
    color: HighlightText;
  }

  .icon {
    /* Monochrome SVG icons should follow the text colour */
    fill: currentColor;
  }
}
```

| Keyword | Meaning |
|---|---|
| `Canvas` / `CanvasText` | Page background and normal text |
| `LinkText` / `VisitedText` | Links |
| `ButtonFace` / `ButtonText` / `ButtonBorder` | Button background, text and border |
| `Field` / `FieldText` | Input background and text |
| `Highlight` / `HighlightText` | Selected items |
| `GrayText` | Disabled text |
| `Mark` / `MarkText`, `SelectedItem` / `SelectedItemText`, `AccentColor` / `AccentColorText` | Newer keywords from CSS Color 4; check support before relying on them |

Use system colour pairs together (`ButtonFace` with `ButtonText`) so the user's contrast choices are preserved. Do not try to restore your brand colours in forced colors mode — the user chose their palette for a reason.

### Opting out with forced-color-adjust

`forced-color-adjust: none` tells the browser not to force colours on an element and its descendants. It exists for content where the colours *are* the information: a colour picker swatch, a map, a chart legend, a product photo's colour options. Use it narrowly; applying it to a whole component removes the user's protection. The value `preserve-parent-color` (newer, mainly for SVG) makes `currentColor`-style inheritance follow the parent's forced colour.

The older Microsoft-only `-ms-high-contrast` media query and property belonged to Internet Explorer and legacy Edge; they are deprecated and replaced by `forced-colors` and `forced-color-adjust`. A related but different feature is `prefers-contrast: more`, which signals that the user wants higher contrast without forcing a palette — macOS and iOS "Increase contrast" settings report it — and it is matched alongside `forced-colors: active` on Windows. You can use it to strengthen borders and darken muted text while keeping your own colours.

### Testing forced colors

On Windows, turn on a Contrast theme in Settings, Accessibility, Contrast themes. On any desktop, Chrome and Edge DevTools can emulate it: open the Rendering panel and set "Emulate CSS media feature forced-colors" to active. Check focus indicators, selected and checked states, icons, button boundaries and any status shown by colour. This lesson describes these tools from their documentation; the snippets above were not run in a forced-colors browser here.

## In real systems

Teams that ship accessible products treat it as part of the definition of done. Design systems encode contrast-checked colour tokens, a single shared focus style and accessible base components, so product code inherits them ([[b5-design-systems]]). Continuous integration runs axe-core through Testing Library or Playwright to catch missing names and contrast failures automatically ([[b4-accessibility-testing]]). Automated tools find perhaps a third of WCAG issues, so teams add manual checks: tab through every new flow without a mouse, zoom to 200% and 400%, try a Contrast theme, and run a short screen reader pass with VoiceOver or NVDA. Larger organisations publish an accessibility statement and commission audits, and they include disabled users in research.

## Trade-offs and alternatives

The cost of accessibility is mainly attention and testing time, and it is lowest when built in from the design stage. Some design ideas have to change: very low-contrast "elegant" greys, focus rings removed for aesthetics, icon-only buttons without labels, and motion-heavy transitions. Overlay products that claim to fix accessibility with a script added to the page do not repair underlying markup, frequently interfere with users' own assistive technology, and have themselves been the subject of complaints; they are not an alternative to fixing the code. A separate "accessible version" of a site tends to fall out of date and is discouraged.

## Common mistakes

- **`outline: none` without a replacement.** Keyboard users lose their place. Use `:focus-visible` and style it.
- **Focus rings built only from `box-shadow`.** Invisible in forced colors. Add a transparent outline or use outline.
- **Low-contrast text and placeholders.** Check against 4.5:1; light grey on white usually fails.
- **State shown only by colour.** Add text, an icon, an underline or a border.
- **Sticky headers covering focused elements.** Use `scroll-padding-top`.
- **Disabling zoom.** Never set `maximum-scale=1` or `user-scalable=no`.
- **Testing only with an automated checker.** Add keyboard, zoom, forced-colors and screen reader checks.

## Interview perspective

**"What is WCAG and which level do you target?"** Explain POUR, the A/AA/AAA levels, and that AA (2.1 or 2.2) is the usual legal and contractual target.

**"A designer wants to remove the focus ring. What do you say?"** Explain who needs it, propose `:focus-visible` so mouse clicks on buttons show no ring, and offer a styled outline that matches the brand and meets 3:1.

**"How do you test accessibility?"** Automated (axe in CI), keyboard-only walkthrough, zoom and reflow, forced colors, a screen reader smoke test, and users with disabilities in research. Strong answers mention that automation catches only a fraction.

**"What happens to your CSS in Windows high contrast?"** Colours are replaced with system colours, shadows are removed, and information carried only by background colour or shadows is lost; fix with borders, outlines, system colour keywords and `@media (forced-colors: active)`.

## Practice

1. Run the contrast script on your project's text and border colours against their backgrounds and list every failure.
2. Tab through a page you built. Note any element where you cannot see focus, where focus is hidden by a fixed element, or where the order is confusing. Fix each.
3. Emulate forced colors in DevTools and check a tab component, a toggle switch and your primary button. Fix any state that disappears.

```quiz
Q: Why is `outline` generally better than `box-shadow` for a focus indicator?
- [ ] Box-shadow cannot follow border-radius
- [x] Outlines stay visible in forced-colors mode, where box-shadow is forced to none, and they do not affect layout
- [ ] Outline is the only property allowed inside :focus-visible
> In forced colors the browser sets `box-shadow` to `none` and replaces outline colours with system colours, so an outline ring survives. Box-shadow does follow rounded corners, and any property works in `:focus-visible`, so the other options are wrong.
```

```quiz
Q: Grey text `#777777` on white measures 4.48:1. At normal body size, does it meet WCAG AA?
- [ ] Yes, it rounds to 4.5:1
- [x] No — AA needs at least 4.5:1 for normal text, and the threshold is not rounded
- [ ] Yes, AA only needs 3:1
> WCAG treats 4.5:1 as a hard threshold. 3:1 applies to large text and UI components, not body text. `#767676` (4.54:1) is the lightest neutral grey that passes on white.
```

```quiz
Q: A toggle shows "on" with a green background and "off" with grey, and nothing else changes. What happens in forced-colors mode?
- [ ] The green and grey are preserved automatically
- [ ] The toggle becomes invisible
- [x] Both backgrounds become the same system colour, so on and off look identical
> Forced colors replace `background-color` with system colours, so a state carried only by background colour is lost. Fix it with a visible thumb position or icon, a border, or `Highlight` in `@media (forced-colors: active)`.
```

## Quick revision {#quick-revision}

- a11y serves blind, low-vision, motor, deaf, cognitive and vestibular users, plus temporary and situational limits.
- WCAG 2.2 (2023); 2.1 still widely cited. POUR: Perceivable, Operable, Understandable, Robust. Target AA.
- Contrast: 4.5:1 text, 3:1 large text (24px or about 18.7px bold), 3:1 UI components and focus indicators. Never colour alone.
- Other common failures: keyboard access, alt text, labels, reflow at 320px, disabled zoom, motion, 24×24 targets (2.2).
- Focus: never `outline: none` without replacement; use `:focus-visible`; outline + `outline-offset`; 3:1 contrast; `scroll-padding-top` for sticky headers (2.4.11 AA); 2.4.13 Focus Appearance is AAA.
- Forced colors: Windows Contrast themes; colours replaced by system colours; `box-shadow`/`text-shadow` removed.
- Fixes: transparent borders/outlines, `@media (forced-colors: active)`, system colours (`Canvas`, `CanvasText`, `ButtonText`, `Highlight`, `HighlightText`, `LinkText`, `GrayText`), `fill: currentColor`.
- `forced-color-adjust: none` only for colour-as-content (swatches, maps). `-ms-high-contrast` is obsolete. `prefers-contrast: more` is a softer signal.
- Test: axe in CI + keyboard + zoom + forced colors emulation + screen reader.

## Key takeaways {#key-takeaways}

- Accessibility is a property of every component, required by law in many markets, and cheapest when designed in.
- WCAG gives testable criteria under four principles; AA is the practical target.
- Contrast and non-colour cues are simple to check and among the most commonly failed criteria.
- A visible, high-contrast, unobscured focus indicator is the keyboard user's cursor; `:focus-visible` with an outline is the standard approach.
- In forced-colors mode the user's palette wins; design so that structure and state survive with borders, outlines and system colours.
- Automated checks are a floor; manual keyboard, zoom, forced-colors and screen reader testing find the rest.
