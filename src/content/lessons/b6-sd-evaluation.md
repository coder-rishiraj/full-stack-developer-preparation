---
summary: Frontend system design rounds are scored on a handful of recurring signals — problem exploration, architecture, technical depth, trade-off reasoning and communication — inside a tight time budget. You will learn what interviewers write down, the mistakes that cost candidates most, and how to split a 45-minute round so every signal gets shown.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the signals interviewers typically assess in a frontend system design round
  - Identify common interview mistakes and the behaviour that replaces each
  - Plan a minute-by-minute split for a 45-minute round and adapt it for widget questions
  - Use checkpoints and verbal signposts to keep the interviewer aligned and the clock under control
---

## Introduction

A system design round feels open-ended, but the interviewer is rarely improvising their judgement. Most companies give interviewers a rubric: a short list of signals, each rated on a scale, plus written evidence for each rating. When the round ends, the interviewer writes things like "clarified requirements well; architecture reasonable; shallow on performance; did not discuss accessibility; communication clear". The hiring decision is built from those notes.

Knowing the signals changes how you use the time. A design that is technically excellent but never discusses trade-offs scores lower than a simpler design whose choices are explained. A candidate who spends 30 minutes on requirements produces no evidence for architecture or depth at all. This lesson covers what is being evaluated, the mistakes that most often lose points, and how to budget a 45-minute round. Exact rubrics differ by company and are usually not public, so treat the categories below as the common core that interview guides and interviewers describe, not as any one company's form.

## Before you start

- [[b6-radio-framework]] — the structure this lesson puts on a clock.
- [[b6-sd-question-types]] — the time split differs for application and widget questions.

## What interviewers evaluate

Most frontend design rubrics reduce to five signals. Each maps naturally onto RADIO steps, which is one reason the framework works well.

| Signal | What they look for | Where you show it |
|---|---|---|
| **Problem exploration** | Asks questions that change the design; states assumptions; scopes sensibly | Requirements |
| **Architecture** | Sensible components and layers; clear data flow; rendering choice justified | Architecture, data model |
| **Technical depth** | Real knowledge of browser, network, state, performance, accessibility | Interface, optimizations, deep dives |
| **Trade-offs** | Names alternatives and costs; chooses deliberately; adapts to new constraints | Throughout |
| **Communication** | Structured, audible reasoning; checks in; handles hints well | Throughout |

**Problem exploration** is about whether you design the right thing. A candidate who asks "how many items can the list hold, and do they change in real time?" before designing an autocomplete has shown it. One who asks ten questions with no design consequence has not.

**Architecture** is about whether the pieces make sense together: separation between view, state and data access; a believable data flow; state ownership that will not drift.

**Technical depth** is where frontend specialists stand out. It is not reciting terms; it is explaining mechanisms when asked — why virtualization helps (fewer DOM nodes mean less layout and memory work), why a stale request can overwrite a newer one and how `AbortController` prevents it, why `aria-activedescendant` keeps focus in the input. Interviewers usually probe one or two areas and judge from how far you can go.

**Trade-offs** distinguish senior answers. Every real choice has a cost: server rendering improves first paint but adds server load and hydration cost; WebSocket gives low latency but needs reconnection logic and does not pass through every corporate proxy as easily as plain HTTP. Saying the cost, and why you accept it here, is the signal.

**Communication** covers everything else: thinking aloud, using the whiteboard so the interviewer can follow, summarising decisions, and treating hints as collaboration. Interviewers often hint because they want to see a particular area; ignoring the hint wastes their effort and your time.

Seniority shifts the bar rather than the categories. A mid-level candidate is expected to reach a working design with some depth; a senior candidate is expected to drive the conversation, find the hard problems unprompted, and discuss trade-offs and failure modes without being asked.

> [!INTERVIEW] Evidence, not impressions
> Interviewers need to write down what you did. Make it easy: "I'm choosing cursor pagination over offsets because new posts shift offsets" is a quotable line. "I'd probably use some pagination" leaves nothing to write.

## Common Interview Mistakes {#b6-sd-common-mistakes}

The mistakes that cost candidates most in frontend design rounds are behavioural, not gaps in knowledge. Each one removes evidence for a signal on the rubric. Below, each mistake is paired with what it costs and the habit that replaces it.

**Jumping into solutions.** The candidate hears "design a chat app" and starts drawing WebSocket connections. Cost: no evidence of problem exploration, and a real risk of designing features nobody asked for. Fix: spend the first few minutes on requirements and write them down, even when the prompt feels obvious. Ask at least one question about users or devices and one about scale or quality.

**Endless clarification.** The opposite failure: fifteen minutes of questions, many with no design consequence. Cost: time for architecture and depth disappears. Fix: for each question, know what you would do differently depending on the answer. When the interviewer says "your call", choose, say why, and move on.

