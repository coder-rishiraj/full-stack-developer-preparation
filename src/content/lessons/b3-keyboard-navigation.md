---
summary: Many people use the web without a mouse — with a keyboard, a switch device or voice control that emulates keys. This lesson explains the keyboard conventions browsers and users expect, how to make custom controls keyboard-operable, and how composite widgets like tabs, menus and toolbars use roving tabindex to stay one tab stop.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the keyboard conventions for links, buttons, form controls and composite widgets
  - Implement keyboard activation for a custom control and explain why each key event is used
  - Design a page's tab stops with skip links, logical order and no keyboard traps
  - Implement roving tabindex for a toolbar or tab list and compare it with aria-activedescendant
---

## Introduction

Keyboard access is the foundation most other assistive technology stands on. People with
tremors or limited hand movement use a keyboard or a **switch device** that sends `Tab` and
`Enter`; blind users drive screen readers almost entirely through keys; voice control software
such as Dragon or Voice Control often works by sending key presses; and many power users simply
prefer the keyboard. If a feature works only with a mouse, all of them are locked out.

WCAG 2.1.1 (Keyboard, Level A) puts it plainly: all functionality must be operable through a
keyboard interface, without requiring specific timings. Native HTML controls already meet it.
The problems appear when a team builds its own controls — a `<div>` dropdown, a drag-and-drop
board, a custom tab bar — and must recreate the keyboard behaviour users expect.

This lesson covers the conventions, how to implement them correctly, and the **roving
tabindex** technique that composite widgets use.

## Before you start

- [[b3-keyboard-events]] — `keydown`, `keyup`, `event.key` and `event.code`.
- [[b3-focus-management]] — focus, `tabindex` and `focus()`; this lesson builds on
  [[b3-tabindex]] and [[b3-programmatic-focus]].
- [[b3-a11y-roles]] — composite widget roles such as `tablist` and `toolbar`.

## The intuition

A keyboard user experiences a page as a **sequence of stops**. `Tab` goes forward, `Shift+Tab`
goes back. A good page has few, meaningful stops in reading order. Within a stop, other keys
do the work: `Enter` follows a link, `Space` toggles a checkbox, arrow keys move inside a group.

Think of tabs between widgets as moving between rooms and arrow keys as moving within a room.
A radio group with ten options is one room: you `Tab` in, arrow to the option you want, and
`Tab` out. If every option were its own tab stop, reaching the submit button would take ten
extra presses. That division — Tab between widgets, arrows within them — is the core
convention of keyboard navigation on the web.

## The conventions users expect

The **ARIA Authoring Practices Guide (APG)** documents the expected keys for each widget
pattern, following desktop operating-system conventions. The most important:

| Control | Keys |
|---|---|
| Link | `Enter` activates |
| Button | `Enter` activates on key down; `Space` activates on key up |
| Checkbox | `Space` toggles |
| Radio group | Arrow keys move **and select**; one tab stop for the group |
| `<select>` | Arrows change option; `Alt+Down` (Windows) or `Space` opens the list |
| Tabs (`tablist`) | Left/Right arrows move between tabs; `Home`/`End` to first/last |
| Menu / menubar | Arrows move; `Enter`/`Space` activate; `Escape` closes and returns focus |
| Listbox, tree, grid | Arrows move; type-ahead jumps to the first matching item |
| Dialog | `Escape` closes; focus is contained ([[b3-focus-trap]]) |
| Slider | Arrows ±1 step; `Page Up`/`Page Down` larger steps; `Home`/`End` min/max |

Native elements implement their rows automatically. Notice the button detail: `Enter` fires
`click` on key down and repeats if held, while `Space` fires on key up and can be cancelled by
moving away. Custom buttons should match it closely enough that users notice no difference.

Two platform details catch teams out. On macOS, Safari does not move to links with `Tab` by
default (the user must enable it or use `Option+Tab`). And screen readers in browse mode
intercept most letter keys and arrows for their own navigation, so page key handlers do not
see them unless the user is in focus mode or the element is a widget the screen reader passes
keys to ([[b3-screen-reader-browser]]).

## Making a custom control keyboard-operable

