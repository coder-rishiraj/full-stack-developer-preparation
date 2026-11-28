---
summary: Each kind of form control — text input, textarea, select, checkbox, radio button — exposes its value through a slightly different prop and event property in React. You will learn the exact contract for each one, the traps that come from HTML's own quirks, and one handler pattern that manages many fields at once.
difficulty: intermediate
minutes: 50
objectives:
  - Implement controlled text inputs, textareas and selects using `value` and `onChange`
  - Implement checkboxes and radio groups using `checked`, and explain why `value` is different for them
  - Convert the string values that every control produces into numbers, booleans and arrays correctly
  - Build a single change handler that manages a form of mixed control types
  - Debug common control bugs such as un-editable fields, a lost first option and multi-select errors
---

## Introduction

[[b4-forms]] explained the two ownership models for a field: **controlled** (React state holds the value and passes it back as a prop) and **uncontrolled** (the DOM holds it and you read it later). That lesson used text inputs, because they are the simplest case. Real forms also contain multi-line text, drop-downs, yes/no toggles and pick-one-of-several choices, and each of those came from a different corner of HTML with its own rules.

React smooths some of those differences over. In HTML, a `<textarea>`'s value is its text content and a `<select>`'s value is whichever `<option>` has the `selected` attribute; in React both simply take a `value` prop. But some differences remain and are a steady source of bugs: checkboxes use `checked`, not `value`; every control hands you strings, even `type="number"`; and a multi-select needs an array.

This lesson goes control by control, giving for each one the props, the event property to read, the initial-value prop for the uncontrolled version, and the mistakes people actually make. It ends with the pattern that ties them together in one form.

## Before you start

- **Controlled and uncontrolled fields** — what `value` plus `onChange` means versus `defaultValue`. See [[b4-controlled-forms]] and [[b4-uncontrolled-forms]].
- **Events** — `event.target` is the element that fired the event. See [[b4-synthetic-events]].
- **Updating objects and arrays in state immutably** — spreading, `filter`, `map`. See [[b4-state-immutability]].
- **Accessible labels** — every control needs a `<label>`. See [[b4-accessible-forms]] for the full treatment.

## The contract at a glance

| Control | Controlled props | Read in `onChange` | Uncontrolled initial value | Value type |
|---|---|---|---|---|
| `<input type="text">` and friends | `value`, `onChange` | `e.target.value` | `defaultValue` | string |
| `<textarea>` | `value`, `onChange` | `e.target.value` | `defaultValue` | string |
| `<select>` | `value`, `onChange` | `e.target.value` | `defaultValue` | string |
| `<select multiple>` | `value` (array), `onChange` | `e.target.selectedOptions` | `defaultValue` (array) | string[] |
| `<input type="checkbox">` | `checked`, `onChange` | `e.target.checked` | `defaultChecked` | boolean |
| `<input type="radio">` | `checked`, `onChange` | `e.target.value` | `defaultChecked` | string (shared name) |
| `<input type="file">` | none (always uncontrolled) | `e.target.files` | none | `FileList` |

Keep this table in mind; the sections below explain each row.

## Text Inputs {#b4-text-inputs}

A **text input** is the single-line `<input>` element with a type that accepts typed characters: `text`, `email`, `password`, `search`, `tel`, `url`, `number`, and the date and time types. In React all of them are controlled the same way — `value` from state and an `onChange` that writes `event.target.value` back — and React's `onChange` fires on every edit (the native `input` event), not only when the field loses focus.

```jsx title="TextInputs.jsx"
function TextInputs() {
  const [email, setEmail] = useState('');
  const [age, setAge] = useState('');
  const [password, setPassword] = useState('');

  const ageNumber = age === '' ? null : Number(age);

  return (
    <form>
      <label>
        Email <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
      </label>
      <label>
        Age{' '}
        <input type="number" min="0" value={age} onChange={(e) => setAge(e.target.value)} />
      </label>
      <label>
        Password{' '}
        <input
          type="password"
          autoComplete="new-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
      </label>
      <p>
        typeof age state: {typeof age}; parsed: {String(ageNumber)}; password length:{' '}
        {password.length}
      </p>
    </form>
  );
}

function App() {
  return <TextInputs />;
}
```

### The `type` attribute changes the browser, not React

`type` decides the keyboard on phones (`email` shows an `@` key, `tel` a number pad), what the browser autofills, and which native validation rules apply. It does **not** change what React gives you: `e.target.value` is always a string. That is the reason `age` above is stored as a string and parsed separately.

