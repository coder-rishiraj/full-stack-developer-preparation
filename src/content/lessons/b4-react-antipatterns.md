---
summary: React anti-patterns are habits that look reasonable, often work in a demo, and then cause stale screens, lost input, extra renders or crashes as an app grows. You will learn the five most common — mutating state, misusing effects, unstable keys, conditional hooks and excessive global state — why each breaks, and the idiomatic fix.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why mutating state or props stops React from updating the screen, and write immutable updates instead
  - Identify effects that should be derived values, event-handler code or a data library, and remove them
  - Debug list bugs caused by index or random keys and choose stable keys
  - Explain how React tracks hooks by call order and why hooks cannot be called conditionally
  - Decide when state belongs in a global store and when it should stay local, in the URL or in a server cache
---

## Introduction

An **anti-pattern** is a common solution that looks right but produces problems later. React has a handful that every team meets. They are dangerous for the same reason: **they often work at first**. A mutated array still renders the first time. An effect that copies props into state shows the right value on mount. A list keyed by index looks fine until someone deletes the first row. A hook inside an `if` runs perfectly until the condition flips.

This lesson covers five of them. Each is tied to a specific React rule, and each makes sense once you understand the mechanism behind the rule:

| Anti-pattern | React mechanism it fights |
|---|---|
| Direct state mutation | React detects changes by comparing references |
| Effect misuse | Effects run *after* render to synchronise with outside systems |
| Bad keys | Keys tell reconciliation which item is which |
| Conditional hooks | Hooks are identified by their call order |
| Excessive global state | Every subscriber re-renders when shared state changes; global state has no boundaries |

The goal is not to memorise a list of "don'ts". It is to understand the model well enough that the right code is the obvious code. Most of these anti-patterns are flagged by `eslint-plugin-react-hooks` and by [[b4-strict-mode]] in development; this lesson explains what those tools are protecting you from.

## Before you start

- **State and re-rendering** — [[b4-usestate]] and [[b4-render-triggers]].
- **Effects** — what `useEffect` does and when it runs. See [[b4-useeffect]].
- **Rendering lists** — `map` and the `key` prop. See [[b4-rendering-lists]] and [[b4-keys]].
- **Reconciliation** — how React compares old and new element trees. See [[b4-reconciliation]].
- **Context and global state** — see [[b4-context-api]] and [[b4-global-state]].

## The intuition

React works like a careful assistant who redraws a picture only when told something changed, and decides *what* changed by looking at labels rather than examining every detail. If you secretly scribble on the picture yourself (mutation), the assistant does not know to redraw it. If you swap the labels on two objects (bad keys), the assistant moves the wrong things. If you tell the assistant the steps in a different order each time (conditional hooks), they mix up which note belongs to which step. And if you put everything on one giant shared noticeboard (excessive global state), every person who reads the board has to re-check it whenever anything is pinned.

The analogy is useful because it puts the responsibility in the right place: React is fast precisely because it trusts these signals instead of checking everything. The anti-patterns are all ways of sending it wrong signals.

## Direct State Mutation {#b4-direct-state-mutation}

**Direct state mutation** means changing a state object or array in place — `items.push(x)`, `user.name = 'Ana'`, `items.sort()` — instead of creating a new value and passing it to the setter. It is the most common React bug for people coming from other frameworks, and it causes the screen to stop updating, or to update at the wrong time.

### Why React does not see the change

When you call a state setter, React compares the new value with the old one using `Object.is`. If they are the same, React may skip the re-render entirely. For objects and arrays, `Object.is` compares **references** — whether both names point to the same object in memory — not contents ([[b4-referential-equality]]).

```js title="Why mutation looks like 'no change'"
const items = ['milk'];

// Mutation: same array object, new contents.
const mutated = items;
mutated.push('eggs');
console.log('mutated:', Object.is(items, mutated), items);

// Immutable update: a new array object.
const copied = [...items, 'bread'];
console.log('copied:', Object.is(items, copied), copied);
```

```output
mutated: true [ 'milk', 'eggs' ]
copied: false [ 'milk', 'eggs', 'bread' ]
```

So this component does nothing visible when the button is clicked:

