---
summary: The Elements panel shows the live DOM and every CSS rule that applies to each node. You will learn to inspect and edit elements, read the Styles cascade, use Computed and Layout tools to explain an element's final size and position, and find the event listeners attached to it.
difficulty: beginner
minutes: 45
objectives:
  - Explain why the Elements panel shows the live DOM rather than the HTML source
  - Read the Styles pane to determine which rule wins and why others are crossed out
  - Use the Computed pane and box model diagram to explain an element's final size
  - Debug flexbox and grid layouts with the Layout pane overlays
  - Find and evaluate the event listeners attached to an element and its ancestors
---

## Introduction

"View Source" shows the HTML the server sent. That is rarely what you need. By the time you look, scripts have added nodes, frameworks have rendered components, attributes have changed and classes have been toggled. The **Elements panel** shows the **live DOM**: the tree the browser is rendering at this moment, updated as the page changes.

Next to the tree sit panes that explain each node. **Styles** lists every CSS rule that matches the selected element, in cascade order. **Computed** shows the final value of every property after the cascade, inheritance and layout. **Layout** holds overlays for flexbox and grid. **Event Listeners** lists the JavaScript handlers attached to the node. Together they answer the two questions behind most UI bugs: *why does it look like this?* and *why does clicking it do that?*

## Before you start

- **The DOM and render tree** — how HTML becomes a tree of nodes and which nodes are rendered. See [[b3-render-tree]].
- **The CSS box model** — content, padding, border, margin. See [[b3-layout-box-model]].
- **Event listeners** — `addEventListener`, bubbling and capturing. See [[b3-add-event-listener]] and [[b3-event-delegation]].

## The intuition

Treat the Elements panel as an X-ray with a laboratory attached. The tree is the X-ray: it shows structure as it currently exists. The Styles pane is the lab report showing every candidate rule and which one won the cascade. The Computed pane is the final verdict: the single value the browser used. And you can change any of these on the spot to test a hypothesis, the way a doctor might adjust a dose and watch the effect, without the change outliving the page reload.

## DOM Inspector & Styles {#b3-devtools-dom-inspector}

The **DOM inspector** is the tree on the left of the Elements panel together with the **Styles** pane on the right. The tree shows the page's current DOM; Styles shows every CSS rule that matches the selected node. Together they let you find an element, change it live, and see exactly which CSS declarations are affecting it.

### Selecting elements

There are three ways to select a node: right-click it on the page and choose **Inspect**; click the inspect-arrow icon (`Ctrl+Shift+C` / `Cmd+Shift+C`) and hover the page, which highlights each element with its size and colour-coded box model, then click; or search the tree with `Ctrl+F` / `Cmd+F`, which accepts plain text, a CSS selector (`.card > button`) or an XPath expression.

Once a node is selected, the Console can refer to it as `$0`; the previously selected four are `$1` to `$4`. This bridge between the two panels is used constantly: select a node, switch to the Console, and run `$0.getBoundingClientRect()` or `getEventListeners($0)`.

### Reading the tree

The tree differs from source HTML in ways that confuse beginners:

- The browser **repairs** invalid HTML. A `<div>` placed inside a `<p>` closes the paragraph; a `<tr>` written directly in a `<table>` gets a `<tbody>` wrapped around it. The tree shows the repaired structure.
- **Shadow roots** appear as `#shadow-root (open)` under the host element. Built-in controls like `<video>` and `<input type="range">` have user-agent shadow roots that are hidden unless you enable "Show user agent shadow DOM" in settings.
- **Pseudo-elements** `::before` and `::after` appear as children when they have `content`.
- A node that changes flashes purple briefly, so you can watch which parts of the DOM a script is updating.
- `== $0` next to a node marks the current selection.

### Editing the DOM

Double-click a tag name, attribute or text to edit it. Right-click a node for **Edit as HTML**, **Duplicate element**, **Delete element**, **Hide element** (toggles a `visibility: hidden` rule, shortcut `H`), and **Force state**. Drag nodes to reorder them. `Ctrl+Z` / `Cmd+Z` undoes.

