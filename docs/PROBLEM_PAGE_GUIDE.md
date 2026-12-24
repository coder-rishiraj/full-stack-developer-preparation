# Problem walkthrough guide

The standard for every page in `src/content/problem-pages/`. The reference page is
[`nc-two-sum.md`](../src/content/problem-pages/nc-two-sum.md): read it before writing a new one.

A walkthrough is not a solution write-up. Its job is to train the reader to **solve the problem
unaided, reason through variations of it, and talk through it in an interview**. Judge every
paragraph by that.

## 1. Files and commands

| What | Where |
|---|---|
| Page | `src/content/problem-pages/<problem-id>.md` (the `id` from `src/content/problems/*.ts`) |
| Java tests | `src/content/problem-pages/tests/<problem-id>.java` |
| Run-panel samples | `src/content/problem-pages/run-samples.json` (and, rarely, a harness in `run/<problem-id>.java`) |
| Progress log | `src/content/problem-pages/PROGRESS.md` |
| Rendered at | `/dsa/<problem-id>` |

| Command | Checks |
|---|---|
| `npm run problems:check` | Structure: frontmatter, the 13 sections, required parts, links, a test file exists |
| `npm run problems:verify` | Java: every solution compiles (warnings are errors) and passes its tests. Needs a JDK |
| `npm run problems:verify -- <id> <id>` | The same, for the named pages only |
| `npm run problems:runner` | Compiles every page's Java to JavaScript for the Run panel and checks it prints what the JVM prints. Needs Gradle and a JDK 17 |
| `npm run build` | The site still builds |

Pages use the lesson Markdown dialect ([LESSON_GUIDE.md](LESSON_GUIDE.md)). `[[id|label]]` links a
lesson or another problem.

## 2. Template

Frontmatter: `problemId`, `title`, `source` (`neetcode` or `cses`), `sourceUrl`, `difficulty`,
`patterns` (primary pattern first), `relatedLessons`, `companies` (leave `[]` unless certain),
`timeToSolve` (minutes).

The thirteen `##` sections, in this order:

| # | Section | Must contain |
|---|---|---|
| 1 | Problem restatement | Own words, 1–2 examples with the reason, the statement's guarantees. No hint of the technique |
| 2 | Practice first | How to practise, three `> [!HINT]` blocks (nudge → tool → near-complete plan), a self-check list. No code, no links, no technique names outside the hints |
| 3 | Interview script: understand the problem | **Me:** / **Interviewer:** dialogue, one example by hand, then `### Given constraints`, `### Clarifications confirmed by the interviewer`, `### My assumptions`, each saying how the fact shapes the solution, and the edge cases |
| 4 | Think out loud | One `### Approach N: …` per approach, naive to best, with the `####` parts below. Side options that are not a step of the ladder come after the last approach as `### Alternative: …` with trade-offs |
| 5 | Comparison table | Table `Approach / Expected time / Worst-case time / Auxiliary space` and table `Approach / Pros / Cons / When to pick it` |
| 6 | Which solution to give, and when to stop optimizing | The recommended answer, whether it is optimal, when another is better in practice, where to stop |
| 7 | Interview script: code it and test it | What to say while coding; traces of a normal case and every edge case |
| 8 | Time plan for the interview | A time-split table, where the time should go, what to do when stuck |
| 9 | Interviewer challenges | `####` questions about this solution, each with **What they are testing**, **How to reason**, **What I say**, **Nuance** |
| 10 | Follow-up questions | Changes to the problem, each a bold question with a short answer and complexity |
| 11 | Common mistakes | `### Reasoning mistakes` and `### Implementation mistakes` |
| 12 | Pattern recognition | The pattern, the signals in the statement, 3+ related problems linked by id, one takeaway |
| 13 | 60-second revision card | Key insight, invariant, complexity, code skeleton, traps |

Parts of every approach, in order: `What I say out loud`, `Intuition`, `Algorithm`, `Why it is
correct`, `Dry run`, `Java code`, `Time complexity`, `Space complexity`, and (all but the last)
`The bridge to the next approach`.

The site hides everything after section 2 until the reader asks for it. Sections 1 and 2 are
all a reader sees while practising, so they must not give the approach away.

