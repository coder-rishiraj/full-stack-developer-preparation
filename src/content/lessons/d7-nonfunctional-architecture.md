---
summary: Security, privacy, cost and sustainability are not features you add to one component; they are properties of the whole system that are cheap to design in and very expensive to retrofit. This lesson teaches how to find threats with a threat model and trust boundaries, how zero trust and least privilege limit damage, how encryption and key management actually protect data, how to build retention and right-to-delete into the data architecture, and how to reason about cost and carbon as design constraints alongside latency and availability.
difficulty: advanced
minutes: 115
objectives:
  - Build a threat model for a system by drawing its data flows and trust boundaries and applying STRIDE to each crossing, then prioritise the mitigations
  - Explain zero trust and least privilege, and design workload and human access so that one stolen credential has a small blast radius
  - Choose encryption in transit, at rest and at the application level for a given threat, and implement envelope encryption with a key management service, including rotation and crypto-shredding
  - Design data retention and a deletion pipeline that honours right-to-delete requests across databases, caches, search, analytics and backups
  - Compare designs by cost per unit of work and by energy and carbon, and choose optimisations that cut cost and emissions without breaking latency or reliability targets
---

## Introduction

Most system design discussions centre on functional requirements and on the big non-functional ones: scale, latency and availability. A second group of non-functional requirements cuts across every box in the diagram: **security** (who can do what, and what an attacker can reach), **privacy** (what personal data you hold, for how long, and whether you can really delete it), **cost** (what each request, user and gigabyte costs, and whether the business model survives growth) and **sustainability** (how much energy and carbon the system uses per unit of useful work).

They are called **cross-cutting concerns** because no single component owns them. Encryption has to cover the load balancer, the service-to-service calls, the database files, the backups and the logs. A deletion request has to reach the primary database, three caches, a search index, the data warehouse and last month's backups. A cost problem can be a chatty service, an unbounded log retention policy or a cross-region replication stream. If one component gets it wrong, the system gets it wrong.

They also share a cost curve. Each is cheap at design time and expensive later. Adding per-tenant encryption keys to a system with a billion existing rows is a migration project. Discovering, after a regulator asks, that customer emails have been in plaintext logs for three years means searching every log store you have. Finding that your architecture costs more per user than users pay is a re-architecture, not a tuning exercise. That is why system design interviews for senior roles ask "how would you secure this?", "how do you handle deletion?" and "what does this cost?", and why good designs answer them before the first line of code.

This lesson covers six concerns. [[d7-threat-modeling|Threat modeling]] finds what can go wrong. [[d7-zero-trust|Zero trust and least privilege]] limit how far an attacker gets. [[d7-encryption-key-management|Encryption and key management]] protect data that is stolen or intercepted. [[d7-privacy-deletion|Privacy, retention and deletion]] keep the data you hold to what you need. [[d7-cost-performance|Cost versus performance]] and [[d7-sustainability|sustainability]] treat money and energy as design constraints with their own trade-offs.

## Before you start

- **Authentication and authorization** — identities, tokens, OAuth 2.0 and how a gateway checks them. See [[c9-authentication]], [[c9-oauth2]], [[c9-jwt]] and [[d6-authentication]].
- **TLS** — what the handshake establishes and what it protects. See [[c4-tls]] and [[c4-mtls]].
- **Secrets** — how applications receive passwords and keys without hard-coding them. See [[c9-secrets]].
- **The data path of a typical system** — databases, caches, queues, search, object storage and the warehouse; each is a place data lives. See [[d5-caching]], [[d5-queues]], [[d5-search]] and [[d5-object-storage]].
- **Capacity and utilisation** — servers, headroom and why idle capacity exists. See [[d4-performance-fundamentals]] and [[d8-utilization-headroom]].
- **Multi-region and residency** — where data is allowed to live. See [[d7-data-residency]].

## The intuition: running a hospital, not a house

A house has a front door with a lock, and once you are inside you can open every drawer. That is the old **perimeter model** of security: a firewall at the edge, and everything inside trusted. A hospital cannot work like that. Thousands of people move through it, including patients, visitors, contractors and staff from many departments. So a hospital identifies people at many doors, not only the front one; gives each badge access to only the wards and cabinets its owner needs; locks the drug cabinet separately and logs every opening; keeps patient files only as long as the law requires and shreds them afterwards; and watches its energy bill, because heating empty operating theatres is money that could treat patients.

Each of those habits maps to a section of this lesson. Finding where an intruder could slip in is threat modeling. Badges checked at every door, each opening only what its holder needs, is zero trust and least privilege. The locked, logged drug cabinet is encryption with a key held by a separate service. Shredding files on schedule is retention and deletion. The energy bill is cost and sustainability.

The analogy breaks in one useful place: in a hospital, a thief has to be physically present and can carry away only so much. In a software system an attacker can be anywhere, works at machine speed, and can copy everything they can read in seconds. That is why software designs assume a breach will happen somewhere and focus on making its reach small.

## Threat Modeling & Trust Boundaries {#d7-threat-modeling}

**Threat modeling** is a structured way to find what can go wrong with a system's security before an attacker does, and to decide what to do about it. It is done on the design, ideally before implementation, and revisited when the design changes. A useful framing asks four questions: what are we building, what can go wrong, what are we going to do about it, and did we do a good enough job?

### Step 1: draw the data flows

