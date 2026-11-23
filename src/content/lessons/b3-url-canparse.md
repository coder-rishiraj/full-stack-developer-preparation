---
summary: URL.canParse() answers "would new URL() accept this?" without throwing, and its sibling URL.parse() returns a URL or null. You will learn what they check, what they do not check, which runtimes support them, and how to use them for clean input validation.
difficulty: beginner
minutes: 25
objectives:
  - Use URL.canParse() and URL.parse() to validate input without try/catch
  - Explain why "parseable" does not mean "safe" or "reachable"
  - Write a validator that combines parsing with protocol and host checks
  - Choose between canParse, parse, the constructor and a feature-detected fallback
---

## Introduction

The `URL` constructor throws a `TypeError` when its input is not a valid URL. That is correct behaviour, but it makes simple questions awkward. To check whether a form field holds a URL, you had to write a `try`/`catch` block, create an object you might throw away, and treat an exception — normally a sign that something went wrong — as an ordinary "no" answer.

**`URL.canParse(input, base?)`** is a static method that runs the same WHATWG parser and returns `true` or `false` instead of throwing. **`URL.parse(input, base?)`**, added a little later, returns the parsed `URL` object or `null`. Together they make validation code shorter and clearer. Both are defined by the WHATWG URL Standard; this lesson builds on [[b3-url-api]].

## Before you start

- **The `URL` constructor and base argument** — see [[b3-url-api]].
- **What the parser normalises and rejects** — see [[b3-url-parsing]].

## How canParse and parse behave

The two methods take exactly the same arguments as the constructor and give exactly the same verdict. They only differ in how they report it.

```js title="canparse.js"
console.log(URL.canParse('https://x.com'));
console.log(URL.canParse('x.com'));                 // no scheme
console.log(URL.canParse('/p', 'https://x.com'));   // relative with base
console.log(URL.canParse('/p'));                    // relative without base
console.log(URL.canParse('https://exa mple.com'));  // space in host
console.log(URL.canParse('  https://x.com  '));     // outer spaces are trimmed

console.log(URL.parse('nope'));
console.log(URL.parse('/a', 'https://x.com')?.href);
```

```output
true
false
true
false
false
true
null
https://x.com/a
```

A relative reference such as `/p` is only valid together with a base, exactly as with `new URL()`. Leading and trailing spaces are accepted because the parser trims them — so if your form should reject them, check for that separately.

Compare the old pattern with the new ones:

```js title="three-styles.js"
const input = 'https://shop.example/cart';

// 1. Constructor: exceptions as control flow
let viaTry = null;
try {
  viaTry = new URL(input);
} catch {
  viaTry = null;
}

// 2. canParse: a boolean, then parse again if you need the object
const ok = URL.canParse(input);
const viaCan = ok ? new URL(input) : null;

// 3. parse: one call, object or null
const viaParse = URL.parse(input);

console.log(viaTry.href, viaCan.href, viaParse.href);
```

```output
https://shop.example/cart https://shop.example/cart https://shop.example/cart
```

Use `canParse` when you only need a yes or no — enabling a submit button, filtering a list. Use `parse` when you will use the result, because `canParse` followed by `new URL()` parses the string twice.

### Support

`URL.canParse` shipped in Chrome 120, Firefox 115, Safari 17 and Node.js 19.9 (also backported to 18.17). `URL.parse` shipped later: Chrome 126, Firefox 126, Safari 18 and Node.js 22.1. If you support older browsers, feature-detect and fall back:

```js title="fallback.js"
const parseUrl =
  typeof URL.parse === 'function'
    ? (input, base) => URL.parse(input, base)
    : (input, base) => {
        try {
          return new URL(input, base);
        } catch {
          return null;
        }
      };

console.log(parseUrl('ftp://files.example/a')?.protocol, parseUrl('::bad::'));
```

```output
ftp: null
```

## What "can parse" does not tell you

`canParse` answers a narrow question: does this string follow the URL syntax? It says nothing about whether the URL is *safe*, *intended* or *reachable*. All of these return `true`:

```js title="parseable-not-safe.js"
const samples = [
  'javascript:alert(1)',
  'data:text/html,<h1>hi</h1>',
  'http://127.0.0.1:6379/',
  'https://good.example@evil.example/',
  'mailto:someone@example.com',
  'anything:goes',
];
for (const s of samples) console.log(URL.canParse(s), s);
```

```output
true javascript:alert(1)
true data:text/html,<h1>hi</h1>
true http://127.0.0.1:6379/
true https://good.example@evil.example/
true mailto:someone@example.com
true anything:goes
```

Any string of the form `letters:rest` has a valid scheme, so almost anything with a colon passes. A validator for "a link users may click" or "a URL our server may fetch" therefore needs a second step: parse, then inspect the components. That step is covered in depth in [[b3-url-security]].

