---
summary: ARIA is a set of HTML attributes that change how elements are described to assistive technology — their role, name, state and relationships — without changing how they look or behave. You will learn what ARIA can and cannot do, the attributes you will use most, how live regions announce updates, and why native HTML should be your first choice.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what ARIA changes in the accessibility tree and what it never changes in behaviour
  - Choose between aria-label, aria-labelledby and aria-describedby and predict the resulting name and description
  - Apply state attributes such as aria-expanded, aria-pressed and aria-current to a custom widget and keep them in sync
  - Use live regions (role="status", role="alert", aria-live) to announce dynamic changes reliably
  - Identify ARIA that makes a component worse and replace it with native HTML
---

## Introduction

HTML has a fixed vocabulary. It has buttons, links, inputs, lists and headings, but no element for a tab list, a tree view, a combobox with suggestions or a toast notification. Web applications build those widgets anyway, out of `<div>`s and script. Visually they work; to a screen reader they are anonymous boxes. A tab list built from `<div>`s is announced as a few lines of text, with no indication that they are tabs, which one is selected, or that pressing one changes the panel below.

**ARIA** — Accessible Rich Internet Applications, a W3C specification now at version 1.2 — fills that gap. It defines attributes that tell assistive technology what an element *is* (`role="tab"`), what it is *called* (`aria-label`), what *state* it is in (`aria-selected="true"`) and how it *relates* to other elements (`aria-controls="panel-1"`). The browser reads these attributes when building the accessibility tree and exposes the result to screen readers and other tools.

That power comes with a catch that this lesson returns to repeatedly: ARIA changes only the *description*. It adds no keyboard support, no focusability and no behaviour. Saying `role="button"` makes a screen reader announce "button", but the element still cannot be reached with Tab or pressed with Space unless you write that code. That is why the first rule of ARIA is to avoid it when HTML already does the job.

## Before you start

- **Semantic HTML and implicit roles** — every native element already has a role. See [[b5-semantic-html]].
- **The accessibility tree and accessible names** — [[b3-a11y-tree-construction]] and [[b3-a11y-name-description]] explain how browsers compute them.
- **DOM events** — custom widgets need keyboard handling. See [[b3-keyboard-events]].

## The intuition

Think of the accessibility tree as a set of labels on the DOM. Native elements come pre-labelled: a `<button>` carries a sticker saying "button, focusable, presses on Enter or Space", and the browser honours the whole sticker. ARIA lets you write your own sticker and put it on any element. The screen reader believes the sticker completely. But writing "button" on a `<div>` does not make the browser give it a Tab stop or listen for Space — those were never part of the sticker for a `<div>`; they belong to the real `<button>`.

So ARIA is a promise you make to assistive technology users: "this element behaves like a tab". If you then do not implement tab behaviour, you have told them something false, which is worse than telling them nothing. That is the limit of the analogy: a wrong sticker on a box is just confusing; a wrong role on a control actively misleads a user about what keys will do.

## The three kinds of ARIA attribute

ARIA has **roles**, **properties** and **states**. Properties tend to be stable characteristics; states change as the user interacts. The distinction is informal, and both are written as `aria-*` attributes.

### Roles

The `role` attribute sets an element's role, replacing its implicit one. Roles fall into groups:

| Group | Examples | Purpose |
|---|---|---|
| Landmark | `banner`, `navigation`, `main`, `complementary`, `contentinfo`, `region`, `search`, `form` | Page regions (prefer the HTML elements, see [[b5-landmarks]]) |
| Widget | `button`, `checkbox`, `switch`, `tab`, `tabpanel`, `tablist`, `menu`, `menuitem`, `slider`, `combobox`, `listbox`, `option` | Interactive controls |
| Document structure | `heading`, `list`, `listitem`, `img`, `table`, `group`, `tooltip` | Non-interactive structure |
| Live region | `status`, `alert`, `log`, `timer`, `progressbar` | Content that updates |
| Window | `dialog`, `alertdialog` | Modal or non-modal windows |

