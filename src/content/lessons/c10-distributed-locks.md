---
summary: How to make several processes take turns on a shared resource using Redis — the SET NX EX lock and its token-checked release, what Redlock does and why it is debated, why every lease-based lock needs fencing tokens for correctness, and how to reserve inventory without overselling.
difficulty: advanced
minutes: 60
objectives:
  - Implement a Redis lock with SET NX PX and a Lua release that checks the owner token
  - Explain why a lock with a TTL can be held by two clients at once and how fencing tokens prevent damage
  - Compare single-instance locks, Redlock, ZooKeeper or etcd, and database locks for efficiency versus correctness
  - Design an inventory reservation flow in Redis that cannot oversell and releases abandoned holds
  - Decide when a lock is the wrong tool and an atomic operation or conditional write is better
---

## Introduction

Inside one Java process, `synchronized` or a `ReentrantLock` makes threads take turns. But a modern service runs as many processes on many machines. A nightly billing job is scheduled on all six pods, and each pod's scheduler fires at 02:00. Two pods receive the same "process order 123" message after a redelivery. Two checkout requests for the last concert ticket arrive at different pods in the same millisecond. A JVM lock cannot help, because the processes share no memory.

A **distributed lock** gives mutual exclusion across processes by storing the lock in a system they all reach — Redis, ZooKeeper, etcd or a relational database. Whoever creates the lock entry first holds it; the others wait, retry later or skip the work.

There are two very different reasons to want one, and the distinction runs through this whole lesson:

- **Efficiency** — the lock avoids doing the same work twice. If it occasionally fails and two pods both send the nightly report, someone gets a duplicate email. Annoying, not catastrophic.
- **Correctness** — the lock protects an invariant. If it fails, money is charged twice or stock goes negative.

Redis locks are excellent for the first and need extra protection for the second, because any lock that expires on a timer can, in rare cases, be held by two clients at once. This lesson builds the standard Redis lock, shows exactly how it can fail, and then shows the techniques — fencing tokens and atomic conditional writes — that keep data correct anyway.

## Before you start

- **Redis strings and expiry** — `SET`, `GET`, `DEL`, TTLs. See [[c10-strings]] and [[c10-ttl]].
- **Lua scripting** — scripts run atomically on the server. See [[c10-lua-scripting]].
- **Race conditions and mutual exclusion in one JVM** — what a lock is for. See [[c3-race-conditions]].
- **Replication** — Redis replicas copy the primary asynchronously. See [[c10-replication]].

## The intuition

A shared meeting room has a booking sign on the door. You write your name on it and the time your booking ends. Others see the sign and wait. If you fall asleep inside, the booking still ends at the written time and the next person can come in — the room is never stuck forever.

That expiry is what makes the scheme safe against crashed holders, and also what makes it unsafe in another way. If you wake up after your time has ended, you may carry on as if the room were yours, while someone else is already using it. Nothing on the sign can stop you; you are not looking at it. The only protection is for the room itself to check: "your booking number is 33, but booking 34 has already started — you cannot use the projector". That check by the resource is a **fencing token**.

## SET NX EX Lock Pattern {#c10-setnx-lock}

The standard single-instance Redis lock is one command:

```text title="redis-cli"
127.0.0.1:6379> SET lock:invoice-job 3f9c-a1 NX PX 30000
OK
127.0.0.1:6379> SET lock:invoice-job 77b2-e4 NX PX 30000
(nil)
127.0.0.1:6379> PTTL lock:invoice-job
(integer) 28411
```

Each option has a job:

- **`NX`** — set only if the key does not exist. The first client gets `OK`; everyone else gets `nil`. Because Redis executes one command at a time, exactly one client can win.
- **`PX 30000`** (or `EX 30` in seconds) — the key expires after 30 seconds. This is the **lease**: if the holder crashes, the lock frees itself instead of blocking everyone forever.
- **The value** — a random token unique to this acquisition (a UUID is typical). It identifies the owner, which matters for release.

