---
summary: Component architecture is how you split a frontend into pieces that each own one job, so that a change in one feature stays in one place. You will learn the boundaries that matter (primitives, feature components, controller hooks), the compound and headless patterns, and how to design the classic interview widgets from autocomplete to a rich text editor.
difficulty: advanced
minutes: 90
objectives:
  - Explain how to split a feature into presentational primitives, feature components and controller hooks, and why the split keeps changes local
  - Choose between composition and configuration for a reusable component API
  - Implement compound and headless components and explain what each gives the consumer
  - Design common widgets (autocomplete, dropdown, modal, data table, carousel, accordion, poll, nested comments, rich text editor) with their state, keyboard behaviour and failure handling
  - Design loading states, including skeleton screens, that do not shift layout or mislead users
---

## Introduction

A single-page application starts small. One `App` component fetches some data and renders a list. Six months later the same codebase has a checkout flow, a search box, notifications and an admin panel, and a request to "change how the discount is shown" turns into edits in eleven files, including a shared `Button` that somehow imports the checkout API. Nothing is broken in the sense of a crash; the code is simply arranged so that every change spreads.

**Component architecture** is the discipline of arranging a component tree so that changes stay local. It answers three questions for every piece of UI: what does this component know about (its dependencies), what does it own (its state and side effects), and what does it promise to its parent (its props and events). When those answers are clear, a discount rule is changed in the checkout feature and nowhere else.

This matters well beyond tidiness. Frontend system design interviews have two common shapes (see [[b6-sd-question-types]]): designing a whole product, and designing a single widget in depth, often called **low-level design (LLD)**. The widget round is entirely about component architecture: which components exist, what state each owns, what the props look like, how the keyboard works, what happens when the network is slow. This lesson teaches the general principles first and then applies them to the widgets that appear most often in those rounds.

## Before you start

- [[b4-component-model]] and [[b4-props]] — components as functions of props, and one-way data flow.
- [[b4-state-ownership]] and [[b4-lifting-state]] — deciding which component owns a piece of state.
- [[b4-custom-hooks]] — extracting stateful logic into a reusable function.
- [[b4-composition]] and [[b4-children-prop]] — passing elements into components.
- [[b5-aria]] and [[b3-focus-management]] — the accessibility vocabulary the widgets rely on.
- [[b6-radio-framework]] — the interview structure; this lesson fills in its Architecture and Interface steps for widgets.

## The intuition

Think of a component tree as a **dependency graph**, not a picture of the screen. An arrow from `CheckoutPage` to `Button` means `CheckoutPage` depends on `Button`. The rule that keeps a graph healthy is that things which change often should depend on things which change rarely, never the reverse.

A `Button` changes rarely: its look is set by the design system and changes maybe twice a year. A checkout rule changes every sprint. So `CheckoutPage` may import `Button`, but `Button` must never import anything about checkout. Push **stable visual primitives** down to the leaves, and pull **volatile orchestration** (fetching, business rules, what happens on submit) up toward a feature boundary. A leaf that knows nothing about its context can be reused anywhere; an orchestrator that owns all the decisions for one feature can be changed without touching anything else.

The analogy to a building's wiring is close: light switches are identical everywhere, and what they control is decided in the wiring of each room. The analogy stops working at one point. In a UI, the "switch" also has behaviour of its own (focus, hover, keyboard), so a primitive is not completely dumb; it owns its *interaction* state while knowing nothing about the *business*.

## The three layers of a feature

Most well-structured features fall into three layers. The names vary between teams; the responsibilities do not.

**Presentational primitives** are components such as `Button`, `TextField`, `Avatar` and `Card`. They receive data through props, report user actions through callbacks such as `onClick`, and never fetch, never read a global store, and never know which feature they appear in. They usually come from a design system ([[b5-design-systems]]).

**Feature components** compose primitives into something meaningful for one feature: `AddressForm`, `OrderSummary`, `CommentThread`. They may know the shape of the feature's data (an `Order` type) but still receive that data from above.

**Controllers** own orchestration: fetching, submitting, validation rules, navigation after success. In modern React a controller is usually a **custom hook** (`useCheckout`) used by a single feature entry component (`CheckoutPage`). Older code calls the same split **container and presentational components** ([[b4-container-presentational]]); hooks made the container component largely unnecessary, but the idea that logic and markup live in different places survives.

```jsx title="CheckoutPage.jsx"
// Controller: owns state and side effects for this feature only.
function useCheckout() {
  const [status, setStatus] = useState("idle"); // idle | submitting | done | error
  async function submit(address) {
    setStatus("submitting");
    // A real app calls its API adapter here; we simulate a 300 ms request.
    await new Promise((r) => setTimeout(r, 300));
    setStatus(address.trim() ? "done" : "error");
  }
  return { status, submit };
}

// Primitive: knows nothing about checkout.
function Button({ children, disabled, onClick }) {
  return <button disabled={disabled} onClick={onClick}>{children}</button>;
}

// Feature component: composes primitives, receives behaviour from above.
function AddressForm({ disabled, onSubmit }) {
  const [address, setAddress] = useState("");
  return (
    <form onSubmit={(e) => { e.preventDefault(); onSubmit(address); }}>
      <label>
        Address <input value={address} onChange={(e) => setAddress(e.target.value)} />
      </label>
      <Button disabled={disabled}>Place order</Button>
    </form>
  );
}

function App() {
  const { status, submit } = useCheckout();
  return (
    <main>
      <AddressForm disabled={status === "submitting"} onSubmit={submit} />
      <p role="status">
        {status === "done" && "Order placed."}
        {status === "error" && "Please enter an address."}
      </p>
    </main>
  );
}
```

Read the dependencies from top to bottom. `App` (the feature entry) uses the controller and the feature component. `AddressForm` uses `Button`. `Button` uses nothing. If the business later decides that orders need a phone number check, only `useCheckout` changes. If the design system changes button styling, only `Button` changes. Notice also that the controller models status as an explicit value (`idle`, `submitting`, `done`, `error`) rather than inferring it from combinations of booleans; that habit returns in every widget below.

> [!TIP] The import test
> A quick way to audit a codebase: open a primitive and look at its imports. If a `Button` imports an API client, a store or a feature type, a dependency points the wrong way.

### Feature boundaries at scale

In a larger application, each feature folder exposes a narrow public entry point (an `index.ts` exporting `CheckoutPage` and perhaps one hook) and other features may import only from that entry, never from its internals. Teams enforce this with lint rules that restrict import paths. This is covered in depth in [[b6-large-app-architecture]] and [[b6-folder-feature]]; for component architecture the consequence is that every feature has an **owner** and a **contract**, and a change inside the boundary cannot break callers outside it.

### Explicit states and stale work

Every component that touches the network has more states than the happy path: loading, success, empty, failure, and sometimes blocked (no permission) or offline. Name them. A component that renders `data.items.map(...)` and treats `undefined` as "still loading" will also show a loader forever when the request fails. A second, subtler failure is **stale work**: the user changes the route or the input, the old request finishes last, and its result overwrites the newer one. The autocomplete section below shows the standard fix. Route and widget **error boundaries** ([[b4-error-boundaries]]) make sure one crashing widget does not blank the whole shell.

