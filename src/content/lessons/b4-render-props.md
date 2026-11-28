---
summary: A render prop is a prop whose value is a function that returns UI, letting a component share its state or logic while the caller decides what to render. You will learn how render props and "children as a function" work, where they are still the best tool (list item renderers, headless components), and why hooks replaced them for most logic sharing.
difficulty: intermediate
minutes: 35
objectives:
  - Explain how a render prop inverts control over rendering between a component and its caller
  - Implement components with a `renderItem`-style prop and with children as a function
  - Choose between passing an element, a component and a render function as a prop
  - Identify the performance and readability costs of render props
  - Convert a render-prop component to a custom hook and judge when not to
---

## Introduction

A component that renders a list knows how to do list things: sort the items, page through them, show an empty state, virtualize thousands of rows. It does not know what a *row* should look like, because that differs on every screen. Products need an image and price; users need an avatar and a role badge. If the list component hard-codes the row, it cannot be reused. If it accepts a `rowType` prop and switches on it, it ends up knowing about every screen in the app.

A **render prop** solves this by letting the caller pass a function that the component calls to produce part of its output. The list does the sorting and paging, then calls `renderItem(item)` for each row and puts whatever comes back in the right place. The component owns the *behaviour*; the caller owns the *appearance*.

The pattern was popular between roughly 2017 and 2019 as the main way to share stateful logic between components, through libraries such as React Motion, Downshift, Formik and React Router 4–5 (`<Route render={...}>`). Hooks took over most of that job, but render props are still the standard way to customise *rendering*, which is why you see `renderItem` in virtualized-list libraries and `children` functions in headless UI libraries today.

## Before you start

- **Props and children** — including passing JSX into a component. See [[b4-props]] and [[b4-composition]].
- **Elements, components and functions as values** — the difference between `<Row />`, `Row` and `() => <Row />`. See [[b4-react-values]] and [[b4-components-as-props]].
- **Lists and keys.** See [[b4-rendering-lists]].
- **Custom hooks**, for the comparison at the end. See [[b4-custom-hooks]].

## The intuition

Think of a print shop that prints wedding invitations. The shop knows paper sizes, ink, cutting and folding, and how many copies to make. It does not design your invitation; you give it a template, and the shop fills in each guest's name and prints a copy. The template is the render prop: a recipe that turns data the shop provides (a guest's name) into the final design. The shop calls your recipe once per guest. You never deal with the press, and the shop never chooses your fonts.

## The basic pattern

A render prop is any prop whose value is a function that returns something React can render. By convention its name starts with `render` (`renderItem`, `renderEmpty`, `renderHeader`), or it is `children` itself. The component calls the function during its own render and places the result in its output.

```jsx title="sorted-list.jsx"
import { renderToStaticMarkup } from 'react-dom/server';

function SortedList({ items, by, renderItem, renderEmpty = () => <p>No items</p> }) {
  if (items.length === 0) return renderEmpty();
  const sorted = [...items].sort((a, b) => (a[by] < b[by] ? -1 : 1));
  return <ul>{sorted.map((item, index) => <li key={item.id}>{renderItem(item, index)}</li>)}</ul>;
}

const people = [
  { id: 1, name: 'Linus', age: 54 },
  { id: 2, name: 'Ada', age: 36 },
];

console.log(renderToStaticMarkup(
  <SortedList items={people} by="name" renderItem={(p, i) => <b>{i + 1}. {p.name}</b>} />
));
console.log(renderToStaticMarkup(
  <SortedList items={people} by="age" renderItem={(p) => `${p.name} (${p.age})`} />
));
console.log(renderToStaticMarkup(<SortedList items={[]} by="name" renderItem={() => null} />));
```

```output
<ul><li><b>1. Ada</b></li><li><b>2. Linus</b></li></ul>
<ul><li>Ada (36)</li><li>Linus (54)</li></ul>
<p>No items</p>
```

`renderToStaticMarkup` turns the element tree into an HTML string so you can see exactly what each call produced. Walk through the first call: `SortedList` sorts a copy of `people` by `name` (Ada, then Linus), then for each item it calls `renderItem(item, index)`. That call runs the caller's arrow function, which returns `<b>1. Ada</b>`, and the list wraps it in an `<li>` with a key. The list never knew the rows would be bold or numbered.

