---
summary: There is no best architecture, only the best fit for a set of requirements, constraints and people. This lesson teaches how to compare viable alternatives with numbers, name the risks you are accepting and the signals that would make you revisit them, resist complexity you do not need yet, defend a decision under pushback without becoming rigid, and count the cost of owning, migrating and operating what you build.
difficulty: advanced
minutes: 105
objectives:
  - Compare two or three viable alternatives on criteria derived from the requirements, using numbers where possible, and state the choice in a "chose A over B because..." form
  - Name the residual risks of a design and attach measurable revisit triggers to each
  - Explain the costs of microservices and sharding introduced too early, and identify the signals that justify them
  - Respond to interviewer pushback by separating probes, new constraints and real errors, and adapt the design when the constraints change
  - Estimate ownership, migration and operational cost, and use total cost of ownership to choose between managed and self-run components
---

## Introduction

Ask ten experienced engineers to design the same feed system and you will get several different, defensible designs. One precomputes feeds on write; another builds them on read; a third mixes both. One uses a relational database; another a wide-column store. None is "the right answer". Each is right *for* something: a read-heavy consumer app, a small team on a deadline, a product with a few accounts followed by millions.

**Trade-off analysis** is the skill of making that "for" explicit. For each important decision you compare the realistic options against what the system actually needs, pick one, and say what you are giving up and when you would change your mind. It is what turns a diagram into a design: anyone can draw boxes; the judgment is in why these boxes and not others.

In interviews this is often what separates senior candidates. The interviewer is not looking for the one architecture in their head; they are watching how you decide. They will push on your choices to see whether you can defend them with reasons, and whether you can change course when given a new fact without abandoning everything.

This lesson covers five skills, each with its own section:

- **comparing viable alternatives** with criteria and numbers;
- **naming residual risk and revisit triggers**, so accepted downsides are tracked, not forgotten;
- **avoiding premature complexity**, especially microservices and sharding before they are needed;
- **defending choices and adapting to pushback**;
- **counting ownership, migration and operational cost**, which designs on a whiteboard tend to leave out.

The running example is **Snapshot**, the photo-sharing app used in [[d9-hla]] and [[d9-deep-dives]]: 50 million daily users, 20,000 feed reads per second at peak, about 175 posts per second, an average of about 300 followers per post, and a few accounts with a million followers.

## Before you start

- **Requirements** - every trade-off is judged against the functional and non-functional requirements, so you need them written down first. See [[d9-requirements]] and [[d9-non-functional]].
- **Capacity estimation** - numbers turn opinions into comparisons. See [[d9-capacity]].
- **The building blocks being compared** - for example [[d5-sql-vs-nosql]], [[d5-caching]], [[d5-sharding]], [[d7-monolith-vs-microservices]] and [[d4-cap]]. This lesson teaches how to decide between them, not what each one is.
- **High-level architecture and deep dives** - trade-offs are made throughout the design; see [[d9-hla]] and [[d9-deep-dives]].

## The intuition: choosing a route

Suppose you need to get from one city to another for a meeting. The motorway is fastest but has a toll and, on Friday evenings, a risk of a jam that costs an hour. The train is slower door to door but predictable and lets you work. Driving the scenic road is cheapest and slowest. Which is best? It depends: on whether you must arrive by 9:00 sharp (predictability matters most), whether you are paying (cost matters), whether you have luggage, whether it is Friday.

Three things about that decision carry over to system design. First, you only compare **routes that actually get you there** - nobody considers walking 300 km. Those are the *viable* alternatives. Second, the winner depends on **weights you can name**: "arrive on time" outweighs "cheap" for an interview, not for a holiday. Third, you keep an eye on **signals that would change your mind**: if the radio reports a jam at the motorway junction, you switch to the train. That is a *revisit trigger*.

The analogy stops in one respect. A route is chosen once per trip; a system lives for years and must be *changed while running*. Switching from motorway to train mid-journey costs a few minutes. Switching from one database to another under live traffic can cost months of engineering. That is why the cost of migration - of changing your mind later - is itself part of every trade-off.

## What a good trade-off statement sounds like

A trade-off statement has four parts, and the sentence form keeps you honest:

> "I chose **A** over **B** because **[requirement or number]**. The cost is **[downside]**, which is acceptable because **[reason]**. I would revisit this if **[measurable trigger]**."

For Snapshot: "I chose a hybrid feed - push for ordinary accounts, pull for accounts above 100,000 followers - over pure push, because one push of a million-follower post costs our whole worker fleet about 17 seconds. The cost is more complex read logic that merges two sources, acceptable because only about 5 followed accounts per user need merging. I would revisit the threshold if commit-to-feed latency for ordinary posts exceeds 10 seconds at p99."

Two or three of these, on the decisions that actually shape the design, are worth far more than ten shallow comparisons of minor choices.

## Compare Viable Alternatives {#d9-compare-alternatives}

**Comparing viable alternatives** means putting two or three realistic options for a decision side by side, judging them on criteria that come from the requirements, and choosing with a stated reason. "Viable" is the key word: an option that cannot meet a hard requirement - a single-region design for a product that must keep working when a region is lost, an eventually consistent counter for seat inventory - is not an alternative, it is a mistake, and listing it wastes time. The goal is not to show you know many technologies; it is to show that your choice was a choice.

### Step 1: frame the decision and its criteria

Write down what is being decided and which requirements bear on it. For Snapshot's feed: "How is a user's home feed assembled?" The relevant criteria come straight from the requirements and estimates: feed read latency (p99 under 200 ms), read cost at 20,000 reads per second, write cost at about 175 posts per second times followers, behaviour on celebrity posts, freshness (a few seconds is fine), and simplicity for the team. Criteria that do not affect the decision - say, the programming language - stay out.

### Step 2: list the viable options

For feed assembly there are three: **push** (fan-out on write into each follower's precomputed feed), **pull** (fan-in on read from every followed author's recent posts), and **hybrid** (push for most authors, pull for the few with huge followings). Each is used in production by real products; none is a strawman.

### Step 3: put numbers on the criteria

Numbers settle arguments that adjectives cannot. The program below models Snapshot's posting population as three groups - most authors with about 150 followers, 1% with about 5,000, and a tiny share of celebrities with a million - which gives the average of about 300 followers used throughout. It then computes, for each option, the feed inserts per second, the lookups each feed read needs, the lookups per second at peak, and the chance that a feed read waits on at least one slow lookup (each lookup being slower than its own p99 1% of the time).

