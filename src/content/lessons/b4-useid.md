---
summary: useId generates a unique, stable ID for each component instance that is the same on the server and on the client. You will learn why hand-made IDs break with reusable components and server rendering, how React derives the ID from the component's position in the tree, and how to use it correctly for labels and ARIA attributes.
difficulty: intermediate
minutes: 25
objectives:
  - Explain why hard-coded IDs, counters and Math.random fail for reusable components and server rendering
  - Use useId to connect labels, descriptions and ARIA attributes in a reusable component
  - Derive several related IDs from one useId call
  - Explain how React keeps the ID identical between server and client and what identifierPrefix is for
  - Recognise the wrong uses of useId, such as list keys
---

## Introduction

HTML connects elements through IDs. A `<label htmlFor="email">` is tied to `<input id="email">`, so clicking the label focuses the input and screen readers announce the label when the input gets focus. ARIA attributes work the same way: `aria-describedby="email-hint"` points at the element with `id="email-hint"`.

The rule that makes this work is also the problem: an ID must be **unique in the whole document**. Write a reusable `<EmailField>` component with `id="email"` hard-coded, render it twice on a page, and you have two elements with the same ID. Clicking the second label focuses the first input, and assistive technology reads the wrong description.

The obvious fixes each break something. A global counter (`id = 'field-' + counter++`) gives different numbers on the server and on the client, and it increments again on every render. `Math.random()` is different every render and between server and client. Both cause [[b4-hydration-mismatches|hydration mismatches]] when the page is server-rendered.

**`useId`** solves all of this with one call:

```tsx title="Signature"
const id = useId();
```

It returns a string that is unique within the React app, stays the same for that component instance across re-renders, and is identical on the server and the client. It takes no arguments.

## Before you start

- **Labels and form controls** — see [[b4-accessible-forms]].
- **Server rendering and hydration** — why server HTML and the first client render must match. See [[b4-ssr]] and [[b4-hydration]].
- **Hooks rules** — `useId` must be called at the top level of a component like any hook. See [[b4-rules-of-hooks]].

## Using useId for a reusable field

```jsx title="Field.jsx"
function PasswordField({ label }) {
  const id = useId();
  const hintId = `${id}-hint`;

  return (
    <div style={{ marginBottom: 12 }}>
      <label htmlFor={id}>{label}</label>{' '}
      <input id={id} type="password" aria-describedby={hintId} />
      <p id={hintId} style={{ fontSize: 12, margin: 0 }}>
        At least 12 characters.
      </p>
    </div>
  );
}

function App() {
  return (
    <form>
      <PasswordField label="Password" />
      <PasswordField label="Confirm password" />
    </form>
  );
}
```

Each `PasswordField` instance gets its own ID — in React 19.2 they look like `_r_0_` and `_r_1_` on the client — so the two labels and the two hints point at the right inputs. Click the second label in the preview and the second input receives focus.

Notice the pattern for related elements: call `useId` **once** and build the other IDs from it with a suffix (`-hint`, `-error`, `-label`). One call per component is enough, and the suffixes keep the IDs readable in the DOM. Calling `useId` several times also works, but every call is another hook to keep in order.

For a plain label, nesting is an alternative that needs no ID at all: `<label>Password <input type="password" /></label>`. You still need IDs for `aria-describedby`, `aria-labelledby`, `aria-controls` and similar attributes, which cannot be expressed by nesting. Accessibility patterns built on `useId` are covered in [[b4-useid-accessibility]].

## What the ID looks like, and why not to care

The format is intentionally opaque and has changed across versions: React 18 produced IDs like `:r0:`, React 19.1 used `«r0»`, and React 19.2 produces `_r_0_` on the client (server-rendered IDs use an uppercase `R`, such as `_R_1_`). The 19.2 format was chosen so the ID is valid in CSS selectors and `view-transition-name`; the earlier colon format needed escaping in `querySelector`. Treat the value as a black box: do not parse it, style by it, or store it.

## How it works internally

React cannot use a counter because render order is not guaranteed to match between server and client, and concurrent rendering can render components out of order or more than once ([[b4-concurrent-rendering]]). Instead, the ID is derived from the component's **position in the tree**: React encodes the path of parent-child indices from the root down to the component, plus the index of the `useId` call within the component. The server and the client build the same tree from the same props, so the path — and therefore the ID — is the same on both sides, even if siblings stream in a different order or hydrate selectively ([[b4-selective-hydration]]).

For components that only ever mount on the client, React uses a global counter, which is safe there because there is no server HTML to match. The ID is stored in the hook's slot on the fiber ([[b4-fiber]]), so re-rendering returns the same value; it changes only if the component unmounts and mounts again (including a `key` change).

This has one practical consequence: the server and client trees must have the same shape. If a component renders something different on the client during hydration (for example `typeof window !== 'undefined' ? <A /> : <B />`), positions shift and IDs can mismatch along with the rest of the markup.

