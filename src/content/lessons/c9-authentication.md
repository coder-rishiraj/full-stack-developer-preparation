---
summary: Authentication establishes who is making a request; authorization decides what that caller may do. You will learn to keep the two steps separate, return the right status code for each, default to denial when anything is uncertain, and choose between session and token models and when to demand a second factor.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the difference between identification, authentication and authorization, and give an example of each
  - Choose correctly between 401, 403 and 404 for a rejected request and justify the choice
  - Design an endpoint check that authorizes the action and the specific object, preventing IDOR
  - Apply fail-closed defaults so that errors and missing rules result in denial
  - Compare session-based and token-based authentication and decide where MFA step-up belongs
---

## Introduction

Every request that reaches a protected API carries an implicit question: *should this be allowed?* That question is really two questions, and most access-control bugs come from answering only one of them.

The first question is **who is asking**. A login form, a session cookie, a signed token or a client certificate exists to answer it. The process of proving the caller's identity is **authentication**, often shortened to **AuthN**.

The second question is **is this caller allowed to do this, to this thing, right now**. Being logged in to a banking app does not entitle you to read somebody else's statement. The process of deciding permission is **authorization**, shortened to **AuthZ**.

The distinction sounds academic until you see the bug it prevents. Consider an endpoint `DELETE /invoices/{id}`. A developer adds "requires login" and ships it. Every logged-in customer can now delete every other customer's invoices by changing the number in the URL. The system authenticated perfectly and authorized nothing. This bug class has a name — **Insecure Direct Object Reference (IDOR)** — and broken access control has been number one in the OWASP Top 10 since 2021 (see [[c9-broken-access-control]]).

This lesson teaches the two steps, the identification step that precedes them, the default-deny habit that keeps them safe, the two main ways of carrying an authenticated identity between requests, and how stronger authentication is demanded for riskier actions. Later lessons build directly on it: [[c9-sessions]] and [[c9-jwt]] go deep into the two carrier mechanisms, and [[c9-spring-security]] shows how Spring wires these steps into a filter chain.

## Before you start

- **HTTP requests and status codes** — headers, `Authorization`, and the 4xx family. See [[c4-http]] and [[c4-status-codes]].
- **Cookies** — what `Set-Cookie` does and that browsers send cookies back automatically. See [[c4-cookies]].
- **Basic Java** — records, `Map`, `Set`. The examples are plain Java 21 with no framework.

## The intuition

Picture an office building. At the front desk you say your name — that is **identification**: a claim, nothing more. The guard checks your photo ID against your face — that is **authentication**: the claim is now backed by evidence. The guard gives you a badge. Every door inside has a reader with its own list of badges allowed through — that is **authorization**, and it happens again at every door, not once at the entrance.

Three details of the analogy carry over exactly. The badge stands in for the photo ID check so you do not repeat it at every door; that is what a session or token does. A door whose reader is broken should stay *locked*, not swing open; that is fail-closed. And the vault asks for your badge *and* a PIN even though you already passed the front desk; that is step-up authentication.

The analogy stops working in one place: a physical badge cannot be copied by reading it over your shoulder, while a session id or bearer token can be replayed by anyone who obtains it. That is why so much of [[c9-sessions]] is about keeping those values secret.

## Identification vs Authentication {#c9-identification-vs-authn}

**Identification** is the act of *claiming* an identity. **Authentication** is the act of *proving* that claim. They are often done in the same form, which is why they get blurred, but they are different steps with different security properties.

When you type `alice@example.com` into a login form, you have identified yourself. Nothing is proven yet; anyone can type that string. When you then type the correct password, the server checks it against a stored hash (see [[c9-password-hashing]]) and the claim becomes authenticated. A username, an email, an account number, a customer id in a URL and a `userId` field in a JSON body are all **identifiers**. None of them is evidence.

### Factors of evidence

Authentication evidence is traditionally grouped into three **factors**:

| Factor | Meaning | Examples |
|---|---|---|
| Knowledge | Something you know | Password, PIN, security answer |
| Possession | Something you have | Phone receiving a code, authenticator app (TOTP), hardware security key, client certificate private key |
| Inherence | Something you are | Fingerprint, face — usually unlocking a possession factor locally |

