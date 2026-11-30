---
summary: Cross-Site Request Forgery (CSRF) makes a logged-in user's browser send a request the user never intended, carrying their cookies along. You will learn exactly why cookie authentication enables it, why bearer-token APIs are not exposed to it, and how anti-CSRF tokens, SameSite cookies and Spring Security's defaults combine into a sound defence.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why automatic cookie sending makes cookie-authenticated apps vulnerable to CSRF
  - Explain why an API authenticated only by an Authorization header is not exposed to classic CSRF
  - Implement and reason about synchronizer and double-submit anti-CSRF tokens
  - Compare SameSite=Strict, Lax and None as CSRF controls and name their gaps
  - Decide when disabling Spring Security's CSRF protection is safe, and configure it correctly when it is not
---

## Introduction

You are logged in to your bank at `bank.example`. In another tab you open a page on a forum. Somewhere on that page is an invisible form that points at `https://bank.example/transfer`, with hidden fields `to=attacker` and `amount=5000`, and a line of JavaScript that submits it the moment the page loads. Your browser sends the POST. Because the request is going to `bank.example`, the browser attaches your `bank.example` session cookie, exactly as it would if you had clicked a button on the bank's own site. The bank sees a valid session and a well-formed transfer request, and performs it.

That is **Cross-Site Request Forgery (CSRF)**: an attacker's page causes the victim's browser to send a state-changing request to a site where the victim is authenticated, and the site cannot tell it apart from a genuine one. The attacker never sees the victim's cookie and never reads the response. They do not need to. The damage is the side effect of the request itself: money moved, email address changed, password reset, admin user created.

CSRF is a **confused deputy** problem. The browser is the deputy: it holds the user's authority (the cookie) and uses it on behalf of whichever page asks. The server's mistake is to treat "this request carries a valid cookie" as "this user meant to do this". Every defence in this lesson is a way of restoring the missing piece of evidence: proof that the request came from the application's own pages.

CSRF matters to backend engineers because the fix lives on the server. Spring Security turns CSRF protection on by default, and one of the most common configuration lines in tutorials, `csrf.disable()`, is correct for some applications and a serious vulnerability in others. By the end of this lesson you will know which is which.

## Before you start

- **Cookies and their attributes** — how `Set-Cookie` works and what `Secure`, `HttpOnly` and `SameSite` mean. See [[c4-cookies]] and [[c4-secure-httponly-samesite]].
- **Sessions** — that a session cookie is the key to server-side state for a logged-in user. See [[c4-sessions]] and [[c9-session-vs-token-auth]].
- **The same-origin policy** — what an origin is and what it does and does not stop. See [[c4-same-origin-policy]].
- **Spring Security's filter chain** — that each request passes through an ordered list of filters, one of which is `CsrfFilter`. See [[c9-security-filter-chain]].

## The intuition

Think of a company where any letter on official letterhead, signed by a manager, is obeyed by the accounts department. A manager carries a stamp that signs every letter put in front of them, without reading it. An outsider cannot forge the stamp, but they can slip a letter into the manager's in-tray. The stamp goes on, the letter goes to accounts, and accounts pays.

The stamp is the cookie. The manager is the browser, which "signs" every request to `bank.example` without asking which page wrote it. Accounts is the server. The fix is not a better stamp; it is for accounts to also demand a reference number that only appears on the company's own internal forms. An outsider's letter cannot include it, because the outsider has never seen one.

The analogy has a limit worth stating: the browser is not careless. It sends cookies cross-site because the web was designed that way (links, images and form posts between sites all predate modern security models), and because many legitimate flows depend on it.

## What an attack needs

CSRF is only possible when three conditions hold at once:

| Condition | Why it is required |
|---|---|
| A state-changing action the attacker wants | Reading data is not the goal; the attacker cannot see the response |
| Authentication the browser adds automatically | Cookies, HTTP Basic credentials the browser has cached, client TLS certificates |
| No request parameter the attacker cannot predict | If every value is guessable, the attacker can build the whole request |

Remove any one and the attack fails. The defences map onto them: anti-CSRF tokens add an unpredictable parameter; SameSite stops the browser adding the cookie; bearer tokens replace automatic credentials with explicit ones.