Two roles remove semantics. `role="presentation"` and its synonym `role="none"` strip an element's implicit role while keeping its content — used, for example, on a layout `<table>` in an old email template. They have no effect on focusable elements, where the browser ignores them.

### Naming: aria-label, aria-labelledby, aria-describedby

Every interactive element needs an **accessible name** — the text announced as what the element is called. The browser computes it in a defined order (the Accessible Name and Description Computation spec); simplified, the first of these that applies wins:

1. `aria-labelledby` — the text of the element(s) whose ids are listed.
2. `aria-label` — a literal string.
3. The native label: `<label for>`, `alt` on an image, `<legend>`, `<caption>`.
4. The element's own text content, for roles that allow naming from content (buttons, links, headings, tabs).
5. `title`, as a last resort (unreliable: not shown on touch devices or to keyboard users).

```html title="Three naming techniques"
<!-- Icon-only button: no visible text, so give a string -->
<button type="button" aria-label="Close dialog">
  <svg aria-hidden="true" focusable="false">…</svg>
</button>

<!-- A dialog named by its visible heading: reuse the text instead of duplicating it -->
<div role="dialog" aria-labelledby="dlg-title" aria-describedby="dlg-desc">
  <h2 id="dlg-title">Delete project?</h2>
  <p id="dlg-desc">This removes all 14 files. It cannot be undone.</p>
</div>

<!-- Description: extra information read after the name and role -->
<input id="pw" type="password" aria-describedby="pw-rules">
<p id="pw-rules">At least 12 characters.</p>
```

The choice follows a simple preference: **visible text first**. If text is on screen, point to it with `aria-labelledby` (or use a `<label>`), so sighted and non-sighted users get the same name and translations stay in sync. Use `aria-label` only when there is no visible text, as with icon buttons. `aria-labelledby` can list several ids (`aria-labelledby="row-name col-price"`) to build a name from multiple pieces, and it can even point to hidden elements. `aria-describedby` is for supplementary information — hints, errors, constraints — read after the name, often after a short pause.

Two pitfalls. `aria-label` *replaces* the element's content as its name: `<button aria-label="Submit">Send order</button>` is announced "Submit", which confuses voice-control users who say "click Send order" — WCAG 2.5.3 (Label in Name) requires the visible text to be part of the name. And `aria-label` on a generic `<div>` or `<span>` without a role is not supported as a name by the spec, so screen readers may ignore it.

### States and properties for widgets

State attributes tell users what a control is doing. The ones you will reach for most:

| Attribute | Used on | Meaning |
|---|---|---|
| `aria-expanded="true/false"` | The button that opens a menu, accordion, disclosure | Whether the controlled content is shown |
| `aria-pressed="true/false"` | A toggle button | Whether the toggle is on ("Bold, toggle button, pressed") |
| `aria-selected` | `tab`, `option`, `gridcell` | Selection within a composite widget |
| `aria-checked` | `checkbox`, `switch`, `menuitemcheckbox`, `radio` roles | Checked state (`mixed` for indeterminate) |
| `aria-current="page/step/date/true"` | A link or item | The current item in a set, such as the active nav link |
| `aria-disabled="true"` | Any control | Announced as unavailable, but still focusable |
| `aria-invalid="true"` | Form fields | Value failed validation |
| `aria-haspopup` | A button opening a menu, listbox, dialog | What kind of popup appears |
| `aria-controls` | A control | Id of the element it controls (support varies; helpful, not sufficient) |
| `aria-hidden="true"` | Any element | Removes it and its descendants from the accessibility tree |
| `aria-modal="true"` | `dialog` | Content outside the dialog is inert |

States must be kept in sync with reality. A disclosure button whose `aria-expanded` stays `false` after opening tells the user the content is still closed. In frameworks the safest pattern is to derive the attribute from the same state that drives the visuals, so they cannot diverge:

```jsx title="Disclosure.jsx"
function Disclosure() {
  const [open, setOpen] = useState(false);
  return (
    <div>
      {/* One piece of state drives both the attribute and the visibility */}
      <button type="button" aria-expanded={open} aria-controls="shipping-details"
              onClick={() => setOpen(!open)}>
        Shipping details
      </button>
      <div id="shipping-details" hidden={!open}>
        <p>Orders ship within two working days.</p>
      </div>
    </div>
  );
}

function App() {
  return <Disclosure />;
}
```

