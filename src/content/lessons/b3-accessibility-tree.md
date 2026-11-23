---
summary: The accessibility tree is the browser's second view of your page — a tree of roles, names, states and relationships that screen readers and other assistive technology read instead of the pixels. This lesson explains how the browser builds it from the DOM and CSS, how roles are chosen, and how every control gets its accessible name.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what the accessibility tree is, who reads it and how it differs from the DOM
  - Predict which DOM nodes appear in the tree and which are pruned or hidden
  - Choose between an element's implicit role and an explicit ARIA role, and explain the risks
  - Trace the accessible name computation for a control and debug a missing or wrong name
  - Inspect a page's accessibility tree in DevTools and fix what it reveals
---

## Introduction

A sighted user understands a page by looking at it: this blue underlined text is a link, that
rounded box is a button, the bold large text is a heading. A blind user running a **screen
reader** cannot look. The screen reader has no access to your pixels and does not parse your
HTML either. It asks the operating system, and the operating system asks the browser, a series
of questions about each object on the page: *what are you, what are you called, what state are
you in, and what is inside you?*

The browser answers from a structure it builds for exactly this purpose: the **accessibility
tree**. Every node in it carries a **role** (button, link, heading, checkbox), an **accessible
name** ("Save draft"), optional **description**, **states and properties** (checked, expanded,
disabled, level 2) and relationships to other nodes. Screen readers, voice control software,
switch devices, browser automation tools and testing libraries all read this tree.

This matters to an engineer for a plain reason: what a screen reader announces is decided by
your markup, not by the screen reader. If a `<div>` styled as a button has no role, the tree
says "generic text", and no amount of user skill fixes that. If an icon button has no name,
the user hears "button" and nothing else. Most accessibility bugs are bugs in the tree, and
once you can picture the tree you can predict and fix them.

## Before you start

- [[b3-dom-tree-model]] — the accessibility tree is derived from the DOM tree, node by node.
- [[b3-dom-attributes]] — roles, names and states mostly come from attributes.
- [[b5-semantic-html]] — native elements are the main source of correct roles.
- [[b5-aria]] — ARIA attributes are the way to edit the tree directly; this lesson explains
  how the browser applies them.

## The intuition

Think of the DOM as a building's full architectural drawing: every wall, pipe and cable. The
accessibility tree is the floor plan posted by the lift: *Floor 2 — Reception (open),
Meeting room B (booked)*. It leaves out what does not help a visitor find their way, and it
labels what does in words.

The browser makes that floor plan by walking the DOM and, for each node, asking three things.
Is this node hidden from everybody? Does it mean anything (a role)? What is it called (a
name)? Wrapper `<div>`s that mean nothing are flattened away; hidden content is dropped; the
rest becomes a node with a role, a name and a state.

```html title="What you write"
<nav aria-label="Primary">
  <ul>
    <li><a href="/">Home</a></li>
    <li><a href="/docs" aria-current="page">Docs</a></li>
  </ul>
</nav>
<div class="card">
  <h2>Plans</h2>
  <button aria-expanded="false">Show pricing</button>
  <span style="display:none">Loading…</span>
</div>
```

```text title="Roughly what the accessibility tree holds"
navigation "Primary"
  list (2 items)
    listitem
      link "Home"
    listitem
      link "Docs"  current=page
heading "Plans"  level=2
button "Show pricing"  expanded=false
```

The `<div class="card">` disappeared because it carries no meaning. The hidden `<span>`
disappeared because nobody can see it. Everything else became a typed, named object. A screen
reader user pressing `H` to jump between headings lands on "Plans, heading level 2"; pressing
`Tab` reaches "Show pricing, button, collapsed".

> [!NOTE] Exact tree shapes differ by browser
> Chrome, Firefox and Safari each build their own tree and expose it through a different
> operating-system API. Node names, how many generic nodes are kept, and some role mappings
> differ. The trees in this lesson show the shared, specified result, not one browser's dump.

