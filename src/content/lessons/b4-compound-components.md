---
summary: Compound components are a set of components that work together as one widget, such as `Tabs`, `Tabs.List`, `Tabs.Tab` and `Tabs.Panel`, sharing state through context so the caller controls structure and layout. You will learn why this API beats a single component with many props, how to build one with context, and how to make it accessible, controllable and safe to misuse.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the problem compound components solve compared with a single configurable component
  - Implement a compound component that shares state through context and fails clearly when misused
  - Compare the context approach with `Children.map` and `cloneElement`, and explain why the latter is fragile
  - Add accessibility wiring (roles, ids, keyboard support) to a compound widget
  - Support both controlled and uncontrolled use of a compound component
---

## Introduction

Think about how HTML does a dropdown:

```html title="select.html"
<select name="size">
  <option value="s">Small</option>
  <option value="m" selected>Medium</option>
</select>
```

`<select>` and `<option>` are separate elements, but they are useless apart. The `<select>` holds the state (which option is chosen), the `<option>`s describe the choices, and you, the author, decide which options exist and in what order. Nobody writes `<select options="Small,Medium" selected="1">`.

Now look at how a React tabs component often starts life:

```jsx title="tabs-props.jsx"
<Tabs
  tabs={[
    { id: 'profile', label: 'Profile', content: <Profile /> },
    { id: 'billing', label: 'Billing', content: <Billing />, badge: 3 },
  ]}
  defaultTab="profile"
/>
```

This works until requirements arrive. One screen needs an icon in a tab label; another needs a tab aligned to the right; a third wants the panels below a summary card, not directly under the tabs; a fourth needs a tooltip on one tab. Each request becomes another field (`icon`, `align`, `panelPlacement`, `tooltip`), and the component grows a configuration language that its authors must maintain and its users must learn.

**Compound components** take the HTML approach. The widget is split into parts that the caller assembles with ordinary JSX:

```jsx title="tabs-compound.jsx"
<Tabs defaultValue="profile">
  <Tabs.List>
    <Tabs.Tab value="profile">Profile</Tabs.Tab>
    <Tabs.Tab value="billing">Billing <Badge>3</Badge></Tabs.Tab>
  </Tabs.List>
  <Tabs.Panel value="profile"><Profile /></Tabs.Panel>
  <Tabs.Panel value="billing"><Billing /></Tabs.Panel>
</Tabs>
```

(These two fragments use components not defined here; a complete runnable version follows.) The parent `Tabs` owns the shared state. The parts read it and update it through an implicit channel, usually [[b4-context-api|context]]. The caller controls structure, order, wrapping elements and content, so the icon, the alignment and the tooltip need no new props at all.

Most modern React UI libraries are built this way: Radix UI, Headless UI, React Aria Components, Reach UI, Chakra and shadcn/ui all expose menus, dialogs, selects, accordions and tabs as compound components.

## Before you start

- **Composition and `children`.** See [[b4-composition]].
- **Context**: creating, providing and consuming it. See [[b4-context-api]].
- **State and lifting state up.** See [[b4-state]] and [[b4-lifting-state]].
- **`useId`** for accessible ids. See [[b4-useid]].
- **Controlled vs uncontrolled** components. See [[b4-controlled]].

## The intuition

A compound component is a team with a shared whiteboard. The parent puts the whiteboard up (provides context) and writes the current state on it, such as "selected tab: billing". Every team member (each part) can read the whiteboard and, if allowed, change what is written there. The team members do not need to stand next to each other or know about one another; they only need to be in the same room, which in React means *below the provider in the tree*. The caller arranges the room however it likes.

## Building tabs with context

The implementation has four steps: create a context, have the root component own state and provide it, have each part consume it, and attach the parts to the root for discoverability.

