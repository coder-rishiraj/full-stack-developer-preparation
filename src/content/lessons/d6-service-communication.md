---
summary: Once a system is split into services, every feature becomes a conversation over the network between programs that move, scale, fail and change independently. This lesson teaches how services call each other and what that costs, how they find each other (service discovery, client-side and server-side), how they know who is alive (heartbeats, leases, health checks and fencing), what a service mesh adds, and how consumer-driven contract tests stop one team's change from breaking another's.
difficulty: intermediate
minutes: 105
objectives:
  - Explain how latency, availability and tail latency compound across service calls, and choose synchronous or asynchronous communication for a given interaction
  - Design service registration and discovery, and compare client-side and server-side discovery on latency, freshness, complexity and failure behaviour
  - Use heartbeats, leases and fencing tokens to detect failures and protect exclusive ownership, and configure liveness, readiness and graceful shutdown correctly
  - Decide when a service mesh earns its cost, and describe its data plane, control plane and overheads
  - Set up consumer-driven contract testing and explain what it catches that unit and end-to-end tests miss
---

## Introduction

A single application calls its own functions. Nothing has to find them, they never move, and if a function call fails the whole process has usually failed with it. Split that application into services, and each of those function calls becomes a message over a network to another program. That program may be running on any of forty machines, which change every time it scales or deploys. It may be alive, dead, half-alive (accepting connections but never answering), or alive but running a different version of the code than it was yesterday. Its owners are a different team with their own release schedule.

**Service communication** is the set of techniques that make those calls reliable enough to build a product on. This lesson takes them in the order you meet them. First, what it costs to depend on other services at all: latency adds up, failures multiply and the slowest call decides your response time. Then **service discovery**: how a caller finds a healthy instance of the service it needs when instances come and go. Then **heartbeats, leases and health checks**: how the system decides that an instance is dead, and how it stops a "dead" instance that is actually only slow from doing damage when it wakes up. Then the **service mesh**, which moves much of this machinery out of application code into proxies. Finally **consumer-driven contract testing**, which addresses the human side of the problem: making sure that one team's deploy does not silently break the services that depend on it.

## Before you start

- **API styles** — REST, gRPC and asynchronous messaging, which this lesson assumes. See [[d6-api-foundations]], [[d6-grpc]] and [[d6-sync-vs-async-api]].
- **Load balancing and health checks** — how traffic is spread over instances. See [[d4-load-balancing]] and [[d4-health-check-routing]].
- **Partial failure** — the reason a remote call can fail in ways a local one cannot. See [[d4-partial-failure]].
- **Timeouts, retries and circuit breakers** — the resilience patterns every service call needs; taught in depth in [[d7-timeouts-deadlines]], [[d7-retry-strategies]] and [[d7-circuit-breakers]].
- **Consensus and fencing** — the registry behind discovery is often a consensus system; fencing is introduced in [[d4-split-brain-fencing]]. Helpful, not required.
- **Microservices** — why systems are split into services at all is covered in [[d7-microservices]].

## The intuition: a hospital's switchboard

A large hospital has hundreds of staff who need to reach each other, and almost none of them sit at a fixed desk. The cardiologist on call tonight is a different person from last night, and could be in any of five wards.

Nobody memorises phone numbers. Instead there is a **switchboard** with a board of who is on duty and where. When a nurse needs cardiology, the nurse either looks up the board and pages the cardiologist directly, or calls the switchboard and asks to be put through. That is service discovery, in its two flavours: **client-side** (look it up and call directly) and **server-side** (call a fixed number that routes you).

Doctors coming on shift sign in on the board, and sign out when they leave. But some forget to sign out, and some collapse in a corridor. So the board has a rule: each doctor must check in every hour, and anyone who has not checked in for two hours is assumed unavailable and removed. That is a **heartbeat** with a **lease**. And for the one role that must never be held by two people at once, the duty surgeon, the switchboard hands out a numbered badge with each shift; an operating theatre refuses a surgeon whose badge number is lower than the last one it saw. That is a **fencing token**.

The analogy is good for everything except speed. A hospital tolerates a two-hour removal delay; a service registry must detect a dead instance in seconds, and there are thousands of check-ins per second. Most of the engineering in this lesson is about doing the hospital's simple rules fast and at scale, without the "removed" doctor who was only asleep causing harm when they wake up.

## Service communication

Services talk in two broad styles.

**Synchronous request-response**: the caller sends a request and waits for the answer before it continues. HTTP with JSON (REST) and gRPC are the common protocols. It is the natural style when the caller needs the answer to proceed: the checkout service cannot show a total until the pricing service returns one.

**Asynchronous messaging**: the caller puts a message on a queue or publishes an event to a log and carries on, without waiting for anyone to process it. The receiver handles it later, possibly seconds later, possibly after a restart. It is the natural style for work that does not need to finish before the user gets an answer: sending the receipt email, updating the search index, recalculating recommendations. Queues and streams are taught in [[d5-queues]] and [[d5-streams]].

```mermaid title="One user request, synchronous and asynchronous edges"
flowchart LR
  U["User: place order"] --> GW["API gateway"]
  GW --> O["Order service"]
  O -->|"sync: price?"| P["Pricing"]
  O -->|"sync: reserve stock"| I["Inventory"]
  O -->|"sync: charge"| PAY["Payments"]
  O -->|"async: OrderPlaced event"| BUS["Event log"]
  BUS --> E["Email"]
  BUS --> S["Search index"]
  BUS --> R["Recommendations"]
```

What to notice: the three synchronous calls are on the user's critical path, so their latency and failures are the user's latency and failures. The three asynchronous consumers are off it. If the email service is down for an hour, orders still succeed and emails go out late. Moving work off the critical path into events is the single most effective way to make a service-based system both faster and more available. The cost is **eventual consistency**: for a while, the search index does not know about the order.

### The arithmetic of depending on other services

Three numbers explain why service-based systems feel slower and less reliable than the monolith they replaced, and what to do about it.

**Latency adds along a chain.** If the order service calls pricing, then inventory, then payments, one after another, the user waits for all three plus network round trips. Calls that do not depend on each other should be made **in parallel**, so the wait is the slowest of them, not the sum.

**Availability multiplies along a chain.** If a request succeeds only when every one of five services succeeds, and each is available 99.9% of the time, the request is available 0.999⁵ ≈ 99.5% of the time, five times the failure rate of any single service.

**Tail latency amplifies across a fan-out.** When one request calls many services in parallel, it waits for the slowest. If each call is slow 1% of the time, a request that makes N such calls hits at least one slow call with probability 1 − 0.99ᴺ. With 100 calls, that is most requests. This effect was described in Google's well-known "The Tail at Scale" paper (Dean and Barroso, 2013).

The simulation measures all of it, with a backend that takes 8–15 ms normally and 150–400 ms on 1% of calls.

```js title="fanout-and-chains.js"
// Why calling many services hurts: latency is the slowest call, failures multiply.
// Each backend call: usually 8-15 ms, but 1% of calls hit a slow path of 150-400 ms.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(2024);
const callLatency = () => (rand() < 0.01 ? 150 + rand() * 250 : 8 + rand() * 7);
const percentile = (xs, p) => { const s = [...xs].sort((a, b) => a - b); return s[Math.ceil(p * s.length) - 1]; };

console.log('parallel fan-out: user request waits for the slowest of N calls (20,000 requests)');
for (const n of [1, 5, 20, 100]) {
  const totals = [];
  for (let r = 0; r < 20000; r++) {
    let slowest = 0;
    for (let i = 0; i < n; i++) slowest = Math.max(slowest, callLatency());
    totals.push(slowest);
  }
  const slowShare = totals.filter((t) => t >= 150).length / totals.length;
  console.log(`  N=${String(n).padStart(3)}  p50 ${percentile(totals, 0.5).toFixed(0).padStart(3)} ms` +
    `  p99 ${percentile(totals, 0.99).toFixed(0).padStart(3)} ms` +
    `  requests hitting a slow call ${(100 * slowShare).toFixed(1).padStart(5)}%` +
    `  (formula 1 - 0.99^N = ${(100 * (1 - 0.99 ** n)).toFixed(1)}%)`);
}

console.log('sequential chain: every hop must succeed');
for (const hops of [1, 3, 5, 10]) {
  const a = 0.999 ** hops;
  const downMinPerMonth = (1 - a) * 30 * 24 * 60;
  console.log(`  ${String(hops).padStart(2)} services at 99.9% each -> ${(100 * a).toFixed(2)}%` +
    `  (about ${downMinPerMonth.toFixed(0)} minutes of failed requests per month)`);
}
```