## Where the tree goes: platform accessibility APIs

The browser does not send the tree to the screen reader directly. Each operating system has an
**accessibility API**, and the browser translates its tree into that API's objects:

| Platform | Accessibility API | Typical assistive technology |
|---|---|---|
| Windows | UI Automation (UIA), MSAA / IAccessible2 | NVDA, JAWS, Narrator |
| macOS | NSAccessibility (AX API) | VoiceOver |
| Linux | AT-SPI | Orca |
| iOS | UIAccessibility | VoiceOver |
| Android | AccessibilityNodeInfo | TalkBack |

The mapping from HTML elements and ARIA attributes to these APIs is specified by W3C documents
called **HTML-AAM** (HTML Accessibility API Mappings) and **Core-AAM**. That is why "the
`<nav>` element has role navigation" is not an opinion: it is written down, and every browser
implements it. The details of how a screen reader consumes this data — browse mode, focus
mode, quick keys — are covered in [[b3-screen-reader-browser]].

Assistive technology queries the tree on demand and listens for **events** the browser fires
when it changes: focus moved, a node was added, a checkbox's state flipped, live content
changed ([[b3-live-regions]]). An accessibility tree that is correct at load time but never
updates (for example, a menu that opens visually without updating `aria-expanded`) is as broken
as one that was wrong from the start.

## How the Accessibility Tree Is Built {#b3-a11y-tree-construction}

The accessibility tree is a tree the browser derives from the DOM and the computed CSS of a
page, containing only the nodes that mean something to assistive technology. Building it is a
walk over the DOM in which each node is either included (with a role, name and states), pruned
(its children are kept but it disappears), or excluded together with its whole subtree.

### Inputs: DOM plus computed style

The DOM alone is not enough, because CSS decides what is visible. The browser builds the tree
after style resolution, so the same element can be in or out of the tree depending on its
styles. Layout also matters in places: Chrome and Safari look at whether a `<table>` is laid
out as a table before deciding whether to expose it as a data table.

Most browsers build the accessibility tree lazily. Constructing and updating it costs memory
and time, so a browser typically enables it only once an assistive technology, the DevTools
accessibility pane or another client asks for it. That is also why the tree can be updated a
moment after the DOM changes: the browser batches changes and sends events after style and
layout have settled.

### What is excluded

These remove a node **and all its descendants** from the tree:

| Cause | Why it is excluded |
|---|---|
| `display: none` | Not rendered, so not perceivable by anyone |
| `visibility: hidden` (or `collapse`) | Not rendered visibly; a descendant with `visibility: visible` comes back |
| `hidden` attribute | Maps to `display: none` through the user-agent style sheet |
| `aria-hidden="true"` | Removed from the tree on purpose, though still visible on screen |
| `inert` attribute, or content outside an open modal `<dialog>` | Hidden from assistive technology and made non-interactive |
| `<head>`, `<script>`, `<style>`, `<template>` contents | Never rendered |

The important difference is between hiding from everybody and hiding from assistive
technology only. `display: none` hides content from sighted users and screen reader users
alike. `aria-hidden="true"` removes it only from the tree: sighted users still see it, and —
the trap — keyboard users can still tab to a focusable element inside it. A screen reader then
lands on a focused element that, according to the tree, does not exist. Never put
`aria-hidden="true"` on anything focusable or containing focusable elements; use `inert` when
you want content both hidden from the tree and unfocusable.

The opposite direction is just as useful. Content hidden only visually, with the common
"visually hidden" CSS pattern, **stays** in the tree:

```css title="visually-hidden.css"
/* Clipped to 1px but still rendered, so it stays in the accessibility tree.
   display:none or visibility:hidden would remove it for screen readers too. */
.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: -1px;
  padding: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}
```

`opacity: 0` and positioning off-screen also leave the node in the tree, which is a common
source of "phantom" content: a closed off-canvas menu moved to `left: -9999px` is still read
out link by link. Closing it should apply `display: none`, `visibility: hidden` or `inert`.

