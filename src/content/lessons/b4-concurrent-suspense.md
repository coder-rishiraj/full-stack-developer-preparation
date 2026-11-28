---
summary: Suspense decides what to show while part of the tree is waiting; concurrent rendering decides whether waiting is allowed to replace what the user already sees. You will learn how transitions and deferred values stop Suspense from hiding revealed content, how React reveals nested boundaries, and how to design loading sequences that feel intentional.
difficulty: advanced
minutes: 40
objectives:
  - Predict whether a Suspense boundary shows its fallback or keeps old content for a given update
  - Use transitions and useDeferredValue to avoid unwanted fallbacks during navigation and search
  - Use keys to deliberately reset a boundary when the content is genuinely different
  - Explain how React reveals nested boundaries, including fallback throttling and React 19 sibling pre-warming
  - Design a loading sequence for a page with several independent data sources
---

## Introduction

[[b4-suspense]] lets a component say "I cannot render yet" and lets an ancestor `<Suspense fallback={...}>` show a placeholder until it can. On first load that is exactly right: there is nothing to show yet, so a skeleton is better than a blank screen.

After the first load the trade-off changes. Imagine a profile page showing Ada's profile. The user clicks "Next profile". The new profile's data is not cached, so the component suspends. If React shows the boundary's fallback, Ada's profile vanishes and a spinner takes its place, then Grace's profile appears. The page flashes empty for what may be a few hundred milliseconds, and the user loses their place. Most of the time it would be better to keep Ada's profile on screen, perhaps dimmed, until Grace's is ready.

Concurrent rendering makes that possible. Because a transition render happens in memory and is only committed when complete, React can simply *not commit* while something is suspended, leaving the current screen in place. This lesson covers the rules React follows when Suspense meets concurrent updates, and how to use them to design loading states on purpose.

## Before you start

- **Suspense basics** — boundaries, fallbacks, and what makes a component suspend (`lazy`, `use(promise)`, Suspense-enabled frameworks). See [[b4-suspense]], [[b4-suspense-boundaries]] and [[b4-suspense-data]].
- **Transitions** — `startTransition`, `useTransition` and `isPending`. See [[b4-transitions]].
- **`useDeferredValue`** — deferred copies of values. See [[b4-use-deferred-value]].
- **Keys and state identity** — a changed `key` makes React treat a subtree as new. See [[b4-keys-state-reset]].

## The intuition

Think of a television news programme switching to a live report. If the reporter's feed is not ready, a well-run studio keeps the presenter on screen until the feed is live, rather than cutting to a "please stand by" card. "Please stand by" is right only when the channel has just come on air and there is nothing else to show.

A Suspense fallback is the "please stand by" card. React's rule is close to the studio's: **do not replace content the user is already watching with a placeholder, unless the update was urgent or the content is genuinely new.**

## The central rule: already-revealed content stays during a transition

Whether a fallback appears depends on two things: whether the boundary has already shown its content, and what kind of update caused the suspension.

| Situation | What React shows |
|---|---|
| Boundary mounting for the first time (any update) | The fallback, until the content is ready |
| Already-revealed boundary, **urgent** update suspends | The fallback replaces the content; the old content is hidden, not unmounted |
| Already-revealed boundary, **transition** or deferred render suspends | The old content stays; the update commits when the data arrives |
| New boundary nested inside a transition render | That inner boundary shows its own fallback; outer content is kept |

Running the profile example under React 19.2 in Node with jsdom confirmed each row that matters. After mounting and loading profile 1, `startTransition(() => setId(2))` left "Profile 1" on screen until the data for 2 resolved, and then showed "Profile 2". An urgent `setId(3)` instead showed "Loading..." immediately and "Profile 3" when its data arrived. In the urgent case React keeps the old DOM in the document but hides it with `display: none` (so its state is preserved), which is worth knowing when inspecting the DOM.

Why does an urgent update show the fallback? Urgent updates must commit promptly, and React cannot commit a tree with a missing piece, so the only consistent screen it can show right away is the fallback. A transition is allowed to wait, so React waits.