```output
parallel fan-out: user request waits for the slowest of N calls (20,000 requests)
  N=  1  p50  12 ms  p99  15 ms  requests hitting a slow call   0.9%  (formula 1 - 0.99^N = 1.0%)
  N=  5  p50  14 ms  p99 353 ms  requests hitting a slow call   4.7%  (formula 1 - 0.99^N = 4.9%)
  N= 20  p50  15 ms  p99 386 ms  requests hitting a slow call  18.2%  (formula 1 - 0.99^N = 18.2%)
  N=100  p50 232 ms  p99 398 ms  requests hitting a slow call  64.1%  (formula 1 - 0.99^N = 63.4%)
sequential chain: every hop must succeed
   1 services at 99.9% each -> 99.90%  (about 43 minutes of failed requests per month)
   3 services at 99.9% each -> 99.70%  (about 129 minutes of failed requests per month)
   5 services at 99.9% each -> 99.50%  (about 216 minutes of failed requests per month)
  10 services at 99.9% each -> 99.00%  (about 430 minutes of failed requests per month)
```

The parallel fan-out lines show the tail taking over. With one call, the 99th percentile is 15 ms because the slow path hits only 1% of requests, right at the edge. With five calls, almost 5% of requests hit a slow call, so the 99th percentile jumps to 353 ms. With 100 calls, the *median* request is slow. Nothing about any single backend changed; only the number of calls did. The sequential lines show the same compounding for failures: ten services at "three nines" give a request that fails about seven hours a month.

The practical consequences shape how good service code is written:

- **Every remote call needs a timeout**, shorter than the caller's own deadline, and the remaining deadline should be passed along (gRPC propagates deadlines natively) so that downstream services stop working on requests whose callers have already given up.
- **Retries must be limited** (a retry budget of, say, 10% extra traffic) and jittered, or a slow dependency receives a multiple of its normal load at its weakest moment. **Hedged requests**, which send a second copy of a slow request to another instance after a short delay and use whichever answers first, attack the tail directly at the cost of a few percent more load.
- **Circuit breakers and fallbacks** stop a dead dependency from consuming every thread and turning one failure into many ([[c12-circuit-breakers]]).
- **Keep the synchronous call graph shallow**: fewer hops on the critical path, more work moved to asynchronous events, and data a service needs often copied locally (a cached or replicated view) rather than fetched on every request.

### Choosing synchronous or asynchronous

| Question | Synchronous (REST, gRPC) | Asynchronous (queue, event log) |
|---|---|---|
| Caller needs the result to continue? | Yes: the natural fit | No: answer the user, process later |
| Latency seen by the user | Sum or maximum of calls on the path | Only the time to enqueue |
| Coupling in time | Both must be up at the same moment | Receiver can be down; messages wait |
| Failure handling | Timeouts, retries, circuit breakers in the caller | Redelivery, dead-letter queues, idempotent consumers |
| Consistency | Immediate result, easy to reason about | Eventual; must design for delay and duplicates |
| Debugging | One trace, one request | Flows across time; needs correlation IDs and good tooling |
| Choose this when... | Reads that drive the response; validations; anything the user waits for | Side effects, notifications, fan-out to many consumers, long work, load levelling |

Inside synchronous calls, the protocol is a smaller choice. gRPC over HTTP/2 is common between internal services: compact binary messages, generated clients, streaming and deadlines built in. REST with JSON is common at public edges and between teams that value easy debugging. That comparison is taught in [[d6-rest-vs-grpc-vs-graphql]].

```quiz
Q: A product page calls 30 backend services in parallel and must render within 200 ms at the 99th percentile. Each service is fast at the median, but 0.5% of its calls take over 300 ms. About what fraction of page loads will include at least one call slower than 300 ms?
- [ ] 0.5%
- [ ] 1.5%
- [x] About 14%
- [ ] 30%
> The page is slow if any of the 30 calls is slow. The probability that none is slow is 0.995³⁰ ≈ 0.86, so about 14% of page loads hit at least one slow call, far above the 1% budget for the 99th percentile. The fix is structural: fewer calls on the critical path, hedged requests, per-call timeouts with partial rendering, or caching. Adding the per-call rates (30 × 0.5% = 15%) gives a similar figure here only because the rate is small; it overstates the answer as N grows.
```

## Service discovery and registration {#d6-service-discovery}

**Service discovery** is how a program that wants to call a service finds the network addresses of that service's healthy instances, at the moment it needs them. It exists because, in modern infrastructure, addresses are not stable. Containers get a new IP address each time they start. An autoscaler adds ten instances at 9:00 and removes them at 18:00. A deploy replaces every instance over fifteen minutes. A crashed instance is replaced by one somewhere else. A configuration file listing `inventory = 10.0.3.17:8080` is wrong within hours.

The central component is a **service registry**: a database of which instances of which services exist right now, where they are, and whether they are healthy. Getting entries into the registry is **registration**; looking them up is **discovery**.

### Registration: who writes the entry?

There are two patterns.

**Self-registration.** Each instance, when it starts and is ready, registers itself (name, address, port, metadata such as version and zone) and then keeps its entry alive with heartbeats. When it shuts down cleanly, it deregisters. Netflix's Eureka popularised this pattern; Consul and etcd support it. It is simple and lets instances publish rich metadata, but every service needs registry client code in its language, and a bug in that code can leave stale entries.

**Third-party registration.** A separate component, the **registrar**, watches the platform and registers instances on their behalf. Kubernetes is the dominant example: when a pod's readiness probe passes, the control plane marks its address as ready in the service's **EndpointSlice** objects; when the pod fails readiness it is marked not ready, and when it is deleted it is removed. Application code knows nothing about the registry. The trade-off is that the registrar can only know what the platform knows, so health must be expressed through the platform's probes.

```mermaid title="Registration and discovery around a registry"
sequenceDiagram
  participant I as New instance
  participant R as Registry
  participant C as Caller
  I->>R: register inventory at 10.0.3.17:8080, zone a
  loop every few seconds
    I->>R: heartbeat (renew lease)
  end
  C->>R: where is inventory? (or keep a watch open)
  R-->>C: 10.0.3.17:8080, 10.0.5.2:8080, ...
  C->>I: GET /stock/ABC-1
  Note over I,R: instance stops renewing, lease expires
  R-->>C: watch update: 10.0.3.17 removed
```

What to notice: the registry's knowledge is only as fresh as the heartbeats behind it, and callers learn about changes either by asking again or through a **watch** (a long-lived subscription that pushes changes). Both delays matter, as the next sections measure.

### What a registry is built on

A registry must stay available, because if it is down no caller can find anything new, and it must be reasonably correct, because callers that send traffic to dead instances fail. Different products make different trade-offs, and this is a good place to apply the CAP reasoning from [[d4-cap]]:

| Registry | Built on | Leaning | Notable behaviour |
|---|---|---|---|
| ZooKeeper | Consensus (ZAB); ephemeral nodes tied to client sessions | Consistent; minority side refuses writes | An instance's node vanishes when its session times out; watches notify callers |
| etcd | Raft consensus; keys attached to leases with TTLs | Consistent | Kubernetes' own store; watches stream changes |
| Consul | Raft among servers, gossip among agents for membership and failure detection | Consistent catalogue, with options for stale reads | Health checks run by local agents; DNS and HTTP interfaces |
| Eureka | Peer-replicated registry nodes | Available; prefers stale data to none | "Self-preservation" stops expiring instances when too many heartbeats are lost at once, assuming a network problem rather than mass death |
| DNS | Hierarchical, heavily cached | Available, eventually consistent | Universal client support; TTL caching delays changes |

The important insight is that **discovery data is allowed to be slightly stale, but it must not disappear**. If a registry's consensus cluster loses quorum, callers should keep using the last list they had (most clients cache it) rather than concluding that no instances exist. A brief period of sending some traffic to a dead instance (which fails fast and is retried elsewhere) is far better than sending no traffic at all. Eureka's self-preservation mode encodes exactly this judgement.

### DNS as a registry

The simplest discovery mechanism is ordinary DNS: `inventory.internal` resolves to the current instance addresses, and the platform updates the records. Every language and library supports it, and nothing new has to be deployed. Its weakness is **caching**. Records have a TTL, resolvers and operating systems cache them, and some runtimes add their own cache (the JVM, for example, caches successful lookups, by default for about 30 seconds in current JDKs). A client may keep sending traffic to a removed instance for the whole TTL, and a client that resolves once at start-up and keeps the address forever never sees changes at all. DNS also returns bare addresses with little metadata (SRV records add ports and weights, but few HTTP clients use them). DNS works well when instances change slowly or sit behind a stable virtual IP, which is exactly how Kubernetes uses it: the DNS name of a Service resolves to one stable virtual IP, and the platform handles the moving instances behind it.

