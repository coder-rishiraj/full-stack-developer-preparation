---
summary: React keeps a component's state for as long as the same component stays at the same place in the tree, and throws it away when that changes. You will learn the exact rules React uses, how to predict whether state survives a re-render, and how to keep or reset state on purpose with positions and keys.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why state belongs to a position in the render tree rather than to a component function or a JSX line
  - Predict whether state is preserved or reset when a parent re-renders with different JSX
  - Diagnose bugs caused by defining components inside other components or by changing wrapper elements
  - Use a key to reset a component's state when the entity it shows changes, and choose between key resets and other techniques
  - Keep state alive across hiding and switching by lifting it up or keeping the component mounted
---

## Introduction

Here is a bug almost every React developer meets. A chat app shows one conversation at a time, with a text box for a draft message. You type half a message to Alice, click on Bob in the sidebar, and the half-written message is still there, now addressed to Bob. Nothing in your code says "copy the draft"; React kept the state because, as far as it could tell, it was still the same text box.

The opposite bug happens too. You wrap a form in a `<div>` only when an option is ticked, and every tick of the option wipes what the user typed. Again nothing in your code says "clear the form"; React threw the state away because it decided the form was a different component.

Both behaviours come from one rule, and once you know it you can predict them and use them on purpose. This lesson teaches that rule (state is tied to a **position in the tree**), when state is **preserved**, when it is **reset**, and how **keys** let you override React's default decision.

## Before you start

- **State with `useState`** — a component can remember values between renders. See [[b4-rendering-lifecycle]].
- **Components, elements and the tree** — a component returns elements, and those elements form a tree that React compares between renders. See [[b4-react-values]] and [[b4-component-model]].
- **Reconciliation** — React compares the new element tree with the previous one to decide what to update. This lesson uses only the outline; [[b4-reconciliation]] has the details.
- **Keys in lists** — helpful but not required; [[b4-keys]] covers list keys in depth.

## The intuition

Think of a theatre with numbered seats. State is not attached to the person sitting in a seat; it is attached to the seat. If, at the next show, the same kind of person sits in seat 3, they find the programme left on the seat and keep it. If a different kind of person sits there, or the seat is removed, the programme goes in the bin. And if two people swap seats, they swap programmes too, unless they carry name badges (keys) that let the usher match each person to their own programme wherever they sit.

In React terms: the **seat** is a position in the render tree, the **kind of person** is the component type (`Counter`, `'input'`, `'div'`), and the **name badge** is the `key`. React keeps a component's state while the same type with the same key stays at the same position.

## State lives in the tree, not in the component

When you write `const [count, setCount] = useState(0)` inside `Counter`, it is natural to think the count lives "inside" the `Counter` function. It does not. A function cannot remember anything between calls. React stores the state in its own internal tree (the **fiber** tree, see [[b4-fiber]]) at the node where that component was rendered, and hands it back each time it calls `Counter` for that node.

That is why rendering `Counter` twice gives two independent counters:

```jsx title="TwoCounters.jsx"
function Counter() {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>Clicked {count}</button>;
}

function App() {
  return (
    <>
      <Counter />
      <Counter />
    </>
  );
}
```

Clicking the first button only increases the first count. The two `<Counter />` elements are at different positions (first child and second child of the fragment), so React gives each one its own storage. The rest of the lesson asks one question in different situations: *after a re-render, is the component at this position still "the same" one?*

React answers it by comparing, at each position, the new element with the one rendered there last time:

```mermaid title="How React decides whether state survives"
flowchart TD
  A["Element at this position after re-render"] --> B{"Same type as before?"}
  B -- No --> R["Unmount old, mount new: state reset (whole subtree)"]
  B -- Yes --> C{"Same key as before?"}
  C -- No --> R
  C -- Yes --> P["Update in place: state preserved"]
```

"Type" means the component function or class itself (compared by reference), or the tag name for DOM elements such as `'div'` and `'input'`. A missing key counts as a key too: two elements with no key have equal keys.

## Preserving State {#b4-preserving-state}

**Preserving state** means that when a parent re-renders, a child component keeps the values in its `useState`, `useReducer` and `useRef` instead of starting again from the initial values. React preserves a component's state as long as it keeps rendering the same component type, with the same key, at the same position in the tree. Props may change freely; they do not affect whether state is kept.

### Same position, same type: state is kept

```jsx title="PropsChangeStateStays.jsx"
function Counter({ label }) {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>{label}: {count}</button>;
}

function App() {
  const [fancy, setFancy] = useState(false);
  return (
    <div>
      {fancy ? <Counter label="Fancy" /> : <Counter label="Plain" />}
      <button onClick={() => setFancy(!fancy)}>Toggle</button>
    </div>
  );
}
```

