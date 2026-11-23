---
summary: Some DOM methods return live collections that change as the page changes, while others return static snapshots frozen at the moment of the call. You will learn which APIs return which, why a loop over a live collection skips items, and how to choose the right kind for reading, iterating and modifying.
difficulty: intermediate
minutes: 35
objectives:
  - Classify common DOM APIs as returning live or static collections
  - Explain, with a dry run, why modifying elements while looping over a live collection skips items
  - Fix live-collection loops by snapshotting, iterating backwards or using a while loop
  - Compare HTMLCollection and NodeList in methods, contents and liveness
  - Explain the performance trade-off between live and static collections
---

## Introduction

Ask the DOM for "all elements with class `todo`" and you get back a list. The question this lesson answers is: **if the page changes afterwards, does that list change too?**

For some APIs the answer is yes. `getElementsByClassName`, `getElementsByTagName`, `element.children` and `element.childNodes` return **live collections**: objects that do not store a fixed set of elements but answer "what currently matches?" each time you read them. For other APIs the answer is no. `querySelectorAll` returns a **static collection**: a snapshot of the matches at the moment of the call, which never changes afterwards.

Both designs are reasonable, and both are part of the web platform for historical reasons. The trouble is that they look the same — both have `length`, both are indexed with `[i]`, both work with `for...of` — so code written assuming one behaviour silently misbehaves with the other. The classic symptom is a loop that is meant to process every item and processes only half of them. Knowing which APIs are live is a frequent interview question for exactly that reason.

## Before you start

- [[b3-dom-traversal]] — `children` and `childNodes`, two live collections you have already met.
- [[b3-dom-selecting]] — `getElementsByClassName` and `querySelectorAll`.
- [[b3-classlist]] — `classList.add`, `remove` and `replace`, used in the examples.
- Arrays and `Array.from` in JavaScript — see [[b1-array-from-isarray]].

## The intuition

A static collection is a **photograph** of a crowd: you can count the people in it later and the count never changes, even if people leave the room. A live collection is a **security camera**: every time you look, it shows who is in the room right now.

If you are told "walk through the room and send everyone wearing a red badge outside" and you keep checking the camera to find "the third person with a red badge", you will get it wrong, because sending person one outside makes the old person two become person one. That is exactly the bug live collections cause.

## Which APIs are live and which are static

| API | Returns | Live? | Contains |
|---|---|---|---|
| `getElementsByClassName(name)` | `HTMLCollection` | Live | Elements |
| `getElementsByTagName(name)` | `HTMLCollection` | Live | Elements |
| `element.children` | `HTMLCollection` | Live | Child elements |
| `document.forms`, `form.elements`, `document.images`, `document.links` | `HTMLCollection` (or a subclass) | Live | Elements |
| `element.childNodes` | `NodeList` | Live | All child nodes |
| `document.getElementsByName(name)` | `NodeList` | Live | Elements |
| `querySelectorAll(selector)` | `NodeList` | **Static** | Elements |

Two patterns help you remember. Every **`HTMLCollection` is live**. A **`NodeList` can be either** — `childNodes` and `getElementsByName` are live, `querySelectorAll` is static. So you cannot tell liveness from the type name alone for `NodeList`; you need to know where it came from.

Remember also that liveness concerns the *membership* of the list. Every collection, live or static, holds references to real elements. Changing `fixed[0].textContent` through a static list changes the actual page, because `fixed[0]` *is* that element.

## Seeing live and static side by side

```js title="live-vs-static.js"
document.body.innerHTML = `<ul id="list"><li>One</li><li>Two</li></ul>`;
const list = document.getElementById('list');

const live = list.getElementsByTagName('li');
const kids = list.childNodes;
const fixed = list.querySelectorAll('li');

const li = document.createElement('li');
li.textContent = 'Three';
list.append(li);

console.log(live.length, kids.length, fixed.length);
console.log(Object.prototype.toString.call(live), Object.prototype.toString.call(fixed));
console.log(typeof fixed.forEach, typeof live.forEach, typeof live.map);

fixed[0].textContent = 'Uno';
console.log(list.firstElementChild.textContent);
```

```output
3 3 2
[object HTMLCollection] [object NodeList]
function undefined undefined
Uno
```

All three collections were created when the list had two items. After `append`, the two live collections report three; the `querySelectorAll` result still reports two, because it was a snapshot. The third line shows the method difference: `NodeList` has `forEach`, `HTMLCollection` does not, and neither has `map`. The last line shows that a static list still refers to live elements: editing `fixed[0]` edited the page.

## The skipping-loop bug

This is the bug you are most likely to meet. The code is meant to mark every to-do item as done:

```js title="skipping-loop.js"
document.body.innerHTML = `<ul>
  <li class="todo">Write tests</li>
  <li class="todo">Fix bug</li>
  <li class="todo">Deploy</li>
  <li class="todo">Celebrate</li>
</ul>`;
const todos = document.getElementsByClassName('todo');
for (let i = 0; i < todos.length; i++) {
  todos[i].classList.replace('todo', 'done');
}
console.log('still todo:', [...document.querySelectorAll('.todo')].map(li => li.textContent));
console.log('collection length now:', todos.length);
```

```output
still todo: [ 'Fix bug', 'Celebrate' ]
collection length now: 2
```

Half the items were missed. Dry-run the loop to see why. The collection means "elements that currently have class `todo`", so removing that class removes the element from the collection, and everything after it shifts down one index:

| Step | `i` | Collection before the change | `todos[i]` | `length` after |
|---|---|---|---|---|
| 1 | 0 | Write tests, Fix bug, Deploy, Celebrate | Write tests | 3 |
| 2 | 1 | Fix bug, Deploy, Celebrate | Deploy | 2 |
| 3 | 2 | Fix bug, Celebrate | — loop ends, `2 < 2` is false | 2 |

At step 2 "Fix bug" had moved to index 0, but `i` had moved on to 1. Every second item is skipped. The same happens with `for...of` over the live collection, because the iterator also walks by index.

### Three correct fixes

```js title="fixes.js"
// Fix 1: take a static snapshot first.
document.body.innerHTML = `<p class="x">1</p><p class="x">2</p>`;
for (const p of Array.from(document.getElementsByClassName('x'))) p.classList.remove('x');
console.log(document.getElementsByClassName('x').length);

// Fix 2: let the shrinking collection drive the loop.
document.body.innerHTML = `<p class="x">1</p><p class="x">2</p><p class="x">3</p>`;
const xs = document.getElementsByClassName('x');
while (xs.length > 0) xs[0].classList.remove('x');
console.log(xs.length, document.querySelectorAll('p').length);

// Fix 3: iterate backwards, so removals only shift items already visited.
document.body.innerHTML = `<form><input><input><input></form>`;
const inputs = document.getElementsByTagName('input');
for (let i = inputs.length - 1; i >= 0; i--) inputs[i].remove();
console.log(inputs.length);
```

```output
0
0 3
0
```

The first fix is the clearest and the one to default to: `Array.from` (or `[...collection]`) copies the current members into an ordinary array, which never changes. Using `querySelectorAll('.x')` in the first place gives the same effect. The second fix relies on liveness on purpose — while anything still matches, process the first one — but it loops forever if the body of the loop fails to remove the element from the collection, so use it only when removal is guaranteed. The third fix works because removing index `i` only shifts elements with higher indices, which the loop has already handled.

> [!MISTAKE] The opposite bug: expecting a snapshot to update
> Code that calls `const rows = table.querySelectorAll('tr')` once at startup and later reads `rows.length` after adding rows will report the old count. A static list must be queried again after the page changes, or the code should hold a live collection such as `table.rows` (a live `HTMLCollection`) on purpose.

## Using liveness deliberately

Liveness is a feature when you want a list that is always current without re-querying. A component can keep `const items = listEl.children` once and read `items.length` whenever it needs the count, even as items are added and removed. Forms use it heavily: `form.elements` is live and also lets you look up controls by name.

```js title="form-elements.js"
document.body.innerHTML = `<form id="f"><input name="email"><input name="age"></form>`;
const f = document.getElementById('f');
console.log(f.elements.email.name, f.elements.length);
console.log(document.forms.f === f);
```

```output
email 2
true
```

`HTMLCollection` supports access by `id` or `name` (`namedItem`, or the property shorthand shown), which `NodeList` does not.

## How it works internally

A live collection is not a list of elements stored at creation time. It stores a **root** and a **matching rule** ("descendants of the document with class `todo`"). When you read `length` or `[i]`, the engine walks the subtree in document order to find matches. To make that cheap, engines cache the results and the last index accessed, and invalidate the cache when the relevant part of the tree changes — for example, a class attribute changing under the root. A forward index loop with no modification is therefore linear overall, but a loop that changes the tree on every step can force repeated re-walks.

Browsers may also hand back the same live collection object for repeated identical calls, such as two calls to `getElementsByClassName('todo')` on the same root; the specification permits this but does not require it, so do not rely on identity.

A static collection from `querySelectorAll` runs the selector engine once, stores the matching elements in an array-like list, and does nothing more. Creating it costs a full match up front; afterwards it is a plain list with no bookkeeping.

The outputs in this lesson were produced with jsdom, a Node implementation of the DOM Standard; the behaviour shown is the specified behaviour that current browsers implement, but it was not run in a browser here.

