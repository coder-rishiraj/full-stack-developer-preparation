---
summary: CORS is configured on the server, and small mistakes there either block your own frontend or let every website read your users' data. You will learn how to build an origin allowlist, answer preflights correctly, and configure CORS in plain Node, Express, Spring Boot and nginx.
difficulty: intermediate
minutes: 40
objectives:
  - Implement an origin allowlist that echoes only trusted origins and sets Vary Origin
  - Handle OPTIONS preflights before authentication and routing
  - Configure CORS in Express, Spring Boot 3 and nginx, including on error responses
  - Debug a server CORS configuration with curl without a browser
  - Explain why reflecting arbitrary origins with credentials is a vulnerability
---

## Introduction

The browser enforces CORS, but it only enforces what the server tells it. Every CORS fix therefore lands on the server (or on whatever sits in front of it: a gateway, CDN or reverse proxy). This lesson is about writing that configuration well. It assumes you know the request and response headers from [[b3-cors]]; here the question is how to produce them correctly for every request your API receives.

A good server configuration has to do five things: decide whether the request's `Origin` is trusted, echo it back (never a guess), answer preflights quickly and before authentication, include CORS headers on *every* response including errors, and tell caches that the answer depends on the origin. Getting any one wrong produces either confusing browser errors or a security hole.

## Before you start

- **CORS headers, preflight and credentials** — [[b3-cors]], especially the sections on preflight, headers and credentials.
- **Origins** — scheme, host and port must match exactly. See [[b3-origin-definition]].
- **Basic Node.js HTTP servers** — `http.createServer`, request and response objects.

## The intuition

Think of the server's CORS code as a bouncer with a printed guest list. When someone arrives, the bouncer reads their name (the `Origin` header), looks for it on the list, and if it is there writes that *exact* name on the wristband (`Access-Control-Allow-Origin`). The bouncer never writes "whoever is at the door" on the wristband, and never accepts names that merely look similar. For a guest who just wants to ask a question at the door (a preflight), the bouncer answers right there without checking their ticket — tickets are checked inside, by authentication.

## Building the allowlist

The core logic is small. Read `Origin`, check it against a set of exact strings, and if it matches, echo it:

```js title="cors-server.mjs"
import http from 'node:http';

const ALLOWED_ORIGINS = new Set(['https://app.example.com', 'http://localhost:5173']);

function applyCors(req, res) {
  const origin = req.headers.origin;
  // Tell caches that the response differs per Origin, even when we refuse it.
  res.setHeader('Vary', 'Origin');
  if (!origin || !ALLOWED_ORIGINS.has(origin)) return false;
  res.setHeader('Access-Control-Allow-Origin', origin);
  res.setHeader('Access-Control-Allow-Credentials', 'true');
  res.setHeader('Access-Control-Expose-Headers', 'X-Request-Id');
  return true;
}

const server = http.createServer((req, res) => {
  const allowed = applyCors(req, res);
  if (req.method === 'OPTIONS' && req.headers['access-control-request-method']) {
    if (allowed) {
      res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE');
      res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
      res.setHeader('Access-Control-Max-Age', '600');
    }
    res.writeHead(204).end();
    return;
  }
  res.setHeader('X-Request-Id', 'req-42');
  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({ user: 'ada' }));
});

server.listen(0, async () => {
  const base = `http://localhost:${server.address().port}`;
  const show = (label, r) => console.log(label, r.status,
    'ACAO=' + r.headers.get('access-control-allow-origin'),
    'methods=' + r.headers.get('access-control-allow-methods'));

  show('preflight, allowed origin:', await fetch(`${base}/me`, {
    method: 'OPTIONS',
    headers: {
      Origin: 'https://app.example.com',
      'Access-Control-Request-Method': 'PUT',
      'Access-Control-Request-Headers': 'content-type',
    },
  }));
  show('preflight, unknown origin:', await fetch(`${base}/me`, {
    method: 'OPTIONS',
    headers: { Origin: 'https://evil.example', 'Access-Control-Request-Method': 'PUT' },
  }));
  const r = await fetch(`${base}/me`, { headers: { Origin: 'https://evil.example' } });
  show('GET, unknown origin:', r);
  console.log('body still sent:', await r.text());
  server.close();
});
```

```output
preflight, allowed origin: 204 ACAO=https://app.example.com methods=GET, POST, PUT, DELETE
preflight, unknown origin: 204 ACAO=null methods=null
GET, unknown origin: 200 ACAO=null methods=null
body still sent: {"user":"ada"}
```

This program starts a real server, so it runs in Node (verified with Node 22) but not in the in-page runner. It plays the client with Node's `fetch`, which does **not** enforce CORS; that is why the last line can read the body sent to `evil.example`. A browser would receive the same bytes and then refuse to hand them to the page because ACAO is missing. The output makes the central point of server-side CORS visible: the server does not *block* anything; it only decides which headers to send.

Walk through the design choices:

- **A `Set` of exact strings.** Origins are compared byte-for-byte by the browser, so compare them the same way. No `endsWith`, `includes` or unanchored regular expressions.
- **`Vary: Origin` on every response**, allowed or not, so a shared cache never serves a response built for one origin to another.
- **Preflight detection** uses `OPTIONS` *plus* `Access-Control-Request-Method`. A plain `OPTIONS` without that header is not a preflight and can go to the normal router.
- **Preflight answered early**, before any authentication, with `204`. Preflights never carry cookies or `Authorization`, so authenticating them always fails.
- **Refusal by omission.** For an unknown origin the server just leaves the CORS headers off. Returning `403` is also fine, but it adds nothing — the browser blocks either way.

If you need to allow many subdomains, parse instead of string matching:

```js title="origin-check.js"
function isAllowedOrigin(origin) {
  let url;
  try {
    url = new URL(origin);
  } catch {
    return false; // includes the literal "null"
  }
  return url.protocol === 'https:' &&
    (url.hostname === 'example.com' || url.hostname.endsWith('.example.com'));
}

