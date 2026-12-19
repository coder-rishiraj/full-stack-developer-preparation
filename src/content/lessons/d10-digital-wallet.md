---
summary: Design a digital wallet where 200 million users hold balances, top up from cards and banks, send money to each other in seconds and withdraw, without ever creating or losing a cent. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on the ledger versus derived balances, on transfers with idempotency and sagas across shards, and on audit, reconciliation and fraud controls, with runnable simulations.
difficulty: advanced
minutes: 110
objectives:
  - Gather requirements for a digital wallet and estimate transfer rate, ledger write rate, storage and retention from stated assumptions
  - Model money with an append-only double-entry ledger in integer minor units, and explain when a cached balance is safe
  - Design peer-to-peer transfers that are idempotent, never overdraw under concurrency, and stay correct across shards using holds and a saga
  - Design audit trails, daily reconciliation against external providers, and layered fraud controls
  - Walk through failures of each component and present the design in a 45-minute interview
---

## Introduction

A **digital wallet** lets people keep money in an app and move it: top up from a card or bank account, pay a friend or a shop, receive money, and withdraw back to a bank. PayPal balances, Venmo, Cash App, Alipay, Paytm and the stored balances inside ride-hailing and gaming apps are all wallets. To the user a wallet is a number on a screen. To the engineers it is a promise: that number is real money the company owes the user, and it must be right after every crash, retry, network partition and bug.

That makes a wallet unusual among system design problems. In a news feed, a lost like is an annoyance. In a wallet, a transfer applied twice creates money from nothing, a transfer applied halfway destroys it, and two withdrawals racing past one balance check pay out money the user never had. Regulators, auditors and banks will check the totals. The design is therefore driven less by raw scale (payment volumes are modest next to social media traffic) than by **correctness under failure**: every movement of money recorded exactly once, balances that can be proven from history, and totals that match the outside world.

An everyday picture: a bank's passbook. Each line records a deposit or withdrawal with a date and a reference, and the balance column is just the running sum. If the balance column is smudged, you can recompute it from the lines. Nobody erases a line; a mistake is fixed with a new line that reverses it. That picture is the first nested concept, **ledger versus derived balance**. The passbook analogy stops working when two people write in it at the same moment, or when a transfer must update two passbooks kept in different branches, which is the second nested concept, **transfers, idempotency and sagas**. And the bank's statement must match the central bank's records at the end of every day, which is the third, **audit, reconciliation and fraud controls**.

This lesson follows the fixed D10 structure. It builds on [[d10-payments]], which covers charging cards through payment processors; a wallet sits on top of such payments and adds its own stored balances and internal transfers.

## Before you start

- [[d10-payments]] and its sections [[d10-payment-idempotency]], [[d10-payment-ledger]] and [[d10-payment-reconciliation]] introduce payment flows; this lesson goes further into stored balances and internal transfers.
- [[d4-idempotency]] and [[d6-idempotency]] explain idempotency keys for safely retried requests.
- [[d4-saga]], [[d4-compensation]] and [[d4-2pc]] compare ways to make a change across several databases.
- [[d4-distributed-transactions]] and [[d4-linearizability-serializability]] explain the consistency guarantees involved.
- [[d4-outbox-cdc]] explains publishing events reliably from a database transaction.
- [[d5-event-sourcing]] explains storing state as a log of events, which a ledger is.

## Requirements

### Functional requirements

1. **Accounts**: each user has a wallet account per currency; businesses have merchant accounts.
2. **Top up** from a card or bank transfer through external payment providers.
3. **Transfer** money to another user (peer to peer, P2P) or pay a merchant, within seconds.
4. **Withdraw** to a linked bank account.
5. **Balance and history**: show the current balance and every transaction, with status (pending, completed, failed, reversed).
6. **Limits and verification**: daily and per-transaction limits that depend on how well the user's identity has been verified (Know Your Customer, KYC).
7. **Refunds and disputes**: reverse a transfer or a payment through new, linked transactions.
8. **Statements and exports** for users, finance and auditors.

Out of scope unless asked: card issuing, currency exchange, credit and lending, crypto assets.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Correctness | No money created or destroyed; every transaction applied exactly once in effect | It is real money; errors are legal and financial liabilities |
| Consistency | A user can never spend more than their available balance, even with concurrent requests | Overdrafts on a prepaid wallet are losses |
| Durability | No acknowledged transaction ever lost; RPO of zero for the ledger | "Your payment succeeded" must stay true |
| Latency | P2P transfer confirmed within 1-2 s at p99 | Users pay in shops and wait at the counter |
| Availability | 99.95% or better for transfers; balance reads higher | Downtime blocks people's spending money |
| Auditability | Every change traceable to a request, an actor and a time, kept for years | Regulators, auditors and dispute handling |
| Throughput | About 100 million transfers per day with 10x peaks | Holidays, salary days, sales events |

The first three rows outrank the last four. When they conflict, for example during a partition, a wallet chooses to refuse or delay a transfer rather than risk a wrong balance.

## Scale estimates

Assumptions:

- 200 million users; 30 million are active on a given day.
- 100 million money movements per day (transfers, payments, top-ups, withdrawals).
- Peak is 10x the average, for example on a shopping festival or at the start of the month.
- Each movement writes 3 ledger entries on average (two sides plus a fee or a clearing leg), about 200 bytes each with indexes.
- Balance and history reads are 10x the number of movements.
- Ledger records are kept for 7 years. Record-keeping periods depend on the jurisdiction (five to ten years is common), so treat 7 as an assumption.

**Transfers.** 100 × 10⁶ / 86,400 ≈ **1,160 per second** on average, **about 11,600 per second** at peak.

**Ledger writes.** 3 entries each: about 3,500 entries per second on average and **35,000 per second** at peak. Each transfer is one or more database transactions with several rows; at peak that is far above what one database primary should carry with headroom, so the ledger must be sharded.

**Reads.** 10 × 100 × 10⁶ = 1 billion per day ≈ 11,600 per second, 116,000 at peak. Balance reads are served from current-balance rows (and caches for display), not by summing history.

**Storage.** 100 × 10⁶ × 3 × 200 B = **60 GB per day**, 22 TB per year, about **150 TB over 7 years** before replication. Recent months stay in the online database; older partitions move to cheaper, still queryable storage.

**Money at rest.** If the average active balance is $40, 200 million users hold $8 billion. This is not a systems number, but it explains the requirements: the company must keep customer money safeguarded at banks, and its ledger must prove that the total owed to users equals what it holds.

These numbers tell us that the hard part is not throughput (11,600 transfers per second is moderate) but doing each transfer atomically when the two accounts live on different shards, and doing it exactly once despite retries.

## API

```http
POST /v1/transfers
Authorization: Bearer <user token>
Idempotency-Key: 6f1c2a9e-1b77-4c5e-9d1f-28c1e0a7b3d4
{
  "from": "acc_ana_EUR",
  "to": "acc_bo_EUR",
  "amount": { "value": 2550, "currency": "EUR" },
  "note": "dinner"
}

201 Created
{ "transferId": "tr_01J0Q8Z6F4", "status": "completed",
  "amount": { "value": 2550, "currency": "EUR" }, "createdAt": "2024-06-01T19:02:11Z" }
```

