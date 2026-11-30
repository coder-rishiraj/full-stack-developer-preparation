---
summary: OpenID Connect adds a standard identity layer on top of OAuth 2.0, so an application can learn who signed in, not only what it may access. You will learn how ID tokens differ from access tokens, how to validate every ID token claim that matters, how the nonce stops replay, and when to call the UserInfo endpoint.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why OAuth 2.0 alone is not a login protocol and what OpenID Connect adds
  - Compare ID tokens and access tokens by audience, purpose and how each must be used
  - Validate an ID token's signature, iss, aud, azp, exp, iat and nonce, and explain each check
  - Explain how the nonce prevents ID token replay and how it differs from state and PKCE
  - Decide when to call the UserInfo endpoint and how to key federated users safely
---

## Introduction

When you click "Sign in with Google" on a website, the site needs one specific answer: *which person just signed in?* It wants a stable identifier to look up or create an account, and perhaps an email address and name to show. It does not necessarily want to call any Google API at all.

Plain [[c9-oauth2|OAuth 2.0]] was not designed to answer that. It gives the client an access token meant for some API, and says nothing standard about who the user is. Before 2014, every provider bolted on its own "who am I" endpoint, and many sites made a dangerous shortcut: "if I received a valid access token, the user must be whoever that token belongs to". That shortcut led to real account-takeover bugs, explained below.

**OpenID Connect** (OIDC, OpenID Connect Core 1.0, finalised in 2014 by the OpenID Foundation) is a thin identity layer on top of OAuth 2.0. It reuses the OAuth flows — usually the authorization code flow with PKCE — and adds three things: a request flag (the `openid` scope), a new artifact (the **ID token**, a signed JWT describing the authentication event), and a standard endpoint for profile data (the **UserInfo endpoint**). It also standardises discovery (`/.well-known/openid-configuration`) and a set of claim names such as `sub`, `email` and `name`.

OIDC is what powers "Sign in with Google/Microsoft/Apple", enterprise single sign-on through Okta, Entra ID or Keycloak, and Spring Security's `oauth2Login()`. In OIDC vocabulary the authorization server is called the **OpenID Provider (OP)** and the client is the **Relying Party (RP)**.

## Before you start

- [[c9-oauth2]] — roles, scopes, access tokens and the authorization code flow with PKCE. OIDC reuses all of it.
- [[c9-jwt]] — JWT structure and signature verification; an ID token is always a JWT.
- [[c9-jwt-claims]] — the registered claims `iss`, `aud`, `exp`, `sub`, `iat`.
- [[c9-authentication]] — the difference between authentication and authorization.

## The intuition

Think of an airport. Your **passport** is issued by a trusted authority, states who you are, and is checked by the people who need to know your identity. Your **boarding pass** says what you are allowed to do — board flight 214, seat 18C — and is checked at the gate. The gate agent does not care about your birthplace; the passport officer does not care about your seat.

The ID token is the passport, addressed to the application that asked who you are. The access token is the boarding pass, addressed to an API. The analogy breaks in one useful place: a real passport is accepted by many countries, while an ID token is addressed to **one** client (its `aud`) and should be rejected by anyone else. That narrower audience is a security feature, not an inconvenience.

## OAuth 2.0 authorization vs OIDC identity {#c9-oauth-vs-oidc}

OAuth 2.0 answers "**may this client do this?**" OpenID Connect answers "**who is the user, and how and when did they authenticate?**" Both questions matter in most applications, and OIDC lets you get both answers from one flow.

To see why OAuth alone is not authentication, consider what a client actually knows after an OAuth flow. It holds an access token. That token was written for a resource server; the client is not its audience and is supposed to treat it as opaque. Nothing tells the client which user it belongs to in a standard, verifiable form — and, crucially, nothing proves the token was issued *to this client*.

That last point caused the classic **access token substitution** attack. Suppose a site implements "Log in with Provider" by taking an access token from the browser and calling the provider's `/me` endpoint to get the user id. An attacker runs a harmless-looking quiz app that also uses that provider. Victims log into the quiz app, so the attacker collects their access tokens. The attacker then sends one of those tokens to the target site's login endpoint. The site calls `/me`, gets the victim's id, and logs the attacker in as the victim. The token was genuine — it was just issued to a different client. An access token answers "may the bearer call `/me`?", not "did this user just log into *me*?".

