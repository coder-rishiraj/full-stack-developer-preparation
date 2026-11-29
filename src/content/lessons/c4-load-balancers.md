---
summary: A load balancer spreads requests across many servers and stops sending to the ones that fail. You will learn the difference between layer-4 and layer-7 balancing, how the main algorithms choose a server, how health checks and connection draining make deploys invisible to users, and when session affinity helps or hurts.
difficulty: intermediate
minutes: 55
objectives:
  - Compare layer-4 and layer-7 load balancing by what they can see, what they can do and what they cost
  - Trace round robin, least connections and consistent hashing on a small example and choose between them
  - Design liveness, readiness and draining behaviour so that deploys drop no requests
  - Explain how session affinity works, why it unbalances load, and how long-lived connections change balancing
  - Debug uneven load and deploy-time errors by relating them to algorithm, health-check and draining settings
---

## Introduction

One server can only do so much. A Spring Boot service that handles 800 requests per second on one machine will not handle 3,000, and if that one machine crashes or is rebooted for a security patch, the service is down. The answer is to run several identical copies — **instances** — and put something in front of them that decides, for each incoming connection or request, which instance gets it. That something is a **load balancer**.

A load balancer has three jobs:

1. **Distribute** work so no instance is overloaded while others sit idle.
2. **Detect failure** and stop sending traffic to instances that cannot serve it.
3. **Enable change** — adding instances under load, removing them when quiet, and replacing them during deploys — without clients noticing.

Load balancers appear at many levels: DNS can return different addresses to different users, a cloud load balancer (AWS ALB or NLB, Google Cloud Load Balancing) fronts a region, nginx or HAProxy balances inside a data centre, a Kubernetes Service spreads traffic across pods, and client libraries such as gRPC or Spring Cloud LoadBalancer can choose an instance themselves. The ideas in this lesson apply to all of them.

A load balancer is usually also a [[c4-reverse-proxies|reverse proxy]]: it terminates the client's connection and opens another to the chosen instance. This lesson focuses on the *balancing* part; forwarded headers, buffering and timeouts are covered there.

## Before you start

- [[c4-tcp]] — connections, handshakes and the four-tuple (source IP and port, destination IP and port) that identifies a connection.
- [[c4-http]] — requests, headers and cookies, which a layer-7 balancer can read.
- [[c4-reverse-proxies]] — what it means for a proxy to terminate a connection and forward it.
- [[c4-sessions]] — server-side session state, which is what makes affinity necessary in the first place.

## The intuition

Picture checkout lanes in a supermarket. A store manager standing at the entrance can send each shopper to a lane. The simplest rule is "lane 1, lane 2, lane 3, lane 1, …" — fair in count, but blind to the fact that one shopper has two items and another has a full trolley. A smarter rule is "the lane with the shortest queue". If a cashier goes on break, the manager stops sending people there, and lets the people already in that lane finish rather than turning them away. That is distribution, health checking and draining in one picture.

The analogy stops working in one place: a shopper is in one lane for a few minutes, but a network connection can last hours (a WebSocket, a database connection, an HTTP/2 connection carrying thousands of requests). Balancers that choose per *connection* can end up badly unbalanced when connections are long-lived, which is the last topic of this lesson.

```mermaid title="Load balancer with health checks"
flowchart LR
    C[Clients] --> LB[Load balancer]
    LB --> A["app-a (healthy)"]
    LB --> B["app-b (healthy)"]
    LB -.->|"no traffic: failing checks"| X["app-c (unhealthy)"]
    LB -. "GET /health every 10s" .-> A
    LB -. "GET /health every 10s" .-> B
    LB -. "GET /health every 10s" .-> X
```

## How a balancer is built

Most balancers share the same parts, whatever the product calls them:

- A **listener** — the address and port clients connect to (`443`, `HTTPS`).
- A **pool** of **targets** (AWS: *target group*; nginx: *upstream*; HAProxy: *backend*) — the instances that can receive traffic, each an IP and port.
- An **algorithm** that picks a target for each new connection or request.
- **Health checks** that move targets in and out of the eligible set.
- Optional **rules** (layer 7 only) that choose *which pool* based on host, path or headers.

