---
summary: The OWASP Top 10 is the industry's shared list of the most serious web application risks. You will learn what it is and how to use it, then go deep on the two risks that matter most to backend engineers, broken access control and cryptographic failures, and on the practices that tie security together: layered defences, security response headers and threat modeling an API.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what the OWASP Top 10 is, how it is compiled, and how to use it without treating it as a checklist
  - Detect and fix broken access control, including IDOR, missing function-level checks and mass assignment, in a Spring API
  - Identify cryptographic failures in transport, storage and key handling and choose correct replacements
  - Design layered controls from the gateway to the database so that one failure does not become a breach
  - Configure security response headers in Spring Security and threat-model an API with STRIDE
---

## Introduction

Most security breaches in web applications are not clever. They are the same handful of mistakes, repeated in new code every year: an endpoint that returns any order whose id you type, a query built by string concatenation, a password stored with MD5, a debug endpoint left on in production. The **Open Worldwide Application Security Project (OWASP)**, a non-profit foundation (the name used "Web" until 2023), exists to collect what is known about those mistakes and publish free guidance on avoiding them.

Its best-known document is the **OWASP Top 10**: a ranked list of the ten most critical categories of web application security risk, compiled from vulnerability data contributed by security firms and from a community survey, and revised every few years. It gives developers, architects, testers and auditors a shared vocabulary. When a reviewer writes "A01 on `/orders/{id}`", everyone knows the claim: a user can reach data or actions they should not.

This lesson uses the Top 10 as a map. It explains the list as a whole, then teaches in depth the two categories backend engineers deal with every day, **broken access control** and **cryptographic failures**, followed by three practices that cut across all categories: **defense in depth**, **security response headers**, and **threat modeling** an API before it is built. Injection has its own lesson ([[c9-sql-injection]]), as do [[c9-xss]], [[c9-csrf]] and [[c9-cors-security]].

## Before you start

- **Authentication vs authorization** — knowing who a user is versus deciding what they may do. See [[c9-authentication]] and [[c9-authz-after-authn]].
- **Spring Security's filter chain and method security** — where checks run in a request. See [[c9-spring-security]] and [[c9-security-filter-chain]].
- **HTTP and TLS** — requests, headers and what HTTPS protects. See [[c4-headers]] and [[c4-tls]].
- **Password hashing** — referenced from the cryptography section. See [[c9-password-hashing]].

## The intuition

Think of a hospital. The Top 10 is the list of the incidents that most often hurt patients: wrong medication, infections, falls. It does not tell a surgeon how to operate, and a hospital that only prevents those ten incidents is not safe. But a hospital that ignores them will certainly hurt people. Defense in depth is the hospital's layering: a pharmacist checks the doctor's prescription, a nurse checks the wristband, the pump refuses an impossible dose. No single check is perfect, so several independent ones are stacked. Threat modeling is the meeting before a new ward opens, where staff walk through what could go wrong.

## The OWASP Top 10

The 2021 edition is the one most material, tooling and interview questions refer to, and its numbering is used throughout this curriculum:

| 2021 | Category | Typical backend example |
|---|---|---|
| A01 | Broken Access Control | `GET /orders/1002` returns another user's order |
| A02 | Cryptographic Failures | Passwords in MD5, plain HTTP inside the network |
| A03 | Injection | SQL built by concatenating request parameters |
| A04 | Insecure Design | Password reset with guessable codes and no rate limit |
| A05 | Security Misconfiguration | Actuator endpoints exposed, default credentials, verbose errors |
| A06 | Vulnerable and Outdated Components | A library with a known remote-code-execution flaw |
| A07 | Identification and Authentication Failures | No brute-force protection, session fixation |
| A08 | Software and Data Integrity Failures | Unsigned artifacts, unsafe deserialization, compromised CI |
| A09 | Security Logging and Monitoring Failures | No alert when one IP fails 10,000 logins |
| A10 | Server-Side Request Forgery (SSRF) | A "fetch this URL" feature that reaches cloud metadata |

