---
summary: Shadow DOM lets an element own a private DOM subtree whose markup and styles are isolated from the rest of the page. You will learn what a shadow root is, how encapsulation of selectors, styles and events really works, how slots project the page's content into a component, and where the isolation stops.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what a shadow host, shadow root and shadow tree are, and attach one with attachShadow
  - Predict which queries and CSS rules cross the shadow boundary and which do not
  - Use named and default slots to project light DOM content into a shadow tree
  - Explain event retargeting, composed events and composedPath
  - Compare open and closed modes and state honestly what each does and does not protect
---

## Introduction

Imagine you ship a date-picker widget that other teams drop into their pages. Their CSS has a rule `button { background: hotpink }` and your picker's buttons turn pink. Their script runs `document.querySelectorAll('.title')` to update the page heading and accidentally changes your widget's internal title too. Your widget's internals are public by default, because the DOM is one big shared tree with one global set of styles.

**Shadow DOM** solves this by letting an element hold a separate, hidden DOM tree. The page sees the element as a single tag; its internal markup lives in a **shadow tree** that ordinary page selectors and page styles do not reach, and the shadow tree's own styles do not leak out. It is the encapsulation half of **Web Components**, the browser-native component model alongside custom elements (`customElements.define`) and `<template>`.

You meet Shadow DOM even if you never write it. The browser's own `<video>` controls, `<input type="range">` slider and `<details>` marker are built from internal shadow trees, which is why page CSS cannot style their insides directly. Design systems such as Shoelace or Adobe Spectrum, Salesforce Lightning components, and many embeddable widgets (chat bubbles, payment forms, maps) use it to stay unaffected by the host page.

## Before you start

- [[b3-dom]] and [[b3-dom-tree-model]] — the DOM as a tree of nodes.
- [[b3-dom-traversal]] — `parentNode`, `childNodes`, and why a shadow root's child has no `parentElement`.
- [[b3-dom-selecting]] — `querySelector`, which this lesson shows stopping at the shadow boundary.
- [[b3-event-bubbling]] — how events travel up the tree, needed for retargeting.

## The intuition

Think of a shadow host as a **sealed appliance**. From outside you see a box with a few sockets (slots) where you plug things in and a label on the front. Inside are wires and circuit boards the manufacturer arranged. You cannot accidentally rewire it by reaching into the room, and the appliance's internal paint does not change the colour of your walls.

The analogy stops working in one important place: the seal is about *accidental* interference, not security. Any script on the page runs with the same privileges as the component, and in open mode it can open the box with one property read. Shadow DOM is a style-and-structure boundary, not a security boundary.

## The pieces: host, shadow root, shadow tree, light DOM

- The **shadow host** is the ordinary element that owns the hidden tree, such as `<user-card>`.
- The **shadow root** is a special node (a `ShadowRoot`, which is a kind of `DocumentFragment`) attached to the host. It is the root of the hidden tree.
- The **shadow tree** is everything under the shadow root.
- The **light DOM** is the host's normal children, written by whoever uses the component. They stay in the main document tree.

```mermaid title="A host with light DOM children and a shadow tree"
flowchart TD
  B["body"] --> H["user-card (host)"]
  H --> LS["span slot=name: Ada (light DOM)"]
  H --> LT["text: Engineer (light DOM)"]
  H -.-> SR["#shadow-root (open)"]
  SR --> ST["style"]
  SR --> P["p.title"]
  P --> S1["slot name=name"]
  SR --> S2["slot (default)"]
```

What renders is the shadow tree, with each light DOM child shown at the slot it is assigned to. The light DOM nodes do not move in the DOM; they are only *rendered* at the slot position. That is called the **flattened tree**.

## Creating a shadow tree

```js title="shadow-basics.js"
document.body.innerHTML = `<user-card id="card"><span slot="name">Ada</span>Engineer</user-card>
<p class="title">Page title</p>`;
const host = document.getElementById('card');
const root = host.attachShadow({ mode: 'open' });
root.innerHTML = `
  <style>p { color: red; } :host { display: block; }</style>
  <p class="title">Card: <slot name="name">Anonymous</slot></p>
  <slot></slot>`;

console.log(document.querySelectorAll('.title').length);
console.log(root.querySelectorAll('.title').length);
console.log(host.shadowRoot === root, root.host === host, root.mode);
console.log(root.toString(), root.getRootNode() === root);

const p = root.querySelector('p');
console.log(p.getRootNode() === root, p.isConnected, host.contains(p));

try { host.attachShadow({ mode: 'open' }); } catch (e) { console.log(e.name); }
try { document.createElement('img').attachShadow({ mode: 'open' }); } catch (e) { console.log(e.name); }
```