OIDC closes this gap with the ID token, whose `aud` claim must equal the client's own `client_id`, and whose `nonce` ties it to the exact login request the client started. A token minted for the quiz app fails the audience check at the target site.

In practice, an OIDC login is an OAuth authorization code request with `openid` in the scope:

```http
GET /authorize?response_type=code&client_id=shop-web
  &redirect_uri=https%3A%2F%2Fshop.example%2Flogin%2Foauth2%2Fcode%2Fidp
  &scope=openid%20profile%20email
  &state=af0ifjsldkj&nonce=n-0S6_WzA2Mj
  &code_challenge=76LtJnh12ztBOG2JBd_jEY2lsE_pVzdlY8fJ2xH0AsY&code_challenge_method=S256
```

The token response then contains an `id_token` next to the `access_token`. The other OIDC scopes — `profile`, `email`, `address`, `phone` — request groups of standard claims. Without `openid`, the request is a plain OAuth request and no ID token is issued.

| | OAuth 2.0 | OpenID Connect |
|---|---|---|
| Question answered | What may the client access? | Who signed in, when, how? |
| Main artifact | Access token (for an API) | ID token (for the client) plus access token |
| Token format | Unspecified | ID token is always a signed JWT |
| User identifier | Not standardised | `sub`, unique within the issuer |
| Standard user data | None | UserInfo endpoint, standard claims |
| Discovery | RFC 8414 metadata (optional) | `/.well-known/openid-configuration` |

OIDC does not replace OAuth; an application calling APIs still uses access tokens and scopes. And a pure machine-to-machine integration (client credentials) has no user, so OIDC adds nothing there.

```mermaid title="OIDC login on top of the code flow"
sequenceDiagram
  participant B as Browser
  participant RP as Relying party
  participant OP as OpenID provider
  RP->>B: redirect /authorize scope=openid, state, nonce, PKCE
  B->>OP: authenticate, consent
  OP->>B: redirect with code and state
  B->>RP: /callback?code&state
  RP->>OP: POST /token code + code_verifier
  OP->>RP: id_token, access_token
  RP->>RP: validate id_token, check nonce
  RP->>OP: GET /userinfo (optional, Bearer access_token)
  RP->>B: create session cookie
```

## ID tokens vs access tokens {#c9-id-token}

An **ID token** is a signed JSON Web Token in which the OpenID Provider asserts that a particular user authenticated, at a particular time, for a particular client. Its decoded payload looks like this:

```json
{
  "iss": "https://login.example.com",
  "sub": "248289761001",
  "aud": "shop-web",
  "exp": 1767000270,
  "iat": 1767000000,
  "auth_time": 1766999990,
  "nonce": "n-0S6_WzA2Mj",
  "amr": ["pwd", "otp"],
  "email": "jane@example.com",
  "email_verified": true,
  "name": "Jane Doe"
}
```

The **access token** from the same response is a different object with a different job. The cleanest way to keep them apart is to ask *who is the token for?*

| | ID token | Access token |
|---|---|---|
| Audience | The client (`aud` = `client_id`) | A resource server (an API) |
| Purpose | Tell the client who authenticated | Let the bearer call an API |
| Format | Always a JWT, defined by OIDC | Any (JWT or opaque) |
| Who reads it | The client validates and reads claims | The API; the client treats it as opaque |
| Sent to APIs? | No | Yes, as `Authorization: Bearer` |
| Typical lifetime | Minutes; used once at login | Minutes; used on every API call |

From that table follow the two rules beginners break most often.

**Do not send ID tokens to APIs as credentials.** An ID token's audience is the client, not your API, and it carries no scopes, so an API that accepts ID tokens cannot tell what was delegated and will accept tokens minted for any other client that it fails to audience-check. APIs accept access tokens. (Some internal systems do pass ID tokens between their own components; it is a design smell, because it reuses an authentication statement as an authorization credential.)

**Do not parse the access token to learn who the user is.** It may be opaque, its format may change, and the client is not its audience. Read identity from the validated ID token or from UserInfo.

### Using the ID token to create a session

