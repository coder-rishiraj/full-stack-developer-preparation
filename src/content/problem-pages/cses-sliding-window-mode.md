---
problemId: cses-sliding-window-mode
title: Sliding Window Mode
source: cses
sourceUrl: https://cses.fi/problemset/task/3224
difficulty: medium
patterns: [sliding-window, frequency-counting, hashing, range-queries, heap]
relatedLessons: [a2-sliding-window, a2-frequency-counting, a2-hashing, c1-treemap, a7-min-heap, a12-segment-trees, a3-binary-search]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n positive integers and a window length k. A frame k numbers wide starts at the left end of the array and moves one step to the right at a time, stopping in n − k + 1 positions. For each position, report the value that occurs **most often** inside the frame (the *mode*). If several values tie for most often, report the **smallest** of them. This is a whole program: it reads standard input and writes standard output.

A real-life picture: a radio station logs the genre of every song it plays, and for every block of k consecutive songs the producer wants "the genre we played most". When two genres were played equally often, the producer wants the one that comes first in the station's numbered list of genres.

**Example 1**

- Input: `7 3` on the first line, `1 2 1 3 2 2 1` on the second
- Output: `1 1 1 2 2`
- Why: `1 2 1` has 1 twice: 1. `2 1 3` has three values once each, a three-way tie: the smallest, 1. `1 3 2`: again all once: 1. `3 2 2`: 2 twice: 2. `2 2 1`: 2.

**Example 2**

- Input: `6 4` on the first line, `5 3 5 3 9 9` on the second
- Output: `3 3 9`
- Why: `5 3 5 3` has 5 and 3 twice each: the tie goes to the smaller value, 3, even though 5 came first. `3 5 3 9` has 3 twice: 3. `5 3 9 9` has 9 twice: 9.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for every value.
- The first line has n and k, the second line the n values.
- The output is n − k + 1 values on one line, separated by spaces.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Keeping the counts up to date as the frame slides is the easy half; finding the winner without looking at every count again, with the right tie-break, is the real problem.

**How to practise**

