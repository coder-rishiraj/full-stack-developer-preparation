---
summary: Reliability work needs numbers that match what users experience. This lesson teaches how to define Service Level Indicators (SLIs) that measure user happiness, set Service Level Objectives (SLOs) and read contractual SLAs, calculate availability and allowed downtime, turn an SLO into an error budget with burn-rate alerts and a release policy, monitor the four golden signals, and decide whether a service is ready for production.
difficulty: intermediate
minutes: 100
objectives:
  - Define availability and latency SLIs as good events over valid events, and compute them from request data
  - Set SLOs with a target and window for a user journey, and explain how they differ from SLAs and their credits
  - Calculate allowed downtime for a target and the composite availability of serial, parallel and fallback paths
  - Turn an SLO into an error budget, compute burn rates, and design multiwindow alerts and a release policy
  - Monitor latency, traffic, errors and saturation, and run a production readiness review with runbooks
---

## Introduction

"Is the service reliable?" sounds like a yes-or-no question, but every team that runs software in production discovers it is not. A service can be up while half its requests fail. It can answer every request correctly but take four seconds to do it. Its servers can be idle while users cannot log in because a dependency is down. And "reliable enough" depends on who is asking: a product manager who wants new features out, an engineer who wants a quiet on-call week, and a customer who is paying for a guarantee.

The framework in this lesson, developed and popularised by Google's Site Reliability Engineering (SRE) practice and now used widely, turns that vague question into numbers that everyone can agree on and act on:

- A **Service Level Indicator (SLI)** is a measurement of how the service is behaving from the user's point of view, such as the fraction of requests that succeed.
- A **Service Level Objective (SLO)** is the target for that measurement over a period, such as "99.9% of checkout requests succeed over 30 days".
- A **Service Level Agreement (SLA)** is a contract with customers that says what happens, usually a refund in service credits, if a promised level is missed.
- The **error budget** is the amount of failure the SLO allows, and it becomes the currency for deciding between shipping features and fixing reliability.

Around these sit the operational tools that make them real: **availability calculations** that say what a target means in minutes of downtime, the **four golden signals** that show what is happening right now, and a **production readiness review** that checks a service is measurable, alertable and recoverable before users depend on it.

## Before you start

- **Availability and its arithmetic** — nines, series and parallel composition, MTBF and MTTR. See [[d4-availability]] and [[d4-availability-math]].
- **Latency percentiles** — p50, p99, and why averages hide the tail. See [[d4-latency-percentiles]].
- **Failure containment and high availability** — the patterns SLOs are used to justify. See [[d7-failure-containment]] and [[d7-high-availability]].
- **Observability** — metrics, logs and traces, the data SLIs are computed from. See [[d9-observability]]. Helpful, not required.

## The intuition: a bus timetable

A city bus company cannot promise that every bus arrives exactly on time; traffic, weather and breakdowns make that impossible, and trying would cost a fortune. Instead it measures something passengers care about: the share of buses that arrive within two minutes of the timetable. That measurement is the **SLI**. The company sets itself a target, say 95% over each month; that is the **SLO**. The 5% of buses that may be late is the **error budget**: if the month is going well, the company can afford to close a lane for roadworks; if it has already used most of its lateness allowance by the 10th, roadworks wait. And if the city's contract with the company says "below 90% on time, the company pays a penalty", that is the **SLA**, deliberately set lower than the internal target so the company has a margin before it starts paying.

