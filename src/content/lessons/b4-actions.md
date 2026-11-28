---
summary: Actions are React 19's model for mutations — functions run inside a transition that may be async, with pending state, results, optimistic updates and errors handled by React. You will learn how async transitions work and how useActionState, useOptimistic, use and useFormStatus build on them.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what an Action is and how an async transition tracks pending state across an await
  - Implement a mutation with useActionState and explain how its reducer-like signature queues submissions
  - Build optimistic UI with useOptimistic and trace how it reverts on success and failure
  - Read promises and context with use, and explain why it may be called conditionally
  - Use useFormStatus to build a reusable submit button and explain its parent-form restriction
---

## Introduction

Almost every interactive app *changes* data: it saves a profile, adds an item to a cart, likes a post, sends a message. Each of these **mutations** has the same life cycle. The user triggers it; the UI should show that work is happening; the request may succeed or fail; the UI should show the result; and while it runs, the user should not be able to start a conflicting copy by clicking twice.

Before React 19, every component implemented that life cycle by hand:

```jsx title="Before: React 18 style"
function UpdateName() {
  const [name, setName] = useState('');
  const [error, setError] = useState(null);
  const [isPending, setIsPending] = useState(false);

  async function handleSubmit() {
    setIsPending(true);
    const err = await updateName(name);
    setIsPending(false);
    if (err) setError(err);
  }
  // ...
}
```

This looks fine but hides real bugs. If two submissions overlap, the first one to finish sets `isPending` to `false` while the second is still running. If the component re-renders between the calls, `error` from a previous attempt lingers. Every team writes this slightly differently.

React 19 introduces **Actions**: functions that run inside a transition, which React 19 allows to be asynchronous. React tracks the pending state for you, sequences submissions, discards optimistic values when the work ends, and routes errors to Error Boundaries. On top of Actions sit four APIs, each taught in its own section of this lesson:

- [[b4-async-actions|Async Actions]] — the core mechanism: `startTransition(async () => ...)`.
- [[b4-use-action-state|useActionState]] — the latest result of an action and its pending flag.
- [[b4-use-optimistic|useOptimistic]] — show the expected result immediately.
- [[b4-use-hook|use]] — read a promise or context during render.
- [[b4-use-form-status|useFormStatus]] — read the status of the surrounding form.

## Before you start

- **Transitions** — [[b4-transitions]] and [[b4-use-transition]]. You need to know that a transition marks updates as non-urgent and gives you an `isPending` flag.
- **Suspense** — [[b4-suspense]]. `use(promise)` suspends like a lazy component.
- **Error Boundaries** — [[b4-error-boundaries]]. Errors thrown by actions go to them.
- **Context** — [[b4-usecontext]], for the context half of `use`.
- **Forms** — [[b4-form-submission]]. Form actions themselves are covered in [[b4-form-actions]]; this lesson uses them in examples.

## The intuition

Picture a restaurant order ticket. When you order, the waiter writes a ticket and pins it to the rail (the action starts; the transition is pending). The kitchen works on it while you keep talking (the UI stays responsive). The waiter may tell the table "your soup is coming" before it is ready (optimistic state). When the dish arrives, the ticket is removed, and what is on the table is the truth (the transition ends; optimistic state is discarded; real state is shown). If the kitchen runs out, the waiter comes back with an apology (the error goes to a boundary, or the action returns an error result).

The important part of the analogy is the ticket: React needs a record of "work in progress" to know when to show spinners and when to throw away guesses. In React 19 that record is the transition.

## Async Actions {#b4-async-actions}

An **Async Action** is an `async` function passed to `startTransition` (from `useTransition` or the standalone `startTransition` export). React 18 required the callback to be synchronous: any state update after an `await` simply escaped the transition. React 19 changes the rule: if the callback returns a promise, React keeps the transition pending until the promise settles. By convention, the React team calls any function that triggers a transition an "Action", and names props that accept one with an `action` suffix, such as `submitAction`.

### What React does while it runs

