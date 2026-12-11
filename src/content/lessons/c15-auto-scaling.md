---
summary: An EC2 Auto Scaling group keeps the right number of healthy instances running, adding them when demand rises, removing them when it falls, and replacing any that fail. You will learn how capacity limits, launch templates, scaling policies and health checks work together, and how to tune them so a Java service scales smoothly instead of lagging or flapping.
difficulty: intermediate
minutes: 55
objectives:
  - Explain minimum, maximum and desired capacity and how an Auto Scaling group reconciles actual instances with them
  - Choose between target tracking, step, simple, scheduled and predictive scaling for a workload
  - Tune warmup, cooldown and metrics so scaling neither lags behind spikes nor oscillates
  - Explain how EC2 and ELB health checks lead to instance replacement, and configure the grace period
  - Use lifecycle hooks, instance refresh and scale-in protection for safe deployments and shutdowns
---

## Introduction

A shop's website gets 300 requests per second at 3 a.m. and 3,000 at lunchtime, and ten times that during a sale. If you run enough servers for the sale all year, you pay for idle machines most of the time. If you run enough for an average day, the site falls over during the sale. And whatever number you choose, some instance will eventually crash, and someone has to notice and launch a replacement.

**EC2 Auto Scaling** solves both problems with one mechanism. You put your instances in an **Auto Scaling group (ASG)**, tell it the smallest and largest fleet you will accept, and give it a recipe for building an instance. The group then continuously compares the number of healthy instances it has with the number it *should* have, launching or terminating instances to close the gap. Scaling policies change the "should have" number based on metrics such as CPU or requests per instance; health checks remove instances that are broken so the group replaces them.

That makes an ASG two things at once: an **elastic** fleet that follows demand, and a **self-healing** fleet that maintains its size. Even a service with perfectly flat traffic benefits from the second. The same ideas appear in ECS Service Auto Scaling (which scales the number of tasks), in Kubernetes' Horizontal Pod Autoscaler, and in DynamoDB's capacity auto scaling, so learning them once pays off widely.

## Before you start

- [[c15-ec2]] and [[c15-ec2-ami]] — what instances and machine images are, since the ASG launches instances from an AMI.
- [[c15-load-balancers]] — target groups and health checks; an ASG almost always sits behind a load balancer.
- [[c15-cloudwatch-metrics-alarms]] — scaling decisions are driven by CloudWatch metrics and alarms.
- [[c15-ec2-user-data-imds]] — how a new instance configures itself at boot.

## The intuition

A thermostat holds a room at 21 °C. It does not care how cold it is outside; it measures, compares with the set point, and turns the heating up or down. It also waits after switching the heating on, because a radiator takes minutes to warm the room, and reacting to the temperature in the meantime would switch it off and on again.

A target tracking scaling policy is that thermostat. You set "keep average CPU at 50%" or "keep requests per instance at 1,000 per minute"; the ASG adds instances when the metric is above the target and removes them when it is below. The waiting period is the **instance warmup**: a new instance takes time to boot and start the JVM, and while it does, its contribution is not yet visible in the metric.

Where the analogy stops: a thermostat has one heater with continuous output. An ASG adds whole instances, has hard limits (minimum and maximum), and also has a second job the thermostat lacks, replacing broken instances, which happens regardless of any scaling policy.

## The pieces of an Auto Scaling group

**Launch template.** The recipe for a new instance: AMI, instance type, key pair, security groups, IAM instance profile ([[c15-iam-instance-profiles]]), user data script, and EBS volumes. Templates are versioned, and the ASG points at a specific version or at `$Latest`/`$Default`. The older *launch configuration* format is deprecated for new use; use launch templates.

**Capacity settings.** Three numbers:

- **Minimum** — the group never goes below it, even when a policy asks to scale in. For production, at least 2, spread over two AZs.
- **Maximum** — the group never exceeds it. This is your cost and blast-radius ceiling.
- **Desired capacity** — the number the group is trying to have *right now*. Scaling policies, schedules and you (by hand) change this number; everything else in the ASG works to make reality match it.