### What is pruned

A node is pruned (dropped while its children are promoted to its parent) when it has no role
of interest, no name, no focusability and no ARIA properties that matter. A `<div>` or `<span>`
with only a class is the typical case. Chrome calls these "ignored" nodes and keeps a few of
them as `generic` to preserve structure; the effect for users is the same: no announcement.

Pruning is also why `role="presentation"` (or its synonym `role="none"`) exists: it asks the
browser to treat a semantic element as if it were a plain `<div>`, keeping its text content
but dropping the role. A `<table>` used for layout in an old email template is the classic
case.

### Text, pseudo-elements and images

Text nodes become static text leaves, and adjacent inline text is merged. CSS generated
content is rendered content, so `::before` and `::after` text **is** included in the tree and
contributes to accessible names. A button styled with `content: "★"` before its label will be
read with that star. Since 2023, browsers support alternative text for generated content,
`content: "★" / ""`, where the part after the slash replaces what is exposed.

Images become `image` nodes named by `alt`. An `<img alt="">` is treated as decorative and
pruned; an `<img>` with no `alt` at all is kept, and some screen readers then read its file
name, such as "IMG underscore 2041 dot jpeg".

### CSS that changes semantics

Because the tree is built after style, some CSS changes what users hear:

- **`display: contents`** removes an element's box. Older browser versions also dropped the
  element's role, so `<button style="display:contents">` or a `display: contents` table could
  disappear from the tree. Current Chrome, Firefox and Safari keep the semantics for most
  elements, but treat it as a feature to test rather than trust.
- **Lists with `list-style: none`** lose their list role in Safari's tree. WebKit made this
  choice deliberately, because many sites use lists for layout. Adding `role="list"` to the
  `<ul>` restores it when the list count matters.
- **Tables restyled with `display: block` or `grid`** can lose table semantics in some
  browsers. Restore them with explicit `role="table"`, `row`, `cell` only when you really have
  tabular data.

### Updating the tree

When the DOM or styles change, the browser updates the affected part of the tree and fires
accessibility events: a node was inserted, a name changed, a state such as `checked` or
`expanded` changed, focus moved. Screen readers react to some of these immediately (focus
changes are announced) and ignore others unless the change is in a live region. This is why
"the content updated on screen but the screen reader said nothing" is normal behaviour, not a
bug, and why [[b3-live-regions]] exist.

```mermaid title="From markup to speech"
flowchart LR
  A["HTML + ARIA"] --> B["DOM tree"]
  C["CSS"] --> D["Computed style"]
  B --> E["Accessibility tree"]
  D --> E
  E --> F["Platform API (UIA, AX API, AT-SPI)"]
  F --> G["Screen reader / voice control"]
  E --> H["DevTools, Playwright, Testing Library"]
```

## ARIA Roles in the Browser {#b3-a11y-roles}

A **role** is the answer to "what kind of thing is this node?". It tells assistive technology
how to describe the node (a "button", a "checkbox", a "navigation landmark") and what a user
can do with it. Every node in the accessibility tree has exactly one role, which comes either
from the HTML element (its **implicit role**) or from a `role` attribute (an **explicit
role**).

### Implicit roles from HTML

Native elements map to roles through HTML-AAM. Some mappings are simple, and some depend on
attributes or context, which is where surprises come from:

| HTML | Role | Condition |
|---|---|---|
| `<button>` | button | always |
| `<a href="…">` | link | only with `href`; `<a>` without it is generic |
| `<input type="checkbox">` | checkbox | — |
| `<input type="text">` | textbox | becomes combobox when it has a `list` attribute |
| `<select>` | combobox | listbox when `multiple` or `size` > 1 |
| `<h1>`–`<h6>` | heading | with `level` 1–6 |
| `<ul>`, `<ol>` / `<li>` | list / listitem | — |
| `<nav>` / `<main>` / `<aside>` | navigation / main / complementary | — |
| `<header>` / `<footer>` | banner / contentinfo | only when not inside `article`, `aside`, `main`, `nav` or `section` |
| `<section>` | region | only when it has an accessible name |
| `<form>` | form | exposed as a landmark only when it has an accessible name |
| `<dialog>` | dialog | — |
| `<img alt="">` | presentation | decorative image |
| `<output>` | status | an implicit live region |

