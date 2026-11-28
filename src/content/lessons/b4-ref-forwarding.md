---
summary: Ref forwarding lets a parent get a ref to a DOM node that lives inside a child component, which is how reusable inputs, buttons and dialogs let callers focus or measure them. You will learn why refs do not pass through components by default, how React 19 made `ref` an ordinary prop, how the older forwardRef API works, and how to combine a forwarded ref with the child's own.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why a ref placed on a function component does not reach its DOM by default
  - Implement ref forwarding with the React 19 ref prop and with forwardRef
  - Migrate a forwardRef component to the ref-as-prop style, including TypeScript types
  - Combine a forwarded ref with a component's own internal ref
  - Decide which DOM node, if any, a reusable component should expose
---

## Introduction

In [[b4-refs]] you attached refs to elements such as `<input>`, and React filled them with DOM nodes. Real applications rarely render bare `<input>`s, though. They render a design-system `<TextField>` that wraps the input with a label, an error message and some styling. Now the login page wants to focus the email field when the form loads, or focus the first invalid field when submission fails. It writes `<TextField ref={emailRef} />` — and what goes into `emailRef`?

A component is not a DOM node. `<TextField>` might render a `<div>`, a `<label>` and an `<input>`; React cannot guess which one the caller wants, and quietly exposing the component's internals would break encapsulation. So by default, React does not attach a ref to a function component at all. The component has to opt in by **forwarding** the ref: receiving it and placing it on the element of its choice.

How a component receives the ref changed in **React 19**. Before React 19, `ref` was a reserved attribute stripped out of props, and a component could receive it only by being wrapped in `forwardRef`. From React 19, function components receive `ref` as an ordinary prop. Both styles appear in real codebases today, so you need to read and write both.

## Before you start

- **Refs and the ref lifecycle** — what `ref.current` holds and when it is set. See [[b4-refs]].
- **Props and destructuring** — see [[b4-props]] and [[b4-props-destructuring]].
- **Function components** — see [[b4-function-components]].
- Optional: **class components**, where refs behave differently. See [[b4-class-components-foundations]].

## The intuition

Think of a ref as a parcel addressed "deliver to the input". When a parent puts it on a DOM element, the post office (React) delivers it directly. When the parent puts it on a component, the parcel arrives at a building with many rooms. The building has a receptionist — the component's code — and the parcel only reaches a room if the receptionist carries it there. Forwarding is the receptionist's decision: "parcels addressed to me go to the input in room 3". A building with no instructions keeps the parcel at reception, and the parent's ref stays empty.

## What happens without forwarding

Before React 19, passing a ref to a function component that ignored it produced a warning ("Function components cannot be given refs") and left the ref `null`. In React 19 the ref is just a prop: if the component does nothing with it, it is silently unused, and the ref stays `null`.

```jsx title="NotForwarded.jsx"
function TextField({ label }) {
  return (
    <label>
      {label} <input />
    </label>
  );
}

function App() {
  const ref = useRef(null);
  useEffect(() => {
    console.log('ref.current =', ref.current);
  }, []);
  return <TextField label="Email" ref={ref} />;
}
```

```output
ref.current = null
```

Class components are different: a ref on a class component receives the **component instance**, the object with `state`, `props` and your methods. That is how class-based libraries historically exposed methods to parents. It still works in React 19, but it exposes everything on the instance; [[b4-imperative-apis]] shows the modern, narrower approach.

## React 19 ref as a Prop {#b4-ref-as-prop}

**Ref as a prop** is the React 19 behaviour in which a function component receives the `ref` passed to it as a normal prop named `ref`, and forwards it by putting it on an element. No wrapper is needed.

```jsx title="RefAsProp.jsx"
function TextField({ label, ref, ...rest }) {
  return (
    <label>
      {label} <input ref={ref} {...rest} />
    </label>
  );
}

function SignupForm() {
  const emailRef = useRef(null);

  useEffect(() => {
    emailRef.current.focus();
    console.log('focused', emailRef.current.tagName, emailRef.current.name);
  }, []);

  return (
    <form>
      <TextField label="Email" name="email" ref={emailRef} />
      <TextField label="Name" name="name" />
    </form>
  );
}

function App() {
  return <SignupForm />;
}
```

```output
focused INPUT email
```

