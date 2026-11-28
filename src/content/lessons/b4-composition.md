---
summary: Composition is how React reuses UI - by putting components inside other components rather than extending them. You will learn the `children` prop, named slots, passing components and render functions as props, how composition reduces prop drilling, and how it compares with inheritance, higher-order components and custom hooks.
difficulty: intermediate
minutes: 45
objectives:
  - Build container components that render arbitrary content through the `children` prop
  - Design components with several named slots and decide between passing elements, components and render functions
  - Use composition to avoid prop drilling and to keep state changes from re-rendering static content
  - Compare composition with inheritance, higher-order components, render props and custom hooks, and choose appropriately
  - Recognise the compound component pattern and explain how it shares state through context
---

## Introduction

Every app has many boxes that differ only in what is inside them: a card with a border and shadow, a modal with a backdrop and close button, a page layout with a header and sidebar. You could write a `ProductCard`, a `UserCard` and an `OrderCard`, each copying the border styles. Or you could add props until one `Card` handles every case: `showAvatar`, `showPrice`, `footerType`, `titleIcon`. The first approach duplicates code; the second produces a component with thirty props that nobody fully understands.

React's answer is **composition**: a component provides the *frame* and lets the caller pass the *contents* in as JSX. `Card` draws the border; whatever goes inside is up to whoever uses it. The tool for this is ordinary props — most often the special `children` prop, sometimes several named props holding JSX, components or functions.

The React documentation has recommended composition over inheritance since its early days, and in practice inheritance between components is almost never used. This lesson shows why, and how far composition goes.

## Before you start

- **Props** and one-way data flow. See [[b4-component-model]] and [[b4-props]].
- **Elements vs components vs nodes** — the difference between passing `<Star />` and `Star`. See [[b4-react-values]].
- **JSX children** and how they become `props.children`. See [[b4-jsx-children]].

## The intuition

Think of a picture frame shop. The shop does not sell a "frame with a cat photo" and a "frame with a landscape"; it sells frames, and you put your own picture in. Some frames have several openings — a large one in the middle and two small ones beside it — and you decide what goes in each. Composition in React is the same: `children` is the main opening, and named slot props are the extra openings.

## The children prop {#b4-children-prop}

**`children`** is the prop React fills with whatever you write between a component's opening and closing tags. A component that renders `{children}` somewhere in its output becomes a container that can wrap any content.

### A first container

```jsx title="Card.jsx"
function Card({ title, children }) {
  return (
    <section className="card">
      <h2>{title}</h2>
      {children ?? <p>Nothing here yet.</p>}
    </section>
  );
}

export default function App() {
  return (
    <>
      <Card title="Profile">
        <p>Ada Lovelace</p>
        <p>Mathematician</p>
      </Card>
      <Card title="Orders" />
    </>
  );
}
```

The first `Card` receives two paragraphs as `children`; the second receives none, so `children` is `undefined` and the fallback shows. `Card` neither knows nor cares what the content is. Rendered, the first card is:

```html
<section class="card"><h2>Profile</h2><p>Ada Lovelace</p><p>Mathematician</p></section>
```

### What `children` can be

`children` is a normal prop holding a React node ([[b4-react-node]]), and its shape depends on what the caller wrote:

| Caller writes | `props.children` is |
|---|---|
| `<Card />` | `undefined` |
| `<Card>text</Card>` | the string `"text"` |
| `<Card><b /></Card>` | one element (an object, not an array) |
| `<Card><b /><i /></Card>` | an array of two elements |
| `<Card>{items.map(…)}</Card>` | an array (from `map`) |
| `<Card>{(x) => …}</Card>` | a function — only useful if `Card` calls it |

The important consequence: **do not assume `children` is an array**. `children.map(...)` crashes when there is a single child. For the rare case where a component must inspect or count children, React provides `Children` utilities — `Children.map`, `Children.count`, `Children.toArray` — which handle all the shapes. They count `null` and booleans as slots: `Children.count` of `[1, null, [2, 3], false, 'x']` is 6, while `Children.toArray` drops the empty ones. The React docs list `Children` and `cloneElement` under legacy APIs, because inspecting children makes components fragile: a caller who wraps a child in a Fragment or another component changes what you see. Prefer passing data as props.

Type `children` as `ReactNode` in TypeScript, which accepts every form above except a function. `PropsWithChildren<P>` is a helper that adds `children?: ReactNode` to your props type.

### Content the container does not render

A container can choose not to render its children, or to render them conditionally:

```jsx
function Collapsible({ title, children }) {
  const [open, setOpen] = useState(false);
  return (
    <div>
      <button onClick={() => setOpen(!open)}>{title}</button>
      {open && children}
    </div>
  );
}
```

The children elements are created by the parent on every render whether shown or not — but creating an element only allocates a small object ([[b4-react-element]]). The child components are not called, and their state does not exist, until `open` is true; closing the panel unmounts them and discards their state.

### Children and re-rendering

Composition has a performance benefit that is easy to miss. When a component's state changes, React re-renders that component and the elements *it creates*. Elements it received through `children` were created by its parent, and if the parent has not re-rendered, those elements are the same objects as last time, so React skips re-rendering them.

```jsx title="ScrollTracker.jsx"
function ScrollTracker({ children }) {
  const [y, setY] = useState(0);
  return (
    <div style={{ height: 150, overflow: 'auto' }} onScroll={(e) => setY(e.currentTarget.scrollTop)}>
      <p>Scrolled: {Math.round(y)}px</p>
      {children}
    </div>
  );
}

function ExpensiveList() {
  console.log('ExpensiveList rendered');
  return <ul>{Array.from({ length: 50 }, (_, i) => <li key={i}>Row {i}</li>)}</ul>;
}

export default function App() {
  return (
    <ScrollTracker>
      <ExpensiveList />
    </ScrollTracker>
  );
}
```

Scrolling updates `ScrollTracker`'s state many times a second, yet `ExpensiveList rendered` is logged only on the first render (twice in development Strict Mode). Had `ScrollTracker` rendered `<ExpensiveList />` itself, every scroll event would re-render the list. Moving state *down* into a wrapper and passing the expensive part *in* as children is often a better fix than reaching for `memo` ([[b4-parent-child-rendering]]).

## Passing components as props {#b4-components-as-props}

**Passing components as props** means giving a component UI to render through props other than `children` — either as ready-made elements (`header={<h1>Shop</h1>}`), as component types (`icon={StarIcon}`), or as functions that return elements (`renderItem={(item) => …}`). It extends the single `children` slot into as many named slots as a component needs, and lets the receiver control *how* the passed UI is rendered.

### Named slots: passing elements

When a layout has several regions, give each one a prop. JSX is a value like any other, so it can be passed through any prop:

```jsx title="Layout.jsx"
function Layout({ header, sidebar, children }) {
  return (
    <div className="layout">
      <header>{header}</header>
      <aside>{sidebar}</aside>
      <main>{children}</main>
    </div>
  );
}

export default function App() {
  return (
    <Layout header={<h1>Shop</h1>} sidebar={<nav>Categories</nav>}>
      <p>Product grid goes here.</p>
    </Layout>
  );
}
```

The rendered HTML is `<div class="layout"><header><h1>Shop</h1></header><aside><nav>Categories</nav></aside><main><p>Product grid goes here.</p></main></div>`. Each slot is typed `ReactNode`. This is the most common form: the caller builds the element with whatever props it wants, and the layout only places it.

### Passing a component type

Sometimes the receiver needs to render the passed UI *with its own props*: a button that decides the icon size, a list that renders each item with a component the caller chooses. Then pass the component itself, not an element:

```jsx title="IconButton.jsx"
function StarIcon({ size }) {
  return <svg width={size} height={size} viewBox="0 0 10 10"><circle cx="5" cy="5" r="4" /></svg>;
}

function IconButton({ icon: Icon, label, compact }) {
  return (
    <button>
      <Icon size={compact ? 12 : 20} />
      {!compact && label}
    </button>
  );
}

export default function App() {
  return (
    <>
      <IconButton icon={StarIcon} label="Favourite" />
      <IconButton icon={StarIcon} label="Favourite" compact />
    </>
  );
}
```

Destructuring `icon: Icon` renames the prop to a capitalised variable, because JSX treats `<icon />` as an HTML tag. The type is `ComponentType<{ size: number }>`, which documents exactly which props the receiver will pass. A closely related idiom is the **`as` prop**, used by many design systems to choose which element a component renders: `<Text as="label">` renders a `<label>` with the component's styling.

### Passing a render function

The third form passes a **function that returns JSX**, which the receiver calls with data it owns. This is the **render prop** pattern ([[b4-render-props]]):

```jsx title="List.jsx"
function List({ items, renderItem, emptyText = 'No items' }) {
  if (items.length === 0) return <p>{emptyText}</p>;
  return <ul>{items.map((item, i) => <li key={item.id}>{renderItem(item, i)}</li>)}</ul>;
}

export default function App() {
  const users = [{ id: 1, name: 'Ada' }, { id: 2, name: 'Grace' }];
  return <List items={users} renderItem={(u, i) => <>{i + 1}. <b>{u.name}</b></>} />;
}
```

