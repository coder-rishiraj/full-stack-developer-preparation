---
summary: A form is where a user hands data to your application, and in React you must decide who holds each field's value while the user types — React state or the browser's DOM. You will learn how both approaches work, what React 19 adds to the native form element, and how to pick the right model for a real form.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what the browser already does for a form and what React changes about it
  - Implement a controlled form whose values live in React state and update on every keystroke
  - Implement an uncontrolled form that reads its values with FormData or a ref at submit time
  - Compare controlled and uncontrolled forms on re-rendering, validation, resetting and code size
  - Choose a form model for a given UI requirement and justify the choice
---

## Introduction

Almost every product has forms: sign-up, log-in, checkout, search, settings, a comment box. A form is the place where the user gives your application data, so it is also the place where most user-facing bugs live — values that vanish, buttons that submit twice, error messages that appear too early or not at all.

The browser has handled forms on its own since the 1990s. An `<input>` remembers what the user typed, a `<form>` gathers every named field when it is submitted, and the page navigates to the URL in the `action` attribute. React does not replace any of that. What React adds is a question you have to answer for every field: **who owns the value while the user is editing it?**

- If React state owns it, the field is **controlled**: React passes the value to the input on every render, and the input only changes when your code updates state.
- If the DOM owns it, the field is **uncontrolled**: the input keeps its own value, as it would in plain HTML, and your code reads it when it needs it — usually on submit.

This lesson teaches both models and how to choose between them. The two sub-sections, [[b4-controlled-forms]] and [[b4-uncontrolled-forms]], are written to stand on their own. The details of each control type (checkboxes, selects, radio groups) are in [[b4-form-controls]]; submitting, validating and showing pending states are in [[b4-form-submission]]; and organising state for large forms is in [[b4-form-state-architecture]]. A shorter, pattern-focused treatment of the same split is in [[b4-controlled]].

## Before you start

- **State** — `useState`, and the fact that calling a setter schedules a re-render with the new value. See [[b4-state]] and [[b4-usestate]].
- **Event handling** — `onChange`, `onSubmit`, and `event.preventDefault()`. See [[b4-react-events]].
- **Refs** — `useRef` gives you a mutable box whose `.current` can hold a DOM node. See [[b4-useref]].
- **HTML forms** — `name` attributes, `<label>`, and native validation attributes such as `required`. See [[b3-form-validation]] if those are new.

## The intuition

Think of a paper form handed across a counter. In one office the clerk lets you fill in the whole form yourself and only reads it when you hand it back. That is the uncontrolled model: the paper (the DOM) holds the answers, and the clerk (your code) reads them at the end.

In another office the clerk writes every answer for you. You say a letter, the clerk writes it down, and the form shows only what the clerk has written. If the clerk decides a letter is not allowed, it never appears. That is the controlled model: the clerk (React state) is the single source of truth, and the paper only displays what the clerk wrote.

The analogy stops working in one place: in React the "clerk" is fast enough that the user does not notice the round-trip. Each keystroke fires an event, your handler sets state, React re-renders, and the input shows the new value — all before the next frame is painted.

## What the browser already does

Before adding React, look at what a plain HTML form gives you, because both React models build on it.

```html title="plain-form.html"
<form action="/subscribe" method="post">
  <label>Email <input name="email" type="email" required /></label>
  <button>Subscribe</button>
</form>
```

With no JavaScript at all, this form: keeps the typed text inside the input; refuses to submit if the field is empty or not shaped like an email (constraint validation); submits on Enter as well as on button click; collects every field that has a `name` into the request body; and navigates to the server's response.

A single-page app usually does not want that last step — a full page navigation throws away the app's state. So React code typically handles the `submit` event, calls `event.preventDefault()`, and sends the data with `fetch` instead. React 19 also lets you pass a **function** to `action`, in which case React prevents the navigation for you and calls your function with the form's data; that is covered in [[b4-form-submission]].

The part that differs between the two models is how your code gets the values.

## Controlled Forms {#b4-controlled-forms}

A **controlled form** is a form whose field values are stored in React state and passed back to the inputs as props. Each input receives `value` (or `checked` for checkboxes and radios) from state and an `onChange` handler that writes the new value into state. The input is then a pure display of state: what you see in the box is exactly what state holds.

### The loop on every keystroke

