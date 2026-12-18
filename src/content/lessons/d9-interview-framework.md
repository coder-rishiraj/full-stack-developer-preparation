---
summary: A system design interview is a 45–60 minute conversation in which you design a large system out loud with an interviewer. This lesson gives you a repeatable framework for that conversation — how to budget the clock, why clarifying comes before boxes, how to grow a design from a simple working version, how to lead while collaborating, and how to keep a visible log of assumptions and decisions — and shows the whole framework on a worked problem.
difficulty: intermediate
minutes: 100
objectives:
  - Plan a 45- or 60-minute design interview as timed phases, and recover when a phase overruns
  - Explain why requirements and scale must be clarified before any component is drawn, and choose which questions to ask first
  - Design top-down, from a simple end-to-end version to a refined one, using numbers to choose what to refine next
  - Drive the conversation while keeping the interviewer involved, including how to use hints and handle disagreement
  - Maintain a written log of assumptions and decisions and use it to adapt when the interviewer changes a constraint
---

## Introduction

A system design interview gives you a one-line prompt — "design a comments system for a news site", "design a ride-hailing service" — a shared whiteboard, and somewhere between 45 and 60 minutes. There is no single correct answer and no test suite. What the interviewer is scoring is the *process*: whether you can take a vague goal, turn it into a precise problem, produce a design that would work, and reason about where it breaks and what it costs. Those are the same skills a senior engineer uses when writing a design document at work, compressed into one conversation.

Most candidates who struggle do not lack knowledge. They know what a cache and a queue are. They struggle because the hour has no shape: they start drawing boxes in minute two, discover in minute thirty that they misunderstood the scale, spend fifteen minutes on a detail the interviewer did not care about, and run out of time before discussing failures. A **framework** fixes that. It is a fixed sequence of phases, each with a purpose, a rough time budget and a visible output on the board, so that you always know what you should be doing next and the interviewer can see you making progress.

This lesson teaches that framework. It covers five habits, each a section you can study on its own:

- a **time budget** for each phase, for 45- and 60-minute formats;
- **clarifying before drawing** — turning the prompt into requirements and scale before any design;
- **top-down design with iterative refinement** — a simple end-to-end version first, then targeted improvements;
- **driving the interview collaboratively** — leading the conversation without ignoring the person across the table;
- a running **log of assumptions and decisions** that keeps the design consistent and makes changes cheap.

The later lessons in this module go deeper into each phase: [[d9-requirements]] for requirements, [[d9-capacity]] for estimation, APIs and data models, [[d9-hla]] for the high-level architecture, and [[d9-deep-dives]], [[d9-tradeoffs]] and [[d9-failure-handling]] for the second half of the hour.

## Before you start

- **What system design is** — the idea that you are choosing components and trade-offs to meet requirements, not writing code. See [[d4-what-is-system-design]] and [[d4-hld-vs-lld]].
- **Functional and non-functional requirements** — what a system does versus how well it must do it. [[d4-functional-requirements]] and [[d4-non-functional-requirements]] introduce them; [[d9-requirements]] applies them under interview time pressure.
- **Back-of-the-envelope estimation** — DAU to QPS, storage per year, peak factors. [[d8-estimation-method]] and [[d8-qps]] teach the arithmetic used in the worked example.
- **The building blocks** — load balancers ([[d4-load-balancing]]), caches ([[d5-caching]]), read replicas ([[d5-read-replicas]]), queues ([[d5-queues]]). You need to know what each is for, not its internals.

## The intuition: an architect's first meeting with a client

A family asks an architect to "design us a house". A poor architect goes home and comes back with detailed drawings of a five-bedroom villa with a pool. The family has two people, a budget for a cottage, and a steep plot that cannot take a pool. Weeks are wasted.

A good architect runs the first meeting in a fixed order. First they ask questions: how many people, what budget, what plot, which rooms matter most, what must be ready first. They write the answers down where the client can see them. Then they sketch a rough floor plan — every room present, nothing detailed — and walk the client through a day in the house: wake up, kitchen, leave for work. Only when that sketch makes sense do they zoom in on the parts the client cares most about, such as the kitchen layout or how the house copes with the slope. Throughout, they keep a list of decisions ("open-plan kitchen, because the client cooks for guests") so that when the client later says "actually, we may need a home office", the architect can see at once which decisions that change affects.

A design interview is that first meeting. The prompt is "design us a house"; the interviewer plays the client and also the reviewer. The order — questions, rough complete sketch, walkthrough, focused depth, a visible decision list — is the framework. The analogy stops in one place: the interviewer is not only a client with needs but also an evaluator, so they will sometimes withhold information or push back on purpose to see how you reason. Treat that as part of the conversation, not as a sign you are failing.

## The framework at a glance

Every phase produces something visible on the board, and each one feeds the next.

```mermaid title="The phases of a design interview and what each leaves on the board"
flowchart LR
  A["Clarify: requirements, scale, out of scope"] --> B["Estimate: only numbers that change the design"]
  B --> C["API and data model"]
  C --> D["High-level design: one end-to-end version"]
  D --> E["Deep dives: 2-3 hardest parts"]
  E --> F["Failures, trade-offs, wrap-up"]
  D -.->|"numbers or new constraint"| B
  E -.->|"refine"| D
```

Notice the two dashed arrows. The phases are ordered, but the process is not a waterfall: a deep dive often sends you back to change the high-level design, and a new constraint from the interviewer can send you back to the estimate. The framework gives the conversation a spine; it does not forbid going back.

| Phase | Purpose | What is on the board when it ends |
|---|---|---|
| Clarify | Turn the prompt into a precise problem | Functional bullets, non-functional targets, out-of-scope list, scale numbers |
| Estimate | Find which numbers force design choices | Peak read and write rates, storage growth, one or two conclusions |
| API and data model | Fix the contract and the core entities | 4–8 endpoints, 3–5 tables or collections with keys |
| High-level design | Show one complete design that works | A diagram covering every functional requirement, with a request walked through it |
| Deep dives | Prove depth where the problem is hard | Refined parts of the diagram, alternatives compared |
| Failures and wrap-up | Show you think about operating it | Failure modes and mitigations, trade-offs summarised, what you would do next |

## Time budget by interview phase {#d9-time-budget}

A **time budget** is a plan, made before the interview, for how many minutes each phase of the framework gets. It exists because the most common way to fail a design interview is not a wrong answer but an unfinished one: forty minutes spent on requirements and a database schema, and no time left for the scaling and failure discussion that the interviewer most wanted to hear. A budget turns "I hope I get through it" into checkpoints you can look at the clock against.

### Where the minutes actually go

A "45-minute interview" is not 45 minutes of design. A few minutes go to introductions at the start, and most interviewers keep about five minutes at the end for your questions. What remains — usually 35–40 minutes — is the design time you are budgeting. Sixty-minute formats give roughly 50.

The split below is a sensible default. The weights matter more than the exact minutes: about a sixth of the design time to clarify, a short estimate, a sixth to API and data model, a quarter to the high-level design, a quarter or a bit more to deep dives, and a tenth to failures and wrap-up. The script computes the schedule for both formats.