An ID token is evidence of one authentication event. The usual pattern is: validate it once at the callback, map `(iss, sub)` to a local user, then create your own session — a server-side session with an `HttpOnly` cookie ([[c9-cookie-flags]]). The application's session lifetime is then your decision; the ID token's `exp` limits how long the token itself is acceptable as login evidence, not how long the user stays logged in. Keeping the raw ID token in `localStorage` and treating it as a session credential is a common misuse: it is short-lived by design, and anything readable by JavaScript is exposed to XSS ([[c9-localstorage-xss]]).

### Identifying users: `iss` + `sub`

`sub` (subject) is a locally unique, never-reassigned identifier for the user **within one issuer**, at most 255 ASCII characters. Two different providers can both issue `sub = "12345"` for different people, so the key for a federated account is the **pair `(iss, sub)`**. Some providers issue **pairwise** subject identifiers, where the same person gets a different `sub` at each client to prevent cross-site tracking; that is another reason never to use `sub` from one client to correlate users in another.

Email is not an identifier. Users change email addresses, providers may let an unverified address be set, and the same address can exist at several providers. Linking a login to an existing account by email alone has led to account takeovers: an attacker registers at a lax provider with the victim's address, and the relying party merges them into the victim's account. Only trust `email` when `email_verified` is `true` and you trust that issuer's verification, and prefer an explicit linking step where the user proves control of both accounts.

## ID token claim validation {#c9-id-token-claims}

An ID token is only useful if the client checks it properly. OIDC Core section 3.1.3.7 lists the checks. When the token arrives directly from the token endpoint over TLS (code flow), some steps are relaxed in the specification, but libraries perform the full set and you should expect them to. In order:

1. **Signature.** Verify the JWS signature with the provider's public key, selected by the header's `kid` from the `jwks_uri` in discovery ([[c9-jwt-jwks]]). Accept only the algorithms you expect (for example `RS256` or `ES256`); reject `none` and unexpected algorithms ([[c9-jwt-signature-alg]]). OIDC's default is `RS256`.
2. **`iss`** must exactly equal the issuer you configured (and that discovery reported), including scheme and trailing-slash differences. This stops tokens from other providers — or other tenants of a multi-tenant provider — being accepted.
3. **`aud`** must contain your `client_id`. It may be a string or an array. If it contains audiences you do not trust, reject it.
4. **`azp`** (authorized party): when `aud` has several values, `azp` should be present and must equal your `client_id`. It names the party the token was issued to.
5. **`exp`**: the current time must be before `exp`. Allow a small **clock skew** (30–120 seconds is typical) because servers' clocks drift.
6. **`iat`**: reject tokens issued unreasonably far in the past or in the future; this bounds how long a stolen token or nonce stays usable.
7. **`nonce`**: if you sent one, the claim must be present and equal it. See the next section.
8. **`auth_time`, `acr`, `amr`**: if you requested a maximum authentication age (`max_age`) or an authentication strength (`acr_values`), check that the token meets it. For example, a payments page might require `auth_time` within the last five minutes and `amr` containing a second factor.

Here is a compact validator for steps 2–7. It assumes the signature has already been verified, as a library would do first, and works on the decoded claims:

```java title="IdTokenCheck.java"
import java.util.List;
import java.util.Map;

public class IdTokenCheck {
    static final String ISSUER = "https://login.example.com";
    static final String CLIENT_ID = "shop-web";
    static final long SKEW_SECONDS = 60;

    // Assumes the signature was already verified against the issuer's JWKS.
    static String validate(Map<String, Object> c, String expectedNonce, long now) {
        if (!ISSUER.equals(c.get("iss"))) return "reject: wrong iss";
        Object aud = c.get("aud");
        List<?> auds = aud instanceof List<?> l ? l : List.of(aud);
        if (!auds.contains(CLIENT_ID)) return "reject: aud does not contain our client_id";
        if (auds.size() > 1 && !CLIENT_ID.equals(c.get("azp"))) return "reject: azp mismatch";
        long exp = ((Number) c.get("exp")).longValue();
        if (now > exp + SKEW_SECONDS) return "reject: expired";
        long iat = ((Number) c.get("iat")).longValue();
        if (iat > now + SKEW_SECONDS) return "reject: issued in the future";
        if (!expectedNonce.equals(c.get("nonce"))) return "reject: nonce mismatch";
        return "accept: user " + c.get("iss") + "|" + c.get("sub");
    }

    public static void main(String[] args) {
        long now = 1_767_000_000L;
        Map<String, Object> good = Map.of("iss", ISSUER, "sub", "248289761001",
                "aud", CLIENT_ID, "iat", now - 30, "exp", now + 270, "nonce", "n-0S6_WzA2Mj");
        System.out.println(validate(good, "n-0S6_WzA2Mj", now));
        System.out.println(validate(good, "n-different", now));
        Map<String, Object> otherApp = new java.util.HashMap<>(good);
        otherApp.put("aud", "analytics-app");
        System.out.println(validate(otherApp, "n-0S6_WzA2Mj", now));
        System.out.println(validate(good, "n-0S6_WzA2Mj", now + 400));
    }
}
```

