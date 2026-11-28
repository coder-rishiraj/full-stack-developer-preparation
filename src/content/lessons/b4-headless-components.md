---
summary: A headless component provides a widget's behaviour, state and accessibility but none of its markup or styling, so each product can make it look however it wants. You will learn the forms headless APIs take (hooks with prop getters, unstyled compound components, render functions), how to build one, and how to judge when the extra wiring is worth it.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the split between behaviour and presentation that headless components make, and why it exists
  - Implement a headless hook that returns state plus prop getters, including safe handler merging
  - Compare the main headless API styles (hooks, unstyled compound components, render functions)
  - Evaluate when to adopt a headless library versus a styled component library or a custom component
  - Identify the responsibilities a headless component hands to its caller
---

## Introduction

Building a good dropdown is far harder than it looks. A combobox that people can use well has to open and close on the right events, move a highlighted option with arrow keys, scroll the highlighted option into view, select with Enter, close with Escape, return focus to the input, close when the user clicks elsewhere, announce the highlighted option to screen readers through `aria-activedescendant`, avoid fighting with mobile keyboards, and handle typing to filter. Getting all of that right is weeks of work.

What a dropdown *looks like*, by contrast, is different in every product. One design system wants rounded corners and a shadow, another wants a full-screen sheet on mobile, a third wants each option to show an avatar and a status dot.

A styled component library (for example MUI or Ant Design) ships both together. That is fast to start with, but when your design differs from theirs you end up overriding their styles, fighting their DOM structure, or forking the component. A **headless component** ships only the hard, design-independent part: state, behaviour, keyboard interaction and accessibility attributes. It renders no styles, and often no markup at all. You supply every element and every class name.

The term comes from "headless" software in general, such as a headless browser or a headless content management system (CMS): the engine without a user interface. In React, the best-known headless libraries are Downshift, React Aria (Adobe), Headless UI (Tailwind Labs), Radix Primitives, Ark UI, TanStack Table and TanStack Form. Component kits such as shadcn/ui are styled layers built on top of headless primitives.

## Before you start

- **Custom hooks** — returning state and functions from a reusable hook. See [[b4-custom-hooks]].
- **Compound components** and **render props** — two of the API shapes headless libraries use. See [[b4-compound-components]] and [[b4-render-props]].
- **Controlled vs uncontrolled** state. See [[b4-controlled]].
- **Accessible widgets and ARIA.** See [[b4-aria-react]] and [[b4-accessible-widgets]].

## The intuition

Think of a car's engine and chassis versus its body. A manufacturer can put the same engine, gearbox, brakes and steering under a hatchback, a sedan and a van. Customers see completely different cars, but the parts that are hard to get right, and dangerous to get wrong, are shared and tested once. A headless component is the engine and chassis; your design system builds the bodywork.

The analogy is not perfect in one respect: in a car the body is mostly cosmetic, but in a UI the "body" includes things that affect behaviour, such as whether an element is a `<button>` or a `<div>`. Headless libraries handle this by telling you which props to put on *your* elements, so the semantics still come from them even though the elements come from you.

## Three shapes of headless API

Headless libraries use the patterns from the previous lessons. Knowing all three lets you recognise any library's API quickly.

**1. Hooks returning state and prop getters.** The library is a hook. It returns the current state and functions, called **prop getters**, that return the props to spread onto your elements: `getToggleButtonProps()`, `getMenuProps()`, `getItemProps({ item, index })`. Downshift's `useCombobox`, React Aria's hooks (`useButton`, `useComboBox`) and TanStack Table's `useReactTable` work this way. It gives maximum control: you render every element.

**2. Unstyled compound components.** The library ships components such as `<Menu>`, `<Menu.Button>`, `<Menu.Items>` and `<Menu.Item>` that render real elements with the right roles and wiring, but no styles. You style them with class names and choose the element type with an `as` or `asChild` prop. Radix Primitives, Headless UI and React Aria Components work this way. It is less code to write than prop getters, with slightly less control over structure.

**3. Render functions for state-dependent styling.** Inside either shape, libraries let `children` or `className` be a function of internal state, so you can style the active or selected item: `className={({ isFocused }) => isFocused ? 'bg-blue' : ''}`. This is a [[b4-render-props|render prop]] used for styling.

Many libraries offer the first two together: React Aria provides both hooks and components built on them.

## Building a headless hook

