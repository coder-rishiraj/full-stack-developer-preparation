---
summary: Focus decides which element receives keyboard input and what a screen reader announces. This lesson explains how the browser tracks focus, how `tabindex` shapes the tab order, how to move focus with `focus()` and `blur()`, how to trap it inside a dialog, and how `:focus-visible` shows it only when it helps.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what focus is, how `document.activeElement` tracks it, and which elements are focusable
  - Predict the tab order produced by `tabindex` values of -1, 0 and positive numbers
  - Move focus programmatically at the right moments and restore it after a dialog closes
  - Implement a focus trap with `<dialog>`, `inert` or a key handler, and choose between them
  - Style focus indicators with `:focus-visible` that meet WCAG requirements
---

## Introduction

At any moment, at most one element in a document has **focus**: it is the element that
receives keyboard input. Type a letter and it goes into the focused text field; press Enter
and the focused button is activated. Keyboard users move focus with `Tab` and `Shift+Tab`;
screen readers announce whatever receives focus; voice control and switch devices drive the
page through it.

Static documents need almost no focus work: links and form controls are focusable, `Tab`
visits them in source order, and the browser draws a ring around the current one. Interactive
applications break this in predictable ways. A modal opens, but focus stays on the button
behind it, so the keyboard user is typing into an invisible page. A list item is deleted while
focused, and focus falls back to the top of the document. A designer removes the focus ring
because it looks ugly after mouse clicks, and keyboard users can no longer see where they are.

**Focus management** is the practice of keeping focus somewhere sensible as the interface
changes. It rests on four tools the browser provides, each taught in its own section:
`tabindex`, the focus trap pattern, `:focus-visible`, and `element.focus()` / `blur()`.

## Before you start

- [[b3-dom-events]] and [[b3-event-bubbling]] — focus changes fire events, some of which do
  not bubble.
- [[b3-focus-events]] — the event details (`focus`, `blur`, `focusin`, `focusout`).
- [[b3-accessibility-tree]] — focus moves are what screen readers announce most reliably.
- Basic CSS selectors and pseudo-classes.

## The intuition

Picture a spotlight on a stage with many actors. Only one actor is lit at a time, and only the
lit actor can respond to the audience. `Tab` moves the spotlight to the next actor in a fixed
running order. Your job as director is to make sure the running order makes sense, that the
spotlight is always visible, and that when a new scene starts (a dialog) the spotlight jumps
to it — and returns to the right actor when the scene ends.

The analogy stops at one point: a mouse click also moves the spotlight, to whatever was
clicked if it is focusable. Focus is shared by all input methods, which is why styling and
moving it must work for mouse, touch and keyboard users at once.

## Focus in the browser

### Focusable and tabbable

Two properties need separating:

- **Focusable** — the element *can* receive focus, by click or by `focus()`.
- **Tabbable** — the element is also part of the **sequential focus navigation order**, the
  order `Tab` visits.

These elements are focusable and tabbable by default:

| Element | Condition |
|---|---|
| `<a>`, `<area>` | with `href` |
| `<button>`, `<input>`, `<select>`, `<textarea>` | not `disabled`; `type="hidden"` inputs are never focusable |
| `<summary>` | the first summary of a `<details>` |
| `<iframe>` | focus passes into the embedded document |
| `<audio>`, `<video>` | with `controls` |
| any element | with `contenteditable` or `tabindex` |
| scroll containers | in Firefox, and in Chrome since version 130, when they contain no focusable child |

Some elements are never focusable while they or an ancestor are `display: none`,
`visibility: hidden`, `inert` or (for form controls) `disabled`. A disabled `<button>` is
skipped by `Tab` and cannot be focused by script. If a disabled control must remain
discoverable — for example to show a tooltip explaining why it is disabled — use
`aria-disabled="true"` and block activation in your handler instead.

Platform settings also change what is tabbable. Safari on macOS, by default, tabs only to
form controls, not links; the user enables "Press Tab to highlight each item" in Safari's
settings, or uses `Option+Tab`. Test keyboard navigation in Safari with that in mind.

### `document.activeElement` and focus events

