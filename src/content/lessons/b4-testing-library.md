---
summary: React Testing Library renders components into a simulated DOM and lets you find elements the way a user would — by role, label and text — then interact with them through userEvent. You will learn how rendering works in a test, which query to choose, how getBy, queryBy and findBy differ, and how to test forms end to end.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what render does, where the component ends up and how cleanup works
  - Choose queries by the priority order and justify role-based queries for accessibility
  - Distinguish getBy, queryBy and findBy (and their All forms) by return value, failure and timing
  - Simulate realistic user input with userEvent and explain why it beats fireEvent
  - Write a complete form test covering validation, submission and callback arguments
---

## Introduction

React Testing Library (RTL, the package `@testing-library/react`) is the standard way to test React components. It does three jobs. It **renders** a component into a real DOM tree provided by jsdom, a JavaScript implementation of browser DOM APIs that runs in Node. It gives you **queries** that find elements the way a person would — "the button named Save", "the input labelled Email" — instead of by class names or component internals. And, with its companion `@testing-library/user-event`, it **simulates user input** — clicks, typing, tabbing — so your test drives the component exactly as a user does.

The library is deliberately limited. It has no way to read a component's state, call its methods or render it shallowly. That restriction is the point: it pushes you towards tests that check behaviour, as explained in [[b4-testing-philosophy]].

This lesson uses these versions, the ones the examples were run against: `@testing-library/react` 16.3, `@testing-library/user-event` 14.6, `@testing-library/jest-dom` 6.x, React 19.2 and Vitest 4.1 with the `jsdom` environment.

## Before you start

- [[b4-testing-philosophy]] — why tests should check behaviour, not internals.
- [[b4-controlled-forms]] and [[b4-react-events]] — the form examples use controlled inputs and submit handlers.
- [[b4-semantic-components]] — helpful: role queries reward semantic HTML.

### The setup the examples assume

```js title="vitest.config.js"
import { defineConfig } from 'vitest/config';

export default defineConfig({
  test: {
    environment: 'jsdom', // gives tests document, window and DOM APIs
    globals: true,        // test/expect/afterEach without imports; enables auto-cleanup
    setupFiles: ['./test/setup.js'],
  },
});
```

```js title="test/setup.js"
// Adds DOM matchers such as toBeInTheDocument and toBeDisabled to expect.
import '@testing-library/jest-dom/vitest';
```

With Jest the equivalents are `testEnvironment: 'jsdom'` and `import '@testing-library/jest-dom'`. The `jest-dom` matchers are not part of RTL itself; they make assertions read like the behaviour they check.

## The intuition

Picture a colleague testing your page with a screen reader and a keyboard. They cannot see your source code. They hear "button, Save", "edit text, Email", "heading level 2, Your cart". To act, they find controls by those spoken names and roles. RTL's queries work the same way, using the same **accessibility tree** — the structure browsers expose to assistive technology, made of roles (button, textbox, heading) and accessible names (the text that identifies each element). A test that can find the "Save" button by role and name proves a screen-reader user can too.

The analogy stops at layout: jsdom has no visual rendering, so RTL cannot tell whether something is off-screen or covered by another element. It only sees the DOM.

## Rendering Components in Tests {#b4-rendering-tests}

Rendering in a test means mounting a React component into a DOM node so you can inspect and interact with the result. RTL's `render` function does this in one call.

```jsx title="Greeting.test.jsx"
import { render, screen } from '@testing-library/react';

function Greeting({ name }) {
  return <h1>Hello, {name}</h1>;
}

test('render puts the component into document.body', () => {
  const { container, rerender, unmount } = render(<Greeting name="Ada" />);

  expect(screen.getByRole('heading', { name: 'Hello, Ada' })).toBeInTheDocument();
  expect(container.innerHTML).toBe('<h1>Hello, Ada</h1>');
  expect(document.body.innerHTML).toBe('<div><h1>Hello, Ada</h1></div>');

  rerender(<Greeting name="Grace" />);
  expect(screen.getByRole('heading')).toHaveTextContent('Hello, Grace');

  unmount();
  expect(document.body.innerHTML).toBe('<div></div>');
});
```

