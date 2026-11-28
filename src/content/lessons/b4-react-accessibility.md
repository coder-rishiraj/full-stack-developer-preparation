---
summary: React renders ordinary DOM, so an accessible React app is one whose rendered HTML, focus behaviour and announcements work for keyboard and assistive-technology users. You will learn how to choose semantic elements in components, label forms, handle the keyboard, use ARIA correctly, build modals and custom widgets, use useId, announce route changes, and test all of it.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how React's output becomes the accessibility tree and why semantic elements beat div-based components
  - Implement labelled, error-announcing forms using htmlFor, useId and aria-describedby
  - Design keyboard behaviour for custom widgets using roving tabindex and correct key handling
  - Build an accessible modal with focus moved in, trapped, and restored on close
  - Manage focus and announcements on client-side route changes
  - Choose which accessibility checks to automate and which must stay manual
---

## Introduction

A sighted mouse user sees a button, points at it and clicks. A screen-reader user hears "Save, button" and presses Enter. A keyboard-only user presses Tab until a focus ring lands on it and presses Space. A voice-control user says "click Save". All four are using the same page, and all four depend on the same thing: the browser must know that this element is a button called "Save" that can receive focus and be activated.

**Accessibility** (often shortened to a11y — "a", eleven letters, "y") is the practice of building interfaces that people with disabilities can perceive, operate and understand. It covers blind and low-vision users with screen readers or magnifiers, people who cannot use a mouse, people with tremors who use switches, deaf users who need captions, and people with cognitive disabilities who need predictable behaviour. The Web Content Accessibility Guidelines (WCAG), currently version 2.2, are the standard most laws and contracts refer to.

React does not have its own accessibility system. A component returns JSX, React turns it into DOM elements, and the browser builds the **accessibility tree** from that DOM — the same way it does for a hand-written HTML page (see [[b3-accessibility-tree]]). So the rule is simple to say: an accessible React app is one whose *rendered DOM* is accessible. The difficulty is that React makes some inaccessible patterns very easy. A `<div onClick>` looks like a button and works with a mouse, so nobody notices it is broken until a keyboard user tries it. Client-side routing swaps the page without telling screen readers anything happened. A modal rendered through a portal can leave focus stranded behind it.

This lesson goes through each of those problems in the order you meet them when building a real app: semantic components, forms, keyboard handling, ARIA, modals, custom widgets, generating IDs with `useId`, route changes, and finally testing.

## Before you start

- [[b5-semantic-html]] — which HTML elements exist and what each one means. This lesson assumes you know `<button>`, `<nav>`, `<main>`, `<label>` and headings.
- [[b3-accessibility-tree]] — how the browser exposes role, name and state to assistive technology.
- [[b4-refs]] — `useRef` and attaching a ref to a DOM node; focus management needs it.
- [[b4-react-events]] — React's event handlers (`onClick`, `onKeyDown`) and the event object.
- [[b4-portals]] — rendering outside the parent DOM node, used for modals.

## The intuition

Think of the accessibility tree as a spoken description of your page that the browser keeps up to date. For every meaningful node it records three things: a **role** (what kind of thing it is — button, link, checkbox, heading), a **name** (what it is called — "Save", "Email address") and **states and properties** (checked, expanded, disabled, invalid). A screen reader reads that description aloud and lets the user act on it.

When you write `<button>Save</button>`, the browser fills in all three for you: role button, name "Save", focusable, activated by Enter and Space. When you write `<div className="btn" onClick={save}>Save</div>`, the description says "Save" as plain text. No role, not focusable, no keyboard activation. The visual result is identical; the description is not.

Almost every technique in this lesson is a way of making sure that description is correct: native elements fill it in automatically, labels supply names, ARIA attributes patch it when no native element fits, and focus management controls *where* in the description the user currently is.

## Semantic components {#b4-semantic-components}

A **semantic component** is a React component whose rendered HTML uses the element that matches its meaning — a `<button>` for actions, an `<a href>` for navigation, `<ul>`/`<li>` for lists, headings for section titles, landmarks such as `<nav>` and `<main>` for page regions. The component can have any name and any styling; what matters is what ends up in the DOM.

### Why native elements win

A native `<button>` gives you, for free:

- the `button` role and a name from its text content;
- a place in the Tab order;
- activation on click, on Enter (on key down) and on Space (on key up);
- a `disabled` state that removes it from the Tab order and blocks clicks;
- form submission when it sits inside a `<form>` (its default `type` is `submit`).

Rebuilding that on a `<div>` takes `role="button"`, `tabIndex={0}`, an `onKeyDown` handler for Enter and Space, `aria-disabled` handling and focus styles — and the result is still subtly different from the real thing (for example, it does not participate in forms). The first rule of ARIA, in the W3C's own words, is to use a native element with the semantics you need instead of re-purposing an element and adding a role.

```jsx title="Button.jsx"
function Button({ variant = 'primary', type = 'button', ...props }) {
  // A real <button>: role, focus, Enter/Space and disabled all come from the browser.
  // type defaults to "button" so it does not submit a surrounding form by accident.
  return <button type={type} className={`btn btn-${variant}`} {...props} />;
}

function App() {
  const [count, setCount] = useState(0);
  return (
    <main>
      <h1>Semantic button</h1>
      <Button onClick={() => setCount((c) => c + 1)}>Add one</Button>
      <p>Count: {count}</p>
    </main>
  );
}
```

The design-system component spreads remaining props onto the native element, so callers can pass `disabled`, `aria-*` attributes and event handlers without the component having to know about each one. Defaulting `type` to `"button"` fixes a classic bug: a plain `<button>` inside a `<form>` is a submit button, so an "Add row" button would submit the form.

### Button or link?

The distinction is about what happens, not how it looks. A **link** navigates somewhere — it changes the URL, can be opened in a new tab, can be bookmarked. A **button** performs an action on the current page — saving, opening a menu, toggling a theme. Screen-reader users rely on this: they can pull up a list of all links on a page, and they expect pressing Enter on a link to go somewhere.

Router links (`<Link to="/settings">` in React Router) render a real `<a href>`, so they are correct. The common bug is `<button onClick={() => navigate('/settings')}>`: it works, but it cannot be middle-clicked or opened in a new tab, and it is announced as a button. The opposite bug is `<a href="#" onClick={openMenu}>`, which is announced as a link but does not navigate. If something must look like a link but act like a button, style a `<button>`.

### Landmarks and headings

Screen-reader users navigate by **landmarks** (regions) and **headings** far more than by tabbing. A layout component is the natural place to get these right once:

```jsx title="Layout.jsx"
function Layout({ children }) {
  return (
    <>
      <header>
        <nav aria-label="Main">
          <a href="/">Home</a> <a href="/orders">Orders</a>
        </nav>
      </header>
      <main>{children}</main>
      <footer>© Example Ltd</footer>
    </>
  );
}

function App() {
  return (
    <Layout>
      <h1>Orders</h1>
      <h2>Open</h2>
      <p>No open orders.</p>
    </Layout>
  );
}
```

