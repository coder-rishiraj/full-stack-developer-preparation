---
summary: A form field can keep its value in React state (controlled) or let the browser's DOM keep it (uncontrolled). You will learn how each pattern works, why React warns when you mix them, and how to choose the right one for a real form.
difficulty: intermediate
minutes: 45
objectives:
  - Explain who owns a field's value in a controlled and in an uncontrolled component
  - Implement controlled text inputs, checkboxes, radio groups, selects and textareas with the right props
  - Debug the read-only field warning and the "uncontrolled to controlled" warning
  - Implement an uncontrolled form that reads values with a ref or FormData, including file inputs
  - Choose between controlled, uncontrolled and form-library approaches for a given form
---

## Introduction

An `<input>` in a web page already remembers what the user typed. The browser stores the text in the input's DOM node, and you can read it any time through `input.value`. React, on the other hand, wants the screen to be a function of state: you change state, React re-renders, and the screen follows. A form field is the one place where these two ideas collide, because the user can change what is on screen without React doing anything.

React gives you two ways to resolve the collision. In a **controlled component**, React state is the single source of truth: the input shows exactly the value you pass in, and every keystroke is reported to you so you can decide the next value. In an **uncontrolled component**, the DOM keeps the value: React sets a starting value once, then stays out of the way, and you read the value when you need it (usually on submit).

Neither is "the right way". Controlled fields make live validation, formatting and dependent fields easy. Uncontrolled fields are less code, cause fewer re-renders, and are the only option for some inputs such as file pickers. Real applications use both, often in the same form. This lesson teaches both, the warnings React gives when you confuse them, and how to choose.

## Before you start

- **State and re-rendering** — `useState` returns the current value and a setter; calling the setter schedules a re-render. See [[b4-rendering-lifecycle]].
- **Components and props** — a component is a function that returns elements built from props. See [[b4-component-model]] and [[b4-jsx]].
- **DOM events** — an input fires an `input` event on each change; React's `onChange` for text fields listens to it. Basic event-handler syntax is enough.

## The intuition

Picture a shop window display. In one shop the manager decides exactly what is in the window; if a passer-by moves an item, staff put it back unless the manager approves the change. That is a controlled input: what is displayed is always what the "manager" (your state) says. In the other shop, the manager arranges the window on opening day and then lets it be; at closing time someone walks over and writes down what is there. That is an uncontrolled input: you set an initial value and read the DOM later.

The analogy stops in one place: in a controlled input, React does not "put the item back" after a visible flicker. The browser changes the DOM, React's `onChange` runs synchronously, and if your state did not change, React restores the old value before the browser paints. The user simply sees nothing happen.

## How a controlled input works

A controlled text input needs two props: `value`, which says what to display, and `onChange`, which receives each change the user attempts.

```jsx title="ShoutingInput.jsx"
function App() {
  const [text, setText] = useState('');

  return (
    <label>
      Name:{' '}
      <input
        value={text}
        onChange={(e) => setText(e.target.value.toUpperCase())}
      />
      <p>{text.length} characters</p>
    </label>
  );
}
```

Type `ada` and the box shows `ADA`, with "3 characters" below it. Follow one keystroke through:

1. The user presses `a`. The browser updates the DOM node to `"a"` and fires an `input` event.
2. React calls your `onChange` with the event. `e.target.value` is the DOM's new value, `"a"`.
3. You call `setText("A")`. React re-renders `App` with `text === "A"`.
4. React sees that the DOM value (`"a"`) differs from the `value` prop (`"A"`) and writes `"A"` into the input.

Step 4 is what "controlled" means: after every change, React makes the DOM match state. That is why you can transform input (upper-casing, stripping non-digits, limiting length) in a single line. It is also why the paragraph below the input is always correct: it reads the same `text` that the input displays, so there is no second copy that can drift.

Because state holds the value, a lot of form behaviour becomes ordinary rendering logic:

```jsx title="EmailField.jsx"
function App() {
  const [email, setEmail] = useState('');
  const valid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);

  return (
    <form onSubmit={(e) => { e.preventDefault(); setEmail(''); }}>
      <input
        type="email"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        aria-invalid={email.length > 0 && !valid}
      />
      <button disabled={!valid}>Subscribe</button>
    </form>
  );
}
```

The button is disabled until the address looks valid, the field is marked invalid for screen readers only once the user has typed something, and submitting clears the field by setting state to `''`. Resetting needs no DOM access at all, because the DOM follows state.

### Controlled props for each kind of field

Every native form element can be controlled, but not all use `value`:

| Element | Prop that holds the value | Event |
|---|---|---|
| `<input type="text">`, `email`, `number`… | `value` (a string) | `onChange` |
| `<textarea>` | `value` (not children) | `onChange` |
| `<select>` | `value` on the `<select>` (not `selected` on an option) | `onChange` |
| `<input type="checkbox">` | `checked` (a boolean) | `onChange` |
| `<input type="radio">` | `checked` on each radio, shared `name` | `onChange` |

```jsx title="Preferences.jsx"
function App() {
  const [plan, setPlan] = useState('free');
  const [size, setSize] = useState('2');
  const [news, setNews] = useState(false);

  return (
    <form>
      {['free', 'pro'].map((p) => (
        <label key={p}>
          <input
            type="radio"
            name="plan"
            value={p}
            checked={plan === p}
            onChange={(e) => setPlan(e.target.value)}
          />
          {p}
        </label>
      ))}
      <select value={size} onChange={(e) => setSize(e.target.value)}>
        <option value="1">Small</option>
        <option value="2">Medium</option>
      </select>
      <label>
        <input
          type="checkbox"
          checked={news}
          onChange={(e) => setNews(e.target.checked)}
        />
        Newsletter
      </label>
      <p>{plan} / size {size} / news {String(news)}</p>
    </form>
  );
}
```

Two details are worth noticing. The checkbox reads `e.target.checked`, not `e.target.value`; a checkbox's `value` is the string sent with the form, which is `"on"` by default regardless of whether it is ticked. And `size` is the string `'2'`, not the number `2`: DOM values are always strings, so if you store a number you must convert in `onChange` (`Number(e.target.value)`) and compare against strings in the options.

### Many fields, one state object

Larger forms often keep one object and use the input's `name` to know which field changed:

```jsx title="SignupForm.jsx"
function App() {
  const [form, setForm] = useState({ email: '', city: '' });

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  }

  return (
    <>
      <input name="email" value={form.email} onChange={handleChange} />
      <input name="city" value={form.city} onChange={handleChange} />
      <pre>{JSON.stringify(form)}</pre>
    </>
  );
}
```

The spread `{ ...prev, [name]: value }` creates a **new object**. Writing `form[name] = value; setForm(form)` instead mutates the existing object and passes the same reference back; React compares the old and new state with `Object.is`, sees no change, and skips the re-render, so the input appears frozen.

### Controlled custom components

The same contract works for your own components. A component that accepts `value` and `onChange` and never keeps its own copy is controlled by its parent:

```jsx title="Stepper.jsx"
function Stepper({ value, onChange }) {
  return (
    <span>
      <button onClick={() => onChange(value - 1)}>-</button>
      {' '}{value}{' '}
      <button onClick={() => onChange(value + 1)}>+</button>
    </span>
  );
}

function App() {
  const [qty, setQty] = useState(1);
  return (
    <>
      <Stepper value={qty} onChange={(n) => setQty(Math.max(0, n))} />
      <p>Total: ${qty * 12}</p>
    </>
  );
}
```

The parent decides the rules (never below zero) and other parts of the page (the total) read the same state. This is the "lifting state up" idea applied to inputs: whoever needs the value owns it.

## The two warnings React gives you

