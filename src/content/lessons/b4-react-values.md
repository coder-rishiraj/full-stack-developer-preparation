---
summary: Three words get mixed up constantly in React - node, element and component. You will learn exactly what each one is (anything renderable, a plain description object, and the function that produces descriptions), how they relate during rendering, and why the distinction explains keys, props types and several common bugs.
difficulty: beginner
minutes: 35
objectives:
  - Define a React node, a React element and a React component, and give an example of each
  - Predict what each kind of React node renders, including `null`, booleans, `0` and arrays
  - Explain what fields an element object has and why creating an element does not run the component
  - Distinguish passing a component from passing an element, and choose the right one for a prop
  - Use the TypeScript types `ReactNode`, `ReactElement` and `ComponentType` correctly
---

## Introduction

Read a few React error messages and documentation pages and you will see three similar terms: "Objects are not valid as a React child", "Element type is invalid", "Functions are not valid as a React child". Each message is about a different one of three things:

- A **React component** is a function (or class) you write. `Greeting` is a component.
- A **React element** is a small, plain object that describes one piece of UI: "a `Greeting` with `name` set to `"Ada"`". `<Greeting name="Ada" />` creates an element.
- A **React node** is anything React can render as a child: an element, a string, a number, `null`, a boolean, or an array of nodes.

The relationship is a chain: you write components; JSX creates elements; components return nodes; elements are one kind of node. Once this is clear, a lot of React stops being mysterious — why `{user}` throws while `{user.name}` works, why `icon={Star}` and `icon={<Star />}` are different props, and why React, not you, calls your components.

## Before you start

- **The component model** and what a component returns. See [[b4-component-model]].
- **Basic JSX**, enough to read `<p>{name}</p>`. The details are in [[b4-jsx]].
- **JavaScript objects and functions as values.** See [[b1-first-class-functions]].

## The intuition

Think of a restaurant. The **component** is the chef: it knows how to make a dish. The **element** is an order ticket: "one soup, no salt, table 4". Writing the ticket does not cook anything; it is a slip of paper describing what is wanted. The **node** is anything that can go on the table: a dish, a glass of water, or nothing at all. React is the kitchen manager who reads tickets, decides which chef to call and when, and puts the results on the table.

Where the analogy stops: a React element is cheap and disposable, and React may read the same ticket several times or not at all.

## React components {#b4-react-component}

A **React component** is a reusable piece of UI logic: a function that takes a props object and returns a React node, or a class with a `render` method that does the same ([[b4-component-types]]). It is the only one of the three things that contains *your* code.

```jsx title="Greeting.jsx"
function Greeting({ name }) {
  return <p className="greeting">Hello, {name}</p>;
}
```

`Greeting` here is an ordinary JavaScript function value. What makes it a component is how it is used: you never call it yourself; you put it in JSX as `<Greeting name="Ada" />`, and React calls it when it decides to render. That matters for three reasons:

1. **React controls timing.** It can call the component when its data changes, skip it when nothing changed, call it twice in development Strict Mode ([[b4-strict-mode-double-run]]), or not at all if the element is never shown.
2. **Hooks need React in the loop.** `useState` only works when React is calling the function, because React has set up the record (the fiber) where that instance's state is stored. If you call `Greeting(props)` yourself from inside another component, its hooks attach to the *caller's* record, and the "component" becomes part of the caller — no separate state, no separate identity in DevTools, and broken hook order if the call is conditional.
3. **Identity depends on the function value.** React decides "same component as last render?" by comparing the function reference (plus position and key, see [[b4-component-identity]]). A component defined inside another component's body is a new function on every render, so React throws away its state each time.

Two naming rules follow from JSX: a component's name must start with a capital letter, and it must be a value in scope (`<Greeting />` compiles to a reference to the variable `Greeting`). The TypeScript type for "some component that accepts these props" is `ComponentType<Props>` (or `FC<Props>` for function components only).

## React elements {#b4-react-element}

