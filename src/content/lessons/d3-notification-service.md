---
summary: A notification service turns "an order shipped" into an email, a text message and a push alert, sent once, in the right words, only to people who want them, and retried sensibly when a provider fails. You will design it as a low-level module in Java with Strategy, Builder and Observer, and learn the delivery problems — duplicates, retries, dead letters, preferences and crashes — that follow it into every high-level design.
difficulty: intermediate
minutes: 60
objectives:
  - Design the classes of a notification module so that new channels, templates and providers can be added without changing the core
  - Implement idempotent sending so that a redelivered event or eight concurrent callers produce exactly one provider call
  - Classify provider failures as retryable or permanent and implement exponential backoff with a dead-letter list
  - Apply user preferences and message categories so marketing opt-outs are respected and security messages still arrive
  - Explain what changes when the in-process design must survive crashes, and estimate the load and storage it must handle
---

## Introduction

Almost every product sends notifications. An online shop emails a receipt, texts a delivery code and pushes "your parcel is at the door". A bank sends a one-time password by SMS. A social app pushes "Ana commented on your photo". If each of those features called an email or SMS provider directly, every team would re-solve the same problems — templates, user preferences, retries, duplicates — and solve them differently.

A **notification service** is the one module that owns delivery. Business code says *what* happened and to *whom* ("order A-1001 shipped, user u1"); the service decides *how*: which channels the user has and allows, what each message says, which provider sends it, what to do when the provider fails, and how to make sure the user gets one message rather than three.

As a low-level design question, "design a notification service" tests whether you can separate those concerns into classes with clean interfaces, and whether you think about the failures that make delivery hard. This lesson builds the module inside one process, in Java, with every class runnable. The same problem at the scale of millions of messages per minute, with queues and workers across machines, is the high-level design problem in [[d10-notification-system]]; the ideas here are its foundation.

## Before you start

- **Strategy pattern** — each channel sender is a strategy behind one interface. See [[d2-strategy]].
- **Builder pattern** — a notification request has many optional parts. See [[d2-builder]].
- **Observer pattern** — business events reach the service without the business code knowing it exists. See [[d2-observer]].
- **Idempotency** — the same request twice must have the effect of once. See [[c12-idempotency]].
- **Retries and backoff** — why retries need delays that grow, and which errors to retry. See [[c12-retries]] and [[c12-exponential-backoff]].
- **`ConcurrentHashMap` and `CompletableFuture`** — used for the thread-safe duplicate check. See [[c3-concurrenthashmap]] and [[c3-completablefuture]].

## The intuition: a post room

Think of a company's post room. Departments drop off letters with a name and a note of what kind of letter it is. The post room looks up how the person likes to be reached — some want paper mail, some only email — fills in a standard letter template, and hands it to a courier. If the courier cannot deliver today, the post room tries again tomorrow, and the day after, and after a few failures puts the letter in a "could not deliver" tray for a human to look at. And the post room keeps a ledger, so when the same department accidentally drops off the same letter twice, the clerk says "already sent that one".

Every piece of that maps to a class: the drop-off slip is the **request**, the template folder is the **template store**, the address book with preferences is the **user directory**, each courier company is a **channel sender**, the retry rule is the **retry policy**, the "could not deliver" tray is the **dead-letter** list, and the ledger is the **idempotency record**.

The analogy stops at one point: a post room handles one letter at a time. A notification service handles many at once, and the "already sent?" check has to be safe when two clerks look at the ledger at the same instant.

## Step 1: Clarify the requirements

| Question | Assumed answer | Why it matters |
|---|---|---|
| Which channels? | Email, SMS, push; more later (chat apps, in-app inbox) | A channel interface, one implementation each |
| Who triggers notifications? | Other modules, by publishing events or calling the service | An event subscription (Observer) and a direct API |
| Message content? | Templates per channel with variables; no free text from callers | A template store and a renderer that fails on missing variables |
| User control? | Users can opt out of marketing per channel; security and transactional messages always go | Categories on requests; preference checks per category |
| Delivery guarantee? | Each notification at most once per channel per user, retried on transient failures | Idempotency keys, retry policy, failure classification |
| Sync or async? | Callers should not wait for providers in production; the demo runs synchronously for clarity | An executor or queue in front of the service (discussed below) |
| Scheduling, digests, rate limits? | Out of scope at first; extensions | Places to hook them in later |

**Functional requirements:** accept a notification request (user, template, variables, channels, category, idempotency key); resolve which channels to use for that user; render the message for each; send through the right provider; retry transient failures with backoff; record the outcome of every channel; dead-letter what cannot be delivered.

**Non-functional requirements:** no duplicate messages when a request or event is repeated, even concurrently; a bad template sends nothing rather than a half-filled message; one slow or failing channel does not block the others (in the asynchronous version); adding a channel or provider touches one class.

## Step 2: Identify the entities

- **NotificationRequest** — an immutable description of one notification: idempotency key, user, template, variables, channels, category. Built with a **Builder** because most fields are optional or have defaults.
- **Channel** and **Category** — enums.
- **TemplateStore** — templates per channel, and the renderer that fills `{{name}}`-style placeholders.
- **User** and **UserDirectory** — addresses per channel and opt-outs; the directory answers "may we use this channel for this category?"
- **ChannelSender** — the **strategy** interface for a delivery provider; one implementation per channel (or per provider).
- **SendResult** — what a provider said: `Sent`, `Retryable` or `Permanent`. A sealed interface, so the service handles every case.
- **RetryPolicy** — attempts and delays.
- **Delivery** — the recorded outcome for one channel: status, attempts, detail.
- **NotificationService** — the facade that runs the pipeline and owns the idempotency record and the dead letters.
- **EventBus** — a minimal **Observer** hub that lets other modules publish `OrderShipped` without depending on the notification module.

