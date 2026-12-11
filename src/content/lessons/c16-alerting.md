---
summary: An alert wakes a person up, so every alert has to be worth it. You will learn how alerts flow from Prometheus rules through Alertmanager to a phone, why good alerts fire on user-visible symptoms, how to cut noise with grouping, inhibition and routing, how multi-window burn-rate alerts turn an SLO into pages, and how runbooks and escalation keep on-call sustainable.
difficulty: intermediate
minutes: 65
objectives:
  - Explain how an alerting rule moves through the pending and firing states and how Alertmanager groups, routes and deduplicates notifications
  - Choose symptom-based alerts over cause-based ones and justify which conditions should page, ticket or only appear on a dashboard
  - Reduce alert noise with for durations, grouping, inhibition, silences and severity-based routing
  - Calculate burn rates from an SLO and write multi-window, multi-burn-rate alert rules
  - Design runbooks and an escalation policy that keep on-call load sustainable
---

## Introduction

A dashboard only helps if someone is looking at it. At 3 am nobody is, so something has to notice that users are suffering and get a person's attention. That something is an **alert**: a condition evaluated continuously against telemetry that, when true, sends a notification to a human or a ticketing system.

Alerting sounds like the easy part of observability, a threshold and a phone number. In practice it is where teams most often get it wrong in both directions. Too few alerts and customers report the outage before you notice. Too many and engineers learn to ignore their pagers, so the one alert that matters is lost among forty that do not. That second failure, **alert fatigue**, is the more common one, and it is dangerous because it looks like diligence.

This lesson builds a working alerting setup on Prometheus and Alertmanager, then covers the design decisions that make it trustworthy: alert on symptoms, cut noise, use SLO burn rates, link runbooks, and run a sustainable on-call rotation. The same principles apply to Grafana Alerting, CloudWatch alarms or Datadog monitors.

## Before you start

- [[c16-prometheus]]: PromQL, rates and ratios, and recording rules. Alert expressions are PromQL.
- [[c16-grafana]]: dashboards that an alert should link to.
- [[c16-availability-sli]]: what a Service Level Indicator (SLI) and Service Level Objective (SLO) are. The burn-rate section relies on the idea of an error budget.

## The intuition

Think of a smoke detector. A good one has three properties: it goes off when there is a fire, it stays quiet when you make toast, and when it goes off everyone knows what to do (leave the building). A detector that shrieks at every piece of toast is soon taken off the ceiling with its battery removed, and then it misses the real fire.

Alerts are the same. **Sensitivity** (catching real problems), **precision** (not firing on harmless ones) and **actionability** (the person paged knows what to do) all matter, and a gain in one is often paid for in another. Most of this lesson is about getting all three at once. The analogy is imperfect in one useful way: a smoke detector has to detect the *cause*, smoke, because by the time the symptom (the house burning) is obvious it is too late. Software usually lets you watch the symptom directly, because users' failed requests are measurable within seconds.

## How alerts flow

```mermaid title="From an alerting rule to a person"
flowchart LR
  R["Alerting rule in Prometheus"] -->|"true for 'for' duration"| F[Firing alert]
  F -->|"sent to every Alertmanager"| AM[Alertmanager]
  AM --> D[Deduplicate replicas]
  D --> GR["Group by alertname, service"]
  GR --> IN[Inhibit and silence]
  IN --> RT{Route by labels}
  RT -->|"severity=page"| PD[PagerDuty / Opsgenie]
  RT -->|"severity=ticket"| TK[Ticket queue or Slack]
```

An **alerting rule** lives in a Prometheus rule file next to recording rules:

```yaml title="rules/orders-alerts.yml"
groups:
  - name: orders-api-alerts
    rules:
      - alert: OrdersHighErrorRatio
        expr: job:http_server_requests_errors:ratio_rate5m{job="orders-api"} > 0.05
        for: 5m
        keep_firing_for: 5m     # Prometheus 2.42+; stops a recovering alert from flapping
        labels:
          severity: page
          team: orders
        annotations:
          summary: "orders-api: {{ $value | humanizePercentage }} of requests failing"
          description: "5xx ratio above 5% for 5 minutes on {{ $labels.job }}."
          runbook_url: https://runbooks.example.com/orders/high-error-ratio
          dashboard: https://grafana.example.com/d/svc-red?var-service=orders-api
```