1. Set a timer for 30 minutes.
2. Write the slowest program you are sure is correct, and estimate its running time for n = 2 · 10^5 and k = 10^5.
3. Make the counts slide in O(1) per step. Then ask what is still slow, and on which inputs.
4. Ask which operations you need on the pairs (value, count): change one count by one, and find the best pair. Which data structures offer both cheaply?
5. Test your tie-break on `5 3 5 3` (answer 3) and on a window where every value appears once (answer: the window's minimum).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Between two neighbouring windows, one value's count goes down by one and one value's count goes up by one. Everything else is the same. You need something that can absorb those two small changes and still tell you "which value has the biggest count, smallest value first among equals" quickly.

> [!HINT] Hint 2: the kind of tool you need
> Rank the values of the window by (count descending, value ascending). You need to change one value's position in that ranking at each update and read the first element. A balanced search tree (an ordered set) keyed by that pair does both in O(log k). Another option is to index the values by their rank in sorted order and build a tree over those ranks in which every node remembers the best value of its range.

> [!HINT] Hint 3: almost the whole plan
> Keep a count per value. Keep an ordered set of keys, one per value present in the window, where a key packs (k − count) and the value into one `long`: key = (k − count) · 2^30 + value. A smaller key means a higher count, and for equal counts a smaller value. To change a value's count, remove its old key, insert its new key. At each window print `first() mod 2^30`. Slide by removing `x[right − k]` and adding `x[right]`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `1 1 1 2 2` for Example 1 and `3 3 9` for Example 2
- [ ] I can explain what is slow about keeping counts and scanning them for each window
- [ ] My tie-break picks the smallest value, not the first or the last one seen
- [ ] I have checked that no intermediate number in my code overflows

## 3. Interview script: understand the problem (≈3 min)

I treat it as if an interviewer had posed it. The tie rule is the part to pin down first.

**Me:** For each window of k consecutive positions, left to right, I print the value with the highest count in that window. If several values share the highest count, I print the smallest of those values, by numeric value, not by position?

**Interviewer:** Yes, the smallest value among those with the highest count.

**Me:** So a window whose values all appear once prints its minimum. And with k = 1 every window prints its single value.

**Interviewer:** Right.

**Me:** Let me do Example 2 by hand to be sure about ties. `5 3 5 3 9 9`, k = 4. Window 1: `5 3 5 3`, counts 5 → 2, 3 → 2, a tie at 2, smallest is 3. Window 2: 5 leaves (5 → 1), 9 arrives (9 → 1): `3 5 3 9`, 3 has 2, nobody else does: 3. Window 3: 3 leaves (3 → 1), 9 arrives (9 → 2): `5 3 9 9`, 9 has 2: 9. Output `3 3 9`.

**Me:** Sizes: n up to 2 · 10^5, values up to 10^9, fit in an `int`. Counts are at most k. The output is up to 2 · 10^5 numbers, so I build it in one `StringBuilder` and read with a `BufferedReader`.

**Me:** A remark before I design anything: going from one window to the next changes exactly two counts, by one each. Keeping counts is cheap. The question is how to find the winner after each change without looking at all the counts.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Recounting or rescanning each window costs n · k, up to 10^10 at k = n/2: too slow for 1 s. Aim for O(n log n). |
| 1 ≤ x_i ≤ 10^9 | Values fit an `int`, but an array indexed by value would need 10^9 slots: use a hash map, or compress the values to ranks 0..D − 1. When packing (count, value) into one number, the value needs 30 bits (2^30 > 10^9). |
| Output: n − k + 1 values on one line | Build one string and write it once. |
| Time limit 1 s | Fast input, no per-number printing, and an O(log) structure at most per update. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Ties go to the smallest value | The ranking order is (count descending, then value ascending); a structure that only tracks the highest count is not enough. |
| Windows are reported left to right | One left-to-right pass, one answer per window. |
| k = 1 and k = n are allowed | Start printing when the first window is full (index k − 1); with k = n that is also the last index. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens until it has n of them. |
| A trailing space or newline in the output is accepted | CSES compares tokens; I print single spaces and one newline anyway. |

### Edge cases I will keep in mind

- n = 1, or k = 1: every window's answer is its only value.
- Every value in a window different: the answer is the window's minimum.
- All values equal: the answer is that value everywhere.
- A tie between the oldest value of the window and a new one, as in `7 2 7 2 2` with k = 3 (answers `7 2 2`).
- The current mode's copy leaves and it stops being the mode, as in `4 4 1 1 1 4` with k = 3.
- Values at the limits, 1 and 10^9, in ties.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the length of the array, **k** the window length, and **D** the number of different values in the whole array (D ≤ n). The window that **ends** at index `right` (0-based) is x[right − k + 1 .. right]. The ranking order is: a higher count beats a lower count, and for equal counts the smaller value wins. All four programs below print the same thing; they differ in how they find the winner.

```text
index:      0   1   2   3   4   5
value:      5   3   5   3   9   9

window 0:  [5   3   5   3]            counts 5:2 3:2       tie at 2 -> 3
window 1:      [3   5   3   9]        counts 3:2 5:1 9:1   -> 3
window 2:          [5   3   9   9]    counts 5:1 3:1 9:2   -> 9
```

### Alternative: count every window from scratch

Far too slow for the largest tests (O(n · k)), so not a numbered approach. It is the definition turned into code.

#### What I say out loud

> "The literal version: for each window, count its k values in a fresh hash map, then walk the map and keep the best pair, where 'better' means a higher count, or the same count and a smaller value. k steps to count and up to k to scan, per window: n · k overall, 10^10 at k = n/2."

#### Intuition

To know which value appears most, count them all, then look at the counts.

#### Algorithm

1. For `start` from 0 to n − k:
   - `count` = new empty map; for each i from `start` to `start + k − 1`, increase `count[x[i]]`;
   - walk the map, keeping `bestCount` and `bestValue`: replace them when `c > bestCount`, or `c == bestCount` and `value < bestValue`;
   - append `bestValue`.
2. Print the output once.

#### Why it is correct

- **The counts are right:** each window's map is built from nothing out of exactly its k values.
- **The winner is right:** the walk compares every (value, count) pair of the window with the best so far, using exactly the problem's order, so it ends with the best pair. The order of the walk does not matter, because the comparison breaks ties by value, not by which entry came first.

#### Dry run

Example 2, `6 4` / `5 3 5 3 9 9`.

| start | Window | Counts | Best after the walk |
|---|---|---|---|
| 0 | 5 3 5 3 | {5: 2, 3: 2} | count 2, value 3 |
| 1 | 3 5 3 9 | {3: 2, 5: 1, 9: 1} | count 2, value 3 |
| 2 | 5 3 9 9 | {5: 1, 3: 1, 9: 2} | count 2, value 9 |

Prints `3 3 9`.

#### Java code

```java title="Alternative: count every window from scratch (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);
        System.out.println(modeByRecounting(x, k));
    }

    /** For every window, counts its k values from zero, then picks the winner. */
    static String modeByRecounting(int[] x, int k) {
        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= x.length; start++) {
            Map<Integer, Integer> count = new HashMap<>();
            for (int i = start; i < start + k; i++) {
                count.merge(x[i], 1, Integer::sum);
            }
            if (start > 0) {
                out.append(' ');
            }
            out.append(bestOf(count));
        }
        return out.toString();
    }

    /** The value with the highest count; among equal counts, the smallest value. */
    static int bestOf(Map<Integer, Integer> count) {
        int bestValue = Integer.MAX_VALUE;
        int bestCount = 0;
        for (Map.Entry<Integer, Integer> e : count.entrySet()) {
            int value = e.getKey();
            int c = e.getValue();
            if (c > bestCount || (c == bestCount && value < bestValue)) {
                bestCount = c;
                bestValue = value;
            }
        }
        return bestValue;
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

The JavaScript programs on this page read all of standard input at once and parse the digits by hand, which is much faster than splitting lines for 2 · 10^5 numbers. Values are at most 10^9, far below 2^53 − 1 (about 9 · 10^15, the largest integer a `Number` holds exactly), so plain `Number`s are exact and no `BigInt` is needed anywhere on this page, including the packed keys of Approach 1 (at most about 2.1 · 10^14).

```javascript title="Alternative: count every window from scratch (JavaScript)"
// Reads every number from standard input in one go (much faster than reading line by line).
function readNumbers() {
  const data = require('fs').readFileSync(0, 'utf8');
  const numbers = [];
  let value = 0;
  let inNumber = false;
  for (let i = 0; i < data.length; i++) {
    const c = data.charCodeAt(i);
    if (c >= 48 && c <= 57) {           // a digit '0'..'9'
      value = value * 10 + (c - 48);
      inNumber = true;
    } else if (inNumber) {
      numbers.push(value);
      value = 0;
      inNumber = false;
    }
  }
  if (inNumber) numbers.push(value);
  return numbers;
}

// The value with the highest count; among equal counts, the smallest value.
function bestOf(count) {
  let bestValue = Infinity;
  let bestCount = 0;
  for (const [value, c] of count) {
    if (c > bestCount || (c === bestCount && value < bestValue)) {
      bestCount = c;
      bestValue = value;
    }
  }
  return bestValue;
}

const numbers = readNumbers();
const n = numbers[0];
const k = numbers[1];
const x = numbers.slice(2, 2 + n);       // values up to 10^9: exact in a Number

const answers = [];
for (let start = 0; start + k <= n; start++) {
  const count = new Map();               // counted from zero for every window
  for (let i = start; i < start + k; i++) {
    count.set(x[i], (count.get(x[i]) || 0) + 1);
  }
  answers.push(bestOf(count));
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n · k) expected.** Line by line:

- The outer loop runs n − k + 1 times.
- Counting: k map updates, O(1) each on average if the hash codes spread well: O(k) expected.
- The walk: one step per different value in the window, at most k.
- Total: (n − k + 1) · O(k), about n²/4 = 10^10 at k ≈ n/2.

Measured on my machine (shared with other jobs, so times vary): 7.5 s in Java and 12.0 s in JavaScript already at n = 2 · 10^4 with k = 10^4.

#### Space complexity

**O(n)** for the array and output, plus O(k) for one window's map.

#### The bridge to the next approach

> "The counting part is pure waste: neighbouring windows share k − 1 values. I can keep one map and update it as the frame slides: the leaving value's count goes down by one, the arriving value's count goes up by one. That makes the counting O(1) per window. Let me do that first and see what's left."

### Alternative: slide the counts, but scan them for every window

Still too slow in the worst case (O(n · k)), but it is the natural second step, and it is fast when the window holds few different values.

#### What I say out loud

> "One map for the whole run. For each new index, decrease the count of the value that leaves (removing it from the map at 0) and increase the count of the value that arrives. Then walk the map to find the winner. The counting is now O(1) per window, but the walk still visits every value in the window: up to k of them when the values are all different. So it's still n · k in the worst case."

#### Intuition

Updating the counts is easy because only two of them change. Finding the maximum of a collection that changes a little each time is the part that still costs a full look.

#### Algorithm

1. `count` = empty map.
2. For `right` from 0 to n − 1:
   - if `right ≥ k`: decrease `count[x[right − k]]`, removing the key at 0;
   - increase `count[x[right]]`;
   - if `right ≥ k − 1`: walk the map exactly as in the previous alternative and append the winner.
3. Print once.

#### Why it is correct

- **Invariant:** after index `right`, the map holds exactly the values of x[max(0, right − k + 1) .. right] with their counts. It holds for the empty window, and each step removes the index that leaves (`right − k`) and adds the one that arrives (`right`).
- **The walk is the same comparison as before**, now over the current window's counts, so it returns the right winner.

#### Dry run

Example 2, `6 4` / `5 3 5 3 9 9`.

| right | Leaves | Arrives | count after the step | Walk result | Printed |
|---|---|---|---|---|---|
| 0 | | 5 | {5: 1} | | |
| 1 | | 3 | {5: 1, 3: 1} | | |
| 2 | | 5 | {5: 2, 3: 1} | | |
| 3 | | 3 | {5: 2, 3: 2} | tie at 2: 3 | 3 |
| 4 | 5 (2 → 1) | 9 | {5: 1, 3: 2, 9: 1} | 3 | 3 |
| 5 | 3 (2 → 1) | 9 (1 → 2) | {5: 1, 3: 1, 9: 2} | 9 | 9 |

Prints `3 3 9`.

#### Java code

```java title="Alternative: slide the counts, scan them per window (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);
        System.out.println(modeByScanningCounts(x, k));
    }

    /** Keeps the window's counts up to date in O(1) per slide, but still scans them per window. */
    static String modeByScanningCounts(int[] x, int k) {
        Map<Integer, Integer> count = new HashMap<>(); // value -> copies inside the window
        StringBuilder out = new StringBuilder();
        for (int right = 0; right < x.length; right++) {
            if (right >= k) {
                int leaving = x[right - k];                    // the oldest value leaves first
                int copies = count.get(leaving) - 1;
                if (copies == 0) {
                    count.remove(leaving);                     // keep only values in the window
                } else {
                    count.put(leaving, copies);
                }
            }
            count.merge(x[right], 1, Integer::sum);            // then x[right] enters
            if (right >= k - 1) {
                if (right > k - 1) {
                    out.append(' ');
                }
                out.append(bestOf(count));                     // the slow part: one pass over the map
            }
        }
        return out.toString();
    }

    /** The value with the highest count; among equal counts, the smallest value. */
    static int bestOf(Map<Integer, Integer> count) {
        int bestValue = Integer.MAX_VALUE;
        int bestCount = 0;
        for (Map.Entry<Integer, Integer> e : count.entrySet()) {
            int value = e.getKey();
            int c = e.getValue();
            if (c > bestCount || (c == bestCount && value < bestValue)) {
                bestCount = c;
                bestValue = value;
            }
        }
        return bestValue;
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

```javascript title="Alternative: slide the counts, scan them per window (JavaScript)"
// Reads every number from standard input in one go (much faster than reading line by line).
function readNumbers() {
  const data = require('fs').readFileSync(0, 'utf8');
  const numbers = [];
  let value = 0;
  let inNumber = false;
  for (let i = 0; i < data.length; i++) {
    const c = data.charCodeAt(i);
    if (c >= 48 && c <= 57) {           // a digit '0'..'9'
      value = value * 10 + (c - 48);
      inNumber = true;
    } else if (inNumber) {
      numbers.push(value);
      value = 0;
      inNumber = false;
    }
  }
  if (inNumber) numbers.push(value);
  return numbers;
}

// The value with the highest count; among equal counts, the smallest value.
function bestOf(count) {
  let bestValue = Infinity;
  let bestCount = 0;
  for (const [value, c] of count) {
    if (c > bestCount || (c === bestCount && value < bestValue)) {
      bestCount = c;
      bestValue = value;
    }
  }
  return bestValue;
}

const numbers = readNumbers();
const n = numbers[0];
const k = numbers[1];
const x = numbers.slice(2, 2 + n);       // values up to 10^9: exact in a Number

const count = new Map();                 // value -> copies inside the window
const answers = [];
for (let right = 0; right < n; right++) {
  if (right >= k) {
    const leaving = x[right - k];                          // the oldest value leaves first
    const copies = count.get(leaving) - 1;
    if (copies === 0) count.delete(leaving);               // keep only values in the window
    else count.set(leaving, copies);
  }
  count.set(x[right], (count.get(x[right]) || 0) + 1);   // then x[right] enters
  if (right >= k - 1) answers.push(bestOf(count));         // the slow part: one pass over the map
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n · d) expected, where d is the largest number of different values in a window (d ≤ k), so O(n · k) in the worst case.** Line by line:

- The loop runs n times; the leave and arrive updates are O(1) expected each.
- The walk visits every entry of the map, which holds exactly the window's different values: d steps, up to k.
- Total: O(n) for the updates plus (n − k + 1) · O(d) for the walks.

Measured: with only 10 different values it handles n = 2 · 10^5 and k = 10^5 in 0.46 s, because each walk has at most 10 entries. With values all different it took 1.9 s (Java) and 1.0 s (JavaScript) at n = 2 · 10^4 and k = 10^4, and n = 2 · 10^5 with k = 10^5 is 100 times more work again.

#### Space complexity

**O(n)** for the array and output, plus O(k) for the map.

#### The bridge to the next approach

> "So the slow part is now only 'find the best (count, value) pair', and between two windows only two pairs change. That's the classic job of a structure that keeps items **sorted** while you insert and delete: a balanced search tree. If I keep one entry per value, ordered by count descending and then value ascending, the winner is the first entry, and each count change is one delete plus one insert: O(log k). In Java that's a `TreeSet`. I need one comparable key per value; I can pack the pair into a `long`."

### Approach 1: An ordered set of (count, value) keys

#### What I say out loud

> "I keep the counts in a hash map, and next to it a `TreeSet<Long>` with one key per value in the window. The key packs the pair so that the natural order of the numbers is my ranking: key = (k − count) · 2^30 + value. A higher count gives a smaller first part, and since every value is below 2^30, equal counts are ordered by value. The smallest key is the answer, and the value is key mod 2^30. When a count changes, I remove the old key and add the new one. Two changes per window, each O(log k): O(n log k)."

#### Intuition

Think of a leaderboard. Every value in the window has one line on the board, sorted best first. When the frame slides, one value's score drops by one and another's rises by one: you erase their two lines and write them back in their new places. The leader is always the top line. A balanced tree is a leaderboard where erasing and inserting a line costs O(log k) instead of rewriting the board.

Packing two numbers into one key works like a two-part sort key, the way a library sorts by "shelf, then position on the shelf":

```text
key = (k - count) * 2^30 + value        with 2^30 = 1,073,741,824 > 10^9

              high part                 low part (30 bits)
           +----------------+------------------------------+
  key  =   |   k - count    |            value             |
           +----------------+------------------------------+
           smaller = better            smaller = better
           (higher count)              (only decides ties)

Example 2, k = 4:  count 2, value 3  ->  2 * 2^30 + 3 = 2147483651
                   count 2, value 5  ->  2 * 2^30 + 5 = 2147483653
                   count 1, value 9  ->  3 * 2^30 + 9 = 3221225481
```

Since `value < 2^30`, the low part never spills into the high part, so comparing keys compares the high parts first and the values only when the high parts are equal.

#### Algorithm

1. `count` = empty map; `ranking` = empty ordered set of `long`s.
2. To change the count of v by δ (+1 or −1):
   - `before = count[v]` (0 if absent), `after = before + δ`;
   - if `before > 0`, remove `key(before, v)` from `ranking`;
   - if `after > 0`, add `key(after, v)` and store `count[v] = after`; otherwise delete v from `count`.
3. For `right` from 0 to n − 1:
   - if `right ≥ k`, change `x[right − k]` by −1 (the oldest value leaves first);
   - change `x[right]` by +1;
   - if `right ≥ k − 1`, append `ranking.first() mod 2^30`.
4. Print once.

#### Why it is correct

- **The key order is the ranking order.** Write key = h · 2^30 + v with h = k − count and 1 ≤ v < 2^30. If h₁ < h₂ then h₁ · 2^30 + v₁ < h₁ · 2^30 + 2^30 ≤ h₂ · 2^30 ≤ h₂ · 2^30 + v₂, so a higher count always gives a smaller key. If h₁ = h₂, the keys compare like v₁ and v₂. So the smallest key belongs to the highest count, smallest value first.
- **h is never negative:** the oldest value leaves before the new one arrives, so the window never holds more than k values and no count exceeds k.
- **Invariant:** after each change, `ranking` holds exactly one key per value present in the window, namely `key(count[v], v)`. Each change removes the value's old key (if it had one) and inserts its new key (if it is still present), so the set and the map stay in step.
- **The map is right** by the same sliding argument as the previous alternative.
- **So `first()` is the winner**, and `first() mod 2^30` recovers its value exactly, since the low 30 bits are the value.
- **Different values never share a key:** equal keys would mean equal h and equal v.

The 30-second version: "I keep counts in a map and, in a `TreeSet<Long>`, one key per present value: (k − count) · 2^30 + value. Smaller key means higher count, then smaller value, because values are below 2^30. Each slide changes two counts, and each change is one removal and one insertion in the tree. The first key gives the answer. O(n log k), plus the hash map's expected O(1) per update."

#### Dry run

Example 2, `6 4` / `5 3 5 3 9 9`, k = 4. The ranking is shown as (count, value) pairs in key order, best first; the program stores the packed keys from the diagram above. I printed these states from the program to check the table.

| right | Change | ranking after the step (best first) | Printed |
|---|---|---|---|
| 0 | 5: 0 → 1 | (1, 5) | |
| 1 | 3: 0 → 1 | (1, 3), (1, 5) | |
| 2 | 5: 1 → 2 | (2, 5), (1, 3) | |
| 3 | 3: 1 → 2 | (2, 3), (2, 5) | 3 |
| 4 | 5: 2 → 1, then 9: 0 → 1 | (2, 3), (1, 5), (1, 9) | 3 |
| 5 | 3: 2 → 1, then 9: 1 → 2 | (2, 9), (1, 3), (1, 5) | 9 |

At right = 3 the two count-2 keys are 2147483651 (value 3) and 2147483653 (value 5): the first one wins the tie by its low bits.

#### Java code

```java title="Approach 1: an ordered set of (count, value) keys (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    /** 2^30 = 1,073,741,824 is larger than any value (at most 10^9), so a key keeps the value intact. */
    static final long SHIFT = 1L << 30;

    static int k;
    static Map<Integer, Integer> count;   // value -> copies inside the window
    static TreeSet<Long> ranking;         // one key per value inside the window, best first

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);
        count = new HashMap<>();
        ranking = new TreeSet<>();

        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            if (right >= k) {
                change(x[right - k], -1);              // the oldest value leaves first
            }
            change(x[right], +1);                      // then x[right] enters
            if (right >= k - 1) {
                if (right > k - 1) {
                    out.append(' ');
                }
                out.append(ranking.first() % SHIFT);   // smallest key = the mode
            }
        }
        System.out.println(out);
    }

    /**
     * Orders pairs so that a HIGHER count gives a SMALLER key, and equal counts are ordered by value:
     * key = (k - count) * 2^30 + value. The smallest key is then the mode, ties to the smaller value.
     * A count never exceeds k (the oldest value leaves before the new one enters), so k - count >= 0.
     */
    static long key(int c, int value) {
        return (k - c) * SHIFT + value;
    }

    /** Adds delta (+1 or -1) to the count of value, keeping the ranking in step. */
    static void change(int value, int delta) {
        int before = count.getOrDefault(value, 0);
        int after = before + delta;
        if (before > 0) {
            ranking.remove(key(before, value));        // its old position in the ranking
        }
        if (after > 0) {
            ranking.add(key(after, value));
            count.put(value, after);
        } else {
            count.remove(value);                       // no copies left: drop it entirely
        }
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

JavaScript has no built-in balanced search tree. The shortest correct substitute is a binary **min-heap** of the same keys with *lazy deletion*: when a value's count changes, push its new key and leave the old one in the heap; when reading the answer, throw away keys from the top while they are out of date (their value's current count differs from the count packed in the key). The top that survives is the smallest **current** key, because every current pair was pushed when it became current and nothing current is ever thrown away.

```javascript title="Approach 1 in JavaScript: the same keys in a min-heap with lazy deletion"
// Reads every number from standard input in one go (much faster than reading line by line).
function readNumbers() {
  const data = require('fs').readFileSync(0, 'utf8');
  const numbers = [];
  let value = 0;
  let inNumber = false;
  for (let i = 0; i < data.length; i++) {
    const c = data.charCodeAt(i);
    if (c >= 48 && c <= 57) {           // a digit '0'..'9'
      value = value * 10 + (c - 48);
      inNumber = true;
    } else if (inNumber) {
      numbers.push(value);
      value = 0;
      inNumber = false;
    }
  }
  if (inNumber) numbers.push(value);
  return numbers;
}

// JavaScript has no built-in ordered set, so this uses a binary min-heap of the same keys
// with "lazy deletion": outdated keys stay in the heap and are thrown away when they reach the top.
class MinHeap {
  constructor() { this.items = []; }
  get size() { return this.items.length; }
  top() { return this.items[0]; }
  push(key) {
    const a = this.items;
    a.push(key);
    let i = a.length - 1;
    while (i > 0) {                      // move up while smaller than the parent
      const parent = (i - 1) >> 1;
      if (a[parent] <= key) break;
      a[i] = a[parent];
      i = parent;
    }
    a[i] = key;
  }
  pop() {
    const a = this.items;
    const last = a.pop();
    if (a.length === 0) return;
    let i = 0;
    while (true) {                       // move the last key down from the root
      let child = 2 * i + 1;
      if (child >= a.length) break;
      if (child + 1 < a.length && a[child + 1] < a[child]) child++;
      if (a[child] >= last) break;
      a[i] = a[child];
      i = child;
    }
    a[i] = last;
  }
}

const SHIFT = 2 ** 30;                   // larger than any value (at most 10^9)

const numbers = readNumbers();
const n = numbers[0];
const k = numbers[1];
const x = numbers.slice(2, 2 + n);

// key = (k - count) * 2^30 + value: a higher count gives a smaller key, ties go to the smaller value.
// A count never exceeds k (the oldest value leaves before the new one enters), so k - count >= 0.
// The largest key is below 2 * 10^5 * 2^30, about 2.1 * 10^14 < 2^53, so a Number holds it exactly.
const key = (c, value) => (k - c) * SHIFT + value;

const count = new Map();                 // value -> copies inside the window
const heap = new MinHeap();

function change(value, delta) {
  const after = (count.get(value) || 0) + delta;
  if (after > 0) {
    count.set(value, after);
    heap.push(key(after, value));        // the old key, if any, is now outdated
  } else {
    count.delete(value);
  }
}

// A key is current when its value still has exactly the count the key was made with.
function isCurrent(topKey) {
  const value = topKey % SHIFT;
  const c = k - Math.floor(topKey / SHIFT);
  return count.get(value) === c;
}

const answers = [];
for (let right = 0; right < n; right++) {
  if (right >= k) change(x[right - k], -1); // the oldest value leaves first
  change(x[right], +1);                  // then x[right] enters
  if (right >= k - 1) {
    while (!isCurrent(heap.top())) heap.pop(); // discard outdated keys
    answers.push(heap.top() % SHIFT);
  }
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**Java: O(n log k) for the tree, plus O(n) expected for the hash map.** Line by line:

- The loop runs n times and makes at most two `change` calls.
- Each `change` does one map lookup and one map write (O(1) expected each) and at most one `TreeSet.remove` and one `TreeSet.add`. The set holds at most k keys (one per present value), and the `TreeSet` documentation promises "guaranteed log(n) time cost" for `add`, `remove` and `contains`, so O(log k) each.
- `ranking.first()` walks down the leftmost path of the tree: O(log k).
- The output: O(n).
- Total: O(n log k) for the tree work, plus the map's O(n) expected. The `HashMap` is the only part with an "expected" bound; it can be replaced by compressed ranks and an `int` array (as in Approach 2) to remove it.

**JavaScript (lazy heap): O(n log n).** Each step pushes at most two keys, so at most 2n keys enter the heap during the whole run, and each is popped at most once. Push and pop cost O(log(heap size)) = O(log n). Stale keys are why the bound is log n and not log k: the heap can hold up to 2n keys, not just one per present value.

Measured on my machine (shared with other jobs, so times vary) at n = 2 · 10^5, whole program: Java 0.17–0.65 s and JavaScript 0.07–0.24 s on random values with k = 10^5 (few or many different values), all-equal values, increasing values, and k = 2. On the hash-colliding input of [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]] (50,000 values sharing 4 buckets of the counts map), Java took 0.70–0.92 s: inside the limit, but the slowest of all my runs, and the extra cost is the `HashMap` of counts (Approach 2 needed 0.30–0.34 s on the same input).

#### Space complexity

**Java: O(k) extra:** the map and the set each hold one entry per present value, at most k, each a few tens of bytes (boxed `Long` keys and tree nodes). **JavaScript: O(n)**, because the heap keeps stale keys until they surface.

#### The bridge to the next approach

> "That works, and in Java it's the answer I'd give. But let me see if I can avoid the log factor. A trick from 'maximum frequency' problems: group values by count. Keep `bucket[c]` = the values whose count is c, and a pointer `maxCount`."

Here is that idea worked through, because where it breaks is the whole point.

- **The highest count is easy in O(1).** When a value arrives, its count goes c → c + 1: move it from `bucket[c]` to `bucket[c + 1]` and set `maxCount = max(maxCount, c + 1)`. When a value leaves, its count goes c → c − 1: move it down, and if `bucket[maxCount]` is now empty, decrease `maxCount` by one. Why by one only: the bucket can only have emptied because the leaving value was its last member, and that value now sits in `bucket[maxCount − 1]`, which is therefore not empty.

```text
counts in the window {3: 2, 5: 2, 9: 0}     a 5 leaves     a 9 arrives
bucket[2] = {3, 5}   <- maxCount             {3}            {3}
bucket[1] = {}                               {5}            {5, 9}
answer = smallest of bucket[maxCount]  =     3              3
```

- **The tie-break is the problem.** The answer is the *smallest value in `bucket[maxCount]`*. Arrivals are fine: a value that jumps above `maxCount` is alone in the new top bucket, so it is the answer; a value that joins the top bucket replaces the answer if it is smaller. One comparison each. Departures are not: when the current answer leaves the top bucket, the new answer is the next-smallest value in that bucket, and when the top bucket empties, the answer is the smallest value of the bucket below, which may hold up to k values nobody has been tracking a minimum for. With buckets stored as lists or hash sets, the only way to find that minimum is to scan the bucket: up to O(k) per window, which brings back the slow version.
- **What each bucket really needs** is insert, delete, and find-the-minimum. That is a priority-queue (or ordered-set) problem, and in general it cannot be done in O(1) per operation with comparisons: if insert and remove-the-minimum both took O(1) comparisons, inserting n items and removing the minimum n times would sort them with O(n) comparisons, and comparison sorting needs about n log₂ n in the worst case. That argument is about general data, not a proof that *this* problem has no clever O(1) method; I don't know one, and the standard solutions accept a log factor. (One special case is cheap: when every count in the window is 1, the mode is the window's minimum, which a monotonic deque finds in O(1) amortized per slide, as in [[cses-sliding-window-minimum|Sliding Window Minimum]].)