```output
accept: user https://login.example.com|248289761001
reject: nonce mismatch
reject: aud does not contain our client_id
reject: expired
```

Walk through the four cases. The first token passes every check, and the program builds the account key from `iss` and `sub`, not from email. The second is a genuine token presented with a different expected nonce — exactly what a replayed token from another login looks like. The third is a real token from the same provider issued to a different application, the substitution attack from earlier; the audience check alone stops it. The fourth is checked 400 seconds later, beyond `exp` plus the 60-second skew. A real implementation would pass `Instant.now().getEpochSecond()` as `now`.

Do not hand-roll this in production. Spring Security's `OidcIdTokenValidator` and `OidcAuthorizationCodeAuthenticationProvider` (used by `oauth2Login()`) verify the signature, `iss`, `aud`, `azp`, `exp`, `iat` and nonce. The value of knowing the list is reviewing configurations and diagnosing failures: most "invalid ID token" errors in practice are a mismatched issuer URL, the wrong client id, or clock skew.

> [!MISTAKE] Decoding instead of validating
> Base64-decoding the payload and reading `sub` is not validation; anyone can create a JWT with any claims. Without a signature check, the token proves nothing.

## The nonce against replay {#c9-oidc-nonce}

A **nonce** ("number used once") is a random value the client generates for each login, sends in the authorization request, and stores in the user's session. The provider copies it unchanged into the ID token's `nonce` claim. When the ID token comes back, the client checks that the claim equals the value stored *in this browser's session*, then deletes the stored value so it cannot match again.

That check binds the ID token to one specific authorization request from one specific browser session. It defeats **ID token replay** and **injection**: an attacker who obtains an ID token — from logs, a leaky redirect, or a different user's session — and pushes it into a victim's login callback fails, because the victim's session holds a different nonce, or none at all. It also defends against an attacker substituting a token obtained from their own login.

The nonce must be unguessable (at least 128 bits from a secure random generator) and single-use. A common technique is to store a random value in the session and send its SHA-256 hash as the nonce, so the raw value never appears in URLs.

Requirements differ by flow. For flows where the ID token comes back through the browser (the old implicit and hybrid flows) `nonce` is **required**, because the token travels through the front channel where it can be intercepted or injected. For the authorization code flow it is optional in the specification, since the ID token comes from the token endpoint; nevertheless it is recommended, and Spring Security sends one by default for OIDC logins.

### nonce, state and PKCE

Three random values travel in the same request, which confuses many people. They protect different things:

| Value | Where checked | Protects against |
|---|---|---|
| `state` | Client, on the redirect | CSRF on the callback; also carries app state |
| PKCE `code_verifier` | Authorization server, at the token endpoint | Stolen or injected authorization codes |
| `nonce` | Client, inside the ID token | Replayed or injected ID tokens |

They overlap partially: RFC 9700 notes that PKCE also gives CSRF protection, and OIDC's nonce can do the same for OIDC clients. Using all three is cheap and is what mature libraries do by default.

## The UserInfo endpoint {#c9-userinfo}

The **UserInfo endpoint** is an OAuth-protected resource on the OpenID Provider that returns claims about the authenticated user. The client calls it with the access token from the OIDC login:

```http
GET /userinfo HTTP/1.1
Host: login.example.com
Authorization: Bearer SlAV32hkKG
```

```json
{
  "sub": "248289761001",
  "name": "Jane Doe",
  "email": "jane@example.com",
  "email_verified": true,
  "picture": "https://login.example.com/jane.jpg"
}
```

The claims returned depend on the scopes granted (`profile`, `email`, `address`, `phone`) and on provider policy. The response is plain JSON by default; providers may return a signed (and optionally encrypted) JWT if the client registered for that.

