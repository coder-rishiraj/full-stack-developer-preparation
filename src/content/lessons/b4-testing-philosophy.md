---
summary: Good React tests check what a user can see and do, not how a component is built inside. You will learn what unit, integration and end-to-end tests each prove, how to balance them, and how to recognise and rewrite tests that break on every refactor.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what a test is for and why confidence, not coverage, is the goal
  - Compare unit, integration and end-to-end tests by scope, speed, cost and the bugs they catch
  - Choose the right level for a given behaviour in a React application
  - Identify implementation-detail tests and rewrite them to test observable behaviour
  - Judge when a mock helps a test and when it hides a real bug
---

## Introduction

A test is a small program that runs your code and fails loudly when the code stops doing what it should. In a React application that sounds simple, but there is a real question hiding inside it: *what should it do?* A component has an outside — the text, buttons and inputs a person sees, and the requests it sends — and an inside — its state variables, its hooks, the names of its child components, the order of its effects. A test can check either.

Tests that check the inside feel precise, yet they cause two kinds of damage. They fail when you refactor code that still works (a **false negative** in the sense that nothing is broken but the suite says it is), which teaches the team to ignore red builds. And they pass when the user-facing behaviour is broken, because the internal state looked right while the button was disabled or the text never rendered. A suite like that costs time and gives little **confidence** — the thing a test suite is really for: being able to change and ship code knowing it still works.

This lesson sets the philosophy the rest of the React testing module builds on. The guiding rule, popularised by Kent C. Dodds and built into React Testing Library, is:

> The more your tests resemble the way your software is used, the more confidence they can give you.

You will see what that means at three scales — unit, integration and end-to-end — and at the level of a single assertion.

## Before you start

- [[b4-function-components]], [[b4-props]] and [[b4-state]] — you should be able to read a small function component with `useState`.
- [[b4-react-events]] — how clicks and typing reach handlers.
- [[b4-data-fetching]] — helpful for the parts about mocking the network.

No testing experience is assumed. Test code in this module uses **Vitest** (a test runner with a Jest-compatible API: `test`, `expect`, `vi.fn()`) and React Testing Library, taught fully in [[b4-testing-library]].

## The intuition

Imagine hiring someone to check that a coffee machine works. One inspector opens the casing and confirms that the heating element reaches 92 °C and that a specific relay clicks. Another presses the button and checks that a cup of hot coffee comes out. If the manufacturer replaces the relay with a better part, the first inspector reports a failure even though the coffee is fine. If the pump breaks, the first inspector may still pass the machine, because the relay clicked.

The second inspector checks the **contract** — what the machine promises its user. That is the behaviour you want tests to lock down. The internals are free to change; the contract is not.

The analogy has a limit: sometimes an internal part is itself a contract for other developers. A shared hook or a utility function has callers, and its signature is its public interface. Testing that interface directly is behaviour testing too — the "user" is the calling code.

## What a test should give you

A useful way to judge any test is to ask four questions.

| Question | A good test… |
|---|---|
| Does it fail when the feature breaks? | Catches real regressions a user would notice |
| Does it stay green when I refactor? | Survives renaming state, splitting components, swapping libraries |
| Is the failure message useful? | Points to what the user would have seen go wrong |
| Is it fast and reliable? | Runs in milliseconds to seconds and never fails at random |

No single test scores perfectly on all four, which is why teams combine different levels of tests. **Code coverage** — the percentage of lines executed during tests — measures only that code *ran*, not that anything checked its result. A test with no assertions can reach 100% coverage. Use coverage to find untested areas, never as the goal.

## Unit vs Integration vs E2E {#b4-test-levels}

Tests are usually grouped by how much of the system they run at once. The bigger the slice, the more realistic the test — and the slower and more fragile it becomes.

A **unit test** runs one small piece in isolation: a pure function, a reducer, a custom hook, or one component with its collaborators replaced. In React, a unit test of a `formatPrice(cents)` helper or a `cartReducer(state, action)` runs in microseconds and pinpoints the bug exactly when it fails.

An **integration test** runs several pieces together the way they cooperate in the app. For React, the typical integration test renders a feature — say a checkout form with its child inputs, its validation hook, its context provider — into a simulated DOM (jsdom), types into it like a user, and checks what appears. The network is usually replaced by a fake server, so the test is still fast (tens to hundreds of milliseconds) and deterministic.

