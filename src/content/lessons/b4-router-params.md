---
summary: URLs carry data — which record to show, and how to filter, sort and page a list. You will learn how React Router exposes path parameters through useParams and query strings through useSearchParams, how to parse and validate them, and when a value belongs in the path, the query string, or neither.
difficulty: intermediate
minutes: 40
objectives:
  - Read dynamic segments with `useParams` and convert and validate them safely
  - Read and update the query string with `useSearchParams`, including multi-value keys and defaults
  - Choose between a path parameter, a search parameter and component state for a given piece of data
  - Keep data fetching in sync with URL parameters, avoiding stale results when the URL changes
  - Decide when a search-parameter update should push or replace a history entry
---

## Introduction

Look at the URL `https://shop.example.com/categories/books/products/9781?sort=price&page=2`. It answers two different kinds of question. The **path** says *which thing* you are looking at: product 9781 in the books category. The **query string** says *how you are looking at it*: sorted by price, page two. React Router gives you a hook for each: `useParams` for values captured by dynamic segments in the path, and `useSearchParams` for the key–value pairs after the `?`.

Putting this data in the URL, rather than only in component state, is what makes a screen linkable. A support agent can paste a link that opens exactly the filtered list a customer sees; a user can refresh without losing their place; Back undoes a filter change. The cost is that URL data is always text, always user-controlled, and can change while a component is mounted, so components must parse, validate and react to it. This lesson covers both hooks and those responsibilities. Examples use React Router 7 (checked against 7.18); both hooks behave the same in version 6.

## Before you start

- **Dynamic routes** — how `:id` and `*` segments are declared and ranked. See [[b4-dynamic-routes]].
- **URL anatomy and `URLSearchParams`** — the browser API that `useSearchParams` returns. See [[b3-urlsearchparams]] and [[b3-url-encoding]].
- **Effects and dependencies** — fetching data when inputs change. See [[b4-effect-dependencies]] and [[b4-fetching-in-effects]].
- **Navigation, push and replace** — see [[b4-router-navigation]].

## The intuition

A library call number tells you which book to fetch: shelf, row, position. That is the path. A sticky note you hand the librarian — "the 2019 edition, chapter 4 please" — adjusts how you want it. That is the query string. Swap the call number and you are asking for a different book entirely; change the sticky note and it is still the same book, viewed differently. Leave off the note and you still get a sensible default. That distinction — identity in the path, presentation in the query — is the rule of thumb behind most decisions in this lesson.

## useParams {#b4-use-params}

**`useParams()`** returns an object of the values matched by the dynamic segments of the current route. For a route `path="users/:userId"` and the URL `/users/42`, it returns `{ userId: "42" }`. It is how a component learns *which* record the URL refers to.

```jsx title="UserProfile.jsx"
import { useParams } from "react-router";

// Route: <Route path="users/:userId" element={<UserProfile />} />
export function UserProfile() {
  const { userId } = useParams();
  return <h1>Profile of user {userId}</h1>;
}
```

### What the object contains

The keys are the names after the colons in the matched route **and all its parent routes**. A task page nested under `projects/:projectId` with `path="tasks/:taskId"` gets `{ projectId: "7", taskId: "3" }`, as the nested-routes example in [[b4-nested-routes]] showed. A trailing splat contributes the key `"*"` with the rest of the path, and an optional segment (`:lang?`) is simply missing from the object when absent. Values are **URL-decoded** — `/users/ada%20l` gives `"ada l"` — and they are **always strings**.

### Parsing and validating

Because params are strings typed by users, treat them as input that needs checking:

```jsx title="OrderPage.jsx"
import { useParams } from "react-router";

export function OrderPage() {
  const { orderId } = useParams();
  const id = Number(orderId);
  // "abc", "-1", "1.5" all match :orderId, so check before using.
  if (!Number.isInteger(id) || id <= 0) return <NotFound />;
  return <OrderDetails id={id} />;
}
```