```jsx title="AsyncAction.jsx"
function SaveButton() {
  const [isPending, startTransition] = useTransition();
  const [count, setCount] = useState(0);

  function handleClick() {
    startTransition(async () => {
      // isPending is true from here...
      await new Promise((r) => setTimeout(r, 1000));
      // ...until this function's promise settles.
      startTransition(() => setCount((c) => c + 1));
    });
  }

  return (
    <button onClick={handleClick} disabled={isPending}>
      {isPending ? 'Saving…' : `Saved ${count} times`}
    </button>
  );
}
```

Clicking the button immediately re-renders with `isPending === true` — that render is urgent, so the label switches at once. One second later the inner transition commits `count + 1`, and when the outer async function finishes, `isPending` becomes `false` in the same commit. You never declared a loading flag; the transition is the loading flag.

Tracing this pattern with React 19.2 in a test DOM (jsdom), with a 10 ms delay and logging `isPending` and `count` on each render printed:

```output
T false 0
T true 0
T false 1
```

Three renders: idle, pending, done. There is no intermediate render where `isPending` is false but `count` is stale.

### Why updates after `await` need another `startTransition`

React knows which updates belong to a transition by setting a flag while your callback runs synchronously. The code after an `await` runs later, from the microtask queue, after `startTransition` has returned and cleared the flag. JavaScript does not yet provide a standard way to carry context across `await` (the TC39 AsyncContext proposal is still in progress), so React cannot tell that the continuation belongs to the same action. An update made there is therefore an ordinary **urgent** update.

Usually the visible effect is subtle, but with optimistic state it is easy to see. In the example below (traced with React 19.2), the action adds an optimistic item, awaits, and then calls `setItems` *without* wrapping it:

```output
L ["a"]
L ["a","b (sending)"]
L ["a","b","b (sending)"]
L ["a","b"]
```

The third render shows both the real item and the optimistic one, because the unwrapped `setItems` committed urgently while the action was still pending. Wrapping it in `startTransition(() => setItems(...))` removes that render: the real item and the end of the optimistic state commit together. The rule is simple: **inside an async action, wrap every state update that comes after an `await`.** The React docs describe this as a known limitation that will go away once JavaScript has async context.

### Errors in actions

If an Async Action passed to `startTransition` throws (or its promise rejects), React re-throws the error during render so the nearest [[b4-error-boundaries|Error Boundary]] can display it. Expected failures — a validation error, "username taken" — should not be thrown; return them as data (which is exactly what [[b4-use-action-state|useActionState]] is for). Reserve throwing for genuinely unexpected failures.

### Ordering and interruption

Transitions are interruptible: if the user types in an input while a transition renders, React handles the keystroke first. For async actions, multiple overlapping calls to the same `startTransition` are all part of pending work, and `isPending` stays true until all of them finish. React does **not** cancel the earlier network request; if responses can arrive out of order and order matters, you still need to guard against it, for example by having the server return the authoritative final state, or by using `useActionState`, which queues calls (next section).

### When not to use an Async Action

Transitions are for non-urgent work. A controlled input's `onChange` must update state urgently, or the text field lags behind typing. Also, `startTransition` gives you no result value: the function's return value is ignored. When you need the result, use `useActionState`.

## useActionState {#b4-use-action-state}

**`useActionState`** wraps an action function and keeps the **result of the most recent call** as state. It is the React 19 answer to "I submitted a form; now I need to show what the server said".

```js
const [state, formAction, isPending] = useActionState(actionFn, initialState, permalink?);
```

- `actionFn(previousState, payload)` is your function. It receives the previous state and whatever argument you call the action with (a `FormData` object when used as a form action). Whatever it returns — or resolves to, if it is async — becomes the new `state`.
- `initialState` is the state before the first call.
- `formAction` is a new function you call (or pass to `<form action>` or `<button formAction>`) to trigger the action.
- `isPending` is `true` while a call is in progress.
- `permalink` (optional) is a URL used by server-rendered forms with Server Functions so the form can work before JavaScript loads; you can ignore it in client apps.

It was called `useFormState` and lived in `react-dom` during the canary period; React 19 renamed it, moved it to `react`, and added `isPending`. If you see `useFormState` in older code, it is the same idea.

### A complete example

