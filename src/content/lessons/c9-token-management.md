---
summary: Issuing a token is the easy part; deciding how long it lives, how it is renewed, how it is cancelled, how it travels and who may use it is where token security is won or lost. You will learn why access tokens are short-lived, how refresh token rotation detects theft, how revocation really works for JWTs and opaque tokens, how to choose between bearer headers and cookies, and how audience restriction and sender-constrained tokens limit the damage a stolen token can do.
difficulty: advanced
minutes: 65
objectives:
  - Explain how access token lifetime trades off against revocation latency and load, and choose sensible lifetimes
  - Implement and trace refresh token rotation with reuse detection
  - Compare revocation strategies for opaque and JWT access tokens and design one for a given system
  - Choose between Authorization header and cookie transport and name the defences each requires
  - Explain audience restriction and how mTLS-bound and DPoP tokens defeat replay of stolen tokens
---

## Introduction

Once an [[c9-oauth2|OAuth]] flow has produced tokens, they live on in browsers, mobile apps, gateways, logs and caches. Every one of those places is a chance for a token to leak. Most access tokens are **bearer tokens** — whoever holds one can use it — so a leaked token is as good as a stolen password until it stops working.

**Token management** is the set of decisions that control that risk:

- how **long** each token is valid,
- how a client gets **new** tokens without bothering the user, and how to notice when someone else is doing the same,
- how to **cancel** tokens early when a user logs out, a device is lost or an account is compromised,
- how tokens **travel** between browser and server,
- and **where** a token may be used and **by whom**.

Each section below takes one of those decisions. They interact: a short lifetime makes revocation less urgent, rotation makes long-lived refresh tokens safer, and sender-constraining makes theft less useful altogether. The guidance follows the OAuth 2.0 Security Best Current Practice (RFC 9700, January 2025) and the related RFCs named in each section.

## Before you start

- [[c9-oauth2]] — access tokens, refresh tokens, grants and scopes.
- [[c9-jwt]] and [[c9-jwt-vs-opaque]] — self-contained versus reference tokens; it decides how revocation works.
- [[c9-cookie-flags]] — `HttpOnly`, `Secure` and `SameSite`.
- [[c9-csrf]] and [[c9-xss]] — the two browser attacks that shape transport choices.
- [[c4-mtls]] — mutual TLS, used for certificate-bound tokens.

## The intuition

Think of a building with day passes and a long-term badge. Day passes (access tokens) open doors without any check at the security desk, so they are handed out freely but expire at the end of the day — losing one is a nuisance, not a disaster. The long-term badge (refresh token) never opens a door by itself; it is only shown at the security desk to get a new day pass, and the desk can look it up, note when it was last used, and cancel it. Revocation is the desk's list of cancelled badges. Audience restriction is printing the building name on each pass. Sender-constraining is printing the holder's photo on it.

The analogy stops working in one place: a refresh token is a secret string, not a physical object, so it can be *copied* without the owner noticing. Rotation exists precisely to detect copies.

## Short-lived access tokens {#c9-short-lived-access-tokens}

A **short-lived access token** is one whose expiry (`exp`, or `expires_in` in the token response) is minutes rather than hours or days. Typical values are 5–15 minutes for user-facing APIs and up to about an hour for service-to-service tokens.

The reason is the trade-off between **local validation** and **revocation**. A JWT access token is validated by each resource server locally — signature, `iss`, `aud`, `exp` — with no call to the authorization server. That is what makes JWTs fast and scalable, but it also means a resource server cannot know that the user logged out or that the token was reported stolen. The token works until `exp`. So `exp` is effectively your **worst-case revocation latency**: with a 10-minute token, a stolen token is useful for at most 10 minutes; with a 24-hour token, for a day.

Short lifetimes also limit damage from leaks you never detect — a token copied from a log file, a proxy, a crash report or a browser extension — and they limit how long a token keeps permissions the user has since lost. If an administrator removes a user's `invoices:write` permission, the user's existing token still carries it until it expires.