The conditional rows matter in practice. A `<header>` inside an `<article>` is not the page
banner, so screen readers do not list it as a landmark. A `<section>` without a heading
reference or label is just a generic container. An `<a>` used as a JavaScript click target
without `href` is not a link and is not focusable.

### Role categories

The ARIA specification groups roles by purpose:

- **Landmark roles** (`banner`, `navigation`, `main`, `complementary`, `contentinfo`,
  `region`, `search`, `form`) mark page areas. Screen reader users jump between them.
- **Document structure roles** (`heading`, `list`, `listitem`, `table`, `img`, `article`)
  describe content.
- **Widget roles** (`button`, `checkbox`, `slider`, `tab`, `menuitem`, `option`, and the
  **composite** widgets `tablist`, `menu`, `listbox`, `grid`, `tree`) describe interactive
  controls. A composite widget contains focusable children and is navigated with arrow keys
  ([[b3-keyboard-navigation]]).
- **Live region roles** (`alert`, `status`, `log`, `timer`, `marquee`) announce changes.
- **Window roles** (`dialog`, `alertdialog`) describe sub-windows.
- **Abstract roles** (`widget`, `landmark`, `input`, `command`…) exist only to organise the
  specification. Authors must never use them.

### Explicit roles: what `role` does and does not do

Writing `role="button"` on a `<div>` changes **only** the accessibility tree. It does not
make the element focusable, does not make Enter or Space click it, does not add a disabled
state, and does not give it any styling. The ARIA specification calls this out: ARIA changes
semantics, not behaviour. The compare-and-contrast is the whole argument for native elements:

```html title="Two buttons that sound the same to a screen reader"
<!-- Native: focusable, Enter and Space activate it, form-aware, disable-able. -->
<button type="button" onclick="save()">Save</button>

<!-- ARIA: same role and name in the tree, but every behaviour must be added by hand. -->
<div role="button" tabindex="0" onclick="save()" onkeydown="onKey(event)">Save</div>
```

The second needs `tabindex="0"` to be reachable, a key handler for Enter (on `keydown`) and
Space (on `keyup`, after preventing page scroll on `keydown`), and `aria-disabled` plus guard
code to disable it. This is the reasoning behind the **first rule of ARIA**: if a native
element has the semantics and behaviour you need, use it. See [[b5-aria-when-not]].

### How the browser resolves a role

When it reads a `role` attribute, the browser applies a few rules from the specification:

1. **The first valid token wins.** `role` is a space-separated list. `role="switch checkbox"`
   gives `switch` to browsers that know it and falls back to `checkbox` for older ones.
   Unknown tokens are skipped; an attribute with no valid token is ignored and the implicit
   role is used.
2. **Abstract roles are invalid.** `role="widget"` is ignored.
3. **Presentational role conflicts.** `role="none"` on an element that is focusable, or that
   has a global ARIA attribute such as `aria-label` or `aria-describedby`, is ignored: the
   browser keeps the implicit role so it does not hide something a user can interact with.
4. **Required context.** Some roles only make sense inside a parent role: `listitem` in `list`,
   `tab` in `tablist`, `option` in `listbox`, `row` in `table` or `grid`. A `role="tab"`
   outside a `tablist` may be announced inconsistently.
5. **Children presentational.** For roles such as `button`, `checkbox`, `img`, `tab`,
   `switch`, `progressbar` and `slider`, the browser exposes the element as a single leaf:
   its descendants' semantics are dropped. A heading inside a `<button>` is no longer a
   heading, and a link inside a `role="button"` is not reachable as a link.

### States and properties come with the role

