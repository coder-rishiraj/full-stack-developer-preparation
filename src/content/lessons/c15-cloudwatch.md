---
summary: CloudWatch is where AWS workloads report numbers, write logs and raise alarms, and CloudTrail is where AWS records who did what to your account. You will learn how metrics, statistics and alarms really evaluate, how to run CloudWatch Logs and Logs Insights, how CloudTrail differs from CloudWatch, and how Synthetics, Trusted Advisor and AWS Health complete the operations picture.
difficulty: intermediate
minutes: 75
objectives:
  - Explain namespaces, dimensions, periods and statistics, and choose the right statistic for an alarm
  - Configure alarms with evaluation periods, datapoints to alarm and missing-data handling, and wire them to actions
  - Organise application logs in log groups with retention, query them with Logs Insights and turn them into metrics
  - Distinguish CloudTrail from CloudWatch and use each to answer an operational or security question
  - Design canaries that detect user-visible failures before customers report them
  - Describe what Trusted Advisor and AWS Health report and how to act on their findings
---

## Introduction

A service running on AWS can fail in many ways that nobody sees at first: CPU pinned at 100 percent, a queue backlog growing, a slow database query pushing latency up, an expired certificate, a colleague's change to a security group. Without measurements you find out when customers complain. With measurements but no alerts you find out when someone happens to look at a graph.

**Amazon CloudWatch** is AWS's built-in monitoring service. It collects three kinds of signals. **Metrics** are numbers over time, such as CPU utilisation every minute. **Logs** are the text lines your applications and AWS services write. **Alarms** watch metrics and act when they cross a threshold: email someone, page the on-call engineer, add servers. Almost every AWS service sends metrics to CloudWatch automatically, and Lambda, ECS and API Gateway send their logs there by default, so CloudWatch is where operations on AWS begins.

Next to it sit services that answer different questions. **AWS CloudTrail** records every API call made in your account, answering "who changed this, and when?". **CloudWatch Synthetics** runs scripted checks against your endpoints around the clock. **Trusted Advisor** inspects your account for waste, risk and limits, and **AWS Health** tells you when AWS itself has a problem that affects you.

This lesson teaches each of these, with the most depth on metrics, alarms and logs, the parts a backend engineer uses daily.

## Before you start

- [[c16-metrics]] — what a metric, counter and gauge are, independent of any vendor.
- [[c16-structured-logging]] — why JSON logs are easier to query; CloudWatch Logs Insights benefits directly.
- [[c15-iam]] — CloudTrail records IAM identities, and CloudWatch access is governed by IAM.
- [[c15-sns]] — alarms usually notify through SNS topics.
- [[c15-ec2]] and [[c15-auto-scaling]] — examples use EC2 metrics and scaling policies.

## The intuition

Think of a hospital ward. Each patient is wired to monitors that record pulse and blood pressure every minute: those are **metrics**. Nurses write notes in each patient's chart throughout the day: those are **logs**. The monitors beep when a reading stays out of range for long enough: that is an **alarm**, and the "for long enough" part stops one twitchy reading from waking the doctor. Separately, the ward's door log records every person who entered and what they did to the equipment: that is **CloudTrail**. A nurse who walks the corridor every five minutes checking that each call button works is a **canary**.

The analogy has a limit: a hospital monitor stores every reading forever in the chart. CloudWatch stores fine-grained metric data only for a short time and keeps coarser averages longer, which affects how far back you can zoom in.

## Metrics, Alarms & Dashboards {#c15-cloudwatch-metrics-alarms}

A CloudWatch **metric** is a time-ordered series of numeric data points, such as an EC2 instance's CPU utilisation each minute. An **alarm** watches one metric (or a calculation over several) and changes state when the values cross a threshold for a set number of periods, triggering actions. A **dashboard** is a saved page of graphs and numbers for those metrics. Together they turn "is the system healthy?" from a guess into a measurement.

### What identifies a metric

Every metric has three parts that together identify it:

- A **namespace**, a container that groups related metrics. AWS services use `AWS/<service>`, such as `AWS/EC2`, `AWS/SQS`, `AWS/ApplicationELB`. Your own metrics use any other name, such as `CareerDuo/Checkout`.
- A **metric name**, such as `CPUUtilization` or `ApproximateAgeOfOldestMessage`.
- Zero or more **dimensions**, name-value pairs that say which thing the number is about: `InstanceId=i-0abc...`, `QueueName=orders`. Up to 30 dimensions are allowed per metric.

