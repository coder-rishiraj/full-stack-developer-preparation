---
summary: Cross-Origin Resource Sharing (CORS) lets a server relax the browser's same-origin policy so that chosen origins can read its responses. You will learn what CORS actually protects (and what it does not), how preflight requests work, and how the common misconfigurations, such as reflected origins, loose matching and credentials with wildcards, expose user data.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why CORS is enforced by the browser and gives no protection against non-browser clients
  - Trace a preflight OPTIONS request and say which requests trigger one
  - Implement safe dynamic origin validation and identify broken matching logic
  - Explain what Access-Control-Allow-Credentials allows and why it makes origin mistakes dangerous
  - Configure CORS in Spring Security without the wildcard-plus-credentials trap
---

## Introduction

Your single-page app at `https://app.example.com` calls an API at `https://api.example.com`. The first time you try, the request shows up in the API's logs, but the browser console says the response was blocked by CORS policy. Then you try the same URL with `curl` and it works fine. Both observations are telling you the same thing: CORS is not about whether a request reaches the server. It is about whether **JavaScript in a browser is allowed to read the response**.

Browsers apply the **same-origin policy** ([[c4-same-origin-policy]]): script from one origin cannot read responses from another. Without it, any page you visit could call your webmail or bank with your cookies and read the results. **Cross-Origin Resource Sharing (CORS)** is the standard mechanism by which a server tells the browser "you may let script from these specific origins read my responses". It is a controlled *relaxation* of a protection, not a protection in itself.

That framing explains why CORS is a security topic. Configured correctly, it lets your own frontend use your API and nobody else's page read your users' data through their browsers. Configured carelessly, especially by echoing any origin back while allowing credentials, it hands every website on the internet the ability to read your logged-in users' private data. The general mechanics of CORS are covered in [[c4-cors]]; this lesson focuses on the security model and the mistakes that matter.

## Before you start

- **Origins and the same-origin policy** — origin is scheme + host + port. See [[c4-uri-url-origin]] and [[c4-same-origin-policy]].
- **Basic CORS headers** — what `Access-Control-Allow-Origin` does. See [[c4-cors]] and [[c4-cors-simple-preflight]].
- **Cookies and CSRF** — how browsers attach cookies, and why CORS is not a CSRF defence. See [[c4-cookies]] and [[c9-csrf]].

## The intuition

Think of a hotel where guests (browser tabs) can ask the front desk (the browser) to fetch documents from other companies. The front desk sends anyone's request, but before handing a document to a guest it checks a note attached by the company: "may be given to guests from room 412". If the note does not name the guest's room, the document goes in the shredder.

Three things follow, and they map exactly onto CORS. The company received and processed the request either way; the check happens on the way *back*. The rule protects guests from each other inside the hotel, but someone outside the hotel can phone the company directly and get the document with no note at all. And a company that writes "give this to whichever room asked" has effectively written no rule.

## CORS Is Browser Enforcement, Not a Firewall {#c9-cors-not-firewall}

CORS is a set of rules **enforced by web browsers**, on behalf of users, about which cross-origin responses page scripts may read. The server only *declares* a policy through response headers; the browser decides whether to expose the response to JavaScript. Any client that is not a browser, such as `curl`, Postman, a Python script, a mobile app's HTTP library or another backend, ignores CORS completely. So CORS cannot keep anyone away from your API.

### What happens on a simple request

For a cross-origin GET from `https://app.example.com`, the browser adds an `Origin` header and sends the request:

```http
GET /api/profile HTTP/1.1
Host: api.example.com
Origin: https://app.example.com
Cookie: SESSION=abc
```

The server runs its controller, produces the response, and includes (or omits) CORS headers:

```http
HTTP/1.1 200 OK
Content-Type: application/json
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Credentials: true
Vary: Origin

{"email":"alice@example.com"}
```

The browser compares `Access-Control-Allow-Origin` with the requesting page's origin. If they match, the script gets the response; if not, the script gets a network error and the console shows a CORS message. Either way, the server already did the work. For a request with side effects, the side effect has already happened, which is exactly why CORS does not prevent CSRF.

### What CORS does and does not protect

