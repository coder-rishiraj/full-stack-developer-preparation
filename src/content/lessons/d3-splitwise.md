---
summary: Splitwise is the low-level design problem about shared money. You will model groups, expenses and four ways of splitting a bill, keep an exact ledger of who owes whom without losing a cent to rounding, make repeated requests harmless, and simplify a tangle of debts into a few payments, including why the obvious greedy plan is not always the shortest.
difficulty: intermediate
minutes: 60
objectives:
  - Design the classes for an expense-sharing app and explain which class owns each rule
  - Implement equal, exact and percentage splits as strategies that always add up to the bill, cent for cent
  - Choose between a pairwise ledger, net balances and an append-only expense log, and justify the choice
  - Simplify group debts with a greedy algorithm and explain why it gives at most n - 1 payments but not always the fewest
  - Identify the concurrency and retry hazards in recording an expense and make the operation atomic and idempotent
---

## Introduction

Four friends go on a trip. Ana pays for dinner, Ben pays for a taxi that only three of them took, Cara buys concert tickets that cost different amounts per person, and Dev pays for the apartment, which they agreed to split by room size. At the end of the week nobody remembers who owes whom. An expense-sharing app such as Splitwise solves exactly this: everyone records what they paid and how it should be divided, and the app keeps a running answer to "how much do I owe, and to whom?"

The interview prompt "design Splitwise" is a favourite at fintech and consumer companies because it looks like a toy and is not. It has real **data-modelling** choices (do you store every debt between every pair of people, or just one number per person?), a **correctness** trap that catches most candidates (a $10 bill split three ways is not three times $3.33), a **policy** that varies (equal, exact, percentage, shares), an **algorithmic stretch goal** (settle a whole group with the fewest payments) and **concurrency and retry** problems that appear the moment two phones submit expenses at once.

This lesson follows the method from [[d3-parking-lot]] — clarify, find entities, assign responsibilities, walk the flows, code, extend — and produces a complete Java program you can run. The design stays inside one process; turning it into a distributed service with a database is the job of the high-level design lessons such as [[d10-payment-ledger]].

## Before you start

- **The LLD method** — the five steps used throughout this module are introduced in [[d3-parking-lot]].
- **Strategy pattern** — each split type is a strategy object. See [[d2-strategy]].
- **Facade pattern** — one service class is the only entry point callers use. See [[d2-facade]].
- **Records and maps** — values are Java records, balances live in maps. See [[c1-records]] and [[c1-treemap]].
- **Thread safety basics** — know why "read, compute, write" on shared maps is unsafe without a lock. See [[c3-synchronized]] and [[c3-check-then-act]].
- **Idempotency** — why a retried request must not be applied twice. See [[c12-idempotency]].

## The intuition: a notebook of IOUs

Picture the group keeping a shared notebook. Each time someone pays, they write the bill on a new line: "Ana paid $100 for dinner, split four ways." Nobody erases old lines. To answer "what does Ben owe Ana?" you read every line, add up what Ben owes Ana and subtract what Ana owes Ben.

That notebook is two things at once, and keeping them apart is the heart of the design:

1. The **expense log** — the facts. Who paid, how much, how it was split. These never change once written (a mistake is corrected by a new line, as an accountant would).
2. The **balances** — a summary derived from the facts. "Ben owes Ana $25." You could always recompute it from the log, but reading the whole notebook every time someone opens the app is slow, so the app keeps the summary up to date as each line is added.

If the summary and the log ever disagree, the log wins. That single rule drives most decisions below: expenses are immutable records, balances are updated in the same atomic step as the log, and a "settle up" payment is just another line in the log that moves money the other way.

The analogy stops working in one place. A paper notebook cannot be written by two people at the same instant; an app can. The concurrency section deals with that.

## Step 1: Clarify the requirements

"Design Splitwise" can mean a weekend toy or a product with receipts, currencies and bank transfers. Ask, then write the answers down.

| Question | Assumed answer for this lesson | Why it matters to the design |
|---|---|---|
| Who can share expenses? | Users inside a group; an expense belongs to one group | Validation: every participant must be a member |
| How can a bill be split? | Equal, exact amounts, percentages; shares (weights) as an extension | One strategy per split type behind a common interface |
| Can one expense have several payers? | No, one payer | Keeps the ledger update to "each participant owes the payer" |
| Currencies? | One currency per group | No exchange rates; amounts are integers in cents |
| Do we move real money? | No — "settle up" records a payment made outside the app | No payment provider, but settlements must not overshoot |
| Show what? | Who owes whom (pairwise), each person's net total, and a simplified plan | Decides what the balance sheet stores |
| Edit or delete expenses? | Out of scope at first; discussed as an extension | Immutability is simpler; edits become "reverse and re-add" |
| Duplicate submissions? | A phone may retry after a timeout | Expenses need a client-generated ID for idempotency |

**Functional requirements:** create a group; add an expense with a split; list who owes whom; show each member's net balance; record a settlement; suggest a short list of payments that clears all debts.

**Non-functional requirements:** money is exact (no floating point, no lost cents); balances always add up to zero across the group; a retried request is harmless; two concurrent expenses never corrupt the balances.

> [!INTERVIEW] Say the invariant out loud
> "Across a group, the net balances always sum to zero — every cent someone is owed, someone else owes." Interviewers like hearing an invariant early, because it gives you something to test and something to check when the design changes.

## Step 2: Identify the entities

The nouns in the requirements are the candidate classes.

- **User** — an ID and a display name. Pure data, so a record.
- **Group** — an ID, a name and its members. Data plus one question it can answer: "is this user a member?"
- **Expense** — the immutable fact: ID, group, description, payer, total and the computed share for each participant.
- **SplitMethod** — the rule that turns a total and a list of people into shares. This varies, so it is an interface with one class per rule.
- **BalanceSheet** — the derived summary of who owes whom.
- **Transfer** — "X pays Y this much", used both to display debts and to describe a settlement plan.
- **ExpenseService** — the facade the rest of the app calls. It validates input, records expenses and keeps the sheet in step.

A useful check is to notice what is *not* a class. "Split" in the notes you may have seen elsewhere is often a class holding a user and an amount; here it is simply an entry in the `Map<User, Long>` the strategy returns, because it has no behaviour of its own. "Settlement" is not a separate entity either — it is a transfer recorded against the same sheet.

