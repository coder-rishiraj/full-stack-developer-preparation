---
summary: A payment system moves money between customers, merchants and banks, and must never charge twice, never lose a payment and always be able to explain every cent. This lesson designs a Stripe-style payment platform end to end, then goes deep on the double-entry ledger, on idempotency and exactly-once business effects across an unreliable payment provider, and on the provider workflow, reconciliation and refunds, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 115
objectives:
  - Turn payment requirements into transaction-rate, API-rate and storage estimates, and explain why correctness rather than throughput drives the design
  - Design a double-entry ledger in integer minor units where every entry balances, balances are derived, and corrections are new entries
  - Implement idempotency keys with request fingerprints and in-progress states, and handle provider timeouts whose outcome is unknown without charging twice
  - Design the authorize, capture, refund and payout workflow with webhooks, an outbox and daily reconciliation that classifies and resolves breaks
  - Walk through provider, database and webhook failures and present the whole design in a 45-minute interview
---

## Introduction

A **payment system** takes money from a customer and delivers it, minus fees, to a merchant. When you press "Pay" in an online shop, the shop's payment platform asks a **payment service provider** (PSP), which talks to card networks and banks, to approve the charge; later the money actually moves between banks, the platform records who is owed what, and eventually it pays the merchant out. The engineering problem is not speed: even a large platform handles only hundreds of payments a second. The problem is **correctness under failure**. Networks time out after the bank has approved a charge, customers double-click, providers send the same notification twice, and every one of those must result in exactly one charge and a record that an auditor can follow to the cent.

An analogy: a payment platform is like a careful bookkeeper working with a courier service. The courier (the PSP) carries money between banks, but sometimes the courier's phone line drops before they say whether a delivery happened. The bookkeeper never guesses: every movement is written into a ledger in ink, always as two matching lines (money left here, money arrived there), and every evening the bookkeeper compares the ledger with the courier's own delivery report and investigates any difference. When the courier's line drops, the bookkeeper writes "pending" and calls back to ask, rather than sending a second courier. The analogy captures the three ideas of this lesson: **an immutable double-entry ledger**, **idempotent requests that never repeat an effect**, and **reconciliation against the outside world**. Where it breaks: a real platform has thousands of bookkeepers writing at once, so the ledger's rules must be enforced by the database and the code, not by care.

This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough. A closely related problem, a wallet that holds balances and transfers between users, is covered in [[d10-digital-wallet]].

## Before you start

- **Idempotency**: making a retried operation have the same effect as one call. See [[d4-idempotency]] and [[d6-idempotency]].
- **Delivery semantics and exactly-once scope**: what "exactly once" can and cannot mean across systems. See [[d4-delivery-semantics]] and [[d4-exactly-once-scope]].
- **Transactions and isolation**: atomic multi-row writes. See [[c7-transactions]] and [[c7-isolation-levels]].
- **The transactional outbox**: publishing events reliably after a commit. See [[d4-outbox-cdc]] and [[c11-transactional-outbox]].
- **Sagas and compensation**: multi-step workflows that undo steps with new actions. See [[d4-saga]] and [[d4-compensation]].
- **Event sourcing**: state derived from an append-only log. See [[d5-event-sourcing]].

## Requirements

### Functional requirements

1. **Accept payments** from customers by card and wallet methods, for merchants that integrate through an API.
2. **Authorize and capture.** Reserve funds now and collect later (for goods that ship later), or do both at once.
3. **Refunds**, full or partial, and handling of **disputes** (chargebacks) raised by the customer's bank.
4. **Merchant balances and payouts.** Track what each merchant is owed after fees and pay it to their bank account on a schedule.
5. **Status and notifications.** Merchants query a payment's status and receive webhooks when it changes.
6. **Multiple currencies**, each amount stored with its currency.

Out of scope unless asked: fraud models (treated as a scoring service), currency conversion pricing, invoicing and subscriptions, the card network internals.

### Non-functional requirements

- **No duplicate charges and no lost payments.** Every retry, double click or duplicate notification yields exactly one business effect.
- **Auditability.** Every cent can be traced: who, what, when, why. Records are immutable; mistakes are corrected by new entries. Records are kept for years (seven is common; the period depends on country and regulation).
- **Strong consistency for money.** A balance read for a payout decision must reflect every committed entry.
- **Security and compliance.** Card numbers never touch the platform's general systems: the **Payment Card Industry Data Security Standard** (PCI DSS) applies to any system that stores, processes or transmits card data, so the platform keeps that scope as small as possible through tokenization.
- **Availability with correctness first.** Payment APIs should be highly available, but when the system cannot be sure of an outcome, it reports "pending" rather than guessing.
- **Latency**: p99 under about 500 ms for the platform's own work; the provider and bank add their own time, often a second or more.

## Scale estimates

Assume a platform processing **$10 billion a year** at an average payment of **$50**, with a peak hour (a big sale day) **20 times** the yearly average rate. Each payment causes about **4 API calls** and about **4 ledger lines** over its life.

```js title="payments-estimate.js"
// Back-of-the-envelope numbers for a payment platform. Assumptions are named constants.
const VOLUME_PER_YEAR = 10e9;     // dollars processed per year
const AVG_TICKET = 50;            // average payment in dollars
const PEAK_FACTOR = 20;           // biggest sale hour versus the yearly average
const API_CALLS_PER_PAYMENT = 4;  // create, confirm, capture, status reads
const LEDGER_LINES = 4;           // journal lines per payment over its life (auth fee, capture...)
const LINE_BYTES = 250;           // one ledger line with ids, amounts, currency, timestamps
const PAYMENT_ROW_BYTES = 1000;   // payment record plus state history
const RETENTION_YEARS = 7;        // typical record-keeping requirement; varies by country
const SECONDS_PER_YEAR = 365 * 86400;

const r = (n, u) => (n >= 1e12 ? (n / 1e12).toFixed(1) + " T" : n >= 1e9 ? (n / 1e9).toFixed(1)
  + " G" : n >= 1e6 ? (n / 1e6).toFixed(1) + " M" : n >= 1e3 ? (n / 1e3).toFixed(1) + " k"
  : n.toFixed(1) + " ") + u;

const payments = VOLUME_PER_YEAR / AVG_TICKET;
const tps = payments / SECONDS_PER_YEAR;
console.log("payments/year:", r(payments, ""), "  money/s avg $" + (VOLUME_PER_YEAR /
  SECONDS_PER_YEAR).toFixed(0));
console.log("payments/s:    avg", r(tps, ""), "  peak", r(tps * PEAK_FACTOR, ""));
console.log("API calls/s:   peak", r(tps * PEAK_FACTOR * API_CALLS_PER_PAYMENT, ""));
const perYear = payments * (LEDGER_LINES * LINE_BYTES + PAYMENT_ROW_BYTES);
console.log("storage:       per year", r(perYear, "B"), "  kept", RETENTION_YEARS, "years",
  r(perYear * RETENTION_YEARS, "B"), "before replicas");
```