The best custom button is a `<button>` with custom styles. When the element really cannot be
a native control, it needs three additions: a role, a tab stop and key handling.

```html title="custom-toggle.html"
<span id="star" role="button" tabindex="0" aria-pressed="false">Star</span>
<p id="log"></p>

<script>
  const star = document.querySelector('#star');
  const log = document.querySelector('#log');

  function toggle() {
    const pressed = star.getAttribute('aria-pressed') === 'true';
    star.setAttribute('aria-pressed', String(!pressed));
    log.textContent = pressed ? 'Unstarred' : 'Starred';
  }

  star.addEventListener('click', toggle); // mouse, touch, and screen reader activation
  star.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      toggle();
    }
    if (e.key === ' ') e.preventDefault(); // stop the page from scrolling
  });
  star.addEventListener('keyup', (e) => {
    if (e.key === ' ') toggle(); // native buttons activate Space on key up
  });
</script>
```

Each part has a reason. `role="button"` and `aria-pressed` give the tree a toggle button with
a state. `tabindex="0"` makes it a tab stop. The `click` listener is the main entry point
because screen readers in browse mode activate elements by dispatching a click, not by
sending `Enter`. `Enter` is handled on `keydown`; `Space` is prevented on `keydown` (otherwise
the page scrolls) and acted on at `keyup`. Comparing the native `<button>` version, which is a
single `click` listener, shows the cost of not using native elements.

Some rules for key handlers in general:

- **Use `event.key`** (`'Enter'`, `' '`, `'ArrowDown'`, `'Escape'`), not the deprecated
  `keyCode`. Use `event.code` only for physical key positions, such as game controls.
- **Ignore key events during IME composition.** When `event.isComposing` is true, a user
  typing Japanese or Chinese is confirming a candidate with `Enter`; do not submit the form.
- **Do not hijack browser and screen reader shortcuts.** Single-character shortcuts must be
  remappable or disableable, or active only when a component has focus (WCAG 2.1.4). Avoid
  overriding `Ctrl+F`, `Ctrl+L` and similar.
- **Check modifiers.** A handler for `ArrowRight` should usually ignore `Alt`, `Ctrl` or
  `Meta` combinations, which belong to the browser or operating system.
- **`accesskey` is unreliable.** Its modifier keys differ per browser and platform and clash
  with assistive technology shortcuts. Use visible, documented shortcuts instead.

## Designing the tab sequence

The page-level work is about the order and number of tab stops.

**Logical order.** Tab order follows DOM order ([[b3-tabindex]]). If the visual order
differs because of CSS grid placement, `order` or absolute positioning, the user's focus jumps
around the screen, failing WCAG 2.4.3 (Focus Order). Fix the source order.

**Skip links.** A site header with forty navigation links means forty presses before the
content. WCAG 2.4.1 (Bypass Blocks) asks for a way to skip repeated blocks; the classic
solution is a link that is the first tab stop and becomes visible on focus:

```html title="Skip link"
<a class="skip-link" href="#main">Skip to main content</a>
<header>…forty links…</header>
<main id="main" tabindex="-1">…</main>

<style>
  .skip-link { position: absolute; transform: translateY(-120%); }
  .skip-link:focus { transform: none; }
</style>
```

Following an in-page link moves the sequential focus starting point to the target in all
current browsers; the `tabindex="-1"` on `<main>` makes the element itself receive focus,
which some screen readers need in order to start reading there. Landmarks (`<main>`, `<nav>`)
give screen reader users a second way to skip.

**No keyboard traps.** WCAG 2.1.2 requires that focus can always leave a component using
standard keys. Embedded maps, code editors and video players are the usual offenders: an
editor that captures `Tab` for indentation must offer an escape (CodeMirror and Monaco use
`Escape` followed by `Tab`, or a toggle).

**Hidden but focusable content.** Collapsed menus moved off-screen, closed accordions with
only `height: 0`, and carousels with off-screen slides all leave invisible tab stops. Hide
them with `display: none`, `hidden` or `inert`.

**Composite widgets are one stop.** A toolbar of twelve buttons, a tab list, a menu, a grid:
each should cost the user one `Tab`, with arrows inside. That is what roving tabindex
provides.