OWASP published a **2025 edition** that reshuffles this. Broken Access Control stays at A01 and absorbs SSRF; Security Misconfiguration rises to A02; a new Software Supply Chain Failures category broadens A06; Cryptographic Failures moves down to A04; and a new category covers mishandling of exceptional conditions (failing open, leaking details in errors). Check the official site for exact names and order when you need them; the categories themselves, and the controls in this lesson, are the same in substance.

### How to use the list well

Each category maps to many **Common Weakness Enumeration (CWE)** entries, the standard catalogue of weakness types that scanners and vulnerability reports use. That mapping is what lets a static analysis finding labelled CWE-639 ("Authorization Bypass Through User-Controlled Key") roll up to A01.

The Top 10 is an awareness document, not a standard. It is deliberately short, and it says nothing about business-logic flaws specific to your product (a coupon that can be applied twice, a refund for more than was paid). For verifiable requirements, OWASP publishes the **Application Security Verification Standard (ASVS)**, a detailed checklist at three assurance levels; for how-to guidance, the **OWASP Cheat Sheet Series**; for APIs, the separate **OWASP API Security Top 10** (2023 edition), covered in the threat-modeling section. The strongest use of the Top 10 is as a prompt in design review: for each new feature, walk the categories and ask how each could apply.

## Broken Access Control (A01) {#c9-owasp-broken-access-control}

**Access control** (authorization) is the enforcement of who may do what to which resource. It is broken when a user can act outside their intended permissions: read another user's data, change someone else's record, or call an administrator function. It has been the number-one category since 2021 because it is common, easy to exploit with nothing more than a browser or `curl`, and invisible to most automated scanners, since a scanner does not know that order 1002 belongs to Bob.

Authentication is necessary but not enough. A01 bugs almost always involve a *logged-in* user doing something they should not; the application knows who they are and forgets to check what they are allowed.

### The shapes it takes

**Insecure Direct Object Reference (IDOR)**, which OWASP's API list calls **Broken Object Level Authorization (BOLA)**: the server takes an identifier from the request and fetches the object without checking that the caller may access it. Change `1001` to `1002` in the URL and you see someone else's order.

**Missing function-level authorization**: an administrator endpoint (`DELETE /admin/users/{id}`) is hidden from the UI for ordinary users but not protected on the server. Hiding a button is not access control.

**Mass assignment** (Broken Object Property Level Authorization): the server binds a JSON body straight onto an entity, so a user who adds `"role": "ADMIN"` or `"balance": 1000000` to a profile update changes fields they should never touch.

**Trusting client-supplied identity**: reading the user id or role from a request parameter, a header the client controls, or an unverified JWT claim, instead of from the authenticated principal.

**Path and metadata tricks**: path traversal (`../`) to read files, CORS policies that let any origin call authenticated endpoints ([[c9-cors-security]]), or tampering with a JWT whose signature is not checked ([[c9-jwt-signature-alg]]).

### Seeing the bug and the fix

The program below models an order lookup. The insecure version trusts the id; the secure version checks ownership on the server.

