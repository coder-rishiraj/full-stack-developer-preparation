---
summary: Frontend system design questions come in two main shapes — design a whole application, or design one reusable component — plus hybrids that embed a widget inside a product. You will learn to recognise each type from the prompt, what interviewers expect from it, and how to spend your time differently.
difficulty: intermediate
minutes: 40
objectives:
  - Classify a frontend system design prompt as an application, a widget, or a hybrid
  - Explain what depth an interviewer expects for each type and why
  - Plan the RADIO steps with the right weighting for each type
  - Design a widget's public API, states and accessibility contract at component level
  - Scope a hybrid question so the embedded widget gets depth without losing the product view
---

## Introduction

Two prompts can both be called "frontend system design" and still ask for very different answers. "Design Netflix" asks you to lay out a whole product: pages, data flow, caching, rendering strategy. "Design an autocomplete component" asks you to design one piece of UI so thoroughly that another team could use it in any product: its props, keyboard behaviour, states, accessibility and performance.

Candidates who miss the difference tend to fail in predictable ways. On a product question they spend twenty minutes on one dropdown and never draw the app. On a widget question they draw boxes for "frontend", "backend" and "CDN" and never define a single prop. Interviewers notice, because the question type defines what "good depth" looks like.

This lesson names the types, explains what each is testing, and shows how the [[b6-radio-framework|RADIO framework]] shifts its weight for each one. It is common to call the product type **High-Level Design (HLD)** and the component type **Low-Level Design (LLD)**, borrowing backend vocabulary; the names are loose but useful.

## Before you start

- [[b6-radio-framework]] — the five steps whose weighting this lesson adjusts.
- [[b4-accessible-widgets]] — widget questions lean on keyboard and ARIA patterns.
- [[b4-state-ownership]] — both types need a clear answer to "who owns this state?".

## The intuition

Think of a city planner versus a furniture designer. The planner decides where roads, schools and housing go and how traffic flows between them; nobody expects them to specify a chair. The furniture designer specifies one chair in detail — dimensions, joints, materials, how it stacks — and nobody expects them to plan roads. Both are design jobs; they differ in **zoom level**.

An application question is the planner's job: breadth first, depth on two or three critical areas. A widget question is the furniture designer's: one object, specified so precisely that anyone could build it. A hybrid is a planner who is asked, halfway through, to design the benches in one park.

## Recognising the type from the prompt

The prompt usually tells you the type through its noun:

| Prompt says | Usually means | Examples |
|---|---|---|
| A product or company name | Application / HLD | Design Instagram, Google Docs, Uber's rider app |
| A UI element or component name | Widget / LLD | Design an autocomplete, modal, data table, carousel |
| A product feature that is mostly one rich component | Hybrid | Design the Slack message composer; design Google Sheets' grid |

When it is ambiguous, ask. "Would you like me to focus on the overall app architecture, or on designing this component in depth?" is a strong opening question, not a weak one; it shows you know the two shapes exist. Some companies also say explicitly in the invitation which style they use.

## Application / Product HLD {#b6-sd-app-hld}

An application question — also called a product or high-level design question — asks you to design the frontend of a whole product: its main screens, how data moves between client and server, how state is organised, and how the app stays fast and reliable. Examples include a news feed, a video streaming site, a ride-hailing app, or a collaborative document editor.

**What it tests.** The interviewer wants to see that you can scope a large problem, choose an architecture that fits it, and identify where the hard parts are. Breadth matters: a reasonable design should touch requirements, page structure, rendering strategy, data fetching and caching, state ownership, the API, and a few non-functional areas. But breadth without depth is a list; you are also expected to pick **two or three areas that are genuinely hard for this product** and go deep. For a video site that might be adaptive streaming and the player's buffering states; for a document editor, real-time collaboration and conflict resolution; for a feed, pagination and list virtualization.

