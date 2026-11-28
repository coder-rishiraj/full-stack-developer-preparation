---
summary: A component boundary is a deliberate line that decides what a piece of UI owns — its state, its effects, its data and its failures — and what it is allowed to know about. You will learn how to draw those lines in a growing React codebase so that changes stay local, re-renders stay small and code stays easy to move and test.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what a component boundary is and the three things it controls — ownership, re-render scope and failure scope
  - Organise a codebase by feature and decide what belongs in a shared folder
  - Separate data-and-effects code from presentational UI, using containers or custom hooks
  - Choose where a piece of state should live by finding its owner
  - Design module dependencies that point in one direction and enforce that rule with tooling
---

## Introduction

A small React app grows in a predictable way. At first there is one `App` component with a few children. Then a second page arrives, then a shopping cart, then user settings. Each feature borrows a little state from the top of the tree, adds an effect to some component that happened to be nearby, and imports helpers from wherever they were first written. A year later, changing the checkout button breaks the profile page, typing into a search box re-renders the whole app, and nobody is sure which component is allowed to change the cart.

None of those problems is caused by a bad line of code. They are caused by **missing boundaries**. A **component boundary** is a deliberate decision about where one unit of UI ends and another begins — and, more importantly, about what each unit **owns** (its state, effects and data), what it **exposes** (props, a hook's return value, a module's exports) and what it is **allowed to depend on**.

Good boundaries give you three concrete benefits:

- **Change stays local.** If the cart owns cart state and nothing else reaches into it, a change to the cart cannot break the profile page.
- **Re-renders stay small.** React re-renders the component whose state changed and, by default, everything below it. State that lives low in the tree causes small re-renders.
- **Failures stay contained.** An [[b4-error-boundaries|error boundary]] or [[b4-suspense-boundaries|Suspense boundary]] placed around a feature means a crash or a slow request affects that feature, not the page.

This lesson teaches the five decisions that create those boundaries: how to organise files by feature, how to separate data logic from presentation, how to package logic in custom hooks, where state should live, and which direction dependencies are allowed to point. The sibling lessons [[b4-production-ui-architecture]] and [[b4-large-react-apps]] build on these ideas for data layers, monitoring and scale.

## Before you start

- **Components and props** — how data flows from parent to child. See [[b4-props]] and [[b4-one-way-data-flow]].
- **State and re-rendering** — that setting state re-renders the owning component and its subtree. See [[b4-usestate]] and [[b4-why-rerenders]].
- **Lifting state** — moving state to a common parent so siblings can share it. See [[b4-lifting-state]].
- **Custom hooks** — functions starting with `use` that call other hooks. See [[b4-custom-hooks]].
- **Context** — passing values down without props. See [[b4-context-api]].

## The intuition

Think of a large office building. Each department has its own floor, its own filing cabinets and its own manager. Accounting does not walk into Engineering and rearrange their files; it sends a request through a defined channel. Shared services — the lobby, the lifts, the mailroom — serve every department but know nothing about any department's work.

A well-structured React app looks the same. Each **feature** (cart, search, profile) is a department with its own folder, state and data fetching. Shared UI components (buttons, modals, inputs) are the lobby: everyone uses them, and they know nothing about carts or users. Features talk to each other through small public interfaces, not by reaching into each other's internals.

The analogy stops working in one place: in a building, departments are fixed. In code, boundaries should move as the app changes. A piece of state that only one component needed last month may need to be shared next month. Good boundaries are not about predicting the future; they are about making the next move cheap.

## What a boundary controls

Before the five techniques, it helps to name precisely what a boundary decides. There are three separate things, and confusing them is the source of most bad advice.

**Ownership** answers "who is allowed to change this?" If `CartProvider` owns the cart items, then only code inside the cart feature calls `setItems`. Everyone else asks through an exposed function such as `addItem(product)`. Ownership is about correctness: one owner means one place to look when the cart is wrong.

**Re-render scope** answers "what re-renders when this changes?" When a component's state changes, React calls that component again and, unless a child is memoized, calls every child below it too ([[b4-render-triggers]]). The position of state in the tree therefore decides the size of each re-render.

**Failure and loading scope** answers "what disappears when this breaks or waits?" A component that throws during render takes down everything up to the nearest error boundary. A component that suspends shows the nearest Suspense fallback. Where you place those boundaries decides how much of the screen a single failure or slow request affects.