```java title="Main.java"
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class Main {
    record User(String id, Set<String> roles) {}
    record Order(long id, String ownerId, int totalCents) {}

    static class NotFound extends RuntimeException {
        NotFound() { super("404 Not Found"); }
    }

    static final Map<Long, Order> ORDERS = Map.of(
            1001L, new Order(1001, "alice", 4_500),
            1002L, new Order(1002, "bob", 12_000));

    // Vulnerable: trusts the id in the URL, so any logged-in user can read any order.
    static Order getOrderInsecure(User caller, long id) {
        return Optional.ofNullable(ORDERS.get(id)).orElseThrow(NotFound::new);
    }

    // Fixed: ownership (or an explicit support role) is checked on the server, every time.
    static Order getOrder(User caller, long id) {
        Order o = ORDERS.get(id);
        boolean allowed = o != null
                && (o.ownerId().equals(caller.id()) || caller.roles().contains("SUPPORT"));
        // Same response for "missing" and "not yours", so ids cannot be probed.
        if (!allowed) throw new NotFound();
        return o;
    }

    static void attempt(String label, Runnable r) {
        try {
            r.run();
        } catch (NotFound e) {
            System.out.println(label + " -> " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        User alice = new User("alice", Set.of("CUSTOMER"));
        User agent = new User("sam", Set.of("SUPPORT"));

        System.out.println("insecure, alice reads 1002 -> " + getOrderInsecure(alice, 1002));
        System.out.println("secure, alice reads 1001   -> " + getOrder(alice, 1001));
        attempt("secure, alice reads 1002  ", () -> getOrder(alice, 1002));
        attempt("secure, alice reads 9999  ", () -> getOrder(alice, 9999));
        System.out.println("secure, support reads 1002 -> " + getOrder(agent, 1002));
    }
}
```

```output
insecure, alice reads 1002 -> Order[id=1002, ownerId=bob, totalCents=12000]
secure, alice reads 1001   -> Order[id=1001, ownerId=alice, totalCents=4500]
secure, alice reads 1002   -> 404 Not Found
secure, alice reads 9999   -> 404 Not Found
secure, support reads 1002 -> Order[id=1002, ownerId=bob, totalCents=12000]
```

The first line is the vulnerability: Alice is authenticated, and that was all the insecure method checked. The secure method decides from two facts the client cannot forge, the order's stored owner and the caller's identity from the authenticated session, and allows an explicit exception for the support role. It also returns the same 404 for "does not exist" and "exists but is not yours"; returning 403 for the second would tell an attacker which ids are real.

### Fixing it in Spring

In a Spring service the same rules take three forms, used together:

```java title="OrderController.java"
@RestController
@RequestMapping("/orders")
class OrderController {
    private final OrderRepository orders;

    OrderController(OrderRepository orders) { this.orders = orders; }

    @GetMapping("/{id}")
    OrderDto get(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        // Scope the query to the caller: other users' orders are simply not found.
        return orders.findByIdAndOwnerId(id, jwt.getSubject())
                .map(OrderDto::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")   // function-level check on the server
    void delete(@PathVariable long id) { orders.deleteById(id); }
}
```

This fragment assumes a resource server configured for JWTs ([[c9-resource-server-jwt]]), method security enabled with `@EnableMethodSecurity` ([[c9-method-security-enable]]), and a Spring Data repository with a derived `findByIdAndOwnerId` method. The identity comes from the validated token (`jwt.getSubject()`), never from a request parameter. Scoping the query by owner makes the safe behaviour the default path rather than an `if` someone can forget. `@PreAuthorize` protects the admin action whatever the UI shows; [[c9-preauthorize-spel]] covers richer expressions such as ownership checks against method arguments.

For mass assignment, never bind request bodies straight to entities. Accept a dedicated request DTO (a record with only the fields a user may set), and copy those fields onto the entity explicitly.

The other half of the fix is to **deny by default**: in the `SecurityFilterChain`, end the URL rules with `.anyRequest().authenticated()` or `.denyAll()`, so a newly added endpoint is protected until someone deliberately opens it. And **test access control explicitly**: integration tests that call each endpoint as an anonymous user, as the owner, as another user and as each role, asserting the expected status. These tests catch regressions that no scanner will. [[c9-broken-access-control]] goes further into the patterns.

## Cryptographic Failures (A02) {#c9-owasp-crypto-failures}

**Cryptographic failures** are weaknesses in how an application protects data with cryptography, or failures to use cryptography where it is needed. The category was called "Sensitive Data Exposure" before 2021; the rename shifts the focus from the symptom (data leaked) to the cause (cryptography missing, weak, or misused). The useful question for every piece of data is: *what happens if an attacker reads it in transit, at rest, or in a backup?*