The smallest useful example is a disclosure: a button that shows and hides a panel, like a frequently-asked-questions entry. The behaviour is short but has the parts every headless hook has: state, generated ids, ARIA wiring and event handlers.

```jsx title="useDisclosure.jsx"
import { useId, useState, act } from 'react';
import { createRoot } from 'react-dom/client';

const callAll = (...fns) => (event) => {
  for (const fn of fns) {
    fn?.(event);
    if (event.defaultPrevented) break; // a caller can opt out of the built-in behaviour
  }
};

function useDisclosure({ defaultOpen = false } = {}) {
  const [open, setOpen] = useState(defaultOpen);
  const panelId = useId();
  const getButtonProps = ({ onClick, ...rest } = {}) => ({
    ...rest,
    type: 'button',
    'aria-expanded': open,
    'aria-controls': panelId,
    onClick: callAll(onClick, () => setOpen((o) => !o)),
  });
  const getPanelProps = (props = {}) => ({ ...props, id: panelId, hidden: !open });
  return { open, getButtonProps, getPanelProps };
}

function Faq() {
  const { open, getButtonProps, getPanelProps } = useDisclosure();
  return (
    <div>
      <button {...getButtonProps({
        className: 'faq-q',
        onClick: () => console.log('analytics: faq clicked'),
      })}>
        Can I cancel anytime? {open ? '-' : '+'}
      </button>
      <p {...getPanelProps({ className: 'faq-a' })}>Yes, from the billing page.</p>
    </div>
  );
}

function LockedFaq() {
  const { getButtonProps, getPanelProps } = useDisclosure();
  return (
    <div>
      <button {...getButtonProps({
        onClick: (e) => { console.log('locked: blocked toggle'); e.preventDefault(); },
      })}>
        Locked question
      </button>
      <p {...getPanelProps()}>Secret answer</p>
    </div>
  );
}

const root = createRoot(document.getElementById('root'));
await act(() => root.render(<><Faq /><LockedFaq /></>));
const [faqButton, lockedButton] = document.querySelectorAll('button');
const [faqPanel, lockedPanel] = document.querySelectorAll('p');
await act(() => faqButton.click());
console.log('aria-expanded:', faqButton.getAttribute('aria-expanded'));
console.log('faq panel hidden:', faqPanel.hidden);
await act(() => lockedButton.click());
console.log('locked panel hidden:', lockedPanel.hidden);
```

```output
analytics: faq clicked
aria-expanded: true
faq panel hidden: false
locked: blocked toggle
locked panel hidden: true
```

Go through the hook piece by piece.

**State.** `open` is ordinary `useState`. The hook could also accept `open` and `onOpenChange` to be controllable; see [[b4-controlled-component-pattern]].

**Ids.** `useId` generates an id that is unique per hook call and stable between server and client rendering, so `aria-controls` on the button can point at the panel's `id` without the caller inventing ids.

**Prop getters.** `getButtonProps` returns everything the button needs: `type="button"` (so it does not submit a surrounding form), `aria-expanded` (so screen readers announce "expanded" or "collapsed"), `aria-controls`, and a click handler. `getPanelProps` returns the matching `id` and `hidden`. The caller spreads them onto whatever elements it chose and adds its own classes.

**Merging, not overwriting.** This is why prop getters are functions rather than plain objects. If the hook returned `buttonProps = { onClick: toggle }`, a caller writing `<button {...buttonProps} onClick={track}>` would silently replace the toggle, and the disclosure would stop working. By passing its own props *into* the getter, the caller lets the hook combine them: `callAll` runs the caller's handler first, then the hook's. Other props in `rest`, such as `className`, are copied through, and the hook's own props are spread after them so the caller cannot accidentally break the ARIA wiring.

**Opting out.** `LockedFaq` shows a common convention: if the caller's handler calls `preventDefault()`, `callAll` stops and the built-in toggle never runs, so the panel stays hidden. Downshift uses a similar escape hatch (setting `preventDownshiftDefault` on the event). It lets callers veto behaviour without forking the hook.

Notice what the hook does *not* do: it renders nothing, imports no CSS, and does not decide that the panel is a `<p>`. `Faq` could render a `<summary>`-like card, an icon button or a full-width row, and the semantics would still be right.

## How it works internally

There is no headless machinery in React. A headless hook is a [[b4-custom-hooks|custom hook]], and its state lives in whichever component calls it, so each `Faq` above has its own `open`. An unstyled compound component is a [[b4-compound-components|compound component]] that renders elements without classes. What makes these libraries valuable is not a mechanism but the accumulated knowledge inside them: the interaction details for each widget, taken from the WAI-ARIA Authoring Practices Guide and tested with real screen readers and browsers.

