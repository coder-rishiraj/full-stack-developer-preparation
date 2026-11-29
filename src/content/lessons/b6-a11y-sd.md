---
summary: Accessibility in a large single-page app is an architecture problem, not a checklist on each component. You will learn how to design focus ownership, route announcements, live-region policy, accessible primitives and CI checks so that an app built by many teams stays usable by keyboard and assistive technology.
difficulty: advanced
minutes: 55
objectives:
  - Explain why accessibility defects in large apps appear when correct components are composed
  - Design route-change focus and title handling for a single-page app
  - Choose between roving tabindex, aria-activedescendant and native controls for composite widgets
  - Design an app-wide announcement policy for dynamic and real-time content
  - Plan an accessibility testing pipeline that combines linting, automated checks and manual testing
---

## Introduction

A single accessible button is easy: use `<button>`, give it a visible label, keep its focus ring. A product with three hundred screens, built by twelve teams over five years, is a different problem. Each team can ship components that pass an audit on their own, and the product can still be unusable. The modal from team A traps focus correctly, but closing it sends focus to `<body>` because team B's page re-rendered the trigger. The toast system announces "Saved" and the form also announces "Saved", so a screen-reader user hears it twice. Client-side navigation changes the whole page silently, because no browser announcement happens when JavaScript swaps the content.

These are **composition defects**: they live between components, in the parts of the app nobody owns. That is why accessibility at scale is a **system design** topic. The questions are the same ones you ask about state or data fetching: who owns this behaviour, what is the contract, what happens during loading and failure, and how do we stop regressions.

This lesson treats **focus** and **spoken feedback** as two output channels of the UI, alongside pixels. Pixels are what sighted mouse users get; the focus position is where a keyboard user "is"; the accessibility tree and live announcements are what a screen-reader user hears. A large app needs an owner and a contract for each channel. The two nested concepts go deeper: [[b6-keyboard-scale]] covers focus and keyboard design across the app, and [[b6-a11y-perf]] covers dynamic content, real-time updates and their interaction with performance.

## Before you start

- **Semantic HTML and ARIA** — native elements carry roles and keyboard behaviour; ARIA only adds semantics. See [[b5-semantic-html]], [[b5-aria]] and [[b5-aria-when-not]].
- **The accessibility tree** — how the browser exposes names, roles and states to assistive technology. See [[b3-a11y-tree-construction]] and [[b3-a11y-name-description]].
- **Focus basics** — `tabindex`, `focus()`, `:focus-visible`. See [[b3-focus-management]] and [[b3-focus-visible]].
- **Live regions** — `aria-live`, `role="status"`, `role="alert"`. See [[b3-live-regions]].
- **Client-side routing** — how an SPA changes views without a page load. See [[b3-client-side-routing]].

## The intuition

Think of a theatre performance for an audience that includes people who cannot see the stage. A narrator describes what happens. If every actor narrated their own actions, the audience would hear overlapping voices; if nobody narrated scene changes, the audience would not know the set had changed. A good production has one narrator, rules about what is worth saying, and a stage manager who knows where the spotlight should land after each scene.

In an app, the spotlight is **keyboard focus**, the narrator is the **live-region announcer**, and the scene change is a **route transition**. Individual components are actors: they should behave correctly (native semantics, labels, states), but they should not each invent their own narrator or move the spotlight whenever they like. The analogy stops at timing: a narrator chooses what to say, while assistive technology also reads whatever the user navigates to, so the accessibility tree must be correct even when nothing is announced.

## Where accessibility breaks at scale

It helps to classify defects by **where they live**, because each class needs a different owner.

| Layer | Example defect | Natural owner |
|---|---|---|
| Primitive | Custom `div` "button" with no role or key handling | Design system |
| Pattern | Combobox whose options are not linked by `aria-controls`/`aria-activedescendant` | Design system |
| Composition | Modal closes and focus goes to `<body>` because its trigger unmounted | App platform + feature team |
| Navigation | Route change is not announced; focus stays on the old link | App platform (router shell) |
| Content | Image without alt text; vague link "click here" | Feature team, content design |
| Dynamic | Ten live regions announcing at once during a sync | App platform (announcer) |