```js title="feed-options.js"
// Push vs pull vs hybrid feeds, using Snapshot's numbers.
const postsPerSec = 175, feedReadsPerSec = 20000, followsPerUser = 300;
const posters = [ // share of posts, followers of the author
  { share: 0.9899, followers: 150 },
  { share: 0.01, followers: 5000 },
  { share: 0.0001, followers: 1000000 }, // celebrities
];
const avgFollowers = posters.reduce((s, p) => s + p.share * p.followers, 0);
const celebrityFollowsPerUser = 5; // accounts above the threshold a typical user follows
const workerInsertsPerSec = 60000;

function pushInserts(threshold) {
  return postsPerSec * posters.filter((p) => p.followers < threshold)
    .reduce((s, p) => s + p.share * p.followers, 0);
}
// Pull reads every followed author's recent posts; with 300 parallel lookups,
// the request waits for the slowest one.
const pAllFast = (n) => Math.pow(0.99, n); // each lookup under its own p99

const rows = [
  ['push (fan-out on write)', pushInserts(Infinity), 1, 1],
  ['pull (fan-in on read)', 0, followsPerUser, followsPerUser],
  ['hybrid, pull above 100k', pushInserts(100000), 1 + celebrityFollowsPerUser,
    1 + celebrityFollowsPerUser],
];
console.log(`average followers per post: ${avgFollowers.toFixed(1)}`);
console.log('option                     inserts/s  lookups/read  lookups/s   P(read hits a slow lookup)');
for (const [name, inserts, perRead, fanIn] of rows) {
  console.log(`${name.padEnd(26)} ${String(Math.round(inserts)).padStart(9)}  ${String(perRead).padStart(12)}` +
    `  ${String(perRead * feedReadsPerSec).padStart(9)}   ${((1 - pAllFast(fanIn)) * 100).toFixed(0).padStart(3)}%`);
}
const celebSeconds = 1000000 / workerInsertsPerSec;
console.log(`one celebrity post pushed = 1,000,000 inserts = ${celebSeconds.toFixed(0)} s of the whole worker fleet`);
```

```output
average followers per post: 298.5
option                     inserts/s  lookups/read  lookups/s   P(read hits a slow lookup)
push (fan-out on write)        52235             1      20000     1%
pull (fan-in on read)              0           300    6000000    95%
hybrid, pull above 100k        34735             6     120000     6%
one celebrity post pushed = 1,000,000 inserts = 17 s of the whole worker fleet
```

The numbers tell the story more sharply than any adjective. **Pull** writes nothing but needs 6 million lookups per second at peak, and because each read waits for the slowest of 300 lookups, 95% of feed reads hit at least one slow lookup - its p99 latency becomes the read path's normal latency. This is called **tail-latency amplification**, and it is the main reason pure pull struggles for large follow counts. **Push** makes reads one lookup, but each celebrity post (about one a minute at this mix) occupies the whole worker fleet for 17 seconds, delaying everyone else's posts. **Hybrid** keeps reads to about six lookups and removes the celebrity bursts, at the cost of merge logic.

### Step 4: compare on all criteria, including the soft ones

Not every criterion is a number. Simplicity, operational familiarity and freshness are judgments. A **weighted decision matrix** makes those judgments explicit: score each option on each criterion (here 1 to 5), weight the criteria by how much the requirements care, and compare weighted averages. The point is not the arithmetic, which is easy to game; it is that the weights are written down, so anyone can see - and challenge - what you prioritised.

```js title="decision-matrix.js"
// A weighted decision matrix, and what happens to it under pushback.
// Scores: 1 (poor) to 5 (good) for each option on each criterion.
const options = {
  push:   { readLatency: 5, readCost: 5, writeCost: 2, celebrityPosts: 1, freshness: 4, simplicity: 4 },
  pull:   { readLatency: 1, readCost: 1, writeCost: 5, celebrityPosts: 4, freshness: 5, simplicity: 4 },
  hybrid: { readLatency: 4, readCost: 4, writeCost: 4, celebrityPosts: 5, freshness: 4, simplicity: 2 },
};
function rank(label, weights) {
  const total = Object.values(weights).reduce((a, b) => a + b, 0);
  const scores = Object.entries(options).map(([name, s]) => {
    const score = Object.entries(weights).reduce((sum, [c, w]) => sum + w * s[c], 0) / total;
    return [name, score];
  }).sort((a, b) => b[1] - a[1]);
  console.log(`${label.padEnd(36)} ` + scores.map(([n, v]) => `${n} ${v.toFixed(2)}`).join('  '));
}
rank('Snapshot at 50M DAU', { readLatency: 5, readCost: 3, writeCost: 3, celebrityPosts: 4, freshness: 2, simplicity: 2 });
rank('pushback: no celebrities (B2B app)', { readLatency: 5, readCost: 3, writeCost: 3, celebrityPosts: 0, freshness: 2, simplicity: 2 });
rank('pushback: 2 engineers, 6 weeks', { readLatency: 3, readCost: 1, writeCost: 1, celebrityPosts: 1, freshness: 2, simplicity: 6 });
```

```output
Snapshot at 50M DAU                  hybrid 4.00  push 3.47  pull 3.00
pushback: no celebrities (B2B app)   push 4.13  hybrid 3.73  pull 2.73
pushback: 2 engineers, 6 weeks       push 3.93  pull 3.36  hybrid 3.21
```

For Snapshot as specified, hybrid wins. The other two lines anticipate the next sections: when the requirements change - no celebrity accounts, or a tiny team with a deadline - the same scores with different weights pick push. The scores did not change; what mattered did. That is the essence of "it depends", made concrete.

### Step 5: state the choice

Close the comparison with the four-part statement from earlier, then move on. In an interview, steps 1-5 for a major decision take two or three minutes, not ten.

| Option | Read latency | Write cost | Consistency and freshness | Complexity | Failure behaviour | Choose when... |
|---|---|---|---|---|---|---|
| Push | One lookup; fast | Followers x posts; bursty for large accounts | Seconds of fan-out delay | Low | Worker outage delays feeds; reads still work | Follower counts are bounded (most B2B and small social apps) |
| Pull | Waits for the slowest of N lookups | None at write | Always current | Low | Any slow author shard slows every reader | Follows are few, or feeds are rarely read |
| Hybrid | A few lookups | Push minus celebrity posts | Mixed: pushed part lags slightly | Higher: two paths and a merge | Degrades to push-only or pull-only paths | Large follower skew and heavy reads |

### Common comparison failures