## Step 3: Assign responsibilities and draw the classes

| Responsibility | Owner | Reason |
|---|---|---|
| Validate a request has what it needs | `NotificationRequest.Builder.build` | Invalid requests never exist as objects |
| Detect duplicates | `NotificationService.send` | It owns the record of processed keys |
| Decide which channels are allowed | `UserDirectory.skipReason` | It has addresses and preferences |
| Produce the text | `TemplateStore.render` | It has the templates |
| Talk to a provider | `ChannelSender` implementations | Provider APIs differ; the rest of the code must not care |
| Decide whether to retry and how long to wait | `RetryPolicy` plus the result type | The provider says *what* happened; the policy says *what to do* |
| Record outcomes and dead letters | `NotificationService` | One place to look when a user says "I never got it" |

```mermaid title="Notification module classes"
classDiagram
    class NotificationService {
        -senders: Map
        -processed: ConcurrentHashMap
        +send(NotificationRequest) List~Delivery~
        -deliver(req)
        -sendWithRetry(key, sender, msg)
    }
    class NotificationRequest {
        <<record>>
        +builder() Builder
    }
    class ChannelSender {
        <<interface>>
        +channel() Channel
        +send(Message) SendResult
    }
    class EmailSender
    class SmsSender
    class PushSender
    class TemplateStore {
        +render(templateId, channel, vars) String
    }
    class UserDirectory {
        +skipReason(user, channel, category) String
    }
    class RetryPolicy {
        +maxAttempts: int
        +delayBefore(attempt) long
    }
    class EventBus {
        +subscribe(listener)
        +publish(event)
    }
    ChannelSender <|.. EmailSender
    ChannelSender <|.. SmsSender
    ChannelSender <|.. PushSender
    NotificationService --> ChannelSender
    NotificationService --> TemplateStore
    NotificationService --> UserDirectory
    NotificationService --> RetryPolicy
    EventBus ..> NotificationService : subscriber calls send
```

What to notice: `NotificationService` knows channels only as entries in a map from `Channel` to `ChannelSender`. Adding a WhatsApp channel means a new enum constant, a new sender and template versions — the pipeline code does not change. In the runnable demo, all three senders are one `ScriptedSender` class that replays scripted results, which is exactly what a test double for a provider should be.

## Step 4: Walk through the pipeline

```mermaid title="One request through the pipeline"
flowchart LR
    E["OrderShipped event"] --> B["EventBus subscriber builds request"]
    B --> D{"Key seen before?"}
    D -->|"yes"| R["Return the earlier result"]
    D -->|"no"| U["Look up user"]
    U --> T["Render every channel"]
    T --> P{"Channel allowed?"}
    P -->|"no"| S["Record SKIPPED"]
    P -->|"yes"| X["Send with retry"]
    X --> O{"Result"}
    O -->|"Sent"| OK["Record SENT"]
    O -->|"Permanent"| F["Record FAILED"]
    O -->|"Retryable, attempts left"| X
    O -->|"Retryable, none left"| DL["Dead-letter"]
```

The order is deliberate. The duplicate check is first, so a repeat costs nothing. Rendering happens for **every** channel before **any** is sent, so a template bug (a missing variable) fails the whole request instead of sending the email and then failing on the SMS. Preferences are checked per channel, so one opted-out channel does not stop the others.

## The implementation

Everything sits inside `public class NotificationDemo { ... }`, with these imports at the top: `java.util.*`, `java.util.concurrent.*`, `java.util.concurrent.atomic.*`, `java.util.function.*` and `java.util.regex.*`.

### Requests, messages and results

```java title="NotificationDemo.java (part 1: requests, messages and results)"
enum Channel { EMAIL, SMS, PUSH }
enum Category { TRANSACTIONAL, MARKETING }

record NotificationRequest(String idempotencyKey, String userId, String templateId,
                           Map<String, String> vars, Set<Channel> channels,
                           Category category) {
    static Builder builder() { return new Builder(); }

    static final class Builder {
        private String key, userId, templateId;
        private final Map<String, String> vars = new LinkedHashMap<>();
        private final Set<Channel> channels = EnumSet.noneOf(Channel.class);
        private Category category = Category.TRANSACTIONAL;

        Builder key(String k) { key = k; return this; }
        Builder user(String u) { userId = u; return this; }
        Builder template(String t) { templateId = t; return this; }
        Builder var(String name, String value) { vars.put(name, value); return this; }
        Builder channels(Channel... cs) { channels.addAll(List.of(cs)); return this; }
        Builder category(Category c) { category = c; return this; }

        NotificationRequest build() {
            Objects.requireNonNull(key, "idempotency key is required");
            Objects.requireNonNull(userId, "user is required");
            Objects.requireNonNull(templateId, "template is required");
            if (channels.isEmpty()) throw new IllegalArgumentException("no channels");
            return new NotificationRequest(key, userId, templateId, Map.copyOf(vars),
                    Set.copyOf(channels), category);
        }
    }
}

record Message(Channel channel, String address, String body) {}

sealed interface SendResult permits Sent, Retryable, Permanent {}
record Sent(String providerId) implements SendResult {}
record Retryable(String reason) implements SendResult {}
record Permanent(String reason) implements SendResult {}

enum Status { SENT, FAILED, SKIPPED, DEAD_LETTERED }
record Delivery(Channel channel, Status status, int attempts, String detail) {
    @Override public String toString() {
        return channel + " " + status + " after " + attempts + " attempt(s): " + detail;
    }
}
```