The second call reuses the same component with a different recipe, which returns a plain string. The third shows a second render prop, `renderEmpty`, with a default. Notice that the list keeps control of the things that must be consistent (the `<ul>`, the `<li>`, the keys), and hands over only the part that varies.

The function can receive whatever the component knows that the caller might need: the item, its index, whether it is selected, handlers to call. That parameter list is the component's contract with its callers, so design it as carefully as you would design props.

## Children as a function

The `children` prop can itself be a render function. Instead of `<Toggle render={(on, toggle) => ...} />` you write the function between the tags:

```jsx title="Toggle.jsx"
import { useState } from 'react';

function Toggle({ initial = false, children }) {
  const [on, setOn] = useState(initial);
  const toggle = () => setOn((v) => !v);
  return children({ on, toggle });
}

export default function App() {
  return (
    <Toggle>
      {({ on, toggle }) => (
        <button aria-pressed={on} onClick={toggle}>
          Notifications are {on ? 'on' : 'off'}
        </button>
      )}
    </Toggle>
  );
}
```

`Toggle` owns the boolean state and the toggling logic, and renders nothing of its own. It calls `children` with an object containing the state and an updater, and returns whatever the caller's function returns. Clicking the button calls `toggle`, `Toggle`'s state changes, `Toggle` re-renders, and it calls the children function again with the new `on`.

This form is sometimes called **function as child**. It reads nicely when the function is the component's main content. It is the same mechanism as a `render` prop; React does nothing special with function children except that it cannot render a function directly. If a component that receives a function child also renders `{children}` as JSX instead of calling it, React warns that functions are not valid as a React child, and nothing is rendered for it.

Passing a single object (`{ on, toggle }`) rather than positional arguments is a good habit: callers can destructure only what they need, and the component can add fields later without breaking anyone.

## Element, component or render function?

There are three ways to let a caller customise part of a component's output. Choosing among them is a design decision, and the differences are concrete.

| Prop value | Example | Who creates the element | Can receive data from the component |
|---|---|---|---|
| Element | `icon={<Star />}` | Caller, before the component renders | No |
| Component type | `icon={Star}` | The component, as `<Icon size={16} />` | Yes, as props |
| Render function | `renderIcon={(size) => <Star size={size} />}` | The caller's function, called by the component | Yes, as arguments |

Use an **element** when the content does not depend on anything inside the component, such as a card's title. Use a **render function** when the content depends on data or state the component owns, such as the current item or whether a menu is open. Use a **component type** when the component needs to render it with a known set of props, such as `as={Link}` in many libraries.

A render function has one more property: it is **lazy**. The component calls it only when it needs the content. `renderEmpty` above is never called when the list has items, and a virtualized list calls `renderItem` only for the rows on screen. An element prop, by contrast, is created by the caller on every render whether or not it is used (creating an element is cheap, but anything computed to build it is not).

## How it works internally

From React's point of view a render prop is not a feature at all. `renderItem` is a prop whose value happens to be a function, and `SortedList` calls it like any other function during its render. The returned elements become part of `SortedList`'s output. So:

- The render function's JSX is **reconciled as part of the component that called it**, not as a separate component. It has no fiber of its own, and it **cannot call hooks**: a hook inside `renderItem` would be called by `SortedList`, and its number would change whenever the item count changes, breaking the [[b4-rules-of-hooks|rules of hooks]]. If a row needs state, have `renderItem` return a component (`(item) => <Row item={item} />`) and use hooks inside `Row`.
- The function is a **closure** created in the caller's render, so it sees the caller's current props and state.
- Because the caller usually writes it inline, it is a **new function on every render** of the caller.

That last point matters for performance. If `SortedList` were wrapped in `React.memo`, the memo would never skip a render, because `renderItem` is a new value each time and memo compares props with `Object.is` (see [[b4-react-memo]]). You can stabilise the function with `useCallback`, but only if everything it closes over is also stable. In practice render-prop components are usually cheap and not memoized, and the cost only matters for large lists. The [[b4-react-compiler|React Compiler]] memoizes such inline functions automatically when their captured values have not changed.