These three often line up — a feature folder usually owns its state, sits in its own subtree and gets its own error boundary — but not always. A theme value may be *owned* at the root but only *read* in a few leaves. Keep the three questions separate and the right answer is usually obvious.

```mermaid title="Boundaries in a typical page"
flowchart TB
  App["App shell: router, auth, theme"] --> Page["ProductPage (route)"]
  Page --> EB1["ErrorBoundary + Suspense"]
  Page --> EB2["ErrorBoundary + Suspense"]
  EB1 --> Details["features/product: ProductDetails"]
  EB2 --> Reviews["features/reviews: ReviewList"]
  Details --> Button["shared/ui: Button"]
  Reviews --> Button
```

In this picture, `ProductDetails` and `ReviewList` are separate features. If the reviews request fails, only the reviews panel shows an error. Both use the shared `Button`, but `Button` knows nothing about products or reviews.

## Feature-Based Organization {#b4-feature-organization}

**Feature-based organization** means grouping files by *what part of the product they implement* — cart, checkout, search — rather than by *what kind of file they are* — components, hooks, utilities. It is the folder-level form of a component boundary: everything a feature needs lives together, and the folder itself shows what the feature owns.

### The problem with type-based folders

Most React projects start with folders named after file types:

```text
src/
  components/   CartItem.tsx  ProductCard.tsx  UserAvatar.tsx  ... 80 more
  hooks/        useCart.ts  useProducts.ts  useUser.ts
  services/     cartApi.ts  productApi.ts  userApi.ts
  utils/        formatPrice.ts  validateEmail.ts
```

This feels tidy with ten files. With three hundred it fails in two ways. First, working on one feature means opening four folders: to change how the cart works you touch `components/CartItem.tsx`, `hooks/useCart.ts`, `services/cartApi.ts` and maybe `utils/formatPrice.ts`. Second, nothing tells you what is private. Any component can import `useCart`, so over time the profile page starts reading cart internals, and the cart can no longer change freely.

### Organising by feature

The alternative groups by product area:

```text
src/
  app/                 routes, providers, app shell
  features/
    cart/
      components/      CartDrawer.tsx  CartItem.tsx
      hooks/           useCart.ts
      api.ts           fetchCart, addToCart
      types.ts
      index.ts         the feature's public interface
    search/
    profile/
  shared/
    ui/                Button.tsx  Modal.tsx  Spinner.tsx
    lib/               formatPrice.ts  http.ts
```

Now the cart feature is one folder. Deleting the feature means deleting that folder. A new engineer looking for "how search works" opens `features/search`. And the folder itself becomes a natural place for the other boundaries in this lesson — the feature owns its state, its data layer and its error boundary.

### The public interface

The `index.ts` file is what turns a folder into a boundary. It re-exports only what other parts of the app may use:

```ts title="features/cart/index.ts"
export { CartDrawer } from './components/CartDrawer';
export { CartButton } from './components/CartButton';
export { useCartCount } from './hooks/useCartCount';
// useCart, CartItem and api.ts stay private to the feature.
```

Other code imports from `@/features/cart`, never from `@/features/cart/hooks/useCart`. If the cart team later replaces its state library, nothing outside the folder changes, because nothing outside the folder could see it. This is the same idea as `private` fields in a class, applied at folder level. A lint rule (covered under dependency direction below) can enforce it so the rule does not depend on discipline.

One caution: **barrel files** that re-export everything can hurt build performance and tree-shaking in some bundlers, and a barrel that imports a heavy module pulls it into every consumer. Keep feature `index.ts` files small and explicit, and do not create a single giant `src/index.ts` that re-exports the whole app.

### What goes in `shared`

The `shared` folder holds code with **no knowledge of any feature**: design-system components, an HTTP client, date formatting. The test is simple: could this file be copied into a different product unchanged? A `Button` passes. A `PriceTag` that reads the user's currency from the profile feature does not — it belongs to a feature, or it should receive the currency as a prop.

A common mistake is moving code to `shared` the moment a second feature needs it. Sometimes that is right. Often the better move is to keep it in the owning feature and export it through the public interface. Code in `shared` must stay generic forever; code exported from a feature can keep feature knowledge.

### How far to take it

