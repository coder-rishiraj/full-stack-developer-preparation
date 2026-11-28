---
summary: Components constantly need to pass information to each other — a page tells a list what to show, a button tells its form it was clicked, a filter tells a sibling table to narrow its rows. You will learn the three directions of communication in React, the mechanism each one uses, and how to design component interfaces so the data flow stays easy to follow.
difficulty: beginner
minutes: 45
objectives:
  - Pass data, configuration and UI from parent to child with props, including children and slot props
  - Design callback props that let a child report events and data to its parent
  - Connect two sibling components through their common parent and explain why there is no direct channel
  - Choose between props, callbacks, Context, stores and refs for a given communication need
  - Debug common callback bugs such as calling a handler during render
---

## Introduction

A React app is a tree of components, and almost no component works alone. A `ProductPage` tells a `ProductList` which products to show. An `AddToCartButton` needs to tell someone that it was clicked. A `CategoryFilter` needs a `ProductTable` next to it to show only matching rows.

**Component communication** is how information moves between components. React deliberately gives you very few channels, and each has a fixed direction:

- **Parent → child**: the parent passes **props**.
- **Child → parent**: the parent passes a **function as a prop**, and the child calls it.
- **Sibling → sibling**: there is no direct channel. Siblings communicate through their **common parent**, which owns the shared state.

That is the whole model, often summarised as **data flows down, events flow up**. Context and external stores extend it for long distances, but they follow the same rule: one owner holds the data and others read it. This lesson teaches the three directions in turn, then shows how to pick the right tool when the basic channels are not enough.

Why so restrictive? Because if any component could change any other component's data, a wrong value on screen could have been caused by anything. With one-way flow you find the source of a value by walking up the tree, and you find who can change it by looking for callbacks passed down. The restriction is what makes large React apps debuggable.

## Before you start

- **Props** — how a parent passes values to a child, and why they are read-only. See [[b4-props]].
- **State** — owning data that changes. See [[b4-state]].
- **Event handlers** — `onClick={handler}` in JSX. See [[b4-event-handlers]].
- Recommended: [[b4-state-placement]], which explains where shared state should live.

## The intuition

Think of a restaurant. The head chef (the parent) gives instructions to the line cooks (children): "two steaks, medium". Cooks do not change the order ticket; they cook from it. When a cook finishes, they do not walk into the dining room and tell the guest; they call "order up" to the chef, who decides what happens next. Two cooks who need to coordinate — the grill and the sauce station — do not keep private notes; they both work from the chef's ticket.

Props are the tickets passed down. "Order up" is a callback passed down and called upward. Coordinated cooks are siblings reading the same state from a common parent.

## Parent → Child via Props {#b4-parent-child-data}

**Parent-to-child communication** is a parent component sending information to a component it renders, by passing **props** in JSX. It is the basic direction of data in React and the only one built into the rendering model: every render, the parent produces a fresh props object for each child, so the child always sees the parent's current values.

A parent can send three kinds of things down:

**Data to display or use.** Values from the parent's state, props or computations.

**Configuration.** Options that change how the child looks or behaves, such as `variant="danger"`, `size="small"` or `disabled`.

**UI to place inside.** Elements passed as `children` or as named slot props, so the child can position content it knows nothing about.

```jsx title="ParentToChild.jsx"
function Card({ title, tone = 'neutral', footer, children }) {
  return (
    <article className={`card card-${tone}`}>
      <h3>{title}</h3>
      <div>{children}</div>
      {footer && <footer>{footer}</footer>}
    </article>
  );
}

function App() {
  const user = { name: 'Ada', posts: 12 };
  return (
    <Card title={user.name} tone="info" footer={<small>{user.posts} posts</small>}>
      <p>Joined in 1843.</p>
    </Card>
  );
}
```

`title` is data, `tone` is configuration, and `children` and `footer` are UI. `Card` does not know anything about users; the parent decided what goes in each slot. Passing UI rather than data is a powerful habit: it keeps the child generic and reusable, and it is the first remedy for prop drilling ([[b4-prop-drilling]], [[b4-composition]]).