Every evaluation interval, Prometheus runs `expr`. Each series it returns is a separate alert instance with that series' labels plus the rule's `labels`. An instance that has just become true is **pending**. If it is still true after the `for` duration, it becomes **firing** and is sent to Alertmanager, and Prometheus keeps re-sending it while it fires. When the expression stops returning the series, the alert **resolves** (after `keep_firing_for`, if set). A rule without `for` fires on the first evaluation that matches, which pages people for one-scrape blips.

**Alertmanager** receives alerts and decides who hears about them. It:

1. **deduplicates** identical alerts from HA Prometheus replicas;
2. **groups** alerts sharing the `group_by` labels into one notification, waiting `group_wait` (30 s by default) to collect more, then sending updates for the group at most every `group_interval` (5 m by default) and repeating an unresolved one every `repeat_interval` (4 h by default);
3. **inhibits** alerts that are made redundant by another firing alert, and drops anything matched by a **silence**;
4. **routes** the notification through a tree of label matchers to a **receiver**: PagerDuty, Opsgenie, Slack, email or a webhook.

Annotations are human-facing text. Labels are for machines: routing, grouping and inhibition. Keep values such as the current error ratio out of labels, because a label that changes every evaluation creates a new alert each time.

## Alert on Symptoms, Not Causes {#c16-symptom-vs-cause}

**Alerting on symptoms** means paging on what users experience (requests failing, requests too slow, jobs not completing on time) rather than on internal conditions that *might* cause users to suffer (high CPU, a full disk, a restarted pod). Symptoms tell you that something needs a human now. Causes are what you look at once you know that.

### Why cause-based alerts fail

Cause-based alerts are attractive because they feel proactive: "CPU above 80%", "heap above 90%", "a pod restarted", "replication lag above 10 s". Each has two problems.

The first is **false positives**. CPU at 85% on a service that autoscales and still answers in 40 ms is not a problem; it is efficient use of money. A JVM heap at 92% just before a young GC is normal. A pod restart behind a load balancer with five replicas is invisible to users. Every one of these pages wakes someone up for nothing, and teaches them that pages can be ignored.

The second is **false negatives**. The list of possible causes is endless, and you only write alerts for the ones you have thought of. The outage that actually happens is a bad config flag, a certificate expiry at a dependency, a DNS change or a lock in the database: none of them high CPU. If you only alert on causes, novel failures go unnoticed until customers complain.

A symptom alert catches both. "More than 2% of checkout requests failed over the last 5 minutes" fires for a bad deploy, a database lock, an expired certificate or an overloaded pod alike, and it stays quiet when CPU is high but users are fine.

### Measure the symptom where users see it

Measure as close to the user as you can. A service's own metrics miss requests that never reached it: when the pods are all down, the pods report nothing. Load balancer or API gateway metrics, or a **synthetic probe** (Prometheus's blackbox_exporter calling the public endpoint every 30 seconds), catch that. Pair success-rate alerts with **absence** alerts (`absent(up{job="orders-api"})` or `up == 0` across all instances) so "no data" never looks like "no errors". For asynchronous work, the symptom is freshness: "the oldest unprocessed order is more than 10 minutes old" or "the nightly export has not succeeded in 26 hours".

### Where cause alerts still belong

Cause metrics are not useless; they belong at lower severity or on dashboards. Some causes predict a symptom that will arrive with no time to react, and those deserve a ticket or even a page: a disk filling at a rate that will fill it within four hours (`predict_linear(node_filesystem_avail_bytes[6h], 4*3600) < 0`), a TLS certificate expiring in 14 days, a queue whose consumers have all stopped. The test is whether a human *must* act before the symptom appears. If the system will recover on its own, or users will not notice, it is a dashboard panel, not an alert.

A useful policy is three levels:

| Level | When | Example |
|---|---|---|
| **Page** | Users are affected now, or will be soon, and a human must act | SLO burn rate high; endpoint down; disk full in under 4 h |
| **Ticket** | Needs attention within a working day | Certificate expires in 14 days; slow budget burn; error rate up slightly |
| **Dashboard only** | Useful during investigation | CPU, heap, GC, pod restarts, pool usage |

```quiz
Q: Which of these is the best candidate for a page?
- [ ] CPU above 85% on any pod for 10 minutes
- [ ] A pod restarted in a deployment of six replicas
- [x] More than 2% of checkout requests returned 5xx over the last 10 minutes, measured at the load balancer
- [ ] JVM heap above 90%
> The checkout error ratio is a direct measure of customer harm, and measuring at the load balancer includes requests that never reached a healthy pod. The others are causes that are often harmless; they belong on the dashboard you open after the page.
```

## Alert Noise, Fatigue & Routing {#c16-alert-noise}

**Alert noise** is any notification that does not need the person who receives it to do something: duplicates, flapping alerts, harmless conditions, and alerts sent to the wrong team. **Alert fatigue** is what noise does to people: after enough false alarms, responders acknowledge pages without looking, mute channels and stop trusting the system. The fix is partly better alert *rules* (the previous section) and partly better *delivery*: grouping, inhibition, silences and routing.

### Measuring noise

Treat alerts as a product with users. For each alert, track how often it fired, and of those, how often someone actually took action. Teams that review this weekly often find that a few rules produce most of the pages and almost none of the actions. A common rule of thumb from Google's SRE practice is that an on-call shift should see at most about two incidents, so that each can be handled properly and followed up. If your pager rings ten times a night, something is wrong with the alerts, not just the system.

### Stopping flapping

A **flapping** alert fires and resolves over and over as a value wobbles around the threshold. Three tools stop it:

- **`for`**: the condition must hold for a duration before firing (5–10 minutes is common for pages).
- **Longer windows**: `rate(...[5m])` instead of `[1m]` smooths short spikes.
- **`keep_firing_for`** (Prometheus 2.42+) or **hysteresis**: once firing, the alert stays firing for a while, or uses a lower threshold to resolve than to fire, so it does not resolve and refire every minute.

Each one also delays detection, which is a real trade-off. Burn-rate alerts in the next section handle it more systematically.

### Grouping

When a database fails, forty services may start failing at once. Without grouping that is forty pages. Alertmanager's `group_by` bundles alerts with the same values of the listed labels into one notification:

```yaml title="alertmanager.yml"
route:
  receiver: default-slack
  group_by: [alertname, cluster, service]
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  routes:
    - matchers: [severity="page", team="orders"]
      receiver: orders-pagerduty
      continue: true            # also evaluate later routes
    - matchers: [severity="page", team="orders"]
      receiver: orders-slack
    - matchers: [severity="ticket"]
      receiver: jira-webhook
      group_by: [alertname]
      repeat_interval: 24h

inhibit_rules:
  # If a whole cluster is unreachable, don't also page for each service in it
  - source_matchers: [alertname="ClusterUnreachable"]
    target_matchers: [severity="page"]
    equal: [cluster]

receivers:
  - name: default-slack
    slack_configs: [{ channel: '#alerts', api_url_file: /etc/am/slack-url }]
  - name: orders-pagerduty
    pagerduty_configs: [{ routing_key_file: /etc/am/pd-orders-key }]
  - name: orders-slack
    slack_configs: [{ channel: '#orders-alerts', api_url_file: /etc/am/slack-url }]
  - name: jira-webhook
    webhook_configs: [{ url: http://jira-bridge:8080/alert }]
```

Read the route tree top-down. Every alert enters the root route. Child routes are checked in order and the first that matches wins, unless it sets `continue: true`, in which case matching carries on. Here an orders page goes to PagerDuty *and* to the team's Slack channel; tickets go to a webhook with less frequent repeats; anything unmatched goes to the default channel. The receiver credentials are read from files rather than written into the config. Validate a config before deploying with `amtool check-config alertmanager.yml`.

### Inhibition and silences

