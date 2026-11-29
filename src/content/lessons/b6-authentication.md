---
summary: Frontend authentication is about modelling identity as asynchronous, security-sensitive state. You will learn where credentials should live in the browser, how to gate routes without flashes or redirect loops, how to show only the actions a user may take, and how refresh, logout and expiry work without racing each other.
difficulty: intermediate
minutes: 55
objectives:
  - Compare HttpOnly session cookies with bearer tokens in the browser and explain the XSS and CSRF trade-offs of each
  - Design an auth state machine that gates protected routes without content flashes or redirect loops
  - Implement a safe return-to redirect that rejects open-redirect payloads
  - Explain why UI authorization is a usability feature and the server remains the authority
  - Implement single-flight token refresh, and logout that clears every client-side trace of the session
---

## Introduction

A user opens `https://app.example.com/billing` in a new tab. In the first few hundred milliseconds the SPA has loaded, but it does not yet know who the user is: the session check is still on the wire. What should it render? If it renders the billing page, it may flash someone's invoices before discovering the session has expired. If it redirects to sign-in immediately, a signed-in user is bounced away from a page they are allowed to see. If sign-in sends them back to `/billing` and the session check fails again, they loop forever.

**Frontend authentication** is the part of the client that handles these situations: discovering identity at start-up, carrying credentials on requests, protecting routes, showing or hiding actions by permission, and handling session refresh, expiry and logout. The server proves identity and enforces access; the client's job is to represent that knowledge accurately, never leak it, and recover gracefully when it changes.

The mental model for the whole lesson: **identity is asynchronous state with security constraints, not a boolean.** It has a loading phase, it can change underneath you (expiry, logout in another tab, role change), and mistakes in how you store or use it become security vulnerabilities.

## Before you start

- **Authentication vs authorization** — proving who someone is vs deciding what they may do. See [[c9-authentication]].
- **Cookies** — attributes `HttpOnly`, `Secure`, `SameSite`. See [[b3-cookies]] and [[b3-cookie-samesite]].
- **XSS and CSRF** — the two attacks that shape every storage decision. See [[b3-xss]] and [[b3-csrf]].
- **Client-side routing** — see [[b4-react-router]] and [[b4-auth-routing]].
- **The API layer** — where credentials are attached and 401s are handled. See [[b6-api-layer]].

## The intuition

Think of a hotel. At check-in the front desk verifies your passport once (authentication) and gives you a key card (a credential). The card opens your room and the gym but not the staff office (authorization), and it stops working at checkout time (expiry). Two points from the analogy carry over exactly. The *door lock* decides whether you get in — the hallway signs that say "Staff only" are only courtesy, and hiding a sign does not lock a door. That is the relationship between UI authorization and server authorization. And where you keep the card matters: in your pocket it is safe; left on a café table, anyone can use it. That is the storage question.

Where it stops working: a hotel key card cannot be silently copied by a stranger standing next to you, while a token readable by JavaScript can be copied by any script injected into your page. The browser has more ways to lose a credential than a pocket does.

## The auth state machine

Before the details, model the states. A client that only stores `user | null` cannot tell "not signed in" from "not checked yet", which is the cause of both the content flash and the wrongful redirect.

```mermaid title="Client-side auth states"
stateDiagram-v2
  [*] --> unknown
  unknown --> authenticated: "GET /session 200"
  unknown --> anonymous: "GET /session 401"
  authenticated --> refreshing: "API returns 401"
  refreshing --> authenticated: "refresh ok"
  refreshing --> expired: "refresh fails"
  authenticated --> anonymous: "logout"
  expired --> authenticated: "sign in again"
  anonymous --> authenticated: "sign in"
```

`unknown` is the bootstrap state: render a neutral shell or skeleton, not protected content and not a redirect. On start-up the app calls a session endpoint such as `GET /session` (or `/me`), which returns the user and their permissions or a 401. `expired` differs from `anonymous` because the UX differs: an expired user should get "Your session ended, sign in to continue" and land back where they were, possibly with unsaved form data preserved. The rest of the lesson fills in each transition.

## Session Cookies vs Tokens on the Client {#b6-session-vs-token}

Every authenticated request must carry proof of identity. In a browser there are two common shapes for that proof, and the choice decides which attacks you must defend against.