```js title="time-budget.js"
// Split an interview into phases by weight, after fixed intro and questions time.
// Rounding the cumulative share (not each phase) keeps the total exact.
const phases = [
  ['Clarify requirements', 0.15],
  ['Estimate (only what matters)', 0.08],
  ['API and data model', 0.15],
  ['High-level design', 0.25],
  ['Deep dives', 0.27],
  ['Failures, trade-offs, wrap-up', 0.10],
];

function plan(totalMinutes, introMinutes, questionsMinutes) {
  const design = totalMinutes - introMinutes - questionsMinutes;
  console.log(`${totalMinutes}-minute interview: ${design} minutes of design`);
  let share = 0;
  let start = introMinutes;
  for (const [name, weight] of phases) {
    share += weight;
    const end = introMinutes + Math.round(design * share);
    const range = `${String(start).padStart(2)}-${String(end).padStart(2)}`;
    console.log(`  ${range}  ${name} (${end - start})`);
    start = end;
  }
  const left = totalMinutes - start;
  console.log(`  ${String(start).padStart(2)}-${totalMinutes}  Your questions (${left})`);
}

plan(45, 3, 5);
plan(60, 5, 5);
```

```output
45-minute interview: 37 minutes of design
   3- 9  Clarify requirements (6)
   9-12  Estimate (only what matters) (3)
  12-17  API and data model (5)
  17-26  High-level design (9)
  26-36  Deep dives (10)
  36-40  Failures, trade-offs, wrap-up (4)
  40-45  Your questions (5)
60-minute interview: 50 minutes of design
   5-13  Clarify requirements (8)
  13-17  Estimate (only what matters) (4)
  17-24  API and data model (7)
  24-37  High-level design (13)
  37-50  Deep dives (13)
  50-55  Failures, trade-offs, wrap-up (5)
  55-60  Your questions (5)
```

The script rounds the *running total* of shares rather than each phase on its own. Rounding each phase separately would let small errors add up, so the phases could sum to 38 minutes and eat into question time; rounding the cumulative share guarantees the last phase ends exactly at the planned minute. That is the same reason a real plan should be written as clock times ("high-level design starts by minute 17") rather than durations: you check yourself against the clock, not against a stopwatch you forgot to start.

### Checkpoints, not a stopwatch

Nobody times phases to the minute in a real interview. What you carry in your head are three or four **checkpoints** — moments by which something must be on the board:

| By about (45 min) | By about (60 min) | Checkpoint |
|---|---|---|
| Minute 10 | Minute 15 | Requirements, out-of-scope and scale written down and confirmed |
| Minute 17 | Minute 25 | Endpoints and core entities listed |
| Minute 26 | Minute 37 | A complete diagram that handles every core use case, walked through once |
| Minute 36 | Minute 50 | At least two deep dives done |

The third checkpoint is the most important one. If a complete end-to-end design exists by the half-way point, the interview has a floor: whatever happens afterwards, you have produced a design that works. Candidates who reach minute 35 with a beautifully detailed database and no request path have nothing to fall back on.

### Adjusting the budget to the problem and the level

The default split moves with the prompt and with the role:

- **Data-heavy problems** (a key-value store, a metrics system) deserve more time on the data model and storage deep dive; the API is often two or three calls.
- **Product-heavy problems** (a ride-hailing app, a food delivery service) have many actors and flows, so clarifying takes longer and you must cut scope harder.
- **Junior and mid-level** interviews expect a sound high-level design and some depth; the interviewer will usually steer the deep dives.
- **Senior and staff** interviews expect you to choose the deep dives yourself, to cover failure handling and operations without being asked, and to spend less time on boilerplate (you can say "standard REST endpoints, I'll list the two that matter").

Some interviewers tell you up front what they want to focus on ("I'm most interested in how you'd handle the real-time part"). That overrides the default: shrink the other phases and give them the time.

### Recovering when a phase overruns

Overruns happen. The rule is to **cut depth, never completeness**. If clarifying took twelve minutes instead of six, do not skip the high-level design to catch up; compress the estimate to one or two numbers ("peak reads are about 40,000 a second, so reads dominate and need a cache — I'll come back to storage if it matters") and list endpoints in one breath. If the high-level design runs long, pick one deep dive instead of three and say so: "We have about twelve minutes; I'd like to spend them on the write path because that's where this design is weakest. Does that match what you want to see?"

Saying the time out loud is not a weakness. It shows the interviewer that you are managing the session, which is part of what senior engineers do in design reviews.

> [!TIP] Write the checkpoints in the corner of the board
> Before you start, write "10 / 17 / 26 / 36" (or "15 / 25 / 37 / 50") small in a corner. A glance at it every few minutes is enough to notice drift while it is still cheap to correct.

```quiz
Q: It is minute 24 of a 45-minute interview. You have requirements, estimates, an API and a detailed schema, but no architecture diagram yet. What should you do next?
- [ ] Finish refining the schema's indexes first, since the data model drives everything else
- [x] Draw a simple end-to-end design that covers every core use case now, and save index details for a deep dive
- [ ] Skip the high-level design and go straight to a deep dive on the hardest part to save time
- [ ] Ask the interviewer for ten more minutes
> The most important checkpoint is a complete, working design by about the half-way point; it is the floor that every later discussion builds on. Index tuning is depth, and depth is what you cut when time is short. Jumping straight to a deep dive leaves the interviewer with no picture of how the pieces fit, and the length of the interview is not yours to extend.
```

## Clarify before drawing boxes {#d9-clarify-before-boxes}

**Clarifying before drawing boxes** means spending the first several minutes turning the one-line prompt into a written, agreed problem — who uses the system, what they do, how many of them there are, how fast and how reliable it must be, and what is deliberately left out — before placing a single component on the board. A prompt like "design a comments system" could describe a hobby blog with ten comments a day or a global news site with millions; a design that fits one is wrong for the other. Clarifying is how you find out which one you are designing.

### Why boxes first goes wrong

Drawing early feels productive. It is not, for three reasons.

First, **every component is an answer to a requirement you have not heard yet**. A cache answers "reads are heavy and may be slightly stale". A queue answers "this work can happen later". Sharding answers "one machine cannot hold or write this much". Draw them before you know the requirements and you are answering questions nobody asked, and the interviewer cannot tell whether you would have chosen them for the right reasons.

Second, **the design anchors you**. Once a diagram exists, people defend it. If the interviewer then says "comments must appear instantly for the author", a candidate who already drew an aggressive cache tends to bolt on a workaround rather than reconsider.

Third, **the interviewer is scoring the questions**. Ambiguity in the prompt is usually deliberate. Asking good questions is one of the clearest signals of experience, because in real work most expensive mistakes come from building the wrong thing well.

### What to ask, in order

Clarifying works best as a short sequence of question groups, each written on the board as soon as it is answered. The order matters because each group narrows the next.

