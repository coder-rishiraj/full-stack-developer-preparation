---
summary: A JSON Web Token is a signed, readable bundle of claims that a server can verify without a database lookup. You will learn its three-part structure, what each standard claim means, how signatures and key rotation work, where JWTs are the wrong choice, and exactly what a resource server must check on every request.
difficulty: intermediate
minutes: 60
objectives:
  - Decode a JWT by hand and explain what the header, payload and signature each contain
  - Explain the meaning of iss, sub, aud, exp, nbf and iat and how each is validated
  - Compare HMAC and asymmetric signature algorithms and explain the alg:none and algorithm-confusion attacks
  - Describe how JWKS and the kid header enable signing-key rotation without downtime
  - Choose between JWT and opaque access tokens for a given system
  - Implement the full set of checks a resource server performs on every request
---

## Introduction

In the session model ([[c9-sessions]]), the server keeps a record for every logged-in user and the browser holds a pointer to it. That works well for one application, but it gets awkward when a request passes through many services: each one would need access to the session store, or would have to call the login service to ask who the user is.

A **JSON Web Token (JWT)**, pronounced "jot", takes the opposite approach. Instead of a pointer, the client carries the facts themselves — "this is user 7, issued by our identity service, valid until 10:15, intended for the orders API" — and those facts are **signed** by the issuer. Any service that has the issuer's verification key can check the signature and trust the facts without calling anyone. JWTs are defined by RFC 7519, and they are the most common format for OAuth 2.0 access tokens ([[c9-access-tokens]]) and the mandatory format for OpenID Connect ID tokens ([[c9-id-token]]).

That design has a cost: a valid token stays valid until it expires, even if the user logs out or is banned, and anything written in it is readable by whoever holds it. Most JWT security incidents come from misunderstanding those two properties or from validating tokens incompletely. This lesson builds the format up from bytes, then covers claims, signatures, key rotation, the JWT-versus-opaque choice, and the validation checklist every API should run.

## Before you start

- **Authentication vs authorization**, and the session-versus-token comparison. See [[c9-authentication]].
- **Base64 encoding** — that it is a reversible text encoding of bytes, not encryption.
- **Hashing and public-key cryptography** at the level of "a signature made with a private key can be verified with the public key". [[c4-certificates-pki]] covers the background.
- **HTTP headers**, especially `Authorization`. See [[c4-headers]].

## The intuition

Think of a JWT as a laminated festival wristband printed by the organiser. It says your name, which stages you may enter and which day it is valid. Every gate guard can read it and check the hologram without phoning the box office, which makes entry fast. But anyone standing near you can read it too, and if the organiser later decides to ban you, the wristband on your arm still looks valid until the day ends. The hologram stops forgery; it does not provide privacy or revocation.

Two details map exactly. The hologram is the **signature**: changing a single letter on the band invalidates it. The date is the **expiry claim**: the main tool for limiting how long a lost or stolen wristband is useful.

## Header, Payload & Signature {#c9-jwt-structure}

A JWT in its common form is three **Base64URL**-encoded segments separated by dots: `header.payload.signature`. The **header** says how the token is signed, the **payload** contains the **claims** (statements about the user and the token), and the **signature** proves that the first two segments were produced by someone holding the key and have not been changed since.

Strictly, this dotted form is a **JSON Web Signature (JWS)** in compact serialization (RFC 7515). JWTs can also be encrypted using **JSON Web Encryption (JWE)** (RFC 7516), which has five segments and hides the payload. When people say "JWT" they almost always mean the signed, unencrypted JWS form, and this lesson does too.

### Base64URL

Base64URL is ordinary Base64 with two characters swapped (`-` for `+`, `_` for `/`) and the trailing `=` padding removed, so the result can sit in URLs and headers without escaping. It is an **encoding**, not encryption: anyone can reverse it. Seeing `eyJ` at the start of a string is a strong hint it is a JWT, because `{"` encodes to `eyJ`.

### Building and checking a token by hand

The program below creates an HS256-signed token using only the JDK, prints each part, and then verifies five tokens: a valid one, a tampered one, an `alg: none` one, one for the wrong audience and an expired one. Production code should use a maintained library such as Nimbus JOSE + JWT (which Spring Security uses) or jjwt; the hand-written version exists to show that there is no magic. Its tiny regex "parser" only works for the flat JSON it creates.

