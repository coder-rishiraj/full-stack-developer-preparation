---
summary: Beyond a handful of fields, a form needs more state than its values — touched fields, errors, dirtiness, submission status — and where that state lives decides how fast and how maintainable the form is. You will learn the parts of form state, how to structure them with a reducer, how to keep large forms fast, and what form libraries such as React Hook Form actually do for you.
difficulty: advanced
minutes: 50
objectives:
  - Identify the kinds of state a form holds and which of them should be derived rather than stored
  - Design form state with a reducer and explain why it scales better than many `useState` calls
  - Explain why large controlled forms re-render slowly and apply colocation, subscriptions or uncontrolled fields to fix it
  - Compare React Hook Form, Formik and TanStack Form on their state model and re-render behaviour
  - Choose between hand-written state and a form library for a given form, using schema validation where it helps
---

## Introduction

A login form needs two strings. A checkout form needs dozens of fields, some of which appear only when others have certain values; it needs to know which fields the user has visited, which are invalid, whether anything has changed since the page loaded, whether a submission is in flight, and what the server said last time. A multi-step onboarding wizard adds "which step are we on" and "keep the answers from step 1 while on step 3".

Each of those is state, and as forms grow the hard problem stops being "how do I read an input" and becomes **"how do I organise all of this so it stays correct and fast?"** Spread it across twenty `useState` calls and update logic leaks into every handler. Put it all in one object at the top of a large form and every keystroke re-renders every field.

This lesson gives you a vocabulary for form state, a reducer-based design you can write by hand, techniques for keeping large forms fast, and an explanation of what form libraries do differently ([[b4-form-libraries]]), so that choosing one is a decision rather than a habit.

## Before you start

- **Controlled and uncontrolled fields** — see [[b4-forms]].
- **Validation timing and submission states** — touched, submitted, pending. See [[b4-form-submission]].
- **`useReducer`** — a reducer is a function `(state, action) → newState`. See [[b4-usereducer]].
- **Where state should live** — lifting and colocation. See [[b4-state-placement]] and [[b4-state-colocation]].
- **Context** — sharing values with a subtree without props. See [[b4-usecontext]].

## The parts of form state

It helps to name every kind of state a serious form holds. Libraries use almost exactly these names.

| State | Meaning | Stored or derived? |
|---|---|---|
| **values** | The current value of each field | Stored |
| **initial values** | What the form started with (defaults or loaded record) | Stored |
| **touched** | Fields the user has focused and left at least once | Stored |
| **errors** | Messages per field | Derived from values (client rules); stored for server errors |
| **dirty** | Whether a field (or the form) differs from its initial value | Derived: `values[f] !== initial[f]` |
| **valid** | No errors | Derived |
| **submit count / submitted** | Whether the user has tried to submit | Stored |
| **status** | idle, submitting, success, error | Stored |

The most useful column is the last one. Anything that can be calculated from other state should be calculated during render, not stored, because stored copies go stale. Dirtiness is the classic example: if you store `isDirty` and set it to `true` on change, it stays `true` when the user types the original value back. Comparing values with initial values cannot be wrong.

What dirtiness enables is worth knowing: disabling "Save" until something changed, warning before the user leaves with unsaved changes, and sending only changed fields in a `PATCH` request.

## A hand-written form reducer

When several pieces of state change together — submitting clears errors and sets the status; succeeding resets values and touched — a **reducer** keeps each transition in one place. The reducer is plain JavaScript, so it can be run and tested without React:

```js title="formReducer.mjs"
const initial = {
  values: { email: '' },
  touched: {},
  errors: {},
  status: 'idle',
};

function formReducer(state, action) {
  switch (action.type) {
    case 'change':
      return { ...state, values: { ...state.values, [action.name]: action.value } };
    case 'blur':
      return { ...state, touched: { ...state.touched, [action.name]: true } };
    case 'submit':
      return { ...state, status: 'submitting', errors: {} };
    case 'failure':
      return { ...state, status: 'error', errors: action.errors };
    case 'success':
      return { ...initial, status: 'success' };
    default:
      throw new Error(`Unknown action ${action.type}`);
  }
}

let s = initial;
for (const a of [
  { type: 'change', name: 'email', value: 'ada@x' },
  { type: 'blur', name: 'email' },
  { type: 'submit' },
  { type: 'failure', errors: { email: 'Email already registered' } },
]) {
  s = formReducer(s, a);
  console.log(a.type.padEnd(8), s.status.padEnd(10), JSON.stringify(s.errors));
}
const isDirty = s.values.email !== initial.values.email;
console.log('dirty:', isDirty, 'touched:', s.touched);
```

