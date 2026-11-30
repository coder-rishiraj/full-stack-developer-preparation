---
summary: Passwords must be stored so that a stolen database does not hand attackers usable credentials. You will learn why fast hashes fail, how salts, slow memory-hard functions such as Argon2id and bcrypt, and an optional pepper raise the cost of cracking, and how Spring Security's PasswordEncoder puts it all into practice.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why passwords are hashed with a slow, salted function rather than encrypted or hashed with SHA-256
  - Choose and tune Argon2id or bcrypt parameters against a measured login budget
  - Explain what a per-user salt defeats and what it does not
  - Compare a pepper with a salt and design where the pepper key lives and how it rotates
  - Configure Spring Security's PasswordEncoder, including DelegatingPasswordEncoder and hash upgrades on login
---

## Introduction

Sooner or later, many databases leak. A backup is left in a public bucket, an SQL injection dumps the `users` table, an insider copies a replica. When that happens, the question that decides how bad the day is: **what can the attacker do with the password column?**

If the column holds plaintext, every account is taken over immediately, and because people reuse passwords, so are many of their accounts on other sites. If it holds passwords encrypted with a key, the attacker who stole the database has often stolen the key from the same server too. The right answer is to store something from which the password cannot be computed back, yet which still lets the server check a login attempt. That is a **password hash**: the output of a one-way function applied to the password, together with the parameters needed to recompute it.

A one-way function alone is not enough, though. An attacker with the hash cannot invert it, but they can *guess*: hash `123456`, compare, hash `password`, compare, and so on through billions of candidates. This is **offline cracking**, and nothing on your servers can rate-limit it, because it runs on the attacker's hardware. Password hashing is therefore the engineering of one thing: making each guess as expensive as possible for the attacker while keeping a legitimate login affordable for you.

This lesson builds that up in layers: why ordinary hashes are the wrong tool, how a **salt** forces attackers to crack each user separately, how a deliberately slow and **memory-hard** function such as **Argon2id** or **bcrypt** makes every guess costly, what a **pepper** adds, and how Spring Security wraps all of this behind `PasswordEncoder`.

## Before you start

- **Authentication basics** — what it means to verify a user's identity and where the password check happens. See [[c9-authentication]].
- **Hash functions** — that a hash maps input to a fixed-size output and that equal inputs give equal outputs. [[a2-hashing]] covers the data-structure view; here we need the cryptographic one, which this lesson explains.
- **Spring Security's filter chain** — helpful for the last section, where `DaoAuthenticationProvider` calls the encoder. See [[c9-spring-security]].

## The intuition

Picture a bank vault whose lock is checked by a clerk. A legitimate customer tries one combination and waits one second for the clerk to say yes or no; the one-second wait costs them nothing. A thief who has photocopied the lock's mechanism goes home and tries combinations on the copy. If each try takes a microsecond, a billion tries take a quarter of an hour. If each try takes a second and needs a large, expensive machine, the same billion tries take thirty years per machine.

Password hashing turns the dial on that copy. The legitimate user pays the cost once per login. The attacker pays it once per guess, multiplied by every guess, multiplied by every user. Two parts of the design follow from this picture:

1. **Every guess must be slow and expensive in hardware.** That is the work factor (and, for Argon2id, the memory cost).
2. **Work done on one user must not help with another.** That is the salt: without it, one computation of `hash("123456")` checks every user at once.

The analogy stops working in one place: a real lock has one combination, while users choose from a small, predictable space. That is why no amount of hashing protects `123456`; hashing buys time for good passwords and for you to detect the breach and force resets.

## Why fast hashes are the wrong tool

**Cryptographic hash functions** such as SHA-256 are designed to be one-way and collision-resistant, and also *fast*: they hash gigabytes per second for file checksums and digital signatures. Speed is exactly the wrong property for passwords. A single modern GPU computes on the order of billions of SHA-256 hashes per second (exact figures depend on the card and are published by tools such as hashcat), so a database of unsalted SHA-256 hashes falls to a dictionary of common passwords in minutes.

Fast unsalted hashes have a second weakness: identical passwords give identical hashes. Run this and compare the first line across runs or machines: it never changes.