Primitive and pattern defects are solved once, in shared components ([[b6-design-systems-sd]]). Content defects are solved by review and linting. The composition, navigation and dynamic classes are the ones that need **app-level architecture**, because no single component can see enough to fix them.

## Principle 1: native semantics first, shared primitives second

The cheapest accessibility architecture is one that writes as little ARIA as possible. A native `<button>` is focusable, activates with Enter and Space, and has role `button`. A native `<dialog>` opened with `showModal()` makes the rest of the page inert, moves focus inside, and closes on Escape. A `<select>`, `<details>` or `<input type="date">` brings keyboard and screen-reader support built by browser vendors and tested against real assistive technology.

When a design needs something native elements cannot do, such as a combobox with async suggestions, the behaviour should be built **once** in a shared primitive and consumed everywhere. Many teams use a headless library for this (React Aria, Radix, Headless UI, Ariakit) and style it with their own tokens; see [[b4-headless-components]]. The architectural point is that feature teams should not hand-write `role="listbox"` and key handlers. When they do, every copy has a slightly different bug.

## Principle 2: every route change has a focus and announcement contract

In a multi-page site, clicking a link loads a new document: the browser resets focus to the top and the screen reader announces the new page title. In a single-page app, the router swaps DOM nodes. Nothing tells assistive technology that "a new page" happened, and focus usually stays on the link that was clicked, which may no longer exist.

A route contract written by the platform team typically says:

1. After navigation commits, update `document.title` to describe the new view.
2. Move focus to the new view's main heading (an `<h1>` with `tabindex="-1"`, so it can receive programmatic focus without joining the Tab order), or to a wrapper the team chooses consistently.
3. Do not move focus for in-page changes such as filtering or opening a tab; those change part of the page, not the page.
4. On back/forward navigation, restore the scroll position and, where practical, focus to the element that opened the view.

Some apps also announce the new title in a polite live region instead of, or in addition to, moving focus. Moving focus to the heading is usually preferred because it both announces the heading and puts the keyboard user at the start of the new content. Frameworks differ: Next.js's App Router includes a route announcer, and many routers do not do this for you, so check what your router really does before assuming.

```jsx title="RouteFocus.jsx"
// The shell owns this behaviour once, so no feature team has to remember it.
function PageHeading({ title, routeKey }) {
  const ref = useRef(null);

  useEffect(() => {
    document.title = `${title} | Acme`;
    // Focus after the new view is committed, not during render.
    ref.current?.focus();
  }, [routeKey, title]);

  return (
    <h1 ref={ref} tabIndex={-1} style={{ outline: 'none' }}>
      {title}
    </h1>
  );
}

function App() {
  const [route, setRoute] = useState('inbox');
  const titles = { inbox: 'Inbox', settings: 'Settings' };
  return (
    <div>
      <nav>
        <button onClick={() => setRoute('inbox')}>Inbox</button>
        <button onClick={() => setRoute('settings')}>Settings</button>
      </nav>
      <main>
        <PageHeading title={titles[route]} routeKey={route} />
        <p>Content for {titles[route]}.</p>
      </main>
    </div>
  );
}
```

The `routeKey` dependency matters: the effect runs on navigation, not on every render, so typing in a form on the page does not yank focus back to the heading. The `outline: 'none'` is acceptable here only because a heading is not interactive and the focus move is programmatic; the outline would otherwise draw a box around the heading. Never remove outlines from interactive controls.

## Principle 3: one announcer, with a policy

Live regions are announced only if the region already exists in the accessibility tree when its content changes. A component that mounts `<div aria-live="polite">Saved</div>` in one step often says nothing, because the region and its content appeared together. A large app therefore keeps **one or two persistent live regions** in the app shell (one polite, one assertive), and exposes an `announce(message, { politeness })` function. That gives the platform team one place to enforce policy: de-duplication, rate limits, and the rule that `assertive` is reserved for messages that need interrupting the user, such as a session about to expire. The details are in [[b6-a11y-perf]].

## Principle 4: errors keep focus where the user can act

