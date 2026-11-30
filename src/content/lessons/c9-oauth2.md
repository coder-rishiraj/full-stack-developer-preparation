---
summary: OAuth 2.0 lets a user give an application limited, revocable access to their data on another service without handing over their password. You will learn the four roles, how scopes and access tokens express delegated permission, which grant type fits which kind of client, and why the implicit and password grants are no longer recommended.
difficulty: intermediate
minutes: 75
objectives:
  - Explain the four OAuth roles and identify them in a real integration
  - Trace the authorization code flow with PKCE step by step and explain what each parameter defends against
  - Choose the right grant for a browser app, a mobile app, a backend job and a smart TV
  - Explain why the implicit and resource owner password grants are deprecated
  - Design scopes that follow least privilege and enforce them in a resource server
---

## Introduction

Imagine a photo-printing website that wants to print pictures from your cloud photo library. The crude way to make that work is for the printing site to ask for your photo-library password. Once it has it, it can do anything you can do: read every photo, delete them, change your password, read your email if the account is shared. You cannot take away access from the printing site without changing your password everywhere, and if the printing site is breached, your password leaks with it.

**OAuth 2.0** (defined in RFC 6749, 2012) solves this. Instead of sharing a password, you go to the photo service yourself, sign in there, and approve a request such as "Print Shop wants to *read your photos*". The photo service then gives Print Shop an **access token**: a credential that only allows reading photos, only for a limited time, and that can be revoked without touching your password. Print Shop never sees your password at all.

That is **delegated authorization**: a user (or system) delegates a limited slice of its authority to an application. OAuth is the industry-standard framework for it, and it shows up everywhere — "Sign in with Google" buttons (with [[c9-oidc|OpenID Connect]] on top), GitHub apps, Slack integrations, mobile banking apps calling their own APIs, and microservices calling each other with tokens issued by a central server.

One point to fix early, because it is the most common misconception: **OAuth 2.0 is an authorization framework, not an authentication protocol.** An access token says "the bearer may read photos"; it does not, by itself, give the client a standard, verifiable statement of who the user is. Identity is added by OpenID Connect, covered in [[c9-oidc]].

This lesson covers the core vocabulary (roles, scopes, tokens), the grant types you will actually use (authorization code with PKCE, client credentials, device authorization), and the two grants you should recognise and avoid (implicit and password). Token lifetimes, refresh rotation and revocation get their own lesson, [[c9-token-management]].

## Before you start

- [[c9-authentication]] — the difference between proving who someone is and deciding what they may do. OAuth lives on the authorization side.
- [[c4-https]] — every OAuth exchange must run over TLS; tokens are as good as passwords while they are valid.
- [[c9-jwt]] — many access tokens are JSON Web Tokens; you should know what a signed token and its `iss`, `aud` and `exp` claims are.
- [[c4-uri-url-origin]] — redirect URIs and query strings are central to the browser flows.

## The intuition

A useful picture is a **hotel key card**. You (the guest) prove who you are once, at the front desk. The desk issues a card that opens your room and the gym, but not other rooms or the staff office, and that stops working on checkout day. The door locks never see your passport; they only check that the card is valid and grants that door.

Map that onto OAuth: the front desk is the **authorization server**, the card is the **access token**, "your room and the gym" are the **scopes**, the door lock is the **resource server**, and whoever is carrying the card is the **client**. The analogy captures the most important property: the locks trust the card, not the person holding it. That is exactly why a stolen access token is dangerous — most access tokens are **bearer tokens**, meaning whoever presents one gets the access. The analogy stops working in one place: in OAuth the person who owns the room (the user) is usually not the one carrying the card; an application carries it on the user's behalf.

## The four roles {#c9-oauth-roles}

OAuth describes every interaction in terms of four roles. They are *roles*, not machines: one server can play two roles, and one company may run three of them.

The **resource owner** is the entity that can grant access to a protected resource. Usually it is a person — the user who owns the photos. In machine-to-machine flows there is no human, and the client effectively acts on its own authority.

The **client** is the application that wants access and will make requests on the resource owner's behalf. The word "client" means the OAuth client, not "the frontend": a Spring Boot backend that calls the GitHub API is an OAuth client of GitHub, even though it is a server.

The **authorization server** (AS) authenticates the resource owner, asks for their consent, and issues tokens. It exposes two important endpoints: the **authorization endpoint**, which the user's browser visits, and the **token endpoint**, which the client calls directly to obtain tokens. Keycloak, Okta, Auth0, Microsoft Entra ID, Google and Spring Authorization Server are authorization servers.

