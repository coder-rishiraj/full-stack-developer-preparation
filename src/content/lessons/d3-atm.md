---
summary: The ATM is the low-level design problem where software meets hardware and money at once. You will model a card session as a state machine, keep the bank as the only authority on balances, plan which notes to dispense when the machine is running low, and handle the hard case interviewers always ask about — the bank has taken the money and the cash jams.
difficulty: intermediate
minutes: 60
objectives:
  - Model an ATM session with the State pattern so that every button press is valid or politely refused in every state
  - Separate the ATM controller, the bank service and the hardware behind interfaces, and explain which owns each rule
  - Implement note dispensing that finds an exact combination from a limited inventory, and explain why plain greedy fails
  - Design withdrawal so that a hardware failure after the debit is compensated, and a retried request is never charged twice
  - Identify the races between two ATMs on one account and say where the atomic step must live
---

## Introduction

An Automated Teller Machine (ATM) looks simple from the outside: insert a card, type a PIN, choose an amount, take the cash. Behind that sequence sit three different systems that must agree. There is the **machine** itself, with a card reader, a keypad, a screen and a cash dispenser full of notes. There is the **bank**, which knows the account balance and decides whether a withdrawal is allowed. And there is the **session** — the conversation between the customer and the machine, which only makes sense in a certain order.

"Design an ATM" is a classic low-level design question because each of those parts tests something different. The session tests whether you can model a **state machine** cleanly instead of scattering `if (cardInserted && pinOk)` checks everywhere. The bank tests whether you know **who owns the truth** — the ATM must never decide on its own that an account has enough money. The dispenser tests a small but real **algorithm**: making $60 out of the notes actually in the machine. And the hardest part tests **failure thinking**: what happens when the bank has debited the account and the notes jam?

This lesson builds a complete, runnable Java model of an ATM using the method from [[d3-parking-lot]]. It closely follows the State pattern from [[d2-state]] and the vending machine in [[d3-vending-machine]], which is the best warm-up for this problem.

## Before you start

- **The LLD method** — clarify, entities, responsibilities, flows, code. See [[d3-parking-lot]].
- **State pattern** — the session is a set of state objects. See [[d2-state]].
- **Interfaces as boundaries** — the bank and the hardware are interfaces so they can be faked in tests. See [[c1-interfaces]] and [[d2-adapter]].
- **Compensation** — undoing a completed step with a new, opposite step. See [[c12-compensation]].
- **Idempotency** — making a repeated request harmless. See [[c12-idempotency]].
- **Check-then-act races** — why "check balance, then debit" in two calls is unsafe. See [[c3-check-then-act]].

## The intuition: a bank teller behind glass

Imagine the ATM as a bank teller sitting behind a window who is not allowed to touch the ledger. The teller can look at your card, ask for your PIN and count notes from a drawer. But to know whether you can have $60, the teller must phone the back office and ask; only the back office can write in the ledger.

Three rules follow from that picture:

1. **The teller follows a script.** You cannot ask for money before showing a card, and you cannot show a second card while the first is on the counter. That script is the state machine.
2. **The back office decides and records in one step.** If the teller phoned once to ask "does she have $60?" and again to say "take $60 off", someone else could withdraw in between. So the teller asks a single question: "approve and record $60, or refuse". That is an atomic **check-and-debit**.
3. **If the teller cannot hand the notes over, the back office is told to undo it.** The back office does not erase its entry; it writes a new one — a **reversal** — that puts the money back.

The analogy breaks in one place: a human teller who drops the notes can see whether you picked them up. A machine often cannot be sure, and that uncertainty is what makes real ATM failure handling interesting. The failure walkthrough below covers it.

## Step 1: Clarify the requirements

| Question | Assumed answer for this lesson | Why it matters to the design |
|---|---|---|
| Which operations? | Balance inquiry and cash withdrawal; deposit and transfer as extensions | The authenticated state offers these actions |
| One bank or a network? | The ATM talks to one `BankService`; networks sit behind it | The bank is an interface; routing is out of scope |
| How is the PIN checked? | By the bank; three wrong tries lock the card and the machine keeps it | PIN counting must live at the bank, not the ATM |
| Notes available? | $50, $20 and $10 notes in limited numbers | Dispensing must work from real inventory |
| Limits? | A daily withdrawal limit per card, enforced by the bank | Another reason the bank must decide |
| Hardware failure? | The dispenser can jam | Withdrawals need compensation |
| Network failure? | A request can time out | Requests need IDs so retries and reversals are safe |
| Concurrent use? | One customer per machine; many machines per account | Machine-level races are rare; account-level races are real |

**Functional requirements:** insert and eject a card; verify a PIN with lockout; check a balance; withdraw cash in available notes; keep a journal of every transaction.

**Non-functional requirements:** never dispense cash without a recorded debit and never debit without dispensing (or compensating); never let an account go below zero or past its daily limit, even when two machines are used at once; refuse invalid actions in every state without crashing; be testable without real hardware.

## Step 2: Identify the entities

- **Atm** — the controller. It owns the hardware, the current state and the journal, and it coordinates a withdrawal. In State-pattern terms it is the **context**.
- **AtmState** and its implementations: **Idle**, **CardInserted**, **Authenticated**, **OutOfService**.
- **BankService** — an interface to the bank: verify a PIN, read a balance, withdraw, reverse. **InMemoryBank** is a fake used for the demo and tests.
- **CashBox** — the note inventory inside the machine and the logic that plans which notes to hand out.
- **Dispenser** — the physical mechanism, behind an interface; **FakeDispenser** can be told to jam.
- **Outcome** and **PinResult** — enums for the bank's answers.

