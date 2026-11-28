---
summary: Protected routes stop users from reaching screens they are not allowed to see — redirecting visitors who are not logged in, and blocking signed-in users who lack a role. You will learn the guard-route pattern in React Router, how to handle the loading state and the return-after-login flow, how to check roles and permissions, and why client-side guards are a user-experience feature, not a security boundary.
difficulty: intermediate
minutes: 40
objectives:
  - Implement a guard layout route that redirects unauthenticated users with `Navigate` and returns them after login
  - Handle the session-checking state so the app neither flashes protected content nor wrongly redirects logged-in users
  - Distinguish authentication from authorization and implement role- and permission-based route guards
  - Explain why client-side route protection must be backed by server-side authorization
  - Compare component guards with data-router loader guards and choose between them
---

## Introduction

Most real applications have areas that not everyone may enter. A visitor who is not logged in should not see the dashboard. A logged-in customer should not see the admin panel. A user whose session expired while the tab was open should be sent to log in again — and, after they do, land back on the page they were trying to reach rather than the home page.

A **protected route** is a route that checks a condition before rendering its screen, and redirects or shows an error when the condition fails. React Router has no special "protected" feature; you build protection from pieces you already know — a layout route ([[b4-route-component]]), `<Navigate>` ([[b4-programmatic-navigation]]), `useLocation` ([[b4-use-location]]) and your app's authentication state. That simplicity is a strength: the pattern is a few lines and works with any authentication provider.

One fact shapes everything else in this lesson: **code in the browser can be read and changed by the user**. A route guard decides what the *interface* shows. It cannot protect data. The data is protected only if the server refuses to send it to the wrong person. Route guards and server checks do different jobs, and you need both.

The examples use React Router 7 (checked against 7.18) and React 19.

## Before you start

- **Layout routes and Outlet** — a guard is a pathless layout route. See [[b4-nested-routes]].
- **`Navigate`, replace and navigation state** — see [[b4-router-navigation]].
- **Context** — authentication state is usually provided by context. See [[b4-context-api]].
- **Authentication concepts** — sessions, tokens and cookies. See [[b6-authentication]] and [[b3-cookie-httponly]].

## The intuition

Think of an office building. The receptionist checks your badge at the lobby door: no badge, and you are politely sent to the sign-in desk, with a note of which floor you wanted. With a visitor badge you can reach the public floors; the finance floor's door also checks that your badge is an employee badge. That is a route guard: it shapes where people go and gives them a clear next step.

But the filing cabinets on the finance floor are also locked, and the receptionist does not hold the key. If someone climbed in through a window — the equivalent of calling your API directly with a tool like `curl` — the cabinets would still stay shut. Those locks are server-side authorization. The receptionist exists so that honest visitors have a smooth experience, not to stop burglars.

## The guard-route pattern

The standard design is a **guard component** used as a layout route. It renders `<Outlet />` when the user may proceed, and `<Navigate>` otherwise. Every route nested inside it is protected by one check, written once.

### The authentication state

The guard needs to know who the user is. Typically an `AuthProvider` near the top of the app holds the current user and a status, and exposes them with a hook. The details depend on the backend: on start-up it might call `GET /api/me` with a session cookie, or read a token and decode it. What matters to routing is that it can report three states — **checking**, **signed in**, and **signed out**.

```jsx title="auth.jsx"
import { createContext, useContext, useEffect, useState } from "react";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [status, setStatus] = useState("checking"); // "checking" | "ready"

  useEffect(() => {
    // Ask the server who we are; the session cookie travels automatically.
    fetch("/api/me", { credentials: "include" })
      .then((res) => (res.ok ? res.json() : null))
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setStatus("ready"));
  }, []);

  async function login(email, password) {
    const res = await fetch("/api/login", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password }),
    });
    if (!res.ok) throw new Error("Invalid email or password");
    setUser(await res.json());
  }

  async function logout() {
    await fetch("/api/logout", { method: "POST", credentials: "include" });
    setUser(null);
  }

  return (
    <AuthContext.Provider value={{ user, status, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
```

