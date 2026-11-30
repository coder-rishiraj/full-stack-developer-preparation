---
summary: Redis gives you three tools for running several commands as a unit - MULTI/EXEC transactions with WATCH, pipelining, and Lua scripts. You will learn exactly what each one guarantees (and what it does not), how they differ from database transactions, and how to update several keys atomically, including in Redis Cluster.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what MULTI/EXEC guarantees and why Redis transactions have no rollback
  - Implement an optimistic check-and-set with WATCH and a retry loop
  - Calculate the round-trip savings of pipelining and explain why a pipeline is not atomic
  - Write a Lua script that reads, decides and writes atomically, and load it with EVALSHA
  - Choose between MULTI/EXEC, Lua and native multi-key commands for a multi-key update, including in Redis Cluster
---

## Introduction

Most Redis commands do one thing to one key, and each is **atomic**: no other client's command runs in the middle of it. `INCR counter` cannot be interrupted halfway, because Redis executes commands one at a time on a single thread (see [[c10-single-threaded-event-loop]]).

Real operations rarely fit in one command. Moving 50 credits from Alice to Bob is two writes. Reserving the last ticket is a read, a decision and a write. Recording a page view might touch a counter, a sorted set and a HyperLogLog. Between any two of your commands, another client's commands can run, and that gap is where race conditions live.

Redis offers three tools for that gap, and they solve different problems:

- **MULTI / EXEC** queues commands and runs them back to back, with nothing interleaved. **WATCH** adds an optimistic check: the transaction runs only if certain keys have not changed since you read them.
- **Pipelining** sends many commands without waiting for each reply. It is about *speed*, not atomicity.
- **Lua scripting** runs a small program inside the server. The whole script is atomic and can read, branch and write.

This lesson teaches each tool, what it really guarantees, and how to use them for the common case of updating several keys as one unit.

## Before you start

- **Redis basics and data types** — strings, hashes, sets, sorted sets and the commands on them. See [[c10-redis-foundations]] and [[c10-data-structures]].
- **The single-threaded model** — why each command is atomic. See [[c10-single-threaded-event-loop]].
- **Database transactions and ACID** — useful for contrast; Redis transactions are much weaker. See [[c7-transactions]] and [[c7-acid]].
- **Optimistic locking** — the version-check-and-retry idea that WATCH implements. See [[c8-optimistic-locking]].

## The intuition

Imagine a bank teller (the Redis server) serving a queue of customers (clients), one request at a time. Each request is handled completely before the next.

- **MULTI/EXEC** is handing the teller a sealed envelope of instructions. The teller opens it and carries out every instruction before serving anyone else. But the instructions were written before the envelope was opened, so they cannot say "if the balance is enough, then…" based on what the teller sees.
- **WATCH** is adding a note: "if anyone touched account 42 since I last looked, tear this envelope up." You then look again and write a new envelope.
- **Pipelining** is handing over ten separate slips at once instead of walking back to the end of the queue after each one. You save the walking, but other customers can still be served between your slips.
- **A Lua script** is giving the teller a short procedure to follow, including decisions ("if the balance is under 50, refuse"). The teller follows it without serving anyone else.

The analogy breaks in one place: a real teller would undo a half-finished envelope if one instruction failed. Redis does not, as the next section shows.

## MULTI / EXEC & WATCH {#c10-multi-exec}

A **Redis transaction** is a group of commands that the server runs one after another, with no other client's commands in between. You start it with `MULTI`, send commands, and finish with `EXEC`. Between `MULTI` and `EXEC`, the server does not run your commands; it **queues** them and replies `QUEUED` to each. `EXEC` then runs the whole queue and returns an array with one reply per command.

```text title="redis-cli session"
127.0.0.1:6379> SET alice 100
OK
127.0.0.1:6379> SET bob 20
OK
127.0.0.1:6379> MULTI
OK
127.0.0.1:6379(TX)> DECRBY alice 50
QUEUED
127.0.0.1:6379(TX)> INCRBY bob 50
QUEUED
127.0.0.1:6379(TX)> EXEC
1) (integer) 50
2) (integer) 70
```

Because Redis executes commands on one thread, running the queue back to back is enough to make it **isolated**: no other client can observe Alice debited but Bob not yet credited. `DISCARD` instead of `EXEC` throws the queue away.

### What a Redis transaction does not do

Developers who know SQL transactions expect two more properties. Redis provides neither.