```tsx title="Mutation: the list does not update"
function ShoppingList() {
  const [items, setItems] = useState<string[]>(['milk']);
  function addEggs() {
    items.push('eggs');   // mutates the current state
    setItems(items);      // same reference: React bails out
  }
  return (
    <>
      <button onClick={addEggs}>Add eggs</button>
      <ul>{items.map((i) => <li key={i}>{i}</li>)}</ul>
    </>
  );
}
```

Worse, the bug is intermittent. If something else re-renders the component later — a parent update, another piece of state — the mutated array is rendered and "eggs" suddenly appears. Bugs that appear only after an unrelated action are a strong sign of mutation.

### The immutable fixes

Create a new value at every level you change:

```tsx title="Immutable updates for common cases"
// Add
setItems((prev) => [...prev, 'eggs']);
// Remove
setItems((prev) => prev.filter((i) => i !== 'milk'));
// Replace one item
setTodos((prev) => prev.map((t) => (t.id === id ? { ...t, done: true } : t)));
// Sort without mutating (ES2023)
setItems((prev) => prev.toSorted());
// Update a nested field
setUser((prev) => ({ ...prev, address: { ...prev.address, city: 'Lisbon' } }));
```

The functional form `setItems(prev => …)` also guarantees you build on the latest value when several updates are queued ([[b4-usestate-functional-updates]]). Methods that mutate (`push`, `pop`, `splice`, `sort`, `reverse`, assignment to an index or property) have non-mutating counterparts: spread, `filter`, `map`, `slice`, and the ES2023 methods `toSorted`, `toReversed`, `toSpliced` and `with`. More detail is in [[b4-update-state-arrays]] and [[b4-update-state-objects]].

### Shallow copies and shared nested objects

Spreading copies only one level. Here the outer array is new, but both arrays still share the same inner objects:

```js title="A shallow copy shares nested objects"
const todos = [{ id: 1, done: false }];
const next = [...todos];
next[0].done = true; // mutates the object both arrays share

console.log('outer changed:', !Object.is(todos, next));
console.log('original todo changed too:', todos[0].done);

const correct = todos.map((t) => (t.id === 1 ? { ...t, done: false } : t));
console.log('item replaced:', !Object.is(todos[0], correct[0]), correct[0]);
```

```output
outer changed: true
original todo changed too: true
item replaced: true { id: 1, done: false }
```

Mutating `next[0]` changed the "previous" state too, which breaks anything that compares old and new — `memo` components, the dependency arrays of effects, undo history and time-travel debugging. The rule is: **copy every object on the path from the root to the thing you change**, and nothing else. For deeply nested updates, the **Immer** library lets you write mutation-style code on a draft and produces correct new objects for you; Redux Toolkit uses Immer internally ([[b4-redux-toolkit]]).

### Mutating props and values during render

Props are read-only too ([[b4-props-immutability]]). A component that calls `props.items.sort()` reorders its parent's array — a side effect during render that can corrupt the parent's state and confuses the [[b4-react-compiler]], which assumes components are pure. Copy before transforming: `const sorted = props.items.toSorted(byName)`.

[[b4-strict-mode]] helps catch this: in development, React calls components twice, so a render that mutates something visible often shows doubled or inconsistent output.

## Effect Misuse {#b4-effect-misuse}

**Effect misuse** means using `useEffect` for work that is not synchronisation with an external system — most often to compute values from props or state, to respond to user events, or to chain state updates. Effects run *after* React has rendered and painted, so using them for this work causes extra renders, momentary wrong output and bugs that are hard to follow.

### What effects are for

An effect exists to **synchronise a component with something outside React**: a browser API, a network connection, a third-party widget, a subscription. "While this chat room component is on screen, stay connected to the room" is a perfect effect. The React documentation's guide "You Might Not Need an Effect" lists the cases where an effect is the wrong tool; the main ones follow ([[b4-when-not-effects]], [[b4-when-effects-needed]]).

### Mistake 1: deriving state in an effect

```tsx title="Anti-pattern: derived value stored via an effect"
function Cart({ items }: { items: Item[] }) {
  const [total, setTotal] = useState(0);
  useEffect(() => {
    setTotal(items.reduce((s, i) => s + i.price, 0));
  }, [items]);
  return <p>Total: {total}</p>;
}
```