### Number inputs

`type="number"` is the control that surprises people most. Its `value` is a string, and while the user is midway through typing something the browser considers invalid (for example `1e` or `-`), the browser reports `value` as `""`. If you store `Number(e.target.value)` directly, an empty field becomes `0` and the user cannot clear the box: they delete the digit, state becomes `0`, and React puts `0` back.

The robust pattern is the one above: **store the raw string, derive the number**. Convert only when you need it (on submit or for a calculation), and treat `''` as "no value". The DOM also offers `e.target.valueAsNumber`, which returns `NaN` for an empty field; it is useful, but you must still check for `NaN`.

For quantities such as card numbers, postcodes or one-time codes, use `type="text"` with `inputMode="numeric"` instead: they are digit strings, not numbers, and number inputs would strip leading zeros, show spinner arrows and change value on mouse-wheel scroll.

### Transforming as the user types

Because a controlled input shows whatever state holds, you can clean input in the handler:

```jsx title="CodeInput.jsx"
function CodeInput() {
  const [code, setCode] = useState('');

  function handleChange(e) {
    // Keep letters and digits only, upper-case them, cap at 6 characters.
    const cleaned = e.target.value.replace(/[^a-z0-9]/gi, '').toUpperCase().slice(0, 6);
    setCode(cleaned);
  }

  return (
    <label>
      Invite code <input value={code} onChange={handleChange} inputMode="text" />
      <span> {code.length}/6</span>
    </label>
  );
}

function App() {
  return <CodeInput />;
}
```

One cost: when the cleaned value differs from what the browser had, the caret can jump to the end of the field in some browsers, because the DOM value is replaced. For gentle transformations (upper-casing) this is rarely noticed; for heavy reformatting such as inserting spaces into a card number mid-string, dedicated input-mask code that restores `selectionStart` is needed.

### Other text-input details

- **`autoComplete`** tells the browser and password managers what the field is: `email`, `current-password`, `new-password`, `one-time-code`. It is the difference between autofill working and not working.
- **`readOnly`** versus **`disabled`**: a read-only field can be focused, selected and is submitted with the form; a disabled field cannot be focused and is **not** included in `FormData`.
- A form with one text input submits when the user presses Enter, even without a button — React does not change this.

## Textareas {#b4-textareas}

A **textarea** is the multi-line text control, used for comments, descriptions and messages. In HTML its initial content is written between the tags: `<textarea>Hello</textarea>`. React changes that: you control a textarea exactly like a text input, with a `value` prop and `onChange`, and you must not put children inside it.

```jsx title="Bio.jsx"
const LIMIT = 160;

function Bio() {
  const [bio, setBio] = useState('Frontend engineer.\nLikes forms.');
  const remaining = LIMIT - bio.length;

  return (
    <form>
      <label htmlFor="bio">Bio</label>
      <textarea
        id="bio"
        rows={4}
        value={bio}
        onChange={(e) => setBio(e.target.value)}
        aria-describedby="bio-count"
      />
      <p id="bio-count" style={{ color: remaining < 0 ? 'crimson' : 'inherit' }}>
        {remaining} characters left
      </p>
      <h4>Preview</h4>
      <p style={{ whiteSpace: 'pre-wrap' }}>{bio}</p>
    </form>
  );
}

function App() {
  return <Bio />;
}
```

Three things in this example deserve explanation.

**Why `value` instead of children.** React needs one place to put the current value so it can compare and restore it on each render. Children of a `<textarea>` are only its *initial* content in HTML, so they cannot express "the current value"; React therefore uses the same `value` prop that inputs use. For an uncontrolled textarea, use `defaultValue`. Passing children logs a warning in development.

**Line breaks.** The value contains real newline characters (`\n`). When you display the text elsewhere, HTML collapses newlines into spaces unless you set `white-space: pre-wrap` (or `pre-line`), as the preview does. Never convert the text into HTML strings with `<br>` and `dangerouslySetInnerHTML` — that opens a cross-site scripting hole if the text contains markup.

**Character limits.** `maxLength` stops typing at the limit, which is simple but abrupt and silently truncates pasted text. Showing a live counter and blocking submission when over the limit (as above) is friendlier. Note that `bio.length` counts UTF-16 code units, so a single emoji can count as two; if the limit is enforced by a database, count the same way the database does.