Machines authenticate too. A service calling another service may present a client certificate in mutual TLS ([[c4-mtls]]) or an access token obtained with OAuth client credentials ([[c9-client-credentials]]). The principle is the same: an identifier (`service=billing`) plus evidence that only the real holder could produce (a signature with a private key).

### Why the distinction matters in code

The most common bug here is **trusting an identifier as if it were authentication**. Look at this request:

```http title="Request with a client-chosen identity"
POST /api/transfers HTTP/1.1
Authorization: Bearer eyJhbGciOi...
Content-Type: application/json

{"fromUserId": 42, "toAccount": "GB12...", "amount": 500}
```

The token authenticates *someone*. The body *identifies* user 42. If the handler reads `fromUserId` from the body and moves money from user 42's account, any authenticated user can drain any account by editing that number. The fix is to take the acting identity from the authenticated principal — the thing the server derived from verified evidence — and treat body and path identifiers only as *references to objects* that must then be authorized.

A second consequence is in error messages. Because identification is public, a login form that answers "no such user" for unknown emails and "wrong password" for known ones lets an attacker test which emails have accounts (**user enumeration**). Return one message — "invalid email or password" — for both, and make the two paths take similar time, for example by still running the password hash check against a dummy hash when the user does not exist.

> [!MISTAKE] "The user id is in the token, so it is authenticated"
> A claim inside a *verified* token is authenticated, because the issuer signed it. The same value in a query string, header you invented, or body field is only an identifier. Ask of every identity value: who produced it, and did we verify that?

## Authorization After Authentication {#c9-authz-after-authn}

**Authorization** is the decision whether an authenticated caller may perform a specific action on a specific resource. It always comes *after* authentication, because you cannot evaluate "may Alice delete invoice 99?" until you know the caller is Alice. And it must happen on **every request and for every object**, not once at login.

### Three layers of the decision

A complete authorization check usually answers three questions, in order from coarse to fine:

1. **Is this kind of action allowed for this caller at all?** This is often expressed as roles (`ADMIN`, `ACCOUNTANT`) — role-based access control, see [[c9-rbac]] — or OAuth scopes (`invoices:delete`), see [[c9-oauth-scopes]].
2. **Is it allowed on this particular object?** Does invoice 99 belong to the caller, or to their tenant? This is the check IDOR bugs skip.
3. **Is it allowed in this context?** Some decisions depend on attributes — time, amount, the object's state ("cannot delete a paid invoice"), the strength of the login. This is attribute-based access control ([[c9-abac]]).

Roles and scopes alone cannot answer question 2. A scope of `invoices:delete` says the caller is the kind of client that deletes invoices; it says nothing about *whose* invoices.

### 401, 403 and 404

HTTP gives each failure a distinct status, and getting them right matters for clients and for monitoring:

| Situation | Status | Why |
|---|---|---|
| No credentials, or credentials invalid or expired | `401 Unauthorized` | Authentication failed. Despite its name, 401 means *unauthenticated*. RFC 9110 requires a `WWW-Authenticate` header saying how to authenticate |
| Authenticated, but not permitted | `403 Forbidden` | Identity is known; retrying with the same credentials will not help |
| Authenticated, object exists but belongs to someone else | `404 Not Found` (often) or `403` | `403` confirms the object exists; `404` hides that. Many APIs choose `404` for objects the caller may not even know about |

The 401/403 split tells a client what to do: on 401, refresh the token or send the user to login; on 403, show "you do not have access" and do not loop through login again. In monitoring, a spike in 401s usually means expired tokens or a broken identity provider, while a spike in 403s can mean a misconfigured role or someone probing.

### Worked example

The program below models one endpoint with all three layers. It uses an in-memory token table so it runs on its own; in a real service, step 1 would be session lookup or JWT validation.