React detects the two most common controlled-input mistakes and logs a warning in development. Both are worth recognising on sight.

**A `value` without `onChange`.** Rendering `<input value="fixed" />` produces:

```output
You provided a `value` prop to a form field without an `onChange` handler. This will render a read-only field. If the field should be mutable use `defaultValue`. Otherwise, set either `onChange` or `readOnly`.
```

The input is controlled (React owns the value), but nothing ever changes the state, so every keystroke is undone. The fix depends on intent: add `onChange` if the user should edit it, use `defaultValue` if you only wanted an initial value, or add `readOnly` if it really is display-only. For a checkbox the same warning mentions `checked` and `defaultChecked`.

**Switching from uncontrolled to controlled.** React decides whether a text input is controlled by checking whether `value` is `undefined` (or `null`). With `useState()` or `useState(undefined)`, the first render passes `value={undefined}`, so the input starts uncontrolled. As soon as the user types and state becomes a string, it becomes controlled, and React warns:

```output
A component is changing an uncontrolled input to be controlled. This is likely caused by the value changing from undefined to a defined value, which should not happen. Decide between using a controlled or uncontrolled input element for the lifetime of the component. More info: https://react.dev/link/controlled-components
```

Both warnings above were captured from React 19.2 running in jsdom. The fix is to start with a defined value: `useState('')` for text, `useState(false)` for a checkbox. The same bug appears when data arrives later, as in `value={user?.name}` before `user` has loaded; write `value={user?.name ?? ''}`.

## Uncontrolled Components {#b4-uncontrolled}

An **uncontrolled component** is a form field whose current value lives in the DOM rather than in React state. React renders the element and optionally gives it a starting value, but it does not update the value on each keystroke and does not re-render your component when the user types. When you need the value, you read it from the DOM: through a **ref** (a `useRef` object whose `.current` points at the DOM node) or through the browser's `FormData` API on submit.

This is how HTML forms worked long before React: the browser keeps track of what the user typed, and the form sends it on submit. React lets you keep that model when you do not need anything in between.

### Initial values: `defaultValue` and `defaultChecked`

To give an uncontrolled field a starting value, use `defaultValue` (text, textarea, select) or `defaultChecked` (checkbox, radio). Do not use `value`: as the previous section showed, `value` makes the field controlled. React applies the default when the element is first created; after that, the user's typing is what counts.

That has a consequence that surprises people. Changing `defaultValue` after the input has mounted does **not** change what the user sees:

```jsx title="DefaultIsOnlyInitial.jsx"
function App() {
  const [initial, setInitial] = useState('Ada');
  return (
    <>
      <input defaultValue={initial} />
      <button onClick={() => setInitial('Grace')}>Change default</button>
    </>
  );
}
```

Clicking the button leaves the box showing `Ada`. React does update the input's `value` *attribute* (the HTML default) to `Grace`, which is what a form reset would restore, but the live value the user sees is untouched. If you need a new initial value to take effect, give the input a new `key` so React creates a fresh element; the lesson on [[b4-state-identity]] explains why that works.

### Reading the value with a ref

```jsx title="SearchBox.jsx"
function App() {
  const inputRef = useRef(null);
  const [query, setQuery] = useState('(none)');

  function handleSubmit(e) {
    e.preventDefault();
    setQuery(inputRef.current.value);
  }

  return (
    <form onSubmit={handleSubmit}>
      <input ref={inputRef} defaultValue="react" />
      <button type="submit">Search</button>
      <p>Last search: {query}</p>
    </form>
  );
}
```

Typing in the box does not re-render `App` at all; React is not involved until submit. On submit, `inputRef.current` is the `<input>` DOM node and `.value` is whatever is in it now. Only the `setQuery` call re-renders, to show the result.

### Reading every field with FormData

For a whole form, refs on every field become tedious. Give each field a `name` and let the browser collect them:

```jsx title="ContactForm.jsx"
function App() {
  const [sent, setSent] = useState(null);

  function handleSubmit(e) {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(e.currentTarget));
    setSent(data);
    e.currentTarget.reset();
  }

  return (
    <form onSubmit={handleSubmit}>
      <input name="email" type="email" defaultValue="" />
      <textarea name="message" defaultValue="Hello" />
      <label><input name="copy" type="checkbox" defaultChecked /> Send me a copy</label>
      <button type="submit">Send</button>
      <pre>{JSON.stringify(sent)}</pre>
    </form>
  );
}
```

`new FormData(form)` reads every named, enabled field the same way the browser would for a real submission. A ticked checkbox appears with its value (`"on"`), an unticked one is absent, so `copy` is either `"on"` or missing. `form.reset()` is a DOM method that returns every field to its default; because React does not hold these values, there is no state to keep in sync.

### Form actions in React 19

React 19 lets you pass a function as a form's `action`. React calls it with the `FormData` when the form is submitted (no `preventDefault` needed), and when the action finishes it **resets the form**, so uncontrolled fields return to their defaults. Controlled fields are not affected by that reset, because their value comes from state.

```jsx title="ActionForm.jsx"
function App() {
  const [saved, setSaved] = useState('');

  async function save(formData) {
    setSaved(formData.get('title'));
  }

  return (
    <form action={save}>
      <input name="title" defaultValue="" />
      <button type="submit">Save</button>
      <p>Saved: {saved}</p>
    </form>
  );
}
```

We checked this behaviour with React 19.2 in jsdom: after the action completed, an uncontrolled input went back to its `defaultValue` while a controlled input in the same form kept its typed value. If you want the old value to stay visible after submit, either make the field controlled or set its default from the saved data.

### File inputs are always uncontrolled

`<input type="file">` cannot be controlled. Browsers forbid scripts from setting a file input's value to a file path (only the user can choose files), so there is nothing React could write into it. Read the chosen files from the DOM, either `ref.current.files` or `formData.get('avatar')`, which gives you a `File` object.

```jsx title="AvatarUpload.jsx"
function App() {
  const fileRef = useRef(null);
  const [info, setInfo] = useState('');

  return (
    <>
      <input type="file" ref={fileRef} accept="image/*" />
      <button onClick={() => {
        const file = fileRef.current.files[0];
        setInfo(file ? `${file.name}, ${file.size} bytes` : 'no file');
      }}>Check</button>
      <p>{info}</p>
    </>
  );
}
```

Clicking before choosing a file shows "no file". You can still react to a choice with `onChange` (for example, to show a preview); what you cannot do is set the selection from state.

### Uncontrolled does not mean React knows nothing

An uncontrolled field can still have an `onChange` handler. Attaching one does not make it controlled; it only lets you observe changes. A common pattern is an uncontrolled input whose `onChange` updates a separate piece of state such as "has the user edited anything?", while the text itself stays in the DOM. What makes a field controlled is the `value`/`checked` prop, nothing else.

React Hook Form, a popular form library, is built on this idea. Its `register('email')` call returns `name`, `ref`, `onChange` and `onBlur` for a native input, so the library reads values from the DOM through refs and runs validation on blur or submit, without re-rendering your component on every keystroke. It also offers a `Controller` wrapper for components that only work in controlled mode, such as many date pickers.

## How it works internally

React tracks controlled form elements specially in ReactDOM. When the user changes a controlled input, the browser has already modified the DOM node. React dispatches your `onChange`, processes any state update synchronously for that discrete event, and then "restores controlled state": it compares the DOM node's current value with the latest `value` prop and writes the prop back if they differ. This is why a controlled input with no state change never shows the typed character, and why the cursor position is kept when the value does change normally.

For an uncontrolled field, React sets `defaultValue` as the DOM `defaultValue` property (which mirrors the HTML `value` attribute). On first creation that also becomes the live value. On later renders React updates only the default, never the live `value`, which is exactly the behaviour shown in the `DefaultIsOnlyInitial` example.