Trace what happens when `items` changes. React renders `Cart` with the new items and the *old* total, commits that to the screen, runs the effect, which sets the new total, and renders again. That is two renders per change and a moment where the screen shows a total that does not match the items. The fix is to compute during render:

```tsx title="Fix: compute during render"
function Cart({ items }: { items: Item[] }) {
  const total = items.reduce((s, i) => s + i.price, 0);
  return <p>Total: {total}</p>;
}
```

If the calculation is genuinely expensive, wrap it in `useMemo` (or let the React Compiler memoize it). The principle: **if a value can be computed from props and state, it is not state** ([[b4-derived-state]], [[b4-avoid-redundant-state]]).

### Mistake 2: resetting state when a prop changes

```tsx title="Anti-pattern: resetting state in an effect"
function ProfileEditor({ userId }: { userId: string }) {
  const [draft, setDraft] = useState('');
  useEffect(() => { setDraft(''); }, [userId]); // render with stale draft, then reset
  // ...
}
```

The better tool is a **key**: `<ProfileEditor key={userId} userId={userId} />`. A different key makes React treat it as a different component, so all of its state starts fresh in the same render ([[b4-resetting-state]]).

### Mistake 3: event logic in effects

```tsx title="Anti-pattern: reacting to a state flag in an effect"
const [submitted, setSubmitted] = useState(false);
useEffect(() => {
  if (submitted) {
    post('/api/register', form);
    showToast('Registered');
  }
}, [submitted]);
```

Sending a registration happens *because the user clicked submit*, not because a component is displayed. Put it in the handler:

```tsx title="Fix: event logic in the event handler"
async function handleSubmit() {
  await post('/api/register', form);
  showToast('Registered');
}
```

Ask: **"Why does this code run?"** If the answer is "because the user did something", it belongs in an event handler. If it is "because the component is on screen", it may belong in an effect ([[b4-events-vs-effects]]). Effect-based event logic also misfires: in development Strict Mode the effect runs twice on mount, and if the flag is restored from storage the request fires again on every visit.

### Mistake 4: chains of effects

```tsx title="Anti-pattern: effects that set state that triggers effects"
useEffect(() => { if (card.gold) setGoldCount((c) => c + 1); }, [card]);
useEffect(() => { if (goldCount > 3) setRound((r) => r + 1); }, [goldCount]);
useEffect(() => { if (round > 5) setGameOver(true); }, [round]);
```

Each link causes another render, and the logic is spread across three places that run in sequence. Compute what you can during render and update all related state together in the event handler that started the chain.

### Mistake 5: fetching in raw effects without care

Fetching *is* synchronisation with an external system, so an effect is not wrong in principle. But a raw `fetch` in an effect needs cleanup to ignore stale responses ([[b4-effect-race-conditions]]), has no caching or deduplication, and often creates request waterfalls. Most production apps use a data library or framework loaders instead ([[b4-fetching-in-effects]], [[b4-effect-fetching-pitfalls]]). If you do fetch in an effect, at minimum ignore results after cleanup:

```tsx title="Minimum safe effect fetch"
useEffect(() => {
  let ignore = false;
  fetchUser(id).then((u) => { if (!ignore) setUser(u); });
  return () => { ignore = true; };
}, [id]);
```

### Mistake 6: lying about dependencies

Silencing the `react-hooks/exhaustive-deps` lint rule to stop an effect re-running hides bugs: the effect keeps reading the values from the render where it was created — a **stale closure** ([[b4-stale-closures]]). If an effect runs too often, change the code so it needs fewer dependencies (move objects inside the effect, use functional updates, or use `useEffectEvent` where your React version supports it) rather than leaving dependencies out ([[b4-effect-dependencies]]). Setting state unconditionally in an effect that depends on that state produces an infinite loop ([[b4-infinite-effect-loops]]).

## Bad Keys {#b4-bad-keys}

