---
summary: Movie ticket booking is the low-level design problem about one thing above all — two people must never get the same seat. You will model shows, seats and bookings in Java, build a seat hold that expires on its own, survive slow and failed payments, and learn the locking options an interviewer expects you to compare.
difficulty: intermediate
minutes: 70
objectives:
  - Separate a screen's physical seats from each show's seat inventory, and explain why the per-show seat is the object two customers compete for
  - Implement an all-or-nothing seat hold with an expiry deadline that needs no background job to be correct
  - Design the confirm step so a slow, declined, retried or late payment never double-books a seat or keeps money without a ticket
  - Compare a per-show lock, per-seat locks, a conditional SQL update, row locks and a Redis key with a time-to-live on latency, safety, cost and failure behaviour
  - Extend the design for group seating, pricing rules, refunds and anti-hoarding limits, and say which classes change
---

## Introduction

A cinema sells a fixed number of seats for each screening, and many people shop for them at the same moment. Picking seats is slow: people compare rows, ask a friend, type card details. If the system only checked availability at the moment of payment, two people could spend three minutes choosing the same pair of seats and one of them would be told "sorry, gone" after entering a card number. If it reserved seats the instant they were clicked and kept them forever, anyone could block a whole show by clicking and walking away. The design problem is to give each shopper a **short, exclusive, expiring claim** on their seats, then turn that claim into a paid booking — while thousands of other shoppers do the same thing at once.

An everyday analogy: you pick a jacket in a shop and ask the assistant to keep it behind the counter while you fetch your wallet. The assistant writes your name and "until 3:10" on a tag. Nobody else can buy that jacket before 3:10. If you are back in time, you pay and take it; if not, the jacket goes back on the rail. The analogy stops working in one place that matters: a shop assistant handles one customer at a time, while a booking system serves many customers in parallel, so "check the tag, then write your name" must happen as one indivisible step or two customers can both see a blank tag.

This lesson is the **low-level design** (LLD) version of the problem, often asked as "design BookMyShow" or "design a movie ticket booking system". You will design the classes inside one booking service and write them in Java. The same problem at the scale of a national ticketing site — millions of users, search, a virtual waiting room for a concert going on sale — is the high-level design (HLD) problem [[d10-ticket-booking]]. The split between the two levels is explained in [[d4-hld-vs-lld]].

The method is the one from [[d3-parking-lot]]: clarify requirements, find entities, assign responsibilities, walk the flows, code the core, then extend. What is new here is that the hardest part is not the class diagram. It is **time and concurrency**: seats change hands while a customer is still deciding, and a payment can take longer than the hold it was meant to finish.

## Before you start

- **The LLD method** — requirements, entities, responsibilities, flows, code. [[d3-parking-lot]] teaches it step by step.
- **Strategy, Decorator and Facade** — pricing and refunds are strategies, a surcharge wraps another price as a decorator, and the booking service is a facade. See [[d2-strategy]], [[d2-decorator]] and [[d2-facade]].
- **`synchronized` and check-then-act races** — you need to know what a monitor lock guarantees. See [[c3-synchronized]] and [[c3-thread-safety]].
- **Row locks and optimistic locking in a database** — used in the section on running this across several servers. See [[c7-row-locks]], [[c8-pessimistic-locking]] and [[c8-optimistic-locking]].
- **Idempotency** — a retried payment or confirmation must not charge twice. See [[c12-idempotency-keys]].

## The intuition: a seat is a promise with a deadline

Every seat in every show is always in one of three states: **available**, **held** for a particular shopper until a particular time, or **booked** after payment. Most of the design falls out of taking those three states seriously.

A hold is a promise that expires. That single sentence answers several questions before any code is written. A hold needs an owner (whose promise is it?) and a deadline (when does it end?). When the deadline passes, the seat must behave as available again even if nothing has run to clean it up — otherwise a crashed cleanup job silently stops ticket sales. And confirming a booking must check that the promise is still valid *at the moment of booking*, not at the moment the customer pressed "Pay", because the payment itself takes time.

The second idea is that **the thing two customers fight over must exist as a concrete object**. "Seat A5 in Screen 2" is not it: that seat exists once but is sold again for every show. "Seat A5 for the 19:30 show of *Arrival*" is the contested object. Giving it a class (and later a database row) of its own is what makes correct locking possible, because you can only lock something that exists.

## Step 1: Clarify the requirements

An interviewer who says "design a movie booking system" usually has the seat-selection flow in mind, not cinema administration. Use the first minutes to agree what is in scope.

| Question | Assumed answer for this lesson | Why it matters to the design |
|---|---|---|
| One cinema or a chain? | A chain; each cinema has screens; each show runs on one screen | `Cinema` → `Screen` → `Seat` hierarchy, `Show` refers to a screen |
| Do customers pick exact seats? | Yes, from a seat map | Inventory is per seat, not a counter |
| Seat types and prices? | Regular and premium; evening shows cost more | Pricing must be a replaceable policy |
| How long can seats be held? | 10 minutes | Holds carry a deadline |
| Maximum seats per booking? | 6 | Stops one person blocking a row |
| Payment? | Card via an external payment gateway | Payment can fail, be slow or be retried |
| Cancellation? | Allowed; refund depends on how close to the start | Refund policy is replaceable |
| Search, reviews, recommendations, food orders? | Out of scope; mention as extensions | Keeps the core small |

**Functional requirements**: list shows, show a seat map, hold up to six seats, confirm a hold by paying, cancel a booking with a refund, and release holds that are not paid in time.

**Non-functional requirements**: no seat is ever booked twice (correctness beats availability here — a customer can retry a failed request, but a double-booked seat is a real-world argument at the cinema door); a confirmation that is retried must not charge twice; holds must expire even if a background job is down; and pricing and refund rules must change without editing the booking logic. The general treatment of both kinds of requirement is in [[d4-functional-requirements]] and [[d4-non-functional-requirements]].

## Step 2: Entities and relationships

Underline the nouns: *cinema, screen, seat, movie, show, seat map, hold, booking, payment, refund, customer*. Each becomes a class only if it has data or behaviour of its own.

- **Movie** — title and running time. Pure data.
- **Cinema** and **Screen** — a cinema has screens; a screen has a fixed layout of seats. The layout rarely changes.
- **Seat** — a physical seat in a screen: an ID such as `A5` and a type (regular, premium). It never changes per show.
- **Show** — one screening: a movie on a screen at a start time. It owns the per-show seat inventory and the lock that protects it.
- **ShowSeat** — one seat *for one show*, with its status, and the hold or booking that owns it. This is the contested object.
- **SeatHold** — a customer's temporary claim on a set of show seats, with an amount to pay.
- **Booking** — the paid result: customer, show, seats, amount, payment reference, status (confirmed or cancelled).
- **PricingStrategy**, **RefundPolicy** and **PaymentGateway** — interfaces for the parts that change or live outside the system.
- **BookingService** — the facade clients call.

### Seat versus ShowSeat

The most common modelling mistake in this problem is giving `Seat` a `status` field. A seat in Screen 1 is shown five times a day; if the seat object itself is "booked", which show is it booked for? The fix mirrors the title-versus-copy split in [[d3-library]]: the **screen's seat** is permanent layout, and each show gets its own **show seat** for every physical seat, created when the show is scheduled. A 250-seat screen with five shows a day creates 1,250 show seats a day.

This split has a deeper benefit that becomes clear in the database section. Because a row exists for every (show, seat) pair *before* anyone tries to book it, "is A5 free for this show, and if so, mark it mine" can be a single conditional update on one existing row. The alternative — store only bookings, and check that no existing booking overlaps before inserting one — asks the database to guarantee the absence of a row, which is the harder problem databases call a **phantom**. Creating the rows up front turns that absence into a concrete row you can lock; database texts call this *materializing the conflict*.

```mermaid title="Classes of the booking service"
classDiagram
  class BookingService {
    +holdSeats(user, showId, seatIds) SeatHold
    +confirm(holdId, cardToken) Booking
    +cancel(bookingId) long
    +releaseExpiredHolds() int
  }
  class Show {
    +id: String
    +start: Instant
    +hold(seatIds, holdId, now, until)
    +extend(seatIds, holdId, now, until) boolean
    +book(seatIds, holdId, bookingId, now) boolean
  }
  class ShowSeat {
    +status: SeatStatus
    +holdId: String
    +holdExpiresAt: Instant
    +claimable(now) boolean
  }
  class Screen {
    <<record>>
    +name: String
  }
  class Seat {
    <<record>>
    +id: String
    +type: SeatType
  }
  class SeatHold {
    +id: String
    +amountCents: long
  }
  class Booking {
    +id: String
    +status: BookingStatus
  }
  class PricingStrategy {
    <<interface>>
  }
  class RefundPolicy {
    <<interface>>
  }
  class PaymentGateway {
    <<interface>>
  }
  BookingService --> Show : manages
  BookingService --> PricingStrategy
  BookingService --> RefundPolicy
  BookingService --> PaymentGateway
  Show "1" *-- "many" ShowSeat
  ShowSeat --> Seat
  Screen "1" *-- "many" Seat
  SeatHold --> Show
  Booking --> Show
```