The same name with different dimensions is a *different metric*. `CPUUtilization` for instance A and for instance B are two separate series, and CloudWatch does not add them up unless you ask with metric math or the service publishes an aggregate (EC2 also publishes per-Auto Scaling group values under the `AutoScalingGroupName` dimension, for example). This matters for cost too: each unique combination of namespace, name and dimension values is a separately billed custom metric, so putting a user id or request id in a dimension creates millions of metrics ([[c16-high-cardinality-labels]] explains this problem in general).

### Resolution, periods and retention

Data points arrive at a **resolution**. AWS services typically publish every minute; EC2 publishes every five minutes by default (**basic monitoring**) and every minute if you enable **detailed monitoring** (extra charge). Your own metrics are **standard resolution** (one-minute granularity) unless you publish them as **high resolution**, which keeps one-second granularity.

When you graph or alarm, you choose a **period**, the time bucket over which data points are aggregated: 1 minute, 5 minutes, 1 hour. CloudWatch then keeps data for 15 months in total, but rolls it up as it ages:

| Data point granularity | Kept for |
|---|---|
| Under 60 seconds (high resolution) | 3 hours |
| 60 seconds | 15 days |
| 5 minutes | 63 days |
| 1 hour | 455 days (15 months) |

So you can zoom to one-minute detail for an incident from last week, but an incident from three months ago shows only hourly points.

### Statistics: average lies

A **statistic** is how the data points in one period are combined: `Average`, `Sum`, `Minimum`, `Maximum`, `SampleCount`, or a **percentile** such as `p99` (the value 99 percent of samples are at or below). Choosing the statistic is where many alarms go wrong.

For a count, such as `RequestCount` or `NumberOfMessagesSent`, you almost always want `Sum` per period. For a utilisation like CPU, `Average` across the period is usually fine, with `Maximum` to catch spikes. For **latency**, `Average` is misleading: if 97 requests take 80 ms and 3 take 2.5 seconds, the average is about 150 ms, which looks healthy, while 3 percent of your users wait 2.5 seconds. Percentiles such as `p95` and `p99` describe the slow tail that users actually feel; [[c16-p50-p95-p99]] covers why.

The program below models one latency alarm with a threshold of 1,000 ms on `p99`, evaluating **3 out of 5** one-minute periods. It is a simulation of CloudWatch's evaluation, not a call to AWS.

```java title="AlarmEvaluation.java"
import java.util.*;

public class AlarmEvaluation {
    // One period's latency samples (ms). Most requests are fast; a few are very slow.
    static double[] period(int slowCount) {
        double[] samples = new double[100];
        for (int i = 0; i < 100; i++) samples[i] = i < slowCount ? 2500 : 80;
        return samples;
    }

    static double average(double[] s) {
        return Arrays.stream(s).average().orElse(0);
    }

    static double percentile(double[] s, double p) {
        double[] sorted = s.clone();
        Arrays.sort(sorted);
        int rank = (int) Math.ceil(p / 100.0 * sorted.length); // nearest-rank method
        return sorted[rank - 1];
    }

    public static void main(String[] args) {
        int[] slowPerPeriod = {0, 2, 3, 0, 4, 5};   // slow requests in each 1-minute period
        double threshold = 1000;                     // ms
        int datapointsToAlarm = 3, evaluationPeriods = 5;

        Deque<Boolean> window = new ArrayDeque<>();
        for (int t = 0; t < slowPerPeriod.length; t++) {
            double[] s = period(slowPerPeriod[t]);
            double avg = average(s), p99 = percentile(s, 99);
            window.addLast(p99 > threshold);
            if (window.size() > evaluationPeriods) window.removeFirst();
            long breaching = window.stream().filter(b -> b).count();
            String state = breaching >= datapointsToAlarm ? "ALARM" : "OK";
            System.out.printf("minute %d  avg=%6.1f  p99=%6.1f  breaching %d of %d  -> %s%n",
                    t, avg, p99, breaching, window.size(), state);
        }
    }
}
```

```output
minute 0  avg=  80.0  p99=  80.0  breaching 0 of 1  -> OK
minute 1  avg= 128.4  p99=2500.0  breaching 1 of 2  -> OK
minute 2  avg= 152.6  p99=2500.0  breaching 2 of 3  -> OK
minute 3  avg=  80.0  p99=  80.0  breaching 2 of 4  -> OK
minute 4  avg= 176.8  p99=2500.0  breaching 3 of 5  -> ALARM
minute 5  avg= 201.0  p99=2500.0  breaching 4 of 5  -> ALARM
```

Two things stand out. First, the average never rises above about 200 ms, so an `Average > 1000` alarm would stay quiet through the whole episode even though up to one request in twenty takes 2.5 seconds. The `p99` reveals it immediately. Second, the alarm does not fire at minute 1 or 2, when the first slow periods appear, and the healthy minute 3 does not reset anything. It fires at minute 4, when 3 of the last 5 periods breach. That is the **M out of N** rule at work, and it is how you make an alarm tolerant of single blips without missing a sustained problem. (A real alarm also starts in `INSUFFICIENT_DATA` until it has enough data; the model simplifies that to `OK`.)