> "So buckets give me the highest count in O(1), but the tie-break still needs an ordered set inside each bucket, O(log k) again: no better than one `TreeSet`. Different angle: instead of organising values by count, organise them by **value**. If I replace values by their ranks 0..D − 1 (coordinate compression), I can build a fixed tree over the ranks in which every node stores the winner of its range: highest count, and on a tie the smaller rank, which is the smaller value. A count change updates one leaf and the O(log D) nodes above it; the root holds the answer. That's a segment tree. Same O(log) per update, but only `int` arrays, no hashing, no boxing, and in JavaScript no hand-written heap with stale entries."

### Approach 2: Coordinate compression and a segment tree of winners

#### What I say out loud

> "Compress the values: sort a copy, remove duplicates, and replace each value by its rank. Now counts live in an `int` array indexed by rank. Over the ranks I build a segment tree: a complete binary tree whose leaves are the ranks in order, where each internal node stores the rank that wins inside its range. The winner of two children is the one with the higher count, and the left one on a tie, because the left child's ranks are all smaller. One count change means recomputing the log D nodes above that leaf. The root's winner is the answer. O(n log n) for the sort, O(log D) per update, no assumption about the input."

#### Intuition

Think of a knockout tournament between all D values, arranged in order of value along the bottom. Each match is won by the higher count, and a draw goes to the player on the left (the smaller value). The champion at the top is the mode with the right tie-break. When one player's count changes, only the matches on that player's path to the final need to be replayed: log₂ D of them, not the whole tournament.