**There is no rollback.** Errors come in two kinds. If a command is rejected while it is being queued (a wrong number of arguments, an unknown command), the server remembers it and refuses the whole transaction at `EXEC` with an `EXECABORT` error, so nothing runs (Redis 2.6.5 and later). But if a command is accepted for queuing and fails *when it executes* — for example `INCR` on a key that holds a list — Redis reports the error in that command's slot of the reply array and **still runs every other command**.

```text title="A runtime error does not stop the rest"
127.0.0.1:6379> MULTI
OK
127.0.0.1:6379(TX)> SET a 1
QUEUED
127.0.0.1:6379(TX)> LPUSH a x
QUEUED
127.0.0.1:6379(TX)> SET b 2
QUEUED
127.0.0.1:6379(TX)> EXEC
1) OK
2) (error) WRONGTYPE Operation against a key holding the wrong kind of value
3) OK
```

The Redis documentation justifies this: runtime errors in Redis are programming errors (the wrong type for a key), which should be caught in development, and leaving out rollback keeps the server simple and fast. The practical rule is that your application must check every element of the `EXEC` reply.

**You cannot read inside a transaction.** Every command's reply arrives only at `EXEC`, so you cannot write "decrement stock only if it is positive" with `MULTI` alone: by the time you see the stock value, the transaction has already run.

### WATCH: optimistic check-and-set

`WATCH` fills that second gap. It marks keys before `MULTI`; if *any* watched key is modified by another client (or expires, in Redis 6.0.9 and later) before your `EXEC`, the transaction is not run and `EXEC` returns a **null reply** (`(nil)`). This is **optimistic concurrency control**, the same idea as a version column in JPA: read without locking, then commit only if nothing changed, otherwise retry.

The pattern is always the same five steps:

1. `WATCH stock`
2. `GET stock` and decide in your application code.
3. `MULTI`
4. Queue the writes, e.g. `DECR stock`.
5. `EXEC`. A null reply means someone else got in first: go back to step 1.

`EXEC`, `DISCARD` and `UNWATCH` all clear the watch list, so each attempt starts fresh. If you decide after step 2 not to write at all, call `UNWATCH` so the connection does not carry stale watches.

The following program models a server with two clients racing to buy the last item. Each write bumps a per-key version, and `exec()` refuses to run if a watched version has moved, which is the check Redis performs.

```java title="WatchDemo.java"
import java.util.*;

public class WatchDemo {
    // A toy single-threaded "server": every write bumps the key's version,
    // which is how WATCH detects that someone else touched the key.
    static Map<String, Integer> data = new HashMap<>();
    static Map<String, Long> version = new HashMap<>();

    static void set(String k, int v) {
        data.put(k, v);
        version.merge(k, 1L, Long::sum);
    }

    static class Client {
        final String name;
        Map<String, Long> watched = new HashMap<>();
        List<Runnable> queued = new ArrayList<>();
        Client(String name) { this.name = name; }

        void watch(String k) { watched.put(k, version.getOrDefault(k, 0L)); }
        void queue(Runnable cmd) { queued.add(cmd); }

        // EXEC: run every queued command, or none if a watched key changed.
        boolean exec() {
            boolean ok = watched.entrySet().stream().allMatch(
                e -> version.getOrDefault(e.getKey(), 0L).equals(e.getValue()));
            if (ok) queued.forEach(Runnable::run);
            System.out.println(name + " EXEC -> " + (ok ? "committed" : "nil (aborted)"));
            watched.clear();
            queued.clear();
            return ok;
        }
    }

    public static void main(String[] args) {
        set("stock", 1);
        Client a = new Client("A"), b = new Client("B");

        a.watch("stock");
        int seenByA = data.get("stock");
        b.watch("stock");
        int seenByB = data.get("stock");

        if (seenByA > 0) a.queue(() -> set("stock", seenByA - 1));
        if (seenByB > 0) b.queue(() -> set("stock", seenByB - 1));

        a.exec();
        boolean bOk = b.exec();
        System.out.println("stock = " + data.get("stock"));

        if (!bOk) { // B retries from the top with a fresh read
            b.watch("stock");
            int again = data.get("stock");
            System.out.println("B re-reads stock = " + again + ", gives up: sold out");
        }
    }
}
```

```output
A EXEC -> committed
B EXEC -> nil (aborted)
stock = 0
B re-reads stock = 0, gives up: sold out
```