**Subnets.** You give the group subnets in several AZs. The ASG spreads instances evenly across them and, if an AZ becomes unbalanced (after an outage, for example), its **AZRebalance** process launches in the short AZ before terminating in the long one.

**Load balancer attachment.** Attach one or more target groups, and the ASG registers each new instance as it launches and deregisters it before termination.

**Instance types and purchase options.** A **mixed instances policy** lets one group use several instance types and a blend of On-Demand and Spot capacity, for example "keep 2 On-Demand as a base, then 30% On-Demand and 70% Spot above that". Spot instances cost much less but can be reclaimed with a two-minute warning; listing several interchangeable instance types makes Spot capacity easier to get ([[c15-ec2-pricing-models]]).

### The reconciliation loop

The key mental model is that an ASG is a **control loop over one number**. Everything is phrased as "desired capacity is N; I have M healthy instances; launch or terminate to close the gap".

```mermaid title="What an Auto Scaling group does continuously"
flowchart TD
  P["Policies, schedules, manual changes"] -->|"set desired (clamped to min..max)"| D[Desired capacity]
  H["Health checks"] -->|"mark unhealthy"| U[Terminate unhealthy instance]
  U --> C{"InService count < desired?"}
  D --> C
  C -->|yes| L[Launch from template, register with target group]
  C -->|"> desired"| T[Choose instance, deregister, drain, terminate]
  C -->|equal| W[Wait]
```

This explains behaviours that otherwise look surprising. If you terminate an instance by hand in the EC2 console, the ASG launches a new one, because the count dropped below desired. If you want a smaller fleet, you lower desired capacity (or minimum), you do not terminate instances.

### What happens when an instance launches

When desired capacity rises, the ASG launches an instance from the template into the AZ with the fewest instances. The instance enters `Pending`, boots, runs its user data, and moves to `InService`. If target groups are attached, the instance is registered and must then pass the load balancer's healthy threshold before it receives requests. For a Spring Boot service the full delay is AMI boot plus user data plus JVM start plus health checks: often two to five minutes. That number, the **time to useful capacity**, shapes every tuning decision below. Baking dependencies into the AMI instead of installing them in user data, using a smaller and faster-starting application, and tightening health-check thresholds all shorten it. **Warm pools** go further: they keep pre-initialized instances stopped (or hibernated) next to the group, so scale-out resumes an instance instead of building a new one.

## ASG Scaling Policies {#c15-asg-policies}

A **scaling policy** is the rule that changes an Auto Scaling group's desired capacity in response to a metric or the clock. The group then launches or terminates instances to reach the new number. AWS offers five kinds: target tracking, step, simple, scheduled and predictive. They differ in how much you specify yourself and how they react to the size of a change. Most services need one target tracking policy, sometimes with a schedule or predictive policy alongside it.

### Target tracking

With **target tracking** you name a metric and a target value, and AWS does the rest: it creates and manages the CloudWatch alarms, and computes how much capacity to add or remove so the metric returns towards the target. Predefined metrics are:

- `ASGAverageCPUUtilization` — average CPU across the group
- `ASGAverageNetworkIn` / `ASGAverageNetworkOut` — bytes per instance
- `ALBRequestCountPerTarget` — requests per target in an attached ALB target group

You can also track a custom CloudWatch metric, such as messages in an SQS queue per instance, as long as the metric moves in proportion to capacity: doubling instances should roughly halve it.

The capacity calculation is proportional. If 4 instances each see 1,500 requests per minute and the target is 1,000, the same total load needs about 4 × 1,500 / 1,000 = 6 instances. The program below models that arithmetic over a day of load with minimum 2 and maximum 10. It is a simplified model: it ignores warmup, alarm evaluation periods and the gradual scale-in AWS applies.

