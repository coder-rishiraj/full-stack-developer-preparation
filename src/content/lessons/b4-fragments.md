---
summary: A Fragment lets a component return several elements without wrapping them in an extra DOM node. You will learn why the one-root rule exists, when a wrapper `div` breaks HTML or CSS, the difference between the `<>` shorthand and `<Fragment>`, and how keyed Fragments render several elements per list item.
difficulty: beginner
minutes: 25
objectives:
  - Explain why a component must return a single root and how a Fragment satisfies that without adding a DOM node
  - Identify layouts where a wrapper `div` breaks valid HTML, CSS Grid/Flexbox or accessibility, and fix them with Fragments
  - Choose between the `<>` shorthand and `<Fragment>`, and use a keyed Fragment inside `map`
  - Predict when wrapping or unwrapping a Fragment preserves or resets child state
---

## Introduction

Try to return two elements from a component and the compiler stops you:

```jsx
function Columns() {
  return <td>Name</td><td>Email</td>; // SyntaxError: Adjacent JSX elements must be wrapped
}
```

JSX compiles to a function call that returns one value, so a component can return one root. The obvious fix — wrap everything in a `<div>` — often works, but not here: a `<div>` inside a `<tr>` is invalid HTML, and the browser will move it out of the table. You need a way to group elements for React without adding anything to the page.

That is a **Fragment**: a wrapper that exists in the React tree but produces no DOM node. Its children are inserted directly into the parent.

```jsx title="Columns.jsx"
function Columns() {
  return (
    <>
      <td>Name</td>
      <td>Email</td>
    </>
  );
}

export default function App() {
  return (
    <table>
      <tbody>
        <tr>
          <Columns />
        </tr>
      </tbody>
    </table>
  );
}
```

The resulting DOM is `<tr><td>Name</td><td>Email</td></tr>`, with no trace of the Fragment.

## Before you start

- **JSX children and the one-root rule.** See [[b4-jsx-children]].
- **React elements and nodes**, including arrays of nodes. See [[b4-react-values]].
- **Keys in lists.** See [[b4-keys]]; this lesson only covers keys on Fragments.

## The intuition

A Fragment is like a paper clip holding several sheets together while you hand them to someone. The recipient files the sheets individually in the folder; the clip does not end up in the folder. A wrapper `div` is more like an envelope: it goes into the folder too, and anything that cares about the folder's direct contents now sees an envelope instead of the sheets.

## Why the extra `div` is a problem

"Wrap it in a div" is harmless in many places, which is why it is easy to overuse. Four situations where it is not:

**HTML content models.** Some elements only allow specific children: `<tr>` allows `<td>` and `<th>`; `<ul>` and `<ol>` allow `<li>`; `<dl>` allows `<dt>`, `<dd>` (and `<div>` groups); `<select>` allows `<option>` and `<optgroup>`. A `div` there is invalid. When the browser parses such HTML (for example server-rendered output) it repairs the tree by moving nodes, and the DOM no longer matches what React expects, causing hydration errors ([[b4-hydration-mismatches]]). React also warns in development, for example "In HTML, `<div>` cannot be a child of `<tr>`."

**CSS layout.** Flexbox and Grid lay out an element's *direct* children. In `display: grid` with `grid-template-columns: 1fr 1fr 1fr`, three children fill a row. If a component returns its three cells inside a `div`, the grid sees one child, and the three cells stack inside one column. Selectors like `.list > li` and `:first-child` stop matching for the same reason.

**Accessibility.** Screen readers interpret structure. A list whose items are wrapped in a stray `div` may no longer be announced as a list of *n* items, and ARIA roles such as `role="row"` expect particular children.

**DOM size.** Each wrapper is a real node the browser must create, style and lay out. One is nothing; thousands of rows each with a pointless wrapper add up.

Fragments solve all four by not existing in the DOM.

## React.Fragment and keyed Fragments {#b4-react-fragment}

**`React.Fragment`** is a built-in component that groups children without rendering any DOM element. It has two syntaxes: the shorthand `<>…</>`, and the full form `<Fragment>…</Fragment>`, imported from `react`. The full form exists because it can take a **`key`**, which the shorthand cannot — and keys are needed when a Fragment is produced in a loop.