The browser records the focused element in **`document.activeElement`**. When nothing is
focused it is `document.body` (or `null` in rare cases while there is no body). Inside shadow
DOM, `document.activeElement` is the shadow host and `shadowRoot.activeElement` is the real
element ([[b3-dom-shadow-dom-intro]]). Inside an iframe, the parent sees the `<iframe>` element
as active.

Each focus change fires, in this order: `blur` and `focusout` on the element losing focus,
then `focus` and `focusin` on the element gaining it. `focus` and `blur` **do not bubble**,
so delegation uses `focusin` and `focusout`, which do. Both carry `relatedTarget`, the other
element in the change, which is how you detect "focus left this whole widget":

```js title="Detecting focus leaving a container"
const menu = document.querySelector('#menu');
menu.addEventListener('focusout', (event) => {
  // relatedTarget is where focus is going; null if it left the document or went nowhere.
  if (!menu.contains(event.relatedTarget)) closeMenu();
});
```

The `:focus` pseudo-class matches the focused element; `:focus-within` matches it and all its
ancestors, which is handy for highlighting a whole form row.

### When focus is lost

If the focused element is removed from the DOM, hidden or disabled, focus does not move to a
neighbour. The browser resets it to the document body; the next `Tab` press starts again
from the top of the page (browsers differ slightly about where sequential navigation resumes).
For a screen reader user this is like being teleported to the start of the page. Every
operation that removes the focused element — delete a row, close a popover, swap a
"Load more" button for content — must decide where focus goes next.

## tabindex {#b3-tabindex}

`tabindex` is a global HTML attribute that makes an element focusable and controls whether,
and in what order, it is reached by the `Tab` key. Its value is an integer, and the three
ranges behave completely differently.

### The three ranges

| Value | Focusable by script and click | Reached by `Tab` | Typical use |
|---|---|---|---|
| absent | only if natively focusable | only if natively focusable | default |
| `-1` (any negative) | yes | no | focus targets for script: headings, dialog containers, roving items |
| `0` | yes | yes, in DOM order | custom widgets that must be reachable |
| positive (`1`, `2`…) | yes | yes, **before** all `0` elements | almost never correct |

**`tabindex="-1"`** makes an element focusable without adding it to the tab order. You use it
when script needs to move focus somewhere that is not a control: the main heading after a
route change, an error summary after a failed submit, the container of a dialog. It is also
how roving tabindex removes inactive items from the tab order ([[b3-roving-tabindex]]).

**`tabindex="0"`** puts an element into the tab order at its natural DOM position. A custom
widget built from a `<div role="slider">` needs it, or keyboard users cannot reach it.

**Positive values** create a separate, earlier order. The browser first visits all elements
with positive `tabindex` in ascending numeric order (ties broken by DOM order), and only then
everything with `0` or natively focusable elements, in DOM order. The program below models
that rule with the same data the browser uses:

```js title="tab-order.js"
// Models the sequential focus order: positive tabindex first (ascending, ties in DOM
// order), then tabindex 0 and native controls in DOM order. Negative values are skipped.
const elements = [
  { name: 'logo link', tabindex: 0 },
  { name: 'search', tabindex: 2 },
  { name: 'nav: Docs', tabindex: 0 },
  { name: 'promo banner', tabindex: 1 },
  { name: 'main heading', tabindex: -1 },
  { name: 'subscribe', tabindex: 2 },
  { name: 'footer link', tabindex: 0 },
];

const order = elements
  .map((el, domIndex) => ({ ...el, domIndex }))
  .filter((el) => el.tabindex >= 0)
  .sort((a, b) => {
    const ga = a.tabindex > 0 ? 0 : 1; // group: positive values first
    const gb = b.tabindex > 0 ? 0 : 1;
    if (ga !== gb) return ga - gb;
    if (ga === 0 && a.tabindex !== b.tabindex) return a.tabindex - b.tabindex;
    return a.domIndex - b.domIndex;
  });

order.forEach((el, i) => console.log(`${i + 1}. ${el.name} (tabindex=${el.tabindex})`));
```

```output
1. promo banner (tabindex=1)
2. search (tabindex=2)
3. subscribe (tabindex=2)
4. logo link (tabindex=0)
5. nav: Docs (tabindex=0)
6. footer link (tabindex=0)
```