This uses a real `<button>`, so focus, Enter and Space come free; ARIA adds only what HTML lacks — the expanded state. React renders `aria-expanded={false}` as `aria-expanded="false"`, which is what assistive technology expects. The `hidden` attribute removes the closed panel from both rendering and the accessibility tree. For this exact pattern, `<details>`/`<summary>` would need no ARIA and no script at all; the React version is shown because many designs need control over the animation or state.

`aria-disabled` deserves a note. The native `disabled` attribute removes a control from the tab order, so keyboard and screen reader users may never discover it exists or why it is unavailable. `aria-disabled="true"` keeps it focusable and announced as "dimmed" or "unavailable", but does not stop clicks — your handler must check it. Teams use it when they want users to find the control and read an explanation next to it.

`aria-hidden="true"` hides content from assistive technology while leaving it visible. It is right for decorative icons next to text, and for duplicated visual content. It must never be placed on a focusable element or an ancestor of one: keyboard users can still Tab to the element, but screen readers announce nothing, a "ghost" focus stop.

## Live regions

Some changes happen without the user moving focus: a "Saved" message, a count of search results, a chat message arriving, a form error after submission. A sighted user notices them; a screen reader user hears nothing, because screen readers read where focus or the reading cursor is. A **live region** is an element whose content changes are announced automatically.

| Markup | Politeness | Typical use |
|---|---|---|
| `role="status"` (implies `aria-live="polite"`, `aria-atomic="true"`) | Waits until the user is idle | "Saved", "3 results", cart updated |
| `role="alert"` (implies `aria-live="assertive"`, `aria-atomic="true"`) | Interrupts current speech | Errors that need immediate attention, session about to expire |
| `aria-live="polite"` / `"assertive"` on any element | As named | Custom regions |
| `role="log"` | Polite; new additions announced | Chat, activity feed |
| `<output>` element | Implicit `status` role | Calculation results |

`aria-atomic="true"` announces the whole region, not just the changed node; `aria-relevant` adjusts what kinds of changes count, though its support is inconsistent.

```html title="A status region that exists before it is used"
<!-- Rendered empty on page load -->
<div id="save-status" role="status"></div>

<script>
  async function save() {
    // … send data …
    // Changing the text of an existing live region triggers an announcement
    document.getElementById('save-status').textContent = 'Draft saved';
  }
</script>
```

The most important rule is in the comment: **the live region must already be in the accessibility tree before its content changes**. Screen readers watch registered regions for mutations; a region inserted into the page together with its message is often not announced, because there was no change to observe. Render the empty container on load (or well before the update), then set its text. Other guidelines: keep messages short; prefer `polite`, because `assertive` interrupts whatever the user was hearing; do not put interactive controls in a live region; and do not announce on every keystroke — debounce search result counts. Live region behaviour varies across screen reader and browser pairs, so test the important announcements with at least two (for example NVDA with Firefox or Chrome and VoiceOver with Safari). That testing was not performed for this lesson.

## Building a custom widget: what ARIA commits you to

When no native element fits — a tab interface is the classic example — the **WAI-ARIA Authoring Practices Guide (APG)** documents each pattern: the roles, states and keyboard interaction users expect. For tabs it specifies `role="tablist"` on the container, `role="tab"` on each tab with `aria-selected` and `aria-controls`, `role="tabpanel"` on each panel with `aria-labelledby` pointing back to its tab, and keyboard behaviour: Tab moves into the tab list onto the selected tab, Left and Right arrows move between tabs, Home and End go to the first and last, and Tab again moves into the panel. Only the selected tab is in the tab order (`tabindex="0"`); the others have `tabindex="-1"`, a technique called **roving tabindex**.