### Sizing the registry

The load on a registry comes from heartbeats and from change notifications, not from lookups, because callers cache.

- 5,000 service instances, each renewing every 5 seconds: 5,000 ÷ 5 = **1,000 heartbeats per second**. Consensus-based registries replicate each write, so lease renewals that are not written through consensus on every beat (etcd keeps lease keep-alives on the leader) or gossip-based health checks (Consul) matter at this scale.
- Changes: a rolling deploy of a 200-instance service replaces each instance once; at 10 instances per minute, that is 20 minutes of changes, each pushed to every watcher. If 2,000 caller instances watch that service, each change triggers 2,000 notifications. Large deploys therefore produce bursts of watch traffic, which is why registries send incremental changes rather than whole lists, and why Kubernetes splits large endpoint lists into slices.
- Lookups: callers cache and watch, so lookups are roughly one per caller start-up plus reconnects. Negligible.

```quiz
Q: During a network incident, a Eureka-style registry stops receiving heartbeats from 60% of instances at once. It stops expiring instances instead of removing them. Why is that a reasonable design?
- [ ] Because Eureka uses consensus and cannot remove instances without a quorum
- [x] Because losing most heartbeats at once more likely means the registry is cut off than that most instances died, and keeping possibly-stale entries is better than leaving callers with nothing
- [ ] Because instances that miss heartbeats are always healthy
- [ ] Because callers never use the registry during incidents
> When a large fraction of heartbeats disappears simultaneously, the most likely explanation is a network problem between the instances and the registry, not mass death. Removing them would make callers believe the services do not exist and fail every request. Keeping the entries means some calls may go to dead instances, but those fail fast and are retried elsewhere. Eureka is peer-replicated and availability-oriented, not consensus-based, and some missing instances may really be dead, which is why callers still need timeouts and retries.
```

## Client-side vs server-side discovery {#d6-client-server-discovery}

Once a registry knows where the instances are, there are two places the "pick an instance" decision can be made. In **client-side discovery**, the calling service queries the registry itself (usually through a library that caches and watches it), chooses an instance with its own load-balancing logic, and connects directly. In **server-side discovery**, the caller sends its request to one stable address, a load balancer or proxy, and *that* component consults the registry and forwards the request to an instance. The caller never sees individual instances.

```mermaid title="Client-side discovery (left) and server-side discovery (right)"
flowchart TB
  subgraph CS["Client-side"]
    C1["Caller + discovery library"] -->|"watch"| R1[("Registry")]
    C1 -->|"direct call"| A1["Instance 1"]
    C1 -->|"direct call"| A2["Instance 2"]
  end
  subgraph SS["Server-side"]
    C2["Caller"] -->|"one stable address"| LB["Load balancer or proxy"]
    LB -->|"watch"| R2[("Registry")]
    LB --> B1["Instance 1"]
    LB --> B2["Instance 2"]
  end
```

What to notice: in client-side discovery there is no extra hop, but every caller contains discovery and balancing logic. In server-side discovery the logic lives in one place, at the cost of a hop and a component that every call depends on.

| | Client-side discovery | Server-side discovery |
|---|---|---|
| Extra network hop | None | One (through the balancer or proxy) |
| Where balancing logic lives | In every caller (a library per language) | In the balancer, once |
| Balancing quality | Can be smart: least-outstanding requests, zone-aware, per-request with HTTP/2 or gRPC connections | Depends on the balancer; layer-4 balancers balance connections, not requests |
| Freshness | Each caller's cache, updated by watch | The balancer's view; callers need nothing |
| Polyglot cost | High: every language needs a maintained library | Low: callers only need DNS or one address |
| Failure surface | Library bugs in many places; registry load from many watchers | The balancer must be highly available and scaled |
| Examples | gRPC with a name resolver and client-side balancing; Netflix Eureka with a client-side balancer; Consul-aware clients | Cloud internal load balancers; Kubernetes Services (a virtual IP programmed on every node by kube-proxy); a proxy in front of a service |

Two points are often missed. First, **Kubernetes Services are server-side discovery implemented on the client's own machine**: the caller connects to a stable virtual IP, and kube-proxy rules on that node forward the connection to a pod. There is no central proxy hop, but the caller still knows nothing about instances. Second, **a service mesh is client-side discovery without the library**: a sidecar proxy next to each caller holds the instance list and balances requests, so the application gets the smart balancing of client-side discovery while calling what looks like a single address. That is why meshes became popular in polyglot companies.

A subtle trap affects gRPC and other HTTP/2 clients behind server-side, layer-4 balancing. HTTP/2 multiplexes many requests over one long-lived connection. A layer-4 balancer picks a backend per *connection*, so a client that opens one connection sends all of its requests to one instance, and new instances added by autoscaling receive nothing from existing clients. The fixes are request-level (layer-7) balancing, client-side balancing across several connections, or periodically recycling connections.

### How fresh is the caller's view?

Discovery is only as good as the delay between "an instance went away" and "callers stop sending it requests". The simulation compares DNS-based discovery with a 30-second TTL against a registry watch, for an instance that crashes and for one that shuts down gracefully (deregisters first, then keeps serving for 15 seconds while callers catch up), and adds **outlier detection**: the caller's balancer ejecting an instance after three consecutive failures.

```js title="discovery-freshness.js"
// A client sends 100 requests per second, round-robin over the instances it believes exist.
// At t = 10 s instance i3 goes away. How many requests fail before the client stops using it?
const INSTANCES = ['i1', 'i2', 'i3', 'i4'];
const LEASE_TTL = 9;          // registry removes an instance 9 s after its last heartbeat
const WATCH_DELAY = 0.5;      // registry pushes changes to watching clients within ~0.5 s
const DNS_TTL = 30;           // DNS-based clients re-resolve every 30 s (t = 0, 30, 60 ...)

function simulate({ graceful, discovery, ejectAfter }) {
  const stopServingAt = graceful ? 25 : 10;      // graceful: deregister at 10, drain 15 s, exit
  const deregisteredAt = graceful ? 10 : 10 + LEASE_TTL;
  let failures = 0, consecutive = 0, ejected = false;
  for (let k = 0; k < 6000; k++) {               // 60 s of traffic
    const t = k / 100;
    let view;
    if (discovery === 'watch') view = t >= deregisteredAt + WATCH_DELAY ? 'without' : 'with';
    else view = Math.floor(t / DNS_TTL) * DNS_TTL >= deregisteredAt ? 'without' : 'with';
    let pool = view === 'with' ? INSTANCES : INSTANCES.filter((i) => i !== 'i3');
    if (ejected) pool = pool.filter((i) => i !== 'i3');
    const target = pool[k % pool.length];
    if (target === 'i3' && t >= stopServingAt) {
      failures++; consecutive++;
      if (ejectAfter && consecutive >= ejectAfter) ejected = true;   // outlier detection
    } else if (target === 'i3') consecutive = 0;
  }
  return failures;
}

const rows = [
  ['crash,    DNS (30 s TTL)', { graceful: false, discovery: 'dns' }],
  ['crash,    registry watch', { graceful: false, discovery: 'watch' }],
  ['crash,    watch + eject after 3', { graceful: false, discovery: 'watch', ejectAfter: 3 }],
  ['graceful, DNS (30 s TTL)', { graceful: true, discovery: 'dns' }],
  ['graceful, registry watch', { graceful: true, discovery: 'watch' }],
];
for (const [name, opts] of rows) {
  console.log(`${name.trim().padEnd(34)} failed requests: ${simulate(opts)}`);
}
```

```output
crash,    DNS (30 s TTL)           failed requests: 500
crash,    registry watch           failed requests: 237
crash,    watch + eject after 3    failed requests: 3
graceful, DNS (30 s TTL)           failed requests: 125
graceful, registry watch           failed requests: 0
```

The five lines give a clear hierarchy.

- **A crash with DNS discovery is the worst case**: the registry needs 9 seconds to expire the lease, and then the client keeps its cached answer until its next 30-second refresh. A quarter of its requests fail for 20 seconds.
- **A watch removes the DNS delay** but not the detection delay: 9.5 seconds of failures, because the registry itself does not know the instance is dead until its lease runs out.
- **Outlier detection in the caller cuts failures to three**: the caller learns from its own failed requests, far faster than any heartbeat. This is why passive health checking in the caller (built into gRPC policies, Envoy and resilient HTTP clients) complements the registry rather than replacing it.
- **Graceful shutdown with a watch causes zero failures**: deregistering before stopping gives callers time to move away. With DNS, the 15-second drain was shorter than the cache could take to notice, so requests still failed at the end. **The drain period must exceed the slowest discovery path's delay.**