1. **Users and core actions (functional scope).** Who are the actors, and what are the three to five things they must be able to do? "Readers see comments under an article; signed-in readers post comments and replies; authors and moderators can hide comments." Then the opposite list: what is out of scope ("no rich media in comments, no notifications by email, no ranking by votes in this version"). [[d9-functional]] covers how to write these.
2. **Scale.** Daily active users, how often each does each action, data sizes, growth. "About 20 million daily readers, roughly 20 articles each; a small fraction comment." If the interviewer will not give numbers, propose them and ask for a nod.
3. **Quality targets (non-functional).** Latency for the main read, availability, how fresh data must be, durability, and anything regulatory. "Comments should load in under 200 ms at p99; a comment may take a few seconds to appear for other readers but should show immediately for its author; losing a posted comment is not acceptable." [[d9-non-functional]] and [[d9-consistency-latency-needs]] go deeper.
4. **Constraints and context.** Clients (web, mobile, third-party embed), regions, existing systems you must use, team size. These are the questions that most often change the shape of a design, and the ones candidates most often forget.

Two to four questions per group is plenty. After the last group, read the list back: "So we're building X for Y users with these targets, and we're leaving out Z. Shall I go with that?" That one sentence turns your notes into an agreement, and it is the cue to move on.

### Proposing defaults instead of interrogating

Some interviewers answer every question. Others say "you decide". Neither is a trap. When the answer is "you decide", **propose a sensible default, state why, and continue**: "I'll assume a single country for now, so one region with several zones; if we need global, that changes the data replication story and I'll revisit it." The interviewer learns more from a reasoned assumption than from a question, and you keep moving.

Proposing defaults also guards against the opposite failure — the candidate who asks twenty questions in a row. That feels like an interrogation, uses up the clarifying budget, and still leaves no decisions on the board. A useful test for each question: *would a different answer change what I draw?* "Do comments support emoji?" does not change the architecture. "Do comments need to be ranked by votes?" does, because ranking turns a simple ordered list into something that needs a scoring pipeline.

### A short example

Here is clarifying for the comments prompt, compressed to the essentials. The candidate's notes are what ends up on the board.

| Candidate asks | Interviewer says | Written on the board |
|---|---|---|
| Who comments — anyone, or signed-in users? | Signed-in only; anyone can read | Actors: reader, commenter (signed in), moderator |
| Replies, threads, votes? | One level of replies; no votes for now | F: post comment, reply (1 level), list by newest; OUT: votes, ranking |
| How big is the site? | Large national news site | Assume 20M DAU, ~20 article views each (confirm) |
| How fresh must comments be? | Others can see it a few seconds late | NFR: author sees own comment at once; others within ~5 s |
| Moderation? | Moderators hide comments; automated spam filtering exists already | F: hide comment; CONSTRAINT: reuse existing spam service |
| Latency and availability? | Your call | NFR (proposed): list p99 < 200 ms; 99.9% for reads, posting can degrade |

Notice that the candidate never asked about technology. "Should I use Cassandra?" is not a clarifying question; it is a design decision dressed as one, and it belongs later.

### When the prompt is already precise

Some interviews come with a written problem statement listing requirements and numbers. Clarifying then shrinks to confirming and filling gaps: read the requirements back, ask about one or two things the statement leaves open (freshness and failure behaviour are often missing), and move on within two or three minutes. Spending ten minutes re-asking what is already written down is its own mistake.

> [!MISTAKE] Asking about implementation during clarifying
> "Can I use Kafka?" or "Is it okay if the database is DynamoDB?" are not requirements. They spend clarifying time on choices you have not yet earned with numbers, and they invite the reply "what do you think?" Ask what the system must do and how well; the technology follows from the answers.

```quiz
Q: The prompt is "design a photo-sharing app". Which question is the best one to ask in the first two minutes?
- [ ] Should images be stored in S3 or in the database?
- [ ] What image formats should we support?
- [x] Is there a follower graph with a home feed, or only per-user galleries?
- [ ] Should the backend be written in Java or Go?
> Whether there is a follower-based feed changes the design fundamentally: a feed means fan-out, ranking and a timeline store, while per-user galleries are a simple list per user. Storage choice and language are design decisions, not requirements, and image formats rarely change the architecture.
```

## Top-down design and iterative refinement {#d9-top-down-iteration}

**Top-down design** means building the design from the outside in: first a simple version that handles every core use case end to end, at a coarse level of detail, and only then refining the parts that the numbers or the requirements say are weak. **Iterative refinement** is the loop that follows: find the component that fails first under the stated load or constraint, change the design to fix it, check again. It is the opposite of starting with one component — say, the database schema — and perfecting it before anything else exists.

### Why start simple and complete

A simple, complete design does three jobs. It **proves you understood the problem**: if every functional requirement has a path through the diagram, the interviewer can see that nothing was missed. It **gives the conversation a map**: once the whole system is on the board, "let's look at the write path" or "what happens to the cache when an article goes viral" has an obvious place to point to. And it **protects against running out of time**, because a working design exists from the half-way point onwards.

Simple does not mean naive. A good first version uses ordinary, well-understood components — clients, a load balancer, stateless application servers, one database, object storage if there are files — and nothing whose need has not been shown. Candidates often reach for sharding, queues, multiple caches and a service mesh in the first diagram. Each of those adds failure modes and cost; adding them before the numbers demand them is called **premature complexity** ([[d9-no-premature-complexity]]) and interviewers notice it.

### Walk a request through it

Once the first version is drawn, **trace one request for each core use case** from the client to storage and back, out loud. "A reader opens an article. The browser calls `GET /articles/123/comments?limit=20`. The load balancer sends it to any app server; the app server queries the comments table by article id, newest first, and returns twenty." Then the write: "a signed-in reader posts; the app server checks the session, calls the existing spam service, inserts the row, returns 201".

Walking requests does two things that looking at a diagram does not. It exposes gaps — "wait, where does the reply count come from?" — and it shows the interviewer you understand how the pieces interact, not only what they are called. Do it for the high-level design and again for each refinement.

```mermaid title="Version 0: the simplest design that handles every core use case"
flowchart LR
  R["Reader / commenter"] --> LB["Load balancer"]
  LB --> APP["App servers (stateless)"]
  APP --> DB[("Comments DB")]
  APP --> SPAM["Existing spam service"]
```

What to notice: every functional requirement already has a path — list, post, reply and hide all go app server to database — and nothing is there that the requirements have not asked for. This is the version you refine.

### Refine where the numbers point

With version 0 on the board, the question becomes *which part breaks first?* That is what the estimate is for. In the comments example the clarified scale gives roughly 40,000 comment reads per second at peak (20 million readers × 20 article views × about 3 comment requests per view, divided by 86,400, times a peak factor of 3) and about 400 comment writes per second (0.6 comments per reader per day, same peak factor). [[d8-qps]] shows this arithmetic step by step.

The simulation below runs the refinement loop on those numbers. Each component has an assumed per-node capacity; each round it finds the most overloaded component, applies the fix that component needs, and recomputes. It stops when everything is under a 60% utilisation target (headroom for failures and spikes, as [[d8-utilization-headroom]] explains).