**The `sub` in the UserInfo response must be checked against the `sub` in the validated ID token**, and the response discarded if they differ. The access token is a bearer credential; without this check, a substituted access token could make the client attach someone else's profile to the logged-in user.

When should you call it? The ID token can already carry claims, so many providers put `email` and `name` straight into it and UserInfo is unnecessary at login. Call UserInfo when the provider keeps the ID token small and returns profile claims only from UserInfo (OIDC says that when an access token is issued, claims requested through `profile`/`email` scopes may be returned from UserInfo rather than in the ID token), when you need claims too large for a token, or when you want fresh data later without forcing a new login — for example refreshing a display name.

Do not use UserInfo as a per-request authentication check for your own API. It adds a network hop to the provider on every call and is not designed for that load. Validate access tokens locally (or through introspection) in your API, and use UserInfo for profile data in the client.

Spring Security's `oauth2Login()` calls UserInfo automatically when a `user-info-uri` is known (from discovery) and the granted scopes include profile-type claims, then merges the result into the `OidcUser` principal.

## How it works internally

An OIDC client starts with **discovery**: it fetches `https://login.example.com/.well-known/openid-configuration`, which returns JSON containing `issuer`, `authorization_endpoint`, `token_endpoint`, `userinfo_endpoint`, `jwks_uri`, `end_session_endpoint` (if logout is supported), and the supported scopes, response types and signing algorithms. The `issuer` value must match the URL the document was fetched from and later the `iss` in every ID token.

The client caches the JWKS and selects keys by `kid`. When a token arrives with an unknown `kid`, it refetches the JWKS once (the provider has probably rotated keys) and fails if the key is still missing. The OP signs ID tokens with its private key; clients need only public keys, so many clients can verify tokens without sharing secrets.

For logout, OIDC defines separate specifications: RP-initiated logout (redirect to `end_session_endpoint` with `id_token_hint`) and back-channel logout (the OP POSTs a signed logout token to the RP). Ending your own application session does not sign the user out of the provider, and vice versa, unless you implement one of them.

## In real systems

A Spring Boot 3 login with an external provider is mostly configuration:

```yaml title="application.yml"
spring:
  security:
    oauth2:
      client:
        registration:
          idp:
            client-id: shop-web
            client-secret: ${IDP_CLIENT_SECRET}
            scope: openid, profile, email
        provider:
          idp:
            issuer-uri: https://login.example.com
```

With `http.oauth2Login(Customizer.withDefaults())`, Spring runs the code flow (with PKCE for public clients, and optionally for confidential ones), sends `state` and `nonce`, validates the ID token, calls UserInfo when appropriate, and stores an `OidcUser` in the HTTP session. Your code maps `oidcUser.getIssuer()` and `oidcUser.getSubject()` to a local account. This is configuration for a full Spring Boot application and was not run here.

Real systems keep a `federated_identity(issuer, subject, user_id)` table so one local user can link several providers. They require `email_verified` before auto-provisioning or linking by email, log validation failures by reason (wrong issuer, expired, nonce mismatch), and monitor clock skew on hosts.

## Trade-offs and alternatives

OIDC gives you standard claims, broad provider support, and signed tokens that can be validated without a call per login. Its costs are federation complexity (several providers with different claim habits), dependence on each provider's verification quality for claims like email, and session and logout coordination across systems. **SAML 2.0** is the older XML-based alternative still dominant in some enterprises; it handles authentication only. Building your own username-and-password system avoids federation but makes you responsible for password storage ([[c9-password-hashing]]), MFA and recovery.

## Common mistakes

- **Using an access token as proof of login.** Vulnerable to token substitution; use a validated ID token.
- **Skipping the audience check.** Accepts ID tokens issued to other applications.
- **Keying users by email.** Emails change, can be unverified, and collide across providers; use `(iss, sub)`.
- **Not checking the nonce, or reusing it.** Allows replay; generate per login and delete after use.
- **Sending ID tokens to APIs.** Wrong audience, no scopes; APIs take access tokens.
- **Using the ID token as a long-lived session.** Validate once, then use your own session.
- **Ignoring clock skew.** Tokens fail at random on hosts with drifting clocks; allow a small leeway and run NTP.

## Interview perspective

