---
summary: Food delivery is the low-level design problem where one order passes between three independent parties — customer, restaurant and rider — and each can be slow, change their mind or disappear. You will model the order as a state machine, match riders to orders without ever giving one rider two jobs, and handle the timeouts, declines and cancellations an interviewer will throw at the design, all in runnable Java.
difficulty: intermediate
minutes: 70
objectives:
  - Turn the food delivery prompt into requirements, entities and a class diagram, separating the cart, the order and the rider assignment
  - Implement the order lifecycle as a guarded state machine and explain why rider assignment is not one of its states
  - Implement nearest-rider dispatch behind a strategy, with an atomic claim so concurrent dispatches never give one rider two orders
  - Handle restaurant timeouts, rider declines, cancellations and duplicate taps, and trace what each does to the order and the rider
  - Compare dispatch policies (nearest, travel-time aware, batched, broadcast) and extend the design for batching, scheduled orders and live tracking
---

## Introduction

You open a delivery app, add two dishes from one restaurant and tap "Place order". From that tap onwards, three parties who do not know each other have to cooperate. The restaurant must accept the order and cook it. A rider somewhere nearby must be found, travel to the restaurant, wait for the food, and carry it to you. You want to know where your food is, and you might change your mind. Any of the three can be slow, say no, or vanish: the restaurant ignores the tablet, the rider declines or their phone dies, you cancel. The design problem is to keep **one order** consistent while it is handed between parties, so that it is never cooked twice, never carried by two riders, never left with nobody responsible, and always in a state everybody agrees on.

An analogy: a relay race with a baton. The order is the baton. At every moment exactly one runner holds it — the kitchen, then the rider — and a handover happens at a defined place with both runners present. A race official (the order service) watches every handover and refuses illegal ones: you cannot hand over a baton you do not hold, and you cannot finish without passing through the middle legs. The analogy breaks in one way that matters: in a relay the next runner is already waiting; here the rider has to be *found* while the kitchen is running, and the rider might refuse to take part.

This lesson is the **low-level design** (LLD) version: the classes inside one ordering service, written in Java. It is often asked as "design Swiggy, Zomato, DoorDash or Uber Eats". The high-level version — millions of location updates, a geospatial index across a city, real road travel times — overlaps with [[d10-uber]] and [[d10-proximity-service]]; the boundary between the levels is in [[d4-hld-vs-lld]].

## Before you start

- **The LLD method** — requirements, entities, responsibilities, flows, code. Taught step by step in [[d3-parking-lot]].
- **The State pattern and state machines** — the order's lifecycle is the backbone of the design. See [[d2-state]].
- **Strategy and Observer** — rider matching and fees are strategies; notifications subscribe to order events. See [[d2-strategy]] and [[d2-observer]].
- **Facade** — one service owns every change to an order. See [[d2-facade]].
- **Locks and lock ordering** — the dispatch section takes two locks and must avoid deadlock. See [[c3-synchronized]] and [[c3-lock-ordering]].
- **Idempotency** — a repeated "Place order" tap must not create two orders. See [[c12-idempotency-keys]].

## The intuition: an order is a state machine with an owner at each step

Two ideas carry most of the design.

The first is that an order has a **lifecycle**: placed, accepted by the restaurant, ready, picked up, delivered — or rejected, or cancelled. Each step has exactly one party allowed to cause it. Only the restaurant accepts and marks ready; only the assigned rider picks up and delivers; the customer can cancel only early on. If every change goes through one method that checks "is this move legal from the current status?", a whole class of bugs disappears: a rider cannot deliver an order that was never picked up, and a delivered order cannot be cancelled.

The second is that **finding a rider is a separate question from where the order is in its lifecycle**. The rider should be found while the food is cooking, so that they arrive roughly when it is ready. A rider may decline and need replacing, or no rider may be free for a while. None of that moves the order through the kitchen. A common version of this design sets the order's status to "out for delivery" at the moment a rider is assigned — before the food was cooked or collected. That mixes two independent facts into one field. Here the order has a status *and* an optional assigned rider, and they change independently.

A third idea follows from those two: **a rider is a shared resource with a claim, like a seat in [[d3-movie-ticket-booking]]**. Many orders may be looking for a rider at once; a rider must be given to exactly one of them. That is the concurrency heart of the problem.

## Step 1: Clarify the requirements

| Question | Assumed answer for this lesson | Why it matters to the design |
|---|---|---|
| One restaurant per order? | Yes; the cart refuses items from a second restaurant | One pickup per order keeps dispatch simple |
| Instant or scheduled orders? | Instant only; scheduled is an extension | No scheduling queue in the core |
| Does the restaurant confirm? | Yes; if it does not accept within 10 minutes, the order is cancelled | Needs a timeout and a guarded race with "accept" |
| How are riders chosen? | Nearest free rider to the restaurant within 5 km | Matching is a replaceable strategy |
| Can a rider decline? | Yes; the order goes to the next candidate, never back to the same rider | Remember who declined |
| One order per rider? | Yes in the core; batching two orders is an extension | Rider is AVAILABLE or ON_DELIVERY |
| Delivery fee? | Base fee plus a charge per started kilometre | Fee rule is a replaceable policy |
| Cancellation by the customer? | Before the food is ready | Lifecycle decides when cancel is legal |
| Payment? | Taken at placement through a provider; refunds on cancellation (discussed, not coded) | Keeps the core on ordering and dispatch |
| Live map, ratings, coupons, search? | Out of scope; extensions | Keeps the core small |

**Functional requirements**: build a cart from one restaurant; place an order with prices fixed at that moment; let the restaurant accept, reject and mark ready; assign a nearby free rider; let the rider decline, pick up and deliver; let the customer cancel early; notify the customer at each step.

**Non-functional requirements**: a rider is never assigned two orders at once; a repeated "Place order" request creates one order; every order eventually reaches a final state (delivered, rejected or cancelled) even when a party goes silent; matching and fee rules can change without editing the order flow; time-based rules are testable.

## Step 2: Entities and relationships

Nouns from the requirements: *customer, restaurant, menu, menu item, cart, order, order line, rider (delivery agent), location, fee, notification*.

- **Restaurant** — name, location, menu, and which items are sold out right now. It answers "can this item be ordered?".
- **MenuItem** — ID, name and current price. Prices change.
- **Cart** — what the customer is assembling: one restaurant and item quantities. It promises nothing.
- **Order** — the commitment: customer, restaurant, drop-off location, **order lines with prices copied at placement**, delivery fee, status, assigned rider, and who has declined it.
- **OrderLine** — item, name, unit price at the time of ordering, quantity.
- **DeliveryAgent** — the rider: location, status (offline, available, on a delivery) and current order.
- **Location** — a point; here on a flat grid in kilometres for clarity.
- **AgentMatchingStrategy** and **DeliveryFeePolicy** — interfaces for the rules that change.
- **OrderListener** — anything that wants to hear about status changes: customer notifications, the restaurant's screen, analytics.
- **OrderService** — the facade through which every change happens.

*Customer* is only an ID here: nothing in the core flow needs a customer's behaviour. *Payment* is discussed in its own section.

### Cart versus Order

The cart and the order look alike — both list items — and beginners often make them one class. They are different promises. A cart is a draft: items can sell out or change price while it sits there, and nothing has been charged or cooked. An order is a commitment made at a moment in time: its lines record the price *at that moment*, so a menu price change at 19:05 cannot alter an order placed at 19:00, and a refund later returns what was actually paid. That is why `OrderLine` copies the unit price rather than pointing to the `MenuItem`, and why placing an order re-checks every item instead of trusting the cart.

```mermaid title="Classes of the ordering service"
classDiagram
  class OrderService {
    +placeOrder(key, cart, dropOff) Order
    +accept(orderId)
    +markReady(orderId)
    +pickUp(orderId, riderId)
    +deliver(orderId, riderId)
    +decline(orderId, riderId)
    +cancel(orderId)
    +cancelUnaccepted() int
  }
  class Order {
    -status: OrderStatus
    -agentId: String
    +lines: List~OrderLine~
    +moveTo(OrderStatus) OrderStatus
  }
  class OrderLine {
    <<record>>
    +unitCents: long
    +qty: int
  }
  class Restaurant {
    +location: Location
    +orderable(itemId) MenuItem
  }
  class Cart {
    +add(restaurant, itemId, n) Cart
  }
  class DeliveryAgent {
    -status: AgentStatus
    +tryAssign(orderId) boolean
    +free()
  }
  class AgentMatchingStrategy {
    <<interface>>
    +rank(agents, order) List
  }
  class DeliveryFeePolicy {
    <<interface>>
    +feeCents(km) long
  }
  class OrderListener {
    <<interface>>
    +onStatusChange(order, from, to)
  }
  OrderService --> Order : creates and moves
  OrderService --> DeliveryAgent : assigns
  OrderService --> AgentMatchingStrategy
  OrderService --> DeliveryFeePolicy
  OrderService --> OrderListener : notifies
  Order "1" *-- "many" OrderLine
  Order --> Restaurant
  Cart --> Restaurant
```

