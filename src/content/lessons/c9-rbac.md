---
summary: Role-Based Access Control decides what an authenticated user may do by grouping permissions into roles. You will learn how Spring Security represents roles, authorities and scopes, how to enforce rules on methods with @PreAuthorize, when roles are not enough and attributes or ownership must decide, and how to prevent the broken-access-control bugs that top the OWASP list.
difficulty: intermediate
minutes: 65
objectives:
  - Explain the RBAC model and distinguish roles, authorities and OAuth scopes in Spring Security
  - Enable method security and write @PreAuthorize rules with SpEL, including bean references and parameters
  - Choose between RBAC, ABAC and ownership checks for a given authorization requirement
  - Detect and fix IDOR vulnerabilities by scoping data access to the caller
  - Debug method-security rules that silently do not apply
---

## Introduction

Authentication tells your application *who* is calling. It says nothing about what that person may do. A logged-in customer and a logged-in finance administrator are both authenticated; only one of them should be able to approve a refund. **Authorization** is the decision "may this caller perform this action on this resource?", and it has to be made on the server for every request, because anything the client controls — hidden buttons, disabled menu items, a role stored in browser memory — can be bypassed with a single crafted HTTP call.

The oldest and most widely used way to organise those decisions is **Role-Based Access Control (RBAC)**. Instead of attaching permissions to each user one by one, you define **roles** that match job functions (customer, support agent, finance admin), attach **permissions** to roles, and assign roles to users. When a new support agent joins, you give them one role rather than forty permissions; when support agents need a new ability, you change one role and every agent gets it.

RBAC alone does not answer every question. "Support agents can read orders" is a role rule, but "customers can read *their own* orders" depends on the relationship between the user and the specific order. Getting that second kind of rule wrong is the single most common serious web vulnerability: the Open Worldwide Application Security Project (OWASP) ranks **broken access control** first in its 2021 Top 10. This lesson teaches RBAC as Spring Security implements it, then the tools that cover what roles cannot: attribute-based rules, ownership checks, and method security.

## Before you start

- **Spring Security basics** — the filter chain, `SecurityContextHolder`, and where `Authentication` comes from. See [[c9-spring-security]].
- **Authorization follows authentication** — see [[c9-authz-after-authn]].
- **OAuth2 scopes and JWT claims** — for the scopes section. See [[c9-oauth-scopes]] and [[c9-jwt-claims]].
- **Spring AOP proxies** — method security is implemented with proxies. See [[c5-aop]].

## The intuition

Think of a hospital. Staff wear badges with a role printed on them: nurse, surgeon, pharmacist, receptionist. Doors check the badge role: the pharmacy door opens for pharmacists, the operating theatre for surgeons and nurses. Nobody programs a door with a list of individual names. That is RBAC: the door (an endpoint) checks the role (a group of permissions), not the person.

Now consider patient records. A nurse may read records — but only for patients on her ward. The badge says "nurse"; the decision also needs "which ward is this nurse on" and "which ward is this patient on". That is an **attribute-based** decision. And a patient may read only *their own* record — an **ownership** decision. A hospital that checked only badges would let any nurse read every patient's file in the country. Most real breaches of access control look exactly like that: the role check was present, and the per-record check was missing.

## The RBAC model

In its classic form (the NIST RBAC model), RBAC has three sets and two assignments: **users**, **roles** and **permissions**; users are assigned to roles, and roles are assigned permissions. A user's effective permissions are the union of the permissions of all their roles. Authorization asks whether that union contains the permission required by the action.

Two refinements matter in practice. **Role hierarchies** let one role inherit another: an admin can do everything a support agent can, plus more, without repeating the support permissions. **Separation of duties** forbids certain role combinations: the person who creates a supplier payment should not also be able to approve it. RBAC makes these rules auditable — an auditor can read a role-permission matrix — which is a large part of why regulated industries adopt it.

A small e-commerce matrix shows the shape:

| Permission | CUSTOMER | SUPPORT | FINANCE | ADMIN |
|---|---|---|---|---|
| `orders:read:own` | yes | | | |
| `orders:read:any` | | yes | yes | yes |
| `orders:refund` | | | yes | yes |
| `users:manage` | | | | yes |