Feature folders scale down well: a five-file app can start with them and lose nothing. The point where they become essential is when more than one person or team works in the code at once, because the folder boundary is also an ownership boundary — a `CODEOWNERS` entry can make the cart team review every change to `features/cart/`. Popular published conventions such as **Feature-Sliced Design** formalise this further with named layers (`app`, `pages`, `widgets`, `features`, `entities`, `shared`); you do not need the full convention to get most of the benefit.

## Container / UI Separation {#b4-container-ui-separation}

**Container / UI separation** splits a component into two parts: a **container** that knows *where data comes from* — it fetches, subscribes, reads context and handles events that change the outside world — and a **UI component** (also called presentational) that knows only *how to show data* it receives as props. The boundary between them is the props interface.

The pattern is older than hooks; it was popularised in 2015 when class components were the only way to hold state. The broader history is in [[b4-container-presentational]]. With hooks, the container is often replaced by a custom hook, but the underlying boundary — data on one side, rendering on the other — is still one of the most useful lines you can draw.

### A component that mixes both

```tsx title="OrderHistory.tsx (mixed)"
function OrderHistory() {
  const [orders, setOrders] = useState<Order[] | null>(null);
  const [error, setError] = useState<Error | null>(null);

  useEffect(() => {
    let ignore = false;
    fetch('/api/orders')
      .then((r) => r.json())
      .then((data) => { if (!ignore) setOrders(data); })
      .catch((e) => { if (!ignore) setError(e); });
    return () => { ignore = true; };
  }, []);

  if (error) return <p role="alert">Could not load orders.</p>;
  if (!orders) return <p>Loading…</p>;
  return (
    <ul>
      {orders.map((o) => (
        <li key={o.id}>{o.date}: {o.total}</li>
      ))}
    </ul>
  );
}
```

This works, but it has three costs. To see what the list looks like with zero orders, you need a network mock. To reuse the list in an admin page that gets orders from somewhere else, you must copy it. And a designer reading the file has to skip past fetching logic to find the markup.

### Splitting it

```tsx title="OrderHistory split into two"
type OrderListProps = { orders: Order[] };

// UI: pure function of props. No fetching, no context.
function OrderList({ orders }: OrderListProps) {
  if (orders.length === 0) return <p>No orders yet.</p>;
  return (
    <ul>
      {orders.map((o) => (
        <li key={o.id}>{o.date}: {o.total}</li>
      ))}
    </ul>
  );
}

// Container: knows where orders come from and how loading/errors look.
function OrderHistory() {
  const { data, error, isPending } = useOrders();
  if (error) return <p role="alert">Could not load orders.</p>;
  if (isPending) return <p>Loading…</p>;
  return <OrderList orders={data} />;
}
```

`OrderList` can now be rendered in a test, in Storybook or in the admin page with any array you give it. `OrderHistory` is a few lines of wiring. The fetching logic moved into `useOrders`, which is the subject of the next section.

Here is a runnable version that shows the payoff: the UI component renders with plain data, no network involved.

```jsx title="OrderList renders from props alone"
import { renderToString } from 'react-dom/server';

function OrderList({ orders }) {
  if (orders.length === 0) return <p>No orders yet.</p>;
  return (
    <ul>
      {orders.map((o) => <li key={o.id}>{o.date}: {o.total}</li>)}
    </ul>
  );
}

console.log(renderToString(<OrderList orders={[]} />));
console.log(renderToString(
  <OrderList orders={[{ id: 1, date: '2026-03-01', total: '$40' }]} />
));
```

```output
<p>No orders yet.</p>
<ul><li>2026-03-01<!-- -->: <!-- -->$40</li></ul>
```

The `<!-- -->` comments are how React's server renderer separates adjacent text nodes so the client can hydrate them correctly; they are not part of what the user sees.

### What belongs on which side

| Concern | Container (or hook) | UI component |
|---|---|---|
| Fetching, caching, subscriptions | Yes | No |
| Reading feature context or a store | Yes | Rarely — prefer props |
| Deciding loading / error / empty branches | Usually | The *look* of each state |
| Local UI state (is this menu open, hover) | No | Yes |
| Markup, styling, accessibility attributes | No | Yes |

Note the last-but-one row: **UI components may have state**. A dropdown's open/closed flag is presentation, not data, and lifting it into a container only adds props. The split is between *outside-world* concerns and *rendering* concerns, not between stateful and stateless.