```output
change   idle       {}
blur     idle       {}
submit   submitting {}
failure  error      {"email":"Email already registered"}
dirty: true touched: { email: true }
```

The stored `errors` here are **server** errors, which cannot be derived; client-side rule errors would still be computed from `values` in the component. In a component you call `const [state, dispatch] = useReducer(formReducer, initial)` and handlers become one-liners such as `dispatch({ type: 'change', name, value })`. The benefits over many `useState` calls are that every transition is named, impossible states are easier to rule out (the reducer decides what `submit` does to everything at once), and the logic is unit-testable — as the output above shows. Unknown actions throw, so a typo in a `type` fails loudly instead of silently doing nothing.

Writing this once is a useful exercise; it is also, more or less, the core of Formik.

## Why big forms get slow

Put the reducer at the top of a 50-field form and pass `state.values[name]` to each field. Typing one character dispatches `change`, the top component re-renders, and **every** field component re-renders, because React re-renders all children of a component whose state changed unless they are memoised. Each field render is cheap, so with 50 plain inputs this is usually fine. It becomes a problem when fields are expensive (rich text editors, date pickers, previews), when there are hundreds of fields (spreadsheets of inputs), or on slow devices.

There are four standard fixes, in increasing order of effort:

1. **Colocate.** If only one field and its error message need a piece of state, keep that state in the field component. Only lift what the form as a whole needs. See [[b4-state-colocation]].
2. **Memoise fields.** Wrap field components in `memo` and pass them only their own value and a stable handler (`useCallback`, or `dispatch`, which is always stable). A field then re-renders only when its own props change. The React Compiler can add this memoisation automatically where it is enabled.
3. **Subscribe instead of passing.** Keep form state in a store outside React's render tree (an object with a `subscribe` method, read with `useSyncExternalStore`) and let each field subscribe to its own slice. Typing in one field notifies only that field. This is how TanStack Form and, for watched values, React Hook Form avoid wide re-renders.
4. **Go uncontrolled.** Let the DOM hold values while the user types and read them via refs or `FormData` when needed. There is then nothing to re-render on a keystroke. This is React Hook Form's default.

Options 3 and 4 are exactly what libraries package up, which leads to the next section.

## Form Libraries — Concepts {#b4-form-libraries}

A **form library** is a package that manages form state for you: values, touched fields, errors, dirtiness, validation timing and submission status, plus helpers for field arrays and nested data. You declare fields and rules; the library decides when to validate, what to re-render and what to pass to your submit handler. The three widely used React libraries differ mainly in **where they keep field values** — which is why they perform differently.

### What every library provides

Whatever the API, the same building blocks appear:

- **Field registration** — connecting an input to a named path such as `email` or `address.city`, with nested objects and arrays addressed by dotted paths (`phones.0.number`).
- **Validation rules and timing** — per-field rules or a whole-form schema, with a mode such as on-submit, on-blur, on-change, or "on submit first, then on change".
- **Derived flags** — `isDirty`, `isValid`, `isSubmitting`, `touchedFields`, `errors`.
- **Submission handling** — a wrapper that prevents default, validates, focuses the first error, and calls your function only with valid, typed data.
- **Field arrays** — add, remove and reorder repeated groups ("add another address") with stable keys.
- **Resetting** — back to defaults or to newly loaded data.

### React Hook Form: uncontrolled by default

React Hook Form (version 7) registers native inputs through **refs** and leaves their values in the DOM. `register('email', rules)` returns `{ name, ref, onChange, onBlur }` to spread onto an input; the library reads the DOM value when it validates or submits. Typing does not re-render the form component unless something subscribes to a changing value — with `watch`, `useWatch` or by reading `formState` properties, which are proxied so the component re-renders only for the flags it actually read.

```jsx title="react-hook-form-sketch.jsx"
// Requires the react-hook-form and @hookform/resolvers packages (not provided by this site's runner).
import { useForm } from 'react-hook-form';

function Signup() {
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({ mode: 'onBlur', defaultValues: { email: '' } });

  async function onSubmit(data) {
    await fetch('/api/signup', { method: 'POST', body: JSON.stringify(data) });
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate>
      <input type="email" {...register('email', { required: 'Email is required' })} />
      {errors.email && <p role="alert">{errors.email.message}</p>}
      <button disabled={isSubmitting}>Sign up</button>
    </form>
  );
}
```

