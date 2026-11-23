---
summary: The CSS `will-change` property tells the browser in advance which properties of an element are about to change, so it can prepare, usually by promoting the element to its own compositor layer. You will learn what it actually does in today's browsers, its side effects, and how to apply it only where and when it helps.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what `will-change` asks the browser to do and what the browser may do in response
  - Predict the side effects of `will-change` on stacking contexts, containing blocks and memory
  - Decide when `will-change` helps and when browsers already optimise automatically
  - Apply `will-change` just before an animation and remove it afterwards, from CSS and JavaScript
  - Diagnose overuse with the DevTools Layers panel
---

## Introduction

When an element starts animating its `transform` or `opacity`, the browser usually gives it a compositor layer of its own so the animation can run without repainting (see [[b3-compositing]]). Creating that layer is not free. The element's content has to be rasterized into a new texture and uploaded to the GPU, and that work happens at the very moment the animation begins. For a large element, such as a full-screen menu or a big image, the first frame can be late and the animation visibly stutters at the start.

`will-change` is the CSS property that lets you warn the browser ahead of time:

```css title="menu.css"
.menu { will-change: transform; }
```

It means "the `transform` of this element is likely to change soon". It is a **hint**, defined in the CSS Will Change Module Level 1 and supported in all current major browsers. The specification does not say what the browser must do with the hint; it says the browser may set up whatever optimisations it would use when that property changes. In practice, for `transform` and `opacity`, Chromium, Firefox and Safari promote the element to its own compositor layer in advance, so the rasterization cost is paid before the animation, not during its first frame.

The property is easy to misuse. Because "promote to a layer" sounds like "make faster", it has been sprinkled across stylesheets like a magic speed-up. Each promoted element costs memory and some compositing work, and `will-change` also changes how the element is stacked and how its fixed-position descendants are placed. Used well, it removes a specific startup stutter. Used everywhere, it makes pages slower.

## Before you start

- **Compositor layers and why transform/opacity animate cheaply.** See [[b3-compositor-layers]] and [[b3-transform-opacity-compositing]].
- **Paint and stacking contexts.** See [[b3-paint]] and [[b5-stacking-context]].
- **Layer promotion in general**, including other ways an element gets a layer. See [[b3-layer-promotion]].

## The intuition

Think of a restaurant kitchen told that a party of twelve will arrive at eight. The staff can set the table and prep ingredients in advance, so service is smooth when the guests arrive. If the kitchen is warned about every possible party that might arrive someday, it runs out of tables and prep space, and ordinary service suffers. `will-change` is that reservation: useful when specific and near-term, harmful when made for everything just in case.

## Syntax and values

```css title="will-change-values.css"
.a { will-change: auto; }               /* default: no hint */
.b { will-change: transform; }          /* a CSS property name */
.c { will-change: transform, opacity; } /* several properties */
.d { will-change: scroll-position; }    /* contents will be scrolled */
.e { will-change: contents; }           /* contents will change often */
```

The value is `auto` or a comma-separated list of **animateable features**: CSS property names, `scroll-position`, or `contents`. Shorthand names cover their longhands. A few names are not allowed because they would be meaningless: `will-change` itself, the keywords `all`, `auto`, `initial`, `inherit`, `unset`, `revert` and `default` as feature names, and unknown identifiers, which are ignored.

What browsers do with each hint varies:

| Hint | Typical browser response |
|---|---|
| `transform`, `opacity`, `translate`, `scale`, `rotate` | Promote to a compositor layer ahead of time |
| `filter`, `backdrop-filter` | Often promote, engine-dependent |
| `scroll-position` | Prepare for scrolling, for example rasterize more content beyond the visible area; engine-dependent |
| `contents` | Avoid caching the element's rendering because it changes often; engine-dependent |
| `top`, `left`, `width` and other layout properties | Little or nothing can be prepared; they still need layout every change |

So `will-change: left` does not make a `left` animation compositor-only; it cannot, because `left` affects layout. The hint is only valuable for properties the browser can actually optimise.

## Side effects you get immediately

The specification requires that if a property would create a stacking context, a containing block, or similar when set to a non-initial value, then naming it in `will-change` creates the same effect **right away**, even before the property changes. This keeps the page from visibly jumping when the animation starts. The consequences are:

- **`will-change: transform` or `opacity` creates a stacking context.** Descendants with `z-index` are now stacked within the element, not with the rest of the page. A dropdown inside it may end up behind a sibling it used to cover.
- **`will-change: transform` (and `filter`, `perspective`) makes the element the containing block for `position: fixed` descendants.** A "fixed" modal rendered inside a card with `will-change: transform` no longer sticks to the viewport; it scrolls with the card.

These effects apply even if the browser chooses not to create a layer, so `will-change` can change layout and stacking behaviour on its own. Check for them whenever adding the property to an element with positioned descendants.

## Memory and compositing cost

A promoted layer holds rasterized tiles of roughly width × height × 4 bytes. A 1200 × 800 panel is about 3.8 MB, and on a high-density display with a device pixel ratio of 2, about four times that. A list of 200 cards each with `will-change: transform` promotes 200 layers. On a phone, that can push GPU memory high enough that the browser drops tiles (blank areas while scrolling), falls back to slower paths, or slows down compositing every frame because it has more layers to manage and draw. Text on promoted layers may also be rasterized without subpixel antialiasing on some platforms, so it can look slightly different.

Browsers also do much of this preparation automatically. Chromium promotes an element as soon as a CSS animation or transition of `transform` or `opacity` starts, and Web Animations API animations of those properties are handled the same way. For small elements the promotion cost at the start is tiny and the hint makes no visible difference. `will-change` earns its place for **large elements, frequently animated elements, and interaction-driven motion** where the start of the animation must be instant, such as a drag that begins on pointer down.

## Using it well

The recommended pattern is: **add the hint shortly before the change, remove it after**. There are three common ways to do that.

**1. Tie it to a state that precedes the animation.** Hovering over a container is a good predictor that a child will animate on click:

```css title="hover-precedes.css"
.sidebar:hover .drawer { will-change: transform; }
.drawer.open { transform: translateX(0); }
```

The hint is active only while the pointer is over the sidebar, so at most one drawer is promoted at a time.

**2. Set and clear it from JavaScript around the animation.** This is the most precise form:

```js title="drawer.js"
// Runs in a browser page.
const drawer = document.querySelector('.drawer');
const button = document.querySelector('#open');

// pointerdown comes a little before click, giving the browser time to prepare.
button.addEventListener('pointerdown', () => {
  drawer.style.willChange = 'transform';
});

button.addEventListener('click', () => {
  drawer.classList.add('open'); // CSS transition on transform
});

drawer.addEventListener('transitionend', () => {
  drawer.style.willChange = 'auto'; // release the layer's memory
});
```

The `pointerdown` handler gives the browser the gap between pressing and releasing (often 50 to 150 milliseconds for a click) to create and rasterize the layer. The `transitionend` handler removes the hint so the layer can be dropped once the drawer is at rest. If the transition can be interrupted or never fire (for example when the element is hidden), also clear the hint in those paths, or use `transitioncancel`.

**3. Keep it permanently only for elements that change constantly.** A canvas-like game sprite, a drag handle that moves on every pointer event, a continuously animating loader, or a slide deck where users switch slides all the time can justify a permanent `will-change`, because they are always about to change. That is a judgement about frequency, not a default.

Avoid these patterns:

```css title="anti-patterns.css"
* { will-change: transform; }                  /* promotes every element */
.card { will-change: transform, opacity, top; } /* list of guesses; top cannot be helped */
.list-item { will-change: transform; }          /* hundreds of permanent layers */
```

## How to check it is working

In Chromium DevTools, open **More tools → Layers**. Select a layer to see its size, memory estimate and compositing reasons; a `will-change` promotion shows a reason like "Has a will-change: transform compositing hint". Turn on **Rendering → Layer borders** to see promoted elements outlined on the page. In the Performance panel, compare the first frames of the animation with and without the hint: without it, you may see a Paint and Rasterize at the start; with it, that work moves to before the animation. If no difference appears, the hint is not needed.

## In real systems

Animation libraries generally manage `will-change` for you or document when to set it: libraries such as GSAP and Motion (formerly Framer Motion) either manage the hint for animated elements or recommend setting it only on elements that are about to move. Design systems often apply it only to specific components, such as drawers, sheets and carousels, rather than globally. Large-scale audits frequently find stylesheets with dozens of permanent `will-change` declarations whose only effect is memory use, and removing them is a common performance fix on low-end Android devices.

## Trade-offs and alternatives