The cost is renewal traffic. Each expiry means the client must obtain a new access token, usually silently through a refresh token. With one million active users and 10-minute tokens, the authorization server handles about 1,000,000 / 600 s, roughly 1,700 refreshes per second at steady state; with 5-minute tokens, double that. Token endpoints are designed for this load, but it is a real capacity line item, which is why lifetimes rarely go below a few minutes.

Practical guidance:

- Choose the lifetime from the **sensitivity of the API** and how quickly you must react to revocation. Banking and admin APIs sit at the short end; read-only content APIs can be longer.
- Clients should refresh **proactively**, slightly before expiry (for example when less than 30 seconds remain), and also handle a `401` with `error="invalid_token"` by refreshing once and retrying, never in a loop.
- Allow a small clock skew in resource servers (30–60 seconds), not more, or you silently extend every token's life.
- Do not compensate for slow revocation by making tokens shorter without measuring: 1-minute tokens with a slow token endpoint produce a self-inflicted outage when the AS has a bad minute.

> [!NOTE] Lifetime and session are different things
> A user can stay logged in for 30 days while every access token lives 10 minutes. The long session is represented by the refresh token (or a server-side session at a BFF), which is checked centrally on every renewal, so it can be revoked immediately.

## Refresh token rotation and reuse detection {#c9-refresh-token-rotation}

A **refresh token** is a long-lived credential that a client sends to the authorization server's token endpoint to obtain a new access token without user interaction:

```http
POST /token HTTP/1.1
Host: auth.example.com
Content-Type: application/x-www-form-urlencoded

grant_type=refresh_token&refresh_token=rt-1&client_id=notes-ios
```

Unlike access tokens, refresh tokens are only ever sent to the authorization server, which looks them up in its database on every use. That central check is what makes them revocable. Their weakness is longevity: a refresh token valid for 30 days is a 30-day key to the account if it is stolen from a device.

For confidential clients, the AS also requires client authentication when refreshing, so a stolen refresh token alone is not enough. Public clients (SPAs, mobile apps) cannot authenticate, so RFC 9700 requires that their refresh tokens be either **sender-constrained** (see the last section) or protected by **rotation**.

### Rotation

With **refresh token rotation**, every successful refresh returns a *new* refresh token and invalidates the old one. The client must replace its stored refresh token each time. Every refresh token is therefore single-use, and the tokens issued from one login form a chain, often called a **token family**.

Rotation alone limits how long a stolen token is useful — it dies the moment the legitimate client next refreshes. The real power comes from **reuse detection**: if the authorization server ever sees an *already-used* refresh token, it knows two parties hold copies of that chain. It cannot tell which one is the attacker, so it revokes the **entire family**: all refresh tokens descended from that login, and ideally the access tokens issued from them. Both parties must log in again; only the real user can.

This program models an authorization server's rotation logic in memory:

```java title="RefreshRotation.java"
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RefreshRotation {
    record Stored(String family, boolean used) {}

    private final Map<String, Stored> tokens = new HashMap<>();
    private final Map<String, Boolean> familyRevoked = new HashMap<>();
    private int counter = 0;

    String login() {
        String family = UUID.randomUUID().toString();
        familyRevoked.put(family, false);
        return issue(family);
    }

    private String issue(String family) {
        String token = "rt-" + (++counter);
        tokens.put(token, new Stored(family, false));
        return token;
    }

    String refresh(String presented) {
        Stored s = tokens.get(presented);
        if (s == null || familyRevoked.get(s.family())) return "invalid_grant";
        if (s.used()) {
            // A rotated token came back: someone holds a copy. Kill the whole family.
            familyRevoked.put(s.family(), true);
            return "invalid_grant (reuse detected, family revoked)";
        }
        tokens.put(presented, new Stored(s.family(), true));
        return issue(s.family());
    }

    public static void main(String[] args) {
        RefreshRotation as = new RefreshRotation();
        String rt1 = as.login();
        String stolenCopy = rt1;                 // attacker copies rt-1
        String rt2 = as.refresh(rt1);            // legitimate client rotates
        System.out.println("client refresh   -> " + rt2);
        System.out.println("attacker replays -> " + as.refresh(stolenCopy));
        System.out.println("client next      -> " + as.refresh(rt2));
    }
}
```

