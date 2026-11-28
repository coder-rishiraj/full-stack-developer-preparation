---
summary: React DOM 19 lets you pass a function to a form's action prop or a button's formAction prop, so React handles submission, pending state and reset for you. You will learn how function-based form actions work, how they differ from onSubmit, how one form can have several actions, and how to layer optimistic UI on top.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what happens, step by step, when a form with a function action is submitted
  - Compare function form actions with onSubmit handlers and choose between them
  - Use formAction to give one form several submit buttons with different behaviour
  - Build optimistic UI for a form and decide when optimism is appropriate
  - Debug form reset, controlled-field and progressive-enhancement issues
---

## Introduction

HTML forms have always had an `action` attribute: a URL the browser sends the form's fields to when the user submits. Single-page React apps rarely used it, because a native submission navigates away and reloads the page. Instead, React developers wrote an `onSubmit` handler, called `event.preventDefault()` to stop the navigation, read field values from state or from `new FormData(event.currentTarget)`, sent a `fetch`, and managed pending and error state by hand.

React DOM 19 extends the `action` attribute: **you can pass a function instead of a URL**. React intercepts the submission, prevents the navigation, builds a `FormData` object, and calls your function with it inside a transition. The same applies to the `formAction` prop on `<button>` and `<input type="submit">`. Because the call happens inside a transition, everything from [[b4-actions]] — `isPending`, `useActionState`, `useOptimistic`, `useFormStatus` — works with no extra wiring.

This lesson covers:

- [[b4-form-action-prop|The form action prop]] — the main mechanism.
- [[b4-formaction-prop|The formAction prop]] — per-button actions.
- [[b4-optimistic-ui|Optimistic UI]] — showing the expected result of a form submission at once.

## Before you start

- **Form basics in React** — [[b4-forms]], [[b4-controlled-forms]] and [[b4-uncontrolled-forms]]. Function actions work best with uncontrolled fields that have a `name`.
- **Classic submission handling** — [[b4-form-submission]], so you can compare.
- **Actions and their hooks** — [[b4-actions]], especially [[b4-use-action-state]] and [[b4-use-form-status]].
- **`FormData`** — the browser object that holds a form's named fields; `formData.get('email')` returns the value of the field named `email`.

## The intuition

A native HTML form is like a paper form you post to an address: fill it in, drop it in the box, and someone else's office handles it — and you have to walk to that office to see the result (a page navigation). A React 19 function action is like handing the same paper form to a clerk at your desk: the form looks identical and is filled in the same way, but the clerk (your function) processes it right there, and you stay where you are. The form structure, `name` attributes and submit buttons do not change; only who receives the submission does.

## The form action prop {#b4-form-action-prop}

The **form action prop** is React DOM 19's support for `<form action={fn}>`, where `fn` is a function, sync or async, that receives the submitted `FormData`.

```jsx title="Newsletter.jsx"
function Newsletter() {
  const [subscribed, setSubscribed] = useState(null);

  async function subscribe(formData) {
    const email = formData.get('email');
    await new Promise((r) => setTimeout(r, 500)); // stands in for fetch()
    startTransition(() => setSubscribed(email));
  }

  return (
    <form action={subscribe}>
      <input name="email" type="email" required />
      <button type="submit">Subscribe</button>
      {subscribed && <p>Subscribed {subscribed}</p>}
    </form>
  );
}
```

There is no `onSubmit`, no `preventDefault`, and no state for the input's value.

### What happens on submit

When the user presses Enter or clicks the submit button:

1. The browser runs its normal pre-submission steps, including **constraint validation**. Because the input has `type="email"` and `required`, an empty or malformed value shows the browser's validation bubble and the action is never called.
2. The browser fires a `submit` event. React handles it, calls `preventDefault()` so the page does not navigate, and reads the form's fields into a `FormData` object. Only fields with a `name` are included, which is the most common reason a value is "missing".
3. React starts a transition and calls `subscribe(formData)`. The form's status (`useFormStatus`) is now pending.
4. When the function returns, or its promise settles, the transition ends.
5. If the action completed without throwing, React **resets the form**: uncontrolled fields go back to their `defaultValue`. React does this by calling the form's native `reset()` after the transition commits.