`<header>`, `<nav>`, `<main>` and `<footer>` map to the banner, navigation, main and contentinfo landmarks (header and footer only count as banner/contentinfo when they are not nested inside an `<article>`, `<section>` or similar). The `aria-label` distinguishes this navigation from any other `<nav>` on the page. There should be exactly one `<main>`. Headings should form an outline — one `<h1>` per page, then `<h2>` sections — rather than being chosen for their font size; use CSS for size.

Reusable components cannot always know their heading level. A `Card` used both at the top of a page and inside a section needs a configurable level, for example an `as` prop or a `headingLevel` prop, instead of a hard-coded `<h3>`.

### Fragments keep the structure valid

Some HTML elements require specific children: `<ul>` may only contain `<li>`, `<table>` needs rows, `<dl>` needs `<dt>`/`<dd>`. A component that wraps its output in an extra `<div>` breaks that structure, and screen readers may stop announcing "list, 3 items". Return a **Fragment** (`<>...</>`) when a component's output must sit directly inside such a parent.

```jsx title="DefinitionList.jsx"
function Term({ term, definition }) {
  // A <div> wrapper here would sit between <dl> and <dt>, which HTML does not allow.
  return (
    <>
      <dt>{term}</dt>
      <dd>{definition}</dd>
    </>
  );
}

function App() {
  return (
    <dl>
      <Term term="SSR" definition="HTML rendered on the server per request" />
      <Term term="SSG" definition="HTML rendered at build time" />
    </dl>
  );
}
```

> [!MISTAKE] Styling away the semantics
> `list-style: none` on a `<ul>` makes Safari with VoiceOver stop announcing it as a list (a deliberate WebKit heuristic). If the list semantics matter, add `role="list"` to the `<ul>`. This is one of the few places where a redundant-looking role is useful.

## Accessible forms and labels {#b4-accessible-forms}

An **accessible form** is one where every control has a programmatic name, required fields and formats are stated before the user types, errors are announced and connected to the field they belong to, and the whole thing works from the keyboard. Forms are where inaccessible apps fail most visibly, because a field with no name is announced only as "edit text" — the user has no idea what to type.

### Labels: the name of a control

The **accessible name** of an input normally comes from a `<label>`. There are two ways to connect them. Wrapping (`<label>Email <input /></label>`) needs no IDs. Pointing (`<label htmlFor="email">` plus `<input id="email">`) lets the label sit anywhere. In JSX the attribute is `htmlFor`, because `for` is a reserved word in JavaScript; React renders it as `for`.

A `placeholder` is not a label. It disappears when the user types, its contrast is usually too low, and while browsers may use it as a fallback name, users with memory or cognitive disabilities lose the instruction the moment they start. Use a visible label, and use the placeholder only for an example format if at all.

### Descriptions and errors

A label says *what* the field is. Extra help ("At least 12 characters") and error messages are **descriptions**, connected with `aria-describedby`, which takes one or more element IDs separated by spaces. A screen reader reads the name, then the role, then the description when the field gets focus. `aria-invalid="true"` marks the field as having an error.

```jsx title="SignupForm.jsx"
function TextField({ label, hint, error, ...inputProps }) {
  const id = useId();
  const hintId = `${id}-hint`;
  const errorId = `${id}-error`;
  // Only reference IDs that exist; a dangling ID in aria-describedby is ignored at best.
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(' ');

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {hint && <p id={hintId}>{hint}</p>}
      <input
        id={id}
        aria-describedby={describedBy || undefined}
        aria-invalid={error ? true : undefined}
        {...inputProps}
      />
      {error && <p id={errorId} className="error">{error}</p>}
    </div>
  );
}

function App() {
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');

  function handleSubmit(e) {
    e.preventDefault();
    setError(password.length < 12 ? 'Password is too short.' : '');
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      <TextField
        label="Password"
        type="password"
        hint="At least 12 characters."
        error={error}
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        required
      />
      <button type="submit">Create account</button>
    </form>
  );
}
```

Walk through what a screen reader user experiences. Tabbing into the field announces something like "Password, secure edit text, required, At least 12 characters". After a failed submit, the field is marked invalid and its description includes "Password is too short." Two details matter. First, `aria-invalid` is set to `undefined` rather than `false` when there is no error, so React omits the attribute entirely. Second, the error text is visible on screen as well — an error that only screen readers hear, or only sighted users see, fails half the audience.

`useId` generates the IDs; it is covered properly in [[b4-useid-accessibility|its own section]]. The point here is that a reusable field component must never hard-code `id="password"`: render two of them and the page has duplicate IDs, so the second label points at the first input.

### Announcing errors on submit

On submit, a sighted user sees the red text appear. A screen-reader user whose focus is still on the submit button hears nothing. Two common fixes:

1. **Move focus to the first invalid field** after a failed submit. The user lands on it and hears its name and error. This is the simplest and works well for short forms.
2. **Show an error summary** at the top of the form — a heading such as "There are 2 problems" followed by links to each field — and move focus to the summary. This is the pattern the UK government design system uses for long forms.

```jsx title="FocusFirstError.jsx"
function App() {
  const emailRef = useRef(null);
  const [error, setError] = useState('');

  function handleSubmit(e) {
    e.preventDefault();
    const value = emailRef.current.value;
    if (!value.includes('@')) {
      setError('Enter an email address like name@example.com.');
      emailRef.current.focus(); // the user hears the field and its error
      return;
    }
    setError('');
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      <label htmlFor="email">Email</label>
      <input
        id="email"
        ref={emailRef}
        type="email"
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? 'email-error' : undefined}
      />
      {error && <p id="email-error">{error}</p>}
      <button type="submit">Subscribe</button>
    </form>
  );
}
```

`noValidate` turns off the browser's built-in validation bubbles so the app's own messages are shown consistently. Native validation is reasonably accessible, but its messages cannot be styled and differ between browsers, which is why most design systems replace it. If you keep it, `required` and `type="email"` still help: `required` is announced as "required" either way. (This example uses a fixed ID for brevity because the form appears once; a reusable field should use `useId`.)

### Groups of controls

Radio buttons and related checkboxes need a group name as well as individual names. "Yes" and "No" mean nothing without the question. Wrap them in `<fieldset>` with a `<legend>`; screen readers announce the legend when focus enters the group.