### How an alarm evaluates

A **metric alarm** has these settings:

- **Metric, statistic and period**: for example `p99` of `TargetResponseTime` over 60 seconds.
- **Threshold and comparison**: `GreaterThanThreshold 1`, in the metric's unit (seconds here). Instead of a static threshold you can use an **anomaly detection** band, which CloudWatch learns from the metric's history, including daily and weekly patterns, and alarm when the value leaves the band.
- **Evaluation periods (N)** and **datapoints to alarm (M)**: alarm when M of the last N periods breach. M = N = 1 is the most sensitive; 3 of 5 is a common compromise.
- **Missing data treatment**: what an absent data point counts as. `missing` (the default) ignores it when possible, `notBreaching` treats it as good, `breaching` treats it as bad, and `ignore` keeps the current state. A metric that only exists when errors happen, such as an error count, should usually treat missing data as `notBreaching`; a heartbeat metric whose absence means the service is dead should treat it as `breaching`.

An alarm is always in one of three **states**: `OK`, `ALARM` or `INSUFFICIENT_DATA` (not enough data to decide, common right after creation or for a metric that stopped reporting). **Actions** run on state transitions, not continuously:

- **SNS notifications**, which fan out to email, chat or a paging tool ([[c15-sns]]).
- **Auto Scaling actions**, which run a scaling policy ([[c15-asg-policies]]).
- **EC2 actions**: stop, terminate, reboot or recover an instance.
- **Systems Manager** actions such as creating an OpsItem or incident.

A **composite alarm** combines other alarms with a boolean rule, for example `ALARM(HighLatency) AND ALARM(HighErrorRate)`. It is a good tool against alert noise: page a human only when the composite fires, while the component alarms only record state.

Here is a latency alarm on an Application Load Balancer created with the CLI. It notifies an SNS topic both when it fires and when it recovers.

```bash title="create-alarm.sh"
aws cloudwatch put-metric-alarm \
  --alarm-name checkout-p99-latency \
  --namespace AWS/ApplicationELB \
  --metric-name TargetResponseTime \
  --dimensions Name=LoadBalancer,Value=app/checkout-alb/50dc6c495c0c9188 \
  --extended-statistic p99 \
  --period 60 \
  --evaluation-periods 5 \
  --datapoints-to-alarm 3 \
  --threshold 1 \
  --comparison-operator GreaterThanThreshold \
  --treat-missing-data notBreaching \
  --alarm-actions arn:aws:sns:eu-west-1:123456789012:oncall \
  --ok-actions arn:aws:sns:eu-west-1:123456789012:oncall \
  --alarm-description "p99 > 1s on checkout. Runbook: https://wiki.example.com/checkout-latency"
```

Percentiles use `--extended-statistic` rather than `--statistic`. `TargetResponseTime` is reported in seconds, so the threshold is `1`. Putting a runbook link in the description means the notification tells the responder what to do ([[c16-runbook-links]]).

### Custom metrics

AWS metrics describe infrastructure. Business and application health (orders placed, payment failures, cache hit rate) needs **custom metrics**, which you publish in one of three ways:

1. **`PutMetricData` API**, from the SDK or CLI. Simple, but each call costs money and adds latency, so batch values rather than calling once per request.
2. **The CloudWatch agent**, which runs on EC2 or on-premises servers to publish memory and disk metrics (EC2 does not report those by itself, because they live inside the guest OS) and can also receive StatsD and collectd metrics.
3. **Embedded Metric Format (EMF)**, a JSON log format. Your application writes a structured log line; CloudWatch Logs extracts metrics from it asynchronously. There is no API call in the request path, and the log line remains queryable.

```json title="One EMF log line that creates an OrderValue metric"
{
  "_aws": {
    "Timestamp": 1765444502000,
    "CloudWatchMetrics": [{
      "Namespace": "CareerDuo/Checkout",
      "Dimensions": [["PaymentMethod"]],
      "Metrics": [{ "Name": "OrderValue", "Unit": "None" }]
    }]
  },
  "PaymentMethod": "card",
  "OrderValue": 59.90,
  "orderId": "4211"
}
```

`orderId` is not a dimension, so it does not create a new metric per order, but it stays in the log line for searching. In Spring Boot, Micrometer's CloudWatch registry ([[c16-micrometer]]) can publish application metrics without hand-written calls.

### Metric math

**Metric math** computes new series from existing ones in graphs and alarms. An error *rate* is more meaningful than an error count, because 50 errors out of 100 requests is a crisis and 50 out of a million is noise:

```text title="Metric math expression for an ALB 5xx error rate"
m1 = HTTPCode_Target_5XX_Count (Sum, 60s)
m2 = RequestCount (Sum, 60s)
e1 = 100 * m1 / m2        -> alarm when e1 > 1 (percent)
```

Functions such as `FILL`, `RATE`, `ANOMALY_DETECTION_BAND` and the SQL-like **Metrics Insights** queries (`SELECT AVG(CPUUtilization) FROM "AWS/EC2" GROUP BY InstanceType`) extend this to fleets.

### Dashboards

A **dashboard** is a page of widgets: line graphs, single numbers, alarm status, log query results and text. Dashboards can show metrics from several Regions and, with cross-account observability, several accounts. Good dashboards are organised around questions, not services: "are users succeeding?" at the top (request rate, error rate, latency percentiles), then saturation (CPU, memory, queue depth), then dependencies. The RED and USE methods give a checklist ([[c16-use-red-golden]]). Define dashboards as code, in CloudFormation or Terraform, so they are reviewed and survive console accidents ([[c16-dashboard-as-code]]).

## CloudWatch Logs {#c15-cloudwatch-logs}

**CloudWatch Logs** stores, searches and processes log data from AWS services and your applications. Logs are lines of text with timestamps, such as a Spring Boot application's output, a Lambda function's `System.out`, or VPC flow records. Unlike metrics, which keep only numbers, logs keep the detail you need to understand *why* something happened.

### Log groups, streams and events

Logs are organised in three levels. A **log event** is one record: a timestamp and a message. A **log stream** is a sequence of events from one source, such as one Lambda execution environment or one ECS task. A **log group** is a collection of streams that share settings, typically one group per application or function, for example `/aws/lambda/resize-image` or `/ecs/checkout-service`.

Settings live on the log group:

- **Retention**: from one day to ten years, or **never expire**, which is the default. A group with no retention keeps growing, and you keep paying for storage. Set a retention on every group, typically 14 to 90 days for application logs, and export to S3 for long-term archives.
- **Encryption** with a KMS key.
- **Log class**: *Standard* for full features, or *Infrequent Access*, which costs less to ingest but supports fewer features, suitable for logs you rarely query.

Lambda creates its log group automatically when the function first runs (with no retention, so set one). ECS writes container output to CloudWatch through the `awslogs` log driver. EC2 needs the CloudWatch agent configured with the files to ship.

### Querying with Logs Insights

**CloudWatch Logs Insights** is a query language for log groups. It automatically discovers fields in JSON log lines, so structured logs pay off immediately. A query is a pipeline of commands separated by `|`.

```text title="Errors per 5 minutes in the checkout service"
fields @timestamp, level, message, orderId
| filter level = "ERROR"
| stats count() as errors by bin(5m)
| sort errors desc
```

```text title="Slowest endpoints from structured access logs"
filter ispresent(durationMs)
| stats count() as requests, avg(durationMs) as avgMs, pct(durationMs, 99) as p99Ms by path
| sort p99Ms desc
| limit 10
```

`fields` chooses what to show, `filter` keeps matching events, `stats` aggregates with functions such as `count`, `avg`, `pct` and `bin` for time buckets, `parse` extracts fields from unstructured text with a glob or regex, and `sort` and `limit` shape the result. Queries are billed by the amount of data scanned, so narrow the time range and log groups. Results can be added to dashboards.

### Turning logs into metrics and streams

A **metric filter** watches incoming events in a log group for a pattern and increments a metric. For example, a filter on `{ $.level = "ERROR" }` publishes an `ErrorCount` metric, which can then have an alarm. This makes alarms possible for things only the logs know about. Metric filters apply only to events ingested after they are created.

A **subscription filter** sends matching log events in near real time to Lambda, Kinesis Data Streams, Amazon Data Firehose or OpenSearch Service. This is how teams ship CloudWatch logs to a central account, a data lake in S3 or a third-party tool. For interactive debugging, **Live Tail** streams new events to the console as they arrive.

### Logging well for CloudWatch

Write one JSON object per line with consistent field names (`level`, `message`, `traceId`, `orderId`), so Logs Insights can filter and aggregate without parsing ([[c16-json-log-schema]]). Include a correlation or trace id to follow a request across services ([[c16-correlation-ids]]). Keep debug logs off in production or sample them, because ingestion is billed per gigabyte and is often the largest line on a CloudWatch bill. Never log secrets or personal data; a log group is readable by anyone with `logs:GetLogEvents` on it ([[c16-pii-redaction]]).