Notice what is missing: there is no `Account` class in the ATM, and no balance field. The ATM never holds money state about the customer. A design that puts `account.balance -= amount` inside the ATM is the most common mistake in this problem, because it makes the machine an authority it cannot be.

## Step 3: Assign responsibilities

| Responsibility | Owner | Reason |
|---|---|---|
| Decide which actions are allowed now | The current `AtmState` | Each state knows what makes sense in it |
| Count wrong PINs and lock the card | `BankService` | A thief could try three PINs at each of many machines; only the bank sees all of them |
| Check balance and daily limit, then debit | `BankService.withdraw`, atomically | Two machines can act on one account at once |
| Choose notes for an amount | `CashBox.plan` | It knows the inventory |
| Move notes | `Dispenser` | Hardware |
| Undo a debit when cash is not delivered | `Atm` calls `BankService.reverse` | The ATM is the only one that knows the hardware failed |
| Record what happened | `Atm.journal` | An audit trail per machine for reconciliation |

```mermaid title="ATM classes"
classDiagram
    class Atm {
        -state: AtmState
        -journal: List
        +insertCard(card)
        +enterPin(pin)
        +checkBalance()
        +withdraw(cents)
        +eject()
    }
    class AtmState {
        <<interface>>
        +insertCard(Atm, card)
        +enterPin(Atm, pin)
        +checkBalance(Atm)
        +withdraw(Atm, cents)
        +eject(Atm)
    }
    class Idle
    class CardInserted
    class Authenticated
    class OutOfService
    class BankService {
        <<interface>>
        +verifyPin(card, pin) PinResult
        +balance(card) long
        +withdraw(requestId, card, cents) Outcome
        +reverse(requestId)
    }
    class CashBox {
        -notes: TreeMap
        +plan(cents) Optional
        +remove(plan)
        +putBack(plan)
    }
    class Dispenser {
        <<interface>>
        +dispense(plan)
    }
    AtmState <|.. Idle
    AtmState <|.. CardInserted
    AtmState <|.. Authenticated
    AtmState <|.. OutOfService
    Atm --> AtmState
    Atm --> BankService
    Atm --> CashBox
    Atm --> Dispenser
```

What to notice: `Atm` depends only on interfaces for everything outside its own box. That is what lets the tests below run a whole scenario — wrong PINs, a jam, a locked card — with no hardware and no network.

## Step 4: The session as a state machine

```mermaid title="ATM session states"
stateDiagram-v2
    [*] --> Idle
    Idle --> CardInserted: insert card
    CardInserted --> CardInserted: wrong PIN (tries left)
    CardInserted --> Authenticated: correct PIN
    CardInserted --> Idle: eject
    CardInserted --> Idle: third wrong PIN (card retained)
    Authenticated --> Authenticated: balance or withdraw
    Authenticated --> Idle: eject
    Authenticated --> OutOfService: dispenser fault (card returned first)
    OutOfService --> Idle: engineer resets
```

Every event can arrive in every state — a customer can press "withdraw" with no card in the machine — so each state must answer every event. The State pattern makes that explicit: each state is a class, and the default methods on the interface say "not now" for anything the state does not handle. Compare that with a single `Atm` class full of `if (state == ...)` checks: adding the `OutOfService` state would mean editing every method, and forgetting one would let a broken machine take cards.

## The implementation

All parts live inside `public class AtmDemo { ... }` with `import java.util.*;` at the top.

### The bank

```java title="AtmDemo.java (part 1: the bank behind an interface)"
enum PinResult { OK, WRONG, LOCKED }
enum Outcome { APPROVED, INSUFFICIENT_FUNDS, DAILY_LIMIT, UNKNOWN_CARD }

interface BankService {
    PinResult verifyPin(String card, String pin);
    long balance(String card);
    /** Atomic check-and-debit. Repeating a requestId returns the first outcome. */
    Outcome withdraw(String requestId, String card, long cents);
    /** Undo an approved withdrawal (cash was not handed over). Idempotent. */
    void reverse(String requestId);
}

static final class InMemoryBank implements BankService {
    private static final int MAX_PIN_TRIES = 3;
    private final Map<String, Long> balances = new HashMap<>();
    private final Map<String, String> pins = new HashMap<>();
    private final Map<String, Integer> failedTries = new HashMap<>();
    private final Map<String, Long> withdrawnToday = new HashMap<>();
    private final Map<String, Outcome> seen = new HashMap<>();
    private final Map<String, long[]> approved = new HashMap<>(); // id -> {card idx, cents}
    private final Map<String, String> cardOf = new HashMap<>();
    private final long dailyLimit;

    InMemoryBank(long dailyLimit) { this.dailyLimit = dailyLimit; }

    void open(String card, String pin, long cents) {
        balances.put(card, cents);
        pins.put(card, pin);
    }

    public synchronized PinResult verifyPin(String card, String pin) {
        int tries = failedTries.getOrDefault(card, 0);
        if (tries >= MAX_PIN_TRIES) return PinResult.LOCKED;
        if (pin.equals(pins.get(card))) {
            failedTries.remove(card);
            return PinResult.OK;
        }
        failedTries.put(card, tries + 1);
        return tries + 1 >= MAX_PIN_TRIES ? PinResult.LOCKED : PinResult.WRONG;
    }

    public synchronized long balance(String card) { return balances.get(card); }

    public synchronized Outcome withdraw(String requestId, String card, long cents) {
        Outcome previous = seen.get(requestId);
        if (previous != null) return previous;            // a retry: same answer
        Outcome result;
        Long bal = balances.get(card);
        long today = withdrawnToday.getOrDefault(card, 0L);
        if (bal == null) result = Outcome.UNKNOWN_CARD;
        else if (bal < cents) result = Outcome.INSUFFICIENT_FUNDS;
        else if (today + cents > dailyLimit) result = Outcome.DAILY_LIMIT;
        else {
            balances.put(card, bal - cents);
            withdrawnToday.put(card, today + cents);
            approved.put(requestId, new long[] {cents});
            cardOf.put(requestId, card);
            result = Outcome.APPROVED;
        }
        seen.put(requestId, result);
        return result;
    }

    public synchronized void reverse(String requestId) {
        long[] a = approved.remove(requestId);             // second call finds nothing
        if (a == null) return;
        String card = cardOf.get(requestId);
        balances.merge(card, a[0], Long::sum);
        withdrawnToday.merge(card, -a[0], Long::sum);
    }
}
```