```jsx title="Tabs.jsx"
import { createContext, useContext, useId, useState } from 'react';

const TabsContext = createContext(null);

function useTabs(part) {
  const ctx = useContext(TabsContext);
  if (ctx === null) throw new Error(`<Tabs.${part}> must be used inside <Tabs>`);
  return ctx;
}

function Tabs({ defaultValue, children }) {
  const [value, setValue] = useState(defaultValue);
  const baseId = useId();
  return <TabsContext value={{ value, setValue, baseId }}>{children}</TabsContext>;
}

function List({ children }) {
  return <div role="tablist">{children}</div>;
}

function Tab({ value, children }) {
  const { value: selected, setValue, baseId } = useTabs('Tab');
  const isSelected = value === selected;
  return (
    <button role="tab" id={`${baseId}-tab-${value}`} aria-selected={isSelected}
      aria-controls={`${baseId}-panel-${value}`} tabIndex={isSelected ? 0 : -1}
      onClick={() => setValue(value)}>
      {children}
    </button>
  );
}

function Panel({ value, children }) {
  const { value: selected, baseId } = useTabs('Panel');
  if (value !== selected) return null;
  return (
    <div role="tabpanel" id={`${baseId}-panel-${value}`}
      aria-labelledby={`${baseId}-tab-${value}`}>
      {children}
    </div>
  );
}

Tabs.List = List;
Tabs.Tab = Tab;
Tabs.Panel = Panel;

export default function App() {
  return (
    <Tabs defaultValue="profile">
      <Tabs.List>
        <Tabs.Tab value="profile">Profile</Tabs.Tab>
        <Tabs.Tab value="billing">Billing</Tabs.Tab>
      </Tabs.List>
      <section>
        <Tabs.Panel value="profile">Your name and photo</Tabs.Panel>
        <Tabs.Panel value="billing">Your invoices</Tabs.Panel>
      </section>
    </Tabs>
  );
}
```

Walk through it in the order React does.

1. `Tabs` renders. It creates the selected-value state from `defaultValue`, generates a unique `baseId` with `useId`, and provides `{ value, setValue, baseId }` to everything below it. It renders nothing visible of its own; its `children` are whatever the caller wrote. (Rendering the context object directly as a provider is React 19 syntax; React 18 uses `TabsContext.Provider`.)
2. Each `Tab` reads the context through `useTabs`, compares its own `value` with the selected one, and renders a button. Clicking it calls `setValue`, which updates state in `Tabs`.
3. Each `Panel` reads the same context and renders its content only when it is selected.
4. When `setValue("billing")` runs, `Tabs` re-renders with a new context value, so every consumer re-renders: the Profile tab becomes unselected, the Billing tab selected, and the Billing panel appears.

Notice the extra `<section>` in `App` around the panels. That is the point of the pattern: the parts communicate through context, not through their DOM or JSX position, so the caller can put any markup between them. Simulating a click on the second tab and reading the DOM before and after gives:

```output
Profile:true Billing:false | Your name and photo
Profile:false Billing:true | Your invoices
```

(Each line lists each tab's `aria-selected` value, then the visible panel's text. The script that produced it rendered `App` with `createRoot` in a test DOM and clicked the Billing button.)

### Why values instead of indices

The tabs are matched to panels by a `value` string the caller chooses, not by position ("the second tab shows the second panel"). Index matching seems simpler but breaks as soon as the caller conditionally renders a tab, reorders tabs, or wraps one in another component, because the parts have no reliable way to learn their position. Values make each part self-describing. Libraries that do need order (for example to move focus with arrow keys) register parts through context and read their order from the DOM, which is where the order actually lives.

### Failing clearly when misused

`useTabs` throws if a part is rendered outside a `Tabs`, because the default context value is `null`:

```output
<Tabs.Tab> must be used inside <Tabs>
```

Without the check, the part would fail with an unhelpful "Cannot destructure property 'value' of null". A specific message saves the next developer minutes of confusion. This is a standard convention in compound component libraries.

### Dot notation

Attaching parts as properties (`Tabs.Tab = Tab`) is a convention, not a requirement. It groups the API so autocompletion shows the parts when you type `Tabs.`, and one import brings them all. Some libraries export separate names instead (`TabList`, `Tab`, `TabPanel`), or namespaces (`import * as Tabs from '@radix-ui/react-tabs'` then `<Tabs.Root>`). Separate exports tree-shake better and are friendlier to React Server Components, where a property attached to a client component may not be reachable from a server file. Pick one convention per library.

