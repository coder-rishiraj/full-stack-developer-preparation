---
summary: The three-digit status code at the top of every HTTP response is the server's verdict on the request. You will learn the five classes, the codes a frontend engineer meets every week, how the browser itself reacts to them, and how to turn them into correct error handling and retry decisions in your own code.
difficulty: beginner
minutes: 45
objectives:
  - Explain what each status class (1xx–5xx) means and who is responsible for fixing the problem it reports
  - Distinguish closely related codes such as 200/201/204, 301/302/303/307/308, 401/403 and 502/503/504
  - Predict how the browser and fetch handle redirects and 304 responses without your code seeing them
  - Design client-side error handling that decides between showing an error, re-authenticating and retrying
---

## Introduction

Every HTTP response begins with a number. `200` means the request worked. `404` means the thing you asked for does not exist. `503` means the server is overwhelmed right now. That number is the **status code**, and it is the first thing any program — a browser, a CDN, a monitoring tool or your own `fetch` wrapper — looks at to decide what to do next.

A **status code** is a three-digit integer in the response's status line that states the result of the server's attempt to understand and satisfy the request. The first digit gives its **class**:

| Class | Meaning | Who usually acts |
|---|---|---|
| 1xx Informational | Interim response; the final one is still coming | The protocol layer |
| 2xx Success | The request was received, understood and accepted | Nobody — use the result |
| 3xx Redirection | Further action is needed, usually going to another URL | The browser, automatically |
| 4xx Client error | The request was wrong or not allowed | The client: change the request |
| 5xx Server error | The request may be fine; the server failed to handle it | The server operator; the client may retry |

The class matters more than the exact code. RFC 9110 requires a client that receives an unknown code to treat it as the `x00` of its class — an unrecognised `299` behaves like `200`, an unrecognised `450` like `400`. That rule is why new codes can be added without breaking old clients, and why your own handling should branch on class first.

Status codes matter in the frontend for two reasons. The browser reacts to many of them on its own — following redirects, reusing cached copies on `304`, prompting for credentials on some `401`s — and you need to know what it did. And your application code must translate the rest into user-visible behaviour: show the data, show "not found", send the user to log in, or try again later.

## Before you start

- **HTTP message structure** — where the status line sits in a response. See [[b3-http-response-structure]].
- **HTTP methods** — safe and idempotent methods, which decide what may be retried. See [[b3-http-methods]].
- **`fetch` and promises** — the examples check `response.status`. See [[b3-fetch]].

## The intuition

Think of submitting a form at a government office. "Here is your stamped document" is 2xx. "That desk moved; go to room 12" is 3xx. "Your form is incomplete", "You need ID", "You are not allowed this service" are 4xx — the clerk is fine; you need to change something. "Our system is down, come back later" is 5xx — your form may be perfect; the office failed. Each kind of answer implies a different next action, and asking again with the same form only makes sense for the last kind.

That last point is the most useful thing about status classes: **4xx usually means repeating the same request will fail the same way; 5xx often means it might succeed later.** The exceptions (`408`, `429`) are 4xx codes that explicitly invite a later retry.

## How status codes flow through the browser

Not every status reaches your code. The browser handles some before you see anything:

```mermaid title="Who handles a status code"
flowchart TD
  R["Response arrives"] --> A{"Class?"}
  A -->|"1xx"| P["Consumed by the network stack"]
  A -->|"3xx with Location"| F["fetch follows the redirect (up to 20 hops)"]
  A -->|"304 on a revalidation"| C["Browser serves its cached copy as 200"]
  A -->|"2xx, 4xx, 5xx"| Y["Your code sees the status"]
  F --> R
```

By default `fetch` follows redirects, and the final `Response` has `redirected: true` and the final `url`. A `304` produced by the browser's own cache revalidation is turned back into the stored `200` before your code sees it. Everything else arrives with its status intact, and `fetch` resolves its promise for all of them; only the absence of a response rejects it ([[b3-fetch-error-handling]]).

This classifier shows how `response.ok` relates to the classes and a reasonable retry policy:

```js title="classify-status.mjs"
function classify(status) {
  if (status >= 200 && status < 300) return 'success';
  if (status >= 300 && status < 400) return 'redirection (3xx)';
  if (status === 408 || status === 429) return 'client error (retry later)';
  if (status >= 400 && status < 500) return 'client error (fix the request)';
  if (status >= 500) return 'server error (may retry)';
  return 'informational';
}

for (const s of [200, 204, 304, 401, 403, 404, 422, 429, 500, 503]) {
  const res = new Response(null, { status: s });
  console.log(s, res.ok, classify(s));
}
```

```output
200 true success
204 true success
304 false redirection (3xx)
401 false client error (fix the request)
403 false client error (fix the request)
404 false client error (fix the request)
422 false client error (fix the request)
429 false client error (retry later)
500 false server error (may retry)
503 false server error (may retry)
```

`ok` is exactly "status is 200–299", so it is `false` for `304` even though nothing went wrong. In practice your code rarely sees a raw `304`, but if you send your own `If-None-Match` header with `cache: 'no-store'` you can receive one, and must then handle it yourself.

## 2xx Success Codes {#b3-status-2xx}

**2xx status codes** say the server received, understood and accepted the request. They differ in what the response contains and what was done.

**`200 OK`** is the general success. For `GET` the body is the requested resource; for `POST` it is usually a representation of the result. Most responses you see are `200`.

**`201 Created`** says a new resource was created, typically after `POST /orders`. A well-designed API includes a `Location` header with the new resource's URL and often the created object in the body. Using `201` instead of `200` lets a client distinguish "created" from "already existed and returned" without parsing the body.

**`202 Accepted`** says the request was accepted for **processing later**, and the work is not done. Video transcoding or report generation APIs return `202` with a URL to poll for status. The client must not assume success.

**`204 No Content`** says the action succeeded and there is deliberately no body. It is common for `DELETE` and for `PUT`/`PATCH` when the API does not echo the resource. Calling `await res.json()` on a `204` throws, because an empty string is not valid JSON — check the status, or read `text()` and parse only if it is non-empty. Browsers also forbid constructing a `Response` with a body and status `204`: `new Response('x', { status: 204 })` throws a `TypeError`.

**`206 Partial Content`** answers a `Range` request with only the requested bytes and a `Content-Range` header. Video and audio elements rely on it to seek without downloading the whole file, and download managers use it to resume.

Less common but worth recognising: `203 Non-Authoritative Information` (a proxy modified the payload) and `205 Reset Content` (clear the form).

> [!TIP] Treat 2xx as a range, not as 200
> Checking `res.status === 200` breaks the day an endpoint starts returning `201` or `204`. Check `res.ok`, then branch on specific codes only where the difference matters to the user.

## 3xx Redirection Codes {#b3-status-3xx}

**3xx status codes** tell the client that further action is needed to complete the request — almost always, fetching a different URL given in the `Location` header. Browsers follow them automatically, so these codes are mostly about choosing the right one on the server and understanding what the browser did.

The redirect codes differ in two questions: is the move **permanent** (should caches and search engines remember it), and **may the method change** when following it?

| Code | Permanent? | Method when following |
|---|---|---|
| `301 Moved Permanently` | Yes | Browsers change `POST` to `GET` (historical behaviour) |
| `302 Found` | No | Browsers change `POST` to `GET` (historical behaviour) |
| `303 See Other` | No | Always `GET` (except `HEAD`) |
| `307 Temporary Redirect` | No | Same method and body |
| `308 Permanent Redirect` | Yes | Same method and body |

The history explains the table. HTTP/1.0 intended `301` and `302` to keep the method, but browsers changed `POST` into `GET` when following them, and so much of the web came to depend on it that the specifications accepted the behaviour. `307` and `308` were added to say "really keep the method", and `303` to say "really switch to `GET`".

So: use `301` or `308` when a URL has moved for good (domain change, HTTP to HTTPS, renamed page) — `308` if non-`GET` requests must survive. Use `307` for a temporary move that must preserve a `POST`, such as a load balancer draining a node. Use **`303` after a form `POST`**: this is the **Post/Redirect/Get** pattern. The server processes the `POST`, then redirects to a results page; the browser loads it with `GET`, and reloading that page repeats only the harmless `GET` instead of resubmitting the form.