The **resource server** (RS) hosts the protected data and accepts access tokens. Your orders API is a resource server: for every request it checks that the token is valid, was issued by an authorization server it trusts, is meant for this API, and carries a scope that allows the operation. In Spring this is the `oauth2ResourceServer` configuration covered in [[c9-resource-server-jwt]].

Here is one integration with each role labelled:

| Role | In "Print Shop prints your cloud photos" | In "billing-service calls invoice-service" |
|---|---|---|
| Resource owner | You, the photo owner | None (the client acts for itself) |
| Client | Print Shop's backend | billing-service |
| Authorization server | The photo company's login/consent service | The company's Keycloak |
| Resource server | The photo company's Photos API | invoice-service |

### Confidential and public clients

OAuth also classifies clients by whether they can keep a secret. A **confidential client** runs on infrastructure you control — a backend server — and can store a `client_secret` (or a private key) that end users never see. A **public client** runs on the user's device: a single-page app (SPA) in the browser, a mobile app, a desktop app or a CLI. Anything shipped to the device can be extracted, so a "secret" embedded in a JavaScript bundle or an Android APK is not a secret at all. This distinction drives most grant choices below: public clients cannot authenticate themselves to the token endpoint, so the protocol needs something else (PKCE) to stop stolen authorization codes from being redeemed.

Clients are **registered** with the authorization server ahead of time. Registration records the `client_id` (a public identifier), whether the client is confidential, how it authenticates, the allowed grant types, the allowed scopes and — critically — the exact **redirect URIs** the authorization server may send codes to.

> [!MISTAKE] Treating the frontend as "the" client
> In a backend-for-frontend (BFF) design, the browser never holds tokens: the BFF server is the confidential OAuth client and gives the browser an ordinary session cookie. Calling the SPA the client there leads to putting tokens in places they do not need to be.

## Scopes and least privilege {#c9-oauth-scopes}

A **scope** is a string that names a permission the client is asking for. The client sends a space-separated list in the `scope` parameter — for example `scope=photos.read albums.read` — and the authorization server may grant all of it, some of it, or none. The granted scopes are attached to the access token (as a `scope` claim in a JWT, or recorded server-side for an opaque token) and the token response includes `scope` when it differs from what was requested.

OAuth does not define any particular scope names; each API defines its own. Common conventions are `resource:action` (`orders:read`, `orders:write`) or URL-style names (Google uses `https://www.googleapis.com/auth/drive.readonly`). The only scopes with a standard meaning are those from OpenID Connect such as `openid`, `profile` and `email`.

Scopes exist to implement **least privilege**: an application should receive the smallest authority that lets it do its job. Print Shop needs to read photos; it should not be able to delete them. If Print Shop's token leaks, the damage is limited to reading photos for the token's short lifetime. Without scopes, every integration would hold the user's full power.

### What scopes are and are not

A scope limits what the *client* may do on the user's behalf. It does not replace the resource server's own authorization rules. A token for user 42 with `orders:read` must still only read user 42's orders; the API checks the token's subject against the data, not only the scope. Think of the effective permission as the **intersection** of what the user is allowed to do and what the scopes delegate. A scope also does not grant the user new rights: granting `admin` scope to an ordinary user's token must not make them an administrator.

Enforcement happens in the resource server. When a token lacks the needed scope, RFC 6750 says to answer `403 Forbidden` with `WWW-Authenticate: Bearer error="insufficient_scope"`; an invalid or expired token gets `401 Unauthorized` with `error="invalid_token"`. This small program shows the decision:

```java title="Scopes.java"
import java.util.Set;

public class Scopes {
    record AccessToken(String subject, Set<String> scopes) {}

    // The resource server decides per endpoint which scope it requires.
    static String handle(AccessToken token, String method, String path) {
        String required = method.equals("GET") ? "orders:read" : "orders:write";
        if (!token.scopes().contains(required)) {
            return "403 insufficient_scope (needs " + required + ")";
        }
        return "200 OK for " + token.subject();
    }

    public static void main(String[] args) {
        AccessToken reportingApp = new AccessToken("user-42", Set.of("orders:read"));
        System.out.println(handle(reportingApp, "GET", "/orders"));
        System.out.println(handle(reportingApp, "POST", "/orders"));
    }
}
```

```output
200 OK for user-42
403 insufficient_scope (needs orders:write)
```

The reporting app was delegated read access only, so the write request fails even though the token is perfectly valid. In Spring Security, the JWT resource server turns each scope into an authority with a `SCOPE_` prefix, so the same rule is written `hasAuthority("SCOPE_orders:write")`; see [[c9-roles-authorities-scopes]].