```jsx title="Signup.jsx"
async function signup(previousState, formData) {
  await new Promise((r) => setTimeout(r, 500)); // stands in for fetch()
  const email = formData.get('email');
  if (!email.includes('@')) {
    return { error: 'Enter a valid email', attempts: previousState.attempts + 1 };
  }
  return { error: null, attempts: previousState.attempts + 1, done: email };
}

function Signup() {
  const [state, formAction, isPending] = useActionState(signup, {
    error: null,
    attempts: 0,
  });

  return (
    <form action={formAction}>
      <input name="email" placeholder="you@example.com" />
      <button disabled={isPending}>{isPending ? 'Signing up…' : 'Sign up'}</button>
      {state.error && <p role="alert">{state.error}</p>}
      {state.done && <p>Welcome, {state.done}</p>}
      <p>Attempts: {state.attempts}</p>
    </form>
  );
}
```

Walk through one submission. The user types `bob` and submits. React calls `formAction` with the form's `FormData` inside a transition; `isPending` becomes `true` and the button reads "Signing up…". After 500 ms, `signup` returns an object with an error, which becomes `state`, and `isPending` returns to `false` in the same render. Notice what the component did *not* declare: no `error` state, no `isPending` state, no try/finally.

A similar component (an action that requires a `name` field) was traced with React 19.2 and jsdom; each line is one render, showing `state` and `isPending`:

```output
render {"error":null,"count":0} false
render {"error":null,"count":0} true
render {"error":"Name is required","count":0} false
```

The form's uncontrolled `<input>` is **reset** after the action finishes, because React resets forms whose `action` is a function once the transition completes — even when your action returned an error. That surprises people: the user's invalid input disappears. If you need to keep it, either return the submitted values in the state and use them as `defaultValue`, or make the field controlled. [[b4-form-actions]] discusses this further.

### Why the signature looks like a reducer

`actionFn(previousState, payload)` has the same shape as a [[b4-usereducer|reducer]], and that is deliberate. When the user triggers the action several times quickly, React **queues** the calls and runs them one after another, each receiving the state produced by the previous one. A counter action that returns `prev + 1` therefore counts every click correctly even though each call is async. The cost is latency: queued calls run sequentially, so five rapid clicks on a 500 ms action take 2.5 seconds to settle. If the calls are independent, that serialisation may be more than you need.

### Calling it outside a form

`formAction` is not limited to forms. You can call it from an event handler, but then you must call it inside a transition yourself, otherwise React warns that an async action was called outside a transition and `isPending` will not update:

```jsx
<button onClick={() => startTransition(() => formAction({ qty: 1 }))}>Add</button>
```

When passed to `<form action>` or `formAction`, React wraps the call in a transition for you.

### Where it fits

Use `useActionState` when the result of the action drives the UI: validation messages, a server-assigned id, a success banner. For mutations whose result you ignore, `useTransition` alone is lighter. For server data that many components read and that needs caching, combine it with a query library rather than storing the server's data in action state.

## useOptimistic {#b4-use-optimistic}

**Optimistic UI** means showing the result of an action before the server confirms it, on the bet that it will succeed. A "like" button that turns red instantly, or a chat message that appears at once in a lighter colour, feels much faster than one that waits a few hundred milliseconds. The hard parts are cleaning up: replacing the guess with the real data when the server responds, and reverting it when the request fails. **`useOptimistic`** handles both.

```js
const [optimisticValue, addOptimistic] = useOptimistic(value, updateFn?);
```

- `value` is the real state (from `useState`, props, or a server).
- `updateFn(currentValue, optimisticArg)` returns the value to show while an action is pending. If omitted, the argument you pass replaces the value.
- `optimisticValue` equals `value` when no action is pending, and the result of applying all pending optimistic updates to `value` otherwise.
- `addOptimistic(arg)` records an optimistic update. It must be called inside an Action (a transition or form action).

### How it reverts

The key rule: **optimistic updates last exactly as long as the transition they were made in.** When that transition finishes, React throws away the optimistic updates and renders from `value` again. If the action succeeded and updated `value`, the screen now shows the real data. If it failed and `value` did not change, the screen shows the old value — the optimistic change has disappeared, with no rollback code at all.