What to notice: `ShowSeat` points at a `Seat` but is owned by a `Show`, so the same physical seat appears once in every show. The three interfaces on the right are the parts expected to change (pricing, refunds) or to live outside the system (payment); the service depends on them only through interfaces, so each can be swapped or faked in a test.

### Who owns which responsibility

| Operation | Owner | Reason |
|---|---|---|
| "Is this seat claimable right now?" | `ShowSeat` | It knows its status and its hold's deadline |
| "Hold these four seats, all or none" | `Show` | It owns every seat of the show and the lock over them |
| "How much does this seat cost?" | `PricingStrategy` | Prices change for business reasons |
| "How much do we refund?" | `RefundPolicy` | Same: a business rule, not booking logic |
| "Take the money" | `PaymentGateway` | An external system behind an interface |
| "Hold, pay, book, cancel" as one workflow | `BookingService` | The only class that sees holds, bookings and payments together |

Notice that the lock lives in `Show`, not in `BookingService`. That choice decides how much the system can do in parallel: two customers booking *different* shows never wait for each other, because each show has its own monitor.

## Step 3: The life of a show seat

```mermaid title="States of one seat for one show"
stateDiagram-v2
    [*] --> AVAILABLE : show scheduled
    AVAILABLE --> HELD : hold (all seats in request free)
    HELD --> BOOKED : confirm before deadline, payment succeeded
    HELD --> AVAILABLE : deadline passed (lazily, or by sweeper)
    HELD --> HELD : another customer claims a lapsed hold
    BOOKED --> AVAILABLE : booking cancelled
    BOOKED --> [*] : show starts
```

What to notice: there is no arrow from `AVAILABLE` straight to `BOOKED`. Every booking passes through a hold, so the payment always happens while the seat is reserved. The `HELD → HELD` arrow is the subtle one — when a hold's deadline has passed but no cleanup has run, the next customer can claim the seat directly; the old hold's details are overwritten.

A common version of this design relies on a scheduled job that releases expired holds every minute, and treats that job as the expiry mechanism. That design has a gap: if the job is slow, stuck or not deployed, lapsed seats stay unsellable. Here the job is only housekeeping for the seat map. Correctness comes from `claimable(now)`, which treats a lapsed hold as free the moment its deadline passes.

## Step 4: Walk through the main flows

**Holding seats.** The customer selects seats on the map and presses "Continue". The service validates the request (one to six distinct seats, show not started), asks the show to hold them, prices each seat, and returns a hold with its ID and amount. Inside the show, under its lock, every requested seat is checked first; only if all are claimable are any changed. That ordering is what makes the hold **all or nothing**: a family of four never ends up with three seats held and one missing.

**Confirming.** The customer enters card details and presses "Pay". Confirmation has three phases, and the reason for each is the heart of the problem:

1. *Extend the hold.* Under the show's lock, check the hold still owns every seat and push its deadline out by a payment grace period if it would end sooner. A customer who pays at 9 minutes 50 seconds should not lose the seats while the card network is thinking.
2. *Charge the card,* with no show lock held. A card authorisation takes hundreds of milliseconds to several seconds; holding a lock for the whole show during that time would make every other customer of that show wait.
3. *Book or refund.* Under the lock again, check the hold *still* owns every seat and has not lapsed. If so, mark them booked. If not — the payment took longer than even the extended deadline and someone else claimed a seat — refund the payment and tell the customer.

```mermaid title="Hold and confirm, with the lock taken only around seat changes"
sequenceDiagram
    participant C as Customer app
    participant B as BookingService
    participant S as Show (locked briefly)
    participant P as PaymentGateway
    C->>B: holdSeats(alice, S1, [A1, A2])
    B->>S: hold(seats, H1, now, now+10m)
    S-->>B: ok (or "seat taken")
    B-->>C: SeatHold H1, $24.00
    C->>B: confirm(H1, card)
    B->>S: extend(H1 deadline)
    B->>P: charge(key=H1, $24.00)
    P-->>B: paid P1
    B->>S: book(H1 -> B1)
    alt still held by H1
        S-->>B: booked
        B-->>C: Booking B1
    else hold lapsed and seat taken
        S-->>B: refused
        B->>P: refund(P1)
        B-->>C: error, refunded
    end
```

What to notice: the show is locked three separate times, each for microseconds, and never while waiting on the payment gateway. The payment is keyed by the hold ID, so a retried confirmation cannot charge twice.

## The implementation

The complete program is one file, `MovieBookingDemo.java`, shown in six parts. Paste the parts in order and you have a file that compiles and runs on Java 21 — every class is nested inside `public class MovieBookingDemo`, and the closing brace is at the end of part 6.

### Part 1: value types

```java title="MovieBookingDemo.java (part 1)"
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class MovieBookingDemo {
enum SeatType { REGULAR, PREMIUM }
enum SeatStatus { AVAILABLE, HELD, BOOKED }
enum BookingStatus { CONFIRMED, CANCELLED }

record Seat(String id, SeatType type) {}
record Movie(String title, Duration length) {}
record Screen(String name, List<Seat> seats) {}

static final class BookingException extends RuntimeException {
    BookingException(String message) { super(message); }
}
```

Seats, movies and screens never change after creation, so they are **records**: immutable, with `equals`, `hashCode` and `toString` generated (see [[c1-records]]). Seat types and statuses are enums. Subclassing (`PremiumSeat extends Seat`) would add nothing here: premium and regular seats behave identically and differ only in price, which is the pricing strategy's business. One unchecked exception type, `BookingException`, carries every refusal a customer can see.

### Part 2: show seats and the show

```java title="MovieBookingDemo.java (part 2)"
/** One seat of one show: the row that two customers actually compete for. */
static final class ShowSeat {
    final Seat seat;
    SeatStatus status = SeatStatus.AVAILABLE;
    String holdId;              // set while HELD
    Instant holdExpiresAt;      // set while HELD
    String bookingId;           // set while BOOKED

    ShowSeat(Seat seat) { this.seat = seat; }

    /** A lapsed hold counts as free: expiry needs no background job to be correct. */
    boolean claimable(Instant now) {
        return status == SeatStatus.AVAILABLE
            || (status == SeatStatus.HELD && !now.isBefore(holdExpiresAt));
    }

    boolean heldBy(String id, Instant now) {
        return status == SeatStatus.HELD && id.equals(holdId) && now.isBefore(holdExpiresAt);
    }

    void makeAvailable() {
        status = SeatStatus.AVAILABLE;
        holdId = null;
        holdExpiresAt = null;
        bookingId = null;
    }
}

/** A screening. It owns its seat inventory and the lock that protects it. */
static final class Show {
    final String id;
    final Movie movie;
    final Instant start;
    private final Map<String, ShowSeat> seats = new LinkedHashMap<>();

    Show(String id, Movie movie, Screen screen, Instant start) {
        this.id = id;
        this.movie = movie;
        this.start = start;
        for (Seat s : screen.seats()) seats.put(s.id(), new ShowSeat(s));
    }

    SeatType typeOf(String seatId) { return seat(seatId).seat.type(); }

    private ShowSeat seat(String seatId) {
        ShowSeat s = seats.get(seatId);
        if (s == null) throw new BookingException("no seat " + seatId + " in show " + id);
        return s;
    }

    /** All or nothing: check every seat first, then change them all. */
    synchronized void hold(List<String> seatIds, String holdId, Instant now, Instant until) {
        for (String id : seatIds) {
            if (!seat(id).claimable(now)) throw new BookingException("seat " + id + " is taken");
        }
        for (String id : seatIds) {
            ShowSeat s = seat(id);
            s.makeAvailable();               // clears a lapsed hold left behind by someone else
            s.status = SeatStatus.HELD;
            s.holdId = holdId;
            s.holdExpiresAt = until;
        }
    }

    /** Pushes the deadline out (never in), but only if this hold still owns every seat. */
    synchronized boolean extend(List<String> seatIds, String holdId, Instant now, Instant until) {
        for (String id : seatIds) if (!seat(id).heldBy(holdId, now)) return false;
        for (String id : seatIds) {
            ShowSeat s = seat(id);
            if (until.isAfter(s.holdExpiresAt)) s.holdExpiresAt = until;
        }
        return true;
    }

    synchronized boolean book(List<String> seatIds, String holdId, String bookingId, Instant now) {
        for (String id : seatIds) if (!seat(id).heldBy(holdId, now)) return false;
        for (String id : seatIds) {
            ShowSeat s = seat(id);
            s.status = SeatStatus.BOOKED;
            s.bookingId = bookingId;
            s.holdId = null;
            s.holdExpiresAt = null;
        }
        return true;
    }

    synchronized void releaseBooking(List<String> seatIds, String bookingId) {
        for (String id : seatIds) {
            ShowSeat s = seat(id);
            if (s.status == SeatStatus.BOOKED && bookingId.equals(s.bookingId)) s.makeAvailable();
        }
    }

    /** Housekeeping for the seat map; correctness never depends on it running. */
    synchronized int releaseExpired(Instant now) {
        int released = 0;
        for (ShowSeat s : seats.values()) {
            if (s.status == SeatStatus.HELD && !now.isBefore(s.holdExpiresAt)) {
                s.makeAvailable();
                released++;
            }
        }
        return released;
    }

    /** '.' free, 'h' held, 'X' booked; a lapsed hold already shows as free. */
    synchronized String seatMap(Instant now) {
        StringBuilder sb = new StringBuilder();
        char row = 0;
        for (ShowSeat s : seats.values()) {
            char r = s.seat.id().charAt(0);
            if (r != row) {
                if (row != 0) sb.append("  ");
                sb.append(r).append(' ');
                row = r;
            }
            sb.append(s.claimable(now) ? '.' : s.status == SeatStatus.HELD ? 'h' : 'X');
        }
        return sb.toString();
    }
}
```