Both clients read `stock = 1` and both decide to buy. Without `WATCH`, both writes would run and the stock would be sold twice (or set to 0 twice, hiding the second sale). With it, A's write bumps the version, B's `EXEC` sees the change and does nothing, and B's retry reads the true value and stops. Nothing was locked: B did not wait for A, it only lost the race and retried.

**When WATCH works badly.** Under heavy contention on one key, most attempts abort and clients spin through retries, each costing several round trips. Cap the retries, and if a key is very hot, use a Lua script instead (next sections), which never aborts.

With Spring Data Redis, a transaction must run on one connection, so it is written inside a `SessionCallback`: call `operations.watch(key)`, read, `operations.multi()`, queue writes, then `operations.exec()`, which returns an empty list when the transaction was aborted. In Redis Cluster, every key in a transaction, including watched keys, must be in the same hash slot.

## Pipelining {#c10-pipelining}

**Pipelining** means sending several commands to Redis without waiting for the reply to each one, then reading all the replies. It solves a performance problem, not a correctness one.

Every command over a network costs a **round-trip time (RTT)**: the request travels to the server, the server executes it (typically microseconds), and the reply travels back. Inside one data centre an RTT is often 0.2–1 ms; across regions it can be 50 ms or more. The command itself is a tiny fraction of that.

Consider loading 10,000 keys with one `SET` each over a 0.5 ms RTT:

| Approach | Round trips | Network wait |
|---|---|---|
| One command, wait, next command | 10,000 | 10,000 × 0.5 ms = 5 s |
| Pipeline in batches of 1,000 | 10 | 10 × 0.5 ms = 5 ms, plus transfer time |

The server does the same 10,000 writes in both cases. What disappears is the waiting. Pipelining also reduces CPU on both sides, because many commands are read and written with one system call instead of one each; the Redis documentation notes that this effect alone can raise throughput several times even on a loopback connection.

```mermaid title="Sequential requests versus a pipeline"
sequenceDiagram
  participant C as Client
  participant R as Redis
  C->>R: SET k1
  R-->>C: OK
  C->>R: SET k2
  R-->>C: OK
  Note over C,R: pipelined
  C->>R: SET k3, SET k4, SET k5
  R-->>C: OK, OK, OK
```

### What pipelining does not guarantee

A pipeline is **not atomic**. The server reads your commands off the socket and executes them in order, but other clients' commands can run between any two of them. If you need "all or nothing interleaved", wrap the commands in `MULTI`/`EXEC` (which can itself be pipelined, so the whole transaction costs one round trip) or use a Lua script.

A pipeline is also not a way to make one command depend on another's result. You send everything before you see any reply.

The server must buffer all replies until the client reads them, so an enormous pipeline consumes server memory. Send batches of a few hundred to a few thousand commands and read each batch's replies before sending the next.

### Pipelining from Java

With Spring Data Redis, `executePipelined` runs a callback, sends everything it issues as one pipeline, and returns the replies as a list:

```java title="Fragment: Spring Data Redis pipeline"
List<Object> replies = redisTemplate.executePipelined(
    (RedisCallback<Object>) connection -> {
        for (int i = 0; i < 1000; i++) {
            connection.stringCommands().set(
                ("user:" + i).getBytes(), ("v" + i).getBytes());
        }
        return null; // must return null; the replies come back from executePipelined
    });
```

Jedis exposes a `Pipeline` object (`jedis.pipelined()`, queue commands, then `sync()`). Lettuce is asynchronous by design: commands issued through its async API are written without waiting for replies, so many concurrent requests on one connection are already pipelined; for bulk loads you can also turn off auto-flushing and flush once per batch.

## Lua Scripting {#c10-lua-scripting}

A **Lua script** in Redis is a small program, written in the Lua language, that the server runs on its own thread. While it runs, no other command executes, so the whole script is atomic, and unlike `MULTI`/`EXEC` it can read values, branch on them and then write. It is the tool for "read, decide, write" without races and without retries.

You run a script with `EVAL`, passing the script, the number of keys, the key names, and any other arguments. Inside the script, keys arrive in the table `KEYS` and other arguments in `ARGV` (both indexed from 1), and `redis.call` runs a Redis command.