### Designing scopes

Good scopes are coarse enough that users can understand the consent screen and fine enough that a typical integration does not need more than it uses. Split read from write, and keep dangerous operations (delete, payments, admin) in their own scopes so they can be granted rarely. Avoid one scope per endpoint — consent screens become unreadable and clients request everything anyway. Request scopes **incrementally**: ask for `calendar.read` when the user first opens the calendar feature, not at signup. And never let a client request scopes it was not registered for; the authorization server should reject or trim them.

## Access tokens {#c9-access-tokens}

An **access token** is the credential a client presents to a resource server to access protected resources. It represents a specific grant: this client, acting for this user (or for itself), may do these scoped things, until this time. The client sends it in the `Authorization` header:

```http
GET /orders HTTP/1.1
Host: api.example.com
Authorization: Bearer eyJhbGciOiJSUzI1NiIsImtpZCI6IjIwMjYtMTEifQ...
```

The token response that produced it looks like this (RFC 6749 section 5.1):

```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsImtpZCI6IjIwMjYtMTEifQ...",
  "token_type": "Bearer",
  "expires_in": 300,
  "refresh_token": "8xLOxBtZp8",
  "scope": "orders:read"
}
```

`expires_in` is in seconds. The `refresh_token` is optional; it lets the client get new access tokens without involving the user again and is covered in [[c9-token-management]].

### Bearer semantics

Almost all access tokens are **bearer tokens** (RFC 6750): possession is enough. There is no proof that the presenter is the client the token was issued to. That design is simple — any HTTP client can send a header — but it means a leaked token is fully usable by the thief until it expires. Everything about handling access tokens follows from this: send them only over HTTPS, never put them in URLs (URLs end up in logs, browser history and `Referer` headers), keep them short-lived, and give them narrow scopes and audiences. Sender-constrained tokens (mTLS-bound or DPoP) remove the bearer weakness; see [[c9-token-management]].

### Opaque or self-contained

OAuth does not specify a token format. There are two common choices.

A **self-contained token**, usually a signed JWT (standardised for access tokens by RFC 9068), carries its own claims: `iss` (issuer), `sub` (subject), `aud` (intended audience — which resource server), `exp` (expiry), `scope`, `client_id`. The resource server validates it locally by checking the signature with the authorization server's public keys from its JWKS endpoint, then checking the claims. No network call per request — fast and scalable — but the token cannot be "un-issued" before `exp` without extra machinery.

An **opaque token** is a random string with no meaning to anyone but the authorization server. The resource server asks the AS about it through **token introspection** (RFC 7662): it POSTs the token to the introspection endpoint and gets back `{"active": true, "scope": "...", "sub": "...", ...}`. Revocation takes effect immediately, at the cost of a network call (usually cached for a few seconds). The comparison is treated in depth in [[c9-jwt-vs-opaque]].

Either way, the important rule is: **the client must treat the access token as opaque.** It is written for the resource server. A client that parses a JWT access token to read the user's name is relying on a format the AS may change at any time, and is mixing up access tokens with ID tokens ([[c9-oidc]]).

> [!IMPORTANT] What a resource server must check
> Signature (or introspection result `active: true`), issuer equals the expected AS, audience includes this API, not expired, and the scope needed for this operation. Skipping the audience check lets a token issued for some other API be replayed against yours. See [[c9-jwt-every-request]].

## Grant types: choosing a flow

A **grant** is the way a client obtains an access token. RFC 6749 defined four (authorization code, implicit, resource owner password credentials, client credentials) plus refresh tokens; later RFCs added PKCE (RFC 7636) and the device authorization grant (RFC 8628). The OAuth 2.0 Security Best Current Practice (RFC 9700, published January 2025) and the draft OAuth 2.1 consolidate the modern view:

| Situation | Grant | Why |
|---|---|---|
| A user, any app with a browser (web backend, SPA, mobile, desktop) | Authorization code + PKCE | User authenticates at the AS; code is useless without the verifier |
| No user; a service calls another service | Client credentials | The client acts on its own authority |
| A user on a device with no browser or awkward input (TV, CLI) | Device authorization | User approves on a second device |
| Keeping a session going without re-prompting | Refresh token | See [[c9-token-management]] |
| — | Implicit | Deprecated: token exposed in the URL |
| — | Resource owner password | Deprecated: the client sees the password |

## Authorization code flow with PKCE {#c9-auth-code-pkce}

The **authorization code flow** is the main OAuth flow for any situation with a user. Its key idea is a split: the user's browser carries only a short-lived, single-use **authorization code**, and the client exchanges that code for tokens over a direct back-channel HTTPS call to the token endpoint. Tokens never travel through the browser's address bar.