An **inhibition rule** mutes target alerts while a source alert is firing, if the labels in `equal` match. Above, when `ClusterUnreachable` fires for `cluster="eu-1"`, every other page in `eu-1` is suppressed, because they are consequences of the one real problem.

A **silence** is a temporary, manual mute: label matchers plus a start and end time and a comment, created in the Alertmanager UI or with `amtool silence add`. Use it for planned maintenance or for an incident already being handled. Always give it an expiry, so a forgotten silence does not hide the next real outage.

### Routing to the right people

An alert should reach the team that owns the service, with a severity that matches the response it needs. Put `team` and `severity` labels on every rule (or derive `team` from a service ownership label during relabeling), route by them, and send only `severity="page"` to a paging service. A page that goes to a shared channel "for everyone" is a page for no one.

```quiz
Q: A shared Redis cluster fails and 25 services fire their own error-ratio alerts within a minute. Which Alertmanager feature most directly turns this into one page about the real problem?
- [ ] A longer `repeat_interval`
- [x] An inhibition rule that mutes dependent service pages while a `RedisDown` alert is firing for the same cluster
- [ ] A silence created after the first page arrives
- [ ] Removing the `for` clause from the service alerts
> Inhibition suppresses alerts that are consequences of another firing alert, automatically and only while it fires. Grouping by `alertname` would still send one notification per service group, a repeat interval only affects re-sends, and a manual silence comes too late and may outlive the incident.
```

## Multi-Window Burn-Rate Alerts {#c16-burn-rate-alerts}

A **burn-rate alert** pages based on how fast a service is using up its **error budget**, the amount of failure its SLO allows, instead of on a fixed error threshold. **Multi-window** means each alert checks the burn rate over a long window (to be sure the problem is real and significant) and a short window (to be sure it is still happening). This is the approach described in Google's *Site Reliability Workbook*, and it gives the best mix of fast detection and few false alarms of the common methods.

### Error budgets and burn rate

Suppose checkout has an SLO of **99.9% of requests succeed over 30 days**. The error budget is the remaining 0.1%: over 30 days, one request in a thousand may fail without breaking the promise.

The **burn rate** is how fast you are spending that budget compared with spending it exactly evenly over the 30 days:

> burn rate = observed error ratio / (1 − SLO)

An error ratio of 0.1% is a burn rate of 1: the budget lasts exactly 30 days. An error ratio of 1.44% is a burn rate of 14.4: at that pace the budget is gone in 30 days / 14.4 ≈ 50 hours. Over a window of length *w*, the fraction of the monthly budget consumed is burn rate × *w* / 30 days.

### Why a plain threshold is not enough

"Page if error ratio > 0.1% for 5 minutes" fires on every small blip, though a 5-minute blip at 0.2% uses a tiny fraction of the budget. Raising the threshold to 5% misses a slow leak at 0.5% that will quietly consume the entire budget in six days. Burn rates tie the threshold to how much of the budget is at risk, so a severe problem pages quickly and a mild one creates a ticket.

### The standard policy

The *Workbook*'s recommended thresholds for a 30-day, 99.9% SLO are:

```js title="burn-rate-policy.js"
const slo = 0.999;
const budget = 1 - slo;                 // allowed error ratio
const windowHours = 30 * 24;            // 720 h SLO window

const policies = [
  { name: 'page (fast)', burn: 14.4, longH: 1 },
  { name: 'page (slow)', burn: 6, longH: 6 },
  { name: 'ticket', burn: 1, longH: 72 },
];

for (const p of policies) {
  const consumed = (p.burn * p.longH) / windowHours;
  const errorRatio = p.burn * budget;
  const exhaustH = windowHours / p.burn;
  console.log(
    `${p.name.padEnd(12)} burn ${String(p.burn).padEnd(4)} ` +
    `error ratio > ${(errorRatio * 100).toFixed(2)}%  ` +
    `budget used in ${p.longH}h: ${(consumed * 100).toFixed(0)}%  ` +
    `empty in ${exhaustH.toFixed(0)}h`
  );
}
```