React classifies each input on every render by checking whether `value` (or `checked`) is `null`/`undefined`. If that answer changes during the element's lifetime, it logs one of the two "changing from controlled/uncontrolled" warnings, because it can no longer tell which source of truth you intended.

```mermaid title="One keystroke in each mode"
sequenceDiagram
  participant U as User
  participant D as DOM input
  participant R as React
  participant S as Component state
  U->>D: types "a"
  D->>R: input event
  R->>S: onChange calls setText
  S->>R: re-render with value "a"
  R->>D: make DOM equal value prop
  Note over D,S: Uncontrolled: the DOM keeps "a" and React does nothing until you read the ref
```

## In real systems

- **Search boxes, filters and inline editors** are usually controlled, because other UI reacts to every character (results, clear buttons, character counts).
- **Formatted inputs** such as phone numbers, credit-card expiry dates or currency amounts are controlled so that `onChange` can normalise each value.
- **Login, contact and settings forms that only matter on submit** are often uncontrolled with `FormData`, especially with React 19 form actions or server frameworks that post the form directly.
- **Large forms** (dozens of fields) often use React Hook Form, which keeps native inputs uncontrolled for performance and adds validation and error state on top.
- **Design-system inputs** usually support both modes, like native inputs do: if the caller passes `value` they behave as controlled, otherwise they keep internal state initialised from `defaultValue`.

## Trade-offs and alternatives

| | Controlled | Uncontrolled |
|---|---|---|
| Source of truth | React state | DOM node |
| Re-render on keystroke | Yes, the owning component | No (unless you add state) |
| Live validation, dependent fields | Straightforward | Needs listeners or a library |
| Transforming input as typed | Easy | Awkward |
| Resetting | `setState(initial)` | `form.reset()`, form actions, or a new `key` |
| File inputs | Not possible | The only option |
| Code size | More | Less |

The re-render cost of controlled inputs is rarely a real problem: re-rendering a form component on each keystroke is cheap unless that component also renders something expensive. When it is a problem, the first fix is to move the input's state into a small child component so only that child re-renders; switching to uncontrolled is the second.

Choose **controlled** when the UI must respond while the user types or when other code must set the value. Choose **uncontrolled** when you only need the values at submit, for file inputs, or when integrating with libraries that expect native DOM fields.

## Common mistakes

- **`value` without `onChange`.** The field is frozen and React warns. Add `onChange`, or use `defaultValue`, or mark it `readOnly`.
- **Starting state as `undefined`.** `useState()` or `value={data?.x}` before data loads causes the uncontrolled-to-controlled warning. Default to `''` or `false`.
- **Using `value` on a checkbox.** A checkbox's state is `checked`; `value` is only the submitted string. Read `e.target.checked`.
- **Passing both `value` and `defaultValue`.** React warns that an element should be either controlled or uncontrolled. Pick one.
- **Mutating the state object.** `form.email = v; setForm(form)` keeps the same reference, so React skips the render. Create a new object.
- **Expecting a changed `defaultValue` to update the field.** It is only an initial value. Use a `key` to remount, or make the field controlled.
- **Number versus string mismatches in `<select>`.** Option values are strings, so `value={2}` with `<option value="2">` relies on coercion and `onChange` gives back `"2"`. Store strings or convert explicitly.

## Interview perspective

**"What is a controlled component?"** A strong answer: a form element whose displayed value comes from React state through `value`/`checked`, with `onChange` reporting attempted changes; React re-applies the prop after each change so state is the single source of truth. Mention the benefit (validation, formatting, resetting are just state) and the cost (a re-render per change).

**"Controlled versus uncontrolled?"** Name the owner of the value (state versus DOM), how you set the initial value (`value` versus `defaultValue`), how you read it (state versus ref/`FormData`), and the file-input exception. Avoid claiming one is always better.