**PKCE** (Proof Key for Code Exchange, RFC 7636, pronounced "pixy") adds a one-time secret generated fresh for every login. It was designed for public clients, which cannot authenticate at the token endpoint, but current best practice (RFC 9700, OAuth 2.1) recommends it for **all** clients, confidential ones included, because it also defends against code injection attacks.

### The steps

```mermaid title="Authorization code flow with PKCE"
sequenceDiagram
  participant U as User browser
  participant C as Client
  participant AS as Authorization server
  participant RS as Resource server
  C->>C: create code_verifier, state
  C->>U: redirect to /authorize with code_challenge, state
  U->>AS: GET /authorize?response_type=code...
  AS->>U: login and consent page
  U->>AS: credentials, approve scopes
  AS->>U: 302 to redirect_uri?code=...&state=...
  U->>C: GET /callback?code=...&state=...
  C->>C: check state matches
  C->>AS: POST /token code + code_verifier
  AS->>AS: SHA-256(verifier) equals stored challenge?
  AS->>C: access_token, refresh_token
  C->>RS: GET /photos with Bearer token
```

**Step 1 — prepare.** The client generates a **code verifier**: a high-entropy random string of 43–128 characters from the unreserved set `A-Z a-z 0-9 - . _ ~`. It derives the **code challenge** as `BASE64URL(SHA-256(verifier))` without padding (the `S256` method). It also generates a random `state` value. Both the verifier and `state` are stored locally — in the server session for a backend client, in memory or session storage for an SPA.

**Step 2 — send the user to the authorization endpoint.**

```http
GET /authorize?response_type=code
  &client_id=print-shop
  &redirect_uri=https%3A%2F%2Fprintshop.example%2Fcallback
  &scope=photos.read
  &state=af0ifjsldkj
  &code_challenge=76LtJnh12ztBOG2JBd_jEY2lsE_pVzdlY8fJ2xH0AsY
  &code_challenge_method=S256 HTTP/1.1
Host: auth.photos.example
```

(Line breaks added for reading.) Only the challenge goes into the URL; the verifier stays with the client.

**Step 3 — the user authenticates and consents at the authorization server.** The client is not involved; it never sees the password. The AS checks that `redirect_uri` exactly matches a registered URI and remembers the challenge together with the code it is about to issue.

**Step 4 — redirect back with a code.** The AS sends the browser to `https://printshop.example/callback?code=SplxlOBeZQQYbYS6WxSbIA&state=af0ifjsldkj`. The code is short-lived (RFC 6749 recommends at most 10 minutes; one minute or less is typical) and single-use.

**Step 5 — check `state`.** The client compares the returned `state` with the stored one and rejects the response if it differs. This stops **login CSRF**: an attacker sending the victim's browser a callback URL containing the *attacker's* code, which would connect the victim's session to the attacker's account.

**Step 6 — exchange the code.** The client POSTs to the token endpoint:

```http
POST /token HTTP/1.1
Host: auth.photos.example
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code&code=SplxlOBeZQQYbYS6WxSbIA
&redirect_uri=https%3A%2F%2Fprintshop.example%2Fcallback
&client_id=print-shop&code_verifier=dBjftJeZ4CVP-mJ92IA7R6xXJYIjB4rnkWW7-PImGFx
```

A confidential client also authenticates here, with HTTP Basic `client_id:client_secret`, a signed JWT assertion (`private_key_jwt`) or mutual TLS. The AS hashes `code_verifier`, compares it to the stored challenge, checks that the code belongs to this client and this redirect URI and has not been used, and only then returns tokens.

### What PKCE actually defends against

Without PKCE, a public client's code exchange needs only the code, the `client_id` and the redirect URI — all of which an attacker can learn. On mobile, several apps can register the same custom URL scheme (`printshop://callback`), so a malicious app can receive the redirect and steal the code. With PKCE, the stolen code is worthless: redeeming it requires the verifier, which never left the legitimate app, and the challenge in the URL cannot be reversed into the verifier because SHA-256 is one-way.

This program shows the client-side computation and the server-side check:

```java title="Pkce.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class Pkce {
    static String challenge(String verifier) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
    }

    static String newVerifier() {
        byte[] random = new byte[32]; // 32 bytes -> 43 base64url characters
        new SecureRandom().nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    public static void main(String[] args) throws Exception {
        // In a real client this comes from newVerifier() and is kept until the callback
        String verifier = "dBjftJeZ4CVP-mJ92IA7R6xXJYIjB4rnkWW7-PImGFx";
        System.out.println("challenge = " + challenge(verifier));

        // What the authorization server does at the token endpoint
        String stored = challenge(verifier);
        System.out.println("honest client:  " + stored.equals(challenge(verifier)));
        System.out.println("attacker guess: " + stored.equals(challenge("stolen-code-no-verifier")));

        System.out.println("fresh verifier length = " + newVerifier().length());
    }
}
```

```output
challenge = 76LtJnh12ztBOG2JBd_jEY2lsE_pVzdlY8fJ2xH0AsY
honest client:  true
attacker guess: false
fresh verifier length = 43
```

Two details matter. The verifier comes from `SecureRandom`, not `Random`: a predictable verifier defeats the purpose. And the encoding is base64url *without* padding — standard Base64 with `+`, `/` or `=` produces a challenge the AS will not match. The `plain` method (challenge equals verifier) exists only for clients that cannot compute SHA-256; never use it when `S256` is available.

### Redirect URI validation

The authorization server must compare the `redirect_uri` against the registered value by **exact string match** (RFC 9700). Pattern or prefix matching has repeatedly led to code theft: if `https://printshop.example/*` is allowed and the site has an open redirect somewhere, an attacker crafts a redirect URI that bounces the code to their server. Native apps may use `http://127.0.0.1:{port}/callback` loopback redirects, for which a variable port is permitted (RFC 8252).

> [!TIP] Where an SPA should keep tokens
> Even with PKCE, tokens held in browser JavaScript can be stolen by any XSS on the page. For sensitive applications, prefer a backend-for-frontend: the BFF runs the code flow as a confidential client and the browser holds only an `HttpOnly` session cookie. See [[c9-localstorage-xss]] and [[c9-bearer-vs-cookie-transport]].

## Why the implicit grant is deprecated {#c9-implicit-deprecated}

The **implicit grant** (`response_type=token`) was designed in 2012 for browser JavaScript apps. Instead of returning a code to exchange, the authorization server put the access token directly in the redirect URL's fragment: `https://app.example/callback#access_token=...&token_type=Bearer&expires_in=3600`. It existed because, at the time, browsers did not allow a page to make cross-origin POST requests to the token endpoint — CORS was not yet widely supported — so an SPA could not perform the code exchange.

That constraint is gone. Every current browser supports CORS, so an SPA can call the token endpoint and use the code flow with PKCE. Meanwhile the weaknesses of implicit are fundamental:

- **The token travels in the URL.** Fragments are not sent to servers, but they are visible to JavaScript on the page, stored in browser history, can leak through `Referer` headers and redirects in some cases, and are exposed to browser extensions.
- **No way to bind the token to the client.** There is no token endpoint step, so there is nothing like PKCE or client authentication to prove the token reached the right application. An attacker who gets a token from another client can **inject** it into a victim app.
- **No refresh tokens.** Implicit was not allowed to issue refresh tokens, so apps used hidden iframes to re-run the flow ("silent renew"), which browsers' third-party-cookie restrictions now break.
- **Access token injection and replay are hard to detect**, because the client cannot tell whether the token in the fragment was issued to it.

RFC 9700 states that clients should not use the implicit grant (or other response types that issue access tokens in the authorization response), and OAuth 2.1 removes it. The replacement is simply the authorization code flow with PKCE described above. If you meet an older SPA library configured with `response_type=token` or `id_token token`, migrating it is a security fix, not a refactor.

> [!INTERVIEW] "Why did implicit exist at all?"
> Because in 2012 browsers lacked CORS, so JavaScript could not POST to the token endpoint on another origin. Naming that historical constraint, and noting that it no longer applies, shows you understand the design rather than reciting a rule.

## Why the resource owner password grant is deprecated {#c9-ropg-deprecated}

The **resource owner password credentials grant** (ROPG, `grant_type=password`) lets the client collect the user's username and password in its own form and send them to the token endpoint:

```http
POST /token HTTP/1.1
Content-Type: application/x-www-form-urlencoded

grant_type=password&username=alice&password=correct-horse&scope=photos.read
```

It was included in RFC 6749 as a migration path for applications that already stored passwords, and only for highly trusted clients. It contradicts the entire point of OAuth. The client sees and handles the user's password — the very thing OAuth was invented to avoid — so a compromised or malicious client gets the full credential, not a scoped token. Users are trained to type their password into whatever form asks for it, which is exactly what phishing relies on.