**Break on** (right-click → Break on) sets a **DOM breakpoint**: subtree modifications, attribute modifications or node removal. When a script makes that change, the debugger pauses on the exact line that made it. This is the fastest answer to "which code keeps adding this class?" and is covered further in [[b3-devtools-breakpoints]].

### The Styles pane

Styles lists every rule that matches the selected element, **most specific and latest first**, which is the order the cascade gives them priority. Each rule shows its selector and a link to its source file and line (clicking opens it in Sources; with source maps, the original `.scss` or component file).

From top to bottom you typically see:

1. `element.style` — the inline `style` attribute. Editing here writes inline styles.
2. Author rules from your stylesheets, highest priority first, grouped by `@media`, `@layer`, or `@container` when relevant.
3. **user agent stylesheet** rules — the browser's defaults, such as `display: block` for `div` or the margins on `body`.
4. **Inherited from …** sections — rules on ancestors whose *inherited* properties (like `color`, `font-family`, `line-height`) reach this element. Non-inherited properties on ancestors are dimmed.

A **struck-through** declaration lost the cascade: another declaration for the same property has higher priority. Hovering over a struck property does not explain why, but scanning upward to the winning declaration does. A declaration with a **yellow warning triangle** is invalid (a typo like `colr` or an unsupported value) and the browser ignored it entirely. A declaration that is valid but greyed with an info icon is **inactive**: it parses, but has no effect in this context — for example `justify-content` on an element that is not a flex or grid container. Hovering the icon explains what to change.

### Editing styles live

Click a value to edit it; arrow keys nudge numbers by 1 (`Shift` for 10, `Alt`/`Option` for 0.1). Click the blank area after the last declaration to add one. Uncheck the checkbox beside a declaration to disable it — the quickest way to test "is this the rule causing it?". The `+` button adds a new rule for the selected element's selector. Colour swatches open a colour picker with contrast-ratio information for text.

The **`:hov`** button forces pseudo-classes (`:hover`, `:focus`, `:focus-visible`, `:active`, `:visited`, `:focus-within`, `:target`) so you can inspect a hover style without keeping the mouse still. The **`.cls`** button toggles classes on and off.

> [!WARNING] Edits are temporary
> Changes in the Elements panel live in the current page only and disappear on reload. Copy the changed rule (right-click → Copy rule) back into your source, or set up a Workspace so DevTools can save CSS edits to disk.

### A worked example

A button's text is grey, but the stylesheet sets it to white:

```css title="app.css"
.toolbar button { color: #333; }
.primary { color: white; background: #0066ff; }
```

Selecting the button shows `.toolbar button` above `.primary` in Styles, and `color: white` struck out. The reason is **specificity**: `.toolbar button` is one class plus one type selector (0,1,1), beating `.primary`'s single class (0,1,0), even though `.primary` comes later. Hovering a selector in Styles shows its specificity as a tooltip. The fix is to make the intended rule at least as specific (`.toolbar .primary`) or restructure with `@layer`, rather than reaching for `!important`.

## Computed Styles & Layout {#b3-devtools-computed-layout}

The **Computed** pane shows the final value the browser uses for every CSS property of the selected element, after the cascade, inheritance, defaults and unit conversion have been resolved. The **Layout** pane holds overlays for flexbox and grid containers. Where Styles answers "which rules apply?", Computed answers "what is the result?", and Layout answers "how are the children being arranged?".

### The Computed pane

Each property appears once, with its **computed** or **used** value: `em` and `%` values are resolved to pixels where the browser has resolved them, colours are shown as `rgb()`, and keywords like `inherit` are replaced by the actual value. Expanding a property (the arrow beside it) lists every declaration that tried to set it, with the winner first and the losers struck through, each linked to its source line. This is the fastest way to answer "where does this `font-size: 13.33px` come from?" — expand `font-size`, and you may find it is the user-agent default for form controls rather than anything you wrote.