It is also worth separating CSRF from its neighbours, because interviewers ask. **Cross-Site Scripting (XSS)** ([[c9-xss]]) runs the attacker's script *inside* your origin, where it can read the page, read tokens and send any request it likes. CSRF runs from *outside* your origin and is blind. **Cross-Origin Resource Sharing (CORS)** ([[c9-cors-security]]) controls whether script on another origin may *read* your responses; it does not stop the request from being sent, so it is not a CSRF defence.

## CSRF on Cookie-Authenticated Apps {#c9-csrf-cookie-auth}

An application is **cookie-authenticated** when the thing that proves who the user is travels in a cookie: a session id such as `JSESSIONID`, or a JSON Web Token (JWT) stored in a cookie. These applications are the natural target of CSRF, because a cookie is the one credential the browser attaches by itself.

### What the browser does

When the browser sends any request to a host, it looks through its cookie jar for cookies whose domain, path and attributes match that request, and adds them in a `Cookie` header. The question it asks is "where is this request going?", not "which page started it?". A request to `bank.example` started by `evil.example` therefore carries `bank.example`'s cookies, unless the cookie's `SameSite` attribute says otherwise (covered below).

The attacker can start such requests in several ways without any special permission:

```html title="evil.example/index.html"
<!-- 1. An auto-submitting form: can send POST with form-encoded body -->
<form id="f" action="https://bank.example/transfer" method="POST">
  <input type="hidden" name="to" value="attacker">
  <input type="hidden" name="amount" value="5000">
</form>
<script>document.getElementById('f').submit();</script>

<!-- 2. An image tag: sends a GET as soon as the page renders -->
<img src="https://bank.example/account/delete?confirm=yes" width="1" height="1">
```

Both of these are "simple" from the browser's point of view: HTML forms have been allowed to post to any site since the 1990s, and images load from anywhere. Neither triggers a CORS preflight, so the server receives and processes them before any CORS rule could matter. A `fetch()` from the attacker's script can also send a cross-site POST with credentials, provided it uses only a simple content type (`application/x-www-form-urlencoded`, `multipart/form-data` or `text/plain`). The attacker cannot read the response, but the side effect has already happened.

```mermaid title="A forged transfer against a cookie-authenticated app"
sequenceDiagram
  participant V as Victim browser
  participant E as evil.example
  participant B as bank.example
  V->>B: Log in (earlier)
  B-->>V: Set-Cookie SESSION=abc
  V->>E: Visit forum page
  E-->>V: HTML with hidden auto-submit form
  V->>B: POST /transfer (Cookie SESSION=abc)
  Note over B: Valid session, valid form fields
  B-->>V: 302 Transfer complete
```

### Why the server cannot tell

From the server's side the forged request looks like this:

```http
POST /transfer HTTP/1.1
Host: bank.example
Cookie: SESSION=abc
Origin: https://evil.example
Content-Type: application/x-www-form-urlencoded

to=attacker&amount=5000
```

Everything the application normally checks is correct. The one clue, the `Origin` header, is something most applications never look at. Browsers do send `Origin` on cross-origin POSTs, and modern browsers also send `Sec-Fetch-Site: cross-site`. Checking these headers is a legitimate extra layer (it is how some frameworks defend), but older clients, privacy proxies and some redirects can strip or alter them, so it is usually combined with tokens rather than used alone.

### Two cases people forget

**State-changing GET requests.** The `<img>` example works only because the server lets a GET delete an account. HTTP defines GET as a **safe method**: it must not change state. Spring Security's CSRF filter does not check GET, HEAD, TRACE or OPTIONS at all, on the assumption that they are safe. If you write `@GetMapping("/account/delete")`, no CSRF defence will protect it. Making every mutation a POST, PUT, PATCH or DELETE is the first, non-negotiable fix.

**JWTs in cookies.** Moving from a session id to a JWT does not change anything if the JWT is still delivered in a cookie. The browser attaches a JWT cookie exactly as it attaches `JSESSIONID`. What makes an API immune is *where the credential travels*, not what format it has, which leads to the next section.

## Why Bearer APIs Are CSRF-Immune {#c9-csrf-bearer-immune}

A **bearer API** is one where the client proves its identity by sending a token in the `Authorization` header, usually `Authorization: Bearer <token>`. The token might be a JWT ([[c9-jwt]]) or an opaque string; the format does not matter here. What matters is that the browser never adds this header on its own.