### Data in transit

- **Plain HTTP anywhere.** Every external endpoint uses HTTPS with TLS 1.2 or 1.3 ([[c4-tls]]), and HTTP redirects to HTTPS with HSTS (see the headers section). Traffic between internal services increasingly uses TLS or mutual TLS too ([[c4-mtls]]), because "inside the network" is exactly where an attacker who got in can listen.
- **Disabled certificate validation.** Code that installs a trust-all `TrustManager` or disables hostname verification "to make the test environment work" turns TLS into encryption to whoever answers, including an attacker in the middle. Fix the trust store instead.
- **Old protocols and ciphers.** SSLv3, TLS 1.0 and 1.1 and ciphers such as RC4 or 3DES should be off. Modern JDKs (Java 21) disable these by default; keep it that way.

### Data at rest

- **Passwords** must be hashed with Argon2id, bcrypt, scrypt or PBKDF2, never stored in plaintext, encrypted reversibly, or hashed with MD5, SHA-1 or plain SHA-256 ([[c9-password-hashing]]).
- **Sensitive fields** (national identifiers, health data, payment details) need encryption at rest beyond the disk level when the threat includes someone with database access. Better still, do not store what you do not need: data you never keep cannot leak. Payment card numbers usually belong with a payment provider's tokenisation, not your database.
- **Backups and logs** contain the same data and are frequently less protected than the primary database.

### Using cryptography correctly

When you do encrypt, most failures come from choosing the wrong primitive or misusing a right one:

| Weak or misused | Use instead |
|---|---|
| MD5, SHA-1 for integrity or signatures | SHA-256 or better; HMAC-SHA256 for keyed integrity |
| DES, 3DES, RC4 | AES-256 |
| AES in ECB mode (`"AES"` in Java defaults to `AES/ECB/PKCS5Padding`) | AES-GCM (authenticated encryption) |
| A reused or fixed IV/nonce with GCM | A fresh random 12-byte nonce for every encryption |
| `java.util.Random` for tokens, keys, salts | `SecureRandom` |
| RSA keys under 2048 bits | RSA 3072+, or elliptic-curve keys (P-256, Ed25519) |
| Keys hard-coded or stored beside the data | A KMS or secrets manager ([[c9-secrets]]) |

Two rows deserve explanation. ECB mode encrypts identical 16-byte blocks to identical ciphertext, so patterns in the data survive encryption, and in Java, `Cipher.getInstance("AES")` silently gives you ECB. GCM is safe only with a unique nonce per key: reusing one lets an attacker recover the XOR of two plaintexts and forge messages. More generally, **do not invent cryptography**: use well-reviewed libraries and high-level constructions, and use envelope encryption through a KMS so applications never handle master keys.

## Defense in Depth: Gateway to Persistence {#c9-defense-in-depth}

**Defense in depth** is the practice of layering independent security controls so that the failure of any one does not lead to a breach. Every control eventually fails: a gateway rule is misconfigured, a developer forgets an annotation, a library has a zero-day. Depth means an attacker who gets past one layer meets another that does not depend on the first.

For a backend API, the layers run along the path of a request, from the edge of the network to the database:

```mermaid title="Layers of control along one request"
flowchart LR
    C[Client] --> E["Edge: WAF, DDoS, TLS"]
    E --> G["API gateway: authN, rate limits, size limits"]
    G --> S["Service: authZ per object, validation"]
    S --> D["Data access: parameterized queries, scoped queries"]
    D --> P["Database: least-privilege user, encryption, row security"]
    S -.-> L["Logging and alerting"]
    G -.-> L
```