In practice, callers should also **retry an idempotent request on a different instance** when a connection is refused or reset, which turns most of these failures into slightly slower successes.

```quiz
Q: A team's Java services discover each other through DNS names that point directly at instance IPs, with a 60-second TTL. During every deploy, callers see a burst of connection errors lasting about a minute. Which change fixes the cause rather than the symptom?
- [ ] Increase the DNS TTL to 300 seconds to reduce lookups
- [ ] Add more instances so each receives fewer errors
- [x] Deregister each instance and keep it serving for longer than the slowest discovery delay before stopping it, and use a watch-based or proxy-based discovery path with a short refresh
- [ ] Disable retries so errors surface faster
> The errors come from callers using cached addresses of instances that have already stopped. The fix has two parts: make callers learn about changes faster (watch-based client discovery, a proxy, or a short TTL with the JVM's own DNS cache tuned), and make instances leave politely (deregister, drain for longer than the discovery delay, then exit). A longer TTL makes the problem worse, more instances only spreads it, and disabling retries removes the mechanism that hides the remaining failures.
```

## Heartbeats, leases and health {#d6-heartbeats-leases}

Every registry, load balancer and cluster manager needs to answer one question continuously: **is that instance still alive and able to serve?** In a distributed system that question cannot be answered with certainty. An instance that has not replied might have crashed, might be paused by garbage collection, might be overloaded, or might be fine with a broken network path between it and the observer. All the observer sees is silence. This section covers the three tools for living with that uncertainty: **heartbeats** to detect silence, **leases** to make the consequences of silence safe and bounded in time, and **health checks** to report more than "the process exists".

### Heartbeats and failure detection

A **heartbeat** is a small periodic message that says "I am still here". The observer declares a **failure** (more accurately, a **suspicion**) when no heartbeat has arrived for some timeout. The trade-off is between detection speed and false alarms:

- Heartbeat interval `h`, declared dead after `k` consecutive misses: **detection time ≈ k × h**, plus the time to propagate the decision.
- A false alarm needs `k` heartbeats in a row to be lost or delayed. If losses were independent with probability `p`, the chance per window is `pᵏ`. With `p` = 1% and `k` = 3, that is one in a million per window; across 5,000 instances checked every 5 seconds (1,000 windows per second), about one false alarm every 17 minutes. Real losses are correlated (a congested switch drops many in a row), so false alarms are more common than this suggests.
- Lower `h` costs more messages: 5,000 instances at a 1-second interval is 5,000 heartbeats per second to process.

Typical service-registry settings are intervals of a few seconds and timeouts of 10–30 seconds. Systems that need faster or more adaptive detection use failure detectors that learn the normal distribution of heartbeat arrival times and output a level of suspicion rather than a yes/no; the **phi accrual failure detector** (Hayashibara et al., 2004), used by Cassandra and Akka, is the well-known example. Gossip-based membership (Consul's agents, Cassandra) spreads heartbeat knowledge peer to peer so that no single observer's network problem decides an instance's fate ([[d4-gossip]]).

### Leases: time-bounded promises

A **lease** is a grant that is valid only until a stated time and must be renewed to stay valid. A registry entry with a time to live, refreshed by heartbeats, is a lease on "being listed as alive". A lock that expires unless renewed is a lease on exclusive ownership. Leases are the standard way to make failure detection safe, because they replace an impossible question ("has that instance definitely died?") with a rule both sides can follow ("if you have not renewed by time T, you no longer hold this"). The holder knows the rule too, so a correct holder that cannot renew stops acting as the owner *before* its lease expires.

But "before its lease expires" is measured by the holder's own clock and judgement, and both can be wrong. A process can check that its lease is valid, then be paused for 20 seconds by a stop-the-world garbage collection or a virtual machine migration, then continue with an action it already decided on. During the pause, the lease expired and someone else took over. When the first process wakes, it does not know time has passed. This is the classic failure of lease-based locking, and the defence is a **fencing token**: every time the lock is granted, the lock service issues a number that is higher than all previous ones, the holder sends that number with every write, and the protected resource rejects writes carrying a number lower than the highest it has seen. The simulation shows a lease registry, a lock and a fenced store, with one worker frozen in the middle.

```js title="leases-and-fencing.js"
// Leases with heartbeats, and why a lease alone is not enough: fencing tokens.
// Simulated time in seconds; no real clocks.
class LeaseRegistry {
  constructor(ttl) { this.ttl = ttl; this.leases = new Map(); this.nextToken = 1; this.holder = null; }
  // Membership: each instance renews its lease; missing renewals make it expire.
  renew(name, now) { this.leases.set(name, now + this.ttl); }
  alive(now) { return [...this.leases].filter(([, exp]) => exp > now).map(([n]) => n); }
  // A lock lease: grants exclusive ownership plus an increasing fencing token.
  acquireLock(name, now) {
    if (this.holder && this.holder.expires > now && this.holder.name !== name) return null;
    if (!this.holder || this.holder.name !== name || this.holder.expires <= now) {
      this.holder = { name, token: this.nextToken++, expires: now + this.ttl };
    } else this.holder.expires = now + this.ttl;
    return this.holder.token;
  }
}

class Storage {                       // the resource the lock protects
  constructor() { this.highestToken = 0; this.value = null; }
  write(value, token) {
    if (token < this.highestToken) return `REJECTED (token ${token} < ${this.highestToken})`;
    this.highestToken = token; this.value = value; return 'ok';
  }
}

const reg = new LeaseRegistry(10), store = new Storage();
const paused = new Set();             // workers frozen by a long GC pause or a stalled VM
const log = (t, msg) => console.log(`t=${String(t).padStart(2)}  ${msg}`);
let tokenA = null, tokenBLogged = false;

for (let t = 0; t <= 30; t += 3) {
  if (t === 6) { paused.add('A'); log(t, 'worker A freezes (stop-the-world pause)'); }
  if (t === 24) { paused.delete('A'); log(t, 'worker A wakes up, still believing it holds the lock'); }
  for (const w of ['A', 'B', 'C']) if (!paused.has(w)) reg.renew(w, t);   // heartbeats
  if (!paused.has('A')) tokenA = reg.acquireLock('A', t) ?? tokenA;
  if (t === 3) log(t, `A holds the lock with token ${tokenA}; write -> ${store.write('A@3', tokenA)}`);
  const tokenB = reg.acquireLock('B', t);
  if (tokenB !== null && !tokenBLogged) {
    tokenBLogged = true;
    log(t, `A's lease expired; B acquires the lock with token ${tokenB};` +
      ` write -> ${store.write(`B@${t}`, tokenB)}`);
  }
  if (t === 24) log(t, `A writes with its old token ${tokenA} -> ${store.write('A@24', tokenA)}`);
  if (t % 9 === 0) log(t, `alive instances: ${reg.alive(t).join(', ')}`);
}
console.log(`final value: ${store.value}`);
```

```output
t= 0  alive instances: A, B, C
t= 3  A holds the lock with token 1; write -> ok
t= 6  worker A freezes (stop-the-world pause)
t= 9  alive instances: A, B, C
t=15  A's lease expired; B acquires the lock with token 2; write -> ok
t=18  alive instances: B, C
t=24  worker A wakes up, still believing it holds the lock
t=24  A writes with its old token 1 -> REJECTED (token 1 < 2)
t=27  alive instances: A, B, C
final value: B@15
```

Trace the timeline. Worker A took the lock at t = 0 with token 1 and wrote successfully at t = 3. At t = 6 it froze and stopped renewing; its lease (renewed last at t = 3 with a 10-second TTL) expired at t = 13. At t = 15, B acquired the lock with token 2 and wrote. Meanwhile the membership view dropped A at t = 18, as expected for an instance that stopped heartbeating. At t = 24 A woke up, still believing it held the lock, and tried to write. Without fencing, that write would have overwritten B's work, and two workers would have acted as the single owner. With fencing, the store saw token 1 after token 2 and rejected it. The final value is B's.

Two lessons follow. First, **an expired lease is a fact for the system, not for the paused process**, so anything that must never be done twice by two owners needs the protected resource to check a fencing token (or an equivalent compare-and-set on a version). Second, the lease and token must come from a source that is itself consistent, such as a consensus-backed store like etcd or ZooKeeper; a lock service that can grant the same lease twice after a failover gives no safety at all ([[d4-split-brain-fencing]], [[d4-leader-election]]).

Leases are also how **leader election** usually works in practice: the leader holds a lease on a well-known key and renews it; followers wait for it to expire; the new leader's higher token fences off the old one. Job schedulers use the same mechanism so that a job runs on one worker at a time ([[d10-scheduler-leases]]).

### Health checks: alive is not the same as ready

A heartbeat proves the process can send a message. It does not prove the instance can serve requests well. **Health checks** are endpoints or probes that report richer status, and a mature platform distinguishes three questions, which Kubernetes names explicitly:

| Probe | Question | On failure | Should check |
|---|---|---|---|
| **Startup** | Has the application finished starting? | Keep waiting (other probes are held off) | Start-up completion, for slow-starting apps |
| **Readiness** | Should this instance receive traffic right now? | Remove from load balancing and discovery; do not restart | Can it serve: initialised, not overloaded, required local resources available |
| **Liveness** | Is the process stuck beyond recovery? | Restart the container | Only that the process itself is responsive (event loop running, no deadlock) |

The most damaging mistakes come from putting dependencies in the wrong probe:

- **A liveness check that calls the database.** When the database is slow, every instance's liveness check fails, the platform restarts every instance, the restarted instances reconnect all at once and make the database slower, and a database slowdown becomes a full outage. Liveness should check only the process itself.
- **A readiness check that requires a shared dependency.** If every instance reports not-ready when, say, the cache is down, the load balancer removes every instance and the service returns nothing, even for requests that did not need the cache. Report not-ready for problems that are local to the instance; handle shared dependency failures with degraded responses, timeouts and circuit breakers.
- **A deep health endpoint that is expensive.** A check that runs a real query every second on every instance, from several load balancers, is a load test you did not intend. Keep probes cheap; run deep dependency checks less often, in a separate monitoring system that alerts humans.

### Graceful shutdown

Health checks and discovery come together when an instance is stopped on purpose, during a deploy or a scale-down. A correct shutdown is a sequence, and the order is what matters:

1. The platform tells the process to stop (on Kubernetes, a `SIGTERM` after any `preStop` hook).
2. The instance **starts failing readiness and deregisters**, but keeps serving.
3. It **waits for the discovery delay**: long enough for load balancers, proxies and caller caches to remove it (often 5–15 seconds; the simulation above shows why the slowest path decides it).
4. It stops accepting new connections and **finishes in-flight requests**, up to a deadline. Long-lived connections (WebSockets, streams) are asked to reconnect elsewhere.
5. It closes its own outbound resources (connection pools, consumers, which commit offsets) and exits.

The platform enforces an upper bound (Kubernetes' `terminationGracePeriodSeconds`, 30 seconds by default) after which it kills the process, so the sum of the steps must fit inside it. Getting this sequence wrong is the most common cause of "we see a few errors on every deploy". See [[c12-graceful-shutdown]] for the application side.

```quiz
Q: A service's liveness probe calls `SELECT 1` on its PostgreSQL primary with a 1-second timeout. During a 40-second database failover, what is the most likely outcome?
- [ ] Nothing: liveness probes only matter at start-up
- [ ] Traffic is shifted away from the affected instances until the database returns
- [x] Every instance fails liveness and is restarted at once, so the service is fully down and then floods the new primary with reconnections
- [ ] Only the instance that was connected to the old primary restarts
> Liveness failure means "restart me". Because every instance depends on the same database, all of them fail the probe together and are restarted together, which turns a 40-second database event into a longer, total outage, followed by a reconnection storm. Liveness should check only that the process itself is working; dependency problems should be handled with timeouts, circuit breakers and degraded responses. Readiness, not liveness, is the probe that shifts traffic, and it too should not depend on a shared database.
```

## Service mesh and sidecars {#d6-service-mesh}

Everything so far in this lesson (discovery, balancing, timeouts, retries, outlier detection, mutual TLS between services, metrics per call) has to be implemented in every service. In a company with services in Java, Go, Python and Node.js, that means four libraries per feature, kept consistent by convention. A **service mesh** moves that machinery out of application code and into a dedicated infrastructure layer of proxies that handle every service-to-service call.

The classic design places a **sidecar** proxy next to each service instance: a separate process (on Kubernetes, a second container in the same pod) that intercepts all of the instance's inbound and outbound network traffic. The application makes a plain call to `http://inventory/stock/ABC-1`; its sidecar finds a healthy inventory instance, opens a mutually authenticated TLS connection to *that* instance's sidecar, applies timeouts and retries, records metrics and trace spans, and delivers the request. The application code contains none of it.