Three design decisions are packed into this class.

**`withdraw` is check-and-debit in one synchronized method.** The balance check, the daily-limit check and the debit happen under one lock, so two ATMs withdrawing from the same account at the same moment cannot both see "enough money". If the interface had separate `balance()` and `debit()` methods called one after the other by the ATM, the gap between them would be a race window. A real bank does the same thing with a database transaction or a conditional update such as `UPDATE accounts SET balance = balance - 60 WHERE id = ? AND balance >= 60`.

**Every withdrawal has a request ID, and the bank remembers its answer.** If the ATM sends `atm7-1`, the network drops the reply, and the ATM sends `atm7-1` again, the bank returns the stored `APPROVED` without debiting twice. The ID is made by the machine (machine ID plus a sequence number), so it is unique across the network.

**`reverse` is idempotent too.** It removes the approval record as it restores the balance, so a second reversal of the same request finds nothing and does nothing. Reversals get retried just like withdrawals.

PIN counting lives here as well. If the ATM counted wrong tries itself, a thief could try two PINs at each of a hundred machines.

### Cash and the dispenser

```java title="AtmDemo.java (part 2: cash inventory and dispenser)"
static final class CashBox {
    // Denomination in dollars -> number of notes; highest first.
    private final TreeMap<Integer, Integer> notes = new TreeMap<>(Comparator.reverseOrder());

    CashBox(Map<Integer, Integer> initial) { notes.putAll(initial); }

    long totalCents() {
        long t = 0;
        for (var e : notes.entrySet()) t += (long) e.getKey() * e.getValue() * 100;
        return t;
    }

    /** Finds notes that make the amount exactly, preferring large notes. */
    Optional<Map<Integer, Integer>> plan(long cents) {
        if (cents % 100 != 0) return Optional.empty();
        List<Integer> denoms = new ArrayList<>(notes.keySet());
        Map<Integer, Integer> chosen = new LinkedHashMap<>();
        return search(denoms, 0, (int) (cents / 100), chosen)
                ? Optional.of(chosen) : Optional.empty();
    }

    private boolean search(List<Integer> denoms, int i, int remaining,
                           Map<Integer, Integer> chosen) {
        if (remaining == 0) return true;
        if (i == denoms.size()) return false;
        int d = denoms.get(i);
        int max = Math.min(notes.get(d), remaining / d);
        for (int count = max; count >= 0; count--) {       // backtrack if needed
            if (count > 0) chosen.put(d, count); else chosen.remove(d);
            if (search(denoms, i + 1, remaining - count * d, chosen)) return true;
        }
        chosen.remove(d);
        return false;
    }

    void remove(Map<Integer, Integer> plan) { plan.forEach((d, c) -> notes.merge(d, -c, Integer::sum)); }
    void putBack(Map<Integer, Integer> plan) { plan.forEach((d, c) -> notes.merge(d, c, Integer::sum)); }
    @Override public String toString() { return notes.toString(); }
}

/** The physical mechanism. Real hardware can jam; this fake can be told to. */
interface Dispenser { void dispense(Map<Integer, Integer> plan) throws DispenseException; }
static final class DispenseException extends Exception {
    DispenseException(String m) { super(m); }
}
static final class FakeDispenser implements Dispenser {
    boolean jamNext;
    public void dispense(Map<Integer, Integer> plan) throws DispenseException {
        if (jamNext) { jamNext = false; throw new DispenseException("note jam"); }
    }
}
```

`CashBox.plan` answers "which notes make exactly this amount, given what is in the machine?" It walks the denominations from largest to smallest and, for each, tries the largest possible count first. If the rest cannot be made, it **backtracks** and tries one note fewer. The `TreeMap` with a reversed comparator keeps denominations in largest-first order.

Why not plain greedy? Greedy works for an unlimited supply of "canonical" note systems like 50/20/10, but an ATM has a limited supply. With fifty-dollar notes and twenty-dollar notes but no tens, greedy for $60 takes a fifty, is left with $10, and gives up — even though three twenties work. The demo hits exactly that case. Backtracking finds the answer, and with three or four denominations and amounts capped by the daily limit, the search is tiny.

The `Dispenser` interface is a thin wrapper over hardware. In a real machine it would be an **adapter** over a vendor's device driver (see [[d2-adapter]]); here `FakeDispenser` can be told to jam on the next call, which is how the test reaches the failure path.

### The session states