```http
GET  /v1/accounts/{id}/balance          → { available, pending, currency }
GET  /v1/accounts/{id}/transactions?cursor=...   → history, newest first
POST /v1/topups                         → amount, payment method; returns pending, completes on provider webhook
POST /v1/withdrawals                    → amount, bank account; holds funds, completes on payout confirmation
POST /v1/transfers/{id}/refund          → creates a linked reverse transfer
POST /v1/providers/{name}/webhooks      → payment and payout status from providers
```

Three choices matter. Amounts are **integers in minor units** (2550 means 25.50 EUR) with an explicit currency, never floating-point numbers. The client generates the **idempotency key** once per user intent (tapping "Send" once) and reuses it on every retry, so a timeout followed by a retry cannot send money twice. And top-ups and withdrawals return **pending** first, because they depend on external systems that confirm later; only internal transfers can complete synchronously.

## Data model

| Table | Key | Main fields | Notes |
|---|---|---|---|
| `accounts` | account_id | owner, currency, type (user, merchant, system), status (active, frozen), KYC level, limits | Sharded by account_id |
| `balances` | account_id | posted balance, held amount, version | Derived, updated in the same transaction as entries |
| `ledger_entries` | (account_id, entry_id) | transaction_id, amount (signed minor units), currency, balance_after, created_at | Append-only, never updated or deleted |
| `transactions` | transaction_id | type (transfer, top-up, withdrawal, fee, reversal), status, idempotency key, initiator, related transaction | One row per business operation |
| `idempotency_keys` | (user_id, key) | request hash, transaction_id, response, expires_at | Same shard as the initiating account |
| `holds` | hold_id | account_id, amount, transaction_id, expires_at, status | Reserved funds for in-flight operations |
| `outbox` | (shard, sequence) | event type, payload | Published to the event log by a relay |
| `audit_log` | (time, event_id) | actor, action, target, before, after, reason, request id | Append-only, tamper-evident |

**System accounts** are as important as user accounts: `external:card-processor` (money in transit from card networks), `transfers:in-flight` (a clearing account for transfers between shards), `wallet:fees` (revenue), `safeguarding:bank-x` (customer money held at a bank). Every movement is between two or more accounts, which is what makes the books balance.

## High-level design

```mermaid title="Wallet: API, ledger shards, transfer coordinator, outbox and back-office services"
flowchart LR
  U[Mobile and web apps] --> GW[API gateway and auth]
  GW --> WS[Wallet service]
  WS --> RISK[Risk and limits]
  WS --> TC[Transfer coordinator]
  TC --> L1[("Ledger shard 1")]
  TC --> L2[("Ledger shard 2")]
  TC --> L3[("Ledger shard N")]
  L1 --> OB[["Outbox to event log"]]
  L2 --> OB
  OB --> NOTIF[Notifications]
  OB --> REC[Reconciliation]
  OB --> DWH[Reporting and audit store]
  WS --> PSP[Payment and payout providers]
  PSP -.webhooks.-> WS
```

What to notice: the **ledger shards** are the only place money changes, and every change there is a local database transaction. The **transfer coordinator** is what turns a transfer between two shards into a safe sequence of local transactions. Everything else (notifications, reconciliation, reporting) reads the ledger's changes from the outbox asynchronously, so a slow report or a broken notification service can never block or corrupt money movement.

One P2P transfer, step by step:

1. Ana taps "Send 25.50 to Bo". The app sends `POST /v1/transfers` with a fresh idempotency key and retries with the same key if the response is lost.
2. The wallet service authenticates Ana, records the idempotency key (or returns the stored result if it was seen), and calls risk and limits: is Ana's account active, is 25.50 within her daily limit, does the transfer look like fraud?
3. The transfer coordinator writes a transfer record (`status = started`). If Ana's and Bo's accounts are on the same shard, one database transaction debits Ana, credits Bo, updates both balances and writes the outbox event. Done.
4. If they are on different shards, the coordinator runs the saga from the second deep dive: debit Ana into the in-flight clearing account on shard 1, credit Bo from the clearing account on shard 2, mark the transfer complete. Each step is idempotent.
5. The API returns `completed`. The outbox relay publishes `transfer.completed`; notifications tell Bo; reporting and reconciliation consume it.

### Why each component exists

| Component | Why it exists |
|---|---|
| Idempotency store | A retried request must return the original result, not move money again |
| Risk and limits | Blocks fraud and enforces regulatory limits before money moves |
| Ledger shards | Append-only record of every movement, with balances updated atomically beside it |
| Transfer coordinator | Makes multi-shard transfers safe with holds, idempotent steps and compensation |
| Outbox and event log | Reliable, ordered notification of every ledger change to other systems |
| Provider integrations | Top-ups and withdrawals depend on banks and card networks that confirm asynchronously |
| Reconciliation | Proves internal records match providers and banks every day |
| Audit store | Who did what, when and why, for years |

## Ledger vs Derived Balance {#d10-wallet-ledger-balance}

The first decision in a wallet is what to store as the truth. One option is a **balance**: a single number per account that each operation updates. The other is a **ledger**: an append-only list of every money movement, from which balances are computed. Wallets store the ledger as the truth and treat balances as **derived data**, kept alongside for speed. This section explains why, how double-entry bookkeeping works, and how to keep a fast balance without losing the ledger's guarantees.

### Why a balance alone is not enough

Imagine `accounts(id, balance)` and a transfer that runs `balance = balance - 2550` on Ana and `balance = balance + 2550` on Bo. It works until something goes wrong. A support agent asks "why did Ana's balance drop by 25.50 on Tuesday?", and the database has no answer; the old value was overwritten. A bug applies a transfer twice, and nobody can tell which balance is wrong. An auditor asks for proof that the total of all balances equals the money held at the bank, and there is nothing to add up but the balances themselves. A balance is a conclusion with the evidence thrown away.

### The ledger

A **ledger** keeps the evidence: each money movement is recorded as **entries**, rows that say "account X changed by amount Y because of transaction T at time t". Entries are **append-only**. They are never updated or deleted; a mistake is corrected by a new transaction that reverses it (a **reversal** or **adjustment**), so history always shows both the mistake and the fix. An account's balance is the sum of its entries. This is an instance of event sourcing ([[d5-event-sourcing]]), and it is how accounting has worked for centuries.

**Double-entry bookkeeping** adds one rule: every transaction has entries that **sum to zero**. Money is never created in one place without leaving another. Ana paying Bo 25.50 is two entries: Ana −2550, Bo +2550. A transfer with a fee is three: Ana −500, Cy +450, fees +50. A top-up from a card is: card-processor clearing account −10000, Ana +10000, meaning the money came from outside and is now owed to Ana. Because every transaction sums to zero, the sum of all entries in the whole ledger is always zero. That one invariant catches a whole class of bugs: any code path that credits without debiting breaks it immediately.

Accountants describe the same thing with **debits** and **credits** and with account types (assets, liabilities, revenue), where the signs depend on the account type. Engineers often use the simpler signed convention shown here; both are equivalent as long as the system uses one consistently. From the company's point of view, user balances are **liabilities**: money it owes users. The cash at the safeguarding bank is an **asset**. The books balance when assets match liabilities plus the company's own equity, which is exactly what reconciliation checks later.

### Money as integers