**How RADIO is weighted.** Requirements are critical because the product is large; you must cut scope aloud ("I'll focus on browsing and watching; uploads and payments are out of scope"). Architecture and data model get the most time. Interface focuses on client-server contracts more than component props. Optimizations concentrate on loading performance and the product's signature hard problem.

| RADIO step | Approximate share for an app question |
|---|---|
| Requirements | ~15% |
| Architecture | ~25% |
| Data model | ~20% |
| Interface (mostly client-server) | ~15% |
| Optimizations and deep dives | ~25% |

These shares are guidance, not rules; [[b6-sd-time-split]] turns them into minutes.

**Typical topics.** Page and route structure; rendering choice (client-side rendering, server-side rendering, static generation, streaming) with a reason ([[b6-rendering-strategy]]); a server-cache layer versus UI state; normalised entities; pagination; real-time updates (polling, Server-Sent Events, WebSocket); error and loading states; and at least one of performance, accessibility or internationalization in depth.

**Example opening for "Design YouTube".** "I'll focus on the watch page and the home recommendations grid. The hard parts are getting video to start quickly and keeping the player responsive while comments and recommendations load. I'll keep upload and creator tools out of scope." In three sentences the candidate has scoped the product and named where depth will go.

> [!MISTAKE] Going too deep too early
> Spending the first fifteen minutes on how the like button debounces requests leaves no time for the architecture. In an app question, sketch the whole system first, then choose deep dives — ideally ones the interviewer signals interest in.

## UI Component / Widget LLD {#b6-sd-widget-lld}

A widget question — also called a component or low-level design question — asks you to design one reusable piece of UI in detail: an autocomplete, a modal dialog, a data table, an image carousel, a date picker, nested comments. The result should be a specification another engineer could implement and a product team could adopt.

**What it tests.** Precision. The interviewer wants a clean **public API** (what props or options the component accepts and what events it emits), a clear model of its **internal state**, correct **keyboard and screen-reader behaviour**, sensible handling of **edge cases** (empty results, slow network, very long lists, right-to-left text), and performance considerations specific to the component. Many widget rounds also ask you to write some code — the component skeleton or a key function — so the design must be concrete enough to implement.

**How RADIO is weighted.** Requirements still come first but are narrower: who uses the component, which variants it needs, what is configurable. Architecture is small — the component's internal parts (input, listbox, option), and what it talks to (a data source passed in by the parent). Data model becomes **internal state**: query text, results, highlighted index, open or closed, request status. Interface becomes the centre of the answer: props, callbacks, controlled versus uncontrolled usage, extension points. Optimizations focus on runtime: debouncing, caching results, cancelling stale requests, virtualizing long option lists, and accessibility details.

| RADIO step | Approximate share for a widget question |
|---|---|
| Requirements | ~15% |
| Architecture (internal parts) | ~10% |
| Data model (internal state) | ~20% |
| Interface (component API) | ~25% |
| Optimizations, a11y and edge cases | ~30% |

**Worked sketch: autocomplete.** The internal state is small enough to write down:

```ts title="autocomplete-state.ts"
type Status = "idle" | "loading" | "success" | "error";
type AutocompleteState<T> = {
  query: string;
  results: T[];
  status: Status;
  highlightedIndex: number; // -1 means nothing highlighted
  open: boolean;
};

type Action = { type: "ArrowDown" } | { type: "ArrowUp" } | { type: "Escape" };

function reduce<T>(s: AutocompleteState<T>, a: Action): AutocompleteState<T> {
  const n = s.results.length;
  switch (a.type) {
    case "ArrowDown": // wrap from last to first
      return { ...s, open: true, highlightedIndex: n === 0 ? -1 : (s.highlightedIndex + 1) % n };
    case "ArrowUp":
      return { ...s, highlightedIndex: n === 0 ? -1 : (s.highlightedIndex - 1 + n) % n };
    case "Escape":
      return { ...s, open: false, highlightedIndex: -1 };
  }
}

let s: AutocompleteState<string> = {
  query: "re", results: ["react", "redux", "remix"], status: "success",
  highlightedIndex: -1, open: true,
};
for (const t of ["ArrowDown", "ArrowDown", "ArrowUp", "ArrowUp", "Escape"] as const) {
  s = reduce(s, { type: t });
  console.log(t.padEnd(9), s.highlightedIndex, s.open);
}
```