## Roving Tabindex {#b3-roving-tabindex}

**Roving tabindex** is a technique for making a group of focusable items — tabs, toolbar
buttons, menu items, grid cells, radio-like options — behave as a single tab stop. Exactly one
item in the group has `tabindex="0"`; all others have `tabindex="-1"`. Arrow keys move focus
between items, and as focus moves, the `0` "roves" to the newly focused item. `Tab` therefore
enters the group at the item that was last active and leaves it in one press.

### Why it exists

Without it, a twelve-button toolbar adds twelve tab stops between the user and whatever comes
next. With it, the toolbar is one stop, and the arrow keys do the fine movement, matching how
native radio groups and operating-system toolbars behave. It also means the group *remembers*
its position: tab away from the third tab and back, and you return to the third tab.

### The state at each step

For a toolbar with Bold, Italic, Underline and Link, starting with Bold active:

| Action | Bold | Italic | Underline | Link | Focus |
|---|---|---|---|---|---|
| Initial | 0 | -1 | -1 | -1 | (outside) |
| `Tab` into toolbar | 0 | -1 | -1 | -1 | Bold |
| `ArrowRight` | -1 | 0 | -1 | -1 | Italic |
| `ArrowRight` | -1 | -1 | 0 | -1 | Underline |
| `End` | -1 | -1 | -1 | 0 | Link |
| `ArrowRight` (wrap) | 0 | -1 | -1 | -1 | Bold |
| `Tab` out, then `Shift+Tab` back | 0 | -1 | -1 | -1 | Bold |

### Choosing the next index

The key-to-index logic is pure and worth isolating so it can be tested:

```js title="roving-index.js"
// Returns the index to focus next, or null if the key is not handled.
// orientation decides which arrows apply; wrap decides whether the ends loop.
function nextIndex(key, current, count, { orientation = 'horizontal', wrap = true } = {}) {
  const prev = orientation === 'horizontal' ? 'ArrowLeft' : 'ArrowUp';
  const next = orientation === 'horizontal' ? 'ArrowRight' : 'ArrowDown';
  switch (key) {
    case next:
      return current + 1 < count ? current + 1 : wrap ? 0 : current;
    case prev:
      return current > 0 ? current - 1 : wrap ? count - 1 : current;
    case 'Home':
      return 0;
    case 'End':
      return count - 1;
    default:
      return null;
  }
}

const keys = ['ArrowRight', 'ArrowRight', 'End', 'ArrowRight', 'ArrowLeft', 'ArrowDown', 'Home'];
let i = 0;
for (const key of keys) {
  const n = nextIndex(key, i, 4);
  console.log(`${key.padEnd(10)} ${i} -> ${n === null ? 'ignored' : n}`);
  if (n !== null) i = n;
}
console.log('no wrap at end:', nextIndex('ArrowRight', 3, 4, { wrap: false }));
console.log('vertical list :', nextIndex('ArrowDown', 1, 4, { orientation: 'vertical' }));
```

```output
ArrowRight 0 -> 1
ArrowRight 1 -> 2
End        2 -> 3
ArrowRight 3 -> 0
ArrowLeft  0 -> 3
ArrowDown  3 -> ignored
Home       3 -> 0
no wrap at end: 3
vertical list : 2
```

`ArrowDown` is ignored for a horizontal toolbar so it can fall through to the page (or to an
open submenu). Returning `null` rather than the current index lets the caller decide not to
call `preventDefault`, so keys the widget does not use keep their normal behaviour. Whether
the ends wrap is a design choice: APG recommends wrapping for tabs and toolbars as optional,
and not wrapping for some menus and grids.

### Wiring it to the DOM