```java title="TargetTracking.java"
public class TargetTracking {
    static final int MIN = 2, MAX = 10;
    static final double TARGET = 1000; // requests per minute per instance

    public static void main(String[] args) {
        // Total requests per minute arriving at the load balancer, one sample per period.
        int[] load = {3000, 3600, 6000, 9000, 9000, 4000, 2500, 1200};
        int capacity = 3;
        for (int rpm : load) {
            double perInstance = (double) rpm / capacity;
            // Proportional estimate: capacity needed to bring the metric back to the target.
            int wanted = (int) Math.ceil(capacity * perInstance / TARGET);
            int next = Math.max(MIN, Math.min(MAX, wanted));
            System.out.printf("load %5d  per-instance %6.0f  capacity %2d -> %2d%n",
                    rpm, perInstance, capacity, next);
            capacity = next;
        }
    }
}
```

```output
load  3000  per-instance   1000  capacity  3 ->  3
load  3600  per-instance   1200  capacity  3 ->  4
load  6000  per-instance   1500  capacity  4 ->  6
load  9000  per-instance   1500  capacity  6 ->  9
load  9000  per-instance   1000  capacity  9 ->  9
load  4000  per-instance    444  capacity  9 ->  4
load  2500  per-instance    625  capacity  4 ->  3
load  1200  per-instance    400  capacity  3 ->  2
```

Follow the rows. At 3,600 requests the per-instance metric is 1,200, so one more instance is needed. When load jumps to 9,000 the policy adds three instances at once, because the size of the step follows the size of the deviation; this is the main advantage over simple scaling. At 1,200 requests the formula wants 2 and the minimum allows it; had load fallen to 500, the minimum would still hold the group at 2.

Two behaviours of the real policy matter. First, **scale-out is aggressive and scale-in is conservative**: AWS acts on a high metric quickly but waits for a longer stretch of low values and removes capacity more gradually, because removing too much is the more dangerous error. (Real target tracking would probably not drop from 9 to 4 in one step as this model did.) Second, **you must not edit the alarms** target tracking creates; change the policy instead. You can set `DisableScaleIn` if another mechanism handles scale-in.

Which metric to track matters more than any other setting. CPU works for compute-bound services. For a web API, `ALBRequestCountPerTarget` is often better, because it measures demand directly and reacts before CPU climbs. For a JVM service the trap is the reverse case: a memory-bound or I/O-bound service can be overloaded while CPU sits at 30%, so a CPU policy never scales. Choose the metric that actually saturates first, which you find by load testing.

### Instance warmup

A newly launched instance contributes little or nothing to the metric for its first few minutes; it may even show a CPU spike from JIT compilation. **Default instance warmup** (a group-level setting, also overridable per policy) tells the ASG how long to wait before including a new instance's metrics in the aggregate, and during warmup the policy counts the instance as already-added capacity so it does not launch yet more instances for the same spike. Set it to the measured time from launch to steady state; for Spring Boot that is often 120–300 seconds.

### Step scaling

**Step scaling** is the hands-on version. You create a CloudWatch alarm yourself (say, CPU above 60% for two consecutive one-minute periods), and attach a policy with steps keyed on how far the metric is past the threshold:

| Metric value | Adjustment |
|---|---|
| 60% to 75% | +1 instance |
| 75% to 90% | +2 instances |
| above 90% | +30% of current capacity |

and usually a separate alarm and policy for scale-in. Step scaling continues to react to alarm evaluations while a scaling activity is in progress, applying warmup to avoid double counting. Use it when you need adjustments that are not proportional, for example scaling on a queue age where a backlog above a limit demands a large jump.

### Simple scaling and cooldown

**Simple scaling** is the original policy type: one alarm, one fixed adjustment (+2 instances), then a **cooldown** during which the group ignores further simple-scaling alarms. The default cooldown is 300 seconds. Cooldown is what stopped early ASGs from oscillating: without it, the alarm would fire again before the new instances had changed the metric, and the group would keep adding. Target tracking and step scaling use instance warmup instead and are recommended over simple scaling; cooldown still matters if you use simple policies, and the default cooldown also applies to some manual and scheduled actions.

