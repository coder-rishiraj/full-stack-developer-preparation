---
summary: An AWS Elastic Load Balancer is the managed front door that spreads requests across many servers and stops sending traffic to the broken ones. You will learn how ALB, NLB and the legacy Classic Load Balancer differ, how listeners, rules, target groups and health checks fit together, and how to run zero-downtime deployments behind them.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why a load balancer is needed and trace a request from client to target through listener, rule and target group
  - Choose between ALB, NLB, GWLB and Classic Load Balancer for a given workload
  - Configure target groups and health checks, and predict when a target enters or leaves service
  - Design HTTPS listeners with ACM certificates, host and path rules, and redirects
  - Debug common failures such as 502, 503 and 504 responses, flapping health checks and blocked security groups
---

## Introduction

Imagine a Spring Boot API running on one EC2 instance. Everything works until three things happen, usually in the same week. Traffic grows beyond what one machine can serve. The instance needs a patch and has to restart, so the API is down for two minutes. Then the Availability Zone (AZ) the instance lives in has a problem, and the API is down until someone notices. One server is a **single point of failure** and a hard ceiling on capacity.

The fix is to run several copies of the service, ideally in different AZs, and put something in front of them that clients talk to instead. That something receives every request, picks a copy that is currently working, forwards the request, and passes back the response. It is a **load balancer**. Clients only know its name; the servers behind it can be added, removed, restarted and replaced without clients noticing.

AWS sells this as a managed service called **Elastic Load Balancing (ELB)**. You do not run load-balancer software or size its machines; AWS runs it across the AZs you choose and scales it with your traffic. ELB has four products: the **Application Load Balancer (ALB)** for HTTP and HTTPS, the **Network Load Balancer (NLB)** for raw TCP, UDP and TLS, the **Gateway Load Balancer (GWLB)** for inserting network security appliances, and the **Classic Load Balancer (CLB)**, the original product that AWS now calls previous-generation.

Load balancers appear in nearly every AWS backend. An ECS service, an EKS ingress, an Auto Scaling group of EC2 instances and a fleet of Lambda functions can all sit behind an ALB. Knowing how ELB decides where a request goes, and why it sometimes returns a `502` instead, is part of operating any of them.

## Before you start

- [[c4-load-balancers]] — what load balancing is in general, and the difference between layer 4 and layer 7 balancing.
- [[c15-vpc]] and [[c15-security-groups]] — subnets, public versus private placement, and the firewall rules that must allow the load balancer to reach your servers.
- [[c15-ec2]] — what an instance is; targets are often instances.
- [[c4-tls]] — what a certificate is and what "terminating TLS" means.
- [[c12-health-checks]] helps: it explains what a good health endpoint looks like from the application side.

## The intuition

Think of a restaurant host stand. Guests do not walk into the kitchen and pick a cook; they arrive at one door, and the host seats them at whichever section has a free waiter. The host also keeps an eye on the waiters. If one goes home sick, the host stops seating people in that section until a replacement arrives.

In ELB terms, the door the guests use is the **listener**, the host's seating rules are **listener rules**, each section of waiters is a **target group**, each waiter is a **target**, and the host watching the waiters is the **health check**.

The analogy stops working in one place. A real host stand is one person, so it could itself be a single point of failure. An AWS load balancer is not a single box. It is a set of nodes that AWS runs in every AZ you enable, behind one DNS name that resolves to several IP addresses. If one AZ's nodes fail, DNS stops returning their addresses.

## The pieces of an Elastic Load Balancer

Every ELB request follows the same chain, so learn the chain first.

```mermaid title="How a request finds a target"
flowchart LR
  C[Client] -->|"DNS: my-alb-123.eu-west-1.elb.amazonaws.com"| L["Listener HTTPS :443"]
  L --> R1{"Rule: path /api/*"}
  R1 -->|match| TG1["Target group tg-api :8080"]
  R1 -->|no match| D["Default rule"]
  D --> TG2["Target group tg-web :3000"]
  TG1 --> T1[Healthy target A]
  TG1 --> T2[Healthy target B]
```

The **load balancer** itself is a regional resource. When you create one you pick a VPC, at least two subnets in different AZs (for ALB), and whether it is **internet-facing** (nodes get public IPs, so it must sit in public subnets) or **internal** (only private IPs, reachable from inside the VPC or connected networks). AWS gives it a DNS name such as `my-alb-1234567890.eu-west-1.elb.amazonaws.com`. You never use its IP addresses directly, because they change as AWS scales the nodes; you point your own domain at the DNS name using a Route 53 alias record ([[c15-route53]]).