#### Algorithm

1. Compress: `sorted` = distinct values in increasing order (sort, then remove duplicates); `id[i]` = rank of x[i] by binary search.
2. `size` = smallest power of two ≥ D. Arrays `count[0 .. size − 1]` (all 0) and `best[1 .. 2·size − 1]`.
   - Leaves are nodes `size .. 2·size − 1`; leaf `size + r` stands for rank r, and `best[size + r] = r`.
   - Node p has children 2p and 2p + 1; the root is node 1. Build every internal node bottom-up: `best[p] = winner(best[2p], best[2p + 1])`.
   - `winner(a, b)` with a from the left child and b from the right: b if `count[b] > count[a]`, otherwise a.
3. To change the count of rank r by δ: `count[r] += δ`; for p = (size + r) / 2, then p / 2, …, down to 1: `best[p] = winner(best[2p], best[2p + 1])`.
4. For `right` from 0 to n − 1: if `right ≥ k`, change `id[right − k]` by −1; change `id[right]` by +1; if `right ≥ k − 1`, append `sorted[best[1]]`.
5. Print once.

Padding leaves (ranks D .. size − 1) keep count 0 and never win against a real value, since some value in the window always has a count of at least 1.

#### Why it is correct

- **Compression keeps both equality and order.** Ranks come from the sorted list of distinct values, so equal values get equal ranks and a smaller value gets a smaller rank. "Smallest value among the tied" is "smallest rank among the tied".
- **Node invariant:** `best[p]` is the rank with the highest count in p's range of ranks, the smallest such rank on a tie. For a leaf it holds by definition. For an internal node, suppose it holds for both children. The winner of p's range has the highest count in the range; it lies in one child's range, where it must also be that child's winner. Comparing the two child winners by count picks the higher count; on a tie, every rank of the left range is smaller than every rank of the right range, so taking the left winner picks the smaller rank. So `winner(best[2p], best[2p + 1])` is p's winner.
- **Updates keep the invariant:** changing `count[r]` can only change the winners of ranges that contain r, which are exactly the nodes on the path from leaf `size + r` up to the root. The update recomputes them bottom-up, so each one is computed from children that are already correct.
- **The counts are the window's counts** by the same sliding argument as before, so `best[1]` is the window's mode rank and `sorted[best[1]]` its value.