## Composition vs configuration {#b6-composition-boundaries}

When you build a reusable component, you must decide how callers customise it. There are two broad styles.

**Configuration** means the caller passes data and flags, and the component decides the markup. A configured card looks like `<Card title="Plan" subtitle="Monthly" icon="star" showFooter footerText="Cancel anytime" />`. **Composition** means the caller passes elements, and the component provides structure around them: `<Card><Card.Header>Plan</Card.Header><p>Monthly</p></Card>`, or more simply a `children` prop.

Configuration is attractive at first. The API is small, the component controls consistency, and callers cannot build something off-brand. The problem appears with the fifth feature request. Someone needs a badge next to the title, so a `titleBadge` prop is added. Then the badge needs a tooltip, so `titleBadgeTooltip`. Then one screen needs the icon on the right: `iconPosition`. Each prop is reasonable alone; together they produce a component with twenty props, combinations nobody tested, and a file that every team must edit. This is sometimes called **prop explosion** or the "apropcalypse".

Composition avoids it by not trying to anticipate every variation. The `Card` owns only what is truly shared (padding, border, the semantic structure) and accepts whatever content the caller supplies.

```jsx title="Composition vs configuration"
// Configuration: every variation needs a new prop.
function ConfiguredCard({ title, badge, footerText }) {
  return (
    <section className="card">
      <h3>{title} {badge && <span className="badge">{badge}</span>}</h3>
      {footerText && <footer>{footerText}</footer>}
    </section>
  );
}

// Composition: the card owns structure, the caller owns content.
function Card({ children }) {
  return <section className="card">{children}</section>;
}
function CardTitle({ children }) {
  return <h3>{children}</h3>;
}

function App() {
  return (
    <>
      <ConfiguredCard title="Pro plan" badge="New" footerText="Cancel anytime" />
      <Card>
        <CardTitle>
          Pro plan <abbr title="Launched this month">New</abbr>
        </CardTitle>
        <p>Includes a tooltip the configured card never planned for.</p>
      </Card>
    </>
  );
}
```

Neither style is always right. A useful rule:

| Choose configuration when | Choose composition when |
|---|---|
| Variations are few and known (a `Button` with `variant="primary"`) | Content varies freely between callers |
| Consistency must be enforced (brand-critical controls) | Callers need to insert their own elements or behaviour |
| The component is data-driven (a table rendered from column definitions) | Layout or structure is the reusable part |

Mature design systems combine them: configuration for a small set of enumerated variants (`size`, `variant`), composition for content (`children`, slots). A **slot** is a named prop that takes an element, such as `icon={<StarIcon />}`, which is composition with a fixed position.

Composition also sets **boundaries of responsibility**. When a caller passes `children`, the parent re-renders the children it created, but the `Card` does not need to know what they are. This keeps primitives stable and pushes feature knowledge to the feature. A related benefit is performance: elements passed as `children` are created by the parent, so when the wrapper's own state changes, React can reuse those elements without re-rendering them.

The trade-off is that composition gives callers more freedom, including the freedom to build something inconsistent or inaccessible. A configured `Dialog` can guarantee a title is present; a composed one must document that callers should include `Dialog.Title`, or check for it in development.

> [!INTERVIEW] What interviewers look for
> When asked to design a reusable component, say which parts are configuration (variants, sizes) and which are composition (content), and name the failure you are avoiding: an ever-growing prop list that every team has to edit.

## Compound and headless components {#b6-compound-headless}

Two patterns go further than plain composition. Both separate *behaviour* from *appearance*, which is exactly what a design system needs.

### Compound components

A **compound component** is a set of components that work together and share hidden state, the way HTML's `<select>` and `<option>` do. The caller arranges the pieces however they like; the parent coordinates them. A tabs component is the classic example:

```jsx title="Compound tabs"
const TabsContext = createContext(null);

function Tabs({ defaultValue, children }) {
  const [value, setValue] = useState(defaultValue);
  return (
    <TabsContext.Provider value={{ value, setValue }}>
      <div>{children}</div>
    </TabsContext.Provider>
  );
}

function useTabs() {
  const ctx = useContext(TabsContext);
  if (!ctx) throw new Error("Tabs.* components must be inside <Tabs>");
  return ctx;
}

function TabList({ children }) {
  return <div role="tablist">{children}</div>;
}

function Tab({ value, children }) {
  const { value: selected, setValue } = useTabs();
  const isSelected = selected === value;
  return (
    <button
      role="tab"
      id={`tab-${value}`}
      aria-selected={isSelected}
      aria-controls={`panel-${value}`}
      tabIndex={isSelected ? 0 : -1}
      onClick={() => setValue(value)}
    >
      {children}
    </button>
  );
}

function TabPanel({ value, children }) {
  const { value: selected } = useTabs();
  if (selected !== value) return null;
  return (
    <div role="tabpanel" id={`panel-${value}`} aria-labelledby={`tab-${value}`}>
      {children}
    </div>
  );
}

function App() {
  return (
    <Tabs defaultValue="specs">
      <TabList>
        <Tab value="specs">Specs</Tab>
        <Tab value="reviews">Reviews</Tab>
      </TabList>
      <TabPanel value="specs">Weight: 1.2 kg</TabPanel>
      <TabPanel value="reviews">4.6 out of 5</TabPanel>
    </Tabs>
  );
}
```

The shared state (`value`) travels through **context** ([[b4-context-api]]) instead of props, so the caller can put a heading between `TabList` and the panels, wrap tabs in tooltips, or reorder them, and coordination still works. The `useTabs` guard turns a confusing `undefined` error into a clear message when a piece is used outside its parent. A complete tabs widget also needs arrow-key navigation between tabs (the `tabIndex` "roving" pattern shown here is half of it); the [[b6-widget-dropdown|dropdown section]] shows the keyboard handling.

Compound components are the natural way to express widgets with several parts: tabs, accordions, menus, selects, dialogs. They are composition with coordination built in. See also [[b4-compound-components]].

### Headless components and hooks

A **headless component** provides behaviour, state and accessibility wiring, and renders no markup or styles of its own. The caller supplies all the visuals. In React this is usually a hook that returns state plus **prop getters**, functions that return the props a given element needs:

```jsx title="Headless disclosure hook"
function useDisclosure({ id, defaultOpen = false } = {}) {
  const [open, setOpen] = useState(defaultOpen);
  return {
    open,
    getToggleProps: () => ({
      "aria-expanded": open,
      "aria-controls": id,
      onClick: () => setOpen((o) => !o),
    }),
    getPanelProps: () => ({ id, hidden: !open }),
  };
}

function App() {
  const shipping = useDisclosure({ id: "shipping-panel" });
  return (
    <div>
      {/* The caller owns every element and every class name. */}
      <button className="link-button" {...shipping.getToggleProps()}>
        Shipping details {shipping.open ? "(hide)" : "(show)"}
      </button>
      <div {...shipping.getPanelProps()}>Ships in 2 business days.</div>
    </div>
  );
}
```

The hook guarantees the hard parts: `aria-expanded` always matches the real state, the button controls the right panel, the panel is truly hidden when closed. The caller decides whether the toggle is a link-styled button, an icon or a full-width bar. Libraries such as Headless UI, Radix Primitives, React Aria and Downshift are built on this idea; TanStack Table is headless for tables.

