---
summary: A URL is a structured string with precise parsing rules, and browsers follow the WHATWG URL Standard to turn text into scheme, host, port, path, query and fragment. You will learn what each part means, how the parser normalises messy input, and how percent-encoding keeps data from being mistaken for structure.
difficulty: intermediate
minutes: 50
objectives:
  - Name each component of a URL and explain which ones form the origin
  - Predict how the WHATWG parser normalises case, default ports, dot segments and spaces
  - Explain percent-encoding and why it exists
  - Choose between encodeURIComponent, encodeURI and URLSearchParams for a given piece of data
  - Debug double-encoding, plus-versus-space and malformed-sequence bugs
---

## Introduction

Every resource a browser loads is named by a **Uniform Resource Locator (URL)**: the page you navigate to, each script and image it pulls in, every `fetch()` call, every link. A URL looks like plain text, but it is a small structured language. The text `https://shop.example:8443/cart?coupon=SAVE10#summary` contains six separate pieces of information, and code that treats it as an ordinary string — splitting on `/`, gluing parts with `+` — gets edge cases wrong sooner or later.

**URL parsing** is the process of turning that text into its components according to a fixed algorithm. Browsers, Node.js and Deno all implement the same algorithm, defined by the **WHATWG URL Standard** (the "living standard" maintained by the Web Hypertext Application Technology Working Group). That shared definition matters: when the browser and your validation code disagree about what host a URL points at, attackers get an opening. Using the same parser everywhere — the `URL` class, covered in [[b3-url-api]] — removes that disagreement.

This lesson teaches the structure first, then how the parser cleans up input, then **percent-encoding**, the mechanism that lets arbitrary data travel inside a URL without breaking its structure.

## Before you start

- **Navigation basics** — what happens when the browser loads a URL. See [[b3-url-navigation]].
- **Origins** — the security boundary built from scheme, host and port. See [[b3-same-origin]].
- **JavaScript strings** — the examples run as plain JavaScript in Node.js 22 or any current browser.

## The intuition

Think of a postal address: country, city, street, house number, and a note on the envelope saying "attention: accounts department". Each part is read by a different party. The national postal service reads the country, the local office reads the street, and only the person inside the building reads the note.

A URL is layered the same way. The **scheme** tells the browser which protocol to speak. The **host** and **port** tell the network layer which machine to connect to. The **path** and **query** are read by the server to decide what to return. The **fragment** never leaves the browser at all — it is the note only the page itself reads. The analogy stops working in one place: a postal address tolerates typos that a human can correct, whereas the URL parser either applies a precise normalisation rule or rejects the input.

## URL components: scheme, host, port, path, query and hash {#b3-url-components}

A URL is made of up to eight components, in a fixed order. Here is a URL that uses all of them, and what a parser reports for each:

```js title="components.js"
const u = new URL(
  'https://user:pw@Shop.Example.COM:8443/a/b/../c%20d?q=1&q=2#top'
);

console.log('href    ', u.href);
console.log('protocol', u.protocol);
console.log('username', u.username, '| password', u.password);
console.log('host    ', u.host, '| hostname', u.hostname, '| port', u.port);
console.log('pathname', u.pathname);
console.log('search  ', u.search);
console.log('hash    ', u.hash);
console.log('origin  ', u.origin);
```

```output
href     https://user:pw@shop.example.com:8443/a/c%20d?q=1&q=2#top
protocol https:
username user | password pw
host     shop.example.com:8443 | hostname shop.example.com | port 8443
pathname /a/c%20d
search   ?q=1&q=2
hash     #top
origin   https://shop.example.com:8443
```

Notice that the parser already changed the input: the host was lower-cased and `/b/..` disappeared. Those normalisations are explained in the next section. First, each component.

The **scheme** (`https`, exposed as `protocol` with a trailing colon) names the protocol. The standard treats six schemes as **special**: `http`, `https`, `ws`, `wss`, `ftp` and `file`. Special schemes always have a host and a hierarchical path, and the parser applies extra rules to them (backslashes count as slashes, default ports are dropped). Other schemes, such as `mailto:`, `data:` or `javascript:`, are parsed more loosely: everything after the colon is mostly an opaque path.

