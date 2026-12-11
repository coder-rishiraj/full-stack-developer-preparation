---
summary: A Service Level Objective (SLO) turns "the service should be reliable" into a number you can measure, spend and alert on. You will learn how indicators, objectives and agreements differ, how an error budget decides when to ship and when to slow down, why percentiles beat averages, and how to alert on what users feel instead of on every CPU spike.
difficulty: intermediate
minutes: 50
objectives:
  - Distinguish an SLI, an SLO and an SLA, and write a good SLI as a ratio of good events to valid events
  - Calculate an error budget and a burn rate from an SLO and observed traffic
  - Explain why p95 and p99 latency reveal problems that the mean and p50 hide
  - Use the four golden signals and saturation metrics to find the cause of a symptom
  - Design symptom-based, burn-rate alerts and explain why cause-based alerts create noise
---

## Introduction

Ask a team how reliable their service should be and the first answer is usually "always up". It sounds responsible, but it is not a usable goal. No system built from networks, disks, deployments and people is up 100% of the time, and chasing that number has a cost: every release becomes frightening, every change needs extra review, and the team stops shipping features. Worse, users cannot tell the difference between 99.99% and 100%, because their own Wi-Fi, phone and ISP fail far more often than that.

So reliability needs a target that is **specific, measurable and deliberately below 100%**. That is what a **Service Level Objective (SLO)** is: a statement such as "99.9% of checkout requests in a rolling 30 days succeed within 800 ms". Once the target exists, three useful things follow. You can measure whether you are meeting it. You can treat the gap between the target and perfection as an **error budget** — an allowance of failure that the team is free to spend on releases and experiments. And you can alert only when users are actually being hurt fast enough to threaten the target, instead of paging someone whenever a graph wiggles.

This lesson teaches the vocabulary (SLI, SLO, SLA), the arithmetic (budgets and burn rates), the measurement (percentiles and saturation) and the alerting practice that ties them together. These are the numbers the rest of the reliability module — timeouts, retries, load shedding, chaos experiments — is trying to protect.

## Before you start

- [[c12-reliability-foundations]] — what reliability means and why partial failure is normal in distributed systems.
- [[c12-timeouts]] and [[c12-retries]] — the mechanisms whose behaviour shows up in the latency and error numbers here.
- Basic statistics: what a mean and a sorted list are. Percentiles are explained from scratch below.
- Optional: [[c16-metrics]] for how metrics are collected and labelled.

## The intuition

Think of a monthly mobile data plan. You get 10 GB. Nobody expects you to use zero; the allowance exists to be used. If you burn 8 GB in the first week, you change behaviour — no video on mobile until the month resets. If you reach the last day with 9 GB left, you were too careful and could have enjoyed more.

An error budget works the same way. A 99.9% SLO says 0.1% of requests may fail this month. A team that has spent little of that budget can ship faster and take risks. A team that has spent most of it slows down and fixes reliability. The SLO is the plan, the error budget is the allowance, and burn rate is how fast you are using it. The analogy stops working in one place: unused data sometimes rolls over, but unused error budget does not. Each window starts fresh, which is why a budget left untouched is a signal that the target may be stricter than users need, or that the team is moving too cautiously.

## SLI vs SLO vs SLA {#c12-sli-slo-sla}

Three acronyms describe three different things, and confusing them leads to bad decisions.

A **Service Level Indicator (SLI)** is a measurement. It is a number computed from real data that describes one aspect of the service as users experience it. The most useful form is a ratio:

```text
SLI = good events / valid events
```

For an HTTP API, a valid event might be "every request except health checks and requests rejected for bad input (4xx caused by the client)", and a good event might be "returned a non-5xx status within 300 ms". If 1,000,000 valid requests arrived yesterday and 999,200 were good, the SLI is 99.92%. Writing every SLI as a ratio has two advantages: it always lies between 0% and 100%, so different SLIs read the same way, and it maps directly onto a budget of bad events.

Common SLI types are **availability** (did the request succeed), **latency** (was it fast enough), **freshness** (is the data recent enough — for example, the search index reflects writes within 5 minutes), **correctness** (did the pipeline produce the right output) and **durability** (was stored data kept). Choose the ones users actually notice. A batch pipeline's users care about freshness and correctness, not request latency.