```java title="Main.java"
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Main {
    static final int ITERATIONS = 600_000;   // OWASP minimum for PBKDF2-HMAC-SHA256
    static final SecureRandom RANDOM = new SecureRandom();

    static byte[] pbkdf2(char[] password, byte[] salt, int iterations) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    static String hash(String password) throws Exception {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] dk = pbkdf2(password.toCharArray(), salt, ITERATIONS);
        Base64.Encoder b64 = Base64.getEncoder().withoutPadding();
        // Store algorithm, cost and salt next to the hash so verify can recompute it.
        return "pbkdf2-sha256$" + ITERATIONS + "$" + b64.encodeToString(salt)
                + "$" + b64.encodeToString(dk);
    }

    static boolean verify(String password, String stored) throws Exception {
        String[] parts = stored.split("\\$");
        int iterations = Integer.parseInt(parts[1]);
        byte[] salt = Base64.getDecoder().decode(parts[2]);
        byte[] expected = Base64.getDecoder().decode(parts[3]);
        byte[] actual = pbkdf2(password.toCharArray(), salt, iterations);
        return MessageDigest.isEqual(expected, actual);   // constant-time comparison
    }

    public static void main(String[] args) throws Exception {
        byte[] fast = MessageDigest.getInstance("SHA-256").digest("hunter2".getBytes());
        System.out.println("plain SHA-256 : " + HexFormat.of().formatHex(fast).substring(0, 16) + "...");

        String alice = hash("hunter2");
        String bob = hash("hunter2");
        System.out.println("same hash?    : " + alice.equals(bob));
        System.out.println("stored length : " + alice.length());
        System.out.println("alice ok      : " + verify("hunter2", alice));
        System.out.println("wrong pw      : " + verify("hunter3", alice));
        System.out.println("bob ok        : " + verify("hunter2", bob));
    }
}
```

```output
plain SHA-256 : f52fbd32b2b3b86f...
same hash?    : false
stored length : 87
alice ok      : true
wrong pw      : false
bob ok        : true
```

The program uses only the JDK. Walk through it in order:

- The first line hashes `hunter2` with plain SHA-256. It prints the same prefix on every run, which is why a precomputed table of `SHA-256(common password)` cracks such a column instantly.
- `hash` draws 16 random bytes of **salt** from `SecureRandom`, then runs **PBKDF2** (Password-Based Key Derivation Function 2), which applies HMAC-SHA256 600,000 times in a chain. The output string records the algorithm, the iteration count and the salt alongside the result, because verification must recompute with exactly those inputs.
- Alice and Bob chose the same password, yet `same hash?` is `false`: their salts differ.
- `verify` parses the stored string, recomputes and compares with `MessageDigest.isEqual`, which (since Java 6u17) examines every byte regardless of where the first difference is. A comparison that returns at the first mismatching byte leaks, through response time, how many leading bytes matched; with salted hashes this is hard to exploit, but constant-time comparison costs nothing and removes the question.

Each call takes a noticeable fraction of a second on a laptop; that delay is the point, and the exact time depends on the machine. PBKDF2 is acceptable (it is the one FIPS-140 validated choice, which matters in some regulated environments), but it is not memory-hard, so GPUs and custom chips run it very efficiently. The rest of this lesson explains the better defaults.

> [!WARNING] Hashing is not encryption
> Encryption is reversible by design: anyone with the key recovers the password. Never encrypt passwords so that a "forgot password" flow can email them back. Forgotten passwords are handled with a reset token, not recovery.

## Unique Per-User Salts {#c9-unique-salts}

A **salt** is a random value generated fresh for each password at the moment it is set, fed into the hash together with the password, and stored in plain sight next to the hash. It is not secret. Its whole job is to make the same password hash differently for every user and every reset.

### What a salt defeats

Without salts, an attacker can do work once and reuse it everywhere, in three ways:

1. **Precomputed tables.** A **rainbow table** is a compact precomputed structure that maps hashes of billions of candidate passwords back to the passwords. Built once for unsalted MD5 or SHA-1, it cracks any leaked unsalted column in seconds. A 16-byte random salt means the attacker would need a separate table per salt value, 2^128 of them, so tables become useless.
2. **Cracking everyone at once.** Even without tables, an attacker who hashes `Summer2024!` once can compare it against all ten million unsalted hashes in one pass. With salts, each guess must be recomputed per user, so the attacker's cost multiplies by the number of users.
3. **Spotting duplicates.** Unsalted, every user with the same hash has the same password. Crack one, and you have them all; and the most common hash value is the most common password.

### What a salt does not defeat

A salt does nothing to slow down a targeted guess against *one* user. If the attacker wants the CEO's account, they take the CEO's salt and run their dictionary against it; salt or no salt, a weak password falls. Slowness comes from the algorithm's cost parameters, covered next. Salts and work factors solve different problems, and you need both.

### Getting salts right

- **Unique per password, not per user.** Generate a new salt every time a password is set or changed, so a user's old and new hashes are unrelated.
- **Random from a cryptographically secure generator.** In Java that is `SecureRandom`, never `java.util.Random` or `Math.random()`, whose output is predictable.
- **Long enough.** 16 bytes (128 bits) is the common choice, and what Spring's Argon2 and bcrypt encoders use. NIST SP 800-63B requires at least 32 bits; more costs nothing.
- **Not derived from the username or email.** A deterministic salt like the username is unique per site but not across sites (`admin` exists everywhere) and does not change on password change, so attackers can precompute for popular usernames.

In practice you rarely generate salts yourself: Argon2, bcrypt and scrypt libraries generate one inside `encode` and embed it in the output string. The bug to watch for is a hand-rolled scheme that uses a single global "salt" constant for all users. That is a pepper with none of a pepper's protections (it sits in the code next to the hashes) and none of a salt's benefits.

## Argon2id {#c9-argon2id}

**Argon2** is the password hashing function that won the Password Hashing Competition in 2015 and was standardised as RFC 9106 in 2021. It comes in three variants: **Argon2d** (data-dependent memory access, strongest against GPU cracking but open to side-channel attacks), **Argon2i** (data-independent access, side-channel resistant), and **Argon2id**, a hybrid that runs the first half pass in Argon2i mode and the rest in Argon2d mode. RFC 9106 and the OWASP Password Storage Cheat Sheet both recommend **Argon2id** as the default for new systems.

### Why memory-hardness matters

An attacker's advantage comes from parallel hardware. A GPU has thousands of cores; an ASIC (application-specific integrated circuit) can pack far more. A function that only burns CPU time, like PBKDF2, parallelises beautifully: each core needs a few hundred bytes of state.

A **memory-hard** function requires a large block of memory per evaluation and accesses it in a pattern that cannot be shortcut. If each guess needs 64 MiB of RAM, a GPU with 24 GB of memory can run at most a few hundred guesses at once no matter how many cores it has, and memory bandwidth becomes the bottleneck. Memory is expensive to put on custom silicon, so memory-hardness narrows the gap between your server and the attacker's rig.

### The three parameters

| Parameter | Symbol | What it controls |
|---|---|---|
| Memory cost | `m` | KiB of memory filled per hash |
| Time cost | `t` | Number of passes over that memory |
| Parallelism | `p` | Number of independent lanes (threads) |

OWASP's cheat sheet lists equivalent minimum configurations that trade memory against passes, such as `m=19456` (19 MiB), `t=2`, `p=1`, or `m=47104` (46 MiB), `t=1`, `p=1`. These are floors. RFC 9106 suggests 2 GiB with `t=1` where it is affordable, or 64 MiB with `t=3` as a second choice for memory-constrained servers.

### Reading an encoded hash

Libraries emit the PHC string format, which carries everything verification needs:

```text
$argon2id$v=19$m=65536,t=3,p=4$c2FsdHNhbHRzYWx0c2FsdA$Kx8p...base64 hash...
```

From left to right: algorithm (`argon2id`), version (`19` = 0x13, the current one), parameters, salt in unpadded Base64, then the hash. Because the parameters are stored per row, you can raise them for new hashes while old rows still verify with their original settings.

### Tuning on your hardware

Choose parameters by measurement, not by copying a blog post:

1. Decide a budget: how long a login may spend hashing (commonly a few hundred milliseconds) and how many concurrent logins a node must handle.
2. Fix `p` to the number of cores you can spare per hash (often 1 on busy web servers, because requests already run in parallel).
3. Set `m` as high as memory allows: memory per hash times peak concurrent logins must fit comfortably. 64 MiB times 50 simultaneous logins is 3.2 GiB.
4. Increase `t` until a single hash hits the time budget.

That memory arithmetic is Argon2id's main operational cost: a login burst can exhaust heap or container memory if parameters are set without considering concurrency. Rate limiting login (which you need anyway against online guessing) also caps the memory spike.

> [!NOTE] Argon2id in Java
> The JDK has no Argon2 implementation. Spring Security's `Argon2PasswordEncoder` delegates to the Bouncy Castle library (`org.bouncycastle:bcprov-jdk18on`), which must be on the classpath; other options are `de.mkammerer:argon2-jvm`, which binds the C reference implementation.

## Bcrypt Cost Factor ≥ 12 {#c9-bcrypt-cost}

**bcrypt**, published in 1999, is based on the Blowfish cipher's expensive key setup. It has been the workhorse of password storage for over two decades and remains a sound choice where Argon2id is unavailable. Its single tuning knob is the **cost factor** (also called log rounds or work factor).

### What the cost factor means

The cost is a base-2 logarithm: bcrypt performs 2^cost iterations of its key schedule. Cost 10 means 1,024 rounds, cost 12 means 4,096, cost 14 means 16,384. Each increment **doubles** the time per hash, for you and the attacker alike. So going from 10 to 12 makes every guess four times as expensive, and costs your login path four times as much CPU.

A bcrypt hash string records the cost:

```text
$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW
 |   |  |                      |
 |   |  22 chars: 128-bit salt  31 chars: 184-bit hash
 |   cost factor 12
 version 2a (also 2b, 2y)
```

### Why "12 or more"

OWASP's cheat sheet sets a *minimum* of 10 for bcrypt. Spring Security's `BCryptPasswordEncoder` also defaults to 10. Cost 10 was chosen many years ago, and hardware has kept getting faster, so many teams and security reviews now treat 12 as the practical floor for new systems: on a typical modern server core it takes on the order of a few hundred milliseconds, which is still a comfortable login delay. The rule is not the number 12 itself but the method behind it: **pick the highest cost that keeps a login within your latency and throughput budget, measured on production-like hardware, and revisit it every year or two**. On fast hardware that will usually be 12 or higher.

The number matters for capacity planning. If one hash at cost 12 takes 250 ms of one core, an 8-core login node handles about 32 logins per second at full CPU. Raising to 13 halves that. Plan the auth tier for peak login traffic, and rate-limit so attackers cannot use the expensive hash as a denial-of-service lever.

### bcrypt's sharp edges

- **72-byte input limit.** bcrypt uses only the first 72 bytes of the password; the rest is silently ignored by most implementations. Long passphrases, especially in multi-byte UTF-8 scripts, can hit this. Current Spring Security releases (after the fix for CVE-2025-22228 in early 2025) make `BCryptPasswordEncoder` reject longer input with an exception rather than truncating it; older versions truncated. Pre-hashing with SHA-256 to get around it introduces a classic bug: raw digest bytes may contain a NUL byte, which some C implementations treat as the end of the string. If you pre-hash, Base64-encode the digest first (see the pepper section).
- **Not memory-hard.** bcrypt uses about 4 KiB of state, which is awkward for GPUs but no obstacle for FPGAs. That is the main reason Argon2id is preferred for new work.
- **Upgrading cost.** Raising the cost does not change existing hashes, because the original password is needed to recompute them. Hashes are upgraded one at a time when each user next logs in (see the Spring section).

| | bcrypt | Argon2id |
|---|---|---|
| Tuning | Cost factor only | Memory, time, parallelism |
| Memory per hash | About 4 KiB | Configurable, typically 19–64 MiB or more |
| GPU/ASIC resistance | Moderate | Strong |
| Input limit | 72 bytes | Effectively none |
| Ecosystem | Everywhere, decades of review | Widely available, newer |

## Pepper vs Salt {#c9-pepper}