```js title="roving-toolbar.js"
function rovingToolbar(toolbar) {
  const items = [...toolbar.querySelectorAll('button')];
  let active = items.findIndex((b) => b.tabIndex === 0);
  if (active < 0) active = 0;
  items.forEach((b, i) => (b.tabIndex = i === active ? 0 : -1));

  function moveTo(index) {
    items[active].tabIndex = -1;
    items[index].tabIndex = 0;
    items[index].focus();
    active = index;
  }

  toolbar.addEventListener('keydown', (e) => {
    if (e.altKey || e.ctrlKey || e.metaKey) return;
    const n = nextIndex(e.key, active, items.length); // from roving-index.js
    if (n === null) return;
    e.preventDefault(); // stop arrow keys scrolling the page
    moveTo(n);
  });

  // A click also makes the clicked item the roving stop.
  toolbar.addEventListener('focusin', (e) => {
    const i = items.indexOf(e.target);
    if (i >= 0 && i !== active) {
      items[active].tabIndex = -1;
      e.target.tabIndex = 0;
      active = i;
    }
  });
}

rovingToolbar(document.querySelector('[role="toolbar"]'));
```

This fragment uses `nextIndex` from the previous block and expects markup such as
`<div role="toolbar" aria-label="Formatting">` with buttons inside. The `focusin` handler
matters: without it, clicking Underline and then tabbing away and back would land on the old
roving item. Disabled items are usually skipped by arrow navigation in menus but kept focusable
(with `aria-disabled`) in toolbars, so users can discover them — APG leaves this to the
author.

For **tabs**, the same mechanism applies, with two additions: the selected tab carries
`aria-selected="true"` and controls a `role="tabpanel"`, and the team chooses between
**automatic activation** (arrow keys also select the tab, good when panels render instantly)
and **manual activation** (arrows only move focus; `Enter` or `Space` selects, better when
switching panels is slow).

### The alternative: `aria-activedescendant`

Roving tabindex moves real DOM focus. The other technique keeps DOM focus on a container (or
on a text input, for a combobox) and points `aria-activedescendant` at the id of the
"virtually focused" child. The browser tells assistive technology that the referenced child
is active, and CSS highlights it.

| | Roving tabindex | `aria-activedescendant` |
|---|---|---|
| DOM focus | moves to each item | stays on container or input |
| Screen reader support | very consistent | good, with more variation between screen readers |
| Scrolling into view | automatic via `focus()` | your code (`scrollIntoView`) |
| `:focus-visible` styling | works per item | needs a class for the active item |
| Best for | toolbars, tabs, menus, radio-like groups | comboboxes (focus must stay in the text input), large virtualised listboxes |

Use roving tabindex by default. Use `aria-activedescendant` when DOM focus cannot leave an
element — the combobox is the canonical case, since the user keeps typing while arrowing
through suggestions. With either, the active item needs an id and must be in the DOM; a
virtualised list must render the active row.

## In real systems

UI libraries such as Radix, React Aria and Headless UI implement roving focus once and reuse
it for menus, tabs, radio groups and toolbars. React Aria's `useFocusManager` and Radix's
`RovingFocusGroup` are examples. Large data grids add two-dimensional roving (arrow keys in
both axes, `Ctrl+Home` to the first cell) and switch between navigation mode and editing mode
when the user presses `Enter` in a cell.

Applications with heavy keyboard use (email clients, issue trackers) add single-key shortcuts
(`j`/`k`, `c` for compose). Accessible ones scope them to a focused list or let users turn them
off, and publish them in a `?` help dialog.

## Trade-offs and alternatives

Native controls give keyboard behaviour for free; every custom widget is a commitment to
reproduce and test it. Roving tabindex reduces tab stops but hides items from users who only
know `Tab`; the widget's role tells screen reader users that arrows work, but sighted keyboard
users rely on convention and visible focus. A small group (two or three buttons) can simply be
separate tab stops.

## Common mistakes

- **Click handlers on `<div>`s with no key support.** Mouse-only. Use `<button>` or add
  role, `tabindex="0"`, `Enter` and `Space`.
- **Handling only `keydown` for Space without `preventDefault`.** The page scrolls under the
  user.
- **Using `keyCode` or `which`.** Deprecated; use `event.key`.
- **Every item in a composite widget is a tab stop.** Use roving tabindex.
- **Forgetting to update the roving `0` on click.** Tab returns to a stale item.
- **Arrow keys handled with modifiers.** `Alt+ArrowLeft` is "back" in many browsers.
- **Off-screen focusable content** in closed menus and carousels.
- **Submitting on `Enter` during IME composition.** Check `event.isComposing`.