Prop getters exist for a practical reason: they let the hook *merge* its handlers with the caller's. A well-written getter accepts the caller's props (`getToggleProps({ onClick })`) and calls both handlers, so the caller can add analytics without breaking the toggle.

| | Styled component | Compound component | Headless hook |
|---|---|---|---|
| Who renders markup | Library | Library (pieces) | Caller |
| Visual freedom | Low | Medium | Full |
| Effort for caller | Lowest | Low | Highest |
| Typical use | App teams consuming a design system | Multi-part widgets | Design-system authors, unusual designs |

Many design systems layer them: a headless hook for behaviour, compound components built on it with default styles, and a few configured convenience components on top. See also [[b4-headless-components]].

## Loading states and skeleton screens {#b6-shimmer-ui}

When content takes time to arrive, the UI must show something. A **skeleton screen** (often called **shimmer UI** because of the moving highlight drawn across it) is a placeholder that has the same shape as the content it stands in for: grey bars where text will be, a circle where the avatar will be, a rectangle where the image will be.

Skeletons exist for two reasons. The first is **perceived performance**: a page that immediately shows its structure feels faster than a blank page with a spinner, because the user can already see where things will go. The second is **layout stability**. If the placeholder has the same dimensions as the final content, nothing jumps when data arrives, which protects Cumulative Layout Shift (CLS), one of the Core Web Vitals ([[b3-core-web-vitals]]). A spinner that is replaced by a 600-pixel list pushes everything below it down; a skeleton of 600 pixels does not.

```jsx title="Skeleton that matches the real layout"
function CommentSkeleton() {
  return (
    <li aria-hidden="true" style={{ display: "flex", gap: 8, height: 48 }}>
      <span className="skeleton" style={{ width: 32, height: 32, borderRadius: "50%" }} />
      <span className="skeleton" style={{ flex: 1, height: 14 }} />
    </li>
  );
}

function CommentList({ comments }) {
  const loading = comments === null;
  return (
    <section aria-busy={loading}>
      <h2>Comments</h2>
      {loading && <p className="visually-hidden" role="status">Loading comments</p>}
      <ul>
        {loading
          ? Array.from({ length: 3 }, (_, i) => <CommentSkeleton key={i} />)
          : comments.map((c) => <li key={c.id} style={{ height: 48 }}>{c.text}</li>)}
      </ul>
    </section>
  );
}

function App() {
  const [comments, setComments] = useState(null);
  useEffect(() => {
    const t = setTimeout(() => setComments([{ id: 1, text: "Nice write-up" }]), 1500);
    return () => clearTimeout(t);
  }, []);
  return <CommentList comments={comments} />;
}
```

```css title="skeleton.css"
.skeleton {
  display: block;
  background: linear-gradient(90deg, #e5e7eb 25%, #f3f4f6 50%, #e5e7eb 75%);
  background-size: 200% 100%;
  animation: shimmer 1.2s linear infinite;
}
@keyframes shimmer {
  to { background-position: -200% 0; }
}
@media (prefers-reduced-motion: reduce) {
  .skeleton { animation: none; }
}
```

Several details here are deliberate. The skeleton rows are `aria-hidden` because grey bars mean nothing to a screen reader; instead a visually hidden status message says "Loading comments", and `aria-busy` marks the region as updating. The shimmer animates `background-position`, and it is switched off for users who ask for reduced motion ([[b5-prefers-reduced-motion]]). Animating `background-position` is not compositor-only, so a page full of shimmering elements does repaint work; for very large skeleton grids, a transform-based highlight on a pseudo-element is cheaper ([[b5-compositor-safe-motion]]).

Skeletons are not always the right choice:

- For very fast responses (well under a few hundred milliseconds), a skeleton that flashes for one frame is worse than nothing. Delay showing it by around 200 ms, or keep the previous content on screen.
- When refreshing data that is already on screen, keep the old content and show a small inline indicator. Replacing real content with a skeleton during a refetch throws away information the user was reading. React's transitions ([[b4-transitions]]) and query libraries' "keep previous data" options support this.
- For actions with a known duration (an upload), a progress bar tells the user more.
- A skeleton must not lie about structure. If the number of items is unknown, show a small fixed number rather than a full page of placeholders that collapses to one result.

In React, skeletons often become the `fallback` of a `<Suspense>` boundary ([[b4-suspense-boundaries]]), and the placement of those boundaries decides which parts of the page appear together.

## Autocomplete / typeahead {#b6-widget-autocomplete}

An **autocomplete** (or typeahead) is a text input that suggests matches as the user types: a search box, a city picker, a user mention. It is the most frequently asked frontend LLD question because it touches almost everything: input handling, network, caching, race conditions, keyboard navigation and accessibility.

### Requirements and component split

Start by clarifying: are suggestions fetched from a server or filtered locally? Can the user submit free text, or must they pick a suggestion? How many results? Are results grouped (people, documents)? Then split the widget:

- `useAutocomplete` (controller hook): query state, debounced fetching, caching, highlighted index, open/closed state.
- `Combobox` input and `Listbox` popup (presentational): render what the hook gives them.
- A `renderItem` prop or slot, so callers decide how a suggestion looks (composition).

### Network: debounce, cancel, ignore stale

Sending a request on every keystroke wastes server capacity and causes flicker. **Debouncing** ([[b1-debounce]], [[b6-search-debounce]]) waits until the user pauses typing (commonly 150 to 300 ms) before searching. Debouncing reduces requests but does not solve ordering: requests still overlap, and the network does not promise responses in the order you sent them. If the user types `r`, pauses, then types `rea`, the slower response for `r` may arrive after the one for `rea` and overwrite the correct results.

The fix is **latest request wins**: give each request an identity and commit a response only if it belongs to the newest request. The program below makes shorter queries deliberately slower so responses arrive out of order:

```js title="latest-wins.js"
// Latest-request-wins: only the newest query may commit results.
function createAutocomplete(search) {
  let latest = 0;
  return async function onInput(query, render) {
    const id = ++latest;
    const results = await search(query);
    if (id !== latest) {
      console.log(`dropped stale results for "${query}"`);
      return;
    }
    render(query, results);
  };
}

// Fake server: shorter queries are slower, so responses arrive out of order.
const fakeSearch = (q) =>
  new Promise((resolve) =>
    setTimeout(() => resolve([`${q}1`, `${q}2`]), 300 - q.length * 100));

const onInput = createAutocomplete(fakeSearch);
const render = (q, r) => console.log(`render "${q}":`, r);
onInput("r", render);
onInput("re", render);
onInput("rea", render);
```

```output
render "rea": [ 'rea1', 'rea2' ]
dropped stale results for "re"
dropped stale results for "r"
```

The response for `rea` arrives first (after 0 ms), and the slower responses for `re` and `r` are discarded because their `id` is no longer the latest. In a real browser you would also pass an `AbortSignal` to `fetch` and abort the previous request ([[b3-abort-fetch]]), which saves bandwidth; the identity check is still worth keeping because some transports cannot be cancelled and a response may already be in flight. See [[b3-race-conditions-fetch]] for the general pattern.