**"How is OIDC different from OAuth?"** OAuth is delegated authorization; OIDC adds authentication on top — the `openid` scope, the ID token addressed to the client, UserInfo and discovery. Mention the access token substitution problem as *why* OAuth alone is not login.

**"ID token versus access token?"** Audience and purpose: ID token for the client, describes the login; access token for an API, carries scopes.

**"What do you validate in an ID token?"** Signature with JWKS and an allowed algorithm, `iss`, `aud`, `azp`, `exp` with skew, `iat`, `nonce`, plus `auth_time`/`acr` if requested.

**Follow-ups:** how to link a Google login to an existing account safely; when to call UserInfo; the difference between `state`, nonce and PKCE.

## Practice

1. Decode (do not validate) an ID token from a test provider at your company or a local Keycloak, and list which checks from the claim-validation section it would pass right now and in one hour.
2. Extend `IdTokenCheck.java` to require `auth_time` within the last 300 seconds when a `maxAge` parameter is passed, and add a test case that fails it.
3. Design the database table and the login logic for an app supporting Google and a corporate Okta, where users may link both to one account.
4. Explain, in a short paragraph, why checking the UserInfo `sub` against the ID token `sub` matters.

```quiz
Q: A site implements login by taking an access token from the browser, calling the provider's profile endpoint, and logging in whoever it returns. What attack does this allow?
- [ ] Cross-site scripting
- [x] An attacker can log in as a victim using an access token the victim granted to a different app
- [ ] SQL injection through the profile endpoint
- [ ] Nothing, because access tokens are signed
> The access token proves the bearer may call the profile endpoint, not that the user logged into this site. Tokens collected by another client work too. An ID token's `aud` check, plus the nonce, prevents this substitution. Signing does not help: the token is genuine, just meant for someone else.
```

```quiz
Q: Which value should a federated application use as the permanent key for a user account?
- [ ] The `email` claim
- [ ] The `sub` claim alone
- [x] The pair of `iss` and `sub`
- [ ] The access token's `jti`
> `sub` is unique only within one issuer, so two providers can issue the same value. Email changes and may be unverified. `jti` identifies a token, not a user.
```

```quiz
Q: What does the OIDC `nonce` protect against that PKCE does not?
- [ ] Interception of the authorization code
- [ ] Brute-forcing the client secret
- [x] An ID token from another login being replayed or injected into this session
- [ ] Expired access tokens
> PKCE is checked by the authorization server and protects the code exchange. The nonce is checked by the client inside the ID token and ties that token to the authorization request stored in this browser's session.
```

## Quick revision {#quick-revision}

- OIDC = identity layer on OAuth 2.0: `openid` scope, ID token (always a signed JWT), UserInfo, discovery at `/.well-known/openid-configuration`. OP = provider, RP = client.
- OAuth alone is not login: access tokens are for APIs, opaque to clients, and not bound to the client — the substitution attack.
- ID token: audience = client, describes the authentication event (`sub`, `auth_time`, `amr`, `nonce`). Access token: audience = API, carries scopes. Never send ID tokens to APIs; never parse access tokens for identity.
- Validate ID tokens: signature via JWKS `kid` + allowed `alg`; `iss` exact; `aud` contains `client_id`; `azp` if several audiences; `exp` with skew; `iat` sane; `nonce` equals session value; `auth_time`/`acr` if requested.
- User key = `(iss, sub)`; trust email only if `email_verified` and the issuer is trusted; pairwise `sub` differs per client.
- Nonce: random, per login, stored in session, single-use; required for front-channel ID tokens, recommended with the code flow. `state` = callback CSRF, PKCE = code theft, nonce = ID token replay.
- UserInfo: GET with the access token; claims depend on scopes; check its `sub` matches the ID token; not for per-request API auth.
- Validate once at login, then use your own `HttpOnly` session.

## Key takeaways {#key-takeaways}

- OAuth tells a client what it may access; OIDC tells it who signed in, through an ID token addressed to that client.
- Keep the two tokens apart by audience: ID tokens for the client, access tokens for APIs.
- An ID token is worthless until its signature, issuer, audience, expiry and nonce have been checked.
- The nonce binds an ID token to the browser session that started the login.
- Identify federated users by `(iss, sub)`, never by email alone.
- UserInfo supplies profile claims on demand; always confirm its `sub` matches the ID token.