#### Dry run

Example 2, `6 4` / `5 3 5 3 9 9`. The distinct values are 3, 5, 9, so ranks 3 → 0, 5 → 1, 9 → 2, and `id = [1, 0, 1, 0, 2, 2]`. D = 3, so `size = 4`: leaves 4..7 stand for ranks 0..3 (rank 3 is padding). Node 2 covers ranks 0–1, node 3 ranks 2–3, node 1 everything.

| right | Changes | count[0..3] after | best[2] | best[3] | best[1] (root) | Printed |
|---|---|---|---|---|---|---|
| 0 | rank 1 +1 | [0, 1, 0, 0] | 1 | 2 | 1 | |
| 1 | rank 0 +1 | [1, 1, 0, 0] | 0 (tie, left) | 2 | 0 | |
| 2 | rank 1 +1 | [1, 2, 0, 0] | 1 | 2 | 1 | |
| 3 | rank 0 +1 | [2, 2, 0, 0] | 0 (tie, left) | 2 | 0 | 3 |
| 4 | rank 1 −1, rank 2 +1 | [2, 1, 1, 0] | 0 | 2 | 0 (2 beats 1) | 3 |
| 5 | rank 0 −1, rank 2 +1 | [1, 1, 2, 0] | 0 (tie, left) | 2 | 2 (2 beats 1) | 9 |

The tree after the last step:

```text
                       node 1: ranks 0..3
                    winner rank 2 (value 9, count 2)
                  /                               \
      node 2: ranks 0..1                    node 3: ranks 2..3
   winner rank 0 (count 1, tie -> left)   winner rank 2 (count 2)
        /              \                     /              \
   leaf 4            leaf 5             leaf 6            leaf 7
   rank 0 = 3        rank 1 = 5         rank 2 = 9        rank 3 (padding)
   count 1           count 1            count 2           count 0
```

When rank 2's count rose to 2 at `right = 5`, only leaf 6, node 3 and node 1 were recomputed. I printed the `count` and `best` arrays from the program at every step to check this table.

#### Java code

```java title="Approach 2: coordinate compression and a segment tree of winners"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static int size;      // number of leaves: a power of two >= the number of distinct values
    static int[] count;   // count[i]: copies of the i-th smallest distinct value in the window
    static int[] best;    // best[node]: the leaf index that wins inside node's range

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = readNumbers(in, n);

        // Coordinate compression: sorted[0..unique-1] holds the distinct values in increasing order.
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int unique = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[unique++] = sorted[i];
            }
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) {
            id[i] = Arrays.binarySearch(sorted, 0, unique, x[i]);
        }

        // The segment tree: leaves size..2*size-1, node p has children 2p and 2p+1, root 1.
        size = 1;
        while (size < unique) {
            size *= 2;
        }
        count = new int[size];
        best = new int[2 * size];
        for (int i = 0; i < size; i++) {
            best[size + i] = i;                        // a leaf's winner is itself
        }
        for (int p = size - 1; p >= 1; p--) {
            best[p] = winner(best[2 * p], best[2 * p + 1]);
        }

        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            if (right >= k) {
                update(id[right - k], -1);             // the oldest value leaves first
            }
            update(id[right], +1);                     // then x[right] enters
            if (right >= k - 1) {
                if (right > k - 1) {
                    out.append(' ');
                }
                out.append(sorted[best[1]]);           // the root's winner over all values
            }
        }
        System.out.println(out);
    }

    /** a comes from the left (smaller indices), b from the right: b wins only with a strictly higher count. */
    static int winner(int a, int b) {
        return count[b] > count[a] ? b : a;
    }

    /** Changes one count, then recomputes the winners on the path from that leaf up to the root. */
    static void update(int i, int delta) {
        count[i] += delta;
        for (int p = (size + i) / 2; p >= 1; p /= 2) {
            best[p] = winner(best[2 * p], best[2 * p + 1]);
        }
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

The same program with typed arrays. `Int32Array.sort` compares numerically (a plain `Array.prototype.sort()` without a comparator compares as text), and every value fits a 32-bit signed integer, whose limit is 2^31 − 1 ≈ 2.1 · 10^9.

```javascript title="Approach 2: coordinate compression and a segment tree of winners (JavaScript)"
// Reads every number from standard input in one go (much faster than reading line by line).
function readNumbers() {
  const data = require('fs').readFileSync(0, 'utf8');
  const numbers = [];
  let value = 0;
  let inNumber = false;
  for (let i = 0; i < data.length; i++) {
    const c = data.charCodeAt(i);
    if (c >= 48 && c <= 57) {           // a digit '0'..'9'
      value = value * 10 + (c - 48);
      inNumber = true;
    } else if (inNumber) {
      numbers.push(value);
      value = 0;
      inNumber = false;
    }
  }
  if (inNumber) numbers.push(value);
  return numbers;
}

const numbers = readNumbers();
const n = numbers[0];
const k = numbers[1];
const x = numbers.slice(2, 2 + n);       // values up to 10^9 < 2^31: fit an Int32Array

// Coordinate compression. Int32Array.sort compares numerically (a plain Array.sort compares text).
const sorted = Int32Array.from(x).sort();
let unique = 0;
for (let i = 0; i < n; i++) {
  if (i === 0 || sorted[i] !== sorted[i - 1]) sorted[unique++] = sorted[i];
}
const id = new Int32Array(n);
for (let i = 0; i < n; i++) {
  let lo = 0;
  let hi = unique - 1;
  while (lo < hi) {                      // first position whose value is >= x[i]
    const mid = (lo + hi) >> 1;
    if (sorted[mid] < x[i]) lo = mid + 1;
    else hi = mid;
  }
  id[i] = lo;
}