Comparing options that are not viable (to make the favourite look good); comparing on criteria the requirements never mentioned; quoting benchmarks with no link to the system's load; and leaving out the "do nothing" or "simplest thing" option, which is often viable and sometimes best.

```quiz
Q: For a feed where an average user follows 300 accounts, why does pure pull hurt p99 latency so much, even if each individual lookup is fast?
- [ ] Pull reads are always uncached
- [x] Each feed read waits for the slowest of 300 parallel lookups, so a 1-in-100 slow lookup affects about 95% of reads
- [ ] Pull requires a distributed transaction across author shards
- [ ] Pull makes writes slower, which slows reads
> With n independent lookups that are each slow 1% of the time, the chance that at least one is slow is 1 - 0.99^n, which is about 95% for n = 300. The tail of each lookup becomes the typical latency of the whole read. Pull can be cached (per-author recent posts), it needs no transactions, and it actually makes writes cheaper, so the other answers misdiagnose the cause.
```

## Name Residual Risk & Revisit Triggers {#d9-residual-risk}

**Residual risk** is the risk left over after you have made your design choices and applied your mitigations: the known weaknesses you are deliberately accepting. A **revisit trigger** is a measurable condition that, when it becomes true, means it is time to reopen a decision. Together they turn "this design has some limitations" into a plan: here is what could go wrong, here is why we accept it today, and here is the number that will tell us to act. Every design has residual risk; naming it is a sign of maturity, not weakness.

### Why name it at all

Three reasons. First, **honesty**: an interviewer can see the weaknesses of your design; pointing them out first shows you see them too. Second, **prioritisation**: listing risks with likelihood and impact shows which ones matter. Third, **evolution**: a design that says "single posts primary is fine until peak writes reach 1,200 per second" tells the future team exactly when to start the sharding project, long before it becomes an emergency.

### What a risk entry contains

| Field | Snapshot example |
|---|---|
| Risk | The posts database has a single primary; write capacity is capped by one machine |
| Why accepted | Peak writes are 175/s, under 10% of capacity; sharding now would add cross-shard queries and operational load for no current benefit |
| Impact if it happens | Write latency rises, then posting fails at peak |
| Mitigation today | Synchronous standby; vertical headroom; author-id chosen as the future shard key so posts are already grouped by it |
| Revisit trigger | Peak writes exceed 60% of measured capacity (about 1,200/s), or primary storage passes 70% of the largest instance |
| Owner | Posts team |

The trigger must be **measurable** (a metric with a threshold, not "if it gets slow") and **early** enough to leave time for the fix. A sharding project can take months; a trigger at 95% utilisation fires too late.

### Projecting when triggers fire

If you know the growth rate, you can estimate when each trigger will fire and order the work accordingly. The program projects four of Snapshot's accepted risks at 8% growth per month (an assumption to adjust), using compound growth: the months until a metric grows from `now` to `threshold` is `log(threshold / now) / log(1.08)`.

```js title="revisit-triggers.js"
// Revisit triggers: when does each accepted risk need action, at 8% growth a month?
const growthPerMonth = 1.08;
const triggers = [
  { risk: 'single posts primary', metric: 'peak writes/s', now: 175, limit: 2000, at: 0.6 },
  { risk: 'feed cache memory', metric: 'GB used', now: 200, limit: 6 * 64, at: 0.75 },
  { risk: 'fan-out fleet', metric: 'inserts/s', now: 52000, limit: 120000, at: 0.7 },
  { risk: 'push provider quota', metric: 'peak sends/s', now: 2500, limit: 20000, at: 0.7 },
];
console.log('risk                  metric                          now   trigger  fires in');
for (const t of triggers) {
  const threshold = t.limit * t.at;
  const months = Math.ceil(Math.log(threshold / t.now) / Math.log(growthPerMonth));
  console.log(`${t.risk.padEnd(21)} ${t.metric.padEnd(29)} ${String(t.now).padStart(6)}  ` +
    `${String(+threshold.toFixed(2)).padStart(7)}  ${months <= 0 ? 'now' : months + ' months'}`);
}
```

```output
risk                  metric                          now   trigger  fires in
single posts primary  peak writes/s                    175     1200  26 months
feed cache memory     GB used                          200      288  5 months
fan-out fleet         inserts/s                      52000    84000  7 months
push provider quota   peak sends/s                    2500    14000  23 months
```

This turns a vague worry list into a schedule. The feed cache needs more memory within about five months - a routine change, but plan it. The fan-out fleet (assumed here to have been doubled to 120,000 inserts/s of capacity) needs scaling within seven months, also routine. The single database primary, the risk people instinctively worry about most, has more than two years of runway at this growth rate: sharding it now would be spending a large effort to solve a problem two years away, while the real near-term risks are elsewhere. That is exactly the kind of insight the interviewer wants to hear.

### Risks that are not about capacity

Not every residual risk is a number that grows. Others to name, with their own triggers:

- **Consistency risks:** "Feeds may be up to a few seconds stale; trigger: commit-to-feed p99 above 10 s."
- **Dependency risks:** "We depend on one push provider; trigger: two outages longer than 30 minutes in a quarter, then add a second provider."
- **Blast-radius risks:** "One region; trigger: more than 20% of users outside the home continent, or a contract that requires regional failover."
- **Security risks:** "Access tokens cannot be revoked for up to 10 minutes; accepted for consumer accounts; trigger: an admin console, which must use server-side sessions."
- **People risks:** "Only one engineer knows the fan-out code; trigger: always - pair and document now." Some risks have no acceptable trigger and should simply be fixed.

### Failure walkthrough: a trigger nobody watched

1. A design doc accepts "single primary until 1,200 writes/s" but nobody creates the alert.
2. A new feature (stories) doubles the write rate; growth continues; peak writes reach 1,700/s.
3. During a holiday spike, the primary saturates; write latency climbs from 8 ms to 2 s; connection pools fill; posting fails.
4. The team now has to shard under pressure, or scale vertically in an emergency with downtime.
5. The fix is process, not architecture: every revisit trigger becomes an alert or a dashboard with an owner, and design docs are reviewed when a feature changes the assumptions behind them.

```quiz
Q: Which is the best revisit trigger for the decision "we use a single relational primary and will shard later"?
- [ ] "When the database becomes slow"
- [ ] "When we have 100 million users"
- [x] "When peak writes exceed 60% of the primary's load-tested write capacity, or storage passes 70% of the largest available instance"
- [ ] "When the database is at 100% CPU"
> A good trigger is measurable, tied to the actual limit, and early enough to leave time for a months-long migration. "Slow" is not measurable. User count is only loosely related to write load - a feature change can double writes per user. 100% CPU fires when it is already an incident.
```