```html title="Tabs markup per the APG (keyboard handling not shown)"
<div role="tablist" aria-label="Account settings">
  <button role="tab" id="t-profile" aria-selected="true"
          aria-controls="p-profile" tabindex="0">Profile</button>
  <button role="tab" id="t-billing" aria-selected="false"
          aria-controls="p-billing" tabindex="-1">Billing</button>
</div>
<div role="tabpanel" id="p-profile" aria-labelledby="t-profile" tabindex="0">…</div>
<div role="tabpanel" id="p-billing" aria-labelledby="t-billing" tabindex="0" hidden>…</div>
```

The markup is half the work. Without the arrow-key handler and code that updates `aria-selected`, `tabindex` and `hidden` together, a screen reader user hears "tab, 1 of 2" and then finds the arrow keys do nothing. Building on `<button>` rather than `<div>` still helps: the tabs get Enter and Space activation and focus styles for free. This is the general shape of ARIA work — the role is a contract, and the APG tells you the terms.

## When not to use ARIA {#b5-aria-when-not}

**When not to use ARIA** is the question of recognising when ARIA adds nothing, duplicates what HTML provides or actively breaks accessibility — and choosing native HTML instead. The W3C's guidance, *Using ARIA*, states five rules; the first is the one quoted most often: if a native HTML element or attribute already has the semantics and behaviour you need, use it instead of repurposing an element and adding ARIA. WebAIM's annual analysis of the top million home pages has repeatedly found that pages with ARIA present average *more* detected accessibility errors than pages without it. ARIA does not cause errors by itself, but it is a signal of custom widgets, and it is easy to misuse.

### The five rules of ARIA use

1. **Prefer native HTML.** Use `<button>`, `<a href>`, `<input type="checkbox">`, `<select>`, `<details>`, `<dialog>` and real headings and lists before reaching for roles.
2. **Do not change native semantics unless you must.** `<h2 role="tab">` destroys the heading; wrap instead: `<div role="tab"><h2>…</h2></div>` — or better, rethink the structure.
3. **All interactive ARIA controls must be keyboard operable.** If you add `role="button"`, you must handle Enter and Space and make it focusable.
4. **Do not use `role="presentation"` or `aria-hidden="true"` on a focusable element.** Users would reach something that has no name or role.
5. **All interactive elements must have an accessible name.**

### What the rebuilt button costs

Compare the native element with a `<div>` made to imitate it:

```html title="Native versus imitation"
<button type="button" onclick="save()">Save</button>

<div role="button" tabindex="0" onclick="save()"
     onkeydown="if (event.key === 'Enter') save()"
     onkeyup="if (event.key === ' ') save()">Save</div>
```

The imitation is longer and still incomplete. It does not prevent the page scrolling when Space is pressed, has no disabled behaviour, does not submit a form, does not participate in form reset or `:disabled` styling, is not activated by voice-control commands that target native buttons in some tools, and every team that writes it writes it slightly differently. The native `<button>` has all of that from the browser, tested across assistive technologies for decades.

### Redundant and harmful ARIA

Much ARIA in the wild is merely redundant: `<button role="button">`, `<nav role="navigation">`, `<main role="main">`, `<ul role="list">`. Redundant roles do not usually break anything (the `role="list"` workaround for Safari discussed in [[b5-semantic-html]] is a deliberate exception), but they add noise and suggest the author was unsure. Harmful patterns are more serious:

| Pattern | What goes wrong | Fix |
|---|---|---|
| `<div role="button">` with no `tabindex` or key handler | Announced as a button but unreachable by keyboard | Use `<button>` |
| `<a role="button" href="#">` | Mixed signals; Space does not activate it | `<button>` for actions, `<a href>` for navigation |
| `aria-label` that differs from visible text | Voice-control users cannot activate it by what they see; fails WCAG 2.5.3 | Include the visible text, or use `aria-labelledby` |
| `aria-hidden="true"` on a container with links | Ghost focus stops with no announcement | Use `inert` or `hidden` if it should be unreachable |
| `role="menu"` for a site navigation list | Screen readers switch to application-style menu keys; users expect arrow keys that are not implemented | A `<nav>` with a list of links and, if needed, disclosure buttons |
| `role="application"` on large areas | Screen reader browsing keys stop working | Remove; use specific widget roles only |
| `aria-live="assertive"` on frequent updates | Constant interruptions | `role="status"` (polite), debounced |
| `tabindex` greater than 0 | Breaks the natural tab order | Use DOM order; `0` or `-1` only |