**Bad keys** are `key` values on list items that do not stay attached to the same item across renders — most commonly the array **index**, or a value generated during render such as `Math.random()` or `crypto.randomUUID()`. Keys are how React decides which rendered element corresponds to which item between renders; when the key does not follow the item, React preserves state and DOM for the wrong item, or throws it away needlessly.

### What keys do

When a list re-renders, React compares the new children with the old ones. Without keys it can only match by position: first with first, second with second. A **key** gives each child an identity: "the element with key `42` is the same as last time, even if it moved." React then keeps that child's component state and DOM node and moves them to the new position ([[b4-keys]], [[b4-stable-keys]]).

### Index keys: state follows the position, not the item

Keys equal to the index say "item at position 0 is always the same item". That is true only if the list never reorders, never has items inserted before the end and never has items removed. Here is a simulation of how React matches children by key, applied to a todo list where each row has an uncontrolled text input holding a note:

```js title="How keys decide which state survives (simulation)"
// Each rendered row keeps its own internal state (like an input's typed text),
// which React preserves for whichever new child has the same key.
function reconcile(prevRows, nextItems, keyOf) {
  const byKey = new Map(prevRows.map((r) => [r.key, r]));
  return nextItems.map((item, index) => {
    const key = keyOf(item, index);
    const prev = byKey.get(key);
    return { key, item, note: prev ? prev.note : '' }; // state kept if key matches
  });
}

const items = [{ id: 'a', text: 'Buy milk' }, { id: 'b', text: 'Call Sam' }];
const render = (keyOf) => {
  let rows = reconcile([], items, keyOf);
  rows[0].note = 'urgent';                       // user types a note on "Buy milk"
  rows = reconcile(rows, items.slice(1), keyOf); // user deletes "Buy milk"
  return rows.map((r) => `${r.item.text} [note: ${r.note || '-'}]`);
};

console.log('index keys:', render((_, i) => i));
console.log('id keys:   ', render((item) => item.id));
```

```output
index keys: [ 'Call Sam [note: urgent]' ]
id keys:    [ 'Call Sam [note: -]' ]
```

With index keys, deleting the first row means "Call Sam" now has key `0` — the key "Buy milk" used to have — so it inherits the note typed for "Buy milk". In a real app the same thing happens to input text, focus, checkbox state in uncontrolled inputs, animation state and any `useState` inside the row component. With ID keys, React knows key `a` is gone and key `b` is unchanged, so the right state survives ([[b4-index-key-danger]]).

Index keys are acceptable only when all of these hold: the list is static (never reordered, filtered or inserted into except at the end), items have no stable ID, and rows hold no state. React itself uses the index as the key when you provide none, and warns about missing keys in development, because omitting keys usually means one of those conditions will eventually fail.

### Random keys: no identity at all

```tsx title="Anti-pattern: a new key on every render"
{items.map((item) => <Row key={Math.random()} item={item} />)}
```

A key generated during render is different every time, so React concludes that every row is new: it unmounts all rows, destroys their state and DOM, and mounts fresh ones on each render. Inputs lose focus while typing, images reload and performance drops. `crypto.randomUUID()` in render has the same effect. If items lack IDs, assign them **once** when the data is created or loaded — for example when the user adds a todo — and store the ID with the item.

### Choosing good keys

- Use the ID from the data source: database ID, slug, SKU.
- If items are created on the client, generate an ID when creating them (`crypto.randomUUID()` in the event handler, not in render) and store it.
- Keys only need to be unique **among siblings**, not globally.
- Do not use values that can repeat or change, such as names or titles. Two items called "Untitled" would collide, and React warns about duplicate keys.
- The key goes on the outermost element returned from the `map` — on a `<Fragment key=…>` if you return several elements.

### Keys as a tool

Because a changed key means "this is a different component", keys are also a deliberate way to reset state: `<Editor key={documentId} />` gives each document a fresh editor ([[b4-keys-state-reset]]). This is the same mechanism that makes bad keys harmful, used intentionally.

## Conditional Hooks {#b4-conditional-hooks}

**Conditional hooks** means calling a hook only on some renders — inside an `if`, after an early `return`, inside a loop with a varying count, or in a callback. This breaks the **[[b4-rules-of-hooks]]**, which say hooks must be called at the top level of a component or custom hook, in the same order on every render. Breaking the rule makes React attach state to the wrong hook, which shows up as wrong values or a crash.