### When not to split

Splitting a twelve-line component into two files adds indirection without benefit. Split when one of these is true: the UI needs to be shown with different data sources, you want to test or preview the UI with fixtures, or the data logic is large enough to hide the markup. In modern React the split often happens *inside one file* — a hook call at the top and pure JSX below — and that is enough.

With [[b4-server-components]] the same boundary appears at a new level: an async Server Component fetches data and passes it as props to a Client Component that handles interaction. The Server Component is the container; the Client Component is the UI.

## Custom-Hook Architecture {#b4-custom-hook-architecture}

**Custom-hook architecture** means deliberately putting a feature's logic — data access, state transitions, subscriptions, derived values — into custom hooks with a small, stable return value, so that components only render. A custom hook is a function whose name starts with `use` and that calls other hooks; the basics are in [[b4-custom-hooks]] and design advice in [[b4-designing-custom-hooks]]. This section is about using hooks as an *architectural boundary*.

### Hooks as a feature's internal API

A hook is a contract. Components call `useCart()` and get back `{ items, total, addItem, removeItem }`. They do not know whether the cart lives in `useReducer`, Zustand, a server cache or `localStorage`. That is the same encapsulation the feature's `index.ts` gives at folder level, applied at the level of a single piece of logic.

```tsx title="features/cart/hooks/useCart.ts"
export function useCart() {
  const [state, dispatch] = useReducer(cartReducer, initialCart);
  const addItem = useCallback(
    (product: Product) => dispatch({ type: 'add', product }), []);
  const removeItem = useCallback(
    (id: string) => dispatch({ type: 'remove', id }), []);
  const total = state.items.reduce((sum, i) => sum + i.price * i.qty, 0);
  return { items: state.items, total, addItem, removeItem };
}
```

The return value exposes *intent* (`addItem`) rather than *mechanism* (`dispatch`). If the team later moves the cart to a server-backed store, `addItem` changes inside; every caller stays the same.

### Layering: pure logic under the hook

The most testable shape puts the real rules in **plain functions** with no React at all, and keeps the hook as a thin adapter. The reducer below is ordinary JavaScript; you can run and test it in Node:

```js title="cartReducer.js — pure logic, no React"
const initialCart = { items: [] };

function cartReducer(state, action) {
  switch (action.type) {
    case 'add': {
      const existing = state.items.find((i) => i.id === action.product.id);
      if (existing) {
        return {
          items: state.items.map((i) =>
            i.id === existing.id ? { ...i, qty: i.qty + 1 } : i),
        };
      }
      return { items: [...state.items, { ...action.product, qty: 1 }] };
    }
    case 'remove':
      return { items: state.items.filter((i) => i.id !== action.id) };
    default:
      return state;
  }
}

const pen = { id: 'p1', name: 'Pen', price: 2 };
let s = cartReducer(initialCart, { type: 'add', product: pen });
s = cartReducer(s, { type: 'add', product: pen });
console.log(s.items);
s = cartReducer(s, { type: 'remove', id: 'p1' });
console.log(s.items, s === initialCart);
```

```output
[ { id: 'p1', name: 'Pen', price: 2, qty: 2 } ]
[] false
```

Three layers now exist, each with one job: the **pure function** holds business rules and is tested with plain assertions; the **hook** connects those rules to React state; the **component** renders. Bugs in pricing logic are found by fast unit tests, not by clicking through the UI. Note that `remove` returns a new object even when the result is empty — the reducer never mutates, which is what lets React detect the change (see [[b4-react-antipatterns]]).

### Composing hooks

Hooks compose: a page-level hook can call several feature hooks and combine them.

```tsx title="Composing feature hooks"
function useCheckoutSummary() {
  const { items, total } = useCart();
  const { data: shipping } = useShippingQuote(items);
  const discount = useDiscount(total);
  return { items, total: total - discount + (shipping?.price ?? 0) };
}
```

Composition is powerful, but each call creates its own state. Two components that each call `useCart()` above get **two separate carts**, because a custom hook shares *logic*, not *state*. When several components need the same cart, the state must live in one owner — a context provider, an external store or a server cache — and the hook reads from it. This is the most common misunderstanding about custom hooks, and it leads directly to the next section.

### Hook design rules that keep boundaries clean

