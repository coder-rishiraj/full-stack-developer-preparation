---
summary: Elements carry state in two places, HTML attributes written in the markup and JavaScript properties on the element object, and they are linked by rules that are easy to get wrong. You will learn the attribute methods, how attributes and properties reflect each other, and the specialised APIs for custom data, classes and inline styles.
difficulty: intermediate
minutes: 50
objectives:
  - Read, set, test and remove attributes with getAttribute, setAttribute, hasAttribute, removeAttribute and toggleAttribute
  - Explain how attributes and properties reflect, and predict where they diverge (value, checked, href, boolean attributes)
  - Store and read custom data with data-* attributes and dataset, including name conversion and string typing
  - Manage classes with classList instead of string manipulation
  - Set inline styles with element.style, read computed styles correctly, and know when to prefer classes
---

## Introduction

An element is described by more than its tag and its children. `<input type="email" required value="a@b.c">` has a type, a flag saying it is required, and an initial value. `<li class="done" data-id="42">` has classes for styling and an identifier for scripts. This information lives in **attributes**: the name-value pairs written inside the start tag.

When the browser builds the DOM, it also gives each element object **properties**: `input.type`, `input.required`, `input.value`. Many properties mirror an attribute, so beginners treat the two as the same thing. They are not, and the differences cause real bugs: a form that "resets" to old values, a checkbox whose attribute says checked while the box is empty, a link `href` that comes back as a full URL you never wrote, or `"false"` treated as true.

This lesson starts with the generic attribute methods, explains the attribute–property relationship that underlies everything else, then covers the three specialised APIs you will use daily: `dataset` for custom data, `classList` for classes and `style` for inline styles.

## Before you start

- [[b3-dom]] — elements as objects with properties.
- [[b3-dom-selecting]] — attribute selectors such as `[data-id="3"]`.
- **CSS basics** — classes, inline `style` attributes and the cascade. [[b5-specificity]] explains why inline styles win over most stylesheet rules.

## The intuition

Think of an element as a product in a shop. The **attribute** is the label printed on the box at the factory: it says what the product was when it shipped. The **property** is the product's current state in the customer's hands. For many products the label and the state are wired together: change one and the other updates. But for some, the label records only the *factory setting*. A thermostat box saying "set to 20°" does not change when someone turns the dial to 23°. An `<input value="20">` behaves exactly like that: the attribute is the default; the `value` property is what the user typed.

## getAttribute / setAttribute / removeAttribute {#b3-getset-attribute}

The **attribute methods** read and write an element's attributes exactly as strings, the same strings you would see in the HTML. `getAttribute(name)` returns the value or `null` if the attribute is absent. `setAttribute(name, value)` creates or overwrites it, converting the value to a string. `removeAttribute(name)` deletes it. `hasAttribute(name)` tests for presence, and `toggleAttribute(name, force?)` adds or removes an attribute that has no meaningful value.

```js title="attribute-methods.js"
document.body.innerHTML = '<a id="link" href="/docs" target="_blank">Docs</a>';
const link = document.getElementById('link');

console.log(link.getAttribute('href'), link.getAttribute('rel'));
link.setAttribute('rel', 'noopener');
link.setAttribute('data-count', 5);                // numbers become strings
console.log(link.getAttribute('data-count'), typeof link.getAttribute('data-count'));

link.removeAttribute('target');
console.log(link.hasAttribute('target'));
console.log(link.outerHTML);
```

```output
/docs null
5 string
false
<a id="link" href="/docs" rel="noopener" data-count="5">Docs</a>
```

A missing attribute gives `null`, not `''`. That difference matters: `<input disabled>` has the attribute with value `''`, so `getAttribute('disabled')` is `''`, which is falsy. Always test presence with `hasAttribute`, never with the truthiness of `getAttribute`.

### Names, values and the full list

Attribute names on HTML elements in an HTML document are **case-insensitive** and lowercased on set: `setAttribute('dataCount', 1)` creates `datacount`. Values are always strings; `setAttribute('hidden', false)` sets the string `"false"`, and since `hidden` is a boolean attribute its mere presence hides the element. To turn a boolean attribute off, remove it.

`toggleAttribute` makes boolean attributes convenient. With one argument it flips presence; with a second argument it forces the result:

```js title="toggle-attribute.js"
document.body.innerHTML = '<button id="save">Save</button>';
const save = document.getElementById('save');

console.log(save.toggleAttribute('disabled'), save.outerHTML);
console.log(save.toggleAttribute('disabled'), save.outerHTML);
save.toggleAttribute('hidden', false);                 // force off: stays absent
save.setAttribute('hidden', false);                    // string "false": still hidden
console.log(save.hidden, save.getAttribute('hidden'));
```

```output
true <button id="save" disabled="">Save</button>
false <button id="save">Save</button>
true false
```

Every attribute is also available as an `Attr` object in the element's `attributes` collection, which is useful for copying or debugging everything an element has. `el.getAttributeNames()` returns the names as a plain array.

```js title="all-attributes.js"
document.body.innerHTML = '<img src="cat.png" alt="A cat" width="200">';
const img = document.querySelector('img');
console.log(img.getAttributeNames());
for (const attr of img.attributes) console.log(`${attr.name}=${attr.value}`);
```

```output
[ 'src', 'alt', 'width' ]
src=cat.png
alt=A cat
width=200
```

### When to use the methods

Use the attribute methods when you need the **literal markup value**, when there is no corresponding property (custom attributes, most ARIA attributes in older code, SVG attributes), or when you set attributes that CSS selectors or other code read (`aria-expanded`, `data-state`). For standard properties that have a typed property, such as `value`, `checked`, `disabled` and `id`, the property is usually the right tool, for reasons explained in the next section.

For attributes in XML namespaces, such as `xlink:href` in older SVG, there are `getAttributeNS` and `setAttributeNS` variants. Modern SVG 2 uses plain `href`.

## Attributes vs Properties {#b3-attribute-vs-property}

An **attribute** is a name-value string pair stored on the element, part of the markup, visible in `outerHTML` and matched by CSS attribute selectors. A **property** is a JavaScript member of the element object, which can be any type: a string, boolean, number, object or function. When the browser parses HTML, it creates attributes; the element's interface then defines properties, many of which **reflect** an attribute: reading the property reads the attribute, and writing it writes the attribute. Others do not reflect, or reflect with a transformation.

### Simple reflection

For `id`, `className`, `title`, `hidden`, `disabled` and many more, the property and attribute stay in sync both ways:

```js title="reflection.js"
document.body.innerHTML = '<button id="go" class="btn">Go</button>';
const go = document.getElementById('go');

go.id = 'start';
go.disabled = true;
console.log(go.outerHTML);

go.setAttribute('class', 'btn primary');
console.log(go.className);
go.removeAttribute('disabled');
console.log(go.disabled);
```

```output
<button id="start" class="btn" disabled="">Go</button>
btn primary
false
```

Notice the name differences: the `class` attribute is the `className` property (because `class` was a reserved word in early JavaScript), and `for` on a label is `htmlFor`. Boolean attributes become boolean properties: setting `disabled = true` adds `disabled=""`, and the property reads `false` once the attribute is gone.

### Reflection with transformation

Some properties return a processed version of the attribute.

```js title="transformed-reflection.js"
document.body.innerHTML =
  '<a href="/docs?q=1">Docs</a><input type="EMAIL" maxlength="oops">';
const a = document.querySelector('a');
const input = document.querySelector('input');

console.log(a.getAttribute('href'));
console.log(a.href);              // resolved against the document URL
console.log(input.getAttribute('type'), input.type);
console.log(input.getAttribute('maxlength'), input.maxLength);
```

On a page served from `https://shop.example/products/`, this prints `/docs?q=1`, then `https://shop.example/docs?q=1`, then `EMAIL email`, then `oops -1`. (No output block is shown because the second line depends on the URL of the page running the code; in a page with no real URL, such as `about:blank`, a relative `href` cannot be resolved and the property returns the attribute unchanged.)

`a.href` is the **absolute URL**, resolved against the page's base URL. `input.type` is the normalised, lower-case value, and an unknown type such as `"fancy"` reads as `"text"` through the property while the attribute keeps the original string. `maxLength` is a number, and invalid content gives the default `-1`. Use `getAttribute` when you need exactly what was written; use the property when you want the browser's interpretation.

### The important exception: value and checked

For form controls, `value` and `checked` do **not** reflect their attributes. The attribute is the **default**; the property is the **current state**. The properties that do reflect the attributes are `defaultValue` and `defaultChecked`.

```js title="value-vs-attribute.js"
document.body.innerHTML = '<input id="name" value="Ada"><input id="ok" type="checkbox">';
const name = document.getElementById('name');
const ok = document.getElementById('ok');

name.value = 'Grace';                       // what the user would type
console.log(name.value, name.getAttribute('value'), name.defaultValue);

name.setAttribute('value', 'Linus');        // changes the default only
console.log(name.value);

ok.checked = true;
console.log(ok.checked, ok.hasAttribute('checked'));
console.log(document.body.innerHTML);
```

