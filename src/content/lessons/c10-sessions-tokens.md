---
summary: Beyond caching, Redis often holds small pieces of shared, short-lived state that every application instance must agree on - login sessions, token denylists and refresh tokens, feature flags, and keys that stop the same work being done twice. You will learn how to model each one in Redis, how expiry does most of the cleanup, and where each pattern stops being safe.
difficulty: intermediate
minutes: 45
objectives:
  - Design a Redis-backed session store with sliding expiry and explain why it enables stateless app instances
  - Choose what to store in Redis for opaque tokens, refresh tokens and JWT revocation, and set TTLs that match token lifetimes
  - Implement feature flags and percentage rollouts backed by Redis with local caching
  - Use SET NX with a TTL to deduplicate messages and requests, and explain the gap between "claimed" and "completed"
---

## Introduction

Run a web application on one server and its in-memory state is simple: the logged-in user's session lives in the server's memory, a feature switch is a variable, and "have I already processed this message?" is a `HashSet`. Scale to many instances behind a load balancer and each of these breaks. A user logs in on instance A, and their next request lands on instance B, which has never heard of them. An operator turns a feature off on one instance, and the other nine keep it on. A message is redelivered to a different instance, which processes the payment again.

The common fix is to move this **shared, short-lived state** into Redis. It is fast enough to consult on every request, every instance sees the same value, and its **TTL** mechanism deletes state automatically when it stops mattering: a session after 30 idle minutes, a revoked token when it would have expired anyway, a deduplication marker after the redelivery window. Unlike the cache entries in [[c10-invalidation]], much of this data is not a copy of the database; Redis is its only home. That changes the stakes: losing it logs users out or lets duplicates through, so persistence, eviction policy and failover matter more.

This lesson teaches four patterns: [[c10-session-store|session stores]], [[c10-auth-token-storage|storing authentication tokens]], [[c10-feature-flags|feature flags and remote config]], and [[c10-deduplication|deduplication keys]].

## Before you start

- **Sessions versus tokens** — what a session cookie and a bearer token are. See [[c9-session-vs-token-auth]], [[c9-sessions]] and [[c9-jwt]].
- **Redis strings, hashes and sets** — See [[c10-strings]], [[c10-hashes]] and [[c10-sets]].
- **TTL** — `EXPIRE`, `SET ... EX`, and how expiry works. See [[c10-ttl]].
- **Eviction policies** — why `allkeys-lru` can delete your sessions. See [[c10-memory-eviction]].

## The intuition

Think of a hotel with many front-desk clerks. When a guest checks in, the clerk does not memorise their face; they write the guest's details in the shared register and hand over a key card with a room number. Any clerk can now serve that guest by looking up the number. When the guest leaves, or their stay ends, the entry is struck out. The register is Redis, the key card is the session cookie or token, and "the stay ends" is the TTL. The register also holds a list of cancelled key cards (a denylist), the hotel's current policies (feature flags), and a list of booking reference numbers already handled so a duplicated booking request is not charged twice (deduplication keys).

## Session Store Patterns {#c10-session-store}

A **session store** keeps server-side session data (who is logged in, CSRF token, cart, preferences) outside the application process, keyed by a random session id that the browser sends in a cookie. Putting it in Redis means any instance can serve any request, which is what lets you run **stateless application instances** without sticky sessions.

### Why not sticky sessions?

The alternative is to keep sessions in memory and configure the load balancer to send each user back to the same instance (session affinity). It works until an instance restarts or is scaled down: every user on it is logged out. Load also becomes uneven, and deploys must drain instances slowly. With an external store, instances can be replaced freely.

### Modelling a session in Redis

A session is naturally a Redis hash: one key per session, one field per attribute.

```text
HSET   session:9f2c...e1  userId 42  roles "USER"  csrf "a81f..."  createdAt 1764489600
EXPIRE session:9f2c...e1  1800
```