The failure mode that cooldown and warmup prevent is **flapping**: scale out, metric drops, scale in, metric rises, scale out again, every few minutes. It wastes money (you pay for each launched instance from boot), churns caches and connections, and often comes from a target that is too close to the edge or a metric that is noisy. Fixes: wider gap between scale-out and scale-in thresholds (for step scaling), a smoother metric (one-minute averages over several periods), correct warmup, and conservative scale-in.

### Scheduled scaling

**Scheduled actions** set minimum, maximum or desired capacity at a time or on a cron schedule, with a time zone. If you know that traffic rises at 08:30 on weekdays, a scheduled action raising the minimum to 6 at 08:00 has capacity ready before the rush, which no reactive policy can do. Scheduled actions combine with target tracking: the schedule raises the floor; the policy still scales above it.

### Predictive scaling

**Predictive scaling** looks at up to 14 days of metric history, forecasts the next 48 hours, and schedules capacity ahead of the forecast. It suits workloads with strong daily or weekly cycles. You can run it in *forecast only* mode first to compare its forecasts with reality before letting it act. It works alongside target tracking, which handles whatever the forecast missed.

### Putting it together

A realistic configuration for a stateless Java API: minimum 2, maximum 20, a target tracking policy on `ALBRequestCountPerTarget` with a target chosen from load tests at about 60–70% of the per-instance limit, default instance warmup 180 seconds, a scheduled action raising the minimum before the weekday morning peak, and a CloudWatch alarm that pages someone if the group sits at its maximum, because at that point it has stopped protecting you.

```bash title="target-tracking-policy.sh"
aws autoscaling put-scaling-policy \
  --auto-scaling-group-name api-asg \
  --policy-name keep-1000-rpm-per-target \
  --policy-type TargetTrackingScaling \
  --target-tracking-configuration '{
    "PredefinedMetricSpecification": {
      "PredefinedMetricType": "ALBRequestCountPerTarget",
      "ResourceLabel": "app/web-alb/50dc6c495c0c9188/targetgroup/tg-api/943f017f100becff"
    },
    "TargetValue": 1000
  }'
```

`ResourceLabel` identifies which target group's request count to use; its format is the load balancer and target group parts of their ARNs.

### How the ASG chooses which instance to remove

On scale-in, the **default termination policy** first picks the AZ with the most instances (to keep AZs balanced), then within it prefers instances using the oldest launch template or configuration, then those closest to the next billing hour, then picks at random. You can choose other policies (`OldestInstance`, `NewestInstance`, `OldestLaunchTemplate`, a custom Lambda). Individual instances can be given **scale-in protection** so the ASG never chooses them, which is useful for a worker in the middle of a long job.

## Health-Based Instance Replacement {#c15-asg-health-replacement}

**Health-based instance replacement** is the Auto Scaling group's self-healing behaviour: when an instance is judged unhealthy, the group terminates it and launches a fresh one to keep the fleet at its desired capacity. Nothing has to page a human; a crashed process, a failed disk or a host hardware fault becomes a few minutes of reduced capacity instead of an outage. How well it works depends entirely on how the group decides "unhealthy", which is where most of the configuration lies.

### Health check types