A **listener** is a process on the load balancer that accepts connections on one protocol and port, for example HTTP on 80 or HTTPS on 443. Without a listener the load balancer accepts nothing.

A **listener rule** belongs to a listener and says "if the request matches these conditions, perform this action". The most common action is forward to a target group. Every listener has a **default rule** used when nothing else matches.

A **target group** is a named set of destinations that share a protocol, a port and a health check. The members are **targets**: EC2 instance IDs, IP addresses, a Lambda function, or (for NLB) an ALB. One load balancer can have many target groups, which is how one public entry point serves several services.

A **health check** belongs to the target group. The load balancer probes each target on a schedule and only routes to targets that are currently passing.

The ordering matters for debugging. When a request fails, you walk the chain: did DNS resolve, is there a listener on that port, which rule matched, which target group did it forward to, and were any targets in that group healthy.

## ALB vs NLB vs Classic {#c15-alb-nlb-clb}

AWS offers several load balancer types because "spread the traffic" means different things at different network layers. The question is how much of the request the balancer reads before deciding where to send it. An **Application Load Balancer (ALB)** reads the whole HTTP request, so it can route by URL path or host name. A **Network Load Balancer (NLB)** looks only at TCP or UDP connections and passes the bytes through without understanding them. The **Classic Load Balancer (CLB)** is the original 2009 product that did a basic version of both, and AWS recommends against it for new work. A fourth type, the **Gateway Load Balancer (GWLB)**, serves a narrower purpose covered at the end of this section.

### Layer 7 and layer 4, concretely

A layer 7 balancer is a proxy that speaks HTTP. The ALB accepts the client's TCP connection, completes the TLS handshake, parses the HTTP request, and then opens (or reuses) a *separate* connection to the chosen target and sends the request there. Because it has the parsed request, it can make decisions on the `Host` header, the path, the method, query parameters or other headers, it can return a redirect or a fixed response itself without touching a target, and it adds headers such as `X-Forwarded-For` (the client's IP), `X-Forwarded-Proto` (`http` or `https`) and `X-Forwarded-Port` so the application can see what the client really sent. The target sees a connection coming from the ALB's private IP, not from the client; that is why your application must read `X-Forwarded-For` to log client addresses. In Spring Boot, `server.forward-headers-strategy=native` (or `framework`) makes `request.getRemoteAddr()` and generated redirect URLs respect these headers.

A layer 4 balancer chooses a target per connection, not per request. The NLB picks a target when a TCP connection (or UDP flow) arrives, based on a hash of the protocol, source and destination addresses and ports, and then every byte on that connection goes to the same target. It never parses HTTP, so it cannot route `/api` differently from `/static`. In exchange it is very fast, it handles very large connection counts, and it can give the load balancer **one static IP per AZ**, optionally an Elastic IP you own, which matters when a partner must allowlist your address in their firewall. For instance targets (and IP targets in some configurations) the NLB preserves the client's source IP, so the target sees the real client address on the packet itself.

### The comparison

| | ALB | NLB | CLB (legacy) |
|---|---|---|---|
| Layer | 7 (HTTP/1.1, HTTP/2, gRPC, WebSocket) | 4 (TCP, UDP, TLS) | 4 and basic 7 |
| Routing decisions | Host, path, header, method, query, source IP | Port only | One backend pool per listener |
| Target types | Instance, IP, Lambda | Instance, IP, ALB | Instances only |
| Static IP | No (DNS name only) | Yes, one per AZ, Elastic IP optional | No |
| Client IP at target | `X-Forwarded-For` header | Preserved on the packet (instance targets) | `X-Forwarded-For` (HTTP) or Proxy Protocol |
| TLS | Terminates TLS, SNI for many certificates | TLS listener terminates, or TCP passthrough | Terminates, one certificate per listener |
| Cross-zone balancing | Always on, no inter-AZ charge | Off by default; inter-AZ data is charged when on | Configurable |
| Typical use | Web apps, REST and gRPC APIs, microservices | Non-HTTP protocols, extreme throughput, fixed IPs, PrivateLink | Old stacks not yet migrated |

A few rows deserve explanation.

**Cross-zone load balancing** decides whether a load balancer node in one AZ may send traffic to targets in another AZ. Without it, each AZ's node only uses its own AZ's targets. If AZ `a` has two targets and AZ `b` has eight, and DNS splits clients evenly between the two nodes, each of the two targets in `a` gets a quarter of all traffic while each target in `b` gets one-sixteenth. With cross-zone on, all ten targets get a tenth each. The ALB always does cross-zone balancing (you can turn it off per target group, which is rarely wanted). The NLB defaults to off, and when you turn it on you pay for data crossing AZs, so with an NLB the usual advice is to keep target counts balanced across AZs.