```java title="JwtDemo.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class JwtDemo {
    static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    static final Base64.Decoder DEC = Base64.getUrlDecoder();
    // Demo only: a real HS256 key is at least 32 random bytes kept in a secret store.
    static final byte[] KEY = "demo-key-demo-key-demo-key-demo!".getBytes(StandardCharsets.UTF_8);

    static String b64(String s) { return ENC.encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    static byte[] hmac(String signingInput) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
        return mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
    }

    static String sign(String headerJson, String payloadJson) throws Exception {
        String input = b64(headerJson) + "." + b64(payloadJson);
        return input + "." + ENC.encodeToString(hmac(input));
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"?([^\",}]*)").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static String verify(String token, long now) throws Exception {
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) return "reject: malformed";
        String header = new String(DEC.decode(parts[0]), StandardCharsets.UTF_8);
        // The server decides the algorithm; the header may only confirm it.
        if (!"HS256".equals(field(header, "alg"))) return "reject: alg " + field(header, "alg");
        byte[] expected = hmac(parts[0] + "." + parts[1]);
        byte[] given = DEC.decode(parts[2]);
        if (!MessageDigest.isEqual(expected, given)) return "reject: bad signature";
        String payload = new String(DEC.decode(parts[1]), StandardCharsets.UTF_8);
        if (!"https://id.example.com".equals(field(payload, "iss"))) return "reject: iss";
        if (!"orders-api".equals(field(payload, "aud"))) return "reject: aud";
        long exp = Long.parseLong(field(payload, "exp"));
        if (now >= exp + 60) return "reject: expired"; // 60 s clock-skew leeway
        return "accept: sub=" + field(payload, "sub");
    }

    public static void main(String[] args) throws Exception {
        String header = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String payload = "{\"iss\":\"https://id.example.com\",\"sub\":\"user-7\","
            + "\"aud\":\"orders-api\",\"iat\":1764496800,\"exp\":1764497700}";
        String token = sign(header, payload);
        String[] p = token.split("\\.");
        System.out.println("header    : " + p[0]);
        System.out.println("payload   : " + p[1]);
        System.out.println("signature : " + p[2]);
        System.out.println("decoded   : " + new String(DEC.decode(p[1]), StandardCharsets.UTF_8));

        long now = 1764497000; // inside the 15-minute lifetime
        System.out.println("1 valid      -> " + verify(token, now));

        String forged = b64(payload.replace("user-7", "admin"));
        System.out.println("2 tampered   -> " + verify(p[0] + "." + forged + "." + p[2], now));

        String none = b64("{\"alg\":\"none\"}") + "." + p[1] + ".";
        System.out.println("3 alg none   -> " + verify(none, now));

        String otherAud = sign(header, payload.replace("orders-api", "billing-api"));
        System.out.println("4 wrong aud  -> " + verify(otherAud, now));

        System.out.println("5 expired    -> " + verify(token, 1764497700 + 61));
    }
}
```

```output
header    : eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9
payload   : eyJpc3MiOiJodHRwczovL2lkLmV4YW1wbGUuY29tIiwic3ViIjoidXNlci03IiwiYXVkIjoib3JkZXJzLWFwaSIsImlhdCI6MTc2NDQ5NjgwMCwiZXhwIjoxNzY0NDk3NzAwfQ
signature : BJt1tlCG2gameqyhAcPHG9UipclpbXSmPAZHbZ0sh20
decoded   : {"iss":"https://id.example.com","sub":"user-7","aud":"orders-api","iat":1764496800,"exp":1764497700}
1 valid      -> accept: sub=user-7
2 tampered   -> reject: bad signature
3 alg none   -> reject: alg none
4 wrong aud  -> reject: aud
5 expired    -> reject: expired
```

Read the output part by part.

**The header** decodes to `{"alg":"HS256","typ":"JWT"}`. `alg` names the signature algorithm; `typ` is an optional media-type hint. Headers often carry `kid` (key id), used to pick a verification key, as you will see under JWKS.

**The payload** decodes straight back to the JSON claims — the `decoded` line needed no key at all. This is the most important fact about JWTs: **the payload is readable by anyone who holds the token**. Never put passwords, secrets or sensitive personal data in it. If confidentiality is required, use JWE or, better, an opaque token.

**The signature** is computed over the exact ASCII string `base64url(header) + "." + base64url(payload)`. It is not computed over the JSON objects, which is why re-encoding the same claims with different whitespace produces a different, invalid token.