```jsx title="ProfilePager.jsx"
const cache = new Map();
function fetchProfile(id) {
  // Cache the promise so every render for the same id gets the same one.
  if (!cache.has(id)) {
    cache.set(id, new Promise((resolve) => {
      setTimeout(() => resolve({ id, name: ["Ada", "Grace", "Linus", "Barbara"][id % 4] }), 800);
    }));
  }
  return cache.get(id);
}

function Profile({ id }) {
  const profile = use(fetchProfile(id)); // suspends until the promise resolves
  return <h2>#{profile.id}: {profile.name}</h2>;
}

function App() {
  const [id, setId] = useState(1);
  const [isPending, startTransition] = useTransition();

  return (
    <>
      <button onClick={() => startTransition(() => setId(id + 1))}>Next (transition)</button>
      <button onClick={() => setId(id + 1)}>Next (urgent)</button>
      <div style={{ opacity: isPending ? 0.5 : 1 }}>
        <Suspense fallback={<p>Loading profile...</p>}>
          <Profile id={id} />
        </Suspense>
      </div>
    </>
  );
}
```

Click **Next (transition)**: the current profile dims for 800 milliseconds and is replaced by the next one, with no spinner. Click **Next (urgent)**: the profile disappears behind "Loading profile..." for 800 milliseconds. The first load shows the fallback in both cases because the boundary has not yet revealed anything.

The promise cache is not optional. `use` needs the same promise across renders; creating a new promise in the component body would make every retry start a new request and never resolve. In production, a framework or data library owns this cache. See [[b4-use-hook]].

## Getting the transition behaviour without changing the update

You will not always be the one calling `setState`. Three common routes give an update transition semantics:

1. **`startTransition` / `useTransition`** around the update, as above.
2. **`useDeferredValue`** on the value the suspending component reads. The deferred background render suspends instead of the urgent one, so the old results stay visible. Compare `value !== deferredValue` to dim stale content.
3. **Framework navigation.** React Router's data routers and the Next.js App Router run navigations as transitions, so a route that suspends keeps the previous page on screen.

```jsx title="SearchResults.jsx"
const cache = new Map();

function search(q) {
  const key = "search:" + q;
  if (!cache.has(key)) {
    cache.set(key, new Promise((resolve) => {
      setTimeout(() => resolve(["alpha", "beta", "gamma"].filter((w) => w.includes(q))), 500);
    }));
  }
  return cache.get(key);
}

function Results({ query }) {
  const words = use(search(query));
  return <ul>{words.map((w) => <li key={w}>{w}</li>)}</ul>;
}

function App() {
  const [query, setQuery] = useState("");
  const deferredQuery = useDeferredValue(query);

  return (
    <>
      <input value={query} onChange={(e) => setQuery(e.target.value)} />
      <Suspense fallback={<p>Searching...</p>}>
        <div style={{ opacity: query !== deferredQuery ? 0.5 : 1 }}>
          <Results query={deferredQuery} />
        </div>
      </Suspense>
    </>
  );
}
```

"Searching..." appears once, on first load. After that, typing dims the previous results until the new ones are ready instead of flashing the fallback on every keystroke.

## Deliberately resetting a boundary with a key

Sometimes keeping old content is wrong. If the user navigates from one person's profile to another's, showing the previous person's details — even dimmed — could mislead, and any local state inside (an open tab, a half-typed comment) belongs to the old person. Give the subtree a `key` tied to the identity:

```jsx
<Suspense fallback={<ProfileSkeleton />}>
  <Profile key={userId} id={userId} />
</Suspense>
```

A different key makes React treat the content as a new subtree. Where the `key` sits matters: a key on the `<Suspense>` element itself makes the boundary new, so it shows its fallback even inside a transition, and resets all state below it. A key on the child only resets the child's state; the boundary is still the old, revealed one, so a transition keeps the old content. Choose the key's position by deciding which you want: "this is a different page" (key the boundary) or "same page, fresh state" (key the child).

## How React reveals nested boundaries

Real pages have several boundaries: a shell, a sidebar, a feed, comments. Concurrent rendering adds rules about how they appear.

**Outer content first, inner fallbacks next.** When a transition suspends inside a *new* nested boundary, React commits everything outside it and shows the inner boundary's fallback. The user sees the page frame with a skeleton where the slow part goes. Only suspensions in already-revealed boundaries hold the whole transition back. This means boundary placement *is* your loading design; see [[b4-nested-suspense]].