| Layer | Example controls | What it catches that others miss |
|---|---|---|
| Edge and network | TLS termination, Web Application Firewall (WAF), DDoS protection, private subnets | Volumetric attacks, known exploit signatures, direct access to internal services |
| API gateway | Token validation, rate limiting, request size limits, schema validation | Unauthenticated traffic, brute force, oversized payloads before they reach code |
| Service | Object-level authorization, input validation, business rules, output encoding | IDOR, mass assignment, logic flaws the gateway cannot understand |
| Data access | Parameterized queries, queries scoped by tenant or owner | Injection, cross-tenant reads even when a check above is missed |
| Database | Least-privilege database user, encryption at rest, row-level security, audit | Damage from an injection that slips through; theft of disks or backups |
| Cross-cutting | Logging, monitoring, alerting, secrets management | Detecting the attack in progress; limiting what a leaked credential can do |

### Principles that make the layers real

- **Each layer enforces, not assumes.** A common failure is a service that skips authorization because "the gateway checks tokens". The gateway checks that a token is valid; only the service knows that order 1002 belongs to Bob. Services should also validate tokens themselves, so a request that bypasses the gateway (from inside the network) is not trusted automatically. This is the core idea of a **zero-trust** network.
- **Fail closed.** When a control cannot make a decision (the authorization service is down, a token cannot be parsed), deny the request. A system that allows access on error turns every outage into a vulnerability. See [[c9-fail-closed]].
- **Least privilege at every layer.** The service's database user cannot drop tables; the service's IAM role can read its own bucket only. An injection that succeeds then has little to work with.
- **Independence.** Two layers that share the same flaw are one layer. Rate limiting at the gateway and lockout in the authentication service protect against brute force in different ways; if both depend on the same misconfigured IP header, both fail together.

Depth has costs: latency per layer, duplicated logic that can drift apart, and more configuration to keep correct. The answer is not fewer layers but clear ownership: decide which layer is *responsible* for each control, and treat the others as backstops.

## Security Response Headers {#c9-security-headers}

**Security response headers** are HTTP headers a server sends to instruct the browser to apply extra protections to its pages: always use HTTPS, do not render this page in a frame, do not guess content types, restrict where scripts may load from. They cost nothing to send and defend against whole classes of browser-side attack. They matter mainly for responses a browser renders (HTML pages, and APIs called from browsers); a pure machine-to-machine API gains less from them, though the defaults do no harm.

### The headers that matter

| Header | Recommended value | What it prevents |
|---|---|---|
| `Strict-Transport-Security` (HSTS) | `max-age=31536000; includeSubDomains` | Downgrade to HTTP and SSL-stripping after the first visit |
| `Content-Security-Policy` (CSP) | A policy such as `default-src 'self'; frame-ancestors 'none'` | Injected scripts running (limits XSS impact), framing |
| `X-Content-Type-Options` | `nosniff` | Browser treating an uploaded file as script or HTML |
| `X-Frame-Options` | `DENY` or `SAMEORIGIN` | Clickjacking via invisible frames (legacy; CSP `frame-ancestors` supersedes it) |
| `Referrer-Policy` | `strict-origin-when-cross-origin` or `no-referrer` | Leaking full URLs (with tokens or ids) to other sites |
| `Permissions-Policy` | e.g. `camera=(), geolocation=()` | Pages or embedded content using powerful browser features |
| `Cache-Control` | `no-store` on sensitive responses | Private data kept in shared or browser caches |

Some details matter. HSTS is honoured only when received over HTTPS, and once a browser has seen it, that browser refuses plain HTTP for the domain until `max-age` expires, so a mistake (an HTTP-only subdomain with `includeSubDomains`) breaks things for a long time; roll out with a short `max-age` first. `X-XSS-Protection` is obsolete: modern browsers removed the filter it controlled, and the recommended value is `0` (disable) or omitting it, because the old filter itself introduced vulnerabilities. CSP is the most powerful and most complex header; it is taught properly in [[c9-csp]].

### Spring Security's defaults

