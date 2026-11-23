---
summary: Live regions let a page tell screen reader users about changes that happen away from their focus — "3 results found", "Saved", "Connection lost". This lesson explains how `aria-live` and the live region roles work in the browser, why announcements so often fail, and how to build a reliable announcer.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why content changes away from focus are silent to screen reader users
  - Choose between `polite`, `assertive`, `status`, `alert` and `log` for a given message
  - Use `aria-atomic`, `aria-relevant` and `aria-busy` to control what is announced
  - Debug announcements that do not happen, happen twice, or cut off other speech
  - Build a reusable announcer that works across screen readers
---

## Introduction

A sighted user notices when a search box shows "3 results", a toast says "Saved", or a
form's error count updates. A screen reader user does not. A screen reader reads what the user
navigates to and announces focus changes; a change somewhere else on the page produces at
most an accessibility tree event that the screen reader ignores. The user keeps typing,
unaware that anything happened.

**Live regions** solve this. Marking an element with `aria-live` (or a live role such as
`status` or `alert`) tells the browser and screen reader: *when the content of this element
changes, speak the change*, without moving focus. They are how dynamic web applications
report results, progress, errors and chat messages to blind users.

They are also one of the least predictable parts of web accessibility. Announcements depend on
the browser, the screen reader, timing and how the DOM was changed. This lesson explains the
mechanism so you can reason about failures instead of trying random fixes.

## Before you start

- [[b3-accessibility-tree]] — live regions are a property of tree nodes, and announcements
  are driven by tree change events.
- [[b3-dom-manipulation]] — how content is inserted and replaced.
- [[b3-focus-management]] — the alternative to announcing is moving focus; you need to know
  when each fits.

## The intuition

Imagine a radio presenter reading a script (the screen reader reading the page). A producer
can pass notes to the presenter. A note marked **polite** is read at the next pause; a note
marked **assertive** interrupts the current sentence. Notes only work if the presenter has
already been told which tray to watch — a note dropped into a tray the presenter has never
seen is ignored. And the presenter reads only what changed in the tray, unless the note says
"read the whole tray again".

Those three ideas map onto the attributes: politeness (`aria-live`), the region existing
before the change, and atomic versus partial reading (`aria-atomic`).

## How it works in the browser