> [!WARNING] Log groups never expire by default
> A busy service with no retention setting accumulates every log line ever written. Set retention when you create the group, or with an organisation-wide default in infrastructure as code, and audit for groups showing "Never expire".

## CloudTrail vs CloudWatch {#c15-cloudtrail}

**AWS CloudTrail** records the API calls made in your AWS account: who made the call, from where, when, with what parameters, and whether it succeeded. Every action in the console, CLI, SDK or by an AWS service on your behalf is an API call, so CloudTrail is the account's audit log. CloudWatch, by contrast, records how your resources and applications are *performing*. CloudTrail answers "who did what", CloudWatch answers "how is it running".

### What CloudTrail records

A CloudTrail **event** is a JSON record of one API call:

```json title="Part of a CloudTrail event: someone opened SSH to the world"
{
  "eventTime": "2026-12-11T08:42:17Z",
  "eventSource": "ec2.amazonaws.com",
  "eventName": "AuthorizeSecurityGroupIngress",
  "awsRegion": "eu-west-1",
  "sourceIPAddress": "203.0.113.24",
  "userIdentity": {
    "type": "AssumedRole",
    "arn": "arn:aws:sts::123456789012:assumed-role/Developer/alice"
  },
  "requestParameters": {
    "groupId": "sg-0a1b2c3d",
    "ipPermissions": { "items": [{ "fromPort": 22, "toPort": 22,
      "ipRanges": { "items": [{ "cidrIp": "0.0.0.0/0" }] } }] }
  },
  "responseElements": { "_return": true }
}
```

Events fall into categories:

- **Management events**: operations on resources themselves, such as creating an instance, changing a security group or attaching an IAM policy. Recorded by default.
- **Data events**: operations on the data inside resources, such as S3 `GetObject` and `PutObject`, Lambda `Invoke` or DynamoDB item reads. Very high volume, so they are off by default and charged when enabled for selected resources.
- **Insights events**: CloudTrail Insights detects unusual rates of API calls or errors, such as a sudden burst of `TerminateInstances`.

Without any setup, the **Event history** in the console shows the last 90 days of management events in each Region, free, searchable by user, event name or resource. For anything longer, or for data events, create a **trail**, which delivers event log files to an S3 bucket (and optionally to CloudWatch Logs). Production accounts normally have an **organisation trail** created from the management account, recording every account and Region into a central, locked-down bucket, with **log file integrity validation** turned on so tampering can be detected. **CloudTrail Lake** stores events in a managed store that you can query with SQL.

Delivery is not instant: events typically appear within about five minutes of the call, so CloudTrail is for audit and investigation, not for real-time health monitoring.

### How the two work together

| Question | Tool |
|---|---|
| Is the checkout service's latency normal right now? | CloudWatch metrics |
| Why did requests fail at 08:45? What did the app log? | CloudWatch Logs |
| Who changed the security group at 08:42? | CloudTrail |
| Alert me when anyone disables CloudTrail or creates an access key for root | CloudTrail events → EventBridge rule (or CloudWatch Logs metric filter) → SNS |
| Which IAM role read this S3 object last week? | CloudTrail data events |

The integration in the fourth row is common enough to name. CloudTrail management events are also published to **EventBridge**, so a rule matching `eventName: ["StopLogging", "DeleteTrail"]` can notify security within minutes. Older setups send the trail to a CloudWatch Logs group and use metric filters with alarms, which the CIS benchmark describes.

During an incident, the two tools are used together: CloudWatch shows that error rates jumped at 08:45, and CloudTrail shows that a security group rule was removed at 08:44. That correlation, between a performance change and a configuration change, is one of the fastest ways to find the cause of an outage.

## Synthetics & Canaries {#c15-cloudwatch-synthetics}

**CloudWatch Synthetics** runs small scripts called **canaries** on a schedule to check your endpoints and user journeys from the outside, the way a customer would. A canary might load the home page every five minutes, log in with a test account, add an item to the cart, and report whether each step succeeded and how long it took. The name comes from the canaries miners carried to detect gas before it harmed people: the canary fails before your users do.

### Why synthetic checks matter

Metrics and logs report on traffic that actually happened. At 3 a.m. there may be no traffic at all, so a broken login page produces no errors and no alarms until the first morning user fails. A misconfigured DNS record, an expired TLS certificate or a CloudFront error may never reach your application logs, because requests never arrive. A canary generates its own traffic continuously, so it detects these failures regardless of user activity, and measures availability and latency from the user's side of the network.

### How canaries work

A canary is a script written for a Synthetics **runtime**: Node.js with Puppeteer or Playwright, or Python with Selenium. It runs as a Lambda function managed by Synthetics, on a schedule as frequent as once per minute, or once on demand. Each run records whether it passed, its duration, and artifacts saved to S3: screenshots, HAR files (a record of every network request the browser made) and logs.

