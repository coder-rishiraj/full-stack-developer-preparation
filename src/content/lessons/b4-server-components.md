---
summary: React Server Components run only on the server, can read data directly while rendering, and never ship their code to the browser; Client Components handle interactivity. You will learn how the two kinds fit together, what can cross the boundary between them, how data fetching, streaming and Server Actions work in this model, and what it does to bundle size.
difficulty: advanced
minutes: 75
objectives:
  - Explain what Server Components are and how they differ from SSR and from Client Components
  - Decide whether a component should be a Server or Client Component and place 'use client' boundaries well
  - Predict which values can be passed from Server to Client Components and fix serialization errors
  - Fetch data in Server Components without waterfalls and stream slow parts with Suspense
  - Explain how Server Actions are invoked and secure them as public endpoints
  - Estimate the bundle-size effect of moving a component between server and client
---

## Introduction

In a classic React app — client-rendered or [[b4-ssr|server-rendered]] — every component ships to the browser. A product page whose description is rendered from Markdown sends the Markdown parser to every visitor, even though the description never changes after load. A dashboard that reads from a database needs an API endpoint, a client-side fetch, a loading state and an effect, just to show a table. Even with SSR, all of that code still downloads and [[b4-hydration|hydrates]].

**React Server Components (RSC)** change the unit of decision from "the page" to "the component". A **Server Component** runs only on the server — at request time, or at build time for static pages. It can be an `async` function that reads a database or file directly while rendering, and its code is **never included in the client bundle**. What it sends to the browser is its *output*: a description of the rendered tree. A **Client Component** is an ordinary React component with state, effects and event handlers; it is marked with the `'use client'` directive and ships to the browser as before.

The two kinds compose in one tree. Server Components do the data-heavy, non-interactive work; Client Components are the interactive islands inside them.

Server Components are a React feature that needs framework and bundler support. They are stable for frameworks as of React 19. In practice most developers use them through the **Next.js App Router**, where components are Server Components by default; React Router and other frameworks have been adding support. The examples in this lesson use Next.js file conventions where a file name is needed, and all of them need such a framework to run — they cannot run as standalone snippets.

> [!IMPORTANT] Server Components are not SSR
> SSR is about *when and where HTML is produced* for the first load. Server Components are about
> *which components run where, ever*. Client Components are still server-rendered to HTML on the
> first load in Next.js; Server Components also run when the page is navigated to on the client,
> without producing an HTML document. The two techniques are usually used together.

## Before you start

- [[b4-ssr]] and [[b4-hydration]] — the first-load HTML and hydration that Server Components build on.
- [[b4-suspense]] — boundaries for loading states and streaming.
- [[b4-use-hook]] — `use(promise)` reads a promise in a Client Component.
- [[b4-actions]] and [[b4-form-actions]] — React 19 Actions, which Server Actions plug into.
- [[b4-code-splitting]] — how bundlers decide what code reaches the browser.

## The intuition

A restaurant has a kitchen and a dining room. The kitchen (server) has the pantry, the knives and the recipes; diners never see them. It sends out finished dishes. The dining room (client) has things diners operate themselves: the salt shaker, the drinks menu, the call button. A dish can come out of the kitchen with a salt shaker on the plate — a Server Component can render a Client Component inside its output — but a diner cannot walk into the kitchen and start cooking. Food goes one way; requests go back through the waiter (Server Actions).

The analogy also explains the boundary rules: only things that can be carried on a plate cross from kitchen to table (serializable values), and the pantry key (a database password) never leaves the kitchen.

## How Server Components work

Here is the lifecycle of a request to `/products/42` in an RSC app.

