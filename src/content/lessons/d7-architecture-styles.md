---
summary: An architecture style is the shape a system takes - one deployable or many, calls or events, servers or functions - and the shape decides how fast teams can change it, how it fails and what it costs. This lesson teaches the monolith and modular monolith, microservices, event-driven and serverless architectures, how to draw service boundaries (and why they end up mirroring teams), and how to migrate from a monolith safely with the strangler pattern, with runnable models of each trade-off.
difficulty: intermediate
minutes: 120
objectives:
  - Explain what a monolith, a modular monolith, microservices, an event-driven system and a serverless system are, and what problem each one solves
  - Compare monolith and microservices on latency, availability, consistency, cost, team independence and operational load, and pick one for a given team and workload
  - Design an event flow with an outbox and idempotent consumers, and choose between choreography and orchestration
  - Draw service boundaries around business capabilities and data ownership, and use Conway's law to predict where a design will drift
  - Plan a strangler migration from a monolith, including routing, data migration, rollback and the order in which to extract pieces
---

## Introduction

Every system starts as a decision about **shape** before it is a decision about technology. Is the whole application one program that you build, test and deploy as a unit, or is it twenty programs that talk over the network? When an order is placed, does the order code call the email code directly, or does it announce "an order was placed" and let whoever cares react? Do you run servers that sit waiting for traffic, or do you hand small functions to a cloud provider that runs them only when a request arrives?

Those choices are **architecture styles**. A style is a recurring answer to three questions: how the code is split into deployable units, how those units communicate, and who owns which data. The answer shapes almost everything that comes later: how long a change takes to reach production, how many teams can work without stepping on each other, what happens when one piece fails, how much the system costs at low and at high traffic, and how hard it is to keep data consistent.

There is no best style. A ten-person startup that splits its product into thirty microservices on day one will spend its time on network failures, deployment pipelines and cross-service bugs instead of on its product. A 2,000-engineer company with one giant codebase will spend its time waiting for builds, coordinating releases and untangling code that every team touches. Interviewers know this, which is why "should this be microservices?" is a trap question: the strong answer starts with team size, change rate, scale and consistency needs, and only then picks a shape.

This lesson teaches the five styles you will meet and the two skills that make them work: drawing **service boundaries** that keep most work inside one unit, and **migrating** from one style to another without stopping the business.

## Before you start

- [[d4-system-design-foundations]] — what components, interfaces and data flow mean in a design.
- [[d6-service-communication]] — synchronous calls (REST, gRPC) versus asynchronous messaging, and service discovery; this lesson assumes you know what a remote call involves.
- [[d5-queues]] and [[d5-streams]] — queues, publish/subscribe and event logs; event-driven architecture is built from them.
- [[d4-availability-math]] — how the availability of a chain of dependencies multiplies.
- [[d4-idempotency]] and [[d4-outbox-cdc]] — needed to make events safe; the event-driven section reuses both.
- Helpful but optional: [[d4-saga]] for transactions that span services, and [[d1-coupling-cohesion]] for the vocabulary of good boundaries.

## The intuition: one kitchen or a food court

Picture a restaurant with **one kitchen**. Every cook works in the same room, shares the same fridge and hands plates across a counter in a second. Coordinating is easy: shout across the room. But as the restaurant grows to fifty cooks, the kitchen gets crowded. Two cooks need the same stove. One cook reorganises the fridge and breaks everyone else's workflow. To change the menu, the whole kitchen has to stop and agree.

Now picture a **food court**. Each stall has its own small kitchen, its own fridge, its own staff, and it can change its menu whenever it likes. A slow pizza stall does not slow the noodle stall. But a customer who wants pizza, noodles and a drink now walks to three counters, waits in three queues and pays three times. If the drinks stall closes, the meal deal breaks. And nobody can see the whole order in one place.

The one kitchen is a **monolith**; the food court is **microservices**. A well-run single kitchen with clear stations (grill, pastry, salad), each with its own shelf that others may not raid, is a **modular monolith**. A kitchen where the head chef rings a bell ("table 7 ordered") and each station reacts on its own is **event-driven**. A kitchen that hires cooks by the minute only when orders arrive is **serverless**.

The analogy stops working in one important place: in software the "walk between stalls" is a network call, and networks fail in ways corridors do not. Messages get lost, duplicated, delayed and reordered, and the caller often cannot tell whether the other side did the work. Most of the cost of distributed styles comes from that difference.

## What an architecture style decides

Before looking at each style, it helps to name the dimensions they differ on, because every comparison later in the lesson uses them.

| Dimension | The question | Why it matters |
|---|---|---|
| **Deployment unit** | What do you build, test and release together? | Sets how independently teams can ship and how big a bad release can be |
| **Communication** | In-process call, synchronous remote call, or asynchronous message? | Sets latency, failure modes and temporal coupling (must both sides be up at once?) |
| **Data ownership** | One shared database, or one database per unit? | Sets whether you get ACID transactions or must manage consistency across units |
| **Scaling unit** | What do you add more copies of when load grows? | Sets cost efficiency when parts of the system have very different load |
| **Failure domain** | What else breaks when one piece breaks? | Sets blast radius |
| **Operational load** | How many things must be monitored, deployed, secured and paged on? | Sets the size of the platform team you need |

**Coupling** is the thread that runs through all of them. Two parts are coupled when a change or failure in one forces a change or failure in the other. Styles move coupling around rather than removing it: a monolith has tight *deployment* coupling (one release for everything) but loose *runtime* coupling (function calls do not time out); microservices invert that.

## Monolith & modular monolith {#d7-monolith-modular-monolith}

A **monolith** is a system built and deployed as a single unit: one codebase (or one build), one running program type, usually one database. Many copies of that program can run behind a load balancer, so a monolith is not the same as "one server". What makes it a monolith is that every feature ships together: to change the checkout page you redeploy the whole application, including search, billing and the admin panel.

Most successful products start this way, and for good reason. Calls between features are ordinary function calls that take nanoseconds and cannot be half-delivered. A database transaction can update the order, the stock count and the payment record together, and either all three changes happen or none does. One stack trace shows the whole request. A new engineer runs one program on a laptop and has the whole product. Refactoring a boundary is an IDE operation, not a cross-team migration.

### How monoliths go wrong

The problems arrive with growth, and they are mostly about people and change, not about raw scale. A well-written monolith with a good database can serve a very large amount of traffic; plenty of large sites run that way.

- **Entanglement.** With no enforced boundaries, any code can call any other code and read any table. After a few years, the billing code reads the user table directly, the search code calls a private helper in checkout, and nobody can change one part without reading all of it. This state is often called a **big ball of mud**.
- **Release coordination.** Forty teams merge into one release train. One team's broken migration blocks everyone's release. Releases get less frequent, so each one carries more change and more risk.
- **Slow feedback.** The build and test suite grow until a change takes an hour to verify.
- **One scaling profile.** If image processing needs lots of CPU and the rest of the app needs little, you still scale the whole program, carrying the image code's memory footprint in every copy.
- **Shared fate.** A memory leak in the reporting feature crashes the process that also serves checkout.

Notice that only the last two are technical limits of running everything in one process. The first three are about code organisation, and that is what a modular monolith fixes.

### The modular monolith

A **modular monolith** is still one deployable unit, but its code is divided into **modules** with enforced boundaries. Each module owns a business capability (catalogue, ordering, payments), exposes a small public interface, hides everything else, and owns its own tables. Other modules call it only through that interface and never read its tables directly.

```mermaid title="A modular monolith: one deployable, enforced internal boundaries"
flowchart LR
  LB["Load balancer"] --> App
  subgraph App["One deployable application"]
    C["catalog module<br/>public API only"]
    O["ordering module"]
    P["payments module"]
    O -->|"in-process call"| C
    O -->|"in-process call"| P
  end
  C --> DC[("catalog tables")]
  O --> DO[("ordering tables")]
  P --> DP[("payments tables")]
```

What to notice: every arrow between modules is an in-process call through a public interface, and each module has its own tables. The tables can live in one physical database (so a transaction can still span modules when you truly need one), but ownership is clear.

How the boundaries are enforced matters more than how they are drawn. Conventions in a wiki decay; checks in the build do not. Common mechanisms:

- **Language visibility.** In Java, the Java Platform Module System (JPMS) or simply package-private classes with one public facade per module; architecture tests (ArchUnit is a widely used library) fail the build when ordering code imports a payments internal class.
- **Build modules.** Separate Gradle or Maven modules where `ordering` depends on `payments-api` but not `payments-impl`.
- **Schema ownership.** Separate database schemas per module, with database roles that only let each module's code touch its own schema.
- **Dependency rules in CI.** Tools that check import graphs (Shopify built one for its Ruby monolith called Packwerk) and reject cycles.

A modular monolith gives you most of the *organisational* benefits people seek from microservices (clear ownership, local reasoning, the ability for a team to change its module's internals freely) while keeping the *runtime* simplicity of one process. It is also the best starting point for a later split: a module with a clean interface and its own tables can be extracted into a service by replacing in-process calls with remote ones. A tangled monolith cannot.

### What a modular monolith does not give you

It does not give independent deployment: every module still ships in the same release. It does not isolate failures: a module that leaks memory still takes down the process. It does not let you scale one module separately, use a different language for one module, or give one module a different database technology. If one of those is the actual problem, you need separate deployables for at least the module that has it.

> [!TIP] Default for new systems
> Unless you already know you will have many independent teams or parts with very different scaling or reliability needs, start with a modular monolith. It is cheaper to split a well-modularised monolith later than to merge a premature set of microservices.

## Microservices {#d7-microservices}

**Microservices** is a style in which the system is built from many small services, each one a separately deployable program that owns one business capability and its data, and that talks to the others only over the network through published APIs or messages. "Small" is about scope, not lines of code: a service should be owned by one team, be understandable by that team, and change mostly for one kind of business reason.

Four properties define the style. Without them you have something else.

1. **Independent deployment.** A team can release its service at any time without coordinating with other teams. This is the main reason to pay the costs of the style.
2. **Owned data.** Each service keeps its data private, usually in its own database. Other services get the data through the owner's API or events, never by querying its tables. Shared tables are the fastest way to lose independent deployment, because a schema change becomes a multi-team change.
3. **Business capability boundaries.** Services are cut along what the business does (pricing, inventory, shipping), not along technical layers (a "database service", a "validation service").
4. **Decentralised technology choice.** Each team can pick the language, framework and storage that suit its service, within whatever guardrails the organisation sets.

```mermaid title="Microservices: separate deployables, separate data, network between them"
flowchart LR
  Client --> GW["API gateway"]
  GW --> Cat["catalog service"]
  GW --> Ord["ordering service"]
  Ord -->|"HTTP or gRPC"| Inv["inventory service"]
  Ord -->|"HTTP or gRPC"| Pay["payments service"]
  Ord -->|"OrderPlaced event"| Bus[["message broker"]]
  Bus --> Notif["notification service"]
  Cat --> CDB[("catalog DB")]
  Ord --> ODB[("orders DB")]
  Inv --> IDB[("inventory DB")]
  Pay --> PDB[("payments DB")]
```

What to notice: every service has its own database, and there are two kinds of arrows. Synchronous calls (ordering asks inventory "do you have stock?") need the callee up right now; the event to the broker does not.

### What you need around the services

A set of microservices does not run on its own. Each item below exists because the network replaced function calls:

- **An API gateway** ([[d6-api-edge]]) gives external clients one entry point and does authentication, rate limiting and routing, so clients do not need to know the internal service map.
- **Service discovery** ([[d6-service-discovery]]) lets a service find the current addresses of another's instances as they scale and move.
- **Timeouts, retries and circuit breakers** ([[d7-failure-containment]]) stop a slow dependency from tying up every caller's threads.
- **Distributed tracing, centralised logs and metrics** let you follow one request across ten services. Without them, debugging becomes guesswork.
- **Contract tests** ([[d6-contract-testing]]) and versioned APIs ([[d6-backward-compatibility]]) let teams release independently without breaking each other.
- **A deployment platform** (containers, an orchestrator such as Kubernetes, pipelines per service) so that thirty services do not mean thirty hand-built release processes.
- **A strategy for cross-service consistency**, usually sagas ([[d4-saga]]) and the outbox pattern ([[d4-outbox-cdc]]), because there is no transaction that spans two databases cheaply.

That list is the real price of microservices. It is a platform, and someone has to build and run it.

### Hands-on: what the network costs one request

Take a checkout that touches six capabilities: authentication, cart, pricing, inventory, payment and order creation. In a monolith they are six function calls. As services, each becomes a network hop through a gateway. The model below uses stated assumptions, not measurements: a function call costs about a microsecond, a network hop inside one data centre costs about 1 ms of round trip plus 0.5 ms of serialisation, and each service (and the gateway) is independently available 99.9% of the time.

```js title="hops.js"
// What one user request costs when the same work is split across services.
// Each step is a function call in a monolith, or a network call between services.
// Assumptions (stated, not measured): in-process call 0.001 ms,
// network hop inside a data centre 1 ms round trip plus 0.5 ms of (de)serialisation,
// and each service is up 99.9% of the time, independently.
const steps = ['auth', 'cart', 'pricing', 'inventory', 'payment', 'orders'];

function monolith() {
  const latencyMs = steps.length * 0.001;
  const availability = 0.999; // one deployable: one thing to be up
  return { latencyMs, availability };
}

function microservices(parallelGroups) {
  // parallelGroups: arrays of steps that can be called at the same time
  const hopMs = 1 + 0.5;
  const latencyMs = parallelGroups.length * hopMs; // sequential groups add up
  const availability = Math.pow(0.999, steps.length + 1); // + the gateway
  return { latencyMs, availability };
}

const fmt = (r) =>
  `latency ${r.latencyMs.toFixed(3)} ms, availability ${(r.availability * 100).toFixed(3)}%` +
  `, downtime ${((1 - r.availability) * 30 * 24 * 60).toFixed(0)} min/month`;

console.log('monolith            ', fmt(monolith()));
console.log('services, sequential', fmt(microservices(steps.map((s) => [s]))));
console.log('services, 3 parallel', fmt(microservices([
  ['auth'], ['cart', 'pricing', 'inventory'], ['payment', 'orders'],
])));
```

```output
monolith             latency 0.006 ms, availability 99.900%, downtime 43 min/month
services, sequential latency 9.000 ms, availability 99.302%, downtime 301 min/month
services, 3 parallel latency 4.500 ms, availability 99.302%, downtime 301 min/month
```

Three lessons sit in those numbers. First, the added latency (a few milliseconds) is usually acceptable for a web request, and calling independent services in parallel halves it. Second, availability is the bigger problem: when a request needs seven components that each fail independently, their availabilities multiply ([[d4-availability-math]]), so 99.9% each becomes about 99.3% together, seven times the downtime. Parallel calls do not help with that, because the request still needs every one of them. Third, the fix is not "make each service more reliable" alone; it is **reducing the number of services a request must reach synchronously**: answer from a local copy of data received by events, make non-essential calls optional with a fallback, or move work out of the request path entirely. That is why event-driven communication and good boundaries are the companions of microservices, not optional extras.

The model is pessimistic in one way (a monolith also depends on its database, network and load balancer) and optimistic in another (real networks add tail latency, retries and timeouts; see [[d4-latency-percentiles]]). The ratio is what matters.

### The distributed monolith

The most common failure of a microservices migration is a **distributed monolith**: a system that has the network costs of microservices and the coupling of a monolith. Its symptoms are recognisable:

- Services share a database, or read each other's tables "just for this report".
- A feature requires coordinated releases of three services in a fixed order.
- One service's outage takes down most of the others, because every request walks a long synchronous call chain.
- Services are split by technical layer ("user-data-service", "user-logic-service"), so every feature crosses them.
- A shared library containing domain models must be upgraded everywhere at once.

The cure is not more services; it is better boundaries (covered below) and asynchronous communication where synchronous calls are not needed.

## Monolith vs microservices trade-offs {#d7-monolith-vs-microservices}

The choice between a monolith and microservices is a trade between **runtime simplicity** and **organisational independence**. A monolith is simpler to build, run, test and keep consistent. Microservices let many teams ship independently and let parts of the system scale and fail separately. Each side pays for what the other gets for free.

### The comparison

| Dimension | Monolith (modular) | Microservices |
|---|---|---|
| Latency per internal call | Nanoseconds, no serialisation | About 0.5-2 ms per hop in one data centre, plus tail latency |
| Availability | One unit to keep up; a crash affects everything | Failures can be isolated, but synchronous chains multiply unavailability |
| Consistency | Local ACID transactions across modules | Per-service transactions; cross-service changes need sagas, outbox, idempotency |
| Deployment | One release for everything; coordination grows with teams | Each team releases on its own schedule |
| Scaling | Scale the whole app; simple but can waste resources | Scale hot services alone; more efficient for uneven load |
| Team independence | Shared codebase; module boundaries help | Strong ownership; teams choose tools within guardrails |
| Testing | End-to-end tests in one process | Contract tests, test environments with many services, harder end-to-end |
| Debugging | One stack trace, one log | Distributed tracing and correlation IDs required |
| Operational cost | Few deployables, small platform | Many pipelines, dashboards, alerts; needs a platform team |
| Infrastructure cost | Lower at small scale | Higher baseline (per-service minimum replicas, gateways, brokers) |
| Refactoring boundaries | Cheap (IDE refactor) | Expensive (API versioning, data migration) |

### Choose this when

**Choose a modular monolith when** you have one to a few teams (a common rule of thumb is up to roughly 20-50 engineers, but the real signal is coordination pain, not headcount), the domain is still being discovered so boundaries will move, strong consistency across features matters (money, inventory), or you lack the platform to run many services well.

**Choose microservices when** many teams are blocked on each other's releases, parts of the system have very different scaling, reliability or security requirements (a payment service that must be isolated for compliance, a video transcoder that needs GPUs), the domain boundaries are stable and well understood, and you can invest in the platform: automated deployment, observability, service discovery and on-call per team.

**Choose a hybrid when** most of the product is fine as a modular monolith but one or two parts have a clear reason to live alone. This is the most common shape in practice: a core monolith plus a handful of services for search, media processing, notifications or payments.

### Worked estimate: does splitting pay for its baseline cost?

Suppose a product has an average of 400 requests per second and a 4x daily peak. Assume (illustratively) that one application instance handles 300 requests per second at its target utilisation and costs $70 a month, and that every deployable needs at least two instances for redundancy ([[d4-redundancy-every-tier]]).

- **Monolith.** Peak = 400 × 4 = 1,600 req/s. Instances = ⌈1,600 / 300⌉ = 6. Cost = 6 × $70 = **$420/month**.
- **Twelve microservices.** Suppose load splits unevenly: two services carry most traffic and need 3 instances each; the other ten are small and need 1 instance each for capacity but 2 for redundancy. Instances = 2 × 3 + 10 × 2 = 26. Cost = 26 × $70 = **$1,820/month**, before adding a gateway, a message broker, tracing infrastructure and the engineering time to run them.

The baseline cost of many small services is dominated by the per-service minimum, not by traffic. At 50 times the traffic the comparison flips towards services, because now each one is sized by load and the hot ones can scale on their own while cold ones stay small. The engineering cost, which is usually larger than the infrastructure cost, follows team count rather than traffic.

> [!INTERVIEW] How to answer "monolith or microservices?"
> Do not pick a side first. Ask how many teams will work on it, how often each part changes, whether parts have very different load or reliability needs, and how strict consistency must be. Then state the choice and its cost: "I'd start with a modular monolith with enforced module boundaries and separate schemas, and extract payments as its own service because of its compliance and isolation needs." Interviewers reward the reasoning and the named cost, not the buzzword.

```quiz
Q: A team of eight engineers is building a new B2B invoicing product. Requirements are still changing weekly, invoices and payments must stay strictly consistent, and traffic is about 50 requests per second. Which architecture fits best?
- [ ] Microservices from day one, one per entity (customer, invoice, line item, payment), so each can scale independently
- [x] A modular monolith with enforced module boundaries and per-module schemas, one database
- [ ] Serverless functions for every endpoint, sharing one database
- [ ] A monolith with no internal structure, since it can be rewritten later
> With one team, changing requirements and strong consistency needs, a modular monolith gives local transactions, cheap refactoring and no distributed-systems overhead, while the enforced boundaries keep a later extraction possible. Per-entity microservices would turn every invoice operation into cross-service calls and sagas for no scaling benefit at 50 req/s. Functions sharing one database still couple everything through the schema. An unstructured monolith is cheap now but becomes the tangle that makes any later split painful.
```

## Event-driven architecture {#d7-event-driven}

**Event-driven architecture** is a style in which components communicate by publishing **events** (records of something that has already happened, such as `OrderPlaced` or `PaymentFailed`) to a broker, and other components **subscribe** and react on their own schedule. The publisher does not know who listens, does not wait for them, and is not affected if one of them is slow or down.

Compare the two ways an order service can trigger a confirmation email, a loyalty-points update and an analytics record:

- **Commands (request-driven).** The order service calls the email service, then the loyalty service, then the analytics service. It must know all three, wait for all three, and decide what to do when one fails. Adding a fourth reaction means changing the order service.
- **Events.** The order service records the order and publishes `OrderPlaced`. Email, loyalty and analytics each subscribe. The order service is done as soon as the event is safely stored. Adding a fraud check means deploying a new subscriber; the order service does not change.

The second design removes **temporal coupling** (the email service does not have to be up at the moment of the order) and **knowledge coupling** (the publisher does not know its consumers). It pays for that with **eventual consistency** (the loyalty points appear a moment later, not in the same transaction) and with harder reasoning about the flow as a whole.

```mermaid title="Event-driven flow with an outbox"
flowchart LR
  API["order API"] -->|"one transaction"| ODB[("orders + outbox tables")]
  ODB --> Relay["outbox relay<br/>or CDC"]
  Relay -->|"OrderPlaced"| Broker[["event broker"]]
  Broker --> Email["email consumer"]
  Broker --> Loyalty["loyalty consumer"]
  Broker --> Analytics["analytics consumer"]
```

What to notice: the order API never talks to the broker directly. It writes the order and the event in one local transaction, and a separate relay publishes events from the outbox table. Consumers each keep their own position in the stream.

### Four ways to use events

The word "event-driven" covers several patterns that are easy to confuse:

| Pattern | What the event carries | What consumers do | Typical use |
|---|---|---|---|
| **Event notification** | Just the fact and an ID (`OrderPlaced {orderId}`) | Call back the publisher for details if needed | Triggering side effects with small events |
| **Event-carried state transfer** | The full relevant state (`OrderPlaced {orderId, items, total, customer}`) | Keep their own local copy; no callback | Letting services answer reads without synchronous calls |
| **Event sourcing** | Every state change, as the source of truth | Rebuild state by replaying events | Audit-heavy domains; see [[d5-event-sourcing]] |
| **CQRS** (Command Query Responsibility Segregation) | Changes from the write model | Build separate read models optimised for queries | Very different read and write shapes; see [[d5-cdc-materialized-views]] |

Event-carried state transfer is the one that fixes the availability problem from the microservices section: if the ordering service keeps a local copy of product prices, updated by `PriceChanged` events, it no longer needs a synchronous call to the pricing service on every checkout.

### Making events safe: outbox and idempotent consumers

Two failure modes break naive event systems, and both have standard fixes.

**The dual write.** If the order service writes to its database and then publishes to the broker as two separate steps, a crash between them leaves an order with no event (customers never get emails) or, if the order is reversed, an event for an order that was rolled back. The fix is the **transactional outbox** ([[d4-outbox-cdc]]): write the event into an `outbox` table in the *same* local transaction as the order. A relay process (or change data capture reading the database log) publishes outbox rows to the broker and marks them sent.

**Duplicates.** The relay can publish a row, crash before marking it sent, and publish it again after restart. Brokers also redeliver when a consumer crashes before acknowledging. So real event systems deliver **at least once**, and every consumer must be **idempotent**: processing the same event twice must have the same effect as processing it once ([[d4-idempotency]]). The usual technique is to record processed event IDs (in the same transaction as the consumer's own update) and skip repeats.

The simulation shows both. Two orders go through an outbox; the relay publishes the first event twice, as it would after a crash. The email consumer remembers event IDs; the loyalty consumer does not.

```js title="outbox-consumers.js"
// An order service publishes OrderPlaced through an outbox; three consumers react.
// The broker delivers at least once, so one event is delivered twice on purpose.
// The email consumer is idempotent; the loyalty consumer is not.
const db = { orders: [], outbox: [] };
const log = [];

function placeOrder(id, total) {
  // One local transaction writes the order AND the event, so neither exists without the other.
  db.orders.push({ id, total });
  db.outbox.push({ eventId: `evt-${id}`, type: 'OrderPlaced', orderId: id, total });
}

const consumers = {
  email: (() => {
    const seen = new Set();
    return (e) => {
      if (seen.has(e.eventId)) return log.push(`email     skip duplicate ${e.eventId}`);
      seen.add(e.eventId);
      log.push(`email     send receipt for ${e.orderId}`);
    };
  })(),
  loyalty: (() => {
    const points = {};
    return (e) => {
      points.alice = (points.alice ?? 0) + Math.floor(e.total / 10);
      log.push(`loyalty   alice now has ${points.alice} points`);
    };
  })(),
  analytics: (e) => log.push(`analytics count ${e.type} ${e.orderId}`),
};

function relayOutbox(duplicateFirst) {
  // The relay reads the outbox and publishes; a crash after publish but before
  // marking the row as sent makes it publish the same row again.
  for (const [i, e] of db.outbox.entries()) {
    const copies = duplicateFirst && i === 0 ? 2 : 1;
    for (let c = 0; c < copies; c++) for (const fn of Object.values(consumers)) fn(e);
  }
}

placeOrder('o-1', 120);
placeOrder('o-2', 45);
relayOutbox(true);
console.log(log.join('\n'));
```

```output
email     send receipt for o-1
loyalty   alice now has 12 points
analytics count OrderPlaced o-1
email     skip duplicate evt-o-1
loyalty   alice now has 24 points
analytics count OrderPlaced o-1
email     send receipt for o-2
loyalty   alice now has 28 points
analytics count OrderPlaced o-2
```

The customer gets one receipt per order, as intended. But loyalty credited 12 points twice for order `o-1` (alice ends with 28 instead of 16), and analytics counted `o-1` twice. Nothing crashed and no error was logged: duplicates are silent. Fix loyalty the same way as email (store `eventId` in a processed-events table inside the same transaction that adds points), and make analytics count distinct event IDs.

### Choreography and orchestration

When a business process spans several services (place order → reserve stock → charge card → ship), events can coordinate it in two ways:

- **Choreography.** No one is in charge. Each service reacts to the previous event and emits its own: ordering emits `OrderPlaced`, inventory reacts and emits `StockReserved`, payments reacts and emits `PaymentCaptured`. This keeps services decoupled, but the process exists only implicitly across several codebases. With five or more steps, answering "where is order 42 stuck?" becomes hard, and adding a step means finding every service that reacts to its neighbour.
- **Orchestration.** One component (an orchestrator, often a workflow engine; see [[d4-workflow-engines]]) owns the process. It sends commands to each service, waits for replies, and runs compensating actions on failure ([[d4-compensation]]). The flow is visible in one place and easy to change, at the cost of a central component that knows every step.

A practical rule: choreograph simple fan-out reactions (notify email, analytics and search when a product changes), orchestrate multi-step business processes with failure handling (order fulfilment, refunds, account onboarding).

### What event-driven costs

Events are not free decoupling. The publisher's schema is now an API that consumers depend on, so it needs versioning and compatibility rules ([[d6-schema-contracts]]). Ordering is guaranteed only within a partition key, so `OrderCancelled` can be processed before `OrderPlaced` if they are keyed differently ([[d5-ordering-partitions]]). Debugging needs tracing that follows a request through the broker. And the system is **eventually consistent**: a user who places an order and immediately opens "my points" may see the old number. Design the user experience for that (show "points pending") rather than pretending it is not there.

```quiz
Q: An order service saves the order to its database and then publishes `OrderPlaced` to Kafka in a second step. During a deploy, a few customers report paid orders with no confirmation email and no warehouse pick. What is the most likely cause and fix?
- [ ] Kafka lost the messages; switch to a broker with stronger durability
- [x] The process stopped between the database commit and the publish; write the event to an outbox table in the same transaction and publish from there
- [ ] The email consumer is not idempotent; add a processed-events table
- [ ] The consumers were too slow; add more partitions
> This is the dual-write problem: two separate writes with nothing tying them together, so a crash between them commits the order but never publishes the event. An outbox makes the order and event one atomic write; a relay then publishes at least once. Idempotent consumers solve duplicates, not missing events. A durable broker cannot keep a message it was never sent, and partitions affect throughput, not whether an event exists.
```

## Serverless architecture {#d7-serverless}

**Serverless** is a style in which you deploy code or use managed services without managing servers, and the platform runs, scales and bills them per use. The two halves are **Functions as a Service (FaaS)**, such as AWS Lambda, Google Cloud Run functions or Azure Functions, where you upload a function that runs in response to an event (an HTTP request, a queue message, a file upload, a schedule), and **managed backend services** (object storage, managed queues, managed databases that scale automatically) that you call instead of running your own.

There are still servers, of course. What changes is who operates them and how you pay. With a FaaS platform you do not choose instance counts or patch operating systems; the platform starts an execution environment when an event arrives, reuses it for later events while traffic continues, starts more in parallel when events arrive faster than one environment can handle them, and shuts them down when traffic stops. You pay per invocation and per unit of compute time (typically memory size × duration), and nothing when idle.

```mermaid title="A serverless image pipeline"
flowchart LR
  U["user upload"] -->|"presigned URL"| S3[("object storage")]
  S3 -->|"ObjectCreated event"| F1["resize function"]
  F1 --> S3T[("thumbnails bucket")]
  F1 -->|"message"| Q[["managed queue"]]
  Q --> F2["label function"]
  F2 --> DB[("managed key-value DB")]
```

What to notice: no component in the diagram is a server the team runs. Each function is triggered by an event from a managed service, and the queue between the two functions absorbs bursts so the second function scales at its own pace.

### Where serverless fits

Serverless shines when traffic is **spiky, unpredictable or low**, when work is naturally **event-shaped** (process this upload, handle this webhook, run this nightly job), and when a small team wants to spend no time on infrastructure. It is a poor fit for steady high-throughput services, long-running work, latency-critical paths that cannot tolerate occasional startup delays, and workloads that need persistent connections or in-memory state.

The constraints come from how the platform works:

- **Cold starts.** When no warm environment is free, the platform must start one: allocate a sandbox, load your code and run its initialisation. This adds anywhere from tens of milliseconds to several seconds to that request, depending on runtime, package size and initialisation work (Java and .NET with large frameworks are typically slowest unless you use features such as AWS Lambda SnapStart or provisioned concurrency). See [[c15-lambda-limits-cold-start]].
- **Statelessness.** An environment may be reused or discarded at any time, so state must live in external stores. In-memory caches help only by luck of reuse.
- **Execution limits.** Platforms cap run time per invocation (AWS Lambda's maximum is 15 minutes at the time of writing), memory, payload size and concurrency per account and region (a default of 1,000 concurrent executions per region on Lambda, raisable on request). Long jobs must be split into steps.
- **Connection storms.** A thousand concurrent functions can each open a database connection and exhaust a relational database's connection limit. Use a connection proxy (for example Amazon RDS Proxy) or a database built for many short connections.
- **Vendor coupling.** Triggers, permissions and deployment are platform-specific. The function code can be portable; the wiring rarely is.

### Hands-on: when do functions cost more than servers?

The cost model is the deciding factor more often than any technical limit. The model below uses illustrative prices, not a quote (check your provider's current price list): functions cost $0.20 per million invocations plus $0.0000167 per GB-second, each request runs 100 ms with 0.5 GB of memory; a server costs $70 a month, handles 300 requests per second at its target utilisation, and you run at least two. Servers are sized for peak traffic, assumed to be four times the average.

```js title="serverless-cost.js"
// Monthly cost of the same API on functions versus always-on servers.
// Illustrative prices (assumptions, not a quote): functions cost $0.20 per million
// invocations plus $0.0000167 per GB-second; each request runs 100 ms at 0.5 GB.
// A server costs $70/month, handles 300 req/s at its target utilisation, minimum 2.
const SECONDS_PER_MONTH = 30 * 24 * 3600;

function functionsCost(avgRps) {
  const requests = avgRps * SECONDS_PER_MONTH;
  const gbSeconds = requests * 0.1 * 0.5;
  return (requests / 1e6) * 0.2 + gbSeconds * 0.0000167;
}

function serversCost(peakRps) {
  // Servers are sized for the peak, not the average, and never fewer than two.
  const n = Math.max(2, Math.ceil(peakRps / 300));
  return n * 70;
}

console.log('avg rps | peak rps | functions $ | servers $');
for (const avg of [0.5, 5, 50, 200, 1000]) {
  const peak = avg * 4; // assume the daily peak is 4x the average
  console.log(
    `${String(avg).padStart(7)} | ${String(peak).padStart(8)} | ` +
    `${functionsCost(avg).toFixed(0).padStart(11)} | ${String(serversCost(peak)).padStart(9)}`,
  );
}
```

```output
avg rps | peak rps | functions $ | servers $
    0.5 |        2 |           1 |       140
      5 |       20 |          13 |       140
     50 |      200 |         134 |       140
    200 |      800 |         537 |       210
   1000 |     4000 |        2683 |       980
```

Walk through one row. At 50 requests per second on average there are 50 × 2,592,000 ≈ 129.6 million requests a month. Invocation charges are 129.6 × $0.20 ≈ $26. Compute is 129.6 million × 0.1 s × 0.5 GB = 6.48 million GB-seconds, × $0.0000167 ≈ $108. Total ≈ $134, about the same as two servers. Below that, functions are far cheaper because idle time is free; above it, servers win by a growing margin because a busy server's cost per request is much lower than a function's. The crossover moves with function duration and memory (halve the duration and functions stay competitive twice as long) and with how spiky the traffic is (a 20x peak makes servers sit idle more).

The real comparison also includes people: with functions there is no fleet to patch or scale, which can be worth more than the bill difference for a small team. In 2023 the Amazon Prime Video team publicly described moving one monitoring pipeline from a chain of serverless components to a single long-running service and reported a large cost reduction; the lesson people drew is not "serverless is bad" but "a steady, high-volume, chatty workload is the wrong shape for per-invocation billing".

> [!WARNING] Serverless does not remove capacity planning
> Your function may scale to a thousand copies in seconds, but the database behind it does not. Put a queue in front of slow dependencies, cap the function's concurrency (reserved concurrency on Lambda) to what the database can handle, and treat the platform's concurrency quota as a shared resource across all functions in the account.

## Service boundaries & Conway's law {#d7-boundaries-conways-law}

A **service boundary** is the line that decides which code, data and responsibilities belong to one unit (a module in a monolith or a service in a distributed system) and which belong to another. Boundaries matter more than the choice of style: good boundaries make a monolith pleasant and microservices workable; bad boundaries make a monolith tangled and microservices a distributed monolith.

### What a good boundary looks like

A good boundary has **high cohesion inside** (things that change together live together) and **low coupling across** (one unit can change its internals without others noticing). In practice, check four things:

1. **Most requests stay inside.** A typical use case touches one unit, or a small number with asynchronous links between them. If placing an order requires synchronous calls to six services, the boundaries are cutting through a single business operation.
2. **Most changes stay inside.** A typical feature changes one unit. If every feature changes three services, those three are one capability split in the wrong place.
3. **Each piece of data has one owner.** Exactly one unit may write a given table or entity; others read through its API or keep a copy fed by its events.
4. **The unit maps to a business capability** that a domain expert would recognise: pricing, inventory, shipping, identity. Not "the database layer" or "the validation service".

Domain-Driven Design (DDD) gives this a name: a **bounded context** is a part of the domain inside which words have one precise meaning. "Product" in the catalogue context means title, description and images; in the inventory context it means a stock-keeping unit with quantities per warehouse; in shipping it means weight and dimensions. Trying to build one shared `Product` model for all three couples them. Letting each context have its own model, linked by an ID, keeps them apart. Bounded contexts are the most reliable starting point for service boundaries.

### Two common wrong cuts

- **Entity services** ("customer service", "product service", "order service", each wrapping one table with CRUD endpoints). They look tidy but put business logic everywhere else, so every operation becomes a chain of calls across them.
- **Layer services** ("API service", "business logic service", "data access service"). Every feature crosses every layer, so every feature changes every service.

### Hands-on: score three ways to split the same system

The model below describes a small commerce system by the data its main requests touch (runtime coupling) and the data its next planned features must change (change coupling). It scores three splits: one service, one service per table, and services by capability. A remote call is counted whenever consecutive steps of a request belong to different services.

```js title="boundaries.js"
// Score three ways of splitting the same system into services.
// useCases: data each request touches, in order (runtime coupling).
// changes: data each planned feature must modify (change coupling).
const useCases = {
  placeOrder:    ['cart', 'price', 'stock', 'order', 'payment'],
  browseCatalog: ['product', 'price', 'stock'],
  refund:        ['order', 'payment'],
  updatePrice:   ['price', 'product'],
  trackShipment: ['order', 'shipment'],
};
const changes = {
  discountCodes:   ['price', 'cart'],
  newWarehouse:    ['stock', 'shipment'],
  savedCards:      ['payment'],
  productVariants: ['product', 'price', 'stock'],
};

const tables = ['cart', 'product', 'price', 'stock', 'order', 'payment', 'shipment'];
const splits = {
  'one service': { app: tables },
  'per table': Object.fromEntries(tables.map((t) => [t + '-svc', [t]])),
  'by capability': {
    catalog: ['product', 'price', 'stock'],
    checkout: ['cart', 'order', 'payment'],
    fulfilment: ['shipment'],
  },
};

function score(split) {
  const owner = {};
  for (const [svc, data] of Object.entries(split)) for (const d of data) owner[d] = svc;
  let remoteCalls = 0;
  for (const steps of Object.values(useCases))
    for (let i = 1; i < steps.length; i++) if (owner[steps[i]] !== owner[steps[i - 1]]) remoteCalls++;
  let servicesChanged = 0;
  for (const data of Object.values(changes)) servicesChanged += new Set(data.map((d) => owner[d])).size;
  return { services: Object.keys(split).length, remoteCalls, servicesChanged };
}

for (const [name, split] of Object.entries(splits)) console.log(name.padEnd(13), score(split));
```

```output
one service   { services: 1, remoteCalls: 0, servicesChanged: 4 }
per table     { services: 7, remoteCalls: 9, servicesChanged: 8 }
by capability { services: 3, remoteCalls: 3, servicesChanged: 6 }
```

Splitting per table is the worst of both worlds: nine remote calls across five requests, and the four planned features touch eight services, so most features need cross-team coordination. The capability split needs a third of the remote calls and changes fewer services per feature. One service has no remote calls and the fewest changes, which is the honest case for a monolith; its cost is not visible in this model, because it is that every one of those changes lands in the same deployable and the same release. Try moving `stock` into `fulfilment` and rerun it: the score tells you whether inventory belongs with the catalogue (read path) or with shipping (warehouse path) for *this* set of use cases. Boundary design is that kind of trade, made with data about how the system is used and changed.

### Conway's law

In 1968 Melvin Conway observed that organisations which design systems tend to produce designs whose structure copies the organisation's own communication structure. Put plainly: **the boundaries in your software will drift towards the boundaries between your teams.** If three teams build a compiler, you get a three-pass compiler.

The mechanism is ordinary. Inside a team, people talk all day, so they happily share code, data and assumptions. Between teams, communication is slower and more formal, so interfaces form there. If a service is owned by two teams, it will either grow an internal seam where they meet or become a battleground of conflicting changes. If one team owns two services, the boundary between those services will erode, because nothing forces that team to respect it.

This has three practical consequences:

1. **Design boundaries and team ownership together.** Each service (or module) should have exactly one owning team; a team can own several services, but a service should not have several teams.
2. **The inverse Conway manoeuvre.** If you want a particular architecture, shape the teams first, so the organisation's communication paths push the system towards it. Reorganising teams around capabilities (a checkout team, a catalogue team) tends to produce capability-shaped services.
3. **Use Conway's law diagnostically.** When a "clean" architecture diagram does not match how the system actually behaves, look at the org chart. Shared services with no clear owner, and APIs that change every time two particular teams meet, are signs that the boundary and the organisation disagree.

A related idea is **cognitive load**: a team can only understand and safely change so much. If a team owns more services or more domain than it can keep in its head, quality drops regardless of how the boundaries are drawn. Size the scope of each team's ownership to what it can actually run, including on-call.

```quiz
Q: A company splits its system into a `user-data` service (all user tables, CRUD endpoints), a `user-logic` service (validation and business rules) and a `user-api` service (HTTP endpoints). Every new user-related feature requires changes and coordinated releases of all three. What is the root problem?
- [ ] The services are too large and should be split further
- [x] The boundaries follow technical layers rather than a business capability, so every feature cuts across all three
- [ ] The services should share one database to make changes easier
- [ ] The services need a message broker between them
> Layered services put the parts of one capability into three deployables, so any feature touches all three; that is a distributed monolith. Merging them into one "user/identity" service owned by one team makes most changes local. Splitting further adds more crossings. Sharing a database couples them more. A broker changes how they talk but not the fact that every change spans all three.
```

## Strangler migration from monolith {#d7-strangler-migration}

The **strangler pattern** (often called the **strangler fig**, a name Martin Fowler gave it after vines that grow around a host tree until they replace it) is a way to replace a legacy system gradually. You put a routing layer in front of the old system, build new functionality piece by piece alongside it, move traffic to each new piece as it becomes ready, and remove the corresponding old code, until nothing of the old system is left. At every step the business keeps running on a working system.

The alternative, a **big-bang rewrite** (build the new system in full, then switch over on one date), fails often enough to be a cautionary tale in the industry. The old system keeps changing while the rewrite chases it, the rewrite cannot be tested against real traffic until the switch, and the switch itself is a single huge, risky event with no easy way back.

```mermaid title="Strangler migration: a facade routes each capability to old or new"
flowchart LR
  Client --> F["routing facade<br/>gateway or proxy"]
  F -->|"/catalog: 100%"| New1["catalog service"]
  F -->|"/invoices: 25% of users"| New2["billing service"]
  F -->|"everything else"| Mono["legacy monolith"]
  New2 -.->|"reads during transition"| MonoDB[("monolith DB")]
  Mono --> MonoDB
  New1 --> CatDB[("catalog DB")]
```

What to notice: the client never knows which system answers. The facade owns the routing decision per capability, and a capability can be partly migrated (25% of users) while its new service still reads some data from the old database.

### The steps

1. **Put a facade in front.** An API gateway, reverse proxy or a routing layer inside the monolith itself. At first it sends 100% of traffic to the monolith; deploying it changes nothing, which is the point.
2. **Choose a first slice.** Pick a capability with clear boundaries, real value and modest risk: something read-heavy, with few writes and few dependencies (a catalogue, a notification sender, a reporting page). Avoid starting with the most tangled core (payments, orders) unless that is where the pain is.
3. **Build the new service.** It may read from the monolith's database at first (through a read-only view or replica) so you can ship before migrating data; mark this as temporary.
4. **Verify before switching.** Run the new service in **shadow mode**: the facade sends a copy of real requests to it, discards its responses, and compares them with the monolith's. Fix differences until they disappear.
5. **Shift traffic gradually.** Route a small percentage of users (by a stable hash of user ID, so each user sees one consistent system), watch error rates and latency, and increase. Keep the old path working so rollback is a configuration change.
6. **Migrate the data and ownership.** Move the capability's data to the new service's store: dual-write or change data capture from old to new, backfill history, verify counts and checksums, then flip which side is the source of truth. After that, the monolith must call the new service (or consume its events) for that data instead of reading its old tables.
7. **Delete the old code.** The step teams skip. Until the monolith code and tables are removed, you have two systems to maintain and a risk that someone uses the old path.

An **anti-corruption layer** often sits between the new service and the monolith: a translation component that converts the monolith's models and quirks into the new service's clean model, so legacy concepts do not leak into the new design.

### Hands-on: a strangler facade with stable rollout

The facade below routes by path prefix. A migrated route has a rollout percentage; users are assigned by hashing their ID, so the same user always reaches the same backend and raising the percentage only moves users from old to new.

```js title="strangler-facade.js"
// A strangler facade: every request enters here, and a routing table decides
// whether the old monolith or the new service answers. Rollout is by a stable
// hash of the user id, so one user always sees the same backend.
function hash(s) {
  let h = 2166136261; // FNV-1a, 32-bit
  for (const ch of s) h = Math.imul(h ^ ch.charCodeAt(0), 16777619) >>> 0;
  return h;
}

const routes = {
  '/invoices': { target: 'billing-svc', percent: 25 },
  '/catalog': { target: 'catalog-svc', percent: 100 },
  // everything else still goes to the monolith
};

function route(path, userId) {
  const prefix = Object.keys(routes).find((p) => path.startsWith(p));
  if (!prefix) return 'monolith';
  const { target, percent } = routes[prefix];
  return hash(userId) % 100 < percent ? target : 'monolith';
}

const users = Array.from({ length: 1000 }, (_, i) => `user-${i}`);
const counts = {};
for (const u of users) {
  const t = route('/invoices/42', u);
  counts[t] = (counts[t] ?? 0) + 1;
}
console.log('/invoices for 1000 users:', counts);
console.log('user-7 twice:', route('/invoices/1', 'user-7'), route('/invoices/2', 'user-7'));
console.log('/catalog:', route('/catalog/shoes', 'user-7'));
console.log('/profile:', route('/profile', 'user-7'));

// Raising the percentage only moves users from monolith to the new service, never back.
const before = new Set(users.filter((u) => route('/invoices', u) === 'billing-svc'));
routes['/invoices'].percent = 50;
const after = new Set(users.filter((u) => route('/invoices', u) === 'billing-svc'));
console.log('at 50%:', after.size, 'users; all earlier users kept:',
  [...before].every((u) => after.has(u)));
```

```output
/invoices for 1000 users: { 'billing-svc': 246, monolith: 754 }
user-7 twice: monolith monolith
/catalog: catalog-svc
/profile: monolith
at 50%: 492 users; all earlier users kept: true
```

About a quarter of users reach the new billing service, matching the 25% setting (hashing gives 246 rather than exactly 250). `user-7` lands on the monolith both times, so they never flip between two versions of their invoices mid-session. Raising the rollout to 50% keeps every user who was already migrated, because a user's bucket (`hash % 100`) never changes; only the threshold moves. Rolling back is setting `percent` to 0.

### Migrating data without downtime

Code is the easy part of a strangler migration; data is the hard part. A common sequence for moving a capability's data from the monolith's tables to a new service's database:

| Phase | Writes go to | Reads come from | Check before moving on |
|---|---|---|---|
| 1. Copy | Monolith | Monolith | CDC stream from old tables to new store is running; backfill of history complete |
| 2. Shadow read | Monolith (CDC copies to new) | Monolith, with new store read and compared | Mismatch rate near zero |
| 3. Switch reads | Monolith (CDC copies to new) | New service | Error rate and latency normal; old reads still possible |
| 4. Switch writes | New service | New service | Reverse sync to old tables if anything still reads them |
| 5. Retire | New service | New service | No remaining readers of old tables; drop them |

Each phase is reversible until phase 4, and phase 4 is reversible for as long as you keep the reverse sync. See [[d5-online-migrations]] for the mechanics of backfills and dual writes.

## How it works internally: what changes when a call crosses the network

Every style beyond the monolith replaces some function calls with messages over a network, so it is worth spelling out what that replacement involves. A function call in one process passes a pointer to an object, transfers control, and returns a value or throws an exception. It either happens or it does not.

A remote call does much more: the caller serialises the arguments (JSON or Protocol Buffers), looks up an address for the callee (service discovery), opens or reuses a connection (possibly with TLS), sends bytes that may be delayed, dropped or duplicated, waits up to a **timeout**, and then has three possible outcomes instead of two: success, a clear failure, or **unknown** (the timeout fired, and the callee may or may not have done the work). The unknown case is the source of most distributed-systems complexity: it is why retries need idempotency, why transactions across services need sagas, and why every call needs a timeout and a plan for failure ([[d4-partial-failure]]).

An asynchronous message removes the waiting but not the unknowns. The producer knows only that the broker stored the message. When the consumer processes it, whether it succeeds, how many times it is delivered and in what order relative to other messages are all separate questions, answered by the broker's delivery semantics ([[d4-delivery-semantics]]) and the consumer's idempotency.

A useful habit when reviewing any architecture diagram: for every arrow, ask "what happens if this call is slow, fails, or succeeds but the reply is lost?" The style determines how many arrows there are and which kind; boundaries determine how many of them a single user request must cross.

## Failure walkthroughs

### One microservice goes down

The inventory service crashes and all its instances fail health checks.

1. The load balancer or service mesh removes the instances; calls to inventory now fail fast with connection errors (or hang until timeout, if instances are hung rather than dead).
2. The ordering service's calls to inventory fail. If it has short timeouts and a circuit breaker ([[d7-circuit-breakers]]), it stops calling after a few failures and returns quickly.
3. What users see depends on design. With a synchronous dependency and no fallback, checkout fails. With event-carried state (ordering keeps a local stock estimate fed by `StockChanged` events), checkout can accept orders against the estimate and reconcile later, at the risk of overselling a few items.
4. Services that do not depend on inventory (catalogue browsing, account pages) are unaffected. This isolation is the main availability benefit of splitting, and it only exists when dependencies are not synchronous chains.

### The monolith has a memory leak

A new reporting feature leaks memory.

1. Every instance of the monolith slowly fills its heap; garbage collection pauses grow and latency rises for all features, including checkout.
2. Instances run out of memory and restart. Because all instances run the same code, they fail in roughly the same window.
3. The fix is a rollback of the whole release, which also rolls back unrelated features shipped in it.
4. Mitigations within the monolith: run the heavy, risky workload (reporting) in a separate pool of instances of the same build, routed by path, so it cannot exhaust the checkout instances. That is a bulkhead ([[d7-bulkheads]]) without a service split.

### The event broker is unavailable

1. Producers using an outbox keep accepting writes: events accumulate in their outbox tables. Producers that publish directly must fail the request or drop events.
2. Consumers stop receiving events; derived data (search indexes, loyalty points, emails) falls behind, but core writes continue.
3. When the broker returns, relays drain the backlog. Consumers see a burst; they must be able to process it without overwhelming their own dependencies ([[d7-backpressure]]).
4. Monitor outbox size and consumer lag so the backlog is visible, and size outbox tables for the longest broker outage you plan for.

### A serverless function's database is overwhelmed

1. A marketing email sends 200,000 users to a page served by a function. The platform scales the function to hundreds of concurrent environments within seconds.
2. Each environment opens database connections; the database hits its connection limit and starts refusing connections, so every function invocation fails, including ones for unrelated pages that share the database.
3. Fixes, in order of immediacy: cap the function's concurrency to what the database can serve, put a connection proxy in front of the database, cache the page's data, and move non-interactive work behind a queue.

### A strangler step goes wrong

The billing service is at 50% rollout and starts returning wrong totals for invoices with discounts.

1. Alerts on error rate or on the shadow-comparison mismatch rate fire.
2. Roll back by setting the route's percentage to 0; all users return to the monolith instantly, because the monolith's billing path was never removed and its data is still current (writes had not yet switched).
3. If writes had already switched to the new service, rollback needs the reverse sync from phase 4 of the data migration; this is why that phase keeps it running until the new path has proven itself.

## In real systems

- **Most large companies run hybrids.** A large core (often a modular monolith) plus services extracted where there was a specific reason: independent scaling, isolation for compliance (payments), a different technology (search, machine learning), or a team that needed to ship independently. Shopify has written publicly about keeping its main Rails application as a modular monolith with enforced component boundaries.
- **Very large service estates exist** at companies such as Amazon, Netflix and Uber, where hundreds or thousands of services are owned by many small teams. They are backed by substantial internal platforms for deployment, discovery, tracing and resilience. Uber has described grouping related services into larger "domains" behind gateways to tame the complexity of its estate.
- **Event backbones.** Companies commonly run a central log-based broker such as Apache Kafka, with an outbox or change data capture (Debezium is a common open-source tool) feeding it from service databases, and many consumers building search indexes, caches, analytics and notifications.
- **Serverless for glue and spiky work.** Webhook handlers, file processing, scheduled jobs and low-traffic internal APIs are common serverless workloads; high-throughput core APIs usually run on long-lived containers.
- **Strangler migrations are the norm** for moving off legacy systems, often taking years for large ones, and many stop partway when the remaining legacy core is stable and cheap to keep.

## Trade-offs and alternatives

| Style | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Monolith | Lowest (in-process) | Strong (local ACID) | Lowest at small scale | Low at first, grows with entanglement | Shared fate: one bad release or leak hits everything | One team, early product, domain still changing |
| Modular monolith | Lowest | Strong; cross-module transactions possible | Low | Moderate (boundary enforcement) | Shared fate, but code is isolated for safe change | A few teams; you want clean ownership without distributed costs |
| Microservices | Adds a hop per remote call | Per service; sagas across | Higher baseline, efficient at scale | High (platform, observability, contracts) | Isolated if async; multiplied if synchronous chains | Many teams, stable boundaries, uneven scaling or isolation needs |
| Event-driven | Fast for the producer; consumers lag | Eventual across consumers | Broker cost; less coupling cost | Moderate-high (ordering, duplicates, schemas) | Producers survive consumer outages; lag builds | Many reactions to the same facts, audit trails, read models |
| Serverless | Usually fine; cold starts add tail latency | Depends on backing stores | Very low when idle, high at steady volume | Low ops, higher wiring and vendor coupling | Scales fast, can overwhelm dependencies | Spiky, low or event-shaped work; small teams |

These are not exclusive. A modular monolith can publish events; microservices can run on functions; an event-driven system can be a monolith that writes to a log. Treat the styles as tools for specific problems inside one system.

## Common mistakes

- **Choosing microservices for scale that does not exist.** A product at 100 requests per second does not need independent scaling. Fix: start with a modular monolith; split when a specific team or scaling pain appears, and name it.
- **Sharing a database between services.** It feels pragmatic but couples every schema change across teams. Fix: one owner per table; others use the owner's API or a copy fed by events.
- **Splitting by entity or layer.** Produces chains of calls for every operation. Fix: split by business capability and bounded context, and check that most use cases stay inside one service.
- **Long synchronous call chains.** Availability multiplies down the chain and latency adds up. Fix: call in parallel where possible, use event-carried state for reads, and make non-essential calls optional with fallbacks.
- **Publishing events with a dual write.** Crashes create missing or phantom events. Fix: transactional outbox or change data capture.
- **Non-idempotent consumers.** At-least-once delivery means duplicates will happen. Fix: dedupe on event ID in the same transaction as the side effect.
- **Treating serverless as infinitely scalable.** The function scales; the database does not. Fix: concurrency caps, connection pooling proxies, queues.
- **Big-bang rewrites.** Fix: strangler migration with a facade, shadow traffic, gradual rollout and an explicit rollback path.
- **Forgetting to delete the old path** after a migration. Fix: make removal of old code and tables part of the definition of done.
- **Ignoring team structure.** A service owned by two teams, or a design that contradicts the org chart, drifts. Fix: one owning team per service; design teams and boundaries together.

## Interview perspective

Interviewers use architecture-style questions to see whether you reason from requirements or from fashion.

**Questions you will hear:**

- "Would you build this as microservices or a monolith? Why?" A strong answer asks about team count, change frequency, scaling differences and consistency needs, then proposes a modular monolith or a small number of services, naming which parts would be separate and the reason for each.
- "How would you split this system into services?" Talk about business capabilities and data ownership, show one or two use cases flowing through the boundaries, and point out where you would use events rather than calls.
- "How do services keep data consistent?" Local transactions inside a service; sagas with compensations across services; outbox for reliable events; idempotent consumers; accept and design for eventual consistency in the UI.
- "When would you use serverless?" Spiky or event-shaped workloads, small teams, low steady traffic. Mention cold starts, execution limits, the cost crossover at steady high volume, and protecting downstream databases.
- "How would you migrate this legacy monolith?" Strangler facade, first slice selection, shadow traffic, percentage rollout, data migration phases, rollback, deletion.

**Follow-ups they push on:**

- "What happens when service X is down?" Walk through timeouts, circuit breakers, fallbacks and which features degrade.
- "Your checkout calls six services; availability dropped. What do you do?" Reduce synchronous fan-out: local copies via events, parallel calls, optional calls with fallbacks, merging services that always change together.
- "How do you stop teams breaking each other's APIs?" Versioning, backward-compatible changes, contract tests, schema registries for events.
- "Why not have every service read the shared database?" Because schema changes become cross-team releases and you lose independent deployment and ownership.

**What costs candidates points:** drawing twenty boxes before stating requirements; calling everything a microservice without mentioning data ownership; ignoring the network's failure modes; proposing events without saying how duplicates and ordering are handled; and treating "rewrite it" as a migration plan.

## Practice

### Easy: name the style

For each system, name the style that fits best and one reason: (a) a nightly job that resizes the day's uploaded images, a few thousand per night; (b) a three-person startup's first version of a booking app; (c) a bank's ledger, with 40 teams building products on top of it; (d) a feature where an order must trigger email, analytics, a search index update and a fraud check.

> [!HINT] Hint
> Ask for each: how spiky is the load, how many teams, how strict the consistency, and how many independent reactions to one fact?

**Solution.** (a) **Serverless functions** triggered by object-storage events or a schedule: spiky, event-shaped work with zero cost when idle. (b) **Modular monolith**: one small team, changing requirements, no need for independent deployment; enforced modules keep a future split possible. (c) **Services around a core ledger**: the ledger stays one strongly consistent service owned by one team; the 40 product teams build separate services that call it or consume its events, because they need to ship independently. (d) **Event-driven**: publish `OrderPlaced` via an outbox; each reaction is a separate idempotent consumer, and adding one does not change the order service.

### Medium: fix a slow, fragile checkout

A checkout endpoint makes sequential synchronous calls: user service (5 ms), cart (8 ms), pricing (12 ms), promotions (15 ms), inventory (10 ms), tax (20 ms), payment (150 ms), orders (10 ms). Each service is 99.9% available. Checkout's p50 is about 230 ms and it fails during any one service's deploy. Propose changes and estimate the new latency and availability.

> [!HINT] Hint
> Which calls are independent of each other? Which data changes rarely enough to be copied locally? Which steps must be synchronous because the user is waiting for their result?

**Solution.** Sequential latency today: 5 + 8 + 12 + 15 + 10 + 20 + 150 + 10 = 230 ms; availability with 8 dependencies ≈ 0.999^8 ≈ 99.2%. Changes:

1. Keep **pricing and promotions** as local read models in the checkout service, fed by `PriceChanged` and `PromotionChanged` events (event-carried state transfer). They change rarely and are needed on every checkout. Removes two synchronous calls.
2. Read the **user** from the authentication token's claims (ID, tier), removing the user call.
3. Call **cart, inventory and tax** in parallel after reading the local price data: the slowest is tax at 20 ms.
4. **Payment** must stay synchronous (the user waits for authorisation), followed by **orders**, which can be a local write in the checkout service with an outbox event to downstream systems rather than a call.

New latency ≈ max(8, 10, 20) + 150 + local write (≈2 ms) ≈ 172 ms. Synchronous dependencies: cart, inventory, tax, payment = 4, so availability ≈ 0.999^4 ≈ 99.6%, roughly halving downtime. Further: make tax optional with a fallback estimate and reconciliation for low-value orders, and use a circuit breaker on each call so a slow dependency fails fast.

### Hard: plan a strangler migration

A ten-year-old monolith serves 3,000 requests per second for an online education company: course catalogue, enrolment, payments, video progress tracking and certificates. Video progress tracking writes 2,000 of those requests per second (players report position every 10 seconds) and causes database lock contention that slows enrolment and payments. Plan the first year of a migration.

> [!HINT] Hint
> Which capability has the clearest boundary and the biggest pain? What does it read from and write to? How will you move its data while the monolith still needs it (certificates depend on progress)?

**Solution.**

1. **Facade first.** Put a gateway route table in front of the monolith; ship it with everything routed to the monolith.
2. **First slice: video progress.** It causes the pain (two-thirds of requests and the lock contention), has a clear boundary (it records `(user, lesson, position, timestamp)`), and tolerates eventual consistency. Build a progress service on a store suited to high write rates (for example a key-value or wide-column store keyed by user and course), with writes batched or coalesced so only the latest position per user and lesson is kept.
3. **Data path.** Backfill historical progress from the monolith's table into the new store. Shadow writes (the facade sends progress updates to both) and compare. Then switch reads and writes for progress to the new service.
4. **Keep certificates working.** Certificates in the monolith need "has the user completed every lesson?". Rather than the monolith reading the new store, the progress service publishes `LessonCompleted` events via an outbox; the monolith consumes them and updates a small `completed_lessons` table it owns. This is an anti-corruption boundary: the monolith learns only the facts it needs.
5. **Rollout and rollback.** Shift progress traffic by user hash, 1% → 10% → 50% → 100%, watching write latency, error rate and the database's lock wait time (which should fall). Rollback is a routing change while dual writes continue.
6. **Delete.** Remove the monolith's progress writes and drop the old table once no reader remains.
7. **Next slices.** With contention gone, reassess: the catalogue (read-heavy, clean boundary) is a cheap second slice; payments may stay inside the monolith longer, because it benefits most from local transactions with enrolment.

Estimate for the new store: 2,000 writes per second × 86,400 seconds ≈ 173 million writes per day, but coalescing to the latest position means the stored rows grow only with distinct `(user, lesson)` pairs, not with writes, so storage stays modest while write throughput is the sizing driver.

## Quick revision {#quick-revision}

- **Architecture style** = how code is split into deployables, how they communicate, who owns which data.
- **Monolith**: one deployable; in-process calls, local ACID, simple ops; pain grows with teams (release coordination, entanglement, shared fate).
- **Modular monolith**: one deployable with enforced module boundaries and per-module tables; best default; easiest to split later.
- **Microservices**: independent deployment, owned data, capability boundaries; costs a platform (gateway, discovery, tracing, contracts, resilience) and cross-service consistency (sagas, outbox).
- Synchronous chains **multiply unavailability**: 7 dependencies at 99.9% ≈ 99.3%. Reduce synchronous fan-out with events, local copies, parallel and optional calls.
- **Distributed monolith**: shared DB, lock-step releases, long call chains; the worst of both.
- **Event-driven**: publish facts, subscribers react; removes temporal coupling; costs eventual consistency, ordering and duplicate handling. Use **outbox** against dual writes; **idempotent consumers** against at-least-once duplicates.
- **Choreography** for simple fan-out; **orchestration** for multi-step processes with compensation.
- **Serverless**: FaaS plus managed services; pay per use; cold starts, time limits, statelessness, connection storms; cheaper when idle or spiky, dearer at steady high volume.
- **Good boundaries**: most requests and changes stay inside; one owner per data; follow business capabilities / bounded contexts; avoid entity and layer services.
- **Conway's law**: systems copy the communication structure of the teams that build them; one team per service; shape teams to shape architecture.
- **Strangler**: facade → first slice → shadow → gradual rollout by stable hash → migrate data and ownership → delete old code. Rollback is a routing change until writes switch.

## Key takeaways {#key-takeaways}

- Choose an architecture style from team structure, change rate, scaling differences and consistency needs, never from fashion; most systems are best served by a modular monolith plus a few services with specific reasons to exist.
- Microservices buy independent deployment and isolation at the price of network failure modes, eventual consistency and a platform to run them; without owned data and capability boundaries you get a distributed monolith.
- Every network hop adds latency and multiplies unavailability, so design to keep user requests from crossing many synchronous boundaries.
- Events decouple producers from consumers in time and knowledge, but only an outbox makes publishing reliable and only idempotent consumers make at-least-once delivery safe.
- Serverless trades control for zero idle cost and zero server management; it is ideal for spiky, event-shaped work and expensive for steady, heavy traffic.
- Boundaries are the real architecture: cut along business capabilities, give each piece of data one owner, and align each service with exactly one team, because Conway's law will pull the system towards the org chart anyway.
- Migrate with a strangler facade, small reversible steps and verified data moves, and finish by deleting the old path.