Now the verification cases. Token 2 changed `sub` to `admin` and kept the old signature; the recomputed HMAC no longer matches, so it is rejected — tampering is detected even though the attacker could read and edit the payload freely. Token 3 is the `alg: none` attack covered later. Token 4 has a perfectly valid signature but was meant for a different API. Token 5 is past its expiry plus leeway. The last two show that **a valid signature is necessary but not sufficient**: claims must be checked too.

The signature comparison uses `MessageDigest.isEqual`, which compares in constant time, instead of `Arrays.equals`, which returns as soon as a byte differs and can leak through timing how much of a forged signature was correct.

```mermaid title="How a JWS is produced and verified"
flowchart LR
  H["header JSON"] --> E1["base64url"]
  P["payload JSON"] --> E2["base64url"]
  E1 --> SI["signing input: h.p"]
  E2 --> SI
  SI --> SG["sign with key"]
  SG --> T["token: h.p.sig"]
  T --> V{"verify sig with expected alg and key"}
  V -->|ok| C{"check iss, aud, exp, nbf"}
  V -->|fail| R1["reject 401"]
  C -->|ok| A["accept"]
  C -->|fail| R2["reject 401"]
```

## iss, aud, exp, sub, nbf & iat {#c9-jwt-claims}

**Claims** are the name–value pairs in a JWT's payload. RFC 7519 registers seven short claim names with defined meanings; six of them matter for nearly every access token: `iss`, `sub`, `aud`, `exp`, `nbf` and `iat`. The seventh, `jti`, is a unique token id. Everything else — scopes, roles, tenant, email — is an application-defined claim.

Times in JWTs are **NumericDate** values: seconds (not milliseconds) since 1970-01-01T00:00:00Z. In the demo, `iat` 1764496800 is 2025-11-30T10:00:00Z and `exp` 1764497700 is fifteen minutes later. A frequent Java bug is writing `System.currentTimeMillis()` into `exp`, producing a token that expires in roughly the year 57,000.

| Claim | Name | Meaning | How to validate |
|---|---|---|---|
| `iss` | Issuer | Who created and signed the token, usually a URL such as `https://id.example.com` | Exact string match against the issuer you trust; also use it to choose the key set |
| `sub` | Subject | Whom the token is about: a stable user or client id | Use as the principal; it is unique only within the issuer |
| `aud` | Audience | Which recipient(s) the token is intended for; a string or an array | Reject unless your API's identifier is present |
| `exp` | Expiration time | The token must not be accepted on or after this time | Reject if `now >= exp` (plus a small leeway) |
| `nbf` | Not before | The token must not be accepted before this time | Reject if `now < nbf` (minus leeway) |
| `iat` | Issued at | When the token was created | Informational; can reject tokens issued implausibly far in the future or too long ago |
| `jti` | JWT ID | Unique id of this token | Optional; used for replay detection and denylists |

### Why each check exists

**`iss` stops tokens from other issuers.** If your API trusts several identity providers, or a provider hosts several tenants, a token from tenant A must not be accepted as if it came from tenant B. Pairing issuer with key set matters: keys should be looked up *per issuer*, never accepted from wherever the token says.

**`sub` must be paired with `iss`.** The value `12345` from your company login and `12345` from a social login are different people. Store users keyed by `(iss, sub)` and avoid using an email claim as the identity, since emails can change or be reassigned.

**`aud` stops token forwarding.** Suppose one identity provider issues tokens for your orders API and for a third-party analytics service. If the orders API does not check `aud`, the analytics vendor — or anyone who steals a token sent to it — can replay a token meant for analytics against your orders API. This is called a **token substitution** or **confused deputy** problem, covered further in [[c9-token-audience-binding]].

**`exp` limits the damage of theft.** Because a JWT cannot easily be revoked, its expiry is the main bound on how long a stolen token works. Access tokens typically live 5–60 minutes ([[c9-short-lived-access-tokens]]), with longer sessions maintained by refresh tokens ([[c9-refresh-token-rotation]]).

**`nbf` and `iat` handle time.** `nbf` lets an issuer mint a token that becomes valid later; `iat` lets a verifier enforce a maximum age independent of `exp`.

**Clock skew.** Issuer and API servers' clocks differ slightly, so validators allow a small **leeway**, commonly 30–60 seconds. Spring Security's `JwtTimestampValidator` defaults to 60 seconds. A leeway of hours defeats the point of `exp`.