**Caching** results by query string makes backspacing instant: the user typed `react`, deleted to `rea`, and `rea` was already fetched. Bound the cache (for example the last 50 queries) so a long session does not grow memory without limit. For local data, filtering in memory may be enough; for tens of thousands of items, do the filtering off the main thread or on the server. Prefetching likely next queries is covered in [[b6-search-prefetch]].

### Keyboard and accessibility

The WAI-ARIA Authoring Practices "combobox" pattern defines the expected behaviour. The input has `role="combobox"`, `aria-expanded` saying whether the popup is open, `aria-controls` pointing at the listbox, and `aria-autocomplete="list"`. The popup has `role="listbox"` with `role="option"` children. Crucially, **focus stays in the input** while the user moves through suggestions; the input's `aria-activedescendant` names the id of the highlighted option so screen readers announce it.

| Key | Behaviour |
|---|---|
| Down / Up arrow | Open the list if closed; move the highlight, usually wrapping at the ends |
| Enter | Select the highlighted option |
| Escape | Close the list; a second Escape commonly clears the input |
| Tab | Close the list and move focus on normally |

Also announce the result count through a polite live region ("5 suggestions available"), highlight the matched part of each suggestion with real text (not only colour), and handle the empty state ("No matches for `xyz`") and the error state ("Search is unavailable, try again") as distinct cases. When the matched text is highlighted by injecting HTML, escape the server's strings first; rendering raw server HTML in suggestions is an XSS hole ([[b6-untrusted-html]]).

```mermaid title="Autocomplete data flow"
flowchart LR
  A[Keystroke] --> B["Debounce 200 ms"]
  B --> C{"In cache?"}
  C -- yes --> F[Render list]
  C -- no --> D["fetch with AbortSignal, request id"]
  D --> E{"id is latest?"}
  E -- yes --> G[Store in cache] --> F
  E -- no --> H[Discard]
```

## Dropdown menu {#b6-widget-dropdown}

A **dropdown menu** is a button that opens a list of actions or choices: "More actions", a profile menu, a sort picker. First decide which widget it actually is, because the ARIA roles differ. A **menu button** opens a list of *actions* (Rename, Duplicate, Delete) and uses `role="menu"` with `role="menuitem"` children. A **select-like listbox** chooses a *value* (Sort by: Newest) and uses the listbox pattern. A plain disclosure of links (a site navigation submenu) should usually stay as a button plus a list of links, with no menu role at all; ARIA menu roles imply application-style keyboard behaviour that link lists do not need.

For a menu button:

- The trigger is a `<button>` with `aria-haspopup="menu"` and `aria-expanded`.
- Opening the menu moves focus to the first item (or the last, when opened with Up arrow).
- Arrow keys move between items, Home and End jump to the ends, and typing a letter jumps to the next item starting with it (**typeahead**).
- Escape closes the menu and returns focus to the trigger. Selecting an item does the same.
- Clicking outside closes the menu. Tab closes it and moves focus on.

Focus inside the menu is usually managed with a **roving tabindex**: the active item has `tabIndex={0}` and the rest `tabIndex={-1}`, and the arrow-key handler moves real DOM focus. The alternative, `aria-activedescendant`, keeps DOM focus on the container and is the norm for comboboxes, where focus must stay in the text input.

```jsx title="Menu keyboard handling"
function Menu({ items, onSelect, onClose }) {
  const refs = useRef([]);
  const [active, setActive] = useState(0);
  useEffect(() => { refs.current[active]?.focus(); }, [active]);

  function onKeyDown(e) {
    const last = items.length - 1;
    const moves = {
      ArrowDown: active === last ? 0 : active + 1,
      ArrowUp: active === 0 ? last : active - 1,
      Home: 0,
      End: last,
    };
    if (e.key in moves) { e.preventDefault(); setActive(moves[e.key]); }
    else if (e.key === "Escape") onClose();
    else if (e.key.length === 1) {
      // Typeahead: jump to the next item starting with the typed letter.
      const start = (active + 1) % items.length;
      const order = [...items.slice(start), ...items.slice(0, start)];
      const hit = order.find((it) => it.toLowerCase().startsWith(e.key.toLowerCase()));
      if (hit) setActive(items.indexOf(hit));
    }
  }

  return (
    <ul role="menu" onKeyDown={onKeyDown}>
      {items.map((item, i) => (
        <li key={item} role="menuitem" tabIndex={i === active ? 0 : -1}
            ref={(el) => (refs.current[i] = el)}
            onClick={() => onSelect(item)}>
          {item}
        </li>
      ))}
    </ul>
  );
}

function App() {
  const [open, setOpen] = useState(false);
  const [last, setLast] = useState("nothing yet");
  const triggerRef = useRef(null);
  const close = () => { setOpen(false); triggerRef.current?.focus(); };
  return (
    <div>
      <button ref={triggerRef} aria-haspopup="menu" aria-expanded={open}
              onClick={() => setOpen((o) => !o)}>
        Actions
      </button>
      {open && (
        <Menu items={["Rename", "Duplicate", "Delete"]} onClose={close}
              onSelect={(item) => { setLast(item); close(); }} />
      )}
      <p>Last action: {last}</p>
    </div>
  );
}
```

The `onKeyDown` handler is a small state machine over `active`; the effect turns each change into real focus. `Escape` and selection both go through `close`, which returns focus to the trigger so a keyboard user is not left focused on a removed element (focus would otherwise fall back to `<body>`).

**Positioning** is the other half. A menu near the bottom of the viewport must flip upward, and a menu inside a container with `overflow: hidden` gets clipped. Common solutions are rendering the popup in a portal ([[b4-portals]]) positioned with a library such as Floating UI, or, in browsers that support them, the native Popover API (`popover` attribute, which places the element in the top layer) and CSS anchor positioning. Anchor positioning's browser support was still incomplete as of 2025, so check support before relying on it. With a portal, remember that "click outside" detection must treat clicks inside the portal as inside the menu, and that React events bubble through the React tree, not the DOM tree ([[b4-portal-events]]).

## Image carousel {#b6-widget-carousel}

An **image carousel** shows one (or a few) of many slides at a time, with previous and next controls, often indicator dots, sometimes swipe and autoplay. It looks simple and hides several traps.

**State.** The core state is a single `index`. Everything else is derived: which slide is visible, whether "previous" is disabled (in a non-looping carousel), which dot is current. Infinite looping is a design choice; if you loop, compute `(index + 1) % slides.length`, and if you want the visual wrap to animate seamlessly, a common technique clones the first and last slides at the ends and silently jumps after the transition.

**Rendering and performance.** Move the track with `transform: translateX(...)` rather than `left`, because transforms are handled by the compositor without layout ([[b5-compositor-safe-motion]]). Alternatively, CSS scroll snap (`scroll-snap-type: x mandatory` on the track, `scroll-snap-align` on slides) gives native swipe physics and keyboard scrolling with very little JavaScript. Images are the expensive part: load the current slide eagerly, give it explicit `width` and `height` (or an `aspect-ratio`) to prevent layout shift, mark later slides `loading="lazy"`, and preload the next slide so it is ready when the user clicks. Serve responsive images with `srcset` so a phone does not download a desktop-sized photo. A carousel at the top of a page is often the Largest Contentful Paint element, so the first image deserves `fetchpriority="high"`.