Synthetics provides **blueprints** for common checks:

- **Heartbeat monitoring**: load a URL and check it returns successfully.
- **API canary**: call REST endpoints and validate status codes and response bodies.
- **Broken link checker**: crawl a page and report links that fail.
- **Visual monitoring**: compare a screenshot with a baseline and fail if the page changed more than a set percentage.
- **GUI workflow**: a multi-step browser journey such as log in, search, add to cart.

Canaries publish metrics to the `CloudWatchSynthetics` namespace, most importantly `SuccessPercent` and `Duration`, so you alarm on them like any other metric: for example, `SuccessPercent < 90` for 2 of 3 periods pages the on-call engineer.

### Designing useful canaries

- **Test what users do**, not only that the server answers. A health endpoint returning 200 says the process is up; a journey that logs in and loads an order says the product works.
- **Use dedicated test accounts and data**, and make sure canary actions are harmless or cleaned up (no real orders, no real payments). Keep their credentials in Secrets Manager rather than in the script ([[c15-secrets-manager]]).
- **Run from more than one Region** for a global service, to tell "our service is down" from "one network path is down".
- **Put canaries in a VPC** when they need to test internal endpoints.
- **Treat them as code**: version them and deploy them with the application, because a canary that tests last quarter's checkout flow fails for the wrong reason.

Canaries are not free (billed per run), so balance frequency against detection time: every minute for the critical login and checkout journeys, every 15 minutes or hourly for broad link checking.

## Trusted Advisor & AWS Health Overview {#c15-trusted-advisor-health}

**AWS Trusted Advisor** inspects your account's configuration against AWS best practices and lists findings with recommended actions. **AWS Health** tells you about events at AWS that affect your resources, such as a hardware problem behind one of your instances, scheduled maintenance, or a regional service issue. Trusted Advisor is about *your* configuration; Health is about *AWS's* side.

### Trusted Advisor

Trusted Advisor runs **checks** grouped into categories:

| Category | Example checks |
|---|---|
| Cost optimisation | Idle load balancers, underused EC2 instances, unattached EBS volumes |
| Performance | Over-utilised instances, CloudFront configuration |
| Security | S3 buckets with open access, security groups allowing unrestricted access to specific ports, root account without MFA, exposed access keys |
| Fault tolerance | EBS volumes without snapshots, RDS without Multi-AZ, instances concentrated in one Availability Zone |
| Service limits (service quotas) | Usage above 80 percent of a quota, such as VPCs or EC2 On-Demand vCPUs per Region |
| Operational excellence | Logging and configuration practices for selected services |

Each finding is shown as green (no problem), yellow (investigation recommended) or red (action recommended). What you get depends on your **support plan**: every account receives a core set of checks (several security checks and the service-quota checks), while Business support and higher unlock the full set, the Trusted Advisor API, and integration with AWS Organizations to see findings across accounts. Check results can trigger EventBridge rules, so a red security finding can open a ticket automatically.

Trusted Advisor is a safety net, not a security program. It catches common, high-impact mistakes, such as a public bucket or an exposed key. For continuous compliance across many rules, teams use AWS Config and Security Hub alongside it.

### AWS Health

AWS publishes service status in two views of the **AWS Health Dashboard**:

- **Service health** shows the public status of every AWS service in every Region: "increased error rates for Lambda in us-east-1".
- **Your account health** (personalised) shows events that affect *your* resources: an EC2 instance scheduled for retirement because its underlying host is degrading, an RDS maintenance window, an expiring certificate, or an operational issue in a Region where you run resources. Each event lists the affected resources.

Health events are delivered to **EventBridge** for every account, so you can route them to SNS, chat or a ticketing system and act automatically, for example by replacing an instance scheduled for retirement. The **AWS Health API** and organisation-wide aggregated views require a Business, Enterprise On-Ramp or Enterprise support plan.

During an incident, check Health early. If your errors started when AWS reports an issue in the same service and Region, you can stop investigating your own code and focus on mitigation, such as failing over to another Region.

## Putting it together: monitoring a service

Consider a Spring Boot checkout service on ECS behind an Application Load Balancer, consuming an SQS queue. A reasonable baseline looks like this:

```mermaid title="Signals and where they go"
flowchart LR
  ALB["ALB metrics: 5xx rate, p99 latency"] --> A1["Alarms"]
  ECS["ECS metrics: CPU, memory"] --> A1
  SQS["SQS: age of oldest message, DLQ depth"] --> A1
  APP["App JSON logs + EMF"] --> LG["Log group /ecs/checkout"]
  LG --> MF["Metric filters, Logs Insights"]
  MF --> A1
  CAN["Canary: login and checkout journey"] --> A1
  A1 --> COMP["Composite alarm"]
  COMP --> SNS["SNS topic: oncall"]
  CT["CloudTrail organisation trail"] --> EB["EventBridge rules"]
  EB --> SNS
```