### How React identifies hooks

`useState` takes no name. So how does React know which state belongs to which call? **By order.** For each component instance, React keeps a list of hook slots. On the first render, each hook call appends a slot. On later renders, the first hook call reads slot 0, the second reads slot 1, and so on ([[b4-hook-call-order]]). This minimal re-implementation shows the mechanism and what goes wrong when a call is skipped:

```js title="Hooks are matched by call order (simplified model)"
let slots = [];
let cursor = 0;

function useState(initial) {
  const i = cursor++;
  if (!(i in slots)) slots[i] = initial;
  return [slots[i], (v) => { slots[i] = v; }];
}

function render(component, props) {
  cursor = 0;
  return component(props);
}

function Profile({ showNickname }) {
  const [name] = useState('Ada');
  if (showNickname) {
    const [nickname] = useState('Countess'); // conditional hook
  }
  const [theme] = useState('dark');
  return `name=${name} theme=${theme}`;
}

console.log(render(Profile, { showNickname: true }));  // slots: Ada, Countess, dark
console.log(render(Profile, { showNickname: false }));
```

```output
name=Ada theme=dark
name=Ada theme=Countess
```

Trace the two renders. On the first render the condition is true, so there are three calls: slot 0 holds `'Ada'`, slot 1 holds `'Countess'` and slot 2 holds `'dark'`, and `theme` correctly reads slot 2. On the second render the condition is false, so only two hooks run. The `theme` call is now the *second* call, reads slot 1 and receives `'Countess'`. Nothing threw an error; the component silently shows another hook's state.

Real React stores hooks as a linked list on the component's fiber rather than an array, but the matching is the same — by position. When it can detect that the number of hooks changed between renders, it throws "Rendered fewer hooks than expected" or "Rendered more hooks than during the previous render" in development; when the count is the same but the order changed, you get the silent mix-up shown above, often followed by a crash when a `useEffect` slot is read as a `useState` slot.

### The common shapes and their fixes

**Hook after an early return.**

```tsx title="Anti-pattern: hook after an early return"
function Order({ order }: { order?: Order }) {
  if (!order) return <p>No order</p>;
  const [expanded, setExpanded] = useState(false); // runs only when order exists
  // ...
}
```

Move every hook above the first return. Hooks may compute nothing useful when the data is missing; that is fine.

```tsx title="Fix: hooks first, then branches"
function Order({ order }: { order?: Order }) {
  const [expanded, setExpanded] = useState(false);
  if (!order) return <p>No order</p>;
  // ...
}
```

**Hook inside a condition.** Put the condition *inside* the hook instead:

```tsx title="Condition inside the effect, not around it"
// Wrong: if (isOnline) useEffect(() => connect(), []);
useEffect(() => {
  if (!isOnline) return;
  const conn = connect();
  return () => conn.close();
}, [isOnline]);
```

**Hooks in loops.** A loop over a list whose length changes calls a different number of hooks per render. Extract a child component for each item and call the hook inside it — each child instance has its own hook list.

**Hooks in callbacks or event handlers.** `onClick={() => useContext(X)}` is not a hook call during render. Read the context at the top of the component and use the value in the handler.

**Conditionally rendering a whole component is fine.** `{show && <Panel />}` does not break any rule: when `Panel` is not rendered, its instance and hook list do not exist; when it appears, it starts fresh. The rule is about the order *within* one component instance.

### The exception: `use`

React 19's `use` API ([[b4-use-hook]]) reads a promise or context and, unlike hooks, **may be called conditionally** and inside loops, because it does not occupy a hook slot. It still must be called during render, inside a component or hook — not in event handlers or after an `await` in a non-component function.

### Let the tooling enforce it

`eslint-plugin-react-hooks` has the rule `react-hooks/rules-of-hooks`, which reports conditional calls, calls after early returns and calls in loops or regular functions. It relies on the naming convention: a function whose name starts with `use` is treated as a hook, and one whose name starts with a capital letter as a component. That is why custom hooks must start with `use` ([[b4-custom-hooks]]) — otherwise the linter cannot check calls inside them.