The **userinfo** (`user:pw@`) is a legacy way of embedding credentials. Browsers still parse it, but it is a phishing tool — `https://bank.com@evil.example/` connects to `evil.example` — and you should never put credentials in URLs.

The **host** identifies the server. It can be a domain name, an IPv4 address or a bracketed IPv6 address such as `[::1]`. Domain names are case-insensitive, so the parser lower-cases them, and non-ASCII names are converted to their ASCII form, called **Punycode**: `münchen.de` becomes `xn--mnchen-3ya.de`. That conversion is why a host that *looks* familiar can be a completely different domain.

The **port** is the TCP (or QUIC) port number. If it equals the scheme's default — 80 for `http`, 443 for `https` — the parser stores it as the empty string, so `u.port` is `''` for `https://example.com:443/`. Code that reads `u.port` and expects `'443'` breaks on this.

The **path** (`pathname`) is a sequence of segments separated by `/`. For special schemes it always starts with `/`, so even `https://example.com` has the path `/`.

The **query** (`search`, with its leading `?`) carries parameters for the server. By convention it is a list of `key=value` pairs separated by `&`, but that convention belongs to HTML forms and [[b3-url-api|URLSearchParams]], not to the URL syntax itself; the parser sees only an opaque string.

The **fragment** (`hash`, with its leading `#`) identifies a location *inside* the resource. The browser never sends it to the server: a request for `/guide#install` asks the server for `/guide`. Pages use the fragment for in-page anchors, client-side routing and, more recently, [[b3-url-fragment-directives|text fragments]].

Finally, the **origin** is not a component but a value computed from three of them: scheme, host and port. It is the unit of the [[b3-same-origin|same-origin policy]]. Non-special schemes such as `data:` and `file:` produce an **opaque origin**, which serialises as the string `"null"`.

| Component | Example | Sent to server? | Part of origin? |
|---|---|---|---|
| scheme | `https:` | decides protocol | yes |
| userinfo | `user:pw` | as an `Authorization` header in some clients | no |
| host | `shop.example.com` | yes (DNS lookup and `Host` header) | yes |
| port | `8443` | yes (connection) | yes |
| path | `/a/c%20d` | yes | no |
| query | `?q=1&q=2` | yes | no |
| fragment | `#top` | **no** | no |

> [!NOTE] Absolute URLs need a scheme
> `example.com/page` is not a URL to the parser — `new URL('example.com/page')` throws `TypeError: Invalid URL`. The address bar accepts it because the browser guesses `https://` for you; that guessing is browser UI, not URL parsing.

## How the parser normalises input

The WHATWG parser is a state machine that reads the input one code point at a time. It does not only split; it also cleans up, so that two URLs meaning the same thing serialise to the same string. Knowing the cleanup rules lets you predict what `href` will be.

```js title="normalise.js"
console.log(new URL('HTTPS://Example.COM:443/').href);
console.log(new URL('https://example.com/a/./b/../c').href);
console.log(new URL('http://example.com/a b?x=a b#c d').href);
console.log(new URL('  https://x.com/a\tb\n ').href);
console.log(new URL('https://münchen.de/').hostname);
console.log(new URL('http://0x7f.1/').hostname);
console.log(new URL('https://evil.com\\@good.com').hostname);
```

```output
https://example.com/
https://example.com/a/c
http://example.com/a%20b?x=a%20b#c%20d
https://x.com/ab
xn--mnchen-3ya.de
127.0.0.1
evil.com
```

Line by line:

1. The scheme and host are lower-cased, and the default port `443` is removed.
2. **Dot segments** are resolved: `.` means "this directory" and is dropped; `..` removes the previous segment.
3. Spaces are not allowed in URLs, so the parser **percent-encodes** them as `%20` in path, query and fragment instead of failing.
4. Leading and trailing spaces and control characters are trimmed, and tabs and newlines *anywhere* are deleted. This is why `java\nscript:` still parses as the `javascript:` scheme — a fact that matters in [[b3-url-security]].
5. Non-ASCII host names become Punycode.
6. Hosts that look like numbers are parsed as IPv4 addresses in their many legacy forms (hex, octal, fewer than four parts), then printed in normal dotted form.
7. In special schemes a backslash is treated as `/`. So the `\` ends the host, and `@good.com` becomes part of the path. A naive check such as `url.includes('@good.com')` would wrongly trust this URL.

The last two rules are the reason to parse with the platform's parser instead of regular expressions: a regex written by reading the URL "the way a human would" disagrees with what the browser will actually connect to.

```mermaid title="Main stages of the WHATWG URL parser"
flowchart LR
  A["Raw string"] --> B["Trim; strip tab/newline"]
  B --> C["Scheme"]
  C --> D{"Special scheme?"}
  D -->|yes| E["Authority: userinfo, host, port"]
  D -->|no| F["Opaque path"]
  E --> G["Path: resolve . and .."]
  G --> H["Query"]
  H --> I["Fragment"]
  F --> H