The `role="menu"` row is worth stressing because it is so common. ARIA's `menu` role is for application menus like a desktop app's File menu, with arrow-key navigation and specific announcements. A website's navigation is a set of links; marking it as a menu changes how screen readers present it and promises keyboard behaviour that is rarely built.

### Native features that replace ARIA patterns

Several modern HTML features exist precisely so you do not need hand-written ARIA:

- `<dialog>` with `showModal()` gives a modal with `dialog` role, focus containment, the Escape key and an inert background, supported in all current browsers since 2022. See [[b4-accessible-modals]] for the React side.
- The `inert` attribute makes a subtree unfocusable and hidden from assistive technology — the correct tool for "background behind a modal", replacing `aria-hidden` plus manual tabindex juggling.
- `<details>`/`<summary>` is a disclosure widget with expanded state built in.
- The `popover` attribute with `popovertarget` creates a light-dismiss popup with sensible keyboard and focus behaviour (Baseline 2024).
- `<input type="checkbox" switch>` is supported by Safari (17.4+) but not yet standardised or cross-browser; for a switch, use a checkbox styled as a switch, or `role="switch"` on a `<button>` with `aria-checked` if you need the "on/off" announcement.

### When ARIA is the right tool

None of this means avoiding ARIA altogether. Use it to fill genuine gaps: states HTML lacks (`aria-expanded`, `aria-pressed`, `aria-current`), names for icon-only controls (`aria-label`), descriptions and error associations (`aria-describedby`, `aria-invalid`), live regions, landmark names (`aria-label` on a second `<nav>`), and composite widgets that HTML has no element for (tabs, tree views, grids, comboboxes), built to the APG. The test is always the same: does this attribute tell the user something true that the HTML does not already say?

## In real systems

Most teams use a headless component library — React Aria, Radix UI, Headless UI, Ariakit — for complex widgets such as comboboxes, menus and date pickers. These libraries implement the APG roles, states, keyboard handling and focus management and have been tested with screen readers, so product teams style them rather than rewrite ARIA. Linters such as `eslint-plugin-jsx-a11y` flag invalid roles, missing names and redundant ARIA at build time, and axe-core in tests checks that ARIA attributes are valid and states are permitted on their roles ([[b4-accessibility-testing]]). Testing Library's `getByRole('button', { name: 'Save' })` queries the accessibility tree, so a component with broken ARIA fails its own tests ([[b4-testing-queries]]).

## Trade-offs and alternatives

ARIA's advantage is reach: it can describe any widget. Its costs are that it is easy to get wrong, adds no behaviour so all interaction must be scripted, and its support varies between screen readers and browsers — `aria-controls`, `aria-relevant` and some newer roles behave differently across them. Native HTML is the alternative whenever it exists, and a tested component library is the alternative to hand-rolling a complex widget.

## Common mistakes

- **Adding a role and forgetting behaviour.** A role is a promise of keyboard interaction; implement it or use a native element.
- **States out of sync.** Derive `aria-expanded`, `aria-selected` and `aria-pressed` from the same state as the visuals.
- **Live region inserted with its message.** Render the region first, then change its text.
- **`aria-label` hiding visible text.** Keep the visible words in the name.
- **`aria-hidden` on focusable content.** Use `inert` or remove it from the tab order.
- **Copying ARIA from a random snippet.** Follow the APG pattern and test with a screen reader.

## Interview perspective

**"What is the first rule of ARIA?"** Do not use ARIA if a native element provides the semantics and behaviour. Explain that ARIA changes only the accessibility tree and adds no behaviour.

**"aria-label versus aria-labelledby versus aria-describedby?"** `aria-labelledby` references visible text by id and wins over `aria-label`; `aria-label` provides a string when no visible text exists; `aria-describedby` adds supplementary text read after the name.

**"How would you announce a 'Saved' toast?"** A `role="status"` container present on page load, text set when saving completes, polite so it does not interrupt; `role="alert"` only for urgent errors. Follow-up: why it may not announce if inserted dynamically.