**Throttled reveals.** If several nested boundaries resolve at slightly different times, revealing each the moment it is ready would make the layout jump repeatedly. React throttles the reveal of content that replaces fallbacks so that boundaries resolving close together appear together; the window is about 300 milliseconds in current versions. Do not build logic that depends on the exact figure.

**Sibling pre-warming in React 19.** In React 18, when a component suspended, React continued rendering its siblings inside the same boundary before committing the fallback, which delayed the fallback. React 19 commits the fallback as soon as a component suspends and then renders the suspended siblings in the background ("pre-warming") so their own lazy code and data requests start early. The visible result is a faster fallback; the cost to watch for is that data fetches started inside sibling components no longer begin before the fallback commits, which can expose request waterfalls. Start fetches higher up (in a route loader or parent) to avoid them. See [[b4-network-waterfalls]].

**Retries are low priority.** When the awaited promise resolves, React re-renders the boundary at retry priority, which is interruptible like a transition.

```mermaid title="Does a suspending update show the fallback?"
flowchart TD
    A["Component suspends"] --> B{"Has this boundary revealed content before?"}
    B -- No --> F["Show fallback"]
    B -- Yes --> C{"Urgent update?"}
    C -- Yes --> G["Hide content, show fallback"]
    C -- "No (transition or deferred)" --> H["Keep old content, wait, commit when ready"]
```

## Suspense, streaming and hydration

The same priorities apply on the server-rendered path. With streaming Server-Side Rendering (SSR), the server sends the shell with fallbacks, then streams each boundary's HTML as it resolves. During hydration, React hydrates boundaries independently (**selective hydration**, React 18+); if the user clicks inside a boundary that has not hydrated yet, React raises that boundary's priority and hydrates it first, then replays the event. Hydration of other boundaries continues in the background at low priority. See [[b4-streaming-ssr]] and [[b4-rsc-suspense-streaming]].

## In real systems

- **Route transitions** in Next.js App Router and React Router keep the previous page visible while the next route's data and code load, with a progress indicator driven by navigation state.
- **Search and filtering** combine `useDeferredValue` with a Suspense-enabled data source so results never blank out while typing.
- **Dashboards** use one boundary per widget so a slow widget shows its own skeleton without delaying the others.
- **Detail pages** key the boundary by entity id so switching entities shows a clean skeleton instead of stale data from the previous one.

## Trade-offs and alternatives

Keeping old content during a transition avoids flashes but can make the interface feel unresponsive if there is no pending feedback, and it can mislead if the old content looks current. Always pair it with `isPending` or a stale check, and key boundaries where stale content would be wrong.

Showing fallbacks is honest and simple but jarring when frequent. A sensible default: fallbacks for first load and for genuinely new content, transitions for everything that replaces existing content.

Without Suspense, the alternative is manual loading flags (`isLoading`, `data`) per component, as described in [[b4-loading-states]]. They work, but each component must handle its own states, and coordinating several of them, including keeping old data while refetching, becomes hand-written logic. Server-state libraries such as TanStack Query offer "keep previous data" options that achieve a similar effect without Suspense.

## Common mistakes

**Creating the promise during render.** `use(fetch(url))` in the body creates a new promise every render, so the component suspends forever or refetches on every retry. Cache promises outside rendering, or use a framework or library that does.

**Expecting a transition to hide a first-load fallback.** A boundary that has never shown content has nothing to keep; it shows the fallback regardless.

**Urgent updates that suspend.** A plain `setId` in a click handler will flash the fallback. Wrap it in a transition if the old content should stay.

**One boundary around the whole page.** Any suspension then blanks everything (urgent case) or holds everything back (transition case). Place boundaries around independently loading regions.

**Keying the wrong element.** A key on the child does not reset the boundary; a key on the boundary always shows the fallback. Decide which behaviour you want.

**Relying on siblings to start fetches early.** Since React 19 commits the fallback before rendering suspended siblings, fetches started in siblings can become a waterfall. Start them earlier.

## Interview perspective

