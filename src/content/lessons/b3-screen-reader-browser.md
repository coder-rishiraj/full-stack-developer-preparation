---
summary: A screen reader does not just read a page aloud — it builds its own model of the page from the browser's accessibility tree and gives the user navigation commands over it. This lesson explains how screen readers and browsers interact, browse versus focus mode, why key events sometimes never reach your page, and how to test with real screen readers.
difficulty: intermediate
minutes: 35
objectives:
  - Explain how a screen reader gets page information from the browser and the operating system
  - Distinguish browse (virtual) mode from focus (forms) mode and predict when each is active
  - Explain why page key handlers may not receive keys while a screen reader is running
  - Choose screen reader and browser pairings for testing and run a basic manual test
---

## Introduction

A **screen reader** is software that converts what is on a screen into speech or braille and
lets a user operate the computer without seeing it. On the web, the most common ones are NVDA
and JAWS on Windows, VoiceOver on macOS and iOS, TalkBack on Android, Narrator on Windows and
Orca on Linux.

Many developers picture a screen reader as a program that reads the page from top to bottom.
In practice users rarely listen to a whole page. They jump: from heading to heading, to the
next form field, to the main landmark, through a list of all links. To make that possible the
screen reader works from structured data supplied by the browser, and it intercepts keys to
provide its own navigation commands. Both facts change how your page behaves when a screen
reader is running, and both explain bugs that only appear for screen reader users.

## Before you start

- [[b3-accessibility-tree]] — the data screen readers consume.
- [[b3-keyboard-navigation]] — keyboard conventions; screen readers sit on top of them.
- [[b3-live-regions]] — the way to announce changes away from the reading position.

## The intuition

A screen reader is like a guide holding a detailed map of a museum (the accessibility tree)
who walks a visitor around on request. The visitor can say "next room", "next painting",
"list all exits". The guide does not touch the exhibits unless the visitor asks to interact
with one — then the guide steps aside and the visitor operates it directly. Most of the time
the visitor's words are instructions *to the guide*, not to the museum.

That is browse mode and focus mode: most keys are commands to the screen reader, and only in
certain places are they passed through to your page.

## How a screen reader talks to the browser

The browser builds the accessibility tree and exposes it through the operating system's
accessibility API (UI Automation and IAccessible2 on Windows, the AX API on macOS, AT-SPI on
Linux). The screen reader:

1. **Queries** the tree: roles, names, states, text, relationships, table structure.
2. **Listens for events**: focus changed, value changed, node added, live region changed.
3. **Renders** what it learns into speech and braille, applying the user's settings
   (verbosity, speech rate, punctuation level).
4. **Acts** on the user's behalf: it can ask the browser to focus an element, scroll, or
   perform the default action, which the browser turns into a `click`.

On Windows, NVDA and JAWS build a **virtual buffer** — their own flattened copy of the page's
content — so they can offer fast document navigation. VoiceOver on macOS does not keep a
buffer in the same way; it navigates the tree directly with its "VoiceOver cursor". The user
experience is similar: a reading position that is separate from the browser's keyboard focus.

```mermaid title="Two positions on the same page"
flowchart LR
  T["Accessibility tree"] --> V["Screen reader reading position"]
  T --> F["Browser keyboard focus (document.activeElement)"]
  V -- "user activates or enters a field" --> F
  F -- "focus moves (Tab, script)" --> V
```

The **reading position** and the **focus** are different things. The user can read a
paragraph far below the focused button. Moving focus (by `Tab` or by `element.focus()`) pulls
the reading position to the new focus and is announced. Moving the reading position over a
focusable element may or may not move focus, depending on the screen reader and its settings
(NVDA, by default, moves focus to focusable elements as the user arrows onto them).

## Browse mode and focus mode

Windows screen readers have two main modes:

- **Browse mode** (NVDA's name; JAWS calls it the virtual cursor, and VoiceOver's equivalent
  is its default navigation). Arrow keys read line by line, and single letters are
  **quick-navigation keys**: `H` next heading, `1`–`6` heading levels, `K` next link, `F` next
  form field, `T` next table, `D` next landmark in NVDA (`R` in JAWS), `B` next button. The
  screen reader consumes these key presses; **the page never receives them**.
- **Focus mode** (JAWS: forms mode). Keys go to the page, so the user can type into fields
  and use widget keys. The screen reader switches automatically when focus enters a text
  field, `<select>` or an element with a widget role that needs keys (`textbox`, `combobox`,
  `slider`, `grid`, `tree`, `listbox` and others), and switches back on `Escape` or when focus
  leaves. Users can also toggle manually (`NVDA+Space`).