Read `ShowSeat.claimable` first. A seat is claimable if it is available, *or* if it is held and the clock has reached the hold's deadline. That one line is the expiry mechanism. `heldBy` is the stricter check used when converting a hold to a booking: the seat must be held, by *this* hold, and the deadline must not have passed.

`Show.hold` is written as two loops on purpose. The first loop only checks; it throws on the first unavailable seat before anything has changed. The second loop only writes. If the checks and writes were interleaved in one loop, a request for `[A1, A2]` where `A2` is taken would leave `A1` held by a customer who received an error. The call to `makeAvailable()` before writing clears any leftover fields from a lapsed hold belonging to someone else.

Every method that reads or changes seat state is `synchronized` on the show. That is a **per-show lock**: one show's seats are protected by one monitor. It makes each method's check-and-write a single atomic step for that show, while other shows proceed in parallel. `extend` only ever moves a deadline later. Setting it to "now plus grace" unconditionally would *shorten* the hold of a customer who pays early in their ten minutes — a five-minute grace at minute two would cut three minutes off.

`releaseExpired` is the sweeper. It turns lapsed holds back into `AVAILABLE` so that counts and reports are tidy, but `claimable` already treats those seats as free, so nothing breaks if it never runs. `seatMap` renders the show with `.` for claimable, `h` for held and `X` for booked.

### Part 3: the policies and the payment port

```java title="MovieBookingDemo.java (part 3)"
interface PricingStrategy {
    long priceCents(Show show, SeatType type);
}

/** Base price per seat type. */
record SeatTypePricing(Map<SeatType, Long> cents) implements PricingStrategy {
    public long priceCents(Show show, SeatType type) { return cents.get(type); }
}

/** Decorator: adds a percentage to any pricing for shows starting at or after 18:00. */
record EveningSurcharge(PricingStrategy inner, ZoneId zone, int percent)
        implements PricingStrategy {
    public long priceCents(Show show, SeatType type) {
        long base = inner.priceCents(show, type);
        boolean evening = show.start.atZone(zone).getHour() >= 18;
        return evening ? base + base * percent / 100 : base;
    }
}

interface RefundPolicy {
    int refundPercent(Duration beforeStart);
}

/** 100% a day or more ahead, 50% two hours or more ahead, nothing after that. */
static final class TieredRefundPolicy implements RefundPolicy {
    public int refundPercent(Duration beforeStart) {
        if (beforeStart.compareTo(Duration.ofHours(24)) >= 0) return 100;
        if (beforeStart.compareTo(Duration.ofHours(2)) >= 0) return 50;
        return 0;
    }
}

record PaymentResult(boolean success, String paymentId) {}

interface PaymentGateway {
    /** Charging twice with the same key must not take the money twice. */
    PaymentResult charge(String idempotencyKey, long cents, String cardToken);
    void refund(String paymentId, long cents);
}
```

Pricing is a **Strategy**: the service asks "what does this seat cost for this show?" and does not care how the answer is produced (see [[d2-strategy]]). `EveningSurcharge` is a **Decorator**: it implements the same interface, wraps another pricing strategy, and adds 20 percent for shows starting at 18:00 or later in the cinema's time zone (see [[d2-decorator]]). Stacking a weekend surcharge or a student discount means wrapping again, with no change to `SeatTypePricing` or to the service. Note the time zone parameter: "evening" is a local-time idea, and a cinema in Mumbai and one in London disagree about what 18:00 UTC means.

`TieredRefundPolicy` is a pure function of "how long before the show starts". Pure functions are the easiest code to test, which is why the clock is read in the service and the duration is passed in.

`PaymentGateway` is a **port**: an interface the core defines and an adapter implements for a real provider (see [[d2-adapter]]). Its contract says the same idempotency key must never take money twice. Real card processors offer exactly this — the client sends an idempotency key with the request and the provider returns the stored result for a repeat — but check your provider's documentation for how long it remembers keys and what it does with a repeated key and a different amount.

### Part 4: holds, bookings and the booking service

```java title="MovieBookingDemo.java (part 4)"
static final class SeatHold {
    final String id, userId;
    final Show show;
    final List<String> seatIds;
    final long amountCents;

    SeatHold(String id, String userId, Show show, List<String> seatIds, long amountCents) {
        this.id = id;
        this.userId = userId;
        this.show = show;
        this.seatIds = seatIds;
        this.amountCents = amountCents;
    }
}

static final class Booking {
    final String id, userId, paymentId;
    final Show show;
    final List<String> seatIds;
    final long amountCents;
    BookingStatus status = BookingStatus.CONFIRMED;

    Booking(String id, SeatHold h, String paymentId) {
        this.id = id;
        this.userId = h.userId;
        this.show = h.show;
        this.seatIds = h.seatIds;
        this.amountCents = h.amountCents;
        this.paymentId = paymentId;
    }

    public String toString() {
        return id + " " + userId + " " + show.movie.title() + " " + seatIds + " "
            + money(amountCents) + " " + status;
    }
}

/** The facade clients call: holds, payment, confirmation, cancellation. */
static final class BookingService {
    private final Map<String, Show> shows = new ConcurrentHashMap<>();
    private final Map<String, SeatHold> holds = new ConcurrentHashMap<>();
    private final Map<String, Booking> bookingByHold = new ConcurrentHashMap<>();
    private final Map<String, Booking> bookings = new ConcurrentHashMap<>();
    private final AtomicLong holdSeq = new AtomicLong(), bookingSeq = new AtomicLong();
    private final PricingStrategy pricing;
    private final RefundPolicy refunds;
    private final PaymentGateway gateway;
    private final Clock clock;
    private final Duration holdTtl, paymentGrace;
    private final int maxSeats;

    BookingService(PricingStrategy pricing, RefundPolicy refunds, PaymentGateway gateway,
                   Clock clock, Duration holdTtl, Duration paymentGrace, int maxSeats) {
        this.pricing = pricing;
        this.refunds = refunds;
        this.gateway = gateway;
        this.clock = clock;
        this.holdTtl = holdTtl;
        this.paymentGrace = paymentGrace;
        this.maxSeats = maxSeats;
    }

    void addShow(Show show) { shows.put(show.id, show); }

    Show show(String showId) {
        Show s = shows.get(showId);
        if (s == null) throw new BookingException("no show " + showId);
        return s;
    }

    SeatHold holdSeats(String userId, String showId, List<String> seatIds) {
        if (seatIds.isEmpty() || seatIds.size() > maxSeats)
            throw new BookingException("choose 1 to " + maxSeats + " seats");
        if (new LinkedHashSet<>(seatIds).size() != seatIds.size())
            throw new BookingException("duplicate seat in request");
        Show show = show(showId);
        Instant now = clock.instant();
        if (!now.isBefore(show.start)) throw new BookingException("show has started");

        String holdId = "H" + holdSeq.incrementAndGet();
        show.hold(seatIds, holdId, now, now.plus(holdTtl));   // throws if any seat is taken
        long amount = 0;
        for (String id : seatIds) amount += pricing.priceCents(show, show.typeOf(id));
        SeatHold h = new SeatHold(holdId, userId, show, List.copyOf(seatIds), amount);
        holds.put(holdId, h);
        return h;
    }

    Booking confirm(String holdId, String cardToken) {
        Booking done = bookingByHold.get(holdId);
        if (done != null) return done;                       // a retried request
        SeatHold h = holds.get(holdId);
        if (h == null) throw new BookingException("unknown hold " + holdId);

        synchronized (h) {                                   // one confirmation per hold at a time
            done = bookingByHold.get(holdId);
            if (done != null) return done;
            Instant now = clock.instant();
            // Phase 1: make sure the hold cannot lapse while the card is being charged.
            if (!h.show.extend(h.seatIds, holdId, now, now.plus(paymentGrace)))
                throw new BookingException("hold " + holdId + " has expired");
            // Phase 2: charge with no show lock held, so other customers are not blocked.
            PaymentResult pay = gateway.charge(holdId, h.amountCents, cardToken);
            if (!pay.success())
                throw new BookingException("payment declined; seats stay held until expiry");
            // Phase 3: turn the hold into a booking, or give the money back.
            String bookingId = "B" + bookingSeq.incrementAndGet();
            if (!h.show.book(h.seatIds, holdId, bookingId, clock.instant())) {
                gateway.refund(pay.paymentId(), h.amountCents);
                throw new BookingException("hold " + holdId + " lapsed during payment; refunded");
            }
            Booking b = new Booking(bookingId, h, pay.paymentId());
            bookings.put(bookingId, b);
            bookingByHold.put(holdId, b);
            holds.remove(holdId);
            return b;
        }
    }

    long cancel(String bookingId) {
        Booking b = bookings.get(bookingId);
        if (b == null) throw new BookingException("unknown booking " + bookingId);
        synchronized (b) {
            if (b.status != BookingStatus.CONFIRMED)
                throw new BookingException(bookingId + " is already " + b.status);
            Instant now = clock.instant();
            if (!now.isBefore(b.show.start)) throw new BookingException("show has started");
            long refund = b.amountCents * refunds.refundPercent(Duration.between(now, b.show.start))
                / 100;
            b.status = BookingStatus.CANCELLED;
            b.show.releaseBooking(b.seatIds, b.id);
            if (refund > 0) gateway.refund(b.paymentId, refund);
            return refund;
        }
    }

    int releaseExpiredHolds() {
        Instant now = clock.instant();
        int n = 0;
        for (Show s : shows.values()) n += s.releaseExpired(now);
        return n;
    }

    String seatMap(String showId) { return show(showId).seatMap(clock.instant()); }
}
```