## The older approach: Children.map and cloneElement

Before context was convenient (the modern context API arrived in React 16.3), compound components often passed state by walking their children and cloning each one with extra props:

```jsx title="clone-steps.jsx"
import { Children, cloneElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';

function Steps({ active, children }) {
  return (
    <ol>
      {Children.map(children, (child, index) =>
        cloneElement(child, { index, isActive: index === active })
      )}
    </ol>
  );
}

function Step({ index, isActive, children }) {
  return <li data-step={index}>{isActive ? <b>{children}</b> : children}</li>;
}

console.log(renderToStaticMarkup(
  <Steps active={1}>
    <Step>Cart</Step>
    <Step>Address</Step>
    <Step>Payment</Step>
  </Steps>
));
console.log(renderToStaticMarkup(
  <Steps active={1}>
    <Step>Cart</Step>
    <>
      <Step>Address</Step>
      <Step>Payment</Step>
    </>
  </Steps>
));
```

```output
<ol><li data-step="0">Cart</li><li data-step="1"><b>Address</b></li><li data-step="2">Payment</li></ol>
<ol><li data-step="0">Cart</li><li>Address</li><li>Payment</li></ol>
```

The first call works. In the second, the caller grouped two steps in a fragment, an innocent change. `Children.map` sees two children (a `Step` and a fragment), so the fragment receives the injected props and the steps inside it receive nothing: no index, and "Address" is no longer bold even though it is active. The same failure happens if a step is wrapped in a `<div>`, a tooltip, or any custom component. `cloneElement` can only reach *direct* children, so it couples the parent to the exact JSX shape the caller writes.

Context has none of these problems: any descendant at any depth can read it. The React documentation lists `Children` and `cloneElement` as legacy APIs and recommends context, render props or explicit props instead (see [[b4-legacy-apis]]). You will still meet `cloneElement` in older libraries and in "slot" utilities such as Radix's `asChild`, which clones a single child deliberately.

## How it works internally

Compound components are just context plus composition, so their behaviour follows from how context works (see [[b4-context-api]]). When the root's state changes, it renders a provider with a new value object. React then re-renders every component that reads that context, wherever it is below the provider, even if components in between are memoized. Components that do not read the context, such as the caller's `<section>`, re-render only for their usual reasons.

Two consequences matter as the widget grows:

- **Every part re-renders on every change.** A select with 2,000 options, each reading one context containing the highlighted index, re-renders all 2,000 options when the arrow key moves the highlight. Large libraries split the context (stable callbacks in one, frequently changing state in another) or let each item subscribe only to whether *it* is highlighted, using a store and `useSyncExternalStore`.
- **The context value should be stable when nothing changed.** `value={{ value, setValue, baseId }}` creates a new object on every render of `Tabs`, so if `Tabs` re-renders because *its* parent re-rendered, all parts re-render too. Wrapping the object in `useMemo` keyed on `value` avoids that (see [[b4-memo-context-values]]); the [[b4-react-compiler|React Compiler]] does this automatically.

```mermaid title="State flows down through context; updates flow up through a setter"
flowchart TD
  T["Tabs (owns value, provides context)"] --> L[Tabs.List]
  T --> S["section (caller's markup)"]
  L --> T1["Tab profile"]
  L --> T2["Tab billing"]
  S --> P1["Panel profile"]
  S --> P2["Panel billing"]
  T2 -. "setValue('billing')" .-> T
```

## Making it controllable

The `Tabs` above is **uncontrolled**: it owns its state, and the caller can only set the starting value. Real apps often need the parent to own it, for example to keep the selected tab in the URL. A good compound component supports both, following the same convention as `<input>`: `defaultValue` for uncontrolled use, `value` plus `onValueChange` for controlled use.