1. **User-facing alarms**: ALB `p99` latency and 5xx rate (metric math), plus the canary's `SuccessPercent`. These page a human.
2. **Saturation and backlog**: ECS CPU and memory, SQS `ApproximateAgeOfOldestMessage`, DLQ depth greater than zero. These warn and drive Auto Scaling.
3. **Logs**: JSON logs with trace ids in a log group with 30-day retention, an EMF metric for orders placed, a metric filter for payment failures.
4. **Dashboard**: request rate, error rate, latency percentiles, saturation and queue age, defined in infrastructure as code.
5. **Audit**: an organisation trail with EventBridge rules for sensitive changes, and Health events routed to the same chat channel.

## In real systems

- **Alarms drive automation.** Target-tracking scaling policies create and manage CloudWatch alarms for you. Step scaling and EC2 recovery use alarms you define.
- **Hybrid stacks.** Many teams keep CloudWatch for AWS service metrics and logs, and use Prometheus and Grafana or a commercial tool for application metrics and dashboards; Amazon Managed Grafana can read CloudWatch directly. For distributed tracing they add AWS X-Ray or OpenTelemetry ([[c16-otel]]); CloudWatch metrics and logs are not traces.
- **Cross-account observability.** Organisations with many accounts link source accounts to a central monitoring account, so dashboards and Logs Insights queries span all of them.
- **Cost control.** The usual big items are log ingestion, custom metrics with high-cardinality dimensions, high-resolution metrics and frequent canaries. Teams set retention everywhere, sample debug logs and review metric dimensions.

## Trade-offs and alternatives

CloudWatch's strength is that it is already there: every AWS service reports into it with no agents, alarms integrate natively with Auto Scaling, SNS and EC2, and permissions use IAM. Its weaknesses are cost at high log volumes, a query and dashboard experience that many teams find less flexible than Grafana, and limited tracing on its own. Alternatives include Prometheus and Grafana (self-managed or Amazon Managed Service for Prometheus and Managed Grafana), OpenSearch for log search, and commercial platforms such as Datadog or New Relic. Even teams that use them usually keep CloudWatch alarms for scaling and for AWS service metrics, and CloudTrail has no real substitute as the source of AWS API audit records.

## Common mistakes

- **Alarming on average latency.** Hides the tail; use `p95` or `p99`.
- **Single-datapoint alarms.** One noisy minute pages someone at 3 a.m. Use M of N, composite alarms and thresholds tied to user impact ([[c16-alert-noise]]).
- **Wrong missing-data treatment.** An error-count alarm stuck in `INSUFFICIENT_DATA` because no errors means no data points; set `notBreaching`. A heartbeat alarm that never fires when the service dies; set `breaching`.
- **Alarm with no action, or an action to an unsubscribed topic.** The alarm goes red and nobody hears it. Test alarms with `aws cloudwatch set-alarm-state`.
- **Log groups without retention.** Unbounded cost.
- **High-cardinality dimensions.** A `userId` dimension creates a metric per user; put such ids in logs instead.
- **Confusing CloudTrail with CloudWatch Logs.** Application errors are not in CloudTrail; API calls are not in your application logs.
- **Relying on 90-day Event history.** Without a trail, older audit records and all data events are gone when you need them.

## Interview perspective

**"How would you monitor a Spring Boot service on AWS?"** Cover the golden signals (latency percentiles, traffic, errors, saturation) from ALB, ECS and SQS metrics; structured logs to CloudWatch Logs with retention, Logs Insights and metric filters; custom business metrics through EMF or Micrometer; alarms with M of N evaluation routed through SNS with runbook links; a canary for the critical journey; tracing with X-Ray or OpenTelemetry; and CloudTrail for audit.

**"CloudWatch vs CloudTrail?"** CloudWatch is performance and health telemetry (metrics, logs, alarms) in near real time. CloudTrail is the audit log of API calls: who did what, delivered within minutes, retained in S3 by a trail. Use them together to correlate a performance change with a configuration change.

**"Why did the alarm not fire?"** Good candidates check the statistic (average hiding a spike), the period and M of N settings, missing-data treatment, whether the metric's dimensions match the resource, and whether the action's SNS topic has confirmed subscribers.

**Follow-up: "How do you alert on p99 latency?"** Use an extended statistic (`p99`) on a metric that publishes raw values, such as ALB `TargetResponseTime`, or publish a percentile from the application; do not average per-instance percentiles together, since averaging percentiles does not give a percentile.