## Interview perspective

**"How would you make a custom dropdown keyboard-accessible?"** Mention the role pattern
(button + listbox, or combobox), one tab stop, arrows to move, `Enter`/`Space` to select,
`Escape` to close and return focus, type-ahead, and roving tabindex or
`aria-activedescendant`. Then say you would use a native `<select>` or a vetted library if you
could.

**"What is roving tabindex and why use it?"** One item at `0`, the rest `-1`, arrows move both
focus and the `0`. It turns a composite widget into one tab stop that remembers position.

**"Roving tabindex or aria-activedescendant for a combobox?"** `aria-activedescendant`,
because focus must stay in the text input while the user types.

**"A custom button works for sighted keyboard users but does nothing for a screen reader user
in browse mode. Why?"** The action is probably wired only to `keydown`. In browse mode the
screen reader intercepts Enter and activates the element by dispatching `click`, so put the
action in a `click` listener.

## Practice

1. Turn a row of four `<button>`s into a `role="toolbar"` with roving tabindex and verify
   with only the keyboard that it is one tab stop.
2. Build tabs with manual activation: arrows move focus, `Enter` and `Space` select.
3. Add type-ahead to a listbox: typing "ca" moves to the first option starting with "ca";
   the buffer resets after 500 ms.
4. Audit a page with only the keyboard: count tab stops before the main content, and add a
   skip link.

```quiz
Q: In a roving tabindex group of five tabs, how many elements have `tabindex="0"` at any time?
- [ ] All five
- [x] Exactly one
- [ ] None; arrows move focus without tabindex
> One item holds `0` so Tab enters the group there; the others hold `-1` so Tab skips them
> but script can still focus them when the user presses an arrow key.
```

```quiz
Q: Why should a custom button's action run in a `click` listener rather than only in a `keydown` listener for Enter?
- [ ] `keydown` does not fire for Enter
- [x] Mouse, touch and screen reader activation in browse mode all dispatch `click`, not key events
- [ ] `click` fires before `keydown`, so it is faster
> Screen readers in browse mode intercept keys and activate the element by sending a click.
> Key handlers are added on top for keyboard users; the click listener is the common path.
```

```quiz
Q: Which situation calls for `aria-activedescendant` rather than roving tabindex?
- [ ] A formatting toolbar
- [ ] A row of tabs
- [x] An autocomplete combobox where the user keeps typing while choosing suggestions
> In a combobox, DOM focus must stay in the text input so typing keeps working.
> `aria-activedescendant` tells assistive technology which option is active without moving
> focus.
```

## Quick revision {#quick-revision}

- WCAG 2.1.1: everything operable by keyboard; 2.1.2: no keyboard trap; 2.4.1: bypass blocks;
  2.4.3: logical focus order; 2.1.4: character shortcuts remappable or scoped.
- Tab/Shift+Tab move between widgets; arrows move within composite widgets.
- Buttons: Enter on keydown, Space on keyup; links: Enter; checkbox: Space; radios: arrows.
- Custom control = role + `tabindex="0"` + `click` handler + Enter/Space keys +
  `preventDefault` on Space keydown.
- Use `event.key`; skip `isComposing` events; ignore modified arrows; avoid `accesskey`.
- Skip link first in DOM, visible on focus, target `<main tabindex="-1">`.
- Hide closed content with `display: none`/`hidden`/`inert`, not off-screen positioning.
- Roving tabindex: one `0`, rest `-1`; arrows, Home, End move focus and the `0`; update on
  click via `focusin`; optional wrapping.
- `aria-activedescendant`: focus stays on container/input; use for comboboxes.
- Tabs: automatic vs manual activation.

## Key takeaways {#key-takeaways}

- Keyboard access underpins screen readers, switch devices and voice control, so a
  mouse-only feature excludes many users at once.
- Follow established key conventions; users bring expectations from native controls.
- Put actions in `click` handlers and add key handling on top, matching native button timing.
- Keep tab stops few and in reading order, with skip links and no traps.
- Roving tabindex makes a composite widget one tab stop that remembers its position;
  `aria-activedescendant` is the alternative when focus must stay put.