```output
payments/year: 200.0 M   money/s avg $317
payments/s:    avg 6.3    peak 126.8 
API calls/s:   peak 507.4 
storage:       per year 400.0 GB   kept 7 years 2.8 TB before replicas
```

What each line tells you:

- **Payments are few.** $10 billion a year is 200 million payments, about 6 a second on average and about 130 a second at the peak hour. Even with four API calls each, the platform handles about 500 requests a second at peak.
- **Money per second.** About $317 a second on average: every lost or duplicated payment is real money, which is why correctness, not throughput, drives every decision.
- **Storage is small.** About 400 GB a year and under 3 TB for seven years, before replicas. One well-run relational database cluster could hold it all; sharding becomes useful for isolation and growth, not raw size.

> [!NOTE] Correcting common notes on this problem
> Two figures often appear together in notes on this problem: "$10 billion a year" and "peak 10,000 transactions per second". They do not fit together: 200 million payments a year at 10,000 a second would be used up in under six hours. A platform genuinely at 10,000 payments a second processes hundreds of billions of dollars a year. A second common sketch says "begin a database transaction, insert the payment and ledger entries, call the provider, then commit". Holding a database transaction open across a network call to an external provider is a mistake: it holds locks for seconds, and if the commit fails after the provider charged the card, the charge has no record. The provider call belongs between two short transactions, as the idempotency section shows.

## API

```http title="payments-api.http"
# Create a payment. The client sends a unique key per logical payment attempt.
POST /v1/payments
Idempotency-Key: order-1042-attempt-1
{ "amount": 4999, "currency": "USD", "payment_method": "pm_tok_8f2...",
  "capture": "manual", "merchant_id": "m_1", "metadata": { "order_id": "1042" } }
-> 201 { "payment_id": "pay_1", "status": "authorized", "amount": 4999, "currency": "USD" }
-> 202 { "payment_id": "pay_2", "status": "pending" }       # outcome not yet known

POST /v1/payments/pay_1/capture   Idempotency-Key: ...   { "amount": 4999 }
POST /v1/payments/pay_1/refunds   Idempotency-Key: ...   { "amount": 2000, "reason": "..." }
GET  /v1/payments/pay_1                                   -> status and history
GET  /v1/balances/m_1                                     -> available and pending, per currency
POST /v1/payouts                  Idempotency-Key: ...   { "merchant_id": "m_1", ... }

# Platform -> merchant notifications, signed with HMAC so the merchant can verify them.
POST https://merchant.example/webhooks   { "type": "payment.captured", "id": "evt_77", ... }
```

Design notes: amounts are **integers in the currency's minor unit** (cents for USD, yen for JPY, which has no minor unit), never floating-point numbers. Every mutating call takes an **`Idempotency-Key`**: retrying with the same key returns the original result instead of repeating the effect. The `payment_method` is a **token** created by the provider's hosted card form in the customer's browser, so the card number goes straight to the provider and never reaches the platform's servers. A `202 pending` response is a legitimate answer: it means "we do not know yet", and the final status arrives by webhook. Webhooks carry their own event ID so merchants can deduplicate them, because they are delivered at least once.

## Data model

```sql title="schema (PostgreSQL, not run here)"
CREATE TABLE payments (
  payment_id      TEXT PRIMARY KEY,
  merchant_id     TEXT NOT NULL,
  amount          BIGINT NOT NULL CHECK (amount > 0),   -- minor units
  currency        CHAR(3) NOT NULL,
  status          TEXT NOT NULL,     -- created, pending, authorized, captured, failed, ...
  captured_amount BIGINT NOT NULL DEFAULT 0,
  refunded_amount BIGINT NOT NULL DEFAULT 0,
  psp_reference   TEXT UNIQUE,       -- the provider's id for this payment
  version         INT NOT NULL DEFAULT 0,
  created_at      TIMESTAMPTZ NOT NULL,
  CHECK (refunded_amount <= captured_amount AND captured_amount <= amount)
);

CREATE TABLE idempotency_keys (
  merchant_id  TEXT, key TEXT,
  fingerprint  TEXT NOT NULL,        -- hash of the request body
  state        TEXT NOT NULL,        -- in_progress, unknown, done
  response     JSONB,
  locked_until TIMESTAMPTZ,
  created_at   TIMESTAMPTZ NOT NULL,
  PRIMARY KEY (merchant_id, key)
);

-- The ledger: append-only. No UPDATE or DELETE is ever granted on these tables.
CREATE TABLE journal_entries (
  entry_id    TEXT PRIMARY KEY,      -- deterministic, e.g. 'capture:pay_1', for idempotency
  description TEXT, payment_id TEXT, created_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE ledger_lines (
  entry_id   TEXT REFERENCES journal_entries,
  account_id TEXT NOT NULL,          -- 'merchant:m_1:payable', 'psp:stripe:receivable', ...
  currency   CHAR(3) NOT NULL,
  debit      BIGINT NOT NULL DEFAULT 0 CHECK (debit >= 0),
  credit     BIGINT NOT NULL DEFAULT 0 CHECK (credit >= 0),
  CHECK ((debit = 0) <> (credit = 0))           -- each line is a debit or a credit
);

CREATE TABLE outbox (event_id TEXT PRIMARY KEY, type TEXT, payload JSONB,
                     created_at TIMESTAMPTZ, published_at TIMESTAMPTZ);
```

Why this shape:

- **The payment row is the workflow's state**, updated through a state machine with a version. The **ledger is the money's truth**, only ever appended to. Keeping them separate lets the workflow change status freely while the money record stays immutable.
- **Unique keys enforce idempotency in the database**: one idempotency record per merchant and key, one journal entry per deterministic entry ID, one payment per provider reference. Code bugs then become errors, not duplicate money.
- **Constraints guard invariants**: refunds cannot exceed captures, captures cannot exceed the authorized amount, and every ledger line is positive and one-sided. The rule that each entry's debits equal its credits is checked by the ledger service at write time and by a nightly job.
- **The outbox** stores events written in the same transaction as the state change, for reliable webhooks and internal consumers.

## High-level design

```mermaid title="Payment platform: API, workflow, ledger and provider"
flowchart LR
  C[Merchant checkout] --> API[Payment API]
  API --> IDEM[("Idempotency store")]
  API --> RISK[Fraud scoring]
  API --> WF[Payment workflow]
  WF --> DB[("Payments and ledger DB")]
  WF --> ADP[PSP adapter]
  ADP --> PSP[Payment service provider]
  PSP -->|webhooks| ADP
  DB --> OUT[Outbox relay]
  OUT --> BUS[("Event stream")]
  BUS --> WH[Merchant webhooks]
  BUS --> PO[Payouts]
  RECON[Reconciliation] --> DB
  PSP -->|settlement files| RECON
  BANK[Bank statements] --> RECON
```