for (const o of ['https://app.example.com', 'https://evilexample.com',
  'https://example.com.evil.net', 'http://app.example.com', 'null']) {
  console.log(o, isAllowedOrigin(o));
}
```

```output
https://app.example.com true
https://evilexample.com false
https://example.com.evil.net false
http://app.example.com false
null false
```

The leading dot in `'.example.com'` is what rejects `evilexample.com`; checking the parsed `hostname` instead of the raw string is what rejects `example.com.evil.net`. Only allow subdomain patterns if you control every subdomain — a forgotten subdomain pointing at a third-party host can be taken over, and then it is a trusted origin.

## Express

In Express, the `cors` npm package implements the same logic. Register it before routes and before authentication:

```js title="server.js"
import express from 'express';
import cors from 'cors';

const app = express();
const allowed = new Set(['https://app.example.com', 'https://admin.example.com']);

app.use(cors({
  origin(origin, callback) {
    // No Origin header: same-origin or non-browser client; CORS does not apply.
    callback(null, !origin || allowed.has(origin));
  },
  credentials: true,
  methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'],
  allowedHeaders: ['Content-Type', 'Authorization'],
  exposedHeaders: ['X-Request-Id'],
  maxAge: 600,
}));

app.use(authenticate); // runs after cors, so preflights are already answered
```

This fragment needs the `express` and `cors` packages and an `authenticate` middleware from your app, so it is not run here. With a function for `origin`, the package echoes the request origin when the callback returns `true` and adds `Vary: Origin` for you. Two package defaults are worth knowing: with no options, `cors()` sends `Access-Control-Allow-Origin: *`, which is fine for a public API but not for one with sessions; and `origin: true` reflects *any* origin, which combined with `credentials: true` is the classic vulnerability. If you omit `allowedHeaders`, the package reflects the preflight's `Access-Control-Request-Headers`, which is convenient but allows any header.

Error handlers registered with `app.use((err, req, res, next) => ...)` run after the `cors` middleware already set headers on `res`, so errors keep CORS headers — unless the error happens in a layer before Express, such as a load balancer.

## Spring Boot 3

In Spring MVC, global configuration goes in a `WebMvcConfigurer` bean. This class belongs in a Spring Boot 3 application (it has no `main`; Spring creates it):

```java title="CorsConfig.java"
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("https://app.example.com")
                .allowedMethods("GET", "POST", "PUT", "DELETE")
                .allowedHeaders("Content-Type", "Authorization")
                .exposedHeaders("X-Request-Id")
                .allowCredentials(true)
                .maxAge(600);
    }
}
```

Spring rejects `allowedOrigins("*")` together with `allowCredentials(true)` at startup; for patterns use `allowedOriginPatterns("https://*.example.com")`. Per-controller rules use `@CrossOrigin`. With **Spring Security**, its filter chain runs before Spring MVC, so an unauthenticated preflight would get `401` before the CORS mapping is consulted. Enabling `http.cors(Customizer.withDefaults())` in the `SecurityFilterChain` makes Spring Security process CORS (using a `CorsConfigurationSource` bean, or the MVC mappings) and let preflights through first.

## nginx and gateways

When nginx sits in front of the application, it can add the headers itself. Use a `map` to turn the allowlist into the echoed value, and `always` so headers are added to error responses too:

```nginx title="api.conf"
map $http_origin $cors_origin {
    default "";
    "https://app.example.com" $http_origin;
}