## Avoid Premature Microservices & Sharding {#d9-no-premature-complexity}

**Premature complexity** is architecture added before the problem it solves exists: splitting a system into many services, sharding a database, going multi-region or adding a message bus "because we will need it at scale" while today's load and team fit a simpler design. The two most common examples are **premature microservices** and **premature sharding**. Both are powerful tools with real costs, and the costs arrive on day one while the benefits arrive only at a scale the system may never reach. Avoiding them is not the same as ignoring scale: the skill is to start simple *and* leave the path to the complex version open.

### What microservices cost before they pay

Microservices give independent deployment, independent scaling and team autonomy. They cost network calls where there were function calls, partial failures where there were none, distributed data where there was one database, and an operational surface that grows with each service: pipelines, dashboards, alerts, on-call, version compatibility. The program compares the same functionality deployed as a modular monolith, as 4 services with 2 synchronous hops on the main request, and as 12 services with 5 hops. It assumes each deployable is 99.9% available on its own, each network hop adds 2 ms, and each service needs about 6 hours a week of operational care. All three numbers are assumptions; the shape is what matters.

```js title="premature.js"
// What splitting a modular monolith into microservices costs a request on day one.
function design(name, syncHops, hopMs, perServiceAvailability, services, opsHoursPerServiceWeek) {
  const latency = syncHops * hopMs;
  // The request needs every service on its synchronous chain.
  const availability = Math.pow(perServiceAvailability, syncHops + 1);
  const downMin = (1 - availability) * 30 * 24 * 60;
  console.log(`${name.padEnd(24)} +${String(latency).padStart(2)} ms network  ` +
    `${(availability * 100).toFixed(2)}% (${downMin.toFixed(0).padStart(3)} min/30 days)  ` +
    `${services * opsHoursPerServiceWeek} ops hours/week`);
}
// Same code, same team of 6; only the deployment shape differs.
design('modular monolith', 0, 2, 0.999, 1, 6);
design('4 services, 2 sync hops', 2, 2, 0.999, 4, 6);
design('12 services, 5 sync hops', 5, 2, 0.999, 12, 6);
```

```output
modular monolith         + 0 ms network  99.90% ( 43 min/30 days)  6 ops hours/week
4 services, 2 sync hops  + 4 ms network  99.70% (129 min/30 days)  24 ops hours/week
12 services, 5 sync hops +10 ms network  99.40% (259 min/30 days)  72 ops hours/week
```

The latency cost is small. The other two are not. A request that needs six services in a synchronous chain, each 99.9% available, is at best about 99.4% available - six times the downtime of the monolith - unless you add redundancy, fallbacks and asynchronous decoupling to each hop. (This assumes independent failures, which is generous: shared infrastructure fails together.) And a team of six spending 72 hours a week on operations has almost two people's worth of time going to keeping the shape running rather than building the product.

Microservices start paying when there are **many teams** blocking each other on one deployable, when parts have **very different scaling or reliability needs** (an image-processing fleet next to a latency-sensitive API), or when parts need **different technology** or isolation for security or compliance. A **modular monolith** - one deployable with strict internal module boundaries, each module owning its tables - captures most of the design benefit early and can be split along the same boundaries later, often with the strangler pattern ([[d7-monolith-modular-monolith]], [[d7-strangler-migration]]).

### What sharding costs before it pays

Sharding splits data across several databases by a key. It raises the write and storage ceiling. It also takes away things a single database gives for free: transactions across rows on different shards, joins and secondary-index queries that span shards, simple global uniqueness, and easy schema changes. Every query must know the shard key or scatter to all shards. **Resharding** - changing the number of shards or the key - is a major migration ([[d4-resharding]]). And the choice of shard key, made early, is hard to undo: a poor key creates hot shards ([[d4-shard-key-selection]]).

Before sharding, use the cheaper levers in order: indexing and query tuning, caching reads, read replicas, vertical scaling, archiving cold data, and splitting unrelated tables into separate databases (functional partitioning). Shard when a measured write or storage limit is approaching and those levers are exhausted - the revisit trigger from the previous section.

### Start simple, stay evolvable

Avoiding premature complexity does not mean painting yourself into a corner. Cheap choices today keep the expensive option open:

- **Pick the future shard key now** and use it in primary keys and access patterns (Snapshot's posts are keyed and queried by author id), so sharding later is a data move, not a redesign.
- **Keep module boundaries strict** inside the monolith: no module reads another's tables; communication goes through interfaces or events. Extraction later is then mechanical.
- **Use events for side effects** from the start (the outbox), so adding a separate consumer service later does not change the write path.
- **Use globally unique ids** (not per-table auto-increment counters) if you expect to split data later ([[d10-unique-id]]).

| Decision | Simple now | Complex now | Latency | Consistency | Cost and complexity | Failure behaviour | Go complex when... |
|---|---|---|---|---|---|---|---|
| Deployment | Modular monolith | Microservices | Fewer hops | One database, real transactions | One pipeline, one on-call | One failure domain; no partial failures between modules | Several teams block each other, or parts need very different scaling or isolation |
| Data | Single primary + replicas | Sharded | Same or better | Cross-row transactions available | One database to run | Primary is a single write failure domain | A measured write or storage limit approaches after cheaper levers |
| Geography | One region, three zones | Multi-region active-active | Higher for far users | Single writer, simple | One stack | Regional outage = outage (with DR plan) | Distant users' latency or regulation demands it |
| Messaging | Outbox + one queue | Event bus for everything | - | - | Few topics | Fewer moving parts | Many independent consumers of the same events |

### Failure walkthrough: microservices on day one

1. A startup of five engineers launches with 14 services, each with its own database, because "that's how big companies do it".
2. Creating an order needs inventory, pricing, user, payment and notification services synchronously. One slow pricing deploy causes checkout timeouts.
3. A product change touching orders and inventory needs coordinated releases of three services and a data backfill across two databases.
4. The team spends more time on deployment pipelines and cross-service debugging than on features; a competitor with a monolith ships faster.
5. A year later they merge several services back into a modular monolith. The lesson: architecture should follow the size of the team and the load, not the size of the companies whose blog posts you read.

```quiz
Q: A team of four is building a B2B invoicing product expected to reach 200 requests per second within two years. Which architecture is the best starting point?
- [ ] Twelve microservices on Kubernetes, so that each can scale independently
- [ ] A sharded database from day one, to avoid a painful migration later
- [x] A modular monolith with one relational database and replicas, strict module boundaries, and an outbox for side effects
- [ ] Multi-region active-active deployment for maximum availability
> 200 requests per second fits comfortably on a few instances of one service and one database, and a team of four gains nothing from independent deployability. Microservices and sharding would add operational load and remove transactions with no benefit at this scale. Multi-region active-active is far beyond what the requirements call for. The modular monolith keeps the option to split later along its module boundaries.
```

## Defend Choices and Adapt to Pushback {#d9-defend-adapt}

**Defending a choice** means explaining why you made a decision, in terms of the requirements, when someone questions it. **Adapting to pushback** means changing the decision - or part of it - when the questioner brings a new constraint or exposes a real flaw. The skill is telling the two apart. Interviewers push on almost every important decision, and they do it for different reasons: sometimes to check that you understand your own choice, sometimes to change the problem and see whether you can follow, and sometimes because you have made a mistake. Caving to every push looks like you had no reasons; refusing every push looks like you cannot learn.

### Three kinds of pushback

| Kind | What it sounds like | What it is testing | Good response |
|---|---|---|---|
| **Probe** | "Why not just use Cassandra here?" | Whether you understand your choice and the alternative | Restate the deciding requirement, compare briefly, keep your choice unless the comparison flips |
| **New constraint** | "What if writes grow 10x?" / "What if the team is only two people?" | Whether you can re-run the trade-off | Recompute; say which decisions change and which do not |
| **Real flaw** | "If that cache node dies, doesn't the database get the full load?" | Whether you notice and fix mistakes | Acknowledge plainly, fix it, and check what else the fix touches |

If you cannot tell which kind it is, ask: "Are you thinking about a specific concern - write volume, or cost?" A clarifying question is not stalling; it is how you avoid answering the wrong objection.

### A response pattern

1. **Restate the concern** in one sentence, so you are answering the right question.
2. **Tie back to the deciding requirement or number.** "I chose push because reads are 100 times more frequent than posts and the read p99 target is 200 ms."
3. **Acknowledge the real cost** of your choice. "The cost is the fan-out write volume, about 52,000 inserts a second at peak."
4. **Re-run the comparison under the new condition**, out loud, with numbers if possible.
5. **Decide**: keep, adjust or switch, and say what would make you change again.

### Adapting with the decision matrix

The decision-matrix program in [[d9-compare-alternatives|the comparison section]] already showed what adaptation looks like. Under Snapshot's original requirements, hybrid won. When the interviewer says "assume it's a B2B app - no account has more than a few thousand followers", the celebrity criterion stops mattering and push wins. When they say "you have two engineers and six weeks", simplicity dominates and push wins again. Notice what did *not* change: the options and their scores. Only the weights moved, because the requirements moved. Saying exactly that - "with no celebrity accounts, the main reason for the hybrid's extra read path disappears, so I'd ship push and keep the threshold logic as a later option" - is a model answer.

### Sample exchanges

**A probe, held:**

> Interviewer: "Why a relational database? A key-value store would scale better."
> Candidate: "It would scale writes more easily. But our peak is about 175 posts a second, far under one primary's capacity, and we need secondary access patterns - posts by author, by time, deleted-post cleanup - plus a unique constraint on usernames and a transactional outbox. A relational database gives all of that today. My trigger for revisiting is peak writes above about 1,200 a second, and I've keyed posts by author id so sharding later is a data move."

**A new constraint, adapted:**

> Interviewer: "Suppose posting is 10x what you estimated."
> Candidate: "Then peak posts are about 1,750 a second - roughly 88% of the primary's write capacity I assumed - and fan-out is about 520,000 inserts a second. The fan-out fleet and feed cache scale horizontally, so that's capacity, not redesign. The primary is the real change: I'd shard posts by author id now rather than later, and I'd lower the push threshold so fewer large accounts are pushed. Reads are unchanged."

**A real flaw, fixed:**

> Interviewer: "Your notification worker calls the provider inside the database transaction?"
> Candidate: "You're right, that's a mistake - a slow provider would hold database locks and connections. I'll move it after commit: the transaction writes an outbox row, and the notification worker consumes the event. That also makes retries safe if I key the send by notification id."

### What not to do

Do not abandon a sound decision at the first question; ask what the concern is. Do not defend with authority ("big companies use it") instead of requirements. Do not argue that a real flaw is fine; interviewers credit the fix, not the defence. Do not let a single pushback cascade into redesigning everything - change the decision the new fact affects, and say explicitly what stays the same. [[d9-drive-collaboration]] covers the conversational side of this in more depth.

### Failure walkthrough: the candidate who caved

1. The candidate proposes push fan-out with a hybrid threshold - a good choice.
2. Interviewer: "Isn't pull simpler?" (a probe). The candidate switches to pull.
3. Interviewer: "How does pull handle 300 follows at 20,000 reads a second?" The candidate cannot answer; the reason they had for push is gone.
4. The interviewer now has evidence that the candidate's decisions were not grounded. The better path at step 2: "Pull is simpler to write, but it costs about 300 lookups per read and makes p99 depend on the slowest one - at our read rate that's 6 million lookups a second. Push is worth its write cost here."

```quiz
Q: You proposed asynchronous fan-out. The interviewer asks, "Couldn't a follower see a post late?" What is the best response?
- [ ] Switch to synchronous fan-out, since the interviewer seems to prefer it
- [ ] Insist that eventual consistency is never a problem
- [x] Agree that followers may see it a few seconds late, point to the requirement that allows this, explain why synchronous fan-out would make posting slow and fragile, and mention the poster still sees their own post immediately
- [ ] Say that this is an edge case not worth discussing
> This is a probe on a real cost of your choice. The right move is to acknowledge the cost honestly, connect it to the requirement that makes it acceptable, explain what the alternative would cost, and show how the most visible symptom (the poster's own view) is handled. Switching without reasons or dismissing the question both lose credit.
```

## Ownership, Migration & Operational Cost {#d9-ownership-operations}

**Ownership cost** is everything it takes to keep a component running well for its whole life after it is built: the people on call, upgrades, security patches, capacity planning, incident response, and the knowledge needed to do all that. **Migration cost** is what it takes to change from one design to another while the system is live. **Operational cost** includes the cloud bill but is often dominated by people's time. A design can look cheaper on the whiteboard and be far more expensive to own, and a choice that is easy to make can be very hard to reverse. Senior engineers count these costs as part of the trade-off, not as an afterthought.

### Total cost of ownership

**Total cost of ownership** (TCO) adds infrastructure, people and one-off costs over a period long enough to matter - typically one to three years. The program compares running Snapshot's feed cache as a managed service versus self-running it on virtual machines. Every number is an assumption, and the assumptions are what you should state and discuss.

```js title="tco.js"
// Three-year cost of two ways to run the feed cache, including people and migration.
const months = 36;
const options = {
  'managed cache service': { infraPerMonth: 9000, engHoursPerMonth: 10, migration: 0 },
  'self-run on VMs': { infraPerMonth: 5000, engHoursPerMonth: 60, migration: 40000 },
};
const costPerEngHour = 100; // loaded cost of an engineer hour, an assumption to adjust
for (const [name, o] of Object.entries(options)) {
  const infra = o.infraPerMonth * months;
  const people = o.engHoursPerMonth * costPerEngHour * months;
  const total = infra + people + o.migration;
  console.log(`${name.padEnd(22)} infra $${infra.toLocaleString('en-US')}  people $${people.toLocaleString('en-US')}` +
    `  migration $${o.migration.toLocaleString('en-US')}  total $${total.toLocaleString('en-US')}`);
}
// Break-even: how cheap must the people side be for self-running to win?
const a = options['managed cache service'], b = options['self-run on VMs'];
const monthlyInfraSaving = a.infraPerMonth - b.infraPerMonth;
const extraHours = b.engHoursPerMonth - a.engHoursPerMonth;
console.log(`self-run wins only if an engineer hour costs under $` +
  `${((monthlyInfraSaving * months - b.migration) / (extraHours * months)).toFixed(0)}`);
```

```output
managed cache service  infra $324,000  people $36,000  migration $0  total $360,000
self-run on VMs        infra $180,000  people $216,000  migration $40,000  total $436,000
self-run wins only if an engineer hour costs under $58
```

Self-running saves $144,000 in infrastructure over three years and costs $180,000 more in people plus a $40,000 migration. Under these assumptions the managed service is cheaper overall, and the break-even line says self-running wins only if engineering time is valued below $58 an hour - or if the team would spend far fewer than 60 hours a month on it. The useful output is not the verdict but the **sensitivity**: the decision depends almost entirely on the people estimate, so that is the number to challenge. At much larger scale, infrastructure savings grow with usage while people costs grow more slowly, which is why very large companies often self-run what small ones buy.

### Who owns it?

Every component on the diagram needs an owner: a team that is paged when it breaks, upgrades it, and knows its failure modes. Introducing a technology nobody on the team has run before - a new database, a stream processor - adds a learning curve, a period of higher incident risk, and a key-person dependency. "We already run PostgreSQL well" is a legitimate argument for PostgreSQL. Conversely, a component with no clear owner (a shared Redis everyone writes to) tends to decay until it causes an incident. The ownership rules from [[d9-component-responsibilities]] - one owning service per store - map to one owning team per component.

### Migration: changing the design under live traffic

Most real architecture work is migration: from one database to another, from a monolith to services, from one shard count to another. The common safe pattern is **expand, migrate, contract**:

1. **Expand.** Add the new component alongside the old. The schema or system supports both.
2. **Dual write.** Writes go to both old and new, ideally through the outbox or change data capture so the new copy cannot silently miss writes.
3. **Backfill.** Copy historical data into the new system, in batches, idempotently.
4. **Shadow read and compare.** Read from both, serve the old result, and log mismatches. Fix until mismatches are near zero.
5. **Cut over reads** gradually (1%, 10%, 50%, 100%), with a fast switch back.
6. **Contract.** Stop writing to the old system, then remove it - after a waiting period long enough to be confident.

```mermaid title="Expand, migrate, contract"
flowchart LR
  A["1. Expand: new store added"] --> B["2. Dual write via outbox or CDC"]
  B --> C["3. Backfill history"]
  C --> D["4. Shadow reads: compare, fix"]
  D --> E["5. Cut over reads gradually"]
  E --> F["6. Contract: retire old store"]
  E -.->|"mismatch or errors"| D
```

Notice the backward arrow: cut-over is reversible until the contract step, and that reversibility is what makes migrations safe. Each step is a separate deploy, so a migration of a large store commonly takes weeks to months. [[d5-online-migrations]] goes deeper.

This is also why the **reversibility** of a decision is a trade-off criterion. Some decisions are cheap to reverse - a cache eviction policy, a timeout, an instance type. Others are expensive - a primary database, a shard key, a public API shape, an id format. Spend your deliberation on the expensive-to-reverse decisions and decide the cheap ones quickly.

### Operational cost beyond the bill

Count these when comparing options: on-call load (pages per week); upgrade and patch work (major version upgrades of a self-run database can take weeks); capacity planning; backup and restore testing; security reviews; observability (metrics and logs cost money, often a notable share of the bill at scale); and the cognitive load of running many different technologies. A design with five kinds of data stores may be locally optimal for each data type and globally expensive to operate; using one or two well-understood stores for most needs is often the better trade ([[d5-polyglot-persistence]], [[d7-cost-performance]]).

### Failure walkthrough: a migration without shadow reads

1. A team moves user profiles from PostgreSQL to a document store, dual-writing in application code and backfilling over a weekend.
2. They cut over 100% of reads on Monday. The application's dual write had skipped profiles updated through an admin tool that wrote directly to PostgreSQL.
3. About 2% of users see outdated profiles; some see deleted ones. Support tickets arrive.
4. Rolling back is possible but writes since Monday went only to the new store, so the old one is now stale too.
5. With the full pattern - dual write through change data capture (which sees the admin tool's writes), shadow reads with a mismatch metric, and a gradual cut-over - the 2% mismatch would have shown up on a dashboard before a single user saw it.

```quiz
Q: Which decision deserves the most deliberation before a launch, because it is the most expensive to reverse?
- [ ] The cache's eviction policy
- [ ] The instance size of the application servers
- [x] The shard key and id format of the main data store
- [ ] The timeout on calls to the notification provider
> The shard key and id format shape every query, every row and every client that stores ids; changing them later means moving all the data and possibly breaking external references. Eviction policy, instance size and timeouts are configuration changes that can be adjusted in minutes and observed immediately. Spending effort in proportion to reversibility is itself a trade-off skill.
```

## Classic trade-offs you will meet

The same handful of decisions come up in almost every design interview. Knowing their shape lets you spend your time on the numbers specific to the problem.

| Decision | Option A | Option B | Latency | Consistency | Cost and complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| Primary store | Relational | Key-value / wide-column | Similar for key lookups | A: transactions, constraints | A is simpler to query; B scales writes more easily | B often has tunable consistency and multi-node writes | Queries are varied and writes fit one primary (or a few shards) |
| Feed assembly | Push | Pull | A: fast reads | A: slightly delayed | A: write amplification | A: worker outage delays; B: slow shard slows reads | Follower counts are bounded and reads dominate |
| Consistency | Strong | Eventual | B: lower, especially cross-region | A: no stale reads | A needs coordination | A may refuse requests during a partition | Invariants (money, inventory, uniqueness) are at stake |
| Communication | Synchronous call | Asynchronous event | A: result now | A: immediate | B needs queues and idempotency | A couples availability; B isolates failures | The caller needs the result to continue |
| Caching | Cache-aside with TTL | No cache, more replicas | A: much faster hits | B: no extra staleness layer | A adds invalidation and stampede handling | A: cache loss spikes the database | Reads are hot and skewed, and some staleness is fine |
| Geography | Single region, multi-zone | Multi-region | B: lower for distant users | A: simpler | B: much higher | A: regional outage needs DR | Users are mostly near one region and regional DR in an hour is acceptable |
| Build vs buy | Managed service | Self-run | Similar | Similar | A: higher bill, lower people cost | A: provider's outages are yours | The team is small or the component is not a differentiator |

## In real systems

Teams record trade-offs in **architecture decision records** (ADRs): short documents, kept with the code, that state the context, the decision, the alternatives considered and the consequences. The format was popularised by Michael Nygard. A good ADR reads almost exactly like the four-part statement in this lesson, and its "consequences" section lists the residual risks. Larger decisions go through a **design review** or request-for-comments (RFC) process where reviewers do the interviewer's job: probe, add constraints, find flaws.

Real organisations also revisit decisions on a schedule. Capacity reviews check revisit triggers; post-incident reviews ask whether an accepted risk turned out to be unacceptable; cost reviews ask whether build-versus-buy still holds at the current scale. The difference between a design that ages well and one that becomes a crisis is usually not the original choice, but whether its assumptions were written down and watched.

## Common mistakes

- **One option only.** Presenting a design with no alternatives considered. Fix: for the two or three big decisions, name at least one viable alternative and why it lost.
- **Strawman alternatives.** Comparing against options that could never work. Fix: compare only viable options.
- **Generic pros and cons.** "NoSQL scales better" with no link to this system's load. Fix: tie every pro and con to a requirement or a number.
- **No downside stated.** Every choice has one; hiding it invites the interviewer to find it. Fix: say it first.
- **Complexity by default.** Microservices, sharding, Kafka and multi-region on a system that needs none of them yet. Fix: start simple, name the trigger for each upgrade, and keep the path open.
- **Rigid or spineless under pushback.** Fix: classify the pushback (probe, new constraint, flaw), then hold, adapt or fix accordingly.
- **Ignoring people and migration cost.** Choosing a technology no one can operate, or a decision that is very expensive to reverse, without saying so. Fix: include ownership and reversibility as criteria.
- **Risks with no triggers.** "We might need to shard someday." Fix: a metric, a threshold early enough to act, and an owner.

## Interview perspective

Interviewers assess trade-offs throughout the session, and many reserve a few minutes near the end to ask directly. At senior levels, the quality of reasoning about trade-offs often matters more than the specific components chosen.

> [!INTERVIEW] What a strong trade-off summary sounds like
> "Three decisions shaped this design. First, hybrid fan-out over pure push, because a million-follower post would tie up the whole worker fleet for about 17 seconds; the cost is a merge on read for about five celebrity accounts per user. Second, one relational primary with replicas over sharding: peak writes are 175 a second against about 2,000 capacity, and keying by author id keeps sharding a data move later - I'd start that when peak writes pass 1,200. Third, async fan-out: posting stays around 135 ms and survives worker outages, at the cost of feeds lagging a few seconds, which the requirements allow. The nearest risk is feed cache memory, at about five months of runway."

Questions to expect, and what a strong answer covers:

- **"Why X and not Y?"** The deciding requirement, a number, the cost of X, and when Y would win.
- **"What's the weakest part of your design?"** A real weakness, why it is accepted, its trigger and mitigation.
- **"What would you do differently at 10x? With a team of three?"** Re-run the trade-offs; say what changes and what stays.
- **"Would you use microservices here?"** Team size, deployment independence, scaling differences; usually "a modular monolith first, split along these boundaries when...".
- **"How would you migrate to that later?"** Expand, dual write via CDC or outbox, backfill, shadow read, gradual cut-over, contract.
- **"What does this cost to run?"** Infrastructure, people, and the component that dominates.

Mistakes that cost candidates: treating trade-offs as a list recited at the end rather than reasoning used throughout; claiming there is no downside; reaching for complex architecture to look senior; and either folding or digging in at the first challenge.

## Practice

### Easy: write the trade-off statements

Write a four-part statement (choice, reason, cost, trigger) for each decision in a URL shortener with 100,000 redirects per second at peak and 1,000 new links per second: (a) cache short-code lookups in memory; (b) use HTTP `302` rather than `301` redirects; (c) generate codes from a counter-based id service rather than random strings with collision checks.

> [!HINT] Hint
> Each statement needs a number or requirement as its reason, and a measurable trigger.

> [!HINT] Solution
> (a) "I cache code-to-URL lookups in memory because redirects are 100 times more frequent than creates and codes never change, so a 98% hit ratio cuts database reads from 100,000 to 2,000 a second. The cost is cache memory and a purge path for deleted or abusive links. Revisit if the hit ratio drops below 95% or memory passes 75%." (b) "I use `302` because the product needs click analytics, and a `301` can be cached by browsers so later clicks never reach us. The cost is more redirect traffic to serve. Revisit if analytics is dropped or redirect load threatens capacity." (c) "I use a counter-based id service with base-62 encoding because it guarantees uniqueness without a read-before-write per create. The cost is a component to run and codes that reveal creation order, which I mitigate by shuffling the bits. Revisit if creates exceed the id service's throughput or predictable codes become an abuse problem." See [[d10-url-shortener]].

### Medium: respond to pushback

You designed a chat system with one relational database (primary plus replicas) for messages, at 2,000 messages per second at peak. The interviewer pushes three times: (1) "Wouldn't Cassandra be better for messages?"; (2) "Suppose we reach 50,000 messages per second"; (3) "Your design stores message order by server timestamp from several app servers - can two messages arrive out of order?" Classify each push and answer it.

> [!HINT] Hint
> One is a probe, one is a new constraint, one is a real flaw. Answer each with the matching pattern.

> [!HINT] Solution
> (1) **Probe.** "A wide-column store would scale writes more easily, and its partition-plus-clustering-key model fits 'messages by conversation, by time' well. At 2,000 a second a single primary handles the load with transactions and easy queries, so I'd keep relational now - partitioned by conversation id so the move is a data migration later. Trigger: peak writes over about 60% of measured capacity." (2) **New constraint.** "At 50,000 a second one primary is not enough. I'd shard by conversation id - every message query is per conversation, so nothing scatters - or move messages to a wide-column store keyed by conversation and time. User profiles and contacts stay relational. Delivery fan-out and websocket gateways scale horizontally already." (3) **Real flaw.** "Yes - clocks on different servers drift, and two messages in the same conversation sent through different servers can get misordered timestamps. I'll assign a per-conversation sequence number at the database (or the conversation's shard leader) on insert, and order by it; timestamps become display-only. Clients deduplicate and order by sequence." See [[d10-chat-ordering-delivery]].

### Hard: decide, record and plan a migration

A marketplace runs a monolith on one PostgreSQL database: 3,000 requests per second at peak, 400 writes per second, 6 TB of data growing 5% a month, a team of 20 engineers in four squads that block each other on releases. Leadership proposes "move to microservices and shard everything this year." Produce: (a) the viable alternatives with a comparison table; (b) your recommendation as a four-part statement; (c) residual risks with triggers and projected dates; (d) a migration plan for the first extraction; (e) an estimate of the operational cost change.

> [!HINT] Hint
> Separate the two problems: organisational (release contention) and data (growth). They need different fixes and different timelines.

> [!HINT] Solution
> **(a) Alternatives.** (1) Status quo plus release tooling (feature flags, trunk-based development). (2) Modular monolith: enforce module boundaries and ownership per squad, one deployable. (3) Extract two or three services along the boundaries where release contention is worst (say, search and payments), keeping the rest. (4) Full microservices plus sharding. Compare on release independence (1 low, 2 medium, 3 high where it matters, 4 high), data risk (1-3 low, 4 high: cross-shard transactions everywhere), operational load (1 and 2 low, 3 moderate, 4 high), time to benefit (1 and 2 weeks, 3 a quarter per service, 4 more than a year) and reversibility (1-3 good, 4 poor).
>
> **(b) Recommendation.** "I recommend a modular monolith now plus extracting search and payments over the next two quarters, over a full microservices-and-sharding rewrite, because the pain is release contention between four squads - not load: 400 writes per second is a fraction of one primary's capacity. The cost is that the monolith remains a shared deployable for most code, and two extracted services add on-call and network failure modes. Revisit full extraction if release lead time stays above a week after modularisation."
>
> **(c) Risks and triggers.** Storage: 6 TB at 5% a month reaches 12 TB in about 15 months (log 2 / log 1.05 = 14.2); trigger at 70% of the largest practical instance storage, with archiving of cold orders as the first lever. Writes: 400/s growing 5% a month reaches 1,200/s in about 23 months (log 3 / log 1.05 = 22.5); trigger at 60% of tested capacity, then functional partitioning (separate databases for search index, sessions, analytics) before sharding orders by seller id. Release contention: trigger is lead time and squad-reported blocking, reviewed quarterly.
>
> **(d) Migration for payments.** Define the payments module's interface inside the monolith first. Expand: create the payments service and its database. Dual write via change data capture from the monolith's payment tables. Backfill history. Shadow-read every payment status from both, alert on mismatches. Route reads, then writes, through the new service behind a flag, 1% to 100%, with idempotency keys on every payment call. Contract: remove the monolith's payment tables after a full billing cycle with zero mismatches.
>
> **(e) Operational cost.** Two new services, each with pipeline, dashboards, alerts and on-call - roughly 5-10 engineer hours a week each in steady state, more in the first months - plus a second database for payments. Compare with the full proposal: perhaps 15-25 services and several shards, which by the same estimate would consume the equivalent of several full-time engineers in operations alone, on top of more than a year of migration.

## Quick revision {#quick-revision}

- A trade-off statement: chose A over B because [requirement or number]; cost is [downside], acceptable because [reason]; revisit when [measurable trigger].
- Compare only viable options (ones that meet the hard requirements), usually two or three, on criteria derived from the requirements. Put numbers on them; make soft judgments explicit with weights.
- Tail-latency amplification: a read that waits on n parallel lookups, each slow 1% of the time, is slow with probability 1 - 0.99^n (about 95% for n = 300).
- Residual risk = known weaknesses you accept. Each needs why it is accepted, impact, mitigation, a measurable and early revisit trigger, and an owner. Months until a metric grows from now to threshold = log(threshold / now) / log(monthly growth).
- Premature complexity: microservices add hops, partial failures, distributed data and per-service operations; serial chains multiply availability down. Sharding removes cross-shard transactions, joins and easy uniqueness, and resharding is a project. Use cheaper levers first.
- Stay evolvable: choose the future shard key now, enforce module boundaries, use events for side effects, use globally unique ids.
- Pushback is a probe (hold, with reasons), a new constraint (re-run the trade-off) or a real flaw (acknowledge and fix). Ask which, if unclear. Change only what the new fact affects.
- Total cost of ownership = infrastructure + people + one-off migration, over 1-3 years; people time often dominates; find the assumption the decision is most sensitive to.
- Migrate with expand, dual write (via outbox or CDC), backfill, shadow read and compare, gradual cut-over, contract. Deliberate most on decisions that are expensive to reverse.
- Record decisions in ADRs and watch their triggers.

## Key takeaways {#key-takeaways}

- Good design is choosing well for specific requirements; trade-off analysis makes the choice and its reasons visible.
- Numbers settle comparisons that adjectives cannot; weights make the remaining judgment explicit and open to challenge.
- Every design carries residual risk; naming it with measurable, early triggers turns weaknesses into a plan.
- Complexity is a cost paid on day one for a benefit that may never arrive; start simple, but keep the path to the complex design open.
- Under pushback, hold decisions that still fit the requirements, adapt the ones a new fact changes, and fix real flaws plainly.
- Ownership, migration and operational cost - mostly people's time and reversibility - belong in the trade-off from the start.