Before Redis 2.6.12 this needed two commands, `SETNX key value` then `EXPIRE key 30`, and a crash between them left a lock with no expiry that nobody could ever acquire again. `SET ... NX PX` does both atomically; there is no reason to use the old pair today.

### Releasing safely

The obvious release, `DEL lock:invoice-job`, has a bug. Suppose client A's work takes longer than 30 seconds. The lock expires, client B acquires it, and then A finishes and deletes the key — releasing *B's* lock. Now C can acquire it while B is still working. The fix is to delete only if the value is still your token, and to make that check-and-delete atomic with Lua:

```lua title="unlock.lua"
-- KEYS[1] = lock key, ARGV[1] = this client's token
if redis.call('GET', KEYS[1]) == ARGV[1] then
  return redis.call('DEL', KEYS[1])
end
return 0
```

A `GET` from Java followed by a `DEL` would reintroduce the race: the lock could expire and pass to B between the two commands. Inside a script nothing else runs, so the check and the delete see the same state.

In Spring Data Redis, acquisition is `setIfAbsent` with a TTL and release is the script:

```java title="RedisLock.java (fragment, inside a Spring bean)"
public Optional<String> tryLock(String key, Duration ttl) {
    String token = UUID.randomUUID().toString();
    Boolean ok = redis.opsForValue().setIfAbsent(key, token, ttl); // SET NX PX
    return Boolean.TRUE.equals(ok) ? Optional.of(token) : Optional.empty();
}

public boolean unlock(String key, String token) {
    Long n = redis.execute(UNLOCK_SCRIPT, List.of(key), token);
    return n != null && n == 1;  // 0 means the lock had already expired or moved on
}
```

A caller wraps the critical section in `try`/`finally` so the lock is released even when the work throws. If `unlock` returns 0, the lease expired while the work was running; log it, because it means the TTL is too short or something stalled.

### Choosing the TTL and waiting

The TTL must be longer than the work normally takes, with a margin for slow days — but every second of TTL is also a second the resource stays blocked after a holder crashes. For work of unpredictable length, a **watchdog** renews the lease while the holder is alive: a background thread periodically runs a Lua script that extends the TTL only if the value is still its token. Redisson's `RLock` does this by default when no lease time is given, extending to 30 seconds (its `lockWatchdogTimeout`) every 10 seconds. The watchdog makes expiry during normal work rare, but it does not remove it: a process frozen for longer than the TTL stops renewing, which is the situation in [the safety section](#c10-lock-safety).

Clients that do not get the lock either give up (fine for "only one pod should run this job") or retry with a short randomised backoff. Busy-spinning on `SET NX` floods Redis; Redisson instead subscribes to a pub/sub channel and is notified when the lock is released.

### Reentrancy and libraries

The plain pattern is not **reentrant**: if the holder calls code that tries to take the same lock, it deadlocks against itself until the TTL. Redisson implements reentrant locks by storing a hash of owner id to hold count. For scheduled jobs, ShedLock's `@SchedulerLock(name = "invoiceJob", lockAtMostFor = "10m")` wraps the same idea around Spring's `@Scheduled` with Redis, JDBC or other backends, so only one instance runs each job execution.

## Redlock Trade-offs {#c10-redlock}

A lock on a single Redis instance has an obvious weakness: if that instance goes down, nobody can lock; and if it fails over to a replica, the lock may be lost. Replication is asynchronous, so the sequence "A acquires on primary → primary crashes before replicating → replica promoted → B acquires the same lock" gives two holders. **Redlock** is the algorithm proposed by Redis's creator, Salvatore Sanfilippo, to make locks survive node failure without replication.

### The algorithm

Run N independent Redis primaries — typically five, on separate machines, with no replication between them. To acquire:

1. Record the current time.
2. Try `SET key token NX PX ttl` on each of the N instances in turn, with a short per-instance timeout so a dead node does not stall the attempt.
3. The lock is acquired only if it was set on a **majority** (at least 3 of 5) and the total time spent is less than the TTL.
4. The **validity time** is the TTL minus the time spent acquiring, minus an allowance for clock drift. The holder must finish within it.
5. If acquisition failed, release on *all* instances (including ones that seemed to fail — the reply may have been lost).

Release runs the token-checked delete on every instance. Because any two majorities of five overlap in at least one node, two clients cannot both hold a majority at the same time — as long as the assumptions hold.

### The debate

In 2016 Martin Kleppmann published a critique, "How to do distributed locking", and Sanfilippo replied. The disagreement is worth understanding, because it applies to every lease-based lock.

Kleppmann's argument: Redlock's safety depends on timing. It assumes bounded network delay, bounded process pauses and clocks that advance at roughly the right rate. Real systems violate all three: a garbage-collection pause can freeze a JVM for seconds, a packet can sit in a queue, and a clock can jump when NTP corrects it. A clock jump on one node can expire a key early, letting a second client gather a majority. Most importantly, a lock holder can be paused *after* checking that it still holds the lock and *before* writing — and no lock algorithm can prevent that. The only cure is a fencing token checked by the resource, and Redlock does not produce one (the random token is not monotonically increasing). He concluded that Redlock is more complex than needed for efficiency locks, where a single Redis instance is fine, and not safe enough for correctness locks, where a consensus system with fencing (ZooKeeper, etcd) should be used.

Sanfilippo's reply: the clock assumptions are reasonable if operators avoid clock jumps (use slewing, not stepping), and the pause problem affects every lock with auto-release, not Redlock in particular; when the resource can check fencing tokens, you may not need a strong lock at all.

The practical consensus most teams reach:

| Need | Reasonable choice |
|---|---|
| Avoid duplicate work; rare double execution acceptable | Single Redis instance with `SET NX PX` |
| Lock must survive a Redis node failure; still efficiency only | Redlock, or a single instance with acceptance of rare loss on failover |
| Correctness — double holding would corrupt data | Fencing tokens checked by the resource, or a conditional write; coordination via ZooKeeper or etcd if a lock is still wanted |