What to notice: `Order` is composed of its lines (they do not exist without it) and refers to a restaurant, but it holds only the rider's ID, not the rider object — an order outlives the rider's current job, and a rider's state is changed only through `OrderService`. The three interfaces are the seams where rules change or other systems plug in.

### Who owns which responsibility

| Operation | Owner | Reason |
|---|---|---|
| "Can this item be ordered now?" | `Restaurant` | It knows its menu and what is sold out |
| "Is this status change legal?" | `OrderStatus` / `Order` | The lifecycle is a property of the order |
| "Is this rider free? Claim them" | `DeliveryAgent` | It owns its own status; the claim must be atomic |
| "Which riders, in which order?" | `AgentMatchingStrategy` | Matching rules change and are tuned constantly |
| "What is the delivery fee?" | `DeliveryFeePolicy` | A pricing rule, not ordering logic |
| "Who must hear about this change?" | `OrderListener` subscribers | The order flow should not know every consumer |
| Coordinating restaurant, order and rider | `OrderService` | The only class that sees all three |

## Step 3: The order lifecycle

```mermaid title="Order statuses and who triggers each move"
stateDiagram-v2
    [*] --> PLACED : customer places order
    PLACED --> ACCEPTED : restaurant accepts
    PLACED --> REJECTED : restaurant rejects
    PLACED --> CANCELLED : customer cancels, or no answer in 10 min
    ACCEPTED --> READY : restaurant marks food ready
    ACCEPTED --> CANCELLED : customer cancels
    READY --> PICKED_UP : assigned rider collects
    PICKED_UP --> DELIVERED : assigned rider hands over
    DELIVERED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

What to notice: there are seven arrows between statuses and three final states. Rider assignment appears nowhere in the diagram. A rider is looked for from `ACCEPTED` onwards and may change (after a decline) without the status moving. The rule "only the assigned rider can pick up" is checked separately from the status rule.

Should this be the classic **State pattern**, with a class per status (`PlacedState`, `AcceptedState`...) each implementing `accept()`, `markReady()` and so on? The State pattern pays off when each state has substantially different *behaviour* — a vending machine where every button does something different in every state (see [[d3-vending-machine]]). Here the states differ mainly in *which moves are legal*, and the work done on each move (notify, dispatch, free the rider) is the same kind of thing regardless of the state. A table of legal transitions on an enum captures that in a dozen lines, keeps the whole lifecycle visible in one place, and is trivial to test. Saying this trade-off out loud is worth more in an interview than either choice.

## Step 4: Walk through the main flow

**Placing.** The customer's app sends the cart, the drop-off location and an **idempotency key** generated once per checkout screen. The service returns the existing order if it has seen the key. Otherwise it re-checks every item with the restaurant (it may have sold out since it went into the cart), copies the current prices into order lines, computes the fee from the restaurant-to-customer distance, and creates the order as `PLACED`.

**Accepting and dispatching.** The restaurant accepts. The status moves to `ACCEPTED`, listeners are told, and dispatch begins *immediately* — the rider travels while the food cooks. The matching strategy ranks free riders near the restaurant; the service tries to claim each in turn. A claim fails if another dispatch got that rider first, in which case the next candidate is tried. If nobody can be claimed, the order joins a waiting queue.

**Cooking, collecting, delivering.** The restaurant marks the food ready. The assigned rider collects it (`PICKED_UP`) and delivers it (`DELIVERED`). Delivery frees the rider at the drop-off location, and the service immediately offers that rider to the oldest waiting order.

```mermaid title="One order through three parties"
sequenceDiagram
    participant C as Customer
    participant O as OrderService
    participant R as Restaurant
    participant M as Matching strategy
    participant D as Rider
    C->>O: placeOrder(key, cart, drop-off)
    O-->>C: O1 PLACED, total
    R->>O: accept(O1)
    O-->>C: notify ACCEPTED
    O->>M: rank free riders near restaurant
    M-->>O: [ravi, meera]
    O->>D: tryAssign(O1) on ravi
    D-->>O: claimed
    R->>O: markReady(O1)
    D->>O: pickUp(O1, ravi)
    D->>O: deliver(O1, ravi)
    O-->>C: notify DELIVERED
    O->>O: ravi free, retry waiting orders