```output
Grace Ada Ada
Grace
true false
<input id="name" value="Linus"><input id="ok" type="checkbox">
```

After the property has been changed (by script or by the user typing), the input is "dirty", and later changes to the `value` attribute no longer affect what is shown. Before that, changing the attribute would update the displayed value too. The serialised HTML shows only attributes, so the typed value `Grace` and the checked state are absent from `innerHTML`. This is why `form.reset()` restores the attribute values, why copying `outerHTML` loses user input, and why CSS `[checked]` selectors do not follow the user's clicks (use `:checked`).

### Properties without attributes, attributes without properties

Many properties have no attribute at all: `textContent`, `children`, `selectionStart`, `scrollTop`, an input's `files` and `validity`. Equally, a custom attribute such as `tooltip="Hi"` has no property: `el.tooltip` is `undefined`. Assigning `el.tooltip = 'Hi'` creates an ordinary JavaScript property (an "expando") on that object, which is invisible to CSS and to `outerHTML`. For custom data, use `data-*` attributes and `dataset`, covered next.

| Kind | Attribute ↔ property | Example |
|---|---|---|
| Plain reflection | Both ways, same value | `id`, `title`, `lang` |
| Renamed | Both ways | `class` ↔ `className`, `for` ↔ `htmlFor` |
| Boolean | Presence ↔ `true`/`false` | `disabled`, `hidden`, `required` |
| Transformed | Property normalises | `href` (absolute URL), `type`, `maxLength` |
| Default vs current | Attribute = `defaultValue` / `defaultChecked` | `value`, `checked` |
| Property only | No attribute | `textContent`, `scrollTop` |

### Which to use

Use **properties** for element state in application logic, because they are typed and reflect what the user sees. Use **attributes** when the markup itself matters: for CSS attribute selectors, accessibility attributes, serialising markup, or custom data. Frameworks make this choice for you, which is why React's `value` prop sets the property, and why it has a separate `defaultValue` prop for uncontrolled inputs.

## data-* & dataset {#b3-dataset}

**`data-*` attributes** are the HTML Standard's sanctioned way to attach custom data to an element: any attribute whose name starts with `data-` is valid on any element and is ignored by the browser's rendering. **`dataset`** is the property that exposes them to JavaScript as a map-like object (`DOMStringMap`), with names converted from kebab-case to camelCase.

```js title="dataset-basics.js"
document.body.innerHTML =
  '<li id="item" data-id="42" data-user-name="ada" data-in-stock="true">Book</li>';
const item = document.getElementById('item');

console.log(item.dataset.id, item.dataset.userName, item.dataset.inStock);
console.log(typeof item.dataset.id, item.dataset.inStock === true);

item.dataset.priceCents = 1999;
delete item.dataset.inStock;
console.log(item.outerHTML);
console.log(Object.keys(item.dataset));
```

```output
42 ada true
string false
<li id="item" data-id="42" data-user-name="ada" data-price-cents="1999">Book</li>
[ 'id', 'userName', 'priceCents' ]
```

### Name conversion

Reading converts `data-user-name` to `userName`: the `data-` prefix is dropped, and each hyphen followed by a lowercase letter becomes the uppercase letter. Writing does the reverse: `priceCents` becomes `data-price-cents`. Because HTML attribute names are lowercased, an attribute written as `data-userName` in markup is stored as `data-username` and appears as `dataset.username`. Setting a dataset key that contains a hyphen followed by a lowercase letter, such as `dataset['user-name']`, throws a `SyntaxError`, since it cannot be converted back unambiguously.

### Everything is a string

The output's `false` is the main pitfall: `dataset` values are **always strings**. `"true"` is not `true`, `"42"` is not `42`, and `"false"` is truthy. Convert explicitly when reading:

```js title="dataset-types.js"
document.body.innerHTML = '<div data-count="3" data-active="false" data-tags=\'["a","b"]\'></div>';
const d = document.querySelector('div').dataset;

const count = Number(d.count);
const active = d.active === 'true';
const tags = JSON.parse(d.tags);
console.log(count + 1, active, tags.length);
console.log(Boolean(d.active), d.missing);
```

```output
4 false 2
true undefined
```