When the DOM inside a live region changes, the browser updates the accessibility tree and
fires a platform event that carries the region's live properties — on Windows, for example, a
UIA notification or IAccessible2 text-change event; on macOS, an announcement or live-region
change notification. The screen reader receives the event, applies its own rules (politeness,
atomic, its queue, the user's verbosity settings) and speaks. The browser decides what
changed; the screen reader decides whether, when and how to say it.

```mermaid title="Path of a live announcement"
sequenceDiagram
  participant JS as Page script
  participant DOM
  participant AX as Browser accessibility tree
  participant SR as Screen reader
  JS->>DOM: region.textContent = "3 results"
  DOM->>AX: text changed inside live region
  AX->>SR: live region changed (polite)
  SR->>SR: queue after current speech
  SR-->>SR: "3 results"
```

Three consequences follow directly from that path:

- **The region must already be in the tree** when its content changes. A live region added
  together with its text is often not announced, because the screen reader had not registered
  it as live when the text arrived. Put an empty region in the page at load and change its
  content later.
- **Hidden regions do not announce.** A region with `display: none` or `visibility: hidden`
  is not in the tree. Use a visually hidden class if the region should not be seen.
- **Only changes are announced.** Setting the same text again is not a change; many screen
  readers say nothing the second time.

## Politeness: `aria-live`

`aria-live` takes three values:

- **`off`** (default) — changes are not announced, unless the user is focused inside the
  region.
- **`polite`** — the change is announced when the screen reader finishes what it is saying
  and the user is idle. Use it for almost everything: search result counts, "Saved", "Item
  added to cart", progress milestones.
- **`assertive`** — the change interrupts current speech, and some screen readers clear
  their queue of polite messages. Reserve it for urgent, time-sensitive messages: "Session
  expires in 1 minute", "Connection lost, changes not saved".

Assertive announcements are disruptive: they cut the user off mid-sentence, and a stream of
them makes a page unusable. If you are unsure, choose polite.

## Live region roles

Several roles carry live behaviour by default, and they also tell the screen reader what kind
of message it is:

| Role | Implicit `aria-live` | Implicit `aria-atomic` | Use for |
|---|---|---|---|
| `status` | polite | true | advisory status: result counts, "Saved", form summaries |
| `alert` | assertive | true | important, time-sensitive errors and warnings |
| `log` | polite | false | sequential messages where new entries are added: chat, activity feeds |
| `timer` | off | — | clocks and countdowns (read only on demand) |
| `marquee` | off | — | non-essential, rapidly changing info such as tickers |

The HTML `<output>` element has an implicit `status` role, so the result of a calculator form
is announced politely without ARIA. Explicit `aria-live` on an element overrides the role's
default, but mixing them (`role="alert" aria-live="polite"`) confuses some screen readers;
pick one.

`role="alert"` has one special behaviour: many screen readers announce an alert element when
it is **inserted** with its content already inside, unlike other live regions. That makes it
the most reliable choice for an error message that appears, but because support for
insertion-time announcement is not universal, the safest pattern is still an empty alert
container present from load.

## Controlling what is read

### `aria-atomic`

By default (`aria-atomic="false"`), the screen reader announces only the changed node. With
`aria-atomic="true"`, it announces the whole region every time anything in it changes.

```html title="Atomic versus partial"
<!-- Only "4" changed; without atomic, some screen readers say just "4". -->
<div aria-live="polite" aria-atomic="true">
  Cart: <span id="count">4</span> items
</div>
```

With `aria-atomic="true"` the user hears "Cart: 4 items". Use atomic when the changed fragment
makes no sense alone; use non-atomic (as `log` does) when each new piece stands by itself,
such as a new chat message.

### `aria-relevant`

`aria-relevant` lists which kinds of changes count: `additions` (nodes added), `removals`
(nodes removed), `text` (text changes), or `all`. The default is `additions text`. Removals are
rarely worth announcing — "User left the chat" is better added as a message than announced as
a removal — and support for `removals` is inconsistent. Leave the default in almost all cases.

### `aria-busy`

Setting `aria-busy="true"` on a region tells assistive technology that it is being updated
and that announcements should wait. When you set it back to `"false"`, the final state is
announced. This helps when a list is rebuilt in several DOM operations. Support varies between
screen readers, so it is a refinement, not a guarantee; batching DOM updates into one change
achieves the same effect more reliably.

## Building a reliable announcer

Because of the rules above, many applications create one or two persistent, visually hidden
regions at start-up (one polite, one assertive) and route every announcement through a small
module. The module handles two classic problems: **repeated identical messages**, which are
not announced the second time, and **rapid bursts**, where only the last of several quick
updates matters.

The logic can be written against any object with a `textContent` property, which makes it
testable without a browser:

```js title="announcer.js"
// Announcer that clears the region before writing, so a repeated message is a real change,
// and debounces bursts so only the latest message in a short window is written.
function createAnnouncer(region, { delay = 150 } = {}) {
  let timer = null;
  return function announce(message) {
    clearTimeout(timer);
    region.textContent = ''; // a change from '' to the message is always a change
    timer = setTimeout(() => {
      region.textContent = message;
      console.log(`region = "${message}"`);
    }, delay);
  };
}

const region = { textContent: '' }; // stands in for <div role="status">
const announce = createAnnouncer(region);

announce('Saved');
setTimeout(() => announce('Saved'), 400); // same text again: still announced
setTimeout(() => announce('1 result'), 800); // a burst while typing...
setTimeout(() => announce('2 results'), 850);
setTimeout(() => announce('3 results'), 900); // ...only the last is written
```

```output
region = "Saved"
region = "Saved"
region = "3 results"
```

Three writes happen, at roughly 150 ms, 550 ms and 1050 ms after start. Clearing first means the
second "Saved" goes from empty to "Saved", which screen readers treat as new content. The
150 ms delay matters too: if the clear and the write happen in the same task, the browser sees
only the final DOM and may decide nothing changed. The debounce means the user typing "lap"
into a search box hears "3 results" once, rather than three counts interrupting each other.

In the browser, the region is created once:

```html title="Announcer regions in the page shell"
<div id="announce-polite" class="visually-hidden" role="status"></div>
<div id="announce-assertive" class="visually-hidden" role="alert"></div>
```

and `createAnnouncer(document.querySelector('#announce-polite'))` is exported to the rest of
the application. A new API, `ariaNotify()`, is being developed in Chromium to let script
request an announcement directly from an element or document without a live region; it is
not available in all browsers, so use regions as the baseline.

## Live region or focus?

Announcing and moving focus are different tools:

| Situation | Better tool | Why |
|---|---|---|
| Search results count while typing | polite live region | the user is typing; moving focus would break input |
| "Saved" after autosave | polite live region | nothing to act on |
| Form submit fails with errors | focus the error summary or first invalid field | the user must act there |
| Dialog opens | move focus into it | the context changed |
| Session about to expire | assertive region or `alertdialog` with focus | urgent; needs response |
| New chat message | `role="log"` | sequential, non-urgent |

A rule of thumb: announce when the user should *know* something; move focus when the user
should *do* something there.

## In real systems

Toast libraries render their containers with `role="status"` or `aria-live="polite"` and keep
them mounted. Framework routers announce page titles after client-side navigation through a
hidden live region (Next.js includes one) or by focusing the heading
([[b4-route-accessibility]]). Form libraries pair inline errors with `aria-describedby` and
optionally announce the number of errors on submit. Upload widgets announce progress at
milestones — 25%, 50%, done — rather than every percent, which would flood the speech queue.

## Trade-offs and alternatives

Live regions are fire-and-forget: the user cannot ask for the message again unless it remains
visible in the page. For important errors, keep the text visible and associated with the
field, and use the announcement only as a prompt. Behaviour differs across screen
reader and browser pairs (NVDA with Firefox and Chrome, JAWS with Chrome, VoiceOver with
Safari), so test announcements with at least two pairs; automated tools cannot check that
speech happened.

## Common mistakes

- **Adding the region and its text in the same update.** Not announced. Render the empty
  region at load.
- **Region hidden with `display: none`.** Not in the tree. Use visually hidden styles.
- **Using `assertive` or `alert` for routine messages.** Interrupts users constantly.
- **Repeating identical text.** Not a change; clear first, with a short delay.
- **Announcing every keystroke's result.** Debounce.
- **Wrapping a large, frequently updated area** (a whole table) in a live region. Every cell
  update is read. Use a small dedicated region with a summary.
- **Combining `role="alert"` with `aria-live="polite"`.** Pick one.
- **Using a live region instead of focus when the user must act.**

## Interview perspective

**"How do you tell a screen reader user that search results updated?"** A persistent polite
live region (`role="status"`) with a debounced summary such as "12 results", rendered empty
at load. Mention why the region must pre-exist.

**"`aria-live="polite"` vs `role="alert"`?"** Polite waits; alert is assertive and atomic and
interrupts, for urgent messages only.

**"An announcement works the first time but not the second. Why?"** The text did not change;
clear the region and set it after a short delay, or add varying content.

**"What do `aria-atomic` and `aria-relevant` do?"** Atomic reads the whole region instead of
just the changed part; relevant selects which change types (additions, removals, text) count.

## Practice

1. Build a filterable list with a `role="status"` region announcing "N results", debounced to
   300 ms.
2. Add an assertive announcement when the network goes offline (listen for the `offline`
   event) and a polite one when it returns.
3. Extend `announcer.js` with a queue so two different messages sent 10 ms apart are both
   announced, in order, at least 500 ms apart.
4. Test your announcer with a screen reader you have available, and note any differences from
   the expected speech.

```quiz
Q: A team renders `<div role="status">Saved</div>` into the page only after saving finishes. Users report that nothing is announced. What is the most likely cause?
- [ ] `role="status"` is assertive and cancelled by other speech
- [x] The live region did not exist before its content appeared, so the screen reader never registered a change in a known region
- [ ] Status messages are announced only when focused
> Screen readers watch regions that are already in the tree. Insert an empty status region at
> load and change its text later.
```

```quiz
Q: What does `aria-atomic="true"` change?
- [ ] It makes announcements interrupt current speech
- [x] The whole region is read when any part of it changes
- [ ] The region is read once and then ignored
> Atomic controls *what* is read (whole region versus changed node); `aria-live` controls
> *when* (polite or assertive).
```

```quiz
Q: Which message best suits `role="alert"`?
- [ ] "Draft saved" after autosave
- [ ] "12 results" while the user types a search
- [x] "Connection lost. Your changes are not being saved."
> Alerts are assertive and interrupt the user, so they are for urgent information that
> affects what the user is doing. Routine confirmations and counts belong in a polite status.
```

## Quick revision {#quick-revision}

- Changes away from focus are silent to screen readers unless inside a live region.
- `aria-live`: `off` (default), `polite` (wait), `assertive` (interrupt; use rarely).
- Roles: `status` (polite, atomic), `alert` (assertive, atomic), `log` (polite, additions),
  `timer`/`marquee` (off). `<output>` = status.
- Region must exist in the tree before its content changes; not `display: none`.
- Identical text is not a change: clear, wait briefly, set.
- `aria-atomic="true"` reads the whole region; `aria-relevant` default `additions text`;
  `aria-busy` defers announcements (support varies).
- Pattern: persistent, visually hidden polite and assertive regions + a debounced announcer.
- Announce when the user should know; move focus when the user should act.
- Behaviour varies by screen reader and browser; test with real pairs. `ariaNotify()` is an
  emerging Chromium API.

## Key takeaways {#key-takeaways}

- Live regions are the way to report changes without moving focus; without them, dynamic
  updates are invisible to screen reader users.
- Use polite by default and assertive only for urgent messages.
- Render regions at load, keep them in the tree, and change their text to announce.
- Control the content with `aria-atomic`, and handle repeats and bursts in a small announcer.
- Live regions complement, not replace, visible messages and good focus management.
