---
summary: Reading about system design does not make you good at doing it under a clock. This lesson turns preparation into a training loop - fast diagramming, timed mocks with structured feedback, a gap log with spaced re-testing, solving one problem several ways, calibrating to the company and level, and building small systems you load, break and rebuild - so that every hour of practice fixes a specific weakness.
difficulty: intermediate
minutes: 80
objectives:
  - Design a weekly practice loop that targets measured weaknesses instead of re-reading familiar material
  - Run a timed 45-minute mock, record it, and score it against a rubric that separates content from process
  - Maintain a gap log and schedule each gap for spaced re-testing until it is fixed
  - Compare two or three designs for the same problem on latency, consistency, cost, complexity and failure behaviour
  - Calibrate scope and depth to the level and kind of company you are interviewing with
  - Build, load-test, break and rebuild a small system to turn textbook claims into numbers you have measured
---

## Introduction

Most people prepare for system design interviews by consuming: reading design write-ups, watching walkthroughs, collecting diagrams. After a few weeks they can recognise a good design when they see one. Then, in the interview, they are handed a blank canvas and a vague prompt, and the recognition does not convert into production. They run out of time before the interesting part, freeze when the interviewer pushes on a choice, or draw a diagram so messy that nobody can follow it.

The gap is the same one that separates someone who has watched many chess games from someone who can play under a clock. **Recognition** (knowing a good answer when you see it) and **generation** (producing one yourself, in order, while talking, in 45 minutes) are different skills, and only practice that exercises generation builds the second one.

**Deliberate practice** is the name for practice designed to improve a specific weakness: a defined task, performed at the edge of your current ability, with fast and honest feedback, repeated until the weakness is gone. The term comes from research on expert performance (K. Anders Ericsson and colleagues, starting in the early 1990s). You do not need the research to use the idea; you need the habits it implies:

- practise the actual task (designing aloud on a canvas under time pressure), not a comfortable substitute (reading);
- get feedback that names specific failures, not a general feeling;
- write the failures down and come back to them until they stop happening;
- spend most of your time on what you are bad at, which is uncomfortable by design.

This lesson covers six practices that together make that loop work for system design: [[d9-whiteboard-speed|fluency with the drawing tool]], [[d9-mock-interviews|timed mocks with feedback]], [[d9-design-retrospective|a retrospective and gap log]], [[d9-multiple-solutions|solving one problem several ways]], [[d9-company-calibration|calibrating to the company and level]], and [[d9-build-break-measure|building, measuring and breaking real systems]]. It ends with a weekly plan you can follow.

## Before you start

This lesson is about *how to practise* the interview, so it assumes you know what the interview asks for:

- **The interview framework** — the phases of a design interview and what each one produces. See [[d9-interview-framework]] and [[d9-time-budget]].
- **Requirements and estimation** — turning a prompt into functional and non-functional requirements and numbers. See [[d9-requirements]] and [[d8-estimation-method]].
- **Trade-offs** — how to compare options and say why one fits. See [[d9-tradeoffs]].
- **A few building blocks** — caches, queues, replication and sharding at the level of [[d5-caching]], [[d5-queues]], [[d4-replication]] and [[d5-sharding]]. You will practise on problems that use them.

You do not need to have finished the D10 design problems; they are the material you practise *on*, starting with [[d10-url-shortener]].

## The intuition: practising a language, not reading a phrasebook

Think about learning to speak a foreign language. Reading a phrasebook teaches you that the phrases exist. Speaking with a patient partner, making mistakes, being corrected, and noticing that you always mix up the same two verb forms is what makes you fluent. And a good learner keeps a notebook of the mistakes they keep making, and drills those, rather than re-reading the chapters they already know.

System design practice works the same way. Each design problem in Track D is a phrasebook entry. A mock interview is a conversation. Feedback tells you which mistakes you made. The gap log is the notebook. And the drills target the notebook, not the chapters you enjoy.

The analogy stops working in one place: in a language, fluency means one correct answer said smoothly. In system design there is rarely one correct answer; there are several defensible ones, and the skill being tested is choosing between them and explaining the choice. That is why one of the practices below is to solve the same problem more than once, in different ways.

## The practice loop

Every practice session, whatever its form, should pass through the same five steps. The diagram shows the loop; the arrow back from "re-test" is the part most people skip.

```mermaid title="The deliberate practice loop"
flowchart LR
  A["Pick a target: a problem plus one weakness to work on"] --> B["Attempt under realistic conditions (timed, aloud, on a canvas)"]
  B --> C["Feedback: recording, rubric, partner notes"]
  C --> D["Retrospective: write concrete gaps in the gap log"]
  D --> E["Drill the gaps: read, build, re-draw"]
  E --> F["Re-test the gap days later"]
  F --> A
```

Notice that reading appears only in step E, and only in service of a gap you have already found. That inversion — attempt first, read second — is the single change that makes preparation efficient. If you read the URL shortener write-up before attempting it, you will remember the answer and learn nothing about whether you could have produced it.

### How much practice is enough?

Estimation applies to your preparation too. Suppose you have six weeks and can spend 8 hours a week. A useful split is:

| Activity | Hours per week | Over six weeks |
|---|---|---|
| Timed solo or partner mocks (45 min + 15 min review each) | 3 (three mocks) | 18 mocks |
| Drilling gaps from the log (reading, re-drawing, small builds) | 3 | 18 hours |
| One build-measure-break project | 1.5 | 9 hours |
| Diagram and estimation speed drills | 0.5 | 3 hours |

Eighteen mocks across, say, twelve distinct problems is enough to see every common building block several times and to watch your rubric scores move. Fewer than about eight mocks is usually not enough to break the habit of running out of time, because time management only improves with repetitions under a clock.

## Whiteboard and Excalidraw fluency {#d9-whiteboard-speed}

**Whiteboard fluency** is the ability to draw a clear architecture diagram fast enough that drawing never becomes the bottleneck of your thinking. In a 45-minute interview you will draw a high-level design, change it two or three times as requirements shift, and zoom into one or two components. If each box costs you thirty seconds of fiddling with a tool, you lose five or more minutes, and worse, you stop talking while you fiddle, which is the moment the interviewer loses track of your reasoning.