This block needs packages that are not installed here, so treat it as a sketch rather than something to run. The pattern to notice: `handleSubmit(onSubmit)` returns the real submit handler, which validates first and calls `onSubmit` only with valid data. For components that do not expose a ref to a native input — a third-party date picker, for instance — React Hook Form provides a `Controller` component that adapts them by passing `value` and `onChange`, i.e. it controls those specific fields.

### Formik: controlled state in React

Formik keeps all values, touched and errors in React state at the form level (essentially the reducer you wrote above) and passes them to fields as props or through context. Its model is easy to understand and debug, but every keystroke re-renders the form, which is the cost described earlier. Formik's development has slowed considerably in recent years, so new projects tend to choose one of the other two.

### TanStack Form: a store with fine-grained subscriptions

TanStack Form keeps state in a framework-independent store and has each field subscribe to its own slice, so a keystroke re-renders only the field that changed and anything that explicitly subscribed. It is controlled (you pass `field.state.value` and call `field.handleChange`) yet avoids wide re-renders, and it is designed around strong TypeScript inference of field paths and values. It also supports React, Vue, Solid and other frameworks from the same core.

| | React Hook Form | Formik | TanStack Form |
|---|---|---|---|
| Where values live while typing | The DOM (uncontrolled) | React state at the form | External store |
| Re-render on keystroke | Only subscribers | Whole form | Only that field and subscribers |
| Custom/non-native inputs | Via `Controller` | Natural | Natural |
| Typical choice today | Most common | Legacy codebases | Growing; strong typing |

### Schema validation

Rather than writing rules per field, you can describe the whole form's data as a **schema** and let a validator check it. Zod is the most widely used schema library in TypeScript projects. The same schema can validate on the client (plugged into a form library through a "resolver" adapter) and on the server, so the two sets of rules cannot drift. It also converts types — the `age` string from a number input becomes a number:

```js title="schema.mjs"
import { z } from 'zod';

const Signup = z
  .object({
    email: z.string().trim().email('Enter a valid email'),
    age: z.coerce.number().int().min(13, 'You must be 13 or older'),
    password: z.string().min(8, 'Use at least 8 characters'),
    confirm: z.string(),
  })
  .refine((v) => v.password === v.confirm, {
    message: 'Passwords do not match',
    path: ['confirm'],
  });

const bad = Signup.safeParse({ email: 'ada@', age: '12', password: 'short', confirm: 'x' });
console.log(bad.success);
console.log(bad.error.flatten().fieldErrors);

const good = Signup.safeParse({
  email: ' ada@example.com ', age: '36', password: 'longenough', confirm: 'longenough',
});
console.log(good.success, good.data);
```

```output
false
{
  email: [ 'Enter a valid email' ],
  age: [ 'You must be 13 or older' ],
  password: [ 'Use at least 8 characters' ],
  confirm: [ 'Passwords do not match' ]
}
true {
  email: 'ada@example.com',
  age: 36,
  password: 'longenough',
  confirm: 'longenough'
}
```

This output is from Zod 4.6. `safeParse` returns a result instead of throwing, `refine` adds a cross-field rule and `path` attaches its message to the `confirm` field, `z.coerce.number()` turns `"36"` into `36`, and `.trim()` cleaned the email before checking it. `fieldErrors` is the "object keyed by field" shape that form UIs display. In TypeScript, `z.infer<typeof Signup>` gives the type of the valid data, so the submit handler's argument is typed from the same source as the rules. Zod 4 also offers `z.email()` as a top-level shortcut; the chained form shown still works.

### When a library is and is not worth it

Hand-written state is the right choice for small forms (up to around five or six fields with simple rules) and for forms built on React 19 actions that only need their values at submit time — a library would add a dependency for little benefit. A library pays off when you have many fields, cross-field validation, field arrays, dirty tracking, multi-step flows, or the same patterns repeated across many forms in a codebase. Whatever you choose, the server still validates.

## In real systems

Large products usually standardise on one approach: a form library, a shared schema per API endpoint (often the same schema used by the backend in a TypeScript monorepo), and a small set of field components (`TextField`, `SelectField`) that connect to the library and render labels, help text and errors consistently. Multi-step wizards keep all steps' values in one form instance (or in a parent component, or in the URL for shareable steps) and validate each step's slice before moving on. Edit screens load a record, pass it as default values, and use dirtiness to enable Save and to warn on navigation.