For complex widgets the core is often a **state machine** or **reducer**: a function from `(state, event)` to new state, independent of React. Downshift exposes this as a `stateReducer` prop, which receives every proposed state change and lets you modify it. For example, you can keep the menu open after a selection by overriding `isOpen` in the change for "item clicked". Zag.js (used by Ark UI) implements each widget as a framework-agnostic state machine with thin adapters for React, Vue and Solid. Separating the machine from rendering is what makes the behaviour reusable across frameworks and testable without a DOM.

```mermaid title="Responsibilities in a headless setup"
flowchart LR
  subgraph Library["Headless library"]
    S[State and transitions]
    K[Keyboard and pointer handling]
    A["ARIA roles, ids, focus"]
  end
  subgraph App["Your design system"]
    M[Markup choice]
    C["Styles, animation, icons"]
    L[Layout and content]
  end
  Library -- "prop getters / unstyled parts" --> App
```

## Using a library: what it looks like

To see the trade-off concretely, here is roughly how a menu looks with an unstyled compound library. This fragment follows the shape of Headless UI 2's `Menu` API and is not runnable here, because the package is not available in the lesson runner.

```jsx title="AccountMenu.jsx"
import { Menu, MenuButton, MenuItem, MenuItems } from '@headlessui/react';

export function AccountMenu() {
  return (
    <Menu>
      <MenuButton className="rounded px-3 py-1 hover:bg-gray-100">Account</MenuButton>
      <MenuItems anchor="bottom end" className="rounded border bg-white shadow">
        <MenuItem>
          <a className="block px-3 py-1 data-[focus]:bg-blue-100" href="/settings">Settings</a>
        </MenuItem>
        <MenuItem>
          <button className="block w-full px-3 py-1 text-left data-[focus]:bg-blue-100">
            Sign out
          </button>
        </MenuItem>
      </MenuItems>
    </Menu>
  );
}
```

Every class name is yours. The library supplies `role="menu"` and `role="menuitem"`, arrow-key navigation, typeahead, Escape and outside-click handling, focus return, and a `data-focus` attribute on the active item so the CSS can style it. The positioning (`anchor`) is handled by the library using Floating UI. You wrote zero lines of behaviour.

## In real systems

Headless libraries are the default foundation for company design systems built since about 2021. A typical setup: Radix Primitives or React Aria Components for behaviour, a styling solution (Tailwind, CSS Modules, vanilla-extract) for appearance, and a thin wrapper layer that becomes the company's `<Select>`, `<Dialog>` and `<Menu>`. shadcn/ui popularised distributing that wrapper layer as copy-paste source code instead of a package, so teams own and edit the styled layer while the headless dependency stays updatable.

Data-heavy UIs rely on headless logic libraries too. TanStack Table computes sorting, filtering, grouping, pagination and column visibility, and returns row and cell models; you render the `<table>` (or a virtualized grid, or cards on mobile) yourself. TanStack Form and React Hook Form are headless in the same sense: they manage form state and validation and leave inputs to you. See [[b4-form-libraries]].

## Trade-offs and alternatives

| Approach | Speed to first screen | Visual freedom | Accessibility | You maintain |
|---|---|---|---|---|
| Styled library (MUI, Ant Design) | Fastest | Limited to theming and overrides | Provided | Overrides when design differs |
| Headless library + your styles | Medium | Full | Provided, if you spread props correctly | Styling and wrapper components |
| Fully custom components | Slowest | Full | Your responsibility | Everything, including keyboard and screen-reader support |

**When headless wins.** You have a custom design, or several products with different looks sharing behaviour, or you are building a design system. You want accessibility you could not afford to build and test yourself.

**When it does not.** An internal admin tool where the default look of a styled library is acceptable: headless would only add work. A widget so simple that the library adds more API than it saves (a plain toggle button). Or a team without design capacity: headless gives you nothing to look at until someone designs it.

**Costs to accept.** More code at each call site than a styled component. More ways to get it wrong: if you forget to spread a prop getter, or put `getItemProps` on a non-focusable element, the accessibility the library promised is lost. Prop-getter APIs are also harder to type than plain props. Wrapping the headless primitives once in your own styled components, and using only those in the app, contains these costs.

