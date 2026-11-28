---
summary: Props are the inputs a parent component passes to a child, the same way arguments are passed to a function. You will learn how props travel down the tree, how to read them cleanly with destructuring and defaults, why a child must never change them, and what really causes a child to re-render.
difficulty: beginner
minutes: 45
objectives:
  - Explain what props are, how JSX attributes become a props object, and why data flows only from parent to child
  - Destructure props in a component signature, including renaming, rest props and nested values
  - Give props default values with default parameters and predict when a default applies
  - Explain why props are read-only and choose the right fix when a child "needs to change" a prop
  - Predict when a child re-renders and explain how object and function props interact with React.memo
---

## Introduction

A component that always shows the same thing is not very useful. A `Button` that can only say "Save", or a `UserCard` that can only show Ada Lovelace, would have to be copied and edited for every new use. What you want is to write the component once and let whoever uses it decide the details: the label, the user, what happens on click.

**Props** (short for *properties*) are how React does that. A parent component passes values to a child by writing them as attributes in JSX, and the child receives them as a single object. If you think of a component as a function that returns UI, props are its arguments:

```jsx
function Greeting(props) {
  return <p>Hello, {props.name}!</p>;
}

function App() {
  return (
    <>
      <Greeting name="Ada" />
      <Greeting name="Grace" />
    </>
  );
}
```

The same `Greeting` renders two different paragraphs, "Hello, Ada!" and "Hello, Grace!", because it was called with two different props objects. Everything a reusable component needs from the outside world — data to show, options that change its look, callbacks to report events — arrives through props.

Props matter for more than reuse. They are the component's **public interface**: reading a component's props tells you what it needs and what it can do, the way reading a function's parameters does. And because data travels through props in one direction only, from parent to child, you can always find out where a value came from by walking up the tree. That one-way rule is what keeps large React apps understandable, and this lesson explains how it works and how to respect it.

## Before you start

- **Components and JSX** — what a function component is and how JSX describes UI. See [[b4-component-model]] and [[b4-jsx]].
- **JavaScript objects and destructuring** — reading properties, `const { a, b } = obj`. See [[b1-destructuring]] and [[b1-destructure-defaults]].
- **Primitive vs reference values** — why two objects with the same contents are not `===`. See [[b1-primitive-vs-reference]].

## The intuition

Picture a print shop. You hand the clerk an order form: "200 business cards, name *Ada Lovelace*, colour *blue*." The clerk does not decide those details and does not write on your form; they read it and produce cards. If you want red cards next time, you fill in a new form.

A component is the clerk, and props are the order form. The parent fills in the form each time it renders; the child reads it and returns UI. Two consequences follow directly from the analogy, and the rest of the lesson builds on them:

- **The child does not own its props.** The parent wrote them. If something needs to change, the change has to happen where the data is owned — in the parent — and a new form comes down.
- **A new render means a new form.** Each time the parent renders, it builds a fresh props object for every child. That is how new values reach the child.

The analogy stops working in one place: a real clerk keeps nothing between orders, but a React component can also have its own memory, called state, which is covered in [[b4-state]]. Props are what comes from outside; state is what the component remembers for itself.

## How props get from parent to child

When you write `<Greeting name="Ada" age={36} />`, JSX compiles to a function call that creates a **React element** — a plain object describing what to render. Its `type` is the `Greeting` function and its `props` is `{ name: "Ada", age: 36 }`. When React renders that element, it calls `Greeting` with that props object as the first argument.

A few rules about how attributes turn into props are worth knowing precisely:

| JSX you write | Prop the child receives |
|---|---|
| `name="Ada"` | the string `"Ada"` |
| `age={36}` | the number `36` (braces hold any JavaScript expression) |
| `user={{ id: 1 }}` | an object (outer braces = expression, inner = object literal) |
| `disabled` | `true` — an attribute with no value is `true` |
| `onSave={handleSave}` | a function |
| `<Card>text</Card>` | `children: "text"` |
| `key="a"` | nothing — `key` is used by React and is not passed |