- **Return the smallest useful surface.** Every returned field is something callers can depend on. Return `addItem`, not `setItems`.
- **Keep return values stable when they can be.** Wrap returned functions in `useCallback` (or rely on the [[b4-react-compiler]]) so memoized children and effect dependencies do not change every render.
- **One concern per hook.** `useCartAndUserAndTheme` is three hooks pretending to be one.
- **Do not hide effects that surprise callers.** A hook named `useProduct` that also writes analytics events is doing something its name does not promise.
- **Hooks follow the [[b4-rules-of-hooks]].** They run in the same order every render, so they cannot be called conditionally.

## State Ownership {#b4-state-ownership}

**State ownership** is the decision about *which single component (or store) holds a piece of state and is responsible for changing it*. Every piece of state should have exactly one owner; everyone else either receives the value as a prop or reads it through a channel the owner provides. The related placement guidelines are covered in [[b4-state-placement]] and [[b4-state-colocation]]; here the focus is on finding the owner and keeping ownership clear.

### Finding the owner

The rule usually quoted is **"as low as possible, as high as necessary"**. Concretely:

1. List every component that *reads* the state.
2. List every component that *changes* it.
3. The owner is the closest common ancestor of all of them.

If only a search box reads and writes the query text, the search box owns it. If a results list also needs the query, the owner moves up to the nearest component containing both. If a header on every page shows the cart count, the cart state is owned at (or near) the app root — usually in a provider.

Placing state too high has a measurable cost. Here is a search page where the query lives at the page level:

```tsx title="Query owned too high"
function SearchPage() {
  const [query, setQuery] = useState('');
  return (
    <>
      <SearchBox value={query} onChange={setQuery} />
      <Filters />            {/* re-renders on every keystroke */}
      <Recommendations />    {/* re-renders on every keystroke */}
      <Results query={query} />
    </>
  );
}
```

Every keystroke re-renders `Filters` and `Recommendations`, which do not use the query. If both are cheap, this does not matter. If `Recommendations` renders a large grid, typing feels slow. Moving `query` and the two components that need it into their own component shrinks the re-render to exactly the parts that care:

```tsx title="Query owned by the components that use it"
function SearchPage() {
  return (
    <>
      <QuerySection />       {/* owns query; renders SearchBox + Results */}
      <Filters />
      <Recommendations />
    </>
  );
}
```

That restructuring — moving state *down* into a smaller component — is often a better fix than adding `memo`, because it removes the re-render rather than skipping it.

### Kinds of state and their natural owners

Not all state belongs in React component state. Asking "what kind of state is this?" often decides the owner immediately ([[b4-state-kinds]]):

| Kind | Example | Natural owner |
|---|---|---|
| Local UI state | Menu open, input text | The component using it |
| Shared client state | Cart contents, wizard step | Nearest common ancestor, or a context/store |
| Server state | Products, orders | A server cache such as [[b4-tanstack-query]] |
| URL state | Current page, filters, selected tab | The URL ([[b4-url-state]]) |
| Form state | Field values, errors, touched | The form, or a form library |

**Server state** deserves special mention. Data fetched from an API is owned by the server; the client only holds a cached copy. Copying it into `useState` or a global store creates a second owner, and the two drift apart. A server-cache library keeps one cached copy, refetches it and shares it among components — the owner is the cache, keyed by the request ([[b4-server-vs-client-state]]).

**URL state** is the right owner for anything a user might want to bookmark, share or restore with the back button. If filter values live in `useState`, refreshing the page loses them.

### One owner, many readers

Ownership breaks when the same fact is stored twice. Typical forms:

- **Copying props into state.** `const [name, setName] = useState(props.user.name)` makes the child a second owner; when the parent's user changes, the child keeps the old name. Either read the prop directly or, if the child truly needs an editable draft, reset it with a `key` ([[b4-resetting-state]]).
- **Storing derived values.** Keeping `total` in state alongside `items` means two owners of one fact. Compute `total` during render instead ([[b4-derived-state]]).
- **Mirroring server data into a global store.** Two caches, two truths.

When a child needs to change state it does not own, the owner passes down a function. That function should express intent — `onAddToCart(product)` — rather than hand over the setter. Passing `setItems` down lets any descendant rewrite the whole cart, which is ownership in name only.

### When ownership must move