### The reasoning, step by step

A cookie is ambient: once set, the browser includes it automatically. An `Authorization: Bearer` header is explicit: it is present only if JavaScript running in the application's own page reads the token from wherever the app keeps it (memory, `sessionStorage`) and adds it to each request.

Now consider the attacker on `evil.example`:

1. An HTML form or `<img>` cannot set request headers at all, so a forged form post arrives with no `Authorization` header and is rejected as unauthenticated.
2. A `fetch()` from the attacker's page *can* try to add `Authorization`, but it does not know the token's value. The token lives in the victim's storage for `app.example`, which the same-origin policy prevents `evil.example` from reading.
3. Even setting a custom `Authorization` header on a cross-origin request makes it non-simple, so the browser sends a CORS preflight first, and the real request goes out only if the API explicitly allows that origin.

So the attacker can make the browser *send* a request, but cannot make it send one that authenticates. The missing condition is "authentication the browser adds automatically". This is why the claim is usually phrased as "bearer APIs are immune to *classic* CSRF".

### The conditions behind "immune"

The immunity is real but conditional. It holds only if **no credential the browser attaches automatically is accepted** on that API. Common ways teams lose it:

| Situation | Why CSRF comes back |
|---|---|
| API accepts the token from a cookie *or* the header | The attacker sends no header; the cookie authenticates |
| HTTP Basic authentication | Browsers cache Basic credentials and resend them automatically to that host |
| Mutual TLS with browser client certificates | The browser presents the certificate automatically |
| A BFF that holds the token and authenticates the browser with a session cookie ([[c9-bff-cookie-session]]) | The browser-to-BFF hop is cookie-authenticated, so it needs CSRF protection |

The trade-off is that bearer tokens readable by JavaScript can be stolen by XSS, which an `HttpOnly` cookie cannot. Moving from cookies to headers swaps the CSRF problem for a stronger dependency on preventing XSS ([[c9-localstorage-xss]]). Neither transport is "secure" on its own; the comparison is covered in [[c9-bearer-vs-cookie-transport]].

> [!MISTAKE] "We use JWTs, so we don't need CSRF protection"
> Immunity comes from the Authorization header, not from the JWT format. A JWT stored in a cookie, or accepted from a cookie as a fallback, is attached by the browser like any session cookie and is fully exposed to CSRF.

## Anti-CSRF Tokens {#c9-csrf-tokens}

An **anti-CSRF token** (often just "CSRF token") is a random, unguessable value that the server gives to its own pages and then requires on every state-changing request. A forged request from another site cannot include the right value, because the attacker's page cannot read the target site's pages or cookies. The token restores the condition "a parameter the attacker cannot predict".

### Synchronizer token pattern

In the **synchronizer token pattern** the server stores the token with the user's session:

1. When the session is created (or the first time a token is needed), the server generates a random token and stores it in the session.
2. Every HTML form the server renders includes it as a hidden field; single-page apps receive it and send it in a header.
3. On every POST, PUT, PATCH and DELETE, the server compares the submitted token with the one in the session and rejects the request (HTTP 403) if they differ or it is missing.

The program below models the server side. The session store is a `Map`, which stands in for `HttpSession`.

```java title="CsrfTokens.java"
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class CsrfTokens {
    private static final SecureRandom RANDOM = new SecureRandom();
    // Stands in for the server-side session store: sessionId -> CSRF token.
    private static final Map<String, String> SESSIONS = new HashMap<>();

    static String issueToken(String sessionId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        SESSIONS.put(sessionId, token);
        return token;
    }

    static boolean accept(String method, String sessionId, String submitted) {
        if (method.equals("GET") || method.equals("HEAD") || method.equals("OPTIONS")) {
            return true; // safe methods must not change state, so they are not checked
        }
        String expected = SESSIONS.get(sessionId);
        if (expected == null || submitted == null) {
            return false;
        }
        // Constant-time comparison: timing does not reveal how many characters matched.
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                submitted.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) {
        String token = issueToken("sess-42");
        System.out.println("token length: " + token.length());
        System.out.println("form POST with token:   " + accept("POST", "sess-42", token));
        System.out.println("forged POST, no token:  " + accept("POST", "sess-42", null));
        System.out.println("forged POST, guessed:   " + accept("POST", "sess-42", "abc"));
        System.out.println("GET page load:          " + accept("GET", "sess-42", null));
    }
}
```