### Updates flow down automatically

When the parent's state changes, the parent renders again and every child receives new props. The child does not subscribe to anything; it is simply called again with the new values. The child must not try to keep its own copy of the data in sync, because the prop is already the current value:

```jsx title="Countdown.jsx"
function Display({ seconds }) {
  // No local copy: seconds is always the parent's current value
  return <p>{seconds > 0 ? `${seconds}s left` : 'Done'}</p>;
}

function App() {
  const [seconds, setSeconds] = useState(3);
  return (
    <>
      <Display seconds={seconds} />
      <button onClick={() => setSeconds((s) => Math.max(0, s - 1))}>Tick</button>
    </>
  );
}
```

Each click updates `App`'s state, `App` re-renders, and `Display` shows the new value: "3s left", "2s left", "1s left", "Done". If `Display` had copied `seconds` into its own `useState`, it would keep showing "3s left" forever, because initial state is read only once ([[b4-initial-state]]).

### Rules for the receiving side

The child must treat everything it receives as read-only ([[b4-props-immutability]]). A child that wants to transform a prop for display computes a new value (`const sorted = items.toSorted()`); a child that wants to *change* it must ask the parent, which is the next direction.

A child can also be told to **reset itself** by its parent. Changing the `key` prop makes React discard the child and create a fresh one with new state ([[b4-keys-state-reset]]). `<ChatInput key={contactId} />` clears the draft whenever the contact changes, without the child needing to know.

## Child → Parent via Callbacks {#b4-child-parent-callbacks}

**Child-to-parent communication** is a child component informing its parent that something happened — a click, a submission, a new value — by **calling a function the parent passed down as a prop**. The parent defines what should happen; the child decides *when* it happens and can pass data along as arguments.

The child cannot reach the parent's state directly, and it cannot return values to the parent from render. Callbacks are the mechanism:

```jsx title="Callbacks.jsx"
function QuantityPicker({ value, onChange }) {
  return (
    <div>
      <button onClick={() => onChange(value - 1)} disabled={value <= 1}>-</button>
      <span> {value} </span>
      <button onClick={() => onChange(value + 1)}>+</button>
    </div>
  );
}

function App() {
  const [qty, setQty] = useState(1);
  const price = 25;
  return (
    <>
      <QuantityPicker value={qty} onChange={setQty} />
      <p>Total: ${qty * price}</p>
    </>
  );
}
```

Follow one click on "+". The button calls `onChange(2)`. `onChange` *is* `setQty`, passed down by `App`, so `App`'s state becomes `2`. `App` re-renders: `QuantityPicker` gets `value={2}` and the total becomes $50. The child sent an event up; the parent changed its state; the new data flowed down. That loop — **event up, state change, data down** — is how nearly all interactivity in React works.

### Designing callback props

A few conventions make callbacks easy to read and hard to misuse.

**Name props `onSomething`, handlers `handleSomething`.** The prop name describes the event from the child's point of view (`onSave`, `onSelect`, `onChange`); the parent's function describes what it does (`handleSave`). `<Editor onSave={handleSave} />` reads naturally.

**Pass data as arguments, not implementation details.** `onSelect(productId)` is a better interface than `onSelect(event)`, because the parent should not have to know that the child uses a button, a list item or a keyboard shortcut. A child that wraps an input usually reports the value: `onChange(e.target.value)`, as the `SearchBox` in [[b4-sharing-state]] does.

**Report intent, let the parent decide.** A `DeleteButton` should call `onDelete(id)`; it should not delete anything itself. The parent might confirm first, call an API, or update a list. Keeping decisions in the owner keeps the child reusable.

**Optional callbacks need a guard.** If a callback prop is optional, call it as `onClose?.()` or check it first, otherwise a caller that omits it causes a `TypeError`.

### The most common callback bug

Callbacks must be *passed*, not *called*, in JSX:

```jsx
<button onClick={onSave}>Save</button>               // passes the function: runs on click
<button onClick={() => onSave(item.id)}>Save</button> // passes a new function: runs on click
<button onClick={onSave(item.id)}>Save</button>       // calls onSave NOW, during render
```

The third line runs `onSave` every time the component renders and passes its *return value* as the click handler. If `onSave` sets state in the parent, the parent re-renders, which renders the child, which calls `onSave` again — React stops the loop with "Too many re-renders". When you need to pass an argument, wrap the call in an arrow function.

### Validation and child-owned state

A child may own state that the parent does not care about, and only report the result. A form can keep its draft fields locally and call `onSubmit(values)` once, when the user submits:

```jsx title="ChildReportsResult.jsx"
function NewTodoForm({ onAdd }) {
  const [text, setText] = useState(''); // draft: only this form cares

  function handleSubmit(e) {
    e.preventDefault();
    const trimmed = text.trim();
    if (!trimmed) return;      // the child validates its own input
    onAdd(trimmed);            // and reports only the finished value
    setText('');
  }

  return (
    <form onSubmit={handleSubmit}>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <button>Add</button>
    </form>
  );
}

function App() {
  const [todos, setTodos] = useState([]);
  return (
    <>
      <NewTodoForm onAdd={(t) => setTodos((prev) => [...prev, t])} />
      <ul>{todos.map((t, i) => <li key={i}>{t}</li>)}</ul>
    </>
  );
}
```

The parent receives a clean string only when a todo is ready. It never sees keystrokes, so it does not re-render while the user types. This is colocation at work ([[b4-state-colocation]]). The list uses index keys only because todos here are never reordered or removed; real lists should use stable ids ([[b4-keys]]).

### Callbacks and re-renders

A callback written inline, such as `onAdd={(t) => …}`, is a new function each time the parent renders. That is harmless unless the child is wrapped in `memo`, where a new function prop defeats the memoisation. `useCallback` keeps the reference stable when that matters ([[b4-usecallback]]); passing a state setter directly, as `onChange={setQty}` does above, needs nothing because React guarantees setters are stable.

## Sibling Communication {#b4-sibling-communication}

**Sibling communication** is making two components that share a parent — but not each other — react to each other: a filter and a table, a list and a detail pane, a form and a preview. React has **no direct channel between siblings**. One sibling cannot pass props to another, call another's functions, or read another's state.

The solution is to **lift the shared state to the closest common parent** ([[b4-lifting-state]]). The parent owns the data; one sibling changes it through a callback; the other reads it through props. Communication between siblings becomes the two directions you already know, joined at the parent:

```mermaid title="Siblings communicate through their parent"
flowchart TD
  P["Parent (owns selectedId)"]
  A["ContactList"]
  B["ContactDetails"]
  A -->|"onSelect(id) callback up"| P
  P -->|"selectedId prop down"| A
  P -->|"contact prop down"| B
```

```jsx title="ListAndDetails.jsx"
const CONTACTS = [
  { id: 1, name: 'Ada Lovelace', email: 'ada@example.com' },
  { id: 2, name: 'Grace Hopper', email: 'grace@example.com' },
];

function ContactList({ contacts, selectedId, onSelect }) {
  return (
    <ul>
      {contacts.map((c) => (
        <li key={c.id}>
          <button onClick={() => onSelect(c.id)}>
            {c.id === selectedId ? '> ' : ''}{c.name}
          </button>
        </li>
      ))}
    </ul>
  );
}

function ContactDetails({ contact }) {
  if (!contact) return <p>Select a contact.</p>;
  return <p>{contact.name}: {contact.email}</p>;
}

function App() {
  const [selectedId, setSelectedId] = useState(null);
  const selected = CONTACTS.find((c) => c.id === selectedId); // derived
  return (
    <>
      <ContactList contacts={CONTACTS} selectedId={selectedId} onSelect={setSelectedId} />
      <ContactDetails contact={selected} />
    </>
  );
}
```