## 3. Depth follows the problem, not the template

Two Sum is long because it is foundational and has several approaches worth comparing. That
length is not the target. Every section appears on every page, but its size depends on what the
problem needs.

- **A simple problem** (one obvious idea, little to compare): two approaches, short dry runs, three
  challenges, three follow-ups. Sections 6 and 8 can be a few sentences each. Do not invent
  alternatives, challenges or mistakes to fill space.
- **A foundational problem** with several real approaches: the depth of Two Sum.
- **A hard problem** (graphs, dynamic programming, advanced data structures): as long as it needs.
  Spend the extra length on the derivation, the correctness argument and the dry runs, which are
  where understanding is won, not on more follow-ups.

Tests for cutting: would an interviewer really ask this? Would a candidate really make this
mistake? Does this alternative have a situation where it wins? If not, leave it out.

The validator sets floors (two approaches, three hints, three challenges, three follow-ups,
1,500 words), not targets.

**Every approach from naive to most efficient.** Whatever the length, section 4 climbs the whole
ladder of approaches an interviewer could expect for the problem: the brute force first, then
each real improvement (sorting, a lookup table or hash map, a formula, a bit trick, an in-place
technique, …) up to the most efficient. Each rung has its full parts and appears in section 5's
tables. Do not skip the brute force or an intermediate rung that a candidate would naturally
reach. Every rung is a numbered `### Approach N: …`, starting with the naive one as Approach 1. A
rung too slow for the largest tests keeps its number and says `(too slow)` in its heading.
`### Alternative: …` is only for side options, after the last approach. "Do not invent alternatives"
above means alternatives with no real use; it never means leaving out a step of the ladder.

## 4. Reasoning and voice

- **Derive, don't recite.** Start from the simplest correct approach, name the bottleneck, ask
  what information would avoid the repeated work, weigh candidate data structures, then commit.
  Say why the approach works before the code.
- **Show uncertainty productively:** "I'm not sure yet whether sorting helps, because I need the
  indices; let me follow it and see what it costs."
- **Do not reuse the same script.** Each problem's dialogue should follow that problem's own
  difficulties.
- **Correctness:** for each approach, say why it returns only valid answers, why it cannot miss
  one, and the invariant if there is one. Plain arguments, not formal proofs. The recommended
  approach also gets a 20–30 second spoken version.
- **No "obviously" or "clearly".** Give the reason instead ("correct by inspection, since it checks every pair").
- **The recommended solution is the best interview answer,** which is not always the most
  advanced one. Weigh time, space, simplicity and implementation risk.

## 5. Precision rules

These came out of review. They apply to every page.

- **Constraints:** never invent one. If unsure, open `sourceUrl`. Keep statement guarantees,
  interviewer clarifications and your own assumptions apart, and never present an assumption as
  a constraint.
- **Hashing:** `HashMap` and `HashSet` operations are O(1) *on average, assuming hash codes
  spread well*. Write "O(n) expected", never an unconditional O(1) or O(n).
- **Implementation behaviour is not an API guarantee.** Example: modern Java can turn a heavily
  collided bucket into a balanced tree, which for comparable keys such as `Integer` limits a
  lookup to about O(log n). Describe it that way; do not state it as a worst-case guarantee of
  `HashMap`. The same care applies to sort internals, `StringBuilder` growth, and so on.
- **Lower bounds:** qualify them. "In the worst case a correct algorithm must inspect essentially
  every element, so there is an Ω(n) worst-case lower bound", not "every element must be read".
- **Expected is not guaranteed.** Randomized pivots, hash partitioning and similar techniques give
  an expected result under stated assumptions. Say what happens when the assumption fails (skewed
  partitions, bad pivots) and what the fallback is.
- **Complexity:** define every variable (n, V, E, k…). Say where the bound comes from. Give
  expected and worst-case time separately when they differ, and auxiliary space (the input is
  not counted; say so when the output or recursion stack matters).

## 6. Verification before a page counts as done

Run for every page, and for **every approach on it**, not only the recommended one.