```java title="AccessDemo.java"
import java.util.Map;
import java.util.Set;

public class AccessDemo {
    record Principal(String userId, Set<String> scopes) {}
    record Invoice(long id, String ownerId) {}

    static final Map<String, Principal> TOKENS = Map.of(
        "tok-alice", new Principal("alice", Set.of("invoices:read", "invoices:delete")),
        "tok-bob", new Principal("bob", Set.of("invoices:read")));
    static final Map<Long, Invoice> INVOICES = Map.of(
        99L, new Invoice(99, "alice"),
        100L, new Invoice(100, "bob"));

    // Returns an HTTP status. Every path that is not explicitly allowed is denied.
    static int deleteInvoice(String bearer, long invoiceId) {
        // 1. Authentication: who is calling?
        Principal p = bearer == null ? null : TOKENS.get(bearer);
        if (p == null) return 401;

        // 2. Authorization: may this caller do this action...
        if (!p.scopes().contains("invoices:delete")) return 403;

        // ...to this particular object?
        Invoice inv = INVOICES.get(invoiceId);
        if (inv == null || !inv.ownerId().equals(p.userId())) return 404;

        return 204;
    }

    public static void main(String[] args) {
        System.out.println("no token          -> " + deleteInvoice(null, 99));
        System.out.println("forged token      -> " + deleteInvoice("tok-eve", 99));
        System.out.println("bob, no scope     -> " + deleteInvoice("tok-bob", 100));
        System.out.println("alice, bob's inv  -> " + deleteInvoice("tok-alice", 100));
        System.out.println("alice, missing id -> " + deleteInvoice("tok-alice", 7));
        System.out.println("alice, own inv    -> " + deleteInvoice("tok-alice", 99));
    }
}
```

```output
no token          -> 401
forged token      -> 401
bob, no scope     -> 403
alice, bob's inv  -> 404
alice, missing id -> 404
alice, own inv    -> 204
```

Walk through the decisions. A missing token and an unknown token are both authentication failures, so both get 401. Bob is authenticated but his token lacks the delete scope, so he gets 403 — the coarse check stops him before the database is touched. Alice has the scope, but invoice 100 belongs to Bob; without the ownership line she could delete it. The example deliberately returns the *same* 404 for "exists but not yours" and "does not exist", so Alice cannot learn which invoice ids are in use.

Notice also where the owner comes from: `p.userId()`, the authenticated principal. The method never accepts an owner id from the caller.

In a real query, combine the object check with the lookup so that it cannot be forgotten: `SELECT ... FROM invoice WHERE id = ? AND owner_id = ?`. A row that is not returned is indistinguishable from one that does not exist, which gives the 404 behaviour for free. In Spring, coarse checks typically live in `authorizeHttpRequests` rules or `@PreAuthorize` annotations ([[c9-preauthorize-spel]]), and object checks live in the service or repository layer.

```mermaid title="Authentication then authorization for one request"
sequenceDiagram
  participant C as Client
  participant F as Auth filter
  participant S as Service
  participant D as Database
  C->>F: DELETE /invoices/99 + token
  F->>F: verify token
  alt invalid or missing
    F-->>C: 401
  else valid
    F->>S: principal alice
    S->>S: scope invoices:delete?
    alt missing scope
      S-->>C: 403
    else has scope
      S->>D: DELETE WHERE id=99 AND owner=alice
      D-->>S: rows affected
      S-->>C: 204 or 404
    end
  end
```

## Fail-Closed Defaults {#c9-fail-closed}

A system is **fail-closed** (also called **default deny**) when every situation it does not explicitly recognise as allowed is treated as denied — including errors. A **fail-open** system does the opposite: if a check cannot be completed, the request goes through. For access control, fail-closed is the only safe default, because attackers specialise in creating the situations you did not anticipate.

### Where fail-open bugs hide

Fail-open behaviour rarely looks like a deliberate choice. It appears in four common shapes.

**Exception paths.** A permission check calls a remote policy service; it times out; a `catch` block logs the error and carries on. The request is now allowed precisely when the security system is down.

```java title="Fail-open vs fail-closed exception handling (fragment)"
// Fail-open: an outage of the policy service grants access to everyone.
boolean allowed;
try {
    allowed = policyClient.check(user, "invoice:delete", id);
} catch (Exception e) {
    log.warn("policy check failed", e);
    allowed = true;
}

// Fail-closed: the same outage denies access, which is visible and safe.
boolean allowed;
try {
    allowed = policyClient.check(user, "invoice:delete", id);
} catch (Exception e) {
    log.error("policy check failed, denying", e);
    allowed = false;
}
```