## Excessive Global State {#b4-excessive-global-state}

**Excessive global state** means putting state in an app-wide store or top-level context when only a small part of the app uses it — form inputs, modal open flags, the current tab, copies of server data. It feels convenient because any component can read anything, but it removes the boundaries that keep an app understandable: every component can depend on and change every piece of state, and every change can re-render distant parts of the tree. The guidance for avoiding it is in [[b4-avoid-global-state]]; this section explains the costs and the alternatives.

### How it happens

A team adopts Redux, Zustand or a large context for the signed-in user and the cart — good reasons. Then, because the store is already there, someone adds `isCheckoutModalOpen`. Then the search input's text, so the header can clear it. Then the product list fetched from the API, with `loading` and `error` flags. A year later the store has a hundred fields, most used by one component each.

### The costs

**Re-render scope.** With React context, every consumer re-renders when the provider's value changes, whatever field it actually reads ([[b4-context-rerenders]]). Putting the search text in the same context as the user means every consumer of the user re-renders on every keystroke. Store libraries do better because components subscribe with **selectors** and re-render only when the selected value changes ([[b4-redux-selectors]]) — but only if every selector is written carefully. This simulation shows the difference between notifying every subscriber and notifying only those whose selected value changed:

```js title="Broadcast versus selector subscriptions"
function createStore(initial) {
  let state = initial;
  const subs = new Set();
  return {
    get: () => state,
    set(patch) {
      state = { ...state, ...patch };
      subs.forEach((fn) => fn());
    },
    subscribe(fn) { subs.add(fn); },
  };
}

function run(mode) {
  const store = createStore({ user: 'Ada', searchText: '', cartCount: 2 });
  const renders = { Header: 0, Cart: 0, Search: 0 };
  const reads = { Header: (s) => s.user, Cart: (s) => s.cartCount, Search: (s) => s.searchText };

  for (const [name, select] of Object.entries(reads)) {
    let last = select(store.get());
    store.subscribe(() => {
      const next = select(store.get());
      // Broadcast re-renders on any change (like one big context value);
      // selector mode only when this component's slice changed (like useSelector).
      if (mode === 'broadcast' || !Object.is(next, last)) renders[name]++;
      last = next;
    });
  }

  for (const ch of 'lamp') store.set({ searchText: store.get().searchText + ch });
  console.log(mode.padEnd(9), renders);
}

run('broadcast');
run('selector');
```

```output
broadcast { Header: 4, Cart: 4, Search: 4 }
selector  { Header: 0, Cart: 0, Search: 4 }
```

Typing four characters re-rendered the header and cart four times each in broadcast mode, though neither displays the search text. Selectors fix the re-render cost — but not the deeper costs below, which apply to any global store.

**No ownership.** If any component can call `setSearchText`, then when the search box shows the wrong text, any of them could be responsible. Local state has one owner and one place to look ([[b4-state-ownership]]).

**Lifetime mismatch.** Global state outlives the components that use it. A checkout form's values left in a global store are still there when the user starts a new checkout, unless someone remembers to reset them. Local state is cleaned up automatically when the component unmounts.

**Duplicated server data.** Copying API responses into a global store creates a second owner of server data, with hand-written `loading` and `error` flags, no deduplication and no refetching. That job belongs to a server cache ([[b4-tanstack-query]], [[b4-server-vs-client-state]]).

**Harder testing and reuse.** A component that reads five global fields needs the whole store set up in every test and cannot be reused in another context without it.

### Where state should go instead

| State | Better home |
|---|---|
| Input text, open/closed, hover, current step of a local wizard | `useState` in the component |
| Shared by a few nearby components | Lift to the closest common ancestor ([[b4-lifting-state]]) |
| Shared within one feature subtree | A context provider placed at that subtree, not the root |
| Filters, sort order, selected tab, page number | The URL ([[b4-url-state]]) |
| Data from the server | A server cache |
| Form values and validation | The form, or a form library ([[b4-form-state]]) |
| Signed-in user, theme, locale, feature flags, cart | Global store or root context — genuinely global |

A good test for global state: **would this value still make sense if every page were rebuilt from scratch?** The user, the theme and the cart would; a modal's open flag would not.