The promo banner, somewhere in the middle of the page, is visited first; then the footer's
subscribe button jumps ahead of the header's navigation. The heading with `-1` is skipped.
This is why positive `tabindex` is considered an anti-pattern: the order no longer matches the
visual or reading order (failing WCAG 2.4.3, Focus Order), and every new positive value on any
component shifts the order for the whole page. Fix order by fixing DOM order instead.

### Details worth knowing

- **Reading the value.** `element.tabIndex` returns the effective value: `0` for natively
  focusable elements without the attribute, `-1` for others. Note the capital I in the
  property.
- **Order follows the DOM, not the layout.** CSS `order`, `flex-direction: row-reverse`,
  grid placement and absolute positioning change where things appear, not the tab order.
  The CSS `reading-flow` property, shipped in Chrome 137, lets flex and grid containers make
  the focus order follow the visual order; other browsers do not support it yet.
- **Shadow DOM and slots.** A shadow tree is a focus scope: its tabbable elements are visited
  together at the host's position, in the order of the composed (slotted) tree.
- **`tabindex` on non-interactive content.** Making paragraphs or headings tabbable adds
  meaningless stops for keyboard users. Use `-1` if script needs to focus them.
- **`tabindex` does not add a role.** A `<div tabindex="0">` is announced as a generic
  focusable element with no name unless you give it a role and a name.

## Focus Trap Pattern {#b3-focus-trap}

A **focus trap** keeps keyboard focus inside one region — usually a modal dialog — so that
`Tab` and `Shift+Tab` cycle through the dialog's controls and never reach the page behind it.
It exists because a modal is supposed to make the rest of the page unavailable; if focus can
escape, a keyboard user ends up operating controls they cannot see, under an overlay.

A good modal does four things, and the trap is only one of them:

1. **On open**, move focus into the dialog: to the first sensible control, or to the dialog
   or its heading when the first control is destructive or the content is long.
2. **While open**, keep focus inside and make the background inert for screen readers too —
   a screen reader's reading cursor can wander outside a dialog even if `Tab` cannot.
3. **`Escape` closes** the dialog.
4. **On close**, return focus to the element that opened it, usually the trigger button.

Trapping focus in a non-modal element is a bug: WCAG 2.1.2 (No Keyboard Trap) requires that
users can always move focus away using standard keys. A modal with an `Escape` key and a close
button satisfies it; an embedded widget that swallows `Tab` does not.

### Option 1: native `<dialog>` with `showModal()`

The platform now does most of the work. `dialog.showModal()` opens a modal dialog in the
**top layer** and makes everything outside it **inert**: not focusable, not clickable, and
hidden from the accessibility tree. `Escape` closes it (firing a `cancel` event first), and
the dialog focusing steps move focus to the element with `autofocus` inside, or to the first
focusable descendant.

```html title="Native modal dialog"
<button id="open">Delete project</button>

<dialog id="confirm" aria-labelledby="confirm-title">
  <h2 id="confirm-title">Delete project?</h2>
  <p>This removes all 41 files and cannot be undone.</p>
  <form method="dialog">
    <button value="cancel" autofocus>Cancel</button>
    <button value="delete">Delete</button>
  </form>
</dialog>

<script>
  const dialog = document.querySelector('#confirm');
  document.querySelector('#open').addEventListener('click', () => dialog.showModal());
  dialog.addEventListener('close', () => {
    console.log('closed with', dialog.returnValue);
  });
</script>
```

`autofocus` is on Cancel so that a reflexive Enter does not delete anything. The
`method="dialog"` form closes the dialog on submit and sets `returnValue` to the clicked
button's value. Current versions of Chrome, Firefox and Safari return focus to the
previously focused element when a modal dialog closes; if you support older versions, store
`document.activeElement` before `showModal()` and focus it on `close`.

One nuance: the native modal stops `Tab` from reaching the page, but browsers allow focus to
move from the last dialog control to the browser's own UI (address bar) and back. That is
intentional and accessible; it is not an escaped trap.

### Option 2: `inert` on the background

For custom overlays that cannot use `<dialog>` — a slide-in drawer, a full-screen mobile
menu — set the `inert` attribute on everything else. `inert` is supported in all major
browsers (Chrome 102, Firefox 112, Safari 15.5). An inert subtree cannot be focused or
clicked, and is hidden from assistive technology, so the trap is enforced by the browser
rather than by key handling.