| Question | Answer |
|---|---|
| Does CORS stop an attacker calling the API with `curl`? | No. Non-browser clients ignore it |
| Does CORS stop a cross-site form POST from executing? | No. The request is sent and processed; only reading is blocked |
| Does CORS stop another website reading responses meant for a logged-in user? | Yes, if configured correctly. This is its real job |
| Does CORS authenticate callers? | No. Authentication and authorization are separate |
| Does a missing CORS header make the server reject the request? | No. The server never sees CORS as a rule; it just sends headers |

The practical consequences are that every endpoint still needs authentication and authorization ([[c9-session-vs-token-auth]]) and rate limiting, regardless of CORS. An API that is "only for our frontend" is reachable by anyone who copies the request from the browser's network tab. And IP allowlisting, API gateways and network firewalls are the tools for limiting who can *reach* a service; CORS is not one of them.

> [!MISTAKE] "CORS protects our API from attackers"
> CORS protects your *users* from other websites reading their data through their own browsers. It does nothing to stop an attacker who sends requests directly. Never treat a restrictive CORS policy as access control.

## Preflight OPTIONS Requests {#c9-cors-preflight}

A **preflight** is an automatic `OPTIONS` request the browser sends *before* certain cross-origin requests, to ask the server whether the real request is allowed. If the server's answer does not permit it, the browser never sends the real request. Preflight exists to protect servers written before CORS, which assumed that browsers could only send the kinds of cross-origin requests HTML forms can send.

### Which requests need one

A request skips preflight (a **simple request**, called a "CORS-safelisted" request in the Fetch standard) only if all of these hold:

- The method is `GET`, `HEAD` or `POST`.
- It sets only CORS-safelisted headers (such as `Accept`, `Accept-Language`, `Content-Language`, and `Content-Type` with a restricted value).
- Any `Content-Type` is `application/x-www-form-urlencoded`, `multipart/form-data` or `text/plain`.

Anything else is preflighted: `PUT`, `PATCH` and `DELETE`; an `Authorization` header; any custom header such as `X-Requested-With`; and, very commonly, `Content-Type: application/json`. The rule mirrors what an HTML `<form>` could always do. Servers have always had to cope with form posts from anywhere, so those need no extra permission; anything a form could *not* send must be approved first.

### The exchange

```mermaid title="Preflight before a JSON PUT with a bearer token"
sequenceDiagram
  participant B as Browser (app.example.com)
  participant A as api.example.com
  B->>A: OPTIONS /api/orders/7
  Note right of B: Origin, Access-Control-Request-Method PUT, Access-Control-Request-Headers authorization, content-type
  A-->>B: 204 with Allow-Origin, Allow-Methods, Allow-Headers, Max-Age
  B->>A: PUT /api/orders/7 (Authorization, JSON body)
  A-->>B: 200 with Access-Control-Allow-Origin
```

The preflight request carries the `Origin`, the method the page wants (`Access-Control-Request-Method`) and the non-safelisted headers it wants to send (`Access-Control-Request-Headers`). A permissive answer looks like this:

```http
HTTP/1.1 204 No Content
Access-Control-Allow-Origin: https://app.example.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: authorization, content-type
Access-Control-Max-Age: 3600
Vary: Origin, Access-Control-Request-Method, Access-Control-Request-Headers
```

`Access-Control-Max-Age` lets the browser cache the answer so it does not preflight every call. Browsers cap it: Chromium-based browsers at 7,200 seconds (two hours), Firefox at 86,400 seconds (24 hours). Note that the actual response (the `200` to the PUT) must *also* carry `Access-Control-Allow-Origin`; passing the preflight only permits sending.

### Security relevance

Preflight is one reason a JSON API that requires `Content-Type: application/json` and checks it is harder to attack with CSRF: a cross-site page cannot send that content type without a preflight the server would refuse. That is a useful side effect, but it is not a CSRF defence to rely on, because a lenient JSON parser that also accepts `text/plain` bodies, or a misconfigured CORS policy, removes it.

The most common preflight *bug* is functional rather than a vulnerability. Preflight requests carry no cookies and no `Authorization` header, so if the security layer requires authentication on `OPTIONS`, preflight fails with 401 or 403 and the browser reports a CORS error. In Spring Security, enabling `http.cors(...)` places `CorsFilter` early in the chain so preflights are answered before authentication is checked. Writing your own "permit all OPTIONS" rule is a worse fix, because it can expose any `OPTIONS` handler without the CORS checks.

## Dynamic Origin Validation {#c9-cors-dynamic-origin}