Permanent redirects are **cached** by browsers by default, sometimes indefinitely. A mistaken `301` can keep sending users to the wrong place long after you fix the server. Test redirect rules with `302`/`307` first and switch to permanent once you are sure.

`fetch` follows up to 20 redirects. The `redirect` option changes this: `'error'` rejects on any redirect, and `'manual'` returns an opaque redirect response (status `0`, no readable `Location`) — page scripts cannot inspect redirect targets, a deliberate security restriction. Every hop is a full round trip, so chains such as `http://` → `https://` → `www.` → `/en/` add visible latency; link directly to the final URL and let HSTS remove the first hop ([[b3-hsts]]).

**`304 Not Modified`** is in the 3xx class but is not a redirect. It answers a conditional request (`If-None-Match` or `If-Modified-Since`) by saying "your cached copy is still current", with no body. It is the payoff of `Cache-Control: no-cache` plus `ETag` ([[b3-cache-control-headers]]). In DevTools you will see `304` rows for revalidated resources; your `fetch` code sees the cached `200`.

> [!WARNING] Redirect loops
> If `/a` redirects to `/b` and `/b` redirects back to `/a` — commonly from an HTTPS rule in the app and another in the proxy disagreeing — the browser gives up with "too many redirects" and `fetch` rejects with a `TypeError`. Check every layer that can issue redirects.

## 4xx Client Error Codes {#b3-status-4xx}

**4xx status codes** say the server believes the problem is in the request: malformed, unauthenticated, forbidden, aimed at something that does not exist, or arriving too often. Sending the identical request again will normally fail the same way, so the client must change something — the input, the credentials, the URL or the timing.

**`400 Bad Request`** — the server cannot process the request because it is malformed: invalid JSON, a missing required field, a wrong type. Good APIs return a body explaining what was wrong.

**`401 Unauthorized`** — despite the name, this means **unauthenticated**: no valid credentials were supplied, or they expired. The fix is to log in or refresh the token. Strictly, a `401` must include a `WWW-Authenticate` header; when it names the `Basic` scheme, browsers show their own login dialog, which is why token-based APIs usually use the `Bearer` scheme.

**`403 Forbidden`** — the server knows who you are, or does not need to, and still refuses. Logging in again will not help; the user lacks permission. The rule of thumb: **401 means "who are you?", 403 means "I know, and no."**

**`404 Not Found`** — no resource at this URL, or the server chooses not to reveal that it exists. Some APIs return `404` instead of `403` for private resources to avoid confirming their existence.

**`405 Method Not Allowed`** — the resource exists but does not support this method; the response's `Allow` header lists the ones it does.

**`408 Request Timeout`** — the server gave up waiting for the client to finish sending. Retrying is reasonable.

**`409 Conflict`** — the request conflicts with the current state, for example creating a username that is taken or editing a document someone else changed.

**`410 Gone`** — the resource existed and was permanently removed; unlike `404`, the server is certain.

**`412 Precondition Failed`** — a condition such as `If-Match: "v7"` was false. This is how **optimistic concurrency** works over HTTP: the client says "update only if the version is still v7", and gets `412` if someone else saved first.

**`413 Content Too Large`** (formerly "Payload Too Large") — the body exceeds a limit, common with file uploads.

**`415 Unsupported Media Type`** — the server does not accept the body's `Content-Type`, often because JSON was sent as `text/plain` ([[b3-content-type-charset]]).

**`422 Unprocessable Content`** — the body is well-formed but semantically invalid: valid JSON whose email field is not an email. Many APIs use `422` for validation errors and `400` for malformed syntax.

**`429 Too Many Requests`** — rate limiting. The response may include `Retry-After` with seconds to wait. Back off; do not retry immediately.

> [!MISTAKE] Retrying every error
> A generic "retry three times on failure" wrapper that retries `400`, `401`, `403` or `404` turns one failure into four and can lock accounts or trip rate limits. Retry only network errors, `408`, `429` and selected 5xx codes, and only for idempotent requests.