```output
✓ Greeting.test.jsx > render puts the component into document.body
```

### What `render` does

When you call `render(ui)`, RTL:

1. Creates a `<div>` and appends it to `document.body`. That div is the **container**.
2. Calls React 18+'s `createRoot(container)` and renders `ui` into it, wrapped in `act()` so that every effect and state update triggered by mounting has finished before `render` returns. ([[b4-act]] explains `act`.)
3. Returns an object of helpers bound to that container.

The returned object includes `container` (the div), `baseElement` (`document.body` by default), `rerender(ui)` to render new props into the same root — useful to test how a component reacts to prop changes, because state is preserved — `unmount()` to test cleanup logic, `asFragment()` for snapshots, and a copy of every query scoped to `baseElement`.

### Why `screen` instead of the returned queries

`screen` is an object with every query bound to `document.body`. Using `screen.getByRole(...)` instead of destructuring `getByRole` from `render` keeps tests uniform and means you never need to update a destructuring line when you add a query. It also finds content rendered through portals (modals, tooltips) into `document.body` outside the container. The returned `container` is rarely needed; reaching for `container.querySelector` is a sign you are testing structure rather than behaviour.

### Cleanup

Tests must not leak DOM into each other. RTL registers `afterEach(cleanup)` automatically when the test framework exposes a global `afterEach` — true for Jest and for Vitest with `globals: true`. Without globals, call `cleanup` yourself in an `afterEach`. `cleanup` unmounts every tree rendered with `render`, which also runs effect cleanup functions.

### Wrapping in providers

Components that read context — a theme, a router, a store, a query client — throw or misbehave when rendered alone. Pass a `wrapper` component, and everything you render is placed inside it:

```jsx title="ThemeLabel.test.jsx"
import { createContext, useContext } from 'react';
import { render, screen } from '@testing-library/react';

const ThemeContext = createContext('light');
function ThemeLabel() {
  return <p>Theme: {useContext(ThemeContext)}</p>;
}

test('wrapper supplies context', () => {
  render(<ThemeLabel />, {
    wrapper: ({ children }) => (
      <ThemeContext.Provider value="dark">{children}</ThemeContext.Provider>
    ),
  });
  expect(screen.getByText('Theme: dark')).toBeInTheDocument();
});
```

```output
✓ ThemeLabel.test.jsx > wrapper supplies context
```

Teams usually build a custom `renderWithProviders` helper around this; [[b4-testing-integrations]] shows the pattern for context, React Router and Redux.

### Debugging what rendered

`screen.debug()` prints the current DOM, formatted, to the console. `screen.logTestingPlaygroundURL()` prints a link to Testing Playground, which suggests the best query for each element. When a query fails, RTL's error message already includes the DOM — and for role queries, a list of every role it could find — which is usually enough to see the problem.

## Queries {#b4-testing-queries}

A query is a function that searches the DOM for elements matching some description. RTL's queries are named by two parts: a **variant** that decides what happens when zero, one or many elements match (`getBy`, `queryBy`, `findBy`, and their `All` forms — next section) and a **type** that decides what to match on.

### The query types, in priority order

The Testing Library documentation ranks query types by how closely they reflect what users experience. Prefer the first one that works.

| Priority | Query | Matches | Typical use |
|---|---|---|---|
| 1 | `ByRole` | ARIA role and accessible name | Almost everything: buttons, links, inputs, headings, dialogs |
| 2 | `ByLabelText` | `<label>` text, `aria-label`, `aria-labelledby` | Form fields |
| 3 | `ByPlaceholderText` | `placeholder` attribute | Only if a field truly has no label |
| 4 | `ByText` | Text content | Non-interactive text: messages, paragraphs |
| 5 | `ByDisplayValue` | Current value of input/select/textarea | Pre-filled forms |
| 6 | `ByAltText` | `alt` attribute | Images |
| 7 | `ByTitle` | `title` attribute | Rare; titles are not reliably announced |
| 8 | `ByTestId` | `data-testid` attribute | Last resort when nothing user-visible identifies the element |