**Auto-growing.** A textarea does not grow with its content by default. The CSS property `field-sizing: content` makes it grow in Chromium-based browsers (from version 123); elsewhere you measure `scrollHeight` in an effect and set the height. The `rows` attribute sets the initial visible height.

## Selects {#b4-selects}

A **select** is a drop-down (or list box) that lets the user choose from a fixed set of `<option>`s. In HTML the selected option is marked with the `selected` attribute on that option. React instead puts a **`value` prop on the `<select>` itself**, and selects the option whose `value` matches. Read the choice from `e.target.value`.

```jsx title="PlanPicker.jsx"
const PLANS = [
  { id: 'free', label: 'Free' },
  { id: 'pro', label: 'Pro — $8/month' },
  { id: 'team', label: 'Team — $20/month' },
];

function PlanPicker() {
  const [plan, setPlan] = useState('');

  return (
    <form>
      <label>
        Plan{' '}
        <select value={plan} onChange={(e) => setPlan(e.target.value)} required>
          <option value="" disabled>
            Choose a plan…
          </option>
          {PLANS.map((p) => (
            <option key={p.id} value={p.id}>{p.label}</option>
          ))}
        </select>
      </label>
      <p>Selected: {plan || 'nothing yet'}</p>
    </form>
  );
}

function App() {
  return <PlanPicker />;
}
```

### The placeholder option

If you give a select no empty option and initialise state to `''`, nothing matches, so the browser shows the **first** option as selected — but your state still says `''`. The screen and the state now disagree: the user sees "Free", never touches the field, submits, and you receive an empty value. There are two honest fixes. Either initialise state to a real option (`useState('free')`) when there is a sensible default, or add an explicit placeholder option with `value=""`, as above, so the empty state has something visible to match. Marking it `disabled` stops the user re-selecting it, and `required` makes native validation reject the empty value.

### Option values are strings

`<option value={3}>` renders the attribute as `"3"`, and `e.target.value` is `"3"`. If your IDs are numbers, convert on the way out (`Number(e.target.value)`) and compare as strings on the way in, or keep IDs as strings throughout. Mismatched types cause the "nothing is selected" symptom, because React compares the string option value with your state.

### Multiple selection

With `multiple`, the user can select several options (Ctrl/Cmd-click on desktop). The `value` prop must then be an **array** of strings, and `e.target.value` is no longer enough — it returns only the first selected value. Read every selected option instead:

```jsx title="Skills.jsx"
function Skills() {
  const [skills, setSkills] = useState(['react']);

  function handleChange(e) {
    const chosen = Array.from(e.target.selectedOptions, (option) => option.value);
    setSkills(chosen);
  }

  return (
    <label>
      Skills (hold Ctrl or Cmd)
      <select multiple size={4} value={skills} onChange={handleChange}>
        <option value="react">React</option>
        <option value="css">CSS</option>
        <option value="node">Node</option>
        <option value="sql">SQL</option>
      </select>
      <p>{skills.join(', ') || 'none'}</p>
    </label>
  );
}

function App() {
  return <Skills />;
}
```

`selectedOptions` is a live `HTMLCollection`; `Array.from` with a mapping function turns it into a plain array of values. Passing a string instead of an array to a multiple select produces a React warning. Native multi-selects are hard to use on desktop (users do not know about Ctrl-click), so for short lists a group of checkboxes ([[b4-checkboxes]]) is usually the better UI.

### Grouping and long lists

`<optgroup label="Europe">` groups options visually and for screen readers. A native select can hold hundreds of options efficiently, but it cannot search or show rich content; a custom combobox can, at the cost of having to build keyboard and screen-reader support yourself ([[b4-accessible-widgets]]). Prefer the native element until you need what it cannot do.

## Checkboxes {#b4-checkboxes}

A **checkbox** is an on/off control: `<input type="checkbox">`. Its state is a boolean, and in React you control it with the **`checked`** prop and read `e.target.checked` in `onChange`. This is the most common control bug in React forms: a checkbox also has a `value` attribute, but that is the *string it submits when checked*, not whether it is checked.

```jsx title="Terms.jsx"
function Terms() {
  const [accepted, setAccepted] = useState(false);
  const [newsletter, setNewsletter] = useState(true);

  return (
    <form onSubmit={(e) => e.preventDefault()}>
      <label>
        <input type="checkbox" checked={accepted} onChange={(e) => setAccepted(e.target.checked)} />
        I accept the terms
      </label>
      <label>
        <input
          type="checkbox"
          checked={newsletter}
          onChange={(e) => setNewsletter(e.target.checked)}
        />
        Send me the newsletter
      </label>
      <button disabled={!accepted}>Create account</button>
    </form>
  );
}

function App() {
  return <Terms />;
}
```