```output
client refresh   -> rt-2
attacker replays -> invalid_grant (reuse detected, family revoked)
client next      -> invalid_grant
```

Trace it. Login issues `rt-1` in a new family. The attacker copies `rt-1`. The legitimate client refreshes first, so `rt-1` is marked used and `rt-2` is issued. When the attacker presents `rt-1`, the server sees a used token and revokes the family. The legitimate client's `rt-2` now fails too, so the user is asked to sign in again — an inconvenience that is the signal the system worked. Real tokens are long random strings, not counters, and they are stored hashed, like passwords.

The order does not matter for safety. If the attacker refreshes first, they get `rt-2` and the legitimate client's next refresh with `rt-1` triggers reuse detection, revoking the attacker's chain as well. Either way the theft is detected at the next refresh by whichever party is second.

| Step | Presenter | Token sent | Server sees | Result |
|---|---|---|---|---|
| 1 | Client | `rt-1` | unused | `rt-2` issued, `rt-1` used |
| 2 | Attacker | `rt-1` | used | family revoked |
| 3 | Client | `rt-2` | family revoked | `invalid_grant`, re-login |

### Making rotation work in practice

**Concurrency** is the main source of false alarms. Two browser tabs, or two threads in a mobile app, can both see an expiring access token and refresh at the same moment with the same refresh token. The second request looks like reuse and logs the user out. Clients should serialise refreshes (one in flight, others wait for its result). Many authorization servers also allow a short **grace period** — a few seconds during which the just-rotated token may be presented again and returns the same new token — trading a little theoretical exposure for fewer spurious logouts. Network failures cause the same issue: if the response with `rt-2` is lost, the client still only has `rt-1`; a grace period handles that too.

**Lifetimes.** Refresh tokens usually have two limits: an **idle timeout** (expires if unused for, say, 7 days) and an **absolute lifetime** (the family dies after 30 or 90 days whatever happens, forcing re-authentication). Rotation must not extend the absolute lifetime, or a stolen chain could be kept alive forever.

**Storage.** On mobile, store refresh tokens in the platform keystore (iOS Keychain, Android Keystore-backed storage). In browsers, a refresh token readable by JavaScript is exposed to any XSS; that is a strong argument for a backend-for-frontend that keeps refresh tokens on the server ([[c9-localstorage-xss]]).

## Token revocation {#c9-token-revocation}

**Revocation** means making a token unusable before its natural expiry. It is needed at logout, when a user removes an app's access ("disconnect this app"), when a device is lost, after a password reset, when an administrator disables an account, and when theft is detected.

### The revocation endpoint

OAuth defines a standard **revocation endpoint** (RFC 7009). The client POSTs the token it wants to cancel:

```http
POST /revoke HTTP/1.1
Host: auth.example.com
Content-Type: application/x-www-form-urlencoded
Authorization: Basic c2hvcC13ZWI6czNjcmV0

token=8xLOxBtZp8&token_type_hint=refresh_token
```

The AS answers `200 OK` whether or not the token existed or was already invalid, so the endpoint cannot be used to probe which tokens are valid. `token_type_hint` is an optimisation, not a requirement. Revoking a refresh token should also revoke the access tokens issued from the same grant, when the AS can track them.

What revocation *achieves* depends on the access token format.

### Opaque tokens: immediate

Opaque access tokens are validated by **introspection** (RFC 7662): the resource server asks the AS whether the token is active. Once revoked, the next introspection returns `{"active": false}`, so revocation is effectively immediate. In practice resource servers cache introspection results for a short time (often 30–120 seconds) to avoid one network call per request, and that cache TTL becomes the revocation latency.

### JWT access tokens: wait, or check a list

A JWT is validated locally and carries no link to the AS, so revoking it at the AS changes nothing for resource servers. The options:

1. **Rely on short lifetimes.** Revoke the refresh token (so no new access tokens are issued) and accept that existing access tokens work until `exp`. With 5–10 minute tokens this is the standard answer, and good enough for most systems.
2. **Deny list by `jti` or subject.** Publish revoked token ids (`jti`) or "all tokens for user X issued before time T" to a fast shared store such as Redis, which resource servers check on each request. Entries only need to live until the token's `exp`, so the list stays small. This restores a lookup per request, but a cache lookup is far cheaper than introspection.
3. **Introspection for sensitive operations.** Validate locally for most calls, but introspect (or use opaque tokens) for high-risk actions such as payments or admin changes.
4. **Rotate signing keys** only as an emergency measure: removing a key from the JWKS invalidates every token signed with it, for every user.

| Approach | Revocation latency | Cost per request | Fits |
|---|---|---|---|
| Opaque + introspection | Cache TTL (seconds) | Network call or cache hit | High-security APIs, few services |
| JWT, short `exp` only | Up to `exp` (minutes) | None | Most APIs |
| JWT + deny list | Propagation delay (seconds) | Cache lookup | Large systems needing fast logout |
| Signing key rotation | Immediate | None | Emergency only; affects everyone |

### Logout is several revocations

A user clicking "log out" may need: destroying your application session, revoking the refresh token at the AS, optionally ending the provider session (OIDC RP-initiated logout), and possibly back-channel notifications to other applications ([[c9-oidc]]). Destroying only the local session while leaving a 30-day refresh token valid on the server is a common gap.

> [!WARNING] A password change should revoke refresh tokens
> If an attacker has a refresh token, a password reset alone does not stop them: refresh grants do not ask for the password. Revoke all of the user's refresh tokens (and active sessions) on password change and on "sign out everywhere".

## Bearer header vs cookie transport {#c9-bearer-vs-cookie-transport}

A token has to travel from the client to the server on every request. There are two mechanisms, and the choice changes which browser attacks you must defend against.

**Bearer header transport** means the client code attaches the token explicitly: `Authorization: Bearer <token>` (RFC 6750). The browser never adds this header on its own. That has one big advantage: **CSRF does not apply**, because a malicious site that makes the victim's browser send a request to your API cannot attach the header — it does not have the token ([[c9-csrf-bearer-immune]]). The cost is that JavaScript must be able to read the token, so it lives in memory, `sessionStorage` or `localStorage`, where any XSS on your origin can steal it and use it from the attacker's own machine.

**Cookie transport** means the server sets a cookie and the browser sends it automatically with matching requests. With the `HttpOnly` flag, JavaScript cannot read the cookie at all, so XSS cannot exfiltrate the credential (it can still make requests from inside the page while the user is on it, which is serious but bounded). The cost is that automatic sending reintroduces **CSRF**: the browser attaches the cookie even to requests triggered by other sites, so you need `SameSite=Lax` or `Strict`, and anti-CSRF tokens for state-changing requests ([[c9-csrf-cookie-auth]], [[c9-csrf-samesite]]). Cookies are also tied to domains, which makes cross-domain APIs awkward and requires careful CORS configuration with credentials ([[c9-cors-credentials]]).

| | `Authorization: Bearer` | `HttpOnly` cookie |
|---|---|---|
| Sent by | Application code | Browser, automatically |
| Readable by JavaScript | Yes (it must be) | No |
| XSS impact | Token stolen and usable elsewhere | Requests from within the page only |
| CSRF | Not applicable | Must defend (SameSite, CSRF tokens) |
| Cross-origin APIs | Straightforward | Needs credentialed CORS, same-site setup |
| Non-browser clients | Natural fit | Awkward |

Which to use:

- **Mobile apps, CLIs, service-to-service:** bearer headers. There is no ambient cookie jar and no CSRF.
- **Browser applications with sensitive data:** the **backend-for-frontend (BFF)** pattern. The BFF is a confidential OAuth client; it keeps access and refresh tokens server-side and gives the browser an `HttpOnly; Secure; SameSite=Lax` (or `Strict`) session cookie. The BFF attaches bearer tokens when it calls downstream APIs. This is the approach recommended by the IETF draft "OAuth 2.0 for Browser-Based Applications".
- **SPA holding tokens directly:** acceptable for lower-risk apps if tokens are kept in memory (not `localStorage`), access tokens are short-lived, refresh tokens rotate, and a strict Content Security Policy reduces XSS risk.

