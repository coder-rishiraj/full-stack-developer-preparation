---
summary: The URL class gives JavaScript the browser's own URL parser as an object with live, writable components, URLSearchParams handles query strings correctly, and the base argument resolves relative references exactly as links do. You will learn to build, read, modify and resolve URLs without string concatenation.
difficulty: intermediate
minutes: 50
objectives:
  - Construct URL objects, read their components and modify them through setters
  - Read, add, replace and delete query parameters with URLSearchParams, including repeated keys
  - Resolve relative references against a base URL and predict the result
  - Explain the trailing-slash rule and why an invalid base always throws
  - Choose between URL, URLSearchParams and string building in real code
---

## Introduction

Front-end code handles URLs constantly: reading a filter from the address bar, adding a page number to an API request, turning `href="../img/logo.png"` into a full address, checking that a redirect target is on your own site. Doing this with string concatenation works until a value contains `&`, a path lacks a trailing slash, or a hostname has a backslash in it.

The **URL API** solves this by exposing the platform's URL parser to JavaScript. `new URL(text)` runs the same WHATWG parsing algorithm the browser uses for links and `fetch` (explained in [[b3-url-parsing]]) and returns an object whose properties are the URL's components. You read and write those properties, and the object keeps `href` consistent. Two companions complete the picture: **`URLSearchParams`**, which manages the query string as a list of key–value pairs, and the **base argument**, which resolves relative references.

The API is available in every current browser, in Web Workers, and as a global in Node.js 10+ and Deno.

## Before you start

- **URL structure and encoding** — component names and percent-encoding. See [[b3-url-parsing]].
- **The `location` object** — the current page's URL, which shares most of this interface. See [[b3-location]].
- **Iterators** — `for…of` and spread over iterable objects.

## Creating and reading a URL

The constructor takes a string (or anything with a `toString`, including another `URL`) and an optional base. If the input cannot be parsed, it throws a `TypeError`.

```js title="create.js"
const u = new URL('https://shop.example:8443/search?q=shoes#results');

console.log(u.protocol, u.hostname, u.port);
console.log(u.pathname, u.search, u.hash);
console.log(u.origin);
console.log(String(u) === u.href, JSON.stringify({ u }));

try {
  new URL('shop.example/search');
} catch (e) {
  console.log(e.name, e.message);
}
```

```output
https: shop.example 8443
/search ?q=shoes #results
https://shop.example:8443
true {"u":"https://shop.example:8443/search?q=shoes#results"}
TypeError Invalid URL
```

A `URL` converts to its `href` both with `String()` and in `JSON.stringify` (through `toJSON`), so you can pass it to `fetch`, log it or serialise it without calling `.href` yourself. `origin` is read-only; every other component has a setter.

## Modifying a URL with setters

Assigning to a component re-runs the relevant part of the parser and updates `href`. Setters encode what is illegal, and quietly **ignore** values that are invalid for that component instead of throwing.

```js title="setters.js"
const u = new URL('https://e.com/');
u.pathname = '/a b/é';
u.hash = 'x y';
u.search = '?page=2';
console.log(u.href);

u.port = '443';         // the default for https, so it is stored as ''
console.log(JSON.stringify(u.port), u.host);

u.port = '8080';
u.port = '99999';       // out of range: ignored, 8080 kept
console.log(JSON.stringify(u.port));

u.protocol = 'foo';     // cannot switch a special scheme to a non-special one: ignored
console.log(u.protocol);

u.port = '';
u.search = '';
u.hash = '';
console.log(u.href);
```

```output
https://e.com/a%20b/%C3%A9?page=2#x%20y
"" e.com
"8080"
https:
https://e.com/a%20b/%C3%A9
```

The silent-ignore behaviour is the main surprise here. If a setter seems to "not work", it is because the new value was rejected. When you need to know, compare the property after assigning, or build a new string and pass it to the constructor, which throws.

## URLSearchParams {#b3-urlsearchparams}

**`URLSearchParams`** is an object that represents a query string as an ordered list of name–value pairs. It parses `a=1&b=2`, encodes and decodes using the `application/x-www-form-urlencoded` rules (space as `+`), and allows the same name to appear more than once. You can create one on its own, but most often you use the one every `URL` already has in `url.searchParams`.

### Reading parameters

```js title="read-params.js"
const u = new URL('https://shop.example/search?q=red+shoes&size=9&size=10&sale');
const p = u.searchParams;

console.log(p.get('q'));            // decoded: '+' became a space
console.log(p.get('size'));         // first value only
console.log(p.getAll('size'));
console.log(p.get('missing'));      // null, not undefined or ''
console.log(JSON.stringify(p.get('sale'))); // present, empty value
console.log(p.has('size'), p.has('size', '10'), p.size);
```