If the action throws, the error is re-thrown to the nearest Error Boundary, as for any Action.

### The automatic reset

Step 5 is deliberate: after a successful "add comment" submission you usually want an empty box. But it applies to uncontrolled fields in *every* function-action form, including when an action wrapped by `useActionState` returns an error object rather than throwing. In a React 19.2 trace, a field containing `typed` was empty after an action that returned an error string. If a failed submission should keep the user's input, you have three options:

- return the submitted values from the action and render them as `defaultValue` (give the form a `key` that changes with the result, so the new defaults apply);
- make the important fields [[b4-controlled-forms|controlled]] — React does not reset controlled values, because their value comes from state;
- validate on the client before submitting, so bad input rarely reaches the action.

React DOM also exports `requestFormReset(formElement)`, which asks React to reset a form after the current transition; it is useful with custom submission flows.

### Function actions versus onSubmit

| | `onSubmit` handler | `<form action={fn}>` |
|---|---|---|
| Prevent navigation | You call `preventDefault()` | React does it |
| Read values | State, refs, or `new FormData(e.currentTarget)` | `FormData` argument |
| Pending state | Your own state | Transition: `useFormStatus`, `useActionState` |
| Reset after success | Manual | Automatic for uncontrolled fields |
| Works before JS loads (SSR) | No | Yes, with Server Functions |
| Access to the event | Yes | No |

`onSubmit` is still the right tool when you need the event itself, when a form library owns submission, or when you need synchronous control before anything else happens. You can use both on one form: `onSubmit` runs first and can call `preventDefault()` to stop the action, which is a simple way to run client-side validation.

### Progressive enhancement

In a server-rendered app, the HTML for a form exists before the JavaScript bundle has downloaded and hydrated. If the action is a client function, a submission in that window has nowhere to go. If the action is a **Server Function** (marked `'use server'` in frameworks such as Next.js), React renders the form with a real `action` URL and the necessary hidden fields, so a submission before hydration posts to the server and works with a full page load. After hydration, the same form submits without a reload. This is **progressive enhancement**: the form works at every stage of loading. `useActionState`'s `permalink` argument tells React which page to show after such a pre-hydration submission. See [[b4-server-actions]].

### Passing extra arguments

The action receives only `FormData`. To include data that is not a field, such as an item id, either add a hidden input (`<input type="hidden" name="id" value={item.id} />`) or bind the argument: `action={deleteItem.bind(null, item.id)}`, which calls `deleteItem(item.id, formData)`. With Server Functions, bound arguments are serialised and sent to the server, and are visible to the client, so never bind secrets.

## The formAction prop {#b4-formaction-prop}

The **formAction prop** sets the action for a single submit control: `<button formAction={fn}>` or `<input type="submit" formAction={fn}>`. When the form is submitted by clicking that control, React calls `fn` instead of the form's `action`. It mirrors the native HTML `formaction` attribute, which overrides the form's URL for one button.

The classic use is one form with several outcomes:

```jsx title="DraftEditor.jsx"
function DraftEditor() {
  const [log, setLog] = useState([]);

  function publish(formData) {
    setLog((l) => [...l, `published: ${formData.get('title')}`]);
  }
  function saveDraft(formData) {
    setLog((l) => [...l, `draft saved: ${formData.get('title')}`]);
  }

  return (
    <form action={publish}>
      <input name="title" defaultValue="Hello" />
      <button type="submit">Publish</button>
      <button type="submit" formAction={saveDraft}>Save draft</button>
      <ul>{log.map((line, i) => <li key={i}>{line}</li>)}</ul>
    </form>
  );
}
```