Walk through what happens. `SignupForm` renders `<TextField ref={emailRef} />`. React 19 passes `{ label, name, ref }` to `TextField` as props. `TextField` destructures `ref` and puts it on the `<input>`. During the commit React attaches the input node to `emailRef.current`, and the parent's effect focuses it. The second `TextField` receives no ref, so its `<input>` gets `ref={undefined}`, which React ignores.

Notice that `ref` can also travel inside a spread. If a component writes `<input {...props} />`, the `ref` goes along with every other prop, and the input receives it. That is convenient for thin wrappers, but be deliberate: a spread decides for you which element gets the ref.

### Which element should get the ref?

Forward the ref to the element a caller would reasonably want to act on: the `<input>` of a text field, the `<button>` of a button, the scrolling `<div>` of a list. The `<label>` or an outer wrapper `<div>` is usually the wrong choice, because focusing or reading `value` from it does nothing. If callers need something other than a DOM node — say, `open()` and `close()` on a dialog — expose a custom handle with [[b4-useimperativehandle]] instead.

### TypeScript

With ref as a prop, the ref is typed as part of the props. The simplest option for a component that wraps a single element is `ComponentProps<'input'>`, which already includes `ref` in React 19's types:

```tsx title="TextField.tsx"
import { useRef, type ComponentProps } from 'react';

type TextFieldProps = ComponentProps<'input'> & { label: string };

function TextField({ label, ref, ...rest }: TextFieldProps) {
  return (
    <label>
      {label} <input ref={ref} {...rest} />
    </label>
  );
}

function App() {
  const ref = useRef<HTMLInputElement>(null);
  return <TextField label="Email" ref={ref} />;
}
```

If you write the props yourself, type the prop as `ref?: React.Ref<HTMLInputElement>`, which accepts ref objects, callback refs and `null`.

### Version notes

Ref as a prop works only for **function components in React 19 and later**. Class components still receive the instance, not a `ref` prop. Because `ref` is now a prop, reading `element.ref` on a JSX element is deprecated: React 19 logs "Accessing element.ref was removed in React 19" and you should read `element.props.ref` instead. This matters only for libraries that inspect elements, such as ones using `cloneElement`.

## forwardRef — Legacy / Pre-React-19 {#b4-forwardref}

**`forwardRef`** is the API that, before React 19, was the only way for a function component to receive a ref. You wrap the component's render function in `forwardRef`, and React calls it with two arguments: the props (without `ref`) and the ref.

```jsx title="ForwardRefField.jsx"
const TextField = forwardRef(function TextField({ label, ...rest }, ref) {
  return (
    <label>
      {label} <input ref={ref} {...rest} />
    </label>
  );
});

function App() {
  const ref = useRef(null);
  useEffect(() => {
    console.log('forwardRef gave us', ref.current.tagName);
  }, []);
  return <TextField label="Email" ref={ref} />;
}
```

```output
forwardRef gave us INPUT
```

Several details are specific to this API and explain the code you will find in older libraries:

- **Two arguments.** `ref` is the *second* parameter, not a prop. Destructuring `ref` from the first argument gives `undefined`.
- **A different kind of component.** `forwardRef` returns a special object (its `$$typeof` is `Symbol(react.forward_ref)`), not a function. React DevTools shows it as `ForwardRef(TextField)`. Using a named function expression, as above, gives DevTools and error stacks a readable name; an anonymous arrow shows up as `ForwardRef` alone, which is why many codebases set `TextField.displayName = 'TextField'`.
- **Composition with `memo`.** To memoise a forwarding component you write `memo(forwardRef(...))`.
- **TypeScript generics put the ref type first:** `forwardRef<HTMLInputElement, TextFieldProps>((props, ref) => ...)`. That order is the reverse of how most people read the component, and a frequent source of type errors.

### Status in React 19

`forwardRef` **still works in React 19** with no warning, so existing code keeps running. But it is no longer needed for function components, and the React team has said it will be deprecated in a future version. New components should use ref as a prop. Library authors who support both React 18 and 19 often keep `forwardRef`, because React 18 does not pass `ref` as a prop.

### Migrating

Migration is mechanical: remove the wrapper, move `ref` into the destructured props, and fix the types.