```output
red shoes
9
[ '9', '10' ]
null
""
true true 4
```

Three details matter in practice. `get` returns only the **first** value of a repeated key, so use `getAll` for multi-select filters. A missing key gives `null`, while a key with no value (`sale`) gives `''` — you can distinguish "not given" from "given empty". The two-argument `has(name, value)` and `delete(name, value)`, and the `size` property, were added in 2023; they work in Chrome 117+, Firefox 115+, Safari 17+ and Node.js 20+ (older engines ignore the second argument).

### Changing parameters

`set` replaces all values of a name with one value; `append` adds another pair; `delete` removes pairs; `sort` orders pairs by name (stably, so repeated keys keep their relative order). Because `url.searchParams` is **live**, every change is written back to `url.search` and `url.href` immediately.

```js title="change-params.js"
const u = new URL('https://shop.example/search?q=shoes&size=9&size=10');
const p = u.searchParams;

p.append('size', '11');
p.set('q', 'red shoes');
p.delete('size', '9');
console.log(u.href);

p.sort();
console.log(u.search);
console.log([...p]);
console.log(Object.fromEntries(p));
```

```output
https://shop.example/search?q=red+shoes&size=10&size=11
?q=red+shoes&size=10&size=11
[ [ 'q', 'red shoes' ], [ 'size', '10' ], [ 'size', '11' ] ]
{ q: 'red shoes', size: '11' }
```

`Object.fromEntries(p)` is a common shortcut for turning parameters into an object, but notice it kept only the **last** `size`: an object cannot hold two values for one key. Use it only when you know keys are unique.

### Constructing from data

The constructor accepts a query string (a leading `?` is ignored), an array of pairs, an object, or another `URLSearchParams`. Every value is converted to a string, which is a trap for `null` and `undefined`:

```js title="construct-params.js"
console.log(String(new URLSearchParams('?a=1&b=&c')));
console.log(String(new URLSearchParams([['tag', 'js'], ['tag', 'css']])));
console.log(String(new URLSearchParams({ page: 2, open: true, q: undefined, f: null })));
```

```output
a=1&b=&c=
tag=js&tag=css
page=2&open=true&q=undefined&f=null
```

Filter out empty values before building, otherwise the server receives the literal strings `undefined` and `null`. Use the array-of-pairs form when a key repeats.

`URLSearchParams` is also accepted directly as a `fetch` body, where it is sent with `Content-Type: application/x-www-form-urlencoded;charset=UTF-8` — the same format a plain HTML form submits. Form data from a `<form>` can be converted with `new URLSearchParams(new FormData(form))` as long as it has no file fields; see [[b3-form-serialization]].

> [!TIP] Replace the whole query in one go
> `u.search = new URLSearchParams(filters).toString()` is often clearer than a series of `set`/`delete` calls when the new state is already an object.

## Base URLs and relative resolution {#b3-url-base-relative}

A **relative reference** is a URL that omits some leading components — `page.html`, `../api/`, `/root`, `?page=2`, `#top`. It is meaningful only together with a **base URL**, the absolute URL it is relative to. Browsers resolve every `href`, `src` and `fetch('/api')` this way, using the document's base URL (normally the page's own URL). The URL API exposes the same algorithm as the second constructor argument: `new URL(relative, base)`.

The resolution rule is: keep everything from the base up to the first component the reference supplies, then take the rest from the reference. This table shows each kind of reference against one base:

```js title="resolve.js"
const base = 'https://example.com/docs/guide/intro.html?x=1#s';
const refs = [
  'page.html', './page.html', '../api/', '/root', '?y=2', '#h',
  '//cdn.example.net/a.js', 'https://other.org/', '', 'a/../../../../b',
];
for (const r of refs) {
  console.log(JSON.stringify(r).padEnd(26), new URL(r, base).href);
}
```

```output
"page.html"                https://example.com/docs/guide/page.html
"./page.html"              https://example.com/docs/guide/page.html
"../api/"                  https://example.com/docs/api/
"/root"                    https://example.com/root
"?y=2"                     https://example.com/docs/guide/intro.html?y=2
"#h"                       https://example.com/docs/guide/intro.html?x=1#h
"//cdn.example.net/a.js"   https://cdn.example.net/a.js
"https://other.org/"       https://other.org/
""                         https://example.com/docs/guide/intro.html?x=1
"a/../../../../b"          https://example.com/b
```