Click the counter once ("Plain: 1"), then click Toggle. The button now reads **"Fancy: 1"**, not "Fancy: 0". It is tempting to read the ternary as "two different counters", but React never sees your `?:`. It sees only the result: in both renders, the first child of the `<div>` is a `Counter`. Same type at the same position means it is the same component, so React updates its props (`label`) and keeps its state.

Your JSX's line numbers and conditions do not matter; only the shape of the returned tree does.

### Empty slots keep later siblings in place

A natural worry: if you insert or remove something conditionally, do later siblings "move" and lose state? With `&&` and ternaries, no:

```jsx title="ConditionalSibling.jsx"
function App() {
  const [showTip, setShowTip] = useState(false);
  return (
    <div>
      {showTip && <p>Tip: click the counter</p>}
      <Counter label="Main" />
      <button onClick={() => setShowTip(!showTip)}>Toggle tip</button>
    </div>
  );
}
```

(`Counter` is the same as above.) When `showTip` is `false`, the expression evaluates to `false`, which React renders as nothing but still counts as a child **slot**. The `Counter` is the second child in both cases, so toggling the tip keeps its count. We checked this with React 19.2 in jsdom: after toggling, a counter placed after a `{cond && ...}` kept its value. The same applies to `null` and `undefined` children.

### Preserving state while a component is hidden

When a component stops being rendered, its state is destroyed. If you want a tab or panel to remember its state while hidden, you have three options:

1. **Keep it mounted and hide it with CSS**, for example `<div hidden={tab !== 'a'}><Editor /></div>`. The component stays in the tree, so its state survives. This is fine for a few panels; with many heavy panels, every one keeps rendering.
2. **Lift the state up** to a parent that stays mounted, and pass it down as props. The child can then be unmounted freely, because it no longer owns the data. This is the usual answer for something like per-conversation drafts: keep `drafts` as an object keyed by contact id in the parent.
3. **Store it outside React**, for example in `localStorage` or a server, for state that should survive reloads too.

React 19.2 also added an `<Activity mode="hidden">` component that hides its children while keeping their state, as a built-in form of option 1. Check your React version before relying on it.

### Where preserving state goes wrong

Preserving is the default, so the bugs are cases where you *wanted* a reset. The chat draft is the classic example:

```jsx title="DraftLeaksBetweenContacts.jsx"
const contacts = ['Alice', 'Bob'];

function Chat({ contact }) {
  const [draft, setDraft] = useState('');
  return (
    <div>
      <textarea
        value={draft}
        onChange={(e) => setDraft(e.target.value)}
        placeholder={`Message ${contact}`}
      />
    </div>
  );
}

function App() {
  const [to, setTo] = useState('Alice');
  return (
    <>
      {contacts.map((c) => (
        <button key={c} onClick={() => setTo(c)}>{c}</button>
      ))}
      <Chat contact={to} />
    </>
  );
}
```

Type a message, click Bob, and the draft stays. `Chat` is the same type at the same position, so React preserved it. Only the `contact` prop changed. The next two sections show how to fix this.

## Resetting State {#b4-resetting-state}

**Resetting state** means React throws away a component's state (and the state of everything inside it) and creates a fresh instance that starts from its initial values. React does this whenever a component is **unmounted** — removed from the position it occupied — and something new is mounted. Effects clean up, refs start again, and DOM nodes inside are recreated.

Three changes cause a reset at a given position:

1. The **component type changes** (for example `<Counter>` becomes `<p>`, or `<div>` becomes `<section>`).
2. The **key changes** (covered in the next section).
3. The component **stops being rendered** there and later comes back.

### A different type resets the whole subtree

The important and less obvious part is that a type change resets **everything below it**, even components whose own type did not change:

```jsx title="WrapperChangeResets.jsx"
function Counter({ label }) {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>{label}: {count}</button>;
}

function App() {
  const [boxed, setBoxed] = useState(false);
  return (
    <div>
      {boxed ? (
        <section><Counter label="Inside" /></section>
      ) : (
        <div><Counter label="Inside" /></div>
      )}
      <button onClick={() => setBoxed(!boxed)}>Toggle wrapper</button>
    </div>
  );
}
```

Click the counter a few times, then toggle the wrapper: the counter returns to 0. At the first child slot, a `<div>` became a `<section>`. Different type, so React removes the `<div>` and everything inside it, then builds the `<section>` subtree from scratch. The `Counter` inside looked identical, but it was part of the removed subtree.