**"Build an accessible tabs component."** Roles `tablist`/`tab`/`tabpanel`, `aria-selected`, `aria-controls`/`aria-labelledby`, roving tabindex, arrow/Home/End keys, panels focusable or containing focusable content. Mention the APG and testing.

## Practice

1. Search a codebase for `role=` and `aria-`. For each use, decide whether it is necessary, redundant or harmful, and rewrite the harmful ones.
2. Build an accordion with `<button aria-expanded>` and then with `<details>`. Compare the code and the screen reader output.
3. Add a search-results count announcement with `role="status"`, debounced by 500 ms, and verify it is announced once per search.

```quiz
Q: A `<div role="button" onclick="save()">Save</div>` is added to a page. What does a keyboard-only user experience?
- [ ] It works like a button because the role adds keyboard support
- [x] They cannot reach it with Tab or activate it with Enter or Space
- [ ] It is reachable with Tab but only Enter activates it
> ARIA changes only how the element is described. A `<div>` has no Tab stop and no key handling unless you add `tabindex="0"` and keydown/keyup handlers. A native `<button>` provides all of it, which is why the first rule says use it.
```

```quiz
Q: A button has visible text "Send order" and `aria-label="Submit"`. What is its accessible name, and why is that a problem?
- [ ] "Send order"; aria-label is ignored when text exists
- [x] "Submit"; it replaces the visible text, so voice users saying "click Send order" may fail
- [ ] "Send order Submit"; both are combined
> `aria-label` takes precedence over content in the name computation. A name that does not contain the visible label fails WCAG 2.5.3 (Label in Name) and breaks voice control. Remove the `aria-label`, or make it start with "Send order".
```

```quiz
Q: A toast component creates `<div role="status">Saved</div>` and appends it to the body at the moment of saving. Some screen readers say nothing. Why?
- [ ] role="status" is only announced on focus
- [ ] Polite regions are never announced
- [x] The region did not exist before its content appeared, so there was no change in a watched region to announce
> Screen readers track live regions already in the accessibility tree and announce mutations inside them. Rendering the empty `role="status"` container on load and later setting its text is reliable; inserting region and message together is not.
```

## Quick revision {#quick-revision}

- ARIA 1.2: roles, states, properties; changes the accessibility tree only, never behaviour, focus or keyboard handling.
- Name order (simplified): `aria-labelledby` > `aria-label` > native label/alt/legend > content > `title`.
- Prefer visible text (`aria-labelledby`, `<label>`); `aria-label` for icon-only; `aria-describedby` for hints and errors.
- Label in Name (2.5.3): visible text must be in the accessible name.
- States: `aria-expanded`, `aria-pressed`, `aria-selected`, `aria-checked`, `aria-current`, `aria-invalid`, `aria-disabled` (still focusable). Keep in sync with UI state.
- `aria-hidden="true"` never on focusable content; use `inert` or `hidden`.
- Live regions: `role="status"` polite, `role="alert"` assertive; region must exist before content changes; short, debounced messages.
- Custom widgets follow the APG: roles + states + keyboard (roving tabindex for tabs).
- Five rules: native first; do not override semantics; keyboard operable; no presentation/hidden on focusables; every control named.
- Harmful: role without behaviour, `role="menu"` for site nav, `role="application"`, `tabindex > 0`, assertive spam.
- Native replacements: `<dialog>`, `inert`, `<details>`, `popover`, `<select>`, checkbox.

## Key takeaways {#key-takeaways}

- ARIA is a description layer: it tells assistive technology what an element is, what it is called and what state it is in, and does nothing else.
- Every role is a promise of behaviour; if you cannot implement the behaviour, do not make the promise.
- Native HTML is almost always better than ARIA on a generic element, and modern HTML covers more patterns each year.
- Use ARIA for genuine gaps: widget states, names for icon controls, descriptions, live regions and APG composite widgets.
- Live regions must be present before they change, and polite announcements are the default.
- Test ARIA with real screen readers; validity checkers confirm syntax, not the user experience.