**Accessibility.** Following the WAI-ARIA carousel pattern, the container is a region with `aria-roledescription="carousel"` and a label; each slide is a group labelled like "3 of 8". Previous and next are real buttons with text labels. **Autoplay** is the biggest problem: moving content is hard to read for many users and WCAG 2.2 (success criterion 2.2.2, Pause, Stop, Hide) requires a way to pause content that moves automatically for more than five seconds. Provide a visible pause button, stop rotation while the carousel has keyboard focus or the pointer is over it, and do not autoplay for users with reduced-motion preference. While autoplaying, the live region should be `aria-live="off"` (otherwise every rotation is announced), switching to `polite` when the user drives it manually.

**Touch.** Swipe detection uses pointer events: record the start x, compare on `pointerup`, and treat a horizontal movement above a threshold (say 50 pixels) as a swipe, while letting vertical movement scroll the page. With scroll snap the browser does this for you.

> [!WARNING] Carousels and content
> Product teams often put important announcements in slide 4 of an autoplaying hero carousel, where few users ever see them. In a design discussion it is fair to mention that a static hero or a horizontally scrollable list is often a better product choice.

## Modal dialog {#b6-widget-modal}

A **modal dialog** is a window over the page that blocks interaction with everything behind it until it is dismissed: a confirmation, a form, an image viewer. "Modal" is the key property: while it is open, the rest of the page is **inert**, meaning it cannot be clicked, focused or read by assistive technology.

Getting this right by hand used to require a lot of code: a focus trap, `aria-hidden` on every sibling of the dialog, scroll locking, a portal to escape stacking contexts, Escape handling, and restoring focus afterwards. Modern browsers do most of it with the native `<dialog>` element. Calling `dialog.showModal()`:

- puts the dialog in the **top layer**, above every `z-index` and outside any `overflow: hidden` ancestor, so no portal or stacking-context battle is needed ([[b5-stacking-context]]);
- makes the rest of the document inert;
- moves focus into the dialog (to the element with `autofocus`, or the first focusable element);
- closes on Escape, firing a `cancel` and then a `close` event;
- provides a `::backdrop` pseudo-element for the dimmed overlay.

When the dialog closes, browsers return focus to the element that was focused before it opened. `<dialog>` with `showModal()` has been supported in all major browsers since 2022 (Safari 15.4).

```jsx title="Modal built on the native dialog element"
function Modal({ open, onClose, title, children }) {
  const ref = useRef(null);
  useEffect(() => {
    const dialog = ref.current;
    if (open && !dialog.open) dialog.showModal();
    if (!open && dialog.open) dialog.close();
  }, [open]);
  return (
    <dialog
      ref={ref}
      aria-labelledby="modal-title"
      onClose={onClose} // fires for Escape and for dialog.close()
      onClick={(e) => { if (e.target === ref.current) onClose(); }} // backdrop click
    >
      <h2 id="modal-title">{title}</h2>
      {children}
      <button onClick={onClose}>Close</button>
    </dialog>
  );
}

function App() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button onClick={() => setOpen(true)}>Delete project</button>
      <Modal open={open} onClose={() => setOpen(false)} title="Delete project?">
        <p>This removes all 12 files. It cannot be undone.</p>
      </Modal>
    </>
  );
}
```

Two details explain the code. React state (`open`) is the source of truth, and the effect synchronises the imperative `showModal()`/`close()` calls with it ([[b4-appropriate-imperative-apis]]). The `onClose` handler keeps state in sync when the browser closes the dialog itself (Escape). The backdrop click works because a click on the `::backdrop` is reported with the `<dialog>` element itself as the target; clicks on content inside have a child as the target. This assumes the dialog has no padding area the user could click; a common refinement wraps content in an inner element that fills the dialog.

Design decisions that remain yours:

- **Labelling.** `aria-labelledby` points at the title; `aria-describedby` at the explanation for alert-style confirmations. For destructive confirmations the WAI-ARIA `alertdialog` role is appropriate.
- **Initial focus.** For a destructive confirmation, focus the safe action (Cancel), not Delete.
- **Scroll locking.** A modal dialog makes the page inert but does not stop the page scrolling under it on every browser; a common fix is `overflow: hidden` on `<html>` while open (some sites use `html:has(dialog[open])` in CSS).
- **Nested and stacked modals.** Avoid them where possible; the top layer stacks them correctly, but users lose context.
- **Async actions.** A "Save" inside a modal needs a pending state, must prevent double-submission, and should keep the dialog open with an error message on failure rather than closing and losing input.

If you must support environments without `<dialog>`, the manual approach is a portal, `role="dialog"` with `aria-modal="true"`, a focus trap ([[b3-focus-trap]]), the `inert` attribute on the rest of the app, Escape handling and focus restoration. See [[b4-accessible-modals]] for the React-specific details.

## Data table {#b6-widget-data-table}

A **data table** displays records in rows and columns with operations such as sorting, filtering, pagination, column resizing, row selection and sometimes inline editing. Admin panels, analytics dashboards and spreadsheets-lite are full of them.

### Configuration, not composition, for columns

This is the classic case where configuration wins ([[b6-composition-boundaries]]). The table is driven by **column definitions**: an array of objects describing each column's key, header, how to read its value, whether it sorts, and how to render a cell. The renderer stays generic; adding a column is adding an object.

```js title="table-model.js"
const columns = [
  { key: "name", header: "Name", sortable: true },
  { key: "plan", header: "Plan", sortable: false },
  { key: "mrr", header: "Monthly revenue", sortable: true,
    format: (v) => `$${v.toLocaleString("en-US")}` },
];

const rows = [
  { id: 1, name: "Acme", plan: "Pro", mrr: 1200 },
  { id: 2, name: "Globex", plan: "Team", mrr: 300 },
  { id: 3, name: "Initech", plan: "Pro", mrr: 2500 },
];

// Derived view: sorting and filtering never mutate the source rows.
function view(rows, { sortKey, direction, filter }) {
  const filtered = rows.filter((r) =>
    r.name.toLowerCase().includes(filter.toLowerCase()));
  if (!sortKey) return filtered;
  const sign = direction === "asc" ? 1 : -1;
  return [...filtered].sort((a, b) =>
    a[sortKey] < b[sortKey] ? -sign : a[sortKey] > b[sortKey] ? sign : 0);
}

for (const r of view(rows, { sortKey: "mrr", direction: "desc", filter: "" })) {
  console.log(columns.map((c) => (c.format ? c.format(r[c.key]) : r[c.key])).join(" | "));
}
```

```output
Initech | Pro | $2,500
Acme | Pro | $1,200
Globex | Team | $300
```

The table's state is small: `sortKey`, `direction`, `filter`, `page`, `selectedIds`. The displayed rows are **derived** from source data plus that state on every render, never stored separately, so they cannot drift out of sync ([[b6-derived-normalized]]). Selection is stored as a set of **ids**, not row indexes, because indexes change whenever the sort or filter changes.

### Client-side or server-side

For a few thousand rows, sorting and filtering in the browser is fine. Beyond that, or when the data set is larger than you want to download, the server must do it: the table's sort, filter and page become **query parameters**, and they belong in the URL so a filtered view can be bookmarked and shared ([[b6-client-server-url-state]]). Pagination contracts (offset versus cursor) are covered in [[b6-cursor-vs-offset]]. When the server is in charge, remember the stale-response problem from the autocomplete section: clicking "sort by revenue" twice quickly must not let the first response win.