The `/api/...` endpoints stand for your backend. Keeping a separate `status` avoids treating "we have not asked yet" as "signed out", which is the source of the most common guard bug, covered below.

### The guard

```jsx title="RequireAuth.jsx"
import { Navigate, Outlet, useLocation } from "react-router";
import { useAuth } from "./auth";

export function RequireAuth() {
  const { user, status } = useAuth();
  const location = useLocation();

  if (status === "checking") {
    return <p>Checking your session…</p>;
  }
  if (!user) {
    // Remember where they were going; replace so Back does not loop.
    return <Navigate to="/login" replace state={{ from: location }} />;
  }
  return <Outlet />;
}
```

Each line has a reason. The **checking branch** renders a neutral placeholder until the session check finishes; without it, a logged-in user who refreshes would be redirected to login before the check completed. **`replace`** swaps the protected URL for `/login` in history, so pressing Back from the login page does not return to a URL that immediately redirects again. **`state={{ from: location }}`** carries the attempted location — pathname, query and hash — to the login page without exposing it in the URL.

### Wiring it into the routes

```jsx title="App.jsx"
<Routes>
  {/* Public routes stay outside the guard, or the guard would loop. */}
  <Route path="/login" element={<LoginPage />} />
  <Route path="/signup" element={<SignupPage />} />

  <Route element={<RequireAuth />}>
    <Route element={<AppLayout />}>
      <Route path="/" element={<Dashboard />} />
      <Route path="/billing" element={<Billing />} />
      <Route path="/projects/:projectId" element={<Project />} />
    </Route>
  </Route>

  <Route path="*" element={<NotFound />} />
</Routes>
```

Because the guard is a pathless layout route, it adds no URL segment and protects every route inside it. Adding a new protected screen means adding it inside the group; nobody has to remember to wrap it.

### Returning the user after login

The login page reads the remembered location and goes there after a successful login:

```jsx title="LoginPage.jsx"
import { useState } from "react";
import { useLocation, useNavigate } from "react-router";
import { useAuth } from "./auth";

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState(null);

  // state is null when /login was opened directly, so default to home.
  const from = location.state?.from?.pathname ?? "/";

  async function handleSubmit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    try {
      await login(form.get("email"), form.get("password"));
      navigate(from, { replace: true });
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      <input name="email" type="email" autoComplete="username" />
      <input name="password" type="password" autoComplete="current-password" />
      {error && <p role="alert">{error}</p>}
      <button>Log in</button>
    </form>
  );
}
```

This flow was checked in jsdom with a `MemoryRouter` whose history was `/`, `/billing`, with the session check already finished: the signed-out user at `/billing` was redirected to `/login`, which showed "will return to /billing"; after `login` resolved, the app rendered Billing at `/billing`. Because both steps used `replace`, the history was back to `/`, `/billing`, and Back went to `/`, never to the login form.

To keep the query string as well, navigate to `location.state.from` itself (a location object) rather than only its pathname. Some apps prefer to put the return path in the query — `/login?redirectTo=%2Fbilling` — which survives a page refresh and works across a full-page redirect to an external identity provider. If you do, **validate it**: accept only paths that start with a single `/` (not `//`, which browsers treat as another host), or an attacker can craft a login link that sends users to their own site after login — an **open redirect**.

```mermaid title="Signed-out user opens /billing"
sequenceDiagram
  participant U as User
  participant G as RequireAuth
  participant L as LoginPage
  participant S as Server
  U->>G: visit /billing
  G->>G: status ready, user null
  G->>L: Navigate to /login (replace, from /billing)
  U->>L: submit credentials
  L->>S: POST /api/login
  S-->>L: 200, session cookie set
  L->>G: navigate("/billing", replace)
  G-->>U: renders Billing
```