**Designing the backend.** In a frontend round, drawing database sharding and message queues shows the wrong expertise. Cost: little frontend depth on record. Fix: keep the server as one box unless a backend detail changes a client decision.

**Listing without choosing.** "We could use Redux, or Zustand, or Context, or React Query…" with no decision. Cost: zero trade-off signal; it sounds like a memorised list. Fix: name at most two alternatives, pick one, and give the reason tied to a requirement.

**Ignoring non-functional requirements.** The design handles features but never mentions performance, accessibility, error states or internationalization. Cost: these are where frontend specialists are expected to shine, so their absence is noticed. Fix: write at least two non-functional requirements at the start and return to them in optimizations.

**Only the happy path.** The design assumes every request succeeds instantly. Cost: weak depth signal. Fix: for each data flow, say what the user sees while loading, on error, when empty, and when offline. Mention race conditions where requests can return out of order.

**Silent thinking.** Long pauses while drawing, with no narration. Cost: the interviewer cannot credit reasoning they never heard, and cannot steer you. Fix: think aloud in short sentences — "I'm deciding where the draft lives; it only matters to the composer, so component state."

**Ignoring hints.** The interviewer asks "what happens with ten thousand items?" and the candidate answers in one line and returns to their plan. Cost: missed signal the interviewer was trying to give you a chance to show. Fix: treat a hint as a request for a deep dive; go there now.

**Running out of time before optimizations.** Cost: the strongest frontend evidence — performance and accessibility — never appears. Fix: watch the clock and use checkpoints ([[b6-sd-time-split]]).

**Over-engineering.** Micro-frontends, a custom state library and a service worker for a single-page widget. Cost: poor judgement signal. Fix: start with the simplest design that meets the requirements and add complexity only when a requirement demands it — and say that is what you are doing.

> [!MISTAKE] Defending a choice after new information
> When the interviewer adds a constraint that breaks your design, the weak response is to argue for the old design. The strong response is "that changes things — with offline support, the store needs persistence and a mutation queue; let me update the data model." Adapting is a trade-off signal, not an admission of failure.

## Time Split in a 45-Minute Round {#b6-sd-time-split}

A frontend system design round is commonly scheduled for 45 to 60 minutes, of which roughly 40 are for the design itself once introductions and your questions at the end are removed. The time split is a plan for spending those minutes so that every rubric signal gets evidence. Without a plan, time tends to drain into whichever step you find most comfortable.

A practical default for an **application question** in a 45-minute slot:

| Minutes | Phase | Output |
|---|---|---|
| 0–2 | Introductions | — |
| 2–8 | Requirements | Functional, non-functional, assumptions, out of scope written down |
| 8–18 | Architecture | Component and layer diagram, one user flow traced, rendering choice |
| 18–25 | Data model | Entities, normalisation, state ownership, mutation flow |
| 25–31 | Interface | Key API calls, pagination, error shape; main component props |
| 31–41 | Optimizations and deep dives | Perf, a11y, i18n tied to requirements; interviewer-chosen deep dive |
| 41–45 | Wrap-up and your questions | Summary of design and open trade-offs |

For a **widget question**, the same 40 minutes shift toward interface and behaviour:

| Minutes | Phase |
|---|---|
| 2–7 | Requirements: consumers, variants, configurability |
| 7–12 | Internal structure: parts of the component, what it talks to |
| 12–19 | Internal state and transitions |
| 19–29 | Public API, controlled versus uncontrolled, extension points; possibly code |
| 29–41 | Accessibility, edge cases, performance (debounce, cancellation, virtualization) |
| 41–45 | Wrap-up |

```mermaid title="Application question: 45-minute plan"
gantt
  dateFormat mm
  axisFormat %M
  section Round
  Intro           :00, 2m
  Requirements    :02, 6m
  Architecture    :08, 10m
  Data model      :18, 7m
  Interface       :25, 6m
  Optimizations   :31, 10m
  Wrap-up         :41, 4m
```

**Checkpoints make the plan usable.** You cannot watch a clock every minute, so fix two or three moments to check: at about minute 8 you should be leaving requirements; at about minute 25 the architecture and data model should exist; at about minute 35 you should be in optimizations. If you are behind at a checkpoint, compress the next step to its essentials — for example, name only the two most important API calls — rather than skipping the last step entirely.

**Signposting keeps the interviewer aligned.** At each transition, say one sentence: "Requirements are clear; I'll sketch the architecture now." At the end of a step: "So far: normalised posts and users, cursor in the feed store, optimistic likes. Anything you'd like me to look at more before I define the API?" This gives the interviewer a natural point to redirect you, which is far better than being interrupted mid-thought.