```js title="Inert background for a custom drawer"
function openDrawer(drawer, trigger) {
  // The drawer must live outside the inert siblings, e.g. as a direct child of <body>.
  const siblings = [...document.body.children].filter((el) => el !== drawer);
  siblings.forEach((el) => (el.inert = true));
  drawer.hidden = false;
  drawer.querySelector('h2').focus(); // heading has tabindex="-1"

  function close() {
    siblings.forEach((el) => (el.inert = false));
    drawer.hidden = true;
    trigger.focus();
    document.removeEventListener('keydown', onKey);
  }
  function onKey(e) {
    if (e.key === 'Escape') close();
  }
  document.addEventListener('keydown', onKey);
  return close;
}
```

The drawer is a sibling of the inert elements, not a child, because an element cannot opt
out of an inert ancestor. Focus goes to the heading (`tabindex="-1"`) so screen reader users
hear the drawer's title first.

### Option 3: a manual `Tab` loop

Before `inert`, libraries intercepted `Tab` on the first and last tabbable elements:

```js title="Manual focus trap (key handling)"
const TABBABLE =
  'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), ' +
  'select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

function trapTab(container) {
  container.addEventListener('keydown', (e) => {
    if (e.key !== 'Tab') return;
    const items = [...container.querySelectorAll(TABBABLE)].filter(
      (el) => el.getClientRects().length > 0, // skip elements that are not rendered
    );
    if (items.length === 0) return e.preventDefault();
    const first = items[0];
    const last = items[items.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  });
}
```

It works for the keyboard, but the selector is an approximation (it misses
`contenteditable`, `<summary>`, `<details>` and shadow DOM, and treats positive `tabindex`
as DOM order), and it does nothing for screen reader reading cursors, which do not use `Tab`.
It must be paired with `aria-modal="true"` on a `role="dialog"` element, or `aria-hidden` on
the background — and with `aria-hidden` the earlier warning applies. Maintained libraries such
as `focus-trap` handle these cases. Prefer `<dialog>` or `inert` for new code.

| Approach | Keyboard trap | Screen reader containment | Escape and focus return |
|---|---|---|---|
| `<dialog>` + `showModal()` | built in | built in (outside is inert) | built in |
| `inert` on siblings | built in | built in | your code |
| Manual `Tab` loop | your code | `aria-modal` / `aria-hidden` | your code |

See [[b4-accessible-modals]] for the React side.

## :focus-visible {#b3-focus-visible}

`:focus-visible` is a CSS pseudo-class that matches a focused element **only when the browser
judges that the user needs to see where focus is**. It solves an old conflict. Designers
disliked the focus ring that appeared on a button after a mouse click and removed it with
`outline: none`; keyboard users then lost all indication of focus. `:focus-visible` lets you
show a strong indicator for keyboard users without showing it after mouse clicks.

### The browser's heuristics

The HTML and CSS specifications leave the exact rules to browsers, but Chrome, Firefox and
Safari (since 15.4) follow the same recommended heuristics:

- **Keyboard focus** (Tab, arrow keys inside a widget) always matches.
- **Mouse or touch focus on a button or link** does not match.
- **Elements that accept text input** — `<input type="text">`, `<textarea>`,
  `contenteditable` — always match, whatever moved focus there, because the user will type and
  needs to see the caret's context.
- **Programmatic `focus()`** matches if the last user interaction was from the keyboard, or if
  focus moves from an element that was itself matching `:focus-visible`. After a mouse click
  that opens a dialog, script-focused content inside it usually does not match.
- A keyboard key press while an element is focused (for example pressing an arrow after a
  click) makes it match from then on.

The browser's own default focus ring uses `:focus-visible`, which is why buttons in modern
browsers no longer show a ring after a click even with no author CSS.

### Writing focus styles

```css title="focus.css"
/* Remove the default only where we replace it. */
.btn:focus-visible {
  outline: 3px solid #1d4ed8;
  outline-offset: 2px;
}

/* A component-wide highlight when anything inside it has visible focus. */
.card:has(:focus-visible) {
  box-shadow: 0 0 0 3px #1d4ed8;
}

/* Windows forced colours replaces colours, so keep a real outline that survives it. */
.tile:focus-visible {
  outline: 2px solid transparent; /* becomes visible in forced-colors mode */
  box-shadow: 0 0 0 3px #1d4ed8;
}
```

