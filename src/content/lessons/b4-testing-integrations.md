---
summary: Real components depend on context providers, a router and often a store. You will learn how to render components inside real providers in tests, how to drive and assert on routing with a memory router, and how to test Redux-connected components with a fresh real store per test — plus how to package all of it into one reusable render helper.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why components that use context, routing or a store fail when rendered alone and how wrappers fix it
  - Test context consumers and providers with real providers and controlled values
  - Test navigation, route params and protected routes with MemoryRouter or createMemoryRouter
  - Test Redux-connected components with a real store created per test and preloaded state
  - Build a renderWithProviders helper and decide what it should accept
---

## Introduction

Components in a real app rarely stand alone. A header reads the current user from an `AuthContext`. A product page reads `:productId` from the URL with `useParams` and links elsewhere with `<Link>`. A cart badge reads a count from a Redux store with `useSelector`. Render any of these with a bare `render(<Component />)` and the test crashes: the hooks look for a provider above them in the tree and find none.

The tempting fix is to mock the hooks — make `useSelector` return `3`, make `useParams` return `{ productId: '42' }`. That makes the error go away but turns the test into a check of the component in a world that does not exist: if the selector is wrong, or the route path does not define `:productId`, the test still passes. The approach this lesson teaches instead is to **render inside real providers** with **controlled starting values**: a real context provider with a test value, a real in-memory router at a chosen URL, a real store with preloaded state. Your component, hooks and selectors all run for real.

Versions used: React 19.2, `@testing-library/react` 16.3, `@testing-library/user-event` 14.6, React Router 7.x (the `react-router` package) and Vitest 4.1. The context and router examples were run; the Redux examples use Redux Toolkit 2.x and React Redux 9.x and were not run here, because those packages are not installed in this project.

## Before you start

- [[b4-testing-library]] — `render`, the `wrapper` option, role queries and `userEvent`.
- [[b4-context-api]] — creating, providing and consuming context.
- [[b4-react-router]] — routes, `Link`, `useParams`, `useNavigate`.
- [[b4-redux-toolkit]] — slices and `configureStore`, for the Redux section.

## The intuition

A component that uses context, a router or a store is like an appliance that needs to be plugged in. Testing it unplugged proves nothing. Faking the electricity with a prop that pretends power is flowing (mocking the hook) tests the appliance against your assumption about the socket. Plugging it into a **test socket** — a real socket whose voltage you choose — exercises the real plug, wiring and behaviour. Providers are the sockets; the values you pass them are the voltage.

## Rendering inside providers

RTL's `render(ui, { wrapper })` places the rendered UI inside a wrapper component. Every `rerender` keeps the wrapper. Most projects build on this with a project-wide helper:

```jsx title="test/render.jsx"
import { render } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { AuthProvider } from '../src/auth';

export function renderWithProviders(ui, { route = '/', user = null, ...options } = {}) {
  function Wrapper({ children }) {
    return (
      <AuthProvider initialUser={user}>
        <MemoryRouter initialEntries={[route]}>{children}</MemoryRouter>
      </AuthProvider>
    );
  }
  return { user: userEvent.setup(), ...render(ui, { wrapper: Wrapper, ...options }) };
}
```

Each test then states only what is different about its world — the route, the logged-in user, the initial store state — and the helper builds a fresh, real set of providers. The sections below test each kind of provider in detail.

## Testing Context {#b4-testing-context}