VoiceOver on macOS works differently: keys usually pass to the page, and VoiceOver commands
use the `Control+Option` modifier (`VO` keys), with the **rotor** (`VO+U`) offering lists of
headings, links, landmarks and form controls. Quick Nav mode adds single-key navigation when
turned on. On touch screens (VoiceOver on iOS, TalkBack) swipes move the reading position and a
double tap activates.

### What this means for your code

**Key handlers may not fire.** In browse mode, a `keydown` listener for `H` or `ArrowDown` on
a non-widget element receives nothing, because the screen reader consumed the key. This is
why keyboard shortcuts in a document area do not work for screen reader users without
switching modes, and why custom widgets must have a **widget role**: a `role="grid"` or
`role="listbox"` makes the screen reader switch to focus mode so arrows reach your handler.
A `<div tabindex="0">` with arrow-key handling but no role stays in browse mode, and the
arrows read text instead.

**Activation is a click.** When the user presses `Enter` or `Space` on an element in browse
mode, the screen reader does not forward the key; it asks the browser to perform the
element's default action, which dispatches a `click` event (often with `event.detail === 0`
and no preceding `mousedown` in some combinations). A control that listens only for `keydown`
or only for `mousedown` does nothing. Put actions on `click`
([[b3-keyboard-navigation]]).

**`role="application"` turns browse mode off** for its whole subtree, so every key goes to the
page. Users lose headings, reading by line and all quick keys inside it. It is appropriate
only for genuinely application-like surfaces (a drawing canvas, a spreadsheet engine) that
provide complete keyboard control and their own announcements. Wrapping a whole single-page
app in it is a serious mistake.

**Hover and mouse-only events are invisible.** Content revealed only on `mouseover` is never
reached; tooltips must also appear on focus, and important information must not live only in
a tooltip.

## What the user hears

When a control receives focus, a screen reader typically announces, in an order that varies
by product: its **name**, **role**, **state** and **value**, then its **description**, then
hints such as position ("2 of 5") or available actions. For example, NVDA on a collapsed
disclosure button might say "Shipping options, button, collapsed", and VoiceOver "Shipping
options, collapsed, button". The page supplies the facts through the tree; the wording, order
and verbosity belong to the screen reader and the user's settings, which is why you should
never put role words into names ("Close button" becomes "Close button, button").

Users also navigate by **structure**: heading lists, landmark lists, link lists out of
context. A link list of "Click here, Click here, Read more" is useless, which is why link text
must make sense alone (WCAG 2.4.4). Headings that skip levels or are styled `<div>`s break
heading navigation, which is the most common way screen reader users skim a page.

## Pairings and testing

Screen readers are tested and tuned against particular browsers, and the combination matters
because both sides implement the mappings:

| Screen reader | Platform | Commonly paired browser |
|---|---|---|
| NVDA (free) | Windows | Firefox, Chrome |
| JAWS (commercial) | Windows | Chrome, Edge |
| Narrator | Windows | Edge |
| VoiceOver | macOS, iOS | Safari |
| TalkBack | Android | Chrome |

The WebAIM screen reader user surveys consistently show NVDA and JAWS as the most used
desktop screen readers and VoiceOver dominant on mobile. A practical baseline for a team is
NVDA with Chrome or Firefox, and VoiceOver with Safari on macOS and iOS.

A basic manual test takes ten minutes per page:

1. Navigate by headings (`H` in NVDA, rotor in VoiceOver): is the outline sensible?
2. Navigate by landmarks: are main, navigation and search present and named where there are
   several?
3. `Tab` through every control: does each have a sensible name, role and state?
4. Operate each widget: do keys work, is state announced when it changes?
5. Trigger dynamic updates (search, save, errors): are they announced, once?
6. Open and close dialogs: does focus move in and back, and is the background unreachable?

Automated tools and accessibility-tree inspection catch missing names and invalid ARIA, but
only a screen reader shows whether the experience makes sense. See
[[b4-accessibility-testing]].

## In real systems