A role defines which ARIA states and properties are allowed and which are required. A
`checkbox` needs `aria-checked` (native checkboxes supply it from their `checked` state);
a `slider` needs `aria-valuenow`; a `combobox` needs `aria-expanded`; a `heading` created with
`role="heading"` needs `aria-level` (default 2). States are dynamic: when a disclosure button
opens its panel, script must flip `aria-expanded` from `"false"` to `"true"`, which makes the
browser fire a state-change event and the screen reader say "expanded".

Prefer native state where it exists: `disabled`, `checked`, `required`, `open` on
`<details>` and `<dialog>` all map to the tree without ARIA. If both are present and
disagree, behaviour is browser-specific, so do not set both.

## Accessible Name & Description {#b3-a11y-name-description}

The **accessible name** is the short label a node is announced by: "Search", "Close dialog",
"Email address". The **accessible description** is optional extra information read after the
name, role and state, often after a pause: "Must be at least 12 characters". Both are plain
strings that the browser computes with an algorithm defined in the W3C **Accessible Name and
Description Computation** specification (accname), together with per-element rules in
HTML-AAM.

Names matter more than anything else on a control. Voice control users say "click Search"
and the software matches that phrase against names. Screen reader users navigating by form
fields hear only names. Testing tools select elements by them (`getByRole('button',
{ name: 'Search' })`). A control without a name is effectively unusable.

### The name computation in order

For a given element, the browser tries these sources in order and uses the first that
produces a non-empty string:

1. **`aria-labelledby`** — the text of the referenced element(s), joined with spaces in the
   order of the ids. Referenced elements are used even if they are hidden.
2. **`aria-label`** — the attribute value as written.
3. **Native labelling from the host language** — `<label for>` or a wrapping `<label>` for
   form controls; `alt` for `<img>` and `<input type="image">`; `<caption>` for tables;
   `<legend>` for fieldsets; `<figcaption>` for figures; `<title>` for SVG; the `value` of
   `<input type="submit">`.
