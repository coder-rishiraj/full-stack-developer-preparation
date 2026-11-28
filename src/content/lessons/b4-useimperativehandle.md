---
summary: useImperativeHandle lets a component decide what a parent receives through a ref, so the parent gets a small set of methods like focus() or scrollToBottom() instead of a raw DOM node. You will learn how it plugs into refs in React 19, how to design a narrow imperative API, and why most parent-child communication should still go through props.
difficulty: intermediate
minutes: 30
objectives:
  - Explain what a ref receives with and without useImperativeHandle
  - Implement a component that exposes a custom handle through the React 19 ref prop and through forwardRef
  - Design a minimal imperative API and choose its dependency array correctly
  - Decide when an imperative handle is justified and when props or state are the better design
---

## Introduction

React is **declarative**: a parent describes what a child should look like by passing props, and the child renders accordingly. A few actions do not fit that model, because they are events in time rather than states: "focus this input now", "scroll this list to the bottom", "play this video from the start". There is no prop that naturally means "focus *now*". For these, a parent needs to call a method on the child — an **imperative** action ([[b4-declarative-vs-imperative]]).

The usual way to do this is a **ref**. If a child component forwards its ref to an `<input>`, the parent's `ref.current` becomes that DOM node and the parent can call `ref.current.focus()`. That works, but it hands the parent the *whole* DOM node. The parent can now change its styles, remove it, read its value — couplings the child never agreed to.

**`useImperativeHandle`** lets the child choose exactly what the parent's ref receives:

```tsx title="Signature"
useImperativeHandle(ref, createHandle, dependencies?);
```

`ref` is the ref the parent passed in. `createHandle` is a function returning the object the parent should see — the **handle**. React assigns that object to `ref.current` (or calls the ref if it is a callback ref) during the commit, and clears it when the component unmounts.

## Before you start

- **Refs** — `useRef`, `ref.current`, and refs to DOM nodes. See [[b4-useref]] and [[b4-dom-refs-hook]].
- **Passing refs to components** — in React 19 `ref` is a normal prop for function components; earlier versions needed `forwardRef`. See [[b4-ref-as-prop]] and [[b4-forwardref]].
- **When imperative code is appropriate** — see [[b4-appropriate-imperative-apis]].

## The intuition

A DOM ref is like giving someone the keys to your house. A handle is like giving them a doorbell and a letterbox. They can still do what they legitimately need — get your attention, deliver something — but they cannot rearrange your furniture. If you later rebuild the house (replace the `<input>` with a rich-text editor), the doorbell can stay the same, and visitors do not need to change.

## A first handle

In React 19 a function component receives `ref` as a prop, exactly like any other:

```jsx title="FocusHandle.jsx"
function SearchInput({ ref, placeholder }) {
  const inputRef = useRef(null);

  // The parent's ref will receive only this object, not the <input>.
  useImperativeHandle(ref, () => ({
    focus() {
      inputRef.current.focus();
    },
    clear() {
      inputRef.current.value = '';
    },
  }), []);

  return <input ref={inputRef} placeholder={placeholder} />;
}

function App() {
  const searchRef = useRef(null);

  return (
    <>
      <SearchInput ref={searchRef} placeholder="Search..." />
      <button onClick={() => searchRef.current.focus()}>Focus</button>
      <button onClick={() => searchRef.current.clear()}>Clear</button>
      <button onClick={() => console.log(Object.keys(searchRef.current))}>
        What can I see?
      </button>
    </>
  );
}
```

There are two refs here, and keeping them apart is the key to understanding the hook. `inputRef` is the child's *private* ref to its own `<input>`. `ref` is the parent's ref, which the child fills with a custom object. Clicking **What can I see?** logs `[ 'focus', 'clear' ]`: the parent has no access to `value`, `style` or any other DOM property. (Verified with React 19.2 in jsdom: calling `focus()` through the handle made the `<input>` the `document.activeElement`.)

The `clear` method writes to the DOM directly, which only makes sense because this input is **uncontrolled** ([[b4-uncontrolled]]). For a controlled input, `clear` would call a state setter instead.

### Before React 19: forwardRef

In React 18 and earlier, `ref` was not passed to function components as a prop; you had to wrap the component in `forwardRef`, which supplies the ref as a second argument. The hook call is identical:

```jsx title="ForwardRefVersion.jsx"
const SearchInput = forwardRef(function SearchInput({ placeholder }, ref) {
  const inputRef = useRef(null);
  useImperativeHandle(ref, () => ({
    focus: () => inputRef.current.focus(),
  }), []);
  return <input ref={inputRef} placeholder={placeholder} />;
});

function App() {
  const r = useRef(null);
  return (
    <>
      <SearchInput ref={r} placeholder="Old style" />
      <button onClick={() => r.current.focus()}>Focus</button>
    </>
  );
}
```

`forwardRef` still works in React 19, but the React team has said it will be deprecated in a future version; new code should use the `ref` prop.

## Worked example: a chat log the parent can scroll

A realistic case: a message list that owns its own scrolling container, and a parent that needs to scroll it to the bottom after the user sends a message — an event, not a state.

```jsx title="ChatLog.jsx"
function MessageList({ ref, messages }) {
  const boxRef = useRef(null);

  useImperativeHandle(ref, () => ({
    scrollToBottom() {
      const box = boxRef.current;
      box.scrollTop = box.scrollHeight;
    },
  }), []);

  return (
    <div ref={boxRef} style={{ height: 120, overflowY: 'auto', border: '1px solid #999' }}>
      {messages.map((m, i) => (
        <p key={i} style={{ margin: 4 }}>{m}</p>
      ))}
    </div>
  );
}

function App() {
  const listRef = useRef(null);
  const [messages, setMessages] = useState(
    Array.from({ length: 8 }, (_, i) => `Old message ${i + 1}`),
  );

  function send() {
    setMessages((m) => [...m, `New message ${m.length + 1}`]);
  }

  // Scroll after React has committed the new message to the DOM.
  useEffect(() => {
    listRef.current.scrollToBottom();
  }, [messages.length]);

  return (
    <>
      <MessageList ref={listRef} messages={messages} />
      <button onClick={send}>Send</button>
    </>
  );
}
```

Notice where the call happens. Calling `scrollToBottom()` directly inside `send` would run *before* React re-renders, so `scrollHeight` would not yet include the new message. The effect runs after the commit, when the DOM has the new message. (An alternative is `flushSync` around the state update, which forces the DOM update immediately; the effect is simpler.)

The parent knows nothing about `scrollTop`, `scrollHeight` or the `div`. If `MessageList` is later changed to a virtualised list ([[b4-virtualization]]) whose scrolling works differently, `scrollToBottom()` stays the same and the parent does not change.

## How it works internally

`useImperativeHandle` is implemented as a layout-phase effect. During the commit, at the same point where React attaches DOM refs and runs [[b4-uselayouteffect|layout effects]], React calls `createHandle()` and assigns the result to `ref.current` (or calls the ref function with it). When the dependencies change, React first detaches the old handle — setting `ref.current` to `null` — and then attaches a new one. On unmount, the ref is set to `null`.

Two consequences follow. First, the handle is available by the time the parent's own effects run — child commit work happens before the parent's — so a parent's `useEffect` or `useLayoutEffect` can call it, as the chat example does. It is *not* available during the parent's render, which is fine, because reading refs during render is not allowed anyway. Second, the dependency array controls how often a new handle object is created. If the handle's methods read props or state, list them; otherwise the methods close over stale values ([[b4-stale-closures]]). If they read only refs, as in the examples above, an empty array is correct. Omitting the array entirely recreates the handle on every commit, which works but churns the ref.

## Designing a good handle

Keep the handle small and named after *intentions*, not implementation: `focus()`, `scrollToBottom()`, `open()`, `reset()` — not `getInputElement()`. Each extra method is a public API you will have to keep working. A useful test is to ask whether a prop could express the same thing:

| Want | Declarative way (prefer) | Imperative handle (only if needed) |
|---|---|---|
| Show or hide a modal | `isOpen` prop | — |
| Highlight an error state | `invalid` prop | — |
| Focus a field after a failed submit | — | `focus()` |
| Restart a video from 0 | — | `restart()` |
| Scroll a list after new content | Sometimes an `autoScroll` prop | `scrollToBottom()` |

If a method would only be called to keep something *in sync* with the parent's state (`setOpen(true)` whenever the parent's `isOpen` changes), it should be a prop. Imperative handles are for one-off actions.