Use **integer minor units** (cents, pence, yen) or a decimal type with fixed precision, never binary floating point. `0.1 + 0.2` in a double is `0.30000000000000004`; after millions of operations these errors appear as balances that are off by a cent and totals that do not match. Store the currency with every amount and never add amounts of different currencies. Note that minor units differ by currency: euros have 2 decimal places, Japanese yen 0, some currencies 3, so the currency's exponent must come from a table, not be assumed.

### Derived balance, kept in step

Summing a busy account's entries on every read would be slow: a merchant may have millions of entries. So each account also has a **balance row**, updated **in the same database transaction** as the entries that change it. Because both writes commit or neither does, the balance always equals the sum of entries. It is a materialized view with a guarantee, not a separate truth. Each entry can also store `balance_after`, the running balance after that entry, which makes statements and point-in-time balances cheap and makes corruption detectable: any entry whose `balance_after` is not the previous one plus its amount points to a bug.

Many wallets split the balance into parts:

- **Posted** (or ledger) balance: the sum of completed entries.
- **Held** amount: funds reserved by in-flight operations, such as a withdrawal waiting for the bank or a transfer between shards.
- **Available** balance = posted − held: what the user may spend now.

### Hands-on: a double-entry ledger and a race

The program posts transactions as entries that must sum to zero, compares derived and cached balances, and then shows two withdrawals racing against one balance.

```js title="ledger.js"
// A double-entry ledger in integer minor units (cents). Every transaction is a set of
// entries that sum to zero, balances are derived from entries, and a cached balance is
// only an optimisation that can be checked against them. The end shows why
// "read balance, check, then write" loses money under concurrency.
console.log('floats:', 0.1 + 0.2, '| cents:', 10 + 20);

const entries = [];                          // append-only: { tx, account, amount }
const cached = new Map();                    // account -> balance, kept in step
function post(tx, legs) {
  const sum = legs.reduce((s, [, amt]) => s + amt, 0);
  if (sum !== 0) throw new Error(`${tx}: entries sum to ${sum}, not 0`);
  for (const [account, amount] of legs) {
    entries.push({ tx, account, amount });
    cached.set(account, (cached.get(account) ?? 0) + amount);
  }
}
const derived = (account) =>
  entries.filter((e) => e.account === account).reduce((s, e) => s + e.amount, 0);

// Sign convention: a user account's balance is money the wallet holds for that user.
// 'external:cards' stands for the outside world and goes negative as money comes in.
post('t1', [['external:cards', -10000], ['user:ana', 10000]]);         // ana tops up 100.00
post('t2', [['user:ana', -2550], ['user:bo', 2550]]);                 // ana pays bo 25.50
post('t3', [['user:bo', -500], ['user:cy', 450], ['wallet:fees', 50]]); // with a fee
try { post('t4', [['user:ana', -100], ['user:bo', 99]]); } catch (e) { console.log(e.message); }

for (const a of ['user:ana', 'user:bo', 'user:cy', 'wallet:fees', 'external:cards']) {
  console.log(`${a.padEnd(16)} derived ${String(derived(a)).padStart(6)}  cached ${cached.get(a)}`);
}
console.log('sum of all entries:', entries.reduce((s, e) => s + e.amount, 0));

// Concurrency: two withdrawals of 60.00 from a balance of 100.00, interleaved.
function race(conditional) {
  let balance = 10000;
  const reads = [balance, balance];          // both requests read before either writes
  const results = [];
  for (const i of [0, 1]) {
    if (conditional) {
      // UPDATE ... SET balance = balance - 6000 WHERE id = ? AND balance >= 6000
      if (balance >= 6000) { balance -= 6000; results.push('ok'); } else results.push('rejected');
    } else if (reads[i] >= 6000) { balance = reads[i] - 6000; results.push('ok'); }
  }
  return `${results.join(', ')}; final balance ${balance}`;
}
console.log('check-then-write :', race(false), '(120.00 paid out of 100.00)');
console.log('conditional write:', race(true));
```

```output
floats: 0.30000000000000004 | cents: 30
t4: entries sum to -1, not 0
user:ana         derived   7450  cached 7450
user:bo          derived   2050  cached 2050
user:cy          derived    450  cached 450
wallet:fees      derived     50  cached 50
external:cards   derived -10000  cached -10000
sum of all entries: 0
check-then-write : ok, ok; final balance 4000 (120.00 paid out of 100.00)
conditional write: ok, rejected; final balance 4000
```

The first line is the reason for integer cents. Transaction `t4` is rejected because its entries sum to −1: one cent would vanish. For every account, the cached balance equals the balance derived from entries, and the sum over all entries, including the external account, is exactly zero. The last two lines show the classic bug. Both withdrawal requests read 100.00, both see enough money, and both write `100.00 − 60.00`, so 120.00 leaves an account that held 100.00 and the final balance even looks plausible. The conditional version does the check and the change in one atomic step, so the second request is rejected.

### Preventing overdrafts under concurrency

The race above is the **lost update** problem, and a wallet must prevent it on every debit. Three standard ways, all inside the shard that owns the account:

1. **Conditional update**: `UPDATE balances SET posted = posted - 6000 WHERE account_id = ? AND posted - held >= 6000`. If no row was updated, the funds were insufficient. Simple and fast; the database's row lock serialises concurrent debits on one account.
2. **Pessimistic lock**: `SELECT ... FOR UPDATE` on the balance row, check, then write, in one transaction. Same effect, clearer when several checks are needed; lock accounts in a fixed order (for example by id) when a transaction touches two, to avoid deadlocks.
3. **Optimistic concurrency**: read the balance with its `version`, then `UPDATE ... WHERE version = ?`; retry on conflict. Good when conflicts are rare.

Two weaker choices fail here. Checking the balance in the application and then writing, without a lock or condition, is exactly the race in the simulation. Relying on the database's default isolation level does not help either: in PostgreSQL, for example, the default is Read Committed, which does not prevent this lost update unless the update itself carries the condition or a lock is taken.

**Hot accounts** need special handling. A big merchant receiving thousands of payments per second, or the fee account touched by every transfer, becomes a single row that every transaction locks. Options: split the account into several sub-accounts (credits spread across, say, 16 rows, summed when read), or post entries for hot credit-only accounts without updating a balance row synchronously and aggregate them in small batches. Debits must still be checked against a real balance; credits can be relaxed because they cannot overdraw.

### Ledger designs compared

| Design | Correctness | Read latency | Auditability | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Mutable balance only | Fragile; no evidence | Fastest | None | Lowest | Bugs are undetectable | Never for real money |
| Ledger only, balance summed on read | Strong | Slow for busy accounts | Full | Low | Reads degrade as history grows | Small volumes, back-office tools |
| Ledger plus balance row in the same transaction | Strong | Fast | Full | Medium | Balance provably equals entries | The standard choice |
| Ledger plus asynchronously computed balance | Credits fine; debits risky | Fast but stale | Full | Medium | Overdraft risk if used for debits | Hot credit-only accounts |

## Transfers, Idempotency & Saga {#d10-wallet-transfer-saga}

A transfer moves money from one account to another exactly once, never leaving it half done. Within one database, a transaction gives that for free. A wallet with 200 million accounts has many shards, and most transfers connect two random users, so most transfers cross shards. This section covers **idempotency** (so retries do not repeat transfers), the options for **cross-shard atomicity** (one shard, two-phase commit, or a **saga** with holds and compensation), and how the pieces recover from crashes.