## Authentication & Authorization Routing {#b4-auth-routing}

**Authentication** answers "who are you?" — establishing identity by logging in. **Authorization** answers "what are you allowed to do?" — deciding, for a known user, which screens and actions are permitted. **Authentication and authorization routing** is the practice of reflecting both in the route tree: unauthenticated users are sent to log in, and authenticated users without permission are blocked from routes they may not use.

### Why they need different responses

The two failures call for different behaviour. A signed-out user at `/admin` should be **redirected to login**, because logging in might fix the problem. A signed-in customer at `/admin` should **not** be sent to login — they are already logged in, and a login page would either loop or confuse them. They should see a clear "you do not have access" screen (the in-app equivalent of HTTP 403 Forbidden), or be redirected somewhere sensible. Mixing these up is a common source of redirect loops.

### Role-based guards

The simplest authorization model gives each user one or more **roles** (`member`, `admin`). A second guard checks the role, nested inside the authentication guard so it can assume a user exists:

```jsx title="RequireRole.jsx"
import { Outlet } from "react-router";
import { useAuth } from "./auth";

export function RequireRole({ role }) {
  const { user } = useAuth();
  if (!user.roles.includes(role)) {
    return <Forbidden />; // "You do not have access to this page."
  }
  return <Outlet />;
}
```

```jsx title="Routes with both guards"
<Route element={<RequireAuth />}>
  <Route path="/" element={<Dashboard />} />
  <Route element={<RequireRole role="admin" />}>
    <Route path="/admin" element={<AdminHome />} />
    <Route path="/admin/users" element={<UserManagement />} />
  </Route>
</Route>
```

Nesting makes the order of checks explicit: authentication first, then authorization. A signed-out visitor to `/admin/users` is redirected to login by the outer guard and never reaches the role check; a signed-in member reaches the role check and sees `Forbidden`.

### Permission-based guards

Roles get coarse quickly ("support agents may view billing but not refund"). Many applications instead check **permissions** — fine-grained capabilities such as `billing:read` or `users:invite` — that the server derives from roles and sends with the user. The guard looks the same, but asks for a capability rather than a role: `<RequirePermission permission="billing:read" />`. Code that asks "can this user do X?" keeps working when the mapping from roles to permissions changes on the server, which is why permission checks age better than role names scattered through the UI. The same checks hide buttons and menu items users cannot use, so the navigation does not offer dead ends. [[b6-authorization-ui]] covers that side.

### Not only routes: resource-level authorization

Route guards decide by *route*. Many rules depend on the *record*: a user can open `/projects/7` only if they are a member of project 7. The route cannot know that from the URL alone, so the page asks the server, and the server answers 403 or 404 for projects the user may not see. The page must then render a forbidden or not-found state. Many APIs deliberately return 404 instead of 403 for records the user may not access, so they do not reveal that the record exists.

### The rule that matters most: the server decides

Every guard in this lesson runs in the user's browser. A user can open the developer tools, change `user.roles` to include `"admin"`, and the admin screens will render. They can also skip the interface entirely and call `/api/admin/users` directly. **Route guards therefore protect nothing** in the security sense; they improve the experience of honest users and keep the interface consistent.

Real protection comes from the server checking authentication and authorization on **every request** that reads or changes data — the admin API must reject non-admin sessions with 401 or 403 regardless of what the browser shows. Two practical consequences follow. First, do not ship secrets in protected screens' JavaScript (API keys, internal URLs you rely on being hidden), because code-split bundles are still downloadable by anyone. Second, handle 401 responses everywhere: when a session expires mid-use, the next API call fails with 401, and the app should clear the user and send them to login with a return path, which re-uses the same guard.

> [!IMPORTANT] Guards are user experience, not security
> Treat a client-side guard as a signpost. The lock is server-side authorization on every API endpoint. If removing every route guard from your app would expose data, the server is missing checks.