The ranking is about two things at once. Higher queries match what users perceive, so tests break only when the user's experience changes. And they only succeed when the markup is accessible: if `getByLabelText('Email')` fails, a screen-reader user also cannot tell what the field is for. A placeholder is lower than a label because it disappears when the user types and is not a substitute for a label.

### Text matching

The first argument of most queries is a **matcher**: a string, a regular expression or a function.

- A string matches the **whole** text, after trimming and collapsing whitespace, case-sensitively: `getByText('Hello')` does not match "Hello world".
- `{ exact: false }` makes a string match a substring, case-insensitively.
- A regex gives full control: `getByText(/hello/i)`.
- A function `(content, element) => boolean` handles text split across elements.

Regexes with the `i` flag are common in practice because they tolerate small copy changes in punctuation or case, but an over-broad regex can match the wrong element — `getByRole('button', { name: /save/i })` matches both "Save" and "Save as draft", which makes `getBy` throw.

### Scoping with `within`

When the same text appears in several places, narrow the search to one region with `within(element)`, which returns every query bound to that element:

```jsx title="within.test.jsx"
import { render, screen, within } from '@testing-library/react';

function Lists() {
  return (
    <>
      <section aria-label="Fruits"><ul><li>Apple</li><li>Pear</li></ul></section>
      <section aria-label="Pies"><ul><li>Apple</li></ul></section>
    </>
  );
}

test('within narrows the search', () => {
  render(<Lists />);
  const pies = screen.getByRole('region', { name: 'Pies' });
  expect(within(pies).getAllByRole('listitem')).toHaveLength(1);
  expect(screen.getAllByText('Apple')).toHaveLength(2);
});
```

```output
✓ within.test.jsx > within narrows the search
```

A `<section>` has the role `region` only when it has an accessible name, which is why each one here has an `aria-label`.

## getBy / queryBy / findBy {#b4-query-variants}

Every query type comes in six variants. They differ in three ways: what they return, what they do when the number of matches is wrong, and whether they wait.

| Variant | 0 matches | 1 match | 2+ matches | Waits? | Returns |
|---|---|---|---|---|---|
| `getBy…` | Throws | Element | Throws | No | Element |
| `queryBy…` | `null` | Element | Throws | No | Element or `null` |
| `findBy…` | Rejects | Resolves to element | Rejects | Yes, up to 1000 ms | Promise |
| `getAllBy…` | Throws | Array | Array | No | Array |
| `queryAllBy…` | `[]` | Array | Array | No | Array |
| `findAllBy…` | Rejects | Resolves to array | Resolves to array | Yes | Promise |

Each variant has one natural use:

- **`getBy`** for elements that must be there now. It throws a descriptive error (including the DOM) as soon as the element is missing, so you do not need an extra `expect` to find out why the test failed. Most queries in most tests are `getBy`.
- **`queryBy`** only to assert that something is **absent**: `expect(screen.queryByRole('alert')).not.toBeInTheDocument()`. Using `getBy` there would throw before your assertion runs. Note that `queryBy` still throws for multiple matches.
- **`findBy`** for elements that will appear **later** — after a fetch resolves, a timer fires or a lazy component loads. It is `waitFor` plus `getBy`: it retries the query until it succeeds or the timeout (1000 ms by default) passes, so you must `await` it.