**Compared with the other patterns.** A headless hook is a custom hook with a contract (prop getters). An unstyled compound component is a compound component without styles. A styling render function is a render prop. "Headless" names the goal (behaviour without presentation); the other patterns are the means.

## Common mistakes

**Overwriting library handlers.** `<button {...getButtonProps()} onClick={track}>` replaces the library's `onClick`. Pass your handler into the getter: `getButtonProps({ onClick: track })`.

**Spreading props on the wrong element.** Menu-item props belong on the focusable element itself, not on a wrapping `<li>` or `<div>`. Otherwise keyboard focus and ARIA roles land in the wrong place.

**Changing semantics with your markup.** Replacing a library-rendered `<button>` with a `<div>` through `as="div"` drops native keyboard and form behaviour. Use `asChild` or `as` only with elements that keep the same role.

**Styling with fragile selectors.** Use the state attributes the library exposes (`data-state="open"`, `data-focus`, `aria-selected`) rather than guessing internal class names or DOM order.

**Using headless everywhere by default.** For simple, uniform UI, a styled component is less code and fewer mistakes.

## Interview perspective

**"What is a headless component?"** A component or hook that provides behaviour, state and accessibility without markup or styles, so the consumer controls rendering. Name a library (Downshift, React Aria, Radix, Headless UI, TanStack Table).

**"What is a prop getter, and why not return a plain props object?"** A function that returns props for an element. Taking the caller's props as an argument lets the hook merge event handlers and ids instead of being overwritten by a later spread.

**"Headless vs styled library?"** Discuss design freedom vs speed, and who owns accessibility. A strong answer mentions wrapping headless primitives in your own design-system components.

**Follow-up: "How would you let a consumer change the built-in behaviour?"** Controlled props, a `stateReducer`, or a `preventDefault` convention in merged handlers.

## Practice

1. Make `useDisclosure` controllable with `open` and `onOpenChange`, keeping `defaultOpen` for uncontrolled use.
2. Write a headless `useListbox(items)` that tracks a highlighted index, handles ArrowUp, ArrowDown, Home, End and Enter, and returns `getListProps` and `getOptionProps({ index })` with `role="listbox"`, `role="option"` and `aria-selected`.
3. Render your `useListbox` twice with completely different markup: a vertical list and a grid of colour swatches.
4. Add a `stateReducer` option to `useListbox` and use it to stop the highlight wrapping from the last option to the first.

```quiz
Q: A headless hook returns `buttonProps = { onClick: toggle, 'aria-expanded': open }`. A caller writes `<button {...buttonProps} onClick={track}>`. What happens on click?
- [ ] Both `track` and `toggle` run
- [x] Only `track` runs, because the later `onClick` replaces the spread one
- [ ] Only `toggle` runs, because spread props take priority
- [ ] React throws because `onClick` is defined twice
> In JSX, a later attribute overwrites an earlier one with the same name, exactly as in object
> spread. Prop getters avoid this by accepting the caller's handler and merging the two.
```

```quiz
Q: Which responsibility does a headless component library usually leave to the application?
- [ ] Keyboard navigation between options
- [ ] ARIA roles and `aria-expanded`
- [x] Visual styling and the choice of layout
- [ ] Returning focus to the trigger when the popup closes
> Behaviour and accessibility are what the library provides. Appearance is deliberately left to
> you, which is the reason to choose a headless library.
```

## Quick revision {#quick-revision}

- Headless = behaviour, state, keyboard handling and ARIA, with no styles and often no markup.
- Shapes: hooks with prop getters (Downshift, React Aria hooks, TanStack Table), unstyled compound components (Radix, Headless UI, React Aria Components), state-dependent `className`/`children` functions.
- Prop getters take the caller's props and merge them, so handlers are composed instead of overwritten.
- Escape hatches: controlled props, `stateReducer`, `preventDefault` in merged handlers.
- Style with exposed state attributes (`data-state`, `data-focus`, `aria-*`).
- Choose headless for custom designs and design systems; choose styled libraries when their look is acceptable and speed matters.
- Wrap headless primitives once in your own styled components so app code cannot misuse them.

## Key takeaways {#key-takeaways}

- Headless components separate the hard, design-independent part of a widget (behaviour and accessibility) from the part every product wants to own (appearance).
- They are built from patterns you already know: custom hooks, compound components and render props.
- Prop getters exist so that library behaviour and caller customisation can coexist on the same element.
- The freedom costs extra wiring at each call site and new ways to break accessibility, which is why teams usually wrap headless primitives in a styled design-system layer.
