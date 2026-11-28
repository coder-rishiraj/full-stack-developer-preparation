---
summary: Every piece of state has to live in some component, and that choice decides who can read it, who can change it and how much of the page re-renders when it changes. You will learn to keep state close to where it is used, lift it to a common parent when components must share it, keep one source of truth per fact, and recognise when passing props through many layers has become a problem.
difficulty: intermediate
minutes: 55
objectives:
  - Decide which component should own a piece of state by finding everyone who reads and writes it
  - Lift state up to the closest common parent and turn the children into controlled components
  - Explain how colocating state reduces the work done on each re-render
  - Identify duplicated sources of truth and consolidate them
  - Recognise prop drilling and choose between composition, Context and a store to fix it
---

## Introduction

React gives you `useState` but does not tell you *where* to call it. In a page with a search box, a result list and a result count, the search text could live in the box, in the list, in the page, or in a global store. All of these compile. Only some of them work well.

**State placement** is that decision: choosing which component owns each piece of state. It matters because a component's position in the tree decides three things:

- **Who can read it.** Data flows down through props ([[b4-props]]), so only the owner and its descendants can see a piece of state.
- **Who can change it.** Only the owner can call the setter; others must be handed a callback.
- **What re-renders.** When state changes, the owner and its whole subtree render again ([[b4-rendering-lifecycle]]). State placed high in the tree re-renders a lot of components.

Put state too low and two components that should agree cannot see each other's data. Put it too high and every keystroke re-renders the whole page, and the state is hard to find. The guiding rule is to **place state as low as possible, but high enough that every component that needs it is underneath**. This lesson unpacks that rule into its five parts: lifting state up, sharing it, colocating it, keeping a single source of truth, and handling prop drilling.

## Before you start

- **Props, including callback props** — see [[b4-props]].
- **State and setters** — see [[b4-state]].
- **Derived values** — computing instead of storing. See [[b4-derived-state]].
- **The component tree** — parents, children and siblings. See [[b4-component-model]].

## The intuition

Think about where a household keeps things. Your toothbrush is in your bathroom; nobody else needs it. The family calendar is on the kitchen wall, the one place everyone passes. Keeping the calendar in one bedroom would force everyone to walk there; keeping your toothbrush on the kitchen wall would be strange and crowded.

State works the same way. A dropdown's "is open" flag is a toothbrush: one component uses it, so it lives there. The current user is the family calendar: many parts of the app read it, so it lives somewhere they all can reach. Asking "who uses this?" tells you where it goes.

## A procedure for placing state

For each piece of state:

1. **List every component that reads it** (renders something based on it).
2. **List every component that changes it** (calls a setter for it).
3. **Find their closest common parent** in the tree — the lowest component that has all of them underneath.
4. **Put the state there**, or in a new component created just above them if no good parent exists.
5. **Pass it down** as props, and pass callbacks to the components that change it.

If the common parent is far up and many intermediate components only forward the props, consider the alternatives in the prop-drilling section.

## Lifting State Up {#b4-lifting-state}

**Lifting state up** means moving state out of a child component into its parent, so that the parent can share it with other children or coordinate them. The child stops owning the value and instead receives it as a prop, plus a callback prop to request changes.

The classic case is an accordion where only one panel may be open at a time. Start with each panel owning its own state:

```jsx title="IndependentPanels.jsx"
function Panel({ title, children }) {
  const [isOpen, setIsOpen] = useState(false);
  return (
    <section>
      <h3>{title}</h3>
      {isOpen ? <p>{children}</p> : <button onClick={() => setIsOpen(true)}>Show</button>}
    </section>
  );
}

function App() {
  return (
    <>
      <Panel title="About">A learning platform for engineers.</Panel>
      <Panel title="Pricing">Free while in beta.</Panel>
    </>
  );
}
```

Both panels can be open at once, because each has its own `isOpen` and neither knows about the other. The requirement "only one open" is a fact about *both* panels, so neither panel can enforce it. It belongs in their common parent.

Lifting takes three steps:

1. **Remove the state from the child** and replace it with props: `isOpen` and `onShow`.
2. **Add state to the parent** that represents the shared fact. Here that is not two booleans but one value: which panel is active.
3. **Pass the state and callbacks down.**