```

What to notice: the order service is in the middle of every arrow. No party changes another's state directly, which is what lets the service enforce the lifecycle and the one-rider-per-order rule. Dispatch happens on `accept`, not on `markReady`.

## The implementation

The complete program is one file, `FoodDeliveryDemo.java`, shown in six parts. Paste them in order and you have a file that compiles and runs on Java 21; every class is nested inside `public class FoodDeliveryDemo`, which closes at the end of part 6.

### Part 1: statuses and value types

```java title="FoodDeliveryDemo.java (part 1)"
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public class FoodDeliveryDemo {
enum OrderStatus {
    PLACED, ACCEPTED, READY, PICKED_UP, DELIVERED, REJECTED, CANCELLED;

    /** The whole lifecycle in one place: every legal move from this status. */
    Set<OrderStatus> next() {
        return switch (this) {
            case PLACED -> EnumSet.of(ACCEPTED, REJECTED, CANCELLED);
            case ACCEPTED -> EnumSet.of(READY, CANCELLED);
            case READY -> EnumSet.of(PICKED_UP);
            case PICKED_UP -> EnumSet.of(DELIVERED);
            case DELIVERED, REJECTED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }
}

enum AgentStatus { OFFLINE, AVAILABLE, ON_DELIVERY }

/** A point on a flat city grid, in kilometres. Real systems use latitude and longitude. */
record Location(double x, double y) {
    double kmTo(Location o) { return Math.hypot(x - o.x, y - o.y); }
}

record MenuItem(String id, String name, long priceCents) {}

/** A line of an order: the price is copied so later menu changes cannot alter it. */
record OrderLine(String itemId, String name, long unitCents, int qty) {
    long totalCents() { return unitCents * qty; }
}

static final class DeliveryException extends RuntimeException {
    DeliveryException(String message) { super(message); }
}
```

`OrderStatus.next()` is the whole lifecycle diagram as code. A Java 21 `switch` expression over an enum must cover every constant, so adding a status without deciding its legal moves is a compile error — exactly the reminder you want. Final states return an empty set.

`Location` is a point on a flat grid in kilometres, which keeps the arithmetic visible. Real systems store latitude and longitude, compute straight-line distance with the haversine formula, and rank riders by *road travel time* from a routing service, because a rider 1 km away across a river can be 15 minutes away by road.

`OrderLine` holds `unitCents` — a copy of the price, not a reference to the menu item. That one field is what makes an order a record of what was promised.

### Part 2: restaurant, cart, rider and order

```java title="FoodDeliveryDemo.java (part 2)"
static final class Restaurant {
    final String id, name;
    final Location location;
    private final Map<String, MenuItem> menu = new ConcurrentHashMap<>();
    private final Set<String> soldOut = ConcurrentHashMap.newKeySet();

    Restaurant(String id, String name, Location location, MenuItem... items) {
        this.id = id;
        this.name = name;
        this.location = location;
        for (MenuItem m : items) menu.put(m.id(), m);
    }

    MenuItem orderable(String itemId) {
        MenuItem m = menu.get(itemId);
        if (m == null) throw new DeliveryException(name + " has no item " + itemId);
        if (soldOut.contains(itemId)) throw new DeliveryException(m.name() + " is sold out");
        return m;
    }

    void setSoldOut(String itemId, boolean out) {
        if (out) soldOut.add(itemId); else soldOut.remove(itemId);
    }

    void setPrice(String itemId, long cents) {
        menu.computeIfPresent(itemId, (k, m) -> new MenuItem(m.id(), m.name(), cents));
    }
}

/** Short-lived and client-side in spirit: nothing is promised until an order is placed. */
static final class Cart {
    final String customerId;
    private Restaurant restaurant;
    private final Map<String, Integer> qty = new LinkedHashMap<>();

    Cart(String customerId) { this.customerId = customerId; }

    Cart add(Restaurant r, String itemId, int n) {
        if (restaurant != null && restaurant != r)
            throw new DeliveryException("cart already has items from " + restaurant.name);
        r.orderable(itemId);                       // fail early; checked again at checkout
        restaurant = r;
        qty.merge(itemId, n, Integer::sum);
        return this;
    }

    Restaurant restaurant() { return restaurant; }
    Map<String, Integer> quantities() { return Map.copyOf(qty); }
    List<String> itemIds() { return List.copyOf(qty.keySet()); }
}

static final class DeliveryAgent {
    final String id;
    volatile Location location;
    private AgentStatus status = AgentStatus.AVAILABLE;
    private String orderId;

    DeliveryAgent(String id, Location location) {
        this.id = id;
        this.location = location;
    }

    /** Check and claim in one locked step, so an agent never gets two orders. */
    synchronized boolean tryAssign(String order) {
        if (status != AgentStatus.AVAILABLE) return false;
        status = AgentStatus.ON_DELIVERY;
        orderId = order;
        return true;
    }

    synchronized void free() {
        status = AgentStatus.AVAILABLE;
        orderId = null;
    }

    synchronized AgentStatus status() { return status; }
    synchronized String orderId() { return orderId; }
}

static final class Order {
    final String id, customerId;
    final Restaurant restaurant;
    final Location dropOff;
    final List<OrderLine> lines;
    final long itemsCents, feeCents;
    final Instant placedAt;
    private OrderStatus status = OrderStatus.PLACED;
    private String agentId;                        // assignment is separate from status
    final Set<String> declinedBy = new HashSet<>();

    Order(String id, String customerId, Restaurant restaurant, Location dropOff,
          List<OrderLine> lines, long feeCents, Instant placedAt) {
        this.id = id;
        this.customerId = customerId;
        this.restaurant = restaurant;
        this.dropOff = dropOff;
        this.lines = lines;
        this.itemsCents = lines.stream().mapToLong(OrderLine::totalCents).sum();
        this.feeCents = feeCents;
        this.placedAt = placedAt;
    }

    synchronized OrderStatus status() { return status; }
    synchronized String agentId() { return agentId; }
    synchronized void setAgent(String id) { agentId = id; }

    /** Guarded transition: returns the old status, or throws if the move is illegal. */
    synchronized OrderStatus moveTo(OrderStatus target) {
        if (!status.next().contains(target))
            throw new DeliveryException(id + " cannot go " + status + " -> " + target);
        OrderStatus old = status;
        status = target;
        return old;
    }

    long totalCents() { return itemsCents + feeCents; }
}
```

`Restaurant.orderable` is the single check used by both the cart and checkout. Sold-out items are kept in a separate set so the menu itself is not edited when the kitchen runs out of something at 20:00.

`Cart.add` refuses a second restaurant. That is a product decision (one pickup per order), enforced in the one place items enter the cart.

`DeliveryAgent.tryAssign` is the most important method in the file. It checks "am I available?" and claims "now I am on this order" inside one `synchronized` method, so two dispatching threads can never both succeed. A version that called `status()` from the dispatcher and then set the status in a separate call would be the check-then-act race from [[c3-shared-mutable-state]].

`Order.moveTo` is the **guarded transition**. It reads the current status, refuses an illegal move with a message naming both statuses, and returns the old status so listeners can be told "from → to". Because it is `synchronized`, two parties racing to change the same order — a restaurant accepting at the same instant the timeout cancels — are serialised: one wins and the other gets an exception. `agentId` is a separate field with its own accessor, not a status.

### Part 3: policies and listeners

```java title="FoodDeliveryDemo.java (part 3)"
interface AgentMatchingStrategy {
    /** Candidates best-first; the caller still has to win the claim on each one. */
    List<DeliveryAgent> rank(Collection<DeliveryAgent> agents, Order order);
}

/** Nearest available agent to the restaurant, within a maximum radius. */
record NearestAgentStrategy(double maxKm) implements AgentMatchingStrategy {
    public List<DeliveryAgent> rank(Collection<DeliveryAgent> agents, Order order) {
        Location pickup = order.restaurant.location;
        return agents.stream()
            .filter(a -> a.status() == AgentStatus.AVAILABLE)
            .filter(a -> !order.declinedBy.contains(a.id))
            .filter(a -> a.location.kmTo(pickup) <= maxKm)
            .sorted(Comparator.comparingDouble((DeliveryAgent a) -> a.location.kmTo(pickup))
                .thenComparing(a -> a.id))         // deterministic tie-break
            .toList();
    }
}

interface DeliveryFeePolicy {
    long feeCents(double km);
}

/** A base fee plus a charge for every started kilometre. */
record DistanceFee(long baseCents, long perKmCents) implements DeliveryFeePolicy {
    public long feeCents(double km) { return baseCents + perKmCents * (long) Math.ceil(km); }
}

/** Observer: notifications, tracking screens and analytics all subscribe here. */
interface OrderListener {
    void onStatusChange(Order order, OrderStatus from, OrderStatus to);
}
```

`AgentMatchingStrategy.rank` returns candidates *best first* rather than one winner. The reason is concurrency: by the time the service tries to claim the best rider, another dispatch may have taken them, and the service needs the second-best without asking again. The strategy filters out busy riders, riders who declined this order, and riders beyond the radius, and breaks distance ties by ID so the output is deterministic.

`DistanceFee` charges a base fee plus a fee per *started* kilometre: 2.83 km rounds up to 3. Surge pricing, free delivery over a basket size, or subscription discounts are other implementations.

`OrderListener` is the **Observer** interface. Customer push notifications, the restaurant's tablet, a live-tracking screen and analytics each subscribe. The order flow publishes "O1 moved from PLACED to ACCEPTED" and does not know who is listening.

### Part 4: the order service

```java title="FoodDeliveryDemo.java (part 4)"
/** The facade: every state change of an order goes through here. */
static final class OrderService {
    private final Map<String, Order> orders = new ConcurrentHashMap<>();
    private final Map<String, Order> byIdempotencyKey = new ConcurrentHashMap<>();
    private final Map<String, DeliveryAgent> agents = new ConcurrentHashMap<>();
    private final Deque<Order> waiting = new ArrayDeque<>();   // accepted, no agent yet
    private final List<OrderListener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicLong seq = new AtomicLong();
    private final AgentMatchingStrategy matcher;
    private final DeliveryFeePolicy fees;
    private final Clock clock;
    private final Duration acceptTimeout;
    java.util.function.Consumer<String> log = System.out::println;

    OrderService(AgentMatchingStrategy matcher, DeliveryFeePolicy fees, Clock clock,
                 Duration acceptTimeout) {
        this.matcher = matcher;
        this.fees = fees;
        this.clock = clock;
        this.acceptTimeout = acceptTimeout;
    }

    /** A rider logs in: register them and offer them anything already waiting. */
    void agentOnline(DeliveryAgent a) {
        agents.put(a.id, a);
        retryWaiting();
    }
    void subscribe(OrderListener l) { listeners.add(l); }
    Order order(String id) {
        Order o = orders.get(id);
        if (o == null) throw new DeliveryException("no order " + id);
        return o;
    }

    Order placeOrder(String idempotencyKey, Cart cart, Location dropOff) {
        Order seen = byIdempotencyKey.get(idempotencyKey);
        if (seen != null) return seen;                 // a retried "Place order" tap
        Restaurant r = cart.restaurant();
        if (r == null) throw new DeliveryException("cart is empty");
        List<OrderLine> lines = new ArrayList<>();
        for (String itemId : cart.itemIds()) {         // re-check: the menu may have changed
            MenuItem m = r.orderable(itemId);
            lines.add(new OrderLine(m.id(), m.name(), m.priceCents(),
                cart.quantities().get(itemId)));
        }
        long fee = fees.feeCents(r.location.kmTo(dropOff));
        Order o = new Order("O" + seq.incrementAndGet(), cart.customerId, r, dropOff,
            List.copyOf(lines), fee, clock.instant());
        Order raced = byIdempotencyKey.putIfAbsent(idempotencyKey, o);
        if (raced != null) return raced;               // two identical taps at once
        orders.put(o.id, o);
        return o;
    }

    void accept(String orderId) {
        Order o = order(orderId);
        move(o, OrderStatus.ACCEPTED);
        dispatch(o);                                   // find a rider while the food cooks
    }

    void reject(String orderId) { move(order(orderId), OrderStatus.REJECTED); }
    void markReady(String orderId) { move(order(orderId), OrderStatus.READY); }

    void pickUp(String orderId, String agentId) {
        Order o = order(orderId);
        requireAgent(o, agentId);
        move(o, OrderStatus.PICKED_UP);
    }

    void deliver(String orderId, String agentId) {
        Order o = order(orderId);
        requireAgent(o, agentId);
        move(o, OrderStatus.DELIVERED);
        DeliveryAgent a = agents.get(agentId);
        a.location = o.dropOff;
        a.free();
        retryWaiting();
    }

    void cancel(String orderId) {
        Order o = order(orderId);
        move(o, OrderStatus.CANCELLED);
        synchronized (waiting) { waiting.remove(o); }
        String agentId = o.agentId();
        if (agentId != null) {
            agents.get(agentId).free();
            retryWaiting();
        }
    }

    /** The agent turns the job down: free them, never offer them this order again. */
    void decline(String orderId, String agentId) {
        Order o = order(orderId);
        requireAgent(o, agentId);
        synchronized (o) {
            o.declinedBy.add(agentId);
            o.setAgent(null);
        }
        agents.get(agentId).free();
        retryWaiting();                                // older waiting orders go first
        dispatch(o);
    }

    /** Run every minute by a scheduler: restaurants that never answer lose the order. */
    int cancelUnaccepted() {
        Instant cutoff = clock.instant().minus(acceptTimeout);
        int n = 0;
        for (Order o : orders.values()) {
            if (o.status() == OrderStatus.PLACED && !o.placedAt.isAfter(cutoff)) {
                try {
                    move(o, OrderStatus.CANCELLED);
                    n++;
                } catch (DeliveryException raceLost) {
                    // the restaurant accepted at the last moment; leave it alone
                }
            }
        }
        return n;
    }

    private void dispatch(Order o) {
        synchronized (o) {                             // lock order: order, then agent
            boolean live = o.status() == OrderStatus.ACCEPTED
                || o.status() == OrderStatus.READY;
            if (!live || o.agentId() != null) return;  // cancelled, or someone else assigned
            for (DeliveryAgent a : matcher.rank(agents.values(), o)) {
                if (a.tryAssign(o.id)) {               // lost the race? try the next one
                    o.setAgent(a.id);
                    log.accept(String.format("  dispatch %s -> %s (%.1f km away)",
                        o.id, a.id, a.location.kmTo(o.restaurant.location)));
                    return;
                }
            }
            synchronized (waiting) { waiting.addLast(o); }
            log.accept("  dispatch " + o.id + " -> no rider free, waiting");
        }
    }

    /** Retry waiting orders oldest first. Called when a rider frees up, and every few
     *  seconds by a scheduler as a safety net for wake-ups that slip through. */
    void retryWaiting() {
        List<Order> retry;
        synchronized (waiting) {
            retry = new ArrayList<>(waiting);
            waiting.clear();
        }
        for (Order o : retry) dispatch(o);             // dispatch skips dead orders
    }

    private void requireAgent(Order o, String agentId) {
        if (!agentId.equals(o.agentId()))
            throw new DeliveryException(agentId + " is not assigned to " + o.id);
    }

    private void move(Order o, OrderStatus to) {
        OrderStatus from = o.moveTo(to);
        for (OrderListener l : listeners) l.onStatusChange(o, from, to);
    }

    int waitingCount() { synchronized (waiting) { return waiting.size(); } }
    Collection<DeliveryAgent> agents() { return agents.values(); }
}
```

Follow one call at a time.

**`placeOrder`** checks the idempotency key first, re-validates every item, copies prices, and computes the fee. `putIfAbsent` on the key map handles two identical requests arriving at the same moment: both may build an order object, but only one is stored and both callers receive the same one.

**`accept`** moves the order to `ACCEPTED` and dispatches at once. **`pickUp`** and **`deliver`** first check that the caller is the assigned rider (`requireAgent`), then move the status; the lifecycle check and the "right rider" check are separate because they protect different things. `deliver` frees the rider at the drop-off point and retries the waiting queue, so a newly free rider goes straight to the oldest waiting order.

**`decline`** records the rider in the order's `declinedBy` set so they are never offered it again, frees them, retries the waiting queue first (older orders get the newly free rider before this one), and then dispatches this order again.

**`cancel`** moves the order to `CANCELLED` — which only succeeds from `PLACED` or `ACCEPTED` — removes it from the waiting queue, and frees its rider if it had one.

**`cancelUnaccepted`** is called every minute by a scheduler. It cancels orders still `PLACED` ten minutes after placement. If the restaurant accepts in the same instant, `moveTo` lets exactly one of them win; the job catches the loser's exception and moves on.

**`dispatch`** is where the concurrency care is concentrated. It runs under the order's lock and first re-checks that the order is still live and has no rider: a cancelled order must not receive a rider, and an order must not receive two. Then it walks the ranked riders, trying `tryAssign` on each. Locks are always taken in the same order — **order first, then rider** — and nothing ever takes a rider lock and then an order lock, so the two cannot deadlock (see [[c3-lock-ordering]]). If nobody can be claimed, the order is added to the waiting queue.

**`retryWaiting`** takes a snapshot of the waiting queue, clears it, and dispatches each order again; orders that still find nobody go back on the queue in their original order. It is called whenever a rider frees up or comes online, and should also be run every few seconds by a scheduler — a safety net for the narrow window where a rider frees up between an order failing to find anyone and that order being added to the queue (a **lost wake-up**).

### Part 5: a controllable clock and the scenario

```java title="FoodDeliveryDemo.java (part 5)"
static final class ManualClock extends Clock {
    private volatile Instant now;
    ManualClock(Instant start) { now = start; }
    void advance(Duration d) { now = now.plus(d); }
    public Instant instant() { return now; }
    public ZoneId getZone() { return ZoneOffset.UTC; }
    public Clock withZone(ZoneId zone) { return this; }
}

static String money(long cents) { return String.format("$%d.%02d", cents / 100, cents % 100); }

static void attempt(String label, Runnable action) {
    try {
        action.run();
    } catch (DeliveryException e) {
        System.out.println(label + " -> refused: " + e.getMessage());
    }
}

static Restaurant spiceRoute() {
    return new Restaurant("R1", "Spice Route", new Location(0, 0),
        new MenuItem("tikka", "Paneer tikka", 899),
        new MenuItem("naan", "Garlic naan", 199),
        new MenuItem("lassi", "Mango lassi", 249));
}

static OrderService service(Clock clock) {
    return new OrderService(new NearestAgentStrategy(5.0), new DistanceFee(200, 100), clock,
        Duration.ofMinutes(10));
}

public static void main(String[] args) {
    ManualClock clock = new ManualClock(Instant.parse("2026-05-08T19:00:00Z"));
    OrderService svc = service(clock);
    svc.subscribe((o, from, to) -> System.out.println("  event " + o.id + " " + from
        + " -> " + to + " (tell " + o.customerId + ")"));
    Restaurant spice = spiceRoute();
    Restaurant pasta = new Restaurant("R2", "Pasta Place", new Location(5, 5),
        new MenuItem("arrabbiata", "Penne arrabbiata", 1099));
    svc.agentOnline(new DeliveryAgent("ravi", new Location(1, 0)));
    svc.agentOnline(new DeliveryAgent("meera", new Location(0, 3)));
    svc.agentOnline(new DeliveryAgent("sam", new Location(9, 9)));     // too far away

    Cart asha = new Cart("asha").add(spice, "tikka", 2).add(spice, "naan", 2);
    attempt("asha adds pasta", () -> asha.add(pasta, "arrabbiata", 1));
    Order o1 = svc.placeOrder("asha-key-1", asha, new Location(2, 2));
    System.out.println(o1.id + " items " + money(o1.itemsCents) + " + fee "
        + money(o1.feeCents) + " = " + money(o1.totalCents()));
    System.out.println("retry with the same key returns " + svc.placeOrder("asha-key-1",
        asha, new Location(2, 2)).id);

    Cart ben = new Cart("ben").add(spice, "lassi", 1);
    spice.setSoldOut("lassi", true);                           // runs out before checkout
    attempt("ben places order", () -> svc.placeOrder("ben-key-1", ben, new Location(1, 1)));
    Order o2 = svc.placeOrder("ben-key-2", new Cart("ben").add(spice, "tikka", 1),
        new Location(1, 1));
    Order o3 = svc.placeOrder("chen-key-1", new Cart("chen").add(spice, "naan", 3),
        new Location(0, 2));

    svc.accept(o1.id);
    svc.accept(o2.id);
    svc.accept(o3.id);
    svc.decline(o2.id, "meera");
    attempt("ravi picks up early", () -> svc.pickUp(o1.id, "ravi"));
    svc.markReady(o1.id);
    svc.pickUp(o1.id, "ravi");
    svc.deliver(o1.id, "ravi");

    Order o4 = svc.placeOrder("dev-key-1", new Cart("dev").add(spice, "naan", 1),
        new Location(3, 0));
    clock.advance(Duration.ofMinutes(10));                     // the restaurant never answers
    System.out.println("auto-cancelled " + svc.cancelUnaccepted() + " order(s); " + o4.id
        + " is " + o4.status());
    attempt("cancel delivered order", () -> svc.cancel(o1.id));
    for (String id : List.of("O1", "O2", "O3", "O4")) {
        Order o = svc.order(id);
        System.out.println(id + " " + o.status() + " rider=" + o.agentId());
    }
    System.out.println();
    Tests.run();
}
```

The scenario uses a `ManualClock` so the restaurant timeout can be tested by advancing time ten minutes in one call. The listener prints every status change with the customer who would be notified, and the service's `log` prints dispatch decisions.

### Part 6: tests

```java title="FoodDeliveryDemo.java (part 6)"
static final class Tests {
    static int passed;

    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("PASS " + name);
    }

    static boolean refused(Runnable r) {
        try { r.run(); return false; } catch (DeliveryException e) { return true; }
    }

    static void run() {
        Instant t0 = Instant.parse("2026-05-08T19:00:00Z");

        // 1. Every pair of statuses: only the listed moves are legal.
        int legal = 0;
        for (OrderStatus from : OrderStatus.values())
            for (OrderStatus to : OrderStatus.values()) if (from.next().contains(to)) legal++;
        check(legal == 7 && OrderStatus.DELIVERED.next().isEmpty(), "7 legal transitions");

        // 2. The order keeps the price it was placed at.
        OrderService s = service(new ManualClock(t0));
        Restaurant r = spiceRoute();
        Order o = s.placeOrder("k", new Cart("u").add(r, "tikka", 1), new Location(0, 1));
        r.setPrice("tikka", 1_299);
        check(o.itemsCents == 899 && o.feeCents == 300, "price snapshot and fee");

        // 3. Riders outside the radius are never offered the order.
        s.agentOnline(new DeliveryAgent("far", new Location(30, 0)));
        s.accept(o.id);
        check(o.agentId() == null && s.waitingCount() == 1, "no rider beyond 5 km");

        // 4. A rider who comes free is given the waiting order.
        s.agentOnline(new DeliveryAgent("near", new Location(1, 1)));
        check("near".equals(o.agentId()) && s.waitingCount() == 0, "new rider takes waiting order");

        // 5. 100 orders accepted at once on 8 threads, 30 riders: nobody gets two.
        OrderService big = service(new ManualClock(t0));
        Restaurant hub = spiceRoute();
        for (int i = 0; i < 30; i++) big.agentOnline(new DeliveryAgent("a" + i, new Location(0, 1)));
        List<Order> batch = new ArrayList<>();
        for (int i = 0; i < 100; i++)
            batch.add(big.placeOrder("b" + i, new Cart("c" + i).add(hub, "naan", 1),
                new Location(1, 1)));
        big.log = line -> {};                          // 100 dispatch lines would drown the result
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (Order b : batch) pool.submit(() -> big.accept(b.id));
        }
        long assigned = batch.stream().filter(b -> b.agentId() != null).count();
        long distinct = batch.stream().map(Order::agentId).filter(a -> a != null)
            .distinct().count();
        System.out.println("  race: assigned=" + assigned + " distinctRiders=" + distinct
            + " waiting=" + big.waitingCount());
        check(assigned == 30 && distinct == 30 && big.waitingCount() == 70,
            "concurrent dispatch never double-assigns");
        System.out.println(passed + " checks passed");
    }
}
}
```

The tests pin down the properties rather than one path: the lifecycle has exactly seven legal moves and nothing leaves `DELIVERED`; an order keeps the price it was placed at after the menu changes, and its fee rounds up started kilometres; riders beyond the radius are never offered an order; a rider who comes online is given the waiting order; and 100 orders accepted at once on eight threads, competing for 30 riders, produce exactly 30 assignments to 30 different riders with 70 orders waiting. The race test silences its 100 dispatch lines through the service's `log` so the result is readable. Running the file prints:

```output
asha adds pasta -> refused: cart already has items from Spice Route
O1 items $21.96 + fee $5.00 = $26.96
retry with the same key returns O1
ben places order -> refused: Mango lassi is sold out
  event O1 PLACED -> ACCEPTED (tell asha)
  dispatch O1 -> ravi (1.0 km away)
  event O2 PLACED -> ACCEPTED (tell ben)
  dispatch O2 -> meera (3.0 km away)
  event O3 PLACED -> ACCEPTED (tell chen)
  dispatch O3 -> no rider free, waiting
  dispatch O3 -> meera (3.0 km away)
  dispatch O2 -> no rider free, waiting