## Common mistakes

> [!MISTAKE] Storing what you could derive
> Keeping `isDirty`, `isValid` or rule-based `errors` in separate state invites stale values. Compute them from `values` and `initialValues` during render; store only server errors and things that truly happen (touched, submitted, status).

- **Lifting every field's state to the top by default.** Lift only what several components need.
- **Reaching for a library for a two-field form.** The dependency, bundle size and API to learn outweigh the benefit.
- **Mixing a library's uncontrolled fields with your own `value` prop.** With React Hook Form, either `register` a field or wrap it in `Controller`, not both.
- **Duplicating rules between client and server by hand.** Share a schema where the stack allows it.
- **Using array indexes as keys in field arrays.** Removing a row shifts every later row's DOM input to the wrong data. Use a stable id.

## Interview perspective

**"How would you design state for a large form?"** List the state kinds (values, initial, touched, errors, status), say which are derived, propose a reducer or library, and address performance: colocation, memoised fields, subscriptions or uncontrolled inputs.

**"Why is React Hook Form fast?"** Values stay in the DOM via refs, so typing does not set React state; components re-render only for values or flags they subscribe to.

**Follow-up: "Where does validation live?"** In a shared schema used by both client and server; the client uses it for feedback timing, the server for enforcement.

```quiz
Q: A settings form stores `isDirty` in state and sets it to `true` in every change handler. A user changes their name from "Ada" to "Adam" and back to "Ada". What goes wrong, and what is the fix?
- [ ] Nothing; the form is correctly dirty because the user edited it
- [x] Save stays enabled although nothing differs from the saved data; derive dirtiness by comparing values with initial values
- [ ] React throws because state changed twice in one event
- [ ] The field becomes uncontrolled; initialise `isDirty` to `false`
> Dirty means "differs from the initial value", which is a function of values and initial values. A stored flag only records that an edit happened. Deriving it during render is always correct.
```

```quiz
Q: Why does typing in one field of a large Formik form re-render every field, while in React Hook Form it usually does not?
- [ ] Formik uses class components
- [ ] React Hook Form batches keystrokes into one update per second
- [x] Formik stores values in React state at the form level; React Hook Form leaves values in the DOM and re-renders only subscribers
- [ ] React Hook Form disables React's reconciliation
> State changes at the form level re-render the whole subtree unless fields are memoised. Keeping values outside React state while typing means there is no state change to re-render for.
```

## Practice

1. Turn the reducer above into a `useForm(initialValues, validate)` custom hook ([[b4-custom-hooks]]) that returns values, errors (derived), touched, `isDirty`, and `register(name)` returning `{ name, value, onChange, onBlur }`.
2. Render 300 inputs with your hook and measure re-renders with the React DevTools Profiler. Then memoise the field component and measure again.
3. Write a Zod schema for an address form with a postcode rule that depends on the selected country; print `fieldErrors` for two invalid inputs.
4. List three forms in an app you know, and decide for each: hand-written, React 19 action, or library — with one reason each.

## Quick revision {#quick-revision}

- Form state: values, initial values, touched, errors, dirty, valid, submitted, status.
- Derive dirty, valid and rule errors; store values, initial, touched, submit status and server errors.
- A reducer names each transition, keeps related updates together and can be unit-tested.
- Big forms are slow because state at the top re-renders every field; fix with colocation, `memo`, store subscriptions, or uncontrolled fields.
- React Hook Form: uncontrolled, refs via `register`, `handleSubmit` validates first, `Controller` for custom inputs, re-renders only subscribers.
- Formik: controlled state at the form level, simple model, whole-form re-renders, slower development.
- TanStack Form: external store, per-field subscriptions, strong TypeScript.
- Schemas (Zod): one definition for client and server; `safeParse`, `refine` with `path`, `coerce`, `flatten().fieldErrors`, `z.infer`.
- Small or action-based forms: hand-written. Many fields, arrays, cross-field rules, wizards: a library.

## Key takeaways {#key-takeaways}

- Form state is more than values; naming its parts makes design and debugging much easier.
- Store the minimum and derive the rest — dirty, valid and rule-based errors should never go stale.
- Performance problems in forms come from where state lives, not from inputs themselves.
- Form libraries differ mainly in where values live while the user types, which explains their re-render behaviour.
- A shared schema keeps client feedback and server enforcement in agreement.