## In real systems

Design-system libraries use handles heavily: input components expose `focus()` and `select()`, dialog components expose `open()` and `close()`, and virtualised lists such as react-window expose `scrollToItem(index)`. Form libraries use refs to focus the first invalid field after validation fails, which is also an accessibility requirement ([[b4-focus-management]]). Rich text editors and media players expose methods because their internal state lives outside React.

## Common mistakes

> [!MISTAKE] Using a handle instead of props
> A parent calling `modalRef.current.open()` and keeping its own `isOpen` state at the same time has two sources of truth. Use a prop for anything that is a state; keep handles for events.

**Calling the handle during render.** `ref.current` is `null` on the first render and may be stale on later ones. Call handle methods from event handlers or effects.

**Missing dependencies.** A handle method that reads a prop with `[]` dependencies keeps the first value forever.

**Exposing the DOM node anyway.** Returning `{ input: inputRef.current }` gives the parent the keys again and defeats the purpose.

**Forgetting `ref` is a prop in React 19.** Destructure `ref` from props in a function component; in React 18 you need `forwardRef`, otherwise the parent's ref stays `null` and React warns.

## Interview perspective

**"What does useImperativeHandle do?"** It customises the value a parent receives through a ref, typically exposing a few methods instead of a DOM node. Mention that it limits coupling and lets the child change its internals freely.

**"When should you use it?"** Rarely: focus, scrolling, media playback, triggering animations — actions that are events, not state. Anything expressible as a prop should be a prop.

**Follow-ups.** "How does it relate to forwardRef?" Before React 19 it was almost always used inside `forwardRef`; in React 19 the ref arrives as a prop. "When is the handle attached?" During the commit's layout phase, so it is ready in the parent's effects. "What do the dependencies do?" Control when a new handle is created, so methods do not read stale values.

## Practice

1. Add a `select()` method to `SearchInput` that selects all of its text, and a button in `App` that calls it.
2. Convert `SearchInput` to a controlled input and rewrite `clear()` so it uses state instead of writing to the DOM.
3. Give `MessageList` a `scrollToMessage(index)` method. Which refs does it need, and what dependency array?

```quiz
Q: A child calls `useImperativeHandle(ref, () => ({ focus: () => inputRef.current.focus() }), [])`. What is the parent's `ref.current` after mount?
- [ ] The `<input>` DOM node
- [x] An object with a single `focus` method
- [ ] The child component's props
- [ ] `null`, because imperative handles are only available during render
> The return value of `createHandle` replaces what the ref would otherwise receive, so the parent sees only `{ focus }`. React attaches it during the commit, so it is ready in event handlers and effects, not during render.
```

```quiz
Q: A parent wants a modal to be open whenever its `showHelp` state is true. Which design is best?
- [ ] Expose `open()` and `close()` through useImperativeHandle and call them from an effect when `showHelp` changes
- [x] Pass `isOpen={showHelp}` as a prop
- [ ] Forward the modal's root `<div>` to the parent and toggle its `display` style
- [ ] Use useLayoutEffect in the parent to set the modal's state
> Being open is state, so it belongs in a prop with a single source of truth. Mirroring state through imperative calls creates two sources of truth that can disagree, and exposing the DOM node breaks encapsulation.
```

## Quick revision {#quick-revision}

- `useImperativeHandle(ref, () => handle, deps)` sets what the parent's ref receives.
- React 19: `ref` is a regular prop of function components; React 18 and earlier: wrap in `forwardRef` (still works, to be deprecated).
- Child keeps a private ref to its DOM; parent sees only the methods returned.
- Attached in the commit's layout phase; `null` before mount and after unmount; ready in parent effects, never during render.
- Dependencies: list props/state the methods read; `[]` if they only use refs.
- Use for events (focus, scroll, play, select), not for state (open/closed, invalid) — use props.
- Keep the handle small and intention-named.

## Key takeaways {#key-takeaways}

- useImperativeHandle narrows what a parent can do with a ref to a deliberate, minimal API.
- It hides implementation details, so the child can change its DOM without breaking callers.
- Handles are for one-off imperative actions; anything that is really state should be a prop.
- In React 19 the ref arrives as a prop; forwardRef is the older pattern you will still see.