`Access-Control-Allow-Origin` accepts exactly one origin (or `*`); it cannot list several. When an API serves more than one frontend, such as an app, an admin console and staging environments, the server must look at the request's `Origin` header, decide whether it is allowed, and if so echo that origin back. This is **dynamic origin validation**, and the decision logic is where most serious CORS vulnerabilities live.

### The broken versions

The worst version echoes any `Origin` back. It feels harmless ("it makes the CORS errors go away"), but with credentials allowed it means every website can read every logged-in user's data. The next-worst versions validate with string operations that attackers can satisfy by registering a domain. The program below compares common checks against a set of probe origins.

```java title="Origins.java"
import java.net.URI;
import java.util.List;
import java.util.Set;

public class Origins {
    static final Set<String> ALLOWED = Set.of(
            "https://app.example.com", "https://admin.example.com");

    // Broken: substring and suffix checks are easy to satisfy with an attacker's domain.
    static boolean naiveContains(String origin) {
        return origin.contains("example.com");
    }

    static boolean naiveSuffix(String origin) {
        return origin.endsWith("example.com");
    }

    // Correct: exact match against a fixed set of full origins (scheme + host + port).
    static boolean exact(String origin) {
        return origin != null && ALLOWED.contains(origin);
    }

    // Correct pattern for "any subdomain over HTTPS": parse, then compare host labels.
    static boolean subdomainOf(String origin, String parent) {
        try {
            URI uri = new URI(origin);
            String host = uri.getHost();
            return "https".equals(uri.getScheme()) && host != null
                    && (host.equals(parent) || host.endsWith("." + parent));
        } catch (Exception e) {
            return false;
        }
    }

    public static void main(String[] args) {
        List<String> probes = List.of(
                "https://app.example.com",
                "https://example.com.evil.net",
                "https://evilexample.com",
                "http://app.example.com",
                "null");
        System.out.printf("%-30s %-9s %-7s %-6s %s%n",
                "Origin", "contains", "suffix", "exact", "subdomain");
        for (String o : probes) {
            System.out.printf("%-30s %-9s %-7s %-6s %s%n", o, naiveContains(o),
                    naiveSuffix(o), exact(o), subdomainOf(o, "example.com"));
        }
    }
}
```

```output
Origin                         contains  suffix  exact  subdomain
https://app.example.com        true      true    true   true
https://example.com.evil.net   true      false   false  false
https://evilexample.com        true      true    false  false
http://app.example.com         true      true    false  false
null                           false     false   false  false
```

Read the table row by row. `contains` accepts `example.com.evil.net`, a domain the attacker owns, because the trusted name appears inside it. `endsWith("example.com")` rejects that but accepts `evilexample.com`, which anyone can register, because the check does not require a dot before the trusted name. Both accept plain `http://`, which means a network attacker who can inject into an unencrypted page (on public Wi-Fi, for example) gets the same trust as your HTTPS app. The exact-set check rejects everything except the two configured origins. The subdomain check parses the origin, requires HTTPS, and requires the host to equal the parent or end with `"." + parent`, which is the correct way to express "any subdomain".

Regular expressions fail in the same ways when written loosely: `https://.*\.example\.com` without anchors matches `https://x.example.com.evil.net`, and an unescaped dot in `example.com` matches `exampleXcom`. If you use a regex, anchor both ends and escape dots.

### The `null` origin

Browsers send `Origin: null` from sandboxed iframes, `file:` pages, some redirects and data URLs. Developers sometimes add `null` to the allowlist to make local testing work. Any attacker can produce a `null` origin by putting their page in a sandboxed iframe, so allowlisting `null` is equivalent to allowlisting everyone. Never allow it.

### Two more rules

**Allowing a subdomain wildcard trusts every subdomain.** If `*.example.com` is allowed with credentials, then an XSS bug or a dangling DNS record (subdomain takeover) on `old-campaign.example.com` gives the attacker a trusted origin. Prefer an explicit list of the frontends that really exist.

**Send `Vary: Origin`.** When the `Access-Control-Allow-Origin` value depends on the request, a shared cache (CDN or proxy) must not reuse one origin's response for another. Without `Vary: Origin`, a cache might store a response labelled for `app.example.com` and serve it to everyone, or store a response with no CORS header and break the app. Spring's CORS support adds `Vary` headers automatically.

## Access-Control-Allow-Credentials {#c9-cors-credentials}