Never put tokens in URLs (`?access_token=...`). RFC 6750 allows it only as a last resort; URLs are written to server and proxy logs, browser history and `Referer` headers.

> [!MISTAKE] Putting a JWT in a cookie and calling it stateless
> Moving a JWT into a cookie changes transport, not semantics: you now need CSRF protection, and the token is still unrevocable until `exp`. Decide transport and token format separately.

## Audience, sender-constrained tokens and mTLS {#c9-token-audience-binding}

The previous sections limit *how long* a stolen token works. This one limits *where* and *by whom*.

### Audience restriction

A token's **audience** (`aud` claim, or the audience in an introspection response) names the resource server(s) it is intended for. Every resource server must reject tokens whose audience does not include itself. Without that check, a token issued for a low-value API — a public profile service that might log tokens carelessly — can be replayed against a high-value one, such as payments, that trusts the same authorization server. RFC 9700 recommends restricting access tokens to specific resource servers, ideally one each.

Clients can ask for a specific audience with **resource indicators** (RFC 8707): `resource=https://payments.example.com` in the authorization and token requests. Some providers use a custom `audience` parameter instead. In microservice chains, avoid forwarding one broad token through every service; use **token exchange** (RFC 8693) at each hop to obtain a token with the next service's audience and only the scopes it needs.

In Spring Security, issuer and signature validation are on by default for a JWT resource server, but audience validation must be configured (with the `audiences` property in recent Spring Boot 3.x releases or a custom `OAuth2TokenValidator`); see [[c9-resource-server-jwt]].

### Sender-constrained tokens

Audience restriction still leaves a bearer token usable by anyone at the right server. A **sender-constrained token** (also called proof-of-possession) is bound to a cryptographic key held by the legitimate client. The resource server accepts the token only when the request proves possession of that key. A copied token without the private key is useless.

**mTLS certificate-bound tokens** (RFC 8705). The client authenticates to the authorization server with a TLS client certificate ([[c4-mtls]]). The AS puts the certificate's SHA-256 thumbprint into the token as a confirmation claim: `"cnf": {"x5t#S256": "bwcK0esc3ACC3DB2Y5_lESsXE8o9ltc05O89jdN-dg2"}`. The resource server, which also uses mutual TLS, compares the thumbprint of the certificate on the current connection with the one in the token and rejects mismatches. This suits service-to-service traffic and regulated environments such as open banking (FAPI profiles). It is hard to use from browsers, and TLS termination at a load balancer means the certificate must be forwarded to the application securely ([[c4-tls-termination]]).

**DPoP** (Demonstrating Proof of Possession, RFC 9449, 2023) works at the application layer. The client generates a key pair and, with every request, sends a `DPoP` header containing a short JWT signed by its private key, covering the HTTP method, the URL, a timestamp, a unique id and (for resource requests) a hash of the access token. The AS binds the token to the public key's thumbprint (`"cnf": {"jkt": "..."}`), and the resource server verifies each proof. Requests then use `Authorization: DPoP <token>` instead of `Bearer`. DPoP works for public clients, including SPAs and mobile apps, and can also bind refresh tokens — which is why RFC 9700 lists sender-constraining as an alternative to rotation for public clients. Its cost is per-request signing and replay checks on the server.

| | Bearer | mTLS-bound (RFC 8705) | DPoP (RFC 9449) |
|---|---|---|---|
| Stolen token usable? | Yes | No, needs the client's private key | No, needs the client's private key |
| Where the proof lives | Nowhere | TLS handshake | `DPoP` header per request |
| Browser support | Easy | Impractical | Works (Web Crypto) |
| Typical use | Most APIs | Service-to-service, FAPI | Public clients, high-value APIs |

Sender-constraining does not help if the attacker can make requests *through* the legitimate client (XSS running in the page can still call the API), and a non-extractable key matters: in browsers, generate the DPoP key with Web Crypto as non-extractable so script cannot export it.