Teams that ship accessible products keep a short screen reader test script per component in
the design system and run it when the component changes. Browser automation can drive the
accessibility tree (Playwright's accessibility snapshots, role queries), and there are tools
that automate NVDA and VoiceOver for regression tests, though they are slower and less common
than tree-based checks. Bug reports from screen reader users usually name the screen reader,
version and browser — keep that information, because a bug may exist in only one pairing.

## Trade-offs and alternatives

Supporting screen readers well is mostly about correct semantics, not screen-reader-specific
code; hacks targeted at one screen reader tend to break others. When a pairing has a genuine
bug, prefer the pattern that works acceptably everywhere over one that is perfect in one and
broken in another. Screen readers are one assistive technology among several; the same
semantics also serve voice control, switch access and braille displays.

## Common mistakes

- **Testing only with a keyboard and assuming screen readers work.** Browse mode changes key
  handling and activation.
- **Actions bound to `keydown` or `mousedown` only.** Browse-mode activation sends `click`.
- **Custom widgets without widget roles,** so arrows never reach the handler.
- **`role="application"` on large areas.** Removes all reading commands.
- **Role words in names** ("Search button", "Logo image").
- **Information only on hover.**
- **Assuming one screen reader's behaviour is universal.** Test at least two pairings.

## Interview perspective

**"What is browse mode and why does it matter to developers?"** The screen reader intercepts
keys for its own navigation, so page key handlers do not receive them outside widgets, and
activation arrives as a click. Mentioning automatic switching to focus mode for widget roles
shows depth.

**"Why must a custom grid have `role="grid"`?"** So the screen reader switches to focus mode
and passes arrow keys to the grid's handlers; without it, arrows read text.

**"How do you test with screen readers?"** Name concrete pairings (NVDA + Chrome/Firefox,
VoiceOver + Safari), and the checks: headings, landmarks, tab through controls, widget
operation, announcements, dialogs.

## Practice

1. Turn on NVDA or VoiceOver and navigate a page you built using only headings and landmarks.
   Write down the outline you hear.
2. Build a `<div>` with arrow-key handling and no role, and observe what arrows do with a
   screen reader running. Add `role="listbox"` with options and compare.
3. Find a control that announces its role twice ("Close button, button") and fix its name.

```quiz
Q: A page listens for `keydown` on the document to open search when the user presses `/`. Why might NVDA users in browse mode be unable to use it?
- [ ] NVDA blocks all JavaScript
- [x] In browse mode the screen reader consumes many single-key presses for its own commands, so they do not reach the page
- [ ] `/` is not a valid `event.key`
> Browse mode turns keys into screen reader commands. Shortcuts outside focus mode may never
> reach the page; provide a visible, focusable control as the primary way in.
```

```quiz
Q: What does `role="application"` do?
- [ ] Marks the main landmark of a web app
- [x] Tells screen readers to pass all keys to the page within that area, disabling browse-mode reading commands
- [ ] Enables offline support
> It is a mode switch for screen readers. Users lose heading navigation and line reading inside
> it, so it is only for surfaces that provide complete keyboard handling themselves.
```

```quiz
Q: A user presses Enter on a custom `<div role="button" tabindex="0">` while in NVDA browse mode. Which event does the page most reliably receive?
- [ ] `keydown` with `key === 'Enter'`
- [x] `click`
- [ ] `mousedown`
> In browse mode the screen reader performs the element's default action, which the browser
> dispatches as a click. That is why actions belong on the click listener.
```

## Quick revision {#quick-revision}

- Screen readers read the accessibility tree via OS APIs, listen for events, and ask the
  browser to focus or activate elements.
- Reading position (screen reader cursor) is separate from browser focus; focus moves pull the
  reading position, not always the reverse.
- NVDA/JAWS: browse (virtual) mode — quick keys `H`, `K`, `F`, `T`, `B`, `D`/`R`; focus (forms)
  mode — keys reach the page; auto-switch on text fields and widget roles.
- VoiceOver macOS: `VO` modifier keys and rotor; mobile: swipes and double tap.
- Browse-mode activation dispatches `click`; put actions on click.
- Widget roles (grid, listbox, tree, slider…) make arrows reach your handlers.
- `role="application"` disables browse mode in its subtree — avoid on large areas.
- Announcements = name, role, state, value, description; wording belongs to the screen reader.
- Test NVDA + Chrome/Firefox and VoiceOver + Safari; headings, landmarks, tab, widgets, live
  updates, dialogs.

## Key takeaways {#key-takeaways}

- A screen reader navigates the browser's accessibility tree with its own commands; it is not a
  top-to-bottom page reader.
- Browse mode means many keys never reach your page, and activation arrives as a click.
- Correct semantics and widget roles decide whether a screen reader can use a component.
- Screen readers word announcements themselves; supply accurate name, role and state, without
  role words in names.
- Test with real screen reader and browser pairings, because automated checks cannot hear what
  users hear.