Clicking **Publish** logs `published: Hello`; clicking **Save draft** logs `draft saved: Hello`. Pressing Enter in the text field uses the form's *default button* — the first submit button in tree order — so it publishes. Both actions receive the same `FormData`, and the form resets after either one, so the title returns to `Hello`.

### Details worth knowing

- `formAction` works on a button inside a form or on one associated through the `form` attribute.
- A submit button's own `name` and `value` are included in `FormData`, as in native forms. `<button name="intent" value="archive">` (with no `formAction`) lets a single form action branch on `formData.get('intent')` — an alternative to separate functions when the actions share most logic. Do not give a `name` to a button whose `formAction` is a function: React uses that slot to encode which action to run, warns, and overrides your `name` (checked with React 19.2).
- `useFormStatus` in a child of the form reports pending for whichever action is running; its `action` field tells you which one.
- A `formAction` function on a button outside any form has nothing to submit and does nothing.

### Separate functions or an intent field?

Separate `formAction` functions keep each action small and are clearer when the actions do unrelated things (delete versus save). An `intent` field is better when the actions share validation and differ in one flag (save as draft versus publish). Both are valid; choose the one that keeps the code smaller.

## Optimistic UI {#b4-optimistic-ui}

**Optimistic UI** is the technique of updating the interface to show the expected result of a user's action *before* the server confirms it, and correcting the interface if the server disagrees. It trades a small risk of showing something briefly wrong for a large gain in perceived speed: a round trip of 300 ms is very noticeable on a button that should feel instant.

React 19 provides the primitive, [[b4-use-optimistic|useOptimistic]]; this section is about using it well with forms.

### A comment form

```jsx title="Comments.jsx"
let nextId = 1;

async function postComment(text) {
  await new Promise((r) => setTimeout(r, 800));
  if (text.includes('spam')) throw new Error('Rejected');
  return { id: nextId++, text };
}

function Comments() {
  const [comments, setComments] = useState([]);
  const [error, setError] = useState(null);
  const [optimistic, addOptimistic] = useOptimistic(
    comments,
    (current, text) => [...current, { id: `temp-${text}`, text, sending: true }],
  );

  async function submit(formData) {
    const text = formData.get('text');
    setError(null);
    addOptimistic(text);
    try {
      const saved = await postComment(text);
      startTransition(() => setComments((c) => [...c, saved]));
    } catch {
      startTransition(() => setError(`Could not post "${text}"`));
    }
  }

  return (
    <form action={submit}>
      <ul>
        {optimistic.map((c) => (
          <li key={c.id} style={{ opacity: c.sending ? 0.5 : 1 }}>{c.text}</li>
        ))}
      </ul>
      {error && <p role="alert">{error}</p>}
      <input name="text" required />
      <button>Post</button>
    </form>
  );
}
```

Trace a successful post of `nice`. On submit, the form's transition starts, `addOptimistic('nice')` renders a faded `nice` immediately, and the input is cleared only after the action finishes. 800 ms later the real comment is stored; when the transition ends, the optimistic list is discarded and the real list (now containing the saved comment) is shown at full opacity. Now post `spam`: the faded entry appears, the request throws, the `catch` records an error, and when the transition ends the optimistic entry disappears because `comments` never changed. No code removed it.

The `try`/`catch` is a design choice: catching keeps the form on screen with an inline error. Letting the error escape would send it to the nearest Error Boundary, which is appropriate only for unexpected failures.

### Rules for good optimistic UI

**Only be optimistic about likely successes.** Likes, toggles, adding to a list, renaming, reordering: these almost always succeed, and a revert is mildly surprising at worst. Payments, bookings, deletions of important data and anything with legal effect should wait for confirmation; showing "Paid" and then reverting destroys trust.

**Show that it is pending.** A lighter colour, a small clock icon or "Sending…" tells the user the item is not final, so a revert reads as "it did not go through" rather than as a glitch.

**Tell the user when it fails.** A silent revert looks like a bug. Show an error and, ideally, keep the user's input so they can retry; remember that the form resets after the action, so stash the failed text in state if you want to offer "Retry".