A **pepper** is a secret key mixed into every password hash and stored *outside* the database: in a secrets manager, a Key Management Service (KMS) or a Hardware Security Module (HSM). Where the salt is public, unique per user and stored with the hash, the pepper is secret, shared across many users, and kept elsewhere.

| | Salt | Pepper |
|---|---|---|
| Secret? | No | Yes |
| Scope | One per password | One (or a few, by version) per application |
| Stored | Next to the hash, in the database | Secrets manager, KMS or HSM |
| Defeats | Precomputation, cracking many users at once | Cracking at all, if only the database leaks |
| Required? | Always | Optional extra layer |

### What a pepper buys

The pepper defends against one scenario: the attacker gets the database (SQL injection, a leaked backup) but not the application's secrets. Without the pepper, they cannot even start guessing, because every candidate password must be combined with a key they do not have. It adds nothing if the attacker has compromised the application server itself, since the pepper is in memory there.

### Doing it correctly

The construction OWASP recommends is to compute an HMAC of the password with the pepper key first, then pass that to the slow hash (or, alternatively, to encrypt the finished hash with the key). Concatenating `password + pepper` before bcrypt is weaker, because a long pepper eats into bcrypt's 72-byte limit.

```java title="Main.java"
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class Main {
    // In production this key comes from a secrets manager or HSM, never from the database.
    static byte[] pepperKey = "demo-pepper-key-v1-not-for-production".getBytes(StandardCharsets.UTF_8);

    static String peppered(String password, byte[] key) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        byte[] out = mac.doFinal(password.getBytes(StandardCharsets.UTF_8));
        // Base64 output is 44 ASCII chars: safe input for bcrypt's 72-byte limit, no NUL bytes.
        return Base64.getEncoder().encodeToString(out);
    }

    public static void main(String[] args) throws Exception {
        String a = peppered("correct horse", pepperKey);
        String b = peppered("correct horse", pepperKey);
        String c = peppered("correct horse", "attacker-guess".getBytes(StandardCharsets.UTF_8));
        System.out.println("length          : " + a.length());
        System.out.println("same key, equal : " + a.equals(b));
        System.out.println("wrong key, equal: " + a.equals(c));
    }
}
```

```output
length          : 44
same key, equal : true
wrong key, equal: false
```

The HMAC is deterministic for a given key, so login can reproduce it, but someone without the key gets a completely different value. Its 44-character Base64 result then becomes the input to `bcrypt` or `Argon2id`, which still applies its own salt and cost. The pepper never replaces the slow hash: if the key leaks, you are back to an ordinary salted, slow hash, which is still safe.

### The operational cost: rotation

A pepper is a key, and keys need rotation (after suspected exposure, or by policy). You cannot re-pepper existing hashes without the passwords. The usual design stores a **pepper version** with each hash (`v1`, `v2`), keeps old keys available for verification, peppers new and changed passwords with the newest key, and rehashes each user under the new key on successful login. Losing the pepper key is catastrophic: every stored hash becomes unverifiable and every user must reset, so its backup and access control deserve the same care as any master key. See [[c9-secrets]] for where such keys live.

NIST SP 800-63B recommends (as a "should") an additional keyed hashing step with a secret stored separately, which is a pepper by another name. Whether it is worth the complexity depends on your threat model: for a large consumer site, the protection against a database-only leak is often worth it.

## Spring PasswordEncoder {#c9-password-encoder-spring}

Spring Security reduces password storage to one interface, `org.springframework.security.crypto.password.PasswordEncoder`, with three methods:

- `String encode(CharSequence rawPassword)` — generate a salt, hash, and return the full encoded string to store.
- `boolean matches(CharSequence rawPassword, String encodedPassword)` — re-hash the login attempt with the stored parameters and compare in constant time.
- `boolean upgradeEncoding(String encodedPassword)` — return `true` if the stored hash uses weaker settings than the encoder's current ones, so it should be re-encoded (default `false`).

You never call `equals` on hashes, and you never re-implement the comparison. Spring's `DaoAuthenticationProvider` calls `matches` for you during form or HTTP Basic login.

### Implementations