```jsx title="DeliveryChoice.jsx"
function App() {
  const [speed, setSpeed] = useState('standard');
  return (
    <fieldset>
      <legend>Delivery speed</legend>
      {['standard', 'express'].map((value) => (
        <label key={value}>
          <input
            type="radio"
            name="speed"
            value={value}
            checked={speed === value}
            onChange={(e) => setSpeed(e.target.value)}
          />
          {value === 'standard' ? 'Standard (3–5 days)' : 'Express (next day)'}
        </label>
      ))}
      <p>Selected: {speed}</p>
    </fieldset>
  );
}
```

Native radios with a shared `name` also give you arrow-key movement inside the group for free — a behaviour you would otherwise have to build (see [[b4-keyboard-interactions]]). For the general mechanics of controlled inputs, see [[b4-controlled-forms]]; for HTML form semantics without React, see [[b5-accessible-html-forms]].

> [!TIP] Autocomplete helps everyone
> `autoComplete="email"`, `"name"`, `"street-address"`, `"one-time-code"` and similar tokens let browsers and password managers fill fields. WCAG 2.1 added a success criterion (1.3.5 Identify Input Purpose) for exactly this, because typing is slow and error-prone for many disabled users.

## Keyboard interactions {#b4-keyboard-interactions}

**Keyboard accessibility** means every action a mouse user can take is also possible with the keyboard alone, focus is always visible, and focus moves in a logical order. It matters well beyond blind users: people with motor impairments, power users, and anyone using a switch device or voice control (which generates keyboard-like events) depend on it.

### The Tab order

The browser keeps a **sequential focus order**: the elements that Tab and Shift+Tab move between. Links with `href`, buttons, inputs, selects and textareas are in it by default. The order follows the DOM, not the visual layout — so if CSS (flex `order`, absolute positioning, grid placement) moves things around visually, keyboard users experience a different order from what they see. Keep DOM order and visual order the same.

`tabIndex` controls membership:

| Value | Effect |
|---|---|
| not set | Native interactive elements are focusable; others are not |
| `tabIndex={0}` | Adds the element to the Tab order, in DOM position |
| `tabIndex={-1}` | Focusable with `element.focus()`, but skipped by Tab |
| positive (`1`, `2`…) | Jumps ahead of everything else — avoid; it breaks the natural order |

`tabIndex={-1}` is the tool for **programmatic focus**: headings you move focus to after navigation, a dialog container, the inactive items of a roving-tabindex widget.

### Activation keys

When you must make a non-native element interactive, match the native key behaviour. Buttons activate on Enter and Space; links activate on Enter only. In React, handle `onKeyDown` and check `event.key`, which holds a readable value such as `"Enter"`, `" "` (a single space), `"ArrowDown"`, `"Escape"`, `"Home"` or `"End"`. The older `keyCode` property is deprecated.

```jsx title="DivButton.jsx"
// Shown to explain what a native <button> does for you. Prefer <button> in real code.
function DivButton({ onPress, children }) {
  function handleKeyDown(e) {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault(); // stop Space from scrolling the page
      onPress();
    }
  }
  return (
    <div role="button" tabIndex={0} onClick={onPress} onKeyDown={handleKeyDown}>
      {children}
    </div>
  );
}

function App() {
  const [n, setN] = useState(0);
  return (
    <>
      <DivButton onPress={() => setN(n + 1)}>Pressed {n} times</DivButton>
      <p>Tab to the box and press Enter or Space.</p>
    </>
  );
}
```

Three additions were needed — a role, a Tab stop and a key handler — and the result still activates on Space key down, where a real button waits for key up (so a user can cancel by moving off before releasing). This is why the advice is to use `<button>`.

### Roving tabindex

Composite widgets — toolbars, tab lists, menus, radio groups, grids — should be a **single Tab stop**. Tab moves into the widget and out again; arrow keys move between items inside it. A toolbar with twelve buttons that each take a Tab press is exhausting.

The standard technique is **roving tabindex**: exactly one item has `tabIndex={0}` (the "current" one) and all others have `tabIndex={-1}`. Arrow keys change which item is current and call `.focus()` on it. Because the current item keeps `tabIndex={0}`, tabbing away and back returns to where the user was.

```jsx title="Toolbar.jsx"
const tools = ['Bold', 'Italic', 'Underline', 'Strike'];

function Toolbar() {
  const [active, setActive] = useState(0);
  const refs = useRef([]);

  function move(next) {
    const index = (next + tools.length) % tools.length; // wrap at both ends
    setActive(index);
    refs.current[index].focus();
  }

  function handleKeyDown(e) {
    const keys = {
      ArrowRight: active + 1,
      ArrowLeft: active - 1,
      Home: 0,
      End: tools.length - 1,
    };
    if (e.key in keys) {
      e.preventDefault();
      move(keys[e.key]);
    }
  }

  return (
    <div role="toolbar" aria-label="Formatting" onKeyDown={handleKeyDown}>
      {tools.map((tool, i) => (
        <button
          key={tool}
          ref={(el) => (refs.current[i] = el)}
          tabIndex={i === active ? 0 : -1}
          onClick={() => setActive(i)}
        >
          {tool}
        </button>
      ))}
    </div>
  );
}

function App() {
  return (
    <>
      <button>Before</button>
      <Toolbar />
      <button>After</button>
    </>
  );
}
```

Trace it from the keyboard. Tab from "Before" lands on "Bold", the only item with `tabIndex={0}`. ArrowRight twice: `active` becomes 2 and focus moves to "Underline". Tab now goes to "After", skipping the other tools. Shift+Tab returns to "Underline", because it is the item holding `tabIndex={0}`. The `keydown` listener sits on the toolbar container, relying on event bubbling (see [[b4-event-propagation]]), so one handler serves every button.

Note that `.focus()` is called inside the event handler, not in an effect. Focus is a side effect caused by a user event, so the handler is the right place (see [[b4-events-vs-effects]]). The ref callback stores each button's DOM node in an array; that is the pattern from [[b4-callback-refs]].

The alternative to roving tabindex is `aria-activedescendant`: DOM focus stays on the container (or a text input, as in a combobox) and an attribute points at the ID of the visually highlighted item. It suits comboboxes where typing must continue in the input while arrows move through suggestions.

### Visible focus

Removing the focus outline (`outline: none`) with nothing to replace it makes the page unusable from the keyboard: the user cannot see where they are. Use `:focus-visible`, which browsers apply when focus came from the keyboard (or when the element always needs it, like text inputs) and not after a mouse click — see [[b5-focus-styles]] and [[b3-focus-visible]]. WCAG 2.2 also added 2.4.11 Focus Not Obscured: a sticky header or cookie banner must not completely cover the focused element.

## ARIA in React {#b4-aria-react}

**ARIA** (Accessible Rich Internet Applications) is a W3C specification of HTML attributes that change what the accessibility tree says about an element: its role (`role="tab"`), its properties (`aria-label`, `aria-controls`) and its states (`aria-expanded`, `aria-selected`). ARIA changes only the *description* — it adds no behaviour. `role="button"` does not make a `div` focusable or respond to Enter; you still write that code. For HTML-level detail, see [[b5-aria]] and [[b5-aria-when-not]].