```output
token length: 43
form POST with token:   true
forged POST, no token:  false
forged POST, guessed:   false
GET page load:          true
```

Three details carry the security. The token comes from `SecureRandom`, not `Random` or a timestamp, because predictability is the entire threat: 32 random bytes (256 bits, 43 Base64 characters) cannot be guessed. The comparison uses `MessageDigest.isEqual`, which takes the same time however many leading characters match, so an attacker cannot learn the token one character at a time from response timing. And the safe-method shortcut is only correct because GET is not allowed to mutate state; it is the same rule from the previous section seen from the other side.

### Double-submit cookie pattern

The synchronizer pattern needs server-side session state. The **double-submit cookie pattern** avoids it: the server sets the token in a cookie that JavaScript can read, and the client copies it into a request header (or form field). The server only checks that the cookie value and the header value are equal.

It works because the attacker's page can cause the cookie to be *sent* but cannot *read* it, so it cannot copy the value into the header. Its weakness is that the server trusts any cookie that matches. If an attacker can *write* a cookie for your domain, for example from a vulnerable sibling subdomain or over plain HTTP, they can set both halves to a value they chose. Signing the token (an HMAC over the token and the session id, verified on the server) closes that gap and is the recommended form; plain double-submit is weaker than the synchronizer pattern.

### How Spring Security does it

Spring Security 6 (Spring Boot 3) enables CSRF protection by default. `CsrfFilter` runs on every request, ignores GET, HEAD, TRACE and OPTIONS, and for everything else expects a token in the `_csrf` request parameter or in a header. The pieces are pluggable:

| Piece | Default | Common alternative |
|---|---|---|
| `CsrfTokenRepository` (where the token lives) | `HttpSessionCsrfTokenRepository`: synchronizer pattern, header `X-CSRF-TOKEN` | `CookieCsrfTokenRepository.withHttpOnlyFalse()`: cookie `XSRF-TOKEN`, header `X-XSRF-TOKEN`, readable by JavaScript |
| `CsrfTokenRequestHandler` (how the token is exposed and resolved) | `XorCsrfTokenRequestAttributeHandler`: masks the token with fresh randomness on each render | `CsrfTokenRequestAttributeHandler`: the raw token |

Thymeleaf and Spring's form tags add the hidden `_csrf` field automatically. For a single-page app that reads the `XSRF-TOKEN` cookie and sends it as `X-XSRF-TOKEN`, the masked default does not match a raw cookie value, so the configuration needs a handler that accepts both forms; the Spring Security reference documentation shows the exact handler for SPAs, and its details have changed across 6.x minor versions, so follow the version you use.

The XOR masking exists to defend against BREACH-style attacks, where a secret repeated in compressed HTTPS responses can be recovered by measuring response sizes. Masking makes the token bytes different on every page while the underlying value stays the same.

> [!WARNING] Tokens do not survive XSS
> Any script running on your origin can read a token from the page or a non-HttpOnly cookie and send it. Anti-CSRF tokens defend against requests from *other* sites; if an attacker has XSS on your site, CSRF protection is already bypassed. Fix XSS first.

Finally, never put the token in a URL. URLs end up in logs, browser history and `Referer` headers sent to third parties, and a leaked token is a usable token for the rest of the session.

## SameSite as a CSRF Control {#c9-csrf-samesite}

`SameSite` is a cookie attribute that tells the browser whether to send the cookie on requests that come from a *different site*. Because CSRF depends on the browser attaching cookies to cross-site requests, SameSite attacks the problem at its root: if the cookie is not sent, the forged request is unauthenticated. Cookie attributes in general are covered in [[c9-cookie-flags]] and [[c9-samesite-lax-strict]]; this section focuses on what SameSite does and does not do for CSRF.

### Site is not origin

The word "site" has a precise meaning that differs from "origin". An **origin** is scheme plus host plus port (`https://app.example.com:443`). A **site** is the scheme plus the *registrable domain*: the public suffix plus one label, such as `example.com` or `example.co.uk`. So `https://app.example.com` and `https://login.example.com` are different origins but the *same site*. Modern browsers use "schemeful" same-site, so `http://example.com` and `https://example.com` are different sites.