### Idempotency first

Networks fail in the worst way for payments: the request reaches the server, the transfer happens, and the response is lost. The client cannot tell success from failure, so it retries. Without protection, Bo receives 25.50 twice.

The client creates an **idempotency key** for the user's intent (one per tap of "Send", generated before the first attempt and stored on the device until a final answer arrives) and sends it with every retry. The server:

1. Inserts (user, key, request hash) into the idempotency table with a unique constraint, in the same database transaction that creates the transfer record. A concurrent duplicate fails the insert and waits for or reads the first one's result.
2. Stores the response once the transfer reaches a final state.
3. On a repeated key with the same request hash, returns the stored response. With a different request hash, returns an error, because the client reused a key for a different transfer.

Keys expire after a window (often 24 hours to a few days). Inside the system, every step of a transfer carries its own deterministic key (`transferId:debit`, `transferId:credit`), so internal retries are idempotent too. [[d10-payment-idempotency]] covers the same pattern for card payments.

### Option 1: keep both accounts on one shard

If both accounts are on the same shard, the transfer is one local ACID transaction: insert both entries, update both balances (with the overdraft condition on the debit), write the outbox event, commit. This is the fastest and simplest case. Some designs try to make it common by placing related accounts together (a merchant's sub-accounts, a family's wallets), but for P2P between arbitrary users, most transfers will still cross shards.

### Option 2: two-phase commit

**Two-phase commit** (2PC, [[d4-2pc]]) asks both shards to prepare (lock and validate) and then tells both to commit. It gives atomicity across shards, but the coordinator is a blocking point: if it fails after "prepare", both shards hold locks on the accounts until it recovers, and hot accounts can stall. Latency includes two round trips to each shard plus durable logging at each phase. Some distributed SQL databases implement this internally with consensus-replicated coordinators that make it much more robust, and "use a distributed SQL database that supports multi-shard transactions" is a reasonable answer if the interviewer accepts it. Building raw 2PC yourself is rarely the best option.

### Option 3: a saga with holds

A **saga** ([[d4-saga]]) breaks the transfer into a sequence of local transactions, each committed on its own shard, with a **compensating** transaction for each step that can undo it if a later step fails for good. For a wallet transfer from Ana (shard A) to Bo (shard B):

1. **Debit or hold on shard A.** In one local transaction: check Ana's available balance and either place a hold for 25.50 or move 25.50 from Ana to the `transfers:in-flight` clearing account. Using the clearing account keeps every local transaction balanced (it sums to zero within shard A), so each shard's books stay correct on their own.
2. **Credit on shard B.** In one local transaction: move 25.50 from shard B's in-flight clearing account to Bo.
3. **Complete.** Capture the hold (or close the in-flight item) and mark the transfer completed.