This is the "form loses its input when an option is ticked" bug from the introduction. Keep wrapper structure stable (apply a class or style conditionally rather than switching tag), or move the conditional so it does not wrap stateful children.

### Defining a component inside another component

This version resets on every render, which is one of the most common React bugs:

```jsx title="NestedDefinitionBug.jsx"
function App() {
  const [ticks, setTicks] = useState(0);

  // A new function object is created on every render of App
  function Field() {
    const [text, setText] = useState('');
    return <input value={text} onChange={(e) => setText(e.target.value)} />;
  }

  return (
    <>
      <Field />
      <button onClick={() => setTicks(ticks + 1)}>Re-render ({ticks})</button>
    </>
  );
}
```

Type something, click the button, and the text is gone. Each render of `App` creates a brand-new `Field` function. React compares types by reference, so the new `Field` is a different type from the previous one, and the old instance is unmounted. In a real app, where typing itself re-renders the parent, the input can even lose focus after every keystroke. The fix is to **declare components at the top level** of the module and pass anything they need as props.

### Resetting on purpose

Sometimes a reset is exactly what you want. Ways to get one, from most to least common:

- **Change the key** — the cleanest way to say "this is a different thing now" (next section).
- **Render at a different position**, for example `{to === 'Alice' && <Chat contact="Alice" />}{to === 'Bob' && <Chat contact="Bob" />}`. Each `Chat` has its own slot, so switching mounts a different one. This works for two or three fixed options but does not scale.
- **Reset state manually** in an event handler, for example calling `setDraft('')` when the user picks a contact. This keeps the component mounted and resets only what you choose. Avoid doing it in a `useEffect` that watches a prop: the component first renders once with the stale state, then again after the effect, and you have to remember every piece of state to clear.

## How Keys Affect Component State {#b4-keys-state-reset}

A **key** is a special prop that gives an element an identity among its siblings. Keys are best known from lists, where they let React match items when the list is reordered (see [[b4-keys]]). But a key works on any element, and its effect on state is simple: **React treats elements with different keys as different components**. Change a component's key and React unmounts the old instance and mounts a new one with fresh state. Keep the key the same and, like any other component at the same position, it keeps its state, even if it moves among keyed siblings.

The key is not passed to your component as a prop; `props.key` is not available. It is information for React only.

### Fixing the chat draft with a key

```jsx title="DraftPerContact.jsx"
const contacts = ['Alice', 'Bob'];

function Chat({ contact }) {
  const [draft, setDraft] = useState('');
  return (
    <textarea
      value={draft}
      onChange={(e) => setDraft(e.target.value)}
      placeholder={`Message ${contact}`}
    />
  );
}

function App() {
  const [to, setTo] = useState('Alice');
  return (
    <>
      {contacts.map((c) => (
        <button key={c} onClick={() => setTo(c)}>{c}</button>
      ))}
      <Chat key={to} contact={to} />
    </>
  );
}
```

The only change is `key={to}`. When `to` goes from `'Alice'` to `'Bob'`, the element at that position is still a `Chat`, but its key changed, so React unmounts Alice's `Chat` and mounts a new one for Bob with an empty draft. Switching back to Alice also gives an empty draft: Alice's old instance was destroyed, not stored. If drafts should be remembered per contact, that is a "preserve while hidden" requirement, and the answer is to lift the drafts into the parent (as described above), not to rely on keys.

### Same key, different position among siblings

In the theatre analogy, keys are name badges. They let React follow a component when its position among siblings changes:

```jsx title="KeyedSwap.jsx"
function Counter({ label }) {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>{label}: {count}</button>;
}

function App() {
  const [flipped, setFlipped] = useState(false);
  const a = <Counter key="a" label="A" />;
  const b = <Counter key="b" label="B" />;
  return (
    <div>
      {flipped ? [b, a] : [a, b]}
      <button onClick={() => setFlipped(!flipped)}>Swap</button>
    </div>
  );
}
```

Click A once and B three times, then Swap: the buttons now read "B: 3", "A: 1". React matched each child by key, moved the DOM nodes, and kept each counter's state. Without keys, React would match by index: the first slot would keep the first slot's count (1) and only the label would change, so "B" would show A's count. That is exactly the bug that array-index keys cause in lists, explained step by step in [[b4-index-key-danger]].

Keys only need to be unique **among siblings**, and they only compare against the element that was at the same position (or in the same sibling list) before. A key does not make state global: two `Chat key="bob"` elements in different parents are unrelated.

### Keys versus a ternary with two branches