```jsx title="variants.test.jsx"
import { useEffect, useState } from 'react';
import { render, screen } from '@testing-library/react';

function Delayed() {
  const [ready, setReady] = useState(false);
  useEffect(() => {
    const id = setTimeout(() => setReady(true), 50);
    return () => clearTimeout(id);
  }, []);
  return ready ? <p role="status">Loaded</p> : <p>Loading…</p>;
}

test('the three variants', async () => {
  render(<Delayed />);

  expect(screen.getByText('Loading…')).toBeInTheDocument();     // there now
  expect(screen.queryByRole('status')).not.toBeInTheDocument(); // absent now
  expect(() => screen.getByRole('status')).toThrow();           // getBy would fail

  expect(await screen.findByRole('status')).toHaveTextContent('Loaded'); // later
  expect(screen.queryByText('Loading…')).not.toBeInTheDocument();
});
```

```output
✓ variants.test.jsx > the three variants
```

Walk through it: on the first render the effect has scheduled a 50 ms timer, so only "Loading…" exists. `queryByRole('status')` returns `null`, which `not.toBeInTheDocument()` accepts. `findByRole` polls (every 50 ms, and also whenever the DOM changes) until the timer fires and React re-renders, then resolves with the element.

> [!MISTAKE] `findBy` without `await`
> `screen.findByText('Done')` returns a promise. Without `await` the test finishes before the promise settles, so it passes even when the text never appears. ESLint's `testing-library/await-async-queries` rule catches this.

Async waiting has more to it — timeouts, `waitFor`, `waitForElementToBeRemoved` — covered in [[b4-async-testing]].

## Role-Based Queries {#b4-role-queries}

`getByRole` finds elements by their **ARIA role** — the kind of thing an element is to assistive technology — and usually by their **accessible name**. It is the recommended default query because it encodes both what the element is and what it is called, which is exactly what a user relies on.

### Implicit roles

Most HTML elements have a role without any `role` attribute. You get them for free by using the right element:

| Element | Implicit role |
|---|---|
| `<button>`, `<input type="submit">` | `button` |
| `<a href="…">` | `link` (an `<a>` without `href` has no link role) |
| `<input type="text">`, `<textarea>`, `type="email"` | `textbox` |
| `<input type="checkbox">` / `type="radio"` | `checkbox` / `radio` |
| `<select>` (single) | `combobox` |
| `<h1>`–`<h6>` | `heading` (with `level`) |
| `<ul>`, `<ol>` / `<li>` | `list` / `listitem` |
| `<img alt="…">` | `img` (`alt=""` makes it `presentation`) |
| `<nav>`, `<main>` | `navigation`, `main` |
| `<form>` | `form` only when it has an accessible name |
| `<dialog>` | `dialog` |

A `<div onClick>` has **no** role, so `getByRole('button')` cannot find it. That failing test is telling you something true: keyboard and screen-reader users cannot use that "button" either.

### The accessible name

The **accessible name** is computed by a W3C algorithm: for a button it is usually its text content; for an input, its associated `<label>`; `aria-labelledby` and `aria-label` override both. The `name` option matches against it:

```jsx title="roles.test.jsx"
import { render, screen } from '@testing-library/react';

function Toolbar() {
  return (
    <div>
      <h2>Settings</h2>
      <button aria-label="Close settings">×</button>
      <button aria-pressed="true">Bold</button>
      <label>
        <input type="checkbox" defaultChecked /> Email me
      </label>
      <button hidden>Secret</button>
    </div>
  );
}

test('role queries use roles, names and states', () => {
  render(<Toolbar />);
  expect(screen.getByRole('heading', { level: 2, name: 'Settings' })).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Close settings' })).toHaveTextContent('×');
  expect(screen.getByRole('button', { pressed: true })).toHaveTextContent('Bold');
  expect(screen.getByRole('checkbox', { name: 'Email me' })).toBeChecked();

  expect(screen.getAllByRole('button')).toHaveLength(2); // the hidden one is skipped
  expect(screen.getAllByRole('button', { hidden: true })).toHaveLength(3);
});
```

```output
✓ roles.test.jsx > role queries use roles, names and states
```