The **Builder** earns its place here: a request has six fields, several with defaults, and some combinations are invalid (no channels, no key). `build()` checks them once, and the record it returns is immutable (`Map.copyOf`, `Set.copyOf`), so nothing downstream can modify a request that another thread is also reading.

`SendResult` is a **sealed interface** with three records. The distinction between `Retryable` and `Permanent` is the most important modelling decision in the module. A 503 from an email provider, a timeout or a rate-limit response means "try again later". An invalid phone number, an unregistered push token or a message rejected as malformed means "trying again will never work" — retrying wastes money, and for push and SMS can get your sender flagged. The provider adapter (the `ChannelSender` implementation) is the right place to translate provider-specific error codes into these two buckets.

### Templates, users and preferences

```java title="NotificationDemo.java (part 2: templates, users and preferences)"
static final class TemplateStore {
    private final Map<String, Map<Channel, String>> templates = new HashMap<>();
    private static final Pattern VAR = Pattern.compile("\\{\\{(\\w+)}}");

    void add(String id, Map<Channel, String> bodies) { templates.put(id, bodies); }

    /** Fails if a placeholder has no value, rather than sending "Hi {{name}}". */
    String render(String templateId, Channel ch, Map<String, String> vars) {
        String body = templates.getOrDefault(templateId, Map.of()).get(ch);
        if (body == null) throw new IllegalArgumentException(
                "template " + templateId + " has no " + ch + " version");
        Matcher m = VAR.matcher(body);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = vars.get(m.group(1));
            if (value == null) throw new IllegalArgumentException(
                    "missing variable " + m.group(1) + " for " + templateId);
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }
}

record User(String id, Map<Channel, String> addresses,
            Set<Channel> marketingOptOuts) {}

static final class UserDirectory {
    private final Map<String, User> users = new HashMap<>();
    void add(User u) { users.put(u.id(), u); }
    User get(String id) { return users.get(id); }

    /** Why a channel must be skipped for this user, or null if it may be used. */
    String skipReason(User u, Channel ch, Category cat) {
        if (!u.addresses().containsKey(ch)) return "no " + ch + " address";
        if (cat == Category.MARKETING && u.marketingOptOuts().contains(ch))
            return "opted out of marketing " + ch;
        return null;
    }
}
```

The renderer refuses to send a message with an unfilled placeholder. "Hi {{name}}" in a customer's inbox is embarrassing; "Your code is {{code}}" is a real failure. `Matcher.quoteReplacement` matters too: without it, a variable containing `$` (a price) would be misread as a regex group reference.

`skipReason` returns a reason rather than a boolean, because "why didn't I get it?" is the most common support question, and the answer should be in the delivery record. **Categories** carry the policy: transactional messages (receipts, password resets, security alerts) ignore marketing opt-outs, because users must receive them and because regulations on marketing consent generally do not apply to them; marketing messages respect them.

### Senders and the retry policy

```java title="NotificationDemo.java (part 3: channel senders and retry policy)"
interface ChannelSender {
    Channel channel();
    SendResult send(Message m);
}

/** A fake provider that replays a script of results, then succeeds. */
static final class ScriptedSender implements ChannelSender {
    private final Channel channel;
    private final Deque<SendResult> script;
    private final AtomicInteger calls = new AtomicInteger();
    final List<String> delivered = Collections.synchronizedList(new ArrayList<>());

    ScriptedSender(Channel channel, SendResult... script) {
        this.channel = channel;
        this.script = new ArrayDeque<>(List.of(script));
    }
    public Channel channel() { return channel; }
    public synchronized SendResult send(Message m) {
        int n = calls.incrementAndGet();
        SendResult r = script.isEmpty() ? new Sent(channel + "-" + n) : script.poll();
        if (r instanceof Sent) delivered.add(m.address() + " <- " + m.body());
        return r;
    }
    int calls() { return calls.get(); }
}

interface Sleeper { void sleep(long millis); }

static final class RetryPolicy {
    final int maxAttempts;
    final long baseDelayMillis;
    RetryPolicy(int maxAttempts, long baseDelayMillis) {
        this.maxAttempts = maxAttempts;
        this.baseDelayMillis = baseDelayMillis;
    }
    /** Exponential backoff: base, 2 x base, 4 x base, ... (jitter omitted for determinism). */
    long delayBefore(int attempt) { return baseDelayMillis << (attempt - 2); }
}
```

The retry policy uses **exponential backoff**: wait 1 s before the second attempt, 2 s before the third, 4 s before the fourth. Growing delays give a struggling provider room to recover instead of hammering it at a steady rate. Production code adds **jitter** — a random fraction of the delay — so that a thousand messages that failed together do not all retry in the same millisecond ([[c12-jitter]]); it is left out here only to keep the output deterministic.

The `Sleeper` interface is a test seam. The service never calls `Thread.sleep` directly; the demo passes a function that adds the delay to a virtual clock, so the test runs instantly and can assert exactly how long the service *would* have waited.

### The service

