---
summary: Error rate is the fraction of requests that fail, and it is the most direct measure of whether a service is doing its job. You will learn how to define which responses count as errors, how to turn error rate into an availability SLI and error budget, and how to alert on it without paging people for noise.
difficulty: intermediate
minutes: 45
objectives:
  - Define an error rate precisely, including which status codes, timeouts and requests belong in the numerator and denominator
  - Compute an availability SLI, error budget and burn rate from request counts
  - Write the PromQL for an error ratio and explain why alerting on ratios beats alerting on raw counts
  - Explain multi-window burn-rate alerting and why it pages on fast burns but not on brief blips
  - Spot error-rate definitions that hide outages, such as global averages and health-check traffic
---

## Introduction

Latency tells you how long requests take. It does not tell you whether they worked. A service that answers every request in 20 ms with `500 Internal Server Error` has excellent latency and is completely broken. The **error rate** is the signal that catches this: the fraction of requests that failed over some window.

```text
error rate = failed requests / total requests
```

The formula is trivial. The engineering is in the definitions — what counts as "failed", which requests count at all — and in what you do with the number. Error rate is the basis of the most common **Service Level Indicator (SLI)**, availability, which in turn defines the **error budget** that tells a team how much unreliability it can still afford this month. Getting the definitions wrong produces either alerts that page on-call engineers for nothing, or dashboards that stay green during a real outage.

This lesson builds the definition carefully, turns it into an SLI, and shows how production teams alert on it.

## Before you start

- **Counters and labels** — error rate is computed from request counters split by a `status` label. See [[c16-counters-gauges]] and [[c16-metric-labels]].
- **SLIs and SLOs** — the vocabulary of indicators, objectives and agreements. See [[c12-sli-slo-sla]].
- **HTTP status classes** — `2xx` success, `4xx` client error, `5xx` server error.

## The intuition

Think of a parcel depot. Out of 1,000 parcels handled today, 3 arrived damaged: a 0.3% damage rate. That number is useful because it is a *rate* — 3 damaged out of 1,000 is fine, 3 out of 10 is a crisis — and because it can be tracked over time. A spike from 0.3% to 5% this afternoon tells the manager something broke at 2 p.m.

The depot also has to decide what counts as damage. A parcel refused because the customer wrote the wrong address is not the depot's fault. A parcel crushed by a conveyor belt is. A parcel that never arrived at all is the worst failure, even though nobody recorded it as "damaged". Each of these has an equivalent in HTTP, and the decisions you make about them decide whether your error rate measures what users experience.

## Defining an error

### Status codes: whose fault is it?

The first split is by HTTP status class.

- **`5xx` responses** mean the server failed to handle a valid request: an unhandled exception (`500`), a dependency that is down (`502`, `503`), a gateway timeout (`504`). These are the core of every error-rate definition.
- **`4xx` responses** mean the client sent something the server correctly refused: bad input (`400`), not logged in (`401`), not allowed (`403`), no such resource (`404`), too many requests (`429`). The server behaved correctly, so these are usually *not* counted as server errors.

"Usually" matters, because some `4xx` codes can be the service's fault. A spike of `401` after a deploy may mean the service broke token validation. A burst of `404` on a URL that should exist may mean a routing bug. A `429` from your own rate limiter during normal load may mean the limit is misconfigured. Track `4xx` separately, alert on unusual changes in it, but keep it out of the availability SLI unless you have decided a specific code reflects a server failure.

### Failures that never get a status code

Some of the worst failures produce no response at all.

- **Timeouts.** The client gave up before the server answered. The server may still record the request later as `200`, after the user has gone. Count requests that exceeded the client's timeout as failures, ideally measured where the timeout happens (load balancer or client).
- **Connection errors.** The load balancer could not reach any healthy instance and returned `502` or `503` itself, so the application never saw the request. The application's own counters show nothing; the load balancer's metrics show the outage.
- **Wrong answers.** A `200` with an empty search result because the index is broken, or a payment marked successful that never reached the bank. These are **correctness failures**. Catching them requires application-level signals — a counter of `payments_failed_total{reason}`, or synthetic probes ([[c15-cloudwatch-synthetics]]) that check the content of responses.