The icon-only close button is found by its `aria-label`, not its visible "×" — which is what a screen reader announces. Other filter options include `level` for headings, `checked`, `pressed`, `selected`, `expanded` and `current`. By default role queries ignore elements that are hidden from the accessibility tree (`hidden` attribute, `display: none`, `aria-hidden="true"`), matching what users perceive; `hidden: true` includes them.

### Performance

`ByRole` is the slowest query because it must compute roles, names and visibility for every candidate element. On very large DOMs a test can spend noticeable time in it. Narrowing with `within(region)` or supplying a `name` helps. It is rarely a reason to drop to `ByTestId`.

## userEvent {#b4-user-event}

`userEvent` (`@testing-library/user-event`) simulates user interactions by dispatching the **full sequence of browser events** a real person would trigger. When a user clicks a button, the browser fires `pointerdown`, `mousedown`, focus changes, `pointerup`, `mouseup` and then `click`. When a user types "hi" into an input, each key produces `keydown`, `keypress`, `beforeinput`, `input` and `keyup`, and the value changes one character at a time.

The older, lower-level API is `fireEvent` from RTL, which dispatches **one** event. `fireEvent.click(button)` fires only `click`; `fireEvent.change(input, { target: { value: 'hi' } })` sets the value in one jump. That skips behaviour your component might depend on — focus and blur handlers, `onKeyDown` shortcuts, `maxLength`, a disabled button that should ignore clicks.

```jsx title="userEventVsFireEvent.test.jsx"
import { render, screen, fireEvent } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

test('userEvent fires the whole sequence, fireEvent one event', async () => {
  const log = [];
  const record = (e) => log.push(e.type);
  render(
    <input
      aria-label="Name"
      onFocus={record} onKeyDown={record} onInput={record} onKeyUp={record}
    />,
  );
  const input = screen.getByRole('textbox', { name: 'Name' });

  fireEvent.input(input, { target: { value: 'a' } });
  expect(log).toEqual(['input']);

  log.length = 0;
  const user = userEvent.setup();
  await user.type(input, 'b');
  expect(log).toEqual(['focus', 'keydown', 'input', 'keyup']);
  expect(input).toHaveValue('ab');
});
```

```output
✓ userEventVsFireEvent.test.jsx > userEvent fires the whole sequence, fireEvent one event
```

`user.type` clicked the input first (giving it focus), then pressed the key. React's `onChange` on inputs listens for the native `input` event, which is why both approaches trigger `onChange` — but only `userEvent` exercises focus and keyboard handlers.

### The API (version 14)

Create a user instance with `userEvent.setup()` at the start of each test, **before** rendering, and await every call — in v14 all interactions return promises.

| Call | What it simulates |
|---|---|
| `user.click(el)`, `user.dblClick(el)` | Pointer press and release on the element |
| `user.type(el, 'text')` | Click to focus, then type each character |
| `user.keyboard('{Enter}')` | Key presses on the focused element; `{Shift>}A{/Shift}` holds keys |
| `user.clear(el)` | Select all and delete |
| `user.selectOptions(select, 'value')` | Choose `<option>`s by value or text |
| `user.tab()` | Move focus like the Tab key |
| `user.hover(el)` / `user.unhover(el)` | Pointer enter and leave |
| `user.upload(input, file)` | Choose files on a file input |
| `user.paste('text')` | Paste into the focused element |

`userEvent` also respects what a browser would allow: clicking an element with `pointer-events: none` throws, and clicking a disabled button does nothing.

When tests use fake timers (`vi.useFakeTimers()`), userEvent's internal delays would hang; pass `userEvent.setup({ advanceTimers: vi.advanceTimersByTime })`. `fireEvent` still has uses — events userEvent does not model, such as `scroll` or a custom event — but default to `userEvent`.

## Testing Interactions & Forms {#b4-testing-interactions}

