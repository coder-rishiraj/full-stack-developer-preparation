---
summary: React's component model says a user interface is a function of data. You will learn what React is and what problem it solves, why describing the UI declaratively beats editing the DOM by hand, how an app is split into components, and why data flows in only one direction.
difficulty: beginner
minutes: 45
objectives:
  - Explain what React is, what it is not, and which problems of hand-written DOM code it solves
  - Compare declarative and imperative UI code and explain why the declarative version scales better
  - Split a screen into components with clear responsibilities and sensible boundaries
  - Trace one-way data flow through a component tree, including how a child asks its parent to change data
---

## Introduction

Open any busy web app — a mail client, a shopping cart, a chat window — and count how many things on screen depend on the same piece of data. The unread count appears in the tab title, the sidebar and the inbox header. When one message is read, all three must change, and nothing else may. Writing that by hand with DOM calls works for a few elements and turns into a tangle once there are dozens, because every event handler must remember every place it has to update.

React's answer is the **component model**: you describe what the screen should look like for the current data, split that description into small reusable pieces called **components**, and let React work out which DOM changes are needed when the data changes. The model rests on four ideas, each taught in its own section below:

1. What React is, and the problems it was built for.
2. Declarative UI: describe the result, not the steps.
3. Component-based architecture: build screens from small, nested parts.
4. One-way data flow: data moves down the tree; requests to change it move up through callbacks.

Everything else in React — props, state, hooks, context, reconciliation — is a detail of one of these four ideas, so it pays to get them clear first.

## Before you start

- **DOM basics**: selecting elements, changing text and attributes, listening for events. See [[b3-dom-manipulation]] and [[b3-dom-events]].
- **Functions, closures and modules** in JavaScript. See [[b1-closures]] and [[b1-modules]].
- **Array `map`**, which React uses to turn data into lists. See [[b1-array-map-filter-reduce]].

You do not need to know JSX yet. It looks like HTML inside JavaScript; [[b4-jsx]] explains it fully. For now, read `<p>{count}</p>` as "a paragraph showing the value of `count`".

## The intuition

Think of a spreadsheet. You write `=A1 + A2` in cell A3 once. After that you never "update A3"; you change A1 and the spreadsheet recalculates A3 for you. You described the relationship, not the update steps.

React applies the same idea to a user interface. A component is like the formula: given some data, it returns a description of the UI. When the data changes, React re-runs the formula and updates the screen to match. The analogy stops in one place: a spreadsheet recalculates single cells, while React re-runs a whole component and then compares the new description with the old one to find the smallest set of DOM changes. That comparison is called **reconciliation** ([[b4-reconciliation]]).

## What React is and the problems it solves {#b4-what-is-react}

**React** is a JavaScript library for building user interfaces out of components. It was released by Facebook (now Meta) in 2013 and the current major version is React 19. You write components — JavaScript functions that return a description of some UI — and React turns those descriptions into real screen output and keeps it in sync as data changes.

It helps to be precise about what React is *not*. React is not a full framework: it has no router, no data-fetching layer and no build tool of its own. Projects add those from elsewhere, or use a framework built on React such as Next.js or React Router. React is also not tied to the browser. The core package, `react`, only knows about components and elements. A separate **renderer** turns elements into real output: `react-dom` for web pages, React Native for mobile apps. [[b4-react-dom]] covers that split.

### The problem: keeping the DOM in sync by hand

Here is a small counter written with plain DOM calls. It shows a count and a warning once the count passes 3.

```js title="counter-dom.js"
// Assumes the page contains <button id="inc"></button>, <span id="count"></span>
// and <p id="warn" hidden>Too many!</p>
let count = 0;
const button = document.getElementById('inc');
const countEl = document.getElementById('count');
const warnEl = document.getElementById('warn');

button.addEventListener('click', () => {
  count += 1;
  countEl.textContent = String(count); // update place 1
  warnEl.hidden = count <= 3;          // update place 2
  document.title = `Count: ${count}`;  // update place 3
});
```