```jsx title="Messages.jsx"
function Messages() {
  const [messages, setMessages] = useState(['Hello']);
  const [optimistic, addOptimistic] = useOptimistic(
    messages,
    (current, text) => [...current, `${text} (sending…)`],
  );

  async function send(formData) {
    const text = formData.get('text');
    addOptimistic(text);                       // shown immediately
    await new Promise((r) => setTimeout(r, 1000));
    if (text === 'fail') return;               // server "rejected" it
    startTransition(() => setMessages((m) => [...m, text]));
  }

  return (
    <>
      <ul>{optimistic.map((m, i) => <li key={i}>{m}</li>)}</ul>
      <form action={send}>
        <input name="text" />
        <button>Send</button>
      </form>
    </>
  );
}
```

A trimmed-down copy of this component (initial list `['a']`, a 10 ms delay and the label ` (sending)`) was traced with React 19.2 in jsdom. Each line is one render of the list, while sending `b` and then `fail`:

```output
L ["a"]
L ["a","b (sending)"]
L ["a","b"]
L ["a","b","fail (sending)"]
L ["a","b"]
```

The `b` send shows the optimistic entry, then exactly one render with the confirmed list. The `fail` send shows its optimistic entry, then it vanishes when the action ends, because the real `messages` never changed. In a real app you would also show an error, perhaps through `useActionState`.

### Multiple pending updates

If the user sends three messages quickly, three optimistic updates are pending at once. React applies `updateFn` for each of them on top of `value`, in order. When the base `value` changes (one message is confirmed), React re-applies the remaining pending updates on the new base. This is why `updateFn` must be a **pure** function of its inputs: React may call it more than once.

### Design considerations

Use optimistic UI only for actions that almost always succeed and are cheap to undo visually: likes, toggles, adding to a list, renaming. Do not use it for payments, irreversible operations or anything where a false "done" would mislead the user. Mark optimistic items visually (lighter colour, "sending…") so a revert is not confusing. Keys matter too: if an optimistic item later becomes a real item with a server id, give the optimistic item a client-generated id that the server echoes back, so React can keep the same DOM node. [[b4-optimistic-ui]] covers these patterns in the context of forms.

## use {#b4-use-hook}

**`use`** is a React API that reads the value of a **resource** during render. In React 19 a resource is either a **promise** or a **context**.

```js
const value = use(resource);
```

It is not technically a hook (React calls it an API) because it breaks one of the [[b4-rules-of-hooks|Rules of Hooks]]: **`use` may be called inside conditions and loops.** It must still be called during render, in a component or a custom hook — not in an event handler, effect or plain function — and not inside a `try`/`catch` block (React shows an error; wrap the component in an Error Boundary instead).

### Reading context conditionally

`use(SomeContext)` returns the same value as `useContext(SomeContext)`, but because it may sit inside an `if`, a component can skip reading context entirely on paths that do not need it.

```js title="use-context.mjs"
import { createElement as h, createContext, use } from 'react';
import { renderToString } from 'react-dom/server';

const Theme = createContext('light');

function Label({ show }) {
  if (!show) return h('span', null, 'hidden');
  const theme = use(Theme); // after an early return: fine for use, illegal for hooks
  return h('span', null, theme);
}

console.log(renderToString(
  h(Theme, { value: 'dark' }, h(Label, { show: true }), h(Label, { show: false }))));
```

```output
<span>dark</span><span>hidden</span>
```

Calling `useContext` after that early return would break the rule that hooks run in the same order every render. `use` is allowed because React does not track context reads by call order. (The example also uses `<Theme value>` directly as a provider, which React 19 allows.)

### Reading a promise

`use(promise)` returns the resolved value. If the promise is still pending, the component **suspends**: React shows the nearest `<Suspense>` fallback and retries the render when the promise settles. If the promise rejects, the nearest Error Boundary renders.

```js title="use-promise.mjs"
import { createElement as h, use, Suspense } from 'react';
import { prerender } from 'react-dom/static';

const userPromise = new Promise((r) => setTimeout(() => r('Ada'), 10));

function Name() {
  return h('b', null, use(userPromise));
}

const { prelude } = await prerender(
  h(Suspense, { fallback: 'Loading' }, h(Name)));
let html = '';
for await (const chunk of prelude) html += Buffer.from(chunk).toString();
console.log(html);
```