The **`children` prop** deserves a mention. Whatever you put between a component's opening and closing tags arrives as `props.children`, which is how layout components such as `Card` or `Modal` wrap content they know nothing about. It is covered fully in [[b4-children-prop]] and [[b4-composition]].

`key` is special. React reads it to tell list items apart ([[b4-keys]]) and strips it from the props object; a child that reads `props.key` gets `undefined` and React logs a development warning telling you to pass the value under another name. In React 19, `ref` is no longer special for function components: it is passed as an ordinary prop ([[b4-ref-as-prop]]).

### Data flows one way

Props move **down** the tree only. A parent can give a child anything; a child cannot reach up and change its parent's variables. When a child needs to tell the parent something — "the user clicked Save" — the parent passes a function as a prop and the child calls it. People summarise this as **data down, events up**, and [[b4-component-communication]] covers it in detail.

```jsx title="LikeButton.jsx"
function LikeButton({ liked, onToggle }) {
  return (
    <button onClick={onToggle}>
      {liked ? 'Unlike' : 'Like'}
    </button>
  );
}

function App() {
  const [liked, setLiked] = useState(false);
  return <LikeButton liked={liked} onToggle={() => setLiked(!liked)} />;
}
```

`LikeButton` never decides whether the post is liked. It shows the `liked` value it was given and reports clicks by calling `onToggle`. `App` owns the fact, changes it with `setLiked`, re-renders, and a new props object with the new `liked` value flows down. Because only `App` can change `liked`, there is exactly one place to look when the button shows the wrong label.

## Props Destructuring {#b4-props-destructuring}

**Props destructuring** means unpacking the props object into named variables, usually right in the component's parameter list, instead of writing `props.something` everywhere. It changes nothing about how React passes props; it is a JavaScript feature ([[b1-destructuring]]) that makes components shorter and makes their inputs visible at a glance.

Compare the two forms:

```jsx
// Without destructuring: you must read the body to learn the inputs
function UserCard(props) {
  return <p>{props.name} ({props.role})</p>;
}

// With destructuring: the signature lists exactly what the component uses
function UserCardD({ name, role }) {
  return <p>{name} ({role})</p>;
}

function App() {
  return (
    <>
      <UserCard name="Ada" role="admin" />
      <UserCardD name="Grace" role="editor" />
    </>
  );
}
```

Both render the same thing. The second is preferred in modern React code because the parameter list doubles as documentation: anyone reading `UserCardD` knows it uses `name` and `role` and nothing else.

### Renaming, nesting and rest props

Destructuring has three more tools that show up constantly in real components.

**Renaming** with `original: newName` helps when a prop name clashes with something in scope or is unclear inside the component. `function Avatar({ src: imageUrl })` reads the `src` prop into a variable called `imageUrl`.

**Nested destructuring** unpacks an object prop in one step: `function Profile({ user: { name, email } })`. Use it with care. If the parent ever passes no `user`, destructuring `undefined` throws a `TypeError` and the component crashes. Unless the object is guaranteed, destructure `user` and read its fields in the body, or give `user` a default.

**Rest props** with `...rest` collect every prop you did not name. This is how wrapper components forward attributes they do not care about to an underlying DOM element:

```jsx title="TextField.jsx"
function TextField({ label, ...inputProps }) {
  // inputProps holds everything except label: type, placeholder, onChange...
  return (
    <label>
      {label}: <input {...inputProps} />
    </label>
  );
}

function App() {
  return <TextField label="Email" type="email" placeholder="you@example.com" />;
}
```

`label` is used by `TextField` itself; `type` and `placeholder` land in `inputProps` and are spread onto the `<input>`. Spreading is convenient but it forwards *everything*, including props the DOM element does not understand. If a caller passes `variant="primary"` to `TextField`, it ends up as an unknown `variant` attribute on the `<input>`, and for camelCase names React warns that the DOM does not recognise them. Name the props you consume and spread only what is meant for the element.

### Destructuring with TypeScript

In TypeScript you describe the props object with a type and annotate the destructured parameter. The type goes on the whole object, not on each name:

```tsx title="Button.tsx"
type ButtonProps = {
  variant: 'primary' | 'secondary';
  disabled?: boolean;
  children: React.ReactNode;
  onClick: () => void;
};

function Button({ variant, disabled = false, children, onClick }: ButtonProps) {
  return (
    <button className={variant} disabled={disabled} onClick={onClick}>
      {children}
    </button>
  );
}

function App() {
  return <Button variant="primary" onClick={() => console.log('saved')}>Save</Button>;
}
```

A common slip is writing `function Button({ variant: string })`. That is not a type annotation; it is a rename, and it creates a variable called `string`. Types always go after the closing brace of the pattern.

> [!TIP] Destructure in the signature, read in the body
> Destructure top-level props in the parameter list. If you also need the whole props object (for example to forward it), use `function Card(props)` and destructure inside: `const { title } = props;`.

## Default Prop Values {#b4-prop-default-values}

A **default prop value** is the value a component uses when the parent does not supply that prop. Defaults make optional props safe to omit: `<Button>` can mean `<Button size="medium">` without every caller writing it.

In modern React, defaults are written as **JavaScript default parameters** inside the destructuring pattern:

```jsx title="Badge.jsx"
function Badge({ label = 'New', count = 0 }) {
  console.log(JSON.stringify(label), count);
  return <span>{label}: {count}</span>;
}

function App() {
  return (
    <>
      <Badge />
      <Badge label={null} count={undefined} />
      <Badge label="" />
    </>
  );
}
```

```output
"New" 0
null 0
"" 0
```

The output shows the one rule you must remember: **a default applies only when the value is `undefined`**. A missing prop is `undefined`, so the first badge gets both defaults. Passing `count={undefined}` explicitly also triggers the default. But `null` and the empty string are real values, so `label={null}` stays `null` and `label=""` stays `""`. This is plain JavaScript destructuring behaviour ([[b1-destructure-defaults]]), not something React adds.

That rule causes real bugs. A parent that forwards data straight from an API response — `<Badge label={item.label} />` — where the server sends `null` for "no label", will render an empty badge instead of "New". If `null` should also mean "use the default", handle it in the body: `const text = label ?? 'New';`. The nullish coalescing operator `??` falls back for both `null` and `undefined`.

### Object and array defaults

Defaults are evaluated each time the function runs. `function List({ items = [] })` creates a brand-new empty array on every render in which `items` was not passed. For display that is harmless. It matters when the default is handed to something that compares by reference — a memoised child ([[b4-react-memo]]) or an effect dependency list — because each render's new `[]` is not `===` to the previous one. If that matters, hoist the default to a module constant:

```jsx
const EMPTY = []; // created once, same reference on every render

function List({ items = EMPTY }) {
  return <ul>{items.map((x) => <li key={x}>{x}</li>)}</ul>;
}

function App() {
  return <List />;
}
```

### `defaultProps` is legacy

Older code sets defaults with a static property: `Badge.defaultProps = { label: 'New' }`. **React 19 removed `defaultProps` support for function components**; it is ignored there, and only class components still honour it. Default parameters replace it. One difference is worth knowing when migrating: `defaultProps` also applied only when a prop was `undefined`, so the `null` behaviour is the same.

## Props Immutability {#b4-props-immutability}

**Props immutability** is the rule that a component must treat the props it receives as read-only: it never assigns to them and never mutates objects or arrays inside them. React's documentation states it bluntly — props are snapshots owned by the parent, and a component should behave like a pure function of them ([[b4-pure-rendering]]).

React enforces the top level of this rule in development by freezing the props object. You can see it:

```jsx title="FrozenProps.jsx"
function Greeting(props) {
  try {
    props.name = 'Mallory';
  } catch (e) {
    console.log(e.constructor.name + ': ' + e.message);
  }
  return <p>Hello, {props.name}</p>;
}

function App() {
  return <Greeting name="Ada" />;
}
```

```output
TypeError: Cannot assign to read only property 'name' of object '#<Object>'
```

