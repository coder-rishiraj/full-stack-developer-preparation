---
summary: Every browser tab keeps a list of the pages it has visited, and `window.history` is the page's limited window onto that list. You will learn how the list behaves as you navigate and go back, what `history.length` and `history.state` really tell you, and why `back()`, `forward()` and `go()` do not take effect immediately.
difficulty: beginner
minutes: 35
objectives:
  - Explain session history as an ordered list of entries with a current position
  - Trace how navigating, going back and navigating again change that list
  - Use back(), forward() and go() and explain why they are asynchronous
  - Explain what history.length, history.state and history.scrollRestoration expose, and what they hide
---

## Introduction

When you click a link, then another, then press the browser's Back button, you land on the previous page. Press Forward and you return. The browser can do this because every tab keeps a record of where it has been, in order, along with a marker for where you are now. That record is called the **session history** of the tab.

JavaScript on a page can see and drive a small part of that record through the global `history` object (strictly, `window.history`, an instance of the `History` interface). It can ask how many entries there are, move backwards or forwards, and — through the [[b3-history-api|History API]] methods `pushState` and `replaceState` — add or rewrite entries without loading a new page. That last ability is what makes client-side routing in single-page applications possible.

Engineers meet `history` in three situations: building or debugging a router (React Router, Vue Router, the Next.js App Router all sit on top of it), implementing "Back" buttons and "Cancel" flows inside an app, and explaining odd behaviour such as "the Back button skipped my page" or "Back left the URL unchanged". All three need an accurate model of the list underneath, which this lesson builds.

## Before you start

- [[b3-window-object]] — `history` is a property of `window`, like `location` and `navigator`.
- [[b3-location]] — `location` reads and changes the *current* URL; `history` moves *between* entries. The two are easy to confuse.
- [[b3-url-navigation]] — what a navigation is and what the browser does when it loads a page.
- [[b3-browser-event-loop]] — helpful for understanding why `history.back()` finishes later, not on the same line.

## The intuition

Picture a stack of index cards on your desk with a paper clip on one of them. Each card is a page you visited. The clip marks the page you are looking at. Going Back moves the clip down one card; going Forward moves it up. Nothing is thrown away by moving the clip.

Now, while the clip is on an older card, you click a new link. The browser writes a new card and places it directly above the clipped one — and throws away every card that used to be above it. You can no longer go Forward to them. This "branch is cut off" behaviour surprises many people, and it is the single most important rule of the model.

The analogy stops working in one place: a page can't look at the other cards. Script sees only how many cards there are and the data attached to the current one. The URLs of other entries are hidden, because they would reveal your browsing to whatever site you happen to be on.

## History Stack Model {#b3-history-stack}

The **history stack model** is the way to think about a tab's session history: an ordered list of **session history entries** plus an index pointing at the **current entry**. It is usually called a stack, but it behaves more like a list with a cursor, because you can move the cursor down and back up without removing anything.

Each entry records at least a URL and the document that showed it. Entries created by `pushState` also carry a **state object** (any structured-cloneable value the page stored), and browsers keep extra data such as the scroll position, so that Back can restore where you were reading.

Three operations change the list:

| Operation | What happens to the list | Current index |
|---|---|---|
| A normal navigation (link, form, `location.href = …`, `pushState`) | Entries after the current one are removed; a new entry is appended | Moves to the new entry |
| A replacement (`location.replace()`, `replaceState`) | The current entry is overwritten; nothing else changes | Unchanged |
| A traversal (Back, Forward, `history.go(n)`) | Nothing is added or removed | Moves by *n* |

The model is easiest to understand by running it. The program below is a plain JavaScript simulation, not the browser's code, but it follows the same rules, including the truncation on a new navigation and ignoring traversals that would leave the list.

```js title="session-history-model.js"
// A tiny model of one tab's session history: a list plus a cursor.
class SessionHistory {
  constructor(url) {
    this.entries = [url];
    this.index = 0;
  }
  navigate(url) {
    // A new navigation discards every entry after the current one.
    this.entries.splice(this.index + 1);
    this.entries.push(url);
    this.index++;
  }
  go(delta) {
    const target = this.index + delta;
    // Out-of-range traversals are silently ignored, as in browsers.
    if (target >= 0 && target < this.entries.length) this.index = target;
  }
  show(label) {
    const view = this.entries.map((u, i) => (i === this.index ? `[${u}]` : u));
    console.log(label.padEnd(16), view.join(' '), ' length =', this.entries.length);
  }
}

const h = new SessionHistory('/home');
h.show('start');
h.navigate('/products'); h.show('click products');
h.navigate('/products/42'); h.show('click item 42');
h.go(-1); h.show('back');
h.go(-1); h.show('back');
h.go(5); h.show('go(5)');
h.go(1); h.show('forward');
h.navigate('/cart'); h.show('click cart');
```

