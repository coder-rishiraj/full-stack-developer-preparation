---
summary: Submitting a form is a small state machine — check the input, send it, wait, then show success or a useful error — and most form bugs come from skipping a state. You will learn how React handles the submit event and React 19 form actions, how to validate at the right moments, and how to model pending, error and success states so users always know what is happening.
difficulty: intermediate
minutes: 55
objectives:
  - Implement form submission with `onSubmit` and with React 19's `action`, `useActionState` and `useFormStatus`
  - Explain the difference between client-side and server-side validation and why both are needed
  - Choose when to validate (submit, blur, change) and show errors accessibly
  - Model a submission as idle, pending, error and success states and prevent double submits
  - Debug race conditions and lost input in asynchronous submissions
---

## Introduction

The moment a user presses "Submit" is where a form stops being a local UI and starts talking to the rest of the system. Several things now have to happen in order: the input must be checked, the data must be sent over a network that may be slow or fail, the user must see that something is happening, and at the end they must see either a confirmation or an error they can act on. Meanwhile they may click the button again, edit a field, or navigate away.

Each of those is a place where a form can fail its user. A button that does nothing visible for two seconds gets clicked twice and creates two orders. An error message that says "Something went wrong" leaves the user stuck. A failed submission that clears everything they typed makes them start again. None of these are exotic; they are the default outcome unless the code models each step on purpose.

This lesson treats submission as what it is: a short **state machine**. It covers how React receives the submit (the classic `onSubmit` handler and React 19's form actions), how to validate input ([[b4-form-validation]]), and how to represent the pending, error and success states ([[b4-form-async-states]]).

## Before you start

- **Controlled and uncontrolled forms** — reading values from state or from `FormData`. See [[b4-forms]].
- **Form controls** — how each control reports its value. See [[b4-form-controls]].
- **Promises and `async`/`await`** — submission is asynchronous. If `await` is unfamiliar, review it in the JavaScript track first.
- **Transitions** — React 19 actions run inside a transition; [[b4-transitions]] explains what that means for rendering.

## The intuition

Think of posting a parcel at a counter. The clerk first checks the address is complete (validation). If it is not, they hand it straight back and point at the missing line — they do not send it and wait for it to bounce. If it is complete, they take it and give you a receipt number, and you wait (pending). Later you either get a delivery confirmation (success) or a notice that explains what went wrong and what to do (error). At no point should you be unsure whether the parcel was accepted, and handing over the same parcel twice should not send two.

Each sentence there maps to a piece of form code. The rest of the lesson builds them one at a time.

## The submit event in React

A form submits when the user clicks a submit button (a `<button>` inside the form defaults to `type="submit"`) or presses Enter in a text field. The browser fires a `submit` event on the `<form>`, and its default action is to navigate to the form's `action` URL. In a single-page app you nearly always stop that navigation and send the data yourself:

```jsx title="ClassicSubmit.jsx"
function fakeSave(data) {
  return new Promise((resolve) => setTimeout(() => resolve({ id: 42, ...data }), 800));
}

function ClassicSubmit() {
  const [result, setResult] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault(); // no page navigation
    const data = Object.fromEntries(new FormData(event.currentTarget));
    const saved = await fakeSave(data);
    setResult(saved);
  }

  return (
    <form onSubmit={handleSubmit}>
      <input name="title" placeholder="Title" required />
      <button>Save</button>
      {result && <p>Saved as #{result.id}</p>}
    </form>
  );
}

function App() {
  return <ClassicSubmit />;
}
```

Attach the handler to the form's `onSubmit`, not to the button's `onClick`. `onSubmit` catches both the click and the Enter key, and it only fires after the browser's native constraint validation (`required` above) has passed. Call `preventDefault()` **before** the first `await`, because once the handler has awaited, the event has already finished and the browser has already started navigating.

This version works, but it has none of the states from the introduction: no pending indicator, no error handling, and nothing stops a second click. We will add them shortly.

### React 19: form actions

React 19 lets you pass a **function** to the `<form>`'s `action` prop (and to a button's `formAction`). When the form submits, React prevents the navigation, builds the `FormData`, and calls your function with it inside a **transition** — React's mechanism for tracking asynchronous work. When the function's promise settles successfully, React resets the form's uncontrolled fields. Two hooks build on this:

- **`useActionState(action, initialState)`** returns `[state, formAction, isPending]`. Your action is called as `action(previousState, formData)` and whatever it returns becomes the new `state`. `isPending` is `true` while it runs.
- **`useFormStatus()`**, imported from `react-dom`, returns `{ pending, data, method, action }` for the **parent** `<form>` of the component calling it. It must be called in a component rendered inside the form, not in the component that renders the form.

```jsx title="ActionSubmit.jsx"
import { useActionState } from 'react';
import { useFormStatus } from 'react-dom';

function wait(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

async function subscribe(previousState, formData) {
  await wait(800); // stands in for a fetch to the server
  const email = String(formData.get('email') ?? '').trim();
  if (email.endsWith('@example.com')) {
    return { ok: false, message: 'That address is already subscribed.', email };
  }
  return { ok: true, message: `Subscribed ${email}.`, email: '' };
}

function SubmitButton() {
  const { pending } = useFormStatus(); // reads the enclosing <form>
  return <button disabled={pending}>{pending ? 'Subscribing…' : 'Subscribe'}</button>;
}

function Newsletter() {
  const [state, formAction, isPending] = useActionState(subscribe, {
    ok: null,
    message: '',
    email: '',
  });

  return (
    <form action={formAction}>
      <label>
        Email <input name="email" type="email" required defaultValue={state.email} />
      </label>
      <SubmitButton />
      <p role="status">{isPending ? '' : state.message}</p>
    </form>
  );
}

function App() {
  return <Newsletter />;
}
```

Trace a failing submission with `ada@example.com`:

1. The user submits. Native validation passes (it is a valid email shape).
2. React calls `subscribe(initialState, formData)`. `isPending` becomes `true`, so the button shows "Subscribing…" and is disabled.
3. After 800 ms the action returns `{ ok: false, … , email: 'ada@example.com' }`. That becomes `state`, `isPending` returns to `false`, and the message renders.
4. React resets the form. Because `defaultValue` is now the returned email, the reset restores what the user typed instead of clearing it.

That last step solves a real React 19 annoyance: automatic reset happens after **every** completed action, including ones that report a validation error. Returning the submitted values in the state and feeding them back as `defaultValue` keeps the user's input. On success the action returns `email: ''`, so the field clears.

Which approach to use? `onSubmit` with your own state is explicit and works in any React version. Actions remove the boilerplate of pending flags and `preventDefault`, compose with server functions in frameworks that support them ([[b4-server-actions]]), and in those frameworks can work before JavaScript has loaded. Both are correct; the rest of the lesson applies to either.

## Form Validation Concepts {#b4-form-validation}

**Form validation** is checking that the user's input meets your rules — present, the right shape, within limits, consistent with other fields — and telling the user precisely what to fix when it does not. It exists for two different reasons, and confusing them is the root of most validation mistakes: validation on the client is for **user experience**, validation on the server is for **correctness and security**.

### Client-side versus server-side

Client-side validation runs in the browser, before anything is sent. It gives instant feedback and saves a round-trip. But it is advisory: anyone can disable JavaScript, edit the page in developer tools or send a request with `curl`, so the server can never trust that it ran.

Server-side validation runs where the data is used. It is the only check that actually protects your database and business rules. Some rules can **only** run there: "this email is already registered", "this coupon has expired", "you do not have permission".

So the rule is: **validate on the server always; validate on the client as well where it helps the user.** A form must also be ready to display errors that come back from the server, which is why the action example above returned a message.

### Three layers on the client