Start with a **data flow diagram**: the external actors (users, partners, attackers' entry points), the processes (services), the data stores, and the arrows that carry data between them. It does not need to be pretty; it needs to be complete enough that every place data enters, moves and rests is visible.

### Step 2: mark the trust boundaries

A **trust boundary** is a line in that diagram where the level of trust changes: data or requests cross from something you control less to something you control more, or from one owner to another. Typical boundaries are the internet to your edge, the edge to internal services, a service to its database, your system to a third-party API, one tenant's data to another's, and a user's browser to your backend. Threats concentrate at boundaries, because that is where input arrives that may be hostile and where a check is required.

```mermaid title="Data flows and trust boundaries for a document-sharing service"
flowchart LR
  U["Browser (untrusted)"] -->|"HTTPS, token"| G["API gateway"]
  subgraph B1["Your network"]
    G --> D["Document service"]
    D --> DB[("Metadata DB")]
    D --> S3[("Object storage")]
    D --> Q["Thumbnail queue"]
    Q --> W["Thumbnail worker"]
    W --> S3
  end
  P["Virus-scan vendor"] <-->|"file bytes"| W
```

Here the boundaries are: browser to gateway (everything from the browser is attacker-controlled), gateway to document service (is the identity forwarded trustworthy?), document service to storage (can one tenant's request read another tenant's objects?), the queue to the worker (the worker processes files uploaded by anyone, so a malicious file crosses into it), and the worker to the vendor (data leaves your control).

### Step 3: apply STRIDE at each boundary

**STRIDE** is a checklist of six threat categories, originally from Microsoft. Walking each one over each element and boundary is tedious, which is the point: it stops you from thinking only of the threats you happen to remember.

| Threat | Violates | Question to ask | Example in the diagram | Typical mitigation |
|---|---|---|---|---|
| **S**poofing | Authentication | Can someone pretend to be another user or service? | Forged token reaches the gateway | Verify token signature, issuer, audience; mTLS between services |
| **T**ampering | Integrity | Can data be modified in transit or at rest? | Worker overwrites another tenant's object | Scoped write permissions; signed URLs; checksums |
| **R**epudiation | Non-repudiation | Can someone deny doing something we can't disprove? | User claims they never shared a document | Append-only audit log with actor, time, action |
| **I**nformation disclosure | Confidentiality | Can data reach someone who should not see it? | Guessable document IDs expose other tenants' files | Object-level authorization; unguessable IDs; encryption |
| **D**enial of service | Availability | Can someone exhaust a resource? | Uploading a 5 GB "image" stalls workers | Size limits, timeouts, rate limits, queue isolation |
| **E**levation of privilege | Authorization | Can someone gain rights they were not given? | A crafted file exploits the image library to run code in the worker | Sandbox the worker, least-privilege role, patching |

The last row is a realistic and serious one: image and document parsing libraries have a long history of memory-safety bugs, and a worker that parses untrusted files is exactly where an attacker gets code execution. The mitigation is not "use a better library" alone but limiting what the worker can do if it is compromised: no network access except to storage, a role that can read only the incoming bucket and write only the thumbnails prefix, and no access to the metadata database at all.

### Step 4: prioritise and decide

A threat model can produce dozens of threats. Rank them by **likelihood** (how reachable is it, how skilled must the attacker be) and **impact** (what is lost: one user's data, all tenants' data, money, availability), and for each decide to **mitigate**, **eliminate** (remove the feature or data), **transfer** (to a vendor or insurer) or **accept** with a documented reason. Mitigations become tickets with owners, and some become tests: an automated check that tenant A's token cannot read tenant B's document turns a threat-model finding into a permanent guard. The API-specific threat checklist in [[c9-threat-model-apis]] and the OWASP categories in [[c9-owasp]] are good companions at this stage.

### Attack surface

A related idea is the **attack surface**: every entry point, interface and dependency an attacker could interact with. Reducing it is often the cheapest mitigation. Remove unused endpoints and admin panels, close ports, drop libraries you do not use, do not store data you do not need. A threat you eliminate needs no monitoring.

> [!TIP] Keep threat models alive
> A threat model in a wiki page that nobody updates rots within months. Tie it to the design document of each significant change: a new external integration, a new data store, a new trust boundary should each trigger a review of the affected part of the diagram.

```quiz
Q: In a threat model, why are trust boundaries the first place to look for threats?
- [ ] Because components inside a boundary cannot have security bugs
- [x] Because input crossing from a less trusted to a more trusted side may be hostile, so it is where checks are needed and most often missing
- [ ] Because STRIDE only applies to network connections
- [ ] Because encryption is only needed at boundaries
> A boundary is where control changes hands: the receiving side must not assume the input is well-formed or the caller is who it claims to be. Components inside a boundary can still have bugs, and STRIDE applies to stores and processes too, but boundary crossings are where missing authentication, validation and authorization checks concentrate.
```

## Zero Trust & Least Privilege {#d7-zero-trust}

**Zero trust** is a security model in which no request is trusted because of where it comes from on the network. Every request, from a user or a service, inside or outside the corporate network, is authenticated, authorized against policy, and encrypted, every time. **Least privilege** is the companion principle: every identity (person, service, job) gets only the permissions it needs for its task, for only as long as it needs them. Zero trust decides *whether to check*; least privilege decides *what the check allows*.

### Why the perimeter model failed

The perimeter model puts a firewall and a VPN at the edge of the network and trusts whatever is inside. It fails in three ways that have each caused large breaches. An attacker who gets one foothold inside, through a phished laptop, a vulnerable server or a compromised vendor connection, can move laterally to everything else. The "inside" no longer has a clear edge, with cloud services, remote employees, SaaS tools and partner integrations everywhere. And insiders, malicious or careless, are inside by definition.

Zero trust was popularised by Google's BeyondCorp work (published from 2014), which moved employee access from "on the corporate network" to "authenticated user on a managed, healthy device", and was standardised in NIST Special Publication 800-207 (2020).

### The principles in practice

1. **Strong identity for every caller.** Users authenticate with multi-factor authentication; services authenticate with **workload identities**: short-lived certificates or tokens issued to a specific service instance, not shared passwords. Mutual TLS (mTLS), where both sides present certificates, gives each service a cryptographic identity on every connection (see [[c4-mtls]]). A service mesh can issue and rotate these certificates automatically ([[d6-service-mesh]]).
2. **Authorize every request against policy.** A **policy decision point** evaluates "may identity X perform action Y on resource Z, given context C (device health, time, location, risk)?" and a **policy enforcement point** (gateway, sidecar proxy, the service itself) applies the answer. Network location is not part of the answer.
3. **Encrypt everything in transit**, including internal traffic, so that a foothold on the network does not let an attacker read or alter other traffic.
4. **Assume breach.** Design so that any single compromised component can reach as little as possible, and log enough to see what it did.

### Least privilege for services

Every service gets its own identity and a policy that lists the actions and resources it needs. A good policy language is **deny by default** (anything not explicitly allowed is refused) and lets an explicit deny override any allow, so that a broad grant can be fenced off from sensitive resources.

```js title="least-privilege.js"
// A tiny least-privilege policy check: deny by default, explicit deny wins.
const policies = {
  'svc:orders': [
    { effect: 'allow', action: 'db:read', resource: 'orders/*' },
    { effect: 'allow', action: 'db:write', resource: 'orders/*' },
    { effect: 'allow', action: 'queue:publish', resource: 'events/order-created' },
  ],
  'svc:reports': [
    { effect: 'allow', action: 'db:read', resource: '*' },
    { effect: 'deny', action: 'db:read', resource: 'payments/*' },
  ],
};

function matches(pattern, value) {
  return pattern === '*' || pattern === value ||
    (pattern.endsWith('/*') && value.startsWith(pattern.slice(0, -1)));
}

function authorize(identity, action, resource) {
  const rules = (policies[identity] ?? []).filter(
    (r) => r.action === action && matches(r.resource, resource));
  if (rules.some((r) => r.effect === 'deny')) return 'DENY (explicit)';
  if (rules.some((r) => r.effect === 'allow')) return 'ALLOW';
  return 'DENY (default)';
}

const checks = [
  ['svc:orders', 'db:write', 'orders/123'],
  ['svc:orders', 'db:read', 'payments/9'],
  ['svc:reports', 'db:read', 'orders/123'],
  ['svc:reports', 'db:read', 'payments/9'],
  ['svc:unknown', 'db:read', 'orders/123'],
];
for (const [who, action, res] of checks) {
  console.log(`${who.padEnd(12)} ${action.padEnd(9)} ${res.padEnd(11)} -> ${authorize(who, action, res)}`);
}
```

```output
svc:orders   db:write  orders/123  -> ALLOW
svc:orders   db:read   payments/9  -> DENY (default)
svc:reports  db:read   orders/123  -> ALLOW
svc:reports  db:read   payments/9  -> DENY (explicit)
svc:unknown  db:read   orders/123  -> DENY (default)
```

The orders service can write orders and publish one event type, and nothing else; asking for payments data is refused because nothing allows it. The reports service has a broad read grant, which is the kind of convenience permission that creeps into real systems, but an explicit deny keeps it out of payments. An unknown identity gets nothing. Cloud identity and access management systems such as AWS IAM evaluate policies with the same core rule (an explicit deny overrides any allow, and the default is deny), with many more condition types; see [[c15-iam-policies-least-privilege]].

The value of least privilege shows up after a compromise. If an attacker gets code execution in the reports service, they can read orders but not payments, cannot write anything, and cannot publish events. The **blast radius** of a stolen credential is the set of things it can do, and least privilege is how you make that set small.

### Least privilege for humans

People are the hardest identities to keep minimal, because their needs vary and broad access is convenient. Patterns that work:

- **No standing access to production data.** Engineers request access for a specific task, get it for a few hours, and it expires automatically (**just-in-time access**), with the request and approval logged.
- **Break-glass accounts** for emergencies: powerful, rarely used, heavily alarmed, with every use reviewed afterwards.
- **Separation of duties**: the person who writes a change is not the only one who can approve and deploy it; the team that manages encryption keys is not the team that reads the data.
- **Access reviews**: periodically remove permissions nobody used in 90 days. Unused permissions are pure risk.

### Credentials: short-lived beats well-guarded

A long-lived secret, such as a database password in a config file or a cloud access key on a laptop, is dangerous because it stays useful wherever it leaks: a log, a screenshot, a public repository. Zero-trust designs prefer credentials that **expire in minutes or hours** and are obtained by proving identity at runtime (an instance's platform identity, a Kubernetes service account token exchanged for a cloud role). A leaked one-hour token is a much smaller incident than a leaked permanent key. When long-lived secrets are unavoidable, they live in a secrets manager, are injected at runtime, and are rotated (see [[c9-secret-rotation]] and [[c15-secrets-runtime-inject]]).

```quiz
Q: An attacker compromises the reports service in the example above. What does least privilege achieve that a perimeter firewall alone would not?
- [ ] It prevents the compromise from happening
- [ ] It encrypts the payments table
- [x] It limits what the stolen identity can do: the attacker can read orders but cannot read payments or write anything
- [ ] It blocks all traffic from the reports service
> Least privilege does not stop the initial breach; it bounds the damage. A perimeter firewall would treat the compromised service as trusted because it is inside the network, letting the attacker reach any internal system. Encryption and network blocking are separate controls.
```

## Encryption & Key Management {#d7-encryption-key-management}

**Encryption** transforms data so that only holders of the right key can read it. **Key management** is everything around the keys: generating them, storing them so that they are harder to steal than the data, controlling and logging who may use them, rotating them, and destroying them. Encryption is easy to switch on and easy to get wrong in ways that protect nothing, so the first question is always: *which threat does this encryption defend against?*

### Where to encrypt, and what each layer protects

| Layer | Protects against | Does not protect against |
|---|---|---|
| **In transit** (TLS between client and edge, mTLS between services) | Eavesdropping and tampering on the network | A compromised endpoint; data at rest |
| **At rest, storage level** (encrypted disks, volumes, managed database storage) | Stolen disks, decommissioned hardware, snapshots copied by someone without key access | Anyone who can query the database or call the service: they see plaintext |
| **Application or field level** (the service encrypts specific fields before storing) | Database administrators, SQL injection that dumps tables, backups and replicas reaching the wrong hands | A compromised service that holds key access |
| **End-to-end** (only the users' devices hold keys) | The service operator itself | Features that need the server to read data (search, moderation, recovery) |

Storage-level encryption at rest is now a default in managed cloud services, and it is worth having, but it is easy to overestimate. When the database decrypts pages to answer queries, anyone who can query it sees plaintext. For highly sensitive fields, such as health notes, national identity numbers or bank account numbers, **application-level encryption** means a dump of the table, a misconfigured replica or a backup in the wrong bucket reveals only ciphertext.

For transport, use TLS 1.3 where possible (TLS 1.2 with modern cipher suites as a minimum) at the edge and mTLS between services, as described in [[c4-tls13-handshake]] and [[c4-encryption-transit]].

### Use authenticated encryption

Modern systems use **authenticated encryption**, which both hides the data and detects any modification. AES-256 in Galois/Counter Mode (**AES-GCM**) is the common choice. It takes a key, a **nonce** (a number used once, 12 bytes for GCM), the plaintext, and optional **associated data (AAD)**: data that is not encrypted but is bound to the ciphertext, so decryption fails if it changes. The rule that must never be broken: **never reuse a nonce with the same key**. A repeated nonce in GCM leaks the relationship between the two plaintexts and lets an attacker forge messages. Random 12-byte nonces are safe up to a large but finite number of messages per key (NIST guidance limits random-nonce GCM to about 2^32 encryptions per key), which is one more reason to use many keys rather than one.

### Envelope encryption

Encrypting every record by calling a remote key service would be slow and would send all your data to that service. **Envelope encryption** solves this with two levels of key:

- A **key encryption key (KEK)**, also called a master key, lives inside a **key management service (KMS)**, often backed by a **hardware security module (HSM)**. It never leaves; you can only ask the KMS to use it, and every use is authorized and logged.
- **Data encryption keys (DEKs)** encrypt the actual data, locally and fast. Each DEK is stored next to the data in **wrapped** form, meaning encrypted by the KEK. To read data, the service asks the KMS to unwrap the DEK, then decrypts locally.

```java title="EnvelopeEncryption.java"
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

public class EnvelopeEncryption {
    static final SecureRandom RANDOM = new SecureRandom();

    // Stands in for a key management service: the master key never leaves it.
    static class Kms {
        private final SecretKey masterKey;
        Kms() throws Exception { masterKey = newAesKey(); }
        byte[] wrap(SecretKey dataKey) throws Exception {
            return seal(masterKey, dataKey.getEncoded(), "kek".getBytes());
        }
        SecretKey unwrap(byte[] wrapped) throws Exception {
            byte[] raw = open(masterKey, wrapped, "kek".getBytes());
            return new SecretKeySpec(raw, "AES");
        }
    }

    static SecretKey newAesKey() throws Exception {
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        return gen.generateKey();
    }

    // AES-256-GCM. Output = 12-byte random nonce followed by ciphertext and tag.
    static byte[] seal(SecretKey key, byte[] plain, byte[] aad) throws Exception {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);   // must never repeat for the same key
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        c.updateAAD(aad);          // bound to the record, not secret
        byte[] body = c.doFinal(plain);
        byte[] out = new byte[12 + body.length];
        System.arraycopy(nonce, 0, out, 0, 12);
        System.arraycopy(body, 0, out, 12, body.length);
        return out;
    }

    static byte[] open(SecretKey key, byte[] sealed, byte[] aad) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, sealed, 0, 12));
        c.updateAAD(aad);
        return c.doFinal(sealed, 12, sealed.length - 12);
    }

    public static void main(String[] args) throws Exception {
        Kms kms = new Kms();
        Map<String, byte[]> wrappedKeys = new HashMap<>(); // per-user data keys, stored wrapped
        Map<String, byte[]> records = new HashMap<>();

        for (String user : new String[] {"u1", "u2"}) {
            SecretKey dataKey = newAesKey();
            wrappedKeys.put(user, kms.wrap(dataKey));
            byte[] note = ("medical note for " + user).getBytes(StandardCharsets.UTF_8);
            records.put(user, seal(dataKey, note, user.getBytes()));
        }
        System.out.println("stored record bytes for u1: " + records.get("u1").length);
        System.out.println("wrapped data key bytes:     " + wrappedKeys.get("u1").length);

        // Read path: unwrap the user's data key, then decrypt locally.
        SecretKey k1 = kms.unwrap(wrappedKeys.get("u1"));
        System.out.println("u1 reads: " + new String(open(k1, records.get("u1"), "u1".getBytes()),
                StandardCharsets.UTF_8));

        // Moving u2's ciphertext onto u1's row fails: the AAD no longer matches.
        try {
            open(k1, records.get("u2"), "u1".getBytes());
        } catch (Exception e) {
            System.out.println("swapped record rejected: " + e.getClass().getSimpleName());
        }

        // Crypto-shredding: delete u2's wrapped key and every copy of u2's data
        // (including old backups) becomes unreadable.
        wrappedKeys.remove("u2");
        System.out.println("u2 key present after erasure: " + wrappedKeys.containsKey("u2"));
    }
}
```

```output
stored record bytes for u1: 47
wrapped data key bytes:     60
u1 reads: medical note for u1
swapped record rejected: AEADBadTagException
u2 key present after erasure: false
```

Walk through it. The `Kms` class stands in for a real key service: its master key is a private field that no other code touches, and the only operations are `wrap` and `unwrap`. Each user gets a fresh 256-bit DEK; the program stores only the wrapped DEK, never the plain one. The stored record is 47 bytes: a 12-byte nonce, the 19-byte note, and GCM's 16-byte authentication tag. The wrapped key is 60 bytes for the same reason: 12 + 32 + 16.

The AAD is the user ID. It is not secret, but it ties the ciphertext to its row: when the program tries to decrypt `u2`'s record while claiming it belongs to `u1`, GCM's tag check fails with `AEADBadTagException` (in this run the key was also wrong, but the AAD check alone would reject a record moved between rows that share a key). This defends against an attacker with write access to the database who swaps encrypted fields between rows.

The design gives four properties. Bulk encryption is local and fast. The KMS sees only small key-wrapping calls, and those calls are an audit trail of every time someone decrypted a user's data. Stealing the database gives the attacker ciphertext and wrapped keys, which are useless without KMS permission. And deleting a key destroys the data it protects, which is the next idea.

### Crypto-shredding

**Crypto-shredding** deletes data by deleting its key. If every user (or tenant) has their own DEK, deleting the DEK makes every copy of that user's encrypted data unreadable: in the primary database, in replicas, in the data warehouse and in backups taken months ago, without having to find and rewrite each copy. It is one of the few practical ways to honour deletion in immutable backups, which the privacy section returns to. Its limits: the key must truly be gone (including from caches and key backups), and only data that was encrypted under that key is covered. Plaintext copies in logs or exports are not.

### Rotation and key hierarchy

Keys are **rotated** so that a leaked key exposes a bounded amount of data and so that old keys can be retired. Envelope encryption makes rotation cheap at the top: rotating the KEK means the KMS creates a new key version for new wraps, while old versions remain available to unwrap old DEKs. Data does not have to be re-encrypted. Re-wrapping each DEK under the new KEK version is a small job; re-encrypting the data itself under a new DEK is needed only if a DEK may have leaked. Managed key services can rotate KEKs automatically on a schedule.

For multi-tenant systems, a common hierarchy is one KEK per tenant (or per region, for residency) and one DEK per tenant per table or per object. Enterprise customers sometimes require **customer-managed keys**: the KEK lives in the customer's own KMS account, so the customer can revoke your access to their data at any time.

### Related tools that are not encryption

- **Hashing** is one-way: you cannot get the data back. Use it for passwords (with a slow, salted algorithm like Argon2id or bcrypt; see [[c9-password-hashing]]), not for data you need to read.
- **Tokenisation** replaces a sensitive value (a card number) with a random token, and keeps the mapping in a separate, tightly controlled vault. Systems that hold only tokens fall outside the scope of many card-data security requirements, which is why payment systems use it.
- **Pseudonymisation** replaces direct identifiers with stable random IDs, so analytics can work without names and emails; the mapping is held separately.

```quiz
Q: A team turns on storage-level encryption at rest for its managed database and declares customer health notes "encrypted". Which attack does this NOT protect against?
- [ ] A stolen physical disk from the provider's data centre
- [ ] A copied storage snapshot opened in an account without access to the key
- [x] A SQL injection bug that lets an attacker run SELECT queries through the application
- [ ] A decommissioned drive that was not wiped
> Storage-level encryption is transparent to anyone who can query the database: the engine decrypts pages to answer queries. SQL injection runs queries as the application, so it sees plaintext. Application-level encryption of the notes field, with keys in a KMS, would leave the injected query returning only ciphertext.
```

## Privacy, Retention & Right to Delete {#d7-privacy-deletion}

**Privacy by design** means building systems that collect, keep and expose as little personal data as possible, for clear purposes, and that can prove they did. Two architectural pieces carry most of the weight: a **retention policy** that decides how long each kind of data is kept and enforces it automatically, and a **deletion pipeline** that can remove one person's data from every system when they ask. Laws make both concrete. The EU's GDPR gives people a **right to erasure** (Article 17) in many circumstances and expects controllers to respond to requests without undue delay, normally within one month; California's privacy law (CCPA, as amended by CPRA) gives consumers a right to delete; and many other jurisdictions have similar rights. The details and exceptions are legal questions; the ability to find and delete a person's data is an engineering one.

### Collect less, keep less

The easiest data to protect and delete is data you never stored. **Data minimisation** asks of every field: what is it for, and do we need it in this form? A birth date may be needed only as "over 18: yes"; an IP address may be needed for a week of abuse detection, not for ever; a full card number is never needed if a payment provider's token will do. **Purpose limitation** adds that data collected for one purpose (delivery) is not quietly reused for another (marketing profiling) without a basis.

**Data classification** makes this operational. Each field in each schema gets a class, for example public, internal, personal, sensitive personal (health, biometrics, government IDs), and secret (credentials). Classes drive rules: sensitive personal data is encrypted at the field level, never logged, retained for at most a defined period, and accessible only through audited paths. Without classification, nobody can answer "where do we store email addresses?", which is the first question every deletion request asks.

### Retention: deletion by default

A **retention schedule** lists each data category, how long it is kept, and why. Examples: raw request logs for 30 days, security audit logs for a year, order records for the period tax law requires, chat messages until the user deletes them or closes the account, analytics events for 13 months in raw form then only as aggregates.

Retention must be **enforced by the system**, not by a yearly clean-up project. Tools: time-to-live (TTL) settings on key-value stores and caches; partitioning tables by time so that expiring a month is dropping a partition instead of deleting a billion rows; object storage lifecycle rules that delete or move objects after a set age ([[d5-data-lifecycle]] and [[d5-retention]]); log pipelines with retention per index. A **legal hold** overrides retention for specific data involved in litigation or investigation, and the system needs a way to apply it without disabling deletion for everyone.

### The deletion pipeline

A user's data is rarely in one table. A typical service has it in the primary database, a few other services' databases, caches, the search index, object storage (uploaded files), queues and streams, the data warehouse, machine-learning features, logs, and backups. A reliable deletion design treats deletion as a **workflow** with an owner, not as a `DELETE` statement.

```mermaid title="Right-to-delete as an orchestrated workflow"
flowchart LR
  R["Deletion request (verified identity)"] --> O["Deletion orchestrator: record request, start clock"]
  O --> E["Publish user-deleted event"]
  E --> S1["Accounts service: delete rows"]
  E --> S2["Orders service: anonymise, keep tax fields"]
  E --> S3["Files: delete objects"]
  E --> S4["Search: remove documents"]
  E --> S5["Warehouse: delete or pseudonymise"]
  S1 & S2 & S3 & S4 & S5 --> C["Confirmations back to orchestrator"]
  O --> K["Destroy user's data key (crypto-shred backups)"]
  C --> V["Verify, then report completion"]
```

The pieces and why they exist:

- **Verified request and a durable record.** Deletion is destructive and irreversible, so the request is authenticated (an attacker must not be able to delete someone else's account) and recorded with a deadline.
- **A grace period** (for example 14–30 days in which the account is deactivated and the user can cancel) protects against mistakes and account takeover, and is common practice, provided the total stays within the legal deadline.
- **Fan-out by event.** Every system that stores personal data subscribes to a `user-deleted` event and is responsible for its own data. This scales with the number of services and keeps knowledge of each schema with its owner. New services must be added to the subscriber list as part of their launch checklist.
- **Delete versus anonymise.** Some records must be kept for other legal reasons, such as invoices for tax. Those are **anonymised**: personal fields removed or replaced, the business facts (amount, date, tax) retained.
- **Confirmation and verification.** Each subscriber reports completion; the orchestrator tracks the request until every system confirms, retries failures and alerts on overdue requests. Periodic **verification jobs** search for identifiers of deleted users in stores that should no longer contain them.
- **Derived data.** Caches expire by TTL or are invalidated by the event; search documents are removed; aggregates that cannot identify the person can stay; machine-learning models trained on the person's data are a hard, open question, which is one reason sensitive data is often excluded from training sets.
- **Backups.** Rewriting old backups to remove one person is usually impractical. The two accepted approaches are short backup retention (deleted data disappears when the backups containing it expire, with a process to re-delete it if a backup is ever restored), and crypto-shredding (per-user keys make the backed-up ciphertext unreadable immediately).

### Logs and other quiet copies

Logs are where personal data hides most often: request bodies, query strings with emails, error messages with addresses. Deleting a user from a petabyte of logs is rarely feasible, so the design goal is to keep personal data out of logs in the first place: structured logging with allow-listed fields ([[c16-structured-logging]]), automatic redaction of known patterns, user IDs (pseudonymous) instead of emails, and short retention for any log that might still contain personal data.

### Soft delete is not deletion

Many applications implement "delete" as a flag (`deleted_at` is set and queries filter it out). That is useful for undo and for the grace period, but the data is still there, in the database, replicas, backups and every export. A privacy-grade deletion eventually **hard-deletes** or anonymises, and the design should name when.

```quiz
Q: A company receives a valid erasure request. Its nightly database backups are kept for 35 days and cannot be edited. Which approach is generally considered acceptable?
- [ ] Do nothing until the backups expire, and also skip deleting from the live database
- [ ] Restore each of the 35 backups, delete the user, and re-create them, every time
- [x] Delete from live systems now, let backups expire on their 35-day schedule, and re-apply the deletion if a backup is ever restored; or crypto-shred the user's key so backed-up copies are unreadable immediately
- [ ] Mark the user as deleted with a flag and keep all data for audit
> Live data must be deleted promptly. Backups are commonly handled by bounded retention plus a process that re-applies deletions on restore, or by crypto-shredding where per-user keys exist. Rebuilding backups for each request is impractical and risky, and a soft-delete flag keeps all the personal data.
```

## Cost vs Performance Optimization {#d7-cost-performance}

**Cost versus performance optimisation** is the practice of choosing designs that meet latency, throughput and availability targets at the lowest sustainable cost, and of knowing what each extra unit of performance costs. Cost is a non-functional requirement like any other: a design that meets every latency target but costs more per user than users pay has failed. In interviews and in production, the useful framing is **unit economics**: cost per request, per active user, per order, per gigabyte stored, tracked over time.

### Where the money goes

| Cost driver | Scales with | Common surprise |
|---|---|---|
| Compute (servers, containers, functions) | Peak load, utilisation, instance type | Paying for peak capacity 24 hours a day; idle non-production environments |
| Storage | Bytes × time × storage class × replicas | Logs and backups kept for ever; three replicas of cold data on fast disks |
| Data transfer | Bytes leaving a zone, region or the provider | Cross-zone and cross-region traffic is billed per gigabyte; internet egress costs more |
| Managed services | Requests, provisioned capacity | Per-request pricing that is cheap at low volume and expensive at high volume |
| Observability | Log volume, metric cardinality, trace sampling | Logging every request body; high-cardinality labels |
| People | Number of systems to operate | A cheaper self-hosted component that needs a dedicated team |

The last row matters in design reviews: a design that saves 20% of the infrastructure bill but needs two more engineers to operate it may cost more overall.

### The performance-cost curve

Performance improvements get more expensive the further you push them. Moving p99 latency from 800 ms to 200 ms might need a cache and a query fix. Moving it from 200 ms to 50 ms might need data in every region and memory-resident storage. Each additional nine of availability typically needs another layer of redundancy (another zone, another region) and the people and drills to make failover real (see [[d4-availability]]). The design question is not "fast or cheap" but "what does the user or business gain from the next step, and what does it cost?". A 50 ms improvement on a checkout page may be worth a lot; the same improvement on a nightly report is worth nothing.

### A worked comparison: when a cache pays for itself

Caching is often presented as a performance tool. It is equally a cost tool, because a cache hit is far cheaper to serve than a database read.

```js title="cache-cost.js"
// Monthly cost of serving a read-heavy API, with and without a cache.
// Prices are illustrative inputs, not any provider's price list.
const readsPerSecond = 100_000;
const secondsPerMonth = 30 * 24 * 3600;
const monthlyReads = readsPerSecond * secondsPerMonth;

const dbReadsPerNodePerSecond = 5_000;   // at the utilisation we allow
const dbNodeMonthly = 1_200;             // dollars
const cacheNodeMonthly = 400;            // dollars, one node holds the hot set
const cacheNodes = 3;                    // replicas for availability

function plan(hitRatio) {
  const dbReads = readsPerSecond * (1 - hitRatio);
  const dbNodes = Math.max(2, Math.ceil(dbReads / dbReadsPerNodePerSecond)); // 2 for HA
  const cache = hitRatio > 0 ? cacheNodes * cacheNodeMonthly : 0;
  const total = dbNodes * dbNodeMonthly + cache;
  return { dbNodes, total, perMillion: total / (monthlyReads / 1e6) };
}

console.log(`monthly reads: ${(monthlyReads / 1e9).toFixed(1)} billion`);
for (const hit of [0, 0.8, 0.95, 0.99]) {
  const p = plan(hit);
  console.log(`hit ${String(hit * 100).padStart(2)}%: db nodes ${String(p.dbNodes).padStart(2)}, ` +
    `$${p.total.toLocaleString('en-US')}/month, $${p.perMillion.toFixed(3)} per million reads`);
}
```

```output
monthly reads: 259.2 billion
hit  0%: db nodes 20, $24,000/month, $0.093 per million reads
hit 80%: db nodes  4, $6,000/month, $0.023 per million reads
hit 95%: db nodes  2, $3,600/month, $0.014 per million reads
hit 99%: db nodes  2, $3,600/month, $0.014 per million reads
```

The numbers are made-up inputs, but the shape is general. Without a cache, 100,000 reads per second need 20 database nodes. An 80% hit ratio cuts that to 4 nodes, and the cache costs far less than the 16 nodes it replaces, so total cost falls by three quarters while latency also improves. Going from 95% to 99% saves nothing here, because the database is already at its minimum of two nodes for availability: past that point, raising the hit ratio buys latency, not money. That is the general lesson: find the **binding constraint** (here, the high-availability floor) and stop optimising cost where it no longer moves.

The cache also changes the failure mode: if it is lost, 100,000 reads per second hit a database sized for 5,000, which is the cache-stampede problem of [[d5-cache-stampede]]. Cost optimisation that removes headroom has to be checked against failure scenarios.

### Levers, roughly in order of effort

1. **Turn off what is not used.** Idle environments, orphaned volumes and snapshots, forgotten test clusters. Pure savings.
2. **Right-size.** Instances chosen at launch "to be safe" often run at 10–20% utilisation. Measure and shrink.
3. **Scale with demand.** Autoscaling for daily patterns; scheduled scale-down for non-production at night and weekends.
4. **Buy capacity smarter.** Committed-use or reserved pricing for the steady baseline, on-demand for the variable part, spot or preemptible capacity for interruptible batch work (it can be reclaimed at short notice, so the work must checkpoint and retry).
5. **Store smarter.** Lifecycle policies move cold objects to cheaper storage classes; compress; shorten retention of logs and raw events ([[d8-retention-tiers]]).
6. **Move fewer bytes.** Keep chatty services in the same zone where availability allows, compress responses, serve static content from a CDN, avoid replicating data to regions that never read it.
7. **Change the architecture.** Batch instead of per-event processing, cache hot reads, precompute expensive views, choose a cheaper storage engine for the access pattern ([[d5-sql-vs-nosql]]).

### Making cost visible

Cost becomes an engineering concern only when engineers can see it. Practices often grouped under **FinOps**: tag every resource with its team and service so the bill can be broken down; publish cost per service and per unit of work on the same dashboards as latency; set budgets with alerts; and review the cost impact of designs before launch, using estimates like those in [[d8-cost-envelope]].

```quiz
Q: In the cache example, why does increasing the hit ratio from 95% to 99% not reduce the monthly cost?
- [ ] Because caches stop working above 95%
- [x] Because the database is already at its minimum of two nodes required for availability, so fewer database reads no longer remove any nodes
- [ ] Because cache nodes become more expensive at higher hit ratios
- [ ] Because the number of monthly reads increases
> At 95%, only 5,000 reads per second reach the database, which one node could serve, but the design keeps two for availability. At 99% it is still two. The higher hit ratio still improves average latency, but the cost has hit a floor set by a different requirement.
```

## Sustainability & Resource Efficiency {#d7-sustainability}

**Sustainability** in system design means delivering the same useful work with less energy and lower carbon emissions, and **resource efficiency** is the engineering route there: using fewer servers, less storage and less network transfer per unit of work. Data centres use a significant amount of electricity worldwide, and that share is growing with AI workloads; for many companies, cloud usage is a meaningful part of their reported emissions. The good news for designers is that most sustainability levers are also cost levers.

### What determines a system's carbon

A useful model, used by the Green Software Foundation's **Software Carbon Intensity (SCI)** specification, is:

*carbon per unit of work = (energy used × carbon intensity of the electricity + embodied carbon of the hardware) ÷ units of work*

- **Energy** depends on how many machines run, how busy they are, and how efficient the hardware and code are.
- **Carbon intensity** is grams of CO2-equivalent per kilowatt-hour of electricity. It varies enormously by location (grids heavy in hydro, nuclear, wind or solar versus coal and gas) and by time of day as the mix changes.
- **Embodied carbon** is the emissions from manufacturing the servers, a share of which is attributed to each hour they are used. Keeping hardware busy spreads that cost over more work.
- **Units of work** (per request, per user, per transaction) make the number comparable over time as the system grows.

Data centres also spend energy on cooling and power distribution, measured by **power usage effectiveness (PUE)**: total facility energy divided by IT equipment energy. Large cloud data centres typically report values close to 1.1, while older on-premises rooms are often well above that.

### The levers

```js title="carbon-levers.js"
// Same nightly batch job, scheduled in different places and times.
// Software Carbon Intensity style: carbon = energy x grid intensity (+ embodied).
const jobEnergyKwh = 400; // measured or estimated energy of one run

const options = [
  { where: 'region A, 19:00 (evening peak)', gCo2PerKwh: 450 },
  { where: 'region A, 03:00 (wind at night)', gCo2PerKwh: 250 },
  { where: 'region B, any time (hydro-heavy)', gCo2PerKwh: 40 },
];
for (const o of options) {
  const kg = (jobEnergyKwh * o.gCo2PerKwh) / 1000;
  console.log(`${o.where.padEnd(34)} ${String(kg).padStart(4)} kg CO2e per run`);
}

// Utilisation matters as much as placement: idle servers still draw power.
const idleWatts = 100, peakWatts = 300;
function wattsAt(util) { return idleWatts + (peakWatts - idleWatts) * util; }
const work = 10; // units of work per hour that one fully busy server can do
for (const util of [0.1, 0.5]) {
  const servers = Math.ceil(100 / (work * util)); // 100 units of work per hour
  const kw = (servers * wattsAt(util)) / 1000;
  console.log(`utilisation ${util * 100}%: ${servers} servers, ${kw.toFixed(1)} kW`);
}
```

```output
region A, 19:00 (evening peak)      180 kg CO2e per run
region A, 03:00 (wind at night)     100 kg CO2e per run
region B, any time (hydro-heavy)     16 kg CO2e per run
utilisation 10%: 100 servers, 12.0 kW
utilisation 50%: 20 servers, 4.0 kW
```

The intensities are illustrative, but the ratios are realistic. The first half shows **carbon-aware scheduling**: the same job, with the same energy, emits less when run when or where the grid is cleaner. Moving in time (**time shifting**) suits flexible batch work such as training runs, report generation, backups and reindexing. Moving in space (**location shifting**) suits work without data residency or latency constraints. Grid-intensity data is available from grid operators and commercial services, and some cloud providers publish carbon information per region.

The second half shows why **utilisation** is the biggest lever for most systems. Servers draw a large share of their peak power even when idle (this example uses one third). Doing the same work on 100 servers at 10% utilisation uses three times the power of 20 servers at 50%, and also means five times as much hardware whose manufacturing emissions are attributed to the system. Right-sizing, autoscaling and consolidation cut energy and cost together.

Other levers:

- **Efficient code and hardware.** Profiling a hot path, choosing efficient serialisation, and using more energy-efficient processors (cloud providers' ARM-based instances are often marketed as more efficient per unit of work) reduce energy per request.
- **Store and move less.** Every byte stored is replicated and kept on powered disks; every byte sent crosses networks. Retention policies, compression, caching at the edge and avoiding unnecessary cross-region replication all help, and they are the same actions the privacy and cost sections recommend.
- **Demand shaping.** Lower video quality by default on mobile networks, fewer background refreshes, batching notifications. Product decisions can cut more energy than infrastructure tuning.

### Tensions and honest accounting

Sustainability is not free of trade-offs. Redundancy for availability (a warm standby region, N + 1 capacity) is energy used for insurance; the right answer is not to drop it but to size it deliberately, as [[d7-multi-region]] shows. Moving work to a clean-grid region may add latency or conflict with residency. Measurement is also imperfect: cloud providers' carbon reports use different methodologies and delays, and "market-based" accounting (counting renewable energy purchases) gives different numbers from "location-based" accounting (the actual grid mix). A practical approach is to use energy and resource proxies you can measure now, such as CPU-hours, gigabyte-months and gigabytes transferred per unit of work, and treat carbon reports as a lagging check.

```quiz
Q: A batch analytics job has no latency requirement and no residency constraint. Which change is most likely to cut its carbon emissions the most, without changing the code?
- [ ] Running it more often so each run is smaller
- [ ] Adding a warm standby region for it
- [x] Running it in a region and at times where the electricity's carbon intensity is low
- [ ] Increasing its log retention to analyse it later
> Emissions are energy × carbon intensity. For flexible work, shifting to cleaner times and places can cut emissions several-fold without touching energy use. Running more often does not reduce total energy, a standby region adds energy, and longer log retention adds storage.
```

## Worked example: a telehealth platform

Bringing the six concerns into one design shows how they reinforce each other. The product is a telehealth platform: patients book video consultations, clinicians write notes, and prescriptions are sent to pharmacies. It runs in one country with two regions.

**Threat model.** Data flow: patient app → edge → appointments, video, notes and prescription services → databases and object storage → pharmacy partner API. Highest-ranked threats: information disclosure of clinical notes (one clinician reading another clinic's patients through guessable IDs), spoofing of the pharmacy callback endpoint (forged "prescription filled" messages), elevation of privilege through the document-upload parser, and repudiation of prescription edits. Mitigations: object-level authorization checks on every notes read with an automated cross-tenant test, signed and mTLS-authenticated partner callbacks, a sandboxed upload worker with a role limited to one bucket prefix, and an append-only audit log of every prescription change.

**Zero trust.** Every service has its own workload identity and mTLS; the notes service can read the notes database, and no other service can. Engineers have no standing access to production data; just-in-time access requires a ticket and expires after 4 hours. Clinician accounts use multi-factor authentication.

**Encryption.** TLS 1.3 at the edge, mTLS inside. Clinical notes and prescriptions are encrypted at the field level with per-patient DEKs wrapped by a per-region KEK in the KMS. Every unwrap is logged, so the audit trail shows every time a patient's notes were decrypted.

**Privacy and deletion.** Data classification marks notes and prescriptions as sensitive health data with a legally required retention period; they cannot be deleted on request before that period ends, but are deleted automatically afterwards. Marketing preferences and app analytics can be deleted on request through the event-driven deletion pipeline. Logs contain pseudonymous patient IDs only and are kept for 30 days. Backups are kept for 35 days; when a patient's records reach the end of retention, the patient's DEK is destroyed, which crypto-shreds the backed-up copies too.

**Cost.** Video is the dominant cost (transfer and media servers), so the design uses peer-to-peer video where networks allow and relays only when needed; recordings are not stored unless the clinician enables it. The notes database is small; its cost driver is the high-availability standby, which is required.

**Sustainability.** Nightly reporting and model training run in the region with lower grid intensity, during night hours; the media server fleet autoscales with the appointment schedule rather than running at peak all day.

## Failure walkthroughs: when a protection itself breaks

Cross-cutting controls are components too, and they fail. Each walkthrough below follows the telehealth design step by step.

**The KMS becomes unreachable for ten minutes.** (1) Requests for notes whose data keys are already unwrapped in a service's in-memory cache keep working, because decryption is local. (2) Cache misses need an unwrap call, which times out; the notes service returns an error for those reads rather than serving anything unencrypted, because sensitive data fails closed. (3) New notes cannot be written, since a fresh data key cannot be wrapped; the app queues the clinician's draft on the device and retries. (4) Alerts fire on unwrap error rate. (5) When the KMS returns, retries succeed. The design choice being tested is the cache lifetime: long enough to ride out short outages, short enough that revoking a key takes effect quickly.

**One subscriber of the deletion pipeline is down for two days.** (1) The orchestrator publishes `user-deleted`; four services confirm, the search indexer does not. (2) The event stays in the indexer's queue (or its retry schedule) because the indexer acknowledges only after deleting. (3) The orchestrator's overdue check flags the request after 24 hours and pages the search team. (4) When the indexer recovers it processes the backlog; the request completes on day three, inside the one-month deadline. Without per-subscriber confirmation, this deletion would have been reported complete while the person's documents were still searchable.

**A service's credential leaks into a public repository.** (1) Secret scanning detects it within minutes. (2) Because the credential is a short-lived token, it expires within the hour; if it were a long-lived key, the on-call engineer would revoke and rotate it now. (3) The audit log for that identity shows what it was used for since the leak. (4) Least privilege bounds the damage: the leaked identity belonged to the thumbnail worker, which can read one bucket prefix and nothing else. (5) The fix is permanent: the CI pipeline blocks commits containing secrets.

**The cost-optimised cache cluster fails at peak.** (1) The hit ratio drops from 95% to 0%. (2) The two database nodes sized for 5,000 reads per second receive 100,000. (3) Latency climbs, connection pools fill, and the API starts timing out. (4) Mitigations that should already exist: request coalescing and load shedding at the service, a cache with replicas across zones, and an alarm on hit ratio. The walkthrough is the reason a cost review must always ask "what does this look like when the cheap path fails?".

## In real systems

- **Security reviews** at large companies combine a lightweight threat model for every significant design with deeper reviews for high-risk systems (payments, identity, anything parsing untrusted files).
- **Workload identity and mTLS** are commonly provided by a service mesh or a platform identity system, so application teams get them without writing certificate code; SPIFFE is an open standard for such identities.
- **Cloud key management services** (AWS KMS, Google Cloud KMS, Azure Key Vault) implement the envelope pattern: the service generates a data key, returns it in plain and wrapped form, and the application stores the wrapped one. Managed databases and object storage use the same mechanism internally for encryption at rest.
- **Privacy engineering** teams in large companies build central deletion orchestration and data catalogues so that every new store is registered with its data classes and its deletion handler.
- **FinOps practices** (cost allocation by tags, unit-cost dashboards, commitment planning) are standard in organisations with large cloud bills; cost per request often appears next to latency in service reviews.
- **Cloud providers' well-architected frameworks** include security, cost optimisation and sustainability as named pillars, alongside reliability, performance and operations.

## Trade-offs and alternatives

| Concern | Stronger option | What it costs | When the lighter option is fine |
|---|---|---|---|
| Threat modeling | Full STRIDE per element, reviewed with security | Engineer time per design | Small internal tools: a quick boundary review |
| Zero trust | mTLS and per-request policy for every call | Platform work, latency of policy checks, certificate operations | Very small systems on one host or one private network, with a plan to evolve |
| Encryption | Field-level with per-tenant or per-user keys | KMS calls, inability to query encrypted fields, key operations | Non-sensitive data: storage-level encryption at rest |
| Deletion | Orchestrated pipeline plus crypto-shredding | Building and maintaining the workflow; per-user keys | Systems holding little personal data with short retention |
| Cost | Commitments, spot, aggressive right-sizing | Less flexibility, interruption handling, more monitoring | Early-stage systems where engineer time is scarcer than money |
| Sustainability | Carbon-aware scheduling, region choice | Scheduling complexity, possible latency | Latency-critical interactive paths: focus on utilisation instead |

Several of these pull in the same direction. Keeping less data reduces breach impact, deletion work, storage cost and energy at the same time. Higher utilisation saves money and carbon. Per-user keys give both a security audit trail and cheap deletion. The genuine tensions are mostly between these concerns and availability (redundancy costs money and energy) or latency (encryption and policy checks add work on the hot path).

## Common mistakes

- **Treating the network inside the firewall as trusted.** Internal services skip authentication "because they are internal". Fix: workload identity and mTLS, authorization at every service.
- **Encryption without a threat.** Turning on storage encryption and believing data is protected from application-level attacks. Fix: name the attacker for each layer; use field-level encryption for sensitive fields.
- **Keys next to the data.** Storing the encryption key in the same database or config file as the ciphertext. Fix: a KMS with separate permissions, and envelope encryption.
- **Reusing GCM nonces.** A counter that resets on restart, or a fixed nonce. Fix: random 12-byte nonces from a secure random generator, and key rotation well before volume limits.
- **Long-lived, broad credentials.** One cloud key with administrator rights used by several services. Fix: per-service roles with least privilege and short-lived credentials.
- **Deletion as a single `DELETE`.** Copies in caches, search, the warehouse, logs and backups remain. Fix: data catalogue, event-driven deletion with confirmation, backup strategy.
- **Personal data in logs.** Request bodies logged in full. Fix: structured logs with allow-listed fields and redaction.
- **Optimising cost without checking failure modes.** Removing the headroom that absorbs a cache failure or a region evacuation. Fix: compute capacity for the failure case before cutting.
- **Treating sustainability as separate from engineering.** Buying offsets while running servers at 10% utilisation. Fix: measure resource use per unit of work and reduce it first.

## Interview perspective

Interviewers rarely ask "design the security of X" in isolation. They ask, after the main design, "how would you secure this?", "how do you handle GDPR deletion?" or "this is expensive; how would you reduce cost?". Strong candidates answer with specific mechanisms tied to the design on the board, not generic lists.

> [!INTERVIEW] What a strong answer sounds like
> "The trust boundaries are the public API, the upload worker that parses user files, and the partner webhook. The worker is the riskiest, so it runs sandboxed with a role that can read only the incoming prefix and write thumbnails. Service-to-service calls use mTLS identities from the mesh, and each service's role is scoped to its own tables. Health notes are encrypted at the field level with per-patient data keys wrapped in KMS; that also gives us crypto-shredding for backups when retention ends. Deletion requests publish a user-deleted event that every store subscribes to, and the orchestrator tracks confirmations against the one-month deadline. Cost is dominated by video egress, so the first lever is peer-to-peer media with relays only as fallback."

Questions to be ready for:

- **"How would you secure service-to-service communication?"** Workload identities, mTLS, authorization per call, least-privilege roles, short-lived credentials, no shared secrets.
- **"Where would you encrypt, and how are keys managed?"** Layers versus threats; envelope encryption, KMS, rotation, per-tenant keys, audit of key use.
- **"A user asks to delete their account. Walk me through it."** Verified request, grace period, event fan-out, anonymise versus delete, derived data, backups, verification and deadlines.
- **"This design is too expensive. What would you change?"** Identify the dominant cost driver with numbers first; then the targeted lever (caching, tiering, commitments, transfer reduction), and check the failure case.
- **"How would you make this system greener?"** Utilisation and right-sizing first; carbon-aware scheduling for flexible work; storing and moving less.

Follow-ups that probe depth: "How do you rotate the master key without re-encrypting everything?", "How do you know every service actually deleted the data?", "What if the KMS is unavailable?" (cache unwrapped DEKs in memory for a bounded time; decide fail-closed for sensitive reads), "How do you stop a compromised CI pipeline from deploying to production?".

## Practice

### Easy: STRIDE one boundary

A mobile banking app calls `POST /transfers` through an API gateway to a transfers service, which writes to a database and calls a core banking system. For the boundary between the mobile app and the gateway, list one threat per STRIDE category and a mitigation for each.

> [!HINT] Hint
> Consider each letter as a question: could someone pretend, alter, deny, see, overwhelm or escalate at this exact crossing?

> [!HINT] Solution
> **Spoofing**: a stolen session token used from another device; mitigate with short-lived tokens, device binding, step-up authentication for transfers. **Tampering**: changing the amount or destination in transit; TLS, and server-side validation of every field against the authenticated user's accounts. **Repudiation**: a user claims they never made the transfer; audit log with device, IP, authentication method and a signed confirmation step. **Information disclosure**: enumerating account numbers through error messages; uniform errors, object-level authorization. **Denial of service**: flooding the endpoint; rate limits per user and device, WAF at the edge. **Elevation of privilege**: passing another customer's account as the source; the service checks ownership of the source account on every request rather than trusting the client.

### Medium: design key management for a multi-tenant SaaS

A document-collaboration SaaS has 5,000 tenants. Enterprise tenants want their documents encrypted with keys they can revoke. All tenants need deletion within 30 days of contract end, including from 60 days of backups. Documents are read 20,000 times per second at peak. Design the key hierarchy, the read path, how revocation and tenant deletion work, and what happens when the KMS is briefly unavailable.

> [!HINT] Hint
> Count KMS calls on the read path and find a way to avoid one per read.

> [!HINT] Solution
> **Hierarchy**: one KEK per tenant in the KMS; for enterprise tenants, the KEK lives in the customer's KMS account and grants your service permission to use it. Each document (or each tenant-month of documents) has a DEK, stored wrapped next to the document metadata. **Read path**: unwrapping per read would be 20,000 KMS calls per second; instead cache unwrapped DEKs in service memory for a few minutes, keyed by DEK ID, so KMS calls scale with distinct active documents and cache expiry, not with reads. **Revocation**: an enterprise customer removes your permission on their KEK; within the cache lifetime, no new unwraps succeed and their documents become unreadable. Document that bound (for example, five minutes). **Tenant deletion**: delete the tenant's rows and objects, and schedule deletion of the tenant's KEK (KMS products typically enforce a waiting period before key deletion, which fits within 30 days); backups encrypted with DEKs wrapped by that KEK become unreadable without having to edit them. **KMS outage**: reads continue for cached keys; new documents and cache misses fail closed (an error) rather than storing unencrypted data; alert, and keep the cache lifetime long enough to ride out short outages but short enough to honour revocation.

### Hard: cut a bill by 40% without hurting the SLO

A video-learning platform spends per month: $180,000 on compute for the API and transcoding (API fleet sized for peak all day; transcoding on on-demand instances), $90,000 on data transfer (videos served from origin storage; 30% of views come from a region without a nearby origin), $60,000 on storage (all transcoded renditions of every video kept in the hot storage class, including videos not watched in two years), and $40,000 on logging (full request logs kept 1 year). The SLO is 99.9% availability and p95 video start time under 2 seconds. Propose changes that cut the total of $370,000 by at least 40%, estimate each saving, and check each against the SLO.

> [!HINT] Hint
> Take each line item and ask which lever in the lesson applies. Estimate with round percentages; the target is about $150,000.

> [!HINT] Solution
> **Transfer ($90,000)**: put a CDN in front of video; with a typical 90%+ hit ratio on popular content, origin egress falls sharply and CDN delivery is cheaper per gigabyte at volume. Estimate a saving of about $40,000, and video start time improves for the distant region. **Transcoding**: move to spot instances with checkpointing and retries; transcoding is interruptible batch work. If transcoding is half of compute ($90,000), spot can save about 60%: roughly $50,000. The SLO is unaffected because transcoding is not on the viewing path; keep a small on-demand pool for urgent uploads. **API fleet**: autoscale with the daily pattern instead of running peak all day; if average load is about half of peak, save about 30% of $90,000: $25,000, keeping headroom for a zone failure. **Storage ($60,000)**: lifecycle rule moving renditions of videos unwatched for 90 days to an infrequent-access class and deleting rarely used renditions (keep the source and regenerate on demand): roughly 40%, $24,000; the first view of a cold video may start slower, so keep popular formats hot. **Logging ($40,000)**: keep 14 days of full logs, sample the rest, keep a year of aggregated metrics and security audit logs: about 70%, $28,000. Total ≈ $167,000, about 45%. Each change also reduces energy use, which supports the sustainability story.

## Quick revision {#quick-revision}

- Cross-cutting concerns (security, privacy, cost, sustainability) span every component and are cheap only when designed in.
- **Threat modeling**: draw data flows → mark **trust boundaries** → apply **STRIDE** (Spoofing, Tampering, Repudiation, Information disclosure, Denial of service, Elevation of privilege) → rank by likelihood × impact → mitigate, eliminate, transfer or accept. Shrink the **attack surface**.
- **Zero trust**: no trust from network location; authenticate, authorize and encrypt every request (NIST SP 800-207). Workload identity via mTLS; policy decision and enforcement points; assume breach.
- **Least privilege**: deny by default, explicit deny wins; per-service roles; just-in-time human access; break-glass; short-lived credentials beat long-lived secrets.
- Encryption layers: **in transit** (network), **at rest** (stolen media), **field level** (DB dumps, admins, injection), **end-to-end** (the operator). Name the threat for each.
- **AES-GCM**: authenticated; 12-byte nonce never reused per key; AAD binds context. **Envelope encryption**: DEKs encrypt data locally, KEK in KMS wraps DEKs; rotation re-wraps, not re-encrypts.
- **Crypto-shredding**: delete a per-user key to make all copies (including backups) unreadable.
- Privacy: **minimise**, classify, retention schedules enforced by TTLs, partitions and lifecycle rules; legal holds.
- **Deletion pipeline**: verified request → grace period → event fan-out → delete or anonymise → confirmations → verification; backups by expiry or crypto-shredding. Soft delete is not deletion; keep personal data out of logs.
- Cost: **unit economics**; drivers are compute, storage, transfer, managed services, observability, people. Performance gets more expensive per step; find the binding constraint.
- Cost levers: turn off idle, right-size, autoscale, commitments and spot, storage tiers, move fewer bytes, cache, re-architect. Check failure-case headroom.
- Sustainability: carbon ≈ energy × grid intensity + embodied; **utilisation** is the biggest lever; time- and location-shift flexible work; store and move less; PUE for facilities.

## Key takeaways {#key-takeaways}

- Security, privacy, cost and sustainability belong in the design from the start, because each is a property of every component and each is far more expensive to retrofit.
- Threat modeling turns "is it secure?" into a concrete list: draw the data flows, find the trust boundaries, ask the six STRIDE questions at each, and fix the highest-risk threats first.
- Zero trust and least privilege assume a breach will happen and make its reach small: every request is authenticated and authorized, and every identity can do only what its job needs.
- Encryption protects against specific threats only; envelope encryption with a KMS gives fast local encryption, central control and audit of key use, cheap rotation and deletion by destroying keys.
- Deletion is a workflow across every place data lives, including caches, search, analytics and backups; collecting and keeping less data makes it, and everything else, easier.
- Cost and carbon are both driven mostly by how much hardware runs and how busy it is, so measuring per unit of work and raising utilisation improves both, provided the headroom needed for failures stays in place.