```java title="NotificationDemo.java (part 4: the NotificationService)"
static final class NotificationService {
    private final TemplateStore templates;
    private final UserDirectory users;
    private final Map<Channel, ChannelSender> senders = new EnumMap<>(Channel.class);
    private final RetryPolicy retry;
    private final Sleeper sleeper;
    private final ConcurrentHashMap<String, CompletableFuture<List<Delivery>>> processed =
            new ConcurrentHashMap<>();
    final List<String> deadLetters = Collections.synchronizedList(new ArrayList<>());

    NotificationService(TemplateStore t, UserDirectory u, List<ChannelSender> s,
                        RetryPolicy retry, Sleeper sleeper) {
        this.templates = t; this.users = u; this.retry = retry; this.sleeper = sleeper;
        for (ChannelSender cs : s) senders.put(cs.channel(), cs);
    }

    /** Idempotent: the first caller with a key does the work; later callers get its result. */
    List<Delivery> send(NotificationRequest req) {
        CompletableFuture<List<Delivery>> mine = new CompletableFuture<>();
        CompletableFuture<List<Delivery>> existing =
                processed.putIfAbsent(req.idempotencyKey(), mine);
        if (existing != null) return existing.join();
        try {
            List<Delivery> result = deliver(req);
            mine.complete(result);
            return result;
        } catch (RuntimeException e) {
            processed.remove(req.idempotencyKey());   // allow a corrected retry
            mine.completeExceptionally(e);
            throw e;
        }
    }

    private List<Delivery> deliver(NotificationRequest req) {
        User user = users.get(req.userId());
        if (user == null) throw new IllegalArgumentException("unknown user " + req.userId());
        // Render every channel first so a bad template sends nothing at all.
        Map<Channel, String> bodies = new EnumMap<>(Channel.class);
        for (Channel ch : req.channels()) {
            bodies.put(ch, templates.render(req.templateId(), ch, req.vars()));
        }
        List<Delivery> out = new ArrayList<>();
        for (Channel ch : bodies.keySet()) {
            String skip = users.skipReason(user, ch, req.category());
            if (skip != null) {
                out.add(new Delivery(ch, Status.SKIPPED, 0, skip));
                continue;
            }
            Message m = new Message(ch, user.addresses().get(ch), bodies.get(ch));
            out.add(sendWithRetry(req.idempotencyKey(), senders.get(ch), m));
        }
        return out;
    }

    private Delivery sendWithRetry(String key, ChannelSender sender, Message m) {
        List<Long> waits = new ArrayList<>();
        for (int attempt = 1; ; attempt++) {
            if (attempt > 1) {
                long d = retry.delayBefore(attempt);
                waits.add(d);
                sleeper.sleep(d);
            }
            SendResult r = sender.send(m);
            if (r instanceof Sent s) {
                return new Delivery(m.channel(), Status.SENT, attempt,
                        s.providerId() + (waits.isEmpty() ? "" : " waits " + waits));
            }
            if (r instanceof Permanent p) {
                return new Delivery(m.channel(), Status.FAILED, attempt, p.reason());
            }
            if (attempt == retry.maxAttempts) {
                deadLetters.add(key + "/" + m.channel());
                return new Delivery(m.channel(), Status.DEAD_LETTERED, attempt,
                        ((Retryable) r).reason() + " waits " + waits);
            }
        }
    }
}
```

**Idempotency** is handled with a `ConcurrentHashMap` of futures. The first caller for a key installs its own empty `CompletableFuture` with `putIfAbsent`, which is atomic: of eight threads racing, exactly one sees `null` and does the work. The other seven get the winner's future and `join()` it, so they block until the result is ready and then return the same deliveries. This is stronger than a plain `Set<String>` of seen keys, which would make the losers return immediately with nothing to show. If the work throws (bad template, unknown user), the entry is removed so that a corrected request with the same key can succeed.

`sendWithRetry` loops until one of three exits: sent, permanently failed, or out of attempts. Only the last writes a **dead letter** — a record that this notification could not be delivered and needs a person or a later replay to deal with it. Permanent failures are not dead-lettered here because replaying them cannot help; they are recorded as `FAILED` and should trigger a clean-up (for example, deleting the stale push token).

### Events and a run

