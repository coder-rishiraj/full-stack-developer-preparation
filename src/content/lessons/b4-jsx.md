---
summary: JSX is the HTML-like syntax React components are written in, and it is only a shorter way to write function calls that create elements. You will learn how to embed JavaScript expressions, how attributes and children work, every important difference from HTML, and exactly what the compiler turns JSX into with the automatic runtime and with `createElement`.
difficulty: beginner
minutes: 55
objectives:
  - Embed JavaScript expressions in JSX and explain why statements such as `if` and `for` cannot appear inside braces
  - Write attributes correctly, including `className`, `htmlFor`, `style` objects, boolean attributes, spreads and event handlers
  - Predict how JSX children, whitespace, conditionals and lists are turned into props.children
  - List the differences between JSX and HTML and fix the errors each one causes
  - Translate JSX into `jsx()` calls (automatic runtime) and `createElement` calls by hand, and explain the role of the build step
---

## Introduction

A React component returns something that looks like HTML:

```jsx
function Welcome({ user }) {
  return <h1 className="title">Hello, {user.name}</h1>;
}
```

Browsers cannot run this. `<h1 …>` inside JavaScript is a syntax error to them. It is **JSX** (JavaScript XML), a syntax extension that a build tool — Babel, TypeScript, esbuild or SWC — compiles into ordinary JavaScript function calls before the code reaches the browser. The line above becomes, roughly:

```js
jsx('h1', { className: 'title', children: ['Hello, ', user.name] });
```

That one fact explains almost every JSX rule. Attributes are object properties, so they use JavaScript names (`className`, not `class`). Braces hold expressions, because they become function arguments. A component must return one root, because a function returns one value. This lesson teaches the rules in that light, one section per concept: expressions, attributes, children, differences from HTML, the compile step, and `createElement`.

## Before you start

- **What a React element is** — the plain object JSX produces. See [[b4-react-values]].
- **Expressions vs statements, template literals, ternaries, `&&` and `??`** in JavaScript.
- **Array `map`** for lists. See [[b1-array-map-filter-reduce]].
- **Object spread** `{...obj}`. See [[b1-spread-rest]].

## The intuition

Think of JSX as a form you fill in to order an element. The tag name is the "what" box, attributes are labelled boxes, and whatever is between the tags goes in a box called `children`. The compiler copies your form into a function call. Anywhere you see `{ }` in JSX, you are switching from "filling in a form" back to "writing JavaScript" for one value.

## JSX expressions {#b4-jsx-expressions}

A **JSX expression** is a piece of JavaScript wrapped in curly braces `{ }` inside JSX. Whatever the expression evaluates to is used as a child or as an attribute value. Braces let a mostly static template show dynamic data.

### What can go inside braces

Any JavaScript **expression** — code that produces a value — is allowed: a variable, a property access, arithmetic, a function call, a template literal, a ternary, a logical `&&` or `??`, an array `map`, even another JSX element.

```jsx title="Badge.jsx"
function Badge({ count, user }) {
  const label = count === 1 ? 'message' : 'messages';
  return (
    <span className="badge" title={`${count} unread`}>
      {count > 99 ? '99+' : count} {label}
      {user?.isVip && <strong> VIP</strong>}
      {' '}for {user?.name ?? 'guest'}
    </span>
  );
}

export default function App() {
  return (
    <>
      <Badge count={1} user={{ name: 'Ada', isVip: true }} />
      <br />
      <Badge count={250} />
    </>
  );
}
```

The first badge renders "1 message VIP for Ada" and the second "99+ messages for guest". Each `{ }` contributes one value: a number, a string, `false` (which renders nothing, so the second badge shows no VIP marker), or an element.

### Why statements are not allowed

Braces become a function argument after compilation, and you cannot put `if`, `for`, `switch` or a variable declaration inside a function argument. This is a syntax error:

```jsx
// Will not compile: `if` is a statement, not an expression.
<p>{if (loggedIn) { 'Welcome back' }}</p>
```

You have three expression-shaped alternatives, and the choice depends on how much logic there is:

- **Ternary** `cond ? a : b` for two outcomes.
- **Logical AND** `cond && a` to show something or nothing. Make sure `cond` is a real boolean: `{count && <Badge />}` renders the number `0` when count is 0 ([[b4-react-node]]).
- **Move the logic above the `return`.** Compute a variable with ordinary `if`/`switch` statements, then use it: `{content}`. For anything with more than two branches this is clearer than nested ternaries ([[b4-conditional-rendering]]).