// The segment tree: leaves size..2*size-1, node p has children 2p and 2p+1, root 1.
let size = 1;
while (size < unique) size *= 2;
const count = new Int32Array(size);      // count[i]: copies of the i-th smallest value in the window
const best = new Int32Array(2 * size);   // best[p]: the leaf index that wins inside p's range

// a comes from the left (smaller indices), b from the right: b wins only with a strictly higher count.
const winner = (a, b) => (count[b] > count[a] ? b : a);

for (let i = 0; i < size; i++) best[size + i] = i;
for (let p = size - 1; p >= 1; p--) best[p] = winner(best[2 * p], best[2 * p + 1]);

// Changes one count, then recomputes the winners on the path from that leaf up to the root.
function update(i, delta) {
  count[i] += delta;
  for (let p = (size + i) >> 1; p >= 1; p >>= 1) {
    best[p] = winner(best[2 * p], best[2 * p + 1]);
  }
}

const answers = [];
for (let right = 0; right < n; right++) {
  if (right >= k) update(id[right - k], -1); // the oldest value leaves first
  update(id[right], +1);                 // then x[right] enters
  if (right >= k - 1) answers.push(sorted[best[1]]); // the root's winner over all values
}
process.stdout.write(answers.join(' ') + '\n');
```

#### Time complexity

**O(n log n) in the worst case**, with no assumption about the input. Line by line:

- Compression: sorting n `int`s is O(n log n) (for `Arrays.sort(int[])` the JDK documentation's implementation note describes a dual-pivot quicksort offering O(n log n) "on all data sets": the current implementation, not a contract), then n binary searches of O(log D) each.
- Building the tree: `size` < 2D, so 2 · size < 4D array slots, and each internal node is computed once: O(D).
- The loop: n iterations, at most two updates each. An update walks from a leaf to the root: log₂(size) ≤ log₂ D + 1 nodes, O(1) per node. Reading `best[1]` is O(1).
- Total: O(n log n) for compression plus O(n log D) for the updates, with D ≤ n.

Measured at n = 2 · 10^5, whole program: Java 0.16–0.79 s and JavaScript 0.08–0.41 s. Note the depth is log D, not log k: with k = 2 and 2 · 10^5 different values, the tree is 18 levels deep while the `TreeSet` of Approach 1 holds two keys, and that input gave Approach 2 its slowest times. Section 9 compares the two more carefully.

#### Space complexity

**O(n)**: the sorted copy and `id` (n `int`s each), `count` (size < 2D `int`s) and `best` (2 · size < 4D `int`s): under 5 MB in total at n = 2 · 10^5 (with D = 2 · 10^5, `size` is 2^18 = 262,144, so `best` alone is 2 MB).

## 5. Comparison table

n is the length of the array, k the window length, D the number of different values (D ≤ n), d the largest number of different values in one window (d ≤ k).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Count every window from scratch | O(n · k) | O(n · k), 10^10 steps at k ≈ n/2 (hash assumptions as below) | O(k) |
| Alt. Slide counts, scan per window | O(n · d) | O(n · k) | O(k) |
| 1. Ordered set of (count, value) keys | O(n log k) | O(n log k) for the `TreeSet`; the `HashMap` adds O(n) expected (with current Java tree buckets about O(n log k) on colliding keys, not an API guarantee) | O(k) in Java; O(n) for the JavaScript lazy heap |
| (Count buckets + max-count pointer) | O(n) for the highest count only | The tie-break needs an ordered set per bucket: O(n log k), no gain | O(n) |
| 2. Compression + segment tree | O(n log n) | O(n log n) per the JDK implementation note for the sort, O(n log D) for the updates | O(n) `int`s |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Count from scratch | The definition | Quadratic | Only to state the baseline; a test oracle |
| Alt. Slide and scan | Short; fast when windows have few different values | Quadratic when values are all different | When the statement bounds the number of different values by a small constant |
| 1. Ordered set | Short in Java, O(log k) per update, works on a stream, easy to explain | Boxed `Long`s; needs a balanced tree (JavaScript has none built in); the packed key must be explained | The interview answer in Java, C++ (`std::set`) or any language with an ordered set |
| (Buckets + pointer) | O(1) per update for the highest count | Does not solve the tie-break by itself | The follow-up "print only how often the mode occurs" |
| 2. Segment tree | Deterministic, primitive arrays, no hashing, no boxing | Needs all values up front (compression), more code, depth log D even for tiny k | No ordered set available (JavaScript, C), adversarial inputs, or when you also need other range questions over values |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 1, the ordered set of packed (count, value) keys. In Java it is about 20 lines around a `TreeSet`, each step is "remove the old key, insert the new key", and the correctness argument (why the packed key sorts in the ranking order) fits in a minute. It ran in 0.17–0.65 s at the limits, and up to 0.92 s on an input built to collide in the `HashMap` of counts, on a shared machine. For a judged submission where anti-hash inputs are possible, I would submit Approach 2. In C++ it is the same with `std::set<pair<int, int>>`, no packing needed.

**When the other one is better:** Approach 2 when the language has no ordered set (in JavaScript it is shorter and simpler than a heap with lazy deletion), when the interviewer wants no hash assumptions, or when you want the speed of plain `int` arrays. It is also the one that extends: the same tree answers "smallest value with count at least t" by walking down from the root (see the hard practice exercise).

**Is it optimal?** In the worst case a correct algorithm must look at essentially every element and print n − k + 1 values, so Ω(n) is a lower bound. Both approaches are O(n log n). Whether this exact problem can be solved in O(n) is something I would not claim either way in an interview; the honest answer is "the bucket trick gives the count in O(1), and the smallest-value tie-break is a minimum-with-deletions problem, which is where the log comes from". Stop here.

## 7. Interview script: code it and test it

### What I say while coding

> "`SHIFT` is a `long`, 2^30. If it were an `int`, (k − count) · 2^30 would overflow as soon as k − count reaches 2, and the keys would be garbage."

> "I remove the leaving value before adding the arriving one, so no count ever exceeds k and k − count is never negative. It also means the window never holds more than k values, which matches how I described it."

> "In `change`, the order is: compute the new count, remove the old key if the value was present, insert the new key if it is still present. Forgetting the removal leaves a stale key that can win later."

> "`ranking.first() % SHIFT` recovers the value: the low 30 bits are the value, the high part is k − count."

### Testing out loud

I ran the recommended Java program and both JavaScript programs (Approaches 1 and 2) on each case; all printed exactly the outputs below.

| Input | Printed | What it checks |
|---|---|---|
| `7 3` / `1 2 1 3 2 2 1` | `1 1 1 2 2` | Example 1: three-way ties go to the smallest |
| `6 4` / `5 3 5 3 9 9` | `3 3 9` | Example 2, the dry run |
| `1 1` / `5` | `5` | n = 1 |
| `4 1` / `9 2 9 4` | `9 2 9 4` | k = 1 |
| `4 4` / `8 6 7 5` | `5` | all tied: the minimum |
| `4 4` / `9 9 9 9` | `9` | all equal |
| `4 2` / `1000000000 1 1 1000000000` | `1 1 1` | ties at both value limits |
| `5 3` / `7 2 7 2 2` | `7 2 2` | the winner changes as the frame slides |
| `6 3` / `4 4 1 1 1 4` | `4 1 1 1` | the mode's copy leaves |

**Walking through `6 3` / `4 4 1 1 1 4` out loud:** first window `4 4 1`: keys for (2, 4) and (1, 1); the first is (2, 4): print 4. Slide: a 4 leaves (2 → 1), a 1 arrives (1 → 2): `4 1 1`, best (2, 1): 1. Slide: 4 leaves (1 → 0, its key removed), 1 arrives (2 → 3): `1 1 1`: 1. Slide: a 1 leaves (3 → 2), 4 arrives (0 → 1): `1 1 4`: (2, 1) beats (1, 4): 1. Output `4 1 1 1`.

**Official test:** all four Java programs and all four JavaScript programs print the expected output on the official CSES test stored with this site (n = 100, k = 10). The test file adds 2,000 random small inputs (most with 2 to 15 different values, so ties are frequent) checked against an independent recount-per-window reference, and, for the two fast approaches, inputs at n = 2 · 10^5 (all equal, all different increasing and decreasing, two values, few and many values, blocks of equal values, k from 1 to n) checked against a reference built from a `TreeMap` of counts and a `TreeSet` per count. I also ran 406 random small inputs through every JavaScript program against a separate brute force.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Tie rule (smallest value), window definition, output format, value range |
| Brute force | 3 min | Recount per window, then slide the counts and see that the scan is what remains |
| Choose a structure | 5 min | Ranking by (count desc, value asc); ordered set with packed keys, or segment tree |
| Code | 10 min | Fast input, `change` with remove-old/insert-new, leave before arrive, one output string |
| Test | 5 min | Both examples, all tied, all equal, k = 1, a key that must be removed |
| Discuss | 4 min | Why the bucket trick doesn't fix the tie-break; segment tree as the deterministic option |

If stuck on the structure, write the window's (count, value) pairs sorted best first, slide once, and look at how few lines move.

## 9. Interviewer challenges

### About the design

#### Why pack (count, value) into one `long`? Why not a `TreeMap` from count to value?

**What they are testing:** whether you see that keys must be unique and must encode the full order.

**How to reason:** an ordered map keyed by count alone keeps one value per count, but many values can share a count.

**What I say:** "In `5 3 5 3`, both 5 and 3 have count 2; a `TreeMap<Integer, Integer>` keyed by count would overwrite one with the other. I need one entry per value, ordered by count and then value. Packing does that with a plain `long`: (k − count) · 2^30 + value, unique because the value is part of it, and ordered right because the value is below 2^30. In C++ I'd just use a set of pairs; in Java I could also write a `TreeSet<int[]>` with a comparator, at the cost of more allocation."

**Nuance:** the packing needs the value to fit in the low part. With values up to 10^18 I would use a comparator, or compress values to ranks first (ranks fit in 18 bits).

#### Can't you track the mode with count buckets and a pointer in O(1)?

**What they are testing:** whether you can find exactly where an attractive idea breaks.

**How to reason:** separate "the highest count" from "the smallest value with that count".

**What I say:** "The highest count, yes: buckets by count and a `maxCount` pointer that moves up on arrivals and down by at most one on departures, because the value that emptied the top bucket now sits one bucket lower. The smallest value in the top bucket, no: when that value leaves, I need the next-smallest member of the bucket, or the smallest of the bucket below if the top one emptied. A list or hash set can only find that by scanning. So each bucket needs insert, delete and find-min, which is an ordered-set or heap job, log k again. I don't know an O(1) way for the tie-break, so I either use one ordered set for everything, or a segment tree indexed by value."

**Nuance:** if the problem asked for ties going to the value that reached the count *first*, buckets kept as lists would still not do it in O(1) after departures. And the moment every count is 1, the mode is the window minimum, which is O(1) amortized with a monotonic deque; the hard part is the mix of counts.

### About complexity and robustness

#### Is your solution O(n log k) in the worst case?

**What they are testing:** the difference between documented guarantees and expected bounds.

**How to reason:** look at each structure separately.

**What I say:** "The `TreeSet` part is: its documentation promises log time for `add`, `remove` and `contains`, and it holds at most k keys. The counts are in a `HashMap`, which is O(1) only on average, if the values' hash codes spread well; an `Integer`'s hash code is the value, so an input author can make values collide. Current Java tree-ifies crowded buckets, which keeps it near O(log k) per operation, but that's implementation behaviour. To remove the assumption, I compress the values and keep counts in an `int` array, or use Approach 2."

**Nuance:** the JavaScript version with a lazy heap is O(n log n), not O(n log k), because stale keys stay in the heap; up to 2n keys can be in it.

#### When is the segment tree slower than the `TreeSet`?

**What they are testing:** whether you read your bounds instead of reciting "both are log".

**How to reason:** the tree's depth depends on D, the different values in the whole array; the set's size depends on the window.

**What I say:** "Each segment-tree update walks log₂ D levels, about 18 for D = 2 · 10^5, whatever k is. The `TreeSet` holds at most k keys, so for small windows it's tiny. I timed the work inside `main` on a fresh JVM, five runs each. With k = 2 and all values different, the first run took 315 ms for the segment tree against 219 ms for the `TreeSet`. With k = 10^5 and random values it was the other way round, 272 ms against 504 ms, because the segment tree's plain `int` arrays beat a tree of boxed `Long`s with 10^5 keys. On hash-colliding values, 236 ms against 737 ms."

**Nuance:** the machine was shared with other jobs, so whole-program times spread by up to a factor of two, but in all five runs of each pair the faster approach was the same. Both stay inside the limit; the choice between them is about the language and the guarantees, not speed.

## 10. Follow-up questions the interviewer might ask

**"Print only how many times the mode occurs."**
Count buckets with a `maxCount` pointer: O(1) per update, O(n) expected with a hash map for counts, or O(n log n) + O(n) with compression. The medium practice exercise below does exactly this.

**"Break ties by the largest value instead."**
Pack the value inverted, key = (k − count) · 2^30 + (2^30 − 1 − value), or in the segment tree let the right child win ties (`>=` instead of `>`). Same complexity.

**"Many queries: the mode of x[l..r] for arbitrary l and r."**
Windows no longer slide one step. Offline, Mo's algorithm orders the queries so that the window's ends move about O(n√q) steps in total; with counts and count buckets each step is O(1) for the highest count, but the smallest-value tie-break again needs an ordered structure (or a segment tree over values, O(log D) per step). Answering such queries online is harder (known methods precompute the modes between blocks of about √n elements, O(n√n) preprocessing); in an interview, offline Mo's algorithm is the expected answer.

**"The values arrive as a stream."**
Approach 1 works on a stream if you keep the last k values in a circular buffer to know which one leaves. Approach 2 needs all values up front for compression; with a known value range it can use a segment tree over that range instead.

**"Return the k-th most frequent value, or the top three."**
The ordered set of packed keys already holds the full ranking: iterate from `first()`. O(log k + t) for the top t.

**"Find the median of each window instead."**
Also an ordered-structure problem, but on the values themselves: two heaps or two ordered multisets. That is [[cses-sliding-window-median|Sliding Window Median]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Tracking only the highest count and assuming the tie-break comes for free.** Departures from the top bucket need the next-smallest value, which an unordered bucket cannot give (section 9).
- **Breaking ties by position (first seen, or most recent) instead of by value.** Example 2's first window has 5 first, but the answer is 3.
- **Calling the `HashMap` part O(1) worst case.** It is expected; the `TreeSet` part is the one with a documented log bound.
- **Moving the `maxCount` pointer down whenever a value with the highest count leaves.** Another value may still have that count. In the bucket version, decreasing whenever the leaver had count `maxCount` (instead of checking whether the bucket emptied) prints `2 1 2` instead of `2 2 2` for the mode's frequency on Example 2 (verified).

### Implementation mistakes

> [!MISTAKE] Letting the right child win ties in the segment tree
> With `count[b] >= count[a]` instead of `>`, ties go to the larger value: Example 2 prints `5 3 9` instead of `3 3 9` (verified). The left child holds the smaller values, so it must win every tie.

- **Forgetting to remove the old key before inserting the new one.** The value then has two keys, and an outdated high-count key can keep winning: Example 2 prints `3 3 3` instead of `3 3 9` (verified).
- **Declaring `SHIFT` as an `int`.** `(k − count) * SHIFT` overflows `int` and the program prints negative numbers such as `-1073741821` (verified on Example 2).
- **Adding before removing, then assuming counts never exceed k.** For a moment a count can reach k + 1, so k − count is −1 and the key is negative. The keys still sort in the right order, but now every reader of the code has to check that, including the `% SHIFT` on a negative key in JavaScript. Removing first keeps 0 ≤ k − count ≤ k − 1 and every key non-negative.
- **JavaScript: `Array.prototype.sort()` without a comparator** sorts numbers as text, which breaks compression. Use a typed array or `(a, b) => a - b`.
- **Printing each number separately, or reading with `Scanner`.** Correct but slow at 2 · 10^5 numbers.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window whose state is a frequency table, plus an **ordered structure over the (count, value) pairs** because the question is "which value is best", not "how many values". Each slide changes two counts by one; the ordered structure absorbs each change in O(log) and keeps the winner at a known place (the first key, or the root). The site's lesson [[a2-sliding-window|Sliding Window]] covers the fixed window and choosing the window state; [[c1-treemap|TreeMap]] covers ordered sets in Java, and [[a12-segment-trees|Segment Trees]] the tree of winners.

**Signals in the problem statement:**

- "for each window of size k" with a question about the **most** or **least** frequent value.
- A tie-break by value: the answer needs an order on values, not just counts.
- n up to 10^5–10^6, so rescanning the window is too slow.

**Related problems in this list:**

- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the same sliding counts, but the answer only depends on counts crossing 0, so no ordered structure is needed.
- [[nc-maximum-frequency-stack|Maximum Frequency Stack]]: count buckets with a max-count pointer, where the tie-break (most recent) is served by keeping each bucket as a stack.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: ranking values by count once, with buckets indexed by count.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: what this problem becomes when every count is 1; there a monotonic deque gives O(1) amortized.
- [[cses-sliding-window-median|Sliding Window Median]]: another window statistic that needs an ordered structure.
- [[nc-lfu-cache|LFU Cache]]: frequency buckets plus a minimum-frequency pointer, with a recency tie-break.

**Takeaway:** when a window's answer is "the best value under some order", keep the counts and an ordered structure keyed by that order; each slide is two O(log) updates. Buckets with a pointer are enough for the best **count**, but a tie-break by value needs order inside the buckets.

### Practice exercises

The solutions are static methods (no `Main` class), each tested against a brute force on 3,000 random inputs.

**Easy: the most frequent digit.** The array holds digits 0–9. For each window of size k, print the most frequent digit, the smallest on a tie. For `3 1 3 1 7 7` and k = 4 the answer is `1 1 7`.

> [!HINT] Hint
> With only 10 possible values, the "slide and scan" alternative is fast: a count array of 10 and a 10-step scan per window is O(10 · n).

```java title="Practice (easy): most frequent digit in each window"
static int[] digitModes(int[] digits, int k) {
    int[] count = new int[10];                          // one counter per digit 0..9
    int[] answer = new int[digits.length - k + 1];
    for (int right = 0; right < digits.length; right++) {
        if (right >= k) {
            count[digits[right - k]]--;                 // the oldest digit leaves
        }
        count[digits[right]]++;                         // the newest enters
        if (right >= k - 1) {
            int best = 0;
            for (int d = 1; d < 10; d++) {
                if (count[d] > count[best]) {           // strictly greater: ties keep the smaller digit
                    best = d;
                }
            }
            answer[right - k + 1] = best;
        }
    }
    return answer;
}
```

**Medium: how often the mode occurs, in O(n).** For each window of size k, print the count of its most frequent value (no tie-break needed). For `5 3 5 3 9 9` and k = 4 the answer is `2 2 2`.

> [!HINT] Hint
> Keep `howMany[c]`, the number of values whose count is c, and a pointer `maxCount`. An arrival can raise `maxCount` by one; a departure can lower it by at most one, and only when `howMany[maxCount]` becomes 0.

```java title="Practice (medium): the mode's count in each window, O(n) expected"
static int[] modeFrequency(int[] x, int k) {
    Map<Integer, Integer> count = new HashMap<>();      // value -> copies in the window
    int[] howMany = new int[k + 1];                     // howMany[c]: values whose count is c (c >= 1)
    int maxCount = 0;
    int[] answer = new int[x.length - k + 1];
    for (int right = 0; right < x.length; right++) {
        if (right >= k) {
            int d = count.merge(x[right - k], -1, Integer::sum); // the oldest leaves: count d + 1 -> d
            howMany[d + 1]--;
            if (d > 0) {
                howMany[d]++;
            }
            if (howMany[maxCount] == 0) {
                maxCount--;                             // the leaver was the last at maxCount: drop by one
            }
        }
        int c = count.merge(x[right], 1, Integer::sum); // the newest enters: count c - 1 -> c
        if (c > 1) {
            howMany[c - 1]--;
        }
        howMany[c]++;
        maxCount = Math.max(maxCount, c);
        if (right >= k - 1) {
            answer[right - k + 1] = maxCount;
        }
    }
    return answer;
}
```

**Hard: the smallest value with at least t copies.** Given k and t, for each window print the smallest value that occurs at least t times in it, or −1 if none does. For `8 2 8 5 2 2`, k = 4 and t = 2 the answer is `8 2 2`.

> [!HINT] Hint
> Compress the values and keep a segment tree in which each node stores the largest count in its range. If the root's maximum is below t, print −1. Otherwise walk down from the root, going left whenever the left child's maximum is at least t: you end at the leftmost (smallest) rank with enough copies.

```java title="Practice (hard): smallest value with at least t copies in each window"
static int[] smallestFrequent(int[] x, int k, int t) {
    int[] sorted = x.clone();
    Arrays.sort(sorted);
    int unique = 0;
    for (int i = 0; i < sorted.length; i++) {
        if (i == 0 || sorted[i] != sorted[i - 1]) {
            sorted[unique++] = sorted[i];
        }
    }
    int size = 1;
    while (size < unique) {
        size *= 2;
    }
    int[] max = new int[2 * size];                      // max[p]: the largest count in p's range
    int[] answer = new int[x.length - k + 1];
    for (int right = 0; right < x.length; right++) {
        if (right >= k) {
            add(max, size, Arrays.binarySearch(sorted, 0, unique, x[right - k]), -1); // oldest leaves
        }
        add(max, size, Arrays.binarySearch(sorted, 0, unique, x[right]), +1);         // newest enters
        if (right >= k - 1) {
            if (max[1] < t) {
                answer[right - k + 1] = -1;             // no value reaches t copies
            } else {
                int p = 1;
                while (p < size) {                      // walk down, preferring the left child
                    p = max[2 * p] >= t ? 2 * p : 2 * p + 1;
                }
                answer[right - k + 1] = sorted[p - size];
            }
        }
    }
    return answer;
}