`Access-Control-Allow-Credentials: true` is the response header that tells the browser it may expose a response to script **even though the request carried credentials**: cookies, HTTP authentication, or client certificates. By default, cross-origin `fetch` does not send cookies at all, and if the page asks it to (`credentials: 'include'`, or `withCredentials = true` on `XMLHttpRequest`), the browser only lets the script read the response when the server opts in with this header.

### Two sides that must agree

```js title="app.example.com (browser code, not runnable here)"
const res = await fetch('https://api.example.com/api/profile', {
  credentials: 'include', // send cookies for api.example.com
});
console.log(await res.json());
```

For this to work, the response must contain both `Access-Control-Allow-Origin: https://app.example.com` (the exact origin, not `*`) and `Access-Control-Allow-Credentials: true`. If either is missing, the request is still sent with cookies and still processed, but the script gets a network error instead of the body. This snippet needs a real browser and two servers, so it was not run here; the behaviour described follows the Fetch standard. Whether cookies are actually attached also depends on the cookie's own `SameSite` setting: a cross-site request carries only `SameSite=None; Secure` cookies (see [[c9-csrf-samesite]]). When the API is a different subdomain of the same registrable domain, such as `app.example.com` calling `api.example.com`, the request is cross-origin but same-site, so `Lax` cookies are sent.

### Why this header raises the stakes

Without credentials, a CORS-readable response is whatever the server gives an anonymous caller, which the attacker could fetch directly with `curl` anyway. Exposing it to another origin leaks nothing new. With credentials, the response is personalised: it is the *victim's* profile, messages or account balance, fetched with the *victim's* cookies from the *victim's* browser. An attacker cannot get that with `curl`, because they do not have the cookie. So a mistake in origin validation only becomes a serious data leak when credentials are allowed. The combination "reflect any origin" plus `Allow-Credentials: true` is the textbook CORS vulnerability:

```mermaid title="Reflected origin with credentials"
sequenceDiagram
  participant V as Victim browser
  participant E as evil.example
  participant A as api.example.com
  V->>E: Visit attacker page
  E-->>V: Script: fetch api with credentials include
  V->>A: GET /api/profile (Origin evil.example, Cookie SESSION=abc)
  A-->>V: Allow-Origin evil.example, Allow-Credentials true, private JSON
  V->>E: Script posts the JSON to the attacker
```

### Using it safely

Only send `Allow-Credentials: true` if the API genuinely needs cookie authentication from a cross-origin frontend. A bearer-token API does not need it at all: the token is added explicitly as a header, which needs only `Authorization` in `Access-Control-Allow-Headers`. When credentials are needed, pair them with an exact allowlist. Often the cleanest answer is to avoid cross-origin calls altogether by serving the frontend and API from the same origin through a reverse proxy, or a backend-for-frontend ([[c9-bff-cookie-session]]), so CORS never comes into play.

## Wildcard Origin + Credentials Trap {#c9-cors-wildcard-trap}

The **wildcard-plus-credentials trap** is the attempt to combine `Access-Control-Allow-Origin: *` with `Access-Control-Allow-Credentials: true`, and the dangerous workaround developers reach for when it does not work. Browsers refuse that combination outright: per the Fetch standard, if the request is credentialed and the allowed origin is `*`, the CORS check fails. So "allow everyone, with cookies" is not merely discouraged; it does not function.

### How the trap springs

The sequence is predictable. A developer enables `*` to fix CORS errors in development. Later the frontend starts sending cookies, the browser rejects responses again, and the error message says the wildcard cannot be used when credentials mode is `include`. The quickest code change that makes the error go away is to reflect the request's `Origin` header into `Access-Control-Allow-Origin`. That satisfies the browser and recreates exactly the "allow everyone, with cookies" policy that the browser rule exists to prevent, now in a form browsers accept.

With credentials, the other wildcard values are also not wildcards: `Access-Control-Allow-Headers: *`, `Access-Control-Allow-Methods: *` and `Access-Control-Expose-Headers: *` are treated as the literal header or method name `*` for credentialed requests. Applications that rely on them see confusing failures once credentials are added.

### Spring's guard rail