> [!IMPORTANT] Measure as close to the user as you can
> An error rate computed inside the application misses every request that failed before reaching it. Compare application metrics with load balancer or API gateway metrics; when they disagree, the edge numbers are closer to what users saw.

### The denominator: which requests count?

The denominator is as important as the numerator. Include **valid user requests**, and leave out traffic that would distort the ratio:

- **Health checks and readiness probes** are frequent and almost always succeed. Including them inflates the success ratio and hides real errors, especially on low-traffic services.
- **Synthetic probes** should usually be measured as their own SLI rather than mixed into real traffic.
- **Requests rejected as invalid** (`4xx`) are often excluded from both numerator and denominator.

Partial failures need an explicit rule too. A batch endpoint that processes 100 items and returns `207 Multi-Status` with 3 failures might count as one success, one failure, or 97 successes and 3 failures. Any choice is defensible; not choosing is not.

## Availability as an SLI {#c16-availability-sli}

An **SLI (Service Level Indicator)** is a carefully defined measurement of one aspect of the service as users experience it, usually expressed as a ratio of good events to valid events. The most common SLI is **availability**, defined from request outcomes:

```text
availability SLI = good requests / valid requests
                 = 1 - (bad requests / valid requests)
```

A **Service Level Objective (SLO)** is a target for the SLI over a window, such as "99.9% of valid requests succeed, measured over a rolling 30 days". The SLI is the measurement, the SLO is the goal, and a Service Level Agreement (SLA) is a contract with consequences if the goal is missed ([[c12-sli-slo-sla]]).

### Request-based vs time-based availability

There are two ways to measure availability.

**Time-based** availability asks "for what fraction of time was the service up?" A probe checks every minute, and each failed minute counts as downtime. It is easy to understand and suits services where "up or down" is meaningful, but it ignores partial outages: a service failing 30% of requests every minute may still answer the probe.

**Request-based** availability asks "what fraction of user requests succeeded?" It weights each failure by how many users it affected, captures partial outages and is directly computable from request counters. Most modern SLOs for request/response services are request-based. The time-based numbers are still useful for intuition, which is why availability targets are often quoted as allowed downtime:

| SLO | Allowed failure fraction | Full-outage time in 30 days |
|---|---|---|
| 99% | 1% | 7.2 hours |
| 99.5% | 0.5% | 3.6 hours |
| 99.9% | 0.1% | 43.2 minutes |
| 99.95% | 0.05% | 21.6 minutes |
| 99.99% | 0.01% | 4.3 minutes |

### A worked SLI calculation

The program below applies the definitions from the previous section to one day of counts. It excludes health checks from the denominator, counts `5xx` and timeouts as bad, and treats `404` and `401` as correct answers:

```java title="Availability.java"
public class Availability {
    public static void main(String[] args) {
        long total = 1_204_000, served5xx = 2_100, timeouts = 900;
        long notFound = 15_000, unauthorized = 6_000, healthChecks = 4_000;
        // Health checks are not users; 404 and 401 are correct answers to bad requests.
        long valid = total - healthChecks;
        long bad = served5xx + timeouts;
        double sli = 1 - (double) bad / valid;
        System.out.printf("availability SLI = %.4f%%%n", sli * 100);
        double wrong = 1 - (double) (bad + notFound + unauthorized) / total;
        System.out.printf("counting every 4xx as failure = %.4f%%%n", wrong * 100);
    }
}
```

```output
availability SLI = 99.7500%
counting every 4xx as failure = 98.0066%
```

The service failed 3,000 of 1,200,000 valid requests, an SLI of 99.75%. Counting every `404` and `401` as a failure gives 98.01%, a number that would suggest a serious reliability problem when the extra "failures" were mostly users mistyping URLs or with expired sessions. The definition alone moved the result by almost two percentage points. That is why an SLI should be written down — which status codes, which routes, measured where — in the service's runbook.

