---
summary: A snapshot test saves a serialised copy of a component's output and fails when the output changes. You will learn how snapshots work in Vitest and Jest, why large snapshots become noise that teams approve without reading, and the narrow cases where small, inline snapshots are genuinely useful.
difficulty: intermediate
minutes: 30
objectives:
  - Explain how a snapshot is created, stored, compared and updated
  - Write file and inline snapshots of React output with React Testing Library
  - Identify why large component snapshots give weak, brittle tests
  - Choose between a snapshot, an explicit assertion and a visual regression test for a given case
  - Apply practices that keep snapshots small, reviewed and meaningful
---

## Introduction

Writing assertions takes effort: you decide what matters and write an `expect` for it. A **snapshot test** skips that decision. The first time it runs, it serialises a value — usually a component's rendered DOM — and saves it. Every later run serialises the value again and compares it with the saved copy. If they differ, the test fails and shows a diff. If the change was intended, you **update** the snapshot with one command and commit the new version.

That makes snapshots very cheap to write, which is both their appeal and their problem. A snapshot asserts that *everything* about the output stays the same — every class name, wrapper `div` and attribute — without saying which parts matter. When a 300-line snapshot fails after a harmless refactor, the reviewer sees a wall of diff, cannot tell whether behaviour changed, and presses "update". The test then protects nothing.

This lesson explains the mechanism, the failure mode, and the cases where snapshots earn their place. Examples were run with Vitest 4.1 and `@testing-library/react` 16.3; Jest's snapshot API is the same.

## Before you start

- [[b4-testing-philosophy]] — behaviour versus implementation details, which is the core of the snapshot debate.
- [[b4-testing-library]] — `render`, `container` and `asFragment`.

## The intuition

A snapshot is like photographing a room and later comparing a new photo pixel by pixel. It will tell you *something* moved, but a moved cushion and a missing wall produce the same alarm, and after enough cushion alarms people stop looking. An explicit assertion is like a checklist: "the door locks, the lights work". It ignores cushions and catches missing walls.

The analogy has one gap: a snapshot compares serialised markup, not pixels. A CSS change that makes text invisible does not change the DOM, so a DOM snapshot will not notice it — that needs a visual test in a real browser.

## How snapshot testing works

### Creating and storing

```jsx title="Badge.test.jsx"
import { render } from '@testing-library/react';

function Badge({ count }) {
  return (
    <span className="badge" aria-label={`${count} unread`}>
      {count > 99 ? '99+' : count}
    </span>
  );
}

test('badge caps at 99+', () => {
  const { asFragment } = render(<Badge count={120} />);
  expect(asFragment()).toMatchSnapshot();
});
```

```output
✓ Badge.test.jsx > badge caps at 99+
```

On the first run, there is no stored snapshot, so the test **writes** one and passes. Vitest stores it next to the test in `__snapshots__/Badge.test.jsx.snap`:

```js title="__snapshots__/Badge.test.jsx.snap"
// Vitest Snapshot v1, https://vitest.dev/guide/snapshot.html

exports[`badge caps at 99+ 1`] = `
<DocumentFragment>
  <span
    aria-label="120 unread"
    class="badge"
  >
    99+
  </span>
</DocumentFragment>
`;
```

The key is the test name plus a counter (a test can take several snapshots). The value is produced by a **serializer**: for DOM nodes, `pretty-format`'s DOM plugin prints elements with sorted attributes on separate lines, which keeps diffs readable. `asFragment()` returns a `DocumentFragment` copy of the rendered output, so the snapshot is not affected by later changes to the live DOM.

### Comparing and updating

On later runs, the new serialisation is compared with the stored string. Any difference fails the test with a line-by-line diff. In CI, a missing snapshot is treated as a failure rather than written (Vitest and Jest both detect CI and refuse to write new snapshots there), so a forgotten snapshot cannot silently pass.

When the change is intended, regenerate: `vitest -u` (or `jest -u`), or press `u` in watch mode. Obsolete snapshots — for tests that no longer exist — are reported and removed with the same flag.

### Inline snapshots

`toMatchInlineSnapshot()` writes the snapshot **into the test file** as an argument the first time it runs:

```jsx title="BadgeInline.test.jsx"
import { render } from '@testing-library/react';

function Badge({ count }) {
  return (
    <span className="badge" aria-label={`${count} unread`}>
      {count > 99 ? '99+' : count}
    </span>
  );
}

test('small counts show the number', () => {
  const { container } = render(<Badge count={3} />);
  expect(container.firstChild).toMatchInlineSnapshot(`
    <span
      aria-label="3 unread"
      class="badge"
    >
      3
    </span>
  `);
});
```

```output
✓ BadgeInline.test.jsx > small counts show the number
```

Inline snapshots are read alongside the test, so reviewers see the expected output in the same diff as the code change. That visibility is why they are preferred when you snapshot at all.

## Limitations

### Snapshots capture implementation details

A component snapshot records everything a component renders: wrapper `div`s, class names from a CSS-in-JS library (often generated hashes), the order of attributes, internal markup of child components. Most of it is not behaviour ([[b4-avoid-implementation-tests]]). Upgrading a UI library, renaming a class, or adding a wrapper for layout changes the snapshot and fails the test even though users notice nothing.

### Failures get approved without reading

Because snapshots fail for harmless reasons so often, reviewers learn that the fix is `-u`. Large diffs make careful review impractical: a pull request touching a shared `Button` can update hundreds of snapshots. Once updating is a reflex, a real regression in the middle of the diff is approved along with the noise. This is the main argument against broad snapshot use, and it is a human problem — the tool works as designed.

### They do not say what matters

An explicit assertion documents intent: `expect(badge).toHaveTextContent('99+')` says "counts over 99 are capped". The snapshot of the same output says only "the markup looks like this". When it fails, a future developer has to reverse-engineer which part was important.

### They check markup, not appearance or behaviour

A DOM snapshot cannot see CSS, layout, or whether a button is clickable. It records the initial render unless you interact first, so it rarely covers what happens after a click. And a snapshot of broken output, taken on the first run, passes forever: the first snapshot is only as correct as whoever looked at it.

### Comparison with explicit assertions

| | Large component snapshot | Explicit assertions |
|---|---|---|
| Effort to write | Seconds | Minutes |
| States intent | No | Yes |
| Breaks on refactor | Often | Rarely |
| Catches unintended changes anywhere in output | Yes | Only what is asserted |
| Failure review | Hard for large diffs | Message names the behaviour |
| Risk | Rubber-stamped updates | Missing an unasserted change |

## When snapshots are useful

Snapshots fit when the output *is* the behaviour, is small enough to read, and is meant to change rarely.

- **Serialised output of pure functions.** A function that formats a CLI help message, generates a SQL string, builds a config object or transforms an Abstract Syntax Tree (AST): the full output matters, and an inline snapshot is easier than writing the expected string by hand.
- **Error messages.** `expect(() => parse('{')).toThrowErrorMatchingInlineSnapshot(...)` locks the exact message users see.
- **Small, stable presentational components**, inline, where every attribute matters — an icon component's SVG, a `<meta>` tag generator.
- **Characterisation tests** around legacy code before a refactor: snapshot what it does today so you notice any change, then replace snapshots with real assertions as you understand the code.

**Visual regression testing** is the browser-based relative: tools such as Playwright's `toHaveScreenshot()`, Chromatic or Percy render components in a real browser and compare **images**. They catch what DOM snapshots miss (CSS, layout, fonts) and suffer the same review fatigue if overused, so teams usually limit them to a design system's components and key pages. See [[b4-e2e-testing]].

## Practices that keep snapshots useful

1. **Keep them small.** Snapshot a specific element (`screen.getByRole('alert')`), not the whole page.
2. **Prefer inline snapshots** so the expected output is reviewed with the code.
3. **Review every snapshot update** as you would code. A diff you do not understand is a question, not something to approve.
4. **Combine with explicit assertions** for the behaviour that matters; let the snapshot catch accidental changes around it.
5. **Use property matchers** for values that change every run: `expect(user).toMatchSnapshot({ id: expect.any(String), createdAt: expect.any(Date) })`.
6. **Avoid snapshotting third-party markup** (component library internals, generated class names) — use a serializer that strips them, or do not snapshot that area.