Loops follow the same pattern: use `items.map(...)`, which is an expression returning an array of elements, instead of a `for` statement ([[b4-rendering-lists]]).

### What braces render

The expression's value must be a valid React node. Strings and numbers render as text; `null`, `undefined`, `true` and `false` render nothing; arrays render each item; elements render as elements. Plain objects throw `Objects are not valid as a React child`, so `{user}` fails while `{user.name}` works.

Text from braces is **escaped**. If `comment` contains `<b>not bold</b>`, then `<div>{comment}</div>` shows those characters literally — the HTML output is `&lt;b&gt;not bold&lt;/b&gt;`. This is one of React's main defences against cross-site scripting (XSS, see [[b3-xss-prevention]]): data you embed is treated as text, never as markup.

### Expressions run on every render

Everything inside braces runs each time the component renders. `{expensiveSort(items)}` re-sorts on every render, and `{Math.random()}` shows a new number each time. For truly expensive work, memoise it ([[b4-usememo]]); for values that must not change between renders, they belong in state, not in an expression.

## JSX attributes {#b4-jsx-attributes}

**JSX attributes** are the `name=value` pairs on a JSX tag. Each attribute becomes a property of the element's `props` object. On a host element like `<input>`, `react-dom` turns props into DOM properties, attributes and event listeners; on your own component, they arrive as the props argument.

### Value forms

```jsx
<input
  type="email"                 // string literal: quotes
  maxLength={50}               // number: braces (a quoted "50" would be a string)
  required                     // no value: means required={true}
  disabled={isSubmitting}      // any expression in braces
  onChange={handleChange}      // a function, not a call: handleChange(), would run during render
  aria-label="Email address"   // aria-* and data-* keep their HTML (kebab-case) spelling
  data-testid="email"
/>
```

Quotes always produce a string; braces produce whatever the expression is. A common bug is `onClick={handleClick()}`, which *calls* the handler during render and passes its return value (usually `undefined`) as the prop. Pass the function itself, or wrap arguments in an arrow function: `onClick={() => remove(id)}`.

### Renamed attributes

Because attributes become JavaScript object keys and DOM properties, React uses the **DOM property names**, which are camelCase and avoid reserved words:

| HTML | JSX | Why |
|---|---|---|
| `class` | `className` | `class` is a reserved word in JavaScript, and the DOM property is `className` |
| `for` | `htmlFor` | `for` is a reserved word; the DOM property is `htmlFor` |
| `tabindex`, `maxlength`, `readonly` | `tabIndex`, `maxLength`, `readOnly` | camelCase DOM property names |
| `onclick="…"` | `onClick={fn}` | React events are camelCase and take functions, not strings |
| `stroke-width` (SVG) | `strokeWidth` | camelCase; `react-dom` writes `stroke-width` back |

Exceptions keep their dashes: `aria-*`, `data-*`, and every attribute on a custom element (a tag with a dash, like `<my-widget>`), which React 19 passes through as-is. If you write `class` on a normal element, React 19 still renders it but warns in development: ``Invalid DOM property `class`. Did you mean `className`?``

### The `style` attribute takes an object

```jsx
<p style={{ fontSize: 14, marginTop: '1rem', backgroundColor: 'ivory' }}>Note</p>
```

The outer braces mean "expression"; the inner braces are an object literal. Property names are camelCase (`backgroundColor`), and a bare number becomes pixels for properties that take lengths, so `fontSize: 14` renders `font-size:14px`. Passing a string, `style="color: red"`, throws: "The `style` prop expects a mapping from style properties to values, not a string".

### Boolean attributes

For HTML boolean attributes such as `disabled`, `checked`, `readOnly` and `hidden`, React adds the attribute for `true` and leaves it out for `false`. `<input disabled={false} />` renders `<input/>` with no `disabled` attribute at all. Writing the string `disabled="false"` is a trap: a non-empty string is truthy, so the input becomes disabled.

### Spreading props

`{...obj}` copies every property of an object into the props:

```jsx
function TextField({ label, ...inputProps }) {
  return (
    <label>
      {label}
      <input className="field" {...inputProps} />
    </label>
  );
}

// <TextField label="Name" name="name" required placeholder="Ada" />
```