```js title="refine-loop.js"
// Iterative refinement: find the busiest component, apply the fix it needs, repeat.
// Loads are peak requests/s; per-node capacities are assumptions for this exercise.
const peak = { reads: 40000, writes: 400 };
const design = { appServers: 2, cache: false, hitRatio: 0.95, replicas: 0, queue: false };

function utilisation(d) {
  const dbReads = d.cache ? peak.reads * (1 - d.hitRatio) : peak.reads;
  const readNodes = 1 + d.replicas;
  // Without a queue, each comment also writes a counter row and a notification row.
  // With a queue, workers batch counter updates and notifications live elsewhere.
  const dbWrites = peak.writes * (d.queue ? 1 : 3);
  return {
    'app servers': (peak.reads + peak.writes) / (d.appServers * 5000),
    'database': (dbReads / readNodes) / 8000 + dbWrites / 2000,
    'cache': d.cache ? peak.reads / 100000 : 0,
  };
}

const fixes = {
  'app servers': (d) => {
    d.appServers = Math.ceil((peak.reads + peak.writes) / (5000 * 0.6));
    return `scale app tier to ${d.appServers} stateless servers`;
  },
  'database': (d) => {
    if (!d.cache) { d.cache = true; return 'add a read-through cache'; }
    if (!d.queue) { d.queue = true; return 'queue notifications, batch counter updates'; }
    d.replicas += 1;
    return `add read replica #${d.replicas}`;
  },
};

for (let round = 0; round < 6; round++) {
  const u = utilisation(design);
  const parts = Object.entries(u).map(([k, v]) => `${k} ${(v * 100).toFixed(0)}%`);
  const [worst, value] = Object.entries(u).sort((a, b) => b[1] - a[1])[0];
  console.log(`v${round}: ${parts.join(', ')}`);
  if (value <= 0.6) {
    console.log('stop: every component is at or under the 60% target');
    break;
  }
  console.log(`   bottleneck = ${worst} -> ${fixes[worst](design)}`);
}
```

```output
v0: app servers 404%, database 560%, cache 0%
   bottleneck = database -> add a read-through cache
v1: app servers 404%, database 85%, cache 40%
   bottleneck = app servers -> scale app tier to 14 stateless servers
v2: app servers 58%, database 85%, cache 40%
   bottleneck = database -> queue notifications, batch counter updates
v3: app servers 58%, database 45%, cache 40%
stop: every component is at or under the 60% target
```

Walk through what happened. In version 0 the database is at 560%: 40,000 reads a second against an assumed 8,000-per-second capacity is five times too much, and the 1,200 writes a second (each comment also writing a counter row and a notification row) add another 60% of a 2,000-write budget. The read load is the bigger problem, so the first fix is a cache with an assumed 95% hit ratio, which leaves only 2,000 reads a second reaching the database. Then the app tier is the worst, and because the servers are stateless, adding them is easy: 40,400 requests ÷ (5,000 × 0.6) rounds up to 14. Finally the database is still at 85%, now mostly from writes, so the fix moves secondary writes off the request path. Three targeted changes, each justified by a number, and the loop stops. The loop never added read replicas or sharding, because the numbers never asked for them.

The capacities here are made up for the exercise; in an interview you would state similar round figures as assumptions. What carries over is the *method*: name the bottleneck, apply the cheapest fix that removes it, re-check, and stop when the targets are met.

### Refinement is not only about load

Numbers are one trigger for refinement; requirements are the other. In the comments example, "the author must see their own comment immediately" conflicts with a cache that may serve a five-second-old page. A refinement might read the author's own recent comments from the primary database (or from a short-lived per-user cache) and merge them into the cached page. That is a refinement driven by a consistency requirement, not by load, and the same loop applies: identify where the design fails a requirement, change the smallest thing that fixes it, re-walk the request.

```mermaid title="Version 3: after three refinements, each traced to a number or a requirement"
flowchart LR
  R["Reader / commenter"] --> LB["Load balancer"]
  LB --> APP["14 app servers"]
  APP -->|"95% of reads"| C[("Cache: comment pages")]
  APP -->|"misses, writes"| DB[("Comments DB primary")]
  APP --> SPAM["Spam service"]
  APP -->|"comment posted"| Q[["Queue"]]
  Q --> W["Workers: counters, notifications"]
  W --> DB
