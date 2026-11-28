---
summary: Not all state is the same. You will learn to sort every piece of data in a React app into local, lifted, shared, global, URL or form state, so you can decide where it should live before choosing any library.
difficulty: intermediate
minutes: 45
objectives:
  - Classify a piece of UI data as local, lifted, shared, global, URL or form state
  - Explain why state should live in the lowest component that owns it, and when to move it up
  - Choose between props, context and an external store for data that many components read
  - Design URL state for filters, tabs and pagination so views can be shared and bookmarked
  - Compare controlled, uncontrolled and action-based approaches to form state
---

## Introduction

Open any non-trivial React screen and count the things it has to remember. Whether a dropdown is open. What the user has typed into a search box. Which product filters are selected. The signed-in user. The items in a shopping cart. Whether a form field has been touched. The list of orders fetched from the server.

All of these are **state**: data that can change over time and that the UI must reflect. Beginners tend to treat them identically, either by putting everything in `useState` in whichever component first needs it, or by putting everything in one big global store "to be safe". Both choices cause real problems. The first leads to duplicated, out-of-sync copies and long chains of props. The second makes every component depend on everything, makes re-renders expensive and makes the app hard to change.

The way out is to notice that state comes in **kinds**, and each kind has a natural home. A dropdown's open flag belongs to the dropdown. A search filter that should survive a page refresh belongs in the URL. The signed-in user is read all over the app and changes rarely, so it suits context. This lesson gives you a vocabulary of six kinds — local, lifted, shared, global, URL and form state — and a reasoning process for placing each piece of data. The library decisions that follow (context, Redux, Zustand) are covered in [[b4-state-management-tradeoffs]], and server data has its own lesson in [[b4-server-vs-client-state]].

## Before you start

- **`useState` and re-rendering** — how setting state schedules a render of that component and its children. See [[b4-usestate]] and [[b4-updating-state]].
- **Props** — how data flows from parent to child. See [[b4-props]].
- **Context basics** — what a provider and `useContext` do. See [[b4-context-api]]; this lesson explains enough to follow along.

## The intuition

Think of a household. A toothbrush belongs to one person and lives in their cup; nobody else needs it. The television remote is used by everyone in the living room, so it sits on the living-room table, not in someone's bedroom. The house address is needed by everyone, rarely changes, and is written by the door. A note on the fridge saying "dinner at 7" is something you can point a visitor to.

React state works the same way. Keep each thing **as close as possible to the people who use it**, and move it further out only when more people need it. The kinds in this lesson are names for those distances:

| Kind | Who uses it | Typical home |
|---|---|---|
| Local | One component | `useState` / `useReducer` in that component |
| Lifted | A parent and a few children | State in the closest common parent, passed by props |
| Shared | A subtree of components at different depths | Context provider over that subtree |
| Global | Many unrelated parts of the app | App-level context or an external store |
| URL | Anyone with the link | Path and query string |
| Form | One form and its fields | Field values, touched/error flags, submit status |

Two caveats before the details. First, these kinds are not exclusive — a filter can be URL state *and* read through shared hooks. Second, data fetched from a server is a separate concern: it is a cached copy of something another system owns, and it has different problems (staleness, refetching). Treat it with a server-state tool, not as one of these kinds. See [[b4-server-vs-client-state]].

## Local State {#b4-local-state}

**Local state** is state owned and used by a single component. Nothing outside that component reads it or changes it. Examples: whether an accordion section is expanded, the current value of an input before it is submitted, the index of the hovered row, whether a tooltip is visible.

Local state lives in `useState` (or `useReducer` when updates are complex) inside the component:

```jsx title="Accordion.jsx"
function AccordionItem({ title, children }) {
  // Only this item cares whether it is open, so the state lives here.
  const [open, setOpen] = useState(false);

  return (
    <section>
      <button onClick={() => setOpen((o) => !o)} aria-expanded={open}>
        {open ? '▾' : '▸'} {title}
      </button>
      {open && <div>{children}</div>}
    </section>
  );
}

function App() {
  return (
    <div>
      <AccordionItem title="Shipping">Ships in 2 days.</AccordionItem>
      <AccordionItem title="Returns">30-day returns.</AccordionItem>
    </div>
  );
}
```

