---
summary: The CSS content-visibility property lets the browser skip style, layout and paint for parts of the page the user cannot currently see, while keeping them in the DOM, the accessibility tree and find-in-page. You will learn how it works, how to give skipped content a size so the page does not jump, and where it helps and hurts.
difficulty: intermediate
minutes: 30
objectives:
  - Explain what rendering work content-visibility auto skips and when the browser resumes it
  - Use contain-intrinsic-size to keep scrollbars and layout stable for skipped content
  - Compare content-visibility hidden with display none and visibility hidden
  - Decide when content-visibility is a better tool than virtualization or lazy loading
  - Detect and debug skipped content with JavaScript events and DevTools
---

## Introduction

A long page — a blog archive, a documentation page, a product list with 300 items — has to be styled, laid out and painted in full before the browser can show the first screen, even though the user sees only the top. All that work for content far below the fold lengthens the initial render and every later layout.

`content-visibility` is a CSS property that lets you tell the browser: "Do not do rendering work for this element's contents until they are needed." With `content-visibility: auto`, the browser skips style, layout and paint for an element's children while the element is far from the viewport, and does the work just in time as the user scrolls towards it. The content stays in the DOM, stays available to screen readers and is still found by find-in-page — which is what makes it different from hiding things.

It is supported in Chrome and Edge 85+, Firefox 125+ and Safari 18+, which made it Baseline in 2024. In older browsers the property is ignored and the page renders normally, so it is a safe progressive enhancement.

## Before you start

- **The rendering pipeline** — style, layout, paint. See [[b3-critical-rendering-path]] and [[b3-render-tree]].
- **Hiding elements** — how `display: none` and `visibility: hidden` change rendering. See [[b3-display-none-visibility]].
- **CSS containment** — the `contain` property, which `content-visibility` builds on. See [[b3-contain-property]].

## The intuition

A library does not keep every book open on a desk. Books stay on the shelves, catalogued and findable, and a book is opened only when someone walks up to read it. `content-visibility: auto` puts off-screen sections on the shelf: they exist, the catalogue (DOM and accessibility tree) knows about them, but the expensive work of laying them open happens only when the reader approaches. The analogy breaks in one respect: the shelf needs to know roughly how thick each book is, or the shelves will be the wrong length — that is what `contain-intrinsic-size` is for.

## The three values

| Value | Contents rendered? | In accessibility tree / find-in-page? | Typical use |
|---|---|---|---|
| `visible` | Yes, always | Yes | Default |
| `auto` | Only when the element is near the viewport, focused or selected | Yes | Long pages with many off-screen sections |
| `hidden` | Never, until the value changes | No | Hidden UI whose rendering state you want to keep cheaply |

With **`auto`**, the element itself is always rendered as a box; only its *contents* are skipped while it is "not relevant to the user". The specification defines relevance as being close to the viewport (browsers use a margin, so work starts before the element scrolls into view), containing focus, containing the selection, or being in the top layer. When relevant, rendering happens as normal.

With **`hidden`**, the contents are skipped always. It looks like `display: none` on the children, but the browser can keep the cached rendering state, so showing the content again can be cheaper than re-creating boxes from scratch. Unlike `auto`, hidden content is not focusable, not searchable and not in the accessibility tree. The `hidden="until-found"` HTML attribute uses this value, and the browser removes it automatically when find-in-page or a fragment link targets the content.

## How it works internally

When contents are skipped, the browser applies **containment** to the element: `contain: layout style paint` always, and `size` containment while skipped. Containment is a promise that nothing inside the element affects anything outside it:

- **Layout containment**: children's positions do not affect the outside, so the browser can lay out the rest of the page without them.
- **Style containment**: counters and quotes inside do not leak out.
- **Paint containment**: nothing inside draws outside the element's box, so off-screen children need no painting.
- **Size containment**: the element's size does not depend on its children — which means the browser can size it *without looking at them*.

That last point is both the source of the speed-up and the main trap. With size containment and no other information, a skipped element is sized as if it were empty: zero height. A list of 200 sections each skipped to zero height would make the page look short, the scrollbar would be wrong, and as each section scrolled into view it would expand and push the scrollbar around.