```mermaid title="A service mesh: data plane and control plane"
flowchart LR
  subgraph PodA["Pod: checkout"]
    A["checkout app"] --> PA["sidecar proxy"]
  end
  subgraph PodB["Pod: inventory"]
    PB["sidecar proxy"] --> B["inventory app"]
  end
  PA -->|"mTLS, retries, metrics"| PB
  CP["Control plane: config, certificates, discovery"] -.->|"push config"| PA
  CP -.->|"push config"| PB
```

What to notice: two layers with different jobs. The **data plane** is the set of proxies that carry traffic (Envoy is the most common; Linkerd uses its own lightweight proxy). The **control plane** never touches requests: it watches the platform's service registry, computes routing and policy configuration, issues short-lived certificates for each workload's identity, and pushes all of that to the proxies (Envoy's configuration protocol is called xDS). If the control plane goes down, proxies keep running with their last configuration; new instances and certificate renewals wait until it returns.

### What a mesh gives you

- **Service identity and mutual TLS (mTLS) everywhere.** Each workload gets a certificate naming its identity, rotated automatically, so every call is encrypted and both ends are authenticated, with authorization policies such as "only checkout may call payments". This is the main reason regulated companies adopt meshes; it is a practical step towards zero-trust networking ([[d7-zero-trust]]).
- **Uniform resilience.** Timeouts, retries with budgets, circuit breaking and outlier detection, configured per route, the same in every language.
- **Smart load balancing** at the request level, including zone-aware routing, which also fixes the HTTP/2 long-lived-connection imbalance described earlier.
- **Traffic management.** Send 1% of traffic to a new version (canary), mirror traffic to a test deployment, route by header, inject faults for testing.
- **Observability.** Request rates, error rates and latency for every pair of services, and trace propagation, without code changes (applications must still forward trace headers for traces to connect).

### What it costs

The costs are real and should be estimated, not waved away.

- **Latency.** Every call now passes through two proxies (the caller's and the callee's). Each typically adds well under a millisecond at the median on a warm connection, more at the tail and with complex policies; check current benchmarks for the mesh and version you use. For a request whose critical path crosses five services, with roughly 0.5 ms per proxy, that is 5 hops × 2 proxies × 0.5 ms = **about 5 ms**. Negligible for a 300 ms page; significant for a 10 ms trading path.
- **Resources.** Assume each sidecar uses 50 MB of memory and a small fraction of a CPU core at moderate load (it varies with configuration size and traffic). With 3,000 pods, that is 3,000 × 50 MB = **150 GB** of memory and a noticeable slice of the cluster's CPU, spent on proxies.
- **Operational complexity.** A mesh is a distributed system of its own, with upgrades, configuration that can break every service at once, certificate authorities, and new failure modes (a sidecar that is not ready when the app starts, a misconfigured retry policy that multiplies load). It needs a team that understands it.

To reduce the per-pod cost, newer designs move the proxy out of each pod. Istio's **ambient mode** uses a shared per-node proxy for mTLS and layer-4 features, and optional per-namespace layer-7 proxies only where needed. eBPF-based approaches (such as Cilium's) do some of the work in the Linux kernel. **Proxyless** meshes have gRPC libraries speak the control plane's xDS protocol directly, getting mesh features without any proxy, at the cost of putting logic back into libraries.

### When a mesh earns its place

| Situation | Mesh? |
|---|---|
| A handful of services in one or two languages | No: a good shared client library plus platform load balancing is simpler |
| Dozens to hundreds of services in several languages, with inconsistent timeouts and retries | Often yes, especially for uniform resilience and telemetry |
| A requirement for encryption and authenticated identity on every internal call (compliance, zero trust) | Strong yes: automatic mTLS is the hardest feature to do well by hand |
| Latency-critical paths of a few milliseconds | Be careful; measure, consider proxyless or ambient designs |
| No platform team to run it | No: an unmaintained mesh is a liability on every request path |