```output
ArrowDown 0 true
ArrowDown 1 true
ArrowUp   0 true
ArrowUp   2 true
Escape    -1 false
```

Writing state transitions like this lets you discuss behaviour precisely: pressing up from the first item wraps to the last (`(0 - 1 + 3) % 3 = 2`), and Escape closes and clears the highlight. An interviewer can then ask "should it wrap?" and you have a concrete place to change.

The public API might be `fetchSuggestions(query, signal)` supplied by the parent (so the widget is not tied to one backend), `onSelect(item)`, `renderItem(item)`, `debounceMs`, and `minQueryLength`. Passing an `AbortSignal` lets the widget cancel stale requests so a slow response for "re" cannot overwrite a faster one for "rea" — a classic **race condition** ([[b6-widget-autocomplete]]). For accessibility, the input has `role="combobox"` with `aria-expanded` and `aria-controls`, the list has `role="listbox"`, and the highlighted option is announced through `aria-activedescendant`, following the WAI-ARIA combobox pattern.

> [!INTERVIEW] What separates strong widget answers
> Strong candidates talk about the states nobody draws: loading, empty, error, offline, and what happens when the user types faster than the network responds. They also design for the component's consumers — "a product team will want to render custom rows, so I'll accept `renderItem`."

## Hybrid: Widget Inside a Product {#b6-sd-hybrid-question}

A hybrid question asks you to design a product feature whose core is one rich component, so you need both views: enough product context to justify decisions, and widget-level depth on the component itself. Examples: "Design the Google Sheets grid", "Design the Slack message composer", "Design the comments section of a video site", "Design the Gmail inbox list".

**Why hybrids exist.** Real frontend work rarely designs a component in a vacuum. The comments section of a video site has to know about authentication, real-time updates, pagination, moderation and the page's loading budget, as well as being a nested, keyboard-accessible list. Hybrid questions test whether you can move between zoom levels on purpose.

**How to run one.** Spend the first few minutes establishing product context — just enough to constrain the widget. Who uses it, how much data, real-time or not, which device. Then draw a small architecture showing where the widget sits: what data it receives from the page, what it fetches itself, what it emits. After that, zoom in and treat the component like a widget question: internal state, public interface, interactions, accessibility, edge cases. Finally zoom back out for optimizations that cross the boundary, such as lazy-loading the widget's code only when it scrolls into view, or sharing a cache with the rest of the page.

```mermaid title="Hybrid question: zoom out, zoom in, zoom out"
flowchart LR
  P["Product context: users, data size, real-time?"] --> B["Boundary: what the page gives, what the widget fetches"]
  B --> W["Widget depth: state, API, keyboard, edge cases"]
  W --> X["Cross-cutting: lazy load, shared cache, perf budget"]
```

**Example: comments under a video.** Product context: millions of viewers, comments are secondary to the video, so they must never slow its start; new comments arrive constantly on popular videos. Boundary: the page passes `videoId` and the current user; the comments widget fetches its own data with cursor pagination and loads its JavaScript only when scrolled near. Widget depth: threaded replies with lazy-loaded children ([[b6-widget-nested-comments]]), an accessible tree or list structure, an optimistic "post comment" flow with rollback, sort by top or newest. Cross-cutting: polling for new comments only while the section is visible, and a "Show new comments" button rather than auto-inserting text under the reader.

**The main risk** is falling fully into one zoom level. Candidates either design the whole video site and treat comments as one box, or design a generic comment list without noticing it must not compete with video playback. Saying aloud which zoom level you are at — "now I'll go inside the composer itself" — helps both you and the interviewer.

## Comparing the three types