A missing key reads as `undefined`, unlike `getAttribute`'s `null`. Storing JSON is possible but should stay small; large or frequently changing data belongs in JavaScript structures keyed by an id, with only the id in the DOM.

### What data attributes are good for

The main uses are linking DOM nodes to data (`data-id` read in a delegated click handler, [[b3-event-delegation]]), giving scripts and tests stable hooks (`data-testid`, `data-js="cart"`) independent of styling classes, and exposing state to CSS. CSS can select on them, `[data-state="open"]`, and display them, `content: attr(data-label)`, so a script can change one attribute and let the stylesheet handle the appearance. Since `dataset` writes are attribute writes, they show in DevTools and in `outerHTML`, which helps debugging, and they trigger style recalculation if a selector uses them.

Do not store secrets or authoritative state there: any user can read and edit attributes in DevTools, and a server must never trust a price read from `data-price`.

## classList {#b3-classlist}

**`classList`** is a `DOMTokenList`: a live, set-like view of an element's `class` attribute with methods to add, remove, toggle, test and replace individual classes. It exists because the alternative, editing the `className` string, requires splitting, de-duplicating and re-joining a space-separated list by hand, which is error-prone.

```js title="classlist-basics.js"
document.body.innerHTML = '<div id="panel" class="panel"></div>';
const panel = document.getElementById('panel');
const cl = panel.classList;

cl.add('open', 'large', 'open');            // duplicates are ignored
console.log(panel.className);
cl.remove('large', 'not-there');            // removing a missing class is fine
console.log(cl.contains('open'), cl.length, cl[0]);

console.log(cl.toggle('open'), panel.className);
console.log(cl.toggle('open', true), cl.toggle('open', true), panel.className);
console.log(cl.replace('panel', 'card'), panel.className);
```

```output
panel open large
true 2 panel
false panel
true true panel open
true card open
```

`add` and `remove` take any number of classes and ignore duplicates and missing names. `toggle(name)` returns `true` if the class is now present. The two-argument form `toggle(name, force)` is the most useful in practice: it **sets** the class to match a boolean, so `el.classList.toggle('active', isActive)` replaces an `if/else` and is idempotent, as the repeated `true` shows. `replace(old, new)` returns whether `old` was present.

### Errors and edge cases

A class token cannot be empty or contain whitespace: `classList.add('')` throws `SyntaxError`, and `classList.add('a b')` throws `InvalidCharacterError`. Pass several arguments instead of one string with spaces. The list is live, so it always reflects the current `class` attribute, and it is iterable: `[...el.classList]` gives an array. `className` is still useful to replace all classes at once (`el.className = 'btn btn-primary'`); on SVG elements, `className` is an `SVGAnimatedString`, so use `classList` or `setAttribute('class', ...)` there.

### Classes over inline styles

The practical rule is: **use classes to change appearance, and keep the visual details in CSS.** A class such as `is-open` names a state; the stylesheet decides what that state looks like, including transitions, media queries and hover rules, which inline styles cannot express. Changing a class also lets designers adjust styling without touching JavaScript. Adding or removing a class triggers a style recalculation for affected elements, which is cheap for a single element but adds up if you toggle classes on thousands of nodes; toggling one class on a common ancestor and using descendant selectors is often cheaper.

`DOMTokenList` also powers `relList` on links and `sandbox` on iframes, with the same methods.

## element.style {#b3-style-property}

**`element.style`** is a `CSSStyleDeclaration` object that represents the element's **inline `style` attribute**. Writing a property such as `el.style.width = '200px'` sets an inline declaration; reading it returns only what is set inline, not the styles that come from stylesheets. To read the value the browser actually uses, call `getComputedStyle(el)`.

```js title="style-basics.js"
document.body.innerHTML =
  '<style>.box { color: red; }</style><div class="box" style="margin-top: 4px">x</div>';
const box = document.querySelector('.box');

box.style.backgroundColor = 'yellow';         // camelCase property
box.style.setProperty('border-top-width', '2px');
box.style.setProperty('--accent', 'teal');    // custom property: setProperty only
box.style.width = 200;                        // no unit: ignored

console.log(box.getAttribute('style'));
console.log(JSON.stringify(box.style.color), box.style.marginTop);
console.log(getComputedStyle(box).color);
```

```output
margin-top: 4px; background-color: yellow; border-top-width: 2px; --accent: teal;
"" 4px
rgb(255, 0, 0)
```

### Writing inline styles