Testing context means checking two kinds of code: **consumers**, components that read a context value with `useContext` (or React 19's `use(Context)`), and **providers**, components that own state and expose it through context. In both cases the reliable approach is to render the real provider and interact through the UI.

### Consumers: supply a value

When a consumer only reads a value, wrap it in the context's `Provider` with the value the test needs. Two tests with two values cover both branches of the component.

```jsx title="Greeting.context.test.jsx"
import { createContext, useContext } from 'react';
import { render, screen } from '@testing-library/react';

const UserContext = createContext(null);

function Greeting() {
  const user = useContext(UserContext);
  return <p>{user ? `Welcome back, ${user.name}` : 'Please sign in'}</p>;
}

function renderWithUser(ui, user) {
  return render(<UserContext.Provider value={user}>{ui}</UserContext.Provider>);
}

test('greets a signed-in user', () => {
  renderWithUser(<Greeting />, { name: 'Ada' });
  expect(screen.getByText('Welcome back, Ada')).toBeInTheDocument();
});

test('asks a guest to sign in', () => {
  renderWithUser(<Greeting />, null);
  expect(screen.getByText('Please sign in')).toBeInTheDocument();
});
```

```output
✓ Greeting.context.test.jsx > greets a signed-in user
✓ Greeting.context.test.jsx > asks a guest to sign in
```

In React 19 you can render the context object itself as a provider (`<UserContext value={user}>`); `<UserContext.Provider>` still works and is shown here because older codebases use it.

### Providers: test through consumers

A provider usually holds state and functions — a theme toggle, a cart, the current user. Its behaviour is how consumers change when those functions are called. Test it by rendering the real provider with real consumer components and interacting through them:

```jsx title="ThemeProvider.test.jsx"
import { createContext, useContext, useState } from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

const ThemeContext = createContext(null);

function ThemeProvider({ initial = 'light', children }) {
  const [theme, setTheme] = useState(initial);
  const toggle = () => setTheme((t) => (t === 'light' ? 'dark' : 'light'));
  return <ThemeContext.Provider value={{ theme, toggle }}>{children}</ThemeContext.Provider>;
}

function useTheme() {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside ThemeProvider');
  return ctx;
}

function ThemeLabel() {
  return <p>Current theme: {useTheme().theme}</p>;
}

function ThemeToggle() {
  return <button onClick={useTheme().toggle}>Toggle theme</button>;
}

test('toggling updates every consumer', async () => {
  const user = userEvent.setup();
  render(
    <ThemeProvider>
      <ThemeLabel />
      <ThemeToggle />
    </ThemeProvider>,
  );

  expect(screen.getByText('Current theme: light')).toBeInTheDocument();
  await user.click(screen.getByRole('button', { name: 'Toggle theme' }));
  expect(screen.getByText('Current theme: dark')).toBeInTheDocument();
});

test('using the hook outside the provider throws a helpful error', () => {
  vi.spyOn(console, 'error').mockImplementation(() => {}); // React logs the error
  expect(() => render(<ThemeLabel />)).toThrow('useTheme must be used inside ThemeProvider');
  vi.restoreAllMocks();
});
```

```output
✓ ThemeProvider.test.jsx > toggling updates every consumer
✓ ThemeProvider.test.jsx > using the hook outside the provider throws a helpful error
```

The first test proves the whole contract: two separate consumers, one triggering a change and the other reflecting it. If the provider forgot to put `toggle` in the value, or the label read the wrong context, it fails. The second test checks the custom hook's guard; when an error is thrown during rendering, React 19 rethrows it from `render` and also logs it, so the test silences `console.error` for that test only.

The provider accepts an `initial` prop. Providers that take their starting state as a prop are much easier to test — a test can start in any state without clicking through the UI to get there. That is a small design choice worth making in application code.

### When not to use the real provider

If a provider performs side effects at mount — fetching the current user, opening a WebSocket — rendering it in every test drags those effects in. Options, in order of preference: mock the network it calls (see [[b4-mocking-api]]); give the provider an injectable initial value; or render the bare `Context.Provider` with a fake value for tests that only care about consumers. Mocking the `useAuth` hook module is the last resort, because nothing checks the provider and hook still agree.

## Testing Router {#b4-testing-router}

Testing routing means checking that the right screen renders for a URL, that links and buttons navigate where they should, that route parameters reach components, and that guards such as protected routes redirect correctly. Components that use `Link`, `useNavigate`, `useParams` or `useLocation` throw if rendered outside a router, so every such test needs one.

### Use a memory router

A **memory router** keeps the history stack in memory instead of in the browser address bar. In tests you choose the starting URL with `initialEntries`, and navigation updates the in-memory history. It avoids depending on jsdom's `window.location`, which persists across tests in the same file. React Router offers `<MemoryRouter>` for the component API and `createMemoryRouter` + `<RouterProvider>` for the data router API (loaders, actions).

### Testing navigation and params

The most realistic test renders the app's route tree, starts at a URL, clicks, and asserts on the new screen:

```jsx title="routing.test.jsx"
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route, Link, useParams, useLocation } from 'react-router';

function ProductList() {
  return (
    <>
      <h1>Products</h1>
      <Link to="/products/42">Blue mug</Link>
    </>
  );
}

function ProductPage() {
  const { productId } = useParams();
  return <h1>Product {productId}</h1>;
}

function LocationDisplay() {
  return <p data-testid="location">{useLocation().pathname}</p>;
}

function renderAt(route) {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <Routes>
        <Route path="/products" element={<ProductList />} />
        <Route path="/products/:productId" element={<ProductPage />} />
        <Route path="*" element={<h1>Not found</h1>} />
      </Routes>
      <LocationDisplay />
    </MemoryRouter>,
  );
}

test('clicking a product link opens its page', async () => {
  const user = userEvent.setup();
  renderAt('/products');

  await user.click(screen.getByRole('link', { name: 'Blue mug' }));

  expect(screen.getByRole('heading', { name: 'Product 42' })).toBeInTheDocument();
  expect(screen.getByTestId('location')).toHaveTextContent('/products/42');
});

test('unknown URLs show the not-found page', () => {
  renderAt('/nope');
  expect(screen.getByRole('heading', { name: 'Not found' })).toBeInTheDocument();
});
```

```output
✓ routing.test.jsx > clicking a product link opens its page
✓ routing.test.jsx > unknown URLs show the not-found page
```

The test proves the route path, the link target and the `useParams` call agree. `LocationDisplay` is a small test-only helper for asserting the URL; using a test ID for it is reasonable because the URL is not a visible element. Usually asserting on the new screen is enough, and the URL check is extra.

### Testing a protected route

A **protected route** renders its children only for an authorised user and otherwise redirects, typically to `/login`. Test both sides:

```jsx title="protected.test.jsx"
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Routes, Route, Navigate } from 'react-router';

function RequireAuth({ user, children }) {
  return user ? children : <Navigate to="/login" replace />;
}

function renderApp(user) {
  return render(
    <MemoryRouter initialEntries={['/account']}>
      <Routes>
        <Route path="/login" element={<h1>Log in</h1>} />
        <Route
          path="/account"
          element={<RequireAuth user={user}><h1>Your account</h1></RequireAuth>}
        />
      </Routes>
    </MemoryRouter>,
  );
}

test('guests are redirected to login', () => {
  renderApp(null);
  expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
  expect(screen.queryByRole('heading', { name: 'Your account' })).not.toBeInTheDocument();
});

test('signed-in users see their account', () => {
  renderApp({ name: 'Ada' });
  expect(screen.getByRole('heading', { name: 'Your account' })).toBeInTheDocument();
});
```

```output
✓ protected.test.jsx > guests are redirected to login
✓ protected.test.jsx > signed-in users see their account
```

### Data routers: loaders and actions

When routes use loaders, render with `createMemoryRouter(routes, { initialEntries: ['/products/42'] })` and `<RouterProvider router={router} />`. Loaders run asynchronously, so wait for content with `findBy`. Mock the network the loader calls (with MSW, [[b4-msw]]) rather than the loader itself, so the loader's own logic is tested. `router.state.location.pathname` exposes the current URL for assertions.

### Should you mock `useNavigate`?

A common pattern is `vi.mock('react-router', ...)` to replace `useNavigate` with a spy and assert `navigate('/done')` was called. It is quick, but it tests the call rather than the result, and it passes even if `/done` is not a defined route. Render a destination route and assert it appears instead. Reserve the mock for components where rendering the destination is impractical.

## Testing Redux {#b4-testing-redux}

Testing Redux code means verifying that components connected to a Redux store render the right data from state and dispatch actions that change it correctly. The Redux maintainers' official guidance is to prefer **integration tests with a real store**: render the component inside a `<Provider>` with a store created by the same `configureStore` code the app uses, set up any starting data with `preloadedState`, interact through the UI, and assert on what renders. Do not mock `useSelector` or `useDispatch`.

The reasoning matches the rest of this lesson. A mocked `useSelector` returns whatever the test says, so a broken selector or reducer goes unnoticed. A real store runs your reducers, selectors and middleware exactly as production does, and it is fast — a store is plain JavaScript.

### A fresh store per test

A store is mutable state. If tests share one, the second test starts with whatever the first left behind. Export a factory from the app instead of only a singleton:

```js title="src/store.js"
import { configureStore, createSlice } from '@reduxjs/toolkit';

const cartSlice = createSlice({
  name: 'cart',
  initialState: { items: [] },
  reducers: {
    added(state, action) {
      state.items.push(action.payload); // Immer makes this immutable
    },
    removed(state, action) {
      state.items = state.items.filter((item) => item.id !== action.payload);
    },
  },
});

export const { added, removed } = cartSlice.actions;
export const cartReducer = cartSlice.reducer;
export const selectCount = (state) => state.cart.items.length;

export function setupStore(preloadedState) {
  return configureStore({ reducer: { cart: cartReducer }, preloadedState });
}
```

The app calls `setupStore()` once at startup; every test calls it again for a clean store.

### The render helper

```jsx title="test/renderWithStore.jsx"
import { render } from '@testing-library/react';
import { Provider } from 'react-redux';
import { setupStore } from '../src/store';

export function renderWithStore(ui, { preloadedState, store = setupStore(preloadedState), ...options } = {}) {
  function Wrapper({ children }) {
    return <Provider store={store}>{children}</Provider>;
  }
  // Return the store so a test can dispatch or inspect state when it must.
  return { store, ...render(ui, { wrapper: Wrapper, ...options }) };
}
```

### Testing a connected component

```jsx title="CartBadge.test.jsx"
// not run: @reduxjs/toolkit and react-redux are not installed in this project
import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useDispatch, useSelector } from 'react-redux';
import { added, removed, selectCount } from '../src/store';
import { renderWithStore } from '../test/renderWithStore';

function Cart() {
  const count = useSelector(selectCount);
  const items = useSelector((state) => state.cart.items);
  const dispatch = useDispatch();
  return (
    <>
      <p>Items in cart: {count}</p>
      <button onClick={() => dispatch(added({ id: 3, name: 'Teapot' }))}>Add teapot</button>
      <ul>
        {items.map((item) => (
          <li key={item.id}>
            <span>{item.name}</span>
            <button onClick={() => dispatch(removed(item.id))}>Remove {item.name}</button>
          </li>
        ))}
      </ul>
    </>
  );
}

test('renders preloaded items and adds and removes through the UI', async () => {
  const user = userEvent.setup();
  renderWithStore(<Cart />, {
    preloadedState: { cart: { items: [{ id: 1, name: 'Mug' }] } },
  });

  expect(screen.getByText('Items in cart: 1')).toBeInTheDocument();

  await user.click(screen.getByRole('button', { name: 'Add teapot' }));
  expect(screen.getByText('Items in cart: 2')).toBeInTheDocument();
  expect(screen.getByText('Teapot')).toBeInTheDocument();

  await user.click(screen.getByRole('button', { name: 'Remove Mug' }));
  expect(screen.getByText('Items in cart: 1')).toBeInTheDocument();
  expect(screen.queryByText('Mug')).not.toBeInTheDocument();
});

test('dispatching outside the UI updates the component', () => {
  const { store } = renderWithStore(<Cart />);
  act(() => store.dispatch(added({ id: 9, name: 'Spoon' })));
  expect(screen.getByText('Items in cart: 1')).toBeInTheDocument();
});
```

The first test starts with one item through `preloadedState` — no clicking needed to reach the starting state — then exercises both reducers via the buttons a user would press. Dispatches from user-event are already wrapped in `act`. The second test dispatches directly, which is useful when an external event (a WebSocket message, another feature) changes the store; because that dispatch happens outside React's event system, it is wrapped in `act` (import it from `@testing-library/react`) so React applies the re-render before the assertion.

### Unit-testing reducers, selectors and thunks

Reducers and selectors are pure functions, so complex ones can be unit-tested without React:

```js title="cartReducer.test.js"
// not run: depends on src/store.js above
import { cartReducer, added, removed } from '../src/store';

test('removes by id', () => {
  const start = { items: [{ id: 1, name: 'Mug' }, { id: 2, name: 'Bowl' }] };
  expect(cartReducer(start, removed(1))).toEqual({ items: [{ id: 2, name: 'Bowl' }] });
});
```

Keep these for logic with many cases. For async thunks (`createAsyncThunk`), test through the component with the network mocked by MSW and assert the loading, success and error UI, as in [[b4-test-loading-errors]]. RTK Query endpoints are tested the same way: real store with the API middleware, MSW for responses.

## In real systems

Most production codebases have a single `test-utils` module exporting a `render` that wraps the app's real providers — store (fresh per test), router (memory, configurable route), query client (fresh, `retry: false`), theme, internationalisation — and re-exports everything from RTL so tests import from one place. Each option is optional with a sensible default, so a simple test stays one line and a complex one states only what differs. The Redux documentation's "Writing Tests" page describes exactly this pattern.

## Trade-offs and alternatives

Real providers make tests slightly slower and setup slightly larger, and when one fails the cause may be in the provider, not the component. In exchange, tests catch the integration bugs mocks hide. Mocking a hook is justified when the real provider needs infrastructure that cannot run in jsdom, or when a component is deep inside a feature and its consumer contract is trivially simple.

For Zustand and similar stores the same principles apply: create a fresh store per test (Zustand's docs describe resetting stores between tests) and avoid mocking the hook.

## Common mistakes

- **Mocking `useSelector`, `useParams` or `useContext`.** The test then runs against invented values and misses wiring bugs. Use real providers with chosen starting values.
- **Sharing one store or query client across tests.** State leaks; tests pass alone and fail together. Create a new one inside the render helper.
- **Using `BrowserRouter` in tests.** It reads and writes jsdom's `window.location`, which persists between tests in a file. Use a memory router with `initialEntries`.
- **Rendering a component with `Link` but no router.** React Router throws because the hooks need router context.
- **Asserting `navigate` was called instead of the destination rendered.** It passes for undefined routes.
- **Forgetting providers have default values.** `createContext(defaultValue)` means a consumer renders without a provider using the default, which can hide a missing provider in the real app; testing the provider and consumers together catches it.

## Interview perspective

"How do you test a component that uses Redux?" — Render it with a real store from the app's `configureStore` factory, created fresh per test, with `preloadedState` for the starting data; interact through the UI and assert on the output. Explain why not to mock `useSelector`: it skips reducers and selectors, the code most likely to be wrong.

"How do you test routing?" — Memory router with `initialEntries`, render the route tree, click links, assert the destination screen; test protected routes for both guest and signed-in users.

"What goes in a custom render?" — All app-level providers, each configurable and created fresh, returning the store or router when tests need them, plus `userEvent.setup()`.

## Practice

1. Write a `LanguageProvider` with `setLanguage`, and test that a language picker changes the greeting shown by a separate component.
2. Add a "Back to products" link on `ProductPage` and test that clicking it returns to the list.
3. Extend `setupStore` with a `user` slice and write a test where the cart shows "Sign in to check out" unless `preloadedState.user` is set.

```quiz
Q: Why is mocking `useSelector` to return a fixed value a weak Redux test?
- [ ] It makes tests slower
- [x] The real reducers and selectors never run, so bugs in them cannot fail the test
- [ ] `useSelector` cannot be mocked
- [ ] It requires a real backend
> The component is tested against invented state. A wrong selector path or a broken reducer would still pass. A real store with `preloadedState` runs that code and is just as fast.
```

```quiz
Q: Two router tests pass alone but fail when run together in one file. What is the likely cause?
- [ ] React Router does not support jsdom
- [ ] The tests use `findBy` instead of `getBy`
- [x] They use `BrowserRouter`, which shares jsdom's `window.location` between tests
- [ ] `MemoryRouter` caches routes globally
> `BrowserRouter` reads and writes the real (jsdom) URL, which persists across tests in the same file. A `MemoryRouter` with `initialEntries` gives each test its own history.
```

```quiz
Q: What is the best way to give a context consumer the state "user is signed in" in a test?
- [x] Render it inside the real provider (or `Context.Provider`) with a test value
- [ ] Mock `React.useContext` globally
- [ ] Set a global variable the component reads
- [ ] Use `queryBy` instead of `getBy`
> Rendering inside a provider uses React's real context mechanism with a value you control. Mocking `useContext` affects every context in the tree and tests nothing about how the value is supplied.
```

## Quick revision {#quick-revision}

- Components using context, router or store hooks need their providers in tests; supply real providers with controlled values.
- `render(ui, { wrapper })` and a project `renderWithProviders` helper; fresh providers per test.
- Context consumers: wrap in `Context.Provider` (or `<Context value>` in React 19) with a test value; test both branches.
- Context providers: render with real consumers, interact, assert; accept an initial-value prop for easy setup.
- Router: `MemoryRouter initialEntries={[url]}` or `createMemoryRouter`; render routes, click links, assert destination; test protected routes both ways; avoid `BrowserRouter` and mocking `useNavigate`.
- Redux: real store from `setupStore(preloadedState)` per test, `<Provider>`, interact via UI; never mock `useSelector`/`useDispatch`; wrap direct `store.dispatch` in `act`; unit-test complex reducers as pure functions.

## Key takeaways {#key-takeaways}

- Test components in a real but controlled world: real providers, chosen starting values.
- Mocking provider hooks hides exactly the wiring bugs integration tests exist to catch.
- A memory router lets each test start at any URL and verify navigation by what renders next.
- For Redux, a fresh real store with preloaded state is the officially recommended approach and runs reducers and selectors for free.
- One configurable render helper keeps this setup to a line per test.