### Error budgets

If the SLO is 99.9%, then 0.1% of valid requests are *allowed* to fail. That allowance is the **error budget**: `1 - SLO`. It turns reliability from "as high as possible" into a quantity a team can spend. Deploys, experiments and migrations all risk some failures; as long as the budget lasts, the team ships. When it runs out, an **error budget policy** agreed in advance kicks in — typically pausing risky releases and putting engineering time into reliability until the budget recovers.

The budget also explains why 100% is the wrong target. Each additional nine costs much more engineering effort than the previous one, and users cannot tell the difference beyond the reliability of their own network and device. Pick the SLO from what users need; then the budget is what you are free to spend.

### Burn rate

The **burn rate** is how fast you are consuming the budget relative to the pace that would use it exactly over the SLO window:

```text
burn rate = current error rate / (1 - SLO)
```

A burn rate of 1 uses the whole budget in exactly 30 days. A burn rate of 10 uses it in 3 days. The program computes the budget and the effect of one bad hour for a service with 50 million requests a month:

```java title="ErrorBudget.java"
public class ErrorBudget {
    public static void main(String[] args) {
        double slo = 0.999;
        long monthlyRequests = 50_000_000L;
        double budgetFraction = 1 - slo;
        long budgetRequests = Math.round(monthlyRequests * budgetFraction);
        System.out.println("allowed failed requests in 30 days = " + budgetRequests);
        double minutes = 30 * 24 * 60 * budgetFraction;
        System.out.printf("equivalent full-outage minutes = %.1f%n", minutes);

        // One hour where 2% of requests fail.
        double errorRate = 0.02;
        double burnRate = errorRate / budgetFraction;
        System.out.printf("burn rate = %.0fx%n", burnRate);
        double hoursToEmpty = 30 * 24 / burnRate;
        System.out.printf("budget empty after %.0f hours at this rate%n", hoursToEmpty);
        double usedInOneHour = 1.0 / (30 * 24) * burnRate;
        System.out.printf("one hour at this rate uses %.1f%% of the month's budget%n",
                usedInOneHour * 100);
    }
}
```

```output
allowed failed requests in 30 days = 50000
equivalent full-outage minutes = 43.2
burn rate = 20x
budget empty after 36 hours at this rate
one hour at this rate uses 2.8% of the month's budget
```

A 2% error rate sounds small, but against a 0.1% budget it is a 20x burn: left alone, the month's budget would be gone in a day and a half. That framing — "how fast are we spending the budget?" — is what modern alerting is built on.

## Measuring error rate with metrics

Spring Boot's `http_server_requests_seconds` metric ([[c16-micrometer]]) carries `status` and `outcome` labels, so the error ratio per route over five minutes is:

```promql
sum by (uri) (rate(http_server_requests_seconds_count{status=~"5.."}[5m]))
/
sum by (uri) (rate(http_server_requests_seconds_count{uri!~"/actuator.*"}[5m]))
```

Both sides use `rate()` on counters ([[c16-counters-gauges]]), both are summed across all instances with the same `by` labels, and the denominator excludes actuator endpoints such as health checks. Note the numerator should use the same exclusion if those endpoints could ever return `5xx`.

Computing a **ratio** instead of a raw count is the key choice. "50 errors in five minutes" is an emergency for a service doing 100 requests in that time and noise for one doing 1,000,000. A ratio scales with traffic. The exception is a very low-traffic service, where the ratio itself becomes noisy — one failure among 3 requests is 33% — and alerting needs a minimum request count or a longer window.

Break the error ratio down by dependency as well as by route. A counter like `client_requests_total{target="payments", outcome="error"}` on outbound calls tells you immediately whether a spike is yours or a downstream service's, which is the first question in any incident ([[c16-symptom-vs-cause]]).

## Alerting on error rate

The naive alert — "page if the error rate is above 1% for 5 minutes" — has two problems. It pages for short blips that consume a negligible fraction of the budget, and it never fires for a slow leak, such as 0.3% errors for a week, that quietly consumes most of it.