The **order matters**: later attributes override earlier ones. `<input className="field" {...inputProps} />` lets callers override `className`; `<input {...inputProps} className="field" />` forces it. Spreading is convenient for wrapper components, but spreading a big object onto a DOM element forwards everything, including props the DOM does not understand, which produces warnings. Pick off what you need with rest destructuring, as above.

### Security notes

React escapes attribute values, so data cannot break out of an attribute. Two attributes still need care. `href` and `src` accept `javascript:` URLs in HTML; React 19 blocks them — `<a href="javascript:alert(1)">` renders a URL that throws a "React has blocked a javascript: URL" error instead of running the code — but you should still validate user-supplied URLs. And `dangerouslySetInnerHTML={{ __html: html }}` inserts raw HTML without escaping; the long name is a warning. Use it only with HTML you produced or sanitised ([[b3-xss-prevention]]).

## JSX children {#b4-jsx-children}

**JSX children** are whatever you put between an element's opening and closing tags. The compiler collects them into the `children` prop: a single value if there is one child, an array if there are several. Text, expressions in braces and nested elements can all be children.

```jsx
<Card>
  <h2>Title</h2>
  {isNew && <Badge />}
  Plain text
</Card>
// props.children is [<h2>…</h2>, false-or-<Badge/>, 'Plain text']
```

On a host element, `react-dom` renders the children as DOM children. On your own component, `children` is just a prop: the component decides where, whether and how often to render it. That is the basis of composition ([[b4-children-prop]]).

### Kinds of children

- **Text** becomes a string child.
- **Expressions** contribute their value: strings, numbers, elements, arrays, or nothing for `null`/booleans.
- **Nested elements** become element children.
- **Arrays** from `map` are flattened into the list, and their items need keys. Children written out by hand side by side do not need keys, because their position in the source is fixed.

### Whitespace rules

JSX does not keep whitespace the way HTML does. The compiler applies these rules to text:

1. Lines are trimmed at the start and end.
2. Lines that are blank after trimming are removed, along with the newline.
3. Newlines *inside* a run of text become a single space; spaces within a line are kept as written.

```jsx title="whitespace.jsx"
import { renderToStaticMarkup } from 'react-dom/server';

const name = 'Ada';
console.log(renderToStaticMarkup(
  <p>
    Hello,
    {name}
    !   How   are
    you?
  </p>,
));
console.log(renderToStaticMarkup(<p>Hello, {name}{' '}<b>welcome</b></p>));
```

```output
<p>Hello,Ada!   How   are you?</p>
<p>Hello, Ada <b>welcome</b></p>
```

In the first case, "Hello," and `{name}` are on separate lines, so the line break between them is removed and the words run together. Within the line "!   How   are" the triple spaces stay (the browser collapses them when displaying, as for any HTML), and the newline before "you?" became one space. The fix for a missing space is an explicit `{' '}` or keeping the text on one line, as in the second call.

### A component returns one root

A component returns one value, so JSX with two sibling roots, `return <h1/><p/>;`, is a syntax error: "Adjacent JSX elements must be wrapped in an enclosing tag". Wrap them in a parent element, or, when an extra DOM node would break layout (inside a `<table>`, a flex container, a `<dl>`), in a **Fragment**, `<>…</>`, which groups children without adding a DOM node ([[b4-fragments]]).

## JSX vs HTML {#b4-jsx-vs-html}

**JSX vs HTML** covers the places where JSX, though it looks like HTML, follows stricter or different rules because it compiles to JavaScript. Pasting HTML from a design mock-up or an old page into a component is where most beginners first meet these differences.

| Area | HTML | JSX |
|---|---|---|
| Closing tags | `<br>`, `<img>`, `<input>` may stay open; some closing tags (`</li>`, `</p>`) are optional | Every tag must be closed: `<br />`, `<img />`; `<li>` needs `</li>` |
| Root | A fragment of HTML can have many top-level tags | A JSX expression has exactly one root (use a Fragment) |
| Class and label | `class`, `for` | `className`, `htmlFor` |
| Attribute names | case-insensitive, often lowercase | camelCase DOM names (`tabIndex`), except `aria-*`/`data-*` |
| `style` | CSS string | Object with camelCase keys |
| Events | `onclick="handle()"` (string of code) | `onClick={handle}` (function) |
| Comments | `<!-- … -->` | `{/* … */}` inside JSX |
| Tag case | case-insensitive | lowercase = host element, Capitalised = component |
| Embedding data | not possible without a template language | `{expression}` |
| Text escaping | `<` in text must be written `&lt;` | Text in braces is escaped automatically; literal `<` or `{` in JSX text must be written `{'<'}` / `{'{'}` |
| Form values | `value` attribute is the initial value | `value` makes a controlled input; use `defaultValue` for an initial value ([[b4-controlled]]) |