`Number("abc")` is `NaN` and `Number("")` is `0`, both caught by the check. A comparison like `orderId === 42` would never be true because `"42"` is a string. In TypeScript, `useParams()` returns `Readonly<Partial<Record<string, string>>>` by default — every key is `string | undefined` — which forces you to handle the missing case. You can name the keys with a generic, `useParams<{ orderId: string }>()`, but the type is still optional, because the compiler cannot know which route rendered the component. (React Router's framework mode generates exact types per route.)

### Params change without remounting

When the user moves from `/users/1` to `/users/2`, React Router renders the same route with new params, and React **reuses the same component instance**. Any state or effect tied to the old id must be updated. The classic bug is an effect that fetches on mount only:

```jsx title="Stale data bug and fix"
function UserProfile() {
  const { userId } = useParams();
  const [user, setUser] = useState(null);

  useEffect(() => {
    let ignore = false;
    fetch(`/api/users/${userId}`)
      .then((r) => r.json())
      .then((data) => { if (!ignore) setUser(data); });
    // Without the cleanup, a slow response for user 1 could arrive after user 2's.
    return () => { ignore = true; };
  }, [userId]); // With [] instead, the page keeps showing user 1 at /users/2.

  return user ? <h1>{user.name}</h1> : <p>Loading…</p>;
}
```

Listing `userId` as a dependency re-runs the effect for each new id, and the `ignore` flag discards responses for ids the user has already left — a race condition explained in [[b4-effect-race-conditions]]. Alternatively, force a fresh instance per id with a key (`<UserProfile key={userId} />` from a small wrapper), which also resets all local state such as half-typed comments. In data mode, a route **loader** receives `params` directly and re-runs on every param change, so components need neither effect nor key.

### Where `useParams` should not be used

Components deep in the tree that are reused across routes (a generic `Avatar`, say) should take the id as a prop rather than call `useParams`. A component that reads params only works under a route that defines them, which couples it to the URL structure and makes it harder to test and reuse. Read params near the route's top-level component and pass values down.

## useSearchParams {#b4-use-search-params}

**`useSearchParams()`** returns the current query string as a `URLSearchParams` object, plus a function to change it: `const [searchParams, setSearchParams] = useSearchParams()`. It mirrors `useState`'s shape, but the "state" lives in the URL, so changing it navigates.

### Reading: it is the browser's `URLSearchParams`

The first value is a standard browser `URLSearchParams`, so everything you know about that API applies. This plain JavaScript shows the behaviour that matters:

```js title="search-params-basics.js"
const params = new URLSearchParams("?q=react+hooks&tag=ui&tag=perf&page=2");

console.log(params.get("q"));          // "+" decodes to a space
console.log(params.get("page"), typeof params.get("page"));
console.log(params.get("missing"));    // absent keys give null
console.log(params.getAll("tag"));     // repeated keys
params.set("page", 3);                 // values are converted to strings
params.delete("tag");
console.log(params.toString());
```

```output
react hooks
2 string
null
[ 'ui', 'perf' ]
q=react+hooks&page=3
```

Three consequences follow. Values are strings, so `page` must be converted and validated just like a path param. Missing keys return `null`, so every read needs a default. And a key can appear several times — the natural encoding for multi-select filters — which you read with `getAll`.

### Updating: `setSearchParams`

`setSearchParams` accepts the same kinds of input as the `URLSearchParams` constructor — an object, a string, an array of pairs, or a `URLSearchParams` — or a function that receives the current params and returns the next ones. It navigates to the same path with the new query string, which re-renders every component that reads it.

```jsx title="ProductFilters.jsx"
import { useSearchParams } from "react-router";

const SORTS = ["new", "price", "rating"];

export function ProductList() {
  const [searchParams, setSearchParams] = useSearchParams();

  // Parse once, with defaults and validation, at the top of the component.
  const sort = SORTS.includes(searchParams.get("sort")) ? searchParams.get("sort") : "new";
  const page = Math.max(1, Number.parseInt(searchParams.get("page") ?? "1", 10) || 1);
  const tags = searchParams.getAll("tag");

  function changeSort(nextSort) {
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set("sort", nextSort);
      next.delete("page"); // a new sort order starts at page 1
      return next;
    });
  }

  function goToPage(n) {
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set("page", String(n));
      return next;
    });
  }

  return (
    <>
      <select value={sort} onChange={(e) => changeSort(e.target.value)}>
        {SORTS.map((s) => <option key={s}>{s}</option>)}
      </select>
      <Products sort={sort} page={page} tags={tags} />
      <button onClick={() => goToPage(page + 1)}>Next page</button>
    </>
  );
}
```

`Products` stands for the list component that fetches and shows results. The **functional form** matters: `setSearchParams({ sort: "price" })` with an object *replaces the entire query string*. Verified with 7.18: starting at `?category=books&page=2`, `setSearchParams({ q: "react hooks" })` produced `?q=react+hooks`, silently dropping `category` and `page`. Copying `prev` into a new `URLSearchParams` and editing only the keys you own preserves the rest. Copying (rather than mutating `prev`) also keeps you safe from code that compares the old and new objects.

### Defaults

`useSearchParams(defaultInit)` accepts default values, used for keys **not present** in the URL. Checked: with `useSearchParams({ sort: "new" })` at `?category=books&page=2`, `searchParams.get("sort")` was `"new"` while `location.search` stayed `?category=books&page=2` — defaults are not written into the URL. That keeps URLs short, but you still need validation for keys that are present with bad values (`?sort=banana`), which defaults do not cover.

### Push or replace?

By default `setSearchParams` **pushes** a history entry, so each change can be undone with Back. Pass a second argument to replace instead: `setSearchParams(next, { replace: true })`. Verified: after pushing `?q=react+hooks` and then replacing to `?q=react+hooks&page=3`, one Back returned to the original `?category=books&page=2`.

The choice is a product decision. Discrete choices users would want to step back through — applying a filter, switching a tab, going to page 3 — suit push. High-frequency updates — every keystroke in a search box, dragging a price slider — should replace, or a user must press Back twenty times to leave the page. A common pattern is to replace while typing and push when the user submits or pauses. The option object also accepts `state` and `preventScrollReset`, like `navigate`.

### Search params and data fetching

Because the query string is now the input to your data request, treat it like any other dependency: compute a stable key (for example `searchParams.toString()` or the parsed values) and fetch when it changes, with the same race-condition care as for path params. Data libraries such as TanStack Query fit naturally by putting the parsed values into the query key. In data mode, loaders receive the full `request` and read `new URL(request.url).searchParams`; React Router re-runs loaders when the search changes.

### A plain `<form method="get">` also works

A form whose `method` is `get` serializes its fields into the query string. With React Router's `<Form method="get">` in data mode, submitting navigates to `?q=…` client-side without extra code, which gives a search box URL state for free.

## Path, query or state?

Not every value belongs in the URL. A useful set of questions:

| Question | If yes |
|---|---|
| Does it identify *which* resource the page is about? | **Path** param: `/orders/42` |
| Would a user want to share, bookmark or come back to it? | **Search** param: `?status=open&sort=date` |
| Should Back undo it? | Search param (pushed) |
| Is it transient UI — a hover, an open dropdown, a half-typed draft? | **Component state** |
| Is it secret or personal (tokens, email addresses)? | Neither: never in the URL, which ends up in logs, history and `Referer` headers |

Some guidance from that table. A required identifier belongs in the path, because a page without it makes no sense. Optional modifiers belong in the query, because the page has sensible defaults without them. Search parameters have no fixed order or position, so adding a new filter later does not change existing URLs. Sensitive data stays out of URLs entirely, since they are recorded in browser history, server logs and analytics. The wider architectural discussion is in [[b4-url-state]] and [[b6-client-server-url-state]].

```mermaid title="Where one URL's data goes"
flowchart LR
  U["/categories/books/products/9781?sort=price&page=2"] --> P["useParams: categoryId books, productId 9781"]
  U --> S["useSearchParams: sort price, page 2"]
  P --> F["Fetch product 9781"]
  S --> L["Sort and page the reviews"]
```

## In real systems

- Admin tables keep filters, sort and pagination in search params so support links reproduce exactly what someone saw.
- Search pages replace on each keystroke (debounced) and push on submit, so Back means "my previous search", not "one character ago".
- Teams centralise parsing in a custom hook — `useProductFilters()` returns typed, validated values and setters — so the string handling lives in one place ([[b4-custom-hooks]]).
- Validation libraries such as Zod parse the whole query string into a typed object with defaults, rejecting bad values in one step.
- TanStack Router goes further, giving search params a schema and full type safety at the router level.

## Trade-offs

URL state is shareable, survives refresh and works with Back, but it is public, limited to strings, and every update is a navigation that re-renders every component reading the location. Very large or rapidly changing values (a canvas drawing, a slider moving at 60 frames per second) are better kept in component state and written to the URL only when they settle. Long query strings are also harder to read, and practical URL length limits (a few thousand characters in some proxies and servers) cap how much fits.

## Common mistakes

**Treating params as numbers.** `useParams().id + 1` gives `"421"` for `"42"`. Convert with `Number` and validate.

**Forgetting `null` from `get`.** `searchParams.get("page").trim()` crashes when `page` is absent. Use `?? defaultValue`.

**Overwriting the whole query string.** `setSearchParams({ page: "2" })` drops every other filter. Use the functional form and copy `prev`.

**Effects that ignore param changes.** An effect with `[]` keeps showing the first record after navigation to another. Include the param in dependencies, key the component, or use a loader.

**Pushing on every keystroke.** Back becomes useless. Use `{ replace: true }` for high-frequency updates.

**Putting secrets in the URL.** Tokens in query strings leak through history, logs and `Referer` headers.

## Interview perspective

**"Path parameters versus query parameters?"** Path for identity (which resource; required), query for modifiers (filter, sort, page; optional with defaults). Mention that both are strings, user-controlled, and need validation.

**"How do you keep filter state in the URL in React?"** `useSearchParams`, parse with defaults at the top of the component, update with the functional form so other keys survive, and choose push or replace per interaction. A strong answer mentions debouncing text input.

**"The page shows the previous user's data after navigating from `/users/1` to `/users/2`. Why?"** The component was reused and its effect did not depend on `userId`. Fix the dependency (with a stale-response guard), key the component by id, or move fetching into a loader.

## Practice

1. Build a `useProductFilters` hook that returns `{ sort, page, tags }` (validated, with defaults) and setters `setSort`, `setPage`, `toggleTag`, all preserving other keys.
2. Add a search box that replaces the URL on each keystroke and pushes when the user presses Enter. Check how Back behaves.
3. Write an `OrderPage` that shows a not-found state for `/orders/abc`, `/orders/0` and for an id the API returns 404 for.

```quiz
Q: At `/products?category=books&page=2`, a handler calls `setSearchParams({ q: "react" })`. What is the resulting query string?
- [ ] `?category=books&page=2&q=react`
- [x] `?q=react`
- [ ] `?category=books&q=react`
- [ ] The URL is unchanged until the component re-renders
> Passing an object replaces the whole query string with exactly those keys. To add or change one key while keeping the rest, use the functional form and copy the previous params into a new `URLSearchParams` before editing.
```

```quiz
Q: For the route `orders/:orderId` and the URL `/orders/42`, what does `useParams().orderId === 42` evaluate to?
- [ ] `true`
- [x] `false`, because params are strings
- [ ] It throws, because `orderId` is undefined
- [ ] `true` in TypeScript, `false` in JavaScript
> URL parameters are always strings — `"42"` here — and strict equality with the number `42` is false. Convert with `Number(orderId)` and validate the result, since the segment can contain any text.
```

```quiz
Q: A price-range slider updates a search param on every movement. Which option keeps the Back button useful?
- [ ] Use `useParams` instead of search params
- [ ] Call `navigate(-1)` before each update
- [x] Update with `setSearchParams(next, { replace: true })`, or write to the URL only when the slider is released
- [ ] Store the value in `location.state`
> Each default update pushes a history entry, so dozens of slider movements would fill the history. Replacing keeps one entry; writing on release keeps updates rare. `location.state` would not be shareable or visible in the URL.
```

## Quick revision {#quick-revision}

- **`useParams()`** → values of `:segments` from the matched route and its parents; splat under `"*"`; missing optional segments absent; decoded **strings**.
- Validate params (`Number`, `Number.isInteger`) and render not-found for bad values; TypeScript types every key as `string | undefined`.
- A param change **reuses** the component: depend on the param in effects (with a stale-response guard), key by id, or use a loader.
- **`useSearchParams()`** → `[URLSearchParams, setSearchParams]`; `get` returns `string | null`; `getAll` for repeated keys.
- `setSearchParams(object)` **replaces the whole query**; use `setSearchParams(prev => { const next = new URLSearchParams(prev); …; return next; })`.
- `useSearchParams(defaults)` fills missing keys without writing them to the URL; still validate present values.
- Default is **push**; `{ replace: true }` for keystrokes and sliders.
- Identity → path; shareable modifiers → query; transient UI → state; secrets → never in the URL.

## Key takeaways {#key-takeaways}

- The path says which resource; the query says how to view it; both are read through hooks that return strings.
- URL values are untrusted input: parse, validate and default them in one place near the top of the route.
- Because params and search params change without remounting, data fetching must treat them as dependencies.
- Update search params with the functional form to preserve other keys, and choose push or replace per interaction.
- Put a value in the URL when users would want to share it, bookmark it or undo it with Back — and never when it is secret.
