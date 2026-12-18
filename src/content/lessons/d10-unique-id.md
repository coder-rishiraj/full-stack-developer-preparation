---
summary: Design a generator that hands out unique, roughly time-ordered 64-bit IDs to thousands of servers at millions of IDs per second without a central bottleneck. The lesson compares UUIDs, database sequences and Snowflake-style IDs, designs the timestamp, node and sequence bit layout, and works through the hardest failure cases, a clock that moves backwards and two servers that think they have the same worker ID, with runnable JavaScript and Java generators.
difficulty: intermediate
minutes: 90
objectives:
  - Compare UUIDv4, UUIDv7, database sequences, range allocation and Snowflake-style IDs on size, ordering, coordination, index performance and failure behaviour
  - Design a 64-bit timestamp, node and sequence layout for given throughput, lifetime and fleet-size requirements, and compute its limits
  - Implement a thread-safe Snowflake-style generator and explain how it handles sequence exhaustion
  - Explain how clock rollback and duplicate worker IDs cause collisions, and choose defences such as waiting, high-water marks and leased worker IDs
  - Present the design in a 45-minute interview with estimates and trade-offs
---

## Introduction

Every row, message, order and event in a system needs an identifier, and in a single database that is easy: the database counts 1, 2, 3. In a distributed system, records are created on hundreds of servers at once, often before they reach any database, sometimes in different regions, and often in different databases (shards). If every server asked one central counter for each ID, that counter would be both a bottleneck and a single point of failure. A **distributed unique ID generator** lets every server create IDs on its own that are still guaranteed not to clash, and ideally are small and sort roughly by creation time.

An everyday picture: tickets at a large deli with many counters. One ticket roll for the whole shop means everyone queues for the roll. Instead, give each counter its own roll, and print each ticket with the time, the counter number and a sequence number. Two tickets can never be the same, because they would need the same time, counter and sequence; and sorting tickets puts them roughly in time order. That is the Snowflake idea. The analogy stops working at the edges this lesson is mostly about: what if a counter's clock is set back by a few minutes, or two counters are accidentally given the same number?

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: comparing UUIDs, sequences and Snowflake; designing the bit layout; and surviving clock rollback and worker-ID mistakes.

## Before you start

- [[d4-distributed-time]] explains why clocks on different machines disagree and how they are synchronised; the clock-rollback section relies on it.
- [[d4-leader-election]] and [[d6-heartbeats-leases]] describe the leases used to hand out worker IDs safely.
- [[d4-split-brain-fencing]] covers the general problem of two processes believing they own the same thing.
- [[d5-secondary-indexes]] and [[d5-relational]] give background on B-tree indexes, which random IDs make slower.
- [[d10-url-id-generation]] applies ID generation to short URLs, where the ID also becomes a short string.

## Requirements

### Functional requirements