```java title="AtmDemo.java (part 3: session states)"
interface AtmState {
    default void insertCard(Atm atm, String card) { atm.show("card already inserted"); }
    default void enterPin(Atm atm, String pin) { atm.show("insert a card first"); }
    default void checkBalance(Atm atm) { atm.show("insert a card first"); }
    default void withdraw(Atm atm, long cents) { atm.show("insert a card first"); }
    default void eject(Atm atm) { atm.show("no card to eject"); }
    String name();
}

static final class Idle implements AtmState {
    public void insertCard(Atm atm, String card) {
        atm.card = card;
        atm.setState(new CardInserted());
        atm.show("enter PIN");
    }
    public String name() { return "Idle"; }
}

static final class CardInserted implements AtmState {
    public void enterPin(Atm atm, String pin) {
        switch (atm.bank.verifyPin(atm.card, pin)) {
            case OK -> { atm.setState(new Authenticated()); atm.show("PIN accepted"); }
            case WRONG -> atm.show("wrong PIN, try again");
            case LOCKED -> { atm.show("card locked, keeping card"); atm.retainCard(); }
        }
    }
    public void eject(Atm atm) { atm.returnCard(); }
    public String name() { return "CardInserted"; }
}

static final class Authenticated implements AtmState {
    public void checkBalance(Atm atm) {
        atm.show("balance " + money(atm.bank.balance(atm.card)));
    }
    public void withdraw(Atm atm, long cents) { atm.doWithdraw(cents); }
    public void eject(Atm atm) { atm.returnCard(); }
    public String name() { return "Authenticated"; }
}

static final class OutOfService implements AtmState {
    public void insertCard(Atm atm, String card) { atm.show("out of service, card refused"); }
    public String name() { return "OutOfService"; }
}
```

The interface uses Java's default methods for the "not allowed now" answers. Each state overrides only what it supports, so `Idle` is four lines and the refusal messages are written once. States here hold no data — the card number lives on the `Atm` — so a new instance per transition is cheap; they could equally be singletons.

### The ATM

```java title="AtmDemo.java (part 4: the Atm context and withdrawal)"
static final class Atm {
    final String id;
    final BankService bank;
    final CashBox cash;
    final Dispenser dispenser;
    final List<String> journal = new ArrayList<>();
    private AtmState state = new Idle();
    private int sequence = 0;
    String card;

    Atm(String id, BankService bank, CashBox cash, Dispenser dispenser) {
        this.id = id; this.bank = bank; this.cash = cash; this.dispenser = dispenser;
    }

    // The public API forwards every event to the current state.
    void insertCard(String c) { state.insertCard(this, c); }
    void enterPin(String p) { state.enterPin(this, p); }
    void checkBalance() { state.checkBalance(this); }
    void withdraw(long cents) { state.withdraw(this, cents); }
    void eject() { state.eject(this); }
    String stateName() { return state.name(); }

    void setState(AtmState s) { state = s; }
    void show(String msg) { System.out.println("  [" + state.name() + "] " + msg); }

    void returnCard() { show("card returned"); card = null; state = new Idle(); }
    void retainCard() { journal.add("RETAINED " + card); card = null; state = new Idle(); }

    void doWithdraw(long cents) {
        Optional<Map<Integer, Integer>> plan = cash.plan(cents);
        if (plan.isEmpty()) {                       // check the machine before the bank
            show("cannot dispense " + money(cents) + " with notes " + cash);
            return;
        }
        String requestId = id + "-" + (++sequence);
        Outcome outcome = bank.withdraw(requestId, card, cents);
        if (outcome != Outcome.APPROVED) {
            journal.add(requestId + " DECLINED " + outcome);
            show("declined: " + outcome);
            return;
        }
        cash.remove(plan.get());
        try {
            dispenser.dispense(plan.get());
            journal.add(requestId + " DISPENSED " + money(cents) + " " + plan.get());
            show("take your cash: " + plan.get());
        } catch (DispenseException e) {
            cash.putBack(plan.get());                // notes stayed in the machine
            bank.reverse(requestId);                 // compensate the debit
            journal.add(requestId + " REVERSED " + e.getMessage());
            show("could not dispense (" + e.getMessage() + "), account not charged");
            returnCard();
            state = new OutOfService();
            show("out of service until an engineer clears the jam");
        }
    }
}

static String money(long cents) { return String.format("$%d.%02d", cents / 100, cents % 100); }
```

`doWithdraw` is the heart of the problem. Read its order carefully:

1. **Plan the notes first.** If the machine cannot make the amount, refuse before involving the bank. Asking the bank first would debit the account for cash the machine cannot produce.
2. **Ask the bank to approve and debit**, with a fresh request ID.
3. **Take the notes out of inventory and dispense.**
4. **If dispensing fails, compensate**: put the notes back in the inventory count, reverse the debit at the bank, return the card and take the machine out of service.

Every outcome writes a journal line. The journal is what the bank's operations team reconciles against the bank's own records and the cash count when the machine is next serviced.

### Running a scenario

