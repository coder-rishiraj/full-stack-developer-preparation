---
problemId: cses-sliding-window-mex
title: Sliding Window Mex
source: cses
sourceUrl: https://cses.fi/problemset/task/3219
difficulty: medium
patterns: [sliding-window, frequency-counting, ordered-set, range-queries]
relatedLessons: [a2-sliding-window, a2-frequency-counting, c1-treemap, a12-segment-trees, a7-min-heap, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get n non-negative integers and a window size k. For every run of k consecutive numbers (every **window**), find the smallest non-negative integer that does *not* appear in it, and print these answers in order on one line. The smallest missing non-negative integer of a collection is called its **mex** (short for "minimum excluded"). This is a whole program: it reads standard input and writes standard output.

A picture: a hotel always gives an arriving guest the lowest-numbered free room, starting from room 0. The numbers in a window are the rooms currently occupied (a room can be listed twice), and the mex is the room the next guest would get. As the window slides, one guest checks out at the left and one checks in at the right, and you have to say each time which room is the lowest free one.

**Example 1**

- Input: `8 4` on the first line, `0 2 1 7 0 3 1 2` on the second.
- Output: `3 3 2 2 4`
- Why: there are 8 − 4 + 1 = 5 windows.

| Window | Values | Present among 0, 1, 2, 3, 4 | Mex |
|---|---|---|---|
| 1 | 0 2 1 7 | 0 1 2 | 3 |
| 2 | 2 1 7 0 | 0 1 2 | 3 |
| 3 | 1 7 0 3 | 0 1 3 | 2 |
| 4 | 7 0 3 1 | 0 1 3 | 2 |
| 5 | 0 3 1 2 | 0 1 2 3 | 4 |

**Example 2**

- Input: `3 2` / `5 5 5`
- Output: `0 0`. Neither window contains 0, so 0 is the smallest missing number.

**Example 3**

- Input: `4 1` / `0 1 0 2`
- Output: `1 0 1 0`. A window of one value v has mex 1 if v = 0, and 0 otherwise.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 0 ≤ x_i ≤ 10^9.
- The first line has n and k, the second line the n numbers. The output is n − k + 1 integers separated by spaces.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

Stop here if you have not solved it yet. A correct program is easy to write; making it fast needs one observation about how large the answer can be, and then a choice of data structure. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes.
2. Write the slowest program you trust, and estimate its running time at n = 2 · 10^5, k = 10^5.
3. Find an input where your program does the most work, and say why.
4. Write down every operation your program needs per window (something enters, something leaves, ask for the answer) and how much each costs.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How large can the answer for one window be? A window holds k numbers. What would it take for the answer to be k + 1 or more? And if the answer is limited, which input values can never matter?

> [!HINT] Hint 2: the kind of tool you need
> Keep a count, for each relevant value, of how many times it appears in the window: one count goes up when a value enters and one goes down when a value leaves. Then you need "the smallest value whose count is zero", quickly, after each change. A sorted collection of the values whose count is zero answers that, and so does splitting the value range into groups and skipping full groups.

> [!HINT] Hint 3: almost the whole plan
> The answer is at most k, so only values 0..k matter; ignore larger ones. Keep `count[0..k]` and a sorted set holding every value in 0..k whose count is 0 (at the start, all of 0..k). When a value v ≤ k enters and its count goes from 0 to 1, remove v from the set; when one leaves and its count goes from 1 to 0, add it back. The answer for the window is the smallest element of the set, which is never empty.

**Check yourself before revealing the walkthrough**

- [ ] I can explain in one sentence why the answer is at most k
- [ ] My program prints `3 3 2 2 4` for Example 1, and handles values up to 10^9
- [ ] My program is correct when a value appears several times in a window
- [ ] I know my program's worst-case running time, and an input that reaches it

## 3. Interview script: understand the problem (≈3 min)

I treat it as if an interviewer had posed it. The questions are about the definition of mex, duplicates, and the value range.

**Me:** For each of the n − k + 1 windows of k consecutive values, I output the smallest integer ≥ 0 that is not in the window. 0 counts as a candidate, so a window without a 0 has answer 0?

**Interviewer:** Yes. The mex of `5 5` is 0.

**Me:** Values can repeat inside a window, and two copies of a value count as "present" once. Values go up to 10^9, so I can't make an array indexed by every possible value, at least not without thinking about which values matter.

**Interviewer:** Right.

**Me:** Output: n − k + 1 numbers on one line, separated by spaces. Up to 2 · 10^5 numbers, so I'll build the whole line in one `StringBuilder` and print once, and read the input with a fast byte reader instead of `Scanner`.

**Me:** Let me do Example 1 by hand: `0 2 1 7 0 3 1 2`, k = 4. Window `0 2 1 7` has 0, 1, 2, not 3: mex 3. Then `2 1 7 0`: 3 again. `1 7 0 3`: 0 and 1, no 2: mex 2. `7 0 3 1`: 2. `0 3 1 2`: 0 through 3, so 4. Answer `3 3 2 2 4`.

**Me:** Interesting: the last window has mex 4 = k, and it needed all four values to be 0, 1, 2, 3. I suspect the mex can never be more than k. Let me keep that in mind when I look for something faster.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Up to 2 · 10^5 windows of up to 2 · 10^5 values: rebuilding each window is about 10^10 steps at k = n/2. Aim for O(n log k) or O(n √k). |
| 0 ≤ x_i ≤ 10^9 | Values fit in an `int`. An array indexed by value would need 10^9 entries, so either hash the values or prove that big values do not matter. |
| Output: n − k + 1 integers | Up to 2 · 10^5 numbers: build one string, write once. |
| Time limit 1 s, memory 512 MB | O(n) or O(k) extra memory is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The mex counts from 0 | A window without 0 has answer 0, however large its values are. |
| Duplicates count as one presence | A value stays present until its *last* copy leaves: I need counts, not just a yes/no flag. |
| Answers are separated by spaces on one line | Output formatting only; trailing whitespace does not matter to the judge. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently | My reader skips any spaces and line breaks between numbers. |

### Edge cases I will keep in mind

- k = 1: each answer is 1 (value 0) or 0 (anything else).
- k = n: a single window.
- All values huge (above k): every answer is 0.
- A window holding exactly 0..k − 1: the answer is k, the largest possible.
- The value k itself, and the value k + 1: the first can matter, the second cannot.
- Duplicates: a value leaving while another copy stays in the window.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the number of values, **k** the window size, **x[0..n−1]** the values, and the window ending at index e is **x[e − k + 1 .. e]**. Every approach computes the mex of each window; they differ in how they remember the window between steps and how they find the smallest missing number. Updating a summary as one value enters and one leaves is the fixed-window idea from [[a2-sliding-window|the sliding window lesson]]; counting copies per value is [[a2-frequency-counting|frequency counting]].

### Alternative: build a set for each window and count up from 0

Too slow for the large tests (2.6 s measured in Java already at n = 2 · 10^4, k = 10^4), so it is not a numbered approach. It is the definition, and it hides the key observation.

#### What I say out loud

> "For each window, put its values in a hash set, then try 0, 1, 2, … until I find one that isn't in the set. Building the set costs k per window, so n · k overall, about 10^10 at the limit. Too slow, but let me look at how far the counting-up loop can go."

#### Intuition

Answer each window independently, exactly as the definition says.

```text
x:     0   2   1   7   0   3   1   2
      [0   2   1   7]                    set {0,1,2,7}: 0 yes, 1 yes, 2 yes, 3 no  -> 3
          [2   1   7   0]                set rebuilt from scratch                  -> 3
```

#### Algorithm

1. For each window start s from 0 to n − k: put x[s..s + k − 1] into a new hash set.
2. `mex = 0`; while the set contains `mex`, `mex++`.
3. Record `mex`. After all windows, print the answers separated by spaces.

#### Why it is correct

- **It never reports a present value:** the loop stops only at a value the set does not contain.
- **It never skips a missing value:** it tries 0, 1, 2, … in order, so the first missing one is the smallest.
- **Every window is answered once:** s runs over 0..n − k.

#### Dry run

Input `8 4` / `0 2 1 7 0 3 1 2`.

| s | Set of the window | Tried | Mex |
|---|---|---|---|
| 0 | {0, 1, 2, 7} | 0 ✓, 1 ✓, 2 ✓, 3 ✗ | 3 |
| 1 | {0, 1, 2, 7} | 0 ✓, 1 ✓, 2 ✓, 3 ✗ | 3 |
| 2 | {0, 1, 3, 7} | 0 ✓, 1 ✓, 2 ✗ | 2 |
| 3 | {0, 1, 3, 7} | 0 ✓, 1 ✓, 2 ✗ | 2 |
| 4 | {0, 1, 2, 3} | 0 ✓, 1 ✓, 2 ✓, 3 ✓, 4 ✗ | 4 |

Prints `3 3 2 2 4`.

#### Java code

```java title="Alternative: a fresh set per window (too slow for large k)"
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexOfEachWindowFromScratch(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /** Builds a fresh set for every window and counts up from 0 until a value is missing. */
    static int[] mexOfEachWindowFromScratch(int[] x, int k) {
        int[] result = new int[x.length - k + 1];
        for (int start = 0; start + k <= x.length; start++) {
            Set<Integer> inWindow = new HashSet<>();
            for (int i = start; i < start + k; i++) {
                inWindow.add(x[i]);
            }
            int mex = 0;
            while (inWindow.contains(mex)) {
                mex++;
            }
            result[start] = mex;
        }
        return result;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

#### JavaScript code

```javascript title="Alternative: a fresh set per window (Node.js)"
// Alternative: a fresh set for every window, then count up from 0. O(n * k).
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = data[0];
const k = data[1];
const x = data.slice(2, 2 + n);

const result = [];
for (let start = 0; start + k <= n; start++) {
  const inWindow = new Set();
  for (let i = start; i < start + k; i++) inWindow.add(x[i]);
  let mex = 0;
  while (inWindow.has(mex)) mex++;
  result.push(mex);
}
process.stdout.write(result.join(' ') + '\n');
```

#### Time complexity

**O(n · k) expected**, assuming the hash set's operations are O(1) on average (hash codes that spread well):

- n − k + 1 windows, each inserting k values: (n − k + 1) · k insertions;
- the counting-up loop does mex + 1 lookups per window, and (as the bridge below shows) mex ≤ k, so at most k + 1;
- together about 2 · (n − k + 1) · k hash operations, which peaks at k ≈ n/2: about 2 · 10^10 at n = 2 · 10^5.

Measured: 2.6 s in Java and 8.5 s in JavaScript at n = 2 · 10^4, k = 10^4, where every window holds 0..k − 1. Ten times larger n means a hundred times more work.

#### Space complexity

**O(k)** for the set (boxed `Integer`s in Java), plus O(n) for the input and the answers.

#### The bridge to the next approach

> "Two kinds of waste: I rebuild the set even though consecutive windows share k − 1 values, and I can't simply 'remove' a value from the set when it leaves, because another copy might still be in the window. Counts fix the second: keep how many copies of each value are inside. But the values go up to 10^9, so a count array indexed by value is too big... unless most values don't matter. How far can the counting-up loop go? To get past m it needs 0, 1, …, m all in the window: m + 1 different values. The window has only k values, so m + 1 ≤ k. So the mex is at most k, always. Then only the values 0..k can influence the answer, and anything larger can be ignored. A count array of size k + 1 is enough."

### Alternative: slide a count array, rescan it for each window

Correct and O(1) per update, but the rescan still costs up to k per window: 7.0 s measured in Java on a worst-case input with n = 2 · 10^5. Not a numbered approach.

#### What I say out loud

> "The mex is at most k, because k values can't cover all of 0..k. So I keep `count[0..k]` and ignore values above k. Sliding is O(1): one count up for the value that enters, one down for the value that leaves. For the answer I scan from 0 until I hit a zero count. The update is fixed; the query isn't, and a window holding 0..k − 1 makes every scan k long."

#### Intuition

The pigeonhole argument in one picture: k values can occupy at most k of the k + 1 slots 0..k, so at least one slot stays empty.

```text
k = 4: five slots, four values (here 0 3 1 2)

slot:   0    1    2    3    4
count:  1    1    1    1    0      <- at most 4 slots can be filled, so one of 0..4 is empty
                             ^ mex
a value like 7 has no slot: it can never be the mex, and never changes it
```

#### Algorithm

1. `count[0..k] = 0`.
2. For e from 0 to n − 1:
   - if x[e] ≤ k, `count[x[e]]++` (the value entering);
   - if e ≥ k − 1 (the window ending at e is full): scan `mex` from 0 while `count[mex] > 0`; record it; then if x[e − k + 1] ≤ k, `count[x[e − k + 1]]--` (that value leaves before the next window).
3. Print the answers.

#### Why it is correct

- **The mex is at most k:** for the mex to be m, the window must contain 0..m − 1, which are m different values among its k, so m ≤ k.
- **So values above k are irrelevant:** the mex is decided by which of 0..k are present, and a value above k is not one of them.
- **Invariant:** when the answer for the window ending at e is computed, `count[v]` (v ≤ k) is the number of copies of v in x[e − k + 1..e]. Each value is counted when it enters and uncounted right after the last window that contains it.
- **The scan is the definition** on 0..k, and it stops by k.

#### Dry run

Input `8 4` / `0 2 1 7 0 3 1 2`, counts shown for 0..4 when the window's answer is computed.

| e | Enters | Window | count[0..4] | Scan steps | Mex | Leaves next |
|---|---|---|---|---|---|---|
| 3 | 7 (ignored) | 0 2 1 7 | 1 1 1 0 0 | 4 | 3 | 0 |
| 4 | 0 | 2 1 7 0 | 1 1 1 0 0 | 4 | 3 | 2 |
| 5 | 3 | 1 7 0 3 | 1 1 0 1 0 | 3 | 2 | 1 |
| 6 | 1 | 7 0 3 1 | 1 1 0 1 0 | 3 | 2 | 7 (ignored) |
| 7 | 2 | 0 3 1 2 | 1 1 1 1 0 | 5 | 4 | 0 |

(e = 0, 1, 2 only add 0, 2 and 1.) Prints `3 3 2 2 4`.

#### Java code

```java title="Alternative: slide counts, rescan from 0 (too slow in the worst case)"
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexByRescanningCounts(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /**
     * Slides a count array over the values 0..k (larger values cannot change the mex) and
     * scans it from 0 for every window.
     */
    static int[] mexByRescanningCounts(int[] x, int k) {
        int[] count = new int[k + 1];              // count[v]: copies of v in the window, v <= k
        int[] result = new int[x.length - k + 1];
        for (int end = 0; end < x.length; end++) {
            if (x[end] <= k) count[x[end]]++;      // the value entering
            int start = end - k + 1;
            if (start < 0) continue;               // the first window is not full yet
            int mex = 0;
            while (count[mex] > 0) {               // stops by mex = k: k values cannot cover 0..k
                mex++;
            }
            result[start] = mex;
            if (x[start] <= k) count[x[start]]--;  // the value leaving before the next window
        }
        return result;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

#### JavaScript code

```javascript title="Alternative: slide counts, rescan from 0 (Node.js)"
// Alternative: slide a count array over 0..k, rescan it from 0 for every window. O(n * k) worst case.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = data[0];
const k = data[1];
const x = data.slice(2, 2 + n);

const count = new Int32Array(k + 1);      // count[v]: copies of v in the window, v <= k
const result = [];
for (let end = 0; end < n; end++) {
  if (x[end] <= k) count[x[end]]++;       // the value entering
  const start = end - k + 1;
  if (start < 0) continue;                // the first window is not full yet
  let mex = 0;
  while (count[mex] > 0) mex++;           // stops by k: k values cannot cover 0..k
  result.push(mex);
  if (x[start] <= k) count[x[start]]--;   // the value leaving before the next window
}
process.stdout.write(result.join(' ') + '\n');
```

#### Time complexity

**O(n + (n − k + 1) · (k + 1)) = O(n · k) in the worst case:**

- the updates: one increment and at most one decrement per value, O(n) in total;
- the scans: mex + 1 steps per window, at most k + 1;
- worst case: every window holds exactly 0..k − 1 (the input 0, 1, …, k − 1, 0, 1, … repeated), so every scan runs k + 1 steps. At n = 2 · 10^5, k = 10^5 that is 10^5 windows · 10^5 steps = 10^10.

Measured on that input: 7.0 s in Java, 8.3 s in JavaScript. On random values the mex is usually small and the same program takes 0.12 s, which is why it can pass weak tests and still be wrong for an interview.

#### Space complexity

**O(k)**: the count array of k + 1 `int`s, plus O(n) for the input and answers.

#### The bridge to the next approach

> "Updates are O(1); the query is the problem. The scan walks over long runs of present values. If I group the values 0..k into blocks of about √k values and keep, per block, how many of its values are present, I can skip a full block in one step. Then a query is at most √k block checks plus √k steps inside one block."

### Approach 1: Counts plus square-root blocks over 0..k

#### What I say out loud

> "Split 0..k into blocks of B ≈ √(k + 1) consecutive values. For each block keep `present[b]`, the number of distinct values of that block that are in the window. When a value's count goes 0 → 1, its block's `present` goes up; 1 → 0, it goes down. To find the mex, skip blocks with `present == B`, then scan inside the first block that isn't full. O(1) per update, O(√k) per query: O(n √k) total, with plain arrays."

#### Intuition

A full block contains no missing value, so it can be skipped without looking inside. Only one block, the first non-full one, needs a scan.

```text
k = 4, values 0..4, B = ceil(sqrt(5)) = 3

value:    0   1   2 | 3   4
block:    [ block 0 ] [ block 1 ]          (the last block may be shorter)

window 0 3 1 2:
count:    1   1   1 | 1   0
present:  block 0 = 3 = B  -> full, skip
          block 1 = 1      -> scan from 3: count[3] = 1, count[4] = 0  -> mex = 4
```

#### Algorithm

1. `size = k + 1`, `B = ceil(sqrt(size))`, `count[0..k] = 0`, `present[0..ceil(size / B) − 1] = 0`.
2. For e from 0 to n − 1:
   - v = x[e]; if v ≤ k and `count[v]++` was 0, `present[v / B]++`;
   - if e ≥ k − 1: find the first block b with `present[b] < B`; scan v from b · B while `count[v] > 0`; record v. Then w = x[e − k + 1]; if w ≤ k and `--count[w]` is 0, `present[w / B]--`.
3. Print the answers.

#### Why it is correct

- **Invariant:** `present[b]` is the number of values v in block b with `count[v] > 0`. It changes exactly when a count crosses between 0 and 1, which is when a value becomes present or absent.
- **Skipping is safe:** a block with `present[b] = B` has all B of its values present, so the mex is not in it.
- **The search cannot run off the end:** the mex is at most k, so some value in 0..k is missing and its block is not full. The last block may hold fewer than B values; its `present` can then never equal B, so it is never skipped, which is fine: if all earlier blocks are full, the mex is in it.
- **The first non-full block contains the mex:** all smaller values are in full blocks and therefore present; the scan inside the block then finds the first missing value.

#### Dry run

Input `8 4` / `0 2 1 7 0 3 1 2`; k = 4, B = 3, blocks {0, 1, 2} and {3, 4}.

| Window | count[0..4] | present[0], present[1] | Blocks skipped | Scan | Mex |
|---|---|---|---|---|---|
| 0 2 1 7 | 1 1 1 0 0 | 3, 0 | 1 | 3 | 3 |
| 2 1 7 0 | 1 1 1 0 0 | 3, 0 | 1 | 3 | 3 |
| 1 7 0 3 | 1 1 0 1 0 | 2, 1 | 0 | 0, 1, 2 | 2 |
| 7 0 3 1 | 1 1 0 1 0 | 2, 1 | 0 | 0, 1, 2 | 2 |
| 0 3 1 2 | 1 1 1 1 0 | 3, 1 | 1 | 3, 4 | 4 |

Prints `3 3 2 2 4`.

#### Java code

```java title="Approach 1: counts plus square-root blocks"
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexBySquareRootBlocks(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /**
     * Groups the values 0..k into blocks of about sqrt(k + 1) values. present[b] counts the
     * distinct values of block b that are in the window, so a full block can be skipped at once.
     */
    static int[] mexBySquareRootBlocks(int[] x, int k) {
        int size = k + 1;                          // the values that matter: 0..k
        int blockSize = (int) Math.ceil(Math.sqrt(size));
        int[] count = new int[size];
        int[] present = new int[(size + blockSize - 1) / blockSize];
        int[] result = new int[x.length - k + 1];
        for (int end = 0; end < x.length; end++) {
            int v = x[end];
            if (v <= k && count[v]++ == 0) present[v / blockSize]++;   // v appears in the window
            int start = end - k + 1;
            if (start < 0) continue;
            result[start] = firstMissing(count, present, blockSize);
            int w = x[start];
            if (w <= k && --count[w] == 0) present[w / blockSize]--;   // w is gone from the window
        }
        return result;
    }

    /** The smallest value in 0..k with count 0. One exists because the window has only k values. */
    static int firstMissing(int[] count, int[] present, int blockSize) {
        int block = 0;
        while (present[block] == blockSize) {      // every value of this block is present: skip it
            block++;
        }
        int v = block * blockSize;
        while (count[v] > 0) {                     // at most blockSize steps inside the block
            v++;
        }
        return v;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

#### JavaScript code

```javascript title="Approach 1: counts plus square-root blocks (Node.js)"
// Approach 1: counts plus square-root blocks over 0..k. O(1) update, O(sqrt k) query.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = data[0];
const k = data[1];
const x = data.slice(2, 2 + n);

const size = k + 1;                                   // the values that matter: 0..k
const blockSize = Math.ceil(Math.sqrt(size));
const count = new Int32Array(size);
const present = new Int32Array(Math.ceil(size / blockSize));   // distinct present values per block
const result = [];
for (let end = 0; end < n; end++) {
  const v = x[end];
  if (v <= k && count[v]++ === 0) present[Math.floor(v / blockSize)]++;
  const start = end - k + 1;
  if (start < 0) continue;
  let block = 0;
  while (present[block] === blockSize) block++;       // a full block holds no missing value
  let mex = block * blockSize;
  while (count[mex] > 0) mex++;                       // at most blockSize steps
  result.push(mex);
  const w = x[start];
  if (w <= k && --count[w] === 0) present[Math.floor(w / blockSize)]--;
}
process.stdout.write(result.join(' ') + '\n');
```

#### Time complexity

**O(k + n · √k)**:

- allocating `count` and `present`: O(k);
- each value enters once and leaves once, and each event changes at most one count and one `present` entry: O(n);
- each of the n − k + 1 queries checks at most ⌈(k + 1)/B⌉ ≈ √k blocks and scans at most B ≈ √k values: O(√k) per query.

At n = 2 · 10^5 and k = 10^5, √(k + 1) ≈ 317, so at most about 10^5 · 2 · 317 ≈ 6.3 · 10^7 simple steps. Measured: 0.06 s to 0.13 s for the whole Java program and 0.08 s to 0.13 s in JavaScript on seven inputs with n = 2 · 10^5 (including the worst case of the previous alternative).

#### Space complexity

**O(k)**: k + 1 counts and about √k block counters, plus O(n) for the input and the answers.

#### The bridge to the next approach

> "That's fast enough, but the √k is a design choice I'd have to defend. What I really want is a collection that holds exactly the missing values of 0..k and tells me its smallest element. Values become missing or present one at a time, at the moments when a count crosses zero. A balanced search tree, Java's `TreeSet`, does insert, delete and 'smallest' in O(log k). That's the cleanest version."

If `TreeSet` and its `first()` method are new to you, [[c1-treemap|TreeMap and TreeSet]] covers them.

### Approach 2: Counts plus a sorted set of the missing values (recommended)

#### What I say out loud

> "Only 0..k matter. I keep `count[0..k]`, and a `TreeSet` called `missing` holding every value of 0..k whose count is zero; at the start that's all of 0..k. When a value's count goes from 0 to 1 it stops being missing, so I remove it; when a count drops back to 0, I add the value back. The mex of the window is `missing.first()`. The set is never empty, because k values can't cover k + 1 slots. Each step is O(log k): O(n log k) overall."

#### Intuition

Keep the answer's candidates, not the window's contents. The window can hold values above k and duplicates; the set of missing values in 0..k has none of that clutter, and its minimum is the answer by definition.

```text
window after e = 6: 7 0 3 1

counts:   v:  0  1  2  3  4
              1  1  0  1  0
missing = { 2, 4 }        first() = 2  -> mex 2

e = 7: 2 enters (count 0 -> 1): missing = { 4 }        first() = 4
       then 0 leaves (count 1 -> 0): missing = { 0, 4 } (ready for the next window)
```

```mermaid title="What one value does to the missing set"
flowchart LR
  A["value v enters"] --> B{"v <= k?"}
  B -- "no" --> Z["ignore"]
  B -- "yes" --> C{"count[v] was 0?"}
  C -- "yes" --> D["remove v from missing"]
  C -- "no" --> E["only count[v]++"]
  F["value w leaves"] --> G{"w <= k?"}
  G -- "no" --> Z
  G -- "yes" --> H{"count[w] becomes 0?"}
  H -- "yes" --> I["add w to missing"]
  H -- "no" --> J["only count[w]--"]
```

#### Algorithm

1. `count[0..k] = 0`; `missing = {0, 1, …, k}`.
2. For e from 0 to n − 1:
   - v = x[e]; if v ≤ k and `count[v]++` was 0, remove v from `missing`;
   - if e ≥ k − 1: record `missing.first()`; then w = x[e − k + 1]; if w ≤ k and `--count[w]` is 0, add w to `missing`.
3. Print the answers.

#### Why it is correct

- **Invariant:** whenever an answer is recorded, `count[v]` is the number of copies of v (v ≤ k) in the current window, and `missing` is exactly {v in 0..k : count[v] = 0}. It holds at the start (empty window, everything missing), and each update changes `missing` precisely when a count crosses zero.
- **Duplicates are handled:** a value is added back only when its *last* copy leaves, since only then does its count reach 0.
- **The answer is right:** the mex is at most k, so it is the smallest value of 0..k with count 0, which is `missing.first()`.
- **`first()` never fails:** a window of k values makes at most k of the k + 1 values 0..k present, so `missing` keeps at least one element.

The 20-second version: "The mex of k values is at most k, so I only track 0..k. Counts tell me when a value becomes present or absent; a TreeSet holds the absent ones; the smallest absent one is the mex. O(log k) per step, O(n log k) total, and the set can never be empty."

#### Dry run

Input `8 4` / `0 2 1 7 0 3 1 2`. Each row: what enters, the answer, then what leaves.

| e | Enters | missing after entering | Answer | Leaves | missing after leaving |
|---|---|---|---|---|---|
| 0 | 0 | {1, 2, 3, 4} | | | |
| 1 | 2 | {1, 3, 4} | | | |
| 2 | 1 | {3, 4} | | | |
| 3 | 7 (> k, ignored) | {3, 4} | 3 | 0 (count 1 → 0) | {0, 3, 4} |
| 4 | 0 | {3, 4} | 3 | 2 (count 1 → 0) | {2, 3, 4} |
| 5 | 3 | {2, 4} | 2 | 1 (count 1 → 0) | {1, 2, 4} |
| 6 | 1 | {2, 4} | 2 | 7 (ignored) | {2, 4} |
| 7 | 2 | {4} | 4 | 0 (count 1 → 0) | {0, 4} |

Prints `3 3 2 2 4`.

#### Java code

```java title="Approach 2: counts plus a TreeSet of missing values (recommended)"
import java.io.IOException;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexWithMissingSet(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /**
     * Keeps the values of 0..k that are missing from the window in a sorted set.
     * The mex is the smallest of them.
     */
    static int[] mexWithMissingSet(int[] x, int k) {
        int[] count = new int[k + 1];              // count[v]: copies of v in the window, v <= k
        TreeSet<Integer> missing = new TreeSet<>();
        for (int v = 0; v <= k; v++) {
            missing.add(v);                        // the empty window misses everything
        }
        int[] result = new int[x.length - k + 1];
        for (int end = 0; end < x.length; end++) {
            int v = x[end];
            if (v <= k && count[v]++ == 0) missing.remove(v);   // first copy enters
            int start = end - k + 1;
            if (start < 0) continue;               // the first window is not full yet
            result[start] = missing.first();       // never empty: k values cannot cover 0..k
            int w = x[start];
            if (w <= k && --count[w] == 0) missing.add(w);      // last copy leaves
        }
        return result;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

#### JavaScript code

JavaScript has no built-in sorted set. The program uses the three operations it needs, "add a value", "remove a value" and "smallest value", through a binary **min-heap** ([[a7-min-heap|min-heaps]]: a tree stored in an array where every parent is at most its children, so the smallest value is at index 0). A heap cannot remove an arbitrary value cheaply, so removal is **lazy**: a value that becomes present simply stays in the heap, and when it reaches the top, the program sees that its count is above zero and throws it away. The invariant is "every missing value is in the heap at least once"; extra stale copies are harmless.

```javascript title="Approach 2: counts plus a lazy min-heap of missing values (Node.js)"
// Approach 2: counts plus the set of missing values in 0..k; the mex is its smallest member.
// JavaScript has no built-in sorted set, so the set is a binary min-heap with lazy deletion:
// a value that becomes present stays in the heap and is thrown away when it reaches the top.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = data[0];
const k = data[1];
const x = data.slice(2, 2 + n);

const count = new Int32Array(k + 1);      // count[v]: copies of v in the window, v <= k
const heap = [];                          // every missing value is in here at least once
for (let v = 0; v <= k; v++) heap.push(v);   // 0, 1, ..., k in order is already a valid min-heap
const result = [];
for (let end = 0; end < n; end++) {
  const v = x[end];
  if (v <= k) count[v]++;                 // v is present now; its heap entry becomes stale
  const start = end - k + 1;
  if (start < 0) continue;
  while (count[heap[0]] > 0) popMin(heap);   // discard stale entries from the top
  result.push(heap[0]);                   // never empty: k values cannot cover 0..k
  const w = x[start];
  if (w <= k && --count[w] === 0) push(heap, w);   // w is missing again
}
process.stdout.write(result.join(' ') + '\n');

function push(h, value) {
  let i = h.length;
  h.push(value);
  while (i > 0) {                         // move up while smaller than the parent
    const parent = (i - 1) >> 1;
    if (h[parent] <= value) break;
    h[i] = h[parent];
    i = parent;
  }
  h[i] = value;
}

function popMin(h) {
  const last = h.pop();
  if (h.length === 0) return;
  let i = 0;
  for (;;) {                              // move the last value down from the root
    let child = 2 * i + 1;
    if (child >= h.length) break;
    if (child + 1 < h.length && h[child + 1] < h[child]) child++;
    if (h[child] >= last) break;
    h[i] = h[child];
    i = child;
  }
  h[i] = last;
}
```

On Example 1 the heap version throws away stale tops 0, 1, 2 before the first answer (they entered the window), then 0 before the second, nothing before the third, 1 before the fourth, and 2, 3 before the fifth, and prints `3 3 2 2 4`.

#### Time complexity

Java, **O(k log k + n log k)**:

- building `missing` with k + 1 insertions: O(k log k);
- each value enters once and leaves once; each event costs O(1) for the count and at most one `TreeSet` insertion or removal, O(log k);
- each of the n − k + 1 answers is one `first()`, O(log k).

The `TreeSet` documentation guarantees log(n) time for `add`, `remove` and `contains`, and `TreeSet` is backed by `TreeMap`, documented as a red-black tree (a balanced binary search tree); in the current implementation `first()` walks down the left edge of that tree, also O(log k). There is no hashing and no expected-case assumption here.

JavaScript (lazy heap), **O((n + k) log(n + k))**: the heap starts with k + 1 values, each window adds at most one value, so at most k + 1 + n values are ever pushed; each is popped at most once; push and pop cost O(log of the heap size).

Measured on seven inputs with n = 2 · 10^5: 0.10 s to 0.19 s for the whole Java program, and 0.09 s to 0.11 s in JavaScript.

#### Space complexity

**O(k)** in Java: k + 1 counts and up to k + 1 tree nodes, each with a boxed `Integer` (tens of bytes per node). The JavaScript heap can hold stale copies, up to k + 1 + n entries in the worst case: **O(n + k)**. Plus O(n) for input and answers in both.

### Alternative: a segment tree over the counts

A good choice when you want O(log k) guaranteed with plain arrays (no boxing), or in a language without a sorted set. It is as fast as Approach 1 in practice, but it is more code to get right in an interview than a `TreeSet`.

#### What I say out loud

> "Build a segment tree ([[a12-segment-trees|segment trees]]) over the values 0..k padded to a power of two. Each node stores how many values in its range are present. To find the mex, walk down from the root: if the left child's range isn't full, the first gap is there, so go left; otherwise go right. Updates go up one leaf-to-root path. Both are O(log k)."

#### Intuition

The tree answers "is there a gap in this range?" for any range it covers, by comparing the present-count with the range's width. Walking down always toward the left-most range that has a gap lands on the smallest missing value.

```text
k = 4 -> 8 leaves (values 0..7; 5, 6, 7 are never present). Window 0 2 1 7:

                    [0..7] 3
             /                    \
        [0..3] 3                [4..7] 0
        /       \               /       \
   [0..1] 2   [2..3] 1     [4..5] 0   [6..7] 0
    /   \      /   \
   0:1  1:1   2:1  3:0

root -> [0..3] has 3 < 4: a gap, go left
     -> [0..1] has 2 = 2: full, go right to [2..3]
     -> leaf 2 has 1 = 1: full, go right to leaf 3   -> mex 3
```

#### Algorithm

1. `leaves` = the smallest power of two ≥ k + 1; arrays `present[1..2·leaves − 1]` (node i has children 2i and 2i + 1; leaf for value v is `leaves + v`) and `count[0..k]`.
2. When a value v ≤ k's count goes 0 → 1, add 1 to `present` on the path from leaf `leaves + v` to the root; when it goes 1 → 0, subtract 1.
3. Query: `node = 1`, `width = leaves`; while `node < leaves`: halve `width`; go to the left child if `present[left] < width`, else to the right child. The mex is `node − leaves`.

#### Why it is correct

- **Invariant:** `present[node]` is the number of present values in the node's range, because every change to a leaf is added to all its ancestors.
- **The walk:** at each node, if the left half has fewer present values than its width, it contains a missing value, and every value in it is smaller than every value in the right half, so the smallest missing value is on the left. Otherwise the left half is full and the smallest missing value is on the right. A missing value always exists below the root, since the mex is at most k.
- **Padding values** k + 1..leaves − 1 are never present; that cannot mislead the walk, because the mex (≤ k) lies to their left.

#### Dry run

Input `8 4` / `0 2 1 7 0 3 1 2`; 8 leaves. `present` at the nodes for [0..3], [0..1], [2..3], then the walk.

| Window | [0..3] | [0..1] | [2..3] | Walk | Mex |
|---|---|---|---|---|---|
| 0 2 1 7 | 3 | 2 | 1 | [0..3] → [2..3] → 3 | 3 |
| 2 1 7 0 | 3 | 2 | 1 | [0..3] → [2..3] → 3 | 3 |
| 1 7 0 3 | 3 | 2 | 1 | [0..3] → [2..3] → 2 | 2 |
| 7 0 3 1 | 3 | 2 | 1 | [0..3] → [2..3] → 2 | 2 |
| 0 3 1 2 | 4 | 2 | 2 | [4..7] → [4..5] → 4 | 4 |

Prints `3 3 2 2 4`. In windows 3 and 4 the node [2..3] holds 1 because 3 is present and 2 is not, so the walk checks leaf 2 (count 0) and stops there.

#### Java code

```java title="Alternative: segment tree over the counts"
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexWithSegmentTree(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /**
     * A segment tree over the values 0..k. Each node stores how many values of its range are
     * present in the window; the mex is found by walking down towards the leftmost non-full range.
     */
    static int[] mexWithSegmentTree(int[] x, int k) {
        int leaves = 1;
        while (leaves < k + 1) leaves *= 2;        // a power of two at least k + 1
        int[] present = new int[2 * leaves];       // node i has children 2i and 2i + 1; leaves at [leaves, 2 leaves)
        int[] count = new int[k + 1];
        int[] result = new int[x.length - k + 1];
        for (int end = 0; end < x.length; end++) {
            int v = x[end];
            if (v <= k && count[v]++ == 0) update(present, leaves + v, +1);
            int start = end - k + 1;
            if (start < 0) continue;
            result[start] = firstMissing(present, leaves);
            int w = x[start];
            if (w <= k && --count[w] == 0) update(present, leaves + w, -1);
        }
        return result;
    }

    /** Adds delta to a leaf and to every node above it. */
    static void update(int[] present, int node, int delta) {
        for (; node >= 1; node /= 2) {
            present[node] += delta;
        }
    }

    /** Walks from the root to the leftmost leaf whose value is absent. */
    static int firstMissing(int[] present, int leaves) {
        int node = 1;
        int width = leaves;                        // how many values the current node covers
        while (node < leaves) {
            width /= 2;
            int left = 2 * node;
            node = present[left] < width ? left : left + 1;   // the left half has a gap: go left
        }
        return node - leaves;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

#### JavaScript code

```javascript title="Alternative: segment tree over the counts (Node.js)"
// Alternative: a segment tree over 0..k storing how many values of each range are present.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/).map(Number);
const n = data[0];
const k = data[1];
const x = data.slice(2, 2 + n);

let leaves = 1;
while (leaves < k + 1) leaves *= 2;       // a power of two at least k + 1
const present = new Int32Array(2 * leaves);   // node i has children 2i and 2i + 1
const count = new Int32Array(k + 1);
const result = [];
for (let end = 0; end < n; end++) {
  const v = x[end];
  if (v <= k && count[v]++ === 0) update(leaves + v, 1);
  const start = end - k + 1;
  if (start < 0) continue;
  result.push(firstMissing());
  const w = x[start];
  if (w <= k && --count[w] === 0) update(leaves + w, -1);
}
process.stdout.write(result.join(' ') + '\n');

function update(node, delta) {            // the leaf and every node above it
  for (; node >= 1; node >>= 1) present[node] += delta;
}

function firstMissing() {                 // walk down towards the leftmost gap
  let node = 1;
  let width = leaves;
  while (node < leaves) {
    width >>= 1;
    const left = 2 * node;
    node = present[left] < width ? left : left + 1;
  }
  return node - leaves;
}
```

#### Time complexity

**O(k + n log k)**: allocating 2 · leaves < 4(k + 1) nodes, O(k); each of the at most 2n count crossings updates one root path of log₂(leaves) + 1 ≤ 19 nodes; each of the n − k + 1 queries walks one root-to-leaf path. Measured: 0.07 s to 0.10 s in Java and 0.08 s to 0.11 s in JavaScript on the seven large inputs.

#### Space complexity

**O(k)**: fewer than 4(k + 1) `int`s for the tree, k + 1 counts.

## 5. Comparison table

n is the number of values, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Fresh hash set per window | O(n · k), if hash codes spread well | O(n · k) or worse with colliding hashes; 2.6 s at n = 2 · 10^4 | O(k) |
| Alt. Counts, rescan from 0 | O(n + Σ (mex + 1)) | O(n · k): 7.0 s at n = 2 · 10^5, k = 10^5 | O(k) |
| 1. Counts + √k blocks | O(k + n √k) | O(k + n √k) | O(k) |
| 2. Counts + TreeSet of missing values | O(k log k + n log k) | the same (guaranteed by the red-black tree) | O(k), boxed nodes |
| 2 (JavaScript). Counts + lazy min-heap | O((n + k) log(n + k)) | the same | O(n + k) worst case |
| Alt. Segment tree over counts | O(k + n log k) | the same | O(k), plain arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Fresh set | The definition; a test oracle | O(n · k), hashing | Tiny inputs, and to check the others |
| Alt. Rescan counts | Shows the "mex ≤ k" step; O(1) updates | Query O(k) on adversarial windows | As the stepping stone; it can pass random tests but not worst cases |
| 1. √k blocks | Plain arrays, short, fast in practice | O(√k) per query; block size to justify | When you want no tree, or need many more updates than queries |
| 2. TreeSet | Clearest code and proof; O(log k) guaranteed | Boxing; needs a sorted-set library | The interview answer in Java |
| 2 (JS). Lazy heap | Works where only a heap exists (`PriorityQueue`, JS) | Stale entries; correctness needs the "at least once" invariant | Languages without a sorted set |
| Alt. Segment tree | O(log k) guaranteed, no boxing, extends to range questions | Most code; index arithmetic | Performance-critical code, or follow-ups that need range queries |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, counts plus a `TreeSet` of missing values. The observation "mex ≤ k" does most of the work, and after it the code is ten lines whose correctness is one invariant: the set holds exactly the absent values of 0..k. It runs in about 0.2 s in Java at the limits.

**When another one is better:** in a language without a sorted set, use the lazy min-heap (the JavaScript version above) or the segment tree. If the interviewer asks for the fastest constant factor, the segment tree and the √k blocks both avoid boxing and measured faster than the `TreeSet` in Java here (about 0.06 to 0.13 s against 0.10 to 0.19 s for the whole program). The √k blocks are also the easiest to write from memory when no library is allowed.

**Is it optimal?** In the worst case a correct program must read essentially every value (changing any one of them can change some window's answer) and print n − k + 1 numbers, so Ω(n) is a lower bound; Approach 2 is within a log k factor of it. I don't know a simpler way to remove the log for this problem, and at n = 2 · 10^5 it does not matter: stop here. The remaining risks are the observation itself, duplicates, and the boundary value k.

## 7. Interview script: code it and test it

### What I say while coding

> "The answer is at most k, so `count` has k + 1 slots, 0 through k, and every value above k is skipped with one comparison. That also protects the array from an index like 10^9."

> "I remove v from `missing` only when its count goes from 0 to 1, and add w back only when its count returns to 0. That's what makes duplicates work."

> "The answer for the window ending at e is taken *after* x[e] enters and *before* x[e − k + 1] leaves."

> "Up to 2 · 10^5 answers: I append them to one `StringBuilder` and print once. The input is read as bytes in one go and parsed by hand."

### Testing out loud

**Example 1, `8 4` / `0 2 1 7 0 3 1 2`:** the table above gives `3 3 2 2 4`; the last window reaches the maximum mex, k = 4.

**All values above k, `3 2` / `5 5 5`:** nothing is ever removed from `missing`, so every answer is `first()` = 0: `0 0`.

**k = 1, `4 1` / `0 1 0 2`:** `missing` = {0, 1}; a 0 entering removes 0 and the answer is 1; anything else leaves the answer 0: `1 0 1 0`.

**Duplicates, `4 3` / `0 0 5 5`:** the window `0 5 5` still contains a 0 after the first 0 leaves, so both answers are 1. A version without counts, which adds a value back whenever one copy leaves, prints `1 0` (I ran it).

**The value k and k + 1, `3 3` / `0 1 3` and `3 3` / `0 1 4`:** both print 2; the 3 is counted (it is ≤ k) but the mex is 2 anyway, and the 4 is ignored.

These are the outputs my programs printed (all five Java programs and all five JavaScript programs on this page printed the same):

| Input | Printed |
|---|---|
| `8 4` / `0 2 1 7 0 3 1 2` | `3 3 2 2 4` |
| `3 2` / `5 5 5` | `0 0` |
| `4 1` / `0 1 0 2` | `1 0 1 0` |
| `1 1` / `0` | `1` |
| `1 1` / `1000000000` | `0` |
| `3 3` / `0 1 2` | `3` |
| `3 3` / `0 1 4` | `2` |
| `5 2` / `0 0 0 0 0` | `1 1 1 1` |
| `6 3` / `2 1 0 2 1 0` | `3 3 3 3` |
| `5 3` / `1000000000 999999999 0 1 2` | `1 2 3` |
| `4 3` / `0 0 5 5` | `1 1` |

**Official test:** every program on this page prints the expected 96 answers on the official CSES test stored with this site (n = 100, k = 5). The page's test file adds 2,000 random small inputs checked against an independent nested-loop reference, and eight inputs with n = 2 · 10^5 (including k = n with the values 0..n − 1, whose answer is n, and the cyclic worst case of the rescanning alternative) checked against an independent `PriorityQueue` version.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Mex from 0, duplicates, values up to 10^9, output format |
| Brute force | 3 min | Set per window, count up; cost n · k |
| The observation | 4 min | mex ≤ k by pigeonhole; ignore values above k; counts of 0..k |
| Choose the query structure | 5 min | Rescan is O(k); √k blocks or a sorted set of missing values |
| Code | 10 min | Counts, `TreeSet`, the enter / answer / leave order, fast I/O |
| Test | 5 min | Example, all values large, k = 1, duplicates, mex = k |

If stuck, write the counts for 0..k under a window that holds 0, 1, …, k − 1 and ask what the counting-up loop does there. That input shows both the bound (mex = k) and why rescanning is too slow.

## 9. Interviewer challenges

### About the idea

#### Why is the mex at most k? Prove it.

**What they are testing:** whether the key observation is understood or remembered.

**How to reason:** for the mex to be m, which values must the window contain?

**What I say:** "If the mex is m, all of 0, 1, …, m − 1 are in the window: m different values. A window has k values, so m ≤ k. Equality happens only when the window is exactly a permutation of 0..k − 1."

**Nuance:** the same argument bounds the mex of any collection of size s by s. That's why "first missing positive" problems can use the array itself as a table: the answer is at most n + 1.

#### Why not keep a `HashSet` of missing values?

**What they are testing:** knowing what each structure can answer.

**How to reason:** list the operations: insert, delete, and *minimum*.

**What I say:** "A hash set does insert and delete in O(1) expected, but it has no order, so finding the smallest element means scanning it. A sorted set (`TreeSet`) keeps order and gives the minimum in O(log k). The minimum is the whole point."

**Nuance:** a `boolean` array plus a scan is the rescanning alternative: fast updates, slow minimum. Every approach on this page is a different trade between those two operations.

#### Why not a `PriorityQueue` of missing values, which also gives the minimum?

**What they are testing:** knowledge of heap limitations, and lazy deletion.

**How to reason:** which operation is missing from a binary heap?

**What I say:** "A heap gives the minimum in O(1), but `PriorityQueue.remove(Object)` is a linear search, O(k). So I don't remove: when a value becomes present I leave it in the heap, and when it surfaces at the top I check its count and pop it if it's stale. Every missing value is in the heap at least once; stale copies are thrown away when they reach the top. That's O(log) amortized per operation, and it's what my JavaScript version does."

**Nuance:** the heap can grow to k + 1 + n entries with stale copies, more than the `TreeSet`'s k + 1. Fine here; worth saying.

### About complexity and alternatives

#### Your √k version and your TreeSet version: which is faster, and why?

**What they are testing:** the difference between asymptotic and real costs.

**How to reason:** count the work per step and the memory behaviour.

**What I say:** "On paper O(n log k) beats O(n √k). In practice, at k = 10^5, the √k version does at most a few hundred array reads per query on a small, cache-friendly array, while the `TreeSet` allocates boxed `Integer`s and chases tree pointers. I measured the whole Java programs at about 0.06 to 0.13 s for √k blocks and 0.10 to 0.19 s for the `TreeSet`. Both are far under the limit, so I'd choose by clarity."

**Nuance:** if the queries were rare and the updates frequent, the √k structure's O(1) update would win by a wider margin; with one query per update here, they're balanced.

#### What is the worst input for the rescanning version?

**What they are testing:** constructing adversarial inputs, which is also how you test.

**How to reason:** the scan costs mex + 1 per window, so make every mex large.

**What I say:** "Repeat 0, 1, …, k − 1. Every window of size k is a rotation of 0..k − 1, so every mex is k and every scan is k + 1 long. With n = 2 · 10^5 and k = 10^5 that's 10^10 steps; I measured 7 seconds. On random values the same program runs in 0.12 s, so random tests alone wouldn't catch it."

**Nuance:** the √k and tree versions have no bad inputs: their per-step cost does not depend on the values.

## 10. Follow-up questions the interviewer might ask

**"Return the smallest missing *positive* integer of each window instead."**
The same with 1..k + 1 in place of 0..k: the answer is at most k + 1 by the same pigeonhole argument. Track counts of 1..k + 1 and a sorted set of the missing ones. O(n log k).

**"Return the second smallest missing value of each window."**
It is at most k + 1, so track 0..k + 1. With a `TreeSet`, `missing.higher(missing.first())`. O(n log k).

**"The queries are arbitrary ranges [l, r], not fixed windows."**
Offline: sort the queries by r, sweep r from left to right, and store for each value v ≤ n its last position seen so far in a segment tree over values that keeps the minimum last position per range. The mex of [l, r] is the smallest v whose last position is before l (or never seen), found by walking down the tree. O((n + q) log n).

**"The values arrive as a stream, and the window is the last k values."**
The algorithm is already online: it needs only the value that leaves, so keep the last k values in a ring buffer of size k. Memory O(k), time O(log k) per value.

**"Values can also be changed in place, and you are asked for the mex of the whole array after each change."**
That is the medium practice exercise below: counts over 0..n and a sorted set of missing values, O(log n) per change.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming the mex is at most the largest value, or tracking every value.** Values reach 10^9; the bound that matters is k, from the window size, not from the values.
- **Removing a value from the window's set when one copy leaves.** Duplicates: the value is present until its last copy leaves. Without counts, `4 3` / `0 0 5 5` prints `1 0` instead of `1 1` (verified).
- **Judging the rescanning version by random tests.** It runs in 0.12 s on random values and 7 s on the cyclic input with the same n and k.
- **Using a hash set to find a minimum.** It has no order.

### Implementation mistakes

> [!MISTAKE] Sizing the counts for 0..k − 1 instead of 0..k
> The mex can equal k, so the value k must be tracked. With `count = new int[k]`, the rescanning program crashes with `ArrayIndexOutOfBoundsException: Index 4 out of bounds for length 4` on Example 1's last window; a `TreeSet` filled with 0..k − 1 only throws `NoSuchElementException` from `first()` on the same window (both verified).

- **Not skipping values above k.** `count[v]` with v = 7 and k = 4 throws `ArrayIndexOutOfBoundsException: Index 7 out of bounds for length 5` on Example 1 (verified).
- **Recording the answer after the leaving value is removed.** The window then has only k − 1 values; answer, *then* remove.
- **Printing each answer with its own `System.out.println`.** Up to 2 · 10^5 separate writes; build one string.
- **Reading with `Scanner`.** Much slower per number than reading the bytes at once.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window whose summary is "the smallest value not present". It combines three ideas: **bound the answer** to shrink the universe of values (mex ≤ k), **frequency counts** to know when a value really enters or leaves (crossing zero), and an **ordered structure over the missing values** (sorted set, lazy heap, segment tree or √k blocks) to answer the minimum quickly.

**Signals in the problem statement:**

- "smallest missing", "first absent", "mex", "lowest free".
- A window or a collection of bounded size, with values from a much larger range.
- Values that repeat, so "present" means "count above zero".

**Related problems in this list:**

- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same counts-crossing-zero bookkeeping, counting distinct values instead of finding the smallest missing one.
- [[cses-sliding-window-mode|Sliding Window Mode]]: counts per value again, with a structure over the counts to find the most frequent value.
- [[cses-sliding-window-median|Sliding Window Median]]: a sliding window that needs an ordered structure (two heaps or a sorted multiset).
- [[nc-first-missing-positive|First Missing Positive]]: the smallest missing positive of a whole array, where the same pigeonhole bound lets the array serve as its own table.
- [[cses-sliding-window-sum|Sliding Window Sum]] and [[cses-sliding-window-or|Sliding Window Or]]: the simplest fixed windows, where the summary is a single number.

**Takeaway:** when the answer is "the smallest thing not present", first bound it (k values cannot cover k + 1 slots), then keep the absent candidates in a structure that knows its minimum.

### Practice exercises

**Easy: mex of an array.** Given an int array `a` of length n with non-negative values, return its mex in O(n) time. For `[3, 0, 1, 7]` the answer is 2.

> [!HINT] Hint
> The mex of n values is at most n. A `boolean` array of size n + 1 is enough; ignore values above n.

```java title="Practice (easy): mex of an array"
static int mexOfArray(int[] a) {
    int n = a.length;
    boolean[] seen = new boolean[n + 1];         // seen[v] for v in 0..n
    for (int v : a) {
        if (v <= n) seen[v] = true;              // a value above n can never be the mex
    }
    int mex = 0;
    while (seen[mex]) mex++;                     // stops by n
    return mex;
}
```

**Medium: mex after each change.** Given an array `a` of length n and a list of changes `{position, value}`, apply them one at a time and return the mex of the whole array after each one. For `a = [0, 2, 5]` and changes `{2, 1}`, `{0, 3}`, `{1, 0}`, the arrays become `[0, 2, 1]`, `[3, 2, 1]`, `[3, 0, 1]` and the answers are `[3, 0, 2]`.

> [!HINT] Hint
> A change is one value leaving and one entering, exactly like a window slide. The array has n values, so its mex is at most n: counts over 0..n and a `TreeSet` of the missing ones.

```java title="Practice (medium): mex after each change"
static int[] mexAfterUpdates(int[] a, int[][] updates) {
    int n = a.length;
    int[] count = new int[n + 1];
    TreeSet<Integer> missing = new TreeSet<>();
    for (int v = 0; v <= n; v++) missing.add(v);
    for (int v : a) {
        if (v <= n && count[v]++ == 0) missing.remove(v);
    }
    int[] answers = new int[updates.length];
    for (int q = 0; q < updates.length; q++) {
        int position = updates[q][0];
        int value = updates[q][1];
        int old = a[position];
        if (old <= n && --count[old] == 0) missing.add(old);       // the old value leaves
        a[position] = value;
        if (value <= n && count[value]++ == 0) missing.remove(value); // the new value enters
        answers[q] = missing.first();
    }
    return answers;
}
```

**Hard: shortest subarray with mex at least m.** Given non-negative ints `a` and m ≥ 1, return the length of the shortest subarray that contains every value 0..m − 1 (so its mex is at least m), or −1 if none exists. For `[2, 0, 5, 1, 0, 2]` and m = 3 the answer is 3 (`1 0 2`).

> [!HINT] Hint
> Now the window size varies. Adding elements can only keep a subarray valid, so use two pointers: extend the right end; while the window contains all of 0..m − 1, record its length and move the left end. Keep counts of 0..m − 1 and the number of them that are present.

```java title="Practice (hard): shortest subarray with mex at least m"
static int shortestWithMexAtLeast(int[] a, int m) {
    int[] count = new int[m];                    // copies of each needed value in the window
    int covered = 0;                             // how many of 0..m-1 have count > 0
    int best = Integer.MAX_VALUE;
    int left = 0;
    for (int right = 0; right < a.length; right++) {
        int v = a[right];
        if (v < m && count[v]++ == 0) covered++;
        while (covered == m) {                   // valid: record it, then try a shorter one
            best = Math.min(best, right - left + 1);
            int w = a[left++];
            if (w < m && --count[w] == 0) covered--;
        }
    }
    return best == Integer.MAX_VALUE ? -1 : best;
}
```

All three solutions were checked against brute force on 20,000 random small inputs.

## 13. 60-second revision card

**Key insight:** k values cannot cover the k + 1 numbers 0..k, so the mex is at most k: track only 0..k, ignore larger values.

**Invariant:** `count[v]` = copies of v in the window (v ≤ k); `missing` = {v ≤ k : count[v] = 0}; answer = `missing.first()`, never empty.

**Complexity:** O(n log k) time, O(k) space with a `TreeSet`. √k blocks: O(n √k), plain arrays. Segment tree: O(n log k), plain arrays.

**Code skeleton:**

```java title="Sliding Window Mex, counts plus a TreeSet"
import java.io.IOException;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] input = System.in.readAllBytes();   // the whole input at once: fast for 2 * 10^5 numbers
        int[] position = {0};
        int n = nextInt(input, position);
        int k = nextInt(input, position);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextInt(input, position);
        }
        int[] mex = mexWithMissingSet(x, k);
        StringBuilder out = new StringBuilder();   // one write for up to 2 * 10^5 numbers
        for (int i = 0; i < mex.length; i++) {
            if (i > 0) out.append(' ');
            out.append(mex[i]);
        }
        System.out.println(out);
    }

    /**
     * Keeps the values of 0..k that are missing from the window in a sorted set.
     * The mex is the smallest of them.
     */
    static int[] mexWithMissingSet(int[] x, int k) {
        int[] count = new int[k + 1];              // count[v]: copies of v in the window, v <= k
        TreeSet<Integer> missing = new TreeSet<>();
        for (int v = 0; v <= k; v++) {
            missing.add(v);                        // the empty window misses everything
        }
        int[] result = new int[x.length - k + 1];
        for (int end = 0; end < x.length; end++) {
            int v = x[end];
            if (v <= k && count[v]++ == 0) missing.remove(v);   // first copy enters
            int start = end - k + 1;
            if (start < 0) continue;               // the first window is not full yet
            result[start] = missing.first();       // never empty: k values cannot cover 0..k
            int w = x[start];
            if (w <= k && --count[w] == 0) missing.add(w);      // last copy leaves
        }
        return result;
    }

    /** Reads the next non-negative integer, skipping spaces and line breaks. */
    static int nextInt(byte[] input, int[] position) {
        int p = position[0];
        while (input[p] < '0' || input[p] > '9') p++;
        int value = 0;
        while (p < input.length && input[p] >= '0' && input[p] <= '9') {
            value = value * 10 + (input[p++] - '0');
        }
        position[0] = p;
        return value;
    }
}
```

**Main traps:**

- Size the counts k + 1 (the mex can be k), and skip values above k.
- Remove from `missing` only on 0 → 1, add back only on 1 → 0 (duplicates).
- Answer after the new value enters, before the old one leaves.
- One output string; byte-level input.

**What to say in one breath:** "A window of k values has mex at most k, so I count only 0..k and keep the values with count zero in a TreeSet. A value leaves the set when its count goes 0 to 1 and returns when it drops back to 0, and each window's mex is the set's first element: O(n log k) with no hashing."