### When a global store is right

Global stores are the right tool for client state that many distant components read and change — a collaborative editor's document, a music player's queue, a complex cart with promotions. In those cases, keep the store disciplined: split it into slices owned by features, expose actions that express intent rather than raw setters, read through narrow selectors, and keep server data out. The trade-offs between Context, Redux and Zustand are in [[b4-context-redux-zustand]] and [[b4-state-management-tradeoffs]].

## How it works internally

All five anti-patterns are violations of assumptions that let React avoid work.

- **Bail-out by reference.** `setState` with an `Object.is`-equal value lets React skip rendering; `memo` skips a child when props are shallow-equal ([[b4-shallow-comparison]]). Mutation makes changed data look unchanged.
- **Render then commit then effects.** React renders (calls components), commits (updates the DOM), lets the browser paint and then runs `useEffect` callbacks ([[b4-rendering-lifecycle]]). State set inside an effect therefore always costs a second render after the user has already seen the first.
- **Keyed reconciliation.** Among siblings, React matches old and new children by key and type ([[b4-diffing]]). Same key and type means "update in place, keep state"; a new key means "unmount the old, mount a new one".
- **Hooks by position.** Each fiber stores its hooks as an ordered list; the n-th hook call during render reads the n-th entry.
- **Context propagation.** When a provider's value changes, React finds every consumer below it and schedules it to render, skipping `memo` checks on the way.

## In real systems

- Code review checklists and the React Compiler's validation both look for mutation of props and state; the compiler skips components that mutate, leaving them unoptimised.
- `eslint-plugin-react-hooks` (rules `rules-of-hooks` and `exhaustive-deps`) is part of virtually every serious React project's lint setup and catches conditional hooks and many effect dependency bugs automatically.
- Teams that migrated server data out of Redux into TanStack Query or SWR commonly report deleting large amounts of reducer, action and loading-flag code.
- Index-key bugs often surface as "the wrong row stays selected after I delete one" or "my input text jumped to another row" in bug trackers.

## Trade-offs and alternatives

None of these rules is arbitrary, and most have narrow legitimate exceptions:

| Rule | Legitimate exception |
|---|---|
| Never mutate state | Refs (`useRef`) are deliberately mutable; Immer lets you write mutation-style code safely |
| Avoid effects for derived data | Synchronising with real external systems (subscriptions, DOM APIs, widgets) |
| Avoid index keys | Static lists with no per-row state and no reordering |
| Never call hooks conditionally | `use` may be called conditionally |
| Avoid global state | Genuinely app-wide client state |

The cost of following the rules is a little more code: spreading objects, extracting a row component to call a hook per item, writing a key-generation step when items are created. The cost of breaking them is bugs that appear far from their cause.

## Common mistakes

**Calling the setter with the same mutated object and expecting a render.** React compares references. Build a new object or array.

**Thinking spread is a deep copy.** `[...todos]` copies the array, not the todo objects. Copy every level you change.

**Adding an effect to "keep two pieces of state in sync".** If one can be computed from the other, compute it during render and delete the second piece of state.

**Using index keys for lists that can be sorted, filtered or edited.** Use stable IDs from the data or generated at creation time.

**Generating keys during render.** `key={crypto.randomUUID()}` remounts every row every render.

**Moving a hook below an early return during a refactor.** Keep all hooks at the top, before any `return`.

**Putting every new piece of state in the global store "because it is there".** Start local; promote only when distant components truly share it.

## Interview perspective

**"Why must React state be immutable?"** React decides whether to re-render, and `memo` decides whether to skip, by comparing references with `Object.is`. Mutation keeps the reference, so the change is invisible; it also corrupts previous state used by comparisons, undo and concurrent rendering.

**"When should you not use `useEffect`?"** For values computed from props or state (compute during render), for responding to user events (use handlers), for resetting state on prop change (use a key), and usually for data fetching (use a data library or loaders). Effects are for synchronising with external systems.

**"Why is using the index as a key a problem?"** Keys identify items across renders. With index keys, removing or reordering items shifts keys onto different items, so component state, DOM state and focus attach to the wrong rows.