1. **Every solution compiles.** Each `### Approach N` has a ```` ```java ```` block declaring
   `class Solution` (or the class the problem asks for, such as `class MyHashSet`), complete with
   imports. Each block is compiled on its own, so never rely on a class from another block. `problems:verify` compiles each one separately with
   `-Xlint:all -Werror`. Mark a code skeleton with `fragment="<method signature>"` on its fence so
   that it is compiled and tested too.
2. **Every solution passes the tests.** `tests/<id>.java` declares `class Tests` with a `main`
   that throws on failure and prints `PASS n cases`. It may declare helper types the judge
   provides (`ListNode`, `TreeNode`). It must cover:
   - the examples in section 1 and every dry-run input in section 4;
   - every edge case listed in section 3 and traced in section 7;
   - the extremes of the stated constraints (largest n, value limits, overflow boundaries);
   - where feasible, random inputs checked against an independent brute force;
   - a guard that rejects an invalid test case (for example, an input with two answers when the
     problem promises one).
3. **Dry runs match the code.** Run each approach on its dry-run input and compare the actual
   result, and the intermediate states you can observe, with the table on the page.
4. **Complexity matches the code.** Check each claim against the loops and data structures
   actually written: a sort inside a loop, a `contains` on a list, or string concatenation in a
   loop changes the bound.
5. **Claimed bugs are real.** If the page says a mistake produces a particular wrong output, make
   that change once and confirm the output.
6. **The page can be run in the browser** (see "Run panel" below): it has samples in
   `run-samples.json`, and `npm run problems:runner` passes.
7. `npm run problems:check` and `npm run build` pass.

### Write-and-check panel (every problem page)

Every problem page, with or without a walkthrough, has a Java editor and a **Check** button that
compiles the reader's code with javac and runs it on a real JVM in the browser (CheerpJ), once
per test:

- CSES: official CSES test data, imported by `npm run tests:cses` into `public/tests/cses/`
  (up to 12 of each problem's smallest tests; statements are read for problems that accept any
  valid answer, where a differing output is marked "check by hand", and for interactive ones).
- NeetCode: LeetCode's statement examples (its judge tests are private), imported by
  `npm run tests:leetcode` into `public/tests/leetcode/`, with LeetCode's Java starter code and
  method signature, from which `src/runner/java/leetcode-harness.ts` builds the harness.

### Run panel

Every walkthrough page lets the reader run each solution on the page in the browser, pick a
sample, edit the input and run again. The reader can also edit the solution itself: edited
code is compiled in the browser together with the page's generated harness
(`src/runner/generated/java-harness.json`, written by `npm run problems:runner`), so a
LeetCode-style `Solution` still receives the sample input and its answer is judged. A page cannot be done without it:
`src/test/java-runner.test.ts` fails for a page that has no entry in `run-samples.json`, and for
a page whose Java changed after the last `npm run problems:runner`.

For a new page, add an entry to `src/content/problem-pages/run-samples.json`:

```json
"nc-two-sum": {
  "check": "unordered",
  "samples": [
    { "label": "Example 1", "input": "nums = [5, 1, 8, 3]\ntarget = 11\n", "output": "[2, 3]\n" }
  ]
}
```

- **samples**: the examples from section 1, as the reader would type them. LeetCode problems
  take one value per parameter (`name = value`, JSON-like: `[1, 2]`, `"text"`, `'c'`, `true`).
  Design problems (a class such as `MinStack`) take LeetCode's two lines: the operations list,
  then the arguments list; the output is the list of results (`[null, null, -3]`). CSES problems
  take standard input exactly as the judge sends it.
- **output**: what a correct program prints. Return values print LeetCode style (`[2, 3]`,
  `"abc"`, `2.5`, `true`). A void method prints the array it changed (`nums = [0, 1, 2]`).
- **check** (default `exact`): `unordered` when the answer may come in any order,
  `unordered-nested` when the inner lists may too (3Sum, Group Anagrams), `first-line` when only
  the first line is the answer. CSES problems with several correct answers use a checker in
  `src/runner/checkers.ts` (`permutations`, `two-sets`); write one for each new such problem.
- **show**: `arg:<name>` prints a parameter after the call instead of the return value (the
  default for void methods is the first array parameter); `k-prefix:<name>` prints `k` and the
  first k elements (Remove Element).
- **method** names the method to call when `class Solution` has several public ones.

Inputs that only the build uses go in a separate file, `run-inputs/<problem-id>.json`, because the
app loads `run-samples.json` in the browser (a test keeps them apart):

- **extraInputs** (optional): more inputs used only for the JVM comparison, such as the largest
  input or an overflow boundary. Every program runs them, slow ones too.
- **largeInputs** (optional): like `extraInputs`, but skipped for a program whose code title
  contains `(only for small …)`. Use them for inputs a naive approach could not finish.

Special cases:

- A problem that needs judge-provided types (`GuessGame`, `MountainArray`, `ListNode` when it
  is not a plain parameter) or a special call gets `run/<id>.java`, with a `class Harness` whose
  `static void run(java.util.List<Object> in)` reads the values with `runner.In` and prints.
  Start its second line with `// Input: <example>.`, which becomes the panel's input hint.