An ASG always uses **EC2 status checks**. These are hypervisor-level checks: the *system* status check (AWS's hardware, network and power for the host) and the *instance* status check (the guest operating system responding to the network, enough memory, a working filesystem). An instance whose state is not `running` (stopped, terminated, impaired) is also unhealthy.

EC2 checks know nothing about your application. If the JVM has thrown `OutOfMemoryError` and stopped serving, or Tomcat's thread pool is deadlocked, the operating system is fine and EC2 says healthy. To catch that, enable **ELB health checks** on the group. Then the ASG also treats an instance as unhealthy when the load balancer reports it unhealthy in any attached target group. For anything behind a load balancer this should be on; it is the difference between "replace broken machines" and "replace broken services".

There are two more sources. **Custom health checks**: your own monitoring calls `aws autoscaling set-instance-health --health-status Unhealthy` on an instance. **VPC Lattice** health checks can be enabled for groups attached to Lattice target groups.

### The replacement sequence

```mermaid title="Replacing an unhealthy instance"
sequenceDiagram
  participant ALB as Target group
  participant ASG as Auto Scaling group
  participant Old as Instance i-old
  participant New as Instance i-new
  ALB->>ASG: i-old unhealthy (failed 2 checks)
  ASG->>ALB: deregister i-old
  ALB-->>Old: drain in-flight requests
  ASG->>Old: terminate
  ASG->>New: launch from launch template
  New->>ALB: register, pass healthy threshold
  ALB-->>New: receive traffic
```

Note the order: for health replacement the ASG **terminates first and launches second**. For a few minutes the group runs one instance short. That is one more reason to run at least two instances in two AZs, and to keep spare headroom (target tracking at 60%, not 90%), so the survivors can absorb the load while a replacement boots. Instance refresh and AZ rebalancing, by contrast, can launch before terminating.

### Health check grace period

A new instance spends its first minutes booting and starting the application. During that time the load balancer's checks fail, because nothing listens on the port yet. Without protection, the ASG would mark it unhealthy and terminate it, launch another, which also fails while booting, and so on forever. The **health check grace period** prevents that: the ASG ignores health check results for a new instance until the period has passed since it entered `InService`. The console proposes 300 seconds when you create a group.

Set it to the realistic boot-to-ready time plus a margin. Too short causes the replacement loop just described, visible as a stream of launch-then-terminate activities in the group's history. Too long means a genuinely broken new instance, say from a bad AMI, stays in the group for the whole period. If instances need a variable amount of preparation, a lifecycle hook (below) is the better tool: the grace period only starts after the hook completes.

### When replacement makes things worse

Self-healing assumes failures are independent. When they are not, it can amplify an outage.

**A bad release.** A launch template pointing at a broken AMI produces instances that fail health checks every time. The ASG keeps terminating and relaunching, and in a scale-out or a rolling replacement it can swap good instances for bad ones. Instance refresh with a minimum healthy percentage and checkpoints, or automatic rollback, limits the damage, and so does an alarm on "launch then terminate within N minutes".

**A shared dependency.** If the ELB health check calls `/actuator/health` and that endpoint includes the database, a 2-minute database failover marks *every* instance unhealthy, and the ASG terminates the entire healthy fleet, which then boots into the same outage. Keep load balancer health checks focused on the instance's own readiness ([[c12-health-check-anti-patterns]]).

**Debugging an incident.** Replacement destroys the evidence: by the time you look, the instance that ran out of memory is gone. Ship logs off the instance ([[c15-cloudwatch-logs]]), and when investigating, you can **suspend** the `ReplaceUnhealthy` or `HealthCheck` processes, or move an instance to `Standby` (it stays running and is deregistered from the load balancer, and the ASG does not replace it) to examine it.

### Lifecycle hooks

A **lifecycle hook** pauses an instance at launch (`Pending:Wait`) or termination (`Terminating:Wait`) so your code can do something before the transition completes. The pause lasts until you call `complete-lifecycle-action` or the heartbeat timeout expires (default 3,600 seconds), after which the hook's default result (`CONTINUE` or `ABANDON`) is applied.

At launch, hooks are used to pull configuration, warm caches, or wait for a long initialization before the instance is put in service. At termination, they are used to drain work that the load balancer's deregistration delay does not cover: a queue worker finishing its current message, an instance uploading final logs, or a node leaving a cluster cleanly. The usual wiring sends the lifecycle event to EventBridge or SNS ([[c15-eventbridge-kinesis]]), and a script on the instance or a Lambda function does the work and then completes the action.

### Instance refresh

To roll out a new AMI or launch template version across a running group, start an **instance refresh**. The ASG replaces instances in batches while keeping at least a **minimum healthy percentage** (default 90%) in service, waiting for each new instance's warmup before continuing. Checkpoints let you pause at, say, 20% to watch metrics, and with automatic rollback enabled a failed refresh restores the previous template version. It is the ASG-native way to do a rolling deployment of an immutable image.

### ECS and containers

If your service runs on ECS ([[c15-ecs]]), two layers scale. **ECS Service Auto Scaling** changes the number of tasks with the same policy types (target tracking on CPU, memory or `ALBRequestCountPerTarget`), and ECS replaces tasks that fail health checks. If the tasks run on EC2 rather than Fargate, an ASG underneath supplies the instances, driven by an ECS **capacity provider** with managed scaling so instances follow task demand. On Fargate there is no ASG to manage at all ([[c15-fargate-vs-ec2-launch]]).

## In real systems

Production ASGs typically run with minimum 2 or 3 across three AZs, ELB health checks enabled, a grace period matched to measured startup, a target tracking policy on requests per target, and a scheduled or predictive policy for known peaks. Teams alarm on `GroupInServiceInstances` reaching `GroupMaxSize`, on repeated launch failures (insufficient capacity for an instance type, an invalid AMI, an exhausted subnet), and on unhealthy host counts. Images are immutable: a CI pipeline builds an AMI, updates the launch template and starts an instance refresh, rather than anyone patching a running instance.

Batch and queue workers scale on backlog instead of CPU: a custom metric such as "visible SQS messages per instance" with a target derived from acceptable latency ([[c15-sqs]]). Spot capacity is common for such workers, since an interrupted message returns to the queue.

## Trade-offs and alternatives

Auto Scaling gives elasticity and self-healing for the price of some complexity and an inherent lag: a reactive policy only acts after the metric moves, and capacity arrives minutes later. Spikes shorter than your time to useful capacity cannot be absorbed by scaling and need headroom, a queue, or rate limiting instead. A scale-in that is too eager kills instances in the middle of work unless lifecycle hooks or scale-in protection cover it.

Alternatives move the scaling elsewhere. Fargate and Lambda scale per task or per request with no instances to manage, at a higher unit price and with their own cold starts ([[c15-lambda-limits-cold-start]]). Kubernetes uses the Horizontal Pod Autoscaler for pods and Cluster Autoscaler or Karpenter for nodes. A small, steady internal tool may not need scaling at all, though an ASG of fixed size 2 is still worth it for self-healing.

## Common mistakes

**Scaling on the wrong metric.** CPU-based policies on an I/O- or memory-bound JVM service never trigger. Load test to find the first resource to saturate.

**Grace period shorter than startup.** New instances are killed before they finish booting, endlessly. Measure startup and set the grace period above it.

**EC2 health checks only.** The application can be dead while the instance is "healthy", and nothing replaces it. Enable ELB health checks.

**Deep health checks.** A dependency outage takes out every instance at once and the ASG replaces the whole fleet.

**Maximum too low, and no alarm.** The group hits its ceiling during a peak and silently stops scaling.

**Terminating instances by hand to shrink a group.** The ASG launches replacements. Change desired capacity.

**Expecting instant scaling.** Alarms evaluate over minutes, instances boot over minutes. Plan headroom for the gap, and use schedules or predictive scaling for known peaks.

## Interview perspective

**"Design auto scaling for a web tier."** Cover: multi-AZ ASG behind an ALB, min 2, ELB health checks, a target tracking policy on requests per target (justify the metric), warmup and grace period tied to measured startup, scheduled capacity for known peaks, a max-capacity alarm, and graceful termination through deregistration delay and lifecycle hooks.

**"How do you stop scaling from flapping?"** Target tracking's conservative scale-in, correct warmup, smoothing the metric, and a target with headroom; for simple scaling, cooldown.

**"What happens when an instance fails?"** Explain the health signal (EC2 or ELB), terminate-then-launch, the grace period for the replacement, and why two AZs matter during the gap. A strong answer mentions the correlated-failure trap with deep health checks.

**Follow-ups:** Spot in an ASG (mixed instances policy, multiple types, capacity rebalancing), ECS service scaling versus the EC2 ASG beneath it, and how instance refresh performs a rolling AMI deployment.

```quiz
Q: An ASG has min 2, max 10 and desired 4. An engineer terminates one instance from the EC2 console. What happens?
- [ ] The group now has desired 3
- [x] The ASG notices only 3 instances against desired 4 and launches a replacement
- [ ] Nothing, because manual termination bypasses the ASG
- [ ] The ASG terminates another instance to keep AZs balanced
> The ASG reconciles actual instances with desired capacity. Terminating an instance does not change desired capacity, so it launches one to restore 4. To shrink the group, lower desired capacity or use `terminate-instance-in-auto-scaling-group` with the decrement option.
```

```quiz
Q: A Spring Boot service takes about 4 minutes from launch to passing health checks. New instances keep being terminated and relaunched. What is the most likely cause?
- [ ] The scaling policy cooldown is too long
- [ ] The maximum capacity is too low
- [x] The health check grace period is shorter than the startup time, so ELB health check failures during boot mark instances unhealthy
- [ ] Target tracking is set to CPU instead of request count
> During boot nothing answers the health check. If the grace period ends before the app is ready, the ASG counts the failures, terminates the instance and launches another that suffers the same fate. Set the grace period above measured startup, or use a launch lifecycle hook.
```

```quiz
Q: Which scaling approach can add capacity before a known 9 a.m. traffic surge starts?
- [ ] Target tracking on CPU
- [ ] Step scaling on request count
- [x] A scheduled action or predictive scaling
- [ ] ELB health checks
> Target tracking and step scaling react after the metric rises, so capacity arrives minutes late. Scheduled actions set capacity at a fixed time, and predictive scaling forecasts the cycle and launches ahead of it. Health checks replace instances; they do not scale.
```

## Practice

1. A service handles 800 requests per minute per instance at 70% CPU, which is where latency starts to rise. Choose a target tracking metric and value, and justify both.
2. Measure (or estimate) your application's time from launch to healthy. Derive values for default instance warmup, health check grace period and deregistration delay, and explain each.
3. Change `TargetTracking.java` so that scale-in removes at most one instance per period while scale-out is unlimited. Run it and compare the output with the original.
4. Write the incident timeline for a bad AMI rolled out by instance refresh with minimum healthy percentage 90% and automatic rollback on. What do users see?

## Quick revision {#quick-revision}

- ASG = launch template + min/max/desired + subnets in several AZs + optional target groups; it reconciles InService count with desired.
- Terminating by hand triggers replacement; shrink by lowering desired.
- Target tracking: metric + target, AWS-managed alarms, proportional, fast scale-out, slow scale-in. Metrics: CPU, network, `ALBRequestCountPerTarget`, custom.
- Step scaling: your alarm, steps by breach size. Simple scaling: one adjustment then cooldown (default 300 s).
- Scheduled actions for known peaks; predictive scaling forecasts 48 h from up to 14 days of history.
- Instance warmup: exclude new instances' metrics until ready. Flapping fixed by warmup, smoothing, headroom.
- Health: EC2 status checks always; enable ELB checks for app awareness; custom via `set-instance-health`.
- Replacement terminates then launches; grace period (console suggests 300 s) must exceed startup.
- Lifecycle hooks pause at `Pending:Wait`/`Terminating:Wait` (heartbeat default 3,600 s). Instance refresh rolls new templates with min healthy %.
- Standby or suspending `ReplaceUnhealthy` preserves an instance for debugging; scale-in protection shields busy workers.

## Key takeaways {#key-takeaways}

- An Auto Scaling group is a control loop that keeps healthy instances equal to desired capacity, within min and max.
- Target tracking on the metric that really saturates first, usually requests per target for web APIs, covers most needs; add schedules or predictive scaling for predictable peaks.
- Scaling is never instant, so warmup, headroom and fast-starting images matter as much as the policy itself.
- ELB health checks make replacement application-aware; the grace period must cover startup or the group will loop.
- Self-healing amplifies correlated failures, so keep health checks shallow and protect deployments with instance refresh safeguards.
