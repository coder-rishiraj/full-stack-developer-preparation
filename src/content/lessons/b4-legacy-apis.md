---
summary: Old React codebases use APIs that have since been deprecated or removed — legacy context, componentWillMount and friends, string refs, ReactDOM.render. You will learn to recognise each one, understand why React moved away from it, know its status in React 19, and replace it safely during maintenance or an upgrade.
difficulty: intermediate
minutes: 40
objectives:
  - Recognise legacy context, the deprecated lifecycle methods and other removed APIs in old code
  - Explain why the `componentWill…` methods are unsafe under concurrent rendering
  - State which legacy APIs still run in React 19 and which were removed
  - Migrate legacy context to `createContext` and each deprecated lifecycle to its modern replacement
  - Plan an incremental upgrade of a legacy codebase using StrictMode warnings and codemods
---

## Introduction

React has kept a strong commitment to backwards compatibility, but some APIs turned out to be designed around assumptions that later stopped holding. The biggest such assumption was that rendering is **synchronous**: once React starts rendering a tree, it finishes in one go, and everything it computes is committed. React 18's concurrent rendering broke that assumption on purpose — React can now start a render, pause it, throw it away and start again ([[b4-concurrent-rendering]]). APIs that relied on "render runs exactly once and always commits" became sources of subtle bugs.

React's approach to such APIs follows a pattern. First the API gets a warning in `<StrictMode>`, then a prefix such as `UNSAFE_` or a deprecation warning everywhere, and finally, in a major version, removal. React 19 (December 2024) completed several of those removals.

You need this lesson when you open a codebase written between roughly 2015 and 2019, or when you are asked to upgrade one to React 18 or 19. You will find code that looks like React but uses names you have never written — `getChildContext`, `componentWillReceiveProps`, `ref="input"` — and you need to know three things about each: what it did, whether it still works, and what replaces it. This lesson covers the two most common families in depth, **legacy context** and the **deprecated lifecycle methods**, and summarises the other removed APIs at the end.

## Before you start

- **Class components and their lifecycle** — `this.props`, `setState`, and the mount/update/unmount methods. See [[b4-legacy-classes]] and [[b4-class-lifecycle]].
- **The modern Context API** — `createContext`, providers and `useContext`. See [[b4-context-api]] and [[b4-create-context]].
- **Render versus commit** — why render-phase code must be pure. See [[b4-render-phase]] and [[b4-strict-mode]].

## The intuition

Think of the render phase as React drafting a document and the commit phase as printing it. Old React always printed every draft, so it was harmless to do real-world things — send a request, start a timer — while drafting. Concurrent React may draft a page several times, discard a draft halfway because something more urgent arrived, and only print the final version. Any real-world action taken while drafting now happens for drafts that are never printed, or happens twice.

Nearly every API in this lesson was removed or renamed for one of two reasons: it **invited side effects in the render phase** (the `componentWill…` methods), or it **worked by bypassing React's data flow** in a way React could not track or optimise (legacy context, string refs, `findDOMNode`).

## Legacy Context — Awareness {#b4-legacy-context}

**Legacy context** is the original, experimental way React passed data deep into a tree without threading props through every level. A provider class declared `childContextTypes` and a `getChildContext()` method; any descendant class that declared matching `contextTypes` could then read the values from `this.context`. It existed from React's early days until React 16.3 (March 2018) introduced the modern `createContext` API, and it was **removed in React 19**.

You will recognise it by these names:

```jsx title="LegacyContext.jsx"
// Pre-16.3 style. In React 19 this no longer passes any data.
class ThemeProvider extends React.Component {
  static childContextTypes = { color: () => null }; // usually PropTypes.string
  getChildContext() {
    return { color: this.props.color };
  }
  render() {
    return this.props.children;
  }
}

class ThemedText extends React.Component {
  static contextTypes = { color: () => null };
  render() {
    console.log('color:', JSON.stringify(this.context));
    return <p style={{ color: this.context.color }}>Hello</p>;
  }
}

function App() {
  return (
    <ThemeProvider color="red">
      <ThemedText />
    </ThemeProvider>
  );
}
```

Under React 19, verified with `react` 19.2, the child receives an empty context and React logs development errors saying that the `childContextTypes` and `contextTypes` APIs "were removed in React 19":