Each `AccordionItem` instance gets its own `open` value, because React stores state per component *position in the tree*, not per function. Opening "Shipping" does not open "Returns". When the user clicks, only that item re-renders; its siblings and the parent are untouched.

Local state is the **default**. It has three properties that make it the cheapest kind:

1. **Small blast radius.** A change re-renders one component and its children, nothing else.
2. **Easy to reason about.** Everything that can change the value is in one file, usually within a few lines.
3. **Automatic cleanup.** When the component unmounts, its state disappears. There is no stale value left in a store for the next screen to trip over.

That third property is also a limit. If the user navigates away and back, local state starts fresh. Usually that is what you want (a modal should not reopen itself), but sometimes it is not (a half-written comment). When state must survive unmounting, it needs a home higher up, in the URL, or in storage.

A related habit is **colocation**: put state in the lowest component that needs it, even if it is tempting to keep it in a page component "where all the state is". If a search box's draft text lives in the page, every keystroke re-renders the whole page. Moved into the search box component, the same keystroke re-renders only the box. See [[b4-state-colocation]].

Local state also includes values you might not think of as state at all. Derived values do *not* belong in state: if you have `items` and need `items.length`, compute it during render rather than storing a separate `count` that can fall out of sync. See [[b4-derived-state]] and [[b4-avoid-redundant-state]].

> [!TIP] The first question
> For any new piece of state, ask: "Does anything outside this component need to read or change it?" If the answer is no, it is local, and you are done.

## Lifted State {#b4-lifted-state}

**Lifted state** is state moved out of a component into its closest common parent, so that two or more children can use it. The parent owns the value and passes it down as props, along with functions to change it. This technique is called **lifting state up**, and it is the first step when local state stops being enough.

Consider a temperature converter with a Celsius input and a Fahrenheit input. If each input keeps its own local state, typing in one cannot update the other: they are separate memories. The fix is to keep one value in the parent and let both inputs display views of it:

```jsx title="Converter.jsx"
function TemperatureInput({ label, value, onChange }) {
  return (
    <label>
      {label}{' '}
      <input value={value} onChange={(e) => onChange(e.target.value)} />
    </label>
  );
}

function App() {
  // One source of truth: the Celsius value. Fahrenheit is derived from it.
  const [celsius, setCelsius] = useState('20');

  const c = parseFloat(celsius);
  const fahrenheit = Number.isNaN(c) ? '' : String(Math.round((c * 9) / 5 + 32));

  function handleFahrenheit(text) {
    const f = parseFloat(text);
    setCelsius(Number.isNaN(f) ? '' : String(Math.round(((f - 32) * 5) / 9)));
  }

  return (
    <div>
      <TemperatureInput label="°C" value={celsius} onChange={setCelsius} />
      <TemperatureInput label="°F" value={fahrenheit} onChange={handleFahrenheit} />
    </div>
  );
}
```

Walk through a keystroke. The user types `3` after `20` in the Celsius box. `TemperatureInput` calls `onChange('203')`, which is `setCelsius`. The parent re-renders with `celsius = '203'`, computes `fahrenheit = '397'`, and passes both values down. Both inputs show consistent numbers because both come from the same state. The children are now **controlled**: they display what they are given and report changes upward, instead of remembering anything themselves.

Notice two design choices. Only Celsius is stored; Fahrenheit is derived during render. Storing both would create two sources of truth that can disagree. And the children do not know where the value lives — they receive `value` and `onChange`. That makes them reusable and easy to test.

Lifting has a cost that grows with distance. If the closest common parent is one level up, passing two props is trivial. If it is five levels up, every intermediate component must accept and forward props it does not use. That is **prop drilling** ([[b4-prop-drilling]]). It is not a bug — explicit props make data flow visible — but when the chain gets long and the in-between components are unrelated to the data, it is a sign the state may be shared state better served by context or composition.