```quiz
Q: A company with 40 Java services already uses a shared Spring library for timeouts, retries and metrics. Security now requires that every internal call be encrypted and authenticated with a per-service identity, with certificates rotated daily. Which approach most directly meets the new requirement?
- [ ] Add retries with jitter to the shared library
- [x] Adopt a service mesh (or a mesh-like identity layer) that issues short-lived workload certificates and enforces mTLS between all services
- [ ] Put an API gateway in front of every service
- [ ] Switch all services from REST to gRPC
> The requirement is about identity and encryption on east-west traffic. A mesh's control plane issues and rotates a certificate per workload and its proxies enforce mTLS and authorization on every call, without touching 40 codebases. A gateway handles north-south traffic, retries are unrelated, and gRPC can run over TLS but does not by itself provide identities or rotation. Building certificate issuance and rotation into a library is possible but is exactly the hard part the mesh exists to solve.
```

## Consumer-driven contract testing {#d6-contract-testing}

Services are deployed independently; that is the point of having them. But the inventory team's deploy can break the checkout service if inventory changes a response field that checkout reads. Unit tests in each repository cannot catch this, because each side tests against its own assumptions. Full end-to-end tests with every service deployed together can catch it, but they are slow, flaky, expensive to maintain and run late, and they reintroduce the coordination that independent deploys were meant to remove.

**Consumer-driven contract testing** checks compatibility between two services directly, without deploying them together. The **consumer** (the caller, here checkout) writes down, as an executable **contract**, exactly which requests it makes and which parts of the responses it relies on. The **provider** (inventory) runs that contract against its real code in its own build. If the provider can satisfy every consumer's contract, it can deploy without breaking them. The contracts are "consumer-driven" because they describe what consumers actually use, not everything the provider offers, which is what lets the provider change everything else freely.

### How the workflow runs

```mermaid title="Consumer-driven contract testing workflow"
sequenceDiagram
  participant CT as Consumer tests (checkout)
  participant BR as Contract broker
  participant PV as Provider build (inventory)
  participant DP as Deploy pipeline
  CT->>CT: run against a mock provider, record interactions
  CT->>BR: publish contract version for checkout
  PV->>BR: fetch contracts from all consumers
  PV->>PV: replay each request against real inventory code
  PV->>BR: publish verification results
  DP->>BR: can this inventory version deploy to production?
  BR-->>DP: yes, it satisfies the consumers deployed there
```

1. **The consumer's tests run against a mock provider.** The test says "given inventory has SKU ABC-1 with 7 units, when I `GET /stock/ABC-1`, I expect status 200 and a body with `sku` matching a pattern and `available` as a number". The mock serves that response, the consumer code is tested against it, and the interaction is recorded into a contract file. Pact is the most widely used tool for this.
2. **The contract is published to a broker**, a shared service that stores contracts and verification results by version.
3. **The provider's build verifies every consumer's contract.** It starts the real inventory code, sets up each **provider state** ("SKU ABC-1 exists with 7 units", typically by seeding test data), replays the recorded request, and checks the real response against the contract's rules.
4. **Deploys are gated on compatibility.** Before releasing either side, the pipeline asks the broker whether this version is compatible with the versions of its counterparts that are already in the target environment.

The simulation is a miniature verifier: one contract, four provider versions.

```js title="contract-verification.js"
// A consumer-driven contract in miniature. The checkout service (consumer) records what it
// needs from the inventory service (provider); each provider build is verified against it.
const like = (example) => ({ match: 'type', example });          // any value of this type
const regex = (pattern, example) => ({ match: 'regex', pattern, example });

const contract = {
  consumer: 'checkout', provider: 'inventory',
  interaction: 'get stock for one SKU',
  providerState: 'SKU ABC-1 exists with 7 units',              // provider sets this up first
  request: { method: 'GET', path: '/stock/ABC-1' },
  response: { status: 200, body: { sku: regex('^[A-Z]+-\\d+$', 'ABC-1'), available: like(7),
                                   warehouse: like('DUB') } },
};

function verify(expected, actual, path = 'body') {
  const errors = [];
  for (const [field, rule] of Object.entries(expected)) {
    const where = `${path}.${field}`;
    if (!(field in actual)) { errors.push(`${where} is missing`); continue; }
    const value = actual[field];
    if (rule.match === 'type' && typeof value !== typeof rule.example)
      errors.push(`${where} should be ${typeof rule.example}, got ${typeof value}`);
    if (rule.match === 'regex' && !new RegExp(rule.pattern).test(String(value)))
      errors.push(`${where} does not match ${rule.pattern}`);
  }
  return errors;                       // fields the consumer did not mention are ignored
}

// Four versions of the provider, each answering the contract's request in its provider state.
const builds = {
  'v1 current': { status: 200, body: { sku: 'ABC-1', available: 7, warehouse: 'DUB' } },
  'v2 adds a field': { status: 200, body: { sku: 'ABC-1', available: 7, warehouse: 'DUB', reserved: 2 } },
  'v3 renames a field': { status: 200, body: { sku: 'ABC-1', availableUnits: 7, warehouse: 'DUB' } },
  'v4 changes a type': { status: 200, body: { sku: 'ABC-1', available: '7', warehouse: 'DUB' } },
};

console.log(`contract: ${contract.consumer} -> ${contract.provider}, "${contract.interaction}"`);
for (const [name, res] of Object.entries(builds)) {
  const errors = res.status === contract.response.status ? verify(contract.response.body, res.body)
    : [`status ${res.status}, expected ${contract.response.status}`];
  console.log(`${name.padEnd(20)} ${errors.length ? 'FAIL  ' + errors.join('; ') : 'PASS  compatible with this consumer'}`);
}
```

```output
contract: checkout -> inventory, "get stock for one SKU"
v1 current           PASS  compatible with this consumer
v2 adds a field      PASS  compatible with this consumer
v3 renames a field   FAIL  body.available is missing
v4 changes a type    FAIL  body.available should be number, got string
```

The results show the property that makes contract testing useful: **it allows the changes that are safe and blocks only those that break a real consumer.** Adding `reserved` passes, because checkout never mentioned it (this is why consumers must ignore unknown fields, the tolerant-reader rule from [[d6-backward-compatibility]]). Renaming `available` fails because checkout reads it. Changing it from a number to a string fails because checkout's contract says number. Note also what the contract does *not* pin: the exact value 7 and the exact warehouse. Matching by type and pattern instead of exact values keeps contracts from breaking on harmless data changes, which is the most common reason teams abandon contract tests.

### What contract tests do and do not cover

They catch **interface drift**: removed or renamed fields, type changes, changed status codes, changed paths, missing required headers, for the interactions consumers actually use. They run in seconds in each team's own build.

They do *not* test behaviour across services end to end (is the stock number correct after a reservation?), performance, or what happens with consumers that have not published contracts. A provider that has unknown consumers (a public API) cannot rely on consumer contracts alone; it uses schema-based compatibility checks instead: an OpenAPI diff in the build that flags removed fields or narrowed types, or protobuf's breaking-change detectors ([[d6-schema-contracts]]). Many teams combine them: schema checks for every change, consumer contracts for the behaviour that matters, and a small number of end-to-end smoke tests for critical journeys.

The same idea applies to asynchronous communication: consumers of an event publish contracts describing the event fields they read, and the producer verifies that the events it emits satisfy them. Schema registries with compatibility rules play a similar role for event streams ([[c11-schema-evolution]]).

```quiz
Q: The inventory team wants to remove a field `legacyCode` from a response. Three internal consumers have published contracts; none mention `legacyCode`. One external partner also calls the endpoint. What does contract testing tell the team?
- [ ] Removing the field is safe for everyone, because all contracts pass
- [x] It is safe for the three internal consumers, but contract tests say nothing about the partner, who has no contract; that needs versioning or a schema-level deprecation process
- [ ] It is unsafe, because removing any field always breaks consumers
- [ ] Contract tests cannot check removed fields
> Consumer-driven contracts describe only the consumers that wrote them. All three internal contracts pass, so those consumers do not read `legacyCode`. The external partner is invisible to the broker, so the provider must treat the field as public API: deprecate it, announce it, and remove it in a new version or after a migration period. Removing unused fields is exactly what contracts make safe for known consumers, and verifying a contract does detect when a field it relies on is missing.
```

## Failure walkthrough: the registry loses quorum during a deploy

A company runs 600 services on Kubernetes, with a three-node consensus-based registry (similar to Consul servers) that some older services use for client-side discovery alongside Kubernetes' own endpoints. At 11:00, a misconfigured firewall change isolates two of the three registry servers from the third and from most clients.