**Target types** decide how targets are registered. *Instance* targets are EC2 instance IDs; traffic goes to the instance's primary private IP on the target group's port. *IP* targets are addresses, which is what ECS tasks in `awsvpc` mode, EKS pods and on-premises servers reached over a VPN use. *Lambda* targets make the ALB invoke a function with the request as a JSON event. The target type is fixed when the target group is created, and choosing the wrong one is a common setup error: an ECS service on Fargate cannot register into an instance-type target group.

**Pricing** differs in shape. Both ALB and NLB charge per hour plus a usage unit: Load Balancer Capacity Units (LCUs) for ALB and NLB Capacity Units (NLCUs) for NLB. An ALB LCU is consumed by whichever dimension is highest among new connections, active connections, processed bytes and rule evaluations. Check the current price page before estimating; the point to remember is that cost grows with traffic, not only with time.

### Why not Classic?

The CLB predates target groups. Each CLB has one pool of registered instances, so serving two services means two load balancers. It cannot route by path or host, cannot target IP addresses or containers directly, and supports only one certificate per listener. It still works and still exists in older accounts, but AWS documents it as previous-generation and provides a migration wizard to ALB or NLB. For new designs there is no case for it.

### Gateway Load Balancer

The **GWLB** is for a different problem: you want every packet entering a VPC to pass through a fleet of third-party firewalls or intrusion-detection appliances, scaled and health-checked like any other targets. It works at layer 3, wraps packets with the GENEVE protocol on port 6081 so appliances see the original packet, and is reached through Gateway Load Balancer endpoints in route tables. Application developers rarely configure it; security and networking teams do.

### Choosing