Most remote interviews today use a shared online whiteboard. Excalidraw is a common choice because it is free and needs no account; other companies use their own tools, a collaborative document, or a physical whiteboard on site. Ask the recruiter which tool you will use, then practise in exactly that tool. The skills transfer between tools; the shortcuts do not.

### What fast drawing consists of

Fluency is a handful of small mechanical skills:

- **Shape shortcuts.** Excalidraw assigns single keys to tools (for example `R` for a rectangle, `A` for an arrow, `T` for text, `D` for a diamond, `O` for an ellipse). Open the tool's keyboard-shortcut help to confirm them, because shortcuts change between versions and tools. Drawing ten boxes with the keyboard is several times faster than clicking a toolbar.
- **Duplicating.** Three identical application servers are one box drawn and duplicated (in Excalidraw, `Ctrl/Cmd+D` or Alt-drag), not three boxes drawn.
- **Bound arrows.** Arrows that attach to shapes move with them when you rearrange the diagram. Unattached arrows turn every rearrangement into redrawing.
- **Labels inside shapes.** Typing directly into a selected shape keeps the label with it.
- **Stencils of your own.** Decide in advance how you draw a client, a load balancer, a service, a database (a cylinder or a box with a marker), a cache, a queue and an object store, and draw them the same way every time. Consistency means the interviewer learns your notation once.

### What a legible diagram looks like

Speed is useless if the result cannot be read. The conventions below are covered in depth in [[d9-diagram-legibility]]; in practice they reduce to a few rules:

1. **Flow goes one way.** Clients on the left (or top), data stores on the right (or bottom). Requests travel left to right.
2. **Separate the read path and the write path** when they differ, for example by drawing them in different colours or numbering the steps (1, 2, 3 on the write path; a, b, c on the read path).
3. **Label arrows with what flows**, not just that something flows: "POST /links", "click event", "cache miss".
4. **Leave space.** Draw the first version with gaps between components so that when the interviewer asks "where would a queue go?", there is room to insert it without redrawing.
5. **Keep a legend or a notes column** on the canvas for numbers (QPS, storage) and decisions ("302 not 301 because of analytics"). The canvas then doubles as your notes for the wrap-up.

### A speed drill

Pick five problems you know. For each, set a timer for **four minutes** and draw only the high-level design, with labelled arrows, saying aloud what each component does. Repeat the same five problems the next week. A reasonable target is a clean, labelled high-level diagram of a familiar problem in three to four minutes while narrating. When you hit it, the drawing has stopped being the bottleneck.

> [!TIP] Draw before you need it
> Before every mock, spend two minutes drawing your stencil set (client, load balancer, service, database, cache, queue, object store, CDN) in the actual tool. It warms up your fingers and catches tool surprises - a different version, a missing shortcut - before they cost you interview time.

### When the canvas fails you

Tools fail: the shared board does not load, your edits lag, or the interviewer cannot see your screen. Have a fallback ready that you have practised at least once: a plain-text diagram in the shared document (`client -> LB -> api -> [cache] -> db`), or a Mermaid-style list of nodes and edges. Saying "the board is lagging, I'll sketch this as text and we can switch back" is a calm, professional recovery; spending five minutes fighting the tool is not.

```quiz
Q: You lose about four minutes per mock fiddling with arrows and box sizes, and you notice you stop talking while you do it. What is the most effective fix?
- [ ] Switch to drawing fewer components so there is less to draw
- [x] Drill the drawing mechanics (shortcuts, duplication, bound arrows, a fixed stencil set) in the interview's actual tool until a familiar high-level design takes three to four minutes while narrating
- [ ] Draw the diagram at the end, after explaining the design verbally
- [ ] Ask the interviewer to draw for you
> The problem is mechanical, so the fix is mechanical practice in the real tool. Drawing fewer components hides the problem by producing a thinner design. Drawing at the end loses the main benefit of the diagram, which is a shared picture to point at while you reason. The silence while fiddling is a second cost: the interviewer cannot follow reasoning you do not say aloud.
```

## Timed mock interviews and feedback {#d9-mock-interviews}

A **mock interview** is a full rehearsal: a prompt you have not prepared, a 45-minute clock, a canvas, and someone (or something) asking questions. It is the only practice that exercises all the interview's skills at once - requirements gathering, estimating, drawing, deep-diving, defending choices and managing time - and the only one that reveals how they interfere with each other. You might know caching perfectly and still never reach the caching discussion because you spent fifteen minutes on requirements.

### Three ways to run a mock

| Format | Feedback quality | Cost | Choose this when |
|---|---|---|---|
| **Solo, recorded** - you read a prompt, set a timer, talk aloud and record screen and voice | Low in the moment, good on review: you see your own silences and drift | Free, any time | Early on, to build the habit of talking while drawing and to find time-management problems |
| **Peer mock** - a friend or study partner plays the interviewer from a prepared prompt and follow-up list | Medium: catches unclear explanations and untested assumptions | Free; costs the partner's time (swap roles) | Once you can finish a design in time, to practise being questioned |
| **Experienced interviewer** - a colleague who conducts design interviews, or a paid mock service | High: calibrated to what real panels reward | Time favours or money | In the final two or three weeks, to calibrate your level |

All three formats are useful at different stages. The most common mistake is to skip the solo recorded mock because it feels awkward. Watching yourself is the cheapest feedback there is, and almost everyone discovers something they did not know: long silences, filler, re-drawing the same box, or never stating a number.

### Running a mock properly

Realism matters because you are training for a specific situation:

1. **Use an unseen prompt.** Pick from a list you have not studied, or have your partner pick. A known prompt tests memory, not design.
2. **Start the clock and do not pause it.** If you need to look something up, note it and keep going; in the real interview you cannot look things up either.
3. **Talk the whole time.** Narrate what you are thinking and why. This is the skill most people have not practised.
4. **Have the interviewer interrupt.** A partner should ask clarifying questions, challenge one choice ("why not a NoSQL store?"), and change one requirement midway ("now it must work across regions"). The [[d9-defend-adapt]] lesson covers how to respond.
5. **Stop at 45 minutes**, even mid-sentence. Then do the review immediately while it is fresh.