| Encoder | Notes |
|---|---|
| `Argon2PasswordEncoder` | Needs Bouncy Castle. `defaultsForSpringSecurity_v5_8()` uses 16-byte salt, 32-byte hash, `p=1`, `m=16384` KiB (16 MiB), `t=2` |
| `BCryptPasswordEncoder` | Default strength 10; pass a higher strength to the constructor |
| `SCryptPasswordEncoder` | Memory-hard; `defaultsForSpringSecurity_v5_8()` |
| `Pbkdf2PasswordEncoder` | For FIPS environments; `defaultsForSpringSecurity_v5_8()` uses 310,000 iterations of HMAC-SHA256 |
| `NoOpPasswordEncoder` | Plaintext. Deprecated; tests only |

The Spring defaults are reasonable floors, but they sit at or below current OWASP guidance in places (the Argon2 default memory is below OWASP's 19 MiB minimum, and the PBKDF2 default is below OWASP's 600,000 iterations), so set parameters explicitly:

```java title="SecurityConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

@Configuration
class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        // saltLength, hashLength, parallelism, memory (KiB), iterations
        Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(16, 32, 1, 19_456, 2);
        Map<String, PasswordEncoder> encoders = Map.of(
                "argon2", argon2,
                "bcrypt", new BCryptPasswordEncoder(12));
        // New hashes use "argon2"; stored "{bcrypt}..." hashes still verify.
        return new DelegatingPasswordEncoder("argon2", encoders);
    }
}
```

This is a Spring Boot 3 configuration class; it needs `spring-security-crypto` and Bouncy Castle on the classpath, so it does not run in the browser on its own.

### DelegatingPasswordEncoder

`DelegatingPasswordEncoder` stores an id prefix in front of each hash, for example `{argon2}$argon2id$v=19$...` or `{bcrypt}$2a$12$...`. On `matches`, it reads the prefix and dispatches to the right encoder; on `encode`, it always uses the id you named as current. This lets a system hold hashes from several generations at once and move between algorithms without a big-bang migration.

`PasswordEncoderFactories.createDelegatingPasswordEncoder()` builds one with Spring's standard map and `bcrypt` as the current id. It is the default Spring Boot uses when you declare no encoder. A stored hash without a prefix makes `matches` throw `IllegalArgumentException` ("There is no PasswordEncoder mapped for the id \"null\""), which is the usual error after an upgrade from very old Spring Security versions; fix it with `setDefaultPasswordEncoderForMatches` or by prefixing old rows in a migration.

### Registration and automatic upgrade on login

Registration calls `encode` once and saves the result:

```java title="RegistrationService.java"
@Service
class RegistrationService {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    RegistrationService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    void register(String email, String rawPassword) {
        users.save(new AppUser(email, encoder.encode(rawPassword)));
    }
}
```

`UserRepository` and `AppUser` stand for your own JPA repository and entity. Login needs no code beyond a `UserDetailsService`: `DaoAuthenticationProvider` loads the user and calls `matches`. If you also provide a bean implementing `UserDetailsPasswordService`, then after a successful login the provider checks `upgradeEncoding` and, when it returns `true`, re-encodes the just-verified raw password and calls `updatePassword` so you can save the new hash. That is how bcrypt rows turn into Argon2id rows, or cost-10 rows into cost-12 rows, as users log in. Accounts that never log in keep old hashes, so after a deadline teams often force a reset on whatever remains.

For legacy unsalted MD5 or SHA-1 columns, waiting for logins leaves weak hashes in the database for months. The stronger pattern is **hash wrapping**: run a migration that computes `argon2(md5_hash)` for every row immediately, mark those rows, and on each user's next login verify via `argon2(md5(password))` and replace with a plain `argon2(password)` hash.

> [!TIP] Compromised passwords
> Spring Security 6.3 added `CompromisedPasswordChecker` with a `HaveIBeenPwnedRestApiPasswordChecker` implementation, which checks passwords against known breach corpora using k-anonymity (only the first five characters of the SHA-1 are sent). Rejecting breached passwords at registration helps more than any hashing parameter against credential stuffing.

## How it works internally

Here is the full login path, from the HTTP request to the database row, with a pepper included to show where each secret lives.