**Allow-lists written as deny-lists.** Rules such as "block `/admin/**`, allow everything else" mean every new endpoint is public until someone remembers to protect it. The fail-closed form is "permit `/public/**` and `/health`, require authentication for everything else". In Spring Security this is the reason configurations end with `.anyRequest().authenticated()` or `.anyRequest().denyAll()`.

**Missing data treated as permission.** Code like `if (user.getRoles().contains("BANNED")) deny();` allows a user whose roles failed to load. Check for the presence of a grant, never for the absence of a prohibition. In the worked example above, a null principal, a missing scope and a missing invoice all lead to denial.

**Defaults in parsing.** A token validator that skips the audience check when the `aud` claim is absent, or a JSON parser that turns a missing `"admin"` field into `false` but a malformed one into `true`, are both fail-open. Validation should require the fields it relies on.

### Fail-closed is not "fail silently"

Denying on error has an availability cost: if the policy service is down, legitimate users are locked out. That cost is real, and it is the reason to make the security path reliable — cache policy decisions with short time-to-live values, run the identity provider highly available, cache signing keys (see [[c9-jwt-jwks]]) — rather than the reason to open the gate. Make denials observable, too: log and count them with a reason, so an outage shows up as an alert rather than a stream of confused users.

There are a few places where engineers consciously choose fail-open, such as a rate limiter that lets traffic through if its counter store is unavailable. That is a decision about abuse protection, not identity, and it should be written down. Authentication and authorization checks should not be on that list.

> [!IMPORTANT] The rule of thumb
> Write every access check so that the code path reaching "allow" requires a positive, verified reason. Every other path — null, exception, unknown role, unmatched route — ends in deny.

## Session vs Token Authentication Models {#c9-session-vs-token-auth}

HTTP is stateless: each request stands alone. After a user authenticates once with a password, the server needs a way to recognise later requests without asking for the password again. There are two broad models, and the choice between them shapes revocation, scaling and browser security.

### Session-based

In the **session model**, the server creates a record after login — user id, roles, login time — stores it server-side (memory, Redis, a database) and gives the browser a long random **session id** in a cookie. On each request the browser sends the cookie, the server looks up the record and knows who the caller is. The session id carries no information itself; it is a pointer to state the server holds. This is the subject of [[c9-sessions]].

### Token-based

In the **token model**, the server (or a separate identity provider) issues a **token** that the client presents on each request, usually in an `Authorization: Bearer <token>` header. There are two kinds:

- A **self-contained token**, almost always a JSON Web Token (JWT), carries the claims itself (`sub`, `exp`, scopes) and is signed. Any service with the verification key can check it locally without a lookup. See [[c9-jwt]].
- An **opaque token** is a random reference, like a session id, which the resource server checks by calling the issuer's introspection endpoint or a shared store. See [[c9-jwt-vs-opaque]].

### Comparing them

| Concern | Server-side session | Self-contained token (JWT) |
|---|---|---|
| Where state lives | Server store keyed by session id | In the token; server keeps only keys |
| Per-request cost | One store lookup | Signature verification, no network call |
| Revocation (logout, ban) | Immediate: delete the record | Hard: token valid until `exp` unless you add a denylist |
| Horizontal scaling | Needs a shared store (Spring Session + Redis) or sticky sessions | Any node with the public key can verify |
| Typical transport | Cookie, sent automatically by the browser | `Authorization` header set by code |
| Main browser risk | CSRF, because cookies are automatic | Theft via XSS if stored where scripts can read it |
| Fits | Server-rendered web apps, BFFs | Service-to-service APIs, mobile clients, OAuth resource servers |

Two points in that table are often misunderstood. First, the choice of **state model** (server-side record vs self-contained token) is independent of the **transport** (cookie vs header). You can put a JWT in a cookie, and you can send an opaque token in a header; [[c9-bearer-vs-cookie-transport]] covers that axis. CSRF is a property of cookie transport, not of sessions; XSS theft is a property of script-readable storage, not of JWTs.

