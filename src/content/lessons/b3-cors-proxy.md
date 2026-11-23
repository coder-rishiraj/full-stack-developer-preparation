---
summary: A development proxy makes the browser think your app and API share one origin, so CORS never comes up while you code. You will learn how the dev-server proxy in Vite and webpack works, how to configure it, how it differs from production setups, and why public "CORS proxies" are risky.
difficulty: intermediate
minutes: 30
objectives:
  - Explain why a same-origin proxy removes the need for CORS
  - Configure a Vite dev-server proxy with path rewriting and changeOrigin
  - Trace a request through a dev proxy and predict the headers the API receives
  - Compare dev proxies with production reverse proxies and Backend-for-Frontend setups
  - Identify the security risks of public CORS proxy services
---

## Introduction

In development your frontend usually runs on a dev server such as `http://localhost:5173` and your API on `http://localhost:8080`. Different ports mean different origins, so every API call is cross-origin and you hit the CORS errors from [[b3-cors]] before writing a single feature. You could add CORS configuration to the API for `localhost:5173` — but that configuration then risks leaking into production, and it does not match how production is deployed if production serves the app and API from one domain.

The common answer is a **proxy**: the dev server itself accepts requests like `/api/users` on its own origin and forwards them to the API. The browser only ever talks to `localhost:5173`, so there is nothing cross-origin to check. CORS is a browser rule; server-to-server traffic is not subject to it at all.

## Before you start

- **CORS and the Same-Origin Policy** — why the browser blocks cross-origin reads. See [[b3-cors]] and [[b3-same-origin]].
- **Server-side CORS configuration** — the alternative to a proxy. See [[b3-cors-server-config]].
- **Relative URLs in `fetch`** — `fetch('/api/users')` resolves against the page's origin. See [[b3-fetch]].

## The intuition

A proxy is a forwarding address. Instead of writing to a company in another building (another origin), you hand your letter to the front desk of your own building, which walks it over and brings back the reply. From your point of view, every letter went to your own building. The browser's Same-Origin Policy only looks at where *the browser* sent the request, so it is satisfied.

The analogy hides one thing: the front desk can rewrite the envelope. A proxy can change the path, the `Host` header and cookies on the way through, and those rewrites are where most proxy bugs come from.

## How a dev proxy works

The program below builds both halves with Node's `http` module: an API that knows nothing about CORS, and a dev server that serves the app and forwards anything under `/api/` to the API, stripping the prefix.

```js title="dev-proxy.mjs"
import http from 'node:http';

// The real API: knows nothing about CORS.
const api = http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify({ path: req.url, host: req.headers.host }));
});

// The dev server: serves the app and forwards /api/* to the API, same origin for the page.
function startDevServer(apiPort) {
  return http.createServer((req, res) => {
    if (!req.url.startsWith('/api/')) {
      res.writeHead(200, { 'Content-Type': 'text/html' }).end('<h1>app</h1>');
      return;
    }
    const upstream = http.request({
      host: 'localhost',
      port: apiPort,
      method: req.method,
      path: req.url.replace(/^\/api/, ''), // /api/users -> /users
      headers: { ...req.headers, host: `localhost:${apiPort}` },
    }, (up) => {
      res.writeHead(up.statusCode, up.headers);
      up.pipe(res);
    });
    upstream.on('error', () => res.writeHead(502).end('upstream unavailable'));
    req.pipe(upstream);
  });
}

api.listen(0, () => {
  const apiPort = api.address().port;
  const dev = startDevServer(apiPort).listen(0, async () => {
    const devPort = dev.address().port;
    const res = await fetch(`http://localhost:${devPort}/api/users?page=2`);
    const body = await res.json();
    console.log(res.status, body.path, body.host === `localhost:${apiPort}`);
    dev.close();
    api.close();
  });
});
```

```output
200 /users?page=2 true
```

This starts two servers, so it runs in Node (verified with Node 22) but not in the in-page runner. Follow one request. The client asks the dev server for `/api/users?page=2`. The dev server sees the `/api/` prefix, opens a new HTTP request to the API with the path rewritten to `/users?page=2` and the `Host` header set to the API's address, and pipes the API's status, headers and body back. The output confirms the API saw the rewritten path and its own host. The client never contacted the API's port, so in a browser no CORS check would run.

Three details carry over to every real proxy:

- **Path rewriting** decides whether the API sees `/api/users` or `/users`. Get it wrong and every call is a `404`.
- **The `Host` header.** By default many proxies forward the browser's `Host: localhost:5173`. Servers that route by host name (virtual hosts, cloud load balancers, some frameworks) then reject or misroute the request. Rewriting it is what Vite and http-proxy call `changeOrigin`.
- **Errors.** When the API is down, the proxy must answer something (`502 Bad Gateway`) rather than hang.

## Configuring Vite and webpack

Vite has this built in. In `vite.config.ts`:

```ts title="vite.config.ts"
import { defineConfig } from 'vite';

export default defineConfig({
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true, // send Host: localhost:8080 instead of localhost:5173
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
    },
  },
});
```

This needs the `vite` package, so it is not runnable on this page. The frontend then calls `fetch('/api/users')` — a relative URL — and it works the same in development (proxied) and in production (wherever `/api` is routed). Hard-coding `http://localhost:8080` in the frontend code defeats the purpose.