```tsx title="Migration.tsx"
import { forwardRef, type ComponentProps } from 'react';

// Before (works in React 18 and 19)
const OldButton = forwardRef<HTMLButtonElement, ComponentProps<'button'>>(
  function OldButton(props, ref) {
    return <button ref={ref} {...props} />;
  },
);

// After (React 19+)
function NewButton({ ref, ...props }: ComponentProps<'button'>) {
  return <button ref={ref} {...props} />;
}

export { OldButton, NewButton };
```

React provides a codemod for this conversion; run it on a branch and review the diff, especially around `displayName` and `memo`.

## Combining forwarded and local refs

Often a component needs its own ref to the node *and* must forward the caller's ref to the same node. An element has only one `ref` attribute, so you combine them into one callback ref that writes to both. The `mergeRefs` helper below handles object refs and callback refs, and uses React 19 cleanup functions:

```jsx title="MergeRefs.jsx"
function mergeRefs(...refs) {
  return (node) => {
    const cleanups = refs.map((ref) => {
      if (typeof ref === 'function') {
        const cleanup = ref(node);
        return typeof cleanup === 'function' ? cleanup : () => ref(null);
      }
      if (ref != null) {
        ref.current = node;
        return () => {
          ref.current = null;
        };
      }
      return () => {};
    });
    return () => cleanups.forEach((cleanup) => cleanup());
  };
}

function TextField({ ref }) {
  const localRef = useRef(null);
  useEffect(() => {
    console.log('local sees', localRef.current.tagName);
  }, []);
  return <input ref={mergeRefs(localRef, ref)} />;
}

function App() {
  const parentRef = useRef(null);
  useEffect(() => {
    console.log('parent sees', parentRef.current.tagName);
  }, []);
  return <TextField ref={parentRef} />;
}
```

```output
local sees INPUT
parent sees INPUT
```

The child's effect runs before the parent's, because effects run child-first. Each kind of ref gets a matching cleanup: object refs are reset to `null`; callback refs either run their own cleanup or, if they did not return one, are called with `null` as React would have done. Since `mergeRefs(...)` produces a new function on every render, React detaches and re-attaches on each re-render (see [[b4-callback-refs]]). That is harmless for plain assignment; if a caller's callback ref does expensive work, memoise the merged ref with `useMemo(() => mergeRefs(localRef, ref), [ref])`.

## How it works internally

When React creates an element from JSX, it reads the `ref` attribute. In React 18 the JSX runtime pulled `ref` out of the props and stored it on the element separately, so a component never saw it; `forwardRef` existed so React would hand that separate value to your function as a second argument. In React 19 the JSX runtime leaves `ref` in `props`. For a **host element** (`<input>`) React still treats `props.ref` as the ref to attach during commit. For a **function component** it is simply a prop, passed in like any other; the component decides where it goes. For a **class component** React attaches the instance and does not pass `ref` in `this.props`.

This means forwarding is not a special mechanism any more: it is the ordinary flow of props, ending at a host element where React's normal ref attachment ([[b4-ref-lifecycle]]) takes over.

```mermaid title="A forwarded ref's path in React 19"
flowchart LR
  P["Parent: useRef()"] -->|"ref prop"| C["TextField(props)"]
  C -->|"ref on input"| I["input element"]
  I -->|"commit: attach"| R["ref.current = input node"]
```

## In real systems