```output
1
1
true true open
[object ShadowRoot] true
true true false
NotSupportedError
NotSupportedError
```

Read the output line by line. There are two elements with class `title` on the page, but `document.querySelectorAll` finds only one — the page's own paragraph — because **selectors do not cross into shadow trees**. Querying the shadow root finds only the internal one. `host.shadowRoot` returns the root because the mode is `open`, and `root.host` points back to the host.

`p.getRootNode()` is the shadow root, not the document: a shadow tree is a separate tree. The paragraph is still connected to the document (`isConnected` is true and it renders), but `host.contains(p)` is false, because `contains` looks at ordinary descendants and the shadow tree is not a descendant of the host in that sense.

Finally, an element can have only one shadow root, and only certain elements may host one: custom elements with a hyphenated name and a fixed list of standard elements such as `div`, `span`, `section`, `article`, `p`, `header`, `footer`, `main`, `nav`, `aside`, `blockquote`, `body` and the headings. Elements like `img` and `input` cannot, and `attachShadow` throws `NotSupportedError`.

In real components this code sits in a custom element's constructor (`class UserCard extends HTMLElement { constructor() { super(); this.attachShadow(...) } }`). Shadow roots can also be created without JavaScript using **declarative Shadow DOM**: `<template shadowrootmode="open">` inside the host, supported in Chrome 111+, Safari 16.4+ and Firefox 123+, which lets server-rendered HTML include shadow trees.

## Style encapsulation

Styles inside a shadow tree apply only to that tree. The `p { color: red }` rule above colours the card's paragraph and nothing else on the page; the page's `p` rules do not reach the card's paragraph. That two-way scoping is the main reason teams adopt Shadow DOM.

The boundary is not airtight, and the exceptions are designed:

- **Inheritance crosses it.** Inherited properties such as `color`, `font-family` and `line-height` flow from the host into the shadow tree like they flow into any child. A component therefore picks up the page's font unless it sets its own.
- **CSS custom properties cross it.** `--brand-color` set on the page is readable inside with `var(--brand-color)`. This is the standard theming mechanism for components.
- **`:host`** inside the shadow styles selects the host element, with low priority so the page's rules on the host win. `:host(.compact)` matches only when the host has that class.
- **`::slotted(selector)`** styles light DOM children assigned to slots, but only the top-level slotted elements, not their descendants.
- **`::part(name)`** lets the page style internal elements the component explicitly exposes with `part="name"`.

## Slots: projecting light DOM content

A **slot** is a placeholder in the shadow tree where the host's light DOM children are displayed. A child with `slot="name"` goes to `<slot name="name">`; children without a `slot` attribute, including plain text, go to the default `<slot>` with no name. If nothing is assigned, the slot shows its own fallback content ("Anonymous" above).

```js title="slots.js"
document.body.innerHTML = `<user-card id="card"><span slot="name">Ada</span>Engineer</user-card>`;
const host = document.getElementById('card');
const root = host.attachShadow({ mode: 'open' });
root.innerHTML = `<p>Card: <slot name="name">Anonymous</slot></p><slot></slot>`;

const named = root.querySelector('slot[name=name]');
const def = root.querySelector('slot:not([name])');
console.log(named.assignedNodes().map(n => n.textContent));
console.log(def.assignedNodes().map(n => JSON.stringify(n.textContent)));
console.log(host.children.length, host.querySelector('span').assignedSlot === named);
```

```output
[ 'Ada' ]
[ '"Engineer"' ]
1 true
```

The `<span slot="name">` was assigned to the named slot and the text node "Engineer" to the default slot. The light DOM is unchanged: `host.children` still holds the span, and the page can still query and style it, because slotted content belongs to the page, not the component. `assignedSlot` tells a light DOM node where it is displayed. When assignments change, the slot fires a `slotchange` event.

## Events across the boundary

Events from inside a shadow tree are **retargeted**: when they reach listeners outside, `event.target` is changed to the host, so the page never sees the component's internal elements.