webpack-dev-server has an equivalent `devServer.proxy` setting, and Create React App (now deprecated) accepted a `"proxy"` field in `package.json`. Both use the `http-proxy-middleware` package underneath. Remember that **dev-server proxies exist only while the dev server runs**: `vite build` produces static files, and the proxy configuration is not part of them.

Cookies need attention through a proxy. A cookie the API sets with `Domain=api.example.com` will not be stored for `localhost`; the `cookieDomainRewrite` option of the underlying `http-proxy` library (Vite passes its proxy options through to it) can rewrite it. Cookies set without a `Domain` attribute are stored for the dev server's host, which is usually what you want.

## Production: the same idea, done properly

The production version of a dev proxy is a **reverse proxy** or **Backend-for-Frontend (BFF)**: nginx, a CDN routing rule, Vercel or Netlify rewrites, or a small server owned by the frontend team, which serves the app and forwards `/api/*` to internal services. It gives production the benefits a dev proxy gives development: no CORS configuration, no preflight round trips, and first-party cookies that third-party cookie blocking does not touch. A BFF can also keep tokens server-side and give the browser only an HttpOnly session cookie.

The costs: one more network hop, one more component to run and scale, and the proxy must forward client IPs (`X-Forwarded-For`) and protect against being used to reach arbitrary internal hosts. A proxy should forward to a fixed list of upstreams, never to a URL taken from the request.

## Public CORS proxies

Services that fetch *any* URL and return it with `Access-Control-Allow-Origin: *` (for example a self-hosted cors-anywhere) are sometimes suggested to "fix" CORS when calling a third-party API from the browser. They are acceptable for a quick local experiment, and almost never for real use:

- **Every request and response passes through a stranger's server**, including API keys in query strings and headers. The operator can read or modify them.
- **They break on their own schedule.** Free public instances get rate-limited or shut down; the public cors-anywhere demo was restricted in 2021 because of abuse.
- **They hide the real fix.** If the third-party API does not support CORS, it usually means it is not meant to be called from browsers — often because it needs a secret key that must not ship to users. Call it from your own backend instead.

> [!WARNING] Do not ship a secret key to the browser
> If the only reason you need a CORS proxy is that the API requires a private key, the problem is not CORS. Move the call to your server, where the key stays secret.

## Common mistakes

- **Using absolute URLs in frontend code** (`http://localhost:8080/api`), so the proxy is bypassed and CORS returns.
- **Expecting the proxy in production.** After `vite build`, `/api` returns `404` from the static host until a production route exists.
- **Forgetting `changeOrigin`** with a host-routed backend, giving `404` or TLS errors through the proxy only.
- **Wrong rewrite**, so the API receives `/api/api/users` or `/users` when it expected the prefix.
- **An open proxy** that forwards to a URL from the query string, letting attackers reach internal services (Server-Side Request Forgery).

## Interview perspective

"How do you avoid CORS in development?" — explain that the dev server proxies `/api` so the browser sees one origin, mention `changeOrigin` and rewriting, and note that it disappears in the build. The stronger follow-up is production: a reverse proxy or BFF gives the same single-origin setup and removes CORS, preflights and third-party cookie problems, at the cost of an extra hop. Saying why public CORS proxies are unsafe shows you understand that CORS is browser-side only.

```quiz
Q: Why does a dev-server proxy make CORS errors disappear?
- [ ] It adds `Access-Control-Allow-Origin: *` to every response
- [x] The browser sends requests only to its own origin; the cross-origin hop happens server-to-server, where CORS does not apply
- [ ] It disables the browser's Same-Origin Policy in development
- [ ] It converts requests to simple requests
> The Same-Origin Policy is enforced by the browser on requests it makes. The proxy's request to the API is an ordinary server request, so no CORS check is involved. Some proxies also add headers, but that is not why it works.
```

```quiz
Q: Your app works with `npm run dev` but every `/api` call returns 404 after deploying the `vite build` output to a static host. Why?
- [ ] The API needs CORS headers in production
- [ ] `changeOrigin` must be false in production
- [x] The dev-server proxy is not part of the build; production needs its own routing for `/api`
- [ ] Relative URLs do not work in production
> `server.proxy` configures the development server only. A static host serves files and knows nothing about `/api` unless you add a rewrite, reverse proxy or BFF.
```

## Practice

1. Add a second rule to the Vite config that proxies `/auth` to `http://localhost:9000` without rewriting the path.
2. Modify `dev-proxy.mjs` to add an `X-Forwarded-Host` header with the original host, and print it from the API.
3. Write an nginx `location /api/` block that does in production what the Vite proxy does in development.

## Quick revision {#quick-revision}

- Proxy: browser calls own origin, server forwards to API; no CORS because server-to-server.
- Vite `server.proxy` with `target`, `changeOrigin` (rewrites `Host`), `rewrite` for paths.
- Use relative URLs like `/api/users` in frontend code.
- Dev proxies vanish after build; production needs a reverse proxy, CDN rewrite or BFF.
- Same-origin production setups avoid CORS, preflights and third-party cookie blocking.
- Public CORS proxies see your traffic and keys; call third-party APIs from your backend.
- Never forward to a URL taken from the request (SSRF).

## Key takeaways {#key-takeaways}

- CORS applies only to requests a browser makes across origins, so routing everything through the page's own origin removes it.
- A dev proxy is a development convenience; plan the production route for `/api` at the same time.
- `changeOrigin` and path rewriting are the settings that most often break proxied calls.
- A third-party API without CORS support usually wants to be called from a server, not through a public proxy.