Spring Security 6 adds a set of headers to every response by default: `Cache-Control: no-cache, no-store, max-age=0, must-revalidate` (with `Pragma` and `Expires`), `X-Content-Type-Options: nosniff`, `Strict-Transport-Security` (on HTTPS requests only), `X-Frame-Options: DENY`, and `X-XSS-Protection: 0`. It does **not** add CSP, `Referrer-Policy` or `Permissions-Policy` by default, because their correct values depend on the application. You add them in the filter chain:

```java title="SecurityConfig.java"
@Bean
SecurityFilterChain api(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        .headers(h -> h
            .contentSecurityPolicy(csp -> csp.policyDirectives(
                "default-src 'self'; frame-ancestors 'none'; object-src 'none'"))
            .referrerPolicy(r -> r.policy(
                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            .httpStrictTransportSecurity(hsts -> hsts
                .includeSubDomains(true)
                .maxAgeInSeconds(31_536_000)));
    return http.build();
}
```

This is a Spring Boot 3 / Spring Security 6 bean in a `@Configuration` class; its effect is visible only in a running server's responses, which you can check with `curl -I`. Two common pitfalls: when TLS terminates at a load balancer, the application sees plain HTTP and omits HSTS unless forwarded headers are trusted (`server.forward-headers-strategy=native` in Spring Boot, see [[c4-proxy-forwarded-headers]]), or the load balancer adds HSTS itself; and calling `headers(h -> h.disable())` to silence one header removes all of them.

## API Threat Modeling {#c9-threat-model-apis}

**Threat modeling** is a structured way of finding security problems in a design before they are built: describe the system, ask what can go wrong, decide what to do about each threat, and check the result. It is how teams catch the problems a checklist cannot, such as a business flow that can be abused, because it starts from *this* system rather than a generic list. It is the main control for OWASP's Insecure Design category.

### The four questions