Return to the earlier ternary `fancy ? <Counter label="Fancy" /> : <Counter label="Plain" />`, where state was preserved. Giving the branches different keys turns them into different components:

```jsx title="TernaryWithKeys.jsx"
function Counter({ label }) {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>{label}: {count}</button>;
}

function App() {
  const [fancy, setFancy] = useState(false);
  return (
    <div>
      {fancy ? <Counter key="fancy" label="Fancy" /> : <Counter key="plain" label="Plain" />}
      <button onClick={() => setFancy(!fancy)}>Toggle</button>
    </div>
  );
}
```

Now "Plain: 1" followed by Toggle gives "Fancy: 0". This is a clean way to tell React "these two branches are unrelated".

### Resetting an uncontrolled form with a key

Keys reset DOM state too, not only hook state. An uncontrolled input whose `defaultValue` changes keeps showing the old text, because `defaultValue` only applies when the input is created (see [[b4-uncontrolled]]). Keying the form on the record being edited makes every field start fresh:

```jsx title="EditUser.jsx"
const users = [
  { id: 1, name: 'Ada' },
  { id: 2, name: 'Grace' },
];

function App() {
  const [selected, setSelected] = useState(users[0]);
  return (
    <>
      {users.map((u) => (
        <button key={u.id} onClick={() => setSelected(u)}>{u.name}</button>
      ))}
      <form key={selected.id}>
        <input name="name" defaultValue={selected.name} />
      </form>
    </>
  );
}
```

Clicking Grace recreates the form, so the input shows "Grace". Without the key, it would keep showing whatever was in it.

### What a key reset costs

A key change is a full unmount and mount: effects run their cleanups and run again, child components lose their state, DOM nodes are discarded and recreated, and focus inside the subtree is lost. For a small form this is negligible and far simpler than clearing each field. For a large subtree, such as a whole page keyed by `userId`, it may re-fetch data and repaint more than needed; then consider resetting only the piece of state that must change, or keying a smaller child.

Never use a key that changes on every render, such as `key={Math.random()}`. That remounts the component every time, destroying its state and wasting work.

## How it works internally

During reconciliation, React walks the previous fiber tree and the new element tree together. For a single child at a position, it compares the element's `type` and `key` with those of the existing fiber. If both match, React reuses the fiber, which holds the component's hook list (its state, reducers, refs and effects) and its DOM node, and updates props. If either differs, React marks the old fiber and all its descendants for deletion (running effect cleanups on commit) and creates new fibers, whose hooks start from their initial values.

For a list of children (an array, or several children with keys), React first matches by key, so a keyed child can move to a different index and keep its fiber. Children without keys are matched by index. Holes such as `false`, `null` and `undefined` occupy indices, which is why conditionally rendered siblings do not shift their neighbours.

None of this looks at your JSX source: the same JSX line can produce different types (the nested-component bug) and two different lines can produce the same type at the same position (the ternary case).

## In real systems

- **Detail pages and editors** keyed by record id (`<ProfileForm key={user.id} />`) so that switching records starts with clean form state, validation errors and scroll position.
- **Chat and email clients** lift per-thread drafts into a store keyed by thread id, so drafts survive switching threads.
- **Tabbed interfaces** keep expensive tabs mounted and hidden (or use `Activity` in React 19.2+) when users expect each tab to remember its state.
- **Routers** decide whether navigating between two URLs with the same route component preserves state; many re-use the component, which is why route components often key their content on a route parameter.
- **Code review** often catches components defined inside components, which cause mysterious focus loss and state resets.

## Trade-offs and alternatives

| Goal | Technique | Cost |
|---|---|---|
| Fresh state when an entity changes | `key={entity.id}` | Full remount of the subtree |
| Reset one value on an event | Call its setter in the event handler | Must remember each value to reset |
| Keep state while hidden | Keep mounted, hide with CSS or `Activity` | Hidden components still use memory |
| Keep state after unmount | Lift state up or store it externally | More props or a store to manage |
| Two unrelated branches | Different keys, or different positions | None beyond the remount |

Resetting state in a `useEffect` that watches a prop is the alternative to avoid: it renders once with stale data, then again, and is easy to get partly wrong.

## Common mistakes

- **Expecting a ternary to reset state.** Two branches that render the same type at the same position share state. Add different keys.
- **Changing a wrapper tag conditionally.** Switching `<div>` to `<section>` (or adding a wrapper) resets everything inside. Keep the structure stable.
- **Defining components inside components.** The type changes every render, so state resets and inputs lose focus. Move them to the top level.
- **Using `key={Math.random()}` or `Date.now()`.** The component remounts on every render. Keys must be stable for the same entity.
- **Thinking a key reset remembers old instances.** Switching back to an earlier key gives a new instance, not the old one. Lift state up to remember it.
- **Syncing state from props in an effect** instead of keying or computing during render. It causes an extra render with stale state.