```jsx title="SignupForm.jsx"
function SignupForm() {
  const [email, setEmail] = useState('');
  const [name, setName] = useState('');

  function handleSubmit(event) {
    event.preventDefault(); // stay on this page instead of navigating
    console.log('submitting', { name, email });
  }

  return (
    <form onSubmit={handleSubmit}>
      <label>
        Name <input value={name} onChange={(e) => setName(e.target.value)} />
      </label>
      <label>
        Email{' '}
        <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
      </label>
      <p>Preview: {name || 'Anonymous'} &lt;{email}&gt;</p>
      <button disabled={!email}>Sign up</button>
    </form>
  );
}

function App() {
  return <SignupForm />;
}
```

Type "A" into the name field and this happens:

1. The browser inserts "A" into the input and fires an `input` event. React's `onChange` for text inputs listens to that event (not the native `change` event, which fires only on blur) — so it runs on every keystroke.
2. The handler calls `setName('A')`. Nothing is painted yet; React schedules a render.
3. `SignupForm` runs again with `name === 'A'`. It returns an input with `value="A"`, a preview paragraph that reads "A <>", and a still-disabled button.
4. React compares the new output with the DOM. The input already shows "A", so React leaves it alone; it updates the preview text.

Steps 1–4 happen inside a single event and finish before the browser paints, so the user never sees a flicker.

What makes the input "controlled" is step 4 run in reverse. Suppose the handler **ignores** the event. React re-renders with the old value and puts it back into the DOM, so the typed character disappears. React deliberately restores the controlled value after each change event; that is what makes state the single source of truth.

### What controlled forms make easy

Because the current values are ordinary JavaScript variables during render, anything that depends on them is a one-line expression:

- **Derived UI** — the live preview, a character counter, a disabled submit button (`disabled={!email}`).
- **Input transformation** — `setCode(e.target.value.toUpperCase())` forces upper case; `setPhone(e.target.value.replace(/\D/g, ''))` drops non-digits as they are typed.
- **Validation while typing** — compute `const emailError = email && !email.includes('@') ? 'Missing @' : null` and render it.
- **Resetting and pre-filling** — `setEmail('')` clears the field; loading a saved record is `setName(user.name)`.
- **Dependent fields** — choosing a country can reset the selected region in the same handler.

### One object for many fields

Separate `useState` calls get repetitive quickly. A common pattern keeps every field in one object and uses the input's `name` to know which key to update:

```jsx title="ProfileForm.jsx"
function ProfileForm() {
  const [values, setValues] = useState({ first: '', last: '', city: '' });

  function handleChange(event) {
    const { name, value } = event.target;
    // Copy the object: state must be replaced, not mutated, for React to re-render.
    setValues((prev) => ({ ...prev, [name]: value }));
  }

  return (
    <form onSubmit={(e) => { e.preventDefault(); console.log(values); }}>
      <input name="first" placeholder="First" value={values.first} onChange={handleChange} />
      <input name="last" placeholder="Last" value={values.last} onChange={handleChange} />
      <input name="city" placeholder="City" value={values.city} onChange={handleChange} />
      <button>Save</button>
    </form>
  );
}

function App() {
  return <ProfileForm />;
}
```

`[name]: value` is a **computed property name**: the key comes from the variable. The functional update `setValues((prev) => …)` reads the latest state rather than the value captured by this render, which matters if two updates are queued in the same event. Copying with `...prev` follows the immutability rule from [[b4-state-immutability]]. [[b4-multiple-inputs]] extends this pattern to checkboxes and other control types.

### The two rules that keep a field controlled

**Never pass `value` without a way to change it.** `<input value={name} />` with no `onChange` is a field the user cannot edit; React logs a warning that you provided a `value` prop without an `onChange` handler. If the field really should be read-only, add `readOnly`; if it should start with a value but be freely editable, use `defaultValue` (the uncontrolled model).

**Never let `value` be `undefined` or `null`.** React treats `value={undefined}` as "no value prop", which means uncontrolled. If state starts as `undefined` and later becomes a string, React warns that *a component is changing an uncontrolled input to be controlled*, because the field has switched owner mid-life. `value={null}` also produces a warning. Initialise text fields with `''` and, when data comes from an API that can return `null`, write `value={user.bio ?? ''}`.

### The cost