A **session cookie** holds an opaque, random session ID. The server keeps the session (user, expiry) in a store and looks it up on each request. The browser attaches the cookie automatically to requests to that site. Set with the right attributes, it is out of JavaScript's reach:

```http title="Set-Cookie on sign-in"
Set-Cookie: __Host-sid=8f2c…; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=28800
```

`HttpOnly` means `document.cookie` cannot read it, so an injected script cannot steal it. `Secure` restricts it to HTTPS. `SameSite=Lax` stops the browser from sending it on most cross-site subrequests (cross-site `POST`s, `fetch`, images), though it is still sent on top-level `GET` navigations. The `__Host-` prefix forces `Secure`, `Path=/` and no `Domain`, so a subdomain cannot overwrite it. Logout and revocation are easy: delete the server-side session and the ID is worthless.

A **bearer token** is a credential the client attaches explicitly, usually in an `Authorization: Bearer <token>` header. It is often a **JSON Web Token (JWT)**: a signed, base64url-encoded set of claims (`sub`, `exp`, scopes) that the server can verify without a lookup (see [[c9-jwt]]). JavaScript must be able to read the token to attach it, so it lives in memory, `localStorage` or `sessionStorage`.

The trade-off is between the two classic browser attacks:

| | HttpOnly session cookie | Bearer token readable by JS |
|---|---|---|
| **XSS** (attacker runs script in your page) | Cannot read the cookie; can still make requests *while the page is open* | Can read and exfiltrate the token and use it from anywhere until it expires |
| **CSRF** (another site makes the browser send a request) | Exposed, since the browser attaches cookies automatically; mitigate with `SameSite` plus CSRF tokens or origin checks | Immune: other sites cannot make the browser add your header |
| **Revocation** | Delete the session server-side | Hard for stateless JWTs; rely on short expiry or a denylist |
| **Cross-origin APIs** | Needs CORS with credentials and same-site setup | Works with any origin that accepts the header |
| **Mobile and third-party clients** | Awkward | Natural |

The asymmetry is the key point. **XSS beats every client-side defence**: if an attacker runs script in your origin, they can act as the user on the open page whatever you do. But with an HttpOnly cookie their access ends when the tab closes, while a stolen token keeps working from the attacker's own machine. CSRF, by contrast, has well-understood fixes — `SameSite`, CSRF tokens ([[b3-csrf-tokens]]), checking the `Origin` header. That is why current guidance (for example the IETF draft "OAuth 2.0 for Browser-Based Applications") recommends that browser apps prefer cookies, ideally via a **BFF** that performs the OAuth flow server-side and gives the browser only an HttpOnly session cookie ([[b6-bff]], [[c9-bff-cookie-session]]).

When tokens are unavoidable — a pure SPA calling a third-party API — keep the **access token in memory** (a module variable, not `localStorage`), make it short-lived (around 5–15 minutes), and obtain new ones with a refresh token held in an HttpOnly cookie scoped to the refresh endpoint, or through the identity provider's session. Memory storage means a reload loses the token, so start-up must silently obtain a new one; that is acceptable and is the price of not leaving a long-lived credential where every script can read it. `localStorage` is the worst choice for long-lived tokens: readable by any script on the origin, persistent across sessions, and shared across tabs ([[c9-localstorage-xss]]).

Two clarifications prevent common confusion. A JWT can be stored in a cookie; "cookie vs token" is really about *transport and readability*, not format. And a JWT's payload is only encoded, not encrypted — anyone holding it can read the claims, so never put secrets in it. The client may decode it to read `exp` for scheduling a refresh, but must never treat its own decoding as verification.

## Protected Routes & Auth Gates {#b6-protected-routes-sd}

A **protected route** is a page that requires an authenticated (and sometimes authorized) user. An **auth gate** is the piece of client code that decides, for a navigation, whether to render the page, wait, or redirect. Its purpose is user experience — avoiding a page full of 401 errors and sending people to sign in at the right moment. It is not a security boundary: the JavaScript bundle and any data it contains can be read by anyone, so the data APIs behind the page must enforce access themselves.

A correct gate needs three behaviours.

**Wait while identity is unknown.** The gate reads the auth state from the start-up session query. In `unknown` it renders a skeleton; it does not render children and does not redirect. This removes both the flash of protected content and the false redirect for signed-in users. If you server-render, perform the session check on the server (middleware or a loader) so the very first HTML is already correct.