### Measuring time: where did the minutes go?

The most actionable data from a recorded mock is when you moved between phases. Mark the minute at which you started each phase, then compare it with a plan (the plan below follows the time budget in [[d9-time-budget]]). The program does this comparison for a typical first mock:

```js title="mock-timer.js"
// Compare a recorded mock interview against a 45-minute plan.
const plan = [                       // [phase, planned minutes]
  ['requirements', 5], ['estimates', 4], ['api + data model', 6],
  ['high-level design', 10], ['deep dives', 15], ['wrap-up', 5],
];
// Minute marks at which you moved to each phase, read off the recording.
const actualStarts = [0, 9, 16, 24, 38, 45];
const END = 45;                      // the interviewer stopped you here

let plannedStart = 0;
console.log('phase              planned    actual   drift');
plan.forEach(([phase, minutes], i) => {
  const start = actualStarts[i];
  const end = i + 1 < actualStarts.length ? actualStarts[i + 1] : END;
  const actual = Math.max(0, Math.min(end, END) - start);
  const drift = start - plannedStart;
  console.log(`${phase.padEnd(18)} ${String(minutes).padStart(4)} min ` +
    `${String(actual).padStart(5)} min   ${drift >= 0 ? '+' : ''}${drift} min late to start`);
  plannedStart += minutes;
});
const deepDive = actualStarts[5] - actualStarts[4];
console.log(`deep dives got ${deepDive} of 15 planned minutes; wrap-up got ${END - actualStarts[5]}`);
```

```output
phase              planned    actual   drift
requirements          5 min     9 min   +0 min late to start
estimates             4 min     7 min   +4 min late to start
api + data model      6 min     8 min   +7 min late to start
high-level design    10 min    14 min   +9 min late to start
deep dives           15 min     7 min   +13 min late to start
wrap-up               5 min     0 min   +5 min late to start
deep dives got 7 of 15 planned minutes; wrap-up got 0
```

Read the drift column from top to bottom. Every early phase ran a few minutes long, none of them dramatically, and the overruns compounded: by the time the deep dives started, the candidate was 13 minutes behind, so the part of the interview where senior signal is earned got less than half its time and the wrap-up vanished. This is the typical shape of a first mock. The fix is not "go faster" in general; it is specific: cap requirements at five minutes by preparing a short list of standard clarifying questions, and state estimates as round numbers without long arithmetic. Change `actualStarts` to your own recording and the same table tells you where your minutes go.

### Feedback that you can act on: the rubric

"That went OK" is not feedback. A **rubric** breaks the interview into dimensions and scores each one, so that you can compare mocks and see which dimension is not improving. A practical rubric for system design has six to eight dimensions, each scored 1 to 4:

| Dimension | 1 (missing) | 4 (strong) |
|---|---|---|
| Requirements | Starts drawing immediately | Clarifies users, core use cases, scale and the one or two non-functional requirements that drive the design, in about five minutes |
| Estimation | No numbers, or numbers with no consequence | Round numbers that lead to a decision ("60k reads/s at peak, so a cache in front of the database") |
| API and data model | Skipped or vague | Concrete endpoints and a schema shaped by access patterns |
| High-level design | Boxes without explanation | Every component justified by a requirement; read and write paths clear |
| Deep dives | Surface-level | Takes the hardest one or two parts to mechanism level (algorithms, failure behaviour, numbers) |
| Trade-offs | States choices as facts | Names alternatives, compares them on the dimensions that matter here, says when the other choice would win |
| Communication | Long silences, interviewer must drag answers out | Narrates, checks in, adapts to hints |
| Time management | Never reaches deep dives | Hits each phase roughly on budget and leaves time to summarise |

Score separately for **content** (what you said) and **process** (how you got there). A candidate with excellent content and poor time management and one with average content and excellent process need different drills.

> [!WARNING] Grading yourself kindly
> Solo scoring drifts upward because you know what you meant. Score from the recording, not from memory, and score what a stranger would have heard. If you said "we'd cache this" without saying what, where and with what invalidation, that is a 2 for the deep dive, not a 3.

### What happens when a mock goes wrong

The point of mocks is to fail in private. Practise the recoveries too:

1. **You blank on a component.** Say what you need it to do ("I need something that holds the hot 1% of links in memory with sub-millisecond reads"), draw a box with that label, and move on. A box defined by its requirement is better than a silent pause trying to remember a product name.
2. **The interviewer says your design does not work.** Ask what scenario they have in mind, trace it through your diagram aloud, and either fix it or explain why it holds. Do not defend by repeating yourself.
3. **You realise at minute 30 that an early choice was wrong.** Say so, explain the consequence, and change it. Interviewers reward noticing your own mistake far more than they penalise the mistake.
4. **You are running out of time.** Name what you would cover next and why ("with ten more minutes I'd deep-dive the hot-key problem, because a viral link concentrates load on one cache shard"). That sentence shows judgement even when there is no time to show detail.

```quiz
Q: After three solo recorded mocks, your deep dives consistently get 6 to 8 minutes instead of the planned 15. Your rubric scores for the deep dives themselves are fine when you reach them. What should you work on?
- [ ] Deep-dive content: read more about caching and sharding
- [x] The earlier phases' time: find which phases overrun (usually requirements and estimation) and cap them with prepared questions and rounder arithmetic
- [ ] Skip the API and data model so the deep dives start earlier
- [ ] Nothing; 6 to 8 minutes of deep dive is normal
> The rubric says the deep-dive content is fine, so reading more targets the wrong weakness. The lost minutes come from earlier phases overrunning and compounding, which is a process problem with a process fix. Skipping the API and data model trades one weakness for another; those phases are short when done crisply, and interviewers expect them.
```

## Design retrospective and gap log {#d9-design-retrospective}

A **design retrospective** is the review you do straight after a mock or practice design: you compare what you produced with what a strong answer would contain and write down, precisely, what was missing. The output is a **gap log**: a running list of specific weaknesses, each with a date, the problem where it appeared, and a plan to fix it. The log is the engine of deliberate practice, because it decides what the next practice session drills.