### The two syntaxes

```jsx
import { Fragment } from 'react';

// Shorthand: no import needed, no attributes allowed
<>
  <h2>Title</h2>
  <p>Body</p>
</>

// Full form: identical output, accepts key
<Fragment>
  <h2>Title</h2>
  <p>Body</p>
</Fragment>
```

Both compile to an element whose type is the special `Fragment` value; the automatic JSX runtime imports it for you when you use `<>` ([[b4-jsx-transformation]]). Use the shorthand by default. `<Fragment>` is needed only when you must pass a `key`. In React 19 `key` is the only prop Fragment accepts (an experimental `ref` on Fragments exists in canary builds, not in stable React 19).

### Keyed Fragments in lists

When each item of a list renders *several* sibling elements, the Fragment is the outermost element returned by `map`, so it is what needs the key. A description list is the classic case: each term is a `<dt>` followed by its `<dd>`, and `<dl>` does not allow wrapping them in arbitrary elements.

```jsx title="Glossary.jsx"
import { Fragment } from 'react';

function Glossary({ terms }) {
  return (
    <dl>
      {terms.map((t) => (
        <Fragment key={t.id}>
          <dt>{t.term}</dt>
          <dd>{t.definition}</dd>
        </Fragment>
      ))}
    </dl>
  );
}

export default function App() {
  return (
    <Glossary
      terms={[
        { id: 1, term: 'JSX', definition: 'Syntax that compiles to element calls' },
        { id: 2, term: 'Key', definition: 'Identity of an item among siblings' },
      ]}
    />
  );
}
```

The rendered HTML is:

```html
<dl><dt>JSX</dt><dd>Syntax that compiles to element calls</dd><dt>Key</dt><dd>Identity of an item among siblings</dd></dl>
```

The key lets React match each *pair* to its data item when the list is reordered, filtered or added to, exactly as it would for a single `<li>` ([[b4-stable-keys]]). Writing `<>` with a key is a syntax error, and putting the key on the inner `<dt>` instead does nothing for the list, because `<dt>` is not a direct child of the array; React warns about missing keys in that case.

Table rows that expand into a detail row use the same pattern:

```jsx
{orders.map((order) => (
  <Fragment key={order.id}>
    <tr><td>{order.id}</td><td>{order.total}</td></tr>
    {expanded.has(order.id) && (
      <tr className="detail"><td colSpan={2}>{order.notes}</td></tr>
    )}
  </Fragment>
))}
```

### How React treats a Fragment

A Fragment is a node in React's tree but not in the DOM. During reconciliation React does compare Fragments: a Fragment's type and key are part of a child's identity, like any other element ([[b4-component-identity]]). This has one practical consequence for state. Wrapping a single child in a Fragment at the top level of what a component returns does not reset the child: React treats `<Child />` and `<><Child /></>` as the same position. Two levels of Fragment, `<><><Child /></></>`, do change the structure, and the child's state is reset. Wrapping in a real `<div>` always changes the structure and resets the child. Avoid toggling wrappers conditionally around stateful children; render the same structure and change what is inside it.

Arrays behave much like keyed Fragments, since React accepts arrays of nodes as children. `return [<td key="a">A</td>, <td key="b">B</td>]` works, but every item then needs a key even though the list is static, and the commas and brackets are noisier. A Fragment is the idiomatic way to return a fixed group.

### What a Fragment cannot do

Because it produces no DOM node, a Fragment cannot take `className`, `style`, event handlers or a ref to a DOM node. If you need any of those, you need a real element — and that is fine; a `<div>` is right when you actually want a box to style or a target for a click handler. Fragments also do not affect CSS: their children are styled exactly as if they were written directly inside the parent.

## In real systems