If you wrote `value={accepted}` and read `e.target.value`, the box would never appear ticked by your state and you would receive the string `"on"` every time. The `label` wrapping the input makes the text clickable and gives the checkbox its accessible name.

### A group of checkboxes as an array

When several checkboxes answer one question ("Which topics interest you?"), store the selected values in an **array** and add or remove on change:

```jsx title="Topics.jsx"
const TOPICS = ['React', 'CSS', 'Testing', 'Performance'];

function Topics() {
  const [selected, setSelected] = useState(['React']);

  function toggle(topic, isChecked) {
    setSelected((prev) =>
      isChecked ? [...prev, topic] : prev.filter((t) => t !== topic),
    );
  }

  const allChecked = selected.length === TOPICS.length;

  return (
    <fieldset>
      <legend>Topics</legend>
      <label>
        <input
          type="checkbox"
          checked={allChecked}
          ref={(el) => {
            // indeterminate exists only as a DOM property, so set it through a ref
            if (el) el.indeterminate = selected.length > 0 && !allChecked;
          }}
          onChange={(e) => setSelected(e.target.checked ? [...TOPICS] : [])}
        />
        All
      </label>
      {TOPICS.map((topic) => (
        <label key={topic}>
          <input
            type="checkbox"
            name="topics"
            value={topic}
            checked={selected.includes(topic)}
            onChange={(e) => toggle(topic, e.target.checked)}
          />
          {topic}
        </label>
      ))}
      <p>{selected.join(', ') || 'none'}</p>
    </fieldset>
  );
}

function App() {
  return <Topics />;
}
```

Each box is checked when its topic is in the array, so the array is the single source of truth. The "All" box shows the third visual state, **indeterminate** (a dash), when some but not all topics are selected. There is no HTML attribute for indeterminate, only a DOM property, which is why it is set through a callback ref. `<fieldset>` and `<legend>` group the boxes and give the group a name that screen readers announce.

### Checkboxes and FormData

When a form is submitted, an unchecked checkbox sends **nothing**, and a checked one sends its `value` (or `"on"` if it has none). So in an uncontrolled form read a single checkbox as `formData.get('newsletter') !== null` or `=== 'on'`, and a group with `formData.getAll('topics')`. A server that expects `newsletter=false` will never receive it; it must treat a missing key as false. Uncontrolled checkboxes take their initial state from `defaultChecked`.

## Radio Buttons {#b4-radio-buttons}

**Radio buttons** let the user pick exactly one option from a small set. Several `<input type="radio">` elements that share the same `name` form one group, and the browser ensures only one in the group is selected. In React you store the selected option's value as a single string, and mark each radio `checked={value === thisOption}`.

```jsx title="Shipping.jsx"
const OPTIONS = [
  { value: 'standard', label: 'Standard (3–5 days)', price: 0 },
  { value: 'express', label: 'Express (1–2 days)', price: 9 },
  { value: 'pickup', label: 'Pick up in store', price: 0 },
];

function Shipping() {
  const [method, setMethod] = useState('standard');
  const price = OPTIONS.find((o) => o.value === method).price;

  return (
    <fieldset>
      <legend>Delivery</legend>
      {OPTIONS.map((o) => (
        <label key={o.value} style={{ display: 'block' }}>
          <input
            type="radio"
            name="shipping"
            value={o.value}
            checked={method === o.value}
            onChange={(e) => setMethod(e.target.value)}
          />
          {o.label}
        </label>
      ))}
      <p>Delivery cost: ${price}</p>
    </fieldset>
  );
}

function App() {
  return <Shipping />;
}
```

Notice the split of responsibilities. Each radio's `value` is a fixed string that identifies it; `checked` is computed from state; and `onChange` reads `e.target.value` (not `checked`), because a radio's change event fires only when it **becomes** selected — it never fires for the one being deselected. That one-directional event is why storing a boolean per radio does not work: you would never hear about the radio that turned off.

### Why the shared `name` matters

`name` does three jobs: it groups the radios so the browser deselects the others, it lets arrow keys move between options in the group (Tab enters the group, arrows choose), and it is the key under which the selected value is submitted. If two separate groups on the same page reuse a name, they behave as one group. When a component can appear more than once, generate a unique name with [[b4-useid]].

