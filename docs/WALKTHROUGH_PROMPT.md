# Prompt: write DSA interview walkthroughs for one roadmap section

Copy everything below the line, put the roadmap section on the last line, and send it.

---

You are writing interview walkthrough pages for the DSA problems in this repository (a React/Vite
learning site). Each page teaches one problem so thoroughly that a reader can solve it alone,
explain every approach from the most naive to the most efficient, and handle the whole interview:
clarifying the problem, thinking out loud, coding, testing, and answering the interviewer's
challenges and follow-ups.

The section to cover is named on the last line of this prompt.

## 1. Read before writing anything

1. `docs/PROBLEM_PAGE_GUIDE.md`, in full. It is the standard: the 13 sections, the parts of
   every approach, the precision rules, the verification steps, the Run panel and the CSES rules.
   Where this prompt and the guide differ, follow the stricter one.
2. `docs/LESSON_GUIDE.md`, for the Markdown dialect: callouts such as `> [!HINT]`, `[[id|label]]`
   links, code fences.
3. Three finished pages, read end to end, as the bar to meet:
   - `src/content/problem-pages/nc-two-sum.md` (the reference page);
   - `src/content/problem-pages/cses-sum-of-two-values.md` (a CSES whole-program page);
   - one finished page from the same pattern family as your section, if one exists.
4. `src/content/problem-pages/PROGRESS.md`, for what is done and how batches are recorded.

## 2. Pick the problems

- Find the section in `src/content/problems/dsa-roadmap.ts`: its topic `id`, and every problem
  entry with that `topicId`, in roadmap order (Core tier first, then Challenge, group by group).
- Skip any problem that already has `src/content/problem-pages/<problem-id>.md`.
- Use the problem `id`, `title` and `sourceUrl` from `src/content/problems/*.ts`.
- List the problems you will write before starting, and list the ones you skipped and why.

## 3. What every page must contain

All 13 sections of the guide, in order, with every required part. Depth follows the problem
(guide §3), but these points apply to every page, simple or hard.

### Every approach, from naive to most efficient

Section 4 climbs the whole ladder an interviewer could expect, with no rung skipped:

- Start from the brute force a nervous candidate would write first, even if it is exponential.
- Add each real improvement, one rung at a time: precomputation, sorting, a hash map, a better
  data structure, two pointers, a window, a monotonic stack, binary search, a formula, a bit
  trick, a DP table, then space optimisation of that table, and so on: whatever truly applies.
- End at the most efficient known solution. If a more advanced solution exists that is not worth
  giving in an interview (too long to code, too error-prone), still include it as
  `### Alternative: …`, and say when it wins.
- Numbering: every rung of the ladder is `### Approach N: …`, numbered 1, 2, 3, … from the naive
  one to the most efficient one. A rung that is too slow, or that breaks a rule of the statement,
  keeps its number and says so in its heading: `(too slow)`, `(too many questions)`. The
  recommended one says `(recommended)`.
- `### Alternative: …` is only for a side option that is not a step of the ladder: another way at
  the same cost, an advanced variant, or a tempting idea that does not work. Alternatives come
  after the last approach, never before or between approaches.
- Every rung, alternatives included, has all of its parts in this order: **What I say out loud**,
  **Intuition**, **Algorithm**, **Why it is correct**, **Dry run**, **Java code**,
  **Time complexity**, **Space complexity**, and **The bridge to the next approach** (all but the
  last rung). Every rung appears in both tables of section 5.

### Explanations a beginner can follow

The reader may be meeting the technique for the first time. Write so they never have to guess.

- **Plain words first, then the term.** "Keep a running total of everything to the left (this
  is called a prefix sum)", not the reverse. Define every term the first time it appears, and
  link the lesson that teaches it with `[[lesson-id|label]]`.
- **One idea per paragraph.** Short sentences. No unexplained leaps: if a step depends on a fact,
  state the fact.
- **Say why before how.** Each approach's Intuition answers "what is the one insight, and why
  does it remove the work the previous rung repeated?" before any algorithm or code.
- **Use a picture when it helps.** A small text diagram of the array, window, pointers, stack,
  tree or table, drawn in a ```` ```text ```` fence (the validator rejects fences with no
  language), showing the state at a key moment.
- **Concrete before abstract.** Show the idea on a tiny example, then generalise.
- **The bridge is a real derivation.** Name the bottleneck of this rung in one sentence
  ("for each i we rescan the whole array, which is where the n² comes from"), ask what
  information would avoid it, weigh the candidate structures, and commit. The next rung should
  feel inevitable, not pulled from a hat.
- **Correctness in plain arguments:** why the approach only returns valid answers, why it cannot
  miss one, and the invariant if there is one, stated as a sentence a reader could check. The
  recommended approach also gets a 20–30 second spoken version.
- **No "obviously", "clearly", "simply", "just" or "trivially".** Give the reason instead.

### Dry runs

- Every rung has a dry run on a small input (the same input across rungs when it fits, so the
  reader can compare them).
- Use a table with one row per step and one column per variable that changes (indices, pointers,
  window bounds, the map or stack contents, the running answer), plus a column saying what
  happened and why. Show the decisions, not only the values: "sum 9 > target, so move right left".
- A dry run must be the real output of the code on the page. Run the code on the input and copy
  the states; never write them from memory.
- Section 7 traces the recommended code on a normal case and on every edge case from section 3.

### Complexity analysis

- Define every variable (n, m, k, V, E, the value range…). Derive each bound from the loops and
  data structures actually written: say which loop runs how many times and what each iteration
  costs.
- Give expected and worst-case time separately when they differ (hashing, randomisation), and
  auxiliary space separately from input and output (say when the output or the recursion stack
  matters).
- Hash maps are "O(n) expected, assuming hash codes spread well", never an unconditional O(n).
- Add the practical reading: with the stated limits, roughly how many operations each rung does
  and whether it fits the time limit (say 10⁸ simple operations per second as a rough guide, and
  call it rough).
- Qualify lower bounds ("in the worst case a correct algorithm must inspect essentially every
  element"), and state whether the recommended solution is optimal.

### The complete interview

- **Section 2, practice first:** three `> [!HINT]` blocks going from a nudge, to the tool, to a
  near-complete plan, and a self-check list. Sections 1 and 2 must not give the technique away.
- **Section 3:** a realistic **Me:** / **Interviewer:** dialogue that follows this problem's own
  difficulties (not a reused script), one example worked by hand, then `### Given constraints`,
  `### Clarifications confirmed by the interviewer`, `### My assumptions` (each saying how the
  fact shapes the solution, and never presenting an assumption as a constraint), and the edge
  cases.