```output
page (fast)  burn 14.4 error ratio > 1.44%  budget used in 1h: 2%  empty in 50h
page (slow)  burn 6    error ratio > 0.60%  budget used in 6h: 5%  empty in 120h
ticket       burn 1    error ratio > 0.10%  budget used in 72h: 10%  empty in 720h
```

The thresholds are chosen backwards from the budget: "page when 2% of the month's budget is spent in one hour", "page when 5% is spent in six hours", "ticket when 10% is spent in three days". The burn rates 14.4, 6 and 1 are what those percentages work out to. Change the SLO and the error-ratio thresholds change with it; the burn rates stay the same.

### Adding the short window

A 1-hour window has a problem: after the problem is fixed, the 1-hour error ratio stays above the threshold for most of an hour, so the alert keeps firing after recovery. Adding a **short window**, conventionally 1/12 of the long one, makes the alert require *both*: the budget has been burning fast for the last hour *and* it is still burning in the last 5 minutes. The alert then resolves within minutes of the fix.

| Severity | Long window | Short window | Burn rate |
|---|---|---|---|
| Page | 1 h | 5 m | 14.4 |
| Page | 6 h | 30 m | 6 |
| Ticket | 3 d | 6 h | 1 |

### Writing the rules

First, recording rules for the error ratio at each window, so the alert expressions stay cheap (shown for two windows; add `30m`, `6h` and `3d` the same way):

```yaml title="rules/checkout-slo.yml"
groups:
  - name: checkout-slo-recording
    rules:
      - record: job:slo_errors_per_request:ratio_rate5m
        expr: |
          sum by (job) (rate(http_server_requests_seconds_count{job="checkout",status=~"5.."}[5m]))
          /
          sum by (job) (rate(http_server_requests_seconds_count{job="checkout"}[5m]))
      - record: job:slo_errors_per_request:ratio_rate1h
        expr: |
          sum by (job) (rate(http_server_requests_seconds_count{job="checkout",status=~"5.."}[1h]))
          /
          sum by (job) (rate(http_server_requests_seconds_count{job="checkout"}[1h]))

  - name: checkout-slo-alerts
    rules:
      - alert: CheckoutErrorBudgetBurn
        expr: |
          (
            job:slo_errors_per_request:ratio_rate1h{job="checkout"} > (14.4 * 0.001)
            and
            job:slo_errors_per_request:ratio_rate5m{job="checkout"} > (14.4 * 0.001)
          )
          or
          (
            job:slo_errors_per_request:ratio_rate6h{job="checkout"} > (6 * 0.001)
            and
            job:slo_errors_per_request:ratio_rate30m{job="checkout"} > (6 * 0.001)
          )
        for: 2m
        labels:
          severity: page
          team: checkout
        annotations:
          summary: "checkout is burning its 30-day error budget too fast"
          runbook_url: https://runbooks.example.com/checkout/error-budget-burn
```

`and` keeps a series from the left side only if the right side has a series with the same labels, which is why both sides aggregate to `job`. A short `for` avoids reacting to a single evaluation; the windows already provide most of the smoothing. The ticket-level rule (3 d and 6 h at burn rate 1) is a separate alert with `severity: ticket`. Tools such as Sloth and Pyrra generate all of these rules from a short SLO definition, which avoids copy-paste errors in the thresholds.

### Limits

Burn-rate alerts need enough traffic: at 20 requests an hour, one failure is a 5% error ratio and a burn rate of 50. Low-traffic services need longer windows, synthetic traffic or a minimum request count (`and sum(rate(x[1h])) > 1`). They also only cover what the SLI measures, so keep absence and synthetic-probe alerts for "no traffic at all".

```quiz
Q: A service has a 99.9% SLO over 30 days. Its error ratio has been 1.5% for the last hour and 1.6% for the last 5 minutes. Does the fast-burn page (14.4x over 1 h and 5 m) fire?
- [ ] No, because 1.5% is well under the 5% threshold most teams use
- [x] Yes: the threshold is 14.4 × 0.1% = 1.44%, and both windows are above it
- [ ] No, because the short window must be at least 14.4 times the long window
- [ ] Yes, but only if the ratio stays there for 30 days
> The error-ratio threshold is the burn rate times the error budget: 14.4 × 0.001 = 0.0144. Both 1.5% and 1.6% exceed it, so the condition is true; at that pace the whole month's budget would be gone in about two days.
```