**Redirect with a return-to destination.** For `anonymous` or `expired`, navigate to sign-in carrying where the user was going: `/login?returnTo=%2Fbilling%3Ftab%3Dinvoices`. Use a *replace* navigation so the Back button does not return to the protected URL and immediately bounce again.

**Validate the destination before using it.** After sign-in the app navigates to `returnTo`. If it trusts that value blindly, an attacker can send a victim a real sign-in link with `returnTo=https://evil.example/fake-login` — an **open redirect** that borrows your domain's trust for phishing. Allow only same-origin relative paths:

```js title="safe-return-to.js"
function safeReturnTo(raw, origin = 'https://app.example.com') {
  if (typeof raw !== 'string' || !raw.startsWith('/') || raw.startsWith('//')) return '/';
  try {
    const url = new URL(raw, origin);
    if (url.origin !== origin) return '/';
    return url.pathname + url.search + url.hash;
  } catch {
    return '/';
  }
}
for (const t of ['/orders/7?tab=items', '//evil.com/x', 'https://evil.com',
  '/\\evil.com', 'javascript:alert(1)', '/settings#billing']) {
  console.log(JSON.stringify(t).padEnd(24), '->', safeReturnTo(t));
}
```

```output
"/orders/7?tab=items"    -> /orders/7?tab=items
"//evil.com/x"           -> /
"https://evil.com"       -> /
"/\\evil.com"            -> /
"javascript:alert(1)"    -> /
"/settings#billing"      -> /settings#billing
```

The string checks reject absolute URLs and protocol-relative `//host` links. They do not catch `/\evil.com`, because it starts with a single slash; but the URL parser treats a backslash like a forward slash in `http(s)` URLs, so `new URL` resolves it to `https://evil.com/` and the origin comparison rejects it. Parsing with the real URL parser and comparing origins is what makes the check robust; string checks alone are not.

Redirect loops have a recognisable cause: the sign-in page itself is gated, or a successful sign-in returns to a page whose session check still fails (for example, because the cookie was set for a different domain). Exclude auth pages from the gate, redirect at most once per navigation, and when sign-in succeeds but the session check fails, show an error instead of redirecting again.

```tsx title="RequireAuth.tsx"
function RequireAuth({ children }: { children: React.ReactNode }) {
  const auth = useAuth(); // { status: 'unknown' | 'authenticated' | 'anonymous' | 'expired' }
  const location = useLocation();
  if (auth.status === 'unknown') return <PageSkeleton />;
  if (auth.status !== 'authenticated') {
    const returnTo = location.pathname + location.search;
    return <Navigate to={`/login?returnTo=${encodeURIComponent(returnTo)}`} replace />;
  }
  return <>{children}</>;
}
```

This fragment assumes React Router (`useLocation`, `Navigate`) and an app-defined `useAuth` hook and `PageSkeleton`, so it is not runnable on its own. Gates belong at the *route* level — wrapping a layout route covers every child page. Data loaders for protected routes should also check auth, or the page's data requests start before the gate decides. Finally, when identity changes (logout, switching account), clear the query cache: otherwise the next user may briefly see the previous user's cached data.

## Authorization in the UI {#b6-authorization-ui}

**Authorization in the UI** means shaping what a signed-in user sees according to what they are allowed to do: hiding the "Delete project" button from viewers, disabling "Approve" on an invoice you created yourself, removing the Admin item from navigation. It exists to make the interface honest — not offering actions that will fail — and it is never the protection itself. Anyone can open DevTools, re-enable a button or call the API directly, so every one of these decisions must also be enforced by the server, and the UI must still handle a 403 gracefully.

Where do the client's permissions come from? The session response should return them, ideally as **capabilities** rather than raw roles: `{ "permissions": ["invoice:read", "invoice:approve"] }`, or per-resource flags on the payload itself, such as `{ "id": "inv_1", "canApprove": false, "canEdit": true }`. Per-resource flags are the most reliable because many rules depend on the specific object — ownership, status, organisation — which a global role list cannot express. Duplicating complex rules client-side risks drift; when you do need client-side evaluation, centralise it in one policy module rather than scattering `user.role === 'admin'` checks through components.