Three of these deserve a closer look.

**Case decides what a tag means.** The compiler turns `<button>` into the string `'button'` and `<Button>` into a reference to the variable `Button`. A component named in lowercase, `<myButton />`, is therefore treated as an unknown HTML tag: React renders `<mybutton>` into the DOM and warns "`<myButton />` is using incorrect casing. Use PascalCase for React components, or lowercase for HTML elements." Member expressions are always treated as components: `<Menu.Item />`, `<motion.div />`.

**Events are functions, and they are React's events.** `onClick={handle}` does not set an HTML `onclick` attribute. React attaches its own listener at the root and calls your function with a synthetic event object that behaves the same in every browser ([[b4-synthetic-events]]). Writing the lowercase `onclick` is ignored, with a development warning.

**`value` means something different.** In HTML, `<input value="x">` sets a starting value the user can then edit. In React, `value` *controls* the input: it always shows the prop, so without an `onChange` that updates state the input appears frozen, and React warns. Use `defaultValue` (and `defaultChecked`) for an uncontrolled starting value. Similarly, `<textarea>` takes `value`/`defaultValue` instead of text children, and `<select>` takes `value` instead of `selected` on an option.

## JSX transformation and the automatic runtime {#b4-jsx-transformation}

**JSX transformation** is the build step that rewrites JSX into plain JavaScript function calls. Since React 17, the default is the **automatic runtime**: the compiler inserts an import of `jsx` and `jsxs` from `react/jsx-runtime` and calls them. Before that, the **classic runtime** compiled JSX into `React.createElement` calls, which is why old files start with `import React from 'react'` even when they never mention `React`.

### What the compiler produces

Here is real output from the TypeScript compiler with `"jsx": "react-jsx"` (the automatic runtime) for a small file:

```jsx title="input.jsx"
const name = 'Ada';
const el = <h1 className="title">Hello, {name}</h1>;
const list = <ul><li key="a">A</li><Item id={1} {...rest} /></ul>;
const frag = <><b>x</b><i>y</i></>;
```

```js title="output.js (automatic runtime)"
import { jsxs as _jsxs, jsx as _jsx, Fragment as _Fragment } from "react/jsx-runtime";
const name = 'Ada';
const el = _jsxs("h1", { className: "title", children: ["Hello, ", name] });
const list = _jsxs("ul", { children: [_jsx("li", { children: "A" }, "a"), _jsx(Item, { id: 1, ...rest })] });
const frag = _jsxs(_Fragment, { children: [_jsx("b", { children: "x" }), _jsx("i", { children: "y" })] });
```

Reading it:

- **Tag → first argument.** Lowercase `h1` became the string `"h1"`; `Item` stayed a variable reference. Fragments became the `Fragment` export.
- **Attributes and children → one props object.** `children` is put into props directly. When there are several static children the compiler calls `jsxs` (the "s" means "static children array") instead of `jsx`; that tells React the array was written by hand and does not need keys.
- **`key` → separate third argument.** It never goes into props.
- **The import is automatic.** You do not need `import React` in scope for JSX any more. You still import hooks and other things you use by name.

In development builds the compiler targets `react/jsx-dev-runtime` and calls `jsxDEV`, passing extra information such as the file name and line number so warnings and DevTools can point at your source.

One edge case shows why both functions still exist: if a `key` comes *after* a spread, `<A {...p} key="k" />`, the compiler cannot know whether `p` also contains a `key`, so it falls back to `createElement(A, { ...p, key: "k" })`. Put `key` before spreads, or never spread an object containing `key`.

### The classic runtime, for comparison

The same input with `"jsx": "react"` (classic):

```js title="output.js (classic runtime)"
const name = 'Ada';
const el = React.createElement("h1", { className: "title" },
    "Hello, ",
    name);
const list = React.createElement("ul", null,
    React.createElement("li", { key: "a" }, "A"),
    React.createElement(Item, { id: 1, ...rest }));
const frag = React.createElement(React.Fragment, null,
    React.createElement("b", null, "x"),
    React.createElement("i", null, "y"));
```