## Interview perspective

**"When does React preserve a component's state?"** A strong answer: when the same component type with the same key stays at the same position in the tree across renders. Props can change. State belongs to the position, not to the function.

**"How do you reset a component's state when a prop changes?"** Give it a key derived from that prop, such as `key={userId}`. Mention the cost (full remount) and the alternatives (reset specific state in the event that changes the prop, or lift state up).

**"Why does my input lose focus on every keystroke?"** Typical causes: the component is defined inside another component, its key changes every render, or a wrapper element's type changes. Each one makes React unmount and remount the input.

Follow-ups: why `{cond && <A />}` does not shift later siblings (holes keep their slot); how keyed children keep state when reordered; what happens to effects on a key change (cleanup, then a fresh mount).

```quiz
Q: `App` renders `{isAdmin ? <Panel title="Admin" /> : <Panel title="User" />}`. A user types into a text box inside `Panel`, then `isAdmin` flips. What happens to the typed text?
- [x] It is kept, because the same component type is at the same position
- [ ] It is reset, because a different JSX branch was rendered
- [ ] It is reset, because the `title` prop changed
- [ ] React logs a warning about duplicate components
> React only sees the resulting tree: a `Panel` at the same slot both times, so it updates props and keeps state. Branches in your code and changed props do not cause resets. Adding different keys to the two branches would reset it.
```

```quiz
Q: Which change resets the state of a `Counter` rendered as `<div><Counter /></div>`?
- [ ] Changing a prop passed to `Counter`
- [ ] Rendering `{false}` as an earlier sibling of the `div`
- [x] Changing the wrapper from `<div>` to `<section>`
- [ ] Re-rendering the parent with identical JSX
> A different type at a position unmounts that element and its whole subtree, so `Counter` mounts fresh. Prop changes and identical re-renders keep state, and a `false` hole keeps its own slot so the `div` does not move.
```

```quiz
Q: In a chat app, `<Chat key={contactId} />` resets the draft when switching contacts. The product team now wants each contact's draft to be remembered when the user switches back. What is the right change?
- [ ] Remove the key so React preserves the draft
- [ ] Use the same key for every contact
- [x] Lift drafts into the parent as an object keyed by contact id and pass the current draft down
- [ ] Use `key={Math.random()}`
> A key reset destroys the old instance, so nothing is remembered; removing the key would show one contact's draft for every contact. Storing drafts per contact in a parent that stays mounted keeps each one while `Chat` is still reset per contact.
```

## Practice

1. Predict, then check, what happens to a counter's value in each case: a ternary between two `Counter`s; the same with different keys; a `Counter` wrapped in `<div>` vs `<span>`; a `Counter` after `{show && <p />}`.
2. Fix the nested-component bug in `NestedDefinitionBug.jsx` and explain why your fix works.
3. Build a two-tab interface where tab A has a text box. Make it keep its text when switching tabs, first by keeping it mounted, then by lifting state up.
4. Build a profile editor with uncontrolled inputs that shows the selected user's data correctly when the selection changes, using a key.

## Quick revision {#quick-revision}

- State is stored by React at a **position in the tree**, not inside the component function.
- **Preserved** when the same type with the same key renders at the same position; props may change.
- **Reset** when the type changes, the key changes, or the component stops rendering there. A type change resets the whole subtree.
- Ternaries between the same component type preserve state; React never sees the condition.
- `false`, `null` and `undefined` children keep their slot, so later siblings keep state.
- Components defined inside components get a new type every render and reset (and lose focus).
- `key={id}` is the standard way to reset a component when the entity it shows changes; it costs a full remount.
- Keyed siblings keep state when reordered; unkeyed ones are matched by index.
- To keep state while hidden: keep mounted and hide, lift state up, or store externally.

## Key takeaways {#key-takeaways}

- React decides whether a component is "the same" by its type, its key and its position in the tree, never by your JSX source.
- Preserving state is the default; most bugs are places where you expected a reset, or caused one by changing types without meaning to.
- Keys are an explicit identity: a new key means a new component with fresh state, and the same key lets a component keep its state as it moves among siblings.
- A key reset discards the old state for good; to remember state across switching, lift it up or keep the component mounted.
- Declare components at the top level and keep wrapper structure stable to avoid accidental resets.