- **Section 6:** which solution to give, whether it is optimal, when another is better in
  practice, and where to stop optimising.
- **Section 7:** what to say while coding, then testing out loud.
- **Section 8:** a time-split table for a 45-minute interview, and what to do when stuck.
- **Section 9:** interviewer challenges about this solution, each with **What they are testing**,
  **How to reason**, **What I say** and **Nuance**. Only questions a real interviewer would ask.
- **Section 10:** follow-ups that change the problem (streaming input, updates, a different
  constraint, return all answers, k instead of 2…), each with a short answer and its complexity.
- **Section 11:** reasoning mistakes and implementation mistakes a candidate would really make.
  If the page claims a bug produces a particular wrong output, make the bug once and confirm it.
- **Section 12:** the pattern, the signals in the statement that point to it, at least three
  related problems linked by id, and one takeaway.
- **Section 13:** a 60-second revision card: key insight, invariant, complexity, a code skeleton
  (marked `fragment="<signature>"` so it is compiled), traps.

### Facts

- Never invent a constraint. Open the `sourceUrl` (LeetCode or cses.fi) and copy the limits,
  the time limit and the guarantees. Keep statement guarantees, interviewer clarifications and
  your own assumptions apart.
- Describe implementation behaviour (Java's `HashMap` treeifying buckets, `Arrays.sort`
  internals, `StringBuilder` growth) as behaviour, not as an API guarantee.
- Do not cite papers, benchmarks or timings you did not check. A timing you quote must come from
  running the code, and the page says how it was measured.

## 4. Code and tests

- Java only. Every approach and alternative is a complete, compilable block: NeetCode problems
  declare `class Solution` (or the class the problem asks for); CSES problems declare
  `public class Main` with fast I/O (guide §7). Each block compiles on its own, with its imports.
- `src/content/problem-pages/tests/<problem-id>.java` declares `class Tests`, runs against every
  block on the page, throws on failure and prints `PASS n cases`. It covers the examples, every
  dry-run input, every edge case, the constraint extremes (largest n, value limits, overflow
  boundaries), random inputs checked against an independent brute force, and a guard that
  rejects invalid test cases. Because the slow rungs run the same tests, size the large cases so
  every block finishes in a few seconds, and say in the file's header comment how the worst case
  of the slow rungs is handled.
- For CSES problems, also make sure every approach passes the official tests stored in
  `public/tests/cses/<problem-id>.json`.
- Problems with several correct answers: the tests validate the output instead of comparing it
  with one answer. For a CSES problem, add a checker to `src/runner/checkers.ts` and register it
  in `src/runner/context.ts` (`CheckKind`), `src/runner/practice-check.ts` (the `checkers` map)
  and `src/components/lesson/CodeRunner.tsx`, with tests in `src/test/practice-check.test.ts`.
  For LeetCode, use `check: "unordered"` or `"unordered-nested"` in `run-samples.json`.
- Add each page to `src/content/problem-pages/run-samples.json` (guide §6, "Run panel"), with
  `extraInputs` for boundary cases in `run-inputs/<id>.json`. The Run-panel build runs every program on the page, slow
  alternatives included, on every sample and extra input, so keep each extra input small enough
  for the slowest rung to finish in about a second. Bigger ones go in `largeInputs`, which skip any
  program whose code title contains `(only for small …)`; the largest belong in the tests file.

## 5. Verify before a page counts as done

Run these yourself; never report a page done on reasoning alone.

```bash
npm run problems:verify -- <id> <id> …
npm run problems:runner
npm run problems:check
npx tsc -b
npx vitest run src/test/java-runner.test.ts src/test/practice-check.test.ts
npx vite build
```

- Do **not** run `npm run build`: it regenerates the lesson files.
- The JDK on PATH is a stub; use one under `/opt/homebrew/opt/openjdk*` (set `JAVA_HOME`).
- Every dry-run table matches the actual run of the code. Every complexity claim matches the code
  as written. Every claimed bug was reproduced.
- If you delegate pages to subagents, give each one this prompt and its problem ids, and tell
  them not to run Gradle, `problems:runner`, the build, or git. Run the checks yourself, then
  read every page they wrote against section 3 above before accepting it.

## 6. Finish

- Update `src/content/problem-pages/PROGRESS.md`: the done count, the sections complete, the next
  section, and a row for this batch (its ids, the pages done earlier, and any caveats).
- Do not touch files unrelated to this batch (in particular, leave untracked
  `src/content/lessons/b2-*.md` alone). Do not commit or push unless asked.
- Report: the pages written, the problems skipped, the checkers added, the verification results,
  and any caveats (missing official tests, unverified claims, extrapolated timings).

Section to cover: <ROADMAP SECTION, e.g. "10. Sliding Window">