### How ARIA looks in JSX

React passes `aria-*` and `data-*` attributes through exactly as written, in **kebab-case** — this is the one place JSX does not camelCase attribute names. `role` is also written as-is.

```jsx title="AriaBasics.jsx"
function App() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button aria-expanded={open} aria-controls="faq-1" onClick={() => setOpen(!open)}>
        What is your refund policy?
      </button>
      <div id="faq-1" hidden={!open}>
        Refunds are available within 30 days.
      </div>
    </>
  );
}
```

React converts the boolean `open` to the string `"true"` or `"false"` in the DOM, which is what ARIA expects for `aria-expanded`. Passing `undefined` (or `null`) removes the attribute. This difference matters: for `aria-expanded`, `"false"` means "this is a collapsible control that is currently collapsed", while a missing attribute means "this control does not expand at all". Use `false` when the state exists and is off, and `undefined` when the state does not apply.

The `hidden` attribute removes the panel from both display and the accessibility tree. `aria-controls` names the element the button controls; support for it in screen readers is limited, so treat it as a hint, not something users can rely on.

### Naming: aria-label and aria-labelledby

When there is no visible text — an icon button, a search field with only a magnifier icon — supply a name:

- `aria-label="Close"` gives a literal string as the name.
- `aria-labelledby="id1 id2"` builds the name from the text of other elements. It takes priority over everything else, including `aria-label` and `<label>`.

Prefer visible text when possible, because voice-control users say what they see ("click Close"). If an icon button has a tooltip, the tooltip text and the accessible name should match.

```jsx title="IconButton.jsx"
function IconButton({ label, children, ...props }) {
  return (
    <button aria-label={label} {...props}>
      {/* The svg is decoration; the name comes from aria-label. */}
      <span aria-hidden="true">{children}</span>
    </button>
  );
}

function App() {
  return <IconButton label="Close dialog" onClick={() => alert('closed')}>✕</IconButton>;
}
```

`aria-hidden="true"` removes an element and its children from the accessibility tree while leaving it visible. It is right for decorative icons whose meaning is already in the name. It is dangerous on anything focusable: a focusable element inside `aria-hidden` can still receive focus but has nothing to announce.

### Live regions: announcing changes

Screen readers announce what has focus. Changes elsewhere — "Saved", "3 results", "Item added to cart" — go unannounced unless they happen inside a **live region**. `aria-live="polite"` announces changes when the user is idle; `aria-live="assertive"` interrupts. `role="status"` is a polite live region; `role="alert"` is an assertive one.

The catch for React developers: **the live region must already be in the DOM before its content changes**. Many screen readers watch existing live regions for changes; a region that is mounted together with its text is often not announced. So render the container always and change only its contents.

```jsx title="LiveStatus.jsx"
function App() {
  const [message, setMessage] = useState('');

  function save() {
    setMessage('');
    // Clearing first, then setting, makes repeated identical messages announce again.
    setTimeout(() => setMessage('Draft saved'), 100);
  }

  return (
    <>
      <button onClick={save}>Save draft</button>
      {/* Always mounted; only its text changes. */}
      <p role="status">{message}</p>
    </>
  );
}
```

The clear-then-set step works around the fact that setting the same text twice is not a change. The 100 ms delay is a heuristic, not a guarantee — exact behaviour differs between screen readers, and this example has not been run against one here. Use `assertive`/`role="alert"` only for urgent, time-sensitive messages; interrupting the user for "Saved" is disruptive.

### The rules of ARIA, applied

1. **Use native elements first.** `<button>` beats `role="button"`; `<input type="checkbox">` beats `role="checkbox"`.
2. **Do not change native semantics** unless you must: `<h2 role="tab">` destroys the heading.
3. **Every interactive ARIA role must be keyboard-operable** — you write the handlers.
4. **Do not hide focusable elements** with `aria-hidden` or `role="presentation"`.
5. **Interactive elements need an accessible name.**

A role is also a promise. `role="menu"` tells screen readers to expect arrow keys, Escape and menu items; if you only wanted a dropdown list of links, the role makes the experience worse. Site navigation "menus" are usually best built as a disclosure button that shows a list of links, with no `menu` role at all. WebAIM's yearly survey of the top million home pages has consistently found that pages using ARIA have *more* detected errors on average than pages without it — a sign of how often it is misapplied.

## Accessible modals {#b4-accessible-modals}

A **modal dialog** is a window that sits above the page and blocks interaction with everything behind it until it is closed. For it to be accessible, five things must hold: it is announced as a dialog with a name; focus moves into it when it opens; focus cannot Tab out of it to the page behind; Escape closes it; and when it closes, focus returns to the element that opened it. Getting any one wrong leaves keyboard or screen-reader users lost — typically still focused on the page behind a dialog they cannot see.

### The native way: `<dialog>` with `showModal()`

The HTML `<dialog>` element, opened with `showModal()`, does most of this work. It is supported in all current major browsers (since 2022). When open as a modal, the browser makes the rest of the page **inert** (not focusable, not clickable, hidden from assistive technology), puts the dialog in the top layer above all z-indexes, moves focus inside it, closes it on Escape (firing a `cancel` and then a `close` event), and on close returns focus to the previously focused element.

React has no declarative prop for `showModal()` — the `open` attribute opens a dialog *non-modally*, without inertness. So a React wrapper syncs a prop to the imperative method with an effect and a ref:

```jsx title="Modal.jsx"
function Modal({ open, onClose, title, children }) {
  const ref = useRef(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (open && !dialog.open) dialog.showModal();
    if (!open && dialog.open) dialog.close();
  }, [open]);

  return (
    // onClose fires for Escape and for dialog.close(), so React state stays in sync.
    <dialog ref={ref} aria-labelledby={titleId} onClose={onClose}>
      <h2 id={titleId}>{title}</h2>
      {children}
      <button onClick={onClose}>Close</button>
    </dialog>
  );
}

function App() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button onClick={() => setOpen(true)}>Delete project…</button>
      <Modal open={open} onClose={() => setOpen(false)} title="Delete project?">
        <p>This removes all files. It cannot be undone.</p>
      </Modal>
    </>
  );
}
```

Follow the lifecycle. Clicking the button sets `open` to `true`; after render, the effect calls `showModal()`. The browser moves focus to the first focusable element in the dialog (the Close button here) and the screen reader announces "Delete project?, dialog". Tab cycles among the dialog's controls (and, in some browsers, the browser's own interface) but cannot reach the page behind. Pressing Escape closes the dialog natively; the `close` event fires; React's `onClose` sets `open` to `false`, so state and DOM agree. Focus returns to "Delete project…". The `dialog.open` checks make the effect idempotent, which matters because Strict Mode runs effects twice in development.