```js title="can.js"
const policy = {
  'invoice:read': ({ user, invoice }) => invoice.orgId === user.orgId,
  'invoice:approve': ({ user, invoice }) =>
    invoice.orgId === user.orgId && user.roles.includes('finance')
    && invoice.createdBy !== user.id && invoice.status === 'pending',
};
const can = (action, ctx) => policy[action]?.(ctx) ?? false;

const invoice = { orgId: 'o1', createdBy: 'u2', status: 'pending' };
const ana = { id: 'u1', orgId: 'o1', roles: ['finance'] };
const ben = { id: 'u2', orgId: 'o1', roles: ['finance'] };
console.log('ana approve:', can('invoice:approve', { user: ana, invoice }));
console.log('ben approve:', can('invoice:approve', { user: ben, invoice }));
console.log('ana delete :', can('invoice:delete', { user: ana, invoice }));
```

```output
ana approve: true
ben approve: false
ana delete : false
```

Ben has the same role as Ana but cannot approve his own invoice — a rule a role check alone would miss. Unknown actions return `false`: the policy **denies by default**, so a typo or a missing rule hides a control rather than exposing it. Components then read `can('invoice:approve', ctx)`, or better, the server-provided `canApprove` flag.

Choosing between *hide* and *disable* is a UX decision with accessibility consequences. Hide actions the user can never perform (a viewer never sees admin settings) to keep the interface uncluttered. Disable actions that are temporarily unavailable or that the user could gain, and say why — "Only finance can approve invoices" — because a disabled button with no explanation is confusing, and a native `disabled` button is skipped by keyboard focus, so put the reason in visible text rather than only in a tooltip.

Permissions change during a session: an admin revokes a role, a document is shared. Refresh the session or permission data on focus or at intervals, and treat a 403 from any API as a signal to re-fetch permissions and update the UI, then show a clear message. Never let the UI's cached view of permissions override what the server says. Route-level authorization ("only admins may open `/admin`") follows the same pattern as the auth gate, with a 403 page instead of a sign-in redirect.

## Refresh, Logout & Session Expiry {#b6-auth-refresh}

Sessions end: tokens expire, cookies time out, users sign out, administrators revoke access. **Refresh** is how a client obtains new credentials without asking the user to sign in again; **logout** is how it ends a session completely; **expiry handling** is what the UI does when a session ends unexpectedly. All three are full of races, because many requests and several tabs act at once.

### Refresh without a stampede

With short-lived access tokens, the usual pattern is: attach the token; if the API returns 401, call the refresh endpoint, store the new token, and retry the original request once. The trap appears when a page fires several requests at once with an expired token. Each gets a 401, each starts its own refresh, and if the server uses **refresh-token rotation** (every refresh invalidates the old refresh token and issues a new one), the second refresh presents an already-used token. Rotation treats reuse as theft and revokes the whole session, so the user is logged out for no visible reason.

The fix is **single-flight refresh**: the first 401 starts a refresh and stores its promise; every other caller awaits the same promise.

```js title="single-flight-refresh.js"
let refreshCalls = 0;
let validToken = 'v1';
async function serverRefresh() {
  refreshCalls++;
  await new Promise((r) => setTimeout(r, 50));
  validToken = `v${refreshCalls + 1}`;
  return validToken;
}
async function serverGet(path, token) {
  return token === validToken ? { status: 200, path } : { status: 401, path };
}

let accessToken = 'v0'; // expired
let refreshing = null; // the single in-flight refresh, shared by all callers

function refreshOnce() {
  refreshing ??= serverRefresh()
    .then((t) => { accessToken = t; return t; })
    .finally(() => { refreshing = null; });
  return refreshing;
}

async function authedGet(path) {
  let res = await serverGet(path, accessToken);
  if (res.status !== 401) return res;
  await refreshOnce();
  res = await serverGet(path, accessToken); // retry exactly once
  if (res.status === 401) throw new Error('session expired: sign in again');
  return res;
}

const results = await Promise.all(['/me', '/orders', '/cart'].map(authedGet));
console.log(results.map((r) => `${r.path}:${r.status}`).join(' '));
console.log('refresh calls:', refreshCalls);
```

```output
/me:200 /orders:200 /cart:200
refresh calls: 1
```