What to notice: the provider is outside the platform's transaction boundary, so the workflow talks to it through an **adapter** that handles retries with idempotency keys, timeouts and webhooks. Everything that must happen after a state change (merchant webhooks, payouts, analytics) flows from the outbox through the event stream, never through direct calls in the request. And **reconciliation** is a separate loop that compares the platform's records with the provider's files and the bank's statements, catching anything every other mechanism missed.

The path of one card payment:

1. The customer enters card details in the provider's hosted form; the browser receives a token. The merchant's server calls `POST /v1/payments` with the token and an idempotency key.
2. The API records the idempotency key as `in_progress` (a unique insert, so a concurrent duplicate is rejected), scores the payment for fraud, and creates the payment row as `pending` in a short transaction.
3. The adapter asks the provider to authorize, passing the platform's own idempotency key for this payment so a retry cannot authorize twice.
4. The provider answers "authorized". In a second short transaction, the workflow updates the payment to `authorized`, stores the provider reference, records the idempotency key's response as `done`, and inserts a `payment.authorized` event into the outbox.
5. Later, the merchant ships and calls capture. The capture follows the same pattern; on success the ledger gets a balanced journal entry: the provider owes the platform the amount, the platform owes the merchant the amount minus fees, and the platform has earned the fee.
6. The outbox relay publishes events; the webhook service notifies the merchant with signed, retried deliveries.
7. A day or two later, the provider settles: money arrives in the platform's bank account, and a settlement file lists every transaction. Reconciliation matches each line with the ledger and posts the settlement entry. On the merchant's payout schedule, the payout service pays their available balance to their bank.

```mermaid title="Payment state machine"
stateDiagram-v2
  [*] --> PENDING
  PENDING --> AUTHORIZED: provider approves
  PENDING --> FAILED: declined
  PENDING --> PENDING: outcome unknown, resolver checks
  AUTHORIZED --> CAPTURED: capture
  AUTHORIZED --> VOIDED: cancel or authorization expires
  CAPTURED --> PARTIALLY_REFUNDED: partial refund
  CAPTURED --> REFUNDED: full refund
  PARTIALLY_REFUNDED --> REFUNDED: rest refunded
  CAPTURED --> DISPUTED: chargeback
```

What to notice: `PENDING` can loop on itself while the outcome is unknown; that is not an error state but an honest one. There is no edge back from `CAPTURED` to an earlier state: money that moved is undone only by new events (refund, dispute), never by rewinding.

## Double-entry ledger and immutable events {#d10-payment-ledger}

A **ledger** is the record of every movement of money. **Double-entry bookkeeping**, an accounting method several centuries old, records each movement as at least two **lines** in a **journal entry**: debits to some accounts and credits to others, with total debits equal to total credits. Money is never created or destroyed in the books; it only moves between accounts. This section explains why a payment system needs this rather than a balance column, how accounts and signs work, why amounts are integers, and how corrections, balances and multiple currencies are handled.

### Why not a balance column

The simplest design keeps `merchants.balance` and runs `UPDATE merchants SET balance = balance + 4825` on each capture. It fails in ways that matter for money:

- **No history.** The balance says what, never why. A dispute months later cannot be investigated from a number.
- **Silent corruption.** A bug that adds the amount twice, or a retry that applies it again, leaves no trace; the number is simply wrong.
- **No cross-check.** Nothing ties the merchant's balance to the cash the platform actually has, so errors show up only when the bank account and the promises to merchants disagree.

A double-entry ledger fixes all three: every change is an entry with a reason and an ID, duplicates are rejected by the entry ID, and the books balance by construction, so a whole-ledger check (all debits equal all credits) and a cash check (the cash account matches the bank statement) catch errors early.

### Accounts and signs

Each account has a **normal side**. **Asset** accounts (cash in the bank, money the provider owes the platform) increase with debits. **Liability** accounts (money the platform owes merchants) and **revenue** accounts (fees earned) increase with credits. A capture of a $50.00 payment with a fee of 2.9% plus 30 cents is one entry:

| Account | Debit | Credit | Meaning |
|---|---|---|---|
| `psp_receivable` (asset) | 5000 | | The provider owes the platform $50.00 |
| `merchant_m1_payable` (liability) | | 4825 | The platform owes the merchant $48.25 |
| `fee_revenue` (revenue) | | 175 | The platform earned $1.75 |

Debits 5000, credits 4825 + 175 = 5000: balanced.

### Integer minor units

Amounts are stored as integers in the currency's **minor unit** (cents). Binary floating-point numbers cannot represent most decimal fractions exactly, so sums drift: `0.1 + 0.2` is not `0.3`. Over millions of entries those errors make the books fail to balance. Rounding happens once, at a defined point (when the fee is computed), with a defined rule. Currencies differ: USD and EUR have 2 decimal places, JPY has 0, and a few currencies have 3, so the currency's exponent is part of the amount's meaning.

### A ledger that enforces its own rules

The simulation posts a capture, a retried copy of the same capture, the provider's settlement and a partial refund, and attempts an unbalanced entry:

```js title="double-entry-ledger.js"
// A double-entry ledger in integer cents. Every journal entry must balance.
console.log("floating point:", 0.1 + 0.2, "| cents:", 10 + 20);

const journal = [];                       // append-only
function post(id, description, lines) {
  const debits = lines.filter((l) => l.dr).reduce((s, l) => s + l.dr, 0);
  const credits = lines.filter((l) => l.cr).reduce((s, l) => s + l.cr, 0);
  if (debits !== credits) throw new Error(`${id} unbalanced: ${debits} != ${credits}`);
  if (journal.some((e) => e.id === id)) return `${id}: already posted`;  // idempotent
  journal.push({ id, description, lines });
  return `${id}: posted ${description}`;
}

// Balance = sum of lines for the account; never a column someone overwrites.
// Asset accounts grow with debits; liability and revenue accounts grow with credits.
function balance(account) {
  return journal.flatMap((e) => e.lines).filter((l) => l.acct === account)
    .reduce((s, l) => s + (l.dr ?? 0) - (l.cr ?? 0), 0);
}

// Customer pays $50.00; platform fee is 2.9% + 30 cents, kept as revenue.
const amount = 5000, fee = Math.round(amount * 0.029) + 30;
console.log(post("je1", "capture pay_1", [
  { acct: "psp_receivable", dr: amount },             // the provider owes us the money
  { acct: "merchant_m1_payable", cr: amount - fee },  // we owe the merchant
  { acct: "fee_revenue", cr: fee },
]));
console.log(post("je1", "capture pay_1 (retry)", [
  { acct: "psp_receivable", dr: amount }, { acct: "merchant_m1_payable", cr: amount - fee },
  { acct: "fee_revenue", cr: fee },
]));
// The provider settles to our bank account a day later.
console.log(post("je2", "settlement batch 77", [
  { acct: "bank_cash", dr: amount }, { acct: "psp_receivable", cr: amount },
]));
// Partial refund of $20.00: a new entry, not an edit. The fee is not returned here,
// and for simplicity the refund is paid straight from our cash.
console.log(post("je3", "refund 2000 of pay_1", [
  { acct: "merchant_m1_payable", dr: 2000 }, { acct: "bank_cash", cr: 2000 },
]));
try {
  post("je4", "typo", [{ acct: "bank_cash", dr: 100 }, { acct: "fee_revenue", cr: 10 }]);
} catch (e) { console.log("rejected:", e.message); }

// Show each account on its normal side, as an accountant would read it.
const normal = { bank_cash: 1, psp_receivable: 1, merchant_m1_payable: -1, fee_revenue: -1 };
for (const [a, sign] of Object.entries(normal))
  console.log(a.padEnd(20), (sign * balance(a) / 100).toFixed(2), sign > 0 ? "(asset)" : "(owed/earned)");
const sum = journal.flatMap((e) => e.lines).reduce((s, l) => s + (l.dr ?? 0) - (l.cr ?? 0), 0);
console.log("sum of all debits minus credits:", sum);
```