```output
color: {}
```

The code does not crash; it silently renders with missing data. Older apps usually used `PropTypes` validators in these fields (the `prop-types` package); the identity function here stands in for that. You may also see the older function-component form, `MyFunction.contextTypes = {…}` with context as a second argument, which is removed as well.

### Why it was replaced

Legacy context had a fundamental flaw: **updates could be blocked**. If a component between the provider and the consumer returned `false` from `shouldComponentUpdate` (or was a `PureComponent` with unchanged props), React stopped re-rendering at that point, and consumers below it never saw the new context value. A theme toggle would update half the page. The official advice at the time was to avoid updating context at all, which defeated much of its purpose.

It also relied on runtime type declarations to link provider and consumer by key name, so any component could accidentally read or shadow a key, and React had to compute merged context objects on every render, which made it slow. The modern API fixes all of this: a context object created with `createContext` is a unique identity rather than a string key, and React propagates changes to every consumer **regardless of** `shouldComponentUpdate` or memoisation in between ([[b4-context-provider]]).

### Migrating

The modern equivalent of the example:

```jsx title="ModernContext.jsx"
const ThemeContext = React.createContext('light');

class ThemedText extends React.Component {
  static contextType = ThemeContext; // singular: the modern class API
  render() {
    console.log('theme:', this.context);
    return <p className={this.context}>Hello</p>;
  }
}

function App() {
  return (
    <ThemeContext value="dark">
      <ThemedText />
    </ThemeContext>
  );
}
```

```output
theme: dark
```

Note the near-identical names. **`static contextType`** (singular, assigned a context object) is the modern API and fully supported; **`static contextTypes`** (plural, assigned an object of validators) is legacy. A class can read only one context with `contextType`; for several, use function components with `useContext` ([[b4-usecontext]]) or wrap with `<ThemeContext.Consumer>`. Rendering the context object itself as the provider (`<ThemeContext value=…>`) is React 19 syntax; in React 18 and earlier write `<ThemeContext.Provider value=…>`.

The migration steps are mechanical: create one context per key the old provider supplied, render its provider where `getChildContext` was, and replace each consumer's `contextTypes` with `contextType` or `useContext`. Also check libraries: very old versions of `react-redux` (before 6) and `react-router` (before 4.4) used legacy context internally, so upgrading React 19 usually means upgrading them too.

> [!WARNING] Silent failure
> Because removed legacy context renders without throwing, an upgrade to React 19 can pass a smoke test while a deep component quietly falls back to `undefined`. Search the codebase for `childContextTypes`, `getChildContext` and `contextTypes` before upgrading, and run in `<StrictMode>` on React 18 first, where these produce warnings.

## Deprecated Lifecycle Methods {#b4-deprecated-lifecycles}

The **deprecated lifecycle methods** are three class methods that ran during the render phase, before React committed an update: `componentWillMount`, `componentWillReceiveProps` and `componentWillUpdate`. React 16.3 marked them as unsafe for asynchronous rendering, React 16.9 started warning about the original names, and React 17 left only the **`UNSAFE_`-prefixed** names warning-free outside strict mode. In React 19 both forms still run — the unprefixed names with a "has been renamed" warning — but they should be treated as code to remove.

Verified on React 19.2:

```jsx title="StillRuns.jsx"
class Legacy extends React.Component {
  UNSAFE_componentWillMount() {
    console.log('UNSAFE_componentWillMount ran');
  }
  render() {
    return null;
  }
}

function App() {
  return <Legacy />;
}
```

```output
UNSAFE_componentWillMount ran
```

Wrapped in `<StrictMode>`, the same component logs the line twice in development (strict mode double-invokes render-phase work) and React adds the warning "Using UNSAFE_componentWillMount in strict mode is not recommended and may indicate bugs in your code".

### Why they are unsafe

All three run *before* commit, so under concurrent rendering React may call them for a render that is later interrupted and thrown away, then call them again on the retry. Code written in them was almost always a side effect or derived state, which then runs too often or for renders that never appear. `UNSAFE_` does not mean they contain a security problem; it means code in them is likely to have bugs in concurrent React. A second reason: **server-side rendering** calls `componentWillMount` on the server, where `componentDidMount` never runs, so subscriptions started there leak on the server.

