---
summary: Semantic HTML means choosing elements for what they are rather than how they look, so browsers, screen readers and search engines can understand a page's structure and controls for free. You will learn how elements map to roles, how landmarks and headings make a page navigable, and how to build forms that every user can fill in.
difficulty: beginner
minutes: 45
objectives:
  - Explain how an HTML element's semantics reach assistive technology through the accessibility tree
  - Choose between button and a, section and div, table and grid layouts by meaning rather than appearance
  - Structure a page with landmarks and a sequential heading hierarchy, and explain which elements become landmarks and when
  - Build a form whose inputs have programmatic labels, grouped options, helpful autocomplete and announced errors
  - Debug a "div soup" component by listing what a keyboard or screen reader user loses
---

## Introduction

Open any web page and you see a header, a menu, an article and some buttons. A screen reader user does not see any of that. Their software reads a structured description of the page that the browser builds from the HTML, and the quality of that description depends almost entirely on which elements the author chose. A `<button>` is announced as "Save, button" and can be reached with Tab and pressed with Enter or Space. A `<div>` styled to look identical is announced as "Save" — plain text — and cannot be reached from the keyboard at all.

**Semantic HTML** is the practice of picking the element whose *meaning* matches the content: `<nav>` for a block of navigation links, `<h2>` for a section heading, `<button>` for something that performs an action, `<table>` for tabular data. The browser attaches built-in behaviour and meaning to each of these elements. Using them correctly gives you keyboard support, screen reader announcements, better search-engine understanding, sensible default styles and code that other developers can read — without writing a line of JavaScript or a single ARIA attribute.

The opposite is often called **div soup**: a page built from `<div>` and `<span>` with classes and click handlers. It may look fine, but it has no structure that software can use. This lesson explains what semantics are, how they reach users, and then covers the two areas where they matter most: page structure (landmarks and headings) and forms.

## Before you start

- **The DOM** — HTML is parsed into a tree of element nodes. See [[b3-dom]].
- **Accessibility roles** — every element exposed to assistive technology has a role such as `button` or `heading`. [[b3-a11y-roles]] and [[b3-a11y-tree-construction]] go deeper; this lesson explains enough to follow.
- **Basic CSS** — you should know that appearance comes from CSS, independently of which element you use. See [[b5-display]].

## The intuition

Think of a printed textbook. It has a title page, a table of contents, chapters with numbered headings, figures with captions and an index. You can skim it because the structure is visible: big bold text means a new chapter, and the contents page tells you where everything is.

HTML semantics are that structure made explicit for machines. A sighted reader infers "this is a heading" from size and weight; a screen reader cannot see font size, so it relies on the element being an `<h2>`. A sighted reader recognises a navigation bar by its position; software recognises it because it is a `<nav>`. The visual design and the semantic structure should tell the same story, through two different channels.

The analogy has a limit: a book is read passively, but a web page is also operated. Semantics carry *behaviour* too — a `<button>` is focusable and responds to the keyboard, a `<details>` element opens and closes, an `<a href>` can be opened in a new tab. Those behaviours are part of the meaning.

## How semantics reach the user

When the browser parses HTML it builds the DOM, and alongside it an **accessibility tree**: a simplified tree containing, for each meaningful node, a **role** (what kind of thing it is), an **accessible name** (what it is called), a **state** (checked, expanded, disabled…) and its relationships. Operating systems expose this tree through accessibility APIs, and assistive technologies such as screen readers (NVDA, JAWS, VoiceOver, TalkBack), voice-control software and switch devices read it.

```mermaid title="From markup to the user"
flowchart LR
  A["HTML source"] --> B["DOM tree"]
  B --> C["Accessibility tree: role, name, state"]
  C --> D["Platform accessibility API"]
  D --> E["Screen reader, voice control, switch access"]
  B --> F["Render tree"] --> G["Pixels on screen"]
```

Each HTML element has an **implicit role** defined by the HTML-AAM and ARIA in HTML specifications. Some common mappings:

| Element | Implicit role | What the user gets |
|---|---|---|
| `<button>` | `button` | Focusable, Enter and Space activate, announced as a button |
| `<a href="…">` | `link` | Focusable, Enter follows it, appears in the screen reader's links list |
| `<a>` without `href` | none (generic) | Not focusable, not a link — a common bug |
| `<h1>`–`<h6>` | `heading` with level 1–6 | Listed in the headings menu, jumpable with a single key |
| `<ul>`, `<ol>` | `list` | "List, 5 items" announced, so users know how much there is |
| `<nav>` | `navigation` | A landmark the user can jump to |
| `<main>` | `main` | A landmark; target of skip links |
| `<table>` with headers | `table` | Row and column headers announced as the user moves between cells |
| `<div>`, `<span>` | `generic` | Nothing — no role, no behaviour |

The final row is the point: `<div>` is not wrong, it is *neutral*. It is the right choice for layout wrappers and styling hooks, and the wrong choice for anything a user must recognise or operate.

## Choosing elements by meaning

### Button or link

The most frequent semantic mistake is confusing buttons and links. The rule is about **behaviour, not appearance**: a link *navigates* to a URL (another page, or a fragment on this page); a button *performs an action* on the current page (submits a form, opens a dialog, toggles a menu, deletes an item). You can style either to look like the other.

```html title="Button versus link"
<!-- Navigates: it has a destination, can be opened in a new tab, bookmarked -->
<a href="/orders/42">View order</a>

<!-- Acts on this page: no destination -->
<button type="button" id="delete">Delete order</button>

<!-- Wrong: an action dressed as a link. Middle-click opens a useless tab,
     and screen readers announce "link" for something that does not navigate. -->
<a href="#" onclick="deleteOrder()">Delete order</a>
```

Two details matter in practice. First, a `<button>` inside a `<form>` defaults to `type="submit"`, so a "Cancel" button without `type="button"` submits the form. Second, the keyboard behaviour differs: links activate on Enter only, buttons on both Enter and Space. Users who know this rely on it.

Compare what a `<div>` "button" costs. To match a real button you would need `role="button"`, `tabindex="0"`, a keydown handler for Enter and Space (Space activating on key *up*), disabled handling and focus styles. Missing any of those leaves some users stuck. The native element ships all of it; that comparison is examined further in [[b5-aria-when-not]].

### Section, article, aside or div

`<article>` is for content that would make sense on its own if syndicated — a blog post, a comment, a product card in a feed. `<section>` groups a thematic part of a document and should normally begin with a heading; if you cannot think of a heading for it, it is probably a `<div>`. `<aside>` holds content tangentially related to its surroundings, such as a sidebar or a pull quote. Their landmark behaviour is covered in the next section.

### Lists, tables and other content elements

Use `<ul>` and `<ol>` for groups of similar items, including navigation menus — screen readers announce the item count, which helps users decide whether to listen to all of it. Use `<dl>` for term–description pairs such as metadata. Use `<table>` for data with rows and columns, with `<th scope="col">` or `<th scope="row">` for headers and `<caption>` for a title; never use tables for page layout, and never build data tables out of `<div>`s, because users lose the ability to move by row and column and hear the headers. Other elements with useful built-in meaning include `<time datetime="2026-11-28">`, `<figure>` with `<figcaption>`, `<blockquote>`, `<code>`, `<abbr title="…">`, and `<details>`/`<summary>` for a disclosure widget that opens and closes without JavaScript.

Images need an `alt` attribute: a short text equivalent for informative images (`alt="Bar chart: sales doubled in Q3"`), or an empty `alt=""` for decorative ones so screen readers skip them. Omitting `alt` entirely is worse than either, because many screen readers then read the file name.

### Default styles are not the meaning

Semantic elements come with default styles — headings are bold and large, lists have bullets. Those defaults are a convenience, not a contract. If a design needs a small heading, keep the `<h2>` and change its font size; do not pick `<h5>` because it looks right. If a menu should not have bullets, remove them with CSS (`list-style: none`) and keep the list. One caveat: Safari with VoiceOver has historically dropped list semantics for lists styled with `list-style: none`; adding `role="list"` to the `<ul>` restores them where list semantics matter.