Spring Framework enforces the rule at configuration time. A `CorsConfiguration` with `allowCredentials(true)` and `allowedOrigins` containing `"*"` throws an `IllegalArgumentException` when a request is processed, with a message that points to `allowedOriginPatterns`. Patterns such as `"*"` in `allowedOriginPatterns` *are* accepted with credentials, because Spring then echoes the matched origin rather than sending `*`. That is the reflected-origin vulnerability with an official-looking API, so `allowedOriginPatterns("*")` together with `allowCredentials(true)` should never appear in production code.

A safe Spring Security configuration (Spring Boot 3 / Spring Security 6) looks like this:

```java title="CorsConfig.java"
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class CorsConfig {

    // e.g. app.cors.origins=https://app.example.com,https://admin.example.com
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.origins}") List<String> origins) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(origins);                 // exact origins, no patterns
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cfg.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        cfg.setAllowCredentials(true);                  // cookie-authenticated SPA
        cfg.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }

    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http.cors(Customizer.withDefaults())            // uses the bean above, before auth
            .authorizeHttpRequests(a -> a.anyRequest().authenticated());
        return http.build();
    }
}
```

This needs a Spring Boot application with `spring-boot-starter-security`, so it does not run on this page. Origins come from configuration so each environment (local, staging, production) lists its own frontends explicitly; `http://localhost:5173` belongs in the local profile only. `Customizer.withDefaults()` makes Spring Security find the `CorsConfigurationSource` bean and place `CorsFilter` ahead of authentication, which keeps preflights working. Because this SPA uses cookies, it sends the CSRF token in `X-XSRF-TOKEN`, which is why that header is allowed; CORS and CSRF protection work together here rather than replacing each other. Annotations such as `@CrossOrigin` and `WebMvcConfigurer.addCorsMappings` are also available ([[c6-cors-mvc]]), but with Spring Security in the application, a single `CorsConfigurationSource` is easier to audit.

> [!WARNING] Public data is the one place for `*`
> `Access-Control-Allow-Origin: *` without credentials is fine for genuinely public, unauthenticated resources such as public datasets, fonts or open APIs, because anyone could fetch them directly anyway. The danger starts the moment responses depend on who is logged in.

## In real systems

Production APIs serving browser apps keep a short, explicit origin list per environment, held in configuration and reviewed like any other access policy. Many teams avoid CORS entirely by putting the SPA and API behind one domain with path routing (`/` to static files, `/api` to the backend) at a reverse proxy or CDN, which also removes preflight latency. Public APIs that use bearer tokens often return `*` without credentials, which is safe because no ambient credential is involved. Security reviews and scanners check for the high-impact patterns: reflected `Origin` with `Allow-Credentials: true`, `null` in the allowlist, loose suffix or regex matching, HTTP origins trusted by HTTPS APIs, and missing `Vary: Origin` behind caches.

## Trade-offs and alternatives

| Option | Security | Cost |
|---|---|---|
| Same origin via reverse proxy or BFF | No CORS surface at all | Routing setup; frontend and API deploy behind one host |
| Exact origin allowlist with credentials | Safe if the list is accurate | Must maintain per environment |
| Bearer tokens, no credentials, explicit origins | No ambient credentials to abuse | Tokens readable by JS, so XSS matters more |
| `*` without credentials | Safe only for public data | Not usable for logged-in responses |
| Subdomain patterns | Trusts every subdomain, including forgotten ones | Convenient for many preview environments |
| Reflect any origin | Unsafe with credentials | None; avoid |

## Common mistakes

- **Treating CORS as access control.** Attackers use `curl`. Fix: authenticate and authorize every request.
- **Reflecting `Origin` to silence errors.** With credentials it lets any site read user data. Fix: exact allowlist.
- **`contains`, `endsWith` or unanchored regex checks.** Attacker-registered domains pass. Fix: exact set, or parsed host plus `"." + parent`.
- **Allowlisting `null` or `http://` origins.** Sandboxed iframes and network attackers gain trust. Fix: HTTPS origins only.
- **`allowedOriginPatterns("*")` with `allowCredentials(true)`.** Spring's guard rail bypassed. Fix: list origins.
- **Requiring authentication on preflight.** Preflights carry no credentials and fail. Fix: `http.cors(...)` so `CorsFilter` runs first.
- **Assuming CORS stops CSRF.** Requests are still sent. Fix: CSRF tokens and SameSite.

## Interview perspective

**"Why does my API work in curl but not in the browser?"** Because the browser enforces CORS on reading responses; curl does not. Strong answers add that this proves CORS is not server-side protection.