```output
start            [/home]  length = 1
click products   /home [/products]  length = 2
click item 42    /home /products [/products/42]  length = 3
back             /home [/products] /products/42  length = 3
back             [/home] /products /products/42  length = 3
go(5)            [/home] /products /products/42  length = 3
forward          /home [/products] /products/42  length = 3
click cart       /home /products [/cart]  length = 3
```

Read the last two lines carefully. After going Forward to `/products`, clicking "cart" did not insert `/cart` between `/products` and `/products/42`; it removed `/products/42` entirely. The length stayed at 3 even though four different pages were visited. This is why `history.length` is not "pages visited": it is "entries currently in the list".

```mermaid title="A new navigation while on an older entry cuts off the forward branch"
flowchart LR
  A["/home"] --> B["/products (current)"]
  B -.->|"removed"| C["/products/42"]
  B -->|"new entry"| D["/cart"]
```

Some details complete the model:

- **The list belongs to the tab, not to one page.** Entries from different origins sit in the same list. If you went from `news.example` to `shop.example`, Back on the shop page returns to the news site. Each page can only see entries indirectly through `history.length`.
- **Iframes share it.** The spec calls the combined list for a tab and all its nested frames the *joint session history*. If an iframe navigates, that adds an entry to the tab's history, so the Back button may change the iframe rather than the top page. This regularly confuses people embedding third-party widgets.
- **The list has a cap.** Browsers limit how many entries a tab keeps; Chromium keeps 50 and drops the oldest. Code should never depend on an exact large `history.length`.
- **Some entries can be skipped.** Chromium marks entries that a page added without any user interaction (for example, a script that calls `pushState` repeatedly on load) so that the Back button skips them. This "history manipulation intervention" exists to stop pages trapping users. Scripted `history.back()` still visits them.
- **Same-document entries.** Several entries may share one document: changing only the fragment (`#section-2`) or calling `pushState` creates a new entry without loading a new page. Moving between such entries fires `popstate` instead of loading anything; see [[b3-popstate-event]].

> [!NOTE] Why the browser hides other entries
> If `history` exposed the URLs of entries, any site you reached by a link could read where you had been earlier in the tab, including private pages on other sites. The API exposes only the count and the current entry's state, by design.

## What the history object exposes

The `History` interface is small. Everything it offers falls into four groups.

| Member | Type | Meaning |
|---|---|---|
| `history.length` | number, read-only | Number of entries in the tab's session history, including the current one |
| `history.state` | any, read-only | A copy of the state object stored on the current entry, or `null` |
| `history.scrollRestoration` | `'auto'` or `'manual'` | Whether the browser restores scroll position when traversing to this entry |
| `back()`, `forward()`, `go(delta)` | methods | Traverse the list (next section) |
| `pushState()`, `replaceState()` | methods | Add or rewrite entries without a page load ([[b3-history-api]]) |

`history.length` is the number shown in our simulation. A freshly opened tab has a length of 1. It counts entries for every origin in the tab, so it is useful only for rough checks.

`history.state` returns the value that `pushState` or `replaceState` stored on the current entry. A normally loaded page has `null`. The value you read is a *copy*: the browser serialised it with the structured clone algorithm when you stored it, which is why functions and DOM nodes cannot be stored and why mutating the returned object does not change the stored one.