## Loader-based guards (data mode)

The component guard renders first and redirects afterwards, so for a moment the guard component itself is on screen (the "Checking your session…" placeholder). In data mode a route **loader** can check before anything renders and throw a redirect:

```jsx title="Loader guard"
import { redirect } from "react-router";

async function requireUser(request) {
  const res = await fetch("/api/me", { credentials: "include" });
  if (!res.ok) {
    const from = new URL(request.url).pathname;
    throw redirect(`/login?redirectTo=${encodeURIComponent(from)}`);
  }
  return res.json();
}

const router = createBrowserRouter([
  { path: "/login", Component: LoginPage },
  {
    id: "app",
    loader: ({ request }) => requireUser(request),   // runs before any child renders
    Component: AppLayout,
    children: [
      { index: true, Component: Dashboard },
      { path: "billing", Component: Billing },
    ],
  },
]);
```

A parent loader runs on every navigation into its subtree. Loaders of the parent and children run in parallel, so a child loader that must not even start for signed-out users should call the same check itself; React Router's middleware API (enabled with the `future.v8_middleware` flag in recent 7.x releases) is designed for running such checks once before all loaders. Children can read the parent's data with `useRouteLoaderData("app")`. In framework mode the loader runs on the server, so the redirect becomes a real HTTP redirect and the protected HTML is never sent at all.

| | Component guard | Loader guard |
|---|---|---|
| Router | Any (declarative or data) | Data or framework mode |
| When the check runs | During render | Before render, during navigation |
| Flash of guard UI | Placeholder while checking | None; the navigation waits |
| Return path | `location.state` or query | Usually query string |
| Server-side redirect | No | Yes, in framework mode |

## In real systems

- Most single-page applications use one `RequireAuth` layout route plus a role or permission guard for admin sections.
- Session checks use an `HttpOnly` cookie and a `/me` endpoint, so tokens are not readable by JavaScript ([[b3-cookie-httponly]]).
- A global fetch wrapper turns 401 responses into "log out and redirect to login with return path"; refresh-token flows are covered in [[b6-auth-refresh]].
- Hosted identity providers (Auth0, Cognito, Okta) redirect to their own login page; the return path then travels in the provider's `state` parameter and is validated on return.
- Next.js apps implement the same idea with middleware and server-side checks — see [[b4-next-auth]]. Integration patterns for production apps are in [[b4-auth-integration]].

## Common mistakes

**No loading state.** The guard treats "not yet checked" as "signed out" and redirects every refreshed page to login. Track a checking status and render a placeholder until it resolves.

**Guarding the login page.** Putting `/login` inside `RequireAuth` makes signed-out users redirect to `/login`, which redirects to `/login`… Keep public routes outside the guard.

**Redirect without `replace`.** Back from the login page returns to the protected URL, which redirects to login again. Use `replace` both for the redirect and for the return navigation.

**Sending authorized-but-forbidden users to login.** A member at `/admin` is already logged in; show a 403 screen instead.

**Unvalidated `redirectTo`.** `navigate(searchParams.get("redirectTo"))` lets attackers craft links that end on another site after login. Allow only same-site paths.

**Relying on the guard for security.** Hidden routes still have reachable APIs. Every API must authorize on the server.

**Wrapping each page individually.** `<Route path="/billing" element={<RequireAuth><Billing /></RequireAuth>} />` repeated per route is easy to forget on a new page. Group protected routes under one guard layout route.

## Interview perspective

**"How do you implement protected routes in React Router?"** A pathless layout route with a guard component that renders `<Outlet />` if allowed and `<Navigate to="/login" replace state={{ from: location }} />` otherwise; handle the session-checking state; read `state.from` after login and navigate there with `replace`. Mention loader-based guards in data mode.

**"Authentication versus authorization in routing?"** Authentication failure → redirect to login; authorization failure → forbidden screen. Nest the role guard inside the auth guard.