```quiz
Q: An alarm uses `p99` latency, period 60 s, evaluation periods 5 and datapoints to alarm 3. When does it go to ALARM?
- [ ] As soon as one minute's p99 breaches the threshold
- [ ] Only when all five of the last five minutes breach
- [x] When at least three of the last five one-minute p99 values breach
- [ ] When the five-minute average of p99 breaches
> M out of N means M breaching data points among the last N periods, not necessarily consecutive. One breach is not enough, and five are not required, which tolerates blips while catching sustained problems.
```

```quiz
Q: A security group was changed and the site went down at 08:45. Which service tells you which IAM identity made the change?
- [ ] CloudWatch metrics
- [ ] CloudWatch Logs Insights over the application log group
- [x] CloudTrail
- [ ] Trusted Advisor
> CloudTrail records every API call with the caller's identity, source IP and parameters. CloudWatch shows the effect (errors rising) but not who changed configuration, and Trusted Advisor reports risky configuration, not who made it.
```

```quiz
Q: The checkout page has been broken since 02:00, but no alarm fired until users arrived at 07:30. What would have detected it earliest?
- [ ] A metric filter on ERROR logs
- [x] A Synthetics canary running the checkout journey every few minutes, with an alarm on `SuccessPercent`
- [ ] Increasing log retention to 90 days
- [ ] Enabling CloudTrail data events
> Without traffic there are no errors to count, so log and metric alarms stay quiet. A canary generates its own traffic around the clock. Retention and CloudTrail data events do not detect user-facing failures.
```

## Practice

1. Change `slowPerPeriod` and the alarm settings in `AlarmEvaluation.java` to model a single bad minute followed by recovery. Which M-of-N settings fire and which do not?
2. Write a Logs Insights query that shows the five order ids with the most `ERROR` lines in the last hour, assuming JSON logs with `level` and `orderId` fields.
3. Design the alarm set for an SQS-backed worker service: which metrics, statistics, thresholds, missing-data treatment and actions?
4. Write an EventBridge event pattern that matches CloudTrail events for `StopLogging`, `DeleteTrail` and `PutBucketPolicy`.
5. Describe three canaries for an online shop, with frequency, steps and how you would keep them from creating real orders.

## Quick revision {#quick-revision}

- Metric = namespace + name + dimensions; each unique combination is a separate (billed, if custom) metric. Up to 30 dimensions.
- EC2 basic monitoring 5 min, detailed 1 min; custom standard 1 min, high resolution 1 s.
- Retention rolls up: <60 s for 3 h, 1 min for 15 days, 5 min for 63 days, 1 h for 15 months.
- Statistics: Sum for counts, Average/Maximum for utilisation, p95/p99 for latency (`--extended-statistic`).
- Alarm: threshold or anomaly band; M of N datapoints; missing data `missing`/`notBreaching`/`breaching`/`ignore`; states OK, ALARM, INSUFFICIENT_DATA; actions SNS, Auto Scaling, EC2, Systems Manager; composite alarms reduce noise.
- Custom metrics via `PutMetricData`, CloudWatch agent (memory, disk), or EMF JSON logs.
- Logs: log group (retention, KMS, class) → streams → events. Default retention never expires. Logs Insights `fields | filter | stats | sort`. Metric filters → metrics → alarms. Subscription filters → Lambda, Kinesis, Firehose, OpenSearch.
- CloudTrail: API audit (who, what, when, where). Management events default; data events opt-in; 90-day Event history free; trail to S3 for retention; organisation trail; integrity validation; events also go to EventBridge; minutes of delay.
- Synthetics: canaries (Node.js Puppeteer/Playwright, Python Selenium) on a schedule; blueprints; `SuccessPercent`, `Duration`; screenshots and HAR in S3.
- Trusted Advisor: checks for cost, performance, security, fault tolerance, service quotas, operational excellence; full set with Business support or higher.
- AWS Health: service health and your account health; events to EventBridge; Health API needs Business support or higher.

## Key takeaways {#key-takeaways}

- Metrics tell you that something is wrong, logs tell you why, alarms make sure someone finds out, and dashboards give the overview.
- The statistic and the evaluation settings decide whether an alarm is useful: percentiles for latency, M of N for noise, deliberate missing-data handling.
- Structured logs with retention, Logs Insights and metric filters turn CloudWatch Logs from a cost into a debugging tool.
- CloudTrail is the account's audit log of API calls; use it with CloudWatch to connect a performance change to a configuration change.
- Canaries detect user-visible failures even when no users are present.
- Trusted Advisor flags risky or wasteful configuration in your account, while AWS Health reports problems on AWS's side that affect you.