```java title="AtmDemo.java (part 5: scenario and tests)"
static int passed = 0, failed = 0;
static void check(String name, boolean ok) {
    System.out.println((ok ? "PASS " : "FAIL ") + name);
    if (ok) passed++; else failed++;
}

public static void main(String[] args) {
    InMemoryBank bank = new InMemoryBank(300_00);
    bank.open("4000-01", "1234", 500_00);
    bank.open("4000-02", "9999", 80_00);
    CashBox cash = new CashBox(Map.of(50, 10, 20, 10, 10, 0));
    FakeDispenser dispenser = new FakeDispenser();
    Atm atm = new Atm("atm7", bank, cash, dispenser);

    System.out.println("withdraw before a card:");
    atm.withdraw(20_00);
    System.out.println("card 4000-01:");
    atm.insertCard("4000-01");
    atm.enterPin("1111");
    atm.enterPin("1234");
    atm.checkBalance();
    atm.withdraw(60_00);                 // greedy 50 fails; 3 x 20 works
    atm.withdraw(30_00);                 // impossible with 50s and 20s only
    atm.withdraw(250_00);                // within balance, over the $300 daily limit
    dispenser.jamNext = true;
    atm.withdraw(40_00);                 // bank approves, hardware jams
    atm.insertCard("4000-01");
    System.out.println("state now " + atm.stateName());

    Atm atm2 = new Atm("atm8", bank, new CashBox(Map.of(20, 10)), new FakeDispenser());
    System.out.println("card 4000-02 at atm8:");
    atm2.insertCard("4000-02");
    atm2.enterPin("0000");
    atm2.enterPin("0001");
    atm2.enterPin("0002");
    System.out.println("state now " + atm2.stateName());

    System.out.println("journal atm7: " + atm.journal);
    System.out.println("Tests:");
    check("balance is 500 - 60 = 440", bank.balance("4000-01") == 440_00);
    check("cash box lost exactly three 20s", cash.totalCents() == 700_00 - 60_00);
    check("a retried request id is not charged twice",
            bank.withdraw("atm7-1", "4000-01", 60_00) == Outcome.APPROVED
                    && bank.balance("4000-01") == 440_00);
    bank.reverse("atm7-3");
    check("a second reversal changes nothing", bank.balance("4000-01") == 440_00);
    check("third wrong PIN locks the card",
            bank.verifyPin("4000-02", "9999") == PinResult.LOCKED);
    check("jammed machine refuses new cards", atm.stateName().equals("OutOfService"));
    System.out.println(passed + " passed, " + failed + " failed");
}
```

```output
withdraw before a card:
  [Idle] insert a card first
card 4000-01:
  [CardInserted] enter PIN
  [CardInserted] wrong PIN, try again
  [Authenticated] PIN accepted
  [Authenticated] balance $500.00
  [Authenticated] take your cash: {20=3}
  [Authenticated] cannot dispense $30.00 with notes {50=10, 20=7, 10=0}
  [Authenticated] declined: DAILY_LIMIT
  [Authenticated] could not dispense (note jam), account not charged
  [Authenticated] card returned
  [OutOfService] out of service until an engineer clears the jam
  [OutOfService] out of service, card refused
state now OutOfService
card 4000-02 at atm8:
  [CardInserted] enter PIN
  [CardInserted] wrong PIN, try again
  [CardInserted] wrong PIN, try again
  [CardInserted] card locked, keeping card
state now Idle
journal atm7: [atm7-1 DISPENSED $60.00 {20=3}, atm7-2 DECLINED DAILY_LIMIT, atm7-3 REVERSED note jam]
Tests:
PASS balance is 500 - 60 = 440
PASS cash box lost exactly three 20s
PASS a retried request id is not charged twice
PASS a second reversal changes nothing
PASS third wrong PIN locks the card
PASS jammed machine refuses new cards
6 passed, 0 failed
```

## Dry run: reading the output

| Step | State before | What happened | Why |
|---|---|---|---|
| withdraw with no card | Idle | refused | `Idle` does not override `withdraw`; the default refuses |
| insert card, PIN 1111 | CardInserted | "wrong PIN" | Bank counts 1 failure out of 3 |
| PIN 1234 | CardInserted → Authenticated | accepted | Bank resets the failure count |
| withdraw $60 | Authenticated | three $20 notes | Plan tries one $50, cannot make the remaining $10 without tens, backtracks to zero $50s, then 3 × $20 |
| withdraw $30 | Authenticated | cannot dispense | No combination of $50s and $20s makes $30; the bank was never asked |
| withdraw $250 | Authenticated | declined: DAILY_LIMIT | Five $50s exist, so the plan succeeds; but $60 + $250 exceeds the $300 daily limit, and the bank says no |
| withdraw $40, jam | Authenticated → OutOfService | not charged | Bank approved `atm7-3`, dispenser threw, notes returned to the count, debit reversed, card returned |
| insert card | OutOfService | refused | The broken machine does not take cards |
| card 4000-02, three wrong PINs | CardInserted → Idle | card retained | Third failure returns `LOCKED` |

The tests then prove the invariants: the account lost exactly $60, the cash box lost exactly three twenties, replaying request `atm7-1` returns the same answer without a second debit, reversing `atm7-3` a second time changes nothing, the locked card stays locked even with the right PIN, and the jammed machine stays out of service.

```quiz
Q: A design has the ATM call `bank.getBalance(card)`, compare it with the amount, and then call `bank.debit(card, amount)`. What is the main problem?
- [ ] It makes two network calls, which is slower than one
- [x] Another ATM can withdraw from the same account between the check and the debit, so both withdrawals can pass the check
- [ ] The ATM should store the balance locally to avoid asking the bank
- [ ] `getBalance` might return a stale value because of caching on the ATM
> This is a check-then-act race across machines. Both ATMs read $100, both see enough for $80, both debit, and the account ends at −$60. The fix is to make the check and the debit one atomic operation at the bank — a single `withdraw` call that approves and debits together, implemented with a lock, a transaction or a conditional update. Speed is a minor issue, and storing the balance on the ATM makes the problem worse, not better.
```