Every keystroke re-renders the component that owns the state, and every component inside it. For a login form that is nothing. For a 60-field settings page where the state sits at the top, typing in one field re-renders all 60, plus anything else below the owner. That is usually still fast, but it can become noticeable with expensive children such as rich previews or large tables. The fixes are structural: keep state close to the field that uses it ([[b4-state-colocation]]), split the form into components, or move to a library that avoids re-rendering on each keystroke ([[b4-form-libraries]]).

## Uncontrolled Forms {#b4-uncontrolled-forms}

An **uncontrolled form** leaves each field's current value in the DOM, exactly as plain HTML does. React renders the inputs once, may give them an initial value, and then stays out of the way while the user types. Your code reads the values when it needs them — almost always at submit time.

### Reading values with FormData

The most direct way to read an uncontrolled form is the browser's **`FormData`** object. Constructing `new FormData(formElement)` collects every enabled field that has a `name`, in document order.

```jsx title="FeedbackForm.jsx"
function FeedbackForm() {
  const [sent, setSent] = useState(null);

  function handleSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget; // the <form>, not the button that was clicked
    const data = new FormData(form);
    setSent({
      rating: data.get('rating'),
      comment: data.get('comment'),
      topics: data.getAll('topics'),
    });
    form.reset(); // the DOM owns the values, so the DOM clears them
  }

  return (
    <form onSubmit={handleSubmit}>
      <select name="rating" defaultValue="5">
        <option value="5">Great</option>
        <option value="3">OK</option>
        <option value="1">Poor</option>
      </select>
      <textarea name="comment" defaultValue="" placeholder="Comment" />
      <label><input type="checkbox" name="topics" value="speed" /> Speed</label>
      <label><input type="checkbox" name="topics" value="design" /> Design</label>
      <button>Send</button>
      {sent && <pre>{JSON.stringify(sent, null, 2)}</pre>}
    </form>
  );
}

function App() {
  return <FeedbackForm />;
}
```

There is no state for the fields at all — only for the result shown after submitting. Note three details. `event.currentTarget` is the element the handler is attached to (the form); `event.target` could be something else. `defaultValue` sets the field's **initial** value and is ignored on later renders, so it does not make the field controlled. And `getAll` is needed for names that appear several times, such as a checkbox group.

`FormData` exists in Node too (version 18 and later), so you can see its behaviour without a browser:

```js title="formdata.mjs"
const fd = new FormData();
fd.append('email', 'ada@example.com');
fd.append('topics', 'react');
fd.append('topics', 'css');
console.log(fd.get('email'));
console.log(fd.get('topics'));
console.log(fd.getAll('topics'));
console.log(Object.fromEntries(fd));
console.log(fd.get('missing'));
```

```output
ada@example.com
react
[ 'react', 'css' ]
{ email: 'ada@example.com', topics: 'css' }
null
```

`get` returns the **first** value for a name, and `Object.fromEntries(fd)` keeps the **last** one, because each later entry overwrites the key. So `Object.fromEntries` is a convenient shortcut only for forms where every name appears once. Two more facts matter in a browser: values are always strings (or `File` objects for file inputs), so a number field gives `"42"`, not `42`; and an **unchecked checkbox is not included at all**, so `data.get('newsletter')` is `null` rather than `false`. A checked checkbox without a `value` attribute submits `"on"`.

### Reading values with refs

When you need one field's value outside a submit handler — to focus it, or to read it when a separate button is clicked — attach a ref:

```jsx title="SearchBox.jsx"
function SearchBox() {
  const inputRef = useRef(null);
  const [query, setQuery] = useState('');

  return (
    <div>
      <input ref={inputRef} defaultValue="react forms" />
      <button onClick={() => setQuery(inputRef.current.value)}>Search</button>
      <button onClick={() => { inputRef.current.value = ''; inputRef.current.focus(); }}>
        Clear
      </button>
      <p>Last search: {query}</p>
    </div>
  );
}

function App() {
  return <SearchBox />;
}
```

Writing `inputRef.current.value = ''` changes the DOM directly. That is acceptable here precisely because the field is uncontrolled — React is not tracking its value, so there is nothing to get out of sync. Doing the same to a controlled field would be overwritten on the next render.

Refs scale badly: ten fields need ten refs. For whole forms, `FormData` is usually the better tool; refs are for individual fields that need imperative access.