```jsx title="Accordion.jsx"
function Panel({ title, children, isOpen, onShow }) {
  return (
    <section>
      <h3>{title}</h3>
      {isOpen ? <p>{children}</p> : <button onClick={onShow}>Show</button>}
    </section>
  );
}

function App() {
  const [activeIndex, setActiveIndex] = useState(0);
  return (
    <>
      <Panel title="About" isOpen={activeIndex === 0} onShow={() => setActiveIndex(0)}>
        A learning platform for engineers.
      </Panel>
      <Panel title="Pricing" isOpen={activeIndex === 1} onShow={() => setActiveIndex(1)}>
        Free while in beta.
      </Panel>
    </>
  );
}
```

Clicking "Show" on Pricing calls `onShow`, which is `App`'s function; `App` sets `activeIndex` to `1` and re-renders; both panels receive new `isOpen` props, and About closes automatically. Notice that lifting also improved the state's shape: one `activeIndex` makes "two panels open" impossible to represent, whereas two lifted booleans would not ([[b4-avoid-redundant-state]]).

### Controlled and uncontrolled components

After lifting, `Panel` is a **controlled component**: its important information is driven by props, and the parent decides its behaviour. Before, it was **uncontrolled**: it decided for itself, and the parent could not influence it. The same terms are used for form inputs — `<input value={text} onChange={…}>` is controlled by React state, while `<input defaultValue="…">` keeps its own value in the DOM ([[b4-controlled]], [[b4-uncontrolled]]).

Controlled components are flexible because the parent can coordinate them; uncontrolled ones are simpler to use because the parent need not manage anything. Libraries often support both: a component accepts `value` and `onChange` if the caller wants control, and otherwise keeps internal state seeded from `defaultValue`.

## Sharing State Between Components {#b4-sharing-state}

**Sharing state between components** means letting two or more components read and update the same piece of data so they always agree. In React, there is no mechanism for two components to "point at" the same `useState`. Sharing always means: **one component owns the state, and the others receive it** — as props, through Context, or from an external store.

Consider a search page where an input and a result list must use the same query:

```jsx title="SharedQuery.jsx"
const BOOKS = ['Clean Code', 'Refactoring', 'The Pragmatic Programmer', 'Code Complete'];

function SearchBox({ query, onQueryChange }) {
  return <input value={query} onChange={(e) => onQueryChange(e.target.value)} />;
}

function Results({ query }) {
  const matches = BOOKS.filter((b) => b.toLowerCase().includes(query.toLowerCase()));
  return <ul>{matches.map((b) => <li key={b}>{b}</li>)}</ul>;
}

function ResultCount({ query }) {
  const n = BOOKS.filter((b) => b.toLowerCase().includes(query.toLowerCase())).length;
  return <p>{n} result(s)</p>;
}

function App() {
  const [query, setQuery] = useState('');
  return (
    <>
      <SearchBox query={query} onQueryChange={setQuery} />
      <ResultCount query={query} />
      <Results query={query} />
    </>
  );
}
```

Typing "code" shows "2 result(s)" and lists *Clean Code* and *Code Complete*. Three components share `query`: one writes, two read. `App` is their closest common parent, so `App` owns it. The readers each compute what they need from it rather than storing their own copy — `ResultCount` does not keep a `count` state — so they cannot disagree.

How do you share across longer distances? The options, in rough order of preference:

| Situation | Mechanism |
|---|---|
| Siblings or near relatives | Lift to the common parent, pass props |
| Many components at different depths read it, it changes rarely (theme, locale, current user) | Context ([[b4-context-api]]) |
| Large app-wide client state changed from many places | A store such as Redux or Zustand ([[b4-global-state]]) |
| Data from a server | A query cache such as TanStack Query ([[b4-server-vs-client-state]]) |
| Must survive reloads or be shareable as a link | The URL ([[b4-use-search-params]]) |

Each step down the table makes sharing easier across distance and makes the data flow less visible, so start at the top and move down only when the problem demands it. [[b4-sibling-communication]] covers the sibling case from the communication point of view.

## State Colocation {#b4-state-colocation}

**State colocation** means keeping state in the component that uses it — or as close to it as possible — instead of in an ancestor. It is the "as low as possible" half of the placement rule, and it is the default you should start from.

Colocation has three benefits.

**Readability.** When the state is next to the JSX that uses it, you can understand the component without reading its ancestors. A modal's `isOpen` declared in the page component three files away is hard to follow.

**Fewer re-renders.** State changes re-render the owner and everything beneath it. High state means large re-renders. This program compares the two placements of a search input next to an expensive chart:

```jsx title="Colocation.jsx"
function ExpensiveChart() {
  console.log('ExpensiveChart rendered');
  return <div>chart</div>;
}

// State high: typing re-renders the whole page, chart included
function PageHigh() {
  const [text, setText] = useState('');
  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <ExpensiveChart />
    </>
  );
}

// State colocated: only SearchBox re-renders when typing
function SearchBox() {
  const [text, setText] = useState('');
  return <input value={text} onChange={(e) => setText(e.target.value)} />;
}

function PageLow() {
  return (
    <>
      <SearchBox />
      <ExpensiveChart />
    </>
  );
}

function App() {
  return (
    <>
      <PageHigh />
      <PageLow />
    </>
  );
}
```

```output
ExpensiveChart rendered
ExpensiveChart rendered
```

Those lines come from the first render, one per page. Type a character into the first input and a third `ExpensiveChart rendered` appears; type into the second and nothing is logged. Moving the state down into `SearchBox` stopped the chart from re-rendering — without `memo`, `useMemo` or any other optimisation. This is often the cheapest performance fix available, and it is worth trying before memoisation ([[b4-unnecessary-renders]]).

**Easier change.** Colocated state can be deleted together with the component that uses it. State left in an ancestor after its consumer is removed tends to linger unnoticed.

### Moving state down by splitting components

Sometimes state seems to need a high position only because one component does two jobs. If a page holds `hoveredId` just to highlight one card, the state really belongs to each card. If a component holds a form draft and also renders a heavy sidebar, splitting the form into its own component moves the draft down with it. Look for the smallest subtree that contains all users of the state, and if no component wraps exactly that subtree, create one.

A related technique keeps state high while still protecting expensive children: pass them as `children`. When a stateful wrapper renders `{children}`, those elements were created by *its* parent, so the wrapper's state changes do not re-create them and React skips rendering them ([[b4-composition]]).

### When colocation is wrong

Colocation is a default, not an absolute. If the state must be shared, it has to move up. If it must survive the component being unmounted — a tab's scroll position or a half-written draft when the user switches tabs — it has to live above the part that unmounts, or outside React. The skill is to lift *when a need appears*, not in advance "in case".

## Single Source of Truth {#b4-single-source-truth}

**Single source of truth** means that each fact in your application is stored in exactly one place, and everything else that needs it reads it from there or computes from it. In React, that place is one piece of state in one component (or one store, or the URL, or the server). There is never a second copy that also claims to be authoritative.

Violations look innocent. Two siblings each keep `const [query, setQuery] = useState('')` and try to keep them in sync with effects. A filter lives in both the URL and a `useState`. A list item's title is stored both in the list and in a `selectedItem` object. Each case has two places that can disagree, and eventually some update path changes one and not the other.

The fixes all follow one pattern: **pick an owner and make everyone else a reader.**

- Two components with the same state: lift it to their common parent ([[b4-lifting-state]]).
- A value computable from others: compute it ([[b4-computed-state]]).
- A copy of an object: store its id and look it up ([[b4-avoid-redundant-state]]).
- URL and state duplicating each other: read from the URL; update by navigating.

Single source of truth does not mean "one global store for everything". A dropdown's `isOpen` has a single source of truth inside the dropdown. The principle is about each *fact* having one home, and that home can be as local as the fact allows. It also does not forbid holding a deliberate snapshot: an edit form's draft is a different fact ("what the user has typed so far") from the saved record, so it is fine for both to exist as long as each has a clear owner and the code says which is which.

> [!TIP] The debugging payoff
> When a value is wrong on screen, a single source of truth means you have one place to set a breakpoint and one setter to search for. With two sources, you first have to find out which one the screen is reading.

## Prop Drilling {#b4-prop-drilling}

**Prop drilling** is passing a prop through several layers of components that do not use it themselves, only so that it can reach a component deep below that does. It is a side effect of lifting state: the owner is high, the consumer is low, and every component in between has to forward the value.

```jsx title="Drilling.jsx"
function App() {
  const [user, setUser] = useState({ name: 'Ada' });
  return <Layout user={user} />;
}

function Layout({ user }) {
  // Layout never uses user; it only forwards it
  return <Header user={user} />;
}

function Header({ user }) {
  return <nav><UserMenu user={user} /></nav>;
}

function UserMenu({ user }) {
  return <span>Signed in as {user.name}</span>;
}
```

Prop drilling is not a bug, and for two or three levels it is the right choice: the data flow is explicit and easy to trace. It becomes a problem when:

- Many intermediate components gain props they do not use, making their interfaces noisy.
- Renaming or adding a field means editing every file on the path.
- Intermediate components re-render for data they ignore.

There are three standard remedies, and the first is often overlooked.

**1. Composition: pass the component instead of the data.** If `App` builds the `UserMenu` itself and passes it down as a slot, intermediate components never see `user`:

```jsx title="CompositionFix.jsx"
function App() {
  const [user] = useState({ name: 'Ada' });
  return <Layout header={<Header menu={<UserMenu user={user} />} />} />;
}

function Layout({ header }) {
  return <div>{header}</div>;
}

function Header({ menu }) {
  return <nav>{menu}</nav>;
}

function UserMenu({ user }) {
  return <span>Signed in as {user.name}</span>;
}
```

`Layout` and `Header` now accept generic slots and know nothing about users. This fits when the intermediate components are layout wrappers ([[b4-components-as-props]], [[b4-children-prop]]).

**2. Context: let deep components read directly.** For values that many components at different depths need and that change rarely — theme, locale, the signed-in user — a Context provider near the top makes the value readable anywhere below with `useContext`, no forwarding required ([[b4-context-api]]). The trade-offs: data flow is less visible, components become tied to the context, and every consumer re-renders when the context value changes ([[b4-context-rerenders]]).

**3. An external store.** For large, frequently updated, app-wide client state, a store such as Redux or Zustand lets components subscribe to exactly the slice they need ([[b4-context-redux-zustand]]).

Reach for them in that order. Context is not a replacement for props in general; a component that reads everything from context is harder to reuse and test than one that takes props.

## Worked example: a filterable product page

This example applies every placement decision on one page: a category filter, a search box, a product list and a cart count.

```jsx title="ProductPage.jsx"
const PRODUCTS = [
  { id: 1, name: 'Keyboard', category: 'input' },
  { id: 2, name: 'Mouse', category: 'input' },
  { id: 3, name: 'Monitor', category: 'display' },
];

function Filters({ category, onCategoryChange, query, onQueryChange }) {
  return (
    <div>
      <select value={category} onChange={(e) => onCategoryChange(e.target.value)}>
        <option value="all">All</option>
        <option value="input">Input</option>
        <option value="display">Display</option>
      </select>
      <input value={query} onChange={(e) => onQueryChange(e.target.value)} placeholder="Search" />
    </div>
  );
}

function ProductRow({ product, onAdd }) {
  const [hovered, setHovered] = useState(false); // colocated: nobody else cares
  return (
    <li onMouseEnter={() => setHovered(true)} onMouseLeave={() => setHovered(false)}>
      {product.name} {hovered && <button onClick={() => onAdd(product.id)}>Add</button>}
    </li>
  );
}

function App() {
  const [category, setCategory] = useState('all');   // shared: Filters + list
  const [query, setQuery] = useState('');            // shared: Filters + list
  const [cartIds, setCartIds] = useState([]);        // shared: rows + header

  const visible = PRODUCTS.filter(                   // derived, not stored
    (p) =>
      (category === 'all' || p.category === category) &&
      p.name.toLowerCase().includes(query.toLowerCase()),
  );

  return (
    <>
      <header>Cart: {cartIds.length}</header>
      <Filters
        category={category}
        onCategoryChange={setCategory}
        query={query}
        onQueryChange={setQuery}
      />
      <ul>
        {visible.map((p) => (
          <ProductRow key={p.id} product={p} onAdd={(id) => setCartIds((ids) => [...ids, id])} />
        ))}
      </ul>
    </>
  );
}
```

Walk through each decision. `category` and `query` are written by `Filters` and read by the list, so they live in `App`, their closest common parent. `cartIds` is written by rows and read by the header, so it also lives in `App`. The visible list is computed, so it is not state. `hovered` is used by one row only, so each row keeps its own. In a larger app, `category` and `query` would likely move to the URL so the filtered page can be shared, and the cart would move to a store or Context because many pages read it.

## In real systems

- **Feature folders** keep a feature's state at the feature's root component rather than the app root.
- **Design-system components** support controlled and uncontrolled modes (`value`/`onChange` or `defaultValue`) so callers can choose where state lives.
- **Performance work** frequently starts by moving state down before adding `memo`.
- **Server data** is placed by query key in a cache shared across the app, not in whichever ancestor first fetched it.

## Trade-offs and alternatives