## Roles, Authorities & Scopes {#c9-roles-authorities-scopes}

Spring Security has one underlying concept for "something this caller is allowed to do": the **`GrantedAuthority`**, an object whose `getAuthority()` returns a string. Roles, fine-grained permissions and OAuth scopes are all represented as authorities; the differences are naming conventions and where the strings come from. Understanding those conventions explains most "why does `hasRole` never match?" bugs.

### Authorities are strings

After authentication, `Authentication.getAuthorities()` returns a collection such as `[ROLE_SUPPORT, orders:read:any]`. Every authorization check — in URL rules or in `@PreAuthorize` — compares against these strings. Spring does not know what "SUPPORT" means; it only compares text.

### Roles are authorities with a `ROLE_` prefix

A **role** in Spring Security is an authority whose string starts with `ROLE_`. The helper methods hide the prefix:

| Check | Looks for authority |
|---|---|
| `hasRole("ADMIN")` | `ROLE_ADMIN` |
| `hasAnyRole("ADMIN", "SUPPORT")` | `ROLE_ADMIN` or `ROLE_SUPPORT` |
| `hasAuthority("orders:refund")` | `orders:refund` exactly |
| `hasAuthority("ROLE_ADMIN")` | `ROLE_ADMIN` exactly |

So `hasRole("ADMIN")` and `hasAuthority("ROLE_ADMIN")` are equivalent. In the URL DSL (`authorizeHttpRequests`), passing `hasRole("ROLE_ADMIN")` fails at startup with an error telling you the prefix is added automatically. When you create users with `User.withUsername("ann").roles("ADMIN")`, Spring adds the prefix; with `.authorities("ADMIN")`, it does not, and `hasRole("ADMIN")` will never match. That mismatch is the most common role bug in Spring applications.

Why distinguish at all? Convention: roles name *job functions* (coarse), plain authorities name *permissions* (fine). Many teams use both — users get roles, roles expand into permission authorities at login, and code checks permissions. Checking `hasAuthority("orders:refund")` rather than `hasRole("FINANCE")` means a new role that should refund (say, `SENIOR_SUPPORT`) needs only a matrix change, not a code change.

### Role hierarchies

A `RoleHierarchy` bean declares inheritance so `ROLE_ADMIN` implies `ROLE_SUPPORT`:

```java title="RoleConfig.java (excerpt)"
@Bean
static RoleHierarchy roleHierarchy() {
    // Spring Security 6.3+ factory; older 6.x uses new RoleHierarchyImpl() + setHierarchy.
    return RoleHierarchyImpl.fromHierarchy("""
        ROLE_ADMIN > ROLE_FINANCE
        ROLE_ADMIN > ROLE_SUPPORT
        """);
}
```

Method security picks up a `RoleHierarchy` bean, and recent 6.x versions apply it to `authorizeHttpRequests` too. Keep hierarchies shallow: every `>` widens what a role can reach, and a deep tree makes it hard to answer "what can an admin actually do?"

### OAuth scopes are something else

An **OAuth scope** describes what a *client application* is allowed to do on behalf of a user, as consented when the token was issued: `orders.read`, `profile`. Scopes limit the *token*, not the person. A user who is an admin may use a third-party reporting app that was only granted `orders.read`; that token must not be able to refund orders, even though the user could in the main application.

Spring's resource server turns scopes into authorities with a `SCOPE_` prefix (`SCOPE_orders.read`), checked with `hasAuthority("SCOPE_orders.read")`. Roles, if your authorization server issues them, arrive in a separate claim and need mapping to `ROLE_` authorities (shown in [[c9-resource-server-jwt]]). A sound API often checks both: the token must carry the scope *and* the user must hold the role or permission. See [[c9-oauth-roles]] for how authorization servers model roles.

> [!NOTE] Roles in a token go stale
> If roles are embedded in a JWT, demoting a user takes effect only when their token expires. Short access-token lifetimes, or looking roles up server-side for sensitive operations, bound that window. See [[c9-short-lived-access-tokens]].