### What a useful gap looks like

The difference between a useful and a useless gap entry is specificity. Compare:

| Vague (useless) | Specific (actionable) |
|---|---|
| "Weak on caching" | "Did not say what happens when a viral link's cache entry expires (stampede); did not know request coalescing" |
| "Estimation was slow" | "Spent 4 minutes converting 1B/day to QPS; did not remember 1 day ≈ 10^5 s" |
| "Database choice" | "Chose Cassandra for the link table but could not explain why over Postgres when the data is 3 TB and the access is by primary key" |
| "Ran out of time" | "Requirements took 9 minutes because I asked about features one by one; need a five-question opener" |

A specific gap tells you exactly what to read, draw or build, and it can be **re-tested**: next week, give yourself a prompt where the stampede matters and check whether you raise it unprompted.

### How to run the retrospective

Do it within an hour of the mock, in about fifteen minutes:

1. **Score the rubric** from the recording.
2. **List what the interviewer asked that you could not answer well.** Each one is a gap.
3. **Compare with a reference design.** After (never before) the attempt, read a good design for the same problem, such as the D10 lessons. For each section of the reference - requirements, estimates, API, data model, high-level design, deep dives, failure handling, trade-offs - mark whether you covered it. Each uncovered item that a reasonable interviewer would expect is a gap.
4. **Write each gap as a sentence about a behaviour** ("did not...", "could not explain..."), add the problem and date, and pick a fix: a lesson to read, a diagram to redraw, a mechanism to build.
5. **Note what went well**, briefly. It tells you what not to spend time on.

### Re-testing gaps with spaced intervals

A gap is fixed when you stop making the mistake without being reminded, days later, in a different problem. Reading the fix once does not achieve this; memory fades quickly unless it is retrieved again at growing intervals. A simple schedule re-tests each gap after 1, 3, 7, 14 and 30 days: each time you pass (you raised the point unprompted in a new problem), the gap moves to the next interval; each time you fail, it goes back to the start.

The program below keeps rubric scores for three mocks, sorts the dimensions to decide what to drill, and schedules re-tests for three gaps.

```js title="gap-log.js"
// A gap log: rubric scores per mock (1 = missing, 4 = strong) and the concrete
// gaps you found. It answers two questions: what to drill next, and when to
// re-test each gap.
const mocks = [
  { date: '2026-11-02', problem: 'url shortener',
    scores: { requirements: 3, estimation: 2, data: 3, deepDive: 2, tradeoffs: 2, time: 2 } },
  { date: '2026-11-09', problem: 'chat',
    scores: { requirements: 3, estimation: 3, data: 2, deepDive: 2, tradeoffs: 2, time: 3 } },
  { date: '2026-11-16', problem: 'news feed',
    scores: { requirements: 4, estimation: 3, data: 3, deepDive: 2, tradeoffs: 3, time: 3 } },
];

const dims = Object.keys(mocks[0].scores);
const rows = dims.map((d) => {
  const series = mocks.map((m) => m.scores[d]);
  const avg = series.reduce((a, b) => a + b, 0) / series.length;
  return { d, series, avg, trend: series.at(-1) - series[0] };
});
rows.sort((a, b) => a.avg - b.avg || a.trend - b.trend);
console.log('dimension      scores  avg  trend');
for (const { d, series, avg, trend } of rows) {
  console.log(`${d.padEnd(13)} ${series.join(' ')}  ${avg.toFixed(1)}  ${trend >= 0 ? '+' : ''}${trend}`);
}
console.log(`drill next: ${rows[0].d}, then ${rows[1].d}`);

// Spaced re-testing: each gap is re-tested after 1, 3, 7, 14, 30 days.
// Passing moves it to the next interval; failing sends it back to the start.
const INTERVALS = [1, 3, 7, 14, 30];
const addDays = (date, n) => {
  const d = new Date(`${date}T00:00:00Z`);
  d.setUTCDate(d.getUTCDate() + n);
  return d.toISOString().slice(0, 10);
};
const gaps = [
  { gap: 'forgot hot-key handling for viral links', step: 0, lastTest: '2026-11-02', passed: true },
  { gap: 'could not size the cache from QPS',       step: 2, lastTest: '2026-11-09', passed: false },
  { gap: 'no failure story for the queue',          step: 3, lastTest: '2026-11-16', passed: true },
];
for (const g of gaps) {
  const step = g.passed ? Math.min(g.step + 1, INTERVALS.length - 1) : 0;
  console.log(`${g.gap.padEnd(40)} next test ${addDays(g.lastTest, INTERVALS[step])}` +
    ` (${INTERVALS[step]} day${INTERVALS[step] === 1 ? "" : "s"})`);
}
```

```output
dimension      scores  avg  trend
deepDive      2 2 2  2.0  +0
tradeoffs     2 2 3  2.3  +1
data          3 2 3  2.7  +0
estimation    2 3 3  2.7  +1
time          2 3 3  2.7  +1
requirements  3 3 4  3.3  +1
drill next: deepDive, then tradeoffs
forgot hot-key handling for viral links  next test 2026-11-05 (3 days)
could not size the cache from QPS        next test 2026-11-10 (1 day)
no failure story for the queue           next test 2026-12-16 (30 days)
```

Two things in the output are worth noticing. First, the sort uses average and then trend: deep dives are both the lowest *and* flat, which is the signature of a weakness that ordinary practice is not fixing, so it needs a dedicated drill (for example, taking one component of each problem down to mechanism level in writing). Requirements, by contrast, is already the strongest and still improving; spending more time on it would be comfortable and nearly useless. Second, the failed gap ("could not size the cache") went back to a one-day interval even though it had reached the 7-day step, while the passed gap moved to 30 days. The schedule spends your time where the evidence says you are weak.

A spreadsheet works as well as code. What matters is that the log exists, that each entry is specific, and that you actually re-test.