**Multi-window, multi-burn-rate alerts**, described in Google's SRE Workbook, address both by alerting on burn rate:

| Severity | Burn rate | Long window | Short window | Budget used before it fires |
|---|---|---|---|---|
| Page | 14.4 | 1 hour | 5 minutes | 2% |
| Page | 6 | 6 hours | 30 minutes | 5% |
| Ticket | 1 | 3 days | 6 hours | 10% |

The **long window** makes sure enough budget has actually been spent to matter. The **short window** — both must be above the threshold — makes the alert stop quickly once the problem is fixed, instead of firing for another hour while the long window catches up. Fast burns page someone; slow burns create a ticket for working hours. [[c16-burn-rate-alerts]] covers the construction in detail.

```mermaid title="From request counters to alerts"
flowchart LR
  A["Request counters by status"] --> B["Error ratio per window"]
  B --> C["Burn rate = ratio / (1 - SLO)"]
  C --> D{"Fast burn on 1h and 5m?"}
  D -->|yes| E[Page on-call]
  C --> F{"Slow burn on 3d and 6h?"}
  F -->|yes| G[Open ticket]
```

## In real systems

A team running a checkout API defines its availability SLI as "requests to `/checkout/**` that return a non-`5xx` status within 2 seconds, measured at the load balancer, excluding health checks". Its SLO is 99.9% over 30 days. A Grafana panel shows remaining error budget, and burn-rate alerts route to the on-call rotation.

One afternoon the error ratio jumps from 0.05% to 2% — a 20x burn. The 1-hour/5-minute alert pages within minutes. The dashboard breaks errors down by dependency and shows the payment provider returning `503`. The circuit breaker ([[c12-circuit-breakers]]) opens, the service starts returning a clear "try again shortly" response for payment only, and the error ratio falls. The incident consumed about 3% of the month's budget; the error budget policy says that is acceptable, so feature work continues.

Two design details in that story are worth copying. Errors are tagged by **dependency**, so the cause was visible in one panel. And errors are broken down by **tenant or region** as well as globally, because a single global ratio can hide one large customer failing completely: if 1% of traffic belongs to a tenant whose every request fails, the global error ratio is 1% while that customer has a 100% outage.

## Trade-offs and alternatives

| Approach | Good at | Misses |
|---|---|---|
| Request-based error ratio | Weighting by user impact, partial outages | Requests that never reach the measuring point |
| Ping / uptime probe | Simple, works with no traffic | Partial and functional failures |
| Synthetic transactions | Correctness of key flows, works at night | Real users' variety of inputs |
| Log-based error counts | Rich detail per error | Expensive and slower to query; no denominator by default |

At low traffic, request-based ratios become noisy and synthetic probes fill the gap. At high traffic, request-based SLIs are the standard. Many teams use both, with synthetic probes as a separate SLI.

## Common mistakes

- **Counting every `4xx` as a failure.** Users' bad input becomes your outage. Exclude expected client errors and alert separately on unusual `4xx` patterns.
- **Including health checks in the denominator.** Thousands of guaranteed successes hide real failures. Filter them out.
- **Alerting on absolute error counts.** Noisy at peak traffic, silent at night. Use ratios with a minimum volume.
- **Measuring only inside the application.** Requests rejected by the load balancer or that time out at the client never appear. Add edge metrics.
- **A single global error ratio.** One region, route or tenant can be fully down while the global number looks fine. Break down by the dimensions that define your users.
- **Setting the SLO to 100%.** No budget means no room for change, and the target will be missed anyway.

## Interview perspective

**"What does 99.9% availability mean?"** At most 0.1% of valid requests may fail over the window — about 43 minutes of full outage per 30 days, or an equivalent number of scattered failed requests. Strong answers mention that it is request-based and that the window is part of the definition.

**"Should a 404 count against availability?"** Usually not: a `404` for a resource that does not exist is the correct answer. It should count if the resource should exist and the `404` comes from a bug. The point is to define the SLI explicitly around valid user operations.

