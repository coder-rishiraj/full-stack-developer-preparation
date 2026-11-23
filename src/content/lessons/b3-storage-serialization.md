---
summary: Web Storage stores only strings, so every number, boolean, object and date must be converted on the way in and rebuilt on the way out. You will learn what the implicit conversion does, what JSON keeps and loses, how to round-trip Dates, Maps, Sets and BigInts, and how to read stored data defensively with validation and versioning.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why Web Storage converts values to strings and predict what setItem stores for any value
  - Serialise and parse objects with JSON and list exactly which values JSON loses or rejects
  - Implement a replacer and reviver that round-trip Date, Map, Set and BigInt
  - Write a defensive load function that handles missing keys, corrupt data, schema changes and invalid shapes
---

## Introduction

The `Storage` interface behind `localStorage` and `sessionStorage` has a simple contract: keys and values are **strings**. When you call `setItem` with anything else, the browser does not refuse; it converts the value with `String()`. So `setItem('count', 5)` stores `"5"`, and `setItem('user', { name: 'Ada' })` stores `"[object Object]"`, quietly destroying the data.

Turning program values into a string and back is called **serialisation** (on the way in) and **deserialisation** or **parsing** (on the way out). Nearly every real use of Web Storage needs it, and nearly every bug with Web Storage is a serialisation bug: booleans that are always truthy, dates that become strings, `Map`s that come back empty, and pages that crash on start-up because one stored value is corrupt. This lesson makes the conversion deliberate.

## Before you start

- [[b3-web-storage]] — the `Storage` API: `getItem`, `setItem` and their return values.
- [[b1-json-stringify-parse]] — the basics of `JSON.stringify` and `JSON.parse`.
- [[b1-json-unsupported]] and [[b1-json-replacer-reviver]] — deeper JSON details that this lesson applies to storage.

## Why strings only?

Web Storage was specified around 2009 as a simple, synchronous key-value store that browsers could keep in memory and write to a small database. Strings have one obvious representation on disk and one obvious meaning in every browser. Early drafts of the specification allowed any structured-cloneable value, but browsers shipped string-only storage and the specification was changed to match. Richer values are the job of IndexedDB, which stores objects with the **structured clone algorithm** ([[b1-structured-clone]]).

The practical consequence is that the format of your stored data is *your* responsibility, including how you evolve it when the app changes.

## What setItem stores without help

`setItem(key, value)` stores `String(value)`. Knowing what `String()` does predicts every result:

| You pass | Stored string | Problem when read back |
|---|---|---|
| `5` | `"5"` | `"5" + 1` is `"51"` |
| `false` | `"false"` | truthy: `if ("false")` runs |
| `null` | `"null"` | not the same as a missing key (`getItem` returns `null`) |
| `undefined` | `"undefined"` | `JSON.parse("undefined")` throws |
| `{ name: 'Ada' }` | `"[object Object]"` | the data is gone |
| `[1, 2]` | `"1,2"` | the array structure is gone |
| `new Date(0)` | a locale-style date string | hard to parse reliably |

For a single string value (a theme name, a language code), storing it directly is fine. For anything else, choose a format explicitly. JSON is the standard choice.

## JSON round-trips, and what they lose

`JSON.stringify` turns a value into a JSON string; `JSON.parse` rebuilds plain data from it:

```js title="save-load.js"
const prefs = { theme: 'dark', fontSize: 18, beta: false, tags: ['a', 'b'] };
const text = JSON.stringify(prefs);
console.log(text);

const back = JSON.parse(text);
console.log(back.fontSize + 2, back.beta === false, Array.isArray(back.tags));
```

```output
{"theme":"dark","fontSize":18,"beta":false,"tags":["a","b"]}
20 true true
```

Numbers, booleans, strings, `null`, arrays and plain objects survive exactly. That covers most preferences and cached API responses. But JSON is a *data* format, not a JavaScript-value format, and many values do not survive:

```js title="json-losses.js"
const value = {
  name: 'Ada',
  joined: new Date('2024-03-01T10:00:00Z'),
  tags: new Set(['admin', 'beta']),
  scores: new Map([['math', 95]]),
  nickname: undefined,
  ratio: NaN,
  greet() { return 'hi'; },
};
const text = JSON.stringify(value);
console.log(text);
const back = JSON.parse(text);
console.log(typeof back.joined, back.tags, 'nickname' in back, back.ratio);
```

```output
{"name":"Ada","joined":"2024-03-01T10:00:00.000Z","tags":{},"scores":{},"ratio":null}
string {} false null
```

Walk through each loss:

- **`Date`** has a `toJSON` method that returns an ISO 8601 string, so it is saved, but it comes back as a *string*. `back.joined.getFullYear()` throws.
- **`Set` and `Map`** have no enumerable own properties, so they become `{}`: the contents are silently lost.
- **`undefined`** properties and **functions** are omitted from objects. (In arrays they become `null`: `JSON.stringify([undefined, () => 1])` is `"[null,null]"`.)
- **`NaN` and `Infinity`** become `null`.
- Class instances lose their prototype: they come back as plain objects without methods.