```quiz
Q: Which gap-log entry is most useful?
- [ ] "Need to get better at databases"
- [ ] "Read the replication chapter again"
- [x] "Chose async replication for the payments ledger and could not say what is lost when the leader fails before replicating; re-test with a problem that has money in it"
- [ ] "Mock went badly, interviewer seemed unimpressed"
> The third entry names a behaviour, the specific missing knowledge (what asynchronous replication loses on leader failure), and a way to re-test it in a new context. The first is too broad to drill. The second is a fix with no recorded problem, so you cannot tell later whether it worked. The fourth is a feeling, not a gap.
```

## Compare multiple solutions to one problem {#d9-multiple-solutions}

**Solving one problem several ways** means taking a design problem you have already done and deliberately producing a second and third design that make different core choices, then comparing them. It is the practice that builds trade-off judgement, because a trade-off is only visible when you have two real options side by side.

Interviewers rarely ask "what is the answer?". They ask "why this and not that?", and they change a requirement to see whether you can move to a different point in the design space. A candidate who has only ever built one design per problem has one answer memorised and no map around it.

### How to do it

Take a problem you have attempted once. Identify its one to three **pivotal decisions** - the choices that change the rest of the design - and for each, list the realistic options. Then design the whole system again with a different combination, and write a comparison table.

For a URL shortener ([[d10-url-shortener]]), the pivotal decisions are:

- **How short codes are generated**: random codes with a uniqueness check; a global counter allocated in ranges and encoded in base 62; or a hash of the long URL.
- **Where redirects are served from**: application servers behind a cache, or the CDN edge holding redirect rules.
- **How clicks are counted**: synchronously in the redirect path, or asynchronously through a log or queue.

Three end-to-end designs fall out of different combinations:

| | Design A: random codes, cache-aside, async clicks | Design B: range-allocated counter, CDN edge redirects | Design C: hash of URL, synchronous counters |
|---|---|---|---|
| Redirect latency | Low: one cache read in-region | Lowest: answered at the edge near the user | Low, but every redirect also performs a write |
| Consistency | New link readable as soon as its row commits | Edge copies lag; a new or edited link may take seconds to propagate | Strong counts; dedup gives "same URL, same code" |
| Cost | Cache cluster plus database | CDN rules or edge storage cost at scale; less origin compute | Write-heavy database sized for every click |
| Complexity | Moderate: retry on collision | Higher: range allocator, edge invalidation, scrambling so codes are not sequential | Collision handling for truncated hashes; hot counter rows |
| Failure behaviour | Cache down: database takes full read load | Origin down: edges keep serving cached redirects | Database slow: redirects slow, because counting is in-path |
| Choose this when | General case; the default interview answer | Global audience, extreme read volume, analytics tolerant of sampling | Small scale, or a product promise of one code per URL |

Writing this table forces you to know each option's failure behaviour and cost, not just its happy path. It also prepares you for the most common follow-up shape: "suppose analytics must be exact", "suppose users are global", "suppose the same URL must always get the same code". Each one moves you to a different column, and you already know what changes.

### Variations of the exercise

- **Change one non-functional requirement** and redesign: ten times the scale, strict consistency, a tiny budget, a single region, or data residency rules.
- **Remove a building block**: design the feed without a message queue, or the chat system without WebSockets. It shows you why the block was there.
- **Explain the losing design charitably**: write the paragraph an advocate of Design C would write. If you cannot, you do not understand why anyone would choose it, and an interviewer probing it will find that out.

> [!INTERVIEW] What interviewers listen for
> "I'd use random codes" is a choice. "Random codes cost a uniqueness check per create, which is cheap at 200 creates per second; a counter avoids the check but needs a coordinator and makes codes guessable unless scrambled, so at this scale I'd take random" is a decision. The second sentence is only available to someone who has designed both.

```quiz
Q: You have designed a news feed once, using fan-out on write. What is the best next exercise for building trade-off judgement on this problem?
- [ ] Re-do the same design faster
- [ ] Read three more write-ups of fan-out on write
- [x] Design it again with fan-out on read, then with a hybrid for high-follower accounts, and compare all three on latency, write cost, storage, complexity and failure behaviour
- [ ] Move on to a different problem
> Speed and more reading both stay inside the one design you know. Producing the alternatives and comparing them on the same dimensions is what reveals when each one wins, which is exactly what the follow-up questions test ("what about a user with 50 million followers?"). Moving on is fine eventually, but only after the comparison, which is where most of the learning in this problem is.
```

## Company and level-specific calibration {#d9-company-calibration}

**Calibration** means adjusting your preparation and your in-interview depth to what a particular company expects at a particular level. The same prompt ("design a notification system") is asked to new graduates and to principal engineers, and a strong answer looks different for each. Calibration is how you avoid two opposite failures: under-delivering (a mid-level answer in a senior loop) and over-engineering (a planet-scale design for a problem that needed one database).

### What changes with level

Exact expectations vary by company and change over time, so treat the table as a typical pattern, not a rule. Ask your recruiter what the design round covers at your level; they usually tell you.

| Level (typical titles) | What the interviewer mostly checks | Depth expected |
|---|---|---|
| Entry / early career | Often no system design round; if there is one, sensible components and clear reasoning | A working design for the stated scale; knows what a cache, a database index and a load balancer do |
| Mid-level | A complete, coherent design with justified components | Can deep-dive one area with guidance; names the main trade-offs |
| Senior | Drives the interview; identifies the hard parts unprompted; quantifies | Two deep dives to mechanism level; failure handling; explicit trade-offs; changes design when requirements shift |
| Staff and above | Judgement across the whole lifecycle: evolution, operations, cost, organisation | Frames the problem, chooses what not to build, discusses migration, team ownership, risk and multi-year evolution |

The senior row contains the most common gap: **driving**. At mid-level, the interviewer leads you from phase to phase; at senior level, they expect you to say "the two hardest parts here are X and Y; I'll go deep on X first because...". If your mocks only ever go deep where the partner points you, you are practising the mid-level interview.

### What changes with the kind of company

Companies differ in the problems they care about, and interviewers draw on their own work. Some patterns that commonly hold:

- **Large consumer products** tend to emphasise scale: read-heavy paths, caching, sharding, fan-out, global latency.
- **Infrastructure and cloud companies** tend to push into lower layers: storage engines, replication protocols, consensus, failure detection.
- **Payments and fintech** emphasise correctness: idempotency, ledgers, exactly-once effects, reconciliation, audit. See [[d10-payments]].
- **Smaller companies and startups** often prefer pragmatic designs: a managed database, a monolith, fewer moving parts, and an honest view of what you would build first.
- **Some companies ask a product-flavoured variant** focused on API and data model for a product feature, and some ask an object-oriented design (LLD) variant instead of or in addition to distributed design. See [[d4-hld-vs-lld]].

Calibrating to a company does not mean guessing the question. It means choosing practice problems near their domain, reading their engineering blog for the vocabulary and constraints they care about, and preparing two or three examples from your own work that fit.

### Calibrating scope inside the interview

Calibration also happens live. The interviewer's prompt and answers to your clarifying questions tell you what they want:

- If they give you numbers ("100 million daily users"), they want estimation and scale.
- If they say "assume a small team, launching in three months", they want pragmatism, and a sharded multi-region design is a negative signal. See [[d9-no-premature-complexity]].
- If they keep pulling you into one component, that component is the interview; follow them.
- If they say "great, what else?" after a deep dive, they want breadth: failure handling, observability, security.

### An estimate of where your time should go

Suppose you have 40 hours and two target companies: a payments company at senior level, and a large consumer product at mid-level. A calibrated split might put about 15 hours on correctness-centred problems (payments, wallet, ticket booking), 15 on read-heavy scale problems (URL shortener, feed, chat), 5 on driving the interview (practising saying the hard parts unprompted), and 5 on stories from your own experience. Without calibration, most people would spend all 40 hours on whichever problems they find most interesting.

> [!MISTAKE] Over-engineering to look senior
> Adding Kafka, a service mesh and multi-region active-active to a problem that needs none of them does not signal seniority; it signals that you do not know when to stop. Senior candidates say what they would *not* build yet, and what signal would make them build it.

```quiz
Q: In a senior-level loop the prompt is "design a URL shortener for an internal tool used by 2,000 employees". What is the best calibrated response?
- [ ] Present a sharded, multi-region design with a CDN, because senior candidates must show scale
- [x] Confirm the scale, propose one service with one relational database and a small cache if needed, then explain what would change at public-internet scale and which signal would trigger each change
- [ ] Refuse to design until the interviewer gives a larger scale
- [ ] Spend the time on the base-62 encoding algorithm only
> At 2,000 users the right design is small, and proposing it shows judgement. Senior signal comes from also explaining the evolution path and its triggers, which shows you know the large design without imposing it where it does not belong. The first answer over-engineers; the third refuses the problem; the fourth goes deep on a detail that is not the hard part at this scale.
```

## Build, scale, measure, break and rebuild {#d9-build-break-measure}

**Build-break-measure** practice means implementing a small version of a system yourself, putting load on it, measuring what happens, deliberately breaking parts of it, and rebuilding it to survive. It turns statements you have read ("caching reduces database load", "latency rises sharply near full utilisation", "retries can make an outage worse") into numbers you have seen on your own machine. Those numbers make your interview answers concrete and your intuition trustworthy.

You do not need a cloud account. A laptop, a language you know, a local database and a load-testing tool are enough to learn most of the lessons that matter.

### A five-step project

The steps below use a URL shortener because it is small enough to build in an evening; any D10 problem works.

1. **Build the simplest version.** One HTTP service with two endpoints (create and redirect) and one relational database table. Make it correct first: unique codes, a 404 for unknown codes.
2. **Measure a baseline.** Run a load-testing tool (for example k6, wrk or autocannon) against the redirect endpoint at increasing request rates. Record throughput, p50 and p99 latency, and the database's CPU. Find the rate at which p99 starts to climb steeply - the **knee**.
3. **Scale one thing.** Add a cache in front of the database (an in-process map first, then a separate cache such as Redis). Measure again. How far did the knee move? What hit ratio did you get with a realistic skewed key distribution?
4. **Break it.** Inject one failure at a time: stop the cache, slow the database down by 200 ms, make 10% of database calls fail, restart the service under load. Watch what users would see. Did latency spike? Did errors cascade? Did the database fall over when the cache came back cold?
5. **Rebuild to survive.** Add the fix the failure called for - timeouts, a circuit breaker, request coalescing, a fallback, a retry budget - and repeat the failure. Write one paragraph per experiment: what you expected, what happened, what you changed.

The commands for step 2 depend on your tools; this sketch uses `autocannon`, which was not installed in the environment where this lesson was written, so it was not run here:

```bash
# Not run here: needs Node.js tooling installed and your service on port 8080.
# 30 seconds of load from 50 connections against one hot short code.
npx autocannon -c 50 -d 30 http://localhost:8080/x7Kp2Qa
```

### Measuring before you believe: the utilisation knee

Step 2 always shows the same shape, and it is worth understanding before you run it. The simulation below models one server that takes 10 ms on average per request (so it can complete about 100 requests per second), with requests arriving at random times. It raises the arrival rate and reports median and 99th-percentile latency.

```js title="load-knee.js"
// Measure before you believe: one server, random arrivals, random service times
// (mean 10 ms, so capacity is about 100 requests/s). Raise the load and watch
// the tail latency.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const exp = (rand, mean) => -mean * Math.log(1 - rand());

function simulate(arrivalsPerSec, n = 200_000) {
  const rand = mulberry32(1);
  const meanGap = 1000 / arrivalsPerSec, meanService = 10;   // milliseconds
  let clock = 0, serverFreeAt = 0;
  const latencies = new Float64Array(n);
  for (let i = 0; i < n; i++) {
    clock += exp(rand, meanGap);                 // next arrival
    const start = Math.max(clock, serverFreeAt); // wait if the server is busy
    serverFreeAt = start + exp(rand, meanService);
    latencies[i] = serverFreeAt - clock;         // queueing + service
  }
  latencies.sort();
  const pct = (p) => latencies[Math.floor(p * (n - 1))].toFixed(0).padStart(5);
  return `load ${String(arrivalsPerSec).padStart(3)}/s (${arrivalsPerSec}% busy)` +
    `  p50 ${pct(0.5)} ms  p99 ${pct(0.99)} ms`;
}

for (const load of [50, 70, 80, 90, 95, 98]) console.log(simulate(load));
```