4. **Name from content** — the text inside the element, collected recursively from its
   descendants (each child's own name, including CSS generated content). This applies only to
   roles that allow it: `button`, `link`, `heading`, `cell`, `option`, `tab`, `menuitem`,
   `tooltip`, `checkbox`, `radio`, `switch`, `treeitem` and a few others. A `<nav>`, `list`
   or `textbox` is never named by its contents.
5. **Tooltip attributes** — `title`, and for text inputs `placeholder` after it. These are
   last-resort fallbacks.

Two consequences follow. First, `aria-labelledby` and `aria-label` **override** visible text:
`<button aria-label="Close">Cancel</button>` is called "Close", so a voice user who reads
"Cancel" on screen and says "click Cancel" gets nothing. WCAG 2.5.3 (Label in Name) requires
that the name contain the visible label text. Second, some roles **prohibit naming**:
`aria-label` on a plain `<div>`, `<span>`, `<p>` or anything with role `generic`,
`paragraph`, `presentation` or `none` is not allowed by ARIA 1.2 and is ignored by some screen
readers. Give the element a role first, or label the control it belongs to.

### A worked trace

The algorithm is recursive and easiest to understand by running it. This program implements
a small subset of accname over plain objects — enough to show precedence, name from content
and `aria-labelledby` reaching hidden text:

```js title="accname-subset.js"
// A tiny subset of the accname algorithm over plain objects, to show precedence.
const doc = new Map();
function el(id, props) {
  const node = { id, children: [], hidden: false, ...props };
  doc.set(id, node);
  return node;
}

const NAME_FROM_CONTENT = new Set(['button', 'link', 'heading', 'cell']);

function textOf(node) {
  if (node.text !== undefined) return node.text;
  return node.children.map((c) => nameOf(c, { inContent: true })).join(' ').trim();
}

function nameOf(node, { inContent = false, viaLabelledby = false } = {}) {
  if (node.hidden && !viaLabelledby) return ''; // hidden nodes only count when referenced
  if (node.labelledby && !viaLabelledby) {
    return node.labelledby
      .map((id) => nameOf(doc.get(id), { viaLabelledby: true }))
      .join(' ')
      .trim();
  }
  if (node.ariaLabel) return node.ariaLabel;
  if (node.alt !== undefined) return node.alt;
  if (node.label) return node.label; // stands in for <label for>
  if (inContent || viaLabelledby || NAME_FROM_CONTENT.has(node.role)) {
    const content = textOf(node);
    if (content) return content;
  }
  return node.title ?? '';
}

const icon = el('icon', { role: 'img', alt: 'Delete' });
const hint = el('hint', { text: 'draft 3', hidden: true });
const b1 = el('b1', { role: 'button', children: [icon] });
const b2 = el('b2', { role: 'button', ariaLabel: 'Remove', children: [icon] });
const b3 = el('b3', { role: 'button', labelledby: ['b1', 'hint'] });
const nav = el('nav', { role: 'navigation', children: [el('t', { text: 'Home' })] });
const field = el('f', { role: 'textbox', title: 'Email' });

for (const n of [b1, b2, b3, nav, field]) {
  console.log(`${n.id} (${n.role}): ${JSON.stringify(nameOf(n))}`);
}
```

```output
b1 (button): "Delete"
b2 (button): "Remove"
b3 (button): "Delete draft 3"
nav (navigation): ""
f (textbox): "Email"
```

Walk through each line. `b1` has no label attributes, and buttons allow name from content, so
the algorithm descends into the icon and uses its `alt`. `b2` has `aria-label`, which wins
before content is ever looked at. `b3` uses `aria-labelledby` pointing at `b1` and at a
hidden span; the hidden text is included because it was referenced explicitly, which is the
standard trick for combining visible text with an off-screen qualifier. The navigation gets
no name, because `navigation` does not take its name from content — label it with
`aria-label="Primary"` when a page has more than one. The text field has nothing but `title`,
so it falls through to the last step.

The real algorithm adds more rules — `aria-labelledby` is followed only one hop (a referenced
element's own `aria-labelledby` is ignored), embedded controls contribute their value (a
`<select>` inside a label contributes its selected option), and whitespace from block
elements is inserted between pieces — but the order above is what you debug with.

### Accessible description

The description is computed separately, from:

1. **`aria-describedby`** — text of the referenced elements, which may be hidden.
2. **`aria-description`** — a string attribute, added in ARIA 1.3 (draft); supported in
   current Chrome and Firefox.
3. **`title`** — only if it was not already used as the name.

Descriptions suit error messages, format hints and the long text of a dialog:

```html title="Name, description and error"
<label for="pw">Password</label>
<input id="pw" type="password" aria-describedby="pw-hint pw-err" aria-invalid="true">
<p id="pw-hint">At least 12 characters.</p>
<p id="pw-err">Too short.</p>
```

A screen reader on the field says something like "Password, secure edit text, invalid entry,
At least 12 characters. Too short." The exact words and order differ per screen reader; the
tree only supplies name, role, state and description.

### Debugging a name

When a control is announced wrongly, check in this order: is there an `aria-labelledby` and
do all its ids exist (a missing id is silently skipped); is there an `aria-label` that
contradicts the visible text; is the `<label for>` pointing at the right `id`; does the role
allow name from content; is a `::before` icon font character leaking into the name. The
Accessibility pane in DevTools shows the computed name and which source it came from, so you
rarely need to guess.

## Inspecting the tree

Every major browser lets you see the tree:

- **Chrome and Edge** — Elements panel, Accessibility pane: computed role, name (with each
  candidate source listed and the winner marked), states, and an ancestor chain. A
  full-page accessibility tree view can be enabled from the same pane. See
  [[b3-devtools-elements]].
- **Firefox** — the Accessibility panel shows the whole tree, can simulate colour
  deficiencies and runs checks for missing names and contrast.
- **Safari** — Elements tab, Node sidebar, Accessibility section.

Automated tools read the same data. Playwright's `getByRole` and Testing Library's
`getByRole` query by role and accessible name, so a test written with them fails when the
tree is wrong — one of the cheapest accessibility checks available. Engines such as axe-core
detect missing names, invalid roles and `aria-hidden` on focusable elements. They catch
perhaps a third of real issues; the rest needs keyboard and screen reader testing
([[b4-accessibility-testing]]).

## In real systems

Design systems treat the tree as part of a component's public API. A `Button` component that
accepts only an icon makes a `label` prop mandatory and renders it as `aria-label` or as
visually hidden text. A `Tabs` component owns `role="tablist"`, `aria-selected` and
`aria-controls` so product teams cannot get them wrong.

Single-page applications update the tree constantly. A route change replaces most of the
page without a page load, so the browser fires no "document loaded" event that a screen
reader would announce; frameworks move focus to the new heading or announce the title through
a live region ([[b4-route-accessibility]]). Virtualised lists keep only visible rows in the
DOM, so they also keep only those in the tree; `aria-rowcount` and `aria-rowindex` tell the
screen reader the real size.

End-to-end test suites built on role queries double as accessibility regression tests: a
refactor that turns a `<button>` into a `<div>` breaks `getByRole('button')` immediately.

## Trade-offs and alternatives

Native HTML gives correct roles, names and behaviour at no cost and is the default choice.
ARIA is for what HTML cannot express: tabs, tree views, comboboxes with custom popups, live
regions, and relationships such as `aria-controls`. Each ARIA attribute is a promise about
behaviour that you must keep with script, so more ARIA means more to test.

`aria-label` is convenient but invisible: translation tools often skip attributes, and it can
drift from the visible text. Visible text, or `aria-labelledby` pointing at visible text, keeps
one source of truth. Visually hidden text is a middle ground that translation tools and
"find in page" do see.

## Common mistakes

- **Clickable `<div>` without a role or focus.** It is generic text in the tree and
  unreachable by keyboard. Use `<button>`.
- **Icon-only buttons with no name.** Announced as "button". Add `aria-label`, or visually
  hidden text inside the button.
- **`aria-hidden="true"` on a focusable element**, often on a whole page behind a modal. Focus
  lands on an object that does not exist in the tree. Use `inert` or `showModal()`.
- **`aria-label` on a generic `<div>` or `<span>`.** Naming is prohibited for these roles and
  ignored by some screen readers.
- **Names that differ from visible labels**, breaking voice control. Keep the visible text at
  the start of the name.
- **Stale states.** A menu opens visually but `aria-expanded` stays `"false"`. State must be
  updated in the same code path that changes the visual.
- **Moving content off-screen to "hide" it.** It stays in the tree. Use `display: none`,
  `hidden` or `inert`.

## Interview perspective

**"What is the accessibility tree and how does a screen reader use it?"** A strong answer
says the browser derives it from the DOM and computed style, keeps only meaningful nodes with
role, name, state and relationships, and exposes it via the OS accessibility API, which the
screen reader queries and listens to for events. Mentioning that it is built after style (so
CSS affects it) shows depth.

**"What is the difference between `display: none`, `visibility: hidden`, `aria-hidden` and a
visually hidden class?"** The first two hide from everyone; `aria-hidden` hides only from the
tree and does not stop focus; visually hidden hides only from the eye. A follow-up is often
"when would you use each?" — e.g. visually hidden for an icon button's label, `aria-hidden`
for a decorative icon next to visible text.

**"How is an accessible name computed?"** Give the order — `aria-labelledby`, `aria-label`,
native label, content (for some roles), `title`/`placeholder` — and one consequence, such as
`aria-label` overriding visible text.

**"Does `role="button"` make a `<div>` a button?"** No: only semantics change. Focus, key
activation and disabled behaviour must be added, which is why `<button>` is preferred.

## Practice

1. Open any site's DevTools Accessibility pane and find one control whose computed name comes
   from `title`. Decide what the better source would be.
2. Write markup for an icon-only "Delete" button with a trash-can SVG, and check that the
   name is "Delete" and that the SVG is not announced separately.
3. Given `<button aria-labelledby="a b">X</button>` where `#a` exists and `#b` does not,
   predict the name, then confirm in DevTools.
4. Extend `accname-subset.js` so `aria-labelledby` is followed only one hop, and add a test
   that proves it.

```quiz
Q: A sidebar is hidden with `aria-hidden="true"` but still contains links that can receive keyboard focus. What does a screen reader user experience?
- [ ] Nothing, because the links are removed from the tab order
- [x] Tab still reaches the links, but they are missing from the tree, so focus lands on unannounced or confusingly announced content
- [ ] The screen reader reads the links normally because focus overrides `aria-hidden`
> `aria-hidden` removes nodes from the accessibility tree only; it does not affect focus.
> The keyboard still reaches the links, creating "ghost" focus stops. `inert` removes them from
> both the tree and the focus order.
```

```quiz
Q: What is the accessible name of `<button aria-label="Close">Cancel</button>`?
- [ ] "Cancel", because visible text always wins
- [ ] "Close Cancel"
- [x] "Close"
> `aria-label` comes before name-from-content in the computation, so the visible "Cancel" is
> never used. This mismatch breaks voice control users who say "click Cancel".
```

```quiz
Q: Which element is exposed as a landmark in the accessibility tree?
- [ ] `<section>` with no heading or label
- [x] `<nav>` anywhere in the page
- [ ] `<header>` inside an `<article>`
> `<nav>` always maps to the navigation landmark. A `<section>` becomes a region only when
> named, and a `<header>` is a banner only when it is not scoped inside article, aside, main,
> nav or section.
```

```quiz
Q: A button contains an `<h3>` element. What does the accessibility tree contain?
- [ ] A button node with a heading child that heading navigation can reach
- [x] A button node whose name includes the heading text, with no heading node
- [ ] Only the heading, because headings take priority
> Button has "children presentational": its descendants contribute text to its name but their
> roles are dropped, so the heading cannot be found by heading navigation.
```

## Quick revision {#quick-revision}

- Accessibility tree = browser-derived tree of meaningful nodes, each with role, name,
  description, states and relationships; exposed via UIA/IAccessible2, AX API, AT-SPI.
- Built from DOM + computed style, usually lazily once an assistive technology asks.
- Excluded with subtree: `display: none`, `visibility: hidden`, `hidden`, `aria-hidden="true"`,
  `inert`, content behind a modal `<dialog>`. Off-screen, `opacity: 0`, clipped text stay in.
- Pruned: generic wrappers with no role, name or focus; `role="none"`/`presentation`
  (ignored if focusable or globally labelled).
- Implicit roles come from HTML-AAM; some are conditional (`a` needs `href`, `section` needs a
  name, `header`/`footer` only at top scope, `select` vs listbox).
- `role` changes semantics only. First valid token wins; abstract roles invalid; some roles
  need a parent role; widget roles like button make children presentational.
- Name order: `aria-labelledby` → `aria-label` → native label (`label`, `alt`, `caption`,
  `legend`) → content (allowed roles only) → `title` → `placeholder`.
- Description: `aria-describedby` → `aria-description` → unused `title`.
- Name should contain the visible label (WCAG 2.5.3). Naming generic elements is prohibited.
- Inspect with DevTools Accessibility pane; test with role-based queries and axe.

## Key takeaways {#key-takeaways}

- Screen readers read the accessibility tree, not the screen or the HTML, so the tree is the
  real interface for assistive technology users.
- The tree is derived from DOM and CSS; visibility rules decide what is in it, and
  `aria-hidden` hides from the tree without hiding from focus.
- Native elements provide role, name and behaviour together; ARIA roles provide semantics only.
- Every interactive control needs a role and a name, computed by a fixed precedence that you
  can trace and debug.
- States must be kept in sync with the visuals, because the screen reader learns about changes
  only through tree events.