```js title="events.js"
document.body.innerHTML = `<div id="host"></div>`;
const host = document.getElementById('host');
const root = host.attachShadow({ mode: 'closed' });
root.innerHTML = `<button id="inner">Save</button>`;
console.log(host.shadowRoot);

document.addEventListener('click', (e) => {
  console.log('document sees target:', e.target.id, '| composedPath length:', e.composedPath().length);
});
root.getElementById('inner').addEventListener('click', (e) => {
  console.log('inside sees target:', e.target.id);
});
root.getElementById('inner').click();

let reached = false;
document.addEventListener('ping', () => { reached = true; });
root.getElementById('inner').dispatchEvent(new Event('ping', { bubbles: true }));
console.log('non-composed reached document:', reached);
root.getElementById('inner').dispatchEvent(new Event('ping', { bubbles: true, composed: true }));
console.log('composed reached document:', reached);
```

```output
null
inside sees target: inner
document sees target: host | composedPath length: 5
non-composed reached document: false
composed reached document: true
```

Inside, the target is the button; outside, it is the host. `composedPath()` returns the full propagation path, but from a listener outside a **closed** shadow root it hides the internal nodes, leaving host, body, html, document and window — five entries. In open mode the button and shadow root would appear too.

Whether an event leaves the shadow tree at all depends on its **`composed`** flag. Native user-interface events such as `click`, `input`, `keydown` and `focus` are composed. Events you create with `new Event` or `new CustomEvent` are not composed by default and stop at the shadow root, as the `ping` test shows. A component that wants the page to hear its custom event must dispatch it with `{ bubbles: true, composed: true }`, or dispatch it on the host itself (see [[b3-custom-events]]).

The outputs above were produced with jsdom, which implements the DOM Standard's shadow tree, slot and retargeting rules; rendering and CSS behaviour described in this lesson were not run.

## Open versus closed mode

With `mode: 'open'`, `host.shadowRoot` returns the root, so page scripts, tests and browser DevTools-based tooling can reach inside. With `mode: 'closed'`, `host.shadowRoot` returns `null`, and only code that kept the return value of `attachShadow` can reach the tree.

Closed mode is often misunderstood as protection. It is not. Code on the same page can patch `Element.prototype.attachShadow` before the component runs and capture every root, and extensions and DevTools can inspect closed roots anyway. Closed mode makes accidental access harder and makes testing harder too. Most libraries use open mode; the browser's own internal shadow trees for `<video>` and `<input>` are a separate, truly inaccessible kind.

## How it works internally

The browser keeps each shadow tree as its own node tree whose root is the shadow root, linked to the host. Selector matching and `getElementById` operate per tree, which is why queries stop at the boundary. Style resolution uses scoped style sheets: rules inside a shadow tree are matched only against that tree, and the cascade adds rules for ordering conflicts between the outer and inner context. Rendering builds the **flattened tree**, substituting slot elements with their assigned nodes, and lays that out.

Event dispatch computes the path once, then for each listener adjusts `target` to the nearest node in the listener's own tree. Focus behaves similarly: `document.activeElement` is the host when focus is inside its shadow tree, and `root.activeElement` gives the real element.

## In real systems

- **Design systems** built as Web Components (Lit, Stencil, Shoelace) use Shadow DOM so their buttons look the same in a React app, a Rails page or a CMS.
- **Third-party embeds** use it to avoid inheriting the host site's aggressive CSS resets.
- **Testing** tools needed special support: Playwright locators pierce open shadow roots by default; plain `querySelector` does not.
- **Accessibility** across the boundary is an active area: `aria-labelledby` cannot reference an `id` in a different tree, so labels and inputs must live in the same tree or use newer techniques.
- **Forms**: an `<input>` inside a shadow tree is not part of an outer `<form>`; components use form-associated custom elements (`ElementInternals`) to participate.

## Trade-offs and alternatives

| Approach | Isolates styles | Isolates queries | Cost |
|---|---|---|---|
| Shadow DOM | Both directions, except inherited props and custom properties | Yes | Harder global theming, forms and ARIA across trees |
| CSS Modules / scoped class names | Outgoing only (by unique names) | No | Build step; page CSS can still hit your elements |
| `iframe` | Completely, plus a separate document | Yes | Heavy, sizing and communication via `postMessage` |
| Conventions (BEM) | By discipline only | No | No enforcement |