```output
load  50/s (50% busy)  p50    14 ms  p99    91 ms
load  70/s (70% busy)  p50    23 ms  p99   152 ms
load  80/s (80% busy)  p50    34 ms  p99   226 ms
load  90/s (90% busy)  p50    68 ms  p99   536 ms
load  95/s (95% busy)  p50   129 ms  p99  1450 ms
load  98/s (98% busy)  p50   274 ms  p99  2433 ms
```

The server's own work never changes: 10 ms per request on average. Everything else is **waiting in the queue**. At half load, p99 is about 90 ms; going from 90% to 98% busy - a 9% increase in traffic - multiplies p99 by more than four. The numbers match queueing theory for this model (a single server with random arrivals and random service times, where the mean time in the system is 1 ÷ (capacity − load): 20 ms at 50 requests/s, 500 ms at 98 requests/s), which is a useful check that the simulation is right. This is why capacity plans target 60-70% utilisation, why "the servers are only 90% busy" is not reassuring, and why a small traffic spike can turn into an outage (see [[d4-queueing-saturation]] and [[d8-utilization-headroom]]). When you run step 2 for real, you will see the same knee, offset by your system's specifics.

### What each kind of break teaches

| Break | What usually happens first time | Fix you will add | Related lesson |
|---|---|---|---|
| Stop the cache | Database load jumps by 1 ÷ miss ratio; latency rises or the database saturates | Capacity for cache loss, or a fallback, or load shedding | [[d7-cache-failure]] |
| Slow a dependency by 200 ms | Request threads or connections pile up; the whole service slows, not just that path | Timeouts and bulkheads | [[d7-timeouts-deadlines]] |
| 10% of calls fail | Client retries multiply load on the failing component | Retry budget with backoff and jitter | [[d7-retry-strategies]] |
| Restart under load | Cold cache plus a burst of reconnects | Warm-up, request coalescing, gradual traffic ramp | [[d5-cache-stampede]] |
| Fill the disk or the queue | Writes fail in surprising places | Bounded queues, alerts on saturation | [[d7-bounded-queues]] |

Each experiment gives you an interview sentence that sounds like experience because it is: "when I took the cache away in my test, database CPU went from 15% to saturated within seconds, which is why I'd size the database for at least partial cache loss".