**"Why can't hooks be called conditionally?"** React identifies hooks by call order within a component. A skipped call shifts every later hook onto another hook's stored state. React 19's `use` is the exception because it does not occupy a hook slot.

**Follow-up: "Context or Redux for global state?"** Neither until the state is truly global. For server data, a server cache. For truly global client state with frequent updates and many readers, a store with selectors avoids context's re-render-all behaviour.

```quiz
Q: A component runs `items.push(newItem); setItems(items);`. What happens?
- [ ] The list updates normally
- [x] React sees the same array reference and may skip the re-render, so the new item may not appear
- [ ] React throws an error about mutation
> `Object.is(items, items)` is true, so React treats the update as "no change". The pushed item appears only if something else causes a render later, which makes the bug intermittent. `setItems(prev => [...prev, newItem])` creates a new array React can detect.
```

```quiz
Q: A list of editable rows uses `key={index}`. The user types into the first row's input and then deletes the first row. What does the user see?
- [x] The typed text now appears in the row that moved up into the first position
- [ ] The typed text disappears along with the deleted row
- [ ] React throws a duplicate-key warning
> After deletion, the former second row is now at index 0 and receives key `0`, so React reuses the first row's component state and DOM input for it. With stable ID keys, React would remove the deleted row's component and keep the others' state attached to the right items.
```

```quiz
Q: Which effect is a legitimate use of `useEffect`?
- [ ] Setting `fullName` state whenever `firstName` or `lastName` changes
- [ ] Sending an analytics event when a "submitted" flag becomes true after a click
- [x] Subscribing to `window` resize events while the component is mounted, and unsubscribing in cleanup
> Resizing is an external system the component must stay synchronised with while it is on screen, which is exactly what effects are for. `fullName` can be computed during render, and the analytics event is caused by a click, so it belongs in the click handler.
```

## Practice

1. Find every `push`, `splice`, `sort` and direct property assignment on state in a project and rewrite each as an immutable update. Use `toSorted` where you sort.
2. Search for effects whose only job is calling a setter. For each, decide whether the value can be derived during render, belongs in an event handler or should reset with a key.
3. Build a list of rows with an uncontrolled `<input>` in each and a "remove first" button. Observe the bug with `key={index}`, then fix it with IDs generated when items are created.
4. Extend the hook-order simulation so `render` throws when the number of hook calls differs from the previous render, mimicking React's development check.
5. Audit a global store: list each field, which components read and write it, and propose a new home for each field using the table above.

## Quick revision {#quick-revision}

- **Mutation**: React compares with `Object.is`; mutated objects keep their reference, so updates are skipped or appear late. Copy every level you change; use spread, `map`, `filter`, `toSorted`, `with`, or Immer. Never mutate props.
- **Effect misuse**: effects synchronise with external systems. Derived values → compute in render (`useMemo` if expensive). Reset on prop change → `key`. User-caused logic → event handlers. Avoid effect chains. Fetch with a data library or with cleanup. Don't lie about dependencies.
- **Bad keys**: keys give list items identity. Index keys move state to the wrong item on insert/delete/reorder; random keys remount everything every render. Use stable IDs, unique among siblings, created with the data.
- **Conditional hooks**: hooks are matched by call order. No hooks in conditions, loops, callbacks or after early returns; put conditions inside hooks; extract components for per-item hooks. `use` is the exception. Enforce with `react-hooks/rules-of-hooks`.
- **Excessive global state**: costs re-render scope (context re-renders all consumers), ownership, lifetime and testability. Keep local state local, shareable view state in the URL, server data in a server cache; reserve global stores for truly global client state, with selectors and intent-based actions.

## Key takeaways {#key-takeaways}

- Each anti-pattern breaks an assumption React relies on to avoid work: reference equality, render-then-effect order, keyed identity, hook order or scoped state.
- Many of them work in a quick test and fail later, so understanding the mechanism matters more than memorising rules.
- Immutable updates, derived values, stable keys and top-level hooks are the default, idiomatic React.
- Global state should be the exception for genuinely global facts, not the default home for every value.
- Lint rules and Strict Mode catch many of these early; keep them on and treat their warnings as bugs.