```

When a step meets input it cannot fix — an empty host for `https://`, a port above 65535, a forbidden host character — parsing **fails**, and `new URL()` throws. Some problems are only **validation errors**: the parser records them, fixes the input (as with the space) and carries on. Browsers do not expose validation errors to scripts; they only matter for conformance checkers.

## URL encoding (percent-encoding and encodeURIComponent) {#b3-url-encoding}

**Percent-encoding** represents a byte as `%` followed by two hexadecimal digits. It exists because URLs use certain characters as structure — `/` separates path segments, `?` starts the query, `&` and `=` separate parameters, `#` starts the fragment — and because URLs historically had to be ASCII. If you want one of those characters as *data*, you must encode it so the parser does not read it as structure.

A text character is encoded in two steps: first it is converted to bytes using UTF-8, then each byte that needs escaping is written as `%XX`. So `é` (one character, two UTF-8 bytes `C3 A9`) becomes `%C3%A9`, and `€` (three bytes) becomes `%E2%82%AC`.

Consider a search box. A user searches for `cats & dogs`. If you build the URL by concatenation:

```js title="concat-bug.js"
const term = 'cats & dogs';
const bad = new URL('https://shop.example/search?q=' + term);
console.log(bad.searchParams.get('q'));
console.log([...bad.searchParams.keys()]);
```

```output
cats 
[ 'q', ' dogs' ]
```

The `&` was read as a separator, so the server sees a parameter `q` with value `cats ` and a second, meaningless parameter. The search is wrong, and if the value were an attacker's input they could inject parameters of their choosing. The fix is to encode the value before inserting it.

### The three JavaScript functions

JavaScript has two pairs of encoding functions, plus a deprecated legacy one.

`encodeURIComponent(s)` encodes **everything except** the unreserved characters `A–Z a–z 0–9 - _ . ! ~ * ' ( )`. That includes `/ ? & = # :`, so its output is safe to place *inside* one component — a single path segment or a single query value. `decodeURIComponent` reverses it.

`encodeURI(s)` encodes less: it leaves the structural characters `; / ? : @ & = + $ , #` alone, because it assumes its input is an *entire* URL whose structure should survive. It only fixes characters that can never appear raw, such as spaces and non-ASCII.

`escape()` is a pre-Unicode function that encodes `é` as `%E9` (Latin-1, not UTF-8). Servers decode that incorrectly. Do not use it.

```js title="encode-functions.js"
console.log(encodeURIComponent('a b&c=d/é?#'));
console.log(encodeURI('https://x.com/a b?q=é&r=1#h'));
console.log(decodeURIComponent('%E2%82%AC'));
console.log(escape('é'), 'vs', encodeURIComponent('é'));

try {
  decodeURIComponent('%E0%A4%A');
} catch (e) {
  console.log(e.name, e.message);
}
try {
  encodeURIComponent('\uD800');
} catch (e) {
  console.log(e.name, e.message);
}
```

```output
a%20b%26c%3Dd%2F%C3%A9%3F%23
https://x.com/a%20b?q=%C3%A9&r=1#h
€
%E9 vs %C3%A9
URIError URI malformed
URIError URI malformed
```

Both directions can throw `URIError`. Decoding throws when a `%` sequence is truncated or the bytes are not valid UTF-8 — which happens with user-edited or attacker-supplied URLs, so wrap `decodeURIComponent` in `try`/`catch` when its input is untrusted. Encoding throws on a **lone surrogate** (half of a UTF-16 pair, such as `'\uD800'`), which can appear when a string containing emoji is cut in the middle.

### Plus versus space