## In real systems

Snapshot testing became popular with Jest around 2016 and many codebases accumulated thousands of component snapshots. A common later clean-up is deleting most of them and replacing the valuable ones with RTL assertions, keeping snapshots for serialisers, codegen and error messages. Linters can help: `eslint-plugin-jest` (and its Vitest equivalent) has a `no-large-snapshots` rule that limits snapshot size.

## Common mistakes

- **Snapshotting entire pages.** Every unrelated change fails the test. Snapshot the smallest meaningful piece.
- **Running `-u` without reading the diff.** This converts regressions into the new expected output.
- **Snapshots as the only test.** They describe the output, not the behaviour. Add assertions for what matters.
- **Non-deterministic output.** Dates, random IDs and `useId` values make snapshots fail at random. Use fake timers, seeded data or property matchers.
- **Trusting the first snapshot.** If the output was wrong when recorded, the test protects the bug.

## Interview perspective

"What do you think of snapshot testing?" — Give a balanced answer: cheap to write and good at detecting *any* change, but brittle, intent-free and prone to rubber-stamp updates when large. Name where they work (serialisers, error messages, small inline snapshots, characterisation tests) and the alternatives (explicit RTL assertions for behaviour, visual regression for appearance).

A follow-up is "how would you clean up a codebase with 2,000 snapshot files?" — Find which snapshots changed most often without bugs (pure noise), delete or replace them with targeted assertions, convert the rest to small inline snapshots, and add a size lint rule.

## Practice

1. Take a component snapshot of a product card. List which lines of the snapshot describe behaviour a user would notice, then replace the snapshot with assertions for those lines only.
2. Write a `formatAddress(address)` function and test it with an inline snapshot for three countries. Decide whether that is better than `toBe` with a literal string, and why.

```quiz
Q: What is the main practical risk of large component snapshots?
- [ ] They make tests run slowly
- [ ] They cannot be stored in version control
- [x] Frequent harmless failures train reviewers to update them without reading, so real regressions slip through
- [ ] They only work with class components
> Snapshots fail for every markup change, so updating becomes a reflex. A real regression inside a large diff is approved along with the noise.
```

```quiz
Q: Which is the best fit for a snapshot test?
- [ ] Checking that a form shows an error after invalid input
- [x] Checking the exact text of a parser's error message
- [ ] Checking that a dropdown is positioned correctly
- [ ] Checking that clicking "Save" sends a request
> An error message is small, stable output where every character matters, so an inline snapshot is precise and readable. The form needs a behaviour assertion after interaction, positioning needs a real browser, and requests need a network mock.
```

```quiz
Q: A DOM snapshot test still passes after a CSS change makes a button invisible. Why?
- [ ] Snapshots ignore buttons
- [x] DOM snapshots record markup, not computed styles or appearance
- [ ] The snapshot was updated automatically in CI
- [ ] jsdom renders CSS but the snapshot discards it
> The serialised DOM did not change, so the comparison passes. Appearance needs a visual regression test in a real browser. CI does not write or update snapshots by default.
```

## Quick revision {#quick-revision}

- Snapshot: serialise output, store on first run, compare later; update intentionally with `-u`.
- Files in `__snapshots__/*.snap`; inline snapshots written into the test with `toMatchInlineSnapshot`.
- CI refuses to write new snapshots, so missing ones fail.
- Limitations: capture implementation details, no stated intent, rubber-stamp updates, markup only, first snapshot may be wrong.
- Good uses: serialisers, codegen, error messages, small inline component output, characterisation tests.
- Practices: small, inline, reviewed, combined with assertions, property matchers for dynamic values, size lint rule.
- Visual regression (Playwright screenshots, Chromatic, Percy) compares images in a real browser.

## Key takeaways {#key-takeaways}

- Snapshots trade the effort of choosing assertions for a test that checks everything and explains nothing.
- Their weakness is social as much as technical: large, noisy diffs get approved without review.
- Use explicit RTL assertions for behaviour and reserve snapshots for small outputs where every detail matters.
- Inline snapshots keep the expected output visible in code review.
- For appearance, use visual regression in a real browser; DOM snapshots cannot see CSS.