## contain-intrinsic-size

`contain-intrinsic-size` gives a size-contained element a placeholder size to use while its contents are skipped.

```css title="sections.css"
.article-section {
  content-visibility: auto;
  /* Use 800px tall until rendered; afterwards remember the real height. */
  contain-intrinsic-size: auto 800px;
}
```

The `auto` keyword inside `contain-intrinsic-size` is important. It tells the browser to **remember the last rendered size**: the first time a section is rendered, its real height is recorded, and if it later scrolls away and is skipped again, that real height is used instead of 800 px. So the estimate only needs to be roughly right for sections the user has never seen. The property is a shorthand for `contain-intrinsic-width` and `contain-intrinsic-height`; a single `auto 800px` applies to both axes, but for a block-level section the width comes from its container anyway, so in practice only the height matters. Use `contain-intrinsic-block-size` (or `contain-intrinsic-height`) if you want to set only that axis.

Picking the estimate: measure a few typical sections and use a representative height. If sections vary a lot, set the estimate per type (`.comment` versus `.gallery`). A poor estimate does not break anything; it just makes the scrollbar less accurate until sections are rendered.

## Worked example

This page builds 300 sections with `content-visibility: auto` and reports which ones the browser is currently skipping, using the `contentvisibilityautostatechange` event (Chromium 108+; check current support in other browsers).