```jsx title="ControlledTabs.jsx"
import { useState } from 'react';

function useControllableState({ value, defaultValue, onChange }) {
  const [internal, setInternal] = useState(defaultValue);
  const isControlled = value !== undefined;
  const current = isControlled ? value : internal;
  const setValue = (next) => {
    if (!isControlled) setInternal(next);
    onChange?.(next);
  };
  return [current, setValue];
}

function Tabs({ value, defaultValue, onValueChange, tabs }) {
  const [selected, setSelected] = useControllableState({
    value, defaultValue, onChange: onValueChange,
  });
  return (
    <div>
      {tabs.map((t) => (
        <button key={t} aria-pressed={t === selected} onClick={() => setSelected(t)}>{t}</button>
      ))}
      <p>Showing {selected}</p>
    </div>
  );
}

export default function App() {
  const [tab, setTab] = useState('profile');
  return (
    <>
      <Tabs defaultValue="profile" tabs={['profile', 'billing']} />
      <Tabs value={tab} onValueChange={setTab} tabs={['profile', 'billing']} />
      <button onClick={() => setTab('profile')}>Reset second tabs from outside</button>
    </>
  );
}
```

To keep the example short, this `Tabs` takes a `tabs` array instead of compound parts; in the compound version, `useControllableState` replaces the `useState` call in the root and nothing else changes. When `value` is passed, the component displays it and only reports changes through `onValueChange`; the parent decides whether to accept them. When it is not passed, the component manages its own state. This hook, sometimes called `useControllableState`, is taught fully in [[b4-controlled-component-pattern]].

## Accessibility

A compound component often implements a widget pattern from the WAI-ARIA Authoring Practices, and the parts are where that wiring belongs. The tabs example already includes the essential attributes: `role="tablist"`, `role="tab"` with `aria-selected` and `aria-controls`, `role="tabpanel"` with `aria-labelledby`, and ids generated with `useId` so two `Tabs` on one page never collide. It also uses a **roving tabindex**: only the selected tab has `tabIndex={0}`, so Tab moves focus into the tab list once and then on to the panel. The full pattern adds arrow keys to move between tabs, Home and End, and optionally automatic activation on focus. That keyboard handling usually lives in `List`, which can find its tab buttons with a DOM query on its own element.

This is one of the strongest arguments for the pattern: the library author writes the ARIA wiring once in the parts, and every caller's layout gets it for free. See [[b4-accessible-widgets]] and [[b4-keyboard-interactions]].

## In real systems

Radix UI's tabs use `Tabs.Root`, `Tabs.List`, `Tabs.Trigger` and `Tabs.Content`, with `value`, `defaultValue` and `onValueChange` exactly as above. Its `Dialog`, `DropdownMenu`, `Select`, `Accordion` and `Popover` follow the same shape, as do Headless UI's `Menu`, `Listbox` and `Disclosure`, and React Aria Components. shadcn/ui copies Radix-based compound components into your codebase so you can restyle each part. Teams building design systems use the pattern for `Card` (`Card.Header`, `Card.Body`), `Table`, `Form.Field` with label, control and error message, and wizard-style `Stepper` components.

## Trade-offs and alternatives

**Strengths.** Callers control layout, order and content without new props. Each part has a small, focused API. Accessibility wiring and state are centralised. The API reads like HTML.

**Costs.** More components to export and document. Some invalid structures become possible (a `Tab` with no matching `Panel`); you trade compile-time structure for flexibility and defend with runtime errors and development warnings. Context-based updates re-render every consumer. And for very simple, uniform cases, a single component with a data prop is easier: a `Select` fed from a list of 200 countries is better as `<Select options={countries} />` than 200 hand-written `<Option>`s. Many libraries offer both, with the data-driven version built from the compound parts.

**Related patterns.** [[b4-render-props]] give the caller control of a single region; compound components give control over a whole structure. [[b4-headless-components]] go further and ship no markup or styles at all; many headless libraries are compound components without styles.

## Common mistakes

**Matching parts by index.** Conditional rendering or wrappers shift indices. Match with explicit values or ids.

**Using `cloneElement` to pass state.** It only reaches direct children and breaks when callers add fragments or wrappers. Use context.

**No guard for usage outside the root.** Throw a clear error in the shared hook.

**Putting everything in one context.** Frequently changing state (highlighted item, input text) in the same context as stable data forces all parts to re-render. Split it when lists get large.