This matters because SameSite gives no protection between subdomains of the same registrable domain. If `blog.example.com` has an XSS hole or is taken over, requests it makes to `bank.example.com` are same-site, and every SameSite cookie is sent.

### The three values

| Value | Cookie sent on cross-site requests? | CSRF effect |
|---|---|---|
| `Strict` | Never | Blocks all cross-site forgery; also logs users out when they arrive by following a link from another site |
| `Lax` | Only on top-level navigations with safe methods (clicking a link, typing a URL) | Blocks cross-site POST forms, `fetch`, images and iframes; GET navigations still carry the cookie |
| `None` | Always (must also be `Secure`) | No CSRF protection at all; needed for genuine cross-site embedding |

`Lax` is the practical default for session cookies: a user following a link from their email into your app arrives logged in, while a hidden cross-site form post arrives without the cookie. Its gap follows from its definition. A top-level GET navigation carries the cookie, so a state-changing GET endpoint is still exploitable with nothing more than a link. That is one more reason the safe-method rule is fundamental.

### Browser defaults and their limits

Chrome (since version 80, 2020) treats cookies that have no SameSite attribute as `Lax`, with a short exception: for about two minutes after such a cookie is set, Chrome still sends it on cross-site top-level POSTs, so that some single-sign-on flows keep working. Other browsers have not all adopted Lax-by-default, so you cannot rely on the default. Set `SameSite` explicitly on every authentication cookie. In Spring Boot 3 that is `server.servlet.session.cookie.same-site=lax` for the session cookie.

SameSite is a strong layer, but the usual advice is that it **complements tokens rather than replacing them**. The reasons are the ones above: it does nothing against same-site attackers on sibling subdomains, it depends on browser support and correct defaults, `Lax` leaves state-changing GETs open, and some legitimate integrations (payment provider callbacks, embedded widgets, some OAuth or SAML flows that POST back to you cross-site) force `SameSite=None` on particular cookies.

## Disabling CSRF Only for Stateless APIs {#c9-csrf-disable-stateless}

Spring Security's CSRF protection is on by default, and the line that turns it off is short:

```java title="SecurityConfig.java (fragment)"
http.csrf(csrf -> csrf.disable());
```

Disabling it is correct only when the application is a **stateless API**: one that authenticates every request from an explicit credential the browser does not attach automatically (a bearer token in the `Authorization` header), creates no session, and accepts no authentication cookie. Under those conditions there is nothing for a forged request to ride on, as explained in the bearer section, and a CSRF token would only add plumbing.

### The checklist before you disable it

Each question below must be answered "yes":

1. Is every authenticated request authenticated by an `Authorization` header (or another header the browser never adds by itself)?
2. Is session creation off, so a login cannot quietly fall back to a `JSESSIONID` cookie (`SessionCreationPolicy.STATELESS`)?
3. Does no endpoint accept the token from a cookie, a query parameter that a form could set, or HTTP Basic credentials a browser could cache?
4. Is no form login, `oauth2Login()` or other browser-session flow configured in the same filter chain?

If any answer is "no", disabling CSRF leaves a real hole. A common failure is a project that started as a JWT API, later added "remember the token in a cookie so a page refresh keeps the user logged in", and never re-enabled CSRF.

### A configuration that matches the checklist

```java title="ApiSecurityConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ApiSecurityConfig {

    // Only /api/** is stateless; the browser-facing app keeps CSRF on in its own chain.
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/**")
            .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .oauth2ResourceServer(rs -> rs.jwt(Customizer.withDefaults()))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
            .formLogin(Customizer.withDefaults()); // CSRF stays enabled by default
        return http.build();
    }
}
```

This is a Spring Boot 3 configuration that needs `spring-boot-starter-security` and `spring-boot-starter-oauth2-resource-server`, so it does not run on its own on this page. The first chain matches only `/api/**`, reads a JWT from the `Authorization: Bearer` header through the resource-server support ([[c9-resource-server-jwt]]), never creates a session, and disables CSRF. The second chain serves browser pages with form login and leaves CSRF on. Splitting the application into chains ([[c9-multiple-filter-chains]]) is better than disabling CSRF globally because the decision then follows the authentication mechanism, which is exactly what the risk depends on. A narrower alternative, when one chain must stay, is to exempt specific paths with `csrf.ignoringRequestMatchers("/webhooks/**")`, for endpoints authenticated some other way, such as a signed webhook.