Lifting also widens the re-render. When the state was in the input, a keystroke re-rendered the input. Now it re-renders the parent and every child. For most UIs this is fine; React is fast at re-rendering small trees. It matters when the parent is large, which is one more reason to lift only as high as needed: to the *closest* common parent, not to the page or the app.

The opposite move matters too. If a value was lifted for a feature that has since been removed, and now only one child uses it, push it back down. State placement is not a one-time decision. See [[b4-lifting-state]] and [[b4-state-placement]] for more on this process.

## Shared State {#b4-shared-state}

**Shared state** is state used by several components that sit at different depths inside one part of the tree — a page, a wizard, a dashboard panel — but not by the whole app. It is lifted state whose readers are too scattered for props to be comfortable.

A typical example is a multi-step checkout. The step components, a progress bar, a summary sidebar and a "Back" button all need the current step and the collected answers. They are nested at different levels, and the components between them (layout wrappers, cards) have nothing to do with checkout data. Threading props through all of them would be noisy and fragile.

React's tool for this is **context**. A provider placed at the top of the subtree makes a value available to any descendant that calls `useContext`, without passing it through intermediate components:

```jsx title="Checkout.jsx"
const CheckoutContext = createContext(null);

function CheckoutProvider({ children }) {
  const [step, setStep] = useState(1);
  const [answers, setAnswers] = useState({});
  // Memoise so consumers only re-render when step or answers actually change.
  const value = useMemo(() => ({ step, setStep, answers, setAnswers }), [step, answers]);
  return <CheckoutContext.Provider value={value}>{children}</CheckoutContext.Provider>;
}

function useCheckout() {
  const ctx = useContext(CheckoutContext);
  if (ctx === null) throw new Error('useCheckout must be used inside CheckoutProvider');
  return ctx;
}

function ProgressBar() {
  const { step } = useCheckout();
  return <p>Step {step} of 3</p>;
}

function NextButton() {
  const { step, setStep } = useCheckout();
  return <button disabled={step === 3} onClick={() => setStep(step + 1)}>Next</button>;
}

function Card({ children }) {
  // A layout component that knows nothing about checkout.
  return <div style={{ border: '1px solid #ccc', padding: 8 }}>{children}</div>;
}

function App() {
  return (
    <CheckoutProvider>
      <ProgressBar />
      <Card>
        <NextButton />
      </Card>
    </CheckoutProvider>
  );
}
```

`Card` passes nothing through, yet `NextButton` inside it reads and updates the step. The custom hook `useCheckout` hides the context object and fails loudly if a component is rendered outside the provider — a cheap guard that turns a confusing `undefined` into a clear error.

The key decision for shared state is **where the provider goes**. Put it around the smallest subtree that contains all readers. If the checkout provider sits around the checkout route, the state is created when checkout opens and discarded when the user leaves — the same automatic cleanup local state gives you. Put it at the app root and the checkout data lingers on every other page.

Context has a performance characteristic you must know: **every component that reads a context re-renders when the provider's value changes** (compared with `Object.is`). There is no built-in way to subscribe to just one field. If the value object above held fast-changing data (a text input's value on every keystroke), every consumer would re-render on each keystroke. The usual remedies are memoising the value (as above), splitting one context into several (state and setters separately, or one context per concern), and keeping fast-changing state local. These are covered in [[b4-context-performance]] and [[b4-splitting-contexts]].

Context is not the only way to share. **Composition** — passing components as `children` or props — often removes the need. If a layout only forwards `user` to a deeply nested avatar, the page can render `<Layout avatar={<Avatar user={user} />} />` and the layout never sees `user` at all. Try composition before context when the problem is one value passing through a few layers. See [[b4-children-prop]] and [[b4-components-as-props]].

## Global State {#b4-global-state}