State moves up when a new component needs it and down when the last distant reader goes away. Both moves are cheap if components receive values through props or hooks, and expensive if many components reach into a global store directly. That is one reason to resist putting state in a global store "in case" it is needed elsewhere — see [[b4-react-antipatterns]] for the cost.

## Dependency Direction {#b4-dependency-direction}

**Dependency direction** is the rule about *which modules may import which*. In a healthy codebase, imports point in one direction — from specific, frequently changing code toward general, stable code — and never the other way. When they point both ways, every module is connected to every other, and a change anywhere can break anything.

### The layering

A typical React app has layers like these, where an arrow means "may import":

```mermaid title="Allowed import directions"
flowchart LR
  app["app: routes, providers"] --> features["features/*"]
  features --> shared["shared: ui, lib"]
  app --> shared
```

- `app` (routes, providers, layout) may import from features and shared.
- Each `features/x` may import from `shared`, and from another feature only through that feature's public `index.ts` — and many teams forbid feature-to-feature imports entirely.
- `shared` imports from nothing in the app. A `Button` that imports from `features/cart` has inverted the arrow.

The direction follows *stability*. `shared/ui/Button` is used everywhere, so it must change rarely and carefully. If it depended on a feature, every change to that feature could ripple into every button on the site. Making general code depend on specific code is called a **dependency inversion violation**, and in practice it shows up as circular imports and as "I changed the cart and the login page broke".

### Inverting with props and composition

What if a shared component genuinely needs something feature-specific — for example a shared `PageHeader` that should show the cart button? Do not import the cart into `PageHeader`. Pass it in:

```tsx title="Shared component receives feature content as a prop"
// shared/ui/PageHeader.tsx — knows nothing about the cart
function PageHeader({ actions }: { actions?: React.ReactNode }) {
  return (
    <header className="page-header">
      <Logo />
      <div className="actions">{actions}</div>
    </header>
  );
}

// app/layout.tsx — the app layer wires features into shared UI
<PageHeader actions={<CartButton />} />
```

The dependency now points the right way: the `app` layer knows about both the cart and the header; the header knows about neither. This is **composition** ([[b4-components-as-props]], [[b4-children-prop]]) used as an architecture tool. The same trick works for logic: a shared `DataTable` accepts an `onRowClick` callback rather than importing navigation logic.

When two features truly need to communicate — say, adding to the cart from a product page — options in order of preference are: let the `app` or page layer compose them and pass callbacks; expose a function through the cart's public interface; or share state through a provider both read. Reaching into another feature's internal files is never one of them.

### Detecting cycles

A **circular dependency** — `a.ts` imports `b.ts`, which imports `a.ts` — is the clearest sign of a direction problem. ES modules allow cycles, but the order in which modules evaluate then decides whether an import is defined yet. The failure looks like this:

```js title="What a cycle does at runtime (simulated)"
// Simulates two ES modules that import each other.
// cart.js runs first and needs pricing; pricing needs cart's TAX_RATE.
const modules = {};

function loadPricing() {
  modules.pricing = {};
  // pricing reads cart.TAX_RATE while cart is still mid-evaluation
  const rate = modules.cart.TAX_RATE;
  modules.pricing.withTax = (n) => n * (1 + rate);
}

function loadCart() {
  modules.cart = {};
  loadPricing(); // cart imports pricing before defining TAX_RATE
  modules.cart.TAX_RATE = 0.2;
}

loadCart();
console.log(modules.pricing.withTax(100));
```

```output
NaN
```

The simulation mirrors what happens with CommonJS cycles, where a module sees another's partly filled `exports`. With real ES modules and `const`, reading the binding too early throws a `ReferenceError` instead (the binding is in its temporal dead zone). Either way, behaviour depends on which file happened to load first — the kind of bug that appears only after an unrelated import is added. The fix is structural: move `TAX_RATE` into a module both can import (here, `shared/lib/tax.ts`), so the arrows point one way.

### Enforcing the rule

Conventions decay unless a tool checks them. Common options:

- **ESLint `no-restricted-imports`** (built into ESLint) can forbid patterns such as `@/features/*/*` so that only feature index files are importable.
- **`eslint-plugin-import`** offers `import/no-cycle` and `import/no-restricted-paths`, which can forbid `shared` from importing `features`.
- **`eslint-plugin-boundaries`** and **dependency-cruiser** describe the layer rules declaratively and fail CI on violations.
- **Monorepo tools** such as Nx enforce boundaries between packages with tags.