An **end-to-end (E2E) test** runs the real application in a real browser: real bundle, real routing, often a real or staging backend. A tool such as Playwright or Cypress opens the page, clicks and types, and checks the result. It proves the whole system works, but each test takes seconds, needs servers running, and can fail for reasons unrelated to your change (a slow network, a shared test database). E2E testing has its own lesson: [[b4-e2e-testing]].

| | Unit | Integration | End-to-end |
|---|---|---|---|
| Scope | One function, hook or component | A feature: several components, hooks, providers | The deployed app in a browser |
| Environment | Node | Node + jsdom | Real browser + servers |
| Typical speed | Under 1 ms – few ms | 10 – 500 ms | Seconds per test |
| Catches | Logic bugs in one piece | Wiring bugs between pieces, most UI bugs | Configuration, routing, backend and browser bugs |
| Misses | How pieces fit together | Real browser layout, real network, real backend | Little, but failures are slow to diagnose |
| Flakiness risk | Very low | Low | Highest |

### The pyramid and the trophy

The classic **test pyramid** says: write many unit tests, fewer integration tests, and very few E2E tests, because lower levels are cheap. For frontend code, Kent C. Dodds proposed the **testing trophy**: a base of **static analysis** (TypeScript and ESLint catch typos and wrong prop types without running anything), a thin layer of unit tests, a *thick* middle of integration tests, and a small top of E2E tests.

```mermaid title="The testing trophy for a React app"
flowchart TB
  E2E["End-to-end: few, critical user journeys"]
  INT["Integration: most tests, features rendered with RTL"]
  UNIT["Unit: pure logic, reducers, tricky hooks"]
  STATIC["Static: TypeScript, ESLint"]
  E2E --> INT --> UNIT --> STATIC
```

The reasoning behind the trophy is about the cost-to-confidence ratio. In a React app, most bugs live in the wiring — a prop not passed, a context missing, a handler that updates the wrong state, a loading state that never ends. A unit test of each component with its children mocked cannot see wiring bugs. An integration test can, and with jsdom it is almost as fast as a unit test. So the middle layer gives the most confidence per second of runtime.

Neither shape is a law. A library of date utilities is almost all unit tests. A marketing site with little logic may need only a few E2E smoke tests. Choose by asking where your bugs actually come from.

### Choosing a level for a behaviour

A practical rule: **test at the lowest level that can see the bug you are worried about.**

| Behaviour | Good level | Why |
|---|---|---|
| `calculateTax(amount, region)` returns the right value for 20 cases | Unit | Pure logic, many cases, no UI needed |
| Submitting the sign-up form with an invalid email shows an error | Integration | Needs the form, validation and rendering together |
| Clicking "Add to cart" updates the badge in the header | Integration | Two components linked by context or a store |
| A logged-out user visiting `/account` is sent to `/login` | Integration with a memory router, plus one E2E | Routing logic testable in jsdom; real redirects need a browser |
| Payment completes through the real provider sandbox | E2E | Only a real browser and backend can prove it |
| A dropdown positions itself above the input near the bottom of the screen | E2E or visual test | jsdom does not compute layout |

That last row matters: **jsdom implements the DOM but not layout or painting**. `getBoundingClientRect()` returns zeros, CSS does not hide elements unless a test checks styles explicitly, and there is no real scrolling. Anything that depends on how the page *looks* needs a real browser.

## Avoiding Implementation-Detail Tests {#b4-avoid-implementation-tests}

An **implementation detail** is anything about a component that its users — the person at the screen, or the developer rendering it with props — cannot observe. State variable names, the number of `useState` calls, whether a component uses `useReducer` or a store, internal method names, the component tree shape, CSS class names chosen for styling, and how many times it re-rendered are all implementation details. A test that depends on them breaks when you change *how* the component works even if *what it does* is unchanged.

Behaviour, by contrast, is what crosses the component's boundary: what is rendered (text, roles, labels, enabled or disabled controls), what happens when the user interacts, which callback props are called with which arguments, and which network requests are sent.

### An example of the difference

Here is a counter that should never go below zero.

```jsx title="Counter.jsx"
import { useState } from 'react';

export function Counter() {
  const [count, setCount] = useState(0);
  return (
    <div>
      <p>Count: {count}</p>
      <button onClick={() => setCount((c) => c + 1)}>Increment</button>
      <button disabled={count === 0} onClick={() => setCount((c) => c - 1)}>
        Decrement
      </button>
    </div>
  );
}
```