### Rendering many rows

Rendering 10,000 `<tr>` elements makes the first render slow and scrolling janky. **Virtualization** ([[b4-virtualization]], [[b6-virtualization-sd]]) renders only the rows in view plus a small buffer, positioning them inside a container whose height equals the full list. It works best with fixed row heights; variable heights need measurement. Virtualization has accessibility costs: rows that are not rendered do not exist for screen readers or for the browser's find-in-page, so set `aria-rowcount` and `aria-rowindex` on the table and rows to communicate the true size.

### Accessibility

Use a real `<table>` with `<th scope="col">` headers so screen readers announce the column header with each cell. A sortable header contains a `<button>`, and the `<th>` carries `aria-sort="ascending"`, `"descending"` or nothing. Selection checkboxes need labels ("Select Acme"). If the table supports cell-by-cell arrow-key navigation like a spreadsheet, it becomes an ARIA `grid`, which is far more work; a plain table where Tab moves between interactive controls is enough for most products. On narrow screens, either allow horizontal scrolling inside a labelled, focusable region, or reflow each row into a card.

## Poll widget {#b6-widget-poll}

A **poll widget** asks a question with a few options, lets the user vote, and then shows results as percentages and bars. It is a common short LLD question because it is small enough to finish yet still tests state design, optimistic updates, real-time results and accessibility.

**State and data model.** The server owns the poll: `{ id, question, options: [{ id, label, votes }], totalVotes, userVoteOptionId, closesAt }`. The client owns only the transient selection before submission. Percentages are derived from vote counts, never stored. The widget has explicit states: `loading`, `voting` (choice not yet submitted), `submitting`, `results`, `closed`, `error`.

**Rounding.** Naively rounding each percentage often produces totals of 99 or 101, which users notice. **Largest-remainder rounding** floors every value and then gives the leftover points to the options with the largest fractional parts:

```js title="poll-percentages.js"
function percentages(counts) {
  const total = counts.reduce((a, b) => a + b, 0);
  if (total === 0) return counts.map(() => 0);
  // Largest-remainder rounding so the shown numbers always add up to 100.
  const raw = counts.map((c) => (c * 100) / total);
  const floored = raw.map(Math.floor);
  let left = 100 - floored.reduce((a, b) => a + b, 0);
  const order = raw
    .map((r, i) => [r - Math.floor(r), i])
    .sort((a, b) => b[0] - a[0]);
  for (const [, i] of order) {
    if (left-- <= 0) break;
    floored[i]++;
  }
  return floored;
}
console.log(percentages([1, 1, 1]).join(", "));
console.log(percentages([2, 1, 0]).join(", "));
console.log(percentages([0, 0]).join(", "));
console.log([1, 1, 1].map((c) => Math.round((c * 100) / 3)).join(", "));
```

```output
34, 33, 33
67, 33, 0
0, 0
33, 33, 33
```

The last line shows the naive approach summing to 99. The zero-vote case is handled explicitly so the code never divides by zero.

**Voting.** Submitting a vote is a good candidate for an **optimistic update** ([[b6-optimistic-sd]]): show results immediately with the user's vote counted, and roll back with an error message if the server rejects it. The request should carry an **idempotency key** or rely on the server enforcing one vote per user, so a retry after a timeout cannot count twice. The server, not the client, enforces "one vote per user" and the closing time; the client hides the vote button after `closesAt` only as a convenience.

**Live results.** For a poll during a live event, results change while the user watches. Polling every few seconds is simple; Server-Sent Events or WebSockets suit high-traffic live polls ([[b6-polling-vs-push]]). Merge incoming counts into the server-owned data and let the percentages re-derive.

**Accessibility.** The options are a native radio group inside a `<fieldset>` with the question as `<legend>`, and a submit button. Results bars must not rely on bar length alone: show the percentage as text, and if using `<progress>` or `<meter>`, label each one with its option. Announce "Vote recorded" through a status region.

## Accordion {#b6-widget-accordion}

An **accordion** is a vertically stacked set of headings, each of which expands or collapses a panel of content: FAQ pages, settings groups, filter sidebars.

The simplest correct accordion uses native HTML: each item is a `<details>` element with a `<summary>`. The browser handles toggling, keyboard activation (Enter and Space on the summary) and the expanded state for assistive technology. Since 2024 most browsers also support the `name` attribute on `<details>`: items sharing a name form an exclusive group, so opening one closes the others, with no JavaScript. Native `<details>` content is also found by the browser's find-in-page in Chromium-based browsers, which opens the matching item.

When the design requires custom behaviour, build it as a **compound component** ([[b6-compound-headless]]) following the WAI-ARIA accordion pattern: each header is a heading element (`<h3>`, at the level that fits the page outline) containing a `<button>`; the button has `aria-expanded` and `aria-controls`; the panel has an id, optionally `role="region"` with `aria-labelledby` pointing back at the button (recommended only when there are few panels, since many regions clutter landmark navigation).

Design decisions to name:

- **Single or multiple open.** Store `openIds` as a set for multiple, or a single `openId` for exclusive. Make it controllable: accept `value` and `onChange` props so a parent can open a specific item, for example from a URL hash such as `#returns-policy`.
- **Mounting.** Unmounting closed panels saves work for heavy content but loses internal state (a half-typed form) and hides content from find-in-page. Keeping them mounted with the `hidden` attribute preserves state. The `hidden="until-found"` value, supported in Chromium browsers, keeps content hidden but searchable and fires a `beforematch` event so you can expand it.
- **Animation.** Animating `height` from 0 to `auto` was historically impossible in CSS; techniques include animating `grid-template-rows` from `0fr` to `1fr`, or newer `interpolate-size: allow-keywords` in recent Chromium. Respect reduced motion.
- **Keyboard.** Tab and Shift+Tab move between header buttons; Enter and Space toggle. The pattern lists Up/Down arrows and Home/End between headers as optional.

## Nested comments {#b6-widget-nested-comments}

A **nested comments** widget shows a discussion where replies sit under the comment they answer, forming a tree: Reddit threads, GitHub discussions, blog comments. The interesting parts are the data model, rendering a tree efficiently, and loading very large threads.

**Data model.** The server usually stores comments flat, each with a `parentId`. The API can return either a flat list (the client builds the tree) or a nested structure. A flat list is easier to cache, update and paginate; the client turns it into a tree with one pass using a map:

```js title="comment-tree.js"
const rows = [
  { id: 1, parentId: null, text: "Great post" },
  { id: 2, parentId: 1, text: "Agreed" },
  { id: 3, parentId: null, text: "Typo in para 2" },
  { id: 4, parentId: 2, text: "Same here" },
];

function buildTree(flat) {
  const byId = new Map(flat.map((c) => [c.id, { ...c, replies: [] }]));
  const roots = [];
  for (const node of byId.values()) {
    if (node.parentId === null) roots.push(node);
    else byId.get(node.parentId)?.replies.push(node);
  }
  return roots;
}

function print(nodes, depth = 0) {
  for (const n of nodes) {
    console.log(`${"  ".repeat(depth)}- ${n.text}`);
    print(n.replies, depth + 1);
  }
}
print(buildTree(rows));
```