On every request the application reads the hash (`HGETALL`) and, for **sliding expiry**, resets the TTL (`EXPIRE session:<id> 1800`) so that 30 minutes counts from the last activity, not from login. Many systems also enforce an **absolute timeout** (for example 12 hours since login, stored as `createdAt` and checked in code) so a stolen session cannot be kept alive forever by constant use.

Logout is `DEL session:<id>`. "Log out everywhere" needs an index: keep `SADD user-sessions:42 <id>` on login, and on logout-all iterate the set and delete each session. Give the index set a TTL at least as long as the longest session, or clean it lazily, so it does not grow forever.

### Spring Session

In Spring Boot 3, adding `spring-session-data-redis` and `spring-boot-starter-data-redis` replaces the servlet container's `HttpSession` storage with Redis transparently; `request.getSession()` and Spring Security keep working unchanged. Sessions are stored by default under the `spring:session` key namespace, and the timeout follows `server.servlet.session.timeout` (30 minutes by default). Spring Session can also index sessions by principal name, which is what makes "find all sessions of user 42" possible ([[c4-session-id-store]] covers the general idea).

### Security points

- The session id must be long and random (128 bits or more from a secure random source). It is the only thing protecting the session.
- **Rotate the id on login** to prevent session fixation ([[c9-session-fixation]]); Spring Security does this by default.
- The cookie should be `HttpOnly`, `Secure` and have an appropriate `SameSite` attribute ([[c9-csrf-samesite]]).
- Redis itself must require authentication and ideally TLS, because anyone who can read it can hijack every session ([[c10-redis-security]]).

### Operational points