**Global state** is client-side state read or written by many unrelated parts of the application, usually for the whole session. Typical examples: the signed-in user and their permissions, the colour theme, the language, feature flags, a shopping cart visible in the header and on several pages, a notification queue.

The defining feature is not "lots of components use it" but "components in *unrelated* parts of the tree use it". The header, the product page and the checkout have no common parent except the app root, so the state must live at the root or outside React entirely.

There are two homes for global state:

1. **Context at the app root.** Suits values that change rarely: theme, locale, the current user. Every change re-renders all readers, but a theme switch happens once in a while, so that is acceptable.
2. **An external store** (Redux Toolkit, Zustand and similar). The state lives in a JavaScript object outside React. Components subscribe with a **selector** — a function that picks out the part they need — and re-render only when that part changes. This suits state that changes often or that has many writers, like a cart or a real-time dashboard. See [[b4-redux]] and [[b4-zustand]].

The external-store idea is simple enough to show without any library. A store is a value plus a list of listeners; React's `useSyncExternalStore` hook connects a component to it:

```jsx title="themeStore.jsx"
// A tiny global store living outside React.
let theme = 'light';
const listeners = new Set();
const themeStore = {
  get: () => theme,
  set: (next) => {
    theme = next;
    listeners.forEach((l) => l());
  },
  subscribe: (listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  },
};

function useTheme() {
  return useSyncExternalStore(themeStore.subscribe, themeStore.get);
}

function Header() {
  const theme = useTheme();
  return <header>Header in {theme} mode</header>;
}

function Settings() {
  const theme = useTheme();
  const next = theme === 'light' ? 'dark' : 'light';
  return <button onClick={() => themeStore.set(next)}>Switch to {next}</button>;
}

function App() {
  // Header and Settings share no props and no provider, yet stay in sync.
  return (
    <div>
      <Header />
      <Settings />
    </div>
  );
}
```

Clicking the button calls `themeStore.set`, which notifies every listener; `useSyncExternalStore` re-reads `themeStore.get()` in each subscribed component and re-renders those whose value changed. This is, in essence, what Redux's `useSelector` and Zustand's hooks do, with selectors and conveniences on top.

Global state has real costs. Anything in it can be changed from anywhere, so finding *why* a value changed takes discipline or tooling. It outlives the screens that use it, so values from a previous page can leak into the next unless you reset them. And it couples components to a shared shape: renaming a field touches every reader. That is why the advice is to make global state **small**: identity, preferences, and a few truly app-wide entities. A modal's open flag, a form draft or a list filter almost never belongs there. [[b4-avoid-global-state]] covers this in detail.

> [!WARNING] Server data is not global state
> Fetched data such as products or orders is often put in a global store because many screens show it. It is better handled by a server-state library ([[b4-query-libraries]]), which adds caching, deduplication and refetching that a plain store does not.

## URL State {#b4-url-state}

**URL state** is state stored in the browser's address: the path (`/products/42`) and the query string (`?category=shoes&page=2&sort=price`). It suits any state that answers "what is the user looking at?" — the current page, the selected item, active filters, search terms, sort order, the open tab.

What makes the URL special is that it is **shareable, bookmarkable and survives a refresh**. If a user filters a product list to red shoes under 50 dollars and sends the link to a friend, the friend should see the same list. If filters live in `useState`, the friend sees the unfiltered list, a refresh loses the filters, and the back button does not undo a filter change. Putting the filters in the URL fixes all three at once, because the browser already persists, shares and navigates URLs.

The browser gives you `URLSearchParams` for reading and writing query strings. It is plain JavaScript, so you can see its behaviour in Node:

```js title="search-params.js"
const url = new URL('https://shop.example/products?category=shoes&page=2');
const params = url.searchParams;

console.log(params.get('category'));
console.log(params.get('page'), typeof params.get('page'));
console.log(params.get('sort'));

params.set('page', '1'); // changing a filter usually resets pagination
params.set('sort', 'price');
params.append('color', 'red');
params.append('color', 'black');
console.log(params.getAll('color'));
console.log(url.pathname + '?' + params.toString());
```