The analogy also shows the most common mistake. Measuring "buses in service" (the server is up) instead of "buses on time at the stop" (the user's request succeeded quickly) produces a number that looks fine while passengers wait in the rain. Good SLIs are measured as close to the user as possible.

```mermaid title="From measurement to decisions"
flowchart LR
  E["Request events"] --> SLI["SLI: good / valid"]
  SLI --> SLO["SLO: target over a window"]
  SLO --> EB["Error budget: 1 - target"]
  EB --> AL["Burn-rate alerts"]
  EB --> RP["Release policy"]
  SLO --> SLA["SLA: looser, with credits"]
```

Notice that everything on the right is derived from the SLI on the left. If the SLI measures the wrong thing, every decision downstream is wrong too.

## Service Level Indicators

An SLI is best written as a ratio:

`SLI = good events / valid events`

expressed as a percentage, where 100% means everything worked and 0% means nothing did. The ratio form has three advantages: every SLI reads the same way, it works at any traffic level, and it converts directly into an error budget.

Three words in that definition carry the design decisions. **Events** are the things you count: HTTP requests, messages processed, rows loaded, page views. **Valid** events are the ones that count at all; you exclude health-check probes, test traffic, and requests that were the client's fault (malformed requests returning 400) because they say nothing about your reliability. **Good** events are the ones that met the bar: a successful status code, an answer within a latency threshold, data that was fresh enough.

### Kinds of SLI

Different services need different SLIs. The common ones are:

| Service type | SLI | Good event means |
|---|---|---|
| Request/response (APIs, web pages) | Availability | Response was not a server error (not 5xx, no timeout) |
| Request/response | Latency | Response was good *and* faster than a threshold, e.g. 300 ms |
| Request/response | Quality | Response was complete, not degraded (served without a fallback) |
| Data pipeline | Freshness | Data the user sees is newer than a threshold, e.g. under 10 minutes old |
| Data pipeline | Correctness | Output records pass validation checks |
| Storage | Durability | Data written can be read back (measured by audits) |
| Batch jobs | Completion | Job finished by its deadline |

**Latency** is the one most often done badly. Averages hide the slow requests that users notice, and percentiles (p99) are awkward to combine across servers and time windows. The ratio form avoids both problems: instead of "p99 latency", count "requests faster than 300 ms" as good. That gives a number that adds up correctly across servers and turns into an error budget like any other. Pick the threshold from what users experience (a page that answers in 300 ms feels instant; one that takes 3 seconds feels broken), and if one threshold is not enough, use two SLIs, such as 90% under 100 ms and 99% under 500 ms.

### Where to measure

The closer to the user you measure, the truer the SLI, and the harder it is to collect:

- **Application or server logs and metrics**: easy and detailed, but blind to requests that never reached the server (a broken load balancer, a DNS failure).
- **Load balancer logs**: see every request that arrived at your edge, including ones the servers never answered. A common choice for API SLIs.
- **Client-side measurement** (real user monitoring in browsers and apps): sees what users really experience, including network time, but is noisy and includes problems you cannot fix (a user's bad Wi-Fi).
- **Synthetic probes**: scripted requests from outside, at a steady rate. They detect outages even when there is no traffic (at 3 a.m.), but they test only the paths you scripted.

Many teams use load-balancer or server data for the SLO and synthetic probes as a second signal for low-traffic periods.

### Computing SLIs from request data

The program generates an hour of checkout traffic (deterministically, from a seeded random generator) and computes both SLIs, then shows why the average is the wrong number to watch.

```js title="sli-from-requests.js"
// Compute SLIs from one hour of request records for a checkout API.
function mulberry32(seed) { // deterministic PRNG so the output is repeatable
  return function () {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(2026);
const log = [];
for (let i = 0; i < 100000; i++) {
  const r = rand();
  // Most requests take 40-120 ms; 2% hit a slow path of 400-2400 ms.
  const ms = r < 0.02 ? 400 + rand() * 2000 : 40 + rand() * 80;
  const roll = rand();
  const status = roll < 0.0008 ? 503 : roll < 0.0058 ? 400 : 200;   // 400s are client mistakes
  const synthetic = rand() < 0.01;                                    // health-check probes
  log.push({ ms, status, synthetic });
}
const valid = log.filter(r => !r.synthetic && r.status !== 400);     // what counts at all
const good = valid.filter(r => r.status < 500);
const fast = valid.filter(r => r.status < 500 && r.ms <= 300);
const pct = (a, b) => ((a / b) * 100).toFixed(3) + '%';
const sorted = valid.map(r => r.ms).sort((a, b) => a - b);
const p = q => Math.round(sorted[Math.ceil(q * sorted.length) - 1]);
const mean = Math.round(sorted.reduce((s, x) => s + x, 0) / sorted.length);
console.log(`valid events: ${valid.length} of ${log.length} records`);
console.log(`availability SLI (non-5xx / valid): ${pct(good.length, valid.length)}`);
console.log(`latency SLI (good and <= 300 ms / valid): ${pct(fast.length, valid.length)}`);
console.log(`mean ${mean} ms, p50 ${p(0.5)} ms, p99 ${p(0.99)} ms`);
```

```output
valid events: 98545 of 100000 records
availability SLI (non-5xx / valid): 99.908%
latency SLI (good and <= 300 ms / valid): 97.863%
mean 107 ms, p50 81 ms, p99 1400 ms
```

About 1.5% of records are not valid (probes and client errors) and are excluded. Of the valid ones, 99.908% did not fail with a server error, but only 97.863% were both successful and fast. The mean latency of 107 ms looks healthy; the p99 of 1,400 ms shows that 1 request in 100 is painfully slow, and the latency SLI captures exactly that population. If this team's SLO were "99% of requests good and under 300 ms", the availability number would say all is well while the latency SLI would show the SLO being missed.

```quiz
Q: A team measures availability as "fraction of minutes in which the health-check endpoint returned 200". During an incident, 30% of checkout requests fail for two hours, but the health check keeps returning 200. What does their SLI show, and what should they measure instead?
- [ ] It shows the incident correctly, because the health check runs every minute
- [x] It shows 100%; they should count good checkout requests over valid checkout requests, measured at the load balancer or server
- [ ] It shows 70%, because 30% of requests failed
- [ ] It shows 0% for those two hours, because some requests failed
> The health endpoint tests whether a process answers, not whether checkout works, so it stays green while users fail. A request-based SLI counts real user requests: during those two hours it would show 70% good, and the incident would consume budget and fire alerts. Health checks are for load balancers deciding where to route, not for measuring user experience.
```

## Service-Level Objectives {#d7-slo}

A **Service Level Objective (SLO)** is a target value for an SLI over a time window: "99.9% of valid checkout requests are good, measured over a rolling 30 days". It is internal: the team sets it, owns it, and uses it to decide what to work on. It is the line between "reliable enough" and "not reliable enough", and its most important property is that it is **less than 100%**.

### Why not 100%

Users cannot tell the difference between 100% and 99.99%, because their own phone, Wi-Fi, ISP and browser fail more often than that. Each additional nine costs much more than the last: more redundancy, more regions, slower and more careful releases. And a target of 100% leaves no room for any change at all, since every deploy carries some risk. A good SLO is set at the level where users are happy and further reliability would not be noticed, so that the remaining capacity for risk can be spent on shipping features.

### Choosing the target and window

**Start from users and history.** Look at what the SLI has been over the past few months, and at when users complained. If checkout has been at 99.95% and nobody complained at 99.9%, a 99.9% SLO is realistic and meaningful. Setting a target the service has never met turns the SLO into a permanent red light that everyone learns to ignore; setting one it always beats by miles means it never informs a decision.

**One SLO per critical user journey, not per endpoint.** "Search returns results", "checkout completes", "a sent message is delivered" are journeys. A dozen well-chosen SLOs for a product is plenty; hundreds create noise.

**Window.** Rolling windows (the last 28 or 30 days, re-evaluated continuously) are standard for operations, because they do not reset suddenly on the 1st of the month and they treat a bad day the same whichever day it falls on. Calendar windows (this month, this quarter) match business reporting and SLAs. A 28-day window has the advantage of always containing the same number of each weekday.

**Write the SLO down fully**: the SLI definition (what counts as valid and good, where it is measured), the target, the window, and the owner. A typical entry:

> Checkout availability: proportion of valid `POST /checkout` requests, measured at the load balancer, that return a non-5xx status within 2 s. Target 99.9% over a rolling 30 days. Excludes requests with 4xx status and synthetic probes. Owner: payments team.

### Review

SLOs are reviewed, typically quarterly. If the SLO is always met easily and users still complain, it is measuring the wrong thing or is too loose. If it is missed constantly and users are content, it is too tight. Change the target deliberately, never quietly during an incident to make the numbers look better.

```quiz
Q: A search service has had 99.97% of requests under 400 ms for the past six months with no user complaints. Users complained loudly during one week when it fell to 99.6%. Which SLO is best?
- [ ] 100% under 400 ms, because users deserve perfection
- [ ] 99.97% under 400 ms, matching current performance
- [x] Around 99.9% under 400 ms over 30 days, between what users tolerate and what the service achieves
- [ ] 99% under 400 ms, so the team never breaches it
> 100% is unachievable and leaves no room for change. Matching current performance exactly (99.97%) means any small regression breaches it, though users would not notice. 99% is below the level that caused complaints, so it would stay green while users suffer. 99.9% sits between the level users disliked and the level achieved, leaving a budget for risk while still catching real problems.
```

## Service-Level Agreements {#d7-sla}

A **Service Level Agreement (SLA)** is a contract between a provider and its customers that states a level of service and the consequences of missing it. Where an SLO is an internal goal that triggers engineering action, an SLA is an external promise that triggers a financial or legal one, almost always **service credits**: a percentage of the monthly bill refunded when the measured level falls below the promise.

### What an SLA defines

Reading or writing an SLA means checking each of these, because each can change what the headline number means:

- **The metric and how it is measured.** "Monthly uptime percentage" might be the share of minutes with no outage, or the share of successful requests, measured by the provider's own systems.
- **Scope.** Which products, regions, API endpoints and plan tiers are covered. A free tier usually has no SLA.
- **The period.** Usually a calendar month.
- **Exclusions.** Scheduled maintenance (often with a notice requirement), failures caused by the customer, force majeure, beta features, and problems outside the provider's network.
- **Remedies.** A tiered credit schedule, for example 10% of the monthly fee below 99.9%, 25% below 99%, more below 95%. Credits are usually capped and usually the customer's only remedy.
- **The claim process.** Many SLAs pay only if the customer files a claim within a deadline, with evidence.

### Relationship to SLOs

The SLA must be **looser than the internal SLO**, so that the team gets alerts and stops risky changes well before customers are owed anything. A team promising 99.9% in its SLA might set an internal SLO of 99.95%. And the SLA must be **backed by measurement**: if you cannot compute the SLI that the SLA refers to, you cannot know whether you owe credits, and customers will measure it for you.

| | SLI | SLO | SLA |
|---|---|---|---|
| What it is | A measurement | A target for the measurement | A contract about a target |
| Audience | Engineers | Engineering and product | Customers, sales, legal |
| Consequence of missing it | None by itself | Change priorities, slow releases | Credits or penalties |
| Typical strictness | Not applicable | Tighter | Looser |
| Changes | When measurement improves | Reviewed quarterly | Versioned, negotiated |

A subtle risk is **moral hazard**: if credits are cheap relative to the cost of fixing reliability, a business may rationally pay credits instead of fixing problems. SLAs therefore protect customers only partly; customers who need more typically negotiate higher credits or termination rights. When you depend on a third party, its SLA tells you what it will refund, not what availability you will actually get, so design for its failures anyway.

```quiz
Q: A SaaS company's SLA promises 99.9% monthly availability with credits. Its internal SLO is also 99.9%. What is the main problem?
- [ ] None; the SLO and SLA should match so that engineers and customers see the same number
- [x] The team gets no warning margin: by the time the SLO is breached, credits are already owed
- [ ] The SLO should be looser than the SLA so engineers are not paged too often
- [ ] SLAs should be measured in latency, not availability
> The internal SLO exists to trigger action before the contractual line is crossed. Setting it equal to the SLA means burn-rate alerts and release freezes start only when customers are already entitled to credits. A tighter internal SLO, such as 99.95%, gives a buffer. A looser SLO than the SLA would mean breaching the contract while the team believes all is well.
```

## Availability Calculations {#d7-availability-calc}

**Availability calculations** translate between targets, downtime and architecture: what a percentage allows in minutes, how much failure a month's traffic may include, and what availability a design can achieve from the availability of its parts.

### What a target allows

```js title="allowed-downtime.js"
// Allowed downtime for common availability targets.
const fmt = minutes => {
  if (minutes >= 60 * 24) return (minutes / 60 / 24).toFixed(2) + ' days';
  if (minutes >= 60) return (minutes / 60).toFixed(2) + ' h';
  if (minutes >= 1) return minutes.toFixed(1) + ' min';
  return (minutes * 60).toFixed(1) + ' s';
};
const periods = { year: 365.25 * 24 * 60, '30 days': 30 * 24 * 60, week: 7 * 24 * 60 };
console.log('target      per year      per 30 days   per week');
for (const target of [99, 99.5, 99.9, 99.95, 99.99, 99.999]) {
  const cells = Object.values(periods).map(m => fmt(m * (1 - target / 100)).padEnd(13));
  console.log(`${(target + '%').padEnd(10)}  ${cells.join(' ')}`);
}
```

```output
target      per year      per 30 days   per week
99%         3.65 days     7.20 h        1.68 h       
99.5%       1.83 days     3.60 h        50.4 min     
99.9%       8.77 h        43.2 min      10.1 min     
99.95%      4.38 h        21.6 min      5.0 min      
99.99%      52.6 min      4.3 min       1.0 min      
99.999%     5.3 min       25.9 s        6.0 s        
```

The table is worth knowing roughly by heart. "Three nines" (99.9%) allows about 43 minutes a month, which is time for one modest incident. "Four nines" (99.99%) allows about 4 minutes a month, which is less than the time it takes a person to be paged, open a laptop and log in; meeting it requires automated detection and recovery. "Five nines" allows about 26 seconds a month and is rarely achieved by a whole service; it is more often a property of carefully engineered components. A useful rule of thumb is that **each additional nine costs roughly ten times more effort**: the failures you must now prevent are ten times rarer, so they are stranger and harder to find.

### Time-based or request-based

**Time-based availability** counts minutes: the fraction of minutes in which the service was "up". It is easy to explain and is what many SLAs use, but it needs a rule for what "up" means in a minute when 30% of requests failed. **Request-based availability** counts events: good requests over valid requests. It handles partial failure naturally (a minute with 30% failures costs exactly 30% of that minute's requests) and weights busy hours more than quiet ones, which matches how many users were affected. For SLOs, request-based is usually better. Its weakness is low-traffic services, where a handful of failed requests swing the ratio; there, synthetic probes or longer windows help.

In request terms, the budget for a month is `(1 - SLO) x valid requests`. At 99.95% and 100 million requests a month, that is 50,000 failed requests.

### Composite availability

The rules from [[d4-availability-math]] apply: components the request needs all of are in **series**, and their availabilities multiply; independent copies where any one is enough are in **parallel**, and their unavailabilities multiply. A third case matters for SLOs: a dependency with a **fallback**. If the call fails and the fallback succeeds, the request is still good, so the effective availability is `A_dep + (1 - A_dep) x A_fallback`.

```js title="composite-availability.js"
// End-to-end availability of a checkout request, assuming independent failures.
const serial = (...a) => a.reduce((p, x) => p * x, 1);
const parallel = (...a) => 1 - a.reduce((p, x) => p * (1 - x), 1);
const show = (label, a) => console.log(`${label.padEnd(46)} ${(a * 100).toFixed(3)}%`);

const lb = 0.9999, app = 0.9995, db = 0.9995, tax = 0.995;
show('LB -> app -> db -> tax, all required', serial(lb, app, db, tax));
show('same, tax from two independent providers', serial(lb, app, db, parallel(tax, tax)));
// Fallback: when tax is down, use a cached rate table (available 99.99% of the time).
const taxOrFallback = tax + (1 - tax) * 0.9999;
show('same, tax with cached-rate fallback', serial(lb, app, db, taxOrFallback));
```

```output
LB -> app -> db -> tax, all required           99.391%
same, tax from two independent providers       99.888%
same, tax with cached-rate fallback            99.890%
```

A checkout that needs a 99.5% tax service in series cannot beat about 99.4%, below even the database. Adding a second independent provider, or a fallback to a cached rate table, raises the path to about 99.89%. This corrects a common statement that "you can never be more available than your dependencies". That is true only for dependencies in series with no alternative. With redundancy, caching, fallbacks or asynchronous processing (accept the order, compute tax later), a service can be considerably more available than any single dependency. The calculations assume independent failures; correlated failures (both tax providers reach the internet through the same failed network path) make the real number lower, so treat them as upper bounds.

```quiz
Q: A service has an SLO of 99.95% over 30 days and serves 2,000 requests per second on average. How many failed requests does its monthly error budget allow, and how long would a total outage take to spend it?
- [ ] 2,592 requests; about 1 second
- [x] About 2.6 million requests; about 21.6 minutes
- [ ] About 5.2 million requests; about 43.2 minutes
- [ ] About 259,000 requests; about 2 minutes
> 30 days is 2,592,000 seconds, so 2,000 requests per second gives about 5.18 billion requests. 0.05% of that is about 2.59 million failed requests. A total outage fails 2,000 requests per second, so it spends the budget in 2.59 million / 2,000 = 1,296 seconds, about 21.6 minutes, which matches the downtime table for 99.95% over 30 days.
```

## Error Budgets & Release Policy {#d7-error-budgets}

An **error budget** is the amount of unreliability an SLO allows over its window: `1 - SLO`. With a 99.9% SLO, the budget is 0.1% of valid events, or about 43 minutes of full outage in 30 days. The idea that makes SLOs useful is treating that budget as something to **spend**: on risky launches, experiments, migrations, and the ordinary failures of a changing system. While budget remains, the team ships; when it runs out, the team shifts to reliability work. That turns the old argument between "move fast" and "keep it stable" into a rule both sides agreed in advance.

### Burn rate

**Burn rate** is how fast the budget is being spent relative to the rate that would use exactly all of it by the end of the window:

`burn rate = observed error rate / (1 - SLO)`

With a 99.9% SLO, an error rate of 0.1% is a burn rate of 1 (the budget lasts exactly 30 days), 1% is a burn rate of 10 (it lasts 3 days), and 100% is a burn rate of 1,000 (it lasts about 43 minutes). Burn rate is the right thing to alert on, because it says how urgent a problem is in terms of the objective: a 0.2% error rate is a minor nuisance for a 99% SLO and an emergency for a 99.99% one.

### Alerting on burn rate

Two naive alerts both fail. "Alert when the error rate exceeds the budget rate" (burn rate above 1) fires on every small blip. "Alert when the 30-day SLO is breached" fires when it is too late to do anything. The approach described in Google's *SRE Workbook*, **multiwindow, multi-burn-rate alerting**, pages a human only when a significant fraction of the budget is being spent quickly, and confirms it with a short window so the alert stops soon after the problem does. A common configuration for a 30-day SLO:

| Severity | Long window | Short window | Burn rate | Budget spent if it lasts the long window |
|---|---|---|---|---|
| Page | 1 hour | 5 minutes | 14.4 | 2% |
| Page | 6 hours | 30 minutes | 6 | 5% |
| Ticket | 3 days | 6 hours | 1 | 10% |

The burn rate in each row is the one at which the long window spends that share of the budget: 2% of 30 days is 14.4 hours, and spending it in 1 hour means burning 14.4 times faster than sustainable. The simulation runs the first row over three hours in which a bad deploy causes 3% errors for 40 minutes before it is rolled back.

```js title="burn-rate-alert.js"
// Error-budget burn-rate alerting for a 99.9% SLO over 30 days.
// Burn rate = observed error rate / allowed error rate (0.1%). A burn rate of 1 spends
// the whole budget in exactly 30 days; 14.4 spends 2% of it in one hour.
const SLO = 0.999, BUDGET = 1 - SLO;
// Error rate for each 5-minute interval over 3 hours: quiet, a bad deploy, then a rollback.
const errorRate = [];
for (let i = 0; i < 36; i++) {
  if (i >= 12 && i < 20) errorRate.push(0.03);   // 3% errors for 40 minutes
  else errorRate.push(0.0004);                   // normal: 0.04%
}
const avg = (from, to) => {
  const xs = errorRate.slice(Math.max(0, from), to);
  return xs.reduce((s, x) => s + x, 0) / xs.length;
};
let spent = 0;                                   // fraction of the 30-day budget used
for (let i = 0; i < errorRate.length; i++) {
  spent += (errorRate[i] / BUDGET) * (5 / (30 * 24 * 60));
  const burn1h = avg(i - 11, i + 1) / BUDGET;    // last 12 intervals = 1 hour
  const burn5m = errorRate[i] / BUDGET;          // last interval = 5 minutes
  const page = burn1h >= 14.4 && burn5m >= 14.4; // both windows must agree
  if (i % 3 === 2 || page) {
    const t = `${Math.floor((i + 1) * 5 / 60)}:${String(((i + 1) * 5) % 60).padStart(2, '0')}`;
    console.log(`t=${t}  burn 1h=${burn1h.toFixed(1).padStart(5)}  5m=${burn5m.toFixed(1).padStart(5)}` +
      `  budget used ${(spent * 100).toFixed(2).padStart(5)}%${page ? '  PAGE' : ''}`);
  }
}
```

```output
t=0:15  burn 1h=  0.4  5m=  0.4  budget used  0.01%
t=0:30  burn 1h=  0.4  5m=  0.4  budget used  0.03%
t=0:45  burn 1h=  0.4  5m=  0.4  budget used  0.04%
t=1:00  burn 1h=  0.4  5m=  0.4  budget used  0.06%
t=1:15  burn 1h=  7.8  5m= 30.0  budget used  1.10%
t=1:30  burn 1h= 15.2  5m= 30.0  budget used  2.14%  PAGE
t=1:35  burn 1h= 17.7  5m= 30.0  budget used  2.49%  PAGE
t=1:40  burn 1h= 20.1  5m= 30.0  budget used  2.83%  PAGE
t=1:45  burn 1h= 20.1  5m=  0.4  budget used  2.84%
t=2:00  burn 1h= 20.1  5m=  0.4  budget used  2.85%
t=2:15  burn 1h= 12.7  5m=  0.4  budget used  2.87%
t=2:30  burn 1h=  5.3  5m=  0.4  budget used  2.88%
t=2:45  burn 1h=  0.4  5m=  0.4  budget used  2.89%
t=3:00  burn 1h=  0.4  5m=  0.4  budget used  2.91%
```

Read the columns together. When the deploy starts (after 1:00), the 5-minute burn rate jumps to 30 at once, but the 1-hour rate climbs gradually, so the page fires at 1:30, after half an hour at 30 times the sustainable rate, when about 2% of the month's budget is gone. That delay is the price of not paging on blips; the 6-hour, burn-rate-6 row and a faster-reacting dashboard cover the rest. When the rollback lands at 1:40, the 5-minute rate drops immediately and the page stops at 1:45, even though the 1-hour rate stays above 14.4 until after 2:00. Without the short window, the alert would keep firing for twenty minutes after the problem was fixed. The incident cost about 2.8% of the month's budget: noticeable, and well within what the policy allows.

### The release policy

An error budget changes behaviour only if the team agrees in advance what happens when it is spent. A typical **error budget policy**, signed by engineering and product leadership, says:

- While the service is within its SLO over the window, releases proceed normally.
- If a single incident consumes more than a set share of the budget (say 20%), it gets a postmortem with prioritised action items.
- If the budget is exhausted, feature releases stop for that service, except urgent security and bug fixes, until the service is back within its SLO; the team's work moves to reliability.
- If the budget is exhausted because of a dependency or an event outside the team's control, the policy says who decides whether the freeze applies.
- Disagreements go to a named person (often the CTO or a VP), not to whoever argues loudest.

The policy also works in the other direction. A service that consistently ends the window with most of its budget unspent is probably being too cautious: releases could be faster, or the SLO is looser than users need, or engineers are spending effort on reliability that users will not notice.

```quiz
Q: A service has a 99.9% SLO over 30 days. It is currently failing 0.5% of requests. What is the burn rate, and how long until the whole budget is gone if nothing changes?
- [ ] Burn rate 0.5; about 60 days
- [x] Burn rate 5; about 6 days
- [ ] Burn rate 50; about 14 hours
- [ ] Burn rate 5; about 6 hours
> Burn rate = 0.5% / 0.1% = 5. A burn rate of 1 lasts the full 30 days, so a burn rate of 5 exhausts the budget in 30 / 5 = 6 days (assuming it started full). That is too slow for the 1-hour page at 14.4, but it would trigger the 6-hour, burn-rate-6 alert if it rose slightly, and certainly the 3-day ticket.
```

## Latency, Traffic, Errors & Saturation {#d7-golden-signals}

The **four golden signals** are a short list, from Google's *Site Reliability Engineering* book, of the measurements that best describe the health of a user-facing system. If you can monitor only four things, monitor these. SLIs tell you whether users are happy over a window; the golden signals tell you what is happening right now and point toward why.

**Latency** is how long requests take. Measure it as a distribution (p50, p95, p99, p99.9), not an average, and **separate successful and failed requests**: an error that returns in 1 ms makes average latency look better while users are failing, and a timeout that takes 30 seconds makes it look worse for a different reason. Latency is often the earliest warning of trouble, because systems slow down before they fail.

**Traffic** is the demand on the system: requests per second for an API, concurrent sessions for a streaming service, messages per second for a queue, transactions per second for a database. It is the context for everything else: errors at 10 requests per second mean something different from errors at 10,000. A sudden drop in traffic is itself an alarm, because it often means users cannot reach you at all.

**Errors** is the rate of failed requests. Count three kinds: **explicit** failures (HTTP 5xx, exceptions), **implicit** failures (a 200 response with the wrong content, or an empty result that should not be empty), and **policy** failures (a response that succeeded but took longer than your latency objective, so you count it as bad). Implicit failures are the hardest to detect and the most damaging; they need content checks or synthetic probes that verify answers.

**Saturation** is how full the system is: the fraction of its most constrained resource in use, such as CPU, memory, disk I/O, connection pool, thread pool or queue depth. It is the **leading** signal of the four, because latency and errors rise sharply as a resource approaches full ([[d4-queueing-saturation]]). Measure it against the resource that limits you, which is often not CPU: a service can be at 30% CPU and out of database connections.

### Related methods

Two other checklists are widely used and fit with the golden signals. The **RED method** (Rate, Errors, Duration), proposed by Tom Wilkie for request-driven services, is the golden signals without saturation and is a good default dashboard for every microservice. The **USE method** (Utilisation, Saturation, Errors), from Brendan Gregg, is for resources rather than services: for every CPU, disk, network link and pool, check how busy it is, how much work is queued, and whether it reports errors. A common practice is RED for each service and USE for the machines and pools underneath.

### Symptoms and causes

A key principle for alerting: **page on symptoms, investigate with causes**. Symptoms are what users feel: the SLO burning, error rates and latency rising. Causes are internal: high CPU, a full disk, a slow replica. Paging on causes produces noise (CPU at 90% for an hour may harm nobody) and misses unknown causes; paging on symptoms catches any problem that matters to users, whatever the cause. Cause-based signals belong on dashboards and in lower-urgency tickets, with one exception: saturation alerts for resources that will cause an outage soon and predictably, such as "disk will be full in 4 hours".

```mermaid title="Golden signals on one service, and what they point to"
flowchart LR
  T["Traffic up 3x"] --> S["Saturation: DB pool 100%"]
  S --> L["Latency p99 up"]
  L --> E["Errors: timeouts"]
  E --> SLO["SLO burn alert pages"]
```

Notice the order: traffic and saturation change first, latency follows, and errors come last. Alerts that page come from the right-hand end (symptoms); dashboards that explain the page show the left-hand end (causes).

```quiz
Q: A dashboard shows average latency falling from 120 ms to 40 ms while traffic is flat. What is the most likely explanation, and which signal confirms it?
- [ ] An optimisation was deployed; latency confirms it
- [x] Requests are failing fast; the error rate will have jumped
- [ ] Traffic has shifted to a cache; saturation confirms it
- [ ] The latency metric is broken; traffic confirms it
> When a dependency fails and requests return errors in a few milliseconds, average latency drops because fast failures are mixed in with successes. That is why latency should be measured separately for successful and failed requests, and why errors must be watched alongside it. An optimisation is possible, but a sudden drop with flat traffic is a classic sign of fast failures.
```

## Production Readiness Review & Runbooks {#d7-production-readiness}

A **production readiness review (PRR)** is a structured check, done before a service launches or before an SRE or platform team agrees to support it, that the service can be operated safely: that its reliability is measured, its failures are detected and handled, and the people on call know what to do. A **runbook** (or playbook) is a written procedure for a specific operational situation, usually linked from the alert that triggers it.

### What a review covers

A PRR is usually a checklist plus a conversation. The checklist varies by organisation; the common areas are:

| Area | Questions the review asks |
|---|---|
| SLOs | Are SLIs defined for the critical journeys, measured, and on a dashboard? Is there an error budget policy? |
| Monitoring and alerting | Are golden signals collected? Do burn-rate alerts page the right rotation? Does every paging alert link to a runbook? |
| Architecture and dependencies | Is there a current diagram? What happens when each dependency is slow or down? Are timeouts, retries and breakers configured ([[d7-failure-containment]])? |
| Capacity | What is peak load, and has the service been load-tested beyond it? Is there headroom to lose a zone? How does it scale? |
| Failure handling | Are single points of failure removed or accepted in writing ([[d7-spof]])? Has failover been tested? |
| Data | Are backups taken, and has a restore been tested? Are RTO and RPO defined ([[d7-rto-rpo]])? |
| Change management | Can a release be rolled back in minutes? Are deploys gradual (canary, one zone at a time)? Are feature flags available for risky features? |
| Security | Secrets managed, access reviewed, dependencies scanned, data classified? |
| On-call | Is there a rotation with enough people? Do on-call engineers have access and training? |
| Documentation | Is there a service overview, an ownership record, and runbooks? |

The review produces a list of gaps, each with an owner and a date, and a decision: launch, launch with accepted risks, or fix first. Its real value is less the checklist than the conversation, in which the team explains how the service fails and reviewers find the questions nobody had asked.

### Runbooks

A good runbook is written for an engineer who is woken at 3 a.m., did not build the service, and needs to act in minutes. It has a fixed shape:

```text title="runbook-checkout-error-budget-burn.md"
Alert: CheckoutAvailabilityFastBurn (1h burn > 14.4 and 5m burn > 14.4)
Impact: customers cannot complete purchases; revenue loss about $X per minute.
Dashboards: checkout overview, payments dependency, deploy history.

1. Check deploy history. A deploy in the last 2 hours?
   -> Roll it back: `deploy rollback checkout --to previous`. Watch 5m burn for 10 minutes.
2. Check the payments dependency panel. Provider error rate above 5%?
   -> Switch to the secondary provider: set flag `payments.provider=secondary`.
3. Check database saturation (connections, CPU, replication lag).
   -> If the pool is exhausted, follow runbook "checkout-db-pool".
4. None of the above?
   -> Escalate to the checkout secondary on-call and open an incident channel.

After mitigation: post a status-page update, note the timeline, open a postmortem
if more than 20% of the monthly budget was consumed.
```

The structure matters more than the details: what the alert means for users, where to look, a short decision tree with the **mitigation** first (roll back, fail over, switch provider, shed load), escalation, and what to do afterwards. Mitigation before diagnosis is the key habit: stop the user impact, then find the cause. Runbooks go stale quickly, so update them after every incident that used them, and test them in game days. Steps that are identical every time are candidates for automation, with the runbook documenting when to use the automation.

```quiz
Q: A team launches a service whose only alert is "CPU above 90% for 5 minutes". Which review finding is most important?
- [ ] CPU alerts should use 95% instead of 90%
- [x] There are no symptom-based alerts: user-facing failures that do not raise CPU (a broken dependency, bad responses) would go unnoticed, so add SLO burn-rate alerts linked to runbooks
- [ ] The service needs more servers so CPU stays lower
- [ ] Alerts should be emailed instead of paged
> CPU is a cause-level signal; it fires when users may be fine and stays silent for most failures that hurt users, such as a dependency outage that makes requests fail quickly with low CPU. SLO-based burn-rate alerts page on what users experience, whatever the cause, and each should link to a runbook. Tuning the CPU threshold or adding servers does not fix the blind spot.
```

## Worked example: SLOs for a food-delivery app

To see the pieces together, take a food-delivery app with 3 million orders a day, about 35 orders per second on average and 150 at the dinner peak.

1. **Journeys.** Browse restaurants, place an order, track the courier. Place-an-order is the critical one: every failure is lost revenue.
2. **SLIs.** Order placement availability: valid `POST /orders` requests at the load balancer that return non-5xx within 3 s. Order placement latency: those that complete within 800 ms. Tracking freshness: courier positions on the map no older than 30 s.
3. **SLOs.** Availability 99.95% over 28 days; latency 99% under 800 ms; freshness 99% of map views with a position under 30 s old.
4. **Budget arithmetic.** 3 million orders a day x 28 days = 84 million order requests; 0.05% is 42,000 failed orders allowed per 28 days, about 20 minutes of full outage at average traffic, but only about 5 minutes at the 150-per-second peak. Dinner-time incidents spend budget four times faster, which is why fast-burn alerts matter most then.
5. **SLA.** For restaurant partners, a contractual 99.9% monthly availability of the order-receiving tablet API, with credits, looser than the internal 99.95%.
6. **Alerts.** Page at 1-hour burn 14.4 (confirmed by 5 minutes) and 6-hour burn 6 (confirmed by 30 minutes); ticket at 3-day burn 1. Dashboards with RED per service and USE for databases and queues.
7. **Policy.** Freeze non-urgent order-service releases when the 28-day budget is exhausted; postmortem for any incident above 20% of budget.

## In real systems

Google's SRE books introduced much of this vocabulary, and the practice has since spread across the industry. Observability tools (Prometheus with recording rules, Datadog, Grafana, New Relic, cloud-native monitoring services) offer SLO objects that compute SLIs, budgets and burn-rate alerts from metrics. Cloud providers publish SLAs for their services with tiered credits, and their customers set internal SLOs above the levels their own SLAs promise.

Mature organisations attach an SLO document to every important service, review it quarterly, and include error-budget status in planning: a team whose budget is exhausted gets its roadmap adjusted. Production readiness reviews are a gate in launch processes, especially where a central SRE or platform team takes on operational support. The common failure in practice is **SLO theatre**: dashboards with SLOs that no decision ever depends on. The cure is the error budget policy, which gives the numbers consequences.

## Trade-offs and alternatives

| Choice | Precision | Cost and effort | Failure behaviour | Choose it when |
|---|---|---|---|---|
| Request-based SLI | High; weights by traffic; handles partial failure | Needs per-request data | Noisy at very low traffic | Most APIs and web services |
| Time-based SLI | Lower; needs a rule for partial outages | Simple probes | Misses partial failures | SLAs that must be simple to explain; very low-traffic services |
| Server-side measurement | Misses failures before the server | Cheap | Blind to edge and network failures | Default, combined with probes |
| Client-side measurement | Closest to users | Noisy, harder to collect | Includes problems you cannot fix | Consumer apps where client experience dominates |
| Tight SLO (more nines) | Catches small regressions | Much more engineering and slower releases | Frequent freezes if unrealistic | Payments, core platforms |
| Loose SLO | Fewer interruptions | Cheap | Misses real user pain | Internal tools, early products |
| Burn-rate alerts | Pages on significant budget spend only | Some setup | Small delay before paging | Default for SLO alerting |
| Threshold alerts on causes | Early hints | Cheap | Noisy, blind to unknown causes | Dashboards and tickets, plus predictable saturation |

## Common mistakes

- **SLIs on server health instead of user outcomes.** CPU, health checks and "process up" stay green during user-facing failures. Fix: good-over-valid ratios on real user requests.
- **Average latency.** Hides the slow tail. Fix: threshold-based latency SLIs and percentile dashboards, with failures separated.
- **100% targets.** Unachievable and blocks all change. Fix: a target users would not notice exceeding.
- **SLO equal to SLA.** No warning margin. Fix: internal SLO tighter than the SLA.
- **Too many SLOs.** Alert fatigue and no clear priorities. Fix: a few per critical journey.
- **No error budget policy.** SLOs become decoration. Fix: a signed policy with release consequences.
- **Paging on causes.** Noise, and silence for unknown failure modes. Fix: page on burn rate; keep causes on dashboards.
- **Single-window alerts.** Either too slow or too noisy, and slow to clear. Fix: multiwindow, multi-burn-rate alerts.
- **Claiming you cannot exceed a dependency's availability.** True only in series without alternatives. Fix: count fallbacks, redundancy and asynchronous paths in the calculation.
- **Runbooks that diagnose before mitigating, or are never updated.** Fix: mitigation first, update after every use, test in game days.

## Interview perspective

SLOs come up in two kinds of interview: system design ("what are your non-functional requirements?", "how would you know this design is working?") and SRE or senior backend interviews, where you may be asked to define SLIs for a service or design its alerting.

> [!INTERVIEW] What a strong answer sounds like
> "For checkout I'd define two SLIs at the load balancer: availability, valid requests that don't return 5xx, and latency, good requests under 500 ms. SLOs of 99.95% and 99% over 28 days. The SLA to merchants would be 99.9% monthly, looser than the SLO. With 100 million requests a month, the availability budget is 50,000 failed requests. I'd alert with multiwindow burn rates: page at 14.4 over an hour confirmed over 5 minutes, and at 6 over 6 hours confirmed over 30 minutes; ticket at 1 over 3 days. Dashboards show RED per service and USE for databases. If the budget runs out, feature deploys stop until we're back within the SLO."

Questions to be ready for:

- **"What's the difference between an SLI, an SLO and an SLA?"** Measurement, target, contract; audience and consequences; SLO tighter than SLA.
- **"How much downtime does 99.9% allow?"** About 43 minutes in 30 days, 8.8 hours a year; and four nines is about 4 minutes a month.
- **"What SLIs would you choose for this system?"** Per journey, good over valid, latency by threshold, freshness for pipelines; where measured.
- **"How would you alert on an SLO?"** Burn rate, multiwindow, why not a static error threshold.
- **"What is an error budget for?"** Balancing velocity and reliability, with a policy.
- **"What availability can this architecture achieve?"** Series, parallel and fallback arithmetic; independence caveat.

Follow-ups interviewers push on: "Your service has 10 requests a minute at night; how do you make the SLI meaningful?" (synthetic probes, longer windows, minimum-event thresholds for alerts), "How do you handle a dependency that eats your budget?" (policy says who decides; add fallbacks; consider its SLO in yours), "Why is your SLO not 100%?". Mistakes that cost candidates: confusing SLO and SLA, measuring averages, picking SLIs that do not reflect users, and quoting nines without knowing what they mean in minutes.

## Practice

### Easy: define the SLIs

For each service, propose one SLI as good events over valid events, and say where you would measure it: (a) a public REST API for currency conversion; (b) a nightly job that loads sales data into a warehouse by 06:00; (c) a news feed that should show stories published in the last few minutes; (d) a photo storage service.

> [!HINT] Hint
> Ask what a user would complain about for each service, and what event you can count.

> [!HINT] Solution
> (a) Valid API requests (excluding 4xx and probes) at the load balancer that return non-5xx within 300 ms; possibly two SLIs, availability and latency. (b) Completion: the fraction of days on which the load finished successfully by 06:00, measured from the job scheduler's records; with only 30 events a month, the SLO will be like "at least 29 of 30 days". (c) Freshness: the fraction of feed requests where the newest story shown is less than, say, 5 minutes older than the newest published story, measured by the feed service or by a probe that publishes a test story and checks when it appears. (d) Durability and availability: the fraction of read requests that return the stored photo successfully, plus a durability audit (the fraction of sampled stored objects that can be read back with the correct checksum).

### Medium: budgets and burn

An API has an SLO of 99.9% over 30 days and serves 500 requests per second on average. (a) What is the monthly error budget in requests and in minutes of full outage? (b) On day 10, a two-hour incident fails 5% of requests. What burn rate was that, and what fraction of the budget did it use? (c) Would a 1-hour burn-rate-14.4 alert with a 5-minute confirmation window have paged?

> [!HINT] Hint
> Budget requests = 0.001 x requests in 30 days. Burn rate = error rate / 0.001. Budget used = burn rate x incident duration / window length.

> [!HINT] Solution
> (a) 500 x 2,592,000 = 1.296 billion requests; 0.1% is about 1.3 million failed requests, or 43.2 minutes of full outage. (b) Burn rate = 5% / 0.1% = 50. Used: 50 x 2 hours / 720 hours = about 13.9% of the budget (check: 5% of 500 x 7,200 s = 180,000 failed requests, which is 13.9% of 1.296 million). (c) Yes. After about 18 minutes at burn rate 50, the 1-hour average passes 14.4 (50 x 18/60 = 15, ignoring the small background rate), and the 5-minute rate is 50, so it pages about 18 minutes into the incident.

### Hard: design the reliability framework for a ride-hailing service

A ride-hailing company has journeys "request a ride", "driver accepts", "track the car", and "pay at the end". Traffic: 20 million rides a day, with peaks at 3x average. The payment step uses an external processor with a 99.9% SLA. Design SLIs and SLOs for the four journeys, an SLA for corporate customers, the alerting, an error budget policy, and the key items in a production readiness review. Check that the payment SLO is achievable given the processor's SLA.

> [!HINT] Hint
> Payment does not have to happen synchronously at the end of the ride. Count the fallback in the availability calculation.

> [!HINT] Solution
> **SLIs and SLOs.** Request a ride: valid ride requests at the gateway that receive a "searching" or "matched" response within 2 s; 99.95% over 28 days. Driver accepts: matching success, rides that get a driver within 5 minutes where drivers were available; 99% (partly depends on supply, so measured only where supply existed). Tracking: freshness, map views whose car position is under 10 s old; 99%. Payment: rides whose payment is recorded as captured or safely queued within 60 s of the ride ending; 99.99%.
>
> **Payment achievability.** A synchronous call to a 99.9% processor caps the step near 99.9%. Instead, the end-of-ride step records the fare and enqueues the charge (its own availability about 99.99%, from a replicated queue and database); a worker charges the card with retries and idempotency keys, and falls back to a second processor after repeated failures. The user-facing SLI then depends on recording and queueing, not on the processor, so 99.99% is achievable; a separate internal SLI tracks "charges captured within 24 hours" at 99.9%.
>
> **SLA for corporate customers.** 99.9% monthly availability of ride requests, measured on the request-a-ride SLI, with credits of 10% below 99.9% and 25% below 99%, excluding announced maintenance. Looser than the 99.95% SLO.
>
> **Budgets and alerts.** 20 million rides a day x 28 = 560 million ride requests; at 99.95%, 280,000 failures allowed. Peaks at 3x average mean an outage at peak spends budget three times faster, so fast-burn pages matter: 14.4 over 1 hour (5-minute confirmation) and 6 over 6 hours (30-minute confirmation) page; 1 over 3 days tickets. Dashboards: RED per service, USE for databases and the dispatch queue; supply/demand metrics for matching.
>
> **Policy.** Exhausted budget freezes feature releases for the owning service; a single incident above 20% of budget requires a postmortem; payment processor failures that spend budget are reviewed jointly, with the fallback processor as the agreed mitigation.
>
> **Readiness review.** Load test at 3x peak (9x average) with zone failure; failover tests for the dispatch database; restore test for the trips database with RTO and RPO recorded; runbooks for each paging alert (rollback, switch processor, shed non-critical features such as fare estimates for scheduled rides); rollback within 5 minutes; on-call rotation with at least six engineers.

## Quick revision {#quick-revision}

- SLI = good events / valid events, as a percentage. Exclude probes and client errors from valid; define good by status, latency threshold, freshness or correctness.
- Kinds: availability, latency (threshold-based, not average), quality, freshness, correctness, durability, completion.
- Measure as close to users as practical: load balancer or server data plus synthetic probes; client data for real experience.
- SLO = target for an SLI over a window (rolling 28 or 30 days common). Never 100%. One per critical journey; set from user tolerance and history; written down with an owner; reviewed quarterly.
- SLA = contract with credits; defines metric, scope, period, exclusions, remedies, claims. Keep it looser than the SLO. A dependency's SLA is a refund promise, not a guarantee.
- Allowed downtime: 99.9% is about 43 minutes per 30 days (8.8 h a year); 99.95% about 22 minutes; 99.99% about 4.3 minutes; 99.999% about 26 seconds. Each nine costs roughly ten times more.
- Request-based availability handles partial failures; time-based is simpler but crude.
- Composite: series multiplies availabilities; parallel multiplies unavailabilities; fallback gives A + (1 - A) x A_fallback. Redundancy and fallbacks let a service exceed a dependency's availability. All assume independence.
- Error budget = 1 - SLO; burn rate = error rate / (1 - SLO). Multiwindow alerts for a 30-day SLO: page at 14.4 over 1 h (5 min confirm) and 6 over 6 h (30 min confirm); ticket at 1 over 3 days (6 h confirm).
- Error budget policy: release freely while within SLO; freeze features when exhausted; postmortems above a budget threshold; named decision-maker.
- Golden signals: latency (split success and failure), traffic, errors (explicit, implicit, policy), saturation (leading signal; the limiting resource). RED for services; USE for resources. Page on symptoms, investigate causes.
- Production readiness review: SLOs, alerts with runbooks, dependencies and failure handling, capacity and load tests, backups and restores, rollback and gradual deploys, security, on-call, documentation.
- Runbooks: impact, dashboards, mitigation-first decision tree, escalation, follow-up; updated after every use.

## Key takeaways {#key-takeaways}

- An SLI must measure what users experience, as good events over valid events; a measurement of server health can stay green through a user-facing outage.
- An SLO is a deliberate target below 100% for a user journey over a window, and the SLA promised to customers should sit below it to leave a margin.
- Availability targets mean concrete minutes and request counts, and composite availability depends on whether dependencies are in series, redundant, or backed by fallbacks.
- The error budget turns the SLO into a decision tool: burn-rate alerts page when it is being spent fast, and an agreed policy decides when releases stop.
- Latency, traffic, errors and saturation describe a service's state right now; page on user-facing symptoms and use causes to diagnose.
- A production readiness review and well-kept runbooks make sure a service is measurable, alertable and recoverable before users depend on it.