```js title="eslint.config.js (excerpt)"
export default [
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': ['error', {
        patterns: [{
          group: ['@/features/*/*'],
          message: 'Import from the feature index, e.g. @/features/cart',
        }],
      }],
    },
  },
];
```

Once the rule runs in CI, the boundary is no longer a matter of memory or code review.

## How it works internally

Two React mechanisms make boundaries matter at runtime.

**Re-rendering follows the tree.** When `setState` runs, React schedules a render of that component. During the render phase it calls the component, compares the returned elements with the previous ones ([[b4-reconciliation]]) and recurses into children. A child is skipped only if React can prove nothing changed — for example a `memo` component whose props are shallow-equal, or the same element object returned as before (which is why passing `children` from above avoids re-rendering them). Placing state low therefore limits the work at the source, before memoization is needed.

**Context consumers re-render on value change.** Every component that calls `useContext(C)` re-renders when the provider's `value` changes by `Object.is`, regardless of `memo` in between. A single context holding `{ user, theme, cart }` therefore re-renders every consumer when any one field changes. Splitting contexts by update frequency, or splitting state from dispatch, keeps that scope small ([[b4-splitting-contexts]], [[b4-context-rerenders]]).

**Error and Suspense boundaries work by unwinding.** When a component throws during render, React walks up the fiber tree to the nearest error boundary and renders its fallback in place of that subtree. When a component suspends, React walks up to the nearest `<Suspense>` and shows its fallback. Placing these per feature is what gives failure scope. Error boundaries do not catch errors in event handlers or asynchronous code — those never happen during render ([[b4-error-boundary-misses]]).

## In real systems

- **Feature folders plus `CODEOWNERS`** let large teams work in parallel. A change outside your feature needs another team's review, which makes accidental coupling visible.
- **Route-level boundaries** are the most common split: each route is lazy-loaded, has its own error boundary and owns its data. Frameworks such as Next.js App Router formalise this with `error.tsx` and `loading.tsx` per route segment ([[b4-next-loading-errors]]).
- **Server cache as owner** — teams using TanStack Query, SWR or Apollo rarely keep server data in Redux any more; the cache owns it and features read via hooks.
- **Lint-enforced layers** — many organisations fail CI on imports that cross layers, which keeps the structure intact even as hundreds of people contribute.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| Feature folders | Local change, clear ownership | Deciding where cross-feature code goes |
| Container / UI split | Testable, reusable UI | Extra files and props |
| Logic in custom hooks | Encapsulated, composable | Easy to forget hooks don't share state |
| State colocated low | Small re-renders, simple code | Must lift when needs grow |
| Strict dependency rules | No cycles, safe refactors | Upfront tooling, occasional friction |

The main alternative to careful boundaries is a **global store for everything**. It is quick to start and makes any value reachable from anywhere — which is exactly the problem: there are no boundaries, so every component can depend on everything. Use global state for genuinely global facts (the signed-in user, theme), a server cache for server data, and local state for the rest.

## Common mistakes

**Making every hook a shared-state hook in your head.** Two components calling `useCart()` get two carts unless the hook reads from a shared provider or store. Put the state in one owner and have the hook read it.

**Lifting state to the root "for simplicity".** It turns every update into an app-wide re-render and makes every component a potential writer. Start local; lift to the nearest common ancestor only when a second reader appears.

**A `shared` folder that knows about features.** If `shared/ui/Header` imports from `features/auth`, the arrow is reversed. Pass feature content in as props or children.

**Deep imports into other features.** `import { cartReducer } from '@/features/cart/state/reducer'` couples you to an internal file. Import from the feature index and ask the owner to expose what you need.

**Splitting every component into container and UI.** For a small component this doubles the files and adds nothing. Split when the UI needs reuse, previews or isolated tests.

**Copying props into state.** The child becomes a second owner and goes stale when the parent changes. Read the prop, derive from it, or reset with `key`.

## Interview perspective

**"Where would you put this piece of state?"** Start with who reads and writes it, then name the closest common ancestor. Mention state kinds: server data belongs in a server cache, shareable view state in the URL, form state in the form. Strong answers say "as low as possible, as high as necessary" *and* explain the re-render cost of going too high.