Second, "stateless" JWT systems usually become partly stateful in production. Short-lived access tokens need refresh tokens, refresh tokens need server-side storage to be revocable ([[c9-refresh-token-rotation]]), and an urgent ban needs a denylist ([[c9-token-revocation]]). The real trade is *where* state lives and how fresh it must be, not whether there is any.

A common modern compromise for single-page apps is the **Backend for Frontend (BFF)** pattern: the browser holds only a session cookie to its own backend, and that backend holds OAuth tokens and calls APIs with them. It is taught in [[c9-bff-cookie-session]].

## MFA & Step-up Authentication {#c9-mfa-step-up}

**Multi-factor authentication (MFA)** requires evidence from at least two *different* factor categories — typically a password (knowledge) plus a one-time code or security key (possession). **Step-up authentication** asks an already-logged-in user for additional or fresher evidence before a sensitive action, instead of demanding the strongest login for everything.

### Why two factors

A password alone fails in common, boring ways: it is reused on a site that gets breached, typed into a phishing page, or guessed. A second factor of a different kind means an attacker needs to compromise two independent things. Two passwords are *not* MFA, because the same phishing page collects both.

Not all second factors are equally strong. SMS codes can be intercepted through SIM-swap attacks and are discouraged for high-assurance use by NIST SP 800-63B. Time-based one-time passwords (TOTP) from an authenticator app are better but can still be phished — a fake site can relay the code in real time. **Phishing-resistant** authenticators such as FIDO2/WebAuthn security keys and passkeys sign a challenge bound to the website's origin, so a look-alike domain receives a signature that is useless on the real site. When an interviewer asks "which MFA?", that origin binding is the distinction to explain.

### Step-up: matching assurance to risk

Asking for a hardware key to view the home page would drive users away; allowing a payout account change with a two-week-old password-only session invites account takeover. Step-up resolves this by attaching a required **authentication strength** and **freshness** to specific actions: changing email or password, adding a payee, exporting data, approving large payments, entering an admin console.

To support it, the session or token must record *how* and *when* the user authenticated. OpenID Connect ID tokens define standard claims for this ([[c9-id-token-claims]]): `auth_time` (when the user last actively authenticated), `amr` (authentication methods references, such as `pwd`, `otp`, `hwk`) and `acr` (an authentication context class the provider defines). A client can request fresher or stronger login with the `max_age` and `acr_values` parameters. For APIs, RFC 9470 (OAuth 2.0 Step Up Authentication Challenge, 2023) defines a `401` response with `WWW-Authenticate: Bearer error="insufficient_user_authentication"` that tells the client to obtain a token meeting the stated requirement.

```java title="StepUpDemo.java"
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

public class StepUpDemo {
    // amr = how the user authenticated; authTime = when they last did so.
    record Session(String user, Set<String> amr, Instant authTime) {}

    static final Duration MAX_AGE = Duration.ofMinutes(5);

    static String changePayoutAccount(Session s, Instant now) {
        boolean usedSecondFactor = s.amr().contains("otp") || s.amr().contains("hwk");
        boolean recent = Duration.between(s.authTime(), now).compareTo(MAX_AGE) <= 0;
        if (!usedSecondFactor || !recent) {
            return "401 step-up required (mfa=" + usedSecondFactor + ", recent=" + recent + ")";
        }
        return "200 payout account changed for " + s.user();
    }

    public static void main(String[] args) {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        Session pwdOnly = new Session("alice", Set.of("pwd"),
            Instant.parse("2026-11-30T09:58:00Z"));
        Session oldMfa = new Session("alice", Set.of("pwd", "otp"),
            Instant.parse("2026-11-30T08:00:00Z"));
        Session freshMfa = new Session("alice", Set.of("pwd", "otp"),
            Instant.parse("2026-11-30T09:57:30Z"));
        System.out.println(changePayoutAccount(pwdOnly, now));
        System.out.println(changePayoutAccount(oldMfa, now));
        System.out.println(changePayoutAccount(freshMfa, now));
    }
}
```

```output
401 step-up required (mfa=false, recent=true)
401 step-up required (mfa=true, recent=false)
200 payout account changed for alice
```

The first session logged in two minutes ago but only with a password, so it fails the strength test. The second used a one-time code, but two hours ago; a stolen laptop with that session open should not be able to redirect payouts. Only the third session is both strong and recent. The check fails closed: either missing property leads to the challenge.