> [!IMPORTANT] Decide by credential transport, not by "it's a REST API"
> A JSON API called by your SPA with a session cookie is cookie-authenticated, however RESTful it is. It needs CSRF protection, typically `CookieCsrfTokenRepository` plus a header the SPA sends on every mutation.

## In real systems

Server-rendered Spring MVC applications with form login keep Spring Security's defaults: synchronizer tokens in the session, hidden `_csrf` fields rendered by the template engine, and a session cookie with `SameSite=Lax`, `Secure` and `HttpOnly`. Single-page apps that authenticate with a session cookie (often through a BFF) use the cookie-to-header pattern: Angular's `HttpClient` reads `XSRF-TOKEN` and sends `X-XSRF-TOKEN` by default on mutating requests, and other frameworks do the same with a small interceptor. Public APIs used by mobile apps and other services use bearer tokens and disable CSRF in that chain only. Many teams add `Origin` or `Sec-Fetch-Site` checks at the gateway as a cheap extra layer, and they monitor 403 rates from `CsrfFilter`, because a sudden spike usually means a frontend deployment stopped sending the token rather than an attack.

## Trade-offs and alternatives

| Defence | Strength | Cost and limits |
|---|---|---|
| Synchronizer token | Strongest general defence; independent of browser features | Needs session state; token must reach every form and AJAX call |
| Signed double-submit cookie | Stateless; fits SPAs and horizontally scaled services | Plain (unsigned) form is vulnerable to cookie injection |
| SameSite=Lax/Strict | Zero application code; blocks most cross-site forgery | No help against same-site attackers; Lax leaves GET navigations; varies by browser |
| Origin / Sec-Fetch-Site checks | Cheap, stateless | Headers can be missing; needs a fallback policy |
| Bearer tokens in a header | Removes the CSRF class entirely | Token must be readable by JavaScript, raising the stakes of XSS |
| Re-authentication for critical actions | Defeats CSRF even if other layers fail | Friction for users; reserve for password change, payouts |

The layered recommendation for a cookie-authenticated app is tokens plus `SameSite=Lax`, with no state-changing GETs, and re-authentication for the most dangerous actions.

## Common mistakes

- **Mutating state on GET.** Every CSRF defence exempts safe methods. Fix: use POST, PUT, PATCH or DELETE for any change.
- **Disabling CSRF because a tutorial did.** Tutorials often build bearer APIs; copying the line into a session-based app removes the only defence. Fix: run the checklist above.
- **Believing CORS prevents CSRF.** CORS controls reading responses; form posts never consult it. Fix: use tokens and SameSite.
- **Putting tokens in query strings.** They leak through logs and `Referer`. Fix: hidden form fields or headers.
- **Accepting the JWT from a cookie as a fallback.** It quietly restores CSRF exposure. Fix: accept one transport per chain.
- **Not regenerating the token on login.** A token fixed before authentication can be planted by an attacker, similar to session fixation ([[c9-session-fixation]]). Spring Security replaces the token on authentication by default.

## Interview perspective

**"What is CSRF and why does it work?"** A strong answer names the confused deputy: the browser attaches cookies based on the destination, so a page on another site can make an authenticated request; the server only sees a valid cookie.

**"Is a JWT-based SPA vulnerable?"** The interviewer wants the transport distinction. If the JWT is sent in `Authorization`, classic CSRF does not apply; if it is in a cookie, it does. Good candidates add that header-based tokens move the risk to XSS.

**"How do you prevent CSRF in Spring?"** Leave `CsrfFilter` on for cookie-authenticated chains, use `CookieCsrfTokenRepository` for SPAs, set `SameSite=Lax`, keep GETs safe, and disable CSRF only in a stateless bearer-token chain.

**Follow-ups:** "Why is SameSite not enough on its own?" (same-site subdomains, GET navigations, browser variation). "Why is double-submit weaker than synchronizer?" (cookie injection unless signed). "Can CSRF read data?" (no, it is blind; reading needs XSS or a CORS misconfiguration).