ravi picks up early -> refused: O1 cannot go ACCEPTED -> PICKED_UP
  event O1 ACCEPTED -> READY (tell asha)
  event O1 READY -> PICKED_UP (tell asha)
  event O1 PICKED_UP -> DELIVERED (tell asha)
  dispatch O2 -> ravi (2.8 km away)
  event O4 PLACED -> CANCELLED (tell dev)
auto-cancelled 1 order(s); O4 is CANCELLED
cancel delivered order -> refused: O1 cannot go DELIVERED -> CANCELLED
O1 DELIVERED rider=ravi
O2 ACCEPTED rider=ravi
O3 ACCEPTED rider=meera
O4 CANCELLED rider=null

PASS 7 legal transitions
PASS price snapshot and fee
  dispatch O1 -> no rider free, waiting
PASS no rider beyond 5 km
  dispatch O1 -> near (1.4 km away)
PASS new rider takes waiting order
  race: assigned=30 distinctRiders=30 waiting=70
PASS concurrent dispatch never double-assigns
5 checks passed
```

Which rider ends up with which order in the race test depends on thread scheduling and changes between runs; the totals do not, because every claim goes through `tryAssign`.

## Dry run: four orders, three riders

Spice Route is at (0, 0). Ravi is at (1, 0), Meera at (0, 3), Sam at (9, 9) — 12.7 km away, beyond the 5 km radius. Fees are $2.00 plus $1.00 per started kilometre.

| Step | Action | Orders and riders afterwards | Why |
|---|---|---|---|
| 1 | Asha's cart: 2 paneer tikka, 2 naan; tries to add pasta | Pasta refused | Cart holds one restaurant |
| 2 | Asha places `O1` to (2, 2) | `O1` PLACED: $21.96 + $5.00 | 2.83 km rounds to 3 started km |
| 3 | Asha's app retries with the same key | Still `O1` | Idempotency key seen |
| 4 | Lassi sells out; Ben checks out a cart with lassi | Refused | Checkout re-validates the cart |
| 5 | Ben places `O2`, Chen places `O3` | Both PLACED | |
| 6 | Restaurant accepts `O1` | Ravi → `O1` | Nearest free rider, 1.0 km |
| 7 | Restaurant accepts `O2` | Meera → `O2` | Ravi busy; Sam too far |
| 8 | Restaurant accepts `O3` | `O3` waiting | Nobody free within 5 km |
| 9 | Meera declines `O2` | Meera → `O3`; `O2` waiting | `O3` waited longer, so it gets Meera; Meera is never re-offered `O2` |
| 10 | Ravi tries to pick up `O1` before it is ready | Refused: ACCEPTED → PICKED_UP | Lifecycle requires READY first |
| 11 | `O1` ready, picked up, delivered | Ravi free at (2, 2) → `O2` | Freed rider goes to the oldest waiting order, 2.8 km away |
| 12 | Dev places `O4`; restaurant ignores it for 10 minutes | `O4` CANCELLED | Timeout job |
| 13 | Someone tries to cancel `O1` | Refused | Nothing leaves DELIVERED |

Step 9 is the one to study. A naive implementation would re-dispatch `O2` first and leave `O3`, which had been waiting longer, still waiting — or worse, offer `O2` straight back to Meera. Ordering the retry and remembering declines are both deliberate.

```quiz
Q: In step 7, why was `O2` assigned to Meera (3.0 km away) rather than Ravi (1.0 km away)?
- [ ] The matching strategy prefers riders who have been idle longer
- [x] Ravi was already claimed by `O1`, so `tryAssign` on him would fail and the strategy's ranking filters out riders who are not available
- [ ] Ravi was outside the 5 km radius
- [ ] Meera's ID sorts before Ravi's
> `NearestAgentStrategy` keeps only riders whose status is `AVAILABLE`. Ravi became `ON_DELIVERY` when `O1` claimed him in step 6, so the ranking for `O2` contains only Meera (Sam is beyond 5 km). Idle time is not part of this strategy — it appears in the medium practice exercise — and the ID tie-break only matters between riders at the same distance.
```

## Matching riders to orders

"Nearest free rider" is the answer everyone gives first, and the right place to start. It is also the decision that real delivery companies tune most, so an interviewer will push on it.

**Nearest by straight-line distance** is cheap and easy to explain, but distance is a poor proxy for time: rivers, one-way streets and traffic make a 1 km rider slower than a 2 km rider.

**Nearest by travel time** asks a routing service for each candidate's time to the restaurant. Better matches, at the cost of a slower and more expensive call per candidate; usually only the few nearest riders by distance are sent to the router.

**Travel time against food-ready time.** If the food needs 20 more minutes, a rider 2 minutes away would wait 18 minutes at the counter, earning nothing and unavailable to anyone else. Matching on "when could this rider leave the restaurant with the food" — the larger of travel time and remaining preparation time — lets a slightly farther rider take it and keeps the nearest one for an order that is ready now. The medium practice exercise builds this.

**Batched assignment.** Instead of matching each order the moment it is accepted, collect the orders and free riders of the last few seconds and solve them together, minimising total delay. Greedy one-at-a-time matching can give the nearest rider to the first order even when that rider was the *only* good option for the second. Solving the batch as an assignment problem (for example with the Hungarian algorithm, or a cheaper heuristic) fixes that, at the cost of a few seconds' delay and much more complex code.

**Offer and wait versus broadcast.** Assignment can be an *offer* that the rider accepts within, say, 20 seconds — a short lease that returns the rider and the order to the pool if it times out. Or the order can be shown to several nearby riders and the first to accept wins, which is fast but makes riders race and can feel unfair. The demo assumes the rider accepts and models refusal with `decline`.

| Policy | Matching latency | Match quality | Cost and complexity | Fairness to riders | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Nearest by distance | Microseconds | Fair; ignores roads | Lowest | Nearest riders get most work | Nothing external to fail | Interviews, small cities, first version |
| Nearest by travel time | Routing call per candidate | Good | Routing service and cache | Same as above | Fall back to distance if routing is down | Cities with rivers, one-way systems, traffic |
| Travel time vs food-ready time | Same as above | Better; fewer idle waits | Needs prep-time estimates | Better; spreads work | Bad prep estimates mean early or late riders | Busy restaurants with long prep times |
| Batched (every few seconds) | Adds the batch window | Best overall | High: optimisation code | Can include fairness in the objective | A slow solver delays everyone; fall back to greedy | High volume where small gains add up |
| Broadcast, first to accept | Seconds (human response) | Depends on who is fastest | Low | Rewards fast tappers | Many riders tap at once; needs an atomic claim | Low rider density, when any rider will do |

Every row still ends in the same atomic step: claim the chosen rider with a check-and-set, and move to the next candidate if the claim fails. The strategy decides *whom to try*; `tryAssign` decides *who gets it*.

```quiz
Q: A restaurant's food needs 20 more minutes. Rider A is 2 minutes away and has been idle for 2 minutes; rider B is 8 minutes away and has been idle for 25 minutes. Using "when could the rider leave with the food" as the score, with longer idle time as the tie-break, whom should the system pick?
- [ ] Rider A, because nearest is always best
- [x] Rider B, because both could leave at minute 20, and B has been waiting longer
- [ ] Neither; wait until the food is ready before assigning anyone
- [ ] Rider A, because B might decline
> Each rider's score is the larger of travel time and remaining prep time: max(2, 20) = 20 for A and max(8, 20) = 20 for B. The food sets the pace, so the tie-break decides, and B has been idle longer. A stays free for an order that is ready now. Waiting until the food is ready to start looking adds the rider's whole travel time to the customer's wait.
```

## Concurrency: where two things happen at once

A real ordering service handles many requests in parallel: restaurants tapping "accept", riders tapping "delivered", customers cancelling, the timeout job and the dispatcher all at once. Five races matter, and the design handles each.

**Two orders claim the same rider.** Two dispatches rank the same free rider first. Without an atomic claim, both see `AVAILABLE`, both write their order ID, and one order believes it has a rider who is actually carrying the other's food.

| Step | Dispatch for O7 | Dispatch for O8 | Rider ravi |
|---|---|---|---|
| 1 | ranks ravi first | | AVAILABLE |
| 2 | | ranks ravi first | AVAILABLE |
| 3 | `tryAssign(O7)` succeeds | | ON_DELIVERY, O7 |
| 4 | | `tryAssign(O8)` sees ON_DELIVERY, returns false | ON_DELIVERY, O7 |
| 5 | done | tries next candidate | |

The fix is `tryAssign`: check and claim under the rider's lock. Across several servers sharing a database, the same claim is a conditional update:

```sql
UPDATE rider
SET    status = 'ON_DELIVERY', order_id = $1, assigned_at = now()
WHERE  id = $2 AND status = 'AVAILABLE';
-- 1 row: this order has the rider. 0 rows: someone else won; try the next candidate.
```

**Cancel races with dispatch.** The customer cancels while dispatch is claiming a rider. If dispatch claimed the rider *after* the cancel had already freed "the order's rider" (none yet), the rider would be stuck on a cancelled order forever. The design prevents this by doing the claim inside the order's lock and re-checking that the order is still live, and by `cancel` changing the status under the same lock *before* it reads the assigned rider. Whichever runs first, the other sees its effect.

**The restaurant accepts as the timeout fires.** Both call `moveTo` on the same `PLACED` order. `moveTo` is synchronized, so one succeeds and the other gets "cannot go ACCEPTED → CANCELLED" (or the reverse). The timeout job ignores its loss; a restaurant that loses sees a clear error on its tablet.

**Two identical "Place order" requests.** A double tap or a network retry. The idempotency key map returns the first order to both. Across servers, a unique index on the key in the orders table does the same job (see [[c12-idempotency-keys]]).

**A rider frees up at the moment an order joins the queue.** The order found nobody; before it is added to the waiting queue, a rider finishes and the service retries an empty queue. The order then waits even though a rider is free. The periodic `retryWaiting` call closes the gap within seconds; a stricter fix takes the queue's lock around both "found nobody, enqueue" and "rider free, drain".

> [!IMPORTANT] Lock order is part of the design
> `dispatch` holds an order's lock while claiming a rider. If any other code path held a rider's lock while waiting for an order's lock, two threads could each hold one and wait forever. The rule "order first, then rider, never the reverse" is what keeps the two-lock design deadlock-free; write it down where the next engineer will see it.

```quiz
Q: A customer cancels order O5 at the same moment the dispatcher is assigning it a rider. Which outcome does this design guarantee?
- [ ] The cancel always wins because cancellations have priority
- [ ] The rider may stay assigned to the cancelled order until the nightly cleanup
- [x] Whichever takes the order's lock first wins; if dispatch was first, cancel sees the rider and frees them, and if cancel was first, dispatch sees a dead order and assigns nobody
- [ ] Both operations fail and the customer must try again
> `dispatch` claims the rider inside the order's lock after checking that the order is still `ACCEPTED` or `READY`, and `cancel` changes the status under that same lock before reading the assigned rider. The lock serialises them, and each one's check sees the other's result, so no rider is left attached to a cancelled order and no cleanup job is needed.
```

## Failure walkthroughs: when a party goes silent

**The restaurant never answers.** The order sits in `PLACED`. After ten minutes the scheduled job cancels it; the listener tells the customer; payment is refunded. If the restaurant accepts at the last moment, exactly one of accept and cancel succeeds. Repeated timeouts for one restaurant are a signal to mark it temporarily closed so new customers cannot order from it.

**A rider declines.** The rider is freed and remembered in `declinedBy`. Older waiting orders get first claim on the freed rider; then this order is dispatched to the next candidate, or waits. Many declines for one order (an unattractive trip) is a signal to raise the rider's pay for it or widen the radius.

**A rider's phone goes offline before pickup.** The rider app sends a location heartbeat every few seconds. If heartbeats stop for longer than a threshold, the rider is marked `OFFLINE`, unassigned, and the order re-dispatched — the same steps as a decline, triggered by a missing heartbeat instead of a tap (see [[d6-heartbeats-leases]]). After pickup, the food is physically with that rider, so the system cannot reassign it; it alerts support and tells the customer the truth.

**No rider is free.** The order waits in the queue, the customer sees "looking for a rider", and the queue is retried whenever a rider frees up or logs in, and every few seconds. Waiting too long (say 15 minutes after the food is ready) should escalate: widen the radius, offer a bonus, or cancel and refund.

**The ordering service crashes.** In this in-memory demo, everything is lost. In production, orders and rider statuses live in a database, and the waiting queue is not a separate structure at all: it is the query "orders that are ACCEPTED or READY with no rider". After a restart, the periodic retry finds them again. Notifications are written to an **outbox** table in the same transaction as the status change and sent afterwards, so a crash cannot lose a notification or send one for a change that was rolled back (see [[d4-outbox-cdc]]).

**The notification service is down.** Listeners must not block the order flow: a status change succeeds even if the push notification fails. With the outbox, the message is retried until the notification service recovers.

**Payment capture fails after delivery** (when payment is authorised at order time and captured on delivery). The food is already delivered, so the order stays `DELIVERED` and the payment is retried and, if it keeps failing, sent to collections or written off. This is why many services capture payment when the order is placed and refund on cancellation instead.

## Payment in brief

Taking payment is a separate service in any real system, and the LLD interview usually accepts a clear boundary rather than code. Two models exist. **Charge at placement, refund on cancel or rejection**: simple, and the restaurant only starts cooking a paid order. **Authorise at placement, capture on delivery**: the customer is charged only for what arrives, at the cost of the capture-failure case above. Either way the payment request carries an idempotency key derived from the order, and a cancelled or rejected order triggers a refund through the same idempotent path. Cash on delivery adds a different problem — the rider carries money — and is usually modelled as a payment method on the order. The full treatment is in [[d10-payments]].

## Extending the design

**Batching two orders per rider.** Two orders from the same restaurant to nearby drop-offs can share a rider. The rider gains a capacity and a list of current orders instead of one; `tryAssign` succeeds while the rider has spare capacity *and* the new order fits the current route (same restaurant, small detour); the matching strategy prefers riders already heading to that restaurant. The order lifecycle does not change. See the hard practice exercise.

**Scheduled orders.** "Deliver at 13:00." The order is placed now and stays `SCHEDULED` (a new status before `PLACED`) until a job releases it to the restaurant at 13:00 minus the expected prep and travel time. One new status, one new job; dispatch is untouched.

**Live tracking.** Riders send locations every few seconds; the customer's app shows the rider moving. Location updates are a high-volume stream, so they go to a fast store holding only the latest position per rider, not into the orders database. The tracking screen subscribes to the rider's position for the duration of the order — another Observer, fed from a different source.

**Multi-restaurant carts.** One customer order becomes several restaurant orders, each with its own lifecycle and possibly its own rider, grouped under a parent. Remove the "one restaurant" check in `Cart`, split at placement, and decide what "cancel" means when one restaurant has already cooked.

**Ratings, tips and coupons.** Ratings attach to a delivered order. A tip is added to the rider's payout after delivery. Coupons change the order total at placement, as a policy applied alongside the fee policy, and are recorded on the order so refunds use the right amount.

**Surge delivery fees.** A `DeliveryFeePolicy` decorator that multiplies the base fee by a factor that depends on waiting orders per free rider in the area. The order records the fee it was charged, as it already does.

## Estimating the load

LLD answers rarely need numbers, but one estimate explains why rider locations are kept apart from orders.

```quiz
Q: At the evening peak a city has 60,000 riders online, each sending a location every 4 seconds. Each update is about 100 bytes. Roughly how many updates per second arrive, and how much memory does "latest position per rider" need?
- [ ] 240,000 updates per second; 6 GB
- [x] 15,000 updates per second; about 6 MB
- [ ] 1,500 updates per second; about 600 KB
- [ ] 15,000 updates per second; about 21 GB per day, which must all be kept in memory
> Updates per second = 60,000 ÷ 4 = 15,000. The latest position for each rider is 60,000 × 100 B = 6 MB, small enough for one in-memory store. Writing 15,000 rows a second into the orders database would make it the bottleneck for no benefit, because each update replaces the previous one. Keeping every point for a day (15,000 × 100 B × 86,400 s ≈ 130 GB at a constant peak rate) is a separate, append-only analytics concern, not something dispatch needs in memory. The numbers are assumptions; real fleets vary by city.
```

## In real systems

Production delivery platforms split this design into services, but the boundaries follow the same classes. An **order service** owns the lifecycle in a relational database, with each transition a conditional update such as `UPDATE orders SET status = 'ACCEPTED' WHERE id = $1 AND status = 'PLACED'`, so concurrent changes resolve in the database. A **dispatch service** consumes "order accepted" events and holds rider state, often in an in-memory store with a geospatial index for "riders within 3 km" (see [[d10-uber-location-index]]). A **location service** ingests rider heartbeats. A **notification service** reads the outbox.

Matching is where most of the engineering effort goes: travel-time models, preparation-time predictions per restaurant and dish, batching, and fairness rules for riders. The class boundary in this lesson — a strategy that ranks, an atomic claim that decides — survives all of that, because the matching logic changes weekly and the claim rule never does.

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Lifecycle | Enum with a transition table | State pattern, one class per status | States with very different behaviour per action |
| Rider assignment | Separate field, changes independently | A status such as `ASSIGNED` or `OUT_FOR_DELIVERY` at assignment | Never: it couples kitchen progress to rider churn |
| When to dispatch | On accept | On ready | Very short prep times, where early riders only wait |
| Matching | Nearest within radius, ranked list | Travel time, food-ready aware, batched | Production: see the matching table |
| Rider claim | `synchronized` check-and-set | Conditional `UPDATE`; Redis key per rider with a short TTL for offers | Several servers; offer/accept flows |
| Prices on order | Copied into order lines | Reference the live menu item | Never for a committed order |
| Notifications | Observer listeners | Direct calls from each method | A prototype with one consumer |
| Waiting orders | In-memory queue plus periodic retry | Database query "live orders without a rider" | Any system that must survive a restart |

## Common mistakes

**One `Order` class that is also the cart.** Mixing draft and commitment leads to orders whose prices change after placement and carts that "reserve" sold-out items. Keep them separate and copy prices at placement.

**Assignment as a status.** Setting "out for delivery" when a rider is assigned makes a decline or reassignment move the order backwards through its lifecycle, and lies to the customer about where the food is.

**No guarded transitions.** Setting `order.status = DELIVERED` directly from anywhere lets a delivered order be cancelled or a rejected order be picked up. Route every change through one method that checks the legal moves.

**Check-then-claim on riders.** Asking "is ravi free?" and then assigning in a separate step gives one rider two orders under load. The check and the claim must be one step.

**Forgetting declines.** Re-dispatching a declined order to the same nearest rider loops forever. Remember who declined.

**No timeouts.** An order waiting on a restaurant or a rider with no deadline waits forever. Every waiting state needs a deadline and an action when it passes.

**Jumping to microservices.** Drawing Kafka, ten services and a geospatial cluster in the first five minutes of an LLD interview skips the classes the interviewer asked for. Start with the domain; mention the services at the end.

> [!MISTAKE] "Assign the nearest driver" with no claim and no fallback
> Interviewers follow up with: two orders want the same rider; the nearest rider declines; nobody is within range. A strong answer has a ranked list, an atomic claim with fall-through to the next candidate, a memory of declines, and a waiting queue retried when riders free up.

## Interview perspective

A 45-minute session typically runs: about 5 minutes on requirements (ask about one restaurant per order, restaurant confirmation, rider decline and cancellation rules), 10 on entities, the class diagram and the order state diagram, 15 on code for `placeOrder`, the guarded transition and dispatch, and 10–15 on concurrency, failures and extensions.

> [!INTERVIEW] What a strong answer sounds like
> "The order is a state machine — placed, accepted, ready, picked up, delivered, plus rejected and cancelled — and every change goes through one guarded transition. Rider assignment is separate from status: dispatch starts when the restaurant accepts, a strategy ranks free riders near the restaurant, and I claim them with an atomic check-and-set, falling through to the next if I lose the race. Declined orders remember the rider; orders with nobody free wait and are retried when a rider frees up. Every waiting state has a timeout."

Questions to expect, and what a strong answer covers:

- **What are the main classes?** Restaurant, MenuItem, Cart, Order, OrderLine, DeliveryAgent, a matching strategy, a fee policy, listeners, and the order service. Strong answers separate cart from order and explain the price copy.
- **Draw the order lifecycle.** Seven moves, three final states; who triggers each; why assignment is not a state.
- **How do you assign a rider?** Ranked candidates, atomic claim, decline handling, waiting queue. Follow-ups: travel time versus distance; food-ready time; batching.
- **Two orders want the same rider?** Check-and-set on the rider, in memory or as a conditional `UPDATE`.
- **The restaurant does not respond?** Timeout job cancels, guarded against a last-moment accept.
- **The customer cancels?** Legal before `READY`; frees the rider; refunds. Follow-up: cancellation fee after acceptance (a policy).
- **Item sold out after it went into the cart?** Re-validate at placement; for limited stock, decrement a counter with a conditional update.
- **Duplicate "Place order"?** Idempotency key; unique index in the database.
- **How would you test it?** Manual clock for timeouts, the transition table as a unit test, a concurrent dispatch test asserting no rider is assigned twice.

Mistakes that cost candidates: no state machine, assignment as a status, no atomic rider claim, no answer for "nobody accepts", and an architecture diagram instead of classes.

## Practice

### Easy: a cancellation fee after acceptance

Customers may cancel free of charge while the order is `PLACED`. After the restaurant has accepted, a cancellation costs 50 percent of the item total (the delivery fee is always refunded). Add a policy for this and make `cancel` return the refund amount. Where does the rule live?

> [!HINT] Hint
> The rule depends on the status at the moment of cancellation and on the order's totals. Make `moveTo` give you that status, then ask a small policy object.

**Solution.** Add an interface `CancellationPolicy { long refundCents(Order o, OrderStatus statusWhenCancelled); }` and an implementation:

```java
record HalfAfterAccept() implements CancellationPolicy {
    public long refundCents(Order o, OrderStatus was) {
        long items = was == OrderStatus.PLACED ? o.itemsCents : o.itemsCents / 2;
        return items + o.feeCents;            // the delivery fee is always returned
    }
}
```

Inject it into `OrderService` like the fee policy. In `cancel`, keep the value `moveTo` returns — `OrderStatus was = o.moveTo(OrderStatus.CANCELLED);` — notify listeners with it, and return `cancellationPolicy.refundCents(o, was)`. The rule lives in the policy because it is a business decision that will change (a fixed fee, free cancellation for subscribers), while `OrderService` only knows *that* a refund is computed. Using the status returned by `moveTo`, rather than reading it before the call, matters: the status read and the change happen under one lock, so a restaurant accepting at the same instant cannot make the customer pay the wrong amount.

### Medium: match on when the rider can leave with the food

Write a ranking that scores each rider by the time at which they could leave the restaurant with the food — the larger of their travel time and the remaining preparation time — breaking ties by longest idle time and then by ID. Show how the ranking changes when the food needs 0, 10 and 20 more minutes.

> [!HINT] Hint
> Arriving early does not make the food come out sooner. Compute travel minutes from distance and speed, take `Math.max` with the remaining prep time, and chain comparators for the tie-breaks.

**Solution.**

```java title="EtaMatching.java"
import java.util.Comparator;
import java.util.List;