Three requests failed with 401, but `refreshOnce` started only one refresh: `??=` assigns only when `refreshing` is `null`, so the second and third callers receive the existing promise. `finally` clears it so a later expiry can refresh again. Each request retries exactly once; a second 401 means the refresh did not help and the session is genuinely over, so the code stops instead of looping. Remove the `??=` (always call `serverRefresh()`) and the output shows three refresh calls.

Across tabs, the same race happens between documents. Options are to rely on cookies (the refresh endpoint sets a cookie every tab shares), to coordinate with the Web Locks API (`navigator.locks.request('auth-refresh', …)`) so one tab refreshes at a time, or to broadcast new tokens through `BroadcastChannel`. With HttpOnly cookie sessions and sliding expiry, most of this disappears: the server extends the session on activity and there is no client-side refresh at all.

Proactive refresh — refreshing a minute before `exp` — avoids the visible 401 round trip, but timers are unreliable in background tabs (browsers throttle them) and after a laptop sleeps, so keep the reactive 401 path as the fallback.

### Logout that actually logs out

Logout must end the session in three places. On the **server**: call `POST /logout` so the session is deleted or the refresh token revoked; clearing client state alone leaves a valid credential somewhere. In the **browser**: the server clears the cookie with an expired `Set-Cookie`; the client discards in-memory tokens, clears the query cache, resets stores, and removes any user data persisted in `localStorage` or IndexedDB. Optionally, sending the `Clear-Site-Data: "cache", "cookies", "storage"` response header asks supporting browsers to wipe the origin's data. In **other tabs**: broadcast the logout (`BroadcastChannel` or a `storage` event) so they move to the anonymous state instead of showing data from a session that no longer exists. Then do a full navigation to the sign-in page, which also discards any in-memory state you forgot. With an external identity provider, also end the provider session (OpenID Connect RP-initiated logout), or "Sign in" will silently sign the same user back in.

### Expiry handling

When a refresh fails, the session is over. Good expiry UX preserves the user's work: keep the unsaved form in memory or `sessionStorage` (never including passwords or payment details), show a modal "Your session expired — sign in to continue" rather than discarding the page, and after sign-in return to the same route via the validated `returnTo`. For sensitive applications such as banking, an **idle timeout** warns after inactivity ("You will be signed out in 60 seconds") and ends the session on the server too; a client-only timer is a courtesy, not enforcement. After any identity change — expiry, logout, switching account — clear cached data before rendering the next user's views.

## In real systems

Most teams use an identity provider (Auth0, Okta, Cognito, Keycloak) with OpenID Connect and the authorization code flow with PKCE (see [[c9-oauth-vs-oidc]]). Increasingly, the code exchange happens in a BFF or framework server code, and the browser holds only an HttpOnly cookie; libraries such as Auth.js for Next.js work this way by default. Session bootstrap is a single `/session` request at start-up whose result seeds the auth context and the permission policy. Interceptors in the API layer attach credentials, perform single-flight refresh and map 401/403 into the auth state machine. Error reporting strips `Authorization` headers and tokens, and URLs never contain tokens, because URLs end up in logs, history and `Referer` headers.

## Trade-offs and alternatives

Cookie sessions give the strongest browser story but require same-site deployment (or careful CORS with credentials) and CSRF defences, and they need server-side session storage. Bearer tokens decouple the client from the API's domain and suit mobile and third-party clients, at the cost of exposure to XSS and harder revocation. A BFF combines cookie safety with token-based backends but adds a service to run. Server-rendered gating (middleware) gives correct first HTML but couples routing to the server; purely client-side gating is simpler to deploy but always has an `unknown` phase to design for.

## Common mistakes

- **Treating `user === null` as "signed out" during start-up.** Model `unknown` explicitly, or you will flash content or redirect wrongly.
- **Long-lived tokens in `localStorage`.** Any XSS can steal them for use elsewhere. Prefer HttpOnly cookies, or short-lived in-memory tokens.
- **Trusting `returnTo`.** Validate with the URL parser and an origin check, or you ship an open redirect.
- **Hiding a button and calling it security.** The server must authorize every request; the UI only reflects permissions.
- **Parallel refreshes.** With rotation they log the user out; use single-flight refresh and retry once.
- **Client-only logout.** Revoke on the server, clear caches and storage, notify other tabs.
- **Keeping the query cache across identity changes.** The next user sees the previous user's data.