A widely used framing (from Adam Shostack's work, adopted in the Threat Modeling Manifesto) asks:

1. **What are we working on?** Draw a data-flow diagram: clients, services, data stores, third parties, and the **trust boundaries** between them (internet to gateway, service to database, your system to a payment provider). Every arrow crossing a boundary is where an attacker can interfere.
2. **What can go wrong?** Walk each element and flow with a prompt list.
3. **What are we going to do about it?** For each threat: mitigate, eliminate (remove the feature), transfer (to a provider), or accept, with a named owner.
4. **Did we do a good job?** Turn mitigations into tests and tickets, and revisit when the design changes.

### STRIDE as the prompt list

**STRIDE**, developed at Microsoft, gives six categories, each the violation of one security property:

| Threat | Property violated | API example | Typical control |
|---|---|---|---|
| **S**poofing | Authentication | Forged or stolen token used to call the API | Validate JWT signature, audience, expiry; MFA |
| **T**ampering | Integrity | Changing `price` in a request, mass assignment | Server-side recalculation, DTOs, signed webhooks |
| **R**epudiation | Non-repudiation | User denies issuing a refund | Audit log with actor, action, resource, time |
| **I**nformation disclosure | Confidentiality | Stack traces, other users' data, verbose errors | Object-level authZ, generic errors, field filtering |
| **D**enial of service | Availability | Huge page sizes, expensive search, login floods | Rate limits, pagination caps, timeouts, size limits |
| **E**levation of privilege | Authorization | Customer calls an admin endpoint | Function-level authZ, deny by default |

### A worked example: a refund endpoint

Take `POST /orders/{id}/refunds` with body `{ "amountCents": 4500, "reason": "damaged" }`, called by customer-support staff through an internal tool, which calls a payment provider.

- **Spoofing**: could a customer call it with their own token? Require a `SUPPORT` role from the identity provider, validated at the service.
- **Tampering**: could the amount exceed what was paid, or be negative? The server computes the refundable balance from the order and rejects anything larger; repeated requests must not refund twice, so require an idempotency key.
- **Repudiation**: record who refunded what, when and why, in an append-only audit log.
- **Information disclosure**: errors from the payment provider are logged internally and returned as a generic message.
- **Denial of service**: rate-limit refunds per agent; alert on unusual volume.
- **Elevation of privilege**: refunds above a threshold need a second approver, enforced server-side.

Several of these (amount bounds, idempotency, approval thresholds) are business rules no scanner would flag, which is exactly why the exercise is worth an hour per feature.

### The OWASP API Security Top 10

For APIs, the OWASP API Security Top 10 (2023) is a sharper prompt list than the web Top 10. It starts with **API1 Broken Object Level Authorization**, **API2 Broken Authentication**, **API3 Broken Object Property Level Authorization** (mass assignment and over-exposed fields), **API4 Unrestricted Resource Consumption** and **API5 Broken Function Level Authorization**, and continues with unrestricted access to sensitive business flows, SSRF, security misconfiguration, improper inventory management (forgotten old API versions) and unsafe consumption of third-party APIs. Notice how much of it is access control: authorization is the API problem.

## In real systems

Mature teams wire this into their delivery process rather than relying on memory. A design review template includes a short STRIDE pass and the API Top 10 for any new endpoint. Every endpoint has authorization integration tests per role. CI runs dependency scanning (OWASP Dependency-Check, GitHub Dependabot or similar) for A06, static analysis for injection patterns, and secret scanning ([[c9-ci-secret-scanning]]). Security headers are set once in a shared Spring Security configuration and verified by a test. Applications target an ASVS level appropriate to their risk, and penetration tests periodically check what automation misses.

## Trade-offs and alternatives

The Top 10's strength is focus: ten categories everyone can learn. Its weakness is the same: teams treat it as exhaustive and checkbox it ("we use an ORM, so A03 is done"). Use it for awareness and prioritisation, ASVS for verifiable requirements, and threat modeling for system-specific risks. Other frameworks complement it: NIST's Secure Software Development Framework (SSDF) for process, CIS Controls for infrastructure, and compliance regimes (PCI DSS, SOC 2, ISO 27001), which reference OWASP but are not satisfied by it alone.

## Common mistakes

- **Authorizing at the gateway only.** The gateway cannot know object ownership. Check per object in the service.
- **Taking the user id from the request.** Read it from the authenticated principal.
- **Returning 403 for other users' objects.** It confirms the id exists; return 404 for both cases where enumeration matters.
- **Binding JSON directly to entities.** Use request DTOs with only user-settable fields.
- **`Cipher.getInstance("AES")`.** It defaults to ECB; specify `AES/GCM/NoPadding` with a fresh nonce.
- **Disabling certificate validation in code.** It removes TLS's protection entirely; fix the trust store.
- **`headers().disable()` to remove one header.** It removes all of them; configure the specific header instead.
- **Treating the Top 10 as the whole job.** Business-logic abuse is found by threat modeling, not lists.

## Interview perspective

**"Explain the OWASP Top 10."** Do not recite ten names. Say what it is (a ranked, data-driven awareness list, revised periodically, most recently in 2025), then go deep on one item, ideally broken access control: the threat, a concrete example, the control, and how you verify it with tests. Interviewers rate depth on one far above breadth on ten.

**"How do you prevent IDOR in a REST API?"** Server-side ownership checks on every object access, preferably by scoping queries to the caller; identity from the token, not the request; consistent 404s; deny-by-default rules; per-role integration tests.

**"What security headers would you set?"** HSTS, CSP (at least `frame-ancestors`), `nosniff`, `Referrer-Policy`; know that Spring sets some by default and which it does not; know that `X-XSS-Protection` is obsolete.

**"Walk me through threat modeling an endpoint."** Data-flow diagram with trust boundaries, STRIDE per element, mitigations with owners, then tests. Use a concrete flow such as refunds or password reset.

## Practice

1. Extend the order program with a `PATCH` operation that accepts a `Map<String, Object>` of changes. Show a mass-assignment exploit that changes `ownerId`, then fix it with a request record that allows only a `shippingAddress` field.
2. Write a list of authorization integration tests (anonymous, owner, other user, support, admin) for `GET`, `PATCH` and `DELETE /orders/{id}`, with the expected status for each.
3. Use `curl -I` against a site you run and compare its headers with the table above. Which are missing, and what value would you choose for each?
4. Threat-model a password-reset flow with STRIDE. Name at least one threat per category and its control.

```quiz
Q: Alice is logged in and requests `GET /orders/1002`, which belongs to Bob, and receives it. Which category is this?
- [ ] Identification and Authentication Failures, because the login was weak
- [x] Broken Access Control, because the server did not check that the order belongs to the caller
- [ ] Security Misconfiguration, because the endpoint should be disabled
> Authentication worked: the server knows the caller is Alice. What failed is authorization on the specific object, the IDOR/BOLA pattern. The fix is an ownership check on every access, not stronger login.
```

```quiz
Q: A service relies on the API gateway to validate tokens and skips its own authorization checks. What principle does this violate?
- [ ] Least privilege
- [x] Defense in depth, since a single layer's failure or bypass exposes the service
- [ ] Fail closed
> The gateway can check that a token is valid but not that order 1002 belongs to the caller, and traffic from inside the network may bypass the gateway entirely. Each layer should enforce what it can know.
```

```quiz
Q: Which header does Spring Security 6 NOT add by default?
- [ ] `X-Content-Type-Options: nosniff`
- [ ] `X-Frame-Options: DENY`
- [x] `Content-Security-Policy`
> CSP depends entirely on what the application loads, so Spring leaves it to you. It sets `nosniff`, `X-Frame-Options: DENY`, cache-control headers, `X-XSS-Protection: 0` and, on HTTPS requests, HSTS.
```

## Quick revision {#quick-revision}

- OWASP: non-profit publishing free security guidance; Top 10 is a data-driven awareness list (2021 widely referenced; 2025 edition reorders it), not a standard. ASVS gives verifiable requirements; the API Security Top 10 (2023) targets APIs.
- A01 Broken Access Control: IDOR/BOLA, missing function-level checks, mass assignment, client-supplied identity. Fix: identity from the principal, queries scoped to the owner, `@PreAuthorize`, DTOs, deny by default, consistent 404s, per-role tests.
- A02 Cryptographic Failures: HTTPS with TLS 1.2+, no disabled cert validation; slow password hashing; encrypt or avoid storing sensitive data; AES-GCM with unique nonces, never ECB; `SecureRandom`; keys in a KMS.
- Defense in depth: edge, gateway, service, data access, database, monitoring; each layer enforces; fail closed; least privilege; independent controls.
- Headers: HSTS, CSP, `nosniff`, `X-Frame-Options`/`frame-ancestors`, `Referrer-Policy`, `Permissions-Policy`, `Cache-Control: no-store`; `X-XSS-Protection` obsolete. Spring adds cache, nosniff, HSTS (HTTPS), frame DENY, XSS 0; not CSP or Referrer-Policy.
- Threat modeling: four questions; data-flow diagram with trust boundaries; STRIDE; mitigations with owners turned into tests.

## Key takeaways {#key-takeaways}

- The OWASP Top 10 is a shared map of the most common serious risks; use it as a prompt, not a checklist.
- Broken access control tops the list because authenticated users acting outside their rights is common and invisible to scanners; check every object on the server and test it per role.
- Cryptographic failures are mostly about using no crypto, weak crypto, or misused crypto; prefer vetted high-level constructions and managed keys.
- Layered, independent controls from the edge to the database turn single mistakes into non-events.
- Security headers are cheap browser protections; know which Spring sets and add the rest deliberately.
- Threat modeling finds the design and business-logic flaws that no list or scanner will.