*Where* you measure matters. A server-side metric misses requests that never reached the server — a broken load balancer, a DNS failure. A load-balancer log catches more. Client-side measurement or synthetic probes catch the most, but are noisier. Most teams start at the load balancer or gateway and add probes for critical journeys.

An **SLO** is a target for an SLI over a time window: "the availability SLI is at least 99.9% over a rolling 30 days". It has three parts and all three are required — the SLI, the threshold and the window. "99.9% available" without a window is meaningless, because one bad hour is 4% of a day but 0.14% of a month. Rolling windows (the last 30 days, recalculated continuously) match user memory better than calendar months, which reset on the 1st and can hide a terrible 31st.

An **SLO is an internal engineering goal**. Breaking it triggers a change in team behaviour, not a refund.

A **Service Level Agreement (SLA)** is a contract with customers that says what happens — usually service credits — if a promised level is not met. Because breaching it costs money, an SLA is set **looser than the SLO**. If the SLA promises 99.5%, the internal SLO might be 99.9%, so the team gets warned and reacts long before the contract is at risk. Many internal services have SLOs and no SLA at all.

| | SLI | SLO | SLA |
|---|---|---|---|
| What it is | A measurement | A target for a measurement | A contract built on a target |
| Example | 99.92% of requests good yesterday | ≥ 99.9% good over 30 days | ≥ 99.5% monthly or 10% credit |
| Owner | Engineering | Engineering + product | Business / legal |
| Breach means | Nothing by itself | Slow down, fix reliability | Pay penalties |

How do you choose the number? Start from what users tolerate and from what the system achieves today, not from a round number of nines. Each extra nine divides the allowed downtime by ten:

| SLO | Allowed bad time in 30 days |
|---|---|
| 99% | 7.2 hours |
| 99.9% | 43.2 minutes |
| 99.95% | 21.6 minutes |
| 99.99% | 4.32 minutes |

A 99.99% target leaves about four minutes a month — less than one slow rollback. Also remember that a service cannot be more reliable than the critical dependencies it calls in series: if a request needs three services that each manage 99.9%, the best you can expect is roughly 0.999³ ≈ 99.7%.

> [!INTERVIEW] "What is the difference between an SLO and an SLA?"
> The SLO is the internal target the team engineers to; the SLA is the external promise with
> financial consequences. The SLA is deliberately looser so the SLO acts as an early warning.

## Error budgets and release policy {#c12-error-budgets}

An **error budget** is the amount of unreliability an SLO allows: `1 − SLO`, applied to the traffic in the window. With a 99.9% SLO and 10 million requests in 30 days, the budget is 10,000 failed requests. For a time-based SLO it is minutes: 43.2 minutes per 30 days.

The budget changes the conversation between product and engineering. Without it, "should we ship this risky feature?" is an argument between opinions. With it, the question becomes "do we have budget left?" — a fact both sides agreed to in advance. Failures from deployments, dependency outages, and experiments all draw from the same pool, so the budget also makes the cost of an unstable dependency visible.

**Burn rate** measures how fast the budget is being spent relative to plan. A burn rate of 1 spends exactly the whole budget over the whole window. A burn rate of 10 spends it in a tenth of the window — three days for a 30-day SLO.

```text
burn rate = observed error rate / (1 − SLO)
```

The program below does the arithmetic for a realistic case.

```java title="ErrorBudget.java"
import java.util.Arrays;

public class ErrorBudget {
    // Nearest-rank percentile: the smallest value with at least p% of samples at or below it.
    static long percentile(long[] sortedMs, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sortedMs.length);
        return sortedMs[Math.max(rank, 1) - 1];
    }

    public static void main(String[] args) {
        double slo = 0.999;                 // 99.9% of requests succeed over 30 days
        long totalRequests = 10_000_000L;   // expected traffic in the window
        long budget = Math.round(totalRequests * (1 - slo));
        System.out.println("Error budget: " + budget + " failed requests");

        long failedSoFar = 4_200;           // 10 days into the window
        double consumed = 100.0 * failedSoFar / budget;
        System.out.printf("Budget consumed after 10 days: %.1f%%%n", consumed);

        // Burn rate = observed error rate / error rate the SLO allows.
        double lastHourErrorRate = 0.0144;  // 1.44% of requests failed in the last hour
        double burnRate = lastHourErrorRate / (1 - slo);
        System.out.printf("Burn rate over last hour: %.1fx%n", burnRate);
        System.out.printf("At that rate the whole budget lasts %.1f days%n", 30 / burnRate);

        long[] latencies = {12, 15, 11, 14, 13, 16, 12, 18, 950, 14,
                            13, 15, 12, 17, 14, 13, 1200, 16, 15, 14};
        Arrays.sort(latencies);
        double mean = Arrays.stream(latencies).average().orElse(0);
        System.out.printf("mean=%.1fms p50=%dms p90=%dms p95=%dms p99=%dms%n", mean,
                percentile(latencies, 50), percentile(latencies, 90),
                percentile(latencies, 95), percentile(latencies, 99));
    }
}
```