Reading the results:

- A **path-relative** reference (`page.html`, `./page.html`, `../api/`) replaces the *last segment* of the base path. `intro.html` is dropped, and the reference is appended to `/docs/guide/`.
- An **absolute-path** reference (`/root`) keeps the scheme and host and replaces the whole path.
- A query-only reference keeps the path but replaces query and fragment; a fragment-only reference keeps everything except the fragment.
- A **scheme-relative** (or protocol-relative) reference `//host/…` keeps only the scheme. It switches hosts, which is why it matters for security.
- An absolute reference ignores the base's components entirely.
- The empty reference is the base without its fragment.
- `..` can never climb above the root.

```mermaid title="Which parts come from the base"
flowchart TD
  R["Relative reference"] --> S{"Has scheme?"}
  S -->|yes| A["Use reference as-is"]
  S -->|no| H{"Starts with //?"}
  H -->|yes| B["Base scheme + reference"]
  H -->|no| P{"Starts with /?"}
  P -->|yes| C["Base scheme + host + reference path"]
  P -->|no| Q{"Empty path?"}
  Q -->|yes| D["Base up to path; reference query/fragment"]
  Q -->|no| E["Base directory + reference path"]
```

### The trailing-slash rule

Because a path-relative reference replaces the last segment, a base **without** a trailing slash behaves as if its last segment were a file:

```js title="trailing-slash.js"
console.log(new URL('users', 'https://api.example/v1').href);
console.log(new URL('users', 'https://api.example/v1/').href);
console.log(new URL('/users', 'https://api.example/v1/').href);
```

```output
https://api.example/users
https://api.example/v1/users
https://api.example/users
```

This is the most common bug when building API clients: configure `API_BASE = 'https://api.example/v1'`, call `new URL('users', API_BASE)`, and the `v1` silently disappears. Make API base URLs end with `/` and use references without a leading `/`.

### An invalid base always throws

The base is parsed first, and it must be an absolute URL. If it fails to parse, the constructor throws — **even when the first argument is already absolute** and would not need it:

```js title="bad-base.js"
for (const [input, base] of [['/x', 'not a url'], ['https://abs.example/p', 'nope']]) {
  try {
    console.log(new URL(input, base).href);
  } catch (e) {
    console.log(input, '->', e.name);
  }
}
```

```output
/x -> TypeError
https://abs.example/p -> TypeError
```

In a browser, the usual safe base is `location.href` (the current page) or `document.baseURI`, which also respects a `<base href>` element in the document head. `<base>` changes how *every* relative link on the page resolves, which is convenient for single-page apps served under a sub-path and a source of confusing bugs elsewhere; fragment links like `href="#top"` resolve against it too, so they can navigate away from the page. In Node.js there is no page, so you must always supply an absolute base.

## Worked example: a typed API client helper

```js title="api-url.js"
const API_BASE = 'https://api.example/v1/'; // trailing slash on purpose

function apiUrl(path, params = {}) {
  if (path.startsWith('/')) throw new Error('use a path relative to the API base');
  const u = new URL(path, API_BASE);
  for (const [key, value] of Object.entries(params)) {
    if (value == null) continue;                  // skip null and undefined
    if (Array.isArray(value)) value.forEach((v) => u.searchParams.append(key, v));
    else u.searchParams.set(key, String(value));
  }
  return u;
}

console.log(apiUrl('products', { q: 'tea & cake', tag: ['green', 'loose'], page: 2, sort: null }).href);
console.log(apiUrl('products/42/reviews').href);
```

```output
https://api.example/v1/products?q=tea+%26+cake&tag=green&tag=loose&page=2
https://api.example/v1/products/42/reviews
```

The helper rejects leading slashes so the `v1` prefix cannot be lost, skips empty values, turns arrays into repeated keys, and leaves all encoding to `URLSearchParams`.

## In real systems

Single-page apps read state from `new URL(location.href).searchParams` and write it back with `history.pushState(null, '', url)` ([[b3-history-api]]), so filters survive reloads and can be shared. Service workers use `new URL(event.request.url)` to route requests by `pathname`. Build tools and ES modules rely on `new URL('./worker.js', import.meta.url)` to locate assets relative to the current module rather than the page. And server code (Node.js, edge functions) uses `new URL(req.url, 'http://localhost')` to parse an incoming request path, because `req.url` is only the path and needs a dummy base.

## Trade-offs and alternatives