**"How would you alert on errors?"** On burn rate against the error budget, using a long window to require meaningful budget consumption and a short window so the alert clears quickly. Explain why a plain threshold either pages for noise or misses slow leaks.

**Follow-up: "Error ratio is 0.5% globally but customers are complaining."** Break the ratio down by region, tenant, route and dependency; check edge metrics for requests that never reached the service; check for correctness failures that return `200`.

## Practice

1. A service handled 2,000,000 requests in a day: 1,500 `500`, 300 `503`, 40,000 `404`, 12,000 health checks and 500 client timeouts. Write down your SLI definition and compute it.
2. Your SLO is 99.5% over 30 days. The error ratio has been 1% for 3 hours. Compute the burn rate and the fraction of budget used.
3. Write the PromQL for the error ratio of `POST /orders` only.
4. A tenant generates 0.8% of traffic and every one of its requests is failing. What is the global error ratio contribution, and which dashboard breakdown would reveal it?
5. Decide, with reasons, whether `429 Too Many Requests` from your own rate limiter should count against your availability SLI.

```quiz
Q: Why is the availability SLI usually computed as a ratio of requests rather than a count of errors?
- [ ] Prometheus cannot store error counts
- [x] A ratio scales with traffic, so the same threshold means the same user impact at peak and at night
- [ ] Ratios are never noisy
- [ ] Error counts include health checks but ratios do not
> Fifty errors is a disaster at low traffic and negligible at high traffic; a ratio normalises for volume. Ratios can still be noisy when traffic is very low, which is why alerts also use minimum volumes or longer windows. Excluding health checks is a separate decision about the denominator.
```

```quiz
Q: With a 99.9% SLO over 30 days, the error ratio is 1.44% for an hour. What is the burn rate?
- [ ] 1.44
- [ ] 0.144
- [x] 14.4
- [ ] 144
> Burn rate = error ratio / (1 - SLO) = 0.0144 / 0.001 = 14.4. At that pace the 30-day budget would last about 50 hours, and one hour consumes 2% of it, which is exactly the threshold of the standard fast-burn page.
```

```quiz
Q: Which change would make an error-rate dashboard hide a real outage?
- [ ] Adding a breakdown by region
- [ ] Measuring at the load balancer as well as in the application
- [x] Adding readiness-probe requests to the denominator
- [ ] Counting client timeouts as failures
> Probe requests almost always succeed, so adding them to the denominator dilutes the real error ratio. The other three changes make outages more visible: regional breakdowns expose local failures, edge metrics catch requests that never reach the app, and timeouts are failures users experience.
```

## Quick revision {#quick-revision}

- Error rate = failed / total over a window; compute it from counters with `rate()` on both sides.
- Numerator: `5xx`, timeouts, connection failures, correctness failures. Usually not expected `4xx` (track those separately).
- Denominator: valid user requests; exclude health checks and synthetic probes.
- Measure at the edge (load balancer) as well as in the app.
- **SLI** = good / valid events; **SLO** = target over a window; **SLA** = contract.
- Request-based availability weights failures by users affected; time-based counts bad minutes.
- 99.9% over 30 days = 0.1% budget = 43.2 minutes of full outage.
- **Error budget** = 1 - SLO; **burn rate** = error ratio / (1 - SLO). Burn rate 14.4 for 1 hour = 2% of budget.
- Alert with multi-window burn rates: page on fast burns (1h/5m, 6h/30m), ticket on slow burns (3d/6h).
- Break down by route, dependency, region and tenant; a global ratio hides local outages.

## Key takeaways {#key-takeaways}

- Error rate is a ratio, and its usefulness depends entirely on a written definition of what is bad and what is valid.
- Availability as an SLI counts good requests over valid requests, which weights each failure by the users it affected.
- The error budget turns an SLO into something a team can spend, and the burn rate tells you how fast you are spending it.
- Alert on burn rate over a long and a short window to catch real outages quickly without paging for blips or missing slow leaks.
- Look at error rate from the user's side: at the edge, per tenant and region, and including failures that never produced a status code.