## Dispensing notes: greedy, Chain of Responsibility and backtracking

Many write-ups implement the dispenser as a **Chain of Responsibility**: a $50 handler takes as many fifties as it can and passes the remainder to a $20 handler, which passes to a $10 handler (see [[d2-chain-of-responsibility]]). It is a neat illustration of the pattern, and it is plain greedy in disguise.

| Approach | Finds an answer whenever one exists? | Note count | Complexity | Choose this when |
|---|---|---|---|---|
| Greedy / Chain of Responsibility | No — fails with limited inventory (the $60 case) | Fewest, when it works on canonical denominations | O(denominations) | Teaching the pattern, or the machine always has plenty of the smallest note |
| Greedy with backtracking (this lesson) | Yes | Prefers large notes; usually but not always fewest | Exponential in the worst case, tiny in practice (3–4 denominations, small amounts) | Real inventory with a few denominations |
| Dynamic programming over the amount | Yes | Provably fewest notes | O(amount ÷ smallest note × denominations × count) | Many denominations, or you must minimise notes |

Real machines often also apply a *mix policy*: give a few smaller notes even when large ones would do, so customers get change-friendly cash and the machine does not run out of one denomination early. That is a policy that will change, so in a fuller design `plan` would delegate to a strategy ([[d2-strategy]]).

```quiz
Q: An ATM holds 4 × $50 and 5 × $20, and no $10 notes. A customer asks for $80. What does a pure greedy (largest-first) dispenser do?
- [ ] Gives 1 × $50 and 1 × $20 and a $10 IOU
- [x] Takes one $50, is left with $30, cannot make $30 from $20s, and refuses — although 4 × $20 would work
- [ ] Gives 4 × $20, because greedy always finds the fewest notes
- [ ] Gives 2 × $50 and refunds $20
> Greedy commits to the largest note without looking ahead. After one $50, $30 remains, and $20 notes cannot make $30. Backtracking undoes the $50 and tries zero fifties, which leaves $80 = 4 × $20. This is why a dispenser needs either backtracking or dynamic programming once its inventory is limited.
```

## Back-of-the-envelope: cash and journal

Numbers in an ATM design are small, but two of them shape the software. Assume a busy machine handles 150 withdrawals a day averaging $80, and its cassettes hold $40,000 when full (all figures are illustrative; real ones vary widely by location and bank).

- Cash out per day: 150 × $80 = $12,000. A full load lasts $40,000 ÷ $12,000 ≈ 3.3 days, so the machine needs a refill about every three days — and a low-cash alert well before it runs dry, because a machine that can only dispense $20 notes refuses many amounts.
- Journal: if each transaction writes about 300 bytes of journal, 150 withdrawals plus perhaps as many balance checks and declines is about 300 × 300 B ≈ 90 KB a day, roughly 33 MB a year. Storage is never the problem; keeping the journal intact across power failures is.
- Bank side: the bank sees every machine at once. 2,000 machines × 300 requests a day = 600,000 requests a day, about 7 per second on average and perhaps 50 per second at the lunchtime peak. The atomic check-and-debit must hold up at that rate for the busiest accounts, which is easy for a database row lock.

```quiz
Q: An ATM's $20 cassette holds 2,500 notes and its $50 cassette holds 1,000 notes. Customers withdraw $9,000 a day, and the bank's planner assumes two thirds of the value goes out in $20 notes. About how many days until the $20 cassette is empty?
- [ ] About 2 days
- [x] About 8 days
- [ ] About 12 days
- [ ] About 25 days
> Value in $20 notes per day: $9,000 × 2/3 = $6,000, which is 300 notes. The cassette holds 2,500 notes, so 2,500 ÷ 300 ≈ 8.3 days. The $50 cassette holds $50,000 and loses $3,000 a day, so it lasts about 16 days; the twenties run out first. When they do, the machine cannot make amounts like $60 or $80, which is why dispensers report each denomination separately and why the planning algorithm must work with whatever is left.
```

## Concurrency: where the races are

An ATM serves one customer at a time, so the machine's own state is mostly single-threaded. The real races are elsewhere.

**Two machines, one account.** A couple shares a card number with two physical cards and both withdraw at once, or a fraudster with a cloned card withdraws while the owner does. The check-and-debit must be atomic at the bank, as `withdraw` is. Daily limits have the same problem: the "already withdrawn today" counter must be read and updated in the same atomic step.

**PIN tries across machines.** The failure counter lives at the bank and is updated under the same lock as the check. If it were per-machine, the lockout would be trivial to bypass.

**The machine's own background threads.** A real ATM has a supervisor thread that reports cash levels, and an engineer can open the safe and refill it. If the refill updates the `CashBox` while a withdrawal is planning notes, the plan can be based on counts that no longer exist. Guard the `CashBox` with a lock, or better, only allow refills in a maintenance state in which customer sessions are refused — a state machine solves a concurrency problem by making the two activities mutually exclusive.

**The UI and the hardware.** The keypad and card reader generate events asynchronously (a customer can press "cancel" while the dispenser is moving). Real controllers queue hardware events and handle them one at a time on a single thread, which is the simplest way to keep the state machine consistent.

## Failure walkthroughs

### The dispenser jams after the debit

1. The plan succeeds and the bank approves `atm7-3`; $40 has left the account.
2. The dispenser throws. The notes did not leave the machine.
3. The ATM puts the notes back in its inventory count and calls `bank.reverse("atm7-3")`. The account is restored.
4. The card is returned and the machine goes out of service, because a jammed dispenser will jam again.
5. If the reversal call itself fails (network down), the ATM must keep retrying it — the reversal is stored in a local queue and resent until acknowledged. Because `reverse` is idempotent, resending is safe.