public class EtaMatching {

    record Rider(String id, double kmToRestaurant, int idleMinutes) {}

    /** Minutes until the rider could leave the restaurant with the food. */
    static double readyToLeave(Rider r, double prepMinutesLeft, double kmPerMinute) {
        double travel = r.kmToRestaurant() / kmPerMinute;
        return Math.max(travel, prepMinutesLeft);    // arriving early only means waiting
    }

    static List<Rider> rank(List<Rider> riders, double prepMinutesLeft, double kmPerMinute) {
        return riders.stream()
            .sorted(Comparator
                .comparingDouble((Rider r) -> readyToLeave(r, prepMinutesLeft, kmPerMinute))
                .thenComparing(Comparator.comparingInt(Rider::idleMinutes).reversed())
                .thenComparing(Rider::id))
            .toList();
    }

    public static void main(String[] args) {
        List<Rider> riders = List.of(
            new Rider("ravi", 0.5, 2),
            new Rider("meera", 2.0, 25),
            new Rider("sam", 4.5, 40));
        double speed = 0.25;                          // 15 km/h in city traffic
        for (double prep : new double[] {0, 10, 20}) {
            StringBuilder sb = new StringBuilder("prep " + (int) prep + " min: ");
            for (Rider r : rank(riders, prep, speed))
                sb.append(r.id()).append('(').append((int) readyToLeave(r, prep, speed))
                  .append(") ");
            System.out.println(sb.toString().trim());
        }
    }
}
```

```output
prep 0 min: ravi(2) meera(8) sam(18)
prep 10 min: meera(10) ravi(10) sam(18)
prep 20 min: sam(20) meera(20) ravi(20)
```

With the food ready now, distance decides: Ravi leaves in 2 minutes. With 10 minutes of prep left, Ravi and Meera can both leave at minute 10, and Meera wins the tie because she has been idle 25 minutes against Ravi's 2. With 20 minutes left, all three tie at minute 20 and Sam, idle longest, gets the order — keeping the two nearer riders free for orders that are ready sooner. To plug this into the lesson's design, implement `AgentMatchingStrategy` with this comparator, give `DeliveryAgent` an `idleSince` instant set in `free()`, and give `Order` an estimated ready time from the restaurant.

### Hard: let a rider carry two orders from the same restaurant

Allow a rider to carry up to two orders at once, but only if both come from the same restaurant and the second order's drop-off is within 2 km of the first's. Describe the changes to `DeliveryAgent`, the matching strategy and `deliver`, and explain what must stay atomic.

> [!HINT] Hint
> Replace the rider's single order ID with a small list and a capacity. The atomic step is no longer "available → busy" but "has room and the new order fits the current trip → add it". Delivering one order should not make the rider look free while they still carry the other.

**Solution.** `DeliveryAgent` replaces `status` and `orderId` with a list of order IDs, a capacity, and a few facts about the current trip. The claim stays one synchronized method that checks the whole condition and adds in the same step:

```java
private final List<String> orderIds = new ArrayList<>();
private final int capacity = 2;
private Restaurant tripRestaurant;      // restaurant of the first order on this trip
private Location firstDropOff;
private boolean tripStarted;            // true once the rider has collected food