## Step 3: Assign responsibilities

Each verb goes to the class that has the data it needs.

| Responsibility | Owner | Reason |
|---|---|---|
| Compute each person's share | `SplitMethod` implementation | It knows the rule (equal, exact, percent) and its own inputs |
| Check shares add up to the total | `ExpenseService` (and each strategy) | The service must not trust any strategy blindly; strategies reject bad input early |
| Check participants are members | `ExpenseService` using `Group.contains` | The group knows its members; the service enforces the rule |
| Track who owes whom | `BalanceSheet` | Single owner of the derived state |
| Detect duplicate requests | `ExpenseService` | It owns the expense log keyed by ID |
| Plan a minimal set of payments | A pure function over net balances | No state; easy to test and swap |

```mermaid title="Splitwise classes"
classDiagram
    class ExpenseService {
        -groups: Map
        -expenses: Map
        -sheet: BalanceSheet
        +addGroup(Group)
        +addExpense(id, groupId, what, paidBy, total, participants, SplitMethod) Expense
        +settle(User from, User to, long cents)
        +debts() List~Transfer~
        +netBalances() Map
    }
    class SplitMethod {
        <<interface>>
        +shares(long total, List~User~ participants) Map
    }
    class EqualSplit
    class ExactSplit
    class PercentSplit
    class BalanceSheet {
        -pair: Map
        +addDebt(User debtor, User creditor, long cents)
        +owed(User debtor, User creditor) long
        +debts() List~Transfer~
        +netBalances() Map
    }
    class Expense {
        <<record>>
    }
    class Group {
        <<record>>
    }
    SplitMethod <|.. EqualSplit
    SplitMethod <|.. ExactSplit
    SplitMethod <|.. PercentSplit
    ExpenseService --> BalanceSheet
    ExpenseService --> SplitMethod
    ExpenseService o-- Group
    ExpenseService o-- Expense
```

Notice that `ExpenseService` depends on the `SplitMethod` interface, never on a concrete split. Adding a "split by shares" rule later means writing one new class; the service, the sheet and the expense record do not change. That is the open/closed principle from [[d1-solid]] applied where change is most likely.

## Step 4: Walk through the main flow

Before writing code, trace "Ana adds a $100 dinner split four ways" through the classes.

```mermaid title="Adding an expense"
sequenceDiagram
    participant App
    participant S as ExpenseService
    participant M as EqualSplit
    participant B as BalanceSheet
    App->>S: addExpense("e1", "g1", "dinner", Ana, 10000, [Ana, Ben, Cara, Dev], EqualSplit)
    S->>S: seen "e1" before? no
    S->>S: group exists, Ana is a member
    S->>M: shares(10000, participants)
    M-->>S: Ana 2500, Ben 2500, Cara 2500, Dev 2500
    S->>S: every participant in group, sum == 10000
    S->>S: store Expense e1
    S->>B: addDebt(Ben, Ana, 2500), addDebt(Cara, Ana, 2500), addDebt(Dev, Ana, 2500)
    S-->>App: Expense e1
```

What to notice: every validation happens *before* anything is stored, so a rejected expense leaves no trace. Ana's own share (`addDebt(Ana, Ana, 2500)`) is ignored by the sheet, because owing yourself money is meaningless. And the whole sequence runs while holding the service's lock, so no other request sees half of it.

## Money without lost cents

Before the code, one decision that interviewers watch closely: how to represent money.

A `double` cannot represent $0.10 exactly, because 0.1 has no finite binary expansion. Add enough of them and totals drift by fractions of a cent; compare two totals with `==` and they disagree. Two safe choices remain:

- **Integer minor units** — store cents in a `long`. Addition and comparison are exact; $92 quadrillion fits before overflow. This lesson uses it.
- **`BigDecimal`** — exact decimal arithmetic with explicit rounding modes. Better when you need fractions of a cent (interest, tax rules) or several currencies with different numbers of decimal places.

Integers move the problem to division. $10.00 split three ways is 1000 cents ÷ 3 = 333 remainder 1. If you give everyone 333, the shares add up to 999 and one cent vanishes from the books; the balances no longer sum to zero and the invariant is broken. The fix is the **largest-remainder rule**: give everyone the rounded-down share, then hand out the leftover cents one at a time. With integer weights the leftover is always smaller than the number of participants, so each person gets at most one extra cent. The program below gives extra cents in participant order, which is deterministic and easy to explain; a fairer production rule might rotate who receives them or give them to the payer.

## The implementation

The whole program is one file, `SplitwiseDemo.java`, with the classes below nested inside `public class SplitwiseDemo { ... }` and `import java.util.*;` at the top. It is shown in parts so each can be explained.

### Value types

```java title="SplitwiseDemo.java (part 1: value types)"
record User(String id, String name) {}

record Group(String id, String name, List<User> members) {
    boolean contains(User u) { return members.contains(u); }
}

record Expense(String id, String groupId, String description, User paidBy,
               long totalCents, Map<User, Long> shares) {}

record Transfer(User from, User to, long cents) {
    @Override public String toString() {
        return from.name() + " pays " + to.name() + " " + money(cents);
    }
}

static String money(long cents) {
    String sign = cents < 0 ? "-" : "";
    long c = Math.abs(cents);
    return String.format("%s$%d.%02d", sign, c / 100, c % 100);
}
```

`Expense` stores the *computed* shares, not the split rule. Once an expense is recorded, changing how `PercentSplit` rounds must not silently rewrite history, so the outcome is frozen at creation time (`Map.copyOf` in part 4 also makes it unmodifiable). `money` formats cents for display only — arithmetic never goes through strings or doubles.

### Split strategies