### The bank does not answer

1. The ATM sends `withdraw(atm7-4, ...)` and the reply never arrives. The ATM does not know whether the account was debited.
2. It must not dispense, because it has no approval.
3. It sends `reverse(atm7-4)`. If the bank had approved, the reversal restores the money; if it never saw the request, the reversal is a no-op.
4. A subtle race remains: the original request might arrive at the bank *after* the reversal. A careful bank records reversed request IDs and refuses a late withdrawal with an ID it has already reversed.

Card networks handle exactly this situation with reversal messages that are sent when a response times out; the principle — "when unsure, undo, and make undo safe to repeat" — is the same.

### The cash was presented but not taken

Some machines retract notes the customer leaves behind. Whether the account is re-credited automatically depends on the bank and the machine, because the machine may not be able to count retracted notes reliably. This is why the journal matters: the uncertain cases are reconciled later against the physical cash count.

## Extending the design

| Extension | Where it goes |
|---|---|
| Deposits | A new `Authenticated` action; a `DepositSlot` hardware interface; the bank credits only after notes are counted and validated |
| Transfers between accounts | A bank-side operation; the ATM only collects input |
| Choose an account (current or savings) | A `SelectingAccount` state between `Authenticated` and the operation |
| Receipt printer out of paper | A flag that changes the menu ("no receipts available"), not a state — the machine still works |
| Preferred note mix | `NotePlanner` strategy injected into `CashBox` |
| Low-cash alert | `CashBox` notifies an observer when a denomination drops below a threshold ([[d2-observer]]) |
| Maintenance mode for refills | A `Maintenance` state that refuses cards and allows `refill` |
| Session timeout | A timer event that, in any state with a card, ejects the card (or retains it after a further timeout) |

## In real systems

Real ATMs run a controller application on an embedded PC, using vendor-neutral device APIs (industry standards exist for this, such as the XFS family) to talk to card readers, PIN pads and dispensers. PIN entry happens inside an encrypting PIN pad: the PIN is encrypted in the keypad hardware and never exists in plain text in the ATM's software. The ATM sends authorisation requests to the bank or a card network as structured financial messages, and every request and response carries identifiers for matching and reversals.

The software model in this lesson captures the core of that: hardware behind interfaces, an explicit state machine, the bank as the only authority, atomic check-and-debit, request IDs, reversals and a journal. Security in real deployments goes much further — encrypted links, tamper detection, skimming protection, certified hardware — and is out of scope for an LLD interview beyond saying that the PIN is never handled in clear by the controller.

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Session logic | State pattern | `enum` state + `switch` in each method | Three states that will never grow |
| Balance check | One atomic `withdraw` at the bank | `getBalance` then `debit` | Never — it is a race |
| Order of checks | Plan notes, then ask the bank | Ask the bank, then plan | Never — you would debit for cash you cannot dispense |
| Note planning | Backtracking | Greedy Chain of Responsibility; dynamic programming | Greedy for a teaching demo; DP to minimise notes over many denominations |
| Failure after debit | Reverse (compensation) | Two-phase commit between ATM and bank | Not practical: the dispenser cannot "prepare" and roll back moving paper |
| PIN lockout | At the bank | At the ATM | Never — attackers would rotate machines |

## Common mistakes

**Keeping the balance on the ATM.** The ATM is a terminal. It asks; the bank decides. Any `balance` field on the machine will be wrong the moment another channel changes the account.

**Debiting before checking the dispenser can make the amount.** The customer is charged for cash the machine cannot produce, and every such case needs a reversal. Plan first.

**Dispensing before debiting.** If the debit then fails, the cash is gone and cannot be compensated. Always secure the money first and undo the debit if the hardware fails.

**Undoing by deleting.** "Delete the debit row" loses the audit trail. A reversal is a new entry.

**Retrying without an ID.** A withdrawal retried after a timeout, with no ID, can debit twice. A reversal retried without idempotency can credit twice.

**One giant class.** An `Atm` that handles states with flags, counts notes, checks PINs and computes balances in one place cannot be tested without hardware and breaks when a state is added.

**Forgetting the card.** When the machine goes out of service mid-session, the customer's card must be returned (or deliberately retained, with a journal entry), not left inside.

> [!MISTAKE] "I'll wrap it all in a transaction"
> The dispenser is not a database. It cannot take part in a transaction or roll back paper that has moved. Interviewers want to hear "debit, dispense, and if dispensing fails, compensate with an idempotent reversal" — the saga idea from [[d4-saga]] at the scale of one machine.

## Interview perspective

A typical ATM interview spends five minutes on requirements, ten on entities and the state diagram, fifteen on code for the states and the withdrawal flow, and the rest on failures and extensions.

> [!INTERVIEW] What a strong answer sounds like
> "The ATM is a state machine — Idle, CardInserted, Authenticated, OutOfService — and every event is handled or refused in every state. The bank owns balances, limits and PIN lockout, and exposes one atomic withdraw call with a request ID. A withdrawal plans the notes first, then asks the bank, then dispenses; if the dispenser fails I reverse the debit with an idempotent call and take the machine out of service. Note planning uses backtracking because greedy fails when a denomination runs out."

Questions to expect and what to cover:

- **Draw the states and transitions.** Include the error transitions (wrong PIN, lockout, fault), not only the happy path.
- **Where is the PIN checked, and where is the lockout counter?** At the bank, so that switching machines does not reset it.
- **What happens if the notes jam?** Compensation, idempotent reversal, out-of-service, card returned.
- **What if the bank times out?** Do not dispense; send a reversal; the bank must tolerate a late original request.
- **How do you dispense $60 with only $50s and $20s?** Show why greedy fails and how backtracking or DP fixes it.
- **Two cards on one account withdraw at once?** Atomic check-and-debit at the bank.
- **How would you test this?** Fake bank and fake dispenser behind interfaces, a scenario test like the one above, and targeted tests for each failure path.
- **How do you add deposits?** New action in `Authenticated`, a new hardware interface, credit after validation.

Points are usually lost by putting the balance on the ATM, by ignoring failure after the debit, and by drawing only the happy-path states.

## Practice

### Exercise 1 (easy): a cancel button

Add `cancel()` to the ATM. In `CardInserted` and `Authenticated` it returns the card; in `Idle` and `OutOfService` it does nothing visible. Which classes change?

> [!HINT] Hint
> Add one default method to `AtmState` and override it where the behaviour differs.

> [!HINT] Solution
> Add `default void cancel(Atm atm) { }` to `AtmState` and `void cancel() { state.cancel(this); }` to `Atm`. Override in `CardInserted` and `Authenticated` with `public void cancel(Atm atm) { atm.returnCard(); }`. No other class changes — that is the payoff of the State pattern. A test: insert a card, enter the right PIN, cancel, and assert the state is `Idle` and the card field is `null`.

### Exercise 2 (medium): fewest notes with dynamic programming

Replace `CashBox.plan` with a dynamic-programming version that returns the combination with the **fewest notes** from the limited inventory, or empty if none exists. Test it on 4 × $50, 5 × $20 for $80 and $110.

> [!HINT] Hint
> Work in units of the smallest denomination (here $10). Let `best[a]` be the fewest notes that make `a`. Process each denomination as a bounded item: for each note of that type, update `best` from high amounts down to low, so a note is not reused.

> [!HINT] Solution
> With units of $10, the target for $80 is 8. Initialise `best[0] = 0` and all others to infinity, plus a `from[a]` array recording the last denomination used. For each denomination `d` (in units) with `n` notes, repeat `n` times: for `a` from target down to `d`, if `best[a - d] + 1 < best[a]`, set it and record `d`. This is the 0/1 knapsack trick applied once per physical note, O(target × total notes). Reconstruct by following `from` back from the target. For $80: 4 × $20 (4 notes) — the only option. For $110: 1 × $50 + 3 × $20 (4 notes); 2 × $50 would leave $10, which is impossible. Compare with backtracking: both find answers when they exist, but only DP guarantees the minimum count.

### Exercise 3 (hard): a late request after a reversal

In the bank, a withdrawal request can arrive *after* the ATM has already given up and sent a reversal for it. Change `InMemoryBank` so that a reversal for an unknown request ID is remembered, and a later `withdraw` with that ID is refused. Write a test for: reverse(`x`) arrives, then withdraw(`x`) arrives.

> [!HINT] Hint
> The bank needs a set of "tombstoned" IDs. Decide what `withdraw` should return for a tombstoned ID, and make sure the `seen` map stores that answer too.

> [!HINT] Solution
> Add `Set<String> reversedUnknown`. In `reverse`, if `approved.remove(id)` returns `null` and `seen` has no entry for `id`, add `id` to `reversedUnknown` and record `seen.put(id, Outcome.REVERSED)` (a new enum constant). In `withdraw`, the existing `seen` check now returns `REVERSED` before any balance logic runs, so the late request never debits. Test: `bank.reverse("x")`, then `bank.withdraw("x", card, 20_00)` returns `REVERSED` and the balance is unchanged; a normal `withdraw("y", ...)` still works. In production these tombstones need a retention period longer than any possible network delay, after which they can expire.

## Quick revision {#quick-revision}

- Entities: `Atm` (context, journal), `AtmState` (Idle, CardInserted, Authenticated, OutOfService), `BankService` (interface), `CashBox` (inventory and planning), `Dispenser` (hardware interface).
- State pattern: every event in every state; defaults refuse; adding a state touches no other state.
- The bank owns balances, daily limits and PIN lockout. The ATM never stores a balance.
- `withdraw(requestId, card, amount)` = atomic check-and-debit, idempotent by request ID. `reverse(requestId)` = idempotent compensation.
- Withdrawal order: plan notes → bank approves and debits → dispense → on failure put notes back, reverse, return card, go out of service.
- Greedy / Chain of Responsibility dispensing fails with limited inventory ($60 from $50s and $20s); use backtracking, or DP for fewest notes.
- Bank timeout: do not dispense; send a reversal; tolerate late originals with tombstones.
- Races: two machines on one account (atomic at bank), PIN tries across machines (counter at bank), refill during a session (maintenance state).

## Key takeaways {#key-takeaways}

- An ATM is a terminal, not an authority: every rule about money lives at the bank, behind an interface.
- The State pattern turns "what can the customer do now?" into small classes that each answer every event.
- Check-and-debit must be a single atomic operation, or two machines can overdraw one account.
- Plan the cash before taking the money, and compensate with an idempotent reversal when hardware fails after the debit.
- Greedy note selection is a pattern demo, not a correct dispenser; limited inventory needs backtracking or dynamic programming.
- Request IDs on every bank call make timeouts and retries safe, which is most of real-world ATM reliability.