### File inputs are always uncontrolled

`<input type="file">` cannot be controlled. Its value is a list of files the user picked from their own disk, and browsers do not let scripts set it (for security, a page cannot choose a file for the user). Read the selection from `event.target.files` in `onChange`, from a ref, or with `formData.get('avatar')`, which returns a `File`.

### React 19: automatic reset after an action

In React 19, when you pass a function to a form's `action` prop and that function finishes successfully, React **resets the form's uncontrolled fields** to their default values. This makes uncontrolled forms the natural fit for React 19's form actions:

```jsx title="NoteForm.jsx"
function NoteForm() {
  const [notes, setNotes] = useState([]);

  function addNote(formData) {
    setNotes((n) => [...n, formData.get('text')]);
  }

  return (
    <form action={addNote}>
      <input name="text" required />
      <button>Add</button>
      <ul>{notes.map((t, i) => <li key={i}>{t}</li>)}</ul>
    </form>
  );
}

function App() {
  return <NoteForm />;
}
```

There is no `preventDefault`, no ref and no state for the input: React calls `addNote` with the form's `FormData` and then clears the field. Controlled fields are not reset this way because their value comes from your state; you clear them by setting state. Actions are covered properly in [[b4-form-submission]] and [[b4-form-actions]].

### What uncontrolled forms make harder

Because your component does not know the values during render, anything that must react to typing needs extra work: a live preview, a submit button that is disabled until the form is valid, or a field that changes when another one does. You can still listen with `onChange` and keep only the derived bit in state (for example, a boolean `isEmailFilled`), which is a perfectly good hybrid. Pre-filling from data that arrives later is also awkward: `defaultValue` is read only on the first render, so if the data loads afterwards, render the form only once the data is ready, or give the form a `key` that changes when the record changes so React mounts fresh inputs ([[b4-keys-state-reset]]).

## How it works internally

React treats the DOM properties `value` and `checked` specially. During each commit, for a controlled input React sets the DOM node's `value` property to the prop if it differs. After an `onChange` handler runs, React checks again and **restores** the controlled value if your handler did not update state to match. That restore step is why an ignored keystroke vanishes.

For an uncontrolled input, React sets the initial value from `defaultValue` once, when the node is created. On later renders it does not touch the `value` property, so the browser's own editing state is the only source of truth.

The two models are chosen **per field**, by which prop you pass:

| Prop you pass | Model | Who updates the value |
|---|---|---|
| `value` / `checked` with `onChange` | Controlled | Your state setter |
| `value` / `checked` without `onChange` | Controlled, read-only (warns unless `readOnly`) | Nobody |
| `defaultValue` / `defaultChecked` | Uncontrolled | The browser |
| Neither | Uncontrolled, starts empty | The browser |

## Choosing between them

| Requirement | Controlled | Uncontrolled |
|---|---|---|
| Show something derived from the value while typing | Natural | Needs an `onChange` listener |
| Transform or reject keystrokes | Natural | Awkward (you must edit the DOM) |
| Reset or fill fields from code | `setState` | `form.reset()`, `key`, or a ref |
| Re-renders while typing | Every keystroke | None |
| Amount of code | A state + handler per field (or one generic handler) | Names only |
| Works with React 19 `action` and auto-reset | Yes, but you reset yourself | Yes, reset is automatic |
| File inputs | Not possible | Required |

A sound default: **start uncontrolled** for forms that only need their values at submit time (search, contact, comment, most server-rendered forms with actions), and **make a field controlled when the UI must respond to it while the user types**. Mixing per field is normal and encouraged. For large forms with complex validation, a form library combines the strengths of both ([[b4-form-libraries]]).

## Common mistakes

> [!MISTAKE] Initialising a controlled field with `undefined`
> `useState()` with no argument, or `value={user.name}` where `name` can be missing, starts the field uncontrolled; when a string arrives React warns that the input changed from uncontrolled to controlled. Initialise with `''` and use `?? ''` for nullable data.