The assignment throws because the object is frozen and the code runs in strict mode, which every ES module and every compiled JSX file does. The paragraph still says "Hello, Ada". The freeze is shallow and development-only: React does not freeze `props.user` if you pass an object, and production builds skip freezing for speed. So `props.user.name = 'x'` or `props.items.push(x)` will not throw — they silently corrupt the parent's data.

### Why mutating props breaks things

Suppose a child sorts the array it was given:

```jsx title="SortedList.jsx"
function SortedList({ items }) {
  items.sort(); // mutates the parent's array in place
  return <ol>{items.map((x) => <li key={x}>{x}</li>)}</ol>;
}

function App() {
  const [names] = useState(['Grace', 'Ada', 'Linus']);
  return (
    <>
      <p>Original order: {names.join(', ')}</p>
      <SortedList items={names} />
    </>
  );
}
```

The paragraph renders before `SortedList`, so the first time it shows "Grace, Ada, Linus". But the array now sits sorted inside `App`'s state. The next time `App` renders for any reason, the paragraph shows "Ada, Grace, Linus" — the "original" order changed although nobody called a state setter. The parent's data was edited behind its back, and React never knew, because nothing told it a change happened. Bugs like this are hard to find: the symptom appears in a different component, at a later time, from code that looks innocent.

There are three deeper reasons for the rule:

1. **One owner per value.** If both parent and child can change a value, you can no longer find out who changed it by looking up the tree. The one-way flow described earlier only works if children do not write.
2. **React decides what to update by comparing references.** Memoisation and effect dependencies use `Object.is`. A mutated object is still the same reference, so code that relies on "a change means a new object" misses it.
3. **Rendering must be repeatable.** React may call your component more than once for the same props — Strict Mode does this deliberately in development ([[b4-strict-mode]]). A component that mutates its input would mutate again on every extra call.

### What to do instead

When a child seems to need a different value, the right fix depends on *why*:

| Situation | Fix |
|---|---|
| Show a transformed version (sorted, filtered, formatted) | Compute a new value: `const sorted = [...items].sort()` or `items.toSorted()` |
| The user edits the value and the parent must know | Call a callback prop: `onChange(newValue)`; the parent updates its state |
| The child needs its own editable copy (a draft form) | Initialise child state from the prop: `useState(initialName)` — see [[b4-initial-state]] |

`toSorted()`, `toReversed()` and `with()` are ES2023 array methods that return a new array instead of changing the original, which makes them ideal in render code.

> [!MISTAKE] "I only changed it locally"
> A prop object is the parent's object, not a copy. Mutating `props.user.name` changes the parent's data too. JavaScript passes object references, so there is no "local" version unless you create one.

## What makes a child re-render

A common belief is that a child re-renders "when its props change". That is not how React works by default, and getting it right explains several later topics.

**When a component renders, React renders all of its children too**, whether or not their props changed. A parent re-render is enough. The child gets a fresh props object, possibly with identical values, and its function runs again. React then compares the result with the screen and only touches the DOM where something differs ([[b4-reconciliation]]), so this is usually cheap.

You can opt a component out with `memo`, which skips rendering when every prop is equal (by `Object.is`) to last time:

```jsx title="MemoDemo.jsx"
function Child({ label }) {
  console.log('render Child', label);
  return <span> {label}</span>;
}
const MemoChild = memo(Child);

function App() {
  const [n, setN] = useState(0);
  return (
    <div>
      <button onClick={() => setN(n + 1)}>clicked {n}</button>
      <Child label="plain" />
      <MemoChild label="memo" />
    </div>
  );
}
```

```output
render Child plain
render Child memo
```

Those two lines are the first render. Click the button once and the console adds only `render Child plain`: the plain child re-rendered even though its `label` did not change, and the memoised one was skipped because `"memo"` equals `"memo"`.

This is where object and function props matter. `memo` compares by reference, and JSX like `style={{ color: 'red' }}` or `onClick={() => save()}` creates a **new object or function on every render**. A memoised child receiving such a prop sees "changed" every time and never skips. `useCallback` and `useMemo` keep those references stable ([[b4-usecallback]], [[b4-usememo]]), and the React Compiler can insert that memoisation automatically ([[b4-react-compiler]]). Without `memo` on the child, though, stabilising references achieves nothing, because the child re-renders anyway.