Use `outline` rather than only `box-shadow` or `border` changes: in Windows high-contrast
(forced colours) mode, shadows are removed and colours replaced, but outlines are drawn in the
system highlight colour — hence the transparent-outline trick. `outline-offset` separates the
ring from the element so it does not merge with dark backgrounds. Outlines also do not change
layout, unlike borders.

Avoid `:focus { outline: none }` with no replacement. If you must support a browser without
`:focus-visible` (Safari before 15.4), the fallback pattern is a `:focus` style plus
`:focus:not(:focus-visible) { outline: none }`, which old browsers ignore as invalid and new
ones apply.

### WCAG requirements

- **2.4.7 Focus Visible (Level AA)** — any keyboard-operable interface has a visible focus
  indicator.
- **2.4.11 Focus Not Obscured (Minimum) (AA, new in WCAG 2.2)** — the focused element is not
  entirely hidden by author content such as sticky headers or cookie banners. CSS
  `scroll-padding-top` equal to a sticky header's height prevents this for scrolled focus.
- **2.4.13 Focus Appearance (AAA, WCAG 2.2)** — the indicator is at least as large as a 2 px
  perimeter around the element and has 3:1 contrast between focused and unfocused states.
- **1.4.11 Non-text Contrast (AA)** — indicator colours need 3:1 contrast with adjacent
  colours.

More on styling is in [[b5-focus-styles]].

## element.focus() / blur() {#b3-programmatic-focus}

`element.focus()` moves focus to an element from script; `element.blur()` removes focus from
an element, leaving `document.body` as `document.activeElement`. Programmatic focus is how an
application keeps focus sensible when the interface changes in ways the browser cannot guess:
a dialog opens, a route changes, a row is deleted, a form fails validation.

### How `focus()` behaves

`focus()` runs the **focusing steps**: if the element is not focusable at that moment, nothing
happens — no error, no event. That silent failure is the most common bug. The element must be
connected to the document, rendered (not `display: none` or `visibility: hidden`, and not
inside a closed `<details>`), not `disabled`, not `inert`, and either natively focusable or
carrying a `tabindex`. The browser updates style before checking, so an element you un-hide
earlier in the same function can be focused immediately.

If the call succeeds, the browser fires the `blur`/`focusout`/`focus`/`focusin` sequence
**synchronously**, before `focus()` returns, and then scrolls the element into view. It
accepts an options object:

- **`preventScroll: true`** — do not scroll. Useful when an animation will bring the element
  into view, or for an off-screen target in a carousel.
- **`focusVisible: true | false`** — force or suppress `:focus-visible` matching. Firefox has
  supported it since version 104; support in other engines has been arriving more slowly, so
  check current compatibility data and treat it as a progressive enhancement.

```js title="Focus events fire synchronously inside focus()"
const input = document.createElement('input');
const button = document.createElement('button');
button.textContent = 'Save';
document.body.append(input, button);

input.addEventListener('blur', () => console.log('input blur'));
button.addEventListener('focus', () => console.log('button focus'));

input.focus();
console.log('before');
button.focus();
console.log('after, active is', document.activeElement.tagName);

const hidden = document.createElement('button');
hidden.style.display = 'none';
document.body.append(hidden);
hidden.focus(); // not focusable: silently ignored
console.log('still', document.activeElement.tagName);
```

```output
before
input blur
button focus
after, active is BUTTON
still BUTTON
```

The output above is what browsers print when the page has focus; this block runs in a page
preview, and if the preview frame itself is not focused, some browsers delay or skip focus
events (they are suppressed while the window is in the background). The point to take is the
order: both events have fired before `button.focus()` returns, and focusing a hidden element
changes nothing.

### When to move focus

Moving focus is announced by screen readers and moves the keyboard user's position, so do it
only when the user's context really changes:

| Situation | Where focus goes |
|---|---|
| Modal dialog opens | into the dialog (first control, or heading/dialog with `tabindex="-1"`) |
| Modal dialog closes | back to the trigger, or to the next logical control if the trigger is gone |
| Client-side route change | the new page's `<h1>` (with `tabindex="-1"`) or a skip target |
| Form submit fails | the first invalid field, or an error summary listing all errors |
| Focused item deleted | the next item, or the previous one if it was last, or the list's heading |
| Disclosure or menu opens | for menus, the first item; for a plain disclosure, keep focus on the button |
| "Load more" | the first newly loaded item |

Do not move focus on page load (except a dedicated search page with `autofocus`), on hover,
or when content updates in the background. Unexpected focus moves violate WCAG 3.2.1 (On
Focus) and 3.2.2 (On Input) if they also change context. For background updates, announce
with a live region instead ([[b3-live-regions]]).

### Timing with frameworks

Frameworks render asynchronously, so the element you want may not exist yet when your event
handler runs. In React, focus in an effect or ref callback after the commit
([[b4-focus-management]]); in plain DOM code that awaits data, focus after the insertion. A
`setTimeout(…, 0)` that "fixes" a focus bug is usually hiding a render-order problem.

### `blur()` and its uses

`blur()` is rarely the right tool. Calling it on the focused element sends focus to the body,
which for a keyboard user means losing their place. Legitimate uses are narrow: closing the
on-screen keyboard on mobile after a search is submitted, or ending editing in a custom
inline editor — and even then, moving focus to a sensible element is usually better. Never
call `blur()` in a `focus` handler to "prevent" focus; make the element non-focusable instead.

`autofocus` is the declarative cousin of `focus()`: the first `autofocus` element in a
document, or in a dialog when it opens, receives focus. It applies at insertion or on dialog
open, not when a framework re-renders.

## In real systems

Component libraries centralise focus logic: a `Dialog` primitive owns the trap, initial focus
and return focus; a `Menu` owns roving focus and closes on `focusout` with an outside
`relatedTarget`. Router integrations focus the new page heading after navigation. Form
libraries expose `setFocus(fieldName)` for the first invalid field. Design tokens include a
focus ring colour, width and offset so every component uses one indicator.

End-to-end tests check focus directly: Playwright's `expect(locator).toBeFocused()` after
pressing `Tab` or `Escape` catches lost focus and broken traps before users do.

## Trade-offs and alternatives

Native elements and `<dialog>` give correct focus behaviour for free; custom code is needed
only for composite widgets and unusual overlays. Moving focus helps orientation but also
interrupts: a screen reader stops reading and announces the new element. For confirmations
that do not need action ("Saved"), a live region interrupts less than focusing a message.

Strong focus rings sometimes conflict with visual design. `:focus-visible` removes most of
the conflict; the remaining cost is designing an indicator that has enough contrast on every
background a component can appear on.

## Common mistakes

- **`outline: none` with no replacement.** Keyboard users lose their place. Style
  `:focus-visible` instead.
- **Positive `tabindex`** to "fix" order. Reorder the DOM.
- **Focusing an element before it is rendered or while hidden.** `focus()` fails silently;
  check `document.activeElement` after the call while debugging.
- **Not returning focus after closing a dialog or popover.** Focus drops to the body.
- **Trapping focus in something that is not modal**, or a trap with no `Escape`.
- **`aria-hidden` on the background instead of `inert`**, leaving background controls
  tabbable.
- **Sticky headers covering focused elements.** Add `scroll-padding-top`.
- **Relying on `focus`/`blur` bubbling.** They do not; use `focusin`/`focusout`.

## Interview perspective

**"What do `tabindex` values -1, 0 and 1 do?"** -1: focusable by script but not by Tab; 0: in
tab order at DOM position; positive: visited first in numeric order, which breaks logical order.
Good candidates add when to use -1 (headings, dialog containers, roving items).

**"How would you build an accessible modal?"** Initial focus, trap, inert background, Escape,
return focus — and say that `<dialog>` with `showModal()` provides most of it. A follow-up is
"why is a `Tab` key trap alone not enough?": screen reader virtual cursors do not use Tab.

**"Why `:focus-visible` instead of `:focus`?"** It shows the ring for keyboard focus and text
inputs but not after mouse clicks on buttons, so designers stop removing focus styles.