Here children are extra arguments and `key` sits in the config object. The code refers to a global-looking `React`, so the file breaks with "React is not defined" unless it imports `React`.

### Where the transform is configured

| Tool | Automatic runtime setting |
|---|---|
| TypeScript (`tsconfig.json`) | `"jsx": "react-jsx"` (and `"react-jsxdev"` for development) |
| Babel | `@babel/preset-react` with `{ "runtime": "automatic" }` (Babel 7 defaults to `classic`) |
| Vite | `@vitejs/plugin-react` (Babel or SWC) configures it for you; see [[b2-vite-typescript]] |
| esbuild | `--jsx=automatic` |

`jsxImportSource` changes the package the runtime is imported from, which is how libraries such as Emotion or Preact plug in their own `jsx` function. JSX is therefore not tied to React: it is syntax, and the runtime decides what it means.

### Why the automatic runtime replaced `createElement`

Besides removing the `import React` line, putting `children` and `key` in a fixed shape lets React build elements with less work at runtime. You still do not need to call these functions yourself; their names (`_jsx`, `_jsxs`) are compiler implementation details, and you should not import `react/jsx-runtime` by hand.

## createElement {#b4-create-element}

**`createElement`** is the React function that creates an element without JSX: `createElement(type, props, ...children)`. It is what JSX compiled to under the classic runtime, and it is still part of React's public API for code that cannot or should not use JSX.

### Signature and behaviour

```js
createElement(type, props, ...children)
```

- `type` — a tag name string (`'div'`), a component (function or class), or a special type like `Fragment`.
- `props` — an object or `null`. `key` is read from it, removed from props and stored on the element. (In React 19, `ref` stays in props as a normal prop.)
- `...children` — zero or more children. One child becomes `props.children` directly; several become an array.

This program runs in Node with only the `react` package, no compiler:

```js title="create-element.mjs"
import { createElement, isValidElement } from 'react';

const heading = createElement('h1', { className: 'title', key: 'k1' }, 'Hello, ', 'Ada');
console.log(heading.type, heading.key, heading.props);
console.log(isValidElement(heading), isValidElement('text'));

function Greeting({ name }) {
  return createElement('p', null, `Hi ${name}`);
}
const greeting = createElement(Greeting, { name: 'Ada' });
console.log(typeof greeting.type, greeting.type.name, greeting.props);
```

```output
h1 k1 { className: 'title', children: [ 'Hello, ', 'Ada' ] }
true false
function Greeting { name: 'Ada' }
```

The result is the same element object JSX would produce: `type`, `props` with `children` inside, and `key` outside props.

### When you would use it

- **No build step.** A quick prototype in a plain `<script type="module">`, or a small widget on a page without tooling, can use `createElement` (often aliased `const h = createElement`) and run directly in the browser.
- **Dynamic types.** When the type is computed — choosing a heading level from a number, say — ``createElement('h' + level, props, children)`` reads naturally. JSX can do this too by assigning to a capitalised variable first: ``const Tag = 'h' + level; return <Tag>…</Tag>;``.
- **Generating trees from data**, for example rendering a content tree from a CMS where each node names its type.

For everything else, JSX is shorter and easier to read, and it lets the compiler use the faster `jsx` runtime. A related function, `cloneElement(element, props)`, copies an existing element with some props changed; it is a legacy pattern now, mostly replaced by passing props or render functions.

## Common mistakes

- **Calling a handler instead of passing it**: `onClick={save()}` runs `save` on every render. Use `onClick={save}` or `onClick={() => save(id)}`.
- **`{count && …}` rendering `0`.** Use `count > 0 &&`.
- **HTML attribute names pasted in**: `class`, `for`, `onclick`, `style="…"`. Rename them, and convert `style` to an object.
- **Unclosed tags** like `<br>` or `<img src="…">` — a compile error in JSX.
- **Two root elements returned.** Wrap them in a Fragment.
- **Lost spaces** between an expression and text on separate lines. Use `{' '}`.
- **`disabled="false"`** disables the element. Use `disabled={false}`.
- **Old files without `import React`** failing with "React is not defined" — the project still uses the classic runtime; switch the compiler setting or add the import.

## Interview perspective

**"What is JSX and what does it compile to?"** Syntax sugar for element-creating calls. Since React 17, `jsx()`/`jsxs()` from `react/jsx-runtime` with the automatic runtime; before, `React.createElement`. Mention that `key` is passed separately and children go into props.