## @EnableMethodSecurity {#c9-method-security-enable}

**`@EnableMethodSecurity`** is the annotation that switches on **method security** in Spring Security 6: the ability to put authorization rules directly on Spring bean methods with annotations such as `@PreAuthorize`. URL rules in the filter chain answer "may this caller hit `/orders/**`?"; method security answers "may this caller run `OrderService.refund(...)`?", which is closer to the business action and survives being called from a controller, a message listener or a scheduled job.

```java title="MethodSecurityConfig.java"
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration
@EnableMethodSecurity   // prePostEnabled = true by default
public class MethodSecurityConfig {}
```

It replaced `@EnableGlobalMethodSecurity` (deprecated in 6.0). The differences matter when reading older code: the new annotation enables `@PreAuthorize`, `@PostAuthorize`, `@PreFilter` and `@PostFilter` **by default** (`prePostEnabled = true`), while `@Secured` (`securedEnabled`) and the JSR-250 annotations such as `@RolesAllowed` (`jsr250Enabled`) remain opt-in. Internally it uses the `AuthorizationManager` API rather than the old voters.

### How it works: a proxy

Method security is implemented with Spring AOP. For every bean with a secured method, Spring creates a **proxy** that wraps the bean. A call from outside goes to the proxy, which evaluates the rule, throws `AccessDeniedException` if it fails, and only then calls the real method.

```mermaid title="A call through a method-security proxy"
sequenceDiagram
  participant C as OrderController
  participant P as OrderService proxy
  participant S as OrderService
  C->>P: refund(42)
  P->>P: evaluate @PreAuthorize against Authentication
  alt allowed
    P->>S: refund(42)
    S-->>C: result
  else denied
    P-->>C: AccessDeniedException
  end
```

The proxy explains the classic pitfalls:

- **Self-invocation bypasses security.** If `OrderService.bulkRefund()` calls `this.refund(id)`, the call never goes through the proxy, so `refund`'s `@PreAuthorize` does not run. Put the check on the entry method, or move the secured method to another bean. See [[c5-aop]].
- **Only Spring beans are protected.** An object created with `new` has no proxy.
- **Non-public and final methods** are not intercepted by proxies in the usual configuration.

When the exception escapes a controller, `ExceptionTranslationFilter` turns it into 403 (or 401 for an anonymous caller). A broad `@ExceptionHandler(Exception.class)` in a `@ControllerAdvice` can catch it first and return 500 — or worse, 200 with an error body. Let `AccessDeniedException` propagate, or handle it explicitly with a 403.

> [!MISTAKE] Enabling method security but annotating nothing
> `@EnableMethodSecurity` protects only methods that carry annotations. A new endpoint without `@PreAuthorize` is protected only by whatever URL rules apply. Keep a default-deny URL rule (`anyRequest().authenticated()`) as a safety net, and add a test that fails if a controller method lacks a security annotation, if your team relies on method security.

## @PreAuthorize & SpEL {#c9-preauthorize-spel}

**`@PreAuthorize`** puts an authorization rule on a method, written in the **Spring Expression Language (SpEL)**. Before the method runs, Spring evaluates the expression with the current `Authentication` and the method's arguments in scope; if it evaluates to `false`, the method is not called and an `AccessDeniedException` is thrown. It requires method security to be enabled with `@EnableMethodSecurity`.

### The built-in vocabulary

Inside the expression you can use:

| Expression | Meaning |
|---|---|
| `hasRole('X')`, `hasAnyRole(...)` | Caller has `ROLE_X` (respecting any role hierarchy) |
| `hasAuthority('a')`, `hasAnyAuthority(...)` | Caller has that exact authority |
| `isAuthenticated()`, `isAnonymous()`, `permitAll`, `denyAll` | Authentication state |
| `authentication` | The `Authentication` object itself |
| `principal` | `authentication.getPrincipal()` — a `Jwt`, `UserDetails`, etc. |
| `#name` | A method parameter by name |
| `@beanName.method(...)` | Call any Spring bean |