Two practical details complete the picture. When a step-up succeeds, the server should update `auth_time` and `amr` on the session (and, as with login, issue a new session id — see [[c9-session-fixation]]). And step-up is still authentication; authorization runs afterwards as usual. A freshly re-authenticated user still may not change *someone else's* payout account.

## In real systems

Most production services delegate authentication to an **identity provider** (Okta, Auth0, Microsoft Entra ID, Keycloak, Cognito) using OpenID Connect ([[c9-oidc]]), and receive identity as a session (for web apps) or an access token (for APIs). Authentication is then a mostly solved, centrally configured concern. Authorization is not: it is spread across every endpoint and depends on the domain, which is why access-control bugs dominate real breach reports.

Teams keep authorization manageable by centralising it. Coarse checks go in one place — Spring Security's filter chain and method security, or an API gateway. Object-level checks go in the service layer or into the query itself. Larger organisations sometimes move policy into a dedicated engine such as Open Policy Agent (OPA) or a relationship-based system modelled on Google's Zanzibar, so rules are written once and audited.

Operationally, teams track 401 and 403 rates separately, write audit logs for denied attempts on sensitive resources, and re-check tenant membership on each request in multi-tenant systems rather than trusting a tenant id copied into a long-lived token.

## Trade-offs and alternatives

Keeping AuthN and AuthZ separate makes each easier to reason about and test, but it creates a gap: it is easy to finish the authentication step and believe the job is done. Coarse role checks are simple and fast but cannot express ownership; fine-grained policies are expressive but harder to audit and can be slow if every check calls a remote service. Caching decisions improves speed at the cost of staleness after a role change.

Putting roles inside a long-lived token saves lookups but means a demoted administrator keeps their power until the token expires. Short token lifetimes, or looking up current roles on sensitive operations, narrow that window. Returning 404 instead of 403 hides object existence but makes debugging harder for legitimate clients; choose deliberately and document it.

## Common mistakes

**Authenticating without authorizing objects.** "Requires login" on `GET /orders/{id}` is not access control. Add an ownership or tenant condition to every lookup by id.

**Taking identity from the request.** Reading `userId` from the body, a custom header, or a client-side-decoded token without verification. Always use the server-verified principal.

**Confusing 401 and 403.** Returning 403 for an expired token makes clients show "access denied" instead of refreshing; returning 401 for a permission failure sends users into a login loop.

**Fail-open error handling.** `catch` blocks that allow, deny-lists of protected paths, and checks that look for a prohibition instead of a grant.

**Treating MFA as only a login feature.** Without step-up, a session that once passed MFA protects nothing extra hours later. Record `auth_time` and method, and check them for sensitive actions.

**Believing JWTs are authorization.** A valid JWT proves the issuer authenticated someone. The scopes inside are inputs to authorization; the per-object decision is still yours.

## Interview perspective

> [!INTERVIEW] A strong answer to "authentication vs authorization?"
> "Authentication establishes who the caller is, from evidence like a password, a session cookie or a signed token; failure is a 401. Authorization decides whether that identity may do this action on this resource; failure is a 403, or a 404 if I don't want to reveal the object exists. I'd authenticate once per request in a filter, check roles or scopes there, and do the ownership check in the service or the query itself — that last step is what prevents IDOR."

Questions to be ready for:

- **401 vs 403?** 401: not authenticated or bad credentials, retry after authenticating. 403: authenticated but not allowed, retrying will not help.
- **How do you prevent IDOR on `GET /users/{id}/statements`?** Derive the caller from the verified principal and constrain the query by owner or tenant; never trust the path id alone.
- **403 or 404 for someone else's object?** 404 avoids confirming existence; 403 is more honest for debugging. Mention the trade-off and pick one consistently.
- **Session vs JWT?** Revocation and server state versus local verification and scaling; transport (cookie vs header) is a separate axis with its own risks.
- **What makes MFA phishing-resistant?** Origin binding in WebAuthn/FIDO2: the signature only works for the real domain, unlike a relayable OTP.
- **What does fail-closed mean for a policy service outage?** Deny, alert, and invest in the policy service's availability.