- **Passing `value` when you meant `defaultValue`.** The field looks right but the user cannot type. Use `defaultValue` if you only need an initial value.
- **Forgetting `name` on uncontrolled fields.** `FormData` skips fields without a `name`, so the value silently goes missing.
- **Using `event.target` instead of `event.currentTarget` in `onSubmit`.** In a submit event both happen to be the form, but in a click handler on a child they differ; `currentTarget` is the reliable choice.
- **Treating `FormData` values as typed.** `"0"` is truthy and `"10" < "9"` is `true` as strings. Convert with `Number(...)` and validate.
- **Mutating the values object.** `values[name] = value; setValues(values)` passes the same object, so React may skip the re-render. Copy first.

## Interview perspective

**"What is the difference between a controlled and an uncontrolled component?"** A good answer names the owner of the value (React state versus the DOM), the props that select each model (`value`/`checked` versus `defaultValue`/`defaultChecked`), and one consequence of each: controlled fields re-render on every keystroke but let you derive UI and transform input; uncontrolled fields need less code and no re-renders but you read them on demand.

**"Why does React warn about switching from uncontrolled to controlled?"** Because `value={undefined}` means "uncontrolled", so a field whose state starts `undefined` changes owner when the first real value arrives. React cannot know which owner you meant, so it warns. Fix it with a defined initial value.

**Follow-up: "How would you build a form with 100 fields?"** Explain the re-render cost of one big state object at the top, then offer colocation, splitting into memoised sections, or an uncontrolled-first library such as React Hook Form, and mention that validation and dirty tracking are the parts libraries really save you from writing.

```quiz
Q: A controlled input's `onChange` handler logs the event but never calls the state setter. What does the user see when they type?
- [ ] The typed text appears and stays, because the DOM owns it
- [x] The typed character is removed again; the field keeps showing the state value
- [ ] React throws an error because state was not updated
- [ ] The field becomes uncontrolled after the first keystroke
> In a controlled input React restores the DOM value to the `value` prop after each change event. Since state did not change, the prop did not change, so the character disappears. Nothing becomes uncontrolled; that only happens if `value` becomes `undefined`.
```

```quiz
Q: An uncontrolled form has two checkboxes named `topics`, both checked, with values `a` and `b`. What does `Object.fromEntries(new FormData(form))` give for `topics`?
- [ ] `['a', 'b']`
- [ ] `'a'`
- [x] `'b'`
- [ ] `undefined`
> `Object.fromEntries` writes each entry in turn, so the second `topics` entry overwrites the first. Use `formData.getAll('topics')` to get both values as an array.
```

## Practice

1. Build a controlled "username" field that lower-cases input as it is typed, rejects spaces, and shows "3–16 characters" underneath until the length is valid.
2. Rewrite the same form uncontrolled using `FormData`, and decide which requirement from exercise 1 became harder and why.
3. Build a profile editor that loads a user after a one-second `setTimeout`. Make it work first with controlled fields, then with uncontrolled fields using a `key` so the defaults apply after loading.
4. Take a form that logs an uncontrolled-to-controlled warning and fix it in two different ways.

## Quick revision {#quick-revision}

- Controlled: `value`/`checked` from state + `onChange` that sets state. State is the source of truth; React restores the DOM to it after each change.
- Uncontrolled: `defaultValue`/`defaultChecked` (or nothing). The DOM is the source of truth; read with `FormData` or a ref.
- React's text `onChange` fires on every keystroke (native `input` event), not on blur.
- `value={undefined}` means uncontrolled; start text state as `''`, use `?? ''` for nullable data.
- `value` without `onChange` warns; add `readOnly` or use `defaultValue`.
- `FormData`: only named, enabled fields; values are strings or `File`s; unchecked checkboxes are absent; `get` = first, `getAll` = all; `Object.fromEntries` keeps the last.
- File inputs are always uncontrolled.
- React 19: `<form action={fn}>` calls `fn(formData)` and resets uncontrolled fields after success.
- Default to uncontrolled; make a field controlled when the UI must react to it while typing.

## Key takeaways {#key-takeaways}

- Every form field has one owner for its current value: React state (controlled) or the DOM (uncontrolled), chosen per field by the props you pass.
- Controlled fields make derived UI, input transformation and programmatic resets easy, at the cost of a re-render per keystroke.
- Uncontrolled fields need less code and no re-renders, and pair naturally with `FormData` and React 19 form actions.
- Most real forms mix the two; switching a single field from one model to the other mid-life is the bug to avoid.
- Large or validation-heavy forms are where a dedicated state architecture or library starts to pay off.