> [!NOTE] Simulations versus real runs
> A simulation like the one above shows the shape of a behaviour; a real run shows the constants (how many requests your database really handles, what your cache's real hit ratio is). Use both: the simulation to know what to look for, the measurement to know the numbers.

```quiz
Q: Your service averages 10 ms per request and handles 100 requests/s at full utilisation. Traffic grows from 90 to 98 requests/s. Using the simulation's result, what happens to p99 latency, and why?
- [ ] It grows by about 9%, in proportion to the traffic
- [ ] It stays the same, because each request still takes 10 ms of work
- [x] It grows several-fold (about 540 ms to about 2,400 ms), because time spent waiting in the queue grows sharply as utilisation approaches 100%
- [ ] It falls, because the server's caches are warmer
> Service time is unchanged; queueing delay is what explodes. In this model the mean time in system is 1 ÷ (capacity − load), so going from 10 spare requests per second to 2 spare multiplies it by five, and the tail follows. Linear thinking ("9% more traffic, 9% more latency") is exactly the intuition that measuring corrects.
```

## Putting it together: a weekly plan

The six practices fit into a repeating week. This plan assumes about 8 hours; scale it to your time.

| Day | Session (about 1 to 1.5 hours) | Practice used |
|---|---|---|
| Monday | Timed mock on an unseen problem, recorded; retrospective straight after | Mock, retrospective |
| Tuesday | Drill the top two gaps from the log: read, then redraw the relevant part from memory | Gap log |
| Wednesday | Redesign last week's problem with a different pivotal choice; write the comparison table | Multiple solutions |
| Thursday | Peer mock (swap roles: interviewing others teaches you what clarity sounds like) | Mock |
| Friday | Build-break-measure session on the current project | Build, measure, break |
| Weekend | Speed drills (four-minute diagrams, five-minute estimates); re-test gaps that are due; one calibration task for your target company | Whiteboard fluency, gap log, calibration |

In the final two weeks before interviews, shift the balance toward mocks with experienced interviewers and full-length, unseen prompts, and stop starting new topics.

## Common mistakes

- **Reading instead of attempting.** Reading a write-up before trying the problem replaces the attempt with recognition. Attempt first, read after, and log the difference.
- **Untimed practice.** A design produced in two relaxed hours says nothing about what you can produce in 45 minutes. Always use the clock in mocks.
- **Silent practice.** Designing in your head trains a different skill from designing aloud. Narrate even when alone.
- **Vague gaps and no re-testing.** "Weak on databases" cannot be drilled, and a gap fixed once and never re-tested often comes back. Write gaps as behaviours and schedule re-tests.
- **Practising strengths.** It feels productive to polish what you already do well. The gap log's lowest, flattest dimension is where the time should go.
- **One design per problem.** Without alternatives you cannot answer "why not X?". Redesign problems with different pivotal choices.
- **Ignoring calibration.** Practising planet-scale designs for a startup loop, or mid-level guided designs for a senior loop, prepares you for the wrong interview.
- **Trusting intuitions you have never measured.** Claims about caches, queues and retries become reliable when you have watched them happen in a system you built.

## Interview perspective

This lesson is about preparation, so the "interview" questions here are the ones interviewers use to judge whether your answers come from practice and experience:

**"Walk me through how you'd approach this problem."** Interviewers watch whether you follow a structure without being told: clarify, estimate, define the API and data, draw, then go deep. Practised candidates do this smoothly and say when they are moving between phases.

**"Why did you choose X over Y?"** This is where multiple-solutions practice shows. A strong answer names the alternative, compares on the dimensions that matter for this problem, and says when Y would win.

**"What would you do differently at ten times the scale?" / "...with a team of three?"** This tests calibration and your map of the design space. Strong answers change specific components for specific reasons rather than adding everything.

**"Have you seen this behaviour in practice?"** Senior interviewers often probe whether claims are lived or recited ("what hit ratio did you see?", "what happened when the cache restarted?"). Numbers from your own build-break experiments, stated with their context, are strong evidence.

**"We have ten minutes left. What would you cover next?"** This tests time management and prioritisation. Name the riskiest remaining part and why it matters.

Common mistakes that cost candidates, all fixable with the practices above: running out of time before the deep dives; waiting to be led rather than driving; drawing an illegible diagram; answering "why" questions by restating the choice; and over-engineering beyond the stated scale.

## Practice

### Easy: run and score one solo mock

Pick an unseen problem from the D10 list (for example [[d10-pastebin]]). Run a 45-minute solo mock: talk aloud, draw in the tool your target companies use, record screen and audio. Then: (1) fill in the phase start times and compute your drift, (2) score the eight-dimension rubric from the recording, (3) write at least three specific gaps.

> [!HINT] Approach and a worked example
> Use `mock-timer.js` with your own minute marks. A typical first result: requirements and estimation each run 3-4 minutes over, deep dives get under ten minutes, and the wrap-up disappears. Typical gaps worth writing: "spent 4 minutes listing features; need a five-question opener (users, core actions, scale, read/write ratio, latency or consistency need)", "did not state where pastes over 1 MB are stored", "said 'we cache it' without TTL or invalidation". Each gap gets a date, a fix (read [[d10-paste-object-storage]], redraw the read path) and a first re-test date one day later.

### Medium: three designs, one table

Take [[d10-url-shortener]] (or a problem you have already attempted once). Identify its pivotal decisions and produce three complete designs that make different choices. Write a comparison table on latency, consistency, cost, complexity and failure behaviour, with a "choose this when" row. Then answer two follow-ups for each design: "the analytics must be exact" and "users are on every continent".

> [!HINT] Approach and solution sketch
> Pivotal decisions: code generation (random, counter ranges, hash), redirect location (origin with cache, or edge), click counting (async or in-path). The table in the "Compare multiple solutions" section is one valid answer. For "exact analytics": the edge design must make every redirect reach a logging point, so either log at the edge and ship logs reliably, or stop caching redirects at the edge; the async design must make the click pipeline at-least-once with deduplication by event id; the synchronous design already counts exactly but pays a write per click. For "every continent": the edge design is already good; the cache-aside design needs regional read replicas and caches, with link creation either routed to one primary region (simple; slower creates far away) or partitioned by code range so each region can create locally.

### Hard: a build-break-measure report

Build a minimal URL shortener (one service, one database table). Load-test the redirect endpoint and find the knee. Add a cache and re-measure with a skewed key distribution (a few hot codes, many cold ones). Then run three failures - cache stopped, database slowed by 200 ms, 10% of database calls failing - and for each record what users would see, the fix you added, and the result after the fix. Finish with a one-page report and three interview sentences that use your measured numbers.

> [!HINT] Approach and what to expect
> Use a fixed pool of, say, 100,000 codes and choose request keys with a Zipf-like skew so the cache sees realistic traffic (the redirect-cache simulation in [[d10-url-read-heavy-cache]] shows how). Expected shape of results: the cache moves the knee by roughly 1 ÷ miss ratio for redirect traffic; stopping it pushes the full load back onto the database, often past its knee, so latency explodes rather than doubling; a 200 ms slowdown without timeouts fills the connection pool and slows unrelated endpoints; 10% failures with naive three-attempt retries raises database load by about 11% (1 + 0.1 + 0.01), which is small here but compounds across layers that each retry. Fixes: a timeout below the user's patience, a connection-pool limit per dependency, a retry budget, request coalescing on cache misses. A good report sentence: "with the cache, the database saw 9% of redirect traffic; without it, p99 went from 8 ms to over 2 s within a minute".

## Quick revision {#quick-revision}

- Deliberate practice = the real task, at the edge of your ability, with specific feedback, targeting measured weaknesses, repeated.
- Attempt first, read after. Reading before attempting trains recognition, not generation.
- Whiteboard fluency: shape shortcuts, duplication, bound arrows, a fixed stencil set, one-way flow, labelled arrows, space left for insertions, a notes column. Practise in the interview's actual tool; target a familiar high-level design in 3-4 minutes while narrating. Have a text fallback.
- Mocks: unseen prompt, unpaused 45-minute clock, talk throughout, interviewer interrupts and changes a requirement, stop on time, review immediately. Solo recorded, peer, then experienced interviewers.
- Record phase start times; overruns in early phases compound and starve the deep dives.
- Rubric: requirements, estimation, API/data, high-level design, deep dives, trade-offs, communication, time; score content and process separately; score from the recording.
- Gap log: each gap is a specific behaviour, with problem, date, fix and re-test date. Re-test at 1, 3, 7, 14, 30 days; failing resets the interval.
- Drill the lowest, flattest rubric dimension, not the most comfortable one.
- Multiple solutions: find the pivotal decisions, design the problem two or three ways, compare on latency, consistency, cost, complexity, failure behaviour, and say when each wins.
- Calibration: senior = drive the interview, find hard parts unprompted, two mechanism-level deep dives, failure handling, quantified trade-offs. Staff = lifecycle, evolution, cost, ownership. Match domain emphasis to the company; ask the recruiter about format.
- Build, measure, break, rebuild: knee of the latency curve near full utilisation; cache loss multiplies database load by 1 ÷ miss ratio; slow dependencies fill pools; retries amplify; cold restarts stampede.

## Key takeaways {#key-takeaways}

- Knowing good designs when you see them is not the same as producing one under a clock; only timed, spoken attempts build the second skill.
- Feedback is useful only when it names specific behaviours, and a gap is fixed only when you stop making the mistake unprompted, days later, on a different problem.
- Spend practice time where the gap log says you are weakest, even though it is the least comfortable place to spend it.
- Trade-off judgement comes from having built more than one design for the same problem and compared them on the same dimensions.
- Calibrate to the level and company: seniority shows as driving the interview and knowing what not to build, not as adding more components.
- Building, loading and breaking a small system turns textbook claims into measured numbers, and measured numbers make interview answers credible.