## Runbooks Linked from Alerts {#c16-runbook-links}

A **runbook** is a short document that tells the person who was just paged what the alert means and what to do about it. **Linking** it from the alert, through a `runbook_url` annotation that appears in the PagerDuty or Slack notification, means the responder opens the right page in one click, at 3 am, without searching a wiki.

### Why every page needs one

An alert that fires without context forces the responder to reconstruct, from scratch and under pressure, what the rule measures, how bad it is, and where to look. The person who wrote the alert knew all that; a runbook writes it down. Runbooks also expose bad alerts. If you cannot write a useful "what to do" for an alert, it is probably not actionable and should not page.

### What a good runbook contains

Keep it short enough to read in two minutes, and put the most urgent information first:

1. **What this alert means**, in one or two sentences, including what users experience ("customers see a 500 error on checkout").
2. **Severity and impact**: why it pages, and how to judge how bad it is right now (links to the SLO and service dashboard, already filtered by variables).
3. **First checks**: the three or four things most likely to be wrong, in order, each with the exact query, dashboard or command. For example: was there a deploy in the last hour (deploy annotations); is a dependency failing (dependency row); is the database pool saturated.
4. **Mitigations**: safe actions that reduce harm before the root cause is known: roll back the last release, fail over a region, disable a feature flag, scale out. Say who is allowed to do each and how.
5. **Escalation**: who to call if this does not work, and which other teams own the dependencies.
6. **Background**: links to the alert rule's source, past incidents and architecture notes.

### Keeping runbooks alive

Runbooks rot as systems change, so treat them like code. Store them next to the alert rules (Markdown in the same repository, or a wiki page whose URL is checked by CI), require a `runbook_url` on every alert with `severity: page` in a CI check, and update the runbook as part of every incident follow-up in which it was wrong or missing. Templates make links precise: Prometheus annotations support Go templating, so `{{ $labels.job }}` can fill a dashboard link with the failing service.

Automation is the end state for many steps. If a runbook says "restart the stuck consumer" every time, consider making the system do that itself, and keep the alert for the cases automation cannot fix.

```quiz
Q: During an alert review, a team cannot write any useful "what to do" steps for their `PodRestarted` page. What does this most likely indicate?
- [ ] The runbook should say "investigate" and link to the dashboard
- [x] The alert is not actionable as a page, and should be demoted to a dashboard panel or ticket, or replaced by a symptom alert
- [ ] The alert needs a shorter `for` duration
- [ ] Runbooks are only needed for database alerts
> A page asks a human to do something now. If nobody can say what that is, the alert is noise; the restart is either harmless or will show up as a user-facing symptom, which a symptom alert covers better.
```

## Pager Hygiene & Escalation {#c16-pager-hygiene}

**Pager hygiene** is the ongoing work of keeping on-call load reasonable: pruning bad alerts, reviewing what fired, and making sure each page is real and actionable. **Escalation** is the policy that guarantees a page is answered: if the first person does not acknowledge it in time, the next person is notified, and so on. Together they decide whether on-call is sustainable or burns people out.

### Escalation policies

Paging tools such as PagerDuty, Opsgenie and Grafana OnCall hold **schedules** (who is on call when) and **escalation policies** (who is notified, in what order, after what delay). A typical policy:

1. Notify the primary on-call engineer (push, then SMS, then phone call).
2. If not acknowledged in 5–15 minutes, notify the secondary.
3. If still not acknowledged, notify the team lead or engineering manager.

**Acknowledging** stops escalation and tells everyone someone is on it; it is not the same as resolving. Primary and secondary should not be the same person, and schedules should cover handovers across time zones ("follow the sun") where the team allows it, so nobody is routinely woken at night.

For large incidents, escalation also means *bringing in other people*: the owning teams of failing dependencies, an incident commander to coordinate, and someone to communicate with customers. That process belongs to incident management ([[c16-incident-debugging]]), but the alert and runbook should make the first step obvious.