```java title="SplitwiseDemo.java (part 2: split strategies)"
interface SplitMethod {
    /** Returns each participant's share; shares must add up to totalCents. */
    Map<User, Long> shares(long totalCents, List<User> participants);
}

/** Spreads leftover cents one at a time, in participant order. */
static Map<User, Long> byWeights(long total, List<User> users, List<Long> weights) {
    long weightSum = weights.stream().mapToLong(Long::longValue).sum();
    Map<User, Long> out = new LinkedHashMap<>();
    long assigned = 0;
    for (int i = 0; i < users.size(); i++) {
        long share = total * weights.get(i) / weightSum;   // floor
        out.put(users.get(i), share);
        assigned += share;
    }
    long leftover = total - assigned;                      // always < users.size()
    for (int i = 0; leftover > 0; i = (i + 1) % users.size()) {
        if (weights.get(i) == 0) continue;
        out.merge(users.get(i), 1L, Long::sum);
        leftover--;
    }
    return out;
}

static final class EqualSplit implements SplitMethod {
    public Map<User, Long> shares(long total, List<User> participants) {
        return byWeights(total, participants,
                Collections.nCopies(participants.size(), 1L));
    }
}

static final class ExactSplit implements SplitMethod {
    private final Map<User, Long> amounts;
    ExactSplit(Map<User, Long> amounts) { this.amounts = amounts; }
    public Map<User, Long> shares(long total, List<User> participants) {
        long sum = amounts.values().stream().mapToLong(Long::longValue).sum();
        if (sum != total) {
            throw new IllegalArgumentException("exact amounts add up to "
                    + money(sum) + ", expected " + money(total));
        }
        return new LinkedHashMap<>(amounts);
    }
}

static final class PercentSplit implements SplitMethod {
    private final Map<User, Integer> percents;
    PercentSplit(Map<User, Integer> percents) { this.percents = percents; }
    public Map<User, Long> shares(long total, List<User> participants) {
        int sum = percents.values().stream().mapToInt(Integer::intValue).sum();
        if (sum != 100) {
            throw new IllegalArgumentException("percentages add up to " + sum);
        }
        List<User> users = new ArrayList<>(percents.keySet());
        List<Long> weights = users.stream().map(u -> (long) percents.get(u)).toList();
        return byWeights(total, users, weights);
    }
}
```

`byWeights` is the one place that divides money. It computes each share with integer division, which rounds down, and then distributes the leftover. Equal split is "everyone has weight 1"; percentage split is "weights are the percentages". Because both reuse the same routine, they share the guarantee that shares add up to the total exactly.

`ExactSplit` cannot round anything — the caller gave the amounts — so its job is validation: the amounts must sum to the bill. `PercentSplit` validates that percentages sum to 100. Validation inside the strategy gives a specific error message; the service repeats a generic sum check in part 4 because a future strategy written by someone else might forget.

> [!NOTE] Why each strategy carries its own inputs
> An equal split needs nothing extra, an exact split needs an amount per person and a percentage split needs a percentage per person. Putting those inputs in each strategy's constructor keeps the `shares` method signature identical for all of them. The alternative — one `shares(total, users, List<Double> params)` method whose meaning depends on a type flag — is the `switch` statement the Strategy pattern exists to remove.

### The balance sheet

```java title="SplitwiseDemo.java (part 3: the balance sheet)"
static final class BalanceSheet {
    // One signed number per unordered pair. For the key "a|b" with a < b,
    // a positive value means a owes b; a negative value means b owes a.
    private final Map<String, Long> pair = new TreeMap<>();
    private final Map<String, User> users = new HashMap<>();

    void addDebt(User debtor, User creditor, long cents) {
        if (cents == 0 || debtor.equals(creditor)) return;
        users.put(debtor.id(), debtor);
        users.put(creditor.id(), creditor);
        boolean ordered = debtor.id().compareTo(creditor.id()) < 0;
        String key = ordered ? debtor.id() + "|" + creditor.id()
                             : creditor.id() + "|" + debtor.id();
        long delta = ordered ? cents : -cents;
        pair.merge(key, delta, Long::sum);
        pair.remove(key, 0L);                       // drop settled pairs
    }

    /** How much debtor owes creditor right now (0 if nothing or reversed). */
    long owed(User debtor, User creditor) {
        boolean ordered = debtor.id().compareTo(creditor.id()) < 0;
        String key = ordered ? debtor.id() + "|" + creditor.id()
                             : creditor.id() + "|" + debtor.id();
        long v = pair.getOrDefault(key, 0L);
        return Math.max(0, ordered ? v : -v);
    }

    List<Transfer> debts() {
        List<Transfer> out = new ArrayList<>();
        pair.forEach((key, v) -> {
            String[] ids = key.split("\\|");
            User a = users.get(ids[0]), b = users.get(ids[1]);
            out.add(v > 0 ? new Transfer(a, b, v) : new Transfer(b, a, -v));
        });
        return out;
    }

    /** Positive: the user is owed money overall. Negative: the user owes. */
    Map<User, Long> netBalances() {
        Map<User, Long> net = new TreeMap<>(Comparator.comparing(User::id));
        for (Transfer t : debts()) {
            net.merge(t.from(), -t.cents(), Long::sum);
            net.merge(t.to(), t.cents(), Long::sum);
        }
        return net;
    }
}
```

This is the most important data-structure choice in the problem. The sheet stores **one signed number per pair of people**, under a key built from the two IDs in sorted order. If Ben owes Ana $25 and Ana later owes Ben $10, the second debt does not create a separate entry; it reduces the first to $15. That gives three useful properties:

- Two people can never owe each other at the same time, so the display is never confusing ("Ben owes Ana $25 and Ana owes Ben $10").
- The number of entries is at most n(n − 1) / 2 for n people, however many expenses are recorded.
- A pair that reaches exactly zero is removed (`pair.remove(key, 0L)` removes only if the value is 0), so the sheet lists only live debts.

`netBalances` folds the pairwise debts into one number per person: positive means the group owes you, negative means you owe the group. The sum across everyone is zero by construction — every transfer adds the same amount to one person and subtracts it from another.

### The service