```java title="NotificationDemo.java (part 5: events, scenario and tests)"
record OrderShipped(String orderId, String userId, String carrier) {}

static final class EventBus {
    private final List<Consumer<OrderShipped>> subscribers = new ArrayList<>();
    void subscribe(Consumer<OrderShipped> s) { subscribers.add(s); }
    void publish(OrderShipped e) { subscribers.forEach(s -> s.accept(e)); }
}

static int passed = 0, failed = 0;
static void check(String name, boolean ok) {
    System.out.println((ok ? "PASS " : "FAIL ") + name);
    if (ok) passed++; else failed++;
}

public static void main(String[] args) throws Exception {
    TemplateStore templates = new TemplateStore();
    templates.add("shipped", Map.of(
            Channel.EMAIL, "Hi {{name}}, order {{order}} is on its way with {{carrier}}.",
            Channel.SMS, "Order {{order}} shipped ({{carrier}}).",
            Channel.PUSH, "Your order {{order}} has shipped"));
    templates.add("sale", Map.of(
            Channel.EMAIL, "{{name}}, 20% off this weekend",
            Channel.SMS, "20% off this weekend"));

    UserDirectory users = new UserDirectory();
    users.add(new User("u1", Map.of(Channel.EMAIL, "ana@example.com",
            Channel.SMS, "+15550101", Channel.PUSH, "device-7"), Set.of()));
    users.add(new User("u2", Map.of(Channel.EMAIL, "ben@example.com"),
            Set.of(Channel.EMAIL)));

    ScriptedSender email = new ScriptedSender(Channel.EMAIL);
    ScriptedSender sms = new ScriptedSender(Channel.SMS,
            new Retryable("HTTP 503"), new Retryable("timeout"));
    ScriptedSender push = new ScriptedSender(Channel.PUSH,
            new Permanent("device token no longer registered"));
    AtomicLong virtualClock = new AtomicLong();
    NotificationService svc = new NotificationService(templates, users,
            List.of(email, sms, push), new RetryPolicy(4, 1000), virtualClock::addAndGet);

    EventBus bus = new EventBus();
    bus.subscribe(e -> {
        List<Delivery> ds = svc.send(NotificationRequest.builder()
                .key("shipped:" + e.orderId()).user(e.userId()).template("shipped")
                .var("name", "Ana").var("order", e.orderId()).var("carrier", e.carrier())
                .channels(Channel.EMAIL, Channel.SMS, Channel.PUSH).build());
        System.out.println("event " + e.orderId() + ":");
        ds.forEach(d -> System.out.println("  " + d));
    });

    bus.publish(new OrderShipped("A-1001", "u1", "DHL"));
    bus.publish(new OrderShipped("A-1001", "u1", "DHL"));   // redelivered event

    System.out.println("marketing to u2:");
    svc.send(NotificationRequest.builder().key("sale:2026-w50:u2").user("u2")
            .template("sale").var("name", "Ben").channels(Channel.EMAIL, Channel.SMS)
            .category(Category.MARKETING).build())
        .forEach(d -> System.out.println("  " + d));

    System.out.println("missing variable:");
    try {
        svc.send(NotificationRequest.builder().key("bad-1").user("u1").template("shipped")
                .var("order", "A-1002").channels(Channel.EMAIL).build());
    } catch (IllegalArgumentException e) {
        System.out.println("  rejected: " + e.getMessage());
    }

    System.out.println("email provider down:");
    ScriptedSender deadEmail = new ScriptedSender(Channel.EMAIL,
            new Retryable("HTTP 503"), new Retryable("HTTP 503"),
            new Retryable("HTTP 503"), new Retryable("HTTP 503"));
    NotificationService svc2 = new NotificationService(templates, users,
            List.of(deadEmail), new RetryPolicy(4, 1000), ms -> {});
    svc2.send(NotificationRequest.builder().key("shipped:A-1003").user("u1")
            .template("shipped").var("name", "Ana").var("order", "A-1003")
            .var("carrier", "UPS").channels(Channel.EMAIL).build())
        .forEach(d -> System.out.println("  " + d));
    System.out.println("  dead letters: " + svc2.deadLetters);

    // Eight threads race to send the same notification.
    ScriptedSender raceEmail = new ScriptedSender(Channel.EMAIL);
    NotificationService svc3 = new NotificationService(templates, users,
            List.of(raceEmail), new RetryPolicy(4, 1000), ms -> {});
    ExecutorService pool = Executors.newFixedThreadPool(8);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<List<Delivery>>> futures = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
        futures.add(pool.submit(() -> {
            start.await();
            return svc3.send(NotificationRequest.builder().key("otp:u1:42").user("u1")
                    .template("shipped").var("name", "Ana").var("order", "A-9")
                    .var("carrier", "DHL").channels(Channel.EMAIL).build());
        }));
    }
    start.countDown();
    Set<List<Delivery>> distinct = new HashSet<>();
    for (Future<List<Delivery>> f : futures) distinct.add(f.get());
    pool.shutdown();

    System.out.println("Tests:");
    check("email delivered once despite the redelivered event", email.calls() == 1);
    check("SMS retried twice then sent", sms.calls() == 3);
    check("permanent push failure is not retried", push.calls() == 1);
    check("backoff waited 1000 + 2000 ms of virtual time", virtualClock.get() == 3000);
    check("dead-lettered after 4 attempts", deadEmail.calls() == 4);
    check("8 concurrent sends -> 1 provider call", raceEmail.calls() == 1);
    check("all 8 callers saw the same result", distinct.size() == 1);
    System.out.println("delivered: " + email.delivered);
    System.out.println(passed + " passed, " + failed + " failed");
}
```

```output
event A-1001:
  EMAIL SENT after 1 attempt(s): EMAIL-1
  SMS SENT after 3 attempt(s): SMS-3 waits [1000, 2000]
  PUSH FAILED after 1 attempt(s): device token no longer registered
event A-1001:
  EMAIL SENT after 1 attempt(s): EMAIL-1
  SMS SENT after 3 attempt(s): SMS-3 waits [1000, 2000]
  PUSH FAILED after 1 attempt(s): device token no longer registered
marketing to u2:
  EMAIL SKIPPED after 0 attempt(s): opted out of marketing EMAIL
  SMS SKIPPED after 0 attempt(s): no SMS address
missing variable:
  rejected: missing variable name for shipped
email provider down:
  EMAIL DEAD_LETTERED after 4 attempt(s): HTTP 503 waits [1000, 2000, 4000]
  dead letters: [shipped:A-1003/EMAIL]
Tests:
PASS email delivered once despite the redelivered event
PASS SMS retried twice then sent
PASS permanent push failure is not retried
PASS backoff waited 1000 + 2000 ms of virtual time
PASS dead-lettered after 4 attempts
PASS 8 concurrent sends -> 1 provider call
PASS all 8 callers saw the same result
delivered: [ana@example.com <- Hi Ana, order A-1001 is on its way with DHL.]
7 passed, 0 failed
```

## Dry run: what each line shows

- **First `OrderShipped` event.** The subscriber builds a request with key `shipped:A-1001`. Email succeeds first time. SMS is scripted to fail with a 503 and then a timeout; the service waits 1,000 ms and 2,000 ms of virtual time and the third attempt succeeds. Push gets a permanent "token no longer registered" and is not retried.
- **Same event again.** Message brokers commonly deliver at least once, so the same event can arrive twice. The key derives from the order ID, so the second `send` finds the first future and returns the same three deliveries. The provider call counts prove nothing was sent again: email 1 call, SMS 3, push 1.
- **Marketing to Ben.** Ben has opted out of marketing email and has no phone number, so both channels are skipped with a reason, and no provider is called.
- **Missing variable.** The template needs `{{name}}`, and the request did not provide it. Nothing is sent on any channel, and the key is released.
- **Provider down.** Four attempts, waits of 1, 2 and 4 seconds, then a dead letter keyed by request and channel.
- **Eight concurrent sends.** Eight threads start together with the same key `otp:u1:42`. One provider call is made, and all eight callers receive equal results.