A **React element** is a plain, immutable JavaScript object that describes what to render: the **type** (a tag name like `'p'` or a component like `Greeting`), the **props**, and an optional **key**. JSX expressions create elements; so does `createElement` ([[b4-create-element]]).

### What an element looks like

This program runs in Node (the JSX is compiled first, as any React project does):

```jsx title="elements.jsx"
import { isValidElement } from 'react';

function Greeting({ name }) {
  return <p className="greeting">Hello, {name}</p>;
}

const element = <Greeting name="Ada" />;
console.log(typeof element, isValidElement(element));
console.log(element.type === Greeting, element.props, element.key);

// Calling the function by hand (only to inspect it) shows what it returns: another element.
const output = Greeting({ name: 'Ada' });
console.log(output.type, output.props);

const host = <button key="save" disabled>Save</button>;
console.log(host.type, host.key, host.props);
```

```output
object true
true { name: 'Ada' } null
p { className: 'greeting', children: [ 'Hello, ', 'Ada' ] }
button save { disabled: true, children: 'Save' }
```

Reading the output:

- `<Greeting name="Ada" />` is an **object**. Its `type` is the `Greeting` function itself and its `props` are `{ name: 'Ada' }`. Nothing was rendered; `Greeting` was not called to make it.
- `Greeting` returns another element whose `type` is the string `'p'`. String types are **host elements** — things the renderer knows how to create, such as DOM tags. Function or class types are **component elements**; React must call them to find out what they render.
- **Children are a prop.** The text inside `<p>` ended up in `props.children`, as an array because there were two pieces ("Hello, " and the name).
- **`key` is not in `props`.** React pulls `key` out to a separate field because it is for React's list matching, not for your component ([[b4-keys]]). The same is true of `ref` before React 19; in React 19 `ref` is passed as an ordinary prop to function components.

An element also carries a hidden `$$typeof` field set to a Symbol (`Symbol(react.transitional.element)` in React 19). React refuses to render objects without it. This is a security measure: JSON from a server cannot contain Symbols, so an attacker who gets a crafted object into your data cannot make React treat it as an element.

### Elements are descriptions, not instances

An element is like a frame of a film: a description of the UI at one moment. Elements are **immutable** — in development React freezes them, and you never change `props` on an existing element. To show something different you create a new element on the next render, and React compares new elements with old ones to decide what to change.

Creating an element does not run the component:

```jsx title="lazy-elements.jsx"
import { renderToStaticMarkup } from 'react-dom/server';

let calls = 0;
function Expensive() {
  calls++;
  return <p>x</p>;
}

const el = <Expensive />;
console.log('calls after creating element:', calls);
renderToStaticMarkup(<div>{el}{el}</div>);
console.log('calls after rendering twice:', calls);
```

```output
calls after creating element: 0
calls after rendering twice: 2
```

Building `<Expensive />` cost one small object allocation. The function ran only when React rendered it — and it ran once *per place* the element appeared, because the same description used in two positions produces two separate component instances. That is why elements are cheap to pass around as props: passing `<Expensive />` to a component that never displays it costs nothing.

### Element, component instance, DOM node

Three layers exist at runtime:

| Layer | Example | Lives | Who creates it |
|---|---|---|---|
| Element | `{ type: Greeting, props: { name: 'Ada' } }` | One render | Your JSX, every render |
| Component instance (fiber) | State and hooks of this particular `Greeting` | As long as it stays mounted | React |
| DOM node | `<p class="greeting">` | As long as it stays mounted | `react-dom` at commit |

Every render produces fresh elements; instances and DOM nodes persist across renders as long as reconciliation matches them ([[b4-reconciliation]]).

## React nodes {#b4-react-node}

A **React node** is any value React accepts as something to render: what a component may return and what may appear as a child in JSX. The TypeScript type is `ReactNode`. It includes:

- React elements (`<b>bold</b>`)
- strings and numbers
- `null`, `undefined`, `true` and `false` — which render **nothing**
- arrays (and other iterables) of nodes
- portals ([[b4-portals]]), and in React 19, promises when used with `Suspense`

### What each kind renders

```jsx title="nodes.jsx"
import { isValidElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';

const nodes = ['text', 42, null, undefined, true, false, <b>bold</b>, ['a', <i key="i">b</i>]];
for (const n of nodes) {
  console.log(isValidElement(n), renderToStaticMarkup(<span>{n}</span>));
}
```

```output
false <span>text</span>
false <span>42</span>
false <span></span>
false <span></span>
false <span></span>
false <span></span>
true <span><b>bold</b></span>
false <span>a<i>b</i></span>
```

Only one of these is an element, but all of them are nodes. Two behaviours deserve attention:

**Booleans, `null` and `undefined` render nothing.** That is what makes conditional rendering with `&&` work: `{isAdmin && <AdminPanel />}` evaluates to `false` or to an element ([[b4-conditional-rendering]]). It is also why a component can `return null` to hide itself ([[b4-rendering-null]]).

**Numbers render, including `0`.** `{items.length && <List />}` with an empty array evaluates to `0`, and `0` is a number, so the page shows a stray "0". Write a real boolean: `{items.length > 0 && <List />}`. `NaN` also renders as text, and React logs a warning about it.

**Arrays render their items in order.** That is how `items.map(...)` produces lists. Elements inside an array need keys so React can match them across renders.

### What is *not* a node

- **Plain objects.** `<p>{user}</p>` throws `Objects are not valid as a React child (found: object with keys {name, email})`. Render a field (`user.name`) or format it (`JSON.stringify(user)` for debugging).
- **Functions.** `<div>{Greeting}</div>` renders nothing and logs a warning "Functions are not valid as a React child". You probably meant `<Greeting />`. (A function passed as `children` is fine when the receiving component calls it, which is the render-prop pattern — [[b4-render-props]] — but React itself will not render it.)
- **Dates, Maps, class instances** — all objects; convert them to strings or elements first.

### Choosing the right type for a prop

The three concepts map directly to prop design:

```tsx title="IconButton.tsx"
import type { ComponentType, ReactElement, ReactNode } from 'react';

type Props = {
  label: ReactNode;                           // anything renderable: text, elements, null
  icon: ComponentType<{ size: number }>;      // a component we will render with our own props
  badge?: ReactElement;                       // exactly one element, e.g. to clone or inspect
};

function IconButton({ label, icon: Icon, badge }: Props) {
  return (
    <button>
      <Icon size={16} />
      {label}
      {badge}
    </button>
  );
}

function Star({ size }: { size: number }) {
  return <span style={{ fontSize: size }}>*</span>;
}

export default function App() {
  return <IconButton label={<b>Favourite</b>} icon={Star} badge={<sup>new</sup>} />;
}
```

`label` accepts any node, the most flexible choice and the right default for "content". `icon` takes a *component*, because `IconButton` wants to decide the `size`; the caller passes `Star`, not `<Star />`. Renaming it to the capitalised `Icon` while destructuring lets JSX treat it as a component. Use `ReactElement` only when you need an element specifically; it rejects strings and `null`, which surprises callers. [[b4-components-as-props]] goes deeper into the component-vs-element choice.

## How it fits together

```mermaid title="From component to DOM"
flowchart LR
  C["Component: function Greeting"] -->|"JSX creates"| E["Element: type Greeting, props"]
  E -->|"React calls Greeting(props)"| N["Returned node: element p"]
  N -->|"reconcile and commit"| D["DOM node: p"]
```

You write components. JSX produces elements that reference them. During rendering React takes each element, calls its component if the type is a function, gets back a node, and repeats until only host elements and text remain. `react-dom` turns those into DOM nodes at commit.

## Common mistakes