```mermaid title="Password verification with salt, slow hash and pepper"
sequenceDiagram
    participant C as Client
    participant A as Auth service
    participant S as Secrets manager
    participant D as Database
    A->>S: Load pepper key v2 at startup
    C->>A: POST /login (email, password) over TLS
    A->>D: SELECT hash WHERE email = ?
    D-->>A: "{argon2}v2$argon2id$...salt...hash"
    A->>A: HMAC(pepper v2, password)
    A->>A: Argon2id(hmac, stored salt, stored m,t,p)
    A->>A: Constant-time compare
    A-->>C: 200 with session, or generic 401
```

Three details in that flow are worth naming. The password reaches the server in plaintext inside TLS, so the server must never log request bodies on the login route. The response for "wrong password" and "no such user" must be the same message, and ideally take similar time (some implementations hash a dummy password for unknown users), or attackers can enumerate which emails have accounts. And the cost of the hash is paid on every login attempt, which is why the login endpoint must be rate-limited per account and per IP: the slow hash protects stolen data, but it does nothing against an attacker trying passwords through your front door.

## In real systems

Most production Java services do the following: a single `PasswordEncoder` bean (usually a `DelegatingPasswordEncoder`) shared by registration, password change and login; Argon2id or bcrypt with parameters chosen by benchmark and documented next to the bean; automatic upgrade on login through `UserDetailsPasswordService`; login rate limiting and lockout or progressive delays; breached-password checks at registration; and Multi-Factor Authentication (MFA) for sensitive accounts ([[c9-mfa-step-up]]). Many teams go further and avoid storing passwords at all, delegating login to an identity provider through [[c9-oidc]], or offering passkeys (WebAuthn), where the server stores only a public key.

## Trade-offs and alternatives

Slow hashing has a real cost: CPU (and for Argon2id, memory) on every login, which shapes the size of your auth tier and makes the login endpoint an attractive denial-of-service target. That is the price of protecting users after a breach, and it is almost always worth paying. Hashing also means passwords can never be recovered, only reset, which is a feature.

The choice of algorithm is a ranking, not a free-for-all: Argon2id first; scrypt where Argon2id is unavailable; bcrypt with a well-tuned cost for legacy systems or where library support is limited; PBKDF2 with a high iteration count where FIPS-140 compliance is required. MD5, SHA-1 and single-pass SHA-256 are never acceptable for passwords, with or without a salt. Do not store API keys or other machine secrets through this flow: high-entropy random tokens can be stored as a fast SHA-256 hash (guessing is infeasible), and secrets the application must use in their original form belong in a secrets manager.

## Common mistakes

- **Hashing with SHA-256 or MD5, even salted.** They are fast by design; billions of guesses per second per GPU. Use Argon2id or bcrypt.
- **One global salt.** It makes identical passwords hash identically and enables cracking all users at once. Let the library generate a salt per hash.
- **Comparing hashes with `String.equals`.** It returns at the first difference. Use `PasswordEncoder.matches` or `MessageDigest.isEqual`.
- **Copying a cost factor from a tutorial.** Measure on your production hardware and revisit; record the reasoning.
- **Logging the password.** Request logging filters, exception messages containing the form body, and debug logging on the login controller all leak plaintext passwords into log storage. Exclude credential fields explicitly.
- **Different error messages for unknown user and wrong password.** This lets attackers enumerate accounts. Return the same generic message.
- **Raising the cost and assuming old hashes improved.** They did not; implement upgrade on login and a deadline for stragglers.
- **Encrypting passwords so support can read them.** If anyone can recover a password, an attacker who compromises that person or system can too.

## Interview perspective

**"How would you store passwords?"** A strong answer names Argon2id (or bcrypt with a tuned cost), a per-password random salt handled by the library, a stored encoded string with parameters, constant-time verification, and then adds the surrounding controls: rate limiting, MFA, breached-password checks, and no plaintext in logs.

**"Why not SHA-256 with a salt?"** Because the salt stops precomputation and mass cracking but does nothing about speed; the attacker still tests billions of guesses per second per user. The answer interviewers want is that password hashing must be deliberately slow and, ideally, memory-hard.