CSS property names are written in camelCase on `style` (`backgroundColor` for `background-color`), or in their CSS form via `setProperty('background-color', ...)`. **Custom properties** (`--accent`) can only be set and read with `setProperty` and `getPropertyValue`, since `style['--accent'] = ...` does not work. Values are strings and must be valid CSS: `width = 200` is rejected silently because `200` without a unit is invalid for `width`, so always include units. An invalid value leaves the previous value in place, which makes such bugs easy to miss.

To remove an inline declaration, assign an empty string (`el.style.width = ''`) or call `removeProperty('width')`. `setProperty` takes an optional third argument, `'important'`, to add `!important`. `el.style.cssText = '...'` replaces all inline declarations at once.

### Reading: inline versus computed

The output shows the distinction. `box.style.color` is empty, because the red colour comes from a stylesheet, not the inline attribute. `getComputedStyle(box).color` returns the final **resolved** value, `rgb(255, 0, 0)`, normalised to a canonical form (colours as `rgb()`, many lengths in `px`). Computed styles are read-only and live: the returned object updates as styles change.

Reading computed styles has a cost: like `innerText` and `offsetWidth`, it needs up-to-date style (and, for layout-dependent values such as `width` on an `auto`-sized element, layout), so reading right after writing forces that work synchronously ([[b3-layout-thrashing]]). Read first, then write, in batches.

### When inline styles are the right tool

Inline styles have the highest priority short of `!important`, and they apply to one element. That makes them right for **truly dynamic values** computed at runtime: the position of a dragged element, the width of a progress bar, a colour picked by the user. Even then, a common pattern is to set a single custom property inline and let CSS use it:

```js title="custom-property-pattern.js"
document.body.innerHTML = '<div class="progress"><div class="bar"></div></div>';
const progress = document.querySelector('.progress');

function setProgress(fraction) {
  progress.style.setProperty('--progress', String(Math.min(1, Math.max(0, fraction))));
}
setProgress(0.42);
// CSS: .bar { transform: scaleX(var(--progress)); transform-origin: left; }
console.log(progress.style.getPropertyValue('--progress'));
```

```output
0.42
```

The script owns the number; the stylesheet owns how it is drawn, including transitions. Using `transform` instead of `width` also lets the browser animate it on the compositor without layout ([[b3-transform-opacity-compositing]]). For static appearance changes, use a class instead of `style`. Note that a strict Content Security Policy with `style-src` lacking `'unsafe-inline'` blocks inline `style` *attributes* in markup, but styles set through the `style` property from script are still allowed ([[b3-csp-style-src]]).

## How it works internally

Each element stores its attributes in an internal list of name-value pairs. Reflected properties are getters and setters defined by the element's interface: `button.disabled` is a getter that checks whether the `disabled` attribute exists, and its setter adds or removes it. Every attribute change, through any API, queues a `MutationObserver` record of type `attributes` and may invalidate style if any selector depends on that attribute (engines track which attribute names appear in selectors to keep this cheap). `classList` and `dataset` are thin views over the `class` and `data-*` attributes, created once per element and kept in sync.

`element.style` is a parsed view of the `style` attribute: writing a property re-serialises the declarations into the attribute, and changing the attribute re-parses it. `getComputedStyle` returns an object backed by the engine's computed style for the element, which it must bring up to date before answering.

## In real systems

Frameworks map their props onto these APIs: React sets most DOM props as properties, falls back to attributes for unknown names and `data-*`/`aria-*`, and accepts `className` and a `style` object of camelCase keys. Vue's `:class` and `:style` bindings compile to the same `classList`-like and `style` writes. Accessibility work relies on attributes, because assistive technology reads ARIA attributes such as `aria-expanded` and `aria-pressed`, so a disclosure button must update `aria-expanded` with `setAttribute` in addition to any class ([[b3-a11y-roles]]). Testing tools use `data-testid` hooks and `toHaveAttribute` assertions. Design systems prefer state classes or `data-state` attributes over inline styles so that themes and dark mode remain pure CSS.

## Common mistakes

**Testing a boolean attribute with `getAttribute`.** `''` is falsy and `"false"` is truthy; use `hasAttribute` or the boolean property.

**Using `setAttribute('value', ...)` to change what an input shows.** It changes the default; set the `value` property.

**Expecting `dataset` values to be numbers or booleans.** They are strings; convert them.

**Editing `className` as a string to add a class.** Duplicates and missing spaces creep in; use `classList`.

**Reading `el.style.x` to learn an element's style.** It only shows inline styles; use `getComputedStyle`.