If step 2 fails permanently (Bo's account is frozen or closed), the **compensation** releases the hold or moves the money back from the clearing account to Ana. Compensation is itself a new ledger transaction, not a deletion, so the history shows the attempt and its reversal.

The **clearing account** is what keeps the books honest mid-saga. Between steps 1 and 2, the money is not "nowhere": it sits in `transfers:in-flight`, and the sum of in-flight balances across shards equals the total of transfers currently in progress. A reconciliation job checks that in-flight balances return to zero for every completed transfer, and alerts on transfers stuck there.

The order matters too: **debit first, credit second**. If the coordinator crashes after a debit, the user is temporarily missing money that recovery will either deliver or refund. If it credited first and crashed, the recipient could spend money that has not been taken from anyone, and if the debit then failed for insufficient funds, the wallet would lose it.

### The coordinator and recovery

The **transfer coordinator** runs the saga and records its progress durably: a `transfers` row with the current step, written before and after each step. If it crashes, a recovery process finds transfers that have not reached a final state within a timeout and re-runs them from the recorded step. This is safe because every step is idempotent: shard B remembers it applied `tr_01J0:credit` and will not apply it twice. Workflow engines ([[d4-workflow-engines]]) provide exactly this durable step execution and are often used for it.

```mermaid title="Cross-shard transfer saga with idempotent steps and a compensation path"
sequenceDiagram
  participant C as Transfer coordinator
  participant A as "Shard A (Ana)"
  participant B as "Shard B (Bo)"
  C->>A: "hold 25.50 (key tr1:hold)"
  A-->>C: "held, or insufficient funds"
  C->>B: "credit Bo 25.50 (key tr1:credit)"
  alt credit succeeds
    B-->>C: "credited"
    C->>A: "capture hold (key tr1:capture)"
  else credit fails permanently
    B-->>C: "account frozen"
    C->>A: "release hold (key tr1:release)"
  end
```

What to notice: each arrow is one local transaction on one shard with its own idempotency key, so any arrow can be retried after a crash, and there is always a forward path (capture) and a backward path (release).

### Hands-on: a transfer saga with a crash and a compensation

The program runs three transfers between two shards: one where the coordinator crashes after the credit and recovers, one to a frozen account that must be compensated, and one with insufficient funds.

```js title="transfer-saga.js"
// A transfer between accounts on two different shards, run as a saga:
// 1) hold the amount on the source shard, 2) credit the destination shard,
// 3) capture the hold. Each step is idempotent (keyed by transfer id), so the
// coordinator can crash and re-run from its log. If the credit fails for good, the
// compensation releases the hold instead of leaving money in limbo.
function makeShard(name, balances) {
  const s = { name, balances: { ...balances }, holds: {}, applied: new Set() };
  s.once = (key, fn) => {                    // idempotency: one effect per step key
    if (s.applied.has(key)) return 'already done';
    const r = fn();
    s.applied.add(key);
    return r;
  };
  return s;
}
const A = makeShard('shard-A', { ana: 10000 });
const B = makeShard('shard-B', { bo: 500, frozen: 0 });
const available = (s, acct) =>
  s.balances[acct] - Object.values(s.holds).filter((h) => h.acct === acct)
    .reduce((x, h) => x + h.amount, 0);

const steps = {
  hold: (t) => A.once(t.id + ':hold', () => {
    if (available(A, t.from) < t.amount) throw new Error('insufficient funds');
    A.holds[t.id] = { acct: t.from, amount: t.amount };
    return 'held';
  }),
  credit: (t) => B.once(t.id + ':credit', () => {
    if (t.to === 'frozen') throw new Error('destination account frozen');
    B.balances[t.to] += t.amount;
    return 'credited';
  }),
  capture: (t) => A.once(t.id + ':capture', () => {
    A.balances[t.from] -= A.holds[t.id].amount;
    delete A.holds[t.id];
    return 'captured';
  }),
  release: (t) => A.once(t.id + ':release', () => { delete A.holds[t.id]; return 'released'; }),
};

function run(t, { crashAfter } = {}) {
  t.log ??= [];
  for (const name of ['hold', 'credit', 'capture']) {
    if (t.log.includes(name)) continue;               // coordinator log: step finished
    try {
      console.log(`  ${t.id} ${name}: ${steps[name](t)}`);
      t.log.push(name);
    } catch (e) {
      console.log(`  ${t.id} ${name} failed: ${e.message}`);
      if (t.log.includes('hold')) console.log(`  ${t.id} compensate: ${steps.release(t)}`);
      return 'FAILED';
    }
    if (crashAfter === name) { console.log(`  ${t.id} coordinator crashed after ${name}`); return 'CRASHED'; }
  }
  return 'DONE';
}
const show = () => console.log(`  balances: ana ${A.balances.ana} (available ${available(A, 'ana')}),`,
  `bo ${B.balances.bo}`);

const t1 = { id: 'tr1', from: 'ana', to: 'bo', amount: 2500 };
console.log('tr1:', run(t1, { crashAfter: 'credit' }));
show();
// Recovery re-runs tr1. To show idempotency, it also forgets that credit finished,
// as if the crash had happened before the coordinator logged it.
t1.log = ['hold'];
console.log('tr1 recovery:', run(t1));
show();
console.log('tr2:', run({ id: 'tr2', from: 'ana', to: 'frozen', amount: 1000 }));
show();
console.log('tr3:', run({ id: 'tr3', from: 'ana', to: 'bo', amount: 9000 }));
show();
```

```output
  tr1 hold: held
  tr1 credit: credited
  tr1 coordinator crashed after credit
tr1: CRASHED
  balances: ana 10000 (available 7500), bo 3000
  tr1 credit: already done
  tr1 capture: captured
tr1 recovery: DONE
  balances: ana 7500 (available 7500), bo 3000
  tr2 hold: held
  tr2 credit failed: destination account frozen
  tr2 compensate: released
tr2: FAILED
  balances: ana 7500 (available 7500), bo 3000
  tr3 hold failed: insufficient funds
tr3: FAILED
  balances: ana 7500 (available 7500), bo 3000
```

Follow the balances. After the crash, Bo already has the money, and Ana's posted balance is still 100.00 but only 75.00 is available because of the hold: she cannot spend the money that is in transit. Recovery is deliberately pessimistic, forgetting that the credit finished, and the shard's idempotency record answers "already done" instead of paying Bo twice; the capture then finishes the transfer. The transfer to a frozen account is held, fails at the credit, and the hold is released, so Ana's available balance is back to 75.00. The third transfer is refused before anything moves. The simulation keeps balances and holds in plain maps; a real implementation would post each step as balanced ledger entries (including the in-flight clearing account) inside a database transaction on that shard.

### Isolation: what users can see mid-saga

A saga gives up isolation: between steps, other requests can see the intermediate state. That is acceptable here if it is designed: Ana sees "25.50 pending" (held, not yet captured), Bo may see the credit a moment before Ana's transfer shows as completed, and nobody can spend held money. The dangerous intermediate states, money credited but not yet debited, are prevented by the step order. This is the semantic lock or "reservation" countermeasure for sagas: the hold marks money as in use, so concurrent sagas cannot double-spend it.

### Top-ups and withdrawals

External money movements follow the same pattern with the payment provider as one participant:

- **Top-up:** create a pending transaction, charge the card through the provider with an idempotency key, and credit the wallet only when the provider confirms (synchronously or by webhook). Card payments can be reversed later through chargebacks, so many wallets limit how quickly newly topped-up money can be withdrawn.
- **Withdrawal:** hold the amount, ask the payout provider to pay the bank account (with an idempotency key the provider honours), and capture the hold when the payout is confirmed, or release it if the payout fails. Bank payouts can take hours or days, and some fail after initially being accepted, so the withdrawal state machine must handle late failures by reversing with a new transaction.

### Transfer strategies compared

| Strategy | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single-shard ACID transaction | Lowest | Atomic and isolated | Low | Low | Clean rollback | Both accounts co-located |
| Distributed SQL multi-shard transaction | Moderate | Atomic and isolated | Higher per transaction | Low for the application | Database handles it, with internal 2PC over consensus | You can adopt such a database |
| Hand-built 2PC | Moderate | Atomic | Moderate | High | Locks held if coordinator fails | Rarely; legacy constraints |
| Saga with holds and clearing account | Low to moderate | Atomic in effect, not isolated | Low | Medium | Compensation, visible pending state | Sharded ledger at scale |

## Audit, Reconciliation & Fraud Controls {#d10-wallet-audit-reconcile}

A correct ledger is necessary but not sufficient. Someone must be able to prove, years later, who changed what and why (**audit**). The wallet's records must agree with every external party that holds or moves its money (**reconciliation**). And the system must stop criminals from using it to steal or launder money (**fraud controls**). This section covers all three as part of the design, not as paperwork after it.

### Audit trails

The ledger already records *what* happened to money. An **audit log** records *who* did *what* to the system and *why*: a support agent unfroze an account, an engineer ran a manual adjustment, a user changed their linked bank account, a risk rule was edited. Each record has the actor (user, employee or service), the action, the target, before and after values, a reason or ticket reference, the request id and the time.

Properties that make an audit trail trustworthy:

- **Append-only and separated.** Written to a store that the application can append to but not modify, with access controlled separately from the main database, so a compromised service or a malicious insider cannot quietly rewrite history.
- **Tamper-evident.** Each record can include a hash of the previous record (a hash chain), and periodic checkpoints of the latest hash are stored elsewhere. Changing any old record breaks every hash after it.
- **Complete for money.** No balance changes outside the ledger. Manual corrections are ledger transactions of type `adjustment`, created through an admin tool that requires a reason and **four-eyes approval** (one person requests, another approves).
- **Retained** for the legally required period and searchable for investigations and disputes.

### Reconciliation

The wallet's ledger says what it believes happened. Banks, card processors and payout providers each have their own records. **Reconciliation** compares them and explains every difference. It runs at several levels:

1. **Internal consistency**: all entries sum to zero; every balance row equals the sum of its entries (or the latest `balance_after`); every saga's clearing balance returns to zero; no transfer is stuck in a non-final state past its timeout.
2. **Against providers**: each day, the card processor sends a **settlement file** listing every transaction it settled, with amounts and fees. Match it line by line against the wallet's top-up records by reference id.
3. **Against the bank**: the safeguarding bank account's statement must equal the total of user balances (the wallet's liabilities), adjusted for money known to be in transit. A gap here is the most serious finding there is.

Each unmatched item is a **break**, classified and worked until resolved:

| Break | Likely causes | Resolution |
|---|---|---|
| In ledger, not in settlement | Timing (settles tomorrow), provider failure, our bug | Wait one cycle, then chase the provider |
| In settlement, not in ledger | Lost webhook, crash after the provider charged | Credit the user (or refund) with a linked transaction |
| Amount mismatch | Partial capture, currency conversion, bug | Investigate; correct with an adjustment entry |
| Duplicate on one side | Retry without idempotency | Reverse the duplicate |

### Hands-on: settlement matching and a velocity rule