It also blocks modern authentication. Because the AS receives a username and password in a single API call, it cannot show its own pages, so there is no room for multi-factor authentication, passkeys/WebAuthn, CAPTCHA, risk-based checks, consent screens or federated login ("continue with your company account"). Each of those requires the user to interact with the authorization server directly, which is what the redirect in the code flow provides.

RFC 9700 says the password grant must not be used, and OAuth 2.1 removes it. For first-party mobile apps that "just want a native login form", the recommended approach is still the code flow with PKCE through the system browser (ASWebAuthenticationSession on iOS, Custom Tabs on Android) — the AS keeps control of authentication. For automated tests and scripts that used ROPG for convenience, use client credentials (no user) or a test user with the device flow or a pre-provisioned refresh token.

## Client credentials for service-to-service {#c9-client-credentials}

The **client credentials grant** is for when there is no user. A backend service — a nightly billing job, an order service calling an inventory service — needs a token to call another API on its own behalf. The client authenticates directly to the token endpoint and receives an access token:

```http
POST /token HTTP/1.1
Host: auth.example.com
Authorization: Basic YmlsbGluZy1zZXJ2aWNlOnMzY3JldA==
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&scope=invoices:write
```

```json
{ "access_token": "eyJhbGciOi...", "token_type": "Bearer", "expires_in": 300 }
```

The `Basic` value is base64 of `client_id:client_secret` (here `billing-service:s3cret`). There is no browser, no redirect, no consent and no refresh token — RFC 6749 says a refresh token should not be issued, because the client can request a new access token at any time with the same credentials. The token's `sub` is typically the client itself.

Because only confidential clients can hold the credentials, client credentials must never be used from a mobile app or SPA. A frequent misuse is a frontend that embeds a client secret to call an API "as the app": anyone can extract the secret and impersonate the application.

Production practice centres on protecting and limiting the client's credential. Prefer **asymmetric client authentication** over shared secrets: `private_key_jwt` (the client signs a short JWT assertion with its private key; the AS holds only the public key) or **mutual TLS** client certificates ([[c4-mtls]]). If you must use secrets, load them at runtime from a secret manager ([[c9-runtime-secret-ingest]]) and rotate them. Give each service its own client registration with only the scopes it needs, so a compromised reporting job cannot write invoices. Cache the access token until shortly before `expires_in` rather than requesting one per call — Spring's `OAuth2AuthorizedClientManager` does this for `WebClient` and `RestClient`.

> [!WARNING] Client credentials is not "the user's token"
> If invoice-service needs to know *which user* triggered a call, a client credentials token cannot tell it. Pass the user's token on (if the audience allows), or use OAuth token exchange (RFC 8693) to get a down-scoped token for the next service that still names the user.

## Device authorization grant {#c9-device-code}

Some devices can connect to the internet but have no usable browser or keyboard: smart TVs, game consoles, streaming sticks, printers, and command-line tools on remote servers. Typing an email and password with a TV remote is painful, and there is nowhere to redirect to. The **device authorization grant** (RFC 8628, often called the device code flow) moves the user interaction to a second device, such as a phone.

```mermaid title="Device authorization grant"
sequenceDiagram
  participant D as TV app
  participant AS as Authorization server
  participant P as User phone
  D->>AS: POST /device_authorization client_id, scope
  AS->>D: device_code, user_code, verification_uri, interval
  D->>D: show "go to example.com/device, enter WDJB-MJHT"
  loop every interval seconds
    D->>AS: POST /token device_code
    AS->>D: authorization_pending
  end
  P->>AS: open verification_uri, sign in, enter code, approve
  D->>AS: POST /token device_code
  AS->>D: access_token, refresh_token
```

The device first requests codes:

```json
{
  "device_code": "GmRhmhcxhwAzkoEqiMEg_DnyEysNkuNhszIySk9eS",
  "user_code": "WDJB-MJHT",
  "verification_uri": "https://example.com/device",
  "verification_uri_complete": "https://example.com/device?user_code=WDJB-MJHT",
  "expires_in": 1800,
  "interval": 5
}
```

It shows the `user_code` and URL on screen (often as a QR code of `verification_uri_complete`). The **device code** is a secret kept by the device; the **user code** is short and human-typeable. While the user signs in on their phone, the device polls the token endpoint with `grant_type=urn:ietf:params:oauth:grant-type:device_code` and the `device_code`. The AS answers `authorization_pending` until approval, `slow_down` if the device polls too fast (it must then add 5 seconds to its interval), `access_denied` if the user refuses, or `expired_token` once `expires_in` passes. On approval, the next poll returns tokens.

