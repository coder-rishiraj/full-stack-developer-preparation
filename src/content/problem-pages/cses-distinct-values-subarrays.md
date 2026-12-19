---
problemId: cses-distinct-values-subarrays
title: Distinct Values Subarrays
source: cses
sourceUrl: https://cses.fi/problemset/task/3420
difficulty: medium
patterns: [sorting-searching, sliding-window, two-pointers, hashing, counting]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-hashing, a2-frequency-counting, a14-deriving-optimization, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get an array of n positive integers. Count its subarrays (blocks of one or more consecutive elements) in which every value is different, that is, no value appears twice. Print that count. The program reads standard input and writes standard output.

A picture to keep in mind: a shelf of jars, each with a label. You may take any block of neighbouring jars, and a block is "good" if no two jars in it carry the same label. How many good blocks are there?

**Example 1**

- Input: `6` on the first line, `3 5 5 8 3 2` on the second
- Output: `13`
- Why: the 6 single elements are all good. Of the pairs, `3 5`, `5 8`, `8 3` and `3 2` are good, but `5 5` is not: 4 more. Of the triples, `5 8 3` and `8 3 2` are good: 2 more. `5 8 3 2` is the only good block of four. Every longer block contains `5 5` or both `3`s. Total 6 + 4 + 2 + 1 = 13.

**Example 2**

- Input: `3` / `4 4 4`
- Output: `3`
- Why: only the three single elements; every longer block repeats the 4.

**Example 3**

- Input: `4` / `1 2 3 4`
- Output: `10`
- Why: every one of the 4 · 5 / 2 = 10 blocks is good. With all values different, every block counts, which is the largest possible answer.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for every value x_i.
- The first line holds n, the second line the n values.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. The count can be computed without listing the good blocks one by one, and there can be about 2 · 10^10 of them, so listing them is not an option. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the slowest program you are sure is correct, and estimate its running time at n = 2 · 10^5 with all values different.
3. Work out the largest possible answer before choosing a type for it.
4. Improve one step at a time, and for each version say what it no longer recomputes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Group the good blocks by where they end. Fix an end position r. If the block from l to r is good, is the block from l + 1 to r good? So what shape does the set of good starting positions for this r have?

> [!HINT] Hint 2: the kind of tool you need
> For each end r, the good starts form one unbroken range that finishes at r, and its left boundary never moves backwards as r grows. Keep two markers for the longest good block ending at r and move both only forward; the number of good blocks ending at r is the length of that block.

> [!HINT] Hint 3: almost the whole plan
> Keep `left` and a map from value to the last index where it appeared. For each `r`: if the value was last seen at an index `p ≥ left`, set `left = p + 1`; store `r` as its last index; add `r − left + 1` to the answer. The answer can reach 20,000,100,000, so it does not fit in a 32-bit integer.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 13, 3 and 10 on the three examples
- [ ] I can explain why each good block is counted exactly once
- [ ] I know the largest possible answer and chose a type that holds it
- [ ] I know what my program does with a value whose earlier copy is no longer in the current block

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. The questions are about what counts as a subarray, how duplicates are judged, and how big the answer gets.

**Me:** I count pairs of positions l ≤ r such that x_l, …, x_r are pairwise different, and print the count. Subarray means contiguous and non-empty?

**Interviewer:** Yes.

**Me:** Two blocks with the same contents at different positions count twice? Say the array is `7 7`: the two single `7`s are two subarrays.

**Interviewer:** Yes, they are different positions, so 2.

**Me:** Values go up to 10^9, so no array indexed by value: I'll use a hash map, or rename values by sorting. How big is the answer? At most every subarray counts: n(n + 1)/2. For n = 2 · 10^5 that's 2 · 10^5 · 200,001 / 2 = 20,000,100,000, about 9.3 times `Integer.MAX_VALUE`. So the count is a `long` in Java. In JavaScript a `Number` holds every integer up to 2^53 − 1, about 9 · 10^15, exactly, so a plain `Number` is fine there, as long as I don't use bitwise operators on it.

**Interviewer:** Good. Output?

**Me:** One integer and a newline. Let me do Example 1 by hand, grouping by the end position: ending at index 0 (0-based): `3`, 1 block. Ending at 1: `5`, `3 5`, 2 blocks. Ending at 2: only `5`, because `5 5` repeats: 1. Ending at 3: `8`, `5 8`, 2. Ending at 4: `3`, `8 3`, `5 8 3`; the next one back, `5 5 8 3`, repeats: 3. Ending at 5: `2`, `3 2`, `8 3 2`, `5 8 3 2`: 4. Total 1 + 2 + 1 + 2 + 3 + 4 = 13.

```text
index:    0   1   2   3   4   5
value:    3   5   5   8   3   2
         [-]                     ends at 0: [0..0]
         [-----]                 ends at 1: [0..1] [1..1]
                 [-]             ends at 2: only [2..2]
                 [-----]         ends at 3: [2..3] [3..3]
                 [---------]     ends at 4: [2..4] [3..4] [4..4]
                 [-------------] ends at 5: [2..5] [3..5] [4..5] [5..5]
```

**Me:** Each bracket is the longest good block ending at that position, and the blocks ending there are its suffixes. That's what I'll build on. With n up to 2 · 10^5 and 1 s, I need O(n) or O(n log n), and fast input with a `BufferedReader`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are up to 2 · 10^10 subarrays: I must count them without visiting them one by one. Aim for O(n) or O(n log n). |
| 1 ≤ x_i ≤ 10^9 | Values fit in an `int`, but no array indexed by value (10^9 slots): use a hash map, or rename values by sorting. |
| Time limit 1 s, memory 512 MB | Fast input; O(n) extra memory is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subarrays are contiguous and non-empty | Each pair l ≤ r is one candidate; single elements always count. |
| Equal contents at different positions count separately | The answer counts positions, so it can reach n(n + 1)/2: `long` in Java. |
| Output is one integer | One `println`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens until it has n of them. |
| Hash codes of the values spread reasonably well | The map-based approaches are O(n) *expected*; Approach 3 removes this assumption. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- All values equal: only single elements count, so the answer is n.
- All values different: every subarray counts, n(n + 1)/2, which overflows an `int` at the upper limit.
- A value whose earlier copy is already outside the current block (the second `3` in Example 1): it must not shrink the block.
- Two values alternating, `1 2 1 2 …`: each end has exactly 2 good blocks except the first, so 2n − 1.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the array length, indices are 0-based, and **x[i]** is the value at index i. A subarray `[l, r]` is **valid** if its values are pairwise different. For each end r, **left_r** is the smallest l for which `[l, r]` is valid. **A** is the answer (the number of valid subarrays) and **d** is the number of distinct values (d ≤ n). The [[a2-sliding-window|sliding window lesson]] introduces the window technique and its counting form; this page derives it for this problem.

Two facts carry the whole page:

> [!IMPORTANT] Fact 1: validity is inherited by smaller blocks
> If `[l, r]` has no repeat, neither does any block inside it, because removing elements cannot create a duplicate. So for a fixed end r, if `[l, r]` is valid then `[l + 1, r]`, …, `[r, r]` are valid too, and the valid starts for r are exactly `left_r, left_r + 1, …, r`: **r − left_r + 1 of them**.

> [!IMPORTANT] Fact 2: the left boundary never moves backwards
> left_(r+1) ≥ left_r: if `[l, r + 1]` is valid, then so is the smaller block `[l, r]`, so l ≥ left_r. The smallest valid start for the next end is never to the left of the current one.

### Alternative: every subarray, checked from scratch

Far too slow beyond a few hundred elements (27 s in Java at n = 2,000 with all values different), so it is not a numbered approach. It is the definition, and the reference the faster versions are tested against.

#### What I say out loud

> "Choose a start, choose an end, put the block's values into a set, and check whether the set has as many values as the block has elements. That's n(n + 1)/2 blocks, each costing up to n insertions: O(n³), about 1.3 · 10^15 operations at the limit."

#### Intuition

A block has no repeat exactly when the number of distinct values in it equals its length.

#### Algorithm

1. `count = 0` (a `long`).
2. For each l, for each r ≥ l: put `x[l..r]` into a new set; if its size is `r − l + 1`, `count++`.
3. Print `count`.

#### Why it is correct

- **It counts only valid blocks:** a set ignores duplicates, so its size equals the block's length only if all values are different.
- **It misses none and counts none twice:** the two loops visit every pair l ≤ r exactly once.

#### Dry run

Input `6` / `3 5 5 8 3 2`. Each row is one start l; the sets are rebuilt for every end.

| l | Blocks starting at l (marked ✓ if valid) | Valid | count after |
|---|---|---|---|
| 0 | `3` ✓, `3 5` ✓, `3 5 5`, `3 5 5 8`, … (all longer ones contain `5 5`) | 2 | 2 |
| 1 | `5` ✓, `5 5`, … | 1 | 3 |
| 2 | `5` ✓, `5 8` ✓, `5 8 3` ✓, `5 8 3 2` ✓ | 4 | 7 |
| 3 | `8` ✓, `8 3` ✓, `8 3 2` ✓ | 3 | 10 |
| 4 | `3` ✓, `3 2` ✓ | 2 | 12 |
| 5 | `2` ✓ | 1 | 13 |

Prints `13`.

#### Java code

```java title="Alternative: every subarray from scratch (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = readNumbers(in, n);
        System.out.println(countByCheckingEverySubarray(x));
    }

    /** Looks at every subarray x[l..r] and checks it from scratch for a repeated value. */
    static long countByCheckingEverySubarray(int[] x) {
        long count = 0;                                   // up to n(n+1)/2: needs long
        for (int l = 0; l < x.length; l++) {
            for (int r = l; r < x.length; r++) {
                HashSet<Integer> values = new HashSet<>();
                for (int k = l; k <= r; k++) {
                    values.add(x[k]);
                }
                if (values.size() == r - l + 1) {         // no value was added twice
                    count++;
                }
            }
        }
        return count;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Alternative: every subarray from scratch (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Looks at every subarray x[l..r] and checks it from scratch for a repeated value. */
function countByCheckingEverySubarray(x) {
  let count = 0;                                  // at most n(n+1)/2 < 2^53: exact in a Number
  for (let l = 0; l < x.length; l++) {
    for (let r = l; r < x.length; r++) {
      const values = new Set();
      for (let k = l; k <= r; k++) values.add(x[k]);
      if (values.size === r - l + 1) count++;     // no value was added twice
    }
  }
  return count;
}

const n = nextInt();
const x = new Int32Array(n);
for (let i = 0; i < n; i++) x[i] = nextInt();
process.stdout.write(countByCheckingEverySubarray(x) + '\n');
```

#### Time complexity

**O(n³) expected.**

- The two outer loops visit n(n + 1)/2 blocks.
- The block `[l, r]` costs r − l + 1 set insertions, each O(1) expected if hash codes spread well.
- Summed over all blocks: n(n + 1)(n + 2)/6 insertions, about 1.3 · 10^15 at n = 2 · 10^5.

Measured on my machine with all values different: 0.69 s (Java) and 0.86 s (Node.js) at n = 500, 27 s and 52 s at n = 2,000.

#### Space complexity

**O(n)** beyond the input: one set of at most n values at a time.

#### The bridge to the next approach

> "For a fixed start, the block `[l, r + 1]` is `[l, r]` plus one element, and once a block has a repeat, every longer block with the same start has it too. So per start I can grow one set and stop at the first repeat. Every block I pass on the way is valid, so the count for start l is just how far I got."

### Alternative: every start, extended until a repeat

Still too slow for the largest tests when the valid blocks are long (4.9 s at n = 20,000 with all values different), so not a numbered approach; but it is where most candidates first see that the count can be added in bulk.

#### What I say out loud

> "For each start l, I add elements to a set until the next one is already there. If I got to index `end` (exclusive), the blocks `[l, l]` through `[l, end − 1]` are all valid and nothing further is, so I add `end − l` at once. That's one set operation per valid block plus one per start: fast when blocks are short, but with all values different it's n²/2 operations."

#### Intuition

Fact 1, read with a fixed start instead of a fixed end: the valid blocks starting at l are `[l, l], [l, l + 1], …, [l, f(l)]`, where f(l) is the last index before the first repeat. Count them as one number, `f(l) − l + 1`.

```text
index:    0   1   2   3   4   5
value:    3   5   5   8   3   2
         [-----]                 start 0: 3 5, then 5 repeats -> 2
             [-]                 start 1: 5, then 5 repeats -> 1
                 [-------------] start 2: 5 8 3 2, reaches the end -> 4
                     [---------] start 3 -> 3
                         [-----] start 4 -> 2
                             [-] start 5 -> 1
```

#### Algorithm

1. `count = 0`.
2. For each l: new set; `end = l`; while `end < n` and `x[end]` is not in the set, add it and `end++`; then `count += end − l`.
3. Print `count`.

#### Why it is correct

- For a fixed l, the loop stops at the first index whose value already occurs in `x[l..end − 1]`. The blocks ending before it are valid (the set never rejected an element), and every block ending at or after it contains the repeat.
- So exactly `end − l` valid blocks start at l, and summing over all starts counts every valid block once, by its start.

#### Dry run

Input `6` / `3 5 5 8 3 2`.

| l | Elements added before the first repeat | Stopped by | end − l | count |
|---|---|---|---|---|
| 0 | 3 5 | 5 (index 2) | 2 | 2 |
| 1 | 5 | 5 (index 2) | 1 | 3 |
| 2 | 5 8 3 2 | end of array | 4 | 7 |
| 3 | 8 3 2 | end of array | 3 | 10 |
| 4 | 3 2 | end of array | 2 | 12 |
| 5 | 2 | end of array | 1 | 13 |