`aria-labelledby` pointing at the heading gives the dialog its name. If the dialog's first focusable control is destructive ("Delete"), move initial focus somewhere safer — the `autoFocus` prop on a Cancel button inside a dialog is respected by `showModal()`. For a long dialog, focusing the heading (with `tabIndex={-1}`) lets the user read from the top.

### When you cannot use `<dialog>`

Older design systems build modals from a `div` in a portal. Then you must provide every piece yourself:

- `role="dialog"` and `aria-modal="true"` on the container, plus `aria-labelledby`.
- Move focus in on open (`useEffect` + `.focus()`).
- Trap focus: on Tab from the last focusable element, wrap to the first, and vice versa (see [[b3-focus-trap]]).
- Make the background unreachable. `aria-modal="true"` tells assistive technology to ignore content outside, but it does not stop Tab or clicks. The modern tool is the `inert` attribute on the app root (supported in current browsers since 2023; React 19 accepts `inert` as a boolean prop).
- Close on Escape and restore focus to the opener — store `document.activeElement` when opening and call `.focus()` on it in the cleanup.

That is a lot of edge cases (nested dialogs, focus on iframes, scroll locking), which is why teams either use `<dialog>` or a maintained library such as Radix UI, React Aria or Headless UI rather than writing a trap from scratch. For how portals interact with React's event bubbling, see [[b4-portal-events]].

> [!WARNING] Toasts are not dialogs
> A notification that appears and disappears on its own should not steal focus or trap it. Announce it through a live region (`role="status"`) instead. Moving focus to a toast drops the user's place in their work.

## Accessible custom widgets {#b4-accessible-widgets}

A **custom widget** is an interactive control that HTML does not provide natively — tabs, a combobox with suggestions, a tree view, a menu button, a slider with two thumbs, a data grid. Building one accessibly means implementing three things together: the right ARIA roles and states, the keyboard behaviour users expect for that role, and focus management. The reference for what users expect is the W3C **ARIA Authoring Practices Guide (APG)**, which documents each pattern's roles, states and keys.

### Example: tabs

Tabs are the most common custom widget. The APG pattern is: a container with `role="tablist"`, each tab a `role="tab"` element with `aria-selected` and `aria-controls`, each panel a `role="tabpanel"` with `aria-labelledby` pointing back to its tab. Only the selected tab is in the Tab order (roving tabindex); Left and Right arrows move between tabs; Home and End jump to the ends.

```jsx title="Tabs.jsx"
const sections = [
  { label: 'Overview', body: 'Plan summary and usage.' },
  { label: 'Billing', body: 'Invoices and payment methods.' },
  { label: 'Team', body: 'Members and roles.' },
];

function Tabs() {
  const [selected, setSelected] = useState(0);
  const tabRefs = useRef([]);
  const baseId = useId();

  function select(index) {
    const i = (index + sections.length) % sections.length;
    setSelected(i);
    tabRefs.current[i].focus();
  }

  function onKeyDown(e) {
    const map = { ArrowRight: selected + 1, ArrowLeft: selected - 1,
      Home: 0, End: sections.length - 1 };
    if (e.key in map) {
      e.preventDefault();
      select(map[e.key]);
    }
  }

  return (
    <div>
      <div role="tablist" aria-label="Account" onKeyDown={onKeyDown}>
        {sections.map((s, i) => (
          <button
            key={s.label}
            ref={(el) => (tabRefs.current[i] = el)}
            role="tab"
            id={`${baseId}-tab-${i}`}
            aria-selected={i === selected}
            aria-controls={`${baseId}-panel-${i}`}
            tabIndex={i === selected ? 0 : -1}
            onClick={() => setSelected(i)}
          >
            {s.label}
          </button>
        ))}
      </div>
      {sections.map((s, i) => (
        <div
          key={s.label}
          role="tabpanel"
          id={`${baseId}-panel-${i}`}
          aria-labelledby={`${baseId}-tab-${i}`}
          hidden={i !== selected}
          tabIndex={0}
        >
          {s.body}
        </div>
      ))}
    </div>
  );
}

function App() {
  return <Tabs />;
}
```

Each piece has a reason. The tabs are `<button>` elements, so clicks, focus and Enter/Space come free; `role="tab"` then overrides the announced role. `aria-selected` takes a boolean, rendered as `"true"`/`"false"`, so every tab announces its state ("Billing, tab, selected, 2 of 3" in typical screen readers — the position comes from the tablist structure). `useId` gives a unique prefix, so two `Tabs` on one page do not collide. The panel has `tabIndex={0}` because the APG recommends making a panel focusable when it contains no focusable content, so Tab from the tab list lands on the content. Selecting a tab on arrow press ("automatic activation") suits panels that render instantly; if switching is slow (a network fetch), use **manual activation** — arrows move focus only, and Enter or Space selects.

### The general recipe

1. Look up the pattern in the APG. Do not invent a new interaction model; users have learned the existing ones.
2. Start from native elements (`<button>`, `<input>`) and add roles only where the native role is wrong.
3. Keep states in React state and derive every `aria-*` attribute from it, so the description cannot drift from the visuals.
4. Implement the documented keys, and test with a real screen reader — different screen readers behave differently.
5. Consider whether a native element is good enough: a `<select>` is less pretty than a custom listbox but is accessible on every platform, including mobile, where the operating system's picker is used. `<details>`/`<summary>` give a disclosure widget with no JavaScript.

### Why teams use headless libraries

The tabs above handle the happy path. A production combobox must also handle typing to filter, `aria-activedescendant`, announcing result counts, mobile screen readers' touch gestures (which do not fire key events), right-to-left arrow reversal, and differences between VoiceOver, NVDA and JAWS. **Headless component libraries** — React Aria (Adobe), Radix UI, Headless UI, Ariakit — implement these behaviours without imposing styles. Using one is usually more reliable than building widgets yourself; the knowledge in this section is what lets you evaluate them and debug them.

## useId for accessibility {#b4-useid-accessibility}

`useId` is a React hook (added in React 18) that returns a unique string ID that stays stable for the life of the component and matches between server and client rendering. Its main purpose is accessibility: ARIA and labelling attributes — `htmlFor`, `aria-labelledby`, `aria-describedby`, `aria-controls` — connect elements *by ID*, and reusable components need IDs that do not collide. The general hook is introduced in [[b4-useid]]; this section covers why accessibility needs it and how to use it well.

### The problem it solves

A field component with a hard-coded ID works on a page with one instance. Render it twice and both inputs have `id="email"`. IDs must be unique; when they are not, `document.getElementById` and the browser's label lookup return the *first* match, so clicking the second label focuses the first input, and the second input has no accessible name.

Two tempting fixes are wrong:

- **A module-level counter** (`let n = 0; const id = 'f' + n++`) produces different numbers on the server and the client when render order differs, which causes hydration mismatches in server-rendered apps (see [[b4-hydration]]). It also increments again on every re-render unless stored.
- **`Math.random()` or `crypto.randomUUID()` during render** gives a new ID on every render and a different one on the server, so attributes change constantly and hydration fails.

`useId` derives the ID from the component's *position in the tree*, which is the same on the server and client, so it is stable and hydration-safe.

### Using it

```jsx title="UseIdField.jsx"
function NewsletterField() {
  const id = useId();
  return (
    <div>
      <label htmlFor={`${id}-email`}>Email</label>
      <input id={`${id}-email`} type="email" aria-describedby={`${id}-help`} />
      <p id={`${id}-help`}>We send one email a month.</p>
    </div>
  );
}

function App() {
  return (
    <>
      <NewsletterField />
      <NewsletterField />
    </>
  );
}
```

Each instance gets its own base ID, and one call serves several related elements by adding suffixes. The exact format has changed between versions: React 18 and 19.0 produced IDs like `:r0:`, React 19.1 used `«r0»`, and React 19.2 switched to `_r_0_` (rendering this example with `react-dom/server` 19.2 gives `_R_1_` and `_R_2_`; IDs generated purely on the client use a lowercase `r`). Treat the format as an implementation detail — never parse it, store it or depend on it.

The history explains one gotcha. The colon and guillemet formats are valid HTML IDs but not valid CSS identifiers, so on React 18–19.1 `document.querySelector('#' + id)` throws or fails to match. React 19.2 changed the format partly to fix this. Code that must run on several versions should use `document.getElementById(id)` or `CSS.escape(id)` — or, better, a ref.

### Rules and limits

- **Not for list keys.** Keys must come from your data; `useId` inside a mapped child would be called per item but has nothing to do with item identity.
- **Called like any hook** — at the top level of a component, not in loops or conditions.
- **Multiple React roots on one page** can produce the same IDs. Pass `identifierPrefix` to `createRoot` / `hydrateRoot` (and the matching server render) to keep them apart.
- **When the caller supplies an ID, respect it.** A common pattern is `const generated = useId(); const id = props.id ?? generated;` — hooks cannot be called conditionally, so always call `useId` and choose afterwards.

> [!INTERVIEW] Why not a counter?
> Interviewers ask why `useId` exists when a global counter looks simpler. The answer is server rendering: the server and the browser render in different processes and possibly different orders, so a counter gives different values and the attributes do not match during hydration. `useId` is derived from the component's path in the tree, which both sides share.

## Route-change accessibility {#b4-route-accessibility}

**Route-change accessibility** is about what keyboard and screen-reader users experience when a single-page app (SPA) navigates. In a traditional multi-page site, clicking a link loads a new document: the screen reader announces the new page title and starts reading from the top, and focus resets to the start of the document. In a client-side routed React app (see [[b4-react-router]]), the URL changes and the content is swapped, but the document never reloads. By default nothing is announced, and focus stays wherever it was — often on the link that was just clicked, which may no longer exist, in which case focus falls back to `<body>`.

The result: a screen-reader user clicks "Orders", hears nothing, and does not know whether anything happened. A keyboard user has to Tab through the whole header again to reach the new content.

### The three jobs

A good route change does three things:

1. **Update the document title** so the browser tab and screen readers have the page name. React 19 lets you render `<title>` anywhere in a component and hoists it to `<head>`; frameworks have their own APIs (Next.js `metadata`).
2. **Move focus** to a sensible starting point — usually the new page's `<h1>` (made focusable with `tabIndex={-1}`) or the `<main>` element.
3. **Announce** the navigation, which focusing a heading does implicitly (the screen reader reads it), or via a live region with text such as "Navigated to Orders".

Gatsby's user research with screen-reader users (2019) found that focusing a heading or announcing the new title were both acceptable, and that a "skip link" at the top of the page was helpful as well. There is no single mandated approach; the essential thing is to do *something* consistent.

```jsx title="RouteFocus.jsx"
// A tiny state-based "router" so the example is self-contained.
const pages = {
  home: { title: 'Home', body: 'Welcome back.' },
  orders: { title: 'Orders', body: 'You have 2 open orders.' },
};

function Page({ title, body }) {
  const headingRef = useRef(null);

  useEffect(() => {
    // Runs after each navigation renders this page.
    headingRef.current.focus();
  }, [title]);

  return (
    <>
      <title>{`${title} – Shop`}</title>
      <h1 ref={headingRef} tabIndex={-1}>{title}</h1>
      <p>{body}</p>
    </>
  );
}

function App() {
  const [route, setRoute] = useState('home');
  return (
    <>
      <nav aria-label="Main">
        <button onClick={() => setRoute('home')}>Home</button>
        <button onClick={() => setRoute('orders')}>Orders</button>
      </nav>
      <main>
        <Page {...pages[route]} />
      </main>
    </>
  );
}
```

The example uses buttons to switch state because it has no real URLs; in an app the navigation items would be router `<Link>`s. When "Orders" is clicked, `route` changes, `Page` re-renders with a new `title`, and the effect focuses the `<h1>`. The screen reader reads "Orders, heading level 1", and the next Tab moves into the page content. `tabIndex={-1}` makes the heading focusable by script without adding it to the Tab order. Give such headings an `outline` style via `:focus-visible` or suppress the outline only for this programmatic case — opinions differ, but the heading must not look like a button.

Two details are easy to get wrong. Do not move focus on the *first* page load: the browser has already announced the document, and stealing focus there skips the user past the skip link and navigation. A common guard is a ref that records whether this is the initial render. And respect in-page anchors: when the URL has a hash (`/docs#install`), focus and scroll to that element rather than the heading.

### What routers and frameworks do

Behaviour differs, so check yours. Next.js's App Router includes a built-in route announcer that reads the new page title (or the `<h1>`) through a live region, and it moves focus/scroll to the new segment. React Router's `<ScrollRestoration>` handles scroll position but does not manage focus or announcements; you add that yourself, typically in the root layout keyed off `useLocation()`. Remix (now merged into React Router 7) documents the same gap. Whatever the framework, test with a screen reader after setting it up.

### Skip links

A **skip link** is the first focusable element on the page — "Skip to main content" — that jumps focus past the repeated header to `<main>`. It is usually visually hidden until focused. It helps on every page load, not only route changes:

```jsx title="SkipLink.jsx"
function App() {
  return (
    <>
      <a className="skip-link" href="#main">Skip to main content</a>
      <header><nav aria-label="Main"><a href="/">Home</a></nav></header>
      {/* tabIndex -1 lets browsers move focus, not only scroll, to <main>. */}
      <main id="main" tabIndex={-1}>
        <h1>Dashboard</h1>
      </main>
    </>
  );
}
```