An implementation-detail test reaches inside. With the old Enzyme library this looked like `wrapper.state('count')` or `wrapper.instance().increment()`. With hooks people try to spy on `React.useState` or assert that a child component received `count={1}`. All of these break if you rename `count`, move the state to a reducer, or extract `<CountDisplay>` — and none of them notices if the button's `onClick` is wired to the wrong function, because they never click.

The behaviour test does what a user does and checks what a user sees:

```jsx title="Counter.test.jsx"
import { useState } from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

function Counter() {
  const [count, setCount] = useState(0);
  return (
    <div>
      <p>Count: {count}</p>
      <button onClick={() => setCount((c) => c + 1)}>Increment</button>
      <button disabled={count === 0} onClick={() => setCount((c) => c - 1)}>
        Decrement
      </button>
    </div>
  );
}

test('counts up and never below zero', async () => {
  const user = userEvent.setup();
  render(<Counter />);

  expect(screen.getByText('Count: 0')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Decrement' })).toBeDisabled();

  await user.click(screen.getByRole('button', { name: 'Increment' }));
  expect(screen.getByText('Count: 1')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Decrement' })).toBeEnabled();

  await user.click(screen.getByRole('button', { name: 'Decrement' }));
  expect(screen.getByText('Count: 0')).toBeInTheDocument();
});
```

```output
✓ Counter.test.jsx > counts up and never below zero
```

(The component is repeated inside the test file so the block runs on its own; normally you would import it.) Rewrite `Counter` with `useReducer`, split it into three components, or rename every variable, and this test still passes. Break the decrement handler and it fails with a message about the text the user would see. That is the trade you want.

### Two kinds of user

Every component has two users, and both define legitimate behaviour:

1. **The end user** sees rendered output and interacts with it. Test through roles, labels and text.
2. **The developer user** renders the component with props and receives callbacks. Asserting that `onSubmit` was called with `{ email: 'a@b.com' }` is a behaviour test, because the callback's contract is part of the component's public API.

What neither user can see is how the component meets those contracts. A test should not care.

### Signals that a test depends on implementation details

- It queries by CSS class, `id` or component display name instead of role, label or text.
- It reads or sets component state, or calls methods on an instance.
- It mocks a child component only to assert which props it received.
- It asserts on render counts, hook call counts or effect order.
- It uses shallow rendering, which renders one level and replaces children with placeholders — so it cannot see what the user sees.
- It breaks when you refactor without changing what is on screen.

`data-testid` attributes sit in between. They do not break on refactors as easily as classes, but users cannot see them either, so a test that passes with `getByTestId` does not prove the element is labelled or accessible. Use them as a last resort for elements with no accessible role or text.

### What about mocks?

Mocking replaces a real dependency with a fake one. Mocks are useful at **system boundaries** — the network, timers, the current date, browser APIs that jsdom lacks — because those are slow, non-deterministic or unavailable in tests. Mocks are harmful when they replace your *own* modules inside the feature under test: if you mock the `useCart` hook to return a fixed cart, the test no longer checks that the hook and the component agree. The further from the boundary you mock, the less your test proves. [[b4-async-testing]] shows how to mock the network at the request level so your fetching code still runs.

> [!MISTAKE] Testing that React works
> A test that sets a prop and asserts that the prop is in the output (`render(<Title text="Hi" />)` then expect "Hi") mostly tests React. Spend tests on logic you wrote: conditions, validation, state transitions, error handling.

## In real systems

Most React teams today run Vitest or Jest with React Testing Library for unit and integration tests in Continuous Integration (CI) on every pull request, and a smaller Playwright suite against a preview deployment for the few journeys that must never break — sign-in, checkout, the main create-and-save flow. TypeScript and ESLint (including `eslint-plugin-testing-library` and `eslint-plugin-jest-dom`, which flag queries by class and other anti-patterns) run before any test.

The practical outcome teams aim for is that a refactor touching fifty files leaves the test suite green unless behaviour really changed, and that a red test tells a reviewer what a user would have experienced.

## Trade-offs and alternatives

Behaviour-focused integration tests are slower than isolated unit tests and, when they fail, the bug may be anywhere in the rendered feature. You trade pinpoint diagnosis for realism. When a piece of logic is complex — a pricing calculation, a reducer with many transitions — extract it into a pure function and unit-test it directly with many cases, then keep one or two integration tests that prove the UI uses it.

E2E tests give the most confidence per test but cost the most to write, run and maintain. Keep them for critical paths and for things jsdom cannot do.