`List` owns the iteration, the keys and the empty state; the caller decides what each row looks like, using data (`item`, `i`) only `List` has at that moment. Before hooks, render props were also the main way to share stateful logic (`<Mouse render={(pos) => …} />`). Custom hooks now do that job better, but render functions remain the right tool when the receiver must supply data *to the markup*, as with list items, table cells or virtualised rows.

### Choosing between the three

| You pass | Receiver does | Use when |
|---|---|---|
| Element / node (`header={<h1/>}`) | Places it | The caller has everything needed to build it |
| Component (`icon={StarIcon}`) | Renders it with its own props | The receiver decides some props (size, state) |
| Render function (`renderItem={(x) => …}`) | Calls it with data | The markup needs data only the receiver has |

Two warnings apply to all three. First, **do not define components inline in render**: `icon={() => <StarIcon size={12} />}` used as `<Icon />` creates a new component type every render, so React unmounts and remounts it each time, losing state and DOM. Define components at module level; inline *render functions* called as `renderItem(x)` are fine, because they are called, not rendered as a type. Second, slots are not free-for-all: if a slot is meant to contain a particular kind of thing (only `<Tab>`s), say so in its type and documentation.

## Composition instead of prop drilling

**Prop drilling** is passing a prop through layers of components that do not use it, just to reach one that does ([[b4-prop-drilling]]). Composition often removes it without any context:

```jsx
// Drilling: Page and Sidebar only forward `user`
function Page({ user }) { return <Sidebar user={user} />; }
function Sidebar({ user }) { return <nav><Avatar user={user} /></nav>; }

// Composition: the top component builds the deep element and passes it down as a slot
function Page({ sidebar }) { return <div className="page">{sidebar}</div>; }
function Sidebar({ children }) { return <nav>{children}</nav>; }

function App({ user }) {
  return <Page sidebar={<Sidebar><Avatar user={user} /></Sidebar>} />;
}
```

In the second version `Page` and `Sidebar` no longer know `user` exists. Only `App`, which owns the data, and `Avatar`, which uses it, mention it. Try this before reaching for context ([[b4-context-vs-props]]); context is the right tool when many distant components need the same value, such as a theme or the signed-in user.

## Composition vs inheritance and other reuse patterns

In class-based UI toolkits, reuse usually comes from **inheritance**: `class PrimaryButton extends Button` overrides a method. React deliberately does not use this. Components receive everything through props, so a "specialised" component is just one that renders a general one with some props fixed:

```jsx
function Button({ variant = 'default', ...rest }) {
  return <button className={`btn btn-${variant}`} {...rest} />;
}

function DangerButton(props) {
  return <Button variant="danger" {...props} />;
}
```

`DangerButton` is a specialisation without inheritance. Inheritance would tie the child to the parent's internal methods, break when the parent's render changes, and could not mix behaviours from two parents; composition has none of those problems.

React has used several reuse patterns over the years. Each solves a different part of the problem:

| Pattern | Shares | Status |
|---|---|---|
| `children` and slots | Structure: where content goes | Primary tool |
| Render props | Data from receiver to markup | Still useful for row/item rendering |
| Higher-order components ([[b4-higher-order-components]]) | Behaviour, by wrapping a component: `withAuth(Page)` | Legacy; still seen in libraries |
| Custom hooks ([[b4-custom-hooks]]) | Stateful logic, without changing the tree | Primary tool for logic |
| Compound components ([[b4-compound-components]]) | A set of components sharing implicit state | For flexible widget APIs |

A useful summary: **hooks share logic, composition shares structure.** A `useFetch` hook gives any component data loading; a `Card` gives any content a frame.

### Compound components in brief

Some widgets have parts that must cooperate — tabs and their panels, a select and its options. Passing everything through one component's props (`tabs={[{ label, content }]}`) limits what callers can put inside. The **compound component** pattern instead exposes several components that are used together and share state through context:

```jsx
<Tabs defaultValue="a">
  <Tabs.List>
    <Tabs.Tab value="a">Account</Tabs.Tab>
    <Tabs.Tab value="b">Billing</Tabs.Tab>
  </Tabs.List>
  <Tabs.Panel value="a">…</Tabs.Panel>
  <Tabs.Panel value="b">…</Tabs.Panel>
</Tabs>
```

`Tabs` holds the selected value in state and provides it through context; each `Tab` and `Panel` reads it. The caller controls the layout and can put anything between the parts. Libraries such as Radix UI and Headless UI are built this way. [[b4-compound-components]] covers the implementation.