Form failure is where many apps lose keyboard users. A robust contract is: on submit with errors, keep the user in the form; render an **error summary** at the top with links to each invalid field; move focus to the summary (or to the first invalid field for short forms); mark each field with `aria-invalid="true"` and link its message with `aria-describedby`. On a server error after a valid submit, keep the entered data, announce the failure once, and offer a safe retry. This follows the same idea as error states in data fetching: the UI must have an explicit "failed" state rather than silently resetting.

## Principle 5: preferences and tokens are part of the contract

Users configure their environment: larger default font size, zoom to 200% or 400%, reduced motion, forced colours (Windows High Contrast), dark mode. An app that sizes text in `rem`, reflows at narrow widths (WCAG 2.2 success criterion 1.4.10, Reflow, asks for content usable at 320 CSS pixels wide), honours `prefers-reduced-motion` ([[b5-prefers-reduced-motion]]), and draws focus indicators that survive forced colours works for these users by default. Colour contrast belongs in the design tokens: if `color-text-muted` on `surface` fails 4.5:1, it fails on every screen that uses it, and fixing the token fixes them all. See [[b6-token-governance]] for a contrast gate in CI.

## Keyboard & Focus at App Scale {#b6-keyboard-scale}

**Keyboard and focus at app scale** means designing how keyboard users move through a whole application, not one widget: where the Tab key goes, which component owns focus at each moment, how overlays hand focus back, and how app-wide shortcuts avoid colliding with the browser, the screen reader and each other. It builds on [[b3-keyboard-navigation]] and [[b4-focus-management]]; this section is about the rules a platform needs when many components share one focus.

### Focus is a single global resource