```java title="OrderService.java (excerpt)"
@Service
public class OrderService {

    @PreAuthorize("hasAuthority('orders:read:any')")
    public List<Order> search(String query) { ... }

    @PreAuthorize("hasAuthority('orders:refund') and #amountCents <= 50_000")
    public void refund(long orderId, long amountCents) { ... }

    @PreAuthorize("hasRole('ADMIN') or @orderAccess.isOwner(#orderId, authentication)")
    public Order get(long orderId) { ... }
}
```

The second rule mixes a permission with an argument: refunds above 500.00 are denied even for finance staff (larger ones might go through a separate approval method). The third delegates the ownership question to a bean, which is the clean way to express anything more than a line long — the bean is plain Java, unit-testable, and can call repositories.

```java title="OrderAccess.java"
@Component("orderAccess")
public class OrderAccess {
    private final OrderRepository orders;
    public OrderAccess(OrderRepository orders) { this.orders = orders; }

    public boolean isOwner(long orderId, Authentication auth) {
        return orders.existsByIdAndOwnerId(orderId, auth.getName());
    }
}
```

### Parameter names need `-parameters`

`#orderId` works only if Spring can discover parameter names at runtime. Since Spring Framework 6.1, the only supported source is bytecode compiled with javac's `-parameters` flag. Spring Boot's Maven and Gradle plugins set it for you; a hand-rolled build that omits it makes `#orderId` evaluate to `null`, so an ownership check may fail for everyone — or, with a careless expression, pass. You can avoid the dependency by annotating the parameter (`@P("orderId")` from Spring Security).

### @PostAuthorize, @PreFilter and @PostFilter

**`@PostAuthorize`** runs *after* the method and can inspect its result as `returnObject`:

```java title="Checking the loaded object"
@PostAuthorize("returnObject.ownerId == authentication.name")
public Order load(long id) { ... }
```

This is convenient when ownership is only known after loading, but note the method has already run: never use it on methods with side effects, because a denied call still performed its work. **`@PostFilter`** removes elements from a returned collection for which the expression (using `filterObject`) is false; **`@PreFilter`** does the same to a collection argument. `@PostFilter` filters in memory after loading everything, so for large result sets it is both slow and paginates incorrectly; prefer a query that loads only permitted rows.

### Keeping SpEL maintainable

SpEL strings are not checked by the compiler. A typo in a bean name fails at call time, and a typo in an authority name (`orders:refnud`) fails *closed* silently — nobody can refund, and no error explains why. Teams manage this by keeping expressions short, moving logic into beans, and defining **meta-annotations**:

```java title="A reusable annotation"
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAuthority('orders:refund')")
public @interface CanRefund {}
```

Then `@CanRefund` on a method is self-documenting and the string lives in one place.

## Attribute-Based Access Control {#c9-abac}

**Attribute-Based Access Control (ABAC)** decides access by evaluating a policy over **attributes** — properties of the user (department, clearance level, region, employment type), the resource (owner, classification, tenant, status), the action (read, approve) and the environment (time of day, network, device). Where RBAC asks "does the user have a role that grants this?", ABAC asks "do these attributes satisfy the policy?", for example: *a user may approve an expense if they are in the same department, their approval limit is at least the amount, and they did not submit it themselves*.

### Why roles stop being enough

Imagine expressing that expense rule with roles alone. You would need `APPROVER_SALES_UP_TO_1000`, `APPROVER_SALES_UP_TO_10000`, `APPROVER_ENGINEERING_UP_TO_1000`, and so on — one role per combination of department and limit. This is **role explosion**: the number of roles grows with the product of the attributes, and the role matrix stops being understandable, which defeats RBAC's main benefit. And "did not submit it themselves" cannot be a role at all; it depends on the specific expense.

ABAC handles both by computing the decision from data at request time. Roles do not disappear — a role is simply one attribute among others — so in practice systems use RBAC for coarse capabilities and attributes for the fine conditions.

### ABAC in Spring

For a small number of rules, a policy bean called from `@PreAuthorize` is ABAC:

```java title="ExpensePolicy.java (excerpt)"
@Component("expensePolicy")
public class ExpensePolicy {
    public boolean canApprove(Expense e, Authentication auth) {
        Employee me = directory.lookup(auth.getName());
        return me.department().equals(e.department())
            && me.approvalLimitCents() >= e.amountCents()
            && !e.submittedBy().equals(me.id());     // separation of duties
    }
}
```