Two values make `JSON.stringify` **throw** instead: a **`BigInt`** (a `TypeError`; the message wording differs between engines) and a **circular reference** (also a `TypeError`). And `JSON.parse` throws a `SyntaxError` on malformed text, which is exactly what you get from a corrupted or hand-edited stored value. (All outputs above verified with Node 22; they are language behaviour, identical in browsers.)

## Round-tripping richer values

When you need those types back, `JSON.stringify` accepts a **replacer** function and `JSON.parse` a **reviver** function, each called for every key-value pair. The replacer turns special values into tagged plain objects; the reviver recognises the tags and rebuilds them:

```js title="replacer-reviver.js"
function replacer(key, value) {
  if (value instanceof Map) return { __type: 'Map', entries: [...value] };
  if (value instanceof Set) return { __type: 'Set', values: [...value] };
  if (typeof value === 'bigint') return { __type: 'BigInt', value: value.toString() };
  return value;
}

function reviver(key, value) {
  if (value && typeof value === 'object') {
    if (value.__type === 'Map') return new Map(value.entries);
    if (value.__type === 'Set') return new Set(value.values);
    if (value.__type === 'BigInt') return BigInt(value.value);
  }
  // Dates arrive here as ISO strings; revive them by field name
  if (key === 'joined' && typeof value === 'string') return new Date(value);
  return value;
}

const original = {
  joined: new Date('2024-03-01T10:00:00Z'),
  tags: new Set(['admin', 'beta']),
  scores: new Map([['math', 95]]),
  balance: 12345678901234567890n,
};
const text = JSON.stringify(original, replacer);
console.log(text);
const restored = JSON.parse(text, reviver);
console.log(restored.joined instanceof Date, restored.joined.getUTCFullYear());
console.log(restored.tags.has('beta'), restored.scores.get('math'), restored.balance);
```

```output
{"joined":"2024-03-01T10:00:00.000Z","tags":{"__type":"Set","values":["admin","beta"]},"scores":{"__type":"Map","entries":[["math",95]]},"balance":{"__type":"BigInt","value":"12345678901234567890"}}
true 2024
true 95 12345678901234567890n
```

Notice why the `Date` is handled differently. `JSON.stringify` calls a value's `toJSON` method *before* passing it to the replacer, so the replacer never sees a `Date` object, only its ISO string. You can either revive dates by field name, as here, or store them as numbers (`date.getTime()`) and convert them explicitly in your load function. The second option is often simplest. A `BigInt` is stored as a string because a JSON number would lose precision beyond 2^53.

For complex state, a schema library such as Zod can both validate and transform on load (`z.coerce.date()` for dates), which keeps these rules in one place.

## Reading defensively

A load function that will run on every page start must survive every state storage can be in: no value yet, a value from an older version of your app, a corrupted string, a hand-edited value with the wrong shape, or storage being unavailable. The pattern is: **check for null, parse inside `try`, migrate old versions, validate the shape, fall back to defaults.**

```js title="prefs-store.js"
// An in-memory stand-in so this runs anywhere; in a browser use localStorage.
const mem = new Map();
const storage = {
  getItem: (k) => (mem.has(k) ? mem.get(k) : null),
  setItem: (k, v) => mem.set(k, String(v)),
};

const PREFS_KEY = 'app:prefs';
const VERSION = 2;
const DEFAULTS = { theme: 'light', fontSize: 16 };

function isPrefs(x) {
  return x !== null && typeof x === 'object'
    && (x.theme === 'light' || x.theme === 'dark')
    && Number.isFinite(x.fontSize);
}

function loadPrefs() {
  const raw = storage.getItem(PREFS_KEY);
  if (raw === null) return DEFAULTS; // first visit
  try {
    const envelope = JSON.parse(raw);
    // Version 1 stored { dark: boolean }; migrate it on read
    if (envelope.v === 1) {
      envelope.data = { ...DEFAULTS, theme: envelope.data.dark ? 'dark' : 'light' };
    }
    return isPrefs(envelope.data) ? envelope.data : DEFAULTS;
  } catch {
    return DEFAULTS; // corrupt JSON must not break start-up
  }
}

function savePrefs(prefs) {
  storage.setItem(PREFS_KEY, JSON.stringify({ v: VERSION, data: prefs }));
}

console.log(loadPrefs());
storage.setItem(PREFS_KEY, '{oops');
console.log(loadPrefs());
storage.setItem(PREFS_KEY, JSON.stringify({ v: 1, data: { dark: true } }));
console.log(loadPrefs());
savePrefs({ theme: 'dark', fontSize: 18 });
console.log(storage.getItem(PREFS_KEY));
console.log(loadPrefs());
```

```output
{ theme: 'light', fontSize: 16 }
{ theme: 'light', fontSize: 16 }
{ theme: 'dark', fontSize: 16 }
{"v":2,"data":{"theme":"dark","fontSize":18}}
{ theme: 'dark', fontSize: 18 }
```