**The interviewer's direction outranks your plan.** If they say "let's skip the API and talk about performance", follow them. The split is a default for when you are driving; when they steer, they are telling you which signal they still need evidence for.

**For a 60-minute round**, scale the middle phases rather than requirements: requirements stay around 6–8 minutes, and the extra time goes into deeper dives and a second optimization area.

> [!TIP] Leave the last minutes for a summary
> A 60-second recap — the main decisions, the biggest trade-off, and what you would do with more time — gives the interviewer a clean set of notes to write from and shows you can see the design as a whole.

## Worked example: a round that goes off plan

Suppose the prompt is "Design a Kanban board like Trello" and at minute 20 you are still on architecture because the interviewer asked about drag-and-drop. At the minute-25 checkpoint you are five minutes behind. A good recovery: summarise the architecture in one sentence, cover the data model briefly (boards, columns, cards normalised by id; card order as a fractional position or ordered id list per column), name only the move-card API call with its optimistic update and rollback, then spend the remaining time on drag-and-drop accessibility (keyboard moves with announcements through a live region) and real-time sync between collaborators. Because drag-and-drop was the interviewer's interest, connecting the optimizations back to it uses the hint rather than ignoring it.

## Common mistakes in timeboxing

- **No clock at all.** Glance at a watch or the call timer at each checkpoint.
- **Skipping the last phase instead of compressing earlier ones.** Optimizations carry heavy frontend signal; trim the middle instead.
- **Rigidly following the plan against the interviewer's lead.** The plan serves the conversation.

## Interview perspective

**"We have ten minutes left — what would you prioritise?"** This tests judgement. Pick the area most tied to the product's core requirement (for a feed, scroll performance and accessibility), say briefly what you would leave out, and go.

**"How would you know your design is working in production?"** A depth and maturity probe: real-user monitoring of Core Web Vitals, error tracking, and feature-level metrics ([[b6-observability]]).

```quiz
Q: At the 25-minute checkpoint of a 45-minute round you are still on architecture. What is the best move?
- [ ] Finish the architecture in full detail, then skip optimizations
- [x] Summarise the architecture, compress the data model and interface to essentials, and protect time for optimizations
- [ ] Ask the interviewer for an extra fifteen minutes
> Optimizations — performance and accessibility — carry much of the frontend signal. Compressing middle steps keeps evidence for every signal; skipping the last phase leaves a gap the interviewer must write down.
```

```quiz
Q: Which candidate statement gives the interviewer the clearest trade-off evidence?
- [ ] "We could use Redux, Zustand, Context or React Query."
- [ ] "I'll use a state library."
- [x] "I'll keep server data in a query cache rather than a global store, because it handles refetching and staleness, at the cost of another library."
> The third names a choice, the reason tied to a need, and the cost. The first lists options without choosing; the second chooses without a reason.
```

```quiz
Q: Why is "only the happy path" a costly mistake in a frontend round?
- [ ] Interviewers dislike optimistic updates
- [x] Loading, error, empty and race-condition handling are core frontend depth, so ignoring them removes evidence for technical depth
- [ ] It makes the architecture diagram too small
> Real UIs spend much of their complexity on non-happy paths. Discussing them shows you have built real frontends; skipping them leaves the depth signal thin.
```

## Practice

1. Run a mock of [[b6-practice-kanban]] with a timer and the checkpoints at minutes 8, 25 and 35. Note where you were at each.
2. Record yourself answering "Design an autocomplete" for 40 minutes. Count silent stretches longer than 20 seconds.
3. From the mistakes list, pick the two you are most prone to and write one replacement sentence for each that you will say in your next mock.

## Quick revision {#quick-revision}

- Five signals: problem exploration, architecture, technical depth, trade-offs, communication. Seniority raises the bar, not the categories.
- Make evidence quotable: choice + reason + cost.
- Top mistakes: jumping to solutions, endless clarification, designing the backend, listing without choosing, ignoring non-functional needs, happy path only, silent thinking, ignoring hints, running out of time, over-engineering, defending a broken design.
- 45-minute app split: requirements ~6, architecture ~10, data ~7, interface ~6, optimizations ~10, wrap-up ~4.
- Widget split shifts time into state, public API, accessibility and edge cases.
- Checkpoints at about minutes 8, 25 and 35; compress middle steps rather than skipping the end; signpost transitions; follow the interviewer's lead.

## Key takeaways {#key-takeaways}

- Interviewers score evidence against a rubric; every RADIO step is a chance to produce evidence for specific signals.
- Most lost points are behavioural — rushing, rambling, not choosing, not narrating — and are fixable with practice.
- Trade-offs stated with reasons and costs are the clearest marker of seniority.
- A time plan with checkpoints keeps every signal covered; compress rather than skip.
- The interviewer's steering is information about which evidence they still need — follow it.