### Application claims

Access tokens commonly add `scope` (space-separated OAuth scopes, see [[c9-oauth-scopes]]), `roles` or `groups`, a tenant id, and `client_id`. RFC 9068 (2021) standardises a JWT profile for OAuth access tokens, including `typ: "at+jwt"` in the header so an access token cannot be confused with an ID token. Keep custom claims small: the token travels on every request, and large tokens can exceed header size limits at proxies, often around 8 KB.

> [!WARNING] Claims are a snapshot
> A `roles: ["ADMIN"]` claim reflects permissions at issue time. If the user is demoted, the token keeps saying ADMIN until it expires. Use short lifetimes, and look up current permissions for high-risk operations.

## Signature Algorithms & alg:none {#c9-jwt-signature-alg}

The **signature algorithm** determines how a JWT is signed and who can verify it. Algorithms fall into two families: **symmetric** (HMAC), where the same secret signs and verifies, and **asymmetric** (RSA, ECDSA, EdDSA), where a private key signs and a public key verifies. The token's `alg` header names the algorithm, but a secure verifier never lets the token choose; this is the root of the two most famous JWT attacks.

### The algorithm families

| `alg` | Family | Key | Who can verify | Notes |
|---|---|---|---|---|
| `HS256` | HMAC with SHA-256 | Shared secret, at least 256 bits | Anyone with the secret — who can also *forge* tokens | Simple; fits one service signing and verifying its own tokens |
| `RS256` | RSA PKCS#1 v1.5 with SHA-256 | RSA key pair, 2048 bits or more | Anyone with the public key | The most widely supported; large signatures |
| `PS256` | RSA-PSS with SHA-256 | RSA key pair | Public key holders | More modern RSA padding |
| `ES256` | ECDSA P-256 with SHA-256 | EC key pair | Public key holders | Small keys and signatures |
| `EdDSA` | Ed25519 | EdDSA key pair | Public key holders | Fast, deterministic; support is newer |
| `none` | No signature | None | Everyone — and everyone can forge | Must be rejected for access tokens |

The deciding factor is **who needs to verify**. With HMAC, every verifier holds the signing secret, so any compromised microservice can mint tokens for any user. With asymmetric algorithms, only the identity provider holds the private key; the public key can be published freely. For tokens consumed by more than one service, asymmetric signatures are the right default. With HMAC, the secret must be truly random and at least as long as the hash output (RFC 7518 requires 256 bits for HS256); short human-chosen secrets can be brute-forced offline from a single captured token.

### The `alg: none` attack

RFC 7519 defines **unsecured JWTs** with `"alg": "none"` and an empty signature segment. Early libraries implemented `verify(token, key)` by reading `alg` from the header and dispatching to the matching algorithm. Given `none`, they performed no check and returned success. An attacker could take any token, change the payload to `"sub": "admin"`, set the header to `{"alg":"none"}`, delete the signature, and be accepted. Token 3 in the demo is exactly that shape, and it is rejected because the verifier insists on the algorithm it expects rather than reading it from the token.

### Algorithm confusion (key confusion)

A subtler variant affects services that expect RS256. The attacker takes the server's *public* RSA key, which is public by design, and uses its bytes as an HMAC secret to sign a forged token with `"alg": "HS256"`. A library that dispatches on the header computes HMAC with "the key it was given" — the same public key bytes — and the signature matches. The attacker never needed the private key.

Both attacks have one fix, recommended by the JWT Best Current Practices (RFC 8725): **the verifier decides the allowed algorithm(s) in configuration, and binds each key to exactly one algorithm.** A token whose `alg` does not match is rejected before any cryptography runs. Modern libraries do this when configured properly: Spring Security's `NimbusJwtDecoder` defaults to RS256 for JWK-set decoders and must be told explicitly to accept others. Never write code that reads `alg` from the token and passes it into a verification call.

Other header fields can be abused in the same spirit. `jku` (a URL to fetch keys from) and `jwk` (an embedded key) let a naive verifier fetch or accept a key chosen by the attacker. Ignore them unless matched against a strict allow-list; get keys only from the configured issuer.

> [!MISTAKE] Decoding is not verifying
> Many libraries offer a `decode` method that parses a token without checking the signature, useful for debugging. Using its result for access decisions is equivalent to trusting `alg: none`. Search code reviews for decode calls in request paths.

