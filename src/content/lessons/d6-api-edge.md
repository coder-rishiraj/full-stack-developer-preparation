---
summary: Every public API needs a front door that decides who may come in, how often, with what, and where they go next. This lesson teaches what an API gateway does and how it differs from a load balancer, then the edge controls behind it, each in depth - authentication and authorization, rate limiting, idempotency keys, request validation, quotas and the web application firewall - with runnable simulations, sizing and failure walkthroughs.
difficulty: intermediate
minutes: 110
objectives:
  - Explain what an API gateway does, where it sits relative to load balancers, CDNs and a service mesh, and in which order its checks should run
  - Verify a bearer token the way a gateway does (signature, algorithm, expiry, issuer, audience, scope) and place coarse and fine-grained authorization correctly
  - Compare fixed-window, sliding-window and token-bucket rate limiting, size a distributed limiter, and choose fail-open or fail-closed behaviour per endpoint
  - Design an idempotency-key protocol that survives retries, concurrent duplicates and crashes without double side effects
  - Choose validation rules, quotas and WAF policies that stop bad traffic cheaply without blocking good users, and describe what happens when each edge component fails
---

## Introduction

When a mobile app, a browser or a partner's server calls your API, its request arrives from the open internet. Some of those requests are from your own users doing ordinary things. Some are from a partner whose retry loop has gone wrong and is sending the same request 500 times a second. Some carry a token that expired an hour ago. Some are from a script trying every user ID from 1 to a million to see whose invoices it can read. Some are 200 MB of JSON sent to an endpoint that expects 2 KB. If every service behind the API has to defend itself against all of that, each team writes the same checks slightly differently, and the weakest one decides how secure and how stable the whole system is.