## Landmarks and document outline {#b5-landmarks}

**Landmarks** are large regions of a page that assistive technology can list and jump between: the banner at the top, the navigation, the main content, the footer and a few others. **Document outline** is the heading structure — the `<h1>`–`<h6>` hierarchy that acts like a table of contents. Together they let a screen reader user do what a sighted user does at a glance: understand the shape of a page and go straight to the part they want.

### Why they matter

Screen reader users rarely listen to a page from top to bottom. Surveys of screen reader users (WebAIM's long-running survey is the best known) consistently find that navigating by headings is the most common way to find information, and that landmark navigation is widely used too. In NVDA the `D` key moves to the next landmark and `H` to the next heading; VoiceOver offers a rotor listing both. On a page without them, the only option is to move element by element through everything — the header, the whole menu, every link — before reaching the content.

### Which elements create landmarks

| Element | Landmark role | Condition |
|---|---|---|
| `<header>` | `banner` | Only when it is not inside `<article>`, `<aside>`, `<main>`, `<nav>` or `<section>` |
| `<nav>` | `navigation` | Always |
| `<main>` | `main` | Always; one visible `<main>` per page |
| `<aside>` | `complementary` | At body level or inside `<main>`; when nested in `<article>`, `<section>`, `<nav>` or another `<aside>`, current specs (HTML-AAM) require an accessible name, and browsers have adopted this at different times |
| `<footer>` | `contentinfo` | Only when it is not inside `<article>`, `<aside>`, `<main>`, `<nav>` or `<section>` |
| `<section>` | `region` | Only when it has an accessible name (`aria-labelledby` or `aria-label`) |
| `<form>` | `form` | Only when it has an accessible name |
| `<search>` | `search` | Always; supported in current Chrome, Edge, Firefox and Safari since 2023 |

The conditions are what most people miss. A `<header>` inside an `<article>` is just the article's header, not the page banner; that is why you can use `<header>` in every card without creating dozens of banners. Similarly, an unnamed `<section>` is not a landmark at all — it behaves like a `<div>` for navigation purposes. Name a section only if it is important enough that users should be able to jump to it; too many landmarks make the list as useless as none.

```html title="A page skeleton with landmarks"
<body>
  <a class="skip-link" href="#content">Skip to main content</a>

  <header>                                   <!-- banner -->
    <a href="/">Acme</a>
    <nav aria-label="Primary">              <!-- navigation "Primary" -->
      <ul>
        <li><a href="/products" aria-current="page">Products</a></li>
        <li><a href="/pricing">Pricing</a></li>
      </ul>
    </nav>
    <search>                                 <!-- search -->
      <form action="/search">
        <label for="q">Search</label>
        <input id="q" name="q" type="search">
      </form>
    </search>
  </header>

  <main id="content" tabindex="-1">          <!-- main -->
    <h1>Products</h1>
    <article>
      <header><h2>Anvil 3000</h2></header>  <!-- not a banner: inside article -->
      <p>…</p>
    </article>
  </main>

  <aside aria-labelledby="related">          <!-- complementary -->
    <h2 id="related">Related guides</h2>
  </aside>

  <footer>                                   <!-- contentinfo -->
    <nav aria-label="Footer">…</nav>        <!-- second navigation, distinguished by name -->
  </footer>
</body>
```

Walk through the choices. There are two `<nav>` elements, so each gets an `aria-label`; a screen reader then lists "Primary navigation" and "Footer navigation" rather than two identical entries. Do not include the word "navigation" in the label, because the role is announced already. `aria-current="page"` tells assistive technology which link is the current page, which a sighted user sees from highlighting. The skip link is the first focusable element: keyboard users press Tab once and Enter, and focus jumps past the header to `<main>`. The `tabindex="-1"` on `<main>` makes it a valid focus target in browsers that would otherwise only scroll. Every piece of content sits inside some landmark, so nothing is stranded where landmark navigation cannot reach it.

### Headings and the outline

Headings form the outline. The rules are short:

1. Give each page one `<h1>` describing its main content — usually the page title, not the site logo.
2. Do not skip levels on the way down: an `<h2>` section's subsections are `<h3>`, not `<h4>`. Going back up (from `<h4>` to `<h2>`) is fine.
3. Choose levels by structure, never by size. Size is CSS.
4. Every heading should describe what follows. "More" or "Section 2" is useless out of context, and headings are often heard out of context in a headings list.

A word on history. The HTML5 drafts described an **outline algorithm** under which every `<section>` started a new nesting level, so you could use `<h1>` everywhere and the browser would compute the real levels. No browser or screen reader ever implemented it, and the algorithm was removed from the HTML Standard in 2022. Some browsers also shrink the default font size of an `<h1>` nested in `<section>`/`<article>`, which made the myth look real, but the accessibility tree has always reported such a heading as level 1. Write explicit, correct heading levels.

> [!MISTAKE] Using headings for styling
> Marking up a card's price as `<h4>` because it should be bold, or a footer slogan as `<h2>` because it should be big, injects fake entries into the headings list. Users jumping by heading land on "$19.99" with no idea what it belongs to. Use a `<p>` with a class.

## Accessible HTML forms {#b5-accessible-html-forms}

An **accessible form** is one that everyone can understand, fill in and submit, including people using screen readers, keyboards, voice control, magnifiers or autofill. Almost all of it comes from four native features used correctly: labels, groups, input types with `autocomplete`, and error messages associated with their fields. Forms are where inaccessible markup does the most damage, because a user who cannot complete checkout or sign-up is blocked entirely.

### Every control needs a programmatic label

A **programmatic label** is one the browser can associate with the control, so it becomes the control's accessible name. There are two native ways:

```html title="Two ways to label an input"
<!-- Explicit: for matches the input's id -->
<label for="email">Email address</label>
<input id="email" name="email" type="email" autocomplete="email">

<!-- Implicit: the input is inside the label -->
<label>
  <input type="checkbox" name="terms"> I agree to the terms
</label>
```

Association does three things. Screen readers announce "Email address, edit text" on focus. Clicking the label focuses the input, or toggles the checkbox — a much larger target for users with tremors or on touch screens. And voice-control users can say "click Email address". Explicit `for`/`id` is the more robust choice and works with any layout.

A `placeholder` is not a label. It disappears as soon as the user types, so people with memory or attention difficulties lose the prompt; its default grey text usually fails contrast; and support for it as an accessible name is a fallback only. Use a visible label, and use the placeholder, if at all, for an example format. If a design truly has no visible label — a search box with a magnifier button — give it a visually hidden label or `aria-label`, but prefer visible text.

### Group related controls with fieldset and legend

Radio buttons and related checkboxes need a group label as well as individual labels; otherwise a user hears "Yes, radio button, 1 of 2" with no idea what the question was.

```html title="A radio group"
<fieldset>
  <legend>Delivery speed</legend>
  <label><input type="radio" name="speed" value="std" checked> Standard (3–5 days)</label>
  <label><input type="radio" name="speed" value="exp"> Express (next day)</label>
</fieldset>
```

The `<fieldset>` has the `group` role and its `<legend>` becomes the group's name, which screen readers announce when focus enters the group. Native radio buttons sharing a `name` also give you arrow-key movement between options and a single Tab stop for the group — behaviour that is tedious to rebuild by hand.

### Input types, autocomplete and required

The `type` attribute changes behaviour as well as validation: `type="email"`, `tel`, `url` and `number` bring up suitable on-screen keyboards on phones, and `type="date"` provides a native picker. The `autocomplete` attribute tells browsers and password managers what a field is for — `name`, `email`, `street-address`, `postal-code`, `cc-number`, `current-password`, `new-password`, `one-time-code`. That saves typing for everyone and is required by WCAG 2.1 success criterion 1.3.5 (Identify Input Purpose) for fields collecting information about the user. `required` marks a field as mandatory, is announced by screen readers and blocks submission until filled. Show the requirement visibly too (the word "required", or an asterisk explained at the top of the form).

### Errors that everyone can perceive

When validation fails, a sighted user sees red text under a field. A screen reader user must be told too, and a colour-blind user needs more than red.

```html title="An associated error message"
<label for="pc">Postcode</label>
<input id="pc" name="postcode" autocomplete="postal-code"
       aria-invalid="true" aria-describedby="pc-hint pc-err">
<p id="pc-hint">For example, SW1A 1AA</p>
<p id="pc-err">Error: enter a postcode in the format shown.</p>
```

`aria-describedby` lists ids whose text becomes the field's **accessible description**, read after its name and role: "Postcode, edit text, invalid entry, For example SW1A 1AA, Error: enter a postcode…". `aria-invalid="true"` exposes the invalid state. The message says what went wrong and how to fix it, and starts with a text word ("Error") so the meaning does not depend on colour. Set `aria-invalid` only after the user has tried to submit or left the field, not while the form is pristine.

On submit, a good pattern for longer forms is an **error summary**: a box at the top listing each error as a link to its field, with focus moved to the summary so screen readers read it. For short forms, moving focus to the first invalid field works. The browser's built-in constraint validation (`required`, `type`, `pattern`, `min`) is accessible by default, but its bubbles are brief and hard to style, so many teams add `novalidate` to the form and render their own messages with the markup above. The CSS pseudo-class `:user-invalid` (supported across current browsers since 2023) styles fields only after the user has interacted with them, which avoids flagging an empty form as wrong on load. Form submission and validation in the browser are covered in [[b3-form-validation]], and the React side in [[b4-accessible-forms]].

## In real systems

Design systems put semantics in their base components so product teams cannot get them wrong: a `Button` component renders a `<button>` with `type="button"` by default; a `Link` component renders `<a>`; a `TextField` generates an id and wires up `<label for>`, hint and error with `aria-describedby`. Page layouts are templates with `<header>`, `<main>` and `<footer>` already in place, plus a skip link. Teams then guard the result with automated checks — axe-core in unit or end-to-end tests flags missing labels, duplicate landmarks and skipped heading levels (see [[b4-accessibility-testing]]) — and with manual keyboard and screen reader passes, because tools catch only a fraction of problems.

Search engines also benefit: headings and landmarks help crawlers identify main content, and `<a href>` links are what crawlers follow. A `<div onclick>` "link" is invisible to them.

## Trade-offs and alternatives

Semantic HTML has very few downsides. Default styles sometimes fight a design, which a CSS reset handles. Some native controls, notably `<select>` and date inputs, have historically been hard to style, which tempts teams to rebuild them from `<div>`s; the rebuilt version then needs ARIA and extensive scripting to approach the native one's accessibility (see [[b5-aria]]). Newer platform features — `appearance: base-select` for customisable selects in Chromium, `<dialog>`, the `popover` attribute — reduce the reasons to rebuild. The only real alternative to semantic HTML is ARIA layered on generic elements, which is more code with more ways to fail.

## Common mistakes

- **Clickable `<div>`s and `<span>`s.** Not focusable, not announced, no keyboard. Use `<button>`.
- **`<a>` without `href` or with `href="#"` for actions.** Use a `<button>`; an anchor without `href` is not even a link.
- **Multiple `<main>` elements or none.** One visible `<main>` per page, wrapping the primary content.
- **Unnamed duplicate landmarks.** Two `<nav>`s need distinct `aria-label`s.
- **Skipped or decorative headings.** Choose levels by structure; style with CSS.
- **Placeholder as label.** Add a visible `<label>`.
- **Radio groups without `<fieldset>`/`<legend>`.** The question is lost.
- **Errors shown only in red.** Add text, associate it with `aria-describedby`, and set `aria-invalid`.

## Interview perspective

**"When do you use a button versus a link?"** By behaviour: a link navigates to a URL; a button triggers an action on the page. Mention keyboard differences (Space activates buttons only) and that `<button>` in a form defaults to submit.

**"What is a landmark, and does every `<section>` create one?"** Landmarks are regions users can jump between. `<section>` only becomes a `region` landmark when it has an accessible name, and `<header>`/`<footer>` are banner/contentinfo only when not nested in sectioning content or `<main>`.

**"How would you make a form accessible?"** Labels associated with `for`/`id`, `<fieldset>`/`<legend>` for groups, correct `type` and `autocomplete`, visible required indicators, errors in text tied with `aria-describedby` and `aria-invalid`, focus moved to an error summary or first error on submit. A strong answer adds testing with keyboard and a screen reader.

## Practice

1. Take a component of yours built from `<div>`s. List every element, its implicit role and what a keyboard user can do with it. Rewrite it with native elements and repeat the list.
2. Open a news site's page and list its headings in order (browser extensions such as a headings outliner help). Find one skipped level or decorative heading and propose the fix.
3. Write a sign-up form with name, email, password and a "how did you hear about us" radio group. Add correct `autocomplete` values and an error state for the email field.

```quiz
Q: A page has `<section class="pricing">` with no heading id reference or aria-label. What does a screen reader's landmark list show for it?
- [ ] A "region" landmark called "pricing"
- [x] Nothing — an unnamed section is not exposed as a landmark
- [ ] A "complementary" landmark
> `<section>` maps to the `region` role only when it has an accessible name, from `aria-labelledby` or `aria-label`. Class names are never used as names. Without a name it is a generic grouping, which keeps landmark lists short.
```

```quiz
Q: Why is `<label for="email">` better than a placeholder of "Email" for labelling an input?
- [ ] Placeholders are not rendered by Safari
- [ ] Labels are required for the form to submit
- [x] The label stays visible, becomes the accessible name and enlarges the click target; a placeholder vanishes on typing
> A placeholder disappears as soon as the user types, often fails contrast and is only a fallback source for the accessible name. A real label is persistent, announced reliably and clickable to focus the field. Forms submit either way, so that option is wrong.
```

```quiz
Q: Inside a blog post, `<article><header><h2>Title</h2></header>…</article>`. Does that `<header>` add a second "banner" landmark?
- [ ] Yes, every header is a banner
- [x] No — a header nested in article, aside, main, nav or section has no banner role
- [ ] Only if it contains a nav
> The `banner` mapping applies only to a `<header>` scoped to the body. Nested headers are generic, which is why components can use `<header>` freely without cluttering the landmark list.
```

## Quick revision {#quick-revision}

- Semantics = element meaning + built-in behaviour, exposed via the accessibility tree (role, name, state).
- `<div>`/`<span>` are generic: fine for layout, wrong for controls or structure.
- Link navigates (`<a href>`, Enter); button acts (`<button>`, Enter + Space; defaults to submit in forms).
- Landmarks: header→banner and footer→contentinfo only at body scope; nav, main, aside, search always; section and form only when named.
- Name duplicate landmarks (`aria-label="Primary"`); one `<main>`; skip link to `#content`.
- Headings: one `<h1>`, no skipped levels downward, levels by structure not size; the HTML5 outline algorithm was never implemented and was removed in 2022.
- Forms: `<label for>` on every control; `<fieldset>`/`<legend>` for groups; `type` + `autocomplete`; visible required marker.
- Errors: text message, `aria-describedby`, `aria-invalid="true"`, focus to error summary or first error; `:user-invalid` for styling after interaction.
- Images: meaningful `alt`, or `alt=""` for decorative.

## Key takeaways {#key-takeaways}

- Choose elements for what content is and does; appearance belongs to CSS.
- Native elements give keyboard support, announcements and behaviour that ARIA and scripts can only imitate.
- Landmarks and a clean heading hierarchy are how screen reader users navigate a page, so they are structure, not decoration.
- Several elements become landmarks only under conditions — know them so you neither miss landmarks nor create clutter.
- An accessible form is mostly labels, groups, autocomplete and associated error text — all plain HTML.
- Verify with the keyboard and a screen reader; automated tools find only part of the problems.