### Hygiene practices

- **Review every page.** At the end of each shift or week, list every page with its outcome: action taken, false positive, duplicate, or not actionable. Delete or demote alerts that are rarely actionable; fix thresholds that fire too early.
- **Track load.** Pages per shift, pages outside working hours and time to acknowledge are the on-call team's own SLIs. Rising numbers mean reliability work should take priority over features.
- **Own every alert.** Each rule has a `team` label and an owner who reviews it. Orphaned alerts from people who have left are a major source of noise.
- **Use severities honestly.** "Critical" should mean a human must act now. If everything is critical, nothing is.
- **Expire silences and maintenance windows.** A silence with no end date hides the next outage.
- **Test the path.** Use the dead man's switch from [[c16-prom-ha]] and periodic test pages so a broken PagerDuty integration is found on a Tuesday afternoon, not during an outage.
- **Protect people.** Compensate or give time off after night pages, keep rotations large enough (often six or more people) that each shift comes round rarely, and treat on-call feedback as a reliability input.

### Closing the loop

Each real incident should end with a blameless review ([[c16-post-incident-telemetry]]) that asks: did the right alert fire, early enough, to the right people, with a useful runbook? Each "no" becomes a follow-up: a missing symptom alert, a noisy cause alert to remove, a runbook step to add. Over time this loop is what makes the pager trustworthy.

```quiz
Q: The primary on-call engineer's phone is off during a page. With a well-configured escalation policy, what happens?
- [ ] The alert waits in Alertmanager until the engineer's phone is back on
- [x] After the acknowledgement timeout the paging tool notifies the secondary, then the next level, until someone acknowledges
- [ ] Alertmanager automatically resolves the alert after `repeat_interval`
- [ ] The alert is silenced until the next shift
> Escalation exists for exactly this case: an unacknowledged page moves up the chain after a set delay. Alertmanager's repeat interval only re-sends notifications; it does not change who receives them or resolve anything.
```

## In real systems

A mature setup looks like this. Each service has two or three SLOs (availability and latency of its key user journeys), with burn-rate pages and tickets generated from SLO definitions by a tool such as Sloth or Pyrra. Absence and synthetic-probe alerts cover "completely down". A short list of cause alerts that predict imminent harm (disk filling, certificates expiring, queues with no consumers) creates tickets or, rarely, pages. Everything else is on dashboards.

Alertmanager runs as a three-node cluster, routes by `team` and `severity`, groups by service, inhibits dependent alerts when a cluster or shared dependency is down, and sends pages to PagerDuty or Opsgenie and everything else to Slack or a ticket queue. Every page carries a runbook and a dashboard link. A weekly on-call review prunes noise, and incident reviews add missing alerts.

## Trade-offs and alternatives

Alerting always trades **detection time**, **precision** and **recall**. A short `for` and short windows catch problems quickly but page more often for blips; long windows are precise but slow. Burn-rate alerts with multiple windows are the best general compromise but need an SLO, decent traffic and more rules. Static thresholds are simpler and fine for clear limits such as disk space.

Prometheus with Alertmanager is the common open-source choice. **Grafana Alerting** (the unified alerting system, default since Grafana 9; legacy dashboard alerts were removed in Grafana 11) can evaluate rules on any data source and has its own notification policies modelled on Alertmanager. Cloud alarms such as CloudWatch ([[c15-cloudwatch]]) and SaaS monitors such as Datadog's work the same way conceptually; the design principles in this lesson apply to all of them.

## Common mistakes

- **Paging on causes.** CPU, heap and restarts page people for harmless conditions and miss novel failures. Page on symptoms; put causes on dashboards.
- **No `for` clause.** One bad scrape pages someone. Add `for`, and consider `keep_firing_for`.
- **Thresholds on counts.** "More than 100 errors per minute" pages at peak traffic and misses a total outage at night. Use ratios.
- **Treating "no data" as healthy.** A dead service reports no errors. Add `absent()` and synthetic probes.
- **Changing values in labels.** Putting `{{ $value }}` in a label creates a new alert every evaluation. Use annotations.
- **No runbook, no owner.** Responders waste the first fifteen minutes; nobody prunes the rule.
- **Everything is critical.** Severity stops meaning anything and real pages are ignored.
- **Silences without end dates.** They outlive the maintenance and hide the next outage.