**Native constraint validation.** HTML attributes — `required`, `type="email"`, `minLength`, `maxLength`, `min`, `max`, `pattern`, `step` — are checked by the browser before the `submit` event fires. They cost nothing and work without JavaScript. Their weaknesses are styling (the browser's error bubbles look different everywhere) and limited rules (they cannot compare two fields). You can keep the rules but take over the display by putting `noValidate` on the form and reading `input.validity` and `input.validationMessage` yourself, or add your own rule to the native system with `input.setCustomValidity('message')`. The browser side of this is covered in [[b3-constraint-validation]].

**Your own validation function.** For cross-field rules and consistent messages, write a pure function from values to errors. Keeping it pure — no state, no DOM — means you can run it anywhere and test it in isolation:

```js title="validate.mjs"
function validate(values) {
  const errors = {};
  if (!values.email.trim()) {
    errors.email = 'Email is required';
  } else if (!/^[^\s@]+@[^\s@]+$/.test(values.email)) {
    errors.email = 'Enter an email like name@example.com';
  }
  if (values.password.length < 8) {
    errors.password = 'Use at least 8 characters';
  }
  if (values.confirm !== values.password) {
    errors.confirm = 'Passwords do not match';
  }
  return errors;
}

console.log(validate({ email: '', password: 'abc', confirm: 'abc' }));
console.log(validate({ email: 'ada@', password: 'longenough', confirm: 'longenougH' }));
console.log(validate({ email: 'ada@example.com', password: 'longenough', confirm: 'longenough' }));
```

```output
{ email: 'Email is required', password: 'Use at least 8 characters' }
{
  email: 'Enter an email like name@example.com',
  confirm: 'Passwords do not match'
}
{}
```

The shape of the result — an object keyed by field name, empty when valid — is the convention almost every form library uses, and "valid" is simply `Object.keys(errors).length === 0`. Messages say how to fix the problem, not only that there is one. The email regular expression is deliberately loose: real email validation is done by sending an email, and strict patterns reject valid addresses.

**A schema.** Libraries such as Zod describe the rules declaratively, and the same schema can run on the client and on the server, so the two cannot drift apart. [[b4-form-libraries]] shows one.

### When to show errors

Running validation is cheap; deciding **when to show** its result is the user-experience question. Showing "Email is invalid" after the user has typed one letter is hostile. Showing nothing until submit makes long forms frustrating. The pattern that works well for most forms:

| Moment | What to do | Why |
|---|---|---|
| While typing a field for the first time | Show nothing | The user has not finished |
| When the field loses focus (blur) | Show that field's errors | The user has said "done with this one" |
| After an error is shown | Re-validate on every change | So the error disappears the moment it is fixed |
| On submit | Validate everything, show all errors, focus the first invalid field | Catches fields the user never visited |

Doing this needs one extra piece of state: which fields have been **touched** (blurred at least once). A field's error is shown when `touched[name] || submitted`. Here is the pattern in a controlled form:

```jsx title="ValidatedForm.jsx"
function validate(v) {
  const e = {};
  if (!v.email.includes('@')) e.email = 'Enter an email like name@example.com';
  if (v.password.length < 8) e.password = 'Use at least 8 characters';
  return e;
}

function Field({ label, name, type = 'text', values, errors, show, onChange, onBlur }) {
  const errorId = `${name}-error`;
  const invalid = show && Boolean(errors[name]);
  return (
    <div>
      <label htmlFor={name}>{label}</label>
      <input
        id={name}
        name={name}
        type={type}
        value={values[name]}
        onChange={onChange}
        onBlur={onBlur}
        aria-invalid={invalid}
        aria-describedby={invalid ? errorId : undefined}
      />
      {invalid && <p id={errorId} style={{ color: 'crimson' }}>{errors[name]}</p>}
    </div>
  );
}

function ValidatedForm() {
  const [values, setValues] = useState({ email: '', password: '' });
  const [touched, setTouched] = useState({});
  const [submitted, setSubmitted] = useState(false);
  const errors = validate(values); // derived on every render, never stored

  const onChange = (e) => setValues((v) => ({ ...v, [e.target.name]: e.target.value }));
  const onBlur = (e) => setTouched((t) => ({ ...t, [e.target.name]: true }));

  function handleSubmit(e) {
    e.preventDefault();
    setSubmitted(true);
    const firstInvalid = Object.keys(errors)[0];
    if (firstInvalid) {
      e.currentTarget.elements[firstInvalid].focus();
      return;
    }
    console.log('valid, sending', values);
  }

  const shared = { values, errors, onChange, onBlur };
  return (
    <form onSubmit={handleSubmit} noValidate>
      <Field label="Email" name="email" type="email" {...shared}
        show={touched.email || submitted} />
      <Field label="Password" name="password" type="password" {...shared}
        show={touched.password || submitted} />
      <button>Create account</button>
    </form>
  );
}

function App() {
  return <ValidatedForm />;
}
```

Two design decisions are worth noticing. First, `errors` is **derived** from `values` during render rather than kept in its own state; storing it separately would mean remembering to update it on every change, and any place you forgot would show stale errors. Second, the error is connected to its input for assistive technology: `aria-invalid` marks the field as invalid and `aria-describedby` points to the message, so a screen reader announces "Enter an email like…" when the field is focused. Moving focus to the first invalid field on submit tells keyboard and screen-reader users where to go. [[b4-accessible-forms]] covers this in more depth.

### Asynchronous validation

Some rules need the server while the user is still filling in the form — "is this username taken?". Debounce the request (wait until the user pauses typing for about 300–500 ms), cancel or ignore stale responses so an old answer cannot overwrite a newer one, and still re-check on submit, because the username can be taken between the check and the submit.

## Pending / Error / Success States {#b4-form-async-states}

A form submission has a small, fixed set of **asynchronous states**: **idle** (nothing sent yet, or ready to send again), **pending** (a request is in flight), **success** (the server accepted it) and **error** (validation failed on the server, or the request failed). Representing these explicitly, and making the UI depend on them, is what turns a form that "usually works" into one that always tells the user what is happening.

```mermaid title="Submission states"
stateDiagram-v2
    [*] --> idle
    idle --> pending: submit (client checks pass)
    pending --> success: server accepts
    pending --> error: rejected or network failure
    error --> pending: resubmit
    error --> idle: user edits
    success --> idle: reset or new entry
```

### One status, not several booleans

A tempting first version uses separate flags: `isLoading`, `isError`, `isSuccess`. Three booleans have eight combinations, and only four of them mean anything; code that forgets to clear one flag produces impossible screens such as a spinner and an error at the same time. A single `status` string with four allowed values cannot represent those impossible combinations:

```jsx title="ContactForm.jsx"
function sendMessage(data) {
  return new Promise((resolve, reject) =>
    setTimeout(() => {
      // Roughly one in three sends fails, so you can see the error state.
      if (Math.random() < 0.33) reject(new Error('Network error — please try again.'));
      else resolve({ ticket: Math.floor(Math.random() * 9000) + 1000 });
    }, 1000),
  );
}

function ContactForm() {
  const [status, setStatus] = useState('idle'); // 'idle' | 'pending' | 'success' | 'error'
  const [error, setError] = useState(null);
  const [ticket, setTicket] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    if (status === 'pending') return; // guard against a second submit
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));

    setStatus('pending');
    setError(null);
    try {
      const result = await sendMessage(data);
      setTicket(result.ticket);
      setStatus('success');
      form.reset(); // clear only after the server accepted it
    } catch (err) {
      setError(err.message); // keep the user's text so they can retry
      setStatus('error');
    }
  }

  if (status === 'success') {
    return (
      <div role="status">
        <p>Thanks — your ticket number is {ticket}.</p>
        <button onClick={() => setStatus('idle')}>Send another</button>
      </div>
    );
  }

  return (
    <form onSubmit={handleSubmit} aria-busy={status === 'pending'}>
      <fieldset disabled={status === 'pending'}>
        <textarea name="message" required placeholder="Your message" />
        <button>{status === 'pending' ? 'Sending…' : 'Send'}</button>
      </fieldset>
      {status === 'error' && <p role="alert">{error}</p>}
    </form>
  );
}

function App() {
  return <ContactForm />;
}
```

Walk through what each state does for the user:

- **Pending.** The button text changes and the whole `<fieldset disabled>` locks, which disables every control inside at once. This prevents double submission and stops edits that would not be included in the in-flight request. Note that disabled controls are excluded from `FormData`, which is why the data is read **before** `setStatus('pending')` re-renders the form. The early `return` is a second guard for the instant before that re-render.
- **Error.** The message appears in an element with `role="alert"`, which screen readers announce immediately. The user's text is **kept**, because the form was not reset; they can press Send again.
- **Success.** The form is replaced with a confirmation and a way to start again; `role="status"` announces it politely. The form is reset only on success.

With React 19 actions the same states come from the framework: `isPending` from `useActionState` (or `pending` from `useFormStatus`) is the pending state, and the value your action returns carries success or error. If an action **throws**, React shows the nearest error boundary instead of your form, so for expected failures (validation, "already exists") return an error value; reserve throwing for truly unexpected failures.

### Pending UI that does not flicker

If a request usually takes 50 ms, flashing "Sending…" for one frame looks like a glitch. Common refinements are to disable the button immediately (which is invisible if fast) but only show a spinner after a short delay of about 200–300 ms, and once a spinner is shown, to keep it for a minimum time so it does not blink. For actions where success is very likely — liking a post, renaming an item — you can skip visible pending UI and show the result straight away, rolling back if the server rejects it. That is **optimistic UI**, covered in [[b4-use-optimistic]] and [[b4-optimistic-updates]].

### Race conditions and stale responses

If submissions can overlap — a search form submitted twice quickly, or a form the user can change while saving — responses may arrive out of order, and the older one can overwrite the newer result. Guard against it by cancelling the old request with an `AbortController` and passing its `signal` to `fetch`, or by tagging each request with an increasing number and ignoring any response that is not the latest. Also consider what happens if the component unmounts while pending: setting state afterwards is harmless in React 18 and later, but any follow-up such as navigation should only happen if the user is still there.

### What a good error contains

A server error needs to reach the right place. Field-level errors ("email already registered") belong next to that field, using the same `errors` object and display as client validation, so the server's response can simply be merged in. Form-level errors ("payment declined", "you are offline") belong near the submit button. Messages should say what to do next — "Check your connection and try again" — and the form should keep everything the user entered.

## Common mistakes

> [!MISTAKE] Validating only on the client
> Client checks can be bypassed with a single `curl` command. Every rule that protects data must also run on the server; client validation is a convenience layer on top.

- **Handling `onClick` on the submit button instead of `onSubmit` on the form.** Enter-key submission and native validation are skipped or behave inconsistently.
- **Calling `preventDefault()` after an `await`.** The browser has already acted on the event; call it first.
- **No pending state.** Users click again and create duplicates. Disable the controls and guard in the handler; the server should also be idempotent for important operations.
- **Clearing the form on error.** Reset only after success. With React 19 actions, return the submitted values and use them as `defaultValue`.
- **Storing errors in state and forgetting to update them.** Derive errors from values when you can.
- **Showing every error before the user has typed.** Use touched-or-submitted to decide visibility.
- **Throwing from an action for an expected error.** It replaces the form with an error boundary; return the error instead.

## Interview perspective

**"Walk me through what should happen when a user submits a form."** Structure the answer as the state machine: prevent default, validate on the client, enter pending (disable, show progress), send, then success (confirm, reset) or error (show field and form errors, keep input). Mention server validation and double-submit protection unprompted.

**"Why isn't client-side validation enough?"** Because the server receives raw HTTP requests and cannot know whether your JavaScript ran. Client validation improves experience; server validation enforces correctness.

**Follow-up: "What do `useActionState` and `useFormStatus` give you?"** The action's latest returned state plus a pending flag, and the pending status of the parent form for child components such as a submit button — removing hand-written loading state and prop drilling. Note the automatic reset of uncontrolled fields after the action finishes.

```quiz
Q: A form uses `const [isLoading, setIsLoading]`, `const [isError, setIsError]` and `const [isSuccess, setIsSuccess]`. Users occasionally see a spinner and an error message together. What is the best structural fix?
- [ ] Wrap the three setters in `flushSync`
- [ ] Add a `useEffect` that clears `isError` whenever `isLoading` becomes true
- [x] Replace the three booleans with one `status` value that can only be idle, pending, success or error
- [ ] Use `useRef` for the flags so they do not cause re-renders
> Three independent booleans allow eight combinations, most of them meaningless, and every code path must remember to clear the others. A single status value makes impossible combinations unrepresentable. An effect would only patch one symptom after an extra render.
```

```quiz
Q: In React 19, a form uses `<form action={formAction}>` from `useActionState`. The action returns a "username taken" error, and the username field (uncontrolled, with no `defaultValue`) is now empty. Why?
- [x] React resets uncontrolled fields after the action completes, whether it returned success or an error
- [ ] The action threw, so React remounted the form
- [ ] `useActionState` always clears `FormData` before calling the action
- [ ] Uncontrolled inputs lose their value on every re-render
> Automatic reset happens when the action's transition finishes. Return the submitted value in the action's state and pass it to `defaultValue`, so the reset restores it. Uncontrolled inputs do not lose their value on ordinary re-renders.
```

## Practice

1. Add touched/submitted error display, `aria-invalid` and focus-on-first-error to a three-field sign-up form.
2. Convert the `ContactForm` example to `useActionState`, with a separate `SubmitButton` using `useFormStatus`, and keep the user's message on error.
3. Add a "username available?" check that debounces by 400 ms and ignores out-of-order responses. Test it by making the fake server respond in random order.
4. Show a spinner only if pending lasts longer than 250 ms; once shown, keep it for at least 500 ms.

## Quick revision {#quick-revision}

- Submit fires on button click or Enter; handle `onSubmit` on the `<form>`; `preventDefault()` before any `await`.
- React 19: `<form action={fn}>` calls `fn(formData)` in a transition, prevents navigation, resets uncontrolled fields when done.
- `useActionState(action, initial)` → `[state, formAction, isPending]`; action receives `(prevState, formData)`.
- `useFormStatus()` (from `react-dom`) → `{ pending, data, method, action }` of the parent form; call it in a child component.
- Validate on the server always, on the client for experience. Native attributes, a pure `validate(values) → errors` function, or a shared schema.
- Show errors on blur, re-validate on change after that, validate all on submit; focus the first invalid field; `aria-invalid` + `aria-describedby`.
- Derive errors from values; do not store them separately.
- Submission states: idle, pending, success, error — one `status` value, not several booleans.
- Pending: disable controls (`<fieldset disabled>`), guard against double submit; disabled fields are not in `FormData`.
- Error: keep input, `role="alert"`, field errors next to fields; return expected errors from actions rather than throwing.
- Overlapping requests: abort or ignore stale responses.

## Key takeaways {#key-takeaways}

- A submission is a state machine; design every state — pending, error and success — instead of only the happy path.
- Client validation is for the user, server validation is for the data; you need both, and the form must display errors from either.
- When errors appear matters as much as what they say: wait for blur, clear them as soon as they are fixed, and catch everything on submit.
- React 19 actions, `useActionState` and `useFormStatus` remove much of the pending-state plumbing, but you still choose how to keep input and report errors.
- Never lose what the user typed because something failed.