There are two encodings of a space. Generic percent-encoding uses `%20`. The older **`application/x-www-form-urlencoded`** format, used by HTML forms and by `URLSearchParams`, writes a space as `+` and therefore must encode a real plus sign as `%2B`.

```js title="plus-space.js"
console.log(new URLSearchParams({ q: 'a b+c' }).toString());
console.log(new URLSearchParams('q=a+b%2Bc').get('q'));
console.log(decodeURIComponent('a+b'));
```

```output
q=a+b%2Bc
a b+c
a+b
```

The last line is the trap: `decodeURIComponent` does not know about the form convention, so it leaves `+` as a plus sign. If a form-encoded query is decoded with `decodeURIComponent`, every space a user typed comes back as `+`. Match decoder to encoder: `URLSearchParams` for query strings, `decodeURIComponent` for values you encoded with `encodeURIComponent`.

### Which tool to use

| Situation | Use |
|---|---|
| Building or reading a query string | `URLSearchParams` (via `url.searchParams`) |
| Putting user data in one path segment | `encodeURIComponent(segment)` |
| Setting a whole path, hash or other component | assign to the `URL` property (`u.pathname = …`); the setter encodes what it must |
| Cleaning up an already-assembled URL with spaces | `encodeURI`, though parsing with `new URL()` does the same job |
| Anything | never `escape()` |

The setters on a `URL` object encode for you, but only what is *illegal* in that component — `u.pathname = '/a/b'` keeps the slash as structure. When a value may contain `/` and must stay one segment, encode it yourself first.

> [!MISTAKE] Double-encoding
> Encoding an already-encoded value turns `%20` into `%2520` (the `%` itself becomes `%25`). The server then sees the literal text `%20`. It typically happens when one layer calls `encodeURIComponent` and a second layer, such as an HTTP helper or `URLSearchParams`, encodes again. Encode exactly once, at the point where the value enters the URL.

## Worked example: building a safe product link

An online shop needs links of the form `/products/<category>/<name>?ref=<source>`, where category and name come from a database and may contain anything.

```js title="product-link.js"
function productUrl(origin, category, name, ref) {
  const u = new URL(origin);
  // Encode each segment so a '/' inside a name stays data, not a new segment.
  u.pathname = ['products', category, name].map(encodeURIComponent).join('/');
  u.searchParams.set('ref', ref);
  return u.href;
}

const link = productUrl('https://shop.example', 'tools/garden', 'Hoe #2 (50% off)', 'email&promo');
console.log(link);

const back = new URL(link);
const [, , category, name] = back.pathname.split('/').map(decodeURIComponent);
console.log({ category, name, ref: back.searchParams.get('ref') });
```

```output
https://shop.example/products/tools%2Fgarden/Hoe%20%232%20(50%25%20off)?ref=email%26promo
{
  category: 'tools/garden',
  name: 'Hoe #2 (50% off)',
  ref: 'email&promo'
}
```

Each segment is encoded individually, joined with real slashes, and assigned to `pathname`. The `/` inside `tools/garden` became `%2F`, so it is one segment; the `#` became `%23`, so it did not start a fragment; the `%` became `%25`. The query value is set through `searchParams`, which applies form encoding. Reading it back, splitting on `/` *before* decoding recovers exactly the original values — decoding first would turn `%2F` back into a separator.

## In real systems

Routers in frameworks such as React Router and Next.js parse `location.pathname` into segments and decode each one, which is why route parameters arrive decoded. Analytics and marketing links carry many query parameters (`utm_source` and friends) and are a frequent source of double-encoding bugs when they pass through redirects. Server frameworks decode the path before routing, so a request for `/files/a%2Fb` may be routed as `/files/a/b` depending on the framework — an inconsistency that has caused real path-traversal vulnerabilities. Security-sensitive checks, such as "is this redirect target on our own domain?", should always compare the parsed `hostname` or `origin`, never a substring of the raw text ([[b3-open-redirect]]).

## Common mistakes

- **Parsing URLs with `split` or regular expressions.** They disagree with the browser on backslashes, userinfo, IPv4 forms and whitespace. Use `new URL()`.
- **Expecting `port` to be `'443'`.** Default ports are stored as `''`; compare `origin` instead, or treat `''` as the scheme default.
- **Assuming the server sees the fragment.** It does not; anything after `#` stays in the browser.
- **Decoding a form query with `decodeURIComponent`.** Spaces stay as `+`. Use `URLSearchParams`.
- **Decoding untrusted input without `try`/`catch`.** One stray `%` throws `URIError` and can crash a request handler.
- **Using `encodeURI` for a value.** It leaves `&`, `=` and `#` alone, so a value containing them still breaks the URL.