`history.scrollRestoration` controls a convenience. With the default `'auto'`, going Back to an entry restores its scroll position. Single-page applications that render content asynchronously often set it to `'manual'`, because the browser restores the scroll before the content exists, so the page jumps to the top. With `'manual'`, the application saves and restores scroll positions itself (React Router's `<ScrollRestoration>` component does this).

## back / forward / go {#b3-history-back-forward}

The three traversal methods move the current-entry marker without creating or removing entries. They do what the browser's own Back and Forward buttons do.

- `history.back()` moves one entry back. It is the same as `history.go(-1)`.
- `history.forward()` moves one entry forward. It is the same as `history.go(1)`.
- `history.go(delta)` moves by `delta` entries: `go(-2)` goes back two, `go(3)` forward three. `go(0)` and `go()` with no argument **reload** the current page, like `location.reload()`.

If the target is outside the list — `back()` on the first entry, `go(5)` when there are only two entries ahead — nothing happens and no error is thrown. There is no return value to check either: every one of these methods returns `undefined`.

### They are asynchronous

The most important fact about these methods is that they do not traverse immediately. Calling `history.back()` *queues* a traversal; the browser performs it later, after your current code has finished. In the browser, this code shows it (it needs a real page, so it was not run for this lesson):

```js title="back-is-async.js"
// Assume the user went /home -> /settings and this runs on /settings.
console.log('before:', location.pathname); // before: /settings
history.back();
console.log('after:', location.pathname);  // after: /settings  (not yet /home)

window.addEventListener('popstate', () => {
  // Runs later, only if /home and /settings are entries of the same document
  // (for example, both created by a client-side router).
  console.log('now at:', location.pathname); // now at: /home
});
```

Two consequences follow. First, code after `history.back()` still runs on the old page, so do not read `location` or `history.state` straight after the call and expect the new values. If both entries belong to the same document, listen for `popstate`; if going back loads a different document, your current page is unloaded and none of its later code runs. Second, there is no promise to await and no callback parameter. The newer Navigation API (`navigation.back()`), available first in Chromium-based browsers, returns promises for exactly this reason; check support before relying on it.

### What a traversal actually does

When the queued traversal runs, the browser looks at the target entry:

- If the target entry belongs to the **same document** (it was created by `pushState` or a fragment change), no page loads. The browser updates the URL bar and `location`, sets `history.state` to the entry's state, restores scroll if `scrollRestoration` is `'auto'`, and fires `popstate` (and `hashchange` if only the fragment differs). Your router must re-render; see [[b3-popstate-event]].
- If the target entry belongs to a **different document**, the browser navigates to it. If the old page is held in the back/forward cache ([[b3-bfcache]]), it is restored instantly with its JavaScript state intact and fires `pageshow` with `event.persisted === true`. Otherwise it is fetched or loaded from the HTTP cache and runs from scratch.

### Realistic uses

The common use is an in-app "Back" link that should behave like the browser button:

```js title="back-button.js"
// A back link that falls back to a safe page when there is nothing to go back to.
document.querySelector('#back').addEventListener('click', (event) => {
  event.preventDefault();
  if (history.length > 1) {
    history.back();
  } else {
    location.href = '/'; // opened in a new tab: no previous entry to return to
  }
});
```

The `history.length > 1` check is a heuristic, not a guarantee. A length of 2 might mean the previous entry is another site, and leaving your app with an in-app Back button may not be what the user expected. A more reliable approach used by many apps is to record, in `history.state` or app state, whether the current entry was reached by an in-app navigation and only call `back()` when it was.

Another use is unwinding multi-step flows. If a checkout wizard pushed three entries (shipping, payment, review) and the user cancels from the review step, `history.go(-3)` returns them to where they started in one traversal, instead of leaving three wizard steps on the Forward stack.

> [!WARNING] Do not chain traversals
> `history.back(); history.back();` does not reliably go back two entries. Each call queues a traversal relative to the current entry, and browsers may merge, ignore or reorder overlapping queued traversals. Use `history.go(-2)` for a multi-step jump.

## How it works internally

Inside the browser, session history is owned by the **browser process**, not by the renderer process that runs your page ([[b3-browser-processes]]). A tab's list may contain pages from several sites, and with site isolation those pages run in different renderer processes, so only the browser process can hold the whole list. When your script calls `history.back()`, the renderer sends a request to the browser process, which decides which entry is the target, then either tells the renderer to perform a same-document update or starts a cross-document navigation. That round trip is another reason the methods are asynchronous.

The HTML specification models this as a **traversable navigable** (the tab) owning a list of session history entries and a queue of traversal steps. Script requests and Back-button presses are added to that queue and processed in order, which is why overlapping requests can interact in surprising ways.

## In real systems

Client-side routers wrap this object. React Router's `BrowserRouter` ([[b4-browser-router]]) calls `pushState` on link clicks, listens to `popstate` for Back and Forward, and exposes `navigate(-1)`, which calls `history.go(-1)`. The hash router ([[b4-hash-router]]) uses fragment changes instead; the memory router ([[b4-memory-router]]) keeps its own in-memory list for tests and environments with no URL bar — essentially the simulation above.

Analytics libraries track "page views" in single-page apps by listening to `popstate` and patching `pushState`, because no page load happens. Modal dialogs that should close on the Back button (common on mobile) push an entry when they open and close themselves on `popstate`.

## Common mistakes

- **Reading the new URL straight after `history.back()`.** It is still the old URL. Wait for `popstate` (same document) or let the new page run its own code.
- **Treating `history.length` as a page-view count or as "can go back".** It counts entries for all sites in the tab, is capped, and does not tell you where the current entry sits. Being on the first entry with a length of 5 is possible after going Back four times.
- **Expecting Back to return to a page "under" a page you navigated away from.** After a new navigation, the old forward entries are gone. Use `replaceState` or `location.replace()` if a step should never be returned to, rather than trying to remove it afterwards — there is no API to delete entries.
- **Calling `history.go(0)` to "refresh data".** It reloads the whole page. Refetch data instead.
- **Forgetting iframes.** An embedded widget that navigates internally adds entries to your tab, making your Back button act on the widget.

## Interview perspective

**"What is the difference between `location` and `history`?"** `location` represents the current URL and can start a navigation to any URL. `history` represents the tab's list of visited entries; it moves between existing entries and, with `pushState`, can add same-document entries whose URLs must stay on the same origin.

**"Why can't JavaScript read the URLs in the history?"** Privacy. The list spans sites, so exposing it would leak browsing history to every page.

**"What happens to forward history when the user navigates?"** It is discarded. A strong answer draws the list and cursor and mentions that `replaceState`/`location.replace()` avoid creating an entry in the first place.

**"Is `history.back()` synchronous?"** No; it queues a traversal. Follow-ups usually ask how to know when it finished (`popstate` for same-document entries, or the Navigation API's promises where available).

```quiz
Q: A tab's history is `/a`, `/b`, `/c` and the user is on `/c`. They press Back twice, then click a link to `/d`. What does the list contain?
- [ ] `/a`, `/b`, `/c`, `/d` with `/d` current
- [x] `/a`, `/d` with `/d` current
- [ ] `/a`, `/d`, `/b`, `/c` with `/d` current
- [ ] `/d` only
> After two Backs the current entry is `/a`. A new navigation removes every entry after the current one (`/b` and `/c`) and appends `/d`. Entries are never inserted in the middle, and earlier entries are kept.
```

```quiz
Q: What does this log, if the previous entry is a different document?  `history.back(); console.log(location.pathname);`
- [x] The current page's path, because the traversal has only been queued
- [ ] The previous page's path
- [ ] `undefined`, because `back()` clears `location` while navigating
- [ ] Nothing; `back()` throws if called during script execution
> `back()` queues a traversal that runs after the current task. The next line still sees the old `location`. It is tempting to think the method works like an assignment, but it only requests a traversal.
```

```quiz
Q: What does `history.go(0)` do?
- [ ] Nothing, because the delta is zero
- [ ] Goes to the first entry in the list
- [x] Reloads the current page
- [ ] Throws a RangeError
> A delta of 0 (or no argument) is defined as a reload of the current page. It does not jump to index 0; deltas are always relative to the current entry.
```

## Practice

1. Extend the `SessionHistory` simulation with a `replace(url)` method that overwrites the current entry, then trace: start at `/login`, replace with `/dashboard`, navigate to `/settings`, go back. Which entries exist, and can the user return to `/login`?
2. On any site, open DevTools on the second page of a navigation and run `history.length`, then go Back and run it again. Explain why the number did not change.
3. Write an in-app "Back" button that calls `history.back()` only when the previous entry was reached by your own app. Store a flag in `history.state` via `replaceState` to decide.
4. Explain to a colleague why `history.back(); history.back();` is not a reliable way to go back two pages and what to use instead.

## Quick revision {#quick-revision}

- Session history = ordered list of entries per tab + current index. Owned by the browser process; shared by the tab and its iframes.
- New navigation (link, `location.href`, `pushState`): truncates forward entries, appends one. Replacement (`replace`, `replaceState`): overwrites current. Traversal: moves the index only.
- `history.length`: entries in the list, all origins, capped (Chromium 50). Not "can go back".
- `history.state`: structured-clone copy of the current entry's state, `null` for normal loads.
- `history.scrollRestoration`: `'auto'` (default) or `'manual'` for apps that restore scroll themselves.
- `back()` = `go(-1)`, `forward()` = `go(1)`, `go(0)`/`go()` reloads, out of range does nothing; all return `undefined`.
- Traversals are asynchronous. Same-document target fires `popstate` (and maybe `hashchange`); different-document target navigates or restores from bfcache.
- Other entries' URLs are never exposed. There is no API to delete entries.

## Key takeaways {#key-takeaways}

- Think of history as a list with a cursor: Back and Forward move the cursor; a new navigation cuts off everything ahead of it.
- `history` moves between entries; `location` describes and changes the current one.
- `back()`, `forward()` and `go()` only queue a traversal, so code after them still sees the old page.
- Same-document entries let single-page apps support the Back button without reloading, which is the basis of client-side routing.
- The API is deliberately narrow: a count, the current state, and movement — never the URLs of other entries.