- **Rendering an object**: `{user}` or `{new Date()}` throws. Render a string or a field.
- **Passing a component where an element is expected**, or the other way round: `icon={Star}` vs `icon={<Star />}`. Decide whether the receiver renders it with its own props (component) or just places it (element/node).
- **Calling components as functions**: `{Greeting({ name })}` instead of `<Greeting name={name} />`. Hooks inside it attach to the caller; it loses its own identity and state.
- **`0` from `&&`** showing up on the page. Compare explicitly.
- **Typing `children` as `ReactElement`**, which then rejects plain text and `null`. Use `ReactNode`.
- **Reading `props.key`**: it is always `undefined`; pass the value under another name too.

## Interview perspective

**"What is the difference between a component and an element?"** A component is a function or class; an element is a plain immutable object `{ type, props, key }` describing an instance of a component or tag. JSX creates elements; React calls components. Follow-up: "Does `<Foo />` call `Foo`?" — no, only rendering does.

**"Why does React have `$$typeof`?"** To make sure only objects created by React's own code are rendered as elements, preventing injection of fake elements via JSON.

**"What can a component return?"** Any `ReactNode`: elements, strings, numbers, arrays, `null`, booleans (render nothing), portals. Mention the `0` pitfall.

```quiz
Q: What does `<div>{items.length && <List items={items} />}</div>` render when `items` is empty?
- [ ] An empty `<div>`
- [x] `<div>0</div>`
- [ ] An empty `List`
- [ ] It throws, because `0` is not a valid React node
> `0 && x` evaluates to `0`. Numbers are valid React nodes and are rendered as text, unlike `false`, `null` and `undefined`, which render nothing. Use `items.length > 0 && …`.
```

```quiz
Q: A component receives `icon` and renders `<Icon size={16} />` with it. What should the caller pass?
- [x] The component itself: `icon={Star}`
- [ ] An element: `icon={<Star />}`
- [ ] The result of calling it: `icon={Star({ size: 16 })}`
- [ ] A string: `icon="Star"`
> The receiver wants to create the element itself with its own props, so it needs the component (a function value). An element is already created with fixed props, and JSX like `<Icon />` with an element would fail with "Element type is invalid". Calling the function directly bypasses React's rendering.
```

## Practice

1. Log `<input type="email" />` and `<MyField label="Email" />` and compare their `type` fields. Which one does React need to call?
2. Write a `Card` component whose `title` prop is typed `ReactNode`. Pass a string, an element, and `null`, and confirm all three type-check and render.
3. Find the bug: `function List({ items }) { return <ul>{items.length && items.map((i) => <li key={i}>{i}</li>)}</ul>; }`. Fix it and explain the output with an empty array.
4. Explain why `const el = <Expensive />` at the top of a module and reused in three places produces three instances.

## Quick revision {#quick-revision}

- **Component**: your function/class; takes props, returns a node; React calls it. Capitalised; identity = function reference.
- **Element**: plain immutable object `{ type, props, key }` (plus `$$typeof` Symbol); created by JSX/`createElement`; cheap; does not run the component.
- Host element: `type` is a string (`'div'`); component element: `type` is a function/class.
- `children` lives in `props`; `key` does not (and in React 19, `ref` is a normal prop for function components).
- **Node** (`ReactNode`): element, string, number, array, `null`/`undefined`/`true`/`false` (render nothing), portal.
- `0` and `NaN` render as text; objects throw; functions warn and render nothing.
- Prop types: content → `ReactNode`; "render this with my props" → `ComponentType<P>`; exactly one element → `ReactElement`.
- Same element in two positions → two instances.

## Key takeaways {#key-takeaways}

- Components are code, elements are descriptions, nodes are anything renderable — keep the three words separate.
- JSX only builds objects; React decides when and whether to call your component.
- Every render creates new elements, but instances and DOM nodes persist when reconciliation matches them.
- Know what each node renders, especially that `0` shows up and objects throw.
- Pass a component when the receiver will render it with its own props, and a node when the receiver only places it.