```java title="SplitwiseDemo.java (part 4: the ExpenseService facade)"
static final class ExpenseService {
    private final Map<String, Group> groups = new HashMap<>();
    private final Map<String, Expense> expenses = new LinkedHashMap<>();
    private final BalanceSheet sheet = new BalanceSheet();

    synchronized void addGroup(Group g) { groups.put(g.id(), g); }

    /** Idempotent: a retried request with the same expenseId changes nothing. */
    synchronized Expense addExpense(String expenseId, String groupId, String what,
                                    User paidBy, long totalCents,
                                    List<User> participants, SplitMethod method) {
        Expense existing = expenses.get(expenseId);
        if (existing != null) return existing;
        if (totalCents <= 0) throw new IllegalArgumentException("amount must be positive");
        Group g = groups.get(groupId);
        if (g == null) throw new IllegalArgumentException("no group " + groupId);
        if (!g.contains(paidBy)) throw new IllegalArgumentException("payer not in group");
        Map<User, Long> shares = method.shares(totalCents, participants);
        for (User u : shares.keySet()) {
            if (!g.contains(u)) throw new IllegalArgumentException(u.name() + " not in group");
        }
        long sum = shares.values().stream().mapToLong(Long::longValue).sum();
        if (sum != totalCents) throw new IllegalStateException("shares do not add up");

        Expense e = new Expense(expenseId, groupId, what, paidBy, totalCents,
                Map.copyOf(shares));
        expenses.put(expenseId, e);
        shares.forEach((user, share) -> sheet.addDebt(user, paidBy, share));
        return e;
    }

    synchronized void settle(User from, User to, long cents) {
        long owed = sheet.owed(from, to);
        if (cents <= 0 || cents > owed) {
            throw new IllegalArgumentException(from.name() + " owes " + to.name()
                    + " only " + money(owed));
        }
        sheet.addDebt(to, from, cents);   // a payment is a debt in reverse
    }

    synchronized List<Transfer> debts() { return sheet.debts(); }
    synchronized Map<User, Long> netBalances() { return sheet.netBalances(); }
    synchronized int expenseCount() { return expenses.size(); }
}
```

Read `addExpense` from top to bottom and you see the flow from the sequence diagram. The first statement is the **idempotency check**: if an expense with this ID already exists, return it and do nothing else. The ID comes from the client (a UUID generated when the user taps "save"), so when a phone times out and resends the same request, the second copy is recognised. Without this, a flaky mobile network would double-charge people.

Validation comes next and is complete before any state changes. Then the expense is stored and the sheet updated. Every public method is `synchronized`, so the check-store-update sequence is one atomic step from the point of view of other threads.

`settle` records a payment as a debt in the reverse direction: if Ben pays Ana $10, that is the same as Ana now owing Ben $10, which cancels against Ben's existing debt. Refusing to settle more than is owed prevents a typo from flipping the debt the other way.

### Simplifying debts

```java title="SplitwiseDemo.java (part 5: simplifying debts)"
/** Largest debtor pays largest creditor until everyone is even. */
static List<Transfer> simplifyGreedy(Map<User, Long> net) {
    Comparator<Map.Entry<User, Long>> bigFirst = (x, y) -> {
        int c = Long.compare(Math.abs(y.getValue()), Math.abs(x.getValue()));
        return c != 0 ? c : x.getKey().id().compareTo(y.getKey().id());
    };
    PriorityQueue<Map.Entry<User, Long>> creditors = new PriorityQueue<>(bigFirst);
    PriorityQueue<Map.Entry<User, Long>> debtors = new PriorityQueue<>(bigFirst);
    net.forEach((u, v) -> {
        if (v > 0) creditors.add(new AbstractMap.SimpleEntry<>(u, v));
        if (v < 0) debtors.add(new AbstractMap.SimpleEntry<>(u, v));
    });
    List<Transfer> out = new ArrayList<>();
    while (!creditors.isEmpty()) {
        var c = creditors.poll();
        var d = debtors.poll();
        long amount = Math.min(c.getValue(), -d.getValue());
        out.add(new Transfer(d.getKey(), c.getKey(), amount));
        if (c.getValue() - amount > 0)
            creditors.add(new AbstractMap.SimpleEntry<>(c.getKey(), c.getValue() - amount));
        if (d.getValue() + amount < 0)
            debtors.add(new AbstractMap.SimpleEntry<>(d.getKey(), d.getValue() + amount));
    }
    return out;
}

/**
 * Fewest possible transfers = people - (most zero-sum groups they can be cut into).
 * Exponential (2^n), so only for small groups.
 */
static int minimumTransfers(Map<User, Long> net) {
    long[] v = net.values().stream().filter(x -> x != 0).mapToLong(Long::longValue).toArray();
    int n = v.length, full = 1 << n;
    long[] sum = new long[full];
    int[] groups = new int[full];
    for (int m = 1; m < full; m++) {
        int low = Integer.numberOfTrailingZeros(m);
        sum[m] = sum[m & (m - 1)] + v[low];
        int best = 0;
        for (int i = 0; i < n; i++) {
            if ((m >> i & 1) == 1) best = Math.max(best, groups[m ^ (1 << i)]);
        }
        groups[m] = best + (sum[m] == 0 ? 1 : 0);
    }
    return n - groups[full - 1];
}
```

This part is explained in its own section below.

### Tests and a run