### Radio versus select versus checkbox

Use radios for two to about five mutually exclusive options that the user benefits from seeing side by side. Use a select when there are many options or space is tight. Use a single checkbox, not a yes/no radio pair, for an independent on/off setting — but use radios when "neither" must be a distinct, unchosen state that the user has to resolve, because a group can start with nothing selected (`useState('')`) whereas a checkbox is always either on or off. Uncontrolled radios take their initial selection from `defaultChecked` on one of them.

## Multiple Inputs {#b4-multiple-inputs}

**Managing multiple inputs** means keeping many fields of different types in one piece of state with one change handler, rather than writing a `useState` and a handler per field. The trick is to let each element describe itself: its `name` says which key in state to update, and its `type` says whether to read `value` or `checked`.

The handler logic is ordinary JavaScript, so you can see it work without React:

```js title="updateField.mjs"
function updateField(values, event) {
  const { name, type, value, checked } = event.target;
  return { ...values, [name]: type === 'checkbox' ? checked : value };
}

let values = { name: '', plan: 'free', newsletter: false };
values = updateField(values, { target: { name: 'name', type: 'text', value: 'Ada' } });
values = updateField(values, {
  target: { name: 'newsletter', type: 'checkbox', value: 'on', checked: true },
});
values = updateField(values, { target: { name: 'plan', type: 'radio', value: 'pro' } });
console.log(values);
```

```output
{ name: 'Ada', plan: 'pro', newsletter: true }
```

The fake event objects stand in for what the browser passes. A text input and a radio both contribute `value`; the checkbox contributes `checked`, and its `"on"` value is ignored. The computed key `[name]` means the same function serves every field. Now the real form:

```jsx title="SettingsForm.jsx"
const initialValues = {
  displayName: '',
  bio: '',
  language: 'en',
  theme: 'system',
  emailAlerts: true,
};

function SettingsForm() {
  const [values, setValues] = useState(initialValues);

  function handleChange(e) {
    const { name, type, value, checked } = e.target;
    setValues((prev) => ({ ...prev, [name]: type === 'checkbox' ? checked : value }));
  }

  return (
    <form onSubmit={(e) => { e.preventDefault(); console.log(values); }}>
      <input name="displayName" value={values.displayName} onChange={handleChange} />
      <textarea name="bio" value={values.bio} onChange={handleChange} />
      <select name="language" value={values.language} onChange={handleChange}>
        <option value="en">English</option>
        <option value="de">Deutsch</option>
      </select>
      {['light', 'dark', 'system'].map((t) => (
        <label key={t}>
          <input type="radio" name="theme" value={t}
            checked={values.theme === t} onChange={handleChange} />
          {t}
        </label>
      ))}
      <label>
        <input type="checkbox" name="emailAlerts"
          checked={values.emailAlerts} onChange={handleChange} />
        Email alerts
      </label>
      <button type="button" onClick={() => setValues(initialValues)}>Reset</button>
      <button>Save</button>
      <pre>{JSON.stringify(values, null, 2)}</pre>
    </form>
  );
}

function App() {
  return <SettingsForm />;
}
```

Five control types share one handler. The **Reset** button has `type="button"`; without it, a button inside a form defaults to `type="submit"` and would submit the form. Resetting is just setting state back to the initial object, which is one of the main conveniences of keeping everything in one place. Note that the `name` attribute now does two jobs — it is the state key and the key under which the field would be submitted — so keep the names identical to the state keys.

### Where one generic handler stops being enough

The generic handler covers strings and booleans. It needs extending for **checkbox groups** (an array, as in [[b4-checkboxes]]), **number fields** (keep the raw string, parse on submit), **multi-selects** (read `selectedOptions`) and **nested data** such as `address.city`. For nested data you can split the name on `.` and copy each level, but at that point a reducer ([[b4-usereducer]]) or a form library ([[b4-form-libraries]]) usually reads more clearly. Dynamic lists of fields — "add another phone number" — need a stable `key` per row (not the array index) so React keeps each row's DOM input attached to the right data when rows are removed; see [[b4-keys]].

Remember too that one state object means **every keystroke re-renders every field** in the form. That is fine for a settings page, and the reason [[b4-form-state-architecture]] exists for larger forms.

## Common mistakes

> [!MISTAKE] Controlling a checkbox with `value`
> `value={isOn}` and `e.target.value` give you the string `"on"` and a box that never reflects state. Checkboxes and radios use `checked`; read `e.target.checked` for a checkbox and `e.target.value` for a radio.