### componentWillMount

Ran once before the first render. Legacy code used it for two things: initialising state, and starting fetches or subscriptions "as early as possible".

| Old use | Replacement | Why |
|---|---|---|
| Set initial state | Constructor or a `state = …` class field | Same timing, no extra method |
| Start a fetch or subscription | `componentDidMount` | Runs once per committed mount, and on the client only |

The belief that fetching in `componentWillMount` was faster was a myth: the first render happens immediately after either way, so the data never arrived before it.

### componentWillReceiveProps

`componentWillReceiveProps(nextProps)` ran before each re-render caused by the parent, and was used to update state when props changed. It was the most misused of the three. It ran whenever the parent re-rendered, *even if the props were identical*, so code that unconditionally copied a prop into state wiped out the user's edits on unrelated parent renders.

Legacy code:

```jsx title="WillReceiveProps.jsx"
class EmailInput extends React.Component {
  state = { email: this.props.defaultEmail };

  UNSAFE_componentWillReceiveProps(nextProps) {
    if (nextProps.userId !== this.props.userId) {
      this.setState({ email: nextProps.defaultEmail });
    }
  }

  render() {
    return (
      <input value={this.state.email} onChange={e => this.setState({ email: e.target.value })} />
    );
  }
}
```

The replacement depends on what the method was doing:

- **Side effect when a prop changes** (fetching, logging): move it to `componentDidUpdate` and compare `prevProps` ([[b4-component-did-update]]).
- **Reset internal state when an identity prop changes:** the cleanest fix is to give the component a `key` from that prop — `<EmailInput key={userId} … />` — so React mounts a fresh instance ([[b4-keys-state-reset]]).
- **State that must be derived from props:** `static getDerivedStateFromProps`, storing the previous prop in state to compare against.

The `getDerivedStateFromProps` version of the example:

```jsx title="DerivedState.jsx"
class EmailInput extends React.Component {
  state = { email: this.props.defaultEmail, prevUserId: this.props.userId };

  static getDerivedStateFromProps(props, state) {
    // Static: no `this`, so the previous prop must be kept in state
    if (props.userId !== state.prevUserId) {
      return { email: props.defaultEmail, prevUserId: props.userId };
    }
    return null;
  }

  render() {
    console.log('email:', this.state.email);
    return null;
  }
}
```

Rendering it with `userId={1} defaultEmail="ada@x.io"`, then `userId={1} defaultEmail="ignored@x.io"`, then `userId={2} defaultEmail="grace@x.io"` prints:

```output
email: ada@x.io
email: ada@x.io
email: grace@x.io
```

The second render kept the existing email because the user ID did not change. The method is deliberately static and pure, so it cannot trigger side effects even when React calls it for a discarded render. Most of the time, though, a `key` or reading the prop directly is simpler than derived state ([[b4-derived-state]]).

### componentWillUpdate

`componentWillUpdate(nextProps, nextState)` ran just before re-rendering. Its legitimate use was reading something from the DOM before it changed — typically a scroll position — and its illegitimate use was starting side effects. Because it ran in the render phase, there could be a long gap before the commit in concurrent mode, so the DOM value it read might already be out of date.

Its replacement for DOM reads is **`getSnapshotBeforeUpdate(prevProps, prevState)`**, which runs in the commit phase immediately before the DOM is mutated, and passes its return value to `componentDidUpdate`. Side effects move to `componentDidUpdate` itself.

```jsx title="ScrollKeeper.jsx"
class MessageList extends React.Component {
  listRef = React.createRef();

  getSnapshotBeforeUpdate(prevProps) {
    // Before the new messages are in the DOM: remember distance from the bottom
    if (prevProps.messages.length < this.props.messages.length) {
      const list = this.listRef.current;
      return list.scrollHeight - list.scrollTop;
    }
    return null;
  }

  componentDidUpdate(prevProps, prevState, snapshot) {
    if (snapshot !== null) {
      const list = this.listRef.current;
      list.scrollTop = list.scrollHeight - snapshot; // keep the same view
    }
  }

  render() {
    return (
      <ul ref={this.listRef} style={{ height: 200, overflow: 'auto' }}>
        {this.props.messages.map(m => (
          <li key={m.id}>{m.text}</li>
        ))}
      </ul>
    );
  }
}
```