```java title="Using the policy"
@PreAuthorize("@expensePolicy.canApprove(#expense, authentication)")
public void approve(Expense expense) { ... }
```

Spring Security also defines a `PermissionEvaluator` interface used by `hasPermission(#target, 'approve')` in SpEL; it is a standard hook for the same idea, with one implementation per application.

### Policy engines

When many services must share policies, or non-developers must review them, teams externalise them to a policy engine: **Open Policy Agent (OPA)** with its Rego language, or **Cedar** (an open-source policy language created by AWS). The service sends a request describing the principal, action, resource and context; the engine returns allow or deny. This centralises and versions policy, at the cost of a network hop or sidecar per decision, a new language to learn, and the need to send the engine every attribute it needs.

| | RBAC | ABAC |
|---|---|---|
| Decision based on | Role membership | Any attributes and relationships |
| Auditability | High — read the matrix | Lower — must read policies |
| Expressiveness | Coarse | Fine, contextual |
| Typical failure | Role explosion, over-broad roles | Complex policies nobody can review, missing attributes |
| Good fit | Admin consoles, internal tools, stable job functions | Multi-department rules, data classification, tenant-aware SaaS |

A missing attribute is a design question: if the employee directory is down, does `canApprove` deny or allow? It must deny. Authorization should **fail closed**; see [[c9-fail-closed]].

## Domain-Level Ownership Checks {#c9-domain-ownership}

A **domain-level ownership check** verifies that the specific object a request touches belongs to (or is shared with) the caller — that order 102 is actually Alice's before Alice can read it. It is the authorization rule that roles cannot express, because the answer depends on a relationship stored in your data, not on anything in the user's token. Ownership is the most common resource-level rule in consumer applications: users manage their own orders, documents, addresses and payment methods, and must never see anyone else's.

### Where to check

There are three places to put the check, and the best answer is usually the data layer:

1. **In a `@PreAuthorize` bean** (`@orderAccess.isOwner(#id, authentication)`), as shown earlier. Clear and declarative, but it costs an extra query and the method then loads the order again.
2. **After loading**, with `@PostAuthorize` or an explicit `if` in the service. Works for any rule, but it is easy to forget on one code path.
3. **In the query itself**: `findByIdAndOwnerId(id, currentUserId)`. A row that does not belong to the caller is simply not found. There is no separate check to forget, and list endpoints get the same protection (`findAllByOwnerId`), which `@PreAuthorize` on a single id cannot give.

The following program shows the difference between a role-only check and a scoped lookup. It runs on its own; the `scoped` method plays the role of a repository query filtered by owner.

```java title="OwnershipDemo.java"
import java.util.*;

public class OwnershipDemo {
    record Order(long id, String owner, int totalCents) {}
    record User(String name, Set<String> authorities) {}

    static final Map<Long, Order> ORDERS = Map.of(
        101L, new Order(101, "alice", 4_999),
        102L, new Order(102, "bob", 12_000));

    // Role check only: any customer can read any order by changing the id (IDOR).
    static Optional<Order> roleOnly(User u, long id) {
        if (!u.authorities().contains("orders:read")) throw new SecurityException("403");
        return Optional.ofNullable(ORDERS.get(id));
    }

    // Role check plus ownership, scoped like findByIdAndOwner(id, owner).
    static Optional<Order> scoped(User u, long id) {
        if (!u.authorities().contains("orders:read")) throw new SecurityException("403");
        boolean support = u.authorities().contains("orders:read:any");
        return Optional.ofNullable(ORDERS.get(id))
            .filter(o -> support || o.owner().equals(u.name()));
    }

    public static void main(String[] args) {
        User alice = new User("alice", Set.of("orders:read"));
        User agent = new User("sam", Set.of("orders:read", "orders:read:any"));
        System.out.println("roleOnly alice->102: " + roleOnly(alice, 102));
        System.out.println("scoped   alice->101: " + scoped(alice, 101));
        System.out.println("scoped   alice->102: " + scoped(alice, 102));
        System.out.println("scoped   sam->102:   " + scoped(agent, 102));
    }
}
```