`holdSeats` validates cheaply before touching the show: seat count, duplicates (a request for `[B1, B1]` would otherwise "hold" one seat and charge for two), and whether the show has started. The hold ID is taken from a counter *before* the show is asked, because the seats need to be stamped with it. A refused attempt therefore consumes a number, the same way a database sequence does — you will see `H2` missing from the output.

`confirm` is the method worth studying slowly.

- The first `bookingByHold` lookup makes confirmation **idempotent**. A phone that loses its connection after paying will retry; the retry gets the same booking instead of a second charge or an error.
- `synchronized (h)` locks the *hold*, not the show. Two simultaneous confirmations of the same hold (a double tap) are serialised, and the second finds the booking already made. Customers of the same show are not blocked, because the show lock is not held across the payment.
- Phase 1 extends the hold; if it has already lapsed, the customer is told before any money moves.
- Phase 2 charges with the hold ID as the idempotency key. A decline leaves the hold in place so the customer can try another card before the deadline.
- Phase 3 asks the show to book. If the hold lost a seat while the card was being charged, the payment is refunded and the customer gets a clear error. Without this branch the system would keep money for seats it could not deliver — a classic failure, and the one interviewers most like to probe.

`cancel` locks the booking so it cannot be cancelled twice, computes the refund from the time left before the start, frees the seats, and refunds. Money is stored as `long` cents; `double` cannot represent amounts such as 0.10 exactly.

### Part 5: a controllable clock and the scenario

```java title="MovieBookingDemo.java (part 5)"
static final class ManualClock extends Clock {
    private volatile Instant now;
    ManualClock(Instant start) { now = start; }
    void advance(Duration d) { now = now.plus(d); }
    public Instant instant() { return now; }
    public ZoneId getZone() { return ZoneOffset.UTC; }
    public Clock withZone(ZoneId zone) { return this; }
}

/** In-memory stand-in for a card processor. */
static final class FakeGateway implements PaymentGateway {
    final Map<String, PaymentResult> byKey = new HashMap<>();
    long charged, refunded;
    int charges;
    Runnable duringSlowCharge = () -> {};

    public synchronized PaymentResult charge(String key, long cents, String cardToken) {
        PaymentResult earlier = byKey.get(key);
        if (earlier != null) return earlier;                 // same key: no second charge
        if (cardToken.equals("tok_declined")) return new PaymentResult(false, null);
        if (cardToken.equals("tok_slow")) duringSlowCharge.run();
        PaymentResult ok = new PaymentResult(true, "P" + (byKey.size() + 1));
        byKey.put(key, ok);
        charged += cents;
        charges++;
        return ok;
    }

    public synchronized void refund(String paymentId, long cents) { refunded += cents; }
}

static String money(long cents) { return String.format("$%d.%02d", cents / 100, cents % 100); }

static void attempt(String label, Runnable action) {
    try {
        action.run();
    } catch (BookingException e) {
        System.out.println(label + " -> refused: " + e.getMessage());
    }
}

static Screen screenOne() {
    List<Seat> seats = new ArrayList<>();
    for (int i = 1; i <= 4; i++) seats.add(new Seat("A" + i, SeatType.REGULAR));
    for (int i = 1; i <= 4; i++) seats.add(new Seat("B" + i, SeatType.PREMIUM));
    return new Screen("Screen 1", seats);
}

static BookingService service(ManualClock clock, FakeGateway gateway) {
    PricingStrategy pricing = new EveningSurcharge(
        new SeatTypePricing(Map.of(SeatType.REGULAR, 1_000L, SeatType.PREMIUM, 1_500L)),
        ZoneOffset.UTC, 20);
    return new BookingService(pricing, new TieredRefundPolicy(), gateway, clock,
        Duration.ofMinutes(10), Duration.ofMinutes(5), 6);
}

public static void main(String[] args) {
    ManualClock clock = new ManualClock(Instant.parse("2026-05-08T10:00:00Z"));
    FakeGateway gateway = new FakeGateway();
    BookingService svc = service(clock, gateway);
    Movie film = new Movie("Arrival", Duration.ofMinutes(116));
    svc.addShow(new Show("S1", film, screenOne(), Instant.parse("2026-05-08T19:30:00Z")));

    SeatHold h1 = svc.holdSeats("alice", "S1", List.of("A1", "A2"));
    System.out.println("alice holds " + h1.seatIds + " as " + h1.id + " for "
        + money(h1.amountCents));
    attempt("bob holds [A2, A3]", () -> svc.holdSeats("bob", "S1", List.of("A2", "A3")));
    System.out.println("map " + svc.seatMap("S1"));
    SeatHold h2 = svc.holdSeats("bob", "S1", List.of("A3", "A4"));
    System.out.println("bob holds " + h2.seatIds + " as " + h2.id);

    attempt("alice pays with a declined card", () -> svc.confirm(h1.id, "tok_declined"));
    Booking b1 = svc.confirm(h1.id, "tok_ok");
    System.out.println("alice confirmed: " + b1);
    Booking again = svc.confirm(h1.id, "tok_ok");
    System.out.println("retried confirm returns " + again.id + ", charges so far "
        + gateway.charges);

    clock.advance(Duration.ofMinutes(11));                   // bob never pays
    System.out.println("10:11 map " + svc.seatMap("S1"));
    SeatHold h3 = svc.holdSeats("carol", "S1", List.of("A3"));
    System.out.println("carol holds " + h3.seatIds + " as " + h3.id);
    attempt("bob pays late", () -> svc.confirm(h2.id, "tok_ok"));

    SeatHold h4 = svc.holdSeats("dave", "S1", List.of("B1", "B2"));
    System.out.println("dave holds " + h4.seatIds + " as " + h4.id + " for "
        + money(h4.amountCents));
    gateway.duringSlowCharge = () -> {                       // the card network stalls
        clock.advance(Duration.ofMinutes(12));
        SeatHold e = svc.holdSeats("erin", "S1", List.of("B2"));
        System.out.println("  meanwhile erin holds [B2] as " + e.id);
    };
    attempt("dave pays slowly", () -> svc.confirm(h4.id, "tok_slow"));

    System.out.println("alice cancels, refund " + money(svc.cancel(b1.id)));
    System.out.println("swept " + svc.releaseExpiredHolds() + " lapsed seat holds");
    System.out.println("map " + svc.seatMap("S1"));
    System.out.println("charged " + money(gateway.charged) + ", refunded "
        + money(gateway.refunded));
    System.out.println();
    Tests.run();
}
```

`ManualClock` lets the scenario move time forward on demand, so hold expiry is tested in milliseconds rather than ten real minutes. `FakeGateway` stands in for a card processor: `tok_declined` fails, `tok_slow` runs a hook that advances the clock and lets another customer act *while the payment is in flight*, and a repeated key returns the stored result. Declines are not stored, so a retry with a different card can still succeed — a deliberate simplification of how real providers treat failed attempts.

### Part 6: tests