**Keep identity stable.** The optimistic item and the confirmed item are different objects. If they have different keys, React unmounts the optimistic `<li>` and mounts a new one, which can lose focus or restart animations. A client-generated id (for example `crypto.randomUUID()`) sent to the server and echoed back lets both versions share a key.

**Let the server have the last word.** When the response arrives, replace the guess with the server's data (which may include a server timestamp, a normalised text, or a different order) instead of keeping the optimistic version.

### Optimistic UI without React 19

Before `useOptimistic`, teams kept a separate `pending` list in state, merged it with the real list when rendering, and removed entries in both success and failure paths. Query libraries offer the same pattern through mutation callbacks (`onMutate` to apply, `onError` to roll back a cache snapshot). Those approaches still work and are better when the optimistic change must be visible across many components that read the same cached data. `useOptimistic` is local to one component tree and its lifetime is tied to one transition.

## How it works internally

```mermaid title="Submitting a form with a function action"
flowchart TD
  A["User clicks submit"] --> B{"Browser validation passes?"}
  B -- No --> C["Show validation message; no action"]
  B -- Yes --> D["submit event; React calls preventDefault"]
  D --> E["Build FormData, include submitter name/value"]
  E --> F{"Submitter has formAction?"}
  F -- Yes --> G["Call button's function"]
  F -- No --> H["Call form's action function"]
  G --> I["Inside a transition: pending true"]
  H --> I
  I --> J{"Action threw?"}
  J -- Yes --> K["Error Boundary"]
  J -- No --> L["Transition ends; optimistic values dropped; form reset"]
```

React's form support lives in React DOM, which is why `useFormStatus` and `requestFormReset` are imported from `react-dom`. When rendering on the server, a function action that is not a Server Function cannot be represented in HTML, so React emits a placeholder `javascript:` action that throws an error instead of sending the data if the form is submitted before hydration; once hydrated, React takes over the submit event.

## In real systems

Framework apps pass Server Functions to forms: a "create post" form calls a function that validates the input with a schema library, writes to the database, and returns errors through `useActionState`. Because the form is progressively enhanced, it works on slow devices before hydration. Client-only apps use function actions as a tidier `onSubmit`, often calling a query library's mutation inside. Form libraries such as React Hook Form still manage complex field-level validation, and many now integrate with actions rather than replace them. See [[b4-form-libraries]].

## Trade-offs and alternatives

Function actions are excellent for forms that submit a handful of fields and show a result. They are less suited to forms that validate every keystroke, have dynamic field arrays with complex dependencies, or must keep every value after an error; those benefit from controlled fields or a form library. The automatic reset is convenient for "post and clear" forms and inconvenient for "fix and resubmit" forms. Optimistic UI makes the app feel fast, but adds a state that can be briefly wrong; use it where that is acceptable.

## Common mistakes

**Fields without `name`.** `FormData` only contains named fields. `formData.get('email')` returns `null` if the input has an `id` but no `name`.

**Calling `preventDefault` in the action.** The action receives `FormData`, not an event. React already prevented navigation.

**Expecting values to survive an error.** The form resets after the action completes, even when your `useActionState` action returned an error. Return the values or use controlled inputs.

**Using `useFormStatus` in the form's own component.** It only sees ancestor forms; put it in a child.

**Being optimistic about irreversible actions.** Show a pending state instead and wait for confirmation.

**Unwrapped state updates after `await`.** They commit urgently and can show the optimistic and real item together. Wrap them in `startTransition`.

**Binding secrets into Server Function arguments.** Bound values are sent to and visible on the client.

## Interview perspective

**"What does `<form action={fn}>` do in React 19?"** React intercepts the submission, prevents navigation, calls `fn` with `FormData` inside a transition, and resets uncontrolled fields after a successful completion. It integrates with `useActionState`, `useFormStatus` and `useOptimistic`, and with Server Functions it works before hydration.