1. **The server renders the Server Component tree.** Async Server Components await their data. When the renderer reaches a Client Component, it does not run it there as part of this step; it records a **reference** — "the client component exported from `AddToCart.tsx`, with these props".
2. **The result is serialized into the RSC payload**, a streaming format (React's internal "Flight" protocol) that describes the rendered elements, text, the serialized props, and references to client component modules.
3. **On a first page load**, the framework also server-renders that payload to HTML (SSR), including the Client Components, so the browser gets real content. The RSC payload is embedded in the page.
4. **In the browser**, React loads the JavaScript for the referenced Client Components only, reconstructs the tree from the payload, and hydrates. Server Component code never arrives.
5. **On client-side navigation**, the browser requests just the RSC payload for the new route — no HTML document — and React merges it into the current tree, preserving the state of Client Components that remain on screen.

```mermaid title="Server and client roles in an RSC request"
flowchart LR
    A["Server Components run (async, DB access)"] --> B["RSC payload: elements + client references + props"]
    B --> C["First load: SSR to HTML"]
    B --> D["Browser: load client component JS"]
    C --> D
    D --> E["Hydrate client components only"]
```

A minimal page in the Next.js App Router looks like this:

```tsx title="app/products/[id]/page.tsx"
import { db } from '@/lib/db';
import { AddToCart } from './AddToCart';

// A Server Component: async, reads the database directly, ships no JS.
export default async function ProductPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  const product = await db.product.findUnique({ where: { id } });
  if (!product) return <p>Not found</p>;

  return (
    <main>
      <h1>{product.name}</h1>
      <p>{product.description}</p>
      <AddToCart productId={product.id} price={product.price} />
    </main>
  );
}
```

```tsx title="app/products/[id]/AddToCart.tsx"
'use client';

import { useState } from 'react';

// A Client Component: has state and an event handler, so it ships to the browser.
export function AddToCart({ productId, price }: { productId: string; price: number }) {
  const [qty, setQty] = useState(1);
  return (
    <div>
      <button onClick={() => setQty(qty + 1)}>Quantity: {qty}</button>
      <p>Total: ${(price * qty).toFixed(2)} for item {productId}</p>
    </div>
  );
}
```

The page's database client, query and markup stay on the server. The browser downloads only `AddToCart` and React itself. There is no API route, no `useEffect` fetch and no loading state for the product data: the data was available during render.

## Client Components {#b4-client-components}

A **Client Component** is a React component whose code is sent to the browser, where it can use state, effects, event handlers, context, refs and browser APIs. It is what every React component was before Server Components existed; the new name only distinguishes it from server-only components.

In an RSC framework, a component becomes a Client Component when its module is part of the client bundle: either its file starts with [[b4-use-client|`'use client'`]], or it is imported by a file that does. Everything a Client Component imports is treated as client code too.

### What Client Components can do

- Hold state with `useState` and `useReducer`, and run effects with `useEffect`.
- Respond to events: `onClick`, `onChange`, `onSubmit` with JavaScript handlers.
- Read and provide context with `createContext` and `useContext`.
- Use browser APIs: `window`, `localStorage`, `IntersectionObserver`, geolocation.
- Use client-side libraries such as charting, animation, drag-and-drop or rich-text editors, which depend on these features.

### Two facts beginners often miss

**Client Components still render on the server for the first load.** In Next.js, a Client Component is server-rendered to HTML like any SSR component, then hydrated. "Client" means "also runs in the browser", not "only runs in the browser". So the hydration rules apply: no `window` access during render, no non-deterministic output (see [[b4-hydration-mismatches]]).

**Client Components can render Server Components passed to them as props.** A Client Component cannot *import* a Server Component (the import would pull server code into the browser bundle), but it can receive already-rendered server output as `children` or another prop:

```tsx title="app/Sidebar.tsx"
'use client';

import { useState, type ReactNode } from 'react';

export function Sidebar({ children }: { children: ReactNode }) {
  const [open, setOpen] = useState(true);
  return (
    <aside>
      <button onClick={() => setOpen(!open)}>{open ? 'Hide' : 'Show'}</button>
      {open && children}
    </aside>
  );
}
```

```tsx title="app/layout.tsx"
import { Sidebar } from './Sidebar';
import { RecentOrders } from './RecentOrders'; // a Server Component

export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <>
      <Sidebar>
        <RecentOrders /> {/* rendered on the server, passed as a slot */}
      </Sidebar>
      {children}
    </>
  );
}
```

`RecentOrders` runs on the server; its output travels in the payload as the `children` prop of `Sidebar`. The sidebar's toggle is interactive, yet the orders list adds no JavaScript. This **slot pattern** (also called "composition" or "donut" pattern) is the main tool for keeping interactive wrappers from dragging their contents into the client bundle.

### Context providers

Context does not work in Server Components, so providers (theme, auth session, query client) must be Client Components. The usual arrangement is a small `Providers` client component that takes `children`, placed in the root layout. Because the rest of the tree arrives as `children`, wrapping the whole app in a client provider does **not** turn the pages inside into Client Components.

## Server vs Client Components {#b4-server-vs-client-components}

Choosing between a Server and a Client Component is a decision about **where code runs and what it needs**. The default in RSC frameworks is Server; you opt into Client only for the parts that need the browser.

| Capability | Server Component | Client Component |
|---|---|---|
| `async` component, `await` in render | Yes | No (use `use()` with a promise passed in) |
| Direct database, file system, secret access | Yes | No |
| `useState`, `useReducer`, `useEffect`, `useRef` | No | Yes |
| Event handlers (`onClick`) | No (no JS runs in the browser for it) | Yes |
| Context (`useContext`) | No | Yes |
| Browser APIs (`window`, `localStorage`) | No | Yes (in effects and handlers) |
| Code sent to the browser | Never | Yes, with its imports |
| Re-runs when | The route is requested or refreshed | State, props or context change in the browser |
| Can import the other kind | Yes, it can render Client Components | No, it can only receive Server Components as props |

### How to decide

Ask what the component needs:

- **Needs interactivity or browser APIs** (state, effects, handlers, context, a browser-only library) → Client Component.
- **Needs server resources** (database, secrets, file system, large server-only libraries) → Server Component.
- **Needs neither** — static markup computed from props → Server Component by default, because it costs nothing on the client. If it is also used inside Client Components, it simply becomes client code there; such "shared" components work in both environments as long as they use no server-only or client-only features.
- **Needs both** → split it. Fetch on the server in a parent Server Component, and pass the data to an interactive Client Component child.

### Worked example: a product page

A product page has a title, a description rendered from Markdown, an image gallery with swipe gestures, a price, an "Add to cart" button, reviews from the database, and a "Show more reviews" button.

| Part | Choice | Reason |
|---|---|---|
| Page shell, title, price | Server | Data from the database; no interactivity |
| Description from Markdown | Server | The Markdown parser stays off the client |
| Image gallery | Client | Swipe gestures need event handlers and state |
| Add to cart | Client | Click handler, pending state |
| Reviews list | Server | Database read, static markup |
| Show more reviews | Client | Button with state; receives the first page of reviews as props |

The result: most of the page is Server Components, with three small client islands.

### The one-way rule

A Server Component may render a Client Component. A Client Component may not import a Server Component. Picture the tree: once you cross into client territory through an import, everything below that import is client code. Server Components can reappear below only by being passed in from above as props (the slot pattern). In Next.js, importing a module that uses server-only features from a client module fails at build time with an error naming the offending import.

## 'use client' {#b4-use-client}

`'use client'` is a **directive** — a string literal at the very top of a file, before any imports — that marks the file as an entry point into the client bundle. It tells the bundler: "this module and everything it imports must be available in the browser, and Server Components may render this module's exports by reference."

```tsx title="app/LikeButton.tsx"
'use client'; // must be the first statement in the file

import { useState } from 'react';

export function LikeButton({ initial }: { initial: number }) {
  const [likes, setLikes] = useState(initial);
  return <button onClick={() => setLikes(likes + 1)}>Likes: {likes}</button>;
}
```

### What it does, precisely

- It marks a **module boundary**, not a single component. Every export of the file becomes a client reference when imported from a Server Component.
- It applies **transitively**: modules imported by a `'use client'` file are client code even if they have no directive themselves. You need the directive only at the *entry points* — the files a Server Component imports.
- It defines what crosses the network: props passed from a Server Component to an exported component of this file must be [[b4-rsc-serialization|serializable]].
- It does **not** mean "client-only". The component is still server-rendered to HTML on first load.

### Placing boundaries well

Where you put `'use client'` decides how much code ships. Putting it in the root layout makes the whole app client code, which gives up every benefit of Server Components. The guideline is to push boundaries **toward the leaves**: make the small interactive pieces Client Components, and keep the pages, layouts and data-reading components on the server.

```tsx title="app/products/ProductCard.tsx"
// No directive: a Server Component that renders a small client leaf.
import { LikeButton } from '../LikeButton';

export function ProductCard({ product }: { product: { name: string; blurb: string; likes: number } }) {
  return (
    <article>
      <h2>{product.name}</h2>
      <p>{product.blurb}</p>
      <LikeButton initial={product.likes} /> {/* only this part ships JS */}
    </article>
  );
}
```

If the whole card had been marked `'use client'` because of the button, the card's markup — and anything it imported, such as a formatting library — would ship too.

### Common confusions

- `'use client'` is not needed in apps without Server Components (a Vite SPA); there, everything is already client code. The directive is a no-op string outside RSC bundlers.
- `'use server'` is **not** the opposite of `'use client'`. Server Components need no directive; `'use server'` marks [[b4-server-actions|Server Functions]] that the client can call.
- The directive must be the first statement; placing it after an import makes it an ordinary unused string.

## Server-Only Code {#b4-server-only-code}

**Server-only code** is code that must never reach the browser: database clients, code that reads secrets, internal service calls, and server-side business rules. In an RSC app, server and client code live side by side in the same project, so it is easy for a shared helper to be imported from a Client Component by mistake — and if the bundler includes it, its contents (including any hard-coded values) become public.

### Guarding modules with `server-only`

The `server-only` package makes the mistake a build error. Import it at the top of any module that must stay on the server:

```ts title="lib/db.ts"
import 'server-only';
import { Pool } from 'pg';

// Reads a secret from the environment: must never be bundled for the browser.
export const db = new Pool({ connectionString: process.env.DATABASE_URL });

export async function getOrders(userId: string) {
  const { rows } = await db.query('SELECT id, total FROM orders WHERE user_id = $1', [userId]);
  return rows;
}
```

If any client module imports `lib/db.ts`, directly or through another file, the build fails with an error saying the module can only be used from a Server Component. The package works because RSC-aware bundlers resolve it differently for the server and client environments: the client version throws. There is a matching `client-only` package for code that must never run on the server, such as code that touches `window` at import time.

### Environment variables

Server Components can read `process.env.ANY_NAME` because they run on the server. In Next.js, only variables prefixed with `NEXT_PUBLIC_` are inlined into client bundles; others are `undefined` in Client Components. That is a safety net, not a design: a value that is secret should never be passed as a prop to a Client Component either, because props are serialized into the page.

### Data that leaks through props

The subtler leak is not code but data. A Server Component that passes a whole database row to a Client Component sends every field to the browser:

```tsx title="app/profile/page.tsx"
import 'server-only';
import { getUser } from '@/lib/users';
import { ProfileCard } from './ProfileCard'; // a Client Component

export default async function ProfilePage() {
  const user = await getUser(); // includes passwordHash, internal flags…
  // Wrong: <ProfileCard user={user} /> would serialize every field into the page.
  return <ProfileCard name={user.name} avatarUrl={user.avatarUrl} />;
}
```

A good practice is a **data access layer**: server-only functions that perform authorization checks and return small, purpose-built objects (Data Transfer Objects (DTOs)) containing only fields that are safe to show. Pages then cannot accidentally pass sensitive fields, because they never receive them. React also has experimental "taint" APIs (`experimental_taintObjectReference`) that make passing a marked object to the client an error; they are not part of stable React 19.

## Server Actions Concepts {#b4-server-actions}

A **Server Action** is an async function that runs on the server but can be called from the client — passed to a form's `action`, called from an event handler, or used with [[b4-use-action-state|`useActionState`]]. It is marked with the `'use server'` directive. React 19 calls the general mechanism **Server Functions**; a Server Function used as an action (in a form or transition) is called a Server Action.

They solve the other half of the RSC story. Server Components bring data *down* to the client without an API layer; Server Actions send changes *up* without one.

### Defining and using one

```ts title="app/todos/actions.ts"
'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { getSession } from '@/lib/auth';

export async function addTodo(formData: FormData) {
  const session = await getSession();
  if (!session) throw new Error('Not signed in'); // authorize every call

  const title = String(formData.get('title') ?? '').trim();
  if (title.length === 0 || title.length > 200) return; // validate every input

  await db.todo.create({ data: { title, ownerId: session.userId } });
  revalidatePath('/todos'); // re-render the page with fresh data
}
```

```tsx title="app/todos/page.tsx"
import { addTodo } from './actions';
import { getTodos } from '@/lib/todos';

export default async function TodosPage() {
  const todos = await getTodos();
  return (
    <>
      <form action={addTodo}>
        <input name="title" />
        <button type="submit">Add</button>
      </form>
      <ul>{todos.map((t) => <li key={t.id}>{t.title}</li>)}</ul>
    </>
  );
}
```

`'use server'` at the top of `actions.ts` marks every export as a Server Function. (It can also go at the top of an async function body inside a Server Component, to define an inline action.)

### What happens when the form is submitted

1. The bundler replaces `addTodo` in client code with a **reference** — an id — instead of the function body. The server code never reaches the browser.
2. On submit, React sends an HTTP `POST` to the server with the action id and the serialized arguments (here, the `FormData`).
3. The server looks up the function by id, runs it, and returns the result. In Next.js, calling `revalidatePath` makes the response include a fresh RSC payload for the page, so the list updates in the same round trip.
4. On the client, the submission runs as a [[b4-transitions|transition]], so `useFormStatus` and `useActionState` can show pending state, and `useOptimistic` can show the new item immediately.

Because the form uses a real `action`, it can submit **before JavaScript has loaded** in frameworks that support it — the browser performs a normal form POST, and the server handles it. This is **progressive enhancement**: the form works on slow connections and during hydration.

### Security: every Server Action is a public endpoint

This is the most important fact about Server Actions. The reference id is sent to the browser, and anyone can call the endpoint with any arguments, using developer tools or a script. Treat each action exactly like a public API route:

- **Authenticate and authorize inside the action**, every time. That a button is only rendered for admins does not protect the action behind it.
- **Validate every argument** (types, lengths, ranges), for example with a schema library such as `zod`. TypeScript types are erased at runtime and do not validate network input.
- **Do not trust closed-over values** in inline actions as secret: values captured by an inline Server Action are sent to the client and back. Next.js encrypts them, but authorization should not depend on that.
- Arguments and return values must be [[b4-rsc-serialization|serializable]].

### When to use them

Server Actions fit mutations triggered by the UI: form submissions, toggles, deletes. They are not designed as a general data-fetching mechanism — actions run one at a time in the order they are called in the client, and reading data belongs in Server Components. For public APIs consumed by other clients (mobile apps, partners), keep ordinary HTTP endpoints. Framework specifics are in [[b4-next-server-actions]].

## RSC Serialization Boundaries {#b4-rsc-serialization}

Every prop that a Server Component passes to a Client Component must travel over the network inside the RSC payload. So it must be **serializable**: convertible to a data format and reconstructed on the other side. This boundary is where most RSC errors come from.

### What can cross

React's RSC serializer (React 19) supports more than JSON:

| Can be passed from Server to Client Components | Cannot be passed |
|---|---|
| Strings, numbers, booleans, `null`, `undefined`, `bigint` | Ordinary functions, including event handlers |
| Plain objects and arrays of serializable values | Class instances (custom classes, ORM model objects with methods) |
| `Date`, `Map`, `Set`, typed arrays, `ArrayBuffer` | Symbols not created with `Symbol.for` |
| `FormData` | Objects with a `null` prototype (`Object.create(null)`) |
| Promises (resolved on the server, readable with `use()`) | Closures over server state |
| JSX elements, including rendered Server Components | |
| Server Functions (marked `'use server'`) | |

The **function rule** is the one people hit most. You cannot write `<Button onClick={() => console.log('hi')} />` in a Server Component when `Button` is a Client Component, because a function body cannot be sent to the browser as data. The exception is a Server Function: what crosses is a reference id, and calling it makes a network request.

### Typical errors and fixes

```tsx title="app/orders/page.tsx"
import { OrdersTable } from './OrdersTable'; // a Client Component
import { getOrders } from '@/lib/orders';

export default async function OrdersPage() {
  const orders = await getOrders(); // suppose these are ORM model instances

  // Wrong: a function prop. Next.js reports that functions cannot be passed
  // directly to Client Components unless they are marked "use server".
  // <OrdersTable orders={orders} onRowClick={(id) => console.log(id)} />

  // Wrong: class instances with methods cannot be serialized as classes.
  // <OrdersTable orders={orders} />

  // Right: plain data down; behaviour lives in the Client Component.
  const rows = orders.map((o) => ({ id: o.id, total: o.total, placedAt: o.placedAt }));
  return <OrdersTable rows={rows} />;
}
```

Moving the click handler into `OrdersTable` (which is client code) is the standard fix: behaviour is defined where it runs. Mapping to plain objects fixes class instances, and doubles as the data-minimisation step from [[b4-server-only-code]].

### Size matters too

Serializable is not the same as cheap. Everything passed to Client Components is embedded in the page (for the first load, effectively twice: once as rendered HTML and once as payload data for hydration). Passing a 2 MB array to a client table makes the page 2 MB heavier. Pass only what the client needs, paginate large lists, and let Server Components render static parts instead of passing their data down.

### The boundary in the other direction

Values sent from the client to a Server Action — arguments — go through the same kind of serialization, and are **untrusted**. A client can send any value of a supported type, so validate them.

## Data Fetching in Server Components {#b4-rsc-data-fetching}

Server Components can be `async` functions, and that changes how data fetching looks. Instead of fetching in an effect after the component mounts in the browser (see [[b4-fetching-in-effects]]), a Server Component **awaits its data during render**, on the server, close to the database.

```tsx title="app/dashboard/page.tsx"
import { getUser, getStats } from '@/lib/data';

export default async function Dashboard() {
  const user = await getUser();
  const stats = await getStats(user.id); // depends on user, so sequential is correct here
  return (
    <section>
      <h1>Hello, {user.name}</h1>
      <p>{stats.orders} orders this month</p>
    </section>
  );
}
```

There is no loading state inside the component, no `useEffect`, no API route, and no client-side cache to manage for this data. The component reads like synchronous code. Loading UI is handled by [[b4-rsc-suspense-streaming|Suspense boundaries]] around it.

### Avoiding waterfalls

The convenience hides a trap. `await` pauses the component, so two independent awaits one after another add their latencies together — and nested async components can do the same across the tree: a parent awaits its data, then renders a child that starts awaiting *its* data only afterwards. This is the server-side version of the [[b4-network-waterfalls|request waterfall]].

```tsx title="app/product/[id]/page.tsx"
import { getProduct, getReviews, getRecommendations } from '@/lib/data';

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  // Start all three requests at once; total time ≈ the slowest, not the sum.
  const [product, reviews, recs] = await Promise.all([
    getProduct(id),
    getReviews(id),
    getRecommendations(id),
  ]);
  return <ProductView product={product} reviews={reviews} recommendations={recs} />;
}
```

Other techniques:

- **Start the promise early, await it late.** Create the promise in the parent and pass it to a child that awaits it inside a Suspense boundary, so the parent can render without waiting.
- **Pass promises to Client Components.** A Server Component can pass an unresolved promise as a prop; the Client Component reads it with `use(promise)` inside a Suspense boundary. The data is fetched on the server and streamed to the client when ready.
- **Batch to avoid N+1 queries.** Rendering 50 `ProductCard` Server Components that each query their own price produces 50 queries. Fetch the prices for the list in one query in the parent, or use a batching layer such as a DataLoader.

### Deduplication with `cache`

Several components in one request often need the same data — the layout, the page and a sidebar all need the current user. React provides `cache` for Server Components, which memoizes a function's result **for the duration of one server request**:

```ts title="lib/data.ts"
import 'server-only';
import { cache } from 'react';
import { db } from './db';

// Every component calling getUser() during the same request shares one query.
export const getUser = cache(async (id: string) => {
  return db.user.findUnique({ where: { id } });
});
```

This lets each component fetch exactly what it needs, colocated with the UI, without prop drilling and without duplicate queries. `cache` is scoped per request, so different users never share results; cross-request caching is a separate framework feature (in Next.js, the data cache and revalidation; see [[b4-next-cache-revalidation]] and [[b4-server-cache]]). Next.js's caching defaults have changed between major versions — notably, Next.js 15 stopped caching `fetch` responses by default — so check the version you use.

### When client-side fetching is still right

Server Components fetch on navigation and refresh. Data that must update while the user stays on the page — live prices, polling, infinite scroll, search-as-you-type, optimistic updates of client caches — still belongs in Client Components, often with a query library such as [[b4-tanstack-query]]. A common combination is to fetch the initial data on the server and hand it to a client query as its initial value.

## Suspense + Streaming {#b4-rsc-suspense-streaming}

Async Server Components and [[b4-suspense|Suspense]] together give you **streaming by default**: the server sends the parts of the page that are ready, shows fallbacks for the parts still waiting for data, and streams those parts in as their data resolves. It is the RSC version of [[b4-streaming-ssr|streaming SSR]], applied both to the first HTML load and to the RSC payload during client-side navigation.

### How it looks

An async Server Component **suspends** while its `await` is pending. Wrap slower components in `<Suspense>` with a fallback, and the rest of the page does not wait for them:

```tsx title="app/product/[id]/page.tsx"
import { Suspense } from 'react';
import { getProduct } from '@/lib/data';
import { Reviews } from './Reviews';
import { Recommendations } from './Recommendations';

export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  const product = await getProduct(id); // fast, needed for the shell

  return (
    <main>
      <h1>{product.name}</h1>
      <Suspense fallback={<p>Loading reviews…</p>}>
        <Reviews productId={id} /> {/* async: awaits a slow query */}
      </Suspense>
      <Suspense fallback={<p>Loading recommendations…</p>}>
        <Recommendations productId={id} />
      </Suspense>
    </main>
  );
}
```

The response streams in three stages: the shell (heading plus two fallbacks), then whichever of `Reviews` and `Recommendations` finishes first, then the other. The two boundaries fetch in parallel, because React starts rendering both as soon as the shell is done; neither waits for the other. In the HTML, each resolved boundary arrives as hidden markup plus an inline swap script, exactly as shown in [[b4-streaming-ssr]]. During client navigation, the RSC payload streams in the same order.

### Route-level loading UI

In the Next.js App Router, a `loading.tsx` file in a route folder automatically wraps that route's page in a Suspense boundary with the file's component as the fallback. Navigating to the route shows the loading UI instantly while the page's Server Components fetch. It is a convenient default; finer-grained boundaries inside the page usually give a better experience, because the fast parts appear first.

### Designing boundaries

- **Await in the shell only what the whole page needs** to make sense (the product name, authorization checks, data that decides a 404). Everything else can stream.
- **Group content that should appear together** in one boundary, to avoid a jittery sequence of pops. Nested Suspense boundaries reveal outer content first, then inner content.
- **Reserve space in fallbacks** — skeletons with the same dimensions — so streamed content does not shift the layout.
- **Pair boundaries with [[b4-error-boundaries|error boundaries]]** (`error.tsx` in Next.js), so one failing section shows an error message instead of breaking the page.
- **Decide status codes before streaming.** Once the shell is sent, the HTTP status cannot change. Not-found checks must happen in the part rendered before the first byte.

### Streaming promises to Client Components

Streaming also works across the boundary. A Server Component can start a query and pass the **unresolved promise** to a Client Component, which reads it with `use()`:

```tsx title="app/comments/page.tsx"
import { Suspense } from 'react';
import { getComments } from '@/lib/data';
import { CommentList } from './CommentList'; // 'use client'; calls use(commentsPromise)

export default function Page() {
  const commentsPromise = getComments(); // not awaited: the page renders immediately
  return (
    <Suspense fallback={<p>Loading comments…</p>}>
      <CommentList commentsPromise={commentsPromise} />
    </Suspense>
  );
}
```

The server keeps the promise open in the stream and sends its resolved value when ready. The Client Component suspends until then, and can be interactive (sorting, liking) once it has the data.

## RSC Bundle-Size Implications {#b4-rsc-bundle-size}

The most concrete benefit of Server Components is that **their code never ships to the browser**. Not the component, not its imports, not the libraries those imports use. Only Client Components and their import graphs go into the client bundle.

### Where the savings come from

Consider a blog post page that renders Markdown with syntax highlighting and formats dates:

| Code | Client Component page | Server Component page |
|---|---|---|
| Markdown parser and plugins | Shipped | Not shipped |
| Syntax highlighter with language grammars | Shipped | Not shipped |
| Date formatting library with locales | Shipped | Not shipped |
| Page and layout components | Shipped | Not shipped |
| "Copy code" button | Shipped | Shipped (it is a Client Component) |
| React and the framework runtime | Shipped | Shipped |

Libraries like these can easily weigh tens to hundreds of kilobytes (compressed) together. With Server Components the browser gets the *result* — highlighted HTML — and the code for the copy button. Less JavaScript means less to download, parse, compile, execute and **hydrate**, which improves interactivity on low-end devices most of all.

### What still costs bytes

Server Components do not make a page free:

- **React and the framework runtime** are always shipped, including the code that reads the RSC payload. A page with zero Client Components still needs this baseline.
- **The RSC payload** is part of the page weight. On first load, the rendered output appears both as HTML and as payload data (so React can reconstruct the tree without re-running Server Components). Rendering large static content is usually still a net win compared with shipping the code to render it, but very large lists or props passed to Client Components add up.
- **Client boundaries pull in their whole import graph.** A `'use client'` file that imports a utility module containing a large dependency ships that dependency, even if the client code uses one small function from it.

### Patterns that keep bundles small

**Push `'use client'` to the leaves.** Make the interactive button the Client Component, not the card, the list or the page. Every component above a boundary that stays on the server is code that never ships.

**Use the slot pattern for interactive wrappers.** A client `Tabs`, `Modal` or `Accordion` that receives Server Component content as `children` keeps that content's code on the server.

**Do heavy transformations on the server.** Parse, highlight, sanitize and format on the server, then pass the result (or render it in a Server Component), instead of passing raw data to a client component that needs a library to process it.

**Keep client-only libraries in client leaves, loaded lazily if large.** A charting library belongs in a Client Component; if it is below the fold, load it with `next/dynamic` or `React.lazy` so it does not block the initial bundle (see [[b4-code-splitting]]).

**Measure.** Bundle analyzers show which modules land in each client chunk. A sudden jump usually means a `'use client'` boundary moved up the tree or a shared module gained a heavy import.

### A caveat about trade-offs

Moving a component to the server is not always better. If an interactive feature needs data on every keystroke, keeping it on the client avoids a network round trip per interaction. Server Components optimise the *initial* load and the code size of mostly-static UI; highly interactive surfaces remain Client Components.

## In real systems

- **Next.js App Router** is where most teams use RSC: pages and layouts are Server Components by default, `'use client'` marks islands, `loading.tsx` and `error.tsx` provide boundaries, and Server Actions handle mutations. See [[b4-next-app-router]].
- **Data access layers** with `server-only` modules, `cache`d getters and DTOs are standard in larger codebases, so authorization and data minimisation happen in one place.
- **Hybrid data fetching**: Server Components load initial data; [[b4-tanstack-query]] or similar handles live updates in Client Components.
- **Debugging** spans two environments: server logs (terminal, hosting platform) for Server Component errors, browser console for Client Components. Errors from Server Components are sanitized in production builds so that internal details do not leak to the browser.

## Trade-offs and alternatives

**Benefits:** less client JavaScript and hydration work, data fetching colocated with UI without an API layer, secrets and heavy libraries kept on the server, streaming by default, mutations without hand-written endpoints.

**Costs:** a new mental model with two environments and rules about what crosses between them; dependence on framework support (Next.js is by far the most mature); server infrastructure is required for dynamic pages; caching behaviour is framework-specific and has changed between versions; some third-party libraries need `'use client'` wrappers because they use hooks without declaring it.

**Alternatives:** classic [[b4-ssr|SSR]] with client-side data fetching (React Query) is well understood and portable; [[b4-ssg|SSG]] with revalidation suits mostly static sites; a [[b4-csr|CSR]] SPA with a REST or GraphQL API keeps a clean frontend/backend split, which can matter when several clients share the API. Islands frameworks such as Astro reach similar bundle savings with a different model.

## Common mistakes

**Using hooks in a Server Component.** `useState` or `useEffect` in a file without `'use client'` fails, with an error saying the hook only works in a Client Component. Either extract the interactive part into a Client Component, or mark the file as client if it really is interactive.

**Importing a Server Component into a Client Component.** It is not allowed — the import would make it client code. Pass it as `children` or another prop from a Server Component parent.

**Marking the root layout `'use client'`.** Often done to make a provider work, it turns every page into client code. Put providers in a small client `Providers` component that takes `children`.

**Passing functions or class instances as props.** Move handlers into the Client Component; map model objects to plain data.

**Leaking data through props.** Passing entire records sends every field to the browser. Pass only what the UI needs, through a DTO layer.

**Unprotected Server Actions.** Relying on the UI to hide an action from unauthorized users. Check authorization and validate input inside every action.

**Server waterfalls and N+1 queries.** Sequential awaits and per-item queries in nested Server Components. Use `Promise.all`, start promises early, batch queries, and `cache` shared reads.

**Confusing `'use server'` with "Server Component".** `'use server'` marks callable Server Functions. Adding it to a component file turns every export into a remotely callable endpoint, which is not what was intended.

## Interview perspective

**"What are React Server Components?"** Components that run only on the server, can be async and access server resources directly, and never ship code to the client; their output is serialized into the RSC payload. Contrast them with Client Components and with SSR.

**"How is RSC different from SSR?"** SSR produces HTML for the first load and still ships and hydrates all components. RSC decides per component where code runs; Server Components never hydrate and also run on client navigations, which fetch an RSC payload instead of HTML. They are complementary.

**"What can you pass from a Server Component to a Client Component?"** Serializable values: primitives, plain objects and arrays, `Date`, `Map`, `Set`, promises, JSX, Server Functions. Not ordinary functions or class instances.

**"How do Server Actions work and what is the risk?"** A `'use server'` function becomes a reference id in client code; calling it sends a POST with serialized arguments. Every action is a public endpoint, so authenticate, authorize and validate inside it.

**Follow-up: "A page got slower after migrating to Server Components. What would you check?"** Sequential awaits and nested waterfalls, missing Suspense boundaries so the shell waits on slow data, N+1 queries, `'use client'` placed too high, large props serialized into the payload, and caching configuration.

## Practice

1. Take a page you know (a blog post with comments, an e-commerce cart) and label every component Server or Client, with one sentence of justification each. Mark where you would place Suspense boundaries.
2. Rewrite a component that fetches data in `useEffect` into a Server Component that awaits the data, plus a Client Component for the interactive part. List what code no longer ships.
3. Write a Server Action for "delete comment". List every check it must perform, assuming an attacker can call it with any arguments.
4. A Server Component passes `user` (a database row) and `onSave={() => save(user)}` to a client form. Explain both problems and rewrite the props.

```quiz
Q: A Server Component renders `<Chart data={rows} onPointClick={(p) => console.log(p)} />`, where `Chart` is a Client Component. What happens?
- [ ] It works; React sends the arrow function's source code to the browser
- [x] It fails, because ordinary functions cannot be serialized across the server-client boundary
- [ ] It works, but the click handler runs on the server
- [ ] It fails, because Server Components cannot render Client Components
> Props crossing into a Client Component must be serializable, and an ordinary function is not —
> React does not ship function source code. Only Server Functions (marked `'use server'`) cross, as
> references that make network calls. Server Components can render Client Components; the fix is to
> define the handler inside `Chart`.
```

```quiz
Q: A client `Modal` component receives `<ReportDetails />` (an async Server Component) as `children` from a Server Component page. Where does `ReportDetails`' code run?
- [x] Only on the server; its rendered output is passed to `Modal` in the RSC payload
- [ ] In the browser, because it is rendered inside a Client Component
- [ ] On both, because children of Client Components are hydrated
- [ ] Nowhere; Server Components cannot be children of Client Components
> Passing a Server Component as a prop (the slot pattern) keeps it a Server Component: the page
> renders it on the server and `Modal` receives the result. Only *importing* it from a client file
> would make it client code. Its output does appear inside the hydrated modal, but its code never
> ships.
```

```quiz
Q: Which statement about Server Actions is correct?
- [ ] They are safe without authorization checks if the button is shown only to admins
- [ ] Their function body is sent to the browser and executed there
- [x] They are callable by anyone who can reach the server, so they must validate and authorize every call
- [ ] They can only be called from Server Components
> The client receives a reference id for the action and can call it with any arguments, so hiding
> the button protects nothing. The body stays on the server; only the id is shipped. Actions are
> designed to be called from the client — from forms, transitions and event handlers in Client
> Components.
```

```quiz
Q: Three independent queries in one Server Component are written as three sequential `await`s taking 200 ms, 300 ms and 100 ms. What is the simplest change to cut the wait, and what is the new approximate time?
- [ ] Wrap each await in `cache()`; about 100 ms
- [x] Start them together with `Promise.all`; about 300 ms
- [ ] Move them into `useEffect`; about 0 ms on the server
- [ ] Mark the file `'use client'`; about 200 ms
> Sequential awaits cost 200 + 300 + 100 = 600 ms; running them concurrently costs roughly the
> slowest, 300 ms. `cache()` deduplicates repeated calls within a request but does not parallelise
> different queries. Effects do not run in Server Components, and making the file a Client Component
> would move fetching to the browser and lose the benefits.
```

## Quick revision {#quick-revision}

- Server Components: run only on the server (request or build time), can be `async`, access DB/secrets, ship no code. Default in the Next.js App Router.
- Client Components: `'use client'` entry files and their imports; state, effects, handlers, context, browser APIs; still SSR'd on first load.
- RSC payload: rendered elements + client component references + serialized props; streamed; used for first load (with SSR) and client navigations.
- One-way rule: server can render client; client cannot import server, but can receive it as `children`/props (slot pattern).
- `'use client'`: first statement; marks a module boundary; transitive; push toward leaves. `'use server'` marks Server Functions, not Server Components.
- Server-only: `import 'server-only'`; only `NEXT_PUBLIC_*` env vars reach the client; pass DTOs, not whole records.
- Serializable props: primitives, plain objects/arrays, `Date`, `Map`, `Set`, typed arrays, `FormData`, promises, JSX, Server Functions. Not functions or class instances.
- Data fetching: `await` in render; avoid waterfalls (`Promise.all`, start early); avoid N+1; `cache()` dedupes per request.
- Suspense + streaming: shell first, boundaries stream as data resolves; `loading.tsx`; decide status before streaming; pass promises to client and `use()` them.
- Server Actions: `'use server'` → reference id → POST with serialized args; public endpoints — authenticate, authorize, validate; progressive enhancement with forms.
- Bundle: server code and its libraries never ship; React runtime, client graphs and payload size still cost.

## Key takeaways {#key-takeaways}

- Server Components move the decision of where code runs from the page to the component: data-heavy, non-interactive UI stays on the server and ships no JavaScript.
- Client Components remain the place for interactivity; keep them small and near the leaves, and use the slot pattern to wrap server content.
- Everything crossing the boundary is serialized: pass plain, minimal data down, keep behaviour in Client Components, and validate what comes back up.
- Async Server Components make data fetching read like synchronous code, but parallelism and batching are still your job.
- Suspense boundaries turn async Server Components into a streamed page whose fast parts appear first.
- Server Actions remove hand-written mutation endpoints, but each one is a public endpoint and must be secured as such.