## 5xx Server Error Codes {#b3-status-5xx}

**5xx status codes** say the server, or something in front of it, failed to handle a request that may well have been valid. The client did nothing wrong, and a later retry may succeed — though a non-idempotent request may already have had its effect before the failure.

**`500 Internal Server Error`** — a generic failure, usually an unhandled exception in application code. It says nothing about the cause; the server logs do.

**`501 Not Implemented`** — the server does not support the functionality at all, such as an unknown method.

The next three come from **gateways and proxies** — load balancers, reverse proxies and CDNs that sit between the browser and your application. Recognising them tells you *which layer* failed:

**`502 Bad Gateway`** — the proxy reached the upstream server but got an invalid response: the application crashed mid-response, closed the connection or spoke garbage.

**`503 Service Unavailable`** — the server is temporarily unable to handle requests: overloaded, in maintenance or with no healthy instances behind the load balancer. It may send `Retry-After`.

**`504 Gateway Timeout`** — the proxy waited for the upstream server and gave up. The application might still be working on the request — and might still complete it.

That last point is the hazard with 5xx and non-idempotent requests. A `POST /payments` that returned `504` may have charged the card after the proxy stopped waiting. Retrying blindly risks a double charge. Robust payment APIs accept an **idempotency key** header so a retried `POST` with the same key is recognised and not executed twice.

For idempotent requests, retry with **exponential backoff and jitter** — wait roughly 1 s, then 2 s, then 4 s, each randomised — so thousands of clients recovering from an outage do not hammer the server in synchronised waves.

## Worked example: turning statuses into behaviour

A frontend API helper should map statuses to actions in one place. Here is a sketch for a page; it runs in a browser and needs a real API, so its output is not shown:

```js title="api.js"
export async function api(path, options = {}) {
  const res = await fetch(path, {
    ...options,
    headers: { Accept: 'application/json', ...options.headers },
  });

  if (res.status === 204) return null;            // success, nothing to parse
  if (res.ok) return res.json();

  if (res.status === 401) {
    window.location.assign('/login?next=' + encodeURIComponent(location.pathname));
    return new Promise(() => {});                 // page is navigating away
  }

  const body = await res.text();
  const error = new Error(`HTTP ${res.status} for ${path}`);
  error.status = res.status;
  error.retryable = res.status === 408 || res.status === 429 || res.status >= 500;
  error.body = body;
  throw error;
}
```

The order of checks matters. `204` comes first because `res.json()` would throw on its empty body. `401` is handled centrally by sending the user to log in, rather than letting every component show a cryptic error. Everything else becomes an `Error` carrying the status and a `retryable` flag, so the caller decides between showing a validation message (`422`), a not-found view (`404`), a permission message (`403`) or a "try again" button (5xx). A network failure is not handled here at all: `fetch` rejects, and the caller's `catch` receives a `TypeError`.

## Common mistakes

**Returning `200` with `{"error": …}` in the body.** Caches, monitoring, retries and `res.ok` all treat it as success. Use a proper 4xx or 5xx status and put details in the body.

**Confusing 401 and 403.** Sending users to log in on `403` produces a loop where they log in and are refused again.

**Parsing every body as JSON.** Error responses from proxies (`502`, `504`) are often HTML pages. Check `Content-Type` or parse defensively.

**Using `301` for a temporary move.** Browsers cache it, and users keep going to the old target after you remove the rule.

**Retrying non-idempotent requests after 5xx.** The work may already have happened. Use idempotency keys or ask the user.

## Interview perspective

"What is the difference between 401 and 403?" — authentication versus authorisation, plus the consequence for the UI (log in versus show "no access").

"301 vs 302 vs 307 vs 308?" — answer with the two axes, permanence and method preservation, and the history of browsers turning `POST` into `GET`. Mention Post/Redirect/Get with `303`.

"How would you design retry logic for an API client?" — retry only network errors, `408`, `429` and 5xx; only idempotent methods or requests with an idempotency key; exponential backoff with jitter; honour `Retry-After`; cap attempts. Interviewers look for the reasoning that 4xx will fail identically and that 5xx on a `POST` may already have succeeded.