## JWKS & Signing-Key Rotation {#c9-jwt-jwks}

A **JSON Web Key Set (JWKS)** is a JSON document, published by an identity provider at a well-known HTTPS URL, that lists the public keys currently used to sign its tokens. Each key has a **key id (`kid`)**, and each token's header names the `kid` that signed it. This lets verifiers find the right key automatically and lets the issuer **rotate** keys — replace them on a schedule or after a compromise — without coordinating a deployment with every API.

### What a JWKS looks like

The format is defined by RFC 7517. An RSA public key is represented by its modulus `n` and exponent `e`:

```json title="https://id.example.com/.well-known/jwks.json (abridged)"
{
  "keys": [
    {
      "kty": "RSA",
      "kid": "2026-11",
      "use": "sig",
      "alg": "RS256",
      "n": "0vx7agoebGcQSuu...",
      "e": "AQAB"
    },
    {
      "kty": "RSA",
      "kid": "2026-08",
      "use": "sig",
      "alg": "RS256",
      "n": "xjlCRBqkOkx3...",
      "e": "AQAB"
    }
  ]
}
```

The URL is usually discovered from the issuer's OpenID Connect discovery document at `{iss}/.well-known/openid-configuration`, whose `jwks_uri` field points to the key set. In Spring Boot 3, setting `spring.security.oauth2.resourceserver.jwt.issuer-uri` makes the application read discovery, build a decoder with that JWKS, and validate `iss`; `jwk-set-uri` can be set directly instead.

### How verification uses it

1. The verifier receives a token, reads `kid` from the header, and looks it up in its **cached** copy of the JWKS for the configured issuer.
2. If the `kid` is found, it verifies with that key, using the algorithm bound to the key in configuration.
3. If the `kid` is unknown, it refreshes the JWKS once (rate-limited, so an attacker sending random `kid`s cannot make it hammer the provider) and tries again. If it is still unknown, the token is rejected.

Caching is essential: fetching keys on every request would add latency and make the identity provider a hard dependency for every API call. Spring's `NimbusJwtDecoder` caches the key set and refreshes it when it meets an unknown `kid`.

### Rotation without downtime

Rotation is a sequence that relies on the overlap of old and new keys.

| Phase | JWKS contains | Issuer signs with | Why |
|---|---|---|---|
| 1. Publish | old + new | old | Verifiers pick up the new key through normal cache refreshes before it is used |
| 2. Switch | old + new | new | Tokens signed with the old key are still in circulation and must keep verifying |
| 3. Retire | new | new | After the longest token lifetime plus cache time, no valid old-key token exists |

Skipping phase 1 causes an outage: tokens with a new `kid` arrive at verifiers whose cached key set does not contain it, and if refresh is slow or blocked, users get 401s. Removing the old key before its tokens expire logs users out early.

**Emergency rotation** after a private-key leak is different: remove the compromised key immediately and accept that tokens it signed — legitimate or forged — will fail. That is the correct fail-closed outcome. Keep private keys in a key-management service or hardware security module (HSM) so they never sit in application configuration ([[c9-secret-rotation]]).

## JWT vs Opaque Access Tokens {#c9-jwt-vs-opaque}

An access token can be either a **JWT** (self-contained: the claims travel inside it and are verified locally) or an **opaque token** (a random reference string with no readable content, which the resource server resolves by asking the issuer). Both are sent the same way — `Authorization: Bearer <token>` — so the choice is about where validation happens and what that implies for revocation, privacy and performance.

### How opaque tokens are validated

An opaque token looks like `2YotnFZFEjr1zCsicMWpAA`. The resource server cannot learn anything from it directly. It calls the authorization server's **token introspection** endpoint (RFC 7662), authenticating itself, and receives the token's status and claims:

```http title="Token introspection (RFC 7662)"
POST /oauth2/introspect HTTP/1.1
Host: id.example.com
Authorization: Basic b3JkZXJzLWFwaTpzZWNyZXQ=
Content-Type: application/x-www-form-urlencoded

token=2YotnFZFEjr1zCsicMWpAA
```

```json title="Introspection response"
{
  "active": true,
  "sub": "user-7",
  "aud": "orders-api",
  "scope": "orders:read",
  "exp": 1764497700
}
```

If the token was revoked a second ago, the next introspection returns `{"active": false}`. That freshness is the main reason to choose opaque tokens.

### Comparing them

