---
summary: Fragment directives are instructions placed after `:~:` in a URL fragment and read only by the browser. The one in use today, the text fragment, scrolls to and highlights a quoted passage on a page that has no anchor there. You will learn the syntax, how browsers match and hide it, its privacy restrictions, and how to style or opt out of it.
difficulty: intermediate
minutes: 30
objectives:
  - Write text-fragment links using start, end, prefix and suffix terms
  - Explain why the directive is hidden from page scripts and which restrictions protect privacy
  - Feature-detect support and style the highlighted text with ::target-text
  - Decide when to generate text fragments and how to opt a page out
---

## Introduction

A classic fragment, `https://example.com/guide#install`, scrolls to the element whose `id` is `install`. That only works if the page author put an `id` there. If you want to link someone to a particular sentence in the middle of a long article, there was no way to do it.

**Fragment directives** extend the fragment with instructions meant for the browser instead of the page. They start with the delimiter `:~:` and are defined in the WICG *URL Fragment Text Directives* specification. The only directive browsers implement today is the **text directive**, usually called a **text fragment**:

```text
https://example.com/article#:~:text=the%20quick%20brown%20fox
```

When the browser loads that URL, it finds the first occurrence of "the quick brown fox" on the page, scrolls it into view and highlights it. You have probably already met this: search engines add text fragments to result links so the page opens at the passage that matched your query, and Chrome's "Copy link to highlight" menu item creates them.

This lesson describes browser behaviour from the specification and vendor documentation; the examples that run in Node.js only show how the URL is parsed, since Node has no page to scroll.

## Before you start

- **URL components and the fragment** — the part after `#` is never sent to the server. See [[b3-url-parsing]].
- **Percent-encoding** — directive terms must be encoded. See [[b3-url-parsing]].

## Syntax

The fragment directive comes after `:~:` inside the fragment. It can follow an ordinary fragment, so `#intro:~:text=…` first targets the element `#intro` in older browsers and the text in supporting ones.

A text directive has up to four parts:

```text
#:~:text=[prefix-,]textStart[,textEnd][,-suffix]
```

| Part | Meaning |
|---|---|
| `textStart` | Required. The text to find, or the start of a range. |
| `textEnd` | Optional. If present, the match is the range from `textStart` to `textEnd`, which can span elements. |
| `prefix-` | Optional context that must appear immediately *before* the match (marked by a trailing `-`). |
| `-suffix` | Optional context that must appear immediately *after* (marked by a leading `-`). |

Prefix and suffix are not highlighted; they only disambiguate. If the word "error" appears twenty times, `#:~:text=common-,error,-messages` selects the occurrence in "common error messages".

Several directives can be joined with `&`, each highlighted separately: `#:~:text=first%20point&text=second%20point`.

Because `-`, `,` and `&` are syntax, any of them that appear in the text must be **percent-encoded** (`%2D`, `%2C`, `%26`), together with spaces and non-ASCII characters. `encodeURIComponent` encodes spaces, `,` and `&` but leaves `-` alone, so a builder needs one extra replacement:

```js title="build-text-fragment.js"
function encodeTerm(s) {
  return encodeURIComponent(s).replace(/-/g, '%2D');
}

function textFragmentUrl(pageUrl, { start, end, prefix, suffix }) {
  const parts = [];
  if (prefix) parts.push(encodeTerm(prefix) + '-');
  parts.push(encodeTerm(start));
  if (end) parts.push(encodeTerm(end));
  if (suffix) parts.push('-' + encodeTerm(suffix));
  const u = new URL(pageUrl);
  u.hash = ':~:text=' + parts.join(',');
  return u.href;
}

console.log(textFragmentUrl('https://example.com/post', { start: 'well-known, fast' }));
console.log(textFragmentUrl('https://example.com/post', {
  prefix: 'common', start: 'error', suffix: 'messages',
}));
console.log(textFragmentUrl('https://example.com/post', { start: 'In 2020', end: 'shipped.' }));
```

```output
https://example.com/post#:~:text=well%2Dknown%2C%20fast
https://example.com/post#:~:text=common-,error,-messages
https://example.com/post#:~:text=In%202020,shipped.
```

## How the browser applies a text fragment

When a navigation finishes, a supporting browser removes the fragment directive from the URL that the page can see, then searches the rendered text for a match:

1. **Matching** is case-insensitive and works on the page's visible text, ignoring markup — a match can cross `<em>` or even block boundaries for range matches. It must fall on word boundaries, so `text=cat` does not match inside "concatenate". Hidden content (`display: none`) is not searched; content in `hidden="until-found"` and closed `<details>` elements can be revealed in browsers that support those features.
2. **Scrolling** moves the first match into view, typically centred, like `scrollIntoView`.
3. **Highlighting** marks the matched text until the user interacts with the page. If nothing matches, the page loads normally and nothing visible happens — the link silently degrades.

```mermaid title="What happens to #:~:text= on navigation"
flowchart TD
  A["Navigate to URL with :~:"] --> B["Strip directive from page-visible URL"]
  B --> C{"Allowed? user activation, top-level frame"}
  C -->|no| N["Ignore directive"]
  C -->|yes| D{"Text match found?"}
  D -->|no| N
  D -->|yes| E["Scroll into view and highlight"]
```

### Hidden from the page

The directive is meant for the browser only. In supporting browsers, `location.hash`, `location.href` and `document.URL` do not include it: for `https://example.com/#intro:~:text=foo`, scripts see `#intro`. This prevents existing scripts, especially hash-based routers, from breaking on an unfamiliar fragment, and it stops a page from learning what text the referrer asked to highlight. A plain parser such as `new URL()` is not the browser's navigation logic, so it keeps the directive as part of the hash:

```js title="parser-keeps-it.js"
const u = new URL('https://example.com/#intro:~:text=foo');
console.log(u.hash);
console.log(u.hash.split(':~:')[0]);
```

```output
#intro:~:text=foo
#intro
```

### Privacy restrictions

Highlighting text reveals something — scroll position and timing can leak whether a page contains a given phrase. That would enable **cross-site search** attacks, where an attacker page guesses private text on another site (for example "Diagnosis: diabetes" in a medical portal). The specification therefore limits when text fragments activate:

- The navigation must come from a **user activation** (a click, typing in the address bar), not from script running on its own.
- It applies to **top-level** navigations; directives in cross-origin iframes are ignored.
- Same-document navigations and script-initiated navigations are further restricted, so a page cannot repeatedly probe itself.
- The page cannot detect whether a match was found, and highlighting does not fire events the page can observe.

### Feature detection, styling and opting out

Supporting browsers expose `document.fragmentDirective` (an object with no useful members yet), so detection is `'fragmentDirective' in document`. Support: Chrome and Edge since version 80/83 (2020), Safari since 16.1 (2022), Firefox since 131 (2024).

You can restyle the highlight with the **`::target-text`** pseudo-element:

```css title="highlight.css"
::target-text {
  background-color: #ffe98a;
  color: inherit;
}
```

A page whose layout must never scroll on load can opt out with the HTTP response header `Document-Policy: force-load-at-top`, which disables text-fragment scrolling as well as ordinary fragment scrolling and scroll restoration. Use it sparingly; it removes a feature users rely on.

## In real systems

Search engines append text fragments to results; documentation sites and note-taking tools offer "link to this passage" buttons that generate them. Because links are fragile — any edit to the matched text breaks them — good generators pick short, distinctive `textStart`/`textEnd` pairs plus prefix and suffix when the text repeats. Support teams use them in help-centre replies to point users at the exact sentence. Pages with hash-based routing usually need no changes, because the directive is stripped before scripts see the hash.

## Trade-offs and limitations

Text fragments need no cooperation from the page author, but they are brittle: content edits, A/B tests, translation and lazy-loaded text (not yet rendered when matching runs) all cause silent misses. They target text, not elements, so prefer a stable `id` anchor when you control the page. They only work for HTML documents that render text; they do not apply inside PDFs in every browser. And they rely on the browser, so old browsers ignore the directive and simply load the page top, or scroll to the element named before `:~:`.

## Common mistakes

- **Not encoding `-`, `,` or `&` in the text.** The directive is misparsed and silently fails.
- **Reading the directive from `location.hash`.** Supporting browsers strip it; the page cannot see it by design.
- **Expecting it to fire from `location.href = …` in a timer.** Without user activation it is ignored.
- **Matching part of a word.** Matches must align with word boundaries.
- **Using text fragments for your own navigation.** Use `id` anchors you control.

## Interview perspective

**"What is `#:~:text=` and why can't the page read it?"** A text directive for the browser, stripped from the page-visible URL so existing scripts are unaffected and so the page cannot learn the requested text. Follow up by explaining the cross-site search risk and the user-activation and top-level-only restrictions.

```quiz
Q: In a supporting browser, a user clicks a link to `https://site.example/#faq:~:text=refund`. What does `location.hash` return on that page?
- [ ] `#faq:~:text=refund`
- [x] `#faq`
- [ ] `#:~:text=refund`
- [ ] An empty string
> The browser removes the fragment directive before exposing the URL to the page, but the ordinary fragment before `:~:` remains.
```

```quiz
Q: Why must a text fragment's text encode `-` as `%2D`?
- [ ] Because URLs cannot contain hyphens
- [x] Because `-` marks the prefix and suffix terms in the directive syntax
- [ ] Because `encodeURIComponent` requires it
- [ ] Because matching is case-sensitive
> A trailing `-` ends a prefix and a leading `-` starts a suffix, so a literal hyphen would be misread. `encodeURIComponent` does not encode `-`, which is why builders add that replacement.
```

## Practice

1. Write a text fragment that highlights the second of two identical sentences on a page using a prefix.
2. Extend `textFragmentUrl` to accept an array of directives joined with `&`.
3. Explain to a product manager why a text-fragment link in an old email no longer highlights anything.

## Quick revision {#quick-revision}

- Fragment directive: everything after `:~:` in the fragment; read by the browser only.
- Text directive: `text=[prefix-,]start[,end][,-suffix]`; multiple joined with `&`.
- Percent-encode spaces, `,`, `&` and `-` in terms.
- Matching: case-insensitive, whole words, visible text; first match scrolled into view and highlighted; failures are silent.
- Stripped from `location.hash`/`href`; `new URL()` keeps it.
- Needs user activation and a top-level navigation; prevents cross-site search leaks.
- Detect with `'fragmentDirective' in document`; style with `::target-text`; opt out with `Document-Policy: force-load-at-top`.
- Support: Chromium 80+, Safari 16.1+, Firefox 131+.

## Key takeaways {#key-takeaways}

- Text fragments let anyone link to a passage without an anchor, at the cost of breaking when text changes.
- The syntax is small but encoding-sensitive; generate links programmatically.
- The browser deliberately hides the directive and limits activation to protect privacy.
- Prefer `id` anchors for pages you own; treat text fragments as a progressive enhancement.