"Show all" toggles between properties you or the browser explicitly set and every property, including initial values. "Group" groups them by category (layout, text, appearance).

### The box model diagram

At the top of Computed sits the **box model diagram**: nested rectangles for margin, border, padding and content, each labelled with its pixel values. Hovering a layer highlights it on the page. Double-clicking a value edits it.

The diagram makes `box-sizing` concrete. With `box-sizing: content-box` (the default), an element with `width: 200px; padding: 20px; border: 1px solid` occupies 242 pixels horizontally: the content rectangle shows 200, padding adds 40, border adds 2. With `box-sizing: border-box`, the content rectangle shrinks to 158 so that the total stays at 200. When an element "is 40 pixels too wide", the diagram tells you which layer the 40 pixels are in.

You can confirm the same numbers from the Console with the selected element:

```js title="Console (browser, not run here)"
const r = $0.getBoundingClientRect();
console.log(r.width, $0.offsetWidth, $0.clientWidth);
// getBoundingClientRect().width and offsetWidth include border and padding
// clientWidth includes padding but not border or scrollbar
```

`getBoundingClientRect()` also includes CSS transforms (a `scale(2)` doubles it), while `offsetWidth` ignores transforms — a common source of "the numbers disagree".

### The Layout pane

The **Layout** pane (next to Computed) lists every grid and flex container on the page with a checkbox to show an **overlay** for each. In the tree, containers are tagged with `grid` or `flex` badges; clicking a badge toggles the overlay.

The **grid overlay** draws track lines, gaps (hatched), and optionally line numbers, track sizes and area names. When a grid item lands in an unexpected cell, line numbers show whether your `grid-column: 2 / 4` is counting the lines you thought. Implicit tracks (created because there were more items than defined tracks) are drawn with dashed lines.

The **flexbox overlay** outlines the container and items and shades free space and gaps. The Styles pane also offers a **flexbox editor** (an icon next to `display: flex`) with buttons for `flex-direction`, `justify-content`, `align-items` and `align-content`, letting you try values visually.

### Debugging layout with these tools

Most layout bugs fall into a few patterns that these tools expose:

| Symptom | What to check |
|---|---|
| Element is wider than expected | Box model: padding/border with `content-box`; Computed `width` |
| Flex item will not shrink below its text | `min-width: auto` is the flex-item default; set `min-width: 0` |
| `margin: auto` does not centre | Computed `display` (inline elements ignore it) and whether a width is set |
| Gap between inline-block elements | Whitespace text nodes in the tree between them |
| `z-index` has no effect | Computed `position` is `static`, or the element is in a different stacking context |
| Horizontal scrollbar on mobile | Search the tree for the element wider than the viewport (hover with inspect) |

For the last case a Console snippet helps; this one lists elements wider than the viewport:

```js title="Console (browser, not run here)"
for (const el of document.querySelectorAll('*')) {
  if (el.getBoundingClientRect().right > document.documentElement.clientWidth) {
    console.log(el);
  }
}
```

The Rendering drawer adds two more views: **Layout Shift Regions** flashes areas that move unexpectedly (useful for [[b3-cls]]), and **Paint flashing** shows what is repainted (see [[b3-reflow-repaint]]).

## Event Listeners Panel {#b3-devtools-event-listeners}

The **Event Listeners** pane in the Elements panel lists the JavaScript event handlers attached to the selected element and, by default, to its ancestors. It answers "what code runs when I click this?" without searching the codebase.

### Reading the pane

Listeners are grouped by event type (`click`, `keydown`, `scroll`). Each entry shows the **node** it is attached to (the element itself, an ancestor, `document` or `Window`), the **handler** function with a link to its source location, and its options: `useCapture`, `passive`, and `once`. Expanding the handler shows the function itself; clicking the file link opens Sources at that function, where you can set a breakpoint.

Two checkboxes control the view:

- **Ancestors** (on by default) includes listeners on parent elements, `document` and `window`. This matters because of **event delegation**: frameworks and many libraries attach one listener high in the tree and dispatch internally ([[b3-event-delegation]]). A button with "no listeners" of its own may still respond to clicks through an ancestor.
- **Framework listeners** asks DevTools to resolve framework wrappers to the original handler. With delegation in React 17 and later, `click` handlers appear attached to the React root container rather than to your button, and the handler shown is React's dispatcher, not your `onClick`. To reach your code, set a breakpoint in your component or use the React DevTools extension.

The **Remove** button on an entry calls `removeEventListener` for it, a quick experiment for "does the bug go away without this handler?".

### From the Console

The DevTools Console provides `getEventListeners(node)` (Chromium and Safari; not standard JavaScript and unavailable to page scripts). It returns an object keyed by event type, each an array of `{ listener, useCapture, passive, once, type }`:

```js title="Console (browser, not run here)"
getEventListeners(document.querySelector('#save'));
// { click: [ { listener: ƒ onSave(e), useCapture: false, passive: false,
//              once: false, type: 'click' } ] }
```

There is no standard DOM API to list listeners from page code; that is deliberate, and it is why debugging needs DevTools. Inline handlers written as attributes (`onclick="..."`) and `el.onclick = fn` properties also appear in the pane.

### Event listener breakpoints

In Sources, the **Event Listener Breakpoints** section lets you pause when *any* handler for a given event type runs — for example, every `click` or every `keydown`. When you do not know which code reacts to a click, enable Mouse → click, click the element, and the debugger stops inside the first handler that runs. Combined with "Ancestors" in the Elements pane, this finds handlers hidden behind delegation. The `monitorEvents($0, 'click')` Console helper is a lighter alternative that only logs each event as it fires.

### Diagnosing common problems

- **Handler runs twice.** The pane shows two identical entries: the listener was added twice, typically in a component that re-runs setup without cleanup. Note `addEventListener` ignores an exact duplicate (same function reference, same capture flag), so two entries mean two *different* function objects — often an inline arrow function created on each render.
- **Scroll is janky with a warning about non-passive listeners.** A `touchstart` or `wheel` listener without `passive: true` can force the browser to wait for JavaScript before scrolling. The pane's `passive` field confirms which listener is responsible ([[b3-event-listener-options]]).
- **Memory grows as you navigate.** Listeners on `window` from components that were removed keep their closures alive. Select `<body>`, check the Window entries, and compare before and after navigation; see [[b3-remove-event-listener]].

## How it works internally

Each Elements feature maps to Chrome DevTools Protocol domains. The tree is served lazily by the `DOM` domain: only expanded nodes are sent, which is why huge pages stay responsive. Styles come from `CSS.getMatchedStylesForNode`, which asks the style engine for the same matched-rule list it used during style recalculation — DevTools does not re-implement the cascade, it reports the engine's own answer. Listeners come from `DOMDebugger.getEventListeners`, which reads the engine's internal listener list that page scripts cannot access. Overlays are drawn by the renderer itself on top of the page, so they line up with real layout boxes.

## In real systems

Design-system teams use the Styles pane to answer "why does this component look different here?", usually an inherited property or a more specific page-level rule. Accessibility audits start in Elements, using the Accessibility tab next to Styles to see the computed role and name. Teams investigating third-party scripts use DOM breakpoints to catch which script injects an unwanted element. And when a production-only bug appears, Elements plus Computed on the live site often find the cause without a local repro.

## Common mistakes

- **Reading source HTML instead of the live DOM.** If a script changed the page, View Source is out of date. Always inspect.
- **Fixing a struck-through rule.** Editing the losing declaration does nothing; find the winner above it.
- **Assuming an element has no listener.** Check with Ancestors enabled; delegation hides listeners on parents.
- **Using `!important` to win a specificity fight seen in Styles.** It works once and starts an escalation; restructure selectors or use cascade layers.
- **Forgetting the user-agent stylesheet.** Unexpected margins on `body`, `h1` or `ul` come from browser defaults, shown at the bottom of Styles.