| Concern | JWT access token | Opaque access token |
|---|---|---|
| Validation | Local signature and claim check | Network call to introspection (or a shared store) |
| Latency and availability | No dependency on the issuer per request | Issuer must be up and fast; usually cached briefly |
| Revocation | Effective only at `exp`, unless you add a denylist | Immediate (subject to cache time) |
| Privacy | Claims readable by the client and anyone who sees the token | Nothing readable; claims stay server-side |
| Size | Hundreds of bytes to several KB | Tens of bytes |
| Best fit | High-throughput internal APIs, many services, offline verification | Third-party clients, sensitive claims, strict revocation needs |

Two hybrid patterns are common. The **phantom token** pattern gives external clients an opaque token; the API gateway introspects it once and forwards a short-lived JWT to internal services, so outsiders see nothing while internal services verify locally. And JWT systems often add a **denylist** of revoked `jti` values, or a per-user "tokens issued before this time are invalid" timestamp, for emergencies ([[c9-token-revocation]]) — accepting a small amount of state to fix the revocation gap.

A useful rule: **a JWT access token is meant for the resource server, not the client**. Clients should treat access tokens as opaque strings even when they are JWTs, because the format can change. Information the client needs about the user belongs in the OIDC ID token or the userinfo endpoint ([[c9-userinfo]]).

## Validating JWT Claims on Every Request {#c9-jwt-every-request}

A resource server must **fully validate the JWT on every request** that carries one: parse it, verify the signature with a trusted key and the expected algorithm, then check issuer, audience, time claims and any required claims, and only then turn it into a principal for authorization. Validating once and caching "this user is fine" — or checking only some fields — re-opens the attacks this lesson has described.

### The checklist, in order

1. **Extract** the token from `Authorization: Bearer ...`. If it is missing, return 401 with `WWW-Authenticate: Bearer`.
2. **Parse** strictly: exactly three segments, valid Base64URL, valid JSON. Reject anything else.
3. **Check `alg`** against the configured allow-list (and `typ`, if your issuer sets `at+jwt`). Reject `none` and anything unexpected.
4. **Select the key** by `kid` from the configured issuer's JWKS. Ignore `jku`/`jwk` headers.
5. **Verify the signature** over the exact received `header.payload` bytes.
6. **Check `iss`** equals the trusted issuer.
7. **Check `aud`** contains this API's identifier.
8. **Check `exp` and `nbf`** against the current time with a small leeway.
9. **Check required claims** exist and have the right type, for example `sub` and `scope`.
10. **Build the principal** from `iss` + `sub` and pass scopes or roles to authorization ([[c9-roles-authorities-scopes]]).

Any failure in steps 2–9 returns 401 with `WWW-Authenticate: Bearer error="invalid_token"`, as RFC 6750 specifies. Authorization failures afterwards are 403 (see [[c9-authz-after-authn]]). Log the *reason* for each rejection — expired, bad signature, wrong audience — as metrics; a sudden spike in "unknown kid" usually means a key rotation went wrong, while a spike in "expired" may mean a client stopped refreshing.

### Why "every request" matters

Validating every request costs little: an RS256 verification takes on the order of tens of microseconds on a modern server, and ES256 is similar, with keys already cached. Skipping it costs a lot. Common shortcuts and why they fail:

- **Validating at the gateway only, then trusting a header such as `X-User-Id` internally.** Any internal caller, or anyone who reaches a service directly, can set that header. If you do terminate validation at the edge, internal services must still verify something — a forwarded JWT, mutual TLS ([[c4-mtls]]) — rather than trust plain headers.
- **Caching the decision by token string without honouring `exp`.** The cache outlives the token.
- **Checking `exp` but not `aud` or `iss`.** Valid tokens from other audiences or tenants are accepted.

### In Spring Security

Spring Boot 3 configures most of this from properties. `issuer-uri` gives JWKS discovery, signature verification, `iss` and timestamp validation; audience checking requires either the `spring.security.oauth2.resourceserver.jwt.audiences` property (Spring Boot 3.2 and later) or a custom validator. See [[c9-resource-server-jwt]] for the full setup.

```java title="SecurityConfig.java (Spring Boot 3, fragment)"
@Configuration
@EnableWebSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/public/**").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/orders/**").hasAuthority("SCOPE_orders:write")
                .anyRequest().authenticated())               // fail closed
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
            .build();
    }

    @Bean
    JwtDecoder jwtDecoder() {
        String issuer = "https://id.example.com";
        NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuer);
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>(
            JwtClaimNames.AUD, aud -> aud != null && aud.contains("orders-api"));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer), audience));
        return decoder;
    }
}
```