```output
<!--$--><b>Ada</b><!--/$-->
```

`prerender` waits for all data, so the output contains the resolved name (the `<!--$-->` comments mark the Suspense boundary). In the browser, the fallback shows first and the name replaces it when the promise resolves.

### The rule that trips everyone: stable promises

`use` does not create or cache promises. If you write `use(fetch('/api/user').then((r) => r.json()))` inside a component, each render creates a **new** promise; the component suspends, React retries, a new promise is created, and it suspends again — forever. React warns about promises created during render in client components. The promise must come from somewhere stable:

- created in a **Server Component** and passed as a prop to a Client Component (the main use case React designed it for; see [[b4-server-components]]);
- created once outside the component, or stored in state or a cache;
- returned from a data library or framework that caches by key.

A common pattern is to start fetching early (in a route loader or parent) and pass the promise down, so the fetch begins before the component that needs it renders. That avoids the [[b4-network-waterfalls|waterfalls]] that fetching in effects creates.

### use versus useEffect for data

Fetching in `useEffect` renders once with no data, then fetches, then re-renders; you write loading and error state by hand and handle races yourself. With `use` plus Suspense, the component is written as if the data were already there; loading lives in the Suspense fallback and failures in the Error Boundary. The price is that you must manage where the promise comes from. See [[b4-suspense-data]].

## useFormStatus {#b4-use-form-status}

**`useFormStatus`** is a hook from `react-dom` (not `react`) that gives a component the submission status of the `<form>` it is rendered inside.

```js
import { useFormStatus } from 'react-dom';
const { pending, data, method, action } = useFormStatus();
```

- `pending` — `true` while the parent form's action is running.
- `data` — the `FormData` being submitted, or `null` when not submitting.
- `method` — `'get'` or `'post'`.
- `action` — the function (or URL) passed to the form's `action`, or `null`.

### The problem it solves

Design systems want a reusable `<SubmitButton>` that disables itself and shows a spinner while its form submits. Without `useFormStatus`, the form owner must pass `isPending` into the button as a prop, through every layer in between. With it, the button asks the form directly:

```jsx title="SubmitButton.jsx"
import { useFormStatus } from 'react-dom';

function SubmitButton({ children }) {
  const { pending, data } = useFormStatus();
  return (
    <button type="submit" disabled={pending}>
      {pending ? `Saving ${data.get('name')}…` : children}
    </button>
  );
}

function ProfileForm() {
  async function save(formData) {
    await new Promise((r) => setTimeout(r, 1000));
  }
  return (
    <form action={save}>
      <input name="name" defaultValue="Ada" />
      <SubmitButton>Save</SubmitButton>
    </form>
  );
}
```

Submitting shows "Saving Ada…" on a disabled button for one second. `ProfileForm` passes nothing to the button. In a React 19.2 trace, the button rendered with `pending: true` and `data.get('name')` returning the submitted value while the action ran, then `pending: false, data: null` after.

### The parent-form rule

`useFormStatus` reports only on a `<form>` that is an **ancestor** of the component calling it. If you call it in the same component that renders the `<form>`, it returns `pending: false` forever, because that form is not its parent — it is its child. This is the most common bug with the hook. The fix is to move the hook into a child component, as `SubmitButton` does. It also only tracks forms whose `action` is a function or that React submits; it does not track a form submitted by your own `onSubmit` handler.

Think of it like context: the `<form>` acts as a provider, and only descendants can read it.

### useFormStatus versus useActionState

Both give a pending flag. `useActionState` lives in the component that owns the action and also gives you the result. `useFormStatus` lives in any descendant and gives you the status and submitted data, but no result. Typical forms use both: `useActionState` in the form component for errors, `useFormStatus` in a shared button.

## How it works internally