```output
roleOnly alice->102: Optional[Order[id=102, owner=bob, totalCents=12000]]
scoped   alice->101: Optional[Order[id=101, owner=alice, totalCents=4999]]
scoped   alice->102: Optional.empty
scoped   sam->102:   Optional[Order[id=102, owner=bob, totalCents=12000]]
```

The first line is the vulnerability: Alice has the right *permission* and receives Bob's order. The scoped version returns her own order, nothing for Bob's, and lets a support agent with `orders:read:any` see any order — RBAC and ownership working together. In a real service, `Optional.empty()` becomes a 404.

### 404 or 403?

When a user asks for an object they may not see, returning **404 Not Found** avoids confirming that the id exists, which matters when ids are guessable or the existence itself is sensitive (does user 5531 have an account at this clinic?). Returning **403 Forbidden** is clearer for objects the user can know about but not change — a teammate's document they can read but not edit. Pick one rule per resource type and apply it consistently.

### Where the user id comes from

The owner id must come from the authenticated principal — `authentication.getName()` or the JWT `sub` claim — never from the request body, a query parameter or a header the client controls. An endpoint like `GET /orders?userId=42` that trusts `userId` is an ownership check with the attacker filling in the answer.

In multi-tenant systems the same idea applies one level up: every query is scoped by `tenant_id` taken from the token, and roles are scoped per tenant, so an admin of tenant A has no rights in tenant B. Database row-level security in PostgreSQL can enforce this as a second line of defense.

## Broken Access Control & IDOR {#c9-broken-access-control}

**Broken access control** is any flaw that lets a user act outside their intended permissions: reading other users' data, modifying records they should only view, reaching admin functions, or escalating their own role. It is ranked first in the OWASP Top 10 (2021) because it is common, easy to exploit with nothing more than an HTTP client, and invisible to automated scanners that do not understand who should own what. See [[c9-owasp-broken-access-control]] for the OWASP framing.

The best-known form is **Insecure Direct Object Reference (IDOR)**: the application exposes an internal identifier (`/api/invoices/8812`) and returns the object to anyone authenticated, without checking that the caller may access *that* object. The attacker logs in with their own account, sees `/api/invoices/8812`, and tries 8811, 8810 and so on. Every successful response is someone else's invoice. `OwnershipDemo`'s `roleOnly` method above is an IDOR.

### The common shapes

- **IDOR on read**: `GET /orders/{id}` without ownership filtering.
- **IDOR on write**: `PUT /addresses/{id}` updates any address; `DELETE /cards/{id}` removes anyone's card.
- **Mass assignment**: a `PATCH /users/me` that binds the whole JSON body to the entity lets a user send `"role": "ADMIN"` or `"ownerId": 7`. Bind requests to DTOs that contain only the fields a user may change.
- **Missing function-level checks**: `/admin/export` hidden from the menu but reachable by any logged-in user.
- **Trusting client-supplied identity**: `X-User-Id` headers, `userId` in the body, or roles read from an unsigned cookie.
- **Forced browsing and method confusion**: `GET` protected but `POST` to the same path not, or a rule for `/admin` that misses `/admin/`.
- **Cross-tenant access**: correct ownership inside a tenant but no tenant filter, so ids from another tenant work.

### Why unguessable ids are not a fix

Switching from sequential ids to UUIDs makes enumeration harder, which is worthwhile, but it is not access control. UUIDs leak through shared links, logs, emails, browser history and other API responses. If the server would hand the object to anyone holding its id, the id has become a password that was never treated as one. The fix is always a server-side check that ties the object to the caller.

### A defense checklist

1. **Default deny**: every endpoint requires authentication unless explicitly public; every sensitive method has an explicit rule.
2. **Check on the server, per request, per object**: role or permission for the function, ownership or policy for the object.
3. **Scope queries by the caller** (`...AndOwnerId`, tenant filters) so lists and single reads are both protected.
4. **Take identity only from the verified principal.**
5. **Bind input to narrow DTOs** so users cannot set fields they should not control.
6. **Test with two users**: for every endpoint, an automated test where user B tries user A's id and expects 404 or 403. This one test pattern catches most IDORs before release.
7. **Log denials** with user, action and resource id (not secrets); a single account producing hundreds of 404s on sequential ids is an attack in progress.