```output
floating point: 0.30000000000000004 | cents: 30
je1: posted capture pay_1
je1: already posted
je2: posted settlement batch 77
je3: posted refund 2000 of pay_1
rejected: je4 unbalanced: 100 != 10
bank_cash            30.00 (asset)
psp_receivable       0.00 (asset)
merchant_m1_payable  28.25 (owed/earned)
fee_revenue          1.75 (owed/earned)
sum of all debits minus credits: 0
```

What happened:

1. **Floating point versus cents.** The first line shows why money is never a floating-point number.
2. **Capture.** Entry `je1` records the $50.00 capture: the provider owes $50.00, the merchant is owed $48.25, the fee is $1.75.
3. **Retry.** The capture handler ran twice (a retried request). The entry ID `je1` already exists, so the second post is ignored. In a database this is the primary key on `entry_id`, and the ID is deterministic (for example `capture:pay_1`), so any retry produces the same ID.
4. **Settlement.** When the provider pays out, cash increases and the receivable goes to zero: the provider no longer owes anything for this payment.
5. **Refund.** $20.00 is refunded as a **new** entry that reduces what is owed to the merchant and reduces cash. The original capture entry is untouched.
6. **Unbalanced entry rejected.** A buggy entry with debits 100 and credits 10 never reaches the journal.
7. **Balances are derived** by summing lines: cash $30.00, merchant owed $28.25, fees $1.75. Cash equals what the platform owes plus what it earned, and the sum of all debits minus credits across the whole journal is 0.

### Immutability and corrections

Ledger rows are never updated or deleted. If an entry was wrong (a fee calculated with the wrong rate), the fix is a **reversing entry** that exactly cancels it, followed by a correct entry, each with a reason. The history then shows the mistake, its correction and who made it, which is exactly what auditors and support need. This is a form of **event sourcing** ([[d5-event-sourcing]]): the journal is the source of truth, and every balance is a view computed from it.

### Reading balances fast

Summing every line on every balance read gets slow for a merchant with millions of payments. Two common answers:

- **Materialized balances** updated in the same transaction as the lines (`account_balances(account_id, currency, balance, version)`), so a balance read is one row and always consistent with the lines. The ledger remains the truth; a nightly job recomputes balances from lines and alerts on any difference.
- **Checkpoints**: store the balance at the end of each day and sum only today's lines on top.

A materialized balance row for a very busy account (the platform's own fee account, a marketplace's main account) becomes a **hot row**, since every entry updates it. Splitting such accounts into several sub-accounts, or updating their balances asynchronously from the lines, removes the contention.

### Multiple currencies

Each line carries a currency, and an entry must balance **per currency**. Converting money is itself an entry with lines in two currencies through a conversion account, recording the rate used. Never sum amounts of different currencies.

```quiz
Q: A refund was posted for $200.00 instead of $20.00. What is the correct fix in a double-entry ledger?
- [ ] UPDATE the refund's lines to 2000 cents
- [ ] DELETE the refund entry and post a new one for $20.00
- [x] Post a reversing entry that exactly cancels the $200.00 refund, then post a correct $20.00 refund entry, both with a reason referencing the original
- [ ] Adjust the merchant's balance column by $180.00
> The ledger is append-only so that every change, including mistakes and their fixes, stays visible and traceable. Updating or deleting rows destroys the audit trail and can break reconciliation with records already sent to the provider or bank. A direct balance adjustment without lines would break the invariant that balances are derived from the journal. Reversal plus re-entry keeps the books balanced at every step.
```

## Idempotency and exactly-once business effect {#d10-payment-idempotency}

**Idempotency** means that performing an operation several times has the same effect as performing it once. In payments it is the main defence against double charges. Messages between systems can only be delivered at least once or at most once; **exactly-once delivery** across a network is not achievable in general. What a payment system can achieve is an **exactly-once business effect**: however many times a request or notification arrives, the customer is charged once and the ledger records it once. This section builds that from idempotency keys, fingerprints, in-progress states, provider-side keys and a resolver for unknown outcomes.

### Where duplicates come from

- **Client retries.** The merchant's server sends `POST /payments`, the platform charges the card, and the response is lost; the merchant retries.
- **Double clicks** and browser resubmissions.
- **The platform's own retries** to the provider after a timeout.
- **Webhooks** from the provider, delivered at least once, sometimes out of order.
- **Message redelivery** inside the platform when a consumer crashes after acting but before acknowledging.

Each needs the same answer: recognise the repeat and return the original result.

### Idempotency keys, step by step

The client generates a unique key per **logical operation** (one key for "pay for order 1042", reused on every retry of that operation; a new key for a genuinely new attempt after a decline). The server:

1. **Claims the key** with a unique insert: `INSERT INTO idempotency_keys (merchant_id, key, fingerprint, state) VALUES (..., 'in_progress') ON CONFLICT DO NOTHING`. If the insert succeeds, this request owns the operation.
2. **If the key exists**, compares the stored **fingerprint** (a hash of the request body) with this request's. A different body under the same key is a client bug; reject it with an error rather than return a result for a different request. If the stored state is `in_progress`, another copy of the request is running right now; return a "retry later" response (409) instead of running a second copy. If it is `done`, return the stored response.
3. **Performs the operation**, including the provider call, outside any long database transaction.
4. **Stores the result**: in one short transaction, update the payment, append ledger entries, insert the outbox event and set the key's state to `done` with the response.

Keys are kept for a defined period (providers commonly keep them for at least 24 hours; Stripe documents this window), after which a reused key is treated as new.

### The unknown outcome

The hardest case is a **timeout** to the provider. The request may have failed before the provider saw it, or the provider may have charged the card and the response was lost. The platform must not report failure (the customer may have been charged) and must not blindly retry with a new request (that might charge twice). The answer has two parts:

- **Pass an idempotency key to the provider** as well, derived from the platform's payment ID. A retry with the same key cannot create a second charge at the provider.
- **Mark the payment `unknown` (pending)** and let a **resolver** ask the provider for the outcome, by that key or the provider reference, until it knows. Clients asking meanwhile get "pending".

The simulation runs the whole protocol against a simulated provider that honours its own idempotency key and can lose a response after charging:

```js title="idempotent-payments.js"
// Idempotency keys in front of a payment provider (PSP) that can time out.
// Simulated PSP: it honours its own idempotency key, so a retry never charges twice.
const psp = { charges: new Map(), failNextResponse: false };
function pspCharge(key, amount) {
  if (!psp.charges.has(key)) psp.charges.set(key, { id: "ch_" + (psp.charges.size + 1), amount });
  if (psp.failNextResponse) {                   // charge happened, reply lost on the way back
    psp.failNextResponse = false;
    throw new Error("timeout");
  }
  return psp.charges.get(key);
}
const pspLookup = (key) => psp.charges.get(key) ?? null;

const store = new Map();   // idempotency key -> { fingerprint, state, response }
const fingerprint = (body) => JSON.stringify(body);

function createPayment(key, body) {
  const fp = fingerprint(body);
  const rec = store.get(key);
  if (rec) {
    if (rec.fingerprint !== fp) return "422 key reused with a different request";
    if (rec.state === "in_progress") return "409 same request still in progress, retry later";
    if (rec.state === "unknown") return "202 still pending";
    return `${rec.response} (replayed)`;
  }
  // INSERT ... ON CONFLICT DO NOTHING: only one caller creates the record.
  store.set(key, { fingerprint: fp, state: "in_progress" });
  try {
    const ch = pspCharge("pay-" + key, body.amount);
    return finish(key, `201 succeeded ${ch.id} amount ${ch.amount}`);
  } catch {
    // Unknown outcome: do not report failure, do not charge again blindly.
    store.get(key).state = "unknown";
    return "202 pending (outcome unknown, checking with provider)";
  }
}
function finish(key, response) {
  Object.assign(store.get(key), { state: "done", response });
  return response;
}
// A background resolver asks the provider what happened, using the same key.
function resolveUnknown() {
  for (const [key, rec] of store) if (rec.state === "unknown") {
    const ch = pspLookup("pay-" + key);
    console.log("resolver:", key, "->", finish(key, ch ? `201 succeeded ${ch.id} amount ${ch.amount}`
      : "402 failed, nothing charged"));
  }
}

console.log("A:", createPayment("k1", { amount: 4999, card: "tok_visa" }));
console.log("B:", createPayment("k1", { amount: 4999, card: "tok_visa" }));
console.log("C:", createPayment("k1", { amount: 9999, card: "tok_visa" }));
psp.failNextResponse = true;
console.log("D:", createPayment("k2", { amount: 1500, card: "tok_mc" }));
console.log("D2:", createPayment("k2", { amount: 1500, card: "tok_mc" }));
store.set("k3", { fingerprint: fingerprint({ amount: 10 }), state: "in_progress" });
console.log("E:", createPayment("k3", { amount: 10 }));
resolveUnknown();
console.log("F:", createPayment("k2", { amount: 1500, card: "tok_mc" }));
console.log("provider charges:", psp.charges.size);
```

```output
A: 201 succeeded ch_1 amount 4999
B: 201 succeeded ch_1 amount 4999 (replayed)
C: 422 key reused with a different request
D: 202 pending (outcome unknown, checking with provider)
D2: 202 still pending
E: 409 same request still in progress, retry later
resolver: k2 -> 201 succeeded ch_2 amount 1500
F: 201 succeeded ch_2 amount 1500 (replayed)
provider charges: 2
```

What happened:

1. **A** creates a payment; the provider charges `ch_1`.
2. **B** is a retry with the same key and body: the stored response is replayed, and no second charge happens.
3. **C** reuses the key with a different amount. The fingerprint differs, so the request is rejected with 422 rather than silently returning the $49.99 result for a $99.99 request.
4. **D**: the provider charged the card but the response was lost. The platform answers `202 pending` and marks the key `unknown`. **D2**, a client retry during that time, also gets "pending", not a second attempt.
5. **E**: a request whose key is still `in_progress` (a concurrent duplicate) gets 409 and is told to retry later.
6. **The resolver** looks up the charge at the provider by the same key, finds `ch_2`, and records success. **F**, the next client retry, receives the final result.
7. **Two charges in total**, one per logical payment, despite seven calls.

> [!WARNING] Never wrap the provider call in a database transaction
> Opening a transaction, calling the provider, then committing holds row locks for the length of a network call (often seconds), and if the commit fails after the provider succeeded, the charge exists with no record. Use two short transactions around the call, with the idempotency record and the resolver covering the gap.

### Idempotency everywhere downstream

The same principle applies at every hop:

- **Webhooks from the provider**: deduplicate by the provider's event ID, and apply state changes only if they move the state machine forward (a late `authorized` event after `captured` is ignored).
- **Ledger posts**: deterministic entry IDs, so replays are rejected by the primary key.
- **Internal consumers** of the event stream: record processed event IDs in the same transaction as their effect ([[c11-idempotent-consumers]]).
- **Payouts**: an idempotency key per payout batch and merchant, so a retried payout run cannot pay twice.

Verify a webhook's signature before acting on it, and for high-value transitions confirm the status by calling the provider's API, since a forged or replayed notification must not be able to mark a payment as paid.

```quiz
Q: The platform's call to the provider times out after 10 seconds. The engineer's handler catches the timeout, marks the payment FAILED, and tells the merchant to retry with a new idempotency key. What can go wrong?
- [ ] Nothing: a timeout means the provider never received the request
- [x] If the provider did charge the card, the platform reports failure for a successful charge, and the merchant's new attempt with a new key charges the customer a second time
- [ ] The idempotency key store fills up
- [ ] The ledger becomes unbalanced immediately
> A timeout means the outcome is unknown, not that the call failed. The correct response is "pending", retaining the same idempotency key (both the platform's and the provider's), with a resolver asking the provider for the real outcome. Declaring failure and inviting a new key turns one network hiccup into a double charge, which is the exact bug idempotency exists to prevent.
```

## PSP workflow, reconciliation and refunds {#d10-payment-reconciliation}

The **payment service provider** (PSP) is the company that connects the platform to card networks and banks: it tokenizes cards, sends authorization requests, and later settles the money. The platform cannot see inside it, so it must model the provider's workflow precisely, react to its notifications, and check its own records against the provider's reports. This section covers authorization, capture and settlement, refunds and disputes, and **reconciliation**, the process that compares records from different sources and resolves every difference.

### Authorize, capture, settle

A card payment has distinct stages, each with its own timing:

1. **Authorization.** The provider asks the customer's bank (through the card network) to approve the amount. If approved, the funds are **held** on the customer's account but not moved. Authorizations expire if not captured, commonly after about a week, but the window varies by network, card type and merchant category.
2. **Capture.** The merchant confirms the charge (fully or partly, never more than authorized). Many merchants capture immediately; marketplaces and shops that ship later capture on fulfilment.
3. **Settlement.** The provider collects funds from the networks and pays the platform, usually in a daily batch one or two business days after capture, minus its fees, together with a **settlement report** listing each transaction.
4. **Payout.** The platform pays merchants their available balances on their schedule.

Some payment methods (bank transfers, some wallets) have no separate authorization, and some (like bank debits) can fail days after appearing to succeed; the state machine handles each method's real behaviour rather than assuming cards. **3-D Secure** and similar customer authentication steps add a redirect or in-app challenge before authorization, which is why `pending` with a "requires action" substatus exists.

### Refunds

A **refund** returns captured money to the customer. It is a new operation with its own idempotency key, its own provider call and its own ledger entry; it never edits the original payment's entries. Rules to enforce: the total refunded never exceeds the captured amount (a database check constraint), refunds of unsettled payments may be handled as voids by the provider, and the fee policy (whether the platform returns its fee) is explicit in the entry. If the merchant's balance is too low to cover a refund, the platform records a negative balance and recovers it from future payments or the merchant's bank account.

A **dispute** (chargeback) is a refund forced by the customer's bank. The provider notifies the platform; the disputed amount and a dispute fee are debited from the merchant's balance through ledger entries; the merchant can submit evidence; if the merchant wins, a reversing entry restores the money.

### Reconciliation

Even with idempotency and outboxes, the platform's records and the outside world can disagree: a webhook was never delivered, a resolver gave up, the provider changed an amount, a bug posted the wrong fee. **Reconciliation** is a daily (or more frequent) process that compares:

- the platform's **ledger** of captures, refunds and fees,
- the provider's **settlement report**, line by line,
- the **bank statement** showing what actually arrived.

Every difference is a **break**, classified by type and routed: some are fixed automatically (a pending payment that the provider shows as settled is marked captured and its entry posted), others are queued for people to investigate. Unexplained breaks block payouts for the affected merchant until resolved.

The simulation reconciles a day's ledger records with a provider settlement file, then checks the file's net total against the bank deposit:

```js title="reconciliation.js"
// Daily reconciliation: our ledger's view of captured payments versus the
// provider's settlement report, then the report total versus the bank deposit.
const ours = [
  { ref: "ch_1", amount: 4999, status: "captured" },
  { ref: "ch_2", amount: 1500, status: "captured" },
  { ref: "ch_3", amount: 2500, status: "captured" },
  { ref: "ch_4", amount: 800,  status: "pending" },    // outcome still unknown to us
  { ref: "ch_6", amount: 1200, status: "refunded" },
  { ref: "ch_7", amount: 650,  status: "captured" },   // not in today's file
];
const report = [                                         // provider settlement file
  { ref: "ch_1", gross: 4999, fee: 175 },
  { ref: "ch_2", gross: 1500, fee: 74 },
  { ref: "ch_3", gross: 2000, fee: 88 },                 // different amount
  { ref: "ch_4", gross: 800,  fee: 53 },                 // provider did charge it
  { ref: "ch_5", gross: 3000, fee: 117 },                // we have no record at all
  { ref: "ch_6", gross: -1200, fee: 0 },                 // refund settles as a negative line
];
const bankDeposit = 10592;

const byRef = new Map(ours.map((o) => [o.ref, o]));
const seen = new Set();
const breaks = [];
let matched = 0;
for (const line of report) {
  const o = byRef.get(line.ref);
  seen.add(line.ref);
  const expected = o && (o.status === "refunded" ? -o.amount : o.amount);
  if (!o) breaks.push(`${line.ref}: in report, missing in ledger -> investigate, maybe lost webhook`);
  else if (o.status === "pending") breaks.push(`${line.ref}: we say pending, provider settled -> ` +
    "mark captured and post the entry");
  else if (expected !== line.gross) breaks.push(`${line.ref}: amount ${expected} vs ${line.gross}` +
    " -> hold and investigate");
  else matched++;
}
for (const o of ours) if (!seen.has(o.ref) && o.status === "captured")
  breaks.push(`${o.ref}: captured in ledger, not settled -> check next file, then escalate`);

console.log(`report lines ${report.length}, matched ${matched}, breaks ${breaks.length}`);
breaks.forEach((b) => console.log("  BREAK", b));
const net = report.reduce((s, l) => s + l.gross - l.fee, 0);
console.log(`report net ${net} vs bank deposit ${bankDeposit}:`,
  net === bankDeposit ? "match" : `differ by ${bankDeposit - net}`);
```

```output
report lines 6, matched 3, breaks 4
  BREAK ch_3: amount 2500 vs 2000 -> hold and investigate
  BREAK ch_4: we say pending, provider settled -> mark captured and post the entry
  BREAK ch_5: in report, missing in ledger -> investigate, maybe lost webhook
  BREAK ch_7: captured in ledger, not settled -> check next file, then escalate
report net 10592 vs bank deposit 10592: match
```

What happened:

1. **Three lines matched**: `ch_1`, `ch_2` and the refund `ch_6` (which settles as a negative line).
2. **Amount mismatch** on `ch_3`: the ledger says 2500, the provider settled 2000. This might be a partial capture the platform failed to record, or a provider error. It is held for investigation, and the merchant's payout for that amount waits.
3. **Pending but settled** `ch_4`: the platform never learned the outcome (the resolver had not finished), but the provider settled it. The automatic fix marks it captured and posts the entry: this is the safety net for the unknown-outcome case.
4. **Missing in ledger** `ch_5`: the provider settled a payment the platform has no record of. Possibly a lost webhook for a payment created outside the normal path, possibly fraud. It needs a person.
5. **Not settled** `ch_7`: captured in the ledger but absent from today's file. Often it simply settles tomorrow; if it is still missing after the expected window, it is escalated.
6. **Bank check.** The report's net total (gross minus fees) equals the bank deposit, 10,592 cents, so the provider paid what its report says. A difference there would point at the provider or the bank, not at individual payments.

### Events and webhooks to merchants

Merchants learn about status changes through webhooks published from the outbox: the state change and the event are written in one transaction, a relay publishes them, and a webhook service delivers each event with retries and exponential backoff for a day or more, signing each payload with an HMAC so merchants can verify it. Because deliveries repeat and can arrive out of order, each event carries an ID and the payment's current version, and merchants are told to deduplicate and to fetch the payment when in doubt.