Because Redis is the only copy, configure it for this role: an eviction policy that will not evict sessions (`noeviction` or `volatile-*` with sessions being the TTL'd keys only on a dedicated instance), replication with automatic failover, and persistence (AOF) if a Redis restart logging everyone out is unacceptable. Keep sessions small: a few hundred bytes to a few KB. A 200 KB session read on every request is 200 KB of network traffic per request.

## Storing Authentication Tokens {#c10-auth-token-storage}

Authentication tokens are credentials a client presents instead of a session cookie, usually in an `Authorization: Bearer` header. Redis is used to store the server-side half of token schemes: the data behind **opaque tokens**, **refresh tokens**, and the **revocation lists** that make self-contained JWTs revocable. The guiding question is the same as for sessions: what must every instance agree on, and for how long?

### Opaque access tokens

An **opaque token** is a random string with no meaning on its own; the server looks it up to learn who it belongs to. Redis is a natural store:

```text
SET token:7c1d...  '{"userId":42,"scopes":["read"]}'  EX 900
```

Validation is one `GET`; revocation is one `DEL`; expiry is the TTL. The trade-off versus a JWT is a Redis lookup on every request ([[c9-jwt-vs-opaque]]).

A useful hardening step: store a **hash** of the token (SHA-256) as the key rather than the token itself. Validation hashes the presented token and looks it up. If the Redis data ever leaks, the attacker gets hashes, not usable tokens. Because tokens are long random values, a plain fast hash is sufficient; password-style slow hashing is for low-entropy secrets.

### Revoking JWTs with a denylist

A **JWT** is self-contained and signed: any instance can verify it without a lookup, which is its main benefit ([[c9-jwt-every-request]]). The cost is that a valid JWT stays valid until its `exp` claim, even after logout or a password change. To revoke one early, keep a **denylist** of revoked token ids (the `jti` claim) in Redis:

```text
SET revoked:jti:5b0e...  1  EX <seconds until the token's exp>
```

Every request checks `EXISTS revoked:jti:<jti>` after verifying the signature. The TTL is the elegant part: once the token would have expired anyway, the denylist entry is useless, so Redis deletes it. The denylist therefore never holds more than the tokens revoked within one access-token lifetime. An alternative for "revoke everything for user 42" is a per-user **not-before timestamp**: `SET user:42:tokens-valid-after 1764489600`, and reject any token whose `iat` is earlier.

Both approaches reintroduce a Redis check per request. That is often acceptable; the alternative is keeping access tokens very short-lived (5–15 minutes) and accepting that revocation takes effect when the token expires.

### Refresh tokens

Short access tokens are paired with long-lived **refresh tokens** used to obtain new access tokens. Refresh tokens must be revocable and are good candidates for Redis (or a database, when they live for weeks and must survive any Redis loss):

```text
SET refresh:<sha256(token)>  '{"userId":42,"family":"f-19"}'  EX 1209600
SADD user-refresh:42 <sha256(token)>
```

With **refresh token rotation**, each use issues a new refresh token and deletes the old one. If an old token is presented again, it was probably stolen; the server revokes the whole family. Rotation must be atomic: two concurrent requests with the same refresh token must not both succeed. `GETDEL` (Redis 6.2+) reads and deletes the key in one command, so only one caller gets the value; a Lua script works on older versions ([[c10-lua-scripting]]).

### What not to do

Do not store tokens in Redis without a TTL; do not store the raw token if a hash would do; and do not treat Redis as the place for long-lived signing keys. Keys belong in a secrets manager; Redis holds per-token state.

## Feature Flags & Remote Config {#c10-feature-flags}

A **feature flag** is a runtime switch that turns a code path on or off without a deploy; **remote config** generalises that to any runtime setting (timeouts, limits, banner text). Storing them in Redis gives every instance the same view and lets an operator change behaviour in seconds, for gradual rollouts, kill switches for a misbehaving feature, or A/B tests.

### Data model

A hash per flag keeps related settings together:

```text
HSET flag:new-checkout  enabled 1  rolloutPercent 10  allowUsers "42,77"
```

Evaluation logic lives in the application: if the user is in `allowUsers`, on; else if `enabled` and the user falls within `rolloutPercent`, on; else off.

### Stable percentage rollouts

"10% of users" must mean the *same* 10% on every request and every instance, or a user will see the new checkout flicker on and off. The standard trick is to hash a stable identifier with the flag name into a bucket from 0 to 99:

```java title="Rollout.java"
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

public class Rollout {
    static int bucket(String flag, long userId) {
        CRC32 crc = new CRC32();
        crc.update((flag + ":" + userId).getBytes(StandardCharsets.UTF_8));
        return (int) (crc.getValue() % 100);
    }

    static boolean enabled(String flag, long userId, int rolloutPercent) {
        return bucket(flag, userId) < rolloutPercent;
    }

    public static void main(String[] args) {
        int on10 = 0, on50 = 0, stillOn = 0;
        for (long user = 1; user <= 10_000; user++) {
            boolean at10 = enabled("new-checkout", user, 10);
            boolean at50 = enabled("new-checkout", user, 50);
            if (at10) on10++;
            if (at50) on50++;
            if (at10 && at50) stillOn++;
        }
        System.out.println("enabled at 10%: " + on10);
        System.out.println("enabled at 50%: " + on50);
        System.out.println("10% users still on at 50%: " + stillOn);
        System.out.println("user 42 stable: "
            + (enabled("new-checkout", 42, 10) == enabled("new-checkout", 42, 10)));
    }
}
```

```output
enabled at 10%: 971
enabled at 50%: 5086
10% users still on at 50%: 971
user 42 stable: true
```

Because the bucket depends only on the flag name and user id, a user's answer never changes between requests or instances. Raising the percentage from 10 to 50 only adds users: everyone in buckets 0–9 is also below 50, which the third line confirms. Including the flag name in the hash means the first 10% for one flag is not the same set of users as for every other flag. The counts are close to, not exactly, 10% and 50% because hashing distributes users statistically.

### Do not hit Redis on every check

A page may evaluate dozens of flags; reading Redis for each would add many round trips. Instead, each instance keeps the flags in memory and refreshes them: poll every few seconds, or subscribe to a Pub/Sub channel that announces changes and reload on message (with polling as a backstop because Pub/Sub can drop messages, see [[c10-cache-coherence]]). Choose a **safe default** when Redis is unreachable at startup: usually "off" for new features and "on" for kill switches that protect the system.

Dedicated services (LaunchDarkly, Unleash, OpenFeature-compatible providers) add targeting rules, audit logs and UIs; Redis-backed flags are a reasonable start for a small team, but record who changed which flag and when, and remove flags once a rollout is finished so they do not accumulate as dead branches.

## Data Deduplication Keys {#c10-deduplication}

A **deduplication key** is a short-lived Redis key that records "this message, event or request has already been handled", so a repeat of it is skipped. It exists because real systems deliver things more than once: message brokers redeliver after timeouts (at-least-once delivery), clients retry after network errors, users double-click submit buttons. If the work is not naturally idempotent, such as charging a card or sending an email, repeats cause harm.

### The basic pattern: SET NX with a TTL

`SET key value NX EX seconds` creates the key only if it does not exist and returns whether it did. That single atomic command is a "claim":

```text
SET dedup:payment:m-1  1  NX  EX 86400   -> OK    (first time: process it)
SET dedup:payment:m-1  1  NX  EX 86400   -> (nil) (duplicate: skip)
```

The TTL bounds memory: keep the key as long as duplicates can plausibly arrive (the broker's redelivery window, the client's retry window), then let it expire. The program below models that behaviour with a `ConcurrentHashMap`, whose `putIfAbsent` is atomic in the same way `SET NX` is:

```java title="Dedup.java"
import java.util.concurrent.ConcurrentHashMap;

public class Dedup {
    // Stands in for Redis: SET key value NX EX 86400 succeeds only for the first caller.
    static final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();

    static boolean firstTime(String messageId, long nowMillis, long ttlMillis) {
        String key = "dedup:payment:" + messageId;
        Long expiresAt = seen.putIfAbsent(key, nowMillis + ttlMillis);
        if (expiresAt == null) return true;                 // we claimed it
        if (expiresAt <= nowMillis) {                       // old claim expired
            return seen.replace(key, expiresAt, nowMillis + ttlMillis);
        }
        return false;
    }

    public static void main(String[] args) {
        long day = 86_400_000L;
        String[] deliveries = {"m-1", "m-2", "m-1", "m-3", "m-2"};
        long now = 0;
        for (String id : deliveries) {
            System.out.println(id + (firstTime(id, now, day) ? " processed" : " duplicate, skipped"));
            now += 1000;
        }
        System.out.println("m-1 after 2 days: "
            + (firstTime("m-1", 2 * day, day) ? "processed again" : "skipped"));
    }
}
```

```output
m-1 processed
m-2 processed
m-1 duplicate, skipped
m-3 processed
m-2 duplicate, skipped
m-1 after 2 days: processed again
```

The last line is the important limitation: deduplication only covers the TTL window. A duplicate arriving after the key expired is processed again, so the TTL must exceed the longest realistic redelivery delay. (Redis expires keys itself; the program checks the timestamp by hand only because a map has no TTL.)

### Claimed is not completed

The naive pattern has a gap. If the worker claims `m-1` and then crashes before finishing, the key says "handled" but the payment never happened, and every redelivery is now skipped. Two refinements:

1. **Two states.** Claim with a short TTL and value `processing` (`SET dedup:m-1 processing NX EX 60`); on success overwrite with `done` and the long TTL. A crash leaves `processing`, which expires after 60 seconds so a redelivery can retry. A duplicate that sees `processing` can back off and retry later.
2. **Delete on failure.** If processing throws, `DEL` the key so a retry can claim it.

For money and other critical effects, Redis deduplication is a fast first filter, not the final guarantee: Redis failover can lose recent writes, so the durable guarantee should come from the database, for example a unique constraint on `payment_id` or the processed-message id stored in the same transaction as the business change ([[c11-idempotent-consumers]]).

### Idempotency keys for HTTP APIs

The same idea protects HTTP endpoints. The client sends an `Idempotency-Key` header with a unique value per logical operation. The server claims the key, performs the operation, and stores the **response** under that key; a retry with the same key gets the stored response instead of repeating the operation. The full pattern, including what to store and for how long, is covered in [[c12-idempotency-keys]] and [[c12-idempotency-ttl]].

### Approximate deduplication at scale

For very high volume where occasional misses are acceptable (counting unique visitors, skipping already-crawled URLs), exact keys per item use too much memory. Probabilistic structures help: HyperLogLog for counting distinct items ([[c10-hyperloglog]]) and Bloom filters (available in Redis Stack, and built into Redis 8) for "probably seen". They are not suitable for payments.

## How it works internally

All four patterns lean on two Redis properties. **Atomic single commands**: `SET NX`, `GETDEL`, `INCR` and `HSET` each execute without interleaving because Redis runs commands one at a time on its main thread ([[c10-single-threaded-event-loop]]), so two instances cannot both win a `SET NX`. **Per-key expiry**: TTLs are stored per key and enforced lazily on access and actively by a background cycle, so expired sessions and dedup markers are never returned even before their memory is reclaimed.

The weak point is durability. Replication is asynchronous; a primary can acknowledge `SET NX` and fail before the replica receives it, and the promoted replica does not have the key. For sessions that means an occasional logout; for deduplication it means an occasional duplicate. Design accordingly.

```mermaid title="Login, request and logout with a Redis session store"
sequenceDiagram
    participant B as Browser
    participant A as App instance A
    participant C as App instance B
    participant R as Redis
    B->>A: POST /login
    A->>R: HSET session:id ... EXPIRE 1800
    A-->>B: Set-Cookie SESSION=id
    B->>C: GET /orders (cookie)
    C->>R: HGETALL session:id, EXPIRE 1800
    C-->>B: 200 orders
    B->>A: POST /logout
    A->>R: DEL session:id
```

## In real systems

- **Spring Session** with Redis is the common choice for Spring MVC apps that need server-side sessions across instances.
- **API gateways and OAuth servers** keep token introspection results, denylists and refresh tokens in Redis with TTLs aligned to token lifetimes.
- **Feature flag SDKs** typically keep flags in memory and stream updates from a server; homegrown versions use Redis plus Pub/Sub.
- **Message consumers** for payments, emails and webhooks use `SET NX` dedup keys in front of a database uniqueness check.

## Trade-offs and alternatives

| Pattern | Redis gives | Watch out for | Alternative |
|---|---|---|---|
| Session store | Any instance serves any user | Redis outage logs users out; eviction | Sticky sessions, JWT-only (no server state) |
| Token storage | Instant revocation, TTL cleanup | Lookup per request | Short-lived JWTs without revocation, DB |
| Feature flags | Shared live config | Reading Redis per check | Flag service, config server |
| Dedup keys | Atomic fast claim | Lost on failover; window = TTL | DB unique constraint, outbox |

## Common mistakes

> [!MISTAKE] Storing sessions on a cache instance with `allkeys-lru`
> When memory fills, Redis evicts least-recently-used keys, which are exactly the sessions of users who have been idle for a while. They are logged out at random. Put sessions on an instance with `noeviction`, or ensure only cache keys are eligible.

- **No absolute session timeout**, so sliding expiry keeps a stolen session alive indefinitely.
- **Denylist entries without a TTL**, so the revocation list grows forever.
- **Non-atomic refresh token rotation** (`GET`, then `DEL`), letting two concurrent refreshes both succeed.
- **Random percentage checks** (`Math.random() < 0.1`) for rollouts, making features flicker per request.
- **Marking a message as done before doing the work**, so a crash permanently skips it.
- **Dedup TTL shorter than the redelivery window**, letting late duplicates through.

## Interview perspective

**"How do you share sessions across instances?"** External store (Redis hash per session, sliding TTL plus absolute timeout), versus sticky sessions and their failure on restart. Mention id rotation and cookie flags. **"How do you revoke a JWT?"** Short lifetimes, plus a `jti` denylist with TTL equal to remaining lifetime or a per-user not-before timestamp; acknowledge it reintroduces a lookup. **"Design a percentage rollout."** Deterministic hash of flag name and user id into 100 buckets; in-memory cache with refresh. **"How do you prevent double processing?"** `SET NX EX` claim with processing/done states, plus a database unique constraint for the durable guarantee.

```quiz
Q: Why is the TTL of a JWT denylist entry set to the time remaining until the token's `exp`?
- [ ] Redis requires every key to have a TTL
- [x] After `exp` the token is rejected anyway, so the entry is no longer needed and can be deleted automatically
- [ ] It makes the signature check faster
- [ ] It allows the token to be reused after the TTL
> Signature verification already rejects expired tokens, so keeping the entry longer only wastes memory. Matching the TTL to the remaining lifetime keeps the denylist bounded to tokens revoked within one token lifetime.
```

```quiz
Q: A consumer runs `SET dedup:m-7 done NX EX 86400`, then crashes before charging the card. What happens on redelivery?
- [ ] The charge is retried because Redis detects the crash
- [x] The message is skipped as a duplicate and the charge never happens
- [ ] The charge happens twice
- [ ] Redis rejects the redelivered message
> The key says the message was handled, so every redelivery within 24 hours is skipped. Claim with a short-TTL `processing` value and set `done` only after success, or delete the key on failure.
```

```quiz
Q: Why does a stable rollout hash the flag name together with the user id?
- [ ] To make the hash cryptographically secure
- [ ] So that raising the percentage removes some users
- [x] So the same user always gets the same answer for a flag, while different flags select different user groups
- [ ] Because Redis can only store hashed keys
> Hashing the user id alone would put the same users first in line for every experiment. Adding the flag name gives each flag an independent but deterministic split, and comparing bucket < percent means increases only add users.
```

## Practice

1. Write the Redis commands for "log out of all devices" for user 42, assuming sessions are indexed in `user-sessions:42`. What happens if a session id in the set has already expired?
2. Extend `Dedup` to the two-state version: claim with `processing` and a 60-second TTL, and switch to `done` with a 24-hour TTL only after success. Simulate a crash and a redelivery 2 minutes later.
3. Change the `Rollout` program to roll back from 50% to 10%. Confirm that users enabled at 10% were enabled at 50% too.
4. Decide where to store each of: access-token denylist, 30-day refresh tokens, payment dedup markers, a kill switch for recommendations. For each, say Redis, database, or both, and why.

## Quick revision {#quick-revision}

- Redis holds shared, short-lived state that every instance must agree on; often it is the only copy, so durability and eviction policy matter.
- Session store: hash `session:<id>`, sliding `EXPIRE` on each request, absolute timeout in code, `DEL` on logout, `user-sessions:<id>` set for logout-all. Rotate id on login; `HttpOnly`, `Secure`, `SameSite` cookie. Spring Session: `spring:session` namespace, `server.servlet.session.timeout` default 30 min.
- Opaque tokens: `SET token:<sha256> json EX ttl`; lookup per request, `DEL` revokes.
- JWT revocation: `SET revoked:jti:<jti> 1 EX <remaining lifetime>` or per-user not-before timestamp; adds a lookup.
- Refresh tokens: hash as key, rotation, atomic `GETDEL` (6.2+) or Lua; reuse of an old token revokes the family.
- Feature flags: hash per flag; deterministic `hash(flag:user) % 100 < percent`; cache in memory, refresh by polling or Pub/Sub; safe defaults.
- Dedup: `SET key 1 NX EX window`; window must exceed redelivery delay; use processing/done states; Redis is a fast filter, DB unique constraint is the durable guarantee.
- Never `allkeys-lru` for sessions on a shared cache instance.

## Key takeaways {#key-takeaways}

- Moving sessions and similar state into Redis is what makes application instances interchangeable.
- TTLs do the cleanup: match them to session idle time, token lifetimes and redelivery windows.
- Revoking self-contained tokens always costs a lookup; keep access tokens short and store only hashes.
- Feature flag rollouts must be deterministic per user and cached locally to avoid a Redis call per check.
- `SET NX EX` is an atomic claim, not proof of completion; pair it with failure handling and a durable uniqueness check for critical work.