> [!INTERVIEW] "We use JWT with roles, so we're secure"
> Interviewers probe this. Roles in a verified token answer *what kind of user* this is. They say nothing about whether invoice 8812 belongs to them. A strong answer separates function-level authorization (roles, scopes) from object-level authorization (ownership, policy) and says where each is enforced.

## In real systems

A typical Spring service enforces authorization in layers. The filter chain requires authentication everywhere and may restrict whole areas (`/admin/**` to `ROLE_ADMIN`). Services carry `@PreAuthorize` with permission authorities for each business action. Repositories scope queries by owner and tenant. For organisations with complex rules, a policy engine answers ABAC questions, often called from a policy bean so the Spring code still reads as `@PreAuthorize("@policy.allows(...)")`.

Role management becomes an operational process: who can grant `ADMIN`, with what approval, logged where. Role changes should take effect quickly — short token lifetimes or server-side role lookups for sensitive actions — and the permission catalogue should be documented so the role matrix can be audited. Least privilege applies to people and services alike: a reporting job gets `orders:read:any`, not `ADMIN`.

## Trade-offs and alternatives

RBAC is simple to explain, simple to audit and fast to evaluate — a set lookup. Its limits are coarseness and role explosion when the organisation has many dimensions. ABAC is expressive and handles context, but policies are harder to review and depend on attribute data being available and correct. **Access Control Lists (ACLs)** attach an explicit list of users and rights to each object (as file systems and Google Docs sharing do); they model sharing well but are heavy to store and query at scale. **Relationship-based access control (ReBAC)**, popularised by Google's Zanzibar paper and systems inspired by it, computes access from a graph of relationships ("member of team that owns folder that contains document"), suiting collaboration products.

Most production systems combine them: RBAC for capabilities, ownership or ReBAC for objects, and a few attribute conditions where the business needs them.

## Common mistakes

- **Hiding UI elements instead of enforcing on the server.** The API is reachable without the UI.
- **Mixing `roles()` and `authorities()`** so `hasRole` checks `ROLE_ADMIN` while the user holds `ADMIN`.
- **Self-invocation** inside a service bypassing `@PreAuthorize`.
- **Catching `AccessDeniedException` in a generic exception handler** and returning 500 or 200.
- **Role check without object check** — the IDOR pattern.
- **Reading the user id from the request** instead of the principal.
- **`@PostFilter` on large queries**, which loads everything and breaks pagination.
- **Using `@PostAuthorize` on a method with side effects.**

## Interview perspective

**"Design authorization for an e-commerce admin panel."** Start with a role matrix tied to job functions, express checks as permissions rather than roles, enforce with method security, add ownership for customer-facing endpoints, and describe the role-grant workflow and audit log. Mention separation of duties for refunds.

**"RBAC vs ABAC?"** RBAC: permissions grouped into roles, auditable, coarse. ABAC: policy over attributes of user, resource, action and environment; expressive, harder to audit. Most systems use RBAC plus attribute or ownership checks. Role explosion is the signal to add attributes.

**"How would you find IDORs in an existing API?"** Two test accounts, every endpoint that takes an id, try the other account's ids for every HTTP method; review repositories for unscoped `findById`; review DTO binding for mass assignment.

**"`hasRole` vs `hasAuthority`?"** `hasRole('X')` checks `ROLE_X`; `hasAuthority` checks the exact string. Scopes from a JWT arrive as `SCOPE_x` and need `hasAuthority`.

## Practice