```quiz
Q: Reconciliation finds a payment that the provider settled yesterday, but the platform still has it in PENDING with no ledger entry. What most likely happened, and what should the system do?
- [ ] The provider double-charged; refund the customer immediately
- [ ] The bank statement is wrong; ignore the line
- [x] The platform never learned the outcome (lost response or webhook, resolver not finished); mark the payment captured through the normal state machine, post its ledger entry with its deterministic ID, emit the event, and investigate why the resolver missed it
- [ ] Delete the pending payment and recreate it
> A settled line with a matching pending payment is the classic unknown-outcome case. The settlement report is strong evidence of success, so the system completes the payment through the same idempotent path it would have used normally (so a late webhook arriving afterwards is a harmless duplicate). It also counts as a signal that the resolver or webhook handling has a gap worth fixing.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | Checkout code calls the provider directly; status in an orders table | Retries charge twice; no ledger; reconciliation by hand |
| 2. Payment service | Idempotency keys, payment state machine, provider adapter | Mutable balance columns, no audit trail |
| 3. Ledger and outbox | Double-entry journal, outbox-driven webhooks, daily reconciliation | Hot balance rows; one database for everything |
| 4. Partition | Payments and ledger sharded by merchant; platform accounts split into sub-accounts; read replicas for history | Cross-shard entries (marketplace splits); provider outages |
| 5. Multi-provider, multi-region | Routing across several providers; regional deployments for data residency | Consistency of global balances; regulatory differences |

Specific scaling points:

- **Shard by merchant.** Most entries touch one merchant's accounts plus platform accounts. Platform accounts (fee revenue, provider receivable) are split into many sub-accounts so every shard has its own, and they are summed for reporting.
- **Hot merchants** (a giant marketplace) get dedicated shards and split balance accounts.
- **Provider limits** and latency, not the platform's databases, are usually the ceiling during sales; adapters use connection pools, circuit breakers and, with several providers, failover routing.
- **History reads** (dashboards, exports) go to replicas or a separate analytics store fed by the event stream, never to the primary ledger.

## Failure handling

**The provider times out or is down.** Payments stay `pending`, the resolver polls by idempotency key, and the circuit breaker stops new calls from piling up ([[d7-circuit-breakers]]). With a second provider, new payments (not retries of existing ones, which must stay with the provider that might have charged) are routed there.

**The platform crashes after the provider charged, before recording it.** The idempotency key is `in_progress` with an expired lock. The resolver finds such keys, asks the provider, and completes or fails them. If even that misses, reconciliation catches it the next day.

**Webhooks are duplicated, delayed or out of order.** Deduplicate by event ID, apply only forward transitions, confirm with the provider's API when it matters.

**The database primary fails.** Payments API returns errors or `pending`; clients retry with the same keys after failover. Use synchronous replication for the ledger database so no committed entry is lost ([[d4-sync-async-replication]]).

**The outbox relay stops.** Events accumulate in the outbox table; nothing is lost; webhooks are late. Alert on the age of the oldest unpublished event.

**A bug posts wrong fees for a day.** The nightly invariant checks (each entry balances; balances equal summed lines; cash equals bank) and reconciliation surface it; the fix is reversing and correcting entries, with payouts held for affected merchants.

**A merchant's payout fails** (closed bank account). The payout is reversed by a ledger entry that returns the money to the merchant's balance, and the merchant is notified.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Balance storage | Materialized balance updated with lines | Computed from lines on read | Frequent balance reads, payouts | Low volume, simplest correctness |
| Capture | Separate authorize and capture | Single charge | Goods ship later; amount may change | Digital goods delivered at once |
| Idempotency store | Same database as payments | Separate fast store | Record and effect committed together | Very high rate; accept a weaker link |
| Provider | One provider | Several with routing | Simplicity, smaller volume | Resilience, cost and approval-rate optimisation |
| Build vs buy | Use a provider's full platform (accounts, payouts) | Build ledger and workflow in-house | Small team, standard needs | Marketplace or financial product needing control |
| Reconciliation frequency | Daily batch | Near-real-time on each report and webhook | Standard settlement cycles | High volume; earlier detection is worth the cost |
| Events | Outbox in the same database | Change data capture from the log | Explicit event design | Many tables, existing CDC infrastructure |

On the module's five axes: payments choose **consistency** over availability whenever they conflict, reporting `pending` instead of guessing; **latency** is dominated by the provider and accepted; **complexity** goes into idempotency, state machines and reconciliation, because each prevents a class of money errors; **cost** is dominated by provider fees rather than infrastructure; and the **failure behaviour** is designed so that every failure leaves a recoverable, explainable state.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: are we the merchant or a payment platform for many merchants? Payment methods? Authorize and capture separately? Refunds, disputes, payouts? Currencies? State the non-functional requirements: no double charges, no lost payments, immutable audit trail, PCI scope minimised, correctness over availability.

**Minutes 5-10: estimates.** "$10 billion a year at $50 average is 200 million payments, about 6 a second, maybe 130 at a sale peak. Throughput is not the problem; storage is a few hundred gigabytes a year. The design is driven by correctness."

**Minutes 10-15: API and data model.** Payments API with idempotency keys, integer minor units, tokens instead of card numbers, pending as a valid response. Payments table with a state machine, idempotency table, journal entries and ledger lines, outbox.

**Minutes 15-22: high-level design.** Draw the API, idempotency store, workflow, provider adapter, database, outbox, webhooks, payouts and reconciliation. Walk one payment from token to settlement.

**Minutes 22-40: deep dives.** Ledger (double entry, signs, immutability, derived balances, hot accounts); idempotency (keys, fingerprints, in-progress, provider keys, unknown outcomes and the resolver, never hold a transaction across the call); provider workflow and reconciliation (authorize, capture, settle, refunds, disputes, three-way reconciliation and break handling).

**Minutes 40-45: failures and wrap-up.** Provider timeout, crash after charge, duplicate webhooks, failover. Extensions: marketplaces with split payments, multi-provider routing, currency conversion.

At mid-level, idempotency keys and a payment state machine are a good result. At senior level, interviewers expect the unknown-outcome handling, a correct double-entry design with immutable corrections, reconciliation as a first-class component, and a clear reason for every consistency decision.

## Common mistakes

- **Floating-point money.** Use integer minor units with the currency's exponent.
- **No idempotency on mutating calls.** Every retry becomes a potential double charge.
- **Treating a timeout as a failure.** It is unknown; resolve it with the provider.
- **Holding a database transaction across the provider call.** Locks held for seconds and charges without records.
- **Mutable balances without a journal.** No history, no cross-check, silent corruption.
- **Editing or deleting ledger rows.** Correct with reversing entries.
- **Trusting webhooks blindly.** Verify signatures, deduplicate, confirm important transitions with the provider.
- **No reconciliation.** Every other mechanism has gaps; reconciliation is how they are found.
- **Storing card numbers.** Tokenize with the provider and keep PCI scope small; never log card data.

## Interview perspective

**"How do you prevent double charges?"** Idempotency keys with fingerprints and in-progress states on the platform's API, idempotency keys passed to the provider, unique constraints on provider references and ledger entry IDs, and pending plus a resolver for unknown outcomes.

**"Why double-entry?"** Every movement balanced and traceable; balances derived and verifiable; errors detectable by invariant checks; corrections visible.

**"What happens when the provider times out?"** Pending, not failed; same keys on retry; resolver queries the provider; reconciliation as the backstop.

**"How do refunds work?"** A new idempotent operation and a new balanced entry, never an edit; capped by captured amount; fee policy explicit.

**"How do you know your books are right?"** Each entry balances; balances equal summed lines; daily three-way reconciliation of ledger, provider report and bank statement; breaks block affected payouts.

**Follow-ups interviewers push on:** marketplace split payments (one capture, entries crediting several sellers and the platform); delayed-failure methods like bank debits; multi-currency settlement and conversion entries; payout scheduling and reserves for risky merchants; data residency and regional ledgers ([[d7-data-residency]]); event sourcing the whole payment aggregate; detecting fraud before authorization.

> [!INTERVIEW] What a strong answer sounds like
> "The design goal is an exactly-once business effect, since exactly-once delivery isn't available. Every mutating call carries an idempotency key that we claim with a unique insert, fingerprint, and replay; we pass our own key to the provider too. A timeout is an unknown outcome, so the payment stays pending and a resolver asks the provider, never a blind retry with a new key. Money lives in an append-only double-entry ledger in integer cents with deterministic entry IDs, balances are derived, and every day we reconcile the ledger against the provider's settlement file and the bank statement, because reconciliation is what catches whatever the other mechanisms miss."

## Practice

### Easy: size it honestly

A subscription business charges 3 million customers once a month, $12 each, all on the 1st of the month, spread over 6 hours by a billing job. Each charge creates 3 ledger lines of 250 bytes and a payment row of 1 KB. (1) What charge rate does the billing job need? (2) How much storage per year? (3) What is the main design concern?

> [!HINT] Approach and solution
> (1) 3,000,000 ÷ (6 × 3,600) ≈ 139 charges a second for 6 hours. (2) Per charge 3 × 250 + 1,000 = 1,750 bytes; per month 3,000,000 × 1,750 = 5.25 GB; per year about 63 GB. (3) Not throughput: the billing job must be idempotent (one key per customer per billing period, such as `sub-77-2027-03`), so a crashed and restarted job does not charge anyone twice, and it must respect the provider's rate limits and handle declines with a retry schedule.

### Medium: the double-refund incident

Support reports a customer who received two $40 refunds for one $40 payment. The refund endpoint takes no idempotency key; it calls the provider, then updates `payments.refunded_amount` and inserts a ledger entry with a random ID. Logs show the support agent clicked "Refund" twice within a second. Diagnose and fix.

> [!HINT] Approach and solution
> Two independent refund requests each passed the check (refunded 0 ≤ captured 40), each called the provider without a key, and each posted an entry with a fresh random ID, so nothing recognised the duplicate. Fixes: require an idempotency key for refunds (the UI generates one per refund action); claim it with a unique insert before calling the provider; pass a provider idempotency key derived from the refund ID; reserve the refund amount atomically with `UPDATE payments SET refunded_amount = refunded_amount + 4000 WHERE payment_id = ? AND refunded_amount + 4000 <= captured_amount` before calling the provider (releasing it if the provider declines); use a deterministic ledger entry ID like `refund:<refund_id>`. Recover the extra $40 through a dispute with the customer or absorb it, recording the loss as its own entry.

### Hard: a marketplace with split payouts

A marketplace takes one $100 payment for an order containing items from two sellers ($70 and $30). The platform keeps 10% commission; the provider fee is 2.9% + 30 cents, paid by the platform. One seller's item is returned and refunded a week later. Design the ledger entries for the capture, settlement and partial refund, and say how payouts are protected.

> [!HINT] Approach and solution
> Capture: provider fee = 290 + 30 = 320 cents. Entry: debit `psp_receivable` 9,680 and debit `psp_fee_expense` 320 (total 10,000); credit `seller_A_payable` 6,300, `seller_B_payable` 2,700, `commission_revenue` 1,000 (total 10,000). Settlement: debit `cash` 9,680, credit `psp_receivable` 9,680. Refund of seller B's $30 item: debit `seller_B_payable` 2,700 and `commission_revenue` 300 (if the commission is returned), credit `cash` 3,000 (or a provider payable until the provider settles the refund); the provider fee is typically not returned. Payouts: sellers' balances become available only after a holding period that covers typical return and dispute windows, or the platform keeps a reserve per seller; if a refund exceeds a seller's balance, their payable goes negative and is recovered from future sales. Every entry has a deterministic ID (`capture:pay_x`, `refund:rf_y`) and balances per currency.

## Quick revision {#quick-revision}

- Requirements: accept payments, authorize and capture, refunds and disputes, merchant balances and payouts, webhooks, multi-currency. Non-functional: no duplicates, no losses, immutable audit trail, strong consistency for money, minimal PCI scope, pending rather than guessing.
- Estimates ($10B/yr, $50 average): 200M payments/yr, ~6/s avg, ~130/s peak hour; ~400 GB/yr. Correctness drives the design. 10k TPS does not fit $10B/yr.
- Ledger: double entry, debits = credits per entry and per currency; asset accounts debit-normal, liabilities and revenue credit-normal; integer minor units; append-only; corrections by reversing entries; balances derived (materialized in the same transaction, checked nightly); split hot accounts.
- Idempotency: client key per logical operation; unique insert to claim; fingerprint mismatch → reject; in_progress → 409; done → replay; keys kept ~24 h or more. Pass a key to the provider. Timeout = unknown → pending + resolver. Never hold a transaction across the provider call.
- Downstream: dedupe webhooks by event ID, forward-only transitions, verify signatures; deterministic ledger entry IDs; idempotent consumers and payouts.
- Workflow: authorize (hold, expires ~days), capture (≤ authorized), settle (batch, T+1/T+2 typical), payout. Refunds are new operations and entries, capped by captured amount. Disputes debit merchants with fee; reversed if won.
- Reconciliation: ledger vs provider settlement file vs bank statement; classify breaks (amount mismatch, pending-but-settled, missing in ledger, not settled); auto-fix the safe ones; block payouts on unexplained breaks.
- Events: outbox in the same transaction; relay; signed, retried webhooks with IDs and versions.

## Key takeaways {#key-takeaways}

- A payment system is judged on correctness under failure, not throughput: hundreds of payments a second, each of which must happen exactly once and be explainable forever.
- Money lives in an append-only double-entry ledger in integer minor units; balances are derived, invariants are checkable, and mistakes are fixed by new entries.
- Exactly-once delivery is impossible across networks, but an exactly-once business effect is achievable with idempotency keys at every hop, unique constraints and deterministic IDs.
- A timeout is an unknown outcome: report pending, keep the same keys, and resolve with the provider; never retry blindly or hold a transaction across the call.
- Reconciliation against the provider's reports and the bank is a core component, the safety net that finds what webhooks, resolvers and code bugs missed.
