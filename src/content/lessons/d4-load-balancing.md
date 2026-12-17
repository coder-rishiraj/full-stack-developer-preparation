---
summary: A load balancer spreads requests across many servers, steers around broken ones and gives clients one stable address. This lesson explains what balancers at layer 4 and layer 7 can and cannot see, how the common routing algorithms behave under uneven load, how health checks and draining remove and return servers, why sticky sessions are a trap, how proxies differ, and how traffic is routed between regions with DNS and anycast — with simulations you can run.
difficulty: intermediate
minutes: 95
objectives:
  - Explain what a load balancer does and how the balancer itself is kept from being a single point of failure
  - Compare layer 4 and layer 7 load balancing and choose between them for HTTP, gRPC and long-lived connections
  - Predict how round robin, weighted, least-connections, power-of-two-choices and hash routing behave with uneven servers and requests
  - Design health checks, failure thresholds and connection draining, and estimate how many requests fail before a dead server is removed
  - Choose between forward proxies, reverse proxies, GeoDNS and anycast for a given routing problem
---

## Introduction

As soon as a service runs on more than one server, every request faces a question: *which* server should handle it? Something must answer that question thousands of times a second, notice when a server breaks and stop sending it work, and present the whole pool to clients as one address so that servers can come and go without anyone updating anything. That something is a **load balancer**.

Load balancing looks simple — "send requests round the servers in turn" — and that simple version works until the first slow server, the first long-lived connection or the first crash. This lesson goes past the simple version. It covers what a balancer can see depending on the network layer it works at, how routing algorithms behave when servers and requests are not identical, how health checks decide that a server is dead (and how they get it wrong), why pinning users to servers causes trouble, how proxies relate to balancers, and how traffic is steered between data centres on different continents.

It builds on [[d4-scale-journey]], where the load balancer first appeared as the component that makes horizontal scaling possible, and on [[d4-performance-fundamentals]], whose queueing results explain why balancing *well* matters so much. It leads into [[d4-consistent-hashing]] (stable routing to stateful nodes), [[d6-service-discovery]] (how balancers learn which servers exist) and [[d7-global-traffic]] (multi-region traffic management).

## Before you start

- **The scale journey** — know why a service moves from one server to many stateless ones. See [[d4-horizontal-vs-vertical]] and [[d4-stateless-vs-stateful]].
- **HTTP and TCP basics** — a request travels over a TCP connection, optionally encrypted with TLS; HTTP adds methods, paths and headers on top. See [[c4-tcp]] and [[c4-http]].
- **DNS** — a name such as `api.example.com` is turned into IP addresses by resolvers that cache answers for a time to live (TTL). See [[c4-dns]].
- **Queueing intuition** — a busier server makes requests wait disproportionately longer. See [[d4-queueing-saturation]].

## The intuition: check-in desks at an airport

Think of a row of airline check-in desks with one queue manager at the front. Passengers do not choose a desk; the manager waves each one to a desk. A naive manager sends passengers to desks in strict order — 1, 2, 3, 4, 1, 2 — which works if every desk is equally fast and every passenger equally quick. But desk 4 is staffed by a trainee who takes twice as long, and some passengers bring six bags and a pet. Strict rotation builds a long line at desk 4 while desk 1 sits idle. A better manager glances at the desks and sends each passenger to the one with the fewest people waiting.

The manager also watches for desks that close. If desk 2's agent goes on a break without telling anyone, passengers sent there stand at an empty desk until the manager notices. How quickly the manager notices — and whether they notice a desk that is open but painfully slow — decides how many passengers are inconvenienced.

That scene contains most of this lesson: routing algorithms (rotation versus "fewest waiting"), heterogeneity (a slow desk, heavy passengers), health checking (noticing a closed desk), and a single entry point that hides which desks exist. The analogy breaks in two places. A real load balancer often cannot see a server's queue directly; it can only count the requests it has itself sent there. And there may be many load balancers, each making decisions without knowing what the others did — like several queue managers at different doors.

## What a load balancer does

A **load balancer** is a component that receives requests (or connections) addressed to one service and forwards each to one of several backend servers, chosen by an algorithm and limited to servers it believes are healthy. The set of backends is often called a **pool**, **upstream** or **target group**.

```mermaid title="A load balancer in front of a pool"
flowchart LR
    C1["Client"] --> VIP["Service address (one IP or name)"]
    C2["Client"] --> VIP
    VIP --> LB["Load balancer"]
    LB --> S1["Server 1"]
    LB --> S2["Server 2"]
    S3["Server 3 (failed checks)"]
    LB -.->|"health checks"| S1
    LB -.->|"health checks"| S2
    LB -.->|"health checks"| S3
```

What to notice: clients only ever know the service address. Server 3 has failed its health checks, so the balancer still probes it but sends it no traffic, and no client had to be told.

A balancer does five jobs, and a design should say which of them it relies on:

1. **Distribute load** so that no server is overwhelmed while others idle — the algorithm's job.
2. **Hide failures** by removing servers that fail health checks and, at layer 7, retrying some failed requests on another server.
3. **Provide one stable address** so servers can be added, removed or replaced (autoscaling, deploys) without clients changing anything.
4. **Terminate and offload** expensive per-connection work, especially TLS encryption, and sometimes compression or caching.
5. **Enable safe change**: draining a server before a deploy, shifting a small percentage of traffic to a new version (a canary), or switching between two whole environments (blue-green).

### Who balances the balancer?

A single load balancer is itself a single point of failure ([[d4-spof]]). Three patterns remove it:

- **Active-passive pair with a floating IP.** Two balancer machines share one virtual IP address; the active one holds it, and if it stops sending heartbeats, the passive one claims the address (the VRRP protocol, implemented by tools such as keepalived, does this). Failover takes seconds; connections in progress on the failed machine are lost.
- **Several active balancers behind DNS or routing.** DNS returns several balancer addresses, or routers spread packets across several balancer machines that announce the same address (equal-cost multipath routing). Large layer 4 balancers are built this way so that the balancing tier scales horizontally too.
- **A managed balancer.** Cloud load balancers run as a fleet spread across availability zones and scale automatically. You still choose how many zones it spans, and you still need the backends to span them.

### Sizing the balancing tier: a worked estimate

Balancers have capacity limits like any server. Suppose a service peaks at 150,000 requests per second with responses averaging 30 KB, and a load test showed that one self-managed layer 7 proxy instance comfortably handles 25,000 requests per second with TLS at about 60% CPU (a measured figure for one setup; yours will differ with hardware, request size and configuration).

- **Instances for throughput:** 150,000 ÷ 25,000 = 6 instances at peak.
- **Surviving a zone loss:** spread over 3 zones, the 2 surviving zones must carry all 6 instances' worth, so 3 per zone, **9 in total**.
- **Bandwidth:** 150,000 × 30 KB = 4.5 GB/s ≈ 36 Gbit/s in total, about 4–6 Gbit/s per instance (9 normally, 6 after a zone loss) — within typical 10–25 Gbit/s cloud network limits, but worth checking.
- **New TLS connections:** if 10% of requests arrive on fresh connections, that is 15,000 full TLS handshakes per second. A full handshake costs far more CPU than a request on an existing connection, so connection reuse and TLS session resumption matter as much as raw request rate ([[c4-tls-resumption]]).
- **Open connections:** with 400,000 idle keep-alive connections held open by clients, at an assumed 20–50 KB of memory each, the tier needs roughly 8–20 GB of memory for connections alone.

The lesson of the estimate: **request rate is only one of the balancer's limits**. Bandwidth, handshake rate and open connections can each be the bottleneck.

## Layer 4 vs Layer 7 Load Balancing {#d4-l4-vs-l7}