```mermaid title="Life of a form submission with Actions"
sequenceDiagram
  participant U as User
  participant R as React
  participant A as Action
  U->>R: submit form
  R->>R: start transition, isPending = true, render
  R->>A: call action(prevState, formData)
  A->>R: addOptimistic(...)
  R->>R: render with optimistic value
  A-->>R: promise resolves with new state
  R->>R: end transition: drop optimistic, set state, isPending = false, reset form
```

Every API in this lesson hangs off the transition. `useTransition`'s `isPending` and `useActionState`'s `isPending` are true while the transition runs. `useFormStatus` is set by the form's transition. Optimistic updates are tagged with the transition that created them and dropped when it ends. `use` is different: it is Suspense's mechanism (throwing to the nearest boundary) exposed as an API, which is why it pairs naturally with data passed into actions and Server Components.

## In real systems

In Next.js and other React Server Component frameworks, the action is often a **Server Function** (`'use server'`) that writes to a database. It is passed to `useActionState`, the form works before hydration through the `permalink` and progressive enhancement, and `useOptimistic` covers the round-trip delay. See [[b4-server-actions]] and [[b4-next-server-actions]].

In client-only apps, actions call `fetch` or a query library's mutation function; after success, they invalidate the relevant cached queries. Design systems ship a `SubmitButton` built on `useFormStatus`. Social and chat features use `useOptimistic` for likes, reactions and sent messages.

## Trade-offs and alternatives

| Need | Good fit |
|---|---|
| Pending flag for a mutation, result ignored | `useTransition` with an async callback |
| Result of a mutation drives the UI | `useActionState` |
| Show expected result instantly | `useOptimistic` |
| Status inside a reusable form control | `useFormStatus` |
| Read a promise passed from a server or loader | `use` + Suspense |
| Cached server data shared across screens, retries, refetching | A query library such as TanStack Query |

These primitives do not provide caching, retries, deduplication across components or cancellation. `useActionState` serialises calls, which is correct for dependent updates and slow for independent ones. And everything here inherits transition semantics: work is interruptible and non-urgent, which is wrong for typing.

## Common mistakes

**Not wrapping updates after `await`.** They become urgent and can show the optimistic and real value at once. Wrap them in `startTransition`.

**Calling `addOptimistic` outside an action.** React warns that an optimistic update occurred outside a transition, and the value reverts immediately. Call it inside a form action or `startTransition`.

**Calling `useFormStatus` in the component that renders the form.** It only sees ancestor forms. Move it into a child.

**Creating the promise inside the component passed to `use`.** Every render makes a new promise and the component suspends forever. Create it outside render or cache it.

**Throwing for validation errors.** Thrown errors replace the UI with the Error Boundary fallback. Return expected errors from the action as state.

**Expecting the form to keep its values after an error.** Function-action forms reset uncontrolled fields after the action. Return the submitted values or use controlled fields if you need them kept.

**Calling the `useActionState` action from a click handler without a transition.** Wrap it in `startTransition`, or `isPending` will not update.

## Interview perspective

**"Explain Actions in React 19."** An Action is a function run inside a transition; React 19 allows it to be async and keeps the transition pending until it settles. That gives automatic pending state, optimistic updates scoped to the action, and error handling via Error Boundaries. Mention the post-`await` limitation and the reason for it (no async context in JavaScript).

**"How does `useOptimistic` roll back on failure?"** It does not run rollback code. Optimistic values exist only while their transition is pending; when it ends, React renders the real state. If the real state did not change, the UI returns to it.

**"Why can `use` be called conditionally?"** Hooks depend on call order because React stores their state in a list per component. `use` stores nothing per call: it reads a context value or a promise's status, so order does not matter. Follow-up: why must the promise be stable? Because a new promise each render is never resolved at the moment React re-renders.

**"Why is `useFormStatus` in `react-dom`?"** Forms are a DOM concept; React Native has no `<form>`. The hook depends on React DOM's form integration.

## Practice

1. Build a "like" button with `useOptimistic` whose server call fails one time in three. Verify the heart reverts on failure without rollback code.
2. Write a counter with `useActionState` whose action waits 300 ms and returns `prev + 1`. Click five times quickly. What is the final value, and how long does it take? Explain using queuing.
3. Write a `SubmitButton` with `useFormStatus`, then move the hook into the form component and observe that `pending` never changes. Explain why.
4. Create a promise in a parent with `useState(() => fetchUser())`, pass it to a child that calls `use`, and wrap the child in Suspense. Then move the fetch into the child's render and describe what happens.