## Worked example: a reusable `Alert`

This component uses every idea above: destructured props, defaults, a callback, `children`, and no mutation.

```jsx title="Alert.jsx"
const ICONS = { info: 'i', warning: '!', error: 'x' };

function Alert({ tone = 'info', title, onDismiss, children }) {
  return (
    <div role="alert" className={`alert alert-${tone}`}>
      <strong>[{ICONS[tone]}] {title ?? 'Notice'}</strong>
      <div>{children}</div>
      {onDismiss && <button onClick={onDismiss}>Dismiss</button>}
    </div>
  );
}

function App() {
  const [visible, setVisible] = useState(true);
  return visible ? (
    <Alert tone="warning" title="Unsaved changes" onDismiss={() => setVisible(false)}>
      You have edits that are not saved yet.
    </Alert>
  ) : (
    <p>Alert dismissed.</p>
  );
}
```

Walk through it. `tone` has a default because most alerts are informational. `title` uses `??` in the body instead of a parameter default, so that an API that sends `title: null` still gets "Notice". `onDismiss` is optional: when it is missing, `onDismiss && …` renders nothing and the alert has no button. The body text arrives as `children`, so `Alert` does not need a `message` prop and can wrap links or lists as well as text. Finally, `Alert` never decides whether it is visible. `App` owns `visible`; clicking Dismiss calls the callback, `App` updates its state, and on the next render `Alert` is not rendered at all.

## In real systems

- **Design systems** are built almost entirely out of props. A `Button` exposes `variant`, `size`, `disabled`, `loading` and `onClick`; everything else is forwarded with rest props so callers can add `aria-*` attributes or `data-testid`.
- **TypeScript prop types are the component's contract.** Teams treat a prop rename like an API change: the compiler finds every caller.
- **Validation at the boundary.** Props coming from your own code are type-checked; data coming from a server is not. Components that render external data usually validate or normalise it once (for example with Zod) before it is passed down as props.
- **Too many props is a design smell.** A component with 20 configuration props is usually trying to be several components. Composition with `children` or slot props ([[b4-components-as-props]]) is the usual fix.

## Trade-offs and alternatives

Props make data flow explicit: you can trace every value to its source, test a component by rendering it with chosen props, and reuse it anywhere. The cost appears in deep trees. When a value needed five levels down must be passed through four components that do not use it, that is **prop drilling** ([[b4-prop-drilling]]). The alternatives are composition (pass the finished element down instead of the data), Context for values many components read ([[b4-context-api]]), and external stores for app-wide state. Each trades some explicitness for convenience, so props remain the default and the others are used when drilling becomes painful.

## Common mistakes

- **Mutating a prop or something inside it.** Symptoms appear later and elsewhere. Copy before transforming, or ask the parent to change its state through a callback.
- **Expecting a default to replace `null`.** Defaults apply to `undefined` only; use `??` in the body when `null` should fall back too.
- **Reading `props.key`.** It is always `undefined`. Pass the id under another name, such as `id`.
- **Spreading all props onto a DOM element.** Unknown props become invalid attributes. Destructure what the component consumes first.
- **Writing `{ name: string }` as a type annotation in the parameter.** That renames; put the type after the pattern.
- **Believing a child only re-renders when its props change.** It re-renders whenever its parent does, unless it is wrapped in `memo`.

## Interview perspective

**"Can a child component modify its props?"** No. Props belong to the parent; the child treats them as read-only. React freezes the props object in development, so assigning to it throws. Nested objects are not frozen, but mutating them breaks one-way data flow and reference-based change detection. A strong answer then gives the fix: call a callback so the owner updates its state, or copy the prop into local state if the child needs an editable draft.

**"What is the difference between props and state?"** Props are inputs supplied by the parent; state is memory the component owns and changes with a setter. Both trigger re-renders when they change. See [[b4-props-vs-state]].

**"Why might passing `onClick={() => …}` hurt performance?"** It creates a new function each render. That matters only if the child is memoised, because `memo` compares props by reference and will see a new prop every time. Saying "inline functions are always slow" is a red flag; saying "it defeats `memo`, so stabilise it with `useCallback` when the child is memoised and expensive" is the strong answer.