This depends on real layout (scroll heights), so it is described from the React documentation's pattern rather than run here.

### Migration summary

| Deprecated | Status in React 19 | Replace with |
|---|---|---|
| `componentWillMount` | Runs, warns "has been renamed" | Constructor / class field; `componentDidMount` for effects |
| `UNSAFE_componentWillMount` | Runs; warns in strict mode | Same |
| `componentWillReceiveProps` | Runs, warns | `componentDidUpdate`, a `key`, or `getDerivedStateFromProps` |
| `componentWillUpdate` | Runs, warns | `getSnapshotBeforeUpdate` + `componentDidUpdate` |

React provides a codemod, `rename-unsafe-lifecycles` in `react-codemod`, that adds the `UNSAFE_` prefix automatically. It silences warnings without fixing anything; it buys time, not correctness. Also note that a class defining the new `getDerivedStateFromProps` or `getSnapshotBeforeUpdate` makes React skip the deprecated methods on that class entirely, and React warns about the conflict.

## Other removed APIs you will meet

These are not nested topics of their own, but you will hit them in the same codebases. All were removed in React 19.

| API | What it did | Replacement |
|---|---|---|
| String refs: `ref="input"`, `this.refs.input` | Named refs looked up by string | `createRef`, callback refs, `useRef` ([[b4-create-ref]]) |
| `ReactDOM.render`, `ReactDOM.hydrate` | Mounted an app | `createRoot(el).render(…)`, `hydrateRoot` |
| `ReactDOM.unmountComponentAtNode` | Unmounted an app | `root.unmount()` |
| `ReactDOM.findDOMNode` | Got a class instance's DOM node | A ref on the DOM element |
| `propTypes` checks | Runtime prop validation | TypeScript; the field is now ignored |
| `defaultProps` on function components | Default prop values | Default parameters (still works on classes) |
| `React.createFactory` | Element factory | JSX |

String refs fail loudly: verified with React 19.2, `ref="field"` throws "Expected ref to be a function, an object returned by React.createRef(), or undefined/null." The `react-dom` package no longer exports `render`, `hydrate`, `findDOMNode` or `unmountComponentAtNode` at all.

## In real systems

A typical upgrade from React 16 or 17 to 19 is done in stages. First upgrade to React 18.3, which exists specifically to add warnings for everything React 19 removes. Wrap the app (or one subtree at a time) in `<StrictMode>` and work through the warnings: legacy context, unsafe lifecycles, string refs and `findDOMNode`. Run the official codemods where they apply (string refs to callback refs, `ReactDOM.render` to `createRoot`), then upgrade third-party libraries that used the same APIs internally. Only then move to 19. Because removed legacy context fails silently, pair the upgrade with a search for its identifiers and tests around deep consumers.

## Trade-offs and alternatives

Prefixing with `UNSAFE_` is cheap and keeps code working, which is reasonable for a stable component nobody plans to touch, but the bugs remain and will surface as React relies more on concurrency (transitions, Suspense). Rewriting to modern lifecycles or to function components fixes the root cause at the cost of retesting. For legacy context there is no "keep it" option on React 19: migration is required.

## Common mistakes

**Confusing `contextType` with `contextTypes`.** One letter separates the supported API from the removed one.

**Adding `UNSAFE_` and calling the job done.** The prefix only renames; side effects in render-phase methods still run for discarded renders.

**Copying props into state in `componentWillReceiveProps` without a comparison.** User edits are overwritten whenever the parent re-renders. Use a `key` or compare identities.

**Moving a fetch from `componentWillMount` to the constructor.** The constructor is also render phase. Use `componentDidMount`.

**Upgrading React but not the libraries.** Old `react-redux`, `react-router` and UI kits used legacy context or `findDOMNode` internally.

## Interview perspective

"Why were `componentWillMount`, `componentWillReceiveProps` and `componentWillUpdate` deprecated?" They run in the render phase, which concurrent React may repeat or abandon, so side effects in them run too often or for renders that never commit; `componentWillMount` also runs on the server. Name the replacements.

"What was wrong with legacy context?" Updates could be blocked by `shouldComponentUpdate` or `PureComponent` between provider and consumer, it linked components by string keys, and it was slow. `createContext` propagates through memoised components.