1. **11:00:00** — The registry cluster loses its quorum: no side has two of three servers able to agree. It stops accepting writes (registrations, deregistrations, lease renewals) because it cannot commit them safely. Reads may still be served from a server's local, possibly stale, copy if clients allow stale reads.
2. **11:00 to 11:02** — Client libraries' watches disconnect. Well-built clients **keep their last-known instance lists** and continue routing; badly built ones clear their caches and fail every call ("no instances available"). This is the moment that separates good discovery clients from bad ones.
3. **Lease expiry is suspended, not triggered.** Because the registry cannot commit anything, it also cannot expire leases. Instances that crash during the outage stay listed. Callers' outlier detection and retries on other instances handle them; this is exactly the defence-in-depth role of passive health checking.
4. **11:05** — A scheduled deploy of the search service starts. New instances try to register and fail. Old instances shut down and cannot deregister. Clients with cached lists send traffic to instances that no longer exist (fast connection failures, retried elsewhere) and never discover the new instances. Capacity shrinks as the rollout proceeds. The deploy pipeline should have a gate that checks registry health before starting; this one did not.
5. **11:12** — Search error rates alert. The on-call engineer pauses the rollout, then finds and reverts the firewall change. Quorum returns, registrations succeed, watches reconnect and push fresh lists. By 11:15 traffic is normal.
6. **Afterwards** — Fixes: discovery clients must never discard a cached list because the registry is unreachable; deploys check registry health first; services on Kubernetes migrate to platform-native endpoints (one fewer system to fail); and the registry's servers are spread so that a single firewall change cannot isolate a majority.

The broader lesson is that **the discovery system is a dependency of every call, so it must fail static**: when it breaks, everything should keep working with the last known good data, and only changes should be delayed.

## In real systems

**Kubernetes** provides built-in discovery: each Service has a stable DNS name and virtual IP, EndpointSlices list ready pods, readiness probes control membership, and kube-proxy (or an eBPF replacement) forwards connections. Most new systems on Kubernetes need nothing else for basic discovery.

**Consul, etcd and ZooKeeper** remain common outside Kubernetes and for cross-platform discovery and configuration. ZooKeeper's ephemeral nodes and etcd's leases are also the standard building blocks for leader election and distributed locks.

**Netflix's open-source stack** (Eureka for registration, client-side load balancing in the caller, Hystrix for circuit breaking) popularised client-side discovery in the 2010s; Hystrix is no longer developed, and Spring Cloud now offers Spring Cloud LoadBalancer and Resilience4j integrations instead.

**gRPC** supports client-side balancing with pluggable name resolvers and can receive configuration from a mesh control plane over xDS without a sidecar.

**Service meshes**: Istio (with Envoy, in sidecar or ambient mode), Linkerd, and Cilium's mesh are the widely used options; cloud providers offer managed variants.

**Contract testing**: Pact (with a broker) is the dominant consumer-driven tool across languages; Spring Cloud Contract is popular in Java shops and works from contracts written on the provider side.

## Trade-offs and alternatives

**Discovery mechanism:**

| Choice | Latency | Freshness and consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Plain DNS to instance IPs | No extra hop | Stale for the TTL plus runtime caches | Lowest | Lowest | Keeps working on stale data; slow to remove dead instances | Instances change rarely |
| Stable virtual IP (Kubernetes Service, internal LB) | Small, often none extra on Kubernetes | Platform-managed, seconds | Low | Low for users, hidden in platform | Depends on platform; generally robust | Default on a platform that provides it |
| Client-side with registry watch | No extra hop | Seconds; push updates | Library per language, registry ops | Moderate to high | Must cache last-known list | Smart request-level balancing, polyglot teams with a mesh, gRPC |
| Server-side proxy or load balancer | One hop | The proxy's view | Proxy fleet | Low for callers | Proxy must be highly available | Many languages, simple clients |

**Cross-cutting communication features:**

| Choice | Latency | Consistency of behaviour | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Shared client libraries | None extra | Drifts across languages and versions | Engineering time per language | Moderate | Bugs fixed only by redeploying every service | Few languages, few services |
| Sidecar service mesh | Two proxy hops per call | Uniform | Memory and CPU per pod, platform team | High | Control plane outage freezes config; sidecar issues affect pods | Many services and languages, mTLS everywhere |
| Ambient or node-level mesh | Less than sidecars for layer 4 | Uniform | Lower per pod | High | Node proxy failure affects all pods on a node | Large clusters wanting mesh security at lower cost |

**Verifying compatibility:**

| Choice | Speed | What it catches | Cost | Complexity | Failure mode | Choose this when... |
|---|---|---|---|---|---|---|
| End-to-end tests | Slow | Real cross-service behaviour | High environments and maintenance | High | Flaky; late feedback | A few critical journeys |
| Consumer-driven contracts | Fast, per build | Interface drift for known consumers | Broker and discipline | Moderate | Blind to unknown consumers | Internal service-to-service APIs |
| Schema diff checks | Fast | Structural breaking changes for everyone | Low | Low | Blind to semantic changes | Public APIs, event schemas |

## Common mistakes

**Calling services sequentially when the calls are independent.** Latency adds up for no reason. Issue independent calls in parallel and set a timeout on each.

**No deadline propagation.** Downstream services keep working on requests the user abandoned seconds ago. Pass the remaining time budget along every call.

**Treating the registry as always available.** Clients that clear their caches when the registry is unreachable turn a registry outage into a total outage. Cache the last-known list and fail static.

**Resolving DNS once at start-up.** Long-running clients that never re-resolve keep sending traffic to instances that disappeared weeks ago. Respect TTLs and tune runtime DNS caches.

**Stopping instances before deregistering them.** Every deploy produces errors. Fail readiness, deregister, wait longer than the slowest discovery path, drain, then exit.

**Relying on a lease without fencing.** A paused process wakes up believing it still holds a lock. Protect resources with fencing tokens or version checks.

**Dependencies in liveness probes.** A shared dependency's slowdown restarts the whole fleet. Liveness checks the process only.

**Adopting a mesh for a handful of services.** The latency, memory and operational cost outweigh the benefit. Start with libraries and platform features; adopt a mesh when the problems it solves are real.

**Contract tests that pin exact values.** They break on harmless data changes and get disabled. Match by type and pattern, and have consumers ignore unknown fields.

## Interview perspective

These topics appear whenever a design has more than one service. Interviewers rarely ask "explain service discovery" in isolation; they ask "how does the order service find inventory?", "what happens if inventory is slow?", or "how do you deploy without errors?".

> [!INTERVIEW] What a strong answer sounds like
> "On Kubernetes I'd use the platform's discovery: each service has a stable DNS name, readiness probes control which pods receive traffic, and gRPC clients balance per request so new pods get load. Calls carry a deadline and a timeout shorter than the caller's; retries are capped by a budget and only for idempotent calls. The order flow makes the pricing and inventory calls in parallel and publishes OrderPlaced for email and search asynchronously. Deploys fail readiness first, wait about ten seconds, drain, then exit. The scheduler that must run on one node uses an etcd lease with a fencing token checked by the job table. Teams publish Pact contracts so that inventory can't ship a breaking change to checkout."

Questions to be ready for, and what a strong answer covers:

- **"How do services find each other?"** Registry, self or third-party registration, client-side versus server-side discovery, DNS and its caching, what Kubernetes does, failing static.
- **"How do you detect that an instance is dead?"** Heartbeats with interval and timeout arithmetic, leases, false positives, outlier detection from real traffic, readiness versus liveness.
- **"What's a fencing token and why do you need one?"** A paused lease holder; an increasing token checked by the resource.
- **"Should we use a service mesh?"** What it provides (mTLS identity, uniform resilience, telemetry, traffic control), what it costs (two hops, memory per pod, operations), and when it is worth it.
- **"How do teams deploy independently without breaking each other?"** Backward-compatible changes, versioning, consumer-driven contracts with a deploy gate, schema diff checks for public APIs.
- **"Sync or async here?"** Does the caller need the answer now? Then sync with timeouts; otherwise publish an event.

Follow-ups interviewers push on: "What's the probability a request touching 20 services hits a slow one?", "What happens to your service if the registry is down?", "How long does it take to stop routing to a crashed instance, and how would you shorten it?", "How do you avoid retry storms between services?".

Mistakes that cost candidates: drawing arrows between services with no timeouts or failure plan, assuming the registry is always up, confusing liveness and readiness, proposing a lease-based lock without fencing, and adding a service mesh to a three-service design.

## Practice

### Easy: sync or async, and which probe

For an online bookshop, decide (a) synchronous or asynchronous for: checking a voucher code at checkout; sending the order confirmation email; updating "customers also bought" recommendations; checking stock before showing "add to basket". Then (b) say which probe (startup, readiness, liveness, or none) should fail in each case: the service's connection pool to the shared database is exhausted for 20 seconds; the service has deadlocked and serves nothing; the service is still loading a 2 GB machine-learning model at start-up; the recommendations dependency is down.