**"When does Suspense show a fallback?"** When a boundary has not revealed content yet, or when an urgent update suspends inside one. A transition or deferred render that suspends in an already-revealed boundary keeps the old content instead.

**"How would you stop a spinner flashing on every navigation?"** Make navigations transitions (frameworks do this), show subtle pending feedback, and key boundaries only where the content is genuinely different.

**"What changed about Suspense in React 19?"** Fallbacks commit immediately when a component suspends, and suspended siblings are pre-warmed afterwards; also `use(promise)` became the standard way for client components to read a cached promise.

**Follow-up: "What is selective hydration?"** Boundaries hydrate independently, and user interaction raises the priority of the boundary being interacted with.

## Practice

1. In `ProfilePager`, add a sidebar inside its own new `<Suspense>` that loads after 1.5 seconds. Predict and then observe what each button shows.
2. Move `key={id}` first onto `Profile`, then onto the `<Suspense>`. Describe what the transition button shows in each case and why.
3. Design boundaries for a product page with: header (static), product details (fast), reviews (slow), recommendations (slowest). Say which updates should be transitions when the user picks a different product.
4. Explain to a teammate why `use(fetch("/api/user").then((r) => r.json()))` written directly in a component never settles.

```quiz
Q: A boundary is showing a user's profile. A `startTransition(() => setUserId(7))` call makes the profile component suspend. What does the user see?
- [ ] The fallback, until user 7 loads
- [x] The current profile, until user 7 loads, then user 7
- [ ] A blank area
- [ ] An error, because transitions cannot suspend
> The boundary has already revealed content and the update is a transition, so React does not commit
> until the data is ready and the old profile stays on screen. An urgent update would have shown the
> fallback, because urgent updates must commit promptly.
```

```quiz
Q: Which change makes a transition show a Suspense fallback on purpose when switching to a different entity?
- [ ] Remove `startTransition`
- [x] Put `key={entityId}` on the `<Suspense>` element
- [ ] Put `key={entityId}` on the child inside the boundary
- [ ] Increase the fallback throttle
> A new key on the boundary makes it a new boundary that has never revealed content, so it shows its
> fallback even in a transition. A key on the child resets the child's state but leaves the revealed
> boundary in place, so the old content is still kept.
```

```quiz
Q: In React 19, what happens when a component inside a boundary suspends while its siblings have not rendered yet?
- [ ] React renders all siblings first, then shows the fallback
- [x] React commits the fallback immediately, then renders the suspended siblings in the background
- [ ] React throws an error
- [ ] React waits for all siblings' data before showing anything
> React 19 changed the order to show the fallback sooner, then "pre-warm" siblings so their code and data
> requests start. React 18 rendered siblings first, which delayed the fallback. The change can expose
> waterfalls when siblings start their own fetches.
```

## Quick revision {#quick-revision}

- First reveal of a boundary: always shows fallback.
- Revealed boundary + urgent suspend: content hidden (`display: none`, state kept), fallback shown.
- Revealed boundary + transition/deferred suspend: old content stays; commit waits for data.
- New nested boundary in a transition: outer content commits, inner fallback shows.
- Get transition semantics via `startTransition`/`useTransition`, `useDeferredValue`, or framework navigation.
- Pair kept content with feedback: `isPending` or `value !== deferredValue`.
- `key` on `<Suspense>` = new boundary, shows fallback; `key` on child = state reset only.
- Reveals are throttled (~300 ms) so close-together boundaries appear together.
- React 19: fallback commits immediately, suspended siblings pre-warmed afterwards; start fetches early to avoid waterfalls.
- `use(promise)` requires a cached promise.
- Selective hydration: boundaries hydrate independently; interaction raises priority.

## Key takeaways {#key-takeaways}

- Suspense chooses what to show while waiting; the update's priority decides whether waiting may replace visible content.
- Transitions and deferred values keep already-revealed content on screen instead of flashing fallbacks.
- Fallbacks remain the right answer for first loads and for content that is genuinely new, which keys let you signal.
- Boundary placement, nesting and keys are the design tools for a deliberate loading sequence.
- React 19 shows fallbacks sooner and pre-warms siblings, so data should be requested before rendering reaches the component.