This is fine at this size. The trouble is structural. The data, `count`, lives in one place, but the code that keeps the screen correct is spread over every handler that changes it. Add a "reset" button and you must repeat all three updates there. Forget one and the screen shows a state that never existed: a count of 0 with the warning still visible. As features grow, the number of "if this changed, also update that" rules grows much faster than the number of features. That is the bug class React was built to remove.

### What React changes

React moves the "update the screen" step out of your code. You write one function that says what the UI looks like for any value of the data:

```jsx title="Counter.jsx"
function Counter() {
  const [count, setCount] = useState(0);
  return (
    <div>
      <button onClick={() => setCount(count + 1)}>Add</button>
      <span>{count}</span>
      {count > 3 && <p>Too many!</p>}
    </div>
  );
}

export default function App() {
  return <Counter />;
}
```

`useState(0)` gives the component a piece of remembered data, called **state**, starting at 0, plus a function `setCount` to change it ([[b4-state]]). Clicking the button calls `setCount`. React then calls `Counter` again, gets a new description, compares it with the previous one and changes only the DOM nodes that differ: the text inside the span, and the warning paragraph when it appears or disappears. A reset button would call `setCount(0)` and nothing else; the warning cannot be left behind, because it is computed from `count` on every render.

So React solves three problems:

- **Consistency.** The UI is recomputed from data, so it cannot drift out of sync with it.
- **Reuse.** A component is a function; you can use `Counter` ten times on a page and each has its own state.
- **Efficient updates.** React works out the minimal DOM changes, so you get the simplicity of "redraw everything" without its cost. How it does this is covered in [[b4-virtual-dom]] and [[b4-fiber]].

React has costs too: a runtime of tens of kilobytes the browser must download, a build step to turn JSX into JavaScript, and rules you must follow (render must be pure, hooks must be called in the same order). For a mostly static page with one form, plain HTML and a little script may be the better choice.

## Declarative vs imperative UI {#b4-declarative-vs-imperative}

**Imperative** code tells the computer *how* to reach a result, step by step: find this node, change its text, hide that one. **Declarative** code describes *what* the result should be and leaves the steps to someone else. SQL is the classic declarative language: you write `SELECT name FROM users WHERE age > 30` and the database decides how to find the rows. React makes UI code declarative in the same way.

### The same feature, two ways

Take a list of todos with a filter: "All" or "Active". The imperative version has to handle every *transition*: what to do when an item is added, when one is ticked, when the filter changes.

```js title="todos-imperative.js"
// Each handler patches the existing DOM in place.
function onToggle(li, todo) {
  todo.done = !todo.done;
  li.classList.toggle('done', todo.done);
  if (currentFilter === 'active' && todo.done) li.remove(); // easy to forget
  updateRemainingCounter();                                 // and this
}
```

The declarative version only describes each *state*:

```jsx title="TodoList.jsx"
function TodoList({ todos, filter }) {
  const visible = filter === 'active' ? todos.filter((t) => !t.done) : todos;
  return (
    <>
      <ul>
        {visible.map((t) => (
          <li key={t.id} className={t.done ? 'done' : ''}>{t.text}</li>
        ))}
      </ul>
      <p>{todos.filter((t) => !t.done).length} left</p>
    </>
  );
}

export default function App() {
  const todos = [
    { id: 1, text: 'Write lesson', done: true },
    { id: 2, text: 'Review lesson', done: false },
  ];
  return <TodoList todos={todos} filter="active" />;
}
```

With two states (done or not) and two filters there are already several transitions to handle imperatively, and each new feature multiplies them. The declarative component has one job: map the current data to output. The number of things to get right grows with the number of *states*, not with the number of *ways to move between states*. That is the core reason declarative UI scales.

### What "declarative" does and does not mean

Declarative does not mean "no imperative code anywhere". React itself runs imperative DOM calls such as `appendChild` and `setAttribute`; you just do not write them. Your components still contain imperative JavaScript inside them, like the `filter` call above. And some jobs remain imperative in React too: focusing an input, measuring an element, starting a video. React gives you escape hatches for those — refs ([[b4-useref]]) and effects — and the skill is keeping them small and at the edges.