`JwtDecoders.fromIssuerLocation` reads the discovery document, so it needs the issuer reachable at startup. `createDefaultWithIssuer` adds the timestamp validator (60-second default leeway) and the issuer check; the extra `JwtClaimValidator` rejects tokens whose `aud` does not include `orders-api`. Spring's `BearerTokenAuthenticationFilter` runs this decoder on every request and maps the `scope` claim to `SCOPE_...` authorities for the rules above. This snippet needs Spring Security on the classpath and was not run here.

## In real systems

Most companies do not issue JWTs themselves; an identity provider (Okta, Auth0, Entra ID, Keycloak, Cognito) does, and services act as **resource servers** that only verify. Teams standardise one validation configuration — often a shared library or the gateway — so that every service checks the same issuer, audience and algorithms. Key rotation is automatic at the provider, and services rely on JWKS caching.

In microservice architectures, the user's JWT is often forwarded from service to service so each one can authorise against the original user, or exchanged for a narrower token (OAuth token exchange, RFC 8693) so downstream services receive only the audience and scopes they need. Browser apps increasingly keep JWTs out of the browser entirely using a BFF ([[c9-bff-cookie-session]]).

## Trade-offs and alternatives

JWTs give stateless, fast verification across many services and a standard format with mature libraries. In exchange they are hard to revoke before expiry, they expose their claims to whoever holds them, they grow with every added claim, and their flexibility (many algorithms, optional headers) has produced a long history of validation bugs. Opaque tokens trade a network call and an availability dependency for instant revocation and privacy. Server-side sessions ([[c9-sessions]]) remain the simplest and safest option for a single web application with a browser front end.

Use JWTs for access tokens consumed by your own APIs, with short lifetimes. Avoid them as long-lived credentials, as a replacement for browser sessions in a single application, or as a place to store anything secret.

## Common mistakes

**Thinking a JWT is encrypted.** It is signed and Base64URL-encoded. Anyone can read the payload. Keep secrets out.

**Letting the token pick the algorithm.** Leads to `alg: none` and algorithm-confusion forgeries. Configure allowed algorithms per key.

**Skipping `aud` or `iss`.** Tokens for other APIs or tenants become valid for yours.

**Using `decode` instead of `verify`.** Parsing without verification trusts attacker-controlled data.

**Weak HMAC secrets.** A dictionary word can be cracked offline from one token. Use at least 256 random bits, or asymmetric keys.

**Long-lived access tokens.** A 30-day JWT that cannot be revoked is a 30-day breach. Use minutes, with refresh tokens.

**Milliseconds in `exp`.** NumericDate is seconds; milliseconds produce effectively non-expiring tokens.

**Removing an old signing key too early.** Unexpired tokens fail and users are logged out; keep old keys published for the longest token lifetime.

## Interview perspective

> [!INTERVIEW] A strong answer to "how do you validate a JWT?"
> "I verify the signature with a key from the issuer's JWKS, chosen by `kid`, using the algorithm I configured — never the one in the header, which rules out `alg: none` and HS/RS confusion. Then I check `iss` matches the trusted issuer, `aud` contains my API, and `exp`/`nbf` with about a minute of leeway, plus required claims like `sub` and `scope`. I do it on every request; it's microseconds with cached keys. Failures are 401 with `invalid_token`; permission failures afterwards are 403."

Questions to be ready for:

- **What are the three parts of a JWT?** Header, payload, signature, each Base64URL-encoded; the signature covers `header.payload`.
- **Is a JWT encrypted?** Not by default (JWS); JWE exists for encryption.
- **How do you revoke a JWT?** Short lifetimes plus refresh-token revocation; for emergencies, a `jti` denylist or a per-user not-before timestamp; or use opaque tokens.
- **HS256 vs RS256?** Shared secret means every verifier can forge; RS256 lets only the issuer sign while anyone verifies with the public key.
- **How does key rotation work?** Publish the new key in JWKS first, switch signing, retire the old key after the longest token lifetime.
- **JWT or opaque?** Local verification and scale versus instant revocation and privacy; mention phantom tokens.

## Practice