```java title="MovieBookingDemo.java (part 6)"
static final class Tests {
    static int passed;

    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("PASS " + name);
    }

    static boolean refused(Runnable r) {
        try { r.run(); return false; } catch (BookingException e) { return true; }
    }

    static void run() {
        Instant t0 = Instant.parse("2026-05-08T10:00:00Z");
        Instant start = Instant.parse("2026-05-08T19:30:00Z");

        // 1. A failed multi-seat hold must leave nothing behind.
        ManualClock c = new ManualClock(t0);
        BookingService s = service(c, new FakeGateway());
        s.addShow(new Show("S", new Movie("M", Duration.ofHours(2)), screenOne(), start));
        s.holdSeats("u1", "S", List.of("A2"));
        check(refused(() -> s.holdSeats("u2", "S", List.of("A1", "A2")))
            && s.seatMap("S").equals("A .h..  B ...."), "failed hold changes no seat");

        // 2. Expiry needs no sweeper: a lapsed seat is claimable straight away.
        c.advance(Duration.ofMinutes(10));
        check(!refused(() -> s.holdSeats("u3", "S", List.of("A2"))), "lapsed hold is claimable");

        // 3. Bad requests are rejected before any seat is touched.
        check(refused(() -> s.holdSeats("u4", "S", List.of("B1", "B1"))), "duplicate seats");
        check(refused(() -> s.holdSeats("u4", "S", List.of("A1", "A3", "A4", "B1", "B2",
            "B3", "B4"))), "more than six seats");

        // 4. Retried confirmation charges once.
        FakeGateway g = new FakeGateway();
        BookingService s2 = service(new ManualClock(t0), g);
        s2.addShow(new Show("S", new Movie("M", Duration.ofHours(2)), screenOne(), start));
        SeatHold h = s2.holdSeats("u1", "S", List.of("B1"));
        Booking first = s2.confirm(h.id, "tok_ok");
        check(s2.confirm(h.id, "tok_ok") == first && g.charges == 1, "confirm is idempotent");

        // 5. Refund tiers at their boundaries.
        RefundPolicy p = new TieredRefundPolicy();
        check(p.refundPercent(Duration.ofHours(24)) == 100
            && p.refundPercent(Duration.ofHours(24).minusSeconds(1)) == 50
            && p.refundPercent(Duration.ofHours(2)) == 50
            && p.refundPercent(Duration.ofMinutes(119)) == 0, "refund tiers");

        // 6. 200 customers race for 50 seats on 8 threads: no seat is held twice.
        List<Seat> big = new ArrayList<>();
        for (int i = 1; i <= 50; i++) big.add(new Seat("C" + i, SeatType.REGULAR));
        BookingService s3 = service(new ManualClock(t0), new FakeGateway());
        s3.addShow(new Show("BIG", new Movie("M", Duration.ofHours(2)),
            new Screen("Big", big), start));
        AtomicInteger won = new AtomicInteger(), lost = new AtomicInteger();
        Map<String, String> owner = new ConcurrentHashMap<>();
        AtomicInteger doubleHeld = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int u = 0; u < 200; u++) {
                String user = "user" + u, seat = "C" + (u % 50 + 1);  // 4 people per seat
                pool.submit(() -> {
                    try {
                        s3.holdSeats(user, "BIG", List.of(seat));
                        won.incrementAndGet();
                        if (owner.putIfAbsent(seat, user) != null) doubleHeld.incrementAndGet();
                    } catch (BookingException e) {
                        lost.incrementAndGet();
                    }
                });
            }
        }
        System.out.println("  race: won=" + won + " lost=" + lost + " doubleHeld=" + doubleHeld);
        check(won.get() == 50 && lost.get() == 150 && doubleHeld.get() == 0,
            "concurrent holds never share a seat");
        System.out.println(passed + " checks passed");
    }
}
}
```

The tests check the properties that matter rather than the happy path: a refused multi-seat hold changes nothing, a lapsed hold is claimable without the sweeper, bad requests are rejected, a retried confirmation charges once, refund tiers flip exactly at their boundaries, and 200 customers racing on eight threads for 50 seats (four people per seat) produce exactly 50 holds with no seat held twice. Running the whole file prints:

```output
alice holds [A1, A2] as H1 for $24.00
bob holds [A2, A3] -> refused: seat A2 is taken
map A hh..  B ....
bob holds [A3, A4] as H3
alice pays with a declined card -> refused: payment declined; seats stay held until expiry
alice confirmed: B1 alice Arrival [A1, A2] $24.00 CONFIRMED
retried confirm returns B1, charges so far 1
10:11 map A XX..  B ....
carol holds [A3] as H4
bob pays late -> refused: hold H3 has expired
dave holds [B1, B2] as H5 for $36.00
  meanwhile erin holds [B2] as H6
dave pays slowly -> refused: hold H5 lapsed during payment; refunded
alice cancels, refund $12.00
swept 3 lapsed seat holds
map A ....  B .h..
charged $60.00, refunded $48.00

PASS failed hold changes no seat
PASS lapsed hold is claimable
PASS duplicate seats
PASS more than six seats
PASS confirm is idempotent
PASS refund tiers
  race: won=50 lost=150 doubleHeld=0
PASS concurrent holds never share a seat
7 checks passed
```

Which customer wins each seat in the race test depends on thread scheduling and changes between runs; the totals do not, because each `Show.hold` call checks and claims under one lock.

## Dry run: the scenario, step by step

The show `S1` (*Arrival*, 19:30 UTC) has row A of four regular seats and row B of four premium seats. Prices are $10.00 and $15.00 plus 20 percent for an evening show: $12.00 and $18.00. Holds last 10 minutes; the payment grace is 5 minutes.

| Time | Action | Result | Why |
|---|---|---|---|
| 10:00 | Alice holds A1, A2 | `H1`, $24.00, held until 10:10 | Both seats available |
| 10:00 | Bob asks for A2, A3 | Refused; map `A hh..` | A2 is held; A3 is left untouched (all or nothing) |
| 10:00 | Bob holds A3, A4 | `H3` | `H2` was used by the refused attempt |
| 10:00 | Alice pays with a declined card | Refused, hold kept | Customer can try another card before 10:10 |
| 10:00 | Alice pays with a good card | `B1` confirmed, one charge | Hold still valid at phase 3 |
| 10:00 | Alice's app retries | Same `B1`, still one charge | `bookingByHold` and the gateway key both deduplicate |
| 10:11 | Map | `A XX..` | Bob's hold lapsed at 10:10; no job has run, yet A3, A4 show free |
| 10:11 | Carol holds A3 | `H4` | Lapsed hold claimed directly |
| 10:11 | Bob tries to pay | Refused: expired | Phase 1 fails; no money taken |
| 10:11 | Dave holds B1, B2 | `H5`, $36.00, until 10:21 | Premium evening price |
| 10:11→10:23 | Dave's payment stalls 12 minutes | Erin holds B2 at 10:23 | Dave's hold lapsed at 10:21 |
| 10:23 | Dave's payment completes | Refunded $36.00 | Phase 3 finds B2 is now Erin's |
| 10:23 | Alice cancels `B1` | Refund $12.00 | 9 hours before the start: 50 percent tier |
| 10:23 | Sweeper runs | 3 seats released | Carol's A3, Bob's A4 and Dave's B1 had lapsed |
| 10:23 | Totals | Charged $60.00, refunded $48.00 | $24 + $36 in; $36 + $12 back |

Dave's row is the one to remember. His hold was valid when he pressed "Pay", the extension did not help because 10:16 is earlier than his existing 10:21 deadline, and his payment outlived the hold. The design still ends in a consistent state: Erin holds B2, Dave has his money back, and no seat has two owners.

```quiz
Q: In the dry run, Bob's hold on A3 and A4 lapsed at 10:10 and the sweeper had not run. Why could Carol hold A3 at 10:11?
- [ ] The sweeper runs automatically inside `holdSeats`
- [x] `claimable(now)` treats a held seat whose deadline has passed as free, so expiry needs no background job
- [ ] Bob's hold was deleted when his payment was refused
- [ ] Holds only block seats for customers of the same show
> Expiry is evaluated lazily at the moment someone asks: a seat with status `HELD` and `holdExpiresAt <= now` is claimable. The sweeper (`releaseExpiredHolds`) only tidies the seat map later. Bob's payment attempt was refused in phase 1 and changed nothing, and holds block every other customer, not only some.
```

## Concurrency: two customers, one seat

Without the show lock, the bug looks like this. Both customers ask for A5 at almost the same time on two request threads.

| Step | Thread for Alice | Thread for Bob | Seat A5 |
|---|---|---|---|
| 1 | reads A5: `AVAILABLE` | | available |
| 2 | | reads A5: `AVAILABLE` | available |
| 3 | writes `HELD` by `H1` | | held by H1 |
| 4 | | writes `HELD` by `H2` | held by H2 (H1 silently lost) |
| 5 | returns "held" to Alice | returns "held" to Bob | both pay; one seat |

This is the **check-then-act** race from [[c3-shared-mutable-state]]: the decision ("it is free, so it is mine") was made on data that changed before the write. Making the fields `volatile` or using a thread-safe map does not help; what must be atomic is the *decision*, the check and the write together. Multi-seat holds add a second danger: if Alice's request locks A5 then A6 while Bob's locks A6 then A5, each can end up waiting for the other — a **deadlock** (see [[c3-deadlocks]]).

There are five standard ways to make the decision atomic. All appear in interviews.