## Practice

1. List every state-changing endpoint in a Spring app you know. Which use GET? Rewrite them.
2. Modify `CsrfTokens.java` to implement a *signed* double-submit token: the cookie holds `token.hmac(token + sessionId)`, and verification recomputes the HMAC with `javax.crypto.Mac`.
3. For each scenario, decide whether CSRF protection is needed: (a) mobile app with bearer token; (b) React SPA with an `HttpOnly` session cookie; (c) server-rendered admin panel; (d) webhook endpoint verified by an HMAC signature header.

```quiz
Q: A Spring Boot API authenticates React clients with a JWT stored in an HttpOnly cookie. A colleague wants to disable CSRF "because we use JWTs". What is the right response?
- [ ] Agree, because JWTs are signed and cannot be forged
- [x] Disagree, because the browser attaches the cookie automatically, so forged cross-site requests are authenticated
- [ ] Agree, as long as CORS only allows the React origin
- [ ] Disagree, because JWTs are always vulnerable to CSRF in any transport
> CSRF depends on how the credential travels, not its format. A cookie is attached automatically to cross-site requests, so the API is cookie-authenticated. CORS does not stop form posts from being sent, and a JWT in an Authorization header would not be exposed to classic CSRF.
```

```quiz
Q: A session cookie has SameSite=Lax. Which forged request still carries it?
- [ ] A hidden form on evil.example that POSTs to /transfer
- [ ] An img tag on evil.example pointing at /account/delete
- [x] A link on evil.example that the user clicks, leading to GET /account/delete
- [ ] A fetch() POST from evil.example with credentials: 'include'
> Lax sends cookies on top-level navigations with safe methods, which includes clicking a link. Cross-site POSTs, images and fetch calls are subresource or unsafe requests and do not get the cookie. The real bug is a state-changing GET.
```

```quiz
Q: Why does the synchronizer token pattern use SecureRandom and a constant-time comparison?
- [ ] To make tokens shorter and faster to compare
- [ ] Because Spring Security requires both for its filter to start
- [x] An attacker must be unable to predict the token or learn it gradually from response timing
- [ ] To encrypt the token so XSS cannot read it
> The defence rests on the token being unpredictable. A weak generator lets the attacker guess it; an early-exit comparison leaks how many characters matched. Neither protects against XSS, which can read the token directly.
```

## Quick revision {#quick-revision}

- CSRF: another site makes the victim's browser send an authenticated, state-changing request; blind, no response read.
- Needs: automatic credential (cookie, Basic, client cert) + state-changing action + no unpredictable parameter.
- Cookie-authenticated apps (session id or JWT in a cookie) are exposed; forms and images cross sites without preflight.
- Bearer token in `Authorization` header: browser never adds it, attacker cannot read it, so classic CSRF fails. Lost if a cookie or Basic auth is also accepted.
- Synchronizer token: random token in session, sent in form field or header, compared in constant time.
- Double-submit: cookie value must equal header value; sign it to resist cookie injection.
- Spring Security 6: CSRF on by default; GET/HEAD/TRACE/OPTIONS exempt; `_csrf` param or `X-CSRF-TOKEN` header; `CookieCsrfTokenRepository.withHttpOnlyFalse()` for SPAs (`XSRF-TOKEN` / `X-XSRF-TOKEN`); XOR masking against BREACH.
- SameSite: Strict never cross-site; Lax only top-level safe navigations; None always (needs Secure). Site = scheme + registrable domain; subdomains are same-site.
- Disable CSRF only in a stateless chain: header-only auth, `STATELESS` sessions, no cookie fallback, no form login.
- CORS does not prevent CSRF; XSS defeats CSRF tokens.

## Key takeaways {#key-takeaways}

- CSRF exists because browsers attach cookies by destination, not by which page started the request.
- The defence is proof of origin: an unpredictable token, a cookie the browser withholds cross-site, or a credential the browser never sends on its own.
- Bearer-token APIs are immune to classic CSRF only while they accept no automatically attached credential.
- Use tokens and `SameSite=Lax` together, and never let GET change state.
- Disable Spring Security's CSRF protection only in a filter chain that is genuinely stateless and header-authenticated.
- None of these defences survive XSS on your own origin.