## How it works internally

An authorization server supporting all of the above stores, per grant: the user, client, scopes, the refresh token family with hashed tokens and their used/unused status, idle and absolute expiry, and any confirmation key (`cnf`). Each refresh is a database transaction: look up the presented token's hash, check family and expiry, check used-ness, mark it used, insert the new one, mint an access token. Doing the "check used, mark used" step atomically (a conditional `UPDATE ... WHERE used = false` that must affect one row) prevents two concurrent refreshes from both succeeding without detection. Revocation flips the grant or family to revoked and, where a deny list is used, publishes `jti` values with a TTL equal to their remaining lifetime.

Resource servers hold the JWKS in memory, validate tokens locally, check `aud`, scopes and, for sender-constrained tokens, the `cnf` binding, and optionally consult the deny-list cache or introspection.

```mermaid title="Token lifecycle"
stateDiagram-v2
  [*] --> Active: issued at login
  Active --> Rotated: refresh succeeds, new token issued
  Rotated --> FamilyRevoked: rotated token presented again
  Active --> Revoked: logout, revoke endpoint, password change
  Active --> Expired: idle or absolute timeout
  FamilyRevoked --> [*]
  Revoked --> [*]
  Expired --> [*]
```

## In real systems

A reasonable default for a web product: a BFF holds tokens; access tokens live 5–10 minutes with a validated audience per API; refresh tokens rotate with reuse detection, a short grace window, a 14-day idle timeout and a 90-day absolute lifetime; logout revokes the refresh token and destroys the session; password changes revoke all of the user's refresh tokens; admin "disable user" also adds a "tokens issued before now" entry to a Redis deny list. Service-to-service calls use client credentials with mTLS-bound tokens inside the cluster. Mobile apps use the code flow with PKCE, keep refresh tokens in the keystore and, where the provider supports it, DPoP.

Observability matters: alert on spikes in refresh token reuse (stolen tokens or a buggy client), on `invalid_token` rates by reason, and on token endpoint latency, since every client depends on it.

## Trade-offs and alternatives

Short tokens cost refresh traffic; long tokens cost revocation latency. Rotation costs a database write per refresh and creates concurrency edge cases. Introspection costs a network hop; deny lists cost a shared cache and its availability. Sender-constraining costs client complexity and is not yet supported by every provider. For a single first-party web application, a classic server-side session with an `HttpOnly` cookie ([[c9-session-vs-token-auth]]) avoids most of these decisions: revocation is deleting the session row.

## Common mistakes

- **Hour- or day-long JWT access tokens.** Logout and account disabling do not take effect for that long.
- **Refresh tokens without rotation in public clients.** A stolen token silently grants access for weeks.
- **Rotation without serialising client refreshes.** Users get logged out at random from false reuse detection.
- **Logout that only clears the browser.** The refresh token stays valid on the server.
- **Tokens in `localStorage` for high-value apps.** Any XSS exfiltrates them; prefer a BFF or in-memory storage.
- **Not checking `aud`.** Tokens for one API are accepted by another.
- **Treating a JWT cookie as CSRF-safe.** Cookies are sent automatically; you need SameSite and CSRF tokens.

## Interview perspective

**"How do you revoke a JWT?"** You cannot un-sign it; keep access tokens short, revoke the refresh token, and add a deny list or introspection where faster revocation is required. Mention the latency trade-off explicitly.

**"Explain refresh token rotation."** New refresh token on every use, old one invalidated, reuse of an old one revokes the family. Then raise concurrency and grace periods yourself — it shows production experience.

**"Cookie or Authorization header?"** Tie it to threats: headers avoid CSRF but expose tokens to XSS; `HttpOnly` cookies hide tokens from XSS but need CSRF defences; BFF for sensitive browser apps.

**Follow-ups:** what `aud` protects against; how DPoP differs from mTLS binding; what should happen on password change.

## Practice