Testing an interaction means performing the steps a user takes and asserting on the result a user would see or the contract a parent component relies on. Forms are the richest case because they combine typing, selection, validation messages, disabled states and a submit callback.

Here is a sign-up form with validation and a submit callback, and the tests that cover it.

```jsx title="SignupForm.test.jsx"
import { useState } from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

function SignupForm({ onSubmit }) {
  const [email, setEmail] = useState('');
  const [plan, setPlan] = useState('free');
  const [agreed, setAgreed] = useState(false);
  const [error, setError] = useState('');

  function handleSubmit(e) {
    e.preventDefault();
    if (!email.includes('@')) {
      setError('Enter a valid email address');
      return;
    }
    setError('');
    onSubmit({ email, plan });
  }

  return (
    <form onSubmit={handleSubmit} aria-label="Sign up" noValidate>
      <label htmlFor="email">Email</label>
      <input id="email" type="email" value={email}
        onChange={(e) => setEmail(e.target.value)}
        aria-describedby={error ? 'email-error' : undefined} />
      {error && <p id="email-error" role="alert">{error}</p>}

      <label htmlFor="plan">Plan</label>
      <select id="plan" value={plan} onChange={(e) => setPlan(e.target.value)}>
        <option value="free">Free</option>
        <option value="pro">Pro</option>
      </select>

      <label>
        <input type="checkbox" checked={agreed}
          onChange={(e) => setAgreed(e.target.checked)} />
        I agree to the terms
      </label>
      <button type="submit" disabled={!agreed}>Create account</button>
    </form>
  );
}

function setup() {
  const onSubmit = vi.fn();
  const user = userEvent.setup();
  render(<SignupForm onSubmit={onSubmit} />);
  return {
    user,
    onSubmit,
    email: screen.getByLabelText('Email'),
    submit: screen.getByRole('button', { name: 'Create account' }),
  };
}

test('submit is disabled until the terms are accepted', async () => {
  const { user, submit } = setup();
  expect(submit).toBeDisabled();
  await user.click(screen.getByRole('checkbox', { name: /agree/i }));
  expect(submit).toBeEnabled();
});

test('shows an error and does not submit an invalid email', async () => {
  const { user, onSubmit, email, submit } = setup();
  await user.type(email, 'not-an-email');
  await user.click(screen.getByRole('checkbox', { name: /agree/i }));
  await user.click(submit);

  expect(screen.getByRole('alert')).toHaveTextContent('Enter a valid email address');
  expect(email).toHaveAccessibleDescription('Enter a valid email address');
  expect(onSubmit).not.toHaveBeenCalled();
});

test('submits the entered values', async () => {
  const { user, onSubmit, email } = setup();
  await user.type(email, 'ada@example.com');
  await user.selectOptions(screen.getByRole('combobox', { name: 'Plan' }), 'Pro');
  await user.click(screen.getByRole('checkbox', { name: /agree/i }));
  await user.click(email);
  await user.keyboard('{Enter}'); // Enter in a text field submits the form

  expect(onSubmit).toHaveBeenCalledTimes(1);
  expect(onSubmit).toHaveBeenCalledWith({ email: 'ada@example.com', plan: 'pro' });
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});
```

```output
✓ SignupForm.test.jsx > submit is disabled until the terms are accepted
✓ SignupForm.test.jsx > shows an error and does not submit an invalid email
✓ SignupForm.test.jsx > submits the entered values
```

### Walking through the tests

The `setup` function renders the form and returns the user, the mock callback and the elements every test needs. This is preferred over a `beforeEach` that assigns shared variables, because each test reads top to bottom and nothing leaks between tests.

`vi.fn()` creates a **mock function** — a function that records every call so you can assert on how it was called. The parent component's contract is "call `onSubmit` with `{ email, plan }`", so `toHaveBeenCalledWith` checks exactly that.

The second test proves three things a user cares about: an error message appears, it is linked to the field (so a screen reader announces it with the field — `toHaveAccessibleDescription` checks the `aria-describedby` link), and nothing was submitted.