Redisson once offered `RedissonRedLock` and has since deprecated it. Redlock remains in use, but it is rarely the right answer to "how do I make this lock safe?" — that answer is usually [fencing](#c10-lock-safety).

## Lock Safety, Fencing & TTL {#c10-lock-safety}

**Lock safety** means: at no moment do two clients act as if they both hold the lock. Any lock that expires on its own — Redis with a TTL, Redlock, a ZooKeeper ephemeral node after session timeout — can violate it, because the lock service and the client disagree about time. The service has decided the lease is over; the client, frozen and then resumed, has not noticed.

### How a lease breaks

| Time | Client A | Client B | Lock in Redis |
|---|---|---|---|
| 0 s | acquires, TTL 10 s | | A |
| 1 s | starts a long GC pause | | A |
| 10 s | (paused) | | expired |
| 11 s | (paused) | acquires | B |
| 12 s | (paused) | writes file | B |
| 14 s | resumes, writes file | | B |

A had no chance to notice: it checked the lock before pausing, and the pause happened between its check and its write. Renewal threads do not help, because they were paused too. Network delay can cause the same thing — A's write can be sent at 9 s and arrive at 14 s.

### Fencing tokens

A **fencing token** is a number that increases every time the lock is granted. The holder sends it with every write to the protected resource, and the resource **rejects any write whose token is lower than the highest it has already seen**. The resource itself is now the final judge, so a stale holder cannot do damage regardless of how long it was paused.

The program below simulates the timeline above with a fake clock — first with a storage service that ignores tokens, then with one that checks them.

```java title="FencingDemo.java"
import java.util.HashMap;
import java.util.Map;

public class FencingDemo {
    // A fake Redis lock with TTL, driven by a manual clock.
    static long clock = 0;
    static String holder = null;
    static long expiresAt = 0;
    static long nextToken = 33;

    static Long tryLock(String client, long ttl) {
        if (holder != null && clock < expiresAt) return null;   // still held
        holder = client;
        expiresAt = clock + ttl;
        return nextToken++;                                     // fencing token
    }

    // Storage that may or may not check fencing tokens.
    static final Map<String, String> files = new HashMap<>();
    static long highestToken = 0;

    static void write(String who, long token, String data, boolean fenced) {
        if (fenced && token < highestToken) {
            System.out.printf("t=%2d %s write REJECTED (token %d < %d)%n",
                clock, who, token, highestToken);
            return;
        }
        highestToken = Math.max(highestToken, token);
        files.put("report", data);
        System.out.printf("t=%2d %s wrote \"%s\" with token %d%n", clock, who, data, token);
    }

    static void run(boolean fenced) {
        clock = 0; holder = null; nextToken = 33; highestToken = 0; files.clear();
        System.out.println(fenced ? "--- with fencing ---" : "--- without fencing ---");
        Long a = tryLock("A", 10);
        System.out.printf("t=%2d A acquired, token %d%n", clock, a);
        clock = 15;                       // A is paused (GC) past its TTL
        Long b = tryLock("B", 10);
        System.out.printf("t=%2d B acquired, token %d%n", clock, b);
        write("B", b, "B's version", fenced);
        clock = 17;                       // A wakes up, unaware it lost the lock
        write("A", a, "A's stale version", fenced);
        System.out.println("final: " + files.get("report"));
    }

    public static void main(String[] args) {
        run(false);
        run(true);
    }
}
```

```output
--- without fencing ---
t= 0 A acquired, token 33
t=15 B acquired, token 34
t=15 B wrote "B's version" with token 34
t=17 A wrote "A's stale version" with token 33
final: A's stale version
--- with fencing ---
t= 0 A acquired, token 33
t=15 B acquired, token 34
t=15 B wrote "B's version" with token 34
t=17 A write REJECTED (token 33 < 34)
final: B's version
```

Without fencing, A's stale write silently overwrites B's newer one. With fencing, the storage notices that token 33 is older than token 34 and refuses it.

**Where tokens come from.** With Redis, a token can be issued in the same Lua script that acquires the lock — `INCR lock:invoice-job:fence` alongside the `SET NX` — though a failover can still lose recent increments, so the counter is only as durable as the Redis setup. ZooKeeper's znode version or zxid and etcd's revision numbers are monotonic by construction and survive failure, which is why they are recommended for correctness locks. **Where they are checked** matters more: the resource must enforce them. In a SQL database that is a conditional update, `UPDATE report SET body = ?, fence = ? WHERE id = ? AND fence < ?`, which affects zero rows for a stale writer. Many resources (an external email API, a third-party payment gateway) cannot check tokens at all — then the lock alone cannot guarantee correctness, and the work should be made **idempotent** instead, for example by passing an idempotency key the provider de-duplicates on.

### Getting the TTL right

Short TTLs recover quickly from crashes but expire more often under normal slowness; long TTLs are safer during work but block longer after a crash. Measure the work's p99 duration, set the TTL to several times that, use a watchdog for long or variable work, and have the holder check the remaining validity before each significant step. None of these remove the need for fencing when correctness is at stake — they only make expiry rarer.

> [!IMPORTANT] Locks reduce collisions; the resource guarantees correctness
> A lease-based lock can only ever make simultaneous access unlikely. If simultaneous access would corrupt data, the write itself must reject stale or conflicting changes — with a fencing token, a version column, a unique constraint or an atomic conditional operation.

## Real-Time Inventory Reservation {#c10-inventory-reservation}

**Inventory reservation** is the problem of holding stock for a customer between "add to basket" or "start checkout" and payment, without selling more units than exist. A flash sale with 100 units and 50,000 buyers in the first minute is the hard case: every request touches the same counter, the database would collapse under row-lock contention, and an oversell means refunds and angry customers.

The natural first design — take a distributed lock on the product, read stock, decrement, release — works but serialises every buyer through a lock round trip and inherits all the lease problems above. Redis offers something better: make the check-and-decrement itself one atomic operation, so no lock is needed.

### Atomic decrement with a floor

`DECRBY stock:sku-42 2` is atomic, but it happily goes negative. Checking the result and adding back (`if result < 0 then INCRBY`) briefly exposes a negative value to other clients and can mis-reject them. A Lua script checks before it decrements:

```lua title="reserve.lua"
-- KEYS[1] = stock counter, KEYS[2] = reservation hash
-- ARGV[1] = quantity, ARGV[2] = reservation id, ARGV[3] = expiry (epoch seconds)
local qty = tonumber(ARGV[1])
local stock = tonumber(redis.call('GET', KEYS[1]) or '0')
if stock < qty then
  return -1                                   -- not enough stock
end
redis.call('DECRBY', KEYS[1], qty)
redis.call('HSET', KEYS[2], ARGV[2], qty .. ':' .. ARGV[3])
return stock - qty                            -- remaining
```

Because the script is atomic, 50,000 concurrent calls are applied one after another, and once the counter reaches zero every further call returns -1. Both keys should share a hash tag, such as `stock:{sku-42}` and `holds:{sku-42}`, so they live in the same Redis Cluster slot and can be used in one script.

### Expiring abandoned holds

Customers abandon checkouts, so each hold needs an expiry that returns its units. Giving each reservation its own key with a TTL looks tempting, but Redis does not tell you reliably when a key expires: **keyspace notifications** are fire-and-forget pub/sub messages, sent when Redis actually deletes the key (which may be later than the TTL), and lost if no subscriber is connected at that moment. A robust design keeps holds in a sorted set scored by expiry time, `ZADD holds-exp:{sku-42} 1700000600 res-81`, and a sweeper job periodically runs a script that finds entries with a score below now (`ZRANGE ... BYSCORE -inf <now>` in Redis 6.2+, or `ZRANGEBYSCORE`), adds their quantities back to the stock counter and removes them — all atomically, so a payment confirmation and an expiry cannot both process the same hold. Confirming payment runs the matching script: remove the hold if it still exists, and fail the confirmation if it has already expired and been returned.

```mermaid title="Reservation lifecycle"
stateDiagram-v2
  [*] --> Held: reserve.lua succeeds
  Held --> Confirmed: payment succeeds, hold removed
  Held --> Released: expiry sweeper returns units
  Held --> Released: customer cancels
  Confirmed --> [*]
  Released --> [*]
```

### Redis and the database

Redis is fast but, with default persistence settings, can lose the last second or so of writes on a crash, and a failover can lose recent writes to the replica. So Redis is usually the **admission gate**, not the system of record. The database still holds the authoritative stock, and the order is committed there with a conditional write such as `UPDATE inventory SET available = available - ? WHERE sku = ? AND available >= ?`, which fails if stock has run out. Redis absorbs the stampede and turns away the 49,900 buyers who cannot possibly get a unit; the database confirms the 100 who can, with its own guarantee against overselling. Stock in Redis is loaded from the database at the start of the sale and reconciled afterwards.

For ordinary traffic levels, the database alone — a conditional update or `SELECT ... FOR UPDATE` in a short transaction — is simpler and entirely adequate. Redis reservation earns its complexity when contention on a few hot rows is the bottleneck.

## How it works internally

Every pattern in this lesson relies on one property: Redis executes commands and scripts one at a time, so `SET NX`, the unlock script, `INCR` for fencing tokens and the reservation script each see and change state without interleaving (see [[c10-single-threaded-event-loop]]). Expiry is enforced two ways: a key past its TTL is deleted when accessed, and a background cycle samples keys with TTLs and deletes expired ones. Either way, a client never sees an expired key's value, so `SET NX` succeeds the moment a lease is over — even if the key has not yet been physically removed.

What Redis does not provide is agreement across failures. A single primary with replicas acknowledges a write before replicas have it, so a failover can roll back a lock or a decrement. `WAIT` can block until replicas acknowledge, which narrows but does not close the gap, because a replica that acknowledged may still not be the one promoted. Systems that need locks to survive failures without loss use consensus (Raft in etcd, ZAB in ZooKeeper), at the cost of higher latency per operation.

## In real systems

Most production uses of Redis locks are efficiency locks: ShedLock or Redisson around scheduled jobs, de-duplicating message handlers, preventing two workers from rebuilding the same cache entry (see [[c10-stampede]]). Correctness concerns are pushed into the data layer with idempotency keys, unique constraints and version columns. Kubernetes leader election uses leases in the API server (backed by etcd), and many teams use etcd or ZooKeeper directly for leader election and correctness locks. PostgreSQL advisory locks (`pg_try_advisory_lock`) are a good choice when the protected work is in the same database, because they are released automatically when the session ends and need no extra infrastructure.

## Trade-offs and alternatives

| Mechanism | Strengths | Weaknesses |
|---|---|---|
| Redis `SET NX PX` | fast, simple, widely supported | lost on failover; no built-in fencing |
| Redlock | survives minority node failure | timing assumptions; five nodes; no fencing |
| ZooKeeper / etcd | consensus; monotonic tokens; session-based release | more infrastructure; higher latency |
| Database lock or advisory lock | transactional with the data | adds load to the database; per-database scope |
| No lock: atomic op or conditional write | no lease problems at all | only works when the operation fits one command, script or SQL statement |

The last row is often the best one. Before reaching for a lock, ask whether the protected change can be expressed as one atomic step — an `INCR`, a Lua script, a conditional `UPDATE`, an insert guarded by a unique key.

## Common mistakes

- **`DEL` without checking the token.** A slow holder deletes the next holder's lock. Release with the Lua compare-and-delete.
- **`SETNX` then `EXPIRE`.** A crash between them creates a lock that never expires. Use `SET key token NX PX ttl`.
- **No TTL at all.** A crashed holder blocks everyone indefinitely.
- **Assuming the lock guarantees exclusivity.** A paused holder can outlive its lease. Use fencing or conditional writes when correctness depends on it.
- **A constant token value.** If every client writes `"locked"`, the release check cannot tell owners apart. Use a unique token per acquisition.
- **Spinning on `SET NX`.** Tight retry loops overload Redis. Back off with jitter, or use a library that waits for release notifications.
- **Locking for inventory.** Serialising buyers through a lock is slower and less safe than an atomic Lua decrement plus a conditional database write.

## Interview perspective

Interviewers use distributed locks to probe whether a candidate understands failure. Expect "implement a Redis lock" (`SET NX PX` with a unique token, Lua release, TTL chosen from work duration), followed by "what if the holder pauses longer than the TTL?" The strong answer: two holders are then possible, no lock algorithm can prevent it, and the protected resource must reject stale writes using fencing tokens or a version check. Being able to summarise the Redlock debate in two sentences, and to say when a single instance is enough, signals maturity. For inventory, a good answer avoids locks entirely: atomic Lua decrement in Redis as the gate, a conditional `UPDATE` in the database as the guarantee, and a sweeper that releases expired holds.

```quiz
Q: Why must a Redis lock be released with a Lua script that compares the value before deleting, instead of a plain `DEL`?
- [ ] `DEL` does not work on keys with a TTL
- [x] The lock may have expired and been acquired by another client, whose lock a plain `DEL` would remove
- [ ] Lua scripts are faster than `DEL`
> If the holder's work outlasts the TTL, another client can acquire the lock. A plain `DEL` would release that client's lock. Comparing the stored token with your own and deleting only on a match, atomically in one script, prevents it; a separate `GET` then `DEL` would race.
```

```quiz
Q: Client A holds a lock, pauses for 20 seconds in garbage collection, and the 10-second TTL expires. Client B acquires the lock. What reliably prevents A's late write from corrupting data?
- [ ] A watchdog thread that renews A's lease
- [ ] Using Redlock with five nodes instead of one
- [x] The storage rejecting writes whose fencing token is lower than one it has already seen
> The watchdog was paused along with A, and Redlock has the same expiry problem. Only a check at the resource itself can tell that A's token (33) is older than B's (34) and refuse the write, however long A was paused.
```

```quiz
Q: In a flash sale, why is a Lua script that checks stock and then decrements preferred over `DECRBY` followed by an `INCRBY` correction when the result goes negative?
- [ ] `DECRBY` cannot decrement by more than 1
- [x] The correction leaves a window where other clients see a negative count, and the check-then-decrement script never lets stock drop below zero
- [ ] Lua scripts are persisted to disk and `DECRBY` is not
> Between the over-decrement and the correction, other requests observe a negative counter and may be wrongly rejected or mis-counted. A script that checks `stock >= qty` before decrementing does the whole decision atomically, so the counter never goes below zero.
```

## Practice

1. Extend `FencingDemo` so the lock itself is a `Map<String, Long>` of key to expiry and supports several lock names. Add a third client C that acquires after B's lease expires, and confirm that both A's and B's late writes are rejected.
2. Write a Lua `extend.lua` script for a watchdog: given a key, token and new TTL in milliseconds, extend the TTL only if the value matches, and return 1 or 0.
3. A nightly job sends invoices through a third-party email API that cannot check fencing tokens. Design it so a double run never sends a duplicate invoice.
4. Write the `confirm.lua` and sweeper scripts for the reservation design: confirmation removes the hold and fails if it is gone; the sweeper returns expired holds' units to stock.
5. Explain, with a timeline, how a Redis primary failover can let two clients hold the same `SET NX` lock.

## Quick revision {#quick-revision}

- Distributed lock = mutual exclusion across processes via a shared store; for efficiency (avoid duplicate work) or correctness (protect an invariant).
- Acquire: `SET key uniqueToken NX PX ttl` — atomic create-if-absent with a lease; never `SETNX` + `EXPIRE`.
- Release: Lua compare-token-then-`DEL`; plain `DEL` can free another client's lock.
- TTL: longer than p99 work; watchdog renewal (Redisson: 30 s, renewed every 10 s) for variable work.
- Not reentrant by default; Redisson uses an owner/count hash; ShedLock for `@Scheduled` jobs.
- Single-instance locks can be lost on failover (asynchronous replication).
- Redlock: N=5 independent primaries, majority within validity time; depends on timing assumptions; no fencing; debated (Kleppmann vs Sanfilippo, 2016).
- Any lease can be held by two clients after a pause or delay; fencing tokens (monotonic, checked by the resource) fix it.
- Token sources: Redis `INCR` (lossy on failover), ZooKeeper zxid, etcd revision; check with conditional writes.
- Inventory: Lua check-and-decrement (never negative), holds in a sorted set by expiry, sweeper returns units, database conditional `UPDATE` as the final guarantee.
- Keyspace notifications are not reliable for expiry-driven business logic.

## Key takeaways {#key-takeaways}

- `SET NX PX` with a unique token and a Lua release is the correct Redis lock; anything simpler has a known bug.
- A lock with a lease can make concurrent access rare, never impossible; process pauses and delays defeat every lock algorithm.
- When correctness matters, make the resource reject stale writers with fencing tokens, versions or conditional updates.
- Redlock addresses node failure, not pauses; for efficiency locks a single instance is usually enough, and for correctness locks consensus plus fencing is the safer path.
- Many "lock" problems, inventory included, are better solved by one atomic operation than by a lock around several.