**Forgetting units in `style`.** `el.style.top = 10` is ignored; write `'10px'`.

**Putting authoritative data in attributes.** Users can edit them; the server must validate.

## Interview perspective

"What is the difference between an attribute and a property?" is a classic. The strong answer: attributes are strings in the markup; properties are typed members of the object; many reflect each other, but `value` and `checked` represent current state while their attributes are only defaults (`defaultValue`, `defaultChecked`); and properties can transform values (`href` absolute, `type` normalised). Interviewers also ask why `class` is `className`, how `dataset` converts names, and the difference between `el.style` and `getComputedStyle`. A practical follow-up: "Implement a toggle button that is accessible", where updating `aria-pressed` and a class together, with `classList.toggle(name, force)`, is the signal they look for.

## Practice

1. Write `serializeForm(form)` that returns the *current* values of all inputs, then explain why `form.outerHTML` would not work.
2. Build a tab component where the active tab is stored only in `data-active-tab` on the container and CSS shows the right panel with attribute selectors.
3. Write `setSize(el, { width, height })` that accepts numbers and sets valid inline styles, removing a dimension when passed `null`.

```quiz
Q: A user types "Grace" into `<input id="n" value="Ada">`. What do `n.value` and `n.getAttribute('value')` return?
- [ ] Both return "Grace"
- [ ] Both return "Ada"
- [x] `n.value` is "Grace"; `getAttribute('value')` is "Ada"
- [ ] `n.value` is "Ada"; `getAttribute('value')` is "Grace"
> For inputs, the `value` attribute is only the default (also readable as `defaultValue`). The `value` property is the current state, which changes as the user types. Typing never rewrites the attribute.
```

```quiz
Q: `<div data-visible="false">` — what does `if (div.dataset.visible) show()` do?
- [x] Calls `show()`, because `"false"` is a non-empty, truthy string
- [ ] Does not call `show()`, because `dataset` converts it to the boolean `false`
- [ ] Throws, because `dataset.visible` is not a valid property name
- [ ] Does not call `show()`, because `dataset.visible` is `undefined`
> `dataset` values are always strings. The string `"false"` is truthy, so the condition passes. Compare explicitly, as in `div.dataset.visible === 'true'`.
```

```quiz
Q: A stylesheet sets `.box { color: red }` and nothing is set inline. What is `box.style.color`?
- [ ] "red"
- [ ] "rgb(255, 0, 0)"
- [x] An empty string
- [ ] `undefined`
> `element.style` reflects only the inline `style` attribute. Styles from stylesheets are visible through `getComputedStyle(box).color`, which would give `rgb(255, 0, 0)`.
```

## Quick revision {#quick-revision}

- `getAttribute` → string or `null`; `setAttribute` stringifies; `removeAttribute`; `hasAttribute`; `toggleAttribute(name, force?)`; `getAttributeNames()`, `attributes`.
- HTML attribute names are case-insensitive (lowercased). Boolean attributes: presence = true; remove to turn off; `"false"` still means on.
- Attributes are markup strings; properties are typed object members. Many reflect (`id`, `title`, `hidden`, `disabled`); renamed: `class`/`className`, `for`/`htmlFor`.
- Transformed: `a.href` absolute URL, `input.type` normalised, numeric properties parsed.
- `value`/`checked` properties = current state; attributes = defaults (`defaultValue`, `defaultChecked`); `innerHTML` shows only attributes; CSS `:checked` not `[checked]`.
- `dataset`: `data-user-name` ↔ `dataset.userName`; values always strings; missing → `undefined`; `delete` removes.
- `classList`: `add`/`remove` (variadic, idempotent), `toggle(name, force)`, `contains`, `replace`; no spaces or empty tokens.
- `el.style` = inline only; camelCase or `setProperty('kebab-case')`; custom props need `setProperty`; units required; `''` removes.
- `getComputedStyle(el)` = resolved values, read-only, can force style/layout.
- Prefer classes or `data-state` for appearance; inline style or a custom property for runtime values.

## Key takeaways {#key-takeaways}

- Attributes describe the markup; properties describe the live object; know which one you are reading.
- For form controls, properties hold the current state and attributes only hold defaults.
- `dataset` is the right home for custom data, but everything in it is a string.
- `classList.toggle(name, force)` is the cleanest way to sync a class with a boolean.
- `element.style` writes inline styles and reads only inline styles; use `getComputedStyle` to read real values, and prefer classes for anything that is not computed at runtime.