## Interview perspective

**"A CSS change you made has no effect. How do you debug it?"** Inspect the element; confirm the rule appears in Styles at all (if not, the selector does not match or the stylesheet did not load — check Network). If it appears struck through, find the winning declaration and compare specificity and order. If it has a warning icon, the value is invalid. If it is inactive, the property does not apply in that layout context.

**"How would you find what happens when a button is clicked in an unfamiliar codebase?"** Event Listeners pane with Ancestors on; or an Event Listener Breakpoint on `click` and step in. Mention delegation and framework wrappers.

```quiz
Q: In the Styles pane, `color: white` on `.primary` is struck through and `color: #333` from `.toolbar button` is not. What is the most likely reason?
- [ ] `.primary` appears later in the stylesheet
- [x] `.toolbar button` has higher specificity (0,1,1) than `.primary` (0,1,0)
- [ ] `white` is not a valid colour value
- [ ] Inherited values always beat direct ones
> Specificity is compared before source order, so the later `.primary` loses. An invalid value would show a warning icon rather than a strike, and inherited values have the lowest priority, not the highest.
```

```quiz
Q: A button has no entries in the Event Listeners pane when "Ancestors" is unchecked, yet clicking it works. Why?
- [ ] DevTools cannot show click listeners
- [ ] The button uses a CSS-only interaction
- [x] A listener on an ancestor (for example, the app root) handles the click through event delegation
- [ ] The listener was registered with `once: true` and already removed
> Clicks bubble to ancestors, so a single listener high in the tree can handle every button. React 17+ attaches its listeners at the root container. A `once` listener that already ran would not explain a click that keeps working.
```

```quiz
Q: An element has `width: 300px; padding: 10px; border: 2px solid` and default `box-sizing`. What total width does the box model diagram account for?
- [ ] 300px
- [ ] 320px
- [x] 324px
- [ ] 296px
> With `content-box`, width sets the content area only: 300 + 2 × 10 padding + 2 × 2 border = 324. With `border-box` the total would stay at 300.
```

## Practice

1. On any site, find an element whose text colour is inherited. In Computed, expand `color` and follow it to the ancestor rule that sets it.
2. Create a page with a flex row of three cards where one card's long word overflows. Use the flex overlay to see the overflow, then fix it with `min-width: 0` and confirm in the box model.
3. Use a DOM breakpoint (subtree modifications) on a list that a script updates, and identify the line that adds items.
4. Use an Event Listener Breakpoint on `click` to find the handler behind a button on a site you did not write.

## Quick revision {#quick-revision}

- Elements shows the **live DOM**, not source HTML; `$0` is the selected node in the Console.
- Styles lists matching rules in priority order; struck = lost cascade, warning icon = invalid, info icon = inactive.
- `:hov` forces states; `.cls` toggles classes; checkboxes disable declarations; edits vanish on reload.
- DOM breakpoints pause on subtree, attribute or removal changes.
- Computed shows final values; expand a property to trace every declaration that set it.
- Box model diagram: `content-box` width excludes padding and border; `border-box` includes them.
- Layout pane: grid/flex overlays with line numbers, gaps and free space.
- Event Listeners pane: handlers, node, capture/passive/once; "Ancestors" reveals delegated handlers.
- `getEventListeners($0)` and `monitorEvents($0, 'click')` are DevTools Console utilities, not page APIs.

## Key takeaways {#key-takeaways}

- The Elements panel reports the browser's own cascade and layout results; trust it over reading CSS files.
- Styles explains *which* rule wins; Computed explains *what* value results and *where* it came from.
- The box model diagram and layout overlays turn sizing and alignment bugs into visible numbers.
- Listeners may live on ancestors; delegation and frameworks move them away from the element you click.
- Every edit in Elements is a disposable experiment; copy confirmed fixes back to source.