The declarative model also brings a rule: rendering must be **pure**. Given the same props and state, a component must return the same output and must not change anything outside itself while doing it. React may call your component more often than you expect (Strict Mode calls it twice in development on purpose, see [[b4-strict-mode]]), so a component that, say, pushes to a global array during render will behave differently each time. [[b4-pure-rendering]] covers this rule in depth.

| | Imperative DOM code | Declarative React |
|---|---|---|
| You write | Steps to change the screen | What the screen is for given data |
| Source of truth | Data plus whatever the DOM currently shows | The data only |
| New feature cost | New transitions to handle in every handler | One more case in the render output |
| Who touches the DOM | Your code | React |
| Typical bug | Screen out of sync with data | Impure render, or state stored in the wrong place |

## Component-based architecture {#b4-component-architecture}

A **component** is a reusable, self-contained piece of UI: a function that takes inputs, called **props**, and returns a description of what to show. **Component-based architecture** means building every screen as a tree of components, from tiny ones like `Button` up to whole pages like `CheckoutPage`.

### Thinking in components

Take a product page. Draw boxes around parts that have one job, and nest the boxes:

```mermaid title="A product page as a component tree"
flowchart TD
  App --> Header
  App --> ProductPage
  Header --> Logo
  Header --> CartIcon
  ProductPage --> Gallery
  ProductPage --> Details
  Details --> Price
  Details --> AddToCartButton
  ProductPage --> Reviews
  Reviews --> ReviewItem
```

Each box becomes a component. The rules of thumb that decide where boxes go:

- **One reason to change.** `Price` formats a price and shows a discount. If the discount design changes, only `Price` changes. This is the single-responsibility principle applied to UI.
- **Reuse.** If the same markup appears in two places (`ReviewItem` in the product page and in the user's profile), it is a component.
- **Separate what changes at different rates.** The gallery's selected image changes often; the reviews rarely. Different components can own different state, and React re-renders only the part whose data changed and its descendants ([[b4-parent-child-rendering]]).

Do not go too far the other way. A component that wraps one `<div>` and adds nothing is indirection without benefit. Split when a part has its own job, its own state, or is reused.

### What a component bundles

Before React, web code was usually split by technology: HTML in one file, JavaScript in another. React splits by **feature** instead. A component holds its markup, the logic that decides what to show, the event handlers, and its local state, all in one place:

```jsx title="ProductCard.jsx"
function Price({ amount, discount = 0 }) {
  const final = amount * (1 - discount);
  return (
    <p>
      {discount > 0 && <s>${amount.toFixed(2)} </s>}
      <strong>${final.toFixed(2)}</strong>
    </p>
  );
}

function ProductCard({ product }) {
  return (
    <article>
      <h3>{product.name}</h3>
      <Price amount={product.price} discount={product.discount} />
    </article>
  );
}

export default function App() {
  return <ProductCard product={{ name: 'Lamp', price: 40, discount: 0.25 }} />;
}
```

`ProductCard` does not know how prices are formatted; it hands the numbers to `Price`. You can test `Price` alone, reuse it in a cart, and change its look without touching any caller. The interface between the two is the props object, which acts like a function signature.

Two rules are worth stating now. Component names must start with a capital letter: JSX treats `<price />` as an HTML tag named `price`, not as your component ([[b4-jsx-vs-html]]). And components must be defined at the top level of a module, not inside another component's body, or React sees a brand-new component type on every render and throws away its state ([[b4-component-identity]]).

### Components compose

Larger components are built by putting smaller ones inside them, and a component can accept other UI as `children` to wrap it ([[b4-composition]]). React deliberately has no inheritance between components; you never write `class FancyButton extends Button`. Reuse comes from composition and, for logic, from custom hooks ([[b4-custom-hooks]]).

## One-way data flow {#b4-one-way-data-flow}

**One-way data flow** (also called unidirectional data flow) means data in a React app moves in one direction: from parent components down to their children, through props. A child cannot reach up and change its parent's data. If a child needs data to change, it calls a function the parent gave it, and the parent changes its own state.

### Down through props

Props are read-only inputs. A parent decides them; the child only reads them.

```jsx title="Thermostat.jsx"
function Display({ temperature }) {
  // The child cannot assign to temperature; it only shows it.
  return <p>Current: {temperature}°C</p>;
}

function Controls({ onChange }) {
  return (
    <>
      <button onClick={() => onChange(-1)}>Colder</button>
      <button onClick={() => onChange(+1)}>Warmer</button>
    </>
  );
}

export default function Thermostat() {
  const [temperature, setTemperature] = useState(20);
  return (
    <div>
      <Display temperature={temperature} />
      <Controls onChange={(delta) => setTemperature((t) => t + delta)} />
    </div>
  );
}
```

Trace a click on "Warmer":

1. `Controls` calls `onChange(+1)`. It does not know what that does; it only reports "the user wants +1".
2. The function, defined in `Thermostat`, calls `setTemperature`. Only `Thermostat` can change `temperature`, because it owns that state.
3. React re-renders `Thermostat` with `temperature` 21. That new value flows *down* into `Display` as a prop.

```mermaid title="Data down, events up"
flowchart TD
  T["Thermostat (owns temperature)"] -->|"temperature = 21"| D[Display]
  T -->|"onChange function"| C[Controls]
  C -.->|"onChange(+1)"| T
```

The solid arrows are data. The dotted arrow is not data flowing up; it is a function call — a request. The state still changes in exactly one place.

### Why one direction

When data can be changed from anywhere — the two-way binding of older frameworks, where a child input could write straight into a parent's model — a bug report like "the temperature is wrong" means checking every component that could have written it. With one-way flow there is one owner. To find why a value is wrong you walk up the tree to the component that holds it and look at its `set` calls. The cost is some ceremony: callbacks must be passed down, and when two siblings need the same data, the state moves up to their closest common parent. That move is called **lifting state up** ([[b4-lifting-state]]). When passing props through many layers becomes painful ([[b4-prop-drilling]]), composition or context ([[b4-context-api]]) shortens the path, but the direction stays the same: context still flows down.

### What one-way flow does not forbid

Forms in React may look two-way: an input shows `value={name}` and updates on `onChange`. But it is still one direction plus a callback. The input displays state passed down, and the change handler asks the owner to update it. That pattern is a **controlled component** ([[b4-controlled]]).

Mutating a prop object, for example `props.user.name = 'x'` inside a child, is not allowed. In development React freezes the props object itself, so assigning to `props.user` throws in strict-mode JavaScript, but objects *inside* props are not frozen, so `props.user.name = 'x'` silently works and corrupts the parent's data without triggering a re-render. Treat everything you receive as read-only ([[b4-props-immutability]]).

## How it works internally

When state changes, React does not redraw the page. It runs in two phases ([[b4-rendering-lifecycle]]):

1. **Render phase.** React calls the component whose state changed, and then its children, collecting a new tree of **elements** — plain objects describing what to show ([[b4-react-element]]). It compares this tree with the previous one (reconciliation) to work out what changed. No DOM is touched yet, and React can pause or discard this work.
2. **Commit phase.** React applies the computed changes to the DOM in one go, then runs effects.

React keeps an internal tree of **fibers**, one per component instance, that remembers each instance's state and hooks between renders ([[b4-fiber-tree]]). That is why a function component, which is called afresh each time, can still "remember" its count: the memory lives in the fiber, not in the function.

## In real systems

- **Design systems** — a company's buttons, inputs, modals — are component libraries. Teams share them as packages and every product gets consistent UI.
- **Feature teams** own subtrees. The checkout team owns `CheckoutPage` and everything under it; clear prop interfaces at the boundary let teams work in parallel.
- **State placement is the main design decision.** Most bugs in large React apps come from data held in the wrong component, or copied into two places that drift apart ([[b4-single-source-truth]]).
- **React DevTools** shows the live component tree with each component's props and state, which follows directly from the model: to debug, find the owner of the data.

## Common mistakes

- **Updating the DOM directly inside a component** (`document.getElementById(...).textContent = ...`). React does not know about the change and will overwrite it on the next render. Put the value in state and render it.
- **Mutating state or props** (`items.push(x); setItems(items)`). React compares by reference, sees the same array and may skip the update. Create a new array: `setItems([...items, x])` ([[b4-state-immutability]]).
- **Storing derived values in state.** Keeping `count` and also `isOverLimit` in state means two values to keep in sync. Compute `count > 3` during render ([[b4-derived-state]]).
- **One giant component** with every piece of state for a page. Every change re-renders all of it and the code is hard to follow. Split along responsibilities.
- **Trying to send data up by mutating a parent's object.** Pass a callback instead.

## Interview perspective

**"What problem does React solve?"** A strong answer names the sync problem: with imperative DOM code, every change must update every dependent part of the page by hand, and that grows badly. React lets you describe UI as a function of state and handles the updates. Mention reconciliation as *how* it stays efficient, but lead with the model.

**"Declarative vs imperative?"** Describe both with an example, then say what declarative gives you — fewer transitions to get right — and what it costs: render must be pure, and imperative work goes into refs and effects.

**"Explain one-way data flow."** Data goes down via props; children request changes via callbacks; each piece of state has one owner. Follow-up: "how do siblings share data?" — lift state to the common parent, or use context when the path is long.

**Trap:** saying React is fast "because of the virtual DOM". Hand-written targeted DOM updates are faster than any diff. React's benefit is that you get *acceptable* performance while writing simple declarative code ([[b4-virtual-dom-limitations]]).

```quiz
Q: In the thermostat example, how does clicking "Warmer" in `Controls` change the temperature shown by `Display`?
- [ ] `Controls` writes the new value into `Display`'s props
- [ ] `Controls` and `Display` share the same state variable
- [x] `Controls` calls a callback from the parent; the parent updates its state and passes the new value down to `Display`
- [ ] React's two-way binding syncs the button and the paragraph
> Only `Thermostat` owns `temperature`. The child reports an event through `onChange`, the owner updates state, and the new value flows down as a prop. Props are read-only, and siblings never share state directly — that is what one-way data flow means.
```

```quiz
Q: Why does the declarative `Counter` never show the warning when the count is 0, even after a reset?
- [ ] React hides warnings automatically when state resets
- [x] The warning is computed from `count` on every render, so there is no separate step that could be forgotten
- [ ] `setCount(0)` also clears all child elements
- [ ] The virtual DOM caches the correct output
> The output is a function of the current state. There is no "hide the warning" step to forget; the component returns no paragraph whenever `count <= 3`. The imperative version had to update the warning in every handler.
```

## Practice

1. Take the plain DOM counter above and add a reset button. Count the places you had to change. Then add the reset to the React version and compare.
2. Draw the component tree for a chat app screen: contact list, conversation, message input, header with unread count. Mark which component should own the list of messages and which should own the draft text, and explain why.
3. Write a `Rating` component that shows five stars and an `onRate(n)` callback, and a parent that owns the rating and shows "You rated n/5". Check that `Rating` never stores the chosen value itself.

## Quick revision {#quick-revision}

- React: a library for building UIs from components; `react` is the core, renderers like `react-dom` produce output. Not a full framework.
- Problem solved: keeping UI in sync with data. You describe UI for the current state; React computes DOM changes.
- Imperative = steps to change the screen; declarative = what the screen is for given data. Declarative scales with states, not transitions.
- Render must be pure: same input, same output, no side effects. Imperative work goes in refs and effects.
- Components: capitalised functions taking props and returning elements; split by responsibility, reuse and rate of change; define at module top level.
- Reuse via composition and custom hooks, never inheritance.
- One-way data flow: props go down, callbacks go up; every piece of state has one owner; siblings share by lifting state.
- Updates run in a render phase (compute and diff) and a commit phase (apply to DOM).

## Key takeaways {#key-takeaways}

- React's central idea is that UI is a function of state: you write what the screen should be, React makes the DOM match.
- Declarative code removes the "forgot to update that place" bug class because there is only one description of each state.
- Components bundle markup, logic and local state by feature, and compose into trees.
- Data flows down through read-only props; children ask for changes through callbacks, so every value has one owner you can find.
- The model has rules — pure rendering, no mutation, state in the right place — and most React bugs break one of them.