### Multiple roots and identifierPrefix

IDs are unique within one React root. If a page has two independent roots — common when React is embedded in a non-React page, or when two apps share one document — both may generate `_r_0_`. Pass a distinct `identifierPrefix` to each root (and use the same prefix on the server render) to keep them apart:

```jsx title="Prefix.jsx"
function Probe() {
  const id = useId();
  return <p id={id}>My id is {id}</p>;
}

const first = createRoot(document.body.appendChild(document.createElement('div')), {
  identifierPrefix: 'shop-',
});
first.render(<Probe />);

const second = createRoot(document.body.appendChild(document.createElement('div')), {
  identifierPrefix: 'chat-',
});
second.render(<Probe />);
```

The two paragraphs show different IDs, each containing its root's prefix (in React 19.2, `_shop-r_0_` and `_chat-r_1_`). The same option exists on `hydrateRoot`, `renderToString` and `renderToPipeableStream`.

## Common mistakes

> [!MISTAKE] Using useId for list keys
> Keys must come from the data, so React can match items between renders ([[b4-keys]]). An ID generated inside a list item cannot be its key (the key is needed before the item renders), and IDs generated in the parent are tied to position, not to the item. Use the item's own `id`.

**Using it for data IDs.** `useId` is for linking DOM elements. A new database row or a client-side entity needs `crypto.randomUUID()` or an ID from the server, created in an event handler.

**Generating IDs with `Math.random()` or a module counter in render.** These differ between server and client and change on every render. Even on a client-only app they change on each render, so `aria-*` links and CSS that depend on them break.

**Calling it conditionally or in a loop.** It is a hook. For a list of items that each need an ID, call `useId` once and suffix with the item's stable id (`${id}-${item.id}`), or make each item its own component.

**Expecting the same string across versions.** Snapshot tests that contain the raw ID break on React upgrades; query by role or label instead ([[b4-testing-queries]]).

## Interview perspective

**"Why does useId exist?"** Reusable components need unique IDs for accessibility attributes, and those IDs must match between server and client to hydrate. Counters and random values fail one or both requirements.

**"How does React keep the ID the same on server and client?"** It derives the ID from the component's path in the tree and the hook's position, not from render order. Mention `identifierPrefix` for multiple roots.

**Follow-ups.** "Can you use it for keys?" No. "Is it stable across re-renders?" Yes, for the lifetime of the component instance. "What does it return on the client-only path?" Still a unique string, from a global counter.

## Practice

1. Add an error message to `PasswordField` that appears when the value is shorter than 12 characters, and connect it with `aria-describedby` alongside the hint (the attribute accepts a space-separated list).
2. Build a `<Tabs>` component where each tab button has `aria-controls` pointing to its panel and each panel has `aria-labelledby` pointing back. Derive every ID from one `useId` call.
3. Explain why `const id = 'field-' + Math.random()` causes a hydration mismatch, and why moving it into `useState(() => ...)` does not fully fix it.

```quiz
Q: Why does React derive useId values from the component's position in the tree instead of a counter?
- [ ] Counters are slower than tree traversal
- [x] Render order can differ between server and client, but the tree shape is the same, so position gives matching IDs
- [ ] Counters cannot produce strings
- [ ] Position-based IDs are shorter
> Streaming, Suspense and concurrent rendering mean components are not guaranteed to render in the same order on both sides, so a counter would assign different numbers. The tree path is identical when both sides render the same tree, which keeps hydration consistent.
```

```quiz
Q: Which is a correct use of useId?
- [ ] `items.map(item => <Row key={useId()} />)`
- [ ] Generating the ID for a new comment before saving it to the database
- [x] Connecting an input to its hint with `aria-describedby`
- [ ] Building a CSS class name that a stylesheet targets
> useId exists to link DOM elements for accessibility. Keys must come from data (and hooks cannot be called in a loop), database IDs need real unique identifiers created outside render, and the format is opaque, so stylesheets should not depend on it.
```

## Quick revision {#quick-revision}

- `useId()` → unique, stable-per-instance string that matches between server and client.
- Purpose: `htmlFor`/`id`, `aria-describedby`, `aria-labelledby`, `aria-controls` in reusable components.
- One call per component; derive related IDs with suffixes (`${id}-hint`).
- Derived from tree position plus hook index, not render order; client-only mounts use a counter.
- Format is opaque and version-dependent (`:r0:` in 18, `«r0»` in 19.1, `_r_0_` in 19.2).
- Multiple roots: `identifierPrefix` on `createRoot`/`hydrateRoot` and the server renderer.
- Not for keys, data IDs or CSS hooks.

## Key takeaways {#key-takeaways}

- Hard-coded, counted or random IDs break reusable components or server rendering; useId fixes both.
- React keeps the ID consistent by deriving it from where the component sits in the tree.
- Use one useId per component and suffix it for related elements.
- It is a DOM-linking tool for accessibility, not a general-purpose unique ID generator.