```quiz
Q: A user submits a form with `POST /orders`. The server saves the order. Which response best avoids a duplicate order if the user then reloads the page?
- [ ] `200 OK` with the confirmation HTML
- [ ] `307 Temporary Redirect` to `/orders/981`
- [x] `303 See Other` to `/orders/981`
- [ ] `201 Created` with the confirmation HTML
> `303` tells the browser to fetch the target with `GET`, so the page the user sees came from a `GET` and reloading it repeats only the harmless `GET` (Post/Redirect/Get). `307` preserves the method, so the browser would `POST` again to the new URL. Answering the `POST` directly with HTML (200 or 201) makes a reload resubmit the form.
```

```quiz
Q: A logged-in user requests an admin-only page and their account is not an admin. Which status is correct?
- [ ] `401 Unauthorized`
- [x] `403 Forbidden`
- [ ] `404 Not Found`, always
- [ ] `400 Bad Request`
> The server knows who the user is and refuses on permission grounds, which is `403`. `401` means credentials are missing or invalid, and would push the client to log in again pointlessly. Some servers deliberately use `404` to hide that a resource exists, but that is a privacy choice, not the general rule. Nothing was malformed, so `400` is wrong.
```

```quiz
Q: A `POST /payments` request returns `504 Gateway Timeout`. What can the client safely conclude?
- [ ] The payment was not made, so it should retry immediately
- [ ] The payment was made, so it should show success
- [x] It is unknown whether the payment was made; a retry is safe only with an idempotency key or a status check
- [ ] The request was malformed
> `504` means a proxy stopped waiting for the application. The application may have finished the payment after that, or not at all. Because `POST` is not idempotent, a blind retry could charge twice. 5xx codes describe server-side failure, not a malformed request.
```

## Practice

1. For each scenario, choose a status and justify it: deleting a comment successfully with no body; uploading a 2 GB file to a 100 MB limit; renaming `/blog` to `/articles` forever; a validation error on an email field; a database outage.
2. Extend the `api` helper with retries: up to three attempts with exponential backoff and jitter, honouring `Retry-After`, only for `GET` and for requests that carry an `Idempotency-Key` header.
3. In DevTools, load a page twice and find a `304`. Inspect the request's `If-None-Match` and the response's `ETag`.
4. Explain why `fetch(url, { redirect: 'manual' })` does not let a page script read the `Location` header.

## Quick revision {#quick-revision}

- Classes: 1xx informational, 2xx success, 3xx redirection, 4xx client error, 5xx server error. Unknown codes are treated as `x00` of their class.
- `res.ok` is true for 200–299 only. `fetch` resolves for every HTTP status; it rejects only when there is no response.
- 2xx: `200` OK, `201` Created (+`Location`), `202` Accepted (not done yet), `204` No Content (no body — do not `json()` it), `206` Partial Content (ranges).
- Redirects: `301`/`308` permanent, `302`/`303`/`307` temporary; `301`/`302` historically switch `POST` to `GET`, `303` always uses `GET`, `307`/`308` keep method and body. Post/Redirect/Get uses `303`. Permanent redirects are cached.
- `304` = cached copy still valid; not a redirect; usually invisible to `fetch`.
- 4xx: `400` malformed, `401` unauthenticated, `403` forbidden, `404` not found, `405` method, `409` conflict, `412` precondition, `413` too large, `415` media type, `422` validation, `429` rate limited.
- 5xx: `500` app error, `502` bad upstream response, `503` unavailable, `504` upstream timeout.
- Retry only network errors, `408`, `429`, 5xx, and only idempotent or idempotency-keyed requests, with backoff and jitter.

## Key takeaways {#key-takeaways}

- The first digit of a status code tells you who must act: nobody, the browser, the client or the server.
- Browsers handle redirects and `304`s on their own, so the status your code sees may not be the first one the server sent.
- 4xx failures repeat unless the request changes; 5xx failures may succeed later, but may also have already had their effect.
- Correct status codes from servers and class-based handling in clients make caching, monitoring, retries and user-facing errors all work without special cases.