Clicking "Grace Hopper" calls `onSelect(2)`, which sets `App`'s `selectedId`. `App` re-renders, `ContactList` marks Grace as selected, and `ContactDetails` shows her email. Neither sibling knows the other exists. You could replace `ContactDetails` with a map, a chat panel or nothing, and `ContactList` would not change. `App` stores only the id and computes the selected contact, so there is one copy of each contact ([[b4-avoid-redundant-state]]).

### When the common parent is far away

If the two components sit in distant branches — a header badge and a deep settings page — lifting puts the state high and forces drilling through many layers. The options then are:

- **Context**: put the state in a provider above both; each reads it with `useContext` ([[b4-context-api]]).
- **An external store**: both subscribe to the same store slice ([[b4-global-state]]).
- **The URL**: if the shared value is navigation-like (selected tab, filters), both read it from the URL ([[b4-use-search-params]]).
- **A query cache**: if both show server data, both read the same cached query and a mutation invalidates it ([[b4-server-vs-client-state]]).

All four keep the same principle: there is one owner, and the siblings read from it.

> [!WARNING] Avoid ad-hoc event buses
> A global event emitter that siblings publish to and subscribe to does make siblings "talk directly", but it moves state outside React, hides the data flow, and needs manual subscription cleanup in effects. React will not re-render on such events unless you also copy the data into state, so you end up with two sources of truth. Use shared state instead.

## Escape hatch: telling a child to do something

Occasionally a parent needs to trigger an *action* in a child rather than change data — focus an input, scroll a list, play a video. These are imperative DOM operations that do not map well to props. The tool for them is a **ref** ([[b4-refs]]). In React 19, a function component receives `ref` as a normal prop ([[b4-ref-as-prop]]) and can attach it to a DOM element, or expose a small set of methods with `useImperativeHandle` ([[b4-useimperativehandle]]).

Use this sparingly. If you can express the need as data — `isOpen`, `selectedIndex`, `autoFocus` — props are clearer, because the parent then describes *what* the child should look like rather than issuing commands.

## Choosing a channel

| Need | Use |
|---|---|
| Give a child data or options | Props |
| Give a child UI to place | `children` or slot props |
| Let a child report an event or value | Callback prop `onX` |
| Reset a child's internal state | Change its `key` |
| Let two siblings stay in sync | Lift state to the common parent |
| Share a value with many components at many depths | Context |
| Large app-wide state updated from many places | External store |
| Trigger an imperative DOM action in a child | Ref (`ref` prop, `useImperativeHandle`) |

## In real systems

- **Form libraries** use the controlled pattern at scale: each field gets `value` and `onChange` props from a form owner, so validation and submission happen in one place ([[b4-form-libraries]]).
- **Design systems** standardise callback names (`onChange`, `onOpenChange`, `onValueChange`) and pass values rather than DOM events, so components can be swapped without changing callers.
- **List/detail screens** almost always store a selected id in the parent or URL and derive the selected record.
- **Large apps** use Context for cross-cutting values (theme, auth, locale) and props for everything else; reading everything from context makes components hard to reuse.

## Common mistakes

- **Calling a callback in JSX**: `onClick={onSave(id)}` runs during render. Wrap it: `onClick={() => onSave(id)}`.
- **Copying a prop into state to "receive updates".** The prop already is the latest value; the copy freezes it.
- **Child mutates data the parent passed** instead of calling a callback. The parent is not notified.
- **Siblings syncing their own copies with effects.** Lift the state to one owner.
- **Passing DOM events up** (`onChange(e)`) when the parent only needs a value. It leaks the child's implementation.
- **Using refs to call child methods for things that are really data.** Prefer a prop such as `isOpen`.

## Interview perspective

**"How do components communicate in React?"** Describe the three directions: props down, callbacks up, siblings through a common parent. Explain *why* the flow is one-way: one owner per value makes the source of any change traceable. Then mention Context and stores for long distances.