**Forgetting ids for accessibility.** Hard-coded ids collide when the widget appears twice; generate them with `useId`.

**Exposing internal setters as public API.** Callers should change state through documented props (`value`, `onValueChange`), not by reaching into the context.

## Interview perspective

**"What are compound components and why use them?"** Components that work together and share implicit state, like `<select>` and `<option>`. They avoid prop explosion by letting the caller compose the structure. Give tabs or a menu as the example.

**"How do the parts communicate?"** Through context provided by the root. Mention the older `cloneElement` approach and why it is fragile (only direct children).

**"How would you make it controlled?"** `value` plus `onValueChange`, falling back to internal state when `value` is undefined.

**Follow-up: "What about performance with many items?"** Every consumer re-renders when the context value changes; split contexts, memoize the value, or use a subscription store with selectors.

**Follow-up: "What can go wrong with the API?"** Invalid structures; defend with errors and warnings, and consider a data-driven wrapper for simple cases.

## Practice

1. Build an `Accordion` with `Accordion.Item`, `Accordion.Trigger` and `Accordion.Content`, where `type="single"` allows one open item and `type="multiple"` allows several.
2. Add arrow-key, Home and End navigation to the tabs' `List`, using a roving tabindex.
3. Convert the tabs to support `value` and `onValueChange`, and keep the selected tab in the URL query string.
4. Rewrite the `Steps` example with context so that fragments and wrappers no longer break it.

```quiz
Q: Why does a `cloneElement`-based compound component break when the caller wraps a child in a fragment or a `<div>`?
- [ ] `cloneElement` does not work with function components
- [x] `Children.map` only visits direct children, so the injected props go to the wrapper instead of the part inside it
- [ ] Fragments cannot have children
- [ ] React re-mounts cloned elements on every render
> The parent only sees its direct children. The wrapper receives `index` and `isActive` and does
> nothing with them, while the real part inside gets no props. Context reaches descendants at any
> depth, so it does not depend on the caller's exact JSX shape.
```

```quiz
Q: In a context-based `Tabs`, the caller puts the panels inside an extra `<section>`. What happens?
- [x] It works, because the panels read state from context, which passes through any intermediate elements
- [ ] Panels stop updating, because they are no longer direct children of `Tabs`
- [ ] React throws because `section` is not a valid child of `Tabs`
- [ ] Only the first panel can be shown
> Context is available to every descendant of the provider, regardless of what lies between them.
> That independence from structure is what lets callers control layout.
```

```quiz
Q: What is the main reason to match tabs to panels with a `value` prop instead of their position?
- [ ] Strings are faster to compare than numbers
- [ ] React requires string keys for context
- [x] Positions change when parts are conditionally rendered, reordered or wrapped, so they are not reliable identifiers
- [ ] ARIA attributes cannot contain numbers
> A part cannot reliably know its own index, and indices shift with conditional rendering. An
> explicit value makes each part self-describing and keeps tab and panel paired.
```

## Quick revision {#quick-revision}

- Compound components: a root plus parts (`Tabs`, `Tabs.List`, `Tabs.Tab`, `Tabs.Panel`) that act as one widget, like `<select>` and `<option>`.
- The root owns state and provides it through context; parts consume it through a shared hook.
- The shared hook throws a clear error when a part is used outside the root.
- Match parts with explicit values, not indices.
- `Children.map` + `cloneElement` only reaches direct children; fragments and wrappers break it. It is a legacy approach.
- Support `defaultValue` (uncontrolled) and `value` + `onValueChange` (controlled).
- Put ARIA roles, `useId`-based ids and keyboard handling inside the parts.
- Every consumer re-renders when the context value changes; memoize the value and split contexts for large widgets.

## Key takeaways {#key-takeaways}

- Compound components replace a growing list of configuration props with parts the caller composes, giving control over structure, order and content.
- Context is the communication channel, which makes the parts independent of where they sit in the caller's JSX.
- A production-quality compound component guards against misuse, supports controlled and uncontrolled modes, and owns its accessibility wiring.
- The pattern trades some structural safety and render efficiency for flexibility; offer a data-driven wrapper when callers mostly need the simple case.