- **Storing `Number(e.target.value)` for a number input.** The field can no longer be emptied. Store the string; parse when needed.
- **A select whose state matches no option.** The browser shows the first option while state is `''`. Add a `value=""` placeholder or start with a real option.
- **`e.target.value` on a multiple select.** Returns only the first selection. Use `selectedOptions`.
- **Children in a `<textarea>`.** Use `value` or `defaultValue`.
- **Radio groups without a shared `name`, or two groups with the same one.** Arrow-key navigation and exclusivity break. Use `useId` for reusable components.
- **Buttons with no `type` inside forms.** They submit. Give non-submit buttons `type="button"`.
- **Expecting unchecked checkboxes in `FormData`.** They are absent; treat absent as false.

## Interview perspective

**"How do you control a checkbox in React, and why is it different from a text input?"** Mention `checked`/`e.target.checked`, that `value` is the submitted string, and that this mirrors the DOM, where `checked` is a separate property from `value`.

**"Write one change handler for a form with text inputs and checkboxes."** Destructure `name`, `type`, `value`, `checked`; use a computed key and a functional state update; explain why the object must be copied.

**Follow-up: "Why does my number input show 0 when the user clears it?"** Because the code stored `Number('')`, which is `0`, and the controlled field re-displays state. Storing the raw string fixes it.

```quiz
Q: A radio group stores a boolean per radio and updates it in `onChange` using `e.target.checked`. Selecting option B after option A leaves both A and B marked true in state. Why?
- [ ] React batches the two updates and loses one
- [x] A radio only fires `change` when it becomes selected, so A never reports being turned off
- [ ] `e.target.checked` is always `false` for radios
- [ ] Radios need `defaultChecked` instead of `checked`
> The browser deselects A silently; only B fires a change event. Storing one string for the whole group (`checked={value === option}`) avoids needing an event for the deselected radio.
```

```quiz
Q: What does `e.target.value` return in the `onChange` of an `<input type="number">` when the user has typed `42`?
- [ ] The number `42`
- [x] The string `"42"`
- [ ] `NaN` until the field loses focus
- [ ] An object with `value` and `valueAsNumber`
> Every input's `value` property is a string, whatever its `type`. `valueAsNumber` gives a number (or `NaN` when empty), but the usual React pattern is to store the string and parse it when needed.
```

## Practice

1. Build a pizza order form: size (radio), crust (select with a placeholder), toppings (checkbox group with an "All" box), notes (textarea with a 200-character counter), quantity (number stored as a string).
2. Convert exercise 1 to use one `values` object and one generic handler; list which fields needed special handling.
3. Add an "add another guest" list where each guest row has a name input and a remove button. Remove a middle row and confirm the remaining inputs keep the right text.
4. Make the exercise 1 form uncontrolled and read it with `FormData`. Write down how you read each control type.

## Quick revision {#quick-revision}

- Text inputs, textareas, selects: `value` + `onChange`, read `e.target.value`; uncontrolled uses `defaultValue`.
- All values are strings, including `type="number"`; store the raw string, parse later.
- Textarea: `value` prop, not children; render newlines with `white-space: pre-wrap`.
- Select: `value` on `<select>`; add a `value=""` placeholder or start with a real option; option values are strings.
- Multiple select: `value` is an array; read `Array.from(e.target.selectedOptions, o => o.value)`.
- Checkbox: `checked` + `e.target.checked`; `value` is only the submitted string (`"on"` by default); unchecked boxes are absent from `FormData`.
- Checkbox group: array in state; `includes` to check, spread/`filter` to toggle; `indeterminate` via ref.
- Radio: shared `name`; one string in state; `checked={state === value}`; read `e.target.value`; change fires only on selection.
- One generic handler: `{ name, type, value, checked }` + computed key; buttons inside forms need `type="button"` unless they submit.

## Key takeaways {#key-takeaways}

- React unifies text inputs, textareas and selects behind `value` and `onChange`, but checkboxes and radios use `checked`.
- Every control produces strings; conversion to numbers and booleans is your job and is safest at the edges.
- A multi-option question maps to an array (checkbox group, multi-select) or a single string (radio group, select).
- One generic handler keyed by `name` scales a form to many fields; nested data, dynamic rows and large forms are where reducers or libraries take over.
- Native controls give accessibility and keyboard support for free; use `<label>`, `<fieldset>` and `<legend>` and replace them only when you must.