The main risk is **remote phishing**: an attacker starts a device flow, then sends a victim the code with a message like "enter this code to verify your account". If the victim approves, the attacker's device gets tokens for the victim's account. Authorization servers mitigate this by telling the user clearly which device and app they are authorising, keeping user codes short-lived, and rate-limiting code entry because user codes have low entropy (eight characters from a reduced alphabet). Use the device flow only for genuinely input-constrained devices, not as a shortcut for apps that could open a browser. The GitHub CLI (`gh auth login`) and the Azure CLI's `--use-device-code` option are well-known examples.

## How it works internally

Behind the endpoints, an authorization server keeps a small amount of state per flow. For the code flow, when it issues a code it stores a record such as `{code, client_id, redirect_uri, user, scopes, code_challenge, expires_at, used=false}`. At the token endpoint it looks up the code, rejects it if expired, used, issued to another client, or tied to another redirect URI, verifies PKCE, marks it used, and mints tokens. If a code is presented twice, RFC 6749 says the AS should deny the request and should revoke tokens previously issued from that code, since a second use suggests theft.

Minting a JWT access token means filling claims (`iss`, `sub`, `aud`, `client_id`, `scope`, `exp`, `iat`, `jti`) and signing them with the AS's private key; the `kid` header names which key, so resource servers can pick the matching public key from the JWKS ([[c9-jwt-jwks]]). Consent decisions are stored per user and client so the user is not asked again for scopes already granted.

Clients and resource servers find the AS's endpoints through **authorization server metadata** (RFC 8414) at `/.well-known/oauth-authorization-server`, or the OpenID Connect equivalent `/.well-known/openid-configuration`. That document lists the authorization, token, JWKS, introspection, revocation and device endpoints and the supported features. Spring Boot reads it when you set `spring.security.oauth2.resourceserver.jwt.issuer-uri`.

## In real systems

A typical Spring Boot 3 resource server needs only a few lines once the issuer is configured:

```java title="SecurityConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/public/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/orders/**").hasAuthority("SCOPE_orders:read")
                        .anyRequest().hasAuthority("SCOPE_orders:write"))
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }
}
```

With `spring.security.oauth2.resourceserver.jwt.issuer-uri=https://auth.example.com` set, Spring fetches the JWKS, verifies signatures, and checks `iss`, `exp` and `nbf`. It does **not** check the audience unless you configure it (`spring.security.oauth2.resourceserver.jwt.audiences`, in recent Spring Boot 3.x releases, or a custom `OAuth2TokenValidator`). This configuration is a fragment that needs a Spring Boot application around it; it is not runnable on its own.

Common deployment shapes: a company-wide identity provider issues tokens; an API gateway validates them at the edge ([[c4-gateway-policies]]) while each service still validates the audience and scopes it cares about; web frontends use a BFF; mobile apps use the code flow with PKCE through the system browser; batch jobs and services use client credentials with `private_key_jwt` or mTLS; CLIs use the device flow or a loopback redirect.

## Trade-offs and alternatives

OAuth's strengths are no password sharing, scoped and revocable access, standard libraries for every language, and a single place (the AS) to add MFA or federation. Its costs are real: redirects, state, PKCE and token handling are easy to get subtly wrong; every resource server must validate tokens; and bearer tokens leak like passwords.

For a single first-party web application with no third-party integrations, a classic server-side session cookie ([[c9-session-vs-token-auth]]) is simpler and perfectly secure. API keys suit simple server-to-server integrations where scoping and rotation needs are modest, though they are long-lived and usually lack standard expiry. SAML remains common for enterprise single sign-on, but it is an authentication protocol and does not give you API access tokens.

## Common mistakes

- **Using OAuth as login.** Receiving an access token does not tell the client, in a standard way, who the user is. Use OpenID Connect and validate the ID token ([[c9-oidc]]).
- **Skipping PKCE or `state`.** Without PKCE a public client's intercepted code can be redeemed; without `state` (or PKCE/nonce, which also cover this when properly checked) login CSRF is possible.
- **Loose redirect URI matching.** Wildcards and prefixes plus any open redirect equal code theft. Register exact URIs.
- **Not validating `aud`.** A token minted for another API at the same AS is accepted by yours.
- **Shipping a client secret in a frontend.** Public clients have no secrets; use PKCE.
- **Requesting every scope up front.** Users approve blindly and leaked tokens are maximally powerful.
- **Putting tokens in URLs or logs.** Query strings are logged by proxies and servers.

## Interview perspective

**"What problem does OAuth solve?"** Delegated, scoped, revocable access without sharing a password. Name the four roles.