**"Why does React warn about changing an uncontrolled input to controlled?"** Because `value` was `undefined` on the first render and defined later; React cannot keep two sources of truth. Fix with a defined initial value.

Follow-ups to expect: how React Hook Form avoids per-keystroke re-renders (refs on native inputs via `register`); how to reset an uncontrolled form (`form.reset()`, form actions in React 19, or a new `key`); how to build a custom input that supports both modes (treat `value !== undefined` as controlled, otherwise keep internal state seeded from `defaultValue`).

```quiz
Q: A text input is rendered as `<input value={name} onChange={e => setName(e.target.value)} />` with `const [name, setName] = useState()`. What happens when the user types the first character?
- [ ] Nothing is shown because the input is read-only
- [x] The character appears and React warns that an uncontrolled input became controlled
- [ ] React throws an error and unmounts the component
- [ ] The input stays uncontrolled for its whole life
> `useState()` gives `undefined`, so the first render is uncontrolled. Typing sets a string, which makes `value` defined, so the input switches to controlled and React logs a warning. It is not read-only because `onChange` exists, and React warns rather than throwing.
```

```quiz
Q: Which field cannot be controlled with a `value` prop?
- [ ] `<textarea>`
- [ ] `<select>`
- [x] `<input type="file">`
- [ ] `<input type="number">`
> Browsers do not let scripts set a file input's selection, so its value is read-only and the field is always uncontrolled; read `ref.current.files` or `FormData`. Textarea, select and number inputs all accept a controlled `value`.
```

```quiz
Q: An uncontrolled input has `defaultValue={draft}`. After mount, `draft` changes from `"a"` to `"b"`. What does the user see?
- [x] Still whatever was in the box, because `defaultValue` only sets the initial value
- [ ] `"b"`, because React re-applies props on every render
- [ ] An empty box
- [ ] A controlled/uncontrolled warning
> React updates only the DOM default (what a reset would restore), not the live value. To apply a new initial value, remount the input with a new `key` or make it controlled.
```

## Practice

1. Build a controlled "username" field that lowercases input, removes spaces, and shows "too short" under it until there are 3 or more characters.
2. Write a `TextField` component that works controlled when given `value` and uncontrolled (with internal state seeded from `defaultValue`) otherwise. Test both modes.
3. Convert the `SignupForm` example to an uncontrolled form that reads values with `FormData`, and compare the number of renders by adding a `console.log` in the component body.
4. Take a form that loads a user record asynchronously and fix its "uncontrolled to controlled" warning in two different ways.

## Quick revision {#quick-revision}

- **Controlled:** `value`/`checked` from state + `onChange` that sets state. React re-applies the prop after each change; state is the single source of truth.
- **Uncontrolled:** the DOM holds the value. Initial value via `defaultValue`/`defaultChecked`; read with a ref or `new FormData(form)`.
- Checkbox and radio use `checked`; select and textarea use `value` on the element itself. DOM values are strings.
- `value` without `onChange` = read-only field and a warning. Starting with `undefined` = "uncontrolled to controlled" warning; initialise with `''`/`false`.
- Changing `defaultValue` after mount does not change the visible value; remount with a new `key` to apply it.
- File inputs are always uncontrolled.
- React 19 form actions reset uncontrolled fields after the action completes; controlled fields keep state.
- React Hook Form keeps native inputs uncontrolled via refs to avoid per-keystroke re-renders.

## Key takeaways {#key-takeaways}

- The real question is who owns the value: React state (controlled) or the DOM (uncontrolled).
- Controlled fields make validation, formatting, resetting and dependent UI ordinary rendering logic, at the cost of a re-render per change.
- Uncontrolled fields are less code and fewer renders, and are required for file inputs; read them on demand with refs or `FormData`.
- A field must stay in one mode for its whole life; `undefined` values are the usual cause of accidental switching.
- `defaultValue` is only an initial value; a `key` change is how you start an uncontrolled field fresh.