A hash-based router intercepts `#` links, which can break skip links; in that case handle the click and call `.focus()` on `<main>` directly.

## Accessibility testing concepts {#b4-accessibility-testing}

**Accessibility testing** checks that the rendered UI works for assistive-technology and keyboard users. No single tool can do this, because many problems are about meaning and experience, not syntax. A reliable strategy layers three kinds of checks: automated rules in development and CI, accessibility-aware component tests, and manual testing with a keyboard and screen reader.

### Automated rule checking

**axe-core** (by Deque) is the engine behind most automated checkers. It inspects the DOM and reports violations of rules such as "images must have alternative text", "form elements must have labels", "ARIA attributes must be valid", "IDs used in ARIA must be unique" and "text must have sufficient colour contrast". It is used through:

- **eslint-plugin-jsx-a11y** — static linting of JSX in the editor: `<img>` without `alt`, `onClick` on a `div` with no key handler, invalid `aria-*` names. It cannot see runtime values.
- **jest-axe** / **vitest-axe** — run axe on a component rendered in jsdom within unit tests.
- **@axe-core/playwright** and **cypress-axe** — run axe on real pages in a real browser during end-to-end tests ([[b4-e2e-testing]]).
- Browser extensions (axe DevTools, Lighthouse in Chrome DevTools) for manual audits.

Deque's own analysis estimates that automated testing finds roughly 57% of issues by volume; other studies give lower figures, often quoted around 30–40% of WCAG success criteria. The exact number matters less than the conclusion: **a clean axe report does not mean the page is accessible**. Axe can tell that an image has `alt` text; it cannot tell that `alt="image123.png"` is useless. It can check that a button has a name; it cannot tell that focus jumps to the wrong place after a dialog closes. Contrast checks are also unreliable in jsdom because jsdom does not compute layout or real colours, so run contrast checks in a real browser.

### Accessibility-aware component tests

React Testing Library ([[b4-testing-library]]) pushes tests toward accessibility by design: its preferred query is `getByRole`, which finds elements through the accessibility tree by role and accessible name.

```jsx title="SignupForm.test.jsx"
// Test file fragment: assumes Vitest, @testing-library/react and user-event are installed,
// and that SignupForm is the form from the Accessible forms section.
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

test('shows a linked error when the password is too short', async () => {
  const user = userEvent.setup();
  render(<SignupForm />);

  // Fails if the input has no accessible name "Password".
  await user.type(screen.getByLabelText('Password'), 'short');
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  const input = screen.getByLabelText('Password');
  expect(input).toHaveAttribute('aria-invalid', 'true');
  expect(input).toHaveAccessibleDescription(/too short/i);
});
```

If someone replaces the `<button>` with a `<div onClick>`, `getByRole('button')` fails; if the label is removed, `getByLabelText` fails. The test is a regression guard for accessibility as well as behaviour. `toHaveAccessibleDescription` comes from `@testing-library/jest-dom` and computes the description the way browsers do, following `aria-describedby`. Keyboard behaviour can be tested with `user.keyboard('{ArrowRight}')` and `user.tab()`, then `expect(element).toHaveFocus()` — see [[b4-user-event]].

### Manual testing

Some checks only a person can do. A short manual pass on each new feature covers most of what automation misses:

1. **Keyboard only.** Unplug the mouse. Can you reach and operate everything with Tab, Shift+Tab, Enter, Space, arrows and Escape? Is focus always visible? Does the order make sense? Does focus go somewhere sensible after dialogs close and routes change?
2. **Screen reader.** VoiceOver (built into macOS and iOS), NVDA (free, Windows), JAWS (commercial, Windows), TalkBack (Android). Listen to the page: are names meaningful, are states announced, are dynamic changes heard?
3. **Zoom and reflow.** At 200% text size and at a 320 CSS-pixel-wide viewport (WCAG 1.4.10 Reflow), does content still fit without horizontal scrolling?
4. **Reduced motion and contrast.** Does the app respect `prefers-reduced-motion`? Is text readable in Windows high-contrast (forced colours) mode?

Teams that do this well also include disabled users in usability testing; tools only approximate their experience.

## In real systems

Production React teams concentrate accessibility work in a **design system**. If the shared `Button`, `TextField`, `Modal`, `Tabs` and `Combobox` components are correct, every feature built from them inherits that correctness; if they are wrong, the bug is everywhere. That is why design systems such as Adobe Spectrum (built on React Aria), Shopify Polaris and GOV.UK Frontend invest heavily in accessibility and document keyboard behaviour for each component.

A typical pipeline looks like this: `eslint-plugin-jsx-a11y` in the editor and CI; `getByRole`-based component tests; axe checks in Storybook (the a11y add-on) and in Playwright end-to-end runs that fail the build on serious violations; and a manual screen-reader pass for new components and major flows. Legal pressure also shapes this work: the European Accessibility Act applies to many consumer digital services in the EU from 28 June 2025, and in the US, lawsuits under the Americans with Disabilities Act cite WCAG as the measure.

## Trade-offs and alternatives

| Approach | Gives you | Costs |
|---|---|---|
| Native HTML elements | Correct semantics, keyboard and mobile support for free | Limited styling for some controls (`<select>`, date inputs) |
| Headless library (React Aria, Radix) | Tested ARIA patterns and keyboard logic, your own styles | A dependency and its API to learn |
| Hand-built widgets | Full control | You own every screen-reader and keyboard edge case |
| Automated checks only | Fast, cheap, catch regressions | Miss most meaning- and flow-related issues |
| Manual testing | Catches real experience problems | Slow; needs skill with assistive technology |

The broad rule: prefer native elements, reach for a headless library before building a complex widget yourself, and combine automated and manual testing.

## Common mistakes

- **`<div onClick>` for actions.** Not focusable, no role, no keyboard activation. Use `<button type="button">`.
- **Placeholder instead of label.** The name vanishes as the user types. Add a visible `<label>`.
- **Hard-coded IDs in reusable components.** Duplicate IDs break labels and ARIA references. Use `useId`.
- **Mounting a live region with its message.** Often not announced. Keep the region mounted and change its text.
- **`aria-hidden` on focusable content**, often a whole page behind a modal. Focus can land on silent elements. Use `inert` or `<dialog>`'s `showModal()`.
- **Not restoring focus after a modal closes.** Focus drops to `<body>` and the user starts from the top. Return it to the opener.
- **Ignoring route changes.** Nothing is announced and focus is stranded. Focus the new `<h1>` or use an announcer.
- **`outline: none` without a replacement.** Keyboard users lose their place. Style `:focus-visible`.
- **Treating a clean axe run as a pass.** Automated tools catch only part of the problem.

## Interview perspective