Choose Shadow DOM for components that must look and behave the same on pages you do not control. Inside a single app where you control all CSS, scoped class names are usually simpler.

## Common mistakes

- **Expecting `document.querySelector` to find internal elements.** Query `host.shadowRoot` instead.
- **Expecting page CSS to style the inside.** Expose theming with custom properties or `::part`.
- **Forgetting `composed: true`** on custom events meant for the page.
- **Treating closed mode as security.** It only hides `host.shadowRoot`.
- **Styling deep slotted content with `::slotted`.** It reaches only the top-level slotted elements; the page's own CSS styles the rest, since slotted content is light DOM.
- **Assuming fonts and colours are isolated.** Inherited properties flow in from the host.

## Interview perspective

**"What does Shadow DOM give you?"** Encapsulated markup and scoped styles for a component, with slots for composition and retargeted events. Mention that inherited properties and custom properties still cross, by design.

**"How do events behave across a shadow boundary?"** Retargeting sets `target` to the host outside; only `composed` events cross; `composedPath()` reveals the full path in open mode.

**Follow-up: "Open or closed?"** Prefer open; closed blocks testing and tooling and is not a security mechanism.

**Follow-up: "Shadow DOM versus Virtual DOM?"** Unrelated ideas: Shadow DOM is a browser encapsulation feature; a virtual DOM is a framework's in-memory description used to compute updates (see [[b4-virtual-dom]]).

```quiz
Q: A page has a rule `p { color: blue }` and a component's shadow tree contains a `<p>` with no styles of its own, while the host has `color: green`. What colour is the inner paragraph?
- [ ] Blue, because page rules apply everywhere
- [x] Green, because the page selector does not reach inside but colour is inherited from the host
- [ ] Black, because shadow trees reset all styles
- [ ] It depends on whether the mode is open or closed
> Page selectors do not match elements inside a shadow tree, so the blue rule is ignored, but `color` is an inherited property and flows from the host into the shadow tree. Mode affects only JavaScript access through `host.shadowRoot`, not styling.
```

```quiz
Q: A component calls `button.dispatchEvent(new CustomEvent('saved', { bubbles: true }))` on a button inside its shadow root. A listener on `document` does not fire. Why?
- [ ] Custom events never bubble
- [ ] The shadow root is in closed mode
- [x] The event is not composed, so it stops at the shadow root
- [ ] `document` listeners only receive native events
> Events created in script default to `composed: false`, which keeps them inside the shadow tree even when they bubble. Adding `composed: true` lets it cross; the open/closed mode has no effect on propagation.
```

## Practice

1. Build a `<badge-label>` with an open shadow root that shows a coloured pill. Theme it from the page with a `--badge-color` custom property.
2. Add a named `icon` slot and a default slot, with fallback content for the icon. Log `assignedNodes()` for each.
3. Make the badge dispatch a `badge-click` event that a `document` listener receives, and log `e.target` there.
4. Explain to a colleague why `aria-labelledby` pointing at an id outside the shadow tree does not work.

## Quick revision {#quick-revision}

- `host.attachShadow({ mode })` creates a `ShadowRoot`; one per element; only custom elements and certain elements (div, span, section, p, headings...) can host.
- Shadow tree is a separate tree: `getRootNode()` is the shadow root; document queries do not enter it.
- Styles are scoped both ways; inherited properties and CSS custom properties cross; `:host`, `::slotted`, `::part` are the bridges.
- Light DOM children stay in the page and render at `<slot>`s; named slots match `slot="..."`; default slot takes the rest; fallback shows when empty.
- Events are retargeted to the host outside; only `composed` events cross; native UI events are composed, `new Event` is not by default.
- Open: `host.shadowRoot` returns the root. Closed: returns `null`. Neither is a security boundary.
- Declarative Shadow DOM: `<template shadowrootmode="open">` for server-rendered shadow trees.

## Key takeaways {#key-takeaways}

- Shadow DOM gives an element a private subtree so its markup and styles cannot be hit by, or leak into, the page by accident.
- The boundary is deliberate and partial: inheritance, custom properties, `::part` and slots let the page theme and compose components.
- Slotted content remains in the page's light DOM; the shadow tree only decides where it renders.
- Events are retargeted to the host, and custom events need `composed: true` to leave.
- Encapsulation is about isolation from mistakes, not protection from hostile scripts.