Start from the protocol. If clients speak HTTP or gRPC to you, use an ALB: path and host routing, WebSocket support, authentication actions and AWS WAF (Web Application Firewall) integration are all layer 7 features the NLB cannot offer. Choose an NLB when the protocol is not HTTP (a database proxy, MQTT, a game server over UDP), when partners need fixed IP addresses, when you need to expose a service through AWS PrivateLink, or when you want end-to-end TLS passthrough so that only your servers ever hold the private key. A common combination puts an NLB with static IPs in front of an ALB (the ALB registered as the NLB's target) to get both fixed addresses and HTTP routing.

> [!MISTAKE] "An ALB balances across regions"
> Every ELB is regional. It spreads traffic across AZs inside one region. To spread traffic across regions you use DNS ([[c15-route53]] latency or failover routing), AWS Global Accelerator, or CloudFront in front of several origins ([[c15-cloudfront]]).

## Target Groups & Health Checks {#c15-lb-health-checks}

A **target group** is the list of backends a load balancer may forward to, together with the rule for deciding which of them are currently fit to receive traffic. That rule is the **health check**: the load balancer itself periodically sends a probe to every registered target, and a target only receives requests while its recent probes have passed. This is what turns "several servers" into "a service that survives one of them crashing".

### What a target group holds

When you create a target group you choose its target type (instance, IP or Lambda), its protocol and port (say HTTP on 8080), its VPC and its health check settings. Then targets are **registered** into it: by hand, by an Auto Scaling group that registers each instance it launches ([[c15-auto-scaling]]), or by an ECS service that registers each task's IP as it starts ([[c15-ecs]]). A target can be registered in several target groups, and the same instance can even be registered twice on different ports, which is how one host running two containers on ports 8080 and 8081 serves both.

Within a target group the ALB chooses targets with a **routing algorithm**. The default is **round robin**. **Least outstanding requests** sends each new request to the target with the fewest requests in flight, which helps when request durations vary a lot (some calls take 5 ms, others 3 s). A **weighted random** option exists too, with optional automatic target weights that lower the share of a target returning errors. Remember that NLB has no per-request choice: it hashes connections.

### How a health check works

The health check settings for an HTTP target group on an ALB, with their defaults, are:

| Setting | Meaning | ALB default |
|---|---|---|
| Protocol, port | How to probe; port defaults to the traffic port | HTTP, traffic port |
| Path | URL requested | `/` |
| Interval | Seconds between probes to each target | 30 |
| Timeout | Seconds to wait for a response before counting a failure | 5 |
| Healthy threshold | Consecutive successes to become healthy | 5 |
| Unhealthy threshold | Consecutive failures to become unhealthy | 2 |
| Success codes | HTTP codes that count as a pass | `200` |

Read the thresholds carefully: they are about **consecutive** results. With the defaults, a target that starts failing is marked unhealthy after two failed probes, which takes up to about a minute (2 × 30 s). A new or recovering target must pass five in a row, about two and a half minutes, before it gets traffic. Those two numbers are often the reason a deployment feels slow, and tightening them (interval 10 s, healthy threshold 2 or 3) is a normal production change for fast-starting services.

Each target moves through states you can see in the console or with `aws elbv2 describe-target-health`. A newly registered target is `initial` while its first checks run. It becomes `healthy` or `unhealthy`. When it is deregistered it enters `draining` until in-flight work finishes, and a target in an AZ the load balancer does not use is `unavailable`. Each unhealthy state comes with a reason code such as `Target.Timeout`, `Target.ResponseCodeMismatch` or `Target.FailedHealthChecks`, which is the first thing to read when debugging.

### A simulation of the threshold logic

The small program below reproduces the decision logic so you can watch it. It is a model, not AWS code: three targets, an unhealthy threshold of 2, a healthy threshold of 3, and two requests per probe round sent round robin to whatever is currently healthy.

```java title="HealthSim.java"
import java.util.*;

public class HealthSim {
    // One target's view from the load balancer: consecutive results decide state changes.
    static final class Target {
        final String id;
        boolean healthy = true;
        int streak = 0; // consecutive results that disagree with the current state
        Target(String id) { this.id = id; }
    }

    static final int HEALTHY_THRESHOLD = 3;
    static final int UNHEALTHY_THRESHOLD = 2;

    static void record(Target t, boolean passed) {
        if (passed == t.healthy) { t.streak = 0; return; }
        t.streak++;
        int needed = t.healthy ? UNHEALTHY_THRESHOLD : HEALTHY_THRESHOLD;
        if (t.streak >= needed) {
            t.healthy = passed;
            t.streak = 0;
            System.out.println("  " + t.id + " -> " + (passed ? "healthy" : "unhealthy"));
        }
    }

    public static void main(String[] args) {
        List<Target> targets = List.of(new Target("i-a"), new Target("i-b"), new Target("i-c"));
        // Probe results per round for i-a, i-b, i-c. i-b fails for four rounds, then recovers.
        boolean[][] rounds = {
            {true, true, true}, {true, false, true}, {true, false, true},
            {true, false, true}, {true, false, true}, {true, true, true},
            {true, true, true}, {true, true, true},
        };
        int next = 0;
        for (int r = 0; r < rounds.length; r++) {
            System.out.println("round " + (r + 1));
            for (int i = 0; i < targets.size(); i++) record(targets.get(i), rounds[r][i]);
            List<Target> pool = targets.stream().filter(t -> t.healthy).toList();
            // Two requests per round, round robin over the healthy pool only.
            StringBuilder sent = new StringBuilder();
            for (int k = 0; k < 2; k++) sent.append(pool.get(next++ % pool.size()).id).append(' ');
            System.out.println("  in service " + pool.size() + ", requests -> " + sent.toString().trim());
        }
    }
}
```

```output
round 1
  in service 3, requests -> i-a i-b
round 2
  in service 3, requests -> i-c i-a
round 3
  i-b -> unhealthy
  in service 2, requests -> i-a i-c
round 4
  in service 2, requests -> i-a i-c
round 5
  in service 2, requests -> i-a i-c
round 6
  in service 2, requests -> i-a i-c
round 7
  in service 2, requests -> i-a i-c
round 8
  i-b -> healthy
  in service 3, requests -> i-c i-a
```

Three things show up in the output. In round 2, `i-b` has failed one probe but is still in service: a single failure is not enough, so for one interval real requests can still land on a broken target. In round 3 the second consecutive failure removes it. Recovery is slower than failure: `i-b` passes from round 6 but only returns in round 8, after three consecutive passes. That asymmetry is deliberate. Removing a sick target quickly limits errors; re-admitting it slowly avoids sending traffic to something that is still unstable.

### What to probe

The health check path should answer one question: *can this process serve requests right now?* In Spring Boot that is usually Actuator's `/actuator/health`, or better its readiness group `/actuator/health/readiness` ([[c6-actuator]], [[c6-health-groups]]). Two opposite mistakes are common.

A check that is too shallow, such as a static `/ping` that returns `200` even when the database pool is exhausted, keeps a broken target in service. A check that is too deep, one that fails whenever *any* downstream dependency is slow, can take every target out at once: if the shared database has a hiccup, all targets fail together, and now nothing is healthy even though some requests could have been served from cache. The usual balance is to check the process's own readiness (started, warmed up, connection pool available) and leave dependency outages to circuit breakers. [[c12-health-check-anti-patterns]] goes deeper.

The endpoint must also be reachable without authentication. If Spring Security protects `/actuator/**`, the probe receives `401`, which is not in the success codes, and every target is marked unhealthy.

### When every target is unhealthy

It is natural to assume that an ALB with no healthy targets returns errors. It does not, in general. If all targets in a target group are unhealthy, the ALB **fails open**: it routes requests to all registered targets anyway, on the reasoning that a health check misconfiguration is more likely than every server being dead at once. You get an HTTP `503` from the ALB when the target group has **no registered targets** at all. The NLB behaves similarly, failing open when no target is healthy. This is worth knowing during an incident: "all targets unhealthy" in the console with traffic still flowing usually means the probe, not the application, is broken.

### Deregistration delay and zero-downtime deploys

When a target is deregistered, by a rolling deployment, a scale-in or by hand, it should finish the requests it is handling rather than drop them. The **deregistration delay** (also called connection draining) does that. The target moves to `draining`, receives no new requests, and keeps its existing connections for up to the delay, which defaults to **300 seconds**. Once in-flight requests complete, or the delay expires, it is removed.

A rolling deployment behind an ALB is then a fixed sequence: start a new target, register it, wait until it passes the healthy threshold, deregister one old target, wait for draining, stop it, repeat. ECS performs exactly this loop for you. Two settings shape how fast it goes: the healthy threshold times the interval (how long a new target waits before taking traffic) and the deregistration delay (how long an old target lingers). If your requests finish in under a second, 300 seconds of draining wastes five minutes per batch; lowering it to 30 seconds is common. Your application should also shut down gracefully on `SIGTERM` (`server.shutdown=graceful` in Spring Boot) so that work still in flight when the process is told to stop is completed. See [[c4-health-readiness-draining]] for the application side.

### Sticky sessions

**Stickiness** makes the ALB send all requests from one client to the same target, using a cookie the ALB sets (`AWSALB`) or one your application sets. It exists for applications that keep session state in memory. It is a crutch: a sticky client's target can still fail or be scaled in, losing the session, and stickiness makes load uneven because new targets receive only new clients. Prefer stateless services with sessions in Redis or a database ([[c4-sticky-vs-shared-session]]).

### Security groups between the load balancer and targets

The load balancer reaches targets over the VPC like any other client, so the target's security group must allow it. The clean pattern is to give the ALB its own security group (`sg-alb`, allowing 443 from the internet) and give the targets a group allowing the application port only *from `sg-alb`*. If that rule is missing, every health check times out, the reason code is `Target.Timeout`, and the application logs show no requests at all, which is the clue that the traffic never arrived.

## Listeners, TLS & Path Routing {#c15-lb-tls-listeners}

A **listener** is the part of a load balancer that accepts incoming connections on one protocol and port and decides what to do with each request. On an ALB the decision is made by an ordered list of **rules**, each pairing conditions (host, path, header and so on) with an action (forward, redirect, fixed response, authenticate). A listener on HTTPS also **terminates TLS**: it holds the certificate, completes the encrypted handshake with the client and hands decrypted HTTP to the rules. Listeners are where one public address becomes many routes to many services.

### Ports and protocols

An ALB listener is HTTP or HTTPS on any port from 1 to 65535; in practice nearly every public ALB has exactly two: HTTPS on 443 doing real work and HTTP on 80 whose only job is to redirect to HTTPS. An NLB listener is TCP, UDP, TCP_UDP or TLS.

### Terminating TLS on the listener

An HTTPS listener needs at least one certificate, normally from **AWS Certificate Manager (ACM)**. ACM issues free public certificates for domains you prove you control (a DNS validation record in Route 53 is the easiest proof), renews them automatically, and never exposes the private key, so the key cannot leak from a server. The certificate must be in ACM **in the same region as the load balancer**. (CloudFront is the exception: it uses certificates from `us-east-1` whatever the origin's region, see [[c15-cloudfront]].)

One listener can hold many certificates. The ALB uses **Server Name Indication (SNI)**: the client sends the host name it wants in the TLS handshake, and the ALB presents the matching certificate. One ALB can therefore serve `api.example.com` and `shop.example.org` on the same port. If no certificate matches, the listener's default certificate is used.

The listener's **security policy** controls which TLS versions and cipher suites are accepted. AWS publishes named policies such as `ELBSecurityPolicy-TLS13-1-2-2021-06` (TLS 1.3 and 1.2), and the console's current default for new listeners supports TLS 1.3 and 1.2. Choose a policy that rejects TLS 1.0 and 1.1 unless you have old clients you must support.

After termination the ALB talks to targets over the target group's protocol. HTTP to the targets inside a private subnet is common and acceptable for many systems. If policy requires encryption on every hop, set the target group protocol to HTTPS; the ALB then makes a TLS connection to the target, and it does not validate the target's certificate, so a self-signed certificate on the instance works. If the requirement is that nothing between client and server may see plaintext, an ALB cannot meet it, because it must decrypt to read the path. Use an NLB with a TCP listener on 443 that passes the encrypted bytes through untouched.

### Rules, conditions and priority

Each rule has a **priority** (1 to 50,000, lower is evaluated first), up to several conditions, and one or more actions. Rules are evaluated in priority order and the **first match wins**; the default rule, which has no conditions, runs when nothing matched. Conditions can test:

- `host-header` — `api.example.com`, or wildcards such as `*.example.com`
- `path-pattern` — `/api/*`, `/images/*.png`; matching is case-sensitive and ignores the query string
- `http-header` — for example `User-Agent` or a custom header
- `http-request-method` — `GET`, `POST` and so on
- `query-string` — key and value pairs such as `version=2`
- `source-ip` — client CIDR ranges

All conditions in one rule must match (AND). Several values inside one condition are alternatives (OR).

Actions include **forward** (to one target group, or to several with weights, for example 90 to `tg-blue` and 10 to `tg-green`, which gives a canary release with no DNS change), **redirect** (with a `301` or `302` to a new protocol, host, port, path or query), **fixed-response** (the ALB itself returns a status, content type and body, which is handy for maintenance pages or a `404` for unknown hosts), and **authenticate-oidc** or **authenticate-cognito**, which make the ALB run an OpenID Connect login before forwarding.

### A worked configuration

Suppose one ALB fronts three services for `example.com`: the React app, the Java API and an admin service only reachable from the office network. The listener and rules, expressed as the requests they handle:

| Priority | Conditions | Action |
|---|---|---|
| 10 | host `admin.example.com` AND source IP `203.0.113.0/24` | forward `tg-admin` |
| 20 | host `admin.example.com` | fixed-response `403` |
| 30 | host `api.example.com` AND path `/v2/*` | forward `tg-api-v2` |
| 40 | host `api.example.com` | forward 95% `tg-api`, 5% `tg-api-canary` |
| default | (none) | forward `tg-web` |

Plus an HTTP listener on 80 whose default rule redirects to `https://#{host}:443/#{path}?#{query}` with `301`. Trace some requests through it:

- `GET https://api.example.com/v2/orders/7` skips rules 10 and 20 (wrong host), matches 30, goes to `tg-api-v2`.
- `GET https://api.example.com/v1/orders/7` fails rule 30's path, matches 40, and lands on the canary 5% of the time.
- `GET https://admin.example.com/` from a home network fails rule 10's source IP, matches 20, gets `403` from the ALB itself; no target sees it.
- `GET http://example.com/pricing` hits the port 80 listener and receives `301 Location: https://example.com:443/pricing`.

Rule order is the thing to check first when a request lands in the wrong place. Had rule 20 been given priority 5, the office network would have been blocked too.

With the AWS CLI, the canary rule looks like this (ARNs shortened):

```bash title="create-canary-rule.sh"
aws elbv2 create-rule \
  --listener-arn arn:aws:elasticloadbalancing:...:listener/app/web/abc/def \
  --priority 40 \
  --conditions Field=host-header,Values=api.example.com \
  --actions '[{"Type":"forward","ForwardConfig":{"TargetGroups":[
      {"TargetGroupArn":"arn:...:targetgroup/tg-api/111","Weight":95},
      {"TargetGroupArn":"arn:...:targetgroup/tg-api-canary/222","Weight":5}]}}]'
```

In practice this lives in Terraform or CloudFormation ([[c15-cloudformation]]), but the fields are the same.

### Timeouts and long-lived connections

The ALB closes a connection, front or back, after it has been idle for the **idle timeout**, 60 seconds by default and configurable up to 4,000 seconds. Server-Sent Events, long polling and WebSocket connections that go quiet for longer than that are cut. Either send a heartbeat more often than the timeout or raise it. On the target side, configure the application's HTTP keep-alive timeout to be **longer** than the ALB's idle timeout. If the server closes an idle keep-alive connection at the same moment the ALB reuses it, the ALB receives a reset and returns `502` to the client. Node.js's default keep-alive of 5 seconds is a classic cause of sporadic 502s behind ALB.

### Reading the error codes

Because the ALB is a proxy, it generates some responses itself, and the status tells you where the fault is:

| Code | Generated by the ALB when | Look at |
|---|---|---|
| `502 Bad Gateway` | The target closed the connection, sent a malformed response, or reset a reused connection | Application crashes, keep-alive timeout, response header size |
| `503 Service Unavailable` | The target group has no registered targets, or no rule matched and there is no forward | Deployment state, registration |
| `504 Gateway Timeout` | The target did not respond within the idle timeout, or the connection to the target timed out | Slow queries, security groups, thread pool exhaustion |
| `460` | The client closed the connection before the ALB answered | Client timeouts shorter than your latency |
| `463` | `X-Forwarded-For` contained more than 30 addresses | Proxy loops |

CloudWatch separates `HTTPCode_ELB_5XX_Count` (generated by the load balancer) from `HTTPCode_Target_5XX_Count` (returned by your application), which is the fastest way to tell which side failed.

## In real systems

A typical production web tier in one region looks like this: an internet-facing ALB in two or three public subnets; ECS tasks or EC2 instances in private subnets; an HTTPS listener with an ACM certificate and a TLS 1.2+ security policy; a port 80 listener that only redirects; host and path rules splitting traffic between services; AWS WAF attached to the ALB with the AWS managed rule groups for common exploits; and access logs written to S3 for incident analysis. Route 53 holds an alias record from `api.example.com` to the ALB's DNS name.

Teams watch a handful of CloudWatch metrics per target group: `HealthyHostCount` and `UnHealthyHostCount`, `TargetResponseTime` (p99, not average), `HTTPCode_Target_5XX_Count`, `HTTPCode_ELB_5XX_Count` and `RequestCountPerTarget`. The last one is also the best signal to scale on ([[c15-asg-policies]]).

Internal services often get their own internal ALB, or use service discovery and a service mesh instead. gRPC between services works through an ALB with a gRPC-protocol target group.

## Trade-offs and alternatives

A managed load balancer gives you multi-AZ availability, TLS handling, health-aware routing and integration with Auto Scaling, ECS and WAF without running any software. The costs are an hourly charge per load balancer plus capacity units, an extra network hop (usually under a few milliseconds), and inter-AZ data charges in some configurations. Teams with many small services often share one ALB using host rules rather than paying for one per service; an ALB supports up to 100 rules per listener by default.

Alternatives depend on the job. CloudFront in front of an origin handles global caching and TLS at the edge, and often sits in front of an ALB rather than replacing it. API Gateway ([[c15-api-gateway-basics]]) adds request validation, API keys, throttling and Lambda integration, at a per-request price. A service mesh handles east-west traffic between services. A single EC2 instance with Nginx works for development and nothing else.

## Common mistakes

**Health check path requires authentication.** The probe gets `401` or `302` to a login page, every target is marked unhealthy, and the ALB fails open, so the symptom is odd rather than obvious. Exclude the health path from security, or add `302` to the success codes only if you mean it.

**Security group does not allow the load balancer.** Targets show `Target.Timeout` and the application sees no traffic. Allow the target port from the ALB's security group.

**Health check too strict.** A 2-second timeout on an endpoint that runs a database query under load makes targets flap in and out of service exactly when traffic is high. Keep the check cheap and the timeout realistic.

**Treating 503 as "all targets down".** A `503` usually means nothing is registered, for example an ECS service that failed to start any task, or a rule forwarding to the wrong target group.

**Idle timeout mismatches.** Server keep-alive shorter than the ALB idle timeout causes sporadic `502`s; WebSocket streams with no heartbeat get cut at 60 seconds.

**Wrong target type.** IP targets for Fargate, instance targets for EC2 with dynamic host ports managed by ECS. The target type cannot be changed after creation; you create a new target group.

**Ignoring `X-Forwarded-*` headers.** The application logs the ALB's IP as every client's, or generates `http://` redirect URLs for an `https://` site. Configure the framework's forwarded-header support.

## Interview perspective

**"ALB or NLB?"** Start with protocol: HTTP-aware routing, WAF and authentication need the ALB; static IPs, non-HTTP protocols, TLS passthrough and PrivateLink need the NLB. Mention that you can chain NLB in front of ALB.

**"How do you deploy without downtime behind a load balancer?"** Register the new version, wait for it to pass health checks, deregister old targets with a deregistration delay that covers in-flight requests, and shut down gracefully on `SIGTERM`. A strong answer adds weighted target groups for canaries and notes the health-check settings that make the process faster.

**"What does a 502 versus 503 versus 504 tell you?"** 502: the target answered badly or closed the connection. 503: no registered targets or no forward action. 504: the target was too slow or unreachable. Then mention the split between ELB and target 5XX metrics.

**Follow-ups** often probe sticky sessions (why stateless is better), what happens when all targets fail health checks (fail open), and cross-zone balancing with uneven AZs.

```quiz
Q: An ALB's target group has three instances, and all three are failing health checks because the health path now requires a login. What happens to user traffic?
- [ ] The ALB returns 503 to every request
- [x] The ALB fails open and keeps routing requests to all three targets
- [ ] The ALB routes to the last target that was healthy
- [ ] Route 53 automatically fails over to another region
> When every target in a target group is unhealthy, the ALB assumes the checks are wrong and routes to all registered targets. A 503 comes from having no registered targets at all. Region failover only happens if you configured Route 53 failover with its own health checks.
```

```quiz
Q: A partner bank must add your service's IP addresses to its firewall allowlist. The service speaks HTTPS. Which design meets that with the least effort?
- [ ] An ALB, giving the bank the IPs its DNS name resolves to today
- [ ] A Classic Load Balancer with an Elastic IP
- [x] An NLB with an Elastic IP per AZ, optionally forwarding to an ALB target
- [ ] A Route 53 weighted record
> ALB addresses change as AWS scales its nodes, so today's IPs are not stable. Only the NLB supports static or Elastic IPs per AZ, and registering an ALB as the NLB's target keeps HTTP routing if needed. CLB has no Elastic IP support.
```

```quiz
Q: With interval 30 s, healthy threshold 5 and unhealthy threshold 2, roughly how long does a freshly registered target wait before it receives requests?
- [ ] About 30 seconds
- [ ] About 60 seconds
- [x] About 150 seconds
- [ ] Immediately, health checks only remove targets
> It needs five consecutive passing probes, 30 seconds apart: about 2.5 minutes. The 60-second figure is how long it takes to remove a failing target (two failures). New targets start in the initial state and do not get traffic until they pass.
```

## Practice

1. Draw the listener and rule table for one ALB serving `www.example.com` (web app), `api.example.com/v1/*` and `/v2/*` (two API target groups), and redirecting `example.com` to `www.example.com`.
2. Your Spring Boot app takes 40 seconds to start. With default health check settings, how long after the process starts does it receive traffic? Change two settings to bring it under 60 seconds and explain the risk each change adds.
3. Users report occasional `502`s under low traffic and never under high traffic. Form a hypothesis about keep-alive and say what you would check.
4. Modify `HealthSim` so that when the healthy pool is empty, it routes to all targets (fail open). Run it with a round where all three fail twice.

## Quick revision {#quick-revision}

- Chain: DNS name → listener (protocol, port) → rules by priority, first match wins → target group → healthy targets.
- ALB: layer 7, host/path/header/method/query/source-IP rules, redirects, fixed responses, OIDC auth, WAF, instance/IP/Lambda targets, `X-Forwarded-For`.
- NLB: layer 4 TCP/UDP/TLS, connection hashing, static or Elastic IP per AZ, client IP preserved, TLS passthrough, PrivateLink; cross-zone off by default and charged.
- CLB: previous generation, one pool, no path routing; migrate. GWLB: third-party appliances, GENEVE 6081.
- ALB health check defaults: interval 30 s, timeout 5 s, healthy 5, unhealthy 2, success `200`, path `/`.
- All targets unhealthy → ALB fails open. No registered targets → `503`. `502` bad target response; `504` target too slow.
- Deregistration delay default 300 s; pair with graceful shutdown.
- ACM certificate in the load balancer's region; SNI for many certificates; security policy sets TLS versions.
- Idle timeout 60 s; server keep-alive must be longer.
- Targets' security group allows the app port from the ALB's security group.

## Key takeaways {#key-takeaways}

- A load balancer removes the single server as a point of failure and lets you add, replace and deploy servers without clients noticing.
- Choose ALB for anything HTTP, NLB for non-HTTP protocols, fixed IPs or passthrough TLS, and never CLB for new work.
- Health checks decide who receives traffic, using consecutive-result thresholds; design the probe to answer "can this process serve now", without authentication.
- Listeners terminate TLS with ACM certificates and route by ordered rules, which lets one ALB front many services and run weighted canaries.
- The ALB's own status codes and the ELB versus target 5XX metrics tell you which side of the load balancer failed.