**"How does React affect accessibility?"** React renders DOM, and the browser builds the accessibility tree from it, so accessibility is about what you render. React-specific concerns are: JSX naming (`htmlFor`, kebab-case `aria-*`), generating unique IDs with `useId`, managing focus with refs (because re-renders and conditional rendering can remove the focused element), live regions that must exist before content changes, and client-side routing, which skips the browser's normal page-load announcement.

**"Build an accessible modal."** A strong answer starts with `<dialog>` and `showModal()` and explains what it gives (inert background, Escape, focus handling, top layer), then lists what a `div`-based version needs: `role="dialog"`, `aria-modal`, a name via `aria-labelledby`, focus in, focus trap, `inert` background, Escape, focus restore.

**"What is roving tabindex?"** One Tab stop per composite widget; one item has `tabIndex=0`, the rest `-1`; arrow keys move the zero and call `focus()`. Follow-up: compare with `aria-activedescendant`, which keeps DOM focus on the container or input.

**"How do you test accessibility?"** Layers: lint, `getByRole` tests, axe in CI, manual keyboard and screen-reader passes. Mention that automation finds only a fraction of issues.

## Practice

1. Take a `Card` component that uses `<div onClick>` to open a detail page. Rewrite it so the card's title is a real link, and the rest of the card remains clickable for mouse users without creating nested interactive elements.
2. Build a `Checkbox` component that wraps a native `<input type="checkbox">`, hides it visually without removing it from the accessibility tree, and shows a custom box. Verify Space toggles it.
3. Extend the `Tabs` example to support manual activation through a prop, and write a Testing Library test that ArrowRight moves focus without changing `aria-selected` in that mode.
4. Add a route announcer to a React Router app: a component in the root layout that, on `location.pathname` change (but not on first render), focuses the page's `<h1>`.
5. Run axe on a page you built and list three issues it cannot detect that you found manually.

```quiz
Q: A design-system `Button` renders `<div role="button" onClick={...}>`. What is still missing for keyboard users?
- [ ] Nothing; `role="button"` makes the element behave like a button
- [x] A Tab stop (`tabIndex={0}`) and handling for Enter and Space
- [ ] An `aria-label`, which makes the div focusable
- [ ] `aria-pressed`, which adds keyboard support
> ARIA changes only what is announced, never behaviour. The div needs `tabIndex={0}` to be focusable and an `onKeyDown` handler for Enter and Space. `aria-label` and `aria-pressed` change the name and state but add no keyboard behaviour. The better fix is a native `<button>`.
```

```quiz
Q: Why should a live region be rendered before the message you want announced?
- [ ] React cannot update text inside an element with `role="status"`
- [x] Many screen readers announce changes to existing live regions, and may ignore a region that appears together with its content
- [ ] `aria-live` only works on elements inside `<main>`
- [ ] Live regions must be server-rendered
> Screen readers observe live regions for content changes. If the region and its text are inserted at the same moment, there is no "change" inside an observed region, so many combinations of browser and screen reader say nothing. Keep the region mounted and update its text.
```

```quiz
Q: Why is `useId` preferred over a module-level counter for label IDs in a server-rendered app?
- [ ] Counters cannot produce strings
- [ ] `useId` produces shorter IDs
- [x] The counter can produce different values on the server and client, causing hydration mismatches; `useId` derives IDs from the component tree position both sides share
- [ ] `useId` IDs are valid CSS selectors, counter IDs are not
> Server and client render separately and may increment a counter in different orders, so `htmlFor`/`id` attributes differ during hydration. `useId` is stable across both. The last option is wrong too: before React 19.2, `useId` output was deliberately *not* a valid CSS identifier.
```

```quiz
Q: In a client-routed app, what happens by default for a screen-reader user who activates a link to another route?
- [ ] The screen reader announces the new document title, as with a full page load
- [x] Usually nothing is announced and focus stays on the old element or falls back to `<body>`
- [ ] Focus automatically moves to the new page's `<h1>`
- [ ] The browser reloads the page to announce it
> No new document loads, so the browser's normal page-load announcement and focus reset never happen. Unless the app or framework adds an announcer or moves focus, the user gets no feedback. Some frameworks (such as Next.js) include an announcer; React Router leaves it to you.
```

## Quick revision {#quick-revision}

- React renders DOM; the browser builds the accessibility tree (role, name, states) from it. Accessible React = accessible rendered DOM.
- Use native elements: `<button type="button">` for actions, `<a href>`/router `<Link>` for navigation, landmarks (`header`, `nav`, `main`, `footer`), one `<h1>`, logical headings. Fragments keep `ul > li`, `dl > dt/dd` valid.
- Forms: `<label htmlFor>`; never placeholder-only; hints and errors via `aria-describedby`; `aria-invalid`; visible errors; focus first error or a summary; `<fieldset>`/`<legend>` for groups; `autoComplete` tokens.
- Keyboard: DOM order = Tab order; `tabIndex` 0 adds, −1 programmatic only, never positive; buttons fire on Enter and Space; `event.key`; roving tabindex for composite widgets; `:focus-visible` styles.
- ARIA: describes, never behaves. JSX uses kebab-case `aria-*`; `false` renders `"false"`, `undefined` removes. `aria-label`/`aria-labelledby` name; `aria-hidden` hides (never on focusable). Live regions must exist before content changes; `role="status"` polite, `role="alert"` assertive.
- Modals: `<dialog>` + `showModal()` gives inert background, top layer, Escape, focus handling; sync via ref + effect; `onClose` keeps state in sync; name with `aria-labelledby`. Otherwise: `role="dialog"`, `aria-modal`, trap, `inert`, restore focus.
- Widgets: follow the APG; derive ARIA from state; prefer headless libraries for complex ones.
- `useId`: stable, unique, hydration-safe IDs; suffix one base ID; not for keys; format varies by version (not CSS-safe before 19.2); `identifierPrefix` for multiple roots.
- Routes: update `<title>`, focus the new `<h1>` (`tabIndex={-1}`) or announce; skip on first load; skip links.
- Testing: jsx-a11y lint, `getByRole` tests, axe in jsdom and real browsers, manual keyboard and screen-reader passes. Automation finds only part of the issues.

## Key takeaways {#key-takeaways}

- React has no separate accessibility layer; every technique works by shaping the DOM the browser describes to assistive technology.
- Native HTML elements carry roles, names, focus and keyboard behaviour for free, so the first choice is always the right element, not ARIA.
- ARIA patches the description when no native element fits, but every interactive role you add obliges you to implement its keyboard behaviour.
- Focus is application state in a React app: you must move it into dialogs, restore it after them, and place it after route changes.
- `useId` exists because accessibility relationships are ID-based and reusable, server-rendered components need unique, stable IDs.
- Automated tools catch regressions cheaply but cannot judge meaning or flow; keyboard and screen-reader testing remain essential.