**"Why `className` and not `class`?"** JSX attributes become object keys and follow DOM property names; `class` is a reserved word and the DOM property is `className`. React 19 still accepts `class` with a warning.

**"Is JSX required?"** No — `createElement` works without a build step; JSX is preferred for readability.

**"How does JSX prevent XSS?"** Embedded values are escaped as text, elements carry a `$$typeof` Symbol JSON cannot forge, and React 19 blocks `javascript:` URLs; `dangerouslySetInnerHTML` is the explicit escape hatch.

```quiz
Q: What does `<input disabled="false" />` do?
- [ ] Renders an enabled input, because the value is false
- [x] Renders a disabled input, because the string "false" is truthy
- [ ] Throws, because boolean attributes need braces
- [ ] Renders an input with no disabled attribute and a warning
> Quotes always produce a string, and React treats any non-empty string for a boolean attribute as true. `disabled={false}` leaves the attribute out entirely.
```

```quiz
Q: With the automatic runtime, what does `<li key="a">A</li>` compile to?
- [ ] `React.createElement("li", { key: "a" }, "A")`
- [x] `jsx("li", { children: "A" }, "a")`
- [ ] `jsx("li", { key: "a", children: "A" })`
- [ ] `document.createElement("li")`
> The automatic runtime passes children inside the props object and the key as a separate third argument, so `key` never appears in props. The `createElement` form is the classic runtime, and real DOM nodes are only created later by `react-dom`.
```

```quiz
Q: Why does `<p>{if (ok) { 'Yes' }}</p>` fail to compile?
- [ ] JSX does not allow strings inside braces
- [ ] Braces can only contain variables
- [x] Braces must contain an expression, and `if` is a statement; the braces become a function argument after compilation
- [ ] `if` is allowed only in class components
> Everything in braces ends up as a value in the props or children of a function call. Use a ternary, `&&`, or compute a variable with `if` before the `return`.
```

## Practice

1. Convert this HTML to JSX and make it render: `<label for="e" class="lbl">Email</label><input id="e" type="email" maxlength="50" style="width: 200px" onclick="track()" required><br>`.
2. Write a `Heading` component that takes `level` (1–6) and `children` and renders the matching `<h1>`–`<h6>`, once with JSX and once with `createElement`.
3. Hand-compile `<Card title="Hi"><p>One</p>{extra}</Card>` to both the automatic-runtime and classic forms, then check your answer with a compiler such as the TypeScript playground.
4. Find why "Hello,Ada" has no space in a component, and fix it two ways.

## Quick revision {#quick-revision}

- JSX is compiled to function calls; braces hold one **expression** each (no `if`/`for`; use ternary, `&&`, `map`, or variables above `return`).
- Braced text is escaped; objects throw; `null`/booleans render nothing; `0` renders.
- Attributes become props: quotes = string, braces = any value, bare name = `true`.
- `className`, `htmlFor`, camelCase names, `aria-*`/`data-*` keep dashes; `style={{ fontSize: 14 }}`; events are camelCase functions.
- Boolean attributes: `{false}` omits; `"false"` is truthy. Spread order: later wins.
- Children go to `props.children` (single value or array); whitespace: trim lines, drop blank lines, inner newlines → one space; use `{' '}`.
- One root per JSX expression; Fragments group without a DOM node. Every tag closed. Lowercase tag = host, Capitalised = component.
- `value` controls; `defaultValue` sets an initial value.
- Automatic runtime (React 17+): `jsx`/`jsxs` from `react/jsx-runtime`, `key` as a separate argument, no `import React` needed; dev uses `jsxDEV`. Key after spread falls back to `createElement`.
- Classic runtime: `React.createElement(type, props, ...children)`.
- `createElement` still works without a build step and for dynamic types.

## Key takeaways {#key-takeaways}

- JSX is a convenient way to write element-creating function calls; every rule follows from that.
- Braces switch to JavaScript for exactly one expression, and what they produce is escaped and rendered as a React node.
- Attributes are props with DOM property names, so a few HTML habits (`class`, `for`, string `style`, `onclick`) must be translated.
- Children become `props.children`, with whitespace rules you need to know to avoid lost spaces.
- The automatic runtime compiles JSX to `jsx()` calls from `react/jsx-runtime`; `createElement` is the older, still-supported way to build the same elements.