**"How does a child update the parent's state?"** The parent passes a function — often a setter or a handler that calls one — and the child calls it, optionally with data. The child never touches the parent's state directly.

**"How do two sibling components share data?"** Lift the state to the closest common parent. A strong answer includes the list/detail example and adds "store the id, derive the record".

**Follow-up: "What about distant components?"** Context for widely read, rarely changing values; a store for larger state; the URL for shareable state. Mention that an event bus works but bypasses React's data flow.

```quiz
Q: What does `<button onClick={onRemove(item.id)}>Remove</button>` do?
- [ ] Removes the item when the button is clicked
- [x] Calls `onRemove` during render and uses its return value as the click handler
- [ ] Throws a syntax error
- [ ] Passes `item.id` to the button element
> Braces evaluate an expression. `onRemove(item.id)` is a call, so it runs while rendering. Write `onClick={() => onRemove(item.id)}` to pass a function that runs on click.
```

```quiz
Q: `FilterBar` and `ResultsTable` are siblings. Typing in `FilterBar` must narrow the table. What is the idiomatic design?
- [ ] `FilterBar` keeps the filter in state and passes it to `ResultsTable` as a prop
- [ ] `ResultsTable` reads `FilterBar`'s state with a ref
- [x] Their parent owns the filter, passes it to `ResultsTable`, and passes an `onFilterChange` callback to `FilterBar`
- [ ] Both keep a copy and sync it with `useEffect`
> Siblings have no direct channel; a component can only pass props to the components it renders. Lifting the filter to the parent gives one owner, with an event going up from one sibling and data coming down to the other.
```

```quiz
Q: Why is `onSelect(productId)` usually a better callback signature than `onSelect(event)`?
- [x] The parent gets the data it needs without depending on how the child is built
- [ ] Events cannot be passed to parent components
- [ ] It avoids a re-render
- [ ] React requires callbacks to receive primitives
> Passing the event ties the parent to the child's markup (which element, which event). Passing a meaningful value keeps the interface stable even if the child switches from a button to a keyboard shortcut.
```

## Practice

1. Build a `Rating` component with `value` and `onChange` props and five star buttons. Show the selected rating in the parent.
2. Build a `TemperatureConverter` with two sibling inputs (Celsius and Fahrenheit) that stay in sync. Decide what single value the parent should store.
3. Convert a `Modal` that controls its own `isOpen` into a controlled component with `isOpen` and `onClose`. Then use it from two different parents.
4. Find the bug: a child receives `items` and calls `items.push(newItem)` when a button is clicked. Rewrite it with a callback.
5. Add a "focus search" button in a parent that focuses an input inside a child component using a ref passed as a prop.

## Quick revision {#quick-revision}

- One-way data flow: data down (props), events up (callbacks). Siblings go through the common parent.
- Parent → child: props carry data, configuration and UI (`children`, slot props). New values arrive on each parent render; do not copy props into state to "track" them. Reset a child with `key`.
- Child → parent: parent passes `onX` function; child calls it with meaningful data. Name props `onX`, handlers `handleX`. Guard optional callbacks with `onX?.()`.
- Pass, do not call: `onClick={fn}` or `onClick={() => fn(id)}`, never `onClick={fn(id)}`.
- Children can own drafts and report only results (`onSubmit(values)`).
- Inline callbacks are new each render; matters only for `memo` children (`useCallback`). Setters are stable.
- Siblings: lift state to the common parent; store ids, derive records.
- Long distance: Context, store, URL, query cache — always one owner. Avoid event buses.
- Imperative actions (focus, scroll): refs; prefer data props when possible.

## Key takeaways {#key-takeaways}

- React has three directions of communication, built from two mechanisms: props down and callbacks up.
- Every shared value has one owner; others read it through props or call the owner's callbacks to change it.
- Siblings never talk directly — they share state owned by their common parent.
- Good callback props report intent with meaningful data and leave decisions to the parent.
- Context, stores and refs extend the model for distance and imperative actions, not replace it.