server {
    location /api/ {
        if ($request_method = OPTIONS) {
            add_header Access-Control-Allow-Origin $cors_origin always;
            add_header Access-Control-Allow-Credentials true always;
            add_header Access-Control-Allow-Methods "GET, POST, PUT, DELETE" always;
            add_header Access-Control-Allow-Headers "Content-Type, Authorization" always;
            add_header Access-Control-Max-Age 600 always;
            add_header Vary Origin always;
            return 204;
        }
        add_header Access-Control-Allow-Origin $cors_origin always;
        add_header Access-Control-Allow-Credentials true always;
        add_header Vary Origin always;
        proxy_pass http://backend;
    }
}
```

nginx does not send a header whose value is empty, so unknown origins get no ACAO. Without `always`, `add_header` applies only to success and redirect statuses, and every `4xx`/`5xx` turns into a misleading CORS error in the browser. Note that `add_header` directives in an inner block replace — not extend — those from outer blocks, which is why the `if` block repeats them.

**Configure CORS in exactly one layer.** If both nginx and the application add `Access-Control-Allow-Origin`, the response carries two values and the browser rejects it with "The 'Access-Control-Allow-Origin' header contains multiple values". The same happens with API gateways and CDNs that have their own CORS settings.

## Testing without a browser

curl lets you see exactly what the server sends:

```bash
# Preflight as the browser would send it
curl -i -X OPTIONS https://api.example.com/api/users \
  -H 'Origin: https://app.example.com' \
  -H 'Access-Control-Request-Method: DELETE' \
  -H 'Access-Control-Request-Headers: authorization'

# Actual request from an origin that should be refused
curl -i https://api.example.com/api/users -H 'Origin: https://evil.example'
```

Check that the first response is `2xx` with the echoed origin and the method and header listed, and that the second carries no `Access-Control-Allow-Origin`. A good automated test does the same with your framework's test client.

## Common mistakes

- **Reflecting the request origin unconditionally with credentials.** Any site can then read logged-in users' data. Always check an allowlist.
- **Partial string matching** (`endsWith('example.com')`, an unescaped `.` in a regex). Parse the URL and compare hostnames, or use exact strings.
- **Allowing `null`.** Sandboxed iframes let any attacker send `Origin: null`.
- **Auth before CORS**, so preflights get `401`.
- **CORS headers missing on errors**, or set in two layers at once.
- **Leaving development origins in production**, such as `http://localhost:3000`. Any process on a user's machine can serve that origin. Load the allowlist from environment-specific configuration.
- **Forgetting `Vary: Origin`** behind a CDN.

## Interview perspective

Interviewers ask "how would you configure CORS for an API used by our web app and admin app?" A strong answer names an explicit allowlist from configuration, echoing the matched origin with `Vary: Origin`, handling `OPTIONS` before authentication, `Allow-Credentials` only if cookies are used, a `Max-Age` to cut preflights, and headers on error responses. Follow-ups: "why not `origin: true`?" (reflection plus credentials exposes user data), and "where should CORS live if there is a gateway?" (one layer only). Bonus: saying a same-origin route would remove the need entirely.

```quiz
Q: An Express API uses `cors({ origin: true, credentials: true })`. What is the risk?
- [ ] Preflights will fail
- [ ] Browsers reject the configuration because it uses a wildcard
- [x] Any website can make credentialed requests and read the logged-in user's responses
- [ ] None; the browser still checks SameSite
> `origin: true` echoes whatever `Origin` arrives, so the browser's exact-match check always passes, and credentials are allowed. SameSite may block cross-site cookies in some cases, but same-site origins and browsers' differing defaults make that no defence.
```

```quiz
Q: Every 500 error from your API appears in the browser as a CORS error. The likely cause?
- [ ] The preflight cache expired
- [x] The error path returns a response without `Access-Control-Allow-Origin`
- [ ] The client used `mode: 'cors'`
- [ ] The server sent `Vary: Origin`
> If the layer producing errors (nginx without `always`, a gateway, a crash before middleware) omits CORS headers, the browser cannot expose the response and reports a CORS failure. The network panel still shows the real 500.
```

## Practice

1. Extend `cors-server.mjs` so preflights for a method not in the allowed list get no `Access-Control-Allow-Methods` header, and test it with a `PATCH` preflight.
2. Write a unit test for `isAllowedOrigin` that covers ports (`https://app.example.com:8443`). Decide whether it should be allowed and justify it.
3. Move the allowlist into an environment variable and make the server refuse to start if it contains `*` while credentials are enabled.

## Quick revision {#quick-revision}

- Server decides CORS headers; it does not block requests. Browser enforces.
- Exact-string allowlist, echo the matched origin, always send `Vary: Origin`; never allow `null`.
- Preflight = `OPTIONS` + `Access-Control-Request-Method`; answer `204` before auth.
- Express `cors`: default is `*`; `origin: true` reflects anything; use a function or array.
- Spring: `addCorsMappings` or `@CrossOrigin`; `allowedOriginPatterns` for wildcards; `http.cors()` with Spring Security.
- nginx: `map` for allowlist, `add_header ... always` for error responses.
- One layer only, or you get "multiple values" errors.
- Verify with curl sending `Origin` and preflight headers.

## Key takeaways {#key-takeaways}

- CORS configuration is a security control on the server, so treat the allowlist like any other access rule.
- Echo only origins you checked exactly, and mark responses with `Vary: Origin`.
- Preflights must succeed without credentials, so CORS handling runs before authentication.
- Every response, including errors, needs the headers, and only one layer should add them.
- curl with a forged `Origin` shows what the browser will see, without guessing.