## Interview perspective

**"What makes a good alert?"** It reflects user-visible harm, it is actionable, it reaches the owning team, and it has a runbook. Strong answers mention symptom versus cause, ratios not counts, `for` durations and measuring at the edge.

**"How would you alert on an SLO?"** Compute the error budget, express thresholds as burn rates, and use multi-window rules: 14.4x over 1 h and 5 m, 6x over 6 h and 30 m for pages, 1x over 3 d and 6 h for tickets. Be ready to derive 14.4 (2% of a 30-day budget in one hour) and to explain the short window's job (fast reset).

**"How do you reduce alert fatigue?"** Measure actionability, delete or demote noisy alerts, group and inhibit in Alertmanager, route by team and severity, and run regular reviews. Follow-up: "What about a dependency outage that pages 25 teams?" Inhibition based on the dependency alert, and grouping.

**"What is Alertmanager's role versus Prometheus's?"** Prometheus evaluates rules and sends firing alerts; Alertmanager deduplicates, groups, inhibits, silences and routes them to receivers.

## Practice

1. For a 99.5% SLO over 30 days, calculate the error-ratio thresholds for burn rates 14.4, 6 and 1.
2. Rewrite `HighCPU > 85% for 5m` as a page that reflects user harm for an API service, and say where the CPU signal should go instead.
3. Write an Alertmanager inhibition rule that mutes all `team="payments"` pages while `PaymentsDatabaseDown` is firing in the same region.
4. Write a runbook outline for `CheckoutErrorBudgetBurn` with the first three checks.
5. Your team had 31 pages last week, and 4 led to action. Plan the next two weeks of alert hygiene.

> [!HINT] Hint for exercise 1
> The error budget is 0.5%, so the thresholds are 14.4 × 0.005, 6 × 0.005 and 1 × 0.005.

## Quick revision {#quick-revision}

- Alerting rule: `expr` returns series; each is an alert instance; pending until `for` elapses, then firing; resolves when the series disappears (after `keep_firing_for`, Prometheus 2.42+). Labels route; annotations describe.
- Alertmanager: deduplicate → group (`group_by`, `group_wait` 30 s, `group_interval` 5 m, `repeat_interval` 4 h defaults) → inhibit and silence → route tree (first match, `continue`) → receivers.
- Page on symptoms (failed or slow user requests, freshness, absence) measured near the user; causes go to dashboards or tickets unless they predict imminent harm (disk full in hours, certificate expiry).
- Noise: measure actionability; `for`, longer windows, hysteresis; grouping, inhibition, expiring silences; route by `team` and `severity`.
- Burn rate = error ratio / (1 − SLO). Standard 30-day policy: 14.4x (1 h and 5 m) page, 6x (6 h and 30 m) page, 1x (3 d and 6 h) ticket = 2%, 5%, 10% of budget. Short window resets the alert quickly after recovery. Needs enough traffic.
- Runbook: meaning and user impact, severity, first checks, mitigations, escalation, background; linked through `runbook_url`; required for every page; updated after incidents.
- On-call: escalation policies (primary → secondary → lead), acknowledge vs resolve, weekly page reviews, owners for every alert, honest severities, tested paging path, sustainable rotations.

## Key takeaways {#key-takeaways}

- An alert is a request for a human's attention; every page must reflect real user harm and be actionable.
- Symptom-based alerts catch novel failures and ignore harmless causes; cause metrics belong on dashboards.
- Alertmanager's grouping, inhibition, silences and routing turn a storm of alerts into one notification to the right team.
- Multi-window burn-rate alerts tie paging to the SLO's error budget, catching both sharp outages and slow leaks with few false alarms.
- Runbooks and escalation policies make the response fast and reliable, and regular hygiene keeps on-call sustainable.