1. `nextId()` returns an ID that is **unique** across the whole system, forever (or for the system's lifetime).
2. IDs are **roughly sortable by creation time**: an ID created a second later is almost always larger.
3. IDs are **64-bit integers**, so they fit a `BIGINT` column and an 8-byte index entry.
4. Optionally, decode an ID into its creation time and origin, for debugging.

Not required, and worth confirming: strict global ordering (ID n+1 always created after ID n) and gap-free numbering. Both require a central sequencer; almost no system needs them, and asking the question shows you know the cost.

### Non-functional requirements

| Requirement | Target | Consequence |
|---|---|---|
| Throughput | Over 1 million IDs per second across the system; 10,000+ per second on one server | Generate locally, no network call per ID |
| Latency | Microseconds per ID | No database or network round trip on the hot path |
| Availability | ID generation works even if any central service is down | Coordination only at startup, not per ID |
| Uniqueness | Zero duplicates, including after restarts and clock adjustments | Careful handling of time and of worker identity |
| Size | 64 bits | Rules out 128-bit UUIDs as the primary format |
| Lifetime | Several decades | Enough timestamp bits |

## Scale estimates

Assumptions: a social platform creates posts, comments, likes, messages and events, about 20 billion records per day at peak growth; peak traffic is 3× average; IDs are generated on 2,000 application servers.

- **Average rate:** 20 × 10⁹ / 86,400 ≈ 231,000 IDs per second.
- **Peak rate:** ≈ 700,000 IDs per second.
- **Per server at peak:** 700,000 / 2,000 = 350 per second on average; a hot server might reach 10× that, 3,500 per second.
- **A Snowflake worker** can generate 4,096 IDs per millisecond, which is 4 million per second, so one generator per server has three orders of magnitude of headroom.
- **Worker IDs needed:** 2,000 servers, plus room for rolling deploys where old and new instances run at once (often 2×), plus growth. 4,096 or more; the classic 10-bit worker field (1,024) is too small for this fleet, which the layout section addresses.
- **Index size:** a table with 100 billion rows has a primary-key index of about 100 × 10⁹ × 8 B = 800 GB of key bytes with 64-bit IDs, versus 1.6 TB with 128-bit UUIDs, before counting every secondary index that also stores the primary key and every replica. Halving the key size is a real cost saving at this scale.

## API

Usually the generator is a **library** inside each service, so the API is a function call:

```java
long id = idGenerator.nextId();
```

Some organisations run it as a small **service**, so that worker-ID management lives in one place and languages without a good library can use it. Callers fetch IDs in batches to avoid a round trip per ID:

```http
GET /v1/ids?count=500

200 OK
{ "ids": ["7281044729471631360", "7281044729471631361", "..."] }
```

The IDs are sent as **strings** in JSON. A 64-bit integer above 2⁵³ − 1 (9,007,199,254,740,991) cannot be represented exactly by a JavaScript `Number`, so a browser parsing it as a number silently rounds it to a different ID. Public APIs with Snowflake IDs commonly return a string version of each ID for exactly this reason.

## Data model

There is very little stored state, which is the point:

| State | Where | Why |
|---|---|---|
| Worker ID assignment | Coordination store (ZooKeeper, etcd, or a database table) | Each running generator needs a unique worker ID; covered in the clock-rollback section |
| Last timestamp used (high-water mark) | Local disk or the coordination store, written periodically | Lets a restarted generator detect that its clock is behind IDs it already issued |
| Epoch and bit layout | Code constant | Must never change once IDs are issued |

## High-level design

```mermaid title="Local generation with coordination only at startup"
flowchart LR
  subgraph S1["App server 1"]
    A1[Service code] --> G1["ID generator, worker 17"]
  end
  subgraph S2["App server 2"]
    A2[Service code] --> G2["ID generator, worker 18"]
  end
  G1 -.lease on start, renew.-> Z[("Coordination store")]
  G2 -.lease on start, renew.-> Z
  NTP["Time servers"] -.sync.-> S1
  NTP -.sync.-> S2
  A1 --> DB[("Databases")]
  A2 --> DB
```

Notice that the solid arrows, the request path, never leave the server: generating an ID is a few arithmetic operations on local state. The dotted arrows are background dependencies: leasing a worker ID at startup and renewing it, and keeping the clock in sync. If the coordination store goes down, servers that already hold leases keep generating IDs; only new servers cannot start.

Generating one ID, step by step:

1. Read the current time in milliseconds.
2. If it is the same millisecond as the last ID, increment the sequence; if the sequence overflowed, wait for the next millisecond.
3. If it is a new millisecond, reset the sequence to 0.
4. If the time is *earlier* than the last ID's time, the clock went backwards: handle it (deep dive 3).
5. Combine time, worker ID and sequence into one 64-bit number with shifts and bitwise OR.

## UUID vs database sequence vs Snowflake {#d10-id-uuid-snowflake}

There are three families of answers to "how do many machines create unique IDs?": make the IDs so random that collisions are practically impossible (**UUIDs**), have a database count for everyone (**sequences**), or give each machine its own slice of the ID space built from time and a machine number (**Snowflake-style IDs**). Each fits different requirements, and interviewers usually expect you to compare all three before choosing.

### UUIDs

A **UUID** (universally unique identifier) is a 128-bit value, usually written as 36 characters of hex with dashes. RFC 9562 (2024), which replaced RFC 4122, defines the versions in use today:

- **UUIDv4**: 122 random bits (6 bits mark the version and variant). No coordination at all: any machine generates one from a good random source. Collisions are possible in theory but negligible in practice, as the numbers below show. Downsides: 16 bytes instead of 8, and they are **random**, so they have no time order.
- **UUIDv7**: the first 48 bits are a Unix timestamp in milliseconds, the rest (after version and variant bits) is random or a counter. It keeps UUID's no-coordination property and adds time ordering. It is the modern choice when 128 bits are acceptable.
- Older versions: v1 (timestamp plus MAC address, which leaks the machine's address) and v3/v5 (hashes of a name, useful for deterministic IDs from an input).

Related formats follow the same idea: **ULID** (48-bit ms timestamp and 80 random bits, written as 26 base-32 characters) and MongoDB's **ObjectId** (12 bytes: a 4-byte seconds timestamp, a 5-byte per-process random value and a 3-byte counter).

### Database sequences

A single database's auto-increment or sequence produces 1, 2, 3, with no gaps from the caller's point of view and perfect ordering per database. It is the right answer for a single database. For a distributed system it has problems: every ID needs a round trip to the database, the database is a single point of failure for creating anything, and across shards each shard's sequence would produce the same numbers.

Two well-known adaptations:

- **Interleaved sequences.** Run two (or k) ID databases; one hands out odd numbers, the other even (MySQL's `auto_increment_increment` and `auto_increment_offset` settings do this). Flickr described "ticket servers" built this way. Availability improves, but ordering across the two is lost, and adding a third server means changing the step.
- **Range (segment) allocation**, also called hi/lo. A server takes a block of IDs from the database in one transaction ("give me 1,000,001 to 1,001,000") and hands them out from memory. One database write per thousand IDs, and the database can be down briefly while servers use their remaining blocks. IDs are only roughly ordered (two servers hold different blocks), and a crashed server's unused block is lost as a gap. Many ORMs implement this, and some large companies run ID services based on it.

### Snowflake-style IDs

Twitter's **Snowflake** (2010) packs three fields into a 64-bit integer: a timestamp in milliseconds since a custom epoch, a worker (machine) ID, and a sequence number within the millisecond. Uniqueness follows from the structure: two IDs from different workers differ in the worker field; two from the same worker in different milliseconds differ in the timestamp; two from the same worker in the same millisecond differ in the sequence. Each worker generates IDs with no network calls. Because the timestamp is in the high bits, sorting IDs sorts them by time (to within clock differences between machines). Instagram, Discord and many others use variants; the layout section covers the choices.

The costs: each worker needs a **unique worker ID**, which requires coordination at startup, and correctness **depends on the clock** never going backwards while a worker is running. Those two weaknesses are the subject of the third deep dive.

### Hands-on: random versus time-ordered keys in an index

Random keys make B-tree indexes slower, and the program below shows why with a model. It generates 200,000 UUIDv4 and 200,000 UUIDv7 values with a seeded random generator (so the run is repeatable), then replays the inserts into an index whose leaf pages hold 100 keys, with room for 100 pages in the cache. Each insert lands in the leaf page where the key belongs in sorted order; if that page is not cached, it is a miss (a disk read in a real database). It also computes collision probabilities for random IDs with the birthday approximation.

```js title="id-locality.js"
// Why random keys hurt a B-tree index: a model of 200,000 inserts into an index whose
// leaf pages hold 100 keys each, with room for 100 pages in the buffer cache (LRU).
let seed = 42;
const rand = () => { seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0; return seed / 2 ** 32; };
const hex = (n, len) => n.toString(16).padStart(len, '0');

// UUIDv4: 122 random bits. UUIDv7: 48-bit Unix ms timestamp first, then random bits.
function uuidV4() {
  const r = () => Math.floor(rand() * 2 ** 16);
  const parts = Array.from({ length: 8 }, r);
  parts[3] = (parts[3] & 0x0fff) | 0x4000;           // version 4
  parts[4] = (parts[4] & 0x3fff) | 0x8000;           // RFC variant
  const h = parts.map((p) => hex(p, 4));
  return `${h[0]}${h[1]}-${h[2]}-${h[3]}-${h[4]}-${h[5]}${h[6]}${h[7]}`;
}
function uuidV7(ms) {
  const t = hex(ms, 12);
  const r = () => hex(Math.floor(rand() * 2 ** 16), 4);
  const verRand = hex((Math.floor(rand() * 2 ** 12)) | 0x7000, 4);        // version 7
  const variant = hex((Math.floor(rand() * 2 ** 14)) | 0x8000, 4);        // RFC variant
  return `${t.slice(0, 8)}-${t.slice(8)}-${verRand}-${variant}-${r()}${r()}${r()}`;
}

const start = 1_734_480_000_000;
console.log('v4:', uuidV4(), uuidV4());
console.log('v7:', uuidV7(start), uuidV7(start + 1));

function cacheMisses(keys) {
  const rank = new Map([...keys].sort().map((k, i) => [k, i]));   // final position in the index
  const lru = new Map();
  let misses = 0;
  for (const k of keys) {
    const page = Math.floor(rank.get(k) / 100);
    if (lru.has(page)) lru.delete(page);
    else { misses++; if (lru.size >= 100) lru.delete(lru.keys().next().value); }
    lru.set(page, true);
  }
  return misses;
}

const N = 200_000;
const v4 = Array.from({ length: N }, uuidV4);
const v7 = Array.from({ length: N }, (_, i) => uuidV7(start + Math.floor(i / 50)));  // 50 per ms
for (const [name, keys] of [['UUIDv4', v4], ['UUIDv7', v7]]) {
  const m = cacheMisses(keys);
  console.log(`${name}: ${m} page misses for ${N} inserts (${(100 * m / N).toFixed(1)}%)`);
}

// Collision odds for random IDs: p ~= n^2 / (2 * 2^bits) while p is small.
for (const [bits, n] of [[122, 1e12], [122, 1e15], [64, 1e9]]) {
  const p = (n * n) / (2 * 2 ** bits);
  console.log(`${bits} random bits, ${n.toExponential(0)} ids: collision probability ~${p.toExponential(1)}`);
}
console.log(`50% collision point for 122 bits: ${Math.sqrt(2 * Math.log(2) * 2 ** 122).toExponential(2)} ids`);
```

```output
v4: 4099168f-93c8-48f9-a02b-069172811e53 dfb2fea0-da6b-4fea-a45a-dc8898b2173b
v7: 0193d710-7400-723e-bcce-ecafe3b48cee 0193d710-7401-72e3-a334-424bf170d24d
UUIDv4: 190290 page misses for 200000 inserts (95.1%)
UUIDv7: 2000 page misses for 200000 inserts (1.0%)
122 random bits, 1e+12 ids: collision probability ~9.4e-14
122 random bits, 1e+15 ids: collision probability ~9.4e-8
64 random bits, 1e+9 ids: collision probability ~2.7e-2
50% collision point for 122 bits: 2.71e+18 ids
```

The two v7 values share the prefix `0193d710-740`, which is the timestamp, and differ in the last timestamp digit (`0` then `1`); the v4 values share nothing. In the index model, **95% of UUIDv4 inserts touch a page that is not in cache**, because each random key belongs somewhere different in the index, while **1% of UUIDv7 inserts do**: time-ordered keys all go to the right-hand end of the index, so the same few pages stay hot and each page is filled before moving to the next. In a real database, that difference shows up as more disk reads, more page splits leaving half-empty pages, and more write-ahead-log volume for random keys. (This is a model: it ignores page splits and inner nodes, and real databases cache much more; the direction of the effect is what carries over.)

The collision numbers show why UUIDv4 is safe: a trillion IDs have about a 1 in 10¹³ chance of any collision, and a 50% chance needs about 2.7 × 10¹⁸ IDs. The last line is the warning: **64 random bits are not enough** for a billion IDs, with about a 2.7% chance of a collision. That is why a 64-bit ID needs structure (time, worker, sequence) rather than randomness.

### Comparison

| Approach | Size | Time-ordered | Coordination | Index friendliness | Failure behaviour | Choose when |
|---|---|---|---|---|---|---|
| UUIDv4 | 128 bits | No | None | Poor (random inserts) | Nothing to fail | IDs must be unguessable, or generated by clients and offline devices; insert rate is moderate |
| UUIDv7 / ULID | 128 bits | Yes (ms) | None | Good | Nothing to fail | You want no coordination and can afford 16 bytes |
| Single DB sequence | 64 bits | Strictly | Every ID | Best | DB down means no new records | One database, moderate write rate |
| Interleaved sequences | 64 bits | Per server only | Every ID, k servers | Good | Survives one server | A small number of ID databases is acceptable |
| Range allocation | 64 bits | Roughly | One DB write per block | Good | Servers continue until their block runs out | You have a database anyway and want simple, compact IDs |
| Snowflake-style | 64 bits | Roughly (ms, across machines) | Worker ID at startup | Good | Clock rollback and duplicate worker IDs are the risks | High throughput, 64-bit IDs, many servers |

### Security and privacy notes

Snowflake IDs and sequences are **predictable**. Anyone with one ID can guess nearby IDs, so never use them as unguessable tokens (password-reset links, private share links), and never rely on an ID being secret for access control. They also **leak information**: the timestamp reveals when a record was created, and comparing IDs over time can reveal how many records a competitor creates. Use a random token (128 bits from a cryptographically secure generator) wherever unguessability matters, alongside the internal ID.

```quiz
Q: A team wants to replace 64-bit Snowflake IDs with 64 bits taken from a secure random generator, to remove the dependency on worker IDs. They expect about 2 billion records over the system's lifetime. What is the problem?
- [ ] Random IDs cannot be stored in a BIGINT column
- [x] With 64 random bits, the birthday bound makes a collision likely somewhere among billions of IDs, so uniqueness is no longer practically guaranteed
- [ ] Secure random generators are too slow for ID generation
- [ ] There is no problem; 64 random bits are as safe as UUIDv4
> The chance of at least one collision among n random b-bit values is about n² / 2^(b+1). For n = 2 × 10⁹ and b = 64, that is about 4 × 10¹⁸ / 3.7 × 10¹⁹ ≈ 0.11, an 11% chance. UUIDv4 is safe because it has 122 random bits, where the same count gives about 4 × 10⁻¹⁹. Random 64-bit IDs also lose time ordering and index locality. Secure random generation is fast enough; the issue is the number of bits.
```

## Timestamp, node and sequence bits {#d10-id-clock-node-sequence}

A Snowflake-style ID splits 64 bits into fields, and the split is a design decision with consequences that last as long as the IDs do. The **timestamp** bits set the system's lifetime and the time resolution, the **node** (worker) bits set how many generators can run at once, and the **sequence** bits set how many IDs one generator can produce per time unit. This section explains each field, computes the limits of the classic layout and of alternatives, and implements the generator in JavaScript and Java.

### The classic layout

```text
 1 bit  | 41 bits                           | 10 bits    | 12 bits
 unused | milliseconds since custom epoch   | worker id  | sequence
```

- **Sign bit, 1 bit, always 0.** Keeps IDs positive in languages with signed 64-bit integers (Java's `long`, SQL `BIGINT`).
- **Timestamp, 41 bits.** Milliseconds since a **custom epoch**, a fixed instant chosen when the system launches (Twitter used a date in November 2010; Discord uses the start of 2015). Counting from a recent epoch rather than 1970 saves decades of the range. 2⁴¹ ms ≈ 69.7 years.
- **Worker ID, 10 bits.** Up to 1,024 generators running at once. Some layouts split it into 5 bits of data centre and 5 of machine.
- **Sequence, 12 bits.** Up to 4,096 IDs per millisecond per worker, reset every millisecond.

**Why the timestamp is in the high bits.** Comparing two IDs compares their highest differing bit first, so IDs from different milliseconds sort by time no matter which worker made them. Within one millisecond, IDs sort by worker, then by sequence. The result is **k-sorted**: sorted by time to within the clock differences between machines (typically a few milliseconds with good synchronisation), not strictly by creation order.

### Hands-on: build, decode and stress a generator

The generator below takes its clock as a parameter, so the run is deterministic: the clock moves only when the program moves it. It shows decoding, what happens when one millisecond's sequence runs out, the layout's capacity, sorting across workers, and the reaction to a clock that moves back.

```js title="snowflake.js"
// A Snowflake-style 64-bit ID: 1 unused sign bit | 41 bits of milliseconds since a
// custom epoch | 10 bits of worker id | 12 bits of per-millisecond sequence.
const EPOCH = 1_704_067_200_000n;               // 2024-01-01T00:00:00Z, chosen by us
const WORKER_BITS = 10n, SEQ_BITS = 12n;
const MAX_SEQ = (1n << SEQ_BITS) - 1n;          // 4095

class Snowflake {
  constructor(workerId, clock) {
    if (workerId < 0 || workerId >= 1 << Number(WORKER_BITS)) throw new Error('bad worker id');
    this.worker = BigInt(workerId);
    this.clock = clock;                          // injected so the demo is deterministic
    this.lastMs = -1n;
    this.seq = 0n;
    this.waits = 0;
  }
  next() {
    let now = BigInt(this.clock.now());
    if (now < this.lastMs) throw new Error(`clock moved back ${this.lastMs - now} ms`);
    if (now === this.lastMs) {
      this.seq = (this.seq + 1n) & MAX_SEQ;
      if (this.seq === 0n) {                     // 4096 IDs used this millisecond
        while (now <= this.lastMs) { this.clock.tick(); now = BigInt(this.clock.now()); this.waits++; }
      }
    } else {
      this.seq = 0n;
    }
    this.lastMs = now;
    return ((now - EPOCH) << (WORKER_BITS + SEQ_BITS)) | (this.worker << SEQ_BITS) | this.seq;
  }
}

function decode(id) {
  return {
    time: new Date(Number((id >> (WORKER_BITS + SEQ_BITS)) + EPOCH)).toISOString(),
    worker: Number((id >> SEQ_BITS) & ((1n << WORKER_BITS) - 1n)),
    seq: Number(id & MAX_SEQ),
  };
}

// A fake clock: starts at a fixed instant and only moves when told to.
const fakeClock = (start) => ({ t: start, now() { return this.t; }, tick() { this.t += 1; } });

const clock = fakeClock(1_734_480_000_000);      // 2024-12-18T00:00:00Z
const gen = new Snowflake(37, clock);
const a = gen.next(), b = gen.next();
clock.tick();
const c = gen.next();
for (const id of [a, b, c]) console.log(id.toString().padEnd(20), JSON.stringify(decode(id)));

// 10,000 IDs requested within one frozen millisecond: the sequence runs out at 4096.
const burst = new Snowflake(1, fakeClock(1_734_480_000_000));
const ids = Array.from({ length: 10_000 }, () => burst.next());
console.log(`10000 ids, unique: ${new Set(ids).size}, sorted: ${ids.every((x, i) => i === 0 || x > ids[i - 1])},` +
  ` waited for the next ms ${burst.waits} times, last seq ${decode(ids.at(-1)).seq}`);

// Capacity of the layout.
const years = Number(1n << 41n) / 1000 / 3600 / 24 / 365.25;
console.log(`41-bit ms timestamp lasts ${years.toFixed(1)} years; ` +
  `per worker ${Number(MAX_SEQ + 1n) * 1000} ids/s; 1024 workers -> ${(1024 * 4096 * 1000 / 1e9).toFixed(1)} billion ids/s`);

// IDs from three workers, created in time order, sort by time but not strictly by creation.
const shared = fakeClock(1_734_480_000_000);
const workers = [3, 1, 2].map((w) => new Snowflake(w, shared));
const created = [];
for (let ms = 0; ms < 2; ms++) {
  for (const w of workers) created.push(w.next());
  shared.tick();
}
const sorted = [...created].sort((x, y) => (x < y ? -1 : 1));
console.log('creation order :', created.map((id) => `w${decode(id).worker}@+${ms(id)}`).join(' '));
console.log('sorted by id   :', sorted.map((id) => `w${decode(id).worker}@+${ms(id)}`).join(' '));
function ms(id) { return Number((id >> 22n) + EPOCH) - 1_734_480_000_000; }

// A clock that jumps back 5 ms.
const jumpy = fakeClock(1_734_480_000_000);
const g = new Snowflake(9, jumpy);
g.next(); jumpy.t -= 5;
try { g.next(); } catch (e) { console.log('after NTP stepped the clock back:', e.message); }
```

```output
127560528691351552   {"time":"2024-12-18T00:00:00.000Z","worker":37,"seq":0}
127560528691351553   {"time":"2024-12-18T00:00:00.000Z","worker":37,"seq":1}
127560528695545856   {"time":"2024-12-18T00:00:00.001Z","worker":37,"seq":0}
10000 ids, unique: 10000, sorted: true, waited for the next ms 2 times, last seq 1807
41-bit ms timestamp lasts 69.7 years; per worker 4096000 ids/s; 1024 workers -> 4.2 billion ids/s
creation order : w3@+0 w1@+0 w2@+0 w3@+1 w1@+1 w2@+1
sorted by id   : w1@+0 w2@+0 w3@+0 w1@+1 w2@+1 w3@+1
after NTP stepped the clock back: clock moved back 5 ms
```

Read it line by line:

1. **Decoding.** The first two IDs differ by 1: same millisecond, same worker, sequence 0 then 1. The third is 4,194,303 larger: the timestamp moved by 1 ms, which is 1 shifted left by 22 bits (4,194,304), and the sequence reset to 0 (minus the 1 of the previous sequence). The decoded fields come back exactly.
2. **Sequence exhaustion.** 10,000 IDs were requested while the clock stood still. After 4,096 IDs in the first millisecond, the generator had to wait for the clock to advance; it did so twice (4,096 + 4,096 + 1,808 = 10,000, so the last sequence is 1,807). All 10,000 are unique and strictly increasing. On a real clock, "waiting" means up to one millisecond of spinning, which only happens above 4 million IDs per second on one worker.
3. **Capacity.** 69.7 years of timestamps, 4.1 million IDs per second per worker, 4.2 billion per second for 1,024 workers.
4. **Ordering across workers.** Three workers created IDs in the order w3, w1, w2 each millisecond. Sorting by ID keeps the milliseconds in order but, within a millisecond, orders by worker number, not by creation. That is k-sorting.
5. **Rollback.** When the clock moves back 5 ms, this simple generator refuses. Why it must not carry on silently, and what better options exist, is the next deep dive.

### Choosing a layout

The fields trade against each other inside 63 usable bits. Change one, and the others pay:

| Layout | Time unit and bits | Worker bits | Sequence bits | Lifetime | Max workers | IDs per worker per second |
|---|---|---|---|---|---|---|
| Classic Snowflake | 1 ms, 41 | 10 | 12 | 69.7 years | 1,024 | 4,096,000 |
| Instagram-style (shard in place of worker), all 64 bits | 1 ms, 41 | 13 (logical shard) | 10 | 69.7 years (the top bit turns on, making signed values negative, after about 35) | 8,192 shards | 1,024,000 per shard |
| Sonyflake-style | 10 ms, 39 | 16 | 8 | about 174 years | 65,536 | 25,600 |
| Larger fleet, ms resolution | 1 ms, 41 | 14 | 8 | 69.7 years | 16,384 | 256,000 |

Rules of thumb for choosing:

- **Lifetime first.** Compute the years from the timestamp bits and the unit: 2^bits × unit / seconds per year. Choose an epoch near launch, and remember that the epoch can never change once IDs exist.
- **Workers from the fleet, with headroom.** Count peak concurrent generators including rolling deploys and autoscaling, then multiply by 2 or more. In the estimate, 2,000 servers with deploy overlap need more than 4,096 worker IDs, so the classic 10-bit field does not fit; 13 or 14 bits does.
- **Sequence from the peak per-worker rate.** 8 bits at ms resolution still gives 256,000 IDs per second per worker, far above the 3,500 a hot server needs. Every bit moved from sequence to worker doubles the fleet and halves the per-worker peak.
- **Instagram's twist** puts a logical **shard ID** in place of the worker ID and generates the ID inside the database shard itself (a PL/pgSQL function with a per-shard sequence, in their 2012 description). The ID then also tells you which shard holds the row, which makes routing free.

### A thread-safe generator in Java

In a server, many threads call `nextId()` at once, so the read-modify-write of `lastMs` and `seq` must be atomic. The simplest correct version makes the method `synchronized`; at a few hundred nanoseconds per call it supports millions of IDs per second. The program below runs 8 threads generating 250,000 IDs each, checks that all 2 million are distinct and that each thread sees rising IDs, then shows the generator refusing a large clock step back. It also handles a small step back by waiting, which the next section explains.

```java title="SnowflakeDemo.java"
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class SnowflakeDemo {

    /** 41 bits of ms since EPOCH | 10 bits worker | 12 bits sequence. Thread-safe. */
    static final class Snowflake {
        static final long EPOCH = 1_704_067_200_000L;      // 2024-01-01T00:00:00Z
        static final int WORKER_BITS = 10, SEQ_BITS = 12;
        static final long MAX_SEQ = (1L << SEQ_BITS) - 1;
        static final long MAX_BACKWARD_WAIT_MS = 10;

        private final long workerId;
        private final LongSupplier clock;
        private long lastMs = -1;
        private long seq = 0;

        Snowflake(long workerId, LongSupplier clock) {
            if (workerId < 0 || workerId >= (1L << WORKER_BITS)) {
                throw new IllegalArgumentException("worker id out of range: " + workerId);
            }
            this.workerId = workerId;
            this.clock = clock;
        }

        // synchronized: lastMs and seq must change together, or two threads
        // could take the same sequence number in the same millisecond.
        synchronized long nextId() {
            long now = clock.getAsLong();
            if (now < lastMs) {
                long behind = lastMs - now;
                if (behind > MAX_BACKWARD_WAIT_MS) {
                    throw new IllegalStateException("clock moved back " + behind + " ms");
                }
                now = waitUntilAfter(lastMs - 1);           // small step back: wait it out
            }
            if (now == lastMs) {
                seq = (seq + 1) & MAX_SEQ;
                if (seq == 0) now = waitUntilAfter(lastMs);  // sequence exhausted this ms
            } else {
                seq = 0;
            }
            lastMs = now;
            return ((now - EPOCH) << (WORKER_BITS + SEQ_BITS)) | (workerId << SEQ_BITS) | seq;
        }

        private long waitUntilAfter(long ms) {
            long now = clock.getAsLong();
            while (now <= ms) {
                Thread.onSpinWait();
                now = clock.getAsLong();
            }
            return now;
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Snowflake gen = new Snowflake(42, System::currentTimeMillis);
        int threads = 8, perThread = 250_000;
        ConcurrentHashMap<Long, Boolean> seen = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long[] outOfOrder = new long[threads];
        for (int t = 0; t < threads; t++) {
            final int me = t;
            pool.submit(() -> {
                long prev = Long.MIN_VALUE;
                for (int i = 0; i < perThread; i++) {
                    long id = gen.nextId();
                    if (id <= prev) outOfOrder[me]++;   // each thread should see rising ids
                    prev = id;
                    seen.put(id, Boolean.TRUE);
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.MINUTES);

        long total = (long) threads * perThread, bad = 0;
        for (long n : outOfOrder) bad += n;
        System.out.println("generated: " + total);
        System.out.println("distinct:  " + seen.size());
        System.out.println("per-thread decreases: " + bad);

        long sample = gen.nextId();
        System.out.println("worker of a sample id: " + ((sample >> Snowflake.SEQ_BITS) & 1023));

        long[] fake = {Snowflake.EPOCH + 1000};
        Snowflake jumpy = new Snowflake(1, () -> fake[0]);
        jumpy.nextId();
        fake[0] -= 50;                                   // clock stepped back 50 ms
        try {
            jumpy.nextId();
        } catch (IllegalStateException e) {
            System.out.println("refused: " + e.getMessage());
        }
    }
}
```

```output
generated: 2000000
distinct:  2000000
per-thread decreases: 0
worker of a sample id: 42
refused: clock moved back 50 ms
```

This program uses the real system clock and real threads, so the IDs differ on every run and the thread interleaving varies; the printed counts do not, because uniqueness and per-thread ordering are guaranteed by the `synchronized` method whatever the interleaving. Remove `synchronized` and run it again: two threads can read the same `lastMs` and `seq` and return the same ID, and the distinct count drops below 2,000,000 on most runs. A lock-free version can pack `lastMs` and `seq` into one `AtomicLong` and update it with compare-and-set; it is faster under heavy contention but harder to read, and rarely needed.

```quiz
Q: A company will run up to 6,000 generator instances during deploys, needs IDs to last at least 50 years at millisecond resolution, and no instance ever needs more than 50,000 IDs per second. Which split of the 63 usable bits works?
- [ ] 41 timestamp, 10 worker, 12 sequence
- [x] 41 timestamp, 13 worker, 9 sequence
- [ ] 38 timestamp, 13 worker, 12 sequence
- [ ] 41 timestamp, 16 worker, 6 sequence
> 13 worker bits give 8,192 workers (enough for 6,000), 9 sequence bits give 512 per millisecond = 512,000 per second (well above 50,000), and 41 bits of milliseconds last 69.7 years. 10 worker bits allow only 1,024 workers. 38 timestamp bits at 1 ms last only about 8.7 years. 6 sequence bits give 64 per millisecond = 64,000 per second, which works on paper, but 16 worker bits are far more than needed and the per-worker margin is thin; the 13/9 split balances both.
```

## Clock rollback and worker-ID coordination {#d10-id-clock-rollback}

A Snowflake-style generator is unique only if two promises hold: **no two running generators share a worker ID**, and **a generator's clock never goes backwards** while it remembers what it issued. Both promises are broken in real systems more often than people expect. This section explains how each breaks, what a duplicate ID costs, and the defences, with a simulation of rollback policies and of the restart case that catches many implementations.

### How clocks go backwards

Server clocks drift, so they are corrected by synchronisation daemons speaking the Network Time Protocol (NTP) or the Precision Time Protocol (PTP) ([[d4-distributed-time]]). A correction can be applied two ways:

- **Slewing**: the clock is run slightly faster or slower until it is right. Time never goes backwards, which is safe for ID generators.
- **Stepping**: the clock jumps to the right value. If the clock was ahead, it jumps backwards. Daemons usually step only for large offsets (the classic ntpd default steps above 128 ms) or at boot (chrony is commonly configured to step during the first few updates after start).

Other sources of backward time: a virtual machine paused and resumed, or migrated to a host whose clock differs; an operator setting the clock by hand; a misconfigured time server; and **leap seconds**, which under POSIX time can repeat a second. Large cloud providers smear leap seconds over many hours to avoid the repeat, and the international timekeeping bodies decided in 2022 to stop adding leap seconds by 2035, but generators running today should not assume time never repeats.

Monotonic clocks (`System.nanoTime()` in Java, `performance.now()` in JavaScript) never go backwards while a process runs, but they have no fixed relation to calendar time and restart from an arbitrary value with each process, so they cannot replace the wall clock in an ID. They are useful for **detecting** a wall-clock step while running.

### What goes wrong

If the clock moves back by d milliseconds and the generator keeps going, it can produce timestamps it has already used. If, in one of those milliseconds, it reaches the same sequence number it used before, it issues a **duplicate ID**. Within a running process, the generator remembers `lastMs`, so it can notice. The dangerous case is a **restart**: a new process has no memory of `lastMs`, so if the clock is behind the IDs issued before the restart, it happily repeats them.

A duplicate primary key is usually caught by a unique constraint (an insert fails), which is an outage for that request but not data corruption. Worse cases: the ID is used before insertion (as a message key, a cache key or an event ID), and two different records silently become one.

### Hands-on: rollback policies and the restart trap

The program compares three in-process policies when the clock steps back 3 ms, then shows a restart producing a duplicate and how a persisted **high-water mark** prevents it. IDs are printed as `ms.worker.seq`.

```js title="rollback.js"
// How a Snowflake generator can react when its clock goes backwards.
const SEQ_BITS = 12n, MAX_SEQ = 4095n;
const make = (ms, worker, seq) => (BigInt(ms) << 22n) | (BigInt(worker) << SEQ_BITS) | BigInt(seq);
const fmt = (id) => `${id >> 22n}.${(id >> SEQ_BITS) & 1023n}.${id & MAX_SEQ}`;  // ms.worker.seq

function generator(policy, clock, worker, startLastMs = -1) {
  let lastMs = startLastMs, seq = 0;
  return () => {
    let now = clock.now();
    if (now < lastMs) {
      const behind = lastMs - now;
      if (policy === 'refuse') throw new Error(`refused: clock ${behind} ms behind`);
      if (policy === 'wait') {
        if (behind > 10) throw new Error(`refused: clock ${behind} ms behind, over the wait limit`);
        clock.sleep(behind);                    // wait until real time catches up
        now = clock.now();
      }
      if (policy === 'logical') now = lastMs;   // keep issuing from the last timestamp
    }
    if (now === lastMs) {
      seq = (seq + 1) & 4095;
      if (seq === 0) now = lastMs + 1;          // logical policy borrows the next ms
    } else seq = 0;
    lastMs = now;
    return make(now, worker, seq);
  };
}

const clockAt = (t) => ({ t, now() { return this.t; }, sleep(ms) { this.t += ms; } });

for (const policy of ['refuse', 'wait', 'logical']) {
  const clock = clockAt(1000);
  const next = generator(policy, clock, 5);
  const out = [];
  try {
    out.push(fmt(next())); clock.t += 1;
    out.push(fmt(next()));
    clock.t -= 3;                               // NTP steps the clock back 3 ms
    out.push(fmt(next())); out.push(fmt(next()));
  } catch (e) { out.push(e.message); }
  console.log(`${policy.padEnd(8)} ${out.join('  ')}   (clock now ${clock.t})`);
}

// A restart loses lastMs. If the clock is behind the IDs issued before the restart,
// the new process can issue an ID that already exists.
const issued = new Set();
const clock = clockAt(5000);
let next = generator('refuse', clock, 7);
for (let i = 0; i < 3; i++) { issued.add(next()); clock.t += 1; }
clock.t = 5001;                                 // restart, and the clock is 2 ms behind
next = generator('refuse', clock, 7);
const dup = next();
console.log(`restart without memory: new id ${fmt(dup)} duplicate=${issued.has(dup)}`);

// Fix: persist a high-water mark (here: last ms + a safety margin) and start from it.
const highWater = 5002 + 50;
next = generator('wait', clockAt(5001), 7, highWater);
try { next(); } catch (e) { console.log(`restart with high-water mark ${highWater}: ${e.message}`); }
const later = clockAt(highWater + 1);
next = generator('wait', later, 7, highWater);
const fresh = next();
console.log(`once the clock passes the mark: ${fmt(fresh)} duplicate=${issued.has(fresh)}`);
```

```output
refuse   1000.5.0  1001.5.0  refused: clock 3 ms behind   (clock now 998)
wait     1000.5.0  1001.5.0  1001.5.1  1001.5.2   (clock now 1001)
logical  1000.5.0  1001.5.0  1001.5.1  1001.5.2   (clock now 998)
restart without memory: new id 5001.7.0 duplicate=true
restart with high-water mark 5052: refused: clock 51 ms behind, over the wait limit
once the clock passes the mark: 5053.7.0 duplicate=false
```

The three in-process policies:

- **Refuse** throws as soon as the clock is behind. Safe, but every ID request fails until real time passes `lastMs`, which for a large step can be minutes.
- **Wait** sleeps until the clock catches up, then continues, and refuses beyond a limit (10 ms here). The IDs stay correct and increasing; callers see a few milliseconds of extra latency during a small step. This is the common production choice for small steps, combined with refusing (and alerting) for large ones.
- **Logical** keeps using `lastMs` as if time had not moved back, incrementing the sequence and borrowing future milliseconds when it runs out. IDs stay unique and increasing with no waiting, but their timestamps drift ahead of real time until the clock catches up, so decoded times are slightly wrong. It suits systems where availability of ID generation matters more than timestamp accuracy.

The restart case is the important one. The first process issued IDs at 5000, 5001 and 5002 ms. After a restart with the clock at 5001, the new process does not know any of that and issues `5001.7.0`, **the same ID** issued before. The fix is a **high-water mark**: periodically (say, every second) persist "I have issued IDs up to time T", with T set a little in the future (here, last time + 50 ms), so a write is needed only once per interval. On start, read it and refuse or wait until the clock passes it. The new process waits until 5053 and issues a fresh ID.

### Worker-ID coordination

Two generators with the same worker ID produce the same IDs whenever their clocks agree on the millisecond and sequence, which under load is constantly. Ways to assign worker IDs, from simplest to most robust:

| Method | How it works | Risk | Choose when |
|---|---|---|---|
| Static configuration | Each host gets a number in its config file | Copy-pasted config or a cloned VM image duplicates an ID | Small, stable fleets managed carefully |
| Derived from the host | Low bits of the IP address, or a pod's ordinal in a Kubernetes StatefulSet | IPs are reused; two clusters can share ordinals | Single cluster, ordinals guaranteed unique |
| Database table with leases | On start, claim a free row `(worker_id, owner, lease_until)` with a conditional update; renew periodically | Database needed at startup | Most systems: simple and robust |
| Coordination service | ZooKeeper ephemeral sequential node, or an etcd key bound to a lease; the ID is freed when the session or lease expires | Coordination service needed at startup | You already run ZooKeeper or etcd |

**Leases** make the robust options work. A generator holds its worker ID only while its lease is valid and renews it regularly. The danger is a generator that is paused (a long garbage-collection pause, a frozen VM) past its lease expiry: the coordinator gives the ID to a new process, and the old one wakes up and keeps generating with the same ID. The defence is the same as for any lease ([[d4-split-brain-fencing]]): the generator checks its own lease expiry, measured with its monotonic clock, before each ID (or each batch) and stops generating if the lease may have expired; and the coordinator waits a safety margin after expiry before reassigning the ID.

A second defence ties both promises together: store the **last timestamp** with the worker-ID lease. A process that takes over worker ID 17 also learns the time up to which ID 17 was used, and refuses to generate until its clock passes that time. That closes the restart gap even when the process lands on a different machine with a different clock.

### What to monitor

Clock offset from the time servers on every host (alert at a few milliseconds), count of generator waits and refusals, worker-ID lease renew failures, and any unique-constraint violation on ID columns, which should be zero and deserves an alert when it is not.

```quiz
Q: A generator stores nothing on disk. Its host's clock was 2 seconds fast; the process restarts and, at boot, the time daemon steps the clock back 2 seconds before the generator starts. What risk does this create, and what is the best defence?
- [ ] No risk, because the in-process check `now < lastMs` will catch it
- [x] The new process can reissue IDs from the last 2 seconds before the restart; persist a high-water mark of issued time (or store it with the worker-ID lease) and wait until the clock passes it
- [ ] No risk, because a different sequence number will be chosen after a restart
- [ ] Switch to a monotonic clock for the timestamp field
> After a restart, `lastMs` starts empty, so the in-process check sees nothing wrong. The clock now reads 2 seconds earlier than the timestamps already used, and the new process starts each millisecond's sequence at 0, exactly as before, so it regenerates existing IDs. A persisted high-water mark tells the new process what was already used. A monotonic clock restarts at an arbitrary value with each process and has no calendar meaning, so it cannot provide the timestamp field.
```

## Scaling and bottlenecks

Snowflake-style generation scales with the number of servers because each generator is independent. What can still limit it:

| Concern | Effect | Mitigation |
|---|---|---|
| Worker-ID space | Fleet larger than 2^worker bits cannot start new instances | Size worker bits with 2× headroom; lease IDs and release them on shutdown |
| Per-worker sequence | Extremely hot generators wait for the next ms | Rare in practice; use more sequence bits or several worker IDs per process |
| Coordination store at startup | Mass restart (deploy, region failover) hits it at once | Leases are cheap; cache the last lease locally to reclaim the same ID |
| Lock contention inside a process | Many threads queue on `synchronized` | Lock-free CAS version, or one generator per thread with distinct worker IDs |
| Cross-region | Clocks across regions differ more | Put a region field in the worker ID; accept looser ordering across regions |

## Failure walkthroughs

### The coordination store is down

Running generators keep their leases until expiry and keep generating. Renewals fail; before expiry, each generator must decide. The safe choice is to stop generating when the lease cannot be confirmed, which makes ID generation fail on hosts whose leases lapse: size leases (minutes, not seconds) so a short coordinator outage is invisible. New instances cannot start until it returns, so autoscaling pauses.

### NTP steps the clock back 200 ms on one host

1. The next `nextId()` call sees `now < lastMs` by 200 ms.
2. With a 10 ms wait limit, the generator refuses; requests that need new IDs fail on that host for 200 ms. An alert fires on refusals.
3. If refusals persist (a large step), the health check fails the instance, the load balancer stops sending it traffic, and it is restarted once its clock is correct. A high-water mark ensures it does not reuse IDs after restart.
4. Follow-up: configure the time daemon to slew rather than step after boot, and investigate why the host drifted 200 ms.

### A VM is cloned with the same static worker ID

Both copies generate IDs with the same worker ID. Under load, duplicates appear within milliseconds, surfacing as unique-constraint violations on insert and, worse, as merged records in systems without constraints. The fix is structural: assign worker IDs through leases rather than configuration, so a clone cannot hold the same ID.

## Trade-offs and alternatives

| Decision | Option A | Option B | Latency | Ordering | Cost and complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| ID family | Snowflake-style 64-bit | UUIDv7 128-bit | Both local, microseconds | Both time-ordered | A needs worker IDs and clock care; B needs nothing | A can duplicate on clock or worker mistakes; B practically cannot | Storage and index size matter at large scale, or 64-bit IDs are required |
| Generation location | Library in every service | Central ID service | A: none; B: a network call (amortised by batches) | Same | B centralises worker IDs and policy | B is a dependency; batches soften outages | Services share a language and a library |
| Clock rollback policy | Wait for small steps, refuse large | Logical clock (borrow future ms) | A adds ms of delay; B none | A keeps true time; B drifts ahead | Similar | A may refuse; B always issues | Timestamp accuracy matters (decoding creation time) |
| Worker IDs | Leased from a store | Static config | Same | Same | A needs a store at startup | B duplicates silently on mistakes | Fleets change often (autoscaling, containers) |
| Alternative | Range allocation from a DB | Snowflake | A: occasional DB call | A: rough | A: simple, no clock dependence | A: DB outage stops new blocks | Order across servers does not matter and a database already exists |

## In real systems

- **Twitter** introduced Snowflake in 2010 when moving away from a single database's sequence, and later exposed both numeric and string forms of IDs in its API because of the JavaScript precision issue.
- **Discord** uses Snowflake IDs with an epoch at the start of 2015 for messages, users and channels; message IDs double as timestamps for pagination ("messages before ID x").
- **Instagram** described generating IDs inside each PostgreSQL logical shard, with the shard ID in the ID itself.
- **Databases** increasingly support time-ordered UUIDs: UUIDv7 support appears in recent releases and libraries for many languages; PostgreSQL 18 added a built-in `uuidv7()` function. Check your version's documentation.

## Common mistakes

1. **Using random 64-bit values.** The birthday bound makes collisions likely among billions.
2. **Using UUIDv4 as a clustered primary key at very high insert rates** without considering index locality; prefer a time-ordered ID.
3. **Static worker IDs in cloned images or copied configs**, giving two hosts the same ID.
4. **Ignoring clock steps**, or handling them only inside a running process and not across restarts.
5. **Sending 64-bit IDs as JSON numbers** to JavaScript clients, which round them.
6. **Treating IDs as secrets** or relying on them being unguessable.
7. **Promising strict global ordering** without a central sequencer; Snowflake gives k-sorted order only.
8. **Changing the epoch or layout** after launch, which can collide with or misorder existing IDs.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Size limit (64-bit?), ordering needs (strict or rough), throughput, number of servers, regions, whether IDs must be unguessable |
| 5-10 min | Estimates | Peak IDs per second, per-server rate, worker count with deploy headroom, index size savings of 64-bit IDs |
| 10-18 min | Options | UUIDv4, UUIDv7, DB sequence, range allocation, Snowflake; compare on size, order, coordination, failure |
| 18-28 min | Layout | 41/10/12 and its limits; adjust bits to the fleet; draw the bit diagram; generator algorithm with sequence overflow |
| 28-40 min | Hard parts | Clock rollback (slew vs step, wait or refuse, high-water mark across restarts); worker-ID leases and the paused-process case |
| 40-45 min | Wrap up | Monitoring, JSON string IDs, security note about predictability |

### Questions and follow-ups

- **"Why not UUIDs?"** They are 128 bits, and v4 is random, so indexes suffer; UUIDv7 fixes ordering but not size. If 128 bits are fine, UUIDv7 is often the simplest correct answer, and saying so is a strong signal.
- **"How do you assign worker IDs?"** Leases in a coordination store or a database table, renewal, reassignment after a safety margin, and storing the last timestamp with the lease.
- **"What if the clock goes back?"** Wait for small steps, refuse and alert for large, high-water mark across restarts, configure slewing.
- **"Are IDs strictly increasing?"** Per generator yes; across generators only roughly, within clock skew.
- **"How many IDs per second can it produce?"** Compute it from the sequence bits; then point out it is far above need.
- **"How would you support multiple regions?"** Encode region in the worker field and size bits accordingly; ordering across regions is rougher.

**Strong signals:** comparing options before choosing; computing lifetime and capacity from bits; treating the restart case and duplicate worker IDs as the real risks. **Mistakes that cost candidates:** proposing a central counter service without addressing its throughput and availability; ignoring clocks entirely; claiming global strict ordering.

```quiz
Q: Estimate the lifetime. A layout uses 40 bits for a timestamp counted in units of 10 milliseconds since a custom epoch. Roughly how long until the timestamp field overflows?
- [ ] About 35 years
- [ ] About 70 years
- [x] About 350 years
- [ ] About 3,500 years
> 2⁴⁰ ≈ 1.1 × 10¹² units of 10 ms is 1.1 × 10¹⁰ seconds. A year has about 3.16 × 10⁷ seconds, so the lifetime is about 1.1 × 10¹⁰ / 3.16 × 10⁷ ≈ 348 years. 35 years is what 40 bits of 1 ms would give, and 70 years is the classic 41 bits of 1 ms. Coarser time units buy lifetime at the cost of fewer IDs per time unit per worker.
```

## Practice

### Easy: pick an ID scheme

Choose an ID scheme for each and give the main reason: (a) a mobile note-taking app that creates notes offline and syncs later; (b) a single PostgreSQL database for a small business's invoices, where accountants want consecutive invoice numbers; (c) a chat service writing 500,000 messages per second into a sharded database, where messages are paginated by time.

> [!HINT] Hint
> Ask who creates the ID and when, and what the ID must be used for afterwards.

**Solution.** (a) UUIDv7 (or v4) generated on the device: no server is reachable when the note is created, and 122 random bits make collisions negligible across millions of devices; v7 adds time order for sync. (b) A database sequence: one database, modest rate, and humans want consecutive numbers; be aware that sequences can still have gaps after rolled-back transactions, so legally gap-free invoice numbers need a separate counter updated inside the invoice transaction. (c) Snowflake-style 64-bit IDs: high throughput, compact index keys on a large table, and time ordering doubles as the pagination cursor.

### Medium: design the layout

A logistics company needs 64-bit IDs for 75 years from 2025, for up to 20,000 concurrent generator processes, each producing at most 20,000 IDs per second. Design the bit layout and check every requirement.

> [!HINT] Hint
> Compute the minimum bits for workers first, then the timestamp bits needed for 75 years at different time units, and give what is left to the sequence.

**Solution.**

1. **Workers:** 20,000 needs 15 bits (32,768), leaving headroom of about 1.6×.
2. **Timestamp at 1 ms:** 75 years ≈ 2.37 × 10¹² ms, which needs 42 bits (2⁴² ≈ 4.4 × 10¹² ms ≈ 139 years). That leaves 63 − 42 − 15 = 6 sequence bits = 64 per ms = 64,000 per second per worker, above the 20,000 needed. This works: **1 sign + 42 time (ms) + 15 worker + 6 sequence**.
3. **Alternative at 10 ms:** 75 years ≈ 2.37 × 10¹¹ units, needing 38 bits (2³⁸ ≈ 2.7 × 10¹¹, about 87 years). 63 − 38 − 15 = 10 sequence bits = 1,024 per 10 ms = 102,400 per second per worker. More per-worker headroom, coarser time ordering (10 ms).
4. Either is acceptable; the 10 ms layout has more headroom per worker and still lasts beyond 75 years, while the 1 ms layout gives finer ordering. Pick based on whether millisecond ordering matters (for example, for pagination of rapid events).

### Hard: survive a region failover

A service generates Snowflake-style IDs in two regions. Worker IDs 0-511 belong to region A and 512-1023 to region B, leased from a per-region etcd cluster. During a disaster drill, region A is evacuated and its traffic moves to region B, which must double its fleet within minutes. Region B's worker range is already 70% used. Later, region A comes back. Identify every way this could produce duplicates or failures, and design the fixes.

> [!HINT] Hint
> Think about worker-ID exhaustion in B, what happens to A's leases while A is isolated, clock differences between regions, and the processes in A that might still be running.

**Solution.**

1. **Exhaustion in B.** B needs about 2 × 358 = 716 workers, but owns only 512 IDs. Fix: do not split the worker space statically in half; give each region a region bit or two plus enough worker bits (for example 2 region bits + 12 worker bits per region), and size each region's range for the case of absorbing the other region's traffic.
2. **Borrowing A's range.** A tempting fix is to let B use A's free IDs. Unsafe: processes in A may still be running and holding those IDs (an evacuated region is often isolated, not dead), and B's etcd cannot see A's leases. Fix: never lend worker IDs across lease domains; if borrowing is necessary, have a single global lease authority, or wait for A's leases to expire plus a safety margin, with A's generators configured to stop when they cannot renew.
3. **A's generators during isolation.** If A's processes keep running while isolated from their own etcd, they stop when their lease expires (if they check, as described earlier). If A's etcd is reachable within A, they continue, which is fine because their IDs are A-scoped.
4. **Clock differences.** The region field keeps IDs unique regardless of clocks, but ordering across regions depends on clock agreement; accept it and document it.
5. **Region A returns.** Its processes start with fresh leases from A's etcd. Each lease record stores the last timestamp used for that worker ID, so any process that takes over an ID waits until its clock passes the previous holder's high-water mark.
6. **Monitoring.** Alert on worker-ID utilisation per region above 60%, on lease acquisition failures, and on any duplicate-key error.

## Quick revision {#quick-revision}

- Goal: unique, compact (64-bit), roughly time-ordered IDs generated locally at high rate, with no per-ID coordination.
- UUIDv4: 122 random bits, no coordination, 128-bit, random order hurts B-tree indexes. UUIDv7 (RFC 9562): 48-bit ms timestamp first, time-ordered, still 128-bit.
- Birthday bound: collision probability ≈ n² / 2^(b+1); 64 random bits are not enough for billions of IDs.
- DB sequences: strict order, but a round trip per ID and a single point of failure; interleaved sequences and range allocation reduce the cost.
- Snowflake: 1 sign + 41 ms timestamp (69.7 years from a custom epoch) + 10 worker (1,024) + 12 sequence (4,096 per ms per worker). Timestamp in high bits makes IDs k-sorted.
- Layout design: lifetime from timestamp bits and unit; workers from fleet size with deploy headroom; sequence from peak per-worker rate.
- Thread safety: update `lastMs` and `seq` together under a lock or one CAS.
- Clocks step backwards (NTP steps, VM pauses, manual changes, leap seconds). Policies: wait for small steps, refuse and alert for large, or logical clock that borrows future ms.
- Restarts forget `lastMs`: persist a high-water mark, or store it with the worker-ID lease.
- Worker IDs: lease them from a database or coordination service; a paused process must stop when its lease may have expired.
- Send 64-bit IDs as strings in JSON; never treat IDs as secrets.

## Key takeaways {#key-takeaways}

- The choice among UUIDs, sequences and Snowflake-style IDs is about size, ordering and where coordination happens; UUIDv7 is the simplest answer when 128 bits are acceptable.
- A Snowflake ID is unique because no two generators share a worker ID and no generator reuses a timestamp-sequence pair; every failure mode breaks one of those two promises.
- Design the bit layout from requirements: lifetime, fleet size with headroom, and peak per-worker rate, and never change it after launch.
- Clocks do go backwards; handle small steps by waiting, large ones by refusing and alerting, and restarts with a persisted high-water mark.
- Lease worker IDs instead of configuring them, and make generators stop when their lease cannot be confirmed.
- Time-ordered IDs keep database indexes efficient; random IDs scatter inserts across the index.