Snapshot tests, which compare rendered output to a saved copy, are cheap to write but tend to test implementation details at scale; [[b4-snapshot-testing]] explains when they are worth it.

## Common mistakes

- **Chasing 100% coverage.** It leads to tests of trivial code and of internals. Cover the behaviours that would hurt users if broken.
- **Mocking every child component.** The test then checks only that one component passes props, not that the feature works. Render the real children unless one is slow or calls something external.
- **Asserting on state.** State is invisible to users. Assert on the text, attributes or calls that state produces.
- **Using E2E for everything.** A suite of 500 browser tests takes long enough that people stop running it locally. Push behaviour checks down to integration tests where possible.
- **One giant test per feature.** When it fails you cannot tell what broke. Write one test per behaviour, with a name that reads like a requirement.

## Interview perspective

Interviewers ask "how do you decide what to test?" to see whether you think in terms of risk and confidence. A strong answer names the trophy (or pyramid), explains that most React bugs are wiring bugs and therefore integration tests in jsdom give the best return, and says E2E is for critical journeys and real-browser behaviour.

"What is an implementation-detail test?" — give a concrete example (asserting on state, querying by class), say what breaks it (refactors) and what it misses (wiring bugs), and describe the replacement (query by role, interact with `userEvent`, assert on output and callbacks).

A common follow-up is "when would you mock?" — answer: at boundaries (network, time, randomness, missing browser APIs), not your own modules in the feature under test, and preferably at the request level rather than by mocking your fetch wrapper.

## Practice

1. List five behaviours of a login form (empty submit, invalid email, server error, success redirect, show-password toggle) and assign each to unit, integration or E2E with a one-line reason.
2. Take this test and explain two ways it can pass while the feature is broken: `expect(wrapper.find('.btn-primary').length).toBe(1)`.
3. Rewrite a test that asserts `setIsOpen` was called into one that asserts the dialog content is visible.

```quiz
Q: Which test is most likely to break during a refactor that does not change behaviour?
- [ ] Clicking the "Save" button and asserting the text "Saved" appears
- [x] Asserting the component's `isSaving` state is `true` after clicking
- [ ] Asserting the `onSave` prop was called with the form values
- [ ] Asserting a request was sent to `/api/save`
> State names and shapes are implementation details: moving to a reducer or renaming the variable breaks the test. The other three check what crosses the component boundary — rendered text, a callback contract, and a network request — which survive refactors.
```

```quiz
Q: Why does the testing trophy put most effort into integration tests for React apps?
- [ ] Integration tests run faster than unit tests
- [ ] Unit tests cannot be written for components
- [x] Most frontend bugs are in how pieces are wired together, and jsdom makes those tests nearly as cheap as unit tests
- [ ] E2E tools cannot test React
> Integration tests are slower than unit tests, not faster; their value is that they see wiring bugs (missing providers, wrong handlers) that isolated unit tests mock away, at a cost far below a real browser.
```

```quiz
Q: A dropdown must open upward when there is no room below it. Where should that be tested?
- [ ] A unit test with jsdom measuring `getBoundingClientRect`
- [x] A real-browser test (E2E or visual), because jsdom does not compute layout
- [ ] A snapshot test
- [ ] It cannot be tested
> jsdom implements the DOM API but not layout, so element sizes and positions are all zero. Only a real rendering engine can show where the dropdown actually appears.
```

## Quick revision {#quick-revision}

- Goal of tests: confidence to change and ship code, not coverage numbers.
- Guiding rule: the more tests resemble real use, the more confidence they give.
- Unit = one piece in isolation, fastest; integration = a feature rendered in jsdom with network faked; E2E = real app in a real browser, slowest and most flaky.
- Trophy: static analysis base, few unit, most integration, few E2E.
- Test at the lowest level that can see the bug; layout and real network need a browser.
- Implementation details: state, instance methods, class names, child props, render counts, shallow rendering.
- Behaviour: rendered roles/text, interactions, callback props and their arguments, network requests.
- Mock at boundaries (network, time, missing browser APIs), not your own modules.

## Key takeaways {#key-takeaways}

- A test is valuable when it fails for real regressions and stays green for refactors.
- Integration tests with React Testing Library give React apps the best confidence for their cost; keep E2E for critical journeys and browser-only behaviour.
- Components have two users — the person at the screen and the developer passing props — and tests should check only what those users can observe.
- Queries by role and label, real user interactions, and assertions on visible output make tests both robust and accessibility-aware.
- Coverage shows what ran, not what was checked.