```quiz
Q: Inside `startTransition(async () => { await save(); setDone(true); })`, what happens to `setDone(true)` in React 19?
- [ ] It is ignored because the transition has ended
- [x] It runs as an urgent update, because React cannot tell code after `await` belongs to the transition
- [ ] It is part of the transition automatically, because the callback is async
- [ ] It throws an error
> React marks transition updates with a flag set while the callback runs synchronously. Code after `await` runs later, after the flag is cleared, and JavaScript has no async context to carry it. The update still applies, but urgently; wrap it in another `startTransition` to keep it in the transition.
```

```quiz
Q: An action calls `addOptimistic(item)` and then the server request fails, so the real list never changes. What does the user see when the action ends?
- [ ] The optimistic item stays until the page reloads
- [ ] React throws because the optimistic update was not confirmed
- [x] The optimistic item disappears, because optimistic values last only while their transition is pending
- [ ] Nothing changes until you call `addOptimistic` with the old list
> `useOptimistic` returns the real value whenever no action is pending. When the transition ends, the optimistic layer is discarded and React renders the unchanged real list. No manual rollback is needed.
```

```quiz
Q: A component renders `<form action={save}>` and calls `useFormStatus()` in its own body. Why is `pending` always false?
- [ ] `useFormStatus` only works with Server Functions
- [ ] The form needs `method="post"`
- [x] `useFormStatus` reads the nearest ancestor form, and this form is a child of the component, not an ancestor
- [ ] `useFormStatus` must be imported from `react`, not `react-dom`
> The hook works like a context consumer: only components rendered inside the `<form>` can read its status. Move the hook into a child such as a submit button. It is a `react-dom` export and works with client actions too.
```

```quiz
Q: Why does `use(fetch(url).then(r => r.json()))` written directly in a client component never finish loading?
- [ ] `use` cannot read promises in client components
- [x] Each render creates a new promise, so after suspending, the retry render suspends on another new promise
- [ ] `fetch` is not allowed during render
- [ ] Suspense boundaries cannot wrap components that call `use`
> `use` does not cache. When the component suspends and React retries, the component calls `fetch` again and gets a fresh pending promise. Create the promise once, outside render or in a cache, and pass it in.
```

## Quick revision {#quick-revision}

- **Action**: function run in a transition; may be async (React 19); `isPending` true until it settles.
- After `await`, wrap `setState` in `startTransition` again (no async context in JS yet).
- Thrown errors in actions → nearest Error Boundary. Expected errors → return them as state.
- `useActionState(fn, init, permalink?)` → `[state, action, isPending]`; `fn(prev, payload)`; calls are **queued** sequentially; formerly `useFormState` in `react-dom`.
- Calling the `useActionState` action outside a form: wrap in `startTransition`.
- `useOptimistic(value, (cur, arg) => next)` → `[optimistic, addOptimistic]`; call `addOptimistic` inside an action; optimistic layer dropped when the transition ends; `updateFn` must be pure.
- `use(promise | context)`: callable in conditions/loops, only during render, not in `try`/`catch`; promises must be stable (from server, cache, or created outside render); pending → Suspense, rejected → Error Boundary.
- `useFormStatus()` from `react-dom` → `{ pending, data, method, action }` of the **ancestor** form only.
- Function-action forms reset uncontrolled fields after the action, even when it returned an error.

## Key takeaways {#key-takeaways}

- Actions make the transition the single record of "work in progress", so React can manage pending state, optimistic values and errors for you.
- `useActionState` holds the latest result of an action and serialises calls like a reducer.
- `useOptimistic` needs no rollback code: optimistic values simply stop existing when their action ends.
- `use` reads promises and context during render and can be called conditionally, but the promise must be created somewhere stable.
- `useFormStatus` lets any descendant of a form read its status, which makes reusable submit buttons trivial.
- The one sharp edge to remember: state updates after `await` inside an action need their own `startTransition`.