```java title="SplitwiseDemo.java (part 6: tests and main)"
static int passed = 0, failed = 0;
static void check(String name, boolean ok) {
    System.out.println((ok ? "PASS " : "FAIL ") + name);
    if (ok) passed++; else failed++;
}
static boolean throwsIllegalArgument(Runnable r) {
    try { r.run(); return false; } catch (IllegalArgumentException e) { return true; }
}

public static void main(String[] args) {
    User ana = new User("u1", "Ana"), ben = new User("u2", "Ben"),
         cara = new User("u3", "Cara"), dev = new User("u4", "Dev");
    List<User> all = List.of(ana, ben, cara, dev);
    ExpenseService svc = new ExpenseService();
    svc.addGroup(new Group("g1", "Lisbon trip", all));

    // 1. $100.00 dinner paid by Ana, split equally four ways.
    svc.addExpense("e1", "g1", "dinner", ana, 100_00, all, new EqualSplit());
    // 2. $10.00 taxi paid by Ben, split equally three ways: 333 + 333 + 333 = 999.
    Expense taxi = svc.addExpense("e2", "g1", "taxi", ben, 10_00,
            List.of(ben, cara, dev), new EqualSplit());
    // 3. $60.00 tickets paid by Cara, exact amounts.
    svc.addExpense("e3", "g1", "tickets", cara, 60_00, all,
            new ExactSplit(Map.of(ana, 15_00L, ben, 15_00L, cara, 10_00L, dev, 20_00L)));
    // 4. $90.00 apartment paid by Dev, by percentage.
    svc.addExpense("e4", "g1", "apartment", dev, 90_00, all,
            new PercentSplit(Map.of(ana, 40, ben, 20, cara, 20, dev, 20)));
    // 5. The phone retries expense 1 after a timeout.
    svc.addExpense("e1", "g1", "dinner", ana, 100_00, all, new EqualSplit());

    System.out.println("Taxi shares: " + taxi.shares().values().stream()
            .sorted().map(SplitwiseDemo::money).toList());
    System.out.println("Who owes whom:");
    svc.debts().forEach(t -> System.out.println("  " + t));
    System.out.println("Net balances:");
    svc.netBalances().forEach((u, v) ->
            System.out.println("  " + u.name() + " " + money(v)));

    svc.settle(ben, ana, 10_00);
    System.out.println("After Ben pays Ana $10.00: Ben owes Ana "
            + money(svc.debts().stream()
                .filter(t -> t.from().equals(ben) && t.to().equals(ana))
                .mapToLong(Transfer::cents).sum()));

    System.out.println("Simplified plan:");
    simplifyGreedy(svc.netBalances()).forEach(t -> System.out.println("  " + t));

    System.out.println("Tests:");
    check("retried expense is recorded once", svc.expenseCount() == 4);
    check("taxi shares add up to the total",
            taxi.shares().values().stream().mapToLong(Long::longValue).sum() == 10_00);
    check("net balances add up to zero",
            svc.netBalances().values().stream().mapToLong(Long::longValue).sum() == 0);
    check("exact split that does not add up is rejected", throwsIllegalArgument(() ->
            svc.addExpense("e9", "g1", "bad", ana, 50_00, all,
                    new ExactSplit(Map.of(ana, 20_00L, ben, 20_00L)))));
    check("percentages must add up to 100", throwsIllegalArgument(() ->
            svc.addExpense("e10", "g1", "bad", ana, 50_00, all,
                    new PercentSplit(Map.of(ana, 50, ben, 40)))));
    check("cannot settle more than is owed", throwsIllegalArgument(() ->
            svc.settle(ben, ana, 1_000_00)));
    check("outsider cannot be in a split", throwsIllegalArgument(() ->
            svc.addExpense("e11", "g1", "bad", ana, 10_00,
                    List.of(ana, new User("u9", "Zed")), new EqualSplit())));

    // Greedy is not always optimal.
    User eli = new User("u5", "Eli");
    Map<User, Long> tricky = new LinkedHashMap<>();
    tricky.put(ana, 60_00L); tricky.put(ben, 40_00L); tricky.put(cara, -40_00L);
    tricky.put(dev, -30_00L); tricky.put(eli, -30_00L);
    List<Transfer> g = simplifyGreedy(tricky);
    System.out.println("Tricky case, greedy (" + g.size() + " transfers):");
    g.forEach(t -> System.out.println("  " + t));
    System.out.println("Tricky case, fewest possible: " + minimumTransfers(tricky));
    System.out.println(passed + " passed, " + failed + " failed");
}
```

```output
Taxi shares: [$3.33, $3.33, $3.34]
Who owes whom:
  Ben pays Ana $25.00
  Cara pays Ana $10.00
  Ana pays Dev $11.00
  Ben pays Cara $11.67
  Ben pays Dev $14.67
  Dev pays Cara $2.00
Net balances:
  Ana $24.00
  Ben -$51.34
  Cara $3.67
  Dev $23.67
After Ben pays Ana $10.00: Ben owes Ana $15.00
Simplified plan:
  Ben pays Dev $23.67
  Ben pays Ana $14.00
  Ben pays Cara $3.67
Tests:
PASS retried expense is recorded once
PASS taxi shares add up to the total
PASS net balances add up to zero
PASS exact split that does not add up is rejected
PASS percentages must add up to 100
PASS cannot settle more than is owed
PASS outsider cannot be in a split
Tricky case, greedy (4 transfers):
  Cara pays Ana $40.00
  Dev pays Ben $30.00
  Eli pays Ana $20.00
  Eli pays Ben $10.00
Tricky case, fewest possible: 3
7 passed, 0 failed
```

## Dry run: following the ledger

The scenario records four expenses for a group of four and then retries the first one.

| Expense | Paid by | Shares | Debts added to the sheet |
|---|---|---|---|
| e1 dinner $100.00, equal | Ana | 25.00 each | Ben→Ana 25.00, Cara→Ana 25.00, Dev→Ana 25.00 |
| e2 taxi $10.00, equal among Ben, Cara, Dev | Ben | Ben 3.34, Cara 3.33, Dev 3.33 | Cara→Ben 3.33, Dev→Ben 3.33 |
| e3 tickets $60.00, exact | Cara | Ana 15, Ben 15, Cara 10, Dev 20 | Ana→Cara 15, Ben→Cara 15, Dev→Cara 20 |
| e4 apartment $90.00, 40/20/20/20 | Dev | Ana 36, Ben 18, Cara 18, Dev 18 | Ana→Dev 36, Ben→Dev 18, Cara→Dev 18 |
| e1 again | — | — | none: ID already seen |

The taxi row shows the leftover cent: 1000 ÷ 3 = 333 remainder 1, and the extra cent goes to the first participant, Ben. Because Ben is also the payer, his own share is ignored by the sheet; the cent simply means Ben absorbed a cent more of his own taxi.

Now net each pair. Cara owed Ana 25 and Ana owed Cara 15, so Cara owes Ana 10. Ana owed Dev 36 and Dev owed Ana 25, so Ana owes Dev 11. Ben owed Cara 15 and Cara owed Ben 3.33, so Ben owes Cara 11.67. Ben owed Dev 18 and Dev owed Ben 3.33, so Ben owes Dev 14.67. Dev owed Cara 20 and Cara owed Dev 18, so Dev owes Cara 2. Ben owes Ana 25 with nothing against it. Those six lines are exactly the "Who owes whom" output.

The net balances confirm the invariant: 24.00 − 51.34 + 3.67 + 23.67 = 0. Ben is the big debtor because he paid only $10 but consumed $25 + $3.34 + $15 + $18 = $61.34 of shared costs; $61.34 − $10.00 = $51.34.

```quiz
Q: A $10.00 bill is split equally between three people using integer cents. Which result keeps the ledger correct?
- [ ] 333, 333 and 333 cents, because each person's exact share is 333.33 and rounding down is fair
- [x] 334, 333 and 333 cents, because the shares must add up to the 1000-cent total
- [ ] 333.33 cents each, stored as a `double`
- [ ] Reject the expense because 1000 is not divisible by 3
> The shares must sum to the bill, or a cent disappears from the books and the group's balances no longer add to zero. Rounding everyone down loses the remainder; a `double` cannot represent 333.33 exactly and drifts further with every addition. The largest-remainder rule hands the leftover cents out one at a time, so the error per person is at most one cent and the total is exact.
```