The balancer itself must not be a single point of failure. Cloud balancers are managed as a fleet across availability zones behind one DNS name. Self-hosted ones run as at least two instances, either both active behind DNS or as an active–standby pair sharing a floating IP address that moves to the standby (with VRRP, for example, via keepalived) if the active one dies.

## Layer 4 vs layer 7 load balancing {#c4-l4-vs-l7-lb}

Load balancers are classified by the deepest layer of the network stack they look at when deciding where traffic goes. A **layer-4 (L4) load balancer** works at the transport layer: it sees IP addresses, TCP or UDP ports and connections, but not what is inside them. A **layer-7 (L7) load balancer** works at the application layer: it parses the protocol — almost always HTTP — and can decide per request using the URL, headers and cookies. (The layer numbers come from the OSI model; see [[c4-osi-model]].)

### What a layer-4 balancer does

When a client opens a TCP connection, an L4 balancer picks a target and from then on sends every packet of *that connection* to the same target. It does not know whether the bytes are HTTP, PostgreSQL or encrypted TLS, and it does not care. Two implementation styles exist:

- **Proxying (terminating)** L4 balancers accept the TCP connection and open a second one to the target, copying bytes between them (HAProxy in `mode tcp`, nginx's `stream` module).
- **Packet-forwarding** L4 balancers do not terminate TCP at all; they rewrite and forward packets (with network address translation, or with tunnelling and **direct server return**, where replies go straight from the target to the client, bypassing the balancer). Linux IPVS, Google's Maglev and AWS Network Load Balancer work in this family. They can handle millions of connections with very little latency, and NLB preserves the client's source IP so the target sees it directly.

Because it never parses HTTP, an L4 balancer:

- works for **any** TCP or UDP protocol — databases, message brokers, game servers, DNS, gRPC with TLS passthrough;
- adds very little latency and can sustain very high throughput;
- can pass TLS through untouched, so traffic stays encrypted all the way to the application;
- but cannot route by path, cannot add `X-Forwarded-For` (it has no HTTP to add it to), cannot retry a failed *request*, and balances whole connections, not requests.

### What a layer-7 balancer does

An L7 balancer terminates the client connection (and TLS), reads each HTTP request, and makes a decision **per request**. That unlocks:

- **Content-based routing** — `api.shop.example` to the API pool, `/images/*` to the image pool, `/v2/*` to the new version.
- **HTTP-aware health checks** — `GET /actuator/health/readiness` must return `200`, not merely "port is open".
- **Per-request balancing** inside one connection, which matters for HTTP/2 and gRPC (one long connection carrying many requests).
- **Header manipulation** — forwarded headers, request IDs, security headers.
- **Cookie-based stickiness, retries on another target, redirects, authentication and WAF rules.**

The cost is more work per request: TLS decryption, HTTP parsing and two connections. In absolute terms that is usually a millisecond or less, but it caps throughput per balancer node and means the balancer must hold the TLS certificates.

### Side by side

| | Layer 4 | Layer 7 |
|---|---|---|
| Decides using | IPs, ports, protocol (TCP/UDP) | HTTP method, host, path, headers, cookies |
| Unit balanced | Connection (or UDP flow) | Request |
| Protocols | Any TCP/UDP | HTTP/1.1, HTTP/2, gRPC, WebSocket upgrade |
| TLS | Pass through (or terminate, on some products) | Terminates, may re-encrypt to targets |
| Client IP at target | Preserved by packet-forwarding designs; otherwise needs PROXY protocol | Via `X-Forwarded-For` / `Forwarded` |
| Health checks | TCP connect (or simple scripts) | HTTP status and body |
| AWS example | Network Load Balancer | Application Load Balancer |
| Self-hosted example | IPVS, HAProxy `mode tcp`, nginx `stream` | nginx `http`, HAProxy `mode http`, Envoy |

The **PROXY protocol** (defined by HAProxy, supported by nginx, Envoy and AWS NLB) is the L4 answer to forwarded headers: a terminating L4 proxy writes one short header line with the original client address at the start of the TCP stream, before any application bytes, and the receiving server reads it off. Both sides must agree to use it, or the server will see garbage at the start of the connection.

### A common architecture

Large systems often use both. An L4 tier at the very edge spreads raw connections across a fleet of L7 proxies at enormous scale; the L7 tier terminates TLS and routes requests to services. In the cloud this can look like "NLB in front of an nginx ingress controller", or simply an ALB when HTTP routing is all that is needed. Choose L4 for non-HTTP protocols, TLS passthrough, extreme throughput or static IP requirements; choose L7 whenever you need anything that depends on what the request says.

## Round robin, least connections and hashing {#c4-lb-algorithms}

A **load-balancing algorithm** is the rule that picks one target from the healthy pool for each new connection (L4) or request (L7). No algorithm is best everywhere; each assumes something about the work and the targets, and performs badly when that assumption breaks.

### Round robin

**Round robin** hands out targets in a fixed rotation: a, b, c, a, b, c, … It needs no information about the targets, costs almost nothing, and gives each target the same *number* of requests. It is the default in nginx and in many cloud balancers.

Its assumption is that every request costs about the same and every target is equally powerful. When a few requests are expensive (a report export among thousands of cheap lookups), round robin keeps sending new work to a target that is already busy with them.

**Weighted round robin** gives each target a weight proportional to its capacity: with weights 3, 1, 1, the first target receives three of every five requests. Weights are used when instances differ in size, and also to shift a small share of traffic to a new version.

### Least connections

**Least connections** sends each new request to the target with the fewest *currently open* connections (or in-flight requests). It needs the balancer to track a counter per target, but it adapts automatically: a target slowed down by heavy requests holds its connections longer, its count rises, and new work goes elsewhere. **Weighted least connections** divides each count by the target's weight. Some balancers use **least outstanding requests** (AWS ALB offers this) or **least response time**, which add latency into the measure.

The following program shows both algorithms choosing among three servers. The round-robin part rotates; the least-connections part starts with app-a holding 4 open requests, app-b 1 and app-c 2, and each choice adds one open request to the chosen server.

```java title="Main.java"
import java.util.*;

public class Main {
    static final List<String> SERVERS = List.of("app-a", "app-b", "app-c");

    static int next = 0;
    static String roundRobin() {
        String s = SERVERS.get(next);
        next = (next + 1) % SERVERS.size();
        return s;
    }

    static String leastConnections(Map<String, Integer> active) {
        String best = null;
        for (String s : SERVERS) {
            if (best == null || active.get(s) < active.get(best)) best = s;
        }
        return best;
    }

    public static void main(String[] args) {
        System.out.print("round robin:");
        for (int i = 0; i < 5; i++) System.out.print(" " + roundRobin());
        System.out.println();

        Map<String, Integer> active = new HashMap<>(Map.of("app-a", 4, "app-b", 1, "app-c", 2));
        System.out.print("least connections:");
        for (int i = 0; i < 3; i++) {
            String s = leastConnections(active);
            active.merge(s, 1, Integer::sum); // the new request is now open on s
            System.out.print(" " + s);
        }
        System.out.println();
        System.out.println("open now: " + new TreeMap<>(active));
    }
}
```

```output
round robin: app-a app-b app-c app-a app-b
least connections: app-b app-b app-c
open now: {app-a=4, app-b=3, app-c=3}
```

Trace the second line: app-b has 1 open, so it wins and goes to 2. Now app-b (2) and app-c (2) tie; the loop keeps the first minimum it saw, so app-b wins again and goes to 3. Now app-c (2) is lowest. app-a, the busy one, receives nothing. Round robin would have given app-a one of those three requests regardless of its backlog. Ties are broken by list order here; real balancers often break ties randomly so that many balancer nodes do not all pick the same target.

A practical caution: with **many balancer nodes**, each node only sees its own connection counts, and when a new target joins with zero connections, every node may flood it at once. A widely used refinement is **power of two choices**: pick two targets at random and send to the less loaded one. It avoids herding while staying almost as good as checking every target. nginx (`random two least_conn`) and Envoy (its `LEAST_REQUEST` policy) implement it.

### Hashing

Hash-based algorithms send a request to a target computed from some **key** — the client IP, a user ID, a URL — so the **same key always goes to the same target** as long as the pool does not change. This is useful when the target holds something for that key: a local cache of the user's data, an in-memory session, or a shard.

The naive way is `hash(key) % N`, with N the number of targets. Its weakness shows when N changes: going from 3 to 4 targets changes the result of the modulo for about three quarters of all keys, so nearly every cache goes cold at once.

**Consistent hashing** fixes this. Imagine the hash space as a ring. Each target is placed on the ring at many points (**virtual nodes**), and a key belongs to the first target point clockwise from the key's hash. Adding a fourth target takes over only the arcs just before its own points — ideally about one quarter of the keys — and leaves every other key where it was. The program below measures both approaches on 10,000 keys.

```java title="Main.java"
import java.util.*;

public class Main {
    // Hash ring: each server owns many points so keys spread evenly.
    static TreeMap<Integer, String> ring(List<String> servers) {
        TreeMap<Integer, String> r = new TreeMap<>();
        for (String s : servers)
            for (int v = 0; v < 100; v++) r.put(hash(s + "#" + v), s);
        return r;
    }

    static int hash(String k) {
        int h = k.hashCode() * 0x9E3779B9; // spread String.hashCode bits
        return h ^ (h >>> 16);
    }

    static String owner(TreeMap<Integer, String> r, String key) {
        Map.Entry<Integer, String> e = r.ceilingEntry(hash(key));
        return (e != null ? e : r.firstEntry()).getValue(); // wrap around
    }

    public static void main(String[] args) {
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) keys.add("user-" + i);

        var three = ring(List.of("app-a", "app-b", "app-c"));
        var four = ring(List.of("app-a", "app-b", "app-c", "app-d"));
        int ringMoved = 0, modMoved = 0;
        for (String k : keys) {
            if (!owner(three, k).equals(owner(four, k))) ringMoved++;
            int h = Math.floorMod(hash(k), Integer.MAX_VALUE);
            if (h % 3 != h % 4) modMoved++;
        }
        System.out.println("hash % N moved:   " + modMoved * 100 / keys.size() + "%");
        System.out.println("hash ring moved:  " + ringMoved * 100 / keys.size() + "%");
    }
}
```

```output
hash % N moved:   74%
hash ring moved:  19%
```

`TreeMap.ceilingEntry` finds the first ring point at or after the key's hash, and falling back to `firstEntry()` makes the ring wrap around. With modulo hashing, 74% of keys changed owner; with the ring, 19% did — and every one of those moved *to* the new server, none were shuffled between the old ones. The ideal is 25%; the exact figure depends on where the virtual nodes happened to land, and more virtual nodes bring it closer to the ideal. The deeper treatment is in [[d4-consistent-hashing]].

In configuration this looks like `hash $request_uri consistent;` in nginx (ketama-style consistent hashing), `ip_hash;` for a simple client-IP hash, or `RING_HASH` and `MAGLEV` policies in Envoy. The weaknesses of hashing are that a popular key (one huge customer) makes its target hot no matter what, and that client-IP hashing groups everyone behind one NAT or corporate proxy onto one target.

### Choosing

| Algorithm | Good when | Weak when |
|---|---|---|
| Round robin / weighted | Requests are similar and short; targets are similar (or weighted) | Request cost varies a lot |
| Least connections / requests | Request cost varies; long or slow requests | Many balancer nodes with no randomness (herding on new targets) |
| Power of two choices | Large fleets, many balancer nodes | Rarely a bad choice for stateless work |
| Hash / consistent hash | Targets hold per-key state: caches, shards, sessions | Hot keys; pool changes still move some keys |
| Random | Very large pools, minimal state | Small pools (uneven in the short run) |

## Health checks, readiness and connection draining {#c4-health-readiness-draining}

A load balancer only helps availability if it notices failure and stops sending traffic to failed instances, and if it can take instances *out* of service on purpose without breaking requests in flight. **Health checks** decide whether an instance should receive traffic, **readiness** is the application's way of saying "I can take traffic right now", and **connection draining** is the gentle removal of an instance from rotation.

### Active and passive health checks

An **active health check** is a probe the balancer sends on a schedule: every 10 seconds, `GET /actuator/health/readiness`; a `200` within 5 seconds counts as success. Thresholds stop one blip from flapping an instance in and out: for example, mark it unhealthy after 3 consecutive failures and healthy again after 2 consecutive successes. With those numbers a crashed instance keeps receiving traffic for up to about 30 seconds before removal, so the interval and threshold are a trade between detection speed and false alarms.

A **passive health check** (also called **outlier detection**) watches real traffic: if requests to a target keep failing with connection errors or `5xx` responses, the balancer ejects it for a while. nginx's `max_fails` and `fail_timeout`, and Envoy's outlier detection, work this way. Passive checks catch failures that the health endpoint misses — the health URL returns `200` while every real request times out — and active checks catch failures on targets that are getting no traffic. Use both where available.

### What the health endpoint should check

A health check that only proves the port is open (a TCP connect) misses an app that accepts connections but cannot serve. A check that tests *everything* — database, cache, three downstream services — has the opposite problem: if the shared database hiccups, **every** instance fails its check at once, the balancer removes all of them, and a partial degradation becomes a full outage.

This is why modern platforms separate two questions:

- **Liveness**: "Is this process broken beyond recovery?" If no, restart it. Should check only the process itself (event loop not stuck, no fatal internal state), never external dependencies.
- **Readiness**: "Should this instance receive traffic *right now*?" Fails during startup (caches still loading, connection pools not warmed), during shutdown, and when the instance is temporarily overloaded. A balancer routes only to ready instances.

Kubernetes has a `livenessProbe` (failure → restart the container) and a `readinessProbe` (failure → remove the pod from the Service's endpoints, no restart), plus a `startupProbe` that holds off the other two while a slow app starts. Spring Boot Actuator exposes `/actuator/health/liveness` and `/actuator/health/readiness`; they are enabled automatically when the app detects it runs on Kubernetes, or with `management.endpoint.health.probes.enabled=true`. See [[c6-actuator-endpoints]].

Whether readiness should include a hard dependency such as the database is a judgement call. Including it stops traffic to an instance that truly cannot serve; excluding it avoids mass removal when the dependency is shared by all instances (removing all of them helps nobody). A common compromise: readiness reflects the instance's *own* state, and dependency failures are handled with timeouts, circuit breakers and clear error responses.

### Connection draining

Every deploy, scale-in and node replacement removes an instance. If the instance simply stops, requests in progress are cut off (`502` for the client) and the balancer may keep sending new requests to it until health checks notice. **Connection draining** (AWS: *deregistration delay*; also *graceful removal*) avoids both: the balancer stops sending **new** requests to the target, but lets **in-flight** ones finish, up to a timeout, before closing remaining connections.

A clean shutdown is a sequence, and the order matters:

| Step | What happens | Why |
|---|---|---|
| 1 | Instance is deregistered, or readiness starts failing | Balancer stops choosing it for new requests |
| 2 | Wait a few seconds | Balancer nodes and proxies learn of the change; in Kubernetes, endpoint removal and `SIGTERM` happen *in parallel*, so a short `preStop` sleep avoids receiving requests after starting shutdown |
| 3 | App stops accepting new connections, finishes in-flight requests | Spring Boot: `server.shutdown=graceful` (the default since Boot 3.4), bounded by `spring.lifecycle.timeout-per-shutdown-phase` (30s default) |
| 4 | Process exits | Before the platform's hard kill (Kubernetes `terminationGracePeriodSeconds`, 30s default) |

The timeouts must fit inside each other: drain time ≥ the longest normal request, and the platform's kill deadline > preStop wait + app shutdown time. AWS target groups default to a 300-second deregistration delay, which is safe but slows deploys; services with short requests usually lower it to tens of seconds.

The startup side needs the same care: an instance should report ready only after it can serve at normal speed. Some balancers offer **slow start** (AWS ALB, nginx Plus, Envoy), which ramps a new target's share of traffic up over a configured period so a cold Java Virtual Machine (JVM), whose code is not yet compiled by the just-in-time compiler and whose caches are empty, is not hit with full load at once.

> [!WARNING] Failing open
> If *every* target fails health checks, many balancers "fail open" and send traffic to all of them anyway (AWS ALB does this), reasoning that a possibly-broken target beats none. This is one more reason not to tie readiness to a shared dependency: all instances failing together is the case where the check stops protecting you.

## Session affinity and long-lived connections {#c4-sticky-sessions}

**Session affinity**, also called **sticky sessions**, makes a load balancer send all requests from the same client to the same target. It exists because some applications keep per-user state in the memory of one instance — most often an HTTP session (`HttpSession` in a servlet application) holding the logged-in user or a shopping cart. If the next request lands on a different instance, that state is missing and the user appears logged out.

### How stickiness is implemented

- **Balancer-generated cookie.** On the first response, the balancer adds a cookie naming the target (AWS ALB uses `AWSALB`; HAProxy can insert a cookie named in its config). The browser sends it back, and the balancer routes to that target while it is healthy. This is the most precise method.
- **Application cookie.** The balancer keys affinity off a cookie the application already sets, such as `JSESSIONID`.
- **Source-IP hashing.** `ip_hash` in nginx, or "client IP" affinity in a Kubernetes Service (`sessionAffinity: ClientIP`). Needs no cookies and works at layer 4, but everyone behind one NAT or corporate proxy shares a target, and a mobile user whose IP changes loses affinity.

### What it costs

Stickiness fights the balancer's main job. Load is no longer spread by the algorithm but by how many users happen to be pinned where; a few heavy users or one large office can overload one instance while others idle. Newly added instances receive only *new* users, so scaling out under load helps slowly. And stickiness does not make the state safe: when a sticky instance crashes or is drained in a deploy, every session on it is lost anyway — affinity only hides the problem while nothing changes.

The usual production answer is to make instances **stateless** and move session state to a shared store such as Redis (Spring Session does this transparently), or to put it in a signed token the client carries. Then any instance can serve any request, and the balancer can use its best algorithm. The comparison is taught in [[c4-sticky-vs-shared-session]] and [[d4-sticky-sessions]]. Stickiness remains a reasonable tool for legacy stateful apps during migration, or as a *performance* optimisation when an instance holds a warm per-user cache that is useful but not required.

### Long-lived connections

A different kind of stickiness happens without any configuration: **a connection stays where it was first balanced**. An L4 balancer chooses a target once per connection, and so does an L7 balancer for protocols that turn into a tunnel. This matters for:

- **WebSockets and Server-Sent Events.** A client may hold one connection for hours. After a deploy or scale-out, the old instances still hold most connections and the new ones sit nearly empty, because only *new* connections are balanced onto them. Fixes: have servers ask clients to reconnect gradually (with random jitter so they do not all reconnect at once), and cap connection lifetime. Draining also behaves differently: a WebSocket rarely "finishes", so the server must close it deliberately during shutdown, and clients must reconnect.
- **HTTP/2 and gRPC.** One connection carries many concurrent requests (see [[c4-http2-multiplexing]]). An L4 balancer pins all of them to one target, so one busy client can saturate one instance. A Kubernetes ClusterIP Service is effectively connection-level balancing, which is why gRPC traffic between services is often badly unbalanced unless an L7 proxy (a service mesh sidecar, for instance) or client-side balancing spreads *requests*. Servers can also set a maximum connection age so clients reconnect and rebalance periodically.
- **Connection pools.** Application servers keep pools of keep-alive connections to downstream services and databases. If a pool is filled while only two of five instances are up, it may keep using those two long after the rest arrive. Limiting connection lifetime (for example HikariCP's `maxLifetime`) lets pools rebalance.

> [!TIP] Spot the pattern
> If load is uneven *and* the protocol uses long-lived connections, suspect connection-level balancing before you suspect the algorithm. Look at connections per instance, not only requests per instance.

## In real systems

A typical AWS deployment of a Spring Boot service: Route 53 points `api.shop.example` at an ALB spread across three availability zones; the ALB terminates TLS, routes `/api/*` to a target group of instances or containers using round robin or least outstanding requests, checks `/actuator/health/readiness` every 10 to 30 seconds, and drains for 30 to 60 seconds during rolling deploys. Inside Kubernetes, an ingress controller does the same job for pods, the readiness probe controls endpoint membership, and graceful shutdown with a `preStop` sleep makes rolling updates drop nothing. See [[c15-load-balancers]] and [[c15-lb-health-checks]] for the AWS specifics, and [[d4-load-balancing]] for how balancing fits into overall system design.

When something goes wrong, engineers look at a handful of signals: per-target request counts (uneven distribution), per-target error rates (one bad instance), healthy-host count over time (flapping checks), and `502`/`504` counts during deploys (draining or shutdown order).

## Trade-offs and alternatives

A load balancer buys horizontal scaling, failure isolation and zero-downtime deploys, at the cost of an extra hop, another highly available component to run, and settings — health thresholds, drain times, affinity — that must match the application's behaviour.

The alternatives move the decision elsewhere. **DNS-based balancing** returns several addresses and lets clients pick; it is simple and global but slow to react, because resolvers cache answers for the record's TTL and clients may ignore failed addresses badly (see [[c4-dns-cache-ttl]]). **Client-side load balancing** has each caller fetch the instance list from a discovery registry and choose itself, removing the middle hop and enabling per-request balancing for gRPC, at the cost of putting balancing logic in every client (see [[c4-service-discovery]]). A **service mesh** pushes the balancer into a sidecar beside every service ([[c4-service-mesh]]). Global balancing across regions uses DNS and anycast, covered in [[c4-anycast-geo-routing]].

## Common mistakes

- **Health check that tests every dependency.** One shared database blip removes all instances. Keep readiness about the instance; handle dependencies with timeouts and circuit breakers.
- **Health check that only opens a TCP port.** The app is "healthy" while every request fails. Probe an HTTP endpoint that reflects real readiness, and add passive checks.
- **No draining or graceful shutdown.** Deploys produce a burst of `502`s. Deregister first, wait, then shut down gracefully within the platform's grace period.
- **Using stickiness to hide in-memory sessions.** Users are still logged out on every deploy or crash, and load is uneven. Externalise the session.
- **Expecting an L4 balancer to spread gRPC requests.** It pins each connection. Use L7 or client-side balancing, or cap connection age.
- **Modulo hashing for cache affinity.** Adding one node moves most keys. Use consistent hashing.

## Interview perspective

**"Layer 4 versus layer 7?"** State what each can see and the consequences: L4 balances connections for any protocol, fast, can pass TLS through; L7 balances requests, routes by content, terminates TLS and adds headers. Mention a case for each (database proxy versus path-based microservice routing).

**"Which algorithm would you choose?"** Ask about the workload first: similar short requests → round robin; variable cost → least requests or power of two choices; per-key state → consistent hashing. Strong answers mention herding with many balancer nodes.

**"How do you deploy without dropping requests?"** Readiness gates new instances, deregistration plus draining removes old ones, graceful shutdown finishes in-flight work, and the timeouts nest. Mention the Kubernetes race between endpoint removal and `SIGTERM`.

**"What are sticky sessions and why avoid them?"** Same client to same target; needed for in-memory state; costs balance and does not survive failure. The better answer is a shared session store or tokens.

**Follow-up: "Why is my gRPC traffic all on one pod?"** Connection-level balancing of a multiplexed protocol.

## Practice

1. Five servers, weights 2, 1, 1, 1, 1. Write the order weighted round robin would hand out the next 12 requests, then extend the round-robin code above to implement it.
2. Change the consistent-hashing program to use 10 virtual nodes per server, then 1,000. How does the "moved" percentage change, and why?
3. Your service's readiness endpoint checks PostgreSQL, Redis and a payment provider. The payment provider has a 2-minute outage. Describe what the load balancer does and what users see. Redesign the endpoint.
4. A chat service on WebSockets runs four instances. After scaling to eight during a traffic spike, the new instances stay almost idle. Explain why and propose two fixes.

```quiz
Q: You need to load-balance PostgreSQL connections across read replicas. Which kind of balancer can do it?
- [x] A layer-4 balancer, because it forwards TCP connections without parsing the protocol
- [ ] Only a layer-7 balancer, because it understands queries
- [ ] Neither; databases cannot be load-balanced
- [ ] A layer-7 HTTP balancer with path-based routing
> PostgreSQL speaks its own protocol over TCP, not HTTP, so an HTTP-parsing L7 balancer cannot route it. An L4 balancer forwards whole connections regardless of protocol. (Specialised database-aware proxies exist, but a generic L7 HTTP balancer is not one of them.)
```

```quiz
Q: Three servers have 6, 2 and 2 open requests. A least-connections balancer receives one new request. Which statement is true?
- [ ] It goes to the first server, because round robin continues where it left off
- [x] It goes to one of the two servers with 2 open requests
- [ ] It is rejected until the loads are equal
- [ ] It goes to any server with equal probability
> Least connections compares current counts and picks the minimum; the busy server with 6 is avoided. The tie between the two servers with 2 is broken by order or randomly, depending on the implementation.
```

```quiz
Q: Why can a readiness check that includes the shared database make an outage worse?
- [ ] It slows down each health check request
- [x] When the database blips, every instance fails at once and the balancer removes them all
- [ ] Readiness failures restart the container, losing in-memory state
- [ ] The balancer caches the failure for the DNS TTL
> All instances share the database, so they fail readiness together, and the balancer has nothing left to route to (or fails open). Removing every instance does not help any user. Restarting is what a failed *liveness* probe causes, not readiness.
```

```quiz
Q: A gRPC client sends 2,000 requests per second over one HTTP/2 connection through an L4 balancer to five pods. What happens?
- [ ] The requests spread evenly, 400 per pod
- [x] All requests go to the one pod that received the connection
- [ ] The balancer splits the HTTP/2 streams across pods
- [ ] The connection is rejected because L4 cannot carry HTTP/2
> An L4 balancer picks a target per connection and cannot see the HTTP/2 streams inside it. Spreading individual requests needs an L7 proxy or client-side balancing, or a maximum connection age that forces periodic reconnects.
```

## Quick revision {#quick-revision}

- Load balancer: distributes work, removes failed targets, enables scaling and deploys. Parts: listener, pool/target group, algorithm, health checks, (L7) rules. Must itself be redundant.
- L4: sees IPs/ports, balances connections, any TCP/UDP protocol, fast, TLS passthrough, client IP preserved by packet-forwarding designs or via PROXY protocol. L7: parses HTTP, balances requests, routes by host/path/header, terminates TLS, adds `X-Forwarded-*`, HTTP health checks.
- Round robin (weighted for unequal capacity): assumes equal-cost requests. Least connections / least outstanding requests: adapts to slow requests. Power of two choices: avoids herding with many balancers.
- Hashing pins keys to targets; `hash % N` moves most keys when N changes; consistent hashing with virtual nodes moves about 1/N. Weak with hot keys; IP hashing groups NAT users.
- Active checks probe on a schedule with thresholds; passive checks eject targets with failing real traffic. Use both.
- Liveness = restart if broken (no dependency checks); readiness = route traffic or not (startup, shutdown, overload). Spring: `/actuator/health/liveness`, `/actuator/health/readiness`.
- Draining: stop new requests, finish in-flight, then close. Sequence: deregister → short wait (preStop) → graceful shutdown → exit before hard kill. Spring Boot 3.4+: graceful shutdown default, 30s phase timeout. AWS deregistration delay default 300s.
- Many balancers fail open when all targets are unhealthy.
- Sticky sessions: balancer cookie, app cookie or IP hash. Uneven load, slow scale-out, state still lost on failure. Prefer shared session store or tokens.
- Long-lived connections (WebSocket, SSE, HTTP/2, gRPC, pools) are balanced once; rebalance with connection max-age, jittered reconnects, L7 or client-side balancing.

## Key takeaways {#key-takeaways}

- Layer-4 balancers move connections for any protocol; layer-7 balancers understand HTTP and decide per request, at a small cost in work and the need to hold certificates.
- Pick the algorithm from the workload: rotation for uniform work, least-load for variable work, consistent hashing when targets hold per-key state.
- Health checks protect users only if they reflect the instance's own ability to serve; checking shared dependencies can remove every instance at once.
- Zero-downtime deploys come from readiness on startup and draining plus graceful shutdown on removal, with timeouts that nest.
- Session affinity papers over in-memory state at the cost of balance and resilience; stateless instances with shared session storage are the durable fix.
- Long-lived and multiplexed connections stay where they were first placed, which explains many cases of uneven load.