```text title="Decrement stock only if available"
EVAL "local s = tonumber(redis.call('GET', KEYS[1]) or '0')
      if s >= tonumber(ARGV[1]) then
        return redis.call('DECRBY', KEYS[1], ARGV[1])
      end
      return -1" 1 stock:42 3
```

If `stock:42` holds 10, the reply is `7`. If it holds 2, the reply is `-1` and nothing changed. No other client can change the stock between the `GET` and the `DECRBY`, because nothing else runs while the script runs.

### KEYS versus ARGV

Pass every key the script touches in `KEYS`, never build key names inside the script from `ARGV`. Redis uses the declared keys to route the call in Redis Cluster and to check that they all live in the same slot; a script that touches undeclared keys may work on a single server and break in a cluster.

### Loading scripts once: EVALSHA

Sending the script text with every call wastes bandwidth. `SCRIPT LOAD` caches a script on the server and returns its SHA-1 digest; `EVALSHA <sha> numkeys …` then runs it by digest. If the server has lost its script cache (after a restart or failover), `EVALSHA` returns a `NOSCRIPT` error and the client should fall back to `EVAL`, which caches it again. Spring's `DefaultRedisScript` and most clients do this fallback automatically.

Redis 7.0 added **functions** (`FUNCTION LOAD`, `FCALL`): named Lua libraries that are stored with the dataset, persisted and replicated, instead of living only in a volatile cache. For new code on Redis 7, functions are the cleaner way to ship server-side logic; `EVAL` remains fully supported.

### Errors and rollback

`redis.call` raises a Lua error if the command fails, which stops the script and returns the error to the client. `redis.pcall` instead returns the error as a value so the script can handle it. Either way, **writes that already happened are not undone**. As with `MULTI`, Redis has no rollback; validate inputs at the top of the script, before the first write.

### Keep scripts short

Because a script blocks the whole server, a slow script is an outage for every client. After a time limit (5 seconds by default, `busy-reply-threshold` in Redis 7, `lua-time-limit` earlier) Redis starts answering other clients with a `BUSY` error. An administrator can then stop a script with `SCRIPT KILL`, but only if it has not written anything yet; once it has written, the only way out is `SHUTDOWN NOSAVE`, which discards changes since the last save. Never loop over an unbounded number of keys in a script.

Redis embeds Lua 5.1. Since Redis 5.0, scripts are replicated by their effects (the write commands they produced) rather than by re-running the script on replicas, so a script may use non-deterministic values such as the current time without breaking replicas.

### Calling a script from Spring

```java title="Fragment: Spring Data Redis script"
DefaultRedisScript<Long> reserve = new DefaultRedisScript<>("""
    local s = tonumber(redis.call('GET', KEYS[1]) or '0')
    if s >= tonumber(ARGV[1]) then
      return redis.call('DECRBY', KEYS[1], ARGV[1])
    end
    return -1
    """, Long.class);

Long left = stringRedisTemplate.execute(reserve, List.of("stock:42"), "3");
```

`execute` uses `EVALSHA` and falls back to `EVAL` on `NOSCRIPT`. Declare the result type: Lua numbers come back as integers, Lua tables as lists, and Lua `nil` or `false` as null.

## Atomic Multi-Key Updates {#c10-atomic-multi-key}

An **atomic multi-key update** changes several keys so that no client ever sees some of the changes without the others, and no concurrent update can slip in between them. Transfers between two balances, moving a job from a "pending" list to a "processing" list, or reserving a seat and recording who holds it are all multi-key updates.

You have four options, in order of preference.

**1. A native multi-key command.** Several commands are atomic across keys by themselves: `MSET` and `MSETNX` (set many strings; `MSETNX` only if none exist), `RENAME`, `SMOVE` (move a member between sets), `LMOVE` (move an element between lists, the basis of reliable queues — see [[c10-job-queues]]), `SINTERSTORE`/`ZUNIONSTORE` and `COPY`. If one of these fits, use it: it is one round trip and cannot be half-applied.

**2. `MULTI`/`EXEC` when the writes do not depend on reads.** Crediting a fixed bonus to two counters, or setting a value and its index together, needs no decision, so a plain transaction is enough.

**3. `WATCH` + `MULTI`/`EXEC` when contention is low** and the logic is easier to keep in Java.

**4. A Lua script when the writes depend on current values**, especially under contention. A transfer that must refuse an overdraft is the classic case:

```text title="transfer.lua — KEYS[1]=from, KEYS[2]=to, ARGV[1]=amount"
local amount = tonumber(ARGV[1])
if not amount or amount <= 0 then
  return redis.error_reply('ERR bad amount')
end
local from = tonumber(redis.call('GET', KEYS[1]) or '0')
if from < amount then
  return 0
end
redis.call('DECRBY', KEYS[1], amount)
redis.call('INCRBY', KEYS[2], amount)
return 1
```

The validation happens before any write, so an error never leaves a half-done transfer. The read, check and both writes run with no interleaving, so two concurrent transfers cannot both spend the same balance.

### Multi-key updates in Redis Cluster

In Redis Cluster, keys are spread over 16,384 **hash slots** on different nodes (see [[c10-cluster]]). A multi-key command, transaction or script can only touch keys in **one slot**; otherwise the server replies with a `CROSSSLOT` error. You control placement with **hash tags**: if a key contains `{...}`, only the part inside the braces is hashed. `{acct:7}:balance` and `{acct:7}:history` always share a slot.

That works when the keys belong to one entity. A transfer between two arbitrary accounts cannot put both in one slot without putting *all* accounts in one slot, which defeats sharding. Real systems then either keep such data on a single (non-cluster) Redis, or record the transfer as an entry in one place and apply it to each side idempotently, accepting brief inconsistency — the same choices databases face for cross-shard transactions (see [[d4-cross-shard-queries]]).

### Durability is a separate question

"Atomic" here means all-or-nothing visibility and no interleaving. It does not mean the update survives a crash. Whether an acknowledged write is on disk depends on persistence settings ([[c10-persistence]]), and whether it survives a failover depends on replication ([[c10-replication]]). If a transfer must never be lost, the source of truth belongs in a database with real transactions, and Redis holds a derived copy.

## How it works internally

When a client sends `MULTI`, the server sets a flag on that connection. Each later command is checked (does it exist, does it have the right number of arguments) and appended to a per-connection queue instead of being executed. Commands that fail this check mark the transaction as dirty.

`WATCH key` adds the client to a list attached to that key in the server's watched-keys dictionary. Every command that modifies a key calls a "touch" routine that marks all clients watching it as dirty. At `EXEC`, the server checks the flags: dirty from a queuing error gives `EXECABORT`; dirty from a touched key gives a null reply; otherwise it runs the queue in one go, since the event loop does not return to other clients until `EXEC` finishes. That is why `WATCH` costs almost nothing: there are no locks or version numbers per key, only a list of interested clients consulted on writes.

A Lua script runs inside the same event loop iteration as the `EVAL` command that started it, which is why it is atomic and why a long script blocks everyone. Pipelining involves no special server state at all: the server reads whatever commands are in the socket buffer and processes them one by one, which is also why it gives no atomicity.

## Choosing a tool

| Need | Use |
|---|---|
| Many independent commands, fast | Pipeline |
| Several writes, applied together, no decisions | `MULTI`/`EXEC` (pipelined) or a native multi-key command |
| Read, decide, write; low contention | `WATCH` + `MULTI`/`EXEC` with a retry cap |
| Read, decide, write; any contention | Lua script or function |
| Must survive crashes with full ACID | A relational database |

## Common mistakes

**Expecting rollback.** A failing command inside `EXEC` does not undo the others. Check every element of the reply, and validate types in development.

**Reading inside `MULTI`.** A `GET` between `MULTI` and `EXEC` returns `QUEUED`, not the value. Read before `MULTI`, under `WATCH`.

**Retrying `WATCH` forever.** On a hot key, retries pile up. Cap them and switch to Lua for hot paths.

**Assuming a pipeline is atomic.** Other clients can interleave. Use `MULTI` inside the pipeline or a script.

**Building key names inside Lua.** Pass every key in `KEYS`, or the script breaks in Redis Cluster.

**Long scripts.** A script that loops over thousands of keys blocks every client. Keep scripts bounded; do bulk work with `SCAN` and pipelining from the client.

**Using pooled connections carelessly.** `WATCH` and `MULTI` are connection state. With a connection pool, all commands of one transaction must go through the same connection, which is what Spring's `SessionCallback` guarantees.

## Interview perspective

**"Does Redis support transactions?"** A strong answer says yes, with precise limits: `MULTI`/`EXEC` gives isolation (no interleaving) and all-or-nothing *execution start*, but no rollback for runtime errors and no reads inside the transaction; `WATCH` adds optimistic concurrency. It is not ACID in the database sense, and durability depends on persistence.