The five lines trace the five situations. With nothing stored, the defaults are used. A corrupt string throws inside `JSON.parse`, is caught, and falls back. A version-1 value is migrated to the new shape. A save writes an **envelope**, `{ v, data }`, so a future version of the app can tell which format it is reading. And a valid current value loads as written. Validation matters even for data you wrote yourself, because storage is shared with every script on the origin and editable in DevTools ([[b3-storage-security]]).

The in-memory `storage` object mimics the two `Storage` methods so the example runs outside a browser; replace it with `localStorage` in a page, and add the `QuotaExceededError` handling from [[b3-storage-quota]] around `setItem`.

## Performance of serialisation

`JSON.stringify` and `JSON.parse` run synchronously on the main thread, as does the `setItem` call that follows. For a few kilobytes this is negligible. For a megabyte-sized state tree saved on every change, it is a visible stall on each keystroke. Persist only the slices that need persisting, **debounce** writes (save at most every few hundred milliseconds, and on `pagehide`), and move large data to IndexedDB, which stores structured clones without a JSON step ([[b3-idb-vs-localstorage]]).

## Common mistakes

> [!MISTAKE] Parsing without a try block
> `JSON.parse(localStorage.getItem(k))` crashes the page on corrupt data. Wrap it, and fall back to defaults.

- **`JSON.parse(null)` surprise.** It returns `null` (because `String(null)` is the valid JSON `"null"`), so a missing key does not throw, but the next property access does. Check for `null` before using the result.
- **Expecting Dates back.** They return as strings; convert them.
- **Storing `Map` or `Set` with plain JSON.** They become `{}`. Convert to arrays or use a replacer.
- **Comparing stored booleans as booleans.** `"false"` is truthy; store JSON and parse, or compare with `=== 'true'`.
- **No version in the stored format.** The next release cannot tell old data from new.

## Interview perspective

**"How do you store an object in localStorage?"** `JSON.stringify` on write, `JSON.parse` in a `try` on read, with defaults for missing or invalid data. A strong answer lists what JSON loses (Dates, Map, Set, `undefined`, functions, `NaN`) and what throws (BigInt, circular references), and mentions versioning.

**"Why not just use IndexedDB?"** For small preferences, Web Storage's simplicity wins; for large or typed data, IndexedDB's structured clone avoids manual serialisation and does not block the main thread.

## Practice

1. Predict, then check, what `localStorage.getItem` returns after `setItem('x', [1, [2, 3]])`.
2. Extend the replacer and reviver to round-trip `Date` objects anywhere in the tree by tagging them in a `toJSON`-aware way (hint: store them as `{ __type: 'Date', ms }` by converting before stringifying).
3. Add a version-3 migration to `loadPrefs` that renames `fontSize` to `textScale`.

```quiz
Q: What does `JSON.parse(JSON.stringify({ when: new Date(0) })).when` evaluate to?
- [ ] A `Date` object for 1 January 1970
- [x] The string `"1970-01-01T00:00:00.000Z"`
- [ ] `{}`, because Date has no enumerable properties
- [ ] It throws, because Dates are not valid JSON
> `Date.prototype.toJSON` produces an ISO string during stringify, and `JSON.parse` has no way to know that string was a date, so it stays a string. Map and Set are the types that become `{}`.
```

```quiz
Q: Which value makes `JSON.stringify` throw rather than silently changing the data?
- [ ] `NaN`
- [ ] `undefined` as a property value
- [x] A `BigInt`
- [ ] A `Set`
> BigInt has no JSON representation and stringify throws a `TypeError`. `NaN` becomes `null`, `undefined` properties are omitted, and a `Set` becomes `{}`, all without an error, which makes those losses easy to miss.
```

## Quick revision {#quick-revision}

- Web Storage stores strings; `setItem` applies `String()`: `5 → "5"`, `false → "false"` (truthy), objects → `"[object Object]"`, arrays → `"1,2"`.
- Use JSON: `JSON.stringify` on write, `JSON.parse` inside `try` on read.
- JSON loses: Date (→ ISO string), Map/Set (→ `{}`), `undefined`/functions (omitted; `null` in arrays), `NaN`/`Infinity` (→ `null`), prototypes.
- JSON throws: BigInt, circular references (`TypeError`); parse throws `SyntaxError` on bad text.
- Replacer/reviver with type tags round-trip Map, Set, BigInt; Dates reach the replacer already as strings (`toJSON`), so revive by key or store milliseconds.
- Defensive load: null check → parse in `try` → migrate by version envelope `{ v, data }` → validate shape → defaults.
- Serialisation is synchronous: persist slices, debounce writes, move large data to IndexedDB.

## Key takeaways {#key-takeaways}

- Never pass non-strings to `setItem` and hope; choose a format, normally JSON.
- Know JSON's blind spots: dates come back as strings and Maps and Sets come back empty.
- Treat every read as possibly missing, old, corrupt or tampered with, and fall back to defaults.
- Version your stored format from the first release so later releases can migrate it.
- When serialisation itself becomes the cost, the data has outgrown Web Storage.