The alternative to `will-change` is to do nothing and let the browser promote on demand, which is right for most animations. Another alternative is the old `transform: translateZ(0)` hack, which forces promotion in most engines but changes the element's transform, is less clear about intent, and cannot be expressed as "about to change". For scrolling regions, modern browsers already composite scrolling by default, so `will-change: scroll-position` rarely matters. When the problem is a slow first frame because the element is huge, reducing what is painted (smaller images, simpler shadows) helps every frame, not only the first.

## Common mistakes

> [!MISTAKE] Treating `will-change` as a general performance switch
> It only prepares for changes to the named properties. Applied broadly, it adds layers and memory without speeding anything up, and on mobile it can make the page slower.

- **Leaving the hint on forever after a one-off animation.** The layer stays in memory. Remove it on `transitionend` or `animationend`.
- **Hinting layout properties.** `will-change: height` cannot make height animations skip layout.
- **Breaking `position: fixed` descendants.** The hint makes the element their containing block. Move fixed overlays outside, for example into a portal at the end of `<body>`.
- **Changing stacking by accident.** The hint creates a stacking context immediately, which can reorder `z-index` layers.
- **Setting it in the same frame as the change.** The browser gets no time to prepare; set it at least a frame earlier, on a preceding event.

> [!TIP] Rule of thumb
> If you cannot name the specific animation the hint prepares for and the moment it starts, you probably do not need `will-change`.

## Interview perspective

Common questions are "what does `will-change` do?" and "why not put it on everything?" A strong answer: it is a hint that a property will change soon, letting the browser do preparation such as promoting the element to a compositor layer before the animation starts, avoiding a first-frame stutter; on everything it creates many layers, raising GPU memory, slowing compositing, and it creates stacking contexts and containing blocks that change layout behaviour. Mention the "add before, remove after" pattern and that browsers already promote animating elements automatically. A follow-up may ask how it relates to `translateZ(0)`; explain it is the standard, intention-revealing replacement.

```quiz
Q: A modal with `position: fixed` scrolls with the page after a parent card gets `will-change: transform`. Why?
- [ ] `will-change` disables fixed positioning in all browsers
- [x] The hint makes the card the containing block for fixed descendants, as a real transform would
- [ ] The modal was promoted to a layer, and layers cannot be fixed
- [ ] The browser converted the modal to `position: absolute`
> The spec requires `will-change` to have the same containing-block and stacking-context effects as
> a non-initial value of the named property. A transform makes an element the containing block
> for fixed descendants, so the modal is now positioned relative to the card, not the viewport.
```

```quiz
Q: When is `will-change: transform` most likely to produce a visible improvement?
- [ ] On every list item of a long feed, permanently
- [ ] On an element whose `width` is animated
- [x] On a large drawer, set on `pointerdown` and removed after the slide-in transition ends
- [ ] On a small icon that animates once on page load
> The hint pays off when promotion is costly (large elements) and there is time to prepare before
> the change. Permanent hints on many elements waste memory, `width` animations need layout
> regardless, and small one-off animations are promoted cheaply on demand.
```

## Practice

1. Build a 1000-pixel-wide drawer that slides in on click. Record a Performance trace of the first frames with and without `will-change` applied on `pointerdown`, using 4× CPU throttling.
2. Add `will-change: transform` to every item in a list of 300 items and inspect total layer memory in the Layers panel. Remove it and compare.
3. Reproduce the fixed-modal bug from the first quiz, then fix it by moving the modal out of the transformed container.

## Quick revision {#quick-revision}

- `will-change` is a hint (`auto` or a list of properties, `scroll-position`, `contents`) that something will change soon.
- For `transform`/`opacity`, browsers promote the element to a compositor layer in advance, moving rasterization cost before the animation.
- Hinting layout properties does not make them compositor-only.
- Immediate side effects: stacking context, containing block for fixed descendants (for `transform`, `filter`, `perspective`), regardless of whether a layer is created.
- Cost: layer memory (about width × height × 4 bytes × DPR²), more compositing work, possible text rendering differences.
- Pattern: set shortly before (hover of a parent, `pointerdown`), clear on `transitionend`/`animationend`; permanent only for constantly changing elements.
- Verify with the Layers panel, layer borders and Performance traces; browsers promote animating elements automatically anyway.

## Key takeaways {#key-takeaways}

- `will-change` buys a smooth first frame by preparing early, at the cost of memory while it is set.
- It is a targeted tool for large or interaction-driven animations, not a global switch.
- Its stacking and containing-block effects apply immediately and can break fixed overlays and `z-index` ordering.
- Add it just before a change and remove it afterwards.
- If you cannot measure a difference, leave it out.