```quiz
Q: An email provider returns "mailbox does not exist" for an address. What should the notification service do?
- [ ] Retry with exponential backoff, because all provider errors might be temporary
- [x] Record a permanent failure without retrying, and flag the address so future sends skip it
- [ ] Put the message in the dead-letter queue so it can be replayed later
- [ ] Switch to SMS automatically and report success
> A non-existent mailbox will not exist on the fifth attempt either. Retrying wastes provider quota and can damage the sender's reputation with mail providers, which watch bounce rates. Dead letters are for messages that might succeed on replay once something is fixed. Falling back to another channel can be a valid product feature, but it must be an explicit policy, not a silent replacement reported as success.
```

## Delivery guarantees and idempotency

"Send exactly once" is the requirement everyone states and nobody can fully guarantee, because the service and the provider are separate systems. Consider the moment after the provider has accepted an email but before the service has recorded that it did:

| If the service records "sent"... | and crashes... | then after restart it... | Result |
|---|---|---|---|
| **before** calling the provider | after recording, before the call | believes it sent; does not retry | Message lost: **at most once** |
| **after** the provider confirms | after the call, before recording | does not know; sends again | Possible duplicate: **at least once** |

There is no ordering of two separate actions that avoids both outcomes. The practical answer is **at least once, plus de-duplication wherever possible**:

- **Deduplicate requests** at the service with an idempotency key, as the demo does. This removes duplicates caused by callers and event redelivery.
- **Pass an idempotency key to the provider** when its API supports one, so that the provider removes duplicates caused by the service's own retries.
- **Accept rare duplicates** for the gap that remains, and choose by category: a duplicate "your parcel shipped" is harmless; a duplicate one-time password is confusing but safe; a duplicate "you were charged $500" is alarming, so such messages deserve the extra effort.

A good idempotency key comes from the business event, not from the attempt: `shipped:A-1001` is the same however many times the event is delivered, whereas a random UUID generated inside the subscriber would be new every time and dedupe nothing.

```quiz
Q: An order service publishes `OrderShipped` to a message broker with at-least-once delivery, and a subscriber calls the notification service. Which idempotency key prevents duplicate emails when the event is redelivered?
- [ ] A new random UUID created by the subscriber for each call
- [ ] The current timestamp in milliseconds
- [x] A key derived from the event, such as "shipped:" plus the order ID
- [ ] The user's email address
> The key must be identical for every delivery of the same event and different for different events. A UUID or timestamp created on each call changes on redelivery, so nothing is deduplicated. The email address is the same for every notification to that user, so it would wrongly block a second, genuinely different notification. The order ID plus the event type identifies "this shipment notification" exactly.
```

## Synchronous, asynchronous and durable

The demo sends inside the caller's thread, which is easy to read and test but wrong for production: a checkout request would wait for three providers, including retries measured in seconds.

| Design | Latency for the caller | Survives a crash? | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Synchronous in the caller's thread | Sum of all provider calls and retries | Nothing in flight is lost, because the caller sees the error | Lowest | A slow provider slows the business request | Scripts, admin tools, tests |
| In-process executor (thread pool and in-memory queue) | Near zero | No — queued notifications vanish on restart | Low | Queue can fill under a provider outage; needs a bound and a rejection policy | A modular monolith where an occasional lost notification is acceptable |
| Durable queue or outbox, separate workers | Near zero | Yes — work is persisted before acknowledging | Higher: broker or table, workers, monitoring | Backlog grows during outages and drains after | Anything user-visible at scale; the usual production answer |

The step from the second to the third row is exactly the step from this lesson to [[d10-notification-system]]: requests are written to a durable store (often in the same database transaction as the business change, using the **transactional outbox** pattern from [[c11-transactional-outbox]]), workers per channel consume them, and dead letters become a real queue with a replay tool. The classes in this lesson survive the move unchanged — the workers call the same `deliver` logic.

Separating channels matters in every asynchronous version. If one thread pool sends all channels, a slow SMS provider fills the pool and delays emails too. Giving each channel its own bounded pool or queue is the **bulkhead** idea from [[c12-bulkheads]].

## Back-of-the-envelope: how big is the idempotency record?

Suppose a product has 20 million users who receive on average 3 notifications a day, each to 1.5 channels.

- Requests per day: 20,000,000 × 3 = 60 million. Per second on average: 60,000,000 ÷ 86,400 ≈ 700. Traffic is not flat; assuming the busiest hour carries three times the average, peak is about 2,100 requests per second.
- Provider sends per second at peak: 2,100 × 1.5 ≈ 3,200.
- Idempotency keys stored per day: 60 million. At about 100 bytes per entry (a 40-byte key plus map and object overhead, an assumption that depends heavily on the store), that is 6 GB per day.

The in-memory map in the demo keeps keys forever, so it would exhaust memory within days. Two fixes are standard: give keys a **time to live** (a retry or redelivery after 24 to 72 hours is unlikely, so keys can expire — see [[c12-idempotency-ttl]]), and keep them in a shared store such as a database table with a unique constraint or a cache with expiry, so that every instance of the service sees the same record.

```quiz
Q: Using the assumptions above, roughly how much memory would idempotency keys need if each key is kept for 48 hours?
- [ ] About 600 MB
- [ ] About 6 GB
- [x] About 12 GB
- [ ] About 120 GB
> 60 million keys a day × 2 days = 120 million keys. At roughly 100 bytes each, 120,000,000 × 100 B = 12,000,000,000 B ≈ 12 GB. That is too much for one application server's heap, which is why the record moves to a shared store with expiry. The figure is only as good as the 100-byte assumption; measure the real per-entry cost of your store before sizing it.
```