```

What to notice: every box added since version 0 has a reason on the board — the cache from the read rate, the extra servers from the request rate, the queue from the write load — and the core path from version 0 is still visible inside it.

### Depth versus breadth

Top-down design is **breadth first, then depth**. The common failure is the reverse: depth first. A candidate draws the load balancer and then spends ten minutes on load-balancing algorithms. The interviewer cannot yet tell whether the overall design works. Go deep only on parts that are on the critical path, that the numbers flagged, or that the interviewer asked about. [[d9-deep-dives]] covers how to choose and run deep dives.

```quiz
Q: Your first high-level design for a URL shortener has a load balancer, stateless app servers and one database. Estimates show 100,000 redirects per second at peak and 1,000 new links per second. What is the best first refinement?
- [ ] Shard the database by short code, because sharding is needed at large scale
- [x] Put a cache in front of the database for code-to-URL lookups, since reads are about 100 times writes and rarely change
- [ ] Add a message queue between the app servers and the database to absorb writes
- [ ] Replace the database with a graph database
> The numbers point at reads: 100,000 lookups a second of mostly immutable data is exactly what a cache absorbs, and a high hit ratio removes most of that load from the database. Sharding addresses write volume or data size, neither of which the estimate flags yet. A write queue solves a problem the 1,000 writes per second do not have, and the data has no graph shape.
```

## Drive the interview collaboratively {#d9-drive-collaboration}

**Driving the interview collaboratively** means taking responsibility for the direction and pace of the conversation — deciding what comes next, saying why, keeping to the time budget — while treating the interviewer as a colleague whose input you seek and use. It is the balance between two failure modes: the **passenger**, who waits to be told what to do next, and the **monologue**, who talks for forty minutes without checking whether the interviewer is following or agrees.

### Why driving matters

In most design interview rubrics, communication and leadership of the discussion are scored alongside technical depth, and their weight grows with seniority. The reason is practical. A senior engineer in a real design review is expected to lead: frame the problem, propose a direction, bring others along, and notice when the room disagrees. An interview tests the same thing in miniature. A candidate who produces a good design only because the interviewer kept prompting "and what about the database?" has shown less than one who produced the same design unprompted.

Collaboration matters for an equally practical reason: the interviewer knows what they want to evaluate. If they hint that they care about real-time delivery and you spend fifteen minutes on storage, you can produce excellent work that scores poorly.

### Signposting

The simplest driving tool is **signposting**: saying what you are about to do and why, before doing it. "I've got the requirements. Next I'll do a quick estimate, just enough to know whether reads or writes dominate." "That's the high-level design. I see three areas worth going deeper: the hot-article problem, how the author sees their own comment, and moderation. I'd start with hot articles because it's the one most likely to take the site down. Sound good?"

Signposting keeps the interviewer oriented, makes the time budget visible, and creates natural points for them to redirect you. Most of the "drive" in driving is these one-sentence transitions.

### Checking in without asking permission for everything

There is a difference between checking in and handing over control. "Does that make sense?" after every sentence is tiring and suggests uncertainty. "I'd like to go with a relational database here because comments are a simple list per article and we need the reply relationship; I'll revisit if write volume becomes a problem" is a decision with reasons, stated with an open door. Good check-in points are phase transitions, assumptions the interviewer might know better than you, and the choice of deep dives.

### Using hints

Interviewers give hints, often phrased as questions: "What happens if one article gets a million readers in a minute?" or "Are you sure the database can take that?" A hint is information about what they want to see, not a sign of failure. The right response is to engage with it directly: acknowledge it, reason about it out loud, and fold the result into the design. "Good point — that article's comment page becomes a hot key. One cache node would take all of it. Let me look at that." Arguing that the hint is irrelevant, or ignoring it and continuing your plan, both cost more than the hint itself.

### Thinking out loud, and silence

The interviewer can only score reasoning they hear. Narrate your thinking as you work — including uncertainty: "I'm deciding between pushing new comments to open pages and having pages poll. Polling every few seconds is simpler and our freshness target is five seconds, so I'll start with polling." Short silences to think are fine and normal; say so ("give me a moment to think about the failure case"). Long silences with no narration leave the interviewer guessing whether you are stuck.

### Disagreement

Sometimes the interviewer proposes something you think is wrong, or pushes back on a choice you believe in. Treat it as a design review, not a contest. Restate their point to show you understood it, give your reasoning with the trade-off made explicit, and look for the condition under which they are right. "If we pushed every comment to every open page, we'd get sub-second freshness, but a hot article with 200,000 open pages turns each new comment into 200,000 messages. Given the five-second target, I'd rather poll. If the requirement were real-time chat, I'd switch." Changing your mind when given a good argument is a strength, and interviewers often push specifically to see whether you can defend a sound choice or update an unsound one. [[d9-defend-adapt]] covers this in depth.

### What changes with seniority

| Level | Who drives | What the interviewer expects to see |
|---|---|---|
| Entry / junior | Shared; interviewer often steers | A working design, sensible components, responds well to hints |
| Mid-level | Mostly the candidate | Complete design, estimates, one or two deep dives with trade-offs |
| Senior | The candidate | Chooses deep dives, raises failure and operations unprompted, quantifies trade-offs |
| Staff and above | The candidate, at a higher altitude | Frames the problem, scopes hard, discusses evolution, cost and organisational impact |

These are typical expectations, not a published standard; companies differ ([[d9-company-calibration]]).

> [!INTERVIEW] Phrases that drive without dominating
> "Let me make sure I've got the scope right before drawing anything." "I'll start with the simplest version that works end to end, then refine." "I see three things worth going deeper on; I'd pick X because… does that match your priorities?" "I'm making an assumption here — tell me if you'd rather I use a different number."

```quiz
Q: Mid-way through your design the interviewer asks, "What would happen if the cache cluster restarted?" You had planned to discuss the API next. What is the strongest response?
- [ ] Say you will come back to failures at the end, and continue with the API as planned
- [x] Treat it as a signal of what they care about: walk through the cold-cache effect on the database now, propose a mitigation, then return to the plan
- [ ] Answer that caches are reliable and restarts are rare
- [ ] Ask the interviewer how they would handle it
> A question like this is a hint about what the interviewer wants to evaluate. Engaging with it immediately — the database suddenly sees every read, so you need warming, request coalescing or load shedding — shows you can reason about failure and adapt your plan. Deferring it risks never covering what they wanted; dismissing it is wrong on the facts; handing it back gives up the driving role.
```

## Maintain assumptions and a decision log {#d9-running-decisions}

A **running decision log** is a short, visible list — usually in a corner of the whiteboard — of the assumptions you are working under and the design decisions you have made, each with its reason. An **assumption** is a fact about the world you have chosen to treat as true ("20 million daily readers", "single country"). A **decision** is a choice about the design that rests on one or more assumptions ("cache comment pages for five seconds, because reads are 100× writes and others may see comments five seconds late"). Keeping both written down, and linked, turns the board into a record of *why* the design looks the way it does.

### Why keep it written

Forty minutes of conversation is a lot to hold in your head, and the interviewer's head too. A written log gives three benefits.

**Consistency.** It is easy to assume "single region" in minute 5 and draw a multi-region database in minute 30. A log you glance at catches it.

**Cheap changes.** Interviewers often change a constraint late — "now suppose we're 20 times bigger" or "authors must see their comments instantly". With a log, you can look down the list, see which decisions rested on the changed assumption, and revisit only those. Without one, you either redo everything or, more often, miss a decision that silently stopped being valid.

**A summary for free.** At the wrap-up, reading down the decision log *is* the summary of trade-offs. Interviewers notice when a candidate can say exactly why each part exists.

### A format that works

Each entry should fit on one line and contain three parts: **what** you decided, **because** of which assumption or requirement, and **revisit if** something changes. For example:

| # | Decision | Because | Revisit if |
|---|---|---|---|
| A1 | Assume 20M DAU, ~20 article views each | Interviewer agreed | — |
| A2 | Others may see a comment up to ~5 s late | Interviewer agreed | — |
| D1 | Cache comment pages, 5 s TTL | Reads ≈ 100× writes; A2 | Freshness target drops |
| D2 | One PostgreSQL primary + replicas | ~400 writes/s at peak | Peak writes approach ~2,000/s |
| D3 | Cursor pagination on (created_at, id) | Infinite scroll, inserts while reading | — |
| D4 | One region, several zones | Single-country audience | Global users |

In an interview you write a compressed version — "D1 cache pages 5s ← 100:1, stale OK" — but the three parts are what matter. The "revisit if" column is what most candidates leave out, and it is the most useful: it is a pre-computed answer to "what would change if…".

### Simulating a constraint change

The script below models a decision log in code. Each decision carries a function that checks whether its assumptions still hold. When the interviewer changes a constraint, the log is re-checked and only the affected decisions are flagged.

```js title="decision-log.js"
// A running decision log: each decision names the assumptions it rests on and the
// condition under which it stops being true. Changing an assumption re-checks them.
const assumptions = {
  dau: 20e6, commentsPerUser: 0.6, peakFactor: 3,
  readsPerWrite: 100, staleSecondsAllowed: 5, regions: 1,
};
const peakWrites = (a) => (a.dau * a.commentsPerUser / 86400) * a.peakFactor;

const decisions = [
  { id: 'D1', what: 'Cache comment pages (TTL 5 s)',
    needs: (a) => a.readsPerWrite >= 10 && a.staleSecondsAllowed >= 5 },
  { id: 'D2', what: 'Single PostgreSQL primary + replicas',
    needs: (a) => peakWrites(a) < 2000 },
  { id: 'D3', what: 'Cursor pagination by (created_at, id)',
    needs: () => true },
  { id: 'D4', what: 'One region, multi-zone',
    needs: (a) => a.regions === 1 },
];