```js title="validate-link.js"
function parseHttpUrl(input) {
  const u = URL.parse(input.trim());
  if (!u) return { ok: false, reason: 'not a URL' };
  if (u.protocol !== 'https:' && u.protocol !== 'http:') {
    return { ok: false, reason: `scheme ${u.protocol} not allowed` };
  }
  if (u.username || u.password) return { ok: false, reason: 'credentials in URL' };
  return { ok: true, href: u.href };
}

for (const s of ['example.com', 'javascript:alert(1)', 'https://a@b.example', ' https://Example.com/x ']) {
  console.log(JSON.stringify(s), parseHttpUrl(s));
}
```

```output
"example.com" { ok: false, reason: 'not a URL' }
"javascript:alert(1)" { ok: false, reason: 'scheme javascript: not allowed' }
"https://a@b.example" { ok: false, reason: 'credentials in URL' }
" https://Example.com/x " { ok: true, href: 'https://example.com/x' }
```

Notice that the validator returns the **normalised** `href`, not the user's original string. Storing and using the parsed form means every later consumer sees the same URL your checks saw.

> [!TIP] Users type "example.com"
> People rarely type the scheme. For a friendlier form, try `URL.parse(input)` first, and if it fails and the input contains no `:`, try `URL.parse('https://' + input)`. Do the scheme check afterwards either way.

## canParse versus the browser's own validation

An `<input type="url">` element has built-in validation, but it checks something slightly different: the value must be an absolute URL, and the browser's form validity is what changes, not an exception. It also accepts `javascript:` URLs. `canParse` gives you the same parser in script, works in Node.js and workers, and supports a base. For forms, use both: the input type for the on-screen keyboard and native error message, and script validation for the rules that matter.

## In real systems

Settings pages that accept a webhook or profile link use `URL.parse` plus a protocol allowlist. Server code that fetches user-supplied URLs (link previews, image proxies) parses first, then checks the resolved host against private address ranges to avoid **Server-Side Request Forgery (SSRF)** — note that this needs a DNS-aware check too, because a public-looking name can resolve to `127.0.0.1`. Routers and analytics libraries use `canParse` to skip malformed `href` values instead of crashing on them.

## Common mistakes

- **Treating `canParse` as a safety check.** `javascript:` and `data:` pass. Always check `protocol`.
- **Forgetting the base for relative input.** `URL.canParse('/x')` is `false`; pass a base if relative paths are acceptable.
- **Parsing twice.** `canParse` then `new URL` does the work twice; use `URL.parse`.
- **Using `URL.parse` without checking support** when your audience includes browsers older than 2024.
- **Storing the raw input after validating the parsed one.** Store `href` so validation and use agree.

## Interview perspective

**"How would you validate a URL field?"** Parse with `URL.parse` (or `try`/`new URL`), then allowlist `protocol`, reject credentials, optionally check `hostname`. Point out that "valid URL" is not "safe URL". A strong answer mentions normalisation and storing the parsed `href`.

**"Why add `canParse` when `try`/`catch` exists?"** It avoids using exceptions for an expected outcome, is shorter, and makes intent obvious; `URL.parse` also returns the object.

```quiz
Q: What does `URL.canParse('javascript:alert(1)')` return?
- [ ] `false`, because `javascript:` URLs are dangerous
- [x] `true`, because it is syntactically a valid URL
- [ ] It throws a `TypeError`
- [ ] `false` in browsers and `true` in Node.js
> `canParse` only checks syntax, and `javascript:` is a well-formed scheme. Deciding which schemes are allowed is the caller's job.
```

```quiz
Q: You need the parsed URL object if the input is valid. Which is best on current runtimes?
- [ ] `URL.canParse(s) && new URL(s)`
- [x] `URL.parse(s)`
- [ ] `new URL(s)` with no error handling
- [ ] `s.match(/^https?:\/\//)`
> `URL.parse` parses once and returns the object or `null`. The `canParse` version parses twice, the bare constructor throws on bad input, and a regex disagrees with the real parser.
```

## Practice

1. Extend `parseHttpUrl` to accept input without a scheme by retrying with `https://`.
2. Write `isSameSiteLink(href)` that uses `URL.parse(href, location.href)` and compares origins.
3. List three inputs that `canParse` accepts but a link field should reject, and the check that rejects each.

## Quick revision {#quick-revision}

- `URL.canParse(input, base?)` → boolean; `URL.parse(input, base?)` → `URL` or `null`. Same verdict as `new URL()`.
- Support: `canParse` Chrome 120, Firefox 115, Safari 17, Node 19.9/18.17; `parse` Chrome 126, Firefox 126, Safari 18, Node 22.1.
- Relative input needs a base; outer whitespace is trimmed.
- Parseable is not safe: `javascript:`, `data:`, credentials and internal IPs all parse.
- Validate = parse, then check `protocol`, credentials, host; store the normalised `href`.

## Key takeaways {#key-takeaways}

- `canParse` and `parse` replace `try`/`catch` around `new URL()` for expected failures.
- Prefer `URL.parse` when you need the object, and feature-detect for older browsers.
- Syntax validation is only step one; security comes from inspecting the parsed components.