`URL` is strict: it throws on bad input, so wrap it in `try`/`catch` or use [[b3-url-canparse|URL.canParse() / URL.parse()]] when input is untrusted. Constructing objects in a tight loop has a small cost compared with string concatenation, but correctness almost always outweighs it. Libraries such as `qs` remain useful when a backend expects nested query syntax like `filter[price][min]=10`, which `URLSearchParams` does not interpret. Template strings are fine for fully constant URLs; as soon as any part is data, use the API.

## Common mistakes

- **Base without a trailing slash.** `new URL('x', 'https://a/b')` gives `https://a/x`.
- **`get` on repeated keys.** It returns the first value; use `getAll`.
- **Passing `undefined` into `URLSearchParams`.** It becomes the string `"undefined"`.
- **Expecting setters to throw.** Invalid values are ignored silently.
- **Decoding `searchParams` values again.** They are already decoded; calling `decodeURIComponent` on them corrupts values containing `%`.
- **Using `Object.fromEntries` for multi-valued queries.** Only the last value survives.

## Interview perspective

**"How would you add a query parameter to an existing URL?"** Parse it with `new URL`, call `searchParams.set` or `append`, and use `href`. Mention that this preserves the existing query and fragment and encodes the value.

**"What is `new URL('users', 'https://api.example/v1')`?"** `https://api.example/users`, because the base's last segment is replaced. Explain the trailing-slash fix.

**"How do you resolve a link the way the browser does?"** `new URL(href, document.baseURI)`, and note that `<base>` affects the result.

```quiz
Q: What does `new URL('?page=3', 'https://e.com/list?page=2#top').href` return?
- [ ] `https://e.com/?page=3`
- [x] `https://e.com/list?page=3`
- [ ] `https://e.com/list?page=3#top`
- [ ] `https://e.com/list?page=2&page=3`
> A query-only reference keeps the base's scheme, host and path, and replaces both the query and the fragment. The fragment is not carried over, and queries are not merged.
```

```quiz
Q: The query is `?tag=a&tag=b`. What does `searchParams.get('tag')` return?
- [x] `'a'`
- [ ] `'b'`
- [ ] `['a', 'b']`
- [ ] `'a,b'`
> `get` returns the first matching value. To read all of them, call `getAll('tag')`, which returns an array. `Object.fromEntries` would instead keep the last one.
```

```quiz
Q: Why does `new URL('https://ok.example/', 'nope')` throw?
- [ ] Because the input and base have different hosts
- [x] Because the base is parsed first and must be a valid absolute URL
- [ ] Because a base may only be used with relative input
- [ ] It does not throw; the base is ignored
> The constructor parses the base before looking at the input, and a failed base parse is an error regardless of whether the input needed it.
```

## Practice

1. Write `withParams(url, updates)` that returns a new URL string where keys with `null` values are deleted and others are set, without mutating the input.
2. Predict the result of resolving `../../x`, `.`, and `//evil.example` against `https://a.example/b/c/d`. Check with Node.
3. A page has `<base href="https://cdn.example/app/">`. Explain what happens when a user clicks `<a href="#faq">`.
4. Parse `location.search` for a `?ids=1,2,3` filter and for `?id=1&id=2&id=3`; compare the two designs.

## Quick revision {#quick-revision}

- `new URL(input, base?)` runs the WHATWG parser; throws `TypeError` on failure.
- All components except `origin` are writable; setters encode as needed and silently ignore invalid values.
- `String(url)` and `JSON.stringify` give `href`.
- `url.searchParams` is live. `get` (first) / `getAll` / `has` / `set` / `append` / `delete` / `sort` / `size`.
- Form encoding: space is `+`. Values from `searchParams` are already decoded.
- `null`/`undefined` become `"null"`/`"undefined"` strings; filter them out.
- Relative resolution: path-relative replaces last segment; `/x` replaces the path; `?q` replaces query and fragment; `#h` replaces fragment; `//host` changes host.
- Base without trailing slash loses its last segment. An invalid base always throws.
- In browsers use `document.baseURI` (respects `<base>`); in Node supply an absolute base.

## Key takeaways {#key-takeaways}

- The URL API gives you the browser's own parser, so your code reads URLs exactly as the browser does.
- Build and modify URLs through components and `searchParams`, never through string concatenation.
- `URLSearchParams` handles encoding and repeated keys; know the difference between `get`, `getAll` and `Object.fromEntries`.
- Relative resolution follows fixed rules; the trailing slash on a base decides whether its last segment survives.
- Be strict at boundaries: invalid input and invalid bases throw, and setters can silently ignore you.