## Common mistakes

- **Configuration props instead of slots.** `showHeader`, `headerIcon`, `headerAction`… Replace them with a `header` slot that accepts any node.
- **`children.map` without `Children`**, crashing on a single child. Usually the fix is not to inspect children at all.
- **Defining a component inside another and passing it as a prop** — a new type each render; state is lost every time.
- **Passing `<Icon />` where the receiver renders `<Icon size />`**, giving "Element type is invalid". Pass the component.
- **Reaching for context or a global store** to avoid two layers of props, when passing the deep element as a slot would do.
- **Trying to extend a component class** to customise it. Wrap and pass props instead.

## Interview perspective

**"Composition vs inheritance in React?"** React favours composition: containers take `children` or slot props, and specialisation is a component rendering a more general one with fixed props. Inheritance couples components to internal implementation and does not combine.

**"How do you share logic between components?"** Custom hooks for stateful logic; composition for structure. Mention HOCs and render props as older approaches and why hooks replaced them: no wrapper layers, clear data sources. Trap: recommending HOCs as the first choice.

**"How can composition reduce re-renders?"** Elements passed as `children` are created by the parent, so a state change inside the wrapper does not re-render them.

**Follow-up: "When context instead of composition?"** When many components at different depths need the same value; otherwise slots keep data flow explicit.

```quiz
Q: `ScrollTracker` holds scroll position in state and renders `{children}`. Its parent renders `<ScrollTracker><ExpensiveList /></ScrollTracker>` and has no state. What re-renders when the user scrolls?
- [ ] Both `ScrollTracker` and `ExpensiveList`, every time
- [x] Only `ScrollTracker`; `ExpensiveList`'s element was created by the parent, which did not re-render, so React reuses it
- [ ] Nothing, because scroll events do not trigger renders
- [ ] Only `ExpensiveList`
> A state change re-renders the component that owns the state and the elements it creates during that render. The `children` element is the same object from the parent's last render, so React skips it. This is why moving state into a wrapper and passing content in as children is a cheap optimisation.
```

```quiz
Q: A `DataTable` needs callers to decide how each cell looks, but only the table knows the row data at the moment of rendering. Which prop design fits best?
- [ ] A `cell` prop holding a single element, such as `cell={<Cell />}`
- [x] A render function such as `renderCell={(row, column) => …}` that the table calls for each cell
- [ ] Inheriting from `DataTable` and overriding a `renderCell` method
- [ ] A boolean prop per possible cell style
> The markup depends on data the receiver owns, so the caller must provide a function the receiver can call with that data. A single pre-built element cannot see each row, and React components do not use inheritance.
```

## Practice

1. Build a `Modal` with `title`, `footer` and `children` slots. Use it once for a confirmation dialog and once for a form, without adding any boolean props.
2. Refactor a three-level prop drilling example (`App` → `Page` → `Header` → `UserMenu` with `user`) so only `App` and `UserMenu` mention `user`.
3. Write a `Select` that takes `options` and `renderOption`. Then write a version where callers pass `<Select.Option>` children instead, and list the trade-offs.
4. Reproduce the `ScrollTracker` example, then move `ExpensiveList` inside `ScrollTracker` and count renders while scrolling.

## Quick revision {#quick-revision}

- Composition: containers provide the frame; callers pass the content. React prefers it to inheritance.
- `children` = whatever is between the tags; may be `undefined`, a string, one element, an array, or a function. Type it `ReactNode`.
- Do not assume an array; `Children.*` and `cloneElement` are legacy-ish — prefer props.
- Children not rendered by the container are not mounted; elements passed as children are not re-rendered when only the container's state changes.
- Named slots: `header={<h1/>}` (node, receiver places it).
- Component prop: `icon={StarIcon}`, render `<Icon size />` (receiver sets props). `as` prop chooses the element.
- Render prop: `renderItem={(item) => …}` (receiver provides data).
- Never define components inline and pass them as types — remounts every render.
- Slots remove prop drilling: build the deep element where the data lives.
- Hooks share logic; composition shares structure; HOCs are legacy; compound components share state via context.

## Key takeaways {#key-takeaways}

- Build general containers that accept content, instead of specialised components or ones with dozens of configuration props.
- `children` is just a prop, and it can hold any React node; design around that rather than inspecting it.
- Choose between passing an element, a component or a render function by asking who owns the props and data the passed UI needs.
- Composition keeps data flow explicit, can remove prop drilling, and can stop state changes from re-rendering static content.
- Use custom hooks for shared logic and composition for shared structure; inheritance has no place in React components.