```output
shoes
2 string
null
[ 'red', 'black' ]
/products?category=shoes&page=1&sort=price&color=red&color=black
```

Three things in that output are lessons in themselves. Values are always **strings** (`'2'`, not `2`), so you must parse and validate them — a user can type `?page=banana`. Missing keys return `null`, so every read needs a default. And a key can repeat, which is how multi-select filters are commonly encoded.

In a React app with a router, you rarely touch `window.location` directly. React Router's `useSearchParams` returns the current params and a setter that updates the URL and re-renders ([[b4-use-search-params]]); `useParams` reads path segments like `:productId` ([[b4-use-params]]). The component treats the URL as its state:

```jsx title="ProductFilters.jsx (needs React Router)"
function ProductFilters() {
  const [searchParams, setSearchParams] = useSearchParams();
  const category = searchParams.get('category') ?? 'all';

  function choose(next) {
    setSearchParams((prev) => {
      prev.set('category', next);
      prev.delete('page'); // a new filter starts at page 1
      return prev;
    });
  }

  return (
    <select value={category} onChange={(e) => choose(e.target.value)}>
      <option value="all">All</option>
      <option value="shoes">Shoes</option>
    </select>
  );
}
```

This block needs React Router, which the in-page runner does not provide, so it is shown for reading only. Note that there is no `useState` for the category at all: the URL is the single source of truth, and the select reads from it.

Design decisions for URL state:

- **Push or replace.** Each URL change can add a history entry (`pushState`) or overwrite the current one (`replaceState`). Changing a tab or a filter is usually worth a history entry, so Back undoes it. Updating a search term on every keystroke is not — the user would need forty Back presses — so replace while typing, or update after a pause.
- **Keep it small and human.** Store identifiers and choices (`sort=price`), not whole objects or derived data. Long URLs are hard to share, and browsers and servers impose length limits.
- **Validate on read.** Treat URL values as untrusted input: unknown values fall back to defaults. A library such as Zod can parse the whole params object in one step.
- **Not everything belongs.** Secrets and personal data must never go in a URL (it ends up in history, logs and referrer headers). Purely transient UI such as hover state does not belong either.

## Form State {#b4-form-state}

**Form state** is everything a form must track while the user fills it in: the current value of each field, which fields have been touched or changed, validation errors, and the submission status (idle, submitting, succeeded, failed). It deserves its own category because it has a lifecycle — draft, validate, submit, reset — that other state does not.

There are three broad ways to hold field values, and choosing between them is the main design decision.

**Controlled fields** keep each value in React state and pass it back to the input as `value`. React state is the source of truth; every keystroke calls `setState` and re-renders. This makes instant validation, formatting ("4111 1111…") and dependent fields easy, at the cost of a render per keystroke. See [[b4-controlled-forms]].

**Uncontrolled fields** let the DOM hold the value. You give the input a `name` and an optional `defaultValue`, and read everything at submit time with `FormData`. There is no render per keystroke and much less code, but reacting to a value as it changes needs extra work. See [[b4-uncontrolled-forms]].

**Form actions** (React 19) build on uncontrolled fields. You pass a function to `<form action={...}>`; React calls it with the `FormData` on submit, and hooks track the result. `useActionState` holds the last result (such as server-side errors) and a pending flag:

```jsx title="SignupForm.jsx (React 19)"
async function signup(previousState, formData) {
  const email = String(formData.get('email') ?? '');
  // Simulate a server round trip.
  await new Promise((r) => setTimeout(r, 500));
  if (!email.includes('@')) return { error: 'Enter a valid email address.' };
  return { error: null, message: `Welcome, ${email}` };
}

function App() {
  const [state, formAction, isPending] = useActionState(signup, { error: null });

  return (
    <form action={formAction}>
      <input name="email" defaultValue="" placeholder="you@example.com" />
      <button disabled={isPending}>{isPending ? 'Signing up…' : 'Sign up'}</button>
      {state.error && <p role="alert">{state.error}</p>}
      {state.message && <p>{state.message}</p>}
    </form>
  );
}
```