**"What triggers a preflight?"** Non-simple methods, non-safelisted headers such as `Authorization`, or a content type like `application/json`. Mention `Max-Age` caching and that preflights carry no credentials.

**"Why can't you use `*` with credentials, and what is the dangerous workaround?"** The browser rejects it; reflecting the `Origin` header satisfies the browser while allowing every site.

**Follow-ups:** "CORS vs CSRF?" (CORS controls reading, CSRF exploits sending). "Why `Vary: Origin`?" (caches). "Why not allow `null`?" (sandboxed iframes produce it).

## Practice

1. Extend `Origins.java` with a loosely written regex check, such as `origin.matches("https://.*example.com")`, and add probes that defeat it.
2. Write the exact request and response headers for a credentialed `PATCH` with a JSON body from `https://app.example.com`, including the preflight.
3. Audit a project's CORS configuration: list every allowed origin and decide whether each one should be there in production.

```quiz
Q: An API returns Access-Control-Allow-Origin equal to whatever Origin header it receives, plus Access-Control-Allow-Credentials: true. What can an attacker do?
- [ ] Nothing, because CORS blocks attackers
- [ ] Call the API from curl, which they could not do before
- [x] Host a page that reads logged-in visitors' private API responses using their cookies
- [ ] Bypass the same-origin policy only for anonymous endpoints
> Reflecting any origin with credentials tells the browser that every site may read credentialed responses. A visitor's browser sends their cookies and gives the attacker's script the private data. curl access was always possible and never involved CORS.
```

```quiz
Q: Which origin check correctly allows only HTTPS subdomains of example.com?
- [ ] origin.contains("example.com")
- [ ] origin.endsWith("example.com")
- [x] Parse the URI, require scheme https, and require host equals example.com or ends with ".example.com"
- [ ] Allow any origin whose host contains a dot followed by example
> contains accepts example.com.evil.net, and endsWith without a dot accepts evilexample.com; both accept http. Parsing and comparing the host with a leading dot matches only real subdomains.
```

```quiz
Q: Why does a cross-origin PUT with a JSON body cause the browser to send an OPTIONS request first?
- [ ] Because PUT requests are always blocked by the same-origin policy
- [x] PUT and application/json are not something an HTML form could send, so the browser asks the server's permission first
- [ ] The server requires OPTIONS to establish a session
- [ ] OPTIONS carries the user's cookies so the server can authenticate the PUT
> Preflight protects servers that assumed only form-like requests could come cross-origin. Requests a form could send skip it; others need explicit approval. Preflights carry no cookies or Authorization header.
```

## Quick revision {#quick-revision}

- CORS lets servers relax the same-origin policy for reading responses; browsers enforce it, non-browser clients ignore it.
- CORS is not access control and not a CSRF defence: requests are sent and processed; only reading is blocked.
- Simple requests: GET/HEAD/POST, safelisted headers, form-like content types. Everything else (PUT, DELETE, `Authorization`, `application/json`) is preflighted.
- Preflight: `OPTIONS` with `Origin`, `Access-Control-Request-Method`, `-Headers`; answer with `Allow-Origin`, `Allow-Methods`, `Allow-Headers`, `Max-Age` (capped by browsers). Preflights carry no credentials.
- Dynamic origins: exact allowlist; never `contains`/`endsWith`/unanchored regex; never `null`; HTTPS only; send `Vary: Origin`.
- `Allow-Credentials: true` + exact origin lets script read cookie-authenticated responses; this is what makes origin mistakes leak user data.
- `*` with credentials is rejected by browsers; reflecting `Origin` to work around it is the classic vulnerability. Header/method `*` is literal with credentials.
- Spring: `allowedOrigins("*")` + `allowCredentials(true)` throws; `allowedOriginPatterns("*")` bypasses that guard. Use `CorsConfigurationSource` + `http.cors(...)`.
- Same-origin reverse proxy or BFF avoids CORS entirely.

## Key takeaways {#key-takeaways}

- CORS protects users from other websites reading their data through their browsers; it does not protect your API from anyone.
- Preflight asks permission for requests a form could not send, and must be answered before authentication.
- Origin validation must be exact; string tricks and `null` turn an allowlist into an open door.
- Credentials are what make CORS mistakes dangerous, because responses become personal data an attacker cannot otherwise get.
- Never reflect arbitrary origins; list your real frontends per environment, or serve everything from one origin.