1. Choose access and refresh token lifetimes for a banking app, a news site and an internal batch service, and justify each with revocation latency and load.
2. Add a two-second grace period to `RefreshRotation.java`: re-presenting the previous token within the window returns the same new token instead of revoking the family. Use an injected clock so the test is deterministic.
3. Design the Redis key layout and TTLs for a deny list that supports both single-token (`jti`) and "all tokens for user X before time T" revocation.
4. A team stores JWTs in a cookie without `SameSite` and has disabled CSRF protection "because JWTs are stateless". Write the review comment.

```quiz
Q: A system uses 24-hour JWT access tokens validated locally by every service. A user reports their laptop stolen and the AS revokes their refresh token. What is the effect on the stolen access token?
- [ ] It stops working immediately because the AS revoked the grant
- [x] It keeps working until its exp, up to 24 hours, unless services check a deny list or introspect
- [ ] It stops working at the next JWKS refresh
- [ ] It works only for read requests
> Local validation never contacts the AS, so revoking the refresh token prevents new access tokens but leaves existing ones valid until expiry. That is why access tokens are kept short, and why systems needing fast revocation add a deny list or introspection.
```

```quiz
Q: With refresh token rotation and reuse detection, an attacker uses a stolen refresh token before the legitimate client does. What happens?
- [ ] The attacker keeps access indefinitely
- [ ] The legitimate client's next refresh succeeds and the attacker is never noticed
- [x] The legitimate client's next refresh presents an already-used token, so the AS revokes the whole family, including the attacker's new token
- [ ] The AS cannot detect anything because both tokens are genuine
> Whoever refreshes second presents a used token. The AS cannot tell which party is legitimate, so it revokes every token in the family; only the real user can log in again.
```

```quiz
Q: Why is an API that only accepts `Authorization: Bearer` tokens not vulnerable to classic CSRF?
- [ ] Because bearer tokens are encrypted
- [x] Because the browser does not attach the header automatically, so a cross-site request cannot carry the token
- [ ] Because CORS blocks all cross-site requests
- [ ] Because bearer tokens expire quickly
> CSRF relies on credentials the browser sends by itself, such as cookies. A forged request from another site has no access to a token held by your page's JavaScript. CORS does not block simple cross-site requests from being sent, so it is not the reason.
```

## Quick revision {#quick-revision}

- Bearer tokens: possession = access; manage lifetime, renewal, revocation, transport, audience and binding.
- Short-lived access tokens (5–15 min): `exp` is the worst-case revocation latency for locally validated JWTs; cost is refresh load (users / lifetime refreshes per second). Refresh proactively; small skew.
- Refresh tokens go only to the AS and are checked centrally. Public clients: rotation or sender-constraining required (RFC 9700).
- Rotation: new refresh token each use, old one invalid; reuse of a used token revokes the whole family. Serialise client refreshes; short grace period; idle + absolute lifetime; store hashed.
- Revocation: RFC 7009 endpoint, always `200`. Opaque + introspection = near-immediate (cache TTL). JWT = wait for `exp`, deny list by `jti`/subject, introspect for sensitive calls, key rotation only in emergencies. Revoke refresh tokens on logout and password change.
- Transport: header = no CSRF, XSS can steal; `HttpOnly` cookie = XSS cannot read, needs SameSite + CSRF tokens. BFF for sensitive browser apps. Never tokens in URLs.
- Audience: every RS checks `aud`; request narrow audiences (RFC 8707), token exchange per hop (RFC 8693).
- Sender-constrained: mTLS-bound (`cnf.x5t#S256`, RFC 8705) for services; DPoP (`cnf.jkt`, `DPoP` proof header, RFC 9449) for public clients.

## Key takeaways {#key-takeaways}

- Treat every access token as a short-lived bearer secret; its lifetime is your revocation delay unless you add a check.
- Long sessions belong in refresh tokens or server-side sessions, which are checked centrally and can be revoked instantly.
- Refresh token rotation turns a silent theft into a detected one at the next refresh.
- Revoking a JWT means waiting for `exp` or adding a lookup; design for that from the start.
- Choose header or cookie transport by the attacks you must then defend against, and prefer a BFF for sensitive browser apps.
- Audience checks stop cross-API replay; sender-constrained tokens make stolen tokens useless without the client's key.