**"How do you structure a large React codebase?"** Describe feature folders with public interfaces, a `shared` layer with no feature knowledge, and one-directional imports enforced by lint. Mention route-level error and Suspense boundaries.

**"Container/presentational — is it still relevant with hooks?"** The boundary is; the class-based form mostly is not. Today the container is usually a custom hook or a Server Component, and the presentational part is a component that renders props.

**"Two components call the same custom hook. Do they share state?"** No. Each call has its own state. To share, lift the state into a provider or external store and read it from the hook.

**Follow-up: "How would you stop a team from importing another team's internals?"** A public `index.ts` per feature plus a lint rule (`no-restricted-imports`, `eslint-plugin-boundaries`, or dependency-cruiser) run in CI, and `CODEOWNERS` for review.

```quiz
Q: Two sibling components each call a custom hook `useFilters()` that uses `useState` internally. One changes a filter. What does the other see?
- [ ] The new filter value, because both use the same hook
- [x] Its own unchanged value, because each hook call has separate state
- [ ] An error, because a hook cannot be used in two components
> A custom hook shares logic, not state: every call creates its own `useState` slots in the calling component. To share one set of filters, the state must live in a common owner — a parent, a context provider, an external store or the URL — and the hook should read from it.
```

```quiz
Q: A shared `PageHeader` needs to display the cart button. Which design keeps dependency direction correct?
- [ ] `PageHeader` imports `CartButton` from `features/cart`
- [ ] Move `CartButton` into `shared/ui`
- [x] `PageHeader` accepts an `actions` prop and the app layout passes `<CartButton />`
> Shared code must not depend on features. Passing the button in as a prop lets the app layer — which may know about both — compose them. Moving `CartButton` into `shared` would drag cart logic into the shared layer, which is the same inversion in a different place.
```

```quiz
Q: Typing in a search box at the top of a page re-renders a large, unrelated recommendations grid. What is usually the best first fix?
- [ ] Wrap every component on the page in `memo`
- [x] Move the query state into a smaller component that contains only the box and the results
- [ ] Put the query in a global store
> The grid re-renders because it sits below the component that owns the query. Moving the state down removes the re-render at its source. `memo` can also help but adds comparison work and is easy to break with unstable props; a global store would broaden, not narrow, who re-renders and who can write.
```

## Practice

1. Take any project with a `components/`, `hooks/`, `services/` layout. Pick one feature and move its files into `features/<name>/` with an `index.ts` that exports only what other code uses. Count how many imports outside the folder had to change.
2. Find a component that fetches data and renders a list. Split it into a hook and a presentational component, then render the presentational one with three fixtures: empty, one item, fifty items.
3. In the search-page example above, use the React DevTools Profiler ([[b4-profiler]]) to record typing three characters before and after moving the state down. Compare which components rendered.
4. Add `import/no-cycle` or dependency-cruiser to a project and fix the first cycle it reports by moving the shared value into a lower layer.
5. Write the public interface for a `notifications` feature: which components and hooks would you export, and which would you keep private? Justify each.

## Quick revision {#quick-revision}

- A boundary decides **ownership**, **re-render scope** and **failure/loading scope**.
- **Feature folders** group by product area; a small `index.ts` is the public interface; `shared` holds code with no feature knowledge.
- **Container / UI**: data and effects on one side, rendering from props on the other. Today the container is often a hook or a Server Component.
- **Custom hooks** encapsulate logic behind an intent-based return value. Put rules in pure functions under the hook. Hooks share logic, **not state**.
- **State ownership**: one owner per fact, at the closest common ancestor of readers and writers. Server state → server cache; shareable view state → URL.
- Don't copy props into state or store derived values — that creates a second owner.
- **Dependency direction**: app → features → shared. Invert with props/children. Cycles make behaviour depend on load order.
- Enforce with `no-restricted-imports`, `import/no-cycle`, `eslint-plugin-boundaries` or dependency-cruiser in CI.

## Key takeaways {#key-takeaways}

- Most large-app pain comes from missing boundaries, not bad lines of code.
- Group code by feature and expose a deliberate public interface; keep `shared` free of feature knowledge.
- Separate where data comes from and how it looks, so UI can be tested and reused with plain props.
- Give every piece of state exactly one owner, as low in the tree as its readers allow.
- Make imports flow one way and let tooling, not memory, enforce it.