> [!HINT] Hint
> For (a), ask whether the user is waiting for the answer. For (b), ask whether restarting would help, and whether the problem is local to this instance.

> [!HINT] Solution
> (a) Voucher check: synchronous, because the total depends on it. Email: asynchronous, from an OrderPlaced event. Recommendations: asynchronous, a background update from events. Stock check: synchronous, but it may read a cached or replicated stock view with a short timeout and fall back to "usually ships in 2 days".
>
> (b) Exhausted pool to a shared database: usually none, or readiness only if it is local to this instance (for example a pool leak here alone); if the database is the shared cause, every instance would go unready, so handle it with timeouts and errors instead. Deadlock: liveness, because only a restart helps. Loading the model: startup (so liveness does not kill it while loading), and readiness until loaded. Recommendations down: none; degrade the page by hiding the widget.

### Medium: detection time and deploy safety

A service has 120 instances. The registry uses a 4-second heartbeat interval and expires an instance after 3 missed heartbeats. Callers use a watch that delivers changes within 1 second, and outlier detection ejects an instance after 5 consecutive errors. Each caller sends 2,000 requests per second spread evenly over instances, and there are 50 callers. Estimate (a) the worst-case time until callers stop sending to a crashed instance via the registry; (b) how many requests fail in that window without outlier detection; (c) roughly how many fail with outlier detection; (d) the minimum drain time for graceful shutdown; and (e) the heartbeat load on the registry.

> [!HINT] Hint
> Requests per second to one instance = callers × rate per caller ÷ instances. Outlier detection is per caller.

> [!HINT] Solution
> (a) Up to 3 × 4 = 12 s to expire (up to 16 s if the crash happens right after a heartbeat and the check runs on interval boundaries), plus 1 s to propagate: about **13–17 seconds**.
>
> (b) Traffic to one instance: 50 × 2,000 ÷ 120 ≈ 833 requests per second. Over about 13 s, that is roughly **11,000 failed requests** (most retried elsewhere if the calls are idempotent and retries are enabled).
>
> (c) Each of the 50 callers ejects after 5 consecutive failures, so about 50 × 5 = **250 failed requests** in total, within a fraction of a second at each caller's rate (each caller sends ~17 requests per second to that instance, so ejection takes about 0.3 s).
>
> (d) After deregistering, callers learn within about 1 s via the watch; add margin for slow watchers and in-flight requests: a drain of **5–10 seconds** before stopping, then finish in-flight requests. If some callers use DNS with a 30 s TTL, the drain must exceed 30 s instead.
>
> (e) 120 ÷ 4 = **30 heartbeats per second** for this service. Trivial; across 5,000 instances it would be 1,250 per second.

### Hard: one active scheduler across three zones

Design a job scheduler that runs on three instances across three zones, where exactly one instance must dispatch jobs at a time; dispatching the same job twice charges a customer twice. Requirements: fail over within 30 seconds if the active instance dies; survive a zone failure; tolerate stop-the-world pauses of up to 20 seconds without double dispatch. Describe leader election, lease timings, how dispatch is fenced, how other services discover the active instance, how it is health-checked, and what happens when the active instance's zone is cut off from the others but not from the database.

> [!HINT] Hint
> A lease alone cannot stop a paused leader from acting after it wakes. Put the safety check where the side effect happens.

> [!HINT] Solution
> **Election**: a three-member etcd (or equivalent consensus) cluster spread across the three zones. Each scheduler instance tries to create a key `scheduler/leader` attached to a lease with a **10-second TTL**, renewed every **3 seconds**. Whoever holds it is the leader; others watch the key and campaign when it disappears. Detection plus takeover is about 10–13 seconds, inside the 30-second requirement.
>
> **Fencing**: the leader uses the key's revision number from etcd (which increases on every new grant) as its fencing token. Each dispatch is a database transaction that updates the job row only if `token >= jobs.last_token` (and sets `last_token = token`), and inserts a dispatch record with a unique `(job_id, run_time)` constraint. A paused old leader that wakes after 20 seconds still holds a lower token, so its updates match no rows and its inserts collide. The unique constraint alone already prevents double dispatch of the same run; the token additionally stops a stale leader from making any other changes.
>
> **Self-restraint**: the leader also stops dispatching if it has not renewed successfully for, say, 7 seconds (before the 10-second TTL), which reduces the window in which two instances both believe they lead. This is an optimisation, not the safety mechanism; the fencing check in the database is the safety mechanism, because a pause can hit between the check and the action.
>
> **Discovery**: other services rarely need the leader; if they do (to trigger a job manually), they read the leader key, which contains the leader's address, or call any instance, which forwards to the leader.
>
> **Health**: liveness checks only the process; readiness is "true" for all three instances (followers can answer status queries); a metric "is leader" and an alert if there is no leader for more than 30 seconds.
>
> **Zone cut off from etcd peers but not from the database**: the active instance's zone holds one of three etcd members, now in the minority. The leader cannot renew its lease (renewals need the majority side), so within 10 seconds the lease expires on the majority side and an instance in another zone becomes leader with a higher token. The old leader stops itself at 7 seconds without renewal; if it fails to (a pause), its database writes are rejected by the token check. Exactly one instance dispatches throughout.

## Quick revision {#quick-revision}

- Two styles: synchronous request-response (REST, gRPC) for answers the caller needs now; asynchronous messaging for side effects and fan-out. Moving work off the critical path improves latency and availability at the cost of eventual consistency.
- Chains: latency adds, availability multiplies (0.999⁵ ≈ 99.5%). Fan-out: P(at least one slow) = 1 − (1 − p)ᴺ; with 100 calls at 1% slow, most requests are slow. Use parallel calls, timeouts, deadline propagation, retry budgets, hedging, circuit breakers, shallow graphs.
- Service registry: current instances, addresses, health, metadata. Self-registration (instance registers and heartbeats) or third-party (platform registrar, e.g. Kubernetes EndpointSlices from readiness).
- Registries: ZooKeeper, etcd, Consul (consistent), Eureka (available, self-preservation), DNS (cached by TTL and runtimes). Clients must cache and fail static.
- Client-side discovery: caller watches registry, picks instance, no extra hop, smart per-request balancing, library per language. Server-side: stable address, proxy or LB picks, one hop, simple clients. Kubernetes Services: virtual IP via kube-proxy. Mesh: client-side without the library.
- HTTP/2 and gRPC behind layer-4 balancing pin all requests to one backend per connection; balance per request.
- Freshness: detection time (lease TTL) + propagation (watch or DNS TTL). Outlier detection in callers reacts in a few requests. Graceful shutdown: fail readiness, deregister, wait longer than slowest discovery path, drain, exit within the grace period (Kubernetes default 30 s).
- Heartbeats: detection ≈ k × h; false alarms ≈ pᵏ per window if independent (worse when correlated); phi accrual for adaptive suspicion; gossip spreads membership.
- Lease: grant valid until a time, renewed to keep. Paused holders outlive their leases, so protect resources with fencing tokens (monotonic numbers checked by the resource). Leases and tokens must come from a consensus-backed store.
- Probes: startup (finished starting?), readiness (send traffic?), liveness (restart?). No shared dependencies in liveness or readiness; keep probes cheap.
- Service mesh: sidecar proxies (data plane) configured by a control plane (xDS, certificates); gives mTLS identity, uniform retries and timeouts, request-level balancing, traffic shifting, telemetry; costs two hops per call, memory per pod, operational complexity. Ambient, eBPF and proxyless variants reduce cost.
- Consumer-driven contracts: consumer records needed interactions against a mock, publishes to a broker; provider verifies with provider states; deploy gate checks compatibility. Match by type and pattern; consumers ignore unknown fields. Blind to unknown consumers; complement with schema diffs and a few end-to-end tests.

## Key takeaways {#key-takeaways}

- Every service you call synchronously adds its latency and its failures to yours, and fan-out makes rare slowness common, so keep critical paths short and parallel and move side effects to events.
- Discovery is a registry plus a way to read it; its data may be slightly stale but must never vanish, so clients cache and fail static.
- Client-side discovery buys smart balancing with no extra hop at the cost of a library per language; server-side discovery buys simplicity at the cost of a hop; a mesh gives the first without the library.
- Heartbeats detect silence, leases make it safe to act on, and fencing tokens protect against holders that wake up after their lease is gone.
- Liveness, readiness and graceful shutdown are separate mechanisms, and confusing them turns small incidents into outages.
- A service mesh is worth its latency, memory and operational cost when many services in many languages need uniform security and resilience.
- Consumer-driven contracts let teams deploy independently by checking exactly what each consumer relies on, and nothing more.