- An **interactive CSES problem** also gets `run/<id>.java`. Next to `Harness` it has a
  `class Judge` with static `in` and `out` streams that answers the program's questions while it
  runs and enforces the limits. The build renames the page's `Main` to `Program` and points
  `System.in`/`System.out` at the judge (`judgedProgram`, also applied to edited code). The
  sample input is what the judge hides, and `check` is `"first-line"`. See
  `run/cses-hidden-integer.java`.

Then run `npm run problems:runner`. It compiles the programs with TeaVM into
`src/runner/generated/<category>.js`, one bundle per problem category, and fails unless every
program prints exactly what the real JVM prints on every sample and extra input (lists compare in
any order where `check` allows it). It rebuilds only the bundles whose code changed. Parameter
types it does not support yet (for example `ListNode`, `TreeNode`) are reported by name: add the
conversion to `tools/java-runner/src/main/java/runner/In.java` and `CONVERT` in
`scripts/build-java-runner.mjs`, or write a harness. Commit the generated files with the page.

## 7. CSES problems

CSES problems are judged as whole programs, not as a method, so their pages differ in four ways.

- **Code.** Every approach is a complete `public class Main` with a `main` method that reads standard
  input and writes standard output. Use fast I/O: `BufferedReader` (with `StringTokenizer` or
  `DataInputStream` for large inputs) and a `PrintWriter` or one `StringBuilder` for output, flushed
  once. Say on the page why: `Scanner` and printing value by value are too slow at 10^5–10^6 tokens.
- **Interview framing.** The interview script treats the problem as if an interviewer had posed it.
  Clarifying questions cover input format, output format (spaces, newlines, "NO SOLUTION"-style
  answers) and the stated limits, and the constraints table names the time limit (usually 1 s).
- **Frontmatter.** `source: cses`, `difficulty` is your judgement (`easy`, `medium` or `hard`; the
  problem list has no official difficulty), and `patterns` starts with the problem's `primaryPattern`.
- **Tests.** `tests/<id>.java` declares `class Tests` with a helper that runs the program on a given
  input and captures what it prints:

  ```java
  static String run(String input) throws Exception {
      InputStream oldIn = System.in;
      PrintStream oldOut = System.out;
      ByteArrayOutputStream buf = new ByteArrayOutputStream();
      try {
          System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
          System.setOut(new PrintStream(buf, true, "US-ASCII"));
          Main.main(new String[0]);
      } finally {
          System.setIn(oldIn);
          System.setOut(oldOut);
      }
      return buf.toString("US-ASCII");
  }
  ```

  Compare outputs token by token, so trailing spaces and newlines do not matter. When several outputs
  are correct (any valid permutation, any valid split), write a checker that validates the output
  instead of comparing it with one expected answer. Include a case at the largest input size, and
  keep each program's run at that size well under the time limit.

## 8. Batches

Work in `listOrder` order, one category at a time, about ten pages per batch. After each batch:
add the batch to `run-samples.json`, run `npm run problems:verify`, `npm run problems:runner`,
`npm run problems:check` and the build, commit with a message naming the batch, and update `PROGRESS.md`
(ids done, next batch). Never commit a placeholder page or a page whose Java has not been run.