function review(label) {
  console.log(label);
  for (const d of decisions) {
    console.log(`  ${d.id} ${d.needs(assumptions) ? 'holds   ' : 'REVISIT '} ${d.what}`);
  }
}

review(`Initial assumptions (peak writes ${Math.round(peakWrites(assumptions))}/s):`);
// Interviewer: "authors must see their own comment at once".
assumptions.staleSecondsAllowed = 0;
review('After "authors must see their own comment immediately":');
assumptions.staleSecondsAllowed = 5;
assumptions.dau = 400e6; // "what if we are 20x bigger?"
review(`After "what if DAU is 400 million?" (peak writes ${
  Math.round(peakWrites(assumptions))}/s):`);
```

```output
Initial assumptions (peak writes 417/s):
  D1 holds    Cache comment pages (TTL 5 s)
  D2 holds    Single PostgreSQL primary + replicas
  D3 holds    Cursor pagination by (created_at, id)
  D4 holds    One region, multi-zone
After "authors must see their own comment immediately":
  D1 REVISIT  Cache comment pages (TTL 5 s)
  D2 holds    Single PostgreSQL primary + replicas
  D3 holds    Cursor pagination by (created_at, id)
  D4 holds    One region, multi-zone
After "what if DAU is 400 million?" (peak writes 8333/s):
  D1 holds    Cache comment pages (TTL 5 s)
  D2 REVISIT  Single PostgreSQL primary + replicas
  D3 holds    Cursor pagination by (created_at, id)
  D4 holds    One region, multi-zone
```

The point of the program is the shape of its output. A stricter freshness requirement invalidates exactly one decision — the cache — and leaves the database and pagination alone. A twenty-fold growth in users pushes peak writes from about 417 to about 8,333 a second, past the 2,000 a second budgeted for a single primary, and invalidates exactly one different decision. In the interview you do this check by eye, but the logic is identical: because every decision names what it depends on, a change tells you precisely where to look. Your answer to "what if we're 20× bigger?" becomes "reads are still fine behind the cache; the thing that breaks is D2 — writes at about 8,000 a second outgrow one primary, so we'd partition comments by article id", rather than a vague "we'd need to scale".

### What belongs in the log

Not everything. A log with thirty lines is not read by anyone. Write down:

- every **number** you assumed (users, ratios, sizes, peak factor);
- every **quality target** agreed (latency, freshness, availability);
- every **scope cut** ("no votes in v1");
- every decision a reasonable engineer could have made differently (cache or not, SQL or NoSQL, push or poll, sync or async).

Leave out decisions with no real alternative ("use HTTPS").

> [!NOTE] The log is also your defence
> When an interviewer asks "why didn't you shard?", pointing at "D2 — single primary, because 400 writes/s; revisit near 2,000" answers in one sentence and shows that you considered it. A decision you can trace to an assumption is much easier to defend than one you made on instinct.

```quiz
Q: Your log says "D5: fan-out comments to open pages by polling every 5 s — because freshness target is 5 s; revisit if target < 1 s". The interviewer now says the product wants a live-chat feel for sports matches. What should you do first?
- [ ] Rebuild the whole design for real-time from scratch
- [x] Revisit D5 (and anything that depends on it): sub-second freshness for live events probably needs a push channel such as WebSockets or server-sent events, possibly only for live-match articles
- [ ] Keep polling but lower the interval to 100 ms for all users
- [ ] Explain that the original requirement was 5 seconds and keep the design
> The log tells you which decision rests on the freshness target, so you revisit that one and its dependents, not everything. A push channel is the natural fit for sub-second updates, and scoping it to live-match pages limits the cost. Polling every 100 ms for every reader multiplies read load by fifty. Refusing a changed requirement is not an option in a real design review either.
```

## Worked example: a 45-minute walkthrough

This section runs the whole framework on the comments prompt so you can see the phases fit together. Times are for a 45-minute format.

### Minutes 3–9: clarify

The candidate asks the questions from the clarifying section and writes:

- **Functional:** list comments for an article (newest first, paginated); post a comment; reply one level deep; moderators hide comments.
- **Out of scope:** voting and ranking, email notifications, rich media, editing (ask: editing could be added later).
- **Scale (proposed, confirmed):** 20M DAU; 20 article views per reader per day; ~3 comment-related requests per view (list, counts, replies); 0.6 comments per reader per day; peak factor 3.
- **Non-functional:** comment list p99 < 200 ms; reads 99.9% available; posting may degrade but must not lose accepted comments; others see a comment within ~5 s, author at once.
- **Constraints:** reuse the existing spam service; single country.

### Minutes 9–12: estimate only what changes the design

```text
reads:  20M x 20 x 3 = 1.2 billion/day  -> / ~86,400 = ~14,000/s avg -> x3 = ~42,000/s peak
writes: 20M x 0.6    = 12 million/day   -> ~140/s avg              -> x3 = ~420/s peak
ratio:  ~100 reads per write
storage: 12M comments/day x ~1 KB (text + metadata + index) = ~12 GB/day = ~4.4 TB/year
```

Conclusions stated aloud: reads dominate by about 100:1, so a cache is the first need; 420 writes a second fit on one well-provisioned primary; 4.4 TB a year means we will want to partition or archive within a few years, but not on day one. That is the only estimation that matters for this design; bandwidth and server counts can wait. [[d9-estimate-only-decisions]] explains how to pick.

### Minutes 12–17: API and data model

```text
GET  /v1/articles/{articleId}/comments?cursor=&limit=20   -> top-level comments, newest first
GET  /v1/comments/{commentId}/replies?cursor=&limit=20
POST /v1/articles/{articleId}/comments   (Idempotency-Key header) -> 201
POST /v1/comments/{commentId}/replies    (Idempotency-Key header) -> 201
POST /v1/comments/{commentId}/hide       (moderator only)         -> 204