## Failure walkthroughs

**The SMS provider is down for an hour.** Each SMS request is attempted four times over about seven seconds and then dead-lettered. Email and push continue normally, because each channel is sent and recorded independently. After the outage, an operator replays the dead-letter list; because replays go through `send` with the same keys, any message that did get through before the outage is not resent. A better design adds a **second SMS provider** behind the same `ChannelSender` interface — a failover sender that tries provider B when A returns retryable errors — and a circuit breaker ([[c12-circuit-breakers]]) so the service stops calling a provider that is clearly down.

**The service crashes in the middle of a request.** In the in-memory design, the idempotency record is lost with the process. When the event is redelivered after restart, the service has no memory of it and sends every channel again — including the email that did go out. This is the at-least-once trade made visible. A durable idempotency store fixes the redelivery case; the provider-side key narrows the remaining gap.

**The preferences store is unreachable.** The service cannot tell whether a user opted out. For marketing, **fail closed**: skip the message, because sending to someone who opted out can break the law in many countries and certainly breaks trust. For a security alert, **fail open**: send it, because a user who misses "new login from another country" is worse off than one who receives an unwanted alert.

**A template is deployed with a typo in a variable name.** Every request for that template fails at render time with a clear message, nothing is sent, and the keys are released so that the requests can be replayed once the template is fixed. Sending "Hi {{nmae}}" to a million users would have been the alternative.

## Extending the design

| Extension | Change |
|---|---|
| New channel (chat app, in-app inbox) | New `Channel` value, a `ChannelSender` implementation and template versions |
| Second provider for a channel | A `FailoverSender` that wraps two senders — Decorator or Composite over `ChannelSender` |
| Per-user rate limit ("at most 3 marketing pushes a day") | A check before sending, using a limiter like [[d3-rate-limiter-lld]] keyed by user and category |
| Quiet hours | `UserDirectory` returns "defer until 08:00 local time"; deferred requests go to a scheduler |
| Digests ("5 new comments") | Collect events per user over a window and send one templated summary |
| Priorities | Separate queues per priority, so a marketing blast cannot delay one-time passwords ([[c12-priority-lanes]]) |
| Delivery receipts and analytics | Providers call back with "delivered", "opened" or "bounced"; update the `Delivery` record by provider ID |
| Localisation | Templates keyed by template ID, channel and locale, with a fallback locale |

## In real systems

Most companies buy the last mile — an email delivery service, an SMS gateway, Apple Push Notification service (APNs) for iOS and Firebase Cloud Messaging (FCM) for Android — and build the layer in this lesson themselves, because preferences, templates, categories and de-duplication are product decisions. Email deliverability adds its own discipline: sender authentication records (SPF, DKIM, DMARC), bounce and complaint handling, and separate sending streams for transactional and marketing mail so that a marketing campaign's complaints do not hurt password-reset delivery. Push tokens expire and change, so permanent failures from APNs or FCM should remove the token. Regulations differ by country on marketing consent and on unsubscribe links; the category field is where those rules attach.

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Channel implementations | Strategy per channel in a map | `switch` on channel inside the service | Never for more than two channels |
| Request construction | Builder producing an immutable record | Telescoping constructors or setters | Very small requests with no optional fields |
| Event intake | In-process Observer bus | Direct calls from business code | One or two call sites; or a real broker at scale |
| Duplicate check | `ConcurrentHashMap` of futures | `Set` of seen keys; database unique constraint | Database constraint as soon as there is more than one instance |
| Retry | Exponential backoff, failure classes | Fixed delay; no retry | Fixed delay for a single internal dependency with known recovery time |
| Rendering | All channels before sending any | Render each channel just before sending | Channels with very different templates owned by different teams |

## Common mistakes

**One `EmailService` class with `if (sms) ... else if (push)`.** Every new channel edits the same method and risks breaking the others. Use a sender interface.

**Retrying every error.** Permanent errors waste money and reputation. Classify, and retry only transient ones.

**Retrying immediately in a tight loop.** It turns a provider's brief overload into a sustained one. Back off exponentially, with jitter.

**Generating the idempotency key per attempt.** It deduplicates nothing. Derive it from the business event.

**Ignoring the category.** Applying marketing opt-outs to a password reset locks users out; ignoring them for marketing breaks consent rules.

**Sending from the request thread in production.** Users wait for SMS providers. Queue the work and return.

**Unbounded in-memory queues.** During an outage they grow until the process runs out of memory, and then everything is lost at once. Bound them and decide what happens when full.

> [!MISTAKE] Promising "exactly once"
> Interviewers often push: "Can you guarantee the user gets the message exactly once?" The strong answer explains the gap between sending and recording, chooses at-least-once with idempotency keys at both the service and the provider, and states which message types can tolerate a rare duplicate.

## Interview perspective

In a 45-minute LLD round, spend about five minutes on requirements (channels, categories, preferences, guarantees), ten on classes, fifteen coding the pipeline and one sender, and the rest on retries, duplicates and the move to asynchronous delivery.

> [!INTERVIEW] What a strong answer sounds like
> "Business code publishes events; a subscriber builds an immutable request with an idempotency key derived from the event. The service deduplicates on that key atomically, renders every channel first, checks preferences per channel and category, then sends through a `ChannelSender` strategy. Providers' errors are mapped to retryable or permanent; retryable ones get exponential backoff with jitter and end in a dead-letter queue. In production the send runs on per-channel workers behind a durable queue, and the idempotency store moves to a database with a TTL."

Questions you will hear:

- **How do you add a new channel?** New sender plus templates; the service does not change. Show the map.
- **How do you avoid sending duplicates?** Event-derived keys, atomic check, provider-side keys, and the honest limit of at-least-once.
- **Which failures do you retry?** Timeouts, 5xx, throttling; not invalid addresses or rejected content.
- **What if a provider is down for hours?** Backoff, dead letter, replay; failover provider; circuit breaker.
- **How do you respect preferences?** Per channel and category; fail closed for marketing, open for security.
- **How do you keep one slow channel from delaying others?** Separate queues or pools per channel.
- **How would this scale to millions per minute?** Durable queue, horizontally scaled workers, shared idempotency store, provider rate limits — the high-level design.

Candidates lose points by designing only the happy path, by retrying everything, and by claiming exactly-once delivery.

## Practice

### Exercise 1 (easy): a chat-app channel

Add a `CHAT` channel whose sender posts to a chat webhook. What changes, and what does not?

> [!HINT] Hint
> Count the classes you have to edit. The service should not be one of them.

> [!HINT] Solution
> Add `CHAT` to the `Channel` enum; write `ChatSender implements ChannelSender` whose `channel()` returns `CHAT` and whose `send` calls the webhook and maps HTTP 429 and 5xx to `Retryable` and 4xx to `Permanent`; add `CHAT` bodies to the templates that should use it; store users' chat handles under `Channel.CHAT` in `addresses`. Register the sender in the list passed to `NotificationService`. `NotificationService`, `RetryPolicy` and `UserDirectory` are untouched — which is the evidence that the Strategy boundary is in the right place.

### Exercise 2 (medium): jitter without losing determinism

Change `RetryPolicy.delayBefore` to use "full jitter": a random delay between 0 and the exponential value. Keep the test deterministic.

> [!HINT] Hint
> Inject the randomness the same way the sleeping is injected.

> [!HINT] Solution
> Give `RetryPolicy` a `java.util.random.RandomGenerator` (or `java.util.Random`) in its constructor and compute `long cap = baseDelayMillis << (attempt - 2); return random.nextLong(cap + 1);`. In production pass `new Random()`; in tests pass `new Random(42)` so the sequence is fixed, and assert on the recorded waits — or assert only that each wait is between 0 and its cap, which stays true whatever the seed. Full jitter spreads retries evenly over the window, which removes synchronised retry spikes after a shared outage.

### Exercise 3 (hard): asynchronous, per-channel bulkheads

Make `send` return immediately. Each channel gets its own single-threaded executor with a bounded queue of 1,000; when a channel's queue is full, that channel's delivery is recorded as `DEAD_LETTERED` with reason "queue full" while other channels proceed. The idempotency behaviour must not change.

> [!HINT] Hint
> Render and check preferences synchronously, so bad requests still fail fast. Only the provider calls move to the executors. Collect the per-channel futures with `CompletableFuture.allOf` and complete the idempotency future when all are done.

> [!HINT] Solution
> Create `Map<Channel, ThreadPoolExecutor>` with `new ThreadPoolExecutor(1, 1, 0, SECONDS, new ArrayBlockingQueue<>(1000), new ThreadPoolExecutor.AbortPolicy())`. In `deliver`, after rendering and preference checks, for each allowed channel call `CompletableFuture.supplyAsync(() -> sendWithRetry(key, sender, m), executors.get(ch))` inside a `try`; catch `RejectedExecutionException` and use `completedFuture(new Delivery(ch, DEAD_LETTERED, 0, "queue full"))`. Combine skipped deliveries (already complete) and the async ones with `allOf(...).thenApply(v -> list of joins)`, and complete the idempotency future from that stage instead of synchronously. `send` returns the future (change its type to `CompletableFuture<List<Delivery>>`). The sleeper in production must now be a real delay on a scheduler rather than `Thread.sleep` on the channel thread, or one retrying message blocks its whole channel — which is exactly why real systems re-enqueue a message with a "not before" time instead of sleeping. Test with a sender that blocks on a latch: fill the SMS queue, show that email still completes, then release the latch.

## Quick revision {#quick-revision}

- Pipeline: dedupe by key → look up user → render all channels → per channel check preferences → send with retry → record `SENT`, `FAILED`, `SKIPPED` or `DEAD_LETTERED`.
- Patterns: Strategy (`ChannelSender` per channel or provider), Builder (immutable `NotificationRequest`), Observer (event bus to decouple producers), Facade (`NotificationService`).
- Idempotency: key from the business event; `ConcurrentHashMap.putIfAbsent` of a `CompletableFuture` so concurrent duplicates share one result; release the key on failure; TTL and shared store in production.
- Results: `Sent`, `Retryable` (timeouts, 5xx, throttling), `Permanent` (bad address, invalid token). Retry only retryable; exponential backoff with jitter; dead-letter when attempts run out.
- Categories: transactional ignores marketing opt-outs; marketing respects them. Preferences store down → fail closed for marketing, open for security.
- Guarantee: at least once plus de-duplication; exactly-once is not achievable across the service–provider boundary.
- Production: durable queue or outbox, per-channel workers (bulkheads), provider failover and circuit breakers.

## Key takeaways {#key-takeaways}

- A notification service separates what happened from how it is delivered, so channels, providers and templates change without touching business code.
- The Strategy boundary at `ChannelSender` is where new channels and providers plug in; everything else stays the same.
- Idempotency keys must come from the business event, and the duplicate check must be atomic under concurrency.
- Classifying failures as retryable or permanent decides everything about retries, dead letters and provider reputation.
- Exactly-once delivery is not achievable across two systems; at-least-once with de-duplication, chosen per message category, is the honest design.
- The in-process design scales up by putting a durable queue in front and per-channel workers behind, without rewriting the classes.