Here the field value lives in the DOM, the submission status is `isPending`, and the result (error or success) is `state`. No field-level `useState` is needed. React 19 also resets uncontrolled form fields after a successful action submission. See [[b4-use-action-state]] and [[b4-form-actions]].

Beyond values, forms track **meta-state**: *touched* (has the user left this field?), *dirty* (does it differ from the initial value?), and *errors*. Showing "Email is required" before the user has typed anything is a common annoyance, which is why errors are usually shown only for touched fields or after a submit attempt. When a form has many fields, conditional sections and cross-field rules, this meta-state becomes the bulk of the code, and a form library such as React Hook Form (which uses uncontrolled inputs under the hood for performance) is worth its weight. See [[b4-form-libraries]] and [[b4-form-validation]].

Where should form state live? Almost always **locally, in the form component**. A form draft is a textbook example of state that should not go into a global store: it is used by one component, it should be discarded on cancel, and pushing every keystroke through a global store re-renders far more than needed. The exceptions are deliberate: a multi-page wizard keeps answers in shared state for its subtree, and a long draft you want to survive navigation can be saved to storage.

> [!NOTE] Form state versus server state
> Once submitted, the data belongs to the server. Keep the form's draft separate from the saved record you fetched: edit a copy, submit it, then refetch or update the cache. Mixing them makes "Cancel" impossible to implement cleanly.

## Putting it together: a placement walkthrough

Take a product listing page and place every piece of state:

| Data | Kind | Why |
|---|---|---|
| Whether the "Sort" menu is open | Local | Only the menu cares; resetting on unmount is correct |
| Category, price range, page number | URL | Users share and bookmark filtered views; Back should undo a filter |
| Search box text while typing | Local, then URL | Typing is local; the committed query goes to the URL |
| Selected rows for a bulk action | Lifted | The table and the bulk-action toolbar are siblings under the page |
| Compare drawer contents | Shared | Product cards, the drawer and a badge in the page header read it |
| Signed-in user, theme | Global (context) | Read everywhere, rarely changes |
| Cart | Global (store) | Many writers and readers across pages, changes often |
| The product list itself | Server state | Owned by the server; use a query library |
| "Add review" form fields and errors | Form | Lives in the review form, discarded on cancel |

The reasoning process is the same each time:

```mermaid title="Where should this state live?"
flowchart TD
  A["New piece of state"] --> B{"Comes from the server?"}
  B -- yes --> S["Server-state library"]
  B -- no --> C{"Should a link or refresh preserve it?"}
  C -- yes --> U["URL state"]
  C -- no --> D{"Used by one component?"}
  D -- yes --> L["Local state"]
  D -- no --> E{"Users are parent plus nearby children?"}
  E -- yes --> F["Lift to closest common parent"]
  E -- no --> G{"Readers inside one feature subtree?"}
  G -- yes --> H["Shared: context over that subtree"]
  G -- no --> I["Global: root context or external store"]
```

Start at the top and stop at the first box that fits. Moving down the chart costs more: wider re-renders, more coupling, more code.

## How it works internally

All six kinds rest on a few mechanisms, and knowing them explains the trade-offs.

**Component state** (local and lifted) is stored by React on the component's fiber, the internal object representing that component at that position in the tree. Calling the setter queues an update and schedules a render of that component; React then re-renders it and, by default, all its descendants. That is why lifting state widens re-renders: the owner is higher, so more descendants re-render. `React.memo` or the React Compiler can skip children whose props did not change ([[b4-react-memo]]).

**Context** (shared and some global) works by propagation. When a provider renders with a new `value` (by `Object.is`), React walks down to find every component that read that context and marks it for re-render, even if a `memo` parent in between would otherwise skip. There is no partial subscription: reading one field of the value means you re-render when any field changes.