Prints `13`.

#### Java code

```java title="Alternative: every start, extended until a repeat (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = readNumbers(in, n);
        System.out.println(countByExtendingEachStart(x));
    }

    /** For every start l, extends the end until a value repeats; each step is one valid subarray. */
    static long countByExtendingEachStart(int[] x) {
        int n = x.length;
        long count = 0;
        for (int l = 0; l < n; l++) {
            HashSet<Integer> values = new HashSet<>();    // values of x[l..end-1]
            int end = l;
            while (end < n && values.add(x[end])) {       // add() returns false on a repeat
                end++;
            }
            count += end - l;                             // x[l..l], x[l..l+1], ..., x[l..end-1]
        }
        return count;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Alternative: every start, extended until a repeat (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** For every start l, extends the end until a value repeats; each step is one valid subarray. */
function countByExtendingEachStart(x) {
  const n = x.length;
  let count = 0;
  for (let l = 0; l < n; l++) {
    const values = new Set();                     // values of x[l..end-1]
    let end = l;
    while (end < n && !values.has(x[end])) {
      values.add(x[end]);
      end++;
    }
    count += end - l;                             // x[l..l], ..., x[l..end-1]
  }
  return count;
}

const n = nextInt();
const x = new Int32Array(n);
for (let i = 0; i < n; i++) x[i] = nextInt();
process.stdout.write(countByExtendingEachStart(x) + '\n');
```

#### Time complexity

**O(n + A) expected, which is O(n²) in the worst case.**

- For start l, the inner loop makes `end − l` successful insertions plus at most one failed one.
- The successful insertions over all starts add up to exactly the answer A, so the total is A + n set operations, each O(1) expected.
- A can be n(n + 1)/2 (all values different), so the worst case is about 2 · 10^10 operations.

Measured with all values different: 0.31 s (Java) and 0.24 s (Node.js) at n = 2,000, 4.9 s and 17.8 s at n = 20,000.

#### Space complexity

**O(n)**: one set of at most n values at a time.

#### The bridge to the next approach

> "In the table, starts 2, 3, 4 and 5 all replay the same tail `8 3 2`. Instead of fixing the start and searching for the end, I'll fix the end and maintain the start. Fact 2 says the leftmost valid start never moves backwards as the end moves right, so one window `[left, right]` whose ends only move forward can track left_r for every r. Then I add `right − left + 1` per step: all the valid blocks ending at `right`, in one addition."

### Approach 1: Sliding window with a set, counting the blocks that end at each position

#### What I say out loud

> "I keep a window `[left, right]` with no repeats and a set of its values. For each new `right`, while its value is already in the set, I remove `x[left]` and move `left` forward. Then I add `x[right]`. Now the window is the longest valid block ending at `right`, and its suffixes are exactly the valid blocks ending at `right`, so I add its length, `right − left + 1`, to the count. Each element enters and leaves the set at most once: O(n) expected."

#### Intuition

This is the variable-size **sliding window**, also called **two pointers**, used for counting. The window is the bracket in the diagram from section 3. Every valid block ending at `right` is a suffix of the window, so the window's length counts them:

```text
index:    0   1   2   3   4   5
value:    3   5   5   8   3   2
                 [-------------] the longest valid window ending at 5
                     [---------] drop one from the left: still valid
                         [-----] and again
                             [-] down to one element
4 subarrays end at index 5 = right - left + 1 = 5 - 2 + 1
             [-----------------] one more to the left contains 5 twice: invalid
```

**Why every valid block is counted exactly once.** Sort the valid blocks into groups by their right end. The block `[l, r]` belongs to the group of r and to no other. At step `right = r`, the program adds `r − left_r + 1`, which by Fact 1 is exactly the size of that group. Summing the group sizes over all r counts every valid block once:

```mermaid title="Each valid block is counted at the step of its right end"
flowchart LR
    B["a valid block [l, r]"] --> E["its right end is r"]
    E --> S["at step right = r, the window is [left_r, r]"]
    S --> I["l is in left_r..r, because [l, r] is valid (Fact 1)"]
    I --> C["it is one of the r - left_r + 1 blocks added at this step"]
    C --> O["no other step adds it: other steps add blocks with other right ends"]
```

#### Algorithm