## In real systems

- **Bulk updates** (select all, clear completed, remove highlights) are the main place the skipping bug appears. Teams standardise on `querySelectorAll` or `Array.from` to avoid it.
- **Counting** with live collections is convenient in small widgets — a tab bar reading `tabs.children.length` stays correct after tabs are added.
- **Watching for changes** is not what live collections are for. They update when *read*; they do not notify you. To react to elements being added, use a [[b3-mutation-observer]].
- **Frameworks** rarely expose either kind; they track their own lists and touch the DOM directly. You meet these collections when writing plain DOM code, tests, browser extensions or integration glue.

## Trade-offs and alternatives

| | Live (`HTMLCollection`, `childNodes`) | Static (`querySelectorAll`) |
|---|---|---|
| Reflects later changes | Yes | No |
| Safe to modify members while looping | No (index shifts) | Yes |
| Creation cost | Very low (matching is lazy) | Full selector match up front |
| Matching power | Class, tag, name only | Any CSS selector |
| `forEach` | No (`HTMLCollection`), yes (`childNodes`) | Yes |

Default to `querySelectorAll` for most work: it handles any selector, never shifts under you, and has `forEach`. Use a live collection when you specifically want an always-current view, and convert it with `Array.from` before modifying the elements in it.

## Common mistakes

- Looping forwards over a live collection while removing, re-classing or moving its members.
- Assuming every `NodeList` is static (`childNodes` is live) or every `NodeList` is live (`querySelectorAll` is not).
- Calling `forEach`, `map` or `filter` on an `HTMLCollection`.
- Keeping a `querySelectorAll` result for a long time and expecting it to include new elements.
- Using a `while (live.length)` loop whose body does not remove the item from the collection, which never ends.

## Interview perspective

**"What is the difference between `getElementsByClassName` and `querySelectorAll`?"** Strong answers mention: live `HTMLCollection` versus static `NodeList`; class-only matching versus any CSS selector; `forEach` availability; and the consequence for loops that modify elements.

**"Why does this loop only process half the items?"** Walk through the index shift with a small table like the one above, then offer the three fixes and say which you would choose and why.

**Follow-up: "Is a live collection slower?"** Creating one is cheap because matching is lazy; reading it is usually fast thanks to caching; it gets expensive when the tree changes between reads, forcing re-matches. `querySelectorAll` pays its cost once.

```quiz
Q: Which call returns a static collection?
- [ ] `element.childNodes`
- [ ] `document.getElementsByTagName('li')`
- [x] `document.querySelectorAll('li')`
- [ ] `element.children`
> `querySelectorAll` returns a snapshot `NodeList` that never changes. `childNodes` is also a `NodeList` but is live, which is the tempting wrong answer; the other two are `HTMLCollection`s, which are always live.
```

```quiz
Q: A live collection holds 6 matching items. A forward `for` loop removes the class that makes each visited item match. How many items are processed?
- [ ] 6
- [x] 3
- [ ] 1
- [ ] 0
> Each removal shrinks the collection and shifts the next item into the current index, while `i` advances past it. Items at original positions 0, 2 and 4 are processed; after three iterations `i` is 3 and `length` is 3, so the loop stops.
```

## Practice

1. Rewrite the skipping loop three ways (snapshot, `while`, backwards) and explain in one sentence why each is correct.
2. Given `table.rows` (live) and `table.querySelectorAll('tr')` (static), add a row and print both lengths. Predict the output first.
3. Write `removeAll(selector)` that removes every matching element. Which collection should it use, and why?
4. Explain why `while (live.length) live[0].style.color = 'red'` never terminates.

## Quick revision {#quick-revision}

- Live: `getElementsByClassName`, `getElementsByTagName`, `getElementsByName`, `children`, `childNodes`, `form.elements`, `document.forms`.
- Static: `querySelectorAll`.
- Every `HTMLCollection` is live; a `NodeList` may be live (`childNodes`) or static (`querySelectorAll`).
- Liveness is about membership; members are always real elements.
- Forward loop + modifying membership on a live collection skips every second item.
- Fixes: `Array.from` snapshot (default), `while (c.length)` processing `c[0]`, or iterate backwards.
- `NodeList` has `forEach`; `HTMLCollection` does not; neither has `map`.
- Live collections update when read; they do not notify. Use `MutationObserver` to react to changes.

## Key takeaways {#key-takeaways}

- A live collection is a query re-evaluated on read; a static collection is a snapshot.
- The two look identical in use, so you must know which API produced a list.
- Modifying members of a live collection while iterating it forwards skips items; snapshot first.
- Prefer `querySelectorAll` by default, and use live collections only when you want an always-current view.