**"How do you give a form two submit buttons with different behaviour?"** `formAction` on each button, or a single form action that reads the clicked button's `name`/`value` (an `intent` field) from `FormData`. Pressing Enter uses the first submit button.

**"When would you not use optimistic UI?"** When failure is common or costly: payments, bookings, destructive actions, anything where a temporary false success misleads the user.

**"Why might a user lose their input after a failed submission?"** Function-action forms reset after the action; returning an error is still a completed action. Fix by returning submitted values or controlling the fields.

## Practice

1. Convert an `onSubmit` login form to `<form action>`. Remove every line that is no longer needed and list them.
2. Build a todo form with **Add** and **Add to top** buttons using `formAction`. Then rewrite it with a single action and an `intent` field. Which version is shorter?
3. Make a form keep the user's text after a validation error returned from `useActionState`, using `defaultValue` and a `key`.
4. Add optimistic UI to a "rename list" form. Decide how you will show failure, and make sure the renamed item keeps its key.

```quiz
Q: A form uses `<form action={save}>` and an input with `id="email"` but no `name`. What does `formData.get('email')` return inside `save`?
- [ ] The input's value, found by id
- [x] `null`, because `FormData` only includes fields that have a `name`
- [ ] An empty string
- [ ] It throws because the field is missing
> `FormData` is built from named form controls, exactly as in native HTML submission. `get` returns `null` for a key that is not present. Add `name="email"`.
```

```quiz
Q: A form has a Publish button and a Save draft button with `formAction={saveDraft}`. The user presses Enter in a text field. Which action runs?
- [ ] `saveDraft`, because it is the more specific action
- [x] The form's `action`, because Enter activates the form's default button, the first submit button in tree order (Publish)
- [ ] Neither; Enter does not submit forms with multiple buttons
- [ ] Both run, one after the other
> Implicit submission uses the default button. Publish comes first and has no `formAction`, so the form's own action runs. Put the button you want as default first.
```

```quiz
Q: Which action is the worst candidate for optimistic UI?
- [ ] Liking a post
- [ ] Adding an item to a shopping list
- [x] Confirming a bank transfer
- [ ] Renaming a folder
> Optimistic UI briefly shows success before it is confirmed. That is harmless for likes or renames, but showing "Transfer sent" and then reverting is misleading and erodes trust. Show a pending state and wait for confirmation.
```

## Quick revision {#quick-revision}

- `<form action={fn}>` (React DOM 19): React prevents navigation, builds `FormData`, calls `fn(formData)` in a transition.
- Browser validation (`required`, `type="email"`) runs first; invalid → no action.
- Only **named** fields are in `FormData`; a submit button's `name`/`value` is included (but never put `name` on a button with a function `formAction`).
- After the action completes without throwing, uncontrolled fields reset (native `reset()`); controlled fields keep state values; `requestFormReset(form)` for manual cases.
- Throwing → Error Boundary; expected errors → return via `useActionState`.
- `onSubmit` runs first and can `preventDefault()` to stop the action.
- Extra args: hidden input or `fn.bind(null, id)`; bound Server Function args are visible to the client.
- `formAction={fn}` on a submit button overrides the form's action; Enter uses the first submit button.
- Server Functions + forms → progressive enhancement (works before hydration); `permalink` in `useActionState`.
- Optimistic UI: likely-success, reversible actions; mark pending; report failures; stable keys; server data wins.

## Key takeaways {#key-takeaways}

- React 19 lets a form's `action` be a function, removing `preventDefault`, manual pending state and manual reset.
- `formAction` gives individual buttons their own action, mirroring HTML's `formaction` attribute.
- Function-action forms reset after any completed action, which is helpful for "post and clear" and needs handling for "fix and resubmit".
- With Server Functions, the same form works before JavaScript loads, which is real progressive enhancement.
- Optimistic UI is a product decision as much as a technical one: use it where a brief, clearly marked guess is harmless.