```js title="reconcile.js"
// Daily reconciliation: match the wallet's own record of card top-ups against the payment
// processor's settlement file, by reference id, and classify every difference.
// Then a velocity rule from fraud controls: too many new payees in a short time.
const ledger = [                               // what our ledger says happened (cents)
  { ref: 'tp-101', user: 'ana', amount: 10000 },
  { ref: 'tp-102', user: 'bo', amount: 2500 },
  { ref: 'tp-103', user: 'cy', amount: 5000 },
  { ref: 'tp-104', user: 'dee', amount: 1200 },
];
const settlement = [                           // what the processor says it paid us
  { ref: 'tp-101', amount: 10000, fee: 30 },
  { ref: 'tp-102', amount: 2500, fee: 10 },
  { ref: 'tp-103', amount: 4500, fee: 15 },    // partial capture or a bug: mismatch
  { ref: 'tp-105', amount: 800, fee: 5 },      // money arrived but we never credited it
];
const byRef = (rows) => new Map(rows.map((r) => [r.ref, r]));
const L = byRef(ledger), S = byRef(settlement);
const breaks = [];
for (const [ref, l] of L) {
  const s = S.get(ref);
  if (!s) breaks.push(`${ref}: in ledger, missing from settlement (${l.amount}) -> chase processor, maybe next file`);
  else if (s.amount !== l.amount) breaks.push(`${ref}: amount ${l.amount} vs ${s.amount} -> investigate, adjust with a new entry`);
}
for (const [ref, s] of S) if (!L.has(ref)) breaks.push(`${ref}: settled ${s.amount}, not in ledger -> credit user or refund`);
const matched = [...L.keys()].filter((r) => S.get(r)?.amount === L.get(r).amount);
console.log(`matched ${matched.length}: ${matched.join(', ')}`);
breaks.forEach((b) => console.log('BREAK ' + b));
const fees = settlement.reduce((s, r) => s + r.fee, 0);
console.log(`processor fees ${fees} -> post to wallet:processing-fees`);

// Velocity rule: more than 3 new payees within 10 minutes holds further transfers.
const events = [[0, 'p1'], [60, 'p2'], [200, 'p3'], [320, 'p4'], [900, 'p5']];
const recent = [];
for (const [t, payee] of events) {
  while (recent.length && t - recent[0] > 600) recent.shift();
  recent.push(t);
  const verdict = recent.length > 3 ? 'HOLD for review (step-up check)' : 'allow';
  console.log(`t=${String(t).padStart(3)}s transfer to new payee ${payee}: ${verdict}`);
}
```

```output
matched 2: tp-101, tp-102
BREAK tp-103: amount 5000 vs 4500 -> investigate, adjust with a new entry
BREAK tp-104: in ledger, missing from settlement (1200) -> chase processor, maybe next file
BREAK tp-105: settled 800, not in ledger -> credit user or refund
processor fees 60 -> post to wallet:processing-fees
t=  0s transfer to new payee p1: allow
t= 60s transfer to new payee p2: allow
t=200s transfer to new payee p3: allow
t=320s transfer to new payee p4: HOLD for review (step-up check)
t=900s transfer to new payee p5: allow
```