```js title="cv-demo.js"
const style = document.createElement('style');
style.textContent = `
  section { content-visibility: auto; contain-intrinsic-size: auto 200px;
            border-bottom: 1px solid #ccc; padding: 8px; }
`;
document.head.append(style);

let rendered = 0;
for (let i = 0; i < 300; i++) {
  const s = document.createElement('section');
  s.innerHTML = `<h2>Section ${i}</h2>` + '<p>Lorem ipsum dolor sit amet.</p>'.repeat(20);
  s.addEventListener('contentvisibilityautostatechange', (e) => {
    rendered += e.skipped ? -1 : 1;
  });
  document.body.append(s);
}

// Report after the first frames have been produced.
setTimeout(() => console.log(`rendering ${rendered} of 300 sections`), 500);
```

```output
rendering 5 of 300 sections
```

This runs in the page preview; it was not run here, and the count depends on the window height and the browser's viewport margin, so expect a small number rather than exactly 5. Scroll down and new sections become rendered as others are skipped. Open DevTools and try find-in-page (Ctrl/Cmd+F) for "Section 250": the browser finds it even though it was skipped, renders it and scrolls to it.

What the example shows: the DOM has 300 sections, but on first render the browser laid out and painted only a handful. The rest cost only a box of the estimated size.

## In real systems

`content-visibility: auto` fits pages built of independent, mostly static sections: article archives, long documentation pages, feeds of cards, chat histories, product listings. web.dev's case study of a travel blog reported rendering time on initial load dropping several-fold after adding it to each story section; the gain depends entirely on how much off-screen content there is.

It is not a replacement for **virtualization** ([[b4-virtualization]]). A virtualized list renders only visible rows *into the DOM*, so 100,000 rows cost only the visible few in memory. `content-visibility` keeps all rows in the DOM; it saves rendering work, not DOM memory or the cost of creating the nodes. For thousands of items, virtualize; for dozens to a few hundred substantial sections, `content-visibility` is far simpler and keeps find-in-page and accessibility working.

## Trade-offs and alternatives

The browser still does some work for skipped elements: they are in the DOM, their own box is laid out at the placeholder size, and scrolling to them triggers style and layout just before they appear, which can cause a short hitch on very fast scrolls with heavy sections. Size containment can change how elements size themselves — an element that should grow with its content cannot while skipped, which is why `contain-intrinsic-size` is needed. And because `paint` containment clips content to the box, decorative overflow (a tooltip or shadow drawn outside the section) is cut off.

Compared with the alternatives: `display: none` removes content from find-in-page and accessibility; lazy-loading with `IntersectionObserver` defers *loading* (network and JavaScript) rather than rendering; virtualization saves DOM size but adds complexity and breaks find-in-page. `content-visibility` is the lightest option when the content is already in the HTML.

## Common mistakes

> [!MISTAKE] Omitting contain-intrinsic-size
> Without a placeholder size, skipped sections collapse to zero height, the scrollbar is wrong, and the page jumps as sections expand. Always pair `content-visibility: auto` with `contain-intrinsic-size: auto <estimate>`.

**Applying it to above-the-fold content.** Content in the first viewport is rendered anyway, so the property gains nothing there and adds containment side effects. Apply it to sections that start off screen.

**Applying it to tiny elements.** Skipping a 40-pixel row saves almost nothing, while the browser still tracks its relevance. Apply it to large containers, not every list item.

**Measuring skipped content.** Reading `offsetHeight` of an element inside a skipped section forces the browser to render it, undoing the benefit. If a script measures every section on load, the property has no effect.

**Expecting it to reduce DOM size.** The nodes are still created and held in memory. For very long lists, use virtualization.

## Interview perspective

**"How would you speed up the initial render of a very long page?"** A strong answer mentions `content-visibility: auto` with `contain-intrinsic-size` for sections, explains that it skips style, layout and paint off screen while keeping DOM, accessibility and find-in-page, and contrasts it with virtualization for truly huge lists.

**"Why does it need `contain-intrinsic-size`?"** Because skipped elements get size containment and would otherwise be sized as empty, breaking the scrollbar and causing jumps.

> [!INTERVIEW] Follow-up: how is `content-visibility: hidden` different from `display: none`?
> Both skip rendering the contents and hide them from accessibility tools, but `hidden` keeps the element's own box and can preserve cached rendering state, making it cheaper to show again. `hidden="until-found"` builds on it so find-in-page can reveal the content.

## Practice

1. Take the demo and remove `contain-intrinsic-size`. Describe what happens to the scrollbar as you scroll, and why.
2. A page has 20 sections, each about 2,000 pixels tall with images and tables. Another has 50,000 table rows. Recommend a technique for each and explain why.
3. Explain why calling `getBoundingClientRect()` on every section in a `load` handler would make `content-visibility: auto` ineffective.

```quiz
Q: What does `content-visibility: auto` skip for an element far from the viewport?
- [ ] Downloading its images
- [ ] Creating its DOM nodes
- [x] Style, layout and paint of its contents
- [ ] Including it in find-in-page
> It skips rendering work for the children while keeping them in the DOM and accessible. It does not prevent DOM creation (the nodes exist) and it keeps the content searchable; deferring downloads is the job of lazy loading.
```

```quiz
Q: Why is `contain-intrinsic-size: auto 600px` better than `contain-intrinsic-size: 600px`?
- [ ] `auto` makes the browser render the element sooner
- [x] `auto` remembers the element's real rendered size and uses it when the element is skipped again
- [ ] `auto` disables size containment
- [ ] There is no difference
> With `auto`, the 600 px estimate is used only until the element has been rendered once; after that, the last real size is reused, so scrolling back up keeps the scrollbar stable.
```

## Quick revision {#quick-revision}

- `content-visibility: visible | auto | hidden`. Baseline 2024 (Chrome 85, Firefox 125, Safari 18); ignored by older browsers.
- `auto`: skip style/layout/paint of contents when not relevant (off screen beyond a margin, not focused, not selected); still in DOM, accessibility tree and find-in-page.
- `hidden`: always skipped; not focusable or searchable; used by `hidden="until-found"`.
- Applies `contain: layout style paint`, plus `size` while skipped → needs `contain-intrinsic-size`.
- `contain-intrinsic-size: auto <estimate>` remembers the last rendered size.
- `contentvisibilityautostatechange` event with `e.skipped`.
- Not virtualization: saves rendering, not DOM memory. Avoid on above-fold, tiny elements, or content you measure.

## Key takeaways {#key-takeaways}

- `content-visibility: auto` defers rendering work for off-screen sections without hiding them from users, assistive technology or search.
- It works through containment, and size containment means you must supply a placeholder size.
- `contain-intrinsic-size: auto` keeps scrollbars stable by remembering real sizes.
- It is the simplest option for long pages with large sections; virtualization remains the tool for huge lists.