The form has `noValidate` because it does its own validation. Without it, the `type="email"` input would trigger the browser's built-in constraint validation — which jsdom and user-event implement — and the invalid value would block the submit event before `handleSubmit` ran, so the custom error would never appear. That is a real behaviour difference a test can catch.

The third test shows a detail that only `userEvent` can reveal. `user.selectOptions` accepts the option's visible text or its value. Pressing Enter in a text input submits its form — the browser's **implicit submission** rule, which user-event implements. A `fireEvent.submit(form)` test would never notice if a keyboard user could not submit.

### What to assert for forms

| Behaviour | Assertion |
|---|---|
| Field accepts input | `expect(input).toHaveValue('ada@example.com')` |
| Validation message | `getByRole('alert')` or `getByText`, plus `toHaveAccessibleDescription` |
| Control state | `toBeDisabled`, `toBeEnabled`, `toBeChecked`, `toHaveDisplayValue` |
| Parent contract | `expect(onSubmit).toHaveBeenCalledWith(...)` |
| Nothing happened | `expect(onSubmit).not.toHaveBeenCalled()` |
| Focus moved | `expect(screen.getByLabelText('Email')).toHaveFocus()` |

Form submissions that send requests and show loading states are covered in [[b4-async-testing]].

## In real systems

Production React codebases usually wrap `render` in a project helper that adds the app's providers (router, query client, store, theme, internationalisation) and returns a `user` from `userEvent.setup()`. They enable `eslint-plugin-testing-library`, which flags `container.querySelector`, un-awaited `findBy`, `getBy` inside `expect(...).not`, and other common mistakes. When a team migrates a component from one state library to another, these tests are the ones that confirm nothing user-visible changed.

Role queries also act as a light accessibility check: if engineers cannot write `getByRole('button', { name: 'Delete' })`, the icon button is missing a label. Full accessibility testing is covered in [[b4-accessibility-testing]].

## Trade-offs and alternatives

RTL tests run in jsdom, so they cannot verify layout, CSS visibility rules beyond inline/basic styles, or real browser quirks. For those, use Playwright or Cypress ([[b4-e2e-testing]]), or a browser-based runner such as Vitest Browser Mode.

Enzyme, the older alternative, offered shallow rendering and state access; it has no official adapter for React 18 or later and is effectively abandoned. React's own `react-test-renderer` is deprecated as of React 19 in favour of RTL.

`ByRole` queries are slower than `ByText` or `ByTestId`. On suites with thousands of tests that can add minutes; teams sometimes use `ByText` or `ByLabelText` where they are equally user-centred.

## Common mistakes

- **Using `getBy` to check absence.** It throws before the assertion. Use `queryBy` with `not.toBeInTheDocument()`.
- **Forgetting `await` on `user.*` calls or `findBy`.** Assertions then run before the interaction finishes. Every userEvent v14 call is async.
- **Calling `userEvent.click` directly without `setup()`.** It still works in v14, but each direct call sets up a fresh session, so keyboard and pointer state (a held Shift key, the last pointer position) are not carried between calls. The documented pattern is `const user = userEvent.setup()` once per test.
- **Querying by class or `container.querySelector`.** It couples the test to markup and proves nothing about accessibility.
- **Wrapping RTL calls in `act`.** `render`, `userEvent` and `findBy`/`waitFor` already use `act`; extra wrapping is noise. Warnings about `act` usually mean an async update finished after the test — await the result instead.
- **Over-broad regex names.** `/save/i` can match two buttons and make `getBy` throw; anchor it (`/^save$/i`) or use the exact string.

## Interview perspective

"Why does RTL not let you read state?" — Because it is designed to test behaviour; state is an implementation detail, and tests that read it break on refactors and miss wiring bugs.