```output
Error budget: 10000 failed requests
Budget consumed after 10 days: 42.0%
Burn rate over last hour: 14.4x
At that rate the whole budget lasts 2.1 days
mean=120.2ms p50=14ms p90=18ms p95=950ms p99=1200ms
```

Read the first part as an on-call engineer would. After a third of the window, 42% of the budget is gone — a little ahead of plan, worth watching but not alarming. The last hour, though, shows a burn rate of 14.4: if it continues, the remaining budget is gone in about two days. That is the situation a page exists for. (The latency line is used in the next section.)

A budget only works if the team agrees in advance what happens when it runs low. That agreement is the **error budget policy**, written down and signed off by engineering and product leads. A typical policy:

1. **Budget healthy** (say, more than 50% left with time to spare): release normally; risky migrations and experiments are allowed.
2. **Budget low** (under 25%): releases need a rollback plan and extra review; the team prioritises the top reliability issue.
3. **Budget exhausted**: freeze feature releases for that service except bug fixes and reliability work, until the SLI is back within target over the window. Security fixes are always exempt.
4. **A single incident consumed a large share** (for example over 20%): it requires a postmortem with tracked action items, as described in [[c12-failure-recovery]].

The policy is about prioritisation, not punishment. A freeze redirects effort to the things that caused the burn. It also works the other way: if the budget is consistently barely touched, the team can release faster, or the SLO can be tightened if users would notice the difference.

Two subtleties catch teams. First, a dependency outage still burns your budget, because users still failed. The response may be to add a fallback (see [[c12-graceful-degradation]]) or to negotiate the dependency's SLO, not to freeze your own releases — the policy should say so. Second, planned maintenance that users notice counts too; otherwise the budget stops describing user experience.

## p50 / p95 / p99 for reliability {#c12-latency-percentiles}

Latency SLIs need a way to summarise thousands of request durations. The **mean** (average) is the obvious choice and the wrong one. Look at the output above: twenty requests, eighteen of them between 11 and 18 ms, two of them slow (950 ms and 1,200 ms). The mean is 120.2 ms — a value that **no request actually experienced**. It is too high to describe the typical request and far too low to describe the bad ones.

A **percentile** answers a clearer question. The **p95** is the value that 95% of requests were at or below. To compute it with the nearest-rank method, sort the samples and take the one at position `ceil(0.95 × n)`. With 20 samples that is position 19, which is 950 ms. So:

| Statistic | Value | What it tells you |
|---|---|---|
| p50 (median) | 14 ms | The typical request is fast |
| p90 | 18 ms | 9 in 10 requests are fast |
| p95 | 950 ms | 1 in 20 requests is very slow |
| p99 | 1200 ms | The worst requests take over a second |
| mean | 120.2 ms | Misleading: describes no real request |

With only 20 samples, p95 and p99 are each decided by one or two requests, so they jump around. Real systems compute them over thousands of requests per minute. Monitoring tools also usually estimate percentiles from histogram buckets rather than sorting every sample, so the reported p99 can differ from the exact value by up to a bucket's width; choose bucket boundaries around your SLO threshold.

Why care about the **tail** (p95, p99, p99.9) when the median is fine? Three reasons.

First, **heavy users hit the tail more often**. A user who loads 100 pages a session has about a 63% chance (1 − 0.99¹⁰⁰) of seeing at least one p99-slow response. Your most engaged customers experience your tail latency regularly.

Second, **fan-out amplifies the tail**. If one page calls 10 backend services in parallel and must wait for all of them, the page is slow whenever any of them is slow. If each has a 1% chance of a slow response, the page has about a 9.6% (1 − 0.99¹⁰) chance. The backend's p99 becomes the page's p90.