## Practice

1. Extend `AccessDemo` with an `ADMIN` scope that may delete any invoice. Make sure a missing invoice still returns 404 for admins and that the admin path is a positive grant.
2. Rewrite the ownership check as a single SQL statement for PostgreSQL 16 and explain why combining it with the lookup is safer than checking afterwards.
3. Review this rule list and convert it to fail-closed: "deny `/admin/**`; deny `/internal/**`; allow all".
4. For an online banking app, list five actions and decide for each whether it needs step-up, and with what `max_age`.
5. A mobile app and a server-rendered admin site share one backend. Choose an authentication model for each and justify it.

```quiz
Q: A logged-in user with a valid token requests `DELETE /invoices/55`, which belongs to another customer. Which response best follows the lesson's approach?
- [ ] 401, because the user is not the owner
- [ ] 204, because the token is valid and has the delete scope
- [x] 404 (or 403), because authentication succeeded but object-level authorization failed
- [ ] 500, because the ownership query returned no rows
> The caller is authenticated, so 401 is wrong — it would prompt a pointless re-login. A valid token and scope only pass the coarse check; the object belongs to someone else, so authorization fails. 404 hides whether invoice 55 exists; 403 is acceptable if you choose to reveal it.
```

```quiz
Q: A permission check calls a remote policy service that times out. What should the endpoint do?
- [ ] Allow the request, since the user is already authenticated
- [x] Deny the request and log the failure, then improve the policy service's availability
- [ ] Retry forever until the service responds
- [ ] Fall back to checking whether the user has a BANNED role
> Fail-closed means an unknown outcome is a denial. Allowing would open access exactly when security is down. Checking for a BANNED role is a deny-list, which grants access when data is missing. Unbounded retries tie up threads and still need a decision when they fail.
```

```quiz
Q: Which second factor resists a real-time phishing site that relays everything the user types?
- [ ] An SMS one-time code
- [ ] A TOTP code from an authenticator app
- [ ] A second password
- [x] A WebAuthn security key or passkey
> WebAuthn signs a challenge bound to the site's origin, so a signature produced on a look-alike domain is rejected by the real one. SMS and TOTP codes are typed by the user and can be forwarded within their validity window. A second password is the same factor and is phished the same way.
```

## Quick revision {#quick-revision}

- **Identification** = claiming an identity (username, id in URL); **authentication** = proving it (password, key, verified token); **authorization** = deciding permission.
- AuthN first, then AuthZ on **every request and every object**.
- Authorization layers: action (role/scope) → object (ownership/tenant) → context (attributes, state, auth strength).
- **401** = unauthenticated, send `WWW-Authenticate`; **403** = authenticated, forbidden; **404** can hide existence.
- Never take the acting identity from body/path/custom headers; use the verified principal.
- IDOR = missing object-level authorization; fix with `WHERE id = ? AND owner_id = ?`.
- **Fail-closed**: exceptions, missing data, unmatched routes → deny. End rule chains with `anyRequest().authenticated()`/`denyAll()`.
- Session model: opaque id → server state, instant revocation, needs shared store, CSRF risk with cookies.
- Token model: self-contained JWT verified locally, hard to revoke; or opaque token with introspection.
- State model (session vs token) and transport (cookie vs header) are separate choices.
- MFA = two *different* factors; WebAuthn/passkeys are phishing-resistant, SMS weakest.
- Step-up: check `amr`/`acr` and `auth_time` for sensitive actions; RFC 9470 `insufficient_user_authentication`.

## Key takeaways {#key-takeaways}

- Authentication answers "who is this?" and authorization answers "may they do this to this?"; a system that only does the first is wide open to IDOR.
- Identifiers are claims, not proof. Only values derived from verified evidence define who the caller is.
- 401 means "authenticate (again)", 403 means "you are known but not allowed", and 404 is a deliberate choice to hide existence.
- Write access checks so that only a positive, verified reason reaches "allow"; every error and unknown case denies.
- Sessions and tokens differ in where state lives and how revocation works; cookie versus header transport is a separate decision with separate risks.
- MFA combines different factors, phishing-resistant authenticators are the strongest, and step-up applies fresh, strong authentication only where the risk justifies it.