Component libraries such as Radix UI, MUI and Chakra forward refs on nearly every component, because consumers need them for focus management, tooltips and popovers (positioning libraries like Floating UI need the anchor's DOM node), animation libraries, and form libraries — React Hook Form's `register()` returns a `ref` that must reach the real input for its uncontrolled mode ([[b4-form-libraries]]). A design-system input that does not forward its ref will break all of these integrations, which is why forwarding is part of most component libraries' checklists.

## Trade-offs and alternatives

Forwarding a DOM ref is cheap and flexible, but it widens the component's public API to "anything you can do to this DOM node". Callers can change styles, read values or remove attributes, and the component can no longer swap its internal element without breaking them. Three alternatives exist, from most to least restrictive:

| Approach | What the caller gets | Use when |
|---|---|---|
| No ref; use props | Nothing imperative | The need can be expressed as state (`open`, `value`) |
| Custom handle ([[b4-useimperativehandle]]) | Only the methods you choose | The caller needs actions like `focus()` but not the node |
| Forwarded DOM ref | The full DOM node | Generic primitives (inputs, buttons) used with third-party tools |

For low-level primitives, forwarding the DOM node is the norm. For larger composite components, a narrow handle is usually better.

## Common mistakes

**Destructuring `ref` from props inside `forwardRef`.** It is `undefined`; the ref is the second argument.

**Using ref as a prop on React 18.** The component receives no `ref` prop, and React 18 warns that function components cannot be given refs. Use `forwardRef` until you upgrade.

**Forwarding to the wrapper instead of the control.** Calling `focus()` on a `<div>` does nothing. Forward to the interactive element.

**Renaming the prop to `inputRef` and also expecting `ref` to work.** Custom names like `inputRef` were a common workaround before React 19 and are still fine, but then callers must use that name; `ref` on the component goes nowhere.

**Attaching two refs by writing `ref` twice.** In JSX the later attribute wins. Merge them.

> [!WARNING] Spreading props can forward refs you did not intend
> In React 19, `<div {...props} />` passes `props.ref` to the `div`. If your component spreads all props onto an outer wrapper but also forwards `ref` to an inner input, destructure `ref` out first so it is not applied twice.

## Interview perspective

**"Why can't I put a ref on a function component?"** Because a function component has no instance and its DOM structure is private; the component must choose which node, if any, to expose. Then explain the React 19 change: `ref` is now a prop, so forwarding is a matter of passing it on, and `forwardRef` remains for compatibility.

**"How do you expose a focus method but not the input?"** `useImperativeHandle` with a forwarded ref. Interviewers like candidates who notice that exposing the raw node couples the parent to the child's markup.

**"How would you combine a forwarded ref with an internal one?"** A merged callback ref; mention handling both object and function refs.

```quiz
Q: In React 19, `function Field(props) { return <input {...props} />; }` is rendered as `<Field ref={r} />`. What is `r.current` after mount?
- [ ] `null`, because function components cannot receive refs
- [x] The `<input>` element, because `ref` is a prop and the spread passes it to the input
- [ ] The `Field` component instance
> In React 19 `ref` stays in `props` for function components, so spreading props onto the input forwards it. Function components never have instances; in React 18 this would have left `r.current` as `null`.
```

```quiz
Q: Inside `forwardRef((props, ref) => ...)`, what is `props.ref`?
- [x] `undefined`; the ref arrives as the second argument
- [ ] The same ref as the second argument
- [ ] A callback that sets the ref
> `forwardRef` passes the props without `ref` and the ref separately, which is why ref-as-prop code and `forwardRef` code destructure in different places.
```

## Practice

1. Write a `Button` component that forwards its ref to the `<button>` and spreads all other props. Use it in a parent that focuses the button on mount.
2. Convert a `forwardRef` + `memo` component to React 19 style, keeping the memoisation and the TypeScript types.
3. Write a `TextField` that keeps its own ref (to select all text on focus) and forwards the caller's ref, using `mergeRefs`.
4. A tooltip library needs the anchor element. Wrap an `<IconButton>` so it works as an anchor, and explain which element should receive the ref.

## Quick revision {#quick-revision}

- Function components have no instance; a ref on one reaches a DOM node only if the component forwards it.
- React 19: `ref` is an ordinary prop for function components — `function F({ ref }) { return <input ref={ref} /> }`.
- Spreading props in React 19 also spreads `ref`.
- Before React 19: `forwardRef((props, ref) => ...)`; ref is the second argument; returns a `ForwardRef` object; TS generic order `<RefType, Props>`.
- `forwardRef` still works in React 19 but is planned for deprecation; new code uses ref as a prop.
- Class components: a ref receives the instance.
- `element.ref` is deprecated in React 19; read `element.props.ref`.
- Combine refs with a merging callback ref; forward to the interactive element.

## Key takeaways {#key-takeaways}

- Refs do not reach a component's DOM automatically; the component chooses what to expose.
- In React 19, forwarding is just passing the `ref` prop to an element.
- `forwardRef` is the pre-React-19 mechanism; you will read it in libraries and older code, and it still runs.
- Forward to the element callers need to act on, and prefer a narrow handle when the whole node would expose too much.
- When a component needs the node too, merge its own ref with the forwarded one.