**"Walk me through the code flow with PKCE."** Verifier and challenge; redirect with challenge and `state`; user authenticates at the AS; code returned to an exactly matched redirect URI; client checks `state`; back-channel exchange with the verifier; AS compares hashes. Explain what each piece stops.

**"Which grant for a microservice? For a TV app? For an SPA?"** Client credentials; device authorization; code with PKCE, ideally behind a BFF.

**Follow-ups:** why implicit was deprecated (token in URL, no binding, CORS now exists); why ROPG is bad (client sees password, no MFA); OAuth versus OIDC; how a resource server validates a JWT access token.

## Practice

1. For a "connect your Google Calendar" feature in a Spring web app, label each OAuth role and list the minimum scopes.
2. Write the HTTP requests for steps 2 and 6 of the code flow for a mobile app registered as `notes-ios` with redirect `com.example.notes:/callback`.
3. Change `Pkce.java` to use `java.util.Base64.getEncoder()` (standard alphabet, with padding) and run it several times. Explain why the AS would eventually reject some challenges and why the bug might not appear in a single test run.
4. A team proposes client credentials for its React dashboard so it can "call the API as the app". Write a two-paragraph review explaining the problem and the alternative.

```quiz
Q: A mobile app uses the authorization code flow without PKCE. A malicious app registers the same custom URL scheme and receives the redirect. What can it do?
- [ ] Nothing, because the code is only valid with the user's password
- [x] Redeem the code at the token endpoint, since a public client has no secret to prove it is the legitimate app
- [ ] Read the access token from the URL fragment
- [ ] Only learn the user's scopes
> Public clients cannot authenticate at the token endpoint, so the code plus the public client_id and redirect URI is enough to get tokens. PKCE fixes this: the exchange requires the verifier, which never left the real app. The fragment option describes the implicit grant, not the code flow.
```

```quiz
Q: Which situation calls for the client credentials grant?
- [ ] A single-page app that wants to call an API without a login screen
- [ ] A smart TV app that needs access to the user's playlists
- [x] A nightly job that calls an internal reporting API with no user involved
- [ ] A mobile app that wants to show its own native password form
> Client credentials is for confidential clients acting on their own authority. An SPA cannot keep a secret, the TV needs user delegation (device grant), and a native password form would be the deprecated password grant.
```

```quiz
Q: A token with scope `orders:read` for user 42 is used to request `GET /orders/99`, which belongs to user 7. What should the API do?
- [ ] Return the order, because the token has `orders:read`
- [x] Refuse, because scopes limit what the client may do but the API must still check the user may access that order
- [ ] Return 401 because the token is invalid
- [ ] Ask the authorization server to add a new scope
> Effective permission is the intersection of the user's own rights and the delegated scopes. The token is valid (so not 401); the request fails object-level authorization, usually 403 or 404.
```

## Quick revision {#quick-revision}

- OAuth 2.0 = delegated authorization: scoped, expiring, revocable access without sharing passwords. Not authentication (add OIDC).
- Roles: resource owner (user), client (app), authorization server (issues tokens), resource server (API that validates them).
- Confidential clients can keep secrets (backends); public clients cannot (SPA, mobile, CLI).
- Scopes name delegated permissions; least privilege; enforced by the resource server (`403 insufficient_scope`); effective access = user rights intersected with scopes.
- Access tokens are usually bearer tokens: possession = access. JWT (validate locally via JWKS) or opaque (introspection). Clients treat them as opaque. Check signature, `iss`, `aud`, `exp`, scope.
- Code + PKCE: verifier (random, 43–128 chars), challenge = BASE64URL(SHA-256(verifier)); `state` stops login CSRF; exact redirect URI match; code short-lived and single-use.
- Implicit: token in URL fragment, no binding, existed because of pre-CORS browsers; removed in OAuth 2.1.
- Password grant: client sees the password, blocks MFA/federation; must not be used (RFC 9700).
- Client credentials: no user, confidential clients only, no refresh token; prefer `private_key_jwt` or mTLS.
- Device grant: device_code (secret) + user_code (typed on phone), poll at `interval`, `authorization_pending`/`slow_down`; beware remote phishing.

## Key takeaways {#key-takeaways}

- OAuth exists so applications get narrow, temporary authority instead of a user's password.
- The four roles explain every flow; identify them first when reasoning about any integration.
- Use the authorization code flow with PKCE whenever a user is involved, and validate `state` and exact redirect URIs.
- Use client credentials only for confidential backends acting for themselves, and the device grant only for input-constrained devices.
- Implicit and password grants are deprecated for concrete reasons: tokens in URLs and passwords in clients.
- A resource server must verify issuer, audience, expiry and scope on every request, and still apply its own per-user authorization.