1. Decode the demo token's header and payload by hand (or with `java.util.Base64`) and convert `iat` and `exp` to UTC times.
2. Add an `nbf` check to `JwtDemo.verify` with the same 60-second leeway and create a token that is rejected because it is not yet valid.
3. Change `JwtDemo` so `aud` may be either a string or an array of strings, and explain why the regex "parser" is no longer adequate.
4. Write the rotation plan for an issuer whose access tokens live 15 minutes and whose verifiers cache JWKS for 10 minutes. How long must the old key stay published after the switch?
5. A partner integration needs to call your API, and you must be able to cut it off instantly. Choose a token type and justify it.

```quiz
Q: An attacker edits a JWT's payload to change `"sub":"user-7"` to `"sub":"admin"` and keeps the original signature. What happens at a correctly implemented resource server?
- [ ] The token is accepted, because the header still says HS256
- [ ] The edit is impossible, because the payload is encrypted
- [x] The recomputed signature over the new header.payload does not match, so the token is rejected
- [ ] The token is accepted until its `exp` time
> The payload is only Base64URL-encoded, so the attacker can read and edit it. But the signature covers the exact encoded header and payload; changing either invalidates it. Integrity, not confidentiality, is what a JWS provides.
```

```quiz
Q: Why must a verifier configure the expected algorithm instead of reading `alg` from the token header?
- [ ] Reading the header is slower
- [ ] The header is encrypted with a different key
- [x] An attacker controls the header and can choose `none` or switch RS256 to HS256 with the public key as the secret
- [ ] RFC 7519 forbids the `alg` header
> The header is attacker-controlled input. Dispatching on it lets `alg: none` skip verification, or lets an HMAC signature made with the public RSA key pass. Fixing the algorithm per key in configuration closes both attacks.
```

```quiz
Q: An identity provider starts signing with a new key whose `kid` is not yet in the JWKS that APIs have cached, and APIs cannot refresh quickly. What is the likely result?
- [ ] Tokens are accepted, because the old key still verifies them
- [x] APIs reject the new tokens with 401 until they obtain the new key
- [ ] Tokens are accepted, because the `kid` header is optional
- [ ] Nothing, because JWKS is only used at login
> Verifiers select the key by `kid`. A token signed with an unpublished key cannot be verified, so a fail-closed API rejects it. The fix is to publish the new key in the JWKS before signing with it.
```

## Quick revision {#quick-revision}

- JWT (RFC 7519) = `base64url(header).base64url(payload).base64url(signature)`; usually a JWS; JWE encrypts.
- Base64URL is encoding, not encryption: **payload is readable**; no secrets or sensitive data.
- Signature covers the exact `header.payload` string; compare in constant time.
- Claims: `iss` issuer, `sub` subject (unique per issuer), `aud` audience, `exp`/`nbf` validity window, `iat` issued-at, `jti` id. Times are **seconds**.
- Leeway 30–60 s (Spring default 60 s); access tokens live minutes.
- HMAC: shared secret, every verifier can forge, ≥256-bit random key. RSA/ECDSA/EdDSA: private signs, public verifies — default for multi-service.
- `alg: none` and RS→HS **algorithm confusion**: fix by configuring allowed algorithms per key; ignore `jku`/`jwk`. Decode ≠ verify.
- JWKS (RFC 7517) at `jwks_uri`; `kid` selects key; cache, refresh on unknown `kid` with rate limit.
- Rotation: publish new → sign with new → retire old after max token lifetime + cache time.
- Opaque tokens: introspection (RFC 7662), instant revocation, private, but network-dependent. Phantom token hybrid.
- Every request: parse → alg → key → signature → iss → aud → exp/nbf → required claims → principal. Failure 401 `invalid_token`; permission 403.

## Key takeaways {#key-takeaways}

- A JWT is a signed, readable statement: the signature makes it tamper-evident, but it hides nothing and cannot easily be revoked.
- A valid signature is only the first check; issuer, audience and time claims must all be validated, every time.
- The verifier, not the token, chooses the algorithm and the key; that single rule defeats `alg: none` and algorithm-confusion attacks.
- Asymmetric signatures with a published JWKS let many services verify while only the issuer signs, and `kid`-based overlap lets keys rotate without downtime.
- Opaque tokens trade a network call for instant revocation and privacy; choose based on who consumes the token and how quickly access must be cut off.
- Keep access tokens short-lived, out of browser storage, and free of secrets.