## Choosing what to store: three ledger designs

There are three common ways to hold balances, and interviewers often ask you to compare them.

| Design | What is stored | Answers "who owes whom?" | Write cost per expense | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Net balance per user | One number per person | No — only "Ben is down $51" | O(participants) | Simple to keep consistent; but the pairwise story is lost forever | The product only ever settles through a central pot or a simplification step |
| Pairwise sheet (this lesson) | One signed number per pair | Yes, directly | O(participants) | A crash between updates leaves some pairs updated; needs a transaction | The product shows "you owe Ana $10" and lets people settle pair by pair |
| Append-only expense log, balances derived | Every expense and payment as an immutable row | Yes, by replaying or querying | O(1) to append; reading is O(history) unless cached | The log is the truth; a bad cache can be rebuilt | Auditability matters, edits and undo are needed, or money is real |

Real systems usually combine the last two: the log is the source of truth and the pairwise sheet is a cache updated in the same database transaction. That is the **double-entry** idea accountants have used for centuries — every movement is written as a debit on one account and a matching credit on another, so the books always balance — and it is the subject of [[d10-payment-ledger]].

The cost column hides a subtle point about the pairwise sheet: its size is bounded by n(n − 1) / 2 pairs, not by the number of expenses, so a group of 10 friends that records 5,000 expenses over five years still has at most 45 balance entries.

```quiz
Q: A product manager wants users to see "You owe Ana $10, you are owed $4 by Dev" and also an audit trail of every change for disputes. Which storage design fits best?
- [ ] Net balance per user only
- [ ] Pairwise sheet only, overwriting values in place
- [x] An append-only log of expenses and payments, with a pairwise sheet updated in the same transaction as a cache
- [ ] Recompute everything from the log on every page view, with no cache
> The pairwise view needs per-pair data, which a net-per-user design throws away. Disputes need history, which an overwrite-only sheet cannot provide. Keeping the log as the truth and the sheet as a transactionally updated cache gives both, and the cache can be rebuilt from the log if it is ever wrong. Recomputing from the full log on every read works for a small group but its cost grows with history.
```

## Simplifying debts

After a trip, the sheet may list six or more pairwise debts. Paying each one separately is tedious. **Debt simplification** replaces them with a shorter list of payments that leaves everyone in the same net position.

The key observation is that only **net balances** matter for the plan. If Ben is down $51.34 overall, it does not matter to anyone else whether he pays Ana, Cara or Dev, as long as every creditor ends up receiving exactly what they are owed. (This is a product decision too: some users dislike paying someone they did not personally share costs with, which is why the real app lets groups turn simplification off.)

### The greedy plan

Sort people into creditors (positive net) and debtors (negative net). Repeatedly take the largest creditor and the largest debtor, have the debtor pay the smaller of the two amounts, and put whoever still has a non-zero balance back. Each payment settles at least one person completely, so with n people who have non-zero balances there are **at most n − 1 payments** — and the last payment always settles two people at once, because the remaining two balances are equal and opposite. With heaps, each step costs O(log n), so the plan costs O(n log n).

In the run, after Ben's $10 payment to Ana, Ben is the only debtor. The greedy plan collapses six pairwise debts into three payments, all from Ben.

### Why greedy is not always the fewest

The second test case has nets Ana +60, Ben +40, Cara −40, Dev −30, Eli −30. Greedy pairs the largest creditor (Ana, 60) with the largest debtor (Cara, 40), and it takes four payments. But a shorter plan exists: Cara pays Ben 40, Dev and Eli each pay Ana 30. Three payments.

The reason is that the group splits into two **zero-sum subgroups**: {Ben, Cara} and {Ana, Dev, Eli}. A subgroup of k people whose balances sum to zero can be settled with k − 1 payments, so the more independent zero-sum subgroups you find, the fewer payments you need:

> minimum payments = (people with non-zero balance) − (largest number of zero-sum subgroups they can be partitioned into)

Here that is 5 − 2 = 3. Finding the best partition is a hard combinatorial problem — it contains the subset-sum problem, and the general minimisation is NP-hard — so the exact method in part 5 tries all 2ⁿ subsets with a bitmask dynamic program. That is instant for a dinner party of 12 (4,096 subsets) and hopeless for 60.

| Approach | Payments | Time | Choose this when |
|---|---|---|---|
| Pay every pairwise debt | Up to n(n − 1) / 2 | None | Users insist on paying only people they shared costs with |
| Greedy largest-to-largest | At most n − 1, often optimal | O(n log n) | Default for any group size |
| Exact bitmask search | Proven minimum | O(2ⁿ · n) | Small groups (n up to about 15–20) where every saved transfer matters |

> [!MISTAKE] Claiming greedy "minimises cash flow"
> Many write-ups say the greedy algorithm minimises the number of transactions. It guarantees at most n − 1, which is good, but not the minimum. Saying "greedy gives at most n − 1 and is usually optimal; the true minimum is NP-hard because it requires finding zero-sum subgroups" is a strong-signal answer.

```quiz
Q: Five people have net balances +50, +30, −50, −20, −10 (dollars). What is the fewest number of payments that settles everyone?
- [ ] 2
- [x] 3
- [ ] 4
- [ ] 5
> Look for zero-sum subgroups: {+50, −50} sums to zero and {+30, −20, −10} sums to zero. Two subgroups among five people give 5 − 2 = 3 payments: the −50 pays the +50, and the −20 and −10 each pay the +30. Two payments are impossible, because a zero-sum subgroup of k people always needs at least k − 1 payments and no split into three zero-sum subgroups exists here.
```

## Concurrency and retries

Two kinds of trouble appear when the service runs on a real server.

**Two expenses at the same moment.** Suppose Ana and Cara, on different phones, both add an expense involving Ben. Each `addExpense` reads the Ben–Ana or Ben–Cara pair, adds to it and writes it back. Without a lock, the classic lost update happens:

| Time | Thread 1 (Ana's dinner) | Thread 2 (Ana's museum) | Ben→Ana in the map |
|---|---|---|---|
| t1 | reads 25.00 | | 25.00 |
| t2 | | reads 25.00 | 25.00 |
| t3 | writes 25.00 + 12.00 = 37.00 | | 37.00 |
| t4 | | writes 25.00 + 8.00 = 33.00 | 33.00 |

Ben now owes $33 instead of $45, and the books no longer balance. In the program, `synchronized` on every public method of `ExpenseService` makes each expense one atomic step. A single lock is the right first answer: expense-sharing traffic is tiny per group, and correctness matters more than throughput. If contention ever mattered, the natural refinement is **one lock per group**, because expenses in different groups never touch the same balances. Avoid per-pair locks: one expense touches several pairs, and taking several locks in different orders invites deadlock (see [[c3-lock-ordering]]).

**The same expense twice.** A phone submits an expense, the server stores it, and the response is lost on a weak connection. The app retries. Without an idempotency key, the dinner is recorded twice. With one, the second call returns the stored expense. In the run, the retried `e1` leaves the expense count at 4.

### Failure walkthrough: the server crashes halfway

What happens if the process dies after `expenses.put` but before every `addDebt` has run?

1. In this in-memory demo, everything is lost on restart anyway, so there is nothing half-written to worry about — and nothing useful either.
2. In a real service backed by a database, the expense row and the balance updates must be written in **one transaction**. If the crash happens before commit, the database rolls everything back; the client's retry (same expense ID) then succeeds normally.
3. If the balances live in a separate store from the log (say, a cache), a crash can leave them stale. The fix is to treat the log as the truth and rebuild or repair balances from it, which is only possible because expenses are immutable and complete.
4. The client must not generate a fresh ID on retry. If it did, step 2 would record the expense twice. The idempotency key belongs to the user's action, not to the HTTP attempt.

## Extending the design

Interviewers rarely stop at the base problem. Each extension below should touch one small place.

| Extension | Change |
|---|---|
| Split by shares (2 : 1 : 1) | New `SharesSplit` strategy that calls `byWeights` with the share counts |
| Itemised bills | A strategy built from line items, each with its own participants; it sums per-person shares |
| Multiple payers | `Expense` stores a map of amounts paid; the sheet update becomes "each participant owes each payer in proportion" — or record it as two expenses |
| Edit or delete an expense | Record a reversing entry (every debt negated) and then the corrected expense; never mutate history |
| Multiple currencies | Keep balances per (pair, currency); convert only when the user asks to settle, at a recorded rate |
| Notifications ("Ana added an expense") | Publish an event after the expense commits; a notification module subscribes (Observer — see [[d2-observer]] and [[d3-notification-service]]) |
| Recurring expenses (rent) | A scheduler creates ordinary expenses with deterministic IDs such as `rent-2026-01`, so a double-run is harmless |

## In real systems

A production expense-sharing service stores expenses and payments in a relational database, because it needs transactions that cover several rows and constraints such as "shares sum to the total" that can be checked on write. The balance per pair is either maintained in the same transaction or computed by a query (`SUM` of signed amounts grouped by pair) and cached. Money is stored as an integer number of minor units plus a currency code, following ISO 4217, where the number of decimal places differs by currency (the Japanese yen has none).

Mobile clients work offline: a user adds an expense on a plane, and the app syncs later. That makes client-generated IDs essential and raises a real conflict question — what if two people edit the same expense offline? A common answer is to make edits new versions and let the latest version win, with the history visible.

When the app *does* move money (some products integrate bank transfers), the problem crosses into payments: idempotency keys sent to the payment provider, reconciliation against bank statements and a proper double-entry ledger. Those are covered in [[d10-payments]].

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Money type | `long` cents | `BigDecimal` | Fractions of a cent, interest, tax rules, many currencies |
| Rounding leftover | First participants get an extra cent | Payer absorbs it, or rotate by expense | Users notice the same person always paying a cent more |
| Split rule | Strategy objects | `enum` + `switch` in the service | Only one or two fixed split types, never extended |
| Balances | Pairwise signed map | Net per user | No pairwise view needed |
| History | Expenses stored, never edited | Mutable expenses | Never acceptable when money disputes are possible |
| Concurrency | One lock for the service | Lock per group | Many groups active at once on one server |
| Simplification | Greedy | Exact search | Small groups and a product promise of "fewest payments" |

## Common mistakes

**Using `double` for amounts.** The ledger drifts by fractions of a cent and equality checks fail. Use integer minor units or `BigDecimal`.

**Dividing and forgetting the remainder.** `total / n` for every person loses up to n − 1 cents per expense. Always distribute the leftover and test that shares sum to the total.

**Storing only net balances, then being asked for "who owes whom".** Once balances are collapsed per person, the pairwise detail is gone. Store per pair, or keep the log.

**Keeping two entries per pair.** Storing both "Ben owes Ana" and "Ana owes Ben" as separate positive numbers lets them drift apart and produces confusing displays. One signed value per unordered pair avoids it.

**Mutating an expense to edit it.** The balances were derived from the old values; changing the record without reversing its effect corrupts the sheet. Reverse, then re-add.

**Generating the idempotency key on the server.** The server cannot tell a retry from a genuine second expense. The key must come from the client action.

**Calling greedy simplification optimal.** It is bounded by n − 1 payments, not minimal in general.

## Interview perspective

A 45-minute Splitwise interview usually goes: five minutes of requirements (split types, groups, simplification, currencies), ten on entities and the class diagram, fifteen coding `addExpense`, a split strategy and the balance update, and the rest on extensions, simplification and concurrency.

> [!INTERVIEW] What a strong answer sounds like
> "Money is integer cents. Each split type is a strategy that returns shares, and the service checks they sum to the total — the leftover cent from an equal split goes to the first participant. Expenses are immutable and keyed by a client-generated ID so retries are harmless. The balance sheet keeps one signed number per pair, updated in the same lock or transaction as the expense. For 'settle the group', I net everyone and greedily match the largest debtor with the largest creditor, which needs at most n − 1 payments; the exact minimum needs finding zero-sum subgroups and is NP-hard, so I'd only do it for small groups."

Questions you should be ready for, with what the answer must cover:

- **How do you split $100 three ways?** 3334, 3333, 3333 cents; explain the remainder rule and the sum invariant.
- **Why one signed value per pair?** No contradictory entries, bounded size, automatic netting.
- **How do you support a new split type?** A new strategy; nothing else changes. Show the interface.
- **How do you edit an expense?** Reversal plus new entry; history kept for disputes.
- **What if two users add expenses at once?** Name the lost update, make the read-modify-write atomic (lock per group, or a database transaction), and mention lock ordering if you lock pairs.
- **What if the client retries?** Client-generated expense ID checked before applying.
- **Minimise transactions?** Greedy and its n − 1 bound; zero-sum subgroups; NP-hard in general; give the counterexample if asked.
- **Multiple currencies?** Balances per currency; convert only at settlement with a stored rate.

Common ways candidates lose points: spending the whole interview on the debt-simplification algorithm and never writing the basic model; ignoring rounding; using `double`; and storing mutable expenses.

## Practice

### Exercise 1 (easy): split by shares

Add a `SharesSplit` strategy where each participant has a whole number of shares — for example, a couple counts as 2 and single travellers as 1. Split $100.00 among Ana (2), Ben (1) and Cara (1). What does each person owe?

> [!HINT] Hint
> Shares are weights. `byWeights` already does the arithmetic and the leftover cents.

> [!HINT] Solution
> ```java
> static final class SharesSplit implements SplitMethod {
>     private final Map<User, Integer> shares;
>     SharesSplit(Map<User, Integer> shares) { this.shares = shares; }
>     public Map<User, Long> shares(long total, List<User> participants) {
>         if (shares.values().stream().anyMatch(s -> s < 0)) {
>             throw new IllegalArgumentException("shares cannot be negative");
>         }
>         List<User> users = new ArrayList<>(shares.keySet());
>         return byWeights(total, users, users.stream().map(u -> (long) shares.get(u)).toList());
>     }
> }
> ```
> With 4 shares in total, 10000 × 2 / 4 = 5000 for Ana and 2500 each for Ben and Cara, with no leftover. Pass a `LinkedHashMap` (or sort the users) so the order — and therefore who receives leftover cents in other cases — is deterministic; `Map.of` has no defined iteration order.

### Exercise 2 (medium): delete an expense safely

Add `deleteExpense(String expenseId)` to the service. The balances afterwards must be exactly as if the expense had never been added, and deleting the same ID twice must be harmless.

> [!HINT] Hint
> You stored the computed shares in the `Expense`. Apply each of them in the opposite direction, and mark the expense as deleted rather than forgetting it, so a repeated delete can be recognised.

> [!HINT] Solution
> Keep a `Set<String> deleted`. In a `synchronized` method: look up the expense; if it is missing, throw; if its ID is already in `deleted`, return (idempotent). Otherwise, for each `(user, share)` in `e.shares()`, call `sheet.addDebt(e.paidBy(), user, share)` — the creditor now "owes" the participant back, which cancels the original debt — then add the ID to `deleted`. Because the sheet is a signed sum per pair, the reversal restores the previous numbers exactly, including any pairs that were netted against other expenses. A test: record the four demo expenses, snapshot `debts()`, add a fifth, delete it, and assert the snapshot matches. In a database you would insert a reversal row in the same transaction rather than deleting the original row.

### Exercise 3 (hard): per-group locking and a concurrency test

Replace the service-wide `synchronized` with one lock per group so that expenses in different groups proceed in parallel. Then write a test where 8 threads each add 1,000 $1.00 equal-split expenses to the same two-person group and assert the final debt is exactly $4,000.00 (8 × 1,000 × $0.50).

> [!HINT] Hint
> Balances in different groups never touch, but the `BalanceSheet` in the demo is shared by all groups. Give each group its own sheet, and keep the global expense-ID map in a `ConcurrentHashMap` so the idempotency check stays atomic across groups.

> [!HINT] Solution
> Store `Map<String, GroupState>` where `GroupState` holds the `Group`, a `ReentrantLock` and its own `BalanceSheet`. In `addExpense`, first claim the ID with `expenses.putIfAbsent(id, PENDING)` on a `ConcurrentHashMap`; if something was already there, return it. Then lock the group's lock, validate, compute shares, update the group's sheet, replace `PENDING` with the real expense, and unlock in `finally`. On a validation failure, remove the `PENDING` marker so a corrected retry can succeed. For the test, start 8 threads that wait on a `CountDownLatch` and each add expenses with IDs `t<thread>-<i>`, then `join` all threads and assert that the debt from the second member to the first is 400000 cents and that 8,000 expenses exist. Run the same test against a version without the lock to watch it fail with a smaller total — the lost update from the table above.

## Quick revision {#quick-revision}

- Entities: `User`, `Group`, immutable `Expense` (stores computed shares), `SplitMethod` strategies, `BalanceSheet`, `Transfer`, `ExpenseService` facade.
- Money: `long` cents (or `BigDecimal`), never `double`. Split with integer division, then hand out leftover cents one at a time; shares must sum to the total.
- Split types: equal (weights 1), exact (validate sum), percent (validate 100, weights = percents), shares (weights). Each is a strategy with its own inputs.
- Balance sheet: one signed value per unordered pair; at most n(n − 1) / 2 entries; settled pairs removed. Settlement = debt in reverse; refuse overpayment.
- Invariant: net balances across a group sum to zero.
- Idempotency: client-generated expense ID checked first. Edits and deletes are reversals, never mutations.
- Concurrency: read-modify-write on balances must be atomic; lock per service or per group; database transaction covering log and balances.
- Simplification: net per person; greedy largest-debtor-to-largest-creditor gives at most n − 1 payments in O(n log n); true minimum = n − (max zero-sum subgroups), NP-hard, bitmask search for small n.

## Key takeaways {#key-takeaways}

- Separate the facts (immutable expenses) from the derived state (balances), and update both in one atomic step.
- Integer cents plus a remainder rule keeps every share exact and the group's balances summing to zero.
- Split rules change, so they are strategies behind one interface; the service validates their output instead of trusting it.
- A signed value per pair gives a clear "who owes whom" with bounded size; net-per-user loses that detail.
- Retries and concurrent writes are the real-world failure modes: client-generated IDs and a lock or transaction around each expense handle them.
- Greedy debt simplification is a good default with an n − 1 bound, but the minimum number of payments is NP-hard; knowing why is an interview differentiator.