**Follow-up: "How do you give a prop a default value in React 19?"** With a default parameter in the destructuring pattern. `defaultProps` no longer works on function components.

```quiz
Q: A parent renders `<Avatar size={null} />` and `Avatar` is declared as `function Avatar({ size = 40 })`. What is `size` inside `Avatar`?
- [ ] `40`, because `null` means "no value"
- [x] `null`, because a default applies only when the value is `undefined`
- [ ] `undefined`, because React removes `null` props
- [ ] `0`, because `null` is converted to a number
> JavaScript destructuring defaults fire only for `undefined`. `null` is a real value and is passed through unchanged. Use `size ?? 40` in the body if `null` should fall back as well.
```

```quiz
Q: A parent re-renders because its own state changed. Its child is a plain function component whose props are exactly the same as last time. What happens?
- [ ] React compares the props, sees no change and skips the child
- [x] The child's function runs again; React then updates only the DOM that differs
- [ ] The child is unmounted and mounted again
- [ ] Nothing, because props are frozen
> By default React renders every child of a component that renders. Skipping on equal props is an opt-in behaviour of `memo`. Re-rendering does not mean remounting: the child keeps its state, and the DOM is only patched where output changed.
```

```quiz
Q: Inside a child, `function List({ items }) { items.push('extra'); … }`. Why is this a bug even though no error is thrown?
- [ ] `push` is not allowed in React components
- [ ] It throws only in production
- [x] It changes the parent's array in place, so the parent's data changes without React being told
- [ ] It creates a copy, so the extra item is lost
> React freezes only the top-level props object, and only in development. `items` is the parent's array; mutating it edits the parent's data silently and keeps the same reference, so anything that detects changes by reference misses it.
```

## Practice

1. Write a `PriceTag` component that takes `amount` (number, required), `currency` (default `"USD"`) and `discount` (optional). Show the discounted price when `discount` is given. Then render it with `currency={null}` and decide how it should behave.
2. Refactor a component that reads `props.title`, `props.subtitle` and `props.onClose` five times each into a destructured signature. Add rest props and forward them to the outer `<div>`.
3. Take the `SortedList` example and fix it two ways: with a copy and `sort`, and with `toSorted()`. Explain why both leave the parent's order intact.
4. Add a `console.log` to a child, wrap it in `memo`, and pass `style={{ color: 'red' }}`. Observe it re-render on every parent render, then fix it by hoisting the style object to a module constant.

## Quick revision {#quick-revision}

- Props are the inputs a parent passes to a child; the child receives them as one object, like function arguments.
- JSX attributes become props: strings as-is, `{expr}` for anything else, bare attribute means `true`, nested content becomes `children`.
- `key` is consumed by React and is not a prop; in React 19 `ref` is a normal prop for function components.
- Data flows down through props; events flow up through callback props.
- Destructure in the signature: `function Card({ title, onClose, ...rest })`. Rename with `src: imageUrl`; type with `}: CardProps`.
- Defaults: `function Badge({ label = 'New' })`. Applies only to `undefined`; use `??` to also catch `null`.
- Object/array defaults are recreated every render; hoist them if reference equality matters.
- `defaultProps` is ignored on function components in React 19.
- Props are read-only. React freezes the props object (shallowly, in development). Never mutate nested values either.
- To "change a prop": compute a copy, call a parent callback, or copy it into local state as an initial value.
- A child re-renders whenever its parent renders; `memo` skips when all props are `Object.is` equal.

## Key takeaways {#key-takeaways}

- Props make a component reusable by letting the parent decide its data, options and callbacks.
- One-way data flow — data down, events up — means every value has a single owner you can find by walking up the tree.
- Destructuring documents a component's inputs in its signature; default parameters handle optional props, but only for `undefined`.
- A child must never modify its props; the fix is always a copy, a callback, or local state.
- Re-rendering is driven by the parent rendering, not by prop changes; reference-equal props matter only for memoised children.