## Interview perspective

**"Which parts of a URL make up the origin, and which are sent to the server?"** Origin is scheme, host and port. Everything except the fragment is sent; the host and port decide where, the path and query decide what. A strong answer mentions that the default port is implicit and that opaque origins serialise as `"null"`.

**"What is the difference between `encodeURI` and `encodeURIComponent`?"** One assumes a whole URL and preserves its delimiters; the other assumes a single component and encodes delimiters. Follow up with why `encodeURIComponent` is right for query values and why `URLSearchParams` is better still.

**"Why not validate a URL with a regex?"** Because security depends on agreeing with the browser's parser. Give the backslash example: `https://evil.com\@good.com` has host `evil.com`.

```quiz
Q: What is `new URL('https://example.com:443/a/../b').href`?
- [ ] `https://example.com:443/a/../b`
- [ ] `https://example.com:443/b`
- [x] `https://example.com/b`
- [ ] It throws, because `..` is not allowed
> The parser removes the port because 443 is the default for `https`, and resolves the dot segment, so `/a/..` disappears. Dot segments are legal input; they are normalised, not rejected.
```

```quiz
Q: A query was built with `URLSearchParams` and contains `q=red+shoes`. What does `decodeURIComponent('red+shoes')` return?
- [ ] `red shoes`
- [x] `red+shoes`
- [ ] `red%2Bshoes`
- [ ] It throws `URIError`
> `decodeURIComponent` only understands `%XX` sequences; `+` meaning space is a form-encoding convention it does not apply. `URLSearchParams` would return `red shoes`.
```

```quiz
Q: Which value is safe to insert into a URL as a single path segment, even if it contains `/` or `?`?
- [ ] `encodeURI(value)`
- [x] `encodeURIComponent(value)`
- [ ] `escape(value)`
- [ ] The raw value, because `new URL()` encodes it
> `encodeURIComponent` encodes the delimiters `/`, `?`, `#`, `&` and `=`. `encodeURI` preserves them because it expects a whole URL, `escape` uses Latin-1 instead of UTF-8, and the parser only encodes characters that are illegal — a `/` stays a separator.
```

## Practice

1. Predict, then check with Node, the `href`, `origin` and `port` of `HTTP://Example.com:80/./x/../y?#`.
2. Write `joinPath(base, ...segments)` that appends arbitrary user-supplied segments to a URL's path, keeping each as exactly one segment.
3. A colleague's log shows `q=caf%25C3%25A9`. Explain what went wrong and where the bug most likely is.
4. Explain why `https://good.com@evil.com/` and `https://evil.com\@good.com/` both point at `evil.com`.

## Quick revision {#quick-revision}

- URL = scheme, userinfo, host, port, path, query, fragment; origin = scheme + host + port.
- Special schemes: `http`, `https`, `ws`, `wss`, `ftp`, `file`. Others have opaque paths; `data:`/`file:` give origin `"null"`.
- The fragment is never sent to the server.
- Parser normalises: lower-cases scheme and host, drops default ports, resolves `.`/`..`, encodes spaces, strips tabs/newlines, Punycodes hosts, treats `\` as `/` in special schemes.
- `new URL()` throws `TypeError` on unparseable input, including scheme-less text.
- Percent-encoding = UTF-8 bytes as `%XX`. `encodeURIComponent` for one component; `encodeURI` for a whole URL; never `escape`.
- Forms and `URLSearchParams` use `+` for space and `%2B` for plus; `decodeURIComponent` does not.
- Both encode and decode can throw `URIError`. Encode exactly once.

## Key takeaways {#key-takeaways}

- A URL is structured data; parse it with the platform parser rather than string operations.
- The parser normalises input, so the string you wrote and `href` can differ — predictably.
- Security checks must compare parsed `hostname` or `origin`, because humans and parsers read tricky URLs differently.
- Percent-encoding lets data contain structural characters; encode each value once, with the function that matches its position.
- Query strings use form encoding, so handle them with `URLSearchParams`.