Low state is fast and local but must be moved when a new consumer appears elsewhere — a normal refactor. High state is easy to share but re-renders more and is harder to find. Context and stores remove drilling but hide data flow and add coupling. The practical approach is to start colocated, lift as soon as sharing is needed, and promote to Context, a store or the URL when distance, frequency or persistence calls for it.

## Common mistakes

- **Lifting everything to the app root "just in case".** Causes broad re-renders and hides ownership.
- **Two components with their own copies of shared state, synced by effects.** Lift to one owner instead.
- **Lifting two booleans instead of one shared value.** Re-think the shape when lifting; "which one is open" is one value.
- **Reaching for Context at the first sign of drilling.** Two or three levels of props are fine; try composition first.
- **Keeping state in a component that unmounts when it must survive.** Move it above the conditional render.

## Interview perspective

**"How do you decide where to put state?"** Describe the procedure: find all readers and writers, place it at their closest common parent, colocate by default. Mention that state placement controls re-render scope.

**"What is lifting state up?"** Moving state to the common parent and making children controlled through props and callbacks. Use the accordion as an example.

**"What is prop drilling and how do you avoid it?"** Forwarding props through components that do not use them. Remedies: composition first, Context for widely read low-frequency data, stores for large app state. A strong signal is saying that drilling a few levels is fine.

**"How would you reduce re-renders without a global store?"** Move state down, split components so the state sits in a smaller subtree, pass expensive parts as `children`, and only then `memo`.

```quiz
Q: A `Header` shows the number of unread messages, and a `MessageList` (a sibling inside `Layout`) marks messages as read. Where should the unread messages state live?
- [ ] In `Header`, because it displays the count
- [ ] In `MessageList`, because it changes the data
- [x] In `Layout`, their closest common parent, passed down as props and a callback
- [ ] In a global store, because two components use it
> State goes to the closest common parent of everyone who reads or writes it. A global store would work but is unnecessary for two siblings and hides the data flow.
```

```quiz
Q: A page holds search-input state, and typing makes a heavy chart beside the input re-render. What is the simplest fix that does not need memoisation?
- [ ] Move the chart into Context
- [x] Move the input and its state into a small component of their own
- [ ] Debounce the setter
- [ ] Convert the chart to a class component
> State changes re-render the owner's subtree. Colocating the state in a `SearchBox` component means typing re-renders only that box, and the chart is no longer in the subtree that renders.
```

```quiz
Q: Which situation is the best fit for Context rather than props?
- [ ] Passing an `onClick` from a parent to its direct child
- [ ] Sharing a search query between two sibling components
- [x] Making the current theme available to dozens of components at many depths
- [ ] Holding the text of one input field
> Context suits values read widely across depths that change rarely. Direct children and siblings are served well by props; a single input's text should be colocated.
```

## Practice

1. Build the accordion, then change the requirement to "any number open". Where does the state go now, and what shape does it take?
2. Take a page with a modal whose `isOpen` lives at the app root. Move it to the lowest correct place.
3. Write a component tree where a `user` prop is drilled four levels. Remove the drilling once with composition and once with Context, and compare what each intermediate component looks like.
4. Find two sibling components that each hold a copy of the same value and sync it with `useEffect`. Rewrite with one owner.
5. Add `console.log` to the children of a stateful page, then use colocation to cut the number of renders when typing.

## Quick revision {#quick-revision}

- Placement decides who can read, who can change, and what re-renders.
- Rule: as low as possible, as high as necessary — the closest common parent of all readers and writers.
- Lifting state up: remove state from children, own it in the parent, pass value + callback down; children become controlled.
- Lift the *fact*, and re-shape it (one `activeIndex`, not two booleans).
- Sharing = one owner, many readers. Siblings → common parent; wide/rare → Context; large app state → store; server data → query cache; shareable → URL.
- Colocation: keep state where it is used; improves readability and limits re-renders (state change renders owner's subtree). Split components to move state down; pass heavy parts as `children`.
- Single source of truth: each fact stored once; others read or compute. Fixes: lift, compute, store ids, read URL.
- Prop drilling: forwarding through components that do not use the prop. Fine for a few levels. Fixes in order: composition, Context, store.

## Key takeaways {#key-takeaways}

- Ask "who reads it, who writes it?" and place state at their closest common parent.
- Start colocated; lift when sharing becomes necessary, not before.
- Sharing in React always means one owner passing data to readers — never two synchronised copies.
- Moving state down is often the cheapest way to cut re-renders.
- Prop drilling is acceptable at small depth; prefer composition before Context or a store.