Third, the tail is where **overload shows first**. Queues build up, garbage collection pauses, connection pools run dry and retries stack — the median often stays flat while p99 climbs. A rising tail is an early warning.

Two warnings about using percentiles correctly. **You cannot average percentiles.** The p99 of a whole cluster is not the average of each server's p99; a busy, slow server's tail is diluted. Aggregate the raw histograms and compute the percentile from the combined distribution. And percentiles of failed requests mislead: a request that fails instantly with an error is "fast", so filtering or reporting latency only for successful requests keeps errors from improving your latency graph.

For SLOs, a common and robust form avoids percentile maths altogether: "99% of requests complete within 300 ms". That is a ratio SLI — good events (under 300 ms) over valid events — and it aggregates correctly by just summing counts across servers.

## Saturation and the golden signals {#c12-saturation-signals}

SLIs tell you *that* users are hurting. To find out *why*, you need signals about the system itself. Google's Site Reliability Engineering book names four **golden signals** that cover most of what a request-serving system needs:

- **Latency** — how long requests take, with successful and failed requests measured separately.
- **Traffic** — how much demand arrives: requests per second, messages per second, concurrent sessions.
- **Errors** — the rate of failed requests, including explicit failures (5xx), implicit ones (200 with wrong content) and policy failures (slower than the SLO).
- **Saturation** — how "full" the service is: how close its most constrained resource is to its limit.

Two related shorthand methods are worth knowing. **RED** (Rate, Errors, Duration) is the first three golden signals, applied per service. **USE** (Utilization, Saturation, Errors), from Brendan Gregg, is applied per resource — each CPU, disk, pool or queue.

**Saturation** deserves the most explanation because it predicts trouble before users feel it. **Utilisation** says how busy a resource is (CPU at 70%). Saturation says how much work is **waiting** because the resource is busy (threads queued for a CPU, requests queued for a connection). The difference matters because queueing delay is not linear: as utilisation approaches 100%, waiting time grows sharply. A service at 60% CPU and one at 95% might have similar median latency today, but the second has almost no headroom for a traffic spike.

In a Java backend the resources that saturate first are often not CPU:

| Resource | Saturation signal |
|---|---|
| Request thread pool | Active threads = max, executor queue depth growing |
| Database connection pool | Pending acquisitions, time waiting for a connection (HikariCP exposes both) |
| JVM heap | GC pause time and frequency rising, old generation staying full after collections |
| Message consumer | Consumer lag growing (see [[c11-consumer-lag]]) |
| Downstream client | In-flight request count at the bulkhead limit |
| Disk / network | I/O wait, socket backlog, retransmits |

A worked diagnosis shows how the signals combine. The latency SLI alerts: p99 jumped from 200 ms to 2 s. Traffic is flat, so this is not a load spike. Errors are slightly up, all timeouts. CPU is at 30% — not the problem. Saturation shows the database connection pool at its maximum with 40 threads waiting. That points at the database or at a slow query holding connections, which is where you look next. Without saturation metrics, the team might have scaled out application servers — which would open *more* connections to an already struggling database.

Saturation also feeds the controls in this module: load shedding and concurrency limits ([[c12-load-shedding]], [[c12-concurrency-limits]]) act on exactly these signals, rejecting work early once a resource is saturated rather than letting queues grow without bound.

## Alert on user symptoms {#c12-alert-on-symptoms}

An alert that pages a person should mean one thing: **users are being hurt, or will be soon, and a human needs to act now**. Alerts that do not meet that bar train people to ignore pages, and an ignored page eventually hides a real outage.

A **cause-based alert** fires on something that *might* lead to a problem: CPU above 90%, a pod restarted, a disk at 80%, a single dependency error. A **symptom-based alert** fires on what users feel: the error-rate SLI or latency SLI is being violated. The case for symptoms is practical:

- Causes are **numerous and incomplete**. You cannot list every way a system can fail, so cause alerts miss novel failures while firing on harmless ones. A symptom alert catches any failure that hurts users, including ones nobody predicted.
- Causes are often **harmless**. CPU at 95% during a batch job with healthy latency is the system doing its job. A pod restart that Kubernetes heals in seconds does not need a human at 3 a.m.
- Symptoms are **already prioritised**. They are measured against the SLO, so their severity is clear.