**"A user deletes a row and focus disappears. Why and how do you fix it?"** Removing the
focused element resets focus to the body; move focus to a neighbouring row or the list
heading in the same handler.

## Practice

1. Build a list where each row has a Delete button. After deletion, move focus to the next
   row's button, or the previous one when the last row was deleted.
2. Convert a `<div>`-based modal to `<dialog>` and list which lines of JavaScript you could
   remove.
3. Add a sticky 64 px header to a long form and verify, by tabbing, that no focused field is
   hidden behind it; then fix it with `scroll-padding-top`.
4. Extend `tab-order.js` to drop elements marked `disabled: true` and `hidden: true`.

```quiz
Q: In what order does Tab visit `<a tabindex="0">A</a> <a tabindex="2">B</a> <a>C</a> <a tabindex="1">D</a>` (all with href)?
- [ ] A, B, C, D
- [x] D, B, A, C
- [ ] B, D, A, C
> Positive values go first in ascending order (1 then 2), then everything with `0` or no
> tabindex in DOM order. That is D, B, A, C — the reason positive values confuse users.
```

```quiz
Q: Which statement about `element.focus()` is true?
- [ ] It throws an error if the element cannot receive focus
- [x] It silently does nothing if the element is not focusable at that moment
- [ ] Focus events fire on the next task, after `focus()` returns
> Focusing steps abort without an error when the element is hidden, disabled, inert or not
> focusable. When it succeeds, blur and focus events fire synchronously during the call.
```

```quiz
Q: After a mouse click on a `<button>`, which selector matches it in current browsers?
- [x] `:focus` but not `:focus-visible`
- [ ] `:focus-visible` but not `:focus`
- [ ] Both
> The click focuses the button, so `:focus` matches. The browser's heuristics decide the
> mouse user does not need a ring on a button, so `:focus-visible` does not. A text input
> clicked with the mouse would match both.
```

```quiz
Q: Why is `inert` on the background better than only intercepting Tab inside a dialog?
- [ ] `inert` makes the dialog render faster
- [x] `inert` also removes the background from the accessibility tree and blocks clicks, so screen reader cursors cannot wander out
- [ ] Intercepting Tab is not allowed by WCAG
> A screen reader's browse mode moves through the accessibility tree without the Tab key, so
> a key-handler trap does not contain it. `inert` makes the background unfocusable,
> unclickable and hidden from assistive technology in one attribute.
```

## Quick revision {#quick-revision}

- Focus = the element receiving keyboard input; `document.activeElement` (body when none).
- Events: `blur`, `focusout`, `focus`, `focusin`; only the `-in`/`-out` pair bubbles;
  `relatedTarget` is the other element.
- Removing or hiding the focused element resets focus to the body — always choose a new target.
- `tabindex`: absent = native; `-1` = script-focusable, not tabbable; `0` = tabbable in DOM
  order; positive = visited first, ascending — avoid.
- Tab order follows DOM order, not CSS layout (except opt-in `reading-flow` in Chrome 137+).
- Safari macOS skips links on Tab by default.
- Modal checklist: initial focus, trap, inert background, Escape, return focus.
  `<dialog>.showModal()` does all of it; `inert` covers custom overlays.
- `:focus-visible`: keyboard focus and text inputs match; mouse focus on buttons does not;
  programmatic focus follows the last input modality.
- Focus styles: `outline` + `outline-offset`; transparent outline for forced colours;
  WCAG 2.4.7, 2.4.11 (not obscured), 2.4.13, 1.4.11.
- `focus()` fails silently if not focusable; fires events synchronously; options
  `preventScroll`, `focusVisible` (Firefox; check others).
- `blur()` sends focus to the body; rarely what users need.

## Key takeaways {#key-takeaways}

- Focus is the keyboard user's position and the screen reader's main cue; when the interface
  changes, your code decides where it goes.
- Use `tabindex="0"` to add custom controls to the tab order and `-1` for script-only focus
  targets; fix order through the DOM, not positive values.
- Prefer `<dialog>` and `inert` for modal focus containment; a `Tab` key loop alone does not
  contain screen readers.
- Style `:focus-visible` with a strong outline, never remove focus indicators without a
  replacement.
- `focus()` is synchronous and fails silently, so call it after the target is rendered and
  check `document.activeElement` when debugging.