"How would you upgrade a React 16 app to 19?" Stage through 18.3 and StrictMode warnings, use codemods, upgrade dependencies, test deep context consumers.

```quiz
Q: Why does React label `componentWillReceiveProps` as `UNSAFE_`?
- [ ] It exposes props to cross-site scripting
- [x] It runs during the render phase, which concurrent React may repeat or discard, so side effects there can run for renders that never commit
- [ ] It was removed in React 18
> "Unsafe" refers to correctness under concurrent rendering, not security. The method still runs in React 19 (with warnings), so it was not removed in 18. Side effects belong in `componentDidUpdate`, which runs once per committed update.
```

```quiz
Q: After upgrading to React 19, a class with `static contextTypes = { user: PropTypes.object }` renders. What does `this.context` contain?
- [ ] The value from the nearest `getChildContext` provider, as before
- [x] An empty object; legacy context was removed, and React logs a development error
- [ ] React throws during render
> React 19 removed legacy context, so the provider's `getChildContext` is not consulted and the consumer gets an empty context without a crash. That silent failure is why you should search for these identifiers before upgrading. The modern class API is `static contextType = SomeContext` (singular).
```

```quiz
Q: A legacy component reads the scroll position in `componentWillUpdate` to restore it after new items render. What is the correct replacement?
- [ ] `componentWillReceiveProps`
- [ ] `static getDerivedStateFromProps`
- [x] `getSnapshotBeforeUpdate`, passing the value to `componentDidUpdate`
> `getSnapshotBeforeUpdate` runs in the commit phase immediately before the DOM is mutated, so the value it reads is current, and its return value arrives as the third argument of `componentDidUpdate`. `getDerivedStateFromProps` is static and has no DOM access, and `componentWillReceiveProps` is itself deprecated.
```

## Practice

1. Search a legacy project (or an old open-source React app) for `getChildContext`, `componentWillReceiveProps` and `ref="`. List each hit with its replacement.
2. Migrate the `ThemeProvider`/`ThemedText` pair to `createContext`, once with `contextType` and once as a function component with `useContext`.
3. Rewrite `EmailInput` using a `key` instead of derived state, and explain which version you would keep.
4. Write an upgrade checklist for moving a React 16.8 app to React 19.

## Quick revision {#quick-revision}

- Legacy context: `childContextTypes` + `getChildContext` on the provider, `contextTypes` + `this.context` on consumers. Removed in React 19; consumers get `{}` silently, with a dev error.
- Its flaw: `shouldComponentUpdate`/`PureComponent` in between could block updates; string-keyed and slow.
- Modern: `createContext`; classes use `static contextType` (singular), functions use `useContext`. React 19 renders `<Ctx value>` as the provider.
- Deprecated lifecycles: `componentWillMount`, `componentWillReceiveProps`, `componentWillUpdate`. Render phase, so unsafe under concurrent rendering; still run in React 19 with warnings; `UNSAFE_` prefix only silences outside strict mode.
- Replacements: will-mount → constructor/field + `componentDidMount`; will-receive-props → `componentDidUpdate`, `key`, or `getDerivedStateFromProps`; will-update → `getSnapshotBeforeUpdate` + `componentDidUpdate`.
- Also removed in 19: string refs (throw), `ReactDOM.render`/`hydrate`/`unmountComponentAtNode`/`findDOMNode`, `propTypes` checks, function-component `defaultProps`, `createFactory`.
- Upgrade path: React 18.3 warnings + StrictMode → codemods → upgrade libraries → React 19.

## Key takeaways {#key-takeaways}

- Most legacy APIs were retired because they put side effects in the render phase or bypassed React's tracked data flow.
- Legacy context is gone in React 19 and fails silently; migrate to `createContext` and watch the `contextType`/`contextTypes` spelling.
- The `componentWill…` methods still run but are unsafe under concurrent rendering; replace them according to what they do, not by renaming.
- `getSnapshotBeforeUpdate`, `componentDidUpdate`, `getDerivedStateFromProps` and `key` resets cover every legitimate use of the old methods.
- Upgrade in stages through React 18.3 and StrictMode so warnings point you at each removal before it breaks.