- **Table and list components** in design systems return `<>` from row and cell sub-components so that consumers can compose them inside `<table>`/`<ul>` without invalid markup.
- **Layout components** that place children in a CSS Grid pass `children` straight through; sub-components return Fragments so the grid sees each cell.
- **Conditional groups** — `{isAdmin && (<><Divider /><AdminLinks /></>)}` — show or hide several siblings together without a wrapper.
- **Code review habit:** a `div` with no class, no role and no handler is usually a Fragment waiting to happen.

## Common mistakes

- **Wrapping table cells, list items or grid cells in `div`s.** Invalid HTML or broken layout; use a Fragment.
- **Putting `key` on `<>`.** Not allowed; use `<Fragment key={…}>`.
- **Keying the inner element** instead of the Fragment returned from `map`. The key belongs on the outermost element of each item.
- **Expecting a Fragment to accept `className` or `onClick`.** It renders nothing to attach them to; use an element.
- **Toggling a wrapper** around a stateful component (`wrapped ? <div><Form /></div> : <Form />`). The change of structure resets the form's state.

## Interview perspective

**"What is a Fragment and why use it?"** A way to return multiple children without a DOM wrapper; matters for valid HTML (tables, lists), CSS Grid/Flexbox direct-child layouts, accessibility and DOM size.

**"`<>` vs `<Fragment>`?"** Same output; only the full form takes a `key`, needed when the Fragment is the item returned from `map`.

**Follow-up: "Fragment vs returning an array?"** Both are valid; arrays need keys on every item even when static, Fragments do not. Strong answers mention that Fragments still participate in reconciliation, so adding or removing nested wrappers can reset state.

```quiz
Q: A `Glossary` maps each term to a `<dt>` and a `<dd>`. Where should the key go?
- [ ] On the `<dt>`, since it comes first
- [ ] On both the `<dt>` and the `<dd>`
- [x] On a `<Fragment key={t.id}>` wrapping the pair, because that is the element returned from `map`
- [ ] On `<>`, written `<key={t.id}>`
> React matches the direct children of the array, which are the Fragments. Keys on inner elements do not identify list items, and the shorthand syntax cannot take attributes at all.
```

```quiz
Q: A grid container has `grid-template-columns: repeat(3, 1fr)`. A child component returns its three cells inside a `div`. What happens?
- [ ] The three cells fill one row, as intended
- [x] The grid sees one child, so all three cells end up inside a single grid column
- [ ] React removes the `div` automatically
- [ ] CSS Grid ignores elements without classes
> Grid and Flexbox lay out direct children only. The wrapper becomes the single grid item and the cells are laid out inside it as normal blocks. Returning a Fragment makes the three cells direct children of the grid.
```

## Practice

1. Build a `Table` that renders a list of users, where each `UserRow` component returns two `<td>` cells via a Fragment. Inspect the DOM and confirm no extra nodes.
2. Render an FAQ as a `<dl>` with keyed Fragments; then sort it and confirm with React DevTools that each pair keeps its identity.
3. Make a three-column CSS Grid, render cells from a component that wraps them in a `div`, observe the broken layout, and fix it.

## Quick revision {#quick-revision}

- A component returns one root; a Fragment groups children without a DOM node.
- Wrapper `div`s break HTML content models (`tr`, `ul`, `dl`, `select`), Grid/Flexbox direct-child layout, child selectors and accessibility.
- `<>…</>` shorthand: no import, no attributes. `<Fragment>…</Fragment>`: same output, accepts `key` (its only stable prop in React 19).
- In `map`, the Fragment is the outer element, so it carries the key.
- Fragments take no `className`, `style`, handlers or DOM refs — use an element when you need those.
- Fragments are part of the React tree: `<Child />` ↔ `<><Child /></>` keeps state; two nested Fragments or a `div` wrapper resets it.
- Arrays also work as multiple children but need keys on every item.

## Key takeaways {#key-takeaways}

- Fragments solve the one-root rule without adding DOM nodes.
- Reach for a Fragment whenever the parent cares about its direct children: tables, lists, description lists, grids, flex rows.
- Use the shorthand by default and `<Fragment key>` when rendering groups from a list.
- A real element is still the right choice when you need a styled box or an event target.
- Changing wrapper structure around a stateful component can reset its state, so keep structure stable.