**"How do you raise the cost factor in a live system?"** New hashes use the new cost; old hashes are detected by their stored parameters (`upgradeEncoding`) and re-encoded on successful login; stragglers are forced to reset after a deadline. For weak legacy algorithms, wrap them immediately.

**"Pepper versus salt?"** Salt is public and per-user and stops precomputation; pepper is a secret key outside the database that protects against database-only leaks, at the cost of key management and rotation.

## Practice

1. Change `ITERATIONS` in the first program to `1_000` and to `2_000_000`, and time each `hash` call with `System.nanoTime()`. Work out how many guesses per second per core each setting allows an attacker with the same CPU.
2. Modify `verify` so that it rejects stored hashes with fewer than 600,000 iterations by returning a flag that says the hash needs upgrading, mirroring `upgradeEncoding`.
3. Your auth service runs on 4-core containers with 2 GiB of memory and must handle 40 logins per second at peak. Choose Argon2id parameters and explain the memory arithmetic.
4. Design the database column and upgrade plan for moving 5 million users from unsalted SHA-1 to Argon2id without waiting for every user to log in.

```quiz
Q: Two users choose the same password. With a correctly implemented Argon2id scheme, what do their stored hashes look like?
- [ ] Identical, because Argon2id is deterministic
- [x] Different, because each hash uses its own random salt
- [ ] Identical in the hash part but different in the parameters
> Argon2id is deterministic for a given password, salt and parameters, but the salt is random per password, so the outputs differ. Identical hashes for identical passwords is precisely the weakness of unsalted schemes.
```

```quiz
Q: A team raises bcrypt cost from 10 to 12. What happens to existing hashes?
- [ ] They are rehashed automatically when the encoder bean starts
- [ ] They stop verifying until users reset
- [x] They keep verifying at cost 10 and can be re-encoded at 12 when each user next logs in
> The cost is stored in each hash, so old rows verify with their own cost. Rehashing needs the plaintext, which is only available during a successful login, hence upgrade-on-login.
```

```quiz
Q: Which scenario does a pepper protect against that a salt does not?
- [ ] An attacker trying passwords through the login form
- [x] An attacker who has stolen the database but not the application's secrets
- [ ] An attacker who has full control of the application server
> Without the pepper key, the attacker cannot compute a single valid candidate, so offline guessing cannot begin. The login form is defended by rate limiting, and on a compromised server the pepper is in memory.
```

## Quick revision {#quick-revision}

- Store a slow, salted, one-way hash; never plaintext, never reversible encryption.
- Fast hashes (MD5, SHA-1, SHA-256) allow billions of guesses per second; salting alone does not fix that.
- Salt: random, 16 bytes, per password, stored with the hash; defeats rainbow tables, mass cracking and duplicate spotting; does not slow a targeted attack.
- Argon2id: memory-hard, RFC 9106, parameters `m`, `t`, `p`; OWASP floor about 19 MiB, `t=2`, `p=1`; tune by measurement; memory times concurrency must fit.
- bcrypt: cost is log2 of rounds, each +1 doubles time; OWASP minimum 10, 12+ common today; 72-byte input limit; about 4 KiB memory.
- Pepper: secret key outside the database, applied with HMAC before the slow hash; versioned for rotation; losing it locks out everyone.
- Spring: `PasswordEncoder.encode`, `matches`, `upgradeEncoding`; `DelegatingPasswordEncoder` with `{id}` prefix; `UserDetailsPasswordService` upgrades hashes on login.
- Surrounding controls: constant-time compare, generic errors, rate limiting, MFA, breached-password checks, no passwords in logs.

## Key takeaways {#key-takeaways}

- Password hashing exists to make offline guessing after a breach expensive, guess by guess and user by user.
- Use Argon2id for new systems, or bcrypt with a cost tuned to your hardware; never a general-purpose fast hash.
- Salts make each user a separate cracking job; work factors make each guess slow. You need both.
- A pepper adds protection against database-only leaks but brings key management and rotation work.
- Store parameters with each hash so you can strengthen settings over time and upgrade users on login.
- Hashing protects stored passwords only; rate limiting, MFA and breached-password checks defend the live login.