Cause metrics are still valuable — as **dashboards and tickets**, not pages. A disk that will be full in four days deserves a ticket; a disk full in thirty minutes deserves a page, because it is about to become a symptom.

The best symptom alerts are built on the error budget using **burn-rate alerting**. Instead of "error rate > 1%", you alert when the budget is burning fast enough to matter. The Google SRE Workbook recommends **multiwindow, multi-burn-rate** alerts for a 30-day SLO, roughly:

| Severity | Burn rate | Long window | Short window | Meaning |
|---|---|---|---|---|
| Page | 14.4 | 1 hour | 5 minutes | 2% of the monthly budget gone in an hour |
| Page | 6 | 6 hours | 30 minutes | 5% gone in six hours |
| Ticket | 1 | 3 days | 6 hours | 10% gone in three days |

The **long window** makes the alert significant: a few seconds of errors cannot trigger it. The **short window** makes it reset quickly: both windows must exceed the threshold, so once the problem is fixed the short window drops and the alert clears instead of firing for another hour. In the earlier program, a 1.44% error rate on a 99.9% SLO is exactly a 14.4 burn rate — the first row's threshold.

In Prometheus, a burn-rate rule looks like this (assuming a counter `http_requests_total` with a `code` label):

```yaml title="slo-alerts.yml"
groups:
  - name: checkout-slo
    rules:
      - alert: CheckoutErrorBudgetFastBurn
        expr: |
          (
            sum(rate(http_requests_total{job="checkout",code=~"5.."}[1h]))
            / sum(rate(http_requests_total{job="checkout"}[1h]))
          ) > (14.4 * 0.001)
          and
          (
            sum(rate(http_requests_total{job="checkout",code=~"5.."}[5m]))
            / sum(rate(http_requests_total{job="checkout"}[5m]))
          ) > (14.4 * 0.001)
        labels:
          severity: page
        annotations:
          summary: "Checkout is burning its 30-day error budget 14x faster than allowed"
          runbook: "https://runbooks.example.com/checkout/fast-burn"
```

Every page should link to a **runbook** — what the alert means, the first dashboards to check, and the safe mitigations (roll back, shed load, fail over). An alert without a runbook relies on the on-call engineer remembering under stress.

## In real systems

Most organisations keep SLO definitions in version control alongside service code, often in a tool-specific format (Sloth or Pyrra for Prometheus, Datadog or Google Cloud SLO objects) that generates recording and alerting rules. Each critical user journey — log in, search, check out — gets one or two SLIs, rather than every endpoint getting its own. The error budget appears on the team's dashboard and in planning meetings, and the release pipeline may check it automatically before a deploy. Postmortems record how much budget an incident consumed, which turns "that outage was bad" into a comparable number.

## Trade-offs and alternatives

SLOs cost effort: deciding what "good" means, instrumenting it correctly, and getting product to agree to a policy. For a small internal tool, a simple uptime check may be enough. Too many SLOs dilute attention; too few miss whole journeys. A tight SLO buys user trust at the price of release speed; a loose one does the reverse. Request-based SLIs weight busy periods heavily, so a midnight outage looks small; time-based SLIs ("bad minutes") treat every minute equally but hide partial failures where 30% of requests fail. Choose the one that matches how users experience the service, and revisit SLOs every quarter as usage changes.

## Common mistakes

- **Setting the SLO at 100% or at what the system currently achieves "on a good day".** That leaves no budget, so every incident is a breach and releases freeze permanently. Start slightly below the current reliability and below what users need.
- **Measuring averages.** The mean hides the tail; use percentiles or threshold ratios.
- **Averaging per-instance percentiles.** Aggregate histograms or counts first, then compute.
- **Counting client errors as failures.** A 400 for malformed input is not the service failing; excluding it keeps a buggy client from burning your budget. Do count 429s you return because of your own overload.
- **Paging on causes.** CPU, memory and restart alerts create noise; turn them into dashboards or tickets.
- **An error budget policy nobody agreed to.** Without sign-off from product, the first freeze becomes an argument.
- **SLA tighter than or equal to the SLO.** Then the first warning is a contract breach.

## Interview perspective