**External stores** (global) hold state outside React. `useSyncExternalStore(subscribe, getSnapshot)` subscribes the component to the store and, when notified, calls `getSnapshot` and compares the result with the previous one using `Object.is`. If it is unchanged, the component does not re-render. Store libraries pass a selector into that snapshot, which is how a component reading `cart.count` ignores changes to `cart.items[3].note`. The hook also guarantees all components see the same snapshot during a concurrent render, avoiding "tearing".

**URL state** lives in the browser's History API. A router listens for navigation (`popstate` for Back/Forward, and its own calls to `pushState`/`replaceState`) and re-renders the routes with the new location. Reading search params is reading a string the browser already keeps.

**Form state** in the uncontrolled and action styles lives in DOM nodes; React reads it via `FormData` on submit. In the controlled style it is ordinary component state.

## In real systems

Production React codebases usually converge on a similar split. A server-state library (TanStack Query, RTK Query, or the framework's loaders) holds fetched data — often the majority of what a screen shows. The router owns URL state for navigation, filters and pagination. A small amount of truly global client state — auth, preferences, a cart, feature flags — sits in root-level context or a light store. Everything else is local or lifted, with context for a few feature subtrees like wizards and editors.

Teams that skip this classification tend to discover it the hard way: a global store full of `isModalOpen` flags and stale API responses, filters that vanish on refresh, or a form that remembers the previous record's values. Many migration projects are, at heart, moving state back to its correct kind.

Design systems also reflect this. Reusable components (a `Select`, a `Tabs`) are written to support both local state (uncontrolled, with `defaultValue`) and lifted state (controlled, with `value` and `onChange`), so the app can decide where the state lives. See [[b4-controlled-component-pattern]].

## Trade-offs and alternatives

| Kind | Strengths | Costs | Avoid when |
|---|---|---|---|
| Local | Smallest re-render, simplest, auto cleanup | Lost on unmount; not shareable | Another component needs it |
| Lifted | Explicit data flow, single source of truth | Prop chains, wider re-render | Readers are far apart |
| Shared (context) | No drilling within a feature | All readers re-render on any change | Value changes very often |
| Global | Available anywhere, survives navigation | Coupling, leaks between screens, harder debugging | Only one feature uses it |
| URL | Shareable, refresh-proof, Back works | Strings only, must validate, visible to user | Data is secret, large or transient |
| Form | Fits the edit-validate-submit lifecycle | Meta-state grows fast | Data is already saved (that is server state) |

The broad rule is to prefer the kind nearest the top of this table that meets the need, because each step down trades simplicity for reach.

## Common mistakes

**Putting everything in a global store.** Modal flags, form drafts and list filters in Redux make every feature depend on the store and leak state between screens. Keep them local or in the URL; reserve the store for app-wide client data.

**Copying props into state.** `const [name, setName] = useState(props.name)` takes a snapshot on first render and then ignores later prop changes, so the UI shows stale data. Either use the prop directly (lifted state) or deliberately make it an initial value and reset with a `key` ([[b4-resetting-state]]).

**Storing derived data.** Keeping `filteredItems` in state alongside `items` and `filter` means three values that must be updated together. Compute `filteredItems` during render.

**Filters in `useState` instead of the URL.** The page works until someone refreshes or shares a link. If a user could reasonably want to bookmark the view, put it in the URL.

**Lifting too high.** Moving state to the page or app "just in case" turns every keystroke into a page-wide render. Lift to the closest common parent only.

**Treating URL values as typed and trusted.** `searchParams.get('page') + 1` gives `'21'`, not `3`. Parse, validate and default.

## Interview perspective

**"How do you decide where to put state in a React app?"** Describe the ladder: start local, lift to the closest common parent when siblings need it, use URL state for anything shareable, context for a subtree or for rarely changing app-wide values, and an external store only for frequently changing, widely shared client state. Mention that server data is handled separately with a query library. Interviewers want to hear that the choice follows from *who reads and writes the data*, not from habit.

**"What is the difference between shared and global state?"** Scope. Shared state serves one feature's subtree and should be provided there, so it is created and destroyed with that feature. Global state serves unrelated parts of the app for the session.

**"Why would you put filters in the URL?"** Shareability, refresh survival and Back-button behaviour. Follow-up: when to push versus replace history entries, and why URL values need validation.

**"Controlled or uncontrolled form inputs?"** Controlled when you need per-keystroke behaviour (validation, formatting, dependent fields); uncontrolled or React 19 form actions for simple forms and better performance. A strong answer mentions that libraries such as React Hook Form use uncontrolled inputs for speed.

## Practice

1. A blog editor has a title input, a body editor, a "Preview" toggle, a word count shown in the toolbar, and a list of tags fetched from the server. Classify each piece of state and say where it lives.
2. Take the temperature converter above and add a Kelvin input. Keep exactly one piece of state.
3. Build a list page whose `sort` and `page` live in the query string using only `URLSearchParams` and `history.replaceState`. Make an invalid `page` fall back to `1`.
4. Rewrite the checkout context so that components that only call `setStep` do not re-render when `answers` changes. (Hint: split the context.)

```quiz
Q: A product list's category filter is kept in `useState` on the page. Which problem does moving it to the URL solve?
- [ ] It makes filtering faster
- [x] The filtered view survives refresh, can be shared as a link and works with the Back button
- [ ] It removes the need to validate the filter value
- [ ] It stops the page from re-rendering when the filter changes
> The browser persists, shares and navigates URLs, so state stored there gets all three for free. It does not make rendering faster, the page still re-renders on change, and URL values are untrusted strings that need more validation, not less.
```

```quiz
Q: Two sibling components need the same piece of state. What is the first thing to try?
- [ ] Put the state in a global Redux store
- [ ] Create a context at the app root
- [x] Lift the state to their closest common parent and pass it down as props
- [ ] Keep a copy in each sibling and sync them with an effect
> Lifting to the closest common parent gives one source of truth with explicit data flow and the smallest possible re-render scope. A global store or root context is far more reach than needed, and syncing two copies with an effect creates exactly the duplicated, out-of-sync state lifting avoids.
```

```quiz
Q: Why is context a poor home for a value that changes on every keystroke?
- [ ] Context values cannot be strings
- [ ] Context updates are asynchronous and arrive late
- [x] Every component that reads the context re-renders whenever the provider's value changes
- [ ] Context only works for values set once at startup
> Context has no per-field subscription: any change to the provider's value re-renders every consumer. For fast-changing data that means many renders per keystroke. Keep such data local, split the context, or use a store with selectors.
```

## Quick revision {#quick-revision}

- **State** is data that changes over time and that the UI must reflect. Classify it before choosing a tool.
- **Local:** used by one component; `useState`/`useReducer`; smallest re-render; reset on unmount. The default.
- **Lifted:** moved to the closest common parent; passed as `value` + `onChange` props; single source of truth; cost is prop chains and wider re-renders.
- **Shared:** used across a feature subtree at varying depths; context provider around that subtree; all consumers re-render when the value changes.
- **Global:** used by unrelated parts of the app; root context for rarely changing values, external store with selectors for frequent changes. Keep it small.
- **URL:** path + query string; shareable, bookmarkable, refresh-proof; values are strings, validate them; push for navigation, replace for typing.
- **Form:** values + touched/dirty/errors + submit status; controlled, uncontrolled or React 19 actions (`useActionState`); keep it local to the form.
- **Server data** is its own category: use a query library, not a client store.
- Never store what you can derive; never copy props into state without meaning to.

## Key takeaways {#key-takeaways}

- Place each piece of state as close as possible to the components that use it, and move it outward only when more components need it.
- Lifting to the closest common parent is the first answer to sharing; context and stores are for when readers are far apart or unrelated.
- Context re-renders all of its consumers on any change, so it suits values that change rarely.
- Anything a user might want to share, bookmark or go Back to belongs in the URL.
- Form drafts are local, have their own lifecycle, and should not go into global stores.
- Fetched data is server state and needs caching and refetching, which client state tools do not provide.