"When do you use getBy, queryBy and findBy?" — `getBy` when the element must exist now, `queryBy` only to assert absence, `findBy` (awaited) when it appears asynchronously. Mention that all three throw on multiple matches and that `All` variants return arrays.

"Why prefer userEvent over fireEvent?" — It fires the full realistic event sequence, respects disabled and focus rules, and catches bugs in keyboard handling, while `fireEvent` dispatches one synthetic event.

A follow-up is often "why `getByRole`?" — it matches the accessibility tree, so it reflects how users and assistive technology identify elements, and it fails when markup is inaccessible.

## Practice

1. Write a test for a "Show password" toggle: the input's `type` should switch between `password` and `text` (assert with `toHaveAttribute`), and the button's name should change.
2. Given a list of todos with a "Delete" button on each row, use `within` to delete the second item and assert only two remain.
3. Convert a test that uses `fireEvent.change` and `container.querySelector('.error')` to `userEvent` and role queries.

```quiz
Q: You want to assert that an error banner is NOT shown after valid input. Which query fits?
- [ ] `getByRole('alert')` with `not.toBeInTheDocument()`
- [x] `queryByRole('alert')` with `not.toBeInTheDocument()`
- [ ] `findByRole('alert')` with `not.toBeInTheDocument()`
- [ ] `getAllByRole('alert')` with `toHaveLength(0)`
> `queryBy` returns `null` when nothing matches, which the matcher accepts. `getBy` and `getAllBy` throw on zero matches before the assertion runs, and `findBy` waits and then rejects.
```

```quiz
Q: A `<div onClick={save}>Save</div>` cannot be found with `getByRole('button', { name: 'Save' })`. What is the best fix?
- [ ] Use `getByTestId` instead
- [ ] Use `getByText('Save')` and click it
- [x] Change the element to a `<button>`, which has the button role and keyboard support
- [ ] Pass `{ hidden: true }` to the query
> The failing query reveals a real accessibility bug: a div has no role and cannot be focused or activated with the keyboard. Switching queries hides the bug; `hidden: true` only includes elements hidden from the accessibility tree.
```

```quiz
Q: What does `findByText('Saved')` do if the text appears 300 ms after the click?
- [ ] Throws immediately because the text is not there
- [x] Retries until the text appears, then resolves with the element
- [ ] Returns `null`
- [ ] Waits exactly 1000 ms and then checks once
> `findBy` repeatedly runs the query (on an interval and when the DOM changes) until it succeeds or the 1000 ms default timeout expires; 300 ms is within the timeout.
```

## Quick revision {#quick-revision}

- `render` appends a div to `document.body`, renders with `createRoot` inside `act`, returns `container`, `rerender`, `unmount`, `asFragment`.
- Use `screen.*` queries; auto-cleanup runs after each test when `afterEach` is global.
- Provide context with `render(ui, { wrapper })` or a custom render helper.
- Query priority: Role, LabelText, PlaceholderText, Text, DisplayValue, AltText, Title, TestId.
- `getBy` must exist now; `queryBy` for absence; `findBy` awaited for later; all throw on multiple matches; `All` forms return arrays.
- Role queries match implicit roles and accessible names; options `name`, `level`, `checked`, `pressed`, `hidden`.
- `userEvent.setup()` then `await user.click/type/keyboard/selectOptions/tab`; full event sequences; prefer over `fireEvent`.
- Forms: assert values, messages (and `aria-describedby` links), control states, and `toHaveBeenCalledWith` on callbacks.

## Key takeaways {#key-takeaways}

- RTL renders real DOM in jsdom and exposes only what users can perceive, which keeps tests focused on behaviour.
- `getByRole` with a `name` is the default query: it reads like a user's description and fails when markup is inaccessible.
- The query variant expresses intent: present now, absent, or appearing later.
- `userEvent` reproduces real interaction sequences, so it catches focus, keyboard and disabled-state bugs that single synthetic events miss.
- A good form test types and clicks like a user and checks visible messages, control states and the arguments passed to callbacks.