synchronized boolean tryAssign(Order o) {
    if (orderIds.size() >= capacity) return false;
    if (orderIds.isEmpty()) {
        tripRestaurant = o.restaurant;
        firstDropOff = o.dropOff;
        tripStarted = false;
    } else if (tripStarted
            || tripRestaurant != o.restaurant
            || firstDropOff.kmTo(o.dropOff) > 2.0) {
        return false;
    }
    orderIds.add(o.id);
    return true;
}

synchronized void startTrip() { tripStarted = true; }       // called from pickUp
synchronized boolean hasRoom() { return orderIds.size() < capacity && !tripStarted; }

synchronized void finish(String orderId) {                  // called from deliver
    orderIds.remove(orderId);
    if (orderIds.isEmpty()) tripStarted = false;
}
```

The matching strategy filters on `hasRoom()` instead of `AVAILABLE`, and ranks riders whose trip is already at this restaurant first, because adding to their trip costs almost nothing. `pickUp` calls `startTrip()` so no third order is added once the rider has left; `deliver` calls `finish(orderId)` instead of `free()`, and retries the waiting queue only if the rider has room again.

Two details carry the correctness. First, everything `tryAssign` needs is a field of the rider, so it never takes an order's lock while holding the rider's — reading `first.status()` from inside the rider's lock would reverse the "order, then rider" rule and open the door to deadlock. Second, the fit test and the add are one atomic step: checking capacity, restaurant and detour in one call and adding in another would let two orders both see the one free slot. The order lifecycle itself does not change at all, which is the sign that assignment was rightly kept out of it.

## Quick revision {#quick-revision}

- Entities: Restaurant, MenuItem, Cart, Order, OrderLine, DeliveryAgent, Location; interfaces AgentMatchingStrategy, DeliveryFeePolicy, OrderListener; OrderService facade.
- Cart is a draft; Order is a commitment with prices copied into lines at placement. Re-validate items at checkout.
- Lifecycle: PLACED → ACCEPTED / REJECTED / CANCELLED; ACCEPTED → READY / CANCELLED; READY → PICKED_UP → DELIVERED. Seven moves, three final states, one guarded `moveTo`.
- Rider assignment is a separate field, not a status. Dispatch starts on accept so the rider travels while the food cooks.
- Matching: strategy returns ranked candidates; the service claims with an atomic check-and-set and falls through on failure. Remember declines; queue orders with no rider and retry when riders free up plus periodically.
- Locks: order then rider, never the reverse. Dispatch re-checks that the order is live under its lock; cancel changes status before reading the rider.
- Across servers: `UPDATE rider SET ... WHERE id = ? AND status = 'AVAILABLE'`; conditional status updates on orders; unique index on the idempotency key.
- Timeouts on every wait: restaurant acceptance, rider offer, no rider found, missing heartbeats.
- Policies: fee per started km; cancellation refund by status; surge as a decorator. Notifications through Observer plus an outbox.
- Matching options: distance, travel time, travel vs food-ready time, batched, broadcast.

## Key takeaways {#key-takeaways}

- Food delivery is one order handed between three independent parties, and a guarded state machine is what keeps everyone agreeing on where it is.
- Keep independent facts in independent fields: the order's lifecycle and its current rider change for different reasons.
- A rider is a shared resource; giving one to exactly one order needs an atomic claim, and a ranked list lets a losing dispatch move on immediately.
- Every state that waits on a person — restaurant, rider, customer — needs a deadline and an action when it passes.
- Matching rules change constantly, so they sit behind a strategy, while the claim rule underneath never changes.
- Copy prices into the order at placement and re-validate the cart then; a cart promises nothing.