## Worked example: from render prop to hook

Here is a classic render-prop component that tracks the pointer position, followed by the same logic as a custom hook.

```jsx title="PointerTracker.jsx"
import { useState } from 'react';

function PointerTracker({ children }) {
  const [pos, setPos] = useState({ x: 0, y: 0 });
  return (
    <div
      style={{ height: 120, border: '1px dashed gray' }}
      onPointerMove={(e) => {
        const r = e.currentTarget.getBoundingClientRect();
        setPos({ x: Math.round(e.clientX - r.left), y: Math.round(e.clientY - r.top) });
      }}
    >
      {children(pos)}
    </div>
  );
}

export default function App() {
  return (
    <PointerTracker>
      {({ x, y }) => <p>Pointer at {x}, {y}</p>}
    </PointerTracker>
  );
}
```

The component owns the state and the event handling and passes the position to the function. Now imagine the caller also needs the window size from a `WindowSize` render-prop component and the current user from a `UserConsumer`. Each one wraps the previous:

```jsx title="nesting.jsx"
<PointerTracker>
  {(pos) => (
    <WindowSize>
      {(size) => (
        <UserConsumer>
          {(user) => <Overlay pos={pos} size={size} user={user} />}
        </UserConsumer>
      )}
    </WindowSize>
  )}
</PointerTracker>
```

This fragment (it uses components not defined here) shows the "pyramid" that made render props unpopular for sharing logic: each source of data adds a level of indentation and a wrapper component in the tree. The same logic as a hook:

```jsx title="usePointer.jsx"
import { useState } from 'react';

function usePointer() {
  const [pos, setPos] = useState({ x: 0, y: 0 });
  const onPointerMove = (e) => {
    const r = e.currentTarget.getBoundingClientRect();
    setPos({ x: Math.round(e.clientX - r.left), y: Math.round(e.clientY - r.top) });
  };
  return { pos, onPointerMove };
}

export default function App() {
  const { pos, onPointerMove } = usePointer();
  return (
    <div style={{ height: 120, border: '1px dashed gray' }} onPointerMove={onPointerMove}>
      <p>Pointer at {pos.x}, {pos.y}</p>
    </div>
  );
}
```

Three hooks would be three flat lines (`usePointer()`, `useWindowSize()`, `useContext(UserContext)`) with no nesting and no wrapper components. The hook does give up one thing: the render-prop version owned the `<div>` it measured, while the hook version returns a handler that the caller must attach to the right element. That trade-off (less control by the component, more by the caller) is what [[b4-headless-components]] are designed around.

## In real systems

Render props are alive and well wherever a component must ask the caller how to draw something:

- **Virtualized lists and tables.** React Native's `FlatList` takes `renderItem`; react-window passes a row component (or, in older versions, a children function) and asks it to render only visible rows; TanStack Table's column definitions use `cell: (info) => ...` functions.
- **Headless UI libraries.** Downshift, Headless UI and React Aria let `children` or `className` be functions of the component's state, for example `className={({ isFocused }) => ...}` or `{({ open }) => ...}`.
- **Form libraries.** React Hook Form's `<Controller render={({ field }) => <Input {...field} />} />` connects a third-party input to the form state; Formik's `<Field>` accepts a children function.
- **Routing.** React Router 5's `<Route render={...}>` and `children` function were render props; version 6 replaced them with elements and hooks, which is a good example of the industry's shift.

## Trade-offs and alternatives

**Strengths.** Render props give the caller full control over output, keep the component's logic encapsulated, are explicit about where data comes from (it arrives as function arguments you can see at the call site), and support lazy rendering.

**Costs.** Nesting several render props produces deeply indented code and extra components in the tree. Inline render functions defeat memoization of the component receiving them. And render functions cannot hold hooks, so anything stateful per item has to become a component anyway.