Load balancers are classified by the network layer at which they make their decision. A **layer 4 (L4) load balancer** works at the transport layer: it sees IP addresses, ports and the TCP or UDP protocol, and it routes whole **connections**, without reading what is inside them. A **layer 7 (L7) load balancer** works at the application layer: it ends the client's connection, reads the HTTP (or gRPC) request — method, path, host, headers, cookies — and routes each **request** on its own, opening its own connection to the chosen backend. The names come from the layered OSI networking model ([[c4-osi-vs-tcpip]]).

### What each one sees

```mermaid title="What each layer can base a decision on"
flowchart TB
    subgraph L4 ["Layer 4 sees"]
        A["Source IP and port"]
        B["Destination IP and port"]
        P["Protocol: TCP or UDP"]
    end
    subgraph L7 ["Layer 7 also sees"]
        H["Host and path: api.example.com/orders"]
        M["Method, headers, cookies"]
        G["Each request on a shared connection"]
    end
```

What to notice: everything in the bottom box is inside the encrypted, ordered byte stream. An L4 balancer cannot read it without becoming an L7 balancer.

### How a layer 4 balancer works

When a client opens a TCP connection, the L4 balancer picks a backend (often by hashing the connection's addresses and ports, so every packet of that connection goes to the same place) and forwards packets. Depending on the design, it rewrites addresses (network address translation, NAT), wraps packets in a tunnel, or uses **direct server return**, where replies go from the backend straight to the client without passing back through the balancer — useful when responses are much larger than requests. Because it never parses the payload or decrypts TLS, an L4 balancer is fast, handles any protocol (databases, game traffic, MQTT, raw TCP), and adds very little latency.

Its limit is that it balances connections, not requests. A connection that carries one request a minute and one that carries 5,000 requests a second count the same.

### How a layer 7 balancer works

An L7 balancer, usually called a **reverse proxy** (see [[d4-forward-reverse-proxy]]), accepts the client's TCP connection, completes the TLS handshake with the service's certificate, reads each HTTP request, chooses a backend for that request, and sends it over a connection from its own pool. Because it understands the request, it can:

- route by content: `/api/*` to the API pool, `/images/*` to the image pool, `Host: admin.example.com` to the admin pool;
- balance each request separately, even when many share one client connection (HTTP/2, gRPC);
- retry a failed idempotent request on another backend, set timeouts per route, and return a clean error page;
- add headers such as `X-Forwarded-For` (the client's original IP address) and a request ID for tracing ([[c4-proxy-forwarded-headers]]);
- enforce rate limits, authentication checks or a web application firewall at the edge.

It pays for this with CPU (TLS and HTTP parsing per request), some added latency, and the fact that it must understand the protocol.

### The gRPC trap

gRPC and other HTTP/2 clients open **one long-lived connection** and send all their requests over it. Behind an L4 balancer, each client's connection lands on one backend and stays there. With 10 clients and 10 backends that might look even; with 3 clients and 10 backends, 7 backends get nothing. Scaling the backend pool up does not help, because existing connections never move. The fixes are an L7 balancer that balances individual HTTP/2 streams, client-side balancing where the client opens connections to several backends itself ([[d6-client-server-discovery]]), or forcing connections to be recycled periodically. This is one of the most common real-world load-balancing bugs, and interviewers like it.

### TLS: where to decrypt

| Option | How it works | Choose this when... |
|---|---|---|
| Terminate at the balancer | Balancer holds the certificate, decrypts, sends plain HTTP to backends | Backends are on a trusted private network and you want L7 features with the least CPU on backends |
| Terminate and re-encrypt | Balancer decrypts, inspects, opens a new TLS connection to the backend | You need L7 routing *and* encryption on every hop (compliance, zero-trust networks) |
| Pass through | L4 balancer forwards encrypted bytes untouched; backends decrypt | End-to-end encryption is required and you can give up L7 features at the balancer |

### Comparison

| | Layer 4 | Layer 7 |
|---|---|---|
| Unit balanced | Connection | Request |
| Can route by path, host or header | No | Yes |
| Protocols | Any TCP/UDP | HTTP, HTTP/2, gRPC, WebSocket upgrades |
| TLS | Usually passed through | Usually terminated |
| Latency added | Very small | Small but higher (parsing, TLS) |
| Cost per request | Low | Higher |
| Long-lived multiplexed connections | Imbalance risk | Balanced per request |
| Retries on another backend | No (it cannot tell requests apart) | Yes, for safe requests |
| Typical tools | Linux IPVS, cloud network load balancers | NGINX, HAProxy, Envoy, cloud application load balancers |

Large systems often use both: an L4 tier at the edge spreads connections across a fleet of L7 proxies, which then route requests to services. Choose L4 alone for non-HTTP protocols, extreme throughput or when end-to-end encryption forbids inspection; choose L7 for HTTP services that need routing, per-request balancing or retries.

```quiz
Q: A team runs 12 instances of a gRPC service behind a layer 4 load balancer. Three busy client services each keep one HTTP/2 connection open. Dashboards show 3 instances at 90% CPU and 9 nearly idle. Adding 6 more instances changes nothing. Why?
- [ ] Round robin is broken in the balancer
- [x] The layer 4 balancer balances connections, and each client's single long-lived connection is pinned to one instance
- [ ] gRPC cannot be load balanced at all
- [ ] Health checks are marking the idle instances as unhealthy
> An L4 balancer chooses a backend when a connection opens and never sees the individual gRPC calls inside it. Three connections land on three instances; new instances get no existing connections. The fix is per-request balancing: an L7 proxy that understands HTTP/2, client-side load balancing across several connections, or periodic connection recycling. gRPC balances well with any of those.
```

## Round Robin, Least Connections & Weighted Routing {#d4-lb-algorithms}

A **load-balancing algorithm** is the rule a balancer uses to pick a backend for each new request or connection. The common ones are **round robin** (each server in turn), **weighted round robin** (in turn, but in proportion to configured capacity), **least connections** (the server with the fewest requests currently in progress), **random** and **power of two choices** (pick two servers at random, use the less busy one), and **hashing** (a function of the client, user or key decides the server, so the same input always goes to the same place). They differ in how much they know and how they behave when servers or requests are uneven.

### The algorithms

**Round robin** sends request 1 to server A, 2 to B, 3 to C, then back to A. It needs no information about the servers, is perfectly fair in *count*, and is the default in many balancers. It is a good choice when servers are identical and requests cost about the same.

**Weighted round robin** gives each server a weight in proportion to its capacity: a server with weight 2 gets twice as many requests as one with weight 1. It handles known differences — a newer machine type, a canary that should get 5% of traffic. NGINX uses a "smooth" variant that interleaves picks (A, A, B, A, A, B…) rather than sending runs to one server, so a heavy server does not receive bursts.

**Least connections** (in HTTP balancers often **least outstanding requests**) sends each request to the server with the fewest requests in progress. It reacts to *actual* load: a server that is slow, overloaded or handed expensive requests accumulates in-flight work and automatically gets less. It needs the balancer to track in-flight counts, which is easy for one balancer and harder for many independent ones.

**Random** picks uniformly at random. With many requests it evens out on average, but it does nothing about uneven servers.

**Power of two choices** picks two servers at random and sends to the one with fewer in-flight requests. A well-known result from the analysis of randomised load balancing (Michael Mitzenmacher and others) is that this tiny change — two samples instead of one — dramatically reduces the worst load compared with pure random. It matters in practice because it works well even when each balancer has a slightly stale or partial view: many balancers using least connections on the same stale information can all pile onto the one server that *looked* least busy (a "herd"), whereas random pairs spread them out. Envoy's least-request balancer uses this approach by default.

**Hashing** computes a hash of something in the request — the client IP, a user ID, a cache key — and maps it to a server, so the same key always goes to the same server. That is useful when servers hold state for particular keys (a cache shard, a chat room, a session), but it ignores load entirely, so a hot key overloads its server. Plain `hash mod N` reassigns almost every key when N changes; **consistent hashing** moves only about 1/N of keys ([[d4-consistent-hashing]], and the sticky-sessions section below shows the numbers).

### Hands-on: five algorithms, one uneven pool

The program below sends 40,000 requests (500 per second, at random times) to four servers. Servers A, B and C are new; D is older and takes twice as long per request. Each server works on 4 requests at a time and queues the rest. Requests are uneven too: 90% are light (about 10 ms on a new server) and 10% heavy (about 80 ms). The pool is about 60% busy overall, so there is capacity to spare — if it is used well. Random numbers are seeded, so the output is fixed.

```js title="lb-algorithms.js"
// Five load-balancing algorithms, same traffic, same four servers.
// Servers A-C are new; D is older and takes twice as long per request.
// Each server runs 4 requests at a time; extra requests queue on that server.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const exp = (rand, mean) => -mean * Math.log(1 - rand());
const SPEED = [1, 1, 1, 2];            // time multiplier per server
const WEIGHT = [2, 2, 2, 1];           // what an operator would configure for D
const SLOTS = 4;

const algorithms = {
  'random': (s, rand) => Math.floor(rand() * 4),
  'round robin': (s) => s.rr++ % 4,
  'weighted round robin': (s) => {
    // smooth weighted round robin: add weights, pick the largest, subtract the total
    let best = 0;
    for (let i = 0; i < 4; i++) { s.cw[i] += WEIGHT[i]; if (s.cw[i] > s.cw[best]) best = i; }
    s.cw[best] -= 7;
    return best;
  },
  'least connections': (s, rand) => {
    const min = Math.min(...s.inFlight);
    const tied = [0, 1, 2, 3].filter((i) => s.inFlight[i] === min);
    return tied[Math.floor(rand() * tied.length)];          // break ties at random
  },
  'power of two choices': (s, rand) => {
    const a = Math.floor(rand() * 4);
    let b = Math.floor(rand() * 3); if (b >= a) b++;          // a different server
    return s.inFlight[a] <= s.inFlight[b] ? a : b;
  },
};

function run(name, pickServer) {
  const rand = mulberry32(31);
  const lbRand = mulberry32(77);
  const s = { rr: 0, cw: [0, 0, 0, 0], inFlight: [0, 0, 0, 0] };
  const workerFree = SPEED.map(() => new Array(SLOTS).fill(0));
  const finishes = SPEED.map(() => []);            // finish times of accepted requests
  const latencies = [];
  const share = [0, 0, 0, 0];
  let t = 0;
  for (let i = 0; i < 40_000; i++) {
    t += exp(rand, 1000 / 500);                    // 500 requests per second
    // 90% light requests (mean 10 ms), 10% heavy (mean 80 ms) on a new server
    const work = rand() < 0.9 ? exp(rand, 10) : exp(rand, 80);
    for (let k = 0; k < 4; k++) {                  // what is still in flight now?
      finishes[k] = finishes[k].filter((f) => f > t);
      s.inFlight[k] = finishes[k].length;
    }
    const k = pickServer(s, lbRand);
    share[k]++;
    const w = workerFree[k];
    let slot = 0;
    for (let j = 1; j < SLOTS; j++) if (w[j] < w[slot]) slot = j;
    const start = Math.max(t, w[slot]);
    w[slot] = start + work * SPEED[k];
    finishes[k].push(w[slot]);
    latencies.push(w[slot] - t);
  }
  latencies.sort((a, b) => a - b);
  const pct = (p) => latencies[Math.ceil(p * latencies.length) - 1];
  const mean = latencies.reduce((a, b) => a + b, 0) / latencies.length;
  console.log(`${name.padEnd(21)} mean ${mean.toFixed(0).padStart(5)} ms  ` +
    `p50 ${pct(0.5).toFixed(0).padStart(5)}  p99 ${pct(0.99).toFixed(0).padStart(6)} ms  ` +
    `share A-D ${share.map((c) => Math.round((100 * c) / 40_000) + '%').join(' ')}`);
}
for (const [name, fn] of Object.entries(algorithms)) run(name, fn);
```

```output
random                mean   835 ms  p50    16  p99   5722 ms  share A-D 25% 25% 25% 26%
round robin           mean  1139 ms  p50    15  p99   8528 ms  share A-D 25% 25% 25% 25%
weighted round robin  mean    24 ms  p50    11  p99    228 ms  share A-D 29% 29% 29% 14%
least connections     mean    20 ms  p50     9  p99    207 ms  share A-D 28% 28% 28% 16%
power of two choices  mean    21 ms  p50     9  p99    207 ms  share A-D 28% 28% 27% 17%
```

- **Round robin and random fail badly even though the pool has spare capacity.** Both give D a quarter of the traffic, but D can only handle about a seventh. D's queue grows for the whole run, so its requests wait seconds: the mean is over 800 ms and the p99 over 5 s. The p50 still looks fine (15 ms), because three-quarters of requests go to healthy servers — a reminder to watch the p99.
- **Weighted round robin fixes the known difference.** Weights 2:2:2:1 send D 14% of requests and the p99 falls to 228 ms. But someone had to know and configure that D is slower, and the weights do nothing about uneven *requests*.
- **Least connections adapts without being told.** It sends D 16% — about what D can handle — and gives the best mean, because it also steers around servers that are momentarily busy with heavy requests.
- **Power of two choices gets almost the same result** while looking at only two servers per decision. That is why it is preferred when many balancers share a pool and none can see the whole picture.

> [!TIP] Try changing it
> Set `SPEED` to `[1, 1, 1, 1]` (identical servers) and run again. Round robin becomes respectable, and the gap to least connections narrows to what uneven requests cause. Algorithms matter most when the pool or the work is uneven — which, in production, it nearly always is (noisy neighbours, garbage-collection pauses, mixed request types).

### Choosing an algorithm

| Algorithm | Needs | Handles uneven servers | Handles uneven requests | Keeps a key on one server | Choose this when... |
|---|---|---|---|---|---|
| Round robin | Nothing | No | No | No | Identical servers, uniform cheap requests |
| Weighted round robin | Configured weights | Known differences only | No | No | Mixed instance sizes, canary percentages |
| Least connections / outstanding requests | In-flight counts | Yes | Yes | No | Request costs vary; long-lived connections (WebSockets) |
| Power of two choices | In-flight counts for two servers | Yes | Yes | No | Many independent balancers, large pools |
| Hash / consistent hash | A key per request | No | No | Yes | Backends hold per-key state (caches, shards, rooms) |

Two practical warnings. **New servers and least connections**: a freshly started server has zero connections, so least connections floods it — while its caches are cold and its runtime is still warming up. Balancers offer a **slow start** period that ramps a new server's share over tens of seconds. **Least connections and errors**: a broken server that fails requests instantly always has few in-flight requests, so least connections sends it *more* traffic. Health checks and outlier detection, covered next, must catch it.

```quiz
Q: Each of 20 API gateway instances independently balances requests across the same 200 backend servers. Each gateway knows only its own in-flight counts. Which algorithm best avoids all gateways sending a burst to the same server that briefly looks idle?
- [ ] Least connections, because it always picks the least loaded server
- [x] Power of two choices, because random sampling spreads decisions while still avoiding busy servers
- [ ] Round robin, because it ignores load
- [ ] IP hash, because the same client always goes to the same server
> When many balancers act on partial or stale views, strict least connections makes them all choose the same "least loaded" server at once. Power of two choices compares only two randomly chosen servers per decision, so different gateways pick different servers, while still avoiding the busy one in each pair. Round robin ignores load entirely, and IP hash ignores load and can concentrate traffic behind shared addresses.
```

## Health Checks & Failure Removal {#d4-health-check-routing}

A **health check** is a test a load balancer uses to decide whether a backend should receive traffic. **Failure removal** is taking a backend out of rotation when checks fail and returning it when they pass again. Health checks are the mechanism that turns a pool of servers into a system that survives the loss of any one of them — and badly designed checks are a frequent cause of outages in their own right.

### Active and passive checks

**Active health checks** are probes the balancer sends on a schedule: open a TCP connection, or request `GET /health` and expect a 200 within a timeout. Each check has an **interval** (how often), a **timeout** (how long to wait), an **unhealthy threshold** (how many consecutive failures remove the server) and a **healthy threshold** (how many consecutive successes return it). Thresholds above 1 stop a single dropped packet from removing a healthy server.

**Passive health checks**, also called **outlier detection**, watch real traffic: if a backend returns several errors in a row, or its error rate or latency is far worse than its peers', eject it for a period, then try again. They react in milliseconds under load, because real requests arrive much more often than probes, but they need traffic to observe and they can only act after real users have seen errors.

Most robust setups use both: passive detection for speed, active checks to confirm recovery and to catch servers that receive no traffic.

### Hands-on: how many requests fail before a dead server is removed?

The program below models a pool of four servers receiving 1,000 requests per second by round robin. One server dies at t = 60 s and is repaired at t = 120 s. It compares four active-check configurations and one passive configuration, counting requests sent to the dead server before removal and how long the repaired server waits before it gets traffic again.

```js title="health-checks.js"
// A server dies at t = 60 s and comes back at t = 120 s.
// How many requests fail before the load balancer notices, and how long
// does the repaired server sit idle before it is trusted again?
const RATE = 1000;                // requests per second to the whole pool
const SERVERS = 4;                // round robin, so the dead one gets 1/4
const DIES = 60, RECOVERS = 120;

function active(interval, unhealthyAfter, healthyAfter) {
  // Checks run every `interval` seconds, starting 0.3 s into the run.
  let fails = 0, oks = 0, removedAt = null, restoredAt = null;
  for (let t = 0.3; t < 300; t += interval) {
    const up = t < DIES || t >= RECOVERS;
    if (removedAt === null) {
      fails = up ? 0 : fails + 1;
      if (fails === unhealthyAfter) removedAt = t;
    } else if (restoredAt === null) {
      oks = up ? oks + 1 : 0;
      if (oks === healthyAfter) { restoredAt = t; break; }
    }
  }
  return { removedAt, restoredAt };
}

function report(label, removedAt, restoredAt) {
  if (removedAt === null) {
    const failed = (RECOVERS - DIES) * (RATE / SERVERS);
    console.log(`${label.padEnd(34)} never removed: all ${failed} requests to it failed`);
    return;
  }
  const failed = Math.round((removedAt - DIES) * (RATE / SERVERS));
  console.log(`${label.padEnd(34)} removed after ${(removedAt - DIES).toFixed(2).padStart(5)} s, ` +
    `${String(failed).padStart(5)} requests failed, back in rotation ` +
    `${(restoredAt - RECOVERS).toFixed(2).padStart(5)} s after repair`);
}

for (const [i, u, h] of [[30, 3, 3], [10, 3, 2], [5, 2, 2], [2, 2, 2]]) {
  const r = active(i, u, h);
  report(`active: every ${i} s, ${u} fails / ${h} oks`, r.removedAt, r.restoredAt);
}
// Passive (outlier detection): watch real responses; eject after 5 errors in a
// row, then try the server again after a 30 s ejection period.
const removed = DIES + 5 / (RATE / SERVERS);
let back = removed + 30;
while (back < RECOVERS) back += 30;    // each failed retry re-ejects it for 30 s here
report('passive: 5 errors in a row', removed, back);
```

```output
active: every 30 s, 3 fails / 3 oks never removed: all 15000 requests to it failed
active: every 10 s, 3 fails / 2 oks removed after 20.30 s,  5075 requests failed, back in rotation 10.30 s after repair
active: every 5 s, 2 fails / 2 oks removed after  5.30 s,  1325 requests failed, back in rotation  5.30 s after repair
active: every 2 s, 2 fails / 2 oks removed after  2.30 s,   575 requests failed, back in rotation  2.30 s after repair
passive: 5 errors in a row         removed after  0.02 s,     5 requests failed, back in rotation  0.02 s after repair
```

- **Slow checks can miss an outage entirely.** With a 30-second interval and a threshold of 3, the 60-second outage produces only two failed checks, so the server is never removed and every one of its 15,000 requests fails. Detection time is roughly interval × threshold, and it must be shorter than the failures you care about.
- **Faster checks cut failed requests proportionally.** Moving from 10 s × 3 to 2 s × 2 cuts failures from about 5,000 to about 600. The cost is more probe traffic and a higher risk of removing a server that was only briefly slow.
- **Passive detection is fastest under load.** Five failed real requests are seen within 20 ms. In a real system those five users still saw errors unless the balancer retried them on another server, which an L7 balancer can do for idempotent requests ([[d4-idempotency]]).
- **Recovery takes time too.** A repaired server waits up to interval × healthy threshold before receiving traffic. Real outlier detectors also lengthen the ejection period each time the same server is ejected again, which this model simplifies.

### Shallow and deep checks

What should `/health` check? A **shallow check** only confirms the process is running and can answer HTTP. A **deep check** also verifies dependencies: can it reach the database, the cache, the downstream services? Deep checks catch more real problems — a server whose database connection pool is broken is useless even though its process is fine. But they carry a dangerous failure mode: if the *shared* database slows down, every server's deep check fails at once, the balancer removes the entire pool, and a partial degradation becomes a total outage.

The usual compromise: the readiness check verifies what is **local to the instance** (it has finished starting, has free capacity, its own connections are healthy) and avoids failing on shared dependencies that every instance needs; dependency failures are handled with timeouts, circuit breakers and fallbacks instead ([[c12-health-check-anti-patterns]]).

### Liveness, readiness and fail-open

Orchestrators separate two questions that are easy to confuse. In Kubernetes, a **liveness probe** asks "is this process stuck beyond repair?" — failing it restarts the container. A **readiness probe** asks "should this instance receive traffic right now?" — failing it removes the pod from the service's endpoints without restarting it (a **startup probe** holds the other two off while a slow application boots). Wiring a dependency check into liveness is a classic mistake: a database blip restarts every pod, and they all reconnect to the struggling database at once ([[c4-health-readiness-draining]]).

Balancers also need a rule for when *every* backend looks unhealthy. Sending traffic nowhere guarantees an outage; sending it to "unhealthy" backends may work if the checks themselves are wrong. Many balancers therefore **fail open**: AWS application load balancers route to all targets when none is healthy, and Envoy has a "panic threshold" (50% by default) below which it ignores health status and balances across all hosts. Know which behaviour your balancer has.

### Draining: removing a server gracefully

Health checks handle unplanned removal. Planned removal — a deploy, a scale-down — should be graceful. **Connection draining** (also called deregistration delay) stops sending *new* requests to a server while letting requests already in progress finish, up to a time limit, before the server is stopped. The sequence on a typical deploy is: mark the instance not ready → balancer stops routing new requests to it → in-flight requests complete (or the drain timeout expires) → the process shuts down. Without it, every deploy cuts off requests mid-flight. Long-lived connections such as WebSockets need a longer drain or an explicit "please reconnect" message, since they may never finish on their own ([[d6-websocket-scaling]]).

```quiz
Q: A team makes their readiness check query the shared PostgreSQL primary. During a 40-second database failover, what is the most likely result?
- [ ] Only requests that need the database fail, as intended
- [x] Every app instance fails readiness at once, the balancer has no healthy targets, and requests that did not need the database (cached pages, static responses) fail too
- [ ] Nothing changes, because readiness checks do not affect routing
- [ ] Each instance is restarted, which speeds up recovery
> A check on a shared dependency fails identically on every instance, so the whole pool is removed together. Requests that could have been served from caches are lost, and the outage looks total. Readiness should reflect what is local to the instance; shared dependency failures belong to timeouts, circuit breakers and fallbacks. Restarting happens on liveness failure, not readiness — and restarting every instance during a database failover would make things worse.
```

## Sticky Sessions & Why Stateless Is Easier {#d4-sticky-sessions}

**Sticky sessions** (also called session affinity or session persistence) make a load balancer send all requests from the same client to the same backend server. They exist to support servers that keep per-user state in memory — a logged-in session, a shopping cart, a partially uploaded file — so that the user keeps landing where their state is. They work, and they are sometimes the right tool, but they trade away most of what makes a load-balanced pool easy to run. The alternative, **stateless servers** that keep user state in a shared store, is why modern services are built the way [[d4-stateless-vs-stateful]] describes.

### How stickiness is implemented

- **Balancer cookie.** On the first response, the balancer adds a cookie naming (or encoding) the chosen server; later requests carrying it go to that server. This is the most common method for HTTP.
- **Application cookie.** The balancer routes by a cookie the application sets, such as a session ID, typically by hashing it.
- **Source IP hash.** The balancer hashes the client's IP address. It works for any protocol, including L4, but many users can share one public IP address (offices, mobile carriers using carrier-grade NAT), and one user's IP can change (a phone moving from Wi-Fi to mobile data), so it is both lumpy and leaky.

### Hands-on: stickiness by IP versus by cookie, and scale-down

The program below has 10,000 users, 3,000 of whom work at one company whose office reaches the internet through a single address. It compares routing by IP hash and by cookie hash across four servers, then removes one server and counts how many users land on a different server — that is, lose an in-memory session — with `hash mod N` versus a consistent-hashing ring.

```js title="sticky-sessions.js"
// Sticky routing: by client IP versus by cookie, and what happens on scale-down.
function hash(str) {          // FNV-1a, then a final mix so low bits are well spread
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35); h ^= h >>> 16;
  return h >>> 0;
}
const USERS = 10_000;
// 3,000 users work at one company whose office reaches the internet through
// a single NAT address; everyone else has their own address.
const users = Array.from({ length: USERS }, (_, i) => ({
  id: 'user-' + i,
  ip: i < 3000 ? '203.0.113.7' : `198.51.${(i >> 8) & 255}.${i & 255}`,
}));

function loads(route, n) {
  const count = new Array(n).fill(0);
  for (const u of users) count[route(u, n)]++;
  return count.map((c) => (100 * c / USERS).toFixed(1).padStart(5) + '%').join(' ');
}
const byIp = (u, n) => hash(u.ip) % n;
const byCookie = (u, n) => hash(u.id) % n;    // cookie set on first visit
console.log('share of users per server (4 servers)');
console.log('  IP hash     ', loads(byIp, 4));
console.log('  cookie hash ', loads(byCookie, 4));

// Scale down from 4 servers to 3. Who loses their session (lands elsewhere)?
function ring(servers, vnodes) {           // consistent hashing ring
  const points = [];
  for (const s of servers) for (let v = 0; v < vnodes; v++) points.push([hash(`${s}#${v}`), s]);
  return points.sort((a, b) => a[0] - b[0]);
}
function onRing(points, key) {
  const h = hash(key);
  for (const [p, s] of points) if (p >= h) return s;
  return points[0][1];                     // wrap around
}
const four = ['s0', 's1', 's2', 's3'], three = ['s0', 's1', 's2'];
const r4 = ring(four, 100), r3 = ring(three, 100);
let modMoved = 0, ringMoved = 0;
for (const u of users) {
  if (hash(u.id) % 4 !== hash(u.id) % 3) modMoved++;
  if (onRing(r4, u.id) !== onRing(r3, u.id)) ringMoved++;
}
console.log('\nremove one of 4 servers');
console.log(`  hash mod N         ${(100 * modMoved / USERS).toFixed(1)}% of users moved`);
console.log(`  consistent hashing ${(100 * ringMoved / USERS).toFixed(1)}% of users moved` +
  ' (only those on the removed server)');
```

```output
share of users per server (4 servers)
  IP hash       17.8%  17.3%  47.3%  17.6%
  cookie hash   25.2%  25.3%  25.0%  24.5%

remove one of 4 servers
  hash mod N         74.7% of users moved
  consistent hashing 25.4% of users moved (only those on the removed server)
```

- **IP stickiness concentrates load.** All 3,000 office users hash to the same server, which carries 47% of users while the others carry about 18%. Cookie-based stickiness spreads users evenly, because each user has their own key.
- **Scale-down with `hash mod N` is a mass logout.** Going from 4 to 3 servers changes `hash mod N` for about three-quarters of users, so 75% lose their in-memory sessions — even though only a quarter of the servers went away.
- **Consistent hashing limits the damage to the removed server's users**, about a quarter. That is the best any sticky scheme can do: users on a server that disappears lose whatever was only in its memory.

### Why stateless is easier

Stickiness makes every one of the balancer's jobs harder:

- **Uneven load.** Sessions are pinned at login; a server that collects several heavy users stays hot for hours, and the algorithm cannot move them.
- **Failure loses state.** When a server crashes, its users' sessions are gone. Redundancy across servers does not protect state that exists on only one.
- **Scaling is slow.** New servers receive only *new* sessions, so adding capacity during a spike helps late; removing a server means waiting for its sessions to expire or logging users out.
- **Deploys are slow.** Draining must wait for sessions, not only requests.

A **stateless** application server keeps no per-user state between requests in its own memory. Session data lives in a signed token sent by the client (such as a JSON Web Token, with its own revocation trade-offs; see [[d6-authentication]]) or in a shared store such as Redis or a database. Any server can then handle any request, every algorithm and health-check feature works as designed, and a crash loses only the requests in progress.

### When stickiness is still right

Affinity remains the right choice where the state is large, short-lived and expensive to move: a WebSocket or game server holding a live connection and room state, a server with a large per-user in-memory cache where routing the same user to the same server raises the hit ratio, or a legacy application that cannot be changed yet. In those cases, prefer cookie or key-based affinity over IP, use consistent hashing so pool changes move as few users as possible, and plan for state loss on failure (clients that reconnect and resume, as in [[d6-reconnect-resume]]).

```quiz
Q: An e-commerce site keeps carts in each app server's memory with IP-hash stickiness. During a sale, ops add 4 servers to the existing 4. What happens to existing users and to load?
- [ ] Load spreads evenly across all 8 servers immediately and no carts are lost
- [x] With hash mod N, about half of users are rehashed to a different server and lose their carts, and users behind shared IPs still overload single servers
- [ ] Only new users are affected because IP hashes never change
- [ ] Nothing happens until the old servers are restarted
> Changing N from 4 to 8 changes hash mod N for about half of keys, moving those users to servers that do not hold their carts. Consistent hashing would move fewer, but the IP-based imbalance remains either way. Moving carts to a shared store (stateless servers) removes the problem: adding servers then helps immediately and loses nothing.
```

## Forward vs Reverse Proxy {#d4-forward-reverse-proxy}

A **proxy** is an intermediary that receives a request and makes another request on the sender's behalf. A **forward proxy** acts for **clients**: it sits in front of a group of clients (a company's laptops, a set of servers making outbound calls) and sends their requests out to the internet; the destination sees the proxy, not the client. A **reverse proxy** acts for **servers**: it sits in front of a group of servers and receives requests from the internet on their behalf; the client sees the proxy, not the servers. An L7 load balancer is a reverse proxy whose main job is spreading load. The two kinds use much of the same software but solve opposite problems.

```mermaid title="Same software, opposite sides"
flowchart LR
    subgraph Org ["Client side"]
        L1["Laptop"] --> FP["Forward proxy"]
        L2["Build server"] --> FP
    end
    FP --> NET["Internet"]
    NET --> RP["Reverse proxy"]
    subgraph Svc ["Server side"]
        RP --> W1["Web server 1"]
        RP --> W2["Web server 2"]
    end
```

What to notice: the forward proxy is configured by and serves the clients' organisation; the reverse proxy is configured by and serves the website's owner. Each hides its own side from the other.

### What a forward proxy is for

- **Egress control** — only allow outbound calls to approved destinations, which matters for security and compliance (a compromised server cannot call an attacker's machine).
- **A single outbound identity** — partners can allow-list one IP address instead of every server.
- **Caching and inspection** — a shared cache of downloads, or content filtering on a corporate network.
- **Anonymity** — the destination sees the proxy's address.

Clients must know to use a forward proxy (by configuration or by the network forcing traffic through it).

### What a reverse proxy is for

- **Load balancing and health checks** across backends.
- **TLS termination** so certificates live in one place.
- **A single entry point** that hides internal topology and lets you move, split or replace services behind it.
- **Caching and compression** of responses, and serving static files directly.
- **Protection** — rate limits, request size limits, a web application firewall ([[d6-request-validation-waf]]), and absorbing slow clients so backends are not tied up by them ([[c4-proxy-buffering-timeouts]]).

Clients do not know a reverse proxy exists; they think they are talking to the website.

### Relatives: API gateways, sidecars and client-side balancing

An **API gateway** is a reverse proxy specialised for APIs, adding authentication, per-client rate limits, request transformation and API versioning ([[d6-gateway-vs-load-balancer]]). A **service mesh** places a small proxy (a **sidecar**) next to every service instance; each sidecar is a forward proxy for its service's outbound calls and a reverse proxy for its inbound ones, giving every internal call retries, timeouts, encryption and balancing without application code ([[d6-service-mesh]]). **Client-side load balancing** removes the middle box entirely: the client library looks up the list of instances in a service registry and chooses one itself, saving a network hop at the cost of putting balancing logic in every client ([[d6-client-server-discovery]]).

| Option | Extra hop | Where the logic lives | Choose this when... |
|---|---|---|---|
| Central reverse proxy / L7 balancer | Yes | One tier you operate | Traffic from the internet; a clear edge |
| API gateway | Yes | One tier, API-aware | Public or partner APIs needing auth, quotas, versioning |
| Sidecar mesh | Yes (local) | Next to every instance | Many internal services in several languages |
| Client-side balancing | No | In each client library | Few languages, latency-sensitive internal calls, gRPC |

```quiz
Q: A bank's backend servers must call a payment partner, and the partner only accepts connections from two allow-listed IP addresses. The bank has 60 servers that autoscale. What should the bank put in place?
- [ ] A reverse proxy in front of the partner's servers
- [x] A forward (egress) proxy pair with fixed IP addresses that the bank's servers send outbound calls through
- [ ] Sticky sessions on the bank's load balancer
- [ ] An L4 load balancer in front of the bank's servers
> The need is on the client side: many changing bank servers must appear as two fixed addresses. A forward proxy (or a NAT gateway, which does the same at a lower layer) gives outbound traffic a stable identity and a place to enforce egress policy. A reverse proxy belongs to the server's owner — here the partner — and the bank's inbound balancer is irrelevant to outbound calls.
```

## GeoDNS, Anycast & Global Routing {#d4-geo-dns-routing}

**Global routing** decides which data centre or region a user's request goes to, before any regional load balancer is involved. Its goals are to send users to a nearby, healthy site (for latency) and away from a failed one (for availability). The two main tools are **GeoDNS**, where the DNS server answers the same name with different IP addresses depending on where the request appears to come from, and **anycast**, where the same IP address is announced from many locations and the internet's routing delivers each packet to the nearest one in network terms. A third option, a **global load balancer**, is a provider's managed combination of the two.

### GeoDNS and its relatives

When a resolver asks for `api.example.com`, a GeoDNS server looks at the resolver's IP address (or, if the resolver passes it, part of the client's own address via the EDNS Client Subnet extension), estimates its location, and returns the address of the nearest region. Variants route by measured **latency** (answer with the region that has the lowest measured latency from that network), by **weight** (send 10% to a new region), or by **failover** (answer with the primary region unless its health check fails).

DNS routing is simple, cheap and works with any protocol. Its weakness is **caching**. A DNS answer is cached by resolvers and clients for its TTL, and some clients and resolvers keep answers longer than the TTL says. When a region fails, users holding the old answer keep trying the dead region until their cache expires. A worked estimate of failover time with a 60-second TTL:

- Health checks detect the failure: assume 3 checks × 10 s = **30 s**.
- The DNS provider updates its answers: **a few seconds**.
- Cached answers expire: up to **60 s** for well-behaved resolvers.
- Clients that cache beyond the TTL: **minutes**, for a tail of users.

So roughly **1.5 minutes for most users, longer for some**. Lowering the TTL to 10 s speeds this up at the cost of many more DNS queries. DNS failover is good enough for many services, but not for those needing recovery in seconds.

### Anycast

With anycast, several sites announce the same IP address range to the internet using the Border Gateway Protocol (BGP), the protocol networks use to exchange routes. Each router forwards packets along its best path, which usually leads to a nearby site. If a site fails and withdraws its announcement, routers converge on the next best site, typically within seconds to a minute or so, and *no client cache is involved*, because the address never changes. Anycast is used for DNS root servers, large public DNS resolvers, CDNs and global load balancers.

Its caveats: "nearest" means nearest by network routing, not geography, so some users land on a farther site; and because a route change mid-connection could send a TCP connection's packets to a different site, anycast deployments keep routes stable and usually terminate connections at the edge, then forward over their own network ([[c4-anycast-geo-routing]]).

```mermaid title="Two ways to reach the nearest region"
flowchart TB
    U["User in Paris"] --> R["DNS resolver"]
    R -->|"which IP for api.example.com?"| G["GeoDNS"]
    G -->|"answer: Frankfurt IP"| R
    U -->|"connects to Frankfurt IP"| FRA["Frankfurt region"]
    U2["User in Paris"] -->|"connects to 192.0.2.1"| BGP["Internet routing (BGP)"]
    BGP -->|"nearest announcement"| EDGE["Nearest edge site"]
    EDGE --> FRA2["Frankfurt region"]
```

What to notice: GeoDNS decides once per DNS lookup and the answer is cached; anycast decides per packet in the network, so changes take effect without waiting for any cache.

### Comparison

| Method | Latency to users | Failover speed | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single region, no global routing | Poor for distant users | None (region loss = outage) | Lowest | Lowest | Whole service down with the region | One market, availability target met by zones |
| DNS failover (primary/backup) | Primary region for all | ~1–2 min plus cache tail | Low | Low | Cached clients keep hitting dead region | Disaster recovery for a mostly single-region service |
| GeoDNS / latency routing | Good | ~1–2 min plus cache tail | Low–moderate | Moderate (data must exist in each region) | As above, per region | Multi-region services where minute-level failover is acceptable |
| Anycast / global load balancer | Good, network-nearest | Seconds to about a minute | Higher (provider or own network) | Higher | Traffic shifts without client action | Global, latency-sensitive, high-availability services |

Routing users to a region is the easy half. The hard half is having their data there, which [[d4-multi-datacenter-evolution]] and [[d7-multi-region]] cover.

```quiz
Q: A service uses DNS failover with a 300-second TTL. The primary region fails. Health checks mark it down after 30 s and DNS is updated immediately. Roughly how long until most users reach the backup region, and what is the cheapest way to make it faster?
- [ ] 30 seconds; nothing needs changing
- [x] Up to about 5.5 minutes for most users; lower the TTL (for example to 30–60 s)
- [ ] Instantly, because DNS changes propagate at once
- [ ] Never, because clients cache DNS forever
> Detection (30 s) plus up to one TTL (300 s) of cached answers gives about 5.5 minutes for well-behaved resolvers, with a tail of clients that cache longer. Lowering the TTL is the cheap fix, at the price of more DNS queries. Moving to anycast or a global load balancer removes the dependence on client caches altogether, at a higher cost.
```

## Failure walkthroughs

### A load balancer node dies

Take a pair of self-managed L7 balancers in active-passive mode sharing a floating IP, in front of six app servers.

1. **t = 0** — the active balancer's host loses power. All TCP connections through it are gone; requests in progress fail.
2. **t = 0–3 s** — the passive balancer stops receiving heartbeats. After its configured number of missed heartbeats, it claims the floating IP and announces it to the local network.
3. **t ≈ 3 s** — new connections reach the standby. Clients with keep-alive connections see resets and reconnect; HTTP clients with retries recover transparently for idempotent requests, others show an error.
4. **What to check in the design:** the standby must have the same configuration and certificates (store them centrally); it must be sized for full load alone; and the pair should sit in different zones, or a zone outage takes both.

### An availability zone goes dark

Six app servers, two per zone, behind a managed balancer spanning three zones, at 60% utilisation.

1. **t = 0** — zone C loses power. Two servers vanish; the balancer's own nodes in zone C vanish too.
2. **t = 0–10 s** — clients resolved to zone C's balancer nodes fail to connect; the managed balancer's DNS stops returning those nodes. Requests in flight on the two lost servers fail.
3. **t ≈ 10–20 s** — health checks remove the two dead servers. The four survivors now carry 100% of traffic: 60% × 6 ÷ 4 = **90% utilisation**. By the queueing results in [[d4-queueing-saturation]], p99 latency climbs steeply at 90%.
4. **Minutes later** — autoscaling adds servers in zones A and B; latency recovers as utilisation falls. If the fleet had been sized so that two zones could carry the peak at a safe utilisation (as in the sizing estimate above), step 3 would be a blip rather than a slowdown.

### A health check that flaps

A deep health check calls the database with a 1-second timeout. Under peak load, database latency hovers around 1 second.

1. Some checks time out; servers cross the unhealthy threshold and are removed.
2. The remaining servers take their load, get busier, and their checks start timing out too.
3. Removed servers, now idle, pass checks and return — and are immediately flooded.
4. The pool oscillates, and the total capacity in rotation is well below the fleet size. The fix is to make readiness local, use a check timeout well above normal latency, require several successes before returning a server, and use slow start for returning servers.

## In real systems

Most production stacks combine several layers of balancing. A typical web request is steered to a region by anycast or GeoDNS, reaches an L4 tier that spreads connections across L7 proxies, which terminate TLS and route by path to service pools; inside the platform, services call each other through a mesh sidecar or client-side balancing. Each layer uses the algorithm that suits its unit of work — hashing of connection addresses at L4, least outstanding requests or power of two choices at L7, consistent hashing for stateful tiers such as caches.

Operationally, the balancer is the best observation point in the system. Request rates, error rates and latency percentiles per backend come from its logs and metrics; uneven distributions, slow backends and draining progress are visible there first ([[d7-golden-signals]]). Deploy tooling drives it: canaries are weights, blue-green is a pool switch, and graceful shutdown is draining.

Managed cloud balancers have made the basic setup easy, and moved the mistakes into configuration: health check paths that test the wrong thing, idle timeouts shorter than the application's long requests, and missing cross-zone settings. Those are the things to review.

## Trade-offs and alternatives

| Choice | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| L4 balancing | Lowest added | n/a | Low | Low | Fast, but cannot retry requests | Non-HTTP protocols, very high throughput, TLS passthrough |
| L7 balancing | Small added | n/a | Moderate | Moderate | Can retry and route around failures per request | HTTP/gRPC services needing routing and per-request balance |
| Least connections / P2C | Best under uneven load | n/a | Low | Low | Can favour fast-failing servers without outlier detection | Default for HTTP request balancing |
| Hash / consistent hash | Good if it raises cache hits | Keeps a key's state on one node | Low | Moderate | Hot keys overload one server; node loss loses its keys | Stateful or cache tiers |
| Sticky sessions | Neutral | Session lives on one server | Low | Low at first, high to operate | Server loss logs users out; uneven load | Legacy apps, live connections, large per-user state |
| Stateless servers with shared store | Adds a store lookup (~1 ms) | Shared, consistent sessions | Store cost | Moderate | Store becomes a dependency needing its own redundancy | Almost all new web services |
| DNS-based global routing | Good | n/a | Low | Low | Failover slowed by caches | Minute-level failover acceptable |
| Anycast / global LB | Good | n/a | Higher | Higher | Fast failover, no client cache | Global, high-availability services |

## Common mistakes

**Making the balancer a single point of failure.** One balancer in front of ten servers raises capacity but not availability. Run a pair or a managed multi-zone balancer.

**Balancing long-lived connections at L4.** gRPC, HTTP/2 and WebSocket clients hold connections for hours; an L4 balancer pins them and new servers sit idle. Balance per request at L7, balance on the client, or recycle connections.

**Health checks on shared dependencies.** A readiness check that fails when the shared database is slow removes every server at once. Check what is local; handle dependencies with timeouts and fallbacks.

**Using liveness for dependency failures.** Restarting every instance because the database blinked makes recovery slower.

**Health checks slower than the failures they should catch.** Detection takes about interval × threshold; a 30-second interval with threshold 3 never removes a server that is down for a minute.

**Relying on IP stickiness.** Offices and mobile carriers put thousands of users behind one address; one server ends up with a large share. If affinity is needed, key it on a cookie or user ID.

**Forgetting draining.** Stopping a server without draining cuts requests mid-flight on every deploy.

**Assuming DNS failover is instant.** Cached answers keep users on a dead region for at least a TTL, and some clients longer.

## Interview perspective

Load balancers appear in nearly every high-level design, and interviewers use them to probe whether you understand what the box actually does.

> [!INTERVIEW] What a strong answer sounds like
> "Clients reach the nearest region through latency-based DNS. In each region, a managed L7 load balancer across three zones terminates TLS and routes by path. App servers are stateless, with sessions in Redis, so the balancer can use least outstanding requests with slow start. Readiness checks are local to each instance; the database is protected by timeouts and a circuit breaker rather than by the health check. Deploys drain connections for 30 seconds. I've sized the app tier so two zones can carry peak at about 70% CPU."

Questions you may be asked, and what a strong answer covers:

- **"L4 versus L7 — when would you use each?"** What each sees (connections versus requests), what each enables (routing, retries, TLS termination), the costs, and the gRPC/HTTP/2 pinning trap.
- **"Round robin or least connections?"** Round robin for identical servers and uniform requests; least connections or power of two choices when costs or servers vary; mention slow start for new servers and the fast-failing-server trap.
- **"How does the load balancer know a server is down?"** Active checks (interval, timeout, thresholds), passive outlier detection, shallow versus deep checks, liveness versus readiness, fail-open behaviour.
- **"How do you deploy without dropping requests?"** Readiness off, drain, shut down; longer drains or reconnect messages for WebSockets.
- **"How would you handle sessions?"** Prefer stateless servers with a shared store or signed tokens; if stickiness is unavoidable, use cookie or consistent-hash affinity and accept state loss on failure.
- **"How do users reach the right region, and what happens when a region fails?"** GeoDNS/latency routing versus anycast, TTL-driven failover time, and that data must already be in the target region.

Follow-ups interviewers push on: "Isn't the load balancer a single point of failure?", "What happens to WebSocket connections when you scale down?", "How would you send 1% of traffic to a new version?" (weights), and "How do you balance a cache tier?" (consistent hashing).

Common mistakes that cost candidates: drawing one balancer box with no redundancy, saying "round robin" without considering uneven load, deep health checks on shared databases, and assuming DNS changes take effect immediately.

## Practice

### Easy: pick the layer and the algorithm

For each, choose L4 or L7 and an algorithm, with one sentence of reasoning: (a) a public REST API on 20 identical containers; (b) a PostgreSQL read-replica pool used by internal services; (c) a pool of 8 cache servers holding different keys; (d) a WebSocket chat service where connections last hours.

> [!HINT] Hint
> Ask: is the traffic HTTP? Is the unit of work a request, a connection or a key? Does each backend hold state for specific keys?

> [!HINT] Solution
> (a) **L7, least outstanding requests** (or round robin): HTTP routing, per-request balancing and retries are all useful, and request costs vary. (b) **L4, least connections**: database protocols are not HTTP, and database connections are long-lived, so balancing by open connections matches the work. (c) **Consistent hashing on the key** (usually in the client library): each key must go to the server that holds it, and pool changes should move as few keys as possible. (d) **L7 (for the WebSocket upgrade and routing) with least connections**: each connection is long-lived work, so balancing by open connection count spreads load; drain with a reconnect message on scale-down.

### Medium: design health checks for a checkout service

A checkout service runs 12 instances across 3 zones behind an L7 balancer at 2,400 requests/s total. It depends on a shared database and a payment provider. The team wants a dead instance removed within 5 seconds and does not want a database blip to remove the whole pool. Specify active-check settings, the content of the readiness and liveness checks, a passive-check rule, and estimate how many requests reach a dead instance before removal.

> [!HINT] Hint
> Detection time ≈ interval × unhealthy threshold. Each instance receives 2,400 ÷ 12 requests per second. Keep shared dependencies out of readiness.

> [!HINT] Solution
> **Active checks:** interval 2 s, timeout 1 s, unhealthy threshold 2 (detection about 4 s), healthy threshold 3 so a flapping instance must stay healthy for about 6 s before returning; add slow start of about 30 s. **Readiness:** the process has finished starting, its own thread pool has free capacity, and its own connection pool to the database is initialised — but it does *not* fail when the database is slow; that is handled by query timeouts and a circuit breaker returning a clear "try again" error. **Liveness:** only "the process can answer a trivial request" (event loop or thread pool not deadlocked); never dependencies. **Passive:** eject an instance after 5 consecutive 5xx responses or connection failures for 30 s, with an ejection limit (say, at most 30% of instances) so a shared problem cannot empty the pool. **Estimate:** each instance gets 200 requests/s; with passive detection, about 5 requests fail before ejection (and an L7 retry of idempotent requests can hide even those); with active checks only, about 4 s × 200 = 800 requests would reach the dead instance. Checkout POSTs must carry an idempotency key before the balancer may retry them ([[d6-idempotency]]).

### Hard: global routing and capacity for a two-region service

A service runs in two regions, US-East and EU-West, each sized for 60% of global peak (global peak 50,000 requests/s). It uses GeoDNS with a 60 s TTL. EU users are 40% of traffic. (a) If EU-West fails, what load lands on US-East, at what utilisation, and how long until most EU users are moved? (b) What latency do EU users then see, given a transatlantic round trip of about 80 ms and that a page needs 3 sequential round trips? (c) Propose changes to make region failure a non-event for both capacity and failover time, and state their cost.

> [!HINT] Hint
> Capacity per region is 60% of global peak; after failover one region gets 100%. Failover time ≈ detection + TTL (+ a tail). Each round trip to a far region adds the full transatlantic delay.

> [!HINT] Solution
> (a) US-East receives 100% of traffic = 50,000 requests/s against capacity for 30,000, so it would run at about **167% of capacity** — overloaded, with queues growing until it sheds load. Most EU users move after detection (say 30 s) plus up to the 60 s TTL ≈ **1.5 minutes**, with a tail of long-caching clients. (b) EU users add about 3 × 80 = **240 ms** per page from distance alone, on top of the latency of an overloaded region. (c) Changes: size each region for **100% of global peak at a safe utilisation** (roughly 1.7× today's per-region capacity, the cost of surviving a region loss), or accept degraded service by shedding low-priority traffic during failover ([[d7-load-shedding]]); switch global routing to **anycast or a global load balancer** so failover takes seconds without waiting for DNS caches (higher cost or provider lock-in); and make sure EU data is replicated to US-East so EU users can actually be served there ([[d7-multi-region]]). Also reduce the page's sequential round trips (aggregate calls, reuse connections) so the cross-ocean penalty is paid once, not three times.

## Quick revision {#quick-revision}

- A load balancer forwards each request or connection to a healthy backend chosen by an algorithm; jobs: distribute, hide failures, stable address, TLS offload, safe deploys (drain, canary, blue-green).
- Remove the balancer as a SPOF: active-passive pair with a floating IP (VRRP), several active balancers behind DNS/ECMP, or a managed multi-zone balancer. Size it for requests, bandwidth, TLS handshakes and open connections.
- L4 sees IPs/ports and balances connections; fast, any protocol, cannot route by path or retry requests. L7 terminates TCP/TLS, reads HTTP, balances per request, routes by host/path/header, retries, adds headers; costs more CPU.
- HTTP/2 and gRPC behind L4: one long-lived connection pins to one backend → use L7, client-side balancing or connection recycling.
- Algorithms: round robin (identical servers), weighted (known differences, canaries), least connections/outstanding requests (uneven costs, long connections), power of two choices (many balancers, partial views), hash/consistent hash (per-key state). Use slow start for new servers; watch fast-failing servers under least connections.
- Health checks: active (interval, timeout, unhealthy/healthy thresholds; detection ≈ interval × threshold) and passive outlier detection (fast, needs traffic). Readiness = local; never put shared dependencies in readiness or liveness. Liveness failure restarts; readiness failure removes from rotation. Many balancers fail open when all targets look unhealthy.
- Draining: stop new requests, let in-flight finish, then stop; long drains or reconnect messages for WebSockets.
- Sticky sessions: balancer cookie, app cookie or IP hash. IP hash is lumpy (NAT) and leaky. `hash mod N` moves most users on resize; consistent hashing moves ~1/N. Prefer stateless servers with a shared store or signed tokens.
- Forward proxy acts for clients (egress control, fixed outbound IP, filtering); reverse proxy acts for servers (balancing, TLS, caching, protection). Relatives: API gateway, sidecar mesh, client-side balancing.
- GeoDNS/latency DNS: simple, any protocol, failover ≈ detection + TTL + cache tail. Anycast: same IP from many sites via BGP; failover in seconds to about a minute without client caches; "nearest" is by network path.

## Key takeaways {#key-takeaways}

- A load balancer gives a pool one address, spreads work and hides failures — and must itself be redundant.
- Layer 4 balances connections cheaply; layer 7 understands requests and can route, retry and balance per request. Long-lived multiplexed connections need layer 7 or client-side balancing.
- Algorithms matter when servers or requests are uneven, which is almost always: prefer least outstanding requests or power of two choices for HTTP, and hashing only where per-key state requires it.
- Health checks decide how many requests fail when a server dies; keep readiness local, combine active and passive checks, and drain before planned removal.
- Sticky sessions make load, failure and scaling harder; stateless servers with shared session storage let every balancing feature work.
- Global routing by DNS is cheap but waits on caches; anycast and global load balancers fail over faster — and either is useful only if the data is already in the target region.