Interviewers use this topic to see whether you think about reliability as a product decision. Expect "How would you define an SLO for this API?" — answer with an SLI as a ratio, a threshold, a window, and the reason for each. "Why not 100%?" — cost, release velocity and the fact that users cannot perceive it. "Why p99 and not average?" — tail experiences, fan-out amplification, early overload signal. "How do you avoid alert fatigue?" — page on symptoms, use burn-rate windows, send causes to tickets, and attach runbooks. A strong follow-up answer mentions that dependency reliability caps your own, and that the error budget policy should handle dependency-caused burn differently.

```quiz
Q: A service has a 99.9% availability SLO over 30 days. In the last hour 2.88% of requests failed. What is the burn rate, and what should happen?
- [ ] 2.88; open a ticket for next week
- [x] 28.8; page, because the monthly budget would be gone in about a day
- [ ] 0.0288; no action, it is below 1
- [ ] Burn rate cannot be computed without the request count
> Burn rate is the observed error rate divided by the allowed rate: 0.0288 / 0.001 = 28.8. At
> that pace the 30-day budget lasts about 30 / 28.8 ≈ 1 day, well above the 14.4 paging
> threshold. The request count is not needed because both rates are ratios.
```

```quiz
Q: Each of 10 parallel backend calls has a 1% chance of being slower than 500 ms. A page waits for all 10. Roughly how often is the page slower than 500 ms?
- [ ] 1% of the time
- [ ] 0.1% of the time
- [x] About 10% of the time
- [ ] 100% of the time
> The page is fast only if all ten calls are fast: 0.99^10 ≈ 0.904, so about 9.6% of pages are
> slow. Fan-out turns each backend's p99 into roughly the page's p90, which is why tail latency
> matters more than it first appears.
```

```quiz
Q: Which alert is best suited to page an on-call engineer?
- [ ] JVM heap usage above 85% on any instance
- [ ] A pod was restarted by Kubernetes
- [x] Checkout error rate exceeds 14.4x the SLO's allowed rate over both 1 hour and 5 minutes
- [ ] CPU above 90% for 5 minutes
> The burn-rate alert measures what users feel against an agreed target, and both windows make it
> significant yet quick to clear. The other three are causes that are often harmless; they belong
> on dashboards or in tickets unless they are turning into user-visible symptoms.
```

## Practice

1. Write an availability SLI and a latency SLI for a "search products" endpoint. State exactly which requests are valid and which are good.
2. Your SLO is 99.95% over 28 days with 50 million requests. Compute the error budget in requests and in minutes for a time-based version.
3. Given latencies `20, 22, 25, 21, 400, 23, 24, 22, 21, 26`, compute the mean, p50 and p90 with the nearest-rank method. Which number best describes the user experience?
4. Draft a one-page error budget policy for a payments service, including what happens when a third-party provider causes the burn.
5. Take three existing alerts in a system you know and classify each as symptom or cause. Rewrite one cause alert as a burn-rate alert or a ticket.

## Quick revision {#quick-revision}

- SLI = good events / valid events; it is a measurement (availability, latency, freshness, correctness).
- SLO = SLI target + threshold + window (for example 99.9% over rolling 30 days); internal goal.
- SLA = contract with penalties; set looser than the SLO.
- 99.9% over 30 days = 43.2 minutes; each extra nine divides the allowance by ten.
- Error budget = (1 − SLO) × traffic; burn rate = observed error rate / (1 − SLO).
- Error budget policy: agreed in advance; low budget slows releases, exhausted budget freezes features.
- Mean hides the tail; use p50/p95/p99 or "X% under T ms"; never average percentiles.
- Fan-out: P(slow page) = 1 − (1 − p)^n.
- Golden signals: latency, traffic, errors, saturation. RED per service, USE per resource.
- Saturation = queued work; watch pools, queues, GC, consumer lag, not only CPU.
- Page on symptoms with multiwindow burn rates (14.4x over 1h and 5m); causes go to dashboards/tickets; every page has a runbook.

## Key takeaways {#key-takeaways}

- Reliability needs a measurable target below 100%, because perfection is unachievable, invisible to users and expensive.
- The SLI measures, the SLO targets and the SLA contracts; keeping them distinct keeps decisions clear.
- An error budget turns reliability into a shared, spendable resource that decides release pace objectively.
- Tail percentiles, not averages, reveal the slow experiences that heavy users and fan-out make common.
- Saturation signals explain *why* a symptom is happening and warn before users feel it.
- Page people only when users are hurt fast enough to threaten the SLO, and give every page a runbook.