**"How would you decrement inventory safely?"** Either `WATCH`/`MULTI` with retries or a Lua script that checks and decrements; explain why the script is better under contention (no aborts, one round trip).

**"Pipelining vs transactions?"** Pipelining reduces round trips and is not atomic; transactions are atomic and can be pipelined.

**Follow-up: "What about Redis Cluster?"** All keys in one slot, controlled with hash tags; cross-slot atomicity is not available.

## Practice

1. Implement a "like" button that adds a user to `post:{id}:likers` (a set) and increments `post:{id}:likes` only if the user was not already present. Do it once with `WATCH` and once with Lua, and explain which you prefer.
2. Measure how long 10,000 `SET`s take with and without a pipeline against a local Redis. Then add 1 ms of artificial latency (for example with a proxy) and measure again.
3. Write a rate limiter script that increments a counter, sets a 60-second expiry on the first increment, and returns whether the call is allowed. Compare with [[c10-rate-limit-atomicity]].

```quiz
Q: Inside MULTI, a client queues `SET a 1`, `INCR mylist` (a list key), `SET b 2`. What happens at EXEC?
- [ ] Nothing runs, because one command is invalid
- [x] `SET a 1` and `SET b 2` run; `INCR` returns a WRONGTYPE error in its slot
- [ ] `SET a 1` runs and the transaction stops at `INCR`
- [ ] All three are rolled back after `INCR` fails
> `INCR mylist` is syntactically valid, so it is queued. It fails only when executed, and Redis
> does not roll back or stop, so the other commands run. Only errors detected while queuing
> abort the whole transaction.
```

```quiz
Q: Why does pipelining 1,000 commands not make them atomic?
- [ ] The client may reorder them
- [x] Other clients' commands can run between them on the server
- [ ] Redis executes pipelined commands on several threads
- [ ] Pipelined commands skip persistence
> Pipelining only changes how commands are sent: without waiting for replies. The server still
> takes commands from all connections one at a time, so others can interleave. Order within
> one connection is preserved.
```

```quiz
Q: A client WATCHes `stock`, reads it, and before EXEC another client runs `DECR stock`. What does EXEC return?
- [ ] An error, `WATCH conflict`
- [ ] The queued replies, because WATCH only warns
- [x] A null reply, and none of the queued commands run
- [ ] It blocks until the other client finishes
> WATCH implements optimistic check-and-set: if a watched key changed, EXEC does nothing and
> returns null, and the client retries. Nothing blocks, because WATCH takes no lock.
```

## Quick revision {#quick-revision}

- `MULTI` queues commands (`QUEUED`), `EXEC` runs them back to back, `DISCARD` drops them.
- Queue-time errors abort with `EXECABORT`; runtime errors do not stop other commands; no rollback.
- No reads inside a transaction; replies come only at `EXEC`.
- `WATCH k` + `MULTI`/`EXEC`: optimistic CAS; `EXEC` returns null if `k` changed; retry with a cap.
- `EXEC`, `DISCARD`, `UNWATCH` clear watches.
- Pipelining: many commands per round trip; big speed-up; not atomic; batch to bound reply buffers.
- Lua: `EVAL script numkeys KEYS… ARGV…`; atomic read-decide-write; `EVALSHA` + `NOSCRIPT` fallback; Redis 7 functions.
- Scripts block the server; `BUSY` after 5 s; `SCRIPT KILL` only before writes.
- Native atomic multi-key commands: `MSET`, `MSETNX`, `RENAME`, `SMOVE`, `LMOVE`, `*STORE`.
- Cluster: all keys in one slot; use hash tags `{id}`; otherwise `CROSSSLOT`.
- Atomic is not durable; durability comes from persistence and replication.

## Key takeaways {#key-takeaways}

- Single commands are atomic; groups of commands need `MULTI`/`EXEC`, Lua or a native multi-key command.
- Redis transactions isolate but never roll back, and cannot read their own intermediate results.
- `WATCH` makes "read, decide, write" safe by aborting on conflict; it suits low contention.
- Lua scripts make "read, decide, write" safe without retries, at the cost of blocking the server while they run, so keep them short.
- Pipelining is a latency optimisation and gives no atomicity.
- In Redis Cluster, atomic multi-key work is limited to one hash slot.