There is exactly one `document.activeElement`. Every component that calls `.focus()` is writing to shared global state, and two components that both "helpfully" focus something on mount will fight. In a dashboard where five widgets each autofocus their search box, the last one to mount wins, which depends on network timing. The fix is the same as for any shared state: give it an **owner**. A common rule is that only three things may move focus programmatically: the router shell (on navigation), overlays (when they open and close), and an explicit user action that implies it (pressing "Add row" focuses the new row's first cell). Everything else leaves focus alone.

### Overlays: the focus stack

Modals, drawers, popovers and menus open on top of each other. A menu inside a drawer can open a confirmation dialog. When the dialog closes, focus should return to the menu item that opened it; when the drawer closes, focus returns to the drawer's trigger. That is a **stack**: each overlay pushes the element that was focused when it opened, and pops it when it closes.

```js title="focus-stack.js"
// Overlay focus as a stack: each layer remembers what to restore.
function createFocusStack(getActive) {
  const stack = [];
  return {
    open(name) {
      stack.push({ name, restoreTo: getActive() });
      console.log(`open ${name}, will restore to ${stack.at(-1).restoreTo}`);
    },
    close(isConnected) {
      const layer = stack.pop();
      // The trigger may have unmounted while the overlay was open.
      const target = isConnected(layer.restoreTo) ? layer.restoreTo : 'main heading';
      console.log(`close ${layer.name}, focus -> ${target}`);
      return target;
    },
  };
}

let active = 'Menu button';
const alive = new Set(['Menu button', 'Delete item']);
const focus = createFocusStack(() => active);

focus.open('menu');
active = 'Delete item';
focus.open('confirm dialog');
alive.delete('Delete item'); // the deleted row's menu item is gone
active = focus.close((el) => alive.has(el));
active = focus.close((el) => alive.has(el));
```

```output
open menu, will restore to Menu button
open confirm dialog, will restore to Delete item
close confirm dialog, focus -> main heading
close menu, focus -> Menu button
```

The interesting line is the third. The user deleted an item, so the menu item that opened the dialog no longer exists. Restoring focus to a detached element silently drops focus to `<body>`, and the keyboard user has to Tab from the top of the page. The stack checks whether the target is still connected and falls back to a sensible place. In a real app the fallback is usually the next row or the list heading, chosen by the feature, which is why the overlay API should accept a `returnFocus` override. Real DOM code would check `element.isConnected`.

Inside a modal, focus must stay inside until it closes. Today the best tool is the native `<dialog>` with `showModal()`, which makes everything else inert. For non-dialog overlays, the `inert` attribute (supported in all major browsers since 2023) removes the background from both the Tab order and the accessibility tree; it replaces older JavaScript focus traps that intercepted Tab keypresses. See [[b4-accessible-modals]] and [[b3-focus-trap]].

### Composite widgets: one Tab stop each

A toolbar with twelve buttons, a grid with a thousand cells or a tree with nested items should not cost a keyboard user a thousand Tab presses. The ARIA Authoring Practices pattern is that a **composite widget** is one Tab stop, and arrow keys move inside it. There are two ways to implement that:

| Technique | How it works | Good for | Watch out for |
|---|---|---|---|
| **Roving tabindex** | Current item has `tabindex="0"`, others `-1`; arrows move real DOM focus | Toolbars, radio groups, tabs, menus | Item must exist in the DOM to receive focus |
| **`aria-activedescendant`** | Focus stays on a container or input; it points at the "active" child by id | Comboboxes (focus must stay in the text input), large lists | Active child must be scrolled into view by your code; support varies more across screen readers |

At scale, the platform's job is to implement both once (often with a headless library) and forbid ad-hoc versions. A roving-tabindex helper that handles Home, End, wrap-around and typeahead in one place is worth more than twenty slightly different ones.

### Landmarks and skip links

Large apps have big repeated chrome: header, global navigation, sidebar. A **skip link** ("Skip to main content") as the first focusable element lets keyboard users bypass it. **Landmarks** (`<header>`, `<nav>`, `<main>`, `<aside>`, `<footer>`, each labelled when there is more than one of the same kind) let screen-reader users jump between regions. The app shell owns these, so every page gets them for free and no page renders two `<main>` elements.

### App-wide keyboard shortcuts

Shortcuts such as `g i` (go to inbox) or `/` (focus search) speed up power users, but they create three kinds of collision. They collide with the **browser** (Ctrl+F, Ctrl+L), with **screen readers**, which use single letters for navigation in browse mode (H for next heading in NVDA and JAWS), and with **each other** when two features register the same key. WCAG 2.2 success criterion 2.1.4 (Character Key Shortcuts) requires that single-character shortcuts can be turned off, remapped, or are active only when a specific component has focus.

A scalable design has a **shortcut registry**: features register `{ keys, scope, description, handler }`; the registry rejects duplicates in the same scope at development time, ignores keystrokes when focus is in an editable field, lets users turn shortcuts off, and generates the "Keyboard shortcuts" help dialog from the same data so documentation never drifts.

### Visible and unobscured focus

A focus indicator that exists but is hidden behind a sticky header is useless. WCAG 2.2 added success criterion 2.4.11 (Focus Not Obscured, Minimum, level AA): when an element receives focus, it must not be entirely hidden by author-created content such as sticky footers or cookie banners. A cheap app-level fix is `scroll-padding-top` (and `scroll-padding-bottom`) on the scroll container equal to the sticky bar heights, so focused elements scroll into a visible area. Focus styles themselves should come from a shared token and `:focus-visible` ([[b5-focus-styles]]).

## A11y, Performance & Dynamic Content {#b6-a11y-perf}

**Accessibility, performance and dynamic content** covers what happens when the page changes without the user asking: streaming results, live prices, chat messages, background saves, infinite scrolling and virtualized lists. Each of these can be accessible or not depending on how updates are announced and how much of the content exists in the DOM. Performance techniques that remove content from the DOM, and real-time features that change it constantly, are the two main sources of accessibility regressions in mature apps.

### Announcing dynamic changes without noise

A **live region** is an element whose content changes are read out by screen readers without moving focus. `aria-live="polite"` (implied by `role="status"`) waits until the user is idle; `aria-live="assertive"` (implied by `role="alert"`) interrupts. WCAG 2.2 success criterion 4.1.3 (Status Messages) asks that status messages such as "3 results found" or "Saved" be exposed this way, without taking focus.

The scale problems are **volume** and **duplication**. A bulk edit that saves fifty rows should not produce fifty announcements. A stock ticker updating every second should not announce at all by default; the user can navigate to the value when they want it. A good announcer coalesces bursts:

```js title="announcer.js"
// One app-wide announcer: coalesce bursts so a screen reader hears one message.
function createAnnouncer(write, delayMs = 500) {
  let pending = [];
  let timer = null;
  return function announce(message) {
    pending.push(message);
    clearTimeout(timer);
    timer = setTimeout(() => {
      const unique = [...new Set(pending)];
      write(unique.length > 3 ? `${unique.length} updates` : unique.join('. '));
      pending = [];
    }, delayMs);
  };
}

const announce = createAnnouncer((text) => console.log(`live region <- "${text}"`));
announce('Row 1 saved');
announce('Row 2 saved');
setTimeout(() => announce('Row 3 saved'), 100);
setTimeout(() => {
  for (let i = 1; i <= 5; i++) announce(`Price updated ${i}`);
}, 1000);
```

```output
live region <- "Row 1 saved. Row 2 saved. Row 3 saved"
live region <- "5 updates"
```

Each call restarts a 500 ms timer (a debounce), so the first three messages, which arrive within 100 ms of each other, are written once together. The second burst has more than three distinct messages, so it collapses to a count. In the browser, `write` would set the `textContent` of the persistent polite region in the app shell. The exact output depends on timing: if the messages were spaced further apart than the delay, each would be announced separately, which is what you want for slow, meaningful events.

Two related tools help. `aria-busy="true"` on a region that is being rebuilt asks assistive technology to wait until it is set back to `false`, so a list refresh is not read half-built (support varies by screen reader, so treat it as a hint). And for a streaming answer, such as a chat reply arriving token by token, announce the finished message, or sentence-sized chunks, rather than every token.

### Loading states

A spinner is a picture. Screen-reader users need the state in words: a polite "Loading results" when a load takes longer than a short threshold, and the result count when it finishes. Skeleton screens should be hidden from the accessibility tree (`aria-hidden="true"`) because "blank, blank, blank" is not information. A long load should not steal focus when it completes; if the user has moved on, leave them where they are.

### Virtualization and the missing DOM

**Virtualization** renders only the rows near the viewport ([[b4-virtualization]], [[b6-virtualization-sd]]). It is one of the most effective performance techniques for long lists, and it removes most of the list from the DOM and therefore from the accessibility tree. Consequences:

- A screen reader announces "list, 30 items" when there are 10,000. Fix: on grid or table patterns, set `aria-rowcount` on the container and `aria-rowindex` on each rendered row; on list or listbox patterns, set `aria-setsize` and `aria-posinset` on each item.
- The browser's find-in-page (Ctrl+F) cannot find off-screen rows. Fix: provide an in-app search or filter.
- Roving focus on a row that scrolls out of view loses its DOM node. Fix: keep the focused row rendered even when it is outside the window, or track focus by row id and restore it when the row mounts.

An alternative that keeps everything in the accessibility tree is CSS `content-visibility: auto`, which skips rendering work for off-screen sections while leaving their DOM and accessibility nodes in place. It saves less work than true virtualization for very long lists, but avoids all three problems above. Choosing between them is a real trade-off, not a default.

### Infinite scroll versus pagination

Infinite scroll appends content as the user nears the bottom. For keyboard users, it can make the footer unreachable, and for screen-reader users, new content appears without notice. Accessible variants add a "Load more" button (explicit, focusable, announces new results) or keep pagination with real URLs, which also helps sharing and SEO. If infinite scroll stays, announce "20 more results loaded" politely and move nothing.

### Performance and accessibility pull the same way more often than not

Many accessibility wins are performance wins: native elements ship less JavaScript than custom widgets, server-rendered HTML is usable (and readable by assistive technology) before hydration, and reserving space for images prevents layout shifts that make users lose their place ([[b3-core-web-vitals]]). The conflicts are narrow: virtualization, lazy-loaded content, and code-split widgets that are not interactive until their chunk arrives. For the last case, render a real `<button>` from the server that works or is clearly disabled, not a `div` that ignores key presses until hydration.

## How it works internally

When the DOM changes, the browser updates its accessibility tree and sends events to the platform accessibility API (UI Automation on Windows, NSAccessibility on macOS, AT-SPI on Linux). Screen readers listen to these events. A focus change fires a focus event, and the screen reader speaks the newly focused node's name, role and state. A text change inside a node marked live fires a change event, and the screen reader queues speech according to its politeness. That is why a region must exist before its content changes: there is no "live region created with text" event that screen readers consistently treat as an announcement.

```mermaid title="Route change through the a11y channels"
sequenceDiagram
  participant U as User
  participant R as Router shell
  participant D as DOM
  participant AT as Screen reader
  U->>R: Activates "Settings" link
  R->>D: Render new view, set document.title
  R->>D: Focus h1 with tabindex -1
  D->>AT: Focus event on heading
  AT->>U: "Settings, heading level 1"
```

## In real systems

**Platform-owned shell.** Large products put the skip link, landmarks, route focus, title updates, the announcer, the focus stack and the shortcut registry in the app shell. Feature teams get them by using the shell, not by remembering.

**Testing pipeline.** Accessibility checks run at several layers ([[b4-accessibility-testing]]):

1. **Lint** — `eslint-plugin-jsx-a11y` catches missing alt text, click handlers on non-interactive elements and similar static mistakes in the editor.
2. **Component tests** — Testing Library queries by role and name (`getByRole('button', { name: 'Save' })`), so a test fails if a control loses its accessible name ([[b4-testing-queries]]).
3. **Automated audits** — axe-core in unit tests, Storybook and end-to-end tests (for example `@axe-core/playwright`) flags contrast, ARIA misuse and missing labels per page state.
4. **Manual testing** — keyboard-only passes and screen-reader testing (NVDA or JAWS with Chrome/Firefox on Windows, VoiceOver with Safari on macOS and iOS, TalkBack on Android) on critical flows each release.

Automated tools find only a portion of real issues; they cannot judge whether alt text is meaningful, whether focus order makes sense, or whether an announcement is helpful. Treat a clean axe run as the floor.

**Ownership and budgets.** Track accessibility bugs by severity like any other defect, block releases on critical ones in core flows (sign-up, checkout), and include accessibility acceptance criteria in design review, because many defects are designed in before code exists.

## Trade-offs and alternatives

| Decision | Benefit | Cost |
|---|---|---|
| Native elements over custom widgets | Free keyboard and AT support, less JS | Styling limits (improving with `appearance: base-select` and similar, still experimental) |
| Headless library for patterns | Tested behaviour, consistent across teams | Dependency, learning curve, its version becomes your contract |
| Central announcer | No duplicates, policy in one place | Teams must route messages through it; slight delay from coalescing |
| Virtualization | Large lists stay fast | Extra ARIA work, find-in-page breaks |
| `content-visibility: auto` | Full DOM and a11y tree kept | Less savings for huge lists |
| Strict CI gate on axe violations | Stops regressions | Initial backlog; risk of teams suppressing rules rather than fixing |

## Common mistakes

- **Mounting a live region with its message.** Nothing is announced on many screen readers. Keep persistent regions in the shell and change their text.
- **Using `assertive` for everything.** It interrupts whatever the user is listening to. Reserve it for urgent, time-sensitive problems.
- **Focusing the first input on every route.** It skips the heading and context, and on mobile opens the keyboard unexpectedly. Focus the heading unless the page's only purpose is that input.
- **Restoring focus to an unmounted trigger.** Focus falls to `<body>`. Check `isConnected` and fall back deliberately.
- **Hand-rolled ARIA widgets in feature code.** Each copy drifts. Centralise patterns in the design system.
- **Removing outlines globally** with `*:focus { outline: none }`. Use `:focus-visible` and a token-based focus style instead.
- **Treating automated checks as a pass.** They miss focus order, meaning and announcement quality.

## Interview perspective

**"How would you make accessibility scale across a large SPA with many teams?"** Strong answers separate layers: accessible primitives in the design system; an app shell that owns route focus, titles, landmarks, an announcer and overlay focus; content and labelling owned by feature teams; and a testing pipeline from lint to manual screen-reader passes. Mention ownership and release gates, not only techniques.

**"What happens for a screen-reader user when an SPA changes route?"** Without help, nothing is announced and focus stays on the old link. Describe the title update plus focus to the heading, and why in-page updates should not move focus.

**"Design notifications for a real-time trading dashboard."** Discuss which updates deserve speech (order filled: polite; margin call: assertive), which do not (every tick), coalescing, user settings to mute categories, and keeping values navigable.

Follow-ups often probe virtualization (`aria-rowcount`, find-in-page), WCAG 2.2 criteria such as focus not obscured, and how you would prove a fix with tests.

## Practice

1. Write the route-change contract for your current app in five rules. Which component would own each rule?
2. Extend the focus stack so an overlay can pass a `returnFocus` function, and test the deleted-row case.
3. A notifications panel receives up to 30 events per second during an incident. Design the announcement policy, including what a user can configure.
4. You virtualize a 50,000-row table. List every attribute and behaviour you add to keep it usable with a screen reader and keyboard.

```quiz
Q: A component renders `<div role="status">Saved</div>` only after a save succeeds. Users report hearing nothing. What is the most likely cause?
- [ ] `role="status"` is assertive and is suppressed by the browser
- [x] The live region was created together with its text, so there was no change in an existing region to announce
- [ ] Status messages must use `aria-live="off"`
> Screen readers announce changes to live regions they already know about. A region that appears with its content often produces no announcement. Keeping a persistent region in the shell and changing its text fixes it. `role="status"` is polite, not assertive.
```

```quiz
Q: Which technique keeps DOM focus in a combobox's text input while arrow keys move through the options?
- [ ] Roving tabindex
- [x] `aria-activedescendant`
- [ ] Setting `tabindex="0"` on every option
> With `aria-activedescendant`, focus stays on the input so the user can keep typing, and the attribute points at the highlighted option. Roving tabindex moves real focus to the option, which would take it out of the input. Making every option a Tab stop defeats the one-Tab-stop rule.
```

```quiz
Q: After virtualizing a long list, what is lost unless you add it back explicitly?
- [ ] The list's colour contrast
- [ ] Keyboard focus styles
- [x] The total item count and each item's position, which AT can no longer infer from the DOM
> Only rendered rows exist in the accessibility tree, so a screen reader counts those. `aria-setsize`/`aria-posinset` (lists) or `aria-rowcount`/`aria-rowindex` (grids) restore the real size and position. Contrast and focus styles are unaffected by how many rows exist.
```

## Quick revision {#quick-revision}

- Large-app a11y defects are mostly **composition** defects: focus after overlays, silent route changes, duplicate announcements.
- Three output channels: pixels, **focus**, **spoken feedback**. Each needs an owner.
- Native elements first; shared headless primitives second; no hand-rolled ARIA in feature code.
- Route contract: update `document.title`, focus the new `h1` (`tabindex="-1"`), do not move focus for in-page changes.
- Focus is a single global resource: only router, overlays and explicit user actions move it.
- Overlays form a **focus stack**; restore to the trigger if still connected, else a deliberate fallback. Use `<dialog>`/`inert`.
- Composite widgets: one Tab stop; roving tabindex or `aria-activedescendant`.
- Shortcut registry: scopes, no duplicates, ignore in text fields, can be disabled (WCAG 2.1.4).
- WCAG 2.2 AA: 2.4.11 Focus Not Obscured; use `scroll-padding` for sticky bars.
- One persistent polite and one assertive live region; coalesce bursts; `assertive` only for urgent.
- Virtualization: `aria-setsize`/`aria-posinset` or `aria-rowcount`/`aria-rowindex`; keep focused row mounted; find-in-page breaks; consider `content-visibility: auto`.
- Testing: lint, role-based tests, axe, manual keyboard and screen reader. Automated checks are a floor.

## Key takeaways {#key-takeaways}

- Accessibility at scale is decided by architecture: who owns focus, announcements and route transitions.
- Build accessible behaviour once in shared primitives and the app shell, so feature teams inherit it.
- Every SPA navigation needs a title update and a deliberate focus move; in-page changes do not move focus.
- Treat focus as global state with a stack for overlays and a fallback when the trigger disappears.
- Announce what matters, once, through a central policy; silence is better than noise for high-frequency data.
- Performance techniques that remove DOM content need explicit ARIA and focus handling to stay accessible.