The **edge** of a system is the layer that every external request passes through before it reaches application code. An **API gateway** is the component at that edge that understands API requests: it reads the path, method, headers and token, and applies policies before routing the request to the right backend service. Around and inside it sit the **edge controls** this lesson teaches: authentication and authorization (who is calling and what may they do), rate limiting (how often), idempotency (what happens when the same request arrives twice), request validation and quotas (is this request well-formed and within the plan's allowance), and the web application firewall (does this look like an attack).

None of these controls is complicated on its own. The engineering is in the details that interviewers probe and that production punishes: which check runs first, what key a limit is counted against, what the gateway does when the store behind a check is down, and how a retry of a payment avoids charging a card twice.

## Before you start

- **Load balancing and layer 4 versus layer 7** — the gateway is a specialised layer-7 reverse proxy, usually behind a load balancer. See [[d4-load-balancing]], [[d4-l4-vs-l7]] and [[d4-forward-reverse-proxy]].
- **HTTP methods and status codes** — idempotent methods, 401, 403, 429 and friends. See [[c4-http]] and [[d6-error-modelling]].
- **Authentication basics** — sessions, tokens, JSON Web Tokens (JWT) and OAuth 2.0 from an application developer's view are taught in [[c9-authentication]], [[c9-jwt]] and [[c9-oauth2]]. This lesson covers where those checks live in a system.
- **Idempotency in distributed systems** — why retries cause duplicates and how deduplication works in general. See [[d4-idempotency]].
- **API design** — resources, versioning and error formats that the gateway enforces. See [[d6-api-foundations]] and [[d6-resource-modelling]].

## The intuition: the front desk of an office building

Think of a large office building with many companies inside. At the entrance there is a front desk. Every visitor stops there. The receptionist checks an ID badge (authentication), looks up which floors that badge opens (authorization), notices that one courier has come through the door forty times in ten minutes and asks them to wait (rate limiting), refuses a delivery that is too big for the lift (validation), and recognises a person on the building's banned list (firewall). Then the receptionist tells the visitor which lift to take to which floor (routing). The companies upstairs do not each run their own security desk; they trust that whoever reaches their floor passed the front desk, and they make only the decisions that only they can make, such as whether this particular visitor may see this particular file.

A revolving door at the building entrance is the load balancer: it spreads people across several identical front-desk queues so that no single receptionist is overwhelmed, but it does not look at anyone's badge.

The analogy holds well, with two corrections. First, the front desk must not become the only line of defence: a company upstairs still checks that the visitor is allowed to open *this* file, because the receptionist does not know who owns which file. Second, a building's front desk handles a few hundred visitors an hour; an API gateway may handle a hundred thousand requests per second, so every check it performs must be cheap, and expensive checks must run only after cheap ones have thrown out the obvious junk.

## What an API gateway does

An API gateway is a **reverse proxy for APIs**: clients send requests to it as if it were the API, and it forwards each request to an internal service. What makes it a gateway rather than a plain proxy is that it applies **API-aware policies** on the way through. A typical gateway does some or all of the following:

| Responsibility | What it means | Why at the edge |
|---|---|---|
| TLS termination | Decrypts HTTPS, holds the public certificates | One place to manage certificates and protocol versions |
| Routing | Maps `POST /v1/orders` to the orders service, `GET /v1/users/{id}` to the users service | Clients see one API; services can be split, merged or moved behind it |
| Authentication | Verifies API keys, tokens or client certificates | Reject unauthenticated traffic before it costs a service anything |
| Coarse authorization | Checks scopes or plans: "this token may call orders endpoints" | Consistent, central, auditable |
| Rate limiting and quotas | Caps requests per client, per plan, per endpoint | Protects every service from one noisy client |
| Request validation | Size limits, content type, schema checks | Malformed traffic never reaches code that might mishandle it |
| Transformation | Header rewrites, protocol translation (HTTP/JSON to gRPC), response shaping | Lets internal protocols differ from the public contract |
| Observability | Access logs, metrics per route and client, trace IDs | One consistent record of every external call |
| Versioning and canaries | Route `/v2` or 5% of traffic to a new deployment | Release control without client changes |

The order of these checks matters, because a gateway's throughput is decided by how cheaply it rejects the requests it should reject. The principle is **cheapest rejection first, most expensive work last**.

```mermaid title="Order of checks at the edge"
flowchart LR
  C["Client"] --> E["CDN and DDoS edge: drop floods, cache"]
  E --> W["WAF: block known attack patterns, bad IPs"]
  W --> LB["Load balancer"]
  LB --> G1["Gateway: TLS, size and format limits"]
  G1 --> G2["Authenticate: verify token or key"]
  G2 --> G3["Rate limit and quota by client"]
  G3 --> G4["Validate body, coarse authorization"]
  G4 --> S["Service: fine-grained authorization, business logic"]
```

What to notice in the diagram: each stage throws out a class of bad traffic before the next, more expensive stage sees it. Volumetric floods die at the CDN or DDoS layer, which has the most capacity. Requests from known-bad addresses die at the firewall. Requests that are oversized or not even valid HTTP die before any token is verified. Rate limiting comes *after* authentication so that it can count by client identity rather than by IP address, but a separate, looser per-IP limit can sit before authentication to stop credential-stuffing floods. Only well-formed, authenticated, in-budget requests reach a service, where the authorization decisions that need business data are made.

Two architectural variations come up often:

- **Backend for frontend (BFF).** Instead of one gateway for every client, each client type (web app, mobile app, partner API) gets its own thin gateway that shapes responses for that client: the mobile BFF returns smaller payloads and aggregates three service calls into one. BFFs are also the standard way to keep tokens out of the browser: the browser holds an `HttpOnly` session cookie, and the BFF exchanges it for a token when calling services.
- **North-south versus east-west.** The gateway handles **north-south** traffic: requests entering the system from outside. Traffic between internal services is **east-west**, and it is usually handled by service-to-service clients or a service mesh, taught in [[d6-service-mesh]]. Pushing internal calls back out through the public gateway adds latency and a single point of failure for no benefit.

### Sizing a gateway tier

Gateways are stateless by design (state lives in stores such as Redis), so they scale horizontally behind a load balancer. A quick estimate for a public API:

- Peak traffic: 60,000 requests per second.
- Measured capacity of one gateway instance with TLS termination, JWT verification and a remote rate-limit check: assume 5,000 requests per second at 60% CPU. (Real figures vary widely with the proxy, the policies and the hardware; benchmark yours.)
- Instances for the load: 60,000 ÷ 5,000 = 12. Across three zones with one zone able to fail: 12 × 3 ÷ 2 = **18 instances**.
- Added latency budget: TLS and proxying well under a millisecond on a warm connection, local JWT verification tens of microseconds, a rate-limit round trip to Redis in the same zone about 0.5–1 ms. So the gateway adds roughly 1–3 ms at the median; the tail is dominated by the remote checks, which is why they need tight timeouts.

The gateway is on the path of *every* request, so it is a single point of failure by position even when it is redundant in deployment. Its availability must be higher than any service behind it, and its configuration changes must be rolled out as carefully as code. The failure walkthrough later shows why.

## API gateway vs load balancer {#d6-gateway-vs-load-balancer}

A **load balancer** spreads incoming connections or requests across several *identical* instances of one service so that none is overloaded and failed instances stop receiving traffic. An **API gateway** decides *which service* a request should go to and *whether it should go anywhere at all*, based on the request's content and the caller's identity. The two are often confused because modern products blur the line: a layer-7 load balancer can route by path, and most gateways can balance across instances. The useful distinction is about the question each one answers.

| Question | Load balancer | API gateway |
|---|---|---|
| Main job | "Which healthy instance of this service?" | "Which service, and is this caller allowed to reach it at all?" |
| Layer | Layer 4 (TCP/UDP connections) or layer 7 (HTTP) | Layer 7 only; must parse HTTP and often the body |
| Knows about | Instances, health checks, connection counts | Routes, API versions, clients, tokens, plans, schemas |
| Typical policies | Balancing algorithm, health checks, TLS termination, stickiness | Authentication, rate limits, quotas, validation, transformation, API analytics |
| State | Usually none beyond connection tables | Stateless instances backed by stores (keys, limits, idempotency) |
| Cost per request | Very low; layer 4 can handle millions of connections per box | Higher: parsing, crypto, remote lookups |
| Failure impact | A bad health check drains one service | A bad route or policy can break every API at once |

In practice they are layered rather than chosen between. A common arrangement from outside to inside:

```mermaid title="Typical layering at the edge of one region"
flowchart TB
  DNS["DNS or anycast"] --> L4["L4 load balancer: spreads TCP across gateways"]
  L4 --> GW1["Gateway instance"]
  L4 --> GW2["Gateway instance"]
  GW1 --> LBA["Service A load balancing: L7 LB or client-side"]
  GW2 --> LBB["Service B load balancing"]
  LBA --> A1["A instances"]
  LBB --> B1["B instances"]
```

Notice that there are two kinds of balancing in the picture: one in front of the gateway fleet (to spread clients over gateways) and one behind it (to spread each service's traffic over that service's instances). The gateway may do the second kind itself if it knows the instance list from service discovery ([[d6-client-server-discovery]]), or hand off to an internal load balancer.

**Choose a plain load balancer when** you have one service, or several services with no shared cross-cutting policy, or internal traffic. **Add a gateway when** external clients reach several services and you want authentication, limits, routing and analytics enforced the same way for all of them. **Do not put a gateway in front of everything by reflex**: for a single monolith, the application framework's middleware does the same job with one fewer network hop, and in interviews spending ten minutes on the gateway is time not spent on the interesting part of the design.

Related components that interviewers like to distinguish:

- **Reverse proxy** — the general category: anything that accepts client requests and forwards them to servers. Load balancers and gateways are both reverse proxies.
- **Ingress controller** — in Kubernetes, the component that implements routing rules for traffic entering the cluster; often an L7 proxy that can grow into a gateway.
- **Service mesh** — proxies that handle east-west traffic between services; covered in [[d6-service-mesh]].
- **CDN** — caches responses close to users and absorbs floods; it can run edge logic too, but it is not where per-user API policy usually lives ([[d5-cdn]]).

```quiz
Q: A team runs one Spring Boot monolith on six instances. A colleague proposes adding an API gateway "for scalability". What is the most accurate assessment?
- [ ] Correct: without a gateway the six instances cannot share load
- [x] A load balancer already spreads load across the six instances; a gateway adds value only for cross-cutting policy across several services, which the monolith's own middleware can handle
- [ ] Correct: gateways are required for HTTPS
- [ ] Wrong: gateways cannot be used with monoliths
> Spreading load across identical instances is the load balancer's job, and it is already there. A gateway earns its place when several services need the same authentication, limits and routing enforced in one place. With a single monolith, middleware inside the app does that with one less hop and one less component to operate. Load balancers terminate TLS too, and gateways can front monoliths; it is rarely worth it.
```

## Authentication and authorization {#d6-authentication}

**Authentication** (often shortened to AuthN) answers "who is making this request?". **Authorization** (AuthZ) answers "is this caller allowed to do this particular thing to this particular resource?". An API has to answer both on *every* request, because HTTP APIs are usually stateless: nothing about the previous request vouches for this one. The two are separate steps with separate failure codes, and most serious API security incidents come from getting the second one wrong, not the first.

### Who is calling: identities and credentials

APIs serve several kinds of caller, and each uses a different credential.

| Caller | Typical credential | How it is checked | Watch out for |
|---|---|---|---|
| A user in a browser app | Session cookie (via a BFF), or a short-lived access token from an OAuth 2.0 / OpenID Connect (OIDC) login with PKCE | Session lookup, or token signature and claims | Tokens in `localStorage` can be stolen by cross-site scripting; prefer `HttpOnly` cookies through a BFF |
| A user in a mobile app | Access token plus refresh token from an OIDC login with PKCE | Token signature and claims | Refresh tokens are long-lived secrets on a device; rotate them and detect reuse |
| A partner's server | API key, or OAuth 2.0 client credentials (client ID and secret exchanged for a short-lived token) | Key lookup (stored hashed), or token verification | Keys in source code and logs; no expiry; one key shared by many systems |
| An internal service | Mutual TLS (mTLS) certificate, or a service token | Certificate chain and identity in the certificate, or token | Trusting the internal network instead of verifying |
| A high-trust business partner | mTLS, sometimes signed requests (each request carries a signature over its contents) | Certificate or signature verification | Certificate rotation and expiry outages |

A few terms used above, defined once. **OAuth 2.0** is a framework for issuing **access tokens**: short-lived credentials that say a client may act within certain **scopes** (named permissions such as `orders:read`). **OpenID Connect (OIDC)** adds user login on top of OAuth 2.0. **PKCE** (Proof Key for Code Exchange) protects the login flow for apps that cannot keep a secret, such as browser and mobile apps. A **JSON Web Token (JWT)** is a common token format: three base64url-encoded parts (header, claims, signature), where the claims say who the subject is, who issued the token, which API it is for, when it expires and what scopes it carries. A JWT is **signed, not encrypted**: anyone holding it can read the claims, so it must not contain secrets.

API keys deserve one rule of their own: **store only a hash of each key**, like a password, and show the full key to the customer only once. Give keys a visible prefix (`sk_live_...`) so that leaked keys can be detected by secret scanners, and support several active keys per client so that rotation needs no downtime.

### Verifying a token at the gateway

The main appeal of self-contained tokens such as JWTs is that the gateway can verify them **locally**, without calling the identity provider on every request. It fetches the provider's public keys once (from a **JWKS**, a JSON Web Key Set endpoint), caches them, and checks each token with pure computation. The checks are a fixed list, and skipping any one of them is a known vulnerability. The program below runs them in order against six tokens. It uses an HMAC shared secret (HS256) so it is self-contained; gateways more often verify RS256 or ES256 signatures with public keys, but the order and meaning of the checks are the same.

```java title="JwtCheck.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// What a gateway checks before it trusts a bearer token. HS256 (shared secret) keeps the
// example self-contained; production gateways usually verify RS256/ES256 with keys from JWKS.
public class JwtCheck {
    static final byte[] SECRET = "demo-secret-at-least-32-bytes-long!!".getBytes(StandardCharsets.UTF_8);
    static final long NOW = 1_800_000_000L;          // fixed "current time" in epoch seconds
    static final long LEEWAY = 30;                   // tolerate small clock skew between hosts
    static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    static final Base64.Decoder D64 = Base64.getUrlDecoder();

    static byte[] hmac(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.US_ASCII));
    }

    static String sign(String headerJson, String payloadJson) throws Exception {
        String input = B64.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8)) + "."
                + B64.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return input + "." + B64.encodeToString(hmac(input));
    }

    static String claim(String json, String name) {   // tiny extractor; use a JSON library for real
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^\",}]*)\"?").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static String verify(String token, String expectedIss, String expectedAud, String neededScope)
            throws Exception {
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) return "401 malformed token";
        String header = new String(D64.decode(parts[0]), StandardCharsets.UTF_8);
        // Pin the algorithm: never let the token choose it ("none", or RS256/HS256 confusion).
        if (!"HS256".equals(claim(header, "alg"))) return "401 unexpected alg " + claim(header, "alg");
        byte[] expected = hmac(parts[0] + "." + parts[1]);
        // Constant-time comparison so response timing does not leak the signature.
        if (!MessageDigest.isEqual(expected, D64.decode(parts[2]))) return "401 bad signature";
        String p = new String(D64.decode(parts[1]), StandardCharsets.UTF_8);
        if (Long.parseLong(claim(p, "exp")) + LEEWAY < NOW) return "401 token expired";
        if (Long.parseLong(claim(p, "nbf")) - LEEWAY > NOW) return "401 token not valid yet";
        if (!expectedIss.equals(claim(p, "iss"))) return "401 wrong issuer";
        if (!expectedAud.equals(claim(p, "aud"))) return "401 token meant for another API";
        String scope = claim(p, "scope");
        if (scope == null || !(" " + scope + " ").contains(" " + neededScope + " "))
            return "403 missing scope " + neededScope;
        return "OK sub=" + claim(p, "sub") + " tenant=" + claim(p, "tenant");
    }

    public static void main(String[] args) throws Exception {
        String h = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String base = "\"iss\":\"https://id.example.com\",\"sub\":\"user-7\",\"tenant\":\"t-1\","
                + "\"nbf\":1799999000,";
        String good = sign(h, "{" + base + "\"aud\":\"orders-api\",\"exp\":1800000600,"
                + "\"scope\":\"orders:read orders:write\"}");
        String readOnly = sign(h, "{" + base + "\"aud\":\"orders-api\",\"exp\":1800000600,"
                + "\"scope\":\"orders:read\"}");
        String expired = sign(h, "{" + base + "\"aud\":\"orders-api\",\"exp\":1799999900,"
                + "\"scope\":\"orders:write\"}");
        String otherAud = sign(h, "{" + base + "\"aud\":\"billing-api\",\"exp\":1800000600,"
                + "\"scope\":\"orders:write\"}");
        // An attacker edits the payload (more scopes) but cannot recompute the signature.
        String[] g = good.split("\\.");
        String tampered = g[0] + "." + B64.encodeToString(("{" + base
                + "\"aud\":\"orders-api\",\"exp\":1800000600,\"scope\":\"orders:write admin\"}")
                .getBytes(StandardCharsets.UTF_8)) + "." + g[2];
        String algNone = B64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8))
                + "." + g[1] + ".";

        String[][] cases = {{"valid token", good}, {"read-only scope", readOnly},
            {"expired", expired}, {"other audience", otherAud}, {"tampered payload", tampered},
            {"alg none", algNone}};
        for (String[] c : cases) {
            System.out.printf("%-17s POST /orders -> %s%n", c[0],
                    verify(c[1], "https://id.example.com", "orders-api", "orders:write"));
        }
    }
}
```

```output
valid token       POST /orders -> OK sub=user-7 tenant=t-1
read-only scope   POST /orders -> 403 missing scope orders:write
expired           POST /orders -> 401 token expired
other audience    POST /orders -> 401 token meant for another API
tampered payload  POST /orders -> 401 bad signature
alg none          POST /orders -> 401 unexpected alg none
```

Each line of output corresponds to a real attack or bug:

- **The algorithm is pinned by the server, never read from the token.** The `alg none` token claims to need no signature at all. Early JWT libraries honoured that, letting anyone forge any token. A related attack, **algorithm confusion**, presents an HS256 token to a server expecting RS256, hoping the library uses the *public* key as an HMAC secret. Configuring the expected algorithm per issuer closes both.
- **The signature covers header and claims.** The tampered token added `admin` to its scopes; the signature no longer matches, so it is rejected. The comparison is constant-time so that an attacker cannot learn the correct signature byte by byte from response timings.
- **Expiry and not-before are checked with a small leeway** for clock skew between machines, typically under a minute.
- **Issuer and audience prevent token reuse across systems.** The `other audience` token is genuine and unexpired, but it was issued for the billing API. Without an audience check, a token stolen from (or legitimately issued to) one low-value service could be replayed against another.
- **Scope failure is a 403, everything else is a 401.** The read-only token proves who the caller is; it does not permit this action.

### Opaque tokens, revocation and the trade-off

The alternative to a self-contained JWT is an **opaque token**: a random string that means nothing on its own. The gateway checks it by asking the authorization server (OAuth **token introspection**) or by looking it up in a session store. The trade-off is classic:

| | Self-contained (JWT) | Opaque (introspection or lookup) |
|---|---|---|
| Per-request cost | Local CPU only; scales with gateways | A network call per request (cache it for a few seconds to minutes) |
| Revocation | Hard: a stolen token is valid until it expires | Immediate: delete it and the next check fails |
| Identity provider outage | Existing tokens keep working until expiry | Every request fails unless cached |
| Information exposure | Claims are readable by whoever holds the token | Nothing to read |

Most systems combine them: **short-lived JWT access tokens** (5–15 minutes) verified locally, plus **refresh tokens** that are opaque, stored server-side and rotated on each use. Revoking a user then means revoking their refresh token and accepting that an access token may live for a few more minutes. If even that is unacceptable (an employee fired for fraud, a token known to be stolen), keep a small **deny-list** of token IDs (`jti` claims) in a fast store, checked by the gateway; it only needs to hold entries until the tokens would have expired anyway.

Estimate the JWKS and deny-list load to see why this works. With 60,000 requests per second, verifying locally costs no network calls; refreshing the JWKS once every few minutes per gateway instance is negligible. A deny-list check is one in-memory or Redis lookup per request; if it lives in Redis, that is 60,000 lookups per second, so many gateways keep the (tiny) list in memory and refresh it every few seconds instead.

### Authorization: coarse at the edge, fine in the service

The gateway can enforce **coarse authorization**: does this token carry the `orders:write` scope, does this API key's plan include the analytics endpoints, is this an admin route that requires a staff identity? These checks need only the token and the route.

It *cannot* enforce **fine-grained authorization** without business data: may user 7 read invoice 1234? Only the invoices service knows that invoice 1234 belongs to tenant `t-9`. This object-level check is where the most common serious API vulnerability lives. In the OWASP API Security Top 10 (2023 edition), the first entry is **Broken Object Level Authorization (BOLA)**: an API authenticates the caller correctly and then returns any object whose ID the caller asks for. Changing `/invoices/1234` to `/invoices/1235` in the URL leaks another customer's invoice. The fix is a check in the service on every object access ("does this object's tenant match the token's tenant claim, and does this user have a role that allows this action on it?"), ideally enforced by a shared library or by scoping every query by tenant so that forgetting the check is hard.

So the split is: **the gateway proves identity and enforces route-level permissions; the service enforces object-level permissions.** A design that does only the first is the single most common security flaw interviewers look for.

### Passing identity to internal services

After the gateway authenticates a request, internal services need to know who the caller is. There are two broad options. The gateway can **forward the original token**, and each service verifies it again (cheap with local verification) and reads the claims. Or the gateway can replace it with an **internal token** or signed header that carries the verified identity, sometimes using OAuth **token exchange** to mint a token scoped to the internal call. What you must not do is forward a plain header such as `X-User-Id: 7` that services trust blindly: any path that reaches a service without passing through the gateway (a misconfigured route, a compromised internal host) can then impersonate anyone. Internal calls should be authenticated too, usually with mTLS between services, which a service mesh can provide.

### Choosing the status code

| Situation | Status | Notes |
|---|---|---|
| No credentials, malformed, expired, bad signature, wrong audience | **401 Unauthorized** | Despite its name, it means unauthenticated. Must include a `WWW-Authenticate` header naming the scheme. |
| Authenticated, but not permitted (missing scope, wrong role) | **403 Forbidden** | Retrying with the same credentials will not help. |
| Authenticated, but the object belongs to someone else | **404 Not Found** (often) | Hides whether the object exists, so IDs cannot be probed; 403 is acceptable when existence is not secret. |

Rate-limit the authentication endpoints themselves (login, token, password reset) more strictly than anything else, because they are the target of credential-stuffing attacks.

```quiz
Q: An API gateway verifies JWTs (signature, expiry, issuer, audience, scopes) for every request. A penetration tester logs in as customer A and reads customer B's orders by changing the order ID in the URL. Where is the bug?
- [ ] In the gateway: it should verify the signature more strictly
- [ ] In the token: it should be encrypted, not only signed
- [x] In the orders service: it never checks that the requested order belongs to the caller's tenant
- [ ] Nowhere: a valid token with `orders:read` is allowed to read any order
> The gateway did its job: the caller really is customer A and really has `orders:read`. Whether a particular order belongs to customer A is business data that only the orders service has. This is Broken Object Level Authorization, the top item in the OWASP API Security Top 10. Encrypting the token changes nothing about which orders the service returns, and a scope names an action, not a set of objects.
```

## Rate limiting {#d6-rate-limiting}

**Rate limiting** caps how many requests a client may make in a period of time, and rejects (or delays) the rest. It exists for three different reasons, and it helps to know which one you are serving, because they lead to different limits:

1. **Protection.** One buggy retry loop or one aggressive scraper should not be able to exhaust database connections and take the API down for everyone.
2. **Fairness.** On a shared platform, one large tenant should not use up capacity that other tenants paid for. This is the noisy-neighbour problem.
3. **Commercial tiers.** The free plan gets 100 requests per minute and the enterprise plan 10,000; the limit is part of the product.

A rate limiter makes three decisions: **what to count against** (the key), **how to count** (the algorithm), and **where the count lives** (local memory or a shared store). The answer to the third question is what makes it a distributed-systems problem. The building-block design of a full limiter service is in [[d10-rate-limiter]]; cluster-wide limits as an overload defence are in [[d7-rate-limiting]].

### Choosing the key

Count against the most specific *trustworthy* identity available:

- **API key, client ID or user ID** for authenticated traffic. This is fair (each customer gets their own budget) and hard to dodge.
- **Tenant or organisation** as well, so that a customer cannot multiply their limit by creating more keys.
- **IP address** only for unauthenticated traffic (login, sign-up, public pages), and loosely: thousands of users behind one corporate network or mobile carrier gateway share an address, while one attacker can rotate through thousands of addresses.
- **Endpoint cost.** A search that scans an index is not worth the same as a health check. Either give expensive routes their own limits, or let each request consume a **weighted** number of tokens (search costs 5, a simple read costs 1).

Often several limits apply at once: 100 requests per second per key, 1,000 per second per tenant, 10 searches per second per key, and a global cap per endpoint that protects the service no matter how many clients there are.

### How to count: the algorithms

The four algorithms you should know differ in memory, accuracy at window boundaries, and how they treat bursts.

- **Fixed window counter.** One counter per key per calendar window (for example per minute). Simple and cheap: one integer. Its flaw is the boundary: a client can use the whole limit at the end of one window and the whole limit again at the start of the next.
- **Sliding window log.** Store a timestamp for every accepted request and count those in the last 60 seconds. Exact, but memory grows with the limit (100,000 per minute means up to 100,000 timestamps per key).
- **Sliding window counter.** Keep the counts for the current and previous fixed windows, and estimate the last 60 seconds as `previous × (fraction of previous window still in range) + current`. Two integers, much better at boundaries, but an estimate that assumes requests were spread evenly.
- **Token bucket.** A bucket holds up to `capacity` tokens and refills at `rate` tokens per second; each request takes one token (or its weight) or is rejected. `capacity` sets the largest burst; `rate` sets the long-run average. A **leaky bucket** is the mirror image: requests join a queue that drains at a fixed rate, which smooths output to a constant rate instead of allowing bursts.

The simulation applies each algorithm to the same client, configured for about 100 requests per 60 seconds. The client sends 100 requests in the last 10 seconds of one minute and 100 in the first 10 seconds of the next, then settles to 3 per second, which is above the limit.

```js title="rate-limit-algorithms.js"
// Three rate-limit algorithms, one client, one limit: about 100 requests per 60 seconds.
// The client fires 100 requests at the end of one minute and 100 at the start of the next,
// then settles to 3 requests per second. Times are simulated, in seconds.
const LIMIT = 100, WINDOW = 60;

class FixedWindow {
  constructor() { this.window = -1; this.count = 0; }
  allow(t) {
    const w = Math.floor(t / WINDOW);
    if (w !== this.window) { this.window = w; this.count = 0; }
    return this.count < LIMIT ? (this.count++, true) : false;
  }
}

class SlidingWindowCounter {
  // Keeps only two counters; estimates the last 60 s by weighting the previous window.
  constructor() { this.window = -1; this.curr = 0; this.prev = 0; }
  allow(t) {
    const w = Math.floor(t / WINDOW);
    if (w !== this.window) {
      this.prev = w === this.window + 1 ? this.curr : 0;
      this.curr = 0; this.window = w;
    }
    const elapsed = (t % WINDOW) / WINDOW;
    const estimate = this.prev * (1 - elapsed) + this.curr;
    return estimate < LIMIT ? (this.curr++, true) : false;
  }
}

class TokenBucket {
  // capacity = largest burst; refill = sustained rate (100 per 60 s here)
  constructor(capacity, perSecond) { this.cap = capacity; this.rate = perSecond; this.tokens = capacity; this.last = 0; }
  allow(t) {
    this.tokens = Math.min(this.cap, this.tokens + (t - this.last) * this.rate);
    this.last = t;
    return this.tokens >= 1 ? (this.tokens -= 1, true) : false;
  }
}

const trace = [];
for (let i = 0; i < 100; i++) trace.push(50 + i * 0.1);   // t = 50.0 .. 59.9
for (let i = 0; i < 100; i++) trace.push(60 + i * 0.1);   // t = 60.0 .. 69.9
for (let t = 70; t < 180; t += 1 / 3) trace.push(+t.toFixed(3)); // 3 per second afterwards

function run(name, limiter) {
  const allowed = trace.filter((t) => limiter.allow(t));
  // worst case: the most requests allowed in any 60-second span
  let worst = 0;
  for (let i = 0, j = 0; i < allowed.length; i++) {
    while (allowed[i] - allowed[j] >= WINDOW) j++;
    worst = Math.max(worst, i - j + 1);
  }
  const burst = allowed.filter((t) => t >= 50 && t < 70).length;
  const steady = allowed.filter((t) => t >= 120 && t < 180).length;
  console.log(`${name.padEnd(27)} allowed ${String(allowed.length).padStart(3)}/${trace.length}` +
    `  in the 20 s burst ${String(burst).padStart(3)}  worst 60 s ${String(worst).padStart(3)}` +
    `  steady minute ${steady}`);
}
run('fixed window', new FixedWindow());
run('sliding window counter', new SlidingWindowCounter());
run('token bucket (100, 1.67/s)', new TokenBucket(100, LIMIT / WINDOW));
run('token bucket (20, 1.67/s)', new TokenBucket(20, LIMIT / WINDOW));
```

```output
fixed window                allowed 300/530  in the 20 s burst 200  worst 60 s 200  steady minute 100
sliding window counter      allowed 300/530  in the 20 s burst 117  worst 60 s 183  steady minute 100
token bucket (100, 1.67/s)  allowed 316/530  in the 20 s burst 133  worst 60 s 199  steady minute 100
token bucket (20, 1.67/s)   allowed 236/530  in the 20 s burst  53  worst 60 s 119  steady minute 100
```

Read the columns, not only the totals.

- **Fixed window let 200 requests through in 20 seconds**, twice the intended rate, because the burst straddled the minute boundary. "Worst 60 s" shows that some 60-second span saw 200 accepted requests. For protection, that 2× spike is exactly what the backend could not absorb.
- **The sliding window counter cut the boundary burst to 117**, but some 60-second span still saw 183, because its estimate assumed the previous minute's 100 requests were spread evenly when they were in fact all at the end. It is a good, cheap approximation, not an exact limit.
- **A token bucket's worst case is capacity plus refill.** With capacity 100, any 60 seconds can see up to 100 (the stored burst) + 100 (refill) = 200 requests. That is not a bug; it is the definition. If you need "never more than 100 in any minute", pick a smaller capacity: with capacity 20, the worst minute is 119 and bursts are limited to 20 in quick succession.
- **All of them converge on the same steady rate**, 100 per minute, once the client is consistently over the limit. The algorithms differ only in how they treat bursts and boundaries.

Choose a token bucket when short bursts are fine and expected (most public APIs: a page load fires ten calls at once), a sliding window counter when you want cheap, nearly boundary-free per-minute limits, a sliding log only when exactness matters and limits are small, and a leaky bucket (or a queue) when the downstream needs a smooth constant rate, such as a partner API that allows exactly 10 calls per second.

### Where the count lives

With one gateway instance, the counter lives in memory. With 18 instances, a client's requests are spread across all of them, and each instance sees only a fraction. There are three approaches.

**Local limits divided by instance count.** Each instance allows `limit ÷ N`. No network calls, but it is inaccurate: load balancing is not perfectly even, a client with long-lived connections may hit only two instances, and N changes with autoscaling. Acceptable for coarse protection limits; wrong for billing tiers.

**A central store.** Each request performs an atomic check-and-increment in a shared store, usually Redis. Atomicity is essential: a read followed by a separate write lets two gateways both read 99 and both allow the 100th request. Redis offers atomic `INCR` with an expiry for fixed windows, and Lua scripts (or functions) that run the token-bucket arithmetic as one atomic step. Cost: one round trip, about half a millisecond to a millisecond in the same zone, on every request.

**Hybrid.** Each instance keeps a local token bucket and periodically (every few hundred milliseconds) reconciles with the central store, or leases a batch of tokens from it. This trades a little accuracy for far fewer remote calls, and it keeps working briefly if the store is slow.

Estimate the central approach for the 60,000 requests per second API:

- One atomic script call per request: **60,000 Redis operations per second**, more if several limits apply (per key and per tenant: 120,000).
- A single Redis shard handles on the order of 100,000 simple operations per second (approximate; depends on hardware and script cost). So shard the keys across a small cluster, for example 4 shards for headroom.
- Memory: 50,000 active keys × 2 limits × ~100 bytes ≈ 10 MB. Trivial; the constraint is operations per second and latency, not space.
- **Hot keys**: one enterprise tenant sending 20,000 requests per second has all its counter updates on one shard. Use the hybrid approach for very large tenants, or split their limit across several sub-keys.

### Telling the client

A rejected request should get **`429 Too Many Requests`** with a **`Retry-After`** header (seconds to wait, or a date). Without `Retry-After`, well-meaning clients retry immediately and the limiter spends its capacity rejecting retries. Many APIs also return the client's current budget on every response, conventionally as `X-RateLimit-Limit`, `X-RateLimit-Remaining` and `X-RateLimit-Reset`; an IETF draft standardises similar `RateLimit` and `RateLimit-Policy` fields, so check its current status before relying on exact names.

```http title="A rate-limited response"
HTTP/1.1 429 Too Many Requests
Retry-After: 12
Content-Type: application/problem+json

{"type":"https://api.example.com/problems/rate-limited",
 "title":"Too many requests","detail":"Limit is 100 requests per minute for this key."}
```

For partners and internal clients, document the limits, return the headers, and make client libraries respect `Retry-After` with jittered backoff. Rejected requests should be cheap: the limiter runs before any expensive work.

### When the limiter's store is down: fail open or fail closed?

If Redis is unreachable, the gateway must choose. **Failing open** allows the request without a limit; **failing closed** rejects it. Neither is right everywhere:

| Endpoint | Choice | Reason |
|---|---|---|
| Ordinary reads and writes for authenticated customers | Fail open, with a local fallback limit per instance | Limits exist mainly to stop abuse; refusing all paying customers because a counter store is down turns a minor outage into a total one |
| Login, password reset, one-time-code verification | Fail closed, or fall back to a strict local limit | Without a limit, attackers can guess passwords or codes at full speed |
| Expensive operations protected by the limit (bulk export, outbound SMS that costs money) | Fail closed or a strict local limit | The limit is the only thing preventing a large bill or overload |

The best answer in practice is "fail to a local limit": each gateway falls back to an in-memory token bucket sized as a conservative share of the global limit. Whatever you choose, decide it per endpoint in advance, alert on it, and put a short timeout (a few milliseconds) on the limiter call so that a *slow* Redis does not add its latency to every request.

```quiz
Q: A public API sets a token bucket with capacity 600 and refill 10 tokens per second per API key, intending "600 requests per minute". What is the largest number of requests one key can get through in a single 60-second span?
- [ ] 600
- [ ] 610
- [x] 1,200
- [ ] Unlimited, because tokens refill continuously
> A full bucket allows a burst of 600 immediately, and during the next 60 seconds it refills 10 × 60 = 600 more tokens, each usable as it arrives. So one 60-second span can see 600 + 600 = 1,200 accepted requests. If the intent is "at most 600 in any minute", the capacity must be much smaller (and the burst allowance stated separately), or a sliding window used instead.
```

## Idempotency keys {#d6-idempotency}

An operation is **idempotent** if performing it several times has the same effect as performing it once. Setting a thermostat to 21 °C is idempotent; pressing "raise by one degree" is not. In APIs, idempotency matters because of retries: a client sends a request, the connection drops before the response arrives, and the client cannot tell whether the server did the work. If the request was "create a payment", retrying may charge the card twice; not retrying may lose the payment. An **idempotency key** is a client-chosen unique identifier for one *intent* that lets the server recognise a retry and return the original result instead of doing the work again.

### Which methods are idempotent by design

HTTP defines some methods as idempotent (RFC 9110): `GET`, `HEAD`, `OPTIONS`, `PUT` and `DELETE`. Repeating `PUT /users/7/email` with the same body leaves the same state; repeating `DELETE /orders/9` leaves the order deleted (the second call may return 404, but the *state* is the same). `POST` and `PATCH` are not idempotent in general: `POST /payments` twice creates two payments.

You can often avoid the problem by design. If the **client chooses the resource ID**, creation becomes a `PUT /payments/{client-generated-id}`, which is idempotent, and a unique constraint on that ID stops duplicates. When the API must use `POST` (the server assigns IDs, or the operation is an action such as "send" or "transfer"), add an idempotency key. The general theory, including deduplication in queues and consumers, is in [[d4-idempotency]] and [[d4-deduplication]].

### The protocol

The widely used convention, popularised by payment APIs and being standardised in an IETF draft, works like this:

1. The client generates a unique key (a UUID) **once per user intent**, for example when the user presses "Pay", and sends it in an `Idempotency-Key` header. Every retry of that intent reuses the same key. A new intent gets a new key.
2. The server scopes the key to the authenticated client (two clients may pick the same key by accident) and stores, atomically, a record for it before doing the work: the key, a **fingerprint** of the request (a hash of method, path and canonical body), a state of `IN_PROGRESS`, and a lock expiry.
3. When the work completes, the server stores the final response (status code and body) with the record and marks it `COMPLETED`.
4. A later request with the same key and the same fingerprint gets the **stored response replayed**, with the original status code (a replayed creation returns `201`, not `200`), and no work is done.
5. The same key with a *different* fingerprint is a client bug and is rejected (the IETF draft uses `422 Unprocessable Content`; some APIs use `400` or `409`).
6. The same key while the first request is still `IN_PROGRESS` is rejected with `409 Conflict` (or made to wait), so two concurrent duplicates cannot both run.
7. Records expire after a retention period, commonly 24 hours to a few days, after which the key may be treated as new.

The simulation implements that state machine and runs the important cases, including a server crash between claiming a key and finishing the work.

```js title="idempotency-keys.js"
// An idempotency layer in front of "create payment". The store row for a key moves from
// IN_PROGRESS to COMPLETED; the claim step must be atomic (here, one synchronous Map update;
// in production, an INSERT on a unique key or a Redis SET NX in the same store as the result).
const store = new Map();          // `${client}:${key}` -> { hash, state, response, lockedUntil }
let charges = 0, now = 0;
const LOCK_MS = 30000;            // how long an IN_PROGRESS claim is honoured

const fingerprint = (body) => JSON.stringify(body);   // real systems hash a canonical form

function createPayment(client, key, body, crashMidway = false) {
  const id = `${client}:${key}`;
  const row = store.get(id);
  if (row) {
    if (row.hash !== fingerprint(body)) return '422 key reused with a different request body';
    if (row.state === 'COMPLETED') return `${row.response} (replayed, not charged again)`;
    if (now < row.lockedUntil) return '409 a request with this key is still in progress';
    // the earlier attempt died mid-way and its claim expired: safe to take over
  }
  store.set(id, { hash: fingerprint(body), state: 'IN_PROGRESS', response: null,
                  lockedUntil: now + LOCK_MS });
  if (crashMidway) return '(server crashed before doing the work; no response sent)';
  charges++;                      // the side effect: in reality, same transaction as the row
  const response = `201 payment pay_${charges} for ${body.amount}`;
  store.set(id, { hash: fingerprint(body), state: 'COMPLETED', response, lockedUntil: 0 });
  return response;
}

const body = { amount: 'EUR 40.00', to: 'acct_9' };
const log = (label, r) => console.log(`t=${String(now / 1000).padStart(3)}s ${label.padEnd(34)} -> ${r}`);
log('first attempt, key k1', createPayment('shop-1', 'k1', body));
log('retry after timeout, key k1', createPayment('shop-1', 'k1', body));
log('same key, different amount', createPayment('shop-1', 'k1', { ...body, amount: 'EUR 400.00' }));
log('other client, same key k1', createPayment('shop-2', 'k1', body));
log('attempt with key k2 crashes', createPayment('shop-1', 'k2', body, true));
now = 5000;
log('retry k2 while claim is held', createPayment('shop-1', 'k2', body));
now = 40000;
log('retry k2 after claim expired', createPayment('shop-1', 'k2', body));
log('retry k2 again', createPayment('shop-1', 'k2', body));
console.log(`card charged ${charges} times for 3 distinct intents`);
```

```output
t=  0s first attempt, key k1              -> 201 payment pay_1 for EUR 40.00
t=  0s retry after timeout, key k1        -> 201 payment pay_1 for EUR 40.00 (replayed, not charged again)
t=  0s same key, different amount         -> 422 key reused with a different request body
t=  0s other client, same key k1          -> 201 payment pay_2 for EUR 40.00
t=  0s attempt with key k2 crashes        -> (server crashed before doing the work; no response sent)
t=  5s retry k2 while claim is held       -> 409 a request with this key is still in progress
t= 40s retry k2 after claim expired       -> 201 payment pay_3 for EUR 40.00
t= 40s retry k2 again                     -> 201 payment pay_3 for EUR 40.00 (replayed, not charged again)
card charged 3 times for 3 distinct intents
```

Walk through the cases:

- **The retry after a timeout replayed the stored response.** The client sees exactly what it would have seen, including the payment ID, so it can carry on. The card was charged once.
- **Same key, different amount was rejected.** Without the fingerprint check, a client bug that reused keys would silently return the old payment for a new purchase.
- **The other client's identical key created its own payment**, because keys are scoped per client.
- **The crash left an `IN_PROGRESS` claim.** A retry 5 seconds later got `409` (the first attempt might still be running on a slow server); a retry after the lock expired took over and completed the work. The takeover is only safe because the side effect and the record are committed together: if the crash had happened *after* charging but *before* recording completion, the takeover would charge again.

That last point is the heart of a correct implementation: **the idempotency record and the side effect must be atomic.** When both live in one database, do them in one transaction: insert the key row (a unique constraint makes the claim atomic), perform the business writes, store the response, commit. When the side effect is an external call (a card network, an email provider), pass an idempotency key *downstream* too, so the external system deduplicates its side, or use an outbox ([[d4-outbox-cdc]]) so the external call is made exactly once from a durable record.

### Sizing the store

Assume 2,000 `POST` requests per second carry idempotency keys, records are kept for 24 hours, and each record holds a 1 KB response:

- Records: 2,000 × 86,400 ≈ **173 million** live records.
- Storage: 173 million × (1 KB response + ~200 bytes of key, fingerprint, timestamps) ≈ **210 GB**. Too much for a single Redis instance's memory, comfortable for a database table partitioned by day (dropping old partitions is cheaper than deleting rows).
- Reducing it: store a pointer (the created payment ID) instead of the whole body, and rebuild the response on replay. That cuts each record to ~200 bytes, about **35 GB**.

A common layout is the database as the source of truth (it shares a transaction with the business data) and an optional cache in front for fast replay lookups.

```quiz
Q: A mobile app generates a new idempotency key for every HTTP attempt, including automatic retries. What happens when a "create order" request times out and the app retries?
- [ ] The server replays the original order, as intended
- [x] The server sees a new key, treats the retry as a new intent, and can create a duplicate order
- [ ] The server rejects the retry with 409 Conflict
- [ ] The server rejects the retry with 422 because the body is the same
> The key identifies an intent, not an attempt. A fresh key on each retry makes every retry look like a new purchase, so the idempotency layer never matches anything and duplicates are created exactly as if there were no keys at all. Generate the key once, when the user acts, and reuse it for every retry of that action. A 409 only happens for the same key while the first is in progress; a 422 only for the same key with a different body.
```

## Validation, quotas and WAF {#d6-request-validation-waf}

The last group of edge controls answers three questions about a request before it reaches business logic: is it **well-formed**, is it within the caller's **allowance**, and does it look like an **attack**? Each has its own component and its own way of failing.

### Request validation at the edge

**Request validation** checks a request's shape against the API contract: method, path parameters, query parameters, headers, content type and body. Enforcing basic limits at the gateway protects every service from the same classes of abuse:

| Check | Typical limit | Rejected with |
|---|---|---|
| Body size | A few KB to a few MB per route; uploads go to object storage instead ([[d5-presigned-upload]]) | `413 Content Too Large` |
| URL length | A few KB | `414 URI Too Long` |
| Header size and count | 8–16 KB total is common | `431 Request Header Fields Too Large` |
| Content type | Only the declared types (`application/json`) | `415 Unsupported Media Type` |
| JSON structure | Maximum nesting depth, array length, string length; reject unknown fields if the contract says so | `400 Bad Request` |
| Semantic rules | Field formats, enums, ranges from the schema | `400` or `422 Unprocessable Content` |

Gateways can validate bodies against an OpenAPI schema ([[d6-schema-contracts]]), which gives clients fast, consistent errors and keeps garbage away from services. The service must still validate everything that matters to its own logic: the gateway's schema can drift from the service's expectations, and some rules (does this product exist, is this date in the future for this user's time zone) need business data. **Edge validation is a filter, not a replacement for validation in the service.** Validation is also not a substitute for safe coding: parameterised queries, not input filters, are what prevent SQL injection.

Limits on *work* matter as much as limits on size. A GraphQL query of 2 KB can ask for millions of nested objects; a search with a regular expression can run for seconds; a `pageSize=1000000` can load a whole table. Cap page sizes ([[d6-pagination]]), limit query depth and complexity, and put timeouts on expensive operations. OWASP's API Security Top 10 calls this class **Unrestricted Resource Consumption**.

### Quotas versus rate limits

A **quota** is an allowance over a long period, usually tied to a plan or a bill: 1 million calls per month, 10,000 SMS messages per day, 50 GB of exports per month. A rate limit protects the system over seconds; a quota meters usage over days. They are enforced differently:

| | Rate limit | Quota |
|---|---|---|
| Period | Seconds to minutes | Days to months |
| Purpose | Protection and fairness right now | Commercial allowance, cost control |
| Accuracy needed | Approximate is fine | Often exact, because it is billed |
| Enforcement | Inline, every request, fast store | Inline check against a cached balance, plus an asynchronous metering pipeline that counts precisely |
| When exceeded | `429`, retry shortly | `429` or `403` with a message about the plan; retrying later in the minute will not help |

A practical design meters every request into an event stream ([[d5-event-streaming]]), aggregates usage per customer per day in the background, and publishes "customer X has used 97% of their monthly quota" back to the gateway's cache. The gateway enforces from the cache, so a few extra calls may slip through at the boundary, which is usually acceptable; customers are warned at 80% and 100%. Some products prefer **soft quotas** (bill the overage) to hard ones.

**Concurrency limits** are a third kind of allowance: at most 5 in-flight exports per customer, regardless of rate. They protect expensive, long-running operations better than a rate limit does, because one request per minute that each runs for ten minutes still piles up.

### The web application firewall

A **web application firewall (WAF)** inspects HTTP requests for patterns that indicate attacks and blocks or flags them before they reach the application. It typically sits at the CDN or in front of the load balancer. Its main tools:

- **Managed rule sets** that match known attack signatures: SQL injection fragments, script tags in parameters, path traversal (`../`), shell metacharacters, known exploit payloads for popular frameworks. The open-source OWASP Core Rule Set is a widely used example; cloud WAFs ship their own managed rules.
- **IP reputation and geography**: block or challenge addresses known for abuse, or regions where the product does not operate.
- **Rate-based rules**: a coarse per-IP limit at the edge to blunt floods and credential stuffing before they reach the gateway.
- **Bot management**: distinguishing browsers from scripts using behaviour and client fingerprints, and serving challenges to suspicious clients.

A WAF's weakness is **false positives**. A rule that blocks the text `<script>` also blocks a developer forum post about JavaScript; a rule that blocks `' OR '1'='1` blocks a customer named O'Reilly in some poorly written rules. Mature teams deploy new rules in **count (detection) mode** first, look at what would have been blocked, add exclusions for specific routes or fields, and only then switch to blocking. Many rule sets use **anomaly scoring**, where each matching rule adds points and the request is blocked only above a threshold, which reduces single-rule false positives.

A WAF is **defence in depth, not a fix**. It buys time against a newly announced vulnerability and filters background noise, but determined attackers encode payloads to evade signatures. The application must still use parameterised queries, output encoding and proper authorization.

**Distributed denial of service (DDoS)** protection belongs here too, in layers. **Volumetric attacks** at the network and transport layers (floods of packets or TCP connection attempts) are measured in hundreds of gigabits per second and can only be absorbed by networks built for it: anycast CDNs and cloud DDoS services. **Application-layer floods** look like legitimate HTTP requests at high rates; they are handled by WAF rate-based rules, bot challenges, caching, and finally the gateway's own limits.

```quiz
Q: A new WAF managed rule set is switched straight to blocking mode on a Friday. On Monday, support reports that customers cannot save support tickets containing code snippets, and a B2B partner's integration fails on certain product names. What should the team have done?
- [ ] Not used a WAF; WAFs only cause outages
- [ ] Turned off request validation at the gateway instead
- [x] Deployed the rules in count mode first, reviewed what they would block, added route- or field-specific exclusions, then enabled blocking
- [ ] Raised the API rate limits so fewer requests are blocked
> Signature rules cannot tell a code snippet in a support ticket from an injection attempt, so new rules always produce some false positives. Count mode shows exactly which legitimate requests would be blocked, so the team can add narrow exclusions (for example, skip the script rule for the ticket body field) before turning blocking on. Removing the WAF throws away its protection, and rate limits are unrelated to which requests the rules match.
```

## Failure walkthroughs: when the edge itself breaks

The edge is on the path of every request, so its failures are rarely small. Three scenarios cover most of what interviewers ask.

**The rate-limit store becomes unreachable.** A 60,000 requests per second API uses a Redis cluster for limits; at 14:02 a network change isolates it.

1. **14:02:00** — Limiter calls start timing out. Because each call has a 5 ms timeout, request latency rises by at most 5 ms rather than by the 1-second default of the Redis client. (Without the short timeout, every request would wait for the client's default and the gateway's worker pool would fill up within seconds, taking down every API.)
2. **14:02:01** — Each gateway's circuit breaker for the limiter opens after a run of failures ([[d7-circuit-breakers]]), so gateways stop calling Redis at all and switch to their local fallback buckets: each instance allows 1/18 of every key's limit, a little more to allow for uneven balancing.
3. **During the outage** — Normal customers notice nothing. The login endpoint, configured to fail closed to a strict local limit, still blocks credential-stuffing at roughly its usual rate. A customer whose traffic is concentrated on a few gateway instances may get a few extra 429s. Alerts fire on "limiter fallback active".
4. **14:20** — Redis returns; breakers half-open, probe, and close. Counters restart from roughly empty, so a few keys get a little extra allowance for one window. Nobody is harmed.

**The identity provider and its key endpoint are down.** Gateways verify JWTs locally with cached keys. Existing access tokens keep working until they expire; users who need a new token (fresh logins, refreshes) fail. With 10-minute access tokens, users start dropping out gradually over 10 minutes. Two design details decide how bad this is: whether the gateway's key cache survives restarts and keeps serving the last known keys when a refresh fails (it should; never empty the cache because a refresh failed), and whether a key rotation was in progress (publish new keys well before signing with them, so caches already have them). Systems that use opaque tokens with introspection on every request fail completely and immediately in the same scenario, which is the availability cost of their easy revocation.

**A bad gateway configuration is pushed.** An engineer adds a route for a new service with a path pattern that accidentally matches `/v1/*`. Within the configuration propagation time, every API call goes to a service that knows nothing about them. This is the most common way a gateway causes a total outage, because a configuration change bypasses all the per-service safety of independent deploys. The defences are the same as for code: configuration in version control with review, automated tests that replay a set of known requests against the new configuration and check where they route, **staged rollout** (one instance, then one zone, then everything) with automatic rollback when error rates rise, and a fast "last known good" revert.

## In real systems

**Gateway products.** Open-source proxies such as Envoy, NGINX and HAProxy provide the routing and proxy core, and gateways such as Kong, Tyk and Apache APISIX add plugin systems for authentication, limits and transformations. Cloud providers offer managed gateways (AWS API Gateway, Azure API Management, Google Cloud's API Gateway and Apigee). Managed gateways come with account-level throttles and quotas of their own (for example, AWS API Gateway applies a default per-region request-rate limit on the order of ten thousand requests per second, adjustable on request); check current documentation, because these numbers change.

**Kubernetes.** The Gateway API is the successor to the older Ingress resource for describing how external traffic reaches services, implemented by controllers built on Envoy, NGINX and others.

**Identity.** Gateways usually delegate token issuance to an identity provider (Auth0, Okta, Keycloak, Microsoft Entra ID, Amazon Cognito and others) and verify tokens locally using its published keys. Spring Security's resource-server support does the same inside a Java service ([[c9-spring-security]]).

**Payment and fintech APIs** made idempotency keys a mainstream pattern: their public APIs accept an `Idempotency-Key` header on `POST` requests and return the stored result for retries within a retention window measured in hours to days.

**Edge platforms** (Cloudflare, Akamai, Fastly, cloud CDNs) combine DDoS absorption, WAF, bot management and rate-based rules in front of origin infrastructure, and increasingly run custom code at the edge for simple checks.

## Trade-offs and alternatives

**Where the edge controls live:**

| Choice | Latency | Consistency of policy | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Central API gateway | +1–3 ms per request | One place, enforced the same everywhere | Gateway fleet and stores | Moderate; config is critical | Bad config or overload affects every API | Several services behind one public API |
| Middleware in each service | No extra hop | Drifts between teams and languages | Duplicated effort | Spread across teams | Failures stay inside one service | A monolith or one or two services |
| Gateway plus per-client BFFs | Extra hop, but fewer client round trips | Shared policy plus client-specific shaping | More components | Higher | A BFF failure hits one client type | Web, mobile and partner clients with different needs |
| Edge platform (CDN/WAF) rules | Lowest; runs near the user | Coarse; per-user state is limited | Usage-based | Low to moderate | Provider outage affects everything behind it | Floods, bots, caching, coarse IP rules |

**Token style:**

| Choice | Latency | Revocation | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Short-lived JWT, local verification | Microseconds | Delayed until expiry (or deny-list) | Lowest | Key rotation must be handled | Survives identity provider outage until tokens expire | High-volume APIs; most systems |
| Opaque token with introspection | A network call (cacheable) | Immediate | Introspection service load | Lower crypto, higher infra | Introspection outage blocks everything | High-risk actions; small scale; strict revocation |
| API key (hashed lookup) | One cached lookup | Immediate on delete | Low | Lowest | Key store outage blocks everything unless cached | Server-to-server partner integrations |
| mTLS | TLS handshake cost per connection | Certificate revocation is slow; use short-lived certificates | Certificate infrastructure | High | Expired certificates cause outages | Internal services; high-trust partners |

**Rate-limit state:**

| Choice | Latency | Accuracy | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Local per instance | None | Poor with many instances | None | Lowest | Independent per instance | Coarse protection limits |
| Central store, atomic script | ~0.5–1 ms per check | Exact for the algorithm | Store sized for ops per second | Moderate | Needs a fail-open/closed policy | Billing tiers, per-tenant fairness |
| Hybrid local plus periodic sync | Near zero | Slightly over-allows | Low | Higher | Degrades to local limits | Very high volume, hot tenants |

## Common mistakes

**Authenticating at the gateway and stopping there.** Object-level authorization (does this invoice belong to this tenant?) needs business data and must happen in the service on every access. Missing it is the most common serious API flaw.

**Trusting the token's `alg` header or skipping the audience check.** Pin the algorithm per issuer, and check issuer, audience, expiry and scopes every time, with a library rather than hand-written parsing.

**Forwarding unauthenticated identity headers.** Services that trust `X-User-Id` from any caller can be impersonated by anything that reaches them without the gateway. Forward a verifiable token or use mTLS internally.

**Rate limiting by IP for authenticated traffic.** It punishes everyone behind a corporate NAT and is trivially dodged by attackers with many addresses. Limit by API key, user and tenant; keep IP limits for anonymous endpoints.

**Returning 429 without `Retry-After`.** Clients retry at once, multiplying load exactly when the system is shedding it.

**Non-atomic limiter updates.** Read-then-write across gateways over-allows under concurrency. Use atomic increments or a script.

**A slow limiter or key fetch with no timeout.** A dependency that is slow rather than down can stall every request at the edge. Give every edge dependency a short timeout and a fallback.

**Idempotency keys per attempt, or records written after the side effect.** Keys identify intents. The record and the side effect must commit together, or the crash window produces duplicates.

**WAF rules straight to block mode.** Run new rules in count mode, add exclusions, then block.

**Treating gateway configuration as low-risk.** One bad route can break every API. Review, test and roll it out in stages like code.

## Interview perspective

The edge comes up in almost every API-centred design. A good rule from experienced interviewers: introduce the gateway briefly, say what it does in this design, and move on, unless the question is about rate limiting, authentication or payments, in which case those parts *are* the deep dive.

> [!INTERVIEW] What a strong answer sounds like
> "External clients go through a CDN with a WAF, then an L4 load balancer, then a stateless gateway tier. The gateway terminates TLS, verifies the JWT locally against cached keys, checking the algorithm, signature, expiry, issuer, audience and scopes, and applies per-key and per-tenant token buckets in Redis with a 5 ms timeout, falling back to local buckets if Redis is unavailable, except for login, which fails closed. Services still check object ownership on every read. Payment creation requires an `Idempotency-Key`; we insert the key row in the same transaction as the payment and replay the stored response on retries, returning 409 while the first attempt is in flight."

Questions you should be ready for, and what a strong answer covers:

- **"What's the difference between an API gateway and a load balancer?"** Which service and whether at all, versus which instance; layer 7 policies versus balancing; how they are layered together.
- **"How would you authenticate this API?"** Name the caller types and a credential for each; JWT verification steps; where revocation comes from; 401 versus 403; object-level checks in services.
- **"Design a rate limiter for this API."** Keys, algorithm and why, where the state lives, atomicity, an operations-per-second estimate, response headers, and fail-open versus fail-closed per endpoint. Link to the full design in [[d10-rate-limit-algorithms]] and [[d10-rate-limit-fail-open]].
- **"How do you prevent double charges when a client retries?"** Idempotency keys per intent, scoped per client, fingerprint check, in-progress state, atomic with the side effect, downstream keys, retention.
- **"What happens if Redis, the identity provider or the gateway fails?"** Timeouts and fallbacks, cached keys, staged config rollout.

Follow-ups interviewers push on: "A partner says they're getting 429s but sending under the limit; how do you debug it?" (key choice, uneven local limits, clock or window boundaries, shared keys), "How do you revoke a stolen token immediately?" (deny-list by token ID until expiry, or short expiry plus refresh revocation), "What do you store for an idempotent response and for how long?", "Where would you validate the request body?".

Mistakes that cost candidates: putting all authorization in the gateway, rate limiting only by IP, proposing a central limiter with no thought for its latency or failure, idempotency that checks for a key and then does the work in a separate, non-atomic step, and spending ten minutes on gateway features the problem does not need.

## Practice

### Easy: place each control

For a food-delivery API with web, mobile and restaurant-partner clients, say where each control belongs (CDN/WAF, gateway, or service) and why: (a) blocking a flood of 2 million requests per second from a botnet; (b) rejecting a token issued for the analytics API; (c) checking that a courier may update only their own deliveries; (d) a limit of 20 order-status polls per minute per user; (e) rejecting 50 MB request bodies; (f) refusing a restaurant's menu upload that lists a price of −5.

> [!HINT] Hint
> Ask what information each check needs: only the request's bytes and address, the token, or business data from a database.

> [!HINT] Solution
> (a) CDN/DDoS edge and WAF: only infrastructure built for volume can absorb it, and it needs only addresses and request patterns. (b) Gateway: the audience claim is in the token; verification is cheap and central. (c) Service: whether a delivery is assigned to this courier is business data; this is object-level authorization. (d) Gateway rate limiter keyed by user ID: needs identity from the token and a shared counter. (e) Gateway (or even the load balancer or CDN): size limits need only the `Content-Length` and stream, and should stop the body before it is buffered. (f) Service, possibly with a gateway schema check as a first filter: "price must be positive" can be in the OpenAPI schema, but the service must validate it too because it owns the rule.

### Medium: size a distributed limiter

An API has 40,000 requests per second at peak from 25,000 active API keys. Every request is checked against two token buckets: per key and per tenant. Gateways run in two zones, and the limiter store must be reachable within 1 ms. One tenant accounts for 15% of all traffic. Estimate the store's operations per second, memory, the load on the hottest key, and propose a design. Then state the fail-open/closed policy for `POST /login`, `GET /orders` and `POST /exports`.

> [!HINT] Hint
> Count operations, not bytes. Then look at the one tenant whose traffic all hashes to one key.

> [!HINT] Solution
> **Operations**: 40,000 × 2 = **80,000 atomic script calls per second**. One shard can handle roughly 100,000 simple operations per second, but scripts are heavier and you want headroom, so use about 4 shards, replicated, with one cluster per zone or a cross-zone cluster within the 1 ms budget.
>
> **Memory**: (25,000 keys + a few thousand tenants) × ~100 bytes ≈ 3 MB. Irrelevant.
>
> **Hot key**: the big tenant sends 15% × 40,000 = 6,000 requests per second, all updating one tenant bucket on one shard. That is fine for one shard, but it concentrates load and latency. Options: split the tenant's budget over 8 sub-keys (each gateway picks one by hash and is allowed 1/8 of the budget), or use a hybrid local bucket that leases tokens in batches of, say, 100 from the central bucket: 6,000 ÷ 100 = 60 lease calls per second instead of 6,000.
>
> **Policy**: `POST /login` fails closed to a strict local per-IP and per-account limit, because unlimited guessing is the risk. `GET /orders` fails open to a local per-instance bucket, because blocking all customers is worse than a few minutes of approximate limits. `POST /exports` fails closed (or to a very small local limit), because exports are expensive and the limit is what protects the database.

### Hard: a payments API edge

Design the edge for a payments API used by 3,000 merchants' servers. Peak: 5,000 `POST /payments` per second and 20,000 reads per second. Requirements: no double charges under client retries, gateway restarts or network timeouts; merchants are on plans with per-second limits and monthly volume quotas; a stolen merchant credential must be disabled within 1 minute; the card network call takes 300–800 ms and is not idempotent unless you pass it a unique reference. Describe authentication, rate limits and quotas, the idempotency design (storage size for 48-hour retention), and what happens when (a) the gateway times out the client during a card network call, (b) the idempotency database fails over, (c) the identity provider is down.

> [!HINT] Hint
> Choose the credential with revocation in mind. For idempotency, decide where the key record lives relative to the payment record, and what reference you send to the card network.

> [!HINT] Solution
> **Authentication**: merchant servers use OAuth 2.0 client credentials to get access tokens with a 60-second lifetime, or mTLS plus a hashed API key. Short tokens meet the 1-minute revocation requirement without per-request introspection: disabling the client stops new tokens, and existing ones expire within a minute. A small deny-list of token IDs covers urgent cases.
>
> **Limits and quotas**: per-merchant token buckets at the gateway (capacity about 2 seconds of their plan rate), central Redis with local fallback; monthly volume quotas enforced from a cached usage balance updated by a metering stream, warning at 80%.
>
> **Idempotency**: `Idempotency-Key` required on `POST /payments`, scoped per merchant. The payments service, not the gateway, owns it, because the record must commit with the payment row: in one transaction, insert `(merchant, key)` with a unique constraint, the request fingerprint and state `IN_PROGRESS`, plus a payment row in state `PENDING` with a unique `network_reference` derived from it. Call the card network with that reference (so the network deduplicates too). On the result, update the payment and store the response in the key record, `COMPLETED`.
>
> **Storage**: 5,000 × 172,800 s = 864 million records in 48 hours. At ~250 bytes each (pointer to the payment instead of the full body), about **216 GB**: a partitioned table, dropped by day.
>
> **(a) Gateway timeout during the card call**: the client sees a timeout and retries with the same key. The record is `IN_PROGRESS`, so the retry gets `409` with `Retry-After`, or waits briefly. Meanwhile the original call completes and records the result; the next retry gets the stored `201`. If the service crashed mid-call, a recovery job queries the card network by `network_reference` to learn the true outcome before allowing a takeover, instead of charging again.
>
> **(b) Database failover**: with synchronous replication of the key table and payments, no committed key is lost. With asynchronous replication, a key committed a moment earlier could be lost, and a retry would create a second `PENDING` payment, but the network reference is derived from the merchant and key, so the network rejects the duplicate. Defence in depth across two layers.
>
> **(c) Identity provider down**: existing 60-second tokens expire quickly, so merchants fail within about a minute. That is the price of short tokens for revocation. Mitigate with a highly available identity provider, or by letting the gateway accept a longer-lived, mTLS-bound credential during provider outages, as an explicit, reviewed decision.

## Quick revision {#quick-revision}

- API gateway: layer-7 reverse proxy that routes by request content and applies API policy (TLS, authentication, rate limits, quotas, validation, transformation, observability). Load balancer: spreads traffic across identical instances. Usually layered: L4 LB → gateways → per-service balancing.
- Order checks cheapest rejection first: CDN/DDoS → WAF → size/format → authenticate → rate limit by identity → validate and coarse authorization → service.
- North-south traffic through the gateway; east-west between services via mesh or clients. BFF per client type; keeps tokens out of browsers.
- Credentials: sessions via BFF, OIDC with PKCE for apps, API keys (store hashed) or client credentials for partners, mTLS internally.
- JWT verification: pin algorithm, verify signature (constant-time), exp/nbf with small leeway, issuer, audience, scopes. Signed, not encrypted. Short access tokens plus rotated refresh tokens; deny-list by token ID for urgent revocation; keep last-known keys if JWKS refresh fails.
- 401 = not authenticated (with `WWW-Authenticate`); 403 = authenticated but not allowed; 404 to hide others' objects. Object-level authorization (BOLA) lives in the service.
- Rate limit keys: API key, user, tenant, weighted by endpoint cost; IP only for anonymous traffic.
- Algorithms: fixed window (2× at boundaries), sliding log (exact, memory-heavy), sliding counter (two integers, approximate), token bucket (worst window = capacity + rate × window), leaky bucket (smooth output).
- Distributed limits: atomic script in Redis (~1 op per limit per request), local fallback, hybrid leasing for hot tenants. 429 + `Retry-After`. Decide fail open/closed per endpoint; short timeouts.
- Idempotent methods: GET, HEAD, OPTIONS, PUT, DELETE. POST/PATCH need keys or client-chosen IDs.
- Idempotency-Key: once per intent; scoped per client; fingerprint; IN_PROGRESS → COMPLETED; replay stored status and body; 422 for different body, 409 while in progress; retention hours to days; record and side effect atomic; pass a key downstream.
- Validation: size limits (413/414/431), content type (415), structure (400/422), work limits (page size, query depth). Gateway filters; service still validates.
- Quota = long-period allowance, metered asynchronously, enforced from a cached balance; rate limit = short-period protection; concurrency limit for long operations.
- WAF: managed signatures, IP reputation, rate rules, bots; count mode before block; exclusions; defence in depth, not a fix. DDoS: volumetric at the network edge, application floods with WAF and limits.

## Key takeaways {#key-takeaways}

- The gateway decides which service and whether at all; the load balancer decides which instance. They are layered, not alternatives.
- Run cheap checks first, so that bad traffic is rejected before it costs anything expensive.
- The gateway proves identity and enforces route-level permissions; only the service can check that a caller may touch a specific object.
- Rate limiting is three choices: the key, the algorithm and where the count lives, plus a deliberate fail-open or fail-closed decision per endpoint.
- Idempotency keys identify intents, and they only work when the key record and the side effect commit atomically.
- Validation, quotas and WAFs filter traffic at the edge, but services must still validate and code defensively; the edge is a layer, not the whole defence.
- Everything at the edge is on every request's path, so timeouts, fallbacks and careful configuration rollout matter as much as the features themselves.