Two top-ups match exactly. `tp-103` shows an amount break, `tp-104` exists only in the ledger (possibly settling in tomorrow's file, so it is chased only if it is still missing then), and `tp-105` exists only at the processor: the user paid and the wallet never credited them, probably a lost webhook, which reconciliation catches even though no other part of the system noticed. Processor fees are not part of any user's money and are posted to their own expense account. The second half is a simple fraud rule: the fourth new payee within ten minutes triggers a hold and a step-up check, and the rule relaxes once the window passes.

### Fraud controls

Wallets attract fraud because money moves instantly and is hard to recover. Common attacks: **account takeover** (stolen passwords or SIM swaps, then draining the balance to mule accounts), **stolen cards** used to top up and cash out, **scams** that trick users into sending money, and **money laundering** through chains of accounts. Controls are layered, from cheap and certain to expensive and probabilistic:

1. **Identity and limits.** KYC levels decide limits: an unverified account might hold and send only small amounts; full verification raises them. Limits are enforced on every transfer in the same atomic check as the balance.
2. **Authentication and step-up.** Strong login, device binding, and **step-up authentication** (a second factor or biometric) for risky actions: a new device, a new payee, a large amount, a changed bank account.
3. **Rules.** Velocity limits (number or total of transfers per hour, new payees per day), cooling-off periods after changing credentials, holds on withdrawals of freshly topped-up card money, blocks on known bad devices and accounts.
4. **Risk scoring.** A model scores each transfer from features such as amount relative to the user's history, payee age and reputation, device and location changes, and the recipient's incoming pattern (many senders, quick cash-out is a mule signal). Scores map to allow, challenge, hold for review or block.
5. **Review and response.** Held transfers go to analysts; confirmed fraud leads to freezing accounts, reversing where still possible, and reporting suspicious activity as anti-money-laundering (AML) laws require.

Risk checks sit on the synchronous transfer path, so they need a strict latency budget (tens of milliseconds) and a defined failure mode. If the risk service is down, small transfers between established contacts might proceed under conservative static limits, while large or unusual ones wait. That choice, **fail open or fail closed** per risk level, should be made explicitly in the design rather than discovered during an outage.

### Control choices compared

| Control | Latency added | Fraud stopped | Cost | False positives | Choose this when... |
|---|---|---|---|---|---|
| Static limits by KYC level | None | Caps losses | Low | Some friction for new users | Always |
| Velocity rules | Small | Fast drains, bots | Low | Bursty legitimate users | Always |
| Step-up authentication | Seconds for the user | Account takeover | Low | Mild friction | New payees, devices, large amounts |
| Risk model scoring | Tens of ms | Novel patterns | Medium | Tunable | At scale with labelled fraud data |
| Manual review holds | Minutes to hours | Complex scams, laundering | High | Delays honest users | High-value or high-score cases |

## Scaling and bottlenecks

- **Ledger shards.** Shard by account id. At 35,000 entry writes per second at peak, a few shards suffice today; plan for 10x with more shards. Each shard is replicated synchronously within a region so that a committed transaction survives a node loss (RPO zero).
- **Cross-shard transfers.** Most P2P transfers cross shards, so the saga path is the common path, not an exception. Keep its steps small and the coordinator stateless apart from its durable step log.
- **Hot accounts.** Big merchants and system accounts (fees, clearing) receive a large share of entries. Split them into sub-accounts or aggregate credits in small batches.
- **History reads.** Transaction history is a per-account range query on `(account_id, created_at)`; serve recent pages from the primary or replicas and older statements from an archive store.
- **Idempotency table growth.** Keys expire; partition by day and drop old partitions.
- **Event consumers.** Notifications, analytics and reconciliation read from the outbox-fed log ([[d4-outbox-cdc]]) and never query shards directly during peaks.
- **Multi-region.** Running the ledger active-active across regions risks two regions approving debits against the same balance during a partition. Common designs give each account a single home region that owns its writes (with synchronous replicas there and asynchronous copies elsewhere), and fail over a region's accounts deliberately.

## Failure walkthroughs

### The client loses the response to a transfer

1. Ana's phone sends the transfer; the server completes it; the response is lost in a tunnel.
2. The app retries with the same idempotency key. The server finds the key, sees a completed transfer and returns the stored response.
3. Ana sees "Sent" once; Bo received the money once.

### The coordinator crashes mid-saga

1. Shard A has held Ana's 25.50; the coordinator dies before telling shard B to credit.
2. Ana's available balance shows the hold as pending. Bo has nothing yet.
3. Recovery finds the transfer in `holding_done` after its timeout and resumes at the credit step. Shard B applies `tr1:credit` once; capture follows.
4. If recovery itself fails repeatedly, the transfer stays pending and alerts fire; holds have expiry times that trigger compensation by policy, so money is never held forever.

### A ledger shard's primary fails

1. A synchronous replica is promoted. Committed transactions are on it, so nothing acknowledged is lost.
2. Transfers touching accounts on that shard fail or wait for a few seconds; transfers between other shards are unaffected.
3. In-flight saga steps against the shard are retried by coordinators with the same step keys, so a step that committed just before the failover is not repeated.

### Provider webhooks stop arriving

1. Top-ups stay pending because confirmations do not arrive.
2. A poller asks the provider for the status of pending top-ups older than a few minutes, using the provider's API.
3. The daily settlement reconciliation catches anything still missed and credits users with linked transactions.

### A bad deploy double-posts fee entries

1. Internal reconciliation detects that the fee account's derived balance grew faster than the number of transfers would explain, or that some transactions have two fee entries.
2. The deploy is rolled back. Engineers identify affected transactions from the ledger (all evidence is there) and post reversal transactions through the approved adjustment flow.
3. The audit log records who approved the corrections. No row is edited.

## Trade-offs and alternatives

| Decision | Options | Guidance |
|---|---|---|
| Source of truth | Mutable balances, ledger | Ledger, with balances updated in the same transaction |
| Amount type | Float, decimal, integer minor units | Integer minor units (or fixed-precision decimal) plus currency |
| Overdraft prevention | App check, conditional update, row lock, optimistic version | Conditional update or row lock inside the owning shard |
| Cross-shard transfer | 2PC, distributed SQL, saga | Saga with holds and clearing accounts, or a distributed SQL database |
| Consistency vs availability | Accept transfers during partitions, refuse them | Refuse or queue debits; reads may be stale |
| Risk service outage | Fail open, fail closed | By risk tier: small known transfers continue under static limits |
| Event sourcing everything | Full event-sourced services, ledger plus state tables | Ledger is already the event log; avoid extra complexity elsewhere |

## In real systems

Payment companies have written publicly about building their money movement on double-entry ledgers with immutable entries, idempotency keys on every API that moves money, and extensive daily reconciliation against banks and networks; idempotency keys on payment APIs are a widely documented industry practice. Open-source and commercial ledger databases exist specifically to enforce double-entry invariants at high throughput. Wallet operators work under e-money or payment-institution licences in many jurisdictions, which typically require customer funds to be safeguarded separately from the company's own money, identity verification, transaction monitoring and long record retention; the details vary by country and change over time.

## Common mistakes

1. **Floating-point money.** Rounding errors become missing cents and failed reconciliations.
2. **Updating a balance without ledger entries.** No evidence, no audit, no way to find bugs.
3. **Editing or deleting ledger rows to fix mistakes.** Post reversals and adjustments instead.
4. **Check-then-write debits.** Concurrent requests overdraw; make the check part of the atomic write.
5. **Idempotency keys generated per HTTP attempt.** A retry gets a new key and moves money again.
6. **Credit before debit in a saga.** A crash leaves money that came from nowhere.
7. **No clearing account for in-flight transfers.** Mid-saga money disappears from the books and per-shard totals stop balancing.
8. **Treating reconciliation as optional.** Lost webhooks and provider errors are only found by comparing records.
9. **Fail-open risk checks for everything.** An outage of the risk service becomes an open door.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | P2P only or merchants too, top-up and withdrawal sources, currencies, regulatory scope, scale, latency expectations |
| 5-10 min | Requirements and estimates | 100 million movements/day: 1,160/s, 11,600/s peak; 35k entries/s peak; 60 GB/day, about 150 TB over 7 years; correctness outranks throughput |
| 10-15 min | API and data model | Transfers with idempotency keys and integer amounts; accounts, balances, ledger entries, transactions, holds, outbox, audit |
| 15-22 min | High-level design | Gateway → wallet service → risk → transfer coordinator → ledger shards; outbox to notifications, reconciliation, reporting; providers with webhooks |
| 22-35 min | Deep dives | Double-entry ledger, derived balances in the same transaction, overdraft prevention; idempotency, saga with holds and clearing accounts, recovery; audit, reconciliation breaks, fraud layers |
| 35-42 min | Failures and scale | Lost responses, coordinator crash, shard failover, missing webhooks, bad deploys; hot accounts, multi-region home accounts |
| 42-45 min | Wrap up | Metrics: stuck transfers, clearing balances, reconciliation breaks, fraud loss rate, p99 transfer latency |

### Questions and follow-ups

- **"Why not just store a balance?"** No evidence, no audit, undetectable bugs; ledger plus derived balance.
- **"How do you stop a double spend?"** Conditional update or row lock in the owning shard; idempotency for retries.
- **"Both users are on different shards. How is the transfer atomic?"** Saga: hold on source, credit on destination, capture; compensation releases; idempotent steps; clearing account; or a distributed SQL transaction.
- **"Why debit before credit?"** A crash then leaves a refundable pending debit, never unbacked money.
- **"How do you know the system is right?"** Invariants (entries sum to zero, balances equal entries, clearing returns to zero) and daily reconciliation against providers and the bank.
- **"What if the risk service is slow?"** Latency budget, fallback static limits by tier, fail closed for large or new-payee transfers.
- **"Would you use event sourcing?"** The ledger is an event log already; full event sourcing of every service is usually unnecessary.

**Strong signals:** integer minor units, double-entry with a zero-sum invariant, atomic balance plus entries, explicit step ordering and compensation, reconciliation as a design component. **Mistakes that cost candidates:** a single `balance` column, ignoring concurrency, claiming 2PC solves everything without discussing blocking, and no plan for external confirmation and reconciliation.

## Tests

```quiz
Q: Why does the wallet update the balance row in the same database transaction as the ledger entries?
- [ ] To make history queries faster
- [x] So the balance always equals the sum of the entries; either both commit or neither does
- [ ] Because ledger entries cannot be read without the balance row
- [ ] To avoid needing idempotency keys
> The balance is derived data, and keeping it in the same transaction makes the derivation exact at every commit. Updating it separately would allow crashes between the two writes, leaving balances that disagree with history. History queries use the entries themselves, entries are readable on their own, and idempotency protects against retries, which is a different problem.
```

```quiz
Q: In a cross-shard saga, the coordinator crashes after debiting Ana and before crediting Bo. What is the correct state and recovery?
- [ ] Money is lost; an engineer must fix balances manually
- [x] The amount sits in the in-flight clearing account (or as a hold); recovery re-runs the credit with the same step key, or compensates if the credit can never succeed
- [ ] Bo already has the money because credits are applied first
- [ ] The transfer is rolled back automatically by the database
> The saga records its progress, and the debit moved money into a clearing account or a hold, so the books still balance. Recovery resumes at the credit step; the step key makes a repeated credit harmless; if the destination cannot accept the money, a compensating transaction returns it. No database rollback spans two shards, credits are applied after debits for exactly this reason, and manual fixes are unnecessary.
```

```quiz
Q: Estimate ledger storage. A wallet records 40 million money movements per day, each with 4 ledger entries of about 250 bytes including indexes. How much ledger data accumulates in 5 years?
- [ ] About 7 TB
- [x] About 73 TB
- [ ] About 18 TB
- [ ] About 730 TB
> 40 million × 4 × 250 B = 40 GB per day. 40 GB × 365 = 14.6 TB per year; × 5 ≈ 73 TB before replication. 18 TB counts only one entry per movement; 7 TB is about half a year; 730 TB is off by a factor of 10.
```

```quiz
Q: Reconciliation finds a card top-up in the processor's settlement file that has no matching transaction in the wallet's ledger. What most likely happened, and what should be done?
- [ ] The processor made a mistake; ignore it
- [ ] Delete the settlement line so the totals match
- [x] The user was charged but never credited, for example because a webhook was lost; credit the user with a new, linked transaction (or refund them)
- [ ] Post the amount to the fee account
> The processor reports money it actually collected, so a missing ledger record usually means our system missed the confirmation. The fix is a new transaction that credits the user, traceable to the reconciliation finding. Ignoring it keeps the user's money, deleting external records is impossible and dishonest, and it is not fee revenue.
```

```quiz
Q: Two requests try to withdraw 60.00 each from an account holding 100.00 at the same moment. Which implementation is safe?
- [ ] Read the balance in the application, check it is at least 60.00, then write balance minus 60.00
- [ ] Run both requests at the database's default Read Committed isolation level with plain reads and writes
- [x] `UPDATE balances SET posted = posted - 6000 WHERE account_id = ? AND posted - held >= 6000` and treat zero updated rows as insufficient funds
- [ ] Cache the balance in memory and decrement it there
> The conditional update makes the check and the change one atomic step under the row lock, so the second request sees 40.00 and fails. Application-side check-then-write is the lost-update race; Read Committed with separate read and write does not prevent it; an in-memory cache has the same race across servers and loses data on restart.
```

## Practice

### Easy: write the entries

Write balanced ledger entries (signed minor units) for: (a) Ana tops up 50.00 by card; (b) Ana pays a merchant 20.00, and the wallet charges the merchant a 1% fee; (c) the merchant refunds Ana 20.00 in full, and the wallet returns its fee; (d) Ana withdraws 30.00 to her bank, completed by the payout provider.

> [!HINT] Hint
> Each transaction must sum to zero. Money from or to outside the wallet goes through an external or clearing account.

**Solution.** (a) `external:card-processor −5000`, `user:ana +5000`. (b) `user:ana −2000`, `merchant:m +1980`, `wallet:fees +20`. (c) A new reversal transaction linked to (b): `merchant:m −1980`, `wallet:fees −20`, `user:ana +2000`. (d) On request: hold 3000 on Ana (no entries yet, or `user:ana −3000`, `payouts:in-flight +3000`); on confirmation: `payouts:in-flight −3000`, `external:bank-payouts +3000`. Each set sums to zero, and Ana's history shows the payment and its refund as separate lines.

### Medium: size the ledger shards

Peak load is 15,000 transfers per second, 85% of which cross shards. Single-shard transfers are one local transaction; cross-shard transfers are three (hold, credit, capture). Each shard primary should run at most 4,000 transactions per second to leave headroom. How many shards do you need, and what changes if you could co-locate 50% of transfers?

> [!HINT] Hint
> Count local transactions per second across the fleet, then divide by the per-shard budget.

**Solution.** Cross-shard: 15,000 × 0.85 × 3 = 38,250 transactions per second. Single-shard: 15,000 × 0.15 × 1 = 2,250. Total 40,500; 40,500 / 4,000 ≈ 10.1, so **11 shards**, or 12 to allow for uneven load. With 50% co-located: 7,500 × 1 + 7,500 × 3 = 30,000, so 8 shards. Co-location saves about a quarter of the database work, which is why designs try to place related accounts (merchants and their sub-accounts, families) on the same shard, while accepting that random P2P transfers will mostly cross shards.

### Hard: multi-currency transfers

Users can hold EUR and USD balances, and Ana (EUR) wants to send 100.00 USD to Bo (USD). The wallet converts at a quoted rate with a margin, and the quote is valid for 30 seconds. Design the flow, the ledger entries and the failure handling.

> [!HINT] Hint
> Never add amounts of different currencies. Think of the wallet's own currency accounts as the bridge, and of the quote as something that must be honoured exactly once.

**Solution.**

1. **Quote.** `POST /v1/quotes` returns a quote id: send 100.00 USD costs 93.10 EUR at a stated rate, expiring in 30 seconds. The quote is stored with its rate, amounts and expiry.
2. **Transfer.** `POST /v1/transfers` with the quote id and an idempotency key. The server checks the quote is unexpired and unused, then marks it used in the same transaction as the first step, so it cannot be spent twice.
3. **Entries, per currency.** EUR side (Ana's shard): `user:ana −9310`, `fx:eur-pool +9310`. USD side (Bo's shard): `fx:usd-pool −10000`, `user:bo +10000`. Each currency's entries sum to zero on their own; amounts in different currencies are never added together. The margin is the difference between the quoted rate and the rate at which the wallet's treasury later rebalances its EUR and USD pools, booked as FX revenue at that point.
4. **Saga.** Debit EUR first, then credit USD, then complete; compensation returns the 93.10 EUR if the credit fails permanently. Because the quote fixed both amounts, compensation is exact and no rate risk is passed to Ana.
5. **Expiry.** If the quote expires before the debit commits, the transfer fails cleanly and the app requests a new quote; it never silently uses a different rate.
6. **Treasury and reconciliation.** The FX pools drift as users convert; treasury buys or sells currency with banks to rebalance them, and reconciliation checks each currency's pool against the bank accounts holding that currency.

## Quick revision {#quick-revision}

- A wallet is a ledger of money owed to users; correctness under failure outranks throughput.
- Estimates: 100 million movements/day ≈ 1,160/s, 11,600/s peak; about 3 entries each → 35k entries/s peak; 60 GB/day, about 150 TB over 7 years.
- Money is integer minor units plus currency; never floats.
- Ledger: append-only entries; double-entry means each transaction sums to zero, so the whole ledger sums to zero. Fix mistakes with reversals and adjustments.
- Balance row updated in the same transaction as entries; `balance_after` per entry; posted, held, available.
- Prevent overdrafts with a conditional update, row lock or version check in the owning shard; split hot accounts.
- Idempotency keys per user intent, stored atomically with the transfer, with request hash; per-step keys internally.
- Cross-shard transfers: single shard if co-located; distributed SQL; or a saga: hold or debit to clearing → credit → capture; compensation releases; debit before credit; durable coordinator with recovery.
- Top-ups and withdrawals are pending until providers confirm; handle late failures with reversals.
- Audit log: who, what, why; append-only, separated, tamper-evident; manual adjustments with four-eyes approval.
- Reconciliation: internal invariants, provider settlement files, bank statements; classify and resolve breaks.
- Fraud: KYC limits, step-up authentication, velocity rules, risk scores, review; decide fail-open or fail-closed per risk tier.

## Key takeaways {#key-takeaways}

- Store the ledger, not just the balance: append-only, double-entry, zero-sum transactions give you evidence, auditability and a built-in bug detector.
- Keep the derived balance in the same transaction as its entries, and make the overdraft check part of the atomic write.
- Every money-moving request needs an idempotency key tied to the user's intent, and every internal step needs its own key.
- Cross-shard transfers are a saga of local transactions: hold or debit first, credit second, capture last, with compensation and a clearing account keeping the books balanced in between.
- Reconciliation against providers and banks is a core component; it finds the failures no single service can see.
- Fraud controls are layered and sit on the critical path, so they need a latency budget and an explicit failure mode.