**1. One lock per show (this lesson's design).** `Show.hold` is `synchronized`, so checking and claiming all requested seats is one step. Multi-seat requests cannot deadlock because there is only one lock per show. Contention is limited to customers of the same show, and the critical section is a loop over at most six seats — microseconds. For a single service instance this is the right first answer.

**2. One lock per seat.** Lets two customers holding *different* seats of the same show proceed in parallel. The cost: a multi-seat hold must take several locks, always in the same order (sort the seat IDs) to avoid deadlock, and must release all of them if any seat is taken. More code for a gain that rarely matters, because the per-show critical section is already tiny.

**3. A conditional update in the database.** As soon as two or more application servers share the inventory, in-memory locks protect nothing. The same all-or-nothing claim becomes one SQL statement that only changes rows that are still claimable, followed by a row count check:

```sql
-- One row per (show, seat), created when the show is scheduled.
CREATE TABLE show_seat (
    show_id          bigint      NOT NULL,
    seat_id          text        NOT NULL,
    status           text        NOT NULL DEFAULT 'AVAILABLE',  -- AVAILABLE | HELD | BOOKED
    hold_id          uuid,
    hold_expires_at  timestamptz,
    booking_id       bigint,
    PRIMARY KEY (show_id, seat_id)
);

BEGIN;
UPDATE show_seat
SET    status = 'HELD', hold_id = $1, hold_expires_at = now() + interval '10 minutes'
WHERE  show_id = $2
AND    seat_id = ANY($3)                      -- e.g. '{A1,A2}'
AND    (status = 'AVAILABLE' OR (status = 'HELD' AND hold_expires_at <= now()));
-- The application compares the updated row count with the number of seats requested:
-- equal -> COMMIT; smaller -> ROLLBACK (some seat was taken; nothing is held).
COMMIT;
```

In PostgreSQL at its default Read Committed level, two transactions updating the same row serialise on that row's lock; the second waits, then re-checks its `WHERE` clause against the committed version and skips the row if it is no longer claimable. So the loser updates fewer rows than it asked for and rolls back. Two multi-seat transactions can still deadlock if they lock overlapping rows in different orders; PostgreSQL detects the cycle and aborts one of them with an error the application retries, and locking rows in seat-ID order first (for example with `SELECT ... ORDER BY seat_id FOR UPDATE`) avoids most of those aborts. See [[c7-row-locks]] and [[c7-deadlocks]].

**4. Optimistic locking with a version column.** Read the seats with their `version`, then `UPDATE ... WHERE version = <read version>`. If another writer changed the row in between, zero rows match and you retry or report "taken". Good when conflicts are rare; for a hot show, many customers fail and retry. See [[c8-optimistic-locking]].

**5. A key with a time-to-live in Redis.** `SET seat:S1:A1 <holdId> NX PX 600000` creates the key only if it does not exist and deletes it automatically after 10 minutes, giving an atomic claim and built-in expiry. It takes load off the database for a hot on-sale. The costs: a multi-seat hold needs several keys (a Lua script can claim them atomically, but in Redis Cluster only if all the keys hash to the same slot — a hash tag such as `seat:{S1}:A1` arranges that), a Redis failover can lose recent keys, and the database must still refuse to book a seat twice when the payment completes. Treat the Redis key as a fast first filter and the database as the source of truth.

| Option | Latency | Safety | Cost and complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|
| Per-show lock in memory | Lowest; microseconds | Correct within one process only | Least code | Lost on restart; useless with two servers | One instance, or the interview's first answer |
| Per-seat locks in memory | Lowest | Same, plus deadlock risk if unordered | More code: ordering, rollback | Same as above | Profiling shows contention within one hot show |
| Conditional `UPDATE` | One database round trip | Correct across servers | Low; one statement and a row count | Database is the single point; durable | Several servers share the inventory (the usual production answer) |
| Optimistic version column | One round trip; retries under conflict | Correct across servers | Low; version column and retry loop | Many retries on a hot show | Conflicts are rare |
| Redis key with TTL | Sub-millisecond | Needs the database as backstop | Extra system to run | Failover may lose keys; expiry is automatic | Flash sales where the database cannot take every click |

> [!IMPORTANT] The lock must cover the decision, not the fields
> A seat is double-booked when "it is free" and "so I take it" are two steps with a gap between them. Every correct option above closes that gap: one monitor around both, one conditional `UPDATE`, or one `SET NX`. Then, separately, the booking step checks ownership again, because the hold may have lapsed during payment.

```quiz
Q: The booking service now runs on four servers behind a load balancer, all using one PostgreSQL database. The per-show `synchronized` lock is still in the code. What happens?
- [ ] Nothing changes; `synchronized` is enforced by the JVM across all servers
- [ ] Double booking becomes impossible because each request goes to one server
- [x] Two requests for the same seat on different servers can both pass their in-memory check, so the claim must move into the database, for example a conditional `UPDATE ... WHERE status is claimable` with a row-count check
- [ ] The servers deadlock, because each holds a lock the others need
> A Java monitor exists inside one JVM. Requests for the same show routed to different servers each take their own lock and each see the seat as free. The database is the only shared place, so the atomic claim must happen there. The load balancer does not route by seat, and in-memory locks on different machines cannot deadlock with each other because they never interact.
```

## Holds and expiry: lazy check or sweeper

There are two ways to make a hold end, and the design uses both for different reasons.

| Approach | How it works | Correct if the job stops? | Seat map accuracy | Choose this when... |
|---|---|---|---|---|
| Sweeper only | A scheduled job sets lapsed holds back to `AVAILABLE` every minute | No: seats stay blocked until it runs | Up to one interval stale | Never on its own for inventory |
| Lazy check only | Every claim treats `HELD` with a past deadline as free | Yes | Map must apply the same rule when drawing | Always, as the correctness mechanism |
| TTL store (Redis key expiry) | The store deletes the key at the deadline | Yes, while the store is up | Exact | Hot on-sales with a cache in front |
| Lazy check plus sweeper | Lazy check for correctness; sweeper for tidy data and metrics | Yes | Good | Production default |

Two details make the lazy check safe. First, compare against one clock: the database's `now()` in SQL, or the injected `Clock` in Java. If ten application servers each compared against their own system clock, a server whose clock runs two minutes fast would release holds early. Second, a hold's deadline is a **lease**: the holder can rely on it only until the deadline, and anything it does after that (such as completing a payment) must be re-checked by the owner of the data. The same idea, applied to locks across machines, is covered in [[d6-heartbeats-leases]] and [[d4-split-brain-fencing]].

How long should a hold be? Long enough for most customers to finish paying — typically several minutes, with a visible countdown — and short enough that abandoned holds return quickly before a busy show. Measure the time from hold to confirmation in production and set the limit above most of that distribution.

## Payment: where the hard failures live

Payment is the one step that is slow, external, and able to succeed without you finding out. Each failure below is walked step by step with what the design does.

**The payment takes longer than the hold.** (Dave in the dry run.) Phase 1 extended the deadline if it was close; phase 2 still ran past it; another customer claimed a seat; phase 3 found the hold no longer owns every seat. Outcome: the charge is refunded and the customer sees an error. A gentler variant lets phase 3 succeed if the lapsed hold's seats were *not* reclaimed by anyone — the code here is strict for clarity; either choice is defensible if stated.

**The card is declined.** Phase 2 returns failure. Nothing is booked and the hold is untouched, so the customer can try another card until the deadline.

**The app times out and retries `confirm`.** If the first attempt finished, `bookingByHold` returns the same booking. If it is still running, the second call waits on `synchronized (h)` and then finds the booking. If the first attempt crashed after charging, the retry charges again with the same idempotency key and the gateway returns the original payment instead of taking money twice.

**The server crashes between the charge and the booking.** In memory, everything is lost and the customer's retry starts over — acceptable for a demo, not for production. In a real system the confirm flow writes a `PAYMENT_PENDING` record *before* calling the gateway and updates it afterwards. A reconciliation job looks for pending records older than a few minutes and asks the gateway what happened: if the charge succeeded and the seats are still held, finish the booking; if the seats are gone, refund. This is the same pattern as an **outbox**: record your intent durably, then act, then mark it done (see [[d4-outbox-cdc]]).

**The gateway confirms by webhook rather than in the response.** Many providers report the final outcome asynchronously, and retry the webhook until you acknowledge it. The handler must be idempotent: look up the booking by the provider's payment ID and do nothing if it is already confirmed. See [[d10-payment-idempotency]].

**The gateway is down.** Confirmations fail fast with a clear message; holds are unaffected and lapse normally. A circuit breaker stops every request from waiting on a timeout (see [[c12-breaker-vs-retry]]).

> [!WARNING] Never mark seats booked before the money is safe, or keep money without seats
> The two orderings that look simpler are both wrong. Booking first and charging afterwards leaves booked seats with no payment when the charge fails. Charging and then ignoring a failed booking step keeps the customer's money with no ticket. The three-phase confirm — reserve, charge, book-or-refund — keeps every outcome consistent.

## Failure walkthroughs: when parts of the system go down

**The booking service process restarts.** In this lesson's in-memory design, every hold and booking disappears — the reason a real service keeps `show_seat`, holds and bookings in a database and the Java objects are only a cache of one request's work. With the database design, a restart loses nothing: holds in flight lapse at their deadlines, and a customer who was mid-payment retries `confirm` with the same hold ID.

**The sweeper job stops.** Nothing breaks. Lapsed holds are still claimable through the lazy check; reports of "seats held right now" over-count until the job runs again. Alert on the job's last successful run rather than on the seat counts.

**The database primary fails.** Holds and confirmations fail until a replica is promoted; the seat map can still be served from a cache in read-only mode. Writes acknowledged by the old primary but not yet copied to the replica can be lost with asynchronous replication — a lost hold is harmless (the customer re-selects), but a lost booking after a successful charge is found by the payment reconciliation job described above.

**Redis (if used for seat keys) fails over.** Recent keys may be missing on the new primary, so two customers can both get past the Redis filter for one seat. The database's conditional update at booking time refuses the second. This is why the database stays the source of truth.

**The clock on one application server drifts.** With the database comparing deadlines using its own `now()`, application clocks do not matter for correctness. If deadlines are compared in application code, a server with a fast clock releases holds early. Keep the comparison in one place.

## Extending the design

These are the follow-ups interviewers add, with where each change lands.

**Seat categories and dynamic pricing.** Recliner seats, weekend surcharges, or prices that rise as a show fills. Each is a new `PricingStrategy` or a decorator around the existing one. A demand-based price needs the show's occupancy, so the interface gains the show (it already has it). Lock the price into the hold when the hold is created, as `SeatHold.amountCents` does, so the customer pays the price they were shown.

**Group booking: "find me four seats together".** A search over each row for a run of free seats, scored by row and distance from the centre (practice exercise below). It returns seat IDs; holding them is the ordinary all-or-nothing hold, so a race with another group is handled for free.

**Anti-hoarding limits.** One active hold per customer per show, or a maximum number of seats held per customer across shows. Track active holds by customer in the service; a hold request first releases or refuses based on the existing one.

**Coupons and offers.** A coupon changes the amount, not the seats. Apply it when the hold is priced, as another decorator or as a separate `DiscountPolicy`, and record which coupon was used on the booking so a cancellation refunds the right amount.

**Waitlist for a sold-out show.** Customers register interest; when a booking is cancelled, the freed seats are offered to the first waiting customer as a hold created on their behalf with a short deadline, and a notification is sent. The seat lifecycle is unchanged — the waitlist only decides who receives the next hold. A notifier subscribing to "seats released" events is an **Observer** (see [[d2-observer]]).

**Live seat maps.** Customers looking at the same show should see seats turn grey as others hold them. The show publishes "seat changed" events; a push channel (WebSocket or server-sent events) forwards them to subscribed clients. The booking logic does not change; seat maps are a read model of it.

**Multiple cinemas and cities.** Add `City → Cinema → Screen` and a query "shows of movie M in city C on date D". That is search, and at scale it belongs to the HLD version of the problem.

```quiz
Q: The cinema wants weekend shows to cost 10 percent more on top of the evening surcharge, and to run a students-only 30 percent discount on Tuesdays. Which change fits the design best?
- [ ] Add `if` statements for weekends and Tuesdays inside `BookingService.holdSeats`
- [ ] Subclass `Show` into `WeekendShow` and `TuesdayShow`
- [x] Write `WeekendSurcharge` and `StudentTuesdayDiscount` as decorators of `PricingStrategy` and wrap them around the existing pricing when the service is built
- [ ] Store a separate price table for every combination of day, time and customer type
> Each rule is a small class with the same interface that wraps another pricing strategy, so rules stack in any combination without editing existing code — the open/closed principle. `if` statements in the service mix business rules into booking logic, subclassing shows multiplies classes for every combination, and a table of all combinations grows with the product of the rules. The student discount also needs to know the customer, so the pricing interface would gain a customer parameter.
```

## Estimating the inventory

LLD interviews rarely need traffic numbers, but one quick estimate shows you understand what the `show_seat` table costs.

```quiz
Q: A chain has 400 cinemas, 8 screens each, 5 shows per screen per day and 200 seats per screen. Shows are scheduled two weeks ahead. Roughly how many `show_seat` rows exist at any time, and how big is the table if each row takes about 100 bytes including index overhead?
- [ ] About 3.2 million rows, 320 MB
- [x] About 45 million rows, 4.5 GB
- [ ] About 640 million rows, 64 GB
- [ ] About 450,000 rows, 45 MB
> Shows per day = 400 × 8 × 5 = 16,000. Seats per day = 16,000 × 200 = 3.2 million rows. Two weeks ahead = 3.2 million × 14 ≈ 45 million rows. At about 100 bytes each, 45 million × 100 B ≈ 4.5 GB — comfortable for one PostgreSQL instance, and old shows can be archived. The first option forgot the two-week horizon; the last forgot the seats. The 100-byte row size is an assumption; measure it on real data.
```

The same arithmetic answers "how hot is one show?". A blockbuster's first evening show might see a few thousand customers open its seat map in the first minutes of sale, but each hold touches at most six rows and takes milliseconds, so row locks on one show are rarely the bottleneck. Concert on-sales are different — hundreds of thousands of buyers for one event — and that is where the HLD lesson's queues and waiting rooms come in.

## In real systems

Production booking systems keep the authoritative seat inventory in a relational database with one row per show seat, exactly as above, because the atomic conditional update and durable transactions are what prevent double booking. Holds are either columns on that row (status, hold owner, deadline) or a separate hold table referenced by the rows. Many large ticketing sites put a fast store with key expiry, such as Redis, in front of the database during big on-sales, so most clicks on taken seats are refused without touching the database.

Payments go through a provider's API with idempotency keys and webhooks, and a reconciliation job compares the provider's records with bookings every day. Customer-facing timers ("your seats are held for 9:42") are driven by the hold deadline returned by the server, not by a timer in the app, so refreshing the page does not reset them.

Cinemas also sell through several channels at once — their own app, aggregators and the box office — which is the strongest argument for keeping inventory in one place that every channel claims through. A channel that keeps its own copy of availability and syncs it later is how real double bookings happen.

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Per-show seat state | `ShowSeat` per (show, seat) | Status on `Seat` | Never: a seat is sold once per show |
| Expiry | Lazy check plus optional sweeper | Sweeper only | Never for correctness |
| Lock granularity | One monitor per show | Per-seat locks; one global lock | Per-seat: measured contention; global: a prototype |
| Multi-server claim | Conditional `UPDATE` with row count | `SELECT ... FOR UPDATE`; optimistic version; Redis `SET NX` | `FOR UPDATE` when several statements must see the locked rows; Redis for flash sales |
| Payment timing | Charge during hold, book after | Book first, charge later ("pay at the counter") | Box-office reservations collected in person |
| Price | Fixed when the hold is created | Recomputed at payment | Never for customers; a price that changes after selection loses trust |
| Seat types | Enum, price in strategy | `PremiumSeat` subclass | Seats with genuinely different behaviour (none here) |

The broad cost of this design is moving parts: a hold, an extension, a three-phase confirm, a refund path and a reconciliation job, where a naive version has one `book()` method. Each part exists because of a specific failure, and an interviewer will ask about every one of those failures.

## Common mistakes

**Putting status on `Seat`.** The physical seat is reused by every show. Status belongs to the per-show seat.

**Booking straight from "select seat".** Skipping the hold means either double booking during payment or refusing customers after they enter card details. Always hold first, then pay, then book.

**Checking seats one by one while changing them.** A loop that holds A1 and then discovers A2 is taken leaves a half-held request. Check all, then change all, under one lock or in one statement.

**Relying on a cron job for expiry.** The job will be late, fail or be paused during an incident. Make lapsed holds claimable at read time.

**Holding a lock across the payment call.** A show-wide lock held for a two-second card authorisation makes every other customer of that show wait two seconds, and a hung gateway freezes the show. Lock around seat changes only.

**Not re-checking after payment.** A hold that was valid when the customer pressed "Pay" may have lapsed by the time the money arrives. Book only if the hold still owns every seat; otherwise refund.

**Using `Instant.now()` everywhere.** Expiry and refund tiers become untestable. Inject a `Clock`.

> [!MISTAKE] "I'd use a distributed lock" with nothing after it
> Interviewers follow up with: what is the key, what is the TTL, what happens when the lock expires during payment, and what stops two bookings if the lock store fails over? Name the contested object (the show seat), the atomic step (claim if claimable), and the backstop (a conditional update in the database at booking time).

## Interview perspective

A 45-minute session usually runs: 5 minutes on requirements, 10 on entities and the class diagram (say "seat versus show seat" early), 15 on the hold and confirm code, and 10–15 on concurrency, expiry and payment failures. If time is short, write `hold` and `confirm` and describe the rest.

> [!INTERVIEW] What a strong answer sounds like
> "Each show has a row per seat, so the seat for this show is a real object I can lock. Selecting seats creates a hold with a deadline — all requested seats or none, checked and claimed in one step. Expiry is lazy: a held seat past its deadline is claimable, so a stuck cleanup job can't block sales. Payment runs outside the lock with the hold ID as idempotency key; after it returns I book only if the hold still owns every seat, and refund otherwise. With several servers the claim is a conditional `UPDATE` with a row-count check."

Questions you should expect, and what a strong answer covers:

- **What are the core entities?** Movie, Cinema, Screen, Seat, Show, ShowSeat, SeatHold, Booking, and interfaces for pricing, refunds and payment. Strong answers explain why `ShowSeat` exists.
- **Two users click the same seat at the same moment. What happens?** One claim wins atomically; the other gets "seat taken" immediately, before payment. Name the mechanism for one process and for several servers.
- **How do holds expire?** Deadline on the hold, lazy check at claim time, sweeper for tidiness. Follow-up: "what if the sweeper dies?" — nothing breaks.
- **Payment takes longer than the hold. Now what?** Extend near the deadline when payment starts; re-check after; refund if seats were lost. Follow-up: "what if the server crashes mid-payment?" — pending record and reconciliation.
- **How do you prevent double charges?** Idempotency key per hold to the gateway, idempotent confirm, idempotent webhook handler.
- **How do you stop one user holding all the seats?** Seat limit per hold, one active hold per user per show, rate limits on hold requests.
- **How would you test it?** Manual clock for expiry; fake gateway for declines and slow payments; a concurrency test asserting no seat is held twice.

Mistakes that cost candidates: no hold step; status on `Seat`; "use `synchronized`" for a multi-server system; a cron job as the only expiry; no answer for a payment that outlives its hold; and spending twenty minutes on cinema administration screens nobody asked for.

## Practice

### Easy: one active hold per customer per show

Change `BookingService` so that a customer who already has an active (unexpired, unconfirmed) hold for a show cannot create another one for the same show. A new hold request should be refused with a clear message. Where does the bookkeeping live, and what happens when the old hold lapses?

> [!HINT] Hint
> Keep a map from "customer and show" to hold ID in the service. Before holding, look up the existing hold and ask the show whether it still owns its seats.

**Solution.** Add `Map<String, String> activeHold` keyed by `userId + "|" + showId`. In `holdSeats`, before calling `show.hold`, look up the key; if a hold ID is present, check whether that hold still owns its first seat with a method on `Show` such as `synchronized boolean owns(String seatId, String holdId, Instant now) { return seat(seatId).heldBy(holdId, now); }`. If it does, throw `BookingException("you already hold seats for this show")`. If it does not (it lapsed, or was confirmed), proceed and overwrite the map entry after the hold succeeds. In `confirm`, remove the entry after booking. Because a lapsed hold fails `heldBy`, no cleanup job is needed for the limit to lift — the same lazy-expiry idea as the seats themselves. With several servers, the same rule becomes a unique partial index on the hold table, for example one active hold per `(user_id, show_id)`.

### Medium: find adjacent seats for a group

Write a method that, given a show's rows as strings (`.` for free, anything else taken), the group size `n` and the preferred row, returns `n` free seats side by side: the closest row to the preferred one, and within a row the block nearest the centre. Return nothing if no row has `n` free seats in a run.

> [!HINT] Hint
> Walk each row once, counting the length of the current run of free seats. Whenever the run reaches `n`, the last `n` seats form a candidate block. Score candidates by row distance first, then by how far the block's centre is from the row's centre.

**Solution.** One pass per row keeps the current run length; every time it is at least `n`, the block ending at this column is scored and the best is kept. Doubling the centre offset (`first + last` against `length - 1`) avoids fractions.

```java title="AdjacentSeats.java"
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AdjacentSeats {

    /**
     * Finds n free seats side by side. Rows are strings: '.' free, anything else taken.
     * Prefers the row closest to the screen's "best" row, then the block nearest the centre.
     */
    static Optional<List<String>> find(List<String> rows, int n, int bestRow) {
        List<String> best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            int run = 0;
            for (int c = 0; c < row.length(); c++) {
                run = row.charAt(c) == '.' ? run + 1 : 0;
                if (run >= n) {
                    int first = c - n + 1;
                    // distance of the block's centre from the row's centre, doubled to stay integral
                    int offCentre = Math.abs((first + c) - (row.length() - 1));
                    int score = Math.abs(r - bestRow) * 1_000 + offCentre;
                    if (score < bestScore) {
                        bestScore = score;
                        best = new ArrayList<>();
                        for (int k = first; k <= c; k++) best.add("" + (char) ('A' + r) + (k + 1));
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public static void main(String[] args) {
        List<String> rows = List.of(
            "..XX....",   // A
            ".X..X..X",   // B
            "XXX...XX");  // C
        System.out.println("2 seats, best row B: " + find(rows, 2, 1).orElse(List.of()));
        System.out.println("3 seats, best row B: " + find(rows, 3, 1).orElse(List.of()));
        System.out.println("4 seats, best row B: " + find(rows, 4, 1).orElse(List.of()));
        System.out.println("5 seats, best row B: " + find(rows, 5, 1).orElse(List.of()));
    }
}
```

```output
2 seats, best row B: [B3, B4]
3 seats, best row B: [C4, C5, C6]
4 seats, best row B: [A5, A6, A7, A8]
5 seats, best row B: []
```

For three seats, row A's best block is one row away from B and off-centre, while row C's free block `C4..C6` is also one row away but closer to the centre, so C wins. The search only *suggests* seats; the ordinary all-or-nothing hold claims them, so two groups racing for the same block are handled by the existing lock. The scan is O(rows × seats), trivial for a cinema.

### Hard: the confirm flow across several servers

Move hold and confirm into PostgreSQL so they work with many application servers. Write the statements for (a) creating a hold, (b) confirming it after a successful payment, and (c) the reconciliation that runs when a server crashed after charging but before booking. State what each statement guarantees.

> [!HINT] Hint
> Add a `seat_hold` table with a status (`ACTIVE`, `PAYING`, `CONFIRMED`, `REFUNDED`) and the payment ID. Every state change is a conditional `UPDATE` whose `WHERE` clause states the state it expects; the row count tells you whether you won.

**Solution.** Tables: `show_seat` as in the concurrency section, plus `seat_hold(id uuid primary key, user_id, show_id, seat_ids text[], amount_cents bigint, status text, payment_id text, expires_at timestamptz, updated_at timestamptz)`.

(a) *Hold*, in one transaction: insert the `seat_hold` row as `ACTIVE`, then run the conditional `UPDATE show_seat ... WHERE status is claimable` from the concurrency section; if the row count is less than the number of seats, `ROLLBACK`. Guarantee: all seats or none, across any number of servers.

(b) *Confirm.* Before charging, in one transaction: `UPDATE seat_hold SET status = 'PAYING', expires_at = greatest(expires_at, now() + interval '5 minutes') WHERE id = $1 AND status = 'ACTIVE' AND expires_at > now()`, and the same deadline extension on its `show_seat` rows (`WHERE hold_id = $1 AND status = 'HELD' AND hold_expires_at > now()`, checking that the row count equals the seat count). Zero rows, or fewer seats than requested, means the hold lapsed: stop before charging. Then call the gateway with the hold ID as idempotency key. After it succeeds, in one transaction: `UPDATE show_seat SET status = 'BOOKED', booking_id = $2, hold_id = NULL WHERE hold_id = $1 AND status = 'HELD' AND hold_expires_at > now()`; if the row count equals the seat count, insert the booking and set the hold to `CONFIRMED` with the payment ID; otherwise `ROLLBACK`, refund, and set the hold to `REFUNDED`. Guarantee: seats become booked only while still held by this hold, and the hold's status records which way it ended.

(c) *Reconciliation*, every minute: `SELECT id FROM seat_hold WHERE status = 'PAYING' AND updated_at < now() - interval '2 minutes'`. For each, ask the gateway for the payment with that idempotency key. If no payment exists, set the hold back to `ACTIVE` (it will lapse normally). If a payment exists, run step (b)'s booking transaction; if that fails because seats were lost, refund. Each action is a conditional update on the hold's status, so the reconciler and a late-arriving original request cannot both act — whichever changes the status first wins, and the other sees zero rows.

## Quick revision {#quick-revision}

- Core entities: Movie, Cinema, Screen, Seat (physical), Show, ShowSeat (seat for one show), SeatHold, Booking; interfaces PricingStrategy, RefundPolicy, PaymentGateway; BookingService facade.
- Status lives on ShowSeat: AVAILABLE → HELD → BOOKED; HELD → AVAILABLE when the deadline passes; BOOKED → AVAILABLE on cancel.
- A row per (show, seat) makes the contested object concrete, so it can be locked or conditionally updated (materializing the conflict).
- Hold = all or nothing: check every seat, then change every seat, in one atomic step; limit seats per hold; reject duplicates.
- Expiry is lazy: `HELD` with `expiresAt <= now` counts as free. A sweeper only tidies.
- Confirm in three phases: extend the hold under the lock; charge with no lock, idempotency key = hold ID; book only if the hold still owns every seat, else refund.
- Confirm is idempotent (retries return the same booking); webhooks must be idempotent too; reconcile `PAYING` holds after crashes.
- One process: per-show `synchronized`. Several servers: `UPDATE show_seat ... WHERE claimable` and compare row count; or `FOR UPDATE` in seat order; optimistic version; Redis `SET NX PX` as a filter with the database as backstop.
- Pricing: strategy plus decorators (evening, weekend, discount); fix the price at hold time. Refund: tiered by time before start.
- Money as `long` cents; time via an injected `Clock`; compare deadlines against one clock.

## Key takeaways {#key-takeaways}

- The heart of ticket booking is a short, exclusive, expiring claim on a seat for one show, and the per-show seat must exist as an object or row so it can be claimed atomically.
- A hold is all or nothing, and checking and claiming must be one indivisible step — a monitor in one process, a conditional update across many.
- Expiry belongs in the read path: a lapsed hold is free the moment its deadline passes, whatever the cleanup job is doing.
- Never hold a lock across a payment; instead re-check ownership after the payment and refund when the hold was lost.
- Idempotency keys on payments and idempotent confirmation are what make retries safe after timeouts and crashes.
- Pricing and refund rules change often, so they sit behind strategies and decorators the booking flow never edits.