1. Draw a role-permission matrix for a blogging platform with readers, authors, editors and admins. Express "authors may edit their own drafts; editors may edit any draft" using a permission plus an ownership check.
2. Extend `OwnershipDemo` with a `delete` method and a tenant field on `Order`, so a support agent can read any order *in their tenant only*. Print the results for a cross-tenant attempt.
3. Write a `@PreAuthorize` rule allowing a refund if the caller has `orders:refund` and the amount is at most their limit, where the limit comes from a bean method `@limits.forUser(authentication)`.
4. Review this endpoint and list every access-control problem: `@PutMapping("/users/{id}") User update(@PathVariable long id, @RequestBody User body)` with no annotations.

```quiz
Q: A user was created with `.authorities("ADMIN")`. An endpoint is protected with `hasRole('ADMIN')`. What happens?
- [ ] Access is granted, because the names match
- [x] Access is denied, because `hasRole('ADMIN')` looks for the authority `ROLE_ADMIN`
- [ ] Spring Security fails at startup
- [ ] Access is granted only if a role hierarchy is defined
> `hasRole` prepends `ROLE_`. The user holds the plain string `ADMIN`, which matches `hasAuthority('ADMIN')` but not `hasRole('ADMIN')`. Creating the user with `.roles("ADMIN")` adds the prefix and would match.
```

```quiz
Q: `OrderService.bulkRefund()` loops over ids and calls `this.refund(id)`, which has `@PreAuthorize("hasAuthority('orders:refund')")`. `bulkRefund` has no annotation. A caller without that authority invokes `bulkRefund`. What happens?
- [ ] Each `refund` call throws `AccessDeniedException`
- [x] All refunds run, because the internal call does not pass through the security proxy
- [ ] `bulkRefund` inherits the annotation from `refund`
- [ ] Spring rejects the configuration at startup
> Method security is applied by a proxy around the bean. `this.refund(id)` calls the real object directly, skipping the proxy and its check. Put the rule on `bulkRefund`, or call `refund` through another bean.
```

```quiz
Q: Which change actually fixes an IDOR on `GET /invoices/{id}`?
- [ ] Switching invoice ids from sequential numbers to UUIDs
- [ ] Hiding other users' invoice links in the UI
- [x] Loading the invoice with a query filtered by the authenticated user's id, returning 404 when nothing matches
- [ ] Requiring the role `ROLE_CUSTOMER` on the endpoint
> UUIDs only make ids harder to guess and still leak through links and logs; hiding links changes nothing on the server; a role check confirms what kind of user is calling but not whether this invoice is theirs. Scoping the query ties the object to the verified caller.
```

## Quick revision {#quick-revision}

- RBAC: users → roles → permissions; role hierarchies; separation of duties; auditable matrix.
- Spring: everything is a `GrantedAuthority` string. Role = `ROLE_` prefix. `hasRole('X')` ≡ `hasAuthority('ROLE_X')`. `.roles()` adds the prefix, `.authorities()` does not.
- Scopes limit the token/client (`SCOPE_x`); roles describe the user. Check both where relevant. Token roles are stale until expiry.
- `@EnableMethodSecurity` (6.x): pre/post annotations on by default; `@Secured`, JSR-250 opt-in; proxy-based — no self-invocation, beans only, public methods.
- `@PreAuthorize` SpEL: `hasRole`, `hasAuthority`, `authentication`, `principal`, `#param` (needs `-parameters`), `@bean.method(...)`. `@PostAuthorize` uses `returnObject` (method already ran). `@PostFilter` filters in memory.
- ABAC: policies over user, resource, action, environment attributes; cures role explosion; policy beans, `PermissionEvaluator`, OPA, Cedar; fail closed.
- Ownership: prefer query scoping (`findByIdAndOwnerId`); identity from the principal only; 404 to hide existence.
- Broken access control is OWASP #1 (2021). IDOR = object id without per-object check. UUIDs are not a fix. Test with two users.

## Key takeaways {#key-takeaways}

- Authorization must be enforced on the server for every request; anything in the client is a suggestion.
- In Spring Security roles, permissions and scopes are all authority strings, and most bugs come from prefix mismatches.
- Method security puts rules next to business actions, but only calls that go through the Spring proxy are checked.
- Roles answer "what kind of user is this"; ownership and attribute checks answer "may they touch this object", and both are needed.
- The reliable fix for IDOR is to scope data access by the authenticated caller, verified by tests that use a second account.