1. Empty set `inWindow`, `left = 0`, `count = 0` (a `long`).
2. For `right` from 0 to n − 1:
   - while `x[right]` is in `inWindow`: remove `x[left]`, `left++`;
   - add `x[right]`;
   - `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

- **Invariant:** after step `right`, `inWindow` holds exactly the values of `x[left..right]`, they are all different, and `left` is left_r for r = `right`, the smallest valid start for this end.
- **It holds after each step:** before the step, `[left, right − 1]` was the longest valid block ending at `right − 1`. Any valid block ending at `right` starts at or after `left` (Fact 2). The loop removes elements from the left until `x[right]`'s earlier copy, the only possible clash, is gone, and stops there; one step less would leave both copies in. So the new `left` is left_r for r = `right`.
- **The count:** by Fact 1 the valid blocks ending at `right` are the `right − left + 1` suffixes of the window, and summing over all `right` counts each valid block once, at the step of its right end (diagram above).

#### Dry run

Input `6` / `3 5 5 8 3 2`.

| right | Value | Removed from the left | left after | Window | Added (right − left + 1) | count |
|---|---|---|---|---|---|---|
| 0 | 3 | | 0 | 3 | 1 | 1 |
| 1 | 5 | | 0 | 3 5 | 2 | 3 |
| 2 | 5 | 3, 5 | 2 | 5 | 1 | 4 |
| 3 | 8 | | 2 | 5 8 | 2 | 6 |
| 4 | 3 | | 2 | 5 8 3 | 3 | 9 |
| 5 | 2 | | 2 | 5 8 3 2 | 4 | 13 |

At `right = 4` the value 3 is not in the set: its copy at index 0 left at step 2. Prints `13`. The "Added" column is the same as in the hand count of section 3, end by end.

#### Java code

```java title="Approach 1: sliding window with a set, counting per right end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = readNumbers(in, n);
        System.out.println(countWithWindowSet(x));
    }

    /** For each right end, the window [left, right] is the longest one without a repeat. */
    static long countWithWindowSet(int[] x) {
        HashSet<Integer> inWindow = new HashSet<>(2 * x.length);
        int left = 0;
        long count = 0;
        for (int right = 0; right < x.length; right++) {
            while (inWindow.contains(x[right])) {         // the earlier copy must leave first
                inWindow.remove(x[left]);
                left++;
            }
            inWindow.add(x[right]);
            count += right - left + 1;                    // starts left, left+1, ..., right all work
        }
        return count;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 1: sliding window with a set, counting per right end (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** For each right end, the window [left, right] is the longest one without a repeat. */
function countWithWindowSet(x) {
  const inWindow = new Set();
  let left = 0;
  let count = 0;                                  // at most about 2 * 10^10: exact in a Number
  for (let right = 0; right < x.length; right++) {
    while (inWindow.has(x[right])) {              // the earlier copy must leave first
      inWindow.delete(x[left]);
      left++;
    }
    inWindow.add(x[right]);
    count += right - left + 1;                    // starts left..right all work
  }
  return count;
}

const n = nextInt();
const x = new Int32Array(n);
for (let i = 0; i < n; i++) x[i] = nextInt();
process.stdout.write(countWithWindowSet(x) + '\n');
```

#### Time complexity

**O(n) expected.** Count the work over the whole run (amortised analysis), not per step:

- `right` takes n values: n insertions and n additions to `count`.
- Each pass of the `while` body removes one element and moves `left` forward by one; `left` never decreases and never exceeds n, so the body runs at most n times in total.
- Each `while` test is either followed by a body pass (at most n) or is the last test of its step (exactly n): at most 2n membership tests.
- Total: at most 4n set operations, O(1) each on average if hash codes spread well.

Measured on my machine at n = 2 · 10^5: 0.12 to 0.20 s in Java including JVM start-up, 0.06 to 0.09 s in Node.js, 0.39 s in Java on an input built so that all values crowd into about a hundred `HashMap` buckets.

#### Space complexity

**O(n)** at most: the set holds the values of the current window.

#### The bridge to the next approach

> "At step 2 the loop removed `3` and then `5`, one by one, only to learn where the earlier `5` was. If I remember the last index of every value, the new `left` is just that index plus one, in one move. I have to be careful with copies that already left the window: those must not pull `left` back."

### Approach 2: Last-seen positions, so the left end jumps (recommended)

#### What I say out loud

> "Same count, but I keep a map from each value to the last index where I saw it. When `x[right]` arrives, if its last index `p` is inside the window, `p ≥ left`, the window must start at `p + 1`. If `p < left`, that copy is already gone and I leave `left` alone. Then I store `right` as its last index and add `right − left + 1`. One lookup and one update per element: O(n) expected, and the count is a `long`."

#### Intuition

The only clash a new element can cause is with its own latest copy. Knowing where that copy is gives the new `left` directly. The map also remembers values that left the window long ago, so the "inside the window" check is essential.

```text
index:    0   1   2   3   4   5
value:    3   5   5   8   3   2
         [-----]                 right = 1: window 0..1
value 5 arrives at index 2; its last copy is at index 1, inside the window
                 [-]             right = 2: left jumps to 1 + 1 = 2
```

```text
index:    0   1   2   3   4   5
value:    3   5   5   8   3   2
                 [-----]         right = 3: window 2..3
value 3 arrives at index 4; its last copy is at index 0, already outside
                 [---------]     right = 4: left stays 2, adds 3 subarrays
```

```mermaid title="One step: move left if needed, then count the blocks ending here"
flowchart TD
    A["v = x[right]"] --> B{"v seen before, at index p?"}
    B -- "no" --> E["lastSeen[v] = right"]
    B -- "yes" --> C{"p >= left?"}
    C -- "yes: copy inside the window" --> D["left = p + 1"]
    C -- "no: copy already left" --> E
    D --> E
    E --> F["count += right - left + 1"]
```

#### Algorithm

1. Empty map `lastSeen`, `left = 0`, `count = 0` (a `long`).
2. For `right` from 0 to n − 1:
   - `p = lastSeen.get(x[right])`; if it exists and `p ≥ left`, `left = p + 1`;
   - `lastSeen.put(x[right], right)`;
   - `count += right − left + 1`.
3. Print `count`.

#### Why it is correct

- **Invariant:** after step `right`, `left` is left_r for r = `right`, and `lastSeen[v]` is the last index of v among `x[0..right]`.
- **The jump is exact:** `[left, right − 1]` had no repeat. The new element can only clash with an earlier copy of itself inside the window, and if there is one, the latest copy p is the one closest to `right`, so p ≥ left and the window must start at p + 1, which removes every copy at once. If p < left, all copies are outside and nothing changes.
- **`left` never moves backwards:** the update only happens when `p + 1 > left`. Moving it back would readmit an element that clashes with something still in the window (Fact 2).
- **The count** is the same sum as in Approach 1, since the window after each step is the same.

#### Dry run

Input `6` / `3 5 5 8 3 2`.

| right | Value | Last seen before (p) | Action | left | Added | count | lastSeen after (value: index) |
|---|---|---|---|---|---|---|---|
| 0 | 3 | none | | 0 | 1 | 1 | 3: 0 |
| 1 | 5 | none | | 0 | 2 | 3 | 3: 0, 5: 1 |
| 2 | 5 | 1 | 1 ≥ 0: jump | 2 | 1 | 4 | 3: 0, 5: 2 |
| 3 | 8 | none | | 2 | 2 | 6 | 3: 0, 5: 2, 8: 3 |
| 4 | 3 | 0 | 0 < 2: stale, ignore | 2 | 3 | 9 | 3: 4, 5: 2, 8: 3 |
| 5 | 2 | none | | 2 | 4 | 13 | 2: 5, 3: 4, 5: 2, 8: 3 |

Prints `13`; the `left` column matches Approach 1.

#### Java code

```java title="Approach 2: last-seen positions, counting per right end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = readNumbers(in, n);
        System.out.println(countWithLastSeen(x));
    }

    /** The same count, with the left end jumping past the previous copy of x[right]. */
    static long countWithLastSeen(int[] x) {
        HashMap<Integer, Integer> lastSeen = new HashMap<>(2 * x.length);   // value -> last index
        int left = 0;
        long count = 0;
        for (int right = 0; right < x.length; right++) {
            Integer previous = lastSeen.get(x[right]);
            if (previous != null && previous >= left) {
                left = previous + 1;                      // never move left backwards
            }
            lastSeen.put(x[right], right);
            count += right - left + 1;
        }
        return count;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 2: last-seen positions, counting per right end (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** The same count, with the left end jumping past the previous copy of x[right]. */
function countWithLastSeen(x) {
  const lastSeen = new Map();                     // value -> last index
  let left = 0;
  let count = 0;                                  // at most about 2 * 10^10: exact in a Number
  for (let right = 0; right < x.length; right++) {
    const previous = lastSeen.get(x[right]);
    if (previous !== undefined && previous >= left) left = previous + 1;
    lastSeen.set(x[right], right);
    count += right - left + 1;
  }
  return count;
}

const n = nextInt();
const x = new Int32Array(n);
for (let i = 0; i < n; i++) x[i] = nextInt();
process.stdout.write(countWithLastSeen(x) + '\n');
```

> [!NOTE] Is a JavaScript `Number` big enough for the count?
> A `Number` is a 64-bit floating-point value. It represents every integer from −(2^53 − 1) to 2^53 − 1 (about 9 · 10^15) exactly, and adding two such integers gives the exact result as long as the sum stays in that range. The count here never exceeds n(n + 1)/2 = 20,000,100,000 ≈ 2 · 10^10, far below 2^53, so plain `+=` is exact and `BigInt` would only slow the loop down. What does break it is any bitwise operator: `count = (count + add) | 0` squeezes the value into 32 bits and prints `-1474736480` for 2 · 10^5 distinct values (I ran it), the same wrong value a Java `int` gives.

#### Time complexity

**O(n) expected.**

- Reading the input: O(n).
- n steps, each with one `get`, one `put`, a comparison and an addition: 2n map operations, O(1) each on average if hash codes spread well.
- No inner loop: `left` moves by jumps of O(1) cost.

When many values share a bucket, current Java turns the bucket into a balanced tree, which keeps a lookup at about O(log n) for `Integer` keys; that is implementation behaviour, not an API guarantee. Measured on my machine at n = 2 · 10^5: 0.14 to 0.23 s in Java including JVM start-up, 0.06 to 0.10 s in Node.js, and 0.39 s in Java on the bucket-crowding input.

**Lower bound:** in the worst case a correct algorithm must look at essentially every value. With all values different the answer is n(n + 1)/2; changing any one value into a copy of its neighbour lowers it, so a program that skipped a value could not tell the two inputs apart. That is an Ω(n) worst-case lower bound, and this approach meets it in expectation.

#### Space complexity

**O(d)**, at most O(n): the map keeps every distinct value seen, including those that left the window. The Java map is pre-sized to 2n entries so it never resizes.

#### The bridge to the next approach

> "The bound is still 'expected': the values are the hash keys and the input picks them. To remove hashing, I rename the values to 0..d − 1 by sorting a copy, since only equality matters. Then `lastSeen` is an `int` array. Sorting costs O(n log n), but with no assumption about the input."

### Approach 3: Renamed values and an int array (coordinate compression)

#### What I say out loud

> "Sort a copy, drop duplicates, and replace each value by its position in that list. Equal values get equal names and different values get different names, so validity doesn't change. Now `lastSeen` is an array of size d filled with −1, and the loop is the same as Approach 2. O(n log n) worst case, no hashing."

#### Intuition

**Coordinate compression**: the values are only compared for equality, so their size does not matter, only which ones are equal. Renaming them to small integers makes them usable as array indices.

```text
values:              3   5   5   8   3   2
sorted, distinct:    2   3   5   8
                     0   1   2   3       <- new name = position in this list
renamed values:      1   2   2   3   1   0
```

#### Algorithm

1. `sorted` = sorted copy of x with duplicates removed (d values).
2. `lastSeen` = `int` array of size d filled with −1; `left = 0`, `count = 0`.
3. For each `right`: `id` = position of `x[right]` in `sorted` (binary search); if `lastSeen[id] ≥ left`, `left = lastSeen[id] + 1`; `lastSeen[id] = right`; `count += right − left + 1`.
4. Print `count`.

An unseen value has `lastSeen = −1`, and `−1 ≥ left` is never true, so it needs no special case.

#### Why it is correct

- **Renaming keeps every block's validity:** two positions get the same name exactly when they hold the same value, because the name is the value's position in a list without duplicates.
- **The loop is Approach 2's loop** with an array in place of the map, so its invariant and counting argument carry over unchanged.

#### Dry run

Input `6` / `3 5 5 8 3 2`; sorted distinct values `2 3 5 8`, so the names are 3 → 1, 5 → 2, 8 → 3, 2 → 0.

| right | Value | id | lastSeen[id] before | left | count | lastSeen after |
|---|---|---|---|---|---|---|
| 0 | 3 | 1 | −1 | 0 | 1 | [−1, 0, −1, −1] |
| 1 | 5 | 2 | −1 | 0 | 3 | [−1, 0, 1, −1] |
| 2 | 5 | 2 | 1 | 2 | 4 | [−1, 0, 2, −1] |
| 3 | 8 | 3 | −1 | 2 | 6 | [−1, 0, 2, 3] |
| 4 | 3 | 1 | 0 | 2 | 9 | [−1, 4, 2, 3] |
| 5 | 2 | 0 | −1 | 2 | 13 | [5, 4, 2, 3] |

Prints `13`.

#### Java code

```java title="Approach 3: renamed values and an int array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = readNumbers(in, n);
        System.out.println(countWithCompressedValues(x));
    }

    /** Last-seen jumping with values renamed 0..d-1, so an int array replaces the map. */
    static long countWithCompressedValues(int[] x) {
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int distinct = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[distinct++] = sorted[i];           // one copy of each value, increasing
            }
        }
        int[] lastSeen = new int[distinct];               // rank -> last index, -1 = not seen yet
        Arrays.fill(lastSeen, -1);
        int left = 0;
        long count = 0;
        for (int right = 0; right < x.length; right++) {
            int id = Arrays.binarySearch(sorted, 0, distinct, x[right]);
            if (lastSeen[id] >= left) {
                left = lastSeen[id] + 1;
            }
            lastSeen[id] = right;
            count += right - left + 1;
        }
        return count;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 3: renamed values and a typed array (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Last-seen jumping with values renamed 0..d-1, so a typed array replaces the map. */
function countWithCompressedValues(x) {
  const sorted = Int32Array.from(x).sort();       // typed arrays sort numerically
  let distinct = 0;
  for (let i = 0; i < sorted.length; i++) {
    if (i === 0 || sorted[i] !== sorted[i - 1]) sorted[distinct++] = sorted[i];
  }
  const lastSeen = new Int32Array(distinct).fill(-1);   // rank -> last index, -1 = unseen
  let left = 0;
  let count = 0;
  for (let right = 0; right < x.length; right++) {
    let lo = 0;
    let hi = distinct - 1;
    while (lo < hi) {                             // binary search for the rank of x[right]
      const mid = (lo + hi) >> 1;
      if (sorted[mid] < x[right]) lo = mid + 1;
      else hi = mid;
    }
    if (lastSeen[lo] >= left) left = lastSeen[lo] + 1;
    lastSeen[lo] = right;
    count += right - left + 1;
  }
  return count;
}

const n = nextInt();
const x = new Int32Array(n);
for (let i = 0; i < n; i++) x[i] = nextInt();
process.stdout.write(countWithCompressedValues(x) + '\n');
```

`Int32Array.prototype.sort` compares numerically; a plain array's default `sort` would compare the numbers as strings.

#### Time complexity

**O(n log n) worst case, with no assumption about the input.**

- Sorting the copy: O(n log n). For `Arrays.sort(int[])`, the JDK's implementation note (Java 14 and later) describes O(n log n) performance on all data sets.
- Removing duplicates: O(n).
- The loop: n binary searches over d ≤ n values, O(log d) each, plus O(1) array work: O(n log n).

Measured on my machine at n = 2 · 10^5: 0.15 to 0.49 s in Java including JVM start-up, 0.06 to 0.20 s in Node.js.

#### Space complexity

**O(n)**: the sorted copy and `lastSeen`, both primitive `int` arrays (about 1.6 MB at the limit).

## 5. Comparison table

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every subarray from scratch | O(n³) | O(n³): 27 s at n = 2,000 | O(n) |
| Alt. Every start, extended | O(n + A) | O(n²): 4.9 s at n = 20,000 | O(n) |
| 1. Window with a set | O(n), if hash codes spread well | O(n²) for chained buckets; about O(n log n) with current Java tree buckets (not an API guarantee) | O(n) |
| 2. Window with last-seen map | O(n), if hash codes spread well | Same as Approach 1 | O(d) |
| 3. Renamed values + array | O(n log n) | O(n log n) per the JDK implementation note | O(n), primitive arrays |

n is the array length, A the answer (up to n(n + 1)/2), d the number of distinct values.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | The definition; nothing to get wrong | Cubic | Only as the baseline and as a test oracle for tiny inputs |
| Alt. Every start | Short; shows that a whole range of blocks can be counted at once | Quadratic when blocks are long | n up to a few thousand; as a test oracle |
| 1. Set window | Easy to explain; the set only holds the window | Inner loop needs the amortised argument | As the first linear version to say out loud |
| 2. Last-seen map | One pass, no inner loop, shortest code | Expected bound only; stale copies need the `≥ left` check | The standard interview answer and a fine CSES submission |
| 3. Renamed values | Deterministic; primitive arrays | Sorting and binary searches; more code | When the input may be adversarial or hashing must be avoided |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, the last-seen map, with a `long` count. It is one loop of five lines, runs in about 0.2 s at the limit, and its correctness rests on two facts that are easy to say out loud. Say "O(n) expected" and what it assumes. Approach 1 is just as good an answer if you prefer to explain the amortised shrinking loop rather than the stale-copy check; both keep the same window.

**When another one is better:** if the interviewer wants a guarantee, or the input may be built against hash tables, Approach 3 is O(n log n) with no assumption and was about as fast in my runs.

**Is it optimal?** Ω(n) is a worst-case lower bound (argued under Approach 2), and Approach 2 matches it in expectation. Stop there: the remaining risks are the `long` count and the stale-copy check, not the algorithm.

**The 30-second spoken version:** "I group the valid subarrays by their right end. For a fixed end, the valid starts form one range ending at that end, because a block without repeats stays without repeats when you cut its front, and the range's left boundary only moves right as the end moves right. So I keep that boundary with a map of last positions: when the new value's last copy is inside the window, the window starts just after it. At each end I add the window length, which is the number of valid subarrays ending there. O(n) expected, and the sum needs a `long`: it can reach about 2 · 10^10."

## 7. Interview script: code it and test it

### What I say while coding

> "`count` is a `long`: with 2 · 10^5 distinct values it reaches 20,000,100,000. `left` and `right` stay `int`, and `right − left + 1` is computed in `int` (at most 2 · 10^5) before it is added to the `long`."

> "The check is `previous >= left`: an old copy outside the window must not move `left` back."

> "I update the map after the check and add the window length after moving `left`, when the window is valid."

> "Input through `BufferedReader` and `StringTokenizer`, one `println` at the end."

### Testing out loud

**Example 1, `3 5 5 8 3 2`:** the table above: additions 1, 2, 1, 2, 3, 4, total 13, with one jump (index 2) and one stale copy (index 4).

**All equal, `4 4 4`:** every element jumps `left` to itself; additions 1, 1, 1. Prints 3.

**All different, `1 2 3 4`:** no jumps; additions 1, 2, 3, 4. Prints 10.

**n = 1:** one addition of 1.

**Stale copy, `1 2 2 1`:** additions 1, 2, 1, 2: prints 6. Without the `>= left` check the last `1` pulls `left` back to 1 and the program prints 7.

**Overflow:** 2 · 10^5 distinct values: 20,000,100,000. With an `int` count it prints `-1474736480`.

What my programs printed (Java Approach 2 and Node.js Approach 2 gave identical output on every row, as did every other program on this page; the two slow alternatives were not run on the n = 2 · 10^5 rows):

| Input | Output printed |
|---|---|
| `6` / `3 5 5 8 3 2` | `13` |
| `3` / `4 4 4` | `3` |
| `4` / `1 2 3 4` | `10` |
| `1` / `1000000000` | `1` |
| `4` / `1 2 2 1` | `6` |
| `5` / `9 1 2 3 9` | `14` |
| `6` / `1 2 1 2 1 2` | `11` |
| `4` / `1 1000000000 1 1000000000` | `7` |
| n = 2 · 10^5, values 10^9, 10^9 − 1, …, all different | `20000100000` |
| n = 2 · 10^5, every value 10^9 | `200000` |
| n = 2 · 10^5, alternating `1 2 1 2 …` | `399999` |
| n = 2 · 10^5, the values 1..10^5 written twice | `15000050000` |

**Official tests:** the site stores one official CSES test for this problem (n = 100, values 1 to 10, answer 370); every program on this page prints 370 on it, in Java and in Node.js. The Java tests for this page (`tests/cses-distinct-values-subarrays.java`) add the examples, the edge cases above, 2,200 random inputs checked against a brute force that compares every pair in every block, and n = 2 · 10^5 inputs: all different, all equal, alternating, a list written twice, the bucket-crowding input, and random values from three ranges checked against an independent reference that finds previous copies by sorting. All five programs pass all 2,222 checks (the two slow alternatives run the large cases at n = 200 and n = 2,000). I ran the JavaScript programs on the same inputs and compared with the Java output: identical everywhere.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Contiguous, positions counted separately, values up to 10^9, answer up to n(n + 1)/2 |
| Brute force | 3 min | Every block from scratch, then every start extended to its first repeat |
| Key observation | 3 min | Group by right end; the valid starts form one range whose left edge only moves right |
| Optimize | 3 min | Window with a set, then the last-seen jump; add `right − left + 1` per step |
| Code | 5 min | `long` count, `>= left` check, update after the check, add after moving `left` |
| Test | 4 min | Example, all equal, all different, `1 2 2 1`, overflow at the limit |

If stuck, draw the brackets of section 3 (the longest valid block ending at each position) under the example and count the blocks inside each bracket that end at its right edge.

## 9. Interviewer challenges

### About correctness

#### Why does adding `right − left + 1` count every valid subarray exactly once?

**What they are testing:** whether you can justify the counting trick, not just recite it.

**How to reason:** partition the valid subarrays by their right end, and show the program adds exactly one partition class per step.

**What I say:** "Every subarray has exactly one right end, so I can split the valid ones into groups by right end. At step r, my window is the longest valid block ending at r. Every valid block ending at r starts inside the window, because the window is the longest valid block ending at r, so anything starting further left is not valid; and every suffix of the window is valid, because cutting the front of a block can't create a repeat. So the group for r has exactly `r − left + 1` members, and the program adds that at step r and never again. Summing over r gives each valid block once."

**Nuance:** grouping by left end works just as well (that is the "every start, extended" alternative), but the right-end grouping is the one a forward-moving window can compute.

#### What's the largest answer, and what goes wrong if you use an `int`?

**What they are testing:** computing a bound instead of guessing a type.

**How to reason:** the answer counts subarrays; the most possible is all of them.

**What I say:** "At most n(n + 1)/2 = 20,000,100,000 for n = 2 · 10^5, when all values are different. That's about 9.3 times `Integer.MAX_VALUE`, so an `int` wraps: on that input an `int` count prints `-1474736480`, which I ran. In JavaScript, a `Number` is exact up to 2^53 − 1, so the plain sum is right; a `| 0` anywhere in the loop would bring the 32-bit wrap back."

**Nuance:** only the running total needs 64 bits. The term added at each step is at most n and is fine as an `int`; but `n * (n + 1) / 2` written as a check in `int` arithmetic would overflow before the division.

### About complexity

#### Your set version has a loop inside a loop. Why is it linear?

**What they are testing:** amortised analysis.

**How to reason:** bound the total number of `left` moves over the whole run.

**What I say:** "Each pass of the inner loop moves `left` one step right, `left` never moves left, and it can't pass n. So across the whole run the inner body executes at most n times in total, not per step. With the n steps of `right`, that's at most 2n pointer moves and about 4n set operations: O(n) expected."

**Nuance:** one step can do a lot of work (step 2 of the dry run removes two values), but the total is bounded; the last-seen version makes each step O(1) on its own.

#### Is it really O(n)?

**What they are testing:** expected versus worst-case bounds for hashing.

**How to reason:** who chooses the hash keys? The input does.

**What I say:** "It's O(n) expected, assuming the values hash evenly. In Java an `Integer`'s hash code is the value itself, so an input can be built to crowd a few buckets: I made 2 · 10^5 distinct values that fall into 105 of the 2^19 buckets the map uses. Current Java turns crowded buckets into trees, so it still ran in 0.39 s, but that's implementation behaviour, not a guarantee. For a guarantee I rename the values by sorting and use an `int` array: O(n log n), no assumption."

**Nuance:** C++'s `unordered_map` has no such tree fallback, which is why contest sites with hacking phases see anti-hash tests. Sorting-based renaming, or a randomly seeded hash, are the standard defences.

## 10. Follow-up questions the interviewer might ask

**"Count subarrays with at most k distinct values."**
Keep a count per value and the number of values with a nonzero count; shrink while that number exceeds k, and add `right − left + 1` per step. The same counting argument holds because "at most k distinct" is also inherited by smaller blocks. That is [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]. O(n) expected.

**"Exactly k distinct values."**
"Exactly k" is not inherited by smaller blocks, so no single window counts it. Use exactly(k) = atMost(k) − atMost(k − 1): two window passes. This is the medium exercise below.

**"Each value may appear at most twice."**
Counts instead of last positions; shrink while the new value's count is above 2. Still inherited by smaller blocks, so the same `right − left + 1` sum works. This is the easy exercise below.

**"The sum of the lengths of all valid subarrays."**
At step r the valid blocks ending at r have lengths 1, 2, …, m with m = r − left + 1, so add m(m + 1)/2. The total can reach about n³/6 ≈ 1.3 · 10^15: still a `long` (and still below 2^53, so still exact as a JavaScript `Number`).

**"The longest valid subarray instead of the count."**
Track the maximum of `right − left + 1` instead of the sum. That is [[cses-playlist|Playlist]].

**"The array is a stream; after each element, report the count so far."**
Approach 2 is already online: after reading element r, `count` is the answer for the prefix `x[0..r]`. Memory grows with the number of distinct values (the map). The set version keeps only the window, but then it must keep the window's elements in order to remove them from the left.

**"Many questions: count the valid subarrays inside positions a..b."**
Precompute `left_r` for every r and prefix sums of `r − left_r + 1`. Inside a query, ends with `left_r < a` are cut at a and contribute `r − a + 1`; the rest contribute their full count. Since `left_r` never decreases, binary search finds the split: O(n) preprocessing (expected), O(log n) per query. This is the hard exercise below.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting windows instead of subarrays.** Adding 1 per step counts only the longest valid block at each end: Example 1 then prints `6` instead of `13` (verified). Each step contributes all `right − left + 1` suffixes.
- **Restarting from scratch after a repeat.** Clearing the window when a value repeats drops the valid elements between the two copies, and every block that uses them.
- **Assuming the answer fits in an `int`.** It can reach 20,000,100,000.
- **Calling the map version "O(n)" without "expected".** The input chooses the hash keys.

### Implementation mistakes

> [!MISTAKE] Letting a stale copy pull `left` backwards
> `if (previous != null) left = previous + 1;` without `previous >= left` moves the window back over a repeat. On `1 2 2 1` it prints `7` instead of `6`, and on Example 1 it prints `15` instead of `13` (both verified). Use `previous >= left`, or `left = Math.max(left, previous + 1)`.

- **An `int` count.** On 2 · 10^5 distinct values it prints `-1474736480` instead of `20000100000` (verified).
- **Off by one in the addition.** `count += right − left` misses the single-element block at each step: Example 1 prints `7` instead of `13` (verified).
- **Adding before shrinking.** In the set version, adding the window length before the `while` loop counts invalid blocks: Example 1 prints `15` instead of `13`, and `4 4 4` prints `5` instead of `3` (verified).
- **A bitwise operator on the JavaScript count.** `(count + add) | 0` wraps to 32 bits and prints `-1474736480` on 2 · 10^5 distinct values (verified).
- **Reading with `Scanner`.** Several times slower per token than `BufferedReader` with `StringTokenizer`.

## 12. Pattern recognition

**The pattern:** counting subarrays with a sliding window. When a property is inherited by smaller blocks ("no repeats", "at most k distinct", "sum at most S with non-negative values"), the valid blocks ending at r are exactly the suffixes of the longest valid block ending at r. Maintain that block with a forward-only window and add its length at every step.

**Signals in the problem statement:**

- "count the subarrays" together with a condition that adding elements can only break, never repair.
- n up to 10^5 or more, so the answer can be about n²/2: count in bulk and use a 64-bit type.
- Values too large to index an array directly: a map of last positions, or renaming by sorting.

**Related problems in this list:**

- [[cses-playlist|Playlist]]: the same window, but report the longest valid block instead of counting.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the longest version on a string; a small alphabet lets the last-seen map be an array.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: count blocks with at most k distinct values; the window needs counts instead of last positions.
- [[cses-subarray-sums-i|Subarray Sums I]]: a window over positive numbers that counts subarrays with a given sum; it works because, with positive values, a window's sum only grows as it grows.
- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: a fixed-size window that reports the number of distinct values in each window.
- [[cses-distinct-values-subsequences|Distinct Values Subsequences]]: the same "no repeats" condition on subsequences, where order and contiguity stop mattering and the answer becomes a product.

**Takeaway:** to count subarrays with a property that survives cutting, group them by right end; each group is one range of starts, and a forward-only window gives its size in O(1) per step.

### Practice exercises

**Easy: at most twice.** Count the subarrays in which no value appears more than twice. For `1 1 1`, the answer is 5: every subarray except the whole array.

> [!HINT] Hint
> "At most twice" survives cutting a block, so the same counting works. Replace last positions by a count per value, and shrink while the newly added value's count is above 2.

```java title="Practice (easy): subarrays where each value appears at most twice"
/** Number of subarrays in which no value appears more than twice. O(n) expected. */
static long countAtMostTwice(int[] x) {
    java.util.HashMap<Integer, Integer> count = new java.util.HashMap<>();   // value -> copies inside
    int left = 0;
    long total = 0;
    for (int right = 0; right < x.length; right++) {
        count.merge(x[right], 1, Integer::sum);
        while (count.get(x[right]) > 2) {        // only the new value can be over the limit
            count.merge(x[left], -1, Integer::sum);
            left++;
        }
        total += right - left + 1;               // every start from left to right works
    }
    return total;
}
```

**Medium: exactly k distinct values.** Given k ≥ 1, count the subarrays with exactly k different values. For `1 2 1 3` and k = 2, the answer is 4: `1 2`, `2 1`, `1 2 1` and `1 3`.

> [!HINT] Hint
> "Exactly k" is not inherited by smaller blocks (cutting `1 2` gives `2`, with one distinct value), but "at most k" is. Count at most k, count at most k − 1, and subtract: each block with exactly k distinct values is counted by the first and not the second.

```java title="Practice (medium): subarrays with exactly k distinct values"
/** Number of subarrays with exactly k different values (k >= 1). O(n) expected. */
static long countExactlyK(int[] x, int k) {
    return countAtMostK(x, k) - countAtMostK(x, k - 1);
}

/** Number of subarrays with at most k different values. */
static long countAtMostK(int[] x, int k) {
    java.util.HashMap<Integer, Integer> count = new java.util.HashMap<>();   // value -> copies inside
    int left = 0;
    long total = 0;
    for (int right = 0; right < x.length; right++) {
        count.merge(x[right], 1, Integer::sum);
        while (count.size() > k) {               // too many different values: shrink
            if (count.merge(x[left], -1, Integer::sum) == 0) count.remove(x[left]);
            left++;
        }
        total += right - left + 1;               // with k = 0 the window is always empty: adds 0
    }
    return total;
}
```

**Hard: many questions.** Given the array and q questions, each a range of positions [a, b] (0-based, inclusive), answer each with the number of repeat-free subarrays that lie entirely inside [a, b]. For Example 1 and the questions [0, 5], [0, 2], [2, 5] and [1, 1], the answers are 13, 4, 10 and 1.

> [!HINT] Hint
> Store `start[r]` = left_r from one pass of the last-seen window, and prefix sums of `r − start[r] + 1`. Inside [a, b], an end r with `start[r] < a` can only use starts a..r, so it contributes `r − a + 1`; an end with `start[r] ≥ a` contributes its full count. Because `start[r]` never decreases, the ends of the first kind come first: find the split by binary search, add an arithmetic series for the first part and a prefix-sum difference for the second.

```java title="Practice (hard): repeat-free subarrays inside each query range"
/** For each query [a, b] (0-based, inclusive), the number of repeat-free subarrays inside it.
 *  O(n) expected preprocessing, O(log n) per query. */
static long[] countInRanges(int[] x, int[][] queries) {
    int n = x.length;
    int[] start = new int[n];                // smallest valid start for end r; never decreases
    long[] prefix = new long[n + 1];         // prefix[r + 1] = sum of (i - start[i] + 1) for i <= r
    java.util.HashMap<Integer, Integer> lastSeen = new java.util.HashMap<>();
    int left = 0;
    for (int r = 0; r < n; r++) {
        Integer previous = lastSeen.get(x[r]);
        if (previous != null && previous >= left) left = previous + 1;
        lastSeen.put(x[r], r);
        start[r] = left;
        prefix[r + 1] = prefix[r] + (r - left + 1);
    }
    long[] answers = new long[queries.length];
    for (int q = 0; q < queries.length; q++) {
        int a = queries[q][0], b = queries[q][1];
        int lo = a, hi = b + 1;              // first r in [a, b] with start[r] >= a, or b + 1
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (start[mid] >= a) hi = mid; else lo = mid + 1;
        }
        long cut = (long) (lo - a) * (lo - a + 1) / 2;   // ends a..lo-1 can only start at a..r
        answers[q] = cut + (prefix[b + 1] - prefix[lo]); // ends lo..b keep their whole count
    }
    return answers;
}
```

I checked all three solutions against brute force on 4,000 random arrays (n ≤ 14, small value ranges), with up to 8 random questions each for the hard one; they agree everywhere, and print 5, 4 and `[13, 4, 10, 1]` on the examples above.

## 13. 60-second revision card

**Key insight:** group the valid subarrays by right end. For end r the valid starts are exactly left_r..r, and left_r never decreases, so a forward-only window tracks it and each step adds `r − left_r + 1`.

**Invariant:** after step `right`, `x[left..right]` has no repeat and `left` is the smallest such start; `lastSeen[v]` is the last index of v so far.

**Complexity:** O(n) expected time and O(d) space with a hash map; O(n log n) guaranteed with renamed values and an array. The answer reaches 20,000,100,000: `long`.

**Code skeleton:**

```java title="Distinct Values Subarrays, last-seen window"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        HashMap<Integer, Integer> lastSeen = new HashMap<>(2 * n);
        StringTokenizer st = new StringTokenizer("");
        int left = 0;
        long count = 0;
        for (int right = 0; right < n; right++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            int value = Integer.parseInt(st.nextToken());
            Integer previous = lastSeen.get(value);
            if (previous != null && previous >= left) left = previous + 1;
            lastSeen.put(value, right);
            count += right - left + 1;
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- `long` count (an `int` prints `-1474736480` at the limit); in JavaScript, no bitwise operators on the count.
- `previous >= left`: a stale copy must not move `left` back.
- Add `right − left + 1`, not 1 and not `right − left`.

**What to say in one breath:** "Group valid subarrays by their right end: the valid starts form a range whose left edge only moves right, so I keep it with a map of last positions, jumping past the latest copy of the new value when it's inside the window, and add the window length at each step. O(n) expected, `long` answer; for a guarantee, rename values by sorting and use an array."