## Interview perspective

Expect "Design authentication for a large SPA" or "Where would you store the token and why?". A strong answer draws the boundary: the identity provider or API proves identity and authorizes; the client bootstraps state, transports credentials and reflects permissions. Justify storage by naming the attack (HttpOnly cookie because XSS cannot exfiltrate it; `SameSite` and CSRF tokens because cookies are sent automatically). Describe the `unknown` state, the return-to validation, and single-flight refresh. Follow-ups include multi-tab logout, what happens when a role is revoked mid-session (403 triggers permission refetch), and how SSR changes gating. Traps: "JWTs are encrypted" (they are signed, usually not encrypted), and "the protected route stops attackers".

## Practice

1. Extend the single-flight example so a refresh failure moves every waiting request to the same "expired" error without a second refresh attempt.
2. Add `BroadcastChannel` logout propagation to an auth store and describe what each other tab should render.
3. Write tests for `safeReturnTo` including `/%2F%2Fevil.com` and `/login?returnTo=/login`. What should each return and why?
4. For an invoice app, list which controls you would hide and which you would disable with an explanation, for viewer, editor and finance roles.

```quiz
Q: Why is an HttpOnly session cookie usually preferred over a JWT in `localStorage` for a browser app?
- [ ] HttpOnly cookies make XSS impossible
- [x] Injected script cannot read the cookie, so a successful XSS cannot exfiltrate a reusable credential
- [ ] Cookies are never vulnerable to CSRF
- [ ] JWTs cannot be verified by servers
> XSS can still make requests while the page is open, so it is not impossible to exploit, but the
> attacker cannot copy the credential and use it elsewhere. Cookies do need CSRF defences, which is
> the price of automatic sending; JWTs are verifiable, that is not the issue.
```

```quiz
Q: A page sends five API requests with an expired access token, and the server rotates refresh tokens. What goes wrong without single-flight refresh?
- [ ] Nothing; each request gets its own new token
- [ ] The browser blocks the extra refresh calls
- [x] Later refreshes present an already-used refresh token, which rotation treats as theft and revokes the session
- [ ] The access token becomes longer
> Rotation invalidates a refresh token once used. Parallel refreshes reuse it, triggering reuse
> detection and logging the user out. Sharing one in-flight refresh promise avoids the race.
```

```quiz
Q: What should a protected route render while the start-up session check is still pending?
- [ ] The protected page, assuming the user is signed in
- [ ] A redirect to the sign-in page
- [x] A neutral skeleton, deciding only once the session state is known
- [ ] An error page
> Rendering the page risks flashing protected content; redirecting bounces signed-in users. The
> `unknown` state needs its own neutral rendering.
```

## Quick revision {#quick-revision}

- States: `unknown` → `authenticated` / `anonymous`; `refreshing`; `expired`. Never collapse `unknown` into signed-out.
- HttpOnly + Secure + SameSite cookie: XSS cannot steal it; CSRF needs `SameSite` plus tokens or Origin checks; easy revocation.
- Bearer token in JS: CSRF-immune, but XSS can exfiltrate. If used: in memory, short-lived, refresh via HttpOnly cookie. Avoid `localStorage` for long-lived tokens.
- BFF pattern: OAuth on the server, browser gets only a session cookie.
- Auth gate: wait on `unknown`, redirect with `replace` and `returnTo`, validate `returnTo` with `new URL` + origin check, exclude auth pages, redirect once.
- UI authorization = usability; server enforces. Prefer server-provided capability flags; deny by default; explain disabled controls; refetch on 403.
- Refresh: single-flight promise, retry once, coordinate tabs (cookies, Web Locks, BroadcastChannel); reactive 401 path as fallback.
- Logout: revoke server-side, clear cookie, memory, cache and storage, broadcast to tabs, end IdP session.

## Key takeaways {#key-takeaways}

- Identity is asynchronous state; designing the `unknown` phase removes flashes and wrongful redirects.
- Credential storage is chosen by threat: HttpOnly cookies limit XSS damage, and CSRF has standard defences.
- Route gates and hidden buttons improve UX; only the server protects data.
- Validate every redirect target with the URL parser and an origin comparison.
- Refresh must be single-flight and retried once, or concurrency logs users out.
- Logout and expiry must clear every trace of the session on the server, in the browser and in other tabs.