**"Is a protected route secure?"** No. It runs on the client and can be bypassed; the server must check every request. A strong candidate brings this up unprompted.

**Follow-up: "What happens when the session expires while the user is on a protected page?"** The next API call returns 401; a central handler clears the user state, and the guard redirects to login with the current location as the return path.

## Practice

1. Build `AuthProvider`, `RequireAuth` and `LoginPage` with a fake `login` that resolves after 500 ms, and verify the return-to-page flow and Back behaviour.
2. Add `RequirePermission` and protect `/billing` with `billing:read`; show a 403 page for users without it, and hide the Billing menu item for them.
3. Replace `location.state` with a `redirectTo` query parameter and write a validator that rejects `https://evil.example`, `//evil.example` and `javascript:alert(1)`.
4. Using your browser's developer tools, change the user's roles in React state and confirm the admin screen appears — then explain what must stop the data from appearing.

```quiz
Q: A logged-in user refreshes `/billing` and is briefly sent to `/login`, then bounced back. What is the most likely cause?
- [ ] The login page is outside the guard
- [x] The guard treats "session not yet checked" as "signed out" and redirects before the check finishes
- [ ] `Navigate` was used without `state`
- [ ] `BrowserRouter` loses the user on refresh
> On refresh, the user starts as `null` until the session request completes. A guard without a checking state sees `null` and redirects immediately. Render a placeholder while the status is "checking" and decide only once it is known.
```

```quiz
Q: A signed-in user with the `member` role opens `/admin`. What should the route guards do?
- [ ] Redirect to `/login` with a return path
- [x] Show a "you do not have access" (403-style) screen or redirect to a safe page
- [ ] Render the admin screen and let the API calls fail
- [ ] Log the user out
> This is an authorization failure, not an authentication failure: logging in again would not help and can cause loops. A forbidden screen explains the problem. The API must still reject admin requests, but the interface should not render a broken page.
```

```quiz
Q: Why must the server still check permissions if every admin route has a client-side guard?
- [ ] Guards do not run in production builds
- [ ] React Router guards only work with `HashRouter`
- [x] The user controls the browser, can change client state or call the API directly, so client checks can be bypassed
- [ ] The server check is only needed for search engines
> Guard code runs on the user's machine; editing React state or calling the endpoint with `curl` bypasses it entirely. Only checks on the server, on every request, protect data.
```

## Quick revision {#quick-revision}

- **Protected route** = guard component as a **pathless layout route**: `<Outlet />` if allowed, `<Navigate>` if not.
- Auth state has three cases: **checking**, signed in, signed out; render a placeholder while checking.
- Redirect with `<Navigate to="/login" replace state={{ from: location }} />`; after login `navigate(from, { replace: true })`, default `"/"` when state is null.
- Keep `/login`, `/signup` and the 404 page **outside** the guard to avoid loops.
- A `redirectTo` query param survives refresh and external providers but must be validated (same-site paths only) to prevent **open redirects**.
- **Authentication** failure → login; **authorization** failure → 403 screen; nest `RequireRole`/`RequirePermission` inside `RequireAuth`.
- Prefer permissions (`billing:read`) over role names in UI checks; resource-level rules need the server's answer.
- Data mode: loader guards `throw redirect(...)` before rendering; framework mode makes it a server redirect.
- **Guards are UX, not security**: every API must authorize on the server; handle 401s globally.

## Key takeaways {#key-takeaways}

- React Router protects routes with ordinary building blocks: a layout route, `Navigate`, `useLocation` and your auth state.
- A good guard handles the loading state, uses `replace`, and remembers where the user was going.
- Authentication and authorization fail differently and deserve different responses: login versus forbidden.
- Loader guards in data mode check before rendering and avoid flashes; component guards work with any router.
- Client-side guards shape the experience; only server-side authorization on every request protects data.