static void add(int[] max, int size, int i, int delta) {
    int p = size + i;
    max[p] += delta;
    for (p /= 2; p >= 1; p /= 2) {
        max[p] = Math.max(max[2 * p], max[2 * p + 1]);
    }
}
```

## 13. 60-second revision card

**Key insight:** each slide changes two counts by one. Keep the (count, value) pairs in an ordered structure ranked by count descending, value ascending; the winner is its first element.

**Invariant:** the ordered set holds exactly one key, (k − count) · 2^30 + value, for every value present in the window; equivalently, in the segment tree, every node holds the highest-count, smallest rank of its range.

**Complexity:** O(n log k) with a `TreeSet` (plus O(n) expected for the hash map of counts); O(n log n) guaranteed with compression and a segment tree. O(k) or O(n) extra space.

**Code skeleton:**

```java title="Sliding Window Mode, ordered set of packed keys"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static final long SHIFT = 1L << 30;                      // > 10^9

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[] x = new int[n];
        st = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            x[i] = Integer.parseInt(st.nextToken());
        }
        Map<Integer, Integer> count = new HashMap<>();
        TreeSet<Long> ranking = new TreeSet<>();               // key = (k - count) * 2^30 + value
        StringBuilder out = new StringBuilder();
        for (int right = 0; right < n; right++) {
            if (right >= k) change(count, ranking, k, x[right - k], -1);
            change(count, ranking, k, x[right], +1);
            if (right >= k - 1) out.append(right > k - 1 ? " " : "").append(ranking.first() % SHIFT);
        }
        System.out.println(out);
    }

    static void change(Map<Integer, Integer> count, TreeSet<Long> ranking, int k, int v, int delta) {
        int before = count.getOrDefault(v, 0);
        int after = before + delta;
        if (before > 0) ranking.remove((k - before) * SHIFT + v);
        if (after > 0) {
            ranking.add((k - after) * SHIFT + v);
            count.put(v, after);
        } else {
            count.remove(v);
        }
    }
}
```

**Main traps:**

- Ties go to the smallest **value**, not the first or last seen.
- Remove the old key before inserting the new one.
- `SHIFT` must be a `long`; values must be below the shift.
- Buckets + pointer give the count, not the tie-break.
- Remove the leaving value before adding the arriving one.

**What to say in one breath:** "I slide a window keeping counts in a map and one key per present value in a `TreeSet`, key = (k − count) · 2^30 + value, so the first key is the highest count with the smallest value; each slide is two remove-and-insert updates, O(n log k). Without an ordered set, I compress the values and keep a segment tree whose nodes store the winner of their range, ties to the left, O(n log n)."