| | Application (HLD) | Widget (LLD) | Hybrid |
|---|---|---|---|
| Zoom level | Whole product | One component | Product context, then one component |
| Centre of the answer | Architecture, data flow, rendering | Component API, state, a11y | Boundary between page and widget |
| Interface means | Client-server API | Props, events, callbacks | Both |
| Code expected | Rarely | Often a skeleton or key function | Sometimes |
| Typical failure | Too shallow everywhere | Drawing servers instead of props | Stuck at one zoom level |

## Common mistakes

- **Not checking the type.** If unsure, ask; a wrong assumption costs more than a question.
- **Treating a widget as an app.** CDNs and load balancers rarely matter for a modal. Define props, states and keyboard behaviour.
- **Treating an app as a widget.** A product question answered with one component's internals never shows architecture.
- **Forgetting consumers of a widget.** A reusable component needs extension points (custom rendering, controlled mode) and documentation-worthy defaults.
- **Hybrid without a boundary.** Not stating what the page provides and what the widget owns leads to duplicated or orphaned state.

## Interview perspective

**"Design a modal."** Recognise a widget question. Cover focus trapping and restoring focus on close, Escape to dismiss, `aria-modal` and labelling, scroll locking, stacking multiple modals, portal rendering, and the controlled `open`/`onClose` API ([[b6-widget-modal]], [[b4-accessible-modals]]).

**"Design Pinterest."** An app question. Scope to the home grid and pin detail; deep-dive on masonry layout with virtualization and image loading.

**"Design the Google Sheets grid."** A hybrid. Product context (sheet size, collaboration), then the grid component: virtualization in two dimensions, cell selection model, keyboard navigation, and how edits flow to collaborators ([[b6-practice-sheets]]).

```quiz
Q: The prompt is "Design an image carousel". Where should most of your time go?
- [ ] Server architecture and CDN configuration for images
- [x] The component's API, internal state, keyboard and screen-reader behaviour, and edge cases
- [ ] Choosing between server-side and client-side rendering for the whole site
> A carousel is a widget question. Image delivery matters a little (sizes, lazy loading), but the evaluation centres on how the component is configured and how it behaves — autoplay pause, focus, announcements, swipe, looping.
```

```quiz
Q: What most distinguishes a hybrid question from a pure widget question?
- [ ] Hybrid questions never involve accessibility
- [ ] Hybrid questions require backend database design
- [x] Product context constrains the widget, so you must define the boundary between the page and the component
> In a hybrid, facts about the product — data volume, real-time needs, the page's performance priorities — shape the widget's design. A pure widget question asks for a component reusable in any product, so that context is open.
```

## Practice

1. Classify each prompt and write a one-sentence scope: "Design Airbnb search", "Design a date picker", "Design the Figma layers panel", "Design Spotify".
2. For a data table widget, write the public props list including sorting, pagination and custom cell rendering. Mark which are controlled.
3. Take [[b6-practice-slack]] as a hybrid focused on the message list: write what the page passes to the list and what the list fetches itself.

## Quick revision {#quick-revision}

- Three shapes: application (HLD), widget (LLD), hybrid (widget inside a product). The noun in the prompt usually tells you; otherwise ask.
- App: breadth first, then two or three deep dives on the product's hardest parts; architecture and data model weigh most; interface means client-server API.
- Widget: component API, internal state, keyboard and ARIA, loading/empty/error states, race conditions, consumer extension points; code often expected.
- Hybrid: zoom out for product context, define the page–widget boundary, zoom in for widget depth, zoom out for cross-cutting optimizations.
- Failure modes: too shallow (app), servers instead of props (widget), stuck at one zoom level (hybrid).

## Key takeaways {#key-takeaways}

- The question type sets the zoom level, and the zoom level sets what "enough depth" means.
- Application questions reward scoping, architecture and well-chosen deep dives.
- Widget questions reward precise APIs, explicit state, accessibility and edge cases — designed for the component's consumers.
- Hybrid questions reward deliberate movement between product context and component detail, anchored by a clear boundary.
- RADIO applies to all three; only its weighting changes.