comments(comment_id PK, article_id, parent_id NULL, author_id, body, status, created_at)
index on (article_id, parent_id, created_at DESC, comment_id)
comment_counts(article_id PK, total)
```

The candidate says why: the hottest query is "newest top-level comments for an article", so the index leads with `article_id`; cursor pagination because new comments arrive while people scroll; idempotency keys because mobile clients retry posts. [[d9-api-design]] and [[d9-data-modelling]] cover these choices.

### Minutes 17–26: high-level design

The candidate draws version 0, walks a read and a write through it, then applies the refinements from the earlier section — the cache, the stateless app tier sized for peak, and the queue for counters and notifications — ending at the version 3 diagram. For the author-freshness requirement, the app server, on a list request from a signed-in user, also fetches that user's comments on this article from the last minute from the primary and merges them into the cached page.

### Minutes 26–36: deep dives

The candidate proposes two deep dives and the interviewer agrees:

1. **Hot articles.** A breaking story might get 20% of all traffic. Its first comment page is one cache key receiving about 8,000 reads a second. Options: replicate hot keys to several cache nodes, keep a tiny in-process cache on each app server with a one-second TTL, or serve the first page through a CDN with a short TTL. The candidate picks the in-process cache because it removes the hot key from the network entirely and the five-second freshness target allows it.
2. **Cache invalidation on post.** When a comment is posted, the page cache for that article is stale. With a five-second TTL, the simplest option is to do nothing and let it expire; the author's own comment is merged from the primary anyway. The candidate notes the alternative — delete the key on write — and why it is riskier on hot articles (every comment causes a stampede of misses; see [[d5-cache-stampede]]).

### Minutes 36–40: failures and wrap-up

The failure walkthrough below is what the candidate says here, followed by a one-sentence summary read off the decision log and one "what I'd do next" item (partitioning comments by article id when storage or writes demand it).

## Failure walkthroughs

A framework lesson has two kinds of failure to rehearse: the design failing, and the interview going off plan.

### What happens when the cache cluster goes down

1. The cache stops answering. App servers' cache calls time out (they must have a short timeout, say 20 ms, or every request waits on a dead cache).
2. Every read becomes a database read. Peak database reads jump from about 2,000 a second to about 40,000 — twenty times, which is 1 ÷ (1 − 0.95).
3. The primary and its replicas, sized for 2,000 reads, saturate. Query latency climbs, connection pools fill, and posting comments slows down too, because writes share the same database.
4. Without protection, app servers' threads pile up waiting on the database, and the comments widget times out across the whole site — a full outage caused by losing a component that was supposed to be an optimisation.

Mitigations the candidate names: the in-process hot-key cache keeps serving the most popular pages; a load shedder on the read path rejects (or serves "comments temporarily unavailable" for) reads beyond what the database can take, protecting the write path; the cache runs as a replicated cluster across zones so one node or zone failure loses only part of it; and on recovery, the cache is warmed gradually rather than opened to full traffic at once. [[d7-cache-failure]] and [[d7-load-shedding]] cover these in depth.

### What happens when the interview goes off plan

**You spent 15 minutes clarifying.** Do not panic and do not skip phases. Compress the estimate to the one conclusion that matters, list two endpoints, and draw version 0 immediately. Say: "I've spent longer on requirements than I planned, so I'll move quickly through the API and get to the design."

**The interviewer jumps straight to a deep dive in minute 8.** Follow them — they have told you what they want to evaluate — but keep a small sketch of the overall system in the corner so the deep dive has context, and say when you are making an assumption you would normally have clarified.

**Your estimate turns out ten times wrong.** It happens; you multiplied by the wrong power of ten. Correct it out loud, check the decision log for decisions that depended on it, and update those. Interviewers care far more about how you recover than about the original slip.

**You do not know a technology the interviewer mentions.** Say so, and reason from what it must do: "I haven't used that store, but if it's a wide-column database partitioned by key, the partition key should be the article id for the same reason as before."

## In real systems

The interview framework is a compressed version of how design work happens in engineering organisations:

- **Design documents** follow the same order: context and goals, requirements and non-goals, estimates, proposed design, alternatives considered, risks and open questions. The "non-goals" section is the out-of-scope list; "alternatives considered" is the decision log.
- **Architecture Decision Records (ADRs)** are a widespread practice of writing each significant decision in a short, dated document with its context and consequences, so that later engineers know why things are the way they are — the running decision log made permanent.
- **Design reviews** reward the same behaviours as interviews: signposting, inviting challenge, changing course on good arguments.
- **Iterative architecture** is how real systems grow. Most large systems started as a simple design and were refined as measurements showed bottlenecks. [[d4-scale-journey]] traces that path from one server to many.

## Trade-offs and alternatives

There is more than one way to structure the hour. The framework in this lesson is a strong default, but it helps to know the alternatives and when they win.

| Approach | Strength | Weakness | Choose this when… |
|---|---|---|---|
| Framework (clarify, estimate, API/data, HLD, deep dives, wrap-up) | Predictable, complete, easy for the interviewer to follow | Can feel mechanical if applied rigidly | Default for almost all product and infrastructure prompts |
| Requirements then straight to HLD, estimate later | Faster to a diagram | Risks choosing components before the numbers justify them | The interviewer has given precise numbers already, or says to skip estimation |
| Data-model first | Strong for storage-centric problems | Slower to show end-to-end flow | Designing a database, key-value store or metrics backend |
| Interviewer-led deep dive from the start | Matches their priorities exactly | No overall picture unless you keep one | The interviewer explicitly asks to focus on one component |

| Time strategy | Latency to a working design | Risk | Coverage |
|---|---|---|---|
| Breadth first, then depth (recommended) | Low: complete design by half-time | Deep dives may be shorter | Every requirement covered, depth where it matters |
| Depth first on the hardest part | High: whole design appears late | Unfinished design if time runs out | Excellent on one part, gaps elsewhere |
| Even time per component | Medium | Time wasted on easy parts | Uniform but shallow |

## Common mistakes

- **Drawing in the first two minutes.** Every component answers a requirement; draw before you know them and you are guessing. Clarify first, even if only for three minutes.
- **Interrogating instead of proposing.** Twenty questions in a row exhausts the budget. Ask what changes the design; propose defaults for the rest.
- **No visible notes.** Requirements spoken but not written are forgotten by minute 30. Write functional, non-functional, out-of-scope and numbers on the board.
- **Estimating everything.** Bandwidth, server counts and cache size for a problem where only the read/write ratio matters wastes five minutes. Estimate what changes a decision.
- **Starting with the most complex design.** Sharding, multi-region and event sourcing in version 0 signal pattern-matching, not reasoning. Start simple and refine with numbers.
- **Going deep on the first component you draw.** Ten minutes on load-balancer algorithms before the database exists leaves no end-to-end design. Breadth first.
- **Never walking a request through the diagram.** Boxes connected by arrows can hide missing paths. Trace each core use case.
- **Ignoring hints.** "What about X?" is the interviewer telling you what they want to see. Engage with it.
- **Silent work.** The interviewer cannot score thinking they cannot hear. Narrate.
- **Not finishing.** Running out of time before failures and trade-offs is the most common avoidable loss. Watch the checkpoints and cut depth, not completeness.

## Interview perspective

Interviewers rarely ask about the framework directly; they observe it. But some questions do come up, especially from interviewers who coach or in behavioural rounds about design work.

**"Walk me through how you'd approach this problem before you start."** A strong answer is thirty seconds long: "I'll start by clarifying scope and scale, do a quick estimate to see what dominates, sketch the API and data model, draw a simple end-to-end design, then go deep on the two or three hardest parts and finish with failures and trade-offs." It shows structure without burning time.

**"You have ten minutes left. What would you cover?"** Pick the remaining item with the highest risk — usually failure handling or the weakest part of the design — and say why.

**"Why didn't you add X?"** Point to the decision log: what the numbers or requirements said, and the condition under which you would add it.

**"What would you do differently if this had to be global?" / "What if traffic grew 10×?"** These are constraint changes. Use the log to identify the decisions that depend on the changed assumption, and address those specifically.

**What separates strong candidates:** they finish; their design traces back to requirements and numbers; they lead the conversation but respond to the interviewer; they name trade-offs without being asked; and they can say, at the end, what is weakest about their own design.

**Mistakes that cost candidates most:** an unfinished design, a design that does not meet a requirement the interviewer stated, complexity with no justification, and not listening — continuing a plan after the interviewer has clearly signalled a different priority.

```quiz
Q: In a 60-minute interview with 5 minutes of introductions and 5 minutes reserved for your questions, the default split gives about 25% of design time to the high-level design. Roughly how many minutes is that, and by when should a complete design be on the board?
- [ ] About 15 minutes; by minute 60
- [x] About 12–13 minutes; by roughly minute 37
- [ ] About 25 minutes; by minute 30
- [ ] About 6 minutes; by minute 20
> Design time is 60 − 5 − 5 = 50 minutes; 25% of 50 is 12.5. The phases before it (clarify, estimate, API and data model) take about 38% of 50, roughly 19 minutes, so the high-level design starts near minute 24 and should be complete near minute 37, leaving the remaining time for deep dives and wrap-up. 25 minutes confuses the percentage with minutes.
```

## Practice

### Easy: plan the clock

You have a 45-minute interview. The interviewer says at the start: "We'll keep the last 10 minutes for your questions, and I'm especially interested in how you handle the data layer." Write the checkpoints you would use, as clock times, and say which phase you shrink and which you grow.

> [!HINT] Approach
> Design time drops to about 45 − 3 − 10 = 32 minutes. Grow the data model and the storage deep dive; shrink API listing and the general high-level design.

**Solution.** With 3 minutes of introductions and 10 for questions, there are 32 minutes of design. A reasonable plan: clarify 5 (to minute 8), estimate 3 (to 11) — focused on storage and write rates because of the data-layer interest — API 2 and data model 6 (to 19), high-level design 6 (to 25), one storage deep dive 7 (to 32), failures and wrap-up 3 (to 35). Checkpoints: requirements by 8, data model by 19, complete design by 25, wrap-up starts by 32. The API shrinks to the two or three endpoints that matter; the data model and storage deep dive grow because the interviewer named them.

### Medium: clarify a vague prompt

The prompt is "design a system for people to RSVP to events". Write up to eight clarifying questions, grouped as in the clarifying section, and for each say what design decision it could change. Then write a proposed default for any the interviewer declines to answer.

> [!HINT] Approach
> Think about what makes RSVPs hard: capacity limits (can an event sell out?), payments, waitlists, scale of the biggest event, and how fresh the "spots left" count must be.

**Solution.** *Functional:* (1) Do events have a capacity limit? — a limit means you must prevent over-booking, which needs an atomic decrement or conditional write. (2) Is there a waitlist? — adds a queue and promotion logic. (3) Are tickets paid? — introduces payments and holds; probably out of scope. (4) Can users cancel? — releases capacity, interacts with waitlist. *Scale:* (5) How many events and RSVPs a day, and how big is the largest event? — a 50,000-person concert opening at a fixed time is a flash-sale problem with a huge burst on one key. *Non-functional:* (6) Must "spots left" be exact on the page, or only at confirmation? — if only at confirmation, the page can be cached. (7) What happens if a user double-clicks or retries? — requires idempotency. *Constraints:* (8) Any calendar or email integration? — background jobs. Defaults if declined: capacity limits yes; waitlist yes; free events only; largest event 20,000 spots with a burst of 5,000 RSVPs in the first minute; exact count at confirmation only; idempotent RSVP per user per event.

### Hard: refine under a changed constraint

Take the comments design from this lesson (version 3, with its decision log). The interviewer now says: "The site is expanding to three continents; readers everywhere should get under 200 ms p99 for the comment list, and a comment posted in Europe should be visible in Asia within 5 seconds." Using the log, list which decisions must be revisited, propose changes, and identify one new trade-off you must state explicitly.

> [!HINT] Approach
> D4 (single region) is obviously affected. Then ask which decisions rest on "everything is close to the database": the primary location for writes, the author-sees-own-comment trick, and the cache.

**Solution.** *D4 (one region)* fails: a reader in Asia hitting a European region pays well over 200 ms in round trips alone. Change: deploy the read path (app servers, cache) in each of three regions, with read replicas of the comments database in each region fed by asynchronous replication. *D2 (single primary)* still holds for writes at this volume, but every write from Asia now crosses continents to the primary; alternatively, partition comments by article with each article's "home" region owning its writes. *D1 (cache, 5 s)* holds per region, but the 5-second cross-region visibility target now includes replication lag; it must be measured and alerted on. *The author-freshness trick* (read own recent comments from the primary) breaks for remote authors because the primary is far away; replace it with the client keeping the just-posted comment locally and showing it until the server copy arrives, or a per-user write-through cache in the author's region. **New trade-off to state:** asynchronous cross-region replication keeps local reads fast and posting available, but a comment can be visible in one region and not yet another for a few seconds, and if the primary region fails, the most recent unreplicated comments could be lost or delayed. Strong cross-region consistency would remove that, at the cost of every write paying intercontinental latency. [[d7-multi-region]] and [[d7-cross-region-data]] cover the options.

## Quick revision {#quick-revision}

- A design interview scores process: clarify, estimate, API and data model, high-level design, deep dives, failures and wrap-up. Each phase leaves something visible on the board.
- 45 minutes is about 37 minutes of design; 60 minutes about 50. Default weights: clarify 15%, estimate 8%, API/data 15%, HLD 25%, deep dives 27%, wrap-up 10%.
- Checkpoints (45 min): requirements by ~10, API/data by ~17, complete design by ~26, deep dives by ~36. The complete-design checkpoint is the floor.
- When a phase overruns, cut depth, never completeness. Say the time out loud.
- Clarify before boxes: functional scope and out-of-scope, scale, quality targets, constraints. Ask only questions whose answers change the design; propose defaults for the rest; read the list back.
- Top-down: a simple version 0 covering every use case, walk each request through it, then refine where numbers or requirements show it failing. Stop when targets are met.
- Refinements must trace to a number or a requirement; complexity without a reason is premature.
- Drive: signpost each transition, check in at phase boundaries, treat hints as priorities, narrate your thinking, handle disagreement as a design review.
- Decision log: assumption or decision, because, revisit-if. A changed constraint tells you exactly which decisions to revisit; the log doubles as the wrap-up summary.

## Key takeaways {#key-takeaways}

- A framework gives the hour a spine so that you always know what comes next and the interviewer always sees progress.
- Budget the clock with checkpoints, and protect the most important one: a complete, working design by about the half-way point.
- Never draw before you know the requirements and scale; ask the questions that change the design and propose defaults for the rest.
- Start simple and complete, then refine one bottleneck at a time, each refinement justified by a number or a requirement.
- Lead the conversation and keep the interviewer in it: signpost, think aloud, use hints, and change your mind for good reasons.
- Write assumptions and decisions down with their reasons and "revisit if" conditions; it keeps the design consistent and makes late constraint changes easy to handle.