```output
- Great post
  - Agreed
    - Same here
- Typo in para 2
```

Building the map first makes the whole step O(n), and it works whatever order the rows arrive in. The optional chaining `?.` silently drops replies whose parent was not loaded (deleted or on another page); a production version would decide deliberately whether to show them as orphans. In client state, it is often better to keep the comments **normalized** (a map from id to comment plus each comment's child ids) rather than a nested tree, because editing or liking a deeply nested comment then updates one entry instead of copying every ancestor ([[b6-derived-normalized]]).

**Rendering.** A `Comment` component renders itself and then maps its replies to more `Comment` components, which is natural recursion. Limit visual depth: beyond three to five levels, indentation leaves no room on mobile, so deeper replies are flattened or replaced with a "Continue this thread" link that opens the subtree on its own. Each comment needs a stable `key` (its id), and memoizing the `Comment` component ([[b4-react-memo]]) prevents a new reply from re-rendering hundreds of unrelated comments, provided props are stable.

**Loading large threads.** Popular threads have thousands of comments. Load top-level comments in pages (cursor pagination), with a limited number of replies each, and a "Load 23 more replies" button that fetches a subtree on demand. Sorting (top, newest) is a server concern.

**Interactions.** Replying inserts the new comment optimistically with a temporary id and a pending style, then swaps in the server's id on success ([[b6-optimistic-sd]]). Deleting a comment with replies usually keeps a placeholder ("[deleted]") so the replies keep their context. Collapsing a thread is local UI state keyed by comment id. Comment bodies are user content: render them as text, or if Markdown is allowed, sanitize the generated HTML ([[b6-untrusted-html]]).

**Accessibility.** Use nested lists (`<ul>` inside `<li>`) or `<article>` elements so the structure is real, not only visual indentation; give each collapse button `aria-expanded`, and label reply forms with the author being replied to.

## Rich text editor {#b6-widget-rich-text}

A **rich text editor** lets users write formatted content: bold, links, lists, headings, sometimes images, mentions and tables. Email composers, CMSs, Notion and Google Docs are all rich text editors. It is the hardest widget in this lesson, and an interviewer asking about it is mainly checking whether you understand *why* it is hard.

### Why contenteditable alone is not enough

Browsers offer `contenteditable`, which makes any element editable, and the old `document.execCommand("bold")` API to format the selection. `execCommand` is deprecated in the specifications (still present in browsers for compatibility), and both produce inconsistent HTML across browsers: one browser wraps bold text in `<b>`, another in `<strong>` or a styled `<span>`; pressing Enter may create `<div>`, `<p>` or `<br>`. If the DOM is your source of truth, you inherit all of that inconsistency, and features such as undo, collaborative editing or "save as Markdown" become very hard.

### The model-view architecture

Modern editors (ProseMirror and Tiptap built on it, Lexical, Slate, Quill) separate a **document model** from the DOM:

1. The **model** is a structured, schema-checked tree: paragraphs containing text runs with marks (`bold`, `link`), headings, list items. The **schema** decides what is allowed (a heading cannot contain a list).
2. User input is intercepted, mostly through the `beforeinput` event, which describes the intent (`insertText`, `deleteContentBackward`, `formatBold`), and turned into a **transaction** on the model.
3. The editor applies the transaction to produce a new model state and re-renders the changed part of the DOM, then restores the **selection** (the cursor and highlighted range), which is itself part of the editor state.

```mermaid title="Editor update loop"
flowchart LR
  A["User input: beforeinput, keydown, paste"] --> B["Command creates transaction"]
  B --> C["New editor state: model + selection"]
  C --> D["Render changed nodes to the DOM"]
  C --> E["Undo history stores the transaction"]
  D --> F["Restore browser selection"]
```

This design gives undo and redo almost for free (keep a history of transactions and their inverses), consistent output (serialize the model to HTML, Markdown or JSON), and a path to collaboration (transactions can be sent to other clients and merged using Operational Transformation or CRDTs; see [[b6-practice-google-docs]]).

### Hard parts to mention

- **IME composition.** Users typing Chinese, Japanese or Korean compose characters through an Input Method Editor; between `compositionstart` and `compositionend` the editor must not interfere with the DOM, or the composition breaks.
- **Paste.** Pasted HTML from Word or a web page is full of styles and unknown elements. Parse it into the schema, discarding what the schema does not allow, and sanitize it; pasted HTML is a classic XSS vector ([[b6-untrusted-html]]).
- **Storage format.** Store the model as JSON (lossless, versionable) rather than raw HTML, and render to HTML on output with sanitization.
- **Performance.** Long documents need incremental rendering: re-render only changed blocks, and for very long documents consider virtualizing blocks.
- **Accessibility.** The editable region needs `role="textbox"` with `aria-multiline="true"` and a label (native `contenteditable` exposes a textbox in most browsers, but the label is still yours); the toolbar uses the ARIA toolbar pattern with a roving tabindex, and toggle buttons expose `aria-pressed`. Keyboard shortcuts (Ctrl/Cmd+B) must be documented and should not override assistive-technology shortcuts.
- **Plugins.** Mentions, slash commands and embeds are best built as plugins that add schema nodes, input rules and UI, so the core stays small.

In almost every real product the right answer is to build on an established editor framework; the interview value is in explaining the model-view split, transactions, selection, IME and sanitization, not in writing one from scratch.

## In real systems

Component architecture in production usually has three visible layers. A **design system** package provides headless hooks and styled primitives (often both), versioned and owned by a platform team ([[b6-design-systems-sd]]). **Feature packages or folders** own their pages, controller hooks and API adapters, exposing a public entry point. An **application shell** handles routing, identity, error reporting and code-splitting by route.

Widgets such as modals, menus and comboboxes are rarely built from scratch any more: teams pick Radix, React Aria, Headless UI, Downshift or the browser's native `<dialog>`, `<details>` and popover, because the accessibility details above are expensive to get right. Teams still need to understand those details to choose and configure the library well, which is why interviews ask about them.

## Trade-offs and alternatives

- **Abstraction cost.** Splitting into primitives, feature components and hooks adds files and vocabulary. For a one-screen prototype or a short-lived campaign page, a single component is clearer. Introduce layers when the second caller or the second contributor appears.
- **Composition vs configuration.** Composition scales with variety but gives callers enough freedom to break consistency; configuration enforces consistency but grows props.
- **Headless vs styled.** Headless gives full visual control at the cost of more work per use.
- **Native elements vs custom.** `<dialog>`, `<details>` and `<select>` give accessibility for free but limit styling (customisable `<select>` styling is arriving in Chromium); custom widgets give full control but you own every keyboard and screen-reader detail.
- **Shared platform as bottleneck.** If the design-system team must approve every feature change, central ownership slows everyone down; keep business decisions inside features.

## Common mistakes

> [!MISTAKE] Primitives that fetch
> A `UserAvatar` that calls the user API itself looks convenient until a list of 50 comments makes 50 requests and the avatar cannot be used in a storybook or email preview. Pass data in; let the feature fetch once.

- **Booleans instead of states.** `isLoading`, `isError` and `data` as three independent variables allow impossible combinations (loading and error at once). Use one `status` value or a query library that models it.
- **Index as key or as selection id.** Sorting or filtering then attaches state to the wrong row ([[b4-index-key-danger]]).
- **Ignoring stale responses.** Autocomplete, filters and route changes all need a latest-wins guard or cancellation.
- **Custom widgets without keyboard support.** A `div` with `onClick` is not a button: it cannot be focused or activated by keyboard. Start from native elements.
- **Forgetting focus return.** Closing a menu or modal without returning focus to the trigger leaves keyboard users at the top of the page.
- **Skeletons that do not match.** A skeleton of a different size causes the layout shift it was meant to prevent.

## Interview perspective

A widget LLD round typically runs: clarify requirements, sketch the component tree and which component owns which state, define the props (the component's API), walk through the data flow including network, then cover keyboard, accessibility, performance and failure states.

**"Design an autocomplete."** Strong answers cover debounce, cancellation plus a latest-wins guard, a bounded cache, the combobox ARIA pattern with `aria-activedescendant`, empty and error states, and escaping highlighted text. A follow-up is often "what if results come from three sources?": fetch in parallel and render groups as they arrive, or wait with a timeout.

**"Design a reusable modal for our design system."** Mention native `<dialog>` and why (top layer, inert, Escape, focus), a controlled `open` prop plus `onClose`, labelling, initial focus for destructive actions, scroll locking and async actions inside the modal.

**"How would you structure a large feature?"** Talk about dependency direction, controller hooks, explicit states, feature boundaries with public entry points, and error boundaries per widget.

Strong signals are naming state ownership explicitly, describing degraded modes (slow network, failure, empty), and treating accessibility as part of the design rather than an afterthought.

## Practice

1. Take a component in a project you know with more than ten props. Classify each prop as variant configuration, content (could be composition) or business logic (belongs in a controller). Redesign its API.
2. Build `Accordion` as a compound component with `Accordion.Item`, `Accordion.Header` and `Accordion.Panel`, supporting both single and multiple open modes, controlled and uncontrolled.
3. Extend the latest-wins autocomplete with an `AbortController` per request and a cache limited to 20 entries (evict the oldest).
4. Write a poll widget that votes optimistically and rolls back on a simulated 500 response.
5. Extend the comment-tree builder to sort each level by `createdAt` and to cap depth at 3, flattening deeper replies into their depth-3 ancestor.

```quiz
Q: An autocomplete debounces input by 250 ms, yet users still occasionally see results for an older query. What is the missing piece?
- [ ] A longer debounce delay
- [x] A latest-request-wins guard or cancellation, because responses can arrive out of order
- [ ] Caching results by query
- [ ] Moving the fetch into a `useLayoutEffect`
> Debouncing reduces how many requests are sent but does not control the order in which responses come back. If two requests overlap, the older one can finish last and overwrite the newer results. Tagging each request with an id (or aborting the previous one) and committing only the latest fixes it. A longer delay only makes overlap rarer.
```

```quiz
Q: Why does a headless component library return prop getters such as `getToggleProps()` instead of rendering a button itself?
- [ ] Prop getters are faster to render
- [ ] React cannot render buttons from a hook
- [x] The caller keeps full control of markup and styling while the library guarantees the behaviour and ARIA wiring
- [ ] It avoids the need for state
> Headless means the library owns behaviour (state, event handlers, `aria-expanded`, ids) and the caller owns every element. Prop getters are how the behaviour is attached to the caller's elements, and good ones merge the caller's own handlers. Rendering a button would take away the visual freedom that is the point of the pattern.
```

```quiz
Q: What is the main reason to use `dialog.showModal()` instead of a positioned `div` for a modal?
- [ ] It looks better by default
- [x] The browser places it in the top layer, makes the rest of the page inert, moves focus in and handles Escape
- [ ] It works without JavaScript
- [ ] It automatically locks page scrolling in all browsers
> `showModal()` provides the hard accessibility and stacking behaviour natively: top layer above any z-index, inert background, initial focus, Escape to close and focus restoration. Scroll locking is the tempting wrong answer; the page can still scroll behind the dialog in some browsers, so you may need to add that yourself.
```

```quiz
Q: A data table stores selected rows as an array of row indexes. What bug appears?
- [ ] Selection is lost on every render
- [x] After sorting or filtering, the selection points at different rows
- [ ] Indexes cannot be stored in React state
- [ ] Checkboxes stop being keyboard accessible
> Indexes describe positions in the current view, and sorting or filtering changes which record sits at each position. Storing stable record ids keeps the selection attached to the right records whatever the view.
```

## Quick revision {#quick-revision}

- Component tree = dependency graph. Stable primitives at the leaves, volatile orchestration at a feature boundary. Primitives never import features.
- Three layers: presentational primitives, feature components, controllers (custom hooks). Model async work as explicit states; guard against stale responses; error boundaries per route and risky widget.
- Configuration (props and flags) for few, known variants and data-driven components; composition (`children`, slots) for varying content. Watch for prop explosion.
- Compound components share hidden state through context (Tabs, Accordion, Menu). Headless hooks return state plus prop getters; caller owns all markup.
- Skeletons match final layout (prevents CLS), are `aria-hidden` with a status message, respect reduced motion, appear after a short delay, and are not used to replace content during refetch.
- Autocomplete: debounce, abort plus latest-wins, bounded cache, combobox pattern with `aria-activedescendant`, empty/error states, escape highlighted text.
- Dropdown: menu (actions) vs listbox (values) vs link list. Arrow keys, Home/End, typeahead, Escape returns focus. Portal or Popover API for positioning.
- Carousel: one `index`, transforms or scroll snap, lazy-load later images, eager first image, pause control for autoplay (WCAG 2.2.2).
- Modal: native `<dialog>` + `showModal()` gives top layer, inert background, focus, Escape. Still yours: labels, initial focus, scroll lock, async save.
- Data table: column definitions; derive the visible rows; select by id; server-side sort/filter/page in the URL; virtualize with `aria-rowcount`.
- Poll: server owns counts; derive percentages with largest-remainder rounding; optimistic vote with idempotency; radio group in a fieldset.
- Accordion: `<details name>` for native exclusive groups; custom = heading + button with `aria-expanded`; decide single/multiple and mount strategy.
- Nested comments: flat list with `parentId`, build tree with a map in O(n), normalize in state, cap depth, paginate subtrees, sanitize content.
- Rich text: model-view split, schema, transactions from `beforeinput`, selection in state, undo history, IME composition, sanitize paste, store JSON.

## Key takeaways {#key-takeaways}

- Good component architecture keeps changes local by making dependencies point from volatile features to stable primitives.
- Every component should have a clear owner, a clear contract (props and events) and explicit states for loading, empty and failure.
- Choose composition when content varies and configuration when variations are few; compound and headless patterns separate behaviour from appearance.
- Widget design is mostly about state ownership, keyboard behaviour, accessibility and failure handling; the visual layer is the easy part.
- Prefer native elements (`<dialog>`, `<details>`, `<button>`) and proven headless libraries, and understand the behaviour well enough to explain and configure them.
- Network-backed widgets must handle out-of-order responses, and skeletons must match the real layout to avoid shifting it.