**Alternatives.** For sharing *logic*, use a [[b4-custom-hooks|custom hook]]: flatter, no extra tree depth. For sharing *wrapping behaviour*, a [[b4-higher-order-components|higher-order component]] can be appropriate. For sharing *state across several sub-components* of one widget, use [[b4-compound-components]]. Keep render props for customising rendering, especially per-item rendering and state-dependent styling.

## Common mistakes

**Calling hooks inside the render function.** It runs inside another component's render, so hooks there break their call order. Return a component and put hooks in it.

**Rendering `{children}` instead of calling it.** If `children` is a function, it must be called: `children(state)`. React does not call it for you and warns that functions are not valid as a React child.

**Forgetting keys on items the caller renders.** If `renderItem` returns the list item itself and the component does not wrap it, someone must add the key. Decide which side owns the key and say so in the API; it is usually safest for the component to wrap each item and supply the key, as `SortedList` does.

**Expecting `React.memo` to help.** An inline render prop is a new function each render. Stabilise it with `useCallback` or accept the re-render.

**Using render props to share logic in new code.** If the component renders nothing of its own and exists only to pass state to a function, it is a hook in disguise.

## Interview perspective

**"What is a render prop?"** A prop whose value is a function returning React elements, called by the component to delegate rendering to the caller. Children-as-a-function is the same idea using `children`.

**"Render props vs HOCs vs hooks?"** All three share logic. HOCs inject props implicitly and add layers; render props are explicit but nest; hooks are explicit and flat. Point out that render props still win for per-item rendering and state-dependent styling, which is why libraries still expose `renderItem`.

**"Can a render function use `useState`?"** No, because it is not a component; it runs during its caller's render. Return a component instead.

**Follow-up: "What is the performance concern?"** Inline functions are new each render, so memoizing the receiving component does not help without `useCallback`.

## Practice

1. Write a `Paginated` component with `items`, `pageSize` and `renderItem`, plus Next and Previous buttons owned by the component.
2. Add a `renderEmpty` prop and a `renderLoading` prop, with defaults.
3. Convert `Toggle` into a `useToggle` hook and rewrite `App` with it. Which version would you put in a component library, and why?
4. Write a render function that tries to call `useState` and observe the error when the number of items changes. Then fix it with a `Row` component.

```quiz
Q: A list component calls `renderItem(item)` for each item. Why can't `renderItem` call `useState`?
- [ ] Render functions are called after the commit phase
- [x] It runs inside the list component's render, so its hooks belong to the list and their count changes with the item count
- [ ] Hooks only work in components wrapped with `React.memo`
- [ ] Arrow functions cannot call hooks
> A render function is not a component and has no fiber of its own. Any hook it calls is recorded
> in the calling component, so hook order changes when items are added or removed. Returning
> `<Row item={item} />` gives each row its own component and its own hooks.
```

```quiz
Q: When is a render function a better choice than passing an element prop such as `icon={<Star />}`?
- [ ] When the content never changes
- [ ] When you want the component to be memoized easily
- [x] When the content depends on data or state that the component owns, such as the current item or open state
- [ ] When the content is a plain string
> An element is built by the caller before the component runs, so it cannot see the component's
> internal state. A render function is called by the component, which can pass in its state.
```

## Quick revision {#quick-revision}

- Render prop: a prop holding a function that returns UI; the component calls it during render.
- Children as a function: the same, using `children`; call it with `children(state)`.
- Pass one object argument so the contract can grow without breaking callers.
- Element vs component vs render function: static content, component-rendered with known props, content depending on internal state.
- Render functions are lazy: called only when the component needs that content.
- They are not components: no hooks inside, no own fiber; inline functions defeat `React.memo`.
- Hooks replaced render props for logic sharing; render props remain for per-item and state-dependent rendering (`renderItem`, `className={({ isFocused }) => ...}`).

## Key takeaways {#key-takeaways}

- A render prop splits responsibility: the component owns behaviour and structure, the caller owns how the variable part looks.
- It is plain JavaScript: a function passed as a prop and called during render, with no special React support.
- Its costs are nesting, extra tree depth and new functions on every render; its strengths are explicit data flow and full control over output.
- Use hooks for shared logic and render props when the caller must decide how something the component owns is drawn.
